# ==============================================================================
# Build Script: liquid_chiller (liquid_chiller_off.json & liquid_chiller_on.json)
# Strict 2.000 px/voxel (128x128 atlas) - 0 mixels, 0 stretched UVs, 0 bleed
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir = "C:\Users\unima\github\TOMYEN"
$texOut  = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\block\liquid_chiller_atlas.png"
$modDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\models\block"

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

# Hand-paint glowing frosted cyan coolant tank glass (or dormant frosted glass)
function Paint-CoolantTank($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$active) {
    $pal = if ($active) { $PAL_CYAN_ON } else { $PAL_GLASS_OFF }
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $glint  = if ($active) { HexColor "#ebffff" } else { HexColor "#8fb0c4" }
    $bubble = if ($active) { HexColor "#b8fcff" } else { HexColor "#5c7a8c" }
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $vy = $j / [double][Math]::Max(1, $rh - 1)
            $val = 2.6 - $vy * 0.9 + [Math]::Sin($i * 0.55) * 0.45 + ((SmoothHash $i $j 29) - 0.5) * 0.65
            # Top meniscus highlight band
            if ($active -and ($j -eq 1 -or $j -eq 2)) { $val += 1.3 }
            if ($active -and $j -eq 0) { $val -= 0.4 }
            if ($j -eq ($rh - 1)) { $val -= 0.6 }
            # Subtle vertical specular bands
            if ($i -eq 2 -or $i -eq ($rw - 3)) { $val += 0.35 }
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
    # Diagonal glass specular sheen streaks + tiny bubbles
    for ($k = 0; $k -lt [Math]::Min(6, $rh - 4); $k++) {
        if ($rx + 2 + $k -lt $rx + $rw - 1) {
            Set-Px $bmp ($rx + 2 + $k) ($ry + 4 + $k) $glint
            if ($k -lt 3 -and ($rx + 3 + $k) -lt ($rx + $rw - 1)) {
                Set-Px $bmp ($rx + 3 + $k) ($ry + 4 + $k) $bubble
            }
        }
    }
    if ($active -and $rw -ge 10 -and $rh -ge 14) {
        Set-Px $bmp ($rx + 6) ($ry + 11) $glint
        Set-Px $bmp ($rx + 4) ($ry + 15) $bubble
        Set-Px $bmp ($rx + 8) ($ry + 6)  $bubble
    }
}

# Hand-paint crisp copper radiator vertical cooling fins (14x10 px)
function Paint-RadiatorFins($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $c0 = HexColor "#3b1c12"
    $c1 = HexColor "#783c29"
    $c2 = HexColor "#b56142"
    $c3 = HexColor "#e08d63"
    $frost = HexColor "#d4eaf5"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $m = $i % 2
            if ($j -eq 0 -or $j -eq ($rh - 1)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($m -eq 0) { $c1 } else { $c2 })
            } elseif ($m -eq 0) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($j -le 2) { $c3 } else { $c2 })
            } else {
                Set-Px $bmp ($rx + $i) ($ry + $j) $c0
            }
        }
    }
    # Subtle frost dusting along top fins
    for ($i = 0; $i -lt $rw; $i += 2) {
        if ((Hash2D $i 3 91) -gt 0.55) { Set-Px $bmp ($rx + $i) $ry $frost }
    }
}

