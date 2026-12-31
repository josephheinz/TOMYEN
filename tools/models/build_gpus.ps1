# ==============================================================================
# TOMYEN 3D Model Builder: GPU Item Family (5 Models)
#   1. gpu_256kb  - Vintage 1980s retro green PCB graphics card
#   2. gpu_16mb   - 1990s/2000s dark-teal/slate PCB GPU w/ circular copper blower
#   3. gpu_1gb    - Dual-fan gunmetal/red industrial GPU w/ cyan logo (light 10)
#   4. gpu_8gb    - Triple-fan slate/gold AI accelerator w/ telemetry bar (light 14)
#   5. fried_gpu  - Scorched warped GPU w/ tilted shroud & ember cracks (light 10)
#
# Strict 2.000 px/voxel (128x128 Mojang Jappa atlas per item), 0 mixels, 0 violations.
# ==============================================================================
Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TEX_DIR   = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"
$MODEL_DIR = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $TEX_DIR | Out-Null
New-Item -ItemType Directory -Force -Path $MODEL_DIR | Out-Null

# Shared display transforms matching before/models/item/*.json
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

function Box-Faces($w, $h, $d, [int]$px, [int]$py, [int]$sidePx=$px, [int]$sidePy=$py, [int]$topPx=$px, [int]$topPy=$py) {
    $wp = [int][Math]::Round($w * 2); $hp = [int][Math]::Round($h * 2); $dp = [int][Math]::Round($d * 2)
    return [ordered]@{
        north = FaceObj (Make-UV $px $py $wp $hp)
        south = FaceObj (Make-UV $px $py $wp $hp)
        east  = FaceObj (Make-UV $sidePx $sidePy $dp $hp)
        west  = FaceObj (Make-UV $sidePx $sidePy $dp $hp)
        up    = FaceObj (Make-UV $topPx $topPy $wp $dp)
        down  = FaceObj (Make-UV $topPx $topPy $wp $dp)
    }
}

# Build an axis-aligned box element with exact UV sizing from a single (or multi) atlas region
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

function Rot([string]$axis, [double]$angle, [double[]]$origin) {
    return [ordered]@{ origin = $origin; axis = $axis; angle = $angle }
}

# Paint a crisp gold PCB edge connector strip (vertical gold fingers with dark grooves)
function Paint-GoldFingers($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$scorched = $false) {
    $pal = if ($scorched) { @("#2b1e10", "#4d3518", "#785322", "#9e6e2e", "#bd8a40") } else { @("#5c3f10", "#8f651a", "#c9962a", "#ebc049", "#fae078") }
    $gap = if ($scorched) { HexColor "#141112" } else { HexColor "#182e22" }
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if (($i % 2) -eq 1 -and $i -lt ($rw - 1)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $gap
            } else {
                $t = 2
                if ($j -eq 0) { $t = 3 }
                elseif ($j -eq ($rh - 1)) { $t = 1 }
                elseif (($i + $j) % 4 -eq 0) { $t = 4 }
                if ($scorched -and (Hash2D $i $j 91) -gt 0.65) { $t = 0 }
                Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $pal[$t])
            }
        }
    }
}

# Paint a crisp circular recessed fan cavity texture with curved dark blades + rim
function Paint-FanWell($bmp, [int]$rx, [int]$ry, [int]$size, [string]$rimHex = "#3d4654", [string]$bladeDark = "#12161d", [string]$bladeMid = "#222936", [string]$bladeHi = "#343e52", [string]$hubHex = "#525e73", [bool]$scorched = $false) {
    $cx = ($size - 1) / 2.0
    $cy = ($size - 1) / 2.0
    $rOuter = $size * 0.49
    $rInner = $size * 0.41
    $rHub   = $size * 0.16
    for ($j = 0; $j -lt $size; $j++) {
        for ($i = 0; $i -lt $size; $i++) {
            $dx = $i - $cx; $dy = $j - $cy
            $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
            if ($d -gt $rOuter) {
                $col = $rimHex
            } elseif ($d -gt $rInner) {
                $ang = [Math]::Atan2($dy, $dx)
                $col = if ($dy -lt 0 -and $dx -lt 0) { $bladeHi } else { "#1a1f29" }
            } elseif ($d -lt $rHub) {
                $col = $hubHex
            } else {
                $ang = [Math]::Atan2($dy, $dx) + ($d / $rInner) * 0.85
                $wave = [Math]::Sin($ang * 7.0)
                if ($wave -gt 0.35) { $col = $bladeHi }
                elseif ($wave -gt -0.15) { $col = $bladeMid }
                else { $col = $bladeDark }
            }
            if ($scorched -and (SmoothHash $i $j 71) -gt 0.68) {
                $col = "#141112"
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $col)
        }
    }
}

# Paint detailed PCB with copper bus traces, solder vias, and silkscreen markings
function Paint-PCB($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [string]$traceHex, [string]$viaHex, [int]$seed = 10, [bool]$scorch = $false) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $pal -seed $seed -softBevel $true -diagSheen $false
    $cTrace = HexColor $traceHex
    $cVia   = HexColor $viaHex
    # Horizontal parallel bus traces
    for ($row = 2; $row -lt ($rh - 2); $row += 3) {
        $start = 1 + ($row % 2)
        $end = $rw - 2
        for ($i = $start; $i -lt $end; $i++) {
            if (($i -eq ($row * 2) % ($rw - 3) + 1)) { continue }
            Set-Px $bmp ($rx + $i) ($ry + $row) $cTrace
        }
        Set-Px $bmp ($rx + $start) ($ry + $row) $cVia
        Set-Px $bmp ($rx + $end - 1) ($ry + $row) $cVia
    }
    # Diagonal routing trace
    for ($k = 1; $k -lt [Math]::Min($rw - 2, $rh - 2); $k++) {
        if ($k % 4 -ne 0) {
            Set-Px $bmp ($rx + 2 + $k) ($ry + $rh - 2 - $k) $cTrace
        }
    }
    # Silkscreen corner dots & tick marks
    for ($i = 2; $i -lt ($rw - 2); $i += 4) {
        Set-Px $bmp ($rx + $i) ($ry + 1) $cVia
    }
    if ($scorch) {
        # Charred blast crater + ash halo
        $cx = $rw * 0.56; $cy = $rh * 0.48
        for ($j = 0; $j -lt $rh; $j++) {
            for ($i = 0; $i -lt $rw; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                $n = (SmoothHash $i $j ($seed + 55)) * 1.4
                if ($d + $n -lt 3.8) { Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor "#100e10") }
                elseif ($d + $n -lt 5.6) { Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor "#241d1c") }
                elseif ($d + $n -lt 7.2) { Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor "#382c26") }
            }
        }
    }
}

# Paint a realistic I/O bracket west face with Display/VGA/DVI/exhaust details
function Paint-IOBracket($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [bool]$ventTop = $true) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $pal -seed 29 -softBevel $true
    if ($ventTop -and $rw -ge 4 -and $rh -ge 10) {
        for ($j = 2; $j -lt [int]($rh * 0.45); $j += 2) {
            for ($i = 1; $i -lt ($rw - 1); $i++) {
                Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $pal[0])
            }
        }
    }
    # Lower mounting screw notches
    Set-Px $bmp ($rx + [int]($rw / 2)) ($ry + 1) (HexColor $pal[0])
    Set-Px $bmp ($rx + [int]($rw / 2)) ($ry + $rh - 2) (HexColor $pal[0])
}

