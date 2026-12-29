"""Generates crisp, Minecraft-native 16x16 pixel-art textures for TOMYEN's Casino expansion."""
import os, struct, zlib

TEX_DIR = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                       "src", "main", "resources", "assets", "tomyen", "textures", "block")
os.makedirs(TEX_DIR, exist_ok=True)


def write_png(path, w, h, pixels):
    raw = bytearray()
    for y in range(h):
        raw.append(0)
        for x in range(w):
            raw.extend(pixels[y * w + x])
    def chunk(tag, data):
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xFFFFFFFF)
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
                + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))


def paint_grid(name, rows, palette):
    h = len(rows)
    w = len(rows[0])
    px = [palette[ch] for row in rows for ch in row]
    write_png(os.path.join(TEX_DIR, name + ".png"), w, h, px)


def make_bevel_solid(name, hi, mid, lo, dark):
    rows = [
        "HHHHHHHHHHHHHHHM",
        "HMMMMMMMMMMMMMML",
        "HMMMMMMMMMMMMMML",
        "HMMMMLMMMMMMMMML",
        "HMMMMMMMMMMMMMML",
        "HMMMMMMMMMLMMMML",
        "HMMMMMMMMMMMMMML",
        "HMMMMMMHMMMMMMML",
        "HMMMMMMMMMMMMMML",
        "HMMMMMMMMMMMMMML",
        "HMMHMMMMMMMMMMML",
        "HMMMMMMMMMMMMLML",
        "HMMMMMMMMMMMMMML",
        "HMMMMMMMMMMMMMML",
        "HLLLLLLLLLLLLLLD",
        "MLLLLLLLLLLLLLLD",
    ]
    paint_grid(name, rows, {"H": hi, "M": mid, "L": lo, "D": dark})


# 1. Crisp 16x16 Mahogany Wood Planks (warm lacquered casino wood)
paint_grid("casino_mahogany", [
    "DDDDDDDDDDDDDDDD",
    "HHMMHHMMHHMMHHMM",
    "MMMMMMMMMLLMMMMM",
    "MMLLMMMMMMMLLMMM",
    "LLLLLLLLLLLLLLLL",
    "DDDDDDDDDDDDDDDD",
    "MHHMMHHMMHHMMHHM",
    "MMMMMLLMMMMMMMMM",
    "MLLMMMMMMMLLMMMM",
    "LLLLLLLLLLLLLLLL",
    "DDDDDDDDDDDDDDDD",
    "HHMMHHMMHHMMHHMM",
    "MMMMMMMLLMMMMMMM",
    "MMMLLMMMMMMMLLMM",
    "LLLLLLLLLLLLLLLL",
    "DDDDDDDDDDDDDDDD",
], {
    "H": (122, 58, 34, 255),
    "M": (98, 44, 25, 255),
    "L": (78, 34, 19, 255),
    "D": (52, 21, 12, 255),
})

# 2. Crisp 16x16 Emerald Baize Felt (subtle woven cloth, Minecraft-native)
paint_grid("casino_felt", [
    "LLLLLLLLLLLLLLLL",
    "LHMHMHMHMHMHMHML",
    "LMHMHMHMHMHMHMHL",
    "LHMHMHMHMHMHMHML",
    "LMHMHMHMHMHMHMHL",
    "LHMHMHMHMHMHMHML",
    "LMHMHMHMHMHMHMHL",
    "LHMHMHMHMHMHMHML",
    "LMHMHMHMHMHMHMHL",
    "LHMHMHMHMHMHMHML",
    "LMHMHMHMHMHMHMHL",
    "LHMHMHMHMHMHMHML",
    "LMHMHMHMHMHMHMHL",
    "LHMHMHMHMHMHMHML",
    "LMHMHMHMHMHMHMHL",
    "LLLLLLLLLLLLLLLL",
], {
    "H": (26, 122, 64, 255),
    "M": (20, 108, 56, 255),
    "L": (14, 86, 44, 255),
})

