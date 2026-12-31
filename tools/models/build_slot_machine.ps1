# ==============================================================================
# Build script for TOMYEN block: slot_machine (+ slot_machine_spinning)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# Matches approved Panel 2 concept art: crimson-red & polished brass upright
# casino slot machine, golden crown marquee, 3-reel recessed curved window
# (cherry, emerald, golden fish), lower brass coin payout tray, and right-side
# brass-and-red-ball pull lever (pulled forward -45 deg in spinning state).
# ==============================================================================
$ErrorActionPreference = "Stop"
$RepoRoot = Resolve-Path (Join-Path $PSScriptRoot "..\..")
. (Join-Path $RepoRoot "tools\jappa_3d_helpers.ps1")

$TexOutDir = Join-Path $RepoRoot "src\main\resources\assets\tomyen\textures\block"
$ModOutDir = Join-Path $RepoRoot "src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# Authentic Mojang Jappa hue-shifted palettes matching approved Panel 2
$P_CRIMSON    = @("#4a1118", "#751b23", "#a32830", "#cc3f42", "#eb6a65")
$P_BRASS      = @("#5c3d12", "#8c611e", "#bf8c2f", "#e6b84c", "#ffe382")
$P_GOLD_CROWN = @("#7a4f12", "#b37c1e", "#e0ab34", "#ffd559", "#fff5ad")
$P_REEL_CREAM = @("#999082", "#bfb6a6", "#ded7c8", "#f0ebe0", "#fcfaf2")
$P_RECESS_DK  = @("#121014", "#1d1a21", "#2b2730", "#3c3742", "#4f4a57")
$P_KNOB_RED   = @("#5c0f15", "#941b22", "#c92b30", "#f04c48", "#ff8d80")

$bmp = New-Atlas 128 128

# Helper: paint a crimson enameled cabinet face bordered by crisp polished brass trim
function Paint-FramedCabinet {
    param(
        $b, [int]$rx, [int]$ry, [int]$rw, [int]$rh,
        [int]$seed = 10,
        [int]$trimTop = 1, [int]$trimBot = 1, [int]$trimLeft = 1, [int]$trimRight = 1,
        [bool]$aoBottom = $false, [bool]$aoTop = $false
    )
    Paint-JappaPlate $b $rx $ry $rw $rh $P_BRASS $seed -softBevel $true -diagSheen $true -aoBottom $aoBottom -aoTop $aoTop
    $ix = $rx + $trimLeft
    $iy = $ry + $trimTop
    $iw = $rw - $trimLeft - $trimRight
    $ih = $rh - $trimTop - $trimBot
    if ($iw -ge 2 -and $ih -ge 2) {
        Paint-JappaPlate $b $ix $iy $iw $ih $P_CRIMSON ($seed + 31) -softBevel $true -diagSheen $true -aoBottom $aoBottom -aoTop $aoTop
        $cDark = HexColor $P_CRIMSON[0]
        $cHi   = HexColor $P_CRIMSON[3]
        for ($i = 0; $i -lt $iw; $i++) {
            Set-Px $b ($ix + $i) $iy $cDark
            Set-Px $b ($ix + $i) ($iy + $ih - 1) $cHi
        }
        for ($j = 0; $j -lt $ih; $j++) {
            Set-Px $b $ix ($iy + $j) $cDark
        }
    }
}

# ==============================================================================
# 128x128 Atlas Layout (every 1.0 voxel = 2 px, 0.5 voxel = 1 px)
#
#   Row 0 (y=0..27):
#     (0,0)   22x17  Upper Side Seamless Crimson+Brass Frame (11x8.5 vox -> pillar 7px + core 15px = 22px!)
#     (24,0)  22x22  Cabinet Roof Cap Crimson + 1px Brass Border (11x11 vox)
#     (48,0)  22x17  Upper Back Panel Crimson + Brass Frame (11x8.5 vox)
#     (72,0)  22x10  Lower Back Panel Crimson + Brass Frame (11x5 vox)
#     (96,0)  22x26  Mid Shelf Deck Top Crimson + Brass Border (11x13 vox)
#
#   Row 1 (y=28..55):
#     (0,28)  26x26  Polished Brass Plate (plinth, tray walls, lever hub/arm, trim)
#     (28,28) 20x16  Bright Golden Crown Marquee Plate
#     (50,28) 18x10  Coin Payout Tray Bed (brass + gold coin gleams)
#     (70,28) 16x14  Deep Charcoal Recess Interior (payout chute & reel backing)
#     (88,28) 16x18  Pure Crimson Enamel Plate
#     (106,28) 16x16 Glossy Red Lever Knob Ball
#
#   Row 2 (y=56..71):
#     (0,56)  25x10  Lower Side Seamless Crimson+Brass Frame (12.5x5 vox -> front 5px + core 20px = 25px!)
#     (28,56) 22x10  Lower Front Crimson+Brass Framed Panel (left 5px + mid 12px + right 5px = 22px!)
#     (52,56) 18x3   Upper Front Brow (crimson with 1px top/bottom brass trim!)
#     (52,61) 22x2   Mid Shelf Front Rim (brass-edged crimson strip)
#     (52,65) 20x3   Mid Slanted Control Deck Bezel (crimson w/ brass rim & tiny jewel buttons)
#     (76,56) 4x17   Upper Front Pillar Crimson+Brass Strip (left pillar 2px at x=76, right pillar 2px at x=78!)
#
#   Row 3 (y=76..100) — 3-REEL WINDOWS (IDLE & SPINNING GLOW):
#     (0,76)   6x8   Reel 1 (Left):   CHERRY
#     (8,76)   6x8   Reel 2 (Center): EMERALD
#     (16,76)  6x8   Reel 3 (Right):  GOLDEN FISH
#     (24,76)  6x4   Reel Curved Top/Bottom Facet
#     (32,76)  6x8   Spinning Reel 1 (glowing blur)
#     (40,76)  6x8   Spinning Reel 2 (glowing blur)
#     (48,76)  6x8   Spinning Reel 3 (glowing blur)
#     (56,76)  6x4   Spinning Curved Facet
# ==============================================================================

