#!/usr/bin/env python3
"""Generate 14 crisp 16x16 Mojang Jappa-style GUI inventory sprites for TOMYEN
Tech & Ranged Fusion 3D weapons (Batch B).

Pure Python 3 (standard library only: collections, os, struct, sys, zlib) so it
runs deterministically in any environment without external packages.

Usage:
    python tools/sprites/build_arsenal_gui_sprites_b.py [--contact-sheet PATH]
"""

import collections
import os
import struct
import sys
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
REPO = os.path.dirname(os.path.dirname(HERE))
OUT_DIR = os.path.join(REPO, "src", "main", "resources", "assets", "tomyen", "textures", "item")

CLEAR = (0, 0, 0, 0)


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
    if opaque < 60:
        issues.append(f"{name}: too sparse ({opaque} opaque pixels)")
    return issues


# ==============================================================================
# Sprite Definitions (16x16 Mojang Jappa style: top-left light, value outlines)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # 1. Cryo-Foam Cannon:
    # Frosty white-silver diagonal cannon with top-mounted banded cyan cryo tank,
    # glowing cyan side gauge, underslung silver drum, and angled stock/grip.
    "cryo_foam_cannon_gui": (
        [
            "...........ooo..",
            "..........oWWLo.",
            ".....oo..oWSDWo.",
            "....oCIooWSSWBo.",
            "...oICcIWSSBDo..",
            "..oICcCoWSBDo...",
            "..oCcIMoWCBBo...",
            "...oCMMoWCBBo...",
            "...oWWSSWSBLoo..",
            "..oWLCSSSBBSDo..",
            ".oWLSDooWBBSDo..",
            ".oWLDDo.oBBDoo..",
            ".oSBDo..oSDo....",
            "..ooo....oo.....",
            "................",
            "................",
        ],
        {
            "o": "#1b2636",  # deep frosty slate outline
            "W": "#ffffff",  # pure frost-white specular
            "L": "#d9ebfa",  # icy pearl white
            "S": "#a7c1d9",  # cool silver mid
            "B": "#6e89a6",  # shaded steel-blue
            "D": "#425873",  # deep gunmetal shadow / bore
            "I": "#d1fbff",  # frozen cyan-white tank band
            "C": "#62e8ff",  # bright cryo cyan glow
            "c": "#2bb5e0",  # mid cryo liquid cyan
            "M": "#1876a3",  # deep cryo shadow
        },
    ),
    # 2. Anchor Cannon:
    # Oak naval gun carriage and dark riveted iron barrel angled up-right,
    # with a heavy curved steel ship's anchor fluke protruding from the muzzle.
    "anchor_cannon_gui": (
        [
            ".......oooo.....",
            "......oAAALoo...",
            ".......oo.oALo..",
            "..........oAALo.",
            "......ooo.oLMALo",
            ".....oLMDoALoALo",
            "....oLMDRALooALo",
            "...oLMDDDoo.oALo",
            "..oDMDRDDo...oo.",
            ".oMDLMDWKo......",
            "..oDRDWWKwo.....",
            "..oDWKWDKwo.....",
            "..oWWKWWKwo.....",
            "...oWKWWwo......",
            "....ooooo.......",
            "................",
        ],
        {
            "o": "#1c191d",  # dark iron-charcoal outline
            "A": "#ebf0f5",  # bright anchor steel edge
            "L": "#aeb6c2",  # light forged steel
            "M": "#757c87",  # mid cast iron
            "R": "#9096a1",  # raised iron barrel band
            "D": "#454952",  # dark iron shadow
            "W": "#c48b4d",  # lit oak carriage highlight
            "K": "#915d2c",  # warm oak mid
            "w": "#5e3819",  # deep shaded oak
        },
    ),
    # 3. Smart-Lock Swarm Pod:
    # Isometric olive-drab military launcher box with top green-lens optic scope,
    # side latch plate, and a crisp 3x3 grid of crimson missile nosecones.
    "smart_lock_swarm_pod_gui": (
        [
            "......oooo......",
            ".....oGGLMo.....",
            "....odGgMLMoo...",
            "....oGGMMHLLMo..",
            "..ooHHLLLLLMMo..",
            ".oHHLLLLLLMMDo..",
            ".oMMddddddMDDo..",
            ".oMdRdRdRdMDMo..",
            ".oMdddddddMLMo..",
            ".oMdRdRdRdMDMo..",
            ".oMdddddddMDDo..",
            ".oMdRdRdRdMDDo..",
            ".oMdddddddMDo...",
            "..oMMMMMMMDoo...",
            "...oooooooo.....",
            "................",
        ],
        {
            "o": "#1a2114",  # dark olive-black outline
            "H": "#b4c977",  # bright top bevel olive
            "L": "#8da355",  # lit olive-drab top
            "M": "#667a3b",  # mid military olive
            "D": "#425225",  # shaded olive flank
            "d": "#232920",  # dark recessed missile bay
            "R": "#ff4a40",  # bright crimson warhead tip
            "G": "#7bf542",  # glowing targeting optic lime
            "g": "#37a626",  # shaded optic green
        },
    ),
    # 4. Tesla Arc Welder:
    # Steel rear housing with copper wire loop and pistol grip, ribbed bright
    # copper coils, and twin curved steel pincer prongs crackling with cyan arc.
    "tesla_arc_welder_gui": (
        [
            ".........oooo...",
            "........oSWWSo..",
            ".......oSMooCo..",
            ".......oMCoCECo.",
            "......oPPpccCo..",
            ".....oPPpkpoMoo.",
            "....oPPpkpkSMSSo",
            "..ooSppkpkpSMMo.",
            ".oPpSSMMppMooo..",
            ".oSWSMMMDo......",
            "..oSMMDo........",
            "..oMDpPo........",
            "...ooPpko.......",
            ".....oPko.......",
            "......oo........",
            "................",
        ],
        {
            "o": "#1c1b24",  # dark iron-slate outline
            "W": "#eef4fa",  # bright steel specular
            "S": "#adb7c4",  # brushed steel highlight
            "M": "#727b87",  # mid gunmetal
            "D": "#444a54",  # shaded steel
            "P": "#f7984d",  # bright copper coil highlight
            "p": "#cc6024",  # rich copper mid
            "k": "#7d3516",  # deep coil groove shadow
            "E": "#ffffff",  # white-hot arc core
            "C": "#6ef5ff",  # crackling electric cyan
            "c": "#249ec7",  # softer arc glow
        },
    ),
    # 5. Bass Cannon:
    # Oak carriage and dark iron rear breech flaring into a huge polished brass
    # gramophone horn mouth with double curved cyan sonic waves floating outside.
    "bass_cannon_gui": (
        [
            ".......ooo....c.",
            "......oYYGo..c.C",
            ".....oYGGbgo.C.C",
            "....oYYGbdbgoC.C",
            "....oYGGbdGGo..c",
            "....oGGgGbbGgo..",
            "...oSMGGgGGgo...",
            "..oSMMGGggoo....",
            ".oDSMMDMoo......",
            ".oDMDDWWKo......",
            "..oDDWWKwo......",
            "..oWWKDKwo......",
            "..oWWKWWwo......",
            "...oWKWWwo......",
            "....ooooo.......",
            "................",
        ],
        {
            "o": "#211914",  # warm bronze-charcoal outline
            "Y": "#fff29c",  # bright brass specular
            "G": "#ebb938",  # rich polished brass
            "g": "#b57d1d",  # shaded antique bronze
            "b": "#734812",  # dark bell inner rim
            "d": "#3d220a",  # deepest bell throat
            "S": "#99a0ab",  # steel breech highlight
            "M": "#646973",  # dark iron barrel
            "D": "#3c4047",  # iron shadow / axle
            "W": "#c48a4b",  # oak carriage highlight
            "K": "#8f5b29",  # oak mid
            "w": "#5c3616",  # shaded oak
            "C": "#6ef4ff",  # bright cyan sonic wave
            "c": "#27a5d4",  # softer aqua wave tail
        },
    ),
    # 6. Apothecary Injector:
    # Brass-and-wood syringe gun with T-plunger, glowing emerald glass chamber,
    # corked tilted green elixir vial mounted on top, and razor silver needle.
    "apothecary_injector_gui": (
        [
            "..............oW",
            "..oo.........oWS",
            ".oKKo.......oWSo",
            ".oKIoo.....oYGoo",
            "..oWEEoo..oYGEgo",
            "..oWEeeooYGEego.",
            "..oEevEoYGEego..",
            "...oeeGoYGEgo...",
            "....ooGYGGgo....",
            "..ooooYGGgo.....",
            ".oYGooYGwko.....",
            "..oYGGgowko.....",
            "...oGgo.owko....",
            "....oo...owko...",
            "..........oo....",
            "................",
        ],
        {
            "o": "#211a17",  # dark bronze-umber outline
            "W": "#ffffff",  # needle & glass specular
            "S": "#b8c6d4",  # gleaming needle steel
            "I": "#cdeeff",  # pale vial glass rim
            "K": "#b57a43",  # bottle cork wood
            "E": "#96ff5e",  # bright bubbling lime elixir
            "e": "#40cc33",  # vivid emerald potion
            "v": "#1d7a25",  # deep bottle shadow green
            "Y": "#fce283",  # bright brass highlight
            "G": "#d6a133",  # warm apothecary brass
            "g": "#8f6019",  # shaded bronze
            "w": "#9c6232",  # warm wood grip
            "k": "#613819",  # dark wood shadow
        },
    ),
    # 7. Platform Foam Gun:
    # Industrial safety-yellow & charcoal spray gun with underslung amber foam
    # jar, thin dark metal wand, puffy creamy foam glob and falling foam drip.
    "platform_foam_gun_gui": (
        [
            "...........ooo..",
            "..........oFFfo.",
            ".........oFFffto",
            "........oSDffto.",
            ".......oSDDooo..",
            "......oSDDo..oo.",
            "...oooSDDo..ofto",
            "..oDDSSDo....oo.",
            ".oDYYySDoo......",
            ".oYYyyDWWoo.....",
            ".oYyyDDFyyAo....",
            ".oYYDo.oyyyAo...",
            "..oYyo..oyAAo...",
            "..oYyo...ooo....",
            "...oo...........",
            "................",
        ],
        {
            "o": "#1a1c21",  # industrial charcoal outline
            "F": "#fffbe6",  # bright puffy cream foam
            "f": "#f2dfa6",  # warm butter-cream foam
            "t": "#c4a76a",  # shaded foam underside
            "W": "#e8f0f5",  # glass jar rim highlight
            "Y": "#ffe24a",  # safety-yellow highlight
            "y": "#e6a419",  # rich industrial yellow / amber
            "A": "#a6660e",  # deep amber shadow
            "S": "#7c8491",  # lit gunmetal wand
            "D": "#41464f",  # matte charcoal housing/grip
        },
    ),
    # 8. Siphon Beam:
    # Brass-trimmed wood & iron energy rifle with glowing cyan rear tube loop,
    # luminous turquoise plasma cylinder, copper under-rail, and dark emitter.
    "siphon_beam_gui": (
        [
            "...........ooo..",
            "..........oSMDo.",
            ".........oYGMDo.",
            "........oWCGMDo.",
            ".......oWCCcGoo.",
            "......oWCCctPGo.",
            ".....oWCCctPpo..",
            "..oooYGCctPpo...",
            ".oCCGYGgtPpo....",
            ".oCcCMGwko......",
            "..ooDMGwko......",
            ".oSMwkoMwko.....",
            ".oDwkko.oMko....",
            "..oDko...oo.....",
            "...oo...........",
            "................",
        ],
        {
            "o": "#181c21",  # deep slate outline
            "W": "#dbffff",  # plasma glass specular streak
            "C": "#66f5eb",  # glowing aqua-cyan plasma
            "c": "#22b5b8",  # rich turquoise core
            "t": "#126b78",  # deep teal glass shadow
            "Y": "#fae078",  # bright brass collar
            "G": "#cf9a2b",  # antique brass mid
            "g": "#8a5e18",  # shaded brass
            "P": "#db793b",  # lit copper under-rail
            "p": "#96461d",  # shaded copper
            "S": "#99a3b0",  # steel muzzle highlight
            "M": "#616975",  # gunmetal mid
            "D": "#383d45",  # dark iron shadow
            "w": "#8f5f35",  # wooden stock mid
            "k": "#59381c",  # dark wood shadow
        },
    ),
    # 9. Turret Briefcase:
    # Front-facing gunmetal tactical steel briefcase with top handle, vertical
    # ribs, dual golden toggle clasps, and glowing crimson status LED.
    "turret_briefcase_gui": (
        [
            "................",
            ".....oooooo.....",
            "....oLMMMMDo....",
            "..ooLoooddoLoo..",
            ".oLDGLLLLLLGDDo.",
            ".oMDMMMMMMMMDDo.",
            ".oMDMMMMMMPRdDo.",
            ".oMDMMMMMMrrDDo.",
            ".oDGYddddddYGDo.",
            ".oDGGDDDDDDGGDo.",
            ".oMDMMMMMMMMDDo.",
            ".oMDDDDDDDDDDDo.",
            ".oDddddddddddDo.",
            "..oooooooooooo..",
            "................",
            "................",
        ],
        {
            "o": "#15181e",  # deep obsidian-steel outline
            "L": "#9aa4b0",  # crisp top bevel steel
            "M": "#69717d",  # gunmetal casing mid
            "D": "#474d57",  # shaded gunmetal / ribs
            "d": "#2b2f36",  # deep seam & bottom shadow
            "Y": "#ffe57a",  # bright brass clasp top
            "G": "#cc9323",  # rich golden latch
            "P": "#ffc7c7",  # specular glass dot on LED
            "R": "#ff4d4d",  # hot crimson LED core
            "r": "#c9181e",  # glowing red LED ring
        },
    ),
    # 10. Chum Cannon:
    # Wooden forked fish-tail stock, riveted iron barrel + round drum magazine,
    # draped green kelp collar, and cerulean-teal fish head bursting from muzzle.
    "chum_cannon_gui": (
        [
            "..........oooo..",
            ".........oFFFBoo",
            "........oFFBoBBo",
            ".......oGFBBBBbo",
            "......oSGGwBBbo.",
            ".....oSMMGgGoo..",
            "....oSMMDMGgGo..",
            "...oWSMMDMSDo...",
            "..oWWwMDDMDoo...",
            ".oWWwwkDSMDoo...",
            ".oWwwwkkDDoo....",
            "..oowwwkko......",
            "....owwko.......",
            ".....ooo........",
            "................",
            "................",
        ],
        {
            "o": "#1c1d1e",  # dark ink outline / fish eye
            "F": "#98dce8",  # bright teal fish dorsal highlight
            "B": "#4d97ad",  # cerulean cod mid
            "b": "#2d6478",  # shaded fish belly
            "G": "#5ca848",  # lit sea-kelp green
            "g": "#2f6b2c",  # deep wet kelp shadow
            "S": "#c7cfd9",  # iron barrel specular
            "M": "#848e99",  # riveted steel mid
            "D": "#4f5761",  # shaded iron / drum
            "W": "#cf9555",  # lit oak fish-tail fin
            "w": "#996430",  # warm wood mid
            "k": "#613b1a",  # dark carved wood
        },
    ),
    # 11. Harpoon Hookshot:
    # Carved oak stock & grip, gold-inlaid steel launcher with underslung winch
    # spool, and gleaming silver-and-gold double-barbed harpoon head.
    "harpoon_hookshot_gui": (
        [
            "............ooo.",
            "........ooooWSo.",
            ".......oYGGWWSo.",
            ".........ooSWSo.",
            ".......ooSMGYGo.",
            "......oSMYGMoGSo",
            ".....oSMYGDo.oGo",
            "....oSMYGMo..oGo",
            "...oSMYGMDMo..oo",
            "..oOSMMDMGYo....",
            ".oSOwMDMGDYo....",
            ".oDwwkoDMDoo....",
            "..oDko.owko.....",
            "...oo...owko....",
            ".........oo.....",
            "................",
        ],
        {
            "o": "#1b1d22",  # dark charcoal outline
            "W": "#ffffff",  # razor spearhead gleam
            "S": "#c4cdd6",  # bright forged steel
            "M": "#7d8694",  # mid launcher steel
            "D": "#4b525c",  # dark iron shadow
            "Y": "#ffe26b",  # bright gold trim highlight
            "G": "#d49b24",  # rich naval gold
            "O": "#c78d4e",  # lit oak stock highlight
            "w": "#94602e",  # warm oak stock
            "k": "#5c3818",  # deep wood shadow
        },
    ),
    # 12. Holy Ray:
    # Angelic pearl-white & radiant-gold retro raygun with stepped golden emitter
    # discs, rear golden fin, curved white/gold grip, and floating golden cross.
    "holy_ray_gui": (
        [
            ".............oo.",
            "............oYYo",
            "....Y.....ooYGgo",
            "...YGY...oYYGggo",
            "....G...oYGGgGoo",
            ".......oWLLgGgo.",
            "......oWWLLgGgo.",
            ".....oWWLGYMgGo.",
            "....oWWLGMLMgo..",
            "..ooWWGLMLGoo...",
            ".oYGWLLMMGGo....",
            "..ooWLLMWYGo....",
            "....ooo.oWYGo...",
            "........oLGgo...",
            ".........ooo....",
            "................",
        ],
        {
            "o": "#24201c",  # warm dark bronze-slate outline
            "W": "#ffffff",  # radiant pearl white
            "L": "#dbe1e8",  # angelic silver-white
            "M": "#9ba5b3",  # soft shaded silver
            "Y": "#fff49c",  # glowing celestial gold
            "G": "#ebb82d",  # rich radiant gold
            "g": "#ab7615",  # warm deep gold shadow
        },
    ),
    # 13. Feather Duster:
    # Bright coral-salmon stylized pistol body with dark back-left accent plume
    # and a fluffy splayed bouquet of dark raven-black feathers at the muzzle.
    "feather_duster_gui": (
        [
            "........oo..oo..",
            ".......oLSooLSo.",
            ".......oSKKSKLo.",
            "........oSLSKKKo",
            ".......oSLKdKSKo",
            "......oHCSKKdSKo",
            ".....oHHCcKKdKo.",
            ".ooo.oHHCcrKKoo.",
            "oLSKoHHCcrro....",
            ".oooHHCcrro.....",
            "..oHHCccroo.....",
            "...oHCcrro......",
            "...oHCcro.......",
            "....oCcro.......",
            ".....ooo........",
            "................",
        ],
        {
            "o": "#141218",  # deep obsidian-mahogany outline
            "L": "#7d88a3",  # crisp blue-slate feather sheen
            "S": "#525b73",  # cool raven feather highlight
            "K": "#323747",  # dark raven feather mid
            "d": "#1e212e",  # deep feather core shadow
            "H": "#ffd4bf",  # bright peach-coral specular
            "C": "#f58669",  # vibrant salmon-coral mid
            "c": "#cc5640",  # warm terracotta coral
            "r": "#8c3226",  # deep coral shadow
        },
    ),
    # 14. Soul Gale:
    # Golden brass circular blower turbine with dark steel intake grate & rear
    # D-handle, tilted glowing soul-cyan cube canister on top, flared steel pipe.
    "soul_gale_gui": (
        [
            "...........ooo..",
            "....ooo...oLLSo.",
            "...oWCCo.oLdSSDo",
            "..oWCCcCoLSSDo..",
            "..oCcWCcCoSDo...",
            "..oCccCttoSDo...",
            "...oCttGYYDo....",
            "....ooYYGGGo....",
            "..oooYGSDSGgo...",
            ".oSDGYGSDDGgSo..",
            ".oSdGYGDDSGgDo..",
            ".oSDGYGGGGGgo...",
            "..ooGYYGGGgo....",
            "...oYGGgSDo.....",
            "....oooooo......",
            "................",
        ],
        {
            "o": "#1a1c22",  # dark charcoal outline
            "W": "#dbffff",  # soul-lantern white-aqua gleam
            "C": "#6ef2ff",  # glowing soul-fire cyan
            "c": "#26b3d9",  # mid soul-blue
            "t": "#156d8c",  # deep soul-teal shadow
            "Y": "#fff280",  # bright brass highlight
            "G": "#ebb826",  # rich golden blower housing
            "g": "#b57d14",  # shaded amber gold
            "L": "#cfd6e0",  # bright flared nozzle steel
            "S": "#8c95a3",  # mid gunmetal steel
            "D": "#4e5561",  # dark iron grate / handle
            "d": "#272b33",  # recessed bore / handle shadow
        },
    ),
}


