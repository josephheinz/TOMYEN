# ==============================================================================
# Build script for TOMYEN block: power_armor_station
# 2 blocks tall (y: 0..32). Open central bay x:3..13, y:3..28.5, z:0..12.5
# for PowerArmorStationRenderer (BASE_HEIGHT = 3.0 / 16.0).
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# Authentic Mojang Jappa hue-shifted industrial palettes
$P_GUNMETAL  = @("#242830", "#353b47", "#48505e", "#5f697a", "#7c889c")
$P_STEEL_DK  = @("#1b1e24", "#272c36", "#353c47", "#47505e", "#5e697a")
$P_ARM_YEL   = @("#664310", "#99681b", "#cc9129", "#ebb746", "#fae084")
$P_COPPER    = @("#572c1c", "#80422b", "#ab5d3f", "#d17e58", "#eda47b")
$P_BRASS     = @("#593f16", "#876324", "#b58b36", "#d9b152", "#f2d479")
$P_AMBER     = @("#7a3c0c", "#bd6114", "#f09022", "#ffc94d", "#fff5b8")
$P_LAMP_W    = @("#5e5028", "#a8914a", "#e6cb6e", "#fff0a6", "#ffffe0")
$P_WOOD_RACK = @("#382315", "#523521", "#6e482e", "#8c5f3f", "#ab7a54")
$P_HAZ_BLK   = @("#14171c", "#1c2026", "#262b33", "#323842", "#3e4652")
$P_HAZ_YEL   = @("#7a5a12", "#b0841c", "#dea92c", "#f5cb4e", "#ffe680")
$P_CYAN_SCR  = @("#0c242b", "#143b45", "#1c5e69", "#36c7bd", "#a8fff7")

$bmp = New-Atlas 128 128

# ------------------------------------------------------------------------------
# 128x128 Atlas Layout (every voxel = 2x2 px)
#   (0,0)   32x32 Base Pad Top Plate (riveted steel border + diamond grating center!)
#   (34,0)  32x6  Base Pad Side (riveted steel upper band + diagonal hazard lower band)
#   (34,8)  20x48 Rear Center Spine Panel (dark vented armored backplate)
#   (56,8)  6x48  Upright Column Front/Back (segmented riveted steel plates + weathering)
#   (64,8)  8x48  Upright Column Side (segmented riveted steel plates + weathering)
#   (74,0)  24x24 General Riveted Gunmetal Plate
#   (100,0) 24x24 General Dark Steel Structure / Winch / Gussets
#   (0,34)  20x12 Tool Rack Panel (wood backing + wrench + screwdriver + pressure gauge)
#   (22,34) 10x8  Diagnostic Cyan Screen (waveform + status dots)
#   (0,48)  16x16 Cooling Vent Louvers (dark steel horizontal slats)
#   (18,48) 14x14 Yellow Industrial Arm Plate (weathered yellow paint + rivets)
#   (0,66)  16x16 Copper Pipe / Conduit
#   (18,66) 16x16 Brass Clamp / Winch Hook
#   (36,66) 10x10 Amber Warning Beacon Glow
#   (48,66) 10x10 Warm Work Lamp Lens Glow
#   (60,66) 16x16 Rust/Weathered Grime Steel Accent
# ------------------------------------------------------------------------------

