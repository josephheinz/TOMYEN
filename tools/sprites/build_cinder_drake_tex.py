"""Builds the Ancient Cinder Drake (Tier 4 Overworld Dragon Miniboss) textures & sprites:
  1. assets/tomyen/textures/entity/cinder_drake/ancient_cinder_drake.png      (128x128 albedo)
  2. assets/tomyen/textures/entity/cinder_drake/ancient_cinder_drake_glow.png (128x128 emissive EyesLayer)
  3. assets/tomyen/textures/item/cinder_drake_skull_trophy.png                (16x16 Jappa trophy sprite)
  4. assets/tomyen/textures/item/ancient_cinder_drake_spawn_egg.png           (16x16 Jappa spawn egg sprite)

All UV coordinates strictly match AncientCinderDrakeModel.java and are verified for zero overlaps.
With --preview PATH, also renders a 4-angle isometric 3D preview PNG of the model using the generated textures.

Usage:
  python tools/sprites/build_cinder_drake_tex.py [--preview out.png]
"""
import math
import os
import struct
import sys
import zlib

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
TEX_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures")
ENTITY_TEX = os.path.join(TEX_DIR, "entity", "cinder_drake", "ancient_cinder_drake.png")
GLOW_TEX = os.path.join(TEX_DIR, "entity", "cinder_drake", "ancient_cinder_drake_glow.png")
TROPHY_TEX = os.path.join(TEX_DIR, "item", "cinder_drake_skull_trophy.png")
EGG_TEX = os.path.join(TEX_DIR, "item", "ancient_cinder_drake_spawn_egg.png")


# ---------------------------------------------------------------------------
# Pure-Python RGBA Canvas & PNG Writer (zero external dependencies required)
# ---------------------------------------------------------------------------

class Canvas:
    def __init__(self, w, h, fill=(0, 0, 0, 0)):
        self.w = w
        self.h = h
        self.px = [fill] * (w * h)

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return (0, 0, 0, 0)

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = c

    def rect(self, x, y, w, h, c):
        for py in range(y, y + h):
            for px in range(x, x + w):
                self.set(px, py, c)

    def save(self, path):
        raw = b"".join(
            b"\x00" + b"".join(struct.pack("BBBB", *self.px[y * self.w + x]) for x in range(self.w))
            for y in range(self.h)
        )
        def chunk(tag, data):
            return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        with open(path, "wb") as f:
            f.write(
                b"\x89PNG\r\n\x1a\n"
                + chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9))
                + chunk(b"IEND", b"")
            )


def h2(x, y, seed=0):
    """Deterministic integer hash in [0, 1)."""
    n = (x * 374761393 + y * 668265263 + seed * 2147483647) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65536.0


