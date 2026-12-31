# ==============================================================================
# TOMYEN 3D Model Builder: Hand-Crank Drill (Zero-Fuel Starter Tier)
# Follows minecraft-jappa-3d-models SKILL.md:
#   - 128x128 Mojang Jappa atlas (strict 2.000 px/voxel, 0 mixels, 0 stretch)
#   - All coordinates snapped to 0.5-voxel increments
#   - All rotation angles strictly in {-45, -22.5, 0, 22.5, 45}
#   - Outputs:
#       assets/tomyen/textures/item/hand_crank_drill_atlas.png
#       assets/tomyen/models/item/hand_crank_drill.json (static body)
#       assets/tomyen/models/item/hand_crank_drill_spin_0..11.json (spinning parts)
#       assets/tomyen/items/hand_crank_drill.json (composite + drill_spin dispatch)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$root = "C:\Users\unima\github\TOMYEN"
$texOut = "$root\src\main\resources\assets\tomyen\textures\item\hand_crank_drill_atlas.png"
$modelsDir = "$root\src\main\resources\assets\tomyen\models\item"
$itemsDir = "$root\src\main\resources\assets\tomyen\items"
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

# --- 1. Paint 128x128 Mojang Jappa Atlas --------------------------------------
$atlas = New-Atlas 128 128

# Palette swatches laid out cleanly in 128x128 atlas (each 2 px = 1 voxel):
# (0,0)   32x32  PAL_IRON_FRAME  - wrought-iron open arch frame & collars
# (32,0)  32x32  PAL_IRON_DARK   - dark cast-iron chuck & axle bosses
# (64,0)  32x32  PAL_BRASS       - warm brass drive gear, pinion & crank arm
# (96,0)  32x32  PAL_COPPER      - copper strap collars & accents
# (0,32)  32x32  PAL_OAK_WOOD    - warm oak rear D-handle & turned crank knob
# (32,32) 32x32  PAL_DARK_WOOD   - dark walnut angled pistol grip
# (64,32) 32x32  PAL_STEEL_BRIGHT- bright steel helical auger bit & shaft
# (96,32) 32x32  Brass gear teeth strip (alternating bright/dark brass teeth)
# (0,64)  32x32  Chuck collar grooved iron
# (32,64) 32x32  Copper-brass banded strap texture

Paint-JappaPlate $atlas  0  0 32 32 $script:PAL_IRON_FRAME  -seed 11 -diagSheen $true -softBevel $false
Paint-JappaPlate $atlas 32  0 32 32 $script:PAL_IRON_DARK   -seed 22 -diagSheen $true -softBevel $false
Paint-JappaPlate $atlas 64  0 32 32 $script:PAL_BRASS       -seed 33 -diagSheen $true -softBevel $false
Paint-JappaPlate $atlas 96  0 32 32 $script:PAL_COPPER      -seed 44 -diagSheen $true -softBevel $false
Paint-JappaPlate $atlas  0 32 32 32 $script:PAL_OAK_WOOD    -seed 55 -woodGrain $true -softBevel $false
Paint-JappaPlate $atlas 32 32 32 32 $script:PAL_DARK_WOOD   -seed 66 -woodGrain $true -softBevel $false
Paint-JappaPlate $atlas 64 32 32 32 $script:PAL_STEEL_BRIGHT -seed 77 -diagSheen $true -softBevel $false

# Brass gear-tooth rim strip (96,32) 32x32
Paint-JappaPlate $atlas 96 32 32 32 $script:PAL_BRASS -seed 88 -diagSheen $true -softBevel $false
$brDark = HexColor $script:PAL_BRASS[0]
$brShad = HexColor $script:PAL_BRASS[1]
$brHi   = HexColor $script:PAL_BRASS[4]
for ($y = 0; $y -lt 32; $y++) {
    for ($x = 0; $x -lt 32; $x++) {
        if (($x % 4) -eq 0) {
            Set-Px $atlas (96 + $x) (32 + $y) $brDark
        } elseif (($x % 4) -eq 2) {
            Set-Px $atlas (96 + $x) (32 + $y) $brHi
        }
    }
}