# (0,0) 32x32 Base Pad Top Plate: riveted steel rim + sunken diamond mesh grating
Paint-JappaPlate $bmp 0 0 32 32 $P_GUNMETAL 11 -rivets $true -softBevel $true -diagSheen $true
# Subtle panel seam lines on outer steel border
$cG0 = HexColor $P_GUNMETAL[0]; $cG1 = HexColor $P_GUNMETAL[1]; $cG3 = HexColor $P_GUNMETAL[3]
for ($i = 0; $i -lt 32; $i++) {
    if ($i -lt 6 -or $i -gt 25) { Set-Px $bmp $i 15 $cG1; Set-Px $bmp $i 16 $cG3; Set-Px $bmp 15 $i $cG1; Set-Px $bmp 16 $i $cG3 }
}
# Center diamond steel grating (x: 6..25, y: 5..25 -> matches x:3..13, z:2.5..12.5!)
$cMeshBg = HexColor "#161a20"; $cMeshD = HexColor "#2c323d"; $cMeshM = HexColor "#545d6b"; $cMeshH = HexColor "#788394"
for ($j = 5; $j -le 25; $j++) {
    for ($i = 6; $i -le 25; $i++) {
        if ($i -eq 6 -or $i -eq 25 -or $j -eq 5 -or $j -eq 25) {
            Set-Px $bmp $i $j $(if ($j -eq 5 -or $i -eq 6) { $cG0 } else { $cG3 })
        } else {
            $diagA = (($i + $j) % 4) -eq 0
            $diagB = (($i - $j + 64) % 4) -eq 0
            if ($diagA -and $diagB) { Set-Px $bmp $i $j $cMeshH }
            elseif ($diagA -or $diagB) { Set-Px $bmp $i $j $cMeshM }
            elseif ((($i + $j) % 2) -eq 0) { Set-Px $bmp $i $j $cMeshD }
            else { Set-Px $bmp $i $j $cMeshBg }
        }
    }
}

# (34,0) 32x6 Base Pad Side: clean gunmetal band + lower diagonal yellow/black hazard stripe!
Paint-JappaPlate $bmp 34 0 32 4 $P_GUNMETAL 15 -softBevel $true -diagSheen $false
# Hazard stripes rows 4..5
$cHB = HexColor $P_HAZ_BLK[1]; $cHY1 = HexColor $P_HAZ_YEL[1]; $cHY2 = HexColor $P_HAZ_YEL[3]; $cHY0 = HexColor $P_HAZ_YEL[2]
for ($j = 4; $j -lt 6; $j++) {
    for ($i = 0; $i -lt 32; $i++) {
        $phase = ($i + $j) % 6
        if ($phase -lt 3) {
            Set-Px $bmp (34 + $i) $j $(if ($j -eq 4 -and $phase -eq 1) { $cHY2 } elseif ($phase -eq 0) { $cHY1 } else { $cHY0 })
        } else {
            Set-Px $bmp (34 + $i) $j $cHB
        }
    }
}

# (34,8) 20x48 Rear Center Spine Panel
Paint-JappaPlate $bmp 34 8 20 48 $P_STEEL_DK 21 -softBevel $true -diagSheen $false -panelSeam $true
for ($y = 12; $y -lt 52; $y += 8) {
    Paint-Vents $bmp 37 $y 14 5 $P_STEEL_DK $true
}

# (56,8) 6x48 Upright Column Front/Back — clean segmented armored plates
Paint-JappaPlate $bmp 56 8 6 48 $P_GUNMETAL 25 -softBevel $true -diagSheen $true
for ($y = 8; $y -lt 56; $y += 12) {
    for ($i = 0; $i -lt 6; $i++) {
        Set-Px $bmp (56 + $i) $y $cG3
        if (($y + 11) -lt 56) { Set-Px $bmp (56 + $i) ($y + 11) $cG1 }
    }
}
# Subtle warm rust weathering patches
$cRust = HexColor "#6e422c"
Set-Px $bmp 58 19 $cRust; Set-Px $bmp 59 19 $cRust; Set-Px $bmp 57 42 $cRust; Set-Px $bmp 58 43 $cRust

# (64,8) 8x48 Upright Column Side — clean segmented armored plates + subtle seam
Paint-JappaPlate $bmp 64 8 8 48 $P_GUNMETAL 27 -softBevel $true -diagSheen $true
for ($y = 8; $y -lt 56; $y += 12) {
    for ($i = 0; $i -lt 8; $i++) {
        Set-Px $bmp (64 + $i) $y $cG3
        if (($y + 11) -lt 56) { Set-Px $bmp (64 + $i) ($y + 11) $cG1 }
    }
}
Set-Px $bmp 66 28 $cRust; Set-Px $bmp 69 44 $cRust

# (74,0) 24x24 General Riveted Gunmetal Plate
Paint-JappaPlate $bmp 74 0 24 24 $P_GUNMETAL 31 -rivets $true -softBevel $true -diagSheen $true

