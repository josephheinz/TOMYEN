#!/usr/bin/env python3
"""Generate 22 crisp 16x16 Mojang Jappa-style GUI inventory sprites, item models,
and display_context item wrappers for TOMYEN Melee, Rods, Bows & Novelty Weapons
(Sheet 5 / inv-124-melee).

Pure Python 3 (standard library only: collections, json, os, struct, sys, zlib)
so it runs deterministically in any environment without external packages.

Usage:
    python tools/sprites/build_inv_124_melee.py [--contact-sheet PATH]
"""

import collections
import json
import os
import struct
import sys
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
ASSETS_DIR = os.path.join(REPO, "src", "main", "resources", "assets", "tomyen")
TEX_DIR = os.path.join(ASSETS_DIR, "textures", "item")
MODEL_DIR = os.path.join(ASSETS_DIR, "models", "item")
ITEMS_DIR = os.path.join(ASSETS_DIR, "items")

CLEAR = (0, 0, 0, 0)

# Items whose silhouette legitimately encloses an open negative-space window
# between bowstring/elastic band and wooden/tech frame (must still have 0
# isolated 1-2px accidental holes inside solid bodies).
OPEN_LOOP_ITEMS = {
    "slingshot",
    "backwards_bow",
    "smart_homing_bow",
}

ITEM_IDS = [
    "antler_pike",
    "gnome_lance",
    "tuskaxe",
    "swordfish_sword",
    "pufferblade",
    "leviathan_blade",
    "moonblade",
    "magnet_blade",
    "gpu_blade",
    "tpu_blade",
    "seven_handled_sword",
    "fish_fish_fish",
    "fish_gun",
    "shrimp_pistol",
    "flamethrower_wand",
    "slingshot",
    "backwards_bow",
    "smart_homing_bow",
    "hexed_rod",
    "whiskerline_rod",
    "leaf_blower",
    "leaf_vacuum",
]


def hex_rgba(h: str) -> tuple[int, int, int, int]:
    h = h.lstrip("#")
    if len(h) == 6:
        return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), 255)
    if len(h) == 8:
        return (int(h[0:2], 16), int(h[2:4], 16), int(h[4:6], 16), int(h[6:8], 16))
    raise ValueError(f"Bad hex color: {h}")


def write_png(path: str, w: int, h: int, pixels: list[tuple[int, int, int, int]]) -> None:
    raw = b"".join(
        b"\x00" + b"".join(struct.pack("BBBB", *pixels[y * w + x]) for x in range(w))
        for y in range(h)
    )

    def chunk(tag: bytes, data: bytes) -> bytes:
        return (
            struct.pack(">I", len(data))
            + tag
            + data
            + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
        )

    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(
            b"\x89PNG\r\n\x1a\n"
            + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
            + chunk(b"IDAT", zlib.compress(raw, 9))
            + chunk(b"IEND", b"")
        )


def render_grid(grid: list[str], palette: dict[str, str]) -> list[tuple[int, int, int, int]]:
    assert len(grid) == 16, f"Expected 16 rows, got {len(grid)}"
    pal = {k: hex_rgba(v) for k, v in palette.items()}
    pal["."] = CLEAR
    pixels: list[tuple[int, int, int, int]] = []
    for y, row in enumerate(grid):
        assert len(row) == 16, f"Row {y} length {len(row)} != 16: {row!r}"
        for ch in row:
            if ch not in pal:
                raise KeyError(f"Unknown palette symbol {ch!r} at row {y}")
            pixels.append(pal[ch])
    return pixels


