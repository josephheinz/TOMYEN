# ==============================================================================
# Build script for TOMYEN block: tackle_bench
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# Authentic Mojang Jappa hue-shifted rustic angler palettes
$P_SPRUCE    = @("#452d1a", "#664327", "#875c38", "#ab784c", "#cf9a67")
$P_DARK_OAK  = @("#24170e", "#382416", "#4f3420", "#69472e", "#875e3f")
$P_PEGBOARD  = @("#382616", "#543a23", "#735133", "#946b46", "#b88c61")
$P_BRASS     = @("#5c3f14", "#8a6121", "#bd8b33", "#e3b652", "#fae08c")
$P_IRON      = @("#22262e", "#323842", "#454d5c", "#5e687a", "#7e8a9e")
$P_STEEL     = @("#4a525e", "#697382", "#8e99a8", "#b5bfd0", "#dce4f0")
$P_RED_BOX   = @("#521417", "#7d2024", "#ad3032", "#d64d47", "#f28172")
$P_LINE      = @("#948c78", "#b5ad98", "#d4ccb6", "#ebe5d1", "#fffbe8")
$P_LURE_CYN  = @("#125763", "#1d8c96", "#33c7c7", "#7df5ed", "#d6ffff")
$P_LURE_GLD  = @("#664310", "#9e6b1b", "#d99d29", "#ffd154", "#fff5b3")

$bmp = New-Atlas 128 128

# Plank painter helper
function Paint-Planks($b, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 10, [bool]$horiz = $true, [int]$plankW = 6) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $pIdx = if ($horiz) { [int]($j / $plankW) } else { [int]($i / $plankW) }
            $seam = if ($horiz) { ($j % $plankW) -eq ($plankW - 1) } else { ($i % $plankW) -eq ($plankW - 1) }
            $g = if ($horiz) { SmoothHash ([int]($i / 3)) ($j + $pIdx * 5) ($seed + $pIdx) } else { SmoothHash ($i + $pIdx * 5) ([int]($j / 3)) ($seed + $pIdx) }
            $val = 2.0 + ($g - 0.5) * 1.45 + (($pIdx % 3) - 1) * 0.25
            if ($seam) { $val -= 1.2 }
            elseif ($horiz -and ($j % $plankW) -eq 0) { $val += 0.35 }
            elseif (-not $horiz -and ($i % $plankW) -eq 0) { $val += 0.35 }
            if ($j -eq 0 -or $i -eq 0) { $val += 0.3 }
            if ($j -eq ($rh - 1) -or $i -eq ($rw - 1)) { $val -= 0.4 }
            Set-Px $b ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

# ------------------------------------------------------------------------------
# 128x128 Atlas Layout (every voxel = 2x2 px)
#   (0,0)   32x32 Spruce Tabletop Planks (top & bottom)
#   (34,0)  32x5  Tabletop Rim Edge (warm spruce end-grain)
#   (34,8)  26x26 Lower Storage Shelf Planks
#   (62,0)  26x26 Dark Oak Timber Grain (legs, rails, gussets, backsplash frame)
#   (90,0)  26x14 Pegboard Dotted Panel (warm tan wood w/ dark drilled peg holes)
#   (90,16) 18x8  Front Pull Drawer Face (framed wood panel w/ subtle bevel)
#   (0,34)  16x16 Brass Corner Brackets / Pulls / Jaws / Hooks
#   (18,34) 16x16 Cast-Iron Vise Body (dark gunmetal forged iron)
#   (36,34) 16x16 Bright Steel Pliers / Handle / Screw
#   (54,34) 16x16 Red Tackle Box Body (enameled red w/ gold trim band option)
#   (72,34) 14x8  Tackle Box Front Face (red body + gold stripe band across top!)
#   (88,34) 12x12 Wound Fishing Line Spool Cream Thread
#   (102,34) 14x10 Lure Tray Interior (3 compartments w/ subtle dividers)
#   (0,52)  8x8   Red Bobber / Lure Red
#   (10,52) 8x8   White Bobber Bottom
#   (20,52) 8x8   Cyan Lure Glow
#   (30,52) 8x8   Gold Lure Sheen
#   (40,52) 16x16 Warm Spruce Tray Frame Wood
# ------------------------------------------------------------------------------