# (100,0) 24x24 General Dark Steel Structure
Paint-JappaPlate $bmp 100 0 24 24 $P_STEEL_DK 33 -softBevel $true -diagSheen $true

# (0,34) 6x12 Compact Tool Rack Panel (wood backing + wrench + screwdriver + pressure gauge!)
Paint-JappaPlate $bmp 0 34 6 12 $P_WOOD_RACK 41 -softBevel $true -woodGrain $true -diagSheen $false
$cStlL = HexColor "#b5c0cf"; $cStlM = HexColor "#7e8a9c"; $cStlD = HexColor "#454e5c"
$cRedT = HexColor "#c93c36"; $cWhtG = HexColor "#e8edf2"
# Hanging steel wrench (left side x=1..2, y=36..43)
for ($y = 37; $y -le 43; $y++) { Set-Px $bmp 1 $y $cStlM }
Set-Px $bmp 1 36 $cStlL; Set-Px $bmp 2 36 $cStlL; Set-Px $bmp 2 43 $cStlD
# Tiny pressure gauge (top-right x=3..5, y=35..37)
Set-Px $bmp 3 35 $cStlD; Set-Px $bmp 4 35 $cStlD; Set-Px $bmp 5 35 $cStlD
Set-Px $bmp 3 36 $cStlD; Set-Px $bmp 4 36 $cWhtG; Set-Px $bmp 5 36 $cStlD
Set-Px $bmp 3 37 $cStlD; Set-Px $bmp 4 37 $cRedT; Set-Px $bmp 5 37 $cStlD
# Red-handled screwdriver (bottom-right x=4, y=39..43)
Set-Px $bmp 4 39 $cRedT; Set-Px $bmp 4 40 $cRedT
Set-Px $bmp 4 41 $cStlL; Set-Px $bmp 4 42 $cStlM; Set-Px $bmp 4 43 $cStlD

# (22,34) 5x5 Compact Diagnostic Cyan Screen (fits 2.5x2.5 voxel face completely!)
Paint-Screen $bmp 22 34 5 5 -bgDark "#0c2026" -bgMid "#143540" -sheen "#1f5463" -glowMid "#2cd1c7" -glowHi "#a6fff6" -scanlines $false
$cScH = HexColor "#a6fff6"; $cScM = HexColor "#2cd1c7"
Set-Px $bmp 23 36 $cScM; Set-Px $bmp 24 35 $cScH; Set-Px $bmp 25 36 $cScM; Set-Px $bmp 24 37 $cScM

# (78,26) 6x48 Tall Copper Conduit / Hydraulic Piston Strip (with brass flange rings!)
Paint-JappaPlate $bmp 78 26 6 48 $P_COPPER 62 -softBevel $false -diagSheen $false
$cCu0 = HexColor $P_COPPER[0]; $cCu4 = HexColor $P_COPPER[4]; $cBr2 = HexColor $P_BRASS[2]
for ($y = 26; $y -lt 74; $y++) {
    Set-Px $bmp 78 $y $cCu0
    Set-Px $bmp 79 $y $cCu4
    Set-Px $bmp 83 $y $cCu0
    if ((($y - 26) % 10) -eq 4) {
        for ($x = 78; $x -le 83; $x++) { Set-Px $bmp $x $y $cBr2 }
    }
}

# (78,78) 24x4 Horizontal Copper Truss Bar
Paint-JappaPlate $bmp 78 78 24 4 $P_COPPER 64 -softBevel $false -diagSheen $false
for ($x = 78; $x -lt 102; $x++) {
    Set-Px $bmp $x 78 $cCu4
    Set-Px $bmp $x 81 $cCu0
    if ((($x - 78) % 6) -eq 3) { Set-Px $bmp $x 79 $cBr2; Set-Px $bmp $x 80 $cBr2 }
}

# (0,48) 16x16 Cooling Vent Louvers
Paint-Vents $bmp 0 48 16 16 $P_STEEL_DK $true

