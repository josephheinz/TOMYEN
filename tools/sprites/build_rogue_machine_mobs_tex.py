"""Generates Mojang Jappa-style entity textures, emissive glow maps, projectile sprite, and 16x16 spawn eggs
for Backlog Mobs — 4 Rogue Machines:
  1. Rust Crawler (64x64 + eyes)
  2. Vending Mimic (128x64 + window glow + interior red eyes)
  3. Roomba Swarm (64x64 + cyan/green LEDs)
  4. Drone Hornet (64x64 + red camera lens) + Hornet BB (16x16)
  5. 4 Spawn Eggs (16x16)

Every box UV matches the exact texOffs(u, v) and (w, h, d) in:
  - RustCrawlerModel.java
  - VendingMimicModel.java
  - RoombaModel.java
  - DroneHornetModel.java

Pure Python 3 stdlib (struct + zlib); zero external dependencies.
Usage: python tools/sprites/build_rogue_machine_mobs_tex.py [--preview OUT.png]
"""
import os
import random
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

    def rect(self, x, y, w, h, c):
        for dy in range(h):
            for dx in range(w):
                self.set(x + dx, y + dy, c)

    def claim_box(self, name, u, v, w, h, d):
        bw, bh = 2 * d + 2 * w, d + h
        x0, y0, x1, y1 = u, v, u + bw, v + bh
        assert 0 <= x0 and x1 <= self.w and 0 <= y0 and y1 <= self.h, f"{name} out of bounds: {(x0, y0, x1, y1)} in {self.w}x{self.h}"
        for oname, ox0, oy0, ox1, oy1 in self.claimed:
            if not (x1 <= ox0 or ox1 <= x0 or y1 <= oy0 or oy1 <= y0):
                raise AssertionError(f"UV overlap: {name} {(x0, y0, x1, y1)} overlaps {oname} {(ox0, oy0, ox1, oy1)}")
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
    return {
        "top": 1.12,
        "front": 1.00,
        "right": 0.90,
        "left": 0.94,
        "back": 0.85,
        "bottom": 0.72,
    }[fname]


def jappa_metal(base, dark, light, rng, patinas=None, patina_chance=0.0):
    def paint(fname, lx, ly, fw, fh):
        border = (lx == 0 or ly == 0 or lx == fw - 1 or ly == fh - 1)
        corner = (lx in (0, fw - 1) and ly in (0, fh - 1))
        if corner and fw >= 3 and fh >= 3:
            c = shade(dark, 0.82)
        elif border and (fw >= 3 and fh >= 3):
            c = light if (ly == 0 or lx == 0) else dark
        else:
            c = base
            if patinas and rng.random() < patina_chance:
                c = rng.choice(patinas)
            elif rng.random() < 0.16:
                c = blend(base, dark, 0.35)
            elif rng.random() < 0.12:
                c = blend(base, light, 0.30)
        return shade(c, face_factor(fname))

    return paint


