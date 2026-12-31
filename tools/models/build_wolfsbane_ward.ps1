# ==============================================================================
# Build script for TOMYEN block: wolfsbane_ward
# Wall-mounted octagonal dark-oak & silver-banded herbal ward wreath (facing -Z,
# hung on south wall z=16, matching WardBlock.java hitbox 14x14x3).
# Adorned with clustered purple wolfsbane blossoms, sage leaves, glowing
# silver-violet protective runes (light_emission: 10), ribbon bow & pendant,
# and forged iron nail.
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone dark fantasy folklore palette
$P_TWIG   = @("#241710", "#382419", "#523525", "#6e4933", "#8c6247")
$P_SILVER = @("#4e5361", "#6d7487", "#929bb0", "#bac3d6", "#e1e7f2")
$P_IRON   = @("#1f2229", "#2e333d", "#424957", "#5a6375", "#768196")
$P_BLOOM  = @("#2c154a", "#48227a", "#6c36ad", "#9459d6", "#c494f5")
$P_LEAF   = @("#172e21", "#224732", "#316346", "#45825e", "#60a67b")
$P_RIBBON = @("#7d7882", "#a19aa8", "#c4bdcc", "#ded8e6", "#f2eff5")
$P_RUNE   = @("#4d2a85", "#7e4cd4", "#ad80ff", "#d9c2ff", "#f7f0ff")

$bmp = New-Atlas 128 128

# --- [0..23, 0..15] : Braided Dark-Oak Twig Ring ---
Paint-JappaPlate $bmp 0 0 24 16 $P_TWIG -seed 12 -woodGrain $true -softBevel $true
# Soft diagonal braided twine weave lines across twig bark
$cTwD = HexColor $P_TWIG[1]; $cTwH = HexColor $P_TWIG[3]
for ($i = 0; $i -lt 24; $i++) {
    for ($j = 0; $j -lt 16; $j++) {
        if ((($i + $j) % 5) -eq 0) { Set-Px $bmp $i $j $cTwD }
        elseif ((($i + $j) % 5) -eq 1 -and ($j % 2 -eq 0)) { Set-Px $bmp $i $j $cTwH }
    }
}

# --- [28..47, 0..15] : Brushed Silver Band Collars ---
Paint-JappaPlate $bmp 28 0 20 16 $P_SILVER -seed 24 -softBevel $true -diagSheen $true
# Engraved rune groove in center of band
$cSilD = HexColor $P_SILVER[0]
Set-Px $bmp 30 2 $cSilD; Set-Px $bmp 31 2 $cSilD; Set-Px $bmp 31 3 $cSilD

# --- [52..67, 0..15] : Forged Dark Iron Nail ---
Paint-JappaPlate $bmp 52 0 16 16 $P_IRON -seed 31 -softBevel $true -diagSheen $true

# --- [0..23, 20..43] : Hooded Purple Wolfsbane Blossom ---
Paint-JappaPlate $bmp 0 20 24 24 $P_BLOOM -seed 42 -softBevel $true -diagSheen $false
# Add delicate pale lavender throat & hooded petal shading
$cBlH = HexColor $P_BLOOM[4]; $cBlM = HexColor $P_BLOOM[3]; $cBlD = HexColor $P_BLOOM[0]
Set-Px $bmp 1 21 $cBlH; Set-Px $bmp 2 21 $cBlM; Set-Px $bmp 1 22 $cBlM
Set-Px $bmp 5 22 $cBlH; Set-Px $bmp 6 22 $cBlH; Set-Px $bmp 6 23 $cBlD
Set-Px $bmp 10 21 $cBlH; Set-Px $bmp 11 22 $cBlM

# --- [28..51, 20..43] : Dark Sage-Green Herbal Leaves ---
Paint-JappaPlate $bmp 28 20 24 24 $P_LEAF -seed 53 -softBevel $true -diagSheen $false
# Center leaf vein highlight
for ($k = 0; $k -lt 8; $k++) {
    Set-Px $bmp (29 + $k) (21 + ($k % 2)) (HexColor $P_LEAF[4])
}