# Hand-paint 6x6 px brass pressure gauge dial face
function Paint-PressureGauge($bmp, [int]$rx, [int]$ry) {
    $bD = HexColor "#573e15"
    $bM = HexColor "#ad8433"
    $bH = HexColor "#f0d278"
    $w0 = HexColor "#e3e8ed"
    $w1 = HexColor "#f7fafc"
    $tk = HexColor "#313742"
    $rd = HexColor "#cc3b3b"
    # Outer 6x6 brass bezel
    for ($j = 0; $j -lt 6; $j++) {
        for ($i = 0; $i -lt 6; $i++) {
            $c = if ($i -eq 0 -or $j -eq 0) { $bH } elseif ($i -eq 5 -or $j -eq 5) { $bD } else { $bM }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
    # Inner 4x4 cream dial + ticks + redline + needle
    for ($j = 1; $j -le 4; $j++) {
        for ($i = 1; $i -le 4; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($j -le 2) { $w1 } else { $w0 })
        }
    }
    Set-Px $bmp ($rx + 4) ($ry + 1) $rd
    Set-Px $bmp ($rx + 4) ($ry + 2) $rd
    Set-Px $bmp ($rx + 2) ($ry + 3) $tk
    Set-Px $bmp ($rx + 3) ($ry + 2) $tk
    Set-Px $bmp ($rx + 1) ($ry + 1) $tk
}

# Hand-paint 5x6 px compact cyan status control panel (ON vs OFF)
function Paint-ControlPanel($bmp, [int]$rx, [int]$ry, [bool]$active) {
    $bg = HexColor "#262b34"
    $bd = HexColor "#4c5666"
    $bt = HexColor "#788596"
    $sD = if ($active) { HexColor "#1b8199" } else { HexColor "#243542" }
    $sH = if ($active) { HexColor "#76ecf5" } else { HexColor "#3b5466" }
    $g1 = if ($active) { HexColor "#4ae3a8" } else { HexColor "#2e403d" }
    for ($j = 0; $j -lt 6; $j++) {
        for ($i = 0; $i -lt 5; $i++) {
            $c = if ($i -eq 0 -or $i -eq 4 -or $j -eq 0 -or $j -eq 5) { $bg } else { $bd }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
    # Mini screen (rows 1..2)
    Set-Px $bmp ($rx + 1) ($ry + 1) $sH
    Set-Px $bmp ($rx + 2) ($ry + 1) $sH
    Set-Px $bmp ($rx + 3) ($ry + 1) $sD
    Set-Px $bmp ($rx + 1) ($ry + 2) $sD
    Set-Px $bmp ($rx + 2) ($ry + 2) $sH
    Set-Px $bmp ($rx + 3) ($ry + 2) $sD
    # Tiny keypad buttons (row 4)
    Set-Px $bmp ($rx + 1) ($ry + 4) $g1
    Set-Px $bmp ($rx + 2) ($ry + 4) $bt
    Set-Px $bmp ($rx + 3) ($ry + 4) $bt
}

# Hand-paint 6x6 px frosted copper intake pipe bore (hollow opening!)
function Paint-PipeBore($bmp, [int]$rx, [int]$ry) {
    $cD = HexColor "#5c2d1f"
    $cM = HexColor "#b05e42"
    $cH = HexColor "#edaa82"
    $fr = HexColor "#d9eef8"
    $bk = HexColor "#12151c"
    $dk = HexColor "#242833"
    for ($j = 0; $j -lt 6; $j++) {
        for ($i = 0; $i -lt 6; $i++) {
            if ($i -ge 2 -and $i -le 3 -and $j -ge 2 -and $j -le 3) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $bk
            } elseif ($i -ge 1 -and $i -le 4 -and $j -ge 1 -and $j -le 4) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $dk
            } elseif ($j -eq 0 -and ($i -eq 1 -or $i -eq 4)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $fr
            } elseif ($i -eq 0 -or $j -eq 0) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $cH
            } elseif ($i -eq 5 -or $j -eq 5) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $cD
            } else {
                Set-Px $bmp ($rx + $i) ($ry + $j) $cM
            }
        }
    }
}

# ==============================================================================
# Clean Zero-Bleed 128x128 Atlas Layout
# ==============================================================================
$atlas = New-Atlas 128 128

