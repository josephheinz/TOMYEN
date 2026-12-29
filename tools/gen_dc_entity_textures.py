"""Generates high-detail UV-aligned PNG textures for Compute Drone and Rogue Mainframe Boss using pure stdlib."""
import os, random, struct, zlib

OUT = os.path.join(os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
                   "src", "main", "resources", "assets", "tomyen", "textures", "entity", "datacenter")

class Canvas:
    def __init__(self, w, h, bg=(30, 36, 48, 255)):
        self.w, self.h = w, h
        self.px = [[bg for _ in range(w)] for _ in range(h)]

    def fill_rect(self, x0, y0, x1, y1, color):
        for y in range(max(0, y0), min(self.h, y1)):
            row = self.px[y]
            for x in range(max(0, x0), min(self.w, x1)):
                row[x] = color

    def outline_rect(self, x0, y0, x1, y1, color):
        for x in range(max(0, x0), min(self.w, x1)):
            if 0 <= y0 < self.h: self.px[y0][x] = color
            if 0 <= y1 - 1 < self.h: self.px[y1 - 1][x] = color
        for y in range(max(0, y0), min(self.h, y1)):
            if 0 <= x0 < self.w: self.px[y][x0] = color
            if 0 <= x1 - 1 < self.w: self.px[y][x1 - 1] = color

    def noise_rect(self, x0, y0, x1, y1, rgb, jitter=6, seed=1):
        rng = random.Random(seed)
        for y in range(max(0, y0), min(self.h, y1)):
            row = self.px[y]
            for x in range(max(0, x0), min(self.w, x1)):
                d = rng.randint(-jitter, jitter)
                row[x] = (max(0, min(255, rgb[0] + d)), max(0, min(255, rgb[1] + d)), max(0, min(255, rgb[2] + d)), 255)

    def caution_rect(self, x0, y0, x1, y1):
        for y in range(max(0, y0), min(self.h, y1)):
            row = self.px[y]
            for x in range(max(0, x0), min(self.w, x1)):
                row[x] = (232, 186, 28, 255) if ((x + y) // 3) % 2 == 0 else (22, 26, 34, 255)

    def copper_fins_rect(self, x0, y0, x1, y1):
        for y in range(max(0, y0), min(self.h, y1)):
            row = self.px[y]
            col = (196, 108, 56, 255) if y % 2 == 0 else (112, 54, 26, 255)
            for x in range(max(0, x0), min(self.w, x1)):
                row[x] = col

    def save(self, path):
        raw = bytearray()
        for row in self.px:
            raw.append(0)
            for r, g, b, a in row:
                raw.extend((r, g, b, a))
        def chunk(tag, data):
            return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", zlib.crc32(tag + data) & 0xffffffff)
        ihdr = struct.pack(">IIBBBBB", self.w, self.h, 8, 6, 0, 0, 0)
        with open(path, "wb") as f:
            f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b""))

def make_drone(filename, rogue=False):
    c = Canvas(64, 32)
    c.noise_rect(0, 0, 64, 32, (38, 46, 58), jitter=6, seed=7 if not rogue else 13)
    accent = (255, 42, 52, 255) if rogue else (24, 232, 255, 255)
    accent_hi = (255, 195, 185, 255) if rogue else (185, 252, 255, 255)

    # Chassis top (8,0)-(16,8)
    c.noise_rect(8, 0, 16, 8, (82, 96, 114), jitter=5, seed=2)
    c.outline_rect(9, 1, 15, 7, accent)
    # Chassis front (8,8)-(16,13)
    c.fill_rect(8, 8, 16, 13, (22, 26, 34, 255))
    c.fill_rect(9, 9, 15, 12, accent)
    # Top dome (32,0)-(52,7)
    c.noise_rect(32, 0, 52, 7, (92, 106, 126), jitter=4, seed=3)
    c.fill_rect(38, 2, 42, 5, accent)
    # Camera lens (32,8)-(44,13)
    c.fill_rect(32, 8, 44, 13, (20, 24, 32, 255))
    c.fill_rect(33, 9, 37, 12, accent)
    c.fill_rect(34, 10, 36, 11, accent_hi)
    # Belly pack caution stripes (0,14)-(24,22)
    c.caution_rect(0, 14, 24, 22)
    # Rotors (48,0)-(64,12)
    c.noise_rect(48, 0, 64, 12, (140, 154, 172), jitter=5, seed=5)
    c.fill_rect(48, 1, 50, 3, accent)
    c.fill_rect(55, 1, 57, 3, accent)
    c.save(os.path.join(OUT, filename))

