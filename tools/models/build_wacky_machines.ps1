# ==============================================================================
# Build script for TOMYEN Wacky Machines:
#   - microwave & microwave_running (cream & brushed-steel countertop microwave)
#   - fax_machine & fax_machine_transmitting (1990s beige-grey office fax machine)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, valid angles only,
# 0 Audit-Model violations, UTF-8 without BOM.
# ==============================================================================
$ErrorActionPreference = "Stop"

$RootDir = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $RootDir "tools\jappa_3d_helpers.ps1")

$BlockTexDir = Join-Path $RootDir "src\main\resources\assets\tomyen\textures\block"
$BlockModDir = Join-Path $RootDir "src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $BlockTexDir, $BlockModDir | Out-Null

function Save-Atlas($bmp, [string]$path) {
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Save-Model($model, [string]$outPath, [string]$label) {
    Audit-Model $model $label 2.0 128 128
    $json = $model | ConvertTo-Json -Depth 12
    [System.IO.File]::WriteAllText($outPath, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outPath ($($model.elements.Count) elements)" -ForegroundColor Cyan
}

function BoxFaces([double[]]$from, [double[]]$to, [int]$sx, [int]$sy, [int]$tx = -1, [int]$ty = -1, [int]$nx = -1, [int]$ny = -1, [int]$ux = -1, [int]$uy = -1) {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    if ($tx -lt 0) { $tx = $sx; $ty = $sy }
    if ($nx -lt 0) { $nx = $sx; $ny = $sy }
    if ($ux -lt 0) { $ux = $tx; $uy = $ty }
    $uvN  = Make-UV $nx $ny $dx $dy
    $uvS  = Make-UV $sx $sy $dx $dy
    $uvEW = Make-UV $sx $sy $dz $dy
    $uvU  = Make-UV $tx $ty $dx $dz
    $uvD  = Make-UV $ux $uy $dx $dz
    return [ordered]@{
        north = FaceObj $uvN
        south = FaceObj $uvS
        east  = FaceObj $uvEW
        west  = FaceObj $uvEW
        up    = FaceObj $uvU
        down  = FaceObj $uvD
    }
}

function BlockDisplay([double]$guiScale = 0.62) {
    return [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 135, 0); translation = @(0, 0, 0); scale = @(0.40, 0.40, 0.40) }
        firstperson_lefthand  = [ordered]@{ rotation = @(0, 135, 0); translation = @(0, 0, 0); scale = @(0.40, 0.40, 0.40) }
        gui                   = [ordered]@{ rotation = @(30, 45, 0); translation = @(0, 0.5, 0); scale = @($guiScale, $guiScale, $guiScale) }
        ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3.0, 0); scale = @(0.25, 0.25, 0.25) }
        fixed                 = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.50, 0.50, 0.50) }
    }
}

# Custom Jappa Retro Appliance Palettes (matching Concept Panel 2)
$P_CREAM       = @("#a69c86", "#c4ba9f", "#ded5bc", "#efe8d4", "#faf5e6")
$P_BEIGE_FAX   = @("#7a7567", "#999382", "#b8b19e", "#d1cab6", "#e6e0ce")
$P_FAX_TRIM    = @("#4d4a42", "#666257", "#827d70", "#9e998b", "#b8b3a4")
$P_STEEL_TRIM  = @("#555d69", "#727c8a", "#949fad", "#b8c2d0", "#dae2ed")
$P_CAVITY_OFF  = @("#17191f", "#22262e", "#2e333d", "#3c424f", "#4d5566")
$P_CAVITY_ON   = @("#5c2e0e", "#8f4b14", "#c77320", "#eda338", "#ffe078")
$P_TURNTABLE   = @("#948c78", "#b3ab96", "#d1cab5", "#e8e2ce", "#faf6e8")
$P_TURNTABLE_ON= @("#9c621c", "#cc892b", "#f0b443", "#ffd973", "#fff4b8")
$P_CHARCOAL    = @("#181b21", "#232730", "#303642", "#414959", "#566073")
$P_PAPER       = @("#b8b5ad", "#cfcdc6", "#e3e1db", "#f2f1ec", "#ffffff")
$P_RUBBER      = @("#14161a", "#1f2229", "#2c303a", "#3c414f", "#4e5566")

# Paint 3x5 tiny LED digit onto atlas
function Paint-LedDigit($bmp, [int]$x, [int]$y, [string]$ch, $col) {
    $glyphs = @{
        "0" = @("111","101","101","101","111")
        "4" = @("101","101","111","001","001")
        ":" = @("0","1","0","1","0")
    }
    $g = $glyphs[$ch]
    if (-not $g) { return }
    for ($row = 0; $row -lt $g.Count; $row++) {
        $line = $g[$row]
        for ($c = 0; $c -lt $line.Length; $c++) {
            if ($line[$c] -eq '1') { Set-Px $bmp ($x + $c) ($y + $row) $col }
        }
    }
}