# (0,0) 32x32 Spruce Tabletop Planks
Paint-Planks $bmp 0 0 32 32 $P_SPRUCE 11 $true 5
# Subtle workbench wear mark center-front
$cSp1 = HexColor $P_SPRUCE[1]; $cSp3 = HexColor $P_SPRUCE[3]
Set-Px $bmp 12 8 $cSp1; Set-Px $bmp 13 8 $cSp1; Set-Px $bmp 15 11 $cSp1; Set-Px $bmp 20 9 $cSp3

# (34,0) 32x5 Tabletop Rim Edge
Paint-Planks $bmp 34 0 32 5 $P_SPRUCE 13 $true 5

# (34,8) 26x26 Lower Storage Shelf Planks
Paint-Planks $bmp 34 8 26 26 $P_SPRUCE 17 $true 5

# (62,0) 26x28 Dark Oak Timber Grain (28px tall covers full 13.5-voxel = 27px leg height!)
Paint-Planks $bmp 62 0 26 28 $P_DARK_OAK 21 $false 6

# (90,0) 26x14 Pegboard Dotted Panel
Paint-JappaPlate $bmp 90 0 26 14 $P_PEGBOARD 25 -softBevel $true -diagSheen $false
$cHole = HexColor "#21140b"; $cRimH = HexColor $P_PEGBOARD[3]
for ($j = 2; $j -lt 13; $j += 2) {
    for ($i = 2; $i -lt 25; $i += 2) {
        Set-Px $bmp (90 + $i) $j $cHole
    }
}

# (90,16) 18x8 Front Pull Drawer Face
Paint-JappaPlate $bmp 90 16 18 8 $P_SPRUCE 31 -softBevel $true -woodGrain $true -diagSheen $false
$cDo0 = HexColor $P_DARK_OAK[0]
for ($i = 90; $i -lt 108; $i++) { Set-Px $bmp $i 16 $cDo0; Set-Px $bmp $i 23 $cDo0 }
Set-Px $bmp 90 17 $cDo0; Set-Px $bmp 107 17 $cDo0; Set-Px $bmp 90 22 $cDo0; Set-Px $bmp 107 22 $cDo0

# (0,34) 16x16 Brass Fittings
Paint-JappaPlate $bmp 0 34 16 16 $P_BRASS 41 -softBevel $true -diagSheen $true

# (18,34) 16x16 Cast-Iron Vise Body
Paint-JappaPlate $bmp 18 34 16 16 $P_IRON 43 -softBevel $true -diagSheen $true

# (36,34) 16x16 Bright Steel
Paint-JappaPlate $bmp 36 34 16 16 $P_STEEL 45 -softBevel $true -diagSheen $true

# (54,34) 16x16 Red Tackle Box Body
Paint-JappaPlate $bmp 54 34 16 16 $P_RED_BOX 47 -softBevel $true -diagSheen $true

# (72,34) 14x8 Tackle Box Front/Side with crisp brass lid seam band!
Paint-JappaPlate $bmp 72 34 14 8 $P_RED_BOX 49 -softBevel $true -diagSheen $false
$cB2 = HexColor $P_BRASS[2]; $cB3 = HexColor $P_BRASS[3]; $cB0 = HexColor $P_BRASS[0]
for ($i = 72; $i -lt 86; $i++) { Set-Px $bmp $i 36 $cB3; Set-Px $bmp $i 37 $cB0 }
# Tiny bottom reinforced seam
for ($i = 73; $i -lt 85; $i++) { Set-Px $bmp $i 41 (HexColor $P_RED_BOX[0]) }

