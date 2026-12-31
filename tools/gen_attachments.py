"""Generates gun attachment models, wraps each gun's item model so fitted attachments render, and paints textures."""
import json, math, os, struct, sys, zlib, random
from collections import OrderedDict

sys.path.insert(0, os.path.dirname(__file__))
import gunkit

ASSETS = sys.argv[1]  # .../assets/tomyen
MODELS = os.path.join(ASSETS, "models/item")
ITEMS = os.path.join(ASSETS, "items")
TEX = os.path.join(ASSETS, "textures")

# Red dot positions are mirrored in GunAim (window centre and eye distance), so move both together.
# Mount points in each gun's model space (pixels; muzzle toward -z, x centred on 8):
#   muzzle (z, y) and suppressor length, laser (front z, underside y), optic (front z, top y),
#   grip (centre z, underside y: on the rail behind the laser, clear of the magazine)
GUNS = {
    "glock":        dict(muzzle=(0.0, 10.1), sup=5.5, laser=(0.4, 8.0),  optic=(9.8, 11.2), switch=True),
    "m1911":        dict(muzzle=(-8.5, 10.0), sup=5.5, laser=(-6.0, 8.0), optic=(1.8, 11.0)),
    "revolver_357": dict(muzzle=None, laser=(-8.6, 8.5), optic=(-0.6, 11.7)),
    "mac10":        dict(muzzle=(-9.0, 8.6), sup=6.0, laser=(-8.8, 8.15), optic=(-0.5, 10.4), grip=(-5.0, 7.0)),
    "mp5":          dict(muzzle=(-13.0, 8.75), sup=6.5, laser=(-7.5, 6.5), optic=(3.0, 10.3), grip=(-2.5, 6.5)),
    "m4":           dict(muzzle=(-14.0, 8.0), sup=7.5, laser=(-6.5, 6.1), optic=(5.0, 10.4), grip=(-1.5, 6.1)),
    "akm":          dict(muzzle=(-13.0, 8.2), sup=7.5, laser=(-1.0, 6.6), optic=(10.0, 10.2), grip=(3.2, 6.6)),
    "galil":        dict(muzzle=(-15.0, 8.2), sup=7.5, laser=(-2.0, 6.6), optic=(3.3, 10.2), grip=(1.8, 6.6)),
    "awp":          dict(muzzle=(-16.0, 8.9), sup=9.0, laser=(-6.5, 6.5), optic=None, grip=(-2.5, 6.5)),
    # Shotguns: an optic on the receiver, a laser on the barrel clamp under the magazine tube (see gen_shotguns.py).
    "remington_870": dict(muzzle=None, laser=(-13.1, 6.55), optic=(7.4, 10.1)),
    "spas12":       dict(muzzle=None, laser=(-12.85, 6.95), optic=(7.5, 10.6)),
    # The M249's optic sits on the feed cover's rail (see gen_m249.py and COVER_HINGE below).
    "m249":         dict(muzzle=(-15.9, 9.0), sup=7.5, laser=(-2.6, 6.1), optic=(9.6, 11.4), grip=(3.0, 6.1)),
}
# Iron sights (by element name) taken off a gun while an optic is fitted, and parts cut down to sit flush instead.
IRON_SIGHTS = {
    "glock": ["front_sight", "rear_sight"],
    "m1911": ["front_sight", "rear_sight"],
    "revolver_357": ["front_sight", "rear_sight"],
    "mac10": ["front_sight", "rear_sight"],
    "mp5": ["front_hood_left", "front_hood_right", "front_hood_top", "front_sight_post", "rear_sight_base", "rear_sight_drum"],
    "m4": ["front_sight_tower", "front_sight_post", "rear_sight", "rear_sight_aperture"],
    "akm": ["front_sight_post", "front_sight_ear_left", "front_sight_ear_right", "rear_sight_leaf"],
    "galil": ["front_sight_post", "front_sight_ears", "carry_handle", "carry_handle~l", "carry_handle~r", "carry_handle~bpp",
              "carry_handle~bnp", "rear_sight"],
    "spas12": ["front_sight", "front_sight_ear", "rear_sight_base", "rear_sight", "rear_sight_aperture", "rear_sight_ear"],
    "m249": ["front_sight_post", "rear_sight_ring", "rear_sight_ear"],
}
# The AK's rear sight block also carries the gas tube, so it stays, cut down to just under the dust cover's top.
IRON_SIGHT_TRIMS = {"akm": {"rear_sight_base": 10.18}}

# The Gunsmith set (tools/gen_gunsmith.py): its own guns take only Gunsmith attachments (own=True). GUNSMITH lists which of
# those each gun takes, and where they mount (pixels, as above), mirroring the fit lists in gunsmith/Gunsmith.java:
#   scope2 / scope4: on the optic mount; flashlight: on the laser's mount; bipod: (front z, underside y);
#   sling: front and rear swivels ((z, y), (z, y)); bayonet: (ring z, ring centre y, ring radius, blade top y, handle length);
#   choke: (muzzle z, bore y, barrel radius); compensator: on the muzzle mount.
GUNS.update({
    "lever_action": dict(own=True, muzzle=None, laser=(-11.2, 8.5), optic=(0.6, 11.0)),
    "harpoon_gun": dict(own=True, muzzle=None, laser=(-6.9, 7.07), optic=None),
    "nail_gun": dict(own=True, muzzle=None, laser=(-9.0, 8.2), optic=None),
})
IRON_SIGHTS["lever_action"] = ["rear_sight"]
GUNSMITH = {
    "m4": dict(scope2=True, scope4=True, flashlight=True, bipod=(-6.5, 6.1), sling=((-2.0, 6.1), (21.5, 5.0)),
               bayonet=(-11.4, 8.0, 0.55, 7.3, 2.6), compensator=True),
    "akm": dict(scope2=True, scope4=True, flashlight=True, bipod=(-1.0, 6.6), sling=((-4.0, 7.8), (23.0, 5.6)),
                bayonet=(-11.5, 8.2, 0.55, 7.5, 1.9), compensator=True),
    "galil": dict(scope2=True, scope4=True, flashlight=True, bipod=(-2.0, 6.6), sling=((-4.0, 5.9), (24.0, 4.4)),
                  bayonet=(-12.9, 8.2, 0.55, 7.5, 1.9), compensator=True),
    "awp": dict(flashlight=True, bipod=(-6.5, 6.5), sling=((-3.0, 6.5), (25.0, 3.4)), compensator=True),
    "m249": dict(scope2=True, flashlight=True, sling=((-1.0, 6.1), (25.0, 4.5)), compensator=True),
    "mp5": dict(flashlight=True, sling=((-5.0, 6.5), (21.0, 3.4)), compensator=True),
    "glock": dict(flashlight=True, compensator=True),
    "m1911": dict(flashlight=True, compensator=True),
    "mac10": dict(flashlight=True, compensator=True),
    "revolver_357": dict(flashlight=True),
    "remington_870": dict(scope2=True, flashlight=True, sling=((-13.8, 7.08), (26.4, 3.35)), bayonet=(-14.15, 7.7, 0.78, 7.6, 0.0),
                          choke=(-15.9, 9.0, 0.55)),
    "spas12": dict(scope2=True, flashlight=True, sling=((-14.6, 6.3), (26.0, 3.22)), bayonet=(-15.1, 7.6, 0.86, 7.5, 0.0),
                   choke=(-15.9, 9.2, 0.62)),
    "lever_action": dict(scope2=True, scope4=True, flashlight=True, bipod=(-5.6, 7.95), sling=((-4.0, 7.95), (18.0, 3.7)),
                         bayonet=(-13.95, 10.0, 0.72, 9.2, 0.0)),
    "harpoon_gun": dict(flashlight=True, sling=((-8.0, 7.15), (9.2, 6.9))),
    "nail_gun": dict(flashlight=True),
}

# Pistols whose optic (and switch) sit on the slide: how far back the slide is in each racking frame
# (the tomyen:gun_animation frames 1-6), so those parts ride along with it.
SLIDE_TRAVEL = {"glock": [0.417, 0.833, 1.25, 1.667, 2.083, 2.5], "m1911": [0.417, 0.833, 1.25, 1.667, 2.083, 2.5]}

# Guns whose optic rail is on a hinged cover: the hinge (y, z) and how far the cover is turned about x (degrees) in each
# tomyen:gun_animation frame, so a fitted optic swings up with it (the M249's feed cover, hinged at its front, its back end
# rising, frames 7-16).
COVER_HINGE = {"m249": dict(hinge=(10.6, 7.3), angles={**{f: -12.5 * (f - 6) for f in range(7, 13)}, **{f: -75.0 for f in range(13, 17)}})}

CONTEXTS = ["thirdperson_righthand", "thirdperson_lefthand", "firstperson_righthand", "firstperson_lefthand",
            "head", "gui", "ground", "fixed", "on_shelf"]

# Swatches in attachment_parts.png: a 256x256 texture in 2x2-unit cells (32x32 texels each). u0, v0, u1, v1 in model UV units.
def cell(col, row):
    return (col * 2, row * 2, col * 2 + 2, row * 2 + 2)
SUP_BODY, SUP_CAP, MOUNT, LASER_BODY = cell(0, 0), cell(1, 0), cell(2, 0), cell(3, 0)
LASER_FRONT, DOT_HOUSING, DOT_EMITTER, SWITCH = cell(4, 0), cell(5, 0), cell(6, 0), cell(7, 0)
OILCAN_BODY, OILCAN_CAP, BRAKE, FLASH = cell(0, 1), cell(1, 1), cell(2, 1), cell(3, 1)
GREEN_LASER_BODY, GREEN_LASER_FRONT, KOBRA_BODY, EOTECH_BODY = cell(4, 1), cell(5, 1), cell(6, 1), cell(7, 1)
GLASS_BLUE, GLASS_AMBER, RETICLE, BOLT = cell(0, 2), cell(1, 2), cell(2, 2), cell(3, 2)
RUBBER, OPTIC_BODY, KOBRA_DIAL, EOTECH_BUTTON = cell(4, 2), cell(5, 2), cell(6, 2), cell(7, 2)
GRIP_BODY, GRIP_SIDE, GRIP_CAP = cell(0, 3), cell(1, 3), cell(2, 3)
KNURL_DARK, BRASS, BORE_DARK, SUP_RING, TITANIUM = cell(3, 3), cell(4, 3), cell(5, 3), cell(6, 3), cell(7, 3)
# Extended painterly swatches in rows 6-7.
OILCAN_CRIMP, OILCAN_BLUE_HI, OILCAN_BLUE_LO = cell(0, 6), cell(1, 6), cell(2, 6)
SUP_HI, SUP_LO, SCOPE_HI, SCOPE_LO, LED_RED = cell(3, 6), cell(4, 6), cell(5, 6), cell(6, 6), cell(7, 6)
LED_GREEN, SPRING_COIL, SWITCH_RED, PRESSURE_PAD = cell(0, 7), cell(1, 7), cell(2, 7), cell(3, 7)
BIPOD_COLLAR, OILCAN_FLUTE, BLADE_FULLER, FL_FIN = cell(4, 7), cell(5, 7), cell(6, 7), cell(7, 7)


def box(x0, y0, z0, x1, y1, z1, swatch, only=None, emit=False, rot=None, **faces):
    """rot: (axis, angle, origin). only: the faces to keep (e.g. a pane of glass needs just north and south)."""
    el = OrderedDict([("from", [round(x0, 4), round(y0, 4), round(z0, 4)]), ("to", [round(x1, 4), round(y1, 4), round(z1, 4)])])
    if rot:
        axis, angle, origin = rot
        el["rotation"] = OrderedDict([("angle", angle), ("axis", axis), ("origin", [round(v, 4) for v in origin])])
    if emit:
        el["shade"] = False
        el["light_emission"] = 15
    el["faces"] = OrderedDict()
    for f in ["north", "east", "south", "west", "up", "down"]:
        if only is None or f in only:
            el["faces"][f] = OrderedDict([("uv", list(faces.get(f, swatch))), ("texture", "#parts")])
    return el


def oct_cyl(zf, zb, cy, r, swatch, hi=None, lo=None, cap=None, cap_n=None, cap_s=None, caps=(True, True), cx=8.0, stagger=0.0):
    """A shaded solid octagonal cylinder along z: interior faces omitted, top/diag/bottom shaded cleanly, caps staggered."""
    hi = hi or swatch
    lo = lo or swatch
    cn = cap_n or cap or swatch
    cs = cap_s or cap or swatch
    a = 2 * r * math.tan(math.pi / 8)
    bands = [
        (0, r, a / 2, ("east", "west"), dict(east=swatch, west=swatch)),
        (0, a / 2, r, ("up", "down"), dict(up=hi, down=lo)),
        (45, r, a / 2, ("east", "west"), dict(east=hi, west=lo)),
        (-45, r, a / 2, ("east", "west"), dict(east=lo, west=hi)),
    ]
    out = []
    for k, (angle, w, h, side_keep, fdict) in enumerate(bands):
        d = stagger + 0.008 * k
        only = list(side_keep)
        fm = dict(fdict)
        if caps[0]:
            only.append("north")
            fm["north"] = cn
        if caps[1]:
            only.append("south")
            fm["south"] = cs
        out.append(box(cx - w, cy - h, zf + d, cx + w, cy + h, zb - d, swatch, only=tuple(only),
                       rot=("z", angle, (cx, cy, zf)) if angle else None, **fm))
    return out


def oct_post(y0, y1, cz, r, swatch, side=None, cap=None, caps=(True, True), cx=8.0, stagger=0.0):
    """A shaded solid vertical octagonal prism along y (for rounded tactical grips)."""
    side = side or swatch
    cap = cap or swatch
    a = 2 * r * math.tan(math.pi / 8)
    bands = [
        (0, r, a / 2, ("east", "west"), dict(east=side, west=side)),
        (0, a / 2, r, ("north", "south"), dict(north=swatch, south=swatch)),
        (45, r, a / 2, ("east", "west"), dict(east=side, west=side)),
        (-45, r, a / 2, ("east", "west"), dict(east=side, west=side)),
    ]
    out = []
    for k, (angle, w, dd, side_keep, fdict) in enumerate(bands):
        d = stagger + 0.008 * k
        only = list(side_keep)
        fm = dict(fdict)
        if caps[0]:
            only.append("down")
            fm["down"] = cap
        if caps[1]:
            only.append("up")
            fm["up"] = cap
        out.append(box(cx - w, y0 + d, cz - dd, cx + w, y1 - d, cz + dd, swatch, only=tuple(only),
                       rot=("y", angle, (cx, y0, cz)) if angle else None, **fm))
    return out


