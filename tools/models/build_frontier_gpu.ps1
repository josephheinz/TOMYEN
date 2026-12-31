# ==============================================================================
# TOMYEN 3D Model Builder: frontier_core (Frontier AGI Accelerator GPU Card)
#   Ultra-flagship tier above gpu_8gb:
#     gpu_256kb -> gpu_16mb -> gpu_1gb -> gpu_8gb -> frontier_core
#   - Dark-obsidian & brushed-titanium/gold chamfered triple-slot exoskeleton
#   - Twin recessed octagonal cooling fans w/ 3D blade rotors & gold hubs
#   - Central exposed glowing white-cyan->violet Quantum AGI Tensor Core window
#     (light_emission: 15) framed in sculpted gold bezel + 4 copper heatpipes
#   - Full top cyan->violet glowing neural telemetry bar (light_emission: 14)
#   - Dual 16-pin 12VHPWR gold power headers, gold-chevron flow-through backplate
#   - Triple-slot brushed-steel I/O bracket & notched PCIe x16 gold fingers
#
# Strict 2.000 px/voxel (128x128 Mojang Jappa atlas), 0 mixels, 0 violations.
# ==============================================================================
Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TEX_DIR   = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"
$MODEL_DIR = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $TEX_DIR | Out-Null
New-Item -ItemType Directory -Force -Path $MODEL_DIR | Out-Null

function Get-GpuDisplay([double]$guiScale = 0.9, [double]$guiTx = 0.0) {
    return [ordered]@{
        gui = [ordered]@{ rotation = @(22, 145, 0); translation = @($guiTx, 0.5, 0); scale = @($guiScale, $guiScale, $guiScale) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.65, 0.65, 0.65) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.7, 0.7, 0.7) }
        firstperson_lefthand  = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.7, 0.7, 0.7) }
    }
}

function Write-JsonNoBom([string]$path, $obj) {
    $json = $obj | ConvertTo-Json -Depth 12
    $utf8NoBom = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $json, $utf8NoBom)
}

function Fill-Rect($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$hex) {
    $c = HexColor $hex
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

function Rot([string]$axis, [double]$angle, [double[]]$origin) {
    return [ordered]@{ origin = $origin; axis = $axis; angle = $angle }
}

function Add-Box {
    param(
        [System.Collections.ArrayList]$list,
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [int]$px, [int]$py,
        [int]$sidePx = -1, [int]$sidePy = -1,
        [int]$topPx  = -1, [int]$topPy  = -1,
        [int]$southPx = -1, [int]$southPy = -1,
        [int]$westPx  = -1, [int]$westPy  = -1,
        [int]$eastPx  = -1, [int]$eastPy  = -1,
        $rot = $null,
        [int]$light = 0,
        [double]$inflate = 0.0
    )
    $w = $to[0] - $from[0]; $h = $to[1] - $from[1]; $d = $to[2] - $from[2]
    $spx = if ($sidePx -ge 0) { $sidePx } else { $px }
    $spy = if ($sidePy -ge 0) { $sidePy } else { $py }
    $tpx = if ($topPx  -ge 0) { $topPx  } else { $px }
    $tpy = if ($topPy  -ge 0) { $topPy  } else { $py }
    $bpx = if ($southPx -ge 0) { $southPx } else { $px }
    $bpy = if ($southPy -ge 0) { $southPy } else { $py }
    $wpx = if ($westPx  -ge 0) { $westPx  } else { $spx }
    $wpy = if ($westPy  -ge 0) { $westPy  } else { $spy }
    $epx = if ($eastPx  -ge 0) { $eastPx  } else { $spx }
    $epy = if ($eastPy  -ge 0) { $eastPy  } else { $spy }

    $wp = [int][Math]::Round($w * 2); $hp = [int][Math]::Round($h * 2); $dp = [int][Math]::Round($d * 2)
    $faces = [ordered]@{
        north = FaceObj (Make-UV $px  $py  $wp $hp)
        south = FaceObj (Make-UV $bpx $bpy $wp $hp)
        east  = FaceObj (Make-UV $epx $epy $dp $hp)
        west  = FaceObj (Make-UV $wpx $wpy $dp $hp)
        up    = FaceObj (Make-UV $tpx $tpy $wp $dp)
        down  = FaceObj (Make-UV $tpx $tpy $wp $dp)
    }
    [void]$list.Add((Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate))
}

function Paint-GoldFingers($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $pal = @("#5c3f10", "#8f651a", "#c9962a", "#ebc049", "#fae88c")
    $gap = HexColor "#111622"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if (($i % 2) -eq 1 -and $i -lt ($rw - 1)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $gap
            } else {
                $t = 2
                if ($j -eq 0) { $t = 3 }
                elseif ($j -eq ($rh - 1)) { $t = 1 }
                elseif (($i + $j) % 4 -eq 0) { $t = 4 }
                Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $pal[$t])
            }
        }
    }
}

