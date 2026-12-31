"""Generate Mojang Jappa-style 128x128 entity textures and emissive glow maps for the
Hogfire Air Force aircraft and ordnance:
  - Cow Carpet Bomber (cow_bomber.png + cow_bomber_glow.png)
  - Chicken Interceptor (chicken_interceptor.png + chicken_interceptor_glow.png)
  - Horse Minigun Gunship (horse_gunship.png + horse_gunship_glow.png)
  - Wool Fighter (wool_fighter.png + wool_fighter_glow.png)
  - Air Force Bomb (air_force_bomb.png, 64x64)
  - Interceptor Bolt (interceptor_bolt.png, 32x32)

Strictly verifies 0 UV overlaps across every box in AirForceModel.java,
AirForceBombRenderer.java, and InterceptorBoltRenderer.java.

Usage:
    python tools/sprites/build_airforce_tex.py
"""
import os
import struct
import zlib

ROOT = os.path.normpath(os.path.join(os.path.dirname(__file__), "..", ".."))
ENTITY_DIR = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures", "entity", "hogfire")
PREVIEW_PATH = os.path.join(ROOT, "build", "airforce_tex_preview.png")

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


# Shared Jappa material painters
def riveted_aluminum(face, lx, ly, fw, fh, seed=100, red_accent=False):
    alu_hi = hex_rgba(0xDCE2E8)
    alu_mid = hex_rgba(0xBDC6CF)
    alu_lo = hex_rgba(0x949FA9)
    alu_seam = hex_rgba(0x6D7782)
    red_hi = hex_rgba(0xD8423A)
    red_lo = hex_rgba(0xA42724)
    n = hash2(lx, ly, seed)

    edge = lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1
    if red_accent and face in ("top", "bottom") and (ly == 1 or (fw >= 8 and lx >= fw - 3 and 1 <= ly <= fh - 2)):
        return shade(red_hi if ly < fh // 2 else red_lo, int((n - 0.5) * 14))
    if edge:
        return shade(alu_seam if (lx == fw - 1 or ly == fh - 1) else alu_lo, int((n - 0.5) * 10))
    # Panel seam lines & rivets
    if fw >= 8 and lx == fw // 2:
        return alu_seam
    if (lx in (1, fw - 2)) and (ly in (1, fh - 2)):
        return alu_seam
    if face == "top":
        return shade(alu_hi if ly < fh // 2 else alu_mid, int((n - 0.5) * 12))
    if face == "bottom":
        return shade(alu_lo, int((n - 0.5) * 12))
    return shade(alu_mid if ly == 0 else alu_lo, int((n - 0.5) * 12))


def leather_strap(face, lx, ly, fw, fh, seed=200):
    hi = hex_rgba(0x7D4F30)
    mid = hex_rgba(0x5E3921)
    lo = hex_rgba(0x412615)
    brass = hex_rgba(0xD8A842)
    n = hash2(lx, ly, seed)
    if face in ("left", "right", "top") and lx == fw // 2 and ly == fh // 2:
        return brass
    if lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1:
        return shade(lo, int((n - 0.5) * 10))
    return shade(hi if face == "top" else mid, int((n - 0.5) * 14))


def gunmetal(face, lx, ly, fw, fh, seed=300):
    hi = hex_rgba(0x7A838C)
    mid = hex_rgba(0x565F68)
    lo = hex_rgba(0x3B4148)
    deep = hex_rgba(0x272B30)
    n = hash2(lx, ly, seed)
    if face == "back" and 1 <= lx <= fw - 2 and 1 <= ly <= fh - 2:
        return deep
    if lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1:
        return shade(lo, int((n - 0.5) * 10))
    return shade(hi if (face == "top" or ly == 0) else mid, int((n - 0.5) * 12))


def brass_metal(face, lx, ly, fw, fh, seed=400):
    hi = hex_rgba(0xF0C75E)
    mid = hex_rgba(0xC99838)
    lo = hex_rgba(0x946A22)
    n = hash2(lx, ly, seed)
    if lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1:
        return shade(lo, int((n - 0.5) * 12))
    return shade(hi if (face == "top" or ly == 0) else mid, int((n - 0.5) * 14))


def olive_camo(face, lx, ly, fw, fh, seed=500):
    hi = hex_rgba(0x7B8A5B)
    mid = hex_rgba(0x5E6C44)
    lo = hex_rgba(0x475234)
    dark = hex_rgba(0x323A24)
    steel = hex_rgba(0x636C72)
    n = hash2(lx, ly, seed)
    patch = hash2(lx // 2, ly // 2, seed + 17)
    if lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1:
        if (lx + ly) % 3 == 0:
            return steel
        return shade(dark, int((n - 0.5) * 10))
    if patch < 0.25:
        c = dark
    elif patch < 0.55:
        c = lo
    elif patch < 0.82:
        c = mid
    else:
        c = hi
    return shade(c, int((n - 0.5) * 12))


def flame_painter_fn(cyan_core=False):
    def fn(face, lx, ly, fw, fh):
        white = hex_rgba(0xFFFDF0)
        cyan = hex_rgba(0x68F0FF)
        yellow = hex_rgba(0xFFD54A)
        orange = hex_rgba(0xFF7B1F)
        red = hex_rgba(0xE03A14)
        # Along z (face left/right/top/bottom): ly or lx near base is hotter
        hot = (face == "front") or (ly <= 1 if face in ("top", "bottom") else lx <= 1)
        if hot:
            return cyan if cyan_core else white
        mid_zone = (ly <= fh // 2 if face in ("top", "bottom") else lx <= fw // 2)
        if mid_zone:
            return yellow if (lx + ly) % 2 == 0 else orange
        return orange if (lx + ly) % 2 == 0 else red
    return fn


# ==============================================================================
# 1. COW CARPET BOMBER (128x128)
# ==============================================================================

def build_cow_bomber():
    tex = Canvas(128, 128)
    glow = Canvas(128, 128)

    cow_hi = hex_rgba(0x664631)
    cow_mid = hex_rgba(0x523624)
    cow_lo = hex_rgba(0x3D2618)
    patch_hi = hex_rgba(0xECE7DC)
    patch_lo = hex_rgba(0xD2CBBF)
    snout_c = hex_rgba(0xA69C98)
    snout_lo = hex_rgba(0x8A807C)
    hoof_c = hex_rgba(0x2D2420)
    horn_c = hex_rgba(0xC8C0B2)
    udder_c = hex_rgba(0xDCA4A6)
    goggle_blue = hex_rgba(0x54D4FF)
    goggle_hi = hex_rgba(0xB8F4FF)
    tnt_red = hex_rgba(0xCF3228)
    tnt_red_lo = hex_rgba(0x9E211A)
    tnt_white = hex_rgba(0xF0ECE4)

    def cow_hide(face, lx, ly, fw, fh, seed):
        # Crisp blocky Holstein-brown-and-white cow patches matching concept art
        n = hash2(lx, ly, seed)
        p = hash2(lx // 3, ly // 3, seed + 9) * 0.7 + hash2((lx + 1) // 2, (ly + 1) // 2, seed + 31) * 0.3
        is_white = p > 0.62
        if is_white:
            return shade(patch_hi if face == "top" or ly < fh // 2 else patch_lo, int((n - 0.5) * 12))
        base = cow_hi if face == "top" else (cow_lo if face == "bottom" or ly >= fh - 2 else cow_mid)
        return shade(base, int((n - 0.5) * 14))

    tex.paint_box("body", 0, 0, 12, 10, 18, lambda f, lx, ly, W, H: cow_hide(f, lx, ly, W, H, 10))
    tex.paint_box("udder", 62, 0, 4, 1, 6, lambda f, lx, ly, W, H: shade(udder_c, int((hash2(lx, ly, 11) - 0.5) * 14)))

    def cow_head(face, lx, ly, fw, fh):
        n = hash2(lx, ly, 12)
        if face == "front":
            # White blaze down center of forehead
            if 3 <= lx <= 4 and ly <= 4:
                return shade(patch_hi, int((n - 0.5) * 10))
            if lx in (2, 5) and ly in (1, 2):
                return shade(patch_hi, int((n - 0.5) * 10))
            # Expressive Minecraft cow eyes (outer white, inner dark)
            if ly == 3:
                if lx in (0, 7):
                    return hex_rgba(0xF5F3EE)
                if lx in (1, 6):
                    return hex_rgba(0x1D1614)
            # Lower muzzle area
            if ly >= 5:
                if ly == 6 and lx in (2, 5):
                    return hex_rgba(0x362C2A)
                return shade(snout_c if ly == 5 else snout_lo, int((n - 0.5) * 10))
        return cow_hide(face, lx, ly, fw, fh, 13)

    tex.paint_box("head", 62, 8, 8, 8, 6, cow_head)
    tex.paint_box("snout", 92, 8, 6, 3, 2, lambda f, lx, ly, W, H: (
        hex_rgba(0x362C2A) if (f == "front" and ly == 1 and lx in (1, 4))
        else shade(snout_c if ly == 0 else snout_lo, int((hash2(lx, ly, 14) - 0.5) * 12))
    ))
    tex.paint_box("horn", 92, 14, 1, 3, 1, lambda f, lx, ly, W, H: shade(horn_c, -15 if ly == 2 else 8))

    def goggles_fn(face, lx, ly, fw, fh):
        if face == "front":
            if lx in (1, 2, 5, 6):
                return goggle_hi if (ly == 0 and lx in (1, 5)) else goggle_blue
            return hex_rgba(0x5A3A24)
        return hex_rgba(0x6E482C) if ly == 0 else hex_rgba(0x472C1A)

    def goggles_glow(face, lx, ly, fw, fh):
        if face == "front" and lx in (1, 2, 5, 6):
            return hex_rgba(0x6CE4FF, 180)
        return CLEAR

    tex.paint_box("goggles", 92, 19, 8, 2, 2, goggles_fn)
    glow.paint_box("goggles", 92, 19, 8, 2, 2, goggles_glow)
    tex.paint_box("goggle_strap", 84, 0, 9, 1, 7, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 15))

    def cow_leg(face, lx, ly, fw, fh):
        if ly >= fh - 2:
            return shade(hoof_c, int((hash2(lx, ly, 16) - 0.5) * 12))
        if ly in (4, 5, 6) and (lx + ly) % 3 == 0:
            return patch_lo
        return cow_hide(face, lx, ly, fw, fh, 17)

    tex.paint_box("leg", 0, 30, 4, 12, 4, cow_leg)
    tex.paint_box("harness_band", 18, 30, 13, 11, 2, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 18))
    tex.paint_box("saddle_seat", 50, 30, 8, 2, 8, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 19))

    # Wide silver/aluminum bomber wings with panel rivets and intake grilles
    def bomber_wing(face, lx, ly, fw, fh):
        if face == "top" and fw >= 10 and 2 <= lx <= 5 and 3 <= ly <= 5 and ly % 2 == 1:
            return hex_rgba(0x4E5760)  # Vent louvers matching concept art!
        return riveted_aluminum(face, lx, ly, fw, fh, seed=20)

    tex.paint_box("wing_inner", 0, 48, 14, 2, 9, bomber_wing)
    tex.paint_box("wing_outer", 48, 48, 10, 1, 7, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 21))
    tex.paint_box("intake", 84, 48, 3, 3, 6, lambda f, lx, ly, W, H: (
        hex_rgba(0x1D2228) if (f == "front" and lx == 1 and ly == 1) else gunmetal(f, lx, ly, W, H, 22)
    ))

    tex.paint_box("tail_fin", 0, 62, 2, 7, 7, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 23))
    tex.paint_box("tail_fin_top", 20, 62, 2, 3, 4, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 24))
    tex.paint_box("tail_stab", 34, 62, 7, 1, 5, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 25))
    tex.paint_box("thruster_body", 60, 62, 5, 5, 7, lambda f, lx, ly, W, H: gunmetal(f, lx, ly, W, H, 26))
    tex.paint_box("thruster_nozzle", 86, 62, 6, 6, 3, lambda f, lx, ly, W, H: (
        hex_rgba(0xFF9830) if (f == "back" and 1 <= lx <= 4 and 1 <= ly <= 4) else gunmetal(f, lx, ly, W, H, 27)
    ))
    glow.paint_box("thruster_nozzle", 86, 62, 6, 6, 3, lambda f, lx, ly, W, H: (
        hex_rgba(0xFF9830, 230) if (f == "back" and 1 <= lx <= 4 and 1 <= ly <= 4) else CLEAR
    ))

    fl = flame_painter_fn(cyan_core=False)
    tex.paint_box("flame_outer", 0, 80, 4, 4, 6, fl)
    glow.paint_box("flame_outer", 0, 80, 4, 4, 6, fl)
    tex.paint_box("flame_tip", 22, 80, 2, 2, 5, fl)
    glow.paint_box("flame_tip", 22, 80, 2, 2, 5, fl)

    # Belly Bomb Bay & Red-and-White TNT/Milk Canister Rack!
    tex.paint_box("bomb_bay_frame", 40, 80, 7, 3, 9, lambda f, lx, ly, W, H: gunmetal(f, lx, ly, W, H, 28))
    tex.paint_box("bomb_bay_door", 74, 80, 3, 1, 8, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 29))

    def belly_bomb_fn(face, lx, ly, fw, fh):
        if face in ("left", "right", "front", "back"):
            if ly == 1 or ly == 2:
                if (lx + ly) % 2 == 0 and ly == 1:
                    return hex_rgba(0x302828)  # Tiny TNT stripe lettering
                return tnt_white
            return tnt_red if ly == 0 else tnt_red_lo
        return hex_rgba(0x8A929A) if (lx == 0 or lx == fw - 1) else tnt_red

    tex.paint_box("belly_bomb", 0, 94, 5, 4, 7, belly_bomb_fn)
    tex.paint_box("upgrade_rack", 28, 94, 8, 2, 6, lambda f, lx, ly, W, H: brass_metal(f, lx, ly, W, H, 30))

    return tex, glow


