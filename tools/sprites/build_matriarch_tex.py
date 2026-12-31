#!/usr/bin/env python3
"""
Builds all textures for the Tier 2 Aquatic/Fishing Boss:
  Dread Catfish Matriarch (tomyen:dread_catfish_matriarch)

Generates (pure Python stdlib, deterministic, zero external dependencies):
  1. assets/tomyen/textures/entity/dread_catfish_matriarch/dread_catfish_matriarch.png (128x128)
  2. assets/tomyen/textures/entity/dread_catfish_matriarch/dread_catfish_matriarch_glow.png (128x128)
  3. assets/tomyen/textures/entity/dread_catfish_matriarch/abyssal_brine.png (16x16)
  4. assets/tomyen/textures/item/matriarch_lantern_trophy.png (16x16)
  5. assets/tomyen/textures/item/dread_catfish_matriarch_spawn_egg.png (16x16)

Strictly validates every box's texOffs(u, v) against DreadCatfishMatriarchModel.java
for 0 UV overlaps and 0 out-of-bounds pixels.
"""

from __future__ import annotations

import math
import os
import random
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
ASSETS = ROOT / "src" / "main" / "resources" / "assets" / "tomyen" / "textures"
ENTITY_DIR = ASSETS / "entity" / "dread_catfish_matriarch"
ITEM_DIR = ASSETS / "item"

# --- Minimal RGBA Canvas + PNG Writer -----------------------------------------

class Canvas:
    def __init__(self, width: int, height: int, fill=(0, 0, 0, 0)):
        self.w = width
        self.h = height
        r, g, b, a = fill
        self.data = bytearray([r, g, b, a] * (width * height))

    def set(self, x: int, y: int, rgba: tuple[int, int, int, int]) -> None:
        if 0 <= x < self.w and 0 <= y < self.h:
            i = (y * self.w + x) * 4
            self.data[i : i + 4] = bytes(rgba)

    def get(self, x: int, y: int) -> tuple[int, int, int, int]:
        if 0 <= x < self.w and 0 <= y < self.h:
            i = (y * self.w + x) * 4
            return tuple(self.data[i : i + 4])
        return (0, 0, 0, 0)

    def blend(self, x: int, y: int, rgba: tuple[int, int, int, int]) -> None:
        if not (0 <= x < self.w and 0 <= y < self.h):
            return
        sr, sg, sb, sa = rgba
        if sa == 0:
            return
        if sa == 255:
            self.set(x, y, rgba)
            return
        dr, dg, db, da = self.get(x, y)
        af = sa / 255.0
        inv = 1.0 - af
        oa = int(min(255, sa + da * inv))
        if oa == 0:
            self.set(x, y, (0, 0, 0, 0))
            return
        or_ = int((sr * af + dr * (da / 255.0) * inv) / (oa / 255.0))
        og = int((sg * af + dg * (da / 255.0) * inv) / (oa / 255.0))
        ob = int((sb * af + db * (da / 255.0) * inv) / (oa / 255.0))
        self.set(x, y, (max(0, min(255, or_)), max(0, min(255, og)), max(0, min(255, ob)), oa))

    def fill_rect(self, x0: int, y0: int, w: int, h: int, rgba: tuple[int, int, int, int]) -> None:
        for y in range(y0, y0 + h):
            for x in range(x0, x0 + w):
                self.set(x, y, rgba)

    def save_png(self, path: Path) -> None:
        path.parent.mkdir(parents=True, exist_ok=True)
        raw = bytearray()
        stride = self.w * 4
        for y in range(self.h):
            raw.append(0)  # Filter type 0 (None)
            raw.extend(self.data[y * stride : (y + 1) * stride])

        def chunk(ctype: bytes, payload: bytes) -> bytes:
            crc = zlib.crc32(ctype + payload) & 0xFFFFFFFF
            return struct.pack(">I", len(payload)) + ctype + payload + struct.pack(">I", crc)

        ihdr = struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0)
        idat = zlib.compress(bytes(raw), level=9)
        png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", idat) + chunk(b"IEND", b"")
        path.write_bytes(png)


# --- Color Helpers (Mojang Jappa Hue-Shifted Palettes) ------------------------

def hex_rgba(h: str, a: int = 255) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), a)


def jitter(c: tuple[int, int, int, int], rng: random.Random, amt: int = 6) -> tuple[int, int, int, int]:
    d = rng.randint(-amt, amt)
    return (
        max(0, min(255, c[0] + d)),
        max(0, min(255, c[1] + d)),
        max(0, min(255, c[2] + d)),
        c[3],
    )


def mix(c1: tuple[int, int, int, int], c2: tuple[int, int, int, int], t: float) -> tuple[int, int, int, int]:
    t = max(0.0, min(1.0, t))
    return (
        int(c1[0] + (c2[0] - c1[0]) * t),
        int(c1[1] + (c2[1] - c1[1]) * t),
        int(c1[2] + (c2[2] - c1[2]) * t),
        int(c1[3] + (c2[3] - c1[3]) * t),
    )


