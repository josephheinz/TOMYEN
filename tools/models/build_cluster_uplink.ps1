# ==============================================================================
# Build Exascale Optical Fabric Switch (cluster_uplink_off.json / cluster_uplink_on.json)
# Strict 2.000 px/voxel on 128x128 Mojang Jappa atlas (0 mixels, 0 violations)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$RepoRoot  = "C:\Users\unima\github\TOMYEN"
$AtlasPath = "$RepoRoot\src\main\resources\assets\tomyen\textures\block\cluster_uplink_atlas.png"
$OutOff    = "$RepoRoot\src\main\resources\assets\tomyen\models\block\cluster_uplink_off.json"
$OutOn     = "$RepoRoot\src\main\resources\assets\tomyen\models\block\cluster_uplink_on.json"

$bmp = New-Atlas 128 128

# Custom optical focal dish grid (16x16 px = 8x8 voxels)
function Paint-DishGrid($b, [int]$rx, [int]$ry, [bool]$on) {
    $bg  = HexColor $(if ($on) { "#173342" } else { "#242a33" })
    $bg2 = HexColor $(if ($on) { "#20495e" } else { "#2e3540" })
    $rim = HexColor $(if ($on) { "#2f3a47" } else { "#363e4a" })
    $cM  = HexColor $(if ($on) { "#29c4c9" } else { "#3e4b59" })
    $cH  = HexColor $(if ($on) { "#a6fff6" } else { "#526273" })
    $cx = 7.5; $cy = 7.5
    for ($j = 0; $j -lt 16; $j++) {
        for ($i = 0; $i -lt 16; $i++) {
            $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
            $ringOuter = [Math]::Abs($d - 6.6) -lt 0.48
            $ringInner = [Math]::Abs($d - 4.1) -lt 0.46
            $cross = (($i -eq 7 -or $i -eq 8) -and ($d -le 6.8)) -or (($j -eq 7 -or $j -eq 8) -and ($d -le 6.8))
            $gridSub = (($i -eq 4 -or $i -eq 11) -and ($d -le 6.4)) -or (($j -eq 4 -or $j -eq 11) -and ($d -le 6.4))
            if ($ringOuter) {
                Set-Px $b ($rx + $i) ($ry + $j) $cM
            } elseif ($ringInner -or $cross) {
                Set-Px $b ($rx + $i) ($ry + $j) $(if ($on) { $cH } else { $cM })
            } elseif ($gridSub) {
                Set-Px $b ($rx + $i) ($ry + $j) $cM
            } elseif ($d -le 6.8) {
                Set-Px $b ($rx + $i) ($ry + $j) $(if ((($i + $j) % 2) -eq 0) { $bg2 } else { $bg })
            } else {
                Set-Px $b ($rx + $i) ($ry + $j) $rim
            }
        }
    }
}

# Custom glowing fiber-optic bar (16x2 px = 8x1 voxels -> actually 16x1 = 8x0.5)
function Paint-FiberBar($b, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$palType, [bool]$on) {
    if (-not $on) {
        Paint-JappaPlate $b $rx $ry $rw $rh @("#181c24","#212730","#2c3440","#394352","#495566") -seed 70 -softBevel $false
        return
    }
    if ($palType -eq "purple") {
        $d = "#6b1fa8"; $m = "#b845ff"; $h = "#f0abff"
    } else {
        $d = "#127585"; $m = "#33d6d6"; $h = "#bffffa"
    }
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $c = if ($i -eq 0 -or $i -eq ($rw - 1)) { $d } elseif ($i -ge 3 -and $i -le ($rw - 4)) { $h } else { $m }
            Set-Px $b ($rx + $i) ($ry + $j) (HexColor $c)
        }
    }
}