# Chuck collar grooved iron (0,64) 32x32
Paint-JappaPlate $atlas 0 64 32 32 $script:PAL_IRON_DARK -seed 99 -diagSheen $true -softBevel $false
$irDark = HexColor $script:PAL_IRON_DARK[0]
$irHi   = HexColor $script:PAL_IRON_FRAME[3]
for ($y = 0; $y -lt 32; $y++) {
    for ($x = 0; $x -lt 32; $x++) {
        if (($y % 4) -eq 0) { Set-Px $atlas $x (64 + $y) $irDark }
        elseif (($y % 4) -eq 1) { Set-Px $atlas $x (64 + $y) $irHi }
    }
}

# Copper-brass banded strap (32,64) 32x32
Paint-JappaPlate $atlas 32 64 32 32 $script:PAL_COPPER -seed 107 -diagSheen $true -softBevel $false
$brMid = HexColor $script:PAL_BRASS[3]
for ($y = 0; $y -lt 32; $y++) {
    for ($x = 0; $x -lt 32; $x++) {
        if (($x % 6) -eq 2 -or ($x % 6) -eq 3) { Set-Px $atlas (32 + $x) (64 + $y) $brMid }
    }
}

$atlas.Save($texOut, [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()
Write-Host "Saved 128x128 atlas: $texOut" -ForegroundColor Cyan

# Material region lookup: @(px, py)
$script:MAT = @{
    iron   = @(0, 0)
    dark   = @(32, 0)
    brass  = @(64, 0)
    copper = @(96, 0)
    oak    = @(0, 32)
    walnut = @(32, 32)
    steel  = @(64, 32)
    gears  = @(96, 32)
    chuck  = @(0, 64)
    strap  = @(32, 64)
}

function SnapHalf([double]$v) {
    return [Math]::Round($v * 2.0) / 2.0
}

# Builds a box with exact 2.000 px/voxel UVs from a material swatch region
function BoxElem {
    param(
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [string]$mat,
        $rot = $null,
        [double]$inflate = 0.0,
        [int]$ox = 2,
        [int]$oy = 2
    )
    $f0 = @((SnapHalf $from[0]), (SnapHalf $from[1]), (SnapHalf $from[2]))
    $t0 = @((SnapHalf $to[0]),   (SnapHalf $to[1]),   (SnapHalf $to[2]))
    $dxPx = [int][Math]::Round(($t0[0] - $f0[0]) * 2.0)
    $dyPx = [int][Math]::Round(($t0[1] - $f0[1]) * 2.0)
    $dzPx = [int][Math]::Round(($t0[2] - $f0[2]) * 2.0)
    $reg = $script:MAT[$mat]

    # Clamp UV region inside the 32x32 swatch safely
    $nx = $reg[0] + [Math]::Min($ox, [Math]::Max(0, 32 - $dxPx))
    $ny = $reg[1] + [Math]::Min($oy, [Math]::Max(0, 32 - $dyPx))
    $ex = $reg[0] + [Math]::Min($ox, [Math]::Max(0, 32 - $dzPx))
    $ey = $reg[1] + [Math]::Min($oy, [Math]::Max(0, 32 - $dyPx))
    $ux = $reg[0] + [Math]::Min($ox, [Math]::Max(0, 32 - $dxPx))
    $uy = $reg[1] + [Math]::Min($oy, [Math]::Max(0, 32 - $dzPx))

    $faces = [ordered]@{
        north = FaceObj (Make-UV $nx $ny $dxPx $dyPx) 0 "#0"
        south = FaceObj (Make-UV $nx $ny $dxPx $dyPx) 0 "#0"
        east  = FaceObj (Make-UV $ex $ey $dzPx $dyPx) 0 "#0"
        west  = FaceObj (Make-UV $ex $ey $dzPx $dyPx) 0 "#0"
        up    = FaceObj (Make-UV $ux $uy $dxPx $dzPx) 0 "#0"
        down  = FaceObj (Make-UV $ux $uy $dxPx $dzPx) 0 "#0"
    }
    return Make-Elem -name $name -from $f0 -to $t0 -faces $faces -rot $rot -inflate $inflate
}

function RotObj([double]$angle, [string]$axis, [double[]]$origin) {
    return [ordered]@{
        angle  = $angle
        axis   = $axis
        origin = @([Math]::Round($origin[0], 4), [Math]::Round($origin[1], 4), [Math]::Round($origin[2], 4))
    }
}

# Shared display transforms matching TOMYEN's drill family (hand_drill / steel_drill)
$DISPLAY = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0);        translation = @(0.0, 2.04, -1.635);    scale = @(0.55, 0.55, 0.55) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0);        translation = @(0.0, 2.04, -1.635);    scale = @(0.55, 0.55, 0.55) }
    firstperson_righthand = [ordered]@{ rotation = @(0, 25, 0);       translation = @(1.003, 1.08, -5.996);  scale = @(0.58, 0.58, 0.58) }
    firstperson_lefthand  = [ordered]@{ rotation = @(0, 25, 0);       translation = @(1.003, 1.08, -5.996);  scale = @(0.58, 0.58, 0.58) }
    gui                   = [ordered]@{ rotation = @(-135.0, 53.41, 141.24); translation = @(2.1, -0.35, 0.18); scale = @(0.52, 0.52, 0.52) }
    ground                = [ordered]@{ rotation = @(0, 0, 0);        translation = @(0.0, 2.0, 2.526);      scale = @(0.32, 0.32, 0.32) }
    fixed                 = [ordered]@{ rotation = @(-135.0, 53.41, 141.24); translation = @(2.1, -0.35, 0.18); scale = @(0.52, 0.52, 0.52) }
}

