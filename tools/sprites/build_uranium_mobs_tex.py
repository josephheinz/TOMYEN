#!/usr/bin/env python3
"""Generate calm, authentic Mojang Jappa-style textures for the 2 Uranium Mutant Mobs,
spawn eggs, Anti-Radiation Milk Bucket, and Radiation Shield mob effect icon.

Zero random per-pixel static or dark cube borders:
  - Glowing Rat King: calm soft-brown Minecraft-mouse fur + crisp glowing lime-green veins & eyes.
  - Two-Headed Cow: classic vanilla Minecraft Cow clean blocky brown-and-cream patches +
    crisp glowing lime-green radioactive spots.

Outputs (relative to repo root):
  src/main/resources/assets/tomyen/textures/entity/uranium/glowing_rat_king.png
  src/main/resources/assets/tomyen/textures/entity/uranium/glowing_rat_king_glow.png
  src/main/resources/assets/tomyen/textures/entity/uranium/two_headed_cow.png
  src/main/resources/assets/tomyen/textures/entity/uranium/two_headed_cow_glow.png
  src/main/resources/assets/tomyen/textures/item/anti_radiation_milk_bucket.png
  src/main/resources/assets/tomyen/textures/item/glowing_rat_king_spawn_egg.png
  src/main/resources/assets/tomyen/textures/item/two_headed_cow_spawn_egg.png
  src/main/resources/assets/tomyen/textures/mob_effect/radiation_shield.png
"""
import os
import struct
import zlib

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures")

CLEAR = (0, 0, 0, 0)


def write_png(path, w, h, pixels):
    raw = b"".join(
        b"\x00" + b"".join(struct.pack("BBBB", *pixels[y * w + x]) for x in range(w))
        for y in range(h)
    )

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(
            b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b"")
        )


def rgb(hex_val, a=255):
    return ((hex_val >> 16) & 0xFF, (hex_val >> 8) & 0xFF, hex_val & 0xFF, a)


def blend(c1, c2, t):
    return (
        int(round(c1[0] + (c2[0] - c1[0]) * t)),
        int(round(c1[1] + (c2[1] - c1[1]) * t)),
        int(round(c1[2] + (c2[2] - c1[2]) * t)),
        int(round(c1[3] + (c2[3] - c1[3]) * t)),
    )


def ramp_pick(palette, t):
    """Smooth continuous color along a dark->light or light->dark palette (zero noise)."""
    t = max(0.0, min(1.0, t)) * (len(palette) - 1)
    i = min(int(t), len(palette) - 2)
    return blend(palette[i], palette[i + 1], t - i)