# Minimal 3x5 uppercase pixel font for contact sheet labels
FONT_3X5: dict[str, list[str]] = {
    "A": [".#.", "#.#", "###", "#.#", "#.#"],
    "B": ["##.", "#.#", "##.", "#.#", "##."],
    "C": [".##", "#..", "#..", "#..", ".##"],
    "D": ["##.", "#.#", "#.#", "#.#", "##."],
    "E": ["###", "#..", "##.", "#..", "###"],
    "F": ["###", "#..", "##.", "#..", "#.."],
    "G": [".##", "#..", "#.#", "#.#", ".##"],
    "H": ["#.#", "#.#", "###", "#.#", "#.#"],
    "I": ["###", ".#.", ".#.", ".#.", "###"],
    "J": ["..#", "..#", "..#", "#.#", ".#."],
    "K": ["#.#", "#.#", "##.", "#.#", "#.#"],
    "L": ["#..", "#..", "#..", "#..", "###"],
    "M": ["#.#", "###", "###", "#.#", "#.#"],
    "N": ["###", "#.#", "#.#", "#.#", "#.#"],
    "O": [".#.", "#.#", "#.#", "#.#", ".#."],
    "P": ["##.", "#.#", "##.", "#..", "#.."],
    "Q": [".#.", "#.#", "#.#", ".##", "..#"],
    "R": ["##.", "#.#", "##.", "#.#", "#.#"],
    "S": [".##", "#..", ".#.", "..#", "##."],
    "T": ["###", ".#.", ".#.", ".#.", ".#."],
    "U": ["#.#", "#.#", "#.#", "#.#", "###"],
    "V": ["#.#", "#.#", "#.#", "#.#", ".#."],
    "W": ["#.#", "#.#", "###", "###", "#.#"],
    "X": ["#.#", "#.#", ".#.", "#.#", "#.#"],
    "Y": ["#.#", "#.#", ".#.", ".#.", ".#."],
    "Z": ["###", "..#", ".#.", "#..", "###"],
    "0": ["###", "#.#", "#.#", "#.#", "###"],
    "1": [".#.", "##.", ".#.", ".#.", "###"],
    "2": ["##.", "..#", ".#.", "#..", "###"],
    "3": ["##.", "..#", ".#.", "..#", "##."],
    "4": ["#.#", "#.#", "###", "..#", "..#"],
    "5": ["###", "#..", "##.", "..#", "##."],
    "6": [".##", "#..", "###", "#.#", "###"],
    "7": ["###", "..#", ".#.", ".#.", ".#."],
    "8": ["###", "#.#", "###", "#.#", "###"],
    "9": ["###", "#.#", "###", "..#", "##."],
    "_": ["...", "...", "...", "...", "###"],
    " ": ["...", "...", "...", "...", "..."],
}


