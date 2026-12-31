"""Builds the homemade Scavenger-tier guns (Pipe Pistol, Pipe Rifle, Blunderbuss, Junk Repeater) and their ammo: one
shared texture atlas, each gun at rest plus six frames of its moving part (the pistol's striker, the rifle's bolt, the
blunderbuss's ramrod, the repeater's charging lever), chosen by tomyen:gun_animation (1-6, see ShotgunAnimation), a muzzle
flash layer, flat inventory sprites for the Crude Round and Scrap Shell, and the small 3D rounds the client draws in
the hand while loading (and flying out of the port).

Art: scavenged junk built from clearly separate parts in two families of material. Wood (vanilla oak, spruce and dark
oak plank colours) carries a few deliberate grain lines along each part, a lighter top edge, and darker end grain on
cut faces. Metal is shaded as metal: pipes are octagons whose faces step from a bright top through a mid tone to a dark
underside, plates and fittings get a crisp highlight line along their top edge, and each gun mixes galvanised pipe,
blued or dark iron, copper or brass, with rust on the joints of the crudest. No noise anywhere: every texel is placed.

Every swatch's UV cut starts at its top-left corner, so a part's top edge always gets the swatch's first row (the
highlight) and grain or wrap lines land in the same places on every face. check_overlaps() looks for z-fighting in
world space (after element rotations), which catches coplanar faces of parts rotated about different pivots too.

Model space is in pixels: the bore runs along z at x = 8 with the muzzle toward -z, +x is the gun's right. GunDisplay,
GunHands and ShotgunAnimation mirror the display transforms, grip points and part positions printed at the end; the
redesign kept every one of them, so client/shoddy/ShoddyGunClient.java needs no change.

Usage: python3 tools/gen_shoddy.py src/main/resources/assets/tomyen [--preview out.png]"""
import math, os, sys

sys.path.insert(0, os.path.dirname(__file__))
from gunkit import (Kit, check, move, rotate, rx, write, model, ref, range_dispatch, display, display_matrix, placed, centred,
                    bounds, bounds_centre, flash_models, with_flash, sprite, png, element_rotation, mul, apply, ry, IDENTITY)

ARGS = sys.argv[1:]
PREVIEW = None
if "--preview" in ARGS:
    i = ARGS.index("--preview")
    PREVIEW = ARGS[i + 1]
    del ARGS[i:i + 2]
ASSETS = ARGS[0]
TEX = os.path.join(ASSETS, "textures")
MODELS, ITEMS = os.path.join(ASSETS, "models/item"), os.path.join(ASSETS, "items")

FRAMES = 6
# Where long guns put the shooting hand in first person (the M4's grip point, item space pixels), and pistols (the Glock's).
FP_RIFLE_GRIP = (-0.022 * 16, 0.119 * 16, 0.156 * 16)
FP_PISTOL_GRIP = (-0.020 * 16, 0.131 * 16, -0.181 * 16)
TP_GRIP_TARGET = (0.0, 1.01 + 0.65 * (4.507 - 8), -1.23 + 0.65 * (12.2 - 8))

# ============================================================================================================ palette

# Metal ramps, 6-tone hue-shifted (specular, highlight, light, mid, low, deep shadow) in authentic Mojang Jappa style.
RAMPS = {
    # Cool blue-slate oxidized galvanized plumbing steel with crisp steel-cyan specular
    "pipe":   (0xE8F0F6, 0xC8D4DF, 0x9EABB8, 0x798694, 0x566270, 0x3A4350),
    # Forged blued gunmetal with rich navy-indigo shadows and crisp sky-steel edges
    "blue":   (0xAEBFD9, 0x7D90B0, 0x586985, 0x414F68, 0x2D384C, 0x1D2534),
    # Dark wrought / cast iron with cool violet-charcoal shadows
    "iron":   (0x9FA3AE, 0x777A84, 0x5A5C65, 0x44454E, 0x31323A, 0x212228),
    # Flaking oxidized rust: warm ochre edge -> terracotta -> sienna -> deep oxblood
    "rust":   (0xE5A362, 0xCA7B3E, 0xA4512B, 0x7F381E, 0x5D2716, 0x3E180D),
    # Warm hammered copper: peach-rose glint -> rich penny -> dark umber-maroon
    "copper": (0xF9BE9F, 0xE6926D, 0xC76B48, 0x9E4F33, 0x733622, 0x4E2215),
    # Tarnished brass: champagne-gold highlight -> warm honey -> deep bronze-olive
    "brass":  (0xF9E9A6, 0xE2C165, 0xBE943F, 0x956E2A, 0x6B4D1C, 0x473110),
    # Skullcrane brushed aluminum-steel housing
    "servo":  (0xD8E2EB, 0xB2BFC9, 0x84919C, 0x606C77, 0x444E58, 0x2E353D),
    # Scuffed charcoal-indigo recoil rubber
    "rubber": (0x6B6F7A, 0x545762, 0x41434C, 0x32333B, 0x24252B, 0x191A1F),
    # Bright tinplate (tin can magazine)
    "tin":    (0xF5F8FA, 0xDCE3E8, 0xB8C3CC, 0x8F9BA6, 0x67727D, 0x454E58),
}
VERDIGRIS = (0x7DB8A6, 0x538F7F, 0x356458)  # subtle copper/brass oxidation flecks

# Salvaged timber palettes (7 tones darkest->lightest, hue-shifted: cool umber shadow -> warm honey highlight)
WOODS = {
    "oak":      ((0x48311C, 0x5C3F23, 0x72502C, 0x8A6238, 0xA17545, 0xB78A55, 0xCCA168), 1.0),
    "spruce":   ((0x3B2514, 0x4C311B, 0x603F23, 0x744D2B, 0x885C34, 0x9D6E41, 0xB28252), 1.02),
    "dark_oak": ((0x27170C, 0x342011, 0x442A17, 0x56361E, 0x684327, 0x7C5131, 0x91633E), 1.08),
}
# Wraps: (specular, highlight, body, shadow)
WRAPS = {
    "tape_red":   (0xDF6A58, 0xC44438, 0x9E2D26, 0x6E1B18),  # weathered crimson cloth/duct tape
    "tape_black": (0x5E6370, 0x40444F, 0x2B2D35, 0x1A1C22),  # scuffed charcoal friction/duct tape
    "string":     (0xE8D8B5, 0xD2BE94, 0xB49D72, 0x85714E),  # braided hemp twine
    "wire":       (0xF9BE9F, 0xDE8862, 0xB55F3D, 0x763721),  # wound bare copper wire
    "spring":     (0xEDF3F8, 0xB9C5D0, 0x7B8793, 0x3F4852),  # high-contrast coiled steel spring
    "cable":      (0xF25C43, 0xD13322, 0x9F1E14, 0x66120C),  # braided red servo cable
}
# Wrap lines across each turn: tape shows overlapping ridge, twine/wire/spring show twist/coil.
WRAP_PERIOD = {"tape_red": (0, 1, 2, 2, 2, 3), "tape_black": (0, 1, 2, 2, 2, 3), "string": (0, 1, 2, 3),
               "wire": (0, 1, 2, 3), "spring": (0, 1, 2, 3), "cable": (0, 1, 2, 2)}
PAPER = 0xD8D0B8
LENS, LENS_HOT, LENS_DARK = 0xD61A1E, 0xFFB399, 0x8A0D10
BLACK = 0x0E1014
# The ammo keeps its old colours (and the Crude Round and Scrap Shell sprites with it).
PIPE, PIPE_DARK = 0x8F959B, 0x676D73
IRON, IRON_DARK = 0x565A60, 0x3C3F44
TAPE = 0x34363A
COPPER, COPPER_DARK = 0xC07345, 0x8E5233


def lift(hx, k):
    return sum(min(255, int(((hx >> s) & 255) * k)) << s for s in (16, 8, 0))