# --- [56..75, 20..39] : Off-White Woven Ribbon Bow ---
Paint-JappaPlate $bmp 56 20 20 20 $P_RIBBON -seed 64 -softBevel $true -diagSheen $false
# Subtle lavender edge trim on ribbon
$cRbT = HexColor "#8e6ec2"
for ($i = 56; $i -lt 76; $i++) { Set-Px $bmp $i 20 $cRbT }

# --- [0..15, 48..63] : Glowing Silver-Violet Protective Runes & Pendant (emissive!) ---
Paint-GlowCore $bmp 0 48 16 16 $P_RUNE
# Crisp 3x3 glowing rune sigil at [0..2, 48..50]
$cRW = HexColor "#f7f0ff"; $cRP = HexColor "#b482ff"; $cRD = HexColor "#4d2a85"
Set-Px $bmp 0 48 $cRD; Set-Px $bmp 1 48 $cRW; Set-Px $bmp 2 48 $cRD
Set-Px $bmp 0 49 $cRP; Set-Px $bmp 1 49 $cRW; Set-Px $bmp 2 49 $cRP
Set-Px $bmp 0 50 $cRD; Set-Px $bmp 1 50 $cRW; Set-Px $bmp 2 50 $cRD
# 2x2 glowing rune pip at [4..5, 48..49]
Set-Px $bmp 4 48 $cRW; Set-Px $bmp 5 48 $cRP
Set-Px $bmp 4 49 $cRP; Set-Px $bmp 5 49 $cRW
# 2x3 rune charm talisman at [8..9, 48..50]
Set-Px $bmp 8 48 $cRD; Set-Px $bmp 9 48 $cRD
Set-Px $bmp 8 49 $cRW; Set-Px $bmp 9 49 $cRP
Set-Px $bmp 8 50 $cRP; Set-Px $bmp 9 50 $cRW

$atlasPath = Join-Path $TexOutDir "wolfsbane_ward_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved $atlasPath" -ForegroundColor Cyan

function BoxFaces([double[]]$f, [double[]]$t, [int]$ox, [int]$oy) {
    $w = [int][Math]::Round(($t[0] - $f[0]) * 2.0)
    $h = [int][Math]::Round(($t[1] - $f[1]) * 2.0)
    $d = [int][Math]::Round(($t[2] - $f[2]) * 2.0)
    return [ordered]@{
        north = FaceObj (Make-UV $ox $oy $w $h)
        south = FaceObj (Make-UV $ox $oy $w $h)
        east  = FaceObj (Make-UV $ox $oy $d $h)
        west  = FaceObj (Make-UV $ox $oy $d $h)
        up    = FaceObj (Make-UV $ox $oy $w $d)
        down  = FaceObj (Make-UV $ox $oy $w $d)
    }
}

$els = New-Object System.Collections.ArrayList

