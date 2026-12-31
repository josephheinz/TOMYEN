# ==============================================================================
# TOMYEN 3D Block Builder: world_controller (off + on)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, Mojang Jappa style
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$repoRoot = "C:\Users\unima\github\TOMYEN"
$atlasPath = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\block\world_controller_atlas.png"
$outOff    = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\world_controller_off.json"
$outOn     = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\world_controller_on.json"

$bmp = New-Atlas 128 128

# --- Material Plates ---
# (0,0) 32x32: Dark indigo-slate pedestal armor
Paint-JappaPlate $bmp 0 0 32 32 $script:PAL_IRON_DARK -seed 301 -rivets $true -aoBottom $true
# (32,0) 32x32: Mid steel rim & buttress spine
Paint-JappaPlate $bmp 32 0 32 32 $script:PAL_IRON_FRAME -seed 302 -rivets $true
# (64,0) 32x32: Bright brushed steel rings & trim
Paint-JappaPlate $bmp 64 0 32 32 $script:PAL_STEEL_BRIGHT -seed 303
# (96,0) 32x32: Warm copper emitter collar, fins & cradle claws
Paint-JappaPlate $bmp 96 0 32 32 $script:PAL_COPPER -seed 304 -rivets $false

# (0,32) 32x16: Pedestal vertical louver vents (dark slats)
Paint-Vents $bmp 0 32 32 16 $script:PAL_IRON_DARK -horizontal $false

# (32,32) 24x16: Cyan energy coil band ON (bright glowing solid-center horizontal bands!)
$cy0 = HexColor "#1b8e99"; $cy1 = HexColor "#33d6d6"; $cy2 = HexColor "#8efff5"; $cy3 = HexColor "#e0ffff"
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 24; $x++) {
        $c = if ($y -eq 1 -or $y -eq 0) { $cy3 } elseif ($x % 4 -eq 0) { $cy0 } elseif (($x + $y) % 5 -eq 0) { $cy2 } else { $cy1 }
        Set-Px $bmp (32+$x) (32+$y) $c
    }
}
# (56,32) 24x16: Cyan energy coil band OFF (dark muted teal)
Paint-JappaPlate $bmp 56 32 24 16 @("#102429","#16333b","#1e444e","#275863","#316c7a") -seed 305

# (80,32) 16x16: Amber status LED strip & Solar Core ON (bright radiant gold-cream!)
$am0 = HexColor "#d98226"; $am1 = HexColor "#f5b642"; $am2 = HexColor "#ffe27d"; $am3 = HexColor "#fff7cc"
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 16; $x++) {
        $dx = [Math]::Abs($x - 1.5); $dy = [Math]::Abs($y - 1.5)
        $c = if ($x -le 3 -and $y -le 3) {
            if ($x -eq 1 -and $y -eq 1) { $am3 } elseif ($x -ge 1 -and $x -le 2 -and $y -ge 1 -and $y -le 2) { $am2 } else { $am1 }
        } else {
            if (($y % 2) -eq 0) { $am2 } else { $am1 }
        }
        Set-Px $bmp (80+$x) (32+$y) $c
    }
}
# Dedicated 8x2 glowing amber pedestal LED bar at (80,48)
for ($y = 0; $y -lt 2; $y++) {
    for ($x = 0; $x -lt 8; $x++) {
        $c = if ($x -eq 0 -or $x -eq 7) { $am0 } elseif ($y -eq 0 -and $x -ge 2 -and $x -le 5) { $am3 } elseif ($y -eq 0) { $am2 } else { $am1 }
        Set-Px $bmp (80+$x) (48+$y) $c
    }
}
# (96,32) 16x16: Amber status LED & solar core OFF
Paint-JappaPlate $bmp 96 32 16 16 @("#2b1e10","#3d2a16","#52381c","#6b4b26","#855e30") -seed 306
# Dedicated 8x2 dark amber LED bar OFF at (96,48)
Paint-JappaPlate $bmp 96 48 8 2 @("#2b1e10","#3d2a16","#52381c","#6b4b26","#855e30") -seed 307