def lerp_c(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return (
        int(round(c1[0] + (c2[0] - c1[0]) * t)),
        int(round(c1[1] + (c2[1] - c1[1]) * t)),
        int(round(c1[2] + (c2[2] - c1[2]) * t)),
        int(round(c1[3] + (c2[3] - c1[3]) * t)),
    )


# ---------------------------------------------------------------------------
# Color Palette (faithful to Panel 2 — Ancient Cinder Drake concept art)
# ---------------------------------------------------------------------------
# Charred obsidian / dark burnt-umber dragon scales
SCALE_DEEP    = (29, 20, 21, 255)
SCALE_DARK    = (46, 30, 29, 255)
SCALE_MID     = (67, 42, 36, 255)
SCALE_LIGHT   = (92, 57, 44, 255)
SCALE_HIGH    = (114, 71, 52, 255)
SCALE_RUST    = (136, 70, 42, 255)

# Molten magma cracks & glowing core
MAGMA_DARK    = (166, 48, 16, 255)
MAGMA_RED     = (216, 78, 18, 255)
MAGMA_ORANGE  = (248, 128, 24, 255)
MAGMA_GOLD    = (255, 194, 52, 255)
MAGMA_WHITE   = (255, 242, 160, 255)

# Emissive glow colors (additive EyesLayer; black/transparent = no glow)
GLOW_NONE     = (0, 0, 0, 0)
GLOW_DIM      = (115, 36, 8, 255)
GLOW_EMBER    = (190, 68, 14, 255)
GLOW_ORANGE   = (245, 120, 20, 255)
GLOW_GOLD     = (255, 198, 56, 255)
GLOW_CORE     = (255, 246, 175, 255)

# Pale fossilized dragon bone (horns, dorsal spikes, claws, teeth)
BONE_SHADOW   = (124, 108, 86, 255)
BONE_MID      = (176, 160, 128, 255)
BONE_LIGHT    = (218, 204, 168, 255)
BONE_BRIGHT   = (242, 234, 208, 255)

# Wing membrane (charred burnt-orange to amber leather)
WING_EDGE     = (44, 25, 22, 255)
WING_DARK     = (98, 41, 21, 255)
WING_MID      = (156, 66, 24, 255)
WING_AMBER    = (208, 98, 28, 255)
WING_VEIN     = (244, 148, 38, 255)


# ---------------------------------------------------------------------------
# UV Box Registry (strictly matches AncientCinderDrakeModel.java)
# Each entry: name -> (u, v, dx, dy, dz)
# ---------------------------------------------------------------------------
UV_BOXES = {
    "chest":            (0,   0, 14, 12, 12),
    "abdomen":          (52,  0, 12, 10, 12),
    "belly_core":       (0,  24, 10,  3, 18),
    "neck":             (56, 22,  9,  9, 11),
    "cranium":          (0,  45, 10,  7,  8),
    "snout":            (36, 45,  8,  5,  8),
    "jaw":              (68, 42,  7,  3, 11),
    "tail1":            (0,  60,  9,  7, 10),
    "tail2":            (38, 60,  7,  5, 10),
    "tail3":            (72, 56,  4,  3,  9),
    "wing_mem_inner":   (0,  77, 15,  1, 13),
    "wing_mem_outer":   (0,  91, 16,  1, 12),
    "wing_strut_inner": (56, 75, 15,  3,  3),
    "wing_strut_outer": (56, 81, 16,  2,  2),
    "upper_leg":        (56, 85,  5,  9,  6),
    "back_thigh":       (78, 85,  5,  9,  7),
    "lower_leg":        (100, 0,  4,  8,  5),
    "foot":             (100, 13, 6,  3,  7),
    "horn_base":        (100, 23, 2,  2,  6),
    "horn_tip":         (100, 31, 2,  2,  5),
    "spike_large":      (104, 42, 2,  4,  3),
    "spike_med":        (114, 42, 2,  3,  3),
    "spike_small":      (104, 49, 2,  3,  2),
    "claw":             (112, 49, 1,  2,  3),
    "nostril":          (104, 54, 2,  1,  2),
    "tooth":            (112, 54, 1,  2,  1),
    "tail_fin":         (98,  57, 2,  4,  6),
    "brow_ridge":       (98,  67, 2,  2,  4),
}


def verify_uv_layout():
    grid = {}
    for name, (u, v, dx, dy, dz) in UV_BOXES.items():
        w = 2 * dz + 2 * dx
        h = dz + dy
        assert u >= 0 and v >= 0 and u + w <= 128 and v + h <= 128, (
            f"UV out of 128x128 bounds: {name} -> ({u},{v})+{w}x{h}"
        )
        # Check exact face rects (Minecraft leaves the two top corners unused, check all 6 faces)
        faces = [
            (u + dz, v, dx, dz),                     # top
            (u + dz + dx, v, dx, dz),                # bottom
            (u, v + dz, dz, dy),                     # right
            (u + dz, v + dz, dx, dy),                # front
            (u + dz + dx, v + dz, dz, dy),           # left
            (u + dz + dx + dz, v + dz, dx, dy),      # back
        ]
        for fx, fy, fw, fh in faces:
            for py in range(fy, fy + fh):
                for px in range(fx, fx + fw):
                    if (px, py) in grid:
                        raise AssertionError(f"UV overlap at ({px},{py}) between {grid[(px, py)]} and {name}")
                    grid[(px, py)] = name


def face_rects(name):
    u, v, dx, dy, dz = UV_BOXES[name]
    return {
        "top":    (u + dz, v, dx, dz),
        "bottom": (u + dz + dx, v, dx, dz),
        "right":  (u, v + dz, dz, dy),
        "front":  (u + dz, v + dz, dx, dy),
        "left":   (u + dz + dx, v + dz, dz, dy),
        "back":   (u + dz + dx + dz, v + dz, dx, dy),
    }


def paint_scales(albedo, glow, rect, seed, top_bright=0.0, molten_bottom=0.0, crack_density=0.0, face_kind="side"):
    """Paints Jappa-style armored obsidian/charred-brown dragonscales with optional magma cracks."""
    rx, ry, rw, rh = rect
    for ly in range(rh):
        for lx in range(rw):
            x, y = rx + lx, ry + ly
            # Staggered brick/scale tile pattern (2x2 or 2x3 overlapping scales)
            row = ly // 2
            col = (lx + (row % 2)) // 2
            tile_h = h2(col, row, seed)
            local_x = (lx + (row % 2)) % 2
            local_y = ly % 2
            edge = (local_x == 0 and local_y == 1)

            # Vertical shading gradient
            v_frac = ly / max(1, rh - 1)
            shade = tile_h * 0.55 + (1.0 - v_frac) * 0.25 + top_bright
            if edge:
                shade -= 0.22
            if lx == 0 or lx == rw - 1 or ly == 0 or ly == rh - 1:
                shade -= 0.10

            if shade < 0.22:
                c = SCALE_DEEP
            elif shade < 0.42:
                c = SCALE_DARK
            elif shade < 0.64:
                c = SCALE_MID
            elif shade < 0.82:
                c = SCALE_LIGHT
            else:
                c = SCALE_HIGH

            # Subtle warm scorched rust accent on occasional scale edges
            if tile_h > 0.83 and local_y == 0:
                c = SCALE_RUST

            albedo.set(x, y, c)

            # Optional glowing magma cracks along scale mortar seams
            is_seam = (local_x == 0) or (local_y == 1)
            if crack_density > 0.0 and is_seam:
                # Veined crack wave across the face
                wave = math.sin((lx * 0.85 + ly * 0.55) + seed * 0.7) * 0.5 + 0.5
                chance = h2(lx, ly, seed + 91)
                if wave * 0.6 + chance * 0.4 > (1.0 - crack_density):
                    if v_frac > 0.45 or face_kind == "front":
                        albedo.set(x, y, MAGMA_ORANGE)
                        glow.set(x, y, GLOW_ORANGE)
                    else:
                        albedo.set(x, y, MAGMA_RED)
                        glow.set(x, y, GLOW_EMBER)

            # Molten glow rising from the bottom/belly edge
            if molten_bottom > 0.0 and v_frac > (1.0 - molten_bottom):
                b_strength = (v_frac - (1.0 - molten_bottom)) / molten_bottom
                n = h2(lx, ly, seed + 33)
                if b_strength > 0.65 or (is_seam and b_strength > 0.25) or n < b_strength * 0.55:
                    if b_strength > 0.82 and n > 0.35:
                        albedo.set(x, y, MAGMA_GOLD)
                        glow.set(x, y, GLOW_GOLD)
                    elif b_strength > 0.45:
                        albedo.set(x, y, MAGMA_ORANGE)
                        glow.set(x, y, GLOW_ORANGE)
                    else:
                        albedo.set(x, y, MAGMA_RED)
                        glow.set(x, y, GLOW_EMBER)


def paint_molten_plates(albedo, glow, rect, seed, intensity=1.0):
    """Paints segmented blazing-molten chest/belly magma plates with dark charred ribs."""
    rx, ry, rw, rh = rect
    for ly in range(rh):
        for lx in range(rw):
            x, y = rx + lx, ry + ly
            cx = abs((lx + 0.5) / max(1, rw) - 0.5) * 2.0  # 0 at center, 1 at edge
            # Horizontal rib bands every 3px
            rib = (ly % 3 == 0)
            center_vein = cx < 0.38
            mid_glow = cx < 0.72
            n = h2(lx, ly, seed)

            if rib and not center_vein and cx > 0.55:
                albedo.set(x, y, SCALE_DARK)
            elif rib and cx >= 0.28:
                albedo.set(x, y, MAGMA_DARK if n < 0.5 else SCALE_MID)
                if n >= 0.5:
                    glow.set(x, y, GLOW_DIM)
            elif center_vein:
                if (ly % 3 == 1) and cx < 0.22 and intensity > 0.8:
                    albedo.set(x, y, MAGMA_WHITE)
                    glow.set(x, y, GLOW_CORE)
                elif n > 0.25:
                    albedo.set(x, y, MAGMA_GOLD)
                    glow.set(x, y, GLOW_GOLD)
                else:
                    albedo.set(x, y, MAGMA_ORANGE)
                    glow.set(x, y, GLOW_ORANGE)
            elif mid_glow:
                if (ly % 3 == 2) or n > 0.45:
                    albedo.set(x, y, MAGMA_ORANGE)
                    glow.set(x, y, GLOW_ORANGE)
                else:
                    albedo.set(x, y, MAGMA_RED)
                    glow.set(x, y, GLOW_EMBER)
            else:
                if n > 0.72 and not rib:
                    albedo.set(x, y, MAGMA_RED)
                    glow.set(x, y, GLOW_DIM)
                else:
                    albedo.set(x, y, SCALE_DARK if n < 0.5 else SCALE_MID)


def paint_bone(albedo, rect, seed, tip_up=True):
    """Paints pale fossilized bone with Jappa-style weathered shading."""
    rx, ry, rw, rh = rect
    for ly in range(rh):
        for lx in range(rw):
            x, y = rx + lx, ry + ly
            t = (1.0 - ly / max(1, rh - 1)) if tip_up else (ly / max(1, rh - 1))
            edge = (lx == 0 or lx == rw - 1)
            n = h2(lx, ly, seed) * 0.25
            val = t * 0.75 + n - (0.18 if edge and rw > 2 else 0.0)
            if val < 0.25:
                c = BONE_SHADOW
            elif val < 0.55:
                c = BONE_MID
            elif val < 0.82:
                c = BONE_LIGHT
            else:
                c = BONE_BRIGHT
            albedo.set(x, y, c)


def paint_wing_membrane(albedo, glow, rect, seed, is_outer=False):
    """Paints fiery charred-amber veined draconic wing membrane with dark scalloped trailing edge."""
    rx, ry, rw, rh = rect
    for ly in range(rh):
        for lx in range(rw):
            x, y = rx + lx, ry + ly
            u_f = lx / max(1, rw - 1)
            v_f = ly / max(1, rh - 1)  # 0 near leading bone spar, 1 at trailing edge

            # Subtle scalloped dark border at trailing edge
            scallop = math.sin(u_f * math.pi * (3.0 if is_outer else 2.0)) * 0.10
            if v_f > 0.88 - scallop:
                albedo.set(x, y, WING_EDGE if v_f > 0.93 - scallop else SCALE_DARK)
                continue

            # Radiating bone finger veins fanning from leading edge
            vein_dist = min(
                abs(u_f - 0.18 - v_f * 0.10),
                abs(u_f - 0.52 - v_f * 0.08),
                abs(u_f - 0.84 - v_f * 0.06),
            )
            if vein_dist < 0.045:
                albedo.set(x, y, SCALE_DARK if v_f < 0.4 else WING_EDGE)
                continue

            # Glowing magma veins branching near the rib struts & center
            glow_vein = (
                abs(math.sin((u_f * 5.0 + v_f * 2.5) * math.pi)) < 0.14
                and v_f > 0.12 and v_f < 0.80
            )
            n = h2(lx, ly, seed)

            # Warm ember gradient: darker near leading bone & trailing edge, blazing amber in the center
            heat = math.sin(v_f * math.pi) * (0.85 if not is_outer else 0.95) + n * 0.25
            if glow_vein and heat > 0.45:
                albedo.set(x, y, MAGMA_GOLD if heat > 0.85 else WING_VEIN)
                glow.set(x, y, GLOW_GOLD if heat > 0.85 else GLOW_ORANGE)
            elif heat > 0.82:
                albedo.set(x, y, WING_AMBER)
                glow.set(x, y, GLOW_EMBER)
            elif heat > 0.55:
                albedo.set(x, y, WING_MID)
                if n > 0.65:
                    glow.set(x, y, GLOW_DIM)
            elif heat > 0.30:
                albedo.set(x, y, WING_DARK)
            else:
                albedo.set(x, y, WING_EDGE)


def build_entity_textures():
    verify_uv_layout()
    albedo = Canvas(128, 128, (0, 0, 0, 0))
    glow = Canvas(128, 128, GLOW_NONE)

    # 1. CHEST: dark armored obsidian back/sides with dramatic glowing molten chest plate on front & bottom!
    cf = face_rects("chest")
    paint_scales(albedo, glow, cf["top"],    11, top_bright=0.14, crack_density=0.10)
    paint_scales(albedo, glow, cf["back"],   12, top_bright=0.05, crack_density=0.10)
    paint_scales(albedo, glow, cf["left"],   13, molten_bottom=0.18, crack_density=0.18)
    paint_scales(albedo, glow, cf["right"],  14, molten_bottom=0.18, crack_density=0.18)
    paint_molten_plates(albedo, glow, cf["front"],  15, intensity=1.0)
    paint_molten_plates(albedo, glow, cf["bottom"], 16, intensity=1.0)

    # 2. ABDOMEN: dark armored scales on top/sides, molten belly underside
    af = face_rects("abdomen")
    paint_scales(albedo, glow, af["top"],    21, top_bright=0.12, crack_density=0.08)
    paint_scales(albedo, glow, af["front"],  22, molten_bottom=0.25, crack_density=0.16)
    paint_scales(albedo, glow, af["back"],   23, molten_bottom=0.15, crack_density=0.12)
    paint_scales(albedo, glow, af["left"],   24, molten_bottom=0.16, crack_density=0.16)
    paint_scales(albedo, glow, af["right"],  25, molten_bottom=0.16, crack_density=0.16)
    paint_molten_plates(albedo, glow, af["bottom"], 26, intensity=0.95)

    # 3. BELLY CORE: blazing molten sternum & belly keel
    bf = face_rects("belly_core")
    for k, r in bf.items():
        paint_molten_plates(albedo, glow, r, 30 + len(k), intensity=1.0)

    # 4. NECK: armored top/sides, blazing magma throat on bottom & front
    nf = face_rects("neck")
    paint_scales(albedo, glow, nf["top"],    41, top_bright=0.14, crack_density=0.12)
    paint_scales(albedo, glow, nf["back"],   42, top_bright=0.05, crack_density=0.12)
    paint_scales(albedo, glow, nf["left"],   43, molten_bottom=0.40, crack_density=0.20)
    paint_scales(albedo, glow, nf["right"],  44, molten_bottom=0.40, crack_density=0.20)
    paint_molten_plates(albedo, glow, nf["front"],  45, intensity=0.95)
    paint_molten_plates(albedo, glow, nf["bottom"], 46, intensity=1.0)

    # 5. CRANIUM: armored head with fierce glowing fiery eyes!
    hf = face_rects("cranium")
    paint_scales(albedo, glow, hf["top"],    51, top_bright=0.16, crack_density=0.12)
    paint_scales(albedo, glow, hf["back"],   52, top_bright=0.05, crack_density=0.10)
    paint_scales(albedo, glow, hf["front"],  53, top_bright=0.06, crack_density=0.16)
    paint_scales(albedo, glow, hf["left"],   54, top_bright=0.05, crack_density=0.16)
    paint_scales(albedo, glow, hf["right"],  55, top_bright=0.05, crack_density=0.16)
    paint_molten_plates(albedo, glow, hf["bottom"], 56, intensity=0.85)

    # Paint fierce slanted glowing dragon eyes on FRONT corners AND SIDE faces of cranium!
    fx, fy, fw, fh = hf["front"]
    # Front-facing inner eye glints (10x7 front face -> left eye x=1..2, right eye x=7..8, y=2..3)
    for ex in (1, 2, 7, 8):
        albedo.set(fx + ex, fy + 3, MAGMA_GOLD)
        glow.set(fx + ex, fy + 3, GLOW_CORE)
        albedo.set(fx + ex, fy + 2, MAGMA_ORANGE)
        glow.set(fx + ex, fy + 2, GLOW_ORANGE)
    # Side-facing glowing eyes on left (+X) and right (-X) cranium faces (8x7)
    lx, ly, lw, lh = hf["left"]
    for dx_e, dy_e, col, gl in [
        (1, 3, MAGMA_WHITE, GLOW_CORE), (2, 3, MAGMA_GOLD, GLOW_GOLD), (3, 2, MAGMA_ORANGE, GLOW_ORANGE),
        (1, 2, MAGMA_ORANGE, GLOW_ORANGE), (2, 2, MAGMA_GOLD, GLOW_GOLD),
    ]:
        albedo.set(lx + dx_e, ly + dy_e, col)
        glow.set(lx + dx_e, ly + dy_e, gl)
    rx, ry, rw, rh = hf["right"]
    for dx_e, dy_e, col, gl in [
        (rw - 2, 3, MAGMA_WHITE, GLOW_CORE), (rw - 3, 3, MAGMA_GOLD, GLOW_GOLD), (rw - 4, 2, MAGMA_ORANGE, GLOW_ORANGE),
        (rw - 2, 2, MAGMA_ORANGE, GLOW_ORANGE), (rw - 3, 2, MAGMA_GOLD, GLOW_GOLD),
    ]:
        albedo.set(rx + dx_e, ry + dy_e, col)
        glow.set(rx + dx_e, ry + dy_e, gl)

    # 6. SNOUT: blocky sculpted snout with glowing molten upper palate & nostrils
    sf = face_rects("snout")
    paint_scales(albedo, glow, sf["top"],   61, top_bright=0.14, crack_density=0.14)
    paint_scales(albedo, glow, sf["front"], 62, top_bright=0.08, molten_bottom=0.35, crack_density=0.18)
    paint_scales(albedo, glow, sf["back"],  63, top_bright=0.04)
    paint_scales(albedo, glow, sf["left"],  64, molten_bottom=0.30, crack_density=0.16)
    paint_scales(albedo, glow, sf["right"], 65, molten_bottom=0.30, crack_density=0.16)
    paint_molten_plates(albedo, glow, sf["bottom"], 66, intensity=1.0)
    # Glowing nostril embers on front of snout
    sfx, sfy, sfw, sfh = sf["front"]
    for nx in (1, sfw - 2):
        albedo.set(sfx + nx, sfy + 1, MAGMA_ORANGE)
        glow.set(sfx + nx, sfy + 1, GLOW_ORANGE)

    # 7. LOWER JAW: dark outer jaw with fiery molten inner mouth (top face) & molten chin cracks
    jf = face_rects("jaw")
    paint_molten_plates(albedo, glow, jf["top"],    71, intensity=1.0)  # glowing inner mouth!
    paint_scales(albedo, glow, jf["front"],  72, molten_bottom=0.35, crack_density=0.22)
    paint_scales(albedo, glow, jf["back"],   73, molten_bottom=0.35)
    paint_scales(albedo, glow, jf["left"],   74, molten_bottom=0.25, crack_density=0.22)
    paint_scales(albedo, glow, jf["right"],  75, molten_bottom=0.25, crack_density=0.22)
    paint_scales(albedo, glow, jf["bottom"], 76, crack_density=0.38)
    # Glowing rim along upper edge of jaw sides (matches glowing maw in concept art!)
    for side in ("left", "right", "front"):
        jx, jy, jw, jh = jf[side]
        for ix in range(jw):
            if ix % 2 == 0:
                albedo.set(jx + ix, jy, MAGMA_GOLD)
                glow.set(jx + ix, jy, GLOW_GOLD)
            else:
                albedo.set(jx + ix, jy, BONE_LIGHT)  # tiny fangs!

    # 8. TAIL SEGMENTS 1, 2, 3: armored scales + glowing molten underside & subtle ember seams
    for idx, tname in enumerate(("tail1", "tail2", "tail3")):
        tf = face_rects(tname)
        paint_scales(albedo, glow, tf["top"],    80 + idx * 7, top_bright=0.12, crack_density=0.08)
        paint_scales(albedo, glow, tf["front"],  81 + idx * 7, crack_density=0.10)
        paint_scales(albedo, glow, tf["back"],   82 + idx * 7, molten_bottom=0.20, crack_density=0.14)
        paint_scales(albedo, glow, tf["left"],   83 + idx * 7, molten_bottom=0.18, crack_density=0.14)
        paint_scales(albedo, glow, tf["right"],  84 + idx * 7, molten_bottom=0.18, crack_density=0.14)
        paint_molten_plates(albedo, glow, tf["bottom"], 85 + idx * 7, intensity=0.82 - idx * 0.1)

    # 9. WINGS (struts + fiery amber veined membranes)
    for wname, is_outer, seed in (("wing_mem_inner", False, 101), ("wing_mem_outer", True, 111)):
        wf = face_rects(wname)
        paint_wing_membrane(albedo, glow, wf["top"], seed, is_outer)
        paint_wing_membrane(albedo, glow, wf["bottom"], seed + 1, is_outer)
        for edge_face in ("front", "back", "left", "right"):
            paint_scales(albedo, glow, wf[edge_face], seed + 2, top_bright=-0.05)

    for sname, seed in (("wing_strut_inner", 121), ("wing_strut_outer", 131)):
        stf = face_rects(sname)
        for k, r in stf.items():
            paint_scales(albedo, glow, r, seed + len(k), top_bright=0.05, crack_density=0.14)

    # 10. LEGS & FEET: dark charred armored scales with subtle orange magma fissures (no harsh knee bands!)
    for lname, seed in (
        ("upper_leg", 141),
        ("back_thigh", 151),
        ("lower_leg", 161),
        ("foot", 171),
    ):
        lf = face_rects(lname)
        for k, r in lf.items():
            paint_scales(
                albedo, glow, r, seed + len(k),
                top_bright=0.12 if k == "top" else 0.0,
                molten_bottom=0.0,
                crack_density=0.20 if k in ("left", "right", "front") else 0.06,
            )

    # 11. PALE FOSSILIZED BONE PARTS (horns, dorsal spikes, claws, teeth, tail fin)
    for bname, seed, tip_up in (
        ("horn_base",   181, False),
        ("horn_tip",    182, False),
        ("spike_large", 183, True),
        ("spike_med",   184, True),
        ("spike_small", 185, True),
        ("claw",        186, False),
        ("tooth",       187, False),
        ("tail_fin",    188, True),
    ):
        bf = face_rects(bname)
        for k, r in bf.items():
            paint_bone(albedo, r, seed + len(k), tip_up=tip_up)

    # 12. NOSTRIL & BROW RIDGE (dark charred scales with slight highlight)
    for dname, seed in (("nostril", 191), ("brow_ridge", 195)):
        df = face_rects(dname)
        for k, r in df.items():
            paint_scales(albedo, glow, r, seed + len(k), top_bright=0.16, crack_density=0.05)

    albedo.save(ENTITY_TEX)
    glow.save(GLOW_TEX)
    print(f"Wrote {ENTITY_TEX} and {GLOW_TEX} (128x128, 0 UV overlaps)")
    return albedo, glow


# ---------------------------------------------------------------------------
# 16x16 Jappa Item Sprites: Horned Skull Trophy & Spawn Egg
# ---------------------------------------------------------------------------

def build_trophy_sprite():
    """16x16 Mojang Jappa-style Cinder Drake Horned Trophy sprite."""
    c = Canvas(16, 16, (0, 0, 0, 0))
    # Symbolic pixel map (16x16):
    # . = transparent
    # O = dark obsidian outline
    # D = dark charred scale
    # M = mid charred scale
    # L = highlight charred scale
    # b = bone shadow, B = bone mid, I = ivory bright bone
    # R = magma red, F = fiery orange, G = molten gold, W = bright core
    grid = [
        "..I..........I..",
        ".IBb........bBI.",
        ".bBBO......OBBb.",
        "..bBBOOOOOOBBb..",
        "...OODMMMDOOO...",
        "..bBOMLLLMOBb...",
        ".IBBMDMMMDMBBI..",
        "..OODGFMFGDOO...",
        "...ODMWRWMDMO...",
        "...ODMMMMMDMO...",
        "....ODFRFDOO....",
        "....OIGFGIO.....",
        ".....OFWFO......",
        ".....OFRFO......",
        "......OOO.......",
        "................",
    ]
    pal = {
        ".": (0, 0, 0, 0),
        "O": (26, 17, 18, 255),
        "D": (50, 32, 30, 255),
        "M": (78, 48, 40, 255),
        "L": (110, 68, 50, 255),
        "b": (132, 114, 90, 255),
        "B": (184, 168, 134, 255),
        "I": (236, 226, 194, 255),
        "R": (205, 66, 18, 255),
        "F": (248, 128, 24, 255),
        "G": (255, 200, 56, 255),
        "W": (255, 244, 172, 255),
    }
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            c.set(x, y, pal[ch])
    c.save(TROPHY_TEX)
    print(f"Wrote {TROPHY_TEX} (16x16)")


def build_spawn_egg_sprite():
    """16x16 Mojang Jappa-style Ancient Cinder Drake Spawn Egg (charred obsidian + molten cracks + tiny horns)."""
    c = Canvas(16, 16, (0, 0, 0, 0))
    grid = [
        "................",
        "....I......I....",
        "...bBOOOOOOBb...",
        "....ODMMMMDO....",
        "...ODMLFLMLDO...",
        "..ODMMFGGFMMDO..",
        "..ODMRFGFRMMDO..",
        ".ODMMMDFDDMMMDO.",
        ".ODMMFGGFMDRMD0.",
        ".ODMRFWWFFMMMDO.",
        ".ODMMFGGFFRMMDO.",
        "..ODMMRFDFMMDO..",
        "..ODMRFGFRMMDO..",
        "...ODDMMRFDD0...",
        "....OOOOOOOO....",
        "................",
    ]
    pal = {
        ".": (0, 0, 0, 0),
        "O": (24, 16, 17, 255),
        "0": (24, 16, 17, 255),
        "D": (46, 29, 28, 255),
        "M": (72, 44, 37, 255),
        "L": (102, 62, 47, 255),
        "b": (132, 114, 90, 255),
        "B": (184, 168, 134, 255),
        "I": (236, 226, 194, 255),
        "R": (205, 66, 18, 255),
        "F": (248, 128, 24, 255),
        "G": (255, 200, 56, 255),
        "W": (255, 244, 172, 255),
    }
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            c.set(x, y, pal[ch])
    c.save(EGG_TEX)
    print(f"Wrote {EGG_TEX} (16x16)")


# ---------------------------------------------------------------------------
# Minimal 3D Software Rasterizer for Multi-View Preview Inspection
# ---------------------------------------------------------------------------

def mat_mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(4)) for j in range(4)] for i in range(4)]