def draw_label(
    canvas: list[tuple[int, int, int, int]],
    w: int,
    h: int,
    text: str,
    x0: int,
    y0: int,
    color: tuple[int, int, int, int],
    scale: int = 2,
) -> None:
    cx = x0
    for ch in text.upper():
        glyph = FONT_3X5.get(ch, FONT_3X5[" "])
        for gy, row in enumerate(glyph):
            for gx, bit in enumerate(row):
                if bit == "#":
                    for sy in range(scale):
                        for sx in range(scale):
                            px = cx + gx * scale + sx
                            py = y0 + gy * scale + sy
                            if 0 <= px < w and 0 <= py < h:
                                canvas[py * w + px] = color
        cx += 4 * scale


def build_contact_sheet(
    rendered: list[tuple[str, list[tuple[int, int, int, int]]]],
    out_path: str,
    scale: int = 12,
    cols: int = 7,
) -> None:
    """Create a crisp 12x upscaled labeled contact sheet on a dark slate checkerboard."""
    rows = (len(rendered) + cols - 1) // cols
    pad = 18
    label_h = 22
    cell = 16 * scale
    w = cols * cell + (cols + 1) * pad
    h = rows * (cell + label_h) + (rows + 1) * pad
    bg_a = (44, 48, 58, 255)
    bg_b = (56, 61, 74, 255)
    border = (26, 29, 36, 255)
    label_color = (224, 232, 245, 255)
    canvas = [border] * (w * h)

    for idx, (name, pixels) in enumerate(rendered):
        col = idx % cols
        row = idx // cols
        ox = pad + col * (cell + pad)
        oy = pad + row * (cell + label_h + pad)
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
        short = name.removesuffix("_gui")
        if len(short) > 18:
            short = short[:18]
        draw_label(canvas, w, h, f"{idx + 1} {short}", ox, oy + cell + 6, label_color, scale=2)

    write_png(out_path, w, h, canvas)


def main() -> int:
    contact_path = None
    if "--contact-sheet" in sys.argv:
        idx = sys.argv.index("--contact-sheet")
        contact_path = sys.argv[idx + 1]

    rendered: list[tuple[str, list[tuple[int, int, int, int]]]] = []
    all_issues: list[str] = []

    for name, (grid, palette) in SPRITES.items():
        pixels = render_grid(grid, palette)
        issues = audit_sprite(name, pixels)
        all_issues.extend(issues)
        out_file = os.path.join(OUT_DIR, f"{name}.png")
        write_png(out_file, 16, 16, pixels)
        rendered.append((name, pixels))
        opaque = sum(1 for p in pixels if p[3] > 0)
        print(f"Wrote {out_file} ({opaque}/256 opaque px)")

    if contact_path:
        build_contact_sheet(rendered, contact_path, scale=12, cols=7)
        print(f"Wrote contact sheet: {contact_path}")

    if all_issues:
        print("AUDIT ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print(f"All {len(rendered)} GUI sprites passed audit cleanly (0 holes, 0 magenta).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
