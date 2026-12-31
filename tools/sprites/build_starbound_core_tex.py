#!/usr/bin/env python3
"""
Builds crisp Mojang Jappa-style textures for the Tier 3.5 Boss: Starbound Core.

Outputs (all inside src/main/resources/assets/tomyen/textures/):
  - entity/starbound_core/starbound_core.png       (128x128 entity diffuse atlas)
  - entity/starbound_core/starbound_core_glow.png  (128x128 EyesLayer emissive overlay)
  - entity/starbound_core/star_shard.png           (32x32 glowing projectile sprite)
  - item/starbound_gyro_trophy.png                 (16x16 epic trophy sprite)
  - item/starbound_core_spawn_egg.png              (16x16 spawn egg sprite)

Every box UV in the 128x128 atlas strictly matches StarboundCoreModel.createLayer().
"""

from pathlib import Path
import random
import math
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parents[2]
TEX_ROOT = ROOT / "src" / "main" / "resources" / "assets" / "tomyen" / "textures"
ENTITY_DIR = TEX_ROOT / "entity" / "starbound_core"
ITEM_DIR = TEX_ROOT / "item"

ENTITY_DIR.mkdir(parents=True, exist_ok=True)
ITEM_DIR.mkdir(parents=True, exist_ok=True)

# Deterministic seed so regenerating produces identical crisp pixel art.
RNG = random.Random(35077)


def clamp(v, lo=0, hi=255):
    return max(lo, min(hi, int(round(v))))


def blend(c1, c2, t):
    return (
        clamp(c1[0] + (c2[0] - c1[0]) * t),
        clamp(c1[1] + (c2[1] - c1[1]) * t),
        clamp(c1[2] + (c2[2] - c1[2]) * t),
        clamp(c1[3] + (c2[3] - c1[3]) * t) if len(c1) == 4 else 255,
    )


def box_faces(u, v, w, h, d):
    """Returns dict of MC CubeListBuilder UV face rects (x, y, fw, fh) for texOffs(u, v) size (w, h, d)."""
    return {
        "top":    (u + d,         v,     w, d),
        "bottom": (u + d + w,     v,     w, d),
        "right":  (u,             v + d, d, h),
        "front":  (u + d,         v + d, w, h),
        "left":   (u + d + w,     v + d, d, h),
        "back":   (u + 2 * d + w, v + d, w, h),
    }