# Row 0 (Y=0..31): Base plinth & top deck big plates
Paint-JappaPlate $atlas  0  0 30 30 $PAL_GUNMETAL -seed 10 -rivets $true -panelSeam $true   # Base/top deck top (15x15 = 30x30)
Paint-JappaPlate $atlas 32  0 30  5 $PAL_GUNMETAL -seed 12 -rivets $true -aoBottom $true    # Base side strip (30x5)
Add-FrostTrim    $atlas 32  0 30  5 13
# North base side with recessed vent grille (copy + add small vent on right!)
Paint-JappaPlate $atlas 32  6 30  5 $PAL_GUNMETAL -seed 14 -rivets $true -aoBottom $true
Add-FrostTrim    $atlas 32  6 30  5 15
for ($vi = 22; $vi -le 27; $vi++) {
    Set-Px $atlas (32 + $vi) 8 $(if ($vi % 2 -eq 0) { HexColor "#151921" } else { HexColor "#4c5666" })
    Set-Px $atlas (32 + $vi) 9 $(if ($vi % 2 -eq 0) { HexColor "#151921" } else { HexColor "#4c5666" })
    Set-Px $atlas (32 + $vi) 10 $(HexColor "#222730")
}
Paint-JappaPlate $atlas 32 13 30  3 $PAL_STEEL    -seed 16 -rivets $true -aoTop $true       # Top deck side (30x3)
Add-FrostTrim    $atlas 32 13 30  3 17
Paint-JappaPlate $atlas 32 18 22 22 $PAL_STEEL    -seed 18 -rivets $true -panelSeam $true   # Tank top/cap (22x22)
Paint-JappaPlate $atlas 64  0 20 20 $PAL_DARKFAN  -seed 20 -rivets $false                   # Exhaust floor (20x20)
Paint-JappaPlate $atlas 86  0 24 24 $PAL_BRASS    -seed 22 -rivets $true                    # Brass band top (24x24)
Paint-JappaPlate $atlas 112 0 14 14 $PAL_STEEL    -seed 24 -rivets $true                    # Pillar cap utility

# Row 1 (Y=32..69): Pillars, Chimney, Brass Bands, Copper Radiator & Pipes
Paint-JappaPlate $atlas  0 32  6 20 $PAL_STEEL    -seed 25 -rivets $true -aoBottom $true -aoTop $true # Pillar (3..6 x 19)
Paint-JappaPlate $atlas  8 32 12  6 $PAL_GUNMETAL -seed 27 -rivets $true -aoBottom $true    # Chimney wall (9x5 -> 12x6 safe)
Add-FrostTrim    $atlas  8 32 12  6 28
Paint-JappaPlate $atlas 22 32 12  3 $PAL_FROST    -seed 29 -rivets $true -softBevel $true   # Chimney rim top (9x3)
Paint-JappaPlate $atlas  0 54 26  2 $PAL_BRASS    -seed 31 -rivets $true -softBevel $true   # Brass tank band strip (24x2 safe!)
Paint-RadiatorFins $atlas 64 24 14 10                                                        # Copper radiator face (7x5 = 14x10)
Paint-JappaPlate $atlas 80 26 14  4 $PAL_STEEL    -seed 34 -rivets $true -softBevel $true   # Radiator header side (14x4)
Add-FrostTrim    $atlas 80 26 14  4 35
Paint-JappaPlate $atlas 96 26 14  4 $PAL_COPPER   -seed 36 -softBevel $true                 # Copper radiator side/pipe
Paint-JappaPlate $atlas 112 16 14 14 $PAL_STEEL   -seed 37 -rivets $true -softBevel $true   # Radiator cap top/bot (6x14 safe!)
Add-FrostTrim    $atlas 112 16 14 14 38
Paint-JappaPlate $atlas 64 36 10 14 $PAL_COPPER   -seed 38 -softBevel $true                 # Copper manifold pipes
Paint-JappaPlate $atlas 76 36 10 14 $PAL_BRASS    -seed 39 -softBevel $true                 # Brass standpipe/return pipe
Paint-JappaPlate $atlas 88 36 18  6 $PAL_STEEL    -seed 41 -softBevel $true                 # Fan blade (18x6)
Paint-JappaPlate $atlas 108 36 12 12 $PAL_DARKFAN -seed 42 -rivets $true                    # Fan hub (12x12)