class Canvas:
    def __init__(self, w, h):
        self.w = w
        self.h = h
        self.px = [CLEAR] * (w * h)

    def px_set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = c if len(c) == 4 else (*c, 255)

    def fill(self, x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.px_set(xx, yy, c)

    def fill_calm(self, x, y, w, h, palette, top_val=0.85, bot_val=0.25):
        """Fill rectangle with calm, smooth Mojang vertical shading (palette ordered dark -> light)."""
        for dy in range(h):
            frac = dy / max(1, h - 1) if h > 1 else 0.0
            t = top_val + (bot_val - top_val) * frac
            col = ramp_pick(palette, t)
            for dx in range(w):
                self.px_set(x + dx, y + dy, col)

    def box_faces(self, u, v, w, h, d):
        return {
            "top": (u + d, v, w, d),
            "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h),
            "back": (u + d + w + d, v + d, w, h),
        }

    def fill_box_calm(self, u, v, w, h, d, palette, belly_palette=None):
        """Smooth Mojang mob shading across all 6 box faces (zero noise, zero border frames)."""
        faces = self.box_faces(u, v, w, h, d)
        bot_pal = belly_palette if belly_palette else palette
        self.fill_calm(*faces["top"], palette, top_val=0.95, bot_val=0.80)
        self.fill_calm(*faces["bottom"], bot_pal, top_val=0.30, bot_val=0.18)
        self.fill_calm(*faces["front"], palette, top_val=0.82, bot_val=0.35)
        self.fill_calm(*faces["left"], palette, top_val=0.76, bot_val=0.30)
        self.fill_calm(*faces["right"], palette, top_val=0.72, bot_val=0.26)
        self.fill_calm(*faces["back"], palette, top_val=0.68, bot_val=0.22)
        return faces

    def save(self, rel_path):
        write_png(os.path.join(TEX, rel_path), self.w, self.h, self.px)


# ==============================================================================
# 1. GLOWING RAT KING (64x64 base + 64x64 glow)
# Calm soft-brown Minecraft-mouse fur with clean glowing lime-green veins & eyes.
# Exact texOffs preserved:
#   body      (5x4x7) @ (0, 0)
#   rump      (4x3x2) @ (0, 12)
#   head      (4x3x4) @ (24, 0)
#   snout     (2x2x2) @ (24, 8)
#   teeth     (2x1x1) @ (24, 13)
#   ear       (2x2x1) @ (34, 8)
#   tail_seg  (1x1x5) @ (42, 0)
#   leg       (1x2x2) @ (42, 8)
#   knot_core (4x2x4) @ (0, 20)
#   knot_ring (6x1x2) @ (0, 28)
# ==============================================================================
def build_glowing_rat_king():
    c = Canvas(64, 64)
    g = Canvas(64, 64)

    # Tight, calm soft-brown Minecraft-mouse fur ramp (~12-14 RGB steps)
    FUR = [rgb(0x5E564C), rgb(0x6D6459), rgb(0x7D7367), rgb(0x8D8376)]
    BELLY = [rgb(0x685F55), rgb(0x7A7064), rgb(0x8B8175)]
    TAIL_PINK = [rgb(0xA66A64), rgb(0xBC7E77), rgb(0xCF918A)]
    NOSE_PINK = [rgb(0xC27E78), rgb(0xD8968F), rgb(0xE8ACA5)]
    TEETH = [rgb(0xDFDCD0), rgb(0xF5F2E6)]
    RAD_EDGE = rgb(0x3B8F32)
    RAD_MID = rgb(0x60E43C)
    RAD_HOT = rgb(0xA8FF5C)
    RAD_CORE = rgb(0xE6FFB8)

    # --- Body (5x4x7) @ (0, 0) ---
    bf = c.fill_box_calm(0, 0, 5, 4, 7, FUR, belly_palette=BELLY)
    # Clean glowing lime-green uranium vein along spine (top face: 5x7)
    tx, ty, _, _ = bf["top"]
    spine_veins = [
        (2, 0, RAD_MID), (2, 1, RAD_HOT),
        (1, 2, RAD_MID), (2, 2, RAD_CORE), (3, 2, RAD_MID),
        (2, 3, RAD_HOT),
        (1, 4, RAD_MID), (2, 4, RAD_CORE), (3, 4, RAD_MID),
        (2, 5, RAD_HOT), (2, 6, RAD_MID),
    ]
    for dx, dy, col in spine_veins:
        c.px_set(tx + dx, ty + dy, col)
        g.px_set(tx + dx, ty + dy, col)
    # Gentle soft green tint next to spine core on base texture
    for dx, dy in [(1, 1), (3, 1), (1, 3), (3, 3), (1, 5), (3, 5)]:
        c.px_set(tx + dx, ty + dy, blend(FUR[2], RAD_EDGE, 0.35))
    # Clean flank vein on left & right sides (7x4)
    for side in ("left", "right"):
        sx, sy, _, _ = bf[side]
        for dx, dy, col in [(2, 1, RAD_MID), (3, 1, RAD_HOT), (4, 2, RAD_MID)]:
            c.px_set(sx + dx, sy + dy, col)
            g.px_set(sx + dx, sy + dy, col)

    # --- Rump (4x3x2) @ (0, 12) ---
    rf = c.fill_box_calm(0, 12, 4, 3, 2, FUR, belly_palette=BELLY)
    rtx, rty, _, _ = rf["top"]
    for dx, dy, col in [(1, 0, RAD_MID), (2, 0, RAD_HOT), (2, 1, RAD_MID)]:
        c.px_set(rtx + dx, rty + dy, col)
        g.px_set(rtx + dx, rty + dy, col)

    # --- Head (4x3x4) @ (24, 0) ---
    hf = c.fill_box_calm(24, 0, 4, 3, 4, FUR, belly_palette=BELLY)
    htx, hty, _, _ = hf["top"]
    c.px_set(htx + 1, hty + 1, RAD_MID)
    c.px_set(htx + 2, hty + 2, RAD_HOT)
    g.px_set(htx + 1, hty + 1, RAD_MID)
    g.px_set(htx + 2, hty + 2, RAD_HOT)
    # Crisp glowing neon-green eyes on front face (4x3)
    fx, fy, _, _ = hf["front"]
    c.px_set(fx + 0, fy + 0, FUR[0])
    c.px_set(fx + 3, fy + 0, FUR[0])
    for ex in (0, 3):
        c.px_set(fx + ex, fy + 1, RAD_CORE)
        g.px_set(fx + ex, fy + 1, RAD_CORE)
    lx, ly, _, _ = hf["left"]
    rx, ry, _, _ = hf["right"]
    c.px_set(lx + 0, ly + 1, RAD_HOT)
    g.px_set(lx + 0, ly + 1, RAD_HOT)
    c.px_set(rx + 3, ry + 1, RAD_HOT)
    g.px_set(rx + 3, ry + 1, RAD_HOT)

    # --- Snout (2x2x2) @ (24, 8) ---
    sf = c.fill_box_calm(24, 8, 2, 2, 2, FUR[1:])
    sfx, sfy, _, _ = sf["front"]
    c.px_set(sfx + 0, sfy + 0, NOSE_PINK[2])
    c.px_set(sfx + 1, sfy + 0, NOSE_PINK[1])
    c.px_set(sfx + 0, sfy + 1, NOSE_PINK[0])
    c.px_set(sfx + 1, sfy + 1, NOSE_PINK[0])

    # --- Buck Teeth (2x1x1) @ (24, 13) ---
    tf = c.fill_box_calm(24, 13, 2, 1, 1, TEETH)
    tfx, tfy, _, _ = tf["front"]
    c.px_set(tfx + 0, tfy + 0, TEETH[1])
    c.px_set(tfx + 1, tfy + 0, TEETH[1])

    # --- Ear (2x2x1) @ (34, 8) ---
    ef = c.fill_box_calm(34, 8, 2, 2, 1, FUR[:3])
    efx, efy, _, _ = ef["front"]
    c.px_set(efx + 0, efy + 0, FUR[1])
    c.px_set(efx + 1, efy + 0, FUR[2])
    c.px_set(efx + 0, efy + 1, NOSE_PINK[1])
    c.px_set(efx + 1, efy + 1, NOSE_PINK[2])

    # --- Tail segment (1x1x5) @ (42, 0) ---
    tlf = c.fill_box_calm(42, 0, 1, 1, 5, TAIL_PINK)
    for face in ("top", "left", "right"):
        x, y, fw, fh = tlf[face]
        for yy in range(fh):
            for xx in range(fw):
                if (xx + yy) % 2 == 0:
                    c.px_set(x + xx, y + yy, TAIL_PINK[0])

    # --- Leg (1x2x2) @ (42, 8) ---
    lf = c.fill_box_calm(42, 8, 1, 2, 2, FUR[:3])
    for face in ("front", "left", "right", "back"):
        x, y, fw, fh = lf[face]
        for xx in range(fw):
            c.px_set(x + xx, y + fh - 1, NOSE_PINK[0])

    # --- Central Tail Knot Core (4x2x4) @ (0, 20) ---
    kf = c.fill_box_calm(0, 20, 4, 2, 4, TAIL_PINK)
    ktx, kty, _, _ = kf["top"]
    c.px_set(ktx + 0, kty + 0, TAIL_PINK[0])
    c.px_set(ktx + 3, kty + 3, TAIL_PINK[0])
    c.px_set(ktx + 1, kty + 1, TAIL_PINK[2])
    c.px_set(ktx + 2, kty + 2, TAIL_PINK[2])
    c.px_set(ktx + 1, kty + 2, RAD_HOT)
    c.px_set(ktx + 2, kty + 1, RAD_MID)
    g.px_set(ktx + 1, kty + 2, RAD_HOT)
    g.px_set(ktx + 2, kty + 1, RAD_MID)

    # --- Central Tail Knot Strands (6x1x2) @ (0, 28) ---
    krf = c.fill_box_calm(0, 28, 6, 1, 2, TAIL_PINK)
    krtx, krty, _, _ = krf["top"]
    for dx in (0, 2, 4):
        c.px_set(krtx + dx, krty + 0, TAIL_PINK[0])
        c.px_set(krtx + dx + 1, krty + 1, TAIL_PINK[2])

    c.save("entity/uranium/glowing_rat_king.png")
    g.save("entity/uranium/glowing_rat_king_glow.png")


# ==============================================================================
# 2. TWO-HEADED COW (64x64 base + 64x64 glow)
# Classic vanilla Minecraft Cow clean blocky brown-and-cream patches + crisp glowing lime-green spots.
# Exact texOffs preserved:
#   body        (12x10x18) @ (0, 0)
#   right_neck  (4x5x3)    @ (0, 28)
#   left_neck   (4x5x3)    @ (14, 28)
#   udder       (4x2x6)    @ (28, 28)
#   leg_front   (4x12x4)   @ (48, 28)
#   leg_hind    (4x12x4)   @ (48, 44)
#   right_head  (6x6x6)    @ (0, 36)
#   left_head   (6x6x6)    @ (0, 48)
#   right_snout (4x3x1)    @ (24, 36)
#   left_snout  (4x3x1)    @ (24, 48)
#   horns       (1x2x1)    @ (36, 36)
#   tail        (1x6x1)    @ (36, 40)
# ==============================================================================
def build_two_headed_cow():
    c = Canvas(64, 64)
    g = Canvas(64, 64)

    # Classic vanilla Cow warm brown & clean cream palette (tight, calm ramps!)
    BROWN = [rgb(0x4E3F34), rgb(0x5C4B3E), rgb(0x6B584A), rgb(0x786556)]
    CREAM_HI = rgb(0xE0DAC9)
    CREAM_MD = rgb(0xD3CCB9)
    CREAM_LO = rgb(0xC4BDA9)
    HOOF = [rgb(0x2D2724), rgb(0x3B3430)]
    HORN = [rgb(0x5A524B), rgb(0x726960), rgb(0x887E74)]
    SNOUT_GREY = [rgb(0x8E857D), rgb(0xA49B92), rgb(0xB8AFA6)]
    NOSTRIL = rgb(0x2B2420)
    UDDER = [rgb(0xA4C88E), rgb(0xBBE0A2), rgb(0xD2F4B8)]
    UDDER_GLOW = rgb(0x88E664, 165)
    RAD_MID = rgb(0x74EC4C)
    RAD_BRIGHT = rgb(0xB6FF76)
    EYE_SCLERA = rgb(0xF0F4EC)
    EYE_GLOW = rgb(0x8EFF4C)
    EYE_CORE = rgb(0xE4FFC2)

    def paint_clean_patch(rect, coords, top_c=CREAM_HI, mid_c=CREAM_MD, bot_c=CREAM_LO):
        """Vanilla-Cow-style clean blocky cream patch with subtle top-to-bottom shading (zero noise)."""
        rx, ry, rw, rh = rect
        if not coords:
            return
        min_y = min(dy for _, dy in coords)
        max_y = max(dy for _, dy in coords)
        span = max(1, max_y - min_y)
        for dx, dy in coords:
            if 0 <= dx < rw and 0 <= dy < rh:
                frac = (dy - min_y) / span
                col = top_c if frac < 0.3 else (mid_c if frac < 0.78 else bot_c)
                c.px_set(rx + dx, ry + dy, col)

    def paint_rad_spot(rect, coords, glow_alpha=215):
        rx, ry, rw, rh = rect
        coord_set = set(coords)
        for dx, dy in coords:
            if 0 <= dx < rw and 0 <= dy < rh:
                interior = all((dx + ox, dy + oy) in coord_set for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                col = RAD_BRIGHT if interior else RAD_MID
                c.px_set(rx + dx, ry + dy, col)
                g.px_set(rx + dx, ry + dy, (col[0], col[1], col[2], glow_alpha))

    # --- Body (12x10x18) @ (0, 0) ---
    bf = c.fill_box_calm(0, 0, 12, 10, 18, BROWN)

    # Clean blocky vanilla-Cow cream patches on back (12x18)
    top_cream = (
        [(x, y) for x in range(1, 6) for y in range(2, 5)]
        + [(x, 1) for x in range(2, 5)]
        + [(x, 5) for x in range(2, 5)]
        + [(x, y) for x in range(6, 11) for y in range(9, 12)]
        + [(x, 8) for x in range(7, 10)]
        + [(x, 12) for x in range(7, 10)]
        + [(x, y) for x in range(1, 5) for y in range(13, 16)]
    )
    paint_clean_patch(bf["top"], top_cream)
    top_rad = [
        (3, 2), (4, 2), (2, 3), (3, 3), (4, 3), (3, 4),
        (8, 9), (9, 9), (7, 10), (8, 10), (9, 10), (8, 11),
        (2, 14), (3, 14),
    ]
    paint_rad_spot(bf["top"], top_rad)

    # Clean blocky vanilla-Cow flank patches (left & right are 18x10)
    for side in ("left", "right"):
        flank_cream = (
            [(x, y) for x in range(2, 7) for y in range(0, 3)]
            + [(x, 3) for x in range(3, 6)]
            + [(x, y) for x in range(11, 16) for y in range(1, 5)]
            + [(x, 5) for x in range(12, 15)]
        )
        paint_clean_patch(bf[side], flank_cream)
        flank_rad = [
            (3, 1), (4, 1), (5, 1), (4, 2),
            (12, 2), (13, 2), (14, 2), (12, 3), (13, 3), (14, 3), (13, 4),
            (8, 5), (9, 5), (8, 6), (9, 6),
        ]
        paint_rad_spot(bf[side], flank_rad)

    # Chest (front 12x10) & Rump (back 12x10)
    paint_clean_patch(bf["front"], [(x, y) for x in range(3, 9) for y in range(2, 7)])
    paint_rad_spot(bf["front"], [(5, 4), (6, 4), (5, 5), (6, 5)], glow_alpha=185)
    paint_clean_patch(bf["back"], [(x, y) for x in range(2, 7) for y in range(1, 5)])
    paint_rad_spot(bf["back"], [(3, 2), (4, 2), (4, 3)], glow_alpha=185)

    # --- Necks (4x5x3) @ (0, 28) & (14, 28) ---
    nf_r = c.fill_box_calm(0, 28, 4, 5, 3, BROWN)
    paint_clean_patch(nf_r["top"], [(1, 0), (2, 0), (1, 1), (2, 1)])
    nf_l = c.fill_box_calm(14, 28, 4, 5, 3, BROWN)
    paint_clean_patch(nf_l["left"], [(0, 1), (1, 1), (0, 2), (1, 2)])

    # --- Udder (4x2x6) @ (28, 28) ---
    uf = c.fill_box_calm(28, 28, 4, 2, 6, UDDER)
    for face in ("bottom", "front", "back", "left", "right"):
        x, y, fw, fh = uf[face]
        for yy in range(fh):
            for xx in range(fw):
                g.px_set(x + xx, y + yy, UDDER_GLOW)
    ubx, uby, _, _ = uf["bottom"]
    for tx, ty in ((0, 1), (3, 1), (0, 4), (3, 4)):
        c.px_set(ubx + tx, uby + ty, RAD_BRIGHT)
        g.px_set(ubx + tx, uby + ty, (RAD_BRIGHT[0], RAD_BRIGHT[1], RAD_BRIGHT[2], 220))

    # --- Legs (4x12x4) @ (48, 28) front & (48, 44) hind ---
    for v_off in (28, 44):
        lf = c.fill_box_calm(48, v_off, 4, 12, 4, BROWN)
        for side in ("front", "back", "left", "right"):
            sx, sy, sw, sh = lf[side]
            # Clean cream knee patch
            paint_clean_patch((sx, sy, sw, sh), [(1, 2), (2, 2), (1, 3), (2, 3)])
            # Clean glowing spot on shin
            if side in ("front", "left", "right"):
                paint_rad_spot((sx, sy, sw, sh), [(1, 6), (2, 6), (2, 7)], glow_alpha=200)
            # Clean dark hooves on bottom 2 rows
            for hx in range(sw):
                c.px_set(sx + hx, sy + sh - 2, HOOF[1])
                c.px_set(sx + hx, sy + sh - 1, HOOF[0])
        c.fill(*lf["bottom"], HOOF[0])

    # --- Two Distinct Heads (6x6x6) @ (0, 36) & (0, 48) ---
    for hy, sy_snout, mirror_mark in ((36, 36, False), (48, 48, True)):
        hf = c.fill_box_calm(0, hy, 6, 6, 6, BROWN)
        fx, fy, _, _ = hf["front"]
        # Clean vanilla-Cow white forehead blaze
        blaze = [(2, 0), (3, 0), (2, 1), (3, 1), (2, 2), (3, 2)]
        blaze.append((1, 0) if not mirror_mark else (4, 0))
        paint_clean_patch(hf["front"], blaze)
        crown_patch = [(x, y) for x in (range(1, 5) if not mirror_mark else range(2, 6)) for y in range(1, 5)]
        paint_clean_patch(hf["top"], crown_patch)
        paint_rad_spot(hf["top"], [(2, 2), (3, 2)] if not mirror_mark else [(3, 3), (4, 3)], glow_alpha=190)

        # Classic vanilla Cow eye layout: white sclera outer pixel + glowing bright lime pupil inner pixel!
        c.px_set(fx + 0, fy + 2, EYE_SCLERA)
        c.px_set(fx + 1, fy + 2, EYE_CORE)
        c.px_set(fx + 4, fy + 2, EYE_CORE)
        c.px_set(fx + 5, fy + 2, EYE_SCLERA)
        g.px_set(fx + 0, fy + 2, EYE_GLOW)
        g.px_set(fx + 1, fy + 2, EYE_CORE)
        g.px_set(fx + 4, fy + 2, EYE_CORE)
        g.px_set(fx + 5, fy + 2, EYE_GLOW)

        # Clean smooth snout (4x3x1)
        sf = c.fill_box_calm(24, sy_snout, 4, 3, 1, SNOUT_GREY)
        sfx, sfy, _, _ = sf["front"]
        c.px_set(sfx + 0, sfy + 1, NOSTRIL)
        c.px_set(sfx + 3, sfy + 1, NOSTRIL)
        c.px_set(sfx + 1, sfy + 0, SNOUT_GREY[2])
        c.px_set(sfx + 2, sfy + 0, SNOUT_GREY[2])
        c.px_set(sfx + 1, sfy + 2, SNOUT_GREY[0])
        c.px_set(sfx + 2, sfy + 2, SNOUT_GREY[0])

    # --- Horns (1x2x1) @ (36, 36) ---
    c.fill_box_calm(36, 36, 1, 2, 1, HORN)

    # --- Tail (1x6x1) @ (36, 40) ---
    tlf = c.fill_box_calm(36, 40, 1, 6, 1, BROWN[:3])
    for side in ("front", "back", "left", "right"):
        x, y, fw, fh = tlf[side]
        c.px_set(x, y + fh - 1, HOOF[0])
        c.px_set(x, y + fh - 2, BROWN[0])

    c.save("entity/uranium/two_headed_cow.png")
    g.save("entity/uranium/two_headed_cow_glow.png")


# ==============================================================================
# 3. ANTI-RADIATION MILK BUCKET (16x16 Jappa Item Sprite)
# ==============================================================================
def build_anti_radiation_milk_bucket():
    c = Canvas(16, 16)
    O = rgb(0x3B3E44)
    I1 = rgb(0x5E636C)
    I2 = rgb(0x888F9B)
    I3 = rgb(0xB6BDC9)
    I4 = rgb(0xDCE1EB)
    M0 = rgb(0x52B85E)
    M1 = rgb(0x8BF08E)
    M2 = rgb(0xC6FFC2)
    M3 = rgb(0xEEFFEE)
    S = rgb(0x74FF52)

    palette = {
        ".": CLEAR, "O": O, "1": I1, "2": I2, "3": I3, "4": I4,
        "a": M0, "b": M1, "c": M2, "d": M3, "s": S,
    }
    bucket_rows = [
        "................",
        ".....OOOOOO.....",
        "...OO344321OO...",
        "..O32cccccc21O..",
        "..O2cddddccbaO..",
        "..O3bccccbbaaO..",
        "..O43OaaaOO21O..",
        "..O432OOOO211O..",
        "...O43222111O...",
        "...O43222111O...",
        "...O33221111O...",
        "....O322111O....",
        "....O322111O....",
        ".....O2211O.....",
        "......OOOO......",
        "................",
    ]
    for y, row in enumerate(bucket_rows):
        for x, ch in enumerate(row):
            if ch != ".":
                c.px_set(x, y, palette[ch])
    c.px_set(13, 2, S)
    c.px_set(2, 11, M1)
    c.px_set(6, 9, blend(I2, M1, 0.25))
    c.px_set(7, 10, blend(I2, M1, 0.22))

    c.save("item/anti_radiation_milk_bucket.png")


# ==============================================================================
# 4. SPAWN EGGS (16x16 Jappa Sprites)
# ==============================================================================
def build_spawn_egg(rel_path, base_ramp, spot_ramp, accent=None):
    c = Canvas(16, 16)
    egg_mask = [
        "................",
        "......OOOO......",
        ".....O3322O.....",
        "....O343221O....",
        "...O34322211O...",
        "...O33222111O...",
        "..O3322221111O..",
        "..O3222211111O..",
        "..O3222211111O..",
        "..O2222111111O..",
        "..O2221111110O..",
        "...O21111110O...",
        "...O11111100O...",
        "....O110000O....",
        ".....OOOOOO.....",
        "................",
    ]
    spots = {
        (6, 4), (7, 4), (6, 5),
        (10, 6), (11, 6), (10, 7), (11, 7),
        (4, 8), (5, 8), (5, 9),
        (8, 10), (9, 10), (8, 11), (9, 11),
        (11, 11),
    }
    outline = blend(base_ramp[0], rgb(0x161616), 0.55)
    for y, row in enumerate(egg_mask):
        for x, ch in enumerate(row):
            if ch == ".":
                continue
            if ch == "O":
                c.px_set(x, y, outline)
            else:
                sh = int(ch)
                if (x, y) in spots:
                    sp_idx = min(len(spot_ramp) - 1, max(0, sh - 1))
                    c.px_set(x, y, spot_ramp[sp_idx])
                else:
                    b_idx = min(len(base_ramp) - 1, sh)
                    c.px_set(x, y, base_ramp[b_idx])
    if accent:
        for ax, ay, col in accent:
            c.px_set(ax, ay, col)
    c.save(rel_path)


# ==============================================================================
# 5. RADIATION SHIELD MOB EFFECT ICON (18x18)
# ==============================================================================
def build_radiation_shield_icon():
    c = Canvas(18, 18)
    O = rgb(0x1B3B22)
    S1 = rgb(0x357E42)
    S2 = rgb(0x52B85E)
    S3 = rgb(0x88EE84)
    S4 = rgb(0xCAFFC2)
    W = rgb(0xF0FFF0)
    grid = [
        "..................",
        ".....OOOOOOOO.....",
        "...OO34444321OO...",
        "..O343333332211O..",
        "..O3322WWWW2211O..",
        "..O332W4444W211O..",
        "..O322W4WW4W211O..",
        "..O3222WWWW2211O..",
        "..O32222WW22211O..",
        "...O322WWWW211O...",
        "...O322W44W211O...",
        "....O22222211O....",
        "....O22222111O....",
        ".....O222111O.....",
        "......O2111O......",
        ".......O11O.......",
        "........OO........",
        "..................",
    ]
    pal = {".": CLEAR, "O": O, "1": S1, "2": S2, "3": S3, "4": S4, "W": W}
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch != ".":
                c.px_set(x, y, pal[ch])
    c.save("mob_effect/radiation_shield.png")


def main():
    build_glowing_rat_king()
    build_two_headed_cow()
    build_anti_radiation_milk_bucket()
    build_spawn_egg(
        "item/glowing_rat_king_spawn_egg.png",
        base_ramp=[rgb(0x4E473F), rgb(0x60584E), rgb(0x73695E), rgb(0x867B6E), rgb(0x988C7E)],
        spot_ramp=[rgb(0x3DB832), rgb(0x68EE45), rgb(0xA6FF62), rgb(0xD8FFA8)],
        accent=[(7, 7, rgb(0xC9887F)), (8, 7, rgb(0xB37068))],
    )
    build_spawn_egg(
        "item/two_headed_cow_spawn_egg.png",
        base_ramp=[rgb(0x4E3F34), rgb(0x5E4D40), rgb(0x725F50), rgb(0xD3CCB9), rgb(0xE0DAC9)],
        spot_ramp=[rgb(0x49BA37), rgb(0x78EB50), rgb(0xB2FF75), rgb(0xDBFFB0)],
    )
    build_radiation_shield_icon()
    print("Generated all 8 calm Mojang Jappa uranium mob textures successfully!")


if __name__ == "__main__":
    main()