# === 1. OCTAGONAL DARK-OAK BRAIDED TWIG RING (z: 14.0..15.5, ONLY 0 & +-45 deg!) ===
# Cardinal segments
[void]$els.Add((Make-Elem "twig_top" @(5.5, 12.5, 14.0) @(10.5, 14.0, 15.5) (BoxFaces @(5.5, 12.5, 14.0) @(10.5, 14.0, 15.5) 0 0)))
[void]$els.Add((Make-Elem "twig_bot" @(5.5, 2.0,  14.0) @(10.5, 3.5,  15.5) (BoxFaces @(5.5, 2.0,  14.0) @(10.5, 3.5,  15.5) 2 2)))
[void]$els.Add((Make-Elem "twig_l"   @(2.0, 5.5,  14.0) @(3.5,  10.5, 15.5) (BoxFaces @(2.0, 5.5,  14.0) @(3.5,  10.5, 15.5) 0 4)))
[void]$els.Add((Make-Elem "twig_r"   @(12.5, 5.5, 14.0) @(14.0, 10.5, 15.5) (BoxFaces @(12.5, 5.5, 14.0) @(14.0, 10.5, 15.5) 2 0)))
# 4 Diagonal segments (+-45 deg Z, slightly recessed -0.008 to prevent z-fighting!)
[void]$els.Add((Make-Elem "twig_nw" @(2.0,  11.0, 14.0) @(7.0,  12.5, 15.5) (BoxFaces @(2.0,  11.0, 14.0) @(7.0,  12.5, 15.5) 4 0) -rot ([ordered]@{ angle = 45;  axis = "z"; origin = @(4.5, 11.75, 14.75) }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "twig_ne" @(9.0,  11.0, 14.0) @(14.0, 12.5, 15.5) (BoxFaces @(9.0,  11.0, 14.0) @(14.0, 12.5, 15.5) 4 2) -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(11.5, 11.75, 14.75) }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "twig_sw" @(2.0,  3.5,  14.0) @(7.0,  5.0,  15.5) (BoxFaces @(2.0,  3.5,  14.0) @(7.0,  5.0,  15.5) 6 0) -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(4.5, 4.25, 14.75) }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "twig_se" @(9.0,  3.5,  14.0) @(14.0, 5.0,  15.5) (BoxFaces @(9.0,  3.5,  14.0) @(14.0, 5.0,  15.5) 6 2) -rot ([ordered]@{ angle = 45;  axis = "z"; origin = @(11.5, 4.25, 14.75) }) -inflate (-0.008)))

# === 2. BRUSHED SILVER WARD BANDS + GLOWING RUNE PIPS (light_emission: 10) ===
# Top band
[void]$els.Add((Make-Elem "band_top" @(7.5, 12.5, 13.5) @(8.5, 14.0, 15.5) (BoxFaces @(7.5, 12.5, 13.5) @(8.5, 14.0, 15.5) 28 0)))
[void]$els.Add((Make-Elem "rune_top" @(7.5, 13.0, 13.0) @(8.5, 13.5, 13.5) (BoxFaces @(7.5, 13.0, 13.0) @(8.5, 13.5, 13.5) 4 48) -light 10 -inflate (-0.008)))
# Left band
[void]$els.Add((Make-Elem "band_l"   @(2.0, 7.5, 13.5)  @(3.5, 8.5, 15.5)  (BoxFaces @(2.0, 7.5, 13.5)  @(3.5, 8.5, 15.5)  30 2)))
[void]$els.Add((Make-Elem "rune_l"   @(2.5, 7.5, 13.0)  @(3.0, 8.5, 13.5)  (BoxFaces @(2.5, 7.5, 13.0)  @(3.0, 8.5, 13.5)  4 48) -light 10 -inflate (-0.008)))
# Right band
[void]$els.Add((Make-Elem "band_r"   @(12.5, 7.5, 13.5) @(14.0, 8.5, 15.5) (BoxFaces @(12.5, 7.5, 13.5) @(14.0, 8.5, 15.5) 32 4)))
[void]$els.Add((Make-Elem "rune_r"   @(13.0, 7.5, 13.0) @(13.5, 8.5, 13.5) (BoxFaces @(13.0, 7.5, 13.0) @(13.5, 8.5, 13.5) 4 48) -light 10 -inflate (-0.008)))
# Diagonal silver collar clamps
[void]$els.Add((Make-Elem "band_nw"  @(4.0, 11.0, 13.5) @(5.0, 12.5, 15.5) (BoxFaces @(4.0, 11.0, 13.5) @(5.0, 12.5, 15.5) 28 4) -rot ([ordered]@{ angle = 45;  axis = "z"; origin = @(4.5, 11.75, 14.5) }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "band_ne"  @(11.0, 11.0, 13.5) @(12.0, 12.5, 15.5) (BoxFaces @(11.0, 11.0, 13.5) @(12.0, 12.5, 15.5) 28 4) -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(11.5, 11.75, 14.5) }) -inflate (-0.008)))