# Helper to add 4x 45-deg octagonal corner bevels around a recessed fan opening
function Add-FanBevels {
    param(
        [System.Collections.ArrayList]$list,
        [string]$prefix,
        [double]$x0, [double]$x1,
        [double]$y0, [double]$y1,
        [double]$z0, [double]$z1,
        [int]$px, [int]$py,
        [double]$barW = 1.0, [double]$barH = 0.5
    )
    $zc = ($z0 + $z1) * 0.5
    # Top-left corner diagonal
    Add-Box $list "${prefix}_ch_tl" @($x0, ($y1 - 0.5), $z0) @(($x0 + 1.0), $y1, $z1) $px $py -rot (Rot "z" 45 @(($x0 + 0.5), ($y1 - 0.5), $zc)) -inflate (-0.008)
    # Top-right corner diagonal
    Add-Box $list "${prefix}_ch_tr" @(($x1 - 1.0), ($y1 - 0.5), $z0) @($x1, $y1, $z1) $px $py -rot (Rot "z" -45 @(($x1 - 0.5), ($y1 - 0.5), $zc)) -inflate (-0.008)
    # Bottom-left corner diagonal
    Add-Box $list "${prefix}_ch_bl" @($x0, $y0, $z0) @(($x0 + 1.0), ($y0 + 0.5), $z1) $px $py -rot (Rot "z" -45 @(($x0 + 0.5), ($y0 + 0.5), $zc)) -inflate (-0.008)
    # Bottom-right corner diagonal
    Add-Box $list "${prefix}_ch_br" @(($x1 - 1.0), $y0, $z0) @($x1, ($y0 + 0.5), $z1) $px $py -rot (Rot "z" 45 @(($x1 - 0.5), ($y0 + 0.5), $zc)) -inflate (-0.008)
}