# --- 2. Build Static Body Model (hand_crank_drill.json) -----------------------
$bodyElems = New-Object System.Collections.ArrayList

# Open wrought-iron arch frame (z = 2.0..12.5, centered at x=8, y=8)
# Top iron spine bar
[void]$bodyElems.Add((BoxElem "frame_top_bar"    @(6.5, 10.5, 3.5)  @(9.5, 12.0, 11.0) "iron" $null 0.0 2 2))
# Bottom iron cradle rail
[void]$bodyElems.Add((BoxElem "frame_bot_bar"    @(7.0, 4.5, 3.5)   @(9.0, 5.5, 11.0)  "iron" $null 0.0 4 4))
# Front-top angled iron shoulder (slopes down from y=11.5 to y=9.5 going forward -Z: +45 around X tilts top back, -45 tilts top forward)
[void]$bodyElems.Add((BoxElem "frame_front_top"  @(6.5, 9.0, 2.0)   @(9.5, 12.0, 3.5)  "iron" (RotObj 45 "x" @(8.0, 10.5, 3.5)) -0.008 3 3))
# Front-bottom angled iron shoulder
[void]$bodyElems.Add((BoxElem "frame_front_bot"  @(7.0, 4.5, 2.0)   @(9.0, 7.0, 3.5)   "iron" (RotObj -45 "x" @(8.0, 5.5, 3.5)) -0.008 3 3))
# Rear-top angled iron shoulder
[void]$bodyElems.Add((BoxElem "frame_rear_top"   @(6.5, 9.0, 11.0)  @(9.5, 12.0, 12.5) "iron" (RotObj -45 "x" @(8.0, 10.5, 11.0)) -0.008 5 3))
# Rear-bottom angled iron shoulder
[void]$bodyElems.Add((BoxElem "frame_rear_bot"   @(7.0, 4.5, 11.0)  @(9.0, 7.0, 12.5)  "iron" (RotObj 45 "x" @(8.0, 5.5, 11.0)) -0.008 5 3))

# Front & rear bearing blocks (solid collars holding the rotating center shaft)
[void]$bodyElems.Add((BoxElem "front_bearing"    @(6.5, 6.5, 1.0)   @(9.5, 9.5, 2.5)   "dark" $null 0.0 2 2))
[void]$bodyElems.Add((BoxElem "front_bearing_d"  @(6.5, 6.5, 1.0)   @(9.5, 9.5, 2.5)   "dark" (RotObj 45 "z" @(8.0, 8.0, 1.75)) -0.012 4 4))
[void]$bodyElems.Add((BoxElem "rear_bearing"     @(6.5, 6.5, 11.5)  @(9.5, 9.5, 13.5)  "dark" $null 0.0 2 2))
[void]$bodyElems.Add((BoxElem "rear_bearing_d"   @(6.5, 6.5, 11.5)  @(9.5, 9.5, 13.5)  "dark" (RotObj 45 "z" @(8.0, 8.0, 12.5)) -0.012 4 4))