# ==============================================================================
# 1. MICROWAVE & MICROWAVE_RUNNING (Countertop Cream & Brushed-Steel Microwave)
# ==============================================================================
function Build-Microwave([bool]$running) {
    $name = if ($running) { "microwave_running" } else { "microwave" }
    $bmp = New-Atlas 128 128

    # (0,0) Cream side/back chassis plate 32x24
    Paint-JappaPlate $bmp 0 0 32 24 $P_CREAM -seed 11 -diagSheen $false -aoBottom $true
    # (34,0) Cream top plate with louver vents 28x22 (exact size of 14x11 top!)
    Paint-JappaPlate $bmp 34 0 28 22 $P_CREAM -seed 17 -diagSheen $false
    $ventDark = HexColor "#5e584b"; $ventHi = HexColor "#f5f0e1"
    for ($row = 0; $row -lt 2; $row++) {
        $vy = 5 + $row * 5
        for ($slot = 0; $slot -lt 4; $slot++) {
            $vx = 34 + 6 + $slot * 4
            for ($dx = 0; $dx -lt 3; $dx++) {
                Set-Px $bmp ($vx + $dx) $vy $ventDark
                Set-Px $bmp ($vx + $dx) ($vy + 1) $ventDark
                Set-Px $bmp ($vx + $dx) ($vy + 2) $ventHi
            }
        }
    }

    # (64,0) Brushed steel trim/bezel/handle 32x24
    Paint-JappaPlate $bmp 64 0 32 24 $P_STEEL_TRIM -seed 23 -diagSheen $true
    # (98,0) Dark charcoal bezel & keypad frame 28x24
    Paint-JappaPlate $bmp 98 0 28 24 $P_CHARCOAL -seed 29 -diagSheen $false

    # (0,26) Interior cavity wall 28x24 (warm glowing amber when running, dark slate when off)
    $cavPal = if ($running) { $P_CAVITY_ON } else { $P_CAVITY_OFF }
    Paint-JappaPlate $bmp 0 26 28 24 $cavPal -seed 31 -diagSheen $false -aoTop $true -aoBottom $true
    if ($running) {
        # Warm glowing lamp hot-spot in center-top of cavity back wall
        Paint-GlowCore $bmp 4 28 10 8 $PAL_AMBER_GLOW
    }

    # (30,26) Turntable platter 16x16
    $ttPal = if ($running) { $P_TURNTABLE_ON } else { $P_TURNTABLE }
    Paint-JappaPlate $bmp 30 26 16 16 $ttPal -seed 37 -diagSheen $true

    # (48,26) Lower keypad face: exact 7x11 px (3.5 x 5.5 voxels: y=1.5..7.0)
    Paint-JappaPlate $bmp 48 26 7 11 $P_CHARCOAL -seed 41 -softBevel $true -diagSheen $false
    # Crisp 3x3 keypad buttons (cols 1,3,5, rows 1,3,5) + glowing green start bar (row 8..9)
    $btnCol = HexColor "#4a5363"; $btnHi = HexColor "#6c788c"
    $startCol = if ($running) { HexColor "#3ee660" } else { HexColor "#2c7a40" }
    foreach ($ry in @(1, 3, 5)) {
        foreach ($rx in @(1, 3, 5)) {
            Set-Px $bmp (48 + $rx) (26 + $ry) $btnHi
            Set-Px $bmp (48 + $rx) (26 + $ry + 1) $btnCol
        }
    }
    for ($i = 1; $i -le 5; $i++) { Set-Px $bmp (48 + $i) (26 + 8) $startCol }

    # (58,26) Flush emissive LED display 7x4 px (3.5 x 2.0 voxels: y=7.0..9.0!)
    for ($j = 0; $j -lt 4; $j++) {
        for ($i = 0; $i -lt 7; $i++) {
            $bg = if ($j -eq 0 -or $j -eq 3 -or $i -eq 0 -or $i -eq 6) { HexColor "#151a21" } else { HexColor "#071209" }
            Set-Px $bmp (58 + $i) (26 + $j) $bg
        }
    }
    $dHi  = if ($running) { HexColor "#8cff75" } else { HexColor "#286630" }
    $dMid = if ($running) { HexColor "#3fd448" } else { HexColor "#1a421f" }
    # Sleek glowing green readout inside 5x2 inner LCD ("0:04" / "0:00")
    Set-Px $bmp 59 27 $dHi;  Set-Px $bmp 59 28 $dMid
    Set-Px $bmp 61 27 $dMid; Set-Px $bmp 61 28 $dHi
    Set-Px $bmp 62 27 $dHi;  Set-Px $bmp 62 28 $dMid
    Set-Px $bmp 63 27 $dHi;  Set-Px $bmp 63 28 $dHi

    # (72,26) Rubber feet 12x12
    Paint-JappaPlate $bmp 72 26 12 12 $P_RUBBER -seed 47 -diagSheen $false

    # (86,26) Door outer trim cream/steel 28x24
    Paint-JappaPlate $bmp 86 26 28 24 $P_CREAM -seed 53 -diagSheen $false

    Save-Atlas $bmp (Join-Path $BlockTexDir "${name}_atlas.png")

    $elems = New-Object System.Collections.ArrayList

    # 4 low dark rubber feet (y: 0..0.5)
    foreach ($fx in @(1.5, 13.0)) {
        foreach ($fz in @(3.0, 11.5)) {
            [void]$elems.Add((Make-Elem "foot_${fx}_${fz}" @($fx, 0, $fz) @(($fx+1.5), 0.5, ($fz+1.5)) (BoxFaces @($fx, 0, $fz) @(($fx+1.5), 0.5, ($fz+1.5)) 72 26)))
        }
    }

    # Main cream rear/outer enclosure:
    # Top shell (x: 1..15, y: 9.5..10.5, z: 3..13.5) — uses custom vented top plate at (34,0)
    $topFaces = BoxFaces @(1, 9.5, 3) @(15, 10.5, 13.5) 0 0 34 0
    [void]$elems.Add((Make-Elem "shell_top" @(1, 9.5, 3) @(15, 10.5, 13.5) $topFaces))

    # Bottom shell (x: 1..15, y: 0.5..1.5, z: 3..13.5)
    [void]$elems.Add((Make-Elem "shell_bottom" @(1, 0.5, 3) @(15, 1.5, 13.5) (BoxFaces @(1, 0.5, 3) @(15, 1.5, 13.5) 0 0)))

    # Back wall (x: 1..15, y: 1.5..9.5, z: 12.5..13.5)
    [void]$elems.Add((Make-Elem "shell_back" @(1, 1.5, 12.5) @(15, 9.5, 13.5) (BoxFaces @(1, 1.5, 12.5) @(15, 9.5, 13.5) 0 0)))

    # Left outer wall (East +X: x: 14..15, y: 1.5..9.5, z: 3..12.5)
    [void]$elems.Add((Make-Elem "shell_left" @(14, 1.5, 3) @(15, 9.5, 12.5) (BoxFaces @(14, 1.5, 3) @(15, 9.5, 12.5) 0 0)))

    # Right machinery housing behind keypad (West -X: x: 1..5.5, y: 1.5..9.5, z: 3..12.5)
    [void]$elems.Add((Make-Elem "shell_right_body" @(1, 1.5, 3) @(5.5, 9.5, 12.5) (BoxFaces @(1, 1.5, 3) @(5.5, 9.5, 12.5) 0 0)))

    # Recessed interior cavity walls (glowing warm amber when running!)
    $cavLight = if ($running) { 13 } else { 0 }
    # Cavity back wall (x: 5.5..14, y: 1.5..9.5, z: 11.5..12.5)
    [void]$elems.Add((Make-Elem "cavity_back" @(5.5, 1.5, 11.5) @(14, 9.5, 12.5) (BoxFaces @(5.5, 1.5, 11.5) @(14, 9.5, 12.5) 0 26) -light $cavLight))
    # Cavity floor liner (x: 5.5..14, y: 1.5..2.0, z: 3.5..11.5)
    [void]$elems.Add((Make-Elem "cavity_floor" @(5.5, 1.5, 3.5) @(14, 2.0, 11.5) (BoxFaces @(5.5, 1.5, 3.5) @(14, 2.0, 11.5) 0 26) -light $cavLight))
    # Cavity ceiling liner (x: 5.5..14, y: 9.0..9.5, z: 3.5..11.5)
    [void]$elems.Add((Make-Elem "cavity_ceil" @(5.5, 9.0, 3.5) @(14, 9.5, 11.5) (BoxFaces @(5.5, 9.0, 3.5) @(14, 9.5, 11.5) 0 26) -light $cavLight))
    # Cavity left inner wall (x: 13.5..14, y: 2.0..9.0, z: 3.5..11.5)
    [void]$elems.Add((Make-Elem "cavity_inner_left" @(13.5, 2.0, 3.5) @(14, 9.0, 11.5) (BoxFaces @(13.5, 2.0, 3.5) @(14, 9.0, 11.5) 0 26) -light $cavLight))
    # Cavity right inner wall (x: 5.5..6.0, y: 2.0..9.0, z: 3.5..11.5)
    [void]$elems.Add((Make-Elem "cavity_inner_right" @(5.5, 2.0, 3.5) @(6.0, 9.0, 11.5) (BoxFaces @(5.5, 2.0, 3.5) @(6.0, 9.0, 11.5) 0 26) -light $cavLight))

    # Sculpted turntable platter inside the cavity!
    $ttLight = if ($running) { 12 } else { 0 }
    [void]$elems.Add((Make-Elem "turntable_hub" @(9.0, 2.0, 6.5) @(10.5, 2.5, 8.0) (BoxFaces @(9.0, 2.0, 6.5) @(10.5, 2.5, 8.0) 64 0) -light $ttLight))
    [void]$elems.Add((Make-Elem "turntable_base" @(7.5, 2.5, 5.5) @(12.0, 3.0, 9.5) (BoxFaces @(7.5, 2.5, 5.5) @(12.0, 3.0, 9.5) 30 26) -light $ttLight))
    [void]$elems.Add((Make-Elem "turntable_cross" @(7.0, 2.5, 6.0) @(12.5, 3.0, 9.0) (BoxFaces @(7.0, 2.5, 6.0) @(12.5, 3.0, 9.0) 30 26) -light $ttLight))

    # Brushed-steel front bezel frame (z: 2.5..3.0)
    # Top bezel bar (x: 1..15, y: 9.5..10.5, z: 2.5..3.0)
    [void]$elems.Add((Make-Elem "bezel_top" @(1, 9.5, 2.5) @(15, 10.5, 3.0) (BoxFaces @(1, 9.5, 2.5) @(15, 10.5, 3.0) 64 0)))
    # Bottom bezel bar (x: 1..15, y: 0.5..1.5, z: 2.5..3.0)
    [void]$elems.Add((Make-Elem "bezel_bottom" @(1, 0.5, 2.5) @(15, 1.5, 3.0) (BoxFaces @(1, 0.5, 2.5) @(15, 1.5, 3.0) 64 0)))
    # Left steel pillar (x: 14..15, y: 1.5..9.5, z: 2.5..3.0)
    [void]$elems.Add((Make-Elem "bezel_left" @(14, 1.5, 2.5) @(15, 9.5, 3.0) (BoxFaces @(14, 1.5, 2.5) @(15, 9.5, 3.0) 64 0)))
    # Right steel pillar (x: 1..1.5, y: 1.5..9.5, z: 2.5..3.0)
    [void]$elems.Add((Make-Elem "bezel_right" @(1, 1.5, 2.5) @(1.5, 9.5, 3.0) (BoxFaces @(1, 1.5, 2.5) @(1.5, 9.5, 3.0) 64 0)))
    # Center divider between door & keypad (x: 5.0..5.5, y: 1.5..9.5, z: 2.5..3.0)
    [void]$elems.Add((Make-Elem "bezel_mid" @(5.0, 1.5, 2.5) @(5.5, 9.5, 3.0) (BoxFaces @(5.0, 1.5, 2.5) @(5.5, 9.5, 3.0) 64 0)))

    # Door outer cream frame around window opening (x: 5.5..14.0, z: 2.0..2.5)
    # Top door rail
    [void]$elems.Add((Make-Elem "door_top" @(5.5, 8.5, 2.0) @(14.0, 9.5, 2.5) (BoxFaces @(5.5, 8.5, 2.0) @(14.0, 9.5, 2.5) 86 26)))
    # Bottom door rail
    [void]$elems.Add((Make-Elem "door_bottom" @(5.5, 1.5, 2.0) @(14.0, 2.5, 2.5) (BoxFaces @(5.5, 1.5, 2.0) @(14.0, 2.5, 2.5) 86 26)))
    # Left door stile
    [void]$elems.Add((Make-Elem "door_left" @(13.0, 2.5, 2.0) @(14.0, 8.5, 2.5) (BoxFaces @(13.0, 2.5, 2.0) @(14.0, 8.5, 2.5) 86 26)))
    # Right door stile
    [void]$elems.Add((Make-Elem "door_right" @(5.5, 2.5, 2.0) @(6.5, 8.5, 2.5) (BoxFaces @(5.5, 2.5, 2.0) @(6.5, 8.5, 2.5) 86 26)))

    # Inner dark window trim lining the glass opening (z: 2.5..3.5)
    [void]$elems.Add((Make-Elem "window_trim_top" @(6.0, 8.5, 2.5) @(13.5, 9.0, 3.5) (BoxFaces @(6.0, 8.5, 2.5) @(13.5, 9.0, 3.5) 98 0)))
    [void]$elems.Add((Make-Elem "window_trim_bot" @(6.0, 2.0, 2.5) @(13.5, 2.5, 3.5) (BoxFaces @(6.0, 2.0, 2.5) @(13.5, 2.5, 3.5) 98 0)))
    [void]$elems.Add((Make-Elem "window_trim_l" @(13.0, 2.5, 2.5) @(13.5, 8.5, 3.5) (BoxFaces @(13.0, 2.5, 2.5) @(13.5, 8.5, 3.5) 98 0)))
    [void]$elems.Add((Make-Elem "window_trim_r" @(6.0, 2.5, 2.5) @(6.5, 8.5, 3.5) (BoxFaces @(6.0, 2.5, 2.5) @(6.5, 8.5, 3.5) 98 0)))

    # Brushed-steel vertical door handle (viewer's right side of door)
    [void]$elems.Add((Make-Elem "handle_bar" @(5.5, 3.5, 1.0) @(6.5, 7.5, 1.5) (BoxFaces @(5.5, 3.5, 1.0) @(6.5, 7.5, 1.5) 64 0)))
    [void]$elems.Add((Make-Elem "handle_top_mount" @(5.5, 7.0, 1.5) @(6.5, 7.5, 2.0) (BoxFaces @(5.5, 7.0, 1.5) @(6.5, 7.5, 2.0) 98 0)))
    [void]$elems.Add((Make-Elem "handle_bot_mount" @(5.5, 3.5, 1.5) @(6.5, 4.0, 2.0) (BoxFaces @(5.5, 3.5, 1.5) @(6.5, 4.0, 2.0) 98 0)))

    # Right dark charcoal keypad panel (flush! split cleanly around the emissive LED readout)
    # Lower keypad buttons (x: 1.5..5.0 = 3.5 -> 7 px; y: 1.5..7.0 = 5.5 -> 11 px; z: 2.0..2.5)
    $kpFaces = BoxFaces @(1.5, 1.5, 2.0) @(5.0, 7.0, 2.5) 98 0 98 0 48 26
    [void]$elems.Add((Make-Elem "keypad_lower" @(1.5, 1.5, 2.0) @(5.0, 7.0, 2.5) $kpFaces))

    # Flush glowing green LED display (x: 1.5..5.0 = 3.5 -> 7 px; y: 7.0..9.0 = 2.0 -> 4 px; z: 2.0..2.5)
    $ledLight = if ($running) { 14 } else { 4 }
    $ledFaces = BoxFaces @(1.5, 7.0, 2.0) @(5.0, 9.0, 2.5) 98 0 98 0 58 26
    [void]$elems.Add((Make-Elem "led_display" @(1.5, 7.0, 2.0) @(5.0, 9.0, 2.5) $ledFaces -light $ledLight))

    # Top charcoal cap above LED (x: 1.5..5.0, y: 9.0..9.5, z: 2.0..2.5)
    [void]$elems.Add((Make-Elem "keypad_top" @(1.5, 9.0, 2.0) @(5.0, 9.5, 2.5) (BoxFaces @(1.5, 9.0, 2.0) @(5.0, 9.5, 2.5) 98 0)))

    $model = [ordered]@{
        credit   = "TOMYEN Jappa 3D Model"
        textures = [ordered]@{
            "0"      = "tomyen:block/${name}_atlas"
            particle = "tomyen:block/${name}_atlas"
        }
        display  = BlockDisplay 0.62
        elements = $elems
    }
    Save-Model $model (Join-Path $BlockModDir "${name}.json") $name
}

