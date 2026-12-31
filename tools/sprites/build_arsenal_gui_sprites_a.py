#!/usr/bin/env python3
"""Generate 16 crisp 16x16 Mojang Jappa-style GUI inventory sprites for
TOMYEN Heavy, Utility & Trick 3D weapons (Batch A).

Pure Python 3 (standard library only: struct + zlib) so it runs deterministically
in any environment without external packages.

Usage:
    python tools/sprites/build_arsenal_gui_sprites_a.py [--contact-sheet PATH]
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
    if opaque < 55:
        issues.append(f"{name}: too sparse ({opaque} opaque pixels)")
    return issues


# ==============================================================================
# 16 Sprite Definitions (16x16 Jappa-style: top-left light, hue-shifted outlines)
# ==============================================================================

SPRITES: dict[str, tuple[list[str], dict[str, str]]] = {
    # --------------------------------------------------------------------------
    # 1. Slag-Breaker Maul
    # Massive basalt-iron furnace warhammer on a diagonal wrapped handle;
    # glowing molten slag striking faces at both ends and blazing furnace core.
    # --------------------------------------------------------------------------
    "slag_breaker_maul_gui": (
        [
            ".....ooo........",
            "....oYEfo.......",
            "...oYEMMSo......",
            "...oEfDMfDo.....",
            "....oSMDYEfo....",
            ".....oDfEYfDo...",
            "......oSMfDMSo..",
            ".....oWoDfDMfEo.",
            "....oWwo.oSMfYo.",
            "...oWwo...oEfYo.",
            "..oWwo.....ooo..",
            ".oWwo...........",
            "oEwo............",
            "oYfo............",
            "ooo.............",
            "................",
        ],
        {
            "o": "#1d1417",  # deep obsidian-char outline
            "D": "#3a3136",  # dark forged basalt iron
            "M": "#5d5258",  # mid slag iron plate
            "S": "#877a80",  # top-lit iron highlight
            "w": "#4f2d1e",  # dark charred shaft wood
            "W": "#854f34",  # warm lit handle wood
            "f": "#b82e12",  # deep crimson magma
            "E": "#f5761a",  # glowing molten orange
            "Y": "#ffeb78",  # white-hot furnace core
        },
    ),

    # --------------------------------------------------------------------------
    # 2. Glacier Pike
    # Diagonal crystalline glacial halberd-pike with ice crescent axe blade,
    # sharp glacier spearhead, and steel cryo-thruster pod venting frost jet.
    # --------------------------------------------------------------------------
    "glacier_pike_gui": (
        [
            ".............oo.",
            "............oWIo",
            "...........oWIIo",
            ".....oo...oWIBIo",
            "....oWIoooWIBIo.",
            ".....oIBIWIBoIo.",
            "...ooOMoWIBoWIo.",
            "..oMTTBoIBoWIBo.",
            ".oWWoMtIBooIBBo.",
            "oWWooIBo...oBBo.",
            ".o..oIBo....oo..",
            "...oIBo.........",
            "..oIBo..........",
            ".oWBo...........",
            ".ooo............",
            "................",
        ],
        {
            "o": "#16293d",  # deep arctic navy outline
            "B": "#3878a8",  # shadowed glacial blue
            "I": "#72c8f0",  # mid glacier ice cyan
            "W": "#def9ff",  # bright frosted crystal highlight
            "O": "#333f4d",  # dark thruster iron
            "M": "#76899e",  # lit thruster steel
            "T": "#a8ecff",  # glowing cryo-vent band
            "t": "#4aa8d9",  # shaded cryo-vent band
        },
    ),

    # --------------------------------------------------------------------------
    # 3. Piston Pilebunker
    # Heavy diagonal steampunk gauntlet pilebunker: tapered steel spike at
    # bottom-left, brass collar, dark iron pressure cylinder with gauge, rear cap.
    # --------------------------------------------------------------------------
    "piston_pilebunker_gui": (
        [
            "..........ooo...",
            ".........oGggo..",
            "......oo.oGDDgo.",
            ".....oSLooDBBDgo",
            "....oSLoDBGGDgo.",
            ".....ooDBGWWDDo.",
            ".....oGGBGnpDDDo",
            "....oGGgBDGGDDo.",
            "....ogGBBDDBDo..",
            "...oLLgBBDDSo...",
            "..oSLooggDSo....",
            ".oSLo...oo......",
            "oSLo............",
            "oLo.............",
            "oo..............",
            "................",
        ],
        {
            "o": "#1d1a1f",  # dark oil-stained iron outline
            "D": "#383b45",  # dark iron cylinder
            "B": "#59606e",  # mid riveted steel
            "L": "#96a2b0",  # polished pile spike mid
            "S": "#e1ebf5",  # bright steel specular
            "g": "#80531f",  # shaded bronze/brass
            "G": "#d9a243",  # bright steampunk brass
            "W": "#f2ebd4",  # pressure gauge cream dial
            "n": "#d95b26",  # gauge needle orange
            "p": "#c7b999",  # shaded dial corner
        },
    ),

    # --------------------------------------------------------------------------
    # 4. Star-Cleaver
    # Wide beveled cosmic obsidian-violet greatsword with luminous starry fuller
    # ridge, golden winged crossguard with star gem, and gold pommel.
    # --------------------------------------------------------------------------
    "star_cleaver_gui": (
        [
            ".............oo.",
            "...........ooWpo",
            "..........oLWSpo",
            ".........oLPWpo.",
            "........oLPWpo..",
            ".......oLPWpo...",
            "......oLPWpo....",
            ".....oLPWpo.....",
            "..oooLPWpo......",
            ".oGGGLWpo.......",
            "..oGgSGpo.......",
            "..oDgGGo........",
            ".oGDogGGo.......",
            "oGWo..oGgo......",
            "ooo....oo.......",
            "................",
        ],
        {
            "o": "#1b1429",  # deep cosmic indigo outline
            "D": "#2e2247",  # dark starlit grip/shadow
            "p": "#453369",  # shaded cosmic purple blade
            "P": "#6b529c",  # mid violet blade body
            "L": "#a992db",  # bright lavender bevel edge
            "W": "#f5efff",  # glowing star-white fuller
            "S": "#d4c4ff",  # starry crossguard gem
            "g": "#a67121",  # shaded royal gold
            "G": "#f5ca56",  # bright gleaming gold
        },
    ),

    # --------------------------------------------------------------------------
    # 5. Tectonic Saw-Axe
    # Heavy mechanical battle-axe with dark iron shaft, glowing orange fuel cell
    # on left side, top iron beak, and sweeping serrated steel saw-axe blade.
    # --------------------------------------------------------------------------
    "tectonic_saw_axe_gui": (
        [
            "....oooo........",
            "...oSMLDo.......",
            "....oMLDDo...o..",
            ".....oDDMDo.oSo.",
            ".....oDMMMSooMo.",
            "....oDMooSMMSSo.",
            "...oDYoDoSMMMSo.",
            "..oDYEoDoSMMMoo.",
            "..oDEfoDoSMMSo..",
            "...oDDDo.oSMSSo.",
            "...oDMo..oSMMo..",
            "..oDMo...oSSo...",
            ".oDMo.....oo....",
            "oMDo............",
            "ooo.............",
            "................",
        ],
        {
            "o": "#1b1e24",  # dark forged iron outline
            "D": "#3d434d",  # dark industrial gunmetal
            "M": "#6f7987",  # mid steel axe head
            "L": "#9aa6b5",  # upper bevel steel
            "S": "#e3edf7",  # razor saw-tooth steel edge
            "f": "#b03614",  # deep amber fuel shadow
            "E": "#f27d1d",  # glowing orange motor cell
            "Y": "#ffe26e",  # bright core highlight
        },
    ),

    # --------------------------------------------------------------------------
    # 6. Cave Flare Launcher
    # Chunky stubby industrial safety-orange flare gun pointing up-right:
    # distinct downward pistol grip, steel breech/hammer, flared glowing muzzle.
    # --------------------------------------------------------------------------
    "cave_flare_launcher_gui": (
        [
            "................",
            "..........ooo...",
            ".........oOFOo..",
            ".......ooOFYFOo.",
            ".....ooOFOOYYFOo",
            "..oo.oMFFOOOYFfo",
            "..oSooDMMFOOOFfo",
            "...oDOMMDOOfffo.",
            "..oOODMMDoDDoo..",
            "..oOODDDDo......",
            "..oODDDDo.......",
            "..oODDo.o.......",
            "..oODDo.........",
            "..oOODo.........",
            "...ooo..........",
            "................",
        ],
        {
            "o": "#24110e",  # warm soot-brown outline
            "D": "#3a3f4a",  # dark steel grip/trigger guard
            "M": "#6d7787",  # mid gunmetal breech
            "S": "#bcc8d6",  # bright hammer spur highlight
            "f": "#99280e",  # deep burnt-orange underside
            "O": "#e65217",  # safety-orange barrel body
            "F": "#ff9933",  # bright top-lit orange highlight
            "Y": "#fff18a",  # glowing flare core in bell muzzle
        },
    ),

    # --------------------------------------------------------------------------
    # 7. Pocket Vault Relay
    # Chunky tilted rectangular handheld transceiver with brass corner bumpers,
    # whip antenna at top-right, bright mint-emerald screen, and lower dial.
    # --------------------------------------------------------------------------
    "pocket_vault_relay_gui": (
        [
            "............oo..",
            "...........oGo..",
            ".....oooo..ogo..",
            "....oGGggooGo...",
            "...oGDtTTtGGgo..",
            "...oDtWEETtDGo..",
            "..oDMtEETTtDGo..",
            "..oDMtTTttDMDo..",
            "..oDMDDDDDDMDo..",
            ".oGDMGMLDMGDo...",
            ".ogDDMLSDDDDo...",
            ".oGDDDMDDDDGo...",
            "..oGGDggggGGo...",
            "...oooGGGGgo....",
            "......oooo......",
            "................",
        ],
        {
            "o": "#1a1d24",  # dark slate casing outline
            "D": "#3a404d",  # dark chassis body
            "M": "#626c7d",  # lit chassis metal bevel
            "L": "#9aa6b5",  # silver dial mid
            "S": "#dde6f0",  # silver dial specular
            "g": "#8c5c20",  # shaded brass bumper
            "G": "#f0c259",  # bright gold/brass bumper & antenna
            "t": "#1a6e58",  # recessed screen bezel teal
            "T": "#2db588",  # mid emerald phosphor screen
            "E": "#6af0bd",  # bright glowing mint screen
            "W": "#d4ffec",  # top-left screen glint
        },
    ),

    # --------------------------------------------------------------------------
    # 8. Coin-Toss Pistol
    # Ornate crimson-and-gold revolver pointing right with a gleaming golden
    # coin tossing/spinning right above the barrel.
    # --------------------------------------------------------------------------
    "coin_toss_pistol_gui": (
        [
            "..........oo....",
            ".........oYYo...",
            ".........oYGo...",
            "..........oo....",
            "................",
            "....oo........oo",
            "...oGo.oooooooGo",
            "...oGooGYYGGRRGo",
            "..oGGRoGYgGRRggo",
            "..oRRGooGGgoooo.",
            ".oRRrDGgDGo.....",
            ".oRrRDooGo......",
            "oGRrDo..oo......",
            "oGggo...........",
            ".ooo............",
            "................",
        ],
        {
            "o": "#291114",  # deep mahogany-crimson outline
            "D": "#402226",  # dark shadow interior/trigger guard
            "r": "#781a24",  # shadowed crimson lacquer
            "R": "#bd2c38",  # rich ornate crimson body
            "g": "#995c16",  # shaded antique gold
            "G": "#e6a82e",  # gleaming gold frame & barrel trim
            "Y": "#fff194",  # bright coin & specular gold glint
        },
    ),

    # --------------------------------------------------------------------------
    # 9. Switch-Glaive (Sabre Mode)
    # Sleek curved polished-silver sabre with elegant basket D-guard and a
    # glowing cyan-aqua crystal core set in the crossguard.
    # --------------------------------------------------------------------------
    "switch_glaive_sabre_gui": (
        [
            ".............oo.",
            "............oWSo",
            "...........oWWSo",
            "..........oWSSMo",
            ".........oWSSMo.",
            "........oWSSMo..",
            ".......oWSMMo...",
            "......oWSMMo....",
            "...oooWSMMo.....",
            "...oSSSMMo......",
            "....oSCSo.......",
            "...oMDCSMo......",
            "..oMDoMoSMo.....",
            ".oSDMMMo.oo.....",
            ".ooSSoo.........",
            "................",
        ],
        {
            "o": "#1b2430",  # cool steel-indigo outline
            "D": "#323f4f",  # recessed guard shadow
            "M": "#697b8f",  # shaded silver steel
            "S": "#aebfcf",  # bright polished steel
            "W": "#eef7ff",  # gleaming white cutting edge
            "C": "#62f5eb",  # glowing aqua-cyan core gem
        },
    ),

    # --------------------------------------------------------------------------
    # 10. Switch-Glaive (Glaive Mode)
    # Long slender silver polearm extending diagonally with a winged silver
    # collar, glowing cyan core, and razor curved energy-aqua glaive blade.
    # --------------------------------------------------------------------------
    "switch_glaive_glaive_gui": (
        [
            ".............oo.",
            "............oWEo",
            "...........oWEEo",
            "..........oWECTo",
            ".......oo.oWECTo",
            "......oSSoWECo..",
            ".......oSSECoo..",
            ".......oSCDSo...",
            "......oSMoSSo...",
            ".....oSMo..oo...",
            "....oSMo........",
            "...oSMo.........",
            "..oSMo..........",
            ".oSSo...........",
            "oWSo............",
            "ooo.............",
        ],
        {
            "o": "#132633",  # deep abyssal teal outline
            "D": "#334757",  # dark collar iron
            "M": "#6e8294",  # shaded steel shaft
            "S": "#b8cad9",  # bright steel shaft & collar
            "T": "#238087",  # deep aqua blade shadow
            "C": "#46cfc8",  # rich cyan-teal energy blade
            "E": "#94fff6",  # bright glowing aqua blade
            "W": "#edffff",  # razor white-cyan edge
        },
    ),

    # --------------------------------------------------------------------------
    # 11. Dual-Mode Hook Shooter (Yank Mode)
    # Diagonal heavy iron launcher with glowing orange pips and a red-hot
    # barbed anchor yank-hook jutting from the top-right muzzle.
    # --------------------------------------------------------------------------
    "dual_mode_hook_shooter_yank_gui": (
        [
            ".........ooo....",
            "........oYEFo...",
            ".........ooFRo..",
            "..........oFRYo.",
            ".........oFRFRo.",
            "......oooFRooFo.",
            ".....oBSMRo.oYo.",
            "....oBSMBo..oo..",
            "...oBSMMBo......",
            "..oBSFMBo.......",
            ".oBSMFBBo.......",
            "oBSMBBDo........",
            "oBBBDDo.........",
            "oBDo.oBo........",
            ".oo...oo........",
            "................",
        ],
        {
            "o": "#211618",  # warm charcoal outline
            "D": "#3b3538",  # dark gunmetal underside
            "B": "#595257",  # mid iron launcher body
            "M": "#7d767c",  # lit steel barrel ridge
            "S": "#a8a0a6",  # top steel specular highlight
            "R": "#b52816",  # deep crimson hook base
            "F": "#f05c1a",  # glowing molten orange hook
            "E": "#ff962e",  # bright fiery orange barb
            "Y": "#ffeb7a",  # white-hot barbed hook tips
        },
    ),

    # --------------------------------------------------------------------------
    # 12. Dual-Mode Hook Shooter (Grapple Mode)
    # Matching diagonal iron launcher with electric-cyan indicator pips and
    # an open twin-claw glowing cyan grapple pincer at the top-right muzzle.
    # --------------------------------------------------------------------------
    "dual_mode_hook_shooter_grapple_gui": (
        [
            ".........oooo...",
            "........oWCCCo..",
            "........oWCoo...",
            "........oCEo....",
            "......ooCEo.....",
            ".....oBSMCo..oo.",
            "....oBSMBCooWCCo",
            "...oBSMMBCEECCo.",
            "..oBSCMBo..ooo..",
            ".oBSMCBBo.......",
            "oBSMBBDo........",
            "oBBBDDo.........",
            "oBDo.oBo........",
            ".oo...oo........",
            "................",
            "................",
        ],
        {
            "o": "#141d29",  # cool dark steel outline
            "D": "#353c47",  # dark gunmetal underside
            "B": "#545d6b",  # mid iron launcher body
            "M": "#778294",  # lit steel barrel ridge
            "S": "#a4b0c2",  # top steel specular highlight
            "E": "#2278b8",  # deep electric blue clamp
            "C": "#4fd8ff",  # bright electric cyan claw
            "W": "#e0ffff",  # white-hot energy pincer tips
        },
    ),

    # --------------------------------------------------------------------------
    # 13. Gravity Well Flail
    # Dark violet-wrapped flail handle at bottom-left, arched steel chain over
    # the top, and glowing void-purple spiked gravity orb at bottom-right.
    # --------------------------------------------------------------------------
    "gravity_well_flail_gui": (
        [
            "................",
            ".......oooo.....",
            "......oSMSSo....",
            ".....oSo..oMo...",
            "....oSo....oMo..",
            "....oMo....oSo..",
            "...oSSo...oMo...",
            "..oSPPo...oVo...",
            ".oSPPo..ooLVoo..",
            "oSPPo..oVLWWVVo.",
            "oPPo..oVVLWLVVVo",
            "oSo.....ooLVoo..",
            ".oo.......oVo...",
            "...........o....",
            "................",
            "................",
        ],
        {
            "o": "#1b1029",  # deep void-indigo outline
            "M": "#5d5673",  # shaded steel chain link
            "S": "#a8a2bf",  # bright silver-lavender chain/collar
            "P": "#573282",  # dark purple wrapped handle
            "V": "#8838c7",  # rich void-violet orb & spikes
            "L": "#c768fa",  # glowing luminous violet aura (g=104, 0 magenta!)
            "W": "#f8dcff",  # white-violet gravity core
        },
    ),

    # --------------------------------------------------------------------------
    # 14. Thermal Saw-Disc
    # Circular brushed-steel industrial buzzsaw disc with dark central arbor
    # hub and a spinning perimeter ring of superheated molten-orange teeth.
    # --------------------------------------------------------------------------
    "thermal_saw_disc_gui": (
        [
            ".....oo..oo.....",
            "....oYEooYEo....",
            "..ooFFYYYYFFoo..",
            ".oYEFFSSSMFFYEo.",
            ".oYFFSWWSSMFFYo.",
            "..oFSSWWSSMMFo..",
            ".oYFSWWMMSSMFYo.",
            ".oEFSSWDDSMMFEo.",
            ".oEFSSMDDSMMFYo.",
            ".oYFSMMMMMMMFYo.",
            "..oFMSMMMMMDFo..",
            ".oYFFMMMMDDFFYo.",
            ".oYEFFDDDDFFYEo.",
            "..ooFFEEEEFFoo..",
            "....oEYooEYo....",
            ".....oo..oo.....",
        ],
        {
            "o": "#29120e",  # charred soot-iron outline
            "D": "#424954",  # dark steel arbor hub & shadow
            "M": "#768291",  # mid brushed steel disc
            "S": "#b8c5d4",  # bright brushed steel
            "W": "#eef6ff",  # top-left metallic specular
            "F": "#bf3113",  # deep red-orange heated rim
            "E": "#f5761a",  # glowing thermal orange teeth
            "Y": "#ffeb78",  # white-hot spinning tooth tips
        },
    ),

    # --------------------------------------------------------------------------
    # 15. Grave-Harvester Scythe
    # Crooked dark wrought-iron reaper shaft, sweeping cold-steel crescent
    # scythe blade across the top, and a dangling glowing soul-teal lantern.
    # --------------------------------------------------------------------------
    "grave_harvester_scythe_gui": (
        [
            "....oooooo......",
            "..ooWSSSSMoo....",
            ".oWWSSSSMMMDoo..",
            ".oWSoooMMMMDMDoo",
            "..oo....ooDMDDMo",
            ".........oDDoDMo",
            "........oDMo.oDo",
            ".......oDMo..oMo",
            "......oDMo..oDDo",
            ".....oDMo..oDTDo",
            "....oDMo...oELDo",
            "...oDMo....oETDo",
            "...oDo......oDDo",
            "..oDMo.......oo.",
            "..oDo...........",
            "..oo............",
        ],
        {
            "o": "#141821",  # midnight wrought-iron outline
            "D": "#2e3545",  # dark iron shaft & lantern cage
            "M": "#59677a",  # mid cold steel shadow
            "S": "#9eb2c4",  # bright crescent blade steel
            "W": "#e6f2fa",  # razor pale silver cutting edge
            "T": "#1a8f7b",  # deep spectral soul-teal
            "E": "#4ff2cb",  # bright glowing soul flame
            "L": "#e6fff8",  # glowing white-mint soul core
        },
    ),

    # --------------------------------------------------------------------------
    # 16. Pogo-Lance
    # Diagonal spring-loaded industrial lance: round pommel, brass foot-peg
    # crossguard, visible coiled steel compression spring shaft, brass collar,
    # and heavy tapered conical lance head at top-right.
    # --------------------------------------------------------------------------
    "pogo_lance_gui": (
        [
            ".............oo.",
            "...........ooWSo",
            "..........oWSSMo",
            ".........oWSGMo.",
            ".........oGGgMo.",
            "........oSDgGo..",
            ".......oSDSo....",
            "......oSDSo.....",
            ".....oSDSo......",
            "..oo.oSDSo......",
            "..oGoGSo........",
            "...oGGgo........",
            "..oGGgGGo.......",
            ".oSgo..oGo......",
            "oWMo....oo......",
            "ooo.............",
        ],
        {
            "o": "#1e1a18",  # dark industrial bronze-iron outline
            "D": "#38373d",  # deep recessed spring gap shadow
            "M": "#75726e",  # shaded lance head steel
            "S": "#b8bec4",  # bright steel spring coil & lance mid
            "W": "#f0eee6",  # specular tip & pommel highlight
            "g": "#85561f",  # shaded antique brass
            "G": "#e3ad42",  # gleaming brass crossguard & collar
        },
    ),
}


def build_contact_sheet(
    rendered: list[tuple[str, list[tuple[int, int, int, int]]]],
    out_path: str,
    scale: int = 12,
    cols: int = 4,
) -> None:
    """Create a crisp 4x4 upscaled contact sheet on a subtle dark slate checkerboard."""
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
        build_contact_sheet(rendered, contact_path, scale=12, cols=4)
        print(f"Wrote contact sheet: {contact_path}")

    if all_issues:
        print("AUDIT ISSUES:", file=sys.stderr)
        for issue in all_issues:
            print("  -", issue, file=sys.stderr)
        return 1

    print(f"All {len(rendered)} arsenal GUI sprites passed audit cleanly (0 holes, 0 magenta).")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