# === 3. FORGED DARK-IRON HANGING NAIL (diamond head anchored into z=16 wall!) ===
[void]$els.Add((Make-Elem "nail_shaft" @(7.5, 14.5, 14.5) @(8.5, 15.5, 16.0) (BoxFaces @(7.5, 14.5, 14.5) @(8.5, 15.5, 16.0) 52 0)))
[void]$els.Add((Make-Elem "nail_head"  @(7.25, 14.0, 14.0) @(8.75, 15.5, 14.5) (BoxFaces @(7.25, 14.0, 14.0) @(8.75, 15.5, 14.5) 54 2) -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(8.0, 14.75, 14.25) })))

# === 4. LAYERED PURPLE WOLFSBANE BLOSSOM CLUSTERS & SAGE LEAVES ===
# Helper to place a sculpted hooded blossom cluster + leaf at (cx, cy)
function Add-WolfsbaneCluster([string]$tag, [double]$cx, [double]$cy, [double]$ang) {
    $rot = if ($ang -ne 0) { [ordered]@{ angle = $ang; axis = "z"; origin = @($cx, $cy, 13.75) } } else { $null }
    # Dark sage leaf backing protruding diagonally
    [void]$els.Add((Make-Elem "${tag}_leaf1" @(($cx - 2.0), ($cy - 0.5), 13.5) @(($cx + 0.5), ($cy + 0.5), 14.0) (BoxFaces @(($cx - 2.0), ($cy - 0.5), 13.5) @(($cx + 0.5), ($cy + 0.5), 14.0) 28 20) -rot $rot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "${tag}_leaf2" @(($cx - 0.5), ($cy - 1.5), 13.5) @(($cx + 1.5), ($cy - 0.5), 14.0) (BoxFaces @(($cx - 0.5), ($cy - 1.5), 13.5) @(($cx + 1.5), ($cy - 0.5), 14.0) 32 24) -rot $rot -inflate (-0.008)))
    # Sculpted triple-petal purple wolfsbane hood
    [void]$els.Add((Make-Elem "${tag}_bloom_main" @(($cx - 1.0), ($cy - 0.5), 13.0) @(($cx + 1.0), ($cy + 1.0), 14.0) (BoxFaces @(($cx - 1.0), ($cy - 0.5), 13.0) @(($cx + 1.0), ($cy + 1.0), 14.0) 0 20) -rot $rot))
    [void]$els.Add((Make-Elem "${tag}_bloom_top"  @(($cx - 0.5), ($cy + 0.5), 13.0) @(($cx + 0.5), ($cy + 2.0), 13.5) (BoxFaces @(($cx - 0.5), ($cy + 0.5), 13.0) @(($cx + 0.5), ($cy + 2.0), 13.5) 4 22) -rot $rot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "${tag}_bloom_side" @(($cx + 0.5), ($cy - 1.0), 13.0) @(($cx + 1.5), ($cy + 0.5), 13.5) (BoxFaces @(($cx + 0.5), ($cy - 1.0), 13.0) @(($cx + 1.5), ($cy + 0.5), 13.5) 8 24) -rot $rot -inflate (-0.008)))
}

Add-WolfsbaneCluster "cl_nw" 4.5  11.5 -22.5
Add-WolfsbaneCluster "cl_ne" 11.5 11.5 22.5
Add-WolfsbaneCluster "cl_sw" 4.0  4.5  -45
Add-WolfsbaneCluster "cl_se" 12.0 4.5  45
# Glowing rune pips tucked neatly on diagonal silver collar bands!
[void]$els.Add((Make-Elem "rune_nw" @(4.25, 11.5, 13.0) @(4.75, 12.0, 13.5) (BoxFaces @(4.25, 11.5, 13.0) @(4.75, 12.0, 13.5) 4 48) -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(4.5, 11.75, 13.25) }) -light 10 -inflate (-0.008)))
[void]$els.Add((Make-Elem "rune_ne" @(11.25, 11.5, 13.0) @(11.75, 12.0, 13.5) (BoxFaces @(11.25, 11.5, 13.0) @(11.75, 12.0, 13.5) 4 48) -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(11.5, 11.75, 13.25) }) -light 10 -inflate (-0.008)))

