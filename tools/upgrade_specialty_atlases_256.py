#!/usr/bin/env python3
"""Upgrades the 6 Specialty 3D Item Model texture atlases from 64x64 to crisp 256x256
Mojang Jappa painterly pixel-art textures with 100% exact UV compatibility (exact 4x
scaling of every swatch region on the [0..16] normalized UV grid):

  1. textures/item/leviathan_blade.png
  2. textures/item/pufferblade.png
  3. textures/item/swordfish_sword.png
  4. textures/item/crucifix_parts.png
  5. textures/item/holy_silver_crucifix_parts.png
  6. textures/item/trombone.png

Does NOT touch any 16x16/32x32 2D icons (crucifix.png, holy_silver_crucifix.png) and
does NOT touch tools/gunkit.py or any model JSON geometry/displays/slide frames.

Zero external dependencies (pure stdlib struct + zlib PNG writer).
"""
import math
import os
import random
import struct
import zlib

TEX_DIR = r"C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"
W = 256
H = 256


# ======================================================================================
# Color & Canvas Helpers
# ======================================================================================

def hx(c, a=255):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255, a)


def clamp(v):
    return max(0, min(255, int(round(v))))


def lerp_c(c0, c1, t):
    t = max(0.0, min(1.0, t))
    if isinstance(c0, int):
        c0 = hx(c0)
    if isinstance(c1, int):
        c1 = hx(c1)
    return (
        clamp(c0[0] + (c1[0] - c0[0]) * t),
        clamp(c0[1] + (c1[1] - c0[1]) * t),
        clamp(c0[2] + (c1[2] - c0[2]) * t),
        clamp(c0[3] + (c1[3] - c0[3]) * t),
    )


def ramp_sample(stops, t):
    """Multi-stop smooth color ramp. stops = [hex_or_rgba, ...]."""
    t = max(0.0, min(1.0, t))
    if len(stops) == 1:
        return hx(stops[0]) if isinstance(stops[0], int) else stops[0]
    p = t * (len(stops) - 1)
    i = min(len(stops) - 2, int(p))
    return lerp_c(stops[i], stops[i + 1], p - i)


def shift_c(col, dr=0, dg=0, db=0):
    if isinstance(col, int):
        col = hx(col)
    return (clamp(col[0] + dr), clamp(col[1] + dg), clamp(col[2] + db), col[3])


def quantize_step(t, steps=8):
    """Soft pixel-art posterization blend for clean Jappa value banding (not muddy airbrush)."""
    return round(t * steps) / steps


def blend_jappa(t, steps=10, snap=0.35):
    q = quantize_step(t, steps)
    return t * (1.0 - snap) + q * snap


def hash2(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def smooth_noise(x, y, scale=4.0, seed=0):
    sx = x / scale
    sy = y / scale
    ix, iy = int(math.floor(sx)), int(math.floor(sy))
    fx, fy = sx - ix, sy - iy
    ux = fx * fx * (3 - 2 * fx)
    uy = fy * fy * (3 - 2 * fy)
    a = hash2(ix, iy, seed)
    b = hash2(ix + 1, iy, seed)
    c = hash2(ix, iy + 1, seed)
    d = hash2(ix + 1, iy + 1, seed)
    return (a * (1 - ux) + b * ux) * (1 - uy) + (c * (1 - ux) + d * ux) * uy


class Canvas:
    def __init__(self, w=W, h=H):
        self.w = w
        self.h = h
        self.px = [(0, 0, 0, 0)] * (w * h)

    def put(self, x, y, col):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = hx(col) if isinstance(col, int) else col

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return (0, 0, 0, 0)

    def paint_rect(self, x0, y0, x1, y1, fn):
        """fn(lx, ly, rw, rh) -> rgba"""
        rw, rh = x1 - x0, y1 - y0
        for ly in range(rh):
            for lx in range(rw):
                self.put(x0 + lx, y0 + ly, fn(lx, ly, rw, rh))

    def paint_uv64(self, u0, v0, u1, v1, fn):
        """Paint a rectangle given in original 64x64 pixel coords, scaled 4x to 256x256."""
        self.paint_rect(u0 * 4, v0 * 4, u1 * 4, v1 * 4, fn)

    def paint_uv16(self, u0, v0, u1, v1, fn):
        """Paint a rectangle given in Minecraft [0..16] UV units, scaled 16x to 256x256."""
        self.paint_rect(int(round(u0 * 16)), int(round(v0 * 16)),
                        int(round(u1 * 16)), int(round(v1 * 16)), fn)

    def paint_tile64(self, gx, gy, fn):
        """Paint a 4x4 grid cell (16x16 px at 256x256) matching Atlas.flat/add cell (gx, gy)."""
        self.paint_rect(gx * 16, gy * 16, gx * 16 + 16, gy * 16 + 16, fn)

    def save(self, filename):
        path = os.path.join(TEX_DIR, filename)
        os.makedirs(os.path.dirname(path), exist_ok=True)
        raw = bytearray()
        for y in range(self.h):
            raw.append(0)
            row_start = y * self.w
            for x in range(self.w):
                r, g, b, a = self.px[row_start + x]
                raw.extend((r, g, b, a))

        def chunk(tag, data):
            return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

        with open(path, "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n"
                    + chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0))
                    + chunk(b"IDAT", zlib.compress(bytes(raw), 9))
                    + chunk(b"IEND", b""))
        print(f"Wrote {path} ({self.w}x{self.h})")


# ======================================================================================
# Shared Painterly Pattern Builders (Mojang Jappa crisp value craft, no noisy speckle!)
# ======================================================================================

def brushed_metal_tile(base_hex, hi_hex, lo_hex, seed=1, diagonal=True, bevel=True, rivets=False):
    def fn(x, y, w, h):
        u = (x + 0.5) / w
        v = (y + 0.5) / h
        if diagonal:
            band = 0.5 + 0.34 * math.sin((u * 0.8 + v * 0.65) * math.pi * 2.0 + seed * 0.7)
            streak = 0.14 * math.sin((u * 1.6 + v * 1.3) * math.pi * 4.0 + seed)
        else:
            band = 0.5 + 0.32 * math.sin(v * math.pi * 2.0 + seed * 0.5)
            streak = 0.12 * math.sin(u * math.pi * 6.0 + seed)
        n = (smooth_noise(x, y, 5.5, seed) - 0.5) * 0.16
        t = blend_jappa(max(0.0, min(1.0, band + streak + n)), steps=6, snap=0.45)
        col = ramp_sample([lo_hex, base_hex, hi_hex], t)
        if bevel and w >= 12 and h >= 12:
            if x == 0 or y == 0:
                col = lerp_c(col, hi_hex, 0.30)
            elif x == w - 1 or y == h - 1:
                col = lerp_c(col, lo_hex, 0.35)
        if rivets and w >= 16 and h >= 16:
            for rx, ry in ((3, 3), (w - 4, 3), (3, h - 4), (w - 4, h - 4)):
                if x == rx and y == ry:
                    col = lerp_c(lo_hex, 0x0A0E18, 0.35)
                elif x == rx - 1 and y == ry - 1:
                    col = lerp_c(hi_hex, 0xFFFFFF, 0.35)
        return col
    return fn