def tube(cx, cy, z0, z1, inner, thickness, swatch, sides=8):
    """A hollow octagonal tube along z: slats around the axis, open to look through (staggered a hair to avoid z-fighting)."""
    width = 2 * (inner + thickness) * math.tan(math.pi / sides) + 0.02
    out = []
    for k in range(sides):
        d = 0.005 * (k % 2)
        out.append(box(cx - width / 2, cy + inner, z0 + d, cx + width / 2, cy + inner + thickness, z1 - d, swatch,
                       rot=("z", k * 360.0 / sides, (cx, cy, z0)) if k else None))
    return out


def glass(x0, y0, x1, y1, z, swatch):
    return box(x0, y0, z, x1, y1, z + 0.02, swatch, only=("north", "south"))


def glow(x, y, z, size):
    """One glowing reticle speck, facing the eye."""
    h = size / 2
    return box(x - h, y - h, z, x + h, y + h, z + 0.01, RETICLE, only=("south",), emit=True)


def suppressor(z, y, length):
    """Sculpted 8-sided tactical suppressor with knurled QD locking collar, baffle weld rings, and recessed dark bore crown."""
    z0 = z - length
    out = []
    # Knurled QD locking collar & titanium index ring at the muzzle mount.
    out += oct_cyl(z - 0.88, z - 0.02, y, 0.82, KNURL_DARK, hi=KNURL_DARK, lo=SUP_LO, cap=MOUNT, caps=(True, True))
    out += oct_cyl(z - 1.04, z - 0.88, y, 0.78, SUP_RING, hi=TITANIUM, lo=SUP_LO, cap=SUP_RING, caps=(True, False), stagger=0.005)
    # Main shaded octagonal tube.
    out += oct_cyl(z0 + 0.14, z - 1.04, y, 0.72, SUP_BODY, hi=SUP_HI, lo=SUP_LO, caps=(False, False), stagger=0.01)
    # Subtle raised baffle weld bands along the tube (sleek gunmetal contrast, not bright silver stripes).
    span = (z - 1.04) - (z0 + 0.14)
    n_rings = 2 if span < 4.8 else 3
    for i in range(1, n_rings + 1):
        rz = z0 + 0.14 + span * (i / (n_rings + 1))
        out += oct_cyl(rz - 0.10, rz + 0.10, y, 0.75, MOUNT, hi=SCOPE_RING, lo=SUP_LO, caps=(True, True), stagger=0.002 * i)
    # Tapered front cap with dark bore crown.
    out += oct_cyl(z0, z0 + 0.18, y, 0.65, MOUNT, hi=SCOPE_RING, lo=SUP_LO, cap_n=SUP_CAP, caps=(True, False), stagger=0.005)
    out.append(box(7.72, y - 0.28, z0 - 0.02, 8.28, y + 0.28, z0 + 0.04, BORE_DARK, only=("north",)))
    return out


def oil_can(z, y):
    """Sculpted 8-sided automotive oil filter suppressor: brass hex adapter, crimped collar, painted blue/cream label, fluted wrench cap."""
    out = []
    # Hex/oct brass thread adapter & steel spacer washer.
    out += oct_cyl(z - 0.68, z - 0.02, y, 0.54, BRASS, hi=BRASS, lo=BRASS, cap=BRASS, caps=(True, True))
    out += oct_cyl(z - 0.86, z - 0.68, y, 0.68, TITANIUM, hi=TITANIUM, lo=MOUNT, cap=TITANIUM, caps=(True, False), stagger=0.004)
    # Crimped stamped-steel base flange.
    out += oct_cyl(z - 1.18, z - 0.86, y, 1.18, OILCAN_CRIMP, hi=OILCAN_CRIMP, lo=SUP_LO, cap=OILCAN_CRIMP, caps=(True, True), stagger=0.008)
    # Main cobalt-blue enameled oil filter body (rear & front sections around the vintage cream label band).
    out += oct_cyl(z - 2.38, z - 1.18, y, 1.10, OILCAN_BLUE_HI, hi=OILCAN_BLUE_HI, lo=OILCAN_BLUE_LO, caps=(False, False), stagger=0.002)
    out += oct_cyl(z - 3.92, z - 2.38, y, 1.135, OILCAN_BODY, hi=OILCAN_BODY, lo=OILCAN_BODY, caps=(True, True), stagger=0.004)
    out += oct_cyl(z - 5.10, z - 3.92, y, 1.10, OILCAN_BLUE_HI, hi=OILCAN_BLUE_HI, lo=OILCAN_BLUE_LO, caps=(False, False), stagger=0.002)
    # Fluted wrench end cap + raised grip flutes + shot-through bore hole.
    out += oct_cyl(z - 5.52, z - 5.10, y, 1.05, OILCAN_FLUTE, hi=OILCAN_FLUTE, lo=OILCAN_BLUE_LO, cap_n=OILCAN_CAP, caps=(True, True), stagger=0.006)
    out += oct_cyl(z - 5.56, z - 5.44, y, 0.72, OILCAN_CAP, hi=OILCAN_CAP, lo=SUP_LO, cap_n=OILCAN_CAP, caps=(True, False), stagger=0.003)
    out.append(box(7.68, y - 0.32, z - 5.58, 8.32, y + 0.32, z - 5.52, BORE_DARK, only=("north",)))
    return out


def muzzle_brake(z, y):
    """Sculpted 3-chamber ported tactical muzzle brake with brass crush washer, chamfered baffles, and dark inner bore."""
    out = []
    # Brass crush washer & knurled threaded collar.
    out += oct_cyl(z - 0.14, z - 0.02, y, 0.56, BRASS, hi=BRASS, lo=BRASS, cap=BRASS, caps=(True, True))
    out += oct_cyl(z - 0.44, z - 0.14, y, 0.62, KNURL_DARK, hi=MOUNT, lo=SUP_LO, cap=TITANIUM, caps=(True, True), stagger=0.004)
    # Inner dark core spine so the 3 side port chambers look truly hollowed out!
    out.append(box(7.76, y - 0.38, z - 2.28, 8.24, y + 0.38, z - 0.44, BORE_DARK, only=("east", "west", "up", "down")))
    # Top and bottom chamfered structural rails framing the chambers (stop 0.02 inside rear/front baffles so zero overlap).
    out.append(box(7.42, y + 0.38, z - 2.34, 8.58, y + 0.60, z - 0.46, TITANIUM, up=BRAKE, down=BORE_DARK))
    out.append(box(7.42, y - 0.60, z - 2.34, 8.58, y - 0.38, z - 0.46, BRAKE, up=BORE_DARK, down=SUP_LO))
    # 4 vertical machined steel baffle walls separating 3 distinct side gas-port chambers.
    for k, bz in enumerate((z - 0.44, z - 1.06, z - 1.68, z - 2.28)):
        w_thick = 0.22 if k == 3 else 0.18
        z_a = bz - w_thick if k < 3 else bz - 0.12
        z_b = bz if k < 3 else bz + 0.08
        out.append(box(7.32, y - 0.52, z_a, 8.68, y + 0.52, z_b, BRAKE, up=TITANIUM, down=SUP_LO,
                       north=SUP_CAP if k == 3 else BORE_DARK, south=BRAKE))
    # Dark front muzzle bore recess.
    out.append(box(7.72, y - 0.28, z - 2.42, 8.28, y + 0.28, z - 2.36, BORE_DARK, only=("north",)))
    # Top ports on the muzzle brake spine for extra tactical profile.
    for k in range(3):
        pz = z - 0.90 - k * 0.62
        out.append(box(7.74, y + 0.60, pz, 8.26, y + 0.63, pz + 0.32, COMP_PORT, only=("up",)))
    return out


def flash_hider(z, y):
    """Sculpted 4-prong tactical birdcage flash hider with threaded collar, hex flats, inner bore cavity, and 4 separated prongs at ±45°."""
    out = []
    # Threaded collar & hex wrench flat ring.
    out += oct_cyl(z - 0.40, z - 0.02, y, 0.54, KNURL_DARK, hi=MOUNT, lo=SUP_LO, cap=FLASH, caps=(True, True))
    out += oct_cyl(z - 0.72, z - 0.40, y, 0.62, TITANIUM, hi=TITANIUM, lo=MOUNT, cap=FLASH, caps=(True, True), stagger=0.004)
    # Recessed dark inner bore throat inside the prong base.
    out += oct_cyl(z - 1.05, z - 0.72, y, 0.40, BORE_DARK, hi=BORE_DARK, lo=BORE_DARK, cap=BORE_DARK, caps=(True, False), stagger=0.008)
    # 4 distinct separated steel prongs at ±45° framing the open dark cavity.
    for sx in (-1, 1):
        for sy in (-1, 1):
            px = 8.0 + sx * 0.39
            py = y + sy * 0.39
            ang = -45.0 if sx * sy > 0 else 45.0
            prong = box(px - 0.14, py - 0.18, z - 2.18, px + 0.14, py + 0.18, z - 0.68, FLASH,
                        up=TITANIUM if sy > 0 else FLASH, down=SUP_LO,
                        north=TITANIUM, east=FLASH, west=FLASH,
                        rot=("z", ang, (px, py, z - 1.43)))
            out.append(prong)
    # Subtle rear stabilizer collar ring connecting prong roots.
    out += oct_cyl(z - 0.90, z - 0.72, y, 0.57, FLASH, hi=TITANIUM, lo=SUP_LO, caps=(False, False), stagger=0.012)
    return out


def laser(zf, ytop, body=LASER_BODY, front=LASER_FRONT, led=LED_RED):
    """Detailed PEQ-15 tactical laser designator: beveled Picatinny clamp + thumbwheel, chamfered housing, dual emitter bezels
    with glowing diode, raised ribbed pressure switch pad, brass windage/elevation turrets, and rear battery cap."""
    out = []
    # Beveled Picatinny clamp + side thumbwheel bolt.
    out.append(box(7.52, ytop - 0.24, zf + 0.36, 8.48, ytop + 0.04, zf + 2.08, MOUNT, up=TITANIUM))
    out.append(box(8.48, ytop - 0.20, zf + 0.96, 8.66, ytop - 0.02, zf + 1.48, KNURL_DARK, east=BOLT))
    # Main chamfered PEQ-15 housing.
    out.append(box(7.38, ytop - 0.92, zf + 0.22, 8.62, ytop - 0.24, zf + 2.28, body, up=body, down=SUP_LO))
    out.append(box(7.32, ytop - 0.80, zf + 0.32, 8.68, ytop - 0.34, zf + 2.18, body))
    # Subtle bottom bevel strips at ±45° for sculpted tactical silhouette.
    out.append(box(7.36, ytop - 0.96, zf + 0.28, 7.56, ytop - 0.76, zf + 2.22, body, rot=("z", 45, (7.46, ytop - 0.86, zf + 1.25)),
                   only=("west", "down")))
    out.append(box(8.44, ytop - 0.96, zf + 0.28, 8.64, ytop - 0.76, zf + 2.22, body, rot=("z", -45, (8.54, ytop - 0.86, zf + 1.25)),
                   only=("east", "down")))
    # Dual front emitter bezels (left glowing laser diode, right coated optical illuminator lens).
    out.append(box(7.38, ytop - 0.86, zf + 0.02, 7.94, ytop - 0.32, zf + 0.22, MOUNT, north=front))
    out.append(box(7.52, ytop - 0.72, zf - 0.01, 7.80, ytop - 0.46, zf + 0.02, led, only=("north",), emit=True))
    out.append(box(8.02, ytop - 0.84, zf + 0.04, 8.58, ytop - 0.34, zf + 0.22, MOUNT, north=BORE_DARK))
    out.append(box(8.18, ytop - 0.70, zf + 0.01, 8.42, ytop - 0.48, zf + 0.04, GLASS_BLUE, only=("north",)))
    # Raised ribbed activation pressure pad on underside & clean brass adjustment turrets.
    out.append(box(7.58, ytop - 0.98, zf + 1.15, 8.38, ytop - 0.92, zf + 1.98, PRESSURE_PAD, down=PRESSURE_PAD))
    out.append(box(8.66, ytop - 0.72, zf + 0.62, 8.80, ytop - 0.44, zf + 0.90, BRASS, east=BRASS))
    out.append(box(7.22, ytop - 0.72, zf + 0.62, 7.36, ytop - 0.44, zf + 0.90, BRASS, west=BRASS))
    # Rear knurled battery cap.
    out += oct_cyl(zf + 2.28, zf + 2.52, ytop - 0.58, 0.26, KNURL_DARK, hi=RUBBER, lo=SUP_LO, cap_s=RUBBER, caps=(False, True), cx=8.26)
    out.append(box(7.46, ytop - 0.82, zf + 2.28, 7.90, ytop - 0.38, zf + 2.40, RUBBER))
    return out


def green_laser(zf, ytop):
    return laser(zf, ytop, GREEN_LASER_BODY, GREEN_LASER_FRONT, LED_GREEN)