# === 5. WOVEN RIBBON BOW + GLOWING WARD RUNE PENDANT (bottom center) ===
[void]$els.Add((Make-Elem "bow_knot"       @(7.5, 2.0, 13.0) @(8.5, 3.5, 14.0) (BoxFaces @(7.5, 2.0, 13.0) @(8.5, 3.5, 14.0) 56 20)))
[void]$els.Add((Make-Elem "bow_loop_l"     @(5.5, 2.5, 13.5) @(7.5, 3.5, 14.0) (BoxFaces @(5.5, 2.5, 13.5) @(7.5, 3.5, 14.0) 58 22) -rot ([ordered]@{ angle = 22.5;  axis = "z"; origin = @(7.5, 3.0, 13.75) }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "bow_loop_r"     @(8.5, 2.5, 13.5) @(10.5, 3.5, 14.0) (BoxFaces @(8.5, 2.5, 13.5) @(10.5, 3.5, 14.0) 58 22) -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(8.5, 3.0, 13.75) }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "bow_tail_l"     @(6.5, 0.5, 13.5) @(7.5, 2.5, 14.0) (BoxFaces @(6.5, 0.5, 13.5) @(7.5, 2.5, 14.0) 60 24) -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(7.0, 2.0, 13.75) }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "bow_tail_r"     @(8.5, 0.5, 13.5) @(9.5, 2.5, 14.0) (BoxFaces @(8.5, 0.5, 13.5) @(9.5, 2.5, 14.0) 60 24) -rot ([ordered]@{ angle = 22.5;  axis = "z"; origin = @(9.0, 2.0, 13.75) }) -inflate (-0.008)))
# Silver-framed glowing protective ward rune pendant hanging at bottom!
[void]$els.Add((Make-Elem "pendant_frame"  @(7.0, 0.5, 13.0) @(9.0, 2.0, 13.5) (BoxFaces @(7.0, 0.5, 13.0) @(9.0, 2.0, 13.5) 28 0) -inflate (-0.008)))
[void]$els.Add((Make-Elem "pendant_rune"   @(7.5, 0.5, 12.5) @(8.5, 2.0, 13.0) (BoxFaces @(7.5, 0.5, 12.5) @(8.5, 2.0, 13.0) 8 48) -light 10 -inflate (-0.008)))

$model = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{
        "0" = "tomyen:block/wolfsbane_ward_atlas"
        "particle" = "tomyen:block/wolfsbane_ward_atlas"
    }
    elements = @($els)
    display = [ordered]@{
        gui                  = [ordered]@{ rotation = @(30, 180, 0); translation = @(0, 0, -4);  scale = @(0.75, 0.75, 0.75) }
        ground               = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 3, -3);  scale = @(0.35, 0.35, 0.35) }
        fixed                = [ordered]@{ rotation = @(0, 180, 0);  translation = @(0, 0, -5);  scale = @(0.75, 0.75, 0.75) }
        thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0);  translation = @(0, 2.5, -2);scale = @(0.4, 0.4, 0.4) }
        firstperson_righthand= [ordered]@{ rotation = @(0, 180, 0);  translation = @(0, 2, -2);  scale = @(0.45, 0.45, 0.45) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 180, 0);  translation = @(0, 2, -2);  scale = @(0.45, 0.45, 0.45) }
    }
}

Audit-Model $model "wolfsbane_ward"
$outJson = Join-Path $ModOutDir "wolfsbane_ward.json"
[System.IO.File]::WriteAllText($outJson, ($model | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "Wrote $outJson" -ForegroundColor Cyan
