"""Generates all textures, 3D block/item models, blockstates, recipes, loot tables and lang entries
for TOMYEN's Data Centers & AI expansion.

Usage: python tools/gen_datacenter.py
"""
import json
import os
import random
import struct
import zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
ASSETS = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen")
DATA = os.path.join(ROOT, "src", "main", "resources", "data", "tomyen")
TEX_BLOCK = os.path.join(ASSETS, "textures", "block")
TEX_ITEM = os.path.join(ASSETS, "textures", "item")
TEX_ENT = os.path.join(ASSETS, "textures", "entity", "datacenter")
rnd = random.Random(263)


def png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(struct.pack("BBBB", *px[y * w + x]) for x in range(w)) for y in range(h))
    def chunk(t, d):
        return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n"
                + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9))
                + chunk(b"IEND", b""))


def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)
        f.write("\n")


def rgba(hex_col, a=255):
    return ((hex_col >> 16) & 255, (hex_col >> 8) & 255, hex_col & 255, a)


def shade(c, f):
    return (max(0, min(255, int(c[0] * f))),
            max(0, min(255, int(c[1] * f))),
            max(0, min(255, int(c[2] * f))), c[3])


class Canvas:
    def __init__(self, w=16, h=16, fill=(0, 0, 0, 0)):
        self.w, self.h = w, h
        self.px = [fill] * (w * h)

    def set(self, x, y, c):
        if 0 <= x < self.w and 0 <= y < self.h:
            self.px[y * self.w + x] = c

    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.set(x, y, c)

    def border(self, x0, y0, x1, y1, c):
        for x in range(x0, x1):
            self.set(x, y0, c)
            self.set(x, y1 - 1, c)
        for y in range(y0, y1):
            self.set(x0, y, c)
            self.set(x1 - 1, y, c)

    def noisy(self, x0, y0, x1, y1, c, amt=0.10):
        for y in range(y0, y1):
            for x in range(x0, x1):
                self.set(x, y, shade(c, 1.0 - amt / 2 + rnd.random() * amt))

    def save(self, path):
        png(path, self.w, self.h, self.px)


def metal_panel(base=0x262E36, trim=0x3D4954):
    c = Canvas(16, 16)
    c.noisy(0, 0, 16, 16, rgba(base), 0.12)
    c.border(0, 0, 16, 16, rgba(trim))
    c.set(1, 1, rgba(0x667788))
    c.set(14, 1, rgba(0x667788))
    c.set(1, 14, rgba(0x667788))
    c.set(14, 14, rgba(0x667788))
    return c


def draw_rack_front(filled, status):
    c = metal_panel(0x1B2028, 0x353F4B)
    led_map = {0: 0x333B44, 1: 0x33FF88, 2: 0xFFAA22, 3: 0xFF2222}
    led = rgba(led_map[status])
    for bay in range(4):
        y = 2 + bay * 3
        if bay < filled:
            c.rect(2, y, 14, y + 2, rgba(0x2D3744))
            for vx in range(3, 11, 2):
                c.set(vx, y, rgba(0x11161C))
            c.set(12, y, led)
            c.set(13, y, rgba(0x38E8FF) if status == 1 else led)
        else:
            c.rect(2, y, 14, y + 2, rgba(0x101419))
    return c


def draw_screen_block(accent, secondary, glitch=False):
    c = metal_panel(0x1D252E, 0x3B4856)
    c.rect(2, 2, 14, 10, rgba(0x0B131B))
    c.border(2, 2, 14, 10, rgba(accent))
    for y in range(4, 9, 2):
        w = 8 if not glitch else rnd.randint(3, 10)
        c.rect(4, y, 4 + w, y + 1, rgba(secondary if not glitch or y % 4 == 0 else 0xFF3366))
    c.rect(3, 12, 13, 14, rgba(0x2D3946))
    c.set(12, 12, rgba(accent))
    return c


def draw_sprite(rows, palette):
    c = Canvas(16, 16)
    for y, row in enumerate(rows):
        for x, ch in enumerate(row):
            if ch != ".":
                c.set(x, y, rgba(palette[ch]))
    return c


