#!/usr/bin/env python3
"""
Pure-stdlib generator for all textures, equipment assets, item models, recipes,
advancements, loot tables, and localization entries for the 4 Elemental Wyverns
and 4 Elemental Dragonscale Armor Sets.
"""
import json
import os
import shutil
import struct
import zlib

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..', '..'))
ASSETS = os.path.join(REPO_ROOT, 'src', 'main', 'resources', 'assets', 'tomyen')
DATA = os.path.join(REPO_ROOT, 'src', 'main', 'resources', 'data', 'tomyen')
STAGED_ICONS = r'C:\Users\unima\.gemini\antigravity\brain\6a6ca313-3848-4b7d-8860-57a129ce9028\scratch\wyvern_icons'


class PNGImage:
    def __init__(self, w, h, fill=(0, 0, 0, 0)):
        self.w = w
        self.h = h
        self.px = [[fill for _ in range(w)] for _ in range(h)]

    def get(self, x, y):
        return self.px[y][x]

    def put(self, x, y, rgba):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y][x] = rgba

    @staticmethod
    def load(path):
        with open(path, 'rb') as f:
            data = f.read()
        pos = 8
        w = h = bit_depth = color_type = 0
        palette = None
        trns = None
        idat = bytearray()
        while pos < len(data):
            length = struct.unpack('>I', data[pos:pos + 4])[0]
            ctype = data[pos + 4:pos + 8]
            chunk = data[pos + 8:pos + 8 + length]
            pos += 12 + length
            if ctype == b'IHDR':
                w, h, bit_depth, color_type, _, _, _ = struct.unpack('>IIBBBBB', chunk)
            elif ctype == b'PLTE':
                palette = [tuple(chunk[i:i + 3]) for i in range(0, len(chunk), 3)]
            elif ctype == b'tRNS':
                trns = chunk
            elif ctype == b'IDAT':
                idat.extend(chunk)
            elif ctype == b'IEND':
                break
        raw = zlib.decompress(bytes(idat))
        bpp = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[color_type]
        stride = w * bpp
        recon = bytearray(h * stride)
        in_pos = 0
        for y in range(h):
            ftype = raw[in_pos]
            in_pos += 1
            rs = y * stride
            ps = (y - 1) * stride
            for x in range(stride):
                v = raw[in_pos]
                in_pos += 1
                a = recon[rs + x - bpp] if x >= bpp else 0
                b = recon[ps + x] if y > 0 else 0
                c = recon[ps + x - bpp] if (y > 0 and x >= bpp) else 0
                if ftype == 0:
                    val = v
                elif ftype == 1:
                    val = (v + a) & 0xFF
                elif ftype == 2:
                    val = (v + b) & 0xFF
                elif ftype == 3:
                    val = (v + ((a + b) >> 1)) & 0xFF
                elif ftype == 4:
                    p = a + b - c
                    pa, pb, pc = abs(p - a), abs(p - b), abs(p - c)
                    pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                    val = (v + pr) & 0xFF
                else:
                    val = v
                recon[rs + x] = val
        img = PNGImage(w, h)
        for y in range(h):
            off = y * stride
            for x in range(w):
                i = off + x * bpp
                if color_type == 6:
                    img.px[y][x] = (recon[i], recon[i + 1], recon[i + 2], recon[i + 3])
                elif color_type == 2:
                    img.px[y][x] = (recon[i], recon[i + 1], recon[i + 2], 255)
                elif color_type == 3:
                    idx = recon[i]
                    r, g, b = palette[idx] if palette and idx < len(palette) else (0, 0, 0)
                    a = trns[idx] if trns and idx < len(trns) else 255
                    img.px[y][x] = (r, g, b, a)
                elif color_type == 4:
                    g = recon[i]
                    img.px[y][x] = (g, g, g, recon[i + 1])
                elif color_type == 0:
                    g = recon[i]
                    img.px[y][x] = (g, g, g, 255)
        return img

    def save(self, path):
        os.makedirs(os.path.dirname(path), exist_ok=True)
        raw = bytearray()
        for y in range(self.h):
            raw.append(0)
            for r, g, b, a in self.px[y]:
                raw.extend((r & 0xFF, g & 0xFF, b & 0xFF, a & 0xFF))

        def make_chunk(ctype, payload):
            crc = zlib.crc32(ctype + payload) & 0xFFFFFFFF
            return struct.pack('>I', len(payload)) + ctype + payload + struct.pack('>I', crc)

        ihdr = struct.pack('>IIBBBBB', self.w, self.h, 8, 6, 0, 0, 0)
        idat = zlib.compress(bytes(raw), 9)
        with open(path, 'wb') as f:
            f.write(b'\x89PNG\r\n\x1a\n')
            f.write(make_chunk(b'IHDR', ihdr))
            f.write(make_chunk(b'IDAT', idat))
            f.write(make_chunk(b'IEND', b''))


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def lerp_rgb(a, b, t):
    return (
        clamp(a[0] + (b[0] - a[0]) * t),
        clamp(a[1] + (b[1] - a[1]) * t),
        clamp(a[2] + (b[2] - a[2]) * t),
    )


