"""Builds Mojang Jappa-style entity textures, emissive glow textures, spawn eggs,
and the Alien Stun Wand item assets for the 3 Alien & Meteor Mobs:
  - Grey Scout (grey_scout.png + grey_scout_glow.png)
  - Crystal Mite (crystal_mite.png + crystal_mite_glow.png)
  - Probe Drone (probe_drone.png + probe_drone_glow.png + probe_beam.png)
  - Stun Bolt projectile (stun_bolt.png)
  - Spawn eggs: grey_scout_spawn_egg, crystal_mite_spawn_egg, probe_drone_spawn_egg
  - Item: alien_stun_wand

Every box_uv call matches the exact texOffs(u, v) and box dimensions in:
  - com.jheinz.tomyen.client.mobs.alien.GreyScoutModel
  - com.jheinz.tomyen.client.mobs.alien.CrystalMiteModel
  - com.jheinz.tomyen.client.mobs.alien.ProbeDroneModel

Usage: python tools/sprites/build_alien_meteor_mobs_tex.py
"""
import json
import math
import os
import struct
import zlib

ROOT = os.path.normpath(os.path.join(os.path.dirname(__file__), "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen")
TEX = os.path.join(ASSETS, "textures")
MODELS = os.path.join(ASSETS, "models", "item")
ITEMS = os.path.join(ASSETS, "items")

CLEAR = (0, 0, 0, 0)


def rgba(c, a=255):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255, a)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    ca = [(a >> s) & 255 for s in (16, 8, 0)]
    cb = [(b >> s) & 255 for s in (16, 8, 0)]
    return sum(int(round(ca[i] + (cb[i] - ca[i]) * t)) << s for i, s in enumerate((16, 8, 0)))


def hash_noise(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFF) / 255.0


def png(path, w, h, px):
    raw = b"".join(
        b"\x00" + b"".join(struct.pack("BBBB", *px[y * w + x]) for x in range(w))
        for y in range(h)
    )

    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(
            b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b"")
        )
    print("wrote", os.path.relpath(path, ROOT))


