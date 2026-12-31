# ==============================================================================
# TOMYEN 3D Block Builder: slop_mill (off + on)
# Front faces North (-Z). Strict 2.000 px/voxel (128x128 atlas), 0 mixels.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$repoRoot = "C:\Users\unima\github\TOMYEN"
$atlasPath = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\block\slop_mill_atlas.png"
$outOff    = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\slop_mill_off.json"
$outOn     = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\slop_mill_on.json"

$bmp = New-Atlas 128 128

# --- Material Plates ---
# (0,0) 32x32: Dark slate chassis steel
Paint-JappaPlate $bmp 0 0 32 32 $script:PAL_IRON_DARK -seed 201 -rivets $true -panelSeam $true -aoBottom $true
# (32,0) 32x32: Mid steel trim / cheeks / hopper walls
Paint-JappaPlate $bmp 32 0 32 32 $script:PAL_IRON_FRAME -seed 202 -rivets $true
# (64,0) 32x32: Bright brushed steel output tray / pipes / lip
Paint-JappaPlate $bmp 64 0 32 32 $script:PAL_STEEL_BRIGHT -seed 203 -rivets $false
# (96,0) 32x32: Warm brass bearing hubs & collars
Paint-JappaPlate $bmp 96 0 32 32 $script:PAL_BRASS -seed 204 -rivets $true

# (0,32) 32x16: Ribbed warm copper printing roller (horizontal cylinder grooves!)
$copCols = @($script:PAL_COPPER | ForEach-Object { HexColor $_ })
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 32; $x++) {
        $rib = ($y % 2)
        $sheen = [Math]::Sin(($x * 0.28) + 0.5) * 0.5
        $baseVal = if ($rib -eq 0) { 3.2 } else { 1.4 }
        $val = $baseVal + $sheen + ((SmoothHash $x $y 205) - 0.5) * 0.5
        if ($x -eq 0 -or $x -eq 31) { $val -= 0.9 }
        Set-Px $bmp $x (32+$y) $copCols[[int][Math]::Round((ClampVal $val 0 4))]
    }
}

# (32,32) 32x8: Crisp diagonal hazard caution stripe (24x4 px = 12x2 voxels? Full 28x4 px = 14x2!)
$hzDark = HexColor "#21242b"
$hzMid  = HexColor "#b88725"
$hzHi   = HexColor "#e6b843"
$hzShad = HexColor "#7a5315"
for ($y = 0; $y -lt 8; $y++) {
    for ($x = 0; $x -lt 32; $x++) {
        $stripe = (($x + $y) % 6)
        if ($stripe -lt 3) {
            $c = if ($y -eq 0) { $hzHi } elseif ($y -ge 3) { $hzShad } else { $hzMid }
        } else {
            $c = $hzDark
        }
        Set-Px $bmp (32+$x) (32+$y) $c
    }
}

# (64,32) 24x24: Side panel louver vents
Paint-Vents $bmp 64 32 24 24 $script:PAL_IRON_DARK -horizontal $true

# (96,32) 16x16: Analog pressure gauge face (6x6 px = 3x3 voxels at 96,32)
Paint-JappaPlate $bmp 96 32 16 16 $script:PAL_BRASS -seed 208
$gBg = HexColor "#e8e3d5"
$gSh = HexColor "#c2bba8"
$gNd = HexColor "#a63438"
$gTk = HexColor "#343a44"
for ($y = 1; $y -le 4; $y++) {
    for ($x = 1; $x -le 4; $x++) {
        Set-Px $bmp (96+$x) (32+$y) $(if ($y -eq 1 -or $x -eq 1) { $gSh } else { $gBg })
    }
}
Set-Px $bmp (96+2) (32+3) $gTk
Set-Px $bmp (96+3) (32+2) $gNd
Set-Px $bmp (96+4) (32+2) $gNd