# (0,0) 22x17 Seamless Upper Side (z=3.5..14.5 = 11 vox = 22px! Left 7px = pillar side, right 15px = core side!)
Paint-FramedCabinet $bmp 0 0 22 17 -seed 11 -trimTop 1 -trimBot 1 -trimLeft 1 -trimRight 1 -aoBottom $true

# (24,0) 22x22 Roof Cap (11x11 vox) — crimson roof with crisp 1px brass border!
Paint-FramedCabinet $bmp 24 0 22 22 -seed 17 -trimTop 1 -trimBot 1 -trimLeft 1 -trimRight 1

# (48,0) 22x17 Upper Back Panel (11x8.5 vox)
Paint-FramedCabinet $bmp 48 0 22 17 -seed 23 -trimTop 1 -trimBot 1 -trimLeft 1 -trimRight 1 -aoBottom $true

# (72,0) 22x10 Lower Back Panel (11x5 vox)
Paint-FramedCabinet $bmp 72 0 22 10 -seed 29 -trimTop 1 -trimBot 1 -trimLeft 1 -trimRight 1 -aoBottom $true

# (96,0) 22x26 Mid Shelf Deck Top (11x13 vox) — rich crimson deck framed by 1px brass!
Paint-FramedCabinet $bmp 96 0 22 26 -seed 37 -trimTop 1 -trimBot 1 -trimLeft 1 -trimRight 1

# (0,28) 26x26 Polished Brass Plate
Paint-JappaPlate $bmp 0 28 26 26 $P_BRASS 41 -softBevel $true -diagSheen $true

# (28,28) 20x16 Bright Golden Crown Marquee Plate
Paint-JappaPlate $bmp 28 28 20 16 $P_GOLD_CROWN 47 -softBevel $true -diagSheen $true
$cRuby = HexColor "#d9323a"; $cEmer = HexColor "#2fd66c"; $cGlint = HexColor "#fffbe0"
Set-Px $bmp 31 39 $cRuby; Set-Px $bmp 32 39 $cGlint
Set-Px $bmp 37 39 $cEmer; Set-Px $bmp 38 39 $cGlint
Set-Px $bmp 43 39 $cRuby; Set-Px $bmp 44 39 $cGlint

# (50,28) 18x10 Coin Payout Tray Bed
Paint-JappaPlate $bmp 50 28 18 10 $P_BRASS 53 -softBevel $true -diagSheen $true -aoTop $true
$cCoinHi = HexColor "#fff3a1"; $cCoinMid = HexColor "#f2c144"; $cCoinSh = HexColor "#99691b"
Set-Px $bmp 54 33 $cCoinHi; Set-Px $bmp 55 33 $cCoinMid; Set-Px $bmp 54 34 $cCoinMid; Set-Px $bmp 55 34 $cCoinSh
Set-Px $bmp 60 32 $cCoinHi; Set-Px $bmp 61 32 $cCoinMid; Set-Px $bmp 60 33 $cCoinMid; Set-Px $bmp 61 33 $cCoinSh

# (70,28) 16x14 Deep Charcoal Payout Chute / Reel Recess Interior
Paint-JappaPlate $bmp 70 28 16 14 $P_RECESS_DK 59 -softBevel $true -diagSheen $false -aoTop $true

# (88,28) 16x18 Pure Crimson Enamel Plate
Paint-JappaPlate $bmp 88 28 16 18 $P_CRIMSON 67 -softBevel $true -diagSheen $true