def mat_trans(tx, ty, tz):
    return [[1, 0, 0, tx], [0, 1, 0, ty], [0, 0, 1, tz], [0, 0, 0, 1]]


def mat_rx(a):
    c, s = math.cos(a), math.sin(a)
    return [[1, 0, 0, 0], [0, c, -s, 0], [0, s, c, 0], [0, 0, 0, 1]]


def mat_ry(a):
    c, s = math.cos(a), math.sin(a)
    return [[c, 0, s, 0], [0, 1, 0, 0], [-s, 0, c, 0], [0, 0, 0, 1]]


def mat_rz(a):
    c, s = math.cos(a), math.sin(a)
    return [[c, -s, 0, 0], [s, c, 0, 0], [0, 0, 1, 0], [0, 0, 0, 1]]


def xform(m, p):
    return (
        m[0][0] * p[0] + m[0][1] * p[1] + m[0][2] * p[2] + m[0][3],
        m[1][0] * p[0] + m[1][1] * p[1] + m[1][2] * p[2] + m[1][3],
        m[2][0] * p[0] + m[2][1] * p[1] + m[2][2] * p[2] + m[2][3],
    )


def build_model_parts():
    """Mirrors AncientCinderDrakeModel.createBodyLayer() exactly for 3D preview inspection."""
    def part(pos, rot, boxes, children=None):
        return {"pos": pos, "rot": rot, "boxes": boxes, "children": children or []}

    # Horns (swept back)
    left_horn = part((3.5, -4.5, -2.0), (0.55, 0.28, 0.18), [
        ("horn_base", (-1, -1, 0, 2, 2, 6)),
        ("horn_tip",  (-1, -2, 5, 2, 2, 5)),
    ])
    right_horn = part((-3.5, -4.5, -2.0), (0.55, -0.28, -0.18), [
        ("horn_base", (-1, -1, 0, 2, 2, 6)),
        ("horn_tip",  (-1, -2, 5, 2, 2, 5)),
    ])
    left_cheek_horn = part((4.5, -1.0, -1.5), (0.18, 0.42, 0.12), [
        ("horn_tip", (-1, -1, 0, 2, 2, 5)),
    ])
    right_cheek_horn = part((-4.5, -1.0, -1.5), (0.18, -0.42, -0.12), [
        ("horn_tip", (-1, -1, 0, 2, 2, 5)),
    ])

    jaw = part((0.0, 2.0, -3.0), (0.28, 0.0, 0.0), [
        ("jaw", (-3.5, 0, -11, 7, 3, 11)),
        ("tooth", (-3.0, -1.5, -10.5, 1, 2, 1)),
        ("tooth", (2.0, -1.5, -10.5, 1, 2, 1)),
    ])

    head = part((0.0, -2.5, -10.0), (0.18, 0.0, 0.0), [
        ("cranium", (-5, -5, -7, 10, 7, 8)),
        ("snout",   (-4, -3, -15, 8, 5, 8)),
        ("nostril", (-3.5, -4, -14.5, 2, 1, 2)),
        ("nostril", (1.5, -4, -14.5, 2, 1, 2)),
        ("brow_ridge", (-5.2, -5.2, -6.5, 2, 2, 4)),
        ("brow_ridge", (3.2, -5.2, -6.5, 2, 2, 4)),
    ], [jaw, left_horn, right_horn, left_cheek_horn, right_cheek_horn])

    neck = part((0.0, -2.0, -10.5), (-0.32, 0.0, 0.0), [
        ("neck", (-4.5, -4.5, -10, 9, 9, 11)),
        ("spike_large", (-1, -8, -4, 2, 4, 3)),
        ("spike_med",   (-1, -7, -8, 2, 3, 3)),
    ], [head])

    left_wing_tip = part((15.0, -1.0, -1.0), (0.0, -0.22, 0.35), [
        ("wing_strut_outer", (0, -1, -1, 16, 2, 2)),
        ("wing_mem_outer",   (0, 0, 1, 16, 1, 12)),
    ])
    left_wing = part((6.0, -5.0, -7.0), (0.25, -0.35, -0.68), [
        ("wing_strut_inner", (0, -2, -2, 15, 3, 3)),
        ("spike_small",      (13, -5, -2.5, 2, 3, 2)),
        ("wing_mem_inner",   (0, -1, 1, 15, 1, 13)),
    ], [left_wing_tip])

    right_wing_tip = part((-15.0, -1.0, -1.0), (0.0, 0.22, -0.35), [
        ("wing_strut_outer", (-16, -1, -1, 16, 2, 2)),
        ("wing_mem_outer",   (-16, 0, 1, 16, 1, 12)),
    ])
    right_wing = part((-6.0, -5.0, -7.0), (0.25, 0.35, 0.68), [
        ("wing_strut_inner", (-15, -2, -2, 15, 3, 3)),
        ("spike_small",      (-15, -5, -2.5, 2, 3, 2)),
        ("wing_mem_inner",   (-15, -1, 1, 15, 1, 13)),
    ], [right_wing_tip])

    tail3 = part((0.0, 0.0, 9.0), (0.22, 0.0, 0.0), [
        ("tail3", (-2, -1.5, 0, 4, 3, 9)),
        ("tail_fin", (-1, -4.5, 2, 2, 4, 6)),
    ])
    tail2 = part((0.0, 0.0, 9.0), (0.14, 0.0, 0.0), [
        ("tail2", (-3.5, -2.5, 0, 7, 5, 10)),
        ("spike_med",   (-1, -5.5, 1, 2, 3, 3)),
        ("spike_small", (-1, -5.0, 6, 2, 3, 2)),
    ], [tail3])
    tail1 = part((0.0, -1.0, 11.0), (-0.18, 0.0, 0.0), [
        ("tail1", (-4.5, -3.5, 0, 9, 7, 10)),
        ("spike_large", (-1, -7.0, 1, 2, 4, 3)),
        ("spike_med",   (-1, -6.0, 6, 2, 3, 3)),
    ], [tail2])

    body = part((0.0, 6.0, 0.0), (-0.06, 0.0, 0.0), [
        ("chest",       (-7, -6, -12, 14, 12, 12)),
        ("abdomen",     (-6, -5,   0, 12, 10, 12)),
        ("belly_core",  (-5,  4, -10, 10,  3, 18)),
        ("spike_large", (-1, -10, -10, 2, 4, 3)),
        ("spike_large", (-1,  -9,  -5, 2, 4, 3)),
        ("spike_med",   (-1,  -8,   0, 2, 3, 3)),
        ("spike_med",   (-1,  -8,   5, 2, 3, 3)),
    ], [neck, left_wing, right_wing, tail1])

    def make_leg(px, py, pz, upper_uv, splay):
        return part((px, py, pz), (0.0, 0.0, splay), [
            (upper_uv,    (-2.5, -2, -3, 5, 9, 6 if upper_uv == "upper_leg" else 7)),
            ("lower_leg", (-2.0,  6, -2.5, 4, 8, 5)),
            ("foot",      (-3.0, 13, -5.0, 6, 3, 7)),
            ("claw",      (-2.8, 14, -7.5, 1, 2, 3)),
            ("claw",      (-0.5, 14, -8.0, 1, 2, 3)),
            ("claw",      ( 1.8, 14, -7.5, 1, 2, 3)),
        ])

    return part((0, 0, 0), (0, 0, 0), [], [
        body,
        make_leg( 7.5, 8.0, -8.0, "upper_leg", -0.05),
        make_leg(-7.5, 8.0, -8.0, "upper_leg",  0.05),
        make_leg( 6.8, 8.0,  7.0, "back_thigh", -0.04),
        make_leg(-6.8, 8.0,  7.0, "back_thigh",  0.04),
    ])


