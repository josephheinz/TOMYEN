"""Builds the two pump shotguns (Remington 870 and SPAS-12), their Weapon Station parts, the 12 gauge shells and the
muzzle flash both share with the M249.

Upgraded to crisp 256x256 Mojang Jappa hand-painted texture atlases with smooth hue-shifted shading, zero random
static speckle noise, clean satin wood grain (Remington 870), crisp blued/anodized receivers with engraved pixel
rollmarks, gleaming brushed-chrome bolts, razor-sharp perforated metallic heat shield and brushed-titanium folding
stock (SPAS-12), glowing tritium iron sight dots, and stretch-free deterministic UVs.

Each gun gets its model at rest plus six frames of the pump being worked (the fore-end and action bars sliding back,
the bolt opening in the ejection port), chosen by the tomyen:gun_animation item model property (1-6, see
ShotgunAnimation), and a muzzle flash layer chosen by tomyen:muzzle_flash. Shells get a flat inventory sprite plus 3D
models (live and fired) that the client draws in the hand while loading and flying out of the ejection port; those
are separate item model definitions, picked with the item_model component.

Model space is in pixels: the bore runs along z at x = 8 with the muzzle toward -z, +x is the gun's right. GunDisplay,
GunHands and GunAim mirror the display transforms, grip points and sight lines printed at the end, so move them
together. Run tools/gen_attachments.py afterwards: it wraps these item definitions with the attachment layers."""
import math, os, sys
from collections import OrderedDict

sys.path.insert(0, os.path.dirname(__file__))
from gunkit import (Kit, FLASH, check, move, rotate, rx, rz, write, model, ref, range_dispatch, display, display_matrix,
                    placed, centred, bounds_centre, DIAGONAL, sprite, flash_models, with_flash)

ASSETS = sys.argv[1]
TEX = os.path.join(ASSETS, "textures")
MODELS, ITEMS = os.path.join(ASSETS, "models/item"), os.path.join(ASSETS, "items")

FRAMES = 6
MUZZLE = -15.9
# Where long guns put the shooting hand in first person: the M4's grip point, in the held item's space (pixels).
FP_GRIP_TARGET = (-0.022 * 16, 0.119 * 16, 0.156 * 16)
# And in third person, relative to the hand (the M4's grip point under its third-person transform).
TP_GRIP_TARGET = (0.0, 1.01 + 0.65 * (4.507 - 8), -1.23 + 0.65 * (12.2 - 8))


# =================================================================================================== Jappa 256x256 Kit


def _clamp(v):
    return 0 if v < 0 else 255 if v > 255 else int(v)


def _rgb(hx, a=255):
    return ((hx >> 16) & 255, (hx >> 8) & 255, hx & 255, a)


def _mix(c1, c2, t):
    t = 0.0 if t < 0.0 else 1.0 if t > 1.0 else t
    return (
        _clamp(c1[0] + (c2[0] - c1[0]) * t),
        _clamp(c1[1] + (c2[1] - c1[1]) * t),
        _clamp(c1[2] + (c2[2] - c1[2]) * t),
        _clamp(c1[3] + (c2[3] - c1[3]) * t),
    )


def _hue_shift_mul(c, factor, cool_shadow=True):
    """Hue-shifted brightness multiply: highlights lean slightly warmer/airy, shadows lean slightly cool indigo."""
    r, g, b, a = c
    if factor >= 1.0:
        d = factor - 1.0
        return (_clamp(r * factor + 8 * d), _clamp(g * factor + 10 * d), _clamp(b * factor + 14 * d), a)
    d = 1.0 - factor
    if cool_shadow:
        return (_clamp(r * factor - 4 * d), _clamp(g * factor - 2 * d), _clamp(b * (factor + 0.08 * d) + 3 * d), a)
    return (_clamp(r * factor + 2 * d), _clamp(g * factor - 2 * d), _clamp(b * factor - 4 * d), a)


