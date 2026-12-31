"""Generates Mojang Jappa-style textures for The Slag Colossus (Tier 1.5 Cave/Shale Boss):
  - 128x128 entity diffuse texture:   assets/tomyen/textures/entity/boss/slag_colossus.png
  - 128x128 entity emissive overlay:  assets/tomyen/textures/entity/boss/slag_colossus_glow.png
  - 16x16 trophy item sprite:         assets/tomyen/textures/item/slag_colossus_core_trophy.png
  - 16x16 spawn egg item sprite:      assets/tomyen/textures/item/slag_colossus_spawn_egg.png

Every box UV matches SlagColossusModel.java texOffs(u, v) and dimensions exactly.
Zero external dependencies (pure Python 3 + zlib/struct PNG writer).
"""

import math
import os
import struct
import sys
import zlib

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", ".."))
TEX_ROOT = os.path.join(REPO_ROOT, "src", "main", "resources", "assets", "tomyen", "textures")
ENTITY_DIFFUSE = os.path.join(TEX_ROOT, "entity", "boss", "slag_colossus.png")
ENTITY_GLOW = os.path.join(TEX_ROOT, "entity", "boss", "slag_colossus_glow.png")
TROPHY_SPRITE = os.path.join(TEX_ROOT, "item", "slag_colossus_core_trophy.png")
SPAWN_EGG_SPRITE = os.path.join(TEX_ROOT, "item", "slag_colossus_spawn_egg.png")

CLEAR = (0, 0, 0, 0)

# --- Calm Mojang Jappa Palette (Warden / Blackstone / Deepslate oil-shale) ---
# Tight low-contrast charcoal-slate ramp (~10-12 RGB steps, zero gravelly static)
SHALE_DEEP   = (33, 30, 40, 255)   # eye sockets, knuckle grooves, deep shadow
SHALE_DARK   = (44, 41, 53, 255)   # shaded lower slabs & subtle strata bands
SHALE_MID    = (55, 51, 65, 255)   # calm primary shale rock (~70% of surface)
SHALE_LIGHT  = (67, 63, 79, 255)   # soft upper catchlight & broad top slabs
SHALE_HIGH   = (79, 75, 92, 255)   # sparing top-face highlight
SHALE_WARM   = (64, 44, 48, 255)   # subtle scorched rim hugging magma veins

# Glossy smooth black crude-oil / tar shoulder caps
TAR_DEEP     = (14, 13, 19, 255)
TAR_DARK     = (21, 20, 28, 255)
TAR_MID      = (30, 29, 39, 255)
TAR_SHEEN    = (48, 47, 62, 255)   # clean glossy oil highlight

# Molten orange-yellow magma veins & eyes (crisp readable focal contrast)
MAGMA_CRUST  = (138, 34, 10, 255)
MAGMA_RED    = (214, 66, 12, 255)
MAGMA_ORANGE = (255, 130, 20, 255)
MAGMA_GOLD   = (255, 202, 54, 255)
MAGMA_WHITE  = (255, 244, 174, 255)

# Exact box UV definitions matching SlagColossusModel.java!
# Format: name -> (u, v, w, h, d)
BOXES = {
    "chest":           (0,   0,  22, 18, 16),
    "hump":            (0,  34,  18,  2, 12),
    "waist":           (0,  48,  18,  8, 12),
    "head":            (76,  0,  10, 10,  6),
    "right_tar_cap":   (76, 16,  10,  5, 11),
    "left_tar_cap":    (76, 32,  10,  5, 11),
    "right_upper_arm": (60, 48,   9, 14,  9),
    "left_upper_arm":  (0,  68,   9, 14,  9),
    "right_forearm":   (36, 71,  10, 18, 11),
    "left_forearm":    (78, 71,  10, 18, 11),
    "right_thigh":     (96, 48,   8,  7,  8),
    "left_thigh":      (0,  91,   8,  7,  8),
    "right_shin":      (0, 106,   9,  7,  9),
    "left_shin":       (36, 100,  9,  7,  9),
}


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