# (106,28) 16x16 Glossy Crimson Lever Ball Knob
for ($j = 0; $j -lt 16; $j++) {
    for ($i = 0; $i -lt 16; $i++) {
        $u = ($i % 4) / 3.0; $v = ($j % 4) / 3.0
        $d = [Math]::Sqrt(($u - 0.3)*($u - 0.3) + ($v - 0.3)*($v - 0.3))
        $val = 4.2 - $d * 4.0
        $idx = [int][Math]::Round((ClampVal $val 0 4))
        Set-Px $bmp (106 + $i) (28 + $j) (HexColor $P_KNOB_RED[$idx])
    }
}

# (0,56) 25x10 Seamless Lower Cabinet Side (z=2.0..14.5 = 12.5 vox = 25px -> front 5px + core 20px!)
Paint-FramedCabinet $bmp 0 56 25 10 -seed 71 -trimTop 1 -trimBot 1 -trimLeft 1 -trimRight 1 -aoBottom $true

# (28,56) 22x10 Lower Front Framed Panel (left 5px + mid 12px + right 5px = 22px, 1px crisp brass outer border!)
Paint-FramedCabinet $bmp 28 56 22 10 -seed 79 -trimTop 1 -trimBot 1 -trimLeft 1 -trimRight 1 -aoBottom $true

# (52,56) 18x3 Upper Front Brow (crimson center row sandwiched by 1px brass top/bottom!)
Paint-JappaPlate $bmp 52 56 18 3 $P_BRASS 81 -softBevel $false -diagSheen $true
for ($i = 0; $i -lt 18; $i++) {
    Set-Px $bmp (52 + $i) 57 (HexColor $P_CRIMSON[2])
}

# (52,61) 22x2 Mid Shelf Front Brass Lip
Paint-JappaPlate $bmp 52 61 22 2 $P_BRASS 83 -softBevel $true -diagSheen $true

# (52,65) 20x3 Mid Control Deck Slanted Bezel (crimson enamel w/ top/bottom brass edge + emerald/gold button pips!)
Paint-JappaPlate $bmp 52 65 20 3 $P_CRIMSON 85 -softBevel $false -diagSheen $true
$cB3 = HexColor $P_BRASS[3]; $cB1 = HexColor $P_BRASS[1]
for ($i = 0; $i -lt 20; $i++) {
    Set-Px $bmp (52 + $i) 65 $cB3
    Set-Px $bmp (52 + $i) 67 $cB1
}
Set-Px $bmp 52 66 $cB3; Set-Px $bmp 71 66 $cB1
# Two tiny glowing casino buttons on the slanted console deck
Set-Px $bmp 55 66 (HexColor "#41d96a"); Set-Px $bmp 56 66 (HexColor "#b5ffd0")
Set-Px $bmp 67 66 (HexColor "#ffd559"); Set-Px $bmp 68 66 (HexColor "#fff5ad")

# (76,56) 2x17 Left Upper Front Pillar (outer left 1px brass, inner right 1px crimson!)
# (78,56) 2x17 Right Upper Front Pillar (inner left 1px crimson, outer right 1px brass!)
for ($j = 0; $j -lt 17; $j++) {
    $bCol = HexColor $P_BRASS[$(if ($j -eq 0) { 4 } elseif ($j -eq 16) { 1 } else { 3 })]
    $rCol = HexColor $P_CRIMSON[$(if ($j -eq 0) { 3 } elseif ($j -eq 16) { 1 } else { 2 })]
    # Left pillar (76..77)
    Set-Px $bmp 76 (56 + $j) $bCol
    Set-Px $bmp 77 (56 + $j) $(if ($j -eq 0 -or $j -eq 16) { $bCol } else { $rCol })
    # Right pillar (78..79)
    Set-Px $bmp 78 (56 + $j) $(if ($j -eq 0 -or $j -eq 16) { $bCol } else { $rCol })
    Set-Px $bmp 79 (56 + $j) $bCol
}

# ==============================================================================
# 3-REEL WINDOW TEXTURES (y=76)
# ==============================================================================
function Paint-ReelBase($b, [int]$rx, [int]$ry, [bool]$glow = $false) {
    $pal = if ($glow) { @("#d9a94e", "#f0cb6e", "#ffeba1", "#fff7cc", "#ffffff") } else { $P_REEL_CREAM }
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $divCol = if ($glow) { HexColor "#8c611e" } else { HexColor "#544c44" }
    for ($j = 0; $j -lt 8; $j++) {
        $distMid = [Math]::Abs($j - 3.5) / 3.5
        $baseV = 3.8 - $distMid * 1.9
        for ($i = 0; $i -lt 6; $i++) {
            if ($i -eq 0 -or $i -eq 5) {
                $c = if ($j -eq 0 -or $j -eq 7) { $divCol } else { $cols[[int][Math]::Max(0, [Math]::Round($baseV - 1.3))] }
            } else {
                $c = $cols[[int][Math]::Round((ClampVal $baseV 0 4))]
            }
            Set-Px $b ($rx + $i) ($ry + $j) $c
        }
    }
}

