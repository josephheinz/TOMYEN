#!/usr/bin/env python3
"""Generate 27 crisp 16x16 Mojang Jappa-style GUI inventory sprites, item models,
and display_context JSON wrappers for TOMYEN Firearms (Sheet 1: 14 Modern +
Sheet 2: 13 Scrap, Wild & Sci-Fi).

Pure Python 3 (standard library only: struct + zlib + json) so it runs
deterministically in any environment without external packages.

Usage:
    python tools/sprites/build_inv_124_guns.py [--contact-sheet PATH]
"""

import collections
import json
import os
import struct
import sys
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
ASSETS = os.path.join(REPO, "src", "main", "resources", "assets", "tomyen")
TEX_DIR = os.path.join(ASSETS, "textures", "item")
MODEL_DIR = os.path.join(ASSETS, "models", "item")
ITEMS_DIR = os.path.join(ASSETS, "items")

CLEAR = (0, 0, 0, 0)

ITEM_IDS: list[str] = [
    # Sheet 1 (14 Modern Firearms)
    "glock",
    "m1911",
    "snub_revolver",
    "revolver_357",
    "mac10",
    "mp5",
    "m4",
    "akm",
    "galil",
    "m249",
    "awp",
    "remington_870",
    "spas12",
    "rpg7",
    # Sheet 2 (13 Scrap, Wild & Sci-Fi Guns)
    "pipe_pistol",
    "pipe_rifle",
    "junk_repeater",
    "sawed_off",
    "blunderbuss",
    "lever_action",
    "flare_gun",
    "nail_gun",
    "harpoon_gun",
    "minigun",
    "railgun",
    "laser_rifle",
    "ray_gun",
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
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)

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


def audit_sprite(name: str, pixels: list[tuple[int, int, int, int]]) -> list[str]:
    issues: list[str] = []
    w, h = 16, 16
    opaque = 0
    for y in range(h):
        for x in range(w):
            r, g, b, a = pixels[y * w + x]
            if a > 0:
                opaque += 1
                if r > 200 and g < 60 and b > 200:
                    issues.append(f"{name}: magenta pixel at ({x},{y}) -> {(r, g, b, a)}")

    # BFS from border transparent pixels to detect accidental interior holes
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

    holes = [
        (x, y)
        for y in range(h)
        for x in range(w)
        if pixels[y * w + x][3] == 0 and not visited[y][x]
    ]
    if holes:
        issues.append(f"{name}: {len(holes)} interior transparent hole(s) at {holes}")
    if opaque < 55:
        issues.append(f"{name}: too sparse ({opaque} opaque pixels)")
    return issues


