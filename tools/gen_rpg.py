"""Builds the RPG-7 rocket launcher, its PG-7 rockets (plain, homing and napalm) and the homing guidance module.

Writes the launcher's item models (the bare launcher, plus overlays for a seated warhead and for a fitted seeker pod,
which its item definition stacks), the two Weapon Station parts, the rocket models (as an item, and in flight with
its fins out and the motor lit), the guidance module, one shared texture atlas, and the PGO-7 sight's reticle.

Model space is in pixels. The bore runs along z at x = 8, y = 9 with the muzzle toward -z; +x is the launcher's right.
A rocket is modelled where it sits when seated in the launcher, so the client can slide one along the bore during a
reload (LauncherAnimation) and the warhead overlay is the front of the same rocket. GunDisplay and GunHands mirror
the first-person display transform and the grip points below, so move them together."""
import json, math, os, random, struct, sys, zlib
from collections import OrderedDict

sys.path.insert(0, os.path.dirname(__file__))
from zfight import check as zfight_check

ASSETS = sys.argv[1]
TEX = os.path.join(ASSETS, "textures")
MODELS, ITEMS = os.path.join(ASSETS, "models/item"), os.path.join(ASSETS, "items")
rnd = random.Random(7)

BX, BY = 8.0, 9.0        # bore axis
MUZZLE_Z = -2.0           # front of the tube; a seated rocket's motor goes in here
GRIP = (8.0, 5.0, 18.6)   # where the shooting hand holds the pistol grip
SUPPORT = (8.0, 7.6, 10.2)  # where the off hand holds the front heat guard (from below)


def png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(struct.pack("BBBB", *px[y * w + x]) for x in range(w)) for y in range(h))
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


def rgb(hx, a=255, jitter=0):
    r, g, b = (hx >> 16) & 255, (hx >> 8) & 255, hx & 255
    d = rnd.randint(-jitter, jitter) if jitter else 0
    c = lambda v: max(0, min(255, v + d))
    return (c(r), c(g), c(b), a)


def mix(a, b, t):
    ca = [(a >> s) & 255 for s in (16, 8, 0)]
    cb = [(b >> s) & 255 for s in (16, 8, 0)]
    return sum(int(ca[i] + (cb[i] - ca[i]) * t) << s for i, s in enumerate((16, 8, 0)))


# ----------------------------------------------------------------------------------------------- texture atlas
# 256x256 Mojang Jappa painterly atlas; swatch rectangles are in model UV units (0-16), 16 texels each.
# Zero ugly random static noise: smooth hue-shifted 4-stop ramps, brushed steel, organic chestnut wood grain,
# fine bakelite checkering, and crisp machined nose fuse / yellow stencil ring.
W = 256
K = W // 16
atlas = [(0, 0, 0, 0)] * (W * W)
SW = {}


def rampN(stops, t):
    t = max(0.0, min(1.0, t)) * (len(stops) - 1)
    i = min(len(stops) - 2, int(t))
    return mix(stops[i], stops[i + 1], t - i)


def swatch(name, u0, v0, u1, v1, f, picture=False):
    """f(x, y, w, h) -> colour for texel (x, y) of a w x h texel swatch. Picture swatches map whole onto a face."""
    SW[name] = ((u0, v0, u1, v1), picture)
    w, h = (u1 - u0) * K, (v1 - v0) * K
    for y in range(h):
        for x in range(w):
            atlas[(v0 * K + y) * W + u0 * K + x] = f(x, y, w, h)


# 5-tone hue-shifted Jappa palettes
STEEL_RAMP = (0x8D9BB0, 0x667488, 0x4A5668, 0x364050)          # cool blued-steel venturi & launch tube
STEEL_DARK_RAMP = (0x4D5768, 0x394150, 0x282E3A, 0x1D222C)     # dark clamp bands, mounts, iron sights
STEEL_WORN_RAMP = (0xC6D0DE, 0x9CA7B8, 0x768193, 0x566070)     # brushed gunmetal steel (muzzle rim, hammer, fins)
SILVER_FUSE_RAMP = (0xF4F7FC, 0xCDD4DF, 0x9BA6B8, 0x6B7688)    # machined silver piezoelectric nose fuse
WOOD_RAMP = (0xDC8C4A, 0xB86430, 0x944924, 0x6E3218, 0x4A2010) # warm varnished Soviet chestnut wood
BAKELITE_RAMP = (0xB05032, 0x8C3824, 0x662518, 0x421610)       # warm glossy Soviet bakelite
OLIVE_RAMP = (0x8EA45E, 0x708444, 0x566832, 0x3F4D24)          # PG-7 military olive-drab warhead
OLIVE_DARK_RAMP = (0x60723A, 0x4B5A2C, 0x394420, 0x283016)     # PGO-7 housing & warhead collar
OLIVE_LIGHT_RAMP = (0xA4B874, 0x889E58, 0x6E8242, 0x546630)
MOTOR_RAMP = (0xBCC4CE, 0x949DA8, 0x727B86, 0x545C66)          # sustainer motor aluminum-steel
BOOSTER_RAMP = (0xD6C89C, 0xBCA87C, 0x9E8A5E, 0x7E6D48)        # waxed tan kraft-paper booster
BRASS_RAMP = (0xFFF0A2, 0xEBBE4E, 0xC69228, 0x946818)
YELLOW_RAMP = (0xFFEC78, 0xF5C624, 0xD49B14, 0x9E6F0C)         # warhead yellow stencil ring
POD_RAMP = (0x54605A, 0x3E4844, 0x2D3532, 0x202624)


def brushed(stops, horiz=True, bevel=0.10, freq=3):
    def f(x, y, w, h):
        across = (y / max(1, h - 1)) if horiz else (x / max(1, w - 1))
        along = (x / max(1, w - 1)) if horiz else (y / max(1, h - 1))
        wave = 0.05 * math.sin(across * math.tau * freq + 0.35 * math.sin(along * math.tau))
        wave += 0.025 * math.sin(across * math.tau * (freq * 2 + 1))
        t = max(0.0, min(1.0, 0.16 + 0.68 * across + wave))
        if bevel > 0.0:
            if y < 2:
                t = max(0.0, t - bevel)
            elif y >= h - 2:
                t = min(1.0, t + bevel)
        return rgb(rampN(stops, t))
    return f


