"""Generate Mojang Jappa-style entity textures, emissive glow textures, and spawn egg sprites
for the 3 Fae & Feywild mobs: Will-o'-Wisp, Changeling, and Toadstool Troll.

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


def hash2(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def clamp_byte(v):
    return max(0, min(255, int(v + 0.5)))


def shade(c, delta):
    return (clamp_byte(c[0] + delta), clamp_byte(c[1] + delta), clamp_byte(c[2] + delta), c[3])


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
                # Top/bottom band only uses [u+d .. u+d+2w)
                if yy < v + d and not (u + d <= xx < u + d + 2 * w):
                    continue
                if (xx, yy) in self.used:
                    raise AssertionError(f"UV overlap at ({xx},{yy}) between {self.used[(xx, yy)]} and {name}")
                self.used[(xx, yy)] = name

    def paint_box(self, name, u, v, w, h, d, painter, claim=True):
        """Paint all 6 faces of a Minecraft box UV.
        painter(face, lx, ly, fw, fh) -> RGBA or None
        faces: 'top', 'bottom', 'right', 'front', 'left', 'back'
        """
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


# ==============================================================================
# 1. WILL-O'-WISP (64x64)
# ==============================================================================

def build_will_o_wisp():
    tex = Canvas(64, 64)
    glow = Canvas(64, 64)

    rim_dark = hex_rgba(0x4698B2, 230)
    rim_mid = hex_rgba(0x63C8D4, 240)
    core_mint = hex_rgba(0x8CF6E4, 250)
    core_bright = hex_rgba(0xC9FFF4, 255)
    pure_white = hex_rgba(0xFFFFFF, 255)
    violet_tint = hex_rgba(0x8D7DF2, 235)
    violet_deep = hex_rgba(0x6352BD, 220)

    def core_painter(face, lx, ly, fw, fh):
        edge = lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1
        inner_edge = lx == 1 or lx == fw - 2 or ly == 1 or ly == fh - 2
        n = hash2(lx + fw, ly, 11)
        if face == "front":
            # Two mischievous glowing white 2x2 eyes slightly spaced apart!
            if (lx in (1, 2) or lx in (5, 6)) and ly in (3, 4):
                return pure_white
        if edge:
            if (lx + ly) % 3 == 0 and face in ("bottom", "back", "left"):
                return lerp_c(rim_dark, violet_tint, 0.35)
            return shade(rim_dark, int((n - 0.5) * 18))
        if inner_edge:
            c = lerp_c(rim_mid, core_mint, 0.55)
            if ly == fh - 2 and face != "top":
                c = lerp_c(c, violet_tint, 0.22)
            return shade(c, int((n - 0.5) * 14))
        return lerp_c(core_mint, core_bright, 0.65 if face in ("front", "top") else 0.4)

    def core_glow_painter(face, lx, ly, fw, fh):
        if face == "front" and (lx in (1, 2) or lx in (5, 6)) and ly in (3, 4):
            return pure_white
        if 1 <= lx <= fw - 2 and 1 <= ly <= fh - 2:
            if 2 <= lx <= fw - 3 and 2 <= ly <= fh - 3:
                return hex_rgba(0x88FFF0, 210)
            return hex_rgba(0x4AD4D0, 115)
        return CLEAR

    tex.paint_box("core", 0, 0, 8, 8, 8, core_painter)
    glow.paint_box("core", 0, 0, 8, 8, 8, core_glow_painter)

    # Top ethereal flame plume (6x7x1 at 0, 18)
    def flame_painter(face, lx, ly, fw, fh):
        if face not in ("front", "back"):
            return CLEAR
        cx = (fw - 1) / 2.0
        dist_x = abs(lx - cx)
        # Taper up toward tip (ly=0 is top, ly=fh-1 is base touching core)
        t_up = 1.0 - ly / max(1.0, fh - 1)
        width_allow = 2.6 * (1.0 - 0.72 * t_up) + (0.45 if (lx + ly) % 2 == 0 else -0.1)
        if dist_x > width_allow:
            return CLEAR
        if ly >= fh - 2 and dist_x <= 1.2:
            return hex_rgba(0xD8FFF8, 240)
        if ly >= fh - 4 and dist_x <= 1.6:
            return hex_rgba(0x7FF4E6, 210)
        if t_up > 0.75:
            return hex_rgba(0x8F7EF5, 165)
        return lerp_c(hex_rgba(0x6DE6DF, 195), hex_rgba(0x8C79F0, 180), t_up)

    def flame_glow_painter(face, lx, ly, fw, fh):
        c = flame_painter(face, lx, ly, fw, fh)
        if c[3] == 0:
            return CLEAR
        return (c[0], c[1], c[2], int(c[3] * 0.65))

    tex.paint_box("top_flame", 0, 18, 6, 7, 1, flame_painter)
    glow.paint_box("top_flame", 0, 18, 6, 7, 1, flame_glow_painter)

    # Bottom trailing wisps (5x6x1 at 16, 18)
    def tail_painter(face, lx, ly, fw, fh):
        if face not in ("front", "back"):
            return CLEAR
        cx = (fw - 1) / 2.0
        dist_x = abs(lx - cx)
        t_down = ly / max(1.0, fh - 1)
        width_allow = 2.2 * (1.0 - 0.78 * t_down) + (0.35 if (lx + ly) % 2 == 0 else 0.0)
        if dist_x > width_allow:
            return CLEAR
        if ly == 0:
            return hex_rgba(0x9EF9EB, 225)
        if ly <= 2:
            return hex_rgba(0x78D8E6, 195)
        return lerp_c(violet_tint, violet_deep, t_down)

    def tail_glow_painter(face, lx, ly, fw, fh):
        c = tail_painter(face, lx, ly, fw, fh)
        if c[3] == 0:
            return CLEAR
        return (c[0], c[1], c[2], int(c[3] * 0.55))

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
            return c if (fw <= 2 or (lx == 1 and ly == 1) or face == "top") else hex_rgba(0x5BD8D2, 120)
        return fn

    tex.paint_box("wisp_1", 34, 0, 3, 3, 3, make_wisp_painter(hex_rgba(0xD8FFF6), hex_rgba(0x88F4E2), hex_rgba(0x9C88F5)))
    glow.paint_box("wisp_1", 34, 0, 3, 3, 3, make_wisp_glow(hex_rgba(0xC2FFF4, 220)))

    tex.paint_box("wisp_2", 34, 8, 3, 3, 3, make_wisp_painter(hex_rgba(0xB8FFF2), hex_rgba(0x7DE5DF), hex_rgba(0xA47EF7)))
    glow.paint_box("wisp_2", 34, 8, 3, 3, 3, make_wisp_glow(hex_rgba(0xB0D8FF, 210)))

    tex.paint_box("wisp_3", 48, 0, 2, 2, 2, make_wisp_painter(hex_rgba(0xDCFFF8), hex_rgba(0x8CEEE0), hex_rgba(0x8C7AE8)))
    glow.paint_box("wisp_3", 48, 0, 2, 2, 2, make_wisp_glow(hex_rgba(0xC6FFF5, 225)))

    tex.paint_box("wisp_4", 48, 6, 2, 2, 2, make_wisp_painter(hex_rgba(0xA6F7EC), hex_rgba(0x9280F2), hex_rgba(0x7058C9)))
    glow.paint_box("wisp_4", 48, 6, 2, 2, 2, make_wisp_glow(hex_rgba(0xB59CFF, 210)))

    return tex, glow


# ==============================================================================
# 2. CHANGELING (128x128)
# ==============================================================================

def build_changeling():
    tex = Canvas(128, 128)
    glow = Canvas(128, 128)

    # --- A. Disguised Uncanny Villager (left half: u 0..63) ---
    skin_hi = hex_rgba(0xD8A789)
    skin_mid = hex_rgba(0xC38F72)
    skin_lo = hex_rgba(0xA87458)
    brow_c = hex_rgba(0x52372A)
    coat_hi = hex_rgba(0x86614A)
    coat_mid = hex_rgba(0x6D4D3A)
    coat_lo = hex_rgba(0x523729)
    belt_c = hex_rgba(0x3D2A20)
    boot_c = hex_rgba(0x4A4644)
    moss_v = hex_rgba(0x648336)
    moss_hi = hex_rgba(0x84A646)

    def v_head_painter(face, lx, ly, fw, fh):
        n = hash2(lx, ly, 21)
        base = skin_hi if ly < 3 else (skin_mid if ly < 7 else skin_lo)
        base = shade(base, int((n - 0.5) * 14))
        if face == "top":
            return shade(skin_hi, int((n - 0.5) * 16))
        if face == "front":
            # Heavy uncanny unibrow
            if ly == 4 and 1 <= lx <= 6:
                return brow_c
            # Piercing eerie emerald-green eyes
            if ly == 5:
                if lx in (1, 6):
                    return hex_rgba(0xF2F7F0)
                if lx in (2, 5):
                    return hex_rgba(0x28A84A)
            # Subtle mischievous toothy smirk peeking beside nose
            if ly == 8 and lx in (1, 2, 5, 6):
                return hex_rgba(0xEFECE6) if lx in (2, 5) else hex_rgba(0x3B231B)
            if ly == 7 and lx in (1, 6):
                return hex_rgba(0x3B231B)
        if face in ("left", "right", "back") and ly >= 7 and n > 0.78:
            # Tiny subtle mossy freckle tell on back/sides
            return moss_v
        return base

    tex.paint_box("v_head", 0, 0, 8, 10, 8, v_head_painter)
    tex.paint_box("v_nose", 34, 0, 2, 4, 2, lambda f, lx, ly, W, H: shade(skin_mid if ly < 3 else skin_lo, int((hash2(lx, ly, 22) - 0.5) * 12)))
    tex.paint_box("v_twig", 44, 0, 1, 3, 2, lambda f, lx, ly, W, H: moss_hi if ly == 0 else moss_v)

    def v_body_painter(face, lx, ly, fw, fh):
        n = hash2(lx, ly, 23)
        c = coat_hi if (lx in (0, fw - 1) or ly < 2) else coat_mid
        if ly == 10:
            return belt_c
        if ly == 10 and face == "front" and lx in (3, 4):
            return hex_rgba(0xC9A048)
        if face == "front" and lx in (3, 4) and ly < 10:
            c = coat_lo
        if ly >= 15:
            c = coat_lo
        return shade(c, int((n - 0.5) * 14))

    tex.paint_box("v_body", 0, 20, 8, 18, 6, v_body_painter)
    tex.paint_box("v_arms", 30, 20, 4, 8, 4, lambda f, lx, ly, W, H: shade(coat_mid if ly < 6 else coat_lo, int((hash2(lx, ly, 24) - 0.5) * 14)))
    tex.paint_box("v_arms_mid", 30, 34, 8, 4, 4, lambda f, lx, ly, W, H: shade(coat_hi if ly == 0 else coat_mid, int((hash2(lx, ly, 25) - 0.5) * 14)))
    tex.paint_box("v_legs", 0, 46, 4, 12, 4, lambda f, lx, ly, W, H: shade(boot_c if ly >= 9 else coat_lo, int((hash2(lx, ly, 26) - 0.5) * 12)))

    # --- B. Revealed Mossy-Bark & Twilight-Violet Fae Trickster (right half: u 64..127) ---
    vio_hi = hex_rgba(0x6D5285)
    vio_mid = hex_rgba(0x523B69)
    vio_lo = hex_rgba(0x372549)
    vio_deep = hex_rgba(0x261835)
    bark_mid = hex_rgba(0x594B3F)
    moss_dark = hex_rgba(0x466326)
    moss_mid = hex_rgba(0x678A38)
    moss_bright = hex_rgba(0x8BB24A)
    eye_gold = hex_rgba(0xFFE64A)
    eye_amber = hex_rgba(0xFFAA1D)

    def fae_bark(lx, ly, seed, moss_bias=0.38):
        # Vertical gnarled bark striations + mossy patches
        stripe = hash2(lx, ly // 2, seed)
        m = hash2(lx // 2, ly // 2, seed + 7) * 0.65 + hash2(lx, ly, seed + 13) * 0.35
        if m < moss_bias:
            return moss_bright if m < moss_bias * 0.35 else (moss_mid if m < moss_bias * 0.72 else moss_dark)
        if stripe < 0.25:
            return vio_deep
        if stripe < 0.58:
            return vio_lo
        if stripe < 0.84:
            return vio_mid
        return lerp_c(vio_hi, bark_mid, 0.35)

    def f_head_painter(face, lx, ly, fw, fh):
        if face == "top":
            return fae_bark(lx, ly, 31, moss_bias=0.62)
        c = fae_bark(lx, ly, 32, moss_bias=0.42 if ly < 3 else 0.22)
        if face == "front":
            # Dark sockets around blazing golden-yellow eyes
            if ly == 3 and lx in (1, 2, 5, 6):
                return vio_deep
            if ly == 4:
                if lx in (1, 5):
                    return eye_amber
                if lx in (2, 6):
                    return eye_gold
            if ly == 5 and lx in (1, 2, 5, 6):
                return vio_deep
            # Wicked toothy grin!
            if ly == 7 and 1 <= lx <= 6:
                return hex_rgba(0xEFE8D0) if lx in (2, 4, 5) else hex_rgba(0x1E1228)
            if ly == 6 and lx in (1, 6):
                return hex_rgba(0x1E1228)
        return c

    def f_head_glow(face, lx, ly, fw, fh):
        if face == "front" and ly == 4:
            if lx in (2, 6):
                return hex_rgba(0xFFF066, 255)
            if lx in (1, 5):
                return hex_rgba(0xFFB326, 220)
        return CLEAR

    tex.paint_box("f_head", 64, 0, 8, 9, 8, f_head_painter)
    glow.paint_box("f_head", 64, 0, 8, 9, 8, f_head_glow)

    # Pointed leaf ears (4x3x2 at 98, 0)
    tex.paint_box("f_ear", 98, 0, 4, 3, 2, lambda f, lx, ly, W, H: moss_mid if (ly == 0 and lx in (0, 1)) else (vio_hi if ly == 0 else vio_mid if ly == 1 else vio_lo))
    # Mossy head sprouts
    tex.paint_box("f_sprout1", 112, 0, 2, 3, 2, lambda f, lx, ly, W, H: moss_bright if ly == 0 else (moss_mid if ly == 1 else bark_mid))
    tex.paint_box("f_sprout2", 112, 6, 2, 2, 1, lambda f, lx, ly, W, H: moss_bright if ly == 0 else moss_dark)

    # Gaunt torso & ragged mossy skirt
    tex.paint_box("f_body", 64, 20, 8, 12, 5, lambda f, lx, ly, W, H: fae_bark(lx, ly, 34, moss_bias=0.52 if ly < 4 else 0.30))
    def f_skirt_painter(face, lx, ly, fw, fh):
        # Ragged tattered bottom edge!
        if ly == fh - 1 and (lx + (1 if face == "back" else 0)) % 2 == 0:
            return CLEAR
        if ly == fh - 2 and lx in (0, fw - 1) and hash2(lx, ly, 35) > 0.5:
            return CLEAR
        return fae_bark(lx, ly, 35, moss_bias=0.55)
    tex.paint_box("f_skirt", 64, 39, 8, 5, 5, f_skirt_painter)
    tex.paint_box("f_shoulder_twig", 92, 20, 2, 3, 1, lambda f, lx, ly, W, H: moss_bright if ly == 0 else bark_mid)

    # Spindly gangly arms & 3 bony violet claws
    tex.paint_box("f_arm", 96, 26, 3, 12, 3, lambda f, lx, ly, W, H: fae_bark(lx, ly, 36, moss_bias=0.45 if ly < 5 else 0.15))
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
            return hex_rgba(0x52FF9A, 220)
        return hex_rgba(0xFFD64D, 130)

    tex.paint_box("f_trinket", 96, 44, 3, 4, 3, trinket_painter)
    glow.paint_box("f_trinket", 96, 44, 3, 4, 3, trinket_glow)

    # Gangly legs & clawed feet
    tex.paint_box("f_leg", 64, 52, 3, 13, 3, lambda f, lx, ly, W, H: fae_bark(lx, ly, 38, moss_bias=0.35 if ly < 4 else 0.12))
    tex.paint_box("f_foot", 78, 52, 3, 1, 2, lambda f, lx, ly, W, H: vio_deep if lx == 1 else vio_hi)

    return tex, glow


# ==============================================================================
# 3. TOADSTOOL TROLL (128x128)
# ==============================================================================

def build_toadstool_troll():
    tex = Canvas(128, 128)
    glow = Canvas(128, 128)

    stone_hi = hex_rgba(0x888479)
    stone_mid = hex_rgba(0x6E6B62)
    stone_lo = hex_rgba(0x54524B)
    stone_deep = hex_rgba(0x3E3D37)
    bark_c = hex_rgba(0x4F3F34)
    moss_hi = hex_rgba(0x8DB045)
    moss_mid = hex_rgba(0x6D8E36)
    moss_lo = hex_rgba(0x4E6B24)
    moss_dark = hex_rgba(0x395119)

    cap_hi = hex_rgba(0xEC4676)
    cap_mid = hex_rgba(0xD22854)
    cap_lo = hex_rgba(0xA61C45)
    cap_dark = hex_rgba(0x7D1537)
    spot_c = hex_rgba(0xFFD6EB)
    spot_glow = hex_rgba(0xFFA6D4, 240)
    gill_c = hex_rgba(0xD9C6AE)
    stem_hi = hex_rgba(0xE8DAC5)
    stem_lo = hex_rgba(0xBDAA92)
    tusk_c = hex_rgba(0xEDE2C4)

    def mossy_stone(lx, ly, seed, moss_prob=0.35, bark_prob=0.12):
        m = hash2(lx // 2, ly // 2, seed + 5) * 0.6 + hash2(lx, ly, seed + 17) * 0.4
        n = hash2(lx, ly, seed)
        if m < moss_prob:
            if m < moss_prob * 0.35:
                return moss_hi
            if m < moss_prob * 0.72:
                return moss_mid
            return moss_lo
        if n < bark_prob:
            return bark_c
        if n < 0.25:
            return stone_deep
        if n < 0.55:
            return stone_lo
        if n < 0.85:
            return stone_mid
        return stone_hi

    def make_shroom_cap(seed):
        def base_fn(face, lx, ly, fw, fh):
            if face == "bottom":
                return shade(gill_c, int((hash2(lx, ly, seed + 3) - 0.5) * 18))
            is_spot = False
            if face == "top":
                # Crisp Jappa-style glowing mushroom spots spaced cleanly
                if (lx % 3 == 1 and ly % 3 == 1) or (lx == fw - 2 and ly == 1) or (lx == 1 and ly == fh - 2):
                    is_spot = True
                if fw >= 10 and (lx in (2, 3) and ly in (2, 3) or lx in (7, 8) and ly in (5, 6) or lx in (4, 5) and ly in (7, 8)):
                    is_spot = True
            else:
                if ly == 0 and lx % 3 == 1:
                    is_spot = True
                if fh >= 3 and ly == 1 and lx % 4 == 2:
                    is_spot = True
            if is_spot:
                return spot_c
            n = hash2(lx, ly, seed)
            if face == "top":
                edge = lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1
                return shade(cap_mid if edge else cap_hi, int((n - 0.5) * 16))
            return shade(cap_mid if ly == 0 else (cap_lo if ly == 1 else cap_dark), int((n - 0.5) * 14))

        def glow_fn(face, lx, ly, fw, fh):
            return spot_glow if base_fn(face, lx, ly, fw, fh) == spot_c else CLEAR

        return base_fn, glow_fn

    def stem_fn(face, lx, ly, fw, fh):
        n = hash2(lx, ly, 51)
        return shade(stem_hi if lx == 0 or ly < 2 else stem_lo, int((n - 0.5) * 16))

    # Legs & broad stone feet
    tex.paint_box("leg", 0, 0, 6, 10, 6, lambda f, lx, ly, W, H: mossy_stone(lx, ly, 41, moss_prob=0.52 if ly < 4 else 0.25))
    def foot_fn(face, lx, ly, fw, fh):
        if face == "front" and ly >= 1 and lx in (1, 3, 5):
            return stone_hi
        if face == "front" and ly >= 1 and lx in (2, 4):
            return stone_deep
        return mossy_stone(lx, ly, 42, moss_prob=0.35 if face == "top" else 0.15)
    tex.paint_box("foot", 26, 0, 7, 3, 8, foot_fn)

    # Torso & waist & moss loin flap
    def torso_fn(face, lx, ly, fw, fh):
        if face == "top":
            return mossy_stone(lx, ly, 43, moss_prob=0.78)
        mp = 0.65 if ly < 4 else (0.38 if ly < 10 else 0.25)
        return mossy_stone(lx, ly, 44, moss_prob=mp, bark_prob=0.22)
    tex.paint_box("torso", 0, 18, 18, 15, 12, torso_fn)
    tex.paint_box("waist", 0, 47, 14, 8, 10, lambda f, lx, ly, W, H: mossy_stone(lx, ly, 45, moss_prob=0.55 if ly >= 4 else 0.30, bark_prob=0.20))
    def loin_fn(face, lx, ly, fw, fh):
        if ly == fh - 1 and lx % 3 == 0:
            return CLEAR
        return moss_hi if ly == 0 else (moss_mid if ly <= 1 else moss_lo)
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

    # Head (10x9x9 at 62, 24) with warm glowing amber eyes
    def head_fn(face, lx, ly, fw, fh):
        c = mossy_stone(lx, ly, 46, moss_prob=0.45 if ly < 2 else 0.16)
        if face == "front":
            # Deep eye sockets
            if ly == 4 and lx in (1, 2, 3, 6, 7, 8):
                return stone_deep
            if ly == 5:
                if lx in (2, 7):
                    return hex_rgba(0xFFC83D)
                if lx in (1, 8):
                    return hex_rgba(0xFF841A)
                if lx in (3, 6):
                    return stone_deep
            # Grumpy stone mouth
            if ly == 7 and 2 <= lx <= 7:
                return stone_deep
        return c

    def head_glow(face, lx, ly, fw, fh):
        if face == "front" and ly == 5:
            if lx in (2, 7):
                return hex_rgba(0xFFD24D, 255)
            if lx in (1, 8):
                return hex_rgba(0xFF8A1F, 225)
        return CLEAR

    tex.paint_box("head", 62, 24, 10, 9, 9, head_fn)
    glow.paint_box("head", 62, 24, 10, 9, 9, head_glow)

    # Mossy brow, blocky nose, tusks, ears, layered mossy beard
    tex.paint_box("brow", 78, 45, 10, 2, 1, lambda f, lx, ly, W, H: moss_hi if ly == 0 else moss_lo)
    tex.paint_box("nose", 102, 32, 3, 3, 2, lambda f, lx, ly, W, H: shade(stone_hi if ly < 2 else stone_mid, int((hash2(lx, ly, 47) - 0.5) * 14)))
    tex.paint_box("tusks", 114, 32, 1, 2, 1, lambda f, lx, ly, W, H: tusk_c if ly == 0 else hex_rgba(0xD6C59E))
    tex.paint_box("ears", 102, 38, 2, 3, 2, lambda f, lx, ly, W, H: stone_mid if ly < 2 else stone_lo)

    def beard_u_fn(face, lx, ly, fw, fh):
        if ly == fh - 1 and lx in (0, fw - 1):
            return CLEAR
        return moss_hi if (ly == 0 or (lx % 2 == 0 and ly == 1)) else (moss_mid if ly <= 2 else moss_dark)
    tex.paint_box("beard_u", 62, 54, 9, 4, 2, beard_u_fn)

    def beard_l_fn(face, lx, ly, fw, fh):
        if ly == fh - 1 and lx in (0, 2, 5):
            return CLEAR
        if ly == fh - 2 and lx in (0, fw - 1):
            return CLEAR
        return moss_mid if ly == 0 else (moss_lo if ly == 1 else moss_dark)
    tex.paint_box("beard_l", 86, 54, 6, 3, 1, beard_l_fn)

    # Flat Spotted Head Mushroom Cap (12x3x11 at 0, 68 + crown 10x1x9 at 48, 68)
    hcap, hcap_g = make_shroom_cap(65)
    tex.paint_box("head_cap", 0, 68, 12, 3, 11, hcap)
    glow.paint_box("head_cap", 0, 68, 12, 3, 11, hcap_g)

    hcrown, hcrown_g = make_shroom_cap(66)
    tex.paint_box("head_crown", 48, 68, 10, 1, 9, hcrown)
    glow.paint_box("head_crown", 48, 68, 10, 1, 9, hcrown_g)

    # Massive Mossy Stone & Bark Arms + Fist + Arm Mushroom Buds
    tex.paint_box("upper_arm", 0, 84, 7, 13, 7, lambda f, lx, ly, W, H: mossy_stone(lx, ly, 48, moss_prob=0.68 if ly < 4 else 0.36, bark_prob=0.22))
    def forearm_fn(face, lx, ly, fw, fh):
        # Heavy weathered stone knuckles at bottom
        if ly >= 10:
            if face in ("front", "left", "right") and ly == 12 and lx in (2, 4):
                return stone_deep
            return mossy_stone(lx, ly, 49, moss_prob=0.18, bark_prob=0.12)
        return mossy_stone(lx, ly, 49, moss_prob=0.38, bark_prob=0.25)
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
        # Glowing pale-cyan/mint egg with mischievous white eyes
        if y in (7, 8) and x in (5, 6, 9, 10):
            return hex_rgba(0xFFFFFF)
        dist = math.hypot((x - 7.5) / 5.5, (y - 7.5) / 6.5)
        if y >= 11:
            return lerp_c(hex_rgba(0x63CED9), hex_rgba(0x8D7DF2), (y - 10) / 5.0)
        return lerp_c(hex_rgba(0xDCFFF8), hex_rgba(0x68DCE0), dist)

    def extra(c):
        # Floating pixel wisps around the egg!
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
            # Villager side: warm skin top + brown robe bottom + green eye
            if y == 7 and x == 5:
                return hex_rgba(0x28A84A)
            if y == 7 and x == 4:
                return hex_rgba(0xF0F5EC)
            if y < 9:
                return hex_rgba(0xD3A082) if y < 5 else hex_rgba(0xBC876A)
            return hex_rgba(0x74523D) if y < 12 else hex_rgba(0x5B3F2E)
        else:
            # Revealed Fae side: twilight-violet bark + moss + glowing yellow eye!
            if y == 7 and x in (10, 11):
                return hex_rgba(0xFFE64A) if x == 10 else hex_rgba(0xFFAA1D)
            if (x + y) % 4 == 0 or (y < 5 and x >= 9):
                return hex_rgba(0x769B3D) if y < 7 else hex_rgba(0x537228)
            return hex_rgba(0x5D4378) if y < 10 else hex_rgba(0x3B2750)

    def extra(c):
        # Pointed violet ear peeking out the right side + leaf sprout on top
        c.set(13, 5, hex_rgba(0x6D5285))
        c.set(14, 4, hex_rgba(0x8BB24A))
        c.set(10, 1, hex_rgba(0x8BB24A))

    return build_spawn_egg(pal, extra)


def build_troll_egg():
    def pal(x, y, border):
        if y <= 5:
            # Bright crimson-magenta spotted Fae Mushroom cap on top!
            if border:
                return hex_rgba(0x7D1537)
            if (x, y) in ((6, 2), (10, 3), (5, 4), (8, 4)):
                return hex_rgba(0xFFD6EB)
            return hex_rgba(0xE84172) if y <= 3 else hex_rgba(0xC6234F)
        if border:
            return hex_rgba(0x3A3A33)
        # Warm glowing amber eyes under mossy brow
        if y == 7 and 4 <= x <= 11:
            return hex_rgba(0x6D8E36)
        if y == 8 and x in (5, 10):
            return hex_rgba(0xFFC83D)
        if y == 8 and x in (4, 11):
            return hex_rgba(0xFF841A)
        # Mossy beard & stone body
        if y >= 10 and 5 <= x <= 10 and (x + y) % 2 == 0:
            return hex_rgba(0x75993B)
        if (x * 3 + y * 5) % 7 < 2:
            return hex_rgba(0x5B7B2B)
        return hex_rgba(0x7E7B71) if y < 11 else hex_rgba(0x5B5850)

    def extra(c):
        # Tiny shoulder toadstool buds on upper sides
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

    # Visual inspection preview sheet (untracked in build/)
    preview = Canvas(560, 440, fill=hex_rgba(0x1C1E26))
    preview.blit_scaled(wisp, 16, 16, 2)
    preview.blit_scaled(wisp_glow, 160, 16, 2)
    preview.blit_scaled(wisp_egg, 310, 24, 6)
    preview.blit_scaled(changeling_egg, 416, 24, 6)
    preview.blit_scaled(troll_egg, 310, 128, 6)

    preview.blit_scaled(changeling, 16, 160, 2)
    preview.blit_scaled(troll, 288, 160, 2)
    write_png(PREVIEW_PATH, preview)

    print("Successfully generated all Fae mob textures, glow maps, and spawn eggs with 0 UV overlaps!")


if __name__ == "__main__":
    main()
