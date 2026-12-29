"""Creates crisp industrial pixel-art material textures for Blockbench 3D Data Center models."""
import os, random, struct, zlib

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
TEX = os.path.join(ROOT, "src", "main", "resources", "assets", "tomyen", "textures", "block")
rnd = random.Random(42)

def png(name, w, h, px):
    raw = b"".join(b"\x00" + b"".join(struct.pack("BBBB", *px[y*w+x]) for x in range(w)) for y in range(h))
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t+d) & 0xFFFFFFFF)
    path = os.path.join(TEX, name + ".png")
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))

def rgba(h, a=255): return ((h>>16)&255, (h>>8)&255, h&255, a)
def shade(c, f): return (max(0,min(255,int(c[0]*f))), max(0,min(255,int(c[1]*f))), max(0,min(255,int(c[2]*f))), c[3])

class C:
    def __init__(self, w=16, h=16, fill=(0,0,0,255)):
        self.w, self.h, self.px = w, h, [fill]*(w*h)
    def set(self, x, y, c):
        if 0<=x<self.w and 0<=y<self.h: self.px[y*self.w+x] = c
    def rect(self, x0, y0, x1, y1, c):
        for y in range(y0, y1):
            for x in range(x0, x1): self.set(x, y, c)
    def border(self, x0, y0, x1, y1, c):
        for x in range(x0, x1): self.set(x, y0, c); self.set(x, y1-1, c)
        for y in range(y0, y1): self.set(x0, y, c); self.set(x1-1, y, c)
    def noise(self, x0, y0, x1, y1, c, amt=0.12):
        for y in range(y0, y1):
            for x in range(x0, x1): self.set(x, y, shade(c, 1-amt/2+rnd.random()*amt))
    def save(self, name): png(name, self.w, self.h, self.px)

# 1. Dark powder-coated rack steel
c = C(); c.noise(0,0,16,16, rgba(0x1E242B), 0.14); c.border(0,0,16,16, rgba(0x323C47))
for x,y in [(1,1),(14,1),(1,14),(14,14)]: c.set(x,y, rgba(0x697A8C))
c.save("dc_dark_steel")

# 2. Brushed light steel / aluminum trim
c = C(); c.noise(0,0,16,16, rgba(0x525F6E), 0.10); c.border(0,0,16,16, rgba(0x738496))
c.save("dc_brushed_steel")

# 3. Perforated mesh grill / server vents
c = C(); c.rect(0,0,16,16, rgba(0x191F26))
for y in range(1,15,2):
    for x in range(1,15,2): c.set(x,y, rgba(0x0A0D12))
c.border(0,0,16,16, rgba(0x3A4552))
c.save("dc_vent_mesh")

# 4. Server blade faceplate
c = C(); c.noise(0,0,16,16, rgba(0x2D3642), 0.10); c.border(0,0,16,16, rgba(0x475566))
for x in range(2,11,2): c.rect(x,3,x+1,13, rgba(0x12171D))
c.save("dc_blade_face")

# 5. Industrial copper pipe / radiator
c = C(); c.noise(0,0,16,16, rgba(0xB8673C), 0.14)
for y in range(0,16,3): c.rect(0,y,16,y+1, rgba(0x8A4826))
c.save("dc_copper_fins")

# 6. Chilled coolant glass
c = C(); c.noise(0,0,16,16, rgba(0x1CA8C9), 0.12); c.border(0,0,16,16, rgba(0x4ADFFF))
c.rect(3,2,5,13, rgba(0x9EF5FF))
c.save("dc_coolant_glass")

# 7. Caution stripes (yellow/black)
c = C()
for y in range(16):
    for x in range(16):
        c.set(x,y, rgba(0xE8B923 if ((x+y)//3)%2==0 else 0x1A1D22))
c.save("dc_caution")

# 8. Solid emissive LEDs & screens
for name, col, hi in [
    ("dc_led_off", 0x262E36, 0x343F4A),
    ("dc_led_green", 0x2EE87A, 0x8CFFBA),
    ("dc_led_cyan", 0x25D9F5, 0x99F6FF),
    ("dc_led_amber", 0xFF9F1C, 0xFFE07D),
    ("dc_led_red", 0xFF2A2A, 0xFF8C8C),
    ("dc_led_purple", 0xC644FF, 0xEDB3FF),
]:
    c = C(); c.noise(0,0,16,16, rgba(col), 0.08); c.rect(2,2,14,5, rgba(hi)); c.save(name)

# 9. Terminal CRT/LCD display screens
def screen(name, bg, accent, lines, bar_col):
    c = C(16,16, rgba(bg)); c.border(0,0,16,16, rgba(accent))
    for i, w in enumerate(lines):
        c.rect(2, 2 + i*3, 2+w, 4 + i*3, rgba(accent if i==0 else bar_col))
    c.save(name)

screen("dc_screen_off", 0x0B1015, 0x2B3B47, [4,3], 0x1E2A33)
screen("dc_screen_terminal", 0x071821, 0x33EEFF, [11,8,12,6], 0x44FF88)
screen("dc_screen_alert", 0x24080C, 0xFF3333, [12,9,11,5], 0xFFAA22)
screen("dc_screen_vc", 0x071F14, 0x33FF88, [6,9,12,11], 0xFFDD44)
screen("dc_screen_slop", 0x241B08, 0xFFCC22, [11,7,12,9], 0xFF66AA)
screen("dc_screen_kiosk", 0x081B24, 0x44DDFF, [10,12,7,10], 0x88FFCC)
screen("dc_screen_glitch", 0x240A24, 0xFF33CC, [12,4,11,8], 0xFFFF33)
screen("dc_screen_synth", 0x180B29, 0xCC66FF, [8,12,10,6], 0x38E8FF)
screen("dc_screen_storage", 0x081629, 0x33BBFF, [12,10,12,8], 0x99EEFF)

# 10. Fan blades texture
c = C(16,16, rgba(0x14181F)); c.border(0,0,16,16, rgba(0x3B4654))
c.rect(6,6,10,10, rgba(0x526070))
c.rect(7,1,9,6, rgba(0x38434F)); c.rect(7,10,9,15, rgba(0x38434F))
c.rect(1,7,6,9, rgba(0x38434F)); c.rect(10,7,15,9, rgba(0x38434F))
c.save("dc_fan")

print("Industrial Blockbench texture palette ready!")