# (18,48) 14x14 Yellow Industrial Arm Plate
Paint-JappaPlate $bmp 18 48 14 14 $P_ARM_YEL 51 -rivets $true -softBevel $true -diagSheen $true

# (0,66) 16x16 Copper Pipe / Conduit
Paint-JappaPlate $bmp 0 66 16 16 $P_COPPER 61 -softBevel $true -diagSheen $true

# (18,66) 16x16 Brass Clamp / Winch Hook
Paint-JappaPlate $bmp 18 66 16 16 $P_BRASS 63 -softBevel $true -diagSheen $true

# (36,66) 10x10 Amber Warning Beacon Glow
Paint-GlowCore $bmp 36 66 10 10 $P_AMBER

# (48,66) 10x10 Warm Work Lamp Lens Glow
Paint-GlowCore $bmp 48 66 10 10 $P_LAMP_W

# (60,66) 16x16 Weathered Grime Steel
Paint-JappaPlate $bmp 60 66 16 16 $P_GUNMETAL 77 -verdigris $false -softBevel $true -diagSheen $true

$atlasPath = Join-Path $TexOutDir "power_armor_station_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

function BoxFaces([double[]]$f, [double[]]$t, [int]$ax, [int]$ay, [string]$tex = "#0") {
    $dx = [int][Math]::Round(($t[0] - $f[0]) * 2.0)
    $dy = [int][Math]::Round(($t[1] - $f[1]) * 2.0)
    $dz = [int][Math]::Round(($t[2] - $f[2]) * 2.0)
    return [ordered]@{
        north = FaceObj (Make-UV $ax $ay $dx $dy) 0 $tex
        south = FaceObj (Make-UV $ax $ay $dx $dy) 0 $tex
        east  = FaceObj (Make-UV $ax $ay $dz $dy) 0 $tex
        west  = FaceObj (Make-UV $ax $ay $dz $dy) 0 $tex
        up    = FaceObj (Make-UV $ax $ay $dx $dz) 0 $tex
        down  = FaceObj (Make-UV $ax $ay $dx $dz) 0 $tex
    }
}

$els = New-Object System.Collections.ArrayList

# === 1. HEAVY BASE PAD (EXACTLY y: 0..3.0 so PowerArmor suit stands flush!) ===
[void]$els.Add((Make-Elem "base_pad" @(0.0, 0.0, 0.0) @(16.0, 3.0, 16.0) ([ordered]@{
    north = FaceObj (Make-UV 34 0 32 6)
    south = FaceObj (Make-UV 34 0 32 6)
    east  = FaceObj (Make-UV 34 0 32 6)
    west  = FaceObj (Make-UV 34 0 32 6)
    up    = FaceObj (Make-UV 0 0 32 32)
    down  = FaceObj (Make-UV 74 0 24 24) # wait override below!
})))
# Fix down face to exact 32x32!
$els[$els.Count - 1].faces.down = FaceObj (Make-UV 0 0 32 32)