def collect_quads(node, parent_m):
    tx, ty, tz = node["pos"]
    rx, ry, rz = node["rot"]
    m = mat_mul(parent_m, mat_trans(tx, ty, tz))
    m = mat_mul(m, mat_rz(rz))
    m = mat_mul(m, mat_ry(ry))
    m = mat_mul(m, mat_rx(rx))
    quads = []
    for uv_name, (x0, y0, z0, dx, dy, dz) in node["boxes"]:
        x1, y1, z1 = x0 + dx, y0 + dy, z0 + dz
        fr = face_rects(uv_name)
        faces = [
            ("front",  [(x0, y0, z0), (x1, y0, z0), (x1, y1, z0), (x0, y1, z0)], (0, 0, -1)),
            ("back",   [(x1, y0, z1), (x0, y0, z1), (x0, y1, z1), (x1, y1, z1)], (0, 0,  1)),
            ("left",   [(x1, y0, z0), (x1, y0, z1), (x1, y1, z1), (x1, y1, z0)], (1, 0,  0)),
            ("right",  [(x0, y0, z1), (x0, y0, z0), (x0, y1, z0), (x0, y1, z1)], (-1, 0, 0)),
            ("top",    [(x0, y0, z1), (x1, y0, z1), (x1, y0, z0), (x0, y0, z0)], (0, -1, 0)),
            ("bottom", [(x0, y1, z0), (x1, y1, z0), (x1, y1, z1), (x0, y1, z1)], (0,  1, 0)),
        ]
        for fname, verts, nrm in faces:
            wv = [xform(m, v) for v in verts]
            p0 = xform(m, (0, 0, 0))
            pn = xform(m, nrm)
            wn = (pn[0] - p0[0], pn[1] - p0[1], pn[2] - p0[2])
            quads.append((wv, wn, fr[fname]))
    for ch in node["children"]:
        quads.extend(collect_quads(ch, m))
    return quads


