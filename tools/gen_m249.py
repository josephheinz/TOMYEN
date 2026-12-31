"""Builds the M249 SAW, its Weapon Station parts and the M249 ammo box.

Proportions follow a side-on photo of an M249 (about 41 photo pixels to a model pixel): a wide, slab-sided riveted
receiver, a fat polymer stock with a hump and a ribbed buttplate, a chunky ribbed pistol grip, a feed cover hinged at
its front with a full-length rail, the rear aperture sight fixed on the receiver behind it, a carry handle angled up and
forward off to the left of the barrel, a grey perforated heat shield and a railed handguard with the bipod folded under
them, the front sight post on its triangular base atop the gas block, a flash hider, and a tall ammo box under the
receiver, wider than the receiver itself.

The gun's item definition stacks layers, each picked by item model properties (see M249Animation):
  - the body, by tomyen:gun_animation: 0 at rest, 1-6 the charging handle drawn back, 7-12 the feed cover swinging
    open (its back end up, 12 fully open), 13-16 cover open while the box is changed;
  - the ammo box: seated, lowered (14, 15) or gone (16), only with one loaded;
  - the belt: from the box up the left side into the feed tray, with as many rounds as are left once fewer than
    nine remain (tomyen:loaded_rounds), so it shortens as the box runs dry; lifted out and hanging from the box
    while the box is changed (13-15);
  - the bipod, by tomyen:bipod: folded under the handguard (0) through to deployed (3) as the holder crouches;
  - the muzzle flash, by tomyen:muzzle_flash.

The iron sights are a ghost ring and a post: the rear sight is an open octagonal ring the eye looks through (nothing
in front of it rises above the rail), and the front post's tip sits on the ring's centre line, SIGHT_Y.

Model space is in pixels: the bore runs along z at x = 8, y = 9 with the muzzle toward -z, +x is the gun's right.
GunDisplay, GunHands, GunAim, LaserBeams and M249Animation mirror the display transforms, grip points, sight line and
part positions printed or defined here, so move them together. Run tools/gen_attachments.py afterwards: it wraps the
item definition with the attachment layers (and swings the optic up with the feed cover it's railed to)."""
import math, os, sys

sys.path.insert(0, os.path.dirname(__file__))
from gunkit import (Kit, FLASH, check, move, rotate, rx, rz, write, model, ref, EMPTY, range_dispatch, composite,
                    has_component, display, display_matrix, placed, centred, bounds_centre, DIAGONAL, sprite, flash_models,
                    with_flash, mix)

ASSETS = sys.argv[1]
TEX = os.path.join(ASSETS, "textures")
MODELS, ITEMS = os.path.join(ASSETS, "models/item"), os.path.join(ASSETS, "items")

FP_GRIP_TARGET = (-0.022 * 16, 0.119 * 16, 0.156 * 16)
TP_GRIP_TARGET = (0.0, 1.01 + 0.65 * (4.507 - 8), -1.23 + 0.65 * (12.2 - 8))

# Crisp 256x256 Mojang Jappa painterly atlas (16 texels per UV unit; zero random static noise).
K = Kit("m249", "item/m249", seed=249, size=256)

# 5-tone hue-shifted Jappa palettes (cool indigo-slate shadows, airy steel highlights).
STEEL_RAMP = (0x76859E, 0x5A677D, 0x465163, 0x343C4B)        # parkerized cool-slate receiver steel
STEEL_DARK_RAMP = (0x464F60, 0x363E4D, 0x282E3B, 0x1E232E)   # dark blued steel (flash hider, mounts, rails)
STEEL_WORN_RAMP = (0xDCE3EE, 0xB4BFD0, 0x8B96A8, 0x677182)   # brushed bright steel (bipod, rods, levers)
POLY_RAMP = (0x535B6B, 0x3E4554, 0x2F3542, 0x232732)         # matte dark slate polymer (readable, not pitch black)
GREY_RAMP = (0xA6B0C2, 0x828C9E, 0x636C7E, 0x4A5261)         # perforated barrel shroud steel
BOX_RAMP = (0x8CA15E, 0x6F8248, 0x586839, 0x414E29)          # matte olive-drab ammo box
BRASS_RAMP = (0xFFF0A6, 0xF2CC62, 0xCCA034, 0x9C701E)        # gleaming 5.56 brass cases
COPPER_RAMP = (0xF69E6A, 0xDC743E, 0xB85428, 0x8C3A1B)       # bright copper FMJ tips


def ramp4(stops, t):
    """Smoothly sample a 4-stop colour ramp (t in 0..1)."""
    t = max(0.0, min(1.0, t)) * (len(stops) - 1)
    i = min(len(stops) - 2, int(t))
    return mix(stops[i], stops[i + 1], t - i)