def red_dot(zf, ytop):
    """Micro red dot: a shaded round tube on a riser and rail clamp, knurled turrets and dial (window centre ytop+0.95, zf+0.35)."""
    cy = ytop + 0.95
    return [
        box(7.35, ytop - 0.05, zf + 0.15, 8.65, ytop + 0.25, zf + 2.05, MOUNT, up=TITANIUM),
        box(8.65, ytop - 0.05, zf + 0.6, 8.8, ytop + 0.3, zf + 1.6, MOUNT),
        box(8.8, ytop + 0.02, zf + 0.95, 8.98, ytop + 0.22, zf + 1.25, BOLT, east=BOLT),
        box(7.62, ytop + 0.25, zf + 0.45, 8.38, cy - 0.52, zf + 1.75, OPTIC_BODY),
        *tube(8, cy, zf + 0.25, zf + 1.85, 0.5, 0.12, OPTIC_BODY),
        *tube(8, cy, zf, zf + 0.30, 0.56, 0.1, MOUNT),
        *tube(8, cy, zf + 1.82, zf + 2.12, 0.54, 0.1, MOUNT),
        box(7.78, cy + 0.6, zf + 0.85, 8.22, cy + 0.94, zf + 1.25, KNURL_DARK, up=SCOPE_TOP),
        box(8.6, cy - 0.22, zf + 0.85, 8.94, cy + 0.22, zf + 1.25, KNURL_DARK, east=SCOPE_TOP),
        box(7.06, cy - 0.18, zf + 1.2, 7.4, cy + 0.18, zf + 1.56, RUBBER),
        glass(7.58, cy - 0.42, 8.42, cy + 0.42, zf + 0.2, GLASS_BLUE),
        glow(8, cy, zf + 0.23, 0.07),
    ]


def holographic(zf, ytop):
    """EOTech: a battery body on a QD mount, a chamfered armored hood, one big window (window centre ytop+1.275, zf+1.4)."""
    cy = ytop + 1.275
    ring = [glow(8 + 0.3 * math.cos(a * math.pi / 8), cy + 0.3 * math.sin(a * math.pi / 8), zf + 1.03, 0.045) for a in range(16)]
    return [
        box(7.35, ytop - 0.05, zf + 0.2, 8.65, ytop + 0.12, zf + 2.7, MOUNT),
        box(7.1, ytop - 0.02, zf + 1.7, 7.35, ytop + 0.22, zf + 2.5, MOUNT),
        box(7.02, ytop + 0.04, zf + 1.1, 7.12, ytop + 0.17, zf + 2.45, BOLT),
        box(7.3, ytop + 0.12, zf + 0.1, 8.7, ytop + 0.5, zf + 2.8, EOTECH_BODY),
        box(7.6, ytop + 0.15, zf - 0.1, 8.4, ytop + 0.45, zf + 0.1, RUBBER),
        box(7.55, ytop + 0.18, zf + 2.8, 7.85, ytop + 0.42, zf + 2.92, EOTECH_BUTTON),
        box(8.15, ytop + 0.18, zf + 2.8, 8.45, ytop + 0.42, zf + 2.92, EOTECH_BUTTON),
        # Side mounting screws on armored shroud.
        box(7.10, ytop + 0.72, zf + 0.45, 7.15, ytop + 0.90, zf + 0.63, BOLT, only=("west",)),
        box(7.10, ytop + 0.72, zf + 2.15, 7.15, ytop + 0.90, zf + 2.33, BOLT, only=("west",)),
        box(8.85, ytop + 0.72, zf + 0.45, 8.90, ytop + 0.90, zf + 0.63, BOLT, only=("east",)),
        box(8.85, ytop + 0.72, zf + 2.15, 8.90, ytop + 0.90, zf + 2.33, BOLT, only=("east",)),
        # Hood: side walls, roof with chamfered edges, lips framing the front and back openings.
        box(7.15, ytop + 0.5, zf + 0.05, 7.35, ytop + 1.95, zf + 2.75, EOTECH_BODY),
        box(8.65, ytop + 0.5, zf + 0.05, 8.85, ytop + 1.95, zf + 2.75, EOTECH_BODY),
        box(7.3, ytop + 1.95, zf + 0.05, 8.7, ytop + 2.15, zf + 2.75, EOTECH_BODY),
        box(7.12, ytop + 1.92, zf + 0.06, 7.38, ytop + 2.12, zf + 2.74, EOTECH_BODY, rot=("z", 45, (7.25, ytop + 2.02, zf))),
        box(8.62, ytop + 1.92, zf + 0.06, 8.88, ytop + 2.12, zf + 2.74, EOTECH_BODY, rot=("z", -45, (8.75, ytop + 2.02, zf))),
        box(7.35, ytop + 0.5, zf, 8.65, ytop + 0.6, zf + 0.15, EOTECH_BODY),
        box(7.35, ytop + 0.5, zf + 2.65, 8.65, ytop + 0.6, zf + 2.8, EOTECH_BODY),
        glass(7.35, ytop + 0.6, 8.65, ytop + 1.95, zf + 1.0, GLASS_BLUE),
        *ring,
        glow(8, cy, zf + 1.03, 0.06),
    ]


def kobra(zf, ytop):
    """Kobra: the reticle housing down the right side with its knurled dial, post frames, amber glass (window centre ytop+1.05, zf+1.2)."""
    cy = ytop + 1.05
    chevron = [glow(8, cy, zf + 0.18, 0.045)] + [glow(8 + side * i * 0.05, cy - i * 0.05, zf + 0.18, 0.045) for i in range(1, 6) for side in (-1, 1)]
    return [
        box(7.4, ytop - 0.05, zf, 8.6, ytop + 0.3, zf + 2.4, MOUNT),
        box(7.12, ytop, zf + 0.9, 7.4, ytop + 0.25, zf + 1.5, BOLT, west=BOLT),
        box(8.45, ytop + 0.3, zf + 0.05, 9.05, ytop + 1.8, zf + 2.35, KOBRA_BODY),
        box(8.9, ytop + 1.62, zf + 0.06, 9.12, ytop + 1.84, zf + 2.34, KOBRA_BODY, rot=("z", -45, (9.01, ytop + 1.73, zf))),
        box(9.05, ytop + 0.75, zf + 0.95, 9.32, ytop + 1.35, zf + 1.55, KOBRA_DIAL, east=KOBRA_DIAL),
        box(9.06, ytop + 0.75, zf + 0.95, 9.31, ytop + 1.35, zf + 1.55, KNURL_DARK, rot=("x", 45, (9.185, ytop + 1.05, zf + 1.25))),
        box(7.2, ytop + 0.3, zf, 7.45, ytop + 1.8, zf + 0.3, KOBRA_BODY),
        box(7.2, ytop + 0.3, zf + 2.1, 7.45, ytop + 1.8, zf + 2.4, KOBRA_BODY),
        box(7.2, ytop + 1.8, zf, 9.05, ytop + 2.05, zf + 0.3, KOBRA_BODY),
        box(7.2, ytop + 1.8, zf + 2.1, 9.05, ytop + 2.05, zf + 2.4, KOBRA_BODY),
        glass(7.45, ytop + 0.3, 8.45, ytop + 1.8, zf + 0.15, GLASS_AMBER),
        *chevron,
    ]


def vertical_grip(zc, yt):
    """Sculpted octagonal vertical tactical grip: beveled rail clamp + cross-bolts, flared collar, diamond-checkered oct body,
    4 recessed finger groove ribs, ergonomic flared base cap."""
    out = [
        box(7.32, yt - 0.42, zc - 1.05, 8.68, yt, zc + 1.05, MOUNT, up=TITANIUM),
        box(7.26, yt - 0.28, zc - 0.70, 7.32, yt - 0.08, zc + 0.70, BOLT),
        box(8.68, yt - 0.28, zc - 0.26, 8.78, yt - 0.08, zc + 0.26, BOLT),
    ]
    # Flared upper collar transition.
    out += oct_post(yt - 0.70, yt - 0.42, zc, 0.68, GRIP_CAP, side=KNURL_DARK, cap=GRIP_CAP, caps=(True, False), stagger=0.004)
    # Main sculpted 8-sided grip body.
    out += oct_post(yt - 3.74, yt - 0.70, zc, 0.58, GRIP_BODY, side=GRIP_SIDE, cap=GRIP_CAP, caps=(False, False), stagger=0.008)
    # 4 crisp finger groove divider ribs along front (-Z) face.
    for i in range(4):
        gy = yt - 1.16 - i * 0.68
        out.append(box(7.56, gy - 0.14, zc - 0.68, 8.44, gy + 0.14, zc - 0.56, GRIP_CAP, north=RUBBER))
    # Flared beveled base cap.
    out += oct_post(yt - 4.10, yt - 3.74, zc, 0.70, GRIP_CAP, side=RUBBER, cap=GRIP_CAP, caps=(True, True), stagger=0.012)
    return out


def angled_grip(zc, yt):
    """Sculpted Magpul-style angled foregrip: long beveled Picatinny clamp with dual cross-bolts, chamfered body,
    smooth ±22.5° sloped palm ramp, and angled front barricade stop lip."""
    out = [
        box(7.32, yt - 0.38, zc - 1.72, 8.68, yt, zc + 1.52, MOUNT, up=TITANIUM),
        box(7.26, yt - 0.26, zc - 1.15, 7.32, yt - 0.08, zc - 0.75, BOLT),
        box(7.26, yt - 0.26, zc + 0.55, 7.32, yt - 0.08, zc + 0.95, BOLT),
        box(8.68, yt - 0.26, zc - 1.15, 8.76, yt - 0.08, zc - 0.75, BOLT),
        box(8.68, yt - 0.26, zc + 0.55, 8.76, yt - 0.08, zc + 0.95, BOLT),
        # Checkered upper frame rail spine.
        box(7.42, yt - 1.12, zc - 1.62, 8.58, yt - 0.38, zc + 1.38, GRIP_BODY, east=GRIP_SIDE, west=GRIP_SIDE),
        # Sculpted front knuckle core.
        box(7.44, yt - 2.18, zc - 1.62, 8.56, yt - 1.12, zc - 0.88, GRIP_BODY, east=GRIP_SIDE, west=GRIP_SIDE),
        # Angled smooth palm rest ramp (22.5° slope upward toward shooter, seamless solid fill).
        box(7.45, yt - 1.62, zc - 1.12, 8.55, yt - 0.94, zc + 1.38, GRIP_BODY, east=GRIP_SIDE, west=GRIP_SIDE,
            rot=("x", -22.5, (8.0, yt - 0.94, zc + 1.38))),
        # Flared angled front lip & palm traction ribs.
        box(7.38, yt - 2.40, zc - 1.68, 8.62, yt - 2.08, zc - 0.80, GRIP_CAP,
            rot=("x", 22.5, (8.0, yt - 2.24, zc - 1.24))),
        box(7.48, yt - 1.68, zc - 0.60, 8.52, yt - 1.12, zc + 0.02, GRIP_SIDE, only=("east", "west", "down")),
    ]
    return out


def stubby_grip(zc, yt):
    """Short, chunky 8-sided tactical stubby grip with beveled clamp, grip rings, and flared end cap."""
    out = [
        box(7.32, yt - 0.42, zc - 0.96, 8.68, yt, zc + 0.96, MOUNT, up=TITANIUM),
        box(7.26, yt - 0.28, zc - 0.28, 7.32, yt - 0.08, zc + 0.28, BOLT),
        box(8.68, yt - 0.28, zc - 0.28, 8.76, yt - 0.08, zc + 0.28, BOLT),
    ]
    out += oct_post(yt - 0.66, yt - 0.42, zc, 0.72, GRIP_CAP, side=KNURL_DARK, cap=GRIP_CAP, caps=(True, False), stagger=0.004)
    out += oct_post(yt - 2.08, yt - 0.66, zc, 0.66, GRIP_BODY, side=GRIP_SIDE, cap=GRIP_CAP, caps=(False, False), stagger=0.008)
    out += oct_post(yt - 1.48, yt - 1.28, zc, 0.70, RUBBER, side=RUBBER, caps=(True, True), stagger=0.002)
    out += oct_post(yt - 2.40, yt - 2.08, zc, 0.78, GRIP_CAP, side=RUBBER, cap=GRIP_CAP, caps=(True, True), stagger=0.012)
    return out


def handstop(zc, yt):
    """Precision low-profile rail handstop: beveled clamp, angled front barricade hook, and subtle rear index nub."""
    return [
        box(7.36, yt - 0.34, zc - 1.06, 8.64, yt, zc + 0.76, MOUNT, up=TITANIUM),
        box(7.28, yt - 0.24, zc - 0.22, 7.36, yt - 0.08, zc + 0.14, BOLT),
        box(7.44, yt - 1.18, zc - 1.04, 8.56, yt - 0.34, zc - 0.46, GRIP_BODY, east=GRIP_SIDE, west=GRIP_SIDE,
            rot=("x", 22.5, (8.0, yt - 0.34, zc - 0.75))),
        box(7.46, yt - 1.26, zc - 1.12, 8.54, yt - 1.04, zc - 0.62, GRIP_CAP,
            rot=("x", 22.5, (8.0, yt - 0.34, zc - 0.75))),
        box(7.50, yt - 0.64, zc + 0.30, 8.50, yt - 0.34, zc + 0.72, GRIP_CAP,
            rot=("x", -22.5, (8.0, yt - 0.34, zc + 0.50))),
    ]


def glock_switch():
    """Machined beveled slide backplate + chamfered selector housing + knurled cross-pin lever with red cap & full-auto pip."""
    return [
        # Beveled machined aluminum slide backplate (slide rear face z=16.0, y=9..11.2).
        box(7.35, 9.16, 16.0, 8.65, 11.04, 16.32, TITANIUM, south=SWITCH),
        # Chamfered selector body housing.
        box(7.50, 9.94, 16.32, 8.64, 10.76, 16.66, SWITCH, up=TITANIUM),
        box(7.56, 9.88, 16.32, 8.58, 10.82, 16.62, SWITCH, only=("up", "down", "west", "east")),
        # Knurled cross-pin selector lever protruding to the right (+X) with red anodized tip.
        box(8.64, 10.16, 16.16, 9.26, 10.52, 16.52, KNURL_DARK, up=TITANIUM),
        box(9.26, 10.20, 16.20, 9.42, 10.48, 16.48, SWITCH_RED, east=SWITCH_RED),
        # Tiny glowing red full-auto indicator pip on the rear face facing the shooter!
        box(7.86, 10.22, 16.66, 8.14, 10.50, 16.69, LED_RED, only=("south",), emit=True),
        # Subtle brass bottom retainer pin.
        box(7.84, 9.34, 16.32, 8.16, 9.54, 16.40, BRASS, south=BRASS),
    ]