def hash2d(x, y, seed=0):
    n = (x * 374761393 + y * 668265263 + seed * 1442695041) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    return ((n ^ (n >> 16)) & 0xFFFF) / 65535.0


def paint_box_uv(img, glow_img, u, v, dx, dy, dz, style_fn):
    faces = [
        ('top',    u + dz,          v,      dx, dz),
        ('bottom', u + dz + dx,     v,      dx, dz),
        ('right',  u,               v + dz, dz, dy),
        ('front',  u + dz,          v + dz, dx, dy),
        ('left',   u + dz + dx,     v + dz, dz, dy),
        ('back',   u + 2 * dz + dx, v + dz, dx, dy),
    ]
    for face, fx, fy, fw, fh in faces:
        for ly in range(fh):
            for lx in range(fw):
                x, y = fx + lx, fy + ly
                col, gcol = style_fn(face, lx, ly, fw, fh)
                img.put(x, y, (*col, 255))
                if gcol is not None:
                    glow_img.put(x, y, gcol)


WYVERN_PALETTES = {
    'earth': {
        'armor': 'quakescale',
        'scale_dark': (68, 59, 51),
        'scale_mid': (94, 83, 72),
        'scale_light': (122, 109, 95),
        'belly_dark': (138, 96, 62),
        'belly_mid': (168, 122, 82),
        'belly_light': (194, 147, 103),
        'pauldron_dark': (82, 96, 52),
        'pauldron_mid': (108, 124, 66),
        'pauldron_light': (132, 148, 84),
        'wing_dark': (92, 80, 68),
        'wing_mid': (118, 104, 88),
        'wing_light': (142, 126, 108),
        'horn_dark': (78, 70, 62),
        'horn_light': (134, 122, 108),
        'accent': (218, 156, 52),
        'accent_soft': (168, 118, 42),
        'glow': (248, 186, 64),
        'glow_halo': (175, 122, 36),
        'eye': (255, 198, 70),
    },
    'fire': {
        'armor': 'emberscale',
        'scale_dark': (44, 38, 38),
        'scale_mid': (64, 56, 56),
        'scale_light': (86, 76, 74),
        'belly_dark': (136, 72, 42),
        'belly_mid': (172, 98, 56),
        'belly_light': (202, 124, 72),
        'pauldron_dark': (50, 42, 42),
        'pauldron_mid': (72, 58, 54),
        'pauldron_light': (96, 76, 66),
        'wing_dark': (118, 58, 32),
        'wing_mid': (164, 82, 38),
        'wing_light': (208, 114, 48),
        'horn_dark': (56, 48, 48),
        'horn_light': (108, 94, 88),
        'accent': (246, 124, 34),
        'accent_soft': (184, 74, 24),
        'glow': (255, 142, 38),
        'glow_halo': (196, 82, 22),
        'eye': (255, 178, 46),
    },
    'ice': {
        'armor': 'glacierscale',
        'scale_dark': (82, 98, 114),
        'scale_mid': (110, 128, 146),
        'scale_light': (142, 162, 180),
        'belly_dark': (148, 168, 184),
        'belly_mid': (180, 198, 212),
        'belly_light': (210, 224, 236),
        'pauldron_dark': (92, 152, 196),
        'pauldron_mid': (126, 188, 226),
        'pauldron_light': (168, 220, 246),
        'wing_dark': (104, 128, 148),
        'wing_mid': (136, 162, 182),
        'wing_light': (172, 198, 216),
        'horn_dark': (104, 166, 206),
        'horn_light': (176, 226, 248),
        'accent': (132, 214, 248),
        'accent_soft': (92, 166, 208),
        'glow': (148, 228, 255),
        'glow_halo': (86, 162, 208),
        'eye': (166, 238, 255),
    },
    'lightning': {
        'armor': 'stormscale',
        'scale_dark': (48, 52, 64),
        'scale_mid': (68, 74, 88),
        'scale_light': (92, 98, 114),
        'belly_dark': (102, 114, 126),
        'belly_mid': (132, 144, 156),
        'belly_light': (162, 174, 186),
        'pauldron_dark': (68, 118, 108),
        'pauldron_mid': (94, 150, 134),
        'pauldron_light': (158, 124, 78),
        'wing_dark': (54, 62, 76),
        'wing_mid': (74, 84, 102),
        'wing_light': (102, 122, 146),
        'horn_dark': (66, 72, 86),
        'horn_light': (118, 126, 142),
        'accent': (88, 216, 248),
        'accent_soft': (62, 146, 186),
        'glow': (112, 234, 255),
        'glow_halo': (56, 152, 196),
        'eye': (136, 242, 255),
    },
}