# Helper to add 3D angled fan hub + 4 fan blades inside a recessed bay
function Add-FanRotor {
    param(
        [System.Collections.ArrayList]$list,
        [string]$prefix,
        [double]$cx, [double]$cy,
        [double]$zFront, [double]$zBack,
        [double]$bladeSpan = 1.5,
        [int]$hubPx, [int]$hubPy,
        [int]$bladePx, [int]$bladePy,
        [double]$tiltBias = 0.0
    )
    $zc = ($zFront + $zBack) * 0.5
    # Central hub (1.0 x 1.0 x d)
    Add-Box $list "${prefix}_hub" @(($cx - 0.5), ($cy - 0.5), $zFront) @(($cx + 0.5), ($cy + 0.5), $zBack) $hubPx $hubPy -inflate (-0.008)
    # 2 crossed angled blade bars rotated +22.5 around Z
    Add-Box $list "${prefix}_blade_a" @(($cx - $bladeSpan), ($cy - 0.25), $zFront) @(($cx + $bladeSpan), ($cy + 0.25), $zBack) $bladePx $bladePy -rot (Rot "z" (22.5 + $tiltBias) @($cx, $cy, $zc)) -inflate (-0.012)
    Add-Box $list "${prefix}_blade_b" @(($cx - 0.25), ($cy - $bladeSpan), $zFront) @(($cx + 0.25), ($cy + $bladeSpan), $zBack) $bladePx $bladePy -rot (Rot "z" (22.5 + $tiltBias) @($cx, $cy, $zc)) -inflate (-0.012)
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
# MODEL 1: gpu_256kb (Vintage 1980s Retro Green PCB Graphics Card)
# ==============================================================================
Write-Host "`nBuilding gpu_256kb..." -ForegroundColor Cyan
$b1 = New-Atlas 128 128

$palPcbGreen = @("#123020", "#1c4a31", "#286b46", "#398a5b", "#5aad7c")
$palDipChip  = @("#181b21", "#252933", "#343a47", "#485061", "#5e687d")
$palAlum     = @("#5d6675", "#7c8799", "#9ea9bd", "#c2cde0", "#e3ebf7")
$palSteel    = @("#454d59", "#606a7a", "#7f8b9e", "#a2aec2", "#c7d2e3")
$palVgaBlue  = @("#162f63", "#1e458f", "#2d60bf", "#4b84de", "#7eb0f5")
$palRcaGold  = @("#664410", "#9e6b1b", "#d19628", "#f0be4a", "#fce088")
$palCapBrown = @("#422014", "#663320", "#8c482e", "#b56442", "#d98962")
$palCapTeal  = @("#163842", "#225563", "#32788a", "#4da0b5", "#78c8db")
$palDipRed   = @("#5c181d", "#8c262c", "#bd383e", "#de5b58", "#f28e85")

# Atlas regions (all exact 2 px/voxel):
# (0,0)  20x12: Front green PCB (10x6)
Paint-PCB $b1 0 0 20 12 $palPcbGreen "#6ab872" "#d9b459" 11
# (22,0) 20x12: Back green PCB (10x6)
Paint-PCB $b1 22 0 20 12 $palPcbGreen "#569c5d" "#bfa052" 19
# (0,14) 16x4:  ISA gold fingers (8x2 max)
Paint-GoldFingers $b1 0 14 16 4
# (0,20) 16x16: Steel I/O bracket & vents
Paint-IOBracket $b1 0 20 16 16 $palSteel $true
# (20,20) 16x16: Aluminum heatsink fins / plate
Paint-JappaPlate $b1 20 20 16 16 $palAlum -seed 31 -softBevel $true -diagSheen $true
# (40,20) 16x16: Matte DIP IC chip face w/ pin dots
Paint-JappaPlate $b1 40 20 16 16 $palDipChip -seed 41 -softBevel $true -diagSheen $false
for ($x = 0; $x -lt 16; $x += 2) {
    Set-Px $b1 (40 + $x) 20 (HexColor "#b0bccf")
    Set-Px $b1 (40 + $x) 35 (HexColor "#b0bccf")
}
# (0,40) 16x16: VGA Blue port face w/ DE-15 pinholes on west face
Paint-JappaPlate $b1 0 40 16 16 $palVgaBlue -seed 51 -softBevel $true
# 3x2 pinhole grid at (1,41) inside 4x5 west face
for ($py = 0; $py -lt 3; $py++) {
    for ($px = 0; $px -lt 3; $px++) {
        Set-Px $b1 (1 + $px) (41 + $py) (HexColor "#0a152e")
    }
}
# (20,40) 8x8: RCA composite yellow jack w/ center hole
Paint-JappaPlate $b1 20 40 8 8 $palRcaGold -seed 61 -softBevel $true
Set-Px $b1 21 41 (HexColor "#1a140a")
# (32,40) 8x8: Brown electrolytic capacitor
Paint-JappaPlate $b1 32 40 8 8 $palCapBrown -seed 71 -softBevel $true
# (42,40) 8x8: Teal ceramic/electrolytic capacitor
Paint-JappaPlate $b1 42 40 8 8 $palCapTeal -seed 73 -softBevel $true
# (52,40) 8x8: Red DIP switch block w/ white toggle ticks
Paint-JappaPlate $b1 52 40 8 8 $palDipRed -seed 77 -softBevel $true
Set-Px $b1 53 40 (HexColor "#f0f2f5")
Set-Px $b1 55 40 (HexColor "#f0f2f5")
# (64,40) 16x16: Silver quartz crystal oscillator & screw standoffs
Paint-JappaPlate $b1 64 40 16 16 $palAlum -seed 83 -softBevel $true -diagSheen $true
# (84,40) 24x14: PCB edge trim / solder border (covers up to 10x6 edge!)
Paint-JappaPlate $b1 84 40 24 14 $palPcbGreen -seed 89 -softBevel $true

$b1.Save("$TEX_DIR\gpu_256kb_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$b1.Dispose()

$e1 = New-Object System.Collections.ArrayList
# Main retro green PCB (10x6x1)
Add-Box $e1 "pcb_main" @(3.0, 5.0, 7.5) @(13.0, 11.0, 8.5) 0 0 -southPx 22 -southPy 0 -sidePx 84 -sidePy 40 -topPx 84 -topPy 40
# ISA gold edge connector + key notch tab
Add-Box $e1 "isa_gold_main" @(4.0, 4.0, 7.5) @(10.0, 5.0, 8.5) 0 14 -sidePx 0 -sidePy 14 -topPx 0 -topPy 14
Add-Box $e1 "isa_gold_aux"  @(10.5, 4.0, 7.5) @(12.0, 5.0, 8.5) 0 14 -sidePx 0 -sidePy 14 -topPx 0 -topPy 14
# Steel I/O bracket + top chassis bent lip (zero overlap!)
Add-Box $e1 "io_bracket" @(2.0, 3.5, 6.5) @(3.0, 11.0, 9.0) 0 20
Add-Box $e1 "io_top_lip" @(1.0, 11.0, 6.5) @(3.0, 11.5, 9.0) 0 20
# Blue VGA DE-15 port + thumbscrew standoffs + yellow RCA composite port
Add-Box $e1 "vga_blue_port" @(1.0, 6.5, 6.5) @(2.0, 9.0, 8.5) 0 40 -westPx 0 -westPy 40
Add-Box $e1 "vga_nut_a"     @(0.5, 7.0, 6.5) @(1.0, 7.5, 7.0) 64 40
Add-Box $e1 "vga_nut_b"     @(0.5, 8.0, 8.0) @(1.0, 8.5, 8.5) 64 40
Add-Box $e1 "rca_comp_port" @(1.0, 5.0, 7.0) @(2.0, 6.0, 8.0) 20 40
# Chunky VGA ASIC package
Add-Box $e1 "vga_asic" @(5.0, 6.0, 7.0) @(8.5, 9.5, 7.5) 40 20
# Extruded aluminum passive heatsink base + 3 vertical fins + 2 flared wing fins (+/-22.5 deg)
Add-Box $e1 "hs_base"  @(5.5, 6.5, 6.5) @(8.0, 9.0, 7.0) 20 20
Add-Box $e1 "hs_fin_1" @(5.5, 6.5, 5.5) @(6.0, 9.0, 6.5) 20 20 -rot (Rot "y" 22.5 @(6.0, 7.75, 6.5)) -inflate (-0.008)
Add-Box $e1 "hs_fin_2" @(6.5, 6.5, 5.5) @(7.0, 9.0, 6.5) 20 20
Add-Box $e1 "hs_fin_3" @(7.5, 6.5, 5.5) @(8.0, 9.0, 6.5) 20 20 -rot (Rot "y" -22.5 @(7.5, 7.75, 6.5)) -inflate (-0.008)
# Extra small center cross-rib for iconic fin depth
Add-Box $e1 "hs_fin_4" @(6.0, 6.5, 6.0) @(6.5, 9.0, 6.5) 20 20
Add-Box $e1 "hs_fin_5" @(7.0, 6.5, 6.0) @(7.5, 9.0, 6.5) 20 20
# 4x chunky DIP VRAM chips (2x2 bank)
Add-Box $e1 "dip_vram_1" @(9.5, 8.5, 7.0) @(12.0, 9.5, 7.5) 40 20
Add-Box $e1 "dip_vram_2" @(9.5, 7.0, 7.0) @(12.0, 8.0, 7.5) 40 20
Add-Box $e1 "dip_vram_3" @(9.5, 5.5, 7.0) @(12.0, 6.5, 7.5) 40 20
Add-Box $e1 "bios_rom"   @(3.5, 6.0, 7.0) @(4.5, 8.0, 7.5) 40 20
# Crystal oscillator can, red DIP switch block, and electrolytic capacitors
Add-Box $e1 "crystal_osc" @(3.5, 9.5, 7.0) @(5.0, 10.5, 7.5) 64 40
Add-Box $e1 "dip_switch"  @(9.5, 10.0, 7.0) @(11.5, 10.5, 7.5) 52 40
Add-Box $e1 "cap_1" @(3.5, 8.5, 7.0) @(4.5, 9.0, 7.5) 32 40
Add-Box $e1 "cap_2" @(12.0, 9.5, 7.0) @(12.5, 10.5, 7.5) 42 40
Add-Box $e1 "cap_3" @(12.0, 5.5, 7.0) @(12.5, 6.5, 7.5) 32 40
# Rear retention solder dot / tiny heatsink clip detail
Add-Box $e1 "rear_clip" @(5.5, 7.0, 8.5) @(8.0, 8.5, 9.0) 64 40

$m1 = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/gpu_256kb_atlas"; particle = "tomyen:item/gpu_256kb_atlas" }
    elements = $e1
    display = Get-GpuDisplay 0.95 0.5
}
Audit-Model $m1 "gpu_256kb"
Audit-AtlasOpacity $m1 "$TEX_DIR\gpu_256kb_atlas.png" "gpu_256kb"
Write-JsonNoBom "$MODEL_DIR\gpu_256kb.json" $m1


# ==============================================================================
# MODEL 2: gpu_16mb (1990s/2000s Classic Dark-Teal/Slate PCB GPU)
# ==============================================================================
Write-Host "`nBuilding gpu_16mb..." -ForegroundColor Cyan
$b2 = New-Atlas 128 128

$palTealPcb = @("#12262e", "#1b3a45", "#265261", "#376f82", "#5191a6")
$palCopper  = @("#522618", "#7d3d28", "#ab593b", "#d47c55", "#edaa80")
$palBrass   = @("#593f14", "#8a6220", "#ba8932", "#deb252", "#f5d782")
$palDviIvry = @("#6b6961", "#918e83", "#b8b4a6", "#d9d4c5", "#f2eee2")
$palAmber   = @("#6e310a", "#ad5012", "#e07e1f", "#f7b538", "#fff0a6")
$palHeatsnk = @("#3d1c12", "#612d1d", "#8a422b", "#b55d3f", "#d9825f")

# (0,0)  22x13: Front dark-teal PCB (11x6.5)
Paint-PCB $b2 0 0 22 13 $palTealPcb "#4f948e" "#cfa44e" 21
# (24,0) 22x13: Back dark-teal PCB (11x6.5)
Paint-PCB $b2 24 0 22 13 $palTealPcb "#427d78" "#b89044" 29
# (0,16) 16x4: AGP gold fingers
Paint-GoldFingers $b2 0 16 16 4
# (0,22) 16x18: Steel I/O bracket
Paint-IOBracket $b2 0 22 16 18 $palSteel $true
# (20,22) 16x16: Copper blower shroud plate
Paint-JappaPlate $b2 20 22 16 16 $palCopper -seed 35 -rivets $true -softBevel $true
# (40,22) 16x16: Copper cooling fin vents
Paint-Vents $b2 40 22 16 16 $palHeatsnk $false
# (60,22) 16x16: Brushed steel backplate X-clamp
Paint-JappaPlate $b2 60 22 16 16 $palSteel -seed 43 -rivets $true -softBevel $true
# (80,22) 12x12: Circular blower fan recessed well (6x6 -> 12x12 px)
Paint-FanWell $b2 80 22 12 "#7d3d28" "#141112" "#292224" "#423738" "#b5693e"
# (0,44) 12x12: VGA blue port w/ pinholes
Paint-JappaPlate $b2 0 44 12 12 $palVgaBlue -seed 51 -softBevel $true
for ($py = 0; $py -lt 3; $py++) { for ($px = 0; $px -lt 3; $px++) { Set-Px $b2 (1 + $px) (45 + $py) (HexColor "#0a152e") } }
# (16,44) 12x12: Ivory DVI-I port w/ cross blade & pins
Paint-JappaPlate $b2 16 44 12 12 $palDviIvry -seed 55 -softBevel $true
Fill-Rect $b2 17 45 2 2 "#23252b"
for ($px = 0; $px -lt 2; $px++) { Set-Px $b2 (17 + $px) 47 (HexColor "#23252b") }
# (32,44) 16x16: Brass capacitors & fittings
Paint-JappaPlate $b2 32 44 16 16 $palBrass -seed 63 -softBevel $true -diagSheen $true
# (52,44) 16x16: Dark VRAM / BGA chip package
Paint-JappaPlate $b2 52 44 16 16 $palDipChip -seed 67 -softBevel $true -diagSheen $false
# (72,44) 8x8: Glowing amber status LED (light 10)
Paint-GlowCore $b2 72 44 8 8 $palAmber
# (84,44) 24x14: Dark slate PCB side trim / power socket (covers 11x6.5 edge!)
Paint-JappaPlate $b2 84 44 24 14 $palTealPcb -seed 79 -softBevel $true

$b2.Save("$TEX_DIR\gpu_16mb_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$b2.Dispose()

$e2 = New-Object System.Collections.ArrayList
# Main dark-teal PCB (11x6.5x1)
Add-Box $e2 "pcb_main" @(2.5, 4.5, 7.5) @(13.5, 11.0, 8.5) 0 0 -southPx 24 -southPy 0 -sidePx 84 -sidePy 44 -topPx 84 -topPy 44
# Rear steel X-clamp retention plate
Add-Box $e2 "rear_xclamp" @(4.5, 6.0, 8.5) @(9.0, 9.5, 9.0) 60 22
# AGP gold edge fingers (notched)
Add-Box $e2 "agp_main" @(3.5, 3.5, 7.5) @(9.0, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
Add-Box $e2 "agp_key"  @(9.5, 3.5, 7.5) @(11.5, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
# Dual-port steel I/O bracket + top mounting lip (zero overlap!)
Add-Box $e2 "io_bracket" @(1.5, 3.0, 6.0) @(2.5, 11.0, 9.0) 0 22
Add-Box $e2 "io_top_lip" @(0.5, 11.0, 6.0) @(2.5, 11.5, 9.0) 0 22
# Blue VGA + Ivory DVI ports
Add-Box $e2 "vga_port" @(0.5, 5.0, 6.5) @(1.5, 7.5, 8.5) 0 44 -westPx 0 -westPy 44
Add-Box $e2 "dvi_port" @(0.5, 8.0, 6.5) @(1.5, 10.5, 8.5) 16 44 -westPx 16 -westPy 44
# Copper blower core cavity (6x5x1) w/ recessed fan well backing (zero overlap with heatpipe_top!)
Add-Box $e2 "blower_core" @(3.5, 5.5, 6.5) @(9.5, 10.5, 7.5) 40 22 -sidePx 40 -sidePy 22 -topPx 40 -topPy 22
Add-Box $e2 "blower_well_back" @(3.5, 5.5, 6.0) @(9.5, 10.5, 6.5) 80 22 -sidePx 20 -sidePy 22 -topPx 20 -topPy 22
# Octagonal copper blower fan shroud ring framing opening (x: 4.5..8.5, y: 6.0..10.0)
Add-Box $e2 "shroud_top"   @(4.0, 10.0, 5.5) @(9.0, 10.5, 6.0) 20 22
Add-Box $e2 "shroud_bot"   @(4.0, 5.5, 5.5)  @(9.0, 6.0, 6.0)  20 22
Add-Box $e2 "shroud_left"  @(4.0, 6.0, 5.5)  @(4.5, 10.0, 6.0) 20 22
Add-Box $e2 "shroud_right" @(8.5, 6.0, 5.5)  @(9.0, 10.0, 6.0) 20 22
Add-FanBevels $e2 "blower" 4.5 8.5 6.0 10.0 5.5 6.0 20 22 1.0 0.5
# 3D Copper blower rotor & blades recessed cleanly inside ring
Add-FanRotor $e2 "blower_rotor" 6.5 8.0 5.5 6.0 1.5 32 44 20 22
# Exposed bent copper heat-pipe sweeping from blower top to tail cooling fins (clean clearance!)
Add-Box $e2 "heatpipe_top"   @(6.5, 10.5, 6.0) @(12.0, 11.0, 6.5) 20 22
Add-Box $e2 "heatpipe_elbow" @(11.5, 10.0, 6.0) @(13.0, 10.5, 6.5) 20 22 -rot (Rot "z" -45 @(12.25, 10.25, 6.25)) -inflate (-0.008)
Add-Box $e2 "heatpipe_tail"  @(12.5, 8.0, 6.0) @(13.0, 10.0, 6.5) 20 22
# Tail copper cooling fin stack
Add-Box $e2 "tail_fin_stack" @(10.5, 7.5, 6.5) @(13.5, 10.5, 7.5) 40 22
# 2x chunky VRAM chips under tail fins + top chip
Add-Box $e2 "vram_1" @(10.0, 5.0, 7.0) @(12.0, 6.0, 7.5) 52 44
Add-Box $e2 "vram_2" @(10.0, 6.5, 7.0) @(12.0, 7.0, 7.5) 52 44
# Brass cylindrical capacitors
Add-Box $e2 "cap_brass_1" @(2.5, 9.0, 7.0) @(3.0, 10.0, 7.5) 32 44
Add-Box $e2 "cap_brass_2" @(2.5, 5.5, 7.0) @(3.0, 6.5, 7.5) 32 44
Add-Box $e2 "cap_brass_3" @(12.5, 5.0, 7.0) @(13.0, 6.5, 7.5) 32 44
# Power stub + amber status LED (light 10)
Add-Box $e2 "power_stub" @(12.5, 11.0, 7.0) @(14.0, 11.5, 8.5) 52 44
Add-Box $e2 "amber_led"  @(10.5, 11.0, 7.5) @(11.5, 11.5, 8.5) 72 44 -light 10

$m2 = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/gpu_16mb_atlas"; particle = "tomyen:item/gpu_16mb_atlas" }
    elements = $e2
    display = Get-GpuDisplay 0.9 0.0
}
Audit-Model $m2 "gpu_16mb"
Audit-AtlasOpacity $m2 "$TEX_DIR\gpu_16mb_atlas.png" "gpu_16mb"
Write-JsonNoBom "$MODEL_DIR\gpu_16mb.json" $m2


# ==============================================================================
# MODEL 3: gpu_1gb (Dual-Fan Gunmetal/Red Gaming/Compute GPU, Cyan Logo light 10)
# ==============================================================================
Write-Host "`nBuilding gpu_1gb..." -ForegroundColor Cyan
$b3 = New-Atlas 128 128

$palGunmetal = @("#222730", "#323947", "#465063", "#5e6a82", "#7c8ba6")
$palShroudDk = @("#181b21", "#232833", "#313847", "#434c5e", "#59657a")
$palRedTrim  = @("#4d1317", "#7d1e24", "#b32d32", "#db4d48", "#f28179")
$palCyanLogo = @("#0e4f5c", "#198594", "#2ec9c9", "#7af5ed", "#d9ffff")
$palFinMetal = @("#333842", "#4c5463", "#697487", "#8a97ad", "#b2bfd4")

# (0,0)  26x13: Gunmetal backplate (12.5x6.5 -> 25x13 px)
Paint-JappaPlate $b3 0 0 26 13 $palGunmetal -seed 17 -rivets $true -panelSeam $true -softBevel $true
# Ventilation slot cutout painted on right of backplate
for ($j = 3; $j -lt 10; $j += 2) {
    for ($i = 17; $i -lt 23; $i++) { Set-Px $b3 $i $j (HexColor "#14181f") }
}
# (28,0) 26x13: Dark PCB core side/edges
Paint-PCB $b3 28 0 26 13 $palShroudDk "#3e485c" "#9e7c3e" 31
# (0,16) 16x4: PCIe gold fingers
Paint-GoldFingers $b3 0 16 16 4
# (0,22) 20x18: Beefy dual-slot I/O bracket
Paint-IOBracket $b3 0 22 20 18 $palSteel $true
# (24,22) 24x16: Shroud gunmetal armor plate
Paint-JappaPlate $b3 24 22 24 16 $palShroudDk -seed 41 -rivets $true -softBevel $true
# (52,22) 24x16: Fin stack aluminum louvers
Paint-Vents $b3 52 22 24 16 $palFinMetal $false
# (80,22) 24x16: Crimson-red gaming accent stripes (wide enough for 11x0.5 -> 22x1!)
Paint-JappaPlate $b3 80 22 24 16 $palRedTrim -seed 47 -softBevel $true -diagSheen $true
# (0,44) 16x16: Copper heat-pipes & tail fins
Paint-Vents $b3 0 44 16 16 $palCopper $true
# (20,44) 18x16: Solid copper pipe smooth (wide enough for 8.5x0.5 -> 17x1!)
Paint-JappaPlate $b3 20 44 18 16 $palCopper -seed 53 -softBevel $true -diagSheen $true
# (40,44) 16x16: Glowing cyan logo strip (light 10)
Paint-Screen $b3 40 44 16 16 "#0e4f5c" "#1b7e8c" "#32bdbd" "#7df7ef" "#e0ffff" $false
# Bright core horizontal bar
Fill-Rect $b3 40 44 16 2 "#7df7ef"
# (60,44) 10x10: Recessed fan well cavity (4.5x5.0 -> 9x10 px)
Paint-FanWell $b3 60 44 10 "#232833" "#0f1217" "#1f2530" "#323b4c" "#b32d32"
# (76,44) 12x12: Power 8-pin socket w/ pin matrix
Paint-JappaPlate $b3 76 44 12 12 $palDipChip -seed 67 -softBevel $true
for ($px = 0; $px -lt 3; $px++) {
    Set-Px $b3 (77 + $px) 45 (HexColor "#0a0c0f")
    Set-Px $b3 (77 + $px) 46 (HexColor "#0a0c0f")
}
# (92,44) 16x16: Red metallic fan hub badge
Paint-JappaPlate $b3 92 44 16 16 $palRedTrim -seed 71 -softBevel $true
# (0,64) 28x14: Long shroud top/bottom rail texture
Paint-JappaPlate $b3 0 64 28 14 $palGunmetal -seed 83 -rivets $true -softBevel $true

$b3.Save("$TEX_DIR\gpu_1gb_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$b3.Dispose()

$e3 = New-Object System.Collections.ArrayList
# Core PCB + gunmetal backplate
Add-Box $e3 "pcb_core"  @(2.0, 4.5, 7.5) @(14.5, 11.0, 8.5) 28 0 -sidePx 28 -sidePy 0 -topPx 28 -topPy 0
Add-Box $e3 "backplate" @(2.0, 4.5, 8.5) @(14.5, 11.0, 9.0) 0 0 -southPx 0 -southPy 0 -sidePx 0 -sidePy 64 -topPx 0 -topPy 64
# Dense internal heatsink fin stack
Add-Box $e3 "fin_stack" @(2.5, 5.0, 6.0) @(14.5, 10.5, 7.5) 52 22
# Copper tail fin exhaust cap
Add-Box $e3 "tail_copper_fins" @(14.5, 5.0, 6.0) @(15.0, 10.5, 8.0) 0 44
# PCIe x16 gold edge fingers
Add-Box $e3 "pcie_main" @(2.5, 3.5, 7.5) @(9.5, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
Add-Box $e3 "pcie_key"  @(10.0, 3.5, 7.5) @(11.5, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
# Beefy dual-slot I/O bracket + bent chassis lip (zero overlap!)
Add-Box $e3 "io_bracket" @(1.0, 3.0, 5.5) @(2.0, 11.5, 9.0) 0 22
Add-Box $e3 "io_top_lip" @(0.0, 11.5, 5.5) @(2.0, 12.0, 9.0) 0 22
# Industrial front shroud rails (top, bottom, left cheek, center bridge, right cheek)
Add-Box $e3 "shroud_top"    @(2.5, 10.5, 5.0) @(14.0, 11.5, 7.5) 0 64 -topPx 24 -topPy 22
Add-Box $e3 "shroud_bot"    @(2.5, 4.5, 5.0)  @(14.0, 5.5, 6.5)  0 64
Add-Box $e3 "shroud_left"   @(2.0, 5.5, 5.0)  @(3.0, 10.5, 6.0)  24 22
Add-Box $e3 "shroud_mid"    @(7.5, 5.5, 5.0)  @(9.0, 10.5, 6.0)  24 22
Add-Box $e3 "shroud_right"  @(13.5, 5.5, 5.0) @(14.5, 10.5, 6.0) 24 22
# Red gaming shroud accent strips cleanly proud of front face (z=4.5..5.0)
Add-Box $e3 "red_accent_top" @(2.5, 10.5, 4.5) @(13.5, 11.0, 5.0) 80 22
Add-Box $e3 "red_accent_bot" @(3.0, 5.0, 4.5)  @(13.0, 5.5, 5.0)  80 22
Add-Box $e3 "red_mid_stripe" @(8.0, 6.0, 4.5)  @(8.5, 10.0, 5.0)  80 22
# 4x +/-45 deg sleek tucked outer shroud corner bevels (clean chamfered silhouette!)
Add-Box $e3 "ch_tl" @(2.0, 10.5, 5.0) @(3.0, 11.5, 6.0) 24 22 -rot (Rot "z" 45 @(2.5, 10.5, 5.5)) -inflate (-0.008)
Add-Box $e3 "ch_tr" @(13.5, 10.5, 5.0) @(14.5, 11.5, 6.0) 24 22 -rot (Rot "z" -45 @(14.0, 10.5, 5.5)) -inflate (-0.008)
Add-Box $e3 "ch_bl" @(2.0, 4.5, 5.0) @(3.0, 5.5, 6.0) 24 22 -rot (Rot "z" -45 @(2.5, 5.5, 5.5)) -inflate (-0.008)
Add-Box $e3 "ch_br" @(13.5, 4.5, 5.0) @(14.5, 5.5, 6.0) 24 22 -rot (Rot "z" 45 @(14.0, 5.5, 5.5)) -inflate (-0.008)
# Twin fan backing cavities (4.5x5.0)
Add-Box $e3 "fan_l_well" @(3.0, 5.5, 5.5) @(7.5, 10.5, 6.0) 60 44
Add-Box $e3 "fan_r_well" @(9.0, 5.5, 5.5) @(13.5, 10.5, 6.0) 60 44
# Octagonal corner bevel wedges inside each fan bay (exact z=5.0..5.5!)
Add-FanBevels $e3 "fan_l" 3.0 7.5 5.5 10.5 5.0 5.5 24 22 1.0 0.5
Add-FanBevels $e3 "fan_r" 9.0 13.5 5.5 10.5 5.0 5.5 24 22 1.0 0.5
# Twin 3D fan rotors w/ red hubs & angled blades!
Add-FanRotor $e3 "fan_l_rotor" 5.25 8.0 5.0 5.5 1.5 92 44 24 22 0
Add-FanRotor $e3 "fan_r_rotor" 11.25 8.0 5.0 5.5 1.5 92 44 24 22 22.5
# Exposed dual copper heat-pipes sweeping cleanly ABOVE shroud_top (zero z-fighting!)
Add-Box $e3 "pipe_top_1" @(3.0, 11.5, 6.5) @(10.5, 12.0, 7.0) 20 44
Add-Box $e3 "pipe_top_2" @(3.5, 11.5, 7.0) @(11.0, 12.0, 7.5) 20 44
Add-Box $e3 "pipe_bot"   @(4.0, 4.0, 6.0)  @(12.5, 4.5, 6.5)  20 44
# Glowing cyan logo strip on crown (light_emission: 10)
Add-Box $e3 "cyan_logo_bar" @(4.0, 11.5, 5.5) @(9.5, 12.0, 6.5) 40 44 -light 10
# Matte-black 8-pin power header (cleanly seated atop shroud/pcb)
Add-Box $e3 "power_8pin" @(11.5, 11.5, 7.0) @(13.5, 12.5, 8.5) 76 44 -topPx 76 -topPy 44

$m3 = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/gpu_1gb_atlas"; particle = "tomyen:item/gpu_1gb_atlas" }
    elements = $e3
    display = Get-GpuDisplay 0.9 0.0
}
Audit-Model $m3 "gpu_1gb"
Audit-AtlasOpacity $m3 "$TEX_DIR\gpu_1gb_atlas.png" "gpu_1gb"
Write-JsonNoBom "$MODEL_DIR\gpu_1gb.json" $m3


# ==============================================================================
# MODEL 4: gpu_8gb (Triple-Fan Flagship Data-Center AI Accelerator, light 14)
# ==============================================================================
Write-Host "`nBuilding gpu_8gb..." -ForegroundColor Cyan
$b4 = New-Atlas 128 128

$palObsidSlate = @("#161a24", "#212736", "#2f374c", "#424d69", "#5a688c")
$palGoldBrush  = @("#664816", "#966d24", "#c79738", "#e6c05c", "#faea91")
$palTelemGrad  = @("#125763", "#1e999e", "#33e0d2", "#52f59d", "#d4fff0")

# (0,0)  28x13: Flagship dark-slate & gold-trimmed armored backplate (13.5x6.5 -> 27x13 px)
Paint-JappaPlate $b4 0 0 28 13 $palObsidSlate -seed 13 -rivets $true -panelSeam $true -softBevel $true
# Gold diagonal accent chevrons & flow-through cutout on right end of backplate
for ($k = 0; $k -lt 9; $k++) {
    Set-Px $b4 (4 + $k) (1 + $k) (HexColor "#c79738")
    Set-Px $b4 (5 + $k) (1 + $k) (HexColor "#e6c05c")
}
for ($j = 2; $j -lt 11; $j += 2) {
    for ($i = 19; $i -lt 25; $i++) { Set-Px $b4 $i $j (HexColor "#0e1117") }
}
# (30,0) 28x13: PCB side / core dark
Paint-PCB $b4 30 0 28 13 $palObsidSlate "#485978" "#d9b04e" 23
# (0,16) 16x4: PCIe gold fingers
Paint-GoldFingers $b4 0 16 16 4
# (0,22) 20x18: Triple-slot brushed stainless I/O bracket
Paint-IOBracket $b4 0 22 20 18 $palSteel $true
# (24,22) 28x16: Sleek dark-slate exoskeleton armor
Paint-JappaPlate $b4 24 22 28 16 $palObsidSlate -seed 37 -rivets $true -softBevel $true
# (56,22) 28x16: Brushed gold trim & bevels (wide enough for 13x0.5 -> 26x1!)
Paint-JappaPlate $b4 56 22 28 16 $palGoldBrush -seed 43 -softBevel $true -diagSheen $true
# (84,22) 28x16: Exposed copper vapor-chamber fins
Paint-Vents $b4 84 22 28 16 $palCopper $false
# (0,44) 10x10: Recessed axial fan well cavity (4x4 -> 8x8 px, paint 10x10 for margin)
Paint-FanWell $b4 0 44 8 "#212736" "#0d1017" "#1b2130" "#2f3952" "#e6c05c"
# (12,44) 20x4: Glowing cyan-to-emerald telemetry light bar (8.5x0.5 -> 17x1..2 px, light 14!)
for ($j = 0; $j -lt 4; $j++) {
    for ($i = 0; $i -lt 20; $i++) {
        $t = $i / 19.0
        $col = if ($t -lt 0.25) { "#2ae6de" }
               elseif ($t -lt 0.5) { "#4ef5cc" }
               elseif ($t -lt 0.75) { "#5bf2a2" }
               else { "#85ffbd" }
        if ($i % 4 -eq 0 -and $j -eq 0) { $col = "#e8fff8" }
        Set-Px $b4 (12 + $i) (44 + $j) (HexColor $col)
    }
}
# (36,44) 12x12: 16-pin 12VHPWR connector w/ gold pins
Paint-JappaPlate $b4 36 44 12 12 $palDipChip -seed 61 -softBevel $true
for ($px = 0; $px -lt 4; $px++) {
    Set-Px $b4 (37 + $px) 45 (HexColor "#e6c05c")
    Set-Px $b4 (37 + $px) 46 (HexColor "#c79738")
}
# (52,44) 30x14: Long crown exoskeleton rail w/ brushed gold top seam
Paint-JappaPlate $b4 52 44 30 14 $palObsidSlate -seed 73 -rivets $true -softBevel $true
for ($i = 0; $i -lt 30; $i++) { Set-Px $b4 (52 + $i) 44 (HexColor "#d4a846") }
# (86,44) 16x16: Gold fan spinner hub badge
Paint-JappaPlate $b4 86 44 16 16 $palGoldBrush -seed 79 -softBevel $true -diagSheen $true

$b4.Save("$TEX_DIR\gpu_8gb_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$b4.Dispose()

$e4 = New-Object System.Collections.ArrayList
# Core PCB + massive armored gold-chevron backplate
Add-Box $e4 "pcb_core"          @(1.5, 4.5, 7.5) @(15.0, 11.0, 8.5) 30 0
Add-Box $e4 "armored_backplate" @(1.5, 4.5, 8.5) @(15.0, 11.0, 9.5) 0 0 -southPx 0 -southPy 0 -sidePx 52 -sidePy 44 -topPx 52 -topPy 44
# Copper vapor chamber heatsink core
Add-Box $e4 "vapor_chamber"     @(1.5, 5.0, 6.0) @(15.0, 10.5, 7.5) 84 22
# Exposed copper vapor-chamber tail exhaust stack (zero overlap with exo_right!)
Add-Box $e4 "copper_tail_fins"  @(15.0, 5.0, 6.0) @(15.5, 10.5, 8.5) 84 22
# Top exposed copper vapor fins & lower dual copper heat-pipes
Add-Box $e4 "copper_top_fins"   @(2.5, 11.0, 6.0) @(11.5, 11.5, 7.0) 84 22
Add-Box $e4 "copper_bot_pipe_1" @(2.5, 4.0, 6.0)  @(14.5, 4.5, 6.5)  56 22
Add-Box $e4 "copper_bot_pipe_2" @(3.0, 4.0, 6.5)  @(14.0, 4.5, 7.0)  84 22
# PCIe x16 gold edge fingers
Add-Box $e4 "pcie_main" @(2.5, 3.5, 7.5) @(9.5, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
Add-Box $e4 "pcie_key"  @(10.0, 3.5, 7.5) @(11.5, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
# Heavy triple-slot brushed stainless I/O bracket (zero overlap with top lip!)
Add-Box $e4 "io_bracket" @(0.5, 3.0, 5.0) @(1.5, 11.5, 9.5) 0 22
Add-Box $e4 "io_top_lip" @(0.0, 11.5, 5.0) @(1.5, 12.0, 9.5) 0 22
# Sleek dark-slate exoskeleton shroud framing 3 PERFECT 4.0x4.0 fan wells (centers x=4.0, 8.5, 13.0, y=8.0)
Add-Box $e4 "exo_crown"    @(1.5, 10.0, 4.5) @(15.5, 11.0, 7.5) 52 44 -topPx 24 -topPy 22
Add-Box $e4 "exo_bot"      @(1.5, 4.5, 4.5)  @(15.5, 6.0, 6.5)  52 44 -topPx 24 -topPy 22
Add-Box $e4 "exo_left"     @(1.5, 6.0, 4.5)  @(2.0, 10.0, 6.0)  24 22
Add-Box $e4 "exo_pillar_1" @(6.0, 6.0, 4.5)  @(6.5, 10.0, 6.0)  24 22
Add-Box $e4 "exo_pillar_2" @(10.5, 6.0, 4.5) @(11.0, 10.0, 6.0) 24 22
Add-Box $e4 "exo_right"    @(15.0, 6.0, 4.5) @(15.5, 10.0, 6.0) 24 22
# Brushed-gold exoskeleton trims & pillar armor strips cleanly proud at z=4.0..4.5 (zero z-fighting!)
Add-Box $e4 "gold_brow_trim"  @(2.0, 10.5, 4.0) @(15.0, 11.0, 4.5) 56 22
Add-Box $e4 "gold_bot_trim"   @(2.0, 4.5, 4.0)  @(15.0, 5.0, 4.5)  56 22
Add-Box $e4 "gold_pillar_1"   @(6.0, 6.5, 4.0)  @(6.5, 9.5, 4.5)   56 22
Add-Box $e4 "gold_pillar_2"   @(10.5, 6.5, 4.0) @(11.0, 9.5, 4.5)  56 22
Add-Box $e4 "gold_top_arch"   @(2.0, 11.0, 7.5) @(14.5, 11.5, 8.5) 56 22
# 4x +/-45 deg sleek tucked corner bevels (clean stealth outline, no sticking-out ears!)
Add-Box $e4 "ch_tl" @(1.5, 10.0, 4.5) @(2.5, 11.0, 5.5) 24 22 -rot (Rot "z" 45 @(2.0, 10.0, 5.0)) -inflate (-0.008)
Add-Box $e4 "ch_tr" @(14.5, 10.0, 4.5) @(15.5, 11.0, 5.5) 24 22 -rot (Rot "z" -45 @(15.0, 10.0, 5.0)) -inflate (-0.008)
Add-Box $e4 "ch_bl" @(1.5, 4.5, 4.5) @(2.5, 5.5, 5.5) 24 22 -rot (Rot "z" -45 @(2.0, 5.5, 5.0)) -inflate (-0.008)
Add-Box $e4 "ch_br" @(14.5, 4.5, 4.5) @(15.5, 5.5, 5.5) 24 22 -rot (Rot "z" 45 @(15.0, 5.5, 5.0)) -inflate (-0.008)
# Triple recessed fan wells (4.0x4.0 each -> exact 8x8 px!)
Add-Box $e4 "fan1_well" @(2.0, 6.0, 5.5)  @(6.0, 10.0, 6.0)  0 44
Add-Box $e4 "fan2_well" @(6.5, 6.0, 5.5)  @(10.5, 10.0, 6.0) 0 44
Add-Box $e4 "fan3_well" @(11.0, 6.0, 5.5) @(15.0, 10.0, 6.0) 0 44
# Octagonal corner bevel wedges framing all 3 fans (gold-trimmed dark slate)
Add-FanBevels $e4 "fan1" 2.0 6.0 6.0 10.0 4.5 5.0 24 22 1.0 0.5
Add-FanBevels $e4 "fan2" 6.5 10.5 6.0 10.0 4.5 5.0 24 22 1.0 0.5
Add-FanBevels $e4 "fan3" 11.0 15.0 6.0 10.0 4.5 5.0 24 22 1.0 0.5
# Triple 3D axial fan rotors w/ brushed-gold hubs & angled blades
Add-FanRotor $e4 "fan1_rotor" 4.0  8.0 5.0 5.5 1.5 86 44 24 22 0
Add-FanRotor $e4 "fan2_rotor" 8.5  8.0 5.0 5.5 1.5 86 44 24 22 22.5
Add-FanRotor $e4 "fan3_rotor" 13.0 8.0 5.0 5.5 1.5 86 44 24 22 -22.5
# Full-length glowing cyan/emerald telemetry light bar (light_emission: 14) + front pillar pip nodes
Add-Box $e4 "telemetry_bar"    @(2.5, 11.0, 4.5) @(11.0, 11.5, 5.5) 12 44 -light 14
Add-Box $e4 "telemetry_pip_1"  @(6.0, 9.5, 4.0)  @(6.5, 10.0, 4.5)  12 44 -light 14
Add-Box $e4 "telemetry_pip_2"  @(10.5, 9.5, 4.0) @(11.0, 10.0, 4.5) 12 44 -light 14
# NVLink brushed-gold interconnect bridge + 16-pin 12VHPWR gold-pinned power header
Add-Box $e4 "nvlink_bridge" @(3.5, 11.5, 7.5) @(6.5, 12.0, 8.5) 56 22
Add-Box $e4 "power_16pin"   @(12.0, 11.0, 7.0) @(14.0, 12.0, 8.5) 36 44 -topPx 36 -topPy 44

$m4 = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/gpu_8gb_atlas"; particle = "tomyen:item/gpu_8gb_atlas" }
    elements = $e4
    display = Get-GpuDisplay 0.9 0.0
}
Audit-Model $m4 "gpu_8gb"
Audit-AtlasOpacity $m4 "$TEX_DIR\gpu_8gb_atlas.png" "gpu_8gb"
Write-JsonNoBom "$MODEL_DIR\gpu_8gb.json" $m4


# ==============================================================================
# MODEL 5: fried_gpu (Scorched, Warped, Melted GPU w/ Tilted Shroud & Embers)
# ==============================================================================
Write-Host "`nBuilding fried_gpu..." -ForegroundColor Cyan
$b5 = New-Atlas 128 128

$palCharPcb   = @("#121014", "#1f1b1f", "#2e2729", "#423635", "#594842")
$palSootShrd  = @("#111216", "#1d1e24", "#2c2b30", "#403c3e", "#59504f")
$palBurntCop  = @("#291610", "#4a2418", "#733923", "#9e5434", "#c7744a")
$palEmberGlow = @("#66120a", "#ad2710", "#e65319", "#ff962e", "#fff08f")
$palAshCap    = @("#242122", "#3b3636", "#59524f", "#807771", "#aba098")
$palSootSteel = @("#1f2024", "#303136", "#45464a", "#5f5e61", "#7d7978")

# (0,0)  28x13: Charred blistered PCB (front w/ blast crater!)
Paint-PCB $b5 0 0 28 13 $palCharPcb "#63462c" "#8f6136" 51 $true
# (30,0) 28x13: Charred blistered backplate (south w/ soot scar)
Paint-JappaPlate $b5 30 0 28 13 $palSootShrd -seed 59 -rivets $true -panelSeam $true -softBevel $true
for ($j = 2; $j -lt 11; $j++) {
    for ($i = 10; $i -lt 20; $i++) {
        $d = [Math]::Sqrt(($i - 15)*($i - 15) + ($j - 6)*($j - 6))
        if ($d -lt 4.2 -and (SmoothHash $i $j 88) -gt 0.35) {
            Set-Px $b5 (30 + $i) $j (HexColor "#100c0d")
        }
    }
}
# (0,16) 16x4: Scorched tarnished PCIe gold pins
Paint-GoldFingers $b5 0 16 16 4 $true
# (0,22) 20x18: Soot-stained bent steel I/O bracket
Paint-IOBracket $b5 0 22 20 18 $palSootSteel $true
# (24,22) 28x16: Charred warped shroud armor
Paint-JappaPlate $b5 24 22 28 16 $palSootShrd -seed 61 -rivets $true -softBevel $true
# (56,22) 26x16: Tarnished burnt copper cooling fins (covers 12.5x5.5 -> 25x11 px!)
Paint-Vents $b5 56 22 26 16 $palBurntCop $false
# (84,22) 20x16: Burnt copper pipe smooth
Paint-JappaPlate $b5 84 22 20 16 $palBurntCop -seed 67 -softBevel $true
# (0,44) 8x8: Scorched broken fan well cavity
Paint-FanWell $b5 0 44 8 "#1d1e24" "#0b0a0c" "#1a1718" "#2b2524" "#594842" $true
# (12,44) 20x10: Glowing orange-red ember short-circuit trace (light 10)
Paint-GlowCore $b5 12 44 20 10 $palEmberGlow
# (36,44) 12x12: Melted dark connector
Paint-JappaPlate $b5 36 44 12 12 $palCharPcb -seed 77 -softBevel $true
# (52,44) 12x12: Ash/popped capacitor top
Paint-JappaPlate $b5 52 44 12 12 $palAshCap -seed 83 -softBevel $true
# (68,44) 28x14: Long charred shroud rail
Paint-JappaPlate $b5 68 44 28 14 $palSootShrd -seed 89 -softBevel $true

$b5.Save("$TEX_DIR\fried_gpu_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$b5.Dispose()

$e5 = New-Object System.Collections.ArrayList
# Charred blistered PCB core
Add-Box $e5 "pcb_charred" @(1.5, 4.5, 7.5) @(15.0, 11.0, 8.5) 0 0 -southPx 0 -southPy 0 -sidePx 68 -sidePy 44 -topPx 68 -topPy 44
# Torn/warped backplate: intact left half + peeled-back right corner (rotated y +22.5!)
Add-Box $e5 "backplate_left"  @(1.5, 4.5, 8.5) @(9.5, 11.0, 9.0)  30 0
Add-Box $e5 "backplate_warped" @(9.5, 5.0, 8.5) @(14.5, 11.0, 9.0) 30 0 -rot (Rot "y" -22.5 @(9.5, 8.0, 8.75)) -inflate (-0.008)
# Scorched heatsink fin core
Add-Box $e5 "heatsink_char" @(2.0, 5.0, 6.0) @(14.5, 10.5, 7.5) 56 22
# Cracked/missing tooth PCIe gold pins (burnt!)
Add-Box $e5 "pcie_burnt_1" @(2.5, 3.5, 7.5) @(6.0, 4.5, 8.5)  0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
Add-Box $e5 "pcie_burnt_2" @(7.0, 3.5, 7.5) @(9.5, 4.5, 8.5)  0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
Add-Box $e5 "pcie_burnt_3" @(10.5, 3.5, 7.5) @(11.5, 4.5, 8.5) 0 16 -sidePx 0 -sidePy 16 -topPx 0 -topPy 16
# Soot-stained bent steel I/O bracket + warped top lip (+22.5 deg, zero overlap!)
Add-Box $e5 "io_bracket" @(0.5, 3.0, 5.5) @(1.5, 11.5, 9.0) 0 22
Add-Box $e5 "io_lip_bent" @(0.0, 11.5, 5.5) @(1.5, 12.0, 9.0) 0 22 -rot (Rot "z" 22.5 @(1.5, 11.5, 7.25)) -inflate (-0.008)
# Left still-attached shroud half (soot-stained) framing one charred fan bay
Add-Box $e5 "shroud_l_top"   @(1.5, 10.0, 4.5) @(7.0, 11.0, 6.5) 24 22
Add-Box $e5 "shroud_l_bot"   @(1.5, 4.5, 4.5)  @(7.0, 6.0, 6.0)  24 22
Add-Box $e5 "shroud_l_side"  @(1.5, 6.0, 4.5)  @(2.0, 10.0, 6.0) 24 22
Add-Box $e5 "shroud_mid_br"  @(6.0, 6.0, 4.5)  @(6.5, 10.0, 6.0) 24 22
Add-Box $e5 "fan1_char_well" @(2.0, 6.0, 5.5)  @(6.0, 10.0, 6.0) 0 44
Add-FanBevels $e5 "ffan1" 2.0 6.0 6.0 10.0 4.5 5.0 24 22 1.0 0.5
Add-FanRotor $e5 "ffan1_rotor" 4.0 8.0 5.0 5.5 1.5 52 44 24 22 -22.5
# Tilted/broken detached center-right fan shroud hanging crooked (+22.5 deg on Z AND slightly outward!)
Add-Box $e5 "shroud_broken_main" @(7.0, 6.0, 4.0) @(13.5, 10.0, 5.0) 24 22 -rot (Rot "z" -22.5 @(7.0, 6.5, 4.5)) -inflate (-0.008)
# Broken hanging top brow slab tilted FORWARD (+22.5 deg on X: bottom juts forward!)
Add-Box $e5 "shroud_broken_flap" @(7.5, 10.0, 4.5) @(14.5, 11.0, 6.0) 68 44 -rot (Rot "x" 22.5 @(11.0, 11.0, 6.0)) -inflate (-0.008)
# Broken lower-right cheek hanging skewed
Add-Box $e5 "shroud_r_bot" @(10.0, 4.5, 4.5) @(15.0, 5.5, 6.0) 24 22 -rot (Rot "z" 22.5 @(10.0, 5.0, 5.25)) -inflate (-0.008)
# Exposed glowing orange-red ember short-circuit traces & blown VRM blister (light_emission: 10, cleanly proud!)
Add-Box $e5 "ember_crater_core" @(7.0, 6.5, 5.5) @(10.5, 9.5, 6.0) 12 44 -light 10
Add-Box $e5 "ember_trace_a"     @(6.5, 8.0, 5.0) @(9.5, 8.5, 5.5)  12 44 -rot (Rot "z" 22.5 @(7.5, 8.25, 5.25)) -light 10 -inflate (-0.008)
Add-Box $e5 "ember_trace_b"     @(9.0, 6.0, 5.0) @(12.5, 6.5, 5.5) 12 44 -rot (Rot "z" -22.5 @(10.5, 6.25, 5.25)) -light 10 -inflate (-0.008)
Add-Box $e5 "ember_vrm_pop"     @(11.5, 10.0, 6.0) @(13.0, 10.5, 7.5) 12 44 -light 10
Add-Box $e5 "ember_crack_bot"   @(4.0, 5.0, 4.0) @(6.5, 5.5, 4.5)  12 44 -light 10
# Bent, tarnished copper heat-pipes anchored right at heatsink spine!
Add-Box $e5 "pipe_bent_1" @(4.5, 10.5, 6.0) @(10.5, 11.0, 6.5) 84 22 -rot (Rot "z" 22.5 @(4.5, 10.75, 6.25)) -inflate (-0.008)
Add-Box $e5 "pipe_bent_2" @(8.5, 10.5, 6.5) @(13.5, 11.0, 7.0) 84 22 -rot (Rot "z" -22.5 @(8.5, 10.75, 6.75)) -inflate (-0.008)
Add-Box $e5 "pipe_bent_3" @(13.5, 8.0, 5.5) @(16.0, 8.5, 6.0)  84 22 -rot (Rot "y" -22.5 @(13.5, 8.25, 5.75)) -inflate (-0.008)
# Scorched splayed copper tail fins
Add-Box $e5 "tail_fin_char" @(14.5, 5.5, 6.0) @(15.5, 10.0, 8.0) 56 22 -rot (Rot "z" -22.5 @(14.5, 7.75, 7.0)) -inflate (-0.008)
# Melted tilted 16-pin power socket
Add-Box $e5 "power_melted" @(12.0, 11.0, 7.0) @(14.0, 12.0, 8.5) 36 44 -rot (Rot "x" 22.5 @(13.0, 11.0, 7.75)) -inflate (-0.008)
# Popped PCB blistered capacitors
Add-Box $e5 "blister_cap_1" @(6.5, 9.5, 6.5) @(7.5, 10.5, 7.0) 52 44 -rot (Rot "z" -45 @(7.0, 10.0, 6.75)) -inflate (-0.008)
Add-Box $e5 "blister_cap_2" @(10.5, 5.5, 6.5) @(11.5, 6.0, 7.0) 52 44
# Scorched ash blister bumps on front PCB
Add-Box $e5 "pcb_blister_1" @(8.5, 7.5, 7.0) @(9.5, 8.5, 7.5) 52 44
Add-Box $e5 "pcb_blister_2" @(11.5, 8.5, 6.5) @(12.5, 9.5, 7.0) 52 44

$m5 = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/fried_gpu_atlas"; particle = "tomyen:item/fried_gpu_atlas" }
    elements = $e5
    display = Get-GpuDisplay 0.9 0.0
}
Audit-Model $m5 "fried_gpu"
Audit-AtlasOpacity $m5 "$TEX_DIR\fried_gpu_atlas.png" "fried_gpu"
Write-JsonNoBom "$MODEL_DIR\fried_gpu.json" $m5

Write-Host "`nAll 5 GPU models built and audited successfully!" -ForegroundColor Green
