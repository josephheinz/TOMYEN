#!/usr/bin/env python3
"""Generate Mojang Jappa-style textures for the 2 Uranium Mutant Mobs, spawn eggs,
Anti-Radiation Milk Bucket, and Radiation Shield mob effect icon.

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
        int(c1[0] + (c2[0] - c1[0]) * t),
        int(c1[1] + (c2[1] - c1[1]) * t),
        int(c1[2] + (c2[2] - c1[2]) * t),
        int(c1[3] + (c2[3] - c1[3]) * t),
    )


def hash2(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFF) / 255.0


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

    def fill_shaded(self, x, y, w, h, palette, seed=1, top_bright=True, edge_dark=True):
        """Fill rectangle with Jappa-style cohesive ramp + subtle directional shading."""
        for dy in range(h):
            for dx in range(w):
                t = 0.45
                if top_bright and h > 1:
                    t += (0.5 - dy / (h - 1)) * 0.25
                if edge_dark and (dx == 0 or dx == w - 1 or dy == h - 1):
                    t -= 0.16
                t += (hash2(x + dx, y + dy, seed) - 0.5) * 0.28
                idx = max(0, min(len(palette) - 1, int(t * len(palette))))
                self.px_set(x + dx, y + dy, palette[idx])

    def box_faces(self, u, v, w, h, d):
        """Return dict of Minecraft box face rectangles (x, y, fw, fh)."""
        return {
            "top": (u + d, v, w, d),
            "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h),
            "back": (u + d + w + d, v + d, w, h),
        }

    def fill_box(self, u, v, w, h, d, palette, seed=1, belly_palette=None):
        faces = self.box_faces(u, v, w, h, d)
        # Top brightest, sides mid, bottom darkest
        top_pal = palette[min(1, len(palette) - 1):]
        bot_pal = belly_palette if belly_palette else palette[:max(2, len(palette) - 1)]
        self.fill_shaded(*faces["top"], top_pal, seed=seed + 1, top_bright=False, edge_dark=True)
        self.fill_shaded(*faces["bottom"], bot_pal, seed=seed + 2, top_bright=False, edge_dark=True)
        self.fill_shaded(*faces["front"], palette, seed=seed + 3)
        self.fill_shaded(*faces["back"], palette, seed=seed + 4)
        self.fill_shaded(*faces["left"], palette, seed=seed + 5)
        self.fill_shaded(*faces["right"], palette, seed=seed + 6)
        return faces

    def save(self, rel_path):
        write_png(os.path.join(TEX, rel_path), self.w, self.h, self.px)


# ==============================================================================
# 1. GLOWING RAT KING (64x64 base + 64x64 glow)
# Matches GlowingRatKingModel exact texOffs:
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

    # Concept-art palette: warm grey-brown rat fur, fleshy pink tails/nose/ears, blazing toxic lime veins & eyes
    FUR = [rgb(0x4A463F), rgb(0x5E5950), rgb(0x746E63), rgb(0x888175), rgb(0x9A9285)]
    BELLY = [rgb(0x544E46), rgb(0x6B6359), rgb(0x7F766B)]
    TAIL_PINK = [rgb(0x8B5550), rgb(0xAE6E67), rgb(0xC9887F), rgb(0xDBA096)]
    NOSE_PINK = [rgb(0xB8736D), rgb(0xD48F88), rgb(0xE8ACA4)]
    TEETH = [rgb(0xD6D2C4), rgb(0xF2EFE2)]
    RAD_DARK = rgb(0x2F7E28)
    RAD_MID = rgb(0x5BE038)
    RAD_HOT = rgb(0xA6FF59)
    RAD_CORE = rgb(0xE2FFB0)

    # --- Body (5x4x7) @ (0, 0) ---
    bf = c.fill_box(0, 0, 5, 4, 7, FUR, seed=11, belly_palette=BELLY)
    # Glowing uranium vein crack running down the spine (top face: w=5, d=7)
    tx, ty, tw, td = bf["top"]
    spine_veins = [
        (2, 0, RAD_MID), (2, 1, RAD_HOT), (1, 2, RAD_MID), (2, 2, RAD_CORE), (3, 2, RAD_MID),
        (2, 3, RAD_HOT), (3, 3, RAD_MID), (1, 4, RAD_HOT), (2, 4, RAD_CORE),
        (2, 5, RAD_HOT), (3, 5, RAD_MID), (2, 6, RAD_MID),
    ]
    for dx, dy, col in spine_veins:
        c.px_set(tx + dx, ty + dy, col)
        g.px_set(tx + dx, ty + dy, col)
    # Subtle dark border next to veins on base texture for Jappa depth
    for dx, dy in [(1, 1), (3, 1), (0, 2), (3, 4), (1, 5)]:
        c.px_set(tx + dx, ty + dy, RAD_DARK)
    # Flank glowing cracks on left & right sides (d=7, h=4)
    for side in ("left", "right"):
        sx, sy, sw, sh = bf[side]
        for dx, dy, col in [(2, 0, RAD_MID), (3, 1, RAD_HOT), (4, 1, RAD_MID), (5, 2, RAD_MID)]:
            c.px_set(sx + dx, sy + dy, col)
            g.px_set(sx + dx, sy + dy, col)

    # --- Rump (4x3x2) @ (0, 12) ---
    rf = c.fill_box(0, 12, 4, 3, 2, FUR, seed=21, belly_palette=BELLY)
    rtx, rty, _, _ = rf["top"]
    for dx, dy, col in [(1, 0, RAD_MID), (2, 0, RAD_HOT), (2, 1, RAD_MID)]:
        c.px_set(rtx + dx, rty + dy, col)
        g.px_set(rtx + dx, rty + dy, col)

    # --- Head (4x3x4) @ (24, 0) ---
    hf = c.fill_box(24, 0, 4, 3, 4, FUR, seed=31, belly_palette=BELLY)
    # Forehead faint green crack
    htx, hty, _, _ = hf["top"]
    c.px_set(htx + 1, hty + 1, RAD_MID)
    c.px_set(htx + 2, hty + 2, RAD_HOT)
    g.px_set(htx + 1, hty + 1, RAD_MID)
    g.px_set(htx + 2, hty + 2, RAD_HOT)
    # Glowing neon green eyes on FRONT face (4x3)!
    fx, fy, _, _ = hf["front"]
    # Brow shadow above eyes
    c.px_set(fx + 0, fy + 0, FUR[0])
    c.px_set(fx + 3, fy + 0, FUR[0])
    # Blazing green eyes at row 1, cols 0 and 3 (also visible on front corners)
    for ex in (0, 3):
        c.px_set(fx + ex, fy + 1, RAD_CORE)
        g.px_set(fx + ex, fy + 1, RAD_CORE)
    # Slight green glow halo on side faces right behind eyes
    lx, ly, _, _ = hf["left"]
    rx, ry, _, _ = hf["right"]
    c.px_set(lx + 0, ly + 1, RAD_HOT)
    g.px_set(lx + 0, ly + 1, RAD_HOT)
    c.px_set(rx + 3, ry + 1, RAD_HOT)
    g.px_set(rx + 3, ry + 1, RAD_HOT)

    # --- Snout (2x2x2) @ (24, 8) ---
    sf = c.fill_box(24, 8, 2, 2, 2, FUR[1:], seed=41)
    # Pink nose tip on front face (2x2)
    sfx, sfy, _, _ = sf["front"]
    c.px_set(sfx + 0, sfy + 0, NOSE_PINK[2])
    c.px_set(sfx + 1, sfy + 0, NOSE_PINK[1])
    c.px_set(sfx + 0, sfy + 1, NOSE_PINK[0])
    c.px_set(sfx + 1, sfy + 1, NOSE_PINK[0])

    # --- Buck Teeth (2x1x1) @ (24, 13) ---
    tf = c.fill_box(24, 13, 2, 1, 1, TEETH, seed=51)
    tfx, tfy, _, _ = tf["front"]
    c.px_set(tfx + 0, tfy + 0, TEETH[1])
    c.px_set(tfx + 1, tfy + 0, TEETH[1])

    # --- Ear (2x2x1) @ (34, 8) ---
    ef = c.fill_box(34, 8, 2, 2, 1, FUR[:3], seed=61)
    # Pink inner ear on front face
    efx, efy, _, _ = ef["front"]
    c.px_set(efx + 0, efy + 1, NOSE_PINK[1])
    c.px_set(efx + 1, efy + 1, NOSE_PINK[2])
    c.px_set(efx + 0, efy + 0, FUR[1])
    c.px_set(efx + 1, efy + 0, FUR[2])

    # --- Tail segment (1x1x5) @ (42, 0) ---
    tlf = c.fill_box(42, 0, 1, 1, 5, TAIL_PINK, seed=71)
    # Segmented rings along tail
    for face in ("top", "left", "right"):
        x, y, fw, fh = tlf[face]
        for yy in range(fh):
            for xx in range(fw):
                if (xx + yy) % 2 == 0:
                    c.px_set(x + xx, y + yy, TAIL_PINK[1])

    # --- Leg (1x2x2) @ (42, 8) ---
    lf = c.fill_box(42, 8, 1, 2, 2, FUR[:3], seed=81)
    # Pinkish rat paws on bottom row
    for face in ("front", "left", "right", "back"):
        x, y, fw, fh = lf[face]
        for xx in range(fw):
            c.px_set(x + xx, y + fh - 1, NOSE_PINK[0])

    # --- Central Tail Knot Core (4x2x4) @ (0, 20) ---
    kf = c.fill_box(0, 20, 4, 2, 4, TAIL_PINK, seed=91)
    ktx, kty, _, _ = kf["top"]
    # Braided weave + glowing radioactive seep at center of knot
    c.px_set(ktx + 0, kty + 0, TAIL_PINK[0])
    c.px_set(ktx + 3, kty + 3, TAIL_PINK[0])
    c.px_set(ktx + 1, kty + 1, TAIL_PINK[3])
    c.px_set(ktx + 2, kty + 2, TAIL_PINK[3])
    c.px_set(ktx + 1, kty + 2, RAD_HOT)
    c.px_set(ktx + 2, kty + 1, RAD_MID)
    g.px_set(ktx + 1, kty + 2, RAD_HOT)
    g.px_set(ktx + 2, kty + 1, RAD_MID)

    # --- Central Tail Knot Strands (6x1x2) @ (0, 28) ---
    krf = c.fill_box(0, 28, 6, 1, 2, TAIL_PINK, seed=95)
    krtx, krty, _, _ = krf["top"]
    for dx in (0, 2, 4):
        c.px_set(krtx + dx, krty + 0, TAIL_PINK[0])
        c.px_set(krtx + dx + 1, krty + 1, TAIL_PINK[3])

    c.save("entity/uranium/glowing_rat_king.png")
    g.save("entity/uranium/glowing_rat_king_glow.png")


# ==============================================================================
# 2. TWO-HEADED COW (64x64 base + 64x64 glow)
# Matches TwoHeadedCowModel exact texOffs:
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

    # Concept-art palette: warm grey-brown cow coat, pale off-white cream patches, glowing toxic-lime radioactive blotches
    BROWN = [rgb(0x4E4137), rgb(0x635448), rgb(0x78685B), rgb(0x8A796B)]
    CREAM = [rgb(0xB8B09E), rgb(0xCFC8B6), rgb(0xE2DCCB)]
    HOOF = [rgb(0x2E2824), rgb(0x3E3631)]
    HORN = [rgb(0x4B443E), rgb(0x6A6158), rgb(0x887E73)]
    SNOUT_GREY = [rgb(0x877E76), rgb(0xA69D94), rgb(0xBEB5AC)]
    NOSTRIL = rgb(0x2A2320)
    UDDER = [rgb(0x98BD82), rgb(0xB6DA9B), rgb(0xCEF2B2)]
    UDDER_GLOW = rgb(0x8BE868, 175)
    RAD_EDGE = rgb(0x52C43A)
    RAD_MID = rgb(0x7DF052)
    RAD_BRIGHT = rgb(0xB8FF78)
    EYE_GLOW = rgb(0x98FF52)
    EYE_CORE = rgb(0xE5FFC4)

    def paint_patch(rect, coords, palette, seed=1):
        rx, ry, rw, rh = rect
        for dx, dy in coords:
            if 0 <= dx < rw and 0 <= dy < rh:
                idx = int(hash2(rx + dx, ry + dy, seed) * len(palette))
                c.px_set(rx + dx, ry + dy, palette[min(idx, len(palette) - 1)])

    def paint_rad_spot(rect, coords, glow_alpha=210):
        rx, ry, rw, rh = rect
        coord_set = set(coords)
        for dx, dy in coords:
            if 0 <= dx < rw and 0 <= dy < rh:
                # Inner pixels brighter than rim pixels
                interior = all((dx + ox, dy + oy) in coord_set for ox, oy in ((1, 0), (-1, 0), (0, 1), (0, -1)))
                col = RAD_BRIGHT if interior else RAD_MID
                c.px_set(rx + dx, ry + dy, col)
                g.px_set(rx + dx, ry + dy, (col[0], col[1], col[2], glow_alpha))

    # --- Body (12x10x18) @ (0, 0) ---
    bf = c.fill_box(0, 0, 12, 10, 18, BROWN, seed=101)
    # Organic jagged cream cow patches on top (12x18)
    top_cream = [
        (2, 1), (3, 1), (4, 1), (5, 1),
        (1, 2), (2, 2), (3, 2), (4, 2), (5, 2), (6, 2),
        (1, 3), (2, 3), (3, 3), (4, 3), (5, 3), (6, 3), (7, 3),
        (2, 4), (3, 4), (4, 4), (5, 4), (6, 4),
        (3, 5), (4, 5), (5, 5),
        (7, 8), (8, 8), (9, 8),
        (6, 9), (7, 9), (8, 9), (9, 9), (10, 9),
        (6, 10), (7, 10), (8, 10), (9, 10), (10, 10), (11, 10),
        (7, 11), (8, 11), (9, 11), (10, 11),
        (8, 12), (9, 12), (10, 12),
        (1, 12), (2, 12), (3, 12),
        (1, 13), (2, 13), (3, 13), (4, 13),
        (2, 14), (3, 14),
    ]
    paint_patch(bf["top"], top_cream, CREAM, seed=102)
    # Organic radioactive toxic-lime blotches on back
    top_rad = [
        (3, 2), (4, 2), (2, 3), (3, 3), (4, 3), (5, 3), (3, 4), (4, 4),
        (8, 9), (9, 9), (7, 10), (8, 10), (9, 10), (8, 11), (9, 11),
        (2, 13), (3, 13), (6, 6), (7, 6), (7, 7),
    ]
    paint_rad_spot(bf["top"], top_rad)

    # Organic flank patches (left & right are 18x10)
    for idx, side in enumerate(("left", "right")):
        flank_cream = [
            (2, 0), (3, 0), (4, 0), (5, 0), (6, 0),
            (1, 1), (2, 1), (3, 1), (4, 1), (5, 1), (6, 1), (7, 1),
            (2, 2), (3, 2), (4, 2), (5, 2), (6, 2),
            (3, 3), (4, 3), (5, 3),
            (11, 1), (12, 1), (13, 1), (14, 1),
            (10, 2), (11, 2), (12, 2), (13, 2), (14, 2), (15, 2),
            (10, 3), (11, 3), (12, 3), (13, 3), (14, 3), (15, 3),
            (11, 4), (12, 4), (13, 4), (14, 4),
            (12, 5), (13, 5),
        ]
        paint_patch(bf[side], flank_cream, CREAM, seed=110 + idx)
        flank_rad = [
            (3, 1), (4, 1), (5, 1), (3, 2), (4, 2), (5, 2), (4, 3),
            (12, 2), (13, 2), (11, 3), (12, 3), (13, 3), (14, 3), (12, 4), (13, 4),
            (8, 5), (9, 5), (8, 6), (9, 6), (9, 7),
        ]
        paint_rad_spot(bf[side], flank_rad)

    # Chest (front 12x10) & Rump (back 12x10)
    paint_patch(bf["front"], [(x, y) for x in range(3, 9) for y in range(2, 8)], CREAM, seed=120)
    paint_rad_spot(bf["front"], [(5, 4), (6, 4), (5, 5), (6, 5)], glow_alpha=180)
    paint_patch(bf["back"], [(x, y) for x in range(2, 7) for y in range(1, 6)], CREAM, seed=121)
    paint_rad_spot(bf["back"], [(3, 2), (4, 2), (4, 3)], glow_alpha=180)

    # --- Necks (4x5x3) @ (0, 28) & (14, 28) ---
    nf_r = c.fill_box(0, 28, 4, 5, 3, BROWN, seed=131)
    paint_patch(nf_r["top"], [(1, 0), (2, 0), (1, 1), (2, 1)], CREAM, seed=132)
    nf_l = c.fill_box(14, 28, 4, 5, 3, BROWN, seed=135)
    paint_patch(nf_l["left"], [(0, 1), (1, 1), (1, 2)], CREAM, seed=136)

    # --- Udder (4x2x6) @ (28, 28) ---
    uf = c.fill_box(28, 28, 4, 2, 6, UDDER, seed=141)
    # Faintly glowing green udder
    for face in ("bottom", "front", "back", "left", "right"):
        x, y, fw, fh = uf[face]
        for yy in range(fh):
            for xx in range(fw):
                g.px_set(x + xx, y + yy, UDDER_GLOW)
    # Teat highlights on bottom
    ubx, uby, _, _ = uf["bottom"]
    for tx, ty in ((0, 1), (3, 1), (0, 4), (3, 4)):
        c.px_set(ubx + tx, uby + ty, RAD_BRIGHT)
        g.px_set(ubx + tx, uby + ty, (RAD_BRIGHT[0], RAD_BRIGHT[1], RAD_BRIGHT[2], 220))

    # --- Legs (4x12x4) @ (48, 28) front & (48, 44) hind ---
    for seed_base, v_off in ((150, 28), (160, 44)):
        lf = c.fill_box(48, v_off, 4, 12, 4, BROWN, seed=seed_base)
        for side in ("front", "back", "left", "right"):
            sx, sy, sw, sh = lf[side]
            # Cream knee patch
            paint_patch((sx, sy, sw, sh), [(1, 2), (2, 2), (1, 3), (2, 3), (1, 4)], CREAM, seed=seed_base + 2)
            # Glowing radioactive spot on shin
            if side in ("front", "left", "right"):
                paint_rad_spot((sx, sy, sw, sh), [(1, 5), (2, 5), (2, 6)], glow_alpha=200)
            # Dark hooves on bottom 2 rows
            for hx in range(sw):
                c.px_set(sx + hx, sy + sh - 2, HOOF[1])
                c.px_set(sx + hx, sy + sh - 1, HOOF[0])
        c.fill(*lf["bottom"], HOOF[0])

    # --- Two Distinct Heads (6x6x6) @ (0, 36) & (0, 48) ---
    for idx, (hy, sy_snout, mirror_mark) in enumerate(((36, 36, False), (48, 48, True))):
        hf = c.fill_box(0, hy, 6, 6, 6, BROWN, seed=200 + idx * 17)
        # Classic cream blaze down forehead + crown patch (slightly different per head!)
        fx, fy, _, _ = hf["front"]
        blaze = [(2, 0), (3, 0), (2, 1), (3, 1), (2, 2), (3, 2), (1, 0) if not mirror_mark else (4, 0)]
        paint_patch(hf["front"], blaze, CREAM, seed=210 + idx)
        # Crown patch on top
        crown_patch = [(x, y) for x in (range(1, 5) if not mirror_mark else range(2, 6)) for y in range(1, 5)]
        paint_patch(hf["top"], crown_patch, CREAM, seed=215 + idx)
        # Tiny radioactive fleck on crown
        paint_rad_spot(hf["top"], [(2, 2), (3, 2)] if not mirror_mark else [(3, 3), (4, 3)], glow_alpha=190)

        # Glowing lime-green cow eyes on front face (row 2, outer columns 0-1 and 4-5)
        # White sclera + bright glowing green pupil!
        c.px_set(fx + 0, fy + 2, EYE_GLOW)
        c.px_set(fx + 1, fy + 2, EYE_CORE)
        c.px_set(fx + 4, fy + 2, EYE_CORE)
        c.px_set(fx + 5, fy + 2, EYE_GLOW)
        g.px_set(fx + 0, fy + 2, EYE_GLOW)
        g.px_set(fx + 1, fy + 2, EYE_CORE)
        g.px_set(fx + 4, fy + 2, EYE_CORE)
        g.px_set(fx + 5, fy + 2, EYE_GLOW)
        # Cheek spots
        c.px_set(fx + 0, fy + 3, CREAM[1])
        c.px_set(fx + 5, fy + 3, CREAM[1])

        # Snout (4x3x1) @ (24, sy_snout)
        sf = c.fill_box(24, sy_snout, 4, 3, 1, SNOUT_GREY, seed=230 + idx)
        sfx, sfy, _, _ = sf["front"]
        # Dark nostrils
        c.px_set(sfx + 0, sfy + 1, NOSTRIL)
        c.px_set(sfx + 3, sfy + 1, NOSTRIL)
        c.px_set(sfx + 1, sfy + 0, SNOUT_GREY[2])
        c.px_set(sfx + 2, sfy + 0, SNOUT_GREY[2])
        c.px_set(sfx + 1, sfy + 2, SNOUT_GREY[0])
        c.px_set(sfx + 2, sfy + 2, SNOUT_GREY[0])

    # --- Horns (1x2x1) @ (36, 36) ---
    c.fill_box(36, 36, 1, 2, 1, HORN, seed=250)

    # --- Tail (1x6x1) @ (36, 40) ---
    tlf = c.fill_box(36, 40, 1, 6, 1, BROWN[:3], seed=260)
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
    # Classic Minecraft bucket silhouette with iron ramp + glowing pale-mint/lime milk
    O = rgb(0x3B3E44)   # iron outline
    I1 = rgb(0x5E636C)  # iron dark
    I2 = rgb(0x888F9B)  # iron mid
    I3 = rgb(0xB6BDC9)  # iron light
    I4 = rgb(0xDCE1EB)  # iron highlight
    M0 = rgb(0x52B85E)  # mint shadow / glow rim
    M1 = rgb(0x8BF08E)  # glowing mint mid
    M2 = rgb(0xC6FFC2)  # pale mint milk
    M3 = rgb(0xEEFFEE)  # bright milk highlight
    S = rgb(0x74FF52)   # tiny floating radiation-cure sparkle

    # 16x16 pixel map (classic vanilla milk bucket shape + glowing lime/mint sheen)
    grid = [
        "................",
        "......S.........",
        "....OOOOOO......",
        "...O322223O..S..",
        "..O3M3M2M12O....",
        "..O2M2M3M21O....",
        "..O3O1M1M02O....",
        "..O43OOOO21O....",
        "...O432221O.....",
        "...O432211O.....",
        "...O332211O.....",
        "....O3221O......",
        "....O3211O......",
        ".....OOOO.......",
        "................",
        "................",
    ]
    # Let's craft an even cleaner, bolder 16x16 Mojang Jappa bucket with handle arc & brimming glowing mint milk!
    palette = {
        ".": CLEAR,
        "O": O,
        "1": I1,
        "2": I2,
        "3": I3,
        "4": I4,
        "a": M0,
        "b": M1,
        "c": M2,
        "d": M3,
        "s": S,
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
    # Add two subtle radioactive-mint sparkles & a green tint glint on the iron body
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
    # Classic Mojang Jappa spawn egg silhouette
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
                shade = int(ch)
                if (x, y) in spots:
                    sp_idx = min(len(spot_ramp) - 1, max(0, shade - 1))
                    c.px_set(x, y, spot_ramp[sp_idx])
                else:
                    b_idx = min(len(base_ramp) - 1, shade)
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
        base_ramp=[rgb(0x45413A), rgb(0x59544B), rgb(0x6F695E), rgb(0x867F73), rgb(0x9C9486)],
        spot_ramp=[rgb(0x3DB832), rgb(0x68EE45), rgb(0xA6FF62), rgb(0xD8FFA8)],
        accent=[(7, 7, rgb(0xC9887F)), (8, 7, rgb(0xB37068))],  # tiny pink tail-knot hint
    )
    build_spawn_egg(
        "item/two_headed_cow_spawn_egg.png",
        base_ramp=[rgb(0x4B3E34), rgb(0x625245), rgb(0x7B6A5C), rgb(0xCFC8B6), rgb(0xE4DEC9)],
        spot_ramp=[rgb(0x49BA37), rgb(0x78EB50), rgb(0xB2FF75), rgb(0xDBFFB0)],
    )
    build_radiation_shield_icon()
    print("Generated all 8 uranium mob textures successfully!")


if __name__ == "__main__":
    main()
