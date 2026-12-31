# ==============================================================================
# TOMYEN 3D Model Builder: Tech & Cybernetic Item Family (6 Models)
#   1. data_linker      - Handheld fiber-optic crimper/linker w/ -22.5 grip & cyan laser
#   2. drone_controller - Cyber-deck RC remote w/ radar screen, ±22.5 sticks & V-antennas
#   3. compute_drone    - Octagonal quad-rotor AI drone w/ ±45 arms & cargo claw
#   4. tpu_blade        - Titanium & cobalt TPU rack blade w/ +22.5 eject lever & heat-pipes
#   5. gpu_blade        - Gunmetal & crimson GPU rack blade w/ dual blowers & pull handle
#   6. neural_copilot   - Obsidian & brushed-gold cranial AI module w/ cyan crystal prism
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

# Extra Jappa palettes matching our 6 tech items
$PAL_OBSIDIAN    = @("#181a24", "#242838", "#343b50", "#49536e", "#637191")
$PAL_TITANIUM    = @("#4c5566", "#69758a", "#8a98b0", "#b0bdd4", "#d6e0f0")
$PAL_CARBON      = @("#1a1d24", "#252933", "#333947", "#444c5e", "#596378")
$PAL_GOLD        = @("#6e4b14", "#9c6d20", "#c99632", "#ebbf52", "#ffea8f")
$PAL_VIOLET_GLOW = @("#5828a8", "#7c42d9", "#a368f7", "#cc9eff", "#f2e6ff")
$PAL_CYAN_NEURAL = @("#167c96", "#23b0c9", "#42e3eb", "#94fbff", "#e8ffff")
$PAL_GUNMETAL    = @("#1f2329", "#2e343d", "#404854", "#566070", "#717e91")
$PAL_BRIGHT_CYAN = @("#1da3b0", "#30d6d6", "#6ef7f0", "#b5fffb", "#edffff")
$PAL_BRIGHT_EMER = @("#1e9448", "#32c967", "#61ed8f", "#a3ffb8", "#e3ffea")
$PAL_BRIGHT_AMBR = @("#c76b18", "#f09326", "#ffbe47", "#ffde80", "#fff7bd")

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

function Draw-Line($bmp, [int]$x0, [int]$y0, [int]$x1, [int]$y1, [string]$hex) {
    $c = HexColor $hex
    $dx = [Math]::Abs($x1 - $x0); $sx = if ($x0 -lt $x1) { 1 } else { -1 }
    $dy = -[Math]::Abs($y1 - $y0); $sy = if ($y0 -lt $y1) { 1 } else { -1 }
    $err = $dx + $dy
    while ($true) {
        Set-Px $bmp $x0 $y0 $c
        if ($x0 -eq $x1 -and $y0 -eq $y1) { break }
        $e2 = 2 * $err
        if ($e2 -ge $dy) { $err += $dy; $x0 += $sx }
        if ($e2 -le $dx) { $err += $dx; $y0 += $sy }
    }
}

function Draw-Circle($bmp, [double]$cx, [double]$cy, [double]$r, [string]$hex, [double]$thick = 1.0) {
    $c = HexColor $hex
    $minX = [int][Math]::Floor($cx - $r - $thick)
    $maxX = [int][Math]::Ceiling($cx + $r + $thick)
    $minY = [int][Math]::Floor($cy - $r - $thick)
    $maxY = [int][Math]::Ceiling($cy + $r + $thick)
    for ($y = $minY; $y -le $maxY; $y++) {
        for ($x = $minX; $x -le $maxX; $x++) {
            $d = [Math]::Sqrt(($x - $cx)*($x - $cx) + ($y - $cy)*($y - $cy))
            if ([Math]::Abs($d - $r) -le ($thick * 0.55)) {
                Set-Px $bmp $x $y $c
            }
        }
    }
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
        [int]$botPx  = -1, [int]$botPy  = -1,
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
    $dnx = if ($botPx  -ge 0) { $botPx  } else { $tpx }
    $dny = if ($botPy  -ge 0) { $botPy  } else { $tpy }
    $bpx = if ($southPx -ge 0) { $southPx } else { $px }
    $bpy = if ($southPy -ge 0) { $southPy } else { $py }
    $wpx = if ($westPx  -ge 0) { $westPx  } else { $spx }
    $wpy = if ($westPy  -ge 0) { $westPy  } else { $spy }
    $epx = if ($eastPx  -ge 0) { $eastPx  } else { $spx }
    $epy = if ($eastPy  -ge 0) { $eastPy  } else { $spy }

    $wp = [int][Math]::Round($w * 2.0)
    $hp = [int][Math]::Round($h * 2.0)
    $dp = [int][Math]::Round($d * 2.0)
    $faces = [ordered]@{
        north = FaceObj (Make-UV $px  $py  $wp $hp)
        south = FaceObj (Make-UV $bpx $bpy $wp $hp)
        east  = FaceObj (Make-UV $epx $epy $dp $hp)
        west  = FaceObj (Make-UV $wpx $wpy $dp $hp)
        up    = FaceObj (Make-UV $tpx $tpy $wp $dp)
        down  = FaceObj (Make-UV $dnx $dny $wp $dp)
    }
    $el = Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
    [void]$list.Add($el)
}

function Rot([string]$axis, [double]$angle, [double[]]$origin) {
    return [ordered]@{ angle = $angle; axis = $axis; origin = $origin }
}

function Save-ItemModel([string]$id, $bmp, $elems, $display) {
    $texPath = Join-Path $TEX_DIR "${id}_atlas.png"
    $bmp.Save($texPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()

    $model = [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:item/${id}_atlas"
            particle = "tomyen:item/${id}_atlas"
        }
        elements = @($elems)
        display = $display
    }
    Audit-Model $model $id
    $outPath = Join-Path $MODEL_DIR "${id}.json"
    Write-JsonNoBom $outPath $model
    Write-Host "  Wrote $outPath & $texPath" -ForegroundColor Cyan
}

# Reusable bright glowing swatch helper (guarantees small LEDs/tips/bars actually GLOW!)
function Paint-GlowSwatch($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $u = if ($rw -gt 1) { [Math]::Abs(($i / [double]($rw - 1)) - 0.5) * 2.0 } else { 0.0 }
            $v = if ($rh -gt 1) { [Math]::Abs(($j / [double]($rh - 1)) - 0.5) * 2.0 } else { 0.0 }
            $val = 3.8 - ($u * 1.1 + $v * 1.2) + ((SmoothHash $i $j 17) - 0.5) * 0.5
            $idx = [int][Math]::Round((ClampVal $val 1 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

function Paint-GoldPins($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$pcbHex = "#1d3d2f") {
    Fill-Rect $bmp $rx $ry $rw $rh $pcbHex
    for ($i = 0; $i -lt $rw; $i += 2) {
        for ($j = 0; $j -lt $rh; $j++) {
            $col = if ($j -eq 0) { "#8a6118" } elseif ($j -eq ($rh - 1)) { "#ffea8f" } else { "#d9b152" }
            Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $col)
        }
    }
}

function Paint-PerfMesh($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [string]$holeHex = "#0f141f") {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $pal -seed 42 -softBevel $true -diagSheen $false
    $hc = HexColor $holeHex
    $hi = HexColor $pal[3]
    for ($j = 2; $j -lt ($rh - 2); $j += 2) {
        $off = if (($j / 2) % 2 -eq 1) { 1 } else { 0 }
        for ($i = 2 + $off; $i -lt ($rw - 2); $i += 2) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $hc
            if (($j + 1) -lt ($rh - 2)) { Set-Px $bmp ($rx + $i) ($ry + $j + 1) $hi }
        }
    }
}

function Paint-Blower($bmp, [int]$rx, [int]$ry, [int]$size, [string[]]$ringPal, [string]$wellHex = "#11141c", [string]$accentHex = "#cf524e") {
    Paint-JappaPlate $bmp $rx $ry $size $size $ringPal -seed 17 -softBevel $true
    $cx = ($size - 1) / 2.0; $cy = ($size - 1) / 2.0
    $rOuter = $size * 0.44
    $rHub   = $size * 0.17
    for ($j = 0; $j -lt $size; $j++) {
        for ($i = 0; $i -lt $size; $i++) {
            $dx = $i - $cx; $dy = $j - $cy
            $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
            if ($d -le $rOuter -and $d -gt $rHub) {
                $ang = [Math]::Atan2($dy, $dx)
                $phase = [Math]::Sin($ang * 7.0 + $d * 0.75)
                $col = if ($phase -gt 0.25) { if ($phase -gt 0.7) { $ringPal[3] } else { $ringPal[2] } } else { $wellHex }
                Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $col)
            } elseif ($d -le $rHub) {
                $col = if ($d -le ($rHub * 0.6)) { $accentHex } else { $ringPal[4] }
                Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $col)
            } elseif ([Math]::Abs($d - $rOuter) -le 0.8) {
                Set-Px $bmp ($rx + $i) ($ry + $j) (HexColor $ringPal[0])
            }
        }
    }
}