# (88,34) 12x12 Wound Fishing Line Spool Cream Thread (horizontal wound striations!)
$colsLn = @($P_LINE | ForEach-Object { HexColor $_ })
for ($j = 0; $j -lt 12; $j++) {
    for ($i = 0; $i -lt 12; $i++) {
        $v = 2.0 + ($j % 2) * 0.9 - 0.3 + (0.5 - [Math]::Abs($i - 5.5) / 6.0) * 1.1
        Set-Px $bmp (88 + $i) (34 + $j) $colsLn[[int][Math]::Round((ClampVal $v 0 4))]
    }
}

# (102,34) 14x10 Lure Tray Interior (wood dividers)
Paint-JappaPlate $bmp 102 34 14 10 $P_PEGBOARD 51 -softBevel $true -diagSheen $false
$cTd = HexColor "#2e1c0e"
for ($j = 35; $j -lt 43; $j++) { Set-Px $bmp 106 $j $cTd; Set-Px $bmp 111 $j $cTd }
for ($i = 103; $i -lt 115; $i++) { Set-Px $bmp $i 34 $cTd; Set-Px $bmp $i 43 $cTd }

# (0,52) 8x8 Red Bobber/Lure
Paint-JappaPlate $bmp 0 52 8 8 $P_RED_BOX 55 -softBevel $true -diagSheen $true

# (10,52) 8x8 White Bobber Bottom
Paint-JappaPlate $bmp 10 52 8 8 $P_LINE 56 -softBevel $true -diagSheen $true

# (20,52) 8x8 Cyan Lure
Paint-GlowCore $bmp 20 52 8 8 $P_LURE_CYN

# (30,52) 8x8 Gold Lure
Paint-GlowCore $bmp 30 52 8 8 $P_LURE_GLD

# (40,52) 16x16 Warm Spruce Tray Frame Wood
Paint-JappaPlate $bmp 40 52 16 16 $P_SPRUCE 58 -softBevel $true -woodGrain $true -diagSheen $false

$atlasPath = Join-Path $TexOutDir "tackle_bench_atlas.png"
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

# === 1. SPRUCE PLANK TABLETOP & BRASS CORNER FITTINGS (y: 13.5..16.0) ===
[void]$els.Add((Make-Elem "tabletop" @(0.0, 13.5, 0.0) @(16.0, 16.0, 16.0) ([ordered]@{
    north = FaceObj (Make-UV 34 0 32 5)
    south = FaceObj (Make-UV 34 0 32 5)
    east  = FaceObj (Make-UV 34 0 32 5)
    west  = FaceObj (Make-UV 34 0 32 5)
    up    = FaceObj (Make-UV 0 0 32 32)
    down  = FaceObj (Make-UV 0 0 32 32)
})))
# 4 Embossed Brass Corner Brackets wrapping tabletop edges!
foreach ($c in @(@{n="nw"; x=0.0; z=0.0; bx=-0.5; bz=-0.5}, @{n="ne"; x=14.5; z=0.0; bx=14.5; bz=-0.5}, @{n="sw"; x=0.0; z=14.5; bx=-0.5; bz=14.5}, @{n="se"; x=14.5; z=14.5; bx=14.5; bz=14.5})) {
    $cn = $c.n; $cx = $c.x; $cz = $c.z
    # Wrap cleanly flush +0.02 via subtle cap blocks so zero floating!
    $ox = if ($cx -lt 8) { -0.5 } else { 16.0 }
    $oz = if ($cz -lt 8) { -0.5 } else { 16.0 }
    [void]$els.Add((Make-Elem "corner_br_x_$cn" @($cx, 14.5, $oz) @(($cx+1.5), 16.0, ($oz+0.5)) (BoxFaces @($cx, 14.5, $oz) @(($cx+1.5), 16.0, ($oz+0.5)) 0 34)))
    [void]$els.Add((Make-Elem "corner_br_z_$cn" @($ox, 14.5, $cz) @(($ox+0.5), 16.0, ($cz+1.5)) (BoxFaces @($ox, 14.5, $cz) @(($ox+0.5), 16.0, ($cz+1.5)) 0 34)))
    # Top corner plate flush slightly proud
    $tx = if ($cx -lt 8) { 0.0 } else { 14.5 }
    $tz = if ($cz -lt 8) { 0.0 } else { 14.5 }
    [void]$els.Add((Make-Elem "corner_br_t_$cn" @($tx, 15.5, $tz) @(($tx+1.5), 16.0, ($tz+1.5)) (BoxFaces @($tx, 15.5, $tz) @(($tx+1.5), 16.0, ($tz+1.5)) 0 34) -inflate 0.015))
}