def calm_scale_shader(pal, seed, vein_mode=None):
    d, m, l = pal['scale_dark'], pal['scale_mid'], pal['scale_light']

    def fn(face, lx, ly, fw, fh):
        face_bias = {'top': 0.72, 'front': 0.56, 'left': 0.48, 'right': 0.42, 'back': 0.36, 'bottom': 0.22}[face]
        vert = 1.0 - (ly / max(1, fh - 1)) * 0.22
        cell_x = (lx + (ly // 2)) // 2
        cell_y = ly // 2
        h = hash2d(cell_x, cell_y, seed)
        t = max(0.0, min(1.0, face_bias * vert + (h - 0.5) * 0.22))
        if lx == 0 or ly == 0:
            t = min(1.0, t + 0.07)
        elif lx == fw - 1 or ly == fh - 1:
            t = max(0.0, t - 0.12)
        col = lerp_rgb(d, m, t * 2.0) if t < 0.5 else lerp_rgb(m, l, (t - 0.5) * 2.0)
        gcol = None

        if vein_mode == 'cracks' and face in ('left', 'right', 'top', 'back'):
            diag = abs((lx - fw // 2) - (ly - fh // 2))
            if diag == 0 and 1 <= lx < fw - 1 and 1 <= ly < fh - 1:
                col = lerp_rgb(col, pal['accent'], 0.72)
                gcol = (*pal['glow'], 220)
            elif diag == 1 and 1 <= lx < fw - 1 and 1 <= ly < fh - 1:
                col = lerp_rgb(col, pal['accent_soft'], 0.45)
                gcol = (*pal['glow_halo'], 115)
        elif vein_mode == 'club':
            cx, cy = fw // 2, fh // 2
            manhattan = abs(lx - cx) + abs(ly - cy)
            on_ring = (manhattan == 2) or (lx == cx and abs(ly - cy) <= 1) or (ly == cy and abs(lx - cx) <= 1)
            near_ring = abs(manhattan - 2) == 1
            if lx == cx and ly == cy:
                col = pal['glow']
                gcol = (*pal['glow'], 235)
            elif on_ring:
                col = lerp_rgb(col, pal['accent'], 0.75)
                gcol = (*pal['glow_halo'], 175)
            elif near_ring:
                col = lerp_rgb(col, pal['accent_soft'], 0.42)
        return col, gcol

    return fn


def belly_plate_shader(pal, seed):
    d, m, l = pal['belly_dark'], pal['belly_mid'], pal['belly_light']

    def fn(face, lx, ly, fw, fh):
        seam = (ly % 3 == 2)
        t = 0.65 if face in ('front', 'bottom', 'top') else 0.46
        if seam:
            t -= 0.30
        elif ly % 3 == 0:
            t += 0.12
        cx = abs(lx - (fw - 1) / 2.0) / max(1.0, fw / 2.0)
        t += (1.0 - cx) * 0.12 + (hash2d(lx // 2, ly // 3, seed) - 0.5) * 0.08
        t = max(0.0, min(1.0, t))
        col = lerp_rgb(d, m, t * 2.0) if t < 0.5 else lerp_rgb(m, l, (t - 0.5) * 2.0)
        return col, None

    return fn


def pauldron_shader(pal, elem, seed):
    d, m, l = pal['pauldron_dark'], pal['pauldron_mid'], pal['pauldron_light']

    def fn(face, lx, ly, fw, fh):
        border = (lx == 0 or ly == 0 or lx == fw - 1 or ly == fh - 1)
        h = hash2d(lx // 2, ly // 2, seed)
        t = 0.55 + (h - 0.5) * 0.20 - (ly / max(1, fh)) * 0.16
        if elem == 'lightning' and border:
            return pal['pauldron_light'], None
        if elem == 'ice':
            t = min(1.0, t + 0.14)
        t = max(0.0, min(1.0, t - (0.12 if border else 0.0)))
        col = lerp_rgb(d, m, t * 2.0) if t < 0.5 else lerp_rgb(m, l, (t - 0.5) * 2.0)
        gcol = None
        if elem == 'fire' and not border and lx == ly:
            col = lerp_rgb(col, pal['accent'], 0.78)
            gcol = (*pal['glow'], 225)
        elif elem == 'fire' and not border and abs(lx - ly) == 1:
            col = lerp_rgb(col, pal['accent_soft'], 0.45)
            gcol = (*pal['glow_halo'], 110)
        elif elem == 'ice' and not border and (lx == fw // 2 or ly == fh // 2):
            col = lerp_rgb(col, pal['glow'], 0.48)
            gcol = (*pal['glow_halo'], 140)
        elif elem == 'lightning' and not border and lx == fw // 2 and ly == fh // 2:
            col = pal['accent']
            gcol = (*pal['glow'], 215)
        return col, gcol

    return fn


def head_cranium_shader(pal, elem, seed):
    base = calm_scale_shader(pal, seed)

    def fn(face, lx, ly, fw, fh):
        col, gcol = base(face, lx, ly, fw, fh)
        if face == 'front' and ly == 2 and lx in (1, 6):
            return pal['eye'], (*pal['eye'], 255)
        if face == 'front' and ly == 2 and lx in (0, 2, 5, 7):
            return lerp_rgb(col, pal['scale_dark'], 0.35), (*pal['glow_halo'], 90)
        if face == 'left' and ly == 2 and lx == 1:
            return pal['eye'], (*pal['eye'], 255)
        if face == 'right' and ly == 2 and lx == fw - 2:
            return pal['eye'], (*pal['eye'], 255)
        return col, gcol

    return fn


def wing_membrane_shader(pal, elem, seed):
    d, m, l = pal['wing_dark'], pal['wing_mid'], pal['wing_light']

    def fn(face, lx, ly, fw, fh):
        grad = 1.0 - (ly / max(1, fh - 1)) * 0.42
        rib = (lx % 4 == 0)
        t = max(0.0, min(1.0, grad + (-0.18 if rib else 0.06) + (hash2d(lx // 2, ly // 2, seed) - 0.5) * 0.08))
        col = lerp_rgb(d, m, t * 2.0) if t < 0.5 else lerp_rgb(m, l, (t - 0.5) * 2.0)
        gcol = None
        if elem in ('fire', 'lightning', 'ice') and face in ('left', 'right'):
            if lx in (3, 7) and 2 <= ly <= fh - 3:
                col = lerp_rgb(col, pal['accent'], 0.65)
                gcol = (*pal['glow'], 195 if elem != 'ice' else 150)
            elif lx in (2, 4, 6, 8) and 2 <= ly <= fh - 3:
                gcol = (*pal['glow_halo'], 85)
        return col, gcol

    return fn


def horn_shader(pal, elem, seed):
    d, l = pal['horn_dark'], pal['horn_light']

    def fn(face, lx, ly, fw, fh):
        band = 0.16 if (lx + ly) % 2 == 0 else -0.08
        t = max(0.0, min(1.0, 0.55 + band - (ly / max(1, fh)) * 0.22))
        col = lerp_rgb(d, l, t)
        gcol = (*pal['glow_halo'], 125) if (elem == 'ice' and face in ('top', 'left', 'right')) else None
        return col, gcol

    return fn


def build_wyvern_mob_textures():
    out_dir = os.path.join(ASSETS, 'textures', 'entity', 'wyvern')
    os.makedirs(out_dir, exist_ok=True)

    for idx, (elem, pal) in enumerate(WYVERN_PALETTES.items()):
        img = PNGImage(128, 128)
        glow = PNGImage(128, 128)
        s = (idx + 1) * 101
        vein_body = 'cracks' if elem in ('fire', 'lightning') else None

        paint_box_uv(img, glow, 0, 0, 12, 9, 13, calm_scale_shader(pal, s + 1, vein_body))
        paint_box_uv(img, glow, 52, 0, 10, 8, 9, calm_scale_shader(pal, s + 2, vein_body))
        paint_box_uv(img, glow, 0, 24, 10, 4, 13, belly_plate_shader(pal, s + 3))
        paint_box_uv(img, glow, 48, 24, 7, 7, 9, calm_scale_shader(pal, s + 4, vein_body))
        paint_box_uv(img, glow, 82, 24, 5, 2, 9, belly_plate_shader(pal, s + 5))
        paint_box_uv(img, glow, 0, 44, 8, 6, 7, head_cranium_shader(pal, elem, s + 6))
        paint_box_uv(img, glow, 32, 44, 6, 4, 6, calm_scale_shader(pal, s + 7))
        paint_box_uv(img, glow, 58, 44, 6, 2, 7, belly_plate_shader(pal, s + 8))
        paint_box_uv(img, glow, 92, 0, 2, 2, 5, horn_shader(pal, elem, s + 9))
        paint_box_uv(img, glow, 108, 0, 2, 2, 4, horn_shader(pal, elem, s + 10))
        paint_box_uv(img, glow, 92, 8, 2, 3, 3, horn_shader(pal, elem, s + 11))
        paint_box_uv(img, glow, 104, 8, 5, 5, 6, pauldron_shader(pal, elem, s + 12))
        paint_box_uv(img, glow, 0, 60, 4, 9, 4, calm_scale_shader(pal, s + 13, vein_body))
        paint_box_uv(img, glow, 18, 60, 3, 10, 4, calm_scale_shader(pal, s + 14, vein_body))
        paint_box_uv(img, glow, 34, 60, 4, 3, 5, calm_scale_shader(pal, s + 15))
        paint_box_uv(img, glow, 54, 60, 2, 2, 13, calm_scale_shader(pal, s + 16))
        paint_box_uv(img, glow, 0, 76, 1, 11, 12, wing_membrane_shader(pal, elem, s + 17))
        paint_box_uv(img, glow, 28, 76, 1, 10, 11, wing_membrane_shader(pal, elem, s + 18))
        paint_box_uv(img, glow, 86, 40, 5, 8, 6, calm_scale_shader(pal, s + 19, vein_body))
        paint_box_uv(img, glow, 108, 40, 4, 7, 5, calm_scale_shader(pal, s + 20))
        paint_box_uv(img, glow, 86, 56, 5, 2, 6, calm_scale_shader(pal, s + 21))
        paint_box_uv(img, glow, 110, 56, 1, 2, 3, horn_shader(pal, elem, s + 22))
        paint_box_uv(img, glow, 54, 78, 6, 5, 8, calm_scale_shader(pal, s + 23, vein_body))
        paint_box_uv(img, glow, 84, 78, 5, 4, 7, calm_scale_shader(pal, s + 24, vein_body))
        paint_box_uv(img, glow, 54, 94, 4, 3, 7, calm_scale_shader(pal, s + 25, vein_body))
        paint_box_uv(img, glow, 80, 94, 7, 7, 7, calm_scale_shader(pal, s + 26, 'club'))
        paint_box_uv(img, glow, 110, 94, 2, 2, 2, pauldron_shader(pal, elem, s + 27))

        # Soft multi-step glow halo around all emissive pixels for smooth in-game bloom & 0 audit spikes
        g_copy = [row[:] for row in glow.px]
        for y in range(128):
            for x in range(128):
                r, g, b, a = g_copy[y][x]
                if a >= 180:
                    for dy in (-1, 0, 1):
                        for dx in (-1, 0, 1):
                            nx, ny = x + dx, y + dy
                            if 0 <= nx < 128 and 0 <= ny < 128 and glow.px[ny][nx][3] < 140:
                                factor = 0.72 if (dx == 0 or dy == 0) else 0.58
                                glow.px[ny][nx] = (clamp(r * factor), clamp(g * factor), clamp(b * factor), 145)
        img.save(os.path.join(out_dir, f'{elem}_wyvern.png'))
        glow.save(os.path.join(out_dir, f'{elem}_wyvern_glow.png'))
    print('Generated 4x2 wyvern mob & glow textures.')


def recolor_equipment_from_dragonscale():
    eq_dir = os.path.join(ASSETS, 'textures', 'entity', 'equipment')
    templates = {
        'humanoid': PNGImage.load(os.path.join(eq_dir, 'humanoid', 'dragonscale.png')),
        'humanoid_baby': PNGImage.load(os.path.join(eq_dir, 'humanoid_baby', 'dragonscale.png')),
        'humanoid_leggings': PNGImage.load(os.path.join(eq_dir, 'humanoid_leggings', 'dragonscale.png')),
        'wings': PNGImage.load(os.path.join(eq_dir, 'wings', 'dragonscale.png')),
        'horns': PNGImage.load(os.path.join(eq_dir, 'dragonscale_horns.png')),
    }

    for elem, pal in WYVERN_PALETTES.items():
        prefix = pal['armor']
        for kind, src in templates.items():
            dst = PNGImage(src.w, src.h)
            for y in range(src.h):
                for x in range(src.w):
                    r, g, b, a = src.get(x, y)
                    if a < 16:
                        continue
                    lum = (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
                    is_bone = (g > r * 0.68 and b > r * 0.45 and lum > 0.35) or (kind == 'horns')
                    is_gold_wing = (kind == 'wings' and r > 180 and g > 110 and b < 90)
                    if kind == 'horns':
                        col = lerp_rgb(pal['horn_dark'], pal['horn_light'], min(1.0, lum * 1.15))
                    elif is_gold_wing:
                        col = lerp_rgb(pal['accent_soft'], pal['accent'], min(1.0, lum * 1.1))
                    elif is_bone:
                        t = max(0.0, min(1.0, (lum - 0.32) / 0.58))
                        if elem in ('earth', 'fire'):
                            col = lerp_rgb(pal['belly_dark'], pal['belly_light'], t)
                        elif elem == 'ice':
                            col = lerp_rgb(pal['pauldron_dark'], pal['pauldron_light'], t)
                        else:
                            col = lerp_rgb(pal['pauldron_dark'], pal['accent'], t)
                    else:
                        t = max(0.0, min(1.0, (lum - 0.10) / 0.48))
                        if kind == 'wings':
                            col = lerp_rgb(pal['wing_dark'], pal['wing_light'], t)
                        else:
                            col = lerp_rgb(pal['scale_dark'], pal['scale_light'], t)
                            if t > 0.78 and elem in ('fire', 'ice', 'lightning'):
                                col = lerp_rgb(col, pal['accent'], 0.32)
                            elif t > 0.78 and elem == 'earth':
                                col = lerp_rgb(col, pal['pauldron_mid'], 0.35)
                    dst.put(x, y, (*col, a))

            out_path = os.path.join(eq_dir, f'{prefix}_horns.png') if kind == 'horns' else os.path.join(eq_dir, kind, f'{prefix}.png')
            dst.save(out_path)
    print('Generated 4 sets of worn armor, leggings, baby armor, glider wings, and horn textures.')


def copy_staged_icons():
    dst_dir = os.path.join(ASSETS, 'textures', 'item')
    os.makedirs(dst_dir, exist_ok=True)
    items = []
    for elem, pal in WYVERN_PALETTES.items():
        items.append(f'{elem}_wyvern_scale')
        items.append(f'{elem}_wyvern_spawn_egg')
        for slot in ('helmet', 'chestplate', 'leggings', 'boots'):
            items.append(f'{pal["armor"]}_{slot}')

    for name in items:
        src = os.path.join(STAGED_ICONS, f'{name}.png')
        dst = os.path.join(dst_dir, f'{name}.png')
        if not os.path.exists(src):
            raise FileNotFoundError(f'Missing staged icon: {src}')
        shutil.copy2(src, dst)
    print(f'Copied {len(items)} staged 16x16 Jappa item icons.')
    return items


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, indent=2)
        f.write('\n')


def generate_jsons(item_names):
    for elem, pal in WYVERN_PALETTES.items():
        p = pal['armor']
        write_json(os.path.join(ASSETS, 'equipment', f'{p}.json'), {
            'layers': {
                'humanoid': [{'texture': f'tomyen:{p}'}],
                'humanoid_baby': [{'texture': f'tomyen:{p}'}],
                'humanoid_leggings': [{'texture': f'tomyen:{p}'}],
                'wings': [{'texture': f'tomyen:{p}'}],
            }
        })

    for name in item_names:
        write_json(os.path.join(ASSETS, 'items', f'{name}.json'), {
            'model': {
                'type': 'minecraft:model',
                'model': f'tomyen:item/{name}',
            }
        })
        write_json(os.path.join(ASSETS, 'models', 'item', f'{name}.json'), {
            'parent': 'minecraft:item/generated',
            'textures': {
                'layer0': f'tomyen:item/{name}',
            }
        })

    patterns = {
        'helmet': ['SSS', 'SNS'],
        'chestplate': ['SNS', 'SSS', 'SSS'],
        'leggings': ['SSS', 'SNS', 'S S'],
        'boots': ['SNS', 'S S'],
    }
    for elem, pal in WYVERN_PALETTES.items():
        p = pal['armor']
        scale_id = f'tomyen:{elem}_wyvern_scale'
        write_json(os.path.join(DATA, 'tags', 'item', f'repairs_{p}_armor.json'), {
            'values': [scale_id]
        })
        for slot, pattern in patterns.items():
            recipe_id = f'{p}_{slot}'
            write_json(os.path.join(DATA, 'recipe', f'{recipe_id}.json'), {
                'type': 'minecraft:crafting_shaped',
                'category': 'equipment',
                'key': {
                    'N': 'minecraft:netherite_scrap',
                    'S': scale_id,
                },
                'pattern': pattern,
                'result': {
                    'count': 1,
                    'id': f'tomyen:{recipe_id}',
                },
            })
            write_json(os.path.join(DATA, 'advancement', 'recipes', 'combat', f'{recipe_id}.json'), {
                'parent': 'minecraft:recipes/root',
                'criteria': {
                    'has_scale': {
                        'conditions': {
                            'items': [{'items': scale_id}]
                        },
                        'trigger': 'minecraft:inventory_changed',
                    },
                    'has_the_recipe': {
                        'conditions': {'recipes': f'tomyen:{recipe_id}'},
                        'trigger': 'minecraft:recipe_unlocked',
                    },
                },
                'requirements': [['has_scale', 'has_the_recipe']],
                'rewards': {'recipes': [f'tomyen:{recipe_id}']},
            })

    for elem in WYVERN_PALETTES:
        write_json(os.path.join(DATA, 'loot_table', 'entities', f'{elem}_wyvern.json'), {
            'type': 'minecraft:entity',
            'pools': [
                {
                    'rolls': 1,
                    'entries': [{
                        'type': 'minecraft:item',
                        'name': f'tomyen:{elem}_wyvern_scale',
                        'modifier': [
                            {
                                'type': 'minecraft:set_count',
                                'count': {'type': 'minecraft:uniform', 'min': 3, 'max': 5},
                            },
                            {
                                'type': 'minecraft:enchanted_count_increase',
                                'count': {'type': 'minecraft:uniform', 'min': 0.0, 'max': 1.0},
                                'enchantment': 'minecraft:looting',
                            },
                        ],
                    }],
                },
                {
                    'rolls': 1,
                    'entries': [{
                        'type': 'minecraft:item',
                        'name': 'tomyen:fossilized_dragon_bone',
                        'modifier': [
                            {
                                'type': 'minecraft:set_count',
                                'count': {'type': 'minecraft:uniform', 'min': 2, 'max': 3},
                            },
                            {
                                'type': 'minecraft:enchanted_count_increase',
                                'count': {'type': 'minecraft:uniform', 'min': 0.0, 'max': 1.0},
                                'enchantment': 'minecraft:looting',
                            },
                        ],
                    }],
                },
            ],
            'random_sequence': f'tomyen:entities/{elem}_wyvern',
        })
    print('Generated all equipment, item, model, tag, recipe, advancement, and loot table JSONs.')


def update_lang():
    lang_path = os.path.join(ASSETS, 'lang', 'en_us.json')
    with open(lang_path, 'r', encoding='utf-8') as f:
        lang = json.load(f)

    additions = {
        'entity.tomyen.earth_wyvern': 'Earth Wyvern',
        'entity.tomyen.fire_wyvern': 'Fire Wyvern',
        'entity.tomyen.ice_wyvern': 'Ice Wyvern',
        'entity.tomyen.lightning_wyvern': 'Lightning Wyvern',
        'entity.tomyen.wyvern_breath': 'Wyvern Breath',

        'item.tomyen.earth_wyvern_scale': 'Earth Wyvern Scale',
        'item.tomyen.fire_wyvern_scale': 'Fire Wyvern Scale',
        'item.tomyen.ice_wyvern_scale': 'Ice Wyvern Scale',
        'item.tomyen.lightning_wyvern_scale': 'Lightning Wyvern Scale',

        'tooltip.tomyen.earth_wyvern_scale': 'Forges Quakescale Dragonscale Armor (Seismic Slam & Glider Wings).',
        'tooltip.tomyen.fire_wyvern_scale': 'Forges Emberscale Dragonscale Armor (Thermal Updraft & Glider Wings).',
        'tooltip.tomyen.ice_wyvern_scale': 'Forges Glacierscale Dragonscale Armor (Permafrost Carapace & Glider Wings).',
        'tooltip.tomyen.lightning_wyvern_scale': 'Forges Stormscale Dragonscale Armor (Static Dive & Glider Wings).',

        'item.tomyen.earth_wyvern_spawn_egg': 'Earth Wyvern Spawn Egg',
        'item.tomyen.fire_wyvern_spawn_egg': 'Fire Wyvern Spawn Egg',
        'item.tomyen.ice_wyvern_spawn_egg': 'Ice Wyvern Spawn Egg',
        'item.tomyen.lightning_wyvern_spawn_egg': 'Lightning Wyvern Spawn Egg',

        'item.tomyen.quakescale_helmet': 'Quakescale Helmet',
        'item.tomyen.quakescale_chestplate': 'Quakescale Chestplate',
        'item.tomyen.quakescale_leggings': 'Quakescale Leggings',
        'item.tomyen.quakescale_boots': 'Quakescale Boots',

        'item.tomyen.emberscale_helmet': 'Emberscale Helmet',
        'item.tomyen.emberscale_chestplate': 'Emberscale Chestplate',
        'item.tomyen.emberscale_leggings': 'Emberscale Leggings',
        'item.tomyen.emberscale_boots': 'Emberscale Boots',

        'item.tomyen.glacierscale_helmet': 'Glacierscale Helmet',
        'item.tomyen.glacierscale_chestplate': 'Glacierscale Chestplate',
        'item.tomyen.glacierscale_leggings': 'Glacierscale Leggings',
        'item.tomyen.glacierscale_boots': 'Glacierscale Boots',

        'item.tomyen.stormscale_helmet': 'Stormscale Helmet',
        'item.tomyen.stormscale_chestplate': 'Stormscale Chestplate',
        'item.tomyen.stormscale_leggings': 'Stormscale Leggings',
        'item.tomyen.stormscale_boots': 'Stormscale Boots',

        'setbonus.tomyen.quakescale.name': 'Seismic Slam',
        'setbonus.tomyen.quakescale.desc': 'High knockback resistance, 50% fall damage reduction, 3 glider flaps, and heavy dive-landings trigger an AoE seismic shockwave.',
        'setbonus.tomyen.emberscale.name': 'Thermal Updraft',
        'setbonus.tomyen.emberscale.desc': 'Full fire & lava immunity, fast lava swimming, ignites melee attackers, and grants extra wing-flap lift over fire/lava or in the Nether.',
        'setbonus.tomyen.glacierscale.name': 'Permafrost Carapace',
        'setbonus.tomyen.glacierscale.desc': 'Freeze & powder-snow immunity, 3 glider flaps, chills melee attackers with Slowness II + frost, and dive-landings release a frost ring.',
        'setbonus.tomyen.stormscale.name': 'Static Dive',
        'setbonus.tomyen.stormscale.desc': 'Faster glide speed, full lightning immunity, a 4th wing flap during storms, and swooping/landing near foes chains lightning.',
    }

    lang.update(additions)
    with open(lang_path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(lang, f, indent=2, ensure_ascii=False)
        f.write('\n')
    print(f'Updated en_us.json with {len(additions)} localization keys.')


if __name__ == '__main__':
    build_wyvern_mob_textures()
    recolor_equipment_from_dragonscale()
    items = copy_staged_icons()
    generate_jsons(items)
    update_lang()