# (112,32) 16x16: Copper finned radiator vertical grooves
$cCols = @($script:PAL_COPPER | ForEach-Object { HexColor $_ })
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 16; $x++) {
        $rib = if (($x % 2) -eq 0) { 3.2 } else { 1.1 }
        $v = $rib + (0.5 - $y / 16.0) * 0.6
        Set-Px $bmp (112+$x) (32+$y) $cCols[[int][Math]::Round((ClampVal $v 0 4))]
    }
}

# (0,56) 8x8: Holographic Chrono-Globe Shell FACE ON (cutout wireframe crystal so amber solar core shines through!)
$gx = 0; $gy = 56
$hEdge = HexColor "#2bb5bf"
$hMid  = HexColor "#4ce3e6"
$hHi   = HexColor "#a8fff7"
$hWht  = HexColor "#e3ffff"
$trans = [System.Drawing.Color]::FromArgb(0,0,0,0)
for ($y = 0; $y -lt 8; $y++) {
    for ($x = 0; $x -lt 8; $x++) {
        $isEdge = ($x -eq 0 -or $x -eq 7 -or $y -eq 0 -or $y -eq 7)
        $isCorner = (($x -eq 1 -and $y -eq 1) -or ($x -eq 6 -and $y -eq 1) -or ($x -eq 1 -and $y -eq 6) -or ($x -eq 6 -and $y -eq 6))
        $isCross = (($x -eq 3 -or $x -eq 4) -and ($y -eq 0 -or $y -eq 7)) -or (($y -eq 3 -or $y -eq 4) -and ($x -eq 0 -or $x -eq 7))
        if ($isEdge -or $isCorner -or $isCross) {
            $c = if ($x -eq 0 -or $y -eq 0) { $hHi } elseif ($isCorner) { $hWht } else { $hMid }
            if ($x -eq 7 -or $y -eq 7) { $c = $hEdge }
            Set-Px $bmp ($gx+$x) ($gy+$y) $c
        } else {
            # Cutout transparent center window revealing glowing amber solar core inside!
            Set-Px $bmp ($gx+$x) ($gy+$y) $trans
        }
    }
}
# (16,56) 8x8: Chrono-Globe Shell FACE OFF (muted dark wireframe crystal)
$fEdge = HexColor "#1e4247"
$fMid  = HexColor "#2a5d63"
for ($y = 0; $y -lt 8; $y++) {
    for ($x = 0; $x -lt 8; $x++) {
        $isEdge = ($x -eq 0 -or $x -eq 7 -or $y -eq 0 -or $y -eq 7)
        $isCorner = (($x -eq 1 -and $y -eq 1) -or ($x -eq 6 -and $y -eq 1) -or ($x -eq 1 -and $y -eq 6) -or ($x -eq 6 -and $y -eq 6))
        if ($isEdge -or $isCorner) {
            Set-Px $bmp (16+$x) (56+$y) $(if ($isCorner) { $fMid } else { $fEdge })
        } else {
            Set-Px $bmp (16+$x) (56+$y) $trans
        }
    }
}

# (32,56) 20x20: Holographic Orbital Ring ON (cutout pixel ring! 10x10 voxels -> 20x20 px exact!)
$rx0 = 32; $ry0 = 56
for ($y = 0; $y -lt 20; $y++) {
    for ($x = 0; $x -lt 20; $x++) {
        $dx = $x - 9.5; $dy = $y - 9.5
        $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
        if ($d -ge 8.0 -and $d -le 9.6) {
            $dash = (($x + $y) % 4 -ne 0)
            if ($dash) {
                $c = if ($d -gt 9.0) { $hWht } elseif (($x - $y) -gt 4) { $hHi } else { $hMid }
                Set-Px $bmp ($rx0+$x) ($ry0+$y) $c
            } else {
                Set-Px $bmp ($rx0+$x) ($ry0+$y) $trans
            }
        } else {
            Set-Px $bmp ($rx0+$x) ($ry0+$y) $trans
        }
    }
}
# (56,56) 20x20: Holographic Orbital Ring OFF
for ($y = 0; $y -lt 20; $y++) {
    for ($x = 0; $x -lt 20; $x++) {
        $dx = $x - 9.5; $dy = $y - 9.5
        $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
        if ($d -ge 8.2 -and $d -le 9.4 -and (($x + $y) % 3 -ne 0)) {
            Set-Px $bmp (56+$x) (56+$y) $fEdge
        } else {
            Set-Px $bmp (56+$x) (56+$y) $trans
        }
    }
}