# Dread Catfish Matriarch Jappa Palette (matched to approved concept art)
SLATE_DEEP   = hex_rgba("#1E2A2B")  # Deep plate crevices / shadows
SLATE_DARK   = hex_rgba("#2C3D3E")  # Dark armored plate base
SLATE_MID    = hex_rgba("#3F5453")  # Mid slate-green armor
SLATE_LIGHT  = hex_rgba("#556E6A")  # Highlighted beveled armor ridge
SLATE_BRIGHT = hex_rgba("#6E8880")  # Top bevel sheen

MOSS_DARK    = hex_rgba("#2F441E")  # Deep riverbank moss
MOSS_MID     = hex_rgba("#4C692B")  # Vibrant mossy olive patch
MOSS_LIGHT   = hex_rgba("#6B8B3B")  # Sunlit moss highlight
MOSS_BRIGHT  = hex_rgba("#8AA94E")  # Bright moss tips

BELLY_DARK   = hex_rgba("#5B6E5B")  # Lower flank transition
BELLY_MID    = hex_rgba("#7E937B")  # Pale sage belly plate
BELLY_LIGHT  = hex_rgba("#9CB096")  # Underbelly highlight

FIN_DARK     = hex_rgba("#283932")  # Fin spine dark
FIN_MID      = hex_rgba("#455C45")  # Fin membrane olive-slate
FIN_LIGHT    = hex_rgba("#677E53")  # Fin ray olive highlight
FIN_TIP      = hex_rgba("#889E68")  # Fin outer edge highlight

MAW_DARK     = hex_rgba("#2C1116")  # Deep throat
MAW_MID      = hex_rgba("#4B1D24")  # Fleshy mouth roof / tongue
MAW_LIGHT    = hex_rgba("#6E2D35")  # Gumline

FANG_SHADOW  = hex_rgba("#B9B199")
FANG_MID     = hex_rgba("#E4DEC9")
FANG_TIP     = hex_rgba("#FCF9EC")

IRON_DARK    = hex_rgba("#252D30")
IRON_MID     = hex_rgba("#3F4B4F")
IRON_LIGHT   = hex_rgba("#647478")

CYAN_DEEP    = hex_rgba("#127B96")
CYAN_MID     = hex_rgba("#29C9DE")
CYAN_BRIGHT  = hex_rgba("#7CF7FF")
CYAN_CORE    = hex_rgba("#E2FFFF")

BARBEL_DARK  = hex_rgba("#2A3B31")
BARBEL_MID   = hex_rgba("#465D49")
BARBEL_LIGHT = hex_rgba("#6D8468")


# --- Exact UV Map matching DreadCatfishMatriarchModel.java --------------------
# Each entry: name -> (u, v, w, h, d)
BOXES: dict[str, tuple[int, int, int, int, int]] = {
    # Row 1 (y = 0..25)
    "body":        (0,   0, 18, 12, 14),
    "head":        (64,  0, 20,  7, 12),
    "brow_r":      (64, 19,  3,  2,  5),
    "brow_l":      (80, 19,  3,  2,  5),
    "eye_r":       (96, 19,  1,  2,  3),
    "eye_l":       (104,19,  1,  2,  3),
    "chin_r1":     (112,19,  1,  6,  1),
    "chin_l1":     (116,19,  1,  6,  1),
    "chin_r0":     (120,19,  1,  4,  1),
    "chin_l0":     (124,19,  1,  4,  1),
    # Row 2 (y = 26..47)
    "mid":         (0,  26, 15, 11, 11),
    "jaw":         (52, 26, 19,  3, 11),
    "lantern_core":(112,26,  4,  4,  4),
    "stalk_base":  (112,34,  2,  9,  2),
    "stalk_mid":   (120,34,  2,  8,  2),
    "lantern_top": (52, 40,  5,  2,  5),
    "lantern_bot": (72, 40,  5,  1,  5),
    "pelvic":      (92, 40,  5,  1,  5),
    # Row 3 (y = 48..77)
    "caudal_fin":  (0,  48,  1, 18, 12),
    "dorsal":      (26, 48,  1,  9, 13),
    "tail1":       (54, 48, 11,  9,  9),
    "tail2":       (94, 48,  7,  7,  7),
    "stalk_tip":   (122,48,  1,  4,  1),
    "dorsal2":     (54, 66,  1,  4,  8),
    "pec_r":       (72, 66, 10,  2,  8),
    # Row 4 (y = 78..116)
    "body_ridge":  (0,  78, 12,  2, 12),
    "upper_teeth": (48, 78, 19,  2, 10),
    "lower_teeth": (0,  92, 18,  2,  9),
    "pec_l":       (54, 92, 10,  2,  8),
    "barbel_r1":   (0, 104,  2,  2, 10),
    "barbel_l1":   (24,104,  2,  2, 10),
    "barbel_r2":   (48,104,  1,  1, 10),
    "barbel_l2":   (70,104,  1,  1, 10),
    "gill_r":      (92,104,  1,  7,  5),
    "gill_l":      (104,104, 1,  7,  5),
}