# ============================================================================================================
# 1. RUST CRAWLER (64x64)
# ============================================================================================================
def build_rust_crawler():
    rng = random.Random(101)
    c = Canvas(64, 64)
    e = Canvas(64, 64)

    copper_ox = rgb(0x5B9B82)
    copper_ox_lt = rgb(0x76B79E)
    copper_ox_dk = rgb(0x3B6E5B)
    rust_mid = rgb(0x9E5532)
    rust_dk = rgb(0x6D371F)
    rust_lt = rgb(0xC27345)
    iron_dk = rgb(0x3C3E42)
    brass = rgb(0xD9A441)
    brass_lt = rgb(0xF4CC69)
    brass_dk = rgb(0x8C5F1B)
    amber_core = rgb(0xFFF3A1)
    amber_mid = rgb(0xFFAE2B)
    amber_rim = rgb(0xD96514)

    # Thorax (0, 0) 6x4x5 — heavily rusted iron with oxidized copper streaks
    c.paint_box("thorax", 0, 0, 6, 4, 5, jappa_metal(rust_mid, rust_dk, rust_lt, rng, [copper_ox, copper_ox_dk, iron_dk], 0.32))

    # Head (24, 0) 6x5x6 — oxidized verdigris copper plating with rust rivets
    def paint_head(fname, lx, ly, fw, fh):
        if fname == "front" and 1 <= lx <= 4 and 1 <= ly <= 3:
            # Dark socket frame around glowing optic eye
            return iron_dk if (lx in (1, 4) or ly in (1, 3)) else rgb(0x252020)
        return jappa_metal(copper_ox, copper_ox_dk, copper_ox_lt, rng, [rust_mid, rust_dk], 0.25)(fname, lx, ly, fw, fh)

    c.paint_box("head", 24, 0, 6, 5, 6, paint_head)

    # Optic eye (50, 0) 3x3x1 — glowing amber lens
    def paint_eye(fname, lx, ly, fw, fh):
        if fname == "front":
            if lx == 1 and ly == 1:
                return amber_core
            return amber_mid if (lx == 1 or ly == 1) else amber_rim
        return shade(iron_dk, face_factor(fname))

    c.paint_box("eye", 50, 0, 3, 3, 1, paint_eye)
    e.paint_box("eye_glow", 50, 0, 3, 3, 1, lambda f, lx, ly, fw, fh: paint_eye(f, lx, ly, fw, fh) if f == "front" else None, claim=False)

    # Mandibles (50, 5) 2x2x3 — dark iron claws with rust tips
    c.paint_box("mandible", 50, 5, 2, 2, 3, jappa_metal(rgb(0x696D73), iron_dk, rgb(0x9BA1A8), rng, [rust_mid], 0.22))

    # Abdomen cage (0, 12) 9x7x9 — oxidized copper frame with recessed dark gear cavity
    def paint_abdomen(fname, lx, ly, fw, fh):
        # Cage border 1px frame in copper/rust; dark recessed interior showing gears
        if lx == 0 or ly == 0 or lx == fw - 1 or ly == fh - 1:
            col = copper_ox if (lx + ly) % 3 != 0 else rust_mid
            if (lx in (0, fw - 1)) and (ly in (0, fh - 1)):
                col = copper_ox_dk
            return shade(col, face_factor(fname))
        if fname in ("top", "right", "left") and 1 <= lx <= fw - 2 and 1 <= ly <= fh - 2:
            # Recessed dark machine bay + painted gear accents inside cage
            cx, cy = (fw - 1) / 2.0, (fh - 1) / 2.0
            dist = max(abs(lx - cx), abs(ly - cy))
            if dist <= 1.2:
                return shade(brass_dk, 0.85)
            return rgb(0x282321) if (lx + ly) % 2 == 0 else rgb(0x362C27)
        return jappa_metal(copper_ox, copper_ox_dk, copper_ox_lt, rng, [rust_mid, rust_lt], 0.30)(fname, lx, ly, fw, fh)

    c.paint_box("abdomen", 0, 12, 9, 7, 9, paint_abdomen)

    # Exposed brass gears
    gear_paint = jappa_metal(brass, brass_dk, brass_lt, rng, [brass_lt, rust_lt], 0.15)
    c.paint_box("top_gear_a", 38, 12, 6, 1, 2, gear_paint)
    c.paint_box("top_gear_b", 38, 16, 2, 1, 6, gear_paint)
    c.paint_box("top_gear_pin", 55, 12, 2, 1, 2, jappa_metal(iron_dk, rgb(0x222326), rgb(0x6E737A), rng))
    c.paint_box("side_gear_a", 38, 24, 1, 5, 2, gear_paint)
    c.paint_box("side_gear_b", 46, 24, 1, 2, 5, gear_paint)

    # Jointed copper + rust legs
    def paint_femur(fname, lx, ly, fw, fh):
        if lx in (0, fw - 1):
            return shade(iron_dk, face_factor(fname))
        return jappa_metal(copper_ox, copper_ox_dk, copper_ox_lt, rng, [rust_mid, rust_lt], 0.38)(fname, lx, ly, fw, fh)

    def paint_tibia(fname, lx, ly, fw, fh):
        if ly == fh - 1:
            return shade(iron_dk, face_factor(fname))
        if ly in (2, 4):
            return shade(rust_mid, face_factor(fname))
        return jappa_metal(copper_ox, copper_ox_dk, copper_ox_lt, rng, [rust_dk, rust_lt], 0.35)(fname, lx, ly, fw, fh)

    c.paint_box("femur", 0, 30, 6, 2, 2, paint_femur)
    c.paint_box("tibia", 18, 30, 2, 7, 2, paint_tibia)

    c.save(os.path.join(ENT_DIR, "rust_crawler.png"))
    e.save(os.path.join(ENT_DIR, "rust_crawler_eyes.png"))
    return c, e