function Paint-FanWell($bmp, [int]$rx, [int]$ry, [int]$size) {
    $cx = ($size - 1) / 2.0
    $cy = ($size - 1) / 2.0
    $rOuter = $size * 0.49
    $rInner = $size * 0.40
    $rHub   = $size * 0.16
    for ($j = 0; $j -lt $size; $j++) {
        for ($i = 0; $i -lt $size; $i++) {
            $dx = $i - $cx; $dy = $j - $cy
            $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
            if ($d -gt $rOuter) { $col = "#1a202d" }
            elseif ($d -gt $rInner) {
                $col = if ($dy -lt 0 -and $dx -lt 0) { "#2d374c" } else { "#0e121a" }
            } elseif ($d -lt $rHub) { $col = "#d9b04e" }
            else {
                $ang = [Math]::Atan2($dy, $dx) + ($d / $rInner) * 0.88
                $wave = [Math]::Sin($ang * 7.0)
                if ($wave -gt 0.35) { $col = "#2b354a" }
                elseif ($wave -gt -0.15) { $col = "#1a202e" }
                else { $col = "#0b0e14" }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $col)
        }
    }
}

function Add-FanBevels {
    param(
        [System.Collections.ArrayList]$list,
        [string]$prefix,
        [double]$x0, [double]$x1,
        [double]$y0, [double]$y1,
        [double]$z0, [double]$z1,
        [int]$px, [int]$py
    )
    $zc = ($z0 + $z1) * 0.5
    Add-Box $list "${prefix}_ch_tl" @($x0, ($y1 - 0.5), $z0) @(($x0 + 1.0), $y1, $z1) $px $py -rot (Rot "z" 45 @(($x0 + 0.5), ($y1 - 0.5), $zc)) -inflate (-0.008)
    Add-Box $list "${prefix}_ch_tr" @(($x1 - 1.0), ($y1 - 0.5), $z0) @($x1, $y1, $z1) $px $py -rot (Rot "z" -45 @(($x1 - 0.5), ($y1 - 0.5), $zc)) -inflate (-0.008)
    Add-Box $list "${prefix}_ch_bl" @($x0, $y0, $z0) @(($x0 + 1.0), ($y0 + 0.5), $z1) $px $py -rot (Rot "z" -45 @(($x0 + 0.5), ($y0 + 0.5), $zc)) -inflate (-0.008)
    Add-Box $list "${prefix}_ch_br" @(($x1 - 1.0), $y0, $z0) @($x1, ($y0 + 0.5), $z1) $px $py -rot (Rot "z" 45 @(($x1 - 0.5), ($y0 + 0.5), $zc)) -inflate (-0.008)
}

function Add-FanRotor {
    param(
        [System.Collections.ArrayList]$list,
        [string]$prefix,
        [double]$cx, [double]$cy,
        [double]$zFront, [double]$zBack,
        [double]$bladeSpan,
        [int]$hubPx, [int]$hubPy,
        [int]$bladePx, [int]$bladePy,
        [double]$tiltBias = 0.0
    )
    $zc = ($zFront + $zBack) * 0.5
    # Chunky gold hexagonal/square spinner hub
    Add-Box $list "${prefix}_hub" @(($cx - 0.5), ($cy - 0.5), ($zFront - 0.02)) @(($cx + 0.5), ($cy + 0.5), $zBack) $hubPx $hubPy -inflate (-0.004)
    # 8-blade look via 2 crossed angled pairs at +22.5 and -22.5 deg (tiny z-offsets avoid z-fighting!)
    Add-Box $list "${prefix}_blade_a" @(($cx - $bladeSpan), ($cy - 0.25), $zFront) @(($cx + $bladeSpan), ($cy + 0.25), $zBack) $bladePx $bladePy -rot (Rot "z" (22.5 + $tiltBias) @($cx, $cy, $zc)) -inflate (-0.012)
    Add-Box $list "${prefix}_blade_b" @(($cx - 0.25), ($cy - $bladeSpan), $zFront) @(($cx + 0.25), ($cy + $bladeSpan), $zBack) $bladePx $bladePy -rot (Rot "z" (22.5 + $tiltBias) @($cx, $cy, $zc)) -inflate (-0.012)
    Add-Box $list "${prefix}_blade_c" @(($cx - $bladeSpan), ($cy - 0.25), $zFront) @(($cx + $bladeSpan), ($cy + 0.25), $zBack) $bladePx $bladePy -rot (Rot "z" (-22.5 + $tiltBias) @($cx, $cy, $zc)) -inflate (-0.024)
    Add-Box $list "${prefix}_blade_d" @(($cx - 0.25), ($cy - $bladeSpan), $zFront) @(($cx + 0.25), ($cy + $bladeSpan), $zBack) $bladePx $bladePy -rot (Rot "z" (-22.5 + $tiltBias) @($cx, $cy, $zc)) -inflate (-0.024)
}