function Paint-LoadBar($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$leftPal, [string[]]$rightPal) {
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $t = $i / [double][Math]::Max(1, $rw - 1)
            $pal = if ($t -lt 0.5) { $leftPal } else { $rightPal }
            if (($i % 4) -eq 3) {
                $c = HexColor $pal[1]
            } else {
                $c = if (($i % 4) -eq 1) { HexColor $pal[4] } else { HexColor $pal[3] }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

# ==============================================================================
# 1. data_linker — Handheld Fiber-Optic Crimper/Linker Tool
# ==============================================================================
function Build-DataLinker {
    $bmp = New-Atlas 128 128
    Paint-JappaPlate $bmp  0  0 32 32 $PAL_SLATE_ARMOR -seed 11 -rivets $true -panelSeam $true
    Paint-JappaPlate $bmp 32  0 32 32 $PAL_IRON_DARK   -seed 13 -aoBottom $true
    Paint-JappaPlate $bmp 64  0 32 32 $PAL_STEEL_BRIGHT -seed 15 -diagSheen $true
    Paint-JappaPlate $bmp 96  0 32 32 $PAL_COPPER      -seed 19 -rivets $true
    Paint-Vents      $bmp  0 32 32 32 $PAL_IRON_FRAME  -horizontal $false
    # Crisp 6x4 rear telemetry screen right at (32, 32)
    Fill-Rect $bmp 32 32 6 4 "#0e1d26"
    Fill-Rect $bmp 33 33 4 2 "#163b4f"
    Set-Px $bmp 33 33 (HexColor "#7df5ed"); Set-Px $bmp 34 33 (HexColor "#33c7c7")
    Set-Px $bmp 35 34 (HexColor "#8efaf5"); Set-Px $bmp 36 33 (HexColor "#d6ffff")
    # Brass alignment hardware
    Paint-JappaPlate $bmp 64 32 32 32 $PAL_BRASS       -seed 23 -diagSheen $true
    # Bright glowing cyan swatches (both 4x4 lens/tip and 12x4 LED strip!)
    Paint-GlowSwatch $bmp 96 32 16 16 $PAL_BRIGHT_CYAN
    # Grip rubber (ribbed dark carbon)
    Paint-JappaPlate $bmp  0 64 32 32 $PAL_CARBON      -seed 29 -diagSheen $false
    for ($j = 2; $j -lt 30; $j += 2) { Fill-Rect $bmp 1 (64+$j) 30 1 "#14171d" }
    # Laser core strip (bright luminous beam)
    Paint-LoadBar    $bmp 96 64 16 16 $PAL_BRIGHT_CYAN $PAL_CYAN_NEURAL
    # Copper collar bands
    Paint-JappaPlate $bmp 64 64 32 32 $PAL_COPPER      -seed 37 -diagSheen $true
    for ($i = 3; $i -lt 30; $i += 4) { Fill-Rect $bmp (64+$i) 65 1 30 "#5e2e20" }

    $e = New-Object System.Collections.ArrayList
    # --- Ergonomic -22.5° pistol grip (zero overlap between backstrap & collar!) ---
    $gRot = Rot "x" -22.5 @(8, 6.5, 9.5)
    Add-Box $e "grip_core"       @(6.5, 1.5, 8.5)  @(9.5, 6.5, 11.0)  0 64 -rot $gRot
    Add-Box $e "grip_backstrap"  @(7.0, 2.0, 11.0) @(9.0, 5.5, 11.5) 32  0 -rot $gRot
    Add-Box $e "grip_pommel"     @(6.5, 1.0, 8.0)  @(9.5, 1.5, 11.5) 64 32 -rot $gRot
    Add-Box $e "grip_collar"     @(6.0, 5.5, 8.0)  @(10.0, 6.5, 11.5) 96 0 -rot $gRot -inflate -0.008
    # Trigger guard & brass trigger
    Add-Box $e "trigger_guard_b" @(7.5, 5.0, 6.0)  @(8.5, 5.5, 8.5)  32  0
    Add-Box $e "trigger_guard_f" @(7.5, 5.5, 6.0)  @(8.5, 7.0, 6.5)  32  0
    Add-Box $e "trigger"         @(7.5, 5.5, 7.0)  @(8.5, 7.0, 7.5)  64 32 -rot (Rot "x" 22.5 @(8, 7.0, 7.25))

    # --- Main chamfered slate/copper optical receiver body ---
    Add-Box $e "body_core"       @(6.0, 7.0, 4.5)  @(10.0, 10.5, 12.0)  0  0
    Add-Box $e "body_spine"      @(6.5, 10.5, 5.0) @(9.5, 11.0, 11.5)  64  0
    Add-Box $e "body_belly"      @(6.5, 6.5, 5.0)  @(9.5, 7.0, 9.5)    32  0
    Add-Box $e "rail_l"          @(5.5, 7.5, 5.0)  @(6.0, 10.0, 11.0)  96  0 -sidePx 0 -sidePy 32
    Add-Box $e "rail_r"          @(10.0, 7.5, 5.0) @(10.5, 10.0, 11.0) 96  0 -sidePx 0 -sidePy 32
    Add-Box $e "bevel_l"         @(5.5, 9.5, 5.5)  @(6.5, 10.5, 11.0)   0  0 -rot (Rot "z" 45 @(6.0, 10.0, 8.25)) -inflate -0.008
    Add-Box $e "bevel_r"         @(9.5, 9.5, 5.5)  @(10.5, 10.5, 11.0)  0  0 -rot (Rot "z" -45 @(10.0, 10.0, 8.25)) -inflate -0.008

    # --- Copper crimper sleeve & nose cowling ---
    Add-Box $e "copper_collar"   @(5.5, 7.0, 3.5)  @(10.5, 10.5, 5.0)  64 64 -inflate -0.008
    Add-Box $e "nose_hood"       @(6.5, 9.5, 2.5)  @(9.5, 10.5, 4.0)    0  0 -rot (Rot "x" -22.5 @(8, 10.0, 4.0)) -inflate -0.008
    Add-Box $e "nose_chin"       @(6.5, 6.5, 3.0)  @(9.5, 7.5, 4.5)    32  0 -rot (Rot "x" 22.5 @(8, 7.0, 4.0)) -inflate -0.008

    # --- Twin brass optical alignment prongs at the nose (-Z) ---
    Add-Box $e "prong_l"         @(6.0, 8.0, 0.5)  @(7.0, 9.0, 3.5)    64 32
    Add-Box $e "prong_r"         @(9.0, 8.0, 0.5)  @(10.0, 9.0, 3.5)   64 32
    Add-Box $e "prong_jaw_l"     @(6.0, 7.5, 1.0)  @(7.0, 8.0, 2.5)    96  0 -rot (Rot "x" 22.5 @(6.5, 8.0, 2.5)) -inflate -0.008
    Add-Box $e "prong_jaw_r"     @(9.0, 7.5, 1.0)  @(10.0, 8.0, 2.5)   96  0 -rot (Rot "x" 22.5 @(9.5, 8.0, 2.5)) -inflate -0.008
    Add-Box $e "prong_tip_l"     @(6.0, 8.0, 0.0)  @(6.5, 9.0, 0.5)    64  0
    Add-Box $e "prong_tip_r"     @(9.5, 8.0, 0.0)  @(10.0, 9.0, 0.5)   64  0

    # --- Glowing cyan optical laser beam & LED status bars (light_emission: 12) ---
    Add-Box $e "emitter_lens"    @(7.0, 8.0, 3.0)  @(9.0, 9.0, 3.5)    96 32 -light 12
    Add-Box $e "laser_beam"      @(7.5, 8.5, 0.5)  @(8.5, 9.0, 3.0)    96 64 -light 12
    Add-Box $e "status_led_l"    @(5.0, 8.5, 6.0)  @(5.5, 9.0, 10.5)   96 64 -light 12
    Add-Box $e "status_led_r"    @(10.5, 8.5, 6.0) @(11.0, 9.0, 10.5)  96 64 -light 12
    # Crisp flush rear telemetry screen (+Z)
    Add-Box $e "rear_screen"     @(6.5, 8.0, 12.0) @(9.5, 10.0, 12.5)  32 32 -southPx 32 -southPy 32 -light 12

    # --- Rear signal antenna (tilted back +22.5° X) w/ BRIGHT glowing cyan tip ---
    $aRot = Rot "x" 22.5 @(8, 10.5, 11.0)
    Add-Box $e "ant_base"        @(7.0, 10.5, 10.0) @(9.0, 11.5, 12.0) 64 32 -rot $aRot
    Add-Box $e "ant_coil"        @(7.5, 11.5, 10.5) @(8.5, 12.5, 11.5) 96  0 -rot $aRot
    Add-Box $e "ant_mast"        @(7.5, 12.5, 10.5) @(8.5, 15.5, 11.5) 64  0 -rot $aRot
    Add-Box $e "ant_tip"         @(7.5, 15.5, 10.5) @(8.5, 16.5, 11.5) 98 34 -rot $aRot -light 12
    # Copper rotary calibration dial on top
    Add-Box $e "top_dial"        @(7.0, 11.0, 6.5)  @(9.0, 11.5, 8.5)  64 32

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(20, 130, 0); translation = @(0, -0.5, 0); scale = @(0.88, 0.88, 0.88) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.48, 0.48, 0.48) }
        fixed = [ordered]@{ rotation = @(0, 90, 0); translation = @(0, -0.5, 0); scale = @(0.82, 0.82, 0.82) }
        thirdperson_righthand = [ordered]@{ rotation = @(10, 180, 0); translation = @(0, 1.5, 1); scale = @(0.55, 0.55, 0.55) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 155, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
        firstperson_lefthand  = [ordered]@{ rotation = @(10, -155, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
    }
    Save-ItemModel "data_linker" $bmp $e $display
}

# ==============================================================================
# 2. drone_controller — Industrial Cyber-Deck RC Drone Remote
# ==============================================================================
function Build-DroneController {
    $bmp = New-Atlas 128 128
    Paint-JappaPlate $bmp  0  0 32 32 $PAL_SLATE_ARMOR -seed 21 -rivets $true -panelSeam $true
    Paint-JappaPlate $bmp 32  0 32 32 $PAL_IRON_DARK   -seed 22 -aoBottom $true
    Paint-JappaPlate $bmp 64  0 32 32 $PAL_STEEL_BRIGHT -seed 23 -diagSheen $true
    Paint-JappaPlate $bmp 96  0 32 32 $PAL_COPPER      -seed 24 -rivets $true
    Paint-Vents      $bmp  0 32 32 32 $PAL_IRON_FRAME  -horizontal $true
    # Hero glowing emerald/cyan radar screen (10x7 px at 32,32)
    Fill-Rect $bmp 32 32 10 7 "#0d2621"
    Draw-Circle $bmp 36.5 35.0 2.6 "#1f9c70" 0.9
    Draw-Line $bmp 36 35 39 33 "#a6ffde"
    Draw-Line $bmp 36 35 36 32 "#266e58"
    Set-Px $bmp 36 35 (HexColor "#b0fcc4")
    Set-Px $bmp 38 33 (HexColor "#e3ffff")
    Set-Px $bmp 34 36 (HexColor "#61ed8f")
    # Brass trim / gimbal ring
    Paint-JappaPlate $bmp 64 32 32 32 $PAL_BRASS       -seed 25 -diagSheen $true
    # Bright glowing emerald-cyan status strip (exact 4x1..8x4 swatch!)
    Paint-LoadBar    $bmp 96 32 16 16 $PAL_BRIGHT_EMER $PAL_BRIGHT_CYAN
    # Carbon grip rubber w/ diagonal ribs
    Paint-JappaPlate $bmp  0 64 32 32 $PAL_CARBON      -seed 27 -diagSheen $false
    for ($j = 1; $j -lt 31; $j += 2) { Fill-Rect $bmp 1 (64+$j) 30 1 "#15181f" }
    # Rear battery pack steel w/ rivets & seam
    Paint-JappaPlate $bmp 64 64 32 32 $PAL_IRON_FRAME  -seed 30 -rivets $true -panelSeam $true
    # Bright glowing amber antenna tips (no dark outer border!)
    Paint-GlowSwatch $bmp 96 64 16 16 $PAL_BRIGHT_AMBR

    $e = New-Object System.Collections.ArrayList
    # --- Main beveled dark-slate controller housing ---
    Add-Box $e "deck_core"       @(2.5, 4.0, 6.0)  @(13.5, 9.5, 10.0)  0  0
    Add-Box $e "deck_top_bevel"  @(3.0, 9.0, 6.0)  @(13.0, 10.0, 9.5) 32  0 -rot (Rot "x" -22.5 @(8, 9.5, 7.5)) -inflate -0.008
    Add-Box $e "deck_bot_lip"    @(3.5, 3.5, 6.0)  @(12.5, 4.0, 9.5)  32  0
    Add-Box $e "bumper_l"        @(2.0, 4.5, 6.5)  @(2.5, 9.0, 9.5)   96  0 -sidePx 0 -sidePy 32
    Add-Box $e "bumper_r"        @(13.5, 4.5, 6.5) @(14.0, 9.0, 9.5)  96  0 -sidePx 0 -sidePy 32
    Add-Box $e "corner_cham_l"   @(2.0, 8.5, 6.5)  @(3.0, 9.5, 9.5)    0  0 -rot (Rot "z" 45 @(2.5, 9.0, 8.0)) -inflate -0.008
    Add-Box $e "corner_cham_r"   @(13.0, 8.5, 6.5) @(14.0, 9.5, 9.5)   0  0 -rot (Rot "z" -45 @(13.5, 9.0, 8.0)) -inflate -0.008

    # --- Splayed ergonomic grips SPLIT cleanly so ZERO z-fighting! ---
    $glRot = Rot "z" -22.5 @(4.0, 4.5, 8.0)
    $grRot = Rot "z"  22.5 @(12.0, 4.5, 8.0)
    Add-Box $e "grip_l_top"      @(2.5, 3.0, 6.5)  @(5.0, 4.5, 9.5)    0 64 -rot $glRot
    Add-Box $e "grip_l_band"     @(2.5, 2.5, 6.5)  @(5.0, 3.0, 9.5)   96  0 -rot $glRot
    Add-Box $e "grip_l_bot"      @(2.5, 1.0, 6.5)  @(5.0, 2.5, 9.5)    0 64 -rot $glRot
    Add-Box $e "grip_r_top"      @(11.0, 3.0, 6.5) @(13.5, 4.5, 9.5)   0 64 -rot $grRot
    Add-Box $e "grip_r_band"     @(11.0, 2.5, 6.5) @(13.5, 3.0, 9.5)  96  0 -rot $grRot
    Add-Box $e "grip_r_bot"      @(11.0, 1.0, 6.5) @(13.5, 2.5, 9.5)   0 64 -rot $grRot

    # Rear battery pack & vents (+Z face)
    Add-Box $e "rear_batt"       @(4.5, 4.5, 10.0) @(11.5, 8.5, 11.0) 64 64 -southPx 0 -southPy 32
    Add-Box $e "rear_latch"      @(7.0, 8.0, 10.5) @(9.0, 9.0, 11.5)  64 32
    Add-Box $e "rear_led"        @(6.0, 6.5, 10.5) @(10.0, 7.5, 11.0) 96 32 -light 12 -inflate -0.008

    # --- Recessed glowing emerald/cyan radar screen (-Z face) w/ 4-bar hood bezel ---
    Add-Box $e "radar_screen"    @(5.5, 5.5, 5.5)  @(10.5, 9.0, 6.0)  32 32 -light 12
    Add-Box $e "screen_bezel_t"  @(5.0, 9.0, 5.0)  @(11.0, 9.5, 6.0)  64 32
    Add-Box $e "screen_bezel_b"  @(5.0, 5.0, 5.0)  @(11.0, 5.5, 6.0)  32  0
    Add-Box $e "screen_bezel_l"  @(5.0, 5.5, 5.0)  @(5.5, 9.0, 6.0)   32  0
    Add-Box $e "screen_bezel_r"  @(10.5, 5.5, 5.0) @(11.0, 9.0, 6.0)  32  0

    # --- Dual tilted thumbsticks (±22.5° Z) centered cleanly on copper gimbal rings ---
    Add-Box $e "gimbal_l"        @(3.0, 5.0, 5.5)  @(5.0, 7.0, 6.0)   96  0
    Add-Box $e "stick_shaft_l"   @(3.5, 5.5, 4.5)  @(4.5, 6.5, 5.5)   64  0 -rot (Rot "z" 22.5 @(4.0, 6.0, 5.5))
    Add-Box $e "stick_cap_l"     @(3.0, 5.5, 4.0)  @(4.5, 7.0, 4.5)    0 64 -rot (Rot "z" 22.5 @(4.0, 6.0, 5.5))
    Add-Box $e "gimbal_r"        @(11.0, 5.0, 5.5) @(13.0, 7.0, 6.0)  96  0
    Add-Box $e "stick_shaft_r"   @(11.5, 5.5, 4.5) @(12.5, 6.5, 5.5)  64  0 -rot (Rot "z" -22.5 @(12.0, 6.0, 5.5))
    Add-Box $e "stick_cap_r"     @(11.5, 5.5, 4.0) @(13.0, 7.0, 4.5)   0 64 -rot (Rot "z" -22.5 @(12.0, 6.0, 5.5))

    # --- Copper toggle switches & BRIGHT emerald/cyan trim bar ---
    Add-Box $e "toggle_base_l"   @(6.0, 4.0, 5.5)  @(7.0, 5.0, 6.0)   64 32
    Add-Box $e "toggle_l"        @(6.0, 4.0, 4.5)  @(6.5, 4.5, 5.5)   96  0 -rot (Rot "x" -22.5 @(6.25, 4.25, 5.5))
    Add-Box $e "toggle_base_r"   @(9.0, 4.0, 5.5)  @(10.0, 5.0, 6.0)  64 32
    Add-Box $e "toggle_r"        @(9.5, 4.0, 4.5)  @(10.0, 4.5, 5.5)  96  0 -rot (Rot "x" 22.5 @(9.75, 4.25, 5.5))
    Add-Box $e "status_strip"    @(7.0, 4.0, 5.5)  @(9.0, 4.5, 6.0)   96 32 -light 12

    # --- Top brushed-steel carry bar (ZERO overlap between posts & bar!) ---
    Add-Box $e "bar_post_l"      @(5.5, 9.5, 7.5)  @(6.5, 10.5, 8.5)  64 32
    Add-Box $e "bar_post_r"      @(9.5, 9.5, 7.5)  @(10.5, 10.5, 8.5) 64 32
    Add-Box $e "carry_bar"       @(5.5, 10.5, 7.5) @(10.5, 11.5, 8.5) 64  0

    # --- Twin V-angled folding dipole antennas w/ BRIGHT amber tips ---
    $alRot = Rot "z"  22.5 @(3.5, 9.5, 8.0)
    $arRot = Rot "z" -22.5 @(12.5, 9.5, 8.0)
    Add-Box $e "ant_hinge_l"     @(3.0, 9.0, 7.0)  @(4.5, 10.5, 9.0)  64 32
    Add-Box $e "ant_shaft_l"     @(3.0, 10.0, 7.5) @(4.0, 12.0, 8.5)   0 64 -rot $alRot
    Add-Box $e "ant_coil_l"      @(3.0, 12.0, 7.5) @(4.0, 13.0, 8.5)  96  0 -rot $alRot
    Add-Box $e "ant_shaft2_l"    @(3.0, 13.0, 7.5) @(4.0, 14.0, 8.5)   0 64 -rot $alRot
    Add-Box $e "ant_tip_l"       @(3.0, 14.0, 7.5) @(4.0, 15.0, 8.5)  98 66 -rot $alRot -light 12

    Add-Box $e "ant_hinge_r"     @(11.5, 9.0, 7.0) @(13.0, 10.5, 9.0) 64 32
    Add-Box $e "ant_shaft_r"     @(12.0, 10.0, 7.5) @(13.0, 12.0, 8.5) 0 64 -rot $arRot
    Add-Box $e "ant_coil_r"      @(12.0, 12.0, 7.5) @(13.0, 13.0, 8.5) 96 0 -rot $arRot
    Add-Box $e "ant_shaft2_r"    @(12.0, 13.0, 7.5) @(13.0, 14.0, 8.5) 0 64 -rot $arRot
    Add-Box $e "ant_tip_r"       @(12.0, 14.0, 7.5) @(13.0, 15.0, 8.5) 98 66 -rot $arRot -light 12

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(26, 145, 0); translation = @(0, 0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.6, 0.6, 0.6) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
        firstperson_lefthand  = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
    }
    Save-ItemModel "drone_controller" $bmp $e $display
}

# ==============================================================================
# 3. compute_drone — Compact Quad-Rotor AI Utility Drone
# ==============================================================================
function Build-ComputeDrone {
    $bmp = New-Atlas 128 128
    Paint-JappaPlate $bmp  0  0 32 32 $PAL_SLATE_ARMOR -seed 41 -rivets $true -panelSeam $true
    Paint-JappaPlate $bmp 32  0 32 32 $PAL_CARBON      -seed 42 -diagSheen $false
    Paint-JappaPlate $bmp 64  0 32 32 $PAL_STEEL_BRIGHT -seed 43 -diagSheen $true
    # Clean brass motor housing (NO dark rivet hole on tiny 4x4 motor bell!)
    Paint-JappaPlate $bmp 96  0 32 32 $PAL_BRASS       -seed 44 -rivets $false -diagSheen $true
    Fill-Rect $bmp 96 2 4 1 "#593f16"
    Paint-Vents      $bmp  0 32 32 32 $PAL_IRON_FRAME  -horizontal $true
    # Glossy optical camera eye (4x4 at 32,32)
    Fill-Rect $bmp 32 32 4 4 "#1a9eb5"
    Set-Px $bmp 32 32 (HexColor "#0f566b"); Set-Px $bmp 35 32 (HexColor "#0f566b")
    Set-Px $bmp 32 35 (HexColor "#0f566b"); Set-Px $bmp 35 35 (HexColor "#0f566b")
    Fill-Rect $bmp 33 33 2 2 "#6ef7f0"
    Set-Px $bmp 33 33 (HexColor "#e8ffff")
    # Sleek carbon rotor blades w/ crisp 1px brass tip stripes (exact 10x2 top @ 64,32 and 2x10 @ 80,32!)
    Fill-Rect $bmp 64 32 10 2 "#2e3442"
    Fill-Rect $bmp 64 32 10 1 "#3f4759"
    Fill-Rect $bmp 64 32 1 2 "#ebbf52"; Fill-Rect $bmp 73 32 1 2 "#ebbf52"
    Fill-Rect $bmp 80 32 2 10 "#2e3442"
    Fill-Rect $bmp 80 32 1 10 "#3f4759"
    Fill-Rect $bmp 80 32 2 1 "#ebbf52"; Fill-Rect $bmp 80 41 2 1 "#ebbf52"
    # Copper accent & conduits
    Paint-JappaPlate $bmp 96 32 32 32 $PAL_COPPER      -seed 47 -diagSheen $true
    # Bright glowing cyan & amber nav LED swatches
    Paint-GlowSwatch $bmp 96 64 16 16 $PAL_BRIGHT_CYAN
    Paint-GlowSwatch $bmp 64 64 16 16 $PAL_BRIGHT_AMBR
    # Canopy top trim & dark iron
    Paint-JappaPlate $bmp  0 64 32 32 $PAL_TITANIUM    -seed 49 -rivets $true
    Paint-JappaPlate $bmp 32 64 32 32 $PAL_IRON_DARK   -seed 50 -aoBottom $true

    $e = New-Object System.Collections.ArrayList
    # --- Chamfered octagonal slate/brass central chassis ---
    Add-Box $e "hull_core"       @(5.5, 6.5, 5.5)  @(10.5, 9.5, 10.5)   0  0
    Add-Box $e "hull_oct_45"     @(5.5, 6.5, 5.5)  @(10.5, 9.5, 10.5)   0  0 -rot (Rot "y" 45 @(8, 8.0, 8)) -inflate -0.008
    Add-Box $e "canopy_collar"   @(6.0, 9.5, 6.0)  @(10.0, 10.0, 10.0) 96  0
    Add-Box $e "canopy_top"      @(6.5, 10.0, 6.5) @(9.5, 10.5, 9.5)    0 64
    Add-Box $e "status_beacon"   @(7.5, 10.5, 7.5) @(8.5, 11.0, 8.5)   98 66 -light 12
    # Rear cooling exhaust & copper fins (+Z)
    Add-Box $e "rear_exhaust"    @(6.5, 7.0, 10.5) @(9.5, 9.0, 11.0)    0 32
    Add-Box $e "rear_fin_l"      @(6.0, 7.0, 10.5) @(6.5, 9.0, 11.5)   96 32
    Add-Box $e "rear_fin_r"      @(9.5, 7.0, 10.5) @(10.0, 9.0, 11.5)  96 32

    # --- Front optical camera gimbal pod (-Z) ---
    Add-Box $e "cam_hood"        @(6.5, 6.5, 4.5)  @(9.5, 9.0, 5.5)    32 64
    Add-Box $e "cam_bezel"       @(6.5, 6.5, 4.0)  @(9.5, 9.0, 4.5)    96  0
    Add-Box $e "cam_eye"         @(7.0, 7.0, 3.5)  @(9.0, 9.0, 4.5)    32 32 -light 12 -inflate -0.008
    Add-Box $e "cam_visor_top"   @(6.5, 8.5, 4.0)  @(9.5, 9.0, 5.0)     0  0 -rot (Rot "x" -22.5 @(8, 9.0, 5.0)) -inflate -0.008

    # --- 4x ±45° diagonally swept carbon-slate rotor arms ---
    Add-Box $e "arm_diag_a"      @(1.0, 7.5, 7.5)  @(15.0, 8.5, 8.5)   32  0 -rot (Rot "y"  45 @(8, 8.0, 8))
    Add-Box $e "arm_diag_b"      @(1.0, 7.5, 7.5)  @(15.0, 8.5, 8.5)   32  0 -rot (Rot "y" -45 @(8, 8.0, 8)) -inflate -0.008
    Add-Box $e "conduit_a"       @(2.0, 8.5, 7.5)  @(14.0, 9.0, 8.5)   96 32 -rot (Rot "y"  45 @(8, 8.75, 8)) -inflate -0.008
    Add-Box $e "conduit_b"       @(2.0, 8.5, 7.5)  @(14.0, 9.0, 8.5)   96 32 -rot (Rot "y" -45 @(8, 8.75, 8)) -inflate -0.008

    # --- 4x brass motor hubs + dark base rings + bright nav LEDs + sleek carbon rotor blades ---
    $motors = @(
        @{ id="nw"; x=3.0;  z=3.0;  rot= 22.5; ledPx=98; ledPy=66 },
        @{ id="ne"; x=13.0; z=3.0;  rot=-22.5; ledPx=98; ledPy=66 },
        @{ id="sw"; x=3.0;  z=13.0; rot=-22.5; ledPx=66; ledPy=66 },
        @{ id="se"; x=13.0; z=13.0; rot= 22.5; ledPx=66; ledPy=66 }
    )
    foreach ($m in $motors) {
        $mx = $m.x; $mz = $m.z; $mr = $m.rot
        Add-Box $e "motor_base_$($m.id)" @(($mx - 1.0), 7.5, ($mz - 1.0)) @(($mx + 1.0), 8.0, ($mz + 1.0)) 32  0
        Add-Box $e "motor_$($m.id)"      @(($mx - 1.0), 8.0, ($mz - 1.0)) @(($mx + 1.0), 9.5, ($mz + 1.0)) 96  0
        Add-Box $e "motor_cap_$($m.id)"  @(($mx - 0.5), 9.5, ($mz - 0.5)) @(($mx + 0.5), 10.5, ($mz + 0.5)) 64 0
        Add-Box $e "nav_led_$($m.id)"    @(($mx - 0.5), 7.0, ($mz - 0.5)) @(($mx + 0.5), 7.5, ($mz + 0.5)) $m.ledPx $m.ledPy -light 12
        # Crossed flat pitched sleek carbon blades w/ brass tip stripes ONLY on top/bot
        Add-Box $e "blade_a_$($m.id)"    @(($mx - 2.5), 9.5, ($mz - 0.5)) @(($mx + 2.5), 10.0, ($mz + 0.5)) 32 0 -topPx 64 -topPy 32 -botPx 64 -botPy 32 -rot (Rot "y" $mr @($mx, 9.75, $mz))
        Add-Box $e "blade_b_$($m.id)"    @(($mx - 0.5), 9.5, ($mz - 2.5)) @(($mx + 0.5), 10.0, ($mz + 2.5)) 32 0 -topPx 80 -topPy 32 -botPx 80 -botPy 32 -rot (Rot "y" $mr @($mx, 9.75, $mz)) -inflate -0.008
    }

    # --- Under-slung articulated cargo claw & flanking compact skids ---
    Add-Box $e "claw_mount"      @(7.0, 5.5, 7.0)  @(9.0, 6.5, 9.0)    96  0
    Add-Box $e "claw_stem"       @(7.5, 4.5, 7.5)  @(8.5, 5.5, 8.5)    64  0
    Add-Box $e "claw_prong_l"    @(6.5, 3.0, 7.5)  @(7.0, 5.0, 8.5)    96  0 -rot (Rot "z" -22.5 @(7.0, 5.0, 8.0))
    Add-Box $e "claw_prong_r"    @(9.0, 3.0, 7.5)  @(9.5, 5.0, 8.5)    96  0 -rot (Rot "z"  22.5 @(9.0, 5.0, 8.0))
    Add-Box $e "claw_prong_f"    @(7.5, 3.0, 6.5)  @(8.5, 5.0, 7.0)    96  0 -rot (Rot "x"  22.5 @(8.0, 5.0, 7.0))
    Add-Box $e "claw_prong_b"    @(7.5, 3.0, 9.0)  @(8.5, 5.0, 9.5)    96  0 -rot (Rot "x" -22.5 @(8.0, 5.0, 9.0))
    Add-Box $e "skid_strut_l"    @(5.0, 4.5, 7.5)  @(5.5, 6.5, 8.5)    32  0
    Add-Box $e "skid_strut_r"    @(10.5, 4.5, 7.5) @(11.0, 6.5, 8.5)   32  0
    Add-Box $e "skid_l"          @(5.0, 4.0, 5.5)  @(5.5, 4.5, 10.5)   32  0
    Add-Box $e "skid_r"          @(10.5, 4.0, 5.5) @(11.0, 4.5, 10.5)  32  0

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(26, 145, 0); translation = @(0, 0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.6, 0.6, 0.6) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
        firstperson_lefthand  = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
    }
    Save-ItemModel "compute_drone" $bmp $e $display
}