# Copper-brass clamp straps (signature Create/steampunk visual accent from concept!)
[void]$bodyElems.Add((BoxElem "strap_front_top"  @(6.0, 10.5, 4.0)  @(10.0, 12.5, 5.0) "strap" $null -0.005 0 2))
[void]$bodyElems.Add((BoxElem "strap_front_bot"  @(6.5, 4.0, 4.0)   @(9.5, 5.5, 5.0)   "strap" $null -0.005 2 2))
[void]$bodyElems.Add((BoxElem "strap_rear_top"   @(6.0, 10.5, 10.0) @(10.0, 12.5, 11.0) "strap" $null -0.005 0 4))
[void]$bodyElems.Add((BoxElem "strap_rear_bot"   @(6.5, 4.0, 10.0)  @(9.5, 5.5, 11.0)  "strap" $null -0.005 2 4))
[void]$bodyElems.Add((BoxElem "strap_collar_r"   @(6.0, 6.0, 12.5)  @(10.0, 10.0, 13.5) "strap" $null -0.005 0 6))

# Left-side gear axle mount boss (connects open frame to large brass drive wheel at x=4.0..5.0)
[void]$bodyElems.Add((BoxElem "side_strut_top"   @(5.5, 8.5, 7.0)   @(7.0, 11.0, 8.0)  "iron" (RotObj -22.5 "z" @(6.5, 10.5, 7.5)) -0.006 2 2))
[void]$bodyElems.Add((BoxElem "side_strut_bot"   @(5.5, 5.0, 7.0)   @(7.0, 7.5, 8.0)   "iron" (RotObj 22.5 "z" @(6.5, 5.5, 7.5)) -0.006 2 4))
[void]$bodyElems.Add((BoxElem "axle_boss"        @(5.0, 7.0, 6.5)   @(7.0, 9.0, 8.5)   "dark" $null 0.0 4 2))
[void]$bodyElems.Add((BoxElem "axle_brass_cap"   @(8.5, 7.0, 6.5)   @(9.5, 9.0, 8.5)   "brass" $null 0.0 2 2))

# Angled Dark-Wood Pistol Grip underneath rear of frame (main hand holds here!)
[void]$bodyElems.Add((BoxElem "grip_collar"      @(7.0, 4.0, 9.5)   @(9.0, 5.0, 11.5)  "copper" $null 0.0 2 2))
[void]$bodyElems.Add((BoxElem "pistol_grip"      @(7.0, -0.5, 9.5)  @(9.0, 4.5, 11.5)  "walnut" (RotObj -22.5 "x" @(8.0, 4.5, 10.5)) 0.0 2 2))
[void]$bodyElems.Add((BoxElem "grip_pommel"      @(7.0, -1.0, 9.5)  @(9.0, 0.0, 11.5)  "brass"  (RotObj -22.5 "x" @(8.0, 4.5, 10.5)) -0.006 4 4))
[void]$bodyElems.Add((BoxElem "finger_guard"     @(7.5, 3.0, 8.5)   @(8.5, 4.5, 9.5)   "iron"   (RotObj 22.5 "x" @(8.0, 4.5, 9.5)) 0.0 2 2))