# Row 0 (y=0..30): Server base chassis + footplate + top deck + corner pillars
# base_core side: 14x6.5 -> 28x13
Paint-JappaPlate $bmp 0 0 28 13 $script:PAL_IRON_DARK -seed 11 -rivets $true -panelSeam $true -aoBottom $true
# base footplate/top deck: 13x13 -> 26x26
Paint-JappaPlate $bmp 30 0 26 26 $script:PAL_IRON_DARK -seed 12 -rivets $true -panelSeam $false
# base foot/top edge: 13x0.5 -> 26x1
Paint-JappaPlate $bmp 0 15 26 1 $script:PAL_IRON_FRAME -seed 13 -softBevel $false
# corner pillar: side 2.5x7.5 -> 5x15, top 2.5x2.5 -> 5x5
Paint-JappaPlate $bmp 58 0 5 15 $script:PAL_IRON_FRAME -seed 14 -rivets $true -aoBottom $true
Paint-JappaPlate $bmp 65 0 5 5 $script:PAL_STEEL_BRIGHT -seed 15
# rear vented exhaust backplate: 10x5.5 -> 20x11
Paint-Vents $bmp 72 0 20 11 $script:PAL_IRON_DARK $true
# rear backplate trim: 10x0.5 -> 20x1, 0.5x5.5 -> 1x11
Paint-JappaPlate $bmp 72 13 20 1 $script:PAL_IRON_FRAME -seed 16 -softBevel $false
Paint-JappaPlate $bmp 94 0 1 11 $script:PAL_IRON_FRAME -seed 17 -softBevel $false

# Copper heatsink fins: front/side 10x0.5 -> 20x1, end 0.5x0.5 -> 1x1, top 10x0.5 -> 20x1
Paint-JappaPlate $bmp 98 0 20 1 $script:PAL_COPPER -seed 21 -softBevel $false
Paint-JappaPlate $bmp 98 3 20 1 $script:PAL_COPPER -seed 22 -softBevel $false
Set-Px $bmp 120 0 (HexColor "#b36044")
# Dark recessed radiator backing behind fins: 10x5 -> 20x10
Paint-Vents $bmp 98 6 20 10 $script:PAL_IRON_DARK $true

# Row 1 (y=28..54): Front bezel frame + dark LED bay + pedestal + copper cables
# front dark LED bay: 8x4.5 -> 16x9
Paint-Screen $bmp 0 28 16 9 "#12151c" "#1b2029" "#252c38" "#232a36" "#2e3645" $false
# bezel top/bot: 10x0.5 -> 20x1 (front/top), 0.5x0.5 -> 1x1
Paint-JappaPlate $bmp 18 28 20 1 $script:PAL_STEEL_BRIGHT -seed 31 -softBevel $false
Paint-JappaPlate $bmp 18 31 20 1 $script:PAL_IRON_FRAME -seed 32 -softBevel $false
# bezel side L/R: 1x4.5 -> 2x9, 0.5x4.5 -> 1x9, 1x0.5 -> 2x1
Paint-JappaPlate $bmp 40 28 2 9 $script:PAL_STEEL_BRIGHT -seed 33 -softBevel $false
Paint-JappaPlate $bmp 44 28 1 9 $script:PAL_IRON_FRAME -seed 34 -softBevel $false
Paint-JappaPlate $bmp 47 28 2 1 $script:PAL_STEEL_BRIGHT -seed 35 -softBevel $false

# Gimbal pedestal:
# ped_base: top 7x7 -> 14x14, side 7x1 -> 14x2
Paint-JappaPlate $bmp 52 28 14 14 $script:PAL_IRON_FRAME -seed 41 -rivets $true
Paint-JappaPlate $bmp 52 44 14 2 $script:PAL_IRON_FRAME -seed 42 -softBevel $false
# ped_neck: top 5x5 -> 10x10, side 5x2 -> 10x4
Paint-JappaPlate $bmp 68 28 10 10 $script:PAL_IRON_DARK -seed 43
Paint-JappaPlate $bmp 68 40 10 4 $script:PAL_IRON_DARK -seed 44 -rivets $true
# ped_hinge: top 4x3 -> 8x6, front/back 4x1.5 -> 8x3, side 3x1.5 -> 6x3
Paint-JappaPlate $bmp 80 28 8 6 $script:PAL_IRON_FRAME -seed 45
Paint-JappaPlate $bmp 80 36 8 3 $script:PAL_IRON_FRAME -seed 46
Paint-JappaPlate $bmp 90 36 6 3 $script:PAL_STEEL_BRIGHT -seed 47
# copper conduit cables: side 1x2.5 -> 2x5, end 1x1 -> 2x2, collar 1x0.5 -> 2x1
Paint-JappaPlate $bmp 98 28 2 5 $script:PAL_COPPER -seed 48 -softBevel $false
Paint-JappaPlate $bmp 102 28 2 2 $script:PAL_COPPER -seed 49 -softBevel $false
Paint-JappaPlate $bmp 106 28 2 1 $script:PAL_BRASS -seed 50 -softBevel $false