# === 2. DARK OAK LEGS, APRON FRAME, GUSSETS & FRONT PULL DRAWER ===
foreach ($lg in @(@{n="nw"; x=1.0; z=1.0}, @{n="ne"; x=13.0; z=1.0}, @{n="sw"; x=1.0; z=13.0}, @{n="se"; x=13.0; z=13.0})) {
    $ln = $lg.n; $lx = $lg.x; $lz = $lg.z
    [void]$els.Add((Make-Elem "leg_$ln" @($lx, 0.0, $lz) @(($lx+2.0), 13.5, ($lz+2.0)) (BoxFaces @($lx, 0.0, $lz) @(($lx+2.0), 13.5, ($lz+2.0)) 62 0)))
}
# Apron rails (back, west, east) — y: 10.0..13.5
[void]$els.Add((Make-Elem "apron_back" @(3.0, 10.0, 13.5) @(13.0, 13.5, 14.5) (BoxFaces @(3.0, 10.0, 13.5) @(13.0, 13.5, 14.5) 62 0)))
[void]$els.Add((Make-Elem "apron_west" @(1.5, 10.0, 3.0) @(2.5, 13.5, 13.0) (BoxFaces @(1.5, 10.0, 3.0) @(2.5, 13.5, 13.0) 62 0)))
[void]$els.Add((Make-Elem "apron_east" @(13.5, 10.0, 3.0) @(14.5, 13.5, 13.0) (BoxFaces @(13.5, 10.0, 3.0) @(14.5, 13.5, 13.0) 62 0)))
# Front drawer housing + proud drawer face + brass pull handle!
[void]$els.Add((Make-Elem "drawer_box" @(3.0, 10.0, 1.5) @(13.0, 13.5, 2.5) ([ordered]@{
    north = FaceObj (Make-UV 90 16 20 7) # wait max width 18px! override below!
    south = FaceObj (Make-UV 62 0 20 7)
    east  = FaceObj (Make-UV 62 0 2 7)
    west  = FaceObj (Make-UV 62 0 2 7)
    up    = FaceObj (Make-UV 62 0 20 2)
    down  = FaceObj (Make-UV 62 0 20 2)
})))
$els[$els.Count - 1].faces.north = FaceObj (Make-UV 62 0 20 7)
# Proud wooden drawer face (9.0 x 3.0 vox = 18 x 6 px -> exact match to 90,16!)
[void]$els.Add((Make-Elem "drawer_face" @(3.5, 10.5, 1.0) @(12.5, 13.5, 1.5) ([ordered]@{
    north = FaceObj (Make-UV 90 16 18 6)
    south = FaceObj (Make-UV 40 52 18 6) # wait override
    east  = FaceObj (Make-UV 40 52 1 6)
    west  = FaceObj (Make-UV 40 52 1 6)
    up    = FaceObj (Make-UV 40 52 18 1) # wait override
    down  = FaceObj (Make-UV 40 52 18 1)
})))
$els[$els.Count - 1].faces.south = FaceObj (Make-UV 34 0 18 6) # wait 34,0 is 32x5! Let's use 62,0!
$els[$els.Count - 1].faces.south = FaceObj (Make-UV 62 0 18 6)
$els[$els.Count - 1].faces.up    = FaceObj (Make-UV 62 0 18 1)
$els[$els.Count - 1].faces.down  = FaceObj (Make-UV 62 0 18 1)
# Sculpted brass drawer pull handle + mounting pegs
[void]$els.Add((Make-Elem "drawer_pull_bar" @(6.5, 11.5, 0.0) @(9.5, 12.0, 0.5) (BoxFaces @(6.5, 11.5, 0.0) @(9.5, 12.0, 0.5) 0 34)))
[void]$els.Add((Make-Elem "drawer_pull_w" @(6.5, 11.5, 0.5) @(7.0, 12.0, 1.0) (BoxFaces @(6.5, 11.5, 0.5) @(7.0, 12.0, 1.0) 0 34)))
[void]$els.Add((Make-Elem "drawer_pull_e" @(9.0, 11.5, 0.5) @(9.5, 12.0, 1.0) (BoxFaces @(9.0, 11.5, 0.5) @(9.5, 12.0, 1.0) 0 34)))

