# ==============================================================================
# TOMYEN 3D Block Builder: storage_core (off + on)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, Mojang Jappa style
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$repoRoot = "C:\Users\unima\github\TOMYEN"
$atlasPath = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\block\storage_core_atlas.png"
$outOff    = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\storage_core_off.json"
$outOn     = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\storage_core_on.json"

$bmp = New-Atlas 128 128

# --- Material Plates (128x128 Atlas) ---
# (0,0) 32x32: Dark indigo-slate housing armor
Paint-JappaPlate $bmp 0 0 32 32 $script:PAL_IRON_DARK -seed 11 -rivets $true -panelSeam $true -aoBottom $true
# (32,0) 32x32: Mid slate-iron frame & bevel trim
Paint-JappaPlate $bmp 32 0 32 32 $script:PAL_IRON_FRAME -seed 22 -rivets $true
# (64,0) 32x32: Clean steel trim / top collar
Paint-JappaPlate $bmp 64 0 32 32 $script:PAL_STEEL_BRIGHT -seed 33
# (96,0) 32x32: Warm brass corner ribs & clamps
Paint-JappaPlate $bmp 96 0 32 32 $script:PAL_BRASS -seed 44 -rivets $true
# (0,32) 32x32: Warm copper accent collars
Paint-JappaPlate $bmp 0 32 32 32 $script:PAL_COPPER -seed 55 -rivets $false

# (32,32) 24x24: Horizontal cooling louvers for recessed corner pillars
Paint-Vents $bmp 32 32 24 24 $script:PAL_IRON_DARK -horizontal $true

# (64,64) 32x32: Smooth brass containment strap
Paint-JappaPlate $bmp 64 64 32 32 $script:PAL_BRASS -seed 66 -rivets $false
$bDark = HexColor $script:PAL_BRASS[0]
$sDark = HexColor $script:PAL_IRON_DARK[0]
$sMid  = HexColor $script:PAL_IRON_FRAME[2]
# Brass vent notch strip (96,64) 16x24
Paint-JappaPlate $bmp 96 64 16 24 $script:PAL_BRASS -seed 67 -rivets $false
for ($y = 3; $y -lt 21; $y += 2) {
    for ($x = 2; $x -lt 14; $x++) {
        Set-Px $bmp (96+$x) (64+$y) $sDark
        if ($y+1 -lt 21) { Set-Px $bmp (96+$x) (64+$y+1) $sMid }
    }
}

# (0,64) 24x24: Top/bottom octagonal central deck plate (12x12 voxels -> 24x24 px)
Paint-JappaPlate $bmp 0 64 24 24 $script:PAL_IRON_FRAME -seed 71 -softBevel $true
$d0 = HexColor $script:PAL_IRON_DARK[0]
$d1 = HexColor $script:PAL_IRON_DARK[1]
$d2 = HexColor $script:PAL_IRON_DARK[2]
$d3 = HexColor $script:PAL_IRON_FRAME[3]
# Recessed circular/octagonal hatch border
for ($y = 0; $y -lt 24; $y++) {
    for ($x = 0; $x -lt 24; $x++) {
        $dx = [Math]::Abs($x - 11.5); $dy = [Math]::Abs($y - 11.5)
        $oct = [Math]::Max([Math]::Max($dx, $dy), ($dx + $dy) * 0.72)
        if ($oct -gt 8.2 -and $oct -le 9.6) {
            Set-Px $bmp (0+$x) (64+$y) $d1
        } elseif ($oct -le 8.2 -and $oct -gt 7.2) {
            Set-Px $bmp (0+$x) (64+$y) $d3
        } elseif ($oct -le 7.2) {
            $n = SmoothHash $x $y 72
            Set-Px $bmp (0+$x) (64+$y) $(if ($n -gt 0.56) { $d2 } else { $d1 })
        }
    }
}

# (32,64) 24x24: Bottom armored frame slab (12x12)
Paint-JappaPlate $bmp 32 64 24 24 $script:PAL_IRON_DARK -seed 88 -rivets $true -panelSeam $true