def verify_uv_packing(tex_w=128, tex_h=128):
    rects = []
    for name, (u, v, w, h, d) in BOXES.items():
        rw = 2 * (d + w)
        rh = d + h
        assert u >= 0 and v >= 0 and u + rw <= tex_w and v + rh <= tex_h, (
            f"UV out of bounds for {name}: ({u},{v}) size ({rw},{rh})"
        )
        for oname, ou, ov, orw, orh in rects:
            if not (u + rw <= ou or ou + orw <= u or v + rh <= ov or ov + orh <= v):
                raise AssertionError(f"UV overlap between {name} and {oname}!")
        rects.append((name, u, v, rw, rh))


def hash2d(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return (n ^ (n >> 16)) & 0xFFFFFFFF


def face_rect(box_name, face):
    """Returns (x0, y0, fw, fh) of a Minecraft box face inside the 128x128 atlas."""
    u, v, w, h, d = BOXES[box_name]
    if face == "top":
        return (u + d, v, w, d)
    if face == "bottom":
        return (u + d + w, v, w, d)
    if face == "right":
        return (u, v + d, d, h)
    if face == "front":
        return (u + d, v + d, w, h)
    if face == "left":
        return (u + d + w, v + d, d, h)
    if face == "back":
        return (u + 2 * d + w, v + d, w, h)
    raise ValueError(f"Unknown face {face}")


class Canvas:
    def __init__(self, w, h, fill=CLEAR):
        self.w = w
        self.h = h
        self.px = [fill] * (w * h)

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return CLEAR

    def set(self, x, y, col):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = col

    def blend(self, x, y, col):
        if not (0 <= x < self.w and 0 <= y < self.h):
            return
        sr, sg, sb, sa = col
        if sa == 0:
            return
        if sa == 255:
            self.px[y * self.w + x] = col
            return
        dr, dg, db, da = self.px[y * self.w + x]
        a = sa / 255.0
        out_r = int(sr * a + dr * (1.0 - a))
        out_g = int(sg * a + dg * (1.0 - a))
        out_b = int(sb * a + db * (1.0 - a))
        out_a = max(da, sa)
        self.px[y * self.w + x] = (out_r, out_g, out_b, out_a)


def paint_shale_face(diffuse, box_name, face, seed=0, shade_bias=0):
    """Paints calm Mojang Warden/Blackstone-style broad charcoal-slate oil-shale slabs (zero gravelly static)."""
    x0, y0, fw, fh = face_rect(box_name, face)
    shades = [SHALE_DEEP, SHALE_DARK, SHALE_MID, SHALE_LIGHT, SHALE_HIGH]

    for ly in range(fh):
        v_frac = ly / max(1, fh - 1)
        for lx in range(fw):
            # Broad 4x2 horizontal basalt/shale slab clusters (leaving ~70% calm SHALE_MID!)
            bx = (lx + (ly // 2)) // 4
            by = ly // 2
            slab_h = hash2d(bx, by, seed + 17) % 100

            idx = 2
            if face == "top":
                idx = 3
                if slab_h < 22:
                    idx = 2
                elif slab_h > 84:
                    idx = 4
            elif face == "bottom":
                idx = 1
                if slab_h < 24:
                    idx = 0
            else:
                # Calm vertical lighting + subtle broad strata bands
                if slab_h < 18:
                    idx = 1
                elif slab_h > 82 and v_frac < 0.65:
                    idx = 3

                # Soft directional top catchlight & bottom grounding (no harsh 1px picture-frame borders)
                if ly == 0 and fh >= 3:
                    idx = min(3, idx + 1)
                elif ly == fh - 1 and fh >= 4:
                    idx = max(1, idx - 1)

            idx = max(0, min(4, idx + shade_bias))
            diffuse.set(x0 + lx, y0 + ly, shades[idx])


def paint_tar_face(diffuse, box_name, face, seed=0, drip_bottom=False):
    """Paints smooth, glossy obsidian-black crude-oil/tar with cohesive specular sheen (zero static)."""
    x0, y0, fw, fh = face_rect(box_name, face)
    for ly in range(fh):
        for lx in range(fw):
            if face == "top":
                # Smooth pooled glossy tar with cohesive specular highlight patch
                if (2 <= lx <= 4 and 2 <= ly <= 3) or (lx == fw - 3 and 2 <= ly <= 3):
                    col = TAR_SHEEN
                elif (1 <= lx <= 5 and 1 <= ly <= 4) or (fw - 4 <= lx <= fw - 2 and 1 <= ly <= 4):
                    col = TAR_MID
                elif ly == fh - 1 or lx == fw - 1:
                    col = TAR_DEEP
                else:
                    col = TAR_DARK
            elif face == "bottom":
                col = TAR_DEEP
            else:
                # Smooth glossy upper lip & calm dark tar curtain
                if ly == 0:
                    col = TAR_SHEEN if (2 <= lx <= fw - 3 and (lx // 2) % 2 == 1) else TAR_MID
                elif ly == 1:
                    col = TAR_MID if (2 <= lx <= fw - 3) else TAR_DARK
                elif drip_bottom and ly == fh - 1:
                    col = TAR_DEEP if (lx // 2) % 2 == 0 else TAR_DARK
                else:
                    col = TAR_DARK
            diffuse.set(x0 + lx, y0 + ly, col)


def paint_tar_drips_on_upper_arm(diffuse, box_name, seed=0):
    """Paints smooth, cohesive rounded crude-oil drip lobes running down the top of the shale upper arm."""
    for face in ("front", "back", "left", "right"):
        x0, y0, fw, fh = face_rect(box_name, face)
        for lx in range(fw):
            # Smooth 2px-wide cohesive drip lobes (no ragged 1px teeth or checkerboards!)
            lobe_id = lx // 2
            lobe_len = 2 + (hash2d(lobe_id, ord(face[0]), seed + 411) % 3) * 2
            # Softly taper edges of wide lobes by 1px for rounded droplet look
            drip_len = min(fh, max(2, lobe_len - (1 if (lx % 2 == 1 and lobe_len >= 5) else 0)))
            for ly in range(drip_len):
                if ly == drip_len - 1:
                    col = TAR_DEEP
                elif ly == 0 and lx % 3 == 1:
                    col = TAR_SHEEN
                elif ly <= 1:
                    col = TAR_MID
                else:
                    col = TAR_DARK
                diffuse.set(x0 + lx, y0 + ly, col)


def draw_magma_crack(diffuse, glow, box_name, face, points, hot_core=True):
    """Draws a crisp, readable molten-orange magma fissure across a face onto both diffuse & glow layers."""
    x0, y0, fw, fh = face_rect(box_name, face)
    crack_pixels = []
    seen = set()
    for i in range(len(points) - 1):
        ax, ay = points[i]
        bx, by = points[i + 1]
        steps = max(abs(bx - ax), abs(by - ay), 1)
        for s in range(steps + 1):
            t = s / steps
            px = int(round(ax + (bx - ax) * t))
            py = int(round(ay + (by - ay) * t))
            if 0 <= px < fw and 0 <= py < fh and (px, py) not in seen:
                seen.add((px, py))
                crack_pixels.append((px, py))

    # 1. Clean subtle scorched warm-slate halo hugging the magma fissure on diffuse (no random confetti)
    for (px, py) in crack_pixels:
        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
            nx, ny = px + dx, py + dy
            if 0 <= nx < fw and 0 <= ny < fh and (nx, ny) not in seen:
                cur = diffuse.get(x0 + nx, y0 + ny)
                if cur not in (MAGMA_RED, MAGMA_ORANGE, MAGMA_GOLD, MAGMA_WHITE, TAR_DEEP, TAR_DARK, TAR_MID, TAR_SHEEN):
                    diffuse.set(x0 + nx, y0 + ny, SHALE_WARM)

    # 2. Smooth molten temperature progression along the crack on both diffuse & glow
    n = len(crack_pixels)
    for idx, (px, py) in enumerate(crack_pixels):
        center_dist = abs((idx / max(1, n - 1)) - 0.5) * 2.0  # 0 at center, 1 at ends
        if idx == 0 or idx == n - 1:
            col = MAGMA_RED
        elif hot_core and n >= 8 and center_dist < 0.14:
            col = MAGMA_WHITE
        elif hot_core and center_dist < 0.55:
            col = MAGMA_GOLD
        else:
            col = MAGMA_ORANGE
        diffuse.set(x0 + px, y0 + py, col)
        glow.set(x0 + px, y0 + py, col)


def build_entity_textures():
    verify_uv_packing(128, 128)
    diffuse = Canvas(128, 128, CLEAR)
    glow = Canvas(128, 128, CLEAR)

    # 1. Fill all shale stone boxes
    shale_boxes = [
        "chest", "hump", "waist", "head",
        "right_upper_arm", "left_upper_arm",
        "right_forearm", "left_forearm",
        "right_thigh", "left_thigh",
        "right_shin", "left_shin",
    ]
    for b_idx, name in enumerate(shale_boxes):
        for f_idx, face in enumerate(("top", "bottom", "right", "front", "left", "back")):
            bias = -1 if name == "waist" else 0
            paint_shale_face(diffuse, name, face, seed=b_idx * 31 + f_idx * 7, shade_bias=bias)

    # 2. Fill glossy black crude-oil / tar shoulder caps
    for idx, name in enumerate(("right_tar_cap", "left_tar_cap")):
        for f_idx, face in enumerate(("top", "bottom", "right", "front", "left", "back")):
            paint_tar_face(diffuse, name, face, seed=500 + idx * 19 + f_idx, drip_bottom=True)

    # Add smooth dripping black crude oil running down onto the upper arms from the caps
    paint_tar_drips_on_upper_arm(diffuse, "right_upper_arm", seed=601)
    paint_tar_drips_on_upper_arm(diffuse, "left_upper_arm", seed=602)

    # Clean cohesive dark tar trim along the outer shoulder edges of chest top
    cx0, cy0, cfw, cfh = face_rect("chest", "top")
    for ly in range(cfh):
        for lx in range(cfw):
            if lx < 2 or lx >= cfw - 2:
                diffuse.set(cx0 + lx, cy0 + ly, TAR_DARK if (1 <= ly <= cfh - 2) else TAR_DEEP)

    # 3. Paint the iconic glowing face on the head (10x10 front face)
    hx0, hy0, hfw, hfh = face_rect("head", "front")
    # Heavy brow ridge shadow along row 2
    for lx in range(1, 9):
        diffuse.set(hx0 + lx, hy0 + 2, SHALE_DEEP)
    # Recessed dark eye sockets (rows 3..4)
    for lx in range(1, 9):
        diffuse.set(hx0 + lx, hy0 + 3, SHALE_DEEP)
        diffuse.set(hx0 + lx, hy0 + 4, SHALE_DEEP)
    # Glowing molten-orange rectangular eyes (left eye cols 1..3, right eye cols 6..8)
    for ex_start in (1, 6):
        for dx in range(3):
            col = MAGMA_WHITE if dx == 1 else MAGMA_GOLD
            diffuse.set(hx0 + ex_start + dx, hy0 + 3, col)
            glow.set(hx0 + ex_start + dx, hy0 + 3, col)
            col2 = MAGMA_GOLD if dx == 1 else MAGMA_ORANGE
            diffuse.set(hx0 + ex_start + dx, hy0 + 4, col2)
            glow.set(hx0 + ex_start + dx, hy0 + 4, col2)
    # Jagged glowing molten frown/mouth slit matching concept art (rows 6..7)
    # Pattern: col 2 (y=7), col 3 (y=6), col 4 (y=6), col 5 (y=6), col 6 (y=6), col 7 (y=7)
    # with jagged teeth dips at cols 3 & 6
    mouth_pts = [
        (1, 7, MAGMA_RED),
        (2, 6, MAGMA_ORANGE),
        (3, 6, MAGMA_GOLD),
        (4, 7, MAGMA_ORANGE),
        (5, 7, MAGMA_ORANGE),
        (6, 6, MAGMA_GOLD),
        (7, 6, MAGMA_ORANGE),
        (8, 7, MAGMA_RED),
    ]
    for mx, my, mcol in mouth_pts:
        # Dark recessed mouth edge above
        diffuse.set(hx0 + mx, hy0 + my - 1, SHALE_DEEP)
        diffuse.set(hx0 + mx, hy0 + my, mcol)
        glow.set(hx0 + mx, hy0 + my, mcol)
        # Subtle glow spill under center mouth
        if mx in (3, 4, 5, 6) and my == 6:
            diffuse.set(hx0 + mx, hy0 + my + 1, MAGMA_RED)
            glow.set(hx0 + mx, hy0 + my + 1, (200, 55, 8, 220))

    # Small glowing forehead crack on top of head
    draw_magma_crack(diffuse, glow, "head", "top", [(5, 0), (5, 2), (6, 4)], hot_core=False)

    # 4. Paint glowing molten-orange magma veins across chest, hump, back, waist, arms & legs!
    # Chest front (22x18): major dramatic branching fissures around the head recess & down the sternum
    draw_magma_crack(diffuse, glow, "chest", "front", [(15, 0), (14, 4), (16, 8), (13, 12), (12, 16)])
    draw_magma_crack(diffuse, glow, "chest", "front", [(14, 8), (10, 10), (7, 13), (5, 16)])
    draw_magma_crack(diffuse, glow, "chest", "front", [(16, 8), (19, 10), (20, 13)], hot_core=False)
    draw_magma_crack(diffuse, glow, "chest", "front", [(3, 4), (5, 8), (7, 10)], hot_core=False)

    # Chest top (22x16) & Hump top (18x12): glowing volcanic cracks across the hunched shoulders/back
    draw_magma_crack(diffuse, glow, "chest", "top", [(15, 15), (14, 11), (16, 6), (12, 2)])
    draw_magma_crack(diffuse, glow, "chest", "top", [(6, 13), (9, 9), (14, 11)], hot_core=False)
    draw_magma_crack(diffuse, glow, "hump", "top", [(12, 11), (10, 6), (13, 2), (6, 4)])
    draw_magma_crack(diffuse, glow, "hump", "top", [(5, 9), (9, 6)], hot_core=False)

    # Chest back (22x18): glowing volcanic spine fissure
    draw_magma_crack(diffuse, glow, "chest", "back", [(11, 1), (12, 6), (9, 11), (11, 16)])
    draw_magma_crack(diffuse, glow, "chest", "back", [(12, 6), (17, 9), (19, 13)], hot_core=False)
    draw_magma_crack(diffuse, glow, "chest", "back", [(9, 11), (4, 13)], hot_core=False)

    # Chest sides
    draw_magma_crack(diffuse, glow, "chest", "left", [(4, 6), (8, 10), (12, 14)], hot_core=False)
    draw_magma_crack(diffuse, glow, "chest", "right", [(11, 5), (7, 10), (4, 15)], hot_core=False)

    # Waist front & back
    draw_magma_crack(diffuse, glow, "waist", "front", [(10, 0), (9, 4), (11, 7)])
    draw_magma_crack(diffuse, glow, "waist", "back", [(9, 0), (8, 5), (10, 7)], hot_core=False)

    # Upper arms: cracks emerging below the tar drips
    draw_magma_crack(diffuse, glow, "right_upper_arm", "front", [(5, 5), (3, 9), (4, 13)])
    draw_magma_crack(diffuse, glow, "right_upper_arm", "right", [(4, 6), (6, 10), (5, 13)])
    draw_magma_crack(diffuse, glow, "left_upper_arm", "front", [(3, 5), (5, 9), (4, 13)])
    draw_magma_crack(diffuse, glow, "left_upper_arm", "left", [(4, 6), (2, 10), (4, 13)])

    # Massive forearms & club fists (10x18): iconic fiery lightning-veins cracking down into the knuckles!
    draw_magma_crack(diffuse, glow, "right_forearm", "front", [(4, 0), (6, 5), (3, 10), (5, 14), (7, 16)])
    draw_magma_crack(diffuse, glow, "right_forearm", "front", [(6, 5), (8, 8)], hot_core=False)
    draw_magma_crack(diffuse, glow, "right_forearm", "right", [(5, 0), (3, 6), (7, 11), (5, 15)])
    draw_magma_crack(diffuse, glow, "right_forearm", "back", [(4, 2), (6, 9), (4, 15)], hot_core=False)

    draw_magma_crack(diffuse, glow, "left_forearm", "front", [(5, 0), (3, 5), (6, 10), (4, 14), (2, 16)])
    draw_magma_crack(diffuse, glow, "left_forearm", "front", [(3, 5), (1, 9)], hot_core=False)
    draw_magma_crack(diffuse, glow, "left_forearm", "left", [(5, 0), (7, 6), (3, 11), (5, 15)])
    draw_magma_crack(diffuse, glow, "left_forearm", "back", [(5, 2), (3, 9), (6, 15)], hot_core=False)

    # Knuckle grooves on bottom/front of club fists
    for arm in ("right_forearm", "left_forearm"):
        fx0, fy0, ffw, ffh = face_rect(arm, "front")
        for gx in (2, 5, 7):
            diffuse.set(fx0 + gx, fy0 + ffh - 1, SHALE_DEEP)
            diffuse.set(fx0 + gx, fy0 + ffh - 2, SHALE_DEEP)

    # Legs (thighs + shins): glowing orange lava veins running down the front and outer sides
    draw_magma_crack(diffuse, glow, "right_thigh", "front", [(4, 0), (3, 3), (5, 6)])
    draw_magma_crack(diffuse, glow, "right_shin", "front", [(5, 0), (4, 3), (3, 6)])
    draw_magma_crack(diffuse, glow, "right_shin", "right", [(4, 1), (5, 5)], hot_core=False)

    draw_magma_crack(diffuse, glow, "left_thigh", "front", [(3, 0), (5, 3), (4, 6)])
    draw_magma_crack(diffuse, glow, "left_shin", "front", [(4, 0), (6, 3), (5, 6)])
    draw_magma_crack(diffuse, glow, "left_shin", "left", [(4, 1), (3, 5)], hot_core=False)

    write_png(ENTITY_DIFFUSE, 128, 128, diffuse.px)
    write_png(ENTITY_GLOW, 128, 128, glow.px)
    print(f"Wrote {ENTITY_DIFFUSE} (128x128)")
    print(f"Wrote {ENTITY_GLOW} (128x128)")
    return diffuse, glow


def build_trophy_sprite():
    """Generates a crisp 16x16 Mojang Jappa sprite for slag_colossus_core_trophy (Molten Slag Heart):
    A faceted dark oil-shale volcanic heart splitting open with a blazing molten-orange magma core
    and glossy black crude-oil rim drips."""
    c = Canvas(16, 16, CLEAR)
    # 16x16 pixel art layout
    # Legend:
    # . transparent
    # o dark outline / tar deep
    # t glossy tar sheen
    # d shale dark
    # m shale mid
    # l shale light
    # r magma red-orange
    # g magma orange
    # y magma gold
    # w magma white-hot core
    art = [
        "....oo....oo....",
        "...otto..otto...",
        "..odmloooo1mdo..",
        ".odmlmdoodmlmdo.",
        ".omlmrrddrrlmdo.",
        ".odmrggyyggrmdo.",
        ".odmrgywwygrmdo.",
        "..omrgywwygrmo..",
        "..odmrgyygrmdo..",
        "...odmrggrmdo...",
        "...oddmrrmddo...",
        "....odmrrmdo....",
        ".....odrrdo.....",
        "......oddo......",
        ".......oo.......",
        "................",
    ]
    pal = {
        ".": CLEAR,
        "o": (10, 9, 13, 255),
        "t": (44, 43, 56, 255),
        "d": (42, 38, 49, 255),
        "m": (56, 51, 64, 255),
        "l": (73, 67, 82, 255),
        "1": (92, 85, 102, 255),
        "r": (212, 64, 10, 255),
        "g": (255, 128, 18, 255),
        "y": (255, 198, 48, 255),
        "w": (255, 244, 168, 255),
    }
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            c.set(x, y, pal[ch])

    # Add glowing ember flecks floating slightly off top & tar drip at bottom
    c.set(7, 1, (255, 128, 18, 255))
    c.set(8, 2, (212, 64, 10, 255))
    c.set(2, 8, (10, 9, 13, 255))
    c.set(13, 8, (10, 9, 13, 255))
    c.set(13, 9, (26, 25, 34, 255))

    write_png(TROPHY_SPRITE, 16, 16, c.px)
    print(f"Wrote {TROPHY_SPRITE} (16x16)")
    return c


def build_spawn_egg_sprite():
    """Generates a crisp 16x16 Mojang 26.3-style spawn egg for The Slag Colossus:
    Dark oil-shale charcoal stone shell, glossy black tar cap at top, glowing molten-orange magma spots & eyes."""
    c = Canvas(16, 16, CLEAR)
    art = [
        "................",
        "......oooo......",
        ".....otttto.....",
        "....ottddtto....",
        "...otodmmdoto...",
        "...odmlmmlmdo...",
        "..odmygddgymdo..",
        "..odmrrddmrmdo..",
        "..odmdmmrrmmdo..",
        "..odmrrgygrmdo..",
        "..odmrgymmdmdo..",
        "...odmrmmrmdo...",
        "...odddrrdddo...",
        "....ooddddoo....",
        "......oooo......",
        "................",
    ]
    pal = {
        ".": CLEAR,
        "o": (10, 9, 13, 255),
        "t": (26, 25, 34, 255),
        "d": (42, 38, 49, 255),
        "m": (56, 51, 64, 255),
        "l": (73, 67, 82, 255),
        "r": (212, 64, 10, 255),
        "g": (255, 128, 18, 255),
        "y": (255, 198, 48, 255),
    }
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            c.set(x, y, pal[ch])
    # Specular tar shine pixel on top-left of egg
    c.set(6, 2, (44, 43, 56, 255))
    c.set(5, 3, (44, 43, 56, 255))
    # White-hot eye/core glints
    c.set(5, 6, (255, 244, 168, 255))
    c.set(10, 6, (255, 244, 168, 255))
    c.set(8, 9, (255, 244, 168, 255))

    write_png(SPAWN_EGG_SPRITE, 16, 16, c.px)
    print(f"Wrote {SPAWN_EGG_SPRITE} (16x16)")
    return c


def write_preview(diffuse, glow, trophy, egg, preview_path):
    """Writes an upscaled inspection sheet (4x entity atlas + 4x glow + 16x sprites) for visual QA."""
    scale = 3
    ew = 128 * scale
    w = ew * 2 + 24 + 16 * 10
    h = ew + 24
    sheet = Canvas(w, h, (24, 24, 30, 255))

    def blit_scaled(src, ox, oy, sc):
        for y in range(src.h):
            for x in range(src.w):
                col = src.get(x, y)
                if col[3] == 0:
                    continue
                for dy in range(sc):
                    for dx in range(sc):
                        sheet.blend(ox + x * sc + dx, oy + y * sc + dy, col)

    # Left: diffuse atlas
    blit_scaled(diffuse, 8, 12, scale)
    # Middle: dark cave view with glow overlay composited over darkened diffuse
    dark_diff = Canvas(128, 128, CLEAR)
    for i, (r, g, b, a) in enumerate(diffuse.px):
        if a > 0:
            dark_diff.px[i] = (r // 4, g // 4, b // 4, a)
    blit_scaled(dark_diff, 16 + ew, 12, scale)
    blit_scaled(glow, 16 + ew, 12, scale)

    # Right: Trophy & Spawn Egg upscaled 8x
    blit_scaled(trophy, 24 + ew * 2 + 12, 24, 8)
    blit_scaled(egg, 24 + ew * 2 + 12, 24 + 128 + 24, 8)

    write_png(preview_path, w, h, sheet.px)
    print(f"Wrote preview sheet to {preview_path}")


if __name__ == "__main__":
    diff, gl = build_entity_textures()
    tr = build_trophy_sprite()
    eg = build_spawn_egg_sprite()
    if "--preview" in sys.argv:
        idx = sys.argv.index("--preview")
        if idx + 1 < len(sys.argv):
            write_preview(diff, gl, tr, eg, sys.argv[idx + 1])