# (0,48) 20x7: Wide Amber CRT Status Screen ON (10x3.5 voxels -> 20x7 px EXACT!)
$scX = 0; $scY = 48
$aEdge = HexColor "#2e1a10"
$aBg0  = HexColor "#542a12"
$aBg1  = HexColor "#8f4a19"
$aBg2  = HexColor "#bf6d21"
$aGlint= HexColor "#e09a38"
$aHi   = HexColor "#ffd875"
$aWht  = HexColor "#fff5bd"
for ($y = 0; $y -lt 7; $y++) {
    for ($x = 0; $x -lt 20; $x++) {
        $c = $aBg1
        if ($x -eq 0 -or $x -eq 19 -or $y -eq 0 -or $y -eq 6) { $c = $aEdge }
        elseif ($y -eq 1) { $c = $aBg2 }
        elseif ((($x + $y) % 7) -eq 0) { $c = $aBg2 }
        Set-Px $bmp ($scX+$x) ($scY+$y) $c
    }
}
# Text readout lines
for ($x = 2; $x -le 11; $x++) { Set-Px $bmp ($scX+$x) ($scY+2) $aHi }
for ($x = 13; $x -le 17; $x++) { Set-Px $bmp ($scX+$x) ($scY+2) $aWht }
for ($x = 2; $x -le 14; $x++) { Set-Px $bmp ($scX+$x) ($scY+4) $aGlint }
for ($x = 16; $x -le 17; $x++) { Set-Px $bmp ($scX+$x) ($scY+4) $aHi }

# (24,48) 20x7: CRT Status Screen OFF
$oEdge = HexColor "#10141a"
$oBg0  = HexColor "#1a2029"
$oBg1  = HexColor "#222a36"
$oGl   = HexColor "#303b4a"
for ($y = 0; $y -lt 7; $y++) {
    for ($x = 0; $x -lt 20; $x++) {
        $c = if ($x -eq 0 -or $x -eq 19 -or $y -eq 0 -or $y -eq 6) { $oEdge } elseif ((($x+$y) % 7) -eq 0) { $oGl } else { $oBg1 }
        Set-Px $bmp (24+$x) (48+$y) $c
    }
}

# (0,64) 16x16: Cream Slop Paper TOP (printed text lines!)
$p0 = HexColor "#b8a27a"
$p1 = HexColor "#d4c096"
$p2 = HexColor "#ebdab4"
$p3 = HexColor "#fff3d1"
$pInk = HexColor "#91704c"
for ($y = 0; $y -lt 16; $y++) {
    for ($x = 0; $x -lt 16; $x++) {
        $c = if ($x -eq 0 -or $y -eq 0) { $p3 } elseif ($x -eq 15 -or $y -eq 15) { $p1 } else { $p2 }
        Set-Px $bmp $x (64+$y) $c
    }
}
# Neat two-column slop text stripes
for ($y = 2; $y -le 13; $y += 2) {
    for ($x = 2; $x -le 6; $x++) { Set-Px $bmp $x (64+$y) $pInk }
    for ($x = 9; $x -le 13; $x++) { if ($y -le 11 -or $x -le 11) { Set-Px $bmp $x (64+$y) $pInk } }
}

# (16,64) 24x8: Slop Paper SIDE (stacked sheet edges!)
for ($y = 0; $y -lt 8; $y++) {
    for ($x = 0; $x -lt 24; $x++) {
        $c = if ($y % 2 -eq 0) { $p1 } else { $p0 }
        if ($x -eq 0 -or $x -eq 23) { $c = $p0 }
        Set-Px $bmp (16+$x) (64+$y) $c
    }
}

# (48,64) 32x32: Hopper side panel with horizontal vent slots + rivets
Paint-JappaPlate $bmp 48 64 32 32 $script:PAL_IRON_FRAME -seed 211 -rivets $true
$hd0 = HexColor $script:PAL_IRON_DARK[0]
$hd2 = HexColor $script:PAL_IRON_FRAME[3]
for ($y = 3; $y -le 9; $y += 2) {
    for ($x = 4; $x -le 11; $x++) {
        Set-Px $bmp (48+$x) (64+$y) $hd0
        Set-Px $bmp (48+$x) (64+$y+1) $hd2
    }
}

# (80,64) 32x32: Dark hopper interior pit
Paint-JappaPlate $bmp 80 64 32 32 @("#111318","#1a1e26","#242a34","#2e3642","#394352") -seed 212 -softBevel $false

