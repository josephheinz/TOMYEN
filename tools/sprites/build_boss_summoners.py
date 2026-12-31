#!/usr/bin/env python3
"""Generate crisp 16x16 Mojang Jappa-style sprites for the 9 TOMYEN Boss Summoners.

Pure Python 3 (standard library only: struct + zlib) so it runs deterministically
in any environment without external packages.

Usage:
    python tools/sprites/build_boss_summoners.py [--contact-sheet PATH]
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
# Sprite Definitions (16x16 Jappa-style: top-left lighting, hue-shifted outlines)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # 1. Scrap Lure (Tier 1 — The Scrap King):
    # Curved steel crane-hook at top-left gripping a red horseshoe magnet
    # with silver tips, clutching a chunky toothed rusted iron cogwheel below.
    "scrap_lure": (
        [
            ".....ooo........",
            "....oWWMo.......",
            "...oWMoMo.......",
            "...oMo..........",
            "....oMooo.......",
            "....oRRRRo......",
            "...oRRrrRRo.....",
            "...oRrssrRo.....",
            "...oWMoMWMo.....",
            "..ooWMooWMoo....",
            ".oUUuUUUUuUUo...",
            "..oUuMMsMuUo....",
            ".oUUuMssMuUUo...",
            "..oUuuUUuuUo....",
            "...ooUooUoo.....",
            ".....o..o.......",
        ],
        {
            "o": "#221e21",  # dark iron-rust outline
            "W": "#e3ebf2",  # bright steel specular
            "M": "#9aa6b5",  # brushed steel mid
            "s": "#545f6e",  # steel shadow
            "R": "#d93434",  # painted horseshoe magnet red
            "r": "#911c22",  # magnet red shadow
            "U": "#cc6e33",  # bright oxidized rust gear
            "u": "#87401d",  # dark rust shadow
        },
    ),

    # 2. Shale Effigy (Tier 1.5 — The Slag Colossus):
    # Carved chunky oil-shale mini-golem idol with two glowing molten-orange
    # eyes, broad chiseled shoulders, and jagged glowing slag fissure cracks.
    "shale_effigy": (
        [
            "................",
            "....oooooooo....",
            "...oMMddddSSo...",
            "...oMdEYdEYSo...",
            "...oMMddfdSSo...",
            "..ooMMdfddSSoo..",
            ".oMMddffEddSSSo.",
            ".oMdMdfEYfdSSSo.",
            ".oMdMdffEddSSSo.",
            ".oSSdddffddSSSo.",
            "..ooSSdffdSSoo..",
            "...oSSddddSSo...",
            "...oSSd..dSSo...",
            "...oSSo..oSSo...",
            "...ooo....ooo...",
            "................",
        ],
        {
            "o": "#191b24",  # deep obsidian oil-shale outline
            "S": "#373c4a",  # oil-shale shadow
            "d": "#545d6e",  # oil-shale midtone
            "M": "#808ba0",  # chiseled oil-shale highlight
            "f": "#b83a12",  # deep molten fissure red-orange
            "E": "#f57d1c",  # glowing slag orange
            "Y": "#fff080",  # white-hot molten eye/heart core
        },
    ),

    # 3. Skullcrane Signal Beacon (Tier 2.5 — Skullcrane Overlord / Leader):
    # Mechanical bone-white skull casing with glowing crimson optic core,
    # jaw teeth, copper-coiled radio antenna, and dark steel tripod legs.
    "skullcrane_signal_beacon": (
        [
            ".......p........",
            "......pPp.......",
            ".......a........",
            "......cCc.......",
            "....ooBBBoo.....",
            "...oBWWWWWBo....",
            "..oBWWbbbWWBo...",
            "..oBWbRRRbWBo...",
            "..oBWbRPRbWBo...",
            "..oBmmbbbmmBo...",
            "...oBmbmbmBo....",
            "...sSSmmSSs.....",
            "..sSMMssMMMs....",
            "..sSsdssdsSs....",
            ".sSds....sdSs...",
            "..ss......ss....",
        ],
        {
            "o": "#2c2624",  # warm dark charcoal-brown outline
            "B": "#c7bdae",  # mid bone
            "W": "#ede6d6",  # top-left bright bone highlight
            "m": "#9c9182",  # bone shadow
            "b": "#382126",  # dark socket / crimson bezel
            "R": "#e6393e",  # bright red optic lens
            "P": "#ffab94",  # hot lens specular
            "p": "#c92a35",  # antenna pulse outer
            "a": "#525866",  # antenna mast
            "c": "#9c5530",  # copper coil shadow
            "C": "#e38f56",  # copper coil highlight
            "s": "#242934",  # dark steel outline
            "S": "#475162",  # steel shadow
            "M": "#7e8a9c",  # steel mid-highlight
            "d": "#5f6a7a",  # steel mid
        },
    ),

    # 4. Blood Moon Hunting Horn (Night Hunt — Alpha Werewolf & Vampire):
    # Sweeping curved bone hunting horn (narrow mouthpiece at bottom-left,
    # wide flared bell curving up-right), banded in bright silver with a
    # blood-red crescent moon emblem and crimson-rimmed bell.
    "blood_moon_horn": (
        [
            "..........ooo...",
            "........ooSSSo..",
            ".......oSWrrRSo.",
            "......oBWsrRRSo.",
            "......oBWWsrRSo.",
            ".....oBWWBmSRSo.",
            ".....oBWWBmsSo..",
            "....oSSWBmSmo...",
            "....oSSBmmmo....",
            "...oBWBmSmo.....",
            "..oBWWmmmSo.....",
            ".oBWWmmSSo......",
            ".oSSmmSSo.......",
            ".oSssSo.........",
            "..oooo..........",
            "................",
        ],
        {
            "o": "#2b1c22",  # deep plum-umber outline
            "W": "#f2e8d5",  # bright ivory top-left
            "B": "#d6c5aa",  # warm bone midtone
            "m": "#a38e78",  # shaded bone
            "S": "#cdd9e6",  # silver ring highlight
            "s": "#768496",  # silver ring shadow
            "r": "#9e1626",  # crimson blood moon mid
            "R": "#eb3848",  # bright blood moon highlight
        },
    ),

    # 5. Abyssal Chum Bomb (Tier 2 — Dread Catfish Matriarch / Giant Catfish):
    # Heavy banded iron/oak chum depth-charge keg, dark iron hoops, oozing
    # chum paste along the seam, and a lit fizzing fuse at top-right.
    "chum_bomb": (
        [
            "............y...",
            "...........yYy..",
            "..........f.y...",
            ".........f......",
            "......iiif......",
            ".....iIIMIi.....",
            "...ooiIIIIioo...",
            "..oWWcGGcWWwwo..",
            "..oWccgGccWwwo..",
            "..iIIMMMMMMIii..",
            "..oWWcGggcWwwo..",
            "..oWwccccwwwwo..",
            "..iIIMMMMMMIii..",
            "...oWwwwwwwwo...",
            "....oowwwwoo....",
            "......oooo......",
        ],
        {
            "o": "#241914",  # dark wet oak outline
            "W": "#8f5d3c",  # oak stave highlight
            "w": "#613c26",  # oak stave shadow
            "i": "#1f252e",  # iron band outline
            "I": "#4c5766",  # iron band shadow
            "M": "#8998a8",  # iron band highlight
            "c": "#8f2e3a",  # chum meaty crimson-brown
            "g": "#587039",  # abyssal chum olive-green
            "G": "#85a854",  # chum bright highlight
            "f": "#baa27c",  # woven fuse cord
            "y": "#eb7d24",  # spark orange
            "Y": "#fff29e",  # spark white-yellow core
        },
    ),

    # 6. UFO Landing Transponder (UFO Landing):
    # Sleek brushed-alloy alien saucer transceiver with glowing phosphor-green
    # radar dome, twin copper-capped antenna prongs, and emerald sonar ring.
    "alien_transponder": (
        [
            "......gEg.......",
            ".....g.E.g......",
            ".......a........",
            "...c...a...c....",
            "...a..sGs..a....",
            "..saSGGGGGas....",
            "..sSMGEEEGMSs...",
            ".sSSMGELGGMSSs..",
            ".sSMMMGGGMMMSs..",
            ".sSMMMdddMMMSs..",
            ".sSddgdddgddSs..",
            "..sSdddddddsSs..",
            "...sSSdddSSs....",
            "....sSSdSSs.....",
            ".....sssss......",
            "................",
        ],
        {
            "s": "#1c242b",  # dark cool slate outline
            "S": "#455360",  # alloy shadow
            "d": "#647687",  # alloy midtone
            "M": "#9eb3c7",  # alloy specular highlight
            "a": "#738699",  # antenna rod
            "c": "#db884c",  # copper probe tip
            "g": "#248f48",  # dark phosphor green
            "G": "#36d96a",  # mid sonar green
            "E": "#7effa0",  # bright glowing emerald
            "L": "#e0ffe8",  # dome specular glint
        },
    ),

    # 7. Silver Blood Chalice (The Crimson Sovereign):
    # Ornate gothic holy-silver goblet overflowing with luminous dark-crimson
    # blood, with a glistening crimson droplet spilling over the silver lip.
    "silver_blood_chalice": (
        [
            "................",
            "....rrrrrrrr....",
            "...rRRRBBBRRr...",
            "..sSWRRRRRRWSs..",
            "..sSWRrRRrRWSs..",
            "..sSWMrRRrMWSs..",
            "...sSMMRRMMss...",
            "...sSSMrMMSSs...",
            "....sSSMMSSs....",
            ".....sSWMSs.....",
            "....sSMWWMSs....",
            ".....sSMMSs.....",
            "....sSMMMMSs....",
            "...sSMWWWWMSs...",
            "..sSSMMMMMMSSs..",
            "..ssssssssssss..",
        ],
        {
            "s": "#242838",  # deep cool navy-silver outline
            "S": "#6e7a94",  # silver shadow
            "M": "#a9b6cf",  # silver midtone
            "W": "#ebf2fa",  # holy silver specular highlight
            "r": "#780d1d",  # deep dark crimson blood
            "R": "#cf1d30",  # bright ruby blood
            "B": "#ff7373",  # liquid blood surface glint
        },
    ),

    # 8. Starbound Resonance Core (Starbound Core):
    # Faceted cyan-violet star-crystal octahedron encased in a deep cosmic
    # nebula orb framed by meteoric-iron & star-gold astrolabe cardinal studs.
    "starbound_lure": (
        [
            ".......L........",
            ".....mmGmm......",
            "...mmGnnnGmm....",
            "..mGnnnvnnnGm...",
            "..mnnnvCvnnnm...",
            ".mGnnvCLCvnnGm..",
            ".mnnvCLWLCvnnm..",
            "LGnnvCLWLCvnnGL.",
            ".mnnvCLLLCvnnm..",
            ".mGnnvCCCvnnGm..",
            "..mnnnvvvnnnm...",
            "..mGnnnvnnnGm...",
            "...mmGnnnGmm....",
            ".....mmGmm......",
            ".......L........",
            "................",
        ],
        {
            "m": "#27203a",  # dark meteoric-iron violet outline
            "n": "#1a1430",  # deep cosmic nebula core housing
            "G": "#e0ba5c",  # astrolabe star-gold trim
            "v": "#7633db",  # deep starbound violet
            "C": "#4fd9eb",  # luminous star-crystal cyan
            "L": "#c2f9ff",  # bright starlight glint
            "W": "#ffffff",  # pure star-core specular
        },
    ),

    # 9. Cinder Drake Effigy (Ancient Cinder Drake):
    # Carved ancient dragon-head & winged crest totem of fossilized bone horns,
    # dark volcanic dragonscale brow, two glowing molten eyes, and fiery maw.
    "cinder_drake_effigy": (
        [
            "..oo........oo..",
            ".oBWo......oWBo.",
            "..oBBo.oo.oBBo..",
            "..oDDDoBBoDDDo..",
            ".oDddDBWWBDddDo.",
            ".oDdEEBBBBEEddo.",
            ".oDdEYBBBBYEddo.",
            "..oDdfBffBfdDo..",
            "..oDDfEYYEfDDo..",
            "...oDDfEEfDDo...",
            "..oDddDffDddDo..",
            "..oDddDDDDddDo..",
            "...oDDDBBBDDDo..",
            "....oDDBBBDDDo..",
            ".....ooBBBoo....",
            ".......ooo......",
        ],
        {
            "o": "#211618",  # volcanic obsidian-char outline
            "D": "#453136",  # dark cinder dragonscale
            "d": "#704d52",  # lit volcanic scale plate
            "B": "#c4b8a1",  # fossilized dragon bone mid
            "W": "#ede2cc",  # fossilized bone highlight
            "f": "#b83214",  # deep molten ember
            "E": "#f5761a",  # bright cinder flame
            "Y": "#ffeb78",  # white-hot molten eye/core
        },
    ),
}


def build_contact_sheet(rendered: list[tuple[str, list[tuple[int, int, int, int]]]], out_path: str, scale: int = 12) -> None:
    """Create a clean upscaled contact sheet on a subtle dark slate checkerboard for visual inspection."""
    cols = len(rendered)
    pad = 16
    cell = 16 * scale
    w = cols * cell + (cols + 1) * pad
    h = cell + 2 * pad
    bg_a = (44, 48, 58, 255)
    bg_b = (56, 61, 74, 255)
    border = (28, 31, 38, 255)
    canvas = [border] * (w * h)

    for idx, (_name, pixels) in enumerate(rendered):
        ox = pad + idx * (cell + pad)
        oy = pad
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
        build_contact_sheet(rendered, contact_path, scale=12)
        print(f"Wrote contact sheet: {contact_path}")

    if all_issues:
        print("AUDIT ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print("All 9 boss summoner sprites passed audit cleanly (0 holes, 0 magenta).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
