#!/usr/bin/env python3
"""Generate 18 crisp 16x16 Mojang Jappa-style GUI inventory sprites, item models,
and display_context item wrappers for TOMYEN Sidearm, SMG & Rifle Gun Parts (Sheet 3).

Pure Python 3 (standard library only: collections, json, os, struct, sys, zlib)
so it runs deterministically in any environment without external packages.

Usage:
    python tools/sprites/build_inv_124_parts_a.py [--contact-sheet PATH]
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
    "glock_frame",
    "glock_slide",
    "m1911_frame",
    "m1911_slide",
    "revolver_frame",
    "revolver_cylinder",
    "mac10_lower",
    "mac10_upper",
    "mp5_lower",
    "mp5_receiver",
    "m4_lower_receiver",
    "m4_upper_receiver",
    "ak_receiver",
    "ak_barrel",
    "galil_receiver",
    "galil_barrel",
    "awp_action",
    "awp_stock",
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
# 18 Gun Part Sprite Definitions (16x16 Jappa-style: top-left light, hue-shifted)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # --------------------------------------------------------------------------
    # 1. Glock Frame
    # Matte tactical charcoal polymer pistol lower angled up-right: exposed
    # steel frame rails along the flat top, closed squared trigger guard, grip.
    # --------------------------------------------------------------------------
    "glock_frame": (
        [
            "................",
            "............oo..",
            "..........ooRLo.",
            "........ooRLMDo.",
            "......ooRLMDMDo.",
            "....ooRLMDMMDo..",
            "..ooRLMDMEMDo...",
            ".oLMMMDDEEMDo...",
            ".oDMMMDDMMDo....",
            "..oDMGDoooo.....",
            "..oDMDDDo.......",
            "..oDMGDDo.......",
            "..oDMDDo........",
            "..oDDDDo........",
            "...oooo.........",
            "................",
        ],
        {
            "o": "#14161c",  # deep obsidian-charcoal outline
            "E": "#1c2029",  # dark trigger guard interior recess
            "D": "#2c313d",  # dark matte polymer shadow
            "M": "#454d5e",  # mid tactical polymer body
            "G": "#5a6478",  # textured grip panel highlight
            "L": "#758096",  # top-lit polymer bevel
            "R": "#a8b5c9",  # exposed steel slide rail tabs
        },
    ),

    # --------------------------------------------------------------------------
    # 2. Glock Slide
    # Boxy matte charcoal-nitride rectangular pistol slide angled 45 deg:
    # crisp squared ends, white rear U-sight, dark ejection port, front sight.
    # --------------------------------------------------------------------------
    "glock_slide": (
        [
            "................",
            "...........ooo..",
            "..........oWLLo.",
            ".........oSLMMDo",
            "........oSLMMMDo",
            ".......oSLEEMDo.",
            "......oSLDEMDo..",
            ".....oSLMMMDo...",
            "....oSLMMMDo....",
            "...oSLDMMDo.....",
            "..oWLMDDDo......",
            ".oWSMMDDo.......",
            ".oDMDDDo........",
            ".oDDDoo.........",
            "..ooo...........",
            "................",
        ],
        {
            "o": "#14161c",  # deep cool-black outline
            "E": "#1d212b",  # dark recessed ejection port
            "D": "#2c3240",  # dark nitride flank / serrations
            "M": "#475063",  # mid matte steel slide
            "L": "#727d94",  # top beveled chamfer
            "S": "#9faac0",  # bright steel edge glint
            "W": "#eef4fc",  # crisp white rear/front sight pips
        },
    ),

    # --------------------------------------------------------------------------
    # 3. M1911 Frame
    # Brushed silver-steel 1911 lower frame with prominent hammer spur and
    # beavertail, closed curved steel trigger guard, and rich walnut wood grip.
    # --------------------------------------------------------------------------
    "m1911_frame": (
        [
            "................",
            ".............oo.",
            "...........ooSLo",
            ".........ooSLMMo",
            "..oo...ooSLMMoo.",
            ".oSLoooSLMMMo...",
            "..oSLMMMLCCMo...",
            ".oSLbWWMLCMMo...",
            "..oLbWWMMMMo....",
            "..oMbWWoooo.....",
            "..oMbWwMo.......",
            "..oMbWWMo.......",
            "..oMbWwMo.......",
            "..oMbbbMo.......",
            "...ooooo........",
            "................",
        ],
        {
            "o": "#1b2029",  # cool steel-indigo outline
            "C": "#2a303d",  # dark trigger guard interior recess
            "M": "#697587",  # shaded brushed steel
            "L": "#a4b2c4",  # mid silver steel
            "S": "#dce6f2",  # bright polished steel highlight
            "b": "#572b14",  # dark walnut wood shadow
            "w": "#8a4822",  # rich walnut midtone
            "W": "#bd6d39",  # warm lit walnut grip highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 4. M1911 Slide
    # Sleek brushed-silver 1911 slide angled 45 deg with gleaming white-silver
    # top spine, dark ejection port window, rear sight notch, and serrations.
    # --------------------------------------------------------------------------
    "m1911_slide": (
        [
            "................",
            "............oo..",
            "..........ooWWo.",
            ".........oWWSSMo",
            "........oWWSSMMo",
            ".......oWSSSMMo.",
            "......oWSEEMMo..",
            ".....oWSEEMMo...",
            "....oWWSSMMo....",
            "...oWWSSMMo.....",
            "..oWSMSMMo......",
            ".oWWMSMMo.......",
            ".oDMSMMo........",
            ".oDDMoo.........",
            "..ooo...........",
            "................",
        ],
        {
            "o": "#1c212b",  # deep cool slate outline
            "E": "#313845",  # recessed ejection port shadow
            "D": "#5e6a7d",  # shaded steel underside
            "M": "#8694a8",  # mid brushed steel
            "S": "#c4d1e0",  # bright brushed silver
            "W": "#f2f8ff",  # gleaming top ridge specular
        },
    ),

    # --------------------------------------------------------------------------
    # 5. Revolver Frame
    # Compact gleaming silver revolver frame with stubby barrel, crisp empty
    # rectangular cylinder cutout window, spur hammer, and curved mahogany grip.
    # --------------------------------------------------------------------------
    "revolver_frame": (
        [
            "................",
            ".............oo.",
            ".........oooSWSo",
            "...oo..ooSWWSMMo",
            "..oSLooSWWSSMMo.",
            "...oSWLCCCSSoo..",
            "..oSMLCCCSSo....",
            ".oSLbHSSSMMo....",
            ".oLbHHMLCMMo....",
            ".oMbHwMLMMo.....",
            "oMbHHwMooo......",
            "oMbGwwMo........",
            "oMbwwwMo........",
            "oMbbbbMo........",
            ".oooooo.........",
            "................",
        ],
        {
            "o": "#1a1f29",  # deep steel-slate outline
            "C": "#242934",  # empty cylinder cutout & trigger guard recess
            "M": "#697587",  # shaded polished steel
            "L": "#9aa8ba",  # mid silver steel
            "S": "#d0dce8",  # bright polished steel
            "W": "#f2f7fc",  # crisp steel specular highlight
            "b": "#542712",  # dark mahogany shadow
            "w": "#8f4720",  # warm mahogany grip body
            "H": "#c9753c",  # warm top-lit mahogany highlight
            "G": "#e3ad42",  # brass grip medallion/screw
        },
    ),

    # --------------------------------------------------------------------------
    # 6. Revolver Cylinder
    # Isometric 3D fluted steel 6-chamber revolver drum showing a crisp ring of
    # 6 dark chamber bores on the front circular face and dark/light fluted ribs.
    # --------------------------------------------------------------------------
    "revolver_cylinder": (
        [
            "................",
            "........oooo....",
            "......ooWWSSoo..",
            "....ooWWSDSSMMo.",
            "...oWWSMDSDMMMMo",
            "..oWSSSMDSDMMDDo",
            ".oWSSBSSWSMMMDDo",
            ".oSBSSSBSMMMDDo.",
            ".oSSSMSSSMDDDo..",
            ".oSBSSSBSMDDo...",
            ".oSMMBSMMDDo....",
            "..oSSMMMDoo.....",
            "...ooDDDoo......",
            ".....ooo........",
            "................",
            "................",
        ],
        {
            "o": "#171b24",  # deep steel outline
            "B": "#222730",  # dark recessed chamber bores
            "D": "#454e5e",  # dark fluted grooves & underside shadow
            "M": "#778496",  # mid steel flute & center pin
            "S": "#b5c2d4",  # bright brushed steel face
            "W": "#ebf3fc",  # top-left metallic rim specular
        },
    ),

    # --------------------------------------------------------------------------
    # 7. MAC-10 Lower
    # Boxy stamped-steel SMG lower with upturned rear wire-stock lug, flat
    # rectangular upper channel, central vertical mag-well grip, closed guard.
    # --------------------------------------------------------------------------
    "mac10_lower": (
        [
            "................",
            "................",
            "...........ooo..",
            "........oooSLMo.",
            ".oo...ooSLMMMDo.",
            "oSLoooSLMMMMDo..",
            "oSLMMLMMMMMDo...",
            "oDMMLMMMMEMDo...",
            ".oDMMMMMDEMDo...",
            "..ooDMMMMMDo....",
            "....oDMMooo.....",
            "....oDMMDo......",
            "....oDMDDDo.....",
            "....oDMMDo......",
            "....oDDDDo......",
            ".....oooo.......",
        ],
        {
            "o": "#161920",  # dark parkerized outline
            "E": "#20252f",  # recessed squared trigger guard interior
            "D": "#343b48",  # dark stamped steel
            "M": "#556073",  # mid parkerized gunmetal
            "L": "#808da1",  # lit stamped steel edge
            "S": "#b2bdd1",  # bright top bevel highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 8. MAC-10 Upper
    # Chunky 3D rectangular sheet-metal box upper angled 45 deg: clear top-vs-
    # side bevel, charging knob, recessed side ejection port, stubby barrel tip.
    # --------------------------------------------------------------------------
    "mac10_upper": (
        [
            "................",
            "............oo..",
            "...........oSLo.",
            "........oo.oSMDo",
            ".......oSLooMDo.",
            "......oSLLMMDo..",
            ".....oSLLDMMDo..",
            "....oSLLDEMMDo..",
            "...oSLLDDEMDo...",
            "..oSLLDMMMDo....",
            ".oSLLDMMMDo.....",
            ".oDMDMMMDo......",
            "..oDMMMDo.......",
            "...oDDDo........",
            "....ooo.........",
            "................",
        ],
        {
            "o": "#161920",  # dark parkerized outline
            "E": "#1e232c",  # recessed side ejection slot
            "D": "#363d4a",  # dark box bevel seam & underside
            "M": "#596375",  # mid parkerized sheet metal flank
            "L": "#8694aa",  # bright lit top receiver plane
            "S": "#bcc8db",  # crisp upper edge specular & muzzle
        },
    ),

    # --------------------------------------------------------------------------
    # 9. MP5 Lower
    # Classic H&K polymer trigger pack housing: angled wedge receiver with
    # signature red-and-white fire selector markings, closed guard, & grip.
    # --------------------------------------------------------------------------
    "mp5_lower": (
        [
            "................",
            "................",
            ".........ooo....",
            ".......ooLLMo...",
            ".....ooLLMMMDo..",
            "...ooLMMWRMMDo..",
            "..oLMMMRRMMMDDo.",
            "..oDMMMMMMMMDo..",
            "...oDMMMMEMDo...",
            "....oDMMMEMDo...",
            "....oDMMMMDo....",
            "....oDMMooo.....",
            "....oDMMDo......",
            "....oDMMDDo.....",
            "....oDDDDo......",
            ".....oooo.......",
        ],
        {
            "o": "#14171f",  # deep matte polymer outline
            "E": "#1c2029",  # recessed curved trigger guard interior
            "D": "#2a303d",  # dark polymer shadow
            "M": "#444e5e",  # mid H&K charcoal polymer
            "L": "#6f7b91",  # top-lit housing chamfer
            "R": "#de3b3b",  # signature H&K red auto selector
            "W": "#eef4fc",  # crisp white safe selector pip
        },
    ),

    # --------------------------------------------------------------------------
    # 10. MP5 Receiver
    # Tubular blued-steel MP5 upper receiver with parallel top cocking tube,
    # drum rear sight bump, hooded front sight tower, muzzle, & magwell chute.
    # --------------------------------------------------------------------------
    "mp5_receiver": (
        [
            "................",
            ".........oo..oo.",
            "........oSLooSLo",
            ".......ooSLMMLMo",
            "......oSLMMMDoo.",
            ".....oSLMMMDo...",
            "....oSLMDMMDo...",
            "..ooSLMDMMMDo...",
            ".oSLSLMDMMMDDDo.",
            ".oDMDMDMMMDDMDoo",
            "..oDMDMMMDoDMMDo",
            "..oDMMMMDo.oDDo.",
            "...oDMMDo...oo..",
            "....oDDo........",
            ".....oo.........",
            "................",
        ],
        {
            "o": "#141821",  # deep blued-steel outline
            "D": "#2d3442",  # dark blued shadow & channel groove
            "M": "#535f73",  # mid stamped MP5 steel
            "L": "#8493ab",  # lit cylindrical tube highlight
            "S": "#bccae0",  # bright steel specular ridge
        },
    ),

    # --------------------------------------------------------------------------
    # 11. M4 Lower Receiver
    # Forged aluminum AR-15/M4 lower: rear buffer-tube boss on left, vertical
    # pistol grip in center, closed trigger guard, and big flared magwell right.
    # --------------------------------------------------------------------------
    "m4_lower_receiver": (
        [
            "................",
            "................",
            "..........ooo...",
            "........ooSLMo..",
            "......ooSLMMMDo.",
            "....ooSLMMMMMDoo",
            ".oooSLMDMMMSMMDo",
            "oSLMMMSDMMMMMDo.",
            "oDMMMMLDMMMMLo..",
            ".ooDMMDEMMLoo...",
            "...oDMMMMoo.....",
            "...oDMMoo.......",
            "...oDMMDo.......",
            "...oDMMDDo......",
            "...oDDDDDo......",
            "....ooooo.......",
        ],
        {
            "o": "#151820",  # dark anodized outline
            "E": "#1e232d",  # recessed trigger guard interior
            "D": "#2e3440",  # dark anodized shadow & grip
            "M": "#50596b",  # mid forged aluminum receiver
            "L": "#7c889e",  # lit magwell bevel & buffer boss
            "S": "#b8c6db",  # bright aluminum edge & takedown pins
        },
    ),

    # --------------------------------------------------------------------------
    # 12. M4 Upper Receiver
    # Flat-top AR-15/M4 upper: forged breech & forward assist at bottom-left,
    # serrated Picatinny quad-rail vented handguard, and short muzzle tip.
    # --------------------------------------------------------------------------
    "m4_upper_receiver": (
        [
            "................",
            "............oo..",
            "...........oSLo.",
            ".........ooSMDo.",
            ".......ooSLMMMDo",
            "......oSLMEMMDo.",
            ".....oSMMLMMDo..",
            "....oSLMEMMDo...",
            "...oSMMLMMDo....",
            "..oSLMMMMDo.....",
            ".oSLMMMMMDo.....",
            ".oSMMMMMMDoo....",
            "oDMMMMMDMDDo....",
            "oDDMMoo.ooo.....",
            ".oooo...........",
            "................",
        ],
        {
            "o": "#151820",  # deep anodized outline
            "E": "#20252f",  # dark handguard vent slots
            "D": "#343b4a",  # dark rail underside shadow
            "M": "#586378",  # mid aluminum upper & shroud
            "L": "#8896ad",  # lit Picatinny ridge
            "S": "#c0cde0",  # crisp Picatinny tooth highlights
        },
    ),

    # --------------------------------------------------------------------------
    # 13. AK Receiver
    # Classic AK-47 blued-steel stamped receiver with ribbed dust cover and
    # charging slot, angled wood pistol grip, and iconic flaring wood buttstock.
    # --------------------------------------------------------------------------
    "ak_receiver": (
        [
            "................",
            "................",
            "..........ooo...",
            ".........oSLMo..",
            "........oSLMMDo.",
            ".......oSLDEMDo.",
            "......oSLMMMDo..",
            ".....oSLMMMDo...",
            "....oHWMMMDo....",
            "...oHWWMMDo.....",
            "..oHWWwMWDo.....",
            ".oHWWwwbWDo.....",
            "oDWWwwboWbo.....",
            "oDwwbbo.obo.....",
            ".oDbbo...oo.....",
            "..ooo...........",
        ],
        {
            "o": "#1c1512",  # warm soot-brown outline
            "E": "#212630",  # dark bolt-carrier ejection slot
            "D": "#353c4a",  # dark blued AK steel & buttplate
            "M": "#5a6578",  # mid stamped steel receiver
            "L": "#8a98ad",  # lit dust cover rib
            "S": "#c2cfe0",  # top steel specular
            "b": "#5c2712",  # shadowed laminated wood
            "w": "#99451c",  # mid reddish-brown AK wood
            "W": "#cc6e2d",  # rich warm amber AK wood
            "H": "#eba157",  # top-lit golden wood highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 14. AK Barrel
    # AK-47 front barrel assembly: chunky two-piece warm wood handguard with
    # center seam, exposed steel gas tube & barrel, gas block, tall front sight.
    # --------------------------------------------------------------------------
    "ak_barrel": (
        [
            "................",
            ".........oo..oo.",
            ".........oSooSLo",
            "..........oSLMDo",
            ".........oSLMDo.",
            ".......ooSLMDo..",
            "......oSLMMDo...",
            ".....oHWMMDo....",
            "....oHWbWMDo....",
            "...oHWbwwbDo....",
            "..oHWWwwbo......",
            ".oSMWwwbo.......",
            "oSMDbwbo........",
            "oDMoo...........",
            ".oo.............",
            "................",
        ],
        {
            "o": "#1c1512",  # warm dark outline
            "D": "#383f4d",  # dark barrel underside steel
            "M": "#647082",  # mid steel barrel & gas tube
            "L": "#9aa8ba",  # bright steel top ridge
            "S": "#d4e0ed",  # steel specular & sight post
            "b": "#5e2812",  # dark handguard seam & shadow
            "w": "#9e481e",  # mid AK handguard wood
            "W": "#d47331",  # warm amber AK wood
            "H": "#f0a65b",  # top-lit wood highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 15. Galil Receiver
    # Israeli Galil cool grey-steel receiver with iconic triangular folding
    # tubular skeleton stock, rear sight block, and charcoal polymer grip.
    # --------------------------------------------------------------------------
    "galil_receiver": (
        [
            "................",
            "................",
            "..........ooo...",
            ".......oooSLMo..",
            "......oSLMMMMDo.",
            ".....oSLDEMMDo..",
            "....oSLMMMMDo...",
            "...oSLMMMMDo....",
            "..oSLDMMMDo.....",
            ".oSLIDMMMDDo....",
            "oSLIIDMDMMDo....",
            "oSMIIIDoDMDo....",
            "oSMMDDooDMDo....",
            ".oSMDo..oDDo....",
            "..ooo....oo.....",
            "................",
        ],
        {
            "o": "#161b24",  # cool dark steel outline
            "E": "#202633",  # receiver ejection recess
            "I": "#1b202b",  # deep recessed triangle skeleton cutout
            "D": "#353f4f",  # dark steel & charcoal grip
            "M": "#5c6a7f",  # mid military blue-grey steel
            "L": "#8f9fb8",  # bright tubular stock & receiver bevel
            "S": "#c8d5e6",  # crisp steel specular
        },
    ),

    # --------------------------------------------------------------------------
    # 16. Galil Barrel
    # Galil front barrel assembly: chunky olive-drab ribbed polymer handguard,
    # heavy steel barrel & gas tube, crisp tall front sight post, flash hider.
    # --------------------------------------------------------------------------
    "galil_barrel": (
        [
            "................",
            ".........oo..oo.",
            ".........oSooSLo",
            "..........oSLMDo",
            "........ooSLMDo.",
            ".......oSLMMDo..",
            "......oEGMMDo...",
            ".....oEGGgMDo...",
            "....oEGgGgDo....",
            "...oEGGgGdo.....",
            "..oEGgGgdo......",
            ".oSMGgddo.......",
            "oSMDGddo........",
            "oDMoo...........",
            ".oo.............",
            "................",
        ],
        {
            "o": "#171c16",  # deep olive-charcoal outline
            "D": "#3a4250",  # dark barrel underside steel
            "M": "#6a778a",  # mid barrel steel
            "L": "#a2b0c4",  # bright steel top ridge
            "S": "#dae4f0",  # specular steel & front sight
            "d": "#364224",  # dark olive handguard shadow
            "g": "#526336",  # shaded olive rib groove
            "G": "#718749",  # mid olive-drab polymer
            "E": "#9cb36b",  # top-lit olive handguard highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 17. AWP Action
    # Precision long-range sniper barreled action: corner-to-corner slender
    # heavy bull barrel with muzzle brake, boxy receiver, and bright bolt knob.
    # --------------------------------------------------------------------------
    "awp_action": (
        [
            "................",
            ".............oo.",
            "............oSWo",
            "...........oSMDo",
            "..........oSMDo.",
            ".........oSMDo..",
            "........oSMDo...",
            ".......oSLMDo...",
            ".....ooSLMMDo...",
            "....oSLMMMDo....",
            "...oSLDMMDo.....",
            ".ooSWMMMMDo.....",
            "oWSoMMMMDo......",
            ".ooDMMDDo.......",
            "...oDDoo........",
            "....oo..........",
        ],
        {
            "o": "#141821",  # deep tactical gunmetal outline
            "D": "#2e3542",  # dark matte precision steel
            "M": "#535f73",  # mid heavy barrel & action steel
            "L": "#8392a8",  # lit receiver top rail
            "S": "#b8c6db",  # bright precision steel & bolt arm
            "W": "#eef5ff",  # gleaming bolt knob & muzzle brake
        },
    ),

    # --------------------------------------------------------------------------
    # 18. AWP Stock
    # Iconic Arctic Warfare Police olive-green thumbhole chassis stock angled
    # 45 deg with thick black rubber buttpad, dark thumbhole, and grip swell.
    # --------------------------------------------------------------------------
    "awp_stock": (
        [
            "................",
            "................",
            "...........ooo..",
            ".........ooLLGo.",
            "........oLLGGgo.",
            ".......oLLGGgdo.",
            "......oLLGGgdo..",
            ".....oLLGGgdo...",
            "....oLGTToGdo...",
            "...oLGTToGgdo...",
            "..oLGGGGGGgdo...",
            ".oBGGggGGgdo....",
            "oBGGggdoooo.....",
            "oBBggdo.........",
            "oBBdoo..........",
            ".ooo............",
        ],
        {
            "o": "#161f12",  # deep forest-charcoal outline
            "B": "#2b3038",  # thick black rubber buttpad
            "T": "#1d2420",  # dark recessed thumbhole cutout
            "d": "#3c5723",  # shadowed olive chassis underside
            "g": "#587d31",  # mid-dark AWP olive green
            "G": "#77a641",  # iconic bright AWP olive polymer
            "L": "#aad468",  # top-lit lime-olive bevel highlight
        },
    ),
}


def write_json_no_bom(path: str, data: object) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = json.dumps(data, indent=2) + "\n"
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
    write_json_no_bom(path, data)
    return path


def wrap_item_definition(item_id: str) -> str:
    path = os.path.join(ITEMS_DIR, f"{item_id}.json")
    if not os.path.isfile(path):
        raise FileNotFoundError(f"Missing existing item definition: {path}")
    with open(path, "r", encoding="utf-8-sig") as f:
        data = json.load(f)

    gui_ref = f"tomyen:item/{item_id}_gui"
    existing_model = data.get("model")
    if not isinstance(existing_model, dict):
        raise ValueError(f"{path}: expected root 'model' object")

    # Idempotency check: if already wrapped in display_context select for this GUI model,
    # preserve the original fallback model unchanged.
    already_wrapped = (
        existing_model.get("type") == "minecraft:select"
        and existing_model.get("property") == "minecraft:display_context"
        and isinstance(existing_model.get("cases"), list)
        and len(existing_model["cases"]) == 1
        and existing_model["cases"][0].get("when") == ["gui", "ground", "fixed"]
        and isinstance(existing_model["cases"][0].get("model"), dict)
        and existing_model["cases"][0]["model"].get("model") == gui_ref
        and isinstance(existing_model.get("fallback"), dict)
    )
    fallback_model = existing_model["fallback"] if already_wrapped else existing_model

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
                    "model": gui_ref,
                },
            }
        ],
        "fallback": fallback_model,
    }
    write_json_no_bom(path, data)
    return path


def build_contact_sheet(
    rendered: list[tuple[str, list[tuple[int, int, int, int]]]],
    out_path: str,
    scale: int = 12,
    cols: int = 6,
) -> None:
    """Create a crisp 6x3 upscaled contact sheet on a subtle dark slate checkerboard."""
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

    assert list(SPRITES.keys()) == ITEM_IDS, "SPRITES keys must match ITEM_IDS exactly"

    rendered: list[tuple[str, list[tuple[int, int, int, int]]]] = []
    all_issues: list[str] = []

    for item_id in ITEM_IDS:
        grid, palette = SPRITES[item_id]
        pixels = render_grid(grid, palette)
        issues = audit_sprite(item_id, pixels)
        all_issues.extend(issues)

        png_path = os.path.join(TEX_DIR, f"{item_id}_gui.png")
        write_png(png_path, 16, 16, pixels)
        write_gui_model(item_id)
        wrap_item_definition(item_id)

        rendered.append((item_id, pixels))
        opaque = sum(1 for p in pixels if p[3] > 0)
        print(f"Baked {item_id}_gui.png ({opaque}/256 opaque px) + model + item wrapper")

    if contact_path:
        build_contact_sheet(rendered, contact_path, scale=12, cols=6)
        print(f"Wrote contact sheet: {contact_path}")

    if all_issues:
        print("AUDIT ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print(f"All {len(rendered)} gun part GUI sprites passed audit cleanly (0 holes, 0 magenta).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
