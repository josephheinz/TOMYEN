#!/usr/bin/env python3
"""Generate 25 crisp 16x16 Mojang Jappa-style GUI inventory sprites and wire
their item models & display_context selectors for TOMYEN Drills, Gadgets,
Wearables, Armor Plates & Casino Chips (Batch 5 / Sheet 6).

Pure Python 3 (standard library only: struct + zlib + json) so it runs
deterministically in any environment without external packages.

Usage:
    python tools/sprites/build_inv_124_gadgets.py [--contact-sheet PATH]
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

ITEM_IDS: list[str] = [
    "auto_smelt_drill",
    "iron_drill_bit",
    "steel_drill_bit",
    "carbide_drill_bit",
    "star_drill_bit",
    "soul_vacuum",
    "slide_hammer",
    "orbital_scanner",
    "data_linker",
    "drone_controller",
    "compute_drone",
    "bathtub_boat",
    "deepfake_mask",
    "plate_carrier",
    "armor_plate_level_1",
    "armor_plate_level_2",
    "armor_plate_level_3",
    "edible_iron_boots",
    "casino_chip_1",
    "casino_chip_5",
    "casino_chip_25",
    "casino_chip_100",
    "casino_chip_500",
    "casino_chip_1000",
    "casino_chip_5000",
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


# Shared crisp 14x14 circular poker-chip template (8 evenly spaced radial edge
# stripes + circular octagonal inner ring + top-left lit center medallion).
CHIP_GRID: list[str] = [
    "................",
    "......oooo......",
    "....ooBSSBoo....",
    "...oSBBBBBBSo...",
    "..oSBBrrrrBBSo..",
    "..oBBrLHBBBrBo..",
    ".oBBrHHBBBBdrBo.",
    ".oSBrHBBBBBdBso.",
    ".oSBrBBBBBBdBso.",
    ".oBBrBBBBBddBBo.",
    "..oBBrBBBBdrBo..",
    "..osBBrrrrBBso..",
    "...osBBBBBBso...",
    "....ooBssBoo....",
    "......oooo......",
    "................",
]

# Shared diagonal wide-conical stepped drill-bit silhouette with perpendicular
# helical spiral flutes (sloping down-right across the cone) and narrow shank.
DRILL_BIT_GRID: list[str] = [
    "................",
    ".............oo.",
    "...........ooWSo",
    ".........ooWDDMo",
    ".......ooWSSSMMo",
    "......oWWSDDMMo.",
    "....ooWWSSSMMMo.",
    "...oWWSDDDMMMo..",
    "...oWSSSSMMMDo..",
    "...oSMMDDMMMDo..",
    "...oWSMoMMMDo...",
    "..oWSMo.oMDo....",
    ".oWSMo...oo.....",
    "oWSMo...........",
    "oMMo............",
    ".oo.............",
]


# ==============================================================================
# 25 Sprite Definitions (16x16 Mojang Jappa-style: top-left light, hue-shifted)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # --------------------------------------------------------------------------
    # 1. Auto-Smelt Drill
    # Industrial handheld power drill angled diagonally: glowing molten-orange
    # spiral drill bit, steel chuck, chunky safety-orange motor housing with
    # furnace-hot core vent, and contoured D-handle pistol grip.
    # --------------------------------------------------------------------------
    "auto_smelt_drill": (
        [
            "................",
            ".............oo.",
            "............oYEo",
            "..........ooFYfo",
            ".........oYFFfo.",
            ".......ooSMFfo..",
            ".....ooOODMMo...",
            "...ooOFFOODMo...",
            "..oMFFYYOODMo...",
            ".oSMOFFFOOOMo...",
            ".oDMOOFOOdFOo...",
            "..ooDMOddOFOo...",
            "....oOFdFOo.....",
            "....oOFfOo......",
            ".....oooo.......",
            "................",
        ],
        {
            "o": "#211312",  # warm soot-iron outline
            "d": "#2b2429",  # recessed dark trigger shadow (prevents hole)
            "D": "#454954",  # dark gunmetal housing & chuck
            "M": "#767f8f",  # mid forged steel chuck/rear cap
            "S": "#b8c3d1",  # bright steel specular highlight
            "f": "#9e2b11",  # deep molten ember shadow
            "O": "#d94f14",  # rich industrial safety-orange
            "F": "#ff8c26",  # bright heated orange body & bit
            "E": "#ffba3b",  # blazing molten bit edge
            "Y": "#fff28c",  # white-hot furnace tip & vent core
        },
    ),

    # --------------------------------------------------------------------------
    # 2. Iron Drill Bit (Tier 1)
    # Bright polished Mojang iron stepped spiral auger bit with shank.
    # --------------------------------------------------------------------------
    "iron_drill_bit": (
        DRILL_BIT_GRID,
        {
            "o": "#232730",  # cool dark iron outline
            "D": "#566070",  # shadowed helical flute groove
            "M": "#8f9aa8",  # mid brushed iron
            "S": "#cfd9e6",  # bright polished iron bevel
            "W": "#f7fbff",  # crisp top-left metallic glint
        },
    ),

    # --------------------------------------------------------------------------
    # 3. Steel Drill Bit (Tier 2)
    # Cooler, darker hardened blue-steel auger bit with high-contrast ridges.
    # --------------------------------------------------------------------------
    "steel_drill_bit": (
        DRILL_BIT_GRID,
        {
            "o": "#141924",  # deep cold gunmetal outline
            "D": "#263245",  # dark tempered steel flute
            "M": "#4b5d78",  # mid blue-steel body
            "S": "#7d94b5",  # bright cool steel edge
            "W": "#c4daf5",  # sharp steel specular ridge
        },
    ),

    # --------------------------------------------------------------------------
    # 4. Carbide Drill Bit (Tier 3)
    # Matte dark tungsten-carbide cone with gleaming golden-amber titanium
    # spiral flutes wrapping across the cone and a blazing golden carbide tip.
    # --------------------------------------------------------------------------
    "carbide_drill_bit": (
        [
            "................",
            ".............oo.",
            "...........ooYGo",
            ".........ooYGGgo",
            ".......ooSMMDgMo",
            "......oYGGMMGgo.",
            "....ooSMMDDMMMo.",
            "...oYGGMMMGggo..",
            "...oSMMMDDMMDo..",
            "...oSDMMGGMMDo..",
            "...oSMDoMMMDo...",
            "..oSMDo.oDDo....",
            ".oSMDo...oo.....",
            "oSMDo...........",
            "oDDo............",
            ".oo.............",
        ],
        {
            "o": "#17151a",  # deep obsidian-carbide outline
            "D": "#2b2c36",  # dark matte tungsten-carbide
            "M": "#4e5161",  # mid industrial tungsten
            "S": "#7d8294",  # lit tungsten bevel & shank highlight
            "g": "#9c6214",  # shaded titanium-gold spiral groove
            "G": "#eba823",  # bright gleaming gold carbide flute
            "Y": "#fff28a",  # gleaming golden carbide tip glint
        },
    ),

    # --------------------------------------------------------------------------
    # 5. Star Drill Bit (Tier 4)
    # Cosmic astral-violet spiral drill bit with luminous lavender-white
    # helical flutes wrapping across the cone, golden starlight glints, and
    # two crisp outer starlight sparkles.
    # --------------------------------------------------------------------------
    "star_drill_bit": (
        [
            "................",
            ".............oo.",
            "....Y......ooWLo",
            ".........ooWDDPo",
            ".......ooWLLLYPo",
            "......oWWLDDPPo.",
            "....ooWWLLLYPPo.",
            "...oWWLDDDPPPo..",
            "...oWLLLLPPPDo..",
            "...oLPPDYPPPDo..",
            "...oWLPoPPPDoY..",
            "..oWLPo.oDDo....",
            ".oWLPo...oo.....",
            "oWLPo...........",
            "oPPo............",
            ".oo.............",
        ],
        {
            "o": "#1a102e",  # deep cosmic indigo outline
            "D": "#361e63",  # dark astral purple flute shadow
            "P": "#653db3",  # rich cosmic violet body
            "L": "#a57ef2",  # luminous lavender bevel (G=126, 0 magenta)
            "W": "#f5efff",  # starry ice-white flute highlight
            "Y": "#ffe073",  # golden starlight glint & sparkles
        },
    ),

    # --------------------------------------------------------------------------
    # 6. Soul Vacuum
    # Sleek ghost-vacuum: angled silver nozzle at bottom-left, diagonal steel
    # wand up to a curved brass handle arch & dark hose feeding into a tilted
    # brass-capped glass canister glowing with cyan-aqua soul plasma.
    # --------------------------------------------------------------------------
    "soul_vacuum": (
        [
            "................",
            "........oooo....",
            ".......oGYYGo...",
            "......oGgGoBBo..",
            ".....oMSho..oBo.",
            "....oMSho...oGo.",
            "...oMSho...oGYGo",
            "..oMSho...oGCEGo",
            ".oMSho...oGCWCEo",
            "ooSSo...oGCEECEo",
            "oWWSSo..oGCECTGo",
            "oSSMMDo.oGTTCTGo",
            ".oSDMMo..oGggGo.",
            "..oooo....oooo..",
            "................",
            "................",
        ],
        {
            "o": "#17202b",  # cool dark steel outline
            "D": "#394454",  # dark nozzle shadow
            "M": "#6f7d91",  # mid steel wand & nozzle
            "S": "#aebcd0",  # bright brushed steel
            "W": "#edf7ff",  # crisp specular highlight & plasma core
            "h": "#4a586b",  # shaded underside of wand
            "B": "#366580",  # curved dark teal-blue vacuum hose
            "g": "#8c5b1b",  # shaded antique brass
            "G": "#d9a036",  # polished brass canister cap & arch
            "Y": "#ffe782",  # bright brass highlight
            "T": "#1a7d96",  # deep aqua soul plasma shadow
            "C": "#38cbe0",  # glowing cyan soul plasma
            "E": "#8ff7ff",  # luminous bright soul energy
        },
    ),

    # --------------------------------------------------------------------------
    # 7. Slide Hammer
    # Diagonal heavy steel slide-hammer puller: flanged puller foot at
    # bottom-left, thick cylindrical sliding weight collar in center, and
    # perpendicular steel T-bar handle at top-right.
    # --------------------------------------------------------------------------
    "slide_hammer": (
        [
            "................",
            ".........oo.....",
            "........oWSo....",
            ".........oSMo...",
            ".........oWSMo..",
            "......oooSMoSMo.",
            ".....oWSSMMo.oMo",
            "....oWSSDDMo..oo",
            "...oWSSSMDDMo...",
            "...oSMMDDMMo....",
            "..oWSMoMMDo.....",
            ".oWSMo.ooo......",
            "oWSMo...........",
            "oSSMo...........",
            "oMMo............",
            ".oo.............",
        ],
        {
            "o": "#1b2029",  # deep forged iron outline
            "D": "#444d5c",  # dark shaded steel weight groove
            "M": "#768294",  # mid industrial steel
            "S": "#b4c1d4",  # bright brushed steel
            "W": "#edf5ff",  # specular metallic top-left edge
        },
    ),

    # --------------------------------------------------------------------------
    # 8. Orbital Scanner
    # Rugged off-white handheld radar tablet with a curved parabolic satellite
    # dish at top-right, dark teal radar display with crisp cyan sweep arc &
    # target blip, and orange/blue control buttons on the right bezel.
    # --------------------------------------------------------------------------
    "orbital_scanner": (
        [
            "................",
            "........oooo....",
            ".......oWWSSo...",
            "........oWSMo...",
            ".........oMo....",
            "...oooooooMo....",
            "..oWWWWWWSSMo...",
            ".oWWtttttCSSMo..",
            ".oWStCCttCtSOo..",
            ".oWStCttWCtBBo..",
            ".oWSttttttSSMo..",
            ".oWSSttttSSMMo..",
            "..oSSMMMMMMMo...",
            "...ooooooooo....",
            "................",
            "................",
        ],
        {
            "o": "#1b222e",  # deep slate-navy outline
            "M": "#6f7d8f",  # shaded rugged casing
            "S": "#aebbc9",  # mid light-grey tablet casing
            "W": "#e8f0f7",  # bright off-white casing & radar blip
            "t": "#144252",  # dark teal radar display background
            "C": "#4ee8e0",  # glowing cyan radar sweep & arc
            "O": "#f07a24",  # safety-orange control button
            "B": "#4ca8f0",  # sky-blue status indicator LED
        },
    ),

    # --------------------------------------------------------------------------
    # 9. Data Linker
    # Sleek diagonal handheld transceiver probe pointing up-right: dark slate
    # body with warm amber bumper at bottom-left, glowing green LED display,
    # thin steel probe shaft, and bright glowing emerald beacon tip.
    # --------------------------------------------------------------------------
    "data_linker": (
        [
            "................",
            "............oo..",
            "...........oEWo.",
            "..........oGEGo.",
            ".........oMSoo..",
            ".......ooMSo....",
            "......oSMMDo....",
            ".....oSMGGDo....",
            "....oSMGEGDo....",
            "...oSMMDGDo.....",
            "..oSMDDDDDo.....",
            ".oOSMDDDo.......",
            ".oOODDDoo.......",
            "..oOODo.........",
            "...ooo..........",
            "................",
        ],
        {
            "o": "#181d24",  # dark charcoal outline
            "D": "#343b47",  # dark slate grip casing
            "M": "#5f697a",  # mid gunmetal housing
            "S": "#9aa6b8",  # lit metallic bevel & probe shaft
            "O": "#e07b28",  # warm amber-orange grip bumper
            "G": "#249e40",  # rich emerald screen/beacon
            "E": "#66f572",  # bright glowing green LED
            "W": "#dbffd9",  # crisp white-green signal glint
        },
    ),

    # --------------------------------------------------------------------------
    # 10. Drone Controller
    # Ergonomic dark-slate RC drone gamepad facing forward with short vertical
    # antenna on top, glowing mint telemetry display in center, left D-pad,
    # colorful right buttons, and twin contoured grips.
    # --------------------------------------------------------------------------
    "drone_controller": (
        [
            "................",
            ".......oo.......",
            ".......oSo......",
            ".......oMo......",
            "....oooooooo....",
            "..ooSSSSSSSSoo..",
            ".oSSMMtEEtMMSSo.",
            ".oSLSMtETtMABMo.",
            ".oSLLMttttMCGMo.",
            ".oSMDDMMMMDDMMo.",
            ".oSMMoDDDDMoMMo.",
            ".oDMMo....oMMDo.",
            "..oDDo....oDDo..",
            "...oo......oo...",
            "................",
            "................",
        ],
        {
            "o": "#161921",  # deep slate-black outline
            "D": "#323742",  # dark shaded grip underside
            "M": "#515866",  # mid matte controller body
            "S": "#7d8696",  # top-lit matte grey shell
            "L": "#adb7c7",  # crisp light-grey D-pad highlight
            "t": "#1a5c49",  # recessed telemetry display bezel
            "T": "#34b888",  # mid mint-green screen
            "E": "#88ffcf",  # bright glowing screen glint
            "A": "#f26b3a",  # orange-red action button
            "B": "#52c4ff",  # cyan action button
            "C": "#ffd64f",  # yellow action button
            "G": "#5de06c",  # green action button
        },
    ),

    # --------------------------------------------------------------------------
    # 11. Compute Drone
    # Sleek front-3/4 white quadcopter drone: four angled rotor arms with
    # spinning pale-cyan propeller discs, sculpted white center fuselage,
    # under-slung dark camera gimbal with cyan lens, and compact landing skids.
    # --------------------------------------------------------------------------
    "compute_drone": (
        [
            "................",
            "................",
            ".oooo......oooo.",
            "oCWWCo....oCWWCo",
            ".ooDDo....oDDoo.",
            "...oMoWWWWoMo...",
            "..oMWWWWWWWSMo..",
            "ooDDMWSSSSWMDDoo",
            "oCWWoMDDDDMoWWCo",
            ".oo..oDWCDo..oo.",
            "....oDoCCoDo....",
            "....oDo..oDo....",
            "...oSSo..oSSo...",
            "....oo....oo....",
            "................",
            "................",
        ],
        {
            "o": "#192230",  # cool dark tech-navy outline
            "D": "#364254",  # dark rotor hubs, gimbal & skids
            "M": "#6f7f94",  # shaded frame arms & underside
            "S": "#b8c7d9",  # shaded white hull lower curve
            "W": "#eef6ff",  # crisp porcelain-white chassis & rotors
            "C": "#5ce3ff",  # glowing cyan camera lens & rotor blur
        },
    ),

    # --------------------------------------------------------------------------
    # 12. Bathtub Boat
    # Classic white porcelain clawfoot bathtub with cool blue-grey interior
    # basin, shiny brass gooseneck faucet on the right rim, and golden clawfeet!
    # --------------------------------------------------------------------------
    "bathtub_boat": (
        [
            "................",
            "................",
            "...........ooo..",
            "..........oGYYo.",
            "..........oGooGo",
            "..ooooooooooGoGo",
            ".oWWWWWWWWWWGGWo",
            ".oWBBIIIIIBBWWo.",
            "..oWWWWWWWWWWo..",
            "..oWWWWWWWSSSo..",
            "...oWWWWWSSSo...",
            "...oSSMMSSSSo...",
            "...oGGo..oGGo...",
            "..oGYgo..oGYgo..",
            "...ooo....ooo...",
            "................",
        ],
        {
            "o": "#1e2736",  # cool deep porcelain-slate outline
            "I": "#7e98b3",  # deep shadowed bathtub interior
            "B": "#a8c0d9",  # mid cool-blue interior slope
            "M": "#8ea2b8",  # deep porcelain under-shadow
            "S": "#c2d2e3",  # soft shaded porcelain curve
            "W": "#f5faff",  # gleaming white ceramic tub body
            "g": "#8c5916",  # shaded antique brass clawfoot
            "G": "#dea12c",  # polished brass faucet & clawfeet
            "Y": "#fff08f",  # bright specular brass glint
        },
    ),

    # --------------------------------------------------------------------------
    # 13. Deepfake Mask
    # Smooth futuristic alabaster-ivory theatrical android face mask with a
    # glowing electric-cyan horizontal eye visor and subtle sculpted nose/lips.
    # --------------------------------------------------------------------------
    "deepfake_mask": (
        [
            "................",
            ".....oooooo.....",
            "....oWWWWLLo....",
            "...oWWWWLLLLo...",
            "...oWWWLLLLMo...",
            "...oOTCCCCCTo...",
            "...oOTCEEECTo...",
            "...oWWLLLLLMo...",
            "...oWWLLLMLLo...",
            "....oWLLLLMo....",
            "....oWLMMLMo....",
            "....oWLLLLMo....",
            ".....oLLMMo.....",
            "......oooo......",
            "................",
            "................",
        ],
        {
            "o": "#26211e",  # warm espresso-slate outline
            "O": "#223442",  # dark visor bezel frame
            "M": "#a3998b",  # sculpted right/chin ivory shadow & mouth
            "L": "#d6cdc0",  # mid matte alabaster ivory
            "W": "#f7f2e9",  # top-left bright porcelain ivory
            "T": "#1a7ca6",  # deep cyan visor edge
            "C": "#4ee3ff",  # glowing electric-cyan visor
            "E": "#e0ffff",  # bright white-cyan visor core glint
        },
    ),

    # --------------------------------------------------------------------------
    # 14. Plate Carrier
    # Tactical olive-drab / ranger-green armored vest: broad shoulder straps
    # with open V-neck, horizontal MOLLE chest webbing straps, and 3 distinct
    # chunky ammo magazine pouches across the lower front.
    # --------------------------------------------------------------------------
    "plate_carrier": (
        [
            "................",
            "...ooo....ooo...",
            "..oLLGo..oGLLo..",
            "..oLGGo..oGGDo..",
            "..oGGGoDDooGDo..",
            "..oGGDDDDDDGDo..",
            "..oGGGGGGGGGDo..",
            "..oGGDDDDDDGDo..",
            "..oGGGGGGGGGDo..",
            ".oDoLLoLLoLLoDo.",
            ".oDoGGoGGoGGoDo.",
            ".oDoGGoGGoGGoDo.",
            ".oDoDDoDDoDDoDo.",
            "..oooooooooooo..",
            "................",
            "................",
        ],
        {
            "o": "#1b2116",  # deep forest-charcoal outline
            "D": "#38402b",  # dark MOLLE webbing & pouch dividers
            "G": "#5f6b47",  # mid tactical olive-drab fabric
            "L": "#8f9c6b",  # top-lit khaki-olive shoulder & flap highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 15. Armor Plate Level 1
    # Chamfered vertical SAPI ballistic plate in brushed iron-steel with a
    # bold recessed Roman numeral 'I'.
    # --------------------------------------------------------------------------
    "armor_plate_level_1": (
        [
            "................",
            ".....oooooo.....",
            "....oWWWWSSo....",
            "...oWWSSSSMMo...",
            "...oWSMMMMMMo...",
            "...oWSNRRNMMo...",
            "...oWSMNNMMMo...",
            "...oWSMNNMMMo...",
            "...oWSMNNMMMo...",
            "...oWSMNNMMMo...",
            "...oWSNRRNMMo...",
            "...oWSMMMMMMo...",
            "...oSMMMMMDDo...",
            "....oDDDDDDo....",
            ".....oooooo.....",
            "................",
        ],
        {
            "o": "#1d222b",  # dark steel outline
            "N": "#2e3542",  # deep recessed numeral 'I'
            "R": "#475061",  # serif shadow of 'I'
            "D": "#566070",  # lower chamfer steel shadow
            "M": "#7b8696",  # mid matte ballistic steel face
            "S": "#aeb9c7",  # bright steel bevel
            "W": "#e3ebf5",  # crisp top-left steel highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 16. Armor Plate Level 2
    # Hardened dark charcoal-slate SAPI armor plate reinforced with gleaming
    # golden-bronze corner brackets and a crisp symmetric Roman numeral 'II'.
    # --------------------------------------------------------------------------
    "armor_plate_level_2": (
        [
            "................",
            "....oooooooo....",
            "...oYYGSSGggo...",
            "..oYGSMMMMGggo..",
            "..oGSMMMMMMDGo..",
            "..oGSNNNNNNDDo..",
            "..oGSMNMMNMDDo..",
            "..oGSMNMMNMDDo..",
            "..oGSMNMMNMDDo..",
            "..oGSMNMMNMDDo..",
            "..oGSNNNNNNDDo..",
            "..oGSMMMMMMDDo..",
            "..oYGDDDDDGggo..",
            "...oYGGDDGggo...",
            "....oooooooo....",
            "................",
        ],
        {
            "o": "#1a1d24",  # dark iron-slate outline
            "N": "#1e232c",  # deep recessed numeral 'II'
            "D": "#3a424f",  # dark hardened slate shadow
            "M": "#647085",  # mid hardened gunmetal plate (crisp contrast vs N)
            "S": "#91a0b5",  # bright slate top bevel
            "g": "#8a5617",  # shaded bronze-gold corner bracket
            "G": "#dba032",  # bright brass/gold corner bracket
            "Y": "#ffe885",  # top-left gold bracket glint
        },
    ),

    # --------------------------------------------------------------------------
    # 17. Armor Plate Level 3
    # Top-tier midnight obsidian-indigo composite SAPI plate framed by a
    # glowing electric-cyan energy ring and a bold Roman numeral 'III'.
    # --------------------------------------------------------------------------
    "armor_plate_level_3": (
        [
            "................",
            "....oooooooo....",
            "...oLLCCCCCDo...",
            "..oLCEPPPPPCDo..",
            "..oLCPPPPPPCDo..",
            "..oLCPNNNNNCDo..",
            "..oLCPNPNPNCDo..",
            "..oLCPNPNPNCDo..",
            "..oLCPNPNPNCDo..",
            "..oLCPNPNPNCDo..",
            "..oLCPNNNNNCDo..",
            "..oLCPPPPPPCDo..",
            "..oDDCTTTTTDDo..",
            "...oDDDDDDDDo...",
            "....oooooooo....",
            "................",
        ],
        {
            "o": "#121121",  # deep cosmic obsidian outline
            "N": "#181630",  # crisp dark recessed numeral 'III'
            "D": "#2c294d",  # dark outer composite chassis
            "P": "#57548a",  # mid indigo composite face (crisp contrast vs N)
            "L": "#827fb5",  # top-left composite corner sheen
            "T": "#1d87a8",  # shaded lower cyan energy border
            "C": "#4ee6ff",  # glowing electric-cyan energy frame
            "E": "#d4ffff",  # top-left bright cyan energy glint
        },
    ),

    # --------------------------------------------------------------------------
    # 18. Edible Iron Boots
    # Pair of shiny Minecraft iron boots side-by-side: intact left boot, and
    # right boot with a hilarious jagged bite mark chomped out of its right shin!
    # --------------------------------------------------------------------------
    "edible_iron_boots": (
        [
            "................",
            "................",
            "..oooo...oooo...",
            ".oWSSMo.oWSSMo..",
            ".oWDDMo.oWDDMo..",
            ".oWSSMo.oWSSMo..",
            ".oWSSMo.oWSDo...",
            ".oWSSMo.oWMo....",
            ".oWSSMo.oWDo....",
            ".oWSSMo.oWSMo...",
            "oWWSSMo.oWSSMo..",
            "oWSSMMo.oWSSMMo.",
            "oSMDDMo.oSMDDMo.",
            ".ooooo...ooooo..",
            "................",
            "................",
        ],
        {
            "o": "#1d2129",  # crisp iron outline
            "D": "#4e5766",  # deep cuff shadow & bite edge shadow
            "M": "#808b9c",  # shaded brushed iron
            "S": "#bcc8d9",  # bright polished iron
            "W": "#f2f8ff",  # crisp metallic specular highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 19. Casino Chip 1 (White & Royal Blue)
    # --------------------------------------------------------------------------
    "casino_chip_1": (
        CHIP_GRID,
        {
            "o": "#1a253b",  # deep navy outline
            "d": "#aeb9cc",  # shaded ivory underside
            "B": "#dce4f0",  # mid crisp white chip face
            "H": "#f2f7ff",  # bright white face
            "L": "#ffffff",  # top-left white highlight
            "r": "#5989d9",  # royal-blue circular inner ring
            "S": "#2b62c4",  # royal-blue radial edge stripe
            "s": "#1c4494",  # shaded royal-blue stripe
        },
    ),

    # --------------------------------------------------------------------------
    # 20. Casino Chip 5 (Crimson Red & White)
    # --------------------------------------------------------------------------
    "casino_chip_5": (
        CHIP_GRID,
        {
            "o": "#301014",  # deep crimson-mahogany outline
            "d": "#961b24",  # shaded crimson underside
            "B": "#d12c38",  # rich casino crimson red
            "H": "#eb4b57",  # lit red center
            "L": "#ff858e",  # top-left red glint
            "r": "#f2b8bd",  # pale rose-white inner ring
            "S": "#f2f6fc",  # crisp white radial edge stripe
            "s": "#bcc7d6",  # shaded white stripe
        },
    ),

    # --------------------------------------------------------------------------
    # 21. Casino Chip 25 (Emerald Green & White)
    # --------------------------------------------------------------------------
    "casino_chip_25": (
        CHIP_GRID,
        {
            "o": "#102b19",  # deep emerald outline
            "d": "#186b38",  # shaded emerald underside
            "B": "#289e52",  # lush casino felt green
            "H": "#47c473",  # lit emerald center
            "L": "#8ef0b0",  # top-left green glint
            "r": "#b8f0ca",  # pale mint-white inner ring
            "S": "#f2f6fc",  # crisp white radial edge stripe
            "s": "#bcc7d6",  # shaded white stripe
        },
    ),

    # --------------------------------------------------------------------------
    # 22. Casino Chip 100 (Obsidian Black & Gold)
    # --------------------------------------------------------------------------
    "casino_chip_100": (
        CHIP_GRID,
        {
            "o": "#111217",  # deep obsidian outline
            "d": "#1f2129",  # shaded charcoal-black
            "B": "#2f323d",  # glossy obsidian center
            "H": "#464a59",  # lit charcoal highlight
            "L": "#676c80",  # top-left sheen
            "r": "#c9922c",  # antique gold inner ring
            "S": "#f5c542",  # bright metallic gold radial stripe
            "s": "#b57b1b",  # shaded gold stripe
        },
    ),

    # --------------------------------------------------------------------------
    # 23. Casino Chip 500 (Royal Purple & White/Silver-Lavender)
    # --------------------------------------------------------------------------
    "casino_chip_500": (
        CHIP_GRID,
        {
            "o": "#211033",  # deep royal indigo outline
            "d": "#572685",  # shaded royal purple
            "B": "#8342bd",  # rich royal purple face (G=66, 0 magenta)
            "H": "#a666de",  # lit violet center (G=102, 0 magenta)
            "L": "#d2a8f7",  # top-left lavender glint (G=168, 0 magenta)
            "r": "#dfd2f2",  # pale lavender-white inner ring
            "S": "#f5f4ff",  # bright white radial edge stripe
            "s": "#c2bedb",  # shaded silver-white stripe
        },
    ),

    # --------------------------------------------------------------------------
    # 24. Casino Chip 1000 (Blazing Orange & Golden-Cream)
    # --------------------------------------------------------------------------
    "casino_chip_1000": (
        CHIP_GRID,
        {
            "o": "#30160a",  # deep burnt-amber outline
            "d": "#b34410",  # shaded deep orange
            "B": "#eb711c",  # vibrant tangerine-orange face
            "H": "#ff993b",  # bright sunlit orange center
            "L": "#ffc978",  # top-left warm glint
            "r": "#ffe08c",  # golden-cream inner ring
            "S": "#fff099",  # bright warm gold-cream stripe
            "s": "#d99b29",  # shaded gold-amber stripe
        },
    ),

    # --------------------------------------------------------------------------
    # 25. Casino Chip 5000 (Solid Royal Gold & Sparkling Cyan Diamond Gem!)
    # --------------------------------------------------------------------------
    "casino_chip_5000": (
        [
            "................",
            "......oooo......",
            "....ooBSSBoo....",
            "...oSBBBBBBSo...",
            "..oSBBrrrrBBSo..",
            "..oBBrWWCCrBBo..",
            ".oBBrWWCCQArBBo.",
            ".oSBrWCCQQArBso.",
            ".oSBrdCCQAdrBso.",
            ".oBBrddCAddrBBo.",
            "..oBBrddddrBBo..",
            "..osBBrrrrBBso..",
            "...osBBBBBBso...",
            "....ooBssBoo....",
            "......oooo......",
            "................",
        ],
        {
            "o": "#2e1b08",  # rich antique-gold outline
            "d": "#9c6010",  # deep recessed gold medallion shadow
            "B": "#db9e23",  # gleaming royal gold rim
            "r": "#f7cc4a",  # bright gold inner circular bezel
            "S": "#fff5a6",  # dazzling pale-gold edge stripe
            "s": "#c7891c",  # shaded gold edge stripe
            "A": "#125275",  # deep sapphire diamond shadow facet
            "Q": "#249cd6",  # rich azure diamond mid-shadow facet
            "C": "#5ce3ff",  # brilliant cyan diamond crown facet
            "W": "#ebffff",  # dazzling white-cyan diamond sparkle
        },
    ),
}


def build_contact_sheet(
    rendered: list[tuple[str, list[tuple[int, int, int, int]]]],
    out_path: str,
    scale: int = 12,
    cols: int = 5,
) -> None:
    """Create a crisp 5x5 upscaled contact sheet on a subtle dark slate checkerboard."""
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


def write_json_nobom(path: str, data: dict) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def wire_item_jsons(item_id: str) -> None:
    """Create models/item/<id>_gui.json and idempotently wrap items/<id>.json."""
    gui_model_ref = f"tomyen:item/{item_id}_gui"

    # 1. Create/update models/item/<id>_gui.json
    model_path = os.path.join(MODEL_DIR, f"{item_id}_gui.json")
    write_json_nobom(
        model_path,
        {
            "parent": "minecraft:item/generated",
            "textures": {
                "layer0": gui_model_ref,
            },
        },
    )

    # 2. Idempotently wrap items/<id>.json root "model"
    item_path = os.path.join(ITEMS_DIR, f"{item_id}.json")
    if not os.path.exists(item_path):
        raise FileNotFoundError(f"Expected existing item definition: {item_path}")

    with open(item_path, "r", encoding="utf-8") as f:
        root = json.load(f)

    if "model" not in root:
        raise ValueError(f"{item_path} missing top-level 'model' key")

    current_model = root["model"]
    already_wrapped = (
        isinstance(current_model, dict)
        and current_model.get("type") == "minecraft:select"
        and current_model.get("property") == "minecraft:display_context"
        and any(
            isinstance(c, dict)
            and isinstance(c.get("model"), dict)
            and c["model"].get("model") == gui_model_ref
            for c in current_model.get("cases", [])
        )
    )

    if not already_wrapped:
        root["model"] = {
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
                        "model": gui_model_ref,
                    },
                }
            ],
            "fallback": current_model,
        }
        write_json_nobom(item_path, root)


def main() -> int:
    contact_path = None
    if "--contact-sheet" in sys.argv:
        idx = sys.argv.index("--contact-sheet")
        contact_path = sys.argv[idx + 1]

    assert list(SPRITES.keys()) == ITEM_IDS, "SPRITES keys must match ITEM_IDS in exact order"

    rendered: list[tuple[str, list[tuple[int, int, int, int]]]] = []
    all_issues: list[str] = []

    for item_id in ITEM_IDS:
        grid, palette = SPRITES[item_id]
        pixels = render_grid(grid, palette)
        issues = audit_sprite(f"{item_id}_gui", pixels)
        all_issues.extend(issues)

        out_file = os.path.join(TEX_DIR, f"{item_id}_gui.png")
        write_png(out_file, 16, 16, pixels)
        wire_item_jsons(item_id)

        rendered.append((item_id, pixels))
        opaque = sum(1 for p in pixels if p[3] > 0)
        print(f"Baked & wired {item_id}_gui ({opaque}/256 opaque px)")

    if contact_path:
        build_contact_sheet(rendered, contact_path, scale=12, cols=5)
        print(f"Wrote contact sheet: {contact_path}")

    if all_issues:
        print("AUDIT ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print(f"All {len(rendered)} gadget/drill/wearable/chip GUI sprites passed audit cleanly (0 holes, 0 magenta).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