# (0,88) 32x32: Heavy armored chassis side wall with inset border seam
Paint-JappaPlate $bmp 0 88 32 32 $script:PAL_IRON_DARK -seed 215 -rivets $true -aoBottom $true
for ($y = 4; $y -lt 20; $y++) {
    for ($x = 4; $x -lt 20; $x++) {
        if ($x -eq 4 -or $x -eq 19 -or $y -eq 4 -or $y -eq 19) {
            Set-Px $bmp $x (88+$y) (HexColor $script:PAL_IRON_FRAME[2])
        }
    }
}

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

function Build-SlopMill([bool]$isOn) {
    $els = New-Object System.Collections.ArrayList
    $scrX = if ($isOn) { 0 } else { 24 }
    $scrLight = if ($isOn) { 12 } else { 0 }
    $papLight = if ($isOn) { 8 } else { 0 }

    # 1. Heavy base pedestal & 4 corner feet pillars
    [void]$els.Add((Make-Elem "base_plinth" @(1.0, 0.0, 2.0) @(15.0, 2.0, 14.5) (BoxFaces @(1,0,2) @(15,2,14.5) 0 0)))
    $feet = @(
        @{ t="fl"; f=@(0.5, 0.0, 1.5);  to=@(2.5, 2.5, 3.5) },
        @{ t="fr"; f=@(13.5, 0.0, 1.5); to=@(15.5, 2.5, 3.5) },
        @{ t="bl"; f=@(0.5, 0.0, 13.0); to=@(2.5, 2.5, 15.0) },
        @{ t="br"; f=@(13.5, 0.0, 13.0);to=@(15.5, 2.5, 15.0) }
    )
    foreach ($ft in $feet) {
        [void]$els.Add((Make-Elem "foot_$($ft.t)" $ft.f $ft.to (BoxFaces $ft.f $ft.to 32 0)))
    }
    # Front hazard caution stripe skirt (11x2 voxels = 22x4 px exact!)
    $hazF = BoxFaces @(2.5, 0.0, 1.5) @(13.5, 2.0, 2.0) 32 32
    $hazF.north = FaceObj (Make-UV 32 32 22 4)
    [void]$els.Add((Make-Elem "caution_bar" @(2.5, 0.0, 1.5) @(13.5, 2.0, 2.0) $hazF -inflate (-0.002)))

    # 2. Main lower machine chassis (recessed behind front bay cheeks)
    $bodyF = BoxFaces @(1.5, 2.0, 2.5) @(14.5, 9.0, 14.0) 0 0
    $bodyF.east = FaceObj (Make-UV 0 88 23 14)
    $bodyF.west = FaceObj (Make-UV 0 88 23 14)
    [void]$els.Add((Make-Elem "chassis_main" @(1.5, 2.0, 2.5) @(14.5, 9.0, 14.0) $bodyF))

    # Recessed side cooling vent plates (east & west)
    $vE = BoxFaces @(14.5, 2.5, 9.0) @(15.0, 6.0, 12.5) 64 32
    $vW = BoxFaces @(1.0, 2.5, 9.0)  @(1.5, 6.0, 12.5)  64 32
    [void]$els.Add((Make-Elem "vent_e" @(14.5, 2.5, 9.0) @(15.0, 6.0, 12.5) $vE))
    [void]$els.Add((Make-Elem "vent_w" @(1.0, 2.5, 9.0)  @(1.5, 6.0, 12.5)  $vW))

    # Vertical & horizontal side steel conduit pipe (east & west industrial detail!)
    [void]$els.Add((Make-Elem "pipe_e_v" @(14.5, 6.0, 9.5) @(15.5, 8.5, 10.5) (BoxFaces @(14.5,6,9.5) @(15.5,8.5,10.5) 64 0)))
    [void]$els.Add((Make-Elem "pipe_e_h" @(14.5, 7.5, 10.5) @(15.5, 8.5, 13.5) (BoxFaces @(14.5,7.5,10.5) @(15.5,8.5,13.5) 64 0)))
    [void]$els.Add((Make-Elem "pipe_w_v" @(0.5, 6.0, 9.5) @(1.5, 8.5, 10.5) (BoxFaces @(0.5,6,9.5) @(1.5,8.5,10.5) 64 0)))
    [void]$els.Add((Make-Elem "pipe_w_h" @(0.5, 7.5, 10.5) @(1.5, 8.5, 13.5) (BoxFaces @(0.5,7.5,10.5) @(1.5,8.5,13.5) 64 0)))

    # 3. Sculpted angled front side cheeks (22.5 deg sloped industrial silhouette!)
    [void]$els.Add((Make-Elem "cheek_l" @(1.0, 2.0, 1.5) @(2.5, 9.0, 3.0) (BoxFaces @(1,2,1.5) @(2.5,9,3) 32 0)))
    [void]$els.Add((Make-Elem "cheek_r" @(13.5, 2.0, 1.5) @(15.0, 9.0, 3.0) (BoxFaces @(13.5,2,1.5) @(15,9,3) 32 0)))
    # Sloped upper front braces leaning BACKWARD (+Z) at +22.5 deg around X (offset cleanly to avoid z-fighting!)
    [void]$els.Add((Make-Elem "slope_cheek_l" @(1.0, 8.5, 2.0) @(2.5, 13.5, 4.0) (BoxFaces @(1,8.5,2) @(2.5,13.5,4) 32 0) -rot ([ordered]@{ origin = @(1.75, 9.0, 2.5); axis = "x"; angle = 22.5 }) -inflate (-0.015)))
    [void]$els.Add((Make-Elem "slope_cheek_r" @(13.5, 8.5, 2.0) @(15.0, 13.5, 4.0) (BoxFaces @(13.5,8.5,2) @(15,13.5,4) 32 0) -rot ([ordered]@{ origin = @(14.25, 9.0, 2.5); axis = "x"; angle = 22.5 }) -inflate (-0.015)))

    # 4. Upper press housing & roller bearing mounts
    [void]$els.Add((Make-Elem "upper_tower" @(1.5, 9.0, 5.5) @(14.5, 13.5, 13.5) (BoxFaces @(1.5,9,5.5) @(14.5,13.5,13.5) 0 0)))
    [void]$els.Add((Make-Elem "roller_cheek_l" @(1.0, 9.0, 3.0) @(2.5, 13.5, 6.5) (BoxFaces @(1,9,3) @(2.5,13.5,6.5) 32 0) -inflate (-0.004)))
    [void]$els.Add((Make-Elem "roller_cheek_r" @(13.5, 9.0, 3.0) @(15.0, 13.5, 6.5) (BoxFaces @(13.5,9,3) @(15,13.5,6.5) 32 0) -inflate (-0.004)))
    # Top steel hood behind/above the roller
    [void]$els.Add((Make-Elem "roller_arch" @(2.0, 13.0, 4.5) @(14.0, 14.0, 7.0) (BoxFaces @(2,13,4.5) @(14,14,7) 64 0)))
    # Front-lower sill below the roller
    [void]$els.Add((Make-Elem "roller_sill" @(2.0, 9.5, 2.0) @(14.0, 10.5, 5.5) (BoxFaces @(2,9.5,2) @(14,10.5,5.5) 32 0)))

    # Brass axle bearing hubs + end nuts flanking the copper roller
    [void]$els.Add((Make-Elem "hub_l" @(0.5, 10.5, 3.5) @(1.0, 12.5, 5.5) (BoxFaces @(0.5,10.5,3.5) @(1,12.5,5.5) 96 0)))
    [void]$els.Add((Make-Elem "nut_l" @(0.0, 11.0, 4.0) @(0.5, 12.0, 5.0) (BoxFaces @(0,11,4) @(0.5,12,5) 96 0)))
    [void]$els.Add((Make-Elem "hub_r" @(15.0, 10.5, 3.5) @(15.5, 12.5, 5.5) (BoxFaces @(15,10.5,3.5) @(15.5,12.5,5.5) 96 0)))
    [void]$els.Add((Make-Elem "nut_r" @(15.5, 11.0, 4.0) @(16.0, 12.0, 5.0) (BoxFaces @(15.5,11,4) @(16,12,5) 96 0)))

    # Analog pressure gauge on East side (matching concept!)
    $gaugeF = BoxFaces @(14.5, 10.0, 7.0) @(15.0, 13.0, 10.0) 96 0
    $gaugeF.east = FaceObj (Make-UV 96 32 6 6)
    [void]$els.Add((Make-Elem "pressure_gauge" @(14.5, 10.0, 7.0) @(15.0, 13.0, 10.0) $gaugeF))

    # 5. Exposed Octagonal Copper Printing Roller (2 prisms rotated 0 and 45 deg on X!)
    $rFrom = @(2.5, 10.5, 3.0); $rTo = @(13.5, 13.0, 5.5)
    $rFaces = BoxFaces $rFrom $rTo 0 32
    [void]$els.Add((Make-Elem "copper_roller_a" $rFrom $rTo $rFaces -inflate (-0.008)))
    [void]$els.Add((Make-Elem "copper_roller_b" $rFrom $rTo $rFaces -rot ([ordered]@{ origin = @(8.0, 11.75, 4.25); axis = "x"; angle = 45 }) -inflate (-0.012)))

    # 6. Wide Amber CRT Status Screen + Angled Overhanging Visor Hood
    # Visor hood cleanly clears scr_frame_t and roller_sill (no coplanar z-fighting!)
    [void]$els.Add((Make-Elem "screen_visor" @(2.5, 8.75, 0.75) @(13.5, 9.75, 2.75) (BoxFaces @(2.5,8.75,0.75) @(13.5,9.75,2.75) 32 0) -rot ([ordered]@{ origin = @(8.0, 9.25, 2.5); axis = "x"; angle = -22.5 }) -inflate (-0.008)))
    # Frame bars framing the 10x3.5 screen cleanly (recessed behind visor lip)
    [void]$els.Add((Make-Elem "scr_frame_b" @(2.5, 4.5, 2.0) @(13.5, 5.0, 2.5) (BoxFaces @(2.5,4.5,2) @(13.5,5,2.5) 32 0)))
    [void]$els.Add((Make-Elem "scr_frame_t" @(2.5, 8.5, 2.0) @(13.5, 9.0, 2.5) (BoxFaces @(2.5,8.5,2) @(13.5,9,2.5) 32 0)))
    [void]$els.Add((Make-Elem "scr_frame_l" @(2.5, 5.0, 2.0) @(3.0, 8.5, 2.5) (BoxFaces @(2.5,5,2) @(3,8.5,2.5) 32 0)))
    [void]$els.Add((Make-Elem "scr_frame_r" @(13.0, 5.0, 2.0) @(13.5, 8.5, 2.5) (BoxFaces @(13,5,2) @(13.5,8.5,2.5) 32 0)))
    # Glowing amber CRT glass (10x3.5 voxels -> 20x7 px exact!)
    [void]$els.Add((Make-Elem "slop_screen" @(3.0, 5.0, 2.0) @(13.0, 8.5, 2.5) ([ordered]@{ north = FaceObj (Make-UV $scrX $scY 20 7) }) -light $scrLight))

    # 7. Cantilevered Brushed-Steel Output Tray + Angled Gusset Struts + Slop Paper Stack
    [void]$els.Add((Make-Elem "output_tray" @(2.5, 3.0, 0.0) @(13.5, 4.0, 2.5) (BoxFaces @(2.5,3,0) @(13.5,4,2.5) 64 0)))
    # Angled diagonal support gussets connecting tray underside to front chassis (top tilts forward -Z? -45 deg tilts top forward, bottom back!)
    [void]$els.Add((Make-Elem "tray_strut_l" @(3.0, 2.0, 1.0) @(4.0, 3.5, 2.0) (BoxFaces @(3,2,1) @(4,3.5,2) 32 0) -rot ([ordered]@{ origin = @(3.5, 3.0, 1.5); axis = "x"; angle = -45 }) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "tray_strut_r" @(12.0, 2.0, 1.0) @(13.0, 3.5, 2.0) (BoxFaces @(12,2,1) @(13,3.5,2) 32 0) -rot ([ordered]@{ origin = @(12.5, 3.0, 1.5); axis = "x"; angle = -45 }) -inflate (-0.008)))
    # Cream stack of printed slop paper (8x1.0x2.0 = 16x2 px side, 16x4? Wait: 8x2.0 -> 16x4 top; make depth 2.0 or 2.5 for crisp text!)
    $papF = [ordered]@{
        north = FaceObj (Make-UV 16 64 16 2)
        south = FaceObj (Make-UV 16 64 16 2)
        east  = FaceObj (Make-UV 16 64 4 2)
        west  = FaceObj (Make-UV 16 64 4 2)
        up    = FaceObj (Make-UV 0 64 16 4)
        down  = FaceObj (Make-UV 16 64 16 4)
    }
    [void]$els.Add((Make-Elem "slop_paper_stack" @(4.0, 4.0, 0.5) @(12.0, 5.0, 2.5) $papF -light $papLight))

    # 8. Tapered Flared Rear Paper Intake Hopper Chute (angled +22.5 deg back!)
    $hpOrig = @(8.0, 13.0, 10.5)
    $hpRot = [ordered]@{ origin = $hpOrig; axis = "x"; angle = 22.5 }
    # 4 walls forming hollow chute rising from y=12..16.5
    [void]$els.Add((Make-Elem "hop_f" @(3.5, 12.0, 8.5)  @(12.5, 16.5, 9.5)  (BoxFaces @(3.5,12,8.5)  @(12.5,16.5,9.5)  48 64) -rot $hpRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "hop_b" @(3.5, 12.0, 12.5) @(12.5, 16.5, 13.5) (BoxFaces @(3.5,12,12.5) @(12.5,16.5,13.5) 48 64) -rot $hpRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "hop_l" @(3.5, 12.0, 9.5)  @(4.5, 16.5, 12.5)  (BoxFaces @(3.5,12,9.5)  @(4.5,16.5,12.5)  48 64) -rot $hpRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "hop_r" @(11.5, 12.0, 9.5) @(12.5, 16.5, 12.5) (BoxFaces @(11.5,12,9.5) @(12.5,16.5,12.5) 48 64) -rot $hpRot -inflate (-0.008)))
    # Dark pit floor inside hopper
    [void]$els.Add((Make-Elem "hop_floor" @(4.5, 12.5, 9.5) @(11.5, 13.0, 12.5) (BoxFaces @(4.5,12.5,9.5) @(11.5,13,12.5) 80 64) -rot $hpRot -inflate (-0.01)))
    # Flared top steel rim collar on hopper
    [void]$els.Add((Make-Elem "hop_rim_f" @(3.0, 16.5, 8.0)  @(13.0, 17.5, 9.0)  (BoxFaces @(3,16.5,8)  @(13,17.5,9)  64 0) -rot $hpRot -inflate (-0.006)))
    [void]$els.Add((Make-Elem "hop_rim_b" @(3.0, 16.5, 13.0) @(13.0, 17.5, 14.0) (BoxFaces @(3,16.5,13) @(13,17.5,14) 64 0) -rot $hpRot -inflate (-0.006)))
    [void]$els.Add((Make-Elem "hop_rim_l" @(3.0, 16.5, 9.0)  @(4.0, 17.5, 13.0)  (BoxFaces @(3,16.5,9)  @(4,17.5,13)  64 0) -rot $hpRot -inflate (-0.006)))
    [void]$els.Add((Make-Elem "hop_rim_r" @(12.0, 16.5, 9.0) @(13.0, 17.5, 13.0) (BoxFaces @(12,16.5,9) @(13,17.5,13) 64 0) -rot $hpRot -inflate (-0.006)))

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/slop_mill_atlas"
            particle = "tomyen:block/slop_mill_atlas"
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

$mOff = Build-SlopMill $false
$mOn  = Build-SlopMill $true
Audit-Model $mOff "slop_mill_off"
Audit-Model $mOn  "slop_mill_on"

$mOff | ConvertTo-Json -Depth 12 | Set-Content -Path $outOff -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content -Path $outOn  -Encoding UTF8
Write-Host "Wrote $outOff and $outOn" -ForegroundColor Green