# 3. Crisp 16x16 Gilded Casino Brass (beveled gold trim with specular highlight)
paint_grid("casino_brass", [
    "HHHHHHHHHHHHHHHM",
    "HSSMMMMMMMMMMMML",
    "HSMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HMMMMMMMMMMMMMML",
    "HLLLLLLLLLLLLLLD",
    "MLLLLLLLLLLLLLLD",
], {
    "S": (255, 240, 168, 255),
    "H": (244, 206, 98, 255),
    "M": (214, 168, 58, 255),
    "L": (168, 124, 34, 255),
    "D": (122, 86, 22, 255),
})

# 4. Crisp 16x16 Teller Window Glass (translucent with crisp white diagonal glint)
paint_grid("casino_glass", [
    "BBBBBBBBBBBBBBBB",
    "B..............B",
    "B..GG..........B",
    "B.GG...........B",
    "B.G............B",
    "B..............B",
    "B..............B",
    "B.........G....B",
    "B........GG....B",
    "B.......GG.....B",
    "B..............B",
    "B..............B",
    "B..............B",
    "B..............B",
    "B..............B",
    "BBBBBBBBBBBBBBBB",
], {
    "B": (180, 224, 232, 180),
    "G": (245, 252, 255, 210),
    ".": (130, 198, 216, 70),
})

# 5. Crisp 16x16 Clay Chip Body & Stripe Textures
make_bevel_solid("casino_clay_white", (248, 248, 252, 255), (232, 232, 238, 255), (200, 202, 212, 255), (162, 166, 178, 255))
make_bevel_solid("casino_clay_red",   (228, 62, 66, 255),   (196, 32, 38, 255),   (156, 20, 26, 255),   (114, 14, 18, 255))
make_bevel_solid("casino_clay_green", (54, 188, 98, 255),   (26, 150, 72, 255),   (18, 114, 52, 255),   (12, 82, 36, 255))
make_bevel_solid("casino_clay_black", (64, 68, 84, 255),    (36, 38, 48, 255),    (24, 26, 34, 255),    (16, 17, 22, 255))
make_bevel_solid("casino_clay_blue",  (76, 142, 242, 255),  (42, 102, 214, 255),  (28, 74, 172, 255),   (20, 52, 128, 255))
make_bevel_solid("casino_clay_purple",(166, 86, 228, 255),  (124, 48, 188, 255),  (92, 32, 148, 255),   (64, 20, 106, 255))
make_bevel_solid("casino_clay_gold",  (252, 208, 72, 255),  (232, 168, 34, 255),  (188, 128, 20, 255),  (138, 90, 12, 255))
make_bevel_solid("casino_clay_cyan",  (92, 238, 246, 255),  (38, 194, 212, 255),  (22, 146, 168, 255),  (14, 104, 124, 255))

# High-roller 16x16 center medallions (500, 1K, 5K)
paint_grid("casino_inlay_500", [
    "RRRRRRRRRRRRRRRR",
    "RGGGGGGGGGGGGGGR",
    "RGIIIIIIIIIIIIGR",
    "RGI..........IGR",
    "RGI.TTT.TTT.TIGR",
    "RGI.T...T.T.TIGR",
    "RGI.TTT.T.T.TIGR",
    "RGI...T.T.T.TIGR",
    "RGI.TTT.TTT.TIGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGIIIIIIIIIIIIGR",
    "RGGGGGGGGGGGGGGR",
    "RRRRRRRRRRRRRRRR",
    "RRRRRRRRRRRRRRRR",
], {"R": (92, 32, 148, 255), "G": (244, 206, 98, 255), "I": (248, 242, 255, 255), ".": (244, 236, 254, 255), "T": (108, 34, 174, 255)})