function Audit-AtlasOpacity($model, [string]$atlasPath, [string]$label) {
    $bmp = [System.Drawing.Bitmap]::FromFile($atlasPath)
    $transparentHits = 0
    $oobHits = 0
    foreach ($el in $model.elements) {
        foreach ($dir in @("north","south","east","west","up","down")) {
            $face = $el.faces[$dir]
            if (-not $face) { continue }
            $uv = $face.uv
            $x0 = [int][Math]::Round($uv[0] * 8.0)
            $y0 = [int][Math]::Round($uv[1] * 8.0)
            $x1 = [int][Math]::Round($uv[2] * 8.0)
            $y1 = [int][Math]::Round($uv[3] * 8.0)
            if ($x0 -lt 0 -or $y0 -lt 0 -or $x1 -gt $bmp.Width -or $y1 -gt $bmp.Height) {
                Write-Host "  ATLAS OOB [$label] $($el.name).$dir : ($x0,$y0)..($x1,$y1)" -ForegroundColor Red
                $oobHits++
                continue
            }
            $miss = 0
            for ($yy = $y0; $yy -lt $y1; $yy++) {
                for ($xx = $x0; $xx -lt $x1; $xx++) {
                    if ($bmp.GetPixel($xx, $yy).A -lt 255) { $miss++ }
                }
            }
            if ($miss -gt 0) {
                Write-Host "  ATLAS TRANSPARENT [$label] $($el.name).$dir : ($x0,$y0)..($x1,$y1) has $miss empty px" -ForegroundColor Red
                $transparentHits++
            }
        }
    }
    $bmp.Dispose()
    if ($oobHits -gt 0 -or $transparentHits -gt 0) {
        throw "Atlas opacity audit failed for $label (OOB=$oobHits, transparent=$transparentHits)!"
    }
    Write-Host "ATLAS OK [$label]: 0 OOB, 0 transparent UV pixels." -ForegroundColor Green
}

# ==============================================================================
# PAINT 128x128 MOJANG JAPPA ATLAS (STRICT 2.000 px/voxel)
# ==============================================================================
Write-Host "`nBuilding frontier_core (Frontier AGI Accelerator GPU)..." -ForegroundColor Cyan
$bmp = New-Atlas 128 128

$palObsidian = @("#0f121a", "#171c29", "#22293b", "#313b54", "#445170")
$palTitanium = @("#2c3445", "#3d485e", "#52607a", "#6e7f9e", "#91a4c4")
$palGold     = @("#664714", "#996d20", "#cc9933", "#edc258", "#fff09c")
$palCopper   = @("#522618", "#7d3d28", "#ab593b", "#d47c55", "#f0aa80")
$palSteel    = @("#454d59", "#606a7a", "#7f8b9e", "#a2aec2", "#c7d2e3")
$palChipDark = @("#12151c", "#1d222e", "#2b3242", "#3c465c", "#505d78")

# (0,0)  28x14: Armored dark-obsidian backplate w/ gold chevrons, cyan/violet nodes & flow-through vents
Paint-JappaPlate $bmp 0 0 28 14 $palObsidian -seed 19 -rivets $true -panelSeam $true -softBevel $true
# Gold diagonal twin chevron emblem across center-left
for ($k = 0; $k -lt 6; $k++) {
    Set-Px $bmp (3 + $k) (2 + $k) (HexColor "#cc9933")
    Set-Px $bmp (4 + $k) (2 + $k) (HexColor "#edc258")
    Set-Px $bmp (3 + $k) (11 - $k) (HexColor "#996d20")
    Set-Px $bmp (4 + $k) (11 - $k) (HexColor "#cc9933")
}
# Quantum neural busbar micro-node cluster on center of backplate
Set-Px $bmp 12 5 (HexColor "#61f5ff"); Set-Px $bmp 13 5 (HexColor "#9c6bff")
Set-Px $bmp 12 7 (HexColor "#9c6bff"); Set-Px $bmp 13 7 (HexColor "#61f5ff")
Set-Px $bmp 14 6 (HexColor "#e8ffff")
# Subtle gold frame ticks
Fill-Rect $bmp 1 1 26 1 "#996d20"
Fill-Rect $bmp 1 12 26 1 "#664714"
# Right-side flow-through exhaust louver cutout revealing copper fin shadows
for ($j = 2; $j -lt 11; $j += 2) {
    for ($i = 19; $i -lt 25; $i++) {
        Set-Px $bmp $i $j (HexColor "#0a0d14")
        Set-Px $bmp $i ($j + 1) (HexColor "#522618")
    }
}