def audit_sprite(
    item_id: str, pixels: list[tuple[int, int, int, int]]
) -> tuple[list[str], list[list[tuple[int, int]]]]:
    """Audit a 16x16 sprite for magenta pixels, interior holes, and density."""
    issues: list[str] = []
    w, h = 16, 16
    opaque = 0
    for y in range(h):
        for x in range(w):
            r, g, b, a = pixels[y * w + x]
            if a > 0:
                opaque += 1
                if r > 200 and g < 60 and b > 200:
                    issues.append(f"{item_id}: magenta pixel at ({x},{y}) -> {(r, g, b, a)}")

    # BFS from border transparent pixels (4-connected) to find enclosed cavities
    visited = [[False] * w for _ in range(h)]
    q: collections.deque[tuple[int, int]] = collections.deque()
    for x in range(w):
        for y in (0, h - 1):
            if pixels[y * w + x][3] == 0 and not visited[y][x]:
                visited[y][x] = True
                q.append((x, y))
    for y in range(h):
        for x in (0, w - 1):
            if pixels[y * w + x][3] == 0 and not visited[y][x]:
                visited[y][x] = True
                q.append((x, y))
    while q:
        cx, cy = q.popleft()
        for nx, ny in ((cx + 1, cy), (cx - 1, cy), (cx, cy + 1), (cx, cy - 1)):
            if 0 <= nx < w and 0 <= ny < h and not visited[ny][nx] and pixels[ny * w + nx][3] == 0:
                visited[ny][nx] = True
                q.append((nx, ny))

    # Group unvisited transparent pixels into connected components
    comp_seen = [[False] * w for _ in range(h)]
    interior_components: list[list[tuple[int, int]]] = []
    for y in range(h):
        for x in range(w):
            if pixels[y * w + x][3] == 0 and not visited[y][x] and not comp_seen[y][x]:
                comp: list[tuple[int, int]] = []
                cq: collections.deque[tuple[int, int]] = collections.deque([(x, y)])
                comp_seen[y][x] = True
                while cq:
                    cx, cy = cq.popleft()
                    comp.append((cx, cy))
                    for nx, ny in ((cx + 1, cy), (cx - 1, cy), (cx, cy + 1), (cx, cy - 1)):
                        if (
                            0 <= nx < w
                            and 0 <= ny < h
                            and not visited[ny][nx]
                            and not comp_seen[ny][nx]
                            and pixels[ny * w + nx][3] == 0
                        ):
                            comp_seen[ny][nx] = True
                            cq.append((nx, ny))
                interior_components.append(comp)

    if item_id in OPEN_LOOP_ITEMS:
        # Allow a single clean multi-pixel bow/band window (>= 4 px), never tiny pinholes
        if len(interior_components) > 1:
            issues.append(
                f"{item_id}: multiple interior transparent regions ({len(interior_components)}): {interior_components}"
            )
        for comp in interior_components:
            if len(comp) < 4:
                issues.append(f"{item_id}: tiny interior pinhole ({len(comp)} px) at {comp}")
    else:
        if interior_components:
            flat = [pt for comp in interior_components for pt in comp]
            issues.append(f"{item_id}: {len(flat)} interior transparent hole(s) at {flat}")

    min_opaque = 45 if item_id in {"backwards_bow", "antler_pike"} else 55
    if opaque < min_opaque:
        issues.append(f"{item_id}: too sparse ({opaque} opaque pixels < {min_opaque})")
    return issues, interior_components