# ==============================================================================
# 2. CHICKEN INTERCEPTOR (128x128)
# ==============================================================================

def build_chicken_interceptor():
    tex = Canvas(128, 128)
    glow = Canvas(128, 128)

    w_hi = hex_rgba(0xF6F4EE)
    w_mid = hex_rgba(0xE6E2D8)
    w_lo = hex_rgba(0xCBC5B8)
    beak_hi = hex_rgba(0xE5B83B)
    beak_lo = hex_rgba(0xBD8D24)
    red_hi = hex_rgba(0xDF3830)
    red_lo = hex_rgba(0xA6201C)
    leg_c = hex_rgba(0xE0AE2D)
    lens_c = hex_rgba(0x66E6FF)
    lens_hi = hex_rgba(0xD2FAFF)

    def feathers(face, lx, ly, fw, fh, seed):
        n = hash2(lx, ly, seed)
        base = w_hi if (face == "top" or ly < fh // 2) else (w_lo if face == "bottom" or ly == fh - 1 else w_mid)
        if (lx + ly) % 4 == 0 and n > 0.6:
            base = shade(base, -10)
        return shade(base, int((n - 0.5) * 10))

    tex.paint_box("body", 0, 0, 8, 7, 10, lambda f, lx, ly, W, H: feathers(f, lx, ly, W, H, 40))

    def chick_head(face, lx, ly, fw, fh):
        if face == "front" and ly == 3 and lx in (0, 4):
            return hex_rgba(0x1E1A18)
        return feathers(face, lx, ly, fw, fh, 41)

    tex.paint_box("head", 38, 0, 5, 7, 5, chick_head)
    tex.paint_box("beak", 60, 0, 4, 2, 3, lambda f, lx, ly, W, H: shade(beak_hi if ly == 0 else beak_lo, int((hash2(lx, ly, 42) - 0.5) * 12)))
    tex.paint_box("comb", 76, 0, 2, 3, 4, lambda f, lx, ly, W, H: shade(red_hi if ly < 2 else red_lo, int((hash2(lx, ly, 43) - 0.5) * 12)))
    tex.paint_box("wattle", 90, 0, 2, 2, 2, lambda f, lx, ly, W, H: red_hi if ly == 0 else red_lo)

    def chick_goggles(face, lx, ly, fw, fh):
        if face == "front":
            if lx in (1, 4):
                return lens_hi if ly == 0 else lens_c
            return brass_metal(face, lx, ly, fw, fh, 44)
        return brass_metal(face, lx, ly, fw, fh, 44)

    def chick_goggles_glow(face, lx, ly, fw, fh):
        if face == "front" and lx in (1, 4):
            return hex_rgba(0x78EEFF, 200)
        return CLEAR

    tex.paint_box("goggles", 60, 6, 6, 2, 2, chick_goggles)
    glow.paint_box("goggles", 60, 6, 6, 2, 2, chick_goggles_glow)
    tex.paint_box("goggle_strap", 78, 8, 6, 1, 6, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 45))

    tex.paint_box("leg", 100, 0, 2, 5, 2, lambda f, lx, ly, W, H: shade(leg_c, int((hash2(lx, ly, 46) - 0.5) * 14)))
    tex.paint_box("foot", 110, 0, 3, 1, 4, lambda f, lx, ly, W, H: shade(leg_c, -10 if ly == 0 else 6))

    tex.paint_box("harness_band", 0, 20, 9, 8, 2, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 47))
    tex.paint_box("saddle_pad", 24, 20, 6, 1, 6, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 48))

    # Swept red-and-silver delta wings!
    def delta_wing(face, lx, ly, fw, fh, seed):
        if face in ("top", "bottom"):
            if ly == 0 or ly == fh - 1 or lx == fw - 1:
                return riveted_aluminum(face, lx, ly, fw, fh, seed)
            return shade(red_hi if ly < fh // 2 else red_lo, int((hash2(lx, ly, seed) - 0.5) * 14))
        return riveted_aluminum(face, lx, ly, fw, fh, seed)

    tex.paint_box("wing_inner", 0, 34, 9, 2, 8, lambda f, lx, ly, W, H: delta_wing(f, lx, ly, W, H, 49))
    tex.paint_box("wing_outer", 36, 34, 8, 1, 6, lambda f, lx, ly, W, H: delta_wing(f, lx, ly, W, H, 50))
    tex.paint_box("wingtip_pod", 66, 34, 2, 2, 7, lambda f, lx, ly, W, H: (
        red_hi if ly == 0 and f in ("left", "right") and lx in (2, 3) else riveted_aluminum(f, lx, ly, W, H, 51)
    ))

    cfl = flame_painter_fn(cyan_core=True)
    tex.paint_box("wingtip_flame", 86, 34, 2, 2, 3, cfl)
    glow.paint_box("wingtip_flame", 86, 34, 2, 2, 3, cfl)

    def tail_fin_fn(face, lx, ly, fw, fh):
        if face in ("left", "right") and (lx == 0 or ly == 0):
            return riveted_aluminum(face, lx, ly, fw, fh, 52)
        return shade(red_hi if ly < fh // 2 else red_lo, int((hash2(lx, ly, 52) - 0.5) * 14))

    tex.paint_box("tail_fin", 0, 48, 2, 7, 5, tail_fin_fn)
    tex.paint_box("tail_stab", 16, 48, 5, 1, 4, lambda f, lx, ly, W, H: delta_wing(f, lx, ly, W, H, 53))

    def jet_body(face, lx, ly, fw, fh):
        if face in ("left", "right", "top") and (lx == fw - 2 or ly == fh - 2):
            return hex_rgba(0x4EE8FF)  # Cyan intake ring matching concept art!
        return gunmetal(face, lx, ly, fw, fh, 54)

    def jet_glow(face, lx, ly, fw, fh):
        if face in ("left", "right", "top") and (lx == fw - 2 or ly == fh - 2):
            return hex_rgba(0x52EAFF, 210)
        return CLEAR

    tex.paint_box("thruster_body", 36, 48, 5, 4, 6, jet_body)
    glow.paint_box("thruster_body", 36, 48, 5, 4, 6, jet_glow)
    tex.paint_box("thruster_nozzle", 60, 48, 4, 4, 3, lambda f, lx, ly, W, H: (
        hex_rgba(0x70F4FF) if (f == "back" and 1 <= lx <= 2 and 1 <= ly <= 2) else gunmetal(f, lx, ly, W, H, 55)
    ))
    glow.paint_box("thruster_nozzle", 60, 48, 4, 4, 3, lambda f, lx, ly, W, H: (
        hex_rgba(0x70F4FF, 240) if (f == "back" and 1 <= lx <= 2 and 1 <= ly <= 2) else CLEAR
    ))

    tex.paint_box("flame_outer", 0, 64, 3, 3, 6, cfl)
    glow.paint_box("flame_outer", 0, 64, 3, 3, 6, cfl)
    tex.paint_box("flame_tip", 20, 64, 2, 2, 5, cfl)
    glow.paint_box("flame_tip", 20, 64, 2, 2, 5, cfl)

    # Twin brass wing-mounted dart cannons!
    tex.paint_box("dart_cannon", 36, 64, 2, 2, 7, lambda f, lx, ly, W, H: brass_metal(f, lx, ly, W, H, 56))
    tex.paint_box("dart_muzzle", 56, 64, 3, 3, 2, lambda f, lx, ly, W, H: (
        hex_rgba(0x222020) if (f == "front" and lx == 1 and ly == 1) else brass_metal(f, lx, ly, W, H, 57)
    ))
    tex.paint_box("dart_flash", 68, 64, 3, 3, 3, lambda f, lx, ly, W, H: hex_rgba(0xFFE866))
    glow.paint_box("dart_flash", 68, 64, 3, 3, 3, lambda f, lx, ly, W, H: hex_rgba(0xFFF080, 235))

    return tex, glow


# ==============================================================================
# 3. HORSE MINIGUN GUNSHIP (128x128)
# ==============================================================================

def build_horse_gunship():
    tex = Canvas(128, 128)
    glow = Canvas(128, 128)

    coat_hi = hex_rgba(0xA65C32)
    coat_mid = hex_rgba(0x884824)
    coat_lo = hex_rgba(0x693418)
    mane_c = hex_rgba(0x3B2012)
    mane_lo = hex_rgba(0x26140B)
    blaze_c = hex_rgba(0xF0E8DC)
    hoof_c = hex_rgba(0x2F2622)
    bridle_c = hex_rgba(0x4E321E)

    def chestnut(face, lx, ly, fw, fh, seed):
        n = hash2(lx, ly, seed)
        base = coat_hi if (face == "top" or ly < fh // 3) else (coat_lo if face == "bottom" or ly >= fh - 2 else coat_mid)
        return shade(base, int((n - 0.5) * 16))

    tex.paint_box("body", 0, 0, 11, 10, 22, lambda f, lx, ly, W, H: chestnut(f, lx, ly, W, H, 60))
    tex.paint_box("neck", 68, 0, 5, 11, 7, lambda f, lx, ly, W, H: chestnut(f, lx, ly, W, H, 61))
    tex.paint_box("mane", 94, 0, 2, 12, 3, lambda f, lx, ly, W, H: shade(mane_c if (lx + ly) % 2 == 0 else mane_lo, int((hash2(lx, ly, 62) - 0.5) * 10)))

    def horse_head(face, lx, ly, fw, fh):
        if face == "top" and lx in (2, 3):
            return blaze_c
        if face == "front" and lx in (2, 3) and ly <= 3:
            return blaze_c
        if face in ("left", "right") and ly == 1 and lx in (2, 3):
            return hex_rgba(0x1E1612) if lx == 2 else hex_rgba(0xE8E2D8)
        # Bridle straps across head
        if ly == 3 and face in ("left", "right", "top"):
            return bridle_c
        return chestnut(face, lx, ly, fw, fh, 63)

    tex.paint_box("head", 68, 20, 6, 5, 7, horse_head)

    def horse_muzzle(face, lx, ly, fw, fh):
        if face == "top" and lx in (1, 2) and ly <= 2:
            return blaze_c
        if ly == 2 and face in ("left", "right"):
            return bridle_c
        if face == "front" and ly == 1 and lx in (0, 3):
            return hex_rgba(0x2D1B12)
        return chestnut(face, lx, ly, fw, fh, 64)

    tex.paint_box("muzzle", 96, 20, 4, 5, 5, horse_muzzle)
    tex.paint_box("ear", 106, 0, 2, 3, 1, lambda f, lx, ly, W, H: coat_lo if ly == 0 else coat_mid)
    tex.paint_box("tail_hair", 114, 0, 3, 10, 4, lambda f, lx, ly, W, H: shade(mane_c if ly < 7 else mane_lo, int((hash2(lx, ly, 65) - 0.5) * 12)))

    def horse_leg(face, lx, ly, fw, fh):
        if ly >= fh - 2:
            return shade(hoof_c, int((hash2(lx, ly, 66) - 0.5) * 10))
        if ly >= fh - 5:
            return shade(mane_c, int((hash2(lx, ly, 66) - 0.5) * 12))
        return chestnut(face, lx, ly, fw, fh, 67)

    tex.paint_box("leg", 0, 34, 4, 14, 4, horse_leg)

    # Olive-steel armored chestplate, flank plates, and saddle!
    def armor_plate(face, lx, ly, fw, fh, seed):
        steel_hi = hex_rgba(0x88938A)
        steel_mid = hex_rgba(0x636E62)
        steel_lo = hex_rgba(0x475046)
        rivet = hex_rgba(0x2E352E)
        n = hash2(lx, ly, seed)
        if lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1:
            return shade(steel_lo, int((n - 0.5) * 10))
        if (lx in (1, fw - 2)) and (ly in (1, fh - 2)):
            return rivet
        return shade(steel_hi if (face == "top" or ly == 1) else steel_mid, int((n - 0.5) * 12))

    tex.paint_box("chest_armor", 18, 34, 12, 7, 4, lambda f, lx, ly, W, H: armor_plate(f, lx, ly, W, H, 68))
    tex.paint_box("saddle", 52, 34, 12, 2, 10, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 69))
    tex.paint_box("saddle_horn", 98, 34, 6, 2, 3, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 70))
    tex.paint_box("flank_armor", 0, 54, 2, 7, 9, lambda f, lx, ly, W, H: armor_plate(f, lx, ly, W, H, 71))

    # Swept olive-camo gunship wings + wingtip pods!
    tex.paint_box("wing_inner", 24, 54, 13, 2, 9, lambda f, lx, ly, W, H: olive_camo(f, lx, ly, W, H, 72))
    tex.paint_box("wing_outer", 70, 54, 10, 1, 7, lambda f, lx, ly, W, H: olive_camo(f, lx, ly, W, H, 73))
    tex.paint_box("wing_pod", 106, 54, 2, 2, 6, lambda f, lx, ly, W, H: gunmetal(f, lx, ly, W, H, 74))

    # Twin olive-camo tail fins & twin rocket thrusters!
    tex.paint_box("tail_fin", 0, 72, 2, 8, 6, lambda f, lx, ly, W, H: olive_camo(f, lx, ly, W, H, 75))
    tex.paint_box("tail_stab", 18, 72, 7, 1, 4, lambda f, lx, ly, W, H: olive_camo(f, lx, ly, W, H, 76))
    tex.paint_box("thruster", 42, 72, 4, 4, 7, lambda f, lx, ly, W, H: (
        hex_rgba(0xFF9838) if (f == "back" and 1 <= lx <= 2 and 1 <= ly <= 2) else gunmetal(f, lx, ly, W, H, 77)
    ))
    glow.paint_box("thruster", 42, 72, 4, 4, 7, lambda f, lx, ly, W, H: (
        hex_rgba(0xFF9838, 230) if (f == "back" and 1 <= lx <= 2 and 1 <= ly <= 2) else CLEAR
    ))

    hfl = flame_painter_fn(cyan_core=False)
    tex.paint_box("flame", 66, 72, 3, 3, 6, hfl)
    glow.paint_box("flame", 66, 72, 3, 3, 6, hfl)

    # Twin rotating multi-barrel brass & gunmetal shoulder miniguns!
    tex.paint_box("gun_housing", 86, 72, 4, 4, 7, lambda f, lx, ly, W, H: gunmetal(f, lx, ly, W, H, 78))
    tex.paint_box("gun_drum", 110, 72, 3, 4, 4, lambda f, lx, ly, W, H: olive_camo(f, lx, ly, W, H, 79))
    tex.paint_box("gun_clamp", 0, 90, 4, 4, 2, lambda f, lx, ly, W, H: brass_metal(f, lx, ly, W, H, 80))
    tex.paint_box("gun_barrel", 14, 90, 1, 1, 10, lambda f, lx, ly, W, H: (
        hex_rgba(0x1C1E22) if f == "front" else (brass_metal(f, lx, ly, W, H, 81) if lx % 3 == 0 else gunmetal(f, lx, ly, W, H, 81))
    ))
    tex.paint_box("gun_flash", 38, 90, 4, 4, 4, lambda f, lx, ly, W, H: hex_rgba(0xFFDC54) if (lx + ly) % 2 == 0 else hex_rgba(0xFF8824))
    glow.paint_box("gun_flash", 38, 90, 4, 4, 4, lambda f, lx, ly, W, H: hex_rgba(0xFFE464, 240))

    return tex, glow


# ==============================================================================
# 4. WOOL FIGHTER (128x128) — Sheep, Goat, Llama, Camel agile rocket fighter
# ==============================================================================

def build_wool_fighter():
    tex = Canvas(128, 128)
    glow = Canvas(128, 128)

    wool_hi = hex_rgba(0xF2EFE9)
    wool_mid = hex_rgba(0xDFDAD0)
    wool_lo = hex_rgba(0xC2BCB0)
    face_c = hex_rgba(0xD8B49B)
    face_lo = hex_rgba(0xBC957B)
    hoof_c = hex_rgba(0x3B332F)

    def wool(face, lx, ly, fw, fh, seed):
        n = hash2(lx, ly, seed)
        tuft = (lx // 2 + ly // 2) % 2 == 0
        base = wool_hi if (face == "top" or tuft) else (wool_lo if face == "bottom" or ly >= fh - 2 else wool_mid)
        return shade(base, int((n - 0.5) * 14))

    tex.paint_box("body", 0, 0, 10, 9, 16, lambda f, lx, ly, W, H: wool(f, lx, ly, W, H, 90))

    def sheep_head(face, lx, ly, fw, fh):
        if face == "front":
            if ly == 0:
                return wool(face, lx, ly, fw, fh, 91)
            if ly == 3 and lx in (1, 5):
                return hex_rgba(0x1E1917)
            if ly == 3 and lx in (0, 6):
                return hex_rgba(0xF5F3EE)
            if ly == 5 and lx in (2, 3, 4):
                return hex_rgba(0xE898A2)
            return shade(face_c if ly < 4 else face_lo, int((hash2(lx, ly, 92) - 0.5) * 12))
        if face == "top" or ly <= 1:
            return wool(face, lx, ly, fw, fh, 91)
        return shade(face_lo, int((hash2(lx, ly, 92) - 0.5) * 12))

    tex.paint_box("head", 54, 0, 7, 7, 8, sheep_head)
    tex.paint_box("goggles", 86, 0, 7, 2, 2, lambda f, lx, ly, W, H: (
        hex_rgba(0xFFCC44) if (f == "front" and lx in (1, 2, 4, 5)) else leather_strap(f, lx, ly, W, H, 93)
    ))
    glow.paint_box("goggles", 86, 0, 7, 2, 2, lambda f, lx, ly, W, H: (
        hex_rgba(0xFFD654, 175) if (f == "front" and lx in (1, 2, 4, 5)) else CLEAR
    ))
    tex.paint_box("leg", 86, 6, 4, 11, 4, lambda f, lx, ly, W, H: (
        hoof_c if ly >= H - 2 else (wool(f, lx, ly, W, H, 94) if ly < 5 else shade(face_lo, int((hash2(lx, ly, 94) - 0.5) * 10)))
    ))
    tex.paint_box("harness", 0, 28, 11, 10, 2, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 95))
    tex.paint_box("saddle", 28, 28, 7, 1, 7, lambda f, lx, ly, W, H: leather_strap(f, lx, ly, W, H, 96))
    tex.paint_box("wing_inner", 0, 42, 12, 2, 7, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 97, red_accent=True))
    tex.paint_box("wing_outer", 40, 42, 8, 1, 5, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 98, red_accent=True))
    tex.paint_box("tail_fin", 68, 42, 2, 6, 5, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 99, red_accent=True))
    tex.paint_box("tail_stab", 84, 42, 6, 1, 4, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 100))
    tex.paint_box("thruster", 0, 56, 4, 4, 7, lambda f, lx, ly, W, H: gunmetal(f, lx, ly, W, H, 101))

    wfl = flame_painter_fn(cyan_core=False)
    tex.paint_box("flame", 24, 56, 3, 3, 6, wfl)
    glow.paint_box("flame", 24, 56, 3, 3, 6, wfl)

    tex.paint_box("dorsal_gun", 44, 56, 3, 3, 10, lambda f, lx, ly, W, H: gunmetal(f, lx, ly, W, H, 102))
    tex.paint_box("dorsal_flash", 72, 56, 3, 3, 3, lambda f, lx, ly, W, H: hex_rgba(0xFFE052))
    glow.paint_box("dorsal_flash", 72, 56, 3, 3, 3, lambda f, lx, ly, W, H: hex_rgba(0xFFE052, 235))

    return tex, glow