def _hash2(ix, iy, seed):
    n = (ix * 374761393 + iy * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def _vnoise(x, y, seed):
    ix, iy = math.floor(x), math.floor(y)
    fx, fy = x - ix, y - iy
    ux = fx * fx * (3.0 - 2.0 * fx)
    uy = fy * fy * (3.0 - 2.0 * fy)
    a = _hash2(ix, iy, seed)
    b = _hash2(ix + 1, iy, seed)
    c = _hash2(ix, iy + 1, seed)
    d = _hash2(ix + 1, iy + 1, seed)
    return a + (b - a) * ux + (c - a) * uy + (a - b - c + d) * ux * uy


def _fbm(x, y, seed, octaves=3):
    val, amp, norm = 0.0, 0.5, 0.0
    freq = 1.0
    for i in range(octaves):
        val += amp * _vnoise(x * freq, y * freq, seed + i * 31)
        norm += amp
        amp *= 0.5
        freq *= 2.0
    return val / norm


def _apply_bevel(c, x, y, w, h, top_hi=1.18, bot_sh=0.80, side_hi=1.07, side_sh=0.90, bevel=2, cool_shadow=True):
    """Soft Mojang Jappa edge bevel (no harsh black border)."""
    if y < bevel:
        t = 1.0 - y / max(1, bevel)
        return _hue_shift_mul(c, 1.0 + (top_hi - 1.0) * t, cool_shadow)
    if y >= h - bevel:
        t = 1.0 - (h - 1 - y) / max(1, bevel)
        return _hue_shift_mul(c, 1.0 - (1.0 - bot_sh) * t, cool_shadow)
    if x < bevel:
        t = 1.0 - x / max(1, bevel)
        return _hue_shift_mul(c, 1.0 + (side_hi - 1.0) * t, cool_shadow)
    if x >= w - bevel:
        t = 1.0 - (w - 1 - x) / max(1, bevel)
        return _hue_shift_mul(c, 1.0 - (1.0 - side_sh) * t, cool_shadow)
    return c


def _draw_pixel_text(buf, w, h, text, ox, oy, color, shadow=None, scale=1, spacing=1):
    """Crisp 3x5 / 4x5 pixel font for receiver rollmarks."""
    GLYPHS = {
        "R": ["###.", "#..#", "###.", "#.#.", "#..#"],
        "E": ["####", "#...", "###.", "#...", "####"],
        "M": ["#...#", "##.##", "#.#.#", "#...#", "#...#"],
        "8": [".##.", "#..#", ".##.", "#..#", ".##."],
        "7": ["####", "...#", "..#.", ".#..", ".#.."],
        "0": [".##.", "#..#", "#..#", "#..#", ".##."],
        "1": [".#.", "##.", ".#.", ".#.", "###"],
        "2": [".##.", "#..#", "..#.", ".#..", "####"],
        "G": [".###", "#...", "#.##", "#..#", ".###"],
        "A": [".##.", "#..#", "####", "#..#", "#..#"],
        "S": [".###", "#...", ".##.", "...#", "###."],
        "P": ["###.", "#..#", "###.", "#...", "#..."],
        "F": ["####", "#...", "###.", "#...", "#..."],
        "N": ["#..#", "##.#", "#.##", "#..#", "#..#"],
        "C": [".###", "#...", "#...", "#...", ".###"],
        "H": ["#..#", "#..#", "####", "#..#", "#..#"],
        "I": ["###", ".#.", ".#.", ".#.", "###"],
        "-": ["...", "...", "###", "...", "..."],
        " ": ["..", "..", "..", "..", ".."],
    }
    cx = ox
    for ch in text:
        g = GLYPHS.get(ch, GLYPHS[" "])
        gw = len(g[0])
        for ry, row in enumerate(g):
            for rx_, px in enumerate(row):
                if px == "#":
                    for sy in range(scale):
                        for sx in range(scale):
                            tx, ty = cx + rx_ * scale + sx, oy + ry * scale + sy
                            if shadow and 0 <= tx + 1 < w and 0 <= ty + 1 < h:
                                buf[(ty + 1) * w + (tx + 1)] = shadow
                            if 0 <= tx < w and 0 <= ty < h:
                                buf[ty * w + tx] = color
        cx += (gw + spacing) * scale


def _paint_buf_swatch(kit, name, u0, v0, u1, v1, painter, picture=False):
    """Paints a swatch into a local RGBA buffer (allows multi-pass text, pins, highlights, bevels)."""
    k = kit.size // 16
    w, h = (u1 - u0) * k, (v1 - v0) * k
    buf = [(0, 0, 0, 255)] * (w * h)
    painter(buf, w, h)
    kit.swatch(name, u0, v0, u1, v1, lambda x, y, _w, _h: buf[y * w + x], picture=picture)


class JappaKit(Kit):
    """256x256 Mojang Jappa subclass of Kit (leaves tools/gunkit.py untouched!).

    Provides deterministic, stretch-free UV mapping (no random offset cropping across ribs, perforations, or wood grain)
    at a crisp uniform texel density (px_per_voxel)."""

    def __init__(self, key, texture, seed, size=256, px_per_voxel=4.0):
        super().__init__(key, texture, seed, size=size)
        self.px_per_voxel = px_per_voxel

    def uv(self, name, du, dv):
        (u0, v0, u1, v1), picture = self.sw[name]
        texel = 16.0 / self.size
        # Half-texel inset prevents edge bleed from adjacent swatches (e.g. red button bleeding onto heat shield).
        pad = texel * 0.5
        if picture:
            return [round(u0 + pad, 4), round(v0 + pad, 4), round(u1 - pad, 4), round(v1 - pad, 4)]
        uv_per_vox = self.px_per_voxel * texel
        su = min((u1 - u0) - 2 * pad, max(du * uv_per_vox, texel))
        sv = min((v1 - v0) - 2 * pad, max(dv * uv_per_vox, texel))
        # Deterministic centered cut (snapped to exact atlas texels for crisp zero-blur pixels).
        max_ou = max(0.0, (u1 - u0) - 2 * pad - su)
        max_ov = max(0.0, (v1 - v0) - 2 * pad - sv)
        ou = math.floor((max_ou * 0.5) / texel + 1e-6) * texel
        ov = math.floor((max_ov * 0.5) / texel + 1e-6) * texel
        return [round(u0 + pad + ou, 4), round(v0 + pad + ov, 4),
                round(u0 + pad + ou + su, 4), round(v0 + pad + ov + sv, 4)]

    def chamfered_clean(self, out, x0, y0, z0, x1, y1, z1, r, mat, bevel_mat=None, name=None, cap=None,
                        caps=(True, True), **face_mats):
        """Like chamfered(), but routes the 4 narrow 45-degree corner bevels to a smooth bevel_mat to prevent moire."""
        cap = cap or mat
        bmat = bevel_mat or mat
        ends = dict(north=cap if caps[0] else None, south=cap if caps[1] else None)
        fm = dict(face_mats)
        self.box(out, x0 + r, y0, z0, x1 - r, y1, z1, mat, name=name, **{**ends, **fm})
        sides = {k: v for k, v in fm.items() if k not in ("up", "down")}
        self.box(out, x0, y0 + r, z0, x0 + r, y1 - r, z1, mat, **{**ends, **sides, "east": None})
        self.box(out, x1 - r, y0 + r, z0, x1, y1 - r, z1, mat, **{**ends, **sides, "west": None})
        h = r / math.sqrt(2)
        for cx, cy in ((x0 + r, y0 + r), (x1 - r, y0 + r), (x0 + r, y1 - r), (x1 - r, y1 - r)):
            self.box(out, cx - h, cy - h, z0 + 0.02, cx + h, cy + h, z1 - 0.02, bmat, rot=("z", 45, (cx, cy, z0)),
                     north=None, south=None)

    def pin(self, buf, w, h, cx, cy, r=2.0, col_hi=(152, 166, 186, 255), col_mid=(84, 94, 108, 255),
            col_dark=(22, 26, 34, 255)):
        """Paints a recessed circular receiver pin or screw head."""
        for y in range(max(0, int(cy - r - 1)), min(h, int(cy + r + 2))):
            for x in range(max(0, int(cx - r - 1)), min(w, int(cx + r + 2))):
                d = math.hypot(x - cx, y - cy)
                if d <= r - 0.35:
                    t = max(0.0, min(1.0, ((x - cx) + (y - cy)) / (2.0 * max(1.0, r)) + 0.5))
                    buf[y * w + x] = _mix(col_hi, col_mid, t)
                elif d <= r + 0.55:
                    buf[y * w + x] = col_dark

    def chrome_bolt(self, buf, w, h):
        """Gleaming brushed-chrome shotgun bolt with diagonal specular ribbon and milled extractor cut."""
        dark = _rgb(0x6E7784)
        mid = _rgb(0xB4BDC8)
        bright = _rgb(0xE6ECF4)
        spec = _rgb(0xF8FAFD)
        for y in range(h):
            yn = y / max(1, h - 1)
            for x in range(w):
                xn = x / max(1, w - 1)
                brush = (_fbm(x * 0.45, y * 0.08, 91, 2) - 0.5) * 0.14
                # Smooth diagonal reflection band
                diag = abs((xn * 0.9 - yn * 0.7) - 0.12)
                sheen = max(0.0, 1.0 - diag * 2.8)
                # Cylindrical rounding (bright upper middle, cooler bottom edge)
                cyl = 1.0 - abs(yn - 0.38) * 0.75
                v = max(0.0, min(1.0, cyl * 0.58 + sheen * 0.55 + brush))
                if v < 0.45:
                    c = _mix(dark, mid, v / 0.45)
                elif v < 0.82:
                    c = _mix(mid, bright, (v - 0.45) / 0.37)
                else:
                    c = _mix(bright, spec, (v - 0.82) / 0.18)
                # Milled extractor claw groove near left-front
                if int(w * 0.14) <= x <= int(w * 0.36) and int(h * 0.34) <= y <= int(h * 0.52):
                    c = _mix(c, _rgb(0x2F3640), 0.72)
                elif int(w * 0.12) <= x <= int(w * 0.38) and y == int(h * 0.52) + 1:
                    c = _mix(c, _rgb(0xF2F6FC), 0.55)
                # Soft machined edge bevel
                c = _apply_bevel(c, x, y, w, h, top_hi=1.18, bot_sh=0.68, side_hi=1.08, side_sh=0.76, bevel=2)
                buf[y * w + x] = c


# ========================================================================================================== displays


def gun_displays(grip, elements, fp_scale, gui_scale):
    """First person: rotated -8 degrees like the rifles, the grip where the M4's is. Third person: crossbow hold,
    the grip in the hand like the M4's. GUI: side on, like the rifles."""
    fp_rot = [0, -8, 0]
    fp = display(fp_rot, placed(fp_rot, fp_scale, grip, FP_GRIP_TARGET), fp_scale)
    tp = display([0, 0, 0], placed([0, 0, 0], 0.65, grip, TP_GRIP_TARGET), 0.65)
    c = bounds_centre(elements)
    gui_rot = [0, -90, 0]
    return {
        "thirdperson_righthand": tp, "thirdperson_lefthand": tp,
        "firstperson_righthand": fp, "firstperson_lefthand": fp,
        "gui": display(gui_rot, centred(gui_rot, gui_scale, c), gui_scale),
        "ground": display([0, 0, 0], centred([0, 0, 0], 0.32, c, 2.0), 0.32),
        "fixed": display(gui_rot, centred(gui_rot, gui_scale * 1.3, c), gui_scale * 1.3),
    }


def part_displays(elements, scale):
    c = bounds_centre(elements)
    return {
        "gui": display(DIAGONAL, centred(DIAGONAL, scale, c), scale),
        "ground": display([0, 0, 0], centred([0, 0, 0], scale * 0.7, c, 2.0), scale * 0.7),
        "fixed": display(DIAGONAL, centred(DIAGONAL, scale * 1.2, c), scale * 1.2),
        "thirdperson_righthand": display([0, 0, 0], centred([0, 0, 0], scale * 0.8, c, 2.0), scale * 0.8),
        "thirdperson_lefthand": display([0, 0, 0], centred([0, 0, 0], scale * 0.8, c, 2.0), scale * 0.8),
        "firstperson_righthand": display([0, -8, 0], centred([0, -8, 0], scale * 0.8, c, 3.0), scale * 0.8),
        "firstperson_lefthand": display([0, -8, 0], centred([0, -8, 0], scale * 0.8, c, 3.0), scale * 0.8),
    }


def fp_point(displays, p):
    """Where model point p ends up in the held item's space (blocks), under the first-person display transform."""
    t = displays["firstperson_righthand"]
    m = display_matrix(t["rotation"])
    s = t["scale"][0]
    c = [v - 8 for v in p]
    return [round((t["translation"][i] + sum(m[i][k] * c[k] for k in range(3)) * s) / 16, 4) for i in range(3)]


def write_gun(kit, name, frames, grip, support, sight, fp_scale, gui_scale, flash_at, parts):
    """frames: element lists for rest and each pump frame. parts: (part name, elements, gui scale)."""
    every = [e for f in frames for e in f]
    displays = gun_displays(grip, every, fp_scale, gui_scale)
    for i, elements in enumerate(frames):
        check(f"{name}_f{i}", elements)
        write(os.path.join(MODELS, name + (f"_f{i}" if i else "") + ".json"), model(kit, elements, displays))
    flashes = flash_models(MODELS, name, flash_at[0], flash_at[1], displays)
    body = range_dispatch("tomyen:gun_animation",
                          [(k - 0.5, ref(f"{name}_f{k}")) for k in range(1, len(frames))] + [(len(frames) - 0.5, ref(name))],
                          ref(name))
    write(os.path.join(ITEMS, name + ".json"), {"model": with_flash(body, flashes)})
    for part, elements, scale in parts:
        check(part, elements)
        write(os.path.join(MODELS, part + ".json"), model(kit, elements, part_displays(elements, scale)))
        write(os.path.join(ITEMS, part + ".json"), {"model": ref(part)})
    t = displays["firstperson_righthand"]
    print(f"{name}: {len(frames[0])} elements; firstperson {t['translation']} rot {t['rotation']} scale {t['scale'][0]}")
    print(f"   grip {fp_point(displays, grip)}  support {fp_point(displays, support)}  sight window {sight}")


# ===================================================================================================== Remington 870

R = JappaKit("remington_870", "item/remington_870", seed=870, size=256, px_per_voxel=4.0)

# Cool oiled blued-steel palette (5-tone hue-shifted indigo-slate)
R_BLUE_DEEP = _rgb(0x1D232C)
R_BLUE_SHAD = _rgb(0x28313E)
R_BLUE_MID  = _rgb(0x364151)
R_BLUE_HI   = _rgb(0x4E5C72)
R_BLUE_SPEC = _rgb(0x6D7D94)

# Warm satin American walnut palette (NO blotchy camo spots!)
R_WAL_DEEP = _rgb(0x4B2410)
R_WAL_SHAD = _rgb(0x653318)
R_WAL_MID  = _rgb(0x824622)
R_WAL_HI   = _rgb(0x9F5E32)
R_WAL_SAT  = _rgb(0xBA7746)


def _r870_blued(x, y, w, h, seed=101, brighten=0.0):
    """Smooth brushed blued steel — longitudinal oil-blue sheen, zero random speckles."""
    brush = _fbm(x * 0.045, y * 0.28, seed, 3)
    macro = _fbm(x * 0.025, y * 0.06, seed + 55, 2)
    yn = y / max(1, h - 1)
    cyl = 1.0 - abs(yn - 0.34) * 0.95
    v = max(0.0, min(1.0, 0.32 + cyl * 0.28 + (brush - 0.5) * 0.30 + (macro - 0.5) * 0.16 + brighten))
    if v < 0.28:
        return _mix(R_BLUE_DEEP, R_BLUE_SHAD, v / 0.28)
    if v < 0.58:
        return _mix(R_BLUE_SHAD, R_BLUE_MID, (v - 0.28) / 0.30)
    if v < 0.82:
        return _mix(R_BLUE_MID, R_BLUE_HI, (v - 0.58) / 0.24)
    return _mix(R_BLUE_HI, R_BLUE_SPEC, (v - 0.82) / 0.18)


def _r870_walnut(x, y, w, h, along_u=True, seed=202):
    """Silky, flowing satin American walnut grain — zero blotchy camo spots."""
    a = x if along_u else y
    b = y if along_u else x
    la = w if along_u else h
    lb = h if along_u else w
    # Smooth low-frequency cathedral wave along grain direction
    warp = (_fbm(a * 0.028, b * 0.09, seed, 3) - 0.5) * 2.6
    fine = (_fbm(a * 0.06, b * 0.42, seed + 19, 2) - 0.5) * 0.22
    ring = 0.5 + 0.5 * math.sin((b * 0.36 + warp) * 1.15)
    # Soft satin sheen curving subtly across width
    bn = b / max(1, lb - 1)
    satin = max(0.0, 1.0 - abs(bn - 0.38) * 1.75) * 0.22
    # Soft thin dark walnut pore fibers (subtle, oil-rubbed look — never blotchy)
    pore = 1.0 if ((int(b + warp * 1.6) % 11 == 0) and _vnoise(a * 0.08, b * 0.5, seed + 77) > 0.68) else 0.0
    v = max(0.0, min(1.0, 0.30 + ring * 0.44 + fine + satin))
    if v < 0.24:
        c = _mix(R_WAL_DEEP, R_WAL_SHAD, v / 0.24)
    elif v < 0.54:
        c = _mix(R_WAL_SHAD, R_WAL_MID, (v - 0.24) / 0.30)
    elif v < 0.80:
        c = _mix(R_WAL_MID, R_WAL_HI, (v - 0.54) / 0.26)
    else:
        c = _mix(R_WAL_HI, R_WAL_SAT, (v - 0.80) / 0.20)
    return _mix(c, R_WAL_DEEP, pore * 0.30)


# Row 0..2: steel family
_paint_buf_swatch(R, "steel", 0, 0, 8, 2, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _r870_blued(x, y, w, h, seed=101))
    for y in range(h) for x in range(w)
])
_paint_buf_swatch(R, "steel_dark", 8, 0, 12, 2, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _r870_blued(x, y, w, h, seed=113, brighten=-0.22))
    for y in range(h) for x in range(w)
])
_paint_buf_swatch(R, "steel_worn", 12, 0, 16, 2, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _mix(
        _rgb(0x6C7788), _rgb(0xCBD4E0),
        max(0.0, min(1.0, 0.25 + 0.50 * (1.0 - abs(y / max(1, h - 1) - 0.35) * 1.4)
                          + (_fbm(x * 0.08, y * 0.45, 131, 2) - 0.5) * 0.35))
    ))
    for y in range(h) for x in range(w)
])


