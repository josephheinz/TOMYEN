#!/usr/bin/env python3
"""Generates all textures, item sprites, and 3D model verification previews for
Tier 3 Boss: The Crimson Sovereign (tomyen:crimson_sovereign).

Outputs (under src/main/resources/assets/tomyen/textures/):
  - entity/crimson_sovereign/crimson_sovereign.png       (128x128 Mojang Jappa boss atlas)
  - entity/crimson_sovereign/crimson_sovereign_eyes.png  (128x128 emissive glow mask)
  - entity/crimson_sovereign/blood_sigil.png             (32x32 rotating crimson rune projectile)
  - entity/crimson_sovereign/crimson_bat.png             (64x64 vampire bat summon atlas)
  - entity/crimson_sovereign/crimson_bat_eyes.png        (64x64 vampire bat glowing eyes)
  - item/sovereign_crown_trophy.png                      (16x16 Sovereign's Blood Crown)
  - item/crimson_sovereign_spawn_egg.png                 (16x16 Spawn Egg)

Zero external dependencies (pure Python stdlib PNG encoder + 3D software rasterizer for preview).
Verifies strictly zero UV overlaps across all boxes in CrimsonSovereignModel!
"""

import math
import os
import struct
import sys
import zlib

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
TEX_ROOT = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures")


# ---------------------------------------------------------------------------
# Pure stdlib PNG canvas (RGBA)
# ---------------------------------------------------------------------------
class Canvas:
    def __init__(self, w, h, bg=(0, 0, 0, 0)):
        self.w = w
        self.h = h
        self.px = [bg] * (w * h)

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return (0, 0, 0, 0)

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = c

    def blend(self, x, y, c):
        if not (0 <= x < self.w and 0 <= y < self.h):
            return
        sr, sg, sb, sa = c
        if sa == 0:
            return
        if sa == 255:
            self.px[y * self.w + x] = c
            return
        dr, dg, db, da = self.px[y * self.w + x]
        a = sa / 255.0
        inv = 1.0 - a
        oa = sa + int(da * inv)
        if oa == 0:
            return
        r = int((sr * a + dr * (da / 255.0) * inv) / (oa / 255.0))
        g = int((sg * a + dg * (da / 255.0) * inv) / (oa / 255.0))
        b = int((sb * a + db * (da / 255.0) * inv) / (oa / 255.0))
        self.px[y * self.w + x] = (min(255, r), min(255, g), min(255, b), min(255, oa))

    def fill(self, x, y, w, h, c):
        for yy in range(y, y + h):
            for xx in range(x, x + w):
                self.set(xx, yy, c)

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        raw = b"".join(
            b"\x00" + b"".join(struct.pack("BBBB", *self.px[y * self.w + x]) for x in range(self.w))
            for y in range(self.h)
        )

        def chunk(tag, data):
            return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

        with open(path, "wb") as f:
            f.write(
                b"\x89PNG\r\n\x1a\n"
                + chunk(b"IHDR", struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9))
                + chunk(b"IEND", b"")
            )


