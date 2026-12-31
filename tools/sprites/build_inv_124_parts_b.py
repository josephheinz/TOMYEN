#!/usr/bin/env python3
"""Generate 19 crisp 16x16 Mojang Jappa-style GUI inventory sprites, item models,
and display_context select wrappers for TOMYEN Heavy Gun Parts, Sci-Fi Parts &
PG-7 Rockets (Sheet 4 / inv-124-parts-b).

Pure Python 3 (standard library only: struct + zlib + json) so it runs
deterministically in any environment without external packages.

Usage:
    python tools/sprites/build_inv_124_parts_b.py [--contact-sheet PATH]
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
    "remington_870_receiver",
    "remington_870_barrel",
    "spas12_receiver",
    "spas12_barrel",
    "m249_receiver",
    "m249_barrel",
    "minigun_housing",
    "minigun_barrel_cluster",
    "minigun_feed_motor",
    "railgun_rails",
    "laser_rifle_housing",
    "laser_emitter",
    "flamethrower_tanks",
    "rpg7_launch_tube",
    "rpg7_trigger_group",
    "pg7_rocket",
    "pg7_napalm_rocket",
    "pg7_homing_rocket",
    "homing_guidance_module",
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
# 19 Sprite Definitions (16x16 Jappa-style: top-left light, hue-shifted outlines)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # --------------------------------------------------------------------------
    # 1. Remington 870 Receiver
    # Classic flared walnut buttstock + rubber buttpad at bottom-left flowing
    # into a rounded blued-steel receiver with dark ejection port & trigger guard.
    # --------------------------------------------------------------------------
    "remington_870_receiver": (
        [
            "................",
            "................",
            "...........ooo..",
            ".........ooSLLo.",
            "........oSLLBBBo",
            ".......oSLKKBBBo",
            "......oSLBBDDBo.",
            ".....oHWWBDDBo..",
            "....oHWWwBKBo...",
            "...oHWWwwBoo....",
            "..oHWWwwwo......",
            ".oPHWwwwo.......",
            "oPPWwwwo........",
            "oPPwwwo.........",
            ".oPPoo..........",
            "..oo............",
        ],
        {
            "o": "#1a171c",  # deep charcoal-mahogany outline
            "K": "#222936",  # recessed ejection port & trigger guard
            "D": "#384559",  # dark blued-steel shadow
            "B": "#526682",  # mid blued-steel receiver
            "L": "#7f96b5",  # lit upper steel bevel
            "S": "#bcd0e8",  # bright steel top specular
            "P": "#2d2629",  # dark rubber buttpad
            "w": "#613319",  # shaded walnut stock
            "W": "#9e572b",  # mid warm walnut wood
            "H": "#d18249",  # top-lit walnut highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 2. Remington 870 Barrel
    # Diagonal long blued-steel shotgun barrel + lower magazine tube with clear
    # twin-tube seam and ribbed walnut pump forend wrapped around center-lower.
    # --------------------------------------------------------------------------
    "remington_870_barrel": (
        [
            "................",
            ".............oo.",
            "............oSLo",
            "...........oSLDo",
            "..........oSLDo.",
            ".........oSLBo..",
            "........oSLBo...",
            ".......oSLDHo...",
            "......oSLDHWwo..",
            ".....oSLDHwWwo..",
            "....oSLDHWwwwo..",
            "...oSLDHwWwo....",
            "..oSLDHWwo......",
            ".oSLDBwwo.......",
            ".oDDBooo........",
            "..ooo...........",
        ],
        {
            "o": "#181820",  # dark gunmetal-slate outline
            "D": "#303b4d",  # deep twin-tube groove & underside
            "B": "#526580",  # mid blued steel barrel & mag tube
            "L": "#849ab8",  # lit steel barrel ridge
            "S": "#c7daf0",  # bright steel specular edge
            "w": "#633216",  # dark ribbed forend grooves
            "W": "#a65b2b",  # mid warm walnut pump forend
            "H": "#d6894b",  # lit wood rib highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 3. SPAS-12 Receiver
    # Iconic tactical SPAS-12 top-folding perforated metal stock angled cleanly
    # over a dark parkerized shotgun receiver with stubby muzzle collar and
    # chunky angled pistol grip + recessed trigger guard below.
    # --------------------------------------------------------------------------
    "spas12_receiver": (
        [
            "................",
            ".........oooo...",
            ".......ooSLLMo..",
            "......oSLKMLKMo.",
            ".....oSLKMMooo..",
            "....oSLMooo.....",
            "...oSLMoSLLMMoo.",
            "..oSLMMMSMLMMBDo",
            "..oDMMMDDMMBBDo.",
            "..oDDDDDDKBDDoo.",
            "...oDMDDKKooo...",
            "...oDMDo.oo.....",
            "...oDDDo........",
            "...oDDDo........",
            "....ooo.........",
            "................",
        ],
        {
            "o": "#15171e",  # deep tactical matte outline
            "K": "#222630",  # folding stock vent holes & trigger recess
            "D": "#373c47",  # dark charcoal polymer grip & underside
            "B": "#4d5563",  # mid receiver lower bevel
            "M": "#6b7587",  # mid parkerized steel
            "L": "#96a2b5",  # lit upper folding stock & bevel
            "S": "#cfd9e8",  # top-left metallic edge specular
        },
    ),

    # --------------------------------------------------------------------------
    # 4. SPAS-12 Barrel
    # Chunky diagonal tactical barrel assembly: boxy perforated steel heatshield
    # along top with crisp cooling holes, ribbed dark charcoal polymer pump
    # forend underneath, iron front sight & squared twin-tube muzzle at top-right.
    # --------------------------------------------------------------------------
    "spas12_barrel": (
        [
            "................",
            "............oo..",
            "...........oSLo.",
            "..........ooSMMo",
            "........ooSLMMLo",
            ".......oSLKLMDBo",
            "......oSLMLKDBo.",
            ".....oSLKLMDDDo.",
            "....oSLMLKDBDo..",
            "...oSLKLMDDDo...",
            "..oSLMLKDBDo....",
            ".oSMMLMDDDo.....",
            ".oDMMMDBDo......",
            "..oDDDDDo.......",
            "...ooooo........",
            "................",
        ],
        {
            "o": "#15171e",  # deep charcoal outline
            "K": "#20242e",  # perforated heatshield cooling holes
            "D": "#343945",  # dark ribbed polymer forend grooves
            "B": "#4d5466",  # lit polymer ribs & lower barrel
            "M": "#6e788a",  # mid tactical steel
            "L": "#99a6ba",  # lit perforated shroud steel
            "S": "#cfdbe8",  # top-left specular steel highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 5. M249 Receiver
    # Angled boxy LMG receiver sloping up-right: chunky top feed tray cover with
    # rear sight at left, ribbed steel side body & front trunnion at top-right,
    # and sturdy dark polymer pistol grip + trigger guard offset underneath.
    # --------------------------------------------------------------------------
    "m249_receiver": (
        [
            "................",
            "................",
            ".........oooo...",
            "...ooo.ooSLLMo..",
            "..oSLLoSLLMMLLo.",
            "..oSLMMSLMKMLMDo",
            "..oSLLMMKMMMLMDo",
            "..oDMLMMMMDMMDo.",
            "...oDDDDKKDMMo..",
            "....oDMDDKooo...",
            "....oDMDo.......",
            "....oDMDo.......",
            "....oDDDo.......",
            "....oDDDo.......",
            ".....ooo........",
            "................",
        ],
        {
            "o": "#151821",  # deep tactical slate outline
            "K": "#232836",  # feed-cover grooves & trigger recess
            "D": "#3a4152",  # dark receiver shadow & polymer grip
            "M": "#657085",  # mid brushed steel receiver
            "L": "#93a0b5",  # lit upper feed-tray armor plate
            "S": "#ccd8eb",  # crisp top-left metallic highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 6. M249 Barrel
    # Diagonal heavy LMG quick-change barrel: sturdy folding carry handle at
    # top-left, crisp rectangular ventilated handguard & gas tube in center-left,
    # front iron sight post & fluted flash hider pointing cleanly up-right.
    # --------------------------------------------------------------------------
    "m249_barrel": (
        [
            "................",
            ".............oo.",
            "...oooo.....oSMo",
            "..oSLLMo..ooSMDo",
            "..oDoMMMooSLMDo.",
            "....oSMMMSLMDoo.",
            "...oSLKMMMBDo...",
            "..oSLMLKMBDo....",
            ".oSLKMLMBDo.....",
            ".oSMMLMDFo......",
            ".oDMMDMDo.......",
            "..oDDMDDo.......",
            "...oDDDo........",
            "....ooo.........",
            "................",
            "................",
        ],
        {
            "o": "#161921",  # dark forged gunmetal outline
            "K": "#232833",  # ventilated cooling slots
            "D": "#3a414f",  # dark gas block & shaded barrel
            "B": "#525b6e",  # lower gas cylinder steel
            "M": "#6f7a8f",  # mid LMG barrel steel
            "L": "#98a5ba",  # lit barrel shroud bevel
            "S": "#cdd9eb",  # bright steel top highlight
            "F": "#464d5e",  # bipod lug / lower mount shadow
        },
    ),

    # --------------------------------------------------------------------------
    # 7. Minigun Housing
    # Heavy industrial cylindrical rotary drum angled diagonally: circular bolted
    # steel rear endcap at bottom-left, thick machined spindle shaft at top-right,
    # and sturdy rounded steel chainsaw carry-handle loop arched on top.
    # --------------------------------------------------------------------------
    "minigun_housing": (
        [
            "................",
            "......oooo......",
            ".....oSLLLo.....",
            ".....oSKKMo.....",
            ".....oSMKMo.ooo.",
            "....ooSLLMooSLLo",
            "...oSLLMLMLMMMDo",
            "..oSLMMLMLMMMDDo",
            ".oSLLMMLMMDoooo.",
            ".oSMKKLMMDDo....",
            ".oSMMMLMDDo.....",
            ".oDMMMLMDo......",
            "..oDDDDDo.......",
            "...ooooo........",
            "................",
            "................",
        ],
        {
            "o": "#171a21",  # deep heavy iron outline
            "K": "#262b36",  # recessed handle core & endcap bolts
            "D": "#3f4654",  # dark drum shadow underside
            "M": "#6c7687",  # mid machined rotary drum steel
            "L": "#98a4b8",  # lit cylinder bevel & top handle
            "S": "#cfdbe8",  # bright polished metallic specular
        },
    ),

    # --------------------------------------------------------------------------
    # 8. Minigun Barrel Cluster
    # Iconic 6-barrel diagonal Gatling cluster: round steel muzzle disc with
    # crisp circular bore ring at bottom-left, parallel fluted barrels extending
    # up-right bound by TWO bold high-contrast steel clamp bands.
    # --------------------------------------------------------------------------
    "minigun_barrel_cluster": (
        [
            "................",
            "...........ooo..",
            "..........oSLMo.",
            ".........oSLMMDo",
            "........oSMMLMDo",
            ".......oSLLMDDDo",
            "......oSMMLMMDo.",
            ".....oSMMLMMDo..",
            "....oSLLMDDDo...",
            "...oSMMLMMDo....",
            "..oSLLMLMDo.....",
            ".oSLKMLKMDDo....",
            ".oSMKDKMDDo.....",
            ".oDLKMKMDDo.....",
            "..oDDDDDDo......",
            "...oooooo.......",
        ],
        {
            "o": "#151820",  # dark iron outline
            "K": "#1f232e",  # deep barrel muzzle bores
            "D": "#3b4252",  # shaded lower barrels & clamp shadow
            "M": "#677387",  # mid gunmetal rotary barrels
            "L": "#99a7bd",  # bright clamp bands & lit flutes
            "S": "#d4e0f0",  # top-left steel specular highlights
        },
    ),

    # --------------------------------------------------------------------------
    # 9. Minigun Feed Motor
    # Compact industrial drive motor with beveled square brass faceplate at left,
    # dark steel cylindrical housing & spindle at top-right, and a crisp curved
    # belt of golden brass ammo rounds separated by dark links at bottom-right.
    # --------------------------------------------------------------------------
    "minigun_feed_motor": (
        [
            "................",
            ".........oo.....",
            "........oGGo.oo.",
            "......ooGMLMoSMo",
            "....ooGGMLMMMDDo",
            "...oYGgGMLMMDo..",
            "..oYGGgGMLMDo...",
            "..oGGKGGMLMKKoo.",
            "..oGGgGGDDMGYGgo",
            "..oGggGGooDKGYGo",
            "...oGGGgo..oKKYo",
            "....oooo...oGGYo",
            "............oKKo",
            "............oGYo",
            ".............oo.",
            "................",
        ],
        {
            "o": "#1c1816",  # deep oil-bronze outline
            "K": "#2a2b36",  # dark ammo belt links & faceplate hub
            "D": "#424854",  # dark steel motor housing shadow
            "M": "#6c7585",  # mid steel motor cylinder
            "L": "#9aa6b8",  # lit steel cylinder top
            "S": "#cfdbe8",  # bright drive shaft tip
            "g": "#8c5c1c",  # shaded antique brass
            "G": "#d9a038",  # rich industrial brass faceplate & casings
            "Y": "#ffe27a",  # gleaming gold highlight on brass/ammo
        },
    ),

    # --------------------------------------------------------------------------
    # 10. Railgun Rails
    # Twin equal-length sleek diagonal futuristic titanium-silver electromagnetic
    # rails with a blazing electric-cyan & white-hot plasma channel glowing
    # symmetrically down the entire center gap between the two rails.
    # --------------------------------------------------------------------------
    "railgun_rails": (
        [
            "................",
            "..........oo....",
            ".........oSLo...",
            "........oSLWTo..",
            ".......oSLWCSLo.",
            "......oSLWCSLMo.",
            ".....oSLWCSLMo..",
            "....oSLWCSLMo...",
            "...oSLWCSLMo....",
            "..oSLWCSLMo.....",
            ".oSLWCSLMo......",
            ".oLWCSLMo.......",
            "..oTSLMo........",
            "...oLMo.........",
            "....oo..........",
            "................",
        ],
        {
            "o": "#141d2b",  # deep cool-navy titanium outline
            "D": "#4a596e",  # shaded lower titanium rail bevel
            "M": "#7b8fa8",  # mid futuristic alloy rail
            "L": "#b5c8de",  # bright silver-titanium rail surface
            "S": "#eef6ff",  # razor metallic rail highlight
            "T": "#1a9ec4",  # electric cyan aura edge
            "C": "#5ce8ff",  # bright glowing plasma cyan
            "W": "#e8ffff",  # blazing white-hot plasma core
        },
    ),

    # --------------------------------------------------------------------------
    # 11. Laser Rifle Housing
    # Distinct futuristic white/light-grey sci-fi rifle chassis angled up-right:
    # sculpted thumbhole stock at bottom-left, clear downward pistol grip &
    # trigger guard below center, glowing crimson-red energy strip along the
    # beveled white upper receiver, and ventilated white-and-grey forend.
    # --------------------------------------------------------------------------
    "laser_rifle_housing": (
        [
            "................",
            "..........ooo...",
            ".........oWWLo..",
            "........oWLRLMo.",
            ".......oWLPRLMo.",
            "......oWLRRMMDo.",
            ".....oWLRLMDMDo.",
            "....oWWMLMMDDo..",
            "...oWLMDKMMoo...",
            "..oWLMDDKMDoo...",
            ".oWLKDDDDKDo....",
            ".oWLKDooDDo.....",
            ".oLLLDooDDo.....",
            "..oLLo..oo......",
            "...oo...........",
            "................",
        ],
        {
            "o": "#181c24",  # crisp dark slate sci-fi outline
            "K": "#262b36",  # deep stock cutout & trigger recess
            "D": "#495263",  # dark polymer grip & lower vents
            "M": "#8a96a8",  # shaded white-alloy panel
            "L": "#c9d4e3",  # mid crisp sci-fi white chassis
            "W": "#f4f8fc",  # bright top-lit ceramic white highlight
            "R": "#e62e3d",  # glowing laser-red energy strip
            "P": "#ff9e9e",  # hot coral-white energy core (0 magenta!)
        },
    ),

    # --------------------------------------------------------------------------
    # 12. Laser Emitter
    # Diagonal futuristic crystal focusing chamber: symmetrical gleaming gold
    # end-caps (bottom-left cap showing deep blue circular lens), clear glowing
    # cyan glass cylinder housing a faceted ruby-red focusing crystal core.
    # --------------------------------------------------------------------------
    "laser_emitter": (
        [
            "................",
            "..........ooo...",
            ".........oYGGo..",
            "........oYGGgGo.",
            ".......oWCGggGo.",
            "......oWCCRgGo..",
            ".....oWCRHRCBo..",
            "....oWCRHRCCBo..",
            "...oWCCrRCCBo...",
            "..oYGCCCGCBo....",
            ".oYGgCCCGgo.....",
            ".oYGGgGGgo......",
            ".oGTDGgGo.......",
            "..oGGggo........",
            "...oooo.........",
            "................",
        ],
        {
            "o": "#1c181d",  # deep bronze-slate outline
            "g": "#8a5a1b",  # shaded brass collar
            "G": "#dea43a",  # gleaming gold/brass end-caps
            "Y": "#ffeb85",  # bright gold highlight
            "D": "#1e4b6b",  # deep lens interior blue
            "T": "#2f85a8",  # glass lens tint
            "B": "#4ea8c9",  # shaded glass cylinder lower wall
            "C": "#8ee6f7",  # clear glowing cyan glass body
            "W": "#e8fdff",  # crisp white glass specular streak
            "r": "#9e1c2b",  # shaded ruby crystal facet
            "R": "#e63244",  # vivid glowing ruby core
            "H": "#ff9c94",  # bright crystal highlight (0 magenta!)
        },
    ),

    # --------------------------------------------------------------------------
    # 13. Flamethrower Tanks
    # Upright twin side-by-side pressurized crimson fuel tanks with dark steel
    # dome caps & horizontal retaining straps, brass top manifold with red valve
    # wheel (left) & white pressure gauge with dark needle (right), plus curved
    # dark fuel hose along the right side.
    # --------------------------------------------------------------------------
    "flamethrower_tanks": (
        [
            "................",
            "...ooo...ooo....",
            "..oRGRo.oWDWo...",
            "...oGGGoGWWGoo..",
            "...oMMLoMMLoDDo.",
            "..oHLRRoHLRRoDo.",
            "..oHLRRoHLRRoDo.",
            "..oHRRroHRRroDo.",
            "..oHRRroHRRroDo.",
            "..oHRRroHRRroDo.",
            "..oDMDDooDMDoDo.",
            "..oHRRroHRRroDo.",
            "..oHRRroHRRroo..",
            "..oMMMDooMMMDo..",
            "...ooo....ooo...",
            "................",
        ],
        {
            "o": "#1c1416",  # warm soot-iron outline
            "D": "#3a404d",  # dark iron hose, gauge needle & straps
            "M": "#768191",  # mid steel end-caps & collars
            "L": "#ff7a59",  # bright lit red-orange tank highlight
            "H": "#ff553b",  # glossy left specular strip on red tank
            "R": "#cf2923",  # rich pressurized crimson fuel tank
            "r": "#8c1718",  # deep shadowed tank right side
            "G": "#e3ab3b",  # brass manifold & gauge bezel
            "W": "#f2f5f7",  # white pressure gauge dial face
        },
    ),

    # --------------------------------------------------------------------------
    # 14. RPG-7 Launch Tube
    # Iconic diagonal RPG-7 launcher tube: distinctly FLARED conical grey steel
    # venturi exhaust bell at bottom-left, warm chestnut wooden heatshield wrap
    # in middle, olive-drab steel tube with front sight & muzzle ring at top-right,
    # and compact underside grip/mount lugs.
    # --------------------------------------------------------------------------
    "rpg7_launch_tube": (
        [
            "................",
            "............ooo.",
            "...........oSLGo",
            "..........ooGLDo",
            ".........oGGLDo.",
            "........oGGLDo..",
            ".......oHWGDo...",
            "......oHWWGGo...",
            ".....oHWWwoDo...",
            "....oHWwwGo.oo..",
            "...oSMwwoDo.....",
            ".ooSMMDo.oo.....",
            "oSSMMDo.........",
            "oSMMDo..........",
            "oDDDDo..........",
            ".oooo...........",
        ],
        {
            "o": "#181a18",  # deep military charcoal outline
            "D": "#363c3a",  # dark iron underside & grip lugs
            "M": "#697378",  # mid gunmetal flared venturi cone
            "S": "#aebcc4",  # bright steel venturi rim highlight
            "G": "#4f6340",  # olive-drab launch tube steel
            "L": "#7b9166",  # lit olive-drab tube highlight
            "w": "#693b1e",  # shaded wooden heatshield
            "W": "#9e5c31",  # mid warm wood heatshield wrap
            "H": "#cf864e",  # top-lit wood specular edge
        },
    ),

    # --------------------------------------------------------------------------
    # 15. RPG-7 Trigger Group
    # Compact dark gunmetal RPG-7 firing grip assembly: clean diagonal clamp
    # receiver cylinder across upper middle with small top sight/hammer lug,
    # front pistol grip + trigger guard angled down-left, rear angled brace grip.
    # --------------------------------------------------------------------------
    "rpg7_trigger_group": (
        [
            "................",
            ".........oo.....",
            "........oSLo....",
            ".........oMMo...",
            ".......ooSLMMo..",
            "......oSLMMMDo..",
            "....ooSLMMMDo...",
            "...oSLMMMDMMo...",
            "..oSLMMDKDMMDo..",
            "..oDMMDKDoDMDo..",
            "...oDMDDo..oDDo.",
            "....oDMDoo..oDDo",
            ".....oDMDo...oo.",
            "......oDDo......",
            ".......oo.......",
            "................",
        ],
        {
            "o": "#16181f",  # deep matte-black outline
            "K": "#242833",  # recessed trigger guard interior
            "D": "#3a404d",  # dark gunmetal grip & shadow
            "M": "#667082",  # mid stamped steel assembly
            "L": "#919eb3",  # lit upper cylinder bevel
            "S": "#c7d3e3",  # bright steel top highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 16. PG-7 Rocket
    # Iconic military olive-drab PG-7V HEAT warhead rocket angled diagonally:
    # gleaming copper/brass fuse tip at top-right, noticeably BULBOUS tapered
    # olive warhead cone, slender booster neck, and flared olive tail fins.
    # --------------------------------------------------------------------------
    "pg7_rocket": (
        [
            "................",
            "............ooo.",
            "...........oCYCo",
            ".........ooLCcCo",
            ".......ooHLLGCo.",
            "......oHHLLGOo..",
            "......oHLLGOOo..",
            "......oLLGOOo...",
            ".....ooLGOoo....",
            "....oHLGOo......",
            "..ooLGOo........",
            ".oHLOOo.........",
            ".oLOOOo.........",
            "oHLOoOOo........",
            ".oo..oOo........",
            "......oo........",
        ],
        {
            "o": "#161c14",  # deep military olive-charcoal outline
            "O": "#3a4a2c",  # dark shadowed olive drab
            "G": "#586e3e",  # mid military olive warhead
            "L": "#839c5b",  # lit olive-green upper cone
            "H": "#b4c981",  # top-left matte highlight
            "c": "#8f5424",  # shaded copper fuse collar
            "C": "#cf863a",  # warm copper/brass fuse cone
            "Y": "#ffdb78",  # bright specular brass tip
        },
    ),

    # --------------------------------------------------------------------------
    # 17. PG-7 Napalm Rocket
    # Fiery red-orange incendiary PG-7 rocket angled diagonally: dark steel
    # fuse tip at top-right, bulbous glowing orange-crimson warhead with bold
    # black & yellow hazard zigzag band around its belly, slender neck & tail fins.
    # --------------------------------------------------------------------------
    "pg7_napalm_rocket": (
        [
            "................",
            "............ooo.",
            "...........oSDDo",
            ".........ooFFRDo",
            ".......ooHFFRRo.",
            "......oHFYKYRRo.",
            "......oFKYKFRRo.",
            "......oFRKFRro..",
            ".....ooFRrRoo...",
            "....oHFRrRo.....",
            "..ooFRrRo.......",
            ".oHFRrRo........",
            ".oFRrRRo........",
            "oHFRoRro........",
            ".oo..oro........",
            "......oo........",
        ],
        {
            "o": "#211110",  # deep scorched soot outline
            "D": "#3a3f4a",  # dark steel fuse cap
            "S": "#9eaab8",  # lit fuse cap glint
            "K": "#241d1c",  # black hazard stripe
            "Y": "#ffd94a",  # bright yellow hazard chevron
            "r": "#871b16",  # deep crimson underside shadow
            "R": "#cf2d1d",  # rich incendiary red-orange
            "F": "#f5671f",  # bright napalm orange body
            "H": "#ffaa42",  # top-left fiery highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 18. PG-7 Homing Rocket
    # Sleek hi-tech white/silver guided smart-rocket angled diagonally: glowing
    # electric-cyan seeker dome at top-right, bright ceramic-white aerodynamic
    # warhead with twin symmetrical canard fins, slender silver shaft & tail fins.
    # --------------------------------------------------------------------------
    "pg7_homing_rocket": (
        [
            "................",
            "...........oooo.",
            "..........oWCCCo",
            ".........oWWCCTo",
            ".......ooWWLCTo.",
            ".....ooWWWLLMo..",
            ".....oWLLWLMDo..",
            "......oWWLMDDo..",
            ".....oWLMMDMDo..",
            "....oWLMMo.oDo..",
            "..ooLMDo....oo..",
            ".oWLMDDo........",
            ".oLMMDDo........",
            "oWLMooDo........",
            ".oo..oDo........",
            "......oo........",
        ],
        {
            "o": "#141d29",  # deep cool-navy outline
            "D": "#59687d",  # shaded titanium-grey underside
            "M": "#90a0b5",  # mid aerodynamic silver-white
            "L": "#cdd9e6",  # bright ceramic-white fuselage
            "W": "#f5faff",  # crisp pure white specular highlight
            "T": "#1a8cb8",  # shaded seeker dome blue-teal
            "C": "#5ce8ff",  # glowing electric-cyan seeker glass
        },
    ),

    # --------------------------------------------------------------------------
    # 19. Homing Guidance Module
    # Symmetrical square emerald-green PCB microchip with 4 crisp evenly-spaced
    # gold connector pins on EVERY side, bright lime circuit traces, dark silicon
    # IC processor chip at lower-left, and glowing cyan optical lens at upper-right.
    # --------------------------------------------------------------------------
    "homing_guidance_module": (
        [
            "....o.o.o.o.....",
            "...oYoYoYoYo....",
            "..ooooooooooo...",
            ".ooEEtEEEEEEoo..",
            "oYoEtEEoCCoEEPo.",
            ".ooEttECTWCEEoo.",
            "oYoEtEEoCCoEEPo.",
            ".ooEtEEEEtEEEoo.",
            "oYoEEooEEtEEEPo.",
            ".ooEEoMDotEEEoo.",
            "oYoEEoDDotEEEPo.",
            ".ooEEoooEEtEEoo.",
            "..ooooooooooo...",
            "...oPoPoPoPo....",
            "....o.o.o.o.....",
            "................",
        ],
        {
            "o": "#141f18",  # deep dark-green circuit outline
            "P": "#d99e2e",  # gleaming gold PCB contact pins
            "Y": "#ffe275",  # bright top-lit gold pin highlights
            "G": "#1f5934",  # dark shaded PCB green
            "E": "#32854d",  # rich emerald circuit board green
            "t": "#78e084",  # bright PCB trace lines
            "D": "#2e3540",  # dark silicon IC microprocessor
            "M": "#6f7d8f",  # IC microprocessor bevel highlight
            "T": "#1a8cb8",  # optical seeker lens depth
            "C": "#5ce8ff",  # glowing cyan optical lens
            "W": "#edffff",  # crisp white lens specular glint
        },
    ),
}


def write_json_no_bom(path: str, data: object) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = json.dumps(data, indent=2) + "\n"
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def wire_gui_model_and_item(item_id: str) -> None:
    gui_model_id = f"tomyen:item/{item_id}_gui"

    # 1. Create/update models/item/<id>_gui.json
    model_path = os.path.join(MODEL_DIR, f"{item_id}_gui.json")
    write_json_no_bom(
        model_path,
        {
            "parent": "minecraft:item/generated",
            "textures": {
                "layer0": gui_model_id,
            },
        },
    )

    # 2. Idempotently wrap items/<id>.json root "model" inside minecraft:select
    item_path = os.path.join(ITEMS_DIR, f"{item_id}.json")
    with open(item_path, "r", encoding="utf-8-sig") as f:
        doc = json.load(f)

    orig_model = doc["model"]
    already_wrapped = (
        isinstance(orig_model, dict)
        and orig_model.get("type") == "minecraft:select"
        and orig_model.get("property") == "minecraft:display_context"
        and any(
            isinstance(c, dict)
            and c.get("when") == ["gui", "ground", "fixed"]
            and isinstance(c.get("model"), dict)
            and c["model"].get("model") == gui_model_id
            for c in orig_model.get("cases", [])
        )
    )

    if already_wrapped:
        fallback = orig_model["fallback"]
    else:
        fallback = orig_model

    doc["model"] = {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [
            {
                "when": ["gui", "ground", "fixed"],
                "model": {
                    "type": "minecraft:model",
                    "model": gui_model_id,
                },
            }
        ],
        "fallback": fallback,
    }
    write_json_no_bom(item_path, doc)


def build_contact_sheet(
    rendered: list[tuple[str, list[tuple[int, int, int, int]]]],
    out_path: str,
    scale: int = 12,
    cols: int = 5,
) -> None:
    """Create a crisp 5x4 upscaled contact sheet on a subtle dark slate checkerboard."""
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

    assert list(SPRITES.keys()) == ITEM_IDS, "SPRITES keys must match ITEM_IDS order!"

    rendered: list[tuple[str, list[tuple[int, int, int, int]]]] = []
    all_issues: list[str] = []

    for item_id in ITEM_IDS:
        grid, palette = SPRITES[item_id]
        pixels = render_grid(grid, palette)
        issues = audit_sprite(item_id, pixels)
        all_issues.extend(issues)
        out_file = os.path.join(TEX_DIR, f"{item_id}_gui.png")
        write_png(out_file, 16, 16, pixels)
        wire_gui_model_and_item(item_id)
        rendered.append((item_id, pixels))
        opaque = sum(1 for p in pixels if p[3] > 0)
        print(f"Wrote {item_id}_gui.png ({opaque}/256 opaque px) + wired JSONs")

    if contact_path:
        build_contact_sheet(rendered, contact_path, scale=12, cols=5)
        print(f"Wrote contact sheet: {contact_path}")

    if all_issues:
        print("AUDIT ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print(f"All {len(rendered)} Heavy Parts & Rockets GUI sprites passed audit cleanly (0 holes, 0 magenta).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