# REEL 1 (Left, 0,76): CHERRY
Paint-ReelBase $bmp 0 76 $false
$cStem = HexColor "#2e7328"; $cLeaf = HexColor "#4ea63f"
$cChDk = HexColor "#80141c"; $cChMd = HexColor "#cf232c"; $cChHi = HexColor "#ff7578"
Set-Px $bmp 3 77 $cLeaf; Set-Px $bmp 4 77 $cStem
Set-Px $bmp 2 78 $cStem; Set-Px $bmp 3 78 $cStem
Set-Px $bmp 1 79 $cChHi; Set-Px $bmp 2 79 $cChMd
Set-Px $bmp 1 80 $cChMd; Set-Px $bmp 2 80 $cChDk
Set-Px $bmp 3 80 $cChHi; Set-Px $bmp 4 80 $cChMd
Set-Px $bmp 3 81 $cChMd; Set-Px $bmp 4 81 $cChDk

# REEL 2 (Center, 8,76): EMERALD
Paint-ReelBase $bmp 8 76 $false
$cEm0 = HexColor "#0e5c29"; $cEm1 = HexColor "#1b9644"; $cEm2 = HexColor "#41d96a"; $cEm3 = HexColor "#b5ffd0"
Set-Px $bmp 10 77 $cEm2; Set-Px $bmp 11 77 $cEm1
Set-Px $bmp 9  78 $cEm3; Set-Px $bmp 10 78 $cEm2; Set-Px $bmp 11 78 $cEm1; Set-Px $bmp 12 78 $cEm0
Set-Px $bmp 9  79 $cEm2; Set-Px $bmp 10 79 $cEm3; Set-Px $bmp 11 79 $cEm2; Set-Px $bmp 12 79 $cEm0
Set-Px $bmp 9  80 $cEm1; Set-Px $bmp 10 80 $cEm2; Set-Px $bmp 11 80 $cEm1; Set-Px $bmp 12 80 $cEm0
Set-Px $bmp 9  81 $cEm0; Set-Px $bmp 10 81 $cEm1; Set-Px $bmp 11 81 $cEm0; Set-Px $bmp 12 81 $cEm0
Set-Px $bmp 10 82 $cEm0; Set-Px $bmp 11 82 $cEm0

# REEL 3 (Right, 16,76): GOLDEN FISH
Paint-ReelBase $bmp 16 76 $false
$cF0 = HexColor "#784910"; $cF1 = HexColor "#c2801d"; $cF2 = HexColor "#f2be3d"; $cF3 = HexColor "#fff29c"; $cEye = HexColor "#1a171c"
Set-Px $bmp 18 78 $cF2; Set-Px $bmp 19 78 $cF3
Set-Px $bmp 17 79 $cF1; Set-Px $bmp 18 79 $cEye; Set-Px $bmp 19 79 $cF2; Set-Px $bmp 20 79 $cF1
Set-Px $bmp 17 80 $cF0; Set-Px $bmp 18 80 $cF1; Set-Px $bmp 19 80 $cF2; Set-Px $bmp 20 80 $cF0
Set-Px $bmp 19 81 $cF0; Set-Px $bmp 20 81 $cF1; Set-Px $bmp 21 81 $cF2
Set-Px $bmp 20 82 $cF0

# CURVED TOP/BOTTOM FACET (24,76) 6x4
$cRc0 = HexColor $P_REEL_CREAM[0]; $cRc1 = HexColor $P_REEL_CREAM[1]
for ($j = 0; $j -lt 4; $j++) {
    for ($i = 0; $i -lt 6; $i++) {
        $col = if ($i -eq 0 -or $i -eq 5) { HexColor "#544c44" } elseif ($j -eq 0 -or $j -eq 3) { $cRc0 } else { $cRc1 }
        Set-Px $bmp (24 + $i) (76 + $j) $col
    }
}
Set-Px $bmp 26 77 $cF1; Set-Px $bmp 27 77 $cF2