def brushed(stops, horiz=True, bevel=0.0, freq=2):
    """Clean brushed metallic/polymer swatch with smooth directional sheen and zero speckle."""
    def f(x, y, w, h):
        a = y / max(1, h - 1)
        b = x / max(1, w - 1)
        across = a if horiz else b
        along = b if horiz else a
        # Subtle layered brush streak wave (periodic, so random sub-cuts blend seamlessly)
        wave = 0.06 * math.sin(across * math.tau * freq + 0.4 * math.sin(along * math.tau))
        wave += 0.03 * math.sin(across * math.tau * (freq * 2.5 + 1))
        t = max(0.0, min(1.0, 0.25 + 0.55 * across + wave))
        if bevel > 0.0:
            if y < 2:
                t = max(0.0, t - bevel)
            elif y >= h - 2:
                t = min(1.0, t + bevel)
        return K.rgb(ramp4(stops, t))
    return f


def ribs(stops, vertical=True, period=12):
    """Smooth rounded molded ribs (pistol grip/buttplate along v, handguard/carry handle along u)."""
    def f(x, y, w, h):
        pos = (y if vertical else x) % period
        phase = pos / max(1, period - 1)
        if pos == 0:
            t = 0.96
        elif pos == 1:
            t = 0.08
        else:
            t = 0.25 + 0.45 * phase
        # Gentle cross-sheen
        cross = (x / max(1, w - 1)) if vertical else (y / max(1, h - 1))
        t = max(0.0, min(1.0, t + 0.10 * (cross - 0.5)))
        return K.rgb(ramp4(stops, t))
    return f


def heat_shield_holes(x, y, w, h):
    """Perforated ventilated barrel shroud: two crisp staggered rows of rounded slots with beveled rims."""
    base_t = 0.12 + 0.65 * (y / max(1, h - 1)) + 0.04 * math.sin(x * math.tau / 16.0)
    # Soft top/bottom edge bevel across the whole shroud panel
    if y <= 1:
        base_t = 0.04
    elif y >= h - 2:
        base_t = 0.88
    # Two clean rows of rounded rectangular cooling slots
    for row_y in (9, 22):
        cell_w = 16
        shift = 0 if row_y == 9 else 8
        cx = ((x + shift) % cell_w) - cell_w * 0.5
        cy = y - row_y
        # Superellipse slot distance
        dx = abs(cx) / 4.2
        dy = abs(cy) / 3.4
        d = (dx ** 2.6 + dy ** 2.6) ** (1.0 / 2.6)
        if d < 0.88:
            # Deep recessed shadow inside cooling hole, faint dark rim at top
            return K.rgb(0x0E1118 if cy < 0 else 0x161B24)
        if d < 1.18:
            # Soft chamfered bevel lip: darker above, subtle highlight below
            return K.rgb(0x343B4A if cy < 0 else 0xBAC4D6)
    return K.rgb(ramp4(GREY_RAMP, base_t))


def flash_hider_slots(x, y, w, h):
    """Birdcage flash hider with crisp longitudinal slots and dark beveled edges."""
    t = 0.18 + 0.55 * (x / max(1, w - 1)) + 0.05 * math.sin(y * math.tau / 10.0)
    if 6 <= y <= h - 7:
        slot_x = x % 16
        if 5 <= slot_x <= 10:
            return K.rgb(0x0B0D12)
        if slot_x == 4:
            return K.rgb(0x181D26)
        if slot_x == 11:
            return K.rgb(0x525D70)
    return K.rgb(ramp4(STEEL_DARK_RAMP, t))


def picatinny_rail(x, y, w, h):
    """Crisp machined Picatinny rail lugs with top highlight bevels and deep cross-slots."""
    slot = x % 12
    across = y / max(1, h - 1)
    if slot < 4:
        return K.rgb(0x181D27 if slot == 0 else 0x222835)
    if slot == 4:
        return K.rgb(0x5A667C if across < 0.6 else 0x454F61)
    if slot == 11:
        return K.rgb(0x2B3240)
    return K.rgb(ramp4(STEEL_DARK_RAMP, 0.10 + 0.55 * across))


def bore_crown(x, y, w, h):
    """Crisp dark muzzle bore with machined beveled steel crown ring."""
    d = math.hypot(x - (w - 1) / 2.0, y - (h - 1) / 2.0) / (w * 0.5)
    if d < 0.58:
        return K.rgb(0x06070A)
    if d < 0.72:
        # Inner bevel facing light from top-left
        ang = math.atan2(y - h * 0.5, x - w * 0.5)
        return K.rgb(mix(0x8894AA, 0x242A36, 0.5 + 0.5 * math.cos(ang + 0.8)))
    return K.rgb(ramp4(STEEL_DARK_RAMP, 0.35 + 0.4 * d))


def rivet_head(x, y, w, h):
    """Domed brushed steel rivet head with soft AO ring."""
    cx, cy = (w - 1) / 2.0, (h - 1) / 2.0
    d = math.hypot(x - cx, y - cy) / (w * 0.5)
    if d > 0.88:
        return K.rgb(0x252B36)
    if d > 0.68:
        return K.rgb(0x465063)
    # Specular dome highlight offset top-left
    hd = math.hypot(x - (cx - 4.0), y - (cy - 4.0)) / (w * 0.42)
    return K.rgb(ramp4(STEEL_WORN_RAMP, max(0.0, min(0.85, hd))))