# --- Glowing Storage Screen ON (56,32) 18x18 px (9x9 voxels) ---
$sx = 56; $sy = 32
$cEdge = HexColor "#0e222b"
$cBg0  = HexColor "#143d4a"
$cBg1  = HexColor "#1b5868"
$cBg2  = HexColor "#267d8e"
$cGlint= HexColor "#54c2c9"
$cCyan = HexColor "#63f0eb"
$cHi   = HexColor "#c2fff9"
$cWhite= HexColor "#efffff"

for ($y = 0; $y -lt 18; $y++) {
    for ($x = 0; $x -lt 18; $x++) {
        $c = $cBg1
        if ($x -eq 0 -or $x -eq 17 -or $y -eq 0 -or $y -eq 17) { $c = $cEdge }
        elseif ($x -eq 1 -or $x -eq 16 -or $y -eq 1 -or $y -eq 16) { $c = $cBg0 }
        else {
            # Soft diagonal glass reflection band
            if (($x + $y) -ge 6 -and ($x + $y) -le 8) { $c = $cBg2 }
            elseif (($x + $y) -eq 19 -or ($x + $y) -eq 20) { $c = $cGlint }
            # Top-left bright specular pixel glint
            if (($x -eq 2 -and $y -eq 2) -or ($x -eq 3 -and $y -eq 2) -or ($x -eq 2 -and $y -eq 3)) { $c = $cHi }
            # Subtle isometric holographic cube glow behind data UI
            $dx = [Math]::Abs($x - 8.5); $dy = [Math]::Abs($y - 8.0)
            if (($dx + $dy) -le 4.2 -and $dx -le 3.5) {
                $c = if ($y -le 6) { $cGlint } elseif ($x -le 8) { $cBg2 } else { $cCyan }
            }
        }
        Set-Px $bmp ($sx+$x) ($sy+$y) $c
    }
}
# Crisp glowing cyan data readout bars (left side, matching concept!)
for ($x = 3; $x -le 7; $x++)  { Set-Px $bmp ($sx+$x) ($sy+4) $cHi }
for ($x = 3; $x -le 6; $x++)  { Set-Px $bmp ($sx+$x) ($sy+6) $cCyan }
for ($x = 3; $x -le 8; $x++)  { Set-Px $bmp ($sx+$x) ($sy+8) $cCyan }
for ($x = 3; $x -le 7; $x++)  { Set-Px $bmp ($sx+$x) ($sy+12) $cHi }
for ($x = 3; $x -le 8; $x++)  { Set-Px $bmp ($sx+$x) ($sy+14) $cCyan }
# 2x2 glowing storage matrix grid icons (bottom-right, matching concept!)
foreach ($gx in @(10, 13)) {
    foreach ($gy in @(10, 13)) {
        Set-Px $bmp ($sx+$gx)   ($sy+$gy)   $cWhite
        Set-Px $bmp ($sx+$gx+1) ($sy+$gy)   $cHi
        Set-Px $bmp ($sx+$gx)   ($sy+$gy+1) $cHi
        Set-Px $bmp ($sx+$gx+1) ($sy+$gy+1) $cCyan
    }
}
# Small header status bar top right
for ($x = 11; $x -le 14; $x++) { Set-Px $bmp ($sx+$x) ($sy+4) $cHi }
for ($x = 12; $x -le 14; $x++) { Set-Px $bmp ($sx+$x) ($sy+6) $cCyan }