# Row 2..8: warm satin walnut wood family
_paint_buf_swatch(R, "wood_u", 0, 2, 8, 4, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _r870_walnut(x, y, w, h, along_u=True, seed=202))
    for y in range(h) for x in range(w)
])
_paint_buf_swatch(R, "wood_v", 8, 2, 10, 8, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _r870_walnut(x, y, w, h, along_u=False, seed=211))
    for y in range(h) for x in range(w)
])


def _paint_wood_end(buf, w, h):
    cx, cy = (w - 1) * 0.5, (h - 1) * 0.5
    for y in range(h):
        for x in range(w):
            d = math.hypot((x - cx) * 1.0, (y - cy) * 0.92)
            ring = 0.5 + 0.5 * math.sin(d * 0.95 + _fbm(x * 0.2, y * 0.2, 223, 2) * 1.5)
            c = _mix(R_WAL_DEEP, R_WAL_HI, 0.18 + ring * 0.62)
            buf[y * w + x] = _apply_bevel(c, x, y, w, h, top_hi=1.14, bot_sh=0.78, bevel=2, cool_shadow=False)


_paint_buf_swatch(R, "wood_end", 10, 2, 12, 4, _paint_wood_end, picture=True)


def _paint_r870_forend(buf, w, h, across_u=True):
    """Classic Remington 870 corncob-grooved walnut pump forend with warm rounded ribs."""
    n_grooves = 10
    la = w if across_u else h
    lb = h if across_u else w
    period = la / n_grooves
    for y in range(h):
        for x in range(w):
            a = x if across_u else y
            b = y if across_u else x
            base = _r870_walnut(x, y, w, h, along_u=not across_u, seed=241)
            phase = ((a + 0.5) % period) / period
            # Deep carved round groove centered at phase=0.5, warm raised crest at edges
            if 0.34 <= phase <= 0.66:
                gt = abs(phase - 0.5) / 0.16
                c = _mix(_rgb(0x2A1308), base, 0.25 + 0.45 * (gt * gt))
            elif phase < 0.34:
                ct = phase / 0.34
                c = _hue_shift_mul(base, 1.18 - 0.08 * ct, cool_shadow=False)
            else:
                ct = (1.0 - phase) / 0.34
                c = _hue_shift_mul(base, 1.06 - 0.10 * (1.0 - ct), cool_shadow=False)
            # Subtle rounded wrap shading along the side height
            bn = b / max(1, lb - 1)
            wrap = 1.10 - abs(bn - 0.32) * 0.32
            c = _hue_shift_mul(c, wrap, cool_shadow=False)
            c = _apply_bevel(c, x, y, w, h, top_hi=1.10, bot_sh=0.80, side_hi=1.04, side_sh=0.86, bevel=2, cool_shadow=False)
            buf[y * w + x] = c


_paint_buf_swatch(R, "forend_u", 0, 4, 8, 6, lambda buf, w, h: _paint_r870_forend(buf, w, h, across_u=True), picture=True)
_paint_buf_swatch(R, "forend_v", 12, 2, 14, 8, lambda buf, w, h: _paint_r870_forend(buf, w, h, across_u=False), picture=True)


def _paint_mag_cap(buf, w, h):
    """Crisp diamond-knurled magazine tube cap in satin blued steel."""
    for y in range(h):
        for x in range(w):
            k = ((x // 2 + y // 2) % 2) ^ ((x // 2 - y // 2) % 2)
            base = _r870_blued(x, y, w, h, seed=255, brighten=0.06)
            if y < 3 or y >= h - 3:
                c = _hue_shift_mul(base, 1.24 if y < 3 else 0.72)
            elif k:
                c = _hue_shift_mul(base, 1.18)
            else:
                c = _hue_shift_mul(base, 0.72)
            buf[y * w + x] = c


_paint_buf_swatch(R, "mag_cap", 14, 2, 16, 4, _paint_mag_cap)


def _paint_rubber_pad(buf, w, h):
    """Ventilated matte rubber buttpad with clean grip ribs and soft bevels."""
    for y in range(h):
        for x in range(w):
            grain = (_fbm(x * 0.3, y * 0.3, 301, 2) - 0.5) * 0.08
            rib = (y % 6)
            if rib == 0:
                c = _rgb(0x111215)
            elif rib == 1:
                c = _rgb(0x2E3036)
            else:
                c = _rgb(0x1E2024)
            c = _hue_shift_mul(c, 1.0 + grain)
            # Ventilated slots on lower side
            if (x % 16 in (5, 6, 7, 8, 9, 10)) and (y % 6 in (3, 4)) and 5 <= y <= h - 6:
                c = _rgb(0x0B0C0E)
            buf[y * w + x] = _apply_bevel(c, x, y, w, h, top_hi=1.18, bot_sh=0.72, bevel=2)


_paint_buf_swatch(R, "rubber", 0, 6, 4, 8, _paint_rubber_pad, picture=True)


def _paint_brass_bead(buf, w, h):
    """Gleaming warm machined brass front bead sight with specular glint."""
    cx, cy = (w - 1) * 0.42, (h - 1) * 0.38
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, y - cy) / (w * 0.65)
            v = max(0.0, min(1.0, 1.0 - d))
            if v > 0.72:
                c = _mix(_rgb(0xF6D97A), _rgb(0xFFF6C8), (v - 0.72) / 0.28)
            elif v > 0.35:
                c = _mix(_rgb(0xC8952F), _rgb(0xF6D97A), (v - 0.35) / 0.37)
            else:
                c = _mix(_rgb(0x8A601A), _rgb(0xC8952F), v / 0.35)
            buf[y * w + x] = _apply_bevel(c, x, y, w, h, top_hi=1.15, bot_sh=0.78, bevel=1, cool_shadow=False)


_paint_buf_swatch(R, "brass", 4, 6, 6, 8, _paint_brass_bead, picture=True)


def _paint_bore(buf, w, h, rim_col=_rgb(0x3E495A), hi_col=_rgb(0x738198)):
    """Circular muzzle crown with crisp beveled lip and deep dark hollow bore."""
    cx, cy = (w - 1) * 0.5, (h - 1) * 0.5
    rad = min(w, h) * 0.5
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, y - cy) / rad
            if d < 0.62:
                buf[y * w + x] = _rgb(0x060709)
            elif d < 0.72:
                ang = math.atan2(y - cy, x - cx)
                glint = max(0.0, math.cos(ang + 2.35)) * 0.55
                buf[y * w + x] = _mix(_rgb(0x181C22), hi_col, 0.25 + glint)
            elif d < 0.96:
                ang = math.atan2(y - cy, x - cx)
                glint = max(0.0, math.cos(ang + 2.35)) * 0.45
                buf[y * w + x] = _mix(rim_col, hi_col, glint)
            else:
                buf[y * w + x] = _hue_shift_mul(rim_col, 0.68)


