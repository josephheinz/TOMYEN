"""Generates all textures and verifies geometry/UVs for Tier 1 Boss: The Scrap King (tomyen:scrap_king).

Outputs:
  - src/main/resources/assets/tomyen/textures/entity/boss/scrap_king.png          (128x128 Jappa entity atlas)
  - src/main/resources/assets/tomyen/textures/entity/boss/scrap_king_glow.png     (128x128 emissive eyes & furnace)
  - src/main/resources/assets/tomyen/textures/item/scrap_king_crown_trophy.png    (16x16 Jappa trophy sprite)
  - src/main/resources/assets/tomyen/textures/item/scrap_king_spawn_egg.png       (16x16 Jappa spawn egg sprite)

Also checks:
  - Zero UV overlaps and full 128x128 containment for every texOffs(u, v) in ScrapKingModel
  - Zero z-fighting via tools/coplanar.py across rest and animated poses
  - Optional --preview PATH renders a multi-view 3D textured inspection sheet + zoomed sprites.

Usage:
  python tools/sprites/build_scrap_king_tex.py [--preview build/scrap_king_preview.png]
"""
import math
import os
import struct
import sys
import zlib

ROOT = os.path.normpath(os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", ".."))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen")
TEX = os.path.join(ASSETS, "textures")
sys.path.insert(0, os.path.join(ROOT, "tools"))

from coplanar import Face, fights  # noqa: E402

TEX_W, TEX_H = 128, 128
GROUND = 24.0
CLEAR = (0, 0, 0, 0)


# --------------------------------------------------------------------------- PNG I/O & Canvas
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


def rgba(c, a=255):
    return (max(0, min(255, int(c[0]))), max(0, min(255, int(c[1]))), max(0, min(255, int(c[2]))), a)


def lerp(a, b, t):
    t = max(0.0, min(1.0, t))
    return (
        int(round(a[0] + (b[0] - a[0]) * t)),
        int(round(a[1] + (b[1] - a[1]) * t)),
        int(round(a[2] + (b[2] - a[2]) * t)),
    )


def shade(c, k):
    return (
        max(0, min(255, int(round(c[0] * k)))),
        max(0, min(255, int(round(c[1] * k)))),
        max(0, min(255, int(round(c[2] * k)))),
    )


def hash2(x, y, seed=0):
    n = (int(x) * 374761393 + int(y) * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


class Canvas:
    def __init__(self, w, h, bg=CLEAR):
        self.w, self.h = w, h
        self.px = [bg] * (w * h)

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = c

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y * self.w + x]
        return CLEAR

    def save(self, abs_path):
        write_png(abs_path, self.w, self.h, self.px)


# --------------------------------------------------------------------------- Model Definition (matches ScrapKingModel.java)
# Every UV entry: key -> (u, v, dx, dy, dz)
UV_BOXES = {
    "chest":            (0,   0,  18, 13, 11),  # 58x24 -> x 0..58,   y 0..24
    "waist":            (58,  0,  12,  4,  8),  # 40x12 -> x 58..98,  y 0..12
    "furnace_box":      (98,  0,  10,  7,  2),  # 24x9  -> x 98..122, y 0..9
    "furnace_bar":      (122, 0,   1,  7,  1),  # 4x8   -> x 122..126,y 0..8
    "furnace_lip":      (58,  12, 11,  1,  3),  # 28x4  -> x 58..86,  y 12..16
    "visor_grill":      (86,  12,  6,  4,  1),  # 14x5  -> x 86..100, y 12..17
    "crown_gear":       (100, 12,  5,  5,  1),  # 12x6  -> x 100..112,y 12..18
    "chest_gear":       (112, 12,  3,  3,  1),  # 8x4   -> x 112..120,y 12..16
    "wrench_shaft":     (120, 12,  1,  3,  1),  # 4x4   -> x 120..124,y 12..16
    "visor_brow":       (58,  16, 11,  2,  1),  # 24x3  -> x 58..82,  y 16..19
    "wrench_jaw":       (82,  18,  3,  2,  1),  # 8x3   -> x 82..90,  y 18..21
    "wrench_prong":     (90,  18,  1,  1,  1),  # 4x2   -> x 90..94,  y 18..20
    "head":             (0,   24, 10,  9, 10),  # 40x19 -> x 0..40,   y 24..43
    "crown_band":       (40,  24, 11,  3, 11),  # 44x14 -> x 40..84,  y 24..38
    "exhaust_base":     (84,  24,  4,  6,  3),  # 14x9  -> x 84..98,  y 24..33
    "exhaust_pipe":     (98,  24,  2,  7,  2),  # 8x9   -> x 98..106, y 24..33
    "exhaust_cap":      (106, 24,  3,  2,  3),  # 12x5  -> x 106..118,y 24..29
    "crown_spike":      (118, 24,  2,  3,  1),  # 6x4   -> x 118..124,y 24..28
    "pauldron_right":   (0,   44,  7,  7,  8),  # 30x15 -> x 0..30,   y 44..59
    "pauldron_left":    (30,  44,  7,  7,  7),  # 28x14 -> x 30..58,  y 44..58
    "shoulder_gear":    (58,  44,  2,  4,  4),  # 12x8  -> x 58..70,  y 44..52
    "upper_arm":        (70,  44,  5,  7,  5),  # 20x12 -> x 70..90,  y 44..56
    "forearm":          (90,  44,  6,  8,  6),  # 24x14 -> x 90..114, y 44..58
    "fist":             (0,   60,  5,  5,  5),  # 20x10 -> x 0..20,   y 60..70
    "leg_thigh":        (20,  60,  6,  6,  6),  # 24x12 -> x 20..44,  y 60..72
    "leg_shin":         (44,  60,  6,  6,  7),  # 26x13 -> x 44..70,  y 60..73
    "knee_plate":       (70,  60,  4,  3,  1),  # 10x4  -> x 70..80,  y 60..64
    "mallet_handle":    (0,   74,  2,  2, 16),  # 36x18 -> x 0..36,   y 74..92
    "mallet_pommel":    (36,  74,  3,  3,  2),  # 10x5  -> x 36..46,  y 74..79
    "mallet_core":      (46,  74,  7,  9,  7),  # 28x16 -> x 46..74,  y 74..90
    "mallet_rim":       (74,  74,  8,  2,  8),  # 32x10 -> x 74..106, y 74..84
}