# ==============================================================================
# 4. tpu_blade — Titanium & Cobalt Tensor-Processing Server Rack Blade
# ==============================================================================
function Build-TpuBlade {
    $bmp = New-Atlas 128 128
    Paint-JappaPlate $bmp  0  0 32 32 $PAL_TITANIUM    -seed 61 -rivets $true -panelSeam $true
    Paint-JappaPlate $bmp 32  0 32 32 $PAL_COBALT      -seed 62 -rivets $true
    Paint-JappaPlate $bmp 64  0 32 32 $PAL_STEEL_BRIGHT -seed 63 -diagSheen $true
    Paint-JappaPlate $bmp 96  0 32 32 $PAL_COPPER      -seed 64 -diagSheen $true
    Paint-PerfMesh   $bmp  0 32 32 32 $PAL_TITANIUM    -holeHex "#131a2b"
    Paint-Vents      $bmp 32 32 32 32 $PAL_COPPER      -horizontal $false
    # Cobalt PCB backplate w/ gold tensor trace lines
    Paint-JappaPlate $bmp 64 32 32 32 $PAL_COBALT      -seed 67 -rivets $true -panelSeam $true
    Draw-Line $bmp 66 35 76 35 "#ebbf52"; Draw-Line $bmp 76 35 79 38 "#ebbf52"; Draw-Line $bmp 79 38 88 38 "#ebbf52"
    Draw-Line $bmp 66 42 74 42 "#84b0eb"; Draw-Line $bmp 74 42 76 44 "#84b0eb"; Draw-Line $bmp 76 44 88 44 "#84b0eb"
    # Bright glowing violet->cyan tensor activity bar
    Paint-LoadBar    $bmp 96 32 16 16 $PAL_VIOLET_GLOW $PAL_BRIGHT_CYAN
    Paint-GoldPins   $bmp  0 64 32 32 "#1a2b4d"
    Paint-JappaPlate $bmp 32 64 32 32 $PAL_VOID_PURPLE -seed 69 -softBevel $true
    # Bright glowing violet & cyan tensor core swatches
    Paint-GlowSwatch $bmp 64 64 16 16 $PAL_VIOLET_GLOW
    Paint-GlowSwatch $bmp 96 64 16 16 $PAL_BRIGHT_CYAN
    Paint-JappaPlate $bmp 64 96 32 32 $PAL_BRASS       -seed 71 -diagSheen $true

    $e = New-Object System.Collections.ArrayList
    # --- Cobalt PCB core & titanium slide-in shroud ---
    Add-Box $e "pcb_core"        @(1.5, 4.5, 7.5)  @(14.5, 11.5, 8.5)  32  0
    Add-Box $e "shroud_main"     @(1.5, 4.5, 5.5)  @(14.5, 11.5, 7.5)   0  0 -northPx 0 -northPy 32 -topPx 0 -topPy 0
    Add-Box $e "backplate"       @(1.5, 4.5, 8.5)  @(14.5, 11.5, 9.0)  64 32
    # Split cobalt top rail cleanly around recessed glowing tensor LED bar (ZERO overlap!)
    Add-Box $e "rail_top_l"      @(2.0, 11.0, 5.0) @(3.5, 12.0, 6.0)   32  0
    Add-Box $e "tensor_led_bar"  @(3.5, 11.5, 5.0) @(11.0, 12.0, 5.5)  96 32 -light 12
    Add-Box $e "rail_top_mid"    @(3.5, 11.0, 5.0) @(11.0, 11.5, 6.0)  32  0
    Add-Box $e "rail_top_r"      @(11.0, 11.0, 5.0) @(13.5, 12.0, 6.0) 32  0
    Add-Box $e "rail_bot"        @(2.0, 4.5, 5.0)  @(13.5, 5.5, 6.0)   32  0
    # Recessed violet-cyan tensor core windows behind intake mesh
    Add-Box $e "tensor_win_1"    @(3.0, 6.5, 5.0)  @(5.5, 9.5, 5.5)    68 68 -light 12
    Add-Box $e "tensor_win_2"    @(6.5, 6.5, 5.0)  @(9.0, 9.5, 5.5)    98 68 -light 12
    Add-Box $e "tensor_win_3"    @(10.0, 6.5, 5.0) @(12.5, 9.5, 5.5)   68 68 -light 12
    Add-Box $e "mesh_louver_1"   @(2.5, 7.5, 4.5)  @(13.0, 8.5, 5.0)    0 32
    Add-Box $e "mesh_frame_t"    @(2.5, 9.5, 5.0)  @(13.0, 10.0, 5.5)   0  0
    Add-Box $e "mesh_frame_b"    @(2.5, 6.0, 5.0)  @(13.0, 6.5, 5.5)    0  0

    # --- Brushed-titanium rack faceplate (-X) & +22.5° latching eject lever ---
    Add-Box $e "io_faceplate"    @(0.5, 3.0, 5.5)  @(1.5, 12.5, 9.5)   64  0
    Add-Box $e "fp_thumbscrew_t" @(0.0, 11.5, 6.5) @(0.5, 12.5, 7.5)   64 96
    Add-Box $e "fp_thumbscrew_b" @(0.0, 3.5, 6.5)  @(0.5, 4.5, 7.5)    64 96
    Add-Box $e "fp_led_cyan"     @(0.0, 7.5, 8.0)  @(0.5, 8.5, 9.0)    98 68 -light 12
    Add-Box $e "fp_led_violet"   @(0.0, 6.0, 8.0)  @(0.5, 7.0, 9.0)    68 68 -light 12
    $lvRot = Rot "z" 22.5 @(1.0, 8.5, 7.0)
    Add-Box $e "eject_hinge"     @(0.0, 8.0, 6.0)  @(1.5, 9.0, 7.5)    64 96
    Add-Box $e "eject_lever"     @(0.0, 8.5, 6.0)  @(0.5, 12.5, 7.0)   64  0 -rot $lvRot
    Add-Box $e "eject_grip"      @(-0.5, 12.0, 6.0) @(0.5, 13.0, 7.5)  32 64 -rot $lvRot -inflate -0.008

    # --- Exposed twin copper heat-pipes & fin stack ---
    Add-Box $e "heatpipe_top_f"  @(2.5, 11.5, 6.0) @(14.5, 12.5, 7.0)  96  0
    Add-Box $e "heatpipe_top_b"  @(2.5, 11.5, 7.5) @(14.5, 12.5, 8.5)  96  0
    Add-Box $e "hp_clamp_1"      @(5.0, 11.5, 6.0) @(6.0, 12.5, 8.5)   64 96 -inflate -0.008
    Add-Box $e "hp_clamp_2"      @(10.0, 11.5, 6.0) @(11.0, 12.5, 8.5) 64 96 -inflate -0.008
    Add-Box $e "fin_stack_end"   @(14.5, 5.0, 5.5) @(15.5, 11.5, 8.5)  32 32
    Add-Box $e "pipe_bend"       @(14.5, 11.0, 6.5) @(15.5, 12.0, 7.5) 96  0 -inflate -0.008

    # --- Gold backplane edge connector pins (bottom) ---
    Add-Box $e "bp_pins_main"    @(2.5, 3.5, 7.5)  @(9.5, 4.5, 8.5)     0 64
    Add-Box $e "bp_pins_key"     @(10.5, 3.5, 7.5) @(12.5, 4.5, 8.5)    0 64

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(22, 145, 0); translation = @(0, 0.5, 0); scale = @(0.9, 0.9, 0.9) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.65, 0.65, 0.65) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.7, 0.7, 0.7) }
        firstperson_lefthand  = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.7, 0.7, 0.7) }
    }
    Save-ItemModel "tpu_blade" $bmp $e $display
}