_paint_buf_swatch(R, "bore", 6, 6, 8, 8, _paint_bore, picture=True)
_paint_buf_swatch(R, "black", 14, 4, 16, 6, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _mix(_rgb(0x15181E), _rgb(0x282E38),
                                    0.35 + 0.4 * _fbm(x * 0.08, y * 0.25, 315, 2)))
    for y in range(h) for x in range(w)
])
_paint_buf_swatch(R, "chamber", 14, 6, 16, 8, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _mix(_rgb(0x050608), _rgb(0x191E26),
                                    0.0 if (3 <= x <= w - 4 and 3 <= y <= h - 4) else 0.7))
    for y in range(h) for x in range(w)
], picture=True)

_paint_buf_swatch(R, "bolt", 0, 8, 4, 10, lambda buf, w, h: R.chrome_bolt(buf, w, h), picture=True)


def _paint_port_edge(buf, w, h):
    for y in range(h):
        for x in range(w):
            c = _r870_blued(x, y, w, h, seed=321, brighten=0.28)
            buf[y * w + x] = _apply_bevel(c, x, y, w, h, top_hi=1.28, bot_sh=0.68, bevel=2)


_paint_buf_swatch(R, "port_edge", 4, 8, 8, 10, _paint_port_edge, picture=True)


def _paint_r870_receiver_side(buf, w, h, with_rollmark=True):
    """Bespoke 128x48 Remington 870 receiver side panel with beveled blued steel, cross-pins & REM 870 rollmark."""
    for y in range(h):
        yn = y / max(1, h - 1)
        for x in range(w):
            c = _r870_blued(x, y, w, h, seed=401 if with_rollmark else 409)
            # Soft rounded top sheen & slight bottom AO
            c = _hue_shift_mul(c, 1.12 - yn * 0.24)
            # Subtle engraved vertical seam line near trigger group rear
            if x == int(w * 0.88):
                c = _hue_shift_mul(c, 0.84)
            # Soft edge bevel framing the receiver
            c = _apply_bevel(c, x, y, w, h, top_hi=1.22, bot_sh=0.72, side_hi=1.10, side_sh=0.78, bevel=3)
            buf[y * w + x] = c
    # Trigger-housing cross-pins (signature R870 silhouette!)
    R.pin(buf, w, h, w * 0.62, h * 0.78, r=2.6)
    R.pin(buf, w, h, w * 0.80, h * 0.78, r=2.1)
    if with_rollmark:
        # Subtle engraved silver-steel rollmark lettering on left receiver
        _draw_pixel_text(buf, w, h, "REM 870", 14, 14, _rgb(0xB4BFCE), shadow=_rgb(0x141820), scale=2, spacing=1)
        _draw_pixel_text(buf, w, h, "12 GA", 30, 29, _rgb(0x8E9BB0), shadow=_rgb(0x161B23), scale=1, spacing=2)


_paint_buf_swatch(R, "rollmark", 0, 10, 8, 13, lambda buf, w, h: _paint_r870_receiver_side(buf, w, h, True), picture=True)
_paint_buf_swatch(R, "receiver_r", 8, 10, 16, 13, lambda buf, w, h: _paint_r870_receiver_side(buf, w, h, False), picture=True)


def _paint_r870_receiver_top(buf, w, h):
    """Receiver top with subtle longitudinal anti-glare satin center (runs along u = width, v = z length)."""
    for y in range(h):
        for x in range(w):
            c = _r870_blued(x, y, w, h, seed=419, brighten=0.14)
            # Subtle longitudinal matting lines parallel to the bore (constant x)
            if 10 <= x <= w - 11 and x % 3 == 0:
                c = _hue_shift_mul(c, 0.90)
            c = _apply_bevel(c, x, y, w, h, top_hi=1.22, bot_sh=1.18, side_hi=1.08, side_sh=0.82, bevel=2)
            buf[y * w + x] = c


_paint_buf_swatch(R, "receiver_top", 0, 13, 8, 14, _paint_r870_receiver_top, picture=True)


def _paint_loading_port(buf, w, h):
    """Underside loading port with gleaming brushed-chrome shell lifter."""
    for y in range(h):
        for x in range(w):
            if 5 <= x <= w - 6 and 6 <= y <= h - 7:
                # Gleaming chrome carrier plate
                xn = (x - 5) / max(1, w - 11)
                yn = (y - 6) / max(1, h - 13)
                v = 0.55 + 0.35 * (1.0 - abs(xn - 0.35) * 1.4) + 0.12 * math.sin(yn * math.pi)
                c = _mix(_rgb(0x6C7480), _rgb(0xDFE6F0), v)
                # Signature Remington center V-groove shadow
                if abs(x - w // 2) <= 1 and y >= h // 2:
                    c = _mix(c, _rgb(0x303640), 0.7)
                if x in (5, w - 6) or y in (6, h - 7):
                    c = _rgb(0x464E59)
            else:
                c = _rgb(0x0B0D11)
            buf[y * w + x] = c


_paint_buf_swatch(R, "loading_port", 8, 13, 10, 16, _paint_loading_port, picture=True)


def _paint_pad_spacer_side(buf, w, h):
    """Classic Remington 870 thin ivory-white & black recoil-pad spacer trim (for east/west faces: u runs along z)."""
    for y in range(h):
        for x in range(w):
            buf[y * w + x] = _rgb(0xE2DCCF) if x < w // 2 else _rgb(0x141518)


def _paint_pad_spacer_top(buf, w, h):
    """Matching ivory-white & black spacer trim for up/down faces (v runs along z)."""
    for y in range(h):
        for x in range(w):
            buf[y * w + x] = _rgb(0xE2DCCF) if y < h // 2 else _rgb(0x141518)


_paint_buf_swatch(R, "pad_spacer", 10, 13, 12, 15, _paint_pad_spacer_side, picture=True)
_paint_buf_swatch(R, "pad_spacer_top", 10, 15, 12, 16, _paint_pad_spacer_top, picture=True)
_paint_buf_swatch(R, "barrel_top", 12, 13, 16, 14, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _r870_blued(x, y, w, h, seed=433, brighten=0.16))
    for y in range(h) for x in range(w)
])
R.save(TEX)

BX, BY = 8.0, 9.0          # bore axis
R_RECEIVER = (5.6, 15.0)   # receiver front and back
PUMP_TRAVEL = 3.6
R_GRIP = (8.0, 7.3, 16.4)      # the shooting hand round the wrist of the stock
R_SUPPORT = (8.0, 6.35, -2.6)  # the off hand under the fore-end
R_SIGHT = (8.0, 10.15, 14.2)   # the eye's line over the receiver to the bead


def r870_barrel():
    out = []
    R.rod(out, MUZZLE, R_RECEIVER[0] + 0.4, 0.55, "steel", cx=BX, cy=BY, name="barrel", caps=(True, False))
    R.sticker(out, BX - 0.42, BY - 0.42, MUZZLE - 0.03, BX + 0.42, BY + 0.42, MUZZLE - 0.02, "bore", "north")
    # Brass bead on a crisp low ramp near the muzzle.
    R.box(out, 7.84, 9.50, -15.52, 8.16, 9.72, -14.88, "steel_dark", name="bead_base")
    R.box(out, 7.84, 9.72, -15.40, 8.16, 10.04, -15.08, "brass", name="front_sight")
    R.box(out, 7.89, 9.68, -15.35, 8.11, 10.08, -15.13, "brass")
    # Magazine tube under the barrel with knurled cap, clamp tying it to the barrel, and barrel ring at the receiver.
    R.rod(out, -13.4, R_RECEIVER[0] + 0.4, 0.55, "steel", cx=BX, cy=7.7, name="magazine_tube", caps=(False, False))
    R.rod(out, -14.2, -13.4, 0.62, "mag_cap", cx=BX, cy=7.7, cap="steel_dark", name="magazine_cap")
    R.box(out, 7.75, 7.45, -14.25, 8.25, 7.95, -14.21, "steel_dark")
    # Clamp sits at (-13.0..-12.3, bottom 6.55) matching gen_attachments.py laser=(-13.1, 6.55)
    R.chamfered(out, 7.25, 6.95, -13.0, 8.75, 9.75, -12.3, 0.3, "steel_dark", name="barrel_clamp")
    R.box(out, 7.7, 6.55, -12.95, 8.3, 6.95, -12.35, "steel_dark")
    R.chamfered(out, 7.3, 7.0, 4.3, 8.7, 9.65, R_RECEIVER[0], 0.35, "steel", name="barrel_ring")
    return out