def verify_uv_layout():
    occupied = {}
    for key, (u, v, dx, dy, dz) in UV_BOXES.items():
        w = 2 * (dz + dx)
        h = dz + dy
        assert u >= 0 and v >= 0 and u + w <= TEX_W and v + h <= TEX_H, (
            f"UV out of bounds for {key}: ({u},{v}) size ({w},{h}) exceeds {TEX_W}x{TEX_H}"
        )
        # Check actual used face sub-rectangles (MC box UV leaves two dz x dz corners unused, still check full bbox!)
        for yy in range(v, v + h):
            for xx in range(u, u + w):
                if (xx, yy) in occupied:
                    raise AssertionError(f"UV overlap at ({xx},{yy}) between {occupied[(xx, yy)]} and {key}")
                occupied[(xx, yy)] = key
    print(f"[OK] UV layout verified: {len(UV_BOXES)} box regions packed cleanly in {TEX_W}x{TEX_H} with 0 overlaps.")


# Parts: (name, parent, pivot, rot, cubes[(key, frm, size)])
PARTS = [
    ("body", None, (0.0, 12.0, 0.0), (0.0, 0.0, 0.0), [
        ("waist",        (-6.0, -4.0, -4.0),      (12, 4, 8)),
        ("chest",        (-9.0, -17.0, -5.5),     (18, 13, 11)),
        ("furnace_box",  (-5.0, -12.5, -7.25),    (10, 7, 2)),
        ("furnace_lip",  (-5.5, -13.5, -7.75),    (11, 1, 3)),
        ("furnace_lip",  (-5.5, -5.5, -7.75),     (11, 1, 3)),
        ("furnace_bar",  (-3.75, -12.5, -8.25),   (1, 7, 1)),
        ("furnace_bar",  (-1.5, -12.5, -8.25),    (1, 7, 1)),
        ("furnace_bar",  (0.5, -12.5, -8.25),     (1, 7, 1)),
        ("furnace_bar",  (2.75, -12.5, -8.25),    (1, 7, 1)),
        ("chest_gear",   (-7.75, -16.25, -6.25),  (3, 3, 1)),
        ("chest_gear",   (4.75, -16.25, -6.25),   (3, 3, 1)),
        ("exhaust_base", (2.5, -15.5, 5.0),       (4, 6, 3)),
        ("exhaust_pipe", (3.5, -22.5, 5.5),       (2, 7, 2)),
        ("exhaust_cap",  (3.0, -24.0, 6.0),       (3, 2, 3)),
    ]),
    ("head", "body", (0.0, -17.0, -0.5), (0.0, 0.0, 0.0), [
        ("head",         (-5.0, -9.0, -5.0),      (10, 9, 10)),
        ("visor_brow",   (-5.5, -8.75, -5.75),    (11, 2, 1)),
        ("visor_grill",  (-3.0, -3.75, -5.75),    (6, 4, 1)),
        ("crown_band",   (-5.5, -12.0, -5.5),     (11, 3, 11)),
        ("crown_gear",   (-2.5, -14.5, -6.25),    (5, 5, 1)),
        ("crown_spike",  (-5.25, -14.25, -5.25),  (2, 3, 1)),
        ("crown_spike",  (3.25, -14.25, -5.25),   (2, 3, 1)),
        ("crown_spike",  (-4.5, -14.25, 4.25),    (2, 3, 1)),
        ("crown_spike",  (2.5, -14.25, 4.25),     (2, 3, 1)),
    ]),
    ("crown_wrench", "head", (4.5, -10.5, -2.0), (0.0, 0.0, 0.52), [
        ("wrench_shaft", (-0.5, -3.0, -0.5),      (1, 3, 1)),
        ("wrench_jaw",   (-1.5, -5.0, -0.75),     (3, 2, 1)),
        ("wrench_prong", (-1.5, -6.0, -0.5),      (1, 1, 1)),
        ("wrench_prong", (0.5, -6.0, -0.5),       (1, 1, 1)),
    ]),
    ("right_arm", "body", (-12.5, -14.0, 0.0), (0.0, 0.0, 0.08), [
        ("pauldron_right", (-3.75, -3.75, -4.0),  (7, 7, 8)),
        ("upper_arm",      (-2.5, 3.0, -2.5),     (5, 7, 5)),
        ("forearm",        (-3.0, 9.5, -3.0),     (6, 8, 6)),
        ("fist",           (-2.5, 17.0, -2.5),    (5, 5, 5)),
    ]),
    ("mallet", "right_arm", (0.0, 19.5, 0.0), (-0.36, 0.0, 0.0), [
        ("mallet_handle", (-1.0, -1.0, -13.5),    (2, 2, 16)),
        ("mallet_pommel", (-1.5, -1.5, 2.0),      (3, 3, 2)),
        ("mallet_core",   (-3.5, -4.5, -17.5),    (7, 9, 7)),
        ("mallet_rim",    (-4.0, -6.0, -18.0),    (8, 2, 8)),
        ("mallet_rim",    (-4.0, 4.0, -18.0),     (8, 2, 8)),
    ]),
    ("left_arm", "body", (12.5, -14.0, 0.0), (0.0, 0.0, -0.08), [
        ("pauldron_left", (-3.25, -3.5, -3.5),    (7, 7, 7)),
        ("shoulder_gear", (3.5, -2.0, -2.0),      (2, 4, 4)),
        ("upper_arm",     (-2.5, 3.0, -2.5),      (5, 7, 5)),
        ("forearm",       (-3.0, 9.5, -3.0),      (6, 8, 6)),
        ("fist",          (-2.5, 17.0, -2.5),     (5, 5, 5)),
    ]),
    ("right_leg", None, (-5.0, 12.0, 0.0), (0.0, 0.0, 0.0), [
        ("leg_thigh",  (-3.0, 0.0, -3.0),         (6, 6, 6)),
        ("knee_plate", (-2.0, 4.0, -3.75),        (4, 3, 1)),
        ("leg_shin",   (-3.0, 6.0, -4.0),         (6, 6, 7)),
    ]),
    ("left_leg", None, (5.0, 12.0, 0.0), (0.0, 0.0, 0.0), [
        ("leg_thigh",  (-3.0, 0.0, -3.0),         (6, 6, 6)),
        ("knee_plate", (-2.0, 4.0, -3.75),        (4, 3, 1)),
        ("leg_shin",   (-3.0, 6.0, -4.0),         (6, 6, 7)),
    ]),
]


