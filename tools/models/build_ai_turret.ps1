# ==============================================================================
# Build AI Security Laser Turret (ai_turret_off.json / ai_turret_on.json)
# Strict 2.000 px/voxel on 128x128 Mojang Jappa atlas (0 mixels, 0 violations)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$RepoRoot  = "C:\Users\unima\github\TOMYEN"
$AtlasPath = "$RepoRoot\src\main\resources\assets\tomyen\textures\block\ai_turret_atlas.png"
$OutOff    = "$RepoRoot\src\main\resources\assets\tomyen\models\block\ai_turret_off.json"
$OutOn     = "$RepoRoot\src\main\resources\assets\tomyen\models\block\ai_turret_on.json"

$bmp = New-Atlas 128 128

# --- Material Swatch Packing (strict 2 px/voxel; 1 voxel = 2 px) ---
# Region helper: returns hashtable with px, py, pw, ph so Make-UV matches exact size!
function Paint-CautionStripe($b, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $ambD = HexColor "#a86b14"
    $ambM = HexColor "#d9981e"
    $ambH = HexColor "#f5c442"
    $blkD = HexColor "#1e2126"
    $blkM = HexColor "#2c313a"
    $blkH = HexColor "#3b424d"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $stripe = (($i + $j) % 6) -lt 3
            if ($stripe) {
                $c = if ($j -eq 0) { $ambH } elseif ($j -eq ($rh - 1)) { $ambD } else { $ambM }
            } else {
                $c = if ($j -eq 0) { $blkH } elseif ($j -eq ($rh - 1)) { $blkD } else { $blkM }
            }
            Set-Px $b ($rx + $i) ($ry + $j) $c
        }
    }
}

function Paint-TurretEye($b, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$on) {
    if ($on) {
        $d = HexColor "#9c1c24"; $m = HexColor "#e02b32"; $h = HexColor "#ff5c4d"; $w = HexColor "#ffe8d6"
        for ($j = 0; $j -lt $rh; $j++) {
            for ($i = 0; $i -lt $rw; $i++) {
                $edge = ($i -eq 0 -or $i -eq ($rw-1) -or $j -eq 0 -or $j -eq ($rh-1))
                $core = ($i -ge 2 -and $i -le ($rw-3) -and $j -ge 1 -and $j -le ($rh-2))
                $c = if ($edge) { if ($j -eq 1 -and ($i -eq 0 -or $i -eq ($rw-1))) { $m } else { $d } }
                     elseif ($core) { if ($i -ge 3 -and $i -le ($rw-4)) { $w } else { $h } }
                     else { $m }
                Set-Px $b ($rx + $i) ($ry + $j) $c
            }
        }
    } else {
        Paint-Screen $b $rx $ry $rw $rh "#181b21" "#252b34" "#38424f" "#3b2226" "#4d2a30" $false
    }
}

function Paint-MuzzleTip($b, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$on) {
    if ($on) {
        $m = HexColor "#ff3d33"
        $h = HexColor "#ff8866"
        $w = HexColor "#fff0e0"
        for ($j = 0; $j -lt $rh; $j++) {
            for ($i = 0; $i -lt $rw; $i++) {
                $c = if ($i -eq 0 -and $j -eq 0) { $w } elseif ($i -eq 1 -and $j -eq 1) { $m } else { $h }
                Set-Px $b ($rx + $i) ($ry + $j) $c
            }
        }
    } else {
        $d = HexColor "#262b33"; $m = HexColor "#3b434f"
        for ($j = 0; $j -lt $rh; $j++) {
            for ($i = 0; $i -lt $rw; $i++) {
                Set-Px $b ($rx + $i) ($ry + $j) $(if ($i -eq 0 -and $j -eq 0) { $m } else { $d })
            }
        }
    }
}