# ==============================================================================
# 27 Firearm Sprite Definitions (16x16 Jappa-style: top-left light, hue-shifted
# dark outlines, 0 interior holes, 0 magenta pixels)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # ==========================================================================
    # SHEET 1 — 14 MODERN FIREARMS
    # ==========================================================================

    # 1. Glock — blocky matte-charcoal polymer pistol pointing up-right
    "glock": (
        [
            "................",
            "...........oo...",
            "..........oSSo..",
            ".........oSMMDo.",
            "........oSMMDDo.",
            ".......oSMMDDo..",
            "......oSMMDDo...",
            ".....oSMMDDo....",
            "....oSMMDDDDo...",
            "...oSMDDDDoo....",
            "...oDDDDDo......",
            "....oDDMDo......",
            ".....oDMDo......",
            ".....oDMDo......",
            ".....oDDDo......",
            "......ooo.......",
        ],
        {
            "o": "#14161c",  # deep cool obsidian outline
            "D": "#2a2e36",  # matte black polymer & underside
            "M": "#474d59",  # dark parkerized slide steel
            "S": "#6f7785",  # top-lit matte slide bevel
        },
    ),

    # 2. M1911 — sleek brushed steel slide, hammer spur, warm walnut wood grip
    "m1911": (
        [
            "................",
            "............oo..",
            "...........oWSo.",
            "..........oWSMMo",
            ".........oWSMDo.",
            "........oWSMDo..",
            ".......oWSMDo...",
            "......oWSMDo....",
            "....ooWSMDDDo...",
            "...oSoSMDDDo....",
            "....oDMbBDo.....",
            ".....oMBBwo.....",
            ".....oMBBwo.....",
            ".....oMBbwo.....",
            ".....oDbbDo.....",
            "......oooo......",
        ],
        {
            "o": "#171a21",  # cool blued-steel outline
            "D": "#38404d",  # dark steel frame shadow
            "M": "#687382",  # mid brushed steel
            "S": "#9faab8",  # light brushed steel
            "W": "#d9e2ec",  # top-lit metallic slide specular
            "B": "#9e5c34",  # warm walnut wood grip highlight
            "b": "#733e20",  # mid walnut wood grip
            "w": "#4f2914",  # shaded grip panel edge
        },
    ),

    # 3. Snub Revolver — stubby short gunmetal barrel, fluted cylinder, curved wood grip
    "snub_revolver": (
        [
            "................",
            "................",
            "...........oo...",
            "..........oSSo..",
            ".........oSMMo..",
            ".......ooSMDo...",
            ".....ooSMDMDo...",
            "....oSoMDMDMDo..",
            ".....ooSMDDDDo..",
            ".....oWBMDDDo...",
            "....oWBBboDDo...",
            "....oWBbbooo....",
            "....oWBbo.......",
            "....oWbbo.......",
            ".....ooo........",
            "................",
        ],
        {
            "o": "#181a21",  # dark gunmetal outline
            "D": "#383e4a",  # shadowed steel & cylinder flutes
            "M": "#646d7d",  # mid blued revolver steel
            "S": "#9aa4b5",  # top-lit steel highlight
            "W": "#b36c3e",  # top-lit warm wood grip
            "B": "#874b26",  # mid walnut revolver grip
            "b": "#592f17",  # shaded walnut underside
        },
    ),

    # 4. .357 Revolver — long gleaming chrome-silver barrel, bright cylinder, mahogany grip
    "revolver_357": (
        [
            "..............o.",
            "............ooWo",
            "...........oWSMo",
            "..........oWSMo.",
            ".........oWSMo..",
            ".......ooWSMo...",
            "......oWSWSMDo..",
            "....ooSMWSMDo...",
            "....oSoSMDDDDo..",
            ".....oRBMDDDo...",
            "....oRBBboDDo...",
            "....oRBbbooo....",
            "....oRBbo.......",
            "....oRbbo.......",
            ".....ooo........",
            "................",
        ],
        {
            "o": "#1a1f29",  # deep steel-navy outline
            "D": "#4c5766",  # shaded chrome underside
            "M": "#8291a3",  # mid polished steel
            "S": "#c4d1de",  # bright chrome barrel & cylinder
            "W": "#f2f7fc",  # gleaming silver specular
            "R": "#b85535",  # warm lit mahogany grip
            "B": "#8a3820",  # rich reddish mahogany
            "b": "#592213",  # shadowed mahogany underside
        },
    ),

    # 5. MAC-10 — horizontal boxy stamped-steel SMG pointing right, long vertical mag
    "mac10": (
        [
            "................",
            "................",
            "..o........o....",
            ".oooooooooooo...",
            ".oDSSSSSSSSMo...",
            ".oDMMMMMMMMMooo.",
            ".oDMMDDDDMMMDMo.",
            ".oDDDDDDDDDDooo.",
            "..oooDMDDDoDo...",
            ".....oDMDDoo....",
            ".....oDMDDo.....",
            ".....oDMDo......",
            ".....oDMDo......",
            ".....oDMDo......",
            ".....oDDDo......",
            "......ooo.......",
        ],
        {
            "o": "#14171d",  # deep slate outline
            "D": "#2c313b",  # dark stamped steel & grip
            "M": "#4f5766",  # mid matte parkerized body
            "S": "#7c8696",  # top-lit boxy receiver bevel
        },
    ),

    # 6. MP5 — compact tactical SMG, slim stock, curved banana mag, red selector pip
    "mp5": (
        [
            "................",
            "............oo..",
            "...........oSSo.",
            ".........ooSMMo.",
            "........oSMMDDo.",
            ".......oSMMDDo..",
            "......oSMMDDo...",
            ".....oSMMDDo....",
            "....oSMRMDDoo...",
            "...oSMDDDDSMo...",
            "..oSMDoDMooSMo..",
            ".oSMDo.oMDo.oSMo",
            "oSMDo..oDDo..oMo",
            "oDDo....oo....oo",
            ".oo.............",
            "................",
        ],
        {
            "o": "#13161c",  # deep charcoal-navy outline
            "D": "#292e38",  # matte black tactical polymer
            "M": "#48505e",  # mid gunmetal receiver & curved mag
            "S": "#7d8899",  # top-lit steel bevel & curved mag edge
            "R": "#e33b3b",  # iconic red fire-selector pip
        },
    ),

    # 7. M4 — dark tactical carbine, raised carry handle, front A-frame sight, STANAG mag
    "m4": (
        [
            "................",
            ".............oo.",
            "............oSMo",
            "...........oSMo.",
            ".........ooSMo..",
            ".........oSSMDo.",
            ".....ooo.oSMDo..",
            "....oSSSoSMDo...",
            "....oMoDSMDo....",
            "...oSMDDDDDDo...",
            "..oSMDDDDDMMo...",
            ".oSMDoDMDoMMDo..",
            "oSMDo.oMDo.oMDo.",
            "oDDDo.oDDo..oo..",
            ".ooo...oo.......",
            "................",
        ],
        {
            "o": "#14171e",  # dark charcoal outline
            "D": "#2a2f38",  # dark tactical matte receiver
            "M": "#4d5766",  # mid anodized aluminum & STANAG mag
            "S": "#7e8a9c",  # top-lit rail & carry-handle bevel
        },
    ),

    # 8. AKM — iconic warm orange-amber wood stock/handguard/grip + big curved banana mag
    "akm": (
        [
            "................",
            ".............oo.",
            "...........ooSMo",
            "..........oSSMo.",
            ".........oWWSMo.",
            "........oWWOMMo.",
            ".......oWWOOwo..",
            "......oSMOOwo...",
            ".....oSMMDDo....",
            "....oSMMDDDoo...",
            "..ooWWMDDDoSMo..",
            ".oWWwwoWwo.oSMo.",
            "oWWwwo.oWo..oSMo",
            "oWwwDo..oo..oMDo",
            ".oooo........oo.",
            "................",
        ],
        {
            "o": "#1c1514",  # dark warm iron outline
            "D": "#2e333d",  # dark blued AK receiver & mag shadow
            "M": "#555e6e",  # mid stamped steel & banana mag
            "S": "#8792a3",  # top-lit barrel & banana mag spine
            "W": "#ed8936",  # bright warm amber-orange AK laminate wood
            "O": "#c45b1c",  # rich mid laminated wood
            "w": "#7d3511",  # shaded wood underside
        },
    ),

    # 9. Galil — military olive-sage green furniture, sleek receiver, folding stock, boxy mag
    "galil": (
        [
            "................",
            ".............oo.",
            "...........ooSMo",
            "..........oGGSMo",
            ".........oGGGMo.",
            "........oGGGgDo.",
            ".......oGGGgDo..",
            "......oGGGgDo...",
            ".....oSMGgDDo...",
            "....oSMGDDDDo...",
            "...oGMDDoDMoSMo.",
            "..oGDo.oMDoSMDo.",
            ".oGDo..oDDo.oMDo",
            "oGGDo...oo...oo.",
            "oDDo............",
            ".oo.............",
        ],
        {
            "o": "#181d18",  # dark olive-charcoal outline
            "D": "#2d3338",  # dark gunmetal receiver/grip
            "M": "#555e66",  # mid steel receiver & magazine
            "S": "#848f99",  # top-lit steel barrel/rail
            "G": "#8f9c68",  # lit olive-sage tactical furniture
            "g": "#5d6943",  # shaded military olive-drab
        },
    ),

    # 10. M249 — heavy perforated LMG, olive-green box mag underneath, gleaming gold ammo belt
    "m249": (
        [
            "................",
            "............oo..",
            "...........oSMo.",
            ".........ooSMMDo",
            "........oSSMDMDo",
            ".......oSMDMDDDo",
            "......oSMDDMDDo.",
            ".....oSMYMDDo...",
            "....oSMYYMDDo...",
            "...oSMDDyYGo....",
            "..oSMDDDoGGGo...",
            ".oSMDoDMoGGggo..",
            "oSMDo.oDo.oGggo.",
            "oDDDo..o...ooo..",
            ".ooo............",
            "................",
        ],
        {
            "o": "#16191d",  # heavy dark iron outline
            "D": "#2c313b",  # dark heavy gunmetal & cooling holes
            "M": "#525b69",  # mid LMG steel shroud
            "S": "#838e9e",  # top-lit heavy barrel highlight
            "G": "#6d8538",  # military olive-green ammo box
            "g": "#455723",  # shaded olive box side
            "Y": "#f7cf48",  # gleaming golden brass ammo belt
            "y": "#b8821d",  # shaded brass link
        },
    ),

    # 11. AWP — corner-to-corner sniper, bright olive-green thumbhole stock, raised scope
    "awp": (
        [
            "..............o.",
            ".............oSo",
            ".......oo...oSMo",
            "......oWSo.oSMo.",
            ".....oSMMooSMo..",
            "....oSMDoDSMo...",
            "...oSMoLGGSMo...",
            "....ooLGGDo.....",
            "....oLGGgDo.....",
            "...oLGGgDo......",
            "..oLGgGDo.......",
            ".oLGDDGDo.......",
            "oLGDDGoo........",
            "oLGGgo..........",
            ".oooo...........",
            "................",
        ],
        {
            "o": "#171c16",  # deep forest-slate outline
            "D": "#2d333b",  # dark scope tube & thumbhole recess
            "M": "#566170",  # mid precision barrel & scope
            "S": "#8a97a8",  # top-lit barrel & scope edge
            "W": "#d4e8f7",  # sniper scope lens glint
            "L": "#96b34b",  # bright AWP olive-green chassis
            "G": "#6a8530",  # mid sniper-green stock
            "g": "#44591d",  # shaded green underside
        },
    ),

    # 12. Remington 870 — classic warm wood stock + wood pump forend + sleek blued steel barrel
    "remington_870": (
        [
            "................",
            ".............oo.",
            "............oSMo",
            "...........oSMDo",
            "..........oSMDo.",
            ".........oSMWBo.",
            "........oSMWWBo.",
            ".......oSMWWbo..",
            "......oSMWBbo...",
            ".....oSMMDDo....",
            "....oSMMDDo.....",
            "...oWWBboo......",
            "..oWWBbDo.......",
            ".oWWBbDo........",
            "oWWBbDo.........",
            ".ooooo..........",
        ],
        {
            "o": "#1c1718",  # warm charcoal-steel outline
            "D": "#364454",  # dark blued-steel underside
            "M": "#60758a",  # classic blued shotgun steel
            "S": "#9ab1c7",  # top-lit steel barrel glint
            "W": "#cf7438",  # lit warm chestnut wood stock & pump
            "B": "#994b21",  # mid chestnut wood
            "b": "#632e13",  # shaded wood underside
        },
    ),

    # 13. SPAS-12 — all-black combat shotgun, thick ventilated heatshield, pistol grip, hook stock
    "spas12": (
        [
            "................",
            "............oo..",
            "...........oSSo.",
            ".........ooSMMDo",
            "........oSDSMDMo",
            ".......oSSDMDDMo",
            "......oSDSMDDDDo",
            ".....oSSDMDDDo..",
            "....oSMDDDDDo...",
            "...oSMDDDDoo....",
            "..oSMDoDMDo.....",
            ".oSMDo.oMDo.....",
            "oSSDo..oDDo.....",
            "oDoDo...oo......",
            ".oo.............",
            "................",
        ],
        {
            "o": "#12151a",  # deep obsidian outline
            "D": "#262b33",  # matte black tactical body & vent holes
            "M": "#495261",  # mid dark steel shroud
            "S": "#8490a3",  # top-lit perforated shroud & hook stock
        },
    ),

    # 14. RPG-7 — flared exhaust bell, wood wrap, twin grips, big olive-green PG-7 warhead
    "rpg7": (
        [
            ".............oo.",
            "............oLGo",
            "...........oLLGo",
            "..........oLLGgo",
            ".........oLLGGgo",
            ".........oGGggo.",
            "........oSMggo..",
            ".......oSMMDo...",
            "......oSMMDoDo..",
            ".....oWWMDoWBo..",
            "....oWWBDo.oo...",
            "...oWWBDo.......",
            "..oSMWBoWBo.....",
            "oSSMBDo.oo......",
            "oDMDoo..........",
            ".ooo............",
        ],
        {
            "o": "#1c1815",  # dark soot-iron outline
            "D": "#343942",  # dark steel launch tube
            "M": "#5d6573",  # mid steel tube
            "S": "#929cab",  # flared exhaust bell highlight
            "W": "#cc6e33",  # warm russet wood heat-shield wrap
            "B": "#8c421c",  # shaded wood wrap & grips
            "L": "#96b34b",  # top-lit olive warhead highlight
            "G": "#688232",  # mid olive-drab warhead
            "g": "#42571d",  # shaded warhead base
        },
    ),

    # ==========================================================================
    # SHEET 2 — 13 SCRAP, WILD & SCI-FI GUNS
    # ==========================================================================

    # 15. Pipe Pistol — rusty iron pipe with bright copper coils & rag-wrapped grip
    "pipe_pistol": (
        [
            "................",
            "................",
            "...........oo...",
            "..........oSSo..",
            ".........oCRrRo.",
            "........oRCRro..",
            ".......oCRCRro..",
            ".....ooSMCRro...",
            "....oSoSMMDDo...",
            ".....oDMMDDDDo..",
            ".....oWTTDoDo...",
            "....oWTtWboo....",
            "....oWtTWbo.....",
            "....oWTTbo......",
            ".....oooo.......",
            "................",
        ],
        {
            "o": "#211410",  # dark rusted-iron outline
            "D": "#3d3738",  # dark scrap steel shadow
            "M": "#6e686b",  # bolted scrap metal receiver
            "S": "#aba5a4",  # worn steel rim & hammer glint
            "R": "#a65432",  # rusty pipe metal
            "r": "#6e341e",  # dark oxidized rust
            "C": "#f08d3c",  # bright copper wire coil wrap
            "W": "#8c5330",  # wood grip base
            "b": "#59321b",  # shaded grip base
            "T": "#e0be8d",  # pale tan cloth/rag tape wrap
            "t": "#a88356",  # shaded cloth wrap
        },
    ),

    # 16. Pipe Rifle — pale plank wood stock + steel strap, silver clamp, long rusty pipe barrel
    "pipe_rifle": (
        [
            "................",
            ".............oo.",
            "............oRro",
            "...........oRRro",
            "..........oRRro.",
            "........ooSRro..",
            ".......oWSMro...",
            "......oWSMro....",
            ".....oWWWro.....",
            "....oWWwDDo.....",
            "...oSPWwoDo.....",
            "..oPSPPwoo......",
            ".oPPpSPo........",
            "oPPppSo.........",
            "oPppoo..........",
            ".ooo............",
        ],
        {
            "o": "#211612",  # dark warm iron outline
            "D": "#3d393b",  # dark scrap iron bracket
            "M": "#7b828c",  # mid steel clamp & strap
            "S": "#c2cad4",  # bright silver hose-clamp highlight
            "R": "#ad5b36",  # rusted iron water-pipe barrel
            "r": "#70361e",  # shaded rust underside
            "W": "#8a4e2a",  # mid rustic wood fore-body
            "w": "#593018",  # shaded wood body
            "P": "#e3c38f",  # pale raw plank buttstock
            "p": "#b08954",  # shaded plank wood
        },
    ),

    # 17. Junk Repeater — wasteland scrap rifle, copper coil shroud, round rust/copper drum mag!
    "junk_repeater": (
        [
            "................",
            "............oo..",
            "...........oSMo.",
            ".........ooCSMo.",
            "........oCrCMDo.",
            ".....oo.oCrCwo..",
            ".....oCoSMrwo...",
            ".....ooSMMDDo...",
            "....oSMMDCCDo...",
            "...oWWMDCCcCoo..",
            "..oWWwDoCCrCCo..",
            ".oSWwwo.oCrCCo..",
            "oSWwwo...oCcco..",
            "oDwoo.....ooo...",
            ".ooo............",
            "................",
        ],
        {
            "o": "#211511",  # dark scrap-iron outline
            "D": "#3c3b42",  # dark iron chassis
            "M": "#767985",  # riveted scrap-steel receiver
            "S": "#b8bfc9",  # bright steel stock cap & muzzle
            "C": "#e88a38",  # bright copper coil & drum highlight
            "c": "#b85c23",  # mid weathered bronze drum
            "r": "#7a3818",  # shaded rusty drum ribs
            "W": "#9c6236",  # patched scrap wood stock
            "w": "#663c1e",  # shaded scrap wood
        },
    ),

    # 18. Sawed-Off — gleaming twin steel barrels + short wood forend + stubby walnut pistol grip
    "sawed_off": (
        [
            "................",
            "................",
            "...........oo...",
            "..........oHSo..",
            ".........oHSDSo.",
            "........oHSDSSMo",
            ".......oHSDSSMo.",
            "......oHSDWWBo..",
            ".....oSMMWWbo...",
            "....oWSMMDbo....",
            "...oWWBDDDDo....",
            "..oWWBboDDo.....",
            "..oWBbbooo......",
            "..oWbbo.........",
            "...ooo..........",
            "................",
        ],
        {
            "o": "#1b1617",  # dark warm gunmetal outline
            "D": "#3b424f",  # dark twin-barrel seam & trigger guard
            "M": "#6f7a8a",  # mid lower steel barrel
            "S": "#a9b6c7",  # bright steel barrel body
            "H": "#e3edf7",  # gleaming top barrel specular
            "W": "#bd6b37",  # lit walnut sawed-off grip & forend
            "B": "#8c4620",  # mid walnut wood
            "b": "#592b12",  # shaded walnut wood
        },
    ),

    # 19. Blunderbuss — curved pirate walnut stock, gold buttcap, silver lockplate, flared brass bell!
    "blunderbuss": (
        [
            "................",
            "...........oo...",
            "..........oYYo..",
            ".........oYGgYo.",
            "........oYGGdgYo",
            ".....oo.oYGGdgYo",
            "....oSSoYGGgGYYo",
            "....oSMMYGGgGgo.",
            "...oWSMWBGGggo..",
            "..oWWBWWBGooo...",
            "..oWBbBDoGo.....",
            ".oWBbboGGo......",
            ".oGbbbooo.......",
            "oYGbo...........",
            ".ooo............",
            "................",
        ],
        {
            "o": "#24160e",  # deep mahogany-bronze outline
            "D": "#3a2d28",  # dark lock recess
            "M": "#7c8694",  # shaded flintlock steel
            "S": "#cfd9e6",  # gleaming silver flintlock hammer
            "W": "#a65929",  # lit polished walnut stock
            "B": "#753918",  # rich dark pirate walnut
            "b": "#4a220d",  # deep walnut shadow
            "Y": "#fff08a",  # bright specular gold brass lip
            "G": "#e3a62b",  # gleaming golden-brass trumpet barrel
            "g": "#9e6318",  # shaded antique brass
            "d": "#4d270c",  # recessed inner trumpet bore
        },
    ),

    # 20. Lever Action — classic Western Winchester: walnut stock, gleaming silver receiver, gold lever loop
    "lever_action": (
        [
            "................",
            ".............oo.",
            "............oSMo",
            "...........oSMDo",
            "..........oSMDo.",
            "........ooSSDo..",
            ".......oWWBSMo..",
            "......oHSHWBo...",
            ".....oHSSMBo....",
            "....oWSSMDo.....",
            "...oWWBGGGo.....",
            "..oWWbGoGgo.....",
            ".oWWbboGgo......",
            "oWWbDo.oo.......",
            "oBbDo...........",
            ".ooo............",
        ],
        {
            "o": "#1c1614",  # deep warm steel outline
            "D": "#363e4d",  # dark blued-steel barrel underside
            "M": "#667385",  # mid western blued steel barrel
            "S": "#b8c6d6",  # polished silver receiver & barrel band
            "H": "#eef6ff",  # gleaming chrome receiver specular
            "W": "#b86432",  # warm walnut rifle stock & forend
            "B": "#87421d",  # mid walnut stock
            "b": "#572810",  # shaded walnut underside
            "G": "#edb839",  # gleaming golden-brass finger lever
            "g": "#a67119",  # shaded brass lever loop
        },
    ),

    # 21. Flare Gun — vivid safety-orange stubby flare pistol with flared muzzle & dark charcoal grip
    "flare_gun": (
        [
            "................",
            "................",
            "..........oo....",
            ".........oLLo...",
            "........oLOro...",
            "......ooLOOrLo..",
            ".....oLLOOOrLo..",
            "....oLLOOOOOro..",
            "....oLOOOMOOo...",
            "...oOODDMOOo....",
            "...oODDMDoDo....",
            "...oODDMDDoo....",
            "...oODDMDo......",
            "...oOODDOo......",
            "....ooooo.......",
            "................",
        ],
        {
            "o": "#29100c",  # deep soot-crimson outline
            "D": "#2e333d",  # dark charcoal rubber grip panel
            "M": "#5d6675",  # steel breech/hammer pivot
            "L": "#ffa03b",  # bright top-lit safety orange
            "O": "#f05018",  # vivid vermilion-orange flare body
            "r": "#9e1f0a",  # deep burnt-orange shadow & bore rim
        },
    ),

    # 22. Nail Gun — horizontal construction-yellow pneumatic nailer with angled silver nail rack
    "nail_gun": (
        [
            "................",
            "................",
            "...ooooooo......",
            "..oMYYYYYGo.....",
            "..oDYYYYYGGoooo.",
            "..oDGGGGGGGDMSo.",
            "..oDggGGggDDSMo.",
            "...oooDGGooSMo..",
            ".....oDMDoSMo...",
            ".....oDMDoSMo...",
            ".....oDMoSMo....",
            "....oYDDoSMo....",
            "....oYGGSMo.....",
            "....oGggDo......",
            ".....oooo.......",
            "................",
        ],
        {
            "o": "#1c1814",  # dark industrial outline
            "D": "#2e343e",  # dark rubberized grip & rear cap
            "M": "#6f7a8a",  # mid industrial steel rack & nose
            "S": "#c7d3e0",  # bright silver nail strip highlight
            "Y": "#ffe24a",  # bright top-lit construction yellow
            "G": "#eba51a",  # rich DeWalt industrial gold-yellow
            "g": "#ad6c0e",  # shaded yellow underside
        },
    ),

    # 23. Harpoon Gun — weathered wood stock, steel rail, huge barbed silver spearhead, tan rope sling
    "harpoon_gun": (
        [
            ".............oo.",
            "...........ooWWo",
            ".........ooWSSWo",
            "..........oWSMWo",
            ".........oSMWSo.",
            "........oSMMoWSo",
            ".......oSMMDo.oo",
            "......oLSMDo....",
            ".....oLLBDoTo...",
            "....oLLBDoTo....",
            "...oLLBDoTo.....",
            "..oLLbDoTo......",
            ".oLLbDoto.......",
            "oLLbDooo........",
            "oBbDo...........",
            ".ooo............",
        ],
        {
            "o": "#1a1816",  # dark nautical outline
            "D": "#3d4452",  # dark steel rail shadow
            "M": "#738091",  # mid steel barrel
            "S": "#b8c7d6",  # bright harpoon steel
            "W": "#eff7ff",  # gleaming razor harpoon tip
            "L": "#c77d48",  # top-lit warm weathered wood stock
            "B": "#8f4e27",  # mid weathered nautical wood
            "b": "#5c2e14",  # shaded nautical wood
            "T": "#dec085",  # light tan braided rope sling
            "t": "#9c7e4b",  # shaded rope sling
        },
    ),

    # 24. Minigun — chunky multi-barrel rotary Vulcan cannon, rear handle, brass-banded ammo drum
    "minigun": (
        [
            "................",
            "...........oo...",
            ".........ooSMo..",
            "........oSMDMDo.",
            ".......oSMDDMDMo",
            "......oSMDMDDMo.",
            "....ooSMDDDDMo..",
            "oo.oSSMDMDMo....",
            "oSoSMDMDDDo.....",
            "oDMMDDDDGGo.....",
            ".oDMDDGGYYGo....",
            ".oDMDGGMMYGo....",
            "..ooDGGMMGgo....",
            "....oGggggo.....",
            ".....ooooo......",
            "................",
        ],
        {
            "o": "#14171f",  # heavy dark gunmetal outline
            "D": "#2d3340",  # deep barrel flute & motor shadow
            "M": "#5c6678",  # mid heavy rotary steel
            "S": "#9aa6b8",  # bright barrel ridge highlight
            "Y": "#ffe26b",  # bright brass ammo drum rim
            "G": "#d4982c",  # rich industrial brass band
            "g": "#8a5a16",  # shaded brass underside
        },
    ),

    # 25. Railgun — sleek blue-titanium sci-fi rifle, top optic, split twin-rail glowing cyan core
    "railgun": (
        [
            "............oo..",
            "...........oSSo.",
            "..........oSCoo.",
            "....oo...oSCWSSo",
            "...oSSo.oSCWMMo.",
            "..oSMMooSCWMo...",
            "...ooSMSCWMo....",
            "...oSSCWMMo.....",
            "..oSMCCMDDo.....",
            ".oSMMDMMDo......",
            "oSMDDDoMDo......",
            "oSMDDMo.oo......",
            "oSMMMo..........",
            "oDMMo...........",
            ".ooo............",
            "................",
        ],
        {
            "o": "#121b29",  # deep futuristic slate-navy outline
            "D": "#38475c",  # dark blue-gray chassis recess
            "M": "#6f839e",  # mid titanium-blue railgun body
            "S": "#bdd0e6",  # bright top-lit sci-fi alloy
            "C": "#3de8ff",  # glowing electric-cyan rail energy
            "W": "#e3ffff",  # blazing white-cyan plasma core
        },
    ),

    # 26. Laser Rifle — crisp pearl-white modular sci-fi carbine, glowing crimson stripe, mag & emitter
    "laser_rifle": (
        [
            "................",
            ".............oo.",
            "............oPRo",
            "..........ooWRRo",
            ".....oo..oWWLMo.",
            "....oDMooWWLRMo.",
            "....oDRDWWLRDo..",
            "....oWWLLWRDo...",
            "...oWWLLMDDo....",
            "..oWWLDDDRRo....",
            ".oWLDoDMoRro....",
            "oWLDDoMDo.oRo...",
            "oWLLDoDDo..oo...",
            "oDDoo..oo.......",
            ".oo.............",
            "................",
        ],
        {
            "o": "#191c24",  # crisp dark slate outline
            "D": "#383f4d",  # dark tactical sci-fi frame & optic
            "M": "#76808f",  # mid shaded alloy
            "L": "#c7d1db",  # shaded pearl-white armor
            "W": "#f2f6fa",  # crisp top-lit pearl-white shell
            "P": "#ff8c94",  # blazing white-pink laser emitter core
            "R": "#f02b38",  # vivid crimson laser stripe, mag & dot
            "r": "#9e1622",  # shaded crimson mag underside
        },
    ),

    # 27. Ray Gun — retro-futuristic cherry-red atomic blaster, silver fins, glowing neon-green rings
    "ray_gun": (
        [
            "................",
            ".............oo.",
            ".........oo.oPRo",
            "........oGYooRro",
            "......ooSMGoGo..",
            ".....oPRSMGGo...",
            "...ooPRRSMGYo...",
            "..oPGGPRRMoGo...",
            "..oPYGRRro.o....",
            "..oRGPRro.......",
            "...ooRRrDo......",
            "....oRRrDo......",
            "....oRRro.......",
            "....oRRro.......",
            "....oRro........",
            ".....oo.........",
        ],
        {
            "o": "#241118",  # deep retro burgundy outline
            "D": "#3e3c47",  # dark retro grip shadow
            "M": "#7d8899",  # shaded chrome cooling fins
            "S": "#d4e0ed",  # gleaming retro chrome fins
            "P": "#ff7a7a",  # glossy cherry-red specular
            "R": "#e02430",  # vibrant retro cherry-red enamel
            "r": "#911520",  # shaded crimson underside
            "Y": "#dbff94",  # glowing bright atomic core
            "G": "#57f244",  # vivid neon radioactive lime-green
        },
    ),
}