def r870_pump(travel):
    """The fore-end and its action bars, slid back by `travel`."""
    out = []
    # Smooth wood_v on diagonal corner bevels eliminates moire aliasing while preserving crisp corncob ribs!
    R.chamfered_clean(out, 6.85, 6.35, -7.6, 9.15, 8.55, 2.4, 0.55, "forend_v", bevel_mat="wood_u", cap="wood_end",
                      east="forend_u", west="forend_u", name="forend")
    # Crisp rounded rear collar lip where the fore-end narrows round the tube.
    R.chamfered_clean(out, 7.05, 6.55, 2.4, 8.95, 8.35, 2.9, 0.45, "wood_v", bevel_mat="wood_u", cap="wood_end",
                      east="wood_u", west="wood_u")
    for x0 in (7.12, 8.68):
        R.box(out, x0, 7.85, 2.9, x0 + 0.2, 8.15, 6.2, "steel_worn", name="action_bar")
    return move(out, dz=travel)


def r870_receiver(travel):
    out = []
    z0, z1 = R_RECEIVER
    # Top face stays at exact y=10.1 matching gen_attachments.py optic=(7.4, 10.1)
    R.chamfered_clean(out, 7.0, 6.7, z0, 9.0, 10.1, z1, 0.42, "steel", bevel_mat="steel", up="receiver_top",
                      cap="steel_dark", west="rollmark", east="receiver_r", name="receiver")
    # Ejection port on the right, with the gleaming brushed-chrome bolt riding back with the pump.
    R.sticker(out, 9.0, 8.65, 8.1, 9.03, 9.95, 11.5, "port_edge", "east")
    R.sticker(out, 9.0, 8.75, 8.2, 9.04, 9.85, 11.4, "chamber", "east")
    bolt_front = 8.4 + travel
    if bolt_front < 11.3:
        R.sticker(out, 9.0, 8.8, bolt_front, 9.05, 9.8, 11.4, "bolt", "east", name="bolt")
    # Loading port underneath, with gleaming chrome shell lifter.
    R.sticker(out, 7.3, 6.67, 6.0, 8.7, 6.7, 10.6, "loading_port", "down", name="loading_port")
    # Trigger plate, guard, trigger, cross-bolt safety and slide release.
    R.box(out, 7.3, 6.25, 9.9, 8.7, 6.7, 15.0, "black", name="trigger_plate")
    R.box(out, 7.65, 4.75, 10.6, 8.35, 5.1, 13.6, "black", name="trigger_guard")
    R.box(out, 7.65, 5.1, 10.25, 8.35, 6.25, 10.6, "black")
    R.box(out, 7.65, 5.1, 13.6, 8.35, 6.25, 14.0, "black")
    R.box(out, 7.84, 5.3, 11.5, 8.16, 6.25, 11.85, "steel_worn", rot=("x", -12, (8.0, 6.25, 11.7)), name="trigger")
    R.box(out, 6.9, 5.85, 13.55, 9.1, 6.2, 13.9, "steel_dark", name="safety")
    R.box(out, 6.86, 5.6, 9.5, 7.3, 6.15, 10.2, "steel_dark", name="slide_release")
    return out


def r870_stock():
    """Walnut stock, dropped smoothly at comb and heel, with classic spacer & ventilated rubber butt pad."""
    out = []
    # Wrist aligned flush with comb top to minimize step notch at the grip transition
    wrist = []
    R.chamfered(wrist, 7.12, 5.45, 14.7, 8.88, 9.85, 18.7, 0.58, "wood_v", cap="wood_end", east="wood_u", west="wood_u",
                name="stock_wrist")
    out += rotate(wrist, rx(13.5), (8.0, 9.85, 14.7))
    comb = []
    R.chamfered(comb, 7.0, 5.05, 17.2, 9.0, 9.25, 30.05, 0.58, "wood_v", cap="wood_end", east="wood_u", west="wood_u",
                name="stock_comb")
    out += rotate(comb, rx(5.0), (8.0, 9.25, 17.2))
    belly = []
    R.chamfered(belly, 7.04, 1.65, 17.4, 8.96, 5.65, 29.45, 0.56, "wood_v", cap="wood_end", east="wood_u", west="wood_u",
                name="stock_belly")
    out += rotate(belly, rx(14.7), (8.0, 1.65, 29.45))
    # Classic Remington thin ivory-white/black spacer trim between walnut stock and rubber buttpad
    R.chamfered_clean(out, 6.98, 1.40, 29.38, 9.02, 8.32, 29.58, 0.34, "pad_spacer", bevel_mat="black",
                      up="pad_spacer_top", down="pad_spacer_top", cap="black", name="butt_spacer")
    R.chamfered(out, 6.95, 1.35, 29.58, 9.05, 8.35, 30.95, 0.35, "rubber", cap="black", name="butt_pad")
    # Rear sling swivel matches gen_attachments.py sling=((..., ...), (26.4, 3.35))
    R.box(out, 7.75, 3.35, 26.0, 8.25, 3.75, 26.8, "steel_worn", rot=("x", 14.7, (8.0, 3.35, 26.4)), name="sling_swivel")
    return out


def r870(travel):
    return r870_barrel() + r870_pump(travel) + r870_receiver(travel) + r870_stock()


R_FRAMES = [r870(PUMP_TRAVEL * k / FRAMES) for k in range(FRAMES + 1)]
write_gun(R, "remington_870", R_FRAMES, R_GRIP, R_SUPPORT, R_SIGHT, 0.55, 0.33, (MUZZLE, BY),
          [("remington_870_receiver", r870_receiver(0) + r870_stock(), 0.52),
           ("remington_870_barrel", r870_barrel() + r870_pump(0), 0.5)])

# ============================================================================================================ SPAS-12

P = JappaKit("spas12", "item/spas12", seed=12, size=256, px_per_voxel=4.0)

# Dark anodized tactical slate palette (cool blue-grey undertones, crisp satin highlights)
S_ANO_DEEP = _rgb(0x16191E)
S_ANO_SHAD = _rgb(0x21262D)
S_ANO_MID  = _rgb(0x2E343D)
S_ANO_HI   = _rgb(0x464F5C)
S_ANO_SPEC = _rgb(0x636F80)

# Brushed titanium folding stock & heat-shield contrast palette
S_TI_DEEP = _rgb(0x3D444E)
S_TI_SHAD = _rgb(0x555E6B)
S_TI_MID  = _rgb(0x747F8E)
S_TI_HI   = _rgb(0x98A3B3)
S_TI_SPEC = _rgb(0xBCC6D4)


def _spas_metal(x, y, w, h, seed=501, titanium=False, brighten=0.0):
    brush = _fbm(x * 0.05, y * 0.30, seed, 3)
    macro = _fbm(x * 0.03, y * 0.08, seed + 41, 2)
    yn = y / max(1, h - 1)
    cyl = 1.0 - abs(yn - 0.34) * 0.90
    v = max(0.0, min(1.0, 0.30 + cyl * 0.28 + (brush - 0.5) * 0.28 + (macro - 0.5) * 0.14 + brighten))
    d, sh, m, hi, sp = (S_TI_DEEP, S_TI_SHAD, S_TI_MID, S_TI_HI, S_TI_SPEC) if titanium else (
        S_ANO_DEEP, S_ANO_SHAD, S_ANO_MID, S_ANO_HI, S_ANO_SPEC)
    if v < 0.26:
        return _mix(d, sh, v / 0.26)
    if v < 0.56:
        return _mix(sh, m, (v - 0.26) / 0.30)
    if v < 0.80:
        return _mix(m, hi, (v - 0.56) / 0.24)
    return _mix(hi, sp, (v - 0.80) / 0.20)


# Row 0..2: dark parkerized steel / anodized black / brushed chrome-steel
_paint_buf_swatch(P, "steel", 0, 0, 8, 2, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _spas_metal(x, y, w, h, seed=501, brighten=0.02))
    for y in range(h) for x in range(w)
])
_paint_buf_swatch(P, "steel_dark", 8, 0, 12, 2, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _spas_metal(x, y, w, h, seed=509, brighten=-0.22))
    for y in range(h) for x in range(w)
])
_paint_buf_swatch(P, "steel_worn", 12, 0, 16, 2, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _spas_metal(x, y, w, h, seed=517, titanium=True, brighten=0.14))
    for y in range(h) for x in range(w)
])

# Row 2..4: anodized aluminum receiver base / matte polymer / brushed titanium
_paint_buf_swatch(P, "alloy", 0, 2, 8, 4, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _spas_metal(x, y, w, h, seed=523, brighten=-0.04))
    for y in range(h) for x in range(w)
])
_paint_buf_swatch(P, "poly", 8, 2, 12, 4, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _mix(_rgb(0x16191D), _rgb(0x282D35),
                                    0.32 + 0.36 * _fbm(x * 0.14, y * 0.22, 531, 2)))
    for y in range(h) for x in range(w)
])
_paint_buf_swatch(P, "titanium", 12, 2, 16, 4, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _spas_metal(x, y, w, h, seed=541, titanium=True, brighten=0.06))
    for y in range(h) for x in range(w)
])