# === 2. REAR UPRIGHT GANTRY PILLARS (x: 0..3 & 13..16, y: 3..27, z: 12.5..16) ===
foreach ($side in @(@{n="w"; x0=0.0; x1=3.0}, @{n="e"; x0=13.0; x1=16.0})) {
    $sn = $side.n; $x0 = $side.x0; $x1 = $side.x1
    [void]$els.Add((Make-Elem "pillar_$sn" @($x0, 3.0, 12.5) @($x1, 27.0, 16.0) ([ordered]@{
        north = FaceObj (Make-UV 56 8 6 48)
        south = FaceObj (Make-UV 56 8 6 48)
        east  = FaceObj (Make-UV 64 8 7 48)
        west  = FaceObj (Make-UV 64 8 7 48)
        up    = FaceObj (Make-UV 74 0 6 7)
        down  = FaceObj (Make-UV 74 0 6 7)
    })))
    # Heavy bolted base collar at foot of pillar (y: 3..4.5)
    [void]$els.Add((Make-Elem "pillar_foot_$sn" @($x0, 3.0, 12.0) @($x1, 4.5, 16.0) (BoxFaces @($x0, 3.0, 12.0) @($x1, 4.5, 16.0) 74 0) -inflate (-0.004)))
    # Angled 45° rear-foot structural gusset brace (tucked safely near z:11..13, outer edge)
    $gx0 = if ($sn -eq "w") { 0.5 } else { 13.5 }
    [void]$els.Add((Make-Elem "gusset_base_$sn" @($gx0, 3.0, 11.0) @(($gx0+2.0), 8.0, 12.5) (BoxFaces @($gx0, 3.0, 11.0) @(($gx0+2.0), 8.0, 12.5) 100 0) -rot ([ordered]@{ origin=@(($gx0+1.0), 3.0, 12.5); axis="x"; angle=22.5 }) -inflate (-0.008)))
    # Upper cooling vent housing (outer side)
    $vx0 = if ($sn -eq "w") { -0.5 } else { 16.0 }
    [void]$els.Add((Make-Elem "vent_hi_$sn" @($vx0, 18.0, 13.0) @(($vx0+0.5), 22.0, 15.5) ([ordered]@{
        north = FaceObj (Make-UV 100 0 1 8)
        south = FaceObj (Make-UV 100 0 1 8)
        east  = FaceObj (Make-UV 0 48 5 8)
        west  = FaceObj (Make-UV 0 48 5 8)
        up    = FaceObj (Make-UV 100 0 1 5)
        down  = FaceObj (Make-UV 100 0 1 5)
    })))
    # Vertical copper power conduit pipe along outer rear edge + brass brackets (uses tall 6x48 strip at 78,26!)
    $px0 = if ($sn -eq "w") { -0.5 } else { 16.0 }
    [void]$els.Add((Make-Elem "pipe_$sn" @($px0, 4.0, 15.0) @(($px0+0.5), 25.0, 15.5) (BoxFaces @($px0, 4.0, 15.0) @(($px0+0.5), 25.0, 15.5) 78 26)))
    foreach ($by in @(7.0, 14.0, 21.0)) {
        [void]$els.Add((Make-Elem "pipe_clamp_${sn}_$by" @($px0, $by, 14.5) @(($px0+0.5), ($by+1.0), 16.0) (BoxFaces @($px0, $by, 14.5) @(($px0+0.5), ($by+1.0), 16.0) 18 66) -inflate (-0.004)))
    }
}

# East side: Tool Rack Panel + Glowing Cyan Diagnostic Screen!
[void]$els.Add((Make-Elem "tool_rack_e" @(16.0, 5.0, 13.0) @(16.5, 11.0, 16.0) ([ordered]@{
    north = FaceObj (Make-UV 100 0 1 12)
    south = FaceObj (Make-UV 100 0 1 12)
    east  = FaceObj (Make-UV 0 34 6 12)
    west  = FaceObj (Make-UV 100 0 6 12)
    up    = FaceObj (Make-UV 100 0 1 6)
    down  = FaceObj (Make-UV 100 0 1 6)
})))
# Diagnostic terminal box + cyan screen on East pillar mid-height (z: 13.0..15.5, y: 12.5..15.0)
[void]$els.Add((Make-Elem "diag_screen_e" @(16.0, 12.5, 13.0) @(16.5, 15.0, 15.5) ([ordered]@{
    north = FaceObj (Make-UV 100 0 1 5)
    south = FaceObj (Make-UV 100 0 1 5)
    east  = FaceObj (Make-UV 22 34 5 5)
    west  = FaceObj (Make-UV 100 0 5 5)
    up    = FaceObj (Make-UV 100 0 1 5)
    down  = FaceObj (Make-UV 100 0 1 5)
}) -light 12))

# West side: Lower hydraulic canister tank & vent for asymmetrical visual interest
[void]$els.Add((Make-Elem "vent_lo_w" @(-0.5, 6.0, 13.0) @(0.0, 10.0, 15.5) ([ordered]@{
    north = FaceObj (Make-UV 100 0 1 8)
    south = FaceObj (Make-UV 100 0 1 8)
    east  = FaceObj (Make-UV 100 0 5 8)
    west  = FaceObj (Make-UV 0 48 5 8)
    up    = FaceObj (Make-UV 100 0 1 5)
    down  = FaceObj (Make-UV 100 0 1 5)
})))
[void]$els.Add((Make-Elem "copper_tank_w" @(-0.5, 11.5, 13.0) @(0.0, 16.0, 14.5) (BoxFaces @(-0.5, 11.5, 13.0) @(0.0, 16.0, 14.5) 0 66)))