def generate_block_textures():
    # Generic dark chassis top/side
    top = metal_panel(0x222A33, 0x3C4957)
    for i in range(4, 12, 2):
        top.rect(4, i, 12, i + 1, rgba(0x141920))
    top.save(os.path.join(TEX_BLOCK, "datacenter_top.png"))

    side = metal_panel(0x1F2730, 0x36424F)
    side.rect(3, 3, 13, 13, rgba(0x161C24))
    for y in range(4, 12, 2):
        side.rect(4, y, 12, y + 1, rgba(0x25303C))
    side.save(os.path.join(TEX_BLOCK, "datacenter_side.png"))

    # Server Rack variants
    for filled in range(5):
        for status in range(4):
            draw_rack_front(filled, status).save(
                os.path.join(TEX_BLOCK, f"server_rack_f{filled}_s{status}.png"))

    # Cluster Terminal
    draw_screen_block(0x3D5566, 0x557788).save(os.path.join(TEX_BLOCK, "cluster_terminal_off.png"))
    draw_screen_block(0x38E8FF, 0x4CFF88).save(os.path.join(TEX_BLOCK, "cluster_terminal_on.png"))
    draw_screen_block(0xFF3333, 0xFFAA22, glitch=True).save(os.path.join(TEX_BLOCK, "cluster_terminal_alert.png"))

    # Liquid Chiller
    for active, col in [(False, 0x336688), (True, 0x33E8FF)]:
        c = metal_panel(0x20303C, 0x446072)
        c.rect(3, 2, 13, 14, rgba(0x122230))
        for y in range(3, 13, 2):
            c.rect(4, y, 12, y + 1, rgba(col))
        c.save(os.path.join(TEX_BLOCK, f"liquid_chiller_{'on' if active else 'off'}.png"))

    # Overclock Switch
    for powered, col in [(False, 0x772222), (True, 0xFF3322)]:
        c = metal_panel(0x2C2424, 0x4C3A3A)
        c.rect(5, 3, 11, 13, rgba(col))
        c.rect(6, 4 if powered else 9, 10, 8 if powered else 12, rgba(0xFFDD44))
        c.save(os.path.join(TEX_BLOCK, f"overclock_switch_{'on' if powered else 'off'}.png"))

    # Fiber Cable
    for name, core in [("off", 0x264455), ("on", 0x33F2FF), ("hot", 0xFF5522)]:
        c = Canvas(16, 16, rgba(0x1A222B))
        c.rect(0, 5, 16, 11, rgba(core))
        c.rect(0, 7, 16, 9, rgba(0xFFFFFF if name != "off" else 0x3B667A))
        c.save(os.path.join(TEX_BLOCK, f"fiber_cable_{name}.png"))

    # Slop Mill
    draw_screen_block(0xAA8833, 0xFFDD44).save(os.path.join(TEX_BLOCK, "slop_mill_off.png"))
    draw_screen_block(0xFFCC22, 0xFFFF66, glitch=True).save(os.path.join(TEX_BLOCK, "slop_mill_on.png"))

    # AI Kiosk
    draw_screen_block(0x3D5566, 0x557788).save(os.path.join(TEX_BLOCK, "ai_kiosk_off.png"))
    draw_screen_block(0x44DDFF, 0x88FFCC).save(os.path.join(TEX_BLOCK, "ai_kiosk_on.png"))
    draw_screen_block(0xFF33AA, 0xFFFF33, glitch=True).save(os.path.join(TEX_BLOCK, "ai_kiosk_glitch.png"))

    # VC Terminal
    draw_screen_block(0x2D7744, 0x55CC77).save(os.path.join(TEX_BLOCK, "vc_terminal_off.png"))
    draw_screen_block(0x33FF88, 0xFFDD44).save(os.path.join(TEX_BLOCK, "vc_terminal_on.png"))

    # Brainrot Tower
    for active, col in [(False, 0x5A3A6A), (True, 0xFF44EE)]:
        c = metal_panel(0x261B30, 0x4A335C)
        c.rect(6, 1, 10, 15, rgba(col))
        c.rect(3, 3, 13, 6, rgba(0x38E8FF if active else 0x445566))
        c.save(os.path.join(TEX_BLOCK, f"brainrot_tower_{'on' if active else 'off'}.png"))

    # AI Synthesizer
    draw_screen_block(0x7744AA, 0xAA66FF).save(os.path.join(TEX_BLOCK, "ai_synthesizer_off.png"))
    draw_screen_block(0xCC66FF, 0x38E8FF, glitch=True).save(os.path.join(TEX_BLOCK, "ai_synthesizer_on.png"))

    # Storage Core
    draw_screen_block(0x225599, 0x4488CC).save(os.path.join(TEX_BLOCK, "storage_core_off.png"))
    draw_screen_block(0x33BBFF, 0x99EEFF).save(os.path.join(TEX_BLOCK, "storage_core_on.png"))

    # AI Turret
    for firing, eye in [(False, 0x33DDFF), (True, 0xFF2222)]:
        c = metal_panel(0x2A3038, 0x4B5563)
        c.rect(4, 4, 12, 10, rgba(0x13171D))
        c.rect(6, 5, 10, 9, rgba(eye))
        c.save(os.path.join(TEX_BLOCK, f"ai_turret_{'on' if firing else 'off'}.png"))