def box_mouth(x, y, w, h):
    """Recessed ammo box feed mouth with beveled olive rim."""
    if x < 4 or x >= w - 4 or y < 4 or y >= h - 4:
        t = 0.25 if (y < 4 or x < 4) else 0.8
        return K.rgb(ramp4(BOX_RAMP, t))
    if x < 7 or x >= w - 7 or y < 7 or y >= h - 7:
        return K.rgb(0x2A331C)
    return K.rgb(0x0D100C)


def box_stencil(x, y, w, h):
    """Matte olive-drab 200-round ammo box side: molded ribs, soft bevels, cream NATO stencil stripe & markings."""
    t = 0.22 + 0.50 * (y / max(1, h - 1))
    # Soft outer rim bevel
    if x <= 1 or y <= 1:
        t = 0.08
    elif x >= w - 2 or y >= h - 2:
        t = 0.90
    # Subtle molded structural frame recessed inside the box face
    if 6 <= x <= w - 7 and y in (6, 7, h - 8, h - 7):
        t = 0.78 if y in (6, h - 7) else 0.14
    if 12 <= y <= 13 and 10 <= x <= w - 11:
        t = 0.82
    if 46 <= y <= 47 and 10 <= x <= w - 11:
        t = 0.18
    # Vertical reinforcing rib near back/front
    if x in (8, w - 9) and 8 <= y <= h - 9:
        t = 0.65
    col = ramp4(BOX_RAMP, t)
    # Crisp matte cream stencil stripe + block markings ("5.56 / 200 RD")
    if 19 <= y <= 24 and 14 <= x <= w - 15:
        if y in (19, 24):
            col = 0xD2C8A8
        else:
            # Clean broken stencil bar glyphs
            gx = (x - 14) % 10
            if gx < 7:
                col = 0xEFE7CC
    if 28 <= y <= 31 and 14 <= x <= w - 38:
        col = 0xDDD4B4 if ((x - 14) % 6 < 4) else col
    # Subtle bright amber ammunition indicator band near bottom-right
    if 38 <= y <= 41 and 14 <= x <= w - 15:
        col = 0xDFB848 if x < w - 34 else 0x526236
    # Subtle top-right latch clasp highlight
    if 8 <= y <= 11 and w // 2 - 12 <= x <= w // 2 + 12:
        col = ramp4(STEEL_DARK_RAMP, 0.25 if y == 8 else 0.7)
    return K.rgb(col)