# ---------------------------------------------------------------------------
# Color helpers & Mojang Jappa Palette (matched directly to Panel 2 concept art)
# ---------------------------------------------------------------------------
def hex_c(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def lerp_c(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(4))


def shade(c, factor):
    return (
        max(0, min(255, int(c[0] * factor))),
        max(0, min(255, int(c[1] * factor))),
        max(0, min(255, int(c[2] * factor))),
        c[3],
    )


def hhash(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFF) / 255.0


# Palette ramps (cool-grey vampire skin, antique bone-gold crown, royal charcoal-plum robes, deep blood crimson, glowing ruby)
SKIN = [hex_c(0x636773), hex_c(0x828694), hex_c(0xA4A8B5), hex_c(0xC2C6D2), hex_c(0xDADEE8)]
HAIR = [hex_c(0x282730), hex_c(0x3D3B47), hex_c(0x545160)]
GOLD = [hex_c(0x5C421C), hex_c(0x8C682A), hex_c(0xBA9440), hex_c(0xDFBD65), hex_c(0xF6DE8D)]
CHAR = [hex_c(0x141118), hex_c(0x1E1924), hex_c(0x2A2332), hex_c(0x3A3042), hex_c(0x4C3F54)]
CRIM = [hex_c(0x380912), hex_c(0x58101E), hex_c(0x7C1626), hex_c(0xA82032), hex_c(0xD43242)]
GLOW_RED = [hex_c(0xA81424), hex_c(0xE82438), hex_c(0xFF4252), hex_c(0xFF9EA8)]
WING_BONE = [hex_c(0x1A131C), hex_c(0x2C202E), hex_c(0x423144), hex_c(0x5A445C)]
WING_MEM = [hex_c(0x24141D), hex_c(0x361C28), hex_c(0x4B2533), hex_c(0x612F3F)]
CLEAR = (0, 0, 0, 0)


# ---------------------------------------------------------------------------
# Box UV layout (must match CrimsonSovereignModel.java 1:1!)
# Standard MC Cube UV:
#   top(-Y)    : (u + d,           v,     w, d)
#   bottom(+Y) : (u + d + w,       v,     w, d)
#   west(-X)   : (u,               v + d, d, h)   [model right / viewer right]
#   north(-Z)  : (u + d,           v + d, w, h)   [FRONT: x=0 is +X (viewer left), x=w-1 is -X (viewer right)]
#   east(+X)   : (u + d + w,       v + d, d, h)   [model left / viewer left]
#   south(+Z)  : (u + d + w + d,   v + d, w, h)   [BACK]
# ---------------------------------------------------------------------------
BOX_UV = {
    # Head & Crown (row 0..27)
    "skull":         (0,   0,  8,  8, 8),   # 32x16 -> (0..32, 0..16)
    "crown_band":    (34,  0,  9,  2, 9),   # 36x11 -> (34..70, 0..11)
    "crown_ruby":    (72,  0,  2,  2, 1),   # 6x3   -> (72..78, 0..3)
    "crown_spire_c": (80,  0,  2,  3, 1),   # 6x4   -> (80..86, 0..4)
    "crown_spire_f": (88,  0,  2,  2, 2),   # 8x4   -> (88..96, 0..4)
    "crown_spire_m": (98,  0,  1,  2, 2),   # 6x4   -> (98..104, 0..4)
    "crown_spire_b": (106, 0,  2,  2, 2),   # 8x4   -> (106..114, 0..4)
    "crown_spire_bc":(116, 0,  2,  2, 1),   # 6x3   -> (116..122, 0..3)

    # Torso, Collar, Mantle Yoke, Brooch (row 16..42)
    "torso":         (0,  18,  9, 10, 5),   # 28x15 -> (0..28, 18..33)
    "mantle_yoke":   (30, 18, 12,  3, 6),   # 36x9  -> (30..66, 18..27)
    "brooch":        (72,  6,  2,  2, 1),   # 6x3   -> (72..78, 6..9)
    "collar_back":   (70, 18, 11,  6, 1),   # 24x7  -> (70..94, 18..25)
    "collar_r":      (96, 18,  1,  5, 5),   # 12x10 -> (96..108, 18..28)
    "collar_l":      (110,18,  1,  5, 5),   # 12x10 -> (110..122, 18..28)

    # Lower Robes, Cape, Boots (row 35..78)
    "robe_inner":    (0,  36,  8, 11, 4),   # 24x15 -> (0..24, 36..51)
    "robe_r":        (26, 36,  4, 12, 5),   # 18x17 -> (26..44, 36..53)
    "robe_l":        (46, 36,  4, 12, 5),   # 18x17 -> (46..64, 36..53)
    "cape":          (66, 36, 11, 21, 1),   # 24x22 -> (66..90, 36..58)
    "boot":          (92, 36,  3,  3, 3),   # 12x6  -> (92..104, 36..42)

    # Arms (row 56..86)
    "pauldron":      (0,  56,  5,  4, 6),   # 22x10 -> (0..22, 56..66)
    "sleeve":        (24, 56,  4,  9, 4),   # 16x13 -> (24..40, 56..69)
    "hand":          (42, 56,  3,  3, 3),   # 12x6  -> (42..54, 56..62)

    # Wings (row 74..120)
    "wing_arm_in":   (0,  74, 10,  2, 2),   # 24x4  -> (0..24, 74..78)
    "wing_thumb":    (26, 74,  2,  2, 1),   # 6x3   -> (26..32, 74..77)
    "wing_arm_out":  (34, 74, 10,  2, 1),   # 22x3  -> (34..56, 74..77)
    "wing_mem_in":   (0,  82, 10, 11, 1),   # 22x12 -> (0..22, 82..94)
    "wing_mem_out_r":(26, 82, 10, 12, 1),   # 22x13 -> (26..48, 82..95)
    "wing_mem_out_l":(52, 82, 10, 12, 1),   # 22x13 -> (52..74, 82..95)
}


def verify_no_uv_overlap(box_uv, tex_w, tex_h):
    grid = {}
    for name, (u, v, w, h, d) in box_uv.items():
        rw = 2 * (w + d)
        rh = d + h
        assert 0 <= u and u + rw <= tex_w, f"{name} exceeds tex_w ({u}+{rw} > {tex_w})"
        assert 0 <= v and v + rh <= tex_h, f"{name} exceeds tex_h ({v}+{rh} > {tex_h})"
        for yy in range(v, v + rh):
            for xx in range(u, u + rw):
                if (xx, yy) in grid:
                    raise AssertionError(f"UV overlap at ({xx},{yy}) between {grid[(xx, yy)]} and {name}")
                grid[(xx, yy)] = name


def face_rects(box):
    u, v, w, h, d = box
    return {
        "top":    (u + d, v, w, d),
        "bottom": (u + d + w, v, w, d),
        "west":   (u, v + d, d, h),
        "north":  (u + d, v + d, w, h),
        "east":   (u + d + w, v + d, d, h),
        "south":  (u + d + w + d, v + d, w, h),
    }


def fill_box_shaded(canvas, box, ramp, seed=1, outline_dark=True):
    """Paints all 6 faces of a box with subtle Jappa top-lit gradient and crisp bevels."""
    rects = face_rects(box)
    face_bias = {"top": 0.85, "north": 0.65, "east": 0.50, "west": 0.45, "south": 0.35, "bottom": 0.15}
    for fname, (rx, ry, rw, rh) in rects.items():
        bias = face_bias[fname]
        for y in range(rh):
            for x in range(rw):
                vy = 1.0 - (y / max(1, rh - 1)) if rh > 1 else 0.5
                t = bias * 0.65 + vy * 0.25 + (hhash(x, y, seed + len(fname)) - 0.5) * 0.12
                if outline_dark and (x == 0 or x == rw - 1 or y == rh - 1) and rw >= 3 and rh >= 3:
                    t -= 0.18
                idx = max(0, min(len(ramp) - 1, int(round(t * (len(ramp) - 1)))))
                canvas.set(rx + x, ry + y, ramp[idx])


def build_sovereign_textures():
    verify_no_uv_overlap(BOX_UV, 128, 128)
    tex = Canvas(128, 128, CLEAR)
    glow = Canvas(128, 128, CLEAR)

    # 1. SKULL (8x8x8) — pale vampire face, dark brows, glowing crimson eyes, solemn mouth
    skull = BOX_UV["skull"]
    fill_box_shaded(tex, skull, SKIN, seed=10, outline_dark=False)
    sr = face_rects(skull)
    # Dark swept hairline on top, back, and upper sides
    tx, ty, tw, th = sr["top"]
    tex.fill(tx, ty, tw, th, HAIR[1])
    for y in range(th):
        for x in range(tw):
            tex.set(tx + x, ty + y, HAIR[2] if (x + y) % 3 == 0 else HAIR[1])
    sx, sy, sw, sh = sr["south"]
    for y in range(sh):
        for x in range(sw):
            tex.set(sx + x, sy + y, HAIR[0] if y >= 6 else (HAIR[2] if x in (2, 5) and y < 5 else HAIR[1]))
    for side in ("east", "west"):
        ex, ey, ew, eh = sr[side]
        for y in range(eh):
            for x in range(ew):
                # Hair sweeps down over back of head and slightly over temple
                back_edge = x if side == "west" else (ew - 1 - x)
                if y < 2 or back_edge < 3 or (back_edge == 3 and y < 5):
                    tex.set(ex + x, ey + y, HAIR[0] if y == 0 else HAIR[1])
                elif y == 4 and back_edge == 4:
                    # Subtle ear shade
                    tex.set(ex + x, ey + y, SKIN[1])
                elif y == 7:
                    tex.set(ex + x, ey + y, SKIN[1])

    # Front face (north: 8x8)
    nx, ny, nw, nh = sr["north"]
    for y in range(nh):
        for x in range(nw):
            # Subtle cheekbones and forehead highlight
            if y in (0, 1):
                c = SKIN[4] if 2 <= x <= 5 else SKIN[3]
            elif y in (5, 6):
                c = SKIN[2] if x in (0, 7) else SKIN[3]
            elif y == 7:
                c = SKIN[1] if x in (0, 1, 6, 7) else SKIN[2]
            else:
                c = SKIN[3] if 1 <= x <= 6 else SKIN[2]
            tex.set(nx + x, ny + y, c)
    # Widow's peak hairline at very top
    tex.set(nx + 0, ny + 0, HAIR[1]); tex.set(nx + 7, ny + 0, HAIR[1])
    tex.set(nx + 3, ny + 0, HAIR[0]); tex.set(nx + 4, ny + 0, HAIR[0])
    # Stern angled dark eyebrows (y=2)
    for x in (1, 2, 5, 6):
        tex.set(nx + x, ny + 2, HAIR[0])
    tex.set(nx + 3, ny + 3, SKIN[1]); tex.set(nx + 4, ny + 3, SKIN[1])  # brow furrow shadow
    # Dark eye sockets (y=3,4) with intense glowing crimson eyes (y=3)
    tex.set(nx + 1, ny + 3, GLOW_RED[1]); tex.set(nx + 2, ny + 3, GLOW_RED[3])
    tex.set(nx + 5, ny + 3, GLOW_RED[3]); tex.set(nx + 6, ny + 3, GLOW_RED[1])
    # Emissive eyes!
    glow.set(nx + 1, ny + 3, GLOW_RED[1]); glow.set(nx + 2, ny + 3, GLOW_RED[3])
    glow.set(nx + 5, ny + 3, GLOW_RED[3]); glow.set(nx + 6, ny + 3, GLOW_RED[1])
    # Under-eye gaunt vampire shadow
    tex.set(nx + 1, ny + 4, SKIN[0]); tex.set(nx + 2, ny + 4, SKIN[1])
    tex.set(nx + 5, ny + 4, SKIN[1]); tex.set(nx + 6, ny + 4, SKIN[0])
    # Nose bridge highlight
    tex.set(nx + 3, ny + 4, SKIN[4]); tex.set(nx + 4, ny + 4, SKIN[3])
    tex.set(nx + 3, ny + 5, SKIN[2]); tex.set(nx + 4, ny + 5, SKIN[2])
    # Stern pale mouth with subtle fangs
    for x in (2, 3, 4, 5):
        tex.set(nx + x, ny + 6, SKIN[0])
    tex.set(nx + 2, ny + 6, SKIN[4])  # tiny fang glint left
    tex.set(nx + 5, ny + 6, SKIN[4])  # tiny fang glint right

    # 2. GILDED SPIKED CROWN & RUBY
    for k in ("crown_band", "crown_spire_c", "crown_spire_f", "crown_spire_m", "crown_spire_b", "crown_spire_bc"):
        fill_box_shaded(tex, BOX_UV[k], GOLD, seed=20 + len(k), outline_dark=False)
    # Add ornate dark gold filigree rivets to crown band
    cb = face_rects(BOX_UV["crown_band"])
    for fn in ("north", "south", "east", "west"):
        fx, fy, fw, fh = cb[fn]
        for x in range(fw):
            tex.set(fx + x, fy + 0, GOLD[4] if x % 2 == 0 else GOLD[3])
            tex.set(fx + x, fy + 1, GOLD[1] if x % 2 == 0 else GOLD[2])
    # Make crown spires gleam bright gold at tips
    for k in ("crown_spire_c", "crown_spire_f", "crown_spire_m", "crown_spire_b", "crown_spire_bc"):
        rr = face_rects(BOX_UV[k])
        tx, ty, tw, th = rr["top"]
        tex.fill(tx, ty, tw, th, GOLD[4])
        for fn in ("north", "south", "east", "west"):
            fx, fy, fw, fh = rr[fn]
            for x in range(fw):
                tex.set(fx + x, fy + 0, GOLD[4])
                tex.set(fx + x, fy + fh - 1, GOLD[1])
    # Glowing crimson crown ruby (2x2x1)
    fill_box_shaded(tex, BOX_UV["crown_ruby"], GLOW_RED, seed=31, outline_dark=False)
    cr = face_rects(BOX_UV["crown_ruby"])
    rx, ry, rw, rh = cr["north"]
    tex.set(rx, ry, GLOW_RED[3]); tex.set(rx + 1, ry, GLOW_RED[2])
    tex.set(rx, ry + 1, GLOW_RED[1]); tex.set(rx + 1, ry + 1, GLOW_RED[0])
    glow.set(rx, ry, GLOW_RED[3]); glow.set(rx + 1, ry, GLOW_RED[2])
    glow.set(rx, ry + 1, GLOW_RED[1]); glow.set(rx + 1, ry + 1, GLOW_RED[1])

    # 3. TORSO (9x10x5) — royal crimson vest, pale cravat V at top, charcoal lapels, gold belt clasp!
    fill_box_shaded(tex, BOX_UV["torso"], CHAR, seed=40)
    tr = face_rects(BOX_UV["torso"])
    tx, ty, tw, th = tr["north"]
    for y in range(th):
        for x in range(tw):
            if 2 <= x <= 6:
                # Deep crimson doublet center
                if y == 0 and 3 <= x <= 5:
                    c = SKIN[4] if x == 4 else SKIN[3]  # pale aristocratic cravat
                elif y == 1 and x == 4:
                    c = SKIN[3]
                else:
                    c = CRIM[3] if x == 4 else (CRIM[2] if x in (3, 5) else CRIM[1])
                    if y in (3, 5) and x == 4:
                        c = CRIM[4]
            else:
                # Charcoal royal coat sides with thin crimson lapel
                c = CRIM[2] if x in (1, 7) and y < 7 else CHAR[2 if x in (0, 8) else 1]
            tex.set(tx + x, ty + y, c)
    # Waist belt (y=7,8) with bright gold rectangular buckle (x=3..5, y=7..8)
    for x in range(tw):
        tex.set(tx + x, ty + 7, CHAR[0])
        tex.set(tx + x, ty + 8, CHAR[1])
    for y in (7, 8):
        for x in (3, 4, 5):
            tex.set(tx + x, ty + y, GOLD[4] if (y == 7 and x == 4) else (GOLD[1] if (y == 8 and x == 4) else GOLD[3]))
    # Belt continues around sides & back
    for fn in ("east", "west", "south"):
        fx, fy, fw, fh = tr[fn]
        for x in range(fw):
            tex.set(fx + x, fy + 7, CHAR[0])
            tex.set(fx + x, fy + 8, GOLD[2] if x % 2 == 0 else CHAR[1])

    # 4. MANTLE YOKE (12x3x6) & CHEST BROOCH (2x2x1)
    fill_box_shaded(tex, BOX_UV["mantle_yoke"], CHAR, seed=50)
    mr = face_rects(BOX_UV["mantle_yoke"])
    for fn in ("north", "east", "west", "south"):
        fx, fy, fw, fh = mr[fn]
        for x in range(fw):
            # Bottom gold royal trim!
            tex.set(fx + x, fy + fh - 1, GOLD[4] if x % 3 == 1 else GOLD[3])
            tex.set(fx + x, fy + fh - 2, CRIM[2] if fn == "north" and 3 <= x <= 8 else CHAR[2])
    # Two gold shoulder clasps on front of yoke
    fx, fy, fw, fh = mr["north"]
    for cx in (3, 8):
        tex.set(fx + cx, fy + 0, GOLD[4])
        tex.set(fx + cx, fy + 1, GOLD[3])
    # Crimson & gold chest brooch
    fill_box_shaded(tex, BOX_UV["brooch"], GOLD, seed=55, outline_dark=False)
    br = face_rects(BOX_UV["brooch"])
    bx, by, bw, bh = br["north"]
    tex.set(bx, by, GLOW_RED[2]); tex.set(bx + 1, by, GLOW_RED[1])
    tex.set(bx, by + 1, GOLD[3]); tex.set(bx + 1, by + 1, GOLD[4])
    glow.set(bx, by, GLOW_RED[2]); glow.set(bx + 1, by, GLOW_RED[1])

    # 5. HIGH ROYAL COLLAR (charcoal exterior, deep crimson silk interior, gold rim)
    for k in ("collar_back", "collar_r", "collar_l"):
        fill_box_shaded(tex, BOX_UV[k], CHAR, seed=60 + len(k))
    # Inside of collar_back is north (-Z) facing the head!
    cbr = face_rects(BOX_UV["collar_back"])
    cx, cy, cw, ch = cbr["north"]
    for y in range(ch):
        for x in range(cw):
            tex.set(cx + x, cy + y, GOLD[3] if y == 0 else (CRIM[3] if y < 3 else CRIM[2]))
    # Top edge of collar_back has crimson-gold piping
    tx, ty, tw, th = cbr["top"]
    tex.fill(tx, ty, tw, th, CRIM[3])
    # Inner face of collar_r (+X = east) and collar_l (-X = west)
    for k, inner_face in (("collar_r", "east"), ("collar_l", "west")):
        rr = face_rects(BOX_UV[k])
        ix, iy, iw, ih = rr[inner_face]
        for y in range(ih):
            for x in range(iw):
                tex.set(ix + x, iy + y, GOLD[3] if y == 0 else CRIM[3 if y < 3 else 2])

    # 6. LOWER ROBES & RAGGED BLOODY-EDGED HEM (with glowing blood-sigil accents!)
    fill_box_shaded(tex, BOX_UV["robe_inner"], CRIM, seed=70)
    rir = face_rects(BOX_UV["robe_inner"])
    ix, iy, iw, ih = rir["north"]
    for y in range(ih):
        for x in range(iw):
            fold = CRIM[3] if x in (2, 5) else (CRIM[1] if x in (0, 3, 4, 7) else CRIM[2])
            if y >= ih - 2:
                fold = CRIM[0] if (x + y) % 2 == 0 else CHAR[1]
            tex.set(ix + x, iy + y, fold)
    # Ragged cutout notches on very bottom row of inner robe
    for fn in ("north", "south"):
        fx, fy, fw, fh = rir[fn]
        for x in (1, 4, 6):
            tex.set(fx + x, fy + fh - 1, CLEAR)

    # Outer royal coat panels (robe_r, robe_l): dark charcoal with crimson inner border & glowing crimson flame hem
    for k, inner_x_north in (("robe_r", 0), ("robe_l", 3)):
        fill_box_shaded(tex, BOX_UV[k], CHAR, seed=75 + inner_x_north)
        rr = face_rects(BOX_UV[k])
        for fn in ("north", "south", "east", "west"):
            fx, fy, fw, fh = rr[fn]
            for y in range(fh):
                for x in range(fw):
                    # Crimson vertical border along the inner front split
                    if fn == "north" and x == inner_x_north:
                        tex.set(fx + x, fy + y, CRIM[3] if y < fh - 2 else GLOW_RED[1])
                        if y >= fh - 3:
                            glow.set(fx + x, fy + y, GLOW_RED[1])
                    # Glowing jagged crimson blood-sigil flames near bottom hem!
                    elif y == fh - 2 and (x + (1 if fn == "east" else 0)) % 2 == 0:
                        tex.set(fx + x, fy + y, CRIM[4])
                        glow.set(fx + x, fy + y, GLOW_RED[1])
                    elif y == fh - 3 and x == fw // 2:
                        tex.set(fx + x, fy + y, CRIM[3])
                        glow.set(fx + x, fy + y, GLOW_RED[0])
                    elif y == fh - 1:
                        # Ragged tattered teeth along bottom edge
                        if (x + (0 if k == "robe_r" else 1)) % 2 == 0:
                            tex.set(fx + x, fy + y, CRIM[3])
                        else:
                            tex.set(fx + x, fy + y, CLEAR)

    # Trailing royal back cape (11x21x1): tattered crimson-lined charcoal cape
    fill_box_shaded(tex, BOX_UV["cape"], CHAR, seed=82)
    cpr = face_rects(BOX_UV["cape"])
    # Back of cape (south)
    sx, sy, sw, sh = cpr["south"]
    for y in range(sh):
        for x in range(sw):
            if x in (0, sw - 1):
                c = CRIM[2] if y < sh - 3 else CRIM[4]
            elif y == 0:
                c = GOLD[3]
            elif y >= sh - 4 and ((x in (2, 5, 8) and y >= sh - 3) or y == sh - 2):
                c = CRIM[3]
                if y == sh - 3 and x in (2, 5, 8):
                    glow.set(sx + x, sy + y, GLOW_RED[1])
            else:
                c = CHAR[2] if (x in (3, 7)) else CHAR[1]
            tex.set(sx + x, sy + y, c)
    # Inner face of cape (north): deep crimson silk!
    nx, ny, nw, nh = cpr["north"]
    for y in range(nh):
        for x in range(nw):
            tex.set(nx + x, ny + y, CRIM[2 if (x % 3 == 0) else 1])
    # Tattered jagged bottom notches on cape (both north & south!)
    for fn in ("north", "south"):
        fx, fy, fw, fh = cpr[fn]
        for x in (1, 4, 6, 9):
            tex.set(fx + x, fy + fh - 1, CLEAR)
        for x in (4, 9):
            tex.set(fx + x, fy + fh - 2, CLEAR)

    # Boots (3x3x3)
    fill_box_shaded(tex, BOX_UV["boot"], CHAR, seed=88)
    br = face_rects(BOX_UV["boot"])
    bx, by, bw, bh = br["north"]
    tex.set(bx + 1, by, CRIM[2])

    # 7. ARMS: Pauldron (5x4x6) with bright gold rim, charcoal/crimson sleeve (4x9x4), pale clawed hand (3x3x3)
    fill_box_shaded(tex, BOX_UV["pauldron"], CHAR, seed=90)
    pr = face_rects(BOX_UV["pauldron"])
    for fn in ("north", "south", "east", "west"):
        fx, fy, fw, fh = pr[fn]
        for x in range(fw):
            tex.set(fx + x, fy + fh - 1, GOLD[4] if x % 2 == 0 else GOLD[3])
            tex.set(fx + x, fy + 0, CHAR[3])

    fill_box_shaded(tex, BOX_UV["sleeve"], CHAR, seed=94)
    slr = face_rects(BOX_UV["sleeve"])
    for fn in ("north", "south", "east", "west"):
        fx, fy, fw, fh = slr[fn]
        for x in range(fw):
            # Crimson flame cuff at bottom of sleeve (just like Panel 2!)
            tex.set(fx + x, fy + fh - 1, CRIM[4] if x % 2 == 0 else CRIM[3])
            tex.set(fx + x, fy + fh - 2, CRIM[2] if x in (1, 2) else CHAR[1])
            if x in (1, 2):
                glow.set(fx + x, fy + fh - 1, GLOW_RED[1])

    fill_box_shaded(tex, BOX_UV["hand"], SKIN, seed=98, outline_dark=False)
    hr = face_rects(BOX_UV["hand"])
    for fn in ("north", "south", "east", "west"):
        fx, fy, fw, fh = hr[fn]
        # Pale fingers with subtle dark claw tips on bottom row
        for x in range(fw):
            tex.set(fx + x, fy + fh - 1, SKIN[0] if x != 1 else SKIN[1])

    # 8. WIDE FLARING BAT WINGS (leathery charcoal-plum-crimson with sculpted bone ribs & scalloped alpha cutout!)
    for k in ("wing_arm_in", "wing_arm_out"):
        fill_box_shaded(tex, BOX_UV[k], WING_BONE, seed=105 + len(k), outline_dark=False)
    fill_box_shaded(tex, BOX_UV["wing_thumb"], SKIN, seed=108, outline_dark=False)  # pale bone thumb-claw

    # Inner wing membrane (10x11x1): alpha-cutout scalloped arches along bottom!
    fill_box_shaded(tex, BOX_UV["wing_mem_in"], WING_MEM, seed=112, outline_dark=False)
    wmi = face_rects(BOX_UV["wing_mem_in"])
    for fn in ("north", "south"):
        fx, fy, fw, fh = wmi[fn]
        for y in range(fh):
            for x in range(fw):
                # Mirror x on south face so front/back cutout matches perfectly!
                mx = x if fn == "north" else (fw - 1 - x)
                # Two scalloped bat arches: tips at mx=0, 5, 9; hollowed curves between
                arch = min(abs(mx - 0), abs(mx - 5), abs(mx - 9))
                max_y = fh - 1 - int(arch * 1.15)
                if y > max_y:
                    tex.set(fx + x, fy + y, CLEAR)
                elif mx in (0, 5, 9) or y == 0:
                    # Darker leathery bone rib veins
                    tex.set(fx + x, fy + y, WING_BONE[2 if y < fh // 2 else 1])
                elif y == max_y:
                    # Crisp darker scalloped edge
                    tex.set(fx + x, fy + y, WING_BONE[0])
                else:
                    # Warm maroon-charcoal translucent leather highlight near center of panels
                    t = 1.0 - (y / max(1, max_y))
                    tex.set(fx + x, fy + y, WING_MEM[3 if t > 0.65 else (2 if t > 0.35 else 1)])
    # Clear bottom/side caps of thin membrane so cutout looks super crisp
    for fn in ("bottom", "east", "west"):
        fx, fy, fw, fh = wmi[fn]
        tex.fill(fx, fy, fw, fh, CLEAR)

    # Outer wing membranes (10x12x1): mirrored left/right so both sweep symmetrically to pointed bat wingtips!
    for key, flip in (("wing_mem_out_r", False), ("wing_mem_out_l", True)):
        fill_box_shaded(tex, BOX_UV[key], WING_MEM, seed=118, outline_dark=False)
        wmo = face_rects(BOX_UV[key])
        for fn in ("north", "south"):
            fx, fy, fw, fh = wmo[fn]
            for y in range(fh):
                for x in range(fw):
                    # On right wing north face: x=0 is +X (inner joint), x=fw-1 is -X (outer tip)
                    # On left wing north face: x=fw-1 is inner joint, x=0 is outer tip -> mirror!
                    mx = x if fn == "north" else (fw - 1 - x)
                    if flip:
                        mx = fw - 1 - mx
                    if mx == 9 and y >= 2:
                        tex.set(fx + x, fy + y, CLEAR)
                        continue
                    arch = min(abs(mx - 0), abs(mx - 4), abs(mx - 8))
                    slope = int(mx * 0.25)
                    max_y = fh - 1 - slope - int(arch * 1.1)
                    if y > max_y:
                        tex.set(fx + x, fy + y, CLEAR)
                    elif mx in (0, 4, 8) or y == 0 or abs(y - mx) <= 0:
                        tex.set(fx + x, fy + y, WING_BONE[2 if y < 6 else 1])
                    elif y == max_y:
                        tex.set(fx + x, fy + y, WING_BONE[0])
                    else:
                        t = 1.0 - (y / max(1, max_y))
                        tex.set(fx + x, fy + y, WING_MEM[3 if t > 0.6 else (2 if t > 0.3 else 1)])
        for fn in ("bottom", "east", "west"):
            fx, fy, fw, fh = wmo[fn]
            tex.fill(fx, fy, fw, fh, CLEAR)

    tex.save(os.path.join(TEX_ROOT, "entity", "crimson_sovereign", "crimson_sovereign.png"))
    glow.save(os.path.join(TEX_ROOT, "entity", "crimson_sovereign", "crimson_sovereign_eyes.png"))
    return tex, glow


# ---------------------------------------------------------------------------
# 2. Blood Sigil Projectile texture (32x32 glowing crimson rotating rune!)
# ---------------------------------------------------------------------------
def build_blood_sigil_texture():
    c = Canvas(32, 32, CLEAR)
    cx, cy = 15.5, 15.5
    for y in range(32):
        for x in range(32):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            ang = math.atan2(dy, dx)
            # Outer arcane circle ring (r ~ 11..13) with 4 cardinal spikes
            spike = 1.8 * max(0.0, math.cos(ang * 4.0)) ** 3
            if 10.6 <= r <= 13.0 + spike:
                alpha = 255 if 11.2 <= r <= 12.6 + spike * 0.7 else 160
                col = GLOW_RED[2] if abs(r - 11.8) < 0.7 else GLOW_RED[0]
                c.set(x, y, (col[0], col[1], col[2], alpha))
            # Inner rotated diamond / rune cross (|dx| + |dy| ~ 7..9)
            manh = abs(dx) + abs(dy)
            if 7.0 <= manh <= 9.0:
                c.set(x, y, GLOW_RED[2])
            # Rune spokes along 45-deg diagonals
            if 3.0 <= r <= 11.0 and abs(abs(dx) - abs(dy)) <= 0.8:
                c.set(x, y, GLOW_RED[1])
            # Blazing crimson-white core
            if r <= 4.2:
                col = GLOW_RED[3] if r <= 2.1 else GLOW_RED[2]
                c.set(x, y, col)
            elif r <= 6.0 and c.get(x, y)[3] == 0:
                # Soft crimson aura halo
                a = int(120 * (1.0 - (r - 4.2) / 1.8))
                c.set(x, y, (232, 36, 56, max(0, a)))
    c.save(os.path.join(TEX_ROOT, "entity", "crimson_sovereign", "blood_sigil.png"))
    return c


# ---------------------------------------------------------------------------
# 3. Crimson Bat summon textures (64x64 + glowing eyes)
# ---------------------------------------------------------------------------
BAT_UV = {
    "body":  (0,  0, 4, 5, 4),   # 16x9
    "head":  (18, 0, 4, 4, 4),   # 16x8
    "ear":   (36, 0, 1, 2, 1),   # 4x3
    "wing":  (0, 12, 8, 5, 1),   # 18x6
}


def build_crimson_bat_textures():
    verify_no_uv_overlap(BAT_UV, 64, 64)
    tex = Canvas(64, 64, CLEAR)
    glow = Canvas(64, 64, CLEAR)

    fill_box_shaded(tex, BAT_UV["body"], CHAR, seed=201)
    fill_box_shaded(tex, BAT_UV["head"], CHAR, seed=202)
    fill_box_shaded(tex, BAT_UV["ear"], WING_BONE, seed=203, outline_dark=False)
    # Glowing crimson eyes on bat head front!
    hr = face_rects(BAT_UV["head"])
    nx, ny, nw, nh = hr["north"]
    tex.set(nx + 0, ny + 1, GLOW_RED[2]); tex.set(nx + 3, ny + 1, GLOW_RED[2])
    glow.set(nx + 0, ny + 1, GLOW_RED[3]); glow.set(nx + 3, ny + 1, GLOW_RED[3])
    # Tiny crimson fangs
    tex.set(nx + 1, ny + 3, SKIN[4]); tex.set(nx + 2, ny + 3, SKIN[4])

    # Scalloped crimson-charcoal bat wings
    fill_box_shaded(tex, BAT_UV["wing"], WING_MEM, seed=205, outline_dark=False)
    wr = face_rects(BAT_UV["wing"])
    for fn in ("north", "south"):
        fx, fy, fw, fh = wr[fn]
        for y in range(fh):
            for x in range(fw):
                mx = x if fn == "north" else (fw - 1 - x)
                if y == fh - 1 and mx in (1, 2, 5, 6):
                    tex.set(fx + x, fy + y, CLEAR)
                elif y == 0 or mx in (0, 4, 7):
                    tex.set(fx + x, fy + y, WING_BONE[2])
                else:
                    tex.set(fx + x, fy + y, CRIM[2] if y == 2 else WING_MEM[2])
    for fn in ("bottom", "east", "west"):
        fx, fy, fw, fh = wr[fn]
        tex.fill(fx, fy, fw, fh, CLEAR)

    tex.save(os.path.join(TEX_ROOT, "entity", "crimson_sovereign", "crimson_bat.png"))
    glow.save(os.path.join(TEX_ROOT, "entity", "crimson_sovereign", "crimson_bat_eyes.png"))
    return tex, glow


# ---------------------------------------------------------------------------
# 4. Item Sprites (16x16 Mojang Jappa style)
# ---------------------------------------------------------------------------
def build_trophy_sprite():
    """Sovereign's Blood Crown (16x16): ornate gilded spiked vampire crown with glowing crimson ruby."""
    c = Canvas(16, 16, CLEAR)
    # 16x16 pixel map:
    # '.' clear, 'o' dark gold outline, 'd' shadow gold, 'g' mid gold, 'h' highlight gold, 's' specular gold
    # 'r' dark ruby, 'R' bright ruby, 'W' ruby gleam, 'k' dark velvet lining
    art = [
        "................",
        ".......o........",
        "..o...ogo...o...",
        ".ogo..oSo..ogo..",
        ".oSo..oRo..oSo..",
        ".ogoo.ogo.oogo..",
        ".oggoooSoooggo..",
        ".ogggoRWRogggo..",
        ".ohggoRRroggdo..",
        ".oSgggoRoggddo..",
        ".oohggggggddoo..",
        "..ooSggggddoo...",
        "..oohggggddoo...",
        "..ooooooooooo...",
        "................",
        "................",
    ]
    pal = {
        ".": CLEAR,
        "o": hex_c(0x3B260F),
        "d": GOLD[1],
        "g": GOLD[2],
        "h": GOLD[3],
        "S": GOLD[4],
        "r": CRIM[2],
        "R": GLOW_RED[1],
        "W": GLOW_RED[3],
    }
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            c.set(x, y, pal[ch])
    c.save(os.path.join(TEX_ROOT, "item", "sovereign_crown_trophy.png"))
    return c


def build_spawn_egg_sprite():
    """Crimson Sovereign Spawn Egg (16x16): vanilla Jappa egg silhouette with royal charcoal, crimson & gold accents."""
    c = Canvas(16, 16, CLEAR)
    art = [
        "................",
        "......oooo......",
        ".....oGhhGo.....",
        "....oCGGGGCo....",
        "...oCCccccCCo...",
        "...oCccRRccCo...",
        "..oCCcRrrRcCCo..",
        "..oCcCrrrrCcCo..",
        "..oCCCcRRcCCCo..",
        "..oCGGCCCCGGCo..",
        "..oCCcCCCCcCCo..",
        "..oCccCCCCccCo..",
        "...oCCCccCCCo...",
        "...ooCCCCCCoo...",
        ".....oooooo.....",
        "................",
    ]
    pal = {
        ".": CLEAR,
        "o": hex_c(0x110C14),
        "C": CHAR[2],
        "c": CHAR[3],
        "h": GOLD[4],
        "G": GOLD[2],
        "r": CRIM[3],
        "R": GLOW_RED[2],
    }
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            c.set(x, y, pal[ch])
    c.save(os.path.join(TEX_ROOT, "item", "crimson_sovereign_spawn_egg.png"))
    return c


# ---------------------------------------------------------------------------
# 5. Software 3D Isometric Preview Renderer (verifies exact geometry + UVs!)
# ---------------------------------------------------------------------------
def rot_matrix(rx, ry, rz):
    cx, sx = math.cos(rx), math.sin(rx)
    cy, sy = math.cos(ry), math.sin(ry)
    cz, sz = math.cos(rz), math.sin(rz)
    Rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    Ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    Rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    def mul(a, b):
        return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    return mul(Rz, mul(Ry, Rx))


def mat_mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def mat_vec(m, v):
    return (
        m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2],
        m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
        m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2],
    )


def sovereign_parts(wing_flare=0.0, arm_raise=0.0):
    """Exact twin of CrimsonSovereignModel.java hierarchy & PartPoses!"""
    wf = wing_flare
    ar = arm_raise
    return [
        ("body", None, (0.0, 10.0, 0.0), (0.0, 0.0, 0.0), [
            ("torso",       (-4.5, -10.0, -2.5), (9, 10, 5)),
            ("mantle_yoke", (-6.0, -10.5, -3.2), (12, 3, 6)),
            ("brooch",      (-1.0,  -9.2, -3.6), (2,  2, 1)),
            ("robe_inner",  (-4.0,   0.0, -2.0), (8, 11, 4)),
            ("robe_r",      (-5.2,  -0.5, -2.6), (4, 12, 5)),
            ("robe_l",      ( 1.2,  -0.5, -2.6), (4, 12, 5)),
            ("boot",        (-3.2,  10.5, -1.5), (3,  3, 3)),
            ("boot",        ( 0.2,  10.5, -1.5), (3,  3, 3)),
        ]),
        ("collar_back", "body", (0.0, -10.0, 2.5), (-0.28, 0.0, 0.0), [
            ("collar_back", (-5.5, -6.5, 0.0), (11, 6, 1)),
        ]),
        ("collar_r", "body", (-5.2, -10.0, 0.2), (-0.12, -0.18, -0.28), [
            ("collar_r", (-0.8, -6.0, -2.4), (1, 5, 5)),
        ]),
        ("collar_l", "body", (5.2, -10.0, 0.2), (-0.12, 0.18, 0.28), [
            ("collar_l", (-0.2, -6.0, -2.4), (1, 5, 5)),
        ]),
        ("cape", "body", (0.0, -9.0, 2.5), (0.14 + 0.18 * wf, 0.0, 0.0), [
            ("cape", (-5.5, 0.0, 0.0), (11, 21, 1)),
        ]),
        ("head", "body", (0.0, -10.0, 0.0), (0.0, 0.0, 0.0), [
            ("skull",          (-4.0,  -8.0, -4.0), (8, 8, 8)),
            ("crown_band",     (-4.5,  -9.5, -4.5), (9, 2, 9)),
            ("crown_ruby",     (-1.0,  -9.8, -5.0), (2, 2, 1)),
            ("crown_spire_c",  (-1.0, -11.8, -4.5), (2, 3, 1)),
            ("crown_spire_f",  (-4.5, -11.5, -4.5), (2, 2, 2)),
            ("crown_spire_f",  ( 2.5, -11.5, -4.5), (2, 2, 2)),
            ("crown_spire_m",  (-4.5, -11.0, -1.0), (1, 2, 2)),
            ("crown_spire_m",  ( 3.5, -11.0, -1.0), (1, 2, 2)),
            ("crown_spire_b",  (-4.5, -11.2,  2.5), (2, 2, 2)),
            ("crown_spire_b",  ( 2.5, -11.2,  2.5), (2, 2, 2)),
            ("crown_spire_bc", (-1.0, -11.2,  3.5), (2, 2, 1)),
        ]),
        ("right_arm", "body", (-6.5, -8.5, 0.0), (-1.4 * ar, 0.0, 0.18 + 0.45 * ar), [
            ("pauldron", (-2.5, -2.5, -3.0), (5, 4, 6)),
            ("sleeve",   (-2.0,  1.0, -2.0), (4, 9, 4)),
            ("hand",     (-1.5, 10.0, -1.5), (3, 3, 3)),
        ]),
        ("left_arm", "body", (6.5, -8.5, 0.0), (-1.4 * ar, 0.0, -0.18 - 0.45 * ar), [
            ("pauldron", (-2.5, -2.5, -3.0), (5, 4, 6)),
            ("sleeve",   (-2.0,  1.0, -2.0), (4, 9, 4)),
            ("hand",     (-1.5, 10.0, -1.5), (3, 3, 3)),
        ]),
        ("right_wing_inner", "body", (-2.5, -7.5, 2.8), (0.0, 0.34 - 0.24 * wf, 0.42 + 0.20 * wf), [
            ("wing_arm_in", (-10.0, -1.5, -0.5), (10, 2, 2)),
            ("wing_thumb",  (-10.5, -3.5, -0.5), (2, 2, 1)),
            ("wing_mem_in", (-10.0,  0.5,  0.0), (10, 11, 1)),
        ]),
        ("right_wing_outer", "right_wing_inner", (-10.0, -1.0, 0.0), (0.0, 0.34 - 0.28 * wf, -0.78 + 0.22 * wf), [
            ("wing_arm_out",   (-10.0, -0.5, -0.5), (10, 2, 1)),
            ("wing_mem_out_r", (-10.0,  1.0,  0.0), (10, 12, 1)),
        ]),
        ("left_wing_inner", "body", (2.5, -7.5, 2.8), (0.0, -0.34 + 0.24 * wf, -0.42 - 0.20 * wf), [
            ("wing_arm_in", (0.0, -1.5, -0.5), (10, 2, 2)),
            ("wing_thumb",  (8.5, -3.5, -0.5), (2, 2, 1)),
            ("wing_mem_in", (0.0,  0.5,  0.0), (10, 11, 1)),
        ]),
        ("left_wing_outer", "left_wing_inner", (10.0, -1.0, 0.0), (0.0, -0.34 + 0.28 * wf, 0.78 - 0.22 * wf), [
            ("wing_arm_out",   (0.0, -0.5, -0.5), (10, 2, 1)),
            ("wing_mem_out_l", (0.0,  1.0,  0.0), (10, 12, 1)),
        ]),
    ]


def render_model_view(canvas, ox, oy, vw, vh, parts, tex, glow, yaw_deg, pitch_deg, scale=4.2):
    """Simple Z-buffered orthographic software renderer matching MC Cube face UVs."""
    zbuf = [1e9] * (vw * vh)
    cam = mat_mul(rot_matrix(math.radians(pitch_deg), 0.0, 0.0), rot_matrix(0.0, math.radians(yaw_deg), 0.0))
    light = (0.35, -0.75, -0.55)
    llen = math.sqrt(sum(c * c for c in light))
    light = tuple(c / llen for c in light)

    # Resolve hierarchy
    world = {}
    ident = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]
    for name, parent, pivot, rot, cubes in parts:
        pm, po = world[parent] if parent else (ident, (0.0, 0.0, 0.0))
        o = tuple(po[i] + mat_vec(pm, pivot)[i] for i in range(3))
        m = mat_mul(pm, rot_matrix(*rot))
        world[name] = (m, o)

        for key, frm, size in cubes:
            u, v, w, h, d = BOX_UV[key]
            x0, y0, z0 = frm
            x1, y1, z1 = x0 + w, y0 + h, z0 + d
            P = lambda px, py, pz: tuple(o[i] + mat_vec(m, (px, py, pz))[i] for i in range(3))
            t0, t1, t2, t3 = P(x0, y0, z0), P(x1, y0, z0), P(x1, y1, z0), P(x0, y1, z0)
            l0, l1, l2, l3 = P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1)
            u0, u1, u2, u22, u3, u4 = u, u + d, u + d + w, u + d + w + w, u + d + w + d, u + d + w + d + w
            v0, v1, v2 = v, v + d, v + d + h
            faces = [
                ([l1, l0, t0, t1], (u1, v0, u2, v1)),
                ([t2, t3, l3, l2], (u2, v1, u22, v0)),
                ([t0, l0, l3, t3], (u0, v1, u1, v2)),
                ([t1, t0, t3, t2], (u1, v1, u2, v2)),
                ([l1, t1, t2, l2], (u2, v1, u3, v2)),
                ([l0, l1, l2, l3], (u3, v1, u4, v2)),
            ]
            for verts, (ua, va, ub, vb) in faces:
                cv = [mat_vec(cam, vv) for vv in verts]
                # Face normal in world space
                e1 = tuple(verts[1][i] - verts[0][i] for i in range(3))
                e2 = tuple(verts[3][i] - verts[0][i] for i in range(3))
                nrm = (e1[1] * e2[2] - e1[2] * e2[1], e1[2] * e2[0] - e1[0] * e2[2], e1[0] * e2[1] - e1[1] * e2[0])
                nlen = math.sqrt(sum(c * c for c in nrm)) or 1.0
                nrm = tuple(c / nlen for c in nrm)
                ndotl = max(0.0, sum(nrm[i] * light[i] for i in range(3)))
                shade_f = 0.62 + 0.42 * ndotl

                # Rasterize 2 triangles
                pts = [(cv[i][0] * scale + vw * 0.5, cv[i][1] * scale + vh * 0.58, cv[i][2]) for i in range(4)]
                uvs = [(ua, va), (ub, va), (ub, vb), (ua, vb)]
                for tri in ((0, 1, 2), (0, 2, 3)):
                    p0, p1, p2 = pts[tri[0]], pts[tri[1]], pts[tri[2]]
                    uv0, uv1, uv2 = uvs[tri[0]], uvs[tri[1]], uvs[tri[2]]
                    minx = max(0, int(math.floor(min(p0[0], p1[0], p2[0]))))
                    maxx = min(vw - 1, int(math.ceil(max(p0[0], p1[0], p2[0]))))
                    miny = max(0, int(math.floor(min(p0[1], p1[1], p2[1]))))
                    maxy = min(vh - 1, int(math.ceil(max(p0[1], p1[1], p2[1]))))
                    denom = (p1[1] - p2[1]) * (p0[0] - p2[0]) + (p2[0] - p1[0]) * (p0[1] - p2[1])
                    if abs(denom) < 1e-6:
                        continue
                    for py in range(miny, maxy + 1):
                        for px in range(minx, maxx + 1):
                            w0 = ((p1[1] - p2[1]) * (px + 0.5 - p2[0]) + (p2[0] - p1[0]) * (py + 0.5 - p2[1])) / denom
                            w1 = ((p2[1] - p0[1]) * (px + 0.5 - p2[0]) + (p0[0] - p2[0]) * (py + 0.5 - p2[1])) / denom
                            w2 = 1.0 - w0 - w1
                            if w0 >= -1e-4 and w1 >= -1e-4 and w2 >= -1e-4:
                                zz = w0 * p0[2] + w1 * p1[2] + w2 * p2[2]
                                if zz < zbuf[py * vw + px]:
                                    tu = int(w0 * uv0[0] + w1 * uv1[0] + w2 * uv2[0])
                                    tv = int(w0 * uv0[1] + w1 * uv1[1] + w2 * uv2[1])
                                    col = tex.get(tu, tv)
                                    if col[3] < 128:
                                        continue
                                    gcol = glow.get(tu, tv)
                                    if gcol[3] > 20:
                                        out = (min(255, gcol[0] + 20), min(255, gcol[1] + 10), min(255, gcol[2] + 10), 255)
                                    else:
                                        out = shade(col, shade_f)
                                    zbuf[py * vw + px] = zz
                                    canvas.set(ox + px, oy + py, out)