def wood(along_u):
    """Smooth varnished Soviet chestnut wood with organic flowing grain and soft top gloss sheen."""
    def f(x, y, w, h):
        a = (y if along_u else x)
        b = (x if along_u else y)
        an = a / max(1, (h if along_u else w) - 1)
        bn = b / max(1, (w if along_u else h) - 1)
        # Organic flowing wood grain rings (smooth, zero pixel noise)
        warp = 0.14 * math.sin(bn * math.tau * 1.2 + 0.8) + 0.07 * math.sin(bn * math.tau * 2.7 + an * 4.0)
        g = 0.5 + 0.5 * math.sin((an * 4.2 + warp) * math.tau)
        # Fine cathedral fiber sub-grain
        sub = 0.5 + 0.5 * math.sin((an * 11.0 + warp * 1.4) * math.tau)
        # Varnish highlight curve across tube circumference
        sheen = abs(an - 0.30) * 1.2
        t = 0.12 + 0.42 * g + 0.14 * sub + 0.32 * sheen
        return rgb(rampN(WOOD_RAMP, t))
    return f


def wood_end_grain(x, y, w, h):
    cx, cy = (w - 1) * 0.5, (h - 1) * 0.5
    d = math.hypot(x - cx, y - cy) / (w * 0.5)
    ring = 0.5 + 0.5 * math.sin(d * math.tau * 3.5)
    return rgb(rampN(WOOD_RAMP, 0.22 + 0.48 * ring + 0.22 * d))


def bakelite_checkered(x, y, w, h):
    """Warm Soviet terracotta-mahogany bakelite pistol grip with crisp subtle diagonal diamond checkering."""
    across = y / max(1, h - 1)
    border = (x < 3 or x >= w - 3 or y < 3 or y >= h - 3)
    if border:
        return rgb(rampN(BAKELITE_RAMP, 0.14 + 0.56 * across))
    # Subtle fine diagonal diamond checkering (no harsh checkerboard!)
    g1 = ((x + y) % 6) == 0
    g2 = ((x - y) % 6) == 0
    if g1 or g2:
        return rgb(rampN(BAKELITE_RAMP, 0.84))
    diamond_hi = (((x + y) % 6) == 2 and ((x - y) % 6) == 2)
    t = (0.14 if diamond_hi else 0.34) + 0.22 * (across - 0.5)
    return rgb(rampN(BAKELITE_RAMP, t))


def stencil(x, y, w, h):
    """Crisp PG-7 olive-drab warhead panel with lot stencil markings placed cleanly clear of the yellow ring."""
    t = 0.16 + 0.58 * (y / max(1, h - 1))
    col = rampN(OLIVE_RAMP, t)
    if y in (1, h - 2):
        col = rampN(OLIVE_RAMP, 0.08 if y == 1 else 0.88)
    # Crisp dark charcoal stencilled lot code tucked neatly below the yellow ring
    if 16 <= y <= 20 and 18 <= x <= w - 8:
        gx = (x - 18) % 6
        if gx < 4 and not (y == 18 and gx == 2):
            col = 0x1E2417
    if 23 <= y <= 25 and 22 <= x <= w - 12:
        if (x - 22) % 5 < 3:
            col = 0x22281A
    return rgb(col)


def booster_paper(x, y, w, h):
    """Smooth waxed tan kraft-paper booster cartridge with subtle fiber variation (no misaligned random stripes)."""
    across = y / max(1, h - 1)
    along = x / max(1, w - 1)
    wave = 0.035 * math.sin(across * math.tau * 3.0 + 0.5 * math.sin(along * math.tau * 2.0))
    wave += 0.02 * math.sin(along * math.tau * 4.0)
    return rgb(rampN(BOOSTER_RAMP, 0.20 + 0.54 * across + wave))


def bore_crown(x, y, w, h):
    d = math.hypot(x - (w - 1) * 0.5, y - (h - 1) * 0.5) / (w * 0.5)
    if d < 0.60:
        return rgb(0x06070B)
    if d < 0.74:
        ang = math.atan2(y - h * 0.5, x - w * 0.5)
        return rgb(mix(0xA4B2C8, 0x222836, 0.5 + 0.5 * math.cos(ang + 0.8)))
    return rgb(rampN(STEEL_RAMP, 0.25 + 0.55 * d))


def scope_glass(x, y, w, h):
    u, v = x / max(1, w - 1), y / max(1, h - 1)
    d = math.hypot(u - 0.5, v - 0.5)
    if d > 0.82:
        return rgb(0x142236)
    col = mix(0x2E5D8C, 0x182E4A, d)
    # Crisp diagonal sapphire anti-reflective lens glint
    glint = u * 0.75 + v * 0.65
    if 0.34 < glint < 0.46 and u < 0.68 and v < 0.68:
        col = mix(col, 0xB8E4FF, 0.85)
    elif 0.50 < glint < 0.56 and u < 0.58 and v < 0.58:
        col = mix(col, 0x7BC2F0, 0.55)
    return rgb(col)


def seeker_glass(x, y, w, h):
    u, v = x / max(1, w - 1), y / max(1, h - 1)
    d = math.hypot(u - 0.5, v - 0.5)
    col = mix(0x463268, 0x161024, min(1.0, d * 1.4))
    if 0.22 < u < 0.40 and 0.18 < v < 0.38:
        col = mix(col, 0xC6A8FF, 0.75)
    return rgb(col)