def rot_xyz(rx, ry, rz):
    """JOML rotationXYZ: R = Rx * Ry * Rz."""
    def rx_m(a): c, s = math.cos(a), math.sin(a); return [[1, 0, 0], [0, c, -s], [0, s, c]]
    def ry_m(a): c, s = math.cos(a), math.sin(a); return [[c, 0, s], [0, 1, 0], [-s, 0, c]]
    def rz_m(a): c, s = math.cos(a), math.sin(a); return [[c, -s, 0], [s, c, 0], [0, 0, 1]]
    def mul(a, b): return [[sum(a[i][k] * b[k][j] for k in range(3)) for j in range(3)] for i in range(3)]
    d = math.pi / 180
    return mul(mul(rx_m(rx * d), ry_m(ry * d)), rz_m(rz * d))


def shifted_display(display, dz):
    """Display transforms that undo shifting every element by dz pixels along z (see the -16..32 element limit)."""
    out = OrderedDict()
    for ctx in CONTEXTS:
        t = display.get(ctx, {})
        rot = t.get("rotation", [0, 0, 0]); tr = t.get("translation", [0, 0, 0]); sc = t.get("scale", [1, 1, 1])
        if dz == 0:
            if ctx in display:
                out[ctx] = t
            continue
        r = rot_xyz(*rot)
        d = [0.0, 0.0, sc[2] * dz]
        rd = [sum(r[i][k] * d[k] for k in range(3)) for i in range(3)]
        out[ctx] = OrderedDict([("rotation", rot), ("translation", [round(tr[i] - rd[i], 4) for i in range(3)]), ("scale", sc)])
    return out


def shift_z(elements, dz):
    for e in elements:
        e["from"][2] = round(e["from"][2] + dz, 4)
        e["to"][2] = round(e["to"][2] + dz, 4)
        if "rotation" in e:
            e["rotation"]["origin"][2] = round(e["rotation"]["origin"][2] + dz, 4)


def write_model(gun, name, elements, display):
    zmin = min(e["from"][2] for e in elements)
    dz = 16.0 if zmin < -16 else 0.0
    shift_z(elements, dz)
    model = OrderedDict([("textures", OrderedDict([("parts", "tomyen:item/attachment_parts"), ("particle", "tomyen:item/attachment_parts")])),
                         ("elements", elements), ("display", shifted_display(display, dz))])
    os.makedirs(os.path.join(MODELS, "attachment"), exist_ok=True)
    with open(os.path.join(MODELS, "attachment", f"{gun}_{name}.json"), "w") as f:
        json.dump(model, f, indent=2)
        f.write("\n")
    return f"tomyen:item/attachment/{gun}_{name}"


def select(component, cases):
    """cases: (attachment item id, model id or model node) pairs."""
    return OrderedDict([("type", "minecraft:select"), ("property", "minecraft:component"), ("component", component),
                        ("cases", [OrderedDict([("when", item), ("model", model if isinstance(model, dict)
                                                                 else OrderedDict([("type", "minecraft:model"), ("model", model)]))])
                                   for item, model in cases]),
                        ("fallback", OrderedDict(type="minecraft:empty"))])


def without_iron_sights(gun, tree):
    """The gun's model tree with every model it uses (each animation frame) swapped for a copy without iron sights."""
    tree = json.loads(json.dumps(tree), object_pairs_hook=OrderedDict)
    def walk(node):
        if isinstance(node, dict):
            if node.get("type") == "minecraft:model" and node["model"].startswith("tomyen:item/"):
                name = node["model"][len("tomyen:item/"):]
                write_without_iron_sights(gun, name)
                node["model"] = f"tomyen:item/no_iron_sights/{name}"
            for v in node.values():
                walk(v)
        elif isinstance(node, list):
            for v in node:
                walk(v)
    walk(tree)
    return tree


def write_without_iron_sights(gun, name):
    model = json.load(open(os.path.join(MODELS, f"{name}.json")), object_pairs_hook=OrderedDict)
    removed = set(IRON_SIGHTS[gun])
    model["elements"] = [e for e in model["elements"] if e.get("name") not in removed]
    for e in model["elements"]:
        top = IRON_SIGHT_TRIMS.get(gun, {}).get(e.get("name"))
        if top is not None:
            e["to"][1] = top
    os.makedirs(os.path.join(MODELS, "no_iron_sights"), exist_ok=True)
    with open(os.path.join(MODELS, "no_iron_sights", f"{name}.json"), "w") as f:
        json.dump(model, f, indent=2)
        f.write("\n")



# ------------------------------------------------------------------------------------------------ Gunsmith attachments

# Their swatches, in rows 4-6 of the atlas: flat, deliberate tones, no jitter.
SCOPE_BODY, SCOPE_RING, RETICLE_DARK, FL_BODY = cell(0, 4), cell(1, 4), cell(2, 4), cell(3, 4)
FL_LENS, FL_HEAD, BIPOD_LEG, SLING_STRAP = cell(4, 4), cell(5, 4), cell(6, 4), cell(7, 4)
SLING_HW, BLADE, BLADE_GRIP, CHOKE = cell(0, 5), cell(1, 5), cell(2, 5), cell(3, 5)
COMP_BODY, COMP_PORT, SCOPE_TOP, BLADE_SPINE = cell(4, 5), cell(5, 5), cell(6, 5), cell(7, 5)
# Where each scope's eyepiece window is relative to its mount (GunAim mirrors these): up, and back from the mount's front.
SCOPE2_WINDOW = (1.25, 7.3)
SCOPE4_WINDOW = (1.35, 9.4)


def oct_tube(zf, zb, cy, r, swatch, cap=None, caps=(True, True)):
    """A solid octagonal bar along z centred on (8, cy): four bands, ends staggered a hair so the caps never fight."""
    a = 2 * r * math.tan(math.pi / 8)
    out = []
    for k, (angle, w, h) in enumerate([(0, r, a / 2), (0, a / 2, r), (45, r, a / 2), (-45, r, a / 2)]):
        d = 0.01 * k
        faces = {}
        if cap:
            faces["north"] = faces["south"] = cap
        only = tuple(f for f in ("north", "east", "south", "west", "up", "down")
                     if not (f == "north" and not caps[0]) and not (f == "south" and not caps[1]))
        out.append(box(8 - w, cy - h, zf + d, 8 + w, cy + h, zb - d, swatch, only=only,
                       rot=("z", angle, (8, cy, zf)) if angle else None, **faces))
    return out


def hunting_scope(zf, ytop, power):
    """A hunting scope in two steel rings on a clamp base: shaded matte octagonal tube, flared objective bell (bigger on the 4x),
    knurled windage and elevation turrets with brass zero-stop collars, magnification throw lever, ribbed ocular bell with rubber
    eyecup, blue-tinted glass front and back, and dark duplex reticle (window GunAim lines up with the eye)."""
    long4 = power == 4
    cy = ytop + (SCOPE4_WINDOW if long4 else SCOPE2_WINDOW)[0]
    rear = zf + (SCOPE4_WINDOW if long4 else SCOPE2_WINDOW)[1]
    tube_f, tube_b = zf - (1.0 if long4 else 0.4), rear - 1.6
    bell_r = 0.95 if long4 else 0.75
    out = []
    out += oct_cyl(tube_f, tube_b, cy, 0.5, SCOPE_BODY, hi=SCOPE_HI, lo=SCOPE_LO, caps=(False, False))
    out += oct_cyl(tube_f - (1.7 if long4 else 1.1), tube_f, cy, bell_r, SCOPE_BODY, hi=SCOPE_HI, lo=SCOPE_LO,
                   cap=SCOPE_RING, caps=(True, False), stagger=0.004)
    out += oct_cyl(tube_f - 0.5, tube_f + 0.02, cy, bell_r - 0.12 if long4 else 0.62, SCOPE_BODY, hi=SCOPE_HI, lo=SCOPE_LO,
                   caps=(False, False), stagger=0.008)
    # Ocular bell + magnification power ring + throw lever + rubber eyecup.
    out += oct_cyl(tube_b, rear - 0.3, cy, 0.68, SCOPE_BODY, hi=SCOPE_HI, lo=SCOPE_LO, cap=SCOPE_RING, caps=(True, False), stagger=0.004)
    out += oct_cyl(tube_b + 0.15, tube_b + 0.55, cy, 0.72, KNURL_DARK, hi=SCOPE_RING, lo=SCOPE_LO, caps=(True, True), stagger=0.008)
    # Throw lever protruding upward-left from magnification ring.
    out.append(box(7.38, cy + 0.52, tube_b + 0.25, 7.62, cy + 1.04, tube_b + 0.45, TITANIUM,
                   rot=("z", 22.5, (7.50, cy + 0.52, tube_b + 0.35))))
    out += oct_cyl(rear - 0.3, rear, cy, 0.72, RUBBER, hi=RUBBER, lo=RUBBER, cap=RUBBER, caps=(False, True), stagger=0.012)
    # Knurled elevation & windage turrets with brass zero-stop collar rings.
    tz = (tube_f + tube_b) / 2 - 0.3
    out.append(box(7.64, cy + 0.45, tz - 0.04, 8.36, cy + 0.57, tz + 0.68, BRASS, only=("north", "south", "east", "west", "up")))
    out.append(box(7.68, cy + 0.57, tz, 8.32, cy + 0.90, tz + 0.64, KNURL_DARK))
    out.append(box(7.62, cy + 0.90, tz - 0.04, 8.38, cy + 1.04, tz + 0.68, SCOPE_RING, up=SCOPE_TOP))
    out.append(box(8.45, cy - 0.36, tz - 0.04, 8.57, cy + 0.36, tz + 0.68, BRASS, only=("north", "south", "up", "down", "east")))
    out.append(box(8.57, cy - 0.32, tz, 8.90, cy + 0.32, tz + 0.64, KNURL_DARK))
    out.append(box(8.90, cy - 0.36, tz - 0.04, 9.04, cy + 0.36, tz + 0.68, SCOPE_RING, east=SCOPE_TOP))
    # Dual beveled scope rings & rail clamp bases with hex cross-bolts.
    for rz in (tube_f + 0.5, tube_b - 1.0):
        out.append(box(7.35, ytop - 0.05, rz - 0.35, 8.65, ytop + 0.28, rz + 0.35, MOUNT, up=TITANIUM))
        out.append(box(7.75, ytop + 0.28, rz - 0.25, 8.25, cy - 0.45, rz + 0.25, SCOPE_RING))
        out += oct_cyl(rz - 0.30, rz + 0.30, cy, 0.63, SCOPE_RING, hi=TITANIUM, lo=MOUNT, caps=(True, True), stagger=0.008)
        out.append(box(8.62, ytop + 0.02, rz - 0.15, 8.80, ytop + 0.24, rz + 0.15, BOLT, east=BOLT))
        out.append(box(7.20, ytop + 0.02, rz - 0.15, 7.35, ytop + 0.24, rz + 0.15, BOLT, west=BOLT))
    # Glass, front and back, and the duplex reticle just in front of the rear glass.
    gr = 0.58 if not long4 else 0.6
    out.append(glass(8 - gr, cy - gr, 8 + gr, cy + gr, rear - 0.12, GLASS_BLUE))
    fr = bell_r - 0.1
    out.append(glass(8 - fr, cy - fr, 8 + fr, cy + fr, tube_f - (1.6 if long4 else 1.0), GLASS_BLUE))
    t = 0.035
    for k, (x0, x1, y0, y1) in enumerate(((8 - gr, 8 + gr, cy - t, cy + t), (8 - t, 8 + t, cy - gr, cy + gr),
                                          (8 - gr, 8 - 0.25, cy - 2 * t, cy + 2 * t), (8 + 0.25, 8 + gr, cy - 2 * t, cy + 2 * t),
                                          (8 - 2 * t, 8 + 2 * t, cy - gr, cy - 0.25), (8 - 2 * t, 8 + 2 * t, cy + 0.25, cy + gr))):
        z = rear - 0.16 - 0.004 * k
        out.append(box(x0, y0, z, x1, y1, z + 0.01, RETICLE_DARK, only=("south",)))
    return out


def flashlight(zf, ytop):
    """Tactical weapon light on a rail clamp under the barrel: anodized body, cooling fin rings, crenellated strike bezel
    framing a glowing parabolic lens, and a knurled battery tailcap with rubber clicky switch."""
    cy = ytop - 0.75
    out = []
    # Beveled rail clamp + knurled thumbscrew.
    out.append(box(7.58, ytop - 0.30, zf + 0.62, 8.42, ytop + 0.02, zf + 2.42, MOUNT, up=TITANIUM))
    out.append(box(8.42, ytop - 0.25, zf + 1.22, 8.66, ytop - 0.05, zf + 1.82, KNURL_DARK, east=BOLT))
    # Main anodized octagonal body.
    out += oct_cyl(zf + 1.18, zf + 3.24, cy, 0.48, FL_BODY, hi=FL_BODY, lo=SUP_LO, caps=(False, False), stagger=0.002)
    # 3 machined cooling fin rings around the neck.
    for i, (fz, fr) in enumerate(((zf + 0.88, 0.60), (zf + 1.04, 0.56), (zf + 1.20, 0.58))):
        out += oct_cyl(fz, fz + 0.10, cy, fr, FL_FIN, hi=TITANIUM, lo=SUP_LO, caps=(True, True), stagger=0.004 + 0.002 * i)
    # Bell head.
    out += oct_cyl(zf + 0.12, zf + 0.88, cy, 0.66, FL_HEAD, hi=FL_HEAD, lo=SUP_LO, caps=(True, True), stagger=0.006)
    # Crenellated tactical strike bezel (4 crown teeth protruding around the lens!).
    for sx, sy in ((-1, 0), (1, 0), (0, -1), (0, 1)):
        if sx != 0:
            out.append(box(8 + sx * 0.52 - 0.12, cy - 0.20, zf - 0.12, 8 + sx * 0.52 + 0.12, cy + 0.20, zf + 0.12, SCOPE_RING, north=TITANIUM))
        else:
            out.append(box(7.80, cy + sy * 0.52 - 0.12, zf - 0.12, 8.20, cy + sy * 0.52 + 0.12, zf + 0.12, SCOPE_RING, north=TITANIUM))
    # Recessed glowing parabolic reflector lens.
    out.append(box(7.44, cy - 0.56, zf + 0.06, 8.56, cy + 0.56, zf + 0.10, FL_LENS, only=("north",), emit=True))
    # Knurled battery tailcap + rubber tail switch button.
    out += oct_cyl(zf + 3.24, zf + 3.52, cy, 0.50, KNURL_DARK, hi=FL_HEAD, lo=SUP_LO, cap_s=FL_HEAD, caps=(True, True), stagger=0.010)
    out.append(box(7.72, cy - 0.28, zf + 3.52, 8.28, cy + 0.28, zf + 3.66, RUBBER, south=RUBBER))
    return out


