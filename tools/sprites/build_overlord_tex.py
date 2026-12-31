"""
Generates Mojang Jappa-style textures for Backlog #4 Worker 8:
Tier 2.5 Tech Boss — Skullcrane Overlord (tomyen:skullcrane_overlord).

Outputs (pure Python stdlib, zero external dependencies):
  1. assets/tomyen/textures/entity/overlord/skullcrane_overlord.png       (128x128)
  2. assets/tomyen/textures/entity/overlord/skullcrane_overlord_glow.png  (128x128, EyesLayer emissive)
  3. assets/tomyen/textures/entity/overlord/overlord_laser_bolt.png       (32x32, crimson plasma bolt)
  4. assets/tomyen/textures/item/overlord_optic_trophy.png                (16x16, Jappa trophy sprite)
  5. assets/tomyen/textures/item/skullcrane_overlord_spawn_egg.png        (16x16, Jappa spawn egg)

Every box UV (u, v, w, h, d) is validated against an occupancy grid so zero texOffs regions overlap
or exceed 128x128, matching SkullcraneOverlordModel.java 1-to-1.
"""

import math
import os
import random
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
ENTITY_OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures", "entity", "overlord")
ITEM_OUT = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures", "item")


def clamp(v, lo=0, hi=255):
    return lo if v < lo else (hi if v > hi else int(v))


def shade(rgb, delta):
    return (clamp(rgb[0] + delta), clamp(rgb[1] + delta), clamp(rgb[2] + delta), 255)


def blend(c1, c2, t):
    return (
        clamp(c1[0] + (c2[0] - c1[0]) * t),
        clamp(c1[1] + (c2[1] - c1[1]) * t),
        clamp(c1[2] + (c2[2] - c1[2]) * t),
        255,
    )