# Row 0 (y=0..24): Large dark iron base + steel plates
# base top/bot: 12x12 -> 24x24
Paint-JappaPlate $bmp 0 0 24 24 $script:PAL_IRON_DARK -seed 11 -rivets $true -panelSeam $true
# base side: 12x2 -> 24x4
Paint-JappaPlate $bmp 26 0 24 4 $script:PAL_IRON_DARK -seed 12 -rivets $true -aoBottom $true
# caution collar side: 10x1.5 -> 20x3
Paint-CautionStripe $bmp 26 6 20 3
# caution collar top: 10x10 -> 20x20
Paint-JappaPlate $bmp 52 0 20 20 $script:PAL_IRON_DARK -seed 15 -rivets $true -softBevel $true
# stepped pedestal top: 7x7 -> 14x14
Paint-JappaPlate $bmp 74 0 14 14 $script:PAL_IRON_FRAME -seed 21 -rivets $true
# pedestal side: 7x1 -> 14x2
Paint-JappaPlate $bmp 74 16 14 2 $script:PAL_IRON_FRAME -seed 22 -softBevel $false
# base corner bumper: 2x2 -> 4x4
Paint-JappaPlate $bmp 90 0 4 4 $script:PAL_STEEL_BRIGHT -seed 25 -rivets $false
# head top steel cap: 7.5x7 -> 15x14
Paint-JappaPlate $bmp 96 0 15 14 $script:PAL_STEEL_BRIGHT -seed 31 -rivets $true -panelSeam $true
# copper collar / sleeve (various)
Paint-JappaPlate $bmp 114 0 10 10 $script:PAL_COPPER -seed 41 -softBevel $true
# copper finned sleeve: 4x7 (2x3.5) and 3x7 (1.5x3.5)
Paint-Vents $bmp 26 12 4 7 $script:PAL_COPPER $true
Paint-Vents $bmp 32 12 3 7 $script:PAL_COPPER $true

# Row 1 (y=26..48): Head armor plates
# head_core front/back: 9x5 -> 18x10
Paint-JappaPlate $bmp 0 26 18 10 $script:PAL_IRON_DARK -seed 51 -rivets $true -panelSeam $false -aoBottom $true
# head_core side: 8x5 -> 16x10
Paint-JappaPlate $bmp 20 26 16 10 $script:PAL_IRON_DARK -seed 52 -rivets $true -aoBottom $true
# head_core top/bot: 9x8 -> 18x16
Paint-JappaPlate $bmp 38 26 18 16 $script:PAL_IRON_DARK -seed 53 -rivets $true
# head_rear_pack back: 6x3.5 -> 12x7 (vents!)
Paint-Vents $bmp 58 26 12 7 $script:PAL_IRON_FRAME $true
# head_rear_pack side: 1.5x3.5 -> 3x7
Paint-JappaPlate $bmp 72 26 3 7 $script:PAL_IRON_FRAME -seed 55
# head_rear_pack top: 6x1.5 -> 12x3
Paint-JappaPlate $bmp 58 35 12 3 $script:PAL_STEEL_BRIGHT -seed 56
# swivel post side: 4x3.5 -> 8x7
Paint-JappaPlate $bmp 78 26 8 7 $script:PAL_IRON_DARK -seed 59 -panelSeam $true
# swivel post top: 4x4 -> 8x8
Paint-JappaPlate $bmp 78 35 8 8 $script:PAL_IRON_FRAME -seed 60
# brow slope front: 7x1.5 -> 14x3
Paint-JappaPlate $bmp 88 26 14 3 $script:PAL_STEEL_BRIGHT -seed 61 -rivets $true
# brow slope top: 7x2 -> 14x4
Paint-JappaPlate $bmp 88 31 14 4 $script:PAL_STEEL_BRIGHT -seed 62 -rivets $true
# head_top_plate side: 7.5x1 -> 15x2 and 7x1 -> 14x2
Paint-JappaPlate $bmp 88 37 15 2 $script:PAL_STEEL_BRIGHT -seed 63 -softBevel $false
Paint-JappaPlate $bmp 88 41 14 2 $script:PAL_IRON_FRAME -seed 64 -softBevel $false
# hydraulic strut side: 1x4.5 -> 2x9 (top steel, lower copper piston!)
for ($j = 0; $j -lt 9; $j++) {
    $palUse = if ($j -lt 4) { $script:PAL_STEEL_BRIGHT } elseif ($j -lt 7) { $script:PAL_COPPER } else { $script:PAL_IRON_DARK }
    $cL = HexColor $palUse[1]; $cR = HexColor $palUse[3]
    Set-Px $bmp 106 (26 + $j) $cL
    Set-Px $bmp 107 (26 + $j) $cR
}
# strut end cap: 1x1 -> 2x2
Paint-JappaPlate $bmp 110 26 2 2 $script:PAL_COPPER -seed 65 -softBevel $false

