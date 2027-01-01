#!/usr/bin/env python3
"""
TOMYEN Chunky Corner-to-Corner Framed 3D GUI Auto-Framer
========================================================
Computes exact Minecraft 26.3 ItemTransform.apply() `display.gui` transforms
and sets `"gui_light": "front"` across a 3D item and ALL its variants/attachments
(no_iron_sights/*, attachment/*, *_spin_*, *_barrels_*, *_slide_*, etc.).

Usage:
  python tools/frame_3d_gui.py --item akm --preset rifle
  python tools/frame_3d_gui.py --item grave_auger --preset machine --composite grave_auger,grave_auger_spin_0
  python tools/frame_3d_gui.py --item my_block --block-item --preset iso_block
"""
import argparse, json, math, os

REPO_ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), '..'))
ASSETS_ROOT = os.path.join(REPO_ROOT, 'src', 'main', 'resources', 'assets', 'tomyen')
ITEMS_DIR = os.path.join(ASSETS_ROOT, 'items')
MODELS_ITEM_DIR = os.path.join(ASSETS_ROOT, 'models', 'item')
MODELS_BLOCK_DIR = os.path.join(ASSETS_ROOT, 'models', 'block')

def v_sub(a, b): return (a[0]-b[0], a[1]-b[1], a[2]-b[2])
def v_add(a, b): return (a[0]+b[0], a[1]+b[1], a[2]+b[2])
def v_mul(a, s): return (a[0]*s, a[1]*s, a[2]*s)
def v_dot(a, b): return a[0]*b[0] + a[1]*b[1] + a[2]*b[2]
def v_cross(a, b): return (a[1]*b[2]-a[2]*b[1], a[2]*b[0]-a[0]*b[2], a[0]*b[1]-a[1]*b[0])
def v_norm(a):
    l = math.sqrt(v_dot(a, a))
    return (a[0]/l, a[1]/l, a[2]/l) if l > 1e-12 else (0.0, 1.0, 0.0)

def mat_mul(A, B):
    return [[sum(A[i][k]*B[k][j] for k in range(3)) for j in range(3)] for i in range(3)]

def mat_vec(M, v):
    return (
        M[0][0]*v[0] + M[0][1]*v[1] + M[0][2]*v[2],
        M[1][0]*v[0] + M[1][1]*v[1] + M[1][2]*v[2],
        M[2][0]*v[0] + M[2][1]*v[1] + M[2][2]*v[2],
    )

def rot_x(deg):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return [[1,0,0],[0,c,-s],[0,s,c]]

def rot_y(deg):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return [[c,0,s],[0,1,0],[-s,0,c]]

def rot_z(deg):
    r = math.radians(deg); c, s = math.cos(r), math.sin(r)
    return [[c,-s,0],[s,c,0],[0,0,1]]

def rot_xyz_matrix(rx, ry, rz):
    return mat_mul(rot_x(rx), mat_mul(rot_y(ry), rot_z(rz)))

def camera_to_mc_euler(yaw_deg, pitch_deg, roll_deg):
    """Convert orthographic camera (yaw, pitch, roll) to exact JOML Quaternionf.rotationXYZ(rx, ry, rz)."""
    yaw, pitch, roll = math.radians(yaw_deg), math.radians(pitch_deg), math.radians(roll_deg)
    cam_dir = v_norm((math.sin(yaw)*math.cos(pitch), math.sin(pitch), -math.cos(yaw)*math.cos(pitch)))
    base_right = v_norm(v_cross((0.0, 1.0, 0.0), cam_dir))
    base_up = v_norm(v_cross(cam_dir, base_right))
    cr, sr = math.cos(roll), math.sin(roll)
    cam_right = v_norm(v_sub(v_mul(base_right, cr), v_mul(base_up, sr)))
    cam_up    = v_norm(v_add(v_mul(base_right, sr), v_mul(base_up, cr)))
    M = [list(cam_right), list(cam_up), list(cam_dir)]
    sy = max(-1.0, min(1.0, M[0][2]))
    ry = math.asin(sy)
    if abs(abs(sy) - 1.0) > 1e-6:
        rx = math.atan2(-M[1][2], M[2][2])
        rz = math.atan2(-M[0][1], M[0][0])
    else:
        rx = math.atan2(M[2][1], M[1][1])
        rz = 0.0
    return [round(math.degrees(rx), 2), round(math.degrees(ry), 2), round(math.degrees(rz), 2)]

PRESETS = {
    'rifle':     (camera_to_mc_euler(78.0, 12.0, 44.0),  'Z', 1.02, 1.58),
    'pistol':    (camera_to_mc_euler(74.0, 14.0, 32.0),  'Z', 0.96, 1.30),
    'machine':   (camera_to_mc_euler(66.0, 18.0, 34.0),  'Z', 0.98, 1.35),
    'xy_diag':   ([10.0, -14.0, 0.0],                    None, 1.04, 1.00),
    'xy_flip':   ([10.0, 166.0, 0.0],                    None, 1.08, 1.00),
    'side_up':   (camera_to_mc_euler(78.0, 12.0, -44.0), 'Y', 1.04, 1.58),
    'bow_up':    (camera_to_mc_euler(-76.0, 12.0, -40.0),'Y', 1.00, 1.30),
    'front_up':  ([12.0, 158.0, 42.0],                   'Y', 1.05, 1.58),
    'iso_block': ([30.0, 225.0, 0.0],                    None, 0.88, 1.00),
}