# Row 2 (y=50..80): Tilted dish parts + rim walls + copper feed-horn
# dish_back: top/bot 10x10 -> 20x20, side 10x1 -> 20x2
Paint-JappaPlate $bmp 0 50 20 20 $script:PAL_IRON_DARK -seed 51 -rivets $true -panelSeam $true
Paint-JappaPlate $bmp 0 72 20 2 $script:PAL_IRON_FRAME -seed 52 -softBevel $false
# dish rim straight walls: 8x1.5 -> 16x3, side 1x1.5 -> 2x3, top 8x1 -> 16x2
Paint-JappaPlate $bmp 22 50 16 3 $script:PAL_STEEL_BRIGHT -seed 53 -rivets $true
Paint-JappaPlate $bmp 22 55 16 2 $script:PAL_STEEL_BRIGHT -seed 54 -softBevel $true
Paint-JappaPlate $bmp 40 50 2 3 $script:PAL_IRON_FRAME -seed 55 -softBevel $false
# dish corner blocks (octagonal chamfer!): 1.5x1.5 -> 3x3
Paint-JappaPlate $bmp 44 50 3 3 $script:PAL_STEEL_BRIGHT -seed 56 -softBevel $false
# copper feed horn: side 3x1.5 -> 6x3, top 3x3 -> 6x6
Paint-JappaPlate $bmp 50 50 6 3 $script:PAL_COPPER -seed 57 -softBevel $true
Paint-JappaPlate $bmp 58 50 6 6 $script:PAL_COPPER -seed 58 -rivets $false

# Optical dish focal grid (16x16 px = 8x8 voxels) — ON at (68,50), OFF at (86,50)
Paint-DishGrid $bmp 68 50 $true
Paint-DishGrid $bmp 86 50 $false
# Grid rim thickness: 8x0.5 -> 16x1
Paint-JappaPlate $bmp 68 68 16 1 $script:PAL_CYAN_GLOW -seed 61 -softBevel $false
Paint-JappaPlate $bmp 86 68 16 1 $script:PAL_IRON_FRAME -seed 62 -softBevel $false

# Row 3 (y=76..96): Fiber-optic LED bars + Glowing purple optical laser spire!
# Fiber bars (8x0.5 -> 16x1)
Paint-FiberBar $bmp 0 76 16 1 "purple" $true
Paint-FiberBar $bmp 0 78 16 1 "cyan"   $true
Paint-FiberBar $bmp 0 80 16 1 "purple" $false
Paint-FiberBar $bmp 0 82 16 1 "cyan"   $false
# Fiber bar side end (0.5x0.5 -> 1x1)
Set-Px $bmp 18 76 (HexColor "#d455ff")
Set-Px $bmp 20 76 (HexColor "#33d6d6")
Set-Px $bmp 22 76 (HexColor "#2c3440")