# Row 2 (y=48..72): Ammo pods & barrels & sensor hood
# pod side (outer/inner): 5x4.5 -> 10x9 with dark vent slit + copper trim lines
Paint-JappaPlate $bmp 0 48 10 9 $script:PAL_IRON_FRAME -seed 71 -rivets $true
for ($j = 2; $j -le 6; $j += 2) {
    for ($i = 2; $i -le 7; $i++) { Set-Px $bmp $i (48 + $j) (HexColor "#20242b") }
}
# Copper strap bands on pod side
for ($j = 0; $j -lt 9; $j++) {
    Set-Px $bmp 1 (48 + $j) (HexColor "#b36044")
    Set-Px $bmp 8 (48 + $j) (HexColor "#874430")
}
# pod front/back: 2.5x4.5 -> 5x9
Paint-JappaPlate $bmp 12 48 5 9 $script:PAL_IRON_FRAME -seed 72
for ($j = 1; $j -le 7; $j += 2) {
    for ($i = 1; $i -le 3; $i++) { Set-Px $bmp (12 + $i) (48 + $j) (HexColor "#23272e") }
}
# pod top/bot cap: 2x4 -> 4x8
Paint-JappaPlate $bmp 20 48 4 8 $script:PAL_STEEL_BRIGHT -seed 73
# pod cap side: 4x0.5 -> 8x1, 2x0.5 -> 4x1
Paint-JappaPlate $bmp 26 48 8 1 $script:PAL_COPPER -seed 74 -softBevel $false
Paint-JappaPlate $bmp 26 51 4 1 $script:PAL_COPPER -seed 75 -softBevel $false
# pod vent face: 1.5x3.5 -> 3x7
Paint-Vents $bmp 36 48 3 7 $script:PAL_IRON_DARK $true
# pod vent side: 0.5x3.5 -> 1x7, 1.5x0.5 -> 3x1
Paint-JappaPlate $bmp 41 48 1 7 $script:PAL_IRON_FRAME -seed 76 -softBevel $false
Paint-JappaPlate $bmp 44 48 3 1 $script:PAL_IRON_FRAME -seed 77 -softBevel $false
# barrel upper side: 6.5x1 -> 13x2
Paint-JappaPlate $bmp 0 60 13 2 $script:PAL_STEEL_BRIGHT -seed 81 -softBevel $false
for ($i = 0; $i -lt 13; $i++) { Set-Px $bmp $i 61 (HexColor "#525c6b") }
# barrel lower side: 6x1 -> 12x2
Paint-JappaPlate $bmp 15 60 12 2 $script:PAL_IRON_FRAME -seed 82 -softBevel $false
for ($i = 0; $i -lt 12; $i++) { Set-Px $bmp (15 + $i) 61 (HexColor "#343b45") }
# barrel end: 1x1 -> 2x2
Paint-JappaPlate $bmp 29 60 2 2 $script:PAL_IRON_DARK -seed 83 -softBevel $false
# swivel collar ring: 5x1 -> 10x2
Paint-JappaPlate $bmp 33 60 10 2 $script:PAL_COPPER -seed 84 -softBevel $false
# cheek armor front: 2x4 -> 4x8 and cheek side: 1x4 -> 2x8
Paint-JappaPlate $bmp 45 60 4 8 $script:PAL_STEEL_BRIGHT -seed 85 -rivets $false
Paint-JappaPlate $bmp 51 60 2 8 $script:PAL_IRON_FRAME -seed 86 -softBevel $false
# visor bezel top/bot: 4x1 -> 8x2, 4x0.5 -> 8x1, 4x2 -> 8x4 (chin)
Paint-JappaPlate $bmp 55 60 8 2 $script:PAL_IRON_FRAME -seed 87 -softBevel $false
Paint-JappaPlate $bmp 55 64 8 1 $script:PAL_IRON_FRAME -seed 88 -softBevel $false
Paint-Vents $bmp 65 60 8 4 $script:PAL_IRON_DARK $true
# sensor hood: top 5x4 -> 10x8, front/back 5x1.5 -> 10x3, side 4x1.5 -> 8x3
Paint-JappaPlate $bmp 76 48 10 8 $script:PAL_STEEL_BRIGHT -seed 91 -rivets $true
Paint-JappaPlate $bmp 76 58 10 3 $script:PAL_IRON_FRAME -seed 92
Paint-JappaPlate $bmp 88 58 8 3 $script:PAL_IRON_FRAME -seed 93
# sensor lens slit (4x0.5 -> 8x1)
Paint-Screen $bmp 88 48 8 1 "#1a1f26" "#252b34" "#38424f" "#2c3d4a" "#456375" $false
# sensor neck: 3x3 -> 6x6, side 3x0.5 -> 6x1
Paint-JappaPlate $bmp 98 48 6 6 $script:PAL_IRON_DARK -seed 94
Paint-JappaPlate $bmp 98 56 6 1 $script:PAL_IRON_DARK -seed 95 -softBevel $false
# antenna base: 1x1 -> 2x2, 1x0.5 -> 2x1; antenna tip: 0.5x2 -> 1x4
Paint-JappaPlate $bmp 106 48 2 2 $script:PAL_IRON_FRAME -seed 96 -softBevel $false
Paint-JappaPlate $bmp 106 52 2 1 $script:PAL_IRON_FRAME -seed 97 -softBevel $false
Paint-JappaPlate $bmp 110 48 1 4 $script:PAL_STEEL_BRIGHT -seed 98 -softBevel $false
Set-Px $bmp 110 48 (HexColor "#ff4d45") # red beacon nub tip!