# Angled 45° wooden diagonal corner gusset braces under left & right apron rails!
foreach ($gx in @(@{n="w"; x=1.5}, @{n="e"; x=13.5})) {
    $gn = $gx.n; $xx = $gx.x
    # Front diagonal brace (slopes down-forward from bottom of apron at z=6.0 to leg at z=3.0)
    [void]$els.Add((Make-Elem "gusset_${gn}_f" @($xx, 7.5, 3.0) @(($xx+1.0), 11.0, 4.0) (BoxFaces @($xx, 7.5, 3.0) @(($xx+1.0), 11.0, 4.0) 62 0) -rot ([ordered]@{ origin=@(($xx+0.5), 7.5, 3.5); axis="x"; angle=45 }) -inflate (-0.008)))
    # Back diagonal brace (slopes down-backward from bottom of apron at z=10.0 to leg at z=13.0)
    [void]$els.Add((Make-Elem "gusset_${gn}_b" @($xx, 7.5, 12.0) @(($xx+1.0), 11.0, 13.0) (BoxFaces @($xx, 7.5, 12.0) @(($xx+1.0), 11.0, 13.0) 62 0) -rot ([ordered]@{ origin=@(($xx+0.5), 7.5, 12.5); axis="x"; angle=-45 }) -inflate (-0.008)))
}

# === 3. LOWER STORAGE SHELF & RED-AND-BRASS TACKLE BOX ===
[void]$els.Add((Make-Elem "shelf" @(1.5, 3.0, 1.5) @(14.5, 4.5, 14.5) ([ordered]@{
    north = FaceObj (Make-UV 34 8 26 3)
    south = FaceObj (Make-UV 34 8 26 3)
    east  = FaceObj (Make-UV 34 8 26 3)
    west  = FaceObj (Make-UV 34 8 26 3)
    up    = FaceObj (Make-UV 34 8 26 26)
    down  = FaceObj (Make-UV 34 8 26 26)
})))
# Classic Red-and-Brass Tackle Box resting cleanly on shelf at y=4.5
[void]$els.Add((Make-Elem "tackle_box" @(4.5, 4.5, 4.5) @(11.5, 8.5, 9.5) ([ordered]@{
    north = FaceObj (Make-UV 72 34 14 8)
    south = FaceObj (Make-UV 72 34 14 8)
    east  = FaceObj (Make-UV 72 34 10 8)
    west  = FaceObj (Make-UV 72 34 10 8)
    up    = FaceObj (Make-UV 54 34 14 10)
    down  = FaceObj (Make-UV 54 34 14 10)
})))
# Brass front clasp latch
[void]$els.Add((Make-Elem "tackle_latch" @(7.5, 6.0, 4.0) @(8.5, 7.5, 4.5) (BoxFaces @(7.5, 6.0, 4.0) @(8.5, 7.5, 4.5) 0 34)))
# Iron folding handle arched across top
[void]$els.Add((Make-Elem "tackle_handle_bar" @(6.5, 9.0, 6.5) @(9.5, 9.5, 7.5) (BoxFaces @(6.5, 9.0, 6.5) @(9.5, 9.5, 7.5) 18 34)))
[void]$els.Add((Make-Elem "tackle_handle_w" @(6.5, 8.5, 6.5) @(7.0, 9.0, 7.5) (BoxFaces @(6.5, 8.5, 6.5) @(7.0, 9.0, 7.5) 18 34)))
[void]$els.Add((Make-Elem "tackle_handle_e" @(9.0, 8.5, 6.5) @(9.5, 9.0, 7.5) (BoxFaces @(9.0, 8.5, 6.5) @(9.5, 9.0, 7.5) 18 34)))

