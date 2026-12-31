# ==============================================================================
# Build Script: cryo_tower (cryo_tower_off.json & cryo_tower_on.json)
# Strict 2.000 px/voxel (128x128 atlas) - 0 mixels, 0 stretched UVs, 0 bleed
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir = "C:\Users\unima\github\TOMYEN"
$texOut  = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\block\cryo_tower_atlas.png"
$modDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\models\block"

# Palettes (authentic Mojang Jappa industrial cryo family)
$PAL_GUNMETAL  = @("#262b34", "#38404d", "#4c5666", "#647082", "#818fa3")
$PAL_STEEL     = @("#454e5c", "#5d6878", "#788596", "#96a4b5", "#b8c5d6")
$PAL_FROST     = @("#607387", "#7e95ad", "#a1b8cc", "#c7dae8", "#e8f4fc")
$PAL_COPPER    = @("#5c2d1f", "#85432e", "#b05e42", "#d4805a", "#edaa82")
$PAL_BRASS     = @("#573e15", "#825f23", "#ad8433", "#d4ab4e", "#f0d278")
$PAL_DARKFAN   = @("#181c24", "#242a35", "#333b4a", "#455063", "#5c687d")
$PAL_CYAN_ON   = @("#0f4f63", "#1b8199", "#30bdd4", "#76ecf5", "#d9ffff")
$PAL_GLASS_OFF = @("#1b2833", "#283b4a", "#385163", "#4e6d82", "#6e8fa3")

function Add-FrostTrim($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 11) {
    $f1 = HexColor "#6d8094"
    $f2 = HexColor "#8ca3b8"
    for ($i = 1; $i -lt ($rw - 1); $i++) {
        $h = SmoothHash ([int]($i / 2)) 0 $seed
        if ($h -gt 0.68) {
            Set-Px $bmp ($rx + $i) $ry $(if ($h -gt 0.78) { $f2 } else { $f1 })
        }
    }
}