def rot_elem_point(p, rot):
    if not rot:
        return p
    orig = tuple(rot.get('origin', [0.0, 0.0, 0.0]))
    q = v_sub(p, orig)
    if 'axis' in rot and rot['axis'] is not None:
        ang = float(rot.get('angle', 0.0))
        ax = rot['axis']
        if ax == 'x': q = mat_vec(rot_x(ang), q)
        elif ax == 'y': q = mat_vec(rot_y(ang), q)
        elif ax == 'z': q = mat_vec(rot_z(ang), q)
    else:
        q = mat_vec(rot_x(float(rot.get('x', 0.0))), q)
        q = mat_vec(rot_y(float(rot.get('y', 0.0))), q)
        q = mat_vec(rot_z(float(rot.get('z', 0.0))), q)
    return v_add(q, orig)

def load_corners(model_paths):
    corners = []
    for mp in model_paths:
        if not os.path.exists(mp): continue
        d = json.load(open(mp, encoding='utf-8'))
        for el in d.get('elements', []):
            f, t, rot = el['from'], el['to'], el.get('rotation')
            for x in (f[0], t[0]):
                for y in (f[1], t[1]):
                    for z in (f[2], t[2]):
                        corners.append(rot_elem_point((float(x), float(y), float(z)), rot))
    return corners

def compute_gui_transform(model_paths, euler_deg, fill_frac=1.00, length_axis=None, max_boost=1.58):
    corners = load_corners(model_paths)
    if not corners:
        return None
    xs0 = [c[0] for c in corners]; ys0 = [c[1] for c in corners]; zs0 = [c[2] for c in corners]
    dx, dy, dz = max(xs0)-min(xs0), max(ys0)-min(ys0), max(zs0)-min(zs0)
    txS = tyS = tzS = 1.0
    if length_axis == 'Z':
        aspect = dz / max(dy, dx, 1.0)
        if aspect > 1.65:
            b = 1.0 + min(1.0, (aspect - 1.65) / 1.55) * (max_boost - 1.0)
            txS = tyS = b
    elif length_axis == 'Y':
        aspect = dy / max(dx, dz, 1.0)
        if aspect > 1.55:
            b = 1.0 + min(1.0, (aspect - 1.55) / 1.45) * (max_boost - 1.0)
            txS = tzS = b
    elif length_axis == 'X':
        aspect = dx / max(dy, dz, 1.0)
        if aspect > 1.65:
            b = 1.0 + min(1.0, (aspect - 1.65) / 1.55) * (max_boost - 1.0)
            tyS = tzS = b

    M = rot_xyz_matrix(euler_deg[0], euler_deg[1], euler_deg[2])
    xs, ys = [], []
    for c in corners:
        v = v_sub(c, (8.0, 8.0, 8.0))
        p = mat_vec(M, (v[0]*txS, v[1]*tyS, v[2]*tzS))
        xs.append(p[0]); ys.append(p[1])
    span = max(max(xs) - min(xs), max(ys) - min(ys), 2.0)
    base_s = max(0.18, min(2.4, (16.0 * fill_frac) / span))
    tx = max(-79.0, min(79.0, -((min(xs)+max(xs))*0.5) * base_s))
    ty = max(-79.0, min(79.0, -((min(ys)+max(ys))*0.5) * base_s))
    return {
        'rotation': [round(euler_deg[0], 2), round(euler_deg[1], 2), round(euler_deg[2], 2)],
        'translation': [round(tx, 2), round(ty, 2), 0],
        'scale': [round(base_s*txS, 3), round(base_s*tyS, 3), round(base_s*tzS, 3)],
    }

def collect_model_rels(obj, out):
    if isinstance(obj, dict):
        if obj.get('type') == 'minecraft:model' and 'model' in obj:
            m = obj['model']
            if m.startswith('tomyen:item/'):
                out.add(m[len('tomyen:item/'):])
        for v in obj.values(): collect_model_rels(v, out)
    elif isinstance(obj, list):
        for v in obj: collect_model_rels(v, out)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--item', required=True, help='Item id (e.g. akm)')
    ap.add_argument('--preset', default='rifle', choices=list(PRESETS.keys()))
    ap.add_argument('--composite', default='', help='Comma-separated idle composite model names (relative to models/item)')
    ap.add_argument('--fill', type=float, default=None)
    ap.add_argument('--max-boost', type=float, default=None)
    args = ap.parse_args()

    euler, lax, def_fill, def_boost = PRESETS[args.preset]
    fill = args.fill if args.fill is not None else def_fill
    max_boost = args.max_boost if args.max_boost is not None else def_boost

    ip = os.path.join(ITEMS_DIR, args.item + '.json')
    all_rels = set()
    if os.path.exists(ip):
        collect_model_rels(json.load(open(ip, encoding='utf-8')), all_rels)
    if not all_rels:
        all_rels = {args.item}

    idle_rels = [s.strip() for s in args.composite.split(',') if s.strip()] or [args.item]
    idle_paths = [os.path.join(MODELS_ITEM_DIR, r.replace('/', os.sep) + '.json') for r in idle_rels]
    gui_tf = compute_gui_transform(idle_paths, euler, fill, lax, max_boost)
    if not gui_tf:
        raise SystemExit(f'No elements found in {idle_paths}')

    updated = 0
    for rel in sorted(all_rels):
        mp = os.path.join(MODELS_ITEM_DIR, rel.replace('/', os.sep) + '.json')
        if not os.path.exists(mp): continue
        md = json.load(open(mp, encoding='utf-8'))
        md['gui_light'] = 'front'
        md.setdefault('display', {})['gui'] = gui_tf
        with open(mp, 'w', encoding='utf-8', newline='\n') as f:
            json.dump(md, f, indent=2); f.write('\n')
        updated += 1
    print(f'Framed {args.item}: {updated} model JSONs -> {gui_tf}')

if __name__ == '__main__':
    main()