def bipod(zf, ytop, deployed):
    """Folding tactical bipod: beveled swivel clamp, twin tension spring coils, notched telescoping leg lock collars,
    slim brushed stainless lower legs, and angled ribbed rubber feet."""
    out = [
        box(7.32, ytop - 0.45, zf - 0.20, 8.68, ytop + 0.02, zf + 1.40, MOUNT, up=TITANIUM),
        box(8.68, ytop - 0.35, zf + 0.40, 8.90, ytop - 0.10, zf + 0.80, KNURL_DARK, east=BOLT),
        box(7.10, ytop - 0.35, zf + 0.40, 7.32, ytop - 0.10, zf + 0.80, BOLT, west=BOLT),
        # Center swivel tension knob underneath clamp.
        box(7.78, ytop - 0.62, zf + 0.44, 8.22, ytop - 0.45, zf + 0.80, KNURL_DARK, down=BRASS),
    ]
    pivot = (8, ytop - 0.3, zf + 0.2)
    for side in (-1, 1):
        x = 8 + side * 0.48
        leg = [
            # Pivot hinge lug (narrower than clamp half-width so zero coplanar faces!).
            box(x - 0.17, ytop - 0.72, zf + 0.04, x + 0.17, ytop - 0.28, zf + 0.42, SLING_HW),
            # Upper leg tube.
            box(x - 0.16, ytop - 4.05, zf + 0.06, x + 0.16, ytop - 0.72, zf + 0.38, BIPOD_LEG),
            # Twin tension spring coil spanning between hinge yoke and mid collar!
            box(x - 0.09, ytop - 3.10, zf + 0.38, x + 0.09, ytop - 0.88, zf + 0.56, SPRING_COIL,
                rot=("x", 5, (x, ytop - 0.88, zf + 0.42))),
            # Notched telescoping leg lock collar + thumb release nub.
            box(x - 0.22, ytop - 4.32, zf + 0.02, x + 0.22, ytop - 3.98, zf + 0.42, BIPOD_COLLAR),
            box(x + side * 0.22 - 0.04, ytop - 4.24, zf + 0.12, x + side * 0.22 + 0.08, ytop - 4.06, zf + 0.32, TITANIUM),
            # Slim lower telescoping steel leg.
            box(x - 0.11, ytop - 5.58, zf + 0.11, x + 0.11, ytop - 4.32, zf + 0.33, TITANIUM),
            # Angled ribbed rubber foot pad.
            box(x - 0.26, ytop - 5.92, zf - 0.06, x + 0.26, ytop - 5.54, zf + 0.50, RUBBER, down=GRIP_SIDE,
                rot=("x", -10 if deployed else 0, (x, ytop - 5.58, zf + 0.22))),
        ]
        if deployed:
            m = gunkit.mul(gunkit.rz(side * 14), gunkit.rx(10))
        else:
            m = gunkit.rx(-86 + side * 2)
        out += gunkit.rotate(leg, m, (x, pivot[1], pivot[2]))
    return out


def sling(front, rear):
    """Woven olive-drab webbing sling between front and rear swivels, with stitched strap edges and a steel keeper buckle."""
    (fz, fy), (bz, by) = front, rear
    sag = 2.2 + 0.04 * (bz - fz)
    low = (fz + (bz - fz) * 0.42, min(fy, by) - sag)
    pts = [(fz, fy - 0.55), (fz + (low[0] - fz) * 0.55, (fy - 0.55 + low[1]) / 2 - 0.5), low,
           ((low[0] + bz) / 2, (low[1] + by - 0.45) / 2 - 0.4), (bz, by - 0.45)]
    out = []
    for k, ((z0, y0), (z1, y1)) in enumerate(zip(pts, pts[1:])):
        length = math.hypot(z1 - z0, y1 - y0)
        angle = math.degrees(math.atan2(y1 - y0, z1 - z0))
        d = 0.01 * (k % 2)
        strap = box(7.68 + d, y0 - 0.06, z0, 8.32 - d, y0 + 0.06, z0 + length + 0.05, SLING_STRAP)
        out += gunkit.rotate([strap], gunkit.rx(-angle), (8, y0, z0))
        if k == 0:
            buckle = box(7.63, y0 - 0.12, z0 + length * 0.45, 8.37, y0 + 0.12, z0 + length * 0.62, SLING_HW)
            out += gunkit.rotate([buckle], gunkit.rx(-angle), (8, y0, z0))
    for z, y in ((fz, fy), (bz, by)):
        out.append(box(7.62, y - 0.60, z - 0.32, 8.38, y - 0.45, z + 0.32, SLING_HW))
        out.append(box(7.62, y - 0.45, z - 0.32, 8.38, y + 0.02, z - 0.17, SLING_HW))
        out.append(box(7.62, y - 0.45, z + 0.17, 8.38, y + 0.02, z + 0.32, SLING_HW))
    return out


def bayonet(ring_z, ring_y, ring_r, blade_top, handle):
    """Tactical knife bayonet: muzzle socket ring + clamp screw, angled crossguard lug, honed blade with darker fuller/spine
    and clip-point tip, and ribbed ergonomic grip segments with chamfered steel pommel."""
    out = oct_cyl(ring_z, ring_z + 0.70, ring_y, ring_r, SLING_HW, hi=TITANIUM, lo=MOUNT, caps=(True, True))
    # Crossguard neck & angled quillon lug down to blade guard.
    out.append(box(7.75, blade_top - 0.10, ring_z + 0.10, 8.25, ring_y - ring_r + 0.05, ring_z + 0.60, TITANIUM))
    out.append(box(7.62, blade_top - 0.30, ring_z - 0.25, 8.38, blade_top + 0.12, ring_z + 0.665, SLING_HW, up=TITANIUM))
    # Lower angled guard quillon lip.
    out.append(box(7.64, blade_top - 1.12, ring_z - 0.24, 8.36, blade_top - 0.34, ring_z + 0.26, SLING_HW,
                   rot=("x", 15, (8.0, blade_top - 0.34, ring_z))))
    # Honed blade with darker top spine and recessed fuller groove on both faces!
    out.append(box(7.89, blade_top - 0.95, ring_z - 8.6, 8.11, blade_top - 0.16, ring_z - 0.28, BLADE,
                   east=BLADE, west=BLADE, down=TITANIUM))
    # Darker spine ridge along top.
    out.append(box(7.87, blade_top - 0.16, ring_z - 8.6, 8.13, blade_top + 0.02, ring_z - 0.28, BLADE_SPINE, up=BLADE_SPINE))
    # Distinct fuller groove along both blade sides (offset outward by 0.015 to avoid z-fighting!).
    out.append(box(8.11, blade_top - 0.56, ring_z - 6.8, 8.13, blade_top - 0.28, ring_z - 0.95, BLADE_FULLER, only=("east",)))
    out.append(box(7.87, blade_top - 0.56, ring_z - 6.8, 7.89, blade_top - 0.28, ring_z - 0.95, BLADE_FULLER, only=("west",)))
    # Smooth clip-point angled tip (tucked slightly into blade end for zero seam gap).
    tip = box(7.90, blade_top - 0.95, ring_z - 9.65, 8.10, blade_top - 0.18, ring_z - 8.48, BLADE, up=BLADE_SPINE)
    out += gunkit.rotate([tip], gunkit.rx(-18), (8, blade_top - 0.95, ring_z - 8.58))
    # Ribbed ergonomic handle segments & steel pommel with locking lug button.
    if handle > 0:
        out.append(box(7.67, blade_top - 0.85, ring_z + 0.72, 8.33, blade_top + 0.05, ring_z + 0.72 + handle, BLADE_GRIP))
        n_ribs = max(2, int(handle / 0.55))
        step = handle / n_ribs
        for i in range(n_ribs):
            rz0 = ring_z + 0.72 + i * step + 0.08
            rz1 = rz0 + step * 0.52
            if rz1 < ring_z + 0.72 + handle:
                out.append(box(7.62, blade_top - 0.89, rz0, 8.38, blade_top + 0.09, rz1, RUBBER))
        out.append(box(7.63, blade_top - 0.92, ring_z + 0.72 + handle, 8.37, blade_top + 0.12, ring_z + 1.04 + handle, SLING_HW, south=TITANIUM))
        out.append(box(7.82, blade_top - 0.54, ring_z + 1.04 + handle, 8.18, blade_top - 0.22, ring_z + 1.12 + handle, BOLT, south=BOLT))
    return out


def choke(z, y, r):
    """Extended shotgun choke tube: shaded brushed steel tube, prominent diamond-knurled grab band, brass index ring, dark bore crown."""
    out = oct_cyl(z - 1.64, z + 0.02, y, r + 0.08, TITANIUM, hi=TITANIUM, lo=MOUNT, cap_n=SUP_CAP, caps=(True, False))
    out += oct_cyl(z - 0.82, z - 0.30, y, r + 0.17, CHOKE, hi=TITANIUM, lo=KNURL_DARK, caps=(True, True), stagger=0.005)
    out += oct_cyl(z - 0.30, z - 0.18, y, r + 0.13, BRASS, hi=BRASS, lo=BRASS, caps=(True, False), stagger=0.008)
    out.append(box(7.72, y - 0.28, z - 1.66, 8.28, y + 0.28, z - 1.60, BORE_DARK, only=("north",)))
    return out


def compensator(z, y):
    """Sculpted tactical compensator with real 3D recessed top & side baffle chambers and narrowed dark bore crown."""
    out = []
    # Knurled collar at the muzzle.
    out += oct_cyl(z - 0.34, z - 0.02, y, 0.58, KNURL_DARK, hi=MOUNT, lo=SUP_LO, cap=COMP_BODY, caps=(True, True))
    # Inner dark chamber core so the top and side gas ports look genuinely hollowed out!
    out.append(box(7.74, y - 0.36, z - 2.34, 8.26, y + 0.36, z - 0.34, COMP_PORT, only=("east", "west", "up")))
    # Bottom solid spine floor.
    out.append(box(7.42, y - 0.62, z - 2.40, 8.58, y - 0.36, z - 0.34, COMP_BODY, down=SUP_LO, up=COMP_PORT))
    # Side outer cheek rails framing side vents (recessed back from front face to prevent coplanar overlaps).
    out.append(box(7.38, y - 0.36, z - 2.34, 7.60, y + 0.12, z - 0.34, COMP_BODY, up=TITANIUM))
    out.append(box(8.40, y - 0.36, z - 2.34, 8.62, y + 0.12, z - 0.34, COMP_BODY, up=TITANIUM))
    # 4 raised beveled baffle dividers across the top creating 3 true 3D recessed gas ports!
    for k, bz in enumerate((z - 0.34, z - 1.00, z - 1.66, z - 2.32)):
        z_a = bz - 0.22 if k < 3 else bz - 0.12
        z_b = bz if k < 3 else bz + 0.10
        out.append(box(7.34, y + 0.12, z_a, 8.66, y + 0.60, z_b, COMP_BODY, up=TITANIUM,
                       north=SUP_CAP if k == 3 else COMP_PORT, south=COMP_BODY))
    # Front lower face + recessed dark bore crown (inset y by 0.02 so never coplanar with cheek rails).
    out.append(box(7.42, y - 0.34, z - 2.44, 8.58, y + 0.10, z - 2.34, COMP_BODY, north=SUP_CAP))
    out.append(box(7.72, y - 0.26, z - 2.46, 8.28, y + 0.26, z - 2.40, BORE_DARK, only=("north",)))
    return out


def gunsmith_layers(gun, spec, fits, case, on_slide):
    """The Gunsmith attachments' layers for one gun: each slot its own select (fitted items in a slot never overlap, so a
    second select on the same component only ever adds the one that's fitted)."""
    layers = []
    muzzle = []
    if fits.get("compensator") and spec.get("muzzle"):
        muzzle.append(case("compensator", compensator(*spec["muzzle"])))
    if fits.get("bayonet"):
        muzzle.append(case("bayonet", bayonet(*fits["bayonet"])))
    if fits.get("choke"):
        muzzle.append(case("shotgun_choke", choke(*fits["choke"])))
    if muzzle:
        layers.append(select("tomyen:muzzle_attachment", muzzle))
    under = []
    if fits.get("flashlight"):
        under.append(case("flashlight", flashlight(*spec["laser"])))
    if fits.get("bipod"):
        folded = case("bipod", bipod(*fits["bipod"], False))
        deployed = case("bipod_deployed", bipod(*fits["bipod"], True))
        # Swung down while the holder is braced on it (tomyen:bipod, the M249's, eases 0-3 as they crouch and stand).
        under.append((folded[0], OrderedDict([("type", "minecraft:range_dispatch"), ("property", "tomyen:bipod"),
                                              ("entries", [OrderedDict([("threshold", 1.5), ("model", OrderedDict(
                                                  [("type", "minecraft:model"), ("model", deployed[1])]))])]),
                                              ("fallback", OrderedDict([("type", "minecraft:model"), ("model", folded[1])]))])))
    if under:
        layers.append(select("tomyen:underbarrel_attachment", under))
    if fits.get("sling"):
        layers.append(select("tomyen:grip_attachment", [case("rifle_sling", sling(*fits["sling"]))]))
    optics = []
    if fits.get("scope2") and spec.get("optic"):
        optics.append(("hunting_scope_2x", lambda: hunting_scope(*spec["optic"], 2)))
    if fits.get("scope4") and spec.get("optic"):
        optics.append(("hunting_scope_4x", lambda: hunting_scope(*spec["optic"], 4)))
    if optics:
        layers.append(on_slide("tomyen:optic_attachment", optics))
    return layers