# Unique Front Face Details (Y=58..75)
Paint-PipeBore     $atlas  0 58                                                             # Intake pipe bore (6x6 at 0,58)
Paint-PressureGauge $atlas 8 58                                                             # Brass gauge dial (6x6 at 8,58)
Paint-ControlPanel $atlas 16 58 $true                                                       # Status panel ON (5x6 at 16,58)
Paint-ControlPanel $atlas 23 58 $false                                                      # Status panel OFF (5x6 at 23,58)
Paint-JappaPlate $atlas 30 58 10 10 $PAL_GUNMETAL -seed 48 -rivets $true -panelSeam $true   # Rear access hatch (10x10)
Paint-JappaPlate $atlas 42 58 12 12 $PAL_BRASS    -seed 49 -rivets $true                    # Gauge bezel side
Paint-JappaPlate $atlas 56 58 12 12 $PAL_COPPER   -seed 50 -rivets $true                    # Pipe collar side

# Dedicated Isolated Coolant Tank Glass Row (Y=72..127) — FULL 22x19 px strips!
Paint-CoolantTank $atlas  0 72 22 19 $true                                                  # Tank ON  (11x9.5 = 22x19 px)
Paint-CoolantTank $atlas 24 72 22 19 $false                                                 # Tank OFF (11x9.5 = 22x19 px)
Paint-JappaPlate  $atlas 48 72 16 16 $PAL_CYAN_ON  -seed 55 -softBevel $false               # Active glow utility
Paint-JappaPlate  $atlas 66 72 16 16 $PAL_GLASS_OFF -seed 56 -softBevel $false              # Off glass utility
Paint-JappaPlate  $atlas 84 72 16 16 $PAL_GUNMETAL -seed 57 -rivets $true                   # Dark steel utility
Paint-JappaPlate  $atlas 102 72 16 16 $PAL_FROST   -seed 58 -softBevel $true                # Frost cap utility