def face_rects(u: int, v: int, w: int, h: int, d: int) -> dict[str, tuple[int, int, int, int]]:
    """Returns standard Minecraft box face rectangles (x, y, fw, fh) for each of the 6 faces."""
    return {
        "top":    (u + d,         v,     w, d),
        "bottom": (u + d + w,     v,     w, d),
        "right":  (u,             v + d, d, h),
        "front":  (u + d,         v + d, w, h),
        "left":   (u + d + w,     v + d, d, h),
        "back":   (u + 2 * d + w, v + d, w, h),
    }


def validate_uv_atlas() -> None:
    """Strictly verifies 0 overlaps and 0 out-of-bounds pixels across all 128x128 UV faces."""
    owner: dict[tuple[int, int], str] = {}
    for name, (u, v, w, h, d) in BOXES.items():
        for fname, (fx, fy, fw, fh) in face_rects(u, v, w, h, d).items():
            for y in range(fy, fy + fh):
                for x in range(fx, fx + fw):
                    if not (0 <= x < 128 and 0 <= y < 128):
                        raise ValueError(f"UV out of bounds: {name}.{fname} pixel ({x},{y})")
                    if (x, y) in owner:
                        raise ValueError(f"UV overlap at ({x},{y}): {owner[(x, y)]} vs {name}.{fname}")
                    owner[(x, y)] = f"{name}.{fname}"
    print(f"[OK] Validated {len(BOXES)} boxes ({len(owner)} textured pixels, 0 overlaps, 0 OOB) in 128x128 atlas.")


# --- Painting Primitives ------------------------------------------------------