function Paint-CautionBand($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $dk0 = HexColor "#22262e"
    $dk1 = HexColor "#313742"
    $yl0 = HexColor "#99701e"
    $yl1 = HexColor "#c9982c"
    $yl2 = HexColor "#e3b952"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $stripe = ([int]($i + $j)) % 4
            $isY = ($stripe -eq 0 -or $stripe -eq 1)
            $n = SmoothHash $i $j 71
            if ($isY) {
                $c = if ($j -eq 0 -and $n -gt 0.35) { $yl2 } elseif ($j -eq ($rh - 1) -or $n -lt 0.3) { $yl0 } else { $yl1 }
            } else {
                $c = if ($n -gt 0.55) { $dk1 } else { $dk0 }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

function Paint-SightGlass($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$active) {
    $pal = if ($active) { $PAL_CYAN_ON } else { $PAL_GLASS_OFF }
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $frameDark = HexColor "#1b222c"
    $glint = if ($active) { HexColor "#e8ffff" } else { HexColor "#8aaec2" }
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ($j -eq 0 -or $j -eq ($rh - 1)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $frameDark
                continue
            }
            $cx = [Math]::Abs($i - ($rw - 1) * 0.5) / [Math]::Max(1.0, ($rw - 1) * 0.5)
            $vy = $j / [double][Math]::Max(1, $rh - 1)
            $val = (1.0 - $cx * 0.65) * 3.4 + (1.0 - $vy * 0.25) * 0.8 + ((SmoothHash $i $j 42) - 0.5) * 0.55
            if ($active -and $j -eq 2) { $val += 1.25 }
            if (-not $active -and $j -le 2) { $val -= 0.7 }
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
    if ($rw -ge 3 -and $rh -ge 6) {
        Set-Px $bmp ($rx + 1) ($ry + 2) $glint
        Set-Px $bmp ($rx + 1) ($ry + 3) $glint
        if ($rh -ge 9) { Set-Px $bmp ($rx + 1) ($ry + 7) $glint }
    }
}

function Paint-CopperCoil($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 23) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $PAL_COPPER -seed $seed -softBevel $true -aoBottom $true
    $frost1 = HexColor "#b8d4e6"
    $frost2 = HexColor "#e1f2fa"
    for ($i = 0; $i -lt $rw; $i++) {
        $n = Hash2D $i 1 ($seed + 5)
        if ($n -gt 0.58) {
            Set-Px $bmp ($rx + $i) $ry $frost2
            if ($rh -ge 3 -and $n -gt 0.78) { Set-Px $bmp ($rx + $i) ($ry + 1) $frost1 }
        }
    }
}

# ==============================================================================
# Clean Zero-Bleed 128x128 Atlas Layout (every strip >= max element face size!)
# ==============================================================================
$atlas = New-Atlas 128 128

# Large top/bottom plates (Y=0..29)
Paint-JappaPlate $atlas  0  0 28 28 $PAL_FROST    -seed 10 -rivets $true -panelSeam $true   # 14x14 plinth top/bot
Paint-JappaPlate $atlas 30  0 26 26 $PAL_GUNMETAL -seed 15 -rivets $true -panelSeam $true   # 13x13 caution/cap top
Paint-JappaPlate $atlas 58  0 22 22 $PAL_STEEL    -seed 17 -rivets $true -aoBottom $true    # 11x11 skirt/floor top
Paint-JappaPlate $atlas 82  0 22 22 $PAL_DARKFAN  -seed 19 -rivets $false                   # 11x11 dark exhaust floor
Paint-JappaPlate $atlas 106 0 22 22 $PAL_COPPER   -seed 33 -softBevel $true                 # 11x11 copper coil top
Add-FrostTrim    $atlas 106 0 22 22 34

# Full-width horizontal side strips (Y=30..69) — wide enough for ANY octagon slab!
Paint-JappaPlate $atlas  0 30 30  5 $PAL_GUNMETAL -seed 12 -rivets $true -aoBottom $true    # Plinth side (30x5 px)
Add-FrostTrim    $atlas  0 30 30  5 13
Paint-CautionBand $atlas 0 36 28  3                                                         # Caution band (28x3 px)
Paint-CopperCoil $atlas  0 40 24  2 31                                                      # Copper coil side (24x2 px)
Paint-JappaPlate $atlas  0 43 22  3 $PAL_STEEL    -seed 53 -rivets $true -aoTop $true       # Waist skirt side (22x3 px)
Paint-JappaPlate $atlas  0 47 20  3 $PAL_FROST    -seed 48 -softBevel $true                 # Waist base lip (20x3 px)
Paint-JappaPlate $atlas  0 51 18  8 $PAL_GUNMETAL -seed 46 -rivets $true -aoTop $true -aoBottom $true # Waist drum (18x8 px)
Add-FrostTrim    $atlas  0 51 18  8 47

# Chamber side (22x16 px) + Louver vents + Crown shroud + Buttresses
Paint-JappaPlate $atlas 32 30 22 16 $PAL_GUNMETAL -seed 25 -aoBottom $true -aoTop $true     # Chamber side (22x16 px)
Paint-Vents      $atlas 56 30  8 14 $PAL_STEEL    $true                                     # Diagonal louver vent (8x14 px)
Paint-JappaPlate $atlas 66 30 12 16 $PAL_STEEL    -seed 43 -rivets $true -aoBottom $true    # Buttress leg & shoulder (12x16 px)
Add-FrostTrim    $atlas 66 30 12 16 44
Paint-JappaPlate $atlas 80 30 11  9 $PAL_GUNMETAL -seed 50 -rivets $true -aoBottom $true    # Crown outer wall (11x9 px)
Add-FrostTrim    $atlas 80 30 11  9 51
Paint-JappaPlate $atlas 93 30 11  3 $PAL_FROST    -seed 52 -rivets $true -softBevel $true   # Crown top rim (11x3 px)
Paint-JappaPlate $atlas 106 30 20 20 $PAL_GUNMETAL -seed 24 -rivets $true -aoBottom $true   # Chamber top (20x20 px)

# Middle utility row (Y=52..77)
Paint-JappaPlate $atlas 22 52 18 18 $PAL_STEEL    -seed 45 -rivets $true -panelSeam $true   # Waist top (18x18 px)
Paint-JappaPlate $atlas 42 52 12 12 $PAL_DARKFAN  -seed 58 -rivets $true                    # Fan hub (12x12 px)
Paint-JappaPlate $atlas 56 52 18  6 $PAL_STEEL    -seed 59 -softBevel $true                 # Fan blade (18x6 px)
Paint-JappaPlate $atlas 76 52  8 14 $PAL_BRASS    -seed 38 -softBevel $true                 # Brass pipes (8x14 px)
Paint-JappaPlate $atlas 86 52  6  6 $PAL_BRASS    -seed 39 -rivets $true                    # Brass cap/flange (6x6 px)
Paint-JappaPlate $atlas 94 52 16 16 $PAL_FROST    -seed 65 -softBevel $true                 # Frost cap utility
Paint-JappaPlate $atlas 112 52 14 14 $PAL_STEEL   -seed 62 -rivets $true                    # Steel cap utility

# Dedicated Isolated Glow & Glass Row (Y=78..127) — ZERO chance of bleed!
Paint-SightGlass $atlas  0 78  4 12 $true                                                   # Sight glass ON  (4x12 px)
Paint-SightGlass $atlas  6 78  4 12 $false                                                  # Sight glass OFF (4x12 px)
Paint-JappaPlate $atlas 12 78 18  4 $PAL_CYAN_ON  -seed 55 -softBevel $false                # Crown liner ON  (18x4 px)
Paint-JappaPlate $atlas 12 84 18  4 $PAL_GLASS_OFF -seed 56 -softBevel $false               # Crown liner OFF (18x4 px)
Paint-GlowCore   $atlas 32 78 16 16 $PAL_CYAN_ON                                            # Active glow rim (16x16 px)
Paint-JappaPlate $atlas 50 78 16 16 $PAL_GLASS_OFF -seed 66 -softBevel $true                # Dormant rim     (16x16 px)

$atlas.Save($texOut, [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()
Write-Host "Saved zero-bleed atlas: $texOut"

function BoxFaces([double]$dx, [double]$dy, [double]$dz, [int]$sideX, [int]$sideY, [int]$topX, [int]$topY, [string]$tex = "#0") {
    $wX = [int][Math]::Round($dx * 2)
    $hY = [int][Math]::Round($dy * 2)
    $dZ = [int][Math]::Round($dz * 2)
    return [ordered]@{
        north = FaceObj (Make-UV $sideX $sideY $wX $hY) 0 $tex
        south = FaceObj (Make-UV $sideX $sideY $wX $hY) 0 $tex
        east  = FaceObj (Make-UV $sideX $sideY $dZ $hY) 0 $tex
        west  = FaceObj (Make-UV $sideX $sideY $dZ $hY) 0 $tex
        up    = FaceObj (Make-UV $topX  $topY  $wX $dZ) 0 $tex
        down  = FaceObj (Make-UV $topX  $topY  $wX $dZ) 0 $tex
    }
}

function Add-OctagonLayer($list, [string]$baseName, [double]$y0, [double]$y1, [double]$diam, [double]$flatW,
                          [int]$sideX, [int]$sideY, [int]$topX, [int]$topY, [int]$light = 0, [double]$rotInflate = -0.008) {
    $r = $diam * 0.5
    $hw = $flatW * 0.5
    $yc = ($y0 + $y1) * 0.5
    $dy = $y1 - $y0
    $list.Add((Make-Elem "${baseName}_a" @((8 - $hw), $y0, (8 - $r)) @((8 + $hw), $y1, (8 + $r)) (BoxFaces $flatW $dy $diam $sideX $sideY $topX $topY) -light $light)) | Out-Null
    $list.Add((Make-Elem "${baseName}_b" @((8 - $r), $y0, (8 - $hw)) @((8 + $r), $y1, (8 + $hw)) (BoxFaces $diam $dy $flatW $sideX $sideY $topX $topY) -light $light -inflate -0.004)) | Out-Null
    $rot45 = [ordered]@{ origin = @(8, $yc, 8); axis = "y"; angle = 45 }
    $list.Add((Make-Elem "${baseName}_c" @((8 - $hw), $y0, (8 - $r)) @((8 + $hw), $y1, (8 + $r)) (BoxFaces $flatW $dy $diam $sideX $sideY $topX $topY) -rot $rot45 -light $light -inflate $rotInflate)) | Out-Null
    $list.Add((Make-Elem "${baseName}_d" @((8 - $r), $y0, (8 - $hw)) @((8 + $r), $y1, (8 + $hw)) (BoxFaces $diam $dy $flatW $sideX $sideY $topX $topY) -rot $rot45 -light $light -inflate ($rotInflate - 0.004))) | Out-Null
}

function Build-CryoTower([bool]$active) {
    $els = New-Object System.Collections.ArrayList

    $glowSX = if ($active) { 0 } else { 6 }
    $glowSY = 78
    $glowTopX = if ($active) { 32 } else { 50 }
    $glowTopY = 78
    $linerX = 12
    $linerY = if ($active) { 78 } else { 84 }
    $glowLight = if ($active) { 12 } else { 0 }

    # 1. Heavy Octagonal Bolted Base Plinth (Y=0..2.5, D=14, W=6)
    Add-OctagonLayer $els "plinth" 0 2.5 14 6 0 30 0 0

    # 2. Octagonal Caution Trim Band (Y=2.5..4, D=13, W=5.5)
    Add-OctagonLayer $els "caution" 2.5 4 13 5.5 0 36 30 0

    # 3. Inner Octagonal Core Chamber (Y=4..12, D=10, W=4)
    Add-OctagonLayer $els "chamber" 4 12 10 4 32 30 106 30

    # 4. Three Copper Heat-Exchanger Coil Rings wrapping chamber (D=11, W=4.5)
    Add-OctagonLayer $els "coil_1" 5.0 6.0 11 4.5 0 40 106 0
    Add-OctagonLayer $els "coil_2" 7.0 8.0 11 4.5 0 40 106 0
    Add-OctagonLayer $els "coil_3" 9.0 10.0 11 4.5 0 40 106 0

    # 5. Diagonal Louver Radiator Fins (4 diagonal faces, rotated 45 deg around Y)
    $rot45Mid = [ordered]@{ origin = @(8, 8, 8); axis = "y"; angle = 45 }
    $finF = BoxFaces 4 7 1.5 56 30 112 52
    $finS = BoxFaces 1.5 7 4 56 30 112 52
    $els.Add((Make-Elem "diag_fin_n" @(6, 4.5, 2.0)  @(10, 11.5, 3.5)  $finF -rot $rot45Mid)) | Out-Null
    $els.Add((Make-Elem "diag_fin_s" @(6, 4.5, 12.5) @(10, 11.5, 14.0) $finF -rot $rot45Mid)) | Out-Null
    $els.Add((Make-Elem "diag_fin_w" @(2.0, 4.5, 6)  @(3.5, 11.5, 10)  $finS -rot $rot45Mid)) | Out-Null
    $els.Add((Make-Elem "diag_fin_e" @(12.5, 4.5, 6) @(14.0, 11.5, 10) $finS -rot $rot45Mid)) | Out-Null

    # 6. Four Cardinal Sight-Glass Coolant Windows (proudly in front of coils!)
    $winNS = [ordered]@{
        north = FaceObj (Make-UV $glowSX $glowSY 4 12)
        south = FaceObj (Make-UV $glowSX $glowSY 4 12)
        east  = FaceObj (Make-UV $glowTopX $glowTopY 2 12)
        west  = FaceObj (Make-UV $glowTopX $glowTopY 2 12)
        up    = FaceObj (Make-UV $glowTopX $glowTopY 4 2)
        down  = FaceObj (Make-UV $glowTopX $glowTopY 4 2)
    }
    $winEW = [ordered]@{
        east  = FaceObj (Make-UV $glowSX $glowSY 4 12)
        west  = FaceObj (Make-UV $glowSX $glowSY 4 12)
        north = FaceObj (Make-UV $glowTopX $glowTopY 2 12)
        south = FaceObj (Make-UV $glowTopX $glowTopY 2 12)
        up    = FaceObj (Make-UV $glowTopX $glowTopY 2 4)
        down  = FaceObj (Make-UV $glowTopX $glowTopY 2 4)
    }
    $els.Add((Make-Elem "sight_n" @(7, 5, 2.0)  @(9, 11, 3.0)  $winNS -light $glowLight)) | Out-Null
    $els.Add((Make-Elem "sight_s" @(7, 5, 13.0) @(9, 11, 14.0) $winNS -light $glowLight)) | Out-Null
    $els.Add((Make-Elem "sight_w" @(2.0, 5, 7)  @(3.0, 11, 9)  $winEW -light $glowLight)) | Out-Null
    $els.Add((Make-Elem "sight_e" @(13.0, 5, 7) @(14.0, 11, 9) $winEW -light $glowLight)) | Out-Null

    # 7. Steel Sight-Glass Frame Caps (top & bottom of each glowing window)
    $capNS = BoxFaces 3.0 0.5 1.5 66 30 94 52
    $capEW = BoxFaces 1.5 0.5 3.0 66 30 94 52
    $els.Add((Make-Elem "sight_cap_nt" @(6.5, 11.0, 1.8) @(9.5, 11.5, 3.3) $capNS)) | Out-Null
    $els.Add((Make-Elem "sight_cap_nb" @(6.5, 4.5,  1.8) @(9.5, 5.0,  3.3) $capNS)) | Out-Null
    $els.Add((Make-Elem "sight_cap_st" @(6.5, 11.0, 12.7) @(9.5, 11.5, 14.2) $capNS)) | Out-Null
    $els.Add((Make-Elem "sight_cap_sb" @(6.5, 4.5,  12.7) @(9.5, 5.0,  14.2) $capNS)) | Out-Null
    $els.Add((Make-Elem "sight_cap_wt" @(1.8, 11.0, 6.5) @(3.3, 11.5, 9.5) $capEW)) | Out-Null
    $els.Add((Make-Elem "sight_cap_wb" @(1.8, 4.5,  6.5) @(3.3, 5.0,  9.5) $capEW)) | Out-Null
    $els.Add((Make-Elem "sight_cap_et" @(12.7, 11.0, 6.5) @(14.2, 11.5, 9.5) $capEW)) | Out-Null
    $els.Add((Make-Elem "sight_cap_eb" @(12.7, 4.5,  6.5) @(14.2, 5.0,  9.5) $capEW)) | Out-Null

    # 8. Eight Vertical Buttress Legs framing the windows
    $ribNS = BoxFaces 1.5 8 1.5 66 30 112 52
    $els.Add((Make-Elem "buttress_nl" @(4.5, 4, 2.0)  @(6.0, 12, 3.5)  $ribNS)) | Out-Null
    $els.Add((Make-Elem "buttress_nr" @(10.0, 4, 2.0) @(11.5, 12, 3.5) $ribNS)) | Out-Null
    $els.Add((Make-Elem "buttress_sl" @(4.5, 4, 12.5) @(6.0, 12, 14.0) $ribNS)) | Out-Null
    $els.Add((Make-Elem "buttress_sr" @(10.0, 4, 12.5) @(11.5, 12, 14.0) $ribNS)) | Out-Null
    $els.Add((Make-Elem "buttress_wl" @(2.0, 4, 4.5)  @(3.5, 12, 6.0)  $ribNS)) | Out-Null
    $els.Add((Make-Elem "buttress_wr" @(2.0, 4, 10.0) @(3.5, 12, 11.5) $ribNS)) | Out-Null
    $els.Add((Make-Elem "buttress_el" @(12.5, 4, 4.5) @(14.0, 12, 6.0) $ribNS)) | Out-Null
    $els.Add((Make-Elem "buttress_er" @(12.5, 4, 10.0) @(14.0, 12, 11.5) $ribNS)) | Out-Null

    # 9. Sloped Shoulder Braces leaning inward onto waist collar (+-22.5 deg)
    $shNS = BoxFaces 1.5 3.5 1.5 66 30 94 52
    $els.Add((Make-Elem "shoulder_nl" @(4.5, 11.0, 2.5) @(6.0, 14.5, 4.0)   $shNS -rot ([ordered]@{ origin = @(5.25, 11.0, 3.25); axis = "x"; angle = 22.5 }) -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "shoulder_nr" @(10.0, 11.0, 2.5) @(11.5, 14.5, 4.0) $shNS -rot ([ordered]@{ origin = @(10.75, 11.0, 3.25); axis = "x"; angle = 22.5 }) -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "shoulder_sl" @(4.5, 11.0, 12.0) @(6.0, 14.5, 13.5) $shNS -rot ([ordered]@{ origin = @(5.25, 11.0, 12.75); axis = "x"; angle = -22.5 }) -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "shoulder_sr" @(10.0, 11.0, 12.0) @(11.5, 14.5, 13.5) $shNS -rot ([ordered]@{ origin = @(10.75, 11.0, 12.75); axis = "x"; angle = -22.5 }) -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "shoulder_wl" @(2.5, 11.0, 4.5) @(4.0, 14.5, 6.0)   $shNS -rot ([ordered]@{ origin = @(3.25, 11.0, 5.25); axis = "z"; angle = -22.5 }) -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "shoulder_wr" @(2.5, 11.0, 10.0) @(4.0, 14.5, 11.5) $shNS -rot ([ordered]@{ origin = @(3.25, 11.0, 10.75); axis = "z"; angle = -22.5 }) -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "shoulder_el" @(12.0, 11.0, 4.5) @(13.5, 14.5, 6.0) $shNS -rot ([ordered]@{ origin = @(12.75, 11.0, 5.25); axis = "z"; angle = 22.5 }) -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "shoulder_er" @(12.0, 11.0, 10.0) @(13.5, 14.5, 11.5) $shNS -rot ([ordered]@{ origin = @(12.75, 11.0, 10.75); axis = "z"; angle = 22.5 }) -inflate -0.008)) | Out-Null

    # 10. Four Bent Brass Coolant Manifold Pipes with collar flanges
    $pv   = BoxFaces 1.0 3.0 1.0 76 52 86 52
    $phNS = BoxFaces 1.0 1.0 2.0 76 52 86 52
    $phEW = BoxFaces 2.0 1.0 1.0 76 52 86 52
    $fl   = BoxFaces 1.5 0.5 1.5 86 52 86 52
    $els.Add((Make-Elem "pipe_nv" @(7.5, 11.5, 2.0)  @(8.5, 14.5, 3.0)  $pv)) | Out-Null
    $els.Add((Make-Elem "pipe_nh" @(7.5, 13.5, 2.0)  @(8.5, 14.5, 4.0)  $phNS)) | Out-Null
    $els.Add((Make-Elem "pipe_nf" @(7.25, 11.5, 1.75) @(8.75, 12.0, 3.25) $fl)) | Out-Null
    $els.Add((Make-Elem "pipe_sv" @(7.5, 11.5, 13.0) @(8.5, 14.5, 14.0) $pv)) | Out-Null
    $els.Add((Make-Elem "pipe_sh" @(7.5, 13.5, 12.0) @(8.5, 14.5, 14.0) $phNS)) | Out-Null
    $els.Add((Make-Elem "pipe_sf" @(7.25, 11.5, 12.75) @(8.75, 12.0, 14.25) $fl)) | Out-Null
    $els.Add((Make-Elem "pipe_wv" @(2.0, 11.5, 7.5)  @(3.0, 14.5, 8.5)  $pv)) | Out-Null
    $els.Add((Make-Elem "pipe_wh" @(2.0, 13.5, 7.5)  @(4.0, 14.5, 8.5)  $phEW)) | Out-Null
    $els.Add((Make-Elem "pipe_wf" @(1.75, 11.5, 7.25) @(3.25, 12.0, 8.75) $fl)) | Out-Null
    $els.Add((Make-Elem "pipe_ev" @(13.0, 11.5, 7.5) @(14.0, 14.5, 8.5) $pv)) | Out-Null
    $els.Add((Make-Elem "pipe_eh" @(12.0, 13.5, 7.5) @(14.0, 14.5, 8.5) $phEW)) | Out-Null
    $els.Add((Make-Elem "pipe_ef" @(12.75, 11.5, 7.25) @(14.25, 12.0, 8.75) $fl)) | Out-Null

    # 11. Tapered Upper Neck Waist (Y=12..19) — wide zero-bleed strips!
    Add-OctagonLayer $els "waist_base"  12.0 13.5 9 4.0  0 47 22 52
    Add-OctagonLayer $els "waist_drum"  13.5 17.5 8 3.5  0 51 22 52
    Add-OctagonLayer $els "waist_skirt" 17.5 19.0 10 4.0 0 43 58 0

    # 12. Overhanging Hollow Octagonal Crown Shroud (Y=19..24)
    Add-OctagonLayer $els "crown_floor" 19.0 20.5 11 4.5 80 30 82 0
    $cwA = BoxFaces 5.5 4.5 1.5 80 30 93 30
    $cwB = BoxFaces 1.5 4.5 5.5 80 30 93 30
    $rot45Top = [ordered]@{ origin = @(8, 21.75, 8); axis = "y"; angle = 45 }
    $els.Add((Make-Elem "crown_n"  @(5.25, 19.5, 1.5)  @(10.75, 24.0, 3.0)  $cwA)) | Out-Null
    $els.Add((Make-Elem "crown_s"  @(5.25, 19.5, 13.0) @(10.75, 24.0, 14.5) $cwA)) | Out-Null
    $els.Add((Make-Elem "crown_w"  @(1.5, 19.5, 5.25)  @(3.0, 24.0, 10.75)  $cwB)) | Out-Null
    $els.Add((Make-Elem "crown_e"  @(13.0, 19.5, 5.25) @(14.5, 24.0, 10.75) $cwB)) | Out-Null
    $els.Add((Make-Elem "crown_nw" @(5.25, 19.5, 1.5)  @(10.75, 24.0, 3.0)  $cwA -rot $rot45Top -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "crown_se" @(5.25, 19.5, 13.0) @(10.75, 24.0, 14.5) $cwA -rot $rot45Top -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "crown_sw" @(1.5, 19.5, 5.25)  @(3.0, 24.0, 10.75)  $cwB -rot $rot45Top -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "crown_ne" @(13.0, 19.5, 5.25) @(14.5, 24.0, 10.75) $cwB -rot $rot45Top -inflate -0.008)) | Out-Null

    # Glowing Inner Cryo Liner Ring inside the crown well (tucked cleanly inside wall!)
    $lnA = BoxFaces 4.0 1.0 0.5 $linerX $linerY $linerX $linerY
    $lnB = BoxFaces 0.5 1.0 4.0 $linerX $linerY $linerX $linerY
    $rot45L = [ordered]@{ origin = @(8, 21.0, 8); axis = "y"; angle = 45 }
    $els.Add((Make-Elem "liner_n"  @(6, 20.5, 3.05)  @(10, 21.5, 3.55)  $lnA -light $glowLight)) | Out-Null
    $els.Add((Make-Elem "liner_s"  @(6, 20.5, 12.45) @(10, 21.5, 12.95) $lnA -light $glowLight)) | Out-Null
    $els.Add((Make-Elem "liner_w"  @(3.05, 20.5, 6)  @(3.55, 21.5, 10)  $lnB -light $glowLight)) | Out-Null
    $els.Add((Make-Elem "liner_e"  @(12.45, 20.5, 6) @(12.95, 21.5, 10) $lnB -light $glowLight)) | Out-Null
    $els.Add((Make-Elem "liner_nw" @(6, 20.5, 3.05)  @(10, 21.5, 3.55)  $lnA -rot $rot45L -light $glowLight -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "liner_se" @(6, 20.5, 12.45) @(10, 21.5, 12.95) $lnA -rot $rot45L -light $glowLight -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "liner_sw" @(3.05, 20.5, 6)  @(3.55, 21.5, 10)  $lnB -rot $rot45L -light $glowLight -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "liner_ne" @(12.45, 20.5, 6) @(12.95, 21.5, 10) $lnB -rot $rot45L -light $glowLight -inflate -0.008)) | Out-Null

    # 13. Recessed 8-Blade Angled Exhaust Turbine Fan
    $els.Add((Make-Elem "fan_hub" @(6.5, 20.5, 6.5) @(9.5, 22.5, 9.5) (BoxFaces 3 2 3 42 52 42 52))) | Out-Null
    $blNS = BoxFaces 1.5 0.5 8.5 56 52 56 52
    $blEW = BoxFaces 8.5 0.5 1.5 56 52 56 52
    $els.Add((Make-Elem "fan_blade_ns" @(7.25, 21.25, 3.75) @(8.75, 21.75, 12.25) $blNS -rot ([ordered]@{ origin = @(8, 21.5, 8); axis = "z"; angle = 22.5 }))) | Out-Null
    $els.Add((Make-Elem "fan_blade_ew" @(3.75, 21.25, 7.25) @(12.25, 21.75, 8.75) $blEW -rot ([ordered]@{ origin = @(8, 21.5, 8); axis = "x"; angle = 22.5 }))) | Out-Null
    $rot45F = [ordered]@{ origin = @(8, 21.5, 8); axis = "y"; angle = 45 }
    $els.Add((Make-Elem "fan_blade_d1" @(7.25, 21.25, 3.75) @(8.75, 21.75, 12.25) $blNS -rot $rot45F -inflate -0.01)) | Out-Null
    $els.Add((Make-Elem "fan_blade_d2" @(3.75, 21.25, 7.25) @(12.25, 21.75, 8.75) $blEW -rot $rot45F -inflate -0.014)) | Out-Null

    $display = [ordered]@{
        gui                  = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
        ground               = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
        fixed                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
        thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
        firstperson_righthand= [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
    }

    return [ordered]@{
        format_version = "26.3"
        credit         = "TOMYEN Jappa 3D Overhaul"
        textures       = [ordered]@{
            "0"      = "tomyen:block/cryo_tower_atlas"
            particle = "tomyen:block/cryo_tower_atlas"
        }
        elements       = $els
        display        = $display
    }
}

$mOff = Build-CryoTower $false
$mOn  = Build-CryoTower $true
Audit-Model $mOff "cryo_tower_off"
Audit-Model $mOn  "cryo_tower_on"

[System.IO.File]::WriteAllText((Join-Path $modDir "cryo_tower_off.json"), ($mOff | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
[System.IO.File]::WriteAllText((Join-Path $modDir "cryo_tower_on.json"),  ($mOn  | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "Wrote polished cryo_tower_off.json and cryo_tower_on.json"