# Rear Sculpted Oak D-Handle (chest brace / back handle from concept!)
[void]$bodyElems.Add((BoxElem "dhandle_tang"     @(7.0, 7.0, 13.5)  @(9.0, 9.0, 15.0)  "iron" $null 0.0 4 2))
[void]$bodyElems.Add((BoxElem "dhandle_top_arm"  @(7.0, 8.5, 14.0)  @(9.0, 11.5, 15.5) "oak"  (RotObj 45 "x" @(8.0, 8.5, 14.5)) -0.006 2 2))
[void]$bodyElems.Add((BoxElem "dhandle_bot_arm"  @(7.0, 4.5, 14.0)  @(9.0, 7.5, 15.5)  "oak"  (RotObj -45 "x" @(8.0, 7.5, 14.5)) -0.006 4 2))
[void]$bodyElems.Add((BoxElem "dhandle_top_ext"  @(7.0, 10.5, 15.5) @(9.0, 12.0, 17.5) "oak"  $null 0.0 2 6))
[void]$bodyElems.Add((BoxElem "dhandle_bot_ext"  @(7.0, 4.0, 15.5)  @(9.0, 5.5, 17.5)  "oak"  $null 0.0 4 6))
[void]$bodyElems.Add((BoxElem "dhandle_grip"     @(7.0, 5.0, 17.0)  @(9.0, 11.0, 18.5) "oak"  $null -0.006 6 2))

$bodyModel = [ordered]@{
    credit       = "tomyen hand_crank_drill - 128x128 Jappa 3D model (2.000 px/voxel, 0 mixels)"
    texture_size = @(128, 128)
    textures     = [ordered]@{
        "0"      = "tomyen:item/hand_crank_drill_atlas"
        particle = "tomyen:item/hand_crank_drill_atlas"
    }
    display      = $DISPLAY
    elements     = $bodyElems
}

Audit-Model $bodyModel "hand_crank_drill"
$bodyJson = $bodyModel | ConvertTo-Json -Depth 12
[System.IO.File]::WriteAllText("$modelsDir\hand_crank_drill.json", $bodyJson, $utf8NoBom)

# --- 3. Build 12 Spinning Frames (hand_crank_drill_spin_0..11.json) -----------
# Every frame strictly uses valid angles in {-45, -22.5, 0, 22.5, 45} and 0.5-voxel sizes!
$spinAngles4 = @(0, 22.5, 45, -22.5)

function NearestValidAngle([double]$deg) {
    # Normalize angle to [-90, 90) (symmetry of a bar) then snap to {-45, -22.5, 0, 22.5, 45}
    $a = $deg % 180.0
    if ($a -gt 90.0)  { $a -= 180.0 }
    if ($a -lt -90.0) { $a += 180.0 }
    $valid = @(-45.0, -22.5, 0.0, 22.5, 45.0)
    $best = 0.0; $bestDiff = 999.0
    foreach ($v in $valid) {
        $d = [Math]::Abs($a - $v)
        if ($d -lt $bestDiff) { $bestDiff = $d; $best = $v }
    }
    return $best
}

$spin0Elems = $null

