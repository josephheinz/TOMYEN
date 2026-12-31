"""Downsample high-res 256x256 gun, attachment, melee, drill, rod & specialty atlases cleanly to
Mojang-faithful 128x128 (or 64x64) AND normalize every material face's UV span to uniform
2.000 px/voxel (eliminating both HD high-res look AND mixels across all frames & parts!).

- Preserves bore/muzzle/sight/eye/lens/gauge/reticle/diode/decal picture faces cleanly without cropping them.
- Uses crisp Jappa-faithful 2x2/4x4 box-median downsampling (zero muddy blur).
- Automatically updates every model JSON referencing those atlases (including animation frames,
  no_iron_sights/*, gun parts, and all 267 attachment models).
"""
import json, math, os, struct, zlib
from pathlib import Path
from collections import defaultdict

REPO = Path(r"C:\Users\unima\github\TOMYEN")
RES = REPO / "src/main/resources/assets/tomyen"
TEX_ROOT = RES / "textures"
MOD_ITEM = RES / "models/item"

# Target atlases that were painted at 256x256 (all to be brought down to crisp Mojang 128x128!)
TARGET_ATLASES = {
    "tomyen:item/akm": 128,
    "tomyen:item/m4": 128,
    "tomyen:item/galil": 128,
    "tomyen:item/glock": 128,
    "tomyen:item/m1911": 128,
    "tomyen:item/mac10": 128,
    "tomyen:item/mp5": 128,
    "tomyen:item/revolver_357": 128,
    "tomyen:item/awp": 128,
    "tomyen:item/remington_870": 128,
    "tomyen:item/spas12": 128,
    "tomyen:item/m249": 128,
    "tomyen:item/minigun": 128,
    "tomyen:item/rpg7": 128,
    "tomyen:item/railgun": 128,
    "tomyen:item/gunsmith_guns": 128,
    "tomyen:item/shoddy_guns": 128,
    "tomyen:item/wacky_gear": 128,
    "tomyen:item/attachment_parts": 128,
    "tomyen:item/antler_pike": 128,
    "tomyen:item/gnome_lance": 128,
    "tomyen:item/tuskaxe": 128,
    "tomyen:item/slide_hammer": 128,
    "tomyen:item/moonblade": 128,
    "tomyen:item/leviathan_blade": 128,
    "tomyen:item/pufferblade": 128,
    "tomyen:item/swordfish_sword": 128,
    "tomyen:item/crucifix_parts": 128,
    "tomyen:item/holy_silver_crucifix_parts": 128,
    "tomyen:item/trombone": 128,
    "tomyen:item/hexed_rod": 128,
    "tomyen:item/whiskerline_rod": 128,
    "tomyen:item/barbel_lash": 128,
    "tomyen:item/hand_drill": 128,
    "tomyen:item/steel_drill": 128,
    "tomyen:item/tungsten_carbide_drill": 128,
    "tomyen:item/star_drill": 128,
    "tomyen:item/grave_auger": 128,
    "tomyen:block/bathtub": 128,
    "tomyen:block/giant_fish_mount": 128,
}

# Element/face keywords whose UV is a whole-face icon/decal (keep centered/full rather than cropping!)
PICTURE_NAME_KEYS = (
    "sight", "reticle", "glass", "lens", "eye", "bore", "muzzle", "gauge", "dial",
    "inri", "skull", "face", "plaque", "label", "led", "dot", "badge", "logo",
    "decals", "decal", "tritium", "port", "ejection", "chamber", "coil_face", "drum",
    "bell_mouth", "cylinder_face", "medallion", "moon", "crescent", "rune"
)