class Canvas:
    def __init__(self, w, h, bg=(0, 0, 0, 0)):
        self.w, self.h = w, h
        self.px = [[bg for _ in range(w)] for _ in range(h)]

    def put(self, x, y, col):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = col

    def get(self, x, y):
        if 0 <= x < self.w and 0 <= y < self.h:
            return self.px[y][x]
        return (0, 0, 0, 0)

    def fill(self, x0, y0, x1, y1, col):
        for y in range(max(0, y0), min(self.h, y1)):
            row = self.px[y]
            for x in range(max(0, x0), min(self.w, x1)):
                row[x] = col

    def rect_outline(self, x0, y0, x1, y1, col):
        for x in range(x0, x1):
            self.put(x, y0, col)
            self.put(x, y1 - 1, col)
        for y in range(y0, y1):
            self.put(x0, y, col)
            self.put(x1 - 1, y, col)

    def steel_panel(self, x0, y0, w, h, base=(126, 132, 142), jitter=0, seed=1, rivets=False):
        """Calm Mojang Jappa brushed steel plate: broad smooth surface, gentle directional shading, zero static."""
        x1, y1 = x0 + w, y0 + h
        for y in range(y0, y1):
            ly = y - y0
            v_frac = ly / max(1, h - 1)
            # Gentle vertical lighting gradient (+6 top -> -6 bottom)
            grad = int(round(6.0 - 12.0 * v_frac))
            for x in range(x0, x1):
                lx = x - x0
                # Calm broad 4x2 brushed-steel tonal clusters (only ~25% of surface shifts by +/-6)
                ch = ((lx // 4) * 374761393 + (ly // 2) * 668265263 + seed * 1442695041) & 0xFFFFFFFF
                ch = ((ch ^ (ch >> 13)) * 1274126177) & 0xFFFFFFFF
                v = ((ch ^ (ch >> 16)) & 0xFF)
                nudge = 6 if v < 34 else (-6 if v > 220 else 0)
                self.put(x, y, shade(base, grad + nudge))
        # Soft directional top highlight and bottom shadow ONLY (no harsh black picture-frame borders!)
        if w >= 3 and h >= 3:
            hi = shade(base, 12)
            lo = shade(base, -14)
            for x in range(x0, x1):
                self.put(x, y0, hi)
                if h >= 4:
                    self.put(x, y1 - 1, lo)
        # Tasteful low-contrast corner bolts ONLY on large primary chassis plates
        if rivets and w >= 10 and h >= 10:
            rv = shade(base, -18)
            for rx, ry in [(x0 + 1, y0 + 1), (x1 - 2, y0 + 1), (x0 + 1, y1 - 2), (x1 - 2, y1 - 2)]:
                self.put(rx, ry, rv)

    def yellow_panel(self, x0, y0, w, h, seed=10, hazard=False):
        """Calm industrial construction yellow armor plate, optionally with crisp dark-charcoal hazard stripes."""
        base = (224, 174, 42)
        charcoal = (40, 44, 52)
        x1, y1 = x0 + w, y0 + h
        for y in range(y0, y1):
            ly = y - y0
            v_frac = ly / max(1, h - 1)
            grad = int(round(8.0 - 16.0 * v_frac))
            for x in range(x0, x1):
                if hazard and ((x + y) // 2) % 2 == 0:
                    self.put(x, y, shade(charcoal, grad // 3))
                else:
                    self.put(x, y, shade(base, grad))
        if not hazard and w >= 3 and h >= 3:
            for x in range(x0, x1):
                self.put(x, y0, shade(base, 16))
                if h >= 4:
                    self.put(x, y1 - 1, shade(base, -22))

    def copper_panel(self, x0, y0, w, h, seed=20):
        """Calm smooth brushed bronze-copper strut & turret surface."""
        base = (158, 98, 58)
        x1, y1 = x0 + w, y0 + h
        for y in range(y0, y1):
            ly = y - y0
            v_frac = ly / max(1, h - 1)
            grad = int(round(8.0 - 16.0 * v_frac))
            for x in range(x0, x1):
                lx = x - x0
                ch = ((lx // 3) * 374761393 + (ly // 2) * 668265263 + seed * 1442695041) & 0xFFFFFFFF
                ch = ((ch ^ (ch >> 13)) * 1274126177) & 0xFFFFFFFF
                v = ((ch ^ (ch >> 16)) & 0xFF)
                nudge = 6 if v < 36 else (-6 if v > 218 else 0)
                self.put(x, y, shade(base, grad + nudge))
        if w >= 3 and h >= 3:
            for x in range(x0, x1):
                self.put(x, y0, shade(base, 14))
                if h >= 4:
                    self.put(x, y1 - 1, shade(base, -18))

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        raw = bytearray()
        for row in self.px:
            raw.append(0)
            for r, g, b, a in row:
                raw.extend((r, g, b, a))

        def chunk(tag, data):
            return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

        ihdr = struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0)
        with open(path, "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


class BoxTracker:
    """Validates that no two Minecraft box UV regions overlap or overflow the 128x128 sheet."""

    def __init__(self, w=128, h=128):
        self.w, self.h = w, h
        self.grid = [[None for _ in range(w)] for _ in range(h)]

    def register(self, name, u, v, bw, bh, bd):
        tw = 2 * bd + 2 * bw
        th = bd + bh
        assert u >= 0 and v >= 0 and u + tw <= self.w and v + th <= self.h, (
            f"UV overflow for {name}: ({u},{v}) size ({tw}x{th}) exceeds {self.w}x{self.h}"
        )
        # Actual used faces (excluding top-left dxd and top-right dxd corners which MC does not sample)
        rects = [
            (u + bd, v, bw * 2, bd),        # top + bottom
            (u, v + bd, tw, bh),            # right, front, left, back
        ]
        for rx, ry, rw, rh in rects:
            for y in range(ry, ry + rh):
                for x in range(rx, rx + rw):
                    if self.grid[y][x] is not None:
                        raise AssertionError(
                            f"UV overlap at ({x},{y}) between {self.grid[y][x]} and {name}"
                        )
                    self.grid[y][x] = name
        return {
            "top": (u + bd, v, bw, bd),
            "bottom": (u + bd + bw, v, bw, bd),
            "right": (u, v + bd, bd, bh),
            "front": (u + bd, v + bd, bw, bh),
            "left": (u + bd + bw, v + bd, bd, bh),
            "back": (u + 2 * bd + bw, v + bd, bw, bh),
        }


def paint_box_all(canvas, faces, paint_fn):
    for key, (x, y, w, h) in faces.items():
        paint_fn(canvas, key, x, y, w, h)


def build_overlord_textures():
    tex = Canvas(128, 128, (42, 46, 54, 255))
    glow = Canvas(128, 128, (0, 0, 0, 0))
    uv = BoxTracker(128, 128)

    # 1. Torso Main Chassis: texOffs(0, 0), size (20, 18, 14)
    f = uv.register("torso", 0, 0, 20, 18, 14)
    for k, (x, y, w, h) in f.items():
        base_col = (134, 140, 150) if k == "top" else ((104, 110, 120) if k == "bottom" else (124, 130, 140))
        tex.steel_panel(x, y, w, h, base=base_col, seed=101 + len(k), rivets=(k in ("front", "back")))
    # Torso front clean panel recess behind skull
    fx, fy, fw, fh = f["front"]
    tex.steel_panel(fx + 2, fy + 2, fw - 4, fh - 4, base=(110, 116, 126), seed=110, rivets=False)
    # Side recessed shoulder sockets (calm low-contrast recess)
    for side_k in ("left", "right"):
        sx, sy, sw, sh = f[side_k]
        tex.fill(sx + 3, sy + 4, sx + sw - 3, sy + sh - 4, (74, 80, 90, 255))
        tex.fill(sx + 4, sy + 5, sx + sw - 4, sy + sh - 5, (58, 63, 72, 255))
    # Back clean cooling vents (calm low-contrast louvers)
    bx, by, bw, bh = f["back"]
    for gy in range(by + 4, by + bh - 4, 3):
        tex.fill(bx + 4, gy, bx + bw - 4, gy + 1, (82, 88, 98, 255))

    # 2. Skull Faceplate Cranium: texOffs(68, 0), size (14, 10, 4)
    f = uv.register("skull_cranium", 68, 0, 14, 10, 4)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(188, 192, 200), seed=201 + len(k), rivets=False)
    fx, fy, fw, fh = f["front"]
    # Clean calm pale white-grey machined skull faceplate (14x10)
    tex.steel_panel(fx, fy, fw, fh, base=(196, 200, 208), seed=205, rivets=False)
    # Crisp dark hollow LEFT eye socket (viewer's left, x = fx+2..fx+5, y = fy+3..fy+6)
    tex.rect_outline(fx + 1, fy + 2, fx + 6, fy + 7, (142, 148, 158, 255))
    tex.fill(fx + 2, fy + 3, fx + 5, fy + 6, (14, 16, 22, 255))
    # Crisp crimson RIGHT optic socket housing (viewer's right, x = fx+8..fx+12, y = fy+2..fy+6)
    tex.fill(fx + 8, fy + 2, fx + 13, fy + 7, (50, 54, 62, 255))
    tex.fill(fx + 9, fy + 3, fx + 12, fy + 6, (206, 22, 34, 255))
    tex.put(fx + 10, fy + 4, (255, 185, 180, 255))
    glow.fill(fx + 9, fy + 3, fx + 12, fy + 6, (230, 24, 34, 255))
    glow.put(fx + 10, fy + 4, (255, 200, 190, 255))
    # Clean dark inverted-T skull nasal cavity
    tex.fill(fx + 6, fy + 6, fx + 8, fy + 9, (20, 22, 28, 255))
    tex.fill(fx + 5, fy + 8, fx + 9, fy + 10, (20, 22, 28, 255))
    tex.put(fx + 6, fy + 5, (146, 152, 162, 255))
    tex.put(fx + 7, fy + 5, (146, 152, 162, 255))

    # 3. Skull Brow Ridge: texOffs(68, 14), size (16, 2, 2)
    f = uv.register("skull_brow", 68, 14, 16, 2, 2)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(178, 182, 190), seed=220 + len(k), rivets=False)
    fx, fy, fw, fh = f["front"]
    tex.fill(fx, fy, fx + fw, fy + 1, (212, 216, 224, 255))
    tex.fill(fx, fy + 1, fx + fw, fy + 2, (150, 156, 166, 255))
    tex.fill(fx + 7, fy + 1, fx + 9, fy + 2, (92, 98, 108, 255))

    # 4. Skull Jaw / Teeth Grille: texOffs(68, 18), size (10, 5, 4)
    f = uv.register("skull_jaw", 68, 18, 10, 5, 4)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(180, 184, 192), seed=230 + len(k), rivets=False)
    fx, fy, fw, fh = f["front"]
    tex.fill(fx, fy, fx + fw, fy + 1, (152, 158, 168, 255))
    tex.fill(fx, fy + 1, fx + fw, fy + fh, (20, 22, 28, 255))
    tex.fill(fx, fy + fh - 1, fx + fw, fy + fh, (150, 156, 166, 255))
    for col in (0, 9):
        tex.fill(fx + col, fy + 1, fx + col + 1, fy + fh, (176, 180, 188, 255))
    # 3 crisp bold machined steel teeth (cols 1-2, 4-5, 7-8) separated by clean dark gaps
    for tx_c in (1, 2, 4, 5, 7, 8):
        hi_col = (214, 218, 224, 255) if tx_c in (1, 4, 7) else (194, 198, 206, 255)
        tex.fill(fx + tx_c, fy + 1, fx + tx_c + 1, fy + 4, hi_col)
    tex.fill(fx + 1, fy + 2, fx + 9, fy + 3, (64, 68, 78, 255))
    for tx_c in (1, 4, 7):
        tex.put(fx + tx_c, fy + 2, (172, 178, 186, 255))

    # 5. Skull Cheek Flanges: texOffs(96, 18), size (3, 4, 3)
    f = uv.register("skull_cheek", 96, 18, 3, 4, 3)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(182, 186, 194), seed=240 + len(k), rivets=False)

    # 6. Crimson Cybernetic Optic Lens: texOffs(108, 18), size (3, 3, 2)
    f = uv.register("optic_lens", 108, 18, 3, 3, 2)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(58, 62, 70), seed=250 + len(k), rivets=False)
    fx, fy, fw, fh = f["front"]
    tex.fill(fx, fy, fx + 3, fy + 3, (175, 16, 26, 255))
    tex.put(fx + 1, fy + 1, (255, 225, 220, 255))
    tex.put(fx + 1, fy, (238, 42, 52, 255))
    tex.put(fx, fy + 1, (238, 42, 52, 255))
    tex.put(fx + 2, fy + 1, (238, 42, 52, 255))
    tex.put(fx + 1, fy + 2, (238, 42, 52, 255))
    glow.fill(fx, fy, fx + 3, fy + 3, (220, 18, 28, 255))
    glow.put(fx + 1, fy, (255, 48, 56, 255))
    glow.put(fx, fy + 1, (255, 48, 56, 255))
    glow.put(fx + 2, fy + 1, (255, 48, 56, 255))
    glow.put(fx + 1, fy + 2, (255, 48, 56, 255))
    glow.put(fx + 1, fy + 1, (255, 240, 232, 255))

    # 7. Roof Warning Beacon Dome (amber): texOffs(104, 0), size (5, 6, 5)
    f = uv.register("beacon_dome", 104, 0, 5, 6, 5)
    for k, (x, y, w, h) in f.items():
        tex.fill(x, y, x + w, y + h, (235, 128, 18, 255))
        glow.fill(x, y, x + w, y + h, (235, 118, 14, 255))
        if k in ("front", "back", "left", "right"):
            tex.fill(x + 1, y + 1, x + w - 1, y + h - 1, (255, 198, 48, 255))
            tex.fill(x + 2, y + 1, x + 3, y + h - 1, (255, 244, 178, 255))
            glow.fill(x + 1, y + 1, x + w - 1, y + h - 1, (255, 186, 42, 255))
            glow.fill(x + 2, y + 1, x + 3, y + h - 1, (255, 248, 196, 255))
            for cy in range(y, y + h):
                tex.put(x, cy, (92, 62, 34, 255))
                tex.put(x + w - 1, cy, (72, 48, 28, 255))
                glow.put(x, cy, (0, 0, 0, 0))
                glow.put(x + w - 1, cy, (0, 0, 0, 0))
            tex.fill(x, y + h - 1, x + w, y + h, (68, 52, 42, 255))
            glow.fill(x, y + h - 1, x + w, y + h, (0, 0, 0, 0))
        elif k == "top":
            tex.fill(x + 1, y + 1, x + w - 1, y + h - 1, (255, 224, 110, 255))
            glow.fill(x + 1, y + 1, x + w - 1, y + h - 1, (255, 210, 90, 255))
            tex.put(x + 2, y + 2, (255, 252, 220, 255))
            glow.put(x + 2, y + 2, (255, 252, 220, 255))

    # 8. Beacon Pedestal: texOffs(104, 24), size (6, 2, 6)
    f = uv.register("beacon_pedestal", 104, 24, 6, 2, 6)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(78, 84, 92), seed=260 + len(k), rivets=False)

    # 9. Twin Caterpillar Treads (Outer Track Belt): texOffs(0, 32), size (7, 9, 20)
    f = uv.register("tread_belt", 0, 32, 7, 9, 20)
    # Calm low-contrast gunmetal track cleats (14 RGB rhythm instead of harsh 40 RGB shimmer!)
    for k in ("top", "bottom", "front", "back"):
        x, y, w, h = f[k]
        for yy in range(y, y + h):
            is_rib = ((yy - y) // 2) % 2 == 0
            c = (64, 68, 76, 255) if is_rib else (48, 52, 60, 255)
            for xx in range(x, x + w):
                edge = -8 if (xx == x or xx == x + w - 1) else 0
                tex.put(xx, yy, shade(c, edge))
    # Left & right side faces (20x9): clean track rim + copper suspension + 4 steel road wheels
    for k in ("left", "right"):
        x, y, w, h = f[k]
        tex.fill(x, y, x + w, y + h, (48, 52, 60, 255))
        for xx in range(x, x + w):
            rib = (66, 70, 78, 255) if (xx // 2) % 2 == 0 else (48, 52, 60, 255)
            tex.put(xx, y, rib)
            tex.put(xx, y + 1, (56, 60, 68, 255))
            tex.put(xx, y + h - 2, (56, 60, 68, 255))
            tex.put(xx, y + h - 1, rib)
        tex.fill(x + 1, y + 2, x + w - 1, y + h - 2, (146, 88, 50, 255))
        tex.fill(x + 2, y + 3, x + w - 2, y + h - 3, (118, 70, 40, 255))
        for wx in (x + 2, x + 7, x + 12, x + 16):
            tex.fill(wx, y + 3, wx + 3, y + 6, (108, 114, 124, 255))
            tex.put(wx + 1, y + 4, (166, 108, 64, 255))
            tex.put(wx, y + 3, (138, 144, 154, 255))

    # 10. Tread Front/Rear Drive Rollers: texOffs(54, 32), size (6, 6, 3)
    f = uv.register("tread_roller", 54, 32, 6, 6, 3)
    for k, (x, y, w, h) in f.items():
        if k in ("top", "bottom", "front", "back"):
            for yy in range(y, y + h):
                c = (64, 68, 76, 255) if ((yy - y) // 2) % 2 == 0 else (48, 52, 60, 255)
                tex.fill(x, yy, x + w, yy + 1, c)
        else:
            tex.steel_panel(x, y, w, h, base=(94, 100, 110), seed=310, rivets=False)
            tex.fill(x + 1, y + 2, x + w - 1, y + h - 2, (154, 96, 56, 255))

    # 11. Inner Tread Copper Suspension Frame: texOffs(54, 41), size (2, 6, 14)
    f = uv.register("tread_suspension", 54, 41, 2, 6, 14)
    for k, (x, y, w, h) in f.items():
        tex.copper_panel(x, y, w, h, seed=320 + len(k))

    # 12. Lower Chassis / Pelvis Axle Block: texOffs(0, 61), size (12, 6, 12)
    f = uv.register("lower_chassis", 0, 61, 12, 6, 12)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(108, 114, 124), seed=340 + len(k), rivets=False)
    fx, fy, fw, fh = f["front"]
    tex.fill(fx + 2, fy + 1, fx + fw - 2, fy + fh - 1, (70, 76, 86, 255))
    for vy in (fy + 2, fy + 4):
        tex.fill(fx + 3, vy, fx + fw - 3, vy + 1, (132, 138, 148, 255))

    # 13. Waist Turret Swivel Column: texOffs(48, 61), size (10, 5, 10)
    f = uv.register("waist_turret", 48, 61, 10, 5, 10)
    for k, (x, y, w, h) in f.items():
        tex.copper_panel(x, y, w, h, seed=360 + len(k))
    fx, fy, fw, fh = f["front"]
    for lx in (fx + 2, fx + fw - 3):
        tex.put(lx, fy + 2, (235, 38, 42, 255))
        glow.put(lx, fy + 2, (255, 52, 48, 255))

    # 14. Twin Exhaust Stacks (pipe + rim): texOffs(88, 32) (3, 8, 3) & texOffs(100, 32) (4, 2, 4)
    f = uv.register("exhaust_pipe", 88, 32, 3, 8, 3)
    for k, (x, y, w, h) in f.items():
        tex.copper_panel(x, y, w, h, seed=380 + len(k))
        if k in ("front", "back", "left", "right"):
            for gy in (y + 2, y + 5):
                tex.fill(x, gy, x + w, gy + 1, (82, 86, 94, 255))

    f = uv.register("exhaust_rim", 100, 32, 4, 2, 4)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(74, 78, 86), seed=390 + len(k), rivets=False)
    tx, ty, tw, th = f["top"]
    tex.fill(tx + 1, ty + 1, tx + tw - 1, ty + th - 1, (22, 24, 28, 255))

    # 15. Heavy Shoulder Armor Block: texOffs(88, 43), size (7, 8, 9)
    f = uv.register("shoulder", 88, 43, 7, 8, 9)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(122, 128, 138), seed=410 + len(k), rivets=False)
        if k in ("front", "back", "left", "right"):
            tex.yellow_panel(x, y + h - 4, w, 4, seed=415 + len(k), hazard=False)
            tex.fill(x, y + h - 4, x + w, y + h - 3, (78, 84, 92, 255))

    # 16. Upper Arm Hydraulic Strut: texOffs(88, 60), size (4, 7, 4)
    f = uv.register("upper_arm", 88, 60, 4, 7, 4)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(86, 92, 102), seed=430 + len(k), rivets=False)
        if k in ("front", "back", "left", "right"):
            tex.fill(x + 1, y + 1, x + 3, y + h - 1, (136, 142, 152, 255))
            tex.fill(x + 1, y + 3, x + 3, y + 4, (64, 70, 78, 255))

    # 17. Forearm Yellow Hazard Gauntlet: texOffs(0, 79), size (6, 8, 6)
    f = uv.register("forearm", 0, 79, 6, 8, 6)
    for k, (x, y, w, h) in f.items():
        tex.yellow_panel(x, y, w, h, seed=450 + len(k), hazard=False)
        if k in ("front", "back", "left", "right"):
            tex.fill(x, y, x + w, y + 1, (82, 88, 98, 255))
            tex.yellow_panel(x, y + 4, w, 4, seed=455 + len(k), hazard=True)
            tex.fill(x, y + 3, x + w, y + 4, (74, 80, 88, 255))

    # 18. Wrist Collar / Servo Joint: texOffs(24, 79), size (5, 3, 5)
    f = uv.register("wrist", 24, 79, 5, 3, 5)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(76, 82, 92), seed=470 + len(k), rivets=False)

    # 19. Pincer Claw Base (Yellow Knuckle): texOffs(44, 79), size (2, 5, 3)
    f = uv.register("pincer_base", 44, 79, 2, 5, 3)
    for k, (x, y, w, h) in f.items():
        tex.yellow_panel(x, y, w, h, seed=480 + len(k), hazard=False)

    # 20. Pincer Claw Tip (Gunmetal Steel Blade): texOffs(54, 79), size (2, 5, 3)
    f = uv.register("pincer_tip", 54, 79, 2, 5, 3)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(104, 110, 120), seed=490 + len(k), rivets=False)
        if k in ("front", "back", "left", "right"):
            tex.fill(x, y + h - 1, x + w, y + h, (158, 164, 174, 255))

    # 21. Beacon Top Cap: texOffs(64, 79), size (4, 1, 4)
    f = uv.register("beacon_cap", 64, 79, 4, 1, 4)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(74, 80, 88), seed=500 + len(k), rivets=False)

    # 22. Back Cooling Core / Battery Pack: texOffs(0, 93), size (14, 12, 4)
    f = uv.register("back_pack", 0, 93, 14, 12, 4)
    for k, (x, y, w, h) in f.items():
        tex.steel_panel(x, y, w, h, base=(104, 110, 120), seed=510 + len(k), rivets=(k == "back"))
    bx, by, bw, bh = f["back"]
    tex.copper_panel(bx + 2, by + 2, bw - 4, 4, seed=515)
    for px in (bx + 3, bx + 6, bx + 9):
        tex.fill(px, by + 7, px + 2, by + 10, (240, 140, 24, 255))
        glow.fill(px, by + 7, px + 2, by + 10, (230, 118, 18, 255))

    # 23. Shoulder Yellow Side Flange: texOffs(36, 93), size (2, 5, 7)
    f = uv.register("shoulder_flange", 36, 93, 2, 5, 7)
    for k, (x, y, w, h) in f.items():
        tex.yellow_panel(x, y, w, h, seed=520 + len(k), hazard=False)

    tex.save(os.path.join(ENTITY_OUT, "skullcrane_overlord.png"))
    glow.save(os.path.join(ENTITY_OUT, "skullcrane_overlord_glow.png"))
    print("Saved 128x128 skullcrane_overlord.png & skullcrane_overlord_glow.png (23 UV regions verified, 0 overlaps)")