def hazard_tex(x, y, w, h):
    stripe = ((x + y) // 8) % 2
    sub = (x + y) % 8
    if stripe == 0:
        return rgb(rampN(YELLOW_RAMP, 0.15 if sub == 0 else 0.45))
    return rgb(0x282E3A if sub == 0 else 0x191D26)


def screen_tex(x, y, w, h):
    if x < 2 or x >= w - 2 or y < 2 or y >= h - 2:
        return rgb(0x0B150E)
    cx, cy = w // 2, int(h * 0.42)
    if (x == cx and 4 <= y <= h - 10) or (y == cy and 4 <= x <= w - 5):
        return rgb(0x8AFF98)
    if abs(math.hypot(x - cx, y - cy) - 7.5) < 1.2:
        return rgb(0x52E064)
    if h - 7 <= y <= h - 4 and 4 <= x <= w - 5:
        return rgb(0x7DFF8C if x < w - 10 else 0x1E4A26)
    return rgb(0x10301B)


def pod_panel_tex(x, y, w, h):
    t = 0.22 + 0.52 * (y / max(1, h - 1))
    if x <= 1 or y <= 1:
        t = 0.08
    elif x >= w - 2 or y >= h - 2:
        t = 0.90
    if 5 <= x <= w - 6:
        sy = y % 12
        if 4 <= sy <= 7 and 6 <= y <= h - 6:
            return rgb(0x141917)
        if sy == 8 and 6 <= y <= h - 6:
            return rgb(0x64726B)
    return rgb(rampN(POD_RAMP, t))


swatch("steel", 0, 0, 8, 2, brushed(STEEL_RAMP, horiz=True, bevel=0.14, freq=3))
swatch("steel_dark", 0, 10, 4, 12, brushed(STEEL_DARK_RAMP, horiz=True, bevel=0.12, freq=2))
swatch("steel_worn", 4, 10, 6, 12, brushed(STEEL_WORN_RAMP, horiz=True, bevel=0.14, freq=3))
swatch("wood_u", 8, 0, 16, 2, wood(True))
swatch("wood_v", 0, 2, 2, 10, wood(False))
swatch("wood_end", 2, 2, 4, 4, wood_end_grain, picture=True)
swatch("bakelite", 4, 2, 6, 4, bakelite_checkered, picture=True)
swatch("bakelite_plain", 6, 2, 8, 4, brushed(BAKELITE_RAMP, horiz=True, bevel=0.10, freq=2))
swatch("olive", 8, 2, 12, 4, brushed(OLIVE_RAMP, horiz=True, bevel=0.12, freq=2))
swatch("olive_dark", 12, 2, 14, 4, brushed(OLIVE_DARK_RAMP, horiz=True, bevel=0.10, freq=2))
swatch("olive_light", 14, 2, 16, 4, brushed(OLIVE_LIGHT_RAMP, horiz=True, bevel=0.10, freq=2))
swatch("stencil", 2, 4, 6, 6, stencil, picture=True)
swatch("brass", 6, 4, 8, 6, brushed(BRASS_RAMP, horiz=True, bevel=0.12, freq=2))
swatch("motor", 8, 4, 12, 6, brushed(MOTOR_RAMP, horiz=True, bevel=0.14, freq=3))
swatch("booster", 12, 4, 16, 6, booster_paper)
swatch("black", 2, 6, 4, 8, brushed((0x2C3240, 0x1F242E, 0x151820, 0x0F1117), horiz=True, bevel=0.06, freq=2))
swatch("rubber", 4, 6, 6, 8, lambda x, y, w, h: rgb(rampN((0x3C424F, 0x2A2F3A, 0x1C2029), 0.15 if (x % 8) < 2 else 0.72)))
swatch("glass", 6, 6, 8, 8, scope_glass, picture=True)
swatch("glow_red", 8, 6, 10, 8, lambda x, y, w, h: rgb(mix(0xFFE6DC, 0xFF2818, min(1.0, math.hypot(x - w * 0.4, y - h * 0.4) / (w * 0.48)))), picture=True)
swatch("glow_green", 10, 6, 12, 8, lambda x, y, w, h: rgb(mix(0xD8FFE0, 0x2EFF54, min(1.0, math.hypot(x - w * 0.4, y - h * 0.4) / (w * 0.48)))), picture=True)
swatch("bore", 12, 6, 14, 8, bore_crown, picture=True)
swatch("flame", 14, 6, 16, 8, lambda x, y, w, h: rgb(mix(0xFFF6C0, 0xFF7A10, min(1.0, math.hypot(x - w * 0.5, y - h * 0.5) / (w * 0.65)))), picture=True)
swatch("pod", 2, 8, 6, 10, brushed(POD_RAMP, horiz=True, bevel=0.10, freq=2))
swatch("pod_panel", 6, 8, 10, 10, pod_panel_tex, picture=True)
swatch("hazard", 10, 8, 14, 10, hazard_tex, picture=True)
swatch("yellow", 14, 8, 16, 10, brushed(YELLOW_RAMP, horiz=True, bevel=0.10, freq=1))
swatch("screen", 6, 10, 8, 12, screen_tex, picture=True)
swatch("seeker_glass", 8, 10, 10, 12, seeker_glass, picture=True)
# Machined silver piezoelectric nose fuse (replaces unused plain_steel slot)
swatch("silver_fuse", 12, 12, 16, 14, brushed(SILVER_FUSE_RAMP, horiz=True, bevel=0.18, freq=2))
png(os.path.join(TEX, "item/rpg7.png"), W, W, atlas)

# ----------------------------------------------------------------------------------------------- elements
FACES = ["north", "east", "south", "west", "up", "down"]
DIRS = {"north": ("x", "y"), "south": ("x", "y"), "east": ("z", "y"), "west": ("z", "y"), "up": ("x", "z"), "down": ("x", "z")}


def uv_for(name, du, dv):
    (u0, v0, u1, v1), picture = SW[name]
    if picture:
        return [u0, v0, u1, v1]
    texel = 16.0 / W
    # 2 texels per voxel (strict crisp Jappa scale), stretched if face exceeds swatch.
    su, sv = min(u1 - u0, max(du * 2.0 * texel, texel)), min(v1 - v0, max(dv * 2.0 * texel, texel))
    ou = rnd.uniform(0, (u1 - u0) - su)
    ov = rnd.uniform(0, (v1 - v0) - sv)
    return [round(u0 + ou, 3), round(v0 + ov, 3), round(u0 + ou + su, 3), round(v0 + ov + sv, 3)]


def B(out, x0, y0, z0, x1, y1, z1, mat, rot=None, emit=False, name=None, **face_mats):
    """A box. mat: swatch for every face; face_mats override per face (None drops a face)."""
    e = OrderedDict()
    if name:
        e["name"] = name
    e["from"] = [round(x0, 4), round(y0, 4), round(z0, 4)]
    e["to"] = [round(x1, 4), round(y1, 4), round(z1, 4)]
    if rot:
        axis, angle, origin = rot
        e["rotation"] = OrderedDict([("angle", angle), ("axis", axis), ("origin", [round(v, 4) for v in origin])])
    if emit:
        e["shade"] = False
        e["light_emission"] = 15
    size = {"x": abs(x1 - x0), "y": abs(y1 - y0), "z": abs(z1 - z0)}
    e["faces"] = OrderedDict()
    for f in FACES:
        m = face_mats.get(f, mat)
        if m is None:
            continue
        a, b = DIRS[f]
        e["faces"][f] = OrderedDict([("uv", uv_for(m, size[a], size[b])), ("texture", "#rpg")])
    out.append(e)
    return e


def rod(out, z0, z1, r, side, cap=None, along=None, cx=BX, cy=BY, name=None, emit=False, caps=(True, True), mark=None):
    """A solid regular octagonal prism along z: four bands through the axis at 0, 90, 45 and -45 degrees, each
    as wide as an octagon side, so their ends make up the octagon's faces exactly. Each band's end caps are
    staggered a hair so the overlapping caps don't z-fight. along: swatch for the faces whose u runs along z
    (east/west), when the material has grain; side covers up/down, whose v runs along z. mark: a picture for
    the two faces of the level band (the octagon's left and right sides)."""
    a = 2 * r * math.tan(math.pi / 8)
    cap = cap or side
    ew = along or side
    for k, (angle, w, h) in enumerate([(0, r, a / 2), (0, a / 2, r), (45, r, a / 2), (-45, r, a / 2)]):
        d = 0.01 * k
        faces = dict(east=ew, west=ew, up=side, down=side,
                     north=cap if caps[0] else None, south=cap if caps[1] else None)
        if mark and k == 0:
            faces.update(east=mark, west=mark)
        B(out, cx - w, cy - h, z0 + d, cx + w, cy + h, z1 - d, side, emit=emit,
          rot=("z", angle, (cx, cy, z0)) if angle else None, name=(name if k == 0 else None), **faces)


def steps(out, profile, side, cap=None, along=None, **kw):
    """Stacked rods: profile is a list of (z0, z1, radius)."""
    for z0, z1, r in profile:
        rod(out, z0, z1, r, side, cap=cap, along=along, **kw)


# --- the launcher ---------------------------------------------------------------------------------------------
tube, trigger = [], []   # what the two Weapon Station parts are made of; the launcher is both

rod(tube, -2.0, -1.0, 1.2, "steel_worn", cap="steel_dark", name="muzzle_ring")
rod(tube, -1.0, 6.0, 1.0, "steel", name="front_tube")
for z0, z1 in ((6.0, 6.5), (13.0, 13.5), (19.5, 20.0), (26.0, 26.5)):
    rod(tube, z0, z1, 1.68, "steel_dark", name="clamp")
# Wooden heat guards fore and aft of the trigger group; the grain runs along the tube.
rod(tube, 6.5, 13.0, 1.55, "wood_v", cap="wood_end", along="wood_u", name="front_heat_guard")
rod(tube, 20.0, 26.0, 1.55, "wood_v", cap="wood_end", along="wood_u", name="rear_heat_guard")
rod(tube, 13.5, 19.5, 1.05, "steel", name="mid_tube")
rod(tube, 26.5, 28.0, 1.0, "steel", name="rear_tube")
# The flared venturi that vents the booster's blast out the back.
steps(tube, [(28.0, 28.8, 1.15), (28.8, 29.6, 1.35), (29.6, 30.4, 1.6), (30.4, 31.2, 1.85), (31.2, 31.9, 2.05)],
      "steel", cap="steel_dark", name="venturi")
# Dark bores at either end, as stickers just off the end faces.
for z, face in ((MUZZLE_Z - 0.03, "north"), (31.93, "south")):
    s = 0.75 if face == "north" else 1.45
    only = {f: None for f in FACES if f != face}
    B(tube, BX - s, BY - s, z, BX + s, BY + s, z + 0.01, "bore", **only)
    B(tube, BX - s, BY - s, z - 0.005, BX + s, BY + s, z + 0.005, "bore", rot=("z", 45, (BX, BY, z)), **only)
# Folding front sight post on the left of the tube's top.
B(tube, 7.0, 9.9, 4.6, 8.0, 10.5, 5.6, "steel_dark", name="front_sight")
B(tube, 7.35, 10.5, 4.95, 7.65, 11.8, 5.25, "steel_dark")
# Sling swivels.
for z in (1.5, 27.0):
    B(tube, 7.8, 7.4, z, 8.2, 8.0, z + 0.9, "steel_dark")
    B(tube, 7.85, 7.1, z - 0.3, 8.15, 7.4, z + 1.2, "steel_dark")

# Trigger group under the middle of the tube: housing, pistol grip raked back, guard and trigger.
B(trigger, 7.25, 6.4, 13.6, 8.75, 8.2, 19.4, "steel_dark", name="trigger_housing")
B(trigger, 7.35, 6.6, 13.4, 8.65, 8.0, 13.6, "steel_worn")
B(trigger, 7.2, 2.6, 16.9, 8.8, 6.6, 19.3, "bakelite_plain", east="bakelite", west="bakelite",
  rot=("x", -16, (8.0, 6.6, 18.1)), name="pistol_grip")
B(trigger, 7.1, 2.4, 16.8, 8.9, 2.7, 19.4, "bakelite_plain", rot=("x", -16, (8.0, 6.6, 18.1)))
B(trigger, 7.7, 5.0, 13.8, 8.3, 5.35, 16.9, "steel_dark", name="trigger_guard")
B(trigger, 7.7, 5.35, 13.8, 8.3, 6.4, 14.15, "steel_dark")
B(trigger, 7.82, 5.5, 15.0, 8.18, 6.4, 15.4, "steel_worn", rot=("x", -12, (8.0, 6.4, 15.2)), name="trigger")
# Hammer spur and safety at the back of the housing.
B(trigger, 7.75, 7.6, 19.4, 8.25, 8.4, 19.9, "steel_worn", name="hammer")
B(trigger, 8.75, 7.0, 17.6, 8.95, 7.5, 18.3, "steel_worn", name="safety")
# Rear iron sight (a leaf) on the left of the top.
B(trigger, 6.8, 9.9, 13.6, 8.0, 10.6, 14.8, "steel_dark", name="rear_sight")
B(trigger, 6.9, 10.6, 14.1, 7.9, 11.4, 14.3, "steel_dark")
# PGO-7 optical sight on a bracket off the left side, its eyepiece toward the shooter.
B(trigger, 5.9, 9.3, 15.2, 7.0, 10.3, 17.6, "steel_dark", name="sight_bracket")
B(trigger, 4.3, 9.8, 13.0, 6.0, 11.7, 19.0, "olive_dark", up="olive_dark", name="pgo7")
B(trigger, 4.5, 9.95, 11.6, 5.8, 11.55, 13.0, "black", north=None, name="pgo7_sunshade")
B(trigger, 4.6, 10.05, 11.75, 5.7, 11.45, 11.77, "glass", **{f: None for f in FACES if f != "north"})
B(trigger, 4.6, 10.0, 19.0, 5.7, 11.5, 20.9, "rubber", name="pgo7_eyecup")
B(trigger, 4.85, 11.7, 15.4, 5.45, 12.3, 16.6, "steel_worn", name="pgo7_turret")
B(trigger, 3.9, 10.4, 15.5, 4.3, 11.1, 16.5, "steel_worn")
B(trigger, 5.95, 11.2, 17.4, 6.25, 11.6, 18.2, "black", name="pgo7_lamp")

LAUNCHER = tube + trigger

# --- PG-7 rockets ---------------------------------------------------------------------------------------------


def rocket(homing, flight=False, front_only=False):
    """A PG-7: piezo-fuzed HEAT warhead, sustainer motor, paper booster cartridge and folded tail fins. The homing
    one swaps the fuze for a seeker dome with canards and wears a yellow band. front_only: just what sticks out
    of the muzzle when seated."""
    out = []
    if homing:
        steps(out, [(-15.9, -15.4, 0.7), (-15.4, -14.8, 1.1)], "seeker_glass", name="seeker")
        B(out, BX - 0.25, BY - 0.25, -15.94, BX + 0.25, BY + 0.25, -15.92, "glow_red", emit=True,
          **{f: None for f in FACES if f != "north"})
        steps(out, [(-14.8, -14.4, 1.3)], "steel_worn")
        steps(out, [(-14.4, -13.4, 1.5), (-13.4, -12.4, 1.72), (-12.4, -11.3, 1.9), (-11.3, -10.6, 2.02)], "olive")
        for k in range(4):
            B(out, BX - 0.08, BY + 1.5, -13.6, BX + 0.08, BY + 2.9, -12.4, "steel_dark",
              rot=("z", 45 + 90 * k, (BX, BY, -13.0)), name="canard" if k == 0 else None)
    else:
        rod(out, -16.0, -15.3, 0.34, "silver_fuse", cap="silver_fuse", name="fuze")
        rod(out, -15.3, -15.0, 0.48, "silver_fuse", cap="silver_fuse", name="fuze_collar")
        steps(out, [(-15.0, -14.5, 0.62), (-14.5, -13.7, 0.85), (-13.7, -12.9, 1.15), (-12.9, -12.1, 1.45),
                    (-12.1, -11.3, 1.75), (-11.3, -10.6, 1.98)], "olive", name="nose")
    rod(out, -10.6, -8.0, 2.1, "olive", mark="stencil", name="warhead")
    if homing:
        rod(out, -9.95, -9.25, 2.17, "yellow", name="homing_band")
    else:
        rod(out, -10.25, -9.7, 2.15, "yellow", name="warhead_stencil_ring")
    steps(out, [(-8.0, -7.4, 1.75), (-7.4, -6.8, 1.35), (-6.8, -6.3, 1.0)], "olive_dark")
    rod(out, -6.3, MUZZLE_Z - 0.1 if front_only else -2.0, 0.85, "motor", name="sustainer_motor")
    rod(out, -5.4, -4.9, 0.92, "steel_dark")
    if front_only:
        return out
    rod(out, -2.0, 7.8, 0.82, "booster", name="booster")
    # Crisp moisture-seal rings on the kraft-paper booster cartridge.
    for bz in (0.6, 4.2, 7.1):
        rod(out, bz, bz + 0.35, 0.87, "olive_dark", name="booster_ring")
    rod(out, 7.8, 10.6, 0.7, "steel_dark", name="tail")
    rod(out, 10.6, 11.2, 0.5, "black")
    for k in range(4):
        if flight:
            # Sprung out once it's clear of the tube.
            B(out, BX - 0.1, BY + 0.6, 8.4, BX + 0.1, BY + 2.4, 10.8, "steel_worn",
              rot=("z", 45 + 90 * k, (BX, BY, 8.4)), name="fin" if k == 0 else None)
        else:
            # Folded flat round the tail, inside the tube's bore.
            B(out, BX - 0.35, BY + 0.7, 7.6, BX + 0.35, BY + 0.82, 10.4, "steel_worn",
              rot=("z", 45 + 90 * k, (BX, BY, 7.6)), name="fin" if k == 0 else None)
    if flight:
        rod(out, 11.2, 12.4, 0.42, "flame", emit=True, name="exhaust")
    return out


# --- homing guidance module: a seeker pod clamped on top of the front heat guard ---------------------------------
POD_Y, POD_Z = 12.1, 10.0   # pod centre


def pod(with_clamps):
    out = []
    if with_clamps:
        for z in (7.9, 11.5):
            rod(out, z, z + 0.6, 1.62, "steel_dark", name="pod_strap")
    B(out, 6.9, 10.55, 7.6, 9.1, 11.0, 12.6, "steel_dark", name="pod_mount")
    B(out, 6.7, 11.0, 7.0, 9.3, 13.2, 13.0, "pod", east="pod_panel", west="pod_panel", south="pod", name="pod_body")
    B(out, 6.95, 13.2, 7.3, 9.05, 13.5, 12.7, "pod")
    rod(out, 6.0, 7.0, 0.95, "pod", cy=POD_Y, name="pod_seeker")
    rod(out, 5.8, 6.0, 0.75, "seeker_glass", cy=POD_Y)
    B(out, 7.75, POD_Y - 0.25, 5.76, 8.25, POD_Y + 0.25, 5.79, "glow_red", emit=True, **{f: None for f in FACES if f != "north"})
    # Facing the shooter: a status display and a ready light.
    B(out, 7.2, 11.4, 13.0, 8.8, 12.9, 13.03, "screen", emit=True, **{f: None for f in FACES if f != "south"})
    B(out, 8.9, 12.95, 13.0, 9.15, 13.15, 13.03, "glow_green", emit=True, **{f: None for f in FACES if f != "south"})
    B(out, 9.0, 13.5, 12.0, 9.2, 15.0, 12.2, "black", name="antenna")
    B(out, 8.95, 15.0, 11.95, 9.25, 15.3, 12.25, "steel_worn")
    B(out, 9.3, 11.3, 8.0, 9.32, 11.9, 10.4, "hazard", **{f: None for f in FACES if f != "east"})
    if with_clamps:
        # Cable down the right side into the trigger housing.
        B(out, 8.75, 7.8, 13.1, 9.0, 11.0, 13.4, "black", name="pod_cable")
    return out


POD = pod(True)

# ----------------------------------------------------------------------------------------------- checks + output


def check(name, elements):
    fights = zfight_check(elements)
    if fights:
        for f in fights:
            print("z-fight:", name, f)
        raise SystemExit(name + " has z-fighting")
    for e in elements:
        for v in e["from"] + e["to"]:
            assert -16 <= v <= 32, (name, e)


def write(path, obj):
    with open(path, "w") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def euler_xyz(m):
    """Degrees (x, y, z) with Rx * Ry * Rz == m, the order item display rotations are applied in."""
    b = math.asin(max(-1.0, min(1.0, m[0][2])))
    a = math.atan2(-m[1][2], m[2][2])
    c = math.atan2(-m[0][1], m[0][0])
    return [round(math.degrees(v), 2) for v in (a, b, c)]


def look(muzzle, top):
    """A display rotation turning the muzzle (model -z) and the top (model +y) to these screen directions."""
    f = [-v for v in muzzle]
    up = top
    side = [up[1] * f[2] - up[2] * f[1], up[2] * f[0] - up[0] * f[2], up[0] * f[1] - up[1] * f[0]]
    return euler_xyz([[side[i], up[i], f[i]] for i in range(3)])


def centred(rotation, scale, centre, lift=0.0):
    """Translation (pixels) that puts the model's centre at the middle of the slot after rotation and scale."""
    rx, ry, rz = (math.radians(v) for v in rotation)
    def rmx(a): return [[1, 0, 0], [0, math.cos(a), -math.sin(a)], [0, math.sin(a), math.cos(a)]]
    def rmy(a): return [[math.cos(a), 0, math.sin(a)], [0, 1, 0], [-math.sin(a), 0, math.cos(a)]]
    def rmz(a): return [[math.cos(a), -math.sin(a), 0], [math.sin(a), math.cos(a), 0], [0, 0, 1]]
    def mul(p, q): return [[sum(p[i][k] * q[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    m = mul(mul(rmx(rx), rmy(ry)), rmz(rz))
    c = [v - 8 for v in centre]
    return [round(-sum(m[i][k] * c[k] for k in range(3)) * scale + (lift if i == 1 else 0), 3) for i in range(3)]


def display(rot, tr, sc):
    return OrderedDict([("rotation", rot), ("translation", tr), ("scale", [sc, sc, sc])])


def bounds_centre(elements):
    lo = [min(e["from"][a] for e in elements) for a in range(3)]
    hi = [max(e["to"][a] for e in elements) for a in range(3)]
    return [(lo[a] + hi[a]) / 2 for a in range(3)]


S2 = math.sqrt(0.5)
# Inventory icons lie on the diagonal, left side up (the PGO-7's side), muzzle to the upper left.
DIAGONAL = look([-S2, S2, 0], [S2, S2, 0])

# First person: on the right shoulder, the tube running straight ahead (mirrored in GunDisplay).
FP = display([0, -7, 0], [-1.4, 3.3, -1.0], 0.65)
# Third person: solved for the shouldered arm pose in LauncherAnimation (right arm forward, turned in 0.08 rad and
# raised 0.05 rad above level), so the rear heat guard rests on top of the right shoulder.
TP = display([2.86, -4.58, 0], [1.0, 0.95, 1.49], 0.58)


def item_displays(elements, gui_scale, extra=None):
    """elements: everything the item can show, so it stays centred with a warhead seated and the pod fitted."""
    c = bounds_centre(elements)
    d = OrderedDict([
        ("thirdperson_righthand", TP), ("thirdperson_lefthand", TP),
        ("firstperson_righthand", FP), ("firstperson_lefthand", FP),
        ("gui", display(DIAGONAL, centred(DIAGONAL, gui_scale, c), gui_scale)),
        ("ground", display([0, 0, 0], centred([0, 0, 0], gui_scale * 0.7, c, 2.0), gui_scale * 0.7)),
        ("fixed", display(DIAGONAL, centred(DIAGONAL, gui_scale, c), gui_scale)),
    ])
    if extra:
        d.update(extra)
    return d


def model(elements, displays=None, parent=None):
    m = OrderedDict([("credit", "tomyen rpg7 — generated by tools/gen_rpg.py"), ("texture_size", [W, W])])
    if parent:
        m["parent"] = parent
    m["textures"] = OrderedDict([("rpg", "tomyen:item/rpg7"), ("particle", "tomyen:item/rpg7")])
    if displays:
        m["display"] = displays
    m["elements"] = elements
    return m


def ref(path):
    return {"type": "minecraft:model", "model": "tomyen:item/" + path}


EMPTY = {"type": "minecraft:empty"}

check("rpg7", LAUNCHER)
write(os.path.join(MODELS, "rpg7.json"), model(LAUNCHER, item_displays(LAUNCHER + rocket(True, front_only=True) + POD, 0.4)))
for name, homing in (("pg7", False), ("pg7_homing", True)):
    front = rocket(homing, front_only=True)
    check("rpg7_" + name, front)
    write(os.path.join(MODELS, "rpg7_warhead_" + name + ".json"), model(front, parent="tomyen:item/rpg7"))
check("rpg7_pod", POD)
write(os.path.join(MODELS, "rpg7_seeker.json"), model(POD, parent="tomyen:item/rpg7"))

# Weapon Station parts: the launch tube, and the trigger group with its sight.
for name, elements, scale in (("rpg7_launch_tube", tube, 0.42), ("rpg7_trigger_group", trigger, 0.95)):
    check(name, elements)
    c = bounds_centre(elements)
    write(os.path.join(MODELS, name + ".json"), model(elements, OrderedDict([
        ("gui", display(DIAGONAL, centred(DIAGONAL, scale, c), scale)),
        ("ground", display([0, 0, 0], centred([0, 0, 0], scale * 0.7, c, 2.0), scale * 0.7)),
        ("fixed", display(DIAGONAL, centred(DIAGONAL, scale * 1.2, c), scale * 1.2)),
        ("thirdperson_righthand", display([0, 0, 0], centred([0, 0, 0], scale * 0.8, c, 2.0), scale * 0.8)),
        ("firstperson_righthand", display([0, -8, 0], centred([0, -8, 0], scale * 0.8, c, 3.0), scale * 0.8)),
    ])))
    write(os.path.join(ITEMS, name + ".json"), {"model": ref(name)})

# Rockets: held like a stick of TNT, on the diagonal in the inventory.
for name, homing in (("pg7_rocket", False), ("pg7_homing_rocket", True)):
    held = rocket(homing)
    check(name, held)
    c = bounds_centre(held)
    s = 0.55
    hand = OrderedDict([("rotation", [0, 90, -30]), ("translation", centred([0, 90, -30], 0.5, c, 3.0)), ("scale", [0.5] * 3)])
    write(os.path.join(MODELS, name + ".json"), model(held, OrderedDict([
        ("gui", display(DIAGONAL, centred(DIAGONAL, s, c), s)),
        ("ground", display([0, 0, 0], centred([0, 0, 0], 0.4, c, 2.0), 0.4)),
        ("fixed", display(DIAGONAL, centred(DIAGONAL, 0.7, c), 0.7)),
        ("thirdperson_righthand", display([0, 90, -30], centred([0, 90, -30], 0.45, c, 2.0), 0.45)),
        ("thirdperson_lefthand", display([0, 90, -30], centred([0, 90, -30], 0.45, c, 2.0), 0.45)),
        ("firstperson_righthand", hand), ("firstperson_lefthand", hand),
    ])))
    flying = rocket(homing, flight=True)
    check(name + "_flight", flying)
    write(os.path.join(MODELS, name + "_flight.json"), model(flying, parent="tomyen:item/" + name))
    # The projectile renders a copy carrying tomyen:rocket_in_flight, which picks the fins-out model.
    write(os.path.join(ITEMS, name + ".json"), {"model": OrderedDict([
        ("type", "minecraft:condition"), ("property", "minecraft:has_component"), ("component", "tomyen:rocket_in_flight"),
        ("on_true", ref(name + "_flight")), ("on_false", ref(name))])})

# PRESERVED: homing_guidance_module was already overhauled with a bespoke Jappa atlas; do NOT overwrite!
# module = pod(False)
# check("homing_guidance_module", module)
# write(os.path.join(MODELS, "homing_guidance_module.json"), ...)
# write(os.path.join(ITEMS, "homing_guidance_module.json"), ...)
print("skipping homing_guidance_module (bespoke Jappa overhaul preserved)")


# The launcher: its body, then whichever warhead is seated (or being seated, which the reload animation shows
# through tomyen:gun_animation: 1 a PG-7, 2 a homing one, 3 a napalm one), then the seeker pod if the module is fitted.
def warhead(rocket_id, path):
    return {"when": rocket_id, "model": ref(path)}


write(os.path.join(ITEMS, "rpg7.json"), {"model": OrderedDict([("type", "minecraft:composite"), ("models", [
    ref("rpg7"),
    OrderedDict([
        ("type", "minecraft:select"), ("property", "minecraft:component"), ("component", "tomyen:loaded_rocket"),
        ("cases", [warhead("tomyen:pg7_rocket", "rpg7_warhead_pg7"), warhead("tomyen:pg7_homing_rocket", "rpg7_warhead_pg7_homing"),
                   warhead("tomyen:pg7_napalm_rocket", "rpg7_warhead_pg7_napalm")]),
        ("fallback", OrderedDict([
            ("type", "minecraft:range_dispatch"), ("property", "tomyen:gun_animation"),
            ("entries", [{"threshold": 0.5, "model": ref("rpg7_warhead_pg7")},
                         {"threshold": 1.5, "model": ref("rpg7_warhead_pg7_homing")},
                         {"threshold": 2.5, "model": ref("rpg7_warhead_pg7_napalm")}]),
            ("fallback", EMPTY)]))]),
    OrderedDict([
        ("type", "minecraft:condition"), ("property", "minecraft:has_component"), ("component", "tomyen:guidance_attachment"),
        ("on_true", ref("rpg7_seeker")), ("on_false", EMPTY)]),
])])})




def napalm_rocket(flight=False, front_only=False):
    """The napalm PG-7, kept plain: square-section stages laid out along the bore where a PG-7's are (so it seats and
    loads the same), a maroon incendiary warhead with an orange band, and crossed tail fins."""
    out = []
    B(out, BX - 0.9, BY - 0.9, -16.0, BX + 0.9, BY + 0.9, -14.4, "napalm_dark", name="nose")
    B(out, BX - 1.5, BY - 1.5, -14.4, BX + 1.5, BY + 1.5, -12.6, "napalm")
    B(out, BX - 2.1, BY - 2.1, -12.6, BX + 2.1, BY + 2.1, -8.0, "napalm", name="warhead")
    B(out, BX - 2.15, BY - 2.15, -10.5, BX + 2.15, BY + 2.15, -9.7, "napalm_band", north=None, south=None, name="band")
    B(out, BX - 1.2, BY - 1.2, -8.0, BX + 1.2, BY + 1.2, -6.3, "napalm_dark")
    B(out, BX - 0.85, BY - 0.85, -6.3, BX + 0.85, BY + 0.85, MUZZLE_Z - 0.1 if front_only else -2.0, "plain_motor",
      name="sustainer_motor")
    if front_only:
        return out
    B(out, BX - 0.8, BY - 0.8, -2.0, BX + 0.8, BY + 0.8, 7.8, "plain_booster", name="booster")
    B(out, BX - 0.6, BY - 0.6, 7.8, BX + 0.6, BY + 0.6, 10.6, "plain_steel", name="tail")
    # Sprung out in flight; folded inside the bore before.
    span = 2.4 if flight else 0.75
    B(out, BX - span, BY - 0.1, 8.4, BX + span, BY + 0.1, 10.6, "plain_steel", rot=("z", 45, (BX, BY, 8.4)), name="fins")
    B(out, BX - 0.1, BY - span, 8.42, BX + 0.1, BY + span, 10.58, "plain_steel", rot=("z", 45, (BX, BY, 8.4)))
    if flight:
        B(out, BX - 0.42, BY - 0.42, 10.6, BX + 0.42, BY + 0.42, 12.4, "flame", emit=True, name="exhaust")
    return out


# PRESERVED: pg7_napalm_rocket* and rpg7_warhead_pg7_napalm.json were already overhauled with bespoke Jappa atlases;
# do NOT overwrite them!
print("skipping pg7_napalm_rocket* and rpg7_warhead_pg7_napalm (bespoke Jappa overhaul preserved)")

# ----------------------------------------------------------------------------------------------- PGO-7 reticle
def reticle(size=512):
    """The PGO-7's view: a range scale of chevrons (2 to 5 hundred metres) down the middle, a lead scale across,
    and the stadiametric rangefinder curve in the lower left, etched black on amber-tinted glass. Like scope.png,
    clear inside the eyepiece and black round it."""
    px = [(0, 0, 0, 0)] * (size * size)
    c = size / 2
    rad = size * 0.46
    lines = []   # (x0, y0, x1, y1, half-width) in units of the radius, y down

    def seg(x0, y0, x1, y1, w=0.006):
        lines.append((x0, y0, x1, y1, w))
    for k, y in enumerate((-0.02, 0.1, 0.22, 0.34)):
        seg(-0.06, y + 0.05, 0.0, y, 0.007)
        seg(0.0, y, 0.06, y + 0.05, 0.007)
    seg(0.0, -0.75, 0.0, -0.08, 0.004)
    for x in (-0.6, -0.45, -0.3, -0.15, 0.15, 0.3, 0.45, 0.6):
        seg(x, 0.0, x, -0.05 if abs(x) in (0.3, 0.6) else -0.03, 0.005)
    seg(-0.66, 0.0, -0.12, 0.0, 0.004)
    seg(0.12, 0.0, 0.66, 0.0, 0.004)
    # Rangefinder: a dashed curve from upper right to lower left over a baseline.
    pts = [(-0.58 + t * 0.42, 0.52 - 0.2 * (1 - (1 - t) ** 2)) for t in [i / 10 for i in range(11)]]
    for (x0, y0), (x1, y1) in zip(pts, pts[1:]):
        seg(x0, y0, x1, y1, 0.005)
    seg(-0.58, 0.52, -0.16, 0.52, 0.005)
    for i in range(7):
        x = -0.58 + i * 0.07
        seg(x, 0.52, x, 0.56, 0.004)

    def dist(px_, py_, l):
        x0, y0, x1, y1, w = l
        dx, dy = x1 - x0, y1 - y0
        t = max(0.0, min(1.0, ((px_ - x0) * dx + (py_ - y0) * dy) / (dx * dx + dy * dy or 1)))
        return math.hypot(px_ - x0 - t * dx, py_ - y0 - t * dy) - w
    for y in range(size):
        for x in range(size):
            u, v = (x + 0.5 - c) / rad, (y + 0.5 - c) / rad
            r = math.hypot(u, v)
            if r > 1.0:
                px[y * size + x] = (0, 0, 0, 255)
                continue
            # Dark vignette toward the edge of the eyepiece, a faint amber tint inside.
            edge = max(0.0, (r - 0.8) / 0.2)
            a = int(40 + 215 * edge ** 1.5)
            col = mix(0x2A1E08, 0x000000, edge)
            d = min(dist(u, v, l) for l in lines) if r < 0.8 else 1.0
            if d < 0.0:
                col, a = 0x050505, 255
            elif d < 0.004:
                col, a = 0x050505, max(a, int(255 * (1 - d / 0.004)))
            px[y * size + x] = ((col >> 16) & 255, (col >> 8) & 255, col & 255, a)
    png(os.path.join(TEX, "misc/pgo7_scope.png"), size, size, px)


reticle()
print(f"rpg7: {len(LAUNCHER)} elements, pod {len(POD)}, rocket {len(rocket(False))}/{len(rocket(True))}")
