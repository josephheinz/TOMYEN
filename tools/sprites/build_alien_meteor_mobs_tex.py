"""Builds calm, authentic Mojang Jappa-style entity textures, emissive glow textures, spawn eggs,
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

Zero random noise, zero harsh picture-frame outlines; smooth broad surfaces with tight 3-4 value ramps.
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


def smooth_ramp(colors, top=0.0, bottom=None):
    """Pure, calm top-to-bottom Mojang gradient (zero noise, zero borders)."""
    if bottom is None:
        bottom = float(len(colors) - 1)

    def f(x, y, w, h):
        t = top + (bottom - top) * (y / max(1, h - 1))
        t = max(0.0, min(len(colors) - 1.001, t))
        i = int(t)
        return mix(colors[i], colors[i + 1], t - i)

    return f


def calm_panel(colors, top_idx=0, mid_idx=1, bot_idx=2):
    """Clean brushed metal/armor surface: gentle top highlight and soft bottom shade, zero box-frame."""
    def f(x, y, w, h):
        if h <= 2:
            return colors[top_idx] if y == 0 else colors[mid_idx]
        if y == 0:
            return colors[top_idx]
        if y == h - 1:
            return colors[bot_idx]
        t = (y - 1) / max(1, h - 3)
        return mix(colors[mid_idx], colors[bot_idx], t * 0.45)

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
# Smooth classic pale silver-grey skin & clean dark-violet scout suit (zero static!).
# ==============================================================================
def build_grey_scout():
    c = Canvas(64, 64)
    g = Canvas(64, 64)

    # Tight, calm 4-value ramps (~14 RGB steps)
    SKIN = [0xD2DAE2, 0xC2CCD6, 0xB0BBC7, 0x9AA6B4]
    SUIT = [0x53496B, 0x453C5B, 0x38304B, 0x2C253C]
    CHROME = [0xDAE2EC, 0xC2CCD8, 0xA6B2C0, 0x8793A2]
    EYE_DARK = 0x0B0E16
    EYE_SHEEN = 0x212B3D
    EYE_GLINT = 0xE6F4FF
    CYAN = [0xE6FFFF, 0x72FAFF, 0x2AD6EE, 0x1696B4]

    # Head cranium: texOffs(0, 0), 9 x 7 x 9 — smooth pale silver-grey
    box_uv(
        c, 0, 0, 9, 7, 9,
        smooth_ramp(SKIN, 0.0, 0.5),
        flat(SKIN[3]),
        smooth_ramp(SKIN, 0.2, 1.8),
        smooth_ramp(SKIN, 0.6, 2.2),
        smooth_ramp(SKIN, 0.9, 2.5),
    )
    # Soft crown highlight + crisp glossy almond eyes on cranium front (9, 9) 9x7
    fx, fy = 9, 9
    for x in range(1, 8):
        c.set(fx + x, fy + 0, SKIN[0])
    eye_pixels = [
        (1, 2), (2, 2),
        (1, 3), (2, 3), (3, 3),
        (1, 4), (2, 4), (3, 4),
        (2, 5), (3, 5),
    ]
    for ex, ey in eye_pixels:
        c.set(fx + ex, fy + ey, EYE_DARK)
        c.set(fx + (8 - ex), fy + ey, EYE_DARK)
    c.set(fx + 3, fy + 5, EYE_SHEEN)
    c.set(fx + 5, fy + 5, EYE_SHEEN)
    c.set(fx + 1, fy + 2, EYE_GLINT)
    c.set(fx + 6, fy + 2, EYE_GLINT)
    c.set(fx + 4, fy + 6, SKIN[3])

    # Head chin: texOffs(36, 0), 6 x 2 x 7
    box_uv(
        c, 36, 0, 6, 2, 7,
        flat(SKIN[2]),
        flat(SKIN[3]),
        smooth_ramp(SKIN, 1.4, 2.4),
        smooth_ramp(SKIN, 1.8, 2.7),
        smooth_ramp(SKIN, 2.0, 2.9),
    )
    c.set(43 + 2, 7, SKIN[3])
    c.set(43 + 3, 7, SKIN[3])

    # Neck: texOffs(36, 10), 3 x 2 x 3
    box_uv(
        c, 36, 10, 3, 2, 3,
        flat(SKIN[2]), flat(SKIN[3]),
        flat(SKIN[2]), flat(SKIN[3]), flat(SKIN[3]),
    )

    # Torso: texOffs(0, 17), 6 x 11 x 4 — smooth dark-violet scout tunic
    box_uv(
        c, 0, 17, 6, 11, 4,
        flat(CHROME[1]),
        flat(SUIT[3]),
        smooth_ramp(SUIT, 0.2, 2.0),
        smooth_ramp(SUIT, 0.6, 2.4),
        smooth_ramp(SUIT, 0.9, 2.6),
    )
    # Clean chrome chest trim, belt & glowing cyan scout core on front (4, 21) 6x11
    tx, ty = 4, 21
    for x in range(6):
        c.set(tx + x, ty + 0, CHROME[0])
        c.set(tx + x, ty + 1, CHROME[1])
        c.set(tx + x, ty + 7, CHROME[2])
        c.set(tx + x, ty + 8, SUIT[3])
    c.set(tx + 2, ty + 2, CHROME[1])
    c.set(tx + 3, ty + 2, CHROME[1])
    c.set(tx + 2, ty + 3, CHROME[2])
    c.set(tx + 3, ty + 3, CHROME[2])
    c.set(tx + 2, ty + 7, CYAN[2])
    c.set(tx + 3, ty + 7, CYAN[1])
    for u_off in range(20):
        if not (4 <= u_off < 10):
            c.set(u_off, ty + 7, CHROME[3])
            c.set(u_off, ty + 8, SUIT[3])

    # Shoulder collar / pauldrons: texOffs(20, 17), 8 x 3 x 5 — clean brushed chrome
    box_uv(
        c, 20, 17, 8, 3, 5,
        calm_panel(CHROME, 0, 1, 2),
        flat(CHROME[3]),
        calm_panel(CHROME, 0, 1, 2),
        calm_panel(CHROME, 1, 2, 3),
        calm_panel(CHROME, 1, 2, 3),
    )
    c.set(20 + 5 + 3, 17 + 5 + 1, SUIT[2])
    c.set(20 + 5 + 4, 17 + 5 + 1, SUIT[2])
    c.set(20 + 5 + 3, 17 + 5 + 2, SUIT[2])
    c.set(20 + 5 + 4, 17 + 5 + 2, SUIT[2])

    # Arms: texOffs(0, 33), 3 x 13 x 3 — clean chrome shoulder, smooth violet sleeve, chrome cuff, grey hand
    def arm_fn(bias):
        def f(x, y, w, h):
            if y < 3:
                return CHROME[min(3, (0 if y == 0 else 1) + bias)]
            if y == 3:
                return SUIT[3]
            if y >= 10:
                return SKIN[min(3, (y - 10) // 2 + bias)]
            if y == 9:
                return CHROME[min(3, 2 + bias)]
            return SUIT[min(3, (0 if y < 6 else 1) + bias)]
        return f

    box_uv(c, 0, 33, 3, 13, 3, flat(CHROME[0]), flat(SKIN[3]), arm_fn(0), arm_fn(1), arm_fn(1))

    # Legs: texOffs(14, 33), 3 x 13 x 3 — smooth violet trousers + clean silver boots
    def leg_fn(bias):
        def f(x, y, w, h):
            if y >= 9:
                return CHROME[min(3, (y - 9) // 2 + bias)]
            if y == 8:
                return SUIT[3]
            if y == 4:
                return CHROME[3]
            return SUIT[min(3, (1 if y > 4 else 0) + bias)]
        return f

    box_uv(c, 14, 33, 3, 13, 3, flat(SUIT[2]), flat(CHROME[3]), leg_fn(0), leg_fn(1), leg_fn(1))

    # Stun Wand Shaft: texOffs(28, 33), 1 x 1 x 8
    box_uv(
        c, 28, 33, 1, 1, 8,
        flat(CHROME[2]), flat(SUIT[3]),
        flat(CHROME[1]), smooth_ramp(CHROME, 1.2, 2.8), flat(CHROME[3]),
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
    box_uv(g, 38, 43, 3, 3, 3, cyan_cube, cyan_cube, cyan_cube, cyan_cube, cyan_cube)
    g.set(tx + 2, ty + 7, CYAN[2])
    g.set(tx + 3, ty + 7, CYAN[1])

    png(os.path.join(TEX, "entity", "alien", "grey_scout.png"), 64, 64, c.px)
    png(os.path.join(TEX, "entity", "alien", "grey_scout_glow.png"), 64, 64, g.px)


# ==============================================================================
# 2. CRYSTAL MITE (64x64 + glow)
# Calm dark-basalt carapace with crisp bright violet-magenta amethyst-style crystal clusters.
# ==============================================================================
def build_crystal_mite():
    c = Canvas(64, 64)
    g = Canvas(64, 64)

    # Tight, calm basalt ramp (~12 RGB steps, zero static!)
    BASALT = [0x4B425C, 0x3D354D, 0x30293E, 0x241E30, 0x1A1524]
    # Crisp Minecraft Amethyst-inspired crystal ramp
    CRYSTAL = [0xF8DCFF, 0xE29CFF, 0xBE5EFC, 0x9036DE, 0x6720B0]
    EYE_CORE = 0xF6DAFF
    EYE_HALO = 0xBE58FF

    def calm_basalt(bias=0.0):
        def f(x, y, w, h):
            t = bias + (y / max(1, h - 1)) * 1.15
            t = max(0.0, min(len(BASALT) - 1.001, t))
            i = int(t)
            return mix(BASALT[i], BASALT[i + 1], t - i)
        return f

    def amethyst_facet(bias=0.0):
        """Clean faceted Minecraft Amethyst gradient: bright crystal tip & specular left edge, deep base."""
        def f(x, y, w, h):
            if y == 0:
                return CRYSTAL[0]
            t = bias + (y / max(1, h - 1)) * 2.9
            if x == 0 and y < h - 1:
                t = max(0.2, t - 0.55)
            elif x == w - 1 and w >= 3:
                t += 0.35
            t = max(0.0, min(len(CRYSTAL) - 1.001, t))
            i = int(t)
            return mix(CRYSTAL[i], CRYSTAL[i + 1], t - i)
        return f

    # Head: texOffs(0, 0), 6 x 5 x 4
    box_uv(
        c, 0, 0, 6, 5, 4,
        calm_basalt(0.2), flat(BASALT[4]),
        calm_basalt(0.7), calm_basalt(1.2), calm_basalt(1.6),
    )
    # Glowing lavender eyes on front of head (u=4, v=4, 6x5)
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
        smooth_ramp(BASALT, 0.5, 2.8),
        smooth_ramp(BASALT, 0.9, 3.2),
        flat(BASALT[3]),
    )
    g.set(22 + 1, 0, CRYSTAL[2])

    # Thorax: texOffs(0, 10), 9 x 6 x 9 — smooth dark basalt plates with clean dorsal segments
    box_uv(
        c, 0, 10, 9, 6, 9,
        calm_basalt(0.1), flat(BASALT[4]),
        calm_basalt(0.8), calm_basalt(1.2), calm_basalt(1.6),
    )
    # Clean segmented carapace seams on thorax top (u=9, v=10, 9x9) with gentle ridge highlight
    for x in range(9):
        c.set(9 + x, 10 + 3, BASALT[4])
        c.set(9 + x, 10 + 2, BASALT[0])
        c.set(9 + x, 10 + 6, BASALT[4])
        c.set(9 + x, 10 + 5, BASALT[0])
    # Two small cohesive embedded crystal root clusters (not random dots)
    for vx, vy in [(2, 1), (3, 1), (5, 4), (6, 4)]:
        c.set(9 + vx, 10 + vy, CRYSTAL[2])
        g.set(9 + vx, 10 + vy, CRYSTAL[3])

    # Crystal Spikes (both base & glow!) — clean crisp amethyst clusters
    for canvas in (c, g):
        box_uv(
            canvas, 38, 0, 3, 6, 3,
            flat(CRYSTAL[0]), flat(CRYSTAL[4]),
            amethyst_facet(0.0), amethyst_facet(0.35), amethyst_facet(0.6),
        )
        box_uv(
            canvas, 50, 0, 2, 5, 2,
            flat(CRYSTAL[0]), flat(CRYSTAL[4]),
            amethyst_facet(0.0), amethyst_facet(0.35), amethyst_facet(0.6),
        )
        box_uv(
            canvas, 50, 8, 2, 3, 2,
            flat(CRYSTAL[0]), flat(CRYSTAL[4]),
            amethyst_facet(0.0), amethyst_facet(0.35), amethyst_facet(0.6),
        )

    # Abdomen: texOffs(0, 26), 7 x 4 x 5
    box_uv(
        c, 0, 26, 7, 4, 5,
        calm_basalt(0.3), flat(BASALT[4]),
        calm_basalt(0.9), calm_basalt(1.3), calm_basalt(1.7),
    )
    # Tail tip: texOffs(26, 26), 4 x 3 x 3
    box_uv(
        c, 26, 26, 4, 3, 3,
        calm_basalt(0.5), flat(BASALT[4]),
        calm_basalt(1.1), calm_basalt(1.5), calm_basalt(1.9),
    )

    # Crab legs: upper (0, 36) 5x2x2 and lower (0, 42) 2x5x2
    box_uv(
        c, 0, 36, 5, 2, 2,
        calm_basalt(0.3), flat(BASALT[4]),
        calm_basalt(0.9), calm_basalt(1.2), calm_basalt(1.5),
    )
    box_uv(
        c, 0, 42, 2, 5, 2,
        flat(BASALT[1]), flat(BASALT[4]),
        calm_basalt(0.9), calm_basalt(1.3), calm_basalt(1.7),
    )

    png(os.path.join(TEX, "entity", "alien", "crystal_mite.png"), 64, 64, c.px)
    png(os.path.join(TEX, "entity", "alien", "crystal_mite_glow.png"), 64, 64, g.px)


# ==============================================================================
# 3. PROBE DRONE (64x64 + glow + probe_beam.png)
# Clean smooth retro-chrome panels & glowing emerald scanner lens (zero static/borders!).
# ==============================================================================
def build_probe_drone():
    c = Canvas(64, 64)
    g = Canvas(64, 64)

    CHROME = [0xE2EAF2, 0xCBD6E2, 0xB0BCCB, 0x92A0B0, 0x738090]
    OBSIDIAN = [0x4B5164, 0x3C4152, 0x2E3240, 0x222530]
    EMERALD = [0xDCFFF4, 0x56FFBE, 0x1ED898, 0x0F946E]

    # Mid-hull core: texOffs(0, 0), 10 x 7 x 10 — smooth brushed chrome panels
    box_uv(
        c, 0, 0, 10, 7, 10,
        calm_panel(CHROME, 0, 1, 2),
        calm_panel(OBSIDIAN, 1, 2, 3),
        calm_panel(CHROME, 0, 1, 2),
        calm_panel(CHROME, 1, 2, 3),
        calm_panel(CHROME, 1, 2, 3),
    )
    # Clean dark obsidian equator band around lower rim of mid-hull (v = 10..16)
    for u_x in range(40):
        c.set(u_x, 10 + 5, OBSIDIAN[1])
        c.set(u_x, 10 + 6, OBSIDIAN[2])
    # Crisp glowing emerald status pips on flanks
    for px_x in (4, 5, 24, 25):
        c.set(px_x, 10 + 3, EMERALD[1])
        g.set(px_x, 10 + 3, EMERALD[1])

    # Upper chrome cap: texOffs(0, 18), 8 x 2 x 8
    box_uv(
        c, 0, 18, 8, 2, 8,
        calm_panel(CHROME, 0, 0, 1),
        flat(CHROME[4]),
        smooth_ramp(CHROME, 0.2, 1.4),
        smooth_ramp(CHROME, 0.5, 1.8),
        smooth_ramp(CHROME, 0.8, 2.0),
    )

    # Lower obsidian under-hull: texOffs(0, 29), 8 x 2 x 8
    box_uv(
        c, 0, 29, 8, 2, 8,
        flat(OBSIDIAN[1]),
        calm_panel(OBSIDIAN, 1, 2, 3),
        smooth_ramp(OBSIDIAN, 0.5, 2.0),
        smooth_ramp(OBSIDIAN, 0.8, 2.3),
        smooth_ramp(OBSIDIAN, 1.0, 2.6),
    )

    # Bottom emitter collar: texOffs(34, 18), 5 x 2 x 5
    box_uv(
        c, 34, 18, 5, 2, 5,
        flat(OBSIDIAN[1]),
        flat(EMERALD[2]),
        smooth_ramp(OBSIDIAN, 0.6, 2.2),
        smooth_ramp(OBSIDIAN, 0.9, 2.5),
        smooth_ramp(OBSIDIAN, 1.1, 2.7),
    )
    for ey in range(5):
        for ex in range(5):
            if 1 <= ex <= 3 and 1 <= ey <= 3:
                col = EMERALD[0] if (ex == 2 and ey == 2) else EMERALD[1]
            else:
                col = EMERALD[3]
            c.set(44 + ex, 18 + ey, col)
            g.set(44 + ex, 18 + ey, col)
    for rx in range(20):
        c.set(34 + rx, 18 + 5 + 1, EMERALD[2])
        g.set(34 + rx, 18 + 5 + 1, EMERALD[2])

    # Front camera housing & glowing emerald scanner lens: texOffs(34, 26), 6 x 6 x 2
    box_uv(
        c, 34, 26, 6, 6, 2,
        flat(CHROME[0]), flat(OBSIDIAN[2]),
        calm_panel(CHROME, 0, 1, 2),
        calm_panel(CHROME, 1, 2, 3),
        flat(OBSIDIAN[2]),
    )
    lx, ly = 36, 28
    for y in range(1, 5):
        for x in range(1, 5):
            if x in (2, 3) and y in (2, 3):
                col = EMERALD[0] if (x == 2 and y == 2) else EMERALD[1]
            else:
                col = EMERALD[2]
            c.set(lx + x, ly + y, col)
            g.set(lx + x, ly + y, col)

    # Side stabilizer pods: texOffs(0, 40), 2 x 4 x 6
    box_uv(
        c, 0, 40, 2, 4, 6,
        flat(CHROME[0]), flat(OBSIDIAN[2]),
        calm_panel(CHROME, 0, 1, 2),
        calm_panel(CHROME, 1, 2, 3),
        calm_panel(OBSIDIAN, 1, 2, 3),
    )
    for tz in range(1, 5):
        c.set(0 + tz, 40 + 6 + 2, OBSIDIAN[2])
        c.set(0 + 6 + 2 + tz, 40 + 6 + 2, OBSIDIAN[2])

    # Rear stabilizer fin/vent: texOffs(18, 40), 6 x 4 x 2
    box_uv(
        c, 18, 40, 6, 4, 2,
        flat(CHROME[1]), flat(OBSIDIAN[2]),
        calm_panel(OBSIDIAN, 0, 1, 2),
        calm_panel(CHROME, 1, 2, 3),
        calm_panel(OBSIDIAN, 0, 1, 2),
    )
    for vx in range(1, 5):
        c.set(28 + vx, 42 + 1, EMERALD[1])
        g.set(28 + vx, 42 + 1, EMERALD[1])

    # Antenna Hub Plate: texOffs(36, 40), 5 x 1 x 5
    box_uv(
        c, 36, 40, 5, 1, 5,
        calm_panel(CHROME, 0, 1, 2),
        flat(OBSIDIAN[3]),
        flat(CHROME[2]), flat(CHROME[3]), flat(CHROME[3]),
    )
    # Antenna Rod: texOffs(0, 52), 1 x 6 x 1
    box_uv(
        c, 0, 52, 1, 6, 1,
        flat(CHROME[0]), flat(OBSIDIAN[3]),
        smooth_ramp(CHROME, 0.5, 3.0),
        smooth_ramp(CHROME, 0.9, 3.4),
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

    # Probe scanning beam texture (16x16 clean vertical emerald-cyan beam)
    beam = Canvas(16, 16)
    for y in range(16):
        fade = 1.0 - (y / 15.5) ** 1.15
        for x in range(16):
            edge = 1.0 - abs((x - 7.5) / 8.0) ** 1.8
            band = 0.92 if (y % 4 == 0) else 0.78
            alpha = int(max(0, min(255, fade * edge * band * 215)))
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
    make_egg("grey_scout_spawn_egg", [0xD2DAE2, 0xB0BBC7, 0x7E8A9A, 0x2B243A], scout_spots)

    mite_spots = {
        (6, 3): 0xF8DCFF, (7, 4): 0xE29CFF, (8, 4): 0xBE5EFC, (9, 3): 0xE29CFF,
        (4, 6): 0xE29CFF, (5, 6): 0xBE5EFC, (5, 7): 0x9036DE,
        (10, 6): 0xF8DCFF, (11, 7): 0xBE5EFC, (10, 7): 0x9036DE,
        (7, 8): 0xE29CFF, (8, 8): 0xF8DCFF, (7, 9): 0xBE5EFC,
        (5, 11): 0xBE5EFC, (10, 11): 0xE29CFF,
    }
    make_egg("crystal_mite_spawn_egg", [0x4B425C, 0x362E46, 0x241E30, 0x14101C], mite_spots)

    drone_spots = {}
    for y in range(10, 14):
        for x in range(3, 13):
            if inside[y][x]:
                drone_spots[(x, y)] = 0x303545 if y < 12 else 0x222530
    for y in range(6, 10):
        for x in range(6, 10):
            if x in (7, 8) and y in (7, 8):
                drone_spots[(x, y)] = 0xDCFFF4 if (x == 7 and y == 7) else 0x56FFBE
            else:
                drone_spots[(x, y)] = 0x1ED898
    drone_spots[(7, 12)] = 0x56FFBE
    drone_spots[(8, 12)] = 0x1ED898
    make_egg("probe_drone_spawn_egg", [0xE2EAF2, 0xB8C4D4, 0x8290A2, 0x282D3B], drone_spots)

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
    print("Calm Mojang Jappa Alien & Meteor Mobs textures built successfully!")