# ==============================================================================
# 5. AIR FORCE BOMB (64x64) — Red-and-White TNT / Milk-Canister Aerial Bomb
# ==============================================================================

def build_air_force_bomb():
    tex = Canvas(64, 64)
    tnt_red = hex_rgba(0xD43428)
    tnt_lo = hex_rgba(0x9C1F18)
    milk_white = hex_rgba(0xF2EFE8)
    dark = hex_rgba(0x2A2628)

    def bomb_body(face, lx, ly, fw, fh):
        if face in ("left", "right", "front", "back"):
            if 3 <= ly <= 5:
                if ly == 4 and lx % 2 == 1:
                    return dark
                return milk_white
            return shade(tnt_red if ly < 3 else tnt_lo, int((hash2(lx, ly, 110) - 0.5) * 14))
        return gunmetal(face, lx, ly, fw, fh, 111)

    tex.paint_box("body", 0, 0, 6, 8, 6, bomb_body)
    tex.paint_box("nose_cap", 26, 0, 4, 2, 4, lambda f, lx, ly, W, H: brass_metal(f, lx, ly, W, H, 112))
    tex.paint_box("tail_collar", 26, 8, 4, 2, 4, lambda f, lx, ly, W, H: gunmetal(f, lx, ly, W, H, 113))
    tex.paint_box("fin_x", 0, 16, 8, 3, 1, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 114))
    tex.paint_box("fin_z", 20, 16, 1, 3, 8, lambda f, lx, ly, W, H: riveted_aluminum(f, lx, ly, W, H, 115))
    return tex