def scale_tile(lo_hex, mid_hex, hi_hex, rim_hex=None, seed=1, cell_w=8, cell_h=6):
    """Overlapping scalloped Jappa fish/dragon scales."""
    rim = rim_hex or hi_hex
    def fn(x, y, w, h):
        row = y // cell_h
        ox = (cell_w // 2) if (row % 2) else 0
        lx = ((x + ox) % cell_w) - (cell_w - 1) * 0.5
        ly = (y % cell_h) / float(cell_h - 1)
        dist = math.sqrt((lx / (cell_w * 0.52)) ** 2 + (ly * 0.95) ** 2)
        if dist > 0.96:
            return lerp_c(lo_hex, 0x091020, 0.28)
        elif dist > 0.80:
            return lerp_c(mid_hex, rim, 0.45 if ly < 0.65 else 0.12)
        sheen = max(0.0, 1.0 - dist * 1.1)
        n = (smooth_noise(x, y, 4.0, seed) - 0.5) * 0.10
        t = blend_jappa(max(0.0, min(1.0, sheen * 0.85 + 0.15 + n)), steps=5, snap=0.5)
        return ramp_sample([lo_hex, mid_hex, hi_hex], t)
    return fn


def leather_rope_tile(lo_hex, mid_hex, hi_hex, strand_w=4, seed=1, angle_bias=0.5):
    def fn(x, y, w, h):
        coord = x + y * angle_bias
        p = (coord % strand_w) / float(strand_w)
        ridge = math.sin(p * math.pi)
        fiber = 0.10 * math.sin((y - x * angle_bias) * 1.3 + seed)
        t = blend_jappa(max(0.0, min(1.0, ridge * 0.9 + 0.1 + fiber)), steps=5, snap=0.45)
        if p < 0.14 or p > 0.86:
            return lerp_c(lo_hex, 0x160C08, 0.42)
        return ramp_sample([lo_hex, mid_hex, hi_hex], t)
    return fn


def eye_gloss_tile(sclera_hi, sclera_lo, pupil_hex=0x090C14, glint=True):
    def fn(x, y, w, h):
        u = (x + 0.5) / w
        v = (y + 0.5) / h
        d = math.hypot(u - 0.5, v - 0.5)
        col = lerp_c(sclera_hi, sclera_lo, min(1.0, d * 0.9))
        return col
    return fn


def pupil_gloss_tile(core_hex, rim_hex, glint_hex=0xFFFFFF):
    def fn(x, y, w, h):
        u = (x + 0.5) / w
        v = (y + 0.5) / h
        d = math.hypot(u - 0.5, v - 0.5)
        col = lerp_c(core_hex, rim_hex, min(1.0, d * 1.4))
        # Single clean top-left glossy specular dot
        if math.hypot(u - 0.34, v - 0.32) < 0.14:
            col = hx(glint_hex)
        return col
    return fn


def wood_grain_tile(lo_hex, mid_hex, hi_hex, vertical=True, seed=1):
    def fn(x, y, w, h):
        a, b = (x, y) if vertical else (y, x)
        warp = 2.6 * math.sin(b * 0.095 + a * 0.14 + seed) + 1.4 * math.sin(b * 0.21 + seed * 1.7)
        grain = 0.5 + 0.5 * math.sin((a + warp) * 0.72)
        fine = (smooth_noise(a * 1.8, b * 0.35, 3.0, seed + 5) - 0.5) * 0.32
        pore = 1.0 if ((a + int(warp * 0.7)) % 9 == 0 and smooth_noise(a, b, 5.0, seed + 9) > 0.62) else 0.0
        t = max(0.0, min(1.0, grain * 0.62 + 0.22 + fine))
        t = blend_jappa(t, steps=6, snap=0.42)
        col = ramp_sample([lo_hex, mid_hex, hi_hex], t)
        if pore > 0.5:
            col = lerp_c(col, lo_hex, 0.55)
        # Soft satin highlight along edges for carved timber depth
        if vertical:
            if x in (0, 1):
                col = lerp_c(col, hi_hex, 0.22)
            elif x in (w - 1, w - 2):
                col = lerp_c(col, lo_hex, 0.30)
        else:
            if y in (0, 1):
                col = lerp_c(col, hi_hex, 0.22)
            elif y in (h - 1, h - 2):
                col = lerp_c(col, lo_hex, 0.30)
        return col
    return fn


def filigree_tile(deep_hex, lo_hex, mid_hex, hi_hex, spec_hex, seed=1):
    """Refined low-contrast embossed cathedral filigree (carved directly into solid gold/silver)."""
    def fn(x, y, w, h):
        u = (x + 0.5) / w
        v = (y + 0.5) / h
        # Subtle recessed border bevel frame so every block edge looks hand-tooled
        ed = min(x, w - 1 - x, y, h - 1 - y)
        if ed == 0:
            return hx(hi_hex if (x == 0 or y == 0) else deep_hex)
        if ed == 1:
            return hx(spec_hex if (x == 1 or y == 1) else lo_hex)
        if ed == 2:
            return hx(lo_hex)
        # Centered embossed diamond rosette + delicate corner trefoil curves
        du = abs(u - 0.5) * 2.0
        dv = abs(v - 0.5) * 2.0
        diamond = du + dv
        ring1 = abs(diamond - 0.68)
        ring2 = abs(diamond - 0.30)
        scroll = abs(math.sin((u - 0.5) * math.pi * 2.0) * math.sin((v - 0.5) * math.pi * 2.0))
        raised = 0.0
        if ring1 < 0.11:
            raised = 1.0 - ring1 / 0.11
        elif ring2 < 0.10:
            raised = 0.85 - ring2 / 0.10
        elif diamond < 0.16:
            raised = 0.9
        elif scroll > 0.58:
            raised = 0.55
        # Soft directional shading (top-left lit) so it reads unmistakably as solid chased metal
        light = 0.55 + (0.28 if (u + v) < 1.0 else -0.22)
        if raised > 0.25:
            t = max(0.0, min(1.0, raised * 0.6 + light * 0.45))
            return ramp_sample([mid_hex, hi_hex, spec_hex], blend_jappa(t, steps=5, snap=0.4))
        else:
            # Keep recessed background rich gold/silver (NEVER harsh black spots!)
            t = max(0.0, min(1.0, 0.25 + light * 0.35 + (0.12 if ed % 2 == 0 else 0.0)))
            return ramp_sample([lo_hex, mid_hex], blend_jappa(t, steps=4, snap=0.4))
    return fn


def bone_tile(lo_hex, mid_hex, hi_hex, seed=1):
    def fn(x, y, w, h):
        v = y / max(1.0, h - 1.0)
        n = (smooth_noise(x, y, 5.0, seed) - 0.5) * 0.16
        t = blend_jappa(max(0.0, min(1.0, (1.0 - v * 0.65) + n)), steps=5, snap=0.45)
        return ramp_sample([lo_hex, mid_hex, hi_hex], t)
    return fn


# ======================================================================================
# 1. LEVIATHAN BLADE (256x256)
# ======================================================================================

def build_leviathan_blade():
    c = Canvas()
    # Flat 4x4 grid tiles (each 16x16 px)
    DEEP = [0xB6F4F8, 0x66C4D4, 0x3A88A6, 0x225A78, 0x12324A]
    NAVY = [0x7B94D8, 0x4E64A8, 0x30427A, 0x1F2B56, 0x121936]
    FOAM = [0xFFFFFF, 0xECFCFF, 0xC6EDF8, 0x8ACCE6, 0x529DC4]
    TOOTH = [0xFFFFF6, 0xF0E8CC, 0xD2C29E, 0xA8926E]  # slight warm bone/brass tint
    MOON = [0xFFFFFF, 0xD4FFFF, 0x7DF4FF, 0x38D4EC, 0x1E8CB8]
    SILVER = [0xFFFFFF, 0xE6EBF8, 0xC4CCE8, 0x929CC4, 0x5E688E]

    # Row 0: deep(0..4), navy(5..9), foam(10..14), tooth_hi(15)
    for i in range(5):
        c.paint_tile64(i, 0, brushed_metal_tile(
            DEEP[i], lerp_c(DEEP[i], DEEP[max(0, i - 1)], 0.8), lerp_c(DEEP[i], DEEP[min(4, i + 1)], 0.85),
            seed=10 + i, diagonal=True, bevel=True))
    for i in range(5):
        # Iridescent coral-blue scales on navy armor guard/jaws/skull
        hi_mix = 0x5BD2D8 if i <= 2 else 0x5A74B8
        c.paint_tile64(5 + i, 0, scale_tile(
            NAVY[min(4, i + 1)], NAVY[i], lerp_c(NAVY[max(0, i - 1)], hi_mix, 0.35),
            rim_hex=0x7AE0EC if i < 2 else NAVY[max(0, i - 1)], seed=20 + i, cell_w=8, cell_h=6))
    for i in range(5):
        c.paint_tile64(10 + i, 0, brushed_metal_tile(
            FOAM[i], FOAM[max(0, i - 1)], FOAM[min(4, i + 1)],
            seed=30 + i, diagonal=False, bevel=True))
    c.paint_tile64(15, 0, bone_tile(TOOTH[1], TOOTH[0], 0xFFFFFF, seed=40))

    # Row 1: tooth(0..3), moon(4..8), silver/barnacle-brass accents(9..13), [14,1]=silver_lt, [15,1]=deep_hi
    for i in range(4):
        c.paint_tile64(i, 1, bone_tile(TOOTH[min(3, i + 1)], TOOTH[i], TOOTH[max(0, i - 1)], seed=41 + i))
    for i in range(5):
        # Luminous bioluminescent cyan abyssal moonstone eyes & glow accents!
        def moon_fn(x, y, w, h, ii=i):
            u, v = (x + 0.5) / w, (y + 0.5) / h
            d = math.hypot(u - 0.5, v - 0.5)
            # Vivid cyan-aqua outer glow + luminous vertical leviathan pupil hint for eye
            col = ramp_sample([0x6CFBFF, 0x22CBE8, 0x0C6E98], min(1.0, d * 1.65))
            if ii <= 1:
                if abs(u - 0.5) < 0.11 and 0.18 < v < 0.82:
                    col = hx(0x042840)
                elif d < 0.38:
                    col = lerp_c(col, 0xB6FFFF, 0.55)
                if math.hypot(u - 0.35, v - 0.32) < 0.11:
                    col = hx(0xFFFFFF)
            return col
        c.paint_tile64(4 + i, 1, moon_fn)
    for i in range(5):
        # Gleaming tarnished-silver / pearl-brass fittings (rings & bill collar)
        # Hint subtle brass warmth on md/lo so the crossguard trim reads noble abyssal relic
        hi_c = SILVER[max(0, i - 1)]
        md_c = lerp_c(SILVER[i], 0xD8B46C, 0.16) if i in (2, 3) else SILVER[i]
        lo_c = lerp_c(SILVER[min(4, i + 1)], 0x7A5E30, 0.18) if i in (2, 3) else SILVER[min(4, i + 1)]
        c.paint_tile64(9 + i, 1, brushed_metal_tile(md_c, hi_c, lo_c, seed=60 + i, bevel=True, rivets=(i == 2)))
    c.paint_tile64(14, 1, brushed_metal_tile(SILVER[1], SILVER[0], SILVER[2], seed=66, bevel=True))
    c.paint_tile64(15, 1, brushed_metal_tile(DEEP[0], 0xE8FFFF, DEEP[1], seed=67, bevel=True))

    # deep_flat: 64px (0,8)->(16,12) = 256px (0,32)->(64,48) [64x16]
    # Sea-slate forged steel with flowing Damascus ocean-wave sheen!
    def deep_flat(x, y, w, h):
        u = x / float(w - 1)
        v = y / float(h - 1)
        damascus = 0.5 + 0.5 * math.sin(u * 14.0 + math.sin(v * 9.0 + u * 6.0) * 1.4)
        base_t = blend_jappa(u * 0.85 + damascus * 0.18, steps=8, snap=0.4)
        col = ramp_sample([DEEP[0], DEEP[1], DEEP[2], DEEP[3], DEEP[4]], base_t)
        if damascus > 0.80 and 0.12 < u < 0.82:
            col = lerp_c(col, 0x9CF4FA, 0.32)
        if y == 0 or y == h - 1:
            col = lerp_c(col, 0x0E2438, 0.35)
        return col
    c.paint_uv64(0, 8, 16, 12, deep_flat)

    # cord: 64px (16,8)->(24,12) = 256px (64,32)->(96,48) [32x16]
    c.paint_uv64(16, 8, 24, 12, leather_rope_tile(NAVY[4], NAVY[2], 0x6A8AC8, strand_w=5, seed=71, angle_bias=0.6))

    # fin: 64px (24,8)->(40,16) = 256px (96,32)->(160,64) [64x32]
    # Iridescent coral-blue dorsal sail & tail fan with subtle organic rays & luminous cyan edge sheen
    def fin_pic(x, y, w, h):
        u = x / float(w - 1)
        ray = 0.5 + 0.5 * math.cos(y * 0.92)
        shade_t = max(0.0, min(1.0, u * 0.88 + (1.0 - ray) * 0.14))
        col = ramp_sample([0x6BE0EE, 0x3582B4, 0x263E7C, 0x161E46], shade_t)
        # Subtle glowing cyan bioluminescent sheen along the inner rays
        if u < 0.46 and ray > 0.72:
            col = lerp_c(col, 0x9EFBFF, (1.0 - u / 0.46) * 0.48)
        if x == 0:
            col = lerp_c(col, 0x8AF2FA, 0.45)
        return col
    c.paint_uv64(24, 8, 40, 16, fin_pic)

    # silver_bevel: 64px (56,4)->(60,20) = 256px (224,16)->(240,80) [16x64]
    # Sharp gleaming moon-silver edge with icy cyan glint & subtle fuller bevel
    def silver_bevel(x, y, w, h):
        u = x / float(w - 1)
        glint = 0.5 + 0.5 * math.sin(y * 0.28 + u * 2.5)
        col = ramp_sample([0xFFFFFF, 0xE6F8FF, 0xC4D6F4, 0x8A98C8, 0x5C6898], u * 0.88 + 0.06)
        if u < 0.18:
            col = lerp_c(col, 0xFFFFFF, 0.65)
        elif u < 0.35 and glint > 0.72:
            col = lerp_c(col, 0xD2FFFF, 0.5)
        if y % 16 == 0 and u < 0.25:
            col = lerp_c(col, 0xFFFFFF, 0.8)
        return col
    c.paint_uv64(56, 4, 60, 20, silver_bevel)

    # tide: 64px (60,4)->(64,28) = 256px (240,16)->(256,112) [16x96]
    # Bold glowing cyan abyssal runes & rolling bioluminescent tide waves down blade fuller!
    GLYPHS = [
        ["..#..", ".#.#.", "#...#", ".#.#.", "..#.."],
        ["#...#", ".#.#.", "..#..", ".#.#.", "#...#"],
        [".###.", "#...#", "#####", "#...#", ".###."],
        ["..#..", ".###.", "..#..", ".###.", "..#.."],
    ]
    def tide_pic(x, y, w, h):
        if x == 0 or x == w - 1:
            return hx(0x102236)
        wave = 0.5 + 0.5 * math.sin(y * 0.19 + (x - w * 0.5) * 0.32)
        col = ramp_sample([0x0A1C30, 0x103854, 0x1A6284, 0x2A9EC0], wave * 0.8)
        # Bold glowing cyan runes cleanly readable from 3/4 view & in-hand
        cell_y = y % 22
        g_idx = (y // 22) % len(GLYPHS)
        if 4 <= cell_y < 19 and 2 <= x < 14:
            gy = (cell_y - 4) // 3
            gx = int((x - 2) * 5 / 12)
            if 0 <= gy < 5 and 0 <= gx < 5:
                if GLYPHS[g_idx][gy][gx] == "#":
                    col = hx(0xF0FFFF) if (x % 3 != 2 and cell_y % 3 != 2) else hx(0x6AF8FF)
                else:
                    for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                        ngx, ngy = gx + dx, gy + dy
                        if 0 <= ngy < 5 and 0 <= ngx < 5 and GLYPHS[g_idx][ngy][ngx] == "#":
                            col = lerp_c(col, 0x2CE2F6, 0.52)
                            break
        return col
    c.paint_uv64(60, 4, 64, 28, tide_pic)

    c.save("leviathan_blade.png")


# ======================================================================================
# 2. PUFFERBLADE (256x256)
# ======================================================================================

def build_pufferblade():
    c = Canvas()
    # Lift steel from pitch black to crisp forged obsidian-gunmetal with cool steel reflections!
    STEEL = [0x9EA2AC, 0x70727C, 0x4E4E56, 0x333238, 0x201E24]
    MAGMA = [0xFFF8B8, 0xFFD04A, 0xFF8B1A, 0xD24A0E, 0x862408]
    GOLD = [0xFFF0AE, 0xE6B84C, 0xC28E2E, 0x92641E, 0x5C3C12]
    # Rich golden-ochre & cream spiny pufferfish hide (dramatically richer than dark brown!)
    PUFFER = [0xFCE8AE, 0xE6B65A, 0xC48A36, 0x946224, 0x5E3C16]
    SPINE = [0xFFF9DC, 0xF8DA8A, 0xE2AA4A, 0xB4782C, 0x784A1A]

    # Row 0: steel(0..4), magma(5..9), gold/brass(10..14), puffer_hi(15)
    for i in range(5):
        c.paint_tile64(i, 0, brushed_metal_tile(
            STEEL[i], STEEL[max(0, i - 1)], STEEL[min(4, i + 1)], seed=110 + i, bevel=True))
    for i in range(5):
        def mag_fn(x, y, w, h, ii=i):
            wob = smooth_noise(x, y, 4.0, 120 + ii)
            return ramp_sample([MAGMA[max(0, ii - 1)], MAGMA[ii], MAGMA[min(4, ii + 1)]], wob)
        c.paint_tile64(5 + i, 0, mag_fn)
    for i in range(5):
        c.paint_tile64(10 + i, 0, brushed_metal_tile(
            GOLD[i], GOLD[max(0, i - 1)], GOLD[min(4, i + 1)], seed=130 + i, bevel=True, rivets=(i == 2)))
    c.paint_tile64(15, 0, brushed_metal_tile(PUFFER[0], 0xFFF8D8, PUFFER[1], seed=140, bevel=False))

    # Row 1: puffer(0..3), spine(4..8), white(9), black(10), steel_md..dk(11..14), [15,1]=steel_md
    def puffer_skin_tile(hi_h, md_h, lo_h, seed=1):
        def fn(x, y, w, h):
            # Subtle spotted pufferfish freckles + bumpy pore rings
            n = smooth_noise(x, y, 4.2, seed)
            bump = math.sin(x * 0.9) * math.sin(y * 0.9) * 0.14
            t = blend_jappa(max(0.0, min(1.0, n * 0.8 + 0.1 + bump)), steps=5, snap=0.4)
            col = ramp_sample([lo_h, md_h, hi_h], t)
            # Cute cream-ochre puffer speckle dots
            for dx, dy in ((4, 4), (11, 6), (6, 12), (13, 13)):
                d = math.hypot(x - dx, y - dy)
                if d < 1.8:
                    col = lerp_c(col, 0xFFF2C8, 0.45 * (1.0 - d / 1.8))
            return col
        return fn

    c.paint_tile64(0, 1, puffer_skin_tile(PUFFER[0], PUFFER[1], PUFFER[2], seed=141))
    c.paint_tile64(1, 1, puffer_skin_tile(PUFFER[1], PUFFER[2], PUFFER[3], seed=142))
    c.paint_tile64(2, 1, puffer_skin_tile(PUFFER[2], PUFFER[3], PUFFER[4], seed=143))
    c.paint_tile64(3, 1, puffer_skin_tile(PUFFER[3], PUFFER[4], 0x3E260E, seed=144))

    for i in range(5):
        # Crisp shaded ivory-gold spines (light tip gradient)
        def sp_fn(x, y, w, h, ii=i):
            u = (x + 0.5) / w
            v = (y + 0.5) / h
            cyl = math.sin(u * math.pi)
            t = blend_jappa(max(0.0, min(1.0, (1.0 - v * 0.55) * 0.7 + cyl * 0.3)), steps=5, snap=0.45)
            return ramp_sample([SPINE[min(4, ii + 1)], SPINE[ii], SPINE[max(0, ii - 1)]], t)
        c.paint_tile64(4 + i, 1, sp_fn)

    c.paint_tile64(9, 1, eye_gloss_tile(0xFFFDF2, 0xE6D8B8, glint=True))
    c.paint_tile64(10, 1, pupil_gloss_tile(0x0B080A, 0x2E201E, 0xFFFFFF))
    for k, si in enumerate((1, 2, 3, 4)):
        c.paint_tile64(11 + k, 1, brushed_metal_tile(
            STEEL[si], STEEL[max(0, si - 1)], STEEL[min(4, si + 1)], seed=150 + k, bevel=True))
    c.paint_tile64(15, 1, brushed_metal_tile(STEEL[2], STEEL[1], STEEL[3], seed=155, bevel=True))

    # wrap (rope + brass hilt): 64px (0,8)->(8,12) = 256px (0,32)->(32,48) [32x16]
    def hilt_wrap(x, y, w, h):
        coord = x * 1.15 + y * 0.85
        strand = int(coord // 5) % 2
        p = (coord % 5) / 5.0
        if p < 0.14 or p > 0.86:
            return hx(0x2E1E10)
        ridge = math.sin(p * math.pi)
        if strand == 0:
            # Braided golden-hemp rope
            return ramp_sample([0x8C6226, 0xC69440, 0xF2CE74], ridge)
        else:
            # Contrasting dark leather / oiled cord wrap with brass glint
            return ramp_sample([0x3E2818, 0x6A482A, 0xA87A40], ridge)
    c.paint_uv64(0, 8, 8, 12, hilt_wrap)

    # hide (golden-ochre spiny pufferfish hide with cream spots & warm glowing magma seams):
    # 64px (8,8)->(16,16) = 256px (32,32)->(64,64) [32x32]
    def puffer_hide(x, y, w, h):
        u = x / float(w - 1)
        v = y / float(h - 1)
        # Countershaded golden-ochre puffer hide (creamy belly toward bottom/left, warm amber-tan back)
        n = smooth_noise(x, y, 5.0, 161)
        patch = smooth_noise(x, y, 9.0, 162)
        base_t = max(0.0, min(1.0, (1.0 - v * 0.35) * 0.52 + patch * 0.42 + (n - 0.5) * 0.18))
        base_t = blend_jappa(base_t, steps=6, snap=0.45)
        col = ramp_sample([0x6E441A, 0x9E6B2A, 0xCC943C, 0xE8BD62, 0xFCE8AE], base_t)
        # Crisp Jappa spiny pufferfish spots (warm russet-brown rings + pale cream dots!)
        spots = [(7, 7, 3.2, True), (22, 6, 3.0, True), (14, 17, 3.6, True),
                 (6, 25, 2.8, False), (25, 22, 3.2, False), (19, 12, 2.2, False)]
        for sx, sy, sr, dark in spots:
            d = math.hypot(x - sx, y - sy)
            if d < sr:
                if dark:
                    col = lerp_c(col, 0x5A3414, 0.52 * (1.0 - d / sr) + 0.15)
                else:
                    col = lerp_c(col, 0xFFF3C8, 0.62 * (1.0 - d / sr))
        # Subtle spiny tubercle pimples
        for px, py in ((11, 4), (27, 13), (4, 16), (17, 27)):
            d = math.hypot(x - px, y - py)
            if d < 1.3:
                col = hx(0xFFF6D6)
            elif d < 2.2:
                col = lerp_c(col, 0x7A4A1C, 0.45)
        # Glowing warm ember crack winding cleanly across puffer hide (matches model's glowing cracks!)
        cx_line = 12 + 3.2 * math.sin(y * 0.24)
        dist_crack = abs(x - cx_line)
        if 4 <= y <= 24 and dist_crack < 2.1:
            if dist_crack < 0.7:
                col = hx(0xFFF4B4)
            elif dist_crack < 1.3:
                col = hx(0xFF9820)
            else:
                col = lerp_c(col, 0xB84610, 0.65)
        # Horizontal branch crack
        if 12 <= x <= 23 and abs(y - (18 + 1.2 * math.cos(x * 0.4))) < 1.6:
            d2 = abs(y - (18 + 1.2 * math.cos(x * 0.4)))
            col = hx(0xFFF0A8) if d2 < 0.65 else hx(0xFF8818)
        return col
    c.paint_uv64(8, 8, 16, 16, puffer_hide)

    # vein (molten magma core vein down the blade): 64px (16,8)->(20,24) = 256px (64,32)->(80,96) [16x64]
    def magma_vein(x, y, w, h):
        u = (x + 0.5) / w
        center_off = 0.08 * math.sin(y * 0.26)
        d = abs(u - (0.5 + center_off))
        pulse = 0.5 + 0.5 * math.sin(y * 0.32 + x * 0.2)
        if d > 0.42:
            return hx(0x461A0C)
        if d > 0.30:
            return ramp_sample([0x8C2A0A, 0xC85212], pulse)
        if d > 0.16:
            return ramp_sample([0xE67614, 0xFFB830], pulse)
        return ramp_sample([0xFFD85C, 0xFFFBE0], 0.35 + pulse * 0.65)
    c.paint_uv64(16, 8, 20, 24, magma_vein)

    # steel_flat: 64px (44,4)->(60,8) = 256px (176,16)->(240,32) [64x16]
    # Hammered forged obsidian-gunmetal with subtle bronze heat-sheen (reads sharp, NOT pitch black!)
    def steel_flat(x, y, w, h):
        u = x / float(w - 1)
        hammer = smooth_noise(x, y, 4.5, 171)
        band = 0.5 + 0.3 * math.sin(u * 10.0 + hammer * 2.2)
        t = blend_jappa(max(0.0, min(1.0, u * 0.72 + (1.0 - band) * 0.28)), steps=7, snap=0.45)
        col = ramp_sample([0x969AA6, 0x6A6C76, 0x4A4A54, 0x33323B, 0x222028], t)
        if u < 0.22:
            col = lerp_c(col, 0xB8BCC8, 0.35)
        # Subtle warm ember reflection near center edge
        if 0.68 < u < 0.90 and hammer > 0.62:
            col = lerp_c(col, 0x8A5236, 0.22)
        if y == 0 or y == h - 1:
            col = lerp_c(col, 0x1A1820, 0.45)
        return col
    c.paint_uv64(44, 4, 60, 8, steel_flat)

    # steel_bevel: 64px (60,4)->(64,20) = 256px (240,16)->(256,80) [16x64]
    def steel_bevel(x, y, w, h):
        u = x / float(w - 1)
        glint = 0.5 + 0.5 * math.sin(y * 0.25 + u * 2.0)
        col = ramp_sample([0xFFDFA0, 0xB8B8C2, 0x747480, 0x4A4A54, 0x2E2D36], u * 0.9 + 0.05)
        if u < 0.16:
            col = lerp_c(col, 0xFFF2C8, 0.58 * glint + 0.22)
        elif u < 0.30:
            col = lerp_c(col, 0xFF9E38, 0.25)
        return col
    c.paint_uv64(60, 4, 64, 20, steel_bevel)

    c.save("pufferblade.png")


# ======================================================================================
# 3. SWORDFISH SWORD (256x256)
# ======================================================================================

def build_swordfish_sword():
    c = Canvas()
    NAVY = [0x6E8BE0, 0x4660B4, 0x2E4288, 0x1E2A5C, 0x131A3C]       # Iridescent cobalt-indigo
    SILVER = [0xFFFFFF, 0xE6EEF8, 0xC2CEE4, 0x8E9EC4, 0x5C6890]     # Pearly silver-white scales
    # Gleaming ivory-bone bill fused with shimmering aqua-diamond edge!
    BILL = [0xFFFFF4, 0xE4FFF6, 0x82F2E2, 0x3ACBC2, 0x1A7E86]
    LEATHER = [0xD4A26A, 0xAE7A46, 0x8A5A30, 0x663E20, 0x442814]    # Warm maritime hemp/leather

    # Row 0: navy(0..4), silver(5..9), dia/bill(10..14), leather_hi(15)
    for i in range(5):
        c.paint_tile64(i, 0, scale_tile(
            NAVY[min(4, i + 1)], NAVY[i], lerp_c(NAVY[max(0, i - 1)], 0x72C4F0, 0.3),
            rim_hex=0x7AC8F8 if i < 2 else NAVY[max(0, i - 1)], seed=210 + i, cell_w=8, cell_h=6))
    for i in range(5):
        c.paint_tile64(5 + i, 0, scale_tile(
            SILVER[min(4, i + 1)], SILVER[i], SILVER[max(0, i - 1)],
            rim_hex=0xFFFFFF, seed=220 + i, cell_w=8, cell_h=6))
    for i in range(5):
        # Blend creamy ivory sheen into hi/lt with aqua-diamond depth
        c.paint_tile64(10 + i, 0, brushed_metal_tile(
            BILL[i], BILL[max(0, i - 1)], BILL[min(4, i + 1)], seed=230 + i, diagonal=True, bevel=True))
    c.paint_tile64(15, 0, leather_rope_tile(LEATHER[1], LEATHER[0], 0xF0CA94, strand_w=5, seed=240))

    # Row 1: leather(0..3), black(4), white(5), silver_md(6), navy_hi(7)..navy_dk(9), navy_lo(10..11)..
    for i in range(4):
        c.paint_tile64(i, 1, leather_rope_tile(
            LEATHER[min(4, i + 1)], LEATHER[i + 1], LEATHER[i], strand_w=5, seed=241 + i))
    c.paint_tile64(4, 1, pupil_gloss_tile(0x090C16, 0x1E2A48, 0xFFFFFF))
    c.paint_tile64(5, 1, eye_gloss_tile(0xFFFFFF, 0xDCE6F6, glint=True))
    c.paint_tile64(6, 1, scale_tile(SILVER[3], SILVER[2], SILVER[1], rim_hex=0xFFFFFF, seed=250))
    for k, ni in enumerate((0, 2, 4, 3, 3, 3, 3, 2, 2)):
        c.paint_tile64(7 + k, 1, scale_tile(
            NAVY[min(4, ni + 1)], NAVY[ni], NAVY[max(0, ni - 1)], seed=255 + k))

    # cord (maritime rope wrap): 64px (0,8)->(4,12) = 256px (0,32)->(16,48) [16x16]
    def rope_wrap(x, y, w, h):
        p = (x % 5) / 5.0
        twist = math.sin(p * math.pi)
        diag = 0.5 + 0.5 * math.sin((y * 1.15 - x * 0.65) * 1.2)
        if p < 0.14 or p > 0.86:
            return hx(0x362010)
        return ramp_sample([0x5A361C, 0x8E5E34, 0xC49058, 0xE8C288], twist * 0.72 + diag * 0.28)
    c.paint_uv64(0, 8, 4, 12, rope_wrap)

    # bevel (gleaming ivory-bone serrated bill edge with aqua core sheen!):
    # 64px (16,8)->(20,24) = 256px (64,32)->(80,96) [16x64]
    def bill_bevel(x, y, w, h):
        u = x / float(w - 1)
        # Fine ivory-bone serration notches along the outer cutting edge!
        serr = (y % 8)
        is_tooth = (u < 0.22 and serr in (1, 2, 3))
        if is_tooth:
            return hx(0xFFFFFA) if serr == 2 else hx(0xE8FFF8)
        # Smooth gleaming transition: razor ivory-white edge -> iridescent aqua -> sea-teal bevel shadow
        col = ramp_sample([0xFFFFFF, 0xF2FFF8, 0xA8F8EC, 0x52E2D4, 0x26A8AE], u)
        # Fluted bone lengthwise striations
        if x in (5, 6, 10):
            col = lerp_c(col, 0xFFFFFF, 0.28)
        # Crisp bright sheen diagonal glint
        if abs((y % 28) - 10 - x * 0.6) < 2.0 and u < 0.75:
            col = lerp_c(col, 0xFFFFFF, 0.50)
        return col
    c.paint_uv64(16, 8, 20, 24, bill_bevel)

    # countershade (iridescent cobalt back -> shimmering aqua lateral line -> pearly silver-white scales):
    # 64px (24,4)->(40,8) = 256px (96,16)->(160,32) [64x16]
    def countershade(x, y, w, h):
        u = x / float(w - 1)
        # Scalloped overlapping fish scales!
        row = y // 5
        ox = 4 if (row % 2) else 0
        lx = ((x + ox) % 8) - 3.5
        ly = (y % 5) / 4.0
        dist = math.sqrt((lx / 4.2) ** 2 + (ly * 0.92) ** 2)
        base = ramp_sample([0xF8FCFF, 0xDCE6F6, 0xB8CCE8, 0x6AA8DA, 0x3D62B8, 0x263A80, 0x16204A], u)
        # Shimmering iridescent aqua lateral line right down the middle
        lat = math.exp(-((u - 0.40) / 0.10) ** 2)
        base = lerp_c(base, 0x76F4F8, lat * 0.42)
        if dist > 0.95:
            base = lerp_c(base, 0x1A2850, 0.32)
        elif dist > 0.78:
            base = lerp_c(base, 0xFFFFFF, 0.25)
        elif dist < 0.45:
            base = lerp_c(base, 0xFFFFFF, 0.16)
        return base
    c.paint_uv64(24, 4, 40, 8, countershade)

    # fin (translucent aqua-to-cobalt dorsal sail fin with curved bone rays):
    # 64px (40,4)->(56,12) = 256px (160,16)->(224,48) [64x32]
    def fin_pic(x, y, w, h):
        u = x / float(w - 1)
        v = y / float(h - 1)
        ray_p = (y % 6) / 5.0
        is_ray = ray_p < 0.32
        edge_t = max(0.0, min(1.0, u * 0.95))
        if is_ray:
            col = ramp_sample([0xB4FFF8, 0x64D8EC, 0x3A68B8, 0x1E2C62], edge_t)
        else:
            col = ramp_sample([0x62E6EC, 0x329AC6, 0x244288, 0x151E46], edge_t)
        if u < 0.10:
            col = lerp_c(col, 0xD8FFF8, 0.42)
        return col
    c.paint_uv64(40, 4, 56, 12, fin_pic)

    # tail (forked crescent tail fin with vertical rays & iridescent aqua sheen):
    # 64px (56,4)->(64,20) = 256px (224,16)->(256,80) [32x64]
    def tail_pic(x, y, w, h):
        v = y / float(h - 1)
        ray_p = (x % 6) / 5.0
        is_ray = ray_p < 0.32
        if is_ray:
            col = ramp_sample([0xA8F6FC, 0x52B2DC, 0x3258A8, 0x1B2654], v)
        else:
            col = ramp_sample([0x4ECAE2, 0x2C78B4, 0x203878, 0x121A3C], v)
        return col
    c.paint_uv64(56, 4, 64, 20, tail_pic)

    c.save("swordfish_sword.png")


# ======================================================================================
# 4. CRUCIFIX & HOLY SILVER CRUCIFIX (256x256 each)
# ======================================================================================

def build_crucifix_atlas(filename, holy_silver=False):
    c = Canvas()
    # Palettes
    if not holy_silver:
        # Carved dark walnut + warm gilded brass/gold cathedral crucifix
        WOOD_LO, WOOD_MD, WOOD_HI = 0x1C0F09, 0x341D12, 0x583420
        MET_DEEP, MET_LO, MET_MD, MET_HI, MET_SPEC = 0x5C3E0E, 0x9E721E, 0xDAAC3E, 0xFBE086, 0xFFF8CC
        HALO_CORE, HALO_EDGE = 0xFFFBE0, 0xF6C85A
        GEM_R = [0x6A0410, 0xB80C24, 0xEE2238, 0xFF8C94, 0xFFFFFF]
        GEM_W = [0xD4B66A, 0xF2E2A8, 0xFFF8DC, 0xFFFFFF]
        NAIL_LO, NAIL_HI = 0x464B52, 0x9DA6B0
        BORDER_GOLD = 0xD8AB3E
    else:
        # Deep smoky ebony-walnut + gleaming consecrated holy silver cathedral crucifix
        WOOD_LO, WOOD_MD, WOOD_HI = 0x120D0F, 0x261B1E, 0x443138
        MET_DEEP, MET_LO, MET_MD, MET_HI, MET_SPEC = 0x5E6C84, 0x92A2BA, 0xC8D4E6, 0xEDF4FF, 0xFFFFFF
        HALO_CORE, HALO_EDGE = 0xFFFFFF, 0xB8E4FF
        GEM_R = [0x6A061A, 0xBA0E32, 0xF02448, 0xFF94A8, 0xFFFFFF]
        GEM_W = [0x7EC8F4, 0xC0EBFF, 0xECFAFF, 0xFFFFFF]
        NAIL_LO, NAIL_HI = 0x7A8CA6, 0xE6F2FF
        BORDER_GOLD = 0xC8D6EA

    # Warm carved antique ivory (NO white-bleed bug on holy_silver!)
    IVORY_DEEP, IVORY_SHADE, IVORY, IVORY_HI = 0x9F7E5A, 0xCAA982, 0xEBD4B2, 0xFAF0DE
    HAIR_LO, HAIR_MD, HAIR_HI = 0x2E1A10, 0x4C2E1D, 0x704830
    CLOTH_LO, CLOTH_MD, CLOTH_HI = 0xAEA28C, 0xD8CEBC, 0xF5F0E4
    BONE_DARK, BONE_SHADE, BONE, BONE_HI = 0x2E261E, 0xB2A68C, 0xE2D9C4, 0xF8F3E6
    THORN_LO, THORN_MD, THORN_HI = 0x262412, 0x423E1E, 0x6C6636
    BLOOD_LO, BLOOD_HI = 0x680610, 0xC81422
    PARCH_LO, PARCH_HI, INK = 0xD6C69C, 0xF4EBD0, 0x2B1A10

    # wood_v: UV (0,0)->(2,8) = 256px (0,0)->(32,128)
    c.paint_uv16(0, 0, 2, 8, wood_grain_tile(WOOD_LO, WOOD_MD, WOOD_HI, vertical=True, seed=301))
    # wood_h: UV (2,0)->(10,2) = 256px (32,0)->(160,32)
    c.paint_uv16(2, 0, 10, 2, wood_grain_tile(WOOD_LO, WOOD_MD, WOOD_HI, vertical=False, seed=302))
    # wood_end: UV (2,2)->(4,4) = 256px (32,32)->(64,64)
    def wood_end(x, y, w, h):
        d = math.hypot((x - (w - 1) * 0.5) * 1.0, (y - (h - 1) * 0.5) * 1.0)
        ring = 0.5 + 0.5 * math.sin(d * 1.35 + smooth_noise(x, y, 4.0, 303) * 1.4)
        return ramp_sample([WOOD_LO, WOOD_MD, WOOD_HI], blend_jappa(ring, steps=5, snap=0.45))
    c.paint_uv16(2, 2, 4, 4, wood_end)

    # gold / holy silver plain: UV (4,2)->(6,4)
    c.paint_uv16(4, 2, 6, 4, brushed_metal_tile(MET_MD, MET_HI, MET_LO, seed=304, diagonal=True, bevel=True))
    # gold_engraved / filigree: UV (6,2)->(8,4)
    c.paint_uv16(6, 2, 8, 4, filigree_tile(MET_DEEP, MET_LO, MET_MD, MET_HI, MET_SPEC, seed=305))
    # gold_dark / antique recessed trim: UV (8,2)->(10,4)
    def gold_dark(x, y, w, h):
        flute = 0.5 + 0.5 * math.sin((x + y) * 0.85)
        return ramp_sample([MET_DEEP, MET_LO, MET_MD], blend_jappa(flute, steps=5, snap=0.45))
    c.paint_uv16(8, 2, 10, 4, gold_dark)

    # ivory skin swatches: (10,0)->(12,2), (12,0)->(14,2), (14,0)->(16,2)
    def ivory_fn(lo, md, hi, seed):
        def fn(x, y, w, h):
            u, v = x / max(1.0, w - 1), y / max(1.0, h - 1)
            n = (smooth_noise(x, y, 6.0, seed) - 0.5) * 0.14
            t = blend_jappa(max(0.0, min(1.0, (1.0 - v * 0.35 - u * 0.18) + n)), steps=5, snap=0.4)
            return ramp_sample([lo, md, hi], t)
        return fn
    c.paint_uv16(10, 0, 12, 2, ivory_fn(IVORY_SHADE, IVORY, IVORY_HI, 310))
    c.paint_uv16(12, 0, 14, 2, ivory_fn(IVORY_DEEP, IVORY_SHADE, IVORY, 311))
    c.paint_uv16(14, 0, 16, 2, ivory_fn(IVORY, IVORY_HI, 0xFFFBF2, 312))

    # hair (8,4)->(10,6), beard (8,6)->(10,8)
    def hair_fn(vertical_wave, seed):
        def fn(x, y, w, h):
            strand = 0.5 + 0.5 * math.sin(x * 0.95 + math.sin(y * 0.25) * 1.4 + seed)
            n = (smooth_noise(x, y, 4.0, seed) - 0.5) * 0.18
            t = blend_jappa(max(0.0, min(1.0, strand * 0.78 + 0.14 + n)), steps=5, snap=0.45)
            return ramp_sample([HAIR_LO, HAIR_MD, HAIR_HI], t)
        return fn
    c.paint_uv16(8, 4, 10, 6, hair_fn(True, 320))
    c.paint_uv16(8, 6, 10, 8, hair_fn(True, 321))

    # cloth (10,6)->(12,8), cloth_shade (12,6)->(14,8) — soft woven linen pleats!
    def linen_fn(lo, md, hi, seed):
        def fn(x, y, w, h):
            pleat = 0.5 + 0.5 * math.sin(x * 0.62 + math.sin(y * 0.18) * 0.8)
            weave = 0.06 if ((x + y) % 2 == 0) else -0.04
            t = blend_jappa(max(0.0, min(1.0, pleat * 0.8 + 0.15 + weave)), steps=5, snap=0.42)
            return ramp_sample([lo, md, hi], t)
        return fn
    c.paint_uv16(10, 6, 12, 8, linen_fn(CLOTH_MD, CLOTH_HI, 0xFFFCF4, 330))
    c.paint_uv16(12, 6, 14, 8, linen_fn(CLOTH_LO, CLOTH_MD, CLOTH_HI, 331))

    # thorn (14,2)->(16,4)
    def thorn_fn(x, y, w, h):
        twist = 0.5 + 0.5 * math.sin((x * 1.1 + y * 0.7) * 0.9)
        return ramp_sample([THORN_LO, THORN_MD, THORN_HI], blend_jappa(twist, steps=5, snap=0.4))
    c.paint_uv16(14, 2, 16, 4, thorn_fn)

    # blood (14,4)->(15,5)
    c.paint_uv16(14, 4, 15, 5, lambda x, y, w, h: ramp_sample([BLOOD_HI, BLOOD_LO], y / max(1.0, h - 1)))

    # nail (15,4)->(16,5)
    def nail_fn(x, y, w, h):
        d = math.hypot((x + 0.5) / w - 0.35, (y + 0.5) / h - 0.32)
        return ramp_sample([0xFFFFFF if holy_silver else 0xCED8E2, NAIL_HI, NAIL_LO], min(1.0, d * 1.25))
    c.paint_uv16(15, 4, 16, 5, nail_fn)

    # halo (14,5)->(16,7)
    def halo_fn(x, y, w, h):
        d = math.hypot((x + 0.5) / w - 0.5, (y + 0.5) / h - 0.5)
        return ramp_sample([HALO_CORE, HALO_EDGE], min(1.0, d * 1.6))
    c.paint_uv16(14, 5, 16, 7, halo_fn)

    # gem_red (8,8)->(9,9) [16x16] — faceted ruby cabochon with crisp centered diagonal glint!
    def gem_fn(pal):
        def fn(x, y, w, h):
            u, v = (x + 0.5) / w, (y + 0.5) / h
            edge = max(abs(u - 0.5), abs(v - 0.5)) * 2.0
            man = (abs(u - 0.5) + abs(v - 0.5)) * 1.4
            if edge > 0.84:
                return hx(pal[0])
            if man > 0.72:
                return hx(pal[1] if (u + v) > 1.0 else pal[2])
            if math.hypot(u - 0.36, v - 0.34) < 0.13:
                return hx(pal[-1])
            return ramp_sample(pal[1:4], max(0.0, min(1.0, 1.0 - (u * 0.45 + v * 0.55))))
        return fn
    c.paint_uv16(8, 8, 9, 9, gem_fn(GEM_R))
    # gem_white (9,8)->(10,9) [16x16] — radiant pearl/celestial diamond!
    c.paint_uv16(9, 8, 10, 9, gem_fn(GEM_W))

    # bone (4,8)->(6,10)
    c.paint_uv16(4, 8, 6, 10, bone_tile(BONE_SHADE, BONE, BONE_HI, seed=340))

    # plaque (0,8)->(4,10) = 256px (0,128)->(64,160) [64x32] — Crisp aged parchment INRI titulus!
    LETTERS = {
        "I": ["###", ".#.", ".#.", ".#.", ".#.", ".#.", "###"],
        "N": ["#...#", "##..#", "#.#.#", "#.#.#", "#..##", "#...#", "#...#"],
        "R": ["###.", "#..#", "#..#", "###.", "#.#.", "#..#", "#..#"],
    }
    def plaque_fn(x, y, w, h):
        # Beveled gilded / holy-silver frame with tiny corner rivets
        if x <= 2 or x >= w - 3 or y <= 2 or y >= h - 3:
            is_hi = (x < 3 or y < 3) and not (x >= w - 3 and y >= h - 3)
            col = hx(MET_HI if is_hi else MET_LO)
            if (x in (1, w - 2) and y in (1, h - 2)):
                col = hx(MET_SPEC)
            return col
        if x == 3 or x == w - 4 or y == 3 or y == h - 4:
            return hx(MET_DEEP)
        # Aged parchment curl shading
        n = (smooth_noise(x, y, 6.0, 350) - 0.5) * 0.16
        edge_d = min(x - 3, w - 4 - x, y - 3, h - 4 - y) / 6.0
        col = lerp_c(PARCH_LO, PARCH_HI, max(0.0, min(1.0, min(1.0, edge_d) * 0.7 + 0.25 + n)))
        # Crisp serif INRI lettering (total widths 3+2+5+2+4+2+3 = 21 cols * 2px = 42px -> start x=11)
        tx = (x - 11)
        ty = (y - 9)
        if 0 <= ty < 14 and tx >= 0:
            gx_cell = tx // 2
            gy_cell = ty // 2
            cx = 0
            for ch in "INRI":
                gl = LETTERS[ch]
                gw = len(gl[0])
                if cx <= gx_cell < cx + gw:
                    if gl[gy_cell][gx_cell - cx] == "#":
                        return hx(INK)
                    break
                cx += gw + 2
        return col
    c.paint_uv16(0, 8, 4, 10, plaque_fn)

    # skull_face (6,8)->(8,10) = 256px (96,128)->(128,160) [32x32] — sculpted miniature Golgotha skull!
    def skull_fn(x, y, w, h):
        u, v = (x + 0.5) / w, (y + 0.5) / h
        col = ramp_sample([BONE_SHADE, BONE, BONE_HI], max(0.0, min(1.0, 1.0 - abs(u - 0.45) * 0.8 - v * 0.45)))
        # Rounded skull shading edges
        if y < 3 or y > 28 or x < 2 or x > 29:
            col = lerp_c(col, BONE_SHADE, 0.55)
        # Sunken dark eye sockets with soft bony brow rim
        for ex in (0.31, 0.69):
            ed = math.hypot((u - ex) / 0.14, (v - 0.42) / 0.14)
            if ed < 0.82:
                return hx(BONE_DARK)
            elif ed < 1.08:
                col = lerp_c(col, BONE_SHADE, 0.72)
        # Nasal cavity
        if abs(u - 0.5) < 0.085 * (1.0 - max(0.0, 0.62 - v) * 4.5) and 0.52 <= v <= 0.66:
            return hx(BONE_DARK)
        # Cheekbone highlight
        if 0.55 <= v <= 0.64 and (0.14 <= u <= 0.28 or 0.72 <= u <= 0.86):
            col = lerp_c(col, BONE_HI, 0.55)
        # Teeth row
        if 0.76 <= v <= 0.88 and 0.24 <= u <= 0.76:
            tooth_p = ((x - 8) % 4)
            if tooth_p == 0 or y == 25:
                return hx(BONE_DARK)
            return hx(BONE_HI if y < 27 else BONE)
        return col
    c.paint_uv16(6, 8, 8, 10, skull_fn)

    # face (4,4)->(8,8) = 256px (64,64)->(128,128) [64x64]
    # Serene bowed carved ivory face with flowing parted locks, crown drops, closed lids, nose & beard!
    def face_fn(x, y, w, h):
        u, v = (x + 0.5) / w, (y + 0.5) / h
        # Flowing parted dark chestnut hair framing the face
        is_hair = (u < 0.14 or u > 0.86 or v < 0.11 or
                   (v < 0.20 and not (0.31 < u < 0.69)) or
                   (v > 0.74) or
                   (v > 0.58 and (u < 0.24 or u > 0.76)))
        if is_hair:
            strand = 0.5 + 0.5 * math.sin(x * 0.75 + math.sin(y * 0.18) * 1.4)
            col = ramp_sample([HAIR_LO, HAIR_MD, HAIR_HI], blend_jappa(strand, steps=4, snap=0.5))
            # Soft hair parting center line
            if v < 0.18 and abs(u - 0.5) < 0.03:
                col = lerp_c(col, HAIR_LO, 0.7)
            return col
        # Carved ivory facial planes (lit forehead & cheekbones, shadowed hollows)
        cheek = math.hypot((u - 0.5) / 0.36, (v - 0.44) / 0.38)
        col = ramp_sample([IVORY_HI, IVORY, IVORY_SHADE, IVORY_DEEP], max(0.0, min(1.0, cheek * 0.78)))
        # Tiny crimson droplets beneath crown of thorns
        for bx, by, br in ((0.27, 0.22, 0.042), (0.72, 0.23, 0.038), (0.58, 0.19, 0.030)):
            if math.hypot(u - bx, (v - by) * 0.75) < br:
                return hx(BLOOD_HI if v < by else BLOOD_LO)
        # Brows
        for bx0, bx1 in ((0.20, 0.41), (0.59, 0.80)):
            by = 0.38 + (0.015 if bx0 < 0.5 else 0.015) * (1.0 - abs(u - (bx0 + bx1) * 0.5) / 0.11)
            if bx0 <= u <= bx1 and abs(v - by) < 0.025:
                return hx(HAIR_MD)
        # Peaceful closed eyelids & gentle eye hollow
        for ex in (0.31, 0.69):
            if abs(u - ex) < 0.095:
                if abs(v - 0.45) < 0.022:
                    return hx(HAIR_LO)
                elif 0.40 < v < 0.51:
                    col = lerp_c(col, IVORY_DEEP, 0.42)
        # Sculpted slender nose bridge
        if abs(u - 0.5) < 0.055 and 0.42 <= v <= 0.64:
            col = hx(IVORY_HI if u < 0.50 else IVORY_SHADE)
        if abs(u - 0.5) < 0.075 and 0.62 <= v <= 0.66:
            col = lerp_c(col, IVORY_DEEP, 0.55)
        # Moustache & gentle sculpted mouth
        if 0.67 <= v <= 0.73 and 0.26 <= u <= 0.74:
            strand = 0.5 + 0.5 * math.sin(x * 0.9)
            return ramp_sample([HAIR_LO, HAIR_MD, HAIR_HI], strand * 0.7)
        if 0.73 < v <= 0.76 and 0.40 <= u <= 0.60:
            return hx(0x744038)
        return col
    c.paint_uv16(4, 4, 8, 8, face_fn)

    # torso (10,2)->(14,6) = 256px (160,32)->(224,96) [64x64]
    def torso_fn(x, y, w, h):
        u, v = (x + 0.5) / w, (y + 0.5) / h
        col = hx(IVORY)
        # Side curvature shading
        side = abs(u - 0.5) * 2.0
        col = ramp_sample([IVORY_HI, IVORY, IVORY_SHADE, IVORY_DEEP], min(1.0, side * 0.85))
        # Pectorals
        for px in (0.31, 0.69):
            pd = math.hypot((u - px) / 0.19, (v - 0.24) / 0.13)
            if pd < 0.88:
                col = lerp_c(col, IVORY_HI, (1.0 - pd) * 0.55)
            elif v > 0.36 and v < 0.41 and abs(u - px) < 0.18:
                col = lerp_c(col, IVORY_DEEP, 0.72)
        # Sternum furrow
        if abs(u - 0.5) < 0.045 and v < 0.42:
            col = lerp_c(col, IVORY_SHADE, 0.65)
        # Soft anatomical ribs along flanks
        if v >= 0.46 and (u < 0.30 or u > 0.70):
            rib = 0.5 + 0.5 * math.sin((v - 0.46) * 44.0)
            col = lerp_c(col, IVORY_DEEP if rib < 0.38 else IVORY_HI, 0.40)
        # Side spear wound & ruby trickle (viewer's left)
        if math.hypot((u - 0.20) / 0.055, (v - 0.60) / 0.065) < 1.0:
            return hx(BLOOD_HI)
        if 0.19 <= u <= 0.23 and 0.64 <= v <= 0.86:
            return hx(BLOOD_LO if v > 0.75 else BLOOD_HI)
        return col
    c.paint_uv16(10, 2, 14, 6, torso_fn)

    # abdomen (0,10)->(4,14) = 256px (0,160)->(64,224) [64x64]
    def abs_fn(x, y, w, h):
        u, v = (x + 0.5) / w, (y + 0.5) / h
        side = abs(u - 0.5) * 2.0
        col = ramp_sample([IVORY_HI, IVORY, IVORY_SHADE, IVORY_DEEP], min(1.0, side * 0.85))
        if abs(u - 0.5) < 0.05 and v < 0.85:
            col = lerp_c(col, IVORY_SHADE, 0.55)
        for band_v in (0.24, 0.48, 0.70):
            if abs(v - band_v) < 0.025 and 0.25 <= u <= 0.75:
                col = lerp_c(col, IVORY_SHADE, 0.52)
        if math.hypot((u - 0.5) / 0.06, (v - 0.60) / 0.06) < 1.0:
            col = lerp_c(col, IVORY_DEEP, 0.85)
        return col
    c.paint_uv16(0, 10, 4, 14, abs_fn)

    c.save(filename)


# ======================================================================================
# 5. TROMBONE (256x256)
# ======================================================================================

def build_trombone():
    c = Canvas()

    def polished_tube(stops, highlight_pos=0.22, highlight_w=0.14, bounce_col=None, seed=1):
        """Cylindrical mirror-polished lacquered brass / nickel-silver with crisp specular band!"""
        def fn(x, y, w, h):
            u = (x + 0.5) / w
            v = (y + 0.5) / h
            # Rich smooth vertical cylindrical wrap
            base = ramp_sample(stops, v)
            # Crisp razor-clean specular horizon band across curved tube
            spec = math.exp(-((v - highlight_pos) / highlight_w) ** 2)
            base = lerp_c(base, 0xFFFFFF, spec * 0.52)
            # Secondary subtle sky/floor reflection ribbon
            spec2 = math.exp(-((v - (highlight_pos + 0.42)) / (highlight_w * 0.8)) ** 2)
            base = lerp_c(base, stops[0], spec2 * 0.30)
            if bounce_col is not None and v > 0.78:
                base = lerp_c(base, bounce_col, ((v - 0.78) / 0.22) * 0.38)
            # Ultra-subtle brushed lathe micro-lines along the tube
            lathe = 0.03 * math.sin(y * 1.9 + seed)
            base = shift_c(base, lathe * 40, lathe * 34, lathe * 18)
            return base
        return fn

    # brass (0,0)->(4,4) [64x64]: Mirror-polished golden lacquered brass!
    c.paint_uv16(0, 0, 4, 4, polished_tube(
        [0xFFF6C2, 0xF8D970, 0xDDA634, 0xBE8422, 0x925C16],
        highlight_pos=0.20, highlight_w=0.11, bounce_col=0xD47A30, seed=401))

    # brass_dark (4,0)->(8,4) [64x64]: Warm burnished copper-brass shadows & caps!
    c.paint_uv16(4, 0, 8, 4, polished_tube(
        [0xECC05C, 0xC68C2E, 0x9C661A, 0x744610, 0x4E2C0A],
        highlight_pos=0.24, highlight_w=0.12, bounce_col=0x8A3E14, seed=402))

    # brass_bright (8,0)->(12,4) [64x64]: High-gloss sunlit rim, ferrules & crook!
    c.paint_uv16(8, 0, 12, 4, polished_tube(
        [0xFFFFEA, 0xFFF2B6, 0xF4D06C, 0xD8A63C, 0xB88224],
        highlight_pos=0.18, highlight_w=0.14, bounce_col=0xE8B454, seed=403))

    # nickel (12,0)->(16,4) [64x64]: Mirror-polished nickel-silver inner slide & mouthpiece!
    c.paint_uv16(12, 0, 16, 4, polished_tube(
        [0xFFFFFF, 0xECF2FA, 0xC8D2DE, 0x9BA6B4, 0x727D8C],
        highlight_pos=0.20, highlight_w=0.10, bounce_col=0x90A0B8, seed=404))

    # rubber (0,4)->(4,8) [64x64]: Dense matte charcoal-black vulcanized rubber bumper
    def rubber_fn(x, y, w, h):
        v = (y + 0.5) / h
        n = (smooth_noise(x, y, 5.0, 405) - 0.5) * 0.08
        t = max(0.0, min(1.0, v + n))
        return ramp_sample([0x3A3D44, 0x26282E, 0x16171B, 0x0E0F12], t)
    c.paint_uv16(0, 4, 4, 8, rubber_fn)

    # cork (4,4)->(8,8) [64x64]: Warm natural speckled water-key cork pad
    def cork_fn(x, y, w, h):
        v = (y + 0.5) / h
        col = ramp_sample([0xDEC08E, 0xC49862, 0x9A6E40, 0x78502C], v)
        n = hash2(x // 2, y // 2, 406)
        if n > 0.84:
            col = lerp_c(col, 0x563418, 0.55)
        elif n < 0.14:
            col = lerp_c(col, 0xF4DCAC, 0.35)
        return col
    c.paint_uv16(4, 4, 8, 8, cork_fn)

    # mouth (8,4)->(12,8) [64x64]: Warm copper-gold bell interior graded along u (center=throat, ends=rim)!
    def bell_mouth(x, y, w, h):
        d = abs((x + 0.5) / w - 0.5) * 2.0  # 0 at deep throat, 1 at gleaming rim
        if d > 0.88:
            t = (d - 0.88) / 0.12
            return ramp_sample([0xF4C860, 0xFFF4BC, 0xFFFFFF], t * 0.9)
        elif d > 0.72:
            t = (d - 0.72) / 0.16
            return ramp_sample([0xD4822E, 0xECA840, 0xF8D46A], t)
        else:
            # Deep burnished rose-copper curving smoothly into velvety dark espresso throat
            t = (d / 0.72) ** 1.45
            col = ramp_sample([0x201008, 0x4A220E, 0x8A4218, 0xC86C24], t)
            # Subtle lathe spin specular sheen ring inside the copper bell
            ring = 0.08 * math.sin(d * 34.0)
            col = shift_c(col, ring * 70, ring * 45, ring * 20)
            return col
    c.paint_uv16(8, 4, 12, 8, bell_mouth)

    # cup (12,4)->(16,8) [64x64]: Mirror-polished silver mouthpiece cup!
    def cup_fn(x, y, w, h):
        d = abs((x + 0.5) / w - 0.5) * 2.0
        if d > 0.70:
            t = (d - 0.70) / 0.30
            return ramp_sample([0xCFD6DF, 0xF2F6FC, 0xFFFFFF], t)
        t = (d / 0.70) ** 1.4
        return ramp_sample([0x14161A, 0x444A54, 0x8A94A2, 0xC6CFD8], t)
    c.paint_uv16(12, 4, 16, 8, cup_fn)

    # brass_shadow (0,8)->(4,12) [64x64]: Deep bronze-copper shadow
    c.paint_uv16(0, 8, 4, 12, polished_tube(
        [0xB07824, 0x845414, 0x5E380C, 0x3E2408],
        highlight_pos=0.25, highlight_w=0.14, bounce_col=0x6A3010, seed=409))

    c.save("trombone.png")


if __name__ == "__main__":
    build_leviathan_blade()
    build_pufferblade()
    build_swordfish_sword()
    build_crucifix_atlas("crucifix_parts.png", holy_silver=False)
    build_crucifix_atlas("holy_silver_crucifix_parts.png", holy_silver=True)
    build_trombone()
    print("All 6 specialty 256x256 atlases generated successfully.")