for gun, spec in GUNS.items():
    base = json.load(open(os.path.join(MODELS, f"{gun}.json")), object_pairs_hook=OrderedDict)
    display = base["display"]
    layers = []
    def case(name, elements):
        return (f"tomyen:{name}", write_model(gun, name, elements, display))

    def on_slide(component, parts):
        """parts: (attachment name, element builder). On a slide-mounted pistol the layer follows the racking frames."""
        resting = select(component, [case(name, build()) for name, build in parts])
        cover = COVER_HINGE.get(gun)
        if cover:
            hy, hz = cover["hinge"]
            entries = []
            for frame, angle in sorted(cover["angles"].items()):
                cases = [(f"tomyen:{name}", write_model(gun, f"{name}_o{frame}", gunkit.rotate(build(), gunkit.rx(angle), (8.0, hy, hz)),
                                                       display)) for name, build in parts]
                entries.append(OrderedDict([("threshold", frame - 0.5), ("model", select(component, cases))]))
            entries.append(OrderedDict([("threshold", max(cover["angles"]) + 0.5), ("model", resting)]))
            return OrderedDict([("type", "minecraft:range_dispatch"), ("property", "tomyen:gun_animation"), ("entries", entries),
                                ("fallback", resting)])
        travel = SLIDE_TRAVEL.get(gun)
        if not travel:
            return resting
        entries = []
        for frame, dz in enumerate(travel, start=1):
            cases = []
            for name, build in parts:
                elements = build()
                shift_z(elements, dz)
                cases.append((f"tomyen:{name}", write_model(gun, f"{name}_f{frame}", elements, display)))
            entries.append(OrderedDict([("threshold", frame - 0.5), ("model", select(component, cases))]))
        # Frames past 6 are the magazine coming out, with the slide forward.
        entries.append(OrderedDict([("threshold", len(travel) + 0.5), ("model", resting)]))
        return OrderedDict([("type", "minecraft:range_dispatch"), ("property", "tomyen:gun_animation"), ("entries", entries),
                            ("fallback", resting)])
    own = spec.get("own", False)
    if spec.get("muzzle"):
        z, y = spec["muzzle"]
        layers.append(select("tomyen:muzzle_attachment", [
            case("suppressor", suppressor(z, y, spec["sup"])), case("oil_can_suppressor", oil_can(z, y)),
            case("muzzle_brake", muzzle_brake(z, y)), case("flash_hider", flash_hider(z, y))]))
    if not own:
        layers.append(select("tomyen:underbarrel_attachment", [
            case("laser_sight", laser(*spec["laser"])), case("green_laser_sight", green_laser(*spec["laser"]))]))
    if spec.get("grip"):
        gz, gy = spec["grip"]
        layers.append(select("tomyen:grip_attachment", [
            case("vertical_grip", vertical_grip(gz, gy)), case("angled_grip", angled_grip(gz, gy)),
            case("stubby_grip", stubby_grip(gz, gy)), case("handstop", handstop(gz, gy))]))
    if spec.get("optic") and not own:
        o = spec["optic"]
        layers.append(on_slide("tomyen:optic_attachment", [
            ("red_dot_sight", lambda: red_dot(*o)), ("holographic_sight", lambda: holographic(*o)), ("kobra_sight", lambda: kobra(*o))]))
    if spec.get("switch"):
        layers.append(on_slide("tomyen:fire_control_attachment", [("glock_switch", glock_switch)]))
    layers += gunsmith_layers(gun, spec, GUNSMITH.get(gun, {}), case, on_slide)

    path = os.path.join(ITEMS, f"{gun}.json")
    item = json.load(open(path), object_pairs_hook=OrderedDict)
    gun_model = item["model"]
    if gun_model.get("type") == "minecraft:composite":
        gun_model = gun_model["models"][0]  # already wrapped: rebuild the attachment layers
    if gun_model.get("type") == "minecraft:condition" and gun_model.get("component") == "tomyen:optic_attachment":
        gun_model = gun_model["on_false"]  # and the iron-sight switch
    if gun in IRON_SIGHTS:
        gun_model = OrderedDict([("type", "minecraft:condition"), ("property", "minecraft:has_component"),
                                 ("component", "tomyen:optic_attachment"),
                                 ("on_true", without_iron_sights(gun, gun_model)), ("on_false", gun_model)])
    item["model"] = OrderedDict([("type", "minecraft:composite"), ("models", [gun_model] + layers)])
    with open(path, "w") as f:
        json.dump(item, f, indent=2)
        f.write("\n")

# ------------------------------------------------------------------------------------------- textures


def png(path, w, h, px):
    raw = b"".join(b"\x00" + b"".join(struct.pack("BBBB", *px[y * w + x]) for x in range(w)) for y in range(h))
    def chunk(t, d): return struct.pack(">I", len(d)) + t + d + struct.pack(">I", zlib.crc32(t + d) & 0xFFFFFFFF)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", struct.pack(">IIBBBBB", w, h, 8, 6, 0, 0, 0))
                + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))


rnd = random.Random(5)


def rgb(h, a=255, jitter=0):
    r, g, b = (h >> 16) & 255, (h >> 8) & 255, h & 255
    d = rnd.randint(-jitter, jitter) if jitter else 0
    c = lambda v: max(0, min(255, v + d))
    return (c(r), c(g), c(b), a)


# Attachment parts atlas: 256x256 texels, 16 per model UV unit, so each 2x2 UV swatch is 32x32 crisp texels.
# Authentic Mojang Jappa painterly shading: smooth hue-shifted 5-tone ramps, soft edge bevels, subtle machined sheen,
# knurling, stippled polymer, blued gunmetal, brushed titanium, brass, vintage oil-filter paint, tinted optical glass,
# woven olive-drab webbing, honed blade with fuller — NO harsh black outlines, NO random static noise!
SCALE = 16
W = 16 * SCALE  # 256
px = [(0, 0, 0, 0)] * (W * W)


def rgba(h, a=255):
    return ((h >> 16) & 255, (h >> 8) & 255, h & 255, a)


def mix_hex(a, b, t):
    t = max(0.0, min(1.0, t))
    ra, ga, ba = (a >> 16) & 255, (a >> 8) & 255, a & 255
    rb, gb, bb = (b >> 16) & 255, (b >> 8) & 255, b & 255
    return (int(ra + (rb - ra) * t) << 16) | (int(ga + (gb - ga) * t) << 8) | int(ba + (bb - ba) * t)


def ramp_hex(cols, t):
    t = max(0.0, min(1.0, t)) * (len(cols) - 1)
    i = min(len(cols) - 2, int(t))
    return mix_hex(cols[i], cols[i + 1], t - i)


def fill(u0, v0, u1, v1, f):
    for y in range(v0 * SCALE, v1 * SCALE):
        for x in range(u0 * SCALE, u1 * SCALE):
            px[y * W + x] = f(x - u0 * SCALE, y - v0 * SCALE)


def jappa_plate(cell_uv, cols, sheen=0.14, h_lines=(), v_lines=(), bevel=2, brush=0.0):
    """cols: (hi, lt, md, lo, dk). Smooth directional tone + soft top/left bevel + subtle brushed metal lines."""
    hi, lt, md, lo, dk = cols
    def f(x, y):
        # Smooth top-to-bottom base shading + subtle diagonal specular sheen.
        ty = y / 31.0
        tx = x / 31.0
        t = ty * 0.72 + (1.0 - abs(tx + ty - 0.85)) * (-sheen)
        if brush > 0.0:
            t += math.sin(y * 1.15 + tx * 0.5) * brush
        col = ramp_hex((hi, lt, md, lo, dk), t)
        # Soft 1-step Jappa bevels (never harsh black borders).
        if y < bevel or x < bevel - 1:
            col = mix_hex(col, hi, 0.35 if y < bevel else 0.18)
        elif y >= 32 - bevel:
            col = mix_hex(col, dk, 0.35)
        elif x >= 31:
            col = mix_hex(col, dk, 0.18)
        if y in h_lines:
            col = mix_hex(col, dk, 0.45)
        if y - 1 in h_lines:
            col = mix_hex(col, hi, 0.20)
        if x in v_lines:
            col = mix_hex(col, dk, 0.40)
        return rgba(col)
    fill(*cell_uv, f)