for ($f = 0; $f -lt 12; $f++) {
    $se = New-Object System.Collections.ArrayList
    $zAng = $spinAngles4[$f % 4]
    $xAng = $spinAngles4[$f % 4]

    # A) Center iron drive shaft spinning inside open frame
    [void]$se.Add((BoxElem "center_shaft" @(7.5, 7.5, 2.5) @(8.5, 8.5, 11.5) "steel" (RotObj $zAng "z" @(8.0, 8.0, 7.0)) 0.0 2 2))

    # B) Front meshing brass pinion gear inside open window (z = 2.5..4.0)
    [void]$se.Add((BoxElem "pinion_a" @(6.5, 6.5, 2.5) @(9.5, 9.5, 4.0) "gears" (RotObj $zAng "z" @(8.0, 8.0, 3.25)) 0.0 0 0))
    $zAng2 = $spinAngles4[($f + 2) % 4]
    [void]$se.Add((BoxElem "pinion_b" @(6.5, 6.5, 2.5) @(9.5, 9.5, 4.0) "gears" (RotObj $zAng2 "z" @(8.0, 8.0, 3.25)) -0.010 2 2))

    # C) Chunky octagonal iron chuck collar (z = -1.5..1.0)
    [void]$se.Add((BoxElem "chuck_a" @(6.0, 6.0, -1.5) @(10.0, 10.0, 1.0) "chuck" (RotObj $zAng "z" @(8.0, 8.0, -0.25)) 0.0 2 2))
    [void]$se.Add((BoxElem "chuck_b" @(6.0, 6.0, -1.5) @(10.0, 10.0, 1.0) "chuck" (RotObj $zAng2 "z" @(8.0, 8.0, -0.25)) -0.010 4 4))
    [void]$se.Add((BoxElem "chuck_nose" @(6.5, 6.5, -2.5) @(9.5, 9.5, -1.5) "iron" (RotObj $zAng "z" @(8.0, 8.0, -2.0)) 0.0 2 2))

    # D) Tapered helical steel auger bit (z = -12.0..-2.5)
    # Central tapered core tiers
    [void]$se.Add((BoxElem "bit_core_0" @(7.0, 7.0, -5.5)  @(9.0, 9.0, -2.5)  "steel" (RotObj $zAng "z" @(8.0, 8.0, -4.0)) 0.0 2 2))
    [void]$se.Add((BoxElem "bit_core_1" @(7.0, 7.0, -8.5)  @(9.0, 9.0, -5.5)  "steel" (RotObj $zAng2 "z" @(8.0, 8.0, -7.0)) -0.004 4 4))
    [void]$se.Add((BoxElem "bit_core_2" @(7.5, 7.5, -10.5) @(8.5, 8.5, -8.5)  "steel" (RotObj $zAng "z" @(8.0, 8.0, -9.5)) 0.0 6 2))
    [void]$se.Add((BoxElem "bit_tip"    @(7.5, 7.5, -12.0) @(8.5, 8.5, -10.5) "steel" (RotObj $zAng2 "z" @(8.0, 8.0, -11.25)) -0.004 8 2))

    # Spiral helical flutes marching along -Z by 0.5 voxels every 3 frames (continuous corkscrew spin!)
    $zShift = ($f % 4) * 0.5
    $fluteSpecs = @(
        @{ z0 = -3.0; rad = 1.5; angIdx = 0 },
        @{ z0 = -5.0; rad = 1.5; angIdx = 1 },
        @{ z0 = -7.0; rad = 1.5; angIdx = 2 },
        @{ z0 = -9.0; rad = 1.0; angIdx = 3 }
    )
    for ($k = 0; $k -lt $fluteSpecs.Count; $k++) {
        $sp = $fluteSpecs[$k]
        $fz = SnapHalf ($sp.z0 - $zShift)
        $r = $sp.rad
        $fa = $spinAngles4[($sp.angIdx + $f) % 4]
        # Opposing flute blade pair across X
        [void]$se.Add((BoxElem "flute_${k}_a" @((8.0 - $r), 7.5, ($fz - 1.0)) @((8.0 + $r), 8.5, $fz) "steel" (RotObj $fa "z" @(8.0, 8.0, ($fz - 0.5))) -0.008 10 4))
        $fb = $spinAngles4[($sp.angIdx + $f + 2) % 4]
        [void]$se.Add((BoxElem "flute_${k}_b" @((8.0 - $r), 7.5, ($fz - 1.0)) @((8.0 + $r), 8.5, $fz) "iron"  (RotObj $fb "z" @(8.0, 8.0, ($fz - 0.5))) -0.012 12 4))
    }

    # E) Prominent Left-Side Spoked Brass Drive Gear (x = 4.0..5.0, centered at y=8.0, z=7.5, diameter 8 voxels!)
    # Octagonal outer toothed ring (4 rotated brass segments forming a hollow spoked wheel!)
    # Top/bottom/front/back rim bars + 45-deg diagonal rim bars
    $gx0 = 4.0; $gx1 = 5.0; $gy = 8.0; $gz = 7.5
    # Rim A (0 deg + xAng)
    [void]$se.Add((BoxElem "gear_rim_top"   @($gx0, 11.0, 5.5)  @($gx1, 12.0, 9.5)  "gears" (RotObj $xAng "x" @(4.5, $gy, $gz)) 0.0 0 0))
    [void]$se.Add((BoxElem "gear_rim_bot"   @($gx0, 4.0, 5.5)   @($gx1, 5.0, 9.5)   "gears" (RotObj $xAng "x" @(4.5, $gy, $gz)) 0.0 0 4))
    [void]$se.Add((BoxElem "gear_rim_front" @($gx0, 6.0, 3.5)   @($gx1, 10.0, 4.5)  "gears" (RotObj $xAng "x" @(4.5, $gy, $gz)) 0.0 4 0))
    [void]$se.Add((BoxElem "gear_rim_back"  @($gx0, 6.0, 10.5)  @($gx1, 10.0, 11.5) "gears" (RotObj $xAng "x" @(4.5, $gy, $gz)) 0.0 4 4))
    # Diagonal rim segments (45 deg offset)
    $xAngDiag = $spinAngles4[($f + 2) % 4]
    [void]$se.Add((BoxElem "gear_rim_d1"    @($gx0, 11.0, 5.5)  @($gx1, 12.0, 9.5)  "gears" (RotObj $xAngDiag "x" @(4.5, $gy, $gz)) -0.008 2 0))
    [void]$se.Add((BoxElem "gear_rim_d2"    @($gx0, 4.0, 5.5)   @($gx1, 5.0, 9.5)   "gears" (RotObj $xAngDiag "x" @(4.5, $gy, $gz)) -0.008 2 4))
    [void]$se.Add((BoxElem "gear_rim_d3"    @($gx0, 6.0, 3.5)   @($gx1, 10.0, 4.5)  "gears" (RotObj $xAngDiag "x" @(4.5, $gy, $gz)) -0.008 6 0))
    [void]$se.Add((BoxElem "gear_rim_d4"    @($gx0, 6.0, 10.5)  @($gx1, 10.0, 11.5) "gears" (RotObj $xAngDiag "x" @(4.5, $gy, $gz)) -0.008 6 4))

    # Inner crossed brass spokes + central hub
    [void]$se.Add((BoxElem "gear_spoke_v"   @(4.0, 5.0, 7.0)    @(5.0, 11.0, 8.0)   "brass" (RotObj $xAng "x" @(4.5, $gy, $gz)) -0.014 2 2))
    [void]$se.Add((BoxElem "gear_spoke_h"   @(4.0, 7.5, 4.5)    @(5.0, 8.5, 10.5)   "brass" (RotObj $xAng "x" @(4.5, $gy, $gz)) -0.016 4 2))
    [void]$se.Add((BoxElem "gear_hub"       @(3.5, 7.0, 6.5)    @(5.0, 9.0, 8.5)    "brass" (RotObj $xAng "x" @(4.5, $gy, $gz)) 0.0 6 6))

    # F) Revolving Brass Crank Arm & Turned Oak Crank Knob (left of gear wheel, x = 0.5..3.5)
    # 30 degrees per frame around (y=8.0, z=7.5), radius 3.0 voxels
    $rad = ($f * 30.0) * [Math]::PI / 180.0
    $ky = SnapHalf ($gy + 3.0 * [Math]::Cos($rad))
    $kz = SnapHalf ($gz + 3.0 * [Math]::Sin($rad))

    # Turned oak crank knob (horizontal handle pointing out to -X for off-hand grip!)
    [void]$se.Add((BoxElem "crank_knob"     @(1.0, ($ky - 0.5), ($kz - 0.5)) @(3.0, ($ky + 1.0), ($kz + 1.0)) "oak"   $null 0.0 4 4))
    [void]$se.Add((BoxElem "crank_knob_cap" @(0.5, ($ky - 0.5), ($kz - 0.5)) @(1.0, ($ky + 1.0), ($kz + 1.0)) "steel" $null -0.004 2 2))
    [void]$se.Add((BoxElem "crank_pin"      @(3.0, $ky,         $kz)         @(4.0, ($ky + 0.5), ($kz + 0.5)) "brass" $null 0.0 2 2))

    # Brass crank arm connecting hub (8.0, 7.5) to crank pin (ky, kz) using 2 stepped/angled segments
    $my = SnapHalf (($gy + $ky) / 2.0)
    $mz = SnapHalf (($gz + $kz) / 2.0)
    $armDeg = [Math]::Atan2(($kz - $gz), ($ky - $gy)) * 180.0 / [Math]::PI
    $armSnapped = NearestValidAngle $armDeg
    # Place crank arm centered at midpoint (my, mz), spanning 3.5 voxels along its primary axis
    if ([Math]::Abs($ky - $gy) -ge [Math]::Abs($kz - $gz)) {
        [void]$se.Add((BoxElem "crank_arm" @(3.0, ($my - 1.5), ($mz - 0.5)) @(4.0, ($my + 2.0), ($mz + 0.5)) "brass" (RotObj $armSnapped "x" @(3.5, $my, $mz)) -0.006 8 2))
    } else {
        $zArmSnapped = NearestValidAngle ($armDeg - 90.0)
        [void]$se.Add((BoxElem "crank_arm" @(3.0, ($my - 0.5), ($mz - 1.5)) @(4.0, ($my + 0.5), ($mz + 2.0)) "brass" (RotObj $zArmSnapped "x" @(3.5, $my, $mz)) -0.006 8 2))
    }

    if ($f -eq 0) { $spin0Elems = $se }

    $spinModel = [ordered]@{
        credit       = "tomyen hand_crank_drill spin frame $f - 128x128 Jappa 3D model (2.000 px/voxel, 0 mixels)"
        texture_size = @(128, 128)
        textures     = [ordered]@{
            "0"      = "tomyen:item/hand_crank_drill_atlas"
            particle = "tomyen:item/hand_crank_drill_atlas"
        }
        display      = $DISPLAY
        elements     = $se
    }
    Audit-Model $spinModel "hand_crank_drill_spin_$f"
    $spinJson = $spinModel | ConvertTo-Json -Depth 12
    [System.IO.File]::WriteAllText("$modelsDir\hand_crank_drill_spin_$f.json", $spinJson, $utf8NoBom)
}