# --- Storage Screen OFF (76,32) 18x18 px (9x9 voxels) ---
$fx = 76; $fy = 32
$oEdge = HexColor "#0f141a"
$oBg0  = HexColor "#18212b"
$oBg1  = HexColor "#212e3b"
$oGlint= HexColor "#2e4152"
$oDim  = HexColor "#2b4d52"
for ($y = 0; $y -lt 18; $y++) {
    for ($x = 0; $x -lt 18; $x++) {
        $c = $oBg1
        if ($x -eq 0 -or $x -eq 17 -or $y -eq 0 -or $y -eq 17) { $c = $oEdge }
        elseif ($x -eq 1 -or $x -eq 16 -or $y -eq 1 -or $y -eq 16) { $c = $oBg0 }
        else {
            if (($x + $y) -ge 8 -and ($x + $y) -le 10) { $c = $oGlint }
            elseif ($x -eq 2 -and $y -eq 2) { $c = $oGlint }
        }
        Set-Px $bmp ($fx+$x) ($fy+$y) $c
    }
}
for ($x = 3; $x -le 8; $x++) { Set-Px $bmp ($fx+$x) ($fy+4) $oDim }
for ($x = 3; $x -le 7; $x++) { Set-Px $bmp ($fx+$x) ($fy+12) $oDim }
foreach ($gx in @(10, 13)) {
    foreach ($gy in @(10, 13)) {
        Set-Px $bmp ($fx+$gx) ($fy+$gy) $oDim
        Set-Px $bmp ($fx+$gx+1) ($fy+$gy+1) $oDim
    }
}

# --- Glowing LED strip ON (96,32) 16x16 & OFF (112,32) 16x16 ---
Paint-GlowCore $bmp 96 32 16 16 $script:PAL_CYAN_GLOW
Paint-JappaPlate $bmp 112 32 16 16 @("#102226","#183238","#1f414a","#29525c","#346570") -seed 99

# (0,96) 32x16: Horizontal bezel edge steel bar with small bolts
Paint-JappaPlate $bmp 0 96 32 16 $script:PAL_IRON_FRAME -seed 102 -rivets $true -aoBottom $true

# (32,96) 16x16: Corner vertical brass solid plate
Paint-JappaPlate $bmp 32 96 16 16 $script:PAL_BRASS -seed 103 -rivets $false

# (48,96) 16x16: Dark steel recessed corner shoe
Paint-JappaPlate $bmp 48 96 16 16 $script:PAL_IRON_DARK -seed 104 -rivets $false

# Save atlas PNG
$atlasDir = Split-Path -Parent $atlasPath
if (-not (Test-Path $atlasDir)) { New-Item -ItemType Directory -Force -Path $atlasDir | Out-Null }
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

# Helper: build 6 faces mapped to a region (px, py) with EXACT 2.0 px/voxel sizing!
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