# --------------------------------------------------------------------------- 3D Math & Z-Fight Check
IDENT = [[1, 0, 0], [0, 1, 0], [0, 0, 1]]


def mul(a, b):
    return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]


def apply(m, v):
    return (
        m[0][0] * v[0] + m[0][1] * v[1] + m[0][2] * v[2],
        m[1][0] * v[0] + m[1][1] * v[1] + m[1][2] * v[2],
        m[2][0] * v[0] + m[2][1] * v[1] + m[2][2] * v[2],
    )


def rot_matrix(rx, ry, rz):
    cx, sx, cy, sy, cz, sz = math.cos(rx), math.sin(rx), math.cos(ry), math.sin(ry), math.cos(rz), math.sin(rz)
    Rx = [[1, 0, 0], [0, cx, -sx], [0, sx, cx]]
    Ry = [[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]
    Rz = [[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]
    return mul(Rz, mul(Ry, Rx))


def cube_faces(m, o, u, v, frm, size):
    w, h, d = size
    x0, y0, z0 = frm
    x1, y1, z1 = x0 + w, y0 + h, z0 + d
    P = lambda x, y, z: tuple(o[i] + apply(m, (x, y, z))[i] for i in range(3))
    t0, t1, t2, t3 = P(x0, y0, z0), P(x1, y0, z0), P(x1, y1, z0), P(x0, y1, z0)
    l0, l1, l2, l3 = P(x0, y0, z1), P(x1, y0, z1), P(x1, y1, z1), P(x0, y1, z1)
    u0, u1, u2, u22, u3, u4 = u, u + d, u + d + w, u + d + w + w, u + d + w + d, u + d + w + d + w
    v0, v1, v2 = v, v + d, v + d + h
    # Note: in MC model space Y is down, so y0 is top ("top"), y1 is bottom ("bottom"), z0 is front ("front")
    polys = [
        ([l1, l0, t0, t1], (u1, v0, u2, v1), "top"),
        ([t2, t3, l3, l2], (u2, v1, u22, v0), "bottom"),
        ([t0, l0, l3, t3], (u0, v1, u1, v2), "right"),
        ([t1, t0, t3, t2], (u1, v1, u2, v2), "front"),
        ([l1, t1, t2, l2], (u2, v1, u3, v2), "left"),
        ([l0, l1, l2, l3], (u3, v1, u4, v2), "back"),
    ]
    return polys


def build_pose(overrides=None):
    overrides = overrides or {}
    p = {}
    for name, parent, pivot, rot, _ in PARTS:
        r = list(rot)
        pv = list(pivot)
        if name in overrides:
            dr = overrides[name].get("rot", (0, 0, 0))
            dp = overrides[name].get("pivot", (0, 0, 0))
            r = [r[i] + dr[i] for i in range(3)]
            pv = [pv[i] + dp[i] for i in range(3)]
        p[name] = {"parent": parent, "pivot": tuple(pv), "rot": tuple(r)}
    return p


def placed_cubes(pose_map):
    children = {}
    cubes = {}
    for name, parent, _, _, c in PARTS:
        children.setdefault(parent or "root", []).append(name)
        cubes[name] = c
    out = []

    def walk(name, m, o):
        for ch in children.get(name, []):
            e = pose_map[ch]
            no = tuple(o[i] + apply(m, e["pivot"])[i] for i in range(3))
            nm = mul(m, rot_matrix(*e["rot"]))
            for idx, (key, frm, size) in enumerate(cubes[ch]):
                out.append((ch, idx, key, frm, size, nm, no))
            walk(ch, nm, no)

    walk("root", IDENT, (0.0, 0.0, 0.0))
    return out


def verify_zfighting():
    test_poses = [
        ("rest", {}),
        ("walk", {"right_leg": {"rot": (0.45, 0, 0)}, "left_leg": {"rot": (-0.45, 0, 0)},
                  "right_arm": {"rot": (-0.35, 0, 0)}, "left_arm": {"rot": (0.35, 0, 0)}}),
        ("smash_raise", {"body": {"rot": (-0.2, 0, 0)}, "right_arm": {"rot": (-2.4, 0, 0.15)}}),
        ("smash_hit", {"body": {"rot": (0.3, 0, 0)}, "right_arm": {"rot": (0.5, 0, 0)}}),
        ("spin", {"body": {"rot": (0.1, 1.4, 0)}, "right_arm": {"rot": (-1.3, 0, 0.6)}, "left_arm": {"rot": (-0.4, 0, -0.7)}}),
    ]
    total_hits = 0
    for label, ov in test_poses:
        pm = build_pose(ov)
        fcs = []
        for part, idx, key, frm, size, m, o in placed_cubes(pm):
            u, v, _, _, _ = UV_BOXES[key]
            centre = tuple(o[i] + apply(m, tuple(frm[j] + size[j] / 2.0 for j in range(3)))[i] for i in range(3))
            for verts, _, fname in cube_faces(m, o, u, v, frm, size):
                fc = tuple(sum(q[i] for q in verts) / 4.0 for i in range(3))
                normal = tuple(fc[i] - centre[i] for i in range(3))
                fcs.append(Face(f"{part}.{key}{idx}.{fname}", verts, normal))
        hits = fights(fcs)
        for h in hits:
            print(f"[Z-FIGHT] {label}: {h}")
        total_hits += len(hits)
    if total_hits:
        raise SystemExit(f"Aborting: {total_hits} z-fighting face pairs detected!")
    # Print extents at rest
    pts = []
    for part, idx, key, frm, size, m, o in placed_cubes(build_pose()):
        u, v, _, _, _ = UV_BOXES[key]
        for verts, _, _ in cube_faces(m, o, u, v, frm, size):
            pts.extend(verts)
    min_y = min(p[1] for p in pts)
    max_y = max(p[1] for p in pts)
    min_x = min(p[0] for p in pts)
    max_x = max(p[0] for p in pts)
    print(f"[OK] Zero z-fighting across {len(test_poses)} poses. Extents: x=[{min_x:.1f}, {max_x:.1f}], "
          f"y=[{min_y:.1f}, {max_y:.1f}] ({(GROUND - min_y) / 16.0:.2f} blocks tall)")


# --------------------------------------------------------------------------- Jappa Color Palettes
# Oxidized verdigris copper
VERDIGRIS = [(110, 192, 165), (78, 158, 134), (56, 124, 106), (38, 88, 76), (26, 60, 54)]
# Rusted copper / scrap bronze
RUST = [(186, 122, 74), (154, 92, 54), (122, 68, 40), (88, 48, 30), (60, 32, 22)]
# Weathered iron / steel plate
STEEL = [(164, 170, 176), (130, 136, 144), (98, 104, 112), (70, 75, 82), (46, 50, 56)]
# Dark gunmetal / iron frame
DARK_IRON = [(96, 100, 106), (72, 76, 82), (52, 55, 62), (36, 38, 44), (24, 26, 30)]
# Aged brass (crown & gears)
BRASS = [(214, 168, 88), (182, 132, 62), (146, 98, 44), (108, 70, 32), (74, 46, 22)]
# Bright steel wrench
WRENCH = [(212, 220, 228), (174, 184, 194), (132, 142, 154), (88, 96, 108)]
# Dark handle wood/iron
HANDLE = [(114, 82, 54), (88, 62, 40), (64, 44, 28), (44, 30, 20)]
# Furnace fire & glowing visor
FIRE_WHITE = (255, 248, 188)
FIRE_YELLOW = (255, 212, 66)
FIRE_ORANGE = (255, 128, 22)
FIRE_RED = (212, 58, 14)
FIRE_DEEP = (132, 24, 10)


def face_shade(face):
    return {
        "top": 1.12,
        "front": 1.02,
        "right": 0.94,
        "left": 0.90,
        "back": 0.84,
        "bottom": 0.74,
    }[face]


def pick_ramp(ramp, val):
    val = max(0.0, min(1.0, val))
    idx = val * (len(ramp) - 1)
    i = min(int(idx), len(ramp) - 2)
    return lerp(ramp[i], ramp[i + 1], idx - i)


def scrap_plate(px, py, fw, fh, face, seed, verdigris_bias=0.35, rust_bias=0.40, rivet=True):
    """Jappa-style patched oxidized-copper / rusted-iron / weathered-steel plate with bold panels & rivets."""
    # Bold 5x4 welded scrap plates (instead of tiny checkerboard) for authentic Jappa painterly readability
    cx, cy = (px + (seed % 2)) // 5, (py + ((seed // 2) % 2)) // 4
    patch_val = hash2(cx, cy, seed)
    micro = hash2(px, py, seed + 77)
    if patch_val < verdigris_bias:
        pal = VERDIGRIS
    elif patch_val < verdigris_bias + rust_bias:
        pal = RUST
    else:
        pal = STEEL

    # Subtle rust oxidation bleed at bottom of verdigris/steel plates
    if pal is not RUST and micro > 0.84 and py > fh // 2:
        pal = RUST

    # Top-left Jappa lighting gradient + soft organic surface variation
    grad = 0.24 + 0.34 * (py / max(1, fh - 1)) + 0.14 * (px / max(1, fw - 1)) + (micro - 0.5) * 0.16
    if px == 0 or py == 0:
        grad -= 0.18  # top-left highlight bevel
    elif px == fw - 1 or py == fh - 1:
        grad += 0.22  # bottom-right dark seam
    elif (px > 0 and px % 5 == 0 and fw >= 9) or (py > 0 and py % 4 == 0 and fh >= 8):
        grad += 0.18  # welded panel seam

    # Corner rivets
    if rivet and fw >= 5 and fh >= 5:
        if (px in (1, fw - 2)) and (py in (1, fh - 2)):
            return shade(DARK_IRON[2], face_shade(face))

    col = pick_ramp(pal, grad)
    return shade(col, face_shade(face))


def paint_scrap_king():
    base = Canvas(TEX_W, TEX_H)
    glow = Canvas(TEX_W, TEX_H)

    # Paint each unique UV_BOX directly via cube_faces so texel-to-local-coordinate mapping is 100% exact!
    for key, (u, v, dx, dy, dz) in UV_BOXES.items():
        faces = cube_faces(IDENT, (0.0, 0.0, 0.0), u, v, (0.0, 0.0, 0.0), (dx, dy, dz))
        for verts, (ua, va, ub, vb), fname in faces:
            lo_u, hi_u = sorted((ua, ub))
            lo_v, hi_v = sorted((va, vb))
            fw = int(round(hi_u - lo_u))
            fh = int(round(hi_v - lo_v))
            for ty in range(int(round(lo_v)), int(round(hi_v))):
                for tx in range(int(round(lo_u)), int(round(hi_u))):
                    # Compute local coordinates (lx, ly, lz) on the box [0..dx, 0..dy, 0..dz]
                    s = ((tx + 0.5) - ua) / (ub - ua)
                    t = ((ty + 0.5) - va) / (vb - va)
                    lx = verts[1][0] + (verts[0][0] - verts[1][0]) * s + (verts[2][0] - verts[1][0]) * t
                    ly = verts[1][1] + (verts[0][1] - verts[1][1]) * s + (verts[2][1] - verts[1][1]) * t
                    lz = verts[1][2] + (verts[0][2] - verts[1][2]) * s + (verts[2][2] - verts[1][2]) * t
                    # Face-local 2D integer coords (fx, fy) with fx left->right as seen from outside, fy top->bottom
                    fx = int(tx - lo_u)
                    fy = int(ty - lo_v)
                    c_base, c_glow = paint_pixel(key, fname, fx, fy, fw, fh, lx, ly, lz, (dx, dy, dz))
                    if c_base is not None:
                        base.set(tx, ty, rgba(c_base))
                    if c_glow is not None:
                        glow.set(tx, ty, rgba(c_glow))

    return base, glow


def paint_pixel(key, face, fx, fy, fw, fh, lx, ly, lz, size):
    dx, dy, dz = size
    h = hash2(fx, fy, hash(key) & 0xFFFF)

    # --- HEAD (caged iron visor + glowing orange eye slits!) ---
    if key == "head":
        if face == "front":
            # In head front (dx=10, dy=9): lx goes 0..10 (model -x to +x), ly goes 0..9 (top to bottom)
            ix, iy = int(lx), int(ly)
            # Outer iron rim
            if ix in (0, 9) or iy in (0, 8):
                c = pick_ramp(STEEL if (ix + iy) % 3 else RUST, 0.45 + 0.2 * (iy / 8.0))
                if ix in (0, 9) and iy in (1, 7):
                    c = DARK_IRON[3]  # rivets
                return shade(c, 1.0), None
            # Recessed dark visor cavity around eyes (iy 2..4, ix 1..8)
            if 2 <= iy <= 4 and 1 <= ix <= 8:
                # Left eye (viewer's right, ix 6..7, iy 2..4 — larger brighter furnace eye!)
                if ix in (6, 7) and iy in (2, 3, 4):
                    if iy == 3:
                        return FIRE_WHITE, FIRE_WHITE
                    return FIRE_ORANGE, FIRE_ORANGE
                # Right eye (viewer's left, ix 2..3, iy 3 — glowing orange slit!)
                if ix in (2, 3) and iy == 3:
                    return FIRE_YELLOW, FIRE_YELLOW
                if ix in (2, 3) and iy in (2, 4):
                    return FIRE_RED, FIRE_RED
                # Center nose bridge bar (ix 4..5)
                if ix in (4, 5):
                    return STEEL[2] if iy == 3 else DARK_IRON[1], None
                return DARK_IRON[4], None
            # Upper forehead & lower cheeks: weathered iron + subtle rust
            return scrap_plate(ix, iy, 10, 9, face, 11, verdigris_bias=0.10, rust_bias=0.35, rivet=False), None
        return scrap_plate(fx, fy, fw, fh, face, 12, verdigris_bias=0.15, rust_bias=0.38), None

    if key == "visor_brow":
        c = pick_ramp(STEEL if fx % 4 != 0 else RUST, 0.25 + 0.35 * fy + h * 0.12)
        if fx in (1, fw - 2) and fy == 0:
            c = DARK_IRON[3]
        return shade(c, face_shade(face)), None

    if key == "visor_grill":
        if face == "front":
            # Vertical dark iron grill bars (slotted mouthpiece from concept art!)
            if fy == 0 or fy == fh - 1 or fx == 0 or fx == fw - 1:
                return STEEL[2], None
            if fx % 2 == 1:
                return DARK_IRON[4], None
            return STEEL[1], None
        return shade(DARK_IRON[1], face_shade(face)), None

    # --- RUSTED-BRASS GEAR & WRENCH CROWN ---
    if key == "crown_band":
        grad = 0.2 + 0.45 * (fy / max(1, fh - 1)) + (h - 0.5) * 0.18
        pal = VERDIGRIS if hash2(fx // 2, fy, 404) < 0.16 else BRASS
        if fy == fh - 1:
            grad += 0.22
        if fx % 3 == 1 and fy == 1:
            return shade(DARK_IRON[2], face_shade(face)), None  # brass crown rivets
        return shade(pick_ramp(pal, grad), face_shade(face)), None

    if key == "crown_gear":
        if face in ("front", "back"):
            # 5x5 gear cog motif (corners dark/cut, rim brass teeth, dark axle center!)
            ix, iy = int(lx), int(ly)
            if (ix in (0, 4) and iy in (0, 4)):
                return DARK_IRON[4], None
            if ix == 2 and iy == 2:
                return DARK_IRON[3], None  # gear axle hole
            if ix in (0, 4) or iy in (0, 4):
                return BRASS[0] if iy <= 2 else BRASS[2], None  # bright gear teeth
            return BRASS[1] if iy <= 2 else RUST[1], None
        return shade(BRASS[2], face_shade(face)), None

    if key == "crown_spike":
        grad = 0.15 + 0.55 * (fy / max(1, fh - 1)) + h * 0.1
        return shade(pick_ramp(BRASS, grad), face_shade(face)), None

    if key in ("wrench_shaft", "wrench_jaw", "wrench_prong"):
        grad = 0.15 + 0.55 * (fy / max(1, fh - 1)) + h * 0.1
        return shade(pick_ramp(WRENCH, grad), face_shade(face)), None

    # --- FURNACE GRATE BELLY (GLOWING MOLTEN CORE!) ---
    if key == "furnace_box":
        if face == "front":
            ix, iy = int(lx), int(ly)
            # Riveted iron border around furnace opening (1 px frame)
            if ix == 0 or ix == dx - 1 or iy == 0 or iy == dy - 1:
                if (ix in (0, dx - 1)) and (iy in (0, dy - 1)):
                    return DARK_IRON[3], None
                return STEEL[2] if iy == 0 else DARK_IRON[1], None
            # Molten blazing furnace interior (ix 1..8, iy 1..5): hotter white-yellow at bottom-center, orange-red top!
            dist_center = abs(ix - 4.5) / 4.0
            heat = (iy / 5.0) * 0.72 + (1.0 - dist_center) * 0.42 + (h - 0.5) * 0.16
            if heat > 0.84:
                return FIRE_WHITE, FIRE_WHITE
            if heat > 0.62:
                return FIRE_YELLOW, FIRE_YELLOW
            if heat > 0.38:
                return FIRE_ORANGE, FIRE_ORANGE
            return FIRE_RED, FIRE_RED
        return shade(pick_ramp(DARK_IRON, 0.35 + 0.25 * (fy / max(1, fh - 1))), face_shade(face)), None

    if key == "furnace_lip":
        c = pick_ramp(STEEL if fx % 3 != 0 else DARK_IRON, 0.3 + h * 0.18)
        if fx in (1, fw // 2, fw - 2):
            c = DARK_IRON[3]
        return shade(c, face_shade(face)), None

    if key == "furnace_bar":
        # Dark cast-iron grate bars with subtle warm orange bounce light on bottom/sides
        c = DARK_IRON[1] if face == "front" else DARK_IRON[2]
        if fy >= fh - 2 and face in ("left", "right"):
            c = lerp(c, FIRE_ORANGE, 0.35)
        return shade(c, face_shade(face)), None

    # --- CHEST & WAIST ---
    if key == "chest":
        # Oxidized copper & rusted iron patched chest with riveted plates!
        return scrap_plate(fx, fy, fw, fh, face, 21, verdigris_bias=0.38, rust_bias=0.38), None

    if key == "waist":
        # Darker mechanical midsection / piston core
        return scrap_plate(fx, fy, fw, fh, face, 33, verdigris_bias=0.15, rust_bias=0.35, rivet=False), None

    if key in ("chest_gear", "shoulder_gear"):
        if (fx == fw // 2 and fy == fh // 2):
            return DARK_IRON[4], None
        if (fx + fy) % 2 == 0:
            return shade(BRASS[1] if key == "chest_gear" else STEEL[1], face_shade(face)), None
        return shade(DARK_IRON[1], face_shade(face)), None

    # --- BACK EXHAUST STACK ---
    if key in ("exhaust_base", "exhaust_pipe", "exhaust_cap"):
        if key == "exhaust_cap" and face == "top":
            # Sooty black chimney bore inside rim
            if 0 < fx < fw - 1 and 0 < fy < fh - 1:
                return (18, 16, 18), None
        pal = RUST if (key == "exhaust_pipe" and fy > fh // 2) else DARK_IRON
        return shade(pick_ramp(pal, 0.28 + 0.35 * (fy / max(1, fh - 1)) + h * 0.14), face_shade(face)), None

    # --- ASYMMETRIC PAULDRONS & ARMS ---
    if key == "pauldron_right":
        # Iconic oxidized verdigris-copper pauldron (top-left of concept art!)
        return scrap_plate(fx, fy, fw, fh, face, 51, verdigris_bias=0.78, rust_bias=0.15), None

    if key == "pauldron_left":
        # Asymmetric rusted-iron & bronze pauldron (right side of concept art!)
        return scrap_plate(fx, fy, fw, fh, face, 52, verdigris_bias=0.22, rust_bias=0.52), None

    if key == "upper_arm":
        return scrap_plate(fx, fy, fw, fh, face, 61, verdigris_bias=0.25, rust_bias=0.45), None

    if key == "forearm":
        return scrap_plate(fx, fy, fw, fh, face, 62, verdigris_bias=0.42, rust_bias=0.38), None

    if key == "fist":
        return scrap_plate(fx, fy, fw, fh, face, 63, verdigris_bias=0.15, rust_bias=0.30, rivet=False), None

    # --- LEGS & KNEE PLATES ---
    if key == "leg_thigh":
        return scrap_plate(fx, fy, fw, fh, face, 71, verdigris_bias=0.45, rust_bias=0.35), None

    if key == "leg_shin":
        return scrap_plate(fx, fy, fw, fh, face, 72, verdigris_bias=0.35, rust_bias=0.45), None

    if key == "knee_plate":
        c = pick_ramp(VERDIGRIS if fx < 2 else RUST, 0.25 + 0.35 * (fy / max(1, fh - 1)) + h * 0.12)
        if fx in (0, fw - 1) and fy in (0, fh - 1):
            c = DARK_IRON[3]
        return shade(c, face_shade(face)), None

    # --- HEAVY RIVETED SCRAP MALLET ---
    if key == "mallet_handle":
        # Wrapped dark wood & iron band handle
        if (int(lz) % 5 == 0):
            return shade(DARK_IRON[1], face_shade(face)), None
        return shade(pick_ramp(HANDLE, 0.3 + 0.3 * (fy / max(1, fh - 1)) + h * 0.16), face_shade(face)), None

    if key == "mallet_pommel":
        return shade(pick_ramp(DARK_IRON, 0.25 + 0.4 * (fy / max(1, fh - 1)) + h * 0.12), face_shade(face)), None

    if key == "mallet_core":
        # Heavy riveted rusted bronze/iron mallet body with central steel reinforcement band
        iy = int(ly)
        if iy in (4, 5):
            # Central bolted iron band
            c = DARK_IRON[2] if (fx % 2 == 0) else STEEL[2]
            return shade(c, face_shade(face)), None
        return scrap_plate(fx, fy, fw, fh, face, 81, verdigris_bias=0.14, rust_bias=0.64), None

    if key == "mallet_rim":
        # Wide hammered steel striking faces with rivets!
        if face in ("top", "bottom"):
            border = (fx == 0 or fy == 0 or fx == fw - 1 or fy == fh - 1)
            c = STEEL[0] if border else STEEL[2]
            if (fx in (1, fw - 2)) and (fy in (1, fh - 2)):
                c = DARK_IRON[3]
            elif (fx + fy) % 3 == 0:
                c = lerp(c, RUST[2], 0.25)
            return shade(c, face_shade(face)), None
        c = pick_ramp(STEEL, 0.25 + 0.35 * fy + h * 0.15)
        if fx in (1, fw // 2, fw - 2) and fy == 1:
            c = DARK_IRON[3]  # rim bolts
        return shade(c, face_shade(face)), None

    raise KeyError(key)


# --------------------------------------------------------------------------- 16x16 Item Sprites
def build_crown_trophy_sprite():
    """16x16 Jappa sprite: Scrap King's Gear Crown (jagged brass crown + crisp central cog + tilted silver wrench + verdigris)."""
    grid = [
        "...........W.W..",
        "..........WWwWW.",
        "......o....wWwo.",
        ".....oBo...owo..",
        ".o..oBBBo.owo...",
        ".oBoBdBBoBo.....",
        ".oBboBkBbobBo...",
        ".oBvBBBBBBbBo...",
        ".oVvbdBbdbrBo...",
        ".oVbbBBBBbrbo...",
        ".oBbdBBBBdbbo...",
        "..oBbBBBBbbo....",
        "..okBdkbBkdo....",
        "..oddddddddo....",
        "...oooooooo.....",
        "................",
    ]
    pal = {
        "o": (42, 24, 14),
        "B": (232, 184, 92),
        "b": (178, 124, 52),
        "d": (118, 72, 30),
        "r": (152, 74, 38),
        "v": (58, 146, 122),
        "V": (108, 198, 168),
        "W": (224, 232, 240),
        "w": (140, 152, 166),
        "k": (38, 42, 48),
    }
    c = Canvas(16, 16)
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch != ".":
                c.set(x, y, rgba(pal[ch]))
    return c


def build_spawn_egg_sprite():
    """16x16 Jappa spawn egg matching MC 26.3 themed creature-egg style: Scrap King with brass gear crown & glowing furnace."""
    grid = [
        "......o..o......",
        ".....oBBoBo.....",
        "....oBBdBBBo....",
        "....okkkkkko....",
        "...oSVVssRRo....",
        "..oSVVVsssRro...",
        "..oSVvskkkrro...",
        "..oSSskFFksro...",
        "..oRsSkYYksSo...",
        "..oRrrkFFkSVo...",
        "..oRrrskkkSVo...",
        "...oRrssSVVo....",
        "...oRrddSVvo....",
        "....oRddvvo.....",
        ".....ooooo......",
        "................",
    ]
    pal = {
        "o": (34, 28, 26),
        "B": (218, 168, 82),
        "d": (118, 76, 36),
        "k": (52, 56, 62),
        "S": (148, 154, 162),
        "s": (102, 108, 116),
        "V": (98, 184, 156),
        "v": (58, 128, 108),
        "R": (172, 102, 58),
        "r": (124, 66, 38),
        "F": (255, 134, 26),
        "Y": (255, 232, 112),
    }
    c = Canvas(16, 16)
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            if ch != ".":
                c.set(x, y, rgba(pal[ch]))
    return c


# --------------------------------------------------------------------------- Software 3D Preview Renderer
def render_preview(out_path, base_tex, glow_tex, crown_tex, egg_tex):
    """Renders a clean inspection sheet: 4 3D views (3/4, front, side, smash pose) + atlas + zoomed sprites."""
    W, H = 640, 420
    img = Canvas(W, H, (28, 32, 40, 255))

    def render_view(cx, cy, scale, yaw_deg, pitch_deg, overrides=None, box=(0, 0, 160, 220)):
        bx0, by0, bw, bh = box
        zbuf = [1e9] * (bw * bh)
        pm = build_pose(overrides)
        yr, pr = math.radians(yaw_deg), math.radians(pitch_deg)
        # Camera view transform: rotate around Y then X
        view_m = mul(rot_matrix(pr, 0, 0), rot_matrix(0, yr, 0))
        light = (-0.42, -0.78, -0.46)
        ln = math.sqrt(sum(c * c for c in light))
        light = tuple(c / ln for c in light)

        for part, idx, key, frm, size, m, o in placed_cubes(pm):
            u, v, _, _, _ = UV_BOXES[key]
            for verts, (ua, va, ub, vb), fname in cube_faces(m, o, u, v, frm, size):
                # Shift model vertical center around y=4
                tv = [apply(view_m, (p[0], p[1] - 4.0, p[2])) for p in verts]
                # Face normal in view space
                e1 = tuple(tv[1][i] - tv[0][i] for i in range(3))
                e2 = tuple(tv[2][i] - tv[0][i] for i in range(3))
                nx = e1[1] * e2[2] - e1[2] * e2[1]
                ny = e1[2] * e2[0] - e1[0] * e2[2]
                nz = e1[0] * e2[1] - e1[1] * e2[0]
                nl = math.sqrt(nx * nx + ny * ny + nz * nz)
                if nl < 1e-6:
                    continue
                nx, ny, nz = nx / nl, ny / nl, nz / nl
                # Backface cull (viewer looks along +Z toward -Z or vice-versa; check normal z)
                if nz > 0:
                    # Flip if winding is opposite; actually let's project both and let z-buffer decide, using abs(ndotl)
                    pass
                ndotl = max(0.0, -(nx * light[0] + ny * light[1] + nz * light[2]))
                bright = 0.58 + 0.48 * abs(ndotl)

                # Project to 2D
                pts2 = [(cx + p[0] * scale, cy + p[1] * scale, p[2]) for p in tv]
                # Rasterize 2 triangles: (0,1,2) and (0,2,3) with UV interpolation
                uvs = [(ub, va), (ua, va), (ua, vb), (ub, vb)]
                for tri in ((0, 1, 2), (0, 2, 3)):
                    p0, p1, p2 = pts2[tri[0]], pts2[tri[1]], pts2[tri[2]]
                    uv0, uv1, uv2 = uvs[tri[0]], uvs[tri[1]], uvs[tri[2]]
                    minx = max(bx0, int(math.floor(min(p0[0], p1[0], p2[0]))))
                    maxx = min(bx0 + bw - 1, int(math.ceil(max(p0[0], p1[0], p2[0]))))
                    miny = max(by0, int(math.floor(min(p0[1], p1[1], p2[1]))))
                    maxy = min(by0 + bh - 1, int(math.ceil(max(p0[1], p1[1], p2[1]))))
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
                                zi = (py - by0) * bw + (px - bx0)
                                if zz < zbuf[zi]:
                                    tu = int(w0 * uv0[0] + w1 * uv1[0] + w2 * uv2[0])
                                    tv_ = int(w0 * uv0[1] + w1 * uv1[1] + w2 * uv2[1])
                                    bc = base_tex.get(tu, tv_)
                                    gc = glow_tex.get(tu, tv_)
                                    if bc[3] == 0:
                                        continue
                                    zbuf[zi] = zz
                                    if gc[3] > 0:
                                        col = (gc[0], gc[1], gc[2], 255)
                                    else:
                                        col = rgba(shade(bc[:3], bright))
                                    img.set(px, py, col)

    # 4 model views across top
    render_view(85, 118, 3.6, 32, -12, None, (0, 0, 160, 225))
    render_view(240, 118, 3.6, 0, -6, None, (160, 0, 160, 225))
    render_view(400, 118, 3.6, -90, -8, None, (320, 0, 160, 225))
    render_view(555, 118, 3.3, 35, -14, {"body": {"rot": (-0.18, 0.2, 0)}, "right_arm": {"rot": (-2.1, 0, 0.15)}}, (480, 0, 160, 225))

    # Bottom-left: 128x128 base texture (1:1) & 128x128 glow texture (1:1)
    def blit_scaled(src, ox, oy, sc):
        for y in range(src.h):
            for x in range(src.w):
                c = src.get(x, y)
                if c[3] > 0:
                    for dy in range(sc):
                        for dx in range(sc):
                            img.set(ox + x * sc + dx, oy + y * sc + dy, c)

    # Checkerboard frames
    for ox, oy, ww, hh in [(16, 240, 128, 128), (160, 240, 128, 128), (320, 240, 128, 128), (470, 240, 128, 128)]:
        for y in range(hh):
            for x in range(ww):
                bg = (42, 46, 54, 255) if ((x // 8 + y // 8) % 2 == 0) else (34, 38, 46, 255)
                img.set(ox + x, oy + y, bg)

    blit_scaled(base_tex, 16, 240, 1)
    blit_scaled(glow_tex, 160, 240, 1)
    blit_scaled(crown_tex, 320, 240, 8)
    blit_scaled(egg_tex, 470, 240, 8)
    img.save(out_path)
    print(f"[OK] Preview saved to {out_path}")


def main():
    verify_uv_layout()
    verify_zfighting()
    base_tex, glow_tex = paint_scrap_king()
    crown_tex = build_crown_trophy_sprite()
    egg_tex = build_spawn_egg_sprite()

    base_path = os.path.join(TEX, "entity", "boss", "scrap_king.png")
    glow_path = os.path.join(TEX, "entity", "boss", "scrap_king_glow.png")
    crown_path = os.path.join(TEX, "item", "scrap_king_crown_trophy.png")
    egg_path = os.path.join(TEX, "item", "scrap_king_spawn_egg.png")

    base_tex.save(base_path)
    glow_tex.save(glow_path)
    crown_tex.save(crown_path)
    egg_tex.save(egg_path)
    print(f"[OK] Wrote:\n  {base_path}\n  {glow_path}\n  {crown_path}\n  {egg_path}")

    if "--preview" in sys.argv:
        idx = sys.argv.index("--preview")
        render_preview(sys.argv[idx + 1], base_tex, glow_tex, crown_tex, egg_tex)


if __name__ == "__main__":
    main()