# Row 3 (y=72..90): Dedicated ON vs OFF emissive regions!
# targeting_eye: 4x1.5 -> 8x3 (ON at x=0, OFF at x=12)
Paint-TurretEye $bmp 0 72 8 3 $true
Paint-TurretEye $bmp 12 72 8 3 $false
# eye side/top: 0.5x1.5 -> 1x3, 4x0.5 -> 8x1
Paint-TurretEye $bmp 24 72 1 3 $true
Paint-TurretEye $bmp 27 72 1 3 $false
Paint-TurretEye $bmp 30 72 8 1 $true
Paint-TurretEye $bmp 40 72 8 1 $false
# muzzle tip front: 1x1 -> 2x2, side: 0.5x1 -> 1x2
Paint-MuzzleTip $bmp 0 78 2 2 $true
Paint-MuzzleTip $bmp 4 78 2 2 $false
Paint-MuzzleTip $bmp 8 78 1 2 $true
Paint-MuzzleTip $bmp 11 78 1 2 $false

# Generic tiny fillers for hidden/inner faces (must match exact px size!)
# 2x0.5 -> 4x1 (collar/corner top), 12x2 -> covered, 10x10 -> covered, etc.
Paint-JappaPlate $bmp 50 72 10 10 $script:PAL_IRON_DARK -seed 101 -softBevel $false
Paint-JappaPlate $bmp 62 72 12 12 $script:PAL_IRON_DARK -seed 102 -softBevel $false
Paint-JappaPlate $bmp 76 72 16 10 $script:PAL_IRON_DARK -seed 103 -softBevel $false