def render_preview(albedo, glow, out_path):
    quads = collect_quads(build_model_parts(), mat_trans(0, 0, 0))
    W, H = 640, 480
    img = Canvas(W, H, (24, 26, 34, 255))
    views = [
        (0,   0, 320, 240,  0.65, -0.35, 3.6, "Front-3/4"),
        (320, 0, 320, 240,  1.57, -0.15, 3.3, "Side"),
        (0, 240, 320, 240, -2.45, -0.38, 3.5, "Back-3/4"),
        (320, 240, 320, 240, 0.0, -0.18, 3.7, "Front"),
    ]
    light_dir = (0.45, -0.75, -0.48)
    for vx, vy, vw, vh, yaw, pitch, scale, _label in views:
        zbuf = [-1e9] * (vw * vh)
        vm = mat_mul(mat_rx(pitch), mat_ry(yaw))
        cx, cy = vw * 0.5, vh * 0.54
        for wv, wn, (ux, uy, uw, uh) in quads:
            pts = [xform(vm, p) for p in wv]
            # Screen space (MC Y is down, so screen Y = +y)
            spts = [(cx + p[0] * scale, cy + (p[1] - 4.0) * scale, -p[2]) for p in pts]
            # Normal shading
            l = max(0.32, min(1.0, 0.55 + 0.45 * (wn[0] * light_dir[0] + wn[1] * light_dir[1] + wn[2] * light_dir[2])))
            tris = [
                (spts[0], spts[1], spts[2], (0.0, 0.0), (1.0, 0.0), (1.0, 1.0)),
                (spts[0], spts[2], spts[3], (0.0, 0.0), (1.0, 1.0), (0.0, 1.0)),
            ]
            for p0, p1, p2, t0, t1, t2 in tris:
                minx = max(0, int(math.floor(min(p0[0], p1[0], p2[0]))))
                maxx = min(vw - 1, int(math.ceil(max(p0[0], p1[0], p2[0]))))
                miny = max(0, int(math.floor(min(p0[1], p1[1], p2[1]))))
                maxy = min(vh - 1, int(math.ceil(max(p0[1], p1[1], p2[1]))))
                denom = (p1[1] - p2[1]) * (p0[0] - p2[0]) + (p2[0] - p1[0]) * (p0[1] - p2[1])
                if abs(denom) < 1e-6:
                    continue
                for py in range(miny, maxy + 1):
                    for px in range(minx, maxx + 1):
                        w0 = ((p1[1] - p2[1]) * (px - p2[0]) + (p2[0] - p1[0]) * (py - p2[1])) / denom
                        w1 = ((p2[1] - p0[1]) * (px - p2[0]) + (p0[0] - p2[0]) * (py - p2[1])) / denom
                        w2 = 1.0 - w0 - w1
                        if w0 >= -1e-4 and w1 >= -1e-4 and w2 >= -1e-4:
                            z = w0 * p0[2] + w1 * p1[2] + w2 * p2[2]
                            zi = py * vw + px
                            if z > zbuf[zi]:
                                zbuf[zi] = z
                                tu = min(uw - 1, max(0, int((w0 * t0[0] + w1 * t1[0] + w2 * t2[0]) * uw)))
                                tv = min(uh - 1, max(0, int((w0 * t0[1] + w1 * t1[1] + w2 * t2[1]) * uh)))
                                bc = albedo.get(ux + tu, uy + tv)
                                gc = glow.get(ux + tu, uy + tv)
                                if bc[3] == 0:
                                    continue
                                r = min(255, int(bc[0] * l + gc[0] * 0.65))
                                g = min(255, int(bc[1] * l + gc[1] * 0.65))
                                b = min(255, int(bc[2] * l + gc[2] * 0.65))
                                img.set(vx + px, vy + py, (r, g, b, 255))
    img.save(out_path)
    print(f"Wrote 3D preview {out_path}")


if __name__ == "__main__":
    albedo, glow = build_entity_textures()
    build_trophy_sprite()
    build_spawn_egg_sprite()
    if "--preview" in sys.argv:
        idx = sys.argv.index("--preview")
        if idx + 1 < len(sys.argv):
            render_preview(albedo, glow, sys.argv[idx + 1])
