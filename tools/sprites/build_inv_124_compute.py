#!/usr/bin/env python3
"""Generate 13 crisp 16x16 Mojang Jappa-style GUI inventory sprites, item models,
and display_context item wrappers for TOMYEN Compute Hardware, GPUs & AI Chips
(Sheet 7).

Pure Python 3 (standard library only: collections, json, os, struct, sys, zlib)
so it runs deterministically in any environment without external packages.

Usage:
    python tools/sprites/build_inv_124_compute.py [--contact-sheet PATH]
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

ITEM_IDS = [
    "gpu_256kb",
    "gpu_16mb",
    "gpu_1gb",
    "gpu_8gb",
    "fried_gpu",
    "frontier_core",
    "cpu_node",
    "ram_module",
    "silicon_wafer",
    "singularity_silicon",
    "safety_chip",
    "neural_copilot",
    "magic_smoke",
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


def read_png_dims(path: str) -> tuple[int, int]:
    with open(path, "rb") as f:
        sig = f.read(8)
        assert sig == b"\x89PNG\r\n\x1a\n", f"Not a PNG: {path}"
        _length, tag = struct.unpack(">I4s", f.read(8))
        assert tag == b"IHDR", f"Missing IHDR: {path}"
        w, h = struct.unpack(">II", f.read(8))
        return (w, h)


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
# 13 Sprite Definitions (16x16 Jappa-style: top-left light, hue-shifted outlines)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # --------------------------------------------------------------------------
    # 1. GPU 256KB — Vintage ISA Card
    # Retro cream/beige bracket & PCB border, kelly-green vintage PCB, centered
    # warm copper-orange ceramic chipset, dark DIP IC, gleaming gold ISA edge.
    # --------------------------------------------------------------------------
    "gpu_256kb": (
        [
            "................",
            ".........ooo....",
            "........oTTTo...",
            ".......oTLGLTo..",
            "......oTLGdCGTo.",
            ".....oTLGGdGgDo.",
            "....oTLGCECGgDo.",
            "...oTLGCEYCGDDo.",
            ".ooTLGGcCCcGDo..",
            "oSTBoGdGGGgDoYo.",
            ".ooTSoGGGGDoKpo.",
            "...oTSoGGDoYpo..",
            "....oTSoDoKpo...",
            ".....oTSBooo....",
            "......oBo.......",
            ".......oo.......",
        ],
        {
            "o": "#1d241c",  # deep retro olive-charcoal outline
            "T": "#d6c8a3",  # vintage beige-cream bracket & edge trim
            "S": "#fff4d9",  # bright warm cream specular
            "B": "#948463",  # shaded retro khaki metal bracket
            "L": "#5cb86c",  # top-lit emerald PCB highlight
            "G": "#2e7d47",  # classic vintage kelly-green PCB
            "g": "#1f5932",  # shaded green PCB
            "D": "#174226",  # deep shadow PCB edge
            "d": "#2b3036",  # tiny dark DIP IC / resistor
            "c": "#9c431c",  # deep copper ceramic chip shadow
            "C": "#db7432",  # warm vintage copper-orange chip
            "E": "#f59d45",  # bright copper highlight
            "Y": "#ffe275",  # bright gold ISA pin & copper glint
            "K": "#e0aa2b",  # mid gold ISA edge pin
            "p": "#966316",  # shaded gold ISA pin shadow
        },
    ),

    # --------------------------------------------------------------------------
    # 2. GPU 16MB — Single-Fan Green AGP Card
    # Brushed steel I/O bracket, dark emerald PCB with tiny black VRAM ICs at
    # lower-left, crisp metallic silver heatsink + round black fan upper-right.
    # --------------------------------------------------------------------------
    "gpu_16mb": (
        [
            "................",
            ".........ooo....",
            "........oLLGo...",
            ".......oLSSSLo..",
            "......oLSdDdSLo.",
            ".....oLSDdWdDLo.",
            "....oLGLSdDdSDo.",
            "...oLGgGLSSSLo..",
            ".ooLGdGGdGGGDo..",
            "oBSBoGdGGgGDoYo.",
            ".ooBSoGGdGDoKpo.",
            "...oBSoGGDoYpo..",
            "....oBSoDoKpo...",
            ".....oBSBooo....",
            "......oBo.......",
            ".......oo.......",
        ],
        {
            "o": "#15211c",  # deep dark forest-slate outline
            "S": "#d4e0eb",  # bright brushed aluminum heatsink & bracket
            "W": "#f2f8ff",  # fan center hub highlight
            "B": "#7c8b9c",  # shaded steel I/O bracket
            "D": "#2e3742",  # dark spinning fan cavity
            "d": "#1a2026",  # deep black VRAM chips & fan ring
            "L": "#4da866",  # top-lit green PCB edge
            "G": "#266e3f",  # classic dark emerald PCB
            "g": "#1a4f2d",  # shaded emerald PCB
            "Y": "#ffe275",  # bright gold AGP pin tooth
            "K": "#e0aa2b",  # mid gold AGP pin tooth
            "p": "#966316",  # shaded gold AGP pin shadow
        },
    ),

    # --------------------------------------------------------------------------
    # 3. GPU 1GB — Dual-Fan Crimson Gaming Card
    # Matte gunmetal full shroud, brushed steel bracket, TWO bold recessed
    # circular fans with glowing crimson hubs + crimson gaming trim, gold PCIe.
    # --------------------------------------------------------------------------
    "gpu_1gb": (
        [
            "................",
            ".........ooo....",
            "........oLLMo...",
            ".......oLMMRRMo.",
            "......oLMdddMMo.",
            ".....oLMdRdDMDo.",
            "....oLMMdddMDo..",
            "...oLMMdddMDo...",
            ".ooLMMdRdDMDoYo.",
            "oBSBoMMdddDoKpo.",
            ".ooBSoRRMDoYpo..",
            "...oBSoMDoKpo...",
            "....oBSoDooo....",
            ".....oBSo.......",
            "......oo........",
            "................",
        ],
        {
            "o": "#141721",  # deep slate-indigo outline
            "S": "#d6e0eb",  # bright steel bracket specular
            "B": "#7b8799",  # mid steel I/O bracket
            "L": "#7d8ba1",  # top-lit chamfered gunmetal ridge
            "M": "#535e70",  # crisp mid gunmetal shroud plate
            "D": "#323947",  # shaded lower shroud bevel
            "d": "#171b24",  # deep recessed circular fan well
            "R": "#f04137",  # glowing crimson fan hub & gaming trim
            "Y": "#ffe275",  # bright gold PCIe tooth
            "K": "#e0aa2b",  # mid gold PCIe connector
            "p": "#966316",  # shaded gold PCIe pin
        },
    ),

    # --------------------------------------------------------------------------
    # 4. GPU 8GB — Triple-Fan Cyan Flagship Card
    # Extended titanium-gunmetal shroud, glowing electric-cyan RGB spine along
    # top-left, THREE evenly spaced circular dark fans with silver-cyan hubs!
    # --------------------------------------------------------------------------
    "gpu_8gb": (
        [
            "................",
            "..........ooo...",
            ".........oCWLo..",
            "........oCMdMMo.",
            ".......oCMdSdMMo",
            "......oCMMdMdMDo",
            ".....oCMdMMMdDo.",
            "....oCMdSdMMDo..",
            "...oCMMdMMMDoYo.",
            ".ooCCMdMMMDoKpo.",
            "oBSBMdSdMDoYpo..",
            ".ooBSMdMDoKpo...",
            "...oBSMDoKpo....",
            "....oBSBooo.....",
            ".....oBo........",
            "......oo........",
        ],
        {
            "o": "#131924",  # deep cool midnight-steel outline
            "W": "#e0ffff",  # brightest cyan RGB corner highlight
            "C": "#42dbff",  # glowing electric-cyan RGB spine
            "L": "#a1b3c9",  # bright titanium top corner bevel
            "S": "#d4e8f7",  # bright silver-cyan fan hub & bracket
            "B": "#758599",  # mid steel I/O bracket
            "M": "#5a687d",  # sleek high-contrast titanium shroud
            "D": "#333d4f",  # shaded shroud underside
            "d": "#161b24",  # deep dark recessed triple-fan wells
            "Y": "#ffe275",  # bright gold PCIe contact
            "K": "#e0aa2b",  # mid gold PCIe edge
            "p": "#946216",  # shaded gold PCIe pin
        },
    ),

    # --------------------------------------------------------------------------
    # 5. FRIED GPU — Charred Smoking Card
    # Scorched dark soot-brown dual-fan GPU with smoldering orange-gold ember
    # cores in both melted fan craters and two soft curling gray smoke wisps.
    # --------------------------------------------------------------------------
    "fried_gpu": (
        [
            ".....t..........",
            "......s...ooo...",
            "....t.t..oAAMo..",
            ".....s..oAMddMo.",
            "....t.ooAMdEFMo.",
            "......oAMddEDMo.",
            ".....oAMddMMDo..",
            "....oAMdEFMDo...",
            ".oo.oAMdEDMDoo..",
            "oBBoAMddMMDoao..",
            ".ooBBoAMMDoapo..",
            "...oBBoMDoapo...",
            "....oBBoDooo....",
            ".....oBBo.......",
            "......oo........",
            "................",
        ],
        {
            "o": "#1a1312",  # deep charred soot outline
            "s": "#aeb6c4",  # bright curling gray smoke puff
            "t": "#6f7785",  # soft mid-gray smoke tail
            "A": "#6b554b",  # scorched ash-brown highlight
            "M": "#47342e",  # charred dark brown shroud
            "D": "#2b1f1c",  # deep burnt soot shadow
            "B": "#574a45",  # soot-stained warped bracket
            "d": "#1a110f",  # blackened melted fan crater
            "E": "#eb5e17",  # glowing molten orange ember
            "F": "#ffd65c",  # bright white-hot ember spark
            "a": "#94632c",  # tarnished scorched copper pin
            "p": "#593b1a",  # burnt dark brown PCIe pin
        },
    ),

    # --------------------------------------------------------------------------
    # 6. FRONTIER AGI CORE — Gilded-Obsidian Flagship AI GPU
    # Unmistakable diagonal GPU form factor: obsidian-indigo monolithic shroud,
    # ornate gleaming gold corner trim & bracket, centered cyan-violet AI core!
    # --------------------------------------------------------------------------
    "frontier_core": (
        [
            "................",
            ".........ooo....",
            "........oYGGo...",
            ".......oYDDGGo..",
            "......oGDDvDDGo.",
            ".....oGDDvVDGDo.",
            "....oGDDvCWCDDo.",
            "...oGDDvVWCvDDo.",
            ".ooGDDDvVCvDDo..",
            "oYGGoDDvDDGDoYo.",
            ".ooGGDoDDDDoKpo.",
            "...oGGDoDDoYpo..",
            "....oGGDoDoKpo..",
            ".....oGGKooo....",
            "......oGo.......",
            ".......oo.......",
        ],
        {
            "o": "#120f21",  # deep cosmic obsidian outline
            "D": "#231e3d",  # monolithic dark obsidian-indigo shroud
            "Y": "#fff199",  # gleaming specular royal gold
            "G": "#e3ad36",  # ornate gilded gold trim & bracket
            "K": "#c48c21",  # warm mid gold trim & pin
            "p": "#8a5a14",  # shaded antique gold pin
            "W": "#ebffff",  # blazing white-cyan AI core center
            "C": "#4ae8ff",  # electric cyan core plasma
            "V": "#9c6ef5",  # radiant violet neural energy (g=110)
            "v": "#553b99",  # deep indigo-violet aura & circuit trace
        },
    ),

    # --------------------------------------------------------------------------
    # 7. CPU NODE — Server Processor Package
    # Front-facing square emerald-green PCB substrate with gold pin-1 corner
    # index mark, recessed dark IHS rim, and raised notched brushed-silver IHS.
    # --------------------------------------------------------------------------
    "cpu_node": (
        [
            "................",
            ".oooooooooooooo.",
            ".ohGGGGGGGGGGho.",
            ".oGgddddddddGgo.",
            ".oGddWWWWWLLddo.",
            ".oGdLWWWWWLLdgo.",
            ".oGdLWWWWLLSdgo.",
            ".oGdLWWWLLSSdgo.",
            ".oGdLWWLLSSMdgo.",
            ".oGdLWLLSSMMdgo.",
            ".oGdLLSSMMMMdgo.",
            ".oGddSSMMMMMddo.",
            ".oGYddddddddGdo.",
            ".oGggggggggdddo.",
            ".oooooooooooooo.",
            "................",
        ],
        {
            "o": "#12261c",  # deep dark PCB green outline
            "h": "#52b570",  # top-lit green substrate corner highlight
            "L": "#dbe6f0",  # bright brushed nickel IHS face
            "G": "#2b7a4b",  # classic emerald CPU substrate
            "g": "#1c5433",  # shaded green substrate
            "d": "#253830",  # deep recessed shadow rim around IHS
            "Y": "#f5c842",  # iconic gold pin-1 corner triangle
            "W": "#f5faff",  # bright top-left nickel IHS specular
            "S": "#a6b5c4",  # mid brushed nickel IHS
            "M": "#768594",  # shaded bottom-right IHS bevel
        },
    ),

    # --------------------------------------------------------------------------
    # 8. RAM MODULE — Diagonal DIMM Memory Stick
    # Slender diagonal emerald PCB with 4 crisp beveled charcoal DRAM IC chips,
    # corner latch notches, and continuous gleaming gold DIMM pins w/ key notch.
    # --------------------------------------------------------------------------
    "ram_module": (
        [
            "................",
            "...........oo...",
            "..........oLLo..",
            ".........oLbdLo.",
            "........oLGddGo.",
            ".......oLbGGdGo.",
            "......oLGdGGGo..",
            ".....oLbddGGoYo.",
            "....oLGGdGGDoPo.",
            "...oLbGGGGDoYo..",
            "..oLGddGGDoPo...",
            ".oLGGdGGDoo.....",
            ".oGGGGGDoYo.....",
            "..oGGGDoPo......",
            "...oGooYo.......",
            "....oooo........",
        ],
        {
            "o": "#132418",  # deep dark green-charcoal outline
            "L": "#58ba6d",  # top-lit green PCB edge
            "G": "#2a7843",  # classic emerald DRAM PCB
            "D": "#1b522d",  # shaded underside PCB
            "d": "#1d232b",  # dark rectangular DRAM IC chips
            "b": "#475361",  # top-left bevel sheen on each DRAM IC
            "Y": "#ffe275",  # bright gold DIMM contact teeth
            "P": "#c48c21",  # alternating antique gold DIMM tooth
        },
    ),

    # --------------------------------------------------------------------------
    # 9. SILICON WAFER — Iridescent Photolithography Wafer
    # Circular semiconductor wafer with crisp checkerboard micro-die grid,
    # upper-right white-cyan glare, and pastel cyan-mint-lavender iridescence.
    # --------------------------------------------------------------------------
    "silicon_wafer": (
        [
            "................",
            ".....oooooo.....",
            "...ooPVccCcoo...",
            "..oVcCcCMCWCPo..",
            ".oPcCMCMWWWMCPo.",
            ".oCaMCMCMWMCMPo.",
            ".ocCMCaCMCMCVpo.",
            ".oCMCaCcCaCVPpo.",
            ".ocCaCcCVcVPpPo.",
            ".oVcCVcVPVPpVpo.",
            ".oPVcVPVPpVPppo.",
            "..oPpVPpVPpppo..",
            "...ooPppppPoo...",
            ".....oooooo.....",
            "................",
            "................",
        ],
        {
            "o": "#252b42",  # deep cool slate-indigo wafer rim
            "W": "#f7ffff",  # crisp upper-right specular starburst glare
            "C": "#9ef2ff",  # bright sky-cyan die tile
            "c": "#6bbde0",  # mid cool-blue die grid line
            "M": "#9af5db",  # iridescent mint-aqua die tile
            "a": "#7aaad4",  # cool steel-blue die separator
            "V": "#b09ef2",  # soft pastel lavender die tile
            "P": "#d99ec9",  # iridescent rose-lilac die (g=158, 0 magenta)
            "p": "#886ba8",  # shaded plum-violet rim die
        },
    ),

    # --------------------------------------------------------------------------
    # 10. SINGULARITY SILICON — Void-Cosmos Singularity Wafer
    # Circular dark event-horizon wafer matching silicon_wafer silhouette, with
    # a sleek cyan-violet accretion ring around a dark void core & star glints.
    # --------------------------------------------------------------------------
    "singularity_silicon": (
        [
            "................",
            ".....oooooo.....",
            "...ooVCvvPVoo...",
            "..oVCdddWddVPo..",
            ".oVCdddvdWddPPo.",
            ".oCDddvCVvdddPo.",
            ".oDdWCCKKVvddVo.",
            ".oDddCKKKVdddCo.",
            ".oDddvCVVCddCWo.",
            ".oPddWdvvvddCWo.",
            ".oPPddddvdddCCo.",
            "..oPPDddddCCCo..",
            "...ooVCCCCVoo...",
            ".....oooooo.....",
            "................",
            "................",
        ],
        {
            "o": "#0e0b1c",  # deep cosmic void outline
            "K": "#070512",  # pitch-black singularity center
            "d": "#1a1336",  # dark cosmic nebula disk
            "D": "#2d2159",  # deep cosmic indigo
            "v": "#5a3aa8",  # swirling rich violet band
            "V": "#9e6ef5",  # luminous violet accretion glow (g=110)
            "P": "#c484eb",  # bright lilac plasma edge (g=132, 0 magenta)
            "C": "#4ae6ff",  # electric cyan cosmic arc
            "W": "#ebffff",  # blazing white-cyan starlight & ring glint
        },
    ),

    # --------------------------------------------------------------------------
    # 11. SAFETY CHIP — White Ceramic Alignment IC with Golden Shield
    # Crisp ivory-white square ceramic QFP chip with 12 solidly attached sage-
    # silver metallic leads (3 per side) and an embossed gleaming golden shield.
    # --------------------------------------------------------------------------
    "safety_chip": (
        [
            "................",
            "....q..q..q.....",
            "....p..p..p.....",
            "...ooooooooo....",
            ".qpWWWWWWWSSpq..",
            "..oWWEYYYGSMo...",
            "..oWWEYYYGSMo...",
            ".qpWWGYYGgSMpq..",
            "..oWWWGYYgSMo...",
            "..oWWWSgSSSMo...",
            ".qpWWSSSSSSMpq..",
            "..oSSMMMMMMMo...",
            "...ooooooooo....",
            "....p..p..p.....",
            "....q..q..q.....",
            "................",
        ],
        {
            "o": "#303842",  # clean slate-graphite ceramic outline
            "q": "#c5d4ba",  # bright metallic silver-sage pin tip
            "p": "#7b8c73",  # soldered metallic IC lead pin base
            "W": "#f7fafc",  # bright pure ivory-white ceramic
            "S": "#d5dde6",  # mid ceramic body
            "M": "#a3aebd",  # bottom-right ceramic bevel shadow
            "E": "#fff7b8",  # specular highlight on golden shield
            "Y": "#ffd447",  # bright gleaming gold shield
            "G": "#d9981e",  # rich alignment gold midtone
            "g": "#996012",  # shaded bronze-gold shield rim
        },
    ),

    # --------------------------------------------------------------------------
    # 12. NEURAL COPILOT — Sleek Silver-White BCI Headband
    # Ergonomic 3/4-view curved pearl-silver neural temple arc with a tilted
    # glowing electric-cyan emitter visor pad on left and rounded ear clasp.
    # --------------------------------------------------------------------------
    "neural_copilot": (
        [
            "................",
            "......ooooo.....",
            "....ooWWWWWoo...",
            "...oWWSSSSSSMo..",
            "..oWWCCCSSSSMMo.",
            "..oWCEWECSMMoMo.",
            ".oWSCEEECSCo.oMo",
            ".oSSCECCSSo..oMo",
            ".oSSCCCCMo...oMo",
            ".oSSMMMSo...oDMo",
            ".oSMMMMo...oDSMo",
            "..oSMMo....oDSo.",
            "..oMMo......oo..",
            "...oo...........",
            "................",
            "................",
        ],
        {
            "o": "#1a2330",  # cool titanium-navy outline
            "W": "#f2f8ff",  # gleaming pearl-white top specular
            "S": "#c2d1e0",  # polished brushed silver body
            "M": "#7e90a3",  # mid shaded titanium
            "D": "#4e5d6e",  # dark underside shadow
            "C": "#24b5e6",  # deep glowing cyan bezel & inner trim
            "E": "#6ef2ff",  # bright electric-cyan neural pad
        },
    ),

    # --------------------------------------------------------------------------
    # 13. MAGIC SMOKE — Glass Alchemical Flask of Swirling Violet-Cyan Smoke
    # Terracotta cork stopper, slim flared glass neck, plump round glass flask
    # glowing with swirling luminescent violet, lavender, and electric-cyan smoke.
    # --------------------------------------------------------------------------
    "magic_smoke": (
        [
            "................",
            ".....oooooo.....",
            ".....oKkkko.....",
            "....ooKkkkoo....",
            "....oBWWGBBo....",
            ".....oBWGBo.....",
            "....ooBWWBoo....",
            "...oBWvVVvBGo...",
            "..oBWWVVCCvBGo..",
            "..oBWvVCCWvvGo..",
            "..oBvvVCLCVvGo..",
            "..oBvVVvVVCCGo..",
            "...oGvvCCLvGo...",
            "....oGGvvGGo....",
            ".....oooooo.....",
            "................",
        ],
        {
            "o": "#1f2538",  # deep midnight-glass outline
            "K": "#d17e47",  # bright warm terracotta cork highlight
            "k": "#8c4824",  # shaded wooden cork stopper
            "W": "#edfaff",  # crisp glass glint & luminous core smoke
            "B": "#a3c9e0",  # bright sky-tinted glass rim
            "G": "#5d7c99",  # shaded blue-gray glass wall
            "v": "#4a328a",  # deep mystical indigo smoke
            "V": "#9b6df2",  # glowing lavender-violet smoke (g=109)
            "L": "#d4a6ff",  # soft luminous lilac wisp (g=166)
            "C": "#5ce8ff",  # glowing electric-cyan magic smoke
        },
    ),
}


def write_json_no_bom(path: str, data: object) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    text = json.dumps(data, indent=2) + "\n"
    with open(path, "w", encoding="utf-8", newline="\n") as f:
        f.write(text)


def write_item_model_and_wrapper(item_id: str) -> tuple[str, str]:
    # 1. Create/overwrite models/item/<id>_gui.json
    model_path = os.path.join(MODEL_DIR, f"{item_id}_gui.json")
    model_doc = {
        "parent": "minecraft:item/generated",
        "textures": {
            "layer0": f"tomyen:item/{item_id}_gui",
        },
    }
    write_json_no_bom(model_path, model_doc)

    # 2. Idempotently wrap items/<id>.json root "model"
    item_path = os.path.join(ITEMS_DIR, f"{item_id}.json")
    with open(item_path, "r", encoding="utf-8-sig") as f:
        doc = json.load(f)

    root_model = doc["model"]
    if (
        isinstance(root_model, dict)
        and root_model.get("type") == "minecraft:select"
        and root_model.get("property") == "minecraft:display_context"
        and "fallback" in root_model
    ):
        original_fallback = root_model["fallback"]
    else:
        original_fallback = root_model

    # Preserve any top-level sibling keys while replacing "model"
    doc["model"] = {
        "type": "minecraft:select",
        "property": "minecraft:display_context",
        "cases": [
            {
                "when": ["gui", "ground", "fixed"],
                "model": {
                    "type": "minecraft:model",
                    "model": f"tomyen:item/{item_id}_gui",
                },
            }
        ],
        "fallback": original_fallback,
    }
    write_json_no_bom(item_path, doc)
    return (model_path, item_path)


def audit_json_file(path: str) -> list[str]:
    issues: list[str] = []
    with open(path, "rb") as f:
        raw = f.read()
    if raw.startswith(b"\xef\xbb\xbf"):
        issues.append(f"{path}: contains UTF-8 BOM")
    try:
        json.loads(raw.decode("utf-8"))
    except Exception as exc:
        issues.append(f"{path}: JSON parse error: {exc}")
    return issues


def build_contact_sheet(
    rendered: list[tuple[str, list[tuple[int, int, int, int]]]],
    out_path: str,
    scale: int = 12,
    cols: int = 5,
) -> None:
    """Create a crisp 5x3 upscaled contact sheet matching Sheet 7 layout."""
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

    rendered: list[tuple[str, list[tuple[int, int, int, int]]]] = []
    all_issues: list[str] = []

    for item_id in ITEM_IDS:
        grid, palette = SPRITES[item_id]
        pixels = render_grid(grid, palette)
        issues = audit_sprite(item_id, pixels)
        all_issues.extend(issues)

        png_path = os.path.join(TEX_DIR, f"{item_id}_gui.png")
        write_png(png_path, 16, 16, pixels)
        dims = read_png_dims(png_path)
        if dims != (16, 16):
            all_issues.append(f"{item_id}: bad PNG dimensions {dims}")

        model_path, item_path = write_item_model_and_wrapper(item_id)
        all_issues.extend(audit_json_file(model_path))
        all_issues.extend(audit_json_file(item_path))

        rendered.append((item_id, pixels))
        opaque = sum(1 for p in pixels if p[3] > 0)
        print(f"Baked {item_id}: {png_path} ({dims[0]}x{dims[1]}, {opaque}/256 opaque px)")

    if contact_path:
        build_contact_sheet(rendered, contact_path, scale=12, cols=5)
        print(f"Wrote contact sheet: {contact_path}")

    if all_issues:
        print("AUDIT ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print(
        f"All {len(rendered)} compute GUI sprites & {len(rendered) * 2} JSONs "
        "passed audit cleanly (16x16, 0 holes, 0 magenta, 0 BOMs)."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