def build_laser_bolt_texture():
    """Generates a 32x32 glowing crimson energy bolt billboard texture for OverlordLaserBoltRenderer."""
    c = Canvas(32, 32, (0, 0, 0, 0))
    cx, cy = 15.5, 15.5
    for y in range(32):
        for x in range(32):
            dx = (x - cx) / 14.5
            dy = (y - cy) / 14.5
            r = math.sqrt(dx * dx + dy * dy)
            if r >= 1.0:
                continue
            if r < 0.28:
                t = r / 0.28
                col = blend((255, 252, 248), (255, 140, 130), t)
                a = 255
            elif r < 0.62:
                t = (r - 0.28) / 0.34
                col = blend((255, 64, 58), (210, 14, 24), t)
                a = clamp(255 * (1.0 - 0.25 * t))
            else:
                t = (r - 0.62) / 0.38
                col = blend((195, 12, 22), (80, 0, 6), t)
                a = clamp(190 * (1.0 - t) ** 1.6)
            c.put(x, y, (col[0], col[1], col[2], a))
    c.save(os.path.join(ENTITY_OUT, "overlord_laser_bolt.png"))
    print("Saved 32x32 overlord_laser_bolt.png")


def build_optic_trophy_sprite():
    """
    Clean 16x16 Mojang Jappa item sprite: Overlord's Crimson Optic (overlord_optic_trophy.png).
    Heavy bolted steel cybernetic eye housing with golden-yellow industrial corner lugs,
    blazing crimson optical lens + crisp specular gleam, and dangling copper servo wires underneath.
    """
    c = Canvas(16, 16, (0, 0, 0, 0))

    # Palette (authentic Jappa saturation & crisp dark outline)
    OUT = (28, 30, 38, 255)
    ST_DK = (76, 84, 96, 255)
    ST_MD = (122, 130, 144, 255)
    ST_HI = (176, 184, 198, 255)
    YL_DK = (156, 102, 18, 255)
    YL_MD = (228, 174, 36, 255)
    YL_HI = (252, 218, 96, 255)
    RD_DK = (118, 12, 22, 255)
    RD_MD = (208, 24, 36, 255)
    RD_BR = (255, 68, 68, 255)
    RD_HI = (255, 228, 220, 255)
    CP_DK = (112, 58, 30, 255)
    CP_MD = (182, 106, 54, 255)

    # 16x16 art map:
    # . = transparent
    # O = dark outline
    # s/m/h = steel dark/mid/hi
    # y/Y/g = yellow dark/mid/hi
    # r/R/b/w = red dark/mid/bright/white-specular
    # c/C = copper wire dark/mid
    grid = [
        "....OOOOOOOO....",
        "..OOggYhhYggOO..",
        ".OgYhhmmmmhhYgO.",
        ".OYhmOOrrOOmhYO.",
        "OOhmsOrRRrOsmhOO",
        "OhmsOrRwbRrOsmhO",
        "OhmsOrRbbRrOsmhO",
        "OhmsOrRRRRrOsmhO",
        "OOmssOrRRrOssmmO",
        ".OymssOrrOssmyO.",
        ".OyYmmssssmmYyO.",
        "..OOyyssssyyOO..",
        "...OOOcOOcOOO...",
        "....OcCOOcCO....",
        ".....cO..Oc.....",
        "................",
    ]
    lut = {
        ".": (0, 0, 0, 0),
        "O": OUT,
        "s": ST_DK,
        "m": ST_MD,
        "h": ST_HI,
        "y": YL_DK,
        "Y": YL_MD,
        "g": YL_HI,
        "r": RD_DK,
        "R": RD_MD,
        "b": RD_BR,
        "w": RD_HI,
        "c": CP_DK,
        "C": CP_MD,
    }
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            c.put(x, y, lut[ch])

    c.save(os.path.join(ITEM_OUT, "overlord_optic_trophy.png"))
    print("Saved 16x16 overlord_optic_trophy.png")