# === 4. TIMBER-FRAMED PEGBOARD BACKSPLASH & HANGING TOOLS (y: 16.0..24.0) ===
# Pegboard center panel (13.0 x 7.0 vox = 26 x 14 px -> exact fit at 90,0!)
[void]$els.Add((Make-Elem "pegboard_panel" @(1.5, 16.5, 14.5) @(14.5, 23.5, 15.5) ([ordered]@{
    north = FaceObj (Make-UV 90 0 26 14)
    south = FaceObj (Make-UV 62 0 26 14)
    east  = FaceObj (Make-UV 62 0 2 14)
    west  = FaceObj (Make-UV 62 0 2 14)
    up    = FaceObj (Make-UV 62 0 26 2)
    down  = FaceObj (Make-UV 62 0 26 2)
})))
# Dark oak pegboard perimeter frame
[void]$els.Add((Make-Elem "peg_frame_w" @(0.5, 16.0, 14.0) @(1.5, 24.0, 16.0) (BoxFaces @(0.5, 16.0, 14.0) @(1.5, 24.0, 16.0) 62 0)))
[void]$els.Add((Make-Elem "peg_frame_e" @(14.5, 16.0, 14.0) @(15.5, 24.0, 16.0) (BoxFaces @(14.5, 16.0, 14.0) @(15.5, 24.0, 16.0) 62 0)))
[void]$els.Add((Make-Elem "peg_frame_top" @(1.5, 23.0, 14.0) @(14.5, 24.0, 16.0) (BoxFaces @(1.5, 23.0, 14.0) @(14.5, 24.0, 16.0) 62 0) -inflate (-0.004)))
[void]$els.Add((Make-Elem "peg_frame_bot" @(1.5, 16.0, 14.0) @(14.5, 16.5, 16.0) (BoxFaces @(1.5, 16.0, 14.0) @(14.5, 16.5, 16.0) 62 0) -inflate (-0.004)))