# === 3. REAR CENTER HYDRAULIC SPINE (flush against back z:14.5..16.0) ===
[void]$els.Add((Make-Elem "rear_spine" @(3.0, 3.0, 15.0) @(13.0, 27.0, 16.0) ([ordered]@{
    north = FaceObj (Make-UV 34 8 20 48)
    south = FaceObj (Make-UV 34 8 20 48)
    east  = FaceObj (Make-UV 100 0 2 48) # wait override
    west  = FaceObj (Make-UV 100 0 2 48)
    up    = FaceObj (Make-UV 100 0 20 2)
    down  = FaceObj (Make-UV 100 0 20 2)
})))
$els[$els.Count - 1].faces.east = FaceObj (Make-UV 64 8 2 48)
$els[$els.Count - 1].faces.west = FaceObj (Make-UV 64 8 2 48)
# Slim lower cross-bumper brace at rear floor
[void]$els.Add((Make-Elem "rear_bumper" @(3.0, 3.0, 13.5) @(13.0, 5.0, 15.0) (BoxFaces @(3.0, 3.0, 13.5) @(13.0, 5.0, 15.0) 74 0)))
# Twin vertical copper hydraulic pistons on rear backplate (uses tall 6x48 strip at 78,26!)
[void]$els.Add((Make-Elem "rear_piston_w" @(5.0, 5.0, 14.5) @(6.0, 26.0, 15.0) (BoxFaces @(5.0, 5.0, 14.5) @(6.0, 26.0, 15.0) 78 26)))
[void]$els.Add((Make-Elem "rear_piston_e" @(10.0, 5.0, 14.5) @(11.0, 26.0, 15.0) (BoxFaces @(10.0, 5.0, 14.5) @(11.0, 26.0, 15.0) 78 26)))

# === 4. ANGLED OVERHEAD GANTRY ARCH, TRUSS, BEACONS, LAMPS & WINCH (y: 25.5..32.0) ===
# Chamfered shoulder blocks on top of both uprights
foreach ($side in @(@{n="w"; x0=0.0; ang=22.5; ox=1.5}, @{n="e"; x0=13.0; ang=-22.5; ox=14.5})) {
    $sn = $side.n; $x0 = $side.x0
    [void]$els.Add((Make-Elem "shoulder_$sn" @($x0, 27.0, 12.0) @(($x0+3.0), 30.5, 16.0) (BoxFaces @($x0, 27.0, 12.0) @(($x0+3.0), 30.5, 16.0) 74 0)))
    # Angled upper corner arch brace curving inward into top truss
    $bx0 = if ($sn -eq "w") { 2.5 } else { 11.5 }
    [void]$els.Add((Make-Elem "arch_gusset_$sn" @($bx0, 25.0, 12.5) @(($bx0+2.0), 29.0, 15.0) (BoxFaces @($bx0, 25.0, 12.5) @(($bx0+2.0), 29.0, 15.0) 100 0) -rot ([ordered]@{ origin=@(($bx0+1.0), 27.0, 13.75); axis="z"; angle=$(if ($sn -eq "w") { -45 } else { 45 }) }) -inflate (-0.008)))
    # Outward-tilted Amber Warning Beacon (glowing!)
    $lx0 = if ($sn -eq "w") { 0.5 } else { 14.0 }
    [void]$els.Add((Make-Elem "beacon_base_$sn" @($lx0, 30.0, 13.0) @(($lx0+1.5), 30.5, 14.5) (BoxFaces @($lx0, 30.0, 13.0) @(($lx0+1.5), 30.5, 14.5) 100 0) -rot ([ordered]@{ origin=@(($lx0+0.75), 30.5, 13.75); axis="z"; angle=$side.ang }) -inflate (-0.006)))
    [void]$els.Add((Make-Elem "beacon_glow_$sn" @($lx0, 30.5, 13.0) @(($lx0+1.5), 32.0, 14.5) (BoxFaces @($lx0, 30.5, 13.0) @(($lx0+1.5), 32.0, 14.5) 36 66) -rot ([ordered]@{ origin=@(($lx0+0.75), 30.5, 13.75); axis="z"; angle=$side.ang }) -light 15 -inflate (-0.008)))
}