# ============================================================================================================
# 2. VENDING MIMIC (128x64)
# ============================================================================================================
def build_vending_mimic():
    rng = random.Random(202)
    c = Canvas(128, 64)
    w_glow = Canvas(128, 64)
    e_glow = Canvas(128, 64)

    teal = rgb(0x528E88)
    teal_lt = rgb(0x74B2AA)
    teal_dk = rgb(0x34615D)
    cream = rgb(0xE6DFC5)
    cream_lt = rgb(0xF5F0DC)
    cream_dk = rgb(0xB9B093)
    rust = rgb(0x9A5532)
    rust_dk = rgb(0x69361E)
    pipe = rgb(0x888E94)
    pipe_lt = rgb(0xB4BBC2)
    pipe_dk = rgb(0x51565C)
    dark_cav = rgb(0x181014)
    dark_chute = rgb(0x23272B)
    tooth_lt = rgb(0xECEEF0)
    tooth_dk = rgb(0xA6AEB8)
    red_core = rgb(0xFF2B2B)
    red_bright = rgb(0xFF8A7A)
    glass_bg = rgb(0xBCE8EE)
    glass_lt = rgb(0xE8FAFC)

    # Lower chassis (0, 0) 14x10x12 — retro weathered teal metal with rust patches
    c.paint_box("lower_chassis", 0, 0, 14, 10, 12,
                jappa_metal(teal, teal_dk, teal_lt, rng, [rust, rust_dk, teal_dk], 0.16))

    # Dispense chute trim (0, 24) 10x4x1
    def paint_chute(fname, lx, ly, fw, fh):
        if fname == "front":
            if lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1:
                return pipe_dk
            return dark_chute if ly > 1 else rgb(0x383E45)
        return shade(pipe, face_factor(fname))

    c.paint_box("chute", 0, 24, 10, 4, 1, paint_chute)

    # Jagged lower teeth (0, 32) 12x2x10 — alternating white metal fangs with transparent cutouts!
    def paint_lower_teeth(fname, lx, ly, fw, fh):
        if fname in ("top", "bottom"):
            return CLEAR
        # Teeth point UP (so ly==1 is gum/base, ly==0 is pointed tip on even columns)
        if ly == 1:
            return tooth_dk if lx % 2 == 0 else rgb(0x5A2328)
        return tooth_lt if lx % 2 == 0 else CLEAR

    c.paint_box("lower_teeth", 0, 32, 12, 2, 10, paint_lower_teeth)

    # Jagged upper teeth (0, 46) 12x2x10 — teeth point DOWN
    def paint_upper_teeth(fname, lx, ly, fw, fh):
        if fname in ("top", "bottom"):
            return CLEAR
        if ly == 0:
            return tooth_dk if lx % 2 == 1 else rgb(0x5A2328)
        return tooth_lt if lx % 2 == 1 else CLEAR

    c.paint_box("upper_teeth", 0, 46, 12, 2, 10, paint_upper_teeth)

    # Mouth interior (46, 32) 10x6x8 — pitch dark maw with two menacing red triangular eyes on front!
    def paint_mouth(fname, lx, ly, fw, fh):
        if fname == "front":
            # Left eye (lx 2..3, ly 2..3) and right eye (lx 6..7, ly 2..3)
            if (lx in (2, 3) or lx in (6, 7)) and ly in (2, 3):
                if (lx == 2 and ly == 2) or (lx == 7 and ly == 2):
                    return red_core
                if (lx == 3 and ly == 3) or (lx == 6 and ly == 3):
                    return red_bright
                return red_core
            return dark_cav
        return dark_cav

    def paint_mouth_glow(fname, lx, ly, fw, fh):
        if fname == "front" and (lx in (2, 3) or lx in (6, 7)) and ly in (2, 3):
            return red_bright if ((lx == 3 and ly == 3) or (lx == 6 and ly == 3)) else red_core
        return None

    c.paint_box("mouth_interior", 46, 32, 10, 6, 8, paint_mouth)
    e_glow.paint_box("mouth_eyes", 46, 32, 10, 6, 8, paint_mouth_glow, claim=False)

    # Upper chassis (54, 0) 14x14x12 — retro teal housing with cream top accent & rust speckles
    c.paint_box("upper_chassis", 54, 0, 14, 14, 12,
                jappa_metal(teal, teal_dk, teal_lt, rng, [rust, rust_dk, teal_lt], 0.14))

    # Front bezel (84, 28) 12x12x1 — cream bezel, glowing glass snack window (lx 1..7, ly 1..10), coin slot & keypad (lx 9..10)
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
        # Outer cream frame border
        if lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1:
            return cream_lt if (lx == 0 or ly == 0) else cream_dk
        # Glass snack display window (lx 1..7, ly 1..10)
        if 1 <= lx <= 7 and 1 <= ly <= 10:
            if ly in (4, 7, 10):
                return rgb(0x6C8891)  # metal snack shelves
            if (lx, ly) in snack_colors:
                return snack_colors[(lx, ly)]
            # Glass highlight diagonal sheen
            if lx + ly in (3, 4):
                return glass_lt
            return glass_bg
        # Coin slot & keypad panel on right (lx 9..10)
        if lx in (9, 10):
            if ly in (2, 3):
                return rgb(0x2D3238)  # coin slot
            if ly in (5, 6, 7):
                return rgb(0xD6AC47) if (lx == 9 and ly == 6) else rgb(0x4A525C)  # keypad & emerald button
            if ly == 9:
                return rgb(0x3B4047)  # coin return
        return cream

    def paint_window_glow(fname, lx, ly, fw, fh):
        if fname == "front" and 1 <= lx <= 7 and 1 <= ly <= 10:
            if ly in (4, 7, 10):
                return rgb(0x40555C)
            if (lx, ly) in snack_colors:
                return shade(snack_colors[(lx, ly)], 0.85)
            return rgb(0x88CFD8)
        return None

    c.paint_box("bezel", 84, 28, 12, 12, 1, paint_bezel)
    w_glow.paint_box("bezel_glow", 84, 28, 12, 12, 1, paint_window_glow, claim=False)

    # Stubby pipe legs & feet
    pipe_paint = jappa_metal(pipe, pipe_dk, pipe_lt, rng, [rust_dk], 0.12)
    c.paint_box("pipe_horiz", 108, 0, 3, 2, 2, pipe_paint)
    c.paint_box("pipe_vert", 108, 6, 2, 6, 2, pipe_paint)
    c.paint_box("foot", 108, 16, 4, 2, 5, jappa_metal(pipe_dk, rgb(0x32363B), pipe, rng))

    c.save(os.path.join(ENT_DIR, "vending_mimic.png"))
    w_glow.save(os.path.join(ENT_DIR, "vending_mimic_window.png"))
    e_glow.save(os.path.join(ENT_DIR, "vending_mimic_eyes.png"))
    return c, w_glow