# Minimal 3x5 pixel font for contact sheet labels (uppercase A-Z, 0-9, _, -)
FONT_3X5: dict[str, tuple[str, ...]] = {
    "A": (".#.", "#.#", "###", "#.#", "#.#"),
    "B": ("##.", "#.#", "##.", "#.#", "##."),
    "C": (".##", "#..", "#..", "#..", ".##"),
    "D": ("##.", "#.#", "#.#", "#.#", "##."),
    "E": ("###", "#..", "##.", "#..", "###"),
    "F": ("###", "#..", "##.", "#..", "#.."),
    "G": (".##", "#..", "#.#", "#.#", ".##"),
    "H": ("#.#", "#.#", "###", "#.#", "#.#"),
    "I": ("###", ".#.", ".#.", ".#.", "###"),
    "J": ("..#", "..#", "..#", "#.#", ".#."),
    "K": ("#.#", "#.#", "##.", "#.#", "#.#"),
    "L": ("#..", "#..", "#..", "#..", "###"),
    "M": ("#.#", "###", "###", "#.#", "#.#"),
    "N": ("###", "#.#", "#.#", "#.#", "#.#"),
    "O": (".#.", "#.#", "#.#", "#.#", ".#."),
    "P": ("##.", "#.#", "##.", "#..", "#.."),
    "Q": (".#.", "#.#", "#.#", ".##", "..#"),
    "R": ("##.", "#.#", "##.", "#.#", "#.#"),
    "S": (".##", "#..", ".#.", "..#", "##."),
    "T": ("###", ".#.", ".#.", ".#.", ".#."),
    "U": ("#.#", "#.#", "#.#", "#.#", "###"),
    "V": ("#.#", "#.#", "#.#", "#.#", ".#."),
    "W": ("#.#", "#.#", "###", "###", "#.#"),
    "X": ("#.#", "#.#", ".#.", "#.#", "#.#"),
    "Y": ("#.#", "#.#", ".#.", ".#.", ".#."),
    "Z": ("###", "..#", ".#.", "#..", "###"),
    "0": ("###", "#.#", "#.#", "#.#", "###"),
    "1": (".#.", "##.", ".#.", ".#.", "###"),
    "2": ("##.", "..#", ".#.", "#..", "###"),
    "3": ("##.", "..#", ".#.", "..#", "##."),
    "4": ("#.#", "#.#", "###", "..#", "..#"),
    "5": ("###", "#..", "##.", "..#", "##."),
    "6": (".##", "#..", "###", "#.#", "###"),
    "7": ("###", "..#", ".#.", ".#.", ".#."),
    "8": ("###", "#.#", "###", "#.#", "###"),
    "9": ("###", "#.#", "###", "..#", "##."),
    "_": ("...", "...", "...", "...", "###"),
    "-": ("...", "...", "###", "...", "..."),
    " ": ("...", "...", "...", "...", "..."),
}