# ==============================================================================
# 6. INTERCEPTOR BOLT (32x32) — Feathered Brass Piercing Dart
# ==============================================================================

def build_interceptor_bolt():
    tex = Canvas(32, 32)
    tex.paint_box("shaft", 0, 0, 2, 2, 10, lambda f, lx, ly, W, H: (
        hex_rgba(0x6CEEFF) if f == "front" else brass_metal(f, lx, ly, W, H, 120)
    ))
    tex.paint_box("fletch_h", 0, 14, 6, 1, 4, lambda f, lx, ly, W, H: (
        hex_rgba(0xF8F6F0) if lx in (0, 5) else hex_rgba(0xDF3830)
    ))
    tex.paint_box("fletch_v", 0, 21, 1, 6, 4, lambda f, lx, ly, W, H: (
        hex_rgba(0xF8F6F0) if ly in (0, 5) else hex_rgba(0xDF3830)
    ))
    return tex


def main():
    cow, cow_glow = build_cow_bomber()
    chicken, chicken_glow = build_chicken_interceptor()
    horse, horse_glow = build_horse_gunship()
    wool, wool_glow = build_wool_fighter()
    bomb = build_air_force_bomb()
    bolt = build_interceptor_bolt()

    write_png(os.path.join(ENTITY_DIR, "cow_bomber.png"), cow)
    write_png(os.path.join(ENTITY_DIR, "cow_bomber_glow.png"), cow_glow)
    write_png(os.path.join(ENTITY_DIR, "chicken_interceptor.png"), chicken)
    write_png(os.path.join(ENTITY_DIR, "chicken_interceptor_glow.png"), chicken_glow)
    write_png(os.path.join(ENTITY_DIR, "horse_gunship.png"), horse)
    write_png(os.path.join(ENTITY_DIR, "horse_gunship_glow.png"), horse_glow)
    write_png(os.path.join(ENTITY_DIR, "wool_fighter.png"), wool)
    write_png(os.path.join(ENTITY_DIR, "wool_fighter_glow.png"), wool_glow)
    write_png(os.path.join(ENTITY_DIR, "air_force_bomb.png"), bomb)
    write_png(os.path.join(ENTITY_DIR, "interceptor_bolt.png"), bolt)

    # Preview contact sheet in build/ for visual verification
    preview = Canvas(560, 440, fill=hex_rgba(0x181B22))
    preview.blit_scaled(cow, 12, 12, 2)
    preview.blit_scaled(chicken, 280, 12, 2)
    preview.blit_scaled(horse, 12, 280, 1)
    preview.blit_scaled(wool, 152, 280, 1)
    preview.blit_scaled(bomb, 296, 280, 2)
    preview.blit_scaled(bolt, 440, 280, 3)
    write_png(PREVIEW_PATH, preview)
    print("Generated all Hogfire Air Force textures with 0 UV overlaps!")


if __name__ == "__main__":
    main()