def value_noise(x: int, y: int, seed: int) -> float:
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = (n ^ (n >> 13)) * 1274126177 & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def smooth_noise(x: float, y: float, scale: float, seed: int) -> float:
    sx, sy = x / scale, y / scale
    ix, iy = int(math.floor(sx)), int(math.floor(sy))
    fx, fy = sx - ix, sy - iy
    fx = fx * fx * (3.0 - 2.0 * fx)
    fy = fy * fy * (3.0 - 2.0 * fy)
    a = value_noise(ix, iy, seed)
    b = value_noise(ix + 1, iy, seed)
    c = value_noise(ix, iy + 1, seed)
    d = value_noise(ix + 1, iy + 1, seed)
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def paint_armored_face(
    img: Canvas,
    rect: tuple[int, int, int, int],
    rng: random.Random,
    seed: int,
    moss_strength: float = 0.5,
    belly_bottom: bool = False,
    plate_cols: int = 2,
    plate_rows: int = 2,
    is_top: bool = False,
    is_bottom: bool = False,
) -> None:
    fx, fy, fw, fh = rect
    if fw <= 0 or fh <= 0:
        return
    for ly in range(fh):
        for lx in range(fw):
            if is_bottom:
                # Pale armored sage belly with plate seams
                seam = (lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1 or (fw >= 6 and lx == fw // 2) or (fh >= 5 and ly % 4 == 0))
                n = smooth_noise(lx, ly, 2.5, seed + 99)
                if seam:
                    col = BELLY_DARK
                elif n > 0.62:
                    col = BELLY_LIGHT
                else:
                    col = BELLY_MID
                img.set(fx + lx, fy + ly, jitter(col, rng, 5))
                continue

            # Armored slate-green plate grid with beveled ridges
            px_step = max(3, fw // max(1, plate_cols))
            py_step = max(3, fh // max(1, plate_rows))
            in_x = lx % px_step
            in_y = ly % py_step

            is_border = lx == 0 or lx == fw - 1 or ly == 0 or ly == fh - 1
            is_seam = (in_x == 0 and lx > 0) or (in_y == 0 and ly > 0)
            is_bevel_hi = (in_x == 1 or in_y == 1) and not is_border

            # Belly fade at lower third of side faces
            v_frac = ly / max(1, fh - 1)
            if belly_bottom and v_frac > 0.72:
                if v_frac > 0.86:
                    col = BELLY_LIGHT if not is_seam else BELLY_DARK
                else:
                    col = BELLY_MID if not is_seam else SLATE_DARK
                img.set(fx + lx, fy + ly, jitter(col, rng, 5))
                continue

            n1 = smooth_noise(lx, ly, 3.0, seed)
            n2 = smooth_noise(lx, ly, 2.2, seed + 37)

            if is_border or is_seam:
                col = SLATE_DEEP
            elif is_bevel_hi and (is_top or ly < fh // 2):
                col = SLATE_BRIGHT if is_top else SLATE_LIGHT
            elif n1 > 0.66:
                col = SLATE_LIGHT
            elif n1 < 0.30:
                col = SLATE_DARK
            else:
                col = SLATE_MID

            # Draping mossy olive patches (heavier on top & upper sides)
            moss_bias = moss_strength * (1.15 if is_top else (1.0 - 0.55 * v_frac))
            if n2 < moss_bias * 0.52 and not is_border:
                if n2 < moss_bias * 0.18:
                    col = MOSS_BRIGHT if is_top else MOSS_LIGHT
                elif n2 < moss_bias * 0.34:
                    col = MOSS_MID
                else:
                    col = MOSS_DARK

            img.set(fx + lx, fy + ly, jitter(col, rng, 5))


def paint_box_armored(
    img: Canvas,
    name: str,
    rng: random.Random,
    seed: int,
    moss: float = 0.55,
    plate_cols: int = 3,
    plate_rows: int = 2,
    belly: bool = True,
) -> None:
    u, v, w, h, d = BOXES[name]
    f = face_rects(u, v, w, h, d)
    paint_armored_face(img, f["top"],    rng, seed + 1, moss_strength=moss + 0.18, is_top=True,  plate_cols=plate_cols, plate_rows=plate_rows)
    paint_armored_face(img, f["bottom"], rng, seed + 2, moss_strength=0.0,         is_bottom=belly)
    paint_armored_face(img, f["right"],  rng, seed + 3, moss_strength=moss,        belly_bottom=belly, plate_cols=plate_rows, plate_rows=2)
    paint_armored_face(img, f["left"],   rng, seed + 4, moss_strength=moss,        belly_bottom=belly, plate_cols=plate_rows, plate_rows=2)
    paint_armored_face(img, f["front"],  rng, seed + 5, moss_strength=moss * 0.6,  belly_bottom=belly, plate_cols=plate_cols, plate_rows=2)
    paint_armored_face(img, f["back"],   rng, seed + 6, moss_strength=moss * 0.5,  belly_bottom=belly, plate_cols=plate_cols, plate_rows=2)


def paint_head_and_jaw(img: Canvas, rng: random.Random) -> None:
    # Head cranium
    paint_box_armored(img, "head", rng, seed=101, moss=0.62, plate_cols=4, plate_rows=2, belly=False)
    # Paint dark fleshy roof of mouth on bottom of head
    f_head = face_rects(*BOXES["head"])
    bx, by, bw, bh = f_head["bottom"]
    for ly in range(bh):
        for lx in range(bw):
            edge = lx <= 1 or lx >= bw - 2 or ly <= 1 or ly >= bh - 1
            col = MAW_LIGHT if edge else (MAW_DARK if (3 < lx < bw - 4 and ly > 3) else MAW_MID)
            img.set(bx + lx, by + ly, jitter(col, rng, 4))
    # Nostrils + brow moss on front of head
    fx, fy, fw, fh = f_head["front"]
    for nx in (5, 6, fw - 7, fw - 6):
        img.set(fx + nx, fy + 2, SLATE_DEEP)
        img.set(fx + nx, fy + 3, SLATE_DARK)
    # Dark lip rim along bottom edge of head front
    for lx in range(fw):
        img.set(fx + lx, fy + fh - 1, SLATE_DEEP)

    # Armored brow ridges
    paint_box_armored(img, "brow_r", rng, seed=120, moss=0.45, plate_cols=1, plate_rows=1, belly=False)
    paint_box_armored(img, "brow_l", rng, seed=125, moss=0.45, plate_cols=1, plate_rows=1, belly=False)

    # Lower jaw
    paint_box_armored(img, "jaw", rng, seed=140, moss=0.25, plate_cols=4, plate_rows=1, belly=True)
    # Fleshy mouth floor & tongue on TOP of lower jaw!
    f_jaw = face_rects(*BOXES["jaw"])
    tx, ty, tw, th = f_jaw["top"]
    for ly in range(th):
        for lx in range(tw):
            border = lx == 0 or lx == tw - 1 or ly == 0 or ly == th - 1
            tongue = (4 <= lx <= tw - 5) and (2 <= ly <= th - 3)
            if border:
                col = SLATE_DARK
            elif tongue:
                col = MAW_LIGHT if (6 <= lx <= tw - 7 and ly < th - 4) else MAW_MID
            else:
                col = MAW_DARK
            img.set(tx + lx, ty + ly, jitter(col, rng, 4))

    # Upper serrated teeth rim (alpha=0 gaps between sharp ivory fangs!)
    f_ut = face_rects(*BOXES["upper_teeth"])
    # Keep top/bottom/back transparent so no stray solid cap hides the maw
    for face_key in ("front", "left", "right"):
        rx, ry, rw, rh = f_ut[face_key]
        for ly in range(rh):
            for lx in range(rw):
                # Alternating tall sharp fangs (pointing downward: solid at top ly=0, jagged tips at ly=1)
                tooth_slot = lx % 3
                if face_key == "front":
                    if tooth_slot == 0:
                        col = FANG_TIP if ly == 1 else FANG_MID
                        img.set(rx + lx, ry + ly, col)
                    elif tooth_slot == 1 and ly == 0:
                        img.set(rx + lx, ry + ly, FANG_SHADOW)
                else:
                    if lx % 2 == 0 and (ly == 0 or lx % 4 == 0):
                        img.set(rx + lx, ry + ly, FANG_TIP if ly == 1 else FANG_MID)

    # Lower serrated teeth rim (pointing upward: solid at bottom ly=1, sharp tips at ly=0)
    f_lt = face_rects(*BOXES["lower_teeth"])
    for face_key in ("front", "left", "right"):
        rx, ry, rw, rh = f_lt[face_key]
        for ly in range(rh):
            for lx in range(rw):
                tooth_slot = (lx + 1) % 3
                if face_key == "front":
                    if tooth_slot == 0:
                        col = FANG_TIP if ly == 0 else FANG_MID
                        img.set(rx + lx, ry + ly, col)
                    elif tooth_slot == 1 and ly == 1:
                        img.set(rx + lx, ry + ly, FANG_SHADOW)
                else:
                    if lx % 2 == 1 and (ly == 1 or lx % 4 == 1):
                        img.set(rx + lx, ry + ly, FANG_TIP if ly == 0 else FANG_MID)


def paint_eyes_and_lantern(base: Canvas, glow: Canvas, rng: random.Random) -> None:
    # Glowing icy-cyan eyes under brows
    for ename in ("eye_r", "eye_l"):
        f = face_rects(*BOXES[ename])
        for fname, (rx, ry, rw, rh) in f.items():
            for ly in range(rh):
                for lx in range(rw):
                    is_core = (fname in ("left", "right") and lx == 1 and ly == 0) or (fname == "front" and ly == 0)
                    bcol = CYAN_CORE if is_core else CYAN_BRIGHT
                    gcol = CYAN_CORE if is_core else CYAN_MID
                    base.set(rx + lx, ry + ly, bcol)
                    glow.set(rx + lx, ry + ly, gcol)

    # Angler stalk (mossy dark slate-iron)
    for sname, sseed in (("stalk_base", 201), ("stalk_mid", 202), ("stalk_tip", 203)):
        f = face_rects(*BOXES[sname])
        for fname, (rx, ry, rw, rh) in f.items():
            for ly in range(rh):
                for lx in range(rw):
                    n = smooth_noise(lx, ly, 2.0, sseed)
                    if ly % 3 == 0:
                        col = SLATE_DEEP
                    elif n > 0.62:
                        col = MOSS_MID
                    else:
                        col = SLATE_MID if lx == 0 else SLATE_DARK
                    base.set(rx + lx, ry + ly, jitter(col, rng, 4))

    # Lantern iron/mossy top & bottom caps
    for cname, cseed in (("lantern_top", 210), ("lantern_bot", 211)):
        f = face_rects(*BOXES[cname])
        for fname, (rx, ry, rw, rh) in f.items():
            for ly in range(rh):
                for lx in range(rw):
                    edge = lx == 0 or lx == rw - 1 or ly == 0 or ly == rh - 1
                    if edge:
                        col = IRON_DARK
                    elif (lx + ly) % 3 == 0:
                        col = MOSS_DARK
                    else:
                        col = IRON_LIGHT if fname == "top" else IRON_MID
                    base.set(rx + lx, ry + ly, jitter(col, rng, 4))
                    # Faint cyan reflection on underside of top cap & top of bottom cap
                    if (cname == "lantern_top" and fname == "bottom") or (cname == "lantern_bot" and fname == "top"):
                        if not edge:
                            glow.set(rx + lx, ry + ly, hex_rgba("#29C9DE", 160))

    # Glowing Cyan Lantern Core (with thin iron corner cage bars!)
    f_core = face_rects(*BOXES["lantern_core"])
    for fname, (rx, ry, rw, rh) in f_core.items():
        for ly in range(rh):
            for lx in range(rw):
                if fname in ("front", "back", "left", "right"):
                    # Corner vertical cage bars in dark iron
                    if (lx == 0 or lx == rw - 1) and (ly == 0 or ly == rh - 1):
                        base.set(rx + lx, ry + ly, IRON_DARK)
                        glow.set(rx + lx, ry + ly, hex_rgba("#127B96", 90))
                    elif (lx == 1 or lx == 2) and (ly == 1 or ly == 2):
                        base.set(rx + lx, ry + ly, CYAN_CORE)
                        glow.set(rx + lx, ry + ly, CYAN_CORE)
                    else:
                        base.set(rx + lx, ry + ly, CYAN_BRIGHT)
                        glow.set(rx + lx, ry + ly, CYAN_BRIGHT)
                else:
                    base.set(rx + lx, ry + ly, CYAN_MID)
                    glow.set(rx + lx, ry + ly, CYAN_MID)


def paint_dorsal_fin(img: Canvas, name: str, rng: random.Random, seed: int) -> None:
    """Paints a tall spiky serrated dorsal crest fin with alpha=0 cutout silhouette."""
    u, v, w, h, d = BOXES[name]
    f = face_rects(u, v, w, h, d)
    # Paint side planes ("left" and "right", dimensions d x h)
    for fname in ("left", "right"):
        rx, ry, rw, rh = f[fname]
        for ly in range(rh):
            for lx in range(rw):
                # In MC, right face has front(-Z) at lx=rw-1, left face has front(-Z) at lx=0
                z_idx = lx if fname == "left" else (rw - 1 - lx)
                z_frac = z_idx / max(1, rw - 1)
                # Arch crest silhouette peaking around z_frac = 0.30, tapering back with jagged spines!
                peak = math.sin(math.pow(z_frac, 0.72) * math.pi)
                spine_spike = 1.6 if (z_idx % 2 == 0) else 0.0
                fin_height = max(1.0, peak * (rh - 1.5) + spine_spike)
                dist_from_bottom = (rh - 1) - ly
                if dist_from_bottom > fin_height:
                    continue  # Transparent cutout!
                is_spine = (z_idx % 2 == 0)
                if dist_from_bottom >= fin_height - 1.1:
                    col = FIN_TIP if is_spine else FIN_LIGHT
                elif is_spine:
                    col = FIN_DARK if dist_from_bottom < rh * 0.45 else FIN_LIGHT
                else:
                    col = FIN_MID if dist_from_bottom > rh * 0.3 else SLATE_DARK
                img.set(rx + lx, ry + ly, jitter(col, rng, 5))
    # Fill thin spine edges subtly only along lower base so no solid floating box cap shows
    for fname in ("front", "back", "bottom"):
        rx, ry, rw, rh = f[fname]
        for ly in range(rh):
            for lx in range(rw):
                if fname == "bottom" or ly >= rh - 3:
                    img.set(rx + lx, ry + ly, FIN_DARK)


def paint_caudal_fin(img: Canvas, rng: random.Random) -> None:
    """Paints a sweeping forked crescent caudal tail fin with alpha=0 cutout silhouette."""
    u, v, w, h, d = BOXES["caudal_fin"]
    f = face_rects(u, v, w, h, d)
    for fname in ("left", "right"):
        rx, ry, rw, rh = f[fname]
        cy = (rh - 1) * 0.5
        for ly in range(rh):
            for lx in range(rw):
                # Distance back from tail peduncle (0 = attached to peduncle, 1 = trailing tip)
                z_idx = lx if fname == "left" else (rw - 1 - lx)
                zf = z_idx / max(1, rw - 1)
                yd = abs(ly - cy) / (cy + 0.01)  # 0 at center, 1 at top/bottom tips
                # Outer expanding fan curve
                outer_max_y = 0.28 + 0.76 * math.pow(zf, 0.72)
                # Inner V-fork notch starting at zf > 0.38
                inner_min_y = max(0.0, (zf - 0.36) * 1.18)
                # Slight scalloped edge
                scallop = 0.04 * math.sin(ly * 1.9)
                if yd > outer_max_y + scallop or yd < inner_min_y:
                    continue  # Transparent forked cutout!
                # Outer armored border
                if yd > outer_max_y - 0.14:
                    col = SLATE_DARK if zf < 0.6 else FIN_DARK
                elif zf > 0.84:
                    col = FIN_TIP
                elif (ly + z_idx // 2) % 2 == 0:
                    col = FIN_LIGHT
                else:
                    col = FIN_MID
                if zf < 0.22:
                    col = mix(SLATE_MID, col, zf / 0.22)
                img.set(rx + lx, ry + ly, jitter(col, rng, 5))


def paint_pectoral_fin(img: Canvas, name: str, rng: random.Random, seed: int, is_left: bool) -> None:
    """Broad armored pectoral fins with notched mossy trailing edge."""
    u, v, w, h, d = BOXES[name]
    f = face_rects(u, v, w, h, d)
    for fname in ("top", "bottom"):
        rx, ry, rw, rh = f[fname]
        for ly in range(rh):
            for lx in range(rw):
                # x_out: 0 at body attachment, 1 at outer wingtip
                x_out = (lx / max(1, rw - 1)) if is_left else ((rw - 1 - lx) / max(1, rw - 1))
                z_back = ly / max(1, rh - 1)
                # Tapered swept-back wing silhouette
                min_z = 0.22 * x_out
                max_z = 1.0 - 0.32 * (x_out * x_out)
                if z_back < min_z or z_back > max_z:
                    continue
                if z_back < min_z + 0.20:
                    col = SLATE_LIGHT if fname == "top" else BELLY_MID
                elif (ly % 2 == 0) and x_out > 0.25:
                    col = FIN_LIGHT if fname == "top" else BELLY_MID
                else:
                    col = FIN_MID if fname == "top" else BELLY_DARK
                if fname == "top" and smooth_noise(lx, ly, 2.3, seed) < 0.34 and x_out < 0.6:
                    col = MOSS_MID
                img.set(rx + lx, ry + ly, jitter(col, rng, 5))
    # Leading edge armor
    for fname in ("front",):
        rx, ry, rw, rh = f[fname]
        for ly in range(rh):
            for lx in range(rw):
                img.set(rx + lx, ry + ly, jitter(SLATE_DARK, rng, 4))


def paint_barbels_and_gills(img: Canvas, rng: random.Random) -> None:
    for bname, s in (
        ("barbel_r1", 301), ("barbel_l1", 302),
        ("barbel_r2", 303), ("barbel_l2", 304),
        ("chin_r1", 305), ("chin_l1", 306),
        ("chin_r0", 307), ("chin_l0", 308),
    ):
        f = face_rects(*BOXES[bname])
        for fname, (rx, ry, rw, rh) in f.items():
            for ly in range(rh):
                for lx in range(rw):
                    col = BARBEL_LIGHT if (fname == "top" or ly == 0) else (BARBEL_DARK if (lx + ly) % 3 == 0 else BARBEL_MID)
                    img.set(rx + lx, ry + ly, jitter(col, rng, 4))

    for gname, s in (("gill_r", 310), ("gill_l", 311)):
        paint_box_armored(img, gname, rng, seed=s, moss=0.35, plate_cols=1, plate_rows=2, belly=True)

    # Pelvic fins
    f_pel = face_rects(*BOXES["pelvic"])
    for fname, (rx, ry, rw, rh) in f_pel.items():
        for ly in range(rh):
            for lx in range(rw):
                col = FIN_LIGHT if (lx + ly) % 2 == 0 else FIN_MID
                img.set(rx + lx, ry + ly, jitter(col, rng, 4))


def build_entity_textures() -> None:
    validate_uv_atlas()
    rng = random.Random(260307)
    base = Canvas(128, 128, (0, 0, 0, 0))
    glow = Canvas(128, 128, (0, 0, 0, 0))

    # Armored body segments
    paint_box_armored(base, "body",       rng, seed=11, moss=0.68, plate_cols=3, plate_rows=3, belly=True)
    paint_box_armored(base, "body_ridge", rng, seed=19, moss=0.75, plate_cols=2, plate_rows=3, belly=False)
    paint_box_armored(base, "mid",        rng, seed=23, moss=0.60, plate_cols=3, plate_rows=2, belly=True)
    paint_box_armored(base, "tail1",      rng, seed=31, moss=0.52, plate_cols=2, plate_rows=2, belly=True)
    paint_box_armored(base, "tail2",      rng, seed=41, moss=0.40, plate_cols=2, plate_rows=2, belly=True)

    # Head, gaping jaws, fangs
    paint_head_and_jaw(base, rng)

    # Glowing eyes & dangling cyan lantern
    paint_eyes_and_lantern(base, glow, rng)

    # Fins, barbels, gills
    paint_dorsal_fin(base, "dorsal",  rng, seed=61)
    paint_dorsal_fin(base, "dorsal2", rng, seed=67)
    paint_caudal_fin(base, rng)
    paint_pectoral_fin(base, "pec_r", rng, seed=71, is_left=False)
    paint_pectoral_fin(base, "pec_l", rng, seed=73, is_left=True)
    paint_barbels_and_gills(base, rng)

    base.save_png(ENTITY_DIR / "dread_catfish_matriarch.png")
    glow.save_png(ENTITY_DIR / "dread_catfish_matriarch_glow.png")
    print(f"[OK] Wrote {ENTITY_DIR / 'dread_catfish_matriarch.png'} & _glow.png")


def build_brine_orb_texture() -> None:
    """16x16 pressurized glowing cyan-brine water-sludge orb for AbyssalBrineRenderer."""
    img = Canvas(16, 16, (0, 0, 0, 0))
    cx, cy = 7.5, 7.5
    for y in range(16):
        for x in range(16):
            dx, dy = x - cx, y - cy
            dist = math.hypot(dx, dy)
            if dist > 7.2:
                continue
            angle = math.atan2(dy, dx)
            swirl = 0.5 + 0.5 * math.sin(angle * 3.0 + dist * 0.9)
            if dist < 2.4:
                col = CYAN_CORE
            elif dist < 4.2:
                col = mix(CYAN_BRIGHT, CYAN_MID, (dist - 2.4) / 1.8)
            elif dist < 5.8:
                col = mix(CYAN_MID, hex_rgba("#2B6E68"), swirl * 0.65)
            else:
                alpha = int(max(0, min(255, (7.2 - dist) / 1.4 * 210)))
                c = hex_rgba("#1D4E52")
                col = (c[0], c[1], c[2], alpha)
            img.set(x, y, col)
    img.save_png(ENTITY_DIR / "abyssal_brine.png")
    print(f"[OK] Wrote {ENTITY_DIR / 'abyssal_brine.png'}")


def build_trophy_sprite() -> None:
    """
    16x16 crisp Mojang Jappa sprite for matriarch_lantern_trophy ("Matriarch's Abyssal Lure"):
    Curved mossy-slate angler stalk holding a caged glowing cyan lantern!
    """
    # Palette legend for pixel-perfect Jappa composition
    P = {
        ".": (0, 0, 0, 0),
        "O": hex_rgba("#152022"),  # Deep outline
        "D": hex_rgba("#2B3D3D"),  # Dark slate stalk
        "S": hex_rgba("#435A56"),  # Mid slate stalk
        "L": hex_rgba("#637D74"),  # Lit stalk highlight
        "m": hex_rgba("#4B692A"),  # Moss dark
        "M": hex_rgba("#76993F"),  # Moss highlight
        "I": hex_rgba("#283136"),  # Iron lantern cage dark
        "i": hex_rgba("#4D5B61"),  # Iron lantern cage highlight
        "c": hex_rgba("#1585A3"),  # Cyan deep glow
        "C": hex_rgba("#30D4E8"),  # Cyan mid glow
        "B": hex_rgba("#8CF9FF"),  # Cyan bright glow
        "W": hex_rgba("#F0FFFF"),  # Pure specular core
        "g": hex_rgba("#30D4E8", 95),  # Subtle outer cyan halo pixel
    }
    grid = [
        ".....OOOO.......",
        "...OOMLLDO......",
        "..OmSLDmmSO.....",
        ".OSSO...OSSO....",
        ".ODO.....OIIO...",
        ".OO.....OIiIiO..",
        ".......OIIiIIIO.",
        ".......OIcBBcIO.",
        ".......OICWWCIO.",
        ".......OIBWWBIO.",
        ".......OICBBCIO.",
        ".......OIcCCcIO.",
        ".......OIIiIIIO.",
        "........OIiIiO..",
        ".........OOOO...",
        "................",
    ]
    assert len(grid) == 16 and all(len(row) == 16 for row in grid)
    img = Canvas(16, 16, (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.set(x, y, P[ch])
    img.save_png(ITEM_DIR / "matriarch_lantern_trophy.png")
    print(f"[OK] Wrote {ITEM_DIR / 'matriarch_lantern_trophy.png'}")


def build_spawn_egg_sprite() -> None:
    """
    16x16 crisp Mojang Jappa spawn egg for dread_catfish_matriarch_spawn_egg:
    Mossy slate-green base, olive moss spots, and bright cyan angler-lure flecks!
    """
    P = {
        ".": (0, 0, 0, 0),
        "O": hex_rgba("#182324"),  # Dark slate outline
        "d": hex_rgba("#2B3C3C"),  # Shaded base
        "b": hex_rgba("#3E5453"),  # Mid slate-green base
        "l": hex_rgba("#58736E"),  # Lit upper base
        "m": hex_rgba("#4C6A2B"),  # Moss patch
        "M": hex_rgba("#769840"),  # Lit moss patch
        "c": hex_rgba("#20B8CE"),  # Cyan fleck edge
        "C": hex_rgba("#7CF7FF"),  # Bright cyan lantern fleck
        "W": hex_rgba("#E8FFFF"),  # Specular cyan dot
    }
    grid = [
        "......OOOO......",
        ".....OlllbO.....",
        "....OlMMlbbO....",
        "...OlMMlbbbdO...",
        "...OlmllccbdO...",
        "..OllbbCWCbbdO..",
        "..OlbmmbcbbddO..",
        "..ObmmbbbbdddO..",
        "..ObmbbmmbdddO..",
        "..ObbbmMMbdddO..",
        "..ObccbmbbdddO..",
        "..OdCWCbbbdddO..",
        "...OdcbbbbddO...",
        "...OddbbddddO...",
        "....OddddddO....",
        ".....OOOOOO.....",
    ]
    assert len(grid) == 16 and all(len(row) == 16 for row in grid)
    img = Canvas(16, 16, (0, 0, 0, 0))
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            img.set(x, y, P[ch])
    img.save_png(ITEM_DIR / "dread_catfish_matriarch_spawn_egg.png")
    print(f"[OK] Wrote {ITEM_DIR / 'dread_catfish_matriarch_spawn_egg.png'}")


if __name__ == "__main__":
    build_entity_textures()
    build_brine_orb_texture()
    build_trophy_sprite()
    build_spawn_egg_sprite()
    print("[DONE] All Dread Catfish Matriarch textures built cleanly.")