# Main overhead horizontal gantry beam (y: 29.0..31.5, z: 12.0..15.5)
[void]$els.Add((Make-Elem "top_beam_main" @(3.0, 29.5, 12.5) @(13.0, 31.5, 15.5) (BoxFaces @(3.0, 29.5, 12.5) @(13.0, 31.5, 15.5) 74 0)))
# Brass clamp collars wrapping top beam
foreach ($cx in @(4.5, 10.5)) {
    [void]$els.Add((Make-Elem "beam_clamp_$cx" @($cx, 29.0, 12.0) @(($cx+1.0), 32.0, 16.0) (BoxFaces @($cx, 29.0, 12.0) @(($cx+1.0), 32.0, 16.0) 18 66) -inflate (-0.004)))
}
# Twin forward copper gantry rails across overhead truss (uses horizontal 24x4 strip at 78,78!)
[void]$els.Add((Make-Elem "truss_pipe_hi" @(3.0, 30.5, 11.5) @(13.0, 31.0, 12.0) (BoxFaces @(3.0, 30.5, 11.5) @(13.0, 31.0, 12.0) 78 78)))
[void]$els.Add((Make-Elem "truss_pipe_lo" @(3.0, 28.5, 12.0) @(13.0, 29.0, 12.5) (BoxFaces @(3.0, 28.5, 12.0) @(13.0, 29.0, 12.5) 78 78)))

# Overhead Angled Work Lamps (flanking winch, aiming down into bay!)
foreach ($lamp in @(@{n="w"; x0=3.5; ang=22.5}, @{n="e"; x0=11.0; ang=-22.5})) {
    $ln = $lamp.n; $lx = $lamp.x0
    [void]$els.Add((Make-Elem "work_lamp_body_$ln" @($lx, 27.5, 12.5) @(($lx+1.5), 29.0, 14.0) (BoxFaces @($lx, 27.5, 12.5) @(($lx+1.5), 29.0, 14.0) 100 0) -rot ([ordered]@{ origin=@(($lx+0.75), 28.5, 13.25); axis="z"; angle=$lamp.ang }) -inflate (-0.006)))
    [void]$els.Add((Make-Elem "work_lamp_lens_$ln" @($lx, 27.0, 12.5) @(($lx+1.5), 27.5, 14.0) (BoxFaces @($lx, 27.0, 12.5) @(($lx+1.5), 27.5, 14.0) 48 66) -rot ([ordered]@{ origin=@(($lx+0.75), 28.5, 13.25); axis="z"; angle=$lamp.ang }) -light 14 -inflate (-0.01)))
}

# Central Hoist Winch Drum + Hanging Brass Hook (recessed back at z:12.5..14.5 so suit clears!)
[void]$els.Add((Make-Elem "winch_drum" @(6.5, 27.5, 12.5) @(9.5, 29.5, 14.5) (BoxFaces @(6.5, 27.5, 12.5) @(9.5, 29.5, 14.5) 100 0)))
[void]$els.Add((Make-Elem "winch_cable" @(7.5, 26.0, 13.0) @(8.5, 27.5, 14.0) (BoxFaces @(7.5, 26.0, 13.0) @(8.5, 27.5, 14.0) 74 0)))
[void]$els.Add((Make-Elem "winch_hook" @(7.5, 24.5, 13.0) @(8.5, 26.0, 14.0) (BoxFaces @(7.5, 24.5, 13.0) @(8.5, 26.0, 14.0) 18 66)))