K.swatch("steel", 0, 0, 8, 2, brushed(STEEL_RAMP, horiz=True, bevel=0.14, freq=3))
K.swatch("steel_dark", 8, 0, 12, 2, brushed(STEEL_DARK_RAMP, horiz=True, bevel=0.12, freq=2))
K.swatch("steel_worn", 12, 0, 16, 2, brushed(STEEL_WORN_RAMP, horiz=True, bevel=0.16, freq=3))
K.swatch("poly", 0, 2, 4, 4, brushed(POLY_RAMP, horiz=True, bevel=0.10, freq=2))
K.swatch("ribs_v", 4, 2, 8, 4, ribs(POLY_RAMP, vertical=True, period=8))
K.swatch("ribs_u", 8, 2, 12, 4, ribs(POLY_RAMP, vertical=False, period=10))
K.swatch("grey", 12, 2, 16, 4, brushed(GREY_RAMP, horiz=True, bevel=0.14, freq=2))
K.swatch("dots", 0, 4, 8, 6, heat_shield_holes, picture=True)
K.swatch("box", 8, 4, 12, 6, brushed(BOX_RAMP, horiz=True, bevel=0.10, freq=2))
K.swatch("box_edge", 12, 4, 14, 6, lambda x, y, w, h: K.rgb(ramp4(BOX_RAMP, 0.08 if y < 4 else 0.35 if y < h - 4 else 0.85)))
K.swatch("brass", 14, 4, 16, 6, lambda x, y, w, h: K.rgb(ramp4(BRASS_RAMP, 0.08 + 0.82 * abs((y / max(1, h - 1)) - 0.32) * 1.4)))
K.swatch("copper", 0, 6, 2, 8, lambda x, y, w, h: K.rgb(ramp4(COPPER_RAMP, 0.08 + 0.84 * abs((y / max(1, h - 1)) - 0.3) * 1.4)))
K.swatch("link", 2, 6, 4, 8, lambda x, y, w, h: K.rgb(ramp4(STEEL_DARK_RAMP, 0.25 if (y // 4) % 2 == 0 else 0.78)))
K.swatch("rubber", 4, 6, 6, 8, ribs((0x3A404D, 0x2A2F3A, 0x1D2029, 0x12141B), vertical=True, period=8))
K.swatch("bore", 6, 6, 8, 8, bore_crown, picture=True)
K.swatch("slots", 8, 6, 12, 8, flash_hider_slots, picture=True)
K.swatch("rail", 12, 6, 16, 8, picatinny_rail, picture=True)
K.swatch("chamber", 0, 8, 2, 10, lambda x, y, w, h: K.rgb(0x11151D if y < 6 else 0x0A0C11))
K.swatch("rivet", 2, 8, 4, 10, rivet_head, picture=True)
K.swatch("sight", 4, 8, 6, 10, brushed((0x2C3340, 0x1F242E, 0x161921, 0x101319), horiz=True, bevel=0.06, freq=2))
K.swatch("box_mouth", 6, 8, 10, 10, box_mouth, picture=True)
K.swatch("box_stencil", 0, 10, 8, 14, box_stencil, picture=True)
K.save(TEX)

BX, BY = 8.0, 9.0
MUZZLE = -15.9
RECEIVER = (6.7, 20.4)
HANDLE_TRAVEL = 4.0
HINGE = (8.0, 10.6, 7.3)           # the feed cover's hinge, at its front
COVER_OPEN = 75.0                   # its back end swings up this far
SIGHT_Y = 11.95                     # the sight line: the rear ring's centre and the front post's tip
REAR_SIGHT_Z = 18.1                 # the rear ring
FRONT_SIGHT_Z = -5.7                # the front post
GRIP = (8.0, 4.0, 16.4)             # the shooting hand on the pistol grip
SUPPORT = (8.0, 6.1, 2.0)           # the off hand under the heat shield
BIPOD_PIVOT_Z = -5.7
BELT_PITCH = 0.46
BELT_MAX = 9
RAIL = (9.6, 16.4, 11.4)            # front, back and top of the cover's rail


# ------------------------------------------------------------------------------------------------- barrel group


def barrel():
    out = []
    K.rod(out, MUZZLE, -13.9, 0.5, "steel_dark", cx=BX, cy=BY, mark="slots", name="flash_hider")
    K.sticker(out, BX - 0.36, BY - 0.36, MUZZLE - 0.03, BX + 0.36, BY + 0.36, MUZZLE - 0.02, "bore", "north")
    K.rod(out, -13.9, RECEIVER[0] + 0.3, 0.38, "steel", cx=BX, cy=BY, name="barrel", caps=(False, False))
    # Gas block and regulator; on it the front sight's triangular base, its protective ears, and the post.
    K.chamfered(out, 7.35, 7.4, -6.6, 8.65, 9.6, -4.8, 0.2, "steel", name="gas_block")
    K.box(out, 7.6, 7.0, -7.1, 8.4, 7.8, -6.6, "steel_worn", name="gas_regulator")
    K.box(out, 7.55, 9.6, -6.5, 8.45, 10.2, -4.9, "steel_dark", name="front_sight_base")
    for z_foot, lean in ((-6.45, 24.0), (-4.95, -24.0)):
        leg = []
        K.box(leg, 7.6, 9.9, z_foot - 0.25, 8.4, 11.3, z_foot + 0.25, "steel_dark", name="front_sight_base")
        out += rotate(leg, rx(lean), (8.0, 9.9, z_foot))
    for x0 in (7.25, 8.5):
        K.box(out, x0, 10.6, FRONT_SIGHT_Z - 0.35, x0 + 0.25, SIGHT_Y + 0.1, FRONT_SIGHT_Z + 0.35, "sight", name="front_sight_ear")
    K.box(out, 7.8, 10.7, FRONT_SIGHT_Z - 0.18, 8.2, SIGHT_Y, FRONT_SIGHT_Z + 0.18, "sight", name="front_sight_post")
    # Bipod mount and yoke under the gas block.
    K.box(out, 7.2, 6.6, -6.4, 8.8, 7.4, -5.0, "steel_dark", name="bipod_mount")
    K.box(out, 6.6, 6.0, -6.0, 9.4, 6.6, -5.4, "steel_dark", name="bipod_yoke")
    # Handguard: a railed front section, then the grey perforated heat shield back to the receiver.
    K.chamfered(out, 6.6, 6.1, -3.0, 9.4, 9.0, 1.2, 0.45, "ribs_u", cap="poly", up="poly", down="poly", name="handguard")
    K.chamfered(out, 6.6, 6.1, 1.2, 9.4, 9.0, RECEIVER[0], 0.45, "dots", cap="grey", up="grey", down="grey", name="heat_shield")
    for x0 in (6.35, 9.4):
        K.box(out, x0, 7.15, -2.4, x0 + 0.25, 7.85, 0.9, "rail", name="handguard_rail")
    K.box(out, 9.4, 8.05, 1.6, 9.45, 8.55, 5.8, "steel_dark", name="heat_shield_slot")
    # Carry handle: a clamp on the barrel, and the handle swung up and forward off to the left, clear of the sights.
    K.rod(out, 4.6, 6.2, 0.55, "steel_dark", cx=BX, cy=BY, name="carry_handle_clamp")
    handle = []
    K.box(handle, 6.55, 9.0, 5.0, 6.95, 12.2, 5.4, "steel_dark", name="carry_handle_arm")
    K.chamfered(handle, 6.35, 11.95, 1.9, 7.15, 12.75, 5.6, 0.25, "ribs_u", cap="poly", up="poly", down="poly", name="carry_handle")
    rotate(handle, rx(-22), (6.75, 9.3, 5.2))
    out += rotate(handle, rz(32), (6.75, 9.3, 5.2))
    return out


def bipod(frac):
    """The bipod's legs, folded back under the handguard (0) or swung down and splayed (1)."""
    out = []
    for side in (-1, 1):
        x0 = 6.8 if side < 0 else 8.8
        leg = []
        K.box(leg, x0, 5.65, BIPOD_PIVOT_Z - 0.2, x0 + 0.4, 6.05, 3.9, "steel_worn", name="bipod_leg")
        K.box(leg, x0 - 0.05, 5.6, 2.2, x0 + 0.45, 6.1, 3.95, "grey")
        K.box(leg, x0 - 0.08, 5.55, 3.95, x0 + 0.48, 6.15, 4.5, "rubber", name="bipod_foot")
        pivot = (x0 + 0.2, 5.85, BIPOD_PIVOT_Z)
        rotate(leg, rx(90 * frac), pivot)
        rotate(leg, rz(12 * frac * side), pivot)
        out += leg
    return out


# ----------------------------------------------------------------------------------------------- receiver group


def cover(angle):
    """The feed cover and its rail, its back end swung up by `angle` degrees about the hinge at its front."""
    out = []
    K.chamfered(out, 6.6, 10.3, HINGE[2] - 0.1, 9.4, 10.9, 17.0, 0.25, "steel", name="feed_cover")
    K.box(out, 7.4, 10.9, 16.45, 8.6, 11.2, 17.0, "steel_worn", name="cover_latch")
    K.box(out, 7.25, 10.9, RAIL[0], 8.75, RAIL[2], RAIL[1], "rail", name="cover_rail")
    K.rod(out, HINGE[2] - 0.35, HINGE[2] + 0.35, 0.3, "steel_worn", cx=9.45, cy=HINGE[1])
    return rotate(out, rx(-angle), HINGE) if angle else out


def rivets(out, x, face, points):
    for y, z in points:
        K.box(out, x - 0.08 if face == "west" else x, y - 0.17, z - 0.17, x + 0.08 if face == "east" else x, y + 0.17, z + 0.17,
              "steel_worn", **{face: "rivet"})


def receiver(handle):
    out = []
    z0, z1 = RECEIVER
    K.chamfered(out, 6.55, 6.0, z0, 9.45, 10.3, z1, 0.35, "steel", name="receiver")
    K.chamfered(out, 6.85, 7.5, z0 - 0.5, 9.15, 10.0, z0 + 0.1, 0.27, "steel_worn", name="trunnion")
    # The side plates: a raised strip along each, rivets and pins.
    for x, face in ((9.45, "east"), (6.55, "west")):
        K.box(out, min(x, x + (0.07 if face == "east" else -0.07)), 9.0, 7.2, max(x, x + (0.07 if face == "east" else -0.07)), 9.25, 19.8,
              "steel_worn", name="side_strip")
        rivets(out, x, face, [(9.7, 8.0), (9.7, 13.0), (9.7, 19.4), (7.9, 12.4), (6.7, 8.3), (6.7, 13.6), (6.7, 17.2),
                              (7.6, 19.6), (8.4, 15.6)])
    # The belt goes in on the left; the charging handle runs in a slot on the right.
    K.sticker(out, 6.52, 9.5, 8.4, 6.55, 10.25, 11.2, "chamber", "west", name="feed_opening")
    K.sticker(out, 9.45, 8.25, 7.0, 9.48, 8.95, 12.4, "chamber", "east", name="charging_slot")
    K.box(out, 9.48, 8.2, 7.2 + handle, 10.05, 9.0, 8.1 + handle, "steel_worn", name="charging_handle")
    K.box(out, 10.05, 8.35, 7.3 + handle, 10.35, 8.85, 8.0 + handle, "steel_dark")
    # The rear sight, fixed on the receiver behind the cover: a block, two ears, and the open ghost ring between them.
    K.box(out, 7.2, 10.3, 17.15, 8.8, 11.4, 19.4, "steel_dark", name="rear_sight_base")
    for x0 in (6.95, 8.75):
        K.box(out, x0, 11.4, REAR_SIGHT_Z - 0.5, x0 + 0.3, SIGHT_Y + 0.75, REAR_SIGHT_Z + 0.5, "sight", name="rear_sight_ear")
    inner, thick = 0.3, 0.3
    width = 2 * (inner + thick) * math.tan(math.pi / 8) + 0.02
    for k in range(8):
        K.box(out, BX - width / 2, SIGHT_Y + inner, REAR_SIGHT_Z - 0.15, BX + width / 2, SIGHT_Y + inner + thick, REAR_SIGHT_Z + 0.15,
              "sight", rot=("z", k * 45.0, (BX, SIGHT_Y, REAR_SIGHT_Z)) if k else None, name="rear_sight_ring")
    # Trigger guard and trigger.
    K.box(out, 7.55, 4.0, 11.6, 8.45, 4.35, 14.7, "poly", name="trigger_guard")
    K.box(out, 7.55, 4.35, 11.6, 8.45, 6.0, 11.95, "poly")
    K.box(out, 7.82, 4.6, 12.7, 8.18, 6.0, 13.05, "steel_worn", rot=("x", -10, (8.0, 6.0, 12.9)), name="trigger")
    K.box(out, 6.45, 6.6, 15.0, 9.55, 6.95, 15.35, "steel_dark", name="safety")
    # The chunky ribbed pistol grip, raked back and flared at the bottom.
    grip = []
    K.chamfered(grip, 7.0, 1.4, 14.6, 9.0, 6.0, 17.3, 0.5, "poly", cap="poly", north="ribs_v", south="ribs_v", name="pistol_grip")
    K.chamfered(grip, 6.9, 1.0, 14.4, 9.1, 1.5, 17.6, 0.3, "poly", name="pistol_grip_base")
    out += rotate(grip, rx(-18), (8.0, 6.0, 15.9))
    return out


def stock():
    """The fat polymer stock with brushed steel folding-stock rail struts, a humped comb, a deep belly down to the toe,
    and the ribbed buttplate with its sling loop."""
    out = []
    # Brushed steel folding hinge block right behind the receiver.
    K.chamfered(out, 6.65, 5.9, 20.1, 9.35, 10.1, 20.9, 0.35, "steel_worn", name="stock_hinge")
    neck = []
    K.chamfered(neck, 6.8, 5.6, 20.8, 9.2, 10.0, 23.6, 0.5, "poly", name="stock_neck")
    out += rotate(neck, rx(14), (8.0, 10.0, 20.1))
    K.chamfered(out, 6.8, 5.2, 22.4, 9.2, 9.05, 26.8, 0.5, "poly", name="stock")
    # Crisp brushed-steel folding stock guide rails hugging both flanks.
    for x0 in (6.58, 9.22):
        K.box(out, x0, 7.65, 20.85, x0 + 0.2, 8.15, 26.9, "steel_worn", name="stock_rail")
    K.chamfered(out, 6.75, 3.4, 26.5, 9.25, 9.6, 30.7, 0.6, "poly", name="stock_hump")
    belly = []
    K.chamfered(belly, 6.85, 3.4, 20.8, 9.15, 6.2, 27.2, 0.5, "poly", name="stock_belly")
    out += rotate(belly, rx(21), (8.0, 3.4, 27.2))
    # Brushed steel buttplate collar frame + ribbed rubber shoulder pad.
    K.chamfered(out, 6.72, 3.18, 30.45, 9.28, 9.82, 30.78, 0.3, "steel_worn", name="buttplate_collar")
    K.chamfered(out, 6.7, 3.15, 30.78, 9.3, 9.85, 31.38, 0.3, "ribs_v", cap="rubber", south="rubber", name="buttplate")
    K.box(out, 7.75, 9.85, 30.75, 8.25, 10.3, 31.2, "steel_worn", name="sling_loop")
    return out


# --------------------------------------------------------------------------------------------- box and belt


BOX_Z = (8.1, 11.4)


def ammo_box(drop=0.0):
    """The tall plastic box under the receiver, wider than the receiver."""
    out = []
    z0, z1 = BOX_Z
    K.chamfered(out, 5.55, -1.4, z0, 9.75, 5.55, z1, 0.45, "box", east="box_stencil", west="box_stencil", up="box", name="ammo_box")
    K.box(out, 5.45, 5.55, z0 - 0.05, 9.85, 5.95, z1 + 0.05, "box_edge", name="ammo_box_lid")
    K.sticker(out, 5.75, 5.96, z0 + 0.4, 6.65, 5.98, z1 - 0.3, "box_mouth", "up", name="ammo_box_mouth")
    K.box(out, 7.3, 5.95, z0 + 0.6, 9.1, 6.02, z1 - 0.6, "steel_dark", name="ammo_box_clip")
    return move(out, dx=-0.4 * drop / 3.0, dy=-drop)


def bezier(p0, p1, p2, t):
    return tuple((1 - t) ** 2 * p0[i] + 2 * (1 - t) * t * p1[i] + t * t * p2[i] for i in range(2))


def along(p0, p1, p2, spacing, count):
    """count points spaced along a quadratic curve from p0, with the curve's direction (degrees) at each."""
    samples = [bezier(p0, p1, p2, i / 400) for i in range(401)]
    out, travelled, want = [], 0.0, 0.0
    for a, b in zip(samples, samples[1:]):
        seg = math.dist(a, b)
        while len(out) < count and travelled + seg >= want:
            t = (want - travelled) / seg if seg else 0
            x, y = a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t
            out.append((x, y, math.degrees(math.atan2(b[1] - a[1], b[0] - a[0]))))
            want += spacing
        travelled += seg
    return out


ROUND_Z = (8.4, 9.05, 10.95)        # bullet tip, case mouth, case head


def cartridge(out, x, y, angle):
    """One linked 5.56 round lying along z (bullet forward), turned to the belt's run."""
    tip, mouth, head = ROUND_Z
    r = []
    K.box(r, x - 0.21, y - 0.21, mouth, x + 0.21, y + 0.21, head, "brass", name="round")
    K.box(r, x - 0.14, y - 0.14, tip, x + 0.14, y + 0.14, mouth, "copper")
    K.box(r, x - 0.25, y - 0.25, 9.6, x + 0.25, y + 0.25, 9.9, "link", north=None, south=None)
    K.box(r, x - 0.25, y - 0.25, 10.35, x + 0.25, y + 0.25, 10.65, "link", north=None, south=None)
    out += rotate(r, rz(angle - 90), (x, y, 9.6))


FEED = (6.3, 10.0)
MOUTH = (6.15, 6.05)


def belt(n):
    """The belt with n rounds still out of the box, hugging the receiver's left side up into the feed (rounds nearest
    the feed first), and the round on the feed tray."""
    out = []
    for x, y, a in along(FEED, (5.75, 8.1), MOUTH, BELT_PITCH, n):
        cartridge(out, x, y, a)
    tip, mouth, head = ROUND_Z
    K.box(out, 7.0, 10.3, mouth, 7.42, 10.72, head, "brass", name="tray_round")
    K.box(out, 7.07, 10.37, tip, 7.35, 10.65, mouth, "copper")
    return out


def hanging_belt(drop):
    """Lifted off the tray: the belt's end hangs out of the box mouth where the hand holds it."""
    out = []
    for x, y, a in along((4.5, 9.4), (4.8, 6.8), MOUTH, BELT_PITCH, 8):
        cartridge(out, x, y, a)
    return move(out, dx=-0.4 * drop / 3.0, dy=-drop)


# --------------------------------------------------------------------------------------------------- output


def gun_displays(elements, fp_scale, gui_scale):
    fp_rot = [0, -8, 0]
    fp = display(fp_rot, placed(fp_rot, fp_scale, GRIP, FP_GRIP_TARGET), fp_scale)
    tp = display([0, 0, 0], placed([0, 0, 0], 0.62, GRIP, TP_GRIP_TARGET), 0.62)
    c = bounds_centre(elements)
    gui_rot = [0, -90, 0]
    return {
        "thirdperson_righthand": tp, "thirdperson_lefthand": tp,
        "firstperson_righthand": fp, "firstperson_lefthand": fp,
        "gui": display(gui_rot, centred(gui_rot, gui_scale, c), gui_scale),
        "ground": display([0, 0, 0], centred([0, 0, 0], 0.32, c, 2.0), 0.32),
        "fixed": display(gui_rot, centred(gui_rot, gui_scale * 1.3, c), gui_scale * 1.3),
    }


def part_displays(elements, scale):
    c = bounds_centre(elements)
    return {
        "gui": display(DIAGONAL, centred(DIAGONAL, scale, c), scale),
        "ground": display([0, 0, 0], centred([0, 0, 0], scale * 0.7, c, 2.0), scale * 0.7),
        "fixed": display(DIAGONAL, centred(DIAGONAL, scale * 1.2, c), scale * 1.2),
        "thirdperson_righthand": display([0, 0, 0], centred([0, 0, 0], scale * 0.8, c, 2.0), scale * 0.8),
        "thirdperson_lefthand": display([0, 0, 0], centred([0, 0, 0], scale * 0.8, c, 2.0), scale * 0.8),
        "firstperson_righthand": display([0, -8, 0], centred([0, -8, 0], scale * 0.8, c, 3.0), scale * 0.8),
        "firstperson_lefthand": display([0, -8, 0], centred([0, -8, 0], scale * 0.8, c, 3.0), scale * 0.8),
    }


def fp_point(displays, p):
    t = displays["firstperson_righthand"]
    m = display_matrix(t["rotation"])
    s = t["scale"][0]
    c = [v - 8 for v in p]
    return [round((t["translation"][i] + sum(m[i][k] * c[k] for k in range(3)) * s) / 16, 4) for i in range(3)]


def body(handle=0.0, angle=0.0):
    return barrel() + receiver(handle) + cover(angle) + stock()


everything = body() + ammo_box() + belt(BELT_MAX) + bipod(1.0) + bipod(0.0) + cover(COVER_OPEN) + hanging_belt(0)
DISPLAYS = gun_displays(everything, 0.5, 0.3)


def out_model(name, elements):
    check(name, elements)
    write(os.path.join(MODELS, name + ".json"), model(K, elements, DISPLAYS))
    return ref(name)


rest = out_model("m249", body())
handle_frames = [out_model(f"m249_c{k}", body(handle=HANDLE_TRAVEL * k / 6)) for k in range(1, 7)]
cover_frames = [out_model(f"m249_o{k}", body(angle=COVER_OPEN * k / 6)) for k in range(1, 7)]
body_layer = range_dispatch("tomyen:gun_animation",
                            [(k - 0.5, handle_frames[k - 1]) for k in range(1, 7)]
                            + [(k - 0.5, cover_frames[k - 7]) for k in range(7, 13)]
                            + [(12.5, cover_frames[-1]), (16.5, rest)], rest)

seated = out_model("m249_box", ammo_box())
box_layer = range_dispatch("tomyen:gun_animation", [
    (13.5, out_model("m249_box_lowered_1", ammo_box(1.5))), (14.5, out_model("m249_box_lowered_2", ammo_box(3.0))),
    (15.5, EMPTY), (16.5, seated)], seated)

belts = range_dispatch("tomyen:loaded_rounds", [(n - 0.5, out_model(f"m249_belt_{n}", belt(n))) for n in range(1, BELT_MAX + 1)], EMPTY)
belt_layer = range_dispatch("tomyen:gun_animation", [
    (12.5, out_model("m249_belt_hanging_0", hanging_belt(0))), (13.5, out_model("m249_belt_hanging_1", hanging_belt(1.5))),
    (14.5, out_model("m249_belt_hanging_2", hanging_belt(3.0))), (15.5, EMPTY), (16.5, belts)], belts)

bipod_layer = range_dispatch("tomyen:bipod", [(k - 0.5, out_model(f"m249_bipod_{k}", bipod(k / 3))) for k in range(1, 4)],
                             out_model("m249_bipod_0", bipod(0.0)))

gun = has_component("tomyen:loaded_magazine", composite(body_layer, box_layer, belt_layer, bipod_layer),
                    composite(body_layer, bipod_layer))
flashes = flash_models(MODELS, "m249", MUZZLE, BY, DISPLAYS)
write(os.path.join(ITEMS, "m249.json"), {"model": with_flash(gun, flashes, ("tomyen:suppressor", "tomyen:oil_can_suppressor"))})
FLASH.save(TEX)

# Weapon Station parts.
for name, elements, scale in (("m249_receiver", receiver(0) + cover(0) + stock(), 0.42),
                              ("m249_barrel", barrel() + bipod(0.0), 0.4)):
    check(name, elements)
    write(os.path.join(MODELS, name + ".json"), model(K, elements, part_displays(elements, scale)))
    write(os.path.join(ITEMS, name + ".json"), {"model": ref(name)})

# The ammo box item: a flat sprite like the other magazines, with brass showing at the mouth once it's packed.
PAL = {"o": K.rgb(0x6F8248), "d": K.rgb(0x414E29), "l": K.rgb(0x8CA15E), "s": K.rgb(0xEFE7CC), "k": K.rgb(0x161B14),
       "b": K.rgb(0xCCA034), "B": K.rgb(0xF2CC62), "c": K.rgb(0xDC743E), "x": K.rgb(0x363E4D), "m": K.rgb(0x161B14)}
TOP_EMPTY = ["................", "................", "................", "....xx....xx....", "...dllllllllld..",
             "...dmmllllllld.."]
TOP_FULL = ["....cBc.........", "...cBbBc........", "....BbB.........", "....BbBx...xx...", "...dBbllllllld..",
            "...dBbmlllllld.."]
BODY = ["...doooooooood..", "...dossssssood..", "...doooooooood..", "...dossssoooood.", "...doooooooood..",
        "...doooooooood..", "...doooooooood..", "...dddooooodd...", "....ddddddddd...", "................"]
BODY = [(row + "................")[:16] for row in BODY]
for name, top in (("m249_ammo_box", TOP_EMPTY), ("m249_ammo_box_loaded", TOP_FULL)):
    sprite(os.path.join(TEX, f"item/{name}.png"), top + BODY, PAL)
    write(os.path.join(MODELS, name + ".json"), {"parent": "minecraft:item/generated", "textures": {"layer0": "tomyen:item/" + name}})
write(os.path.join(ITEMS, "m249_ammo_box.json"), {"model": has_component("tomyen:magazine_contents", ref("m249_ammo_box_loaded"),
                                                                         ref("m249_ammo_box"))})

t = DISPLAYS["firstperson_righthand"]
print(f"m249: {len(body())} elements; firstperson {t['translation']} rot {t['rotation']} scale {t['scale'][0]}")
print(f"   grip {fp_point(DISPLAYS, GRIP)}  support {fp_point(DISPLAYS, SUPPORT)}")
print(f"   sight window (8, {SIGHT_Y}, {REAR_SIGHT_Z}); optic mount front {RAIL[0]} top {RAIL[2]}")