# Row 4..6: ribbed pump forend, refined grip checkering, port edge
def _paint_spas_ribs(buf, w, h, ribs_along_u=True):
    """Crisp matte tactical ribbed pump forend with deep molded grooves and top-lit ridge sheen."""
    n_ribs = 5
    lb = h if ribs_along_u else w
    period = lb / n_ribs
    for y in range(h):
        for x in range(w):
            b = y if ribs_along_u else x
            a = x if ribs_along_u else y
            phase = ((b + 0.5) % period) / period
            satin = (_fbm(a * 0.08, b * 0.16, 557, 2) - 0.5) * 0.08
            if phase < 0.22 or phase > 0.78:
                # Deep matte groove
                c = _rgb(0x0E1014)
            elif phase < 0.42:
                # Crisp lit upper ridge bevel
                c = _rgb(0x3A414C)
            else:
                c = _rgb(0x22262D)
            c = _hue_shift_mul(c, 1.0 + satin)
            buf[y * w + x] = _apply_bevel(c, x, y, w, h, top_hi=1.10, bot_sh=0.80, side_hi=1.08, side_sh=0.82, bevel=2)


_paint_buf_swatch(P, "ribs_u", 0, 4, 4, 6, lambda buf, w, h: _paint_spas_ribs(buf, w, h, ribs_along_u=False), picture=True)
_paint_buf_swatch(P, "ribs_v", 4, 4, 8, 6, lambda buf, w, h: _paint_spas_ribs(buf, w, h, ribs_along_u=True), picture=True)


def _paint_spas_checker(buf, w, h):
    """Refined low-contrast diamond grip stippling (classy matte polymer, NOT missing-texture checkerboard!)."""
    for y in range(h):
        for x in range(w):
            u = (x + y) % 4
            v = (x - y) % 4
            if u == 0 or v == 0:
                c = _rgb(0x13161A)
            elif u == 2 and v == 2:
                c = _rgb(0x303640)
            else:
                c = _rgb(0x20242B)
            buf[y * w + x] = c


_paint_buf_swatch(P, "checker", 8, 4, 12, 6, _paint_spas_checker)
_paint_buf_swatch(P, "port_edge", 12, 4, 16, 6, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _apply_bevel(
        _spas_metal(x, y, w, h, seed=571, titanium=True, brighten=0.02),
        x, y, w, h, top_hi=1.24, bot_sh=0.72, bevel=2))
    for y in range(h) for x in range(w)
], picture=True)


# Row 6..8: Perforated heat shield (aspect-matched so vent slots look razor sharp!)
def _paint_heat_shield(buf, w, h, along_u=True):
    """Crisp perforated metallic barrel heat shield with beveled ventilation holes."""
    la = w if along_u else h
    lb = h if along_u else w
    n_holes = 10
    step = la / n_holes
    for y in range(h):
        for x in range(w):
            c = _spas_metal(x, y, w, h, seed=587 if along_u else 593, titanium=False, brighten=0.14)
            c = _apply_bevel(c, x, y, w, h, top_hi=1.20, bot_sh=0.72, side_hi=1.08, side_sh=0.80, bevel=2)
            a = x if along_u else y
            b = y if along_u else x
            # Two staggered rows of crisp oval cooling slots matching real SPAS-12 barrel shroud
            for row, by_frac in enumerate((0.34, 0.68)):
                offset = 0.0 if row == 0 else step * 0.5
                slot_idx = math.floor((a - offset) / step)
                cx_a = (slot_idx + 0.5) * step + offset
                cy_b = lb * by_frac
                if cx_a < step * 0.4 or cx_a > la - step * 0.4:
                    continue
                ra = step * 0.24
                rb = lb * 0.14
                dx_n = (a - cx_a) / max(1.0, ra)
                dy_n = (b - cy_b) / max(1.0, rb)
                d = dx_n * dx_n + dy_n * dy_n
                if d <= 0.85:
                    # Deep dark barrel shadow inside slot
                    c = _rgb(0x07080B)
                elif d <= 1.35:
                    # Crisp beveled metallic lip: bright bottom edge, dark top inner shadow
                    c = _hue_shift_mul(c, 1.36 if dy_n > 0.0 else 0.62)
            buf[y * w + x] = c


_paint_buf_swatch(P, "perforated", 0, 6, 8, 8, lambda buf, w, h: _paint_heat_shield(buf, w, h, along_u=True), picture=True)
_paint_buf_swatch(P, "perforated_v", 8, 6, 10, 14, lambda buf, w, h: _paint_heat_shield(buf, w, h, along_u=False), picture=True)


def _paint_spas_rubber(buf, w, h):
    for y in range(h):
        for x in range(w):
            r = y % 6
            c = _rgb(0x0D0F12) if r == 0 else _rgb(0x272A31) if r == 1 else _rgb(0x181A1F)
            buf[y * w + x] = _apply_bevel(c, x, y, w, h, top_hi=1.18, bot_sh=0.72, bevel=2)


_paint_buf_swatch(P, "rubber", 10, 6, 14, 8, _paint_spas_rubber, picture=True)
_paint_buf_swatch(P, "bore", 14, 6, 16, 8, lambda buf, w, h: _paint_bore(buf, w, h, _rgb(0x30363F), _rgb(0x748092)),
                  picture=True)


# Row 8..10: Stamped brushed-titanium folding stock frame (exact 128x32 = 4:1; aspect clean for 3 long slots!)
def _paint_spas_stock_frame(buf, w, h):
    for y in range(h):
        for x in range(w):
            c = _spas_metal(x, y, w, h, seed=607, titanium=True, brighten=0.05)
            c = _apply_bevel(c, x, y, w, h, top_hi=1.24, bot_sh=0.68, side_hi=1.12, side_sh=0.74, bevel=3)
            buf[y * w + x] = c
    # 3 crisp machined lightening slots with recessed dark interiors & bright inner lower bevels
    for sx0, sx1 in ((14, 42), (50, 78), (86, 114)):
        sy0, sy1 = 8, h - 9
        for y in range(sy0 - 2, sy1 + 3):
            for x in range(sx0 - 2, sx1 + 3):
                if sx0 <= x <= sx1 and sy0 <= y <= sy1:
                    buf[y * w + x] = _rgb(0x0B0D11)
                elif sy0 - 2 <= y < sy0 and sx0 <= x <= sx1:
                    buf[y * w + x] = _hue_shift_mul(buf[y * w + x], 0.65)
                elif sy1 < y <= sy1 + 2 and sx0 <= x <= sx1:
                    buf[y * w + x] = _hue_shift_mul(buf[y * w + x], 1.32)
    # Tiny crisp titanium rivets near stock hinge & butt joint
    P.pin(buf, w, h, 7, h * 0.5, r=2.0, col_hi=_rgb(0xD6DFEB), col_mid=_rgb(0x8893A3))
    P.pin(buf, w, h, w - 8, h * 0.5, r=2.0, col_hi=_rgb(0xD6DFEB), col_mid=_rgb(0x8893A3))


_paint_buf_swatch(P, "stamped", 0, 8, 8, 10, _paint_spas_stock_frame, picture=True)
_paint_buf_swatch(P, "bolt", 10, 8, 14, 10, lambda buf, w, h: P.chrome_bolt(buf, w, h), picture=True)
_paint_buf_swatch(P, "chamber", 14, 8, 16, 10, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _mix(_rgb(0x050608), _rgb(0x1C2028),
                                    0.0 if (3 <= x <= w - 4 and 3 <= y <= h - 4) else 0.72))
    for y in range(h) for x in range(w)
], picture=True)


# Row 10..13: Bespoke SPAS-12 anodized receiver side panels with readable SPAS-12 rollmark!
def _paint_spas_receiver_side(buf, w, h, with_rollmark=True):
    for y in range(h):
        yn = y / max(1, h - 1)
        for x in range(w):
            c = _spas_metal(x, y, w, h, seed=619 if with_rollmark else 631, brighten=-0.02)
            c = _hue_shift_mul(c, 1.12 - yn * 0.24)
            # Crisp machined vertical groove separating trigger-group rear
            if x == int(w * 0.22) or x == int(w * 0.85):
                c = _hue_shift_mul(c, 0.78)
            c = _apply_bevel(c, x, y, w, h, top_hi=1.22, bot_sh=0.72, side_hi=1.10, side_sh=0.78, bevel=3)
            buf[y * w + x] = c
    # Signature SPAS-12 carrier latch / cross-pins
    P.pin(buf, w, h, w * 0.34, h * 0.76, r=2.3)
    P.pin(buf, w, h, w * 0.66, h * 0.78, r=2.0)
    if with_rollmark:
        # Clean, crisp readable SPAS-12 + FRANCHI lettering!
        _draw_pixel_text(buf, w, h, "SPAS-12", 18, 14, _rgb(0xC2CDD9), shadow=_rgb(0x0E1116), scale=2, spacing=1)
        _draw_pixel_text(buf, w, h, "FRANCHI", 32, 28, _rgb(0x8A97A8), shadow=_rgb(0x101319), scale=1, spacing=2)