# === 5. ARTICULATED YELLOW INDUSTRIAL GANTRY CLAMP ARMS (FAR SIDES ONLY!) ===
# Central bay x: 3.0..13.0 stays 100% OPEN for Power Armor suit!
foreach ($arm in @(@{n="w"; xS=0.5; xA=1.0; xJaw=2.0; angY=-22.5}, @{n="e"; xS=14.0; xA=14.0; xJaw=13.0; angY=22.5})) {
    $an = $arm.n; $xs = $arm.xS; $xa = $arm.xA; $xj = $arm.xJaw
    # Upper Shoulder Pivot Housing (y: 13.5..16.5, z: 11.5..13.0)
    [void]$els.Add((Make-Elem "arm_socket_$an" @($xs, 13.5, 11.0) @(($xs+1.5), 16.5, 12.5) (BoxFaces @($xs, 13.5, 11.0) @(($xs+1.5), 16.5, 12.5) 74 0)))
    # Twin parallel yellow industrial boom struts reaching forward (z: 6.0..11.5)
    [void]$els.Add((Make-Elem "arm_boom_hi_$an" @($xa, 15.5, 6.5) @(($xa+1.0), 16.5, 11.5) (BoxFaces @($xa, 15.5, 6.5) @(($xa+1.0), 16.5, 11.5) 18 48)))
    [void]$els.Add((Make-Elem "arm_boom_lo_$an" @($xa, 13.5, 6.5) @(($xa+1.0), 14.5, 11.5) (BoxFaces @($xa, 13.5, 6.5) @(($xa+1.0), 14.5, 11.5) 18 48)))
    # Mid wrist collar connecting upper & lower struts
    [void]$els.Add((Make-Elem "arm_wrist_$an" @($xa, 13.5, 5.5) @(($xa+1.0), 16.5, 6.5) (BoxFaces @($xa, 13.5, 5.5) @(($xa+1.0), 16.5, 6.5) 100 0)))
    # Twin pincer clamp jaws (pointing slightly inward toward bay edge x=2.5 / 13.5)
    [void]$els.Add((Make-Elem "arm_jaw_hi_$an" @($xa, 15.5, 4.0) @(($xa+1.0), 16.5, 5.5) (BoxFaces @($xa, 15.5, 4.0) @(($xa+1.0), 16.5, 5.5) 18 48) -rot ([ordered]@{ origin=@(($xa+0.5), 16.0, 5.5); axis="y"; angle=$arm.angY }) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "arm_jaw_lo_$an" @($xa, 13.5, 4.0) @(($xa+1.0), 14.5, 5.5) (BoxFaces @($xa, 13.5, 4.0) @(($xa+1.0), 14.5, 5.5) 18 48) -rot ([ordered]@{ origin=@(($xa+0.5), 14.0, 5.5); axis="y"; angle=$arm.angY }) -inflate (-0.008)))
    # Lower side stabilizer hydraulic strut (y: 7.5..9.5, z: 9.5..12.5 — matches original lower mount!)
    [void]$els.Add((Make-Elem "arm_stab_$an" @($xa, 7.5, 10.0) @(($xa+1.0), 9.0, 12.5) (BoxFaces @($xa, 7.5, 10.0) @(($xa+1.0), 9.0, 12.5) 100 0)))
    [void]$els.Add((Make-Elem "arm_stab_tip_$an" @($xa, 7.5, 9.0) @(($xa+1.0), 9.0, 10.0) (BoxFaces @($xa, 7.5, 9.0) @(($xa+1.0), 9.0, 10.0) 18 48)))
}

$model = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{
        "0" = "tomyen:block/power_armor_station_atlas"
        particle = "tomyen:block/power_armor_station_atlas"
    }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, -3, 0); scale = @(0.36, 0.36, 0.36) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.2, 0.2, 0.2) }
        fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, -2, 0); scale = @(0.3, 0.3, 0.3) }
        thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.25, 0.25, 0.25) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.25, 0.25, 0.25) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.25, 0.25, 0.25) }
    }
}

Audit-Model $model "power_armor_station"

$outJson = Join-Path $ModOutDir "power_armor_station.json"
$jsonText = $model | ConvertTo-Json -Depth 12
[System.IO.File]::WriteAllText($outJson, $jsonText, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Saved model: $outJson" -ForegroundColor Green