# --- 4. Write items/hand_crank_drill.json (composite + tomyen:drill_spin) -----
$entries = @()
for ($f = 1; $f -lt 12; $f++) {
    $entries += [ordered]@{
        threshold = $f
        model     = [ordered]@{
            type  = "minecraft:model"
            model = "tomyen:item/hand_crank_drill_spin_$f"
        }
    }
}
$itemDef = [ordered]@{
    model = [ordered]@{
        type     = "minecraft:select"
        property = "minecraft:display_context"
        cases    = @(
            [ordered]@{
                when  = @("gui", "ground", "fixed")
                model = [ordered]@{
                    type   = "minecraft:composite"
                    models = @(
                        [ordered]@{ type = "minecraft:model"; model = "tomyen:item/hand_crank_drill" },
                        [ordered]@{ type = "minecraft:model"; model = "tomyen:item/hand_crank_drill_spin_0" }
                    )
                }
            }
        )
        fallback = [ordered]@{
            type   = "minecraft:composite"
            models = @(
                [ordered]@{ type = "minecraft:model"; model = "tomyen:item/hand_crank_drill" },
                [ordered]@{
                    type     = "minecraft:range_dispatch"
                    property = "tomyen:drill_spin"
                    entries  = $entries
                    fallback = [ordered]@{ type = "minecraft:model"; model = "tomyen:item/hand_crank_drill_spin_0" }
                }
            )
        }
    }
}
[System.IO.File]::WriteAllText("$itemsDir\hand_crank_drill.json", ($itemDef | ConvertTo-Json -Depth 12), $utf8NoBom)

# --- 5. Write Combined Preview Model to scratch for render_3d_preview.ps1 -----
$combinedElems = New-Object System.Collections.ArrayList
foreach ($e in $bodyElems)  { [void]$combinedElems.Add($e) }
foreach ($e in $spin0Elems) { [void]$combinedElems.Add($e) }
$previewModel = [ordered]@{
    texture_size = @(128, 128)
    textures     = [ordered]@{ "0" = "tomyen:item/hand_crank_drill_atlas" }
    elements     = $combinedElems
}
$scratchPreview = "C:\Users\unima\.gemini\antigravity\brain\3527b9f6-f9f8-470d-997a-6a4d0a5c6589\scratch\hand_crank_drill_combined.json"
[System.IO.File]::WriteAllText($scratchPreview, ($previewModel | ConvertTo-Json -Depth 12), $utf8NoBom)
Write-Host "Successfully built hand_crank_drill + 12 spin frames + item def + combined preview!" -ForegroundColor Green