def paint_core_box(diff, glow, u, v, w, h, d, intense=True):
    """Calm, luminous white-lavender-violet starlight core cube (Beacon / End Crystal feel)."""
    c_white = (255, 252, 255, 255)
    c_pale  = (234, 206, 255, 255)
    c_mid   = (194, 136, 252, 255)
    c_deep  = (144, 82, 226, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        cx = (fw - 1) / 2.0
        cy = (fh - 1) / 2.0
        max_r = max(1.0, max(cx, cy))
        for py in range(fh):
            for px in range(fw):
                dx = abs(px - cx) / max_r
                dy = abs(py - cy) / max_r
                # Smooth concentric diamond-star falloff (zero checkerboard borders!)
                manh = (dx + dy) * 0.62
                cheb = max(dx, dy)
                d_val = manh * 0.55 + cheb * 0.45
                if d_val < 0.34:
                    col = c_white
                    gcol = c_white if intense else c_pale
                elif d_val < 0.62:
                    col = c_pale
                    gcol = c_pale if intense else c_mid
                elif d_val < 0.88:
                    col = c_mid
                    gcol = c_mid
                else:
                    col = c_deep
                    gcol = c_deep if intense else (118, 62, 198, 255)
                diff.putpixel((fx + px, fy + py), col)
                glow.putpixel((fx + px, fy + py), gcol)


def paint_obsidian_shell_box(diff, glow, u, v, w, h, d, variant=0):
    """Calm End-City / Crying-Obsidian dark meteorite slab with crisp violet fracture lines."""
    # Tight 4-step dark indigo-obsidian ramp (~10-12 RGB per step) — broad calm stone, no static noise!
    obs_deep = (20, 17, 34, 255)
    obs_mid  = (29, 25, 46, 255)
    obs_hi   = (39, 34, 60, 255)
    obs_top  = (50, 44, 74, 255)

    crack_dim = (112, 58, 192, 255)
    crack_hi  = (188, 124, 255, 255)
    crack_hot = (236, 206, 255, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        # Broad calm base color per face (gentle top-to-bottom lighting, zero 1px picture frames!)
        for py in range(fh):
            for px in range(fw):
                if fname == "top":
                    col = obs_top if py == 0 else obs_hi
                elif fname == "bottom":
                    col = obs_deep
                else:
                    if py == 0:
                        col = obs_hi
                    elif py == fh - 1:
                        col = obs_deep
                    else:
                        col = obs_mid
                diff.putpixel((fx + px, fy + py), col)

        # Gentle 2x2 / 3x2 clustered mineral facets (Mojang Jappa obsidian/deepslate feel)
        if fw >= 5 and fh >= 5 and fname != "bottom":
            facet_c = obs_hi if fname != "top" else obs_top
            if variant == 0:
                patch = [(1, 1), (2, 1), (1, 2)]
                shadow = [(fw - 2, fh - 2), (fw - 3, fh - 2)]
            else:
                patch = [(fw - 2, 1), (fw - 3, 1), (fw - 2, 2)]
                shadow = [(1, fh - 2), (2, fh - 2)]
            for px, py in patch:
                if 0 <= px < fw and 0 <= py < fh:
                    diff.putpixel((fx + px, fy + py), facet_c)
            for px, py in shadow:
                if 0 <= px < fw and 0 <= py < fh:
                    diff.putpixel((fx + px, fy + py), obs_deep)

        # Single crisp glowing violet fracture vein (intentional focal line, no scattered dots!)
        if fw >= 5 and fh >= 5:
            mid_y = fh // 2
            if variant == 0:
                vein = [(1, mid_y), (2, mid_y), (3, mid_y - 1), (4, mid_y - 1)]
                hot = (2, mid_y)
                halo = [(2, mid_y + 1), (3, mid_y)]
            else:
                vein = [(fw - 2, mid_y), (fw - 3, mid_y), (fw - 4, mid_y + 1)]
                hot = (fw - 3, mid_y)
                halo = [(fw - 3, mid_y - 1), (fw - 2, mid_y + 1)]

            for hx, hy in halo:
                if 0 <= hx < fw and 0 <= hy < fh and (hx, hy) not in vein:
                    diff.putpixel((fx + hx, fy + hy), blend(diff.getpixel((fx + hx, fy + hy)), crack_dim, 0.45))
                    glow.putpixel((fx + hx, fy + hy), (70, 34, 132, 255))

            for vx, vy in vein:
                if 0 <= vx < fw and 0 <= vy < fh:
                    c = crack_hot if (vx, vy) == hot else crack_hi
                    diff.putpixel((fx + vx, fy + vy), c)
                    glow.putpixel((fx + vx, fy + vy), c)


def paint_gyro_bar(diff, glow, u, v, w, h, d):
    """Clean brushed-gold octagonal gyroscopic bar with smooth glowing violet energy channel."""
    gold_hi   = (244, 218, 122, 255)
    gold_mid  = (214, 170, 68, 255)
    gold_dark = (164, 122, 42, 255)
    gold_deep = (128, 90, 30, 255)
    vio_mid   = (156, 92, 236, 255)
    vio_hi    = (214, 166, 255, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        for py in range(fh):
            for px in range(fw):
                if fname in ("left", "right"):
                    # Clean end cap
                    diff.putpixel((fx + px, fy + py), gold_mid if py == 0 else gold_dark)
                    continue

                # Smooth brushed-gold top & bottom rails (long calm sheen, zero 1px jitter)
                center = fw // 2
                near_center = abs(px - center) <= 2
                if py == 0:
                    col = gold_hi if near_center else gold_mid
                    diff.putpixel((fx + px, fy + py), col)
                elif py == fh - 1:
                    col = gold_mid if near_center else gold_dark
                    diff.putpixel((fx + px, fy + py), col)
                else:
                    # Clean continuous glowing violet channel with solid gold end-collars & center band
                    if px == 0 or px == fw - 1:
                        diff.putpixel((fx + px, fy + py), gold_dark)
                    elif px == center:
                        diff.putpixel((fx + px, fy + py), gold_mid)
                    elif abs(px - center) == 1:
                        diff.putpixel((fx + px, fy + py), gold_deep)
                    else:
                        # Smooth glowing amethyst energy inlay
                        is_bright = (abs(px - center) in (2, 3, 4))
                        vcol = vio_hi if is_bright else vio_mid
                        diff.putpixel((fx + px, fy + py), vcol)
                        glow.putpixel((fx + px, fy + py), vcol)


def paint_gold_clasp(diff, glow, u, v, w, h, d):
    """Clean brushed-gold corner bracket framing a crisp 2x2 glowing violet jewel."""
    gold_hi   = (244, 218, 122, 255)
    gold_mid  = (214, 170, 68, 255)
    gold_dark = (158, 116, 38, 255)
    gem_hi    = (226, 180, 255, 255)
    gem_mid   = (162, 94, 238, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        for py in range(fh):
            for px in range(fw):
                in_center = (1 <= px <= fw - 2 and 1 <= py <= fh - 2)
                if in_center:
                    col = gem_hi if (px == 1 and py == 1) else gem_mid
                    diff.putpixel((fx + px, fy + py), col)
                    glow.putpixel((fx + px, fy + py), col)
                elif py == 0:
                    diff.putpixel((fx + px, fy + py), gold_hi)
                elif py == fh - 1:
                    diff.putpixel((fx + px, fy + py), gold_dark)
                else:
                    diff.putpixel((fx + px, fy + py), gold_mid)


def paint_asteroid_box(diff, glow, u, v, w, h, d, seed_offset=0):
    """Smooth, simple End-City/Basalt-style cosmic meteorite rock — zero static pixel noise."""
    # Tight 4-step calm slate-violet basalt ramp (~12-14 RGB per step)
    rock_deep = (42, 37, 52, 255)
    rock_dark = (54, 48, 66, 255)
    rock_mid  = (68, 61, 82, 255)
    rock_hi   = (82, 74, 98, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        # Broad calm base fill with gentle vertical top-to-bottom lighting (no random noise, no harsh frame!)
        for py in range(fh):
            for px in range(fw):
                if fname == "top":
                    col = rock_hi if py < max(1, fh - 1) else rock_mid
                elif fname == "bottom":
                    col = rock_deep
                else:
                    if py == 0:
                        col = rock_mid
                    elif py == fh - 1:
                        col = rock_deep
                    else:
                        col = rock_dark
                diff.putpixel((fx + px, fy + py), col)

        # Clean 2x2 clustered stone facet & gentle crater depression on larger faces
        if fw >= 4 and fh >= 4 and fname != "bottom":
            # Deterministic clean offset based on seed_offset + face
            ox = (seed_offset + (1 if fname in ("left", "back") else 0)) % max(1, fw - 2)
            oy = 1 if fh >= 5 else 0
            # Soft 2x2 slightly lighter stone patch
            patch_c = rock_hi if fname == "top" else rock_mid
            for dy in range(2):
                for dx in range(2):
                    if 0 <= ox + dx < fw and 0 <= oy + dy < fh:
                        diff.putpixel((fx + ox + dx, fy + oy + dy), patch_c)

            # One subtle 2x1 recessed crater shadow on larger 5x5+ faces
            if fw >= 5 and fh >= 5:
                cx = (fw - 2 - ox) % max(1, fw - 1)
                cy = fh - 2
                diff.putpixel((fx + cx, fy + cy), rock_deep)
                if cx + 1 < fw:
                    diff.putpixel((fx + cx + 1, fy + cy), rock_deep)

        # Subtle single amethyst glint ONLY on the two largest asteroids' front/top faces (calm focal touch)
        if seed_offset in (1, 2) and fname in ("front", "top") and fw >= 6 and fh >= 5:
            gx = 2 if seed_offset == 1 else fw - 3
            gy = fh // 2
            diff.putpixel((fx + gx, fy + gy), (168, 112, 238, 255))
            glow.putpixel((fx + gx, fy + gy), (144, 86, 224, 255))


def build_entity_textures():
    diff = Image.new("RGBA", (128, 128), (0, 0, 0, 0))
    glow = Image.new("RGBA", (128, 128), (0, 0, 0, 0))

    # --- Inner Blazing Starlight Core ---
    paint_core_box(diff, glow, 0, 0, 10, 10, 10, intense=True)    # [0..40, 0..20]
    paint_core_box(diff, glow, 40, 0, 8, 8, 8, intense=True)      # [40..72, 0..16]

    # --- Outer Cracked Dark-Obsidian Shell ---
    paint_obsidian_shell_box(diff, glow, 0, 20, 7, 7, 7, variant=0)   # [0..28, 20..34]
    paint_obsidian_shell_box(diff, glow, 30, 20, 7, 7, 7, variant=1)  # [30..58, 20..34]
    paint_obsidian_shell_box(diff, glow, 60, 20, 5, 5, 5, variant=0)  # [60..80, 20..30]

    # --- Interlocking Gilded Violet & Gold Gyroscopic Rings ---
    paint_gyro_bar(diff, glow, 0, 38, 17, 3, 3)   # [0..40, 38..44]
    paint_gyro_bar(diff, glow, 0, 46, 22, 3, 3)   # [0..50, 46..52]
    paint_gold_clasp(diff, glow, 52, 38, 4, 4, 4) # [52..68, 38..46]

    # --- Orbiting Meteorite Asteroid Shards ---
    paint_asteroid_box(diff, glow, 0, 56, 7, 6, 7, seed_offset=1)   # [0..28, 56..69]
    paint_asteroid_box(diff, glow, 30, 56, 6, 6, 5, seed_offset=2)  # [30..52, 56..67]
    paint_asteroid_box(diff, glow, 54, 56, 6, 5, 6, seed_offset=3)  # [54..78, 56..67]
    paint_asteroid_box(diff, glow, 80, 56, 5, 5, 5, seed_offset=4)  # [80..100, 56..66]
    paint_asteroid_box(diff, glow, 0, 72, 4, 4, 4, seed_offset=5)   # [0..16, 72..80]
    paint_asteroid_box(diff, glow, 18, 72, 3, 4, 3, seed_offset=6)  # [18..30, 72..79]
    paint_asteroid_box(diff, glow, 32, 72, 3, 3, 3, seed_offset=7)  # [32..44, 72..78]
    paint_asteroid_box(diff, glow, 46, 72, 3, 3, 4, seed_offset=8)  # [46..60, 72..79]

    diff_path = ENTITY_DIR / "starbound_core.png"
    glow_path = ENTITY_DIR / "starbound_core_glow.png"
    diff.save(diff_path)
    glow.save(glow_path)
    print(f"Wrote {diff_path}")
    print(f"Wrote {glow_path}")


def build_star_shard_texture():
    """32x32 radiant violet-white star shard projectile glow texture (used with RenderTypes.eyes)."""
    img = Image.new("RGBA", (32, 32), (0, 0, 0, 0))
    cx = cy = 15.5
    for y in range(32):
        for x in range(32):
            dx = abs(x - cx)
            dy = abs(y - cy)
            # 4-pointed star + radiant halo
            r = math.hypot(dx, dy) / 15.0
            star = (dx + dy) / 15.0
            cross = min(dx, dy)
            val = 0.0
            if r < 1.0:
                val = max(val, (1.0 - r) ** 2.2)
            if star < 1.0:
                val = max(val, (1.0 - star) ** 1.4 * 0.95)
            if cross < 2.2 and max(dx, dy) < 14.5:
                val = max(val, (1.0 - max(dx, dy) / 15.0) * (1.0 - cross / 2.5))
            if val <= 0.03:
                continue
            if val > 0.72:
                col = blend((226, 178, 255, 255), (255, 252, 255, 255), (val - 0.72) / 0.28)
            elif val > 0.35:
                col = blend((142, 64, 232, 255), (226, 178, 255, 255), (val - 0.35) / 0.37)
            else:
                col = (98, 36, 188, clamp(val / 0.35 * 220))
            img.putpixel((x, y), col)
    out = ENTITY_DIR / "star_shard.png"
    img.save(out)
    print(f"Wrote {out}")


def build_trophy_sprite():
    """16x16 Mojang Jappa sprite for Starbound Gyro Relic (matching concept art's icon)."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    # Palette matching concept art's Starbound Core double-gyro icon
    PAL = {
        ".": (0, 0, 0, 0),
        "K": (58, 34, 16, 255),     # dark bronze-gold outline (high contrast on inventory bg)
        "D": (132, 86, 28, 255),    # shaded gold
        "G": (212, 162, 58, 255),   # burnished gold ring
        "Y": (254, 232, 134, 255),  # bright gold glint
        "O": (42, 30, 68, 255),     # dark obsidian socket
        "P": (118, 52, 204, 255),   # deep violet ring core
        "V": (182, 108, 250, 255),  # bright amethyst glow
        "L": (232, 194, 255, 255),  # pale lavender flare
        "W": (255, 252, 255, 255),  # pure white starlight core
        "S": (196, 142, 255, 230),  # floating cosmic sparkle
    }

    # Two interlocking gilded gold-and-violet oval gyro rings (vertical + horizontal)
    # around a blazing white-violet starlight core with subtle corner sparkles.
    art = [
        "......KYYK......",
        "..S..KGVVGK..S..",
        "....KGPOOPGK....",
        "....GP.LL.PG....",
        "...KG.LVVL.GK...",
        ".KKYY.VWWV.GGKK.",
        "KGYVPLWWWWLPVDGK",
        "KVPVWWWWWWWWVPVK",
        "KGYVPLWWWWLPVDGK",
        ".KKDD.VWWV.DDKK.",
        "...KD.LVVL.DK...",
        "....DP.LL.PD....",
        "....KDPOOPDK....",
        "..S..KDVVDK..S..",
        "......KDDK......",
        "................",
    ]
    assert len(art) == 16 and all(len(r) == 16 for r in art)
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            img.putpixel((x, y), PAL[ch])

    out = ITEM_DIR / "starbound_gyro_trophy.png"
    img.save(out)
    print(f"Wrote {out}")


def build_spawn_egg_sprite():
    """16x16 Mojang Jappa spawn egg: dark obsidian shell, gilded gyro band, glowing starlight core spots."""
    img = Image.new("RGBA", (16, 16), (0, 0, 0, 0))

    PAL = {
        ".": (0, 0, 0, 0),
        "K": (14, 11, 24, 255),     # deep obsidian outline
        "O": (28, 22, 46, 255),     # dark obsidian base
        "M": (48, 38, 76, 255),     # lit obsidian facet
        "H": (72, 58, 108, 255),    # obsidian highlight
        "G": (214, 166, 62, 255),   # gilded gold band
        "Y": (252, 232, 134, 255),  # bright gold glint
        "D": (132, 88, 26, 255),    # gold shadow
        "P": (128, 60, 212, 255),   # violet rune glow
        "V": (188, 116, 255, 255),  # bright lavender crystal
        "W": (252, 244, 255, 255),  # blazing white core
    }

    art = [
        "......KKKK......",
        ".....KHMHOK.....",
        "....KHMOOPOK....",
        "...KHMMOPVPMK...",
        "...KMOOPVPMOK...",
        "..KMOPVWWVPOMK..",
        "..GYGPVWWVPGYD..",
        "..DGPGPVVPGGDD..",
        "..KMOOPVVPOMOK..",
        "..KMOMOPPOMOMK..",
        "..KOPOMOOOMPOK..",
        "..KPVOMMMOOMOK..",
        "...KOMOOMOMOK...",
        "...KOOOOOOOOK...",
        "....KOOOOOOK....",
        ".....KKKKKK.....",
    ]
    assert len(art) == 16 and all(len(r) == 16 for r in art)
    for y, row in enumerate(art):
        for x, ch in enumerate(row):
            img.putpixel((x, y), PAL[ch])

    out = ITEM_DIR / "starbound_core_spawn_egg.png"
    img.save(out)
    print(f"Wrote {out}")


if __name__ == "__main__":
    build_entity_textures()
    build_star_shard_texture()
    build_trophy_sprite()
    build_spawn_egg_sprite()