paint_grid("casino_inlay_1000", [
    "RRRRRRRRRRRRRRRR",
    "RBBBBBBBBBBBBBBR",
    "RBIIIIIIIIIIIIBR",
    "RBI..........IBR",
    "RBI..TT..T..TIBR",
    "RBI.TTT..T.T.IBR",
    "RBI..TT..TT..IBR",
    "RBI..TT..T.T.IBR",
    "RBI.TTTT.T..TIBR",
    "RBI..........IBR",
    "RBI..........IBR",
    "RBI..........IBR",
    "RBIIIIIIIIIIIIBR",
    "RBBBBBBBBBBBBBBR",
    "RRRRRRRRRRRRRRRR",
    "RRRRRRRRRRRRRRRR",
], {"R": (188, 128, 20, 255), "B": (28, 30, 38, 255), "I": (38, 40, 50, 255), ".": (34, 36, 46, 255), "T": (255, 214, 72, 255)})

paint_grid("casino_inlay_5000", [
    "RRRRRRRRRRRRRRRR",
    "RGGGGGGGGGGGGGGR",
    "RGIIIIIIIIIIIIGR",
    "RGI..........IGR",
    "RGI.TTT..T..TIGR",
    "RGI.T....T.T.IGR",
    "RGI.TTT..TT..IGR",
    "RGI...T..T.T.IGR",
    "RGI.TTT..T..TIGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGIIIIIIIIIIIIGR",
    "RGGGGGGGGGGGGGGR",
    "RRRRRRRRRRRRRRRR",
    "RRRRRRRRRRRRRRRR",
], {"R": (22, 146, 168, 255), "G": (244, 206, 98, 255), "I": (22, 34, 48, 255), ".": (18, 28, 42, 255), "T": (108, 248, 255, 255)})

# 6. Crisp 16x16 Center Medallions with ultra-legible 16x16 pixel-art numbers (1, 5, 25, 100)
paint_grid("casino_inlay_1", [
    "RRRRRRRRRRRRRRRR",
    "RBBBBBBBBBBBBBBR",
    "RBIIIIIIIIIIIIBR",
    "RBI..........IBR",
    "RBI....TT....IBR",
    "RBI...TTT....IBR",
    "RBI....TT....IBR",
    "RBI....TT....IBR",
    "RBI....TT....IBR",
    "RBI....TT....IBR",
    "RBI...TTTT...IBR",
    "RBI..........IBR",
    "RBIIIIIIIIIIIIBR",
    "RBBBBBBBBBBBBBBR",
    "RRRRRRRRRRRRRRRR",
    "RRRRRRRRRRRRRRRR",
], {"R": (200, 202, 212, 255), "B": (42, 102, 214, 255), "I": (246, 244, 234, 255), ".": (248, 246, 238, 255), "T": (32, 82, 184, 255)})

paint_grid("casino_inlay_5", [
    "RRRRRRRRRRRRRRRR",
    "RGGGGGGGGGGGGGGR",
    "RGIIIIIIIIIIIIGR",
    "RGI..........IGR",
    "RGI...TTTT...IGR",
    "RGI...T......IGR",
    "RGI...TTTT...IGR",
    "RGI......T...IGR",
    "RGI......T...IGR",
    "RGI...TTTT...IGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGIIIIIIIIIIIIGR",
    "RGGGGGGGGGGGGGGR",
    "RRRRRRRRRRRRRRRR",
    "RRRRRRRRRRRRRRRR",
], {"R": (156, 20, 26, 255), "G": (232, 188, 68, 255), "I": (248, 244, 228, 255), ".": (250, 246, 234, 255), "T": (182, 24, 30, 255)})

paint_grid("casino_inlay_25", [
    "RRRRRRRRRRRRRRRR",
    "RGGGGGGGGGGGGGGR",
    "RGIIIIIIIIIIIIGR",
    "RGI..........IGR",
    "RGI.TTT..TTT.IGR",
    "RGI...T..T...IGR",
    "RGI.TTT..TTT.IGR",
    "RGI.T......T.IGR",
    "RGI.TTT..TTT.IGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGIIIIIIIIIIIIGR",
    "RGGGGGGGGGGGGGGR",
    "RRRRRRRRRRRRRRRR",
    "RRRRRRRRRRRRRRRR",
], {"R": (18, 114, 52, 255), "G": (232, 188, 68, 255), "I": (246, 248, 236, 255), ".": (248, 250, 240, 255), "T": (18, 118, 54, 255)})

