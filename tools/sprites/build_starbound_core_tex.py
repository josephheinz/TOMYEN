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
    """Radiant white-lavender-violet blazing starlight core cube."""
    c_white = (255, 252, 255, 255)
    c_pale  = (236, 206, 255, 255)
    c_mid   = (192, 128, 255, 255)
    c_deep  = (132, 66, 224, 255)
    c_rim   = (92, 38, 178, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        cx = (fw - 1) / 2.0
        cy = (fh - 1) / 2.0
        max_r = math.hypot(cx + 0.5, cy + 0.5)
        for py in range(fh):
            for px in range(fw):
                dx = abs(px - cx)
                dy = abs(py - cy)
                # Star-cross flare emphasis along center axes
                dist = math.hypot(dx, dy) / max(1.0, max_r)
                cross = min(dx, dy) / max(1.0, max(cx, cy))
                border = (px == 0 or py == 0 or px == fw - 1 or py == fh - 1)
                if dist < 0.28 or (cross < 0.22 and dist < 0.65):
                    col = c_white
                    gcol = c_white if intense else c_pale
                elif dist < 0.55 or (cross < 0.34 and dist < 0.82):
                    col = c_pale
                    gcol = c_pale if intense else c_mid
                elif border:
                    col = c_rim if (px + py) % 2 == 0 else c_deep
                    gcol = c_deep if intense else (105, 50, 190, 255)
                else:
                    col = c_mid
                    gcol = c_mid
                diff.putpixel((fx + px, fy + py), col)
                glow.putpixel((fx + px, fy + py), gcol)


def paint_obsidian_shell_box(diff, glow, u, v, w, h, d, variant=0):
    """Dark cracked obsidian-meteorite outer shell with glowing amethyst veins and star speckles."""
    base_dark  = (18, 15, 32, 255)
    base_mid   = (29, 24, 48, 255)
    base_hi    = (46, 38, 72, 255)
    bevel_top  = (68, 58, 102, 255)
    bevel_dark = (12, 10, 22, 255)
    crack_dim  = (118, 58, 204, 255)
    crack_hi   = (188, 118, 255, 255)
    crack_hot  = (238, 204, 255, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        # Slight top/bottom lighting bias (Jappa style)
        shade_bias = 1 if fname == "top" else (-1 if fname == "bottom" else 0)
        for py in range(fh):
            for px in range(fw):
                # Deterministic faceted obsidian grain
                n = ((px * 31 + py * 17 + variant * 13 + hash(fname) % 97) % 11)
                is_edge = (px == 0 or py == 0 or px == fw - 1 or py == fh - 1)
                is_top_left = (px == 0 or py == 0)
                is_bot_right = (px == fw - 1 or py == fh - 1)

                if is_edge:
                    if is_top_left and not is_bot_right:
                        col = bevel_top if shade_bias >= 0 else base_hi
                    elif is_bot_right:
                        col = bevel_dark
                    else:
                        col = base_hi
                else:
                    if n <= 2:
                        col = base_dark
                    elif n <= 7:
                        col = base_mid if shade_bias <= 0 else base_hi
                    else:
                        col = base_hi if shade_bias >= 0 else base_mid

                diff.putpixel((fx + px, fy + py), col)

        # Paint glowing violet obsidian fracture vein + cosmic starlight flecks
        if fw >= 5 and fh >= 5:
            # Jagged crack running from one edge toward center
            if variant == 0:
                vein = [(1, fh // 2), (2, fh // 2), (2, fh // 2 - 1), (3, fh // 2 - 1), (4, fh // 2)]
                hot = (2, fh // 2)
                stars = [(fw - 2, 1), (1, fh - 2)]
            else:
                vein = [(fw - 2, fh // 2), (fw - 3, fh // 2), (fw - 3, fh // 2 + 1), (fw - 4, fh // 2 + 1)]
                hot = (fw - 3, fh // 2)
                stars = [(1, 1), (fw - 2, fh - 2)]

            for vx, vy in vein:
                if 0 <= vx < fw and 0 <= vy < fh:
                    diff.putpixel((fx + vx, fy + vy), crack_hi if (vx, vy) != hot else crack_hot)
                    glow.putpixel((fx + vx, fy + vy), crack_hi if (vx, vy) != hot else crack_hot)
                    # Subtle dim purple halo on one neighbor
                    if vy + 1 < fh and (vx, vy + 1) not in vein:
                        diff.putpixel((fx + vx, fy + vy + 1), blend(diff.getpixel((fx + vx, fy + vy + 1)), crack_dim, 0.55))
                        glow.putpixel((fx + vx, fy + vy + 1), (72, 32, 140, 255))

            for sx, sy in stars:
                if 0 <= sx < fw and 0 <= sy < fh and (sx, sy) not in vein:
                    diff.putpixel((fx + sx, fy + sy), (176, 134, 244, 255))
                    glow.putpixel((fx + sx, fy + sy), (156, 108, 240, 255))


def paint_gyro_bar(diff, glow, u, v, w, h, d):
    """Gilded gold-framed octagonal gyroscopic bar with glowing violet rune channel."""
    gold_hi   = (252, 232, 138, 255)
    gold_mid  = (224, 178, 72, 255)
    gold_dark = (156, 108, 34, 255)
    gold_deep = (108, 70, 22, 255)
    vio_dark  = (92, 42, 168, 255)
    vio_mid   = (156, 86, 236, 255)
    vio_hi    = (220, 168, 255, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        for py in range(fh):
            for px in range(fw):
                if fname in ("left", "right"):
                    # Small 3x3 end caps (tucked inside corner clasps)
                    is_center = (px == fw // 2 and py == fh // 2)
                    diff.putpixel((fx + px, fy + py), gold_hi if is_center else gold_dark)
                    continue

                # Long faces (w x 3): top/bottom rows are gilded gold rails, middle row is violet rune channel!
                if py == 0:
                    col = gold_hi if (px % 4 in (1, 2)) else gold_mid
                    diff.putpixel((fx + px, fy + py), col)
                elif py == fh - 1:
                    col = gold_dark if (px % 4 in (0, 3)) else gold_mid
                    diff.putpixel((fx + px, fy + py), col)
                else:
                    # Middle channel: golden cross-rivet every 5 pixels, glowing amethyst crystal between
                    if px == 0 or px == fw - 1 or (px % 5 == 0):
                        diff.putpixel((fx + px, fy + py), gold_mid if px % 2 == 0 else gold_deep)
                    else:
                        is_bright = (px % 5 in (2, 3))
                        vcol = vio_hi if is_bright else vio_mid
                        diff.putpixel((fx + px, fy + py), vcol)
                        glow.putpixel((fx + px, fy + py), vcol if is_bright else vio_dark)


def paint_gold_clasp(diff, glow, u, v, w, h, d):
    """Octagonal ring corner bracket: burnished gold frame with central violet jewel."""
    gold_hi   = (255, 238, 152, 255)
    gold_mid  = (226, 178, 72, 255)
    gold_dark = (146, 98, 30, 255)
    gold_deep = (98, 62, 18, 255)
    gem_hi    = (228, 178, 255, 255)
    gem_mid   = (156, 82, 238, 255)

    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        for py in range(fh):
            for px in range(fw):
                in_center = (1 <= px <= fw - 2 and 1 <= py <= fh - 2)
                if in_center:
                    col = gem_hi if (px == 1 and py == 1) else gem_mid
                    diff.putpixel((fx + px, fy + py), col)
                    glow.putpixel((fx + px, fy + py), col)
                elif px == 0 or py == 0:
                    diff.putpixel((fx + px, fy + py), gold_hi if (px + py) % 2 == 0 else gold_mid)
                elif px == fw - 1 and py == fh - 1:
                    diff.putpixel((fx + px, fy + py), gold_deep)
                else:
                    diff.putpixel((fx + px, fy + py), gold_dark)


def paint_asteroid_box(diff, glow, u, v, w, h, d, seed_offset=0):
    """Rough weathered meteorite asteroid rock with dark craters and rare violet star flecks."""
    pal = [
        (36, 30, 42, 255),   # deep crater
        (54, 46, 58, 255),   # dark stone
        (74, 64, 76, 255),   # mid stone
        (96, 85, 96, 255),   # light stone
        (118, 106, 114, 255) # ridge highlight
    ]
    r = random.Random(9001 + seed_offset * 37)
    for fname, (fx, fy, fw, fh) in box_faces(u, v, w, h, d).items():
        top_bias = 1 if fname == "top" else (-1 if fname == "bottom" else 0)
        for py in range(fh):
            for px in range(fw):
                edge = (px == 0 or py == 0 or px == fw - 1 or py == fh - 1)
                idx = r.choices([0, 1, 2, 3, 4], weights=[10, 26, 36, 20, 8])[0]
                if edge and (px == fw - 1 or py == fh - 1):
                    idx = max(0, idx - 1)
                elif edge and (px == 0 or py == 0):
                    idx = min(4, idx + 1)
                idx = max(0, min(4, idx + top_bias))
                diff.putpixel((fx + px, fy + py), pal[idx])

        # Add 1 dark crater pit + 1 tiny starlight fleck on larger faces
        if fw >= 5 and fh >= 5:
            cx = r.randint(1, fw - 2)
            cy = r.randint(1, fh - 2)
            diff.putpixel((fx + cx, fy + cy), pal[0])
            if cx + 1 < fw:
                diff.putpixel((fx + cx + 1, fy + cy), pal[1])
            sx = (cx + 2) % fw
            sy = (cy + 2) % fh
            diff.putpixel((fx + sx, fy + sy), (178, 118, 245, 255))
            glow.putpixel((fx + sx, fy + sy), (156, 94, 235, 255))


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