# ==============================================================================
# 22 Sprite Definitions (16x16 Mojang Jappa style: top-left light, rich outlines)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # --------------------------------------------------------------------------
    # 1. Antler Pike
    # Diagonal warm oak spear shaft wrapped in leather bindings, crowned with a
    # wide branching ivory-bone stag antler fork at the top-right.
    # --------------------------------------------------------------------------
    "antler_pike": (
        [
            ".............oo.",
            ".........o..oIo.",
            "........oIo.oBo.",
            "........oBo.oIo.",
            "........oBo.oBo.",
            "........oBBoBIoo",
            ".......oLAAABBIo",
            "......oWLLoAAoo.",
            ".....oWwo..oo...",
            "....oWwo........",
            "...oWwo.........",
            "..oWwo..........",
            ".oWwo...........",
            "oWwo............",
            "oMo.............",
            ".oo.............",
        ],
        {
            "o": "#29180e",  # dark espresso-bark outline
            "w": "#663c22",  # shaded oak shaft
            "W": "#a66c3e",  # lit oak wood shaft
            "M": "#4f2e1b",  # dark wood butt cap
            "L": "#c99259",  # wrapped leather lashings
            "A": "#ad9170",  # shaded antler bone
            "B": "#d9c2a0",  # mid antler ivory
            "I": "#f7ead2",  # bright antler tine highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 2. Gnome Lance
    # Iconic sharp conical candy-cane red-and-white barber-pole striped jousting
    # lance with a flared crimson handguard/vamplate and oak grip at bottom-left.
    # --------------------------------------------------------------------------
    "gnome_lance": (
        [
            "..............oo",
            ".............oRo",
            "...........ooWRo",
            "..........oWRro.",
            ".........oRWWo..",
            "........oRRrRo..",
            ".......oWWWRro..",
            "......oSRRWWo...",
            ".....oRRRrrRo...",
            "...ooWWWRRro....",
            "...oRSRWWro.....",
            "...oRRRroo......",
            "..oWwoRro.......",
            ".oWwo.oo........",
            "oMo.............",
            ".oo.............",
        ],
        {
            "o": "#290f14",  # deep crimson-umber outline
            "r": "#8c1925",  # deep gnome-red shadow
            "R": "#de2c38",  # vibrant gnome-cap red
            "S": "#c7d0db",  # shaded snow-white stripe
            "W": "#f7fbff",  # bright pure-white stripe
            "w": "#6b4125",  # shaded oak grip
            "M": "#4f2e1b",  # dark pommel wood
            "L": "#a66c3e",  # lit oak grip
        },
    ),

    # --------------------------------------------------------------------------
    # 3. Tuskaxe
    # Double-headed battleaxe with twin sweeping curved ivory boar-tusk blades
    # bound to a dark diagonal wooden shaft with leather cross-straps.
    # --------------------------------------------------------------------------
    "tuskaxe": (
        [
            ".....oooo.......",
            "....oIITTo......",
            "...oIIITBBo.....",
            "...oIIABoLLo....",
            "....ooo.oLWLoo..",
            "........oBLooIo.",
            ".......oWWLoITIo",
            "......oWwoLoIBIo",
            ".....oWwo.oBBITo",
            "....oWwo..oAIBTo",
            "...oWwo..ooAIIIo",
            "..oWwo....ooITTo",
            ".oWwo.......ooo.",
            "oWwo............",
            "oGo.............",
            ".oo.............",
        ],
        {
            "o": "#241812",  # dark walnut-umber outline
            "w": "#573726",  # dark timber handle
            "W": "#8c5c3e",  # lit timber handle
            "G": "#a87951",  # butt pommel accent
            "L": "#6e564a",  # dark leather axe-head binding
            "A": "#8f795e",  # shaded tusk inner curve
            "B": "#c7b191",  # mid ivory tusk
            "T": "#ebdcc0",  # bright warm ivory
            "I": "#fff8e8",  # razor tusk edge highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 4. Swordfish Sword
    # Sleek cobalt-blue & silver swordfish held by its forked tailfin, dorsal
    # and pectoral fins splayed, and needle-sharp bill extending to top-right.
    # --------------------------------------------------------------------------
    "swordfish_sword": (
        [
            ".............oo.",
            "............oLBo",
            "...........oLBo.",
            "..........oLBo..",
            "....oooo.oLBo...",
            ".....oDBBBLo....",
            "......oDBELo....",
            ".....oDBBSMo....",
            "....oDBBSMoo....",
            "...oDBBSMoBo....",
            ".ooDBSMMo.oo....",
            "oDBBSMoo........",
            ".ooBBo..........",
            "..oBDo..........",
            "..oDo...........",
            "...o............",
        ],
        {
            "o": "#122036",  # deep abyssal navy outline
            "D": "#244c80",  # dark dorsal cobalt blue
            "B": "#3e7ec2",  # vibrant swordfish blue
            "L": "#82bef0",  # bright lit bill & dorsal glint
            "M": "#8ea4bd",  # shaded silver belly
            "S": "#deecf7",  # gleaming silver flank
            "E": "#101621",  # sharp dark fish eye
        },
    ),

    # --------------------------------------------------------------------------
    # 5. Pufferblade
    # Inflated golden-yellow spiky pufferfish impaled on a diagonal wooden
    # mace shaft, bristling with sharp spines and a cute worried face.
    # --------------------------------------------------------------------------
    "pufferblade": (
        [
            ".......o..o.....",
            "......oYo.oYo...",
            "....o.oYYoYYoo..",
            "....oYoGGYYYYYo.",
            ".....oGGYYYYGo..",
            "...ooOGGYYEYYYo.",
            "...oYOGGYYWCYYo.",
            ".....oOOGCCWMCo.",
            "....oWoOCCCWCo..",
            "...oWwoooCCCo...",
            "..oWwo..oYoYo...",
            ".oWwo....o..o...",
            "oWwo............",
            "oMo.............",
            ".oo.............",
            "................",
        ],
        {
            "o": "#2e1c0e",  # warm toasted brown outline
            "w": "#663c22",  # shaded mace shaft
            "W": "#a66c3e",  # lit mace shaft
            "M": "#4d2b18",  # handle butt
            "O": "#b86b1a",  # deep golden-orange shadow
            "G": "#e39c2b",  # mid puffer gold
            "Y": "#ffcf4d",  # bright puffed yellow & spines
            "C": "#f2dfa6",  # warm cream puffer belly
            "E": "#171412",  # cute black eye
        },
    ),

    # --------------------------------------------------------------------------
    # 6. Leviathan Blade
    # Jagged sea-serpent crystalline turquoise greatsword with ornate swept
    # ocean-teal crossguard, serrated shark-tooth edges, and glowing core.
    # --------------------------------------------------------------------------
    "leviathan_blade": (
        [
            ".............oo.",
            "...........ooWAo",
            ".........ooWWAAT",
            "........oWWAATTo",
            "........oWAAToo.",
            "......ooWAATo...",
            "......oWAAToo...",
            "....ooWAATo.....",
            "..ooTAWAToo.....",
            "..oTAWADTo......",
            "...oTADTo.......",
            "..oGDTTDTo......",
            ".oDGo.ooTDo.....",
            "oAWo....oo......",
            "ooo.............",
            "................",
        ],
        {
            "o": "#0d2429",  # deep abyssal sea outline
            "D": "#174b54",  # dark ocean-teal iron
            "T": "#238a88",  # mid leviathan teal
            "A": "#54dbca",  # bright seafoam aqua
            "W": "#c7fff6",  # glowing white-mint crest edge
            "G": "#283f47",  # dark sea-leather grip
        },
    ),

    # --------------------------------------------------------------------------
    # 7. Moonblade
    # Sweeping crescent-moon silver-lavender scimitar with a deep curved
    # outer lunar edge, shaded violet inner fuller, and crescent crossguard.
    # --------------------------------------------------------------------------
    "moonblade": (
        [
            ".........oo.....",
            "..........oWo...",
            "...........oWSo.",
            "...........oWSSo",
            "..........oWWSSo",
            ".........oWWSSMo",
            "........oWWSSMMo",
            "...oo..oWWSSMMo.",
            "...oSSoWWSSMMo..",
            "....oSSWSSMMo...",
            "....oMMSSMMo....",
            "...oPMoMSSo.....",
            "..oPMo..oo......",
            ".oSPo...........",
            ".ooo............",
            "................",
        ],
        {
            "o": "#1c1733",  # deep lunar midnight outline
            "P": "#473c73",  # dark violet grip & shadow
            "M": "#7e73ab",  # shaded lunar lavender blade
            "S": "#c2bee0",  # luminous moon-silver blade
            "W": "#f7f7ff",  # bright crescent-moon white edge
        },
    ),

    # --------------------------------------------------------------------------
    # 8. Magnet Blade
    # Straight polished steel broadsword whose crossguard is a bold red-and-blue
    # horseshoe magnet wrapping the base of the blade with silver pole tips.
    # --------------------------------------------------------------------------
    "magnet_blade": (
        [
            ".............oo.",
            "............oWSo",
            "...........oWSSo",
            "..........oWSSMo",
            "....oo...oWSSMo.",
            "...oSSo.oWSSMo..",
            "..oRRRo.oWSMo...",
            "..oRrRSoWSMooo..",
            "..oRrRoWSMooSSo.",
            "...oRRoWMBBbbBo.",
            "...oBBoMMBbbBo..",
            "..oWwoBbbbBBo...",
            ".oWwo..oooo.....",
            "oSSo............",
            "ooo.............",
            "................",
        ],
        {
            "o": "#191c26",  # dark forged-steel outline
            "w": "#4f3728",  # dark wood grip
            "W": "#f2f8ff",  # bright specular steel edge
            "S": "#b8c6d6",  # polished steel mid & magnet tips
            "M": "#6f7d8f",  # shaded steel fuller
            "r": "#a31e26",  # shaded magnet red
            "R": "#eb3b3b",  # bright magnet red pole
            "b": "#1f4e9e",  # shaded magnet blue
            "B": "#3b8beb",  # bright magnet blue pole
        },
    ),

    # --------------------------------------------------------------------------
    # 9. GPU Blade
    # Sleek angular dark-gunmetal graphics-card cleaver blade with a glowing
    # neon-green cooling fan at the hilt and bright lime PCB edge traces.
    # --------------------------------------------------------------------------
    "gpu_blade": (
        [
            "............ooo.",
            "...........oMDLo",
            "..........oMDDLo",
            ".........oMDGDLo",
            "........oMDGGDLo",
            ".......oMDDGGGo.",
            "......oMDDGDDGo.",
            ".....oMDDGDDGo..",
            "...ooMDDDDDGo...",
            "..oMGDGLGDDo....",
            "..oMGLDGGDo.....",
            "..oMDGDGMDo.....",
            ".oDDo.oooo......",
            "oGLo............",
            "ooo.............",
            "................",
        ],
        {
            "o": "#101712",  # deep carbon-black outline
            "D": "#262e2a",  # dark GPU heatsink shroud
            "M": "#596961",  # lit anodized gunmetal chamfer
            "G": "#2ec73e",  # glowing GPU neon green
            "L": "#9eff80",  # bright lime circuit/edge glow
        },
    ),

    # --------------------------------------------------------------------------
    # 10. TPU Blade
    # Sleek white-ceramic, gleaming royal-gold, and electric sky-cyan Tensor
    # Processing Unit broadsword with a glowing cyan tensor channel & core gem.
    # --------------------------------------------------------------------------
    "tpu_blade": (
        [
            "............ooo.",
            "...........oWGGo",
            "..........oWCCWo",
            ".........oWCCWWo",
            "........oWCCWWo.",
            ".......oWCCWWo..",
            "......oWCCWWo...",
            ".....oWCCWWo....",
            "..oooWCCWWo.....",
            "..oGGWCCGo......",
            "...oGgCGgo......",
            "..oDGGgGGo......",
            ".oDGo..oGo......",
            "oCCo....oo......",
            "ooo.............",
            "................",
        ],
        {
            "o": "#152536",  # deep tech-navy outline
            "D": "#2b4257",  # dark metallic grip
            "g": "#9e6c1e",  # shaded royal gold
            "G": "#f2c249",  # gleaming royal gold trim
            "W": "#eef6fc",  # bright white ceramic blade bevel
            "C": "#4fd8ff",  # glowing electric tensor cyan
        },
    ),

    # --------------------------------------------------------------------------
    # 11. Seven-Handled Sword
    # Gleaming steel broadsword blade emerging from a hilarious starburst of
    # 7 distinct brown-wood & brass-pommel sword hilts radiating outward!
    # --------------------------------------------------------------------------
    "seven_handled_sword": (
        [
            ".............oo.",
            "......oo...ooLSo",
            ".....oGo..oLLSSo",
            ".....oWo.oLLSSMo",
            "..oo.oWooLLSSMo.",
            ".oGo.oWoLLSSMo..",
            "..oWooMoLSSMo...",
            "...oWMoMSSMo..o.",
            "oo..oMMSSMMo.oGo",
            "oGoWWMSMMWWMWWo.",
            ".oooMMSMMoooo...",
            "...oWoMwoWWo....",
            "..oWo.oWo.oWWo..",
            ".oGo..oWo..oGo..",
            "..o...oGo...oo..",
            ".......o........",
        ],
        {
            "o": "#1c1c24",  # dark forged-iron outline
            "w": "#59351e",  # shaded handle wood
            "W": "#996038",  # lit handle wood
            "G": "#d9a94e",  # gleaming brass pommel caps
            "M": "#697585",  # shaded steel crossguard/blade
            "S": "#b8c5d6",  # bright polished steel
            "L": "#f0f7ff",  # gleaming specular blade edge
        },
    ),

    # --------------------------------------------------------------------------
    # 12. Fish Fish Fish
    # Three bright turquoise-and-coral fish skewered head-to-tail along a
    # diagonal wooden stick like a triumphant fish kebab!
    # --------------------------------------------------------------------------
    "fish_fish_fish": (
        [
            "............oo..",
            "..........ooTTTo",
            ".........oTAAETo",
            ".........oOTTTTo",
            "........oOOooTo.",
            "......ooTTTo.o..",
            ".....oTAAETo....",
            ".....oOTTTTo....",
            "....oOOooTo.....",
            "..ooTTTo.o......",
            ".oTAAETo........",
            ".oOTTTTo........",
            "oOOooTo.........",
            "oWo..o..........",
            "oo..............",
            "................",
        ],
        {
            "o": "#132630",  # deep ocean outline
            "T": "#2d8a94",  # rich turquoise fish body
            "A": "#7ce0db",  # bright aqua fish highlight
            "O": "#f0782e",  # vivid orange-coral fins & tail
            "E": "#12171f",  # cute black fish eye
            "W": "#945f36",  # wooden kebab skewer stick
        },
    ),

    # --------------------------------------------------------------------------
    # 13. Fish Gun
    # Plump spotted sea-green & turquoise fish facing right with a carved
    # mahogany pistol grip and steel trigger guard tucked under its belly.
    # --------------------------------------------------------------------------
    "fish_gun": (
        [
            "................",
            "................",
            ".....ooooo......",
            "....oDDTTTooo...",
            ".oo.oDTTAAATTTo.",
            "oTToDTAAATTTETTo",
            "oAToTAAATTTATTTM",
            "oTToTTAAATTATTMo",
            ".oo.oTTAAAAAToo.",
            ".....oWWMMMo....",
            "....oWwwMo......",
            "....oWwo........",
            "...oWwo.........",
            "...oWo..........",
            "....oo..........",
            "................",
        ],
        {
            "o": "#142623",  # deep sea-pine outline
            "D": "#1e6655",  # dark dorsal sea-green
            "T": "#3ca688",  # vibrant turquoise-green fish body
            "A": "#8ae0c0",  # bright mint-aqua belly & spots
            "E": "#12171c",  # crisp fish eye
            "M": "#6f7d8c",  # gunmetal barrel mouth & trigger
            "w": "#66341c",  # dark mahogany pistol grip
            "W": "#a65d35",  # lit mahogany pistol grip
        },
    ),

    # --------------------------------------------------------------------------
    # 14. Shrimp Pistol
    # Curved coral-pink cooked prawn shaped like a sidearm pointing right:
    # segmented horizontal barrel back, cute dark eye & whisker, curved tail grip.
    # --------------------------------------------------------------------------
    "shrimp_pistol": (
        [
            "................",
            "...........ooo..",
            "....ooooo.o...o.",
            "...oPCCCSoooo...",
            "..oPCSSCCCECCo..",
            ".oPCSDCCSCCCCCo.",
            ".oPSDCSCCoooo...",
            ".oPCSDSCo.......",
            "..oPDDCo........",
            "..oPCSDo........",
            "...oPDCoo.......",
            "...oRCRRo.......",
            "....oRRRRo......",
            ".....oooo.......",
            "................",
            "................",
        ],
        {
            "o": "#3b1414",  # deep prawn-maroon outline
            "D": "#a62922",  # shaded coral segment crease
            "R": "#c4352b",  # rich red-coral tail fan
            "C": "#eb5c3f",  # vibrant cooked shrimp coral
            "P": "#ff9673",  # bright salmon-pink top edge
            "S": "#ffd9c2",  # creamy white-pink shrimp band
            "E": "#171112",  # cute black shrimp eye
        },
    ),

    # --------------------------------------------------------------------------
    # 15. Flamethrower Wand
    # Diagonal brass-and-steel blowtorch wand with a strapped crimson mini
    # fuel canister & hose on the underside and a roaring fireball at the tip.
    # --------------------------------------------------------------------------
    "flamethrower_wand": (
        [
            "............oo..",
            "..........ooFOo.",
            ".........oFYYFOo",
            ".........oFYYWYo",
            "........oOOYYFOo",
            ".......oMGoOFOo.",
            "...oo..oGMo.oo..",
            "..oRWoGGMo......",
            ".oRWWGMo........",
            ".oRRgMo.........",
            "..oRMo..........",
            "..oGMo..........",
            ".oGgo...........",
            "oGgo............",
            "ooo.............",
            "................",
        ],
        {
            "o": "#26130f",  # warm soot-brown outline
            "g": "#85551d",  # shaded brass wand
            "G": "#e3ab3b",  # gleaming brass wand & collar
            "M": "#768291",  # steel nozzle & clamp
            "R": "#d62929",  # crimson fuel canister
            "W": "#f5f0e4",  # white tank band & white-hot core
            "O": "#c93114",  # deep outer flame red-orange
            "F": "#ff7e1c",  # blazing orange flame
            "Y": "#ffe859",  # bright yellow flame core
        },
    ),

    # --------------------------------------------------------------------------
    # 16. Slingshot
    # Chunky Y-shaped oak slingshot with tan elastic bands stretching from
    # both fork prongs down-right to a stitched leather ammo pouch.
    # --------------------------------------------------------------------------
    "slingshot": (
        [
            "................",
            "....oo..........",
            "...oEEo.........",
            "...oWwo...oo....",
            "...oWwo..oEEo...",
            "....oWwo.oWwo...",
            "....oWwooWwoEo..",
            ".....oWWwwo.oEo.",
            ".....oWwo....oEo",
            "....oWwo..oo..Eo",
            "...oWwo..oLPoEEo",
            "..oWwo...oLPPLo.",
            "..oWwo....oLLo..",
            "..oMo......oo...",
            "...oo...........",
            "................",
        ],
        {
            "o": "#29180e",  # dark oak outline
            "w": "#663c22",  # shaded slingshot wood
            "W": "#a86e40",  # lit slingshot wood
            "M": "#4f2e1b",  # handle base
            "E": "#f0d399",  # bright tan elastic band
            "L": "#7a492a",  # dark stitched leather pouch
            "P": "#b8794b",  # lit leather pouch center
        },
    ),

    # --------------------------------------------------------------------------
    # 17. Backwards Bow
    # Classic oak recurve bow mounted BACKWARDS: straight pale bowstring along
    # the top-left diagonal, curved wooden bow stave arching to the bottom-right!
    # --------------------------------------------------------------------------
    "backwards_bow": (
        [
            "................",
            "...........ooo..",
            "..........oSwo..",
            ".........oSoWwo.",
            "........oSo.oWwo",
            ".......oSo..oWwo",
            "......oSo..oWwo.",
            ".....oSo..oGLo..",
            "....oSo..oWwo...",
            "...oSo..oWwo....",
            "..oSo..oWwo.....",
            ".oSo..oWwo......",
            ".oWooWwo........",
            "..oooo..........",
            "................",
            "................",
        ],
        {
            "o": "#29160c",  # dark oak outline
            "w": "#633920",  # shaded bow stave wood
            "W": "#a86b3b",  # lit bow stave wood
            "G": "#4a2c1c",  # leather handgrip dark
            "L": "#825236",  # leather handgrip lit
            "S": "#e8eff5",  # taut pale bowstring
        },
    ),

    # --------------------------------------------------------------------------
    # 18. Smart Homing Bow
    # High-tech obsidian-slate & electric-cyan recurve bow (normal arc top-left,
    # glowing cyan laser string) with a crisp cyan targeting crosshair reticle.
    # --------------------------------------------------------------------------
    "smart_homing_bow": (
        [
            "................",
            ".........oooo...",
            "......oooMCCCo..",
            "....ooMDMoooCoo.",
            "...oMCCDo..oCo..",
            "..oMDMoo..oCo...",
            "..oMDo...oCo....",
            ".oMCDo..oCo.....",
            ".oMDo..oCo......",
            ".oDDo.oCo...o...",
            ".oMCo.oCo..oCo..",
            "..oCooCo..oCWCo.",
            "...ooo.....oCo..",
            "............o...",
            "................",
            "................",
        ],
        {
            "o": "#121d2b",  # deep tech-obsidian outline
            "D": "#2e394a",  # dark carbon recurve frame
            "M": "#5d6e85",  # lit gunmetal bow limb
            "C": "#47dcff",  # glowing electric-cyan laser & reticle
            "W": "#e0ffff",  # white-hot target lock dot
        },
    ),

    # --------------------------------------------------------------------------
    # 19. Hexed Rod
    # Cursed dark-violet witch fishing rod with silver reel, glowing lavender
    # line, and a glowing amethyst rune bobber (strictly 0 magenta!).
    # --------------------------------------------------------------------------
    "hexed_rod": (
        [
            "...........ooo..",
            "..........oPPoo.",
            ".........oPPo.Lo",
            "........oPPo..Lo",
            ".......oPPo..Lo.",
            "......oPPo...Lo.",
            ".....oPPo....Lo.",
            "....oPPo....Lo..",
            "...oPPo....oo...",
            "..oPPo....oVAo..",
            ".oPPoSo..oVWAo..",
            "oPPoSSo..oVVVo..",
            "oDo.oo....oVo...",
            ".oo........o....",
            "................",
            "................",
        ],
        {
            "o": "#1d102b",  # deep hex-indigo outline
            "D": "#382252",  # dark cursed handle butt
            "P": "#6b3f94",  # rich witch-purple rod
            "L": "#9f78c4",  # luminous lavender fishing line
            "S": "#b8bed4",  # silver-lavender reel
            "V": "#8b47c7",  # glowing amethyst bobber (g=71, 0 magenta)
            "A": "#be72f0",  # bright rune-violet highlight (g=114, 0 magenta)
            "W": "#f5e3ff",  # glowing white-lavender rune glint
        },
    ),

    # --------------------------------------------------------------------------
    # 20. Whiskerline Rod
    # Warm golden-oak angler's rod with silver reel, golden fishing line, and
    # an orange-and-cream catfish bobber sporting flaring golden whiskers!
    # --------------------------------------------------------------------------
    "whiskerline_rod": (
        [
            "...........ooo..",
            "..........oWWoo.",
            ".........oWwo.Lo",
            "........oWwo..Lo",
            ".......oWwo..Lo.",
            "......oWwo...Lo.",
            ".....oWwo....Lo.",
            "....oWwo....oo..",
            "...oWwo...oOOo..",
            "..oWwo...oOYYo..",
            ".oWwoSo..oCCCo..",
            "oWwoSSo.oGoGoGo.",
            "oMo.oo..o..o..o.",
            ".oo.............",
            "................",
            "................",
        ],
        {
            "o": "#291a10",  # warm oak outline
            "M": "#4f2e1b",  # dark wood butt
            "w": "#734625",  # shaded rod wood
            "W": "#b87942",  # lit golden-oak rod
            "L": "#e8cfa0",  # bright golden-cream fishing line
            "S": "#b8c4d4",  # bright steel fishing reel
            "O": "#e36d1e",  # bright bobber orange top
            "Y": "#ffba42",  # gleaming orange-gold highlight
            "C": "#fff0c4",  # warm cream bobber underside
            "G": "#f5c85c",  # flaring golden catfish whiskers
        },
    ),

    # --------------------------------------------------------------------------
    # 21. Leaf Blower
    # Chunky safety-yellow handheld motorized leaf blower with top carry grip,
    # circular side intake fan vent, and long angled dark-charcoal blower snout.
    # --------------------------------------------------------------------------
    "leaf_blower": (
        [
            "................",
            "................",
            "...ooooo........",
            "..oYFFYYo.......",
            ".oYFoDDoYo......",
            "oYFFYYYYFYo.....",
            "oYFDDDDYFYoo....",
            "oYDDMDDDYYMMoo..",
            "oYDMYMMDYYMMMMoo",
            "oOYDDDDYYDDDDMMo",
            ".oOYYYYYOoDDDDMo",
            "..ooOOoDo..oDDDo",
            ".....ooo....ooo.",
            "................",
            "................",
            "................",
        ],
        {
            "o": "#1a1816",  # dark industrial soot outline
            "D": "#2e343d",  # dark charcoal fan grille & snout shadow
            "M": "#697585",  # lit slate blower nozzle
            "O": "#ad6e14",  # shaded mustard underside
            "Y": "#ebaa26",  # vibrant safety-yellow housing
            "F": "#ffe366",  # bright sunny top highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 22. Leaf Vacuum
    # Mint-teal & sea-green handheld leaf vacuum pointing bottom-left with wide
    # flared intake nozzle and plump tan burlap dust bag hanging at bottom-right.
    # --------------------------------------------------------------------------
    "leaf_vacuum": (
        [
            "................",
            ".......ooooo....",
            "......oAATTTo...",
            ".....oAATDDoTo..",
            "....oAATTTAATo..",
            "...oATTAAATTTo..",
            "..oATTTTATDDTo..",
            ".oATTTTDoDBBo...",
            "oAATTTDoBCCBBo..",
            "oDATTDoBCCCCBo..",
            "oDDADDo.oBCCCBo.",
            "oDDDDDo..oBCCBo.",
            ".ooooo....oBBo..",
            "...........oo...",
            "................",
            "................",
        ],
        {
            "o": "#132420",  # deep pine-slate outline
            "D": "#1e594c",  # dark teal intake/shadow
            "T": "#34947a",  # rich sea-green vacuum housing
            "A": "#73d6b5",  # bright mint-teal highlight
            "B": "#8f795c",  # shaded burlap dust bag
            "C": "#dec9a4",  # plump warm tan canvas bag
        },
    ),
}


def write_gui_model(item_id: str) -> str:
    path = os.path.join(MODEL_DIR, f"{item_id}_gui.json")
    payload = {
        "parent": "minecraft:item/generated",
        "textures": {
            "layer0": f"tomyen:item/{item_id}_gui",
        },
    }
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(payload, f, indent=2)
        f.write("\n")
    return path


def wrap_item_definition(item_id: str) -> str:
    """Idempotently wrap items/<id>.json root 'model' in a display_context select."""
    path = os.path.join(ITEMS_DIR, f"{item_id}.json")
    with open(path, "r", encoding="utf-8") as f:
        data = json.load(f)

    orig_model = data["model"]
    # Check idempotency: if already wrapped in display_context select for gui/ground/fixed,
    # unwrap fallback so repeated runs never double-wrap.
    if (
        isinstance(orig_model, dict)
        and orig_model.get("type") == "minecraft:select"
        and orig_model.get("property") == "minecraft:display_context"
        and isinstance(orig_model.get("cases"), list)
        and any(
            isinstance(c, dict) and c.get("when") == ["gui", "ground", "fixed"]
            for c in orig_model["cases"]
        )
        and "fallback" in orig_model
    ):
        fallback_model = orig_model["fallback"]
    else:
        fallback_model = orig_model

    data["model"] = {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [
            {
                "when": [
                    "gui",
                    "ground",
                    "fixed",
                ],
                "model": {
                    "type": "minecraft:model",
                    "model": f"tomyen:item/{item_id}_gui",
                },
            }
        ],
        "fallback": fallback_model,
    }

    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")
    return path


def build_contact_sheet(
    rendered: list[tuple[str, list[tuple[int, int, int, int]]]],
    out_path: str,
    scale: int = 12,
    cols: int = 6,
) -> None:
    """Create a crisp 6x4 upscaled contact sheet on a subtle dark slate checkerboard."""
    rows = (len(rendered) + cols - 1) // cols
    pad = 16
    cell = 16 * scale
    w = cols * cell + (cols + 1) * pad
    h = rows * cell + (rows + 1) * pad
    bg_a = (42, 46, 56, 255)
    bg_b = (52, 57, 70, 255)
    border = (24, 27, 34, 255)
    canvas = [border] * (w * h)

    for idx, (_name, pixels) in enumerate(rendered):
        col = idx % cols
        row = idx // cols
        ox = pad + col * (cell + pad)
        oy = pad + row * (cell + pad)
        for py in range(16):
            for px in range(16):
                r, g, b, a = pixels[py * 16 + px]
                for sy in range(scale):
                    for sx in range(scale):
                        cx = ox + px * scale + sx
                        cy = oy + py * scale + sy
                        if a == 255:
                            canvas[cy * w + cx] = (r, g, b, 255)
                        else:
                            canvas[cy * w + cx] = bg_a if ((px + py) % 2 == 0) else bg_b
    write_png(out_path, w, h, canvas)


def main() -> int:
    contact_path = None
    if "--contact-sheet" in sys.argv:
        idx = sys.argv.index("--contact-sheet")
        contact_path = sys.argv[idx + 1]

    assert list(SPRITES.keys()) == ITEM_IDS, "SPRITES keys must exactly match ITEM_IDS!"

    rendered: list[tuple[str, list[tuple[int, int, int, int]]]] = []
    all_issues: list[str] = []

    for item_id in ITEM_IDS:
        grid, palette = SPRITES[item_id]
        pixels = render_grid(grid, palette)
        issues, cavities = audit_sprite(item_id, pixels)
        all_issues.extend(issues)

        tex_path = os.path.join(TEX_DIR, f"{item_id}_gui.png")
        write_png(tex_path, 16, 16, pixels)
        write_gui_model(item_id)
        wrap_item_definition(item_id)

        rendered.append((item_id, pixels))
        opaque = sum(1 for p in pixels if p[3] > 0)
        cav_note = f", open_window={len(cavities[0])}px" if cavities else ""
        print(f"Baked {item_id}_gui.png ({opaque}/256 opaque px{cav_note}) + model + item wrapper")

    if contact_path:
        build_contact_sheet(rendered, contact_path, scale=12, cols=6)
        print(f"Wrote contact sheet: {contact_path}")

    if all_issues:
        print("AUDIT ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print(f"All {len(rendered)} melee/rod/bow/novelty GUI sprites passed audit cleanly!")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