# Pegboard Hanging Props (proud at z: 13.5..14.5!)
# Left: Steel Pliers (two vertical steel handles + jaws)
[void]$els.Add((Make-Elem "pliers_l" @(2.5, 18.0, 14.0) @(3.0, 21.5, 14.5) (BoxFaces @(2.5, 18.0, 14.0) @(3.0, 21.5, 14.5) 36 34)))
[void]$els.Add((Make-Elem "pliers_r" @(3.5, 18.0, 14.0) @(4.0, 21.5, 14.5) (BoxFaces @(3.5, 18.0, 14.0) @(4.0, 21.5, 14.5) 36 34)))
[void]$els.Add((Make-Elem "pliers_pivot" @(2.5, 20.5, 13.5) @(4.0, 21.5, 14.5) (BoxFaces @(2.5, 20.5, 13.5) @(4.0, 21.5, 14.5) 18 34) -inflate (-0.006)))
# Center: Twin Classic Red & White Bobbers hanging on brass pins!
foreach ($bx in @(6.0, 8.0)) {
    [void]$els.Add((Make-Elem "bobber_pin_$bx" @(($bx+0.25 - 0.25), 21.5, 14.0) @(($bx+0.5), 22.0, 14.5) (BoxFaces @(0,0,0) @(0.5,0.5,0.5) 0 34)))
    # Top red half
    [void]$els.Add((Make-Elem "bobber_top_$bx" @($bx, 20.0, 13.5) @(($bx+1.0), 21.5, 14.5) (BoxFaces @($bx, 20.0, 13.5) @(($bx+1.0), 21.5, 14.5) 0 52)))
    # Bottom white half
    [void]$els.Add((Make-Elem "bobber_bot_$bx" @($bx, 19.0, 13.5) @(($bx+1.0), 20.0, 14.5) (BoxFaces @($bx, 19.0, 13.5) @(($bx+1.0), 20.0, 14.5) 10 52)))
}
# Right: Twin Curved Golden Brass Fishing Hooks
foreach ($hx in @(10.5, 12.5)) {
    [void]$els.Add((Make-Elem "hook_shank_$hx" @(($hx+0.5), 18.5, 14.0) @(($hx+1.0), 21.5, 14.5) (BoxFaces @(0,0,0) @(0.5,3.0,0.5) 0 34)))
    [void]$els.Add((Make-Elem "hook_bend_$hx" @($hx, 18.0, 14.0) @(($hx+1.0), 18.5, 14.5) (BoxFaces @(0,0,0) @(1.0,0.5,0.5) 0 34)))
    [void]$els.Add((Make-Elem "hook_tip_$hx" @($hx, 18.5, 14.0) @(($hx+0.5), 19.5, 14.5) (BoxFaces @(0,0,0) @(0.5,1.0,0.5) 0 34)))
}

# === 5. TABLETOP WORKSHOP PROPS (sitting flush at y: 16.0!) ===
# 5a. Cast-Iron & Brass Bench Vise (front-left corner clamped to front edge!)
[void]$els.Add((Make-Elem "vise_base" @(1.5, 16.0, 1.0) @(4.5, 17.0, 4.5) (BoxFaces @(1.5, 16.0, 1.0) @(4.5, 17.0, 4.5) 18 34)))
[void]$els.Add((Make-Elem "vise_jaw_b" @(1.5, 17.0, 3.0) @(4.5, 18.5, 4.0) (BoxFaces @(1.5, 17.0, 3.0) @(4.5, 18.5, 4.0) 18 34)))
[void]$els.Add((Make-Elem "vise_jaw_f" @(1.5, 17.0, 1.0) @(4.5, 18.5, 2.0) (BoxFaces @(1.5, 17.0, 1.0) @(4.5, 18.5, 2.0) 18 34)))
# Brass grip cap plates on top of vise jaws!
[void]$els.Add((Make-Elem "vise_brass_b" @(1.5, 18.5, 3.0) @(4.5, 19.0, 4.0) (BoxFaces @(1.5, 18.5, 3.0) @(4.5, 19.0, 4.0) 0 34)))
[void]$els.Add((Make-Elem "vise_brass_f" @(1.5, 18.5, 1.0) @(4.5, 19.0, 2.0) (BoxFaces @(1.5, 18.5, 1.0) @(4.5, 19.0, 2.0) 0 34)))
# Lead screw protruding forward + hanging brass T-bar handle!
[void]$els.Add((Make-Elem "vise_screw" @(2.5, 17.0, 0.0) @(3.5, 17.5, 1.0) (BoxFaces @(2.5, 17.0, 0.0) @(3.5, 17.5, 1.0) 36 34)))
[void]$els.Add((Make-Elem "vise_handle" @(2.5, 14.5, -0.5) @(3.0, 18.0, 0.0) (BoxFaces @(2.5, 14.5, -0.5) @(3.0, 18.0, 0.0) 0 34)))