# (30,0) 28x14: Dark-obsidian PCB core w/ gold & cyan-violet quantum bus traces
Paint-JappaPlate $bmp 30 0 28 14 $palObsidian -seed 27 -softBevel $true -diagSheen $false
for ($row = 2; $row -lt 12; $row += 3) {
    $tc = if ($row -eq 5) { "#4ad8e0" } elseif ($row -eq 8) { "#8c61e8" } else { "#b58b36" }
    for ($i = 32; $i -lt 56; $i++) {
        if ($i % 7 -eq 0) { continue }
        Set-Px $bmp $i $row (HexColor $tc)
    }
    Set-Px $bmp 32 $row (HexColor "#fff09c")
    Set-Px $bmp 55 $row (HexColor "#fff09c")
}

# (60,0) 28x14: Long crown/bottom obsidian exoskeleton rail w/ crisp gold edge trim
Paint-JappaPlate $bmp 60 0 28 14 $palObsidian -seed 31 -rivets $true -softBevel $true
for ($i = 60; $i -lt 88; $i++) {
    Set-Px $bmp $i 0 (HexColor "#edc258")
    Set-Px $bmp $i 1 (HexColor "#cc9933")
}
# Subtle titanium highlight rivets along mid rail
for ($i = 63; $i -lt 86; $i += 6) {
    Set-Px $bmp $i 3 (HexColor "#6e7f9e")
}

# (90,0) 28x14: Exposed copper vapor-chamber vertical fin louvers
Paint-Vents $bmp 90 0 28 14 $palCopper $false

# (0,16) 16x4: PCIe x16 gold edge fingers
Paint-GoldFingers $bmp 0 16 16 4

# (20,16) 20x4: Full-length Cyan -> Electric Blue -> Violet Neural Telemetry Light Bar (light 14)
for ($j = 0; $j -lt 4; $j++) {
    for ($i = 0; $i -lt 20; $i++) {
        $t = $i / 19.0
        $col = if     ($t -lt 0.20) { "#87ffff" }
               elseif ($t -lt 0.38) { "#3de8f5" }
               elseif ($t -lt 0.56) { "#49b8ff" }
               elseif ($t -lt 0.74) { "#7d7aff" }
               elseif ($t -lt 0.88) { "#b85cff" }
               else                 { "#e885ff" }
        # Specular pulse tick across top edge
        if ($j -eq 0 -and ($i % 5 -eq 0 -or $i -eq 1)) { $col = "#f5feff" }
        if ($j -eq 3) { $col = if ($t -lt 0.5) { "#1fa4bd" } else { "#7730c9" } }
        Set-Px $bmp (20 + $i) (16 + $j) (HexColor $col)
    }
}

# (44,16) 4x4: Central Quantum AGI Tensor Core die window (2.0x2.0 -> 4x4 px, light 15!)
# White-hot cyan center fading outward to electric cyan & violet corners + gold reticle glint
$coreGrid = @(
    @("#a855ff", "#49e8ff", "#49e8ff", "#c466ff"),
    @("#3ef0ff", "#e8ffff", "#ffffff", "#75b5ff"),
    @("#49c8ff", "#ffffff", "#e3fbff", "#a46bff"),
    @("#9159ff", "#42d8f5", "#6a88ff", "#d473ff")
)
for ($j = 0; $j -lt 4; $j++) {
    for ($i = 0; $i -lt 4; $i++) {
        Set-Px $bmp (44 + $i) (16 + $j) (HexColor $coreGrid[$j][$i])
    }
}

# (50,16) 6x6: Quantum AGI core substrate halo behind die (3.0x3.0 -> 6x6 px, light 12)
for ($j = 0; $j -lt 6; $j++) {
    for ($i = 0; $i -lt 6; $i++) {
        $edge = ($i -eq 0 -or $j -eq 0 -or $i -eq 5 -or $j -eq 5)
        $corner = (($i -eq 0 -or $i -eq 5) -and ($j -eq 0 -or $j -eq 5))
        $col = if ($corner) { "#40217a" }
               elseif ($edge) { if (($i + $j) % 2 -eq 0) { "#1f6e8c" } else { "#6b38b8" } }
               else { "#6ef7ff" }
        Set-Px $bmp (50 + $i) (16 + $j) (HexColor $col)
    }
}

# (60,16) 8x8: Recessed dark axial fan well cavity (4.0x4.0 -> 8x8 px)
Paint-FanWell $bmp 60 16 8