$atlas.Save($texOut, [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()
Write-Host "Saved atlas: $texOut"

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

function Build-LiquidChiller([bool]$active) {
    $els = New-Object System.Collections.ArrayList

    $tankSX = if ($active) { 0 } else { 24 }
    $tankSY = 72
    $tankLight = if ($active) { 12 } else { 0 }
    $panelX = if ($active) { 16 } else { 23 }
    $panelLight = if ($active) { 10 } else { 0 }

    # 1. Heavy Bolted Base Plinth (Y=0..2.5) with front vent grille on North face
    $baseFaces = [ordered]@{
        north = FaceObj (Make-UV 32 6 30 5)
        south = FaceObj (Make-UV 32 0 30 5)
        east  = FaceObj (Make-UV 32 0 30 5)
        west  = FaceObj (Make-UV 32 0 30 5)
        up    = FaceObj (Make-UV 0  0 30 30)
        down  = FaceObj (Make-UV 0  0 30 30)
    }
    $els.Add((Make-Elem "chiller_base" @(0.5, 0, 0.5) @(15.5, 2.5, 15.5) $baseFaces)) | Out-Null

    # 2. Four Corner Steel Support Pillars with foot & capital collars
    $pilF = BoxFaces 1.5 9.5 1.5 0 32 112 0
    $colF = BoxFaces 2.0 1.0 2.0 8 32 112 0
    foreach ($p in @(
        @("nw", 1.0, 1.0, 0.75, 0.75),
        @("ne", 13.5, 1.0, 13.25, 0.75),
        @("sw", 1.0, 13.5, 0.75, 13.25),
        @("se", 13.5, 13.5, 13.25, 13.25)
    )) {
        $n = $p[0]; $px = $p[1]; $pz = $p[2]; $cx = $p[3]; $cz = $p[4]
        $els.Add((Make-Elem "pillar_$n" @($px, 2.5, $pz) @(($px + 1.5), 12.0, ($pz + 1.5)) $pilF)) | Out-Null
        $els.Add((Make-Elem "pil_foot_$n" @($cx, 2.5, $cz) @(($cx + 2.0), 3.5, ($cz + 2.0)) $colF)) | Out-Null
        $els.Add((Make-Elem "pil_cap_$n"  @($cx, 11.0, $cz) @(($cx + 2.0), 12.0, ($cz + 2.0)) $colF)) | Out-Null
    }

    # 3. Top Deck Plate (Y=12..13.5)
    $els.Add((Make-Elem "top_deck" @(0.5, 12.0, 0.5) @(15.5, 13.5, 15.5) (BoxFaces 15 1.5 15 32 13 0 0))) | Out-Null

    # 4. Raised Hollow Octagonal Exhaust Fan Chimney (Y=13.5..16, outer D=10)
    Add-OctagonLayer $els "chimney_floor" 13.5 14.0 8.5 3.5 8 32 64 0
    $chA = BoxFaces 4.5 2.5 1.5 8 32 22 32
    $chB = BoxFaces 1.5 2.5 4.5 8 32 22 32
    $rot45Ch = [ordered]@{ origin = @(8, 14.75, 8); axis = "y"; angle = 45 }
    $els.Add((Make-Elem "chimney_n"  @(5.75, 13.5, 3.0)  @(10.25, 16.0, 4.5)  $chA)) | Out-Null
    $els.Add((Make-Elem "chimney_s"  @(5.75, 13.5, 11.5) @(10.25, 16.0, 13.0) $chA)) | Out-Null
    $els.Add((Make-Elem "chimney_w"  @(3.0, 13.5, 5.75)  @(4.5, 16.0, 10.25)  $chB)) | Out-Null
    $els.Add((Make-Elem "chimney_e"  @(11.5, 13.5, 5.75) @(13.0, 16.0, 10.25) $chB)) | Out-Null
    $els.Add((Make-Elem "chimney_nw" @(5.75, 13.5, 3.0)  @(10.25, 16.0, 4.5)  $chA -rot $rot45Ch -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "chimney_se" @(5.75, 13.5, 11.5) @(10.25, 16.0, 13.0) $chA -rot $rot45Ch -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "chimney_sw" @(3.0, 13.5, 5.75)  @(4.5, 16.0, 10.25)  $chB -rot $rot45Ch -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "chimney_ne" @(11.5, 13.5, 5.75) @(13.0, 16.0, 10.25) $chB -rot $rot45Ch -inflate -0.008)) | Out-Null

    # 8-blade angled exhaust turbine fan inside chimney
    $els.Add((Make-Elem "fan_hub" @(7, 14.0, 7) @(9, 15.5, 9) (BoxFaces 2 1.5 2 108 36 108 36))) | Out-Null
    $blNS = BoxFaces 1.0 0.5 6.5 88 36 88 36
    $blEW = BoxFaces 6.5 0.5 1.0 88 36 88 36
    $els.Add((Make-Elem "fan_ns" @(7.5, 14.5, 4.75) @(8.5, 15.0, 11.25) $blNS -rot ([ordered]@{ origin = @(8, 14.75, 8); axis = "z"; angle = 22.5 }))) | Out-Null
    $els.Add((Make-Elem "fan_ew" @(4.75, 14.5, 7.5) @(11.25, 15.0, 8.5) $blEW -rot ([ordered]@{ origin = @(8, 14.75, 8); axis = "x"; angle = 22.5 }))) | Out-Null
    $rot45F = [ordered]@{ origin = @(8, 14.75, 8); axis = "y"; angle = 45 }
    $els.Add((Make-Elem "fan_d1" @(7.5, 14.5, 4.75) @(8.5, 15.0, 11.25) $blNS -rot $rot45F -inflate -0.01)) | Out-Null
    $els.Add((Make-Elem "fan_d2" @(4.75, 14.5, 7.5) @(11.25, 15.0, 8.5) $blEW -rot $rot45F -inflate -0.014)) | Out-Null

    # 5. Central Octagonal Glowing Coolant Tank (Y=2.5..12.0, D=10, W=4 — zero radiator clip!)
    Add-OctagonLayer $els "coolant_tank" 2.5 12.0 10 4 $tankSX $tankSY 32 18 -light $tankLight

    # 6. Two Horizontal Brass Clamping Bands (D=11, W=4.5 — clears radiators [0.5..2.5] & [13.5..15.5]!)
    Add-OctagonLayer $els "brass_band_lo" 4.5 5.5 11 4.5 0 54 86 0
    Add-OctagonLayer $els "brass_band_hi" 9.0 10.0 11 4.5 0 54 86 0

    # 7. Left (West) & Right (East) Copper Finned Radiator Heat-Exchanger Banks
    $radFacesW = [ordered]@{
        west  = FaceObj (Make-UV 64 24 14 10)
        east  = FaceObj (Make-UV 64 24 14 10)
        north = FaceObj (Make-UV 96 26 4 10)
        south = FaceObj (Make-UV 96 26 4 10)
        up    = FaceObj (Make-UV 112 16 4 14)
        down  = FaceObj (Make-UV 112 16 4 14)
    }
    $radCap = BoxFaces 2.5 0.5 7.0 80 26 112 16
    $radSideCap = BoxFaces 2.0 5.0 0.5 80 26 112 16
    # West radiator bank
    $els.Add((Make-Elem "rad_w_core" @(0.5, 4.5, 4.5) @(2.5, 9.5, 11.5) $radFacesW)) | Out-Null
    $els.Add((Make-Elem "rad_w_top"  @(0.5, 9.5, 4.5) @(3.0, 10.0, 11.5) $radCap)) | Out-Null
    $els.Add((Make-Elem "rad_w_bot"  @(0.5, 4.0, 4.5) @(3.0, 4.5, 11.5) $radCap)) | Out-Null
    $els.Add((Make-Elem "rad_w_nf"   @(0.5, 4.5, 4.0) @(2.5, 9.5, 4.5) $radSideCap)) | Out-Null
    $els.Add((Make-Elem "rad_w_sf"   @(0.5, 4.5, 11.5) @(2.5, 9.5, 12.0) $radSideCap)) | Out-Null
    # East radiator bank
    $els.Add((Make-Elem "rad_e_core" @(13.5, 4.5, 4.5) @(15.5, 9.5, 11.5) $radFacesW)) | Out-Null
    $els.Add((Make-Elem "rad_e_top"  @(13.0, 9.5, 4.5) @(15.5, 10.0, 11.5) $radCap)) | Out-Null
    $els.Add((Make-Elem "rad_e_bot"  @(13.0, 4.0, 4.5) @(15.5, 4.5, 11.5) $radCap)) | Out-Null
    $els.Add((Make-Elem "rad_e_nf"   @(13.5, 4.5, 4.0) @(15.5, 9.5, 4.5) $radSideCap)) | Out-Null
    $els.Add((Make-Elem "rad_e_sf"   @(13.5, 4.5, 11.5) @(15.5, 9.5, 12.0) $radSideCap)) | Out-Null

    # Bent Copper Coolant Manifold Pipes connecting radiators into central tank
    $mpH = BoxFaces 2.5 1.0 1.0 64 36 64 36
    $mpV = BoxFaces 1.0 1.5 1.0 64 36 64 36
    foreach ($side in @(@("w", 1.5, 1.5), @("e", 12.0, 13.5))) {
        $sn = $side[0]; $hx = $side[1]; $vx = $side[2]
        $els.Add((Make-Elem "man_n_hi_$sn" @($hx, 10.0, 3.0) @(($hx + 2.5), 11.0, 4.0) $mpH)) | Out-Null
        $els.Add((Make-Elem "man_n_lo_$sn" @($hx, 3.5,  3.0) @(($hx + 2.5), 4.5,  4.0) $mpH)) | Out-Null
        $els.Add((Make-Elem "man_s_hi_$sn" @($hx, 10.0, 12.0) @(($hx + 2.5), 11.0, 13.0) $mpH)) | Out-Null
        $els.Add((Make-Elem "man_s_lo_$sn" @($hx, 3.5,  12.0) @(($hx + 2.5), 4.5,  13.0) $mpH)) | Out-Null
        $els.Add((Make-Elem "man_v_n_$sn"  @($vx, 9.5, 3.0) @(($vx + 1.0), 11.0, 4.0) $mpV)) | Out-Null
        $els.Add((Make-Elem "man_v_s_$sn"  @($vx, 9.5, 12.0) @(($vx + 1.0), 11.0, 13.0) $mpV)) | Out-Null
    }

    # 8. Front (-Z, North) Signature Details: Intake Pipe, Pressure Gauge, Control Panel!
    # Frosted Copper Intake Pipe Flange
    $pipeFaces = [ordered]@{
        north = FaceObj (Make-UV 0 58 6 6)
        south = FaceObj (Make-UV 56 58 6 6)
        east  = FaceObj (Make-UV 56 58 5 6)
        west  = FaceObj (Make-UV 56 58 5 6)
        up    = FaceObj (Make-UV 56 58 6 5)
        down  = FaceObj (Make-UV 56 58 6 5)
    }
    $els.Add((Make-Elem "intake_pipe" @(6.5, 2.5, 0.5) @(9.5, 5.5, 3.0) $pipeFaces)) | Out-Null
    $els.Add((Make-Elem "intake_flange" @(6.0, 2.0, 1.0) @(10.0, 6.0, 2.0) (BoxFaces 4 4 1 56 58 56 58) -inflate -0.008)) | Out-Null

    # Brass Pressure Gauge Dial on Front-West (X=3..6, Y=5.5..8.5)
    $gaugeFaces = [ordered]@{
        north = FaceObj (Make-UV 8 58 6 6)
        south = FaceObj (Make-UV 42 58 6 6)
        east  = FaceObj (Make-UV 42 58 2 6)
        west  = FaceObj (Make-UV 42 58 2 6)
        up    = FaceObj (Make-UV 42 58 6 2)
        down  = FaceObj (Make-UV 42 58 6 2)
    }
    $els.Add((Make-Elem "pressure_gauge" @(3.0, 5.5, 1.0) @(6.0, 8.5, 2.0) $gaugeFaces)) | Out-Null
    $els.Add((Make-Elem "gauge_stem" @(4.0, 2.5, 1.5) @(5.0, 5.5, 2.0) (BoxFaces 1.0 3.0 0.5 76 36 76 36))) | Out-Null

    # Compact Cyan Status Control Panel on Front-East (X=10.5..13, Y=2.5..5.5)
    $panelFaces = [ordered]@{
        north = FaceObj (Make-UV $panelX 58 5 6)
        south = FaceObj (Make-UV 84 72 5 6)
        east  = FaceObj (Make-UV 84 72 3 6)
        west  = FaceObj (Make-UV 84 72 3 6)
        up    = FaceObj (Make-UV 84 72 5 3)
        down  = FaceObj (Make-UV 84 72 5 3)
    }
    $els.Add((Make-Elem "control_panel" @(10.5, 2.5, 0.5) @(13.0, 5.5, 2.0) $panelFaces -light $panelLight)) | Out-Null

    # Front-East Upper Brass Return Pipe curving into top tank
    $els.Add((Make-Elem "return_pipe_v" @(11.0, 5.5, 2.0) @(12.0, 10.5, 3.0) (BoxFaces 1.0 5.0 1.0 76 36 76 36))) | Out-Null
    $els.Add((Make-Elem "return_pipe_h" @(11.0, 9.5, 2.0) @(12.0, 10.5, 4.0) (BoxFaces 1.0 1.0 2.0 76 36 76 36))) | Out-Null

    # 9. Rear (+Z, South) Riveted Service Hatch Panel
    $els.Add((Make-Elem "rear_hatch" @(5.5, 3.0, 13.0) @(10.5, 8.0, 14.0) (BoxFaces 5.0 5.0 1.0 30 58 84 72))) | Out-Null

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
            "0"      = "tomyen:block/liquid_chiller_atlas"
            particle = "tomyen:block/liquid_chiller_atlas"
        }
        elements       = $els
        display        = $display
    }
}

$mOff = Build-LiquidChiller $false
$mOn  = Build-LiquidChiller $true
Audit-Model $mOff "liquid_chiller_off"
Audit-Model $mOn  "liquid_chiller_on"

[System.IO.File]::WriteAllText((Join-Path $modDir "liquid_chiller_off.json"), ($mOff | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
[System.IO.File]::WriteAllText((Join-Path $modDir "liquid_chiller_on.json"),  ($mOn  | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "Wrote liquid_chiller_off.json and liquid_chiller_on.json"