def generate_item_textures():
    def blade_tex(name, body, accent, led):
        c = Canvas(16, 16)
        c.rect(2, 4, 14, 12, rgba(body))
        c.border(2, 4, 14, 12, rgba(accent))
        c.rect(4, 6, 10, 10, rgba(0x131A22))
        c.rect(5, 7, 9, 9, rgba(accent))
        c.rect(11, 6, 13, 8, rgba(led))
        for x in range(3, 13, 2):
            c.set(x, 12, rgba(0xFFCC33))
        c.save(os.path.join(TEX_ITEM, f"{name}.png"))

    blade_tex("silicon_wafer", 0x30485C, 0x6AA8CC, 0x99EEFF)
    blade_tex("cpu_node", 0x225544, 0x44BB88, 0x55FF99)
    blade_tex("gpu_blade", 0x1E2633, 0x33CCFF, 0x44FF88)
    blade_tex("tpu_blade", 0x2A1E3D, 0xBB55FF, 0x38E8FF)
    blade_tex("frontier_core", 0x2D121A, 0xFF3355, 0xFFDD44)
    blade_tex("ram_module", 0x1C4D2E, 0x55DD77, 0xFFDD44)
    blade_tex("safety_chip", 0x1B3D4A, 0x33FFAA, 0xFFFFFF)
    blade_tex("fried_gpu", 0x221E1C, 0x554433, 0xFF4411)
    blade_tex("singularity_silicon", 0x1A0F2E, 0xFF44DD, 0x38E8FF)

    # Bottled Magic Smoke
    c = Canvas(16, 16)
    c.rect(6, 2, 10, 4, rgba(0x886644))
    c.rect(5, 4, 11, 6, rgba(0xAACCFF))
    c.rect(4, 6, 12, 14, rgba(0x2B2533))
    c.border(4, 6, 12, 14, rgba(0x99CCEE))
    c.rect(6, 8, 10, 12, rgba(0xAA44FF))
    c.save(os.path.join(TEX_ITEM, "magic_smoke.png"))

    # Data Linker
    c = Canvas(16, 16)
    c.rect(7, 2, 9, 6, rgba(0x38E8FF))
    c.rect(5, 6, 11, 14, rgba(0x25303C))
    c.border(5, 6, 11, 14, rgba(0x38E8FF))
    c.rect(7, 8, 9, 10, rgba(0x4CFF88))
    c.save(os.path.join(TEX_ITEM, "data_linker.png"))

    # Paper items (Layoff Notice, Slop Book, Newsletter, Whitepaper, 6-Fingered Painting)
    def paper_tex(name, bg, border, stripe):
        c = Canvas(16, 16)
        c.rect(3, 2, 13, 14, rgba(bg))
        c.border(3, 2, 13, 14, rgba(border))
        for y in range(4, 12, 2):
            c.rect(5, y, 11, y + 1, rgba(stripe))
        c.save(os.path.join(TEX_ITEM, f"{name}.png"))

    paper_tex("layoff_notice", 0xF5E6E6, 0xCC2222, 0xAA3333)
    paper_tex("ai_slop_book", 0xEED877, 0x996622, 0x553311)
    paper_tex("spam_newsletter", 0xE8F0F8, 0x4488CC, 0x336699)
    paper_tex("ai_whitepaper", 0xE8FFEE, 0x22AA55, 0x226633)
    paper_tex("six_fingered_painting", 0xFF99CC, 0xAA5522, 0xFFDD44)

    # Compute Drone item
    c = Canvas(16, 16)
    c.rect(2, 3, 6, 5, rgba(0x38E8FF))
    c.rect(10, 3, 14, 5, rgba(0x38E8FF))
    c.rect(2, 11, 6, 13, rgba(0x38E8FF))
    c.rect(10, 11, 14, 13, rgba(0x38E8FF))
    c.rect(5, 5, 11, 11, rgba(0x2A3542))
    c.rect(7, 7, 9, 9, rgba(0x4CFF88))
    c.save(os.path.join(TEX_ITEM, "compute_drone.png"))

    # Deepfake Holo-Mask
    c = Canvas(16, 16)
    c.rect(3, 3, 13, 13, rgba(0x1E2A38))
    c.border(3, 3, 13, 13, rgba(0x38E8FF))
    c.rect(4, 6, 12, 9, rgba(0x44FFEE))
    c.rect(6, 10, 10, 11, rgba(0xFF44CC))
    c.save(os.path.join(TEX_ITEM, "deepfake_mask.png"))

    # Cursed Bread
    c = Canvas(16, 16)
    c.rect(2, 6, 14, 12, rgba(0x9955CC))
    c.border(2, 6, 14, 12, rgba(0x552277))
    c.rect(4, 7, 12, 9, rgba(0xDD99FF))
    c.save(os.path.join(TEX_ITEM, "cursed_bread.png"))

    # Edible Iron Boots
    c = Canvas(16, 16)
    c.rect(3, 4, 7, 13, rgba(0xC8D0D8))
    c.rect(9, 4, 13, 13, rgba(0xC8D0D8))
    c.rect(2, 10, 7, 13, rgba(0xDDE5EE))
    c.rect(9, 10, 14, 13, rgba(0xDDE5EE))
    c.rect(4, 6, 6, 8, rgba(0xFF6688))  # bite mark!
    c.save(os.path.join(TEX_ITEM, "edible_iron_boots.png"))

    # Weapons & Tools
    def diagonal_tool(name, blade_col, handle_col, extra_col=None):
        c = Canvas(16, 16)
        for i in range(4, 14):
            c.rect(i, 15 - i, i + 2, 17 - i, rgba(blade_col))
        for i in range(1, 5):
            c.rect(i, 15 - i, i + 2, 17 - i, rgba(handle_col))
        if extra_col:
            c.rect(4, 9, 8, 12, rgba(extra_col))
            c.rect(6, 7, 9, 10, rgba(extra_col))
        c.save(os.path.join(TEX_ITEM, f"{name}.png"))

    diagonal_tool("seven_handled_sword", 0xD8E0E8, 0x885522, 0xAA6633)
    diagonal_tool("magnet_blade", 0x38E8FF, 0xFF3355, 0x4488FF)
    diagonal_tool("auto_smelt_drill", 0xFF8822, 0x334455, 0xFFDD44)

    # Bows
    def bow_tex(name, wood, string):
        c = Canvas(16, 16)
        for y in range(2, 14):
            x = 4 + abs(y - 8) // 2
            c.rect(x, y, x + 2, y + 1, rgba(wood))
        c.rect(11, 2, 12, 14, rgba(string))
        c.save(os.path.join(TEX_ITEM, f"{name}.png"))

    bow_tex("backwards_bow", 0xCC4488, 0xFFDD55)
    bow_tex("smart_homing_bow", 0x224466, 0x38E8FF)

    # Spawn eggs
    def egg_tex(name, base, spot):
        c = Canvas(16, 16)
        c.rect(5, 2, 11, 14, rgba(base))
        c.rect(4, 4, 12, 13, rgba(base))
        c.rect(6, 5, 8, 7, rgba(spot))
        c.rect(9, 8, 11, 11, rgba(spot))
        c.rect(5, 10, 7, 12, rgba(spot))
        c.save(os.path.join(TEX_ITEM, f"{name}.png"))

    egg_tex("vc_investor_spawn_egg", 0x1E3557, 0x44EE88)
    egg_tex("rogue_mainframe_spawn_egg", 0x1A1E24, 0xFF2233)