# (0,80) 32x32: Octagonal upper deck dark slate steel
Paint-JappaPlate $bmp 0 80 32 32 $script:PAL_IRON_DARK -seed 312 -rivets $true -panelSeam $true

# Save atlas PNG
$atlasDir = Split-Path -Parent $atlasPath
if (-not (Test-Path $atlasDir)) { New-Item -ItemType Directory -Force -Path $atlasDir | Out-Null }
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

function BoxFaces([double[]]$from, [double[]]$to, [int]$rx, [int]$ry, [string]$tex = "#0") {
    $pw = [int][Math]::Round(($to[0] - $from[0]) * 2)
    $ph = [int][Math]::Round(($to[1] - $from[1]) * 2)
    $pd = [int][Math]::Round(($to[2] - $from[2]) * 2)
    return [ordered]@{
        north = FaceObj (Make-UV $rx $ry $pw $ph) 0 $tex
        south = FaceObj (Make-UV $rx $ry $pw $ph) 0 $tex
        east  = FaceObj (Make-UV $rx $ry $pd $ph) 0 $tex
        west  = FaceObj (Make-UV $rx $ry $pd $ph) 0 $tex
        up    = FaceObj (Make-UV $rx $ry $pw $pd) 0 $tex
        down  = FaceObj (Make-UV $rx $ry $pw $pd) 0 $tex
    }
}