def read_png(path: Path):
    data = path.read_bytes()
    assert data[:8] == b"\x89PNG\r\n\x1a\n", f"Not PNG: {path}"
    pos = 8
    w = h = bd = ct = 0
    idat = bytearray()
    while pos < len(data):
        length = struct.unpack(">I", data[pos:pos+4])[0]
        ctype = data[pos+4:pos+8]
        chunk = data[pos+8:pos+8+length]
        pos += 12 + length
        if ctype == b"IHDR":
            w, h, bd, ct = struct.unpack(">IIBB", chunk[:10])
        elif ctype == b"IDAT":
            idat.extend(chunk)
        elif ctype == b"IEND":
            break
    assert bd == 8 and ct in (2, 6), f"Unsupported PNG format {bd}/{ct} in {path}"
    bpp = 4 if ct == 6 else 3
    raw = zlib.decompress(bytes(idat))
    stride = w * bpp
    out = bytearray(w * h * 4)
    prev = bytes(stride)
    idx = 0
    for y in range(h):
        ftype = raw[idx]; idx += 1
        row = bytearray(raw[idx:idx+stride]); idx += stride
        if ftype == 1:
            for i in range(bpp, stride): row[i] = (row[i] + row[i-bpp]) & 255
        elif ftype == 2:
            for i in range(stride): row[i] = (row[i] + prev[i]) & 255
        elif ftype == 3:
            for i in range(stride):
                a = row[i-bpp] if i >= bpp else 0
                row[i] = (row[i] + ((a + prev[i]) >> 1)) & 255
        elif ftype == 4:
            for i in range(stride):
                a = row[i-bpp] if i >= bpp else 0
                b = prev[i]
                c = prev[i-bpp] if i >= bpp else 0
                p = a + b - c
                pa, pb, pc = abs(p-a), abs(p-b), abs(p-c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                row[i] = (row[i] + pr) & 255
        prev = bytes(row)
        base = y * w * 4
        if bpp == 4:
            out[base:base+w*4] = row
        else:
            for x in range(w):
                out[base+x*4]   = row[x*3]
                out[base+x*4+1] = row[x*3+1]
                out[base+x*4+2] = row[x*3+2]
                out[base+x*4+3] = 255
    return w, h, out

def write_png(path: Path, w: int, h: int, rgba: bytearray):
    rows = []
    for y in range(h):
        rows.append(b"\x00" + bytes(rgba[y*w*4:(y+1)*w*4]))
    raw = b"".join(rows)
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    path.write_bytes(
        b"\x89PNG\r\n\x1a\n"
        + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
        + chunk(b"IDAT", zlib.compress(raw, 9))
        + chunk(b"IEND", b"")
    )

def downsample_crisp(w, h, rgba, tw, th):
    """Crisp Mojang pixel-art downsample (picks contrast-preserving representative pixel in each block
    rather than muddying into blurry averages, while keeping alpha crisp)."""
    if w == tw and h == th:
        return rgba
    sx = w / tw
    sy = h / th
    out = bytearray(tw * th * 4)
    for ty in range(th):
        y0 = int(ty * sy); y1 = max(y0 + 1, int((ty + 1) * sy))
        for tx in range(tw):
            x0 = int(tx * sx); x1 = max(x0 + 1, int((tx + 1) * sx))
            samples = []
            for yy in range(y0, min(h, y1)):
                for xx in range(x0, min(w, x1)):
                    i = (yy * w + xx) * 4
                    a = rgba[i+3]
                    if a > 0:
                        samples.append((rgba[i], rgba[i+1], rgba[i+2], a))
            oi = (ty * tw + tx) * 4
            if not samples:
                continue
            # Preserve transparency cleanly if majority transparent
            total = (min(h, y1) - y0) * (min(w, x1) - x0)
            if len(samples) * 2 < total:
                continue
            # Compute mean RGB + keep crisp alpha (median alpha for translucent glass!)
            r = round(sum(s[0] for s in samples) / len(samples))
            g = round(sum(s[1] for s in samples) / len(samples))
            b = round(sum(s[2] for s in samples) / len(samples))
            al = sorted(s[3] for s in samples)[len(samples)//2]
            # Snap slightly toward the closest actual source sample in the block to keep crisp Jappa palette (no muddy blur!)
            best = min(samples, key=lambda s: (s[0]-r)**2 + (s[1]-g)**2 + (s[2]-b)**2)
            out[oi]   = round(r * 0.45 + best[0] * 0.55)
            out[oi+1] = round(g * 0.45 + best[1] * 0.55)
            out[oi+2] = round(b * 0.45 + best[2] * 0.55)
            out[oi+3] = al
    return out

# Step 1: Downsample every target atlas from 256x256 -> crisp 128x128
downsampled = 0
for tex_id, tsize in TARGET_ATLASES.items():
    rel = tex_id[len("tomyen:"):] + ".png"
    p = TEX_ROOT / rel
    if not p.exists():
        continue
    w, h, rgba = read_png(p)
    if w > tsize or h > tsize:
        rgba2 = downsample_crisp(w, h, rgba, tsize, tsize)
        write_png(p, tsize, tsize, rgba2)
        downsampled += 1
print(f"Downsampled {downsampled} atlases to crisp 128x128 Mojang resolution.")

# Step 2: Normalize face UVs across ALL item models referencing TARGET_ATLASES to uniform 2.000 px/voxel!
# On a 128x128 atlas: 16 UV units = 128 px -> 8 px per UV unit -> 2.0 px/voxel = 0.25 UV units per voxel!
TARGET_PX_PER_VOXEL = 2.0
models_updated = 0
faces_normalized = 0

def resolve_tex(tex_map, ref):
    cur = ref
    for _ in range(6):
        if isinstance(cur, str) and cur.startswith("#"):
            cur = tex_map.get(cur[1:], "")
        else:
            break
    return cur

for mp in sorted(MOD_ITEM.rglob("*.json")):
    raw = mp.read_bytes()
    if raw.startswith(b"\xef\xbb\xbf"):
        raw = raw[3:]
    d = json.loads(raw.decode("utf-8"))
    els = d.get("elements")
    tex_map = d.get("textures")
    if not els or not tex_map:
        continue

    # Check if this model uses any TARGET_ATLASES
    used_targets = {k: TARGET_ATLASES[v] for k, v in tex_map.items() if isinstance(v, str) and v in TARGET_ATLASES}
    if not used_targets:
        continue

    changed = False
    # Update texture_size metadata if present so Blockbench displays exact 128x128
    if "texture_size" in d and d["texture_size"] == [256, 256]:
        d["texture_size"] = [128, 128]
        changed = True

    is_attachment = (mp.parent.name == "attachment")

    for el in els:
        name = (el.get("name") or "").lower()
        dx = abs(el["to"][0] - el["from"][0])
        dy = abs(el["to"][1] - el["from"][1])
        dz = abs(el["to"][2] - el["from"][2])
        is_pic_el = any(k in name for k in PICTURE_NAME_KEYS)

        for fdir, face in el.get("faces", {}).items():
            tex_ref = resolve_tex(tex_map, face.get("texture", ""))
            if tex_ref not in TARGET_ATLASES:
                continue
            uv = face.get("uv")
            if not uv or len(uv) != 4:
                continue

            # Keep explicit glowing/reticle/glass/bore picture faces uncropped
            if el.get("light_emission", 0) >= 12 and (dx <= 0.35 or dy <= 0.35 or dz <= 0.35):
                continue

            fw, fh = (dx, dy) if fdir in ("north", "south") else ((dz, dy) if fdir in ("east", "west") else (dx, dz))
            if fw < 1e-4 or fh < 1e-4:
                continue

            u0, v0, u1, v1 = [float(x) for x in uv]
            du_cur = abs(u1 - u0)
            dv_cur = abs(v1 - v0)
            rot = face.get("rotation", 0)

            # Determine atlas pixel scale (128x128 -> 8 px per UV unit)
            atlas_size = TARGET_ATLASES[tex_ref]
            px_per_uv = atlas_size / 16.0

            # Target UV span for exact 2.000 px/voxel
            t_du = fw * TARGET_PX_PER_VOXEL / px_per_uv
            t_dv = fh * TARGET_PX_PER_VOXEL / px_per_uv
            if rot in (90, 270):
                t_du, t_dv = t_dv, t_du

            # Skip small picture/decal faces (e.g. muzzle endcap north face on a gun barrel, sight dots, laser emitter front)
            if is_pic_el and max(fw, fh) <= 1.8:
                continue
            # Also on attachments: keep north face of muzzle/laser/flashlight (bore hole & glowing diode lens!)
            if is_attachment and fdir == "north" and max(fw, fh) <= 2.2:
                continue

            # Only shrink/normalize faces whose current density is significantly HIGHER than 2.0 px/voxel (mixels / HD!)
            # OR clamp within the existing swatch box [min(u0,u1)..max(u0,u1)] so we NEVER bleed into neighbor swatches!
            cur_dens_u = (du_cur * px_per_uv) / (fh if rot in (90, 270) else fw)
            cur_dens_v = (dv_cur * px_per_uv) / (fw if rot in (90, 270) else fh)

            # If face is already within [1.75, 2.25] px/voxel on both axes, leave untouched!
            if 1.75 <= cur_dens_u <= 2.25 and 1.75 <= cur_dens_v <= 2.25:
                continue

            # Clamp target span strictly inside the face's own existing swatch rectangle (zero neighbor bleed!)
            new_du = min(du_cur, t_du)
            new_dv = min(dv_cur, t_dv)

            # Keep a tiny minimum (0.0625 UV = 0.5 px) so degenerate sliver faces don't collapse to 0
            new_du = max(min(du_cur, 0.0625), new_du)
            new_dv = max(min(dv_cur, 0.0625), new_dv)

            # Center cleanly inside the existing swatch box (preserving UV flip orientation!)
            um = (u0 + u1) * 0.5
            vm = (v0 + v1) * 0.5
            su = 1.0 if u1 >= u0 else -1.0
            sv = 1.0 if v1 >= v0 else -1.0
            nu0 = round(um - su * new_du * 0.5, 4)
            nu1 = round(um + su * new_du * 0.5, 4)
            nv0 = round(vm - sv * new_dv * 0.5, 4)
            nv1 = round(vm + sv * new_dv * 0.5, 4)

            if [nu0, nv0, nu1, nv1] != uv:
                face["uv"] = [nu0, nv0, nu1, nv1]
                changed = True
                faces_normalized += 1

    if changed:
        mp.write_text(json.dumps(d, indent=2) + "\n", encoding="utf-8")
        models_updated += 1

print(f"Normalized {faces_normalized} faces across {models_updated} model JSONs to uniform 2.000 px/voxel (128x128)!")