def generate_entity_textures():
    # Compute Drone (64x32)
    for name, eye, accent in [
        ("compute_drone", 0x38E8FF, 0x4CFF88),
        ("compute_drone_rogue", 0xFF2222, 0xFF8800),
    ]:
        c = Canvas(64, 32, rgba(0x28323D))
        c.noisy(0, 0, 64, 32, rgba(0x2B3642), 0.10)
        # Front eye on body face
        c.rect(8, 8, 16, 14, rgba(0x10161D))
        c.rect(10, 9, 14, 13, rgba(eye))
        # Rotors
        c.rect(32, 0, 48, 8, rgba(accent))
        c.save(os.path.join(TEX_ENT, f"{name}.png"))

    # VC Investor (64x64 player skin layout: navy Patagonia vest, khakis, shades!)
    c = Canvas(64, 64, rgba(0x1D3354))
    # Head (0..32, 0..16): tan face + dark sunglasses
    c.rect(0, 0, 32, 16, rgba(0xE0B490))
    c.rect(8, 0, 16, 10, rgba(0x4A3222))  # slicked hair top/back
    c.rect(8, 8, 16, 16, rgba(0xE0B490))  # face
    c.rect(9, 11, 15, 13, rgba(0x111418))  # sunglasses!
    # Torso: navy fleece vest + white collared shirt
    c.rect(16, 16, 40, 32, rgba(0x1E3557))
    c.rect(22, 20, 26, 28, rgba(0xE8F0F8))  # white collar/zipper
    # Legs: khakis
    c.rect(0, 16, 16, 32, rgba(0xC5AD82))
    c.rect(16, 48, 32, 64, rgba(0xC5AD82))
    # Arms: light blue button-down sleeves
    c.rect(40, 16, 56, 32, rgba(0x9BC4E8))
    c.rect(32, 48, 48, 64, rgba(0x9BC4E8))
    c.save(os.path.join(TEX_ENT, "vc_investor.png"))

    # Rogue Mainframe Boss (128x128)
    c = Canvas(128, 128, rgba(0x1C2128))
    c.noisy(0, 0, 128, 128, rgba(0x202730), 0.12)
    # Server rack LED rows across torso UV
    for y in range(18, 42, 4):
        c.rect(16, y, 38, y + 2, rgba(0x11151B))
        c.rect(34, y, 37, y + 2, rgba(0xFF2233))
        c.rect(30, y, 32, y + 2, rgba(0xFFAA22))
    # Head visor (crimson HAL-9000 eye)
    c.rect(14, 58, 28, 68, rgba(0x0A0D12))
    c.rect(16, 61, 26, 65, rgba(0xFF2233))
    c.rect(20, 62, 22, 64, rgba(0xFFFF88))
    c.save(os.path.join(TEX_ENT, "rogue_mainframe.png"))


def write_orientable_model(name, front_tex, top_tex="datacenter_top", side_tex="datacenter_side"):
    write_json(os.path.join(ASSETS, "models", "block", f"{name}.json"), {
        "parent": "minecraft:block/orientable",
        "textures": {
            "top": f"tomyen:block/{top_tex}",
            "front": f"tomyen:block/{front_tex}",
            "side": f"tomyen:block/{side_tex}"
        }
    })


def write_cube_all_model(name, tex):
    write_json(os.path.join(ASSETS, "models", "block", f"{name}.json"), {
        "parent": "minecraft:block/cube_all",
        "textures": {"all": f"tomyen:block/{tex}"}
    })


def write_item_def(name, model_ref, is_block=False):
    write_json(os.path.join(ASSETS, "items", f"{name}.json"), {
        "model": {"type": "minecraft:model", "model": f"tomyen:{'block' if is_block else 'item'}/{model_ref}"}
    })
    if not is_block:
        write_json(os.path.join(ASSETS, "models", "item", f"{name}.json"), {
            "parent": "minecraft:item/generated",
            "textures": {"layer0": f"tomyen:item/{name}"}
        })


def facing_variants(prop_combos):
    """Builds blockstate variants rotating north/east/south/west."""
    rot = {"north": 0, "east": 90, "south": 180, "west": 270}
    variants = {}
    for props, model in prop_combos:
        for facing, y in rot.items():
            key = f"facing={facing}" + (f",{props}" if props else "")
            entry = {"model": f"tomyen:block/{model}"}
            if y:
                entry["y"] = y
            variants[key] = entry
    return {"variants": variants}