function Build-WorldController([bool]$isOn) {
    $els = New-Object System.Collections.ArrayList
    $coilX  = if ($isOn) { 32 } else { 56 }
    $ledX   = if ($isOn) { 80 } else { 96 }
    $orbX   = if ($isOn) { 0 }  else { 16 }
    $ringX  = if ($isOn) { 32 } else { 56 }
    $light  = if ($isOn) { 12 } else { 0 }
    $coreLt = if ($isOn) { 15 } else { 0 }

    # 1. TRUE Convex Regular Octagonal Pedestal Base (y=0..4.5) - Exact 8-sided chamfered octagon!
    # Unrotated 6x14 + 14x6 cross + 45-deg rotated 14x6 + 6x14 cross = convex octagon flush at apothem 7.0!
    [void]$els.Add((Make-Elem "foot_ns" @(5.0, 0.0, 1.0) @(11.0, 1.0, 15.0) (BoxFaces @(5,0,1) @(11,1,15) 64 0)))
    [void]$els.Add((Make-Elem "foot_w"  @(1.0, 0.0, 5.0) @(5.0, 1.0, 11.0)  (BoxFaces @(1,0,5) @(5,1,11) 64 0)))
    [void]$els.Add((Make-Elem "foot_e"  @(11.0, 0.0, 5.0) @(15.0, 1.0, 11.0)(BoxFaces @(11,0,5) @(15,1,11) 64 0)))
    [void]$els.Add((Make-Elem "foot_diag_a" @(1.0, 0.0, 5.0) @(15.0, 1.0, 11.0) (BoxFaces @(1,0,5) @(15,1,11) 64 0) -rot ([ordered]@{ origin = @(8,0.5,8); axis = "y"; angle = 45 }) -inflate (-0.015)))
    [void]$els.Add((Make-Elem "foot_diag_b" @(5.0, 0.0, 1.0) @(11.0, 1.0, 15.0) (BoxFaces @(5,0,1) @(11,1,15) 64 0) -rot ([ordered]@{ origin = @(8,0.5,8); axis = "y"; angle = 45 }) -inflate (-0.02)))

    # Main armored convex octagonal pedestal body (y=1.0..3.5) with louvered vents
    $pedF1 = BoxFaces @(5.0, 1.0, 1.5) @(11.0, 3.5, 14.5) 0 0
    $pedF1.north = FaceObj (Make-UV 0 32 12 5)
    $pedF1.south = FaceObj (Make-UV 0 32 12 5)
    [void]$els.Add((Make-Elem "ped_body_ns" @(5.0, 1.0, 1.5) @(11.0, 3.5, 14.5) $pedF1))

    $pedFW = BoxFaces @(1.5, 1.0, 5.0) @(5.0, 3.5, 11.0) 0 0
    $pedFW.west = FaceObj (Make-UV 0 32 12 5)
    [void]$els.Add((Make-Elem "ped_body_w" @(1.5, 1.0, 5.0) @(5.0, 3.5, 11.0) $pedFW))

    $pedFE = BoxFaces @(11.0, 1.0, 5.0) @(14.5, 3.5, 11.0) 0 0
    $pedFE.east = FaceObj (Make-UV 0 32 12 5)
    [void]$els.Add((Make-Elem "ped_body_e" @(11.0, 1.0, 5.0) @(14.5, 3.5, 11.0) $pedFE))

    [void]$els.Add((Make-Elem "ped_diag_a" @(1.5, 1.0, 5.0) @(14.5, 3.5, 11.0) (BoxFaces @(1.5,1,5) @(14.5,3.5,11) 0 32) -rot ([ordered]@{ origin = @(8,2.25,8); axis = "y"; angle = 45 }) -inflate (-0.015)))
    [void]$els.Add((Make-Elem "ped_diag_b" @(5.0, 1.0, 1.5) @(11.0, 3.5, 14.5) (BoxFaces @(5,1,1.5) @(11,3.5,14.5) 0 32) -rot ([ordered]@{ origin = @(8,2.25,8); axis = "y"; angle = 45 }) -inflate (-0.02)))

    # Upper stepped convex octagonal rim cap (y=3.5..4.5)
    [void]$els.Add((Make-Elem "rim_ns" @(5.0, 3.5, 1.0) @(11.0, 4.5, 15.0) (BoxFaces @(5,3.5,1) @(11,4.5,15) 32 0)))
    [void]$els.Add((Make-Elem "rim_w"  @(1.0, 3.5, 5.0) @(5.0, 4.5, 11.0)  (BoxFaces @(1,3.5,5) @(5,4.5,11) 32 0)))
    [void]$els.Add((Make-Elem "rim_e"  @(11.0, 3.5, 5.0) @(15.0, 4.5, 11.0)(BoxFaces @(11,3.5,5) @(15,4.5,11) 32 0)))
    [void]$els.Add((Make-Elem "rim_diag_a" @(1.0, 3.5, 5.0) @(15.0, 4.5, 11.0) (BoxFaces @(1,3.5,5) @(15,4.5,11) 32 0) -rot ([ordered]@{ origin = @(8,4.0,8); axis = "y"; angle = 45 }) -inflate (-0.015)))
    [void]$els.Add((Make-Elem "rim_diag_b" @(5.0, 3.5, 1.0) @(11.0, 4.5, 15.0) (BoxFaces @(5,3.5,1) @(11,4.5,15) 32 0) -rot ([ordered]@{ origin = @(8,4.0,8); axis = "y"; angle = 45 }) -inflate (-0.02)))

    # 4 Glowing Amber Status LED strips inlaid cleanly into the 4 cardinal pedestal faces (dedicated 8x2 px!)
    $ledBars = @(
        @{ t="n"; f=@(6.0, 1.5, 1.0);  to=@(10.0, 2.5, 1.5); dir="north" },
        @{ t="s"; f=@(6.0, 1.5, 14.5); to=@(10.0, 2.5, 15.0); dir="south" },
        @{ t="w"; f=@(1.0, 1.5, 6.0);  to=@(1.5, 2.5, 10.0); dir="west" },
        @{ t="e"; f=@(14.5, 1.5, 6.0); to=@(15.0, 2.5, 10.0); dir="east" }
    )
    foreach ($lb in $ledBars) {
        $lf = BoxFaces $lb.f $lb.to $ledX 48
        $lf[$lb.dir] = FaceObj (Make-UV $ledX 48 8 2)
        [void]$els.Add((Make-Elem "ped_led_$($lb.t)" $lb.f $lb.to $lf -light $light -inflate (-0.002)))
    }
    # Solid steel framing lip directly over each LED bar
    [void]$els.Add((Make-Elem "led_trim_n" @(5.5, 2.5, 1.0) @(10.5, 3.0, 1.5) (BoxFaces @(5.5,2.5,1) @(10.5,3,1.5) 64 0)))
    [void]$els.Add((Make-Elem "led_trim_s" @(5.5, 2.5, 14.5) @(10.5, 3.0, 15.0) (BoxFaces @(5.5,2.5,14.5) @(10.5,3,15) 64 0)))
    [void]$els.Add((Make-Elem "led_trim_w" @(1.0, 2.5, 5.5) @(1.5, 3.0, 10.5) (BoxFaces @(1,2.5,5.5) @(1.5,3,10.5) 64 0)))
    [void]$els.Add((Make-Elem "led_trim_e" @(14.5, 2.5, 5.5) @(15.0, 3.0, 10.5) (BoxFaces @(14.5,2.5,5.5) @(15,3,10.5) 64 0)))

    # 2. Central Armored Console Column + Tiered Rings + Glowing Cyan Energy Coils
    [void]$els.Add((Make-Elem "core_shaft" @(5.5, 4.5, 5.5) @(10.5, 10.0, 10.5) (BoxFaces @(5.5,4.5,5.5) @(10.5,10,10.5) 0 80)))
    # Diagonal copper heat-sink fin banks around base of tower (45 deg rotated!)
    [void]$els.Add((Make-Elem "cop_fin_bank" @(4.5, 4.5, 4.5) @(11.5, 6.0, 11.5) (BoxFaces @(4.5,4.5,4.5) @(11.5,6,11.5) 112 32) -rot ([ordered]@{ origin = @(8,5.25,8); axis = "y"; angle = 45 }) -inflate (-0.01)))

    # Tier 1: Lower Glowing Cyan Energy Coil + Stepped Brushed-Steel Ring (compact so buttresses frame outside!)
    [void]$els.Add((Make-Elem "coil_1_a" @(4.5, 6.0, 4.5) @(11.5, 7.0, 11.5) (BoxFaces @(4.5,6,4.5) @(11.5,7,11.5) $coilX 32) -light $light))
    [void]$els.Add((Make-Elem "coil_1_b" @(5.0, 6.0, 5.0) @(11.0, 7.0, 11.0) (BoxFaces @(5,6,5) @(11,7,11) $coilX 32) -rot ([ordered]@{ origin = @(8,6.5,8); axis = "y"; angle = 45 }) -light $light -inflate (-0.012)))
    [void]$els.Add((Make-Elem "ring_1_a" @(4.5, 7.0, 4.5) @(11.5, 8.0, 11.5) (BoxFaces @(4.5,7,4.5) @(11.5,8,11.5) 64 0)))
    [void]$els.Add((Make-Elem "ring_1_b" @(5.0, 7.0, 5.0) @(11.0, 8.0, 11.0) (BoxFaces @(5,7,5) @(11,8,11) 64 0) -rot ([ordered]@{ origin = @(8,7.5,8); axis = "y"; angle = 45 }) -inflate (-0.012)))

    # Tier 2: Upper Glowing Cyan Energy Coil + Upper Stepped Ring
    [void]$els.Add((Make-Elem "coil_2_a" @(5.0, 8.0, 5.0) @(11.0, 9.0, 11.0) (BoxFaces @(5,8,5) @(11,9,11) $coilX 32) -light $light))
    [void]$els.Add((Make-Elem "coil_2_b" @(5.5, 8.0, 5.5) @(10.5, 9.0, 10.5) (BoxFaces @(5.5,8,5.5) @(10.5,9,10.5) $coilX 32) -rot ([ordered]@{ origin = @(8,8.5,8); axis = "y"; angle = 45 }) -light $light -inflate (-0.012)))
    [void]$els.Add((Make-Elem "ring_2_a" @(5.0, 9.0, 5.0) @(11.0, 10.0, 11.0) (BoxFaces @(5,9,5) @(11,10,11) 64 0)))
    [void]$els.Add((Make-Elem "ring_2_b" @(5.5, 9.0, 5.5) @(10.5, 10.0, 10.5) (BoxFaces @(5.5,9,5.5) @(10.5,10,10.5) 64 0) -rot ([ordered]@{ origin = @(8,9.5,8); axis = "y"; angle = 45 }) -inflate (-0.012)))

    # 3. Four Swept Angled Buttress Fins cleanly OUTSIDE the rings (ZERO clipping teeth!)
    # North (-Z): top leans BACK (+Z) => axis x, +22.5
    [void]$els.Add((Make-Elem "butt_n" @(7.0, 4.5, 2.0) @(9.0, 10.5, 3.5) (BoxFaces @(7,4.5,2) @(9,10.5,3.5) 32 0) -rot ([ordered]@{ origin = @(8.0, 4.5, 2.75); axis = "x"; angle = 22.5 }) -inflate (-0.008)))
    # South (+Z): top leans FORWARD (-Z) => axis x, -22.5
    [void]$els.Add((Make-Elem "butt_s" @(7.0, 4.5, 12.5) @(9.0, 10.5, 14.0) (BoxFaces @(7,4.5,12.5) @(9,10.5,14) 32 0) -rot ([ordered]@{ origin = @(8.0, 4.5, 13.25); axis = "x"; angle = -22.5 }) -inflate (-0.008)))
    # West (-X): top leans RIGHT (+X) => axis z, -22.5
    [void]$els.Add((Make-Elem "butt_w" @(2.0, 4.5, 7.0) @(3.5, 10.5, 9.0) (BoxFaces @(2,4.5,7) @(3.5,10.5,9) 32 0) -rot ([ordered]@{ origin = @(2.75, 4.5, 8.0); axis = "z"; angle = -22.5 }) -inflate (-0.008)))
    # East (+X): top leans LEFT (-X) => axis z, +22.5
    [void]$els.Add((Make-Elem "butt_e" @(12.5, 4.5, 7.0) @(14.0, 10.5, 9.0) (BoxFaces @(12.5,4.5,7) @(14,10.5,9) 32 0) -rot ([ordered]@{ origin = @(13.25, 4.5, 8.0); axis = "z"; angle = 22.5 }) -inflate (-0.008)))

    # Copper upper radiator caps nestled between buttresses on top of ring_2
    [void]$els.Add((Make-Elem "cop_top_cap" @(6.0, 9.5, 6.0) @(10.0, 10.5, 10.0) (BoxFaces @(6,9.5,6) @(10,10.5,10) 112 32) -rot ([ordered]@{ origin = @(8,10,8); axis = "y"; angle = 45 }) -inflate (-0.008)))

    # 4. Copper Emitter Collar & 4 Angled Cradle Prongs (y=10..13)
    [void]$els.Add((Make-Elem "emit_base" @(5.5, 10.0, 5.5) @(10.5, 11.0, 10.5) (BoxFaces @(5.5,10,5.5) @(10.5,11,10.5) 96 0)))
    [void]$els.Add((Make-Elem "emit_oct"  @(6.0, 10.5, 6.0) @(10.0, 11.5, 10.0) (BoxFaces @(6,10.5,6) @(10,11.5,10) 96 0) -rot ([ordered]@{ origin = @(8,11,8); axis = "y"; angle = 45 }) -inflate (-0.008)))
    # Glowing amber emitter core pad sitting in the cradle pit
    [void]$els.Add((Make-Elem "emit_pit" @(6.5, 11.0, 6.5) @(9.5, 11.5, 9.5) (BoxFaces @(6.5,11,6.5) @(9.5,11.5,9.5) $ledX 32) -light $coreLt))

    # 4 Copper Claw Prongs flaring slightly outward from the emitter rim!
    # North (-Z): top leans FORWARD (-Z) => axis x, -22.5
    [void]$els.Add((Make-Elem "prong_n" @(7.5, 11.0, 5.5) @(8.5, 13.0, 6.5) (BoxFaces @(7.5,11,5.5) @(8.5,13,6.5) 96 0) -rot ([ordered]@{ origin = @(8.0, 11.0, 6.0); axis = "x"; angle = -22.5 }) -inflate (-0.006)))
    # South (+Z): top leans BACK (+Z) => axis x, +22.5
    [void]$els.Add((Make-Elem "prong_s" @(7.5, 11.0, 9.5) @(8.5, 13.0, 10.5) (BoxFaces @(7.5,11,9.5) @(8.5,13,10.5) 96 0) -rot ([ordered]@{ origin = @(8.0, 11.0, 10.0); axis = "x"; angle = 22.5 }) -inflate (-0.006)))
    # West (-X): top leans LEFT (-X) => axis z, +22.5
    [void]$els.Add((Make-Elem "prong_w" @(5.5, 11.0, 7.5) @(6.5, 13.0, 8.5) (BoxFaces @(5.5,11,7.5) @(6.5,13,8.5) 96 0) -rot ([ordered]@{ origin = @(6.0, 11.0, 8.0); axis = "z"; angle = 22.5 }) -inflate (-0.006)))
    # East (+X): top leans RIGHT (+X) => axis z, -22.5
    [void]$els.Add((Make-Elem "prong_e" @(9.5, 11.0, 7.5) @(10.5, 13.0, 8.5) (BoxFaces @(9.5,11,7.5) @(10.5,13,8.5) 96 0) -rot ([ordered]@{ origin = @(10.0, 11.0, 8.0); axis = "z"; angle = -22.5 }) -inflate (-0.006)))

    # 5. Floating Faceted Cyan Holographic Chrono-Globe + Glowing Amber Solar Core!
    # Center of globe at (8.0, 14.0, 8.0)
    # Inner glowing amber-gold solar core (2x2x2 diamond rotated 45 deg on Y)
    [void]$els.Add((Make-Elem "solar_core" @(7.0, 13.0, 7.0) @(9.0, 15.0, 9.0) (BoxFaces @(7,13,7) @(9,15,9) $ledX 32) -rot ([ordered]@{ origin = @(8.0, 14.0, 8.0); axis = "y"; angle = 45 }) -light $coreLt))

    # Outer cutout faceted cyan holographic shell (4x4x4 = 8x8 px EXACT per face!)
    $orbF = BoxFaces @(6.0, 12.0, 6.0) @(10.0, 16.0, 10.0) $orbX 56
    [void]$els.Add((Make-Elem "chrono_shell_a" @(6.0, 12.0, 6.0) @(10.0, 16.0, 10.0) $orbF -light $light))
    [void]$els.Add((Make-Elem "chrono_shell_b" @(6.0, 12.0, 6.0) @(10.0, 16.0, 10.0) $orbF -rot ([ordered]@{ origin = @(8.0, 14.0, 8.0); axis = "y"; angle = 45 }) -light $light -inflate (-0.008)))

    # Floating holographic orbital equatorial ring (flat 10x0x10 double-sided plane at y=14.0!)
    # Use 0.5 height? Better: thin 0.0-thickness? Audit-Model skips fh==0, wait: make up/down ONLY faces on a 0-height plane or 0.5 height?
    # Let's put up + down faces on a 10x0.5x10 slab? No, up+down on 10x0x10 renders razor crisp! And Audit-Model handles 0-height cleanly if side faces omitted.
    $ringFaces = [ordered]@{
        up   = FaceObj (Make-UV $ringX 56 20 20)
        down = FaceObj (Make-UV $ringX 56 20 20)
    }
    [void]$els.Add((Make-Elem "chrono_ring" @(3.0, 14.0, 3.0) @(13.0, 14.0, 13.0) $ringFaces -light $light))

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/world_controller_atlas"
            particle = "tomyen:block/world_controller_atlas"
        }
        elements = $els
        display = [ordered]@{
            gui                  = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
            ground               = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
            thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
            firstperson_righthand= [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
            firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        }
    }
}

$mOff = Build-WorldController $false
$mOn  = Build-WorldController $true
Audit-Model $mOff "world_controller_off"
Audit-Model $mOn  "world_controller_on"

$mOff | ConvertTo-Json -Depth 12 | Set-Content -Path $outOff -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content -Path $outOn  -Encoding UTF8
Write-Host "Wrote $outOff and $outOn" -ForegroundColor Green