# ============================================================================================================
# 3. ROOMBA SWARM (64x64)
# ============================================================================================================
def build_roomba():
    rng = random.Random(303)
    c = Canvas(64, 64)
    e = Canvas(64, 64)

    charcoal = rgb(0x42474F)
    charcoal_lt = rgb(0x636A75)
    charcoal_dk = rgb(0x272A30)
    hazard_y = rgb(0xF0C02E)
    hazard_dk = rgb(0xB88918)
    hazard_blk = rgb(0x222428)
    led_cyan = rgb(0x4DF5FF)
    led_green = rgb(0x4BFF78)
    brush_c = rgb(0x6E7682)

    # Main charcoal chassis (0, 0) 10x3x10
    c.paint_box("roomba_core", 0, 0, 10, 3, 10, jappa_metal(charcoal, charcoal_dk, charcoal_lt, rng))

    # Hazard bumper helper: black & yellow diagonal stripes on side/front faces + cyan sensor dots on front
    def paint_bumper(fname, lx, ly, fw, fh):
        if fname in ("top", "bottom"):
            return shade(charcoal_dk if fname == "bottom" else charcoal, face_factor(fname))
        if fname == "front" and ly == 0 and lx in (2, fw - 3):
            return led_cyan
        if (lx + ly) % 2 == 0:
            return shade(hazard_y, face_factor(fname))
        return shade(hazard_blk, face_factor(fname))

    def paint_bumper_glow(fname, lx, ly, fw, fh):
        if fname == "front" and ly == 0 and lx in (2, fw - 3):
            return led_cyan
        return None

    c.paint_box("bumper_fb", 0, 15, 8, 2, 12, paint_bumper)
    e.paint_box("bumper_fb_glow", 0, 15, 8, 2, 12, paint_bumper_glow, claim=False)

    c.paint_box("bumper_lr", 0, 31, 12, 2, 8, paint_bumper)

    # Inset top lid (0, 43) 8x1x8 — glowing green + cyan status LEDs & ring!
    def paint_lid(fname, lx, ly, fw, fh):
        if fname == "top":
            # Outer brushed ring
            if lx == 0 or ly == 0 or lx == fw - 1 or ly == fh - 1:
                return charcoal_lt
            # Subtle glowing cyan ring corners + bright green & cyan power buttons in center
            if (lx == 2 and ly == 3) or (lx == 2 and ly == 4):
                return led_green
            if (lx == 5 and ly == 3) or (lx == 5 and ly == 4):
                return led_cyan
            if (lx in (1, 6) and ly in (1, 6)):
                return blend(charcoal, led_cyan, 0.55)
            return charcoal_dk if (lx == 3 or lx == 4) and ly in (2, 5) else charcoal
        return shade(charcoal_dk, face_factor(fname))

    def paint_lid_glow(fname, lx, ly, fw, fh):
        if fname == "top":
            if lx == 2 and ly in (3, 4):
                return led_green
            if lx == 5 and ly in (3, 4):
                return led_cyan
            if lx in (1, 6) and ly in (1, 6):
                return shade(led_cyan, 0.7)
        return None

    c.paint_box("lid", 0, 43, 8, 1, 8, paint_lid)
    e.paint_box("lid_glow", 0, 43, 8, 1, 8, paint_lid_glow, claim=False)

    # Spinning bottom sweeper brushes
    c.paint_box("brush_a", 44, 0, 4, 1, 1, lambda f, lx, ly, fw, fh: hazard_dk if lx in (0, fw - 1) else brush_c)
    c.paint_box("brush_b", 44, 4, 1, 1, 4, lambda f, lx, ly, fw, fh: hazard_dk if ly in (0, fh - 1) else brush_c)

    c.save(os.path.join(ENT_DIR, "roomba.png"))
    e.save(os.path.join(ENT_DIR, "roomba_eyes.png"))
    return c, e