def blit_scaled(dst, src, ox, oy, scale):
    for y in range(src.h):
        for x in range(src.w):
            col = src.get(x, y)
            if col[3] > 0:
                for dy in range(scale):
                    for dx in range(scale):
                        dst.blend(ox + x * scale + dx, oy + y * scale + dy, col)


def build_preview(path, tex, glow, sigil, trophy, egg):
    pv = Canvas(720, 360, hex_c(0x1B1E28))
    # 3 views of Sovereign: 3/4 front-left (idle), Front (Nova wing flare + arms raised), 3/4 back
    render_model_view(pv, 0,   0, 220, 260, sovereign_parts(0.0, 0.0), tex, glow, 32, -16, scale=4.4)
    render_model_view(pv, 220, 0, 240, 260, sovereign_parts(1.0, 0.9), tex, glow, 14, -12, scale=4.4)
    render_model_view(pv, 460, 0, 240, 260, sovereign_parts(0.2, 0.0), tex, glow, 150, -14, scale=4.4)
    # Bottom strip: enlarged sprites (trophy 4x, spawn egg 4x, blood sigil 2x, texture atlas 1x)
    blit_scaled(pv, trophy, 20,  275, 4)
    blit_scaled(pv, egg,    105, 275, 4)
    blit_scaled(pv, sigil,  195, 275, 2)
    # Also stamp 128x128 atlas mini-check on right
    for y in range(128):
        for x in range(128):
            col = tex.get(x, y)
            if col[3] > 0:
                pv.set(570 + x, 225 + y, col)
    pv.save(path)


def main():
    tex, glow = build_sovereign_textures()
    sigil = build_blood_sigil_texture()
    build_crimson_bat_textures()
    trophy = build_trophy_sprite()
    egg = build_spawn_egg_sprite()
    print(f"Verified 0 UV overlaps across {len(BOX_UV)} Sovereign boxes and {len(BAT_UV)} Bat boxes.")
    print(f"Saved all textures to {TEX_ROOT}")
    if "--preview" in sys.argv:
        p = sys.argv[sys.argv.index("--preview") + 1]
        build_preview(p, tex, glow, sigil, trophy, egg)
        print(f"Saved preview to {p}")


if __name__ == "__main__":
    main()
