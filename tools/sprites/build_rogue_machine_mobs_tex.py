"""Generates calm, authentic Mojang Jappa-style entity textures, emissive glow maps, projectile sprite,
and 16x16 spawn eggs for Backlog Mobs — 4 Rogue Machines:
  1. Rust Crawler (64x64 + eyes)
  2. Vending Mimic (128x128 + window glow + interior red eyes)
  3. Roomba Swarm (64x64 + cyan/green LEDs)
  4. Drone Hornet (64x64 + red camera lens) + Hornet BB (16x16)
  5. 4 Spawn Eggs (16x16)

Every box UV matches the exact texOffs(u, v) and (w, h, d) in:
  - RustCrawlerModel.java
  - VendingMimicModel.java (128x128)
  - RoombaModel.java
  - DroneHornetModel.java

Zero random per-pixel static or harsh face borders; smooth Mojang Jappa material ramps
with cohesive clustered weathering patches and high contrast reserved for eyes, teeth,
snack display, hazard stripes, and LEDs.

Pure Python 3 stdlib (struct + zlib); zero external dependencies.
Usage: python tools/sprites/build_rogue_machine_mobs_tex.py [--preview OUT.png]
"""
import os
import struct
import sys
import zlib

ROOT = os.path.normpath(os.path.join(os.path.dirname(__file__), "..", ".."))
TEX_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures")
ENT_DIR = os.path.join(TEX_DIR, "entity", "machines")
ITEM_DIR = os.path.join(TEX_DIR, "item")

CLEAR = (0, 0, 0, 0)