# Optical laser spire (ON magenta-white crystal, OFF dark amethyst glass)
$PAL_OFF_SPIRE = @("#221b2e", "#322742", "#47375c", "#5e4b78", "#786296")
# spire_1: 2x1.5 -> 4x3, top 2x2 -> 4x4
Paint-GlowCore $bmp 26 76 4 3 @("#992be0","#c44dff","#e380ff","#f5bfff","#ffe8ff")
Paint-JappaPlate $bmp 32 76 4 3 $PAL_OFF_SPIRE -seed 71 -softBevel $false
Paint-JappaPlate $bmp 26 81 4 4 @("#c44dff","#e380ff","#f5bfff","#ffe8ff","#ffffff") -seed 72 -softBevel $false
Paint-JappaPlate $bmp 32 81 4 4 $PAL_OFF_SPIRE -seed 73 -softBevel $false
# spire_2: 1.5x1.5 -> 3x3
Paint-GlowCore $bmp 38 76 3 3 @("#b845ff","#db75ff","#f0adff","#ffd9ff","#ffffff")
Paint-JappaPlate $bmp 43 76 3 3 $PAL_OFF_SPIRE -seed 74 -softBevel $false
# spire_3: 1x1.5 -> 2x3
Paint-GlowCore $bmp 48 76 2 3 @("#d455ff","#ec8aff","#f7baff","#ffe6ff","#ffffff")
Paint-JappaPlate $bmp 52 76 2 3 $PAL_OFF_SPIRE -seed 75 -softBevel $false
# spire_tip: 0.5x1 -> 1x2, top 0.5x0.5 -> 1x1
Set-Px $bmp 56 76 (HexColor "#ffffff"); Set-Px $bmp 56 77 (HexColor "#f5a6ff")
Set-Px $bmp 58 76 (HexColor "#5e4b78"); Set-Px $bmp 58 77 (HexColor "#3e3052")