paint_grid("casino_inlay_100", [
    "RRRRRRRRRRRRRRRR",
    "RGGGGGGGGGGGGGGR",
    "RGIIIIIIIIIIIIGR",
    "RGI..........IGR",
    "RGI.T.TTT.TTTIGR",
    "RGI.T.T.T.T.TIGR",
    "RGI.T.T.T.T.TIGR",
    "RGI.T.T.T.T.TIGR",
    "RGI.T.TTT.TTTIGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGI..........IGR",
    "RGIIIIIIIIIIIIGR",
    "RGGGGGGGGGGGGGGR",
    "RRRRRRRRRRRRRRRR",
    "RRRRRRRRRRRRRRRR",
], {"R": (20, 22, 28, 255), "G": (238, 194, 66, 255), "I": (42, 44, 56, 255), ".": (38, 40, 52, 255), "T": (252, 214, 86, 255)})

# 7. Crisp 16x16 Gold-on-Emerald Cashier Plaque
paint_grid("casino_cage_sign", [
    "GGGGGGGGGGGGGGGG",
    "GDDDDDDDDDDDDDDG",
    "GD............DG",
    "GD.EEE.GG.EEE.DG",
    "GD.E.E.GG.E.E.DG",
    "GD.EEE....EEE.DG",
    "GD............DG",
    "GD.TTTTTTTTTT.DG",
    "GD............DG",
    "GD..EEEEEEEE..DG",
    "GD..E.EEEE.E..DG",
    "GD..EEEEEEEE..DG",
    "GD............DG",
    "GDDDDDDDDDDDDDDG",
    "GGGGGGGGGGGGGGGG",
    "GGGGGGGGGGGGGGGG",
], {"G": (228, 184, 66, 255), "D": (128, 92, 24, 255), ".": (14, 64, 38, 255), "E": (72, 232, 126, 255), "T": (252, 218, 96, 255)})

# 8. Crisp 16x16 Playing Card Front & Back + Casino Die
paint_grid("casino_card_front", [
    "BBBBBBBBBBBBBBBB",
    "BWWWWWWWWWWWWWWB",
    "BWRRWWWWWWWWWWWB",
    "BWRRWWWWWWWWWWWB",
    "BWWWWWWWRWWWWW.B",
    "BWWWWWWRRRWWWW.B",
    "BWWWWWRRRRRWWW.B",
    "BWWWWWRRRRRWWW.B",
    "BWWWWWWRRRWWWW.B",
    "BWWWWWWWRWWWWW.B",
    "BWWWWWWWWWWWWW.B",
    "BWWWWWWWWWWWRRWB",
    "BWWWWWWWWWWWRRWB",
    "BWWWWWWWWWWWWWWB",
    "B..............B",
    "BBBBBBBBBBBBBBBB",
], {"B": (196, 190, 178, 255), "W": (250, 248, 242, 255), ".": (236, 232, 222, 255), "R": (204, 28, 34, 255)})

paint_grid("casino_die_red", [
    "DDDDDDDDDDDDDDDD",
    "DRRRRRRRRRRRRRRD",
    "DRRWWWRRRRWWWRRD",
    "DRRWWWRRRRWWWRRD",
    "DRRWWWRRRRWWWRRD",
    "DRRRRRRRRRRRRRRD",
    "DRRRRRWWWRRRRRRD",
    "DRRRRRWWWRRRRRRD",
    "DRRRRRWWWRRRRRRD",
    "DRRRRRRRRRRRRRRD",
    "DRRWWWRRRRWWWRRD",
    "DRRWWWRRRRWWWRRD",
    "DRRWWWRRRRWWWRRD",
    "DRRRRRRRRRRRRRRD",
    "DRRRRRRRRRRRRRRD",
    "DDDDDDDDDDDDDDDD",
], {"D": (142, 16, 22, 255), "R": (212, 30, 38, 255), "W": (250, 250, 252, 255)})

print("Generated crisp 16x16 Minecraft-native Casino pixel-art textures!")