_paint_buf_swatch(P, "rollmark", 0, 10, 8, 13, lambda buf, w, h: _paint_spas_receiver_side(buf, w, h, True), picture=True)
_paint_buf_swatch(P, "receiver_r", 10, 10, 16, 13, lambda buf, w, h: _paint_spas_receiver_side(buf, w, h, False), picture=True)


# Row 13..16: receiver top, aperture, glowing tritium, knurled mag cap, loading port, titanium frame top, red button
def _paint_spas_receiver_top(buf, w, h):
    for y in range(h):
        for x in range(w):
            c = _spas_metal(x, y, w, h, seed=641, brighten=0.10)
            # Subtle longitudinal matting parallel to the bore (constant x)
            if 10 <= x <= w - 11 and x % 3 == 0:
                c = _hue_shift_mul(c, 0.88)
            c = _apply_bevel(c, x, y, w, h, top_hi=1.22, bot_sh=1.18, side_hi=1.08, side_sh=0.80, bevel=2)
            buf[y * w + x] = c


_paint_buf_swatch(P, "receiver_top", 0, 13, 8, 14, _paint_spas_receiver_top, picture=True)


def _paint_spas_aperture(buf, w, h):
    cx, cy = (w - 1) * 0.5, (h - 1) * 0.5
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, y - cy) / (w * 0.5)
            if d < 0.38:
                buf[y * w + x] = _rgb(0x030405)
            elif d < 0.50:
                buf[y * w + x] = _rgb(0x4C5564)
            else:
                buf[y * w + x] = _apply_bevel(_rgb(0x222730), x, y, w, h, top_hi=1.18, bot_sh=0.72, bevel=2)


_paint_buf_swatch(P, "aperture", 10, 13, 12, 15, _paint_spas_aperture, picture=True)


def _paint_tritium(buf, w, h):
    """Glowing mint-lime tritium night-sight vial dot."""
    cx, cy = (w - 1) * 0.5, (h - 1) * 0.5
    for y in range(h):
        for x in range(w):
            d = math.hypot(x - cx, y - cy) / (w * 0.5)
            if d < 0.42:
                buf[y * w + x] = _mix(_rgb(0xE8FFF0), _rgb(0x6BFFB0), d / 0.42)
            elif d < 0.78:
                buf[y * w + x] = _mix(_rgb(0x6BFFB0), _rgb(0x1EAE6C), (d - 0.42) / 0.36)
            else:
                buf[y * w + x] = _rgb(0x143326)


_paint_buf_swatch(P, "tritium", 12, 13, 14, 15, _paint_tritium, picture=True)