# (70,16) 8x8: Gleaming brushed-gold fan hub spinner badge w/ concentric bevel
Paint-JappaPlate $bmp 70 16 8 8 $palGold -seed 41 -softBevel $true -diagSheen $true
Set-Px $bmp 70 16 (HexColor "#fff5b8")
Set-Px $bmp 71 17 (HexColor "#cc9933")

# (80,16) 12x12: Dual 16-pin 12VHPWR connector TOP face w/ recessed gold pins
Paint-JappaPlate $bmp 80 16 12 12 $palChipDark -seed 53 -softBevel $true
# Matte-black socket cavity in top-left 3x3 (for 1.5x1.5 top face!)
Fill-Rect $bmp 80 16 3 3 "#11141c"
Set-Px $bmp 80 16 (HexColor "#cc9933"); Set-Px $bmp 82 16 (HexColor "#cc9933")
Set-Px $bmp 80 18 (HexColor "#996d20"); Set-Px $bmp 82 18 (HexColor "#996d20")
# (84,16) clean dark-obsidian casing for power header sides (no checkerboard!)
Paint-JappaPlate $bmp 84 20 8 8 $palChipDark -seed 59 -softBevel $true

# (96,16) 20x18: Triple-slot brushed-steel I/O bracket w/ 3 DP/HDMI cutouts & copper-backed exhaust grille
Paint-JappaPlate $bmp 96 16 20 18 $palSteel -seed 61 -softBevel $true
# Exhaust louver column on right half of west face (x=96..104 is 9px wide = 4.5 voxels)
for ($j = 2; $j -lt 13; $j += 2) {
    for ($i = 5; $i -lt 8; $i++) {
        Set-Px $bmp (96 + $i) (16 + $j) (HexColor "#141821")
        Set-Px $bmp (96 + $i) (16 + $j + 1) (HexColor "#8f4e32")
    }
}
# 3 DisplayPort/HDMI ports on left column of west face
foreach ($py in @(3, 7, 11)) {
    Fill-Rect $bmp 97 (16 + $py) 3 2 "#0f121a"
    Set-Px $bmp 97 (16 + $py) (HexColor "#343b4a")
}
# Screw notches
Set-Px $bmp 100 17 (HexColor "#2c3445")
Set-Px $bmp 100 32 (HexColor "#2c3445")

# (0,38) 28x16: Sleek dark-obsidian chamfered exoskeleton plate w/ titanium edge highlights
Paint-JappaPlate $bmp 0 38 28 16 $palObsidian -seed 71 -rivets $true -softBevel $true
# Subtle cool steel top-edge sheen
for ($i = 1; $i -lt 27; $i += 2) { Set-Px $bmp $i 38 (HexColor "#52607a") }

# (30,38) 28x16: Brushed-gold chamfered armor trim plate w/ gleaming diagonal highlight
Paint-JappaPlate $bmp 30 38 28 16 $palGold -seed 77 -softBevel $true -diagSheen $true

# (60,38) 28x16: Smooth warm copper vapor-chamber heatpipe metal
Paint-JappaPlate $bmp 60 38 28 16 $palCopper -seed 83 -softBevel $true -diagSheen $true

# (90,38) 28x16: Brushed cool-titanium fan blade plate (distinct from dark obsidian housing!)
Paint-JappaPlate $bmp 90 38 28 16 $palTitanium -seed 89 -softBevel $true -diagSheen $true

# (0,58) 16x8: Bright glowing cyan/violet micro-LED indicator pips (light 15)
Paint-GlowCore $bmp 0 58 8 8 @("#25b8d9", "#4ae8ff", "#8efaff", "#ccfbff", "#ffffff")
Paint-GlowCore $bmp 8 58 8 8 @("#7538e0", "#a663ff", "#cf99ff", "#ebd1ff", "#ffffff")
# (20,58) 20x18: Clean brushed-steel smooth face for I/O bracket sides/top lip (no port holes on top!)
Paint-JappaPlate $bmp 20 58 20 18 $palSteel -seed 63 -softBevel $true -diagSheen $true

