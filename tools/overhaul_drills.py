"""Overhauls all 5 animated 3D mining drills (+ all 12 spin frames each = 65 models)
with crisp 256x256 Mojang Jappa hand-painted texture atlases, rich dedicated face-mapped
detailing (rivets, bevels, vents, caution stripes, pressure gauges, copper cooling pipes,
starlight plasma cores, gothic soul-glow runes & lantern cage), and sculpted extra hardware
while preserving EXACT existing display transforms, DrillHands anchors, and 0 z-fights.

Does NOT touch:
  - iron_drill_bit.json, steel_drill_bit.json, carbide_drill_bit.json, star_drill_bit.json
  - auto_smelt_drill.json
  - any 16x16 2D sprites
  - tools/gunkit.py, tools/gen_drills.py, tools/gen_fusion_tools.py
  - items/*.json definitions, recipes, sounds, or lang files

Usage:
  python tools/overhaul_drills.py
"""
import json
import math
import os
import sys
from collections import OrderedDict

sys.path.insert(0, os.path.dirname(__file__))
from gunkit import (
    FACES, DIRS, rx, ry, rz, mul, apply, element_rotation, set_rotation, rotate, copy, png
)

ROOT = os.path.normpath(os.path.join(os.path.dirname(__file__), ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen")
MODELS = os.path.join(ASSETS, "models", "item")
TEX_ITEM = os.path.join(ASSETS, "textures", "item")

AX, AY = 8.0, 8.0
FRAMES = 12
MOTOR_STEP = 15.0
HAND_STEP = 360.0 / FRAMES
BODY_Z = (2.0, 12.6)
CROSS_Z = 12.6
REACH = 8.2
ATLAS_SIZE = 256
SWATCH_PX = 32  # 8 x 8 grid of 32x32 px swatches (2x2 UV units each)


# ==============================================================================
# Color & Pixel-Art Helpers (Authentic Mojang Jappa: 5-tone hue-shifted ramps,
# soft 1-step edge bevels, subtle AO, zero harsh black outlines, zero noise)
# ==============================================================================

def hex_rgb(c):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255)


def rgb_hex(r, g, b):
    return (max(0, min(255, int(round(r)))) << 16) | (max(0, min(255, int(round(g)))) << 8) | max(0, min(255, int(round(b))))


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    ra, ga, ba = hex_rgb(a)
    rb, gb, bb = hex_rgb(b)
    return rgb_hex(ra + (rb - ra) * t, ga + (gb - ga) * t, ba + (bb - ba) * t)


def ramp(colors, t):
    t = max(0.0, min(1.0, t))
    if len(colors) == 1:
        return colors[0]
    x = t * (len(colors) - 1)
    i = min(int(x), len(colors) - 2)
    return mix(colors[i], colors[i + 1], x - i)


def rgba(c, a=255):
    return ((c >> 16) & 255, (c >> 8) & 255, c & 255, a)


def hhash(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def clamp_int(v, lo, hi):
    return max(lo, min(hi, v))


class Tile:
    """32x32 pixel-art swatch buffer with Mojang Jappa drawing primitives."""

    def __init__(self, w=SWATCH_PX, h=SWATCH_PX):
        self.w = w
        self.h = h
        self.px = [rgba(0xFF00FF, 0)] * (w * h)

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return rgba(0, 0)

    def set(self, x, y, c, a=255):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = rgba(c, a) if isinstance(c, int) else c

    def blend(self, x, y, c, alpha):
        if 0 <= x < self.w and 0 <= y < self.h:
            r0, g0, b0, a0 = self.px[y * self.w + x]
            r1, g1, b1 = hex_rgb(c) if isinstance(c, int) else c[:3]
            if a0 == 0:
                self.px[y * self.w + x] = (r1, g1, b1, int(alpha * 255))
            else:
                r = int(r0 * (1 - alpha) + r1 * alpha)
                g = int(g0 * (1 - alpha) + g1 * alpha)
                b = int(b0 * (1 - alpha) + b1 * alpha)
                self.px[y * self.w + x] = (r, g, b, max(a0, 255))

    def fill(self, fn):
        for y in range(self.h):
            for x in range(self.w):
                self.px[y * self.w + x] = rgba(fn(x, y, self.w, self.h))

    def rect(self, x0, y0, x1, y1, c, alpha=1.0):
        for y in range(max(0, y0), min(self.h, y1 + 1)):
            for x in range(max(0, x0), min(self.w, x1 + 1)):
                if alpha >= 1.0:
                    self.set(x, y, c)
                else:
                    self.blend(x, y, c, alpha)

    def hline(self, x0, x1, y, c, alpha=1.0):
        self.rect(x0, y, x1, y, c, alpha)

    def vline(self, x, y0, y1, c, alpha=1.0):
        self.rect(x, y0, x, y1, c, alpha)

    def bevel_box(self, x0, y0, x1, y1, hi, lo, mid=None, thickness=1, alpha=1.0):
        for t in range(thickness):
            self.hline(x0 + t, x1 - t, y0 + t, hi, alpha)
            self.vline(x0 + t, y0 + t, y1 - t, mix(hi, mid or hi, 0.35), alpha)
            self.hline(x0 + t, x1 - t, y1 - t, lo, alpha)
            self.vline(x1 - t, y0 + t, y1 - t, mix(lo, mid or lo, 0.25), alpha)

    def rivet(self, cx, cy, hi, mid, lo, ao=None):
        """A crisp 2x2 or 3x3 Jappa rivet head with top-left specular & tiny shadow."""
        if ao is not None:
            self.blend(cx + 1, cy + 1, ao, 0.55)
            self.blend(cx, cy + 1, ao, 0.38)
            self.blend(cx + 1, cy, ao, 0.30)
        self.set(cx - 1, cy - 1, hi)
        self.set(cx, cy - 1, mid)
        self.set(cx - 1, cy, mid)
        self.set(cx, cy, lo)

    def bolt_small(self, x, y, hi, lo, ao=None):
        if ao is not None:
            self.blend(x, y + 1, ao, 0.45)
        self.set(x, y, hi)
        self.set(x + 1, y, lo)

    def hex_bolt(self, cx, cy, hi, mid, lo, slot):
        """A 4x4 industrial hex bolt with recessed face."""
        for dy in (-1, 0, 1, 2):
            for dx in (-1, 0, 1, 2):
                if (dx in (-1, 2)) and (dy in (-1, 2)):
                    continue
                if dy == -1 or (dy == 0 and dx == -1):
                    self.set(cx + dx, cy + dy, hi)
                elif dy == 2 or dx == 2:
                    self.set(cx + dx, cy + dy, lo)
                else:
                    self.set(cx + dx, cy + dy, mid)
        self.set(cx, cy, slot)
        self.set(cx + 1, cy + 1, mix(mid, lo, 0.5))

    def circle_ring(self, cx, cy, r_in, r_out, hi, mid, lo, groove=None):
        for y in range(self.h):
            for x in range(self.w):
                dx = (x + 0.5) - cx
                dy = (y + 0.5) - cy
                d = math.hypot(dx, dy)
                if r_in <= d <= r_out:
                    ang_light = (-dx * 0.65 - dy * 0.76) / max(0.01, d)
                    t = 0.5 - 0.5 * ang_light
                    if d < r_in + 1.0 and groove is not None:
                        self.set(x, y, groove)
                    elif d > r_out - 0.9:
                        self.set(x, y, mix(lo, groove or lo, 0.45 if t > 0.45 else 0.0))
                    else:
                        self.set(x, y, ramp([hi, mid, lo], t))

    def diag_hatch(self, x0, y0, x1, y1, col_a, col_b, stripe_w=4):
        for y in range(max(0, y0), min(self.h, y1 + 1)):
            for x in range(max(0, x0), min(self.w, x1 + 1)):
                phase = ((x + y) // stripe_w) % 2
                self.set(x, y, col_a if phase == 0 else col_b)

    def soft_glow_disc(self, cx, cy, r, pal, intensity=1.0):
        for y in range(self.h):
            for x in range(self.w):
                d = math.hypot((x + 0.5) - cx, (y + 0.5) - cy) / max(0.01, r)
                if d <= 1.0:
                    c = ramp(pal, d * d * 0.95)
                    self.blend(x, y, c, (1.0 - d * 0.35) * intensity)

    def moss_patch(self, seed, pal, bottom_bias=True, density=0.35):
        """Painterly Mojang-style moss clumps clinging softly along bottom seams/crevices."""
        for y in range(self.h):
            for x in range(self.w):
                # Larger 3x3-4x4 organic clusters instead of single-pixel speckle
                cx_v = hhash(x // 4, y // 4, seed)
                mid_v = hhash(x // 2, y // 2, seed + 13)
                v = cx_v * 0.72 + mid_v * 0.28
                if bottom_bias:
                    # Stronger along the bottom edge and side edges
                    edge = max(0.0, (y - self.h * 0.56) / (self.h * 0.44))
                    corner = 0.22 if (x < 4 or x > self.w - 5) and y > self.h * 0.4 else 0.0
                    mask = v + edge * 0.65 + corner
                else:
                    edge = max(0.0, (self.h * 0.44 - y) / (self.h * 0.44))
                    mask = v + edge * 0.55
                if mask > 1.24 - density * 0.55:
                    tone = 0 if (y % 4 == 0 and cx_v > 0.5) else 1 if mid_v > 0.4 else 2
                    self.blend(x, y, pal[tone], 0.72 if edge > 0.35 else 0.48)

    def rust_drip(self, x, y0, length, pal, seed=0):
        for i in range(length):
            yy = y0 + i
            if 0 <= yy < self.h:
                t = i / max(1, length - 1)
                self.blend(x, yy, ramp(pal, t), 0.72 * (1.0 - t * 0.6))
                if i < length // 2 and hhash(x, yy, seed) > 0.55:
                    self.blend(x + 1, yy, pal[-1], 0.32)

    def pixel_glyph(self, lines, x0, y0, c, glow_c=None, alpha=1.0):
        for ry_i, row in enumerate(lines):
            for rx_i, ch in enumerate(row):
                if ch == "#":
                    if glow_c is not None:
                        for dx, dy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
                            self.blend(x0 + rx_i + dx, y0 + ry_i + dy, glow_c, 0.32)
                    self.blend(x0 + rx_i, y0 + ry_i, c, alpha)


def plate_tile(pal, seed=1, seams=True, bevel=True, rivets=False, brushed=True, vertical=False):
    """Base Mojang Jappa metal armor plate: 5-tone cool-to-warm ramp, subtle directional
    brush strokes (NO static noise), soft 1-step edge bevel, optional corner rivets."""
    # pal = [spec, hi, mid, shade, deep]
    t = Tile()
    for y in range(t.h):
        for x in range(t.w):
            v = y / (t.h - 1)
            u = x / (t.w - 1)
            # Soft diagonal lighting from top-left
            lit = v * 0.72 + u * 0.18
            if brushed:
                band = (x if vertical else y) // 2
                streak = (hhash(band, seed, 3) - 0.5) * 0.12
                drift = math.sin((y if vertical else x) * 0.24 + band * 1.7 + seed) * 0.035
                lit += streak + drift
            c = ramp(pal, lit)
            t.set(x, y, c)
    if seams:
        # Subtle recessed panel line
        t.hline(2, t.w - 3, t.h // 2, pal[4], 0.28)
        t.hline(2, t.w - 3, t.h // 2 + 1, pal[1], 0.18)
    if bevel:
        t.bevel_box(0, 0, t.w - 1, t.h - 1, pal[0], pal[4], pal[2], thickness=1, alpha=0.82)
        t.hline(1, t.w - 2, 1, pal[1], 0.55)
        t.vline(1, 1, t.h - 2, pal[1], 0.35)
        t.hline(1, t.w - 2, t.h - 2, pal[3], 0.55)
    if rivets:
        for rx_p, ry_p in ((3, 3), (t.w - 3, 3), (3, t.h - 3), (t.w - 3, t.h - 3)):
            t.rivet(rx_p, ry_p, pal[0], pal[2], pal[4], pal[4])
    return t


def wood_tile(pal, seed=1, vertical=False, planks=2, iron_nails=False, nail_pal=None):
    """Crisp Mojang Jappa wood grain (waving plank fibers, soft plank gaps, bevels)."""
    # pal = [hi, mid_hi, mid, shade, deep]
    t = Tile()
    for y in range(t.h):
        for x in range(t.w):
            along, across = (y, x) if vertical else (x, y)
            sz_across = t.w if vertical else t.h
            plank_w = sz_across // max(1, planks)
            pi = across // plank_w
            py = across % plank_w
            base_shift = (hhash(pi, seed, 9) - 0.5) * 0.16
            wave = math.sin(along * 0.28 + pi * 2.4 + seed) * 1.1 + math.sin(along * 0.11 + pi) * 0.6
            grain_pos = (py + wave)
            grain = 0.0
            if int(abs(grain_pos)) % 5 in (2,):
                grain += 0.16
            if int(abs(grain_pos + 1.5)) % 9 == 0:
                grain -= 0.08
            # Plank shading + seam
            v = (py / max(1, plank_w - 1)) * 0.45 + (along / (t.h - 1)) * 0.15 + base_shift + grain
            if py == 0:
                c = pal[0]
            elif py == plank_w - 1 and planks > 1:
                c = pal[4]
            else:
                c = ramp(pal, v)
            t.set(x, y, c)
    # Subtle knot on plank
    if planks <= 2:
        kx = 10 + int(hhash(seed, 5, 1) * 12)
        ky = 8 if not vertical else 10
        if vertical:
            kx, ky = ky, kx
        for dy in (-1, 0, 1):
            for dx in (-2, -1, 0, 1, 2):
                d = math.hypot(dx * 0.6, dy)
                if d < 1.3:
                    t.blend(kx + dx, ky + dy, pal[4], 0.45 * (1.0 - d / 1.4))
    if iron_nails and nail_pal:
        for pi in range(planks):
            off = pi * (t.h // planks) + 4
            if not vertical:
                t.bolt_small(2, off, nail_pal[0], nail_pal[2], pal[4])
                t.bolt_small(t.w - 4, off, nail_pal[0], nail_pal[2], pal[4])
    return t


def end_grain_tile(pal):
    t = Tile()
    cx, cy = t.w / 2.0, t.h / 2.0
    for y in range(t.h):
        for x in range(t.w):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy)
            ring = math.sin(d * 1.15) * 0.16
            c = ramp(pal, min(1.0, d / (t.w * 0.62)) + ring)
            t.set(x, y, c)
    t.bevel_box(0, 0, t.w - 1, t.h - 1, pal[0], pal[4], pal[2], alpha=0.7)
    return t


def rubber_grip_tile(pal, knurled=False):
    """Crisp ribbed or diamond-knurled rubberized grip."""
    t = Tile()
    for y in range(t.h):
        for x in range(t.w):
            if knurled:
                d = ((x + y) % 6 == 0) or ((x - y) % 6 == 0)
                v = 0.25 if d else 0.72 if (x + y) % 6 == 3 else 0.48
                v += (y / t.h) * 0.22
                t.set(x, y, ramp(pal, v))
            else:
                ry_m = y % 6
                if ry_m == 0:
                    c = pal[0]
                elif ry_m == 1:
                    c = pal[1]
                elif ry_m in (2, 3):
                    c = pal[2]
                elif ry_m == 4:
                    c = pal[3]
                else:
                    c = pal[4]
                # Gentle cylindrical side shading
                cx_t = abs((x / (t.w - 1)) - 0.5) * 2.0
                c = mix(c, pal[4], cx_t * 0.22)
                t.set(x, y, c)
    return t


def hazard_tile(yellow_pal, dark_pal, stripe_w=5, wear_seed=0):
    """Bold industrial yellow-black diagonal caution stripes with light Jappa edge wear."""
    t = Tile()
    for y in range(t.h):
        for x in range(t.w):
            phase = ((x + y) // stripe_w) % 2
            pos = ((x + y) % stripe_w) / max(1, stripe_w - 1)
            lit = (y / (t.h - 1)) * 0.55 + (0.0 if pos < 0.2 else 0.14 if pos > 0.8 else 0.06)
            c = ramp(yellow_pal if phase == 0 else dark_pal, lit)
            if wear_seed and (y in (0, t.h - 1)) and hhash(x, y, wear_seed) > 0.68:
                c = mix(c, yellow_pal[0], 0.35)
            t.set(x, y, c)
    t.hline(0, t.w - 1, 0, yellow_pal[0], 0.35)
    t.hline(0, t.w - 1, t.h - 1, dark_pal[4], 0.6)
    return t


def louvered_vents_tile(frame_pal, slat_pal, recess_col, glow_col=None, rows=5):
    t = plate_tile(frame_pal, seed=19, seams=False, bevel=True, rivets=True, brushed=True)
    x0, x1 = 5, 26
    y0, y1 = 6, 25
    t.rect(x0 - 1, y0 - 1, x1 + 1, y1 + 1, recess_col)
    step = (y1 - y0 + 1) // rows
    for i in range(rows):
        ry_p = y0 + i * step
        t.hline(x0, x1, ry_p, slat_pal[0])
        t.hline(x0, x1, ry_p + 1, slat_pal[2])
        if glow_col is not None:
            t.hline(x0 + 1, x1 - 1, ry_p + 2, glow_col, 0.72)
        else:
            t.hline(x0, x1, ry_p + 2, recess_col)
    t.bevel_box(x0 - 1, y0 - 1, x1 + 1, y1 + 1, frame_pal[4], frame_pal[0], frame_pal[2], alpha=0.65)
    return t


def pressure_gauge_tile(brass_pal, bg_pal):
    """Crisp circular brass pressure gauge with cream dial, ticks, red danger arc & needle."""
    t = plate_tile(bg_pal, seed=55, seams=False, bevel=True, rivets=False)
    cx, cy = 16.0, 16.0
    t.circle_ring(cx, cy, 10.5, 14.5, brass_pal[0], brass_pal[2], brass_pal[4], brass_pal[4])
    # Cream dial interior
    for y in range(t.h):
        for x in range(t.w):
            d = math.hypot(x + 0.5 - cx, y + 0.5 - cy)
            if d < 10.5:
                v = d / 10.5
                t.set(x, y, ramp([0xFFFBF0, 0xEDE2C4, 0xC6B89A], v * 0.85))
    # Tick marks & red danger zone
    for deg in range(135, 410, 30):
        ang = math.radians(deg)
        r0, r1 = 7.2, 9.5
        col = 0xD83828 if deg >= 315 else 0x2E323A
        for rr in (r0, r0 + 1.0, r1):
            px_i = int(cx + math.cos(ang) * rr)
            py_i = int(cy + math.sin(ang) * rr)
            t.set(px_i, py_i, col)
    # Needle pointing slightly into high yellow-red
    ang_n = math.radians(318)
    for rr in range(1, 9):
        px_i = int(cx + math.cos(ang_n) * rr)
        py_i = int(cy + math.sin(ang_n) * rr)
        t.set(px_i, py_i, 0xC82820)
    # Brass center cap + glass glint
    t.rect(15, 15, 16, 16, brass_pal[3])
    t.set(15, 15, brass_pal[0])
    t.hline(10, 14, 9, 0xFFFFFF, 0.55)
    t.set(9, 10, 0xFFFFFF, 160)
    return t


def gear_wheel_tile(brass_pal, dark_hole):
    """Ornate spoked brass gear wheel with tooth rim & central iron axle boss."""
    t = Tile()
    cx, cy = 16.0, 16.0
    for y in range(t.h):
        for x in range(t.w):
            dx, dy = x + 0.5 - cx, y + 0.5 - cy
            d = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            lit = 0.5 - 0.5 * ((-dx * 0.65 - dy * 0.76) / max(0.01, d))
            # Outer gear teeth ring
            tooth = math.cos(ang * 12) > 0.1
            if (12.0 <= d <= 15.6) and tooth:
                t.set(x, y, ramp(brass_pal, lit * 0.85))
            elif 9.5 <= d < 12.6:
                t.set(x, y, ramp(brass_pal, lit * 0.75 + 0.1))
            elif 4.5 <= d < 9.5:
                # 4 spoked cutouts
                spoke = abs(dx) < 2.2 or abs(dy) < 2.2
                if spoke:
                    t.set(x, y, ramp(brass_pal, lit * 0.8))
                else:
                    t.set(x, y, dark_hole)
            elif d < 4.5:
                t.set(x, y, ramp(brass_pal, lit * 0.9))
            else:
                # Fill outer corners cleanly (never magenta)
                t.set(x, y, brass_pal[3])
    t.rivet(16, 16, brass_pal[0], brass_pal[2], brass_pal[4])
    return t


def auger_tier_tile(core_pal, flute_pal, seed=3):
    """Clean, smooth Mojang Jappa machined metal for auger cones & flights — zero noisy stripes!
    Matches the crisp beveled look of the already-overhauled drill bits."""
    t = Tile()
    for y in range(t.h):
        for x in range(t.w):
            v = y / (t.h - 1)
            # Soft vertical metallic shading with subtle broad machined sheen bands
            band = y // 4
            streak = (hhash(band, seed, 7) - 0.5) * 0.08
            sheen = math.sin((x + y * 0.35) * 0.22 + seed) * 0.04
            c = ramp(core_pal, v * 0.78 + streak + sheen)
            t.set(x, y, c)
    # Soft 1-step machined edge bevels (crisp specular lip, soft cool shadow underside)
    t.hline(0, t.w - 1, 0, flute_pal[0], 0.85)
    t.hline(0, t.w - 1, 1, flute_pal[1], 0.65)
    t.vline(0, 0, t.h - 1, flute_pal[1], 0.38)
    t.hline(0, t.w - 1, t.h - 1, core_pal[4], 0.65)
    # Subtle notch line at mid-plate for pixel readability
    t.hline(2, t.w - 3, 15, core_pal[4], 0.22)
    t.hline(2, t.w - 3, 16, flute_pal[1], 0.22)
    return t


def jaw_tile(body_pal, tip_pal=None, bolt_pal=None, front_mode=False):
    t = plate_tile(body_pal, seed=77, seams=False, bevel=True, rivets=False, brushed=True)
    if front_mode and tip_pal:
        t.rect(3, 3, 28, 28, tip_pal[2])
        t.bevel_box(3, 3, 28, 28, tip_pal[0], tip_pal[4], tip_pal[2], thickness=2)
        t.hline(6, 25, 15, tip_pal[4], 0.45)
        t.hline(6, 25, 16, tip_pal[0], 0.4)
        bp = bolt_pal or body_pal
        t.rivet(6, 6, bp[0], bp[2], bp[4], body_pal[4])
        t.rivet(26, 6, bp[0], bp[2], bp[4], body_pal[4])
        t.rivet(6, 26, bp[0], bp[2], bp[4], body_pal[4])
        t.rivet(26, 26, bp[0], bp[2], bp[4], body_pal[4])
    else:
        # Clean machined bevel + subtle grip ribs (no stray corner rivets that get cropped weirdly)
        for yy in (6, 12, 18, 24):
            t.hline(0, 31, yy, body_pal[4], 0.36)
            t.hline(0, 31, yy + 1, body_pal[0], 0.24)
    return t


def tank_drum_tile(pal, stripe_col=None, stripe2_col=None, seam_col=None, rivets_col=None):
    """Cylindrical industrial drum with weld seam, subtle stencil bands & specular highlight line."""
    t = Tile()
    for y in range(t.h):
        for x in range(t.w):
            v = y / (t.h - 1)
            # Strong rounded top highlight band
            if v < 0.08:
                c = pal[0]
            elif v < 0.22:
                c = mix(pal[0], pal[1], (v - 0.08) / 0.14)
            else:
                c = ramp(pal[1:], (v - 0.22) / 0.78)
            streak = (hhash(y // 2, 11, 2) - 0.5) * 0.06
            c = mix(c, pal[0] if streak > 0 else pal[4], abs(streak))
            t.set(x, y, c)
    if stripe_col is not None:
        t.rect(0, 12, t.w - 1, 14, stripe_col, 0.90)
        t.hline(0, t.w - 1, 12, mix(stripe_col, 0xFFFFFF, 0.35), 0.7)
    if stripe2_col is not None:
        t.rect(0, 17, t.w - 1, 18, stripe2_col, 0.85)
    if seam_col is not None:
        t.vline(15, 0, t.h - 1, seam_col, 0.55)
        t.vline(16, 0, t.h - 1, pal[0], 0.30)
    if rivets_col is not None:
        for ry_p in (5, 11, 21, 27):
            t.set(13, ry_p, rivets_col)
            t.set(18, ry_p, rivets_col)
    t.bevel_box(0, 0, t.w - 1, t.h - 1, pal[0], pal[4], pal[2], alpha=0.45)
    return t


def hose_tile(pal):
    """Braided flexible industrial hose / copper-jacketed cable."""
    t = Tile()
    for y in range(t.h):
        for x in range(t.w):
            braid = ((x + y) % 4 < 2) ^ ((x - y) % 4 < 2)
            v = y / (t.h - 1)
            c = ramp(pal, v * 0.72 + (0.0 if braid else 0.24))
            t.set(x, y, c)
    t.hline(0, t.w - 1, 1, pal[0], 0.45)
    return t


def front_bulkhead_tile(frame_pal, inner_pal, ring_pal, bolt_pal, accent_pal=None, rune_col=None, hazard_bottom=False, hazard_dark=None):
    """Hero front plate: thick armored bevel, concentric machined chuck collar, 8 bolts/rivets."""
    t = plate_tile(frame_pal, seed=101, seams=False, bevel=True, rivets=False)
    # Recessed inner octagon/square plate
    t.rect(3, 3, 28, 28, inner_pal[2])
    t.bevel_box(3, 3, 28, 28, inner_pal[4], inner_pal[0], inner_pal[2], thickness=1, alpha=0.85)
    # Optional corner gussets
    ap = accent_pal or ring_pal
    for cx, cy in ((2, 2), (26, 2), (2, 26), (26, 26)):
        t.rect(cx, cy, cx + 3, cy + 3, ap[2])
        t.bevel_box(cx, cy, cx + 3, cy + 3, ap[0], ap[4], ap[2], alpha=0.8)
    # Concentric machined bearing ring around the drill shaft
    t.circle_ring(16.0, 16.0, 7.5, 11.8, ring_pal[0], ring_pal[2], ring_pal[4], frame_pal[4])
    t.circle_ring(16.0, 16.0, 0.0, 7.4, frame_pal[4], inner_pal[3], inner_pal[4])
    # 8 ring bolts
    for i in range(8):
        ang = math.radians(i * 45 + 22.5)
        bx = int(16.0 + math.cos(ang) * 9.8)
        by = int(16.0 + math.sin(ang) * 9.8)
        t.set(bx, by, bolt_pal[0])
        t.set(bx + 1, by + 1, bolt_pal[4])
    if hazard_bottom and accent_pal and hazard_dark:
        t.diag_hatch(3, 26, 28, 29, accent_pal[1], hazard_dark[3], stripe_w=4)
        t.hline(3, 28, 26, accent_pal[0], 0.5)
    if rune_col is not None:
        for i in range(4):
            ang = math.radians(i * 90)
            rx_p = int(16.0 + math.cos(ang) * 12.8)
            ry_p = int(16.0 + math.sin(ang) * 12.8)
            t.set(rx_p, ry_p, rune_col, 230)
            t.blend(rx_p + 1, ry_p, rune_col, 0.45)
    # Corner rivets
    for rx_p, ry_p in ((5, 5), (27, 5), (5, 27), (27, 27)):
        t.rivet(rx_p, ry_p, bolt_pal[0], bolt_pal[2], bolt_pal[4], inner_pal[4])
    return t


def rear_bulkhead_tile(frame_pal, inner_pal, ring_pal, bolt_pal, vent_col=None, emblem_col=None):
    t = plate_tile(frame_pal, seed=202, seams=False, bevel=True, rivets=False)
    t.rect(3, 3, 28, 28, inner_pal[2])
    t.bevel_box(3, 3, 28, 28, inner_pal[4], inner_pal[0], inner_pal[2], alpha=0.8)
    # Cross bracing ribs behind handle hub
    t.rect(13, 3, 18, 28, ring_pal[2])
    t.rect(3, 13, 28, 18, ring_pal[2])
    t.bevel_box(13, 3, 18, 28, ring_pal[0], ring_pal[4], ring_pal[2], alpha=0.7)
    t.bevel_box(3, 13, 28, 18, ring_pal[0], ring_pal[4], ring_pal[2], alpha=0.7)
    t.circle_ring(16.0, 16.0, 5.2, 8.8, ring_pal[0], ring_pal[2], ring_pal[4], inner_pal[4])
    if vent_col is not None:
        for cx in (6, 22):
            for yy in (6, 8, 10, 21, 23, 25):
                t.hline(cx, cx + 4, yy, vent_col, 0.85)
    if emblem_col is not None:
        t.rect(14, 14, 17, 17, emblem_col, 0.9)
    for rx_p, ry_p in ((5, 5), (27, 5), (5, 27), (27, 27)):
        t.rivet(rx_p, ry_p, bolt_pal[0], bolt_pal[2], bolt_pal[4], inner_pal[4])
    return t


def cap_tile(pal, glow_core=None):
    t = plate_tile(pal, seed=303, seams=False, bevel=True, rivets=False)
    t.bevel_box(4, 4, 27, 27, pal[0], pal[4], pal[2], thickness=2, alpha=0.82)
    if glow_core is not None:
        t.soft_glow_disc(16.0, 16.0, 9.5, glow_core, intensity=1.0)
        t.bevel_box(4, 4, 27, 27, pal[0], pal[4], pal[2], thickness=1, alpha=0.55)
    else:
        t.rivet(7, 7, pal[0], pal[2], pal[4])
        t.rivet(25, 7, pal[0], pal[2], pal[4])
        t.rivet(7, 25, pal[0], pal[2], pal[4])
        t.rivet(25, 25, pal[0], pal[2], pal[4])
    return t


# ==============================================================================
# 256x256 Atlas Builder
# ==============================================================================

class Atlas256:
    """8x8 grid of 32x32 px swatches (each occupies 2x2 UV units in 0..16 space)."""

    def __init__(self, name):
        self.name = name
        self.size = ATLAS_SIZE
        self.px = [rgba(0, 0)] * (self.size * self.size)
        self.sw = {}  # name -> ((u0, v0, u1, v1), picture)
        self.n = 0

    def add(self, name, tile, picture=False):
        assert self.n < 64, f"{self.name}: atlas full (>64 swatches)"
        col = self.n % 8
        row = self.n // 8
        self.n += 1
        u0, v0 = col * 2, row * 2
        u1, v1 = u0 + 2, v0 + 2
        px0, py0 = col * SWATCH_PX, row * SWATCH_PX
        for y in range(SWATCH_PX):
            dst = (py0 + y) * self.size + px0
            src = y * SWATCH_PX
            self.px[dst:dst + SWATCH_PX] = tile.px[src:src + SWATCH_PX]
        self.sw[name] = ((u0, v0, u1, v1), picture)

    def uv(self, name, du, dv):
        (u0, v0, u1, v1), picture = self.sw[name]
        if picture:
            return [u0, v0, u1, v1]
        # Deterministic top-anchored proportional slice: preserves specular top bevel & avoids stretching
        # 2 texels per voxel (scale = 0.125 UV per voxel -> clipped cleanly into 2x2 swatch)
        su = min(2.0, max(0.125, du * 0.25))
        sv = min(2.0, max(0.125, dv * 0.25))
        return [round(u0, 4), round(v0, 4), round(u0 + su, 4), round(v0 + sv, 4)]

    def uv_full(self, name):
        (u0, v0, u1, v1), _ = self.sw[name]
        return [u0, v0, u1, v1]

    def save(self):
        out = os.path.join(TEX_ITEM, f"{self.name}.png")
        png(out, self.size, self.size, self.px)
        return out


# ==============================================================================
# Geometry & Coplanar Z-Fight Checking
# ==============================================================================

def zrot(angle, cx=AX, cy=AY, z=0.0):
    a = ((angle + 180.0) % 360.0) - 180.0
    return None if abs(a) < 1e-9 else ("z", round(a, 4), (cx, cy, z))


def box(atlas, out, x0, y0, z0, x1, y1, z1, mat, rot=None, emit=False, name=None, light=15, full=False, **face_mats):
    """Build a Minecraft model box with clean UV mapping (no random UV jitter)."""
    e = OrderedDict()
    if name:
        e["name"] = name
    e["from"] = [round(min(x0, x1), 4), round(min(y0, y1), 4), round(min(z0, z1), 4)]
    e["to"] = [round(max(x0, x1), 4), round(max(y0, y1), 4), round(max(z0, z1), 4)]
    if emit:
        e["shade"] = False
        e["light_emission"] = light
    ext = {"x": abs(x1 - x0), "y": abs(y1 - y0), "z": abs(z1 - z0)}
    e["faces"] = OrderedDict()
    for f in FACES:
        m = face_mats.get(f, mat)
        if m is None:
            continue
        is_full = full
        if isinstance(m, tuple):
            m, is_full = m
        a, b = DIRS[f]
        uv = atlas.uv_full(m) if is_full else atlas.uv(m, ext[a], ext[b])
        e["faces"][f] = OrderedDict([("uv", uv), ("texture", "#" + atlas.name)])
    if rot:
        if isinstance(rot[0], str):
            axis, angle, origin = rot
            m = {"x": rx, "y": ry, "z": rz}[axis](angle)
        else:
            m, origin = rot
        set_rotation(e, m, origin)
    out.append(e)
    return e


def square(atlas, out, z0, z1, half, mat, angle=0.0, emit=False, light=15, name=None, cx=AX, cy=AY, **faces):
    return box(atlas, out, cx - half, cy - half, z0, cx + half, cy + half, z1, mat,
               rot=zrot(angle, cx, cy, z0), emit=emit, light=light, name=name, **faces)


def star8(atlas, out, z0, z1, half, mat, angle=0.0, inner=0.9, emit=False, light=15, name=None, cx=AX, cy=AY, **faces):
    square(atlas, out, z0, z1, half, mat, angle, emit=emit, light=light, name=name, cx=cx, cy=cy, **faces)
    square(atlas, out, z0 + 0.03, z1 - 0.03, half * inner, mat, angle + 45, emit=emit, light=light, cx=cx, cy=cy, **faces)


def spun(parts, angle):
    return rotate(copy(parts), rz(angle), (AX, AY, 0))


# Coplanar check (exact copy of gen_drills.py geometric check)
_CORNERS = {
    "north": lambda a, b: [(b[0], b[1], a[2]), (a[0], b[1], a[2]), (a[0], a[1], a[2]), (b[0], a[1], a[2])],
    "south": lambda a, b: [(a[0], b[1], b[2]), (b[0], b[1], b[2]), (b[0], a[1], b[2]), (a[0], a[1], b[2])],
    "east": lambda a, b: [(b[0], b[1], b[2]), (b[0], b[1], a[2]), (b[0], a[1], a[2]), (b[0], a[1], b[2])],
    "west": lambda a, b: [(a[0], b[1], a[2]), (a[0], b[1], b[2]), (a[0], a[1], b[2]), (a[0], a[1], a[2])],
    "up": lambda a, b: [(a[0], b[1], a[2]), (b[0], b[1], a[2]), (b[0], b[1], b[2]), (a[0], b[1], b[2])],
    "down": lambda a, b: [(a[0], a[1], b[2]), (b[0], a[1], b[2]), (b[0], a[1], a[2]), (a[0], a[1], a[2])],
}
_NORMALS = {"north": (0, 0, -1), "south": (0, 0, 1), "east": (1, 0, 0), "west": (-1, 0, 0), "up": (0, 1, 0), "down": (0, -1, 0)}


def _faces(elements):
    for i, e in enumerate(elements):
        r = element_rotation(e)
        for face in e["faces"]:
            q = _CORNERS[face](e["from"], e["to"])
            n = _NORMALS[face]
            if r:
                m, o = r
                q = [[v + o[a] for a, v in enumerate(apply(m, [p[c] - o[c] for c in range(3)]))] for p in q]
                n = apply(m, list(n))
            yield i, face, [list(p) for p in q], list(n)


def _cross(a, b, p, q):
    d1 = (b[0] - a[0], b[1] - a[1])
    d2 = (q[0] - p[0], q[1] - p[1])
    den = d1[0] * d2[1] - d1[1] * d2[0]
    t = ((a[0] - p[0]) * d1[1] - (a[1] - p[1]) * d1[0]) / den if abs(den) > 1e-12 else 0.0
    return (p[0] + t * d2[0], p[1] + t * d2[1])


def _clip(subject, clipper):
    out = subject
    for k in range(len(clipper)):
        a, b = clipper[k], clipper[(k + 1) % len(clipper)]
        inside = lambda p: (b[0] - a[0]) * (p[1] - a[1]) - (b[1] - a[1]) * (p[0] - a[0]) >= -1e-9
        inp, out = out, []
        for j in range(len(inp)):
            p, q = inp[j], inp[(j + 1) % len(inp)]
            if inside(q):
                if not inside(p):
                    out.append(_cross(a, b, p, q))
                out.append(q)
            elif inside(p):
                out.append(_cross(a, b, p, q))
        if not out:
            return []
    return out


def _area(poly):
    return sum(poly[i][0] * poly[(i + 1) % len(poly)][1] - poly[(i + 1) % len(poly)][0] * poly[i][1] for i in range(len(poly))) / 2


def coplanar(elements, gap=0.015):
    faces = list(_faces(elements))
    hits = []
    for x in range(len(faces)):
        i, fi, qi, ni = faces[x]
        di = sum(ni[c] * qi[0][c] for c in range(3))
        ref = (1, 0, 0) if abs(ni[0]) < 0.9 else (0, 1, 0)
        u = [ni[1] * ref[2] - ni[2] * ref[1], ni[2] * ref[0] - ni[0] * ref[2], ni[0] * ref[1] - ni[1] * ref[0]]
        un = math.sqrt(sum(v * v for v in u))
        u = [v / un for v in u]
        v = [ni[1] * u[2] - ni[2] * u[1], ni[2] * u[0] - ni[0] * u[2], ni[0] * u[1] - ni[1] * u[0]]
        flat = lambda q: [(sum(p[c] * u[c] for c in range(3)), sum(p[c] * v[c] for c in range(3))) for p in q]
        pi = flat(qi)
        if _area(pi) < 0:
            pi.reverse()
        for y in range(x + 1, len(faces)):
            j, fj, qj, nj = faces[y]
            if i == j or sum(ni[c] * nj[c] for c in range(3)) < 0.9999:
                continue
            if abs(sum(ni[c] * qj[0][c] for c in range(3)) - di) > gap:
                continue
            pj = flat(qj)
            if _area(pj) < 0:
                pj.reverse()
            overlap = _clip(pj, pi)
            a = abs(_area(overlap)) if len(overlap) >= 3 else 0.0
            if a > 1e-3:
                hits.append((i, elements[i].get("name", fi), fi, j, elements[j].get("name", fj), fj, round(a, 4)))
    return hits


def check_model(name, elements):
    hits = coplanar(elements)
    if hits:
        for h in hits[:12]:
            print("Z-FIGHT:", name, h)
        raise SystemExit(f"{name} has {len(hits)} coplanar overlapping faces!")
    for e in elements:
        for v in e["from"] + e["to"]:
            assert -16 <= v <= 32, (name, e)
        if "rotation" in e and "axis" in e["rotation"]:
            ang = abs(e["rotation"]["angle"])
            assert ang <= 180.01, (name, e["rotation"])


# ==============================================================================
# Shared Structural Builders
# ==============================================================================

def build_bit(atlas, tiers, tip, core, flight, tip_mat, twist=40.0, flight_out=0.8, glow_from=None, flight_emit=False, light=15):
    out = []
    for i, (z0, z1, h) in enumerate(tiers):
        a = twist * i
        lit = glow_from is not None and i >= glow_from
        star8(atlas, out, z0, z1, h, tip_mat if lit else core, a, emit=lit, light=light, name=f"tier_{i}")
        for s in (0, 180):
            box(atlas, out, AX + h * 0.5, AY - 0.32, z0 - 0.3, AX + h + flight_out, AY + 0.32, z1 - 0.4,
                flight, rot=zrot(a + 22.5 + s), emit=flight_emit, light=light, name="flight" if s == 0 else None)
    a = twist * len(tiers)
    z0, h = tip
    front = tiers[-1][0]
    lit = glow_from is not None
    square(atlas, out, z0 + (front - z0) * 0.45, front + 0.02, h, tip_mat, a + 22.5, emit=lit, light=light, name="tip")
    square(atlas, out, z0, z0 + (front - z0) * 0.45 + 0.02, h * 0.5, tip_mat, a + 67.5, emit=lit, light=light)
    return out


def build_chuck(atlas, out, z0, z1, core_half, jaw_r, jaw_w, core_mat, jaw_mat, jaw_front=None, ring=None, insert=None):
    star8(atlas, out, z0 + 0.4, z1, core_half, core_mat, 22.5, inner=0.95, name="chuck_collar")
    for j in range(4):
        d = 0.03 * j
        fm = {"north": (jaw_front, True)} if jaw_front else {}
        box(atlas, out, AX - jaw_r, AY - jaw_w / 2, z0 + d, AX + jaw_r, AY + jaw_w / 2, z1 - 0.5 - d,
            jaw_mat, rot=zrot(22.5 + 45 * j), name="jaw" if j == 0 else None, **fm)
        if insert:
            mat, lit = insert
            box(atlas, out, AX - jaw_r - 0.35, AY - 0.45, z0 + 0.6 + d, AX + jaw_r + 0.35, AY + 0.45, z1 - 1.2 - d,
                mat, rot=zrot(22.5 + 45 * j), emit=lit, name="insert" if j == 0 else None)
    if ring:
        half, tooth, mat, length = ring
        star8(atlas, out, z1, z1 + length, half, mat, 0, inner=0.95, name="drive_ring")
        for j in range(4):
            d = 0.03 * j
            box(atlas, out, AX - tooth, AY - 0.6, z1 + 0.1 + d, AX + tooth, AY + 0.6, z1 + length - 0.1 - d,
                mat, rot=zrot(45 * j))


def build_framed_body(atlas, out, z0, z1, plate, core, post, front_mat, rear_mat, frame_edge,
                      panel_ew, panel_up, panel_dn, post_mat, band_mat, bands,
                      plate_depth=1.0, chamfer=False):
    box(atlas, out, AX - plate, AY - plate, z0, AX + plate, AY + plate, z0 + plate_depth,
        frame_edge, north=(front_mat, True), south=(frame_edge, True), name="front_plate")
    box(atlas, out, AX - plate, AY - plate, z1 - plate_depth, AX + plate, AY + plate, z1,
        frame_edge, south=(rear_mat, True), north=(frame_edge, True), name="rear_plate")
    box(atlas, out, AX - core, AY - core, z0 + plate_depth, AX + core, AY + core, z1 - plate_depth,
        panel_ew, east=(panel_ew, True), west=(panel_ew, True), up=(panel_up, True), down=(panel_dn, True),
        north=None, south=None, name="panels")
    s = 1.3
    for sx in (-1, 1):
        for sy in (-1, 1):
            if chamfer:
                c = core - 0.15
                h = 0.85
                box(atlas, out, AX + sx * c - h, AY + sy * c - h, z0 + plate_depth,
                    AX + sx * c + h, AY + sy * c + h, z1 - plate_depth, post_mat,
                    rot=zrot(45, AX + sx * c, AY + sy * c, z0), north=None, south=None, name="trim")
            else:
                x = (AX + sx * (post - s), AX + sx * post)
                y = (AY + sy * (post - s), AY + sy * post)
                box(atlas, out, min(x), min(y), z0 + plate_depth, max(x), max(y), z1 - plate_depth,
                    post_mat, north=None, south=None, name="post")
    for bz, bw in bands:
        bh = core + 0.18
        box(atlas, out, AX - bh, AY - bh, bz, AX + bh, AY + bh, bz + bw, band_mat, name="band")


def build_rear_cross(atlas, out, z0, reach, hub_mat, bar_h, bar_v, cap_mat, grips=None, cap_glow=False, cap_light=15):
    star8(atlas, out, z0, z0 + 2.2, 2.3, hub_mat, 0, name="hub")
    square(atlas, out, z0 + 2.2, z0 + 2.8, 1.2, hub_mat, 45)
    zc0, zc1 = z0 + 0.4, z0 + 1.8
    box(atlas, out, AX - reach, AY - 0.8, zc0, AX + reach, AY + 0.8, zc1, bar_h, name="cross_bar")
    box(atlas, out, AX - 0.8, AY - reach, zc0 + 0.05, AX + 0.8, AY + reach, zc1 - 0.05, bar_v, name="cross_upright")
    c = 1.15
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        x, y = AX + dx * (reach + 0.5), AY + dy * (reach + 0.5)
        box(atlas, out, x - c, y - c, zc0 - 0.35, x + c, y + c, zc1 + 0.35,
            cap_mat, emit=cap_glow, light=cap_light, full=True, name="cap")
    if grips:
        mat, which = grips
        for axis, sign in which:
            a, b = 3.0, reach - 0.8
            if axis == "y":
                y0, y1 = sorted((AY + sign * a, AY + sign * b))
                box(atlas, out, AX - 1.0, y0, zc0 - 0.12, AX + 1.0, y1, zc1 + 0.12, mat, name="grip")
            else:
                x0, x1 = sorted((AX + sign * a, AX + sign * b))
                box(atlas, out, x0, AY - 1.0, zc0 - 0.12, x1, AY + 1.0, zc1 + 0.12, mat, name="grip")


def build_side_tank(atlas, out, cx, cy, z0, z1, r, mat, end_mat, strap, cap):
    a = 2 * r * math.tan(math.pi / 8)
    for i, (angle, w, h) in enumerate([(0, r, a / 2), (0, a / 2, r), (45, r, a / 2), (-45, r, a / 2)]):
        d = 0.03 * i
        box(atlas, out, cx - w, cy - h, z0 + d, cx + w, cy + h, z1 - d, mat,
            north=(end_mat, True), south=(end_mat, True),
            rot=zrot(angle, cx, cy, z0), name="tank" if i == 0 else None)
    for z in (z0 + 1.0, z1 - 1.6):
        box(atlas, out, cx - r - 0.2, cy - r - 0.2, z, cx + r + 0.2, cy + r + 0.2, z + 0.6, strap, name="strap")
    box(atlas, out, cx - 0.6, cy + r - 0.3, z0 + 1.9, cx + 0.6, cy + r + 0.6, z0 + 3.1, cap, full=True, name="filler_cap")


# ==============================================================================
# 1. HAND DRILL — Warm riveted iron & copper body, oiled oak/rubberized grip,
#    gleaming wrought-iron helical bit, crisp brass gears!
# ==============================================================================

def build_hand_drill():
    a = Atlas256("hand_drill")
    IRON = [0xF0F4F8, 0xC2CAD4, 0x8A929E, 0x565C68, 0x313640]
    IRON_DARK = [0x9AA4B2, 0x666E7A, 0x424852, 0x292D36, 0x181B22]
    BIT_EDGE = [0xFFFFFF, 0xE2E8F0, 0xB4BEC8, 0x7E8894, 0x4A525E]
    COPPER = [0xFFC8A0, 0xE28C5A, 0xB66238, 0x824226, 0x4E2818]
    BRASS = [0xFFF4B8, 0xF0BE4C, 0xBE8828, 0x865A1A, 0x4E3410]
    OAK = [0xD4A868, 0xB28246, 0x8A6030, 0x624220, 0x3E2812]
    DARK_OAK = [0x785030, 0x563820, 0x3C2614, 0x28180C, 0x180E08]
    RUBBER = [0x58524E, 0x3E3834, 0x2B2624, 0x1D1A18, 0x121010]

    # Front & rear riveted iron + copper gusset bulkheads
    a.add("front", front_bulkhead_tile(IRON, IRON_DARK, COPPER, BRASS, accent_pal=COPPER), picture=True)
    a.add("rear", rear_bulkhead_tile(IRON, IRON_DARK, BRASS, BRASS, vent_col=IRON_DARK[4], emblem_col=COPPER[2]), picture=True)
    a.add("iron_edge", plate_tile(IRON, seed=11, seams=False, bevel=True, rivets=False))
    a.add("iron_dark", plate_tile(IRON_DARK, seed=12, seams=False, bevel=True, rivets=True))
    a.add("iron_band", plate_tile(BRASS, seed=13, seams=False, bevel=True, rivets=False))

    # Hero side panels: warm oiled oak plank housing framed in riveted wrought iron & copper straps
    def hand_panel(with_oil_port=False):
        t = wood_tile(OAK, seed=17 if with_oil_port else 18, vertical=False, planks=3, iron_nails=True, nail_pal=BRASS)
        t.bevel_box(0, 0, 31, 31, IRON[0], IRON[4], IRON[2], thickness=2)
        t.hline(2, 29, 2, IRON_DARK[4], 0.5)
        t.vline(2, 2, 29, IRON_DARK[4], 0.4)
        # Riveted copper side brackets
        for bx in (0, 29):
            t.rect(bx, 6, bx + 2, 10, COPPER[2])
            t.rect(bx, 21, bx + 2, 25, COPPER[2])
        if with_oil_port:
            # Small embossed brass maker's plate & oil port
            t.rect(11, 10, 21, 20, COPPER[2])
            t.bevel_box(11, 10, 21, 20, BRASS[0], BRASS[4], BRASS[2])
            t.circle_ring(16.0, 15.0, 1.5, 3.3, BRASS[0], BRASS[2], BRASS[4])
            t.rivet(13, 12, BRASS[0], BRASS[2], BRASS[4])
            t.rivet(19, 12, BRASS[0], BRASS[2], BRASS[4])
        else:
            t.circle_ring(16.0, 16.0, 4.0, 7.0, COPPER[0], COPPER[2], COPPER[4], OAK[4])
        return t

    a.add("panel_side", hand_panel(with_oil_port=True), picture=True)
    a.add("panel_top", hand_panel(with_oil_port=False), picture=True)
    a.add("copper", plate_tile(COPPER, seed=21, seams=False, bevel=True, rivets=False))
    a.add("copper_pipe", tank_drum_tile(COPPER, seam_col=COPPER[4], rivets_col=BRASS[0]))
    a.add("brass", plate_tile(BRASS, seed=22, seams=False, bevel=True, rivets=False))
    a.add("brass_band", tank_drum_tile(BRASS, stripe_col=COPPER[2], seam_col=BRASS[4], rivets_col=BRASS[0]))

    # Embossed top brass nameplate with rivets & engraved marks
    np = plate_tile(BRASS, seed=23, seams=False, bevel=True, rivets=True)
    np.rect(6, 9, 25, 22, mix(COPPER[3], BRASS[3], 0.4))
    np.bevel_box(6, 9, 25, 22, BRASS[4], BRASS[0], BRASS[2], alpha=0.6)
    for xx in range(9, 23, 3):
        np.rect(xx, 13, xx + 1, 18, BRASS[0], 0.9)
    a.add("nameplate", np, picture=True)

    # Gear wheel, wood, grips, caps
    a.add("gear_wheel", gear_wheel_tile(BRASS, DARK_OAK[4]), picture=True)
    a.add("oak_h", wood_tile(OAK, seed=24, vertical=False, planks=2))
    a.add("dark_oak_h", wood_tile(DARK_OAK, seed=25, vertical=False, planks=1))
    a.add("dark_oak_v", wood_tile(DARK_OAK, seed=26, vertical=True, planks=1))
    a.add("rubber", rubber_grip_tile(RUBBER, knurled=False))
    a.add("cap", cap_tile(BRASS))
    a.add("bit_core", auger_tier_tile(IRON_DARK, IRON, seed=27))
    a.add("bit_edge", auger_tier_tile(IRON, BIT_EDGE, seed=28))
    a.add("jaw", jaw_tile(IRON, bolt_pal=BRASS))
    a.save()

    body = []
    build_framed_body(a, body, BODY_Z[0], BODY_Z[1], 4.75, 4.2, 4.5,
                      "front", "rear", "iron_edge", "panel_side", "panel_top", "panel_top",
                      "copper", "brass_band", [(4.6, 0.9), (9.4, 0.9)])
    # Top embossed brass nameplate
    box(a, body, AX - 1.6, AY + 4.38, 5.9, AX + 1.6, AY + 4.66, 8.7, "brass", up=("nameplate", True), name="nameplate")
    # Small domed copper oil cap on front top plate
    box(a, body, AX + 2.1, AY + 4.42, 3.6, AX + 3.1, AY + 4.92, 4.6, "copper", full=True, name="oil_cap")
    # Sculpted copper oil pipe along the right upper edge
    box(a, body, AX + 4.38, AY + 2.3, 3.3, AX + 4.95, AY + 2.9, 10.6, "copper_pipe", name="oil_pipe")
    box(a, body, AX + 4.25, AY + 2.15, 4.68, AX + 5.05, AY + 3.05, 5.38, "brass", name="pipe_clamp")
    box(a, body, AX + 4.25, AY + 2.15, 9.52, AX + 5.05, AY + 3.05, 10.22, "brass", name="pipe_clamp")
    # Left crank bearing boss (brass & copper collar)
    WHEEL = (AX - 4.95, AY + 0.3, 7.2)
    WHEEL_R = 3.5
    CRANK_R = 3.1
    box(a, body, WHEEL[0] + 0.55, WHEEL[1] - 1.0, WHEEL[2] - 1.0, AX - 4.2, WHEEL[1] + 1.0, WHEEL[2] + 1.0,
        "copper", name="boss")
    build_rear_cross(a, body, CROSS_Z, REACH, "iron_dark", "dark_oak_h", "dark_oak_v", "cap",
                     grips=("rubber", [("y", -1), ("x", -1)]))

    # Spinning assembly (matches exact hand_drill geometry + DrillHands crank knob!)
    still = build_bit(a, [(-4.8, -1.8, 2.9), (-7.4, -4.8, 2.4), (-9.9, -7.4, 1.9), (-12.2, -9.9, 1.4), (-14.2, -12.2, 0.95)],
                      (-15.8, 0.6), "bit_core", "bit_edge", "bit_core")
    build_chuck(a, still, -2.6, 1.0, 2.9, 5.0, 2.3, "iron_dark", "jaw", ring=(3.6, 4.5, "brass", 1.0))

    def moving(frame):
        crank = []
        wx, wy, wz = WHEEL
        s = WHEEL_R / math.sqrt(2) * 1.08
        box(a, crank, wx - 0.3, wy - s, wz - s, wx + 0.3, wy + s, wz + s, "brass",
            west=("gear_wheel", True), east=("gear_wheel", True), name="gear_wheel")
        box(a, crank, wx - 0.27, wy - s, wz - s, wx + 0.27, wy + s, wz + s, "brass",
            west=("gear_wheel", True), east=("gear_wheel", True), rot=("x", 45, (wx, wy, wz)))
        box(a, crank, wx - 0.9, wy - 0.7, wz - 0.7, wx - 0.3, wy + 0.7, wz + 0.7, "iron_dark", name="crank_hub")
        box(a, crank, wx - 1.5, wy - 0.45, wz - 0.5, wx - 0.9, wy + CRANK_R + 0.5, wz + 0.5, "iron_edge", name="crank_arm")
        box(a, crank, wx - 4.1, wy + CRANK_R - 0.7, wz - 0.7, wx - 1.5, wy + CRANK_R + 0.7, wz + 0.7,
            "rubber", name="knob")
        box(a, crank, wx - 4.6, wy + CRANK_R - 0.55, wz - 0.55, wx - 4.1, wy + CRANK_R + 0.55, wz + 0.55,
            "cap", full=True)
        rotate(crank, rx(-HAND_STEP * frame), WHEEL)
        return spun(still, HAND_STEP * frame) + crank

    return "hand_drill", a, body, moving


# ==============================================================================
# 2. STEEL DRILL — Industrial brushed blue-gunmetal chassis, yellow-black
#    caution trim, copper motor vents, bright machined steel auger cone!
# ==============================================================================

def build_steel_drill():
    a = Atlas256("steel_drill")
    STEEL = [0xD6E4F0, 0x9BB0C4, 0x677A8E, 0x435262, 0x26303C]
    GUN = [0x8A9AA8, 0x5A6878, 0x394452, 0x242B34, 0x151A22]
    EDGE = [0xFFFFFF, 0xE2ECF6, 0xB2C4D4, 0x7A8FA4, 0x4C5E72]
    YELLOW = [0xFFF2A0, 0xF2C230, 0xC8941A, 0x8E6410, 0x523A08]
    DARK_HAZ = [0x4A4E56, 0x363A42, 0x262A30, 0x1C1E24, 0x121418]
    COPPER = [0xFFC8A0, 0xE28E5C, 0xB26036, 0x7E4024, 0x4C2616]
    RED = [0xFFAA96, 0xDE4F3B, 0xA83024, 0x721E18, 0x44100E]
    RUBBER = [0x505660, 0x363B42, 0x24282E, 0x181B20, 0x101216]

    a.add("front", front_bulkhead_tile(STEEL, GUN, STEEL, EDGE, accent_pal=YELLOW, hazard_bottom=True, hazard_dark=DARK_HAZ), picture=True)
    a.add("rear", rear_bulkhead_tile(STEEL, GUN, GUN, EDGE, vent_col=DARK_HAZ[4], emblem_col=COPPER[2]), picture=True)
    a.add("steel", plate_tile(STEEL, seed=31, seams=False, bevel=True, rivets=False))
    a.add("gun", plate_tile(GUN, seed=32, seams=False, bevel=True, rivets=True))
    a.add("copper_vent", louvered_vents_tile(GUN, COPPER, GUN[4], rows=5), picture=True)
    a.add("hazard", hazard_tile(YELLOW, DARK_HAZ, stripe_w=8, wear_seed=33), picture=False)

    # Side panel with brushed blue-gunmetal armor, copper louver vent & caution bottom strip
    def steel_side():
        t = plate_tile(STEEL, seed=34, seams=True, bevel=True, rivets=True)
        # Upper copper motor vent recess
        t.rect(5, 5, 26, 15, GUN[4])
        for yy in (6, 9, 12):
            t.hline(6, 25, yy, COPPER[0])
            t.hline(6, 25, yy + 1, COPPER[2])
        t.bevel_box(5, 5, 26, 15, GUN[4], STEEL[0], STEEL[2], alpha=0.7)
        # Caution trim bar along lower panel
        t.diag_hatch(3, 22, 28, 26, YELLOW[1], DARK_HAZ[3], stripe_w=4)
        t.hline(3, 28, 22, YELLOW[0], 0.5)
        t.hline(3, 28, 27, GUN[4], 0.7)
        return t

    a.add("panel_side", steel_side(), picture=True)
    a.add("panel_top", plate_tile(GUN, seed=35, seams=True, bevel=True, rivets=True), picture=True)
    a.add("copper", plate_tile(COPPER, seed=36, seams=False, bevel=True, rivets=False))
    a.add("tank", tank_drum_tile(RED, stripe_col=EDGE[1], stripe2_col=YELLOW[1], seam_col=RED[4], rivets_col=EDGE[0]))
    a.add("tank_end", rear_bulkhead_tile(RED, RED, GUN, EDGE))
    a.add("polished", cap_tile(EDGE))
    a.add("rubber", rubber_grip_tile(RUBBER, knurled=True))
    a.add("hose", hose_tile(DARK_HAZ))
    a.add("red", plate_tile(RED, seed=37, seams=False, bevel=True, rivets=False))
    a.add("bit_core", auger_tier_tile(GUN, STEEL, seed=38))
    a.add("bit_edge", auger_tier_tile(STEEL, EDGE, seed=39))
    a.add("jaw", jaw_tile(GUN, tip_pal=STEEL, bolt_pal=EDGE))
    a.save()

    body = []
    build_framed_body(a, body, BODY_Z[0], BODY_Z[1], 4.75, 4.2, 4.5,
                      "front", "rear", "steel", "panel_side", "panel_top", "panel_top",
                      "gun", "hazard", [(6.9, 0.8)])
    # Finned motor with copper vent sides
    box(a, body, AX - 3.0, AY + 4.75, 3.6, AX + 3.0, AY + 7.2, 10.6, "gun",
        east=("copper_vent", True), west=("copper_vent", True), name="motor")
    for i in range(4):
        z = 4.2 + i * 1.5
        box(a, body, AX - 3.5, AY + 4.95, z, AX + 3.5, AY + 7.7, z + 0.5, "steel", name="fin" if i == 0 else None)
    # Caution bumper rail strips along front side edges
    for sx in (-1, 1):
        x0, x1 = sorted((AX + sx * 4.76, AX + sx * 4.96))
        box(a, body, x0, AY - 3.0, 2.2, x1, AY + 3.0, 2.8, "hazard", name="bumper")
    # Exhaust stack
    box(a, body, AX - 2.6, AY + 6.4, 10.0, AX - 1.4, AY + 9.6, 11.2, "gun", name="exhaust")
    box(a, body, AX - 2.75, AY + 9.1, 10.0, AX - 1.25, AY + 9.9, 12.2, "gun", south=("hose", True), name="exhaust_outlet")
    # Crimson fuel drum & braided line
    build_side_tank(a, body, AX + 6.6, AY - 1.0, 3.4, 11.0, 1.9, "tank", "tank_end", "gun", "polished")
    box(a, body, AX + 6.2, AY + 0.8, 9.6, AX + 7.0, AY + 6.4, 10.4, "hose", name="fuel_line")
    box(a, body, AX + 3.0, AY + 5.7, 9.7, AX + 6.6, AY + 6.3, 10.3, "hose")
    # Trigger & rear cross
    box(a, body, AX - 0.4, AY - 6.2, CROSS_Z - 0.5, AX + 0.4, AY - 4.75, CROSS_Z + 0.4, "red", name="trigger")
    build_rear_cross(a, body, CROSS_Z, REACH, "gun", "steel", "steel", "polished",
                     grips=("rubber", [("y", -1), ("x", -1)]))

    still = build_bit(a, [(-4.8, -1.8, 2.9), (-7.4, -4.8, 2.4), (-9.9, -7.4, 1.9), (-12.2, -9.9, 1.4), (-14.2, -12.2, 0.95)],
                      (-15.8, 0.6), "bit_core", "bit_edge", "bit_edge")
    build_chuck(a, still, -2.6, 1.0, 2.9, 5.0, 2.3, "gun", "jaw", ring=(3.6, 4.5, "gun", 1.0))

    def moving(frame):
        return spun(still, MOTOR_STEP * frame)

    return "steel_drill", a, body, moving


# ==============================================================================
# 3. TUNGSTEN CARBIDE DRILL — Heavy dark-charcoal armored tungsten chassis,
#    brass pressure gauge & copper cooling pipes, gold-titanium carbide-tipped
#    spiral bit!
# ==============================================================================

def build_carbide_drill():
    a = Atlas256("tungsten_carbide_drill")
    TUNG = [0x8E94A2, 0x565C68, 0x383C46, 0x24272E, 0x15171C]
    TUNG_DARK = [0x585E6A, 0x383C44, 0x23262C, 0x16181C, 0x0E1014]
    GOLD_TI = [0xFFE996, 0xE6AC24, 0xB87E14, 0x7E520A, 0x4A2E06]
    BRASS = [0xFFEEC0, 0xDDA844, 0xA87624, 0x744C14, 0x442A08]
    COPPER = [0xFFC8A0, 0xE28852, 0xB25A2E, 0x7C3C1E, 0x4A2210]
    YELLOW = [0xFFF090, 0xF5BE28, 0xCA8E12, 0x8E5E0A, 0x543406]
    GLOW_G = [0xF0FFD8, 0x98FF68, 0x46D83A, 0x1E8C22, 0x0E4614]
    RUBBER = [0x4E525A, 0x32353C, 0x22242A, 0x16181C, 0x0E1012]

    a.add("front", front_bulkhead_tile(TUNG, TUNG_DARK, BRASS, GOLD_TI, accent_pal=YELLOW, hazard_bottom=True, hazard_dark=TUNG_DARK), picture=True)
    a.add("rear", rear_bulkhead_tile(TUNG, TUNG_DARK, TUNG, YELLOW, vent_col=TUNG_DARK[4], emblem_col=BRASS[2]), picture=True)
    a.add("tung", plate_tile(TUNG, seed=41, seams=False, bevel=True, rivets=False))
    a.add("tung_dark", plate_tile(TUNG_DARK, seed=42, seams=False, bevel=True, rivets=True))
    a.add("yellow_trim", plate_tile(YELLOW, seed=43, seams=False, bevel=True, rivets=False))
    a.add("hazard", hazard_tile(YELLOW, TUNG_DARK, stripe_w=8, wear_seed=43), picture=False)
    a.add("brass", plate_tile(BRASS, seed=44, seams=False, bevel=True, rivets=False))
    a.add("copper", tank_drum_tile(COPPER, seam_col=COPPER[4], rivets_col=BRASS[0]))
    a.add("gauge_dial", pressure_gauge_tile(BRASS, TUNG_DARK), picture=True)
    a.add("copper_vent", louvered_vents_tile(TUNG_DARK, COPPER, TUNG_DARK[4], rows=5), picture=True)

    # Armored side plate with hex bolts, vents & dark recessed seams
    def carb_panel():
        t = plate_tile(TUNG_DARK, seed=45, seams=True, bevel=True, rivets=False)
        t.hex_bolt(4, 4, TUNG[0], TUNG[2], TUNG_DARK[4], TUNG_DARK[4])
        t.hex_bolt(26, 4, TUNG[0], TUNG[2], TUNG_DARK[4], TUNG_DARK[4])
        t.hex_bolt(4, 26, TUNG[0], TUNG[2], TUNG_DARK[4], TUNG_DARK[4])
        t.hex_bolt(26, 26, TUNG[0], TUNG[2], TUNG_DARK[4], TUNG_DARK[4])
        # Recessed vent slats
        t.rect(7, 19, 24, 26, TUNG_DARK[4])
        for yy in (20, 23):
            t.hline(8, 23, yy, BRASS[2], 0.75)
        return t

    a.add("panel", carb_panel(), picture=True)
    a.add("tank", tank_drum_tile(YELLOW, stripe_col=TUNG_DARK[3], stripe2_col=COPPER[2], seam_col=YELLOW[4], rivets_col=BRASS[0]))
    a.add("tank_end", rear_bulkhead_tile(YELLOW, YELLOW, TUNG_DARK, BRASS))
    a.add("yellow_cap", cap_tile(YELLOW))
    a.add("brass_cap", cap_tile(BRASS))
    a.add("rubber", rubber_grip_tile(RUBBER, knurled=True))
    a.add("hose", hose_tile(TUNG_DARK))
    a.add("bit_core", auger_tier_tile(TUNG, TUNG_DARK, seed=46))
    a.add("bit_gold", auger_tier_tile(GOLD_TI, GOLD_TI, seed=47))
    a.add("jaw", jaw_tile(TUNG_DARK, bolt_pal=GOLD_TI))
    a.add("jaw_front", jaw_tile(TUNG_DARK, tip_pal=GOLD_TI, bolt_pal=BRASS, front_mode=True), picture=True)

    # Glowing emerald fuel rod window
    gw = Tile()
    gw.rect(0, 0, 31, 31, TUNG_DARK[3])
    gw.soft_glow_disc(16.0, 16.0, 13.5, GLOW_G, intensity=1.0)
    gw.hline(4, 27, 11, GLOW_G[0], 0.45)
    gw.hline(4, 27, 21, GLOW_G[2], 0.45)
    gw.bevel_box(0, 0, 31, 31, BRASS[0], BRASS[4], BRASS[2], thickness=2)
    a.add("glow", gw, picture=True)
    a.save()

    body = []
    build_framed_body(a, body, BODY_Z[0], BODY_Z[1], 4.75, 4.2, 4.5,
                      "front", "rear", "tung", "panel", "panel", "panel",
                      "yellow_trim", "hazard", [(6.4, 0.7), (8.6, 0.7)])
    # Heavy 5-fin armored motor with copper vent sides
    box(a, body, AX - 3.0, AY + 4.75, 3.6, AX + 3.0, AY + 7.2, 10.6, "tung_dark",
        east=("copper_vent", True), west=("copper_vent", True), name="motor")
    for i in range(5):
        z = 4.1 + i * 1.3
        box(a, body, AX - 3.55, AY + 4.95, z, AX + 3.55, AY + 7.75, z + 0.5, "tung", name="fin" if i == 0 else None)
    # Sculpted twin copper cooling pipes along right upper flank
    box(a, body, AX + 4.22, AY + 2.55, 3.2, AX + 4.9, AY + 3.25, 11.4, "copper", name="cooling_pipe_1")
    box(a, body, AX + 4.22, AY + 1.55, 3.6, AX + 4.9, AY + 2.15, 10.8, "copper", name="cooling_pipe_2")
    box(a, body, AX + 4.15, AY + 1.4, 4.5, AX + 5.0, AY + 3.4, 5.1, "brass", name="pipe_bracket")
    box(a, body, AX + 4.15, AY + 1.4, 9.5, AX + 5.0, AY + 3.4, 10.1, "brass", name="pipe_bracket")
    # Exhaust stack
    box(a, body, AX - 2.6, AY + 6.4, 10.0, AX - 1.4, AY + 9.8, 11.2, "tung_dark", name="exhaust")
    box(a, body, AX - 2.75, AY + 9.3, 10.0, AX - 1.25, AY + 10.1, 12.2, "hazard", south=("hose", True), name="exhaust_outlet")
    # Heavy hazard-yellow drum tank & braided line
    build_side_tank(a, body, AX + 7.3, AY - 1.2, 3.0, 11.6, 2.5, "tank", "tank_end", "tung_dark", "brass_cap")
    box(a, body, AX + 6.9, AY + 1.2, 10.15, AX + 7.7, AY + 6.4, 10.95, "hose", name="fuel_line")
    box(a, body, AX + 3.0, AY + 5.7, 10.25, AX + 7.3, AY + 6.3, 10.85, "hose")
    # Hazard plates on front flanks
    for sx in (-1, 1):
        x0, x1 = sorted((AX + sx * 4.85, AX + sx * 5.05))
        box(a, body, x0, AY - 3.6, 2.2, x1, AY + 3.6, 2.8, "hazard", name="hazard")
    # Glowing emerald fuel rod window on left flank + brass pressure gauge protruding beside it
    box(a, body, AX - 4.42, AY - 1.0, 6.0, AX - 4.2, AY + 1.6, 8.6, "glow", emit=True,
        east=None, north=None, south=None, up=None, down=None, full=True, name="fuel_window")
    box(a, body, AX - 4.95, AY + 0.1, 9.2, AX - 4.22, AY + 2.5, 11.4, "brass",
        west=("gauge_dial", True), name="pressure_gauge")
    # Trigger & rear cross
    box(a, body, AX - 0.4, AY - 6.2, CROSS_Z - 0.5, AX + 0.4, AY - 4.75, CROSS_Z + 0.4, "yellow_cap", name="trigger")
    build_rear_cross(a, body, CROSS_Z, REACH, "tung_dark", "tung", "tung", "yellow_cap",
                     grips=("rubber", [("y", -1), ("x", -1)]))

    # Gold-titanium carbide-tipped spiral bit & reinforced chuck!
    still = build_bit(a, [(-5.2, -1.8, 3.4), (-8.0, -5.2, 2.8), (-10.6, -8.0, 2.2), (-12.9, -10.6, 1.6), (-14.6, -12.9, 1.1)],
                      (-15.9, 0.75), "bit_core", "bit_gold", "bit_gold", flight_out=0.9)
    build_chuck(a, still, -2.8, 1.0, 3.2, 5.5, 2.7, "tung_dark", "jaw",
                jaw_front="jaw_front", ring=(4.0, 5.0, "bit_gold", 1.0))

    def moving(frame):
        return spun(still, MOTOR_STEP * frame)

    return "tungsten_carbide_drill", a, body, moving


# ==============================================================================
# 4. STAR DRILL — Cosmic obsidian-indigo & polished gold-titanium frame,
#    glowing white-cyan starlight plasma reactor core & helical starlight bit edges!
# ==============================================================================

def build_star_drill():
    a = Atlas256("star_drill")
    OBSID = [0x6A78B8, 0x3A4280, 0x222652, 0x151738, 0x0B0C22]
    INDIGO_D = [0x4A589C, 0x282E62, 0x181B42, 0x0E102B, 0x070818]
    GOLD_TI = [0xFFF6C4, 0xF0CA60, 0xC69A3C, 0x8E6A26, 0x563E14]
    TITAN = [0xFFFFFF, 0xDCE6F6, 0x9EB0CE, 0x647494, 0x3C4862]
    CYAN = [0xFFFFFF, 0xC8F8FF, 0x56E4FF, 0x1CAAD8, 0x0D6288]
    VIOLET = [0xC698FF, 0x8E5CE0, 0x5E34A8, 0x3A1E72, 0x201044]
    RUBBER = [0x484C68, 0x2E3046, 0x1E2032, 0x141522, 0x0C0C16]

    a.add("front", front_bulkhead_tile(OBSID, INDIGO_D, GOLD_TI, CYAN, accent_pal=GOLD_TI, rune_col=CYAN[1]), picture=True)
    a.add("rear", rear_bulkhead_tile(OBSID, INDIGO_D, GOLD_TI, TITAN, vent_col=INDIGO_D[4], emblem_col=CYAN[1]), picture=True)
    a.add("obsid", plate_tile(OBSID, seed=51, seams=False, bevel=True, rivets=False))
    a.add("indigo_d", plate_tile(INDIGO_D, seed=52, seams=False, bevel=True, rivets=True))
    a.add("gold_ti", plate_tile(GOLD_TI, seed=53, seams=False, bevel=True, rivets=False))
    a.add("titan", plate_tile(TITAN, seed=54, seams=False, bevel=True, rivets=False))
    a.add("violet", plate_tile(VIOLET, seed=55, seams=False, bevel=True, rivets=True))

    # Cosmic side panels with astronomical gold filigree & recessed plasma conduits
    def star_panel():
        t = plate_tile(INDIGO_D, seed=56, seams=False, bevel=True, rivets=False)
        t.bevel_box(2, 2, 29, 29, GOLD_TI[0], GOLD_TI[4], GOLD_TI[2], thickness=1, alpha=0.82)
        # Subtle star-chart lines & corner glints
        t.hline(4, 27, 6, GOLD_TI[2], 0.35)
        t.hline(4, 27, 25, GOLD_TI[2], 0.35)
        for sx, sy in ((6, 6), (25, 6), (6, 25), (25, 25)):
            t.set(sx, sy, CYAN[0])
        t.hline(10, 21, 16, CYAN[2], 0.4)
        return t

    a.add("panel", star_panel(), picture=True)

    # Emissive white-cyan starlight plasma reactor core
    core = Tile()
    core.rect(0, 0, 31, 31, INDIGO_D[3])
    core.soft_glow_disc(16.0, 16.0, 16.0, CYAN, intensity=1.0)
    core.rect(12, 12, 19, 19, CYAN[0])
    core.hline(6, 25, 16, 0xFFFFFF, 0.85)
    core.vline(16, 6, 25, 0xFFFFFF, 0.85)
    core.bevel_box(0, 0, 31, 31, GOLD_TI[0], GOLD_TI[4], GOLD_TI[2], thickness=2, alpha=0.92)
    a.add("core", core, picture=True)

    # Emissive cyan crystal strip
    crys = Tile()
    crys.fill(lambda x, y, w, h: ramp([0xE4FCFF, 0x72F0FF, 0x26C4E8, 0x1088B8], abs(y - 14) / 18.0))
    crys.hline(0, 31, 14, 0xFFFFFF, 0.75)
    a.add("crystal", crys, picture=True)

    # Vertical glowing plasma charge gauge for side tank
    pg = Tile()
    pg.rect(0, 0, 31, 31, INDIGO_D[3])
    pg.rect(5, 4, 26, 27, CYAN[3])
    pg.rect(8, 6, 23, 25, CYAN[2])
    pg.rect(12, 8, 19, 23, CYAN[1])
    pg.hline(6, 25, 11, INDIGO_D[3], 0.6)
    pg.hline(6, 25, 20, INDIGO_D[3], 0.6)
    pg.bevel_box(0, 0, 31, 31, GOLD_TI[0], GOLD_TI[4], GOLD_TI[2], thickness=2)
    a.add("plasma_gauge", pg, picture=True)

    # Plasma tank
    a.add("tank", tank_drum_tile(OBSID, stripe_col=GOLD_TI[1], stripe2_col=CYAN[2], seam_col=INDIGO_D[4], rivets_col=GOLD_TI[0]))
    a.add("tank_end", rear_bulkhead_tile(OBSID, INDIGO_D, GOLD_TI, CYAN))
    a.add("cap_glow", cap_tile(GOLD_TI, glow_core=CYAN), picture=True)
    a.add("rubber", rubber_grip_tile(RUBBER, knurled=True))
    a.add("bit_core", auger_tier_tile(INDIGO_D, OBSID, seed=57))
    a.add("bit_cyan", auger_tier_tile([0xB4FAFF, 0x5CE6FF, 0x22BCE4, 0x1084B0, 0x084866], [0xFFFFFF, 0xC8FAFF, 0x62ECFF, 0x28C4E8, 0x1288B4], seed=58))
    a.add("jaw", jaw_tile(VIOLET, bolt_pal=GOLD_TI))
    a.save()

    body = []
    build_framed_body(a, body, BODY_Z[0], BODY_Z[1], 4.75, 4.2, 4.5,
                      "front", "rear", "gold_ti", "panel", "panel", "panel",
                      "gold_ti", "gold_ti", [(7.0, 0.6)], chamfer=True)
    # Sleek stepped obsidian cowl crowned with polished gold-titanium ridge & glowing cyan crystal
    box(a, body, AX - 2.8, AY + 4.75, 4.0, AX + 2.8, AY + 6.6, 11.2, "obsid", name="cowl")
    box(a, body, AX - 1.9, AY + 6.6, 5.4, AX + 1.9, AY + 7.5, 10.4, "gold_ti", name="cowl_top")
    box(a, body, AX - 0.5, AY + 7.5, 6.4, AX + 0.5, AY + 7.85, 9.6, "crystal", emit=True, full=True, name="cowl_crystal")
    # Slender plasma tank with glowing charge gauge
    build_side_tank(a, body, AX + 6.4, AY - 1.0, 3.6, 10.8, 1.7, "tank", "tank_end", "gold_ti", "gold_ti")
    box(a, body, AX + 8.1, AY - 1.5, 5.6, AX + 8.22, AY - 0.5, 8.6, "plasma_gauge", emit=True,
        west=None, north=None, south=None, up=None, down=None, full=True, name="gauge")
    # Glowing white-cyan starlight plasma reactor cores on BOTH flanks
    for sx in (-1, 1):
        x0, x1 = (AX - 4.42, AX - 4.2) if sx < 0 else (AX + 4.2, AX + 4.42)
        box(a, body, x0, AY - 1.4, 5.2, x1, AY + 1.4, 9.4, "core", emit=True, full=True,
            **{("east" if sx < 0 else "west"): None, "north": None, "south": None, "up": None, "down": None},
            name="star_core")
    # Trigger & rear cross
    box(a, body, AX - 0.4, AY - 6.2, CROSS_Z - 0.5, AX + 0.4, AY - 4.75, CROSS_Z + 0.4, "violet", name="trigger")
    build_rear_cross(a, body, CROSS_Z, REACH, "indigo_d", "obsid", "obsid", "cap_glow",
                     grips=("rubber", [("y", -1), ("x", -1)]), cap_glow=True)

    # Helical starlight bit: obsidian-indigo core + glowing cyan starlight flights & full crystal tip!
    still = build_bit(a, [(-4.8, -1.8, 2.9), (-7.4, -4.8, 2.4), (-9.9, -7.4, 1.9), (-12.2, -9.9, 1.4), (-14.2, -12.2, 0.95)],
                      (-15.9, 0.65), "bit_core", "bit_cyan", "bit_cyan", glow_from=3, flight_emit=True)
    build_chuck(a, still, -2.6, 1.0, 2.9, 5.0, 2.2, "violet", "jaw",
                insert=("crystal", True), ring=(3.6, 4.4, "gold_ti", 1.0))

    def moving(frame):
        return spun(still, MOTOR_STEP * frame)

    return "star_drill", a, body, moving


# ==============================================================================
# 5. GRAVE AUGER — Gothic weathered dark cast-iron & tarnished brass cemetery
#    auger with carved bone/oak grip, moss/rust patina, and eerie cyan
#    soul-glow runes!
# ==============================================================================

def build_grave_auger():
    a = Atlas256("grave_auger")
    CAST = [0x9498A0, 0x5E626A, 0x3D4046, 0x26282E, 0x15161A]
    CAST_D = [0x686C74, 0x42444A, 0x292B30, 0x191B1F, 0x0E0F12]
    BRASS = [0xE8D094, 0xB69250, 0x846430, 0x58401C, 0x322410]
    MOSS = [0x8AA862, 0x5E7A40, 0x3E522A]
    RUST = [0xC6723A, 0x904A26, 0x5E2E18]
    COFFIN = [0x8A7662, 0x685646, 0x4A3D30, 0x342A22, 0x201914]
    BONE = [0xF6F0DC, 0xDFD4B8, 0xC2B494, 0x988A6E, 0x6E624C]
    OAK = [0xA8804C, 0x826034, 0x5E4424, 0x402E18, 0x281C0E]
    BLADE = [0xF8FCFF, 0xD2DCE4, 0x9CA8B4, 0x68727E, 0x3E444E]
    SOUL = [0xF0FFFF, 0x9CF8FF, 0x38D4EC, 0x168CA8, 0x0C485C]
    TANK = [0x94A87C, 0x62744C, 0x425232, 0x2C3622, 0x1A2014]

    # Front & rear weathered cast-iron gothic bulkheads with rust, moss & eerie cyan soul runes
    fr = front_bulkhead_tile(CAST, CAST_D, BRASS, BRASS, accent_pal=BRASS, rune_col=SOUL[1])
    fr.moss_patch(61, MOSS, bottom_bias=True, density=0.34)
    fr.rust_drip(7, 2, 12, RUST, seed=62)
    fr.rust_drip(24, 3, 10, RUST, seed=63)
    a.add("front", fr, picture=True)

    rr = rear_bulkhead_tile(CAST, CAST_D, CAST_D, BRASS, vent_col=CAST_D[4], emblem_col=SOUL[2])
    rr.moss_patch(64, MOSS, bottom_bias=True, density=0.28)
    rr.rust_drip(11, 1, 9, RUST, seed=65)
    a.add("rear", rr, picture=True)

    a.add("cast", plate_tile(CAST, seed=66, seams=False, bevel=True, rivets=False))
    cd = plate_tile(CAST_D, seed=67, seams=False, bevel=True, rivets=True)
    cd.moss_patch(68, MOSS, bottom_bias=True, density=0.20)
    a.add("cast_dark", cd)

    # Coffin plank side panels with moss/rust patina & glowing carved eerie cyan soul-glow runes!
    RUNE_A = [
        "..#..",
        ".#.#.",
        "..#..",
        "#####",
        "..#..",
        ".#.#.",
        "#...#",
    ]
    RUNE_B = [
        ".###.",
        "#...#",
        "..#..",
        ".###.",
        "..#..",
        "#...#",
        ".###.",
    ]

    def grave_panel(with_runes=True):
        t = wood_tile(COFFIN, seed=69 if with_runes else 70, vertical=False, planks=3, iron_nails=True, nail_pal=BRASS)
        t.bevel_box(0, 0, 31, 31, CAST[1], CAST_D[4], CAST[2], thickness=1)
        t.moss_patch(71 if with_runes else 72, MOSS, bottom_bias=True, density=0.18)
        t.rust_drip(4, 0, 8, RUST, seed=73)
        t.rust_drip(27, 0, 6, RUST, seed=74)
        if with_runes:
            t.pixel_glyph(RUNE_A, 7, 11, SOUL[1], glow_c=SOUL[2], alpha=0.95)
            t.pixel_glyph(RUNE_B, 20, 12, SOUL[1], glow_c=SOUL[2], alpha=0.95)
        return t

    a.add("panel_side", grave_panel(with_runes=True), picture=True)
    a.add("panel_top", grave_panel(with_runes=False), picture=True)

    # Tarnished brass bands with moss/patina accents
    bb = tank_drum_tile(BRASS, stripe_col=SOUL[3], seam_col=BRASS[4], rivets_col=BRASS[0])
    bb.moss_patch(75, MOSS, bottom_bias=True, density=0.22)
    a.add("brass_band", bb)
    a.add("brass_cap", cap_tile(BRASS))

    # Coffin wood hood & bone/oak grip sleeves
    cf = wood_tile(COFFIN, seed=76, vertical=False, planks=2, iron_nails=True, nail_pal=CAST)
    cf.moss_patch(77, MOSS, bottom_bias=True, density=0.22)
    a.add("coffin", cf)
    a.add("oak_h", wood_tile(OAK, seed=78, vertical=False, planks=1))
    # Carved bone/oak D-grip wrap
    bn = rubber_grip_tile(BONE, knurled=False)
    bn.hline(0, 31, 15, OAK[2], 0.45)
    a.add("bone_grip", bn)

    # Verdigris moss-patinated tank drum
    tk = tank_drum_tile(TANK, stripe_col=BRASS[2], stripe2_col=RUST[1], seam_col=TANK[4], rivets_col=BRASS[0])
    tk.moss_patch(79, MOSS, bottom_bias=True, density=0.26)
    a.add("tank", tk)
    a.add("tank_end", rear_bulkhead_tile(TANK, TANK, CAST_D, BRASS))
    a.add("hose", hose_tile(CAST_D))

    # Eerie cyan soul-fire lantern glass with gothic iron lattice!
    lt = Tile()
    lt.rect(0, 0, 31, 31, SOUL[4])
    lt.soft_glow_disc(16.0, 17.0, 15.0, SOUL, intensity=1.0)
    lt.rect(13, 12, 18, 22, SOUL[0])
    lt.bevel_box(0, 0, 31, 31, CAST_D[1], CAST_D[4], CAST_D[2], thickness=2)
    lt.vline(15, 0, 31, CAST_D[3], 0.45)
    a.add("lantern", lt, picture=True)

    # Pale bone-silver forged spade auger blades & eerie soul-glint edge
    a.add("blade", auger_tier_tile(BLADE, [0xFFFFFF, 0xECFAFF, BLADE[1], BLADE[2], BLADE[3]], seed=80))
    ed = auger_tier_tile([0xE6FFFF, 0x8EF2FF, 0x38C6DE, 0x1A86A2, 0x0E4A5E], [0xFFFFFF, 0xC4FCFF, 0x62E6FA, 0x26B6D4, 0x127894], seed=81)
    a.add("edge", ed)
    a.add("jaw", jaw_tile(CAST, bolt_pal=BRASS))
    # Dark cast-iron framed glowing cyan soul-rune medallion (clean, never a flat white box!)
    sr = Tile()
    sr.rect(0, 0, 31, 31, CAST_D[3])
    sr.bevel_box(0, 0, 31, 31, BRASS[0], BRASS[4], BRASS[2], thickness=2)
    sr.soft_glow_disc(16.0, 16.0, 11.5, [0xE4FFFF, SOUL[1], SOUL[2], SOUL[4], CAST_D[3]], intensity=0.85)
    sr.pixel_glyph(RUNE_A, 13, 12, 0xFFFFFF, glow_c=SOUL[1], alpha=1.0)
    a.add("soul_rune_em", sr, picture=True)
    a.save()

    body = []
    build_framed_body(a, body, BODY_Z[0], BODY_Z[1], 4.75, 4.2, 4.5,
                      "front", "rear", "cast", "panel_side", "panel_top", "panel_top",
                      "cast_dark", "brass_band", [(4.3, 0.6), (9.8, 0.6)])
    # Glowing eerie cyan soul-rune medallion mounted cleanly on the right flank (never crowding left lantern!)
    box(a, body, AX + 4.2, AY + 1.0, 6.2, AX + 4.4, AY + 2.6, 7.8, "soul_rune_em", emit=True, light=13, full=True,
        west=None, north=None, south=None, up=None, down=None, name="soul_rune")
    # Coffin lid motor hood with wrought-iron straps
    box(a, body, AX - 3.2, AY + 4.75, 4.6, AX + 3.2, AY + 6.3, 9.4, "coffin", down=None, name="hood")
    box(a, body, AX - 2.5, AY + 4.75, 2.9, AX + 2.5, AY + 6.0, 4.6, "coffin", south=None, down=None)
    box(a, body, AX - 2.5, AY + 4.75, 9.4, AX + 2.5, AY + 6.0, 11.4, "coffin", north=None, down=None)
    box(a, body, AX - 2.6, AY + 6.3, 5.4, AX + 2.6, AY + 6.8, 8.6, "coffin", down=None, name="lid")
    for z in (5.0, 8.4):
        box(a, body, AX - 3.4, AY + 4.75, z, AX + 3.4, AY + 6.5, z + 0.5, "cast_dark", down=None, name="strap")
    # Iconic carved bone & oak shovel D-grip over the lid
    for sx in (-1, 1):
        x0, x1 = sorted((AX + sx * 1.0, AX + sx * 1.7))
        box(a, body, x0, AY + 6.8, 6.2, x1, AY + 9.4, 6.9, "oak_h", down=None, name="d_post")
        box(a, body, x0 - 0.12, AY + 6.8, 6.08, x1 + 0.12, AY + 7.4, 7.02, "brass_cap", down=None, name="ferrule")
    box(a, body, AX - 2.2, AY + 9.4, 6.05, AX + 2.2, AY + 10.4, 7.05, "bone_grip", name="d_grip")
    # Exhaust stack
    box(a, body, AX - 2.2, AY + 6.0, 10.0, AX - 1.2, AY + 9.0, 11.0, "cast_dark", down=None, north=None, name="exhaust")
    box(a, body, AX - 2.35, AY + 8.6, 10.0, AX - 1.05, AY + 9.3, 12.0, "cast_dark", south=("hose", True), name="exhaust_outlet")
    # Moss/verdigris fuel drum & hose
    build_side_tank(a, body, AX + 6.7, AY - 1.0, 3.2, 11.2, 2.0, "tank", "tank_end", "cast_dark", "brass_cap")
    box(a, body, AX + 6.3, AY + 0.9, 9.75, AX + 7.1, AY + 6.0, 10.55, "hose", name="fuel_line")
    box(a, body, AX + 3.2, AY + 5.3, 9.85, AX + 6.7, AY + 5.9, 10.45, "hose")
    # Gothic soul-fire lantern hung off left flank bracket
    box(a, body, AX - 6.4, AY + 3.3, 6.6, AX - 4.75, AY + 3.75, 7.4, "cast_dark", name="bracket")
    lx, lz = AX - 6.05, 7.0
    box(a, body, lx - 0.25, AY + 2.65, lz - 0.25, lx + 0.25, AY + 3.3, lz + 0.25, "cast_dark", name="hanger")
    box(a, body, lx - 0.85, AY + 2.2, lz - 0.85, lx + 0.85, AY + 2.65, lz + 0.85, "cast", name="lantern_cap")
    box(a, body, lx - 0.6, AY - 0.1, lz - 0.6, lx + 0.6, AY + 2.2, lz + 0.6, "lantern", emit=True, full=True, name="lantern_light")
    for sx in (-1, 1):
        for sz in (-1, 1):
            box(a, body,
                lx + sx * 0.6 - 0.14 + 0.14 * sx, AY - 0.07, lz + sz * 0.6 - 0.14 + 0.14 * sz,
                lx + sx * 0.6 + 0.14 + 0.14 * sx, AY + 2.17, lz + sz * 0.6 + 0.14 + 0.14 * sz,
                "cast_dark", name="lantern_post")
    box(a, body, lx - 0.85, AY - 0.55, lz - 0.85, lx + 0.85, AY - 0.1, lz + 0.85, "cast", name="lantern_base")
    # Trigger & rear cross with carved bone/oak grips & tarnished brass caps
    box(a, body, AX - 0.4, AY - 6.2, CROSS_Z - 0.5, AX + 0.4, AY - 4.75, CROSS_Z + 0.4, "brass_cap", name="trigger")
    build_rear_cross(a, body, CROSS_Z, REACH, "cast_dark", "cast", "cast", "brass_cap",
                     grips=("bone_grip", [("y", -1), ("x", -1)]))

    # Spinning helical shovel-blade auger!
    still = []
    for i, (z0, z1, h) in enumerate([(-5.0, -1.8, 1.05), (-8.2, -5.0, 0.9), (-11.4, -8.2, 0.75), (-13.6, -11.4, 0.6)]):
        star8(a, still, z0, z1, h, "cast", 22.5 * i, name="shaft" if i == 0 else None)
    n, pitch, turn = 14, 0.78, 360.0 / 14
    for s in (0, 180):
        for i in range(n):
            z1 = -2.12 - i * pitch
            z0 = z1 - pitch
            r_out = 4.3 - 2.8 * i / (n - 1)
            r_in = 0.55
            box(a, still, AX + r_in, AY - 0.17, z0, AX + r_out, AY + 0.17, z1, "blade",
                east="edge", rot=zrot(s + i * turn), name="flight" if (s == 0 and i == 0) else None)
    for x, t_h, z0, z1, nm in ((1.7, 0.3, -14.2, -13.0, "spade"), (1.15, 0.26, -15.2, -14.2, None), (0.6, 0.22, -15.9, -15.2, None)):
        box(a, still, AX - x, AY - t_h, z0, AX + x, AY + t_h, z1, "blade",
            east="edge", west="edge", north="edge", name=nm)
    build_chuck(a, still, -2.6, 1.0, 2.9, 5.0, 2.3, "cast_dark", "jaw", ring=(3.6, 4.5, "brass_cap", 1.0))

    def moving(frame):
        return spun(still, MOTOR_STEP * frame)

    return "grave_auger", a, body, moving


# ==============================================================================
# Writer (Preserves exact existing display transforms!)
# ==============================================================================

def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def make_model_json(atlas, elements, displays, credit):
    return OrderedDict([
        ("credit", credit),
        ("texture_size", [ATLAS_SIZE, ATLAS_SIZE]),
        ("textures", OrderedDict([(atlas.name, f"tomyen:item/{atlas.name}"), ("particle", f"tomyen:item/{atlas.name}")])),
        ("display", displays),
        ("elements", elements),
    ])


def main():
    builders = [
        build_hand_drill,
        build_steel_drill,
        build_carbide_drill,
        build_star_drill,
        build_grave_auger,
    ]
    preview_dir = os.path.join(ROOT, "docs", "art-overhaul", "renders", "_tmp_drill_composites")
    os.makedirs(preview_dir, exist_ok=True)

    for fn in builders:
        name, atlas, body, moving_fn = fn()
        # Preserve EXACT existing display transforms from disk
        body_path = os.path.join(MODELS, f"{name}.json")
        with open(body_path, "r", encoding="utf-8") as f:
            old_model = json.load(f, object_pairs_hook=OrderedDict)
        displays = old_model["display"]

        credit = f"tomyen {name} - 256x256 Jappa overhaul by tools/overhaul_drills.py"
        # Check body standalone + all 12 spin frames together with body
        check_model(name, body)
        write_json(body_path, make_model_json(atlas, body, displays, credit))

        spin0 = None
        for frame in range(FRAMES):
            parts = moving_fn(frame)
            check_model(f"{name}_spin_{frame}", body + parts)
            write_json(os.path.join(MODELS, f"{name}_spin_{frame}.json"),
                       make_model_json(atlas, parts, displays, credit))
            if frame == 0:
                spin0 = parts

        # Also emit a temporary composite JSON (body + spin_0) strictly for render_3d_preview.ps1 QA
        write_json(os.path.join(preview_dir, f"{name}_full.json"),
                   make_model_json(atlas, body + spin0, displays, credit))
        print(f"OK {name}: 256x256 atlas ({atlas.n}/64 swatches), {len(body)} body + {len(spin0)} spin = {len(body) + len(spin0)} cubes, 0 z-fights across {FRAMES} frames")


if __name__ == "__main__":
    main()