# Save atlas PNG
$bmp.Save($AtlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $AtlasPath" -ForegroundColor Cyan

# Helper: build 6 faces with uniform uv box
function BoxFaces($n,$s,$e,$w,$u,$d) {
    return [ordered]@{
        north = FaceObj $n; south = FaceObj $s; east = FaceObj $e;
        west = FaceObj $w; up = FaceObj $u; down = FaceObj $d
    }
}

function Build-TurretModel([bool]$isOn) {
    $light = if ($isOn) { 15 } else { 0 }
    $eyeF  = if ($isOn) { Make-UV 0 72 8 3 } else { Make-UV 12 72 8 3 }
    $eyeS  = if ($isOn) { Make-UV 24 72 1 3 } else { Make-UV 27 72 1 3 }
    $eyeT  = if ($isOn) { Make-UV 30 72 8 1 } else { Make-UV 40 72 8 1 }
    $muzF  = if ($isOn) { Make-UV 0 78 2 2 } else { Make-UV 4 78 2 2 }
    $muzS  = if ($isOn) { Make-UV 8 78 1 2 } else { Make-UV 11 78 1 2 }

    $els = New-Object System.Collections.ArrayList

    # Base plinth (12x2x12)
    [void]$els.Add((Make-Elem "base_plinth" @(2,0,2) @(14,2,14) `
        (BoxFaces (Make-UV 26 0 24 4) (Make-UV 26 0 24 4) (Make-UV 26 0 24 4) (Make-UV 26 0 24 4) (Make-UV 0 0 24 24) (Make-UV 0 0 24 24)) `
        -inflate -0.004))

    # 4 corner anchor bumpers (2x2x2)
    foreach ($cp in @(
        @("bump_nw", 1.5, 1.5), @("bump_ne", 12.5, 1.5),
        @("bump_sw", 1.5, 12.5), @("bump_se", 12.5, 12.5)
    )) {
        $x0 = $cp[1]; $z0 = $cp[2]
        [void]$els.Add((Make-Elem $cp[0] @($x0,0,$z0) @(($x0+2),2,($z0+2)) `
            (BoxFaces (Make-UV 90 0 4 4) (Make-UV 90 0 4 4) (Make-UV 90 0 4 4) (Make-UV 90 0 4 4) (Make-UV 90 0 4 4) (Make-UV 90 0 4 4)) `
            -inflate -0.006))
    }

    # Caution hazard collar (10x1.5x10)
    [void]$els.Add((Make-Elem "caution_collar" @(3,2,3) @(13,3.5,13) `
        (BoxFaces (Make-UV 26 6 20 3) (Make-UV 26 6 20 3) (Make-UV 26 6 20 3) (Make-UV 26 6 20 3) (Make-UV 52 0 20 20) (Make-UV 52 0 20 20))))

    # Stepped pedestal ring (7x1x7)
    [void]$els.Add((Make-Elem "pedestal_step" @(4.5,3.5,4.5) @(11.5,4.5,11.5) `
        (BoxFaces (Make-UV 74 16 14 2) (Make-UV 74 16 14 2) (Make-UV 74 16 14 2) (Make-UV 74 16 14 2) (Make-UV 74 0 14 14) (Make-UV 74 0 14 14))))

    # Central swivel post (4x3.5x4)
    [void]$els.Add((Make-Elem "swivel_post" @(6,4.5,6) @(10,8,10) `
        (BoxFaces (Make-UV 78 26 8 7) (Make-UV 78 26 8 7) (Make-UV 78 26 8 7) (Make-UV 78 26 8 7) (Make-UV 78 35 8 8) (Make-UV 78 35 8 8))))

    # Copper swivel bearing ring (5x1x5)
    [void]$els.Add((Make-Elem "swivel_collar" @(5.5,5.5,5.5) @(10.5,6.5,10.5) `
        (BoxFaces (Make-UV 33 60 10 2) (Make-UV 33 60 10 2) (Make-UV 33 60 10 2) (Make-UV 33 60 10 2) (Make-UV 114 0 10 10) (Make-UV 114 0 10 10))))

    # 4 angled hydraulic support struts (+-22.5 deg)
    $stFaces = BoxFaces (Make-UV 106 26 2 9) (Make-UV 106 26 2 9) (Make-UV 106 26 2 9) (Make-UV 106 26 2 9) (Make-UV 110 26 2 2) (Make-UV 110 26 2 2)
    [void]$els.Add((Make-Elem "strut_w" @(4,3,7.5) @(5,7.5,8.5) $stFaces -rot @{ angle=-22.5; axis="z"; origin=@(4.5,3.5,8) } -inflate -0.008))
    [void]$els.Add((Make-Elem "strut_e" @(11,3,7.5) @(12,7.5,8.5) $stFaces -rot @{ angle=22.5; axis="z"; origin=@(11.5,3.5,8) } -inflate -0.008))
    [void]$els.Add((Make-Elem "strut_n" @(7.5,3,4) @(8.5,7.5,5) $stFaces -rot @{ angle=22.5; axis="x"; origin=@(8,3.5,4.5) } -inflate -0.008))
    [void]$els.Add((Make-Elem "strut_s" @(7.5,3,11) @(8.5,7.5,12) $stFaces -rot @{ angle=-22.5; axis="x"; origin=@(8,3.5,11.5) } -inflate -0.008))

    # Main turret head core (9x5x8)
    [void]$els.Add((Make-Elem "head_core" @(3.5,7.5,4.5) @(12.5,12.5,12.5) `
        (BoxFaces (Make-UV 0 26 18 10) (Make-UV 0 26 18 10) (Make-UV 20 26 16 10) (Make-UV 20 26 16 10) (Make-UV 38 26 18 16) (Make-UV 38 26 18 16))))

    # Top roof armor plate (7.5x1x7)
    [void]$els.Add((Make-Elem "head_top_plate" @(4.25,12.5,5) @(11.75,13.5,12) `
        (BoxFaces (Make-UV 88 37 15 2) (Make-UV 88 37 15 2) (Make-UV 88 41 14 2) (Make-UV 88 41 14 2) (Make-UV 96 0 15 14) (Make-UV 96 0 15 14))))

    # Rear cooling pack (6x3.5x1.5)
    [void]$els.Add((Make-Elem "head_rear_pack" @(5,8.5,12.5) @(11,12,14) `
        (BoxFaces (Make-UV 58 26 12 7) (Make-UV 58 26 12 7) (Make-UV 72 26 3 7) (Make-UV 72 26 3 7) (Make-UV 58 35 12 3) (Make-UV 58 35 12 3))))

    # Sloped front brow hood (7x1.5x2) tilted forward -22.5
    [void]$els.Add((Make-Elem "brow_slope" @(4.5,11.5,3.5) @(11.5,13,5.5) `
        (BoxFaces (Make-UV 88 26 14 3) (Make-UV 88 26 14 3) (Make-UV 88 41 4 3) (Make-UV 88 41 4 3) (Make-UV 88 31 14 4) (Make-UV 88 31 14 4)) `
        -rot @{ angle=-22.5; axis="x"; origin=@(8,12.25,4.75) } -inflate -0.008))

    # Front cheek armor blocks framing the cyclops visor (2x4x1)
    $chkFaces = BoxFaces (Make-UV 45 60 4 8) (Make-UV 45 60 4 8) (Make-UV 51 60 2 8) (Make-UV 51 60 2 8) (Make-UV 45 60 4 2) (Make-UV 45 60 4 2)
    [void]$els.Add((Make-Elem "cheek_l" @(4,7.5,3.5) @(6,11.5,4.5) $chkFaces -inflate -0.006))
    [void]$els.Add((Make-Elem "cheek_r" @(10,7.5,3.5) @(12,11.5,4.5) $chkFaces -inflate -0.006))

    # Visor bezel top (4x1x1), bot (4x0.5x0.5), chin vent (4x2x1)
    [void]$els.Add((Make-Elem "visor_top" @(6,11.5,3.5) @(10,12.5,4.5) `
        (BoxFaces (Make-UV 55 60 8 2) (Make-UV 55 60 8 2) (Make-UV 55 60 2 2) (Make-UV 55 60 2 2) (Make-UV 55 60 8 2) (Make-UV 55 60 8 2)) -inflate -0.004))
    [void]$els.Add((Make-Elem "visor_bot" @(6,9.5,4) @(10,10,4.5) `
        (BoxFaces (Make-UV 55 64 8 1) (Make-UV 55 64 8 1) (Make-UV 55 64 1 1) (Make-UV 55 64 1 1) (Make-UV 55 64 8 1) (Make-UV 55 64 8 1))))
    [void]$els.Add((Make-Elem "chin_vent" @(6,7.5,3.5) @(10,9.5,4.5) `
        (BoxFaces (Make-UV 65 60 8 4) (Make-UV 65 60 8 4) (Make-UV 65 60 2 4) (Make-UV 65 60 2 4) (Make-UV 65 60 8 2) (Make-UV 65 60 8 2))))

    # Glowing cyclops targeting eye (4x1.5x0.5)
    [void]$els.Add((Make-Elem "targeting_eye" @(6,10,4) @(10,11.5,4.5) `
        (BoxFaces $eyeF $eyeF $eyeS $eyeS $eyeT $eyeT) -light $light))

    # Twin Dual-Tier Laser Barrels + Ribbed Copper Cooling Jackets
    foreach ($side in @(@("l", 4.0, 3.5), @("r", 11.0, 10.5))) {
        $s = $side[0]; $bx = $side[1]; $cx = $side[2]
        # Copper cooling jacket (2x3.5x1.5)
        [void]$els.Add((Make-Elem "collar_$s" @($cx,7.5,1.5) @(($cx+2),11,3) `
            (BoxFaces (Make-UV 26 12 4 7) (Make-UV 26 12 4 7) (Make-UV 32 12 3 7) (Make-UV 32 12 3 7) (Make-UV 114 0 4 3) (Make-UV 114 0 4 3))))
        # Upper heavy laser barrel (1x1x6.5)
        [void]$els.Add((Make-Elem "barrel_${s}_up" @($bx,9.5,-2) @(($bx+1),10.5,4.5) `
            (BoxFaces (Make-UV 29 60 2 2) (Make-UV 29 60 2 2) (Make-UV 0 60 13 2) (Make-UV 0 60 13 2) (Make-UV 0 60 2 13) (Make-UV 0 60 2 13))))
        # Wait: up/down of barrel are 1x6.5 -> 2x13! Rotate UV 90 on horizontal swatch (0,60,13,2)
        $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 0 60 13 2) 90
        $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 0 60 13 2) 90
        # Glowing upper muzzle tip (1x1x0.5)
        [void]$els.Add((Make-Elem "muzzle_${s}_up" @($bx,9.5,-2.5) @(($bx+1),10.5,-2) `
            (BoxFaces $muzF $muzF $muzS $muzS (Make-UV $(if($isOn){8}else{11}) 78 1 2) (Make-UV $(if($isOn){8}else{11}) 78 1 2)) -light $light))
        $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV $(if($isOn){8}else{11}) 78 1 2) 90
        $els[$els.Count-1].faces["down"] = FaceObj (Make-UV $(if($isOn){8}else{11}) 78 1 2) 90
        # Lower stabilizer barrel (1x1x6)
        [void]$els.Add((Make-Elem "barrel_${s}_dn" @($bx,8,-1.5) @(($bx+1),9,4.5) `
            (BoxFaces (Make-UV 29 60 2 2) (Make-UV 29 60 2 2) (Make-UV 15 60 12 2) (Make-UV 15 60 12 2) (Make-UV 15 60 12 2) (Make-UV 15 60 12 2))))
        $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 15 60 12 2) 90
        $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 15 60 12 2) 90
    }

    # Side capacitor / ammo pods (left x:1..3.5, right x:12.5..15)
    foreach ($side in @(@("l", 1.0, 1.5, 1.5), @("r", 12.5, 12.5, 13.0))) {
        $s = $side[0]; $px0 = $side[1]; $cx0 = $side[2]; $vx0 = $side[3]
        [void]$els.Add((Make-Elem "pod_${s}_core" @($px0,7.5,6.5) @(($px0+2.5),12,11.5) `
            (BoxFaces (Make-UV 12 48 5 9) (Make-UV 12 48 5 9) (Make-UV 0 48 10 9) (Make-UV 0 48 10 9) (Make-UV 12 48 5 10) (Make-UV 12 48 5 10))))
        # pod top/bot chamfered caps (2x0.5x4)
        [void]$els.Add((Make-Elem "pod_${s}_top" @($cx0,12,7) @(($cx0+2),12.5,11) `
            (BoxFaces (Make-UV 26 51 4 1) (Make-UV 26 51 4 1) (Make-UV 26 48 8 1) (Make-UV 26 48 8 1) (Make-UV 20 48 4 8) (Make-UV 20 48 4 8))))
        [void]$els.Add((Make-Elem "pod_${s}_bot" @($cx0,7,7) @(($cx0+2),7.5,11) `
            (BoxFaces (Make-UV 26 51 4 1) (Make-UV 26 51 4 1) (Make-UV 26 48 8 1) (Make-UV 26 48 8 1) (Make-UV 20 48 4 8) (Make-UV 20 48 4 8))))
        # front vent grille (1.5x3.5x0.5)
        [void]$els.Add((Make-Elem "pod_${s}_vent" @($vx0,8,6) @(($vx0+1.5),11.5,6.5) `
            (BoxFaces (Make-UV 36 48 3 7) (Make-UV 36 48 3 7) (Make-UV 41 48 1 7) (Make-UV 41 48 1 7) (Make-UV 44 48 3 1) (Make-UV 44 48 3 1))))
    }

    # Top radar sensor hood (tilted up 22.5 deg) + stub antenna
    [void]$els.Add((Make-Elem "sensor_neck" @(6.5,13.5,7) @(9.5,14,10) `
        (BoxFaces (Make-UV 98 56 6 1) (Make-UV 98 56 6 1) (Make-UV 98 56 6 1) (Make-UV 98 56 6 1) (Make-UV 98 48 6 6) (Make-UV 98 48 6 6))))
    [void]$els.Add((Make-Elem "sensor_hood" @(5.5,14,6.5) @(10.5,15.5,10.5) `
        (BoxFaces (Make-UV 76 58 10 3) (Make-UV 76 58 10 3) (Make-UV 88 58 8 3) (Make-UV 88 58 8 3) (Make-UV 76 48 10 8) (Make-UV 76 48 10 8)) `
        -rot @{ angle=22.5; axis="x"; origin=@(8,14.5,8.5) } -inflate -0.006))
    [void]$els.Add((Make-Elem "sensor_lens" @(6,14.5,6) @(10,15,6.5) `
        (BoxFaces (Make-UV 88 48 8 1) (Make-UV 88 48 8 1) (Make-UV 88 48 1 1) (Make-UV 88 48 1 1) (Make-UV 88 48 8 1) (Make-UV 88 48 8 1)) `
        -rot @{ angle=22.5; axis="x"; origin=@(8,14.5,8.5) }))
    [void]$els.Add((Make-Elem "antenna_base" @(7.5,15.5,7.5) @(8.5,16,8.5) `
        (BoxFaces (Make-UV 106 52 2 1) (Make-UV 106 52 2 1) (Make-UV 106 52 2 1) (Make-UV 106 52 2 1) (Make-UV 106 48 2 2) (Make-UV 106 48 2 2))))
    [void]$els.Add((Make-Elem "antenna_tip" @(7.75,16,7.75) @(8.25,18,8.25) `
        (BoxFaces (Make-UV 110 48 1 4) (Make-UV 110 48 1 4) (Make-UV 110 48 1 4) (Make-UV 110 48 1 4) (Make-UV 110 48 1 1) (Make-UV 110 48 1 1)) `
        -light $(if ($isOn) { 12 } else { 0 })))

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/ai_turret_atlas"
            "particle" = "tomyen:block/ai_turret_atlas"
        }
        elements = $els
        display = [ordered]@{
            gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, -0.5, 0); scale = @(0.625, 0.625, 0.625) }
            ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
            thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
            firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
            firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        }
    }
}

$mOff = Build-TurretModel $false
$mOn  = Build-TurretModel $true

Audit-Model $mOff "ai_turret_off"
Audit-Model $mOn  "ai_turret_on"

$mOff | ConvertTo-Json -Depth 12 | Set-Content -Path $OutOff -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content -Path $OutOn  -Encoding UTF8
Write-Host "Wrote: $OutOff" -ForegroundColor Green
Write-Host "Wrote: $OutOn"  -ForegroundColor Green