$bmp.Save("$TEX_DIR\frontier_core_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()

# ==============================================================================
# BUILD SCULPTED 3D GEOMETRY (EXACT 0.5-VOXEL DIMS, 0 Z-FIGHT, 0 VIOLATIONS)
# ==============================================================================
$el = New-Object System.Collections.ArrayList

# 1. PCB core + massive armored gold-chevron flow-through backplate
Add-Box $el "pcb_core"          @(1.5, 4.5, 7.5) @(15.0, 11.0, 8.5) 30 0
Add-Box $el "armored_backplate" @(1.5, 4.5, 8.5) @(15.0, 11.0, 9.5) 0 0 -southPx 0 -southPy 0 -sidePx 60 -sidePy 0 -topPx 60 -topPy 0

# 2. Copper vapor-chamber internal fin core + exposed copper tail exhaust stack
Add-Box $el "vapor_chamber"    @(1.5, 5.0, 6.0) @(15.0, 10.5, 7.5) 90 0
Add-Box $el "copper_tail_fins" @(15.0, 5.0, 6.0) @(15.5, 10.5, 8.5) 90 0
Add-Box $el "copper_top_fins"  @(2.5, 11.0, 6.0) @(10.5, 11.5, 7.0) 90 0

# 3. PCIe x16 notched gold edge connector fingers
Add-Box $el "pcie_main" @(2.5, 3.5, 7.5) @(9.5, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
Add-Box $el "pcie_key"  @(10.0, 3.5, 7.5) @(11.5, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16

# 4. Heavy triple-slot brushed-steel I/O bracket + top mounting lip (ports ONLY on west face!)
Add-Box $el "io_bracket" @(0.5, 3.0, 5.0) @(1.5, 11.5, 9.5) 20 58 -westPx 96 -westPy 16 -eastPx 20 -eastPy 58 -sidePx 20 -sidePy 58 -topPx 20 -topPy 58
Add-Box $el "io_top_lip" @(0.0, 11.5, 5.0) @(1.5, 12.0, 9.5) 20 58 -westPx 20 -westPy 58 -topPx 20 -topPy 58

# 5. Sleek dark-obsidian chamfered exoskeleton shroud
#    Twin 4.0x4.0 fan bays at x=2.0..6.0 and x=11.0..15.0 (centers x=4.0 and x=13.0, y=8.0)
#    Central Quantum AGI Tensor Core bay at x=6.5..10.5, y=6.0..10.0 (center x=8.5, y=8.0)
Add-Box $el "exo_crown"    @(1.5, 10.0, 4.5) @(15.5, 11.0, 7.5) 60 0 -topPx 0 -topPy 38
Add-Box $el "exo_bot"      @(1.5, 4.5, 4.5)  @(15.5, 6.0, 6.5)  60 0 -topPx 0 -topPy 38
Add-Box $el "exo_left"     @(1.5, 6.0, 4.5)  @(2.0, 10.0, 6.0)  0 38
Add-Box $el "exo_right"    @(15.0, 6.0, 4.5) @(15.5, 10.0, 6.0) 0 38
# Inner sculpted bridge pillars flanking the central Quantum Core window (leaving recessed core bay x=6.5..10.5!)
Add-Box $el "exo_pillar_l" @(6.0, 6.0, 4.5)  @(6.5, 10.0, 6.0)  0 38
Add-Box $el "exo_pillar_r" @(10.5, 6.0, 4.5) @(11.0, 10.0, 6.0) 0 38

# 6. Tucked +-45 deg chamfered outer exoskeleton corners + matching outer gold corner bevel trims!
Add-Box $el "ch_tl" @(1.5, 10.0, 4.5) @(2.5, 11.0, 5.5) 0 38 -rot (Rot "z" 45 @(2.0, 10.0, 5.0)) -inflate (-0.008)
Add-Box $el "ch_tr" @(14.5, 10.0, 4.5) @(15.5, 11.0, 5.5) 0 38 -rot (Rot "z" -45 @(15.0, 10.0, 5.0)) -inflate (-0.008)
Add-Box $el "ch_bl" @(1.5, 4.5, 4.5) @(2.5, 5.5, 5.5) 0 38 -rot (Rot "z" -45 @(2.0, 5.5, 5.0)) -inflate (-0.008)
Add-Box $el "ch_br" @(14.5, 4.5, 4.5) @(15.5, 5.5, 5.5) 0 38 -rot (Rot "z" 45 @(15.0, 5.5, 5.0)) -inflate (-0.008)

# 7. Proud brushed-gold exoskeleton armor rails framing the dual fans (pinched-waist silhouette like concept!)
Add-Box $el "gold_brow_l"     @(2.0, 10.5, 4.0) @(6.0, 11.0, 4.5)  30 38
Add-Box $el "gold_brow_mid"   @(6.5, 10.0, 4.0) @(10.5, 10.5, 4.5) 30 38
Add-Box $el "gold_brow_r"     @(11.0, 10.5, 4.0) @(15.0, 11.0, 4.5) 30 38
Add-Box $el "gold_bot_l"      @(2.0, 4.5, 4.0)  @(6.0, 5.0, 4.5)   30 38
Add-Box $el "gold_bot_mid"    @(6.5, 5.0, 4.0)  @(10.5, 5.5, 4.5)  30 38
Add-Box $el "gold_bot_r"      @(11.0, 4.5, 4.0) @(15.0, 5.0, 4.5)  30 38
# Vertical gold outer framing strips beside the fans (closed cleanly y=5.0..10.5!)
Add-Box $el "gold_side_l"     @(1.5, 5.0, 4.0)  @(2.0, 10.5, 4.5)  30 38
Add-Box $el "gold_side_r"     @(15.0, 5.0, 4.0) @(15.5, 10.5, 4.5) 30 38
# Diagonal gold collar bevels linking outer brow/bot into pinched center bridge (zero overlap z-fight!)
Add-Box $el "gold_pinch_tl" @(5.5, 10.0, 4.0) @(6.5, 10.5, 4.5) 30 38 -rot (Rot "z" -22.5 @(6.0, 10.25, 4.25)) -inflate (-0.016)
Add-Box $el "gold_pinch_tr" @(10.5, 10.0, 4.0) @(11.5, 10.5, 4.5) 30 38 -rot (Rot "z" 22.5 @(11.0, 10.25, 4.25)) -inflate (-0.016)
Add-Box $el "gold_pinch_bl" @(5.5, 5.0, 4.0)  @(6.5, 5.5, 4.5)  30 38 -rot (Rot "z" 22.5 @(6.0, 5.25, 4.25)) -inflate (-0.016)
Add-Box $el "gold_pinch_br" @(10.5, 5.0, 4.0) @(11.5, 5.5, 4.5) 30 38 -rot (Rot "z" -22.5 @(11.0, 5.25, 4.25)) -inflate (-0.016)
# Top rear gold armor spine arch running along backplate crown
Add-Box $el "gold_top_arch"   @(2.0, 11.0, 7.5) @(10.5, 11.5, 8.5) 30 38

# 8. Twin Recessed Octagonal Cooling Fans (4.0x4.0 each!) w/ sculpted 8-blade titanium rotors & gold hubs
Add-Box $el "fan_l_well" @(2.0, 6.0, 5.5)  @(6.0, 10.0, 6.0)  60 16
Add-Box $el "fan_r_well" @(11.0, 6.0, 5.5) @(15.0, 10.0, 6.0) 60 16
Add-FanBevels $el "fan_l" 2.0 6.0 6.0 10.0 4.5 5.0 0 38
Add-FanBevels $el "fan_r" 11.0 15.0 6.0 10.0 4.5 5.0 0 38
Add-FanRotor $el "fan_l_rotor" 4.0  8.0 5.0 5.5 1.5 70 16 90 38 0
Add-FanRotor $el "fan_r_rotor" 13.0 8.0 5.0 5.5 1.5 70 16 90 38 22.5

# 9. SHOWSTOPPER CENTERPIECE: Central Exposed Quantum AGI Tensor Core Window (x=7.0..10.0, y=6.5..9.5)
# Glowing die substrate backing (3.0x3.0 -> 6x6 px, light_emission: 12)
Add-Box $el "agi_core_halo" @(7.0, 6.5, 5.5) @(10.0, 9.5, 6.0) 50 16 -light 12
# Pure white-cyan->violet glowing quantum crystal die (2.0x2.0 -> 4x4 px, light_emission: 15!)
Add-Box $el "agi_core_die"  @(7.5, 7.0, 5.0) @(9.5, 9.0, 5.5)  44 16 -light 15
# Sculpted 4-sided brushed-gold window bezel framing the quantum die (z=4.0..5.0)
Add-Box $el "core_bezel_t" @(7.0, 9.0, 4.0) @(10.0, 9.5, 5.0) 30 38
Add-Box $el "core_bezel_b" @(7.0, 6.5, 4.0) @(10.0, 7.0, 5.0) 30 38
Add-Box $el "core_bezel_l" @(7.0, 7.0, 4.0) @(7.5, 9.0, 5.0)  30 38
Add-Box $el "core_bezel_r" @(9.5, 7.0, 4.0) @(10.0, 9.0, 5.0) 30 38
# 4 subtle +-45 deg chamfered corner tabs on the core bezel
Add-Box $el "core_ch_tl" @(7.0, 9.0, 4.0) @(7.5, 9.5, 4.5) 30 38 -rot (Rot "z" 45 @(7.25, 9.25, 4.25)) -inflate (-0.008)
Add-Box $el "core_ch_tr" @(9.5, 9.0, 4.0) @(10.0, 9.5, 4.5) 30 38 -rot (Rot "z" -45 @(9.75, 9.25, 4.25)) -inflate (-0.008)
Add-Box $el "core_ch_bl" @(7.0, 6.5, 4.0) @(7.5, 7.0, 4.5) 30 38 -rot (Rot "z" -45 @(7.25, 6.75, 4.25)) -inflate (-0.008)
Add-Box $el "core_ch_br" @(9.5, 6.5, 4.0) @(10.0, 7.0, 4.5) 30 38 -rot (Rot "z" 45 @(9.75, 6.75, 4.25)) -inflate (-0.008)

# 10. Copper vapor-chamber heatpipes feeding into the Quantum AGI core (zero pillar overlap!)
Add-Box $el "pipe_tl" @(6.5, 9.0, 4.5) @(7.0, 9.5, 5.0)   60 38
Add-Box $el "pipe_tr" @(10.0, 9.0, 4.5) @(10.5, 9.5, 5.0) 60 38
Add-Box $el "pipe_bl" @(6.5, 6.5, 4.5) @(7.0, 7.0, 5.0)   60 38
Add-Box $el "pipe_br" @(10.0, 6.5, 4.5) @(10.5, 7.0, 5.0) 60 38
# Lower outer copper heatpipe rails beneath vapor chamber
Add-Box $el "copper_bot_pipe_1" @(2.5, 4.0, 6.0) @(14.5, 4.5, 6.5) 60 38
Add-Box $el "copper_bot_pipe_2" @(3.0, 4.0, 6.5) @(14.0, 4.5, 7.0) 60 38
# Vertical gold busbar traces linking core top/bottom to the bridge rails
Add-Box $el "busbar_t1" @(7.5, 9.5, 4.5) @(8.0, 10.0, 5.0) 30 38
Add-Box $el "busbar_t2" @(9.0, 9.5, 4.5) @(9.5, 10.0, 5.0) 30 38
Add-Box $el "busbar_b1" @(7.5, 6.0, 4.5) @(8.0, 6.5, 5.0)  30 38
Add-Box $el "busbar_b2" @(9.0, 6.0, 4.5) @(9.5, 6.5, 5.0)  30 38
# Inner central recessed obsidian heatplate backing behind the core pipes
Add-Box $el "core_bay_back" @(6.5, 6.0, 5.5) @(7.0, 10.0, 6.0)  0 38
Add-Box $el "core_bay_back_r" @(10.0, 6.0, 5.5) @(10.5, 10.0, 6.0) 0 38
Add-Box $el "core_bay_top" @(7.0, 9.5, 5.5) @(10.0, 10.0, 6.0) 0 38
Add-Box $el "core_bay_bot" @(7.0, 6.0, 5.5) @(10.0, 6.5, 6.0) 0 38

# 11. Full top cyan->violet glowing neural telemetry bar (light_emission: 14) + luminous quantum pips!
Add-Box $el "telemetry_bar"   @(3.0, 11.0, 4.5) @(13.0, 11.5, 5.5) 20 16 -light 14
Add-Box $el "telem_pip_l"     @(6.0, 9.5, 4.0)  @(6.5, 10.0, 4.5)  0 58  -light 15
Add-Box $el "telem_pip_r"     @(10.5, 9.5, 4.0) @(11.0, 10.0, 4.5) 8 58  -light 15
Add-Box $el "telem_pip_bl"    @(6.0, 6.0, 4.0)  @(6.5, 6.5, 4.5)   0 58  -light 15
Add-Box $el "telem_pip_br"    @(10.5, 6.0, 4.0) @(11.0, 6.5, 4.5)  8 58  -light 15

# 12. Dual 16-pin 12VHPWR power headers on top-rear edge (matte-black sides, gold-pinned sockets on top!)
Add-Box $el "power_16pin_1" @(11.0, 11.0, 7.0) @(12.5, 12.0, 8.5) 84 20 -southPx 84 -southPy 20 -sidePx 84 -sidePy 20 -topPx 80 -topPy 16
Add-Box $el "power_16pin_2" @(13.0, 11.0, 7.0) @(14.5, 12.0, 8.5) 84 20 -southPx 84 -southPy 20 -sidePx 84 -sidePy 20 -topPx 80 -topPy 16

$model = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul - Frontier AGI Accelerator GPU"
    textures = [ordered]@{ "0" = "tomyen:item/frontier_core_atlas"; particle = "tomyen:item/frontier_core_atlas" }
    elements = $el
    display = Get-GpuDisplay 0.9 0.0
}

Audit-Model $model "frontier_core"
Audit-AtlasOpacity $model "$TEX_DIR\frontier_core_atlas.png" "frontier_core"
Write-JsonNoBom "$MODEL_DIR\frontier_core.json" $model
Write-Host "Wrote $MODEL_DIR\frontier_core.json & $TEX_DIR\frontier_core_atlas.png" -ForegroundColor Green