def _paint_spas_mag_cap(buf, w, h):
    for y in range(h):
        for x in range(w):
            k = ((x // 2 + y // 2) % 2) ^ ((x // 2 - y // 2) % 2)
            base = _spas_metal(x, y, w, h, seed=653, titanium=True, brighten=-0.04)
            c = _hue_shift_mul(base, 1.18 if k else 0.74)
            if y < 3 or y >= h - 3:
                c = _hue_shift_mul(base, 1.24 if y < 3 else 0.70)
            buf[y * w + x] = c


_paint_buf_swatch(P, "mag_cap", 14, 13, 16, 15, _paint_spas_mag_cap)
_paint_buf_swatch(P, "loading_port", 0, 14, 4, 16, _paint_loading_port, picture=True)


def _paint_ti_top(buf, w, h):
    for y in range(h):
        for x in range(w):
            c = _spas_metal(x, y, w, h, seed=661, titanium=True, brighten=0.10)
            buf[y * w + x] = _apply_bevel(c, x, y, w, h, top_hi=1.22, bot_sh=1.12, side_hi=1.08, side_sh=0.80, bevel=2)


_paint_buf_swatch(P, "titanium_top", 4, 14, 8, 16, _paint_ti_top, picture=True)
_paint_buf_swatch(P, "red", 8, 14, 10, 16, lambda buf, w, h: [
    buf.__setitem__(y * w + x, _apply_bevel(
        _mix(_rgb(0xB82518), _rgb(0xEE5844), max(0.0, 1.0 - y / max(1, h - 1))),
        x, y, w, h, top_hi=1.22, bot_sh=0.72, bevel=2, cool_shadow=False))
    for y in range(h) for x in range(w)
], picture=True)
P.save(TEX)

SBY = 9.2
S_RECEIVER = (4.5, 15.6)
SPAS_TRAVEL = 3.0
S_GRIP = (8.0, 4.9, 15.2)
S_SUPPORT = (8.0, 5.95, -3.0)
S_SIGHT = (8.0, 11.4, 14.1)


def spas_barrel():
    out = []
    P.rod(out, MUZZLE, S_RECEIVER[0] + 0.4, 0.62, "steel", cx=BX, cy=SBY, name="barrel", caps=(True, False))
    P.sticker(out, BX - 0.48, SBY - 0.48, MUZZLE - 0.03, BX + 0.48, SBY + 0.48, MUZZLE - 0.02, "bore", "north")
    # Hooded front sight post with glowing tritium dot (all elements named front_sight* so optic hides them cleanly).
    P.box(out, 7.5, 9.75, -14.7, 8.5, 10.3, -13.75, "steel_dark", name="front_sight_base")
    P.box(out, 7.9, 10.3, -14.3, 8.1, 11.4, -13.9, "steel_dark", name="front_sight")
    P.sticker(out, 7.91, 11.08, -13.9, 8.09, 11.26, -13.87, "tritium", "south", emit=True, name="front_sight")
    for x0 in (7.3, 8.45):
        P.box(out, x0, 9.9, -14.5, x0 + 0.25, 11.6, -13.7, "steel_dark", name="front_sight_ear")
    # Magazine tube, knurled cap with sling loop, and clamp tying it to the barrel.
    P.rod(out, -14.0, S_RECEIVER[0] + 0.4, 0.62, "steel", cx=BX, cy=7.6, name="magazine_tube", caps=(False, False))
    P.rod(out, -15.2, -14.0, 0.7, "mag_cap", cx=BX, cy=7.6, cap="steel_dark", name="magazine_cap")
    # Sling loop bottom matches gen_attachments.py sling=((-14.6, 6.3), ...)
    P.box(out, 7.75, 6.3, -15.0, 8.25, 6.75, -14.2, "steel_dark", name="sling_loop")
    # Clamp matches gen_attachments.py laser=(-12.85, 6.95)
    P.chamfered(out, 7.2, 6.75, -13.6, 8.8, 10.0, -12.9, 0.3, "steel_dark", name="barrel_clamp")
    # The perforated metallic heat shield over the barrel: top five-eighths of an octagonal sleeve.
    z0, z1, r, t = -7.0, 4.3, 1.08, 0.12
    half = r * math.tan(math.pi / 8)
    shield = []
    P.box(shield, BX - half, SBY + r, z0, BX + half, SBY + r + t, z1, "perforated_v", north="steel_dark", south="steel_dark",
          name="heat_shield")
    for side in (-1, 1):
        diag = []
        P.box(diag, BX - half, SBY + r, z0 + 0.01, BX + half, SBY + r + t, z1 - 0.01, "perforated_v", north="steel_dark",
              south="steel_dark")
        shield += rotate(diag, rz(45 * side), (BX, SBY, z0))
        x0 = BX + side * r
        P.box(shield, x0, SBY - half - 0.35, z0 + 0.02, x0 + side * t, SBY + half, z1 - 0.02, "perforated", north="steel_dark",
              south="steel_dark")
    out += shield
    return out


def spas_pump(travel):
    out = []
    # Smooth polymer diagonal bevels eliminate moire aliasing on the ribbed pump forend!
    P.chamfered_clean(out, 6.55, 5.95, -7.8, 9.45, 8.95, 1.6, 0.7, "ribs_u", bevel_mat="poly", cap="poly",
                      east="ribs_v", west="ribs_v", name="forend")
    # Tapered nose and crisp red pump/semi selector button under it.
    P.chamfered(out, 6.85, 6.25, -8.4, 9.15, 8.65, -7.8, 0.6, "poly", name="forend_nose")
    P.box(out, 7.55, 5.7, -7.3, 8.45, 5.95, -5.9, "red", name="mode_button")
    P.box(out, 7.4, 5.75, -7.45, 8.6, 5.95, -7.3, "poly")
    for x0 in (7.0, 8.8):
        P.box(out, x0, 7.75, 1.6, x0 + 0.2, 8.1, 5.2, "steel_worn", name="action_bar")
    return move(out, dz=travel)


def spas_receiver(travel):
    out = []
    z0, z1 = S_RECEIVER
    # Top face stays at exact y=10.6 matching gen_attachments.py optic=(7.5, 10.6)
    P.chamfered(out, 6.95, 6.5, z0, 9.05, 10.6, z1, 0.5, "alloy", up="receiver_top",
                west="rollmark", east="receiver_r", name="receiver")
    P.sticker(out, 9.05, 8.5, 6.6, 9.08, 9.95, 10.4, "port_edge", "east")
    P.sticker(out, 9.05, 8.6, 6.7, 9.09, 9.85, 10.3, "chamber", "east")
    bolt_front = 6.9 + travel
    if bolt_front < 10.2:
        P.sticker(out, 9.05, 8.65, bolt_front, 9.1, 9.8, 10.3, "bolt", "east", name="bolt")
    P.sticker(out, 7.3, 6.47, 5.0, 8.7, 6.5, 9.6, "loading_port", "down", name="loading_port")
    # Rear sight: an aperture between two protective ears, flanked by glowing tritium night-sight dots.
    P.box(out, 7.35, 10.6, 13.0, 8.65, 11.0, 15.1, "steel_dark", name="rear_sight_base")
    P.box(out, 7.7, 11.0, 13.9, 8.3, 11.75, 14.2, "steel_dark", name="rear_sight")
    P.sticker(out, 7.8, 11.15, 14.2, 8.2, 11.6, 14.22, "aperture", "south", name="rear_sight_aperture")
    # Twin glowing tritium dots flanking the aperture (named "rear_sight" so optic strips them automatically!)
    for tx in (7.71, 8.19):
        P.sticker(out, tx, 11.31, 14.20, tx + 0.10, 11.43, 14.24, "tritium", "south", emit=True, name="rear_sight")
    for x0 in (7.25, 8.45):
        P.box(out, x0, 11.0, 13.2, x0 + 0.3, 11.95, 14.9, "steel_dark", name="rear_sight_ear")
    # Trigger guard, trigger and cross-bolt safety.
    P.box(out, 7.65, 4.4, 10.7, 8.35, 4.75, 13.7, "poly", name="trigger_guard")
    P.box(out, 7.65, 4.75, 10.7, 8.35, 6.5, 11.05, "poly")
    P.box(out, 7.84, 4.95, 11.9, 8.16, 6.5, 12.25, "steel_worn", rot=("x", -10, (8.0, 6.5, 12.0)), name="trigger")
    P.box(out, 6.85, 5.9, 10.15, 9.15, 6.25, 10.5, "steel_dark", name="safety")
    # Pistol grip, raked back with refined fine diamond stippling.
    grip = []
    P.chamfered(grip, 7.15, 2.3, 13.6, 8.85, 6.6, 15.9, 0.45, "checker", cap="poly", name="pistol_grip")
    P.box(grip, 7.1, 2.1, 13.5, 8.9, 2.4, 16.0, "poly")
    out += rotate([e for e in grip], rx(-16), (8.0, 6.6, 14.7))
    return out


def spas_stock():
    """The top-folding stock, unfolded: brushed-titanium stamped frame off a hinge, ribbed rubber butt plate, and arm hook."""
    out = []
    P.box(out, 7.15, 8.9, S_RECEIVER[1] - 0.1, 8.85, 10.15, 16.6, "steel_dark", name="stock_hinge")
    P.rod(out, 15.7, 16.5, 0.38, "steel_worn", cx=9.0, cy=9.5)
    for x0 in (7.1, 8.7):
        P.box(out, x0, 8.2, 16.4, x0 + 0.2, 9.75, 28.8, "stamped", north="titanium", south="titanium",
              up="titanium_top", down="titanium", name="stock_frame")
    P.box(out, 7.1, 9.75, 16.4, 8.9, 9.95, 28.8, "titanium_top", name="stock_top")
    P.chamfered(out, 6.9, 4.0, 28.6, 9.1, 10.0, 29.4, 0.3, "rubber", cap="poly", name="butt_plate")
    hook = []
    P.box(hook, 7.55, 3.55, 25.4, 8.45, 4.1, 28.7, "titanium", name="stock_hook")
    out += rotate(hook, rx(-12), (8.0, 4.0, 28.7))
    tip = []
    P.box(tip, 7.55, 3.9, 25.0, 8.45, 5.0, 25.5, "titanium")
    out += rotate(tip, rx(-12), (8.0, 4.0, 28.7))
    return out


def spas(travel):
    return spas_barrel() + spas_pump(travel) + spas_receiver(travel) + spas_stock()


S_FRAMES = [spas(SPAS_TRAVEL * k / FRAMES) for k in range(FRAMES + 1)]
write_gun(P, "spas12", S_FRAMES, S_GRIP, S_SUPPORT, S_SIGHT, 0.53, 0.32, (MUZZLE, SBY),
          [("spas12_receiver", spas_receiver(0) + spas_stock(), 0.5),
           ("spas12_barrel", spas_barrel() + spas_pump(0), 0.5)])
FLASH.save(TEX)

# ============================================================================================================ shells

H = Kit("shell_12g", "item/shell_12g", seed=1212, size=32)
H.swatch("brass", 0, 0, 4, 4, lambda x, y, w, h: H.rgb(0xF2D27C if y == 0 else 0xCFA448, jitter=5))
H.swatch("brass_end", 4, 0, 8, 4, lambda x, y, w, h: H.rgb(0x9A7A30 if math.hypot(x - 3.5, y - 3.5) < 1.4 else 0xD8B055), picture=True)
H.swatch("red", 8, 0, 12, 4, lambda x, y, w, h: H.rgb(0xB82A20 if y > 0 else 0xD8483A, jitter=4))
H.swatch("green", 12, 0, 16, 4, lambda x, y, w, h: H.rgb(0x2F6E3A if y > 0 else 0x45904F, jitter=4))
H.swatch("crimp_red", 0, 4, 4, 8, lambda x, y, w, h: H.rgb(
    0x6A140F if (int(math.degrees(math.atan2(y - 3.5, x - 3.5)) // 60) % 2) else 0xA82A20), picture=True)
H.swatch("slug_end", 4, 4, 8, 8, lambda x, y, w, h: H.rgb(0x8C9094 if math.hypot(x - 3.5, y - 3.5) < 2.6 else 0x2F6E3A), picture=True)
H.swatch("hull_open", 8, 4, 12, 8, lambda x, y, w, h: H.rgb(0x1A0806 if math.hypot(x - 3.5, y - 3.5) < 2.6 else 0x7A1C15), picture=True)
H.swatch("hull_open_green", 12, 4, 16, 8, lambda x, y, w, h: H.rgb(0x07140A if math.hypot(x - 3.5, y - 3.5) < 2.6 else 0x23502B), picture=True)
H.save(TEX)


def shell(hull, front, spent=False):
    """A 12 gauge shell lying along z, centred on (8, 8, 8): crimped (or fired open) hull toward -z, brass head behind."""
    out = []
    z0 = 6.35 - (0.25 if spent else 0.0)
    H.rod(out, z0, 9.0, 0.42, hull, name="hull", caps=(False, False))
    H.sticker(out, 7.58, 7.58, z0 - 0.01, 8.42, 8.42, z0, front, "north")
    H.rod(out, 9.0, 9.5, 0.44, "brass", name="head", caps=(False, False))
    H.rod(out, 9.5, 9.62, 0.48, "brass", cap="brass_end", name="rim")
    if spent:
        # The fired crimp opens out into a short flare.
        H.rod(out, z0, z0 + 0.25, 0.46, hull, caps=(False, False))
    return out


SHELL_DISPLAYS = {
    "gui": display([0, -90, 45], centred([0, -90, 45], 2.6, (8, 8, 8)), 2.6),
    "ground": display([0, 0, 0], centred([0, 0, 0], 1.0, (8, 8, 8), 2.0), 1.0),
    "fixed": display([0, -90, 45], centred([0, -90, 45], 2.6, (8, 8, 8)), 2.6),
    "thirdperson_righthand": display([0, 90, -30], centred([0, 90, -30], 1.0, (8, 8, 8), 2.0), 1.0),
    "firstperson_righthand": display([0, 90, -30], centred([0, 90, -30], 1.0, (8, 8, 8), 3.0), 1.0),
}
for name, hull, front, opened in (("shell_12g_buckshot", "red", "crimp_red", "hull_open"),
                                  ("shell_12g_slug", "green", "slug_end", "hull_open_green")):
    for variant, elements in (("3d", shell(hull, front)), ("spent", shell(hull, opened, spent=True))):
        check(f"{name}_{variant}", elements)
        write(os.path.join(MODELS, f"{name}_{variant}.json"), model(H, elements, SHELL_DISPLAYS))
        # An item model definition of its own, for stacks the client renders with the item_model component.
        write(os.path.join(ITEMS, f"{name}_{variant}.json"), {"model": ref(f"{name}_{variant}")})


def shell_sprite(name, hull, hull_dark, hull_hi, front):
    """The inventory sprite: a shell on the diagonal, brass head at the lower left."""
    pal = {"b": H.rgb(0xCFA448), "B": H.rgb(0xF2D27C), "d": H.rgb(0x8C6A28), "h": H.rgb(hull), "H": H.rgb(hull_hi),
           "k": H.rgb(hull_dark), "f": H.rgb(front), "o": H.rgb(0x1A1A1A, 120)}
    rows = [
        "................",
        "................",
        "...........kff..",
        "..........khHfk.",
        ".........khHhk..",
        "........khHhk...",
        ".......khHhk....",
        "......khHhk.....",
        ".....khHhk......",
        "....dbBbk.......",
        "...dbBbd........",
        "..dbBbd.........",
        "..dbbd..........",
        "...dd...........",
        "................",
        "................",
    ]
    sprite(os.path.join(TEX, f"item/{name}.png"), rows, pal)
    write(os.path.join(MODELS, name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "tomyen:item/" + name}})
    write(os.path.join(ITEMS, name + ".json"), {"model": ref(name)})


shell_sprite("shell_12g_buckshot", 0xB82A20, 0x7A1C15, 0xE05A4C, 0x8E1E16)
shell_sprite("shell_12g_slug", 0x2F6E3A, 0x1E4826, 0x5AA866, 0x9A9EA2)
print("shotguns done")