def build_spawn_egg_sprite():
    """
    Clean 16x16 Mojang Jappa spawn egg sprite matching TOMYEN custom mob spawn eggs:
    Steel skull egg with amber roof beacon nub, hollow dark left socket, crimson right optic,
    and yellow-and-black industrial hazard collar.
    """
    c = Canvas(16, 16, (0, 0, 0, 0))
    lut = {
        ".": (0, 0, 0, 0),
        "O": (26, 28, 36, 255),
        "A": (255, 168, 28, 255),   # amber beacon
        "a": (255, 232, 120, 255),  # beacon core
        "h": (204, 210, 218, 255),  # pale skull steel hi
        "m": (152, 158, 168, 255),  # steel mid
        "s": (98, 104, 114, 255),   # steel shadow
        "d": (44, 48, 56, 255),     # dark steel / hollow socket
        "k": (16, 18, 24, 255),     # pure dark cavity
        "R": (228, 26, 36, 255),    # crimson optic
        "w": (255, 198, 192, 255),  # optic gleam
        "Y": (236, 180, 34, 255),   # hazard yellow
        "y": (164, 112, 18, 255),   # hazard yellow shadow
    }
    grid = [
        "......OOOO......",
        "......OAaO......",
        "....OOsmmsOO....",
        "...OhhhmmmmhO...",
        "..OhhhhmmmmmhO..",
        "..OhhhmmmmmmhO..",
        ".OOhkkdmmRRmhhO.",
        ".OmhkkdmmRwmmsO.",
        ".OmhhmmdmmmmmsO.",
        ".OsmmmmkmmmmmsO.",
        ".OYdYmmkkmmYdYO.",
        "..OyYsdmmmdsYyO.",
        "..OysdYddYdsyO..",
        "...OOddddddOO...",
        "....OOOOOOOO....",
        "................",
    ]
    for y, row in enumerate(grid):
        for x, ch in enumerate(row):
            c.put(x, y, lut[ch])
    c.save(os.path.join(ITEM_OUT, "skullcrane_overlord_spawn_egg.png"))
    print("Saved 16x16 skullcrane_overlord_spawn_egg.png")


if __name__ == "__main__":
    build_overlord_textures()
    build_laser_bolt_texture()
    build_optic_trophy_sprite()
    build_spawn_egg_sprite()