def _hash(a, b, seed=0):
    """Deterministic integer hash for intentional hand-placed texture marks (never random static noise)."""
    n = (a * 374761393 + b * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return (n ^ (n >> 16)) & 0xFFFF


class Atlas(Kit):
    """Shared 256x256 Mojang Jappa scrap atlas: swatches shelf-packed in texels, UV cuts starting at the swatch's
    top-left corner so highlight edges and grain direction always land consistently. Flat colours sit inside a padded
    6x6 block so mipmapping never bleeds a neighbour in."""

    def __init__(self):
        super().__init__("shoddy", "item/shoddy_guns", seed=4040, size=256)
        self.skyline = [0] * self.size

    def add(self, name, w, h, f, picture=False):
        """Paints swatch name (w x h texels, f(i, j) -> colour) at the lowest free spot (skyline packer)."""
        assert name not in self.sw, name
        # Align X to 4px boundary for clean packing.
        y, x = min((max(self.skyline[x:x + w]), x) for x in range(0, self.size - w + 1, 4))
        assert y + h <= self.size, ("atlas full", name, y, h)
        for i in range(x, x + w):
            self.skyline[i] = y + h
        for j in range(h):
            for i in range(w):
                c = f(i, j)
                self.atlas[(y + j) * self.size + x + i] = c if isinstance(c, tuple) else self.rgb(c)
        t = 16.0 / self.size
        self.sw[name] = ((x * t, y * t, (x + w) * t, (y + h) * t), picture)

    def flat(self, name, hx):
        self.add(name, 6, 6, lambda i, j: hx, picture=True)
        (u0, v0, u1, v1), _ = self.sw[name]
        t = 16.0 / self.size
        self.sw[name] = ((u0 + 2 * t, v0 + 2 * t, u1 - 2 * t, v1 - 2 * t), True)

    def uv(self, name, du, dv):
        (u0, v0, u1, v1), picture = self.sw[name]
        if picture:
            return [round(u0, 4), round(v0, 4), round(u1, 4), round(v1, 4)]
        t = 16.0 / self.size
        # 4 texels per model voxel at 256x256, clamped cleanly to swatch bounds.
        su = min(u1 - u0, max(du * 4 * t, 2 * t))
        sv = min(v1 - v0, max(dv * 4 * t, 2 * t))
        return [round(u0, 4), round(v0, 4), round(u0 + su, 4), round(v0 + sv, 4)]


K = Atlas()
CLEAR = (0, 0, 0, 0)


def _metal_plate_fn(ramp, seed=1, weathered=True, vertical=False):
    """Painterly Mojang Jappa metal swatch with soft bevels, diagonal sheen, brushed grain, and deliberate rust/patina."""
    sp, hi, lt, md, lo, dk = RAMPS[ramp]
    r_md, r_lo = RAMPS["rust"][2], RAMPS["rust"][4]
    max_u, max_v = 24, 16

    def f(i, j):
        u, v = (j, i) if vertical else (i, j)
        # Soft 1-step beveled top highlight & lower shadow (never harsh black borders)
        if v == 0:
            return sp if (u % 7 != 3) else hi
        if v == 1:
            return hi if (u % 5 != 2) else lt
        if v == max_v - 1:
            return dk if (u % 6 != 4) else lo
        if v == max_v - 2:
            return lo if ((u + v) % 4 != 0) else dk
        # Crisp diagonal brushed metallic specular band
        diag = (u + v * 2) % 20
        if diag in (2, 3):
            c = hi
        elif diag in (4, 11):
            c = lt
        elif diag in (15, 16):
            c = lo
        else:
            streak = (v * 3 + (u // 5)) % 7
            c = lt if streak == 0 else lo if streak == 5 else md
        if ramp in ("pipe", "tin"):
            h = _hash(u // 3, v // 2, seed)
            if h % 17 == 0 and c == md:
                c = lt
            elif h % 19 == 0 and c == lt:
                c = hi
            elif h % 23 == 0 and c == md:
                c = lo
        if ramp in ("copper", "brass", "iron"):
            h = _hash(u // 2, v // 2, seed + 5)
            if h % 13 == 0 and (u % 2 == 0 and v % 2 == 0):
                c = hi if ramp != "iron" else lt
            elif h % 15 == 0 and (u % 2 == 1 and v % 2 == 1):
                c = lo
        if weathered and ramp in ("pipe", "iron", "blue"):
            h = _hash(u, v, seed + 11)
            if (u < 3 or u > max_u - 4 or v > max_v - 4) and h % 19 == 0:
                c = r_md
            elif (u < 2 or v > max_v - 3) and h % 29 == 0:
                c = r_lo
        if weathered and ramp == "copper":
            h = _hash(u, v, seed + 17)
            if (v in (2, max_v - 3) or u in (1, max_u - 2)) and h % 13 == 0:
                c = VERDIGRIS[1]
        return c
    return f


def _tube_fn(ramp, tone_idx, along_u=True, threaded=False, seed=1):
    """Smooth brushed longitudinal pipe/barrel swatch for one octagonal cylinder facet (tone_idx 0=hi .. 4=dk)."""
    cols = RAMPS[ramp]
    hi, lt, md, lo, dk = cols[0], cols[1], cols[2], cols[3], cols[4]
    deep = cols[5]
    base_hi = cols[max(0, tone_idx)]
    base = cols[min(5, tone_idx + 1)]
    base_lo = cols[min(5, tone_idx + 2)]
    r_md, r_lo = RAMPS["rust"][2], RAMPS["rust"][4]

    def f(i, j):
        along, across = (i, j) if along_u else (j, i)
        if threaded:
            phase = along % 4
            if phase == 0:
                c = base_hi
            elif phase == 1:
                c = base
            elif phase == 2:
                c = base_lo
            else:
                c = deep if tone_idx >= 3 else lo
            if ramp in ("rust", "iron") and _hash(along, across, seed + 31) % 13 == 0:
                c = r_md if phase < 2 else r_lo
            return c
        # Smooth brushed longitudinal sheen (continuous bands, zero blocky camo blotches!)
        diag = (along + across * 3) % 16
        if tone_idx <= 1 and diag in (2, 3, 4):
            c = base_hi
        elif tone_idx <= 2 and diag in (5, 11):
            c = base_hi if across % 2 == 0 else base
        elif diag in (14, 15):
            c = base_lo
        else:
            c = base
        # Crisp machined highlight streak running gently along upper pipe facets
        if across == 1 and (along % 18 in (2, 3, 4, 5, 6, 7)):
            c = base_hi if tone_idx > 0 else hi
        # Soft joint seam shadow only on iron/rust (subtle warm patina ring on brass!)
        if along == 0:
            c = base if ramp == "brass" else base_lo
        elif along == 1 and tone_idx <= 1:
            c = base_hi
        # Very subtle material character accents (never noisy!)
        h = _hash(along // 3, across, seed + tone_idx * 7)
        if ramp == "pipe":
            if (along < 3 or along > 20) and h % 29 == 0:
                c = r_md
        elif ramp == "rust":
            if h % 11 == 0:
                c = base_hi
            elif h % 13 == 0:
                c = base_lo
        elif ramp == "brass":
            if (along % 6 == 0) and across == 2:
                c = base_hi
            elif h % 37 == 0 and tone_idx >= 2:
                c = VERDIGRIS[2]
        elif ramp == "blue":
            if h % 23 == 0 and tone_idx <= 2:
                c = hi
        return c
    return f


for idx, (ramp, cols) in enumerate(RAMPS.items()):
    sp, hi, lt, md, lo, dk = cols
    for tone, hx in zip(("hi", "lt", "md", "lo", "dk"), (hi, lt, md, lo, dk)):
        K.flat(f"{ramp}_{tone}", hx)
    K.add(f"{ramp}_side", 24, 16, _metal_plate_fn(ramp, seed=10 + idx * 13, weathered=True, vertical=False))
    K.add(f"{ramp}_top", 16, 24, _metal_plate_fn(ramp, seed=20 + idx * 13, weathered=True, vertical=True))
    for ti, tname in enumerate(("hi", "lt", "md", "lo", "dk")):
        K.add(f"{ramp}_tube_{tname}_u", 24, 4, _tube_fn(ramp, ti, along_u=True, threaded=False, seed=30 + idx * 19))
        K.add(f"{ramp}_tube_{tname}_v", 4, 24, _tube_fn(ramp, ti, along_u=False, threaded=False, seed=30 + idx * 19))
        if ramp in ("rust", "iron", "brass", "pipe", "copper"):
            K.add(f"{ramp}_thr_{tname}_u", 12, 4, _tube_fn(ramp, ti, along_u=True, threaded=True, seed=50 + idx * 19))
            K.add(f"{ramp}_thr_{tname}_v", 4, 12, _tube_fn(ramp, ti, along_u=False, threaded=True, seed=50 + idx * 19))


def _wood_plank_fn(base, along_u=True, seed=1):
    """Authentic Mojang Jappa weathered salvaged wood grain: soft beveled edge, flowing wavy grain, subtle knot
    tucked off-center, hairline weathering cracks, and warm-to-cool tone variation — zero flat tan rectangles!"""
    # Gentle off-center small knot so butt stocks show natural grain instead of a dark bullseye.
    knots = [(34, 21, 1.8)]

    def f(i, j):
        along, across = (i, j) if along_u else (j, i)
        max_al, max_ac = (48, 32)
        if across == 0:
            return base[6] if (along % 9 != 4) else base[5]
        if across == 1:
            return base[5] if (along % 6 != 2) else base[4]
        if across == max_ac - 1:
            return base[1] if (along % 8 != 3) else base[0]
        if across == max_ac - 2:
            return base[2] if (along % 5 != 1) else base[1]
        deflect = 0.0
        for kx, ky, kr in knots:
            dx, dy = (along - kx) * 0.45, (across - ky)
            dist = math.hypot(dx, dy)
            if dist < kr:
                return base[2] if dist < kr * 0.55 else base[3]
            if dist < kr * 3.2:
                t = 1.0 - dist / (kr * 3.2)
                deflect += (1.0 if dy >= 0 else -1.0) * t * 1.4
        wave = math.sin(along * 0.14 + seed * 1.7 + across * 0.28) * 1.0 + deflect
        gpos = across + wave
        band = int(gpos) % 7
        tone = (4, 5, 3, 4, 2, 3, 4)[band]
        if (along in range(9, 21) and across == 17) or (along in range(29, 39) and across == 6):
            tone = max(1, tone - 2)
        if along in range(10, 20) and across == 16:
            tone = min(6, tone + 1)
        if across == 14 and along % 11 in (0, 1, 2, 3, 4, 5, 6, 7):
            tone = max(1, tone - 1)
        if along == 0:
            tone = max(1, tone - 1)
        h = _hash(along // 3, across, seed + 41)
        if h % 21 == 0 and tone < 5:
            tone += 1
        elif h % 25 == 0 and tone > 2:
            tone -= 1
        return base[tone]
    return f


for idx, (sp, (planks, k)) in enumerate(WOODS.items()):
    base = [lift(c, k) for c in planks]
    K.add(f"{sp}_rows", 48, 32, _wood_plank_fn(base, along_u=True, seed=idx * 11 + 3))
    K.add(f"{sp}_cols", 32, 48, _wood_plank_fn(base, along_u=False, seed=idx * 11 + 7))

    def end_fn(i, j, b=base):
        # 12x12 detailed end-grain with concentric growth rings, radial split check, and dark chamfered rim
        if i in (0, 11) or j in (0, 11):
            return b[1] if (i + j) % 3 != 0 else b[0]
        if i == 1 or j == 1:
            return b[4]
        d = math.hypot(i - 5.5, j - 5.5)
        if abs(i - 5.5) < 0.7 and j > 5:
            return b[0]  # radial drying crack
        if d < 1.1:
            return b[1]
        if 1.8 < d < 2.7 or 3.6 < d < 4.5:
            return b[2]
        return b[3] if (i + j) % 2 == 0 else b[4]
    K.add(f"{sp}_end", 12, 12, end_fn, picture=True)


def _wrap_fn(kind, cols, period, vertical=False):
    """Painterly cloth duct tape, twisted hemp twine, coiled copper wire, or steel spring wrap."""
    sp, hi, md, dk = cols
    n = len(period)

    def f(i, j):
        along, across = (j, i) if vertical else (i, j)
        # Diagonal overlap twist makes wraps look truly wound around the gun instead of flat stripes!
        shift = (across // 3) if kind in ("string", "wire", "spring", "cable") else (across // 6)
        p = period[(along + shift) % n]
        c = (sp, hi, md, dk)[p]
        if kind in ("tape_red", "tape_black"):
            # Crisp woven cloth duct-tape cross-weave + adhesive edge highlight
            if (along + across) % 2 == 0 and p == 2:
                c = hi if _hash(along, across, 7) % 5 == 0 else md
            if across == 0 and p < 3:
                c = sp
            if across == 11:
                c = dk
        elif kind == "string":
            # Twisted 2-ply hemp fiber texture
            if (along * 2 + across) % 4 == 0 and p <= 1:
                c = sp
        elif kind == "wire":
            # Bright specular gleam diagonally across each coil
            if p == 0 and across % 6 in (1, 2):
                c = sp
            elif p == 3:
                c = dk
        elif kind == "spring":
            if p == 0 and (across % 4 in (0, 1)):
                c = sp
        return c
    return f


for kind, cols in WRAPS.items():
    period = WRAP_PERIOD[kind]
    K.add(f"{kind}_cols", 24, 12, _wrap_fn(kind, cols, period, vertical=False))
    K.add(f"{kind}_rows", 12, 24, _wrap_fn(kind, cols, period, vertical=True))
    K.flat(f"{kind}_md", cols[2])


def bore_picture(ramp):
    sp, hi, lt, md, lo, dk = RAMPS[ramp]

    def f(i, j):
        dx, dy = i - 11.5, j - 11.5
        d = math.hypot(dx, dy)
        if d > 11.8:
            return CLEAR
        # Top-left directional rim specular lighting
        lit = (-dx - dy) > 2.0
        if d < 6.4:
            return BLACK if d < 5.0 else 0x1A1D24
        if d < 7.8:
            return dk if not lit else lo
        if d < 9.3:
            return lo if not lit else md
        if d < 10.6:
            return lt if lit else md
        return sp if lit else hi
    return f


K.add("bore_pipe", 24, 24, bore_picture("pipe"), picture=True)
K.add("bore_rust", 24, 24, bore_picture("rust"), picture=True)


def bell_picture(i, j):
    """Tarnished hammered brass blunderbuss flared bell muzzle, 24x24: soot-black throat, stepped bronze interior,
    bright hammered outer rim, subtle verdigris flecks."""
    sp, hi, lt, md, lo, dk = RAMPS["brass"]
    dx, dy = i - 11.5, j - 11.5
    d = math.hypot(dx, dy)
    if d > 11.9:
        return CLEAR
    lit = (-dx - dy) > 2.0
    if d < 5.8:
        return 0x0A0908 if d < 4.5 else 0x1C1712
    if d < 7.3:
        return dk
    if d < 8.6:
        return lo if not lit else md
    if d < 10.0:
        return md if not lit else lt
    if d < 11.1:
        if _hash(i, j, 91) % 23 == 0:
            return VERDIGRIS[1]
        return hi if lit else lt
    return sp if lit else md


K.add("bell", 24, 24, bell_picture, picture=True)


def screw_picture(i, j):
    sp, hi, lt, md, lo, dk = RAMPS["pipe"]
    if i in (0, 7) and j in (0, 7):
        return dk
    # Slotted diagonal dome screw with top-left highlight & deep slot
    if abs(i - j) <= 0.6 and 1 <= i <= 6:
        return dk
    if i + j < 6:
        return sp if (i, j) in ((2, 1), (1, 2), (2, 2)) else hi
    if i + j > 9:
        return lo
    return lt if i < j else md


K.add("screw", 8, 8, screw_picture, picture=True)


def led_picture(i, j):
    if i in (0, 7) or j in (0, 7):
        return RAMPS["brass"][3] if (i + j) % 2 == 0 else RAMPS["brass"][4]
    if 2 <= i <= 3 and 2 <= j <= 3:
        return LENS_HOT
    if i in (1, 6) or j in (1, 6):
        return LENS_DARK
    return LENS


K.add("led", 8, 8, led_picture, picture=True)


def can_side(i, j):
    """Salvaged ribbed tin-can magazine, 24x32: cylindrical shading across u, crimped metal rims top/bottom,
    aged cream paper label with crimson band, dark stencil stripes, and subtle rust spot."""
    sp, hi, lt, md, lo, dk = RAMPS["tin"]
    r_md, r_lo = RAMPS["rust"][2], RAMPS["rust"][4]
    # Cylindrical brightness curve across u
    u_norm = abs((i / 23.0) - 0.35)
    metal = sp if u_norm < 0.08 else hi if u_norm < 0.2 else lt if u_norm < 0.34 else md if u_norm < 0.5 else lo
    if j in (0, 1, 30, 31):
        return dk if j in (0, 31) else metal
    if j in (2, 3, 28, 29):
        return sp if j in (2, 28) else lo
    if j in (4, 5, 26, 27):
        return metal if (j % 2 == 0) else lo  # stamped tin rib
    if 6 <= j <= 25:
        # Paper label wrapped around the tin can
        paper_tone = 0xECE4CC if u_norm < 0.18 else 0xD8CEB2 if u_norm < 0.42 else 0xB8AD90
        if j in (6, 25):
            return 0xA89C7E  # frayed label edge
        if 11 <= j <= 17:
            # Vintage crimson banner across label
            red_tone = 0xC83A30 if u_norm < 0.2 else 0xA42822 if u_norm < 0.42 else 0x7A1C18
            if j in (11, 17):
                return 0xE6C77A  # faded gold border stripe
            if j == 14 and i in (5, 6, 8, 9, 10, 12, 13, 15):
                return 0xF2E8D0  # tiny stenciled text blocks
            return red_tone
        if j == 21 and i in range(4, 18, 2):
            return 0x5B564A  # barcode / stencil dashes
        if (i in (18, 19) and j in (8, 9)) or (i == 19 and j == 10):
            return r_md if j == 8 else r_lo  # subtle rust smudge on label
        return paper_tone
    return metal


def can_lid(i, j):
    sp, hi, lt, md, lo, dk = RAMPS["tin"]
    d = math.hypot(i - 7.5, j - 7.5)
    if d > 7.2:
        return dk
    if d > 6.0:
        return sp if i + j < 14 else lt
    if 4.1 < d < 4.9 or 2.2 < d < 2.9:
        return lo
    return hi if i + j < 12 else md


def tin_rim_fn(i, j):
    """Crisp spun-tin crimped rim band for the Junk Repeater's tin-can magazine."""
    sp, hi, lt, md, lo, dk = RAMPS["tin"]
    u_norm = abs((i / 15.0) - 0.32)
    base = sp if u_norm < 0.14 else hi if u_norm < 0.28 else lt if u_norm < 0.44 else md
    if j in (0, 7):
        return dk if j == 7 else base
    if j in (1, 2):
        return sp if u_norm < 0.35 else hi
    if j == 5:
        return lo
    return base


K.add("can_side", 24, 32, can_side, picture=True)
K.add("can_lid", 16, 16, can_lid, picture=True)
K.add("tin_rim", 16, 8, tin_rim_fn, picture=True)


def rivet_plate(i, j):
    """Hammered copper patch plate, 24x24: soft beveled edges, 4 proud rivets with micro-AO & verdigris oxidation,
    diagonal scratch mark."""
    sp, hi, lt, md, lo, dk = RAMPS["copper"]
    if j == 0:
        return sp if i % 4 != 2 else hi
    if j == 1:
        return hi
    if j == 23:
        return dk
    if i == 0:
        return hi if j % 5 != 3 else lt
    if i == 23:
        return lo
    # Four domed copper rivets with AO halo + tiny verdigris oxidation bleed
    for cx, cy in ((4, 4), (18, 4), (4, 18), (18, 18)):
        dx, dy = i - cx, j - cy
        if (dx, dy) == (0, 0):
            return sp
        if (dx, dy) in ((1, 0), (0, 1), (-1, 0)):
            return hi
        if (dx, dy) == (1, 1):
            return dk
        if abs(dx) <= 2 and abs(dy) <= 2 and (dx + dy == 3 or (dy == 2 and abs(dx) <= 1)):
            return VERDIGRIS[1] if (i + j) % 2 == 0 else lo
    # Subtle hammered surface & diagonal scratch
    if i - j == 3 and 7 <= i <= 15:
        return hi
    if i - j == 4 and 7 <= i <= 15:
        return lo
    h = _hash(i // 2, j // 2, 77)
    if h % 11 == 0:
        return lt
    if h % 13 == 0:
        return lo
    return md


K.add("plate_copper", 24, 24, rivet_plate, picture=True)


def receiver_side(i, j):
    """Junk Repeater's brushed blued-steel receiver flank, 72x28: chamfered top/bottom edges, horizontal weld seam,
    3D rivets, subtle rust streak dripping from seam, stamped serial marks, and oil-wear sheen."""
    sp, hi, lt, md, lo, dk = RAMPS["blue"]
    r_hi, r_lt, r_md, r_lo, r_dk = RAMPS["rust"][1], RAMPS["rust"][2], RAMPS["rust"][3], RAMPS["rust"][4], RAMPS["rust"][5]
    if j == 0:
        return sp if i % 6 != 3 else hi
    if j == 1:
        return hi
    if j == 27:
        return dk
    if j == 26:
        return lo
    # Horizontal folded lower seam + weld bead
    if j == 18:
        return dk if i % 3 != 0 else lo
    if j == 19:
        return hi if i % 4 != 2 else lt
    # Subtle vertical weld line
    if i == 25 and 2 <= j <= 17:
        return hi if j % 2 == 0 else lo
    if i == 26 and 2 <= j <= 17:
        return lo
    # Domed steel rivets
    for cx, cy in ((5, 6), (65, 6), (5, 23), (65, 23), (38, 23)):
        dx, dy = i - cx, j - cy
        if (dx, dy) == (0, 0):
            return sp
        if (dx, dy) in ((1, 0), (0, 1)):
            return lt
        if (dx, dy) == (1, 1):
            return dk
    # Stenciled serial dashes
    if j in (6, 7) and i in (12, 13, 15, 17, 18, 20):
        return hi
    # Deliberate tapering rust drip below the folded seam
    if 20 <= j <= 25 and 30 + (j - 20) <= i <= 42 - (j - 20) and not (i in (37, 38, 39) and j >= 22):
        return r_lt if j == 20 else r_md if j <= 22 else r_lo
    if j == 20 and i in (29, 43):
        return r_hi
    # Diagonal metallic oil sheen & brushed steel lines
    if (i + j * 2) % 26 in (4, 5):
        return lt if j < 18 else md
    if j in (4, 11, 14) and i % 7 in (0, 1, 2):
        return lt if j < 18 else md
    return md if j < 18 else lo


K.add("receiver_side", 72, 28, receiver_side, picture=True)


def lock_plate_fn(i, j):
    """Blunderbuss ornate blued flintlock plate, 28x16: beveled rim, subtle brass inlay border, fine engraving dots."""
    sp, hi, lt, md, lo, dk = RAMPS["blue"]
    b_hi, b_md = RAMPS["brass"][1], RAMPS["brass"][2]
    if j == 0:
        return sp
    if j == 15:
        return dk
    if i == 0:
        return hi
    if i == 27:
        return lo
    if j in (2, 13) and 2 <= i <= 25:
        return b_hi if j == 2 else b_md
    if (i in (2, 25)) and 2 <= j <= 13:
        return b_md
    if j in (7, 8) and i in (7, 9, 11, 16, 18, 20):
        return lt
    return hi if j == 1 else lo if j > 10 else md


K.add("lock_plate", 28, 16, lock_plate_fn, picture=True)


def butt_plate_fn(ramp):
    sp, hi, lt, md, lo, dk = RAMPS[ramp]

    def f(i, j):
        if i in (0, 11) or j in (0, 23):
            return dk if (i == 11 or j == 23) else sp
        if i in (1, 10) or j in (1, 22):
            return hi if (i == 1 or j == 1) else lo
        # Top and bottom countersunk screws
        for cy in (5, 18):
            if 4 <= i <= 7 and cy - 1 <= j <= cy + 2:
                if j == cy and 4 <= i <= 7:
                    return dk
                return sp if j < cy else lt
        return lt if (i + j) % 9 in (0, 1) else md
    return f


K.add("butt_plate_iron", 12, 24, butt_plate_fn("iron"), picture=True)
K.add("butt_plate_brass", 12, 24, butt_plate_fn("brass"), picture=True)


def servo_face(i, j):
    """Skullcrane servo flank, 36x28: brushed aluminum-steel housing, recessed dark nameplate with brass warning
    stripe & mini corner screws, cooling vent slats on the rear edge."""
    sp, hi, lt, md, lo, dk = RAMPS["servo"]
    b_hi, b_md, b_lo = RAMPS["brass"][1], RAMPS["brass"][2], RAMPS["brass"][3]
    if j == 0:
        return sp
    if j == 1:
        return hi
    if j == 27:
        return dk
    if i == 0:
        return hi
    if i == 35:
        return lo
    # Cooling vent slats near back edge
    if 28 <= i <= 32 and j in (5, 6, 9, 10, 13, 14, 17, 18, 21, 22):
        return dk if j % 2 == 1 else lo
    # Recessed dark nameplate with brass chevron/stripe
    if 4 <= i <= 25 and 6 <= j <= 20:
        if j in (6, 20) or i in (4, 25):
            return dk if (j == 6 or i == 4) else lo
        if 11 <= j <= 15:
            if (i + j) % 6 in (0, 1, 2):
                return b_hi if j <= 12 else b_md
            return b_lo
        if (i, j) in ((6, 8), (23, 8), (6, 18), (23, 18)):
            return sp
        return lo if (i + j) % 5 == 0 else dk
    # Diagonal brushed metal gleam
    if (i + j) % 14 in (2, 3):
        return lt
    return md


K.add("servo_face", 36, 28, servo_face, picture=True)
K.flat("black", BLACK)
K.flat("paper", PAPER)
# The ammo's flat colours.
for name, hx in (("pipe", PIPE), ("pipe_dark", PIPE_DARK), ("iron", IRON), ("iron_dark", IRON_DARK), ("tape", TAPE),
                 ("copper", COPPER), ("copper_dark", COPPER_DARK)):
    K.flat(name, hx)
K.save(TEX)

# ============================================================================================================= parts


def tone(ramp, t):
    return f"{ramp}_{t}"


def tube(out, z0, z1, r, ramp, cx=8.0, cy=8.0, caps=(True, True), name=None, cross=False, end=None, threaded=False):
    """A round bar along z, shaded as brushed metal (or threaded pipe fitting when threaded=True): a regular octagon
    of four bands whose faces step from a bright top specular through upper diagonals and mid sides to a deep shadow
    underside, using longitudinal brushed swatches so barrels never look flat or plastic!"""
    kind = "thr" if threaded and ramp in ("rust", "iron", "brass", "pipe", "copper") else "tube"
    u = lambda t: f"{ramp}_{kind}_{t}_u"
    v = lambda t: f"{ramp}_{kind}_{t}_v"
    end = end or tone(ramp, "lt")
    if cross:
        h = r * 0.6
        bands = [(0, r, h, dict(east=u("md"), west=u("md"), up=v("lt"), down=v("lo"))),
                 (0, h, r, dict(east=u("md"), west=u("md"), up=v("hi"), down=v("dk")))]
    else:
        a = 2 * r * math.tan(math.pi / 8)
        bands = [(0, r, a / 2, dict(east=u("md"), west=u("md"), up=None, down=None)),
                 (0, a / 2, r, dict(east=None, west=None, up=v("hi"), down=v("dk"))),
                 (45, r, a / 2, dict(east=u("lt"), west=u("lo"), up=None, down=None)),
                 (-45, r, a / 2, dict(east=u("lo"), west=u("lt"), up=None, down=None))]
    first = None
    for k, (angle, w, h, faces) in enumerate(bands):
        d = 0.01 * k
        e = K.box(out, cx - w, cy - h, z0 + d, cx + w, cy + h, z1 - d, tone(ramp, "md"), name=(name if k == 0 else None),
                  rot=("z", angle, (cx, cy, z0)) if angle else None,
                  north=end if caps[0] else None, south=end if caps[1] else None, **faces)
        first = first or e
    return first


def post(out, y0, y1, r, side, top, bottom, cx=8.0, cz=8.0, name=None):
    """A round upright (a plus of two bands along y): side picture or swatch on all four sides."""
    h = r * 0.55
    K.box(out, cx - r, y0, cz - h, cx + r, y1, cz + h, side, name=name, up=top, down=bottom)
    K.box(out, cx - h, y0 + 0.02, cz - r, cx + h, y1 - 0.02 if top else y1, cz + r, side, up=top, down=bottom)


def metal(out, x0, y0, z0, x1, y1, z1, ramp, rot=None, name=None, **faces):
    """A plate, strap or block of metal: highlight lines along its top edges, the underside dark."""
    f = dict(north=tone(ramp, "side"), south=tone(ramp, "side"), east=tone(ramp, "side"), west=tone(ramp, "side"),
             up=tone(ramp, "top"), down=tone(ramp, "lo"))
    f.update(faces)
    return K.box(out, x0, y0, z0, x1, y1, z1, tone(ramp, "md"), rot=rot, name=name, **f)


def wood(out, x0, y0, z0, x1, y1, z1, sp, rot=None, name=None, upright=False, **faces):
    """A piece of wood with its grain along z (or along y, upright) and end grain on its cut ends."""
    if upright:
        f = dict(north=f"{sp}_cols", south=f"{sp}_cols", east=f"{sp}_cols", west=f"{sp}_cols", up=f"{sp}_end",
                 down=f"{sp}_end")
    else:
        f = dict(north=f"{sp}_end", south=f"{sp}_end", east=f"{sp}_rows", west=f"{sp}_rows", up=f"{sp}_cols",
                 down=f"{sp}_cols")
    f.update(faces)
    return K.box(out, x0, y0, z0, x1, y1, z1, f"{sp}_rows", rot=rot, name=name, **f)


def wrap(out, x0, y0, z0, x1, y1, z1, kind, rot=None, name=None, upright=False, **faces):
    """Tape, string or wire wound round a part along z (or along y, upright): a line across every turn."""
    if upright:
        f = dict(north=f"{kind}_rows", south=f"{kind}_rows", east=f"{kind}_rows", west=f"{kind}_rows",
                 up=f"{kind}_md", down=f"{kind}_md")
    else:
        f = dict(north=f"{kind}_md", south=f"{kind}_md", east=f"{kind}_cols", west=f"{kind}_cols",
                 up=f"{kind}_rows", down=f"{kind}_rows")
    f.update(faces)
    return K.box(out, x0, y0, z0, x1, y1, z1, f"{kind}_md", rot=rot, name=name, **f)


def screw(out, x, y, z, facing, ramp="pipe", s=0.22, h=0.1):
    """A screw or rivet head standing h proud of the surface at (x, y, z), its slotted face toward facing."""
    side = tone(ramp, "md")
    if facing == "east":
        return K.box(out, x, y - s, z - s, x + h, y + s, z + s, side, east="screw", west=None)
    if facing == "west":
        return K.box(out, x - h, y - s, z - s, x, y + s, z + s, side, west="screw", east=None)
    if facing == "south":
        return K.box(out, x - s, y - s, z, x + s, y + s, z + h, side, south="screw", north=None)
    if facing == "up":
        return K.box(out, x - s, y, z - s, x + s, y + h, z + s, side, up="screw", down=None)
    raise ValueError(facing)


def bore(out, ramp, cy, z, r):
    K.sticker(out, 8 - r, cy - r, z - 0.03, 8 + r, cy + r, z - 0.02, f"bore_{ramp}", "north", name="bore")


def nail(out, x, y0, y1, z, name=None, ramp="pipe"):
    return metal(out, x - 0.15, y0, z - 0.15, x + 0.15, y1, z + 0.15, ramp, name=name)


# ========================================================================================================= Pipe Pistol

PP_BY = 10.0
PP_TRAVEL = 2.2
PP_GRIP = (8.0, 6.4, 8.4)
PP_WORK = (8.0, 10.0, 9.8)       # the striker's nail head
PP_PORT = (8.0, 9.0, 8.8)        # the breech cap, pulled back to drop a round in


def pipe_pistol(travel):
    """A stub of galvanised pipe screwed into a rusty threaded coupling, a spruce block for a grip hung under it on
    tight weathered crimson tape and hemp twine, a bent nail trigger in a chamfered copper wire guard, and a blued
    breech cap carrying the striker: a nail through a coil spring, its head the knob you draw back."""
    out = []
    tube(out, -3.0, 4.6, 0.7, "pipe", cy=PP_BY, caps=(True, False), name="barrel")
    bore(out, "pipe", PP_BY, -3.0, 0.66)
    # Subtle muzzle reinforcing collar (stays behind z=-3.0 flash anchor)
    tube(out, -2.92, -2.55, 0.77, "iron", cy=PP_BY, caps=(False, True), name="muzzle_ring")
    # Front sight: a filed blade on a strap clamped round the muzzle.
    metal(out, 7.22, 9.22, -2.42, 8.78, 10.78, -1.86, "iron", name="sight_clamp")
    metal(out, 7.86, 10.78, -2.38, 8.14, 11.35, -1.9, "blue", name="front_sight")
    # The coupling: a threaded body between two beaded ends, all oxidized rust.
    tube(out, 4.75, 7.65, 1.0, "rust", cy=PP_BY, caps=(False, False), name="coupling", threaded=True)
    tube(out, 4.38, 4.75, 1.18, "rust", cy=PP_BY, name="coupling_bead")
    tube(out, 7.65, 8.0, 1.18, "rust", cy=PP_BY, name="coupling_bead")
    # Rear sight: a notch of two blued posts on the back bead.
    for x0 in (7.5, 8.24):
        metal(out, x0, 11.08, 7.7, x0 + 0.26, 11.55, 7.95, "blue", name="rear_sight")
    # The grip, raked back, its parts turned together.
    grip = []
    wood(grip, 7.1, 3.8, 6.2, 8.9, 9.1, 9.3, "spruce", upright=True, name="grip")
    metal(grip, 6.98, 3.45, 6.08, 9.02, 3.8, 9.42, "iron", name="grip_cap")
    metal(grip, 7.04, 3.25, 6.18, 8.96, 3.45, 9.32, "brass", name="grip_heel_trim")
    wrap(grip, 7.04, 5.5, 6.14, 8.96, 6.22, 9.36, "string", upright=True, name="string_wrap")
    wrap(grip, 7.05, 7.15, 6.15, 8.95, 7.65, 9.35, "tape_red", upright=True, name="grip_tape")
    screw(grip, 8.9, 8.35, 7.75, "east")
    screw(grip, 7.1, 8.35, 7.75, "west")
    screw(grip, 8.9, 4.55, 7.75, "east", ramp="brass", s=0.16)
    screw(grip, 7.1, 4.55, 7.75, "west", ramp="brass", s=0.16)
    out += rotate(grip, rx(-14), (8.0, 9.1, 7.7))
    # Tighter weathered red cloth tape bands hugging the coupling + stepped copper clamp bridge.
    for z in (5.38, 6.72):
        wrap(out, 6.95, 8.75, z, 9.05, 11.02, z + 0.56, "tape_red", name="tape")
        wrap(out, 7.18, 11.02, z, 8.82, 11.16, z + 0.56, "tape_red", name="tape_top")
    # Small copper side rivet screws centered on the exposed rusty coupling between the tape bands.
    screw(out, 9.0, 10.0, 6.33, "east", ramp="copper", s=0.15)
    screw(out, 7.0, 10.0, 6.33, "west", ramp="copper", s=0.15)
    # A bent nail trigger in a chamfered copper wire guard.
    nail(out, 8.0, 7.55, 9.05, 5.45, name="trigger")
    metal(out, 7.85, 7.55, 4.9, 8.15, 7.85, 5.3, "pipe", name="trigger_tip")
    metal(out, 7.88, 6.85, 4.65, 8.12, 7.1, 6.55, "copper", name="trigger_guard")
    metal(out, 7.88, 7.15, 4.25, 8.12, 8.95, 4.5, "copper", name="trigger_guard_front")
    metal(out, 7.895, 6.92, 4.32, 8.105, 7.22, 4.72, "copper", rot=("x", -22.5, (8.0, 7.05, 4.52)), name="trigger_guard_bend")
    # The striker: the breech cap, a coil spring on the nail through it, and the stepped knob to pull back.
    striker = []
    tube(striker, 8.0, 9.0, 0.95, "blue", cy=PP_BY, name="end_cap")
    wrap(striker, 7.62, 9.62, 9.0, 8.38, 10.38, 9.75, "spring", name="spring")
    metal(striker, 7.46, 9.46, 9.75, 8.54, 10.54, 10.02, "blue", name="striker_knob")
    metal(striker, 7.62, 9.62, 10.02, 8.38, 10.38, 10.16, "iron", name="striker_cap")
    out += move(striker, dz=travel)
    return out


# ========================================================================================================= Pipe Rifle

PR_BY = 10.0
PR_TRAVEL = 3.0
PR_GRIP = (8.0, 7.6, 12.8)
PR_SUPPORT = (8.0, 7.9, -3.0)
PR_WORK = (11.0, 10.0, 9.7)      # the bolt knob
PR_PORT = (8.0, 11.0, 7.6)       # the bolt opening on top
PR_EJECT = (9.6, 10.6, 7.6)


def pipe_rifle(travel):
    """Two lengths of galvanised pipe joined by a rusty threaded coupling, wired to an oak fore-end, a reducer into a
    blued receiver pipe with weld collars, a slotted bolt and an oak knob, and a sculpted oak stock: slim wrist
    stepping into a contoured butt with an iron butt plate, steel side splints and copper wire binding."""
    out = []
    tube(out, -15.5, 2.3, 0.6, "pipe", cy=PR_BY, caps=(True, False), name="barrel")
    bore(out, "pipe", PR_BY, -15.5, 0.57)
    metal(out, 7.3, 9.3, -15.05, 8.7, 10.7, -14.55, "iron", name="sight_clamp")
    metal(out, 7.88, 10.7, -15.0, 8.12, 11.3, -14.6, "blue", name="front_sight")
    # Rusty threaded coupling + outer bead collars.
    tube(out, -10.0, -8.8, 0.84, "rust", cy=PR_BY, caps=(False, False), name="coupling", threaded=True)
    tube(out, -10.25, -10.0, 0.94, "rust", cy=PR_BY, name="coupling_bead")
    tube(out, -8.8, -8.55, 0.94, "rust", cy=PR_BY, name="coupling_bead")
    tube(out, 2.0, 2.9, 0.82, "iron", cy=PR_BY, name="reducer", threaded=True)
    tube(out, 2.9, 11.5, 1.0, "blue", cy=PR_BY, name="receiver")
    # Weld/reinforcing collar rings on the receiver ends
    tube(out, 2.95, 3.32, 1.07, "iron", cy=PR_BY, name="receiver_collar_f")
    tube(out, 11.02, 11.42, 1.07, "iron", cy=PR_BY, name="receiver_collar_r")
    tube(out, 11.5, 11.95, 0.62, "iron", cy=PR_BY, cross=True, name="receiver_plug")
    K.sticker(out, 9.0, 9.8, 6.4, 9.03, 10.2, 10.4, "black", "east", name="bolt_slot")
    K.sticker(out, 7.7, 11.0, 6.7, 8.3, 11.03, 8.9, "black", "up", name="loading_port")
    # Rear sight: a bent strip with a notch.
    metal(out, 7.45, 10.95, 3.9, 8.55, 11.15, 4.45, "iron", name="rear_sight")
    for x0 in (7.45, 8.3):
        metal(out, x0, 11.15, 4.05, x0 + 0.25, 11.6, 4.3, "iron", name="rear_sight")
    wood(out, 7.2, 8.0, -7.0, 8.8, 9.5, 2.3, "oak", name="fore_end")
    wood(out, 7.35, 8.15, -7.6, 8.65, 9.45, -7.0, "oak", name="fore_end_tip")
    # Wire ties round the fore-end and barrel, with tight side hugs and twisted underside tails.
    for z in (-6.2, -0.7):
        wrap(out, 7.08, 7.88, z, 8.92, 10.7, z + 0.65, "wire", name="wire_tie")
        metal(out, 7.88, 7.42, z + 0.2, 8.12, 7.88, z + 0.45, "copper", name="wire_tail")
        metal(out, 7.3, 10.7, z + 0.08, 8.7, 10.82, z + 0.57, "copper", name="wire_top")
    # The sculpted stock: wrist, contoured butt (comb riser + iron butt plate + side splint straps), tang strap.
    stock = []
    wood(stock, 7.25, 6.8, 10.8, 8.75, 9.4, 16.6, "oak", name="wrist")
    wood(stock, 7.12, 5.2, 16.2, 8.88, 9.6, 26.8, "oak", name="butt")
    wood(stock, 7.28, 9.6, 17.0, 8.72, 9.95, 26.4, "oak", name="butt_comb")
    wood(stock, 7.18, 4.65, 19.4, 8.82, 5.2, 26.8, "oak", name="butt_toe")
    metal(stock, 7.08, 4.6, 26.8, 8.92, 9.65, 27.25, "iron", name="butt_plate", south="butt_plate_iron")
    metal(stock, 7.62, 9.4, 10.2, 8.38, 9.55, 15.2, "iron", name="tang")
    wrap(stock, 7.15, 6.68, 11.5, 8.85, 9.68, 12.12, "wire", name="wire")
    # Side iron splint reinforcing the wrist-to-butt joint
    metal(stock, 7.0, 7.3, 15.8, 7.12, 8.6, 17.3, "iron", name="wrist_splint_l")
    metal(stock, 8.88, 7.3, 15.8, 9.0, 8.6, 17.3, "iron", name="wrist_splint_r")
    screw(stock, 7.0, 7.95, 16.55, "west", s=0.16)
    screw(stock, 9.0, 7.95, 16.55, "east", s=0.16)
    for z in (12.6, 14.4):
        screw(stock, 8.0, 9.55, z, "up")
    out += rotate(stock, rx(6), (8.0, 9.4, 10.8))
    nail(out, 8.0, 7.35, 9.05, 8.7, name="trigger")
    metal(out, 7.78, 6.9, 7.55, 8.22, 7.12, 10.6, "iron", name="trigger_guard")
    metal(out, 7.78, 7.22, 7.2, 8.22, 9.05, 7.42, "iron", name="trigger_guard_front")
    metal(out, 7.795, 6.95, 7.26, 8.205, 7.28, 7.62, "iron", rot=("x", -22.5, (8.0, 7.12, 7.42)), name="trigger_guard_bend")
    bolt = []
    metal(bolt, 9.0, 9.75, 9.4, 10.45, 10.25, 10.0, "blue", name="bolt_handle")
    metal(bolt, 10.45, 9.68, 9.35, 10.65, 10.32, 10.05, "brass", name="bolt_collar")
    wood(bolt, 10.65, 9.58, 9.28, 11.4, 10.42, 10.12, "oak", name="bolt_knob", east="oak_end", west="oak_end")
    out += move(bolt, dz=travel)
    return out


# ========================================================================================================= Blunderbuss

BB_BY = 9.6
BB_TRAVEL = -5.0                 # the ramrod slides out forward
BB_GRIP = (8.0, 7.6, 9.2)
BB_SUPPORT = (8.0, 6.9, -2.5)
BB_WORK = (8.0, 7.2, -9.6)       # the ramrod's tip
BB_PORT = (8.0, 9.6, -14.6)      # the muzzle: it's loaded from the front


def blunderbuss(travel):
    """A steel barrel thickening at the breech and flaring into a smooth 5-step hammered brass trumpet bell, set in a
    dark oak stock with a contoured cheek comb, curved wrist and tarnished brass butt plate, nose cap, bands, ornate
    flintlock plate on the right (pan, frizzen, cocked hammer holding its flint) and oak ramrod underneath."""
    out = []
    tube(out, -10.8, 3.6, 0.75, "pipe", cy=BB_BY, caps=(False, False), name="barrel")
    tube(out, 3.4, 6.0, 0.92, "pipe", cy=BB_BY, caps=(True, True), name="breech")
    tube(out, 3.1, 3.4, 0.85, "brass", cy=BB_BY, caps=(True, False), name="breech_ring", threaded=True)
    # 5-step flared hammered brass trumpet bell (front stays at z=-14.5 matching BB_PORT/flash_at!)
    tube(out, -11.35, -10.8, 0.94, "brass", cy=BB_BY, caps=(False, True), name="bell_collar", threaded=True)
    tube(out, -12.15, -11.35, 1.08, "brass", cy=BB_BY, caps=(False, False), name="bell_neck")
    tube(out, -13.0, -12.15, 1.28, "brass", cy=BB_BY, caps=(False, False), name="bell_mid")
    tube(out, -13.8, -13.0, 1.48, "brass", cy=BB_BY, caps=(False, False), name="bell_flare")
    tube(out, -14.5, -13.8, 1.68, "brass", cy=BB_BY, name="bell_lip")
    K.sticker(out, 8 - 1.64, BB_BY - 1.64, -14.53, 8 + 1.64, BB_BY + 1.64, -14.52, "bell", "north", name="muzzle")
    metal(out, 7.85, 10.3, -10.5, 8.15, 10.62, -10.1, "brass", name="front_sight")
    wood(out, 7.15, 7.6, -8.0, 8.85, 9.2, 6.0, "dark_oak", name="fore_stock")
    metal(out, 7.1, 7.55, -8.4, 8.9, 9.25, -8.0, "brass", name="nose_cap")
    for z in (-6.8, -0.6):
        metal(out, 7.0, 6.8, z, 9.0, 10.45, z + 0.55, "brass", name="band")
        metal(out, 7.35, 10.45, z + 0.08, 8.65, 10.56, z + 0.47, "brass", name="band_ridge")
    # Small brass escutcheon pins along the fore-stock sides
    for z in (-4.8, 1.6):
        screw(out, 8.85, 8.38, z, "east", ramp="brass", s=0.14)
        screw(out, 7.15, 8.38, z, "west", ramp="brass", s=0.14)
    metal(out, 7.7, 6.85, -3.6, 8.3, 7.58, -3.0, "brass", name="ramrod_pipe")
    wrist = []
    wood(wrist, 7.2, 6.0, 5.8, 8.8, 9.6, 12.2, "dark_oak", name="wrist")
    out += rotate(wrist, rx(10), (8.0, 9.6, 5.8))
    butt = []
    wood(butt, 6.95, 3.85, 11.2, 9.05, 8.55, 22.9, "dark_oak", name="butt")
    wood(butt, 7.12, 8.55, 12.0, 8.88, 8.92, 22.6, "dark_oak", name="butt_comb")
    wood(butt, 7.02, 3.35, 16.5, 8.98, 3.85, 22.9, "dark_oak", name="butt_toe")
    metal(butt, 6.9, 3.3, 22.9, 9.1, 8.65, 23.38, "brass", name="butt_plate", south="butt_plate_brass")
    metal(butt, 7.4, 8.65, 21.8, 8.6, 8.95, 23.38, "brass", name="butt_heel_tang")
    out += rotate(butt, rx(13), (8.0, 8.7, 11.2))
    # The ornate flintlock: blued engraved plate & screws, brass pan, frizzen, cocked hammer holding its flint.
    metal(out, 8.85, 8.6, 3.55, 9.12, 10.1, 8.2, "blue", name="lock_plate", east="lock_plate")
    screw(out, 9.12, 9.0, 3.95, "east", ramp="brass")
    screw(out, 9.12, 9.0, 7.7, "east", ramp="brass")
    metal(out, 9.0, 9.95, 4.3, 9.6, 10.3, 5.3, "brass", name="pan")
    metal(out, 9.1, 10.3, 4.35, 9.5, 11.35, 4.7, "pipe", name="frizzen")
    hammer = []
    metal(hammer, 9.15, 9.8, 6.2, 9.55, 11.6, 6.8, "pipe", name="hammer")
    metal(hammer, 9.12, 11.25, 5.55, 9.58, 11.5, 6.65, "pipe", name="hammer_jaw")
    metal(hammer, 9.17, 11.5, 5.65, 9.53, 11.85, 6.3, "iron", name="flint")
    out += rotate(hammer, rx(-25), (9.35, 9.9, 6.5))
    screw(out, 9.12, 9.95, 6.5, "east", ramp="brass", s=0.17)
    metal(out, 6.98, 7.9, 4.0, 7.15, 9.0, 7.6, "brass", name="side_plate")
    screw(out, 6.98, 8.45, 4.5, "west", ramp="brass", s=0.14)
    screw(out, 6.98, 8.45, 7.1, "west", ramp="brass", s=0.14)
    nail(out, 8.0, 5.5, 6.6, 7.6, name="trigger", ramp="iron")
    metal(out, 7.8, 4.95, 6.55, 8.2, 5.2, 9.25, "brass", name="trigger_guard")
    metal(out, 7.8, 5.25, 6.2, 8.2, 6.6, 6.45, "brass", name="trigger_guard_front")
    metal(out, 7.8, 5.25, 9.35, 8.2, 6.2, 9.6, "brass", name="trigger_guard_rear")
    metal(out, 7.815, 5.02, 6.25, 8.185, 5.32, 6.62, "brass", rot=("x", -22.5, (8.0, 5.15, 6.45)), name="trigger_guard_f_bend")
    metal(out, 7.815, 5.02, 9.18, 8.185, 5.32, 9.52, "brass", rot=("x", 22.5, (8.0, 5.15, 9.35)), name="trigger_guard_r_bend")
    rod = []
    wood(rod, 7.8, 7.0, -9.6, 8.2, 7.4, 5.0, "oak", name="ramrod")
    metal(rod, 7.75, 6.95, -9.9, 8.25, 7.45, -9.6, "brass", name="ramrod_tip")
    out += move(rod, dz=travel)
    return out


# ======================================================================================================= Junk Repeater

JR_BY = 10.2
JR_TRAVEL = 2.6
JR_GRIP = (8.0, 6.3, 10.0)
JR_SUPPORT = (8.0, 9.1, -3.0)
JR_WORK = (8.0, 12.45, 8.7)      # the charging lever's knob
JR_PORT = (8.0, 11.6, 6.2)
JR_EJECT = (9.5, 10.3, 6.5)


def junk_repeater(travel):
    """A galvanised barrel with a rusty threaded coupling for a muzzle, hose-clamped to a spruce fore-end; a receiver
    cobbled from a brushed blued box, hammered copper patch plate, galvanized top plate and rusty skirt; a ribbed
    tin-can magazine with crimson label; the salvaged Skullcrane servo on the left, glowing red lens in a brass bezel
    and braided cable to the grip; friction-taped grip and skeleton spruce stock with gusset plates & rubber pad."""
    out = []
    tube(out, -13.4, 2.2, 0.6, "pipe", cy=JR_BY, caps=(False, False), name="barrel")
    tube(out, -14.25, -13.2, 0.84, "rust", cy=JR_BY, name="muzzle_coupling", threaded=True)
    tube(out, -14.5, -14.25, 0.9, "rust", cy=JR_BY, name="muzzle_bead")
    # Front barrel trunnion collar entering receiver
    tube(out, 1.55, 2.02, 0.82, "iron", cy=JR_BY, caps=(True, False), name="trunnion_collar", threaded=True)
    bore(out, "rust", JR_BY, -14.5, 0.8)
    metal(out, 7.88, 10.98, -14.2, 8.12, 11.5, -13.6, "blue", name="front_sight")
    wood(out, 7.2, 8.4, -7.5, 8.8, 9.65, 2.0, "spruce", name="fore_end")
    wood(out, 7.35, 8.55, -8.0, 8.65, 9.55, -7.5, "spruce", name="fore_end_tip")
    for z in (-6.6, -1.4):
        metal(out, 7.1, 8.3, z, 8.9, 10.9, z + 0.5, "pipe", name="hose_clamp")
        metal(out, 8.9, 9.2, z - 0.1, 9.25, 9.9, z + 0.6, "pipe", name="clamp_screw", east="screw")
    # Cooling wire coils wrapped around the barrel ahead of the fore-end
    for z in (-10.6, -9.85, -9.1):
        tube(out, z, z + 0.35, 0.72, "copper", cy=JR_BY, caps=(True, True), name="barrel_coil")
    # The receiver: brushed blued box with hammered copper, galvanized and rusty plates bolted on.
    metal(out, 6.8, 8.0, 2.0, 9.2, 11.6, 11.0, "blue", name="receiver", east="receiver_side", west="receiver_side")
    metal(out, 9.2, 8.35, 2.3, 9.42, 11.25, 4.9, "copper", name="patch_plate", east="plate_copper")
    metal(out, 7.0, 11.6, 2.3, 9.0, 11.82, 5.4, "pipe", name="top_plate")
    screw(out, 7.45, 11.82, 2.75, "up")
    screw(out, 8.55, 11.82, 4.95, "up")
    metal(out, 6.58, 8.2, 2.4, 6.8, 9.6, 10.6, "rust", name="skirt_plate")
    K.sticker(out, 7.5, 11.6, 5.6, 8.5, 11.62, 7.4, "black", "up", name="loading_port")
    for x0 in (7.1, 8.62):
        metal(out, x0, 11.6, 10.3, x0 + 0.28, 12.1, 10.6, "iron", name="rear_sight")
    for x in (7.25, 8.75):
        screw(out, x, 11.1, 11.0, "south", s=0.18)
    K.sticker(out, 9.2, 9.6, 5.3, 9.23, 10.9, 8.0, "black", "east", name="ejection_port")
    # Tin can magazine with crisp spun-tin crimped collars & bent iron catch.
    post(out, 4.4, 8.0, 1.0, "can_side", None, "can_lid", cz=4.7, name="magazine")
    post(out, 4.35, 4.62, 1.07, "tin_rim", None, "can_lid", cz=4.7, name="magazine_rim_b")
    post(out, 7.68, 7.98, 1.07, "tin_rim", None, None, cz=4.7, name="magazine_rim_t")
    metal(out, 7.7, 7.0, 5.7, 8.3, 8.0, 5.95, "iron", name="mag_catch")
    # Skullcrane servo on the left: brushed case, mounting ears, horn, brass bezel + glowing LED, cable to grip.
    metal(out, 5.9, 8.6, 4.0, 6.8, 12.1, 8.5, "servo", name="servo", west="servo_face", east=None)
    for z0 in (3.6, 8.5):
        metal(out, 6.15, 9.9, z0, 6.8, 10.7, z0 + 0.4, "servo", name="servo_ear")
        screw(out, 6.15, 10.3, z0 + 0.2, "west", s=0.16)
    metal(out, 5.95, 12.1, 7.3, 6.75, 12.35, 8.7, "brass", name="servo_horn")
    metal(out, 6.08, 12.1, 4.38, 6.62, 12.19, 4.92, "brass", name="led_bezel")
    K.box(out, 6.15, 12.19, 4.45, 6.55, 12.48, 4.85, "led", emit=True, name="servo_light", down=None)
    wrap(out, 6.29, 7.75, 6.99, 6.53, 8.6, 7.23, "cable", upright=True, name="cable")
    wrap(out, 6.3, 7.55, 7.0, 6.52, 7.77, 9.3, "cable", name="cable")
    grip = []
    wood(grip, 7.15, 3.9, 8.4, 8.85, 8.0, 10.8, "spruce", upright=True, name="grip")
    wrap(grip, 7.1, 4.5, 8.35, 8.9, 7.5, 10.85, "tape_black", upright=True, name="grip_tape")
    metal(grip, 7.08, 3.65, 8.35, 8.92, 3.9, 10.85, "iron", name="grip_base")
    out += rotate(grip, rx(-16), (8.0, 8.0, 9.6))
    nail(out, 8.0, 6.6, 8.05, 7.55, name="trigger")
    metal(out, 7.78, 6.15, 6.45, 8.22, 6.38, 8.7, "iron", name="trigger_guard")
    metal(out, 7.78, 6.45, 6.1, 8.22, 8.05, 6.32, "iron", name="trigger_guard_front")
    metal(out, 7.795, 6.22, 6.16, 8.205, 6.5, 6.52, "iron", rot=("x", -22.5, (8.0, 6.36, 6.34)), name="trigger_guard_bend")
    # The skeleton stock: top rail, upright butt board, angled brace, steel gusset straps, rubber recoil pad.
    stock = []
    wood(stock, 7.25, 9.0, 11.0, 8.75, 10.4, 25.0, "spruce", name="stock_rail")
    wood(stock, 7.2, 5.4, 22.0, 8.8, 9.0, 25.0, "spruce", name="stock_butt", upright=True)
    brace = []
    wood(brace, 7.3, 7.4, 11.5, 8.7, 8.4, 22.6, "spruce", name="stock_brace")
    stock += rotate(brace, rx(12), (8.0, 7.9, 11.5))
    metal(stock, 7.12, 5.3, 25.0, 8.88, 10.5, 25.8, "rubber", name="butt_pad")
    metal(stock, 7.1, 8.85, 11.35, 8.9, 10.55, 11.8, "pipe", name="stock_strap_f")
    metal(stock, 7.08, 8.85, 21.8, 8.92, 10.55, 22.25, "iron", name="stock_strap_r")
    screw(stock, 8.9, 9.7, 11.575, "east", s=0.16)
    screw(stock, 7.1, 9.7, 11.575, "west", s=0.16)
    screw(stock, 8.92, 9.7, 22.025, "east", s=0.16)
    screw(stock, 7.08, 9.7, 22.025, "west", s=0.16)
    out += rotate(stock, rx(5), (8.0, 10.4, 11.0))
    lever = []
    metal(lever, 7.6, 11.6, 7.8, 8.4, 12.2, 9.0, "blue", name="lever")
    metal(lever, 7.4, 12.2, 8.4, 8.6, 12.7, 9.0, "rubber", name="lever_knob")
    metal(lever, 6.75, 11.65, 7.9, 7.65, 11.95, 8.3, "copper", name="servo_link")
    out += move(lever, dz=travel)
    return out


# =========================================================================================================== checks


def face_polygon(e, face):
    """A face's corners in model space, after the element's rotation, and its outward normal."""
    pts = [list(p) for p in corners(e, face)]
    n = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0),
         "down": (0, -1, 0)}[face]
    r = element_rotation(e)
    if r:
        m, o = r
        pts = [[o[a] + v for a, v in enumerate(apply(m, [p[k] - o[k] for k in range(3)]))] for p in pts]
        n = apply(m, list(n))
    return pts, n


def clip_area(a, b):
    """Area of the overlap of two convex polygons in 2D (Sutherland-Hodgman)."""
    def area(p):
        return 0.5 * sum(p[i][0] * p[(i + 1) % len(p)][1] - p[(i + 1) % len(p)][0] * p[i][1] for i in range(len(p)))
    if area(a) < 0:
        a = a[::-1]
    if area(b) < 0:
        b = b[::-1]
    out = a
    for i in range(len(b)):
        c, d = b[i], b[(i + 1) % len(b)]
        inside = lambda p: (d[0] - c[0]) * (p[1] - c[1]) - (d[1] - c[1]) * (p[0] - c[0]) >= -1e-9
        src, out = out, []
        for j in range(len(src)):
            p, q = src[j], src[(j + 1) % len(src)]
            if inside(q):
                if not inside(p):
                    out.append(cut(p, q, c, d))
                out.append(q)
            elif inside(p):
                out.append(cut(p, q, c, d))
        if not out:
            return 0.0
    return abs(area(out))


def cut(p, q, c, d):
    a1, b1 = q[1] - p[1], p[0] - q[0]
    a2, b2 = d[1] - c[1], c[0] - d[0]
    det = a1 * b2 - a2 * b1
    if abs(det) < 1e-12:
        return q
    c1, c2 = a1 * p[0] + b1 * p[1], a2 * c[0] + b2 * c[1]
    return [(b2 * c1 - b1 * c2) / det, (a1 * c2 - a2 * c1) / det]


def check_overlaps(name, elements):
    """Z-fighting, found in world space: two faces facing the same way in the same plane whose outlines overlap. Unlike
    gunkit's check (which compares only elements sharing an identical rotation), this also catches parts turned the same
    way about different pivots, and turned faces that land on an unturned one's plane."""
    faces = []
    for i, e in enumerate(elements):
        for face in e["faces"]:
            pts, n = face_polygon(e, face)
            faces.append((i, face, pts, n, sum(n[k] * pts[0][k] for k in range(3))))
    hits = []
    for x in range(len(faces)):
        i, fa, pa, na, da = faces[x]
        for y in range(x + 1, len(faces)):
            j, fb, pb, nb, db = faces[y]
            if i == j or sum(na[k] * nb[k] for k in range(3)) < 0.9999 or abs(da - db) > 2e-3:
                continue
            # Project both onto the plane: drop the normal's largest axis.
            ax = max(range(3), key=lambda k: abs(na[k]))
            keep = [k for k in range(3) if k != ax]
            area = clip_area([[p[k] for k in keep] for p in pa], [[p[k] for k in keep] for p in pb])
            if area > 1e-4:
                hits.append((elements[i].get("name", i), fa, elements[j].get("name", j), fb, round(area, 4)))
    if hits:
        for h in hits:
            print("coplanar overlap:", name, h)
        raise SystemExit(name + " has coplanar overlapping faces")


def corners(e, face):
    (x0, y0, z0), (x1, y1, z1) = e["from"], e["to"]
    return {
        "north": [(x1, y1, z0), (x0, y1, z0), (x0, y0, z0), (x1, y0, z0)],
        "south": [(x0, y1, z1), (x1, y1, z1), (x1, y0, z1), (x0, y0, z1)],
        "east": [(x1, y1, z1), (x1, y1, z0), (x1, y0, z0), (x1, y0, z1)],
        "west": [(x0, y1, z0), (x0, y1, z1), (x0, y0, z1), (x0, y0, z0)],
        "up": [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)],
        "down": [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)],
    }[face]


# ============================================================================================================ displays


def gun_displays(grip, elements, fp_scale, pistol=False):
    fp_rot = [0, -6 if pistol else -8, 0]
    fp = display(fp_rot, placed(fp_rot, fp_scale, grip, FP_PISTOL_GRIP if pistol else FP_RIFLE_GRIP), fp_scale)
    tp = display([0, 0, 0], placed([0, 0, 0], 0.65, grip, TP_GRIP_TARGET), 0.65)
    lo, hi = bounds(elements)
    c = [(lo[a] + hi[a]) / 2 for a in range(3)]
    # Side on in the slot, the longer of length and height filling 15 of its 16 pixels.
    gui_scale = round(15.0 / max(hi[2] - lo[2], hi[1] - lo[1]), 3)
    gui_rot = [0, -90, 0]
    ground = 0.5 if pistol else 0.32
    return {
        "thirdperson_righthand": tp, "thirdperson_lefthand": tp,
        "firstperson_righthand": fp, "firstperson_lefthand": fp,
        "gui": display(gui_rot, centred(gui_rot, gui_scale, c), gui_scale),
        "ground": display([0, 0, 0], centred([0, 0, 0], ground, c, 2.0), ground),
        "fixed": display(gui_rot, centred(gui_rot, gui_scale * 1.3, c), round(gui_scale * 1.3, 3)),
    }


def fp_point(displays, p):
    t = displays["firstperson_righthand"]
    m = display_matrix(t["rotation"])
    s = t["scale"][0]
    c = [v - 8 for v in p]
    return [round((t["translation"][i] + sum(m[i][k] * c[k] for k in range(3)) * s) / 16, 4) for i in range(3)]


SUMMARY = []


def write_gun(name, build, travel, grip, support, fp_scale, flash_at, pistol=False):
    frames = [build(travel * k / FRAMES) for k in range(FRAMES + 1)]
    every = [e for f in frames for e in f]
    displays = gun_displays(grip, every, fp_scale, pistol)
    for i, elements in enumerate(frames):
        check(f"{name}_f{i}", elements)
        check_overlaps(f"{name}_f{i}", elements)
        write(os.path.join(MODELS, name + (f"_f{i}" if i else "") + ".json"), model(K, elements, displays))
    flashes = flash_models(MODELS, name, flash_at[0], flash_at[1], displays)
    body = range_dispatch("tomyen:gun_animation",
                          [(k - 0.5, ref(f"{name}_f{k}")) for k in range(1, FRAMES + 1)] + [(FRAMES + 0.5, ref(name))], ref(name))
    write(os.path.join(ITEMS, name + ".json"), {"model": with_flash(body, flashes)})
    t = displays["firstperson_righthand"]
    line = (f"{name}: {len(frames[0])} elements; firstperson {t['translation']} rot {t['rotation'][1]} scale {fp_scale}; "
            f"grip {fp_point(displays, grip)}" + (f" support {fp_point(displays, support)}" if support else "")
            + f"; gui scale {displays['gui']['scale'][0]}")
    print(line)
    SUMMARY.append((name, frames[0], frames[FRAMES], displays))


write_gun("pipe_pistol", pipe_pistol, PP_TRAVEL, PP_GRIP, None, 0.65, (-3.0, PP_BY), pistol=True)
write_gun("pipe_rifle", pipe_rifle, PR_TRAVEL, PR_GRIP, PR_SUPPORT, 0.55, (-15.5, PR_BY))
write_gun("blunderbuss", blunderbuss, BB_TRAVEL, BB_GRIP, BB_SUPPORT, 0.6, (-14.5, BB_BY))
write_gun("junk_repeater", junk_repeater, JR_TRAVEL, JR_GRIP, JR_SUPPORT, 0.55, (-14.5, JR_BY))

# =============================================================================================================== ammo

ROUND_DISPLAYS = {
    "gui": display([0, -90, 45], centred([0, -90, 45], 2.6, (8, 8, 8)), 2.6),
    "ground": display([0, 0, 0], centred([0, 0, 0], 1.0, (8, 8, 8), 2.0), 1.0),
    "fixed": display([0, -90, 45], centred([0, -90, 45], 2.6, (8, 8, 8)), 2.6),
    "thirdperson_righthand": display([0, 90, -30], centred([0, 90, -30], 1.0, (8, 8, 8), 2.0), 1.0),
    "firstperson_righthand": display([0, 90, -30], centred([0, 90, -30], 1.0, (8, 8, 8), 3.0), 1.0),
}


def crude_round(spent=False):
    """A paper case with an iron nugget slug in its nose, lying along z, centred on (8, 8, 8)."""
    out = []
    K.rod(out, 7.0, 9.2, 0.3, "paper", cap="paper" if not spent else "black", caps=(spent, True), name="case")
    if not spent:
        K.rod(out, 6.6, 7.0, 0.26, "iron", cap="iron_dark", caps=(True, False), name="slug")
    return out


def scrap_shell(spent=False):
    out = []
    K.rod(out, 6.7, 9.3, 0.42, "paper", cap="tape", name="hull")
    K.rod(out, 9.3, 9.6, 0.44, "copper", cap="copper_dark", caps=(False, True), name="head")
    return out


def handful(colour, dark):
    """A pinch of loose shot: three small lumps."""
    out = []
    for (x, y, z, s, m) in ((7.4, 7.6, 7.6, 0.55, colour), (8.2, 7.7, 8.3, 0.5, dark), (8.0, 8.3, 7.5, 0.45, colour)):
        K.box(out, x, y, z, x + s, y + s, z + s, m)
    return out


for name, elements in (("crude_round_3d", crude_round()), ("crude_round_spent", crude_round(True)),
                       ("scrap_shell_3d", scrap_shell()), ("gravel_3d", handful("pipe", "pipe_dark")),
                       ("flint_3d", handful("iron_dark", "iron"))):
    check(name, elements)
    write(os.path.join(MODELS, name + ".json"), model(K, elements, ROUND_DISPLAYS))
    write(os.path.join(ITEMS, name + ".json"), {"model": ref(name)})


def rgba(hx):
    return ((hx >> 16) & 255, (hx >> 8) & 255, hx & 255, 255)


def sprites():
    pal = {"p": rgba(PAPER), "P": rgba(0xEFE8D6), "d": rgba(0x9A9078), "s": rgba(0x7A7F86), "S": rgba(0xA3A8AE),
           "o": rgba(IRON_DARK), "c": rgba(COPPER), "C": rgba(0xDE9461), "q": rgba(COPPER_DARK), "t": rgba(TAPE),
           "n": rgba(PIPE)}
    # A stubby paper cartridge with a grey nugget slug in its nose, on the diagonal like the 12 gauge shells.
    crude = [
        "................",
        "................",
        "................",
        "..........oso...",
        ".........oSsso..",
        "........oSsso...",
        ".......dPppd....",
        "......dPppd.....",
        ".....dPppd......",
        "....dPppd.......",
        "...dPppd........",
        "...dppd.........",
        "....dd..........",
        "................",
        "................",
        "................",
    ]
    # The 12 gauge shell's shape in paper and copper, its taped crimp showing the shot.
    shell = [
        "................",
        "................",
        "...........ttn..",
        "..........tPpnt.",
        ".........dPppt..",
        "........dPppd...",
        ".......dPppd....",
        "......dPppd.....",
        ".....dPppd......",
        "....qcCcd.......",
        "...qcCcq........",
        "..qcCcq.........",
        "..qccq..........",
        "...qq...........",
        "................",
        "................",
    ]
    for name, rows in (("crude_round", crude), ("scrap_shell", shell)):
        out_png = os.path.join(TEX, f"item/{name}.png")
        if not os.path.exists(out_png):
            sprite(out_png, rows, pal)
        write(os.path.join(MODELS, name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "tomyen:item/" + name}})
        write(os.path.join(ITEMS, name + ".json"), {"model": ref(name)})


sprites()


# ============================================================================================================ preview

# Vanilla's item lighting: two directional lights and an ambient floor.
LIGHTS = [[v / math.sqrt(0.2 ** 2 + 1 + 0.7 ** 2) for v in (0.2, 1.0, -0.7)],
          [v / math.sqrt(0.2 ** 2 + 1 + 0.7 ** 2) for v in (-0.2, 1.0, 0.7)]]


def lightness(n):
    return min(1.0, 0.4 + 0.6 * sum(max(0.0, sum(n[k] * l[k] for k in range(3))) for l in LIGHTS))


def render(elements, atlas, size, project, turn, w, h):
    """Rasterises elements: project(p) -> (screen x, screen y, depth, bigger nearer); turn(n) -> the normal in the
    space the lights are in. Texels sampled nearest, alpha-tested like vanilla's cutout items."""
    img = [None] * (w * h)
    depth = [-1e9] * (w * h)
    for e in elements:
        for face, f in e["faces"].items():
            pts, n = face_polygon(e, face)
            shade = 1.0 if e.get("light_emission") else lightness(turn(n))
            sp = [project(p) for p in pts]
            u0, v0, u1, v1 = f["uv"]
            uvs = [(u0, v0), (u1, v0), (u1, v1), (u0, v1)]
            for tri in ((0, 1, 2), (0, 2, 3)):
                a, b, c = (sp[i] for i in tri)
                ta, tb, tc = (uvs[i] for i in tri)
                area = (b[0] - a[0]) * (c[1] - a[1]) - (b[1] - a[1]) * (c[0] - a[0])
                if area <= 1e-9:      # back faces (and edge-on ones) are culled, like in game
                    continue
                xs0, xs1 = max(0, int(min(a[0], b[0], c[0]))), min(w - 1, int(max(a[0], b[0], c[0])) + 1)
                ys0, ys1 = max(0, int(min(a[1], b[1], c[1]))), min(h - 1, int(max(a[1], b[1], c[1])) + 1)
                for py in range(ys0, ys1 + 1):
                    for px in range(xs0, xs1 + 1):
                        qx, qy = px + 0.5, py + 0.5
                        l1 = ((b[0] - qx) * (c[1] - qy) - (b[1] - qy) * (c[0] - qx)) / area
                        l2 = ((c[0] - qx) * (a[1] - qy) - (c[1] - qy) * (a[0] - qx)) / area
                        l3 = 1 - l1 - l2
                        if l1 < -1e-6 or l2 < -1e-6 or l3 < -1e-6:
                            continue
                        z = l1 * a[2] + l2 * b[2] + l3 * c[2]
                        i = py * w + px
                        if z <= depth[i]:
                            continue
                        tu = l1 * ta[0] + l2 * tb[0] + l3 * tc[0]
                        tv = l1 * ta[1] + l2 * tb[1] + l3 * tc[1]
                        tx = min(size - 1, max(0, int(tu / 16 * size)))
                        ty = min(size - 1, max(0, int(tv / 16 * size)))
                        col = atlas[ty * size + tx]
                        if col[3] < 128:
                            continue
                        depth[i] = z
                        img[i] = tuple(int(col[k] * shade) for k in range(3))
    return img


def ortho(view, scale, w, h, centre):
    def project(p):
        v = apply(view, [p[k] - centre[k] for k in range(3)])
        return (w / 2 + v[0] * scale, h / 2 - v[1] * scale, v[2])
    return project


def first_person(displays, w, h, fov=70.0):
    """Vanilla's resting right-hand item: the arm offset (0.56, -0.52, -0.72) blocks from the eye, then the model's
    first-person display transform; seen through a perspective camera looking down -z."""
    t = displays["firstperson_righthand"]
    m = display_matrix(t["rotation"])
    s = t["scale"][0]
    f = (h / 2) / math.tan(math.radians(fov / 2))

    def project(p):
        q = apply(m, [s * (p[k] / 16 - 0.5) for k in range(3)])
        x, y, z = (q[k] + t["translation"][k] / 16 + (0.56, -0.52, -0.72)[k] for k in range(3))
        return (w / 2 + x / -z * f, h / 2 - y / -z * f, z)
    return project, lambda n: apply(m, n)


def gui_icon(displays, px):
    """The slot (16 GUI pixels) at px screen pixels: the gui display transform, seen straight on."""
    t = displays["gui"]
    m = display_matrix(t["rotation"])
    s = t["scale"][0]
    k = px / 16.0

    def project(p):
        v = apply(m, [s * (p[a] - 8) for a in range(3)])
        return (px / 2 + (v[0] + t["translation"][0]) * k, px / 2 - (v[1] + t["translation"][1]) * k, v[2])
    return project, lambda n: apply(m, n)


def blit(out, ow, img, w, h, ox, oy, k=1):
    for y in range(h * k):
        for x in range(w * k):
            c = img[(y // k) * w + x // k]
            if c is not None:
                out[(oy + y) * ow + ox + x] = c + (255,)


SIDE = [[0, 0, -1], [0, 1, 0], [1, 0, 0]]                 # from the right, muzzle to the right
TILT = [[1, 0, 0], [0, math.cos(-0.35), -math.sin(-0.35)], [0, math.sin(-0.35), math.cos(-0.35)]]
RIGHT_FRONT = mul(mul(TILT, SIDE), ry(-35))
LEFT_REAR = mul(mul(TILT, SIDE), ry(-145))


def gun_views(name, rest, worked, displays, atlas, size, cell_w=400, cell_h=200, fp_w=480, fp_h=270, icon=48):
    """One row: right side at rest, right front with the part worked, left rear (the side first person shows), the
    first-person view, and the inventory icon at GUI scale 3 (doubled)."""
    lo, hi = bounds(rest)
    c = [(lo[a] + hi[a]) / 2 for a in range(3)]
    k = 8 * (2.4 if name == "pipe_pistol" else 1.0)
    cells = []
    for view, elements in ((SIDE, rest), (RIGHT_FRONT, worked), (LEFT_REAR, rest)):
        cells.append((render(elements, atlas, size, ortho(view, k, cell_w, cell_h, c), lambda n: n, cell_w, cell_h), cell_w, cell_h, 1))
    project, turn = first_person(displays, fp_w, fp_h)
    cells.append((render(rest, atlas, size, project, turn, fp_w, fp_h), fp_w, fp_h, 1))
    project, turn = gui_icon(displays, icon)
    ic = render(rest, atlas, size, project, turn, icon, icon)
    cells.append(([(139, 139, 139) if v is None else v for v in ic], icon, icon, 2))
    return cells


def compose(rows, path, gap=10, bg=(58, 60, 66, 255)):
    """rows: lists of (image, w, h, upscale) cells, laid out left to right, rows top to bottom."""
    W = max(sum(w * k + gap for _, w, _, k in row) for row in rows) + gap
    heights = [max(h * k for _, _, h, k in row) + gap for row in rows]
    H = sum(heights) + gap
    out = [bg] * (W * H)
    y = gap
    for row, rh in zip(rows, heights):
        x = gap
        for img, w, h, k in row:
            blit(out, W, img, w, h, x, y + (rh - gap - h * k) // 2, k)
            x += w * k + gap
        y += rh
    png(path, W, H, out)


def preview(path):
    compose([gun_views(name, rest, worked, displays, K.atlas, K.size) for name, rest, worked, displays in SUMMARY], path)
    print("preview:", path)


if PREVIEW:
    preview(PREVIEW)
print("shoddy guns done")
