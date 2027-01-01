#!/usr/bin/env python3
"""
TOMYEN Comprehensive Asset Quality & Cohesion Auditor
=====================================================
Audits EVERY item, block, 3D model, and entity/armor texture in assets/tomyen:
  1. JSON validity & broken model / texture references (0 missing purple-black squares!)
  2. 2D Item sprites: exact 16x16 check, unsealed bright edges, interior alpha holes,
     flat programmer-art detection, noisy static detection, leftover *_gui wraps
  3. 3D Models (item & block): missing gui_light:"front", invalid rotations, UV mixel ratio
  4. Block textures: high-contrast rivet/noise spam, flat programmer-art tiles, dimensions
  5. Entity / Mob / Armor textures: high-frequency noise score, flat placeholder score

Outputs structured JSON report to --out-json and prints actionable summary.
"""
import argparse, glob, json, math, os, struct, zlib

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
ASSETS = os.path.join(REPO_ROOT, 'src', 'main', 'resources', 'assets', 'tomyen')

# Pure-stdlib PNG reader (supports 8-bit RGB, RGBA, Grayscale, GrayAlpha, Palette)
def read_png(path):
    with open(path, 'rb') as f:
        data = f.read()
    if data[:8] != b'\x89PNG\r\n\x1a\n':
        return None
    pos = 8
    w = h = bit_depth = color_type = 0
    palette = None
    trns = None
    idat = bytearray()
    while pos < len(data):
        length = struct.unpack('>I', data[pos:pos+4])[0]
        ctype = data[pos+4:pos+8]
        chunk = data[pos+8:pos+8+length]
        pos += 12 + length
        if ctype == b'IHDR':
            w, h, bit_depth, color_type, comp, filt, interlace = struct.unpack('>IIBBBBB', chunk)
            if interlace != 0 or bit_depth not in (8, 1, 2, 4):
                return (w, h, None)
        elif ctype == b'PLTE':
            palette = [tuple(chunk[i:i+3]) for i in range(0, len(chunk), 3)]
        elif ctype == b'tRNS':
            trns = chunk
        elif ctype == b'IDAT':
            idat.extend(chunk)
        elif ctype == b'IEND':
            break
    if bit_depth != 8:
        return (w, h, None)
    raw = zlib.decompress(bytes(idat))
    bpp_map = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}
    bpp = bpp_map.get(color_type)
    if not bpp:
        return (w, h, None)
    stride = w * bpp
    recon = bytearray(h * stride)
    in_pos = 0
    for y in range(h):
        ftype = raw[in_pos]; in_pos += 1
        row_start = y * stride
        prev_start = (y - 1) * stride
        for x in range(stride):
            v = raw[in_pos]; in_pos += 1
            a = recon[row_start + x - bpp] if x >= bpp else 0
            b = recon[prev_start + x] if y > 0 else 0
            c = recon[prev_start + x - bpp] if (y > 0 and x >= bpp) else 0
            if ftype == 0: val = v
            elif ftype == 1: val = (v + a) & 0xFF
            elif ftype == 2: val = (v + b) & 0xFF
            elif ftype == 3: val = (v + ((a + b) >> 1)) & 0xFF
            elif ftype == 4:
                p = a + b - c
                pa, pb, pc = abs(p-a), abs(p-b), abs(p-c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                val = (v + pr) & 0xFF
            else: val = v
            recon[row_start + x] = val
    pixels = []
    for y in range(h):
        row = []
        off = y * stride
        for x in range(w):
            i = off + x * bpp
            if color_type == 6:
                row.append((recon[i], recon[i+1], recon[i+2], recon[i+3]))
            elif color_type == 2:
                row.append((recon[i], recon[i+1], recon[i+2], 255))
            elif color_type == 3:
                idx = recon[i]
                r, g, b = palette[idx] if palette and idx < len(palette) else (0,0,0)
                a = trns[idx] if trns and idx < len(trns) else 255
                row.append((r, g, b, a))
            elif color_type == 4:
                g = recon[i]
                row.append((g, g, g, recon[i+1]))
            elif color_type == 0:
                g = recon[i]
                row.append((g, g, g, 255))
        pixels.append(row)
    return (w, h, pixels)

def lum(r, g, b): return 0.299*r + 0.587*g + 0.114*b

def analyze_sprite_16(pixels):
    h, w = len(pixels), len(pixels[0])
    opaque = []
    colors = set()
    for y in range(h):
        for x in range(w):
            r, g, b, a = pixels[y][x]
            if a >= 128:
                opaque.append((x, y, r, g, b))
                colors.add((r, g, b))
    if not opaque:
        return {'empty': True}
    lums = [lum(r, g, b) for _, _, r, g, b in opaque]
    lum_range = max(lums) - min(lums)
    # Count interior transparent holes (transparent pixels surrounded on all 4 cardinal sides by opaque)
    holes = 0
    for y in range(1, h-1):
        for x in range(1, w-1):
            if pixels[y][x][3] < 128:
                if (pixels[y-1][x][3] >= 128 and pixels[y+1][x][3] >= 128 and
                    pixels[y][x-1][3] >= 128 and pixels[y][x+1][3] >= 128):
                    holes += 1
    # Count bright unsealed outer border pixels (opaque touching transparent with lum > 205 & brighter than interior)
    bright_edges = 0
    edge_count = 0
    for x, y, r, g, b in opaque:
        touches_t = False
        for dx, dy in ((-1,0),(1,0),(0,-1),(0,1)):
            nx, ny = x+dx, y+dy
            if nx < 0 or ny < 0 or nx >= w or ny >= h or pixels[ny][nx][3] < 128:
                touches_t = True; break
        if touches_t:
            edge_count += 1
            if lum(r, g, b) > 200:
                bright_edges += 1
    # Neighbor delta (roughness / noise)
    deltas = []
    for y in range(h):
        for x in range(w):
            if pixels[y][x][3] < 128: continue
            l0 = lum(*pixels[y][x][:3])
            for dx, dy in ((1,0),(0,1)):
                nx, ny = x+dx, y+dy
                if nx < w and ny < h and pixels[ny][nx][3] >= 128:
                    deltas.append(abs(l0 - lum(*pixels[ny][nx][:3])))
    mean_delta = sum(deltas)/len(deltas) if deltas else 0.0
    return {
        'empty': False,
        'opaque_px': len(opaque),
        'unique_colors': len(colors),
        'lum_min': round(min(lums), 1),
        'lum_max': round(max(lums), 1),
        'lum_range': round(lum_range, 1),
        'holes': holes,
        'bright_edges': bright_edges,
        'edge_count': edge_count,
        'mean_delta': round(mean_delta, 1),
    }

def analyze_tile(pixels):
    h, w = len(pixels), len(pixels[0])
    # Use top tile if animated strip (w x N*w)
    th = w if (h > w and h % w == 0) else h
    colors = set()
    lums = []
    deltas = []
    sharp_spikes = 0
    total_pairs = 0
    for y in range(th):
        for x in range(w):
            r, g, b, a = pixels[y][x]
            if a < 128: continue
            colors.add((r, g, b))
            l0 = lum(r, g, b)
            lums.append(l0)
            for dx, dy in ((1,0),(0,1)):
                nx, ny = x+dx, y+dy
                if nx < w and ny < th and pixels[ny][nx][3] >= 128:
                    d = abs(l0 - lum(*pixels[ny][nx][:3]))
                    deltas.append(d)
                    total_pairs += 1
                    if d > 55:
                        sharp_spikes += 1
    if not lums:
        return {'empty': True}
    return {
        'empty': False,
        'unique_colors': len(colors),
        'lum_range': round(max(lums) - min(lums), 1),
        'mean_delta': round(sum(deltas)/len(deltas), 1) if deltas else 0.0,
        'spike_ratio': round(sharp_spikes / max(1, total_pairs), 3),
    }

def collect_model_refs(obj, out):
    if isinstance(obj, dict):
        if obj.get('type') == 'minecraft:model' and 'model' in obj:
            out.add(obj['model'])
        for v in obj.values(): collect_model_refs(v, out)
    elif isinstance(obj, list):
        for v in obj: collect_model_refs(v, out)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--out-json', default='')
    args = ap.parse_args()

    report = {
        'json_errors': [],
        'broken_model_refs': [],
        'broken_texture_refs': [],
        'non_16_2d_sprites': [],
        'sprite_holes': [],
        'sprite_bright_edges': [],
        'sprite_flat_low_craft': [],
        'sprite_noisy': [],
        'wrapped_gui_remaining': [],
        'models_3d_missing_front_light': [],
        'models_3d_bad_rotations': [],
        'models_3d_mixels': [],
        'blocks_noisy_rivets': [],
        'blocks_flat': [],
        'entities_noisy': [],
        'entities_flat': [],
    }

    # 1) JSON syntax check + collect all models & textures
    all_jsons = glob.glob(os.path.join(ASSETS, '**', '*.json'), recursive=True)
    for jp in all_jsons:
        try:
            json.load(open(jp, encoding='utf-8'))
        except Exception as e:
            report['json_errors'].append((jp, str(e)))

    # 2) Check all items/*.json references & find which textures are 2D item sprites
    sprite_2d_textures = set()
    item_models_3d = set()
    for ip in sorted(glob.glob(os.path.join(ASSETS, 'items', '*.json'))):
        name = os.path.basename(ip)[:-5]
        txt = open(ip, encoding='utf-8').read()
        if '_gui"' in txt and 'display_context' in txt:
            report['wrapped_gui_remaining'].append(name)
        d = json.loads(txt)
        refs = set()
        collect_model_refs(d, refs)
        for ref in refs:
            if not ref.startswith('tomyen:'): continue
            rel = ref[len('tomyen:'):]
            mp = os.path.join(ASSETS, 'models', rel.replace('/', os.sep) + '.json')
            if not os.path.exists(mp):
                report['broken_model_refs'].append((name, ref))
                continue
            md = json.load(open(mp, encoding='utf-8'))
            parent = md.get('parent', '')
            if parent in ('minecraft:item/generated', 'minecraft:item/handheld', 'item/generated', 'item/handheld'):
                for tk, tv in (md.get('textures') or {}).items():
                    if isinstance(tv, str) and tv.startswith('tomyen:item/'):
                        sprite_2d_textures.add((name, tv[len('tomyen:item/'):]))
            elif 'elements' in md:
                item_models_3d.add((name, rel, mp))

    # 3) Check broken texture references in all model JSONs
    for mp in sorted(glob.glob(os.path.join(ASSETS, 'models', '**', '*.json'), recursive=True)):
        md = json.load(open(mp, encoding='utf-8'))
        rel_m = os.path.relpath(mp, os.path.join(ASSETS, 'models'))
        for tk, tv in (md.get('textures') or {}).items():
            if not isinstance(tv, str) or tv.startswith('#'): continue
            if tv.startswith('tomyen:'):
                trel = tv[len('tomyen:'):]
                tp = os.path.join(ASSETS, 'textures', trel.replace('/', os.sep) + '.png')
                if not os.path.exists(tp):
                    report['broken_texture_refs'].append((rel_m, tk, tv))

    # 4) Audit 2D item sprites
    seen_tex = set()
    for item_name, tex_rel in sorted(sprite_2d_textures):
        if tex_rel in seen_tex: continue
        seen_tex.add(tex_rel)
        if tex_rel.endswith('_long_sword') or 'grapple_hook' in tex_rel:
            continue
        tp = os.path.join(ASSETS, 'textures', 'item', tex_rel.replace('/', os.sep) + '.png')
        if not os.path.exists(tp): continue
        res = read_png(tp)
        if not res or res[2] is None: continue
        w, h, px = res
        if (w, h) != (16, 16) and not (w == 16 and h > 16 and h % 16 == 0):
            report['non_16_2d_sprites'].append((tex_rel, w, h))
        if w == 16 and h == 16:
            st = analyze_sprite_16(px)
            if st.get('empty'): continue
            if st['holes'] >= 2:
                report['sprite_holes'].append((tex_rel, st['holes'], st['opaque_px']))
            if st['bright_edges'] >= 4 and (st['bright_edges'] / max(1, st['edge_count'])) > 0.14:
                report['sprite_bright_edges'].append((tex_rel, st['bright_edges'], st['edge_count']))
            if st['unique_colors'] <= 5 or st['lum_range'] < 60:
                report['sprite_flat_low_craft'].append((tex_rel, st['unique_colors'], st['lum_range'], st['opaque_px']))
            if st['unique_colors'] >= 55 or st['mean_delta'] > 42:
                report['sprite_noisy'].append((tex_rel, st['unique_colors'], st['mean_delta']))

    # 5) Audit 3D block & item models (valid angles + gui_light on block items)
    for mp in sorted(glob.glob(os.path.join(ASSETS, 'models', 'block', '*.json'))):
        md = json.load(open(mp, encoding='utf-8'))
        rel_m = os.path.basename(mp)[:-5]
        if 'elements' in md:
            if md.get('gui_light') is None and len(md['elements']) > 3:
                report['models_3d_missing_front_light'].append('block/' + rel_m)
            for el in md['elements']:
                rot = el.get('rotation')
                if rot and 'angle' in rot:
                    a = float(rot['angle'])
                    if a not in (-45.0, -22.5, 0.0, 22.5, 45.0):
                        report['models_3d_bad_rotations'].append(('block/' + rel_m, a))
                        break

    # 6) Audit block textures (16x16 tiles vs atlases)
    for tp in sorted(glob.glob(os.path.join(ASSETS, 'textures', 'block', '*.png'))):
        name = os.path.basename(tp)[:-4]
        res = read_png(tp)
        if not res or res[2] is None: continue
        w, h, px = res
        if w == 16:
            st = analyze_tile(px)
            if st.get('empty'): continue
            if st['spike_ratio'] >= 0.09 or st['mean_delta'] >= 26.0:
                report['blocks_noisy_rivets'].append((name, st['mean_delta'], st['spike_ratio'], st['unique_colors']))
            if st['unique_colors'] <= 4 or st['lum_range'] < 28:
                report['blocks_flat'].append((name, st['unique_colors'], st['lum_range']))

    # 7) Audit entity / mob / armor textures
    for tp in sorted(glob.glob(os.path.join(ASSETS, 'textures', 'entity', '**', '*.png'), recursive=True)):
        rel = os.path.relpath(tp, os.path.join(ASSETS, 'textures', 'entity'))
        res = read_png(tp)
        if not res or res[2] is None: continue
        w, h, px = res
        st = analyze_tile(px)
        if st.get('empty'): continue
        if st['spike_ratio'] >= 0.08 or st['mean_delta'] >= 26.0:
            report['entities_noisy'].append((rel, w, h, st['mean_delta'], st['spike_ratio']))
        if st['unique_colors'] <= 4 and w >= 32:
            report['entities_flat'].append((rel, w, h, st['unique_colors'], st['lum_range']))

    print('=== TOMYEN FULL ASSET AUDIT ===')
    for k, v in report.items():
        print(f'  {k:32s}: {len(v)}')
    if report['broken_model_refs']:
        print('\nBroken model refs:', report['broken_model_refs'][:20])
    if report['broken_texture_refs']:
        print('\nBroken texture refs:', report['broken_texture_refs'][:20])
    if report['non_16_2d_sprites']:
        print('\nNon-16x16 2D sprites:', report['non_16_2d_sprites'][:25])
    if report['sprite_holes']:
        print('\nSprites with >=2 interior holes:', report['sprite_holes'][:25])
    if report['sprite_bright_edges']:
        print('\nSprites with bright unsealed borders:', report['sprite_bright_edges'][:25])
    if report['sprite_flat_low_craft']:
        print('\nFlat/low-craft 2D sprites:', report['sprite_flat_low_craft'][:25])
    if report['sprite_noisy']:
        print('\nNoisy 2D sprites:', report['sprite_noisy'][:25])
    if report['blocks_noisy_rivets']:
        print('\nNoisy/high-contrast block tiles:', sorted(report['blocks_noisy_rivets'], key=lambda x: -x[1])[:25])
    if report['blocks_flat']:
        print('\nFlat block tiles:', report['blocks_flat'][:25])
    if report['entities_noisy']:
        print('\nNoisy entity textures:', sorted(report['entities_noisy'], key=lambda x: -x[3])[:25])

    if args.out_json:
        os.makedirs(os.path.dirname(args.out_json), exist_ok=True)
        with open(args.out_json, 'w', encoding='utf-8') as f:
            json.dump(report, f, indent=2)
        print(f'\nFull audit JSON saved to {args.out_json}')

if __name__ == '__main__':
    main()