def write_png(path, w, h, px):
    raw = b"".join(
        b"\x00" + b"".join(struct.pack("BBBB", *px[y * w + x]) for x in range(w))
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


def rgb(hex_code, a=255):
    return ((hex_code >> 16) & 255, (hex_code >> 8) & 255, hex_code & 255, a)


def shade(c, factor):
    return (
        max(0, min(255, int(round(c[0] * factor)))),
        max(0, min(255, int(round(c[1] * factor)))),
        max(0, min(255, int(round(c[2] * factor)))),
        c[3],
    )


def blend(c1, c2, t):
    return (
        int(round(c1[0] + (c2[0] - c1[0]) * t)),
        int(round(c1[1] + (c2[1] - c1[1]) * t)),
        int(round(c1[2] + (c2[2] - c1[2]) * t)),
        int(round(c1[3] + (c2[3] - c1[3]) * t)),
    )


class Canvas:
    def __init__(self, w, h, fill=CLEAR):
        self.w = w
        self.h = h
        self.px = [fill] * (w * h)
        self.claimed = []

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = c

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return CLEAR

    def claim_box(self, name, u, v, w, h, d):
        bw, bh = 2 * d + 2 * w, d + h
        x0, y0, x1, y1 = u, v, u + bw, v + bh
        assert 0 <= x0 and x1 <= self.w and 0 <= y0 and y1 <= self.h, (
            f"{name} out of bounds: {(x0, y0, x1, y1)} in {self.w}x{self.h}"
        )
        for oname, ox0, oy0, ox1, oy1 in self.claimed:
            if not (x1 <= ox0 or ox1 <= x0 or y1 <= oy0 or oy1 <= y0):
                raise AssertionError(
                    f"UV overlap: {name} {(x0, y0, x1, y1)} overlaps {oname} {(ox0, oy0, ox1, oy1)}"
                )
        self.claimed.append((name, x0, y0, x1, y1))

    def box_faces(self, u, v, w, h, d):
        return {
            "top": (u + d, v, w, d),
            "bottom": (u + d + w, v, w, d),
            "right": (u, v + d, d, h),
            "front": (u + d, v + d, w, h),
            "left": (u + d + w, v + d, d, h),
            "back": (u + 2 * d + w, v + d, w, h),
        }

    def paint_box(self, name, u, v, w, h, d, painter, claim=True):
        if claim:
            self.claim_box(name, u, v, w, h, d)
        faces = self.box_faces(u, v, w, h, d)
        for fname, (fx, fy, fw, fh) in faces.items():
            for ly in range(fh):
                for lx in range(fw):
                    c = painter(fname, lx, ly, fw, fh)
                    if c is not None:
                        self.set(fx + lx, fy + ly, c)

    def save(self, path):
        write_png(path, self.w, self.h, self.px)


def face_factor(fname):
    """Gentle Mojang-style directional face lighting (no harsh jumps)."""
    return {
        "top": 1.07,
        "front": 1.00,
        "left": 0.96,
        "right": 0.93,
        "back": 0.90,
        "bottom": 0.84,
    }[fname]


def calm_plate(light, mid, dark, top_ridge=True, bottom_shadow=True):
    """Smooth Mojang Jappa painted metal/surface: broad mid-tone with gentle vertical value shift.
    Zero random pixels, zero 1px dark picture-frame borders.
    """
    def paint(fname, lx, ly, fw, fh):
        if fname == "top":
            c = light if (ly == 0 and fh >= 4) else mid
        elif fname == "bottom":
            c = dark
        else:
            if top_ridge and ly == 0 and fh >= 3:
                c = light
            elif bottom_shadow and ly == fh - 1 and fh >= 4:
                c = dark
            elif fh >= 6 and ly == fh - 2:
                c = blend(mid, dark, 0.45)
            else:
                c = mid
        return shade(c, face_factor(fname))

    return paint


def in_patches(lx, ly, patches):
    """Returns True if (lx, ly) sits inside any (x0, y0, x1, y1) inclusive cohesive patch."""
    for x0, y0, x1, y1 in patches:
        if x0 <= lx <= x1 and y0 <= ly <= y1:
            return True
    return False


# ============================================================================================================
# 1. RUST CRAWLER (64x64)
# Calm oxidized-copper & warm-rust plates with cohesive corner patches, clean brass gears, amber eye.
# ============================================================================================================
def build_rust_crawler():
    c = Canvas(64, 64)
    e = Canvas(64, 64)

    # Tight, calm 3-value ramps (~12-16 RGB steps)
    cop_lt = rgb(0x6BA992)
    cop_md = rgb(0x5B9781)
    cop_dk = rgb(0x4B826E)

    rust_lt = rgb(0xB46B43)
    rust_md = rgb(0x9E5A36)
    rust_dk = rgb(0x84492A)

    iron_lt = rgb(0x5A5E66)
    iron_md = rgb(0x484B52)
    iron_dk = rgb(0x373A40)

    brass_lt = rgb(0xE6BA56)
    brass_md = rgb(0xD4A23F)
    brass_dk = rgb(0xB4842B)

    amber_core = rgb(0xFFF3A1)
    amber_mid = rgb(0xFFAE2B)
    amber_rim = rgb(0xD96514)

    # Thorax (0, 0) 6x4x5 — calm warm rust iron with one cohesive verdigris corner patch
    def paint_thorax(fname, lx, ly, fw, fh):
        if fname == "top" and in_patches(lx, ly, [(0, 0, 1, 1), (4, 3, 5, 4)]):
            return shade(cop_md, face_factor(fname))
        if fname in ("left", "right") and in_patches(lx, ly, [(0, 0, 1, 1)]):
            return shade(cop_md, face_factor(fname))
        return calm_plate(rust_lt, rust_md, rust_dk)(fname, lx, ly, fw, fh)

    c.paint_box("thorax", 0, 0, 6, 4, 5, paint_thorax)

    # Head (24, 0) 6x5x6 — calm oxidized verdigris copper plating + subtle corner rust patch + clean dark eye socket
    def paint_head(fname, lx, ly, fw, fh):
        if fname == "front" and 1 <= lx <= 4 and 1 <= ly <= 3:
            return iron_dk if (lx in (1, 4) or ly in (1, 3)) else rgb(0x231F20)
        if fname == "top" and in_patches(lx, ly, [(4, 0, 5, 1)]):
            return shade(rust_md, face_factor(fname))
        if fname == "left" and in_patches(lx, ly, [(0, 3, 1, 4)]):
            return shade(rust_md, face_factor(fname))
        if fname == "right" and in_patches(lx, ly, [(4, 3, 5, 4)]):
            return shade(rust_md, face_factor(fname))
        return calm_plate(cop_lt, cop_md, cop_dk)(fname, lx, ly, fw, fh)

    c.paint_box("head", 24, 0, 6, 5, 6, paint_head)

    # Optic eye (50, 0) 3x3x1 — crisp glowing amber lens
    def paint_eye(fname, lx, ly, fw, fh):
        if fname == "front":
            if lx == 1 and ly == 1:
                return amber_core
            return amber_mid if (lx == 1 or ly == 1) else amber_rim
        return shade(iron_md, face_factor(fname))

    c.paint_box("eye", 50, 0, 3, 3, 1, paint_eye)
    e.paint_box("eye_glow", 50, 0, 3, 3, 1, lambda f, lx, ly, fw, fh: paint_eye(f, lx, ly, fw, fh) if f == "front" else None, claim=False)

    # Mandibles (50, 5) 2x2x3 — smooth iron claws with subtle rust tip
    def paint_mandible(fname, lx, ly, fw, fh):
        if fname == "front":
            return shade(rust_md, face_factor(fname))
        return calm_plate(iron_lt, iron_md, iron_dk)(fname, lx, ly, fw, fh)

    c.paint_box("mandible", 50, 5, 2, 2, 3, paint_mandible)

    # Abdomen cage (0, 12) 9x7x9 — calm copper housing with recessed dark gear bay on top & sides
    def paint_abdomen(fname, lx, ly, fw, fh):
        if fname in ("top", "right", "left"):
            # Clean 1px copper rim around recessed gear bay
            if lx == 0 or ly == 0 or lx == fw - 1 or ly == fh - 1:
                if (fname == "top" and in_patches(lx, ly, [(0, 0, 2, 0), (0, 0, 0, 1)])) or (
                    fname in ("left", "right") and ly == fh - 1 and lx <= 2
                ):
                    return shade(rust_md, face_factor(fname))
                col = cop_lt if ly == 0 else (cop_dk if ly == fh - 1 else cop_md)
                return shade(col, face_factor(fname))
            # Smooth recessed dark gear chamber + clean central brass hub glint
            cx, cy = (fw - 1) / 2.0, (fh - 1) / 2.0
            if abs(lx - cx) <= 1.1 and abs(ly - cy) <= 1.1:
                return shade(brass_dk, 0.85)
            return rgb(0x2B2625) if ly <= fh // 2 else rgb(0x231F1E)
        # Front, back, bottom: calm copper plate with 1 cohesive bottom rust patch
        if fname == "back" and in_patches(lx, ly, [(1, 4, 3, 5), (6, 1, 7, 2)]):
            return shade(rust_md, face_factor(fname))
        return calm_plate(cop_lt, cop_md, cop_dk)(fname, lx, ly, fw, fh)

    c.paint_box("abdomen", 0, 12, 9, 7, 9, paint_abdomen)

    # Exposed brass gears — smooth brushed brass (zero noise)
    gear_paint = calm_plate(brass_lt, brass_md, brass_dk)
    c.paint_box("top_gear_a", 38, 12, 6, 1, 2, gear_paint)
    c.paint_box("top_gear_b", 38, 16, 2, 1, 6, gear_paint)
    c.paint_box("top_gear_pin", 55, 12, 2, 1, 2, calm_plate(iron_lt, iron_md, iron_dk))
    c.paint_box("side_gear_a", 38, 24, 1, 5, 2, gear_paint)
    c.paint_box("side_gear_b", 46, 24, 1, 2, 5, gear_paint)

    # Jointed legs — calm copper shafts with dark iron joint caps and clean rust collar
    def paint_femur(fname, lx, ly, fw, fh):
        if fname in ("front", "back", "top", "bottom") and lx in (0, fw - 1):
            return shade(iron_md, face_factor(fname))
        if fname in ("front", "back", "top") and lx == 2:
            return shade(rust_md, face_factor(fname))
        return calm_plate(cop_lt, cop_md, cop_dk)(fname, lx, ly, fw, fh)

    def paint_tibia(fname, lx, ly, fw, fh):
        if fname not in ("top", "bottom"):
            if ly == 0 or ly == fh - 1:
                return shade(iron_dk, face_factor(fname))
            if ly in (2, 3):
                return shade(rust_md, face_factor(fname))
        return calm_plate(cop_lt, cop_md, cop_dk)(fname, lx, ly, fw, fh)

    c.paint_box("femur", 0, 30, 6, 2, 2, paint_femur)
    c.paint_box("tibia", 18, 30, 2, 7, 2, paint_tibia)

    c.save(os.path.join(ENT_DIR, "rust_crawler.png"))
    e.save(os.path.join(ENT_DIR, "rust_crawler_eyes.png"))
    return c, e


# ============================================================================================================
# 2. VENDING MIMIC (128x128 square!)
# Clean retro pastel-teal & cream housing, broad smooth panels with 1-2 cohesive bottom rust smudges,
# crisp bright glass snack display & coins, clean white jagged metal teeth, dark maw with red eyes.
# ============================================================================================================
def build_vending_mimic():
    c = Canvas(128, 128)
    w_glow = Canvas(128, 128)
    e_glow = Canvas(128, 128)

    # Calm retro pastel-teal metal ramp (~12-16 RGB steps)
    teal_lt = rgb(0x63A39C)
    teal_md = rgb(0x52918A)
    teal_dk = rgb(0x427B75)
    teal_base = rgb(0x34645F)

    # Clean cream bezel ramp
    cream_lt = rgb(0xF2ECDA)
    cream_md = rgb(0xE6DFC7)
    cream_dk = rgb(0xD2CAAE)

    # Subtle cohesive rust smudge colors (soft, never loud confetti)
    rust_md = rgb(0x965B3D)
    rust_dk = rgb(0x7B4830)

    # Smooth pipe metal ramp
    pipe_lt = rgb(0xA4ACB4)
    pipe_md = rgb(0x889098)
    pipe_dk = rgb(0x6C737B)

    dark_cav = rgb(0x181016)
    dark_cav_hi = rgb(0x231720)
    dark_chute = rgb(0x22262B)
    tooth_lt = rgb(0xF2F4F6)
    tooth_dk = rgb(0xBCC4CE)
    gum_dk = rgb(0x5C2228)
    red_core = rgb(0xFF2B2B)
    red_bright = rgb(0xFF9080)
    glass_bg = rgb(0xBCE8EE)
    glass_lt = rgb(0xE4F9FC)

    # Lower chassis (0, 0) 14x10x12 — broad calm pastel-teal metal + subtle bottom kickplate + 1-2 cohesive corner smudges
    def paint_lower(fname, lx, ly, fw, fh):
        if fname == "top":
            return shade(teal_lt, face_factor(fname))
        if fname == "bottom":
            return shade(teal_base, face_factor(fname))
        # Subtle recessed kickplate along very bottom row
        if ly == fh - 1:
            return shade(teal_base, face_factor(fname))
        # Cohesive, subtle bottom-corner weathering patches (only 1-2 small smudges, never scattered!)
        if fname == "front" and in_patches(lx, ly, [(1, 7, 2, 8)]):
            return shade(rust_md if ly == 7 else rust_dk, face_factor(fname))
        if fname == "left" and in_patches(lx, ly, [(8, 7, 10, 8)]):
            return shade(rust_md if ly == 7 else rust_dk, face_factor(fname))
        if fname == "right" and in_patches(lx, ly, [(2, 7, 3, 8)]):
            return shade(rust_md if ly == 7 else rust_dk, face_factor(fname))
        if fname == "back" and in_patches(lx, ly, [(9, 6, 11, 8)]):
            return shade(rust_md if ly == 6 else rust_dk, face_factor(fname))
        # Gentle vertical gradient across broad calm panel
        if ly == 0:
            col = teal_lt
        elif ly >= fh - 3:
            col = teal_dk
        else:
            col = teal_md
        return shade(col, face_factor(fname))

    c.paint_box("lower_chassis", 0, 0, 14, 10, 12, paint_lower)

    # Dispense chute trim (0, 24) 10x4x1
    def paint_chute(fname, lx, ly, fw, fh):
        if fname == "front":
            if lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1:
                return pipe_dk
            return rgb(0x3B4149) if ly == 1 else dark_chute
        return calm_plate(pipe_lt, pipe_md, pipe_dk)(fname, lx, ly, fw, fh)

    c.paint_box("chute", 0, 24, 10, 4, 1, paint_chute)

    # Jagged lower teeth (0, 32) 12x2x10 — clean alternating white metal fangs with transparent cutouts
    def paint_lower_teeth(fname, lx, ly, fw, fh):
        if fname in ("top", "bottom"):
            return CLEAR
        if ly == 1:
            return tooth_dk if lx % 2 == 0 else gum_dk
        return tooth_lt if lx % 2 == 0 else CLEAR

    c.paint_box("lower_teeth", 0, 32, 12, 2, 10, paint_lower_teeth)

    # Jagged upper teeth (0, 46) 12x2x10 — teeth point down
    def paint_upper_teeth(fname, lx, ly, fw, fh):
        if fname in ("top", "bottom"):
            return CLEAR
        if ly == 0:
            return tooth_dk if lx % 2 == 1 else gum_dk
        return tooth_lt if lx % 2 == 1 else CLEAR

    c.paint_box("upper_teeth", 0, 46, 12, 2, 10, paint_upper_teeth)

    # Mouth interior (46, 32) 10x6x8 — smooth pitch-dark maw with two crisp glowing crimson eyes on front
    def paint_mouth(fname, lx, ly, fw, fh):
        if fname == "front":
            if (lx in (2, 3) or lx in (6, 7)) and ly in (2, 3):
                if (lx == 3 and ly == 3) or (lx == 6 and ly == 3):
                    return red_bright
                return red_core
            return dark_cav_hi if ly == 0 else dark_cav
        return dark_cav

    def paint_mouth_glow(fname, lx, ly, fw, fh):
        if fname == "front" and (lx in (2, 3) or lx in (6, 7)) and ly in (2, 3):
            return red_bright if ((lx == 3 and ly == 3) or (lx == 6 and ly == 3)) else red_core
        return None

    c.paint_box("mouth_interior", 46, 32, 10, 6, 8, paint_mouth)
    e_glow.paint_box("mouth_eyes", 46, 32, 10, 6, 8, paint_mouth_glow, claim=False)

    # Upper chassis (54, 0) 14x14x12 — broad smooth retro pastel-teal housing with clean subtle trim
    def paint_upper(fname, lx, ly, fw, fh):
        if fname == "top":
            # Subtle cream roof edge trim along very front of top face
            if ly == fh - 1 and 1 <= lx <= fw - 2:
                return cream_md
            return shade(teal_lt, face_factor(fname))
        if fname == "bottom":
            return shade(teal_base, face_factor(fname))
        # Subtle cream header stripe along top row of sides/front for retro arcade-vending charm
        if ly == 1 and fname in ("left", "right"):
            return shade(cream_md, face_factor(fname))
        # One subtle cohesive smudge near lower rear corner of sides & back
        if fname == "left" and in_patches(lx, ly, [(8, 11, 10, 12)]):
            return shade(rust_md if ly == 11 else rust_dk, face_factor(fname))
        if fname == "right" and in_patches(lx, ly, [(1, 11, 3, 12)]):
            return shade(rust_md if ly == 11 else rust_dk, face_factor(fname))
        if fname == "back" and in_patches(lx, ly, [(3, 10, 5, 11)]):
            return shade(rust_md, face_factor(fname))
        if ly == 0:
            col = teal_lt
        elif ly >= fh - 2:
            col = teal_dk
        else:
            col = teal_md
        return shade(col, face_factor(fname))

    c.paint_box("upper_chassis", 54, 0, 14, 14, 12, paint_upper)

    # Front bezel (84, 28) 12x12x1 — smooth cream bezel, bright glass snack window, coin slot & keypad
    snack_colors = {
        (2, 2): rgb(0xE3483B), (2, 3): rgb(0xC23228),  # red soda can
        (4, 2): rgb(0x3B8AE3), (4, 3): rgb(0x2866B8),  # blue soda can
        (6, 2): rgb(0x4CC266), (6, 3): rgb(0x319448),  # green tea bottle
        (2, 5): rgb(0xF0BA38), (2, 6): rgb(0xC98F22),  # gold chips bag
        (4, 5): rgb(0xD958B0), (4, 6): rgb(0xA63B84),  # pink candy bar
        (6, 5): rgb(0xF07B32), (6, 6): rgb(0xC4591A),  # orange snack
        (2, 8): rgb(0x6CE0D4), (2, 9): rgb(0x45B2A8),  # fizz charge
        (4, 8): rgb(0xE8D258), (4, 9): rgb(0xB89F35),  # cookie pack
        (6, 8): rgb(0xE3483B), (6, 9): rgb(0xB82E25),  # berry juice
    }

    def paint_bezel(fname, lx, ly, fw, fh):
        if fname != "front":
            return shade(cream_dk, face_factor(fname))
        if ly == 0:
            return cream_lt
        if ly == fh - 1 or lx == fw - 1:
            return cream_dk
        # Glass snack display window (lx 1..7, ly 1..10)
        if 1 <= lx <= 7 and 1 <= ly <= 10:
            if ly in (4, 7, 10):
                return rgb(0x648089)  # clean metal shelves
            if (lx, ly) in snack_colors:
                return snack_colors[(lx, ly)]
            if lx + ly in (3, 4):
                return glass_lt
            return glass_bg
        # Coin slot & keypad panel on right (lx 9..10)
        if lx in (9, 10):
            if ly in (2, 3):
                return rgb(0x2D3238)  # coin slot
            if ly in (5, 6, 7):
                return rgb(0x4AD47A) if (lx == 9 and ly == 6) else rgb(0x4A525C)  # keypad & emerald push button
            if ly == 9:
                return rgb(0x3B4047)  # coin return
        return cream_md

    def paint_window_glow(fname, lx, ly, fw, fh):
        if fname == "front" and 1 <= lx <= 7 and 1 <= ly <= 10:
            if ly in (4, 7, 10):
                return rgb(0x48626B)
            if (lx, ly) in snack_colors:
                return snack_colors[(lx, ly)]
            return rgb(0x8CD5DE)
        return None

    c.paint_box("bezel", 84, 28, 12, 12, 1, paint_bezel)
    w_glow.paint_box("bezel_glow", 84, 28, 12, 12, 1, paint_window_glow, claim=False)

    # Stubby pipe legs & feet — smooth brushed metal, zero dots
    pipe_paint = calm_plate(pipe_lt, pipe_md, pipe_dk)
    c.paint_box("pipe_horiz", 108, 0, 3, 2, 2, pipe_paint)
    c.paint_box("pipe_vert", 108, 6, 2, 6, 2, pipe_paint)
    c.paint_box("foot", 108, 16, 4, 2, 5, calm_plate(pipe_md, pipe_dk, rgb(0x4E545B)))

    c.save(os.path.join(ENT_DIR, "vending_mimic.png"))
    w_glow.save(os.path.join(ENT_DIR, "vending_mimic_window.png"))
    e_glow.save(os.path.join(ENT_DIR, "vending_mimic_eyes.png"))
    return c, w_glow


# ============================================================================================================
# 3. ROOMBA SWARM (64x64)
# Smooth matte charcoal disc with crisp yellow/black hazard stripes & bright cyan/green LEDs.
# ============================================================================================================
def build_roomba():
    c = Canvas(64, 64)
    e = Canvas(64, 64)

    char_lt = rgb(0x525862)
    char_md = rgb(0x424750)
    char_dk = rgb(0x33373F)
    hazard_y = rgb(0xF2C230)
    hazard_dk = rgb(0xC2951D)
    hazard_blk = rgb(0x23262C)
    led_cyan = rgb(0x4DF5FF)
    led_green = rgb(0x4BFF78)
    brush_c = rgb(0x6C7480)

    # Main charcoal chassis (0, 0) 10x3x10 — smooth matte charcoal disc
    def paint_core(fname, lx, ly, fw, fh):
        if fname == "top":
            # Subtle molded inner ring on top deck
            if lx in (1, fw - 2) and 1 <= ly <= fh - 2:
                return char_dk
            if ly in (1, fh - 2) and 1 <= lx <= fw - 2:
                return char_dk
            return char_lt if (lx == 0 or ly == 0) else char_md
        return calm_plate(char_lt, char_md, char_dk)(fname, lx, ly, fw, fh)

    c.paint_box("roomba_core", 0, 0, 10, 3, 10, paint_core)

    # Hazard bumpers — crisp 2px-band diagonal yellow/black hazard stripes + glowing cyan front sensors
    def paint_bumper(fname, lx, ly, fw, fh):
        if fname in ("top", "bottom"):
            return shade(char_dk if fname == "bottom" else char_md, face_factor(fname))
        if fname == "front" and ly == 0 and lx in (2, fw - 3):
            return led_cyan
        if ((lx + ly) // 2) % 2 == 0:
            return shade(hazard_y, face_factor(fname))
        return shade(hazard_blk, face_factor(fname))

    def paint_bumper_glow(fname, lx, ly, fw, fh):
        if fname == "front" and ly == 0 and lx in (2, fw - 3):
            return led_cyan
        return None

    c.paint_box("bumper_fb", 0, 15, 8, 2, 12, paint_bumper)
    e.paint_box("bumper_fb_glow", 0, 15, 8, 2, 12, paint_bumper_glow, claim=False)
    c.paint_box("bumper_lr", 0, 31, 12, 2, 8, paint_bumper)

    # Inset top lid (0, 43) 8x1x8 — smooth charcoal deck + crisp green & cyan status LEDs
    def paint_lid(fname, lx, ly, fw, fh):
        if fname == "top":
            if lx == 0 or ly == 0:
                return char_lt
            if lx == fw - 1 or ly == fh - 1:
                return char_dk
            if lx == 2 and ly in (3, 4):
                return led_green
            if lx == 5 and ly in (3, 4):
                return led_cyan
            if lx in (1, 6) and ly in (1, 6):
                return blend(char_md, led_cyan, 0.50)
            return char_md
        return shade(char_dk, face_factor(fname))

    def paint_lid_glow(fname, lx, ly, fw, fh):
        if fname == "top":
            if lx == 2 and ly in (3, 4):
                return led_green
            if lx == 5 and ly in (3, 4):
                return led_cyan
            if lx in (1, 6) and ly in (1, 6):
                return shade(led_cyan, 0.72)
        return None

    c.paint_box("lid", 0, 43, 8, 1, 8, paint_lid)
    e.paint_box("lid_glow", 0, 43, 8, 1, 8, paint_lid_glow, claim=False)

    # Bottom sweeper brushes
    c.paint_box("brush_a", 44, 0, 4, 1, 1, lambda f, lx, ly, fw, fh: hazard_dk if lx in (0, fw - 1) else brush_c)
    c.paint_box("brush_b", 44, 4, 1, 1, 4, lambda f, lx, ly, fw, fh: hazard_dk if ly in (0, fh - 1) else brush_c)

    c.save(os.path.join(ENT_DIR, "roomba.png"))
    e.save(os.path.join(ENT_DIR, "roomba_eyes.png"))
    return c, e


# ============================================================================================================
# 4. DRONE HORNET (64x64) + HORNET BB (16x16)
# Clean Minecraft-Bee-like crisp yellow & black stripes with smooth grey rotor arms & red camera eye.
# ============================================================================================================
def build_drone_hornet():
    c = Canvas(64, 64)
    e = Canvas(64, 64)

    yel_lt = rgb(0xFAD046)
    yel_md = rgb(0xEDC02D)
    yel_dk = rgb(0xD6A61F)

    blk_lt = rgb(0x3A3E46)
    blk_md = rgb(0x2B2E35)
    blk_dk = rgb(0x1F2228)

    arm_lt = rgb(0x6D7480)
    arm_md = rgb(0x585E69)
    arm_dk = rgb(0x434852)

    brass_lt = rgb(0xE2B552)
    brass_md = rgb(0xCCA03A)
    brass_dk = rgb(0xA97F28)

    rotor_blade = rgb(0xDCE4EC, 225)
    rotor_tip = rgb(0xF4F8FC, 240)
    rotor_hub = rgb(0x4E545E)
    red_lens = rgb(0xFF2828)
    red_glint = rgb(0xFFA898)

    # Minecraft-Bee-style clean crisp yellow & black stripes (zero noise, zero black face boxes)
    def paint_striped(fname, lx, ly, fw, fh):
        stripe_coord = lx if fname in ("left", "right") else (ly if fname in ("top", "bottom") else 0)
        is_black = (stripe_coord // 2) % 2 == 1 if fname in ("left", "right", "top", "bottom") else False
        if is_black:
            lt, md, dk = blk_lt, blk_md, blk_dk
        else:
            lt, md, dk = yel_lt, yel_md, yel_dk
        if fname == "top":
            col = lt
        elif fname == "bottom":
            col = dk
        else:
            col = lt if ly == 0 else (dk if ly == fh - 1 else md)
        return shade(col, face_factor(fname))

    c.paint_box("thorax", 0, 0, 6, 5, 9, paint_striped)
    c.paint_box("abdomen", 0, 16, 4, 4, 6, paint_striped)
    c.paint_box("stinger", 22, 16, 2, 2, 2, calm_plate(blk_lt, blk_md, blk_dk))

    # Yellow head (32, 0) 5x5x5 with clean dark visor recess on front
    def paint_head(fname, lx, ly, fw, fh):
        if fname == "front" and 1 <= lx <= 3 and 1 <= ly <= 3:
            return blk_dk
        return calm_plate(yel_lt, yel_md, yel_dk)(fname, lx, ly, fw, fh)

    c.paint_box("head", 32, 0, 5, 5, 5, paint_head)

    # Glowing red camera lens (54, 0) 3x3x1
    def paint_lens(fname, lx, ly, fw, fh):
        if fname == "front":
            if lx == 1 and ly == 1:
                return red_glint
            return red_lens
        return shade(blk_md, face_factor(fname))

    c.paint_box("camera_lens", 54, 0, 3, 3, 1, paint_lens)
    e.paint_box("camera_lens_glow", 54, 0, 3, 3, 1, lambda f, lx, ly, fw, fh: paint_lens(f, lx, ly, fw, fh) if f == "front" else None, claim=False)

    # Antennae (54, 6) 1x3x1
    c.paint_box("antenna", 54, 6, 1, 3, 1, calm_plate(blk_lt, blk_md, blk_dk))

    # Underslung brass BB blaster (32, 12) 2x2x6
    def paint_blaster(fname, lx, ly, fw, fh):
        if fname == "front":
            return blk_dk
        if fname in ("left", "right") and lx < 2:
            return shade(brass_lt, face_factor(fname))
        return calm_plate(brass_lt, brass_md, brass_dk)(fname, lx, ly, fw, fh)

    c.paint_box("blaster", 32, 12, 2, 2, 6, paint_blaster)

    # Smooth grey tucked mechanical legs & outrigger rotor arms + clean brass hubs
    c.paint_box("mini_leg", 50, 12, 1, 3, 1, calm_plate(arm_lt, arm_md, arm_dk))
    c.paint_box("arm_boom", 0, 28, 7, 1, 1, calm_plate(arm_lt, arm_md, arm_dk))
    c.paint_box("rotor_hub", 18, 28, 2, 2, 2, calm_plate(brass_lt, brass_md, brass_dk))

    # Crisp propeller blades (0, 34) 7x1x1 and (0, 38) 1x1x7
    def paint_blade(fname, lx, ly, fw, fh):
        edge = (lx in (0, fw - 1) if fw >= fh else ly in (0, fh - 1))
        center = (lx == fw // 2 and ly == fh // 2)
        if center:
            return rotor_hub
        return rotor_tip if edge else rotor_blade

    c.paint_box("blade_a", 0, 34, 7, 1, 1, paint_blade)
    c.paint_box("blade_b", 0, 38, 1, 1, 7, paint_blade)

    c.save(os.path.join(ENT_DIR, "drone_hornet.png"))
    e.save(os.path.join(ENT_DIR, "drone_hornet_eyes.png"))

    # Hornet BB projectile sprite (16x16 gleaming brass pellet)
    bb = Canvas(16, 16)
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            dist = ((x - cx) ** 2 + (y - cy) ** 2) ** 0.5
            if dist <= 5.2:
                if dist >= 4.2:
                    bb.set(x, y, rgb(0x6E4712))
                elif x < 7 and y < 7 and dist <= 2.6:
                    bb.set(x, y, rgb(0xFFF6C2))
                elif dist <= 3.0:
                    bb.set(x, y, rgb(0xF5C84C))
                else:
                    bb.set(x, y, rgb(0xC98D26))
    bb.save(os.path.join(ENT_DIR, "hornet_bb.png"))
    return c, e


# ============================================================================================================
# 5. SPAWN EGGS (16x16 Mojang Jappa pixel art — deterministic, zero randomness)
# ============================================================================================================
EGG_MASK = [
    "................",
    "......oooo......",
    ".....o....o.....",
    "....o......o....",
    "...o........o...",
    "...o........o...",
    "..o..........o..",
    "..o..........o..",
    "..o..........o..",
    "..o..........o..",
    "..o..........o..",
    "..o..........o..",
    "...o........o...",
    "....o......o....",
    ".....oooooo.....",
    "................",
]


def paint_spawn_egg(filename, base_hex, spot_hex, eye_hex):
    c = Canvas(16, 16)
    base = rgb(base_hex)
    base_lt = shade(base, 1.18)
    base_dk = shade(base, 0.78)
    outline = shade(base, 0.44)
    spot = rgb(spot_hex)
    spot_dk = shade(spot, 0.80)
    eye = rgb(eye_hex)

    for y in range(16):
        row = EGG_MASK[y]
        xs = [x for x, ch in enumerate(row) if ch == "o"]
        if not xs:
            continue
        x0, x1 = xs[0], xs[-1]
        for x in range(x0, x1 + 1):
            if row[x] == "o":
                c.set(x, y, outline)
            else:
                nx = (x - 7.5) / 5.5
                ny = (y - 7.5) / 6.5
                lit = -0.55 * nx - 0.65 * ny
                if lit > 0.35:
                    col = base_lt
                elif lit < -0.25:
                    col = base_dk
                else:
                    col = base
                c.set(x, y, col)

    spots = [(5, 5), (10, 6), (6, 10), (11, 10), (8, 12), (4, 8)]
    for sx, sy in spots:
        if c.get(sx, sy)[3] > 0 and c.get(sx, sy) != outline:
            c.set(sx, sy, spot if sy < 10 else spot_dk)
            if c.get(sx + 1, sy)[3] > 0 and c.get(sx + 1, sy) != outline:
                c.set(sx + 1, sy, spot_dk)

    c.set(6, 7, eye)
    c.set(9, 7, eye)

    c.save(os.path.join(ITEM_DIR, filename))
    return c


def build_preview(canvases, out_path):
    scale = 4
    pad = 8
    total_w = sum(cv.w * scale + pad for cv in canvases) + pad
    total_h = max(cv.h * scale for cv in canvases) + 2 * pad
    out = Canvas(total_w, total_h, rgb(0x1E2229))
    ox = pad
    for cv in canvases:
        for y in range(cv.h):
            for x in range(cv.w):
                col = cv.get(x, y)
                if col[3] == 0:
                    col = rgb(0x2A303A) if (x + y) % 2 == 0 else rgb(0x232830)
                for sy in range(scale):
                    for sx in range(scale):
                        out.set(ox + x * scale + sx, pad + y * scale + sy, col)
        ox += cv.w * scale + pad
    out.save(out_path)


def main():
    c1, _ = build_rust_crawler()
    c2, _ = build_vending_mimic()
    c3, _ = build_roomba()
    c4, _ = build_drone_hornet()

    e1 = paint_spawn_egg("rust_crawler_spawn_egg.png", 0x5B9781, 0x9E5A36, 0xFFAE2B)
    e2 = paint_spawn_egg("vending_mimic_spawn_egg.png", 0x52918A, 0xE6DFC7, 0xFF2B2B)
    e3 = paint_spawn_egg("roomba_spawn_egg.png", 0x424750, 0xF2C230, 0x4DF5FF)
    e4 = paint_spawn_egg("drone_hornet_spawn_egg.png", 0xEDC02D, 0x2B2E35, 0xFF2828)

    print("Generated all 4 calm Mojang Jappa Rogue Machine entity textures (Vending Mimic 128x128), glow layers, Hornet BB sprite, and 4 spawn eggs!")

    if "--preview" in sys.argv:
        idx = sys.argv.index("--preview")
        if idx + 1 < len(sys.argv):
            build_preview([c1, c2, c3, c4, e1, e2, e3, e4], sys.argv[idx + 1])
            print("Saved preview sheet to", sys.argv[idx + 1])


if __name__ == "__main__":
    main()