# SPINNING GLOWING REELS (32, 40, 48, 56 at y=76)
Paint-ReelBase $bmp 32 76 $true
for ($j = 1; $j -lt 7; $j++) {
    Set-Px $bmp 34 (76 + $j) $(if ($j % 2 -eq 0) { $cChHi } else { $cChMd })
    Set-Px $bmp 35 (76 + $j) $(if ($j -eq 3 -or $j -eq 4) { $cF3 } else { $cF2 })
}
Paint-ReelBase $bmp 40 76 $true
for ($j = 1; $j -lt 7; $j++) {
    Set-Px $bmp 42 (76 + $j) $(if ($j % 2 -eq 1) { $cEm3 } else { $cEm2 })
    Set-Px $bmp 43 (76 + $j) $(if ($j -eq 3 -or $j -eq 4) { $cF3 } else { $cEm1 })
}
Paint-ReelBase $bmp 48 76 $true
for ($j = 1; $j -lt 7; $j++) {
    Set-Px $bmp 50 (76 + $j) $(if ($j % 2 -eq 0) { $cF3 } else { $cF2 })
    Set-Px $bmp 51 (76 + $j) $(if ($j -eq 3 -or $j -eq 4) { $cEm3 } else { $cF1 })
}
for ($j = 0; $j -lt 4; $j++) {
    for ($i = 0; $i -lt 6; $i++) {
        $col = if ($i -eq 0 -or $i -eq 5) { HexColor "#8c611e" } elseif ($j -eq 1 -or $j -eq 2) { $cF3 } else { $cF2 }
        Set-Px $bmp (56 + $i) (76 + $j) $col
    }
}

$atlasPath = Join-Path $TexOutDir "slot_machine_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

function BoxFaces([double[]]$from, [double[]]$to, [int]$ux, [int]$uy) {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    return [ordered]@{
        north = FaceObj (Make-UV $ux $uy $dx $dy)
        south = FaceObj (Make-UV $ux $uy $dx $dy)
        east  = FaceObj (Make-UV $ux $uy $dz $dy)
        west  = FaceObj (Make-UV $ux $uy $dz $dy)
        up    = FaceObj (Make-UV $ux $uy $dx $dz)
        down  = FaceObj (Make-UV $ux $uy $dx $dz)
    }
}