def knurl_cell(cell_uv, hi, md, lo, dk, pitch=4):
    """Crisp machined diamond knurling."""
    def f(x, y):
        a = (x + y) % pitch
        b = (x - y + 64) % pitch
        if a == 0 and b == 0:
            return rgba(hi)
        if a == 0 or b == 0:
            return rgba(lo if (x + y) % (pitch * 2) < pitch else dk)
        if a == 1 and b == 1:
            return rgba(hi)
        return rgba(md if (x // pitch + y // pitch) % 2 == 0 else mix_hex(md, lo, 0.35))
    fill(*cell_uv, f)


def ribs_h_cell(cell_uv, hi, md, lo, dk, period=6):
    """Machined horizontal grip ribs with rounded highlight ridges."""
    def f(x, y):
        p = y % period
        if p == 0:
            return rgba(dk)
        if p == 1:
            return rgba(hi)
        if p == 2:
            return rgba(mix_hex(hi, md, 0.45))
        if p == period - 1:
            return rgba(lo)
        return rgba(md)
    fill(*cell_uv, f)


def ribs_v_cell(cell_uv, hi, md, lo, dk, period=4):
    """Vertical flutes / knurl ridges (for dials, oil filter wrench caps, flutes)."""
    def f(x, y):
        p = x % period
        base = dk if p == 0 else hi if p == 1 else md if p == 2 else lo
        if y < 2:
            base = mix_hex(base, hi, 0.30)
        elif y >= 30:
            base = mix_hex(base, dk, 0.30)
        return rgba(base)
    fill(*cell_uv, f)


def stipple_cell(cell_uv, hi, md, lo, dk):
    """Tactical fine polymer stippling (deliberate micro-weave, NOT random static)."""
    def f(x, y):
        edge_t = 0.0
        if y < 2:
            return rgba(hi if (x + y) % 2 == 0 else mix_hex(hi, md, 0.35))
        if y >= 30:
            return rgba(dk if (x + y) % 2 == 0 else lo)
        checker = ((x * 3 + y * 5) % 7)
        c = md if checker < 3 else lo if checker < 6 else mix_hex(hi, md, 0.5)
        if x < 2 or x >= 30:
            c = mix_hex(c, dk if x >= 30 else hi, 0.20)
        return rgba(c)
    fill(*cell_uv, f)


def circle_cap(cell_uv, outer_cols, inner_dark, rim_hi, r_bore=8.5, r_chamfer=11.5):
    """Concentric machined end cap with chamfered steel crown & deep dark bore cavity."""
    def f(x, y):
        d = math.hypot(x - 15.5, y - 15.5)
        if d < r_bore:
            return rgba(inner_dark if d < r_bore - 2.0 else mix_hex(inner_dark, outer_cols[4], 0.5))
        if d < r_chamfer:
            # Top-lit inner chamfer ring.
            lit = 0.25 + 0.75 * max(0.0, -(y - 15.5) / max(1.0, d))
            return rgba(mix_hex(outer_cols[3], rim_hi, lit * 0.7))
        t = (y / 31.0) * 0.6 + (d / 22.0) * 0.25
        return rgba(ramp_hex(outer_cols, t))
    fill(*cell_uv, f)


def diode_lens(cell_uv, housing_cols, lens_outer, lens_mid, lens_hot, r_lens=9.5):
    """Recessed emitter bezel with glowing optical diode lens."""
    def f(x, y):
        d = math.hypot(x - 15.5, y - 15.5)
        if d < 3.6:
            return rgba(mix_hex(lens_hot, 0xFFFFFF, 0.65 if d < 1.8 else 0.25))
        if d < 6.4:
            return rgba(lens_hot)
        if d < r_lens:
            t = (d - 6.4) / max(1.0, r_lens - 6.4)
            return rgba(mix_hex(lens_mid, lens_outer, t))
        if d < r_lens + 2.0:
            lit = max(0.0, -(y - 15.5) / max(1.0, d))
            return rgba(mix_hex(housing_cols[4], housing_cols[0], lit * 0.65))
        return rgba(ramp_hex(housing_cols, y / 31.0))
    fill(*cell_uv, f)


# --- Cool-slate hue-shifted 5-tone Mojang Jappa material ramps (hi, lt, md, lo, dk) ---
R_GUNMETAL = (0x5B626E, 0x424852, 0x31363E, 0x24282F, 0x171A1F)
R_SUP_HI   = (0x6B7380, 0x525964, 0x404650, 0x31363E, 0x23272E)
R_SUP_LO   = (0x3D434C, 0x2B3038, 0x1F2329, 0x16191E, 0x0E1014)
R_STEEL    = (0xBCC5CE, 0x939CA7, 0x737C87, 0x565E68, 0x3A4048)
R_TITANIUM = (0xD6DEE6, 0xAEB7C2, 0x8C95A1, 0x6A727E, 0x4A505A)
R_MOUNT    = (0x767E8A, 0x59606B, 0x454B55, 0x343942, 0x252830)
R_POLYMER  = (0x4D5158, 0x383B41, 0x2A2D32, 0x1F2126, 0x15171A)
R_FDE_TAN  = (0xD0BC92, 0xB8A377, 0x9E895F, 0x806D4A, 0x5E4F34)
R_OLIVE    = (0x6E785E, 0x555E48, 0x414836, 0x313628, 0x22261C)
R_EOTECH   = (0x464B54, 0x32363E, 0x24272D, 0x191B20, 0x101216)
R_BRASS    = (0xF5DD8A, 0xDBB856, 0xB89138, 0x8E6D24, 0x5E4614)
R_SCOPE    = (0x4D535E, 0x363B44, 0x262A31, 0x1B1E24, 0x121418)
R_SCOPE_HI = (0x656D7A, 0x4C535E, 0x3A404A, 0x2A2F37, 0x1D2127)
R_SCOPE_LO = (0x333840, 0x23272E, 0x191C21, 0x121418, 0x0B0C0F)
R_OIL_BLUE = (0x5E8ED4, 0x3D6CB5, 0x2A5294, 0x1D3B6E, 0x13264A)
R_OIL_HI   = (0x7AA6E6, 0x5282C9, 0x3B68AD, 0x2B4E87, 0x1C3663)
R_OIL_LO   = (0x3D65A6, 0x284A80, 0x1B345E, 0x122444, 0x0B162B)
R_BLADE    = (0xF2F7FC, 0xD2DBE3, 0xB0BAC4, 0x8A94A0, 0x646E7A)
R_FL_BODY  = (0x666B5E, 0x4F5448, 0x3D4137, 0x2E3129, 0x1F221C)
R_SWITCH_R = (0xE85A4F, 0xC9362C, 0xA1231B, 0x781711, 0x4E0E0A)

# Row 0: Suppressor, Cap, Mount, Laser, Emitters, Switch
jappa_plate(SUP_BODY, R_GUNMETAL, sheen=0.18, h_lines=(10, 21), bevel=2, brush=0.05)
circle_cap(SUP_CAP, R_GUNMETAL, 0x090A0C, 0x8F99A8, r_bore=8.0, r_chamfer=11.5)
jappa_plate(MOUNT, R_MOUNT, sheen=0.16, h_lines=(15,), bevel=2, brush=0.04)
jappa_plate(LASER_BODY, R_POLYMER, sheen=0.12, h_lines=(8, 24), v_lines=(11,), bevel=2, brush=0.02)
diode_lens(LASER_FRONT, R_POLYMER, 0x7A100D, 0xE62E22, 0xFF6B5C)
jappa_plate(DOT_HOUSING, R_GUNMETAL, sheen=0.15, bevel=2)
diode_lens(DOT_EMITTER, (0x6B1C18, 0x4F1310, 0x3A0C0A, 0x260806, 0x170403), 0x8F1812, 0xF23022, 0xFF705E)
jappa_plate(SWITCH, R_GUNMETAL, sheen=0.22, h_lines=(16,), v_lines=(8, 23), bevel=2, brush=0.06)

# Row 1: Oil Filter Vintage Label, Wrench Cap, Brake, Flash Hider, Green Laser, Kobra, EOTech
def paint_oilcan_label(x, y):
    # Rich vintage cream label band framed by crimson pinstripes & tiny dark-blue printed lettering bars!
    if y < 4:
        return rgba(ramp_hex(R_OIL_BLUE, y / 10.0))
    if y >= 28:
        return rgba(ramp_hex(R_OIL_BLUE, 0.65 + (y - 28) / 10.0))
    if y in (4, 5, 26, 27):
        return rgba(0xB83630 if y in (4, 27) else 0x8F241F)
    if y in (6, 25):
        return rgba(0xF5EFE0)
    # Vintage cream label with subtle curved top sheen and printed blue/red graphic stripe.
    cream = mix_hex(0xF4EEDF, 0xDDD4BE, abs(y - 13) / 18.0)
    if 10 <= y <= 14 and 5 <= x <= 26 and (x % 5 != 0):
        cream = 0x234782
    elif 17 <= y <= 19 and 7 <= x <= 24 and (x % 4 != 0):
        cream = 0xB83630
    elif y == 21 and 8 <= x <= 22:
        cream = 0x5A6678
    return rgba(cream)
fill(*OILCAN_BODY, paint_oilcan_label)
circle_cap(OILCAN_CAP, R_STEEL, 0x0E1014, 0xD8E0E8, r_bore=7.5, r_chamfer=11.0)
jappa_plate(BRAKE, R_STEEL, sheen=0.24, bevel=2, brush=0.07)
jappa_plate(FLASH, R_GUNMETAL, sheen=0.18, h_lines=(12,), bevel=2, brush=0.04)
jappa_plate(GREEN_LASER_BODY, R_FDE_TAN, sheen=0.14, h_lines=(8, 24), v_lines=(11,), bevel=2, brush=0.02)
diode_lens(GREEN_LASER_FRONT, (0x4A4338, 0x383229, 0x2A251E, 0x1E1A15, 0x12100D), 0x147024, 0x2EE64A, 0x8AFF9C)
jappa_plate(KOBRA_BODY, R_OLIVE, sheen=0.14, h_lines=(16,), bevel=2, brush=0.03)
jappa_plate(EOTECH_BODY, R_EOTECH, sheen=0.16, h_lines=(14,), bevel=2, brush=0.03)

# Row 2: Tinted Optical Glasses, Reticle, Bolt, Rubber, Optic Body, Kobra Dial, EOTech Button
def paint_glass(cell_uv, tint, sheen_col, a_base, a_sheen):
    def f(x, y):
        # Soft diagonal anti-reflective optical reflection streaks.
        d1 = x + y
        d2 = x + y - 8
        if 18 <= d1 <= 23 or 30 <= d2 <= 32:
            return rgba(sheen_col, a_sheen)
        edge = (x < 2 or x >= 30 or y < 2 or y >= 30)
        return rgba(mix_hex(tint, 0xFFFFFF, 0.15) if edge else tint, a_base + (25 if edge else 0))
    fill(*cell_uv, f)
paint_glass(GLASS_BLUE, 0x88BEE6, 0xD8F0FF, 58, 108)
paint_glass(GLASS_AMBER, 0xE6BA68, 0xFFF0C4, 68, 118)
fill(*RETICLE, lambda x, y: rgba(0xFF3224))
circle_cap(BOLT, R_TITANIUM, 0x3D434C, 0xEEF4FA, r_bore=4.5, r_chamfer=9.5)
stipple_cell(RUBBER, 0x33363C, 0x222428, 0x181A1D, 0x101114)
jappa_plate(OPTIC_BODY, R_SCOPE, sheen=0.20, h_lines=(15,), bevel=2, brush=0.04)
ribs_v_cell(KOBRA_DIAL, 0x626B54, 0x414836, 0x2E3326, 0x1E2118, period=4)
jappa_plate(EOTECH_BUTTON, R_MOUNT, sheen=0.16, h_lines=(15,), bevel=3)

# Row 3: Grips, Knurled Steel, Brass, Bore Dark, Suppressor Ring, Titanium
ribs_h_cell(GRIP_BODY, 0x4A4E56, 0x2E3137, 0x202227, 0x15171B, period=6)
knurl_cell(GRIP_SIDE, 0x444850, 0x2A2D33, 0x1C1E22, 0x121317, pitch=6)
jappa_plate(GRIP_CAP, R_POLYMER, sheen=0.15, bevel=3)
knurl_cell(KNURL_DARK, 0x5B626E, 0x3B4049, 0x272B32, 0x181A1F, pitch=4)
jappa_plate(BRASS, R_BRASS, sheen=0.28, bevel=2, brush=0.06)
circle_cap(BORE_DARK, (0x1D2026, 0x16181D, 0x101216, 0x0B0C0F, 0x060708), 0x040506, 0x2A2F38, r_bore=11.0, r_chamfer=14.0)
jappa_plate(SUP_RING, R_TITANIUM, sheen=0.25, h_lines=(15,), bevel=2, brush=0.05)
jappa_plate(TITANIUM, R_TITANIUM, sheen=0.26, bevel=2, brush=0.06)

# Row 4: Scopes, Reticle Dark, Flashlight, Bipod, Sling Strap
jappa_plate(SCOPE_BODY, R_SCOPE, sheen=0.22, bevel=2, brush=0.04)
jappa_plate(SCOPE_RING, R_STEEL, sheen=0.24, bevel=2, brush=0.05)
fill(*RETICLE_DARK, lambda x, y: rgba(0x0A0B0E))
jappa_plate(FL_BODY, R_FL_BODY, sheen=0.18, h_lines=(8, 16, 24), bevel=2, brush=0.04)
def paint_fl_lens(x, y):
    d = math.hypot(x - 15.5, y - 15.5)
    if d < 5.5:
        return rgba(0xFFFFFF)
    if d < 9.5:
        return rgba(mix_hex(0xFFF6DC, 0xF5D98E, (d - 5.5) / 4.0))
    if d < 13.0:
        ring = 0xE6C672 if int(d) % 2 == 0 else 0xF5E1A8
        return rgba(ring)
    return rgba(ramp_hex(R_STEEL, y / 31.0))
fill(*FL_LENS, paint_fl_lens)
ribs_v_cell(FL_HEAD, 0x6A727F, 0x424852, 0x2C3038, 0x1B1E24, period=5)
jappa_plate(BIPOD_LEG, R_STEEL, sheen=0.26, bevel=2, brush=0.07)
def paint_sling(x, y):
    # Olive-drab woven nylon twill webbing with crisp stitched top/bottom hems!
    if y in (0, 1, 30, 31):
        return rgba(0x3D4425)
    if y in (3, 28):
        return rgba(0x9BA36C if (x // 3) % 2 == 0 else 0x4D542E)
    twill = (x + y) % 4
    c = 0x7A844A if twill == 0 else 0x6B7440 if twill < 3 else 0x5A6234
    return rgba(c)
fill(*SLING_STRAP, paint_sling)

# Row 5: Sling HW, Bayonet Blade, Grip, Choke, Compensator, Turret Top, Blade Spine
jappa_plate(SLING_HW, R_STEEL, sheen=0.22, bevel=2, brush=0.05)
def paint_blade(x, y):
    # Honed steel flat with razor-bright bottom edge bevel and crisp sheen diagonal!
    t = 1.0 - (y / 31.0)
    sheen = 0.25 if 12 <= (x + y) % 32 <= 16 else 0.0
    if y >= 26:
        col = mix_hex(0xE8F0F8, 0xFFFFFF, (y - 26) / 6.0)
    elif y < 3:
        col = R_BLADE[3]
    else:
        col = ramp_hex(R_BLADE, max(0.0, t * 0.7 - sheen))
    return rgba(col)
fill(*BLADE, paint_blade)
ribs_h_cell(BLADE_GRIP, 0x4D525B, 0x30343B, 0x202328, 0x14161A, period=5)
knurl_cell(CHOKE, 0xBCC5CE, 0x858E99, 0x5C646E, 0x3D434B, pitch=5)
jappa_plate(COMP_BODY, R_GUNMETAL, sheen=0.20, bevel=2, brush=0.05)
fill(*COMP_PORT, lambda x, y: rgba(0x060709 if 3 <= x <= 28 and 3 <= y <= 28 else 0x14171C))
def paint_scope_top(x, y):
    d = math.hypot(x - 15.5, y - 15.5)
    if d > 13.5:
        return rgba(R_GUNMETAL[3])
    if 10.5 < d <= 13.5:
        ang = math.atan2(y - 15.5, x - 15.5)
        tick = abs(math.sin(ang * 6.0)) > 0.92
        return rgba(0xDCE4EC if tick else R_MOUNT[3])
    if d < 3.0:
        return rgba(R_TITANIUM[1])
    return rgba(ramp_hex(R_GUNMETAL, y / 31.0))
fill(*SCOPE_TOP, paint_scope_top)
jappa_plate(BLADE_SPINE, (0x98A2AE, 0x7A838F, 0x626B76, 0x4A515B, 0x333840), sheen=0.22, bevel=2)

# Row 6: Extended Shaded Swatches (Oil Crimp, Oil Hi/Lo, Sup Hi/Lo, Scope Hi/Lo, LED Red)
ribs_v_cell(OILCAN_CRIMP, 0xC6CFD8, 0x8D96A1, 0x646D78, 0x424852, period=4)
jappa_plate(OILCAN_BLUE_HI, R_OIL_HI, sheen=0.22, bevel=1, brush=0.04)
jappa_plate(OILCAN_BLUE_LO, R_OIL_LO, sheen=0.10, bevel=1, brush=0.03)
jappa_plate(SUP_HI, R_SUP_HI, sheen=0.22, h_lines=(10, 21), bevel=1, brush=0.05)
jappa_plate(SUP_LO, R_SUP_LO, sheen=0.10, h_lines=(10, 21), bevel=1, brush=0.03)
jappa_plate(SCOPE_HI, R_SCOPE_HI, sheen=0.26, bevel=1, brush=0.04)
jappa_plate(SCOPE_LO, R_SCOPE_LO, sheen=0.10, bevel=1, brush=0.03)
diode_lens(LED_RED, (0x541410, 0x3D0D0A, 0x2B0907, 0x1C0504, 0x110302), 0xB81E16, 0xFF3A2B, 0xFFA49C, r_lens=11.5)

# Row 7: LED Green, Spring Coil, Switch Red, Pressure Pad, Bipod Collar, Oil Flute, Blade Fuller, Cooling Fin
diode_lens(LED_GREEN, (0x144F1E, 0x0D3A15, 0x09290F, 0x051A09, 0x031005), 0x189E30, 0x3BFF5A, 0xB8FFC4, r_lens=11.5)
ribs_h_cell(SPRING_COIL, 0xE6EDF4, 0x9CA6B2, 0x4E555E, 0x1D2026, period=4)
jappa_plate(SWITCH_RED, R_SWITCH_R, sheen=0.25, bevel=2)
ribs_h_cell(PRESSURE_PAD, 0x41454C, 0x272A2F, 0x1A1C20, 0x101114, period=4)
ribs_h_cell(BIPOD_COLLAR, 0x626A76, 0x3F454F, 0x292E36, 0x191C21, period=6)
ribs_v_cell(OILCAN_FLUTE, 0x5282C9, 0x2A5294, 0x1A3461, 0x10203E, period=4)
jappa_plate(BLADE_FULLER, (0x7A838E, 0x606873, 0x4A515B, 0x373D45, 0x262A30), sheen=0.14, h_lines=(6, 25), bevel=2)
ribs_h_cell(FL_FIN, 0x7A838F, 0x454B54, 0x22252B, 0x101215, period=5)

png(os.path.join(TEX, "item/attachment_parts.png"), W, W, px)


def icon(name, pixels):
    """SKIPPED: 16x16 Jappa attachment item icons are already overhauled — never overwrite!"""
    return


def line_pixels(points, colour):
    return [(x, y, colour) for x, y in points]


# Suppressor: a long black tube on the diagonal, threaded collar at the bottom-left.
sup = []
for i in range(11):
    x, y = 3 + i, 12 - i
    for dx, dy, c in [(0, 0, 0x2E3033), (1, 0, 0x232528), (0, 1, 0x1A1B1D), (-1, 0, 0x3E4146), (0, -1, 0x3E4146), (1, 1, 0x141516)]:
        sup.append((x + dx, y + dy, c))
sup += [(13, 1, 0x0B0B0C), (14, 1, 0x2E3033), (13, 0, 0x3E4146), (14, 2, 0x1A1B1D)]
sup += [(1, 13, 0x6A6E74), (2, 13, 0x55595E), (2, 14, 0x45484D), (1, 14, 0x55595E), (3, 14, 0x45484D), (2, 12, 0x6A6E74)]
icon("suppressor", sup)

# Laser sight: a small dark box with a red beam shooting out of its front.
las = []
for x in range(3, 10):
    for y in range(7, 11):
        las.append((x, y, 0x3A3D41 if y == 7 else 0x2B2D30 if y < 10 else 0x1E1F21))
for x in range(5, 8):
    las.append((x, 6, 0x55595E))
las += [(10, 8, 0xFF3020), (10, 9, 0xC02018), (2, 8, 0x45484D), (2, 9, 0x45484D)]
for x in range(11, 16):
    las.append((x, 8, 0xFF5040 if x % 2 else 0xFF3020))
icon("laser_sight", las)

# Red dot sight: a hood on a rail mount, with the red dot in the window.
rd = []
for x in range(2, 14):
    rd += [(x, 12, 0x45484D), (x, 13, 0x35383C)]
for y in range(4, 12):
    rd += [(3, y, 0x404348), (4, y, 0x303236), (12, y, 0x303236), (11, y, 0x404348)]
for x in range(3, 13):
    rd += [(x, 3, 0x505358), (x, 4, 0x303236)]
for x in range(5, 11):
    for y in range(5, 12):
        rd.append((x, y, 0x6D8FA8 if (x + y) % 5 else 0x86A6BD))
rd += [(7, 8, 0xFF2A1E), (8, 8, 0xFF2A1E), (7, 9, 0xFF2A1E), (8, 9, 0xFF2A1E)]
icon("red_dot_sight", rd)

# Glock switch: a small black back plate with the selector nub.
sw = []
for x in range(4, 12):
    for y in range(4, 12):
        sw.append((x, y, 0x26272A if y == 4 or x == 4 else 0x161618 if (x, y) != (11, 11) else 0x0C0C0D))
for x in range(6, 10):
    for y in range(6, 10):
        sw.append((x, y, 0x0E0E10))
sw += [(10, 6, 0x45484D), (11, 6, 0x45484D), (12, 6, 0x55595E), (12, 7, 0x45484D)]
icon("glock_switch", sw)

# Oil can suppressor: a fat blue filter can with a white band, adapter at the bottom-left.
oc = []
for i in range(8):
    x, y = 5 + i, 10 - i
    for dx in range(-2, 3):
        for dy in range(-2, 3):
            if abs(dx) + abs(dy) <= 3:
                band = (i == 3 or i == 4)
                c = 0xE8E4D8 if band else (0x3B6CB8 if dx + dy < 0 else 0x2F5A9E if dx + dy < 2 else 0x22457A)
                oc.append((x + dx, y + dy, c))
oc += [(2, 13, 0x6A6E74), (3, 12, 0x5C6066), (3, 13, 0x45484D), (4, 12, 0x45484D), (2, 12, 0x7A7E84)]
icon("oil_can_suppressor", oc)

# Muzzle brake: a short steel block with two ports, seen from the side.
mb = []
for x in range(4, 12):
    for y in range(6, 10):
        port = x in (6, 9) and y in (7, 8)
        mb.append((x, y, 0x111214 if port else 0x8A8F95 if y == 6 else 0x6A6E74 if y < 9 else 0x4E5257))
mb += [(12, 7, 0x2E3033), (12, 8, 0x2E3033), (3, 7, 0x45484D), (3, 8, 0x45484D)]
icon("muzzle_brake", mb)

# Flash hider: a slotted birdcage.
fh = []
for x in range(4, 12):
    for y in range(6, 10):
        slot = x % 2 == 1 and x > 4 and 7 <= y <= 8
        fh.append((x, y, 0x050505 if slot else 0x3A3C40 if y == 6 else 0x26282B))
fh += [(12, 7, 0x0A0A0B), (12, 8, 0x0A0A0B), (3, 7, 0x45484D), (3, 8, 0x45484D)]
icon("flash_hider", fh)

# Green laser: a tan box with a green beam.
gl = []
for x in range(3, 10):
    for y in range(7, 11):
        gl.append((x, y, 0xB09C74 if y == 7 else 0x9A8862 if y < 10 else 0x7A6B4C))
for x in range(5, 8):
    gl.append((x, 6, 0x55595E))
gl += [(10, 8, 0x40FF50), (10, 9, 0x20C030), (2, 8, 0x45484D), (2, 9, 0x45484D)]
for x in range(11, 16):
    gl.append((x, 8, 0x70FF80 if x % 2 else 0x40FF50))
icon("green_laser_sight", gl)

# EOTech: a black box with a big hooded window and the ring reticle.
eo = []
for x in range(2, 14):
    eo += [(x, 12, 0x2E3033), (x, 13, 0x1E1F21), (x, 3, 0x3A3C40), (x, 4, 0x1E1F21)]
for y in range(4, 12):
    eo += [(2, y, 0x2E3033), (3, y, 0x1E1F21), (13, y, 0x1E1F21), (12, y, 0x2E3033)]
for x in range(4, 12):
    for y in range(5, 12):
        eo.append((x, y, 0x6D8FA8 if (x + y) % 5 else 0x86A6BD))
for x, y in [(7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9)]:
    eo.append((x, y, 0xFF2A1E))
eo.append((7, 8, 0xFF2A1E))
icon("holographic_sight", eo)

# Kobra: olive frame with the reticle box on the right and a chevron in the window.
kb = []
for x in range(2, 14):
    kb += [(x, 12, 0x45484D), (x, 13, 0x35383C), (x, 3, 0x3C4234)]
for y in range(4, 12):
    kb += [(3, y, 0x3C4234), (11, y, 0x2E3328), (12, y, 0x3C4234), (13, y, 0x2E3328)]
for x in range(4, 11):
    for y in range(4, 12):
        kb.append((x, y, 0x7E9A8C if (x + y) % 5 else 0x92AE9F))
kb += [(7, 6, 0xFF2A1E), (6, 7, 0xFF2A1E), (8, 7, 0xFF2A1E), (5, 8, 0xFF2A1E), (9, 8, 0xFF2A1E)]
icon("kobra_sight", kb)

# Grips: black polymer shapes hanging from a rail clamp along the top.
def grip_icon(name, body):
    pixels = []
    for x in range(3, 13):
        pixels += [(x, 3, 0x6A6E74), (x, 4, 0x45484D)]
    for x, y in body:
        edge = (x - 1, y) not in body
        pixels.append((x, y, 0x3A3C40 if edge else 0x232427 if (x + y) % 2 else 0x1A1B1D))
    icon(name, pixels)
grip_icon("vertical_grip", {(x, y) for x in range(6, 10) for y in range(5, 14)} | {(x, 14) for x in range(5, 11)})
grip_icon("angled_grip", {(x, y) for x in range(3, 13) for y in range(5, 7)} | {(x, y) for y in range(7, 12) for x in range(3, 12 - (y - 7) * 2)})
grip_icon("stubby_grip", {(x, y) for x in range(5, 11) for y in range(5, 10)} | {(x, 10) for x in range(4, 12)})
grip_icon("handstop", {(x, 5) for x in range(4, 12)} | {(x, y) for y in range(6, 9) for x in range(4 + (y - 6), 7 + (y - 6))})

# Laser dot particles: soft red and green dots.
def dot_texture(name, core, mid, edge):
    dot = []
    for y in range(8):
        for x in range(8):
            d = math.hypot(x - 3.5, y - 3.5)
            dot.append(rgb(core) if d < 1.6 else rgb(mid) if d < 2.6 else rgb(edge, 200) if d < 3.4 else (0, 0, 0, 0))
    png(os.path.join(TEX, f"particle/{name}.png"), 8, 8, dot)
dot_texture("laser_dot", 0xFF5A48, 0xFF2A1A, 0xD01810)
dot_texture("green_laser_dot", 0x9AFFA0, 0x40FF50, 0x18C028)


# The Gunsmith attachments' icons: drawn row by row, one palette.
GS_PAL = {"k": 0x16171A, "K": 0x2A2C30, "g": 0x3C3F44, "s": 0x5E646C, "S": 0x8A9098, "w": 0xC6CCD2, "W": 0xF4F7FA,
          "b": 0x9CC8E8, "B": 0x6D8FA8, "y": 0xFFF4D8, "Y": 0xF2E2B4, "o": 0x373A32, "O": 0x50534A, "l": 0x6E7744,
          "L": 0x4E5530, "r": 0x2E3034, "c": 0x8E949C, "C": 0x5E636A, "m": 0x45484D, "M": 0x6A6E74}


def gs_icon(name, rows):
    pixels = []
    for y, row in enumerate(rows):
        assert len(row) == 16, (name, row)
        for x, ch in enumerate(row):
            if ch != ".":
                pixels.append((x, y, GS_PAL[ch]))
    icon(name, pixels)


gs_icon("hunting_scope_2x", [
    "................", "................", "................", "................", ".......gg.......",
    "..ggKKKKKKKKgg..", ".bgSsssssssssgK.", ".bgsssssssssgkK.", ".BgKKKKKKKKKKgk.", "..gg.mm..mm.gg..",
    "....MmmM.MmmM...", "....mmmmmmmmm...", "................", "................", "................",
    "................"])
gs_icon("hunting_scope_4x", [
    "................", "................", "................", "......gg........", ".gg...gg........",
    "bgSgKKKKKKKKKgg.", "bgsssssssssssgKk", "bgsssssssssssgKk", "BgKgKKKKKKKKKgkk", ".gg..mm...mm.gg.",
    "....MmmM..MmmM..", "....mmmmmmmmmm..", "................", "................", "................",
    "................"])
gs_icon("flashlight", [
    "................", "................", "................", "................", "................",
    "......MMMMM.....", "..KKKKmmmmm.....", ".yOOOOOOOOOOk...", ".yOooooooooOk...", ".YoooooooooOk...",
    "..KKKKooooooo...", "................", "................", "................", "................",
    "................"])
gs_icon("bipod", [
    "................", "................", "....MMMMMM......", "....mmmmmm......", ".....sS.Ss......",
    ".....sS.Ss......", "....sS...Ss.....", "....sS...Ss.....", "...sS.....Ss....", "...sS.....Ss....",
    "..sS.......Ss...", "..sS.......Ss...", ".kkK.......Kkk..", ".kk.........kk..", "................",
    "................"])
gs_icon("rifle_sling", [
    "................", ".SS.............", ".S.S............", ".SllL...........", "..lLlL..........",
    "...lLlL.........", "....lLlL........", ".....lLlL.......", "......lLlL......", ".......lLlL.....",
    "........lLlL....", ".........lLlL...", "..........lLlS..", "...........S.S..", "............SS..",
    "................"])
gs_icon("bayonet", [
    "...............W", "..............Ww", ".............Wws", "............Wws.", "...........Wws..",
    "..........Wws...", ".........Wws....", "........Wws.....", ".......Wws......", "......MSs.......",
    ".....MMSM.......", "....rrM.........", "...rrr..........", "..rrr...........", ".rrr............",
    "................"])
gs_icon("shotgun_choke", [
    "................", "................", "................", "................", "................",
    "...KcCcCcCcSSSk.", "..kKCcCcCcCMMMk.", "..kKcCcCcCcMMMk.", "...KCcCcCcCSSSk.", "................",
    "................", "................", "................", "................", "................",
    "................"])
gs_icon("compensator", [
    "................", "................", "................", "................", "................",
    "....gkgkgkgg....", "...gKKKKKKKKgk..", "...KKKKKKKKKKkk.", "...KKKKKKKKKKkk.", "...gKKKKKKKKgk..",
    "................", "................", "................", "................", "................",
    "................"])

# Item models for the attachment items.
for name in ["hunting_scope_2x", "hunting_scope_4x", "flashlight", "bipod", "rifle_sling", "bayonet", "shotgun_choke", "compensator",
             "suppressor", "laser_sight", "red_dot_sight", "glock_switch", "oil_can_suppressor", "muzzle_brake", "flash_hider",
             "green_laser_sight", "holographic_sight", "kobra_sight", "vertical_grip", "angled_grip", "stubby_grip", "handstop"]:
    with open(os.path.join(MODELS, f"{name}.json"), "w") as f:
        json.dump(OrderedDict([("parent", "minecraft:item/generated"), ("textures", OrderedDict(layer0=f"tomyen:item/{name}"))]), f, indent=2)
        f.write("\n")
    with open(os.path.join(ITEMS, f"{name}.json"), "w") as f:
        json.dump(OrderedDict(model=OrderedDict([("type", "minecraft:model"), ("model", f"tomyen:item/{name}")])), f, indent=2)
        f.write("\n")

os.makedirs(os.path.join(ASSETS, "particles"), exist_ok=True)
for name in ["laser_dot", "green_laser_dot"]:
    with open(os.path.join(ASSETS, f"particles/{name}.json"), "w") as f:
        json.dump({"textures": [f"tomyen:{name}"]}, f, indent=2)
        f.write("\n")
print("done")