# ============================================================================================================
# 4. DRONE HORNET (64x64) + HORNET BB (16x16)
# ============================================================================================================
def build_drone_hornet():
    rng = random.Random(404)
    c = Canvas(64, 64)
    e = Canvas(64, 64)

    yellow = rgb(0xF0BA28)
    yellow_lt = rgb(0xFFE066)
    yellow_dk = rgb(0xB88212)
    black = rgb(0x282B30)
    black_lt = rgb(0x434850)
    black_dk = rgb(0x16181C)
    brass = rgb(0xCC9535)
    brass_lt = rgb(0xEBC05C)
    brass_dk = rgb(0x7D5417)
    rotor_blade = rgb(0xD8E0E8, 220)
    rotor_tip = rgb(0xF4F8FC, 235)
    rotor_hub = rgb(0x4E545E)
    red_lens = rgb(0xFF2828)
    red_glint = rgb(0xFFA090)

    # Hazard-striped hornet thorax (0, 0) 6x5x9
    def paint_striped(fname, lx, ly, fw, fh):
        # Stripes run across Z (along length) -> on left/right faces lx is along Z; on top/bottom ly is along Z
        stripe_coord = lx if fname in ("left", "right") else (ly if fname in ("top", "bottom") else 0)
        is_black = (stripe_coord // 2) % 2 == 1 if fname in ("left", "right", "top", "bottom") else False
        if is_black:
            base, dk, lt = black, black_dk, black_lt
        else:
            base, dk, lt = yellow, yellow_dk, yellow_lt
        return jappa_metal(base, dk, lt, rng)(fname, lx, ly, fw, fh)

    c.paint_box("thorax", 0, 0, 6, 5, 9, paint_striped)
    c.paint_box("abdomen", 0, 16, 4, 4, 6, paint_striped)
    c.paint_box("stinger", 22, 16, 2, 2, 2, jappa_metal(black, black_dk, black_lt, rng))

    # Yellow head (32, 0) 5x5x5 with dark visor bezel
    def paint_head(fname, lx, ly, fw, fh):
        if fname == "front" and 1 <= lx <= 3 and 1 <= ly <= 3:
            return black_dk
        return jappa_metal(yellow, yellow_dk, yellow_lt, rng, [yellow_dk], 0.12)(fname, lx, ly, fw, fh)

    c.paint_box("head", 32, 0, 5, 5, 5, paint_head)

    # Glowing red camera lens (54, 0) 3x3x1
    def paint_lens(fname, lx, ly, fw, fh):
        if fname == "front":
            if lx == 1 and ly == 1:
                return red_glint
            return red_lens
        return shade(black, face_factor(fname))

    c.paint_box("camera_lens", 54, 0, 3, 3, 1, paint_lens)
    e.paint_box("camera_lens_glow", 54, 0, 3, 3, 1, lambda f, lx, ly, fw, fh: paint_lens(f, lx, ly, fw, fh) if f == "front" else None, claim=False)

    # Antennae (54, 6) 1x3x1
    c.paint_box("antenna", 54, 6, 1, 3, 1, jappa_metal(black, black_dk, black_lt, rng))

    # Underslung brass BB blaster (32, 12) 2x2x6
    def paint_blaster(fname, lx, ly, fw, fh):
        if fname == "front":
            return black_dk  # muzzle bore
        if fname in ("left", "right") and lx < 2:
            return shade(brass_lt, face_factor(fname))  # brass muzzle tip
        return jappa_metal(brass, brass_dk, brass_lt, rng, [black_lt], 0.15)(fname, lx, ly, fw, fh)

    c.paint_box("blaster", 32, 12, 2, 2, 6, paint_blaster)

    # Tucked mechanical legs (50, 12) 1x3x1
    c.paint_box("mini_leg", 50, 12, 1, 3, 1, jappa_metal(black_lt, black_dk, rgb(0x69707A), rng))

    # Outrigger arms (0, 28) 7x1x1 & brass rotor hubs (18, 28) 2x2x2
    c.paint_box("arm_boom", 0, 28, 7, 1, 1, jappa_metal(black_lt, black_dk, rgb(0x707782), rng))
    c.paint_box("rotor_hub", 18, 28, 2, 2, 2, jappa_metal(brass, brass_dk, yellow_lt, rng))

    # Spinning propeller blades (0, 34) 7x1x1 and (0, 38) 1x1x7 — bright grey/white striped blur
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
# 5. SPAWN EGGS (16x16 Mojang Jappa pixel art)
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


def paint_spawn_egg(filename, base_hex, spot_hex, eye_hex, seed):
    rng = random.Random(seed)
    c = Canvas(16, 16)
    base = rgb(base_hex)
    base_lt = shade(base, 1.24)
    base_dk = shade(base, 0.72)
    outline = shade(base, 0.42)
    spot = rgb(spot_hex)
    spot_dk = shade(spot, 0.76)
    eye = rgb(eye_hex)

    # Interior fill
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
                # 3D Jappa egg lighting: highlight upper-left, shadow lower-right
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

    # Organic Jappa spots
    spots = [(5, 5), (10, 6), (6, 10), (11, 10), (8, 12), (4, 8)]
    for sx, sy in spots:
        if c.get(sx, sy)[3] > 0 and c.get(sx, sy) != outline:
            c.set(sx, sy, spot if sy < 10 else spot_dk)
            if rng.random() < 0.7 and c.get(sx + 1, sy) != outline:
                c.set(sx + 1, sy, spot_dk)

    # Signature glowing eye/LED pips on egg front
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

    e1 = paint_spawn_egg("rust_crawler_spawn_egg.png", 0x5B9B82, 0x9E5532, 0xFFAE2B, 11)
    e2 = paint_spawn_egg("vending_mimic_spawn_egg.png", 0x528E88, 0xE6DFC5, 0xFF2B2B, 22)
    e3 = paint_spawn_egg("roomba_spawn_egg.png", 0x42474F, 0xF0C02E, 0x4DF5FF, 33)
    e4 = paint_spawn_egg("drone_hornet_spawn_egg.png", 0xF0BA28, 0x282B30, 0xFF2828, 44)

    print("Generated all 4 Rogue Machine entity textures, glow layers, Hornet BB sprite, and 4 spawn eggs successfully!")

    if "--preview" in sys.argv:
        idx = sys.argv.index("--preview")
        if idx + 1 < len(sys.argv):
            build_preview([c1, c2, c3, c4, e1, e2, e3, e4], sys.argv[idx + 1])
            print("Saved preview sheet to", sys.argv[idx + 1])


if __name__ == "__main__":
    main()