def read_png(path):
    data = open(path, "rb").read()
    pos, idat, w, h = 8, b"", 0, 0
    while pos < len(data):
        n = struct.unpack(">I", data[pos : pos + 4])[0]
        t = data[pos + 4 : pos + 8]
        body = data[pos + 8 : pos + 8 + n]
        if t == b"IHDR":
            w, h = struct.unpack(">II", body[:8])
        elif t == b"IDAT":
            idat += body
        pos += 12 + n
    raw = zlib.decompress(idat)
    stride, out, prev = w * 4, [], bytearray(w * 4)
    for y in range(h):
        f = raw[y * (stride + 1)]
        line = bytearray(raw[y * (stride + 1) + 1 : (y + 1) * (stride + 1)])
        for i in range(stride):
            a = line[i - 4] if i >= 4 else 0
            b = prev[i]
            c = prev[i - 4] if i >= 4 else 0
            if f == 1:
                line[i] = (line[i] + a) & 255
            elif f == 2:
                line[i] = (line[i] + b) & 255
            elif f == 3:
                line[i] = (line[i] + (a + b) // 2) & 255
            elif f == 4:
                p = a + b - c
                pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                line[i] = (line[i] + (a if pa <= pb and pa <= pc else b if pb <= pc else c)) & 255
        out += [tuple(line[x * 4 : x * 4 + 4]) for x in range(w)]
        prev = line
    return w, h, out


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write("\n")
    print("wrote", os.path.relpath(path, ROOT))


class Canvas:
    def __init__(self, w, h):
        self.w = w
        self.h = h
        self.px = [CLEAR] * (w * h)

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = rgba(c) if isinstance(c, int) else c

    def rect(self, u, v, w, h, fn):
        for y in range(h):
            for x in range(w):
                self.set(u + x, v + y, fn(x, y, w, h))


def flat(c):
    return lambda x, y, w, h: c


def palette_ramp(colors, top=0.0, bottom=None, dither=0.14, seed=1):
    if bottom is None:
        bottom = float(len(colors) - 1)

    def f(x, y, w, h):
        t = top + (bottom - top) * (y / max(1, h - 1))
        if dither > 0.0:
            t += (hash_noise(x, y, seed) - 0.5) * dither
        t = max(0.0, min(len(colors) - 1.001, t))
        i = int(t)
        return mix(colors[i], colors[i + 1], t - i)

    return f


def framed_panel(colors, edge_idx, seed=7):
    """Jappa-style brushed metal/stone panel with subtle top highlight and dark seam border."""
    def f(x, y, w, h):
        if x == 0 or y == 0 or x == w - 1 or y == h - 1:
            if y == 0 and x > 0 and x < w - 1:
                return colors[0]
            return colors[edge_idx]
        t = (y / max(1, h - 1)) * (len(colors) - 1.5)
        t += (hash_noise(x, y, seed) - 0.5) * 0.45
        t = max(0.0, min(len(colors) - 1.001, t))
        i = int(t)
        return mix(colors[i], colors[i + 1], t - i)

    return f


def box_uv(canvas, u, v, w, h, d, top, bottom, front, side, back, left_side=None):
    """Standard Mojang ModelPart box UV layout."""
    if left_side is None:
        left_side = side
    canvas.rect(u + d, v, w, d, top)
    canvas.rect(u + d + w, v, w, d, bottom)
    canvas.rect(u, v + d, d, h, side)
    canvas.rect(u + d, v + d, w, h, front)
    canvas.rect(u + d + w, v + d, d, h, left_side)
    canvas.rect(u + d + w + d, v + d, w, h, back)


# ==============================================================================
# 1. GREY SCOUT (64x64 + glow)
# ==============================================================================
def build_grey_scout():
    c = Canvas(64, 64)
    g = Canvas(64, 64)

    # Concept art palette: pale cool grey skin, dark violet-slate suit, brushed chrome trim, glowing cyan wand
    SKIN = [0xD6DCE4, 0xB8C2CE, 0x94A0AE, 0x6F7B8A, 0x525C6A]
    SUIT = [0x5B5170, 0x453C59, 0x322B42, 0x221C2E]
    CHROME = [0xD8E0EA, 0xACB6C4, 0x7D8796, 0x545C6A]
    EYE_DARK = 0x0A0C12
    EYE_SHEEN = 0x1D2534
    EYE_GLINT = 0xDCEEFF
    CYAN = [0xE4FFFF, 0x72FAFF, 0x28D4EC, 0x1292B0]

    # Head cranium: texOffs(0, 0), 9 x 7 x 9
    box_uv(
        c, 0, 0, 9, 7, 9,
        palette_ramp(SKIN, 0.0, 0.9, 0.2, seed=11),
        palette_ramp(SKIN, 2.5, 3.6, 0.15, seed=12),
        palette_ramp(SKIN, 0.4, 2.1, 0.18, seed=13),
        palette_ramp(SKIN, 0.8, 2.6, 0.2, seed=14),
        palette_ramp(SKIN, 1.0, 2.9, 0.2, seed=15),
    )
    # Subtle brow contour on top of cranium front
    fx, fy = 9, 9  # Front face of cranium is at (9, 9), size 9x7
    for x in range(1, 8):
        c.set(fx + x, fy + 0, SKIN[0])
    # Big glossy black slanted almond eyes (left & right on 9x7 face)
    eye_pixels = [
        (1, 2), (2, 2),
        (1, 3), (2, 3), (3, 3),
        (1, 4), (2, 4), (3, 4),
        (2, 5), (3, 5),
    ]
    for ex, ey in eye_pixels:
        c.set(fx + ex, fy + ey, EYE_DARK)
        c.set(fx + (8 - ex), fy + ey, EYE_DARK)
    # Subtle glossy sheen & bright specular highlight in each eye
    c.set(fx + 3, fy + 5, EYE_SHEEN)
    c.set(fx + 5, fy + 5, EYE_SHEEN)
    c.set(fx + 1, fy + 2, EYE_GLINT)
    c.set(fx + 6, fy + 2, EYE_GLINT)
    # Slit nostrils
    c.set(fx + 4, fy + 6, SKIN[4])

    # Head chin: texOffs(36, 0), 6 x 2 x 7
    box_uv(
        c, 36, 0, 6, 2, 7,
        flat(SKIN[2]),
        flat(SKIN[4]),
        palette_ramp(SKIN, 1.6, 2.8, 0.1, seed=16),
        palette_ramp(SKIN, 2.0, 3.2, 0.1, seed=17),
        palette_ramp(SKIN, 2.2, 3.4, 0.1, seed=18),
    )
    # Small mouth line on chin front (u=36+7=43, v=0+7=7)
    c.set(43 + 2, 7, SKIN[4])
    c.set(43 + 3, 7, SKIN[4])

    # Neck: texOffs(36, 10), 3 x 2 x 3
    box_uv(
        c, 36, 10, 3, 2, 3,
        flat(SKIN[3]), flat(SKIN[4]),
        flat(SKIN[2]), flat(SKIN[3]), flat(SKIN[4]),
    )

    # Torso: texOffs(0, 17), 6 x 11 x 4
    box_uv(
        c, 0, 17, 6, 11, 4,
        flat(CHROME[1]),
        flat(SUIT[3]),
        palette_ramp(SUIT, 0.2, 2.2, 0.25, seed=21),
        palette_ramp(SUIT, 0.8, 2.6, 0.2, seed=22),
        palette_ramp(SUIT, 0.9, 2.8, 0.2, seed=23),
    )
    # Chrome chest V-trim, belt & subtle cybernetic chest indicator on torso front (u=4, v=21, 6x11)
    tx, ty = 4, 21
    for x in range(6):
        c.set(tx + x, ty + 0, CHROME[0])
        c.set(tx + x, ty + 1, CHROME[1])
        c.set(tx + x, ty + 7, CHROME[2])  # silver belt
        c.set(tx + x, ty + 8, SUIT[3])
    # Center chest silver sternum strip & glowing cyan scout badge
    c.set(tx + 2, ty + 2, CHROME[1])
    c.set(tx + 3, ty + 2, CHROME[1])
    c.set(tx + 2, ty + 3, CHROME[2])
    c.set(tx + 3, ty + 3, CHROME[2])
    c.set(tx + 2, ty + 7, CYAN[2])
    c.set(tx + 3, ty + 7, CYAN[1])
    # Belt continues around sides & back
    for u_off in range(20):
        if not (4 <= u_off < 10):
            c.set(u_off, ty + 7, CHROME[3])
            c.set(u_off, ty + 8, SUIT[3])

    # Shoulder collar / pauldrons: texOffs(20, 17), 8 x 3 x 5
    box_uv(
        c, 20, 17, 8, 3, 5,
        framed_panel(CHROME, 2, seed=24),
        flat(CHROME[3]),
        framed_panel(CHROME, 2, seed=25),
        framed_panel(CHROME, 3, seed=26),
        framed_panel(CHROME, 3, seed=27),
    )
    # Center cutout on collar front looks dark violet
    c.set(20 + 5 + 3, 17 + 5 + 1, SUIT[2])
    c.set(20 + 5 + 4, 17 + 5 + 1, SUIT[2])
    c.set(20 + 5 + 3, 17 + 5 + 2, SUIT[2])
    c.set(20 + 5 + 4, 17 + 5 + 2, SUIT[2])

    # Arms: texOffs(0, 33), 3 x 13 x 3
    def arm_fn(shade_bias):
        def f(x, y, w, h):
            if y < 3:
                return CHROME[min(3, 1 + shade_bias)]
            if y == 3:
                return SUIT[3]
            if y >= 10:
                return SKIN[min(4, (y - 10) + shade_bias)]
            if y == 9:
                return CHROME[2]
            return SUIT[min(3, 1 + (1 if (x + y) % 3 == 0 else 0) + shade_bias)]
        return f

    box_uv(
        c, 0, 33, 3, 13, 3,
        flat(CHROME[0]), flat(SKIN[3]),
        arm_fn(0), arm_fn(1), arm_fn(1),
    )

    # Legs: texOffs(14, 33), 3 x 13 x 3
    def leg_fn(shade_bias):
        def f(x, y, w, h):
            if y >= 9:
                # Silver-grey tall scout boots
                return CHROME[min(3, (y - 9) // 2 + shade_bias)]
            if y == 8:
                return SUIT[3]
            if y == 4:
                return CHROME[3]  # knee band
            return SUIT[min(3, (1 if y > 4 else 0) + shade_bias)]
        return f

    box_uv(
        c, 14, 33, 3, 13, 3,
        flat(SUIT[2]), flat(CHROME[3]),
        leg_fn(0), leg_fn(1), leg_fn(1),
    )

    # Stun Wand Shaft: texOffs(28, 33), 1 x 1 x 8
    box_uv(
        c, 28, 33, 1, 1, 8,
        flat(CHROME[2]), flat(SUIT[3]),
        flat(CHROME[1]), palette_ramp(CHROME, 1.5, 3.0, 0.1, seed=30), flat(CHROME[3]),
    )
    # Stun Wand Chrome Collar: texOffs(28, 43), 2 x 2 x 2
    box_uv(
        c, 28, 43, 2, 2, 2,
        flat(CHROME[0]), flat(CHROME[3]),
        flat(CHROME[1]), flat(CHROME[2]), flat(CHROME[2]),
    )
    # Stun Wand Glowing Cyan Tip: texOffs(38, 43), 3 x 3 x 3
    def cyan_cube(x, y, w, h):
        if x == 1 and y == 1:
            return CYAN[0]
        if x == 0 or y == 0:
            return CYAN[1]
        return CYAN[2]

    box_uv(c, 38, 43, 3, 3, 3, cyan_cube, cyan_cube, cyan_cube, cyan_cube, cyan_cube)
    # Emissive glow layer: wand cyan crystal tip + subtle chest belt core!
    box_uv(g, 38, 43, 3, 3, 3, cyan_cube, cyan_cube, cyan_cube, cyan_cube, cyan_cube)
    g.set(tx + 2, ty + 7, CYAN[2])
    g.set(tx + 3, ty + 7, CYAN[1])

    png(os.path.join(TEX, "entity", "alien", "grey_scout.png"), 64, 64, c.px)
    png(os.path.join(TEX, "entity", "alien", "grey_scout_glow.png"), 64, 64, g.px)


# ==============================================================================
# 2. CRYSTAL MITE (64x64 + glow)
# ==============================================================================
def build_crystal_mite():
    c = Canvas(64, 64)
    g = Canvas(64, 64)

    # Concept art palette: dark purple-black meteorite basalt + bright violet-magenta star crystals
    BASALT = [0x584E68, 0x423852, 0x2F263D, 0x211A2C, 0x15101D]
    CRYSTAL = [0xF6D8FF, 0xDF98FF, 0xB858FA, 0x862ED6, 0x5C1AA4]
    EYE_CORE = 0xF4D4FF
    EYE_HALO = 0xB852FF

    def basalt_tex(bias=0.0, seed=40):
        def f(x, y, w, h):
            # Cracked basalt armor plating with subtle ridge highlights
            n = hash_noise(x, y, seed)
            t = bias + (y / max(1, h - 1)) * 1.4 + (n - 0.5) * 1.1
            if x == 0 or x == w - 1 or y == h - 1:
                t += 0.7
            elif y == 0:
                t -= 0.5
            # Occasional embedded tiny violet crystal fleck
            if n > 0.93 and w >= 5 and h >= 4 and 0 < x < w - 1 and 0 < y < h - 1:
                return CRYSTAL[2]
            t = max(0.0, min(len(BASALT) - 1.001, t))
            i = int(t)
            return mix(BASALT[i], BASALT[i + 1], t - i)
        return f

    def crystal_tex(seed=50):
        def f(x, y, w, h):
            # Brightest at the tip (y=0), deeper magenta-violet toward base
            t = (y / max(1, h - 1)) * 2.8 + (hash_noise(x, y, seed) - 0.5) * 0.45
            if y == 0:
                return CRYSTAL[0]
            if x == 0 and y < h - 1:
                t -= 0.45
            t = max(0.0, min(len(CRYSTAL) - 1.001, t))
            i = int(t)
            return mix(CRYSTAL[i], CRYSTAL[i + 1], t - i)
        return f

    # Head: texOffs(0, 0), 6 x 5 x 4
    box_uv(
        c, 0, 0, 6, 5, 4,
        basalt_tex(0.4, 41), basalt_tex(2.4, 42),
        basalt_tex(0.8, 43), basalt_tex(1.2, 44), basalt_tex(1.6, 45),
    )
    # Glowing lavender eyes on front of head (u=4, v=4, size 6x5)
    hx, hy = 4, 4
    for ex in (1, 4):
        c.set(hx + ex, hy + 2, EYE_CORE)
        c.set(hx + ex, hy + 3, EYE_HALO)
        g.set(hx + ex, hy + 2, EYE_CORE)
        g.set(hx + ex, hy + 3, EYE_HALO)

    # Antenna: texOffs(22, 0), 1 x 3 x 1
    box_uv(
        c, 22, 0, 1, 3, 1,
        flat(CRYSTAL[2]), flat(BASALT[4]),
        palette_ramp(BASALT, 0.5, 3.0, 0.1, 46),
        palette_ramp(BASALT, 1.0, 3.5, 0.1, 47),
        flat(BASALT[3]),
    )
    g.set(22 + 1, 0, CRYSTAL[2])

    # Thorax: texOffs(0, 10), 9 x 6 x 9
    box_uv(
        c, 0, 10, 9, 6, 9,
        basalt_tex(0.2, 51), basalt_tex(2.8, 52),
        basalt_tex(0.9, 53), basalt_tex(1.2, 54), basalt_tex(1.6, 55),
    )
    # Segmented dorsal plate seams on thorax top (u=9, v=10, 9x9)
    for x in range(9):
        c.set(9 + x, 10 + 3, BASALT[4])
        c.set(9 + x, 10 + 6, BASALT[4])
    # Glowing violet crystal veins embedded in thorax top
    for vx, vy in [(2, 2), (6, 2), (4, 5), (2, 7), (6, 7)]:
        c.set(9 + vx, 10 + vy, CRYSTAL[2])
        g.set(9 + vx, 10 + vy, CRYSTAL[3])

    # Main Crystal Spike: texOffs(38, 0), 3 x 6 x 3 (both base & glow!)
    for canvas in (c, g):
        box_uv(
            canvas, 38, 0, 3, 6, 3,
            flat(CRYSTAL[0]), flat(CRYSTAL[4]),
            crystal_tex(61), crystal_tex(62), crystal_tex(63),
        )

    # Mid Crystal Spike: texOffs(50, 0), 2 x 5 x 2 (both base & glow!)
    for canvas in (c, g):
        box_uv(
            canvas, 50, 0, 2, 5, 2,
            flat(CRYSTAL[0]), flat(CRYSTAL[4]),
            crystal_tex(64), crystal_tex(65), crystal_tex(66),
        )

    # Small Crystal Spike: texOffs(50, 8), 2 x 3 x 2 (both base & glow!)
    for canvas in (c, g):
        box_uv(
            canvas, 50, 8, 2, 3, 2,
            flat(CRYSTAL[0]), flat(CRYSTAL[4]),
            crystal_tex(67), crystal_tex(68), crystal_tex(69),
        )

    # Abdomen: texOffs(0, 26), 7 x 4 x 5
    box_uv(
        c, 0, 26, 7, 4, 5,
        basalt_tex(0.4, 71), basalt_tex(2.8, 72),
        basalt_tex(1.0, 73), basalt_tex(1.3, 74), basalt_tex(1.7, 75),
    )
    # Tail tip: texOffs(26, 26), 4 x 3 x 3
    box_uv(
        c, 26, 26, 4, 3, 3,
        basalt_tex(0.6, 76), basalt_tex(3.0, 77),
        basalt_tex(1.2, 78), basalt_tex(1.6, 79), basalt_tex(2.0, 80),
    )

    # Upper crab leg: texOffs(0, 36), 5 x 2 x 2
    box_uv(
        c, 0, 36, 5, 2, 2,
        palette_ramp(BASALT, 0.4, 1.8, 0.2, 81),
        flat(BASALT[4]),
        palette_ramp(BASALT, 1.0, 2.6, 0.2, 82),
        palette_ramp(BASALT, 1.2, 2.8, 0.2, 83),
        palette_ramp(BASALT, 1.4, 3.0, 0.2, 84),
    )
    # Lower crab leg: texOffs(0, 42), 2 x 5 x 2
    box_uv(
        c, 0, 42, 2, 5, 2,
        flat(BASALT[1]), flat(BASALT[4]),
        palette_ramp(BASALT, 1.0, 3.6, 0.2, 85),
        palette_ramp(BASALT, 1.4, 3.8, 0.2, 86),
        palette_ramp(BASALT, 1.8, 4.0, 0.2, 87),
    )

    png(os.path.join(TEX, "entity", "alien", "crystal_mite.png"), 64, 64, c.px)
    png(os.path.join(TEX, "entity", "alien", "crystal_mite_glow.png"), 64, 64, g.px)


# ==============================================================================
# 3. PROBE DRONE (64x64 + glow + probe_beam.png)
# ==============================================================================
def build_probe_drone():
    c = Canvas(64, 64)
    g = Canvas(64, 64)

    # Concept art palette: retro-scifi silver-chrome hull, dark obsidian under-hull, glowing emerald-cyan eye
    CHROME = [0xE4ECF4, 0xBCC8D6, 0x8F9CAE, 0x626E80, 0x3E4656]
    OBSIDIAN = [0x50566A, 0x393E4F, 0x262A38, 0x181B26]
    EMERALD = [0xD8FFF4, 0x52FFBE, 0x1AD898, 0x0C8C68]

    # Mid-hull core: texOffs(0, 0), 10 x 7 x 10
    box_uv(
        c, 0, 0, 10, 7, 10,
        framed_panel(CHROME, 3, seed=91),
        framed_panel(OBSIDIAN, 3, seed=92),
        framed_panel(CHROME, 3, seed=93),
        framed_panel(CHROME, 3, seed=94),
        framed_panel(CHROME, 4, seed=95),
    )
    # Dark obsidian equator groove around all 4 sides of mid-hull (v = 10..16)
    for u_x in range(40):
        c.set(u_x, 10 + 5, OBSIDIAN[2])
        c.set(u_x, 10 + 6, OBSIDIAN[3])
    # Small green status pips on left & right flanks of mid-hull
    for px_x in (4, 5, 24, 25):
        c.set(px_x, 10 + 3, EMERALD[1])
        g.set(px_x, 10 + 3, EMERALD[2])

    # Upper chrome cap: texOffs(0, 18), 8 x 2 x 8
    box_uv(
        c, 0, 18, 8, 2, 8,
        framed_panel(CHROME, 2, seed=96),
        flat(CHROME[4]),
        palette_ramp(CHROME, 0.2, 1.8, 0.15, 97),
        palette_ramp(CHROME, 0.5, 2.2, 0.15, 98),
        palette_ramp(CHROME, 0.8, 2.5, 0.15, 99),
    )

    # Lower obsidian under-hull: texOffs(0, 29), 8 x 2 x 8
    box_uv(
        c, 0, 29, 8, 2, 8,
        flat(OBSIDIAN[1]),
        framed_panel(OBSIDIAN, 3, seed=100),
        palette_ramp(OBSIDIAN, 0.4, 2.4, 0.15, 101),
        palette_ramp(OBSIDIAN, 0.8, 2.8, 0.15, 102),
        palette_ramp(OBSIDIAN, 1.0, 3.0, 0.15, 103),
    )

    # Bottom emitter collar: texOffs(34, 18), 5 x 2 x 5
    box_uv(
        c, 34, 18, 5, 2, 5,
        flat(OBSIDIAN[2]),
        flat(EMERALD[2]),
        palette_ramp(OBSIDIAN, 0.6, 2.6, 0.1, 104),
        palette_ramp(OBSIDIAN, 0.8, 2.8, 0.1, 105),
        palette_ramp(OBSIDIAN, 1.0, 3.0, 0.1, 106),
    )
    # Glowing bottom emitter face (bottom of 5x2x5 at u=34+5+5=44, v=18, size 5x5)
    for ey in range(5):
        for ex in range(5):
            if 1 <= ex <= 3 and 1 <= ey <= 3:
                col = EMERALD[0] if (ex == 2 and ey == 2) else EMERALD[1]
            else:
                col = EMERALD[3]
            c.set(44 + ex, 18 + ey, col)
            g.set(44 + ex, 18 + ey, col)
    # Thin glowing emerald ring at bottom row of emitter collar sides
    for rx in range(20):
        c.set(34 + rx, 18 + 5 + 1, EMERALD[2])
        g.set(34 + rx, 18 + 5 + 1, EMERALD[2])

    # Front camera housing & glowing emerald-cyan lens eye: texOffs(34, 26), 6 x 6 x 2
    box_uv(
        c, 34, 26, 6, 6, 2,
        flat(CHROME[1]), flat(OBSIDIAN[2]),
        framed_panel(CHROME, 3, seed=107),
        palette_ramp(CHROME, 1.2, 3.0, 0.1, 108),
        flat(OBSIDIAN[3]),
    )
    # Front 6x6 face is at (u=34+2=36, v=26+2=28)
    lx, ly = 36, 28
    # Outer bezel is bright chrome; inner 4x4 is recessed glowing emerald-cyan lens
    for y in range(1, 5):
        for x in range(1, 5):
            if (x in (2, 3)) and (y in (2, 3)):
                col = EMERALD[0] if (x == 2 and y == 2) else EMERALD[1]
            else:
                col = EMERALD[2]
            c.set(lx + x, ly + y, col)
            g.set(lx + x, ly + y, col)

    # Side thruster/stabilizer pods: texOffs(0, 40), 2 x 4 x 6
    box_uv(
        c, 0, 40, 2, 4, 6,
        flat(CHROME[0]), flat(OBSIDIAN[2]),
        framed_panel(CHROME, 3, seed=109),
        framed_panel(CHROME, 3, seed=110),
        framed_panel(OBSIDIAN, 3, seed=111),
    )
    # Dark thruster recess along side pod outer face
    for tz in range(1, 5):
        c.set(0 + tz, 40 + 6 + 2, OBSIDIAN[3])
        c.set(0 + 6 + 2 + tz, 40 + 6 + 2, OBSIDIAN[3])

    # Rear stabilizer fin/vent: texOffs(18, 40), 6 x 4 x 2
    box_uv(
        c, 18, 40, 6, 4, 2,
        flat(CHROME[1]), flat(OBSIDIAN[2]),
        framed_panel(OBSIDIAN, 3, seed=112),
        palette_ramp(CHROME, 1.0, 3.0, 0.1, 113),
        framed_panel(OBSIDIAN, 3, seed=114),
    )
    # Glowing emerald thruster slit on rear vent back face (u=18+2+6+2=28, v=40+2=42)
    for vx in range(1, 5):
        c.set(28 + vx, 42 + 1, EMERALD[2])
        g.set(28 + vx, 42 + 1, EMERALD[2])

    # Antenna Hub Plate: texOffs(36, 40), 5 x 1 x 5
    box_uv(
        c, 36, 40, 5, 1, 5,
        framed_panel(CHROME, 2, seed=115),
        flat(OBSIDIAN[3]),
        flat(CHROME[2]), flat(CHROME[3]), flat(CHROME[3]),
    )
    # Antenna Rod: texOffs(0, 52), 1 x 6 x 1
    box_uv(
        c, 0, 52, 1, 6, 1,
        flat(CHROME[0]), flat(OBSIDIAN[3]),
        palette_ramp(CHROME, 0.5, 3.5, 0.1, 116),
        palette_ramp(CHROME, 1.0, 3.8, 0.1, 117),
        flat(OBSIDIAN[2]),
    )
    # Antenna Tip: texOffs(6, 52), 2 x 2 x 1
    box_uv(
        c, 6, 52, 2, 2, 1,
        flat(CHROME[0]), flat(CHROME[3]),
        flat(CHROME[1]), flat(CHROME[2]), flat(CHROME[2]),
    )

    png(os.path.join(TEX, "entity", "alien", "probe_drone.png"), 64, 64, c.px)
    png(os.path.join(TEX, "entity", "alien", "probe_drone_glow.png"), 64, 64, g.px)

    # Probe scanning beam texture (16x16 vertical emerald-cyan beam with crisp scan-pixel shimmer)
    beam = Canvas(16, 16)
    for y in range(16):
        # Fades smoothly from bright at emitter (y=0) to translucent at bottom (y=15)
        fade = 1.0 - (y / 15.5) ** 1.15
        for x in range(16):
            edge = 1.0 - abs((x - 7.5) / 8.0) ** 1.8
            spark = 1.0 if ((x + y * 3) % 7 == 0 and y > 3) else 0.72
            alpha = int(max(0, min(255, fade * edge * spark * 220)))
            col = EMERALD[0] if (y < 4 and 5 <= x <= 10) else EMERALD[1] if y < 10 else EMERALD[2]
            beam.set(x, y, rgba(col, alpha))
    png(os.path.join(TEX, "entity", "alien", "probe_beam.png"), 16, 16, beam.px)


# ==============================================================================
# 4. STUN BOLT PROJECTILE TEXTURE (16x16 glowing cyan energy orb)
# ==============================================================================
def build_stun_bolt():
    b = Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            dx = (x - 7.5) / 7.5
            dy = (y - 7.5) / 7.5
            r = math.hypot(dx, dy)
            if r > 1.0:
                continue
            if r < 0.34:
                b.set(x, y, rgba(0xF0FFFF, 255))
            elif r < 0.62:
                b.set(x, y, rgba(0x64F8FF, 220))
            else:
                a = int(max(0, (1.0 - r) / 0.38 * 165))
                b.set(x, y, rgba(0x1AC8EC, a))
    png(os.path.join(TEX, "entity", "alien", "stun_bolt.png"), 16, 16, b.px)


# ==============================================================================
# 5. SPAWN EGGS & ALIEN STUN WAND ITEM
# ==============================================================================
def build_items():
    # Spawn egg mask from existing mod spawn egg
    _, _, egg_src = read_png(os.path.join(TEX, "item", "alien_spawn_egg.png"))
    inside = [[egg_src[y * 16 + x][3] > 0 for x in range(16)] for y in range(16)]

    def make_egg(name, base, spots):
        px = []
        for y in range(16):
            for x in range(16):
                if not inside[y][x]:
                    px.append(CLEAR)
                    continue
                edge = any(
                    not (0 <= x + dx < 16 and 0 <= y + dy < 16 and inside[y + dy][x + dx])
                    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))
                )
                if (x, y) in spots:
                    c = spots[(x, y)]
                elif edge:
                    c = base[3]
                else:
                    t = (x + y - 8) / 16.0
                    c = base[0] if t < 0.25 else base[1] if t < 0.7 else base[2]
                px.append(rgba(c))
        png(os.path.join(TEX, "item", name + ".png"), 16, 16, px)
        write_json(
            os.path.join(MODELS, name + ".json"),
            {"parent": "minecraft:item/generated", "textures": {"layer0": "tomyen:item/" + name}},
        )
        write_json(
            os.path.join(ITEMS, name + ".json"),
            {"model": {"type": "minecraft:model", "model": "tomyen:item/" + name}},
        )

    # Grey Scout Spawn Egg: pale alien-grey shell with big glossy black eyes + cyan wand glint
    scout_spots = {}
    for x, y in [(4, 6), (4, 7), (5, 7), (6, 7), (5, 8), (6, 8)]:
        scout_spots[(x, y)] = 0x0A0C12
        scout_spots[(15 - x, y)] = 0x0A0C12
    scout_spots[(5, 7)] = 0xDCEEFF
    scout_spots[(10, 7)] = 0xDCEEFF
    scout_spots[(7, 11)] = 0x48F4FF
    scout_spots[(8, 11)] = 0x90FFFF
    scout_spots[(7, 12)] = 0x3C3352
    scout_spots[(8, 12)] = 0x3C3352
    make_egg("grey_scout_spawn_egg", [0xD6DCE4, 0xB0BAC8, 0x7A8696, 0x2B243A], scout_spots)

    # Crystal Mite Spawn Egg: dark meteorite basalt shell bursting with bright violet-magenta crystal spots
    mite_spots = {
        (6, 3): 0xF6D8FF, (7, 4): 0xDF98FF, (8, 4): 0xB858FA, (9, 3): 0xDF98FF,
        (4, 6): 0xDF98FF, (5, 6): 0xB858FA, (5, 7): 0x862ED6,
        (10, 6): 0xF6D8FF, (11, 7): 0xB858FA, (10, 7): 0x862ED6,
        (7, 8): 0xDF98FF, (8, 8): 0xF6D8FF, (7, 9): 0xB858FA,
        (5, 11): 0xB858FA, (10, 11): 0xDF98FF,
    }
    make_egg("crystal_mite_spawn_egg", [0x504462, 0x352B46, 0x221B30, 0x120D1A], mite_spots)

    # Probe Drone Spawn Egg: chrome/silver top & dark obsidian bottom with glowing emerald-cyan lens eye
    drone_spots = {}
    for y in range(10, 14):
        for x in range(3, 13):
            if inside[y][x]:
                drone_spots[(x, y)] = 0x2A2E3D if y < 12 else 0x1A1D29
    for y in range(6, 10):
        for x in range(6, 10):
            if x in (7, 8) and y in (7, 8):
                drone_spots[(x, y)] = 0xD8FFF4 if (x == 7 and y == 7) else 0x52FFBE
            else:
                drone_spots[(x, y)] = 0x1AD898
    drone_spots[(7, 12)] = 0x52FFBE
    drone_spots[(8, 12)] = 0x1AD898
    make_egg("probe_drone_spawn_egg", [0xE4ECF4, 0xB8C4D4, 0x7A8698, 0x262B38], drone_spots)

    # Alien Stun Wand (16x16 Jappa handheld sprite)
    wand_rows = [
        "................",
        "...........ooo..",
        "..........ocwwo.",
        ".........ocwwwco",
        ".........ocwccco",
        "........omoccco.",
        ".......omlmooo..",
        "......odmmdo....",
        ".....odvmdo.....",
        "....odvvdo......",
        "...odmvdo.......",
        "..odvvdo........",
        ".ommdo..........",
        ".omdo...........",
        "..oo............",
        "................",
    ]
    wand_pal = {
        "o": 0x141822,
        "w": 0xE6FFFF,
        "c": 0x3EEBFF,
        "l": 0xD8E2EE,
        "m": 0x909CAE,
        "d": 0x4E5768,
        "v": 0x453B5E,
    }
    wpx = []
    for row in wand_rows:
        assert len(row) == 16, row
        wpx += [CLEAR if ch == "." else rgba(wand_pal[ch]) for ch in row]
    png(os.path.join(TEX, "item", "alien_stun_wand.png"), 16, 16, wpx)
    write_json(
        os.path.join(MODELS, "alien_stun_wand.json"),
        {"parent": "minecraft:item/handheld", "textures": {"layer0": "tomyen:item/alien_stun_wand"}},
    )
    write_json(
        os.path.join(ITEMS, "alien_stun_wand.json"),
        {"model": {"type": "minecraft:model", "model": "tomyen:item/alien_stun_wand"}},
    )


if __name__ == "__main__":
    build_grey_scout()
    build_crystal_mite()
    build_probe_drone()
    build_stun_bolt()
    build_items()
    print("Alien & Meteor Mobs textures built successfully!")