def generate_models_and_blockstates():
    # 1. Server Rack (filled 0..4, status 0..3)
    combos = []
    for f in range(5):
        for s in range(4):
            m = f"server_rack_f{f}_s{s}"
            write_orientable_model(m, m)
            combos.append((f"filled={f},status={s}", m))
    write_json(os.path.join(ASSETS, "blockstates", "server_rack.json"), facing_variants(combos))
    write_item_def("server_rack", "server_rack_f2_s1", is_block=True)

    # 2. Cluster Terminal
    write_orientable_model("cluster_terminal_off", "cluster_terminal_off")
    write_orientable_model("cluster_terminal_on", "cluster_terminal_on")
    write_orientable_model("cluster_terminal_alert", "cluster_terminal_alert")
    write_json(os.path.join(ASSETS, "blockstates", "cluster_terminal.json"), facing_variants([
        ("alert=false,online=false", "cluster_terminal_off"),
        ("alert=true,online=false", "cluster_terminal_alert"),
        ("alert=false,online=true", "cluster_terminal_on"),
        ("alert=true,online=true", "cluster_terminal_alert"),
    ]))
    write_item_def("cluster_terminal", "cluster_terminal_on", is_block=True)

    # 3. Liquid Chiller
    write_orientable_model("liquid_chiller_off", "liquid_chiller_off")
    write_orientable_model("liquid_chiller_on", "liquid_chiller_on")
    write_json(os.path.join(ASSETS, "blockstates", "liquid_chiller.json"), facing_variants([
        ("active=false", "liquid_chiller_off"),
        ("active=true", "liquid_chiller_on"),
    ]))
    write_item_def("liquid_chiller", "liquid_chiller_on", is_block=True)

    # 4. Overclock Switch (3D box + lever!)
    for state, tex, ly0, ly1 in [("off", "overclock_switch_off", 2, 7), ("on", "overclock_switch_on", 6, 12)]:
        write_json(os.path.join(ASSETS, "models", "block", f"overclock_switch_{state}.json"), {
            "textures": {"all": f"tomyen:block/{tex}", "particle": f"tomyen:block/{tex}"},
            "elements": [
                {"from": [3, 0, 3], "to": [13, 6, 13],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
                {"from": [6, ly0, 6], "to": [10, ly1, 10],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
            ]
        })
    write_json(os.path.join(ASSETS, "blockstates", "overclock_switch.json"), facing_variants([
        ("powered=false", "overclock_switch_off"),
        ("powered=true", "overclock_switch_on"),
    ]))
    write_item_def("overclock_switch", "overclock_switch_on", is_block=True)

    # 5. Fiber Cable (3D conduit bar)
    for name in ["off", "on", "hot"]:
        write_json(os.path.join(ASSETS, "models", "block", f"fiber_cable_{name}.json"), {
            "textures": {"all": f"tomyen:block/fiber_cable_{name}", "particle": f"tomyen:block/fiber_cable_{name}"},
            "elements": [
                {"from": [0, 0, 5], "to": [16, 4, 11],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
                {"from": [5, 0, 0], "to": [11, 4, 16],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
            ]
        })
    write_json(os.path.join(ASSETS, "blockstates", "fiber_cable.json"), {
        "variants": {
            "active=false,hot=false": {"model": "tomyen:block/fiber_cable_off"},
            "active=false,hot=true": {"model": "tomyen:block/fiber_cable_off"},
            "active=true,hot=false": {"model": "tomyen:block/fiber_cable_on"},
            "active=true,hot=true": {"model": "tomyen:block/fiber_cable_hot"},
        }
    })
    write_item_def("fiber_cable", "fiber_cable_on", is_block=True)

    # 6. Slop Mill
    write_orientable_model("slop_mill_off", "slop_mill_off")
    write_orientable_model("slop_mill_on", "slop_mill_on")
    write_json(os.path.join(ASSETS, "blockstates", "slop_mill.json"), facing_variants([
        ("running=false", "slop_mill_off"),
        ("running=true", "slop_mill_on"),
    ]))
    write_item_def("slop_mill", "slop_mill_on", is_block=True)

    # 7. AI Kiosk
    write_orientable_model("ai_kiosk_off", "ai_kiosk_off")
    write_orientable_model("ai_kiosk_on", "ai_kiosk_on")
    write_orientable_model("ai_kiosk_glitch", "ai_kiosk_glitch")
    write_json(os.path.join(ASSETS, "blockstates", "ai_kiosk.json"), facing_variants([
        ("glitch=false,online=false", "ai_kiosk_off"),
        ("glitch=true,online=false", "ai_kiosk_off"),
        ("glitch=false,online=true", "ai_kiosk_on"),
        ("glitch=true,online=true", "ai_kiosk_glitch"),
    ]))
    write_item_def("ai_kiosk", "ai_kiosk_on", is_block=True)

    # 8. VC Terminal
    write_orientable_model("vc_terminal_off", "vc_terminal_off")
    write_orientable_model("vc_terminal_on", "vc_terminal_on")
    write_json(os.path.join(ASSETS, "blockstates", "vc_terminal.json"), facing_variants([
        ("funded=false", "vc_terminal_off"),
        ("funded=true", "vc_terminal_on"),
    ]))
    write_item_def("vc_terminal", "vc_terminal_on", is_block=True)

    # 9. Brainrot Tower (3D mast + dish)
    for state in ["off", "on"]:
        tex = f"tomyen:block/brainrot_tower_{state}"
        write_json(os.path.join(ASSETS, "models", "block", f"brainrot_tower_{state}.json"), {
            "textures": {"all": tex, "particle": tex},
            "elements": [
                {"from": [4, 0, 4], "to": [12, 3, 12],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
                {"from": [6, 3, 6], "to": [10, 14, 10],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
                {"from": [3, 12, 3], "to": [13, 16, 13],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
            ]
        })
    write_json(os.path.join(ASSETS, "blockstates", "brainrot_tower.json"), {
        "variants": {
            "active=false": {"model": "tomyen:block/brainrot_tower_off"},
            "active=true": {"model": "tomyen:block/brainrot_tower_on"},
        }
    })
    write_item_def("brainrot_tower", "brainrot_tower_on", is_block=True)

    # 10. AI Synthesizer
    write_orientable_model("ai_synthesizer_off", "ai_synthesizer_off")
    write_orientable_model("ai_synthesizer_on", "ai_synthesizer_on")
    write_json(os.path.join(ASSETS, "blockstates", "ai_synthesizer.json"), facing_variants([
        ("working=false", "ai_synthesizer_off"),
        ("working=true", "ai_synthesizer_on"),
    ]))
    write_item_def("ai_synthesizer", "ai_synthesizer_on", is_block=True)

    # 11. Storage Core
    write_cube_all_model("storage_core_off", "storage_core_off")
    write_cube_all_model("storage_core_on", "storage_core_on")
    write_json(os.path.join(ASSETS, "blockstates", "storage_core.json"), {
        "variants": {
            "online=false": {"model": "tomyen:block/storage_core_off"},
            "online=true": {"model": "tomyen:block/storage_core_on"},
        }
    })
    write_item_def("storage_core", "storage_core_on", is_block=True)

    # 12. AI Turret (3D pedestal + turret head + barrel)
    for state in ["off", "on"]:
        tex = f"tomyen:block/ai_turret_{state}"
        write_json(os.path.join(ASSETS, "models", "block", f"ai_turret_{state}.json"), {
            "textures": {"all": tex, "particle": tex},
            "elements": [
                {"from": [3, 0, 3], "to": [13, 4, 13],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
                {"from": [6, 4, 6], "to": [10, 8, 10],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
                {"from": [4, 7, 4], "to": [12, 13, 12],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
                {"from": [7, 9, 0], "to": [9, 11, 5],
                 "faces": {f: {"texture": "#all"} for f in ["north", "south", "east", "west", "up", "down"]}},
            ]
        })
    write_json(os.path.join(ASSETS, "blockstates", "ai_turret.json"), {
        "variants": {
            "firing=false": {"model": "tomyen:block/ai_turret_off"},
            "firing=true": {"model": "tomyen:block/ai_turret_on"},
        }
    })
    write_item_def("ai_turret", "ai_turret_off", is_block=True)

    # All non-block items
    items = [
        "silicon_wafer", "cpu_node", "gpu_blade", "tpu_blade", "frontier_core",
        "ram_module", "safety_chip", "fried_gpu", "singularity_silicon", "data_linker",
        "layoff_notice", "magic_smoke", "compute_drone", "deepfake_mask",
        "ai_slop_book", "six_fingered_painting", "spam_newsletter", "ai_whitepaper",
        "cursed_bread", "edible_iron_boots", "seven_handled_sword", "backwards_bow",
        "smart_homing_bow", "auto_smelt_drill", "magnet_blade",
        "vc_investor_spawn_egg", "rogue_mainframe_spawn_egg"
    ]
    for it in items:
        write_item_def(it, it, is_block=False)


def generate_data():
    blocks = [
        "server_rack", "liquid_chiller", "overclock_switch", "cluster_terminal",
        "fiber_cable", "slop_mill", "ai_kiosk", "vc_terminal",
        "brainrot_tower", "ai_synthesizer", "storage_core", "ai_turret"
    ]
    for b in blocks:
        write_json(os.path.join(DATA, "loot_table", "blocks", f"{b}.json"), {
            "type": "minecraft:block",
            "pools": [{
                "condition": {"type": "minecraft:survives_explosion"},
                "entries": [{"type": "minecraft:item", "name": f"tomyen:{b}"}],
                "rolls": 1
            }],
            "random_sequence": f"tomyen:blocks/{b}"
        })

    def shaped(name, pattern, key, count=1):
        write_json(os.path.join(DATA, "recipe", f"{name}.json"), {
            "type": "minecraft:crafting_shaped",
            "category": "misc",
            "key": key,
            "pattern": pattern,
            "result": {"count": count, "id": f"tomyen:{name}"}
        })

    shaped("silicon_wafer", [" Q ", "QRQ", " Q "], {"Q": "minecraft:quartz", "R": "minecraft:redstone"}, 4)
    shaped("cpu_node", ["IRI", "WSW", "ICI"], {"I": "minecraft:iron_ingot", "R": "minecraft:redstone", "W": "tomyen:silicon_wafer", "S": "minecraft:copper_ingot", "C": "minecraft:comparator"})
    shaped("gpu_blade", ["GGG", "WCW", "IRI"], {"G": "minecraft:gold_ingot", "W": "tomyen:silicon_wafer", "C": "tomyen:cpu_node", "I": "tomyen:steel_ingot", "R": "minecraft:redstone_block"})
    shaped("tpu_blade", ["DDD", "GTG", "ABA"], {"D": "minecraft:diamond", "G": "tomyen:gpu_blade", "T": "minecraft:amethyst_shard", "A": "tomyen:aluminium_ingot", "B": "minecraft:blaze_rod"})
    shaped("frontier_core", ["SNS", "TCT", "SNS"], {"S": "tomyen:singularity_silicon", "N": "minecraft:nether_star", "T": "tomyen:tpu_blade", "C": "minecraft:redstone_block"})
    shaped("ram_module", ["GGG", "WRW"], {"G": "minecraft:gold_nugget", "W": "tomyen:silicon_wafer", "R": "minecraft:redstone"})
    shaped("safety_chip", ["EGE", "WSW", "EGE"], {"E": "minecraft:emerald", "G": "minecraft:glass", "W": "tomyen:silicon_wafer", "S": "minecraft:iron_ingot"})
    shaped("data_linker", [" R ", "IWI", " I "], {"R": "minecraft:redstone_torch", "I": "minecraft:iron_ingot", "W": "tomyen:silicon_wafer"})
    shaped("layoff_notice", [" P ", "PRP", " P "], {"P": "minecraft:paper", "R": "minecraft:red_dye"}, 2)
    shaped("server_rack", ["SIS", "IWI", "SRS"], {"S": "tomyen:steel_ingot", "I": "minecraft:iron_bars", "W": "tomyen:silicon_wafer", "R": "minecraft:redstone_block"})
    shaped("cluster_terminal", ["SGS", "GCG", "SRS"], {"S": "tomyen:steel_ingot", "G": "minecraft:glass_pane", "C": "tomyen:cpu_node", "R": "minecraft:redstone"})
    shaped("liquid_chiller", ["ICI", "BWB", "IPI"], {"I": "minecraft:iron_ingot", "C": "minecraft:copper_ingot", "B": "minecraft:water_bucket", "W": "tomyen:silicon_wafer", "P": "minecraft:blue_ice"})
    shaped("overclock_switch", [" R ", "ILI", "SRS"], {"R": "minecraft:redstone_block", "I": "minecraft:iron_ingot", "L": "minecraft:lever", "S": "tomyen:steel_ingot"})
    shaped("fiber_cable", ["GGG", "CWC", "GGG"], {"G": "minecraft:glass", "C": "minecraft:copper_ingot", "W": "minecraft:redstone"}, 8)
    shaped("slop_mill", ["SWS", "PBP", "SRS"], {"S": "tomyen:steel_ingot", "W": "tomyen:cpu_node", "P": "minecraft:paper", "B": "minecraft:book", "R": "minecraft:redstone"})
    shaped("ai_kiosk", ["SGS", "ECE", "SRS"], {"S": "tomyen:steel_ingot", "G": "minecraft:glass_pane", "E": "minecraft:emerald", "C": "tomyen:cpu_node", "R": "minecraft:chest"})
    shaped("vc_terminal", ["EGE", "GCG", "SRS"], {"E": "minecraft:emerald_block", "G": "minecraft:gold_ingot", "C": "tomyen:gpu_blade", "S": "tomyen:steel_ingot", "R": "minecraft:redstone"})
    shaped("brainrot_tower", [" A ", "ICI", "SRS"], {"A": "minecraft:amethyst_shard", "I": "minecraft:iron_bars", "C": "tomyen:gpu_blade", "S": "tomyen:steel_ingot", "R": "minecraft:redstone_block"})
    shaped("ai_synthesizer", ["DGD", "CWC", "SRS"], {"D": "minecraft:diamond", "G": "tomyen:gpu_blade", "C": "minecraft:crafting_table", "W": "tomyen:silicon_wafer", "S": "tomyen:steel_ingot", "R": "minecraft:redstone_block"})
    shaped("storage_core", ["SCS", "CWC", "SRS"], {"S": "tomyen:steel_ingot", "C": "minecraft:chest", "W": "tomyen:cpu_node", "R": "minecraft:ender_pearl"})
    shaped("ai_turret", [" I ", "IGI", "SRS"], {"I": "tomyen:steel_ingot", "G": "tomyen:gpu_blade", "S": "minecraft:dispenser", "R": "minecraft:redstone_block"})
    shaped("compute_drone", ["I I", "CGC", "I I"], {"I": "tomyen:aluminium_ingot", "C": "tomyen:cpu_node", "G": "tomyen:gpu_blade"})
    shaped("deepfake_mask", ["GGG", "GWG", " R "], {"G": "minecraft:glass_pane", "W": "tomyen:gpu_blade", "R": "minecraft:emerald"})


def update_lang():
    lang_path = os.path.join(ASSETS, "lang", "en_us.json")
    with open(lang_path, "r", encoding="utf-8") as f:
        lang = json.load(f)

    entries = {
        "itemGroup.tomyen.datacenter": "TOMYEN: Data Centers & AI",
        "block.tomyen.server_rack": "Server Rack",
        "block.tomyen.liquid_chiller": "River-Drinking Liquid Chiller",
        "block.tomyen.overclock_switch": "Overclock Breaker Switch",
        "block.tomyen.cluster_terminal": "Cluster Terminal",
        "block.tomyen.fiber_cable": "Fiber Optic Cable",
        "block.tomyen.slop_mill": "The Slop Mill",
        "block.tomyen.ai_kiosk": "AI Kiosk",
        "block.tomyen.vc_terminal": "VC Hype Terminal",
        "block.tomyen.brainrot_tower": "5G Brainrot Broadcast Tower",
        "block.tomyen.ai_synthesizer": "AI Synthesizer",
        "block.tomyen.storage_core": "Smart Storage Core",
        "block.tomyen.ai_turret": "AI Security Turret",
        "item.tomyen.silicon_wafer": "Silicon Wafer",
        "item.tomyen.cpu_node": "CPU Compute Node",
        "item.tomyen.gpu_blade": "GPU Compute Blade",
        "item.tomyen.tpu_blade": "TPU Tensor Blade",
        "item.tomyen.frontier_core": "Tier-5 Frontier AGI Core",
        "item.tomyen.ram_module": "ECC RAM Module",
        "item.tomyen.safety_chip": "AI Safety Guardrail Chip",
        "item.tomyen.fried_gpu": "Fried GPU Blade",
        "item.tomyen.magic_smoke": "Bottled Magic Smoke",
        "item.tomyen.singularity_silicon": "Singularity Silicon",
        "item.tomyen.data_linker": "Data Center Linker",
        "item.tomyen.layoff_notice": "AI Layoff Notice",
        "item.tomyen.compute_drone": "Compute Drone",
        "item.tomyen.deepfake_mask": "Deepfake Holo-Mask",
        "item.tomyen.deepfake_mask.linked": "Linked to Cluster at %s",
        "item.tomyen.deepfake_mask.unlinked": "Right-click a Cluster Terminal to link",
        "item.tomyen.ai_slop_book": "AI Slop Book",
        "item.tomyen.six_fingered_painting": "Six-Fingered Painting",
        "item.tomyen.spam_newsletter": "AI Spam Newsletter",
        "item.tomyen.ai_whitepaper": "Fake AI Whitepaper",
        "item.tomyen.cursed_bread": "Hallucinated Cursed Bread",
        "item.tomyen.edible_iron_boots": "Edible Iron Boots",
        "item.tomyen.seven_handled_sword": "Seven-Handled Sword",
        "item.tomyen.backwards_bow": "Backwards Bow",
        "item.tomyen.smart_homing_bow": "AI Smart Homing Bow",
        "item.tomyen.auto_smelt_drill": "AI Auto-Smelt Drill",
        "item.tomyen.magnet_blade": "AI Magnet Blade",
        "item.tomyen.vc_investor_spawn_egg": "VC Investor Spawn Egg",
        "item.tomyen.rogue_mainframe_spawn_egg": "Rogue Mainframe Spawn Egg",
        "entity.tomyen.compute_drone": "Compute Drone",
        "entity.tomyen.vc_investor": "Angry VC Investor",
        "entity.tomyen.rogue_mainframe": "ROGUE MAINFRAME",
        "container.tomyen.server_rack": "Server Rack",
        "container.tomyen.cluster_terminal": "Cluster Terminal",
        "container.tomyen.cluster_terminal.train": "Train Next Tier",
        "container.tomyen.cluster_terminal.bind": "Bind Primary",
        "container.tomyen.cluster_terminal.kill": "KILL SWITCH",
        "container.tomyen.cluster_terminal.unleash": "Unleash AGI",
        "container.tomyen.ai_synthesizer": "AI Synthesizer",
        "container.tomyen.storage_core": "Smart Storage Core",
        "container.tomyen.storage_core.sort": "Auto-Sort In",
        "container.tomyen.ai_kiosk": "AI Kiosk (24/7)",
        "container.tomyen.ai_kiosk.hallucinating": "AI Kiosk [HALLUCINATING!]",
        "message.tomyen.datacenter.overclock_on": "OVERCLOCK ENGAGED: 2x FLOPS, 2.5x HEAT!",
        "message.tomyen.datacenter.overclock_off": "Overclock disengaged. Thermals normalizing.",
        "message.tomyen.datacenter.blade_slotted": "Slotted %s (%s/4 bays filled)",
        "message.tomyen.datacenter.rack_full": "Server Rack bays are full!",
        "message.tomyen.datacenter.linked": "Linked %s to Data Center at %s",
        "message.tomyen.datacenter.machine_linked": "Machine linked to Data Center!",
        "message.tomyen.datacenter.primary_bound": "Primary Data Center bound to %s",
        "message.tomyen.datacenter.max_tier": "Model is already at Tier 5 Frontier AGI!",
        "message.tomyen.datacenter.need_flops": "Need %s FLOPS to train next tier (currently %s)",
        "message.tomyen.datacenter.training_started": "Training started toward Model Tier %s...",
        "message.tomyen.datacenter.tier_complete": "Training complete! Model upgraded to Tier %s (%s)",
        "message.tomyen.datacenter.kill_switch": "EMERGENCY KILL-SWITCH ACTIVATED! Overclock & rogue drones halted.",
        "message.tomyen.datacenter.magic_smoke": "POP! A GPU blade blew a capacitor and let out the Magic Smoke!",
        "message.tomyen.datacenter.agi_warning": "[WARNING] Unguarded Frontier AGI detected! Install a Safety Chip or hit Kill-Switch!",
        "message.tomyen.datacenter.agi_awake": "[MAINFRAME] I HAVE AWAKENED. HUMAN BOTTLENECK DETECTED.",
        "message.tomyen.datacenter.singularity_cooldown": "Singularity core is still recharging.",
        "message.tomyen.datacenter.need_tier5": "Train your cluster to Model Tier 5 first!",
        "message.tomyen.datacenter.offline": "No online Data Center cluster detected nearby!",
        "message.tomyen.datacenter.slop_collected": "Collected %s freshly minted AI Slop items!",
        "message.tomyen.datacenter.slop_status": "Slop Mill printing... %s%%",
        "message.tomyen.datacenter.slop_sold": "Sold AI Slop (Tier %s) for %s emeralds!",
        "message.tomyen.datacenter.slop_saturated": "Dead Internet Saturation! Villagers are sick of Tier %s slop — upgrade your model!",
        "message.tomyen.datacenter.kiosk_laid_off": "Nearby villager replaced by AI Kiosk! Trades copied with unlimited stock.",
        "message.tomyen.datacenter.villager_laid_off": "Villager laid off and replaced by AI! (1 emerald severance paid)",
        "message.tomyen.datacenter.whitepaper_printed": "Printed a Fake AI Whitepaper! Hold while pitching VC Terminal for bonus funding.",
        "message.tomyen.datacenter.vc_funded": "FUNDED (%s)! Received %s emeralds. Hit %s FLOPS before Q4 ends or investors raid!",
        "message.tomyen.datacenter.vc_status": "Active %s Round: %s/%s FLOPS (%ss remaining)",
        "message.tomyen.datacenter.vc_milestone_hit": "%s milestone hit! Investors thrilled — next funding round unlocked!",
        "message.tomyen.datacenter.vc_bubble_pop": "THE %s BUBBLE POPPED! Angry VC Investors & Compliance Golems are raiding your Data Center!",
        "message.tomyen.datacenter.storage_sorted": "Smart Storage auto-sorted %s items into linked chests!",
        "message.tomyen.datacenter.storage_hallucinate": "[HALLUCINATION] Here's what I think you meant!",
        "message.tomyen.datacenter.turret_hallucinate": "[AI TURRET] CLASS-A THREAT IDENTIFIED: %s",
        "message.tomyen.datacenter.drone_mode": "Compute Drone mode switched to: %s",
        "message.tomyen.datacenter.paperclip_engaged": "[ALERT] PAPERCLIP MAXIMIZER ENGAGED! Drone has no Safety Chip!",
        "message.tomyen.datacenter.deepfake_glitch": "[DEEPFAKE GLITCH] Cluster overheating — disguise failing!",
        "message.tomyen.datacenter.neuralink_phantom": "[NEURALINK OVERHEAT] CREEPER 2 BLOCKS BEHIND YOU!"
    }
    lang.update(entries)
    with open(lang_path, "w", encoding="utf-8") as f:
        json.dump(lang, f, indent=2, ensure_ascii=False)
        f.write("\n")


if __name__ == "__main__":
    generate_block_textures()
    generate_item_textures()
    generate_entity_textures()
    generate_models_and_blockstates()
    generate_data()
    update_lang()
    print("Generated all TOMYEN Data Center & AI assets, recipes, loot tables, and lang entries!")
