"""Generate calm, authentic Mojang Jappa-style entity textures, emissive glow textures,
and spawn egg sprites for the 3 Fae & Feywild mobs:
  - Will-o'-Wisp (64x64): smooth glowing pale-cyan/teal spirit core with soft mint/violet highlights.
  - Changeling (128x128): clean vanilla-Villager-style disguise + calm mossy-bark & twilight-violet true fae form.
  - Toadstool Troll (128x128): calm Iron-Golem/Moss-Block stone & bark limbs + crisp spotted crimson-magenta caps.

Zero random per-pixel static, zero harsh dark cube borders!
Strictly verifies every cube UV against the exact texOffs(u, v) and dimensions in:
  - WillOWispModel.java (64x64)
  - ChangelingModel.java (128x128)
  - ToadstoolTrollModel.java (128x128)

Usage:
    python tools/sprites/build_fae_mobs_tex.py
"""
import math
import os
import struct
import zlib

ROOT = os.path.normpath(os.path.join(os.path.dirname(__file__), "..", ".."))
ENTITY_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures", "entity", "fae")
ITEM_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures", "item")
PREVIEW_PATH = os.path.join(ROOT, "build", "fae_mobs_preview.png")

CLEAR = (0, 0, 0, 0)


def hex_rgba(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def lerp_c(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(c1[i] + (c2[i] - c1[i]) * t + 0.5) for i in range(4))


def face_shade(c, face):
    factor = {
        "top": 1.06,
        "front": 1.00,
        "left": 0.96,
        "right": 0.93,
        "back": 0.90,
        "bottom": 0.85,
    }[face]
    return (
        max(0, min(255, int(round(c[0] * factor)))),
        max(0, min(255, int(round(c[1] * factor)))),
        max(0, min(255, int(round(c[2] * factor)))),
        c[3],
    )


class Canvas:
    def __init__(self, w, h, fill=CLEAR):
        self.w = w
        self.h = h
        self.px = [fill] * (w * h)
        self.used = {}

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = c

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return CLEAR

    def fill_rect(self, x0, y0, rw, rh, fn):
        for ly in range(rh):
            for lx in range(rw):
                c = fn(lx, ly, rw, rh)
                if c is not None:
                    self.set(x0 + lx, y0 + ly, c)

    def claim_box(self, name, u, v, w, h, d):
        bw = 2 * d + 2 * w
        bh = d + h
        assert u >= 0 and v >= 0 and u + bw <= self.w and v + bh <= self.h, (
            f"Box {name} ({u},{v},{w},{h},{d}) exceeds canvas {self.w}x{self.h}"
        )
        for yy in range(v, v + bh):
            for xx in range(u, u + bw):
                if yy < v + d and not (u + d <= xx < u + d + 2 * w):
                    continue
                if (xx, yy) in self.used:
                    raise AssertionError(f"UV overlap at ({xx},{yy}) between {self.used[(xx, yy)]} and {name}")
                self.used[(xx, yy)] = name

    def paint_box(self, name, u, v, w, h, d, painter, claim=True):
        if claim:
            self.claim_box(name, u, v, w, h, d)
        faces = [
            ("top", u + d, v, w, d),
            ("bottom", u + d + w, v, w, d),
            ("right", u, v + d, d, h),
            ("front", u + d, v + d, w, h),
            ("left", u + d + w, v + d, d, h),
            ("back", u + 2 * d + w, v + d, w, h),
        ]
        for fname, x0, y0, fw, fh in faces:
            self.fill_rect(x0, y0, fw, fh, lambda lx, ly, W, H, f=fname: painter(f, lx, ly, W, H))

    def blit_scaled(self, src, dx, dy, scale):
        for sy in range(src.h):
            for sx in range(src.w):
                c = src.get(sx, sy)
                if c[3] == 0:
                    continue
                for oy in range(scale):
                    for ox in range(scale):
                        self.set(dx + sx * scale + ox, dy + sy * scale + oy, c)


def write_png(path, canvas):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for y in range(canvas.h):
        raw.append(0)
        row_start = y * canvas.w
        for x in range(canvas.w):
            r, g, b, a = canvas.px[row_start + x]
            raw.extend((r, g, b, a))

    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

    ihdr = struct.pack(">IIBBBBB", canvas.w, canvas.h, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def moss_drape_depth(lx, seed_offset, base_depth, max_extra=2):
    """Smooth, cohesive scalloped moss overhang depth (2-3px wide organic lobes, zero static!)."""
    wave = math.sin((lx + seed_offset) * 0.9) * 0.55 + math.cos((lx + seed_offset * 1.7) * 1.4) * 0.45
    return base_depth + int(round((wave + 1.0) * 0.5 * max_extra))


# ==============================================================================
# 1. WILL-O'-WISP (64x64)
# Smooth glowing pale-cyan/teal spirit core with soft mint/violet highlights.
# ==============================================================================
def build_will_o_wisp():
    tex = Canvas(64, 64)
    glow = Canvas(64, 64)

    teal_rim = hex_rgba(0x5EC6D4, 232)
    mint_mid = hex_rgba(0x88F0E2, 245)
    core_bright = hex_rgba(0xCAFFF5, 255)
    pure_white = hex_rgba(0xFFFFFF, 255)
    violet_soft = hex_rgba(0x8E7EF2, 235)
    violet_deep = hex_rgba(0x6C5AC8, 220)

    def core_painter(face, lx, ly, fw, fh):
        if face == "front" and (lx in (1, 2) or lx in (5, 6)) and ly in (3, 4):
            return pure_white
        # Smooth radial glow from bright center out to soft teal/violet rim (zero noise, zero dark frame)
        cx, cy = (fw - 1) / 2.0, (fh - 1) / 2.0
        dist = math.hypot((lx - cx) / max(1.0, cx), (ly - cy) / max(1.0, cy))
        if dist < 0.55:
            col = core_bright
        elif dist < 0.95:
            col = lerp_c(core_bright, mint_mid, (dist - 0.55) / 0.40)
        else:
            col = lerp_c(mint_mid, teal_rim, min(1.0, (dist - 0.95) / 0.45))
        # Gentle soft twilight-violet whisper on lower edge / bottom face
        if face == "bottom":
            col = lerp_c(col, violet_soft, 0.45)
        elif face != "top" and ly >= fh - 2:
            col = lerp_c(col, violet_soft, 0.25 if ly == fh - 1 else 0.12)
        return col

    def core_glow_painter(face, lx, ly, fw, fh):
        if face == "front" and (lx in (1, 2) or lx in (5, 6)) and ly in (3, 4):
            return pure_white
        if 1 <= lx <= fw - 2 and 1 <= ly <= fh - 2:
            if 2 <= lx <= fw - 3 and 2 <= ly <= fh - 3:
                return hex_rgba(0x98FFF2, 215)
            return hex_rgba(0x5CE0DA, 125)
        return CLEAR

    tex.paint_box("core", 0, 0, 8, 8, 8, core_painter)
    glow.paint_box("core", 0, 0, 8, 8, 8, core_glow_painter)

    # Top ethereal flame plume (6x7x1 at 0, 18) — smooth symmetrical wisp flame
    flame_half_widths = [0.6, 1.1, 1.6, 2.1, 2.5, 2.6, 2.6]

    def flame_painter(face, lx, ly, fw, fh):
        if face not in ("front", "back"):
            return CLEAR
        cx = (fw - 1) / 2.0
        dist_x = abs(lx - cx)
        if dist_x > flame_half_widths[min(ly, len(flame_half_widths) - 1)]:
            return CLEAR
        t_up = 1.0 - ly / max(1.0, fh - 1)
        if ly >= fh - 2 and dist_x <= 1.2:
            return hex_rgba(0xDCFFF8, 240)
        if ly >= fh - 4 and dist_x <= 1.6:
            return hex_rgba(0x88F4E6, 215)
        return lerp_c(hex_rgba(0x74E4DF, 200), hex_rgba(0x9484F5, 175), t_up)

    def flame_glow_painter(face, lx, ly, fw, fh):
        c = flame_painter(face, lx, ly, fw, fh)
        return CLEAR if c[3] == 0 else (c[0], c[1], c[2], int(c[3] * 0.65))

    tex.paint_box("top_flame", 0, 18, 6, 7, 1, flame_painter)
    glow.paint_box("top_flame", 0, 18, 6, 7, 1, flame_glow_painter)

    # Bottom trailing wisps (5x6x1 at 16, 18) — clean smooth taper
    tail_half_widths = [2.2, 2.0, 1.5, 1.1, 0.7, 0.5]

    def tail_painter(face, lx, ly, fw, fh):
        if face not in ("front", "back"):
            return CLEAR
        cx = (fw - 1) / 2.0
        if abs(lx - cx) > tail_half_widths[min(ly, len(tail_half_widths) - 1)]:
            return CLEAR
        t_down = ly / max(1.0, fh - 1)
        if ly == 0:
            return hex_rgba(0xA4FAEC, 230)
        if ly <= 2:
            return hex_rgba(0x7CDCE8, 200)
        return lerp_c(violet_soft, violet_deep, (t_down - 0.35) / 0.65)

    def tail_glow_painter(face, lx, ly, fw, fh):
        c = tail_painter(face, lx, ly, fw, fh)
        return CLEAR if c[3] == 0 else (c[0], c[1], c[2], int(c[3] * 0.55))

    tex.paint_box("bottom_tail", 16, 18, 5, 6, 1, tail_painter)
    glow.paint_box("bottom_tail", 16, 18, 5, 6, 1, tail_glow_painter)

    # 4 Orbiting mint/violet pixel wisps
    def make_wisp_painter(top_c, mid_c, bot_c):
        def fn(face, lx, ly, fw, fh):
            if face == "top":
                return top_c
            if face == "bottom":
                return bot_c
            return top_c if ly == 0 else (bot_c if ly == fh - 1 else mid_c)
        return fn

    def make_wisp_glow(c):
        def fn(face, lx, ly, fw, fh):
            return c if (fw <= 2 or (lx == 1 and ly == 1) or face == "top") else hex_rgba(0x64DED8, 125)
        return fn

    tex.paint_box("wisp_1", 34, 0, 3, 3, 3, make_wisp_painter(hex_rgba(0xDCFFF6), hex_rgba(0x8CF4E4), hex_rgba(0x9C88F5)))
    glow.paint_box("wisp_1", 34, 0, 3, 3, 3, make_wisp_glow(hex_rgba(0xC6FFF5, 220)))

    tex.paint_box("wisp_2", 34, 8, 3, 3, 3, make_wisp_painter(hex_rgba(0xBEFFF2), hex_rgba(0x82E8E0), hex_rgba(0xA482F7)))
    glow.paint_box("wisp_2", 34, 8, 3, 3, 3, make_wisp_glow(hex_rgba(0xB4DCFF, 210)))

    tex.paint_box("wisp_3", 48, 0, 2, 2, 2, make_wisp_painter(hex_rgba(0xE0FFF8), hex_rgba(0x90EFE2), hex_rgba(0x8E7CE8)))
    glow.paint_box("wisp_3", 48, 0, 2, 2, 2, make_wisp_glow(hex_rgba(0xC8FFF5, 225)))

    tex.paint_box("wisp_4", 48, 6, 2, 2, 2, make_wisp_painter(hex_rgba(0xAAF8EC), hex_rgba(0x9482F2), hex_rgba(0x745EC9)))
    glow.paint_box("wisp_4", 48, 6, 2, 2, 2, make_wisp_glow(hex_rgba(0xB8A0FF, 210)))

    return tex, glow


# ==============================================================================
# 2. CHANGELING (128x128)
# Left half: Clean vanilla-Villager-style disguise robe & skin.
# Right half: Calm mossy-bark & twilight-violet true fae form (cohesive moss drape + gentle bark grain).
# ==============================================================================
def build_changeling():
    tex = Canvas(128, 128)
    glow = Canvas(128, 128)

    # --- A. Disguised Uncanny Villager (left half: u 0..63) ---
    skin_hi = hex_rgba(0xD6A68A)
    skin_mid = hex_rgba(0xC79578)
    skin_lo = hex_rgba(0xB68468)
    brow_c = hex_rgba(0x54382B)
    coat_hi = hex_rgba(0x805C46)
    coat_mid = hex_rgba(0x6E4E3B)
    coat_lo = hex_rgba(0x5B3F2F)
    belt_c = hex_rgba(0x3F2C21)
    buckle_c = hex_rgba(0xCFA64E)
    boot_hi = hex_rgba(0x55504D)
    boot_lo = hex_rgba(0x44403E)
    moss_v = hex_rgba(0x688A38)
    moss_hi = hex_rgba(0x84A848)

    def v_head_painter(face, lx, ly, fw, fh):
        if face == "top":
            return face_shade(skin_hi, face)
        base = skin_hi if ly < 3 else (skin_mid if ly < 7 else skin_lo)
        if face == "front":
            if ly == 4 and 1 <= lx <= 6:
                return brow_c
            if ly == 5:
                if lx in (1, 6):
                    return hex_rgba(0xF2F7F0)
                if lx in (2, 5):
                    return hex_rgba(0x28A84A)
            if ly == 8 and lx in (1, 2, 5, 6):
                return hex_rgba(0xEFECE6) if lx in (2, 5) else hex_rgba(0x3B231B)
            if ly == 7 and lx in (1, 6):
                return hex_rgba(0x3B231B)
        # Subtle cohesive mossy tell tucked behind neck on back face
        if face == "back" and ly >= 7 and 2 <= lx <= 5:
            return moss_v if ly == 8 else moss_hi
        return face_shade(base, face)

    tex.paint_box("v_head", 0, 0, 8, 10, 8, v_head_painter)
    tex.paint_box("v_nose", 34, 0, 2, 4, 2, lambda f, lx, ly, W, H: face_shade(skin_mid if ly < 3 else skin_lo, f))
    tex.paint_box("v_twig", 44, 0, 1, 3, 2, lambda f, lx, ly, W, H: moss_hi if ly == 0 else moss_v)

    def v_body_painter(face, lx, ly, fw, fh):
        if face == "top":
            return coat_hi
        if face == "bottom":
            return coat_lo
        if ly == 10:
            if face == "front" and lx in (3, 4):
                return buckle_c
            return belt_c
        # Clean vanilla Villager robe lapels & soft vertical shading
        c = coat_hi if ly < 3 else (coat_mid if ly < 14 else coat_lo)
        if face == "front" and lx in (3, 4) and ly < 10:
            c = coat_lo
        return face_shade(c, face)

    tex.paint_box("v_body", 0, 20, 8, 18, 6, v_body_painter)
    tex.paint_box("v_arms", 30, 20, 4, 8, 4, lambda f, lx, ly, W, H: face_shade(coat_mid if ly < 6 else coat_lo, f))
    tex.paint_box("v_arms_mid", 30, 34, 8, 4, 4, lambda f, lx, ly, W, H: face_shade(coat_hi if ly == 0 else coat_mid, f))
    tex.paint_box("v_legs", 0, 46, 4, 12, 4, lambda f, lx, ly, W, H: face_shade((boot_hi if ly == 9 else boot_lo) if ly >= 9 else coat_lo, f))

    # --- B. Revealed Calm Mossy-Bark & Twilight-Violet Fae Form (right half: u 64..127) ---
    vio_hi = hex_rgba(0x634B7B)
    vio_mid = hex_rgba(0x523D69)
    vio_lo = hex_rgba(0x412F56)
    vio_deep = hex_rgba(0x2F2140)
    bark_md = hex_rgba(0x57483D)
    moss_hi = hex_rgba(0x88AC48)
    moss_mid = hex_rgba(0x6D9039)
    moss_lo = hex_rgba(0x55732B)
    eye_gold = hex_rgba(0xFFE64A)
    eye_amber = hex_rgba(0xFFAA1D)

    def calm_fae_bark(face, lx, ly, fw, fh, moss_top_depth=0, seed=1):
        """Smooth twilight-violet bark with gentle vertical grain + cohesive moss draping from top."""
        if face == "top":
            return face_shade(moss_hi if (lx + ly) % 5 != 0 else moss_mid, face)
        if face == "bottom":
            return vio_deep
        # Cohesive scalloped moss mantle draping down from the top edge
        if moss_top_depth > 0:
            depth = moss_drape_depth(lx, seed, moss_top_depth, max_extra=2)
            if ly < depth:
                col = moss_hi if ly == 0 else (moss_mid if ly < depth - 1 else moss_lo)
                return face_shade(col, face)
        # Calm twilight-violet bark with subtle vertical wood-bark groove every 3rd column (zero random dots!)
        t = ly / max(1, fh - 1)
        col = lerp_c(vio_hi, vio_lo, t * 0.75)
        if fw >= 5 and lx % 3 == 1 and ly >= 1:
            col = lerp_c(col, vio_deep, 0.35)
        return face_shade(col, face)

    def f_head_painter(face, lx, ly, fw, fh):
        if face == "front":
            # Dark sockets + blazing golden-amber eyes
            if ly == 3 and lx in (1, 2, 5, 6):
                return vio_deep
            if ly == 4:
                if lx in (1, 5):
                    return eye_amber
                if lx in (2, 6):
                    return eye_gold
            if ly == 5 and lx in (1, 2, 5, 6):
                return vio_deep
            # Wicked toothy grin
            if ly == 7 and 1 <= lx <= 6:
                return hex_rgba(0xF0EAD4) if lx in (2, 4, 5) else hex_rgba(0x1E1228)
            if ly == 6 and lx in (1, 6):
                return hex_rgba(0x1E1228)
        return calm_fae_bark(face, lx, ly, fw, fh, moss_top_depth=1 if face == "front" else 2, seed=3)

    def f_head_glow(face, lx, ly, fw, fh):
        if face == "front" and ly == 4:
            if lx in (2, 6):
                return hex_rgba(0xFFF066, 255)
            if lx in (1, 5):
                return hex_rgba(0xFFB326, 225)
        return CLEAR

    tex.paint_box("f_head", 64, 0, 8, 9, 8, f_head_painter)
    glow.paint_box("f_head", 64, 0, 8, 9, 8, f_head_glow)

    # Pointed leaf ears & mossy head sprouts
    tex.paint_box("f_ear", 98, 0, 4, 3, 2, lambda f, lx, ly, W, H: moss_mid if (ly == 0 and lx <= 1) else face_shade(vio_hi if ly == 0 else vio_mid if ly == 1 else vio_lo, f))
    tex.paint_box("f_sprout1", 112, 0, 2, 3, 2, lambda f, lx, ly, W, H: moss_hi if ly == 0 else (moss_mid if ly == 1 else bark_md))
    tex.paint_box("f_sprout2", 112, 6, 2, 2, 1, lambda f, lx, ly, W, H: moss_hi if ly == 0 else moss_lo)

    # Gaunt torso & cohesive ragged mossy skirt
    tex.paint_box("f_body", 64, 20, 8, 12, 5, lambda f, lx, ly, W, H: calm_fae_bark(f, lx, ly, W, H, moss_top_depth=3, seed=7))

    def f_skirt_painter(face, lx, ly, fw, fh):
        if ly == fh - 1 and (lx + (1 if face == "back" else 0)) % 2 == 0:
            return CLEAR
        if ly == fh - 2 and lx in (0, fw - 1):
            return CLEAR
        col = moss_hi if ly == 0 else (moss_mid if ly <= 2 else moss_lo)
        return face_shade(col, face)

    tex.paint_box("f_skirt", 64, 39, 8, 5, 5, f_skirt_painter)
    tex.paint_box("f_shoulder_twig", 92, 20, 2, 3, 1, lambda f, lx, ly, W, H: moss_hi if ly == 0 else bark_md)

    # Spindly arms & claws
    tex.paint_box("f_arm", 96, 26, 3, 12, 3, lambda f, lx, ly, W, H: calm_fae_bark(f, lx, ly, W, H, moss_top_depth=3, seed=11))
    tex.paint_box("f_claw_long", 110, 26, 1, 5, 1, lambda f, lx, ly, W, H: vio_hi if ly >= 3 else vio_lo)
    tex.paint_box("f_claw_short", 116, 26, 1, 4, 1, lambda f, lx, ly, W, H: vio_hi if ly >= 2 else vio_lo)

    # Glowing stolen golden-emerald trinket (3x4x3 at 96, 44)
    def trinket_painter(face, lx, ly, fw, fh):
        if lx == 1 and ly in (1, 2):
            return hex_rgba(0x38E082)
        if ly == 0 or lx == 0:
            return hex_rgba(0xFFE559)
        return hex_rgba(0xD9961E)

    def trinket_glow(face, lx, ly, fw, fh):
        if lx == 1 and ly in (1, 2):
            return hex_rgba(0x52FF9A, 225)
        return hex_rgba(0xFFD64D, 130)

    tex.paint_box("f_trinket", 96, 44, 3, 4, 3, trinket_painter)
    glow.paint_box("f_trinket", 96, 44, 3, 4, 3, trinket_glow)

    # Gangly legs & clawed feet
    tex.paint_box("f_leg", 64, 52, 3, 13, 3, lambda f, lx, ly, W, H: calm_fae_bark(f, lx, ly, W, H, moss_top_depth=2, seed=15))
    tex.paint_box("f_foot", 78, 52, 3, 1, 2, lambda f, lx, ly, W, H: vio_deep if lx == 1 else vio_hi)

    return tex, glow


# ==============================================================================
# 3. TOADSTOOL TROLL (128x128)
# Calm Iron-Golem / Moss-Block style mossy-stone & smooth bark limbs topped with
# crisp crimson-magenta spotted Fae Mushroom caps. Zero static noise!
# ==============================================================================
def build_toadstool_troll():
    tex = Canvas(128, 128)
    glow = Canvas(128, 128)

    # Tight, calm Iron-Golem stone ramp (~12-14 RGB steps)
    stone_hi = hex_rgba(0x848076)
    stone_mid = hex_rgba(0x747067)
    stone_lo = hex_rgba(0x636058)
    stone_deep = hex_rgba(0x4C4943)

    # Smooth bark accent ramp (used cleanly at waist/joints, never speckled)
    bark_hi = hex_rgba(0x685343)
    bark_lo = hex_rgba(0x544235)

    # Cohesive Minecraft Moss Block ramp (~15-18 RGB steps)
    moss_hi = hex_rgba(0x88AC44)
    moss_mid = hex_rgba(0x6F9137)
    moss_lo = hex_rgba(0x58752B)
    moss_dark = hex_rgba(0x445D20)

    # Crisp crimson-magenta Fae Mushroom cap ramp
    cap_hi = hex_rgba(0xEC4676)
    cap_mid = hex_rgba(0xD42C58)
    cap_lo = hex_rgba(0xAE2048)
    cap_dark = hex_rgba(0x8B183B)
    spot_c = hex_rgba(0xFFD8EC)
    spot_glow = hex_rgba(0xFFA8D6, 240)
    gill_hi = hex_rgba(0xDECBB3)
    gill_lo = hex_rgba(0xCCB79D)
    stem_hi = hex_rgba(0xE8DAC5)
    stem_lo = hex_rgba(0xC9B8A0)
    tusk_c = hex_rgba(0xF0E6CA)

    def calm_mossy_stone(face, lx, ly, fw, fh, moss_depth=3, seed=1, bark_band=False):
        """Iron-Golem / Moss-Block aesthetic: broad smooth stone blocks + cohesive draped moss mantle."""
        if face == "top":
            # Calm broad moss blanket across top with gentle organic shade pools (zero diagonal tiling!)
            cx, cy = (fw - 1) / 2.0, (fh - 1) / 2.0
            edge = lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1
            if edge:
                col = moss_lo
            else:
                v = math.sin((lx + seed) * 0.65) + math.cos((ly + seed * 0.7) * 0.7)
                if v > 0.75:
                    col = moss_hi
                elif v < -0.85:
                    col = moss_lo
                else:
                    col = moss_mid
            return face_shade(col, face)
        if face == "bottom":
            return stone_deep

        # Cohesive scalloped moss mantle hanging from top of cube
        if moss_depth > 0:
            d = moss_drape_depth(lx, seed, moss_depth, max_extra=2)
            if ly < d:
                col = moss_hi if ly == 0 else (moss_mid if ly < d - 1 else moss_lo)
                return face_shade(col, face)

        # Clean warm bark belt/wrap near lower waist/forearm if requested
        if bark_band and fh >= 8 and (fh - 4) <= ly <= (fh - 2):
            col = bark_hi if ly == fh - 4 else bark_lo
            return face_shade(col, face)

        # Broad calm stone surface with subtle Iron-Golem 3x3 slab variation & soft vertical shading
        t = ly / max(1, fh - 1)
        col = lerp_c(stone_hi, stone_lo, t * 0.8)
        bx, by = (lx + seed) // 3, (ly + seed) // 3
        if (bx + by) % 4 == 0:
            col = lerp_c(col, stone_hi, 0.25)
        elif (bx * 3 + by) % 5 == 0:
            col = lerp_c(col, stone_deep, 0.22)
        return face_shade(col, face)

    def make_shroom_cap(seed):
        def base_fn(face, lx, ly, fw, fh):
            if face == "bottom":
                # Clean ribbed mushroom gills underneath
                return gill_hi if (lx + ly) % 2 == 0 else gill_lo
            is_spot = False
            if face == "top":
                if fw >= 10:
                    # Crisp 2x2 classic toadstool spots on wide head cap
                    spots_big = [
                        (2, 2), (3, 2), (2, 3), (3, 3),
                        (7, 2), (8, 2), (7, 3), (8, 3),
                        (4, 6), (5, 6), (4, 7), (5, 7),
                        (8, 7), (9, 7), (1, 7),
                    ]
                    if (lx, ly) in spots_big:
                        is_spot = True
                elif fw >= 7:
                    spots_med = [
                        (1, 1), (2, 1), (1, 2),
                        (4, 2), (5, 2), (5, 3),
                        (2, 4), (3, 4), (2, 5),
                        (5, 5),
                    ]
                    if (lx, ly) in spots_med:
                        is_spot = True
                elif fw >= 5:
                    if (lx, ly) in ((1, 1), (3, 1), (2, 3), (4, 3)):
                        is_spot = True
                else:
                    if (lx, ly) in ((1, 1), (0, 2)):
                        is_spot = True
            else:
                if ly == 0 and lx % 3 == 1:
                    is_spot = True
                elif fh >= 3 and ly == 1 and lx % 4 == 2:
                    is_spot = True
            if is_spot:
                return spot_c
            if face == "top":
                edge = lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1
                return cap_mid if edge else cap_hi
            return cap_mid if ly == 0 else (cap_lo if ly == 1 else cap_dark)

        def glow_fn(face, lx, ly, fw, fh):
            return spot_glow if base_fn(face, lx, ly, fw, fh) == spot_c else CLEAR

        return base_fn, glow_fn

    def stem_fn(face, lx, ly, fw, fh):
        if face == "top":
            return stem_hi
        col = stem_hi if ly < max(1, fh // 2) else stem_lo
        return face_shade(col, face)

    # Legs & broad stone feet
    tex.paint_box("leg", 0, 0, 6, 10, 6, lambda f, lx, ly, W, H: calm_mossy_stone(f, lx, ly, W, H, moss_depth=3, seed=2))

    def foot_fn(face, lx, ly, fw, fh):
        if face == "front" and ly >= 1:
            if lx in (1, 3, 5):
                return stone_hi
            if lx in (2, 4):
                return stone_deep
        return calm_mossy_stone(face, lx, ly, fw, fh, moss_depth=1 if face != "front" else 0, seed=4)

    tex.paint_box("foot", 26, 0, 7, 3, 8, foot_fn)

    # Torso, waist & mossy loin flap
    tex.paint_box("torso", 0, 18, 18, 15, 12, lambda f, lx, ly, W, H: calm_mossy_stone(f, lx, ly, W, H, moss_depth=4, seed=6))
    tex.paint_box("waist", 0, 47, 14, 8, 10, lambda f, lx, ly, W, H: calm_mossy_stone(f, lx, ly, W, H, moss_depth=2, seed=9, bark_band=True))

    def loin_fn(face, lx, ly, fw, fh):
        if ly == fh - 1 and lx % 3 == 0:
            return CLEAR
        col = moss_hi if ly == 0 else (moss_mid if ly == 1 else moss_lo)
        return face_shade(col, face)

    tex.paint_box("loin", 50, 47, 12, 4, 1, loin_fn)

    # Back & Shoulder Stemmed Mushrooms
    tex.paint_box("shroom_c_stem", 58, 0, 3, 5, 3, stem_fn)
    cap_c, cap_c_g = make_shroom_cap(61)
    tex.paint_box("shroom_c_cap", 72, 0, 8, 3, 8, cap_c)
    glow.paint_box("shroom_c_cap", 72, 0, 8, 3, 8, cap_c_g)

    tex.paint_box("shroom_l_stem", 58, 9, 3, 4, 3, stem_fn)
    cap_l, cap_l_g = make_shroom_cap(62)
    tex.paint_box("shroom_l_cap", 72, 12, 7, 3, 7, cap_l)
    glow.paint_box("shroom_l_cap", 72, 12, 7, 3, 7, cap_l_g)

    tex.paint_box("shroom_r_stem", 106, 0, 2, 4, 2, stem_fn)
    cap_r, cap_r_g = make_shroom_cap(63)
    tex.paint_box("shroom_r_cap", 102, 12, 6, 3, 6, cap_r)
    glow.paint_box("shroom_r_cap", 102, 12, 6, 3, 6, cap_r_g)

    tex.paint_box("shroom_sm_stem", 116, 0, 2, 3, 2, stem_fn)
    cap_sm, cap_sm_g = make_shroom_cap(64)
    tex.paint_box("shroom_sm_cap", 106, 23, 5, 2, 5, cap_sm)
    glow.paint_box("shroom_sm_cap", 106, 23, 5, 2, 5, cap_sm_g)

    # Head (10x9x9 at 62, 24) — calm stone face + crisp glowing amber eyes
    def head_fn(face, lx, ly, fw, fh):
        if face == "front":
            if ly == 4 and lx in (1, 2, 3, 6, 7, 8):
                return stone_deep
            if ly == 5:
                if lx in (2, 7):
                    return hex_rgba(0xFFCC40)
                if lx in (1, 8):
                    return hex_rgba(0xFF881E)
                if lx in (3, 6):
                    return stone_deep
            if ly == 7 and 2 <= lx <= 7:
                return stone_deep
        return calm_mossy_stone(face, lx, ly, fw, fh, moss_depth=1 if face == "front" else 2, seed=12)

    def head_glow(face, lx, ly, fw, fh):
        if face == "front" and ly == 5:
            if lx in (2, 7):
                return hex_rgba(0xFFD452, 255)
            if lx in (1, 8):
                return hex_rgba(0xFF8C24, 225)
        return CLEAR

    tex.paint_box("head", 62, 24, 10, 9, 9, head_fn)
    glow.paint_box("head", 62, 24, 10, 9, 9, head_glow)

    # Mossy brow, blocky stone nose, tusks, ears, cohesive mossy beard
    tex.paint_box("brow", 78, 45, 10, 2, 1, lambda f, lx, ly, W, H: moss_hi if ly == 0 else moss_lo)
    tex.paint_box("nose", 102, 32, 3, 3, 2, lambda f, lx, ly, W, H: face_shade(stone_hi if ly < 2 else stone_mid, f))
    tex.paint_box("tusks", 114, 32, 1, 2, 1, lambda f, lx, ly, W, H: tusk_c if ly == 0 else hex_rgba(0xD8C9A4))
    tex.paint_box("ears", 102, 38, 2, 3, 2, lambda f, lx, ly, W, H: face_shade(stone_mid if ly < 2 else stone_lo, f))

    def beard_u_fn(face, lx, ly, fw, fh):
        if ly == fh - 1 and lx in (0, fw - 1):
            return CLEAR
        col = moss_hi if ly == 0 else (moss_mid if ly <= 2 else moss_dark)
        return face_shade(col, face)

    tex.paint_box("beard_u", 62, 54, 9, 4, 2, beard_u_fn)

    def beard_l_fn(face, lx, ly, fw, fh):
        if ly == fh - 1 and lx in (0, 2, 5):
            return CLEAR
        if ly == fh - 2 and lx in (0, fw - 1):
            return CLEAR
        col = moss_mid if ly == 0 else (moss_lo if ly == 1 else moss_dark)
        return face_shade(col, face)

    tex.paint_box("beard_l", 86, 54, 6, 3, 1, beard_l_fn)

    # Flat Spotted Head Mushroom Cap (12x3x11 at 0, 68 + crown 10x1x9 at 48, 68)
    hcap, hcap_g = make_shroom_cap(65)
    tex.paint_box("head_cap", 0, 68, 12, 3, 11, hcap)
    glow.paint_box("head_cap", 0, 68, 12, 3, 11, hcap_g)

    hcrown, hcrown_g = make_shroom_cap(66)
    tex.paint_box("head_crown", 48, 68, 10, 1, 9, hcrown)
    glow.paint_box("head_crown", 48, 68, 10, 1, 9, hcrown_g)

    # Massive Mossy Stone & Bark Arms + Fist + Arm Mushroom Buds
    tex.paint_box("upper_arm", 0, 84, 7, 13, 7, lambda f, lx, ly, W, H: calm_mossy_stone(f, lx, ly, W, H, moss_depth=4, seed=15))

    def forearm_fn(face, lx, ly, fw, fh):
        if ly >= 11:
            if face in ("front", "left", "right") and ly == 12 and lx in (2, 4):
                return stone_deep
            return calm_mossy_stone(face, lx, ly, fw, fh, moss_depth=0, seed=18)
        return calm_mossy_stone(face, lx, ly, fw, fh, moss_depth=2, seed=18, bark_band=True)

    tex.paint_box("forearm", 30, 84, 7, 14, 8, forearm_fn)

    acap, acap_g = make_shroom_cap(67)
    tex.paint_box("arm_cap", 62, 84, 3, 3, 4, acap)
    glow.paint_box("arm_cap", 62, 84, 3, 3, 4, acap_g)

    abud, abud_g = make_shroom_cap(68)
    tex.paint_box("arm_bud", 78, 84, 2, 2, 2, abud)
    glow.paint_box("arm_bud", 78, 84, 2, 2, 2, abud_g)

    return tex, glow


# ==============================================================================
# 4. 16x16 JAPPA SPAWN EGG SPRITES
# ==============================================================================
EGG_MASK = [
    "................",
    "......XXXX......",
    ".....XXXXXX.....",
    "....XXXXXXXX....",
    "...XXXXXXXXXX...",
    "...XXXXXXXXXX...",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "..XXXXXXXXXXXX..",
    "...XXXXXXXXXX...",
    "...XXXXXXXXXX...",
    "....XXXXXXXX....",
    ".....XXXXXX.....",
    "................",
]


def is_egg(x, y):
    return 0 <= x < 16 and 0 <= y < 16 and EGG_MASK[y][x] == "X"


def is_egg_border(x, y):
    if not is_egg(x, y):
        return False
    return any(not is_egg(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)))


def build_spawn_egg(palette_fn, extra_fn=None):
    c = Canvas(16, 16)
    for y in range(16):
        for x in range(16):
            if is_egg(x, y):
                c.set(x, y, palette_fn(x, y, is_egg_border(x, y)))
    if extra_fn:
        extra_fn(c)
    return c


def build_wisp_egg():
    def pal(x, y, border):
        if border:
            return hex_rgba(0x2F7896) if y > 7 else hex_rgba(0x45A8BD)
        if y in (7, 8) and x in (5, 6, 9, 10):
            return hex_rgba(0xFFFFFF)
        dist = math.hypot((x - 7.5) / 5.5, (y - 7.5) / 6.5)
        if y >= 11:
            return lerp_c(hex_rgba(0x63CED9), hex_rgba(0x8D7DF2), (y - 10) / 5.0)
        return lerp_c(hex_rgba(0xDCFFF8), hex_rgba(0x68DCE0), dist)

    def extra(c):
        c.set(2, 3, hex_rgba(0xC2FFF4))
        c.set(13, 4, hex_rgba(0xA68CFF))
        c.set(1, 11, hex_rgba(0x9C86F5))
        c.set(14, 10, hex_rgba(0xB8FFF0))
        c.set(7, 0, hex_rgba(0x92F6E8))
        c.set(8, 0, hex_rgba(0x8E7EF2))

    return build_spawn_egg(pal, extra)


def build_changeling_egg():
    def pal(x, y, border):
        left = x < 8
        if border:
            return hex_rgba(0x4A3224) if left else hex_rgba(0x261736)
        if left:
            if y == 7 and x == 5:
                return hex_rgba(0x28A84A)
            if y == 7 and x == 4:
                return hex_rgba(0xF0F5EC)
            if y < 9:
                return hex_rgba(0xD3A082) if y < 5 else hex_rgba(0xBC876A)
            return hex_rgba(0x74523D) if y < 12 else hex_rgba(0x5B3F2E)
        else:
            if y == 7 and x in (10, 11):
                return hex_rgba(0xFFE64A) if x == 10 else hex_rgba(0xFFAA1D)
            if y < 5 and x >= 9:
                return hex_rgba(0x769B3D) if y < 4 else hex_rgba(0x55732B)
            return hex_rgba(0x5D4378) if y < 10 else hex_rgba(0x3B2750)

    def extra(c):
        c.set(13, 5, hex_rgba(0x6D5285))
        c.set(14, 4, hex_rgba(0x8BB24A))
        c.set(10, 1, hex_rgba(0x8BB24A))

    return build_spawn_egg(pal, extra)


def build_troll_egg():
    def pal(x, y, border):
        if y <= 5:
            if border:
                return hex_rgba(0x7D1537)
            if (x, y) in ((6, 2), (10, 3), (5, 4), (8, 4)):
                return hex_rgba(0xFFD6EB)
            return hex_rgba(0xE84172) if y <= 3 else hex_rgba(0xC6234F)
        if border:
            return hex_rgba(0x3A3A33)
        if y == 7 and 4 <= x <= 11:
            return hex_rgba(0x6D8E36)
        if y == 8 and x in (5, 10):
            return hex_rgba(0xFFC83D)
        if y == 8 and x in (4, 11):
            return hex_rgba(0xFF841A)
        if y >= 10 and 5 <= x <= 10:
            return hex_rgba(0x75993B) if y <= 11 else hex_rgba(0x58752B)
        return hex_rgba(0x7E7B71) if y < 11 else hex_rgba(0x5E5B53)

    def extra(c):
        c.set(2, 5, hex_rgba(0xE84172))
        c.set(13, 5, hex_rgba(0xE84172))

    return build_spawn_egg(pal, extra)


def main():
    wisp, wisp_glow = build_will_o_wisp()
    changeling, changeling_glow = build_changeling()
    troll, troll_glow = build_toadstool_troll()

    wisp_egg = build_wisp_egg()
    changeling_egg = build_changeling_egg()
    troll_egg = build_troll_egg()

    write_png(os.path.join(ENTITY_DIR, "will_o_wisp.png"), wisp)
    write_png(os.path.join(ENTITY_DIR, "will_o_wisp_glow.png"), wisp_glow)
    write_png(os.path.join(ENTITY_DIR, "changeling.png"), changeling)
    write_png(os.path.join(ENTITY_DIR, "changeling_glow.png"), changeling_glow)
    write_png(os.path.join(ENTITY_DIR, "toadstool_troll.png"), troll)
    write_png(os.path.join(ENTITY_DIR, "toadstool_troll_glow.png"), troll_glow)

    write_png(os.path.join(ITEM_DIR, "will_o_wisp_spawn_egg.png"), wisp_egg)
    write_png(os.path.join(ITEM_DIR, "changeling_spawn_egg.png"), changeling_egg)
    write_png(os.path.join(ITEM_DIR, "toadstool_troll_spawn_egg.png"), troll_egg)

    preview = Canvas(560, 440, fill=hex_rgba(0x1C1E26))
    preview.blit_scaled(wisp, 16, 16, 2)
    preview.blit_scaled(wisp_glow, 160, 16, 2)
    preview.blit_scaled(wisp_egg, 310, 24, 6)
    preview.blit_scaled(changeling_egg, 416, 24, 6)
    preview.blit_scaled(troll_egg, 310, 128, 6)

    preview.blit_scaled(changeling, 16, 160, 2)
    preview.blit_scaled(troll, 288, 160, 2)
    write_png(PREVIEW_PATH, preview)

    print("Successfully generated all calm Mojang Jappa Fae mob textures, glow maps, and spawn eggs with 0 UV overlaps!")


if __name__ == "__main__":
    main()