function Build-StorageCore([bool]$isOn) {
    $els = New-Object System.Collections.ArrayList
    $scrX = if ($isOn) { 56 } else { 76 }
    $ledX = if ($isOn) { 96 } else { 112 }
    $scrLight = if ($isOn) { 12 } else { 0 }
    $ledLight = if ($isOn) { 12 } else { 0 }

    # 1. Core inner armored chamber (12x12x12)
    [void]$els.Add((Make-Elem "inner_core" @(2.0, 2.0, 2.0) @(14.0, 14.0, 14.0) (BoxFaces @(2,2,2) @(14,14,14) 0 0)))

    # 2. Chamfered octagonal base (split wings to eliminate coplanar z-fighting!)
    [void]$els.Add((Make-Elem "base_ns" @(2.5, 0.0, 0.5) @(13.5, 2.0, 15.5) (BoxFaces @(2.5,0,0.5) @(13.5,2,15.5) 0 0)))
    [void]$els.Add((Make-Elem "base_w"  @(0.5, 0.0, 2.5) @(2.5, 2.0, 13.5)  (BoxFaces @(0.5,0,2.5) @(2.5,2,13.5) 0 0)))
    [void]$els.Add((Make-Elem "base_e"  @(13.5, 0.0, 2.5) @(15.5, 2.0, 13.5) (BoxFaces @(13.5,0,2.5) @(15.5,2,13.5) 0 0)))
    [void]$els.Add((Make-Elem "base_rim_ns" @(3.0, 2.0, 1.0) @(13.0, 2.5, 15.0) (BoxFaces @(3,2,1) @(13,2.5,15) 32 0)))
    [void]$els.Add((Make-Elem "base_rim_w"  @(1.0, 2.0, 3.0) @(3.0, 2.5, 13.0)  (BoxFaces @(1,2,3) @(3,2.5,13) 32 0)))
    [void]$els.Add((Make-Elem "base_rim_e"  @(13.0, 2.0, 3.0) @(15.0, 2.5, 13.0) (BoxFaces @(13,2,3) @(15,2.5,13) 32 0)))

    # 3. Chamfered octagonal top crown + inlaid central hatch deck (split wings, zero z-fighting!)
    [void]$els.Add((Make-Elem "top_ns" @(2.5, 14.0, 0.5) @(13.5, 15.5, 15.5) (BoxFaces @(2.5,14,0.5) @(13.5,15.5,15.5) 0 0)))
    [void]$els.Add((Make-Elem "top_w"  @(0.5, 14.0, 2.5) @(2.5, 15.5, 13.5)  (BoxFaces @(0.5,14,2.5) @(2.5,15.5,13.5) 0 0)))
    [void]$els.Add((Make-Elem "top_e"  @(13.5, 14.0, 2.5) @(15.5, 15.5, 13.5) (BoxFaces @(13.5,14,2.5) @(15.5,15.5,13.5) 0 0)))
    [void]$els.Add((Make-Elem "top_rim_ns" @(3.0, 13.5, 1.0) @(13.0, 14.0, 15.0) (BoxFaces @(3,13.5,1) @(13,14,15) 32 0)))
    [void]$els.Add((Make-Elem "top_rim_w"  @(1.0, 13.5, 3.0) @(3.0, 14.0, 13.0)  (BoxFaces @(1,13.5,3) @(3,14,13) 32 0)))
    [void]$els.Add((Make-Elem "top_rim_e"  @(13.0, 13.5, 3.0) @(15.0, 14.0, 13.0) (BoxFaces @(13,13.5,3) @(15,14,13) 32 0)))
    # Raised top deck plate (12x0.5x12 with exact 24x24 hatch texture on UP!)
    $topCapFaces = BoxFaces @(2,15.5,2) @(14,16,14) 32 0
    $topCapFaces.up = FaceObj (Make-UV 0 64 24 24)
    [void]$els.Add((Make-Elem "top_hatch" @(2.0, 15.5, 2.0) @(14.0, 16.0, 14.0) $topCapFaces))

    # 4. 4x Recessed louvered corner columns rotated 45 deg around Y (zero coplanar overlap!)
    $corners = @(
        @{ tag = "nw"; cx = 2.0;  cz = 2.0;  rot = 45;  sx = -1; sz = -1 },
        @{ tag = "ne"; cx = 14.0; cz = 2.0;  rot = -45; sx =  1; sz = -1 },
        @{ tag = "sw"; cx = 2.0;  cz = 14.0; rot = -45; sx = -1; sz =  1 },
        @{ tag = "se"; cx = 14.0; cz = 14.0; rot = 45;  sx =  1; sz =  1 }
    )
    foreach ($co in $corners) {
        $cx = $co.cx; $cz = $co.cz; $r = $co.rot
        # Dark vertical louvered spine recessed inside corner (3.0x12.0x1.5)
        $ventF = BoxFaces @(($cx-1.5), 2.0, ($cz-0.75)) @(($cx+1.5), 14.0, ($cz+0.75)) 32 32
        [void]$els.Add((Make-Elem "corner_vent_$($co.tag)" @(($cx-1.5), 2.0, ($cz-0.75)) @(($cx+1.5), 14.0, ($cz+0.75)) $ventF -rot ([ordered]@{ origin = @($cx, 8.0, $cz); axis = "y"; angle = $r }) -inflate (-0.008)))

        # Bottom brass containment clamp shoe (gripping corner at y=0..4)
        $botClampF = BoxFaces @(($cx-2.0), 0.5, ($cz-1.5)) @(($cx+2.0), 4.0, ($cz+1.5)) 96 0
        [void]$els.Add((Make-Elem "brass_bot_$($co.tag)" @(($cx-2.0), 0.5, ($cz-1.5)) @(($cx+2.0), 4.0, ($cz+1.5)) $botClampF -rot ([ordered]@{ origin = @($cx, 2.0, $cz); axis = "y"; angle = $r }) -inflate (-0.008)))

        # Top brass containment clamp shoe reaching cleanly over upper rim (y=12..16)
        $topClampF = BoxFaces @(($cx-2.0), 12.0, ($cz-1.5)) @(($cx+2.0), 16.0, ($cz+1.5)) 96 0
        [void]$els.Add((Make-Elem "brass_top_$($co.tag)" @(($cx-2.0), 12.0, ($cz-1.5)) @(($cx+2.0), 16.0, ($cz+1.5)) $topClampF -rot ([ordered]@{ origin = @($cx, 14.0, $cz); axis = "y"; angle = $r }) -inflate (-0.008)))

        # Center brass ribbed waist collar band (y=6.5..9.5)
        $midClampF = BoxFaces @(($cx-2.0), 6.5, ($cz-1.5)) @(($cx+2.0), 9.5, ($cz+1.5)) 96 64
        [void]$els.Add((Make-Elem "brass_mid_$($co.tag)" @(($cx-2.0), 6.5, ($cz-1.5)) @(($cx+2.0), 9.5, ($cz+1.5)) $midClampF -rot ([ordered]@{ origin = @($cx, 8.0, $cz); axis = "y"; angle = $r }) -inflate (-0.008)))

        # Narrow outer brass strap cleanly proud of recessed louver column (1.0x8.0x2.0)
        $strapF = BoxFaces @(($cx-0.5), 4.0, ($cz-1.0)) @(($cx+0.5), 12.0, ($cz+1.0)) 32 96
        [void]$els.Add((Make-Elem "brass_strap_$($co.tag)" @(($cx-0.5), 4.0, ($cz-1.0)) @(($cx+0.5), 12.0, ($cz+1.0)) $strapF -rot ([ordered]@{ origin = @($cx, 8.0, $cz); axis = "y"; angle = $r }) -inflate (-0.012)))
    }

    # 5. Four sculpted dark-steel rim brackets on cardinal edges matching clean octagon top
    $topTabOffsets = @(
        @{ tag = "n"; from = @(6.5, 14.0, 0.5); to = @(9.5, 15.5, 1.5) },
        @{ tag = "s"; from = @(6.5, 14.0, 14.5); to = @(9.5, 15.5, 15.5) },
        @{ tag = "w"; from = @(0.5, 14.0, 6.5); to = @(1.5, 15.5, 9.5) },
        @{ tag = "e"; from = @(14.5, 14.0, 6.5); to = @(15.5, 15.5, 9.5) }
    )
    foreach ($tb in $topTabOffsets) {
        [void]$els.Add((Make-Elem "top_tab_$($tb.tag)" $tb.from $tb.to (BoxFaces $tb.from $tb.to 64 0) -inflate (-0.004)))
    }
    # Small matching cyan status LEDs inlaid at top & bottom of each face
    $ledDefs = @(
        @{ tag = "n_t"; from = @(7.0, 13.5, 0.5); to = @(9.0, 14.0, 1.0) },
        @{ tag = "s_t"; from = @(7.0, 13.5, 15.0); to = @(9.0, 14.0, 15.5) },
        @{ tag = "w_t"; from = @(0.5, 13.5, 7.0); to = @(1.0, 14.0, 9.0) },
        @{ tag = "e_t"; from = @(15.0, 13.5, 7.0); to = @(15.5, 14.0, 9.0) },
        @{ tag = "n_b"; from = @(7.0, 2.0, 0.5); to = @(9.0, 2.5, 1.0) },
        @{ tag = "s_b"; from = @(7.0, 2.0, 15.0); to = @(9.0, 2.5, 15.5) },
        @{ tag = "w_b"; from = @(0.5, 2.0, 7.0); to = @(1.0, 2.5, 9.0) },
        @{ tag = "e_b"; from = @(15.0, 2.0, 7.0); to = @(15.5, 2.5, 9.0) }
    )
    foreach ($ld in $ledDefs) {
        [void]$els.Add((Make-Elem "led_$($ld.tag)" $ld.from $ld.to (BoxFaces $ld.from $ld.to $ledX 32) -light $ledLight -inflate (-0.002)))
    }

    # 6. Four Cardinal Framed Glass Telemetry Displays (North, South, West, East)
    # Screen panels are 9x9 voxels (18x18 px EXACT!) recessed cleanly inside beveled frames
    # North (-Z)
    [void]$els.Add((Make-Elem "bez_n_t" @(2.5, 12.5, 1.0) @(13.5, 13.5, 2.0) (BoxFaces @(2.5,12.5,1) @(13.5,13.5,2) 0 96)))
    [void]$els.Add((Make-Elem "bez_n_b" @(2.5, 2.5, 1.0)  @(13.5, 3.5, 2.0)  (BoxFaces @(2.5,2.5,1)  @(13.5,3.5,2)  0 96)))
    [void]$els.Add((Make-Elem "bez_n_l" @(2.5, 3.5, 1.0)  @(3.5, 12.5, 2.0)  (BoxFaces @(2.5,3.5,1)  @(3.5,12.5,2)  32 0)))
    [void]$els.Add((Make-Elem "bez_n_r" @(12.5, 3.5, 1.0) @(13.5, 12.5, 2.0) (BoxFaces @(12.5,3.5,1) @(13.5,12.5,2) 32 0)))
    [void]$els.Add((Make-Elem "screen_n" @(3.5, 3.5, 1.5) @(12.5, 12.5, 2.0) ([ordered]@{ north = FaceObj (Make-UV $scrX $sy 18 18) }) -light $scrLight))

    # South (+Z)
    [void]$els.Add((Make-Elem "bez_s_t" @(2.5, 12.5, 14.0) @(13.5, 13.5, 15.0) (BoxFaces @(2.5,12.5,14) @(13.5,13.5,15) 0 96)))
    [void]$els.Add((Make-Elem "bez_s_b" @(2.5, 2.5, 14.0)  @(13.5, 3.5, 15.0)  (BoxFaces @(2.5,2.5,14)  @(13.5,3.5,15)  0 96)))
    [void]$els.Add((Make-Elem "bez_s_l" @(2.5, 3.5, 14.0)  @(3.5, 12.5, 15.0)  (BoxFaces @(2.5,3.5,14)  @(3.5,12.5,15)  32 0)))
    [void]$els.Add((Make-Elem "bez_s_r" @(12.5, 3.5, 14.0) @(13.5, 12.5, 15.0) (BoxFaces @(12.5,3.5,14) @(13.5,12.5,15) 32 0)))
    [void]$els.Add((Make-Elem "screen_s" @(3.5, 3.5, 14.0) @(12.5, 12.5, 14.5) ([ordered]@{ south = FaceObj (Make-UV $scrX $sy 18 18) }) -light $scrLight))

    # West (-X)
    [void]$els.Add((Make-Elem "bez_w_t" @(1.0, 12.5, 2.5) @(2.0, 13.5, 13.5) (BoxFaces @(1,12.5,2.5) @(2,13.5,13.5) 0 96)))
    [void]$els.Add((Make-Elem "bez_w_b" @(1.0, 2.5, 2.5)  @(2.0, 3.5, 13.5)  (BoxFaces @(1,2.5,2.5)  @(2,3.5,13.5)  0 96)))
    [void]$els.Add((Make-Elem "bez_w_l" @(1.0, 3.5, 2.5)  @(2.0, 12.5, 3.5)  (BoxFaces @(1,3.5,2.5)  @(2,12.5,3.5)  32 0)))
    [void]$els.Add((Make-Elem "bez_w_r" @(1.0, 3.5, 12.5) @(2.0, 12.5, 13.5) (BoxFaces @(1,3.5,12.5) @(2,12.5,13.5) 32 0)))
    [void]$els.Add((Make-Elem "screen_w" @(1.5, 3.5, 3.5) @(2.0, 12.5, 12.5) ([ordered]@{ west = FaceObj (Make-UV $scrX $sy 18 18) }) -light $scrLight))

    # East (+X)
    [void]$els.Add((Make-Elem "bez_e_t" @(14.0, 12.5, 2.5) @(15.0, 13.5, 13.5) (BoxFaces @(14,12.5,2.5) @(15,13.5,13.5) 0 96)))
    [void]$els.Add((Make-Elem "bez_e_b" @(14.0, 2.5, 2.5)  @(15.0, 3.5, 13.5)  (BoxFaces @(14,2.5,2.5)  @(15,3.5,13.5)  0 96)))
    [void]$els.Add((Make-Elem "bez_e_l" @(14.0, 3.5, 2.5)  @(15.0, 12.5, 3.5)  (BoxFaces @(14,3.5,2.5)  @(15,12.5,3.5)  32 0)))
    [void]$els.Add((Make-Elem "bez_e_r" @(14.0, 3.5, 12.5) @(15.0, 12.5, 13.5) (BoxFaces @(14,3.5,12.5) @(15,12.5,13.5) 32 0)))
    [void]$els.Add((Make-Elem "screen_e" @(14.0, 3.5, 3.5) @(14.5, 12.5, 12.5) ([ordered]@{ east = FaceObj (Make-UV $scrX $sy 18 18) }) -light $scrLight))

    # 7. Four Diagonal Angled Brass Side-Trim Brackets (22.5 deg? 45 deg crisp angled elbows!)
    # Upper & lower copper trim bands tucked along the 4 side bevel edges
    $copperCols = @(
        @{ tag = "n_l"; from = @(2.0, 3.5, 1.5); to = @(2.5, 12.5, 2.0) },
        @{ tag = "n_r"; from = @(13.5, 3.5, 1.5); to = @(14.0, 12.5, 2.0) },
        @{ tag = "s_l"; from = @(2.0, 3.5, 14.0); to = @(2.5, 12.5, 14.5) },
        @{ tag = "s_r"; from = @(13.5, 3.5, 14.0); to = @(14.0, 12.5, 14.5) },
        @{ tag = "w_f"; from = @(1.5, 3.5, 2.0); to = @(2.0, 12.5, 2.5) },
        @{ tag = "w_b"; from = @(1.5, 3.5, 13.5); to = @(2.0, 12.5, 14.0) },
        @{ tag = "e_f"; from = @(14.0, 3.5, 2.0); to = @(14.5, 12.5, 2.5) },
        @{ tag = "e_b"; from = @(14.0, 3.5, 13.5); to = @(14.5, 12.5, 14.0) }
    )
    foreach ($cc in $copperCols) {
        [void]$els.Add((Make-Elem "copper_trim_$($cc.tag)" $cc.from $cc.to (BoxFaces $cc.from $cc.to 0 32) -inflate (-0.005)))
    }

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/storage_core_atlas"
            particle = "tomyen:block/storage_core_atlas"
        }
        elements = $els
        display = [ordered]@{
            gui    = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
            ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed  = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
        }
    }
}

$mOff = Build-StorageCore $false
$mOn  = Build-StorageCore $true
Audit-Model $mOff "storage_core_off"
Audit-Model $mOn  "storage_core_on"

$mOff | ConvertTo-Json -Depth 12 | Set-Content -Path $outOff -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content -Path $outOn  -Encoding UTF8
Write-Host "Wrote $outOff and $outOn" -ForegroundColor Green