def draw_text(
    canvas: list[tuple[int, int, int, int]],
    w: int,
    h: int,
    x: int,
    y: int,
    text: str,
    color: tuple[int, int, int, int],
    scale: int = 2,
) -> None:
    cx = x
    for ch in text.upper():
        glyph = FONT_3X5.get(ch, FONT_3X5[" "])
        for gy, row in enumerate(glyph):
            for gx, bit in enumerate(row):
                if bit == "#":
                    for sy in range(scale):
                        for sx in range(scale):
                            px = cx + gx * scale + sx
                            py = y + gy * scale + sy
                            if 0 <= px < w and 0 <= py < h:
                                canvas[py * w + px] = color
        cx += 4 * scale


def build_contact_sheet(
    rendered: list[tuple[str, list[tuple[int, int, int, int]]]],
    out_path: str,
    scale: int = 10,
    cols: int = 5,
) -> None:
    """Create a crisp 10x upscaled contact sheet with readable labels."""
    rows = (len(rendered) + cols - 1) // cols
    pad_x = 18
    pad_y = 14
    label_h = 22
    cell = 16 * scale
    w = cols * cell + (cols + 1) * pad_x
    h = rows * (cell + label_h) + (rows + 1) * pad_y
    bg_a = (44, 48, 60, 255)
    bg_b = (54, 59, 74, 255)
    border = (22, 25, 33, 255)
    frame = (78, 85, 105, 255)
    text_col = (232, 238, 248, 255)
    canvas = [border] * (w * h)

    for idx, (name, pixels) in enumerate(rendered):
        col = idx % cols
        row = idx // cols
        ox = pad_x + col * (cell + pad_x)
        oy = pad_y + row * (cell + label_h + pad_y)
        # Subtle 1px frame around each 16x16 slot
        for fx in range(ox - 1, ox + cell + 1):
            if 0 <= fx < w:
                if 0 <= oy - 1 < h:
                    canvas[(oy - 1) * w + fx] = frame
                if 0 <= oy + cell < h:
                    canvas[(oy + cell) * w + fx] = frame
        for fy in range(oy - 1, oy + cell + 1):
            if 0 <= fy < h:
                if 0 <= ox - 1 < w:
                    canvas[fy * w + (ox - 1)] = frame
                if 0 <= ox + cell < w:
                    canvas[fy * w + (ox + cell)] = frame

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

        # Centered pixel label below the cell
        label = name.upper()
        text_w = len(label) * 8 - 2
        tx = ox + max(0, (cell - text_w) // 2)
        ty = oy + cell + 6
        draw_text(canvas, w, h, tx, ty, label, text_col, scale=2)

    write_png(out_path, w, h, canvas)


def write_json_clean(path: str, data: dict) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def write_gui_model(item_id: str) -> str:
    path = os.path.join(MODEL_DIR, f"{item_id}_gui.json")
    data = {
        "parent": "minecraft:item/generated",
        "textures": {
            "layer0": f"tomyen:item/{item_id}_gui",
        },
    }
    write_json_clean(path, data)
    return path


def wrap_item_definition(item_id: str) -> tuple[str, bool]:
    """Idempotently wrap items/<id>.json top-level 'model' with display_context select.
    Preserves ALL sibling keys and preserves the ENTIRE original model object in 'fallback'.
    """
    path = os.path.join(ITEMS_DIR, f"{item_id}.json")
    with open(path, "r", encoding="utf-8") as f:
        data = json.load(f)

    if "model" not in data or not isinstance(data["model"], dict):
        raise ValueError(f"{path}: missing top-level 'model' object")

    gui_model_ref = f"tomyen:item/{item_id}_gui"
    model = data["model"]

    # Idempotency check: already wrapped for this item?
    if (
        model.get("type") == "minecraft:select"
        and model.get("property") == "minecraft:display_context"
        and isinstance(model.get("cases"), list)
        and any(
            isinstance(c, dict)
            and isinstance(c.get("model"), dict)
            and c["model"].get("model") == gui_model_ref
            for c in model["cases"]
        )
        and "fallback" in model
    ):
        # Ensure clean UTF-8 no-BOM formatting without double-wrapping
        write_json_clean(path, data)
        return path, False

    wrapped_model = {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [
            {
                "when": ["gui", "ground", "fixed"],
                "model": {
                    "type": "minecraft:model",
                    "model": gui_model_ref,
                },
            }
        ],
        "fallback": model,
    }
    # Preserve exact top-level sibling keys (e.g. hand_animation_on_swap, oversized_in_gui)
    new_data = dict(data)
    new_data["model"] = wrapped_model
    write_json_clean(path, new_data)
    return path, True


def verify_outputs() -> list[str]:
    """Verify all 27 PNGs (16x16) and all 54 JSONs (clean UTF-8, no BOM, valid structure)."""
    errors: list[str] = []
    for item_id in ITEM_IDS:
        # 1. PNG check
        png_path = os.path.join(TEX_DIR, f"{item_id}_gui.png")
        if not os.path.isfile(png_path):
            errors.append(f"Missing PNG: {png_path}")
        else:
            with open(png_path, "rb") as f:
                hdr = f.read(24)
            if hdr[:8] != b"\x89PNG\r\n\x1a\n" or hdr[12:16] != b"IHDR":
                errors.append(f"Invalid PNG header: {png_path}")
            else:
                w, h = struct.unpack(">II", hdr[16:24])
                if (w, h) != (16, 16):
                    errors.append(f"PNG {png_path} dimensions {w}x{h} != 16x16")

        # 2. GUI model JSON check
        model_path = os.path.join(MODEL_DIR, f"{item_id}_gui.json")
        if not os.path.isfile(model_path):
            errors.append(f"Missing model JSON: {model_path}")
        else:
            raw = open(model_path, "rb").read()
            if raw.startswith(b"\xef\xbb\xbf"):
                errors.append(f"UTF-8 BOM in {model_path}")
            try:
                obj = json.loads(raw.decode("utf-8"))
                if obj.get("parent") != "minecraft:item/generated":
                    errors.append(f"Bad parent in {model_path}")
                if obj.get("textures", {}).get("layer0") != f"tomyen:item/{item_id}_gui":
                    errors.append(f"Bad layer0 in {model_path}")
            except Exception as exc:
                errors.append(f"Invalid JSON in {model_path}: {exc}")

        # 3. Item definition JSON check
        item_path = os.path.join(ITEMS_DIR, f"{item_id}.json")
        if not os.path.isfile(item_path):
            errors.append(f"Missing item JSON: {item_path}")
        else:
            raw = open(item_path, "rb").read()
            if raw.startswith(b"\xef\xbb\xbf"):
                errors.append(f"UTF-8 BOM in {item_path}")
            try:
                obj = json.loads(raw.decode("utf-8"))
                m = obj.get("model", {})
                if m.get("type") != "minecraft:select" or m.get("property") != "minecraft:display_context":
                    errors.append(f"Not wrapped properly: {item_path}")
                fb = m.get("fallback", {})
                if not isinstance(fb, dict) or not fb:
                    errors.append(f"Missing/empty fallback in {item_path}")
                # Verify no accidental double-wrap
                if fb.get("type") == "minecraft:select" and fb.get("property") == "minecraft:display_context":
                    errors.append(f"Double-wrapped fallback in {item_path}")
            except Exception as exc:
                errors.append(f"Invalid JSON in {item_path}: {exc}")

    return errors


def main() -> int:
    contact_path = None
    if "--contact-sheet" in sys.argv:
        idx = sys.argv.index("--contact-sheet")
        contact_path = sys.argv[idx + 1]

    assert list(SPRITES.keys()) == ITEM_IDS, "SPRITES keys must match exact 27 ITEM_IDS order"

    rendered: list[tuple[str, list[tuple[int, int, int, int]]]] = []
    all_issues: list[str] = []
    wrapped_count = 0
    already_wrapped_count = 0

    for item_id in ITEM_IDS:
        grid, palette = SPRITES[item_id]
        pixels = render_grid(grid, palette)
        issues = audit_sprite(item_id, pixels)
        all_issues.extend(issues)

        tex_path = os.path.join(TEX_DIR, f"{item_id}_gui.png")
        write_png(tex_path, 16, 16, pixels)
        write_gui_model(item_id)
        _, newly_wrapped = wrap_item_definition(item_id)
        if newly_wrapped:
            wrapped_count += 1
        else:
            already_wrapped_count += 1

        rendered.append((item_id, pixels))
        opaque = sum(1 for p in pixels if p[3] > 0)
        print(f"Baked {item_id:15s} -> {item_id}_gui.png ({opaque:3d}/256 opaque px)")

    if contact_path:
        build_contact_sheet(rendered, contact_path, scale=10, cols=5)
        print(f"Wrote contact sheet: {contact_path}")

    verify_errors = verify_outputs()
    all_issues.extend(verify_errors)

    if all_issues:
        print("AUDIT / VERIFICATION ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print(
        f"SUCCESS: All {len(rendered)} firearm GUI sprites, {len(rendered)} GUI models, "
        f"and {len(rendered)} item wrappers ({wrapped_count} newly wrapped, "
        f"{already_wrapped_count} already wrapped) passed audit cleanly "
        "(0 holes, 0 magenta, 0 BOMs, 54 valid JSONs)."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