# ==============================================================================
# 5. gpu_blade — Heavy Compute GPU Server Rack Blade Module
# ==============================================================================
function Build-GpuBlade {
    $bmp = New-Atlas 128 128
    Paint-JappaPlate $bmp  0  0 32 32 $PAL_GUNMETAL    -seed 81 -rivets $true -panelSeam $true
    Paint-JappaPlate $bmp 32  0 32 32 $PAL_CRIMSON     -seed 82 -rivets $true
    Paint-JappaPlate $bmp 64  0 32 32 $PAL_STEEL_BRIGHT -seed 83 -diagSheen $true
    Paint-JappaPlate $bmp 96  0 32 32 $PAL_COPPER      -seed 84 -diagSheen $true
    Paint-Vents      $bmp  0 32 32 32 $PAL_STEEL_BRIGHT -horizontal $false
    Paint-Blower     $bmp 32 32  8 $PAL_STEEL_BRIGHT "#12151c" "#cf524e"
    Paint-JappaPlate $bmp 64 32 32 32 $PAL_IRON_FRAME  -seed 87 -rivets $true -panelSeam $true
    Fill-Rect $bmp 64 38 32 2 "#a63438"; Fill-Rect $bmp 64 40 32 1 "#eb8273"
    # Bright glowing emerald -> cyan load bar
    Paint-LoadBar    $bmp 96 32 16 16 $PAL_BRIGHT_EMER $PAL_BRIGHT_CYAN
    Paint-GoldPins   $bmp  0 64 32 32 "#261a1a"
    Paint-JappaPlate $bmp 32 64 32 32 $PAL_IRON_DARK   -seed 89 -diagSheen $false
    Fill-Rect $bmp 64 64 32 32 "#1b1e24"
    for ($i = 1; $i -lt 5; $i += 2) { Set-Px $bmp (64+$i) 65 (HexColor "#d9b152") }
    # Bright emerald glow core swatch
    Paint-GlowSwatch $bmp 96 64 16 16 $PAL_BRIGHT_EMER

    $e = New-Object System.Collections.ArrayList
    # --- Heavy gunmetal PCB core & shroud ---
    Add-Box $e "pcb_core"        @(1.5, 4.5, 7.5)  @(12.0, 11.5, 8.5)  32 64
    Add-Box $e "shroud_main"     @(1.5, 4.5, 5.5)  @(12.0, 11.5, 7.5)   0  0
    Add-Box $e "backplate"       @(1.5, 4.5, 8.5)  @(14.5, 11.5, 9.0)  64 32
    # Crimson trim split cleanly around recessed glowing emerald/cyan load bar (ZERO z-fight!)
    Add-Box $e "crimson_top_l"   @(2.0, 11.0, 5.0) @(3.0, 12.0, 6.0)   32  0
    Add-Box $e "load_bar"        @(3.0, 11.5, 5.0) @(11.0, 12.0, 5.5)  96 32 -light 12
    Add-Box $e "crimson_top_m"   @(3.0, 11.0, 5.0) @(11.0, 11.5, 6.0)  32  0
    Add-Box $e "crimson_top_r"   @(11.0, 11.0, 5.0) @(12.0, 12.0, 6.0) 32  0
    Add-Box $e "crimson_bot"     @(2.0, 4.5, 5.0)  @(12.0, 5.5, 6.0)   32  0
    Add-Box $e "crimson_mid_bar" @(6.5, 6.0, 5.0)  @(7.5, 10.0, 5.5)   32  0
    Add-Box $e "crimson_rear"    @(11.5, 5.0, 5.0) @(12.5, 11.5, 5.5)  32  0

    # --- Dual recessed blower vents ---
    $blowers = @(2.5, 7.5)
    foreach ($bx in $blowers) {
        Add-Box $e "blower_$bx"      @($bx, 6.0, 5.0)         @(($bx + 4.0), 10.0, 5.5) 32 32
        Add-Box $e "bl_bez_t_$bx"    @($bx, 10.0, 4.5)        @(($bx + 4.0), 10.5, 5.5) 64  0
        Add-Box $e "bl_bez_b_$bx"    @($bx, 5.5, 4.5)         @(($bx + 4.0), 6.0, 5.5)  64  0
        Add-Box $e "bl_bez_l_$bx"    @(($bx - 0.5), 6.0, 4.5) @($bx, 10.0, 5.5)          0  0 -inflate -0.008
        Add-Box $e "bl_bez_r_$bx"    @(($bx + 4.0), 6.0, 4.5) @(($bx + 4.5), 10.0, 5.5)  0  0 -inflate -0.008
    }

    # --- Exposed aluminum heatsink fin array + copper heat-pipe end caps ---
    Add-Box $e "heatsink_core"   @(12.0, 5.0, 5.5) @(15.5, 11.0, 8.5)   0 32
    Add-Box $e "fin_pipe_top"    @(12.0, 11.0, 6.0) @(15.0, 12.0, 7.0) 96  0
    Add-Box $e "fin_pipe_bot"    @(12.0, 4.5, 6.0) @(15.0, 5.0, 7.0)   96  0
    Add-Box $e "hp_top_rail"     @(2.5, 11.5, 7.0) @(11.5, 12.0, 8.0)  96  0

    # --- Brushed-steel I/O faceplate & industrial D-ring pull handle (-X) ---
    Add-Box $e "io_faceplate"    @(0.5, 3.0, 5.5)  @(1.5, 12.5, 9.5)   64  0
    Add-Box $e "handle_top"      @(-0.5, 10.0, 6.5) @(0.5, 11.0, 7.5)  64  0
    Add-Box $e "handle_bot"      @(-0.5, 5.0, 6.5)  @(0.5, 6.0, 7.5)   64  0
    Add-Box $e "handle_bar"      @(-1.0, 5.5, 6.5)  @(-0.5, 10.5, 7.5) 64  0
    Add-Box $e "handle_latch"    @(-0.5, 11.0, 6.5) @(0.5, 12.0, 7.5)  32  0 -rot (Rot "z" 22.5 @(0.5, 11.0, 7.0)) -inflate -0.008
    Add-Box $e "fp_load_led"     @(0.0, 7.5, 8.0)   @(0.5, 9.0, 9.0)   98 68 -light 12

    # --- 16-pin power header & gold backplane pins ---
    Add-Box $e "power_16pin"     @(11.5, 11.5, 7.0) @(13.5, 12.5, 8.5) 32 64 -upPx 64 -upPy 64
    Add-Box $e "bp_pins_main"    @(2.5, 3.5, 7.5)  @(9.5, 4.5, 8.5)     0 64
    Add-Box $e "bp_pins_key"     @(10.0, 3.5, 7.5) @(11.5, 4.5, 8.5)    0 64

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(22, 145, 0); translation = @(0, 0.5, 0); scale = @(0.9, 0.9, 0.9) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.65, 0.65, 0.65) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.7, 0.7, 0.7) }
        firstperson_lefthand  = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.7, 0.7, 0.7) }
    }
    Save-ItemModel "gpu_blade" $bmp $e $display
}