# 5b. Wooden Spool of Fishing Line (center-back left)
[void]$els.Add((Make-Elem "spool_bot" @(4.5, 16.0, 8.5) @(7.0, 16.5, 11.0) (BoxFaces @(4.5, 16.0, 8.5) @(7.0, 16.5, 11.0) 40 52)))
[void]$els.Add((Make-Elem "spool_line" @(5.0, 16.5, 9.0) @(6.5, 18.0, 10.5) (BoxFaces @(5.0, 16.5, 9.0) @(6.5, 18.0, 10.5) 88 34)))
[void]$els.Add((Make-Elem "spool_top" @(4.5, 18.0, 8.5) @(7.0, 18.5, 11.0) (BoxFaces @(4.5, 18.0, 8.5) @(7.0, 18.5, 11.0) 40 52)))

# 5c. Angled Compartmentalized Lure Tray (tilted -22.5° around X so colorful lures face viewer!)
$trayPivot = @(11.25, 16.0, 6.5)
[void]$els.Add((Make-Elem "tray_prop_w" @(8.5, 16.0, 9.5) @(9.5, 17.5, 10.5) (BoxFaces @(8.5, 16.0, 9.5) @(9.5, 17.5, 10.5) 62 0)))
[void]$els.Add((Make-Elem "tray_prop_e" @(13.0, 16.0, 9.5) @(14.0, 17.5, 10.5) (BoxFaces @(13.0, 16.0, 9.5) @(14.0, 17.5, 10.5) 62 0)))
[void]$els.Add((Make-Elem "lure_tray_base" @(8.0, 16.0, 6.5) @(14.5, 17.0, 11.0) ([ordered]@{
    north = FaceObj (Make-UV 40 52 13 2)
    south = FaceObj (Make-UV 40 52 13 2)
    east  = FaceObj (Make-UV 40 52 9 2)
    west  = FaceObj (Make-UV 40 52 9 2)
    up    = FaceObj (Make-UV 102 34 13 9)
    down  = FaceObj (Make-UV 40 52 13 9)
}) -rot ([ordered]@{ origin=$trayPivot; axis="x"; angle=-22.5 }) -inflate (-0.004)))
# 3 Colorful Fishing Lures nestled inside the tilted tray compartments!
[void]$els.Add((Make-Elem "lure_red" @(8.5, 17.0, 7.5) @(9.5, 17.5, 10.0) (BoxFaces @(8.5, 17.0, 7.5) @(9.5, 17.5, 10.0) 0 52) -rot ([ordered]@{ origin=$trayPivot; axis="x"; angle=-22.5 }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "lure_cyan" @(10.5, 17.0, 7.5) @(11.5, 17.5, 10.0) (BoxFaces @(10.5, 17.0, 7.5) @(11.5, 17.5, 10.0) 20 52) -rot ([ordered]@{ origin=$trayPivot; axis="x"; angle=-22.5 }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "lure_gold" @(12.5, 17.0, 7.5) @(13.5, 17.5, 10.0) (BoxFaces @(12.5, 17.0, 7.5) @(13.5, 17.5, 10.0) 30 52) -rot ([ordered]@{ origin=$trayPivot; axis="x"; angle=-22.5 }) -inflate (-0.008)))

$model = [ordered]@{
    parent = "minecraft:block/block"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{
        "0" = "tomyen:block/tackle_bench_atlas"
        particle = "tomyen:block/tackle_bench_atlas"
    }
    elements = $els
}

Audit-Model $model "tackle_bench"

$outJson = Join-Path $ModOutDir "tackle_bench.json"
$jsonText = $model | ConvertTo-Json -Depth 12
[System.IO.File]::WriteAllText($outJson, $jsonText, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Saved model: $outJson" -ForegroundColor Green