def make_rogue_mainframe():
    c = Canvas(128, 128)
    c.noise_rect(0, 0, 128, 128, (30, 36, 48), jitter=6, seed=42)

    # Torso front face (16,16)-(38,44)
    c.fill_rect(17, 17, 37, 43, (16, 20, 28, 255))
    c.outline_rect(17, 17, 37, 43, (74, 88, 106, 255))
    for i in range(6):
        y = 19 + i * 4
        c.fill_rect(19, y, 35, y + 3, (38, 46, 58, 255))
        c.fill_rect(20, y + 1, 29, y + 2, (18, 22, 30, 255))
        c.fill_rect(30, y + 1, 32, y + 2, (255, 176, 24, 255))
        c.fill_rect(32, y + 1, 34, y + 2, (255, 36, 44, 255))

    # Head CRT (0,44)-(56,68), front face (14,58)-(28,68)
    c.noise_rect(0, 44, 56, 68, (52, 62, 76), jitter=5, seed=9)
    c.fill_rect(15, 59, 27, 67, (14, 16, 22, 255))
    c.outline_rect(15, 59, 27, 67, (88, 102, 122, 255))
    c.fill_rect(17, 61, 25, 65, (224, 22, 36, 255))
    c.fill_rect(20, 62, 22, 64, (255, 224, 120, 255))

    # Protruding blade drawers (0,72)-(40,80)
    c.noise_rect(0, 72, 40, 80, (62, 74, 90), jitter=5, seed=11)
    c.fill_rect(3, 75, 15, 77, (20, 24, 32, 255))
    c.fill_rect(16, 75, 19, 77, (255, 38, 48, 255))

    # Waist hydraulic core (0,82)-(48,96)
    c.caution_rect(0, 82, 48, 96)

    # Back cooling radiator (76,36)-(124,64)
    c.copper_fins_rect(76, 36, 124, 64)

    # Twin exhaust stacks (76,64)-(96,80)
    c.noise_rect(76, 64, 96, 80, (88, 100, 118), jitter=6, seed=12)
    c.fill_rect(76, 64, 96, 69, (224, 48, 32, 255))

    # Shoulder pauldrons (76,82)-(120,104)
    c.caution_rect(76, 82, 120, 104)
    c.fill_rect(76, 82, 120, 87, (42, 50, 64, 255))

    # Arms (76,0)-(112,32)
    c.noise_rect(76, 0, 112, 32, (56, 68, 84), jitter=6, seed=14)
    c.copper_fins_rect(86, 12, 91, 29)

    # Legs (56,44)-(76,64), Knees (0,108)-(24,114), Feet (0,116)-(40,128)
    c.noise_rect(56, 44, 76, 64, (48, 58, 72), jitter=5, seed=15)
    c.caution_rect(0, 108, 24, 114)
    c.noise_rect(0, 116, 40, 128, (64, 76, 92), jitter=6, seed=16)

    # Brow hood (0,98)-(38,105)
    c.noise_rect(0, 98, 38, 105, (76, 88, 104), jitter=4, seed=17)

    # Protruding HAL-9000 eye lens (40,98)-(58,106) & Wrist laser cannons (40,108)-(64,120)
    c.fill_rect(40, 98, 58, 106, (232, 24, 38, 255))
    c.fill_rect(42, 100, 46, 104, (255, 224, 112, 255))
    c.fill_rect(40, 108, 64, 120, (24, 28, 38, 255))
    c.fill_rect(44, 112, 57, 117, (255, 40, 52, 255))

    # Antennas (60,98)-(72,110)
    c.noise_rect(60, 98, 72, 110, (130, 146, 166), jitter=4, seed=18)
    c.fill_rect(60, 98, 72, 101, (255, 40, 52, 255))

    c.save(os.path.join(OUT, "rogue_mainframe.png"))

if __name__ == "__main__":
    os.makedirs(OUT, exist_ok=True)
    make_drone("compute_drone.png", rogue=False)
    make_drone("compute_drone_rogue.png", rogue=True)
    make_rogue_mainframe()
    print("Generated upgraded Data Center entity textures!")