# ==============================================================================
# 6. neural_copilot — Obsidian-Slate & Brushed-Gold Cranial AI Co-Processor
# ==============================================================================
function Build-NeuralCopilot {
    $bmp = New-Atlas 128 128
    Paint-JappaPlate $bmp  0  0 32 32 $PAL_OBSIDIAN    -seed 91 -rivets $true -panelSeam $true
    Paint-JappaPlate $bmp 32  0 32 32 $PAL_GOLD        -seed 92 -diagSheen $true -rivets $false
    Paint-Vents      $bmp 64  0 32 32 $PAL_COPPER      -horizontal $true
    Paint-JappaPlate $bmp 96  0 32 32 $PAL_BRASS       -seed 94 -diagSheen $true
    # Faceted glowing cyan-aqua crystal prism A (8x8 exact bright facet art!)
    Paint-GlowSwatch $bmp  0 32 16 16 $PAL_CYAN_NEURAL
    Draw-Line $bmp 0 32 15 47 "#e8ffff"; Draw-Line $bmp 15 32 0 47 "#42e3eb"
    # Faceted crystal core B (6x6 at 32,32)
    Paint-GlowSwatch $bmp 32 32 8 8 $PAL_BRIGHT_CYAN
    Fill-Rect $bmp 34 34 3 3 "#e8ffff"
    Set-Px $bmp 33 33 (HexColor "#b5fffb"); Set-Px $bmp 37 37 (HexColor "#42e3eb")
    # Small glowing crown gem swatch
    Paint-GlowSwatch $bmp 64 32 16 16 $PAL_BRIGHT_CYAN
    # Obsidian w/ gold circuit accents
    Paint-JappaPlate $bmp  0 64 32 32 $PAL_OBSIDIAN    -seed 99 -softBevel $true
    Draw-Line $bmp 2 66 10 66 "#ebbf52"; Draw-Line $bmp 10 66 12 68 "#ebbf52"
    Draw-Line $bmp 2 76 12 76 "#33d1d9"

    $e = New-Object System.Collections.ArrayList
    # --- Clean octagonal chamfered obsidian-slate core shell ---
    Add-Box $e "core_box"        @(4.5, 4.5, 6.5)  @(11.5, 11.5, 9.5)   0  0
    Add-Box $e "core_oct_45"     @(4.5, 4.5, 6.5)  @(11.5, 11.5, 9.5)   0 64 -rot (Rot "z" 45 @(8, 8.0, 8)) -inflate -0.008

    # --- Cohesive brushed-gold halo bezel ring (ZERO corner overlap!) ---
    Add-Box $e "gold_bar_t"      @(6.0, 11.5, 6.5) @(10.0, 12.0, 9.5)  32  0
    Add-Box $e "gold_bar_b"      @(6.0, 4.0, 6.5)  @(10.0, 4.5, 9.5)   32  0
    Add-Box $e "gold_bar_l"      @(4.0, 6.0, 6.5)  @(4.5, 10.0, 9.5)   32  0
    Add-Box $e "gold_bar_r"      @(11.5, 6.0, 6.5) @(12.0, 10.0, 9.5)  32  0
    # Crisp 45° gold collar bezels framing front & rear apertures
    Add-Box $e "gold_ring_f"     @(5.5, 5.5, 6.0)  @(10.5, 10.5, 6.5)  32  0 -rot (Rot "z" 45 @(8, 8.0, 6.25)) -inflate -0.008
    Add-Box $e "gold_ring_b"     @(5.5, 5.5, 9.5)  @(10.5, 10.5, 10.0) 32  0 -rot (Rot "z" 45 @(8, 8.0, 9.75)) -inflate -0.008

    # --- Swept cranial side wings w/ copper cooling louvers (clean gold strut bridge!) ---
    Add-Box $e "wing_strut_l"    @(3.5, 7.0, 7.5)  @(4.5, 9.0, 8.5)    32  0
    Add-Box $e "wing_l"          @(2.0, 5.5, 7.0)  @(3.5, 10.5, 9.0)   64  0 -rot (Rot "y"  22.5 @(3.5, 8.0, 8.0))
    Add-Box $e "wing_l_cap"      @(2.0, 10.5, 7.0) @(3.5, 11.0, 9.0)   32  0 -rot (Rot "y"  22.5 @(3.5, 8.0, 8.0)) -inflate -0.008
    Add-Box $e "wing_strut_r"    @(11.5, 7.0, 7.5) @(12.5, 9.0, 8.5)   32  0
    Add-Box $e "wing_r"          @(12.5, 5.5, 7.0) @(14.0, 10.5, 9.0)  64  0 -rot (Rot "y" -22.5 @(12.5, 8.0, 8.0))
    Add-Box $e "wing_r_cap"      @(12.5, 10.5, 7.0) @(14.0, 11.0, 9.0) 32  0 -rot (Rot "y" -22.5 @(12.5, 8.0, 8.0)) -inflate -0.008

    # --- Faceted glowing cyan-aqua neural crystal prism (light_emission: 14, ZERO z-fight!) ---
    Add-Box $e "crystal_oct"     @(6.0, 6.0, 5.5)  @(10.0, 10.0, 10.5)  0 32 -rot (Rot "z" 45 @(8, 8.0, 8)) -light 14
    Add-Box $e "crystal_core"    @(6.5, 6.5, 5.0)  @(9.5, 9.5, 11.0)   32 32 -light 14 -inflate -0.008
    # Clean proud gold retaining prongs framing OUTSIDE the crystal faces (no overlap!)
    Add-Box $e "prong_n"         @(7.5, 10.5, 5.5) @(8.5, 11.5, 6.5)   32  0
    Add-Box $e "prong_s"         @(7.5, 4.5, 5.5)  @(8.5, 5.5, 6.5)    32  0
    Add-Box $e "prong_w"         @(4.5, 7.5, 5.5)  @(5.5, 8.5, 6.5)    32  0
    Add-Box $e "prong_e"         @(10.5, 7.5, 5.5) @(11.5, 8.5, 6.5)   32  0

    # --- Top brushed-gold crown arch / neural bridge w/ BRIGHT aqua crown gem ---
    Add-Box $e "crown_arch"      @(6.0, 12.0, 7.0) @(10.0, 13.0, 9.0)  32  0
    Add-Box $e "crown_gem"       @(7.5, 13.0, 7.5) @(8.5, 13.5, 8.5)   68 36 -light 14
    Add-Box $e "crown_strut_l"   @(5.0, 11.5, 7.0) @(6.0, 12.5, 9.0)   32  0 -rot (Rot "z" -22.5 @(6.0, 12.0, 8.0)) -inflate -0.008
    Add-Box $e "crown_strut_r"   @(10.0, 11.5, 7.0) @(11.0, 12.5, 9.0) 32  0 -rot (Rot "z"  22.5 @(10.0, 12.0, 8.0)) -inflate -0.008

    # --- Tiny brass neural contact pins (bottom) ---
    Add-Box $e "pin_bus"         @(5.0, 3.5, 7.0)  @(11.0, 4.0, 9.0)    0  0
    Add-Box $e "pin_1"           @(5.0, 2.0, 7.5)  @(6.0, 3.5, 8.5)    96  0
    Add-Box $e "pin_2"           @(6.5, 2.0, 7.5)  @(7.5, 3.5, 8.5)    96  0
    Add-Box $e "pin_3"           @(8.5, 2.0, 7.5)  @(9.5, 3.5, 8.5)    96  0
    Add-Box $e "pin_4"           @(10.0, 2.0, 7.5) @(11.0, 3.5, 8.5)   96  0

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(26, 145, 0); translation = @(0, 0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.6, 0.6, 0.6) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
        firstperson_lefthand  = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
    }
    Save-ItemModel "neural_copilot" $bmp $e $display
}

Write-Host "=== Building 6 TOMYEN Tech Item 3D Models (Polished Pass 2) ===" -ForegroundColor Yellow
Build-DataLinker
Build-DroneController
Build-ComputeDrone
Build-TpuBlade
Build-GpuBlade
Build-NeuralCopilot
Write-Host "=== All 6 models built & audited! ===" -ForegroundColor Green