# ==============================================================================
# 2. FAX MACHINE & FAX_MACHINE_TRANSMITTING (1990s Beige-Grey Office Fax)
# ==============================================================================
function Build-FaxMachine([bool]$transmitting) {
    $name = if ($transmitting) { "fax_machine_transmitting" } else { "fax_machine" }
    $bmp = New-Atlas 128 128

    # (0,0) 1990s Beige-Grey retro plastic chassis 32x24
    Paint-JappaPlate $bmp 0 0 32 24 $P_BEIGE_FAX -seed 61 -diagSheen $false -aoBottom $true
    # (34,0) Darker beige-grey shadow vents/recess 28x24
    Paint-JappaPlate $bmp 34 0 28 24 $P_FAX_TRIM -seed 67 -diagSheen $false
    # (64,0) Crisp stacked white office paper 24x24
    Paint-JappaPlate $bmp 64 0 24 24 $P_PAPER -seed 71 -diagSheen $false
    # (90,0) Printed fax output sheet 20x16 (with grey printed fax text lines!)
    Paint-JappaPlate $bmp 90 0 20 16 $P_PAPER -seed 73 -diagSheen $false
    $inkDark = HexColor "#5e626b"; $inkMid = HexColor "#898e99"
    foreach ($ry in @(2, 4, 6, 8, 10, 12)) {
        $len = if ($ry -eq 2) { 8 } elseif ($ry -eq 12) { 10 } else { 14 }
        for ($i = 2; $i -lt (2 + $len); $i++) {
            if (($i % 5) -ne 0) {
                Set-Px $bmp (90 + $i) $ry $(if ($ry -eq 2) { $inkDark } else { $inkMid })
            }
        }
    }

    # (0,26) Dark charcoal output slot & buttons 24x20
    Paint-JappaPlate $bmp 0 26 24 20 $P_CHARCOAL -seed 79 -diagSheen $false

    # (26,26) Green-backlit retro LCD display 10x6 (for 4.0 x 2.0 = 8x4 px top face!)
    $lcdBorder = HexColor "#2c3d28"
    $lcdBg     = if ($transmitting) { HexColor "#82e856" } else { HexColor "#5aa343" }
    $lcdHi     = if ($transmitting) { HexColor "#c8ff99" } else { HexColor "#82c965" }
    $lcdPx     = HexColor "#1b3315"
    for ($j = 0; $j -lt 6; $j++) {
        for ($i = 0; $i -lt 10; $i++) {
            $c = if ($i -eq 0 -or $i -eq 7 -or $j -eq 0 -or $j -eq 3) { $lcdBorder }
                 elseif ((($i + $j) % 3) -eq 0) { $lcdHi } else { $lcdBg }
            Set-Px $bmp (26 + $i) (26 + $j) $c
        }
    }
    # Tiny LCD status dashes inside 8x4
    Set-Px $bmp 28 27 $lcdPx; Set-Px $bmp 29 27 $lcdPx; Set-Px $bmp 31 27 $lcdPx
    Set-Px $bmp 28 28 $lcdPx; Set-Px $bmp 30 28 $lcdPx; Set-Px $bmp 31 28 $lcdPx

    # (38,26) Retro 3x4 keypad top face 8x8 (for 3.5 x 3.5 = 7x7 px!)
    Paint-JappaPlate $bmp 38 26 8 8 $P_FAX_TRIM -seed 83 -softBevel $false -diagSheen $false
    $kDark = HexColor "#262a33"; $kHi = HexColor "#495061"
    foreach ($ky in @(1, 3, 5)) {
        foreach ($kx in @(1, 3, 5)) {
            Set-Px $bmp (38 + $kx) (26 + $ky) $kHi
            Set-Px $bmp (38 + $kx) (26 + $ky + 1) $kDark
        }
    }

    # (48,26) Status button bar 8x4 (for 4.0 x 1.0 = 8x2 px!)
    Paint-JappaPlate $bmp 48 26 8 4 $P_FAX_TRIM -seed 89 -softBevel $false -diagSheen $false
    $ledActive = if ($transmitting) { HexColor "#5cff69" } else { HexColor "#2c7a35" }
    Set-Px $bmp 49 26 $ledActive; Set-Px $bmp 50 26 $ledActive
    Set-Px $bmp 52 26 (HexColor "#e0a526"); Set-Px $bmp 54 26 (HexColor "#d4443b")

    # (58,26) Telephone handset beige-cream (slightly warmer) 20x16
    Paint-JappaPlate $bmp 58 26 20 16 $P_CREAM -seed 97 -diagSheen $false
    # (80,26) Curly coiled phone cord 12x12 (clean horizontal coil ribs!)
    Paint-JappaPlate $bmp 80 26 12 12 $P_FAX_TRIM -seed 101 -softBevel $false -diagSheen $false
    for ($j = 0; $j -lt 12; $j++) {
        for ($i = 0; $i -lt 12; $i++) {
            if (($j % 2) -eq 0) { Set-Px $bmp (80 + $i) (26 + $j) (HexColor "#5e594e") }
            else { Set-Px $bmp (80 + $i) (26 + $j) (HexColor "#b8b19e") }
        }
    }

    # (94,26) Dark rubber feet 12x12
    Paint-JappaPlate $bmp 94 26 12 12 $P_RUBBER -seed 103 -diagSheen $false

    Save-Atlas $bmp (Join-Path $BlockTexDir "${name}_atlas.png")

    $elems = New-Object System.Collections.ArrayList

    # 4 low dark rubber feet (y: 0..0.5)
    foreach ($fx in @(1.5, 13.0)) {
        foreach ($fz in @(2.5, 12.0)) {
            [void]$elems.Add((Make-Elem "foot_${fx}_${fz}" @($fx, 0, $fz) @(($fx+1.5), 0.5, ($fz+1.5)) (BoxFaces @($fx, 0, $fz) @(($fx+1.5), 0.5, ($fz+1.5)) 94 26)))
        }
    }

    # Main lower chassis body (x: 1..15, y: 0.5..4.5, z: 2..13.5)
    [void]$elems.Add((Make-Elem "base_chassis" @(1, 0.5, 2) @(15, 4.5, 13.5) (BoxFaces @(1, 0.5, 2) @(15, 4.5, 13.5) 0 0)))

    # Front paper output slot recess & lip tray (viewer's right-center x: 2..10.5)
    [void]$elems.Add((Make-Elem "output_slot" @(2.0, 1.5, 1.5) @(10.5, 3.0, 2.0) (BoxFaces @(2.0, 1.5, 1.5) @(10.5, 3.0, 2.0) 0 26)))
    [void]$elems.Add((Make-Elem "output_lip" @(2.0, 1.0, 1.0) @(10.5, 1.5, 2.0) (BoxFaces @(2.0, 1.0, 1.0) @(10.5, 1.5, 2.0) 34 0)))

    # Printed sheet poking out of front output tray!
    $sheetRot = [ordered]@{ origin = @(6.0, 2.0, 2.0); axis = "x"; angle = 22.5 }
    if ($transmitting) {
        # Full freshly printed fax sheet poking out cleanly!
        $sheetFaces = BoxFaces @(2.5, 1.5, -2.0) @(10.0, 2.0, 2.0) 64 0 90 0
        [void]$elems.Add((Make-Elem "printed_fax_sheet" @(2.5, 1.5, -2.0) @(10.0, 2.0, 2.0) $sheetFaces -rot $sheetRot))
    } else {
        # Subtle ready paper edge peeking slightly out of the output slot
        $sheetFaces = BoxFaces @(3.0, 1.5, 0.0) @(9.5, 2.0, 2.0) 64 0 90 0
        [void]$elems.Add((Make-Elem "idle_fax_sheet" @(3.0, 1.5, 0.0) @(9.5, 2.0, 2.0) $sheetFaces -rot $sheetRot))
    }

    # Rear upper body block (x: 1..11.5, y: 4.5..7.5, z: 8..13.5)
    [void]$elems.Add((Make-Elem "rear_housing" @(1, 4.5, 8) @(11.5, 7.5, 13.5) (BoxFaces @(1, 4.5, 8) @(11.5, 7.5, 13.5) 0 0)))

    # Left handset cradle deck (viewer's left: x: 11.5..15, y: 4.5..5.5, z: 3..12.5)
    [void]$elems.Add((Make-Elem "handset_cradle" @(11.5, 4.5, 3) @(15, 5.5, 12.5) (BoxFaces @(11.5, 4.5, 3) @(15, 5.5, 12.5) 34 0)))

    # Sloped front control console deck (+22.5 deg along X, sloping up from front z=2.5 to rear z=8.5!)
    $deckRot = [ordered]@{ origin = @(6.0, 4.5, 2.5); axis = "x"; angle = 22.5 }
    [void]$elems.Add((Make-Elem "console_deck" @(1.5, 4.0, 2.5) @(11.0, 5.5, 9.0) (BoxFaces @(1.5, 4.0, 2.5) @(11.0, 5.5, 9.0) 0 0) -rot $deckRot))

    # Green-backlit LCD display on sloped deck (4.0 x 2.0 top -> 8x4 px at (26,26))
    $lcdLight = if ($transmitting) { 11 } else { 5 }
    $lcdFaces = BoxFaces @(6.5, 5.5, 4.5) @(10.5, 6.0, 6.5) 0 26 26 26
    [void]$elems.Add((Make-Elem "lcd_screen" @(6.5, 5.5, 4.5) @(10.5, 6.0, 6.5) $lcdFaces -rot $deckRot -light $lcdLight))

    # Status LED & start/stop button bar below LCD (4.0 x 1.0 top -> 8x2 px at (48,26))
    $btnFaces = BoxFaces @(6.5, 5.5, 3.0) @(10.5, 6.0, 4.0) 34 0 48 26
    [void]$elems.Add((Make-Elem "status_buttons" @(6.5, 5.5, 3.0) @(10.5, 6.0, 4.0) $btnFaces -rot $deckRot -light $(if ($transmitting) { 9 } else { 0 })))

    # Tactile 3x4 dark dial keypad on sloped deck (3.5 x 3.5 top -> 7x7 px at (38,26))
    $kpFaces = BoxFaces @(2.0, 5.5, 3.5) @(5.5, 6.0, 7.0) 0 26 38 26
    [void]$elems.Add((Make-Elem "dial_keypad" @(2.0, 5.5, 3.5) @(5.5, 6.0, 7.0) $kpFaces -rot $deckRot))

    # Tilted top paper feed tray & crisp paper stack (-22.5 deg along X, leaning back!)
    $trayRot = [ordered]@{ origin = @(6.25, 7.5, 10.5); axis = "x"; angle = -22.5 }
    # Grey paper feed back support plate
    [void]$elems.Add((Make-Elem "paper_tray_back" @(2.5, 7.5, 10.5) @(10.0, 11.5, 11.5) (BoxFaces @(2.5, 7.5, 10.5) @(10.0, 11.5, 11.5) 34 0) -rot $trayRot))
    # Side paper guides
    [void]$elems.Add((Make-Elem "paper_guide_l" @(9.5, 7.5, 9.5) @(10.0, 10.5, 10.5) (BoxFaces @(9.5, 7.5, 9.5) @(10.0, 10.5, 10.5) 0 26) -rot $trayRot))
    [void]$elems.Add((Make-Elem "paper_guide_r" @(2.5, 7.5, 9.5) @(3.0, 10.5, 10.5) (BoxFaces @(2.5, 7.5, 9.5) @(3.0, 10.5, 10.5) 0 26) -rot $trayRot))
    # Stacked crisp white paper sheets in top tray!
    [void]$elems.Add((Make-Elem "paper_stack_front" @(3.0, 7.5, 9.5) @(9.5, 13.0, 10.0) (BoxFaces @(3.0, 7.5, 9.5) @(9.5, 13.0, 10.0) 64 0) -rot $trayRot))
    [void]$elems.Add((Make-Elem "paper_stack_back" @(3.5, 8.0, 10.0) @(9.5, 13.5, 10.5) (BoxFaces @(3.5, 8.0, 10.0) @(9.5, 13.5, 10.5) 64 0) -rot $trayRot))

    # Sculpted Left Corded Telephone Handset (+22.5 deg along X, resting cleanly ON TOP of cradle!)
    $phoneRot = [ordered]@{ origin = @(13.25, 6.0, 7.0); axis = "x"; angle = 22.5 }
    # Rear earpiece cup
    [void]$elems.Add((Make-Elem "handset_earpiece" @(12.0, 5.5, 9.0) @(14.5, 7.5, 11.5) (BoxFaces @(12.0, 5.5, 9.0) @(14.5, 7.5, 11.5) 58 26) -rot $phoneRot))
    # Front mouthpiece cup
    [void]$elems.Add((Make-Elem "handset_mouthpiece" @(12.0, 5.5, 3.0) @(14.5, 7.5, 5.5) (BoxFaces @(12.0, 5.5, 3.0) @(14.5, 7.5, 5.5) 58 26) -rot $phoneRot))
    # Slim handle grip connecting earpiece & mouthpiece
    [void]$elems.Add((Make-Elem "handset_grip" @(12.5, 6.5, 5.5) @(14.0, 7.5, 9.0) (BoxFaces @(12.5, 6.5, 5.5) @(14.0, 7.5, 9.0) 58 26) -rot $phoneRot))

    # Coiled curly handset cord hanging cleanly in front of chassis (z: 1.0..2.0, ZERO Z-fighting!)
    [void]$elems.Add((Make-Elem "cord_drop" @(12.5, 2.0, 1.0) @(13.5, 4.5, 2.0) (BoxFaces @(12.5, 2.0, 1.0) @(13.5, 4.5, 2.0) 80 26)))
    [void]$elems.Add((Make-Elem "cord_loop_bot" @(11.0, 1.0, 1.0) @(13.5, 2.0, 2.0) (BoxFaces @(11.0, 1.0, 1.0) @(13.5, 2.0, 2.0) 80 26)))
    [void]$elems.Add((Make-Elem "cord_return" @(11.0, 2.0, 1.0) @(12.0, 3.5, 2.0) (BoxFaces @(11.0, 2.0, 1.0) @(12.0, 3.5, 2.0) 80 26)))

    $model = [ordered]@{
        credit   = "TOMYEN Jappa 3D Model"
        textures = [ordered]@{
            "0"      = "tomyen:block/${name}_atlas"
            particle = "tomyen:block/${name}_atlas"
        }
        display  = BlockDisplay 0.62
        elements = $elems
    }
    Save-Model $model (Join-Path $BlockModDir "${name}.json") $name
}

Build-Microwave $false
Build-Microwave $true
Build-FaxMachine $false
Build-FaxMachine $true
Write-Host "ALL WACKY MACHINE MODELS BUILT & AUDITED WITH 0 VIOLATIONS!" -ForegroundColor Green