$bmp.Save($AtlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $AtlasPath" -ForegroundColor Cyan

function BoxFaces($n,$s,$e,$w,$u,$d) {
    return [ordered]@{
        north = FaceObj $n; south = FaceObj $s; east = FaceObj $e;
        west = FaceObj $w; up = FaceObj $u; down = FaceObj $d
    }
}

function Build-UplinkModel([bool]$isOn) {
    $lBar  = if ($isOn) { 14 } else { 0 }
    $lGrid = if ($isOn) { 12 } else { 0 }
    $lSpi  = if ($isOn) { 15 } else { 0 }

    $bPur  = if ($isOn) { Make-UV 0 76 16 1 } else { Make-UV 0 80 16 1 }
    $bCya  = if ($isOn) { Make-UV 0 78 16 1 } else { Make-UV 0 82 16 1 }
    $bPurE = if ($isOn) { Make-UV 18 76 1 1 } else { Make-UV 22 76 1 1 }
    $bCyaE = if ($isOn) { Make-UV 20 76 1 1 } else { Make-UV 22 76 1 1 }

    $gridU = if ($isOn) { Make-UV 68 50 16 16 } else { Make-UV 86 50 16 16 }
    $gridS = if ($isOn) { Make-UV 68 68 16 1 } else { Make-UV 86 68 16 1 }

    $s1S = if ($isOn) { Make-UV 26 76 4 3 } else { Make-UV 32 76 4 3 }
    $s1T = if ($isOn) { Make-UV 26 81 4 4 } else { Make-UV 32 81 4 4 }
    $s2S = if ($isOn) { Make-UV 38 76 3 3 } else { Make-UV 43 76 3 3 }
    $s3S = if ($isOn) { Make-UV 48 76 2 3 } else { Make-UV 52 76 2 3 }
    $stS = if ($isOn) { Make-UV 56 76 1 2 } else { Make-UV 58 76 1 2 }
    $stT = if ($isOn) { Make-UV 56 76 1 1 } else { Make-UV 58 76 1 1 }

    $els = New-Object System.Collections.ArrayList

    # Base server switch housing (14x6.5x14)
    [void]$els.Add((Make-Elem "base_core" @(1,0.5,1) @(15,7,15) `
        (BoxFaces (Make-UV 0 0 28 13) (Make-UV 0 0 28 13) (Make-UV 0 0 28 13) (Make-UV 0 0 28 13) (Make-UV 30 0 26 26) (Make-UV 30 0 26 26))))
    # Adjust up/down UV for base_core? 14x14 -> 28x28! Let's ensure exact match by using base_core = [1.5, 0.5, 1.5]..[14.5, 7, 14.5] (13x6.5x13)!
    $els[$els.Count-1].from = @(1.5, 0.5, 1.5)
    $els[$els.Count-1].to   = @(14.5, 7.0, 14.5)
    $els[$els.Count-1].faces["north"] = FaceObj (Make-UV 0 0 26 13)
    $els[$els.Count-1].faces["south"] = FaceObj (Make-UV 0 0 26 13)
    $els[$els.Count-1].faces["east"]  = FaceObj (Make-UV 0 0 26 13)
    $els[$els.Count-1].faces["west"]  = FaceObj (Make-UV 0 0 26 13)

    # Bottom footplate (13x0.5x13) & Top deck (13x0.5x13)
    [void]$els.Add((Make-Elem "base_foot" @(1.5,0,1.5) @(14.5,0.5,14.5) `
        (BoxFaces (Make-UV 0 15 26 1) (Make-UV 0 15 26 1) (Make-UV 0 15 26 1) (Make-UV 0 15 26 1) (Make-UV 30 0 26 26) (Make-UV 30 0 26 26))))
    [void]$els.Add((Make-Elem "base_deck" @(1.5,7,1.5) @(14.5,7.5,14.5) `
        (BoxFaces (Make-UV 0 15 26 1) (Make-UV 0 15 26 1) (Make-UV 0 15 26 1) (Make-UV 0 15 26 1) (Make-UV 30 0 26 26) (Make-UV 30 0 26 26))))

    # 4 Chunky Corner Anchor Pillars (2.5x7.5x2.5)
    $pilF = BoxFaces (Make-UV 58 0 5 15) (Make-UV 58 0 5 15) (Make-UV 58 0 5 15) (Make-UV 58 0 5 15) (Make-UV 65 0 5 5) (Make-UV 65 0 5 5)
    foreach ($cp in @(
        @("pillar_nw", 0.5, 0.5), @("pillar_ne", 13.0, 0.5),
        @("pillar_sw", 0.5, 13.0), @("pillar_se", 13.0, 13.0)
    )) {
        [void]$els.Add((Make-Elem $cp[0] @($cp[1],0,$cp[2]) @(($cp[1]+2.5),7.5,($cp[2]+2.5)) $pilF -inflate -0.006))
    }

    # Front (North -Z) 3D Recessed Steel Bezel Frame + Glowing Fiber-Optic Status Bars
    # Dark recessed bay (8x4.5x0.5)
    [void]$els.Add((Make-Elem "front_bay" @(4,1.5,1) @(12,6,1.5) `
        (BoxFaces (Make-UV 0 28 16 9) (Make-UV 0 28 16 9) (Make-UV 0 28 1 9) (Make-UV 0 28 1 9) (Make-UV 0 28 16 1) (Make-UV 0 28 16 1))))
    # Bezel top & bot (10x0.5x1)
    [void]$els.Add((Make-Elem "bezel_top" @(3,6,0.5) @(13,6.5,1.5) `
        (BoxFaces (Make-UV 18 28 20 1) (Make-UV 18 28 20 1) (Make-UV 18 28 2 1) (Make-UV 18 28 2 1) (Make-UV 18 31 20 2) (Make-UV 18 31 20 2))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 18 28 20 1) # wait depth=1 -> 2px! Let's make bezel_top z: 0.5..1.0 (0.5 deep = 1px!)
    $els[$els.Count-1].to = @(13, 6.5, 1.0)
    $els[$els.Count-1].faces["east"] = FaceObj (Make-UV 18 28 1 1)
    $els[$els.Count-1].faces["west"] = FaceObj (Make-UV 18 28 1 1)
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 18 28 20 1)

    [void]$els.Add((Make-Elem "bezel_bot" @(3,1,0.5) @(13,1.5,1.0) `
        (BoxFaces (Make-UV 18 28 20 1) (Make-UV 18 28 20 1) (Make-UV 18 28 1 1) (Make-UV 18 28 1 1) (Make-UV 18 28 20 1) (Make-UV 18 28 20 1))))
    # Bezel left & right (1x4.5x0.5)
    [void]$els.Add((Make-Elem "bezel_l" @(3,1.5,0.5) @(4,6,1.0) `
        (BoxFaces (Make-UV 40 28 2 9) (Make-UV 40 28 2 9) (Make-UV 44 28 1 9) (Make-UV 44 28 1 9) (Make-UV 47 28 2 1) (Make-UV 47 28 2 1))))
    [void]$els.Add((Make-Elem "bezel_r" @(12,1.5,0.5) @(13,6,1.0) `
        (BoxFaces (Make-UV 40 28 2 9) (Make-UV 40 28 2 9) (Make-UV 44 28 1 9) (Make-UV 44 28 1 9) (Make-UV 47 28 2 1) (Make-UV 47 28 2 1))))

    # 3 Glowing horizontal fiber-optic bars (8x0.5x0.5) recessed right inside front bezel!
    [void]$els.Add((Make-Elem "led_top" @(4,5,0.5) @(12,5.5,1.0) (BoxFaces $bPur $bPur $bPurE $bPurE $bPur $bPur) -light $lBar))
    [void]$els.Add((Make-Elem "led_mid" @(4,3.5,0.5) @(12,4,1.0) (BoxFaces $bCya $bCya $bCyaE $bCyaE $bCya $bCya) -light $lBar))
    [void]$els.Add((Make-Elem "led_bot" @(4,2,0.5) @(12,2.5,1.0) (BoxFaces $bPur $bPur $bPurE $bPurE $bPur $bPur) -light $lBar))

    # Rear vented exhaust backplate (10x5.5x0.5)
    [void]$els.Add((Make-Elem "rear_vent" @(3,1,14.5) @(13,6.5,15.0) `
        (BoxFaces (Make-UV 72 0 20 11) (Make-UV 72 0 20 11) (Make-UV 94 0 1 11) (Make-UV 94 0 1 11) (Make-UV 72 13 20 1) (Make-UV 72 13 20 1))))

    # Ribbed Copper Heatsink Cooling Fins (5 horizontal fins on BOTH West & East sides!)
    [void]$els.Add((Make-Elem "rad_back_w" @(1.0,1.25,3) @(1.5,6.25,13) `
        (BoxFaces (Make-UV 98 6 1 10) (Make-UV 98 6 1 10) (Make-UV 98 6 20 10) (Make-UV 98 6 20 10) (Make-UV 98 6 1 20) (Make-UV 98 6 1 20))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 98 6 20 1) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 98 6 20 1) 90
    [void]$els.Add((Make-Elem "rad_back_e" @(14.5,1.25,3) @(15.0,6.25,13) `
        (BoxFaces (Make-UV 98 6 1 10) (Make-UV 98 6 1 10) (Make-UV 98 6 20 10) (Make-UV 98 6 20 10) (Make-UV 98 6 20 1) (Make-UV 98 6 20 1))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 98 6 20 1) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 98 6 20 1) 90

    $idx = 0
    foreach ($fy in @(1.5, 2.5, 3.5, 4.5, 5.5)) {
        $idx++
        $finF = BoxFaces (Make-UV 120 0 1 1) (Make-UV 120 0 1 1) (Make-UV 98 0 20 1) (Make-UV 98 0 20 1) (Make-UV 98 3 20 1) (Make-UV 98 3 20 1)
        $finF["up"]   = FaceObj (Make-UV 98 3 20 1) 90
        $finF["down"] = FaceObj (Make-UV 98 3 20 1) 90
        [void]$els.Add((Make-Elem "fin_w_$idx" @(0.5,$fy,3) @(1.0,($fy+0.5),13) $finF))
        [void]$els.Add((Make-Elem "fin_e_$idx" @(15.0,$fy,3) @(15.5,($fy+0.5),13) $finF))
    }

    # Stepped Gimbal Pedestal Neck (y: 7.5..12)
    [void]$els.Add((Make-Elem "ped_base" @(4.5,7.5,4.5) @(11.5,8.5,11.5) `
        (BoxFaces (Make-UV 52 44 14 2) (Make-UV 52 44 14 2) (Make-UV 52 44 14 2) (Make-UV 52 44 14 2) (Make-UV 52 28 14 14) (Make-UV 52 28 14 14))))
    [void]$els.Add((Make-Elem "ped_neck" @(5.5,8.5,5.5) @(10.5,10.5,10.5) `
        (BoxFaces (Make-UV 68 40 10 4) (Make-UV 68 40 10 4) (Make-UV 68 40 10 4) (Make-UV 68 40 10 4) (Make-UV 68 28 10 10) (Make-UV 68 28 10 10))))
    [void]$els.Add((Make-Elem "ped_hinge" @(6,10.5,6.5) @(10,12,9.5) `
        (BoxFaces (Make-UV 80 36 8 3) (Make-UV 80 36 8 3) (Make-UV 90 36 6 3) (Make-UV 90 36 6 3) (Make-UV 80 28 8 6) (Make-UV 80 28 8 6))))

    # Angled copper conduit elbows bracing gimbal from deck
    $cabF = BoxFaces (Make-UV 98 28 2 5) (Make-UV 98 28 2 5) (Make-UV 98 28 2 5) (Make-UV 98 28 2 5) (Make-UV 102 28 2 2) (Make-UV 102 28 2 2)
    [void]$els.Add((Make-Elem "cable_base_w" @(3.5,7.5,7.5) @(4.5,8,8.5) (BoxFaces (Make-UV 106 28 2 1) (Make-UV 106 28 2 1) (Make-UV 106 28 2 1) (Make-UV 106 28 2 1) (Make-UV 102 28 2 2) (Make-UV 102 28 2 2))))
    [void]$els.Add((Make-Elem "cable_base_e" @(11.5,7.5,7.5) @(12.5,8,8.5) (BoxFaces (Make-UV 106 28 2 1) (Make-UV 106 28 2 1) (Make-UV 106 28 2 1) (Make-UV 106 28 2 1) (Make-UV 102 28 2 2) (Make-UV 102 28 2 2))))
    [void]$els.Add((Make-Elem "cable_w" @(3.5,7.5,7.5) @(4.5,10,8.5) $cabF -rot @{ angle=-22.5; axis="z"; origin=@(4,8,8) } -inflate -0.008))
    [void]$els.Add((Make-Elem "cable_e" @(11.5,7.5,7.5) @(12.5,10,8.5) $cabF -rot @{ angle=22.5; axis="z"; origin=@(12,8,8) } -inflate -0.008))

    # --- Tilted Optical Transceiver Dish (angle -22.5 on X tilts face forward -Z toward viewer!) ---
    $rDish = @{ angle=-22.5; axis="x"; origin=@(8,12,8) }

    [void]$els.Add((Make-Elem "dish_back" @(3,11.5,3) @(13,12.5,13) `
        (BoxFaces (Make-UV 0 72 20 2) (Make-UV 0 72 20 2) (Make-UV 0 72 20 2) (Make-UV 0 72 20 2) (Make-UV 0 50 20 20) (Make-UV 0 50 20 20)) -rot $rDish -inflate -0.006))

    # Glowing cyan circular optical focal grid (8x0.5x8)
    [void]$els.Add((Make-Elem "dish_grid" @(4,12.5,4) @(12,13,12) `
        (BoxFaces $gridS $gridS $gridS $gridS $gridU $gridU) -rot $rDish -light $lGrid))

    # Raised steel dish rim walls (octagonal chamfered silhouette!)
    [void]$els.Add((Make-Elem "rim_n" @(4,12.5,2.5) @(12,14,3.5) (BoxFaces (Make-UV 22 50 16 3) (Make-UV 22 50 16 3) (Make-UV 40 50 2 3) (Make-UV 40 50 2 3) (Make-UV 22 55 16 2) (Make-UV 22 55 16 2)) -rot $rDish -inflate -0.004))
    [void]$els.Add((Make-Elem "rim_s" @(4,12.5,12.5) @(12,14,13.5) (BoxFaces (Make-UV 22 50 16 3) (Make-UV 22 50 16 3) (Make-UV 40 50 2 3) (Make-UV 40 50 2 3) (Make-UV 22 55 16 2) (Make-UV 22 55 16 2)) -rot $rDish -inflate -0.004))
    [void]$els.Add((Make-Elem "rim_w" @(2.5,12.5,4) @(3.5,14,12) (BoxFaces (Make-UV 40 50 2 3) (Make-UV 40 50 2 3) (Make-UV 22 50 16 3) (Make-UV 22 50 16 3) (Make-UV 22 55 16 2) (Make-UV 22 55 16 2)) -rot $rDish -inflate -0.004))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 22 55 16 2) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 22 55 16 2) 90
    [void]$els.Add((Make-Elem "rim_e" @(12.5,12.5,4) @(13.5,14,12) (BoxFaces (Make-UV 40 50 2 3) (Make-UV 40 50 2 3) (Make-UV 22 50 16 3) (Make-UV 22 50 16 3) (Make-UV 22 55 16 2) (Make-UV 22 55 16 2)) -rot $rDish -inflate -0.004))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 22 55 16 2) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 22 55 16 2) 90

    # 4 Corner chamfer rim blocks (1.5x1.5x1.5)
    $rcF = BoxFaces (Make-UV 44 50 3 3) (Make-UV 44 50 3 3) (Make-UV 44 50 3 3) (Make-UV 44 50 3 3) (Make-UV 44 50 3 3) (Make-UV 44 50 3 3)
    foreach ($rc in @(
        @("rim_nw", 3.0, 3.0), @("rim_ne", 11.5, 3.0),
        @("rim_sw", 3.0, 11.5), @("rim_se", 11.5, 11.5)
    )) {
        [void]$els.Add((Make-Elem $rc[0] @($rc[1],12.5,$rc[2]) @(($rc[1]+1.5),14,($rc[2]+1.5)) $rcF -rot $rDish -inflate -0.006))
    }

    # Copper feed-horn collar (3x1.5x3) + Stepped glowing magenta-purple optical laser spire!
    [void]$els.Add((Make-Elem "feed_horn" @(6.5,13,6.5) @(9.5,14.5,9.5) `
        (BoxFaces (Make-UV 50 50 6 3) (Make-UV 50 50 6 3) (Make-UV 50 50 6 3) (Make-UV 50 50 6 3) (Make-UV 58 50 6 6) (Make-UV 58 50 6 6)) -rot $rDish))
    [void]$els.Add((Make-Elem "spire_1" @(7,14.5,7) @(9,16,9) (BoxFaces $s1S $s1S $s1S $s1S $s1T $s1T) -rot $rDish -light $lSpi))
    [void]$els.Add((Make-Elem "spire_2" @(7.25,16,7.25) @(8.75,17.5,8.75) (BoxFaces $s2S $s2S $s2S $s2S $s2S $s2S) -rot $rDish -light $lSpi))
    [void]$els.Add((Make-Elem "spire_3" @(7.5,17.5,7.5) @(8.5,19,8.5) (BoxFaces $s3S $s3S $s3S $s3S $s1T $s1T) -rot $rDish -light $lSpi))
    # wait spire_3 up/down is 1x1 -> 2x2 px! Use $s3T = 2x2 inside spire_1 top!
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV $(if($isOn){26}else{32}) 81 2 2)
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV $(if($isOn){26}else{32}) 81 2 2)
    [void]$els.Add((Make-Elem "spire_tip" @(7.75,19,7.75) @(8.25,20,8.25) (BoxFaces $stS $stS $stS $stS $stT $stT) -rot $rDish -light $lSpi))

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/cluster_uplink_atlas"
            "particle" = "tomyen:block/cluster_uplink_atlas"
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

$mOff = Build-UplinkModel $false
$mOn  = Build-UplinkModel $true

Audit-Model $mOff "cluster_uplink_off"
Audit-Model $mOn  "cluster_uplink_on"

$mOff | ConvertTo-Json -Depth 12 | Set-Content -Path $OutOff -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content -Path $OutOn  -Encoding UTF8
Write-Host "Wrote: $OutOff" -ForegroundColor Green
Write-Host "Wrote: $OutOn"  -ForegroundColor Green