function Build-SlotModel([bool]$spinning, [string]$outName) {
    $els = New-Object System.Collections.ArrayList

    # === 1. BASE PLINTH & LOWER CABINET (y: 0.0 .. 6.0, x: 3.5 .. 14.5) ===
    [void]$els.Add((Make-Elem "plinth_base" @(3.5, 0.0, 2.0) @(14.5, 1.0, 14.5) (BoxFaces @(3.5, 0.0, 2.0) @(14.5, 1.0, 14.5) 0 28)))

    # Lower cabinet core (z: 4.5..14.5 -> 20px of seamless 25px side at (0,56)!)
    # Note: west face u goes z0(front)->z1(back), so front=0..5, core=5..25!
    # east face u goes z1(back)->z0(front), so core=0..20, front=20..25!
    [void]$els.Add((Make-Elem "lower_core" @(3.5, 1.0, 4.5) @(14.5, 6.0, 14.5) ([ordered]@{
        north = FaceObj (Make-UV 72 0 22 10)
        south = FaceObj (Make-UV 72 0 22 10)
        east  = FaceObj (Make-UV 0 56 20 10)
        west  = FaceObj (Make-UV 5 56 20 10)
        up    = FaceObj (Make-UV 24 0 22 20)
        down  = FaceObj (Make-UV 0 28 22 20)
    })))

    [void]$els.Add((Make-Elem "payout_recess" @(6.0, 1.0, 3.5) @(12.0, 4.5, 4.5) (BoxFaces @(6.0, 1.0, 3.5) @(12.0, 4.5, 4.5) 70 28)))

    # Lower front pillars (seamlessly continue the lower side & lower front framed crimson panel!)
    [void]$els.Add((Make-Elem "lower_front_l" @(12.0, 1.0, 2.0) @(14.5, 6.0, 4.5) ([ordered]@{
        north = FaceObj (Make-UV 28 56 5 10)
        south = FaceObj (Make-UV 88 28 5 10)
        east  = FaceObj (Make-UV 20 56 5 10)
        west  = FaceObj (Make-UV 70 28 5 10)
        up    = FaceObj (Make-UV 88 28 5 5)
        down  = FaceObj (Make-UV 0 28 5 5)
    })))
    [void]$els.Add((Make-Elem "lower_front_r" @(3.5, 1.0, 2.0) @(6.0, 6.0, 4.5) ([ordered]@{
        north = FaceObj (Make-UV 45 56 5 10)
        south = FaceObj (Make-UV 88 28 5 10)
        east  = FaceObj (Make-UV 70 28 5 10)
        west  = FaceObj (Make-UV 0 56 5 10)
        up    = FaceObj (Make-UV 88 28 5 5)
        down  = FaceObj (Make-UV 0 28 5 5)
    })))
    [void]$els.Add((Make-Elem "lower_front_top" @(6.0, 4.5, 2.0) @(12.0, 6.0, 4.5) ([ordered]@{
        north = FaceObj (Make-UV 33 56 12 3)
        south = FaceObj (Make-UV 88 28 12 3)
        east  = FaceObj (Make-UV 88 28 5 3)
        west  = FaceObj (Make-UV 88 28 5 3)
        up    = FaceObj (Make-UV 88 28 12 5)
        down  = FaceObj (Make-UV 70 28 12 5)
    })))

    # === 2. PROJECTING POLISHED BRASS COIN PAYOUT TRAY ===
    [void]$els.Add((Make-Elem "tray_bottom" @(5.5, 0.5, 0.5) @(12.5, 1.5, 3.5) ([ordered]@{
        north = FaceObj (Make-UV 0 28 14 2)
        south = FaceObj (Make-UV 0 28 14 2)
        east  = FaceObj (Make-UV 0 28 6 2)
        west  = FaceObj (Make-UV 0 28 6 2)
        up    = FaceObj (Make-UV 50 28 14 6)
        down  = FaceObj (Make-UV 0 28 14 6)
    })))
    [void]$els.Add((Make-Elem "tray_lip_front" @(5.5, 1.5, 0.5) @(12.5, 2.5, 1.5) (BoxFaces @(5.5, 1.5, 0.5) @(12.5, 2.5, 1.5) 0 28)))
    [void]$els.Add((Make-Elem "tray_side_l" @(11.5, 1.5, 1.5) @(12.5, 2.5, 3.5) (BoxFaces @(11.5, 1.5, 1.5) @(12.5, 2.5, 3.5) 0 28)))
    [void]$els.Add((Make-Elem "tray_side_r" @(5.5, 1.5, 1.5) @(6.5, 2.5, 3.5) (BoxFaces @(5.5, 1.5, 1.5) @(6.5, 2.5, 3.5) 0 28)))

    # === 3. MID CONTROL SHELF / LEDGE ===
    [void]$els.Add((Make-Elem "mid_shelf" @(3.5, 6.0, 1.5) @(14.5, 7.0, 14.5) ([ordered]@{
        north = FaceObj (Make-UV 52 61 22 2)
        south = FaceObj (Make-UV 52 61 22 2)
        east  = FaceObj (Make-UV 0 28 26 2)
        west  = FaceObj (Make-UV 0 28 26 2)
        up    = FaceObj (Make-UV 96 0 22 26)
        down  = FaceObj (Make-UV 0 28 22 26)
    })))
    # Slanted crimson-and-brass control deck with glowing casino spin buttons
    [void]$els.Add((Make-Elem "mid_bezel" @(4.0, 6.5, 1.5) @(14.0, 7.5, 3.0) ([ordered]@{
        north = FaceObj (Make-UV 52 61 20 2)
        south = FaceObj (Make-UV 52 61 20 2)
        east  = FaceObj (Make-UV 0 28 3 2)
        west  = FaceObj (Make-UV 0 28 3 2)
        up    = FaceObj (Make-UV 52 65 20 3)
        down  = FaceObj (Make-UV 0 28 20 3)
    }) -rot ([ordered]@{ origin=@(9.0, 6.5, 1.5); axis="x"; angle=22.5 }) -inflate (-0.008)))

    # === 4. UPPER REEL CABINET (seamless sides at (0,0) 22x17: front pillar 7px + core 15px!) ===
    [void]$els.Add((Make-Elem "upper_back" @(3.5, 7.0, 7.0) @(14.5, 15.5, 14.5) ([ordered]@{
        north = FaceObj (Make-UV 48 0 22 17)
        south = FaceObj (Make-UV 48 0 22 17)
        east  = FaceObj (Make-UV 0 0 15 17)
        west  = FaceObj (Make-UV 7 0 15 17)
        up    = FaceObj (Make-UV 24 0 22 15)
        down  = FaceObj (Make-UV 0 28 22 15)
    })))

    [void]$els.Add((Make-Elem "upper_pillar_l" @(13.5, 7.0, 3.5) @(14.5, 15.5, 7.0) ([ordered]@{
        north = FaceObj (Make-UV 76 56 2 17)
        south = FaceObj (Make-UV 88 28 2 17)
        east  = FaceObj (Make-UV 15 0 7 17)
        west  = FaceObj (Make-UV 0 28 7 17)
        up    = FaceObj (Make-UV 0 28 2 7)
        down  = FaceObj (Make-UV 0 28 2 7)
    })))
    [void]$els.Add((Make-Elem "upper_pillar_r" @(3.5, 7.0, 3.5) @(4.5, 15.5, 7.0) ([ordered]@{
        north = FaceObj (Make-UV 78 56 2 17)
        south = FaceObj (Make-UV 88 28 2 17)
        east  = FaceObj (Make-UV 0 28 7 17)
        west  = FaceObj (Make-UV 0 0 7 17)
        up    = FaceObj (Make-UV 0 28 2 7)
        down  = FaceObj (Make-UV 0 28 2 7)
    })))

    [void]$els.Add((Make-Elem "upper_brow_top" @(4.5, 14.0, 3.5) @(13.5, 15.5, 7.0) ([ordered]@{
        north = FaceObj (Make-UV 52 56 18 3)
        south = FaceObj (Make-UV 88 28 18 3)
        east  = FaceObj (Make-UV 0 28 7 3)
        west  = FaceObj (Make-UV 0 28 7 3)
        up    = FaceObj (Make-UV 88 28 18 7)
        down  = FaceObj (Make-UV 70 28 18 7)
    })))
    [void]$els.Add((Make-Elem "upper_sill_bot" @(4.5, 7.0, 3.5) @(13.5, 8.0, 7.0) ([ordered]@{
        north = FaceObj (Make-UV 52 61 18 2)
        south = FaceObj (Make-UV 88 28 18 2)
        east  = FaceObj (Make-UV 0 28 7 2)
        west  = FaceObj (Make-UV 0 28 7 2)
        up    = FaceObj (Make-UV 0 28 18 7)
        down  = FaceObj (Make-UV 0 28 18 7)
    })))

    [void]$els.Add((Make-Elem "roof_cap" @(3.5, 15.5, 3.5) @(14.5, 16.5, 14.5) ([ordered]@{
        north = FaceObj (Make-UV 0 28 22 2)
        south = FaceObj (Make-UV 0 28 22 2)
        east  = FaceObj (Make-UV 0 28 22 2)
        west  = FaceObj (Make-UV 0 28 22 2)
        up    = FaceObj (Make-UV 24 0 22 22)
        down  = FaceObj (Make-UV 0 28 22 22)
    })))

    # === 5. RECESSED 3-REEL CURVED DRUMS (Cherry | Emerald | Golden Fish) ===
    $reelLight = if ($spinning) { 13 } else { 0 }
    $facetU = if ($spinning) { 56 } else { 24 }
    $reelDefs = @(
        @{ name="reel_left_cherry";  x0=10.5; x1=13.5; ux=$(if ($spinning) { 32 } else { 0 }) },
        @{ name="reel_mid_emerald";  x0=7.5;  x1=10.5; ux=$(if ($spinning) { 40 } else { 8 }) },
        @{ name="reel_right_fish";   x0=4.5;  x1=7.5;  ux=$(if ($spinning) { 48 } else { 16 }) }
    )
    foreach ($rd in $reelDefs) {
        $rx0 = $rd.x0; $rx1 = $rd.x1; $rux = $rd.ux
        [void]$els.Add((Make-Elem "$($rd.name)_mid" @($rx0, 9.0, 4.5) @($rx1, 13.0, 6.5) ([ordered]@{
            north = FaceObj (Make-UV $rux 76 6 8)
            south = FaceObj (Make-UV 70 28 6 8)
            east  = FaceObj (Make-UV 70 28 4 8)
            west  = FaceObj (Make-UV 70 28 4 8)
            up    = FaceObj (Make-UV $facetU 76 6 4)
            down  = FaceObj (Make-UV $facetU 76 6 4)
        }) -light $reelLight))

        [void]$els.Add((Make-Elem "$($rd.name)_top" @($rx0, 12.5, 4.5) @($rx1, 14.5, 6.5) ([ordered]@{
            north = FaceObj (Make-UV $facetU 76 6 4)
            south = FaceObj (Make-UV 70 28 6 4)
            east  = FaceObj (Make-UV 70 28 4 4)
            west  = FaceObj (Make-UV 70 28 4 4)
            up    = FaceObj (Make-UV $facetU 76 6 4)
            down  = FaceObj (Make-UV $facetU 76 6 4)
        }) -rot ([ordered]@{ origin=@((($rx0 + $rx1) * 0.5), 12.5, 4.5); axis="x"; angle=22.5 }) -light $reelLight -inflate (-0.008)))

        [void]$els.Add((Make-Elem "$($rd.name)_bot" @($rx0, 7.5, 4.5) @($rx1, 9.5, 6.5) ([ordered]@{
            north = FaceObj (Make-UV $facetU 76 6 4)
            south = FaceObj (Make-UV 70 28 6 4)
            east  = FaceObj (Make-UV 70 28 4 4)
            west  = FaceObj (Make-UV 70 28 4 4)
            up    = FaceObj (Make-UV $facetU 76 6 4)
            down  = FaceObj (Make-UV $facetU 76 6 4)
        }) -rot ([ordered]@{ origin=@((($rx0 + $rx1) * 0.5), 9.5, 4.5); axis="x"; angle=-22.5 }) -light $reelLight -inflate (-0.008)))
    }

    # === 6. GOLDEN CROWN MARQUEE ON TOP ===
    $crownLight = if ($spinning) { 10 } else { 0 }
    [void]$els.Add((Make-Elem "crown_band" @(5.5, 16.5, 5.5) @(12.5, 17.5, 7.0) ([ordered]@{
        north = FaceObj (Make-UV 30 39 14 2)
        south = FaceObj (Make-UV 28 28 14 2)
        east  = FaceObj (Make-UV 28 28 3 2)
        west  = FaceObj (Make-UV 28 28 3 2)
        up    = FaceObj (Make-UV 28 28 14 3)
        down  = FaceObj (Make-UV 28 28 14 3)
    }) -light $crownLight))
    [void]$els.Add((Make-Elem "crown_tine_l" @(11.0, 17.5, 5.5) @(12.5, 19.0, 7.0) (BoxFaces @(11.0, 17.5, 5.5) @(12.5, 19.0, 7.0) 28 28) -light $crownLight))
    [void]$els.Add((Make-Elem "crown_tine_r" @(5.5, 17.5, 5.5) @(7.0, 19.0, 7.0) (BoxFaces @(5.5, 17.5, 5.5) @(7.0, 19.0, 7.0) 28 28) -light $crownLight))
    [void]$els.Add((Make-Elem "crown_mid_base" @(7.5, 17.5, 5.5) @(10.5, 18.5, 7.0) (BoxFaces @(7.5, 17.5, 5.5) @(10.5, 18.5, 7.0) 28 28) -light $crownLight))
    [void]$els.Add((Make-Elem "crown_mid_tip" @(8.5, 18.5, 5.5) @(9.5, 19.5, 7.0) (BoxFaces @(8.5, 18.5, 5.5) @(9.5, 19.5, 7.0) 28 28) -light $crownLight))

    # === 7. RIGHT-SIDE (-X) BRASS & RED-BALL PULL LEVER ===
    [void]$els.Add((Make-Elem "lever_plate" @(3.0, 3.0, 7.0) @(3.5, 6.5, 10.5) (BoxFaces @(3.0, 3.0, 7.0) @(3.5, 6.5, 10.5) 0 28)))
    [void]$els.Add((Make-Elem "lever_hub" @(1.5, 3.5, 7.5) @(3.0, 6.0, 10.0) (BoxFaces @(1.5, 3.5, 7.5) @(3.0, 6.0, 10.0) 0 28)))

    $leverRot = if ($spinning) { [ordered]@{ origin=@(2.0, 4.75, 8.75); axis="x"; angle=-45 } } else { $null }
    [void]$els.Add((Make-Elem "lever_arm" @(1.5, 5.5, 8.0) @(2.5, 10.5, 9.0) (BoxFaces @(1.5, 5.5, 8.0) @(2.5, 10.5, 9.0) 0 28) -rot $leverRot -inflate $(if ($spinning) { -0.004 } else { 0.0 })))
    [void]$els.Add((Make-Elem "lever_knob" @(1.0, 10.5, 7.5) @(3.0, 12.5, 9.5) (BoxFaces @(1.0, 10.5, 7.5) @(3.0, 12.5, 9.5) 106 28) -rot $leverRot))

    $model = [ordered]@{
        parent = "minecraft:block/block"
        credit = "TOMYEN Jappa 3D Slot Machine"
        textures = [ordered]@{
            "0"      = "tomyen:block/slot_machine_atlas"
            particle = "tomyen:block/slot_machine_atlas"
        }
        display = [ordered]@{
            gui = [ordered]@{
                rotation    = @(30, 135, 0)
                translation = @(0, -1.0, 0)
                scale       = @(0.56, 0.56, 0.56)
            }
            ground = [ordered]@{
                rotation    = @(0, 0, 0)
                translation = @(0, 2.5, 0)
                scale       = @(0.25, 0.25, 0.25)
            }
            fixed = [ordered]@{
                rotation    = @(0, 180, 0)
                translation = @(0, -0.5, 0)
                scale       = @(0.5, 0.5, 0.5)
            }
            thirdperson_righthand = [ordered]@{
                rotation    = @(75, 135, 0)
                translation = @(0, 2.5, 0)
                scale       = @(0.375, 0.375, 0.375)
            }
            firstperson_righthand = [ordered]@{
                rotation    = @(0, 135, 0)
                translation = @(0, 0, 0)
                scale       = @(0.4, 0.4, 0.4)
            }
        }
        elements = $els
    }

    Audit-Model $model $outName

    $outJson = Join-Path $ModOutDir "$outName.json"
    $jsonText = $model | ConvertTo-Json -Depth 12
    [System.IO.File]::WriteAllText($outJson, $jsonText, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Saved model: $outJson" -ForegroundColor Green
}

Build-SlotModel $false "slot_machine"
Build-SlotModel $true  "slot_machine_spinning"
