# ==============================================================================
# TOMYEN 3D Model Builder: soul_cache (Mojang Jappa 128x128 Atlas, 2.0 px/vox)
# Matches concept: docs/art-overhaul/concepts/models/soul_cache.jpg
# Facing: NORTH (-Z front). Hitbox: box(1,0,2,15,2,14)|box(2,2,3,14,10,13)...
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$root = "C:\Users\unima\github\TOMYEN"
$texDir = "$root\src\main\resources\assets\tomyen\textures\block"
$modDir = "$root\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $texDir, $modDir | Out-Null

# Cohesive Mojang Jappa palettes matching concept art
$PAL_SLATE   = @("#28303b", "#394452", "#4e5c6e", "#69798f", "#8a9cb3")
$PAL_SLATE_D = @("#1f252e", "#2e3744", "#404c5c", "#56667a", "#72849b")
$PAL_BRASS   = @("#4d3a18", "#755a26", "#a3813a", "#c9a653", "#e8cb7b")
$PAL_BONE    = @("#5c5649", "#857d6b", "#ada590", "#cfc8b4", "#ede7d5")
$PAL_GLASS   = @("#0b4d52", "#148787", "#2ac4ba", "#70f0e0", "#d4fff8")

$atlas = New-Atlas 128 128

# (0,0, 48x32) Weathered slate masonry bricks (body & lid)
Paint-JappaPlate $atlas 0 0 48 32 $PAL_SLATE -seed 17 -aoBottom $true -aoTop $true -diagSheen $false -softBevel $true
# Carve subtle ashlar masonry brick lines
$sDark = HexColor $PAL_SLATE[0]
$sHi   = HexColor $PAL_SLATE[3]
for ($row = 0; $row -lt 32; $row += 4) {
    for ($col = 0; $col -lt 48; $col++) {
        Set-Px $atlas $col $row $sDark
        if ($row + 1 -lt 32) { Set-Px $atlas $col ($row + 1) $sHi }
    }
    $offset = if ((($row / 4) % 2) -eq 0) { 0 } else { 4 }
    for ($col = $offset; $col -lt 48; $col += 8) {
        for ($dy = 0; $dy -lt 4; $dy++) {
            Set-Px $atlas $col ($row + $dy) $sDark
        }
    }
}

# (48,0, 32x32) Dark slate plinth / trim
Paint-JappaPlate $atlas 48 0 32 32 $PAL_SLATE_D -seed 29 -aoBottom $true -softBevel $true -diagSheen $false

# (80,0, 48x16) Tarnished brass with subtle verdigris patina
Paint-JappaPlate $atlas 80 0 48 16 $PAL_BRASS -seed 41 -verdigris $true -diagSheen $true -softBevel $true

# (80,16, 48x12) Riveted brass strap band (for horizontal straps & lid ridge)
Paint-JappaPlate $atlas 80 16 48 12 $PAL_BRASS -seed 53 -rivets $true -verdigris $true -softBevel $true

# (0,36, 24x16) Pale bone plate (crossed bones, skull sides, jaw)
Paint-JappaPlate $atlas 0 36 24 16 $PAL_BONE -seed 67 -diagSheen $false -softBevel $true

# (28,36, 8x10) Front sculpted Skull Face cutout (4.0 x 5.0 voxels = 8x10 px)
$bCols = @($PAL_BONE | ForEach-Object { HexColor $_ })
$cVoid = HexColor "#151a22"
$skullFace = @(
    ".134321.",
    "13444321",
    "13433421",
    "12003001",
    "12003001",
    ".123021.",
    ".122221.",
    "..1010..",
    "..1010..",
    "...11..."
)
for ($sy = 0; $sy -lt 10; $sy++) {
    $line = $skullFace[$sy]
    for ($sx = 0; $sx -lt 8; $sx++) {
        $ch = $line[$sx]
        if ($ch -eq '.') { continue }
        $col = switch ($ch) {
            '0' { $cVoid }
            '1' { $bCols[1] }
            '2' { $bCols[2] }
            '3' { $bCols[3] }
            '4' { $bCols[4] }
        }
        Set-Px $atlas (28 + $sx) (36 + $sy) $col
    }
}

# (40,36, 8x12) Glowing Soul-Teal Spirit Glass Core (4.0 x 6.0 vox = 8x12 px)
Paint-GlowCore $atlas 40 36 8 12 $PAL_GLASS
# Subtle vertical inner shimmer + dark bevel edge
$gHi = HexColor "#e0fff9"
$gMid = HexColor "#70f0e0"
$gBar = HexColor "#2c383d"
for ($j = 1; $j -lt 11; $j++) {
    if ($j -ge 3 -and $j -le 8) { Set-Px $atlas 43 (36 + $j) $gHi; Set-Px $atlas 44 (36 + $j) $gMid }
}
# Delicate brass-tinted vertical glass mullion lines
for ($j = 0; $j -lt 12; $j++) {
    Set-Px $atlas 40 (36 + $j) (HexColor "#755a26")
    Set-Px $atlas 47 (36 + $j) (HexColor "#755a26")
}

# (52,36, 24x4) Glowing Soul-Rune Seam Strip (for under-lid glowing dashed slits)
$cSeamBg = HexColor "#1b2229"
$cSeamLo = HexColor "#148787"
$cSeamHi = HexColor "#70f0e0"
for ($j = 0; $j -lt 4; $j++) {
    for ($i = 0; $i -lt 24; $i++) {
        $col = $cSeamBg
        if (($j -eq 1 -or $j -eq 2) -and (($i % 4) -eq 1 -or ($i % 4) -eq 2)) {
            $col = if (($i + $j) % 3 -eq 0) { $cSeamHi } else { $cSeamLo }
        }
        Set-Px $atlas (52 + $i) (36 + $j) $col
    }
}

# (80,32, 30x16) Clean brass trim (wide enough for 13-voxel plinth & 12-voxel straps!)
Paint-JappaPlate $atlas 80 32 30 16 $PAL_BRASS -seed 79 -softBevel $true -verdigris $false

# (112,32, 8x8) Glowing cyan gem tip for finials (isolated from brass strip!)
Paint-GlowCore $atlas 112 32 8 8 @("#148794", "#28c2c7", "#6ef2eb", "#c7fffc", "#ffffff")

# (0,56, 32x16) Dark weathered lid slate with bevels
Paint-JappaPlate $atlas 0 56 32 16 $PAL_SLATE -seed 91 -aoTop $false -aoBottom $true -softBevel $true

$atlas.Save("$texDir\soul_cache_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()

# --- UV Helpers ---
function SlateFace([int]$w,$h,[int]$ox=0,[int]$oy=0) { return FaceObj (Make-UV $ox $oy $w $h) }
function DarkFace([int]$w,$h,[int]$ox=48,[int]$oy=0) { return FaceObj (Make-UV $ox $oy $w $h) }
function BrassFace([int]$w,$h,[int]$ox=80,[int]$oy=0) { return FaceObj (Make-UV $ox $oy $w $h) }
function StrapFace([int]$w,$h,[int]$ox=80,[int]$oy=16) { return FaceObj (Make-UV $ox $oy $w $h) }
function BoneFace([int]$w,$h,[int]$ox=0,[int]$oy=36) { return FaceObj (Make-UV $ox $oy $w $h) }
function GemFace([int]$w,$h) { return FaceObj (Make-UV 112 32 $w $h) }

function BoxFaces($fx, $fy, $fz, $fn) {
    $wp = [int][Math]::Round($fx * 2)
    $hp = [int][Math]::Round($fy * 2)
    $dp = [int][Math]::Round($fz * 2)
    return [ordered]@{
        north = & $fn $wp $hp
        south = & $fn $wp $hp
        east  = & $fn $dp $hp
        west  = & $fn $dp $hp
        up    = & $fn $wp $dp
        down  = & $fn $wp $dp
    }
}

$elems = New-Object System.Collections.ArrayList

# 1. Stepped slate plinth base + 4 chunky corner feet + brass trim belt (no overlap!)
[void]$elems.Add((Make-Elem "plinth_core" @(1.5, 0.5, 2.5) @(14.5, 1.5, 13.5) (BoxFaces 13.0 1.0 11.0 { param($w,$h) DarkFace $w $h })))
[void]$elems.Add((Make-Elem "plinth_brass" @(1.5, 1.5, 2.5) @(14.5, 2.0, 13.5) (BoxFaces 13.0 0.5 11.0 { param($w,$h) BrassFace $w $h 80 32 })))
[void]$elems.Add((Make-Elem "plinth_lip" @(2.0, 2.0, 3.0) @(14.0, 2.5, 13.0) (BoxFaces 12.0 0.5 10.0 { param($w,$h) DarkFace $w $h })))

# Four projecting stone corner feet resting flush at y=0
[void]$elems.Add((Make-Elem "foot_nw" @(1.0, 0.0, 2.0) @(3.0, 1.5, 4.0) (BoxFaces 2.0 1.5 2.0 { param($w,$h) SlateFace $w $h })))
[void]$elems.Add((Make-Elem "foot_ne" @(13.0, 0.0, 2.0) @(15.0, 1.5, 4.0) (BoxFaces 2.0 1.5 2.0 { param($w,$h) SlateFace $w $h })))
[void]$elems.Add((Make-Elem "foot_sw" @(1.0, 0.0, 12.0) @(3.0, 1.5, 14.0) (BoxFaces 2.0 1.5 2.0 { param($w,$h) SlateFace $w $h })))
[void]$elems.Add((Make-Elem "foot_se" @(13.0, 0.0, 12.0) @(15.0, 1.5, 14.0) (BoxFaces 2.0 1.5 2.0 { param($w,$h) SlateFace $w $h })))

# 2. Main slate masonry reliquary body
[void]$elems.Add((Make-Elem "chest_body" @(2.5, 2.5, 3.5) @(13.5, 8.5, 12.5) (BoxFaces 11.0 6.0 9.0 { param($w,$h) SlateFace $w $h })))

# 3. Heavy tarnished-brass corner posts + angled bottom buttress gussets (+-22.5 deg leaning INWARD!)
[void]$elems.Add((Make-Elem "post_nw" @(2.0, 2.5, 3.0) @(3.5, 9.5, 4.5) (BoxFaces 1.5 7.0 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -inflate 0.03))
[void]$elems.Add((Make-Elem "post_ne" @(12.5, 2.5, 3.0) @(14.0, 9.5, 4.5) (BoxFaces 1.5 7.0 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -inflate 0.03))
[void]$elems.Add((Make-Elem "post_sw" @(2.0, 2.5, 11.5) @(3.5, 9.5, 13.0) (BoxFaces 1.5 7.0 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -inflate 0.03))
[void]$elems.Add((Make-Elem "post_se" @(12.5, 2.5, 11.5) @(14.0, 9.5, 13.0) (BoxFaces 1.5 7.0 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -inflate 0.03))

# Angled flared corner brass buttress ribs leaning INWARD from plinth to post (y=2..4.5)
[void]$elems.Add((Make-Elem "rib_nw" @(1.5, 2.0, 3.0) @(2.5, 4.5, 4.5) (BoxFaces 1.0 2.5 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -rot ([ordered]@{ origin=@(1.5,2.0,3.75); axis="z"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "rib_ne" @(13.5, 2.0, 3.0) @(14.5, 4.5, 4.5) (BoxFaces 1.0 2.5 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -rot ([ordered]@{ origin=@(14.5,2.0,3.75); axis="z"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "rib_sw" @(1.5, 2.0, 11.5) @(2.5, 4.5, 13.0) (BoxFaces 1.0 2.5 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -rot ([ordered]@{ origin=@(1.5,2.0,12.25); axis="z"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "rib_se" @(13.5, 2.0, 11.5) @(14.5, 4.5, 13.0) (BoxFaces 1.0 2.5 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -rot ([ordered]@{ origin=@(14.5,2.0,12.25); axis="z"; angle=22.5 }) -inflate (-0.008)))

# Two horizontal riveted brass straps wrapping sides & back + front flanks (cleanly tucked between posts)
[void]$elems.Add((Make-Elem "strap_low" @(2.0, 3.5, 3.0) @(14.0, 4.5, 13.0) (BoxFaces 12.0 1.0 10.0 { param($w,$h) BrassFace $w $h 80 32 }) -inflate (-0.015)))
[void]$elems.Add((Make-Elem "strap_hi" @(2.0, 6.5, 3.0) @(14.0, 7.5, 13.0) (BoxFaces 12.0 1.0 10.0 { param($w,$h) BrassFace $w $h 80 32 }) -inflate (-0.015)))

# 4. Glowing Soul-Rune Seam Band beneath the lid overhang (light_emission: 12)
$seamFaces = [ordered]@{
    north = FaceObj (Make-UV 52 36 22 2)
    south = FaceObj (Make-UV 52 36 22 2)
    east  = FaceObj (Make-UV 52 36 18 2)
    west  = FaceObj (Make-UV 52 36 18 2)
}
$seamEl = Make-Elem "soul_seam" @(2.5, 8.5, 3.5) @(13.5, 9.5, 12.5) $seamFaces -light 12 -inflate 0.01
$seamEl["shade"] = $false
[void]$elems.Add($seamEl)

# 5. Front Glowing Soul-Teal Spirit Glass Core Window (facing North -Z) + brass frame & cage bar
[void]$elems.Add((Make-Elem "win_frame_l" @(5.5, 2.5, 2.5) @(6.0, 8.5, 3.5) (BoxFaces 0.5 6.0 1.0 { param($w,$h) BrassFace $w $h 80 32 })))
[void]$elems.Add((Make-Elem "win_frame_r" @(10.0, 2.5, 2.5) @(10.5, 8.5, 3.5) (BoxFaces 0.5 6.0 1.0 { param($w,$h) BrassFace $w $h 80 32 })))
[void]$elems.Add((Make-Elem "win_frame_b" @(5.5, 2.5, 2.5) @(10.5, 3.0, 3.5) (BoxFaces 5.0 0.5 1.0 { param($w,$h) BrassFace $w $h 80 32 })))
[void]$elems.Add((Make-Elem "win_frame_t" @(5.5, 8.0, 2.5) @(10.5, 8.5, 3.5) (BoxFaces 5.0 0.5 1.0 { param($w,$h) BrassFace $w $h 80 32 })))

$glassFaces = [ordered]@{ north = FaceObj (Make-UV 40 36 8 10) }
$glassEl = Make-Elem "spirit_glass_core" @(6.0, 3.0, 3.0) @(10.0, 8.0, 3.5) $glassFaces -light 12
$glassEl["shade"] = $false
[void]$elems.Add($glassEl)

# Delicate brass cage bars across the glowing glass core
[void]$elems.Add((Make-Elem "win_bar_l" @(7.0, 3.0, 2.5) @(7.5, 8.0, 3.0) (BoxFaces 0.5 5.0 0.5 { param($w,$h) BrassFace $w $h 80 32 }) -inflate (-0.06)))
[void]$elems.Add((Make-Elem "win_bar_r" @(8.5, 3.0, 2.5) @(9.0, 8.0, 3.0) (BoxFaces 0.5 5.0 0.5 { param($w,$h) BrassFace $w $h 80 32 }) -inflate (-0.06)))

# Back decorative brass lockplate matching the silhouette from behind
[void]$elems.Add((Make-Elem "back_plate" @(6.5, 4.5, 12.5) @(9.5, 7.5, 13.5) (BoxFaces 3.0 3.0 1.0 { param($w,$h) BrassFace $w $h 80 16 })))

# 6. Overhanging sculpted arched slate lid + central brass ridge crest
[void]$elems.Add((Make-Elem "lid_cornice" @(1.5, 9.5, 2.5) @(14.5, 10.5, 13.5) (BoxFaces 13.0 1.0 11.0 { param($w,$h) DarkFace $w $h })))
[void]$elems.Add((Make-Elem "lid_mid" @(2.0, 10.5, 3.0) @(14.0, 12.0, 13.0) (BoxFaces 12.0 1.5 10.0 { param($w,$h) SlateFace $w $h 0 56 })))
[void]$elems.Add((Make-Elem "lid_arch" @(2.5, 12.0, 4.5) @(13.5, 13.5, 11.5) (BoxFaces 11.0 1.5 7.0 { param($w,$h) SlateFace $w $h 0 56 })))
# Angled sloped lid eaves (+-22.5 deg along X!)
[void]$elems.Add((Make-Elem "lid_slope_n" @(2.5, 11.5, 3.0) @(13.5, 12.5, 5.5) (BoxFaces 11.0 1.0 2.5 { param($w,$h) SlateFace $w $h }) -rot ([ordered]@{ origin=@(8,12.5,5.5); axis="x"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "lid_slope_s" @(2.5, 11.5, 10.5) @(13.5, 12.5, 13.0) (BoxFaces 11.0 1.0 2.5 { param($w,$h) SlateFace $w $h }) -rot ([ordered]@{ origin=@(8,12.5,10.5); axis="x"; angle=-22.5 }) -inflate (-0.008)))

# Central tarnished-brass ridge strap proudly proud over the arched lid (zero z-fight!)
[void]$elems.Add((Make-Elem "ridge_brass_top" @(7.0, 13.5, 4.0) @(9.0, 14.0, 12.0) (BoxFaces 2.0 0.5 8.0 { param($w,$h) BrassFace $w $h 80 32 }) -inflate 0.02))
[void]$elems.Add((Make-Elem "ridge_brass_n" @(7.0, 10.5, 2.5) @(9.0, 13.5, 4.0) (BoxFaces 2.0 3.0 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -rot ([ordered]@{ origin=@(8,13.5,4.0); axis="x"; angle=22.5 }) -inflate 0.02))
[void]$elems.Add((Make-Elem "ridge_brass_s" @(7.0, 10.5, 12.0) @(9.0, 13.5, 13.5) (BoxFaces 2.0 3.0 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -rot ([ordered]@{ origin=@(8,13.5,12.0); axis="x"; angle=-22.5 }) -inflate 0.02))

# 7. Four corner tarnished-brass reliquary finials cleanly outside lid_mid (zero z-fight!)
foreach ($f in @(@(1.5,2.5,"nw"), @(13.0,2.5,"ne"), @(1.5,12.0,"sw"), @(13.0,12.0,"se"))) {
    $fx = $f[0]; $fz = $f[1]; $tag = $f[2]
    [void]$elems.Add((Make-Elem "finial_base_$tag" @($fx, 10.5, $fz) @(($fx+1.5), 12.0, ($fz+1.5)) (BoxFaces 1.5 1.5 1.5 { param($w,$h) BrassFace $w $h 80 32 }) -inflate 0.02))
    [void]$elems.Add((Make-Elem "finial_stem_$tag" @(($fx+0.5), 12.0, ($fz+0.5)) @(($fx+1.0), 13.5, ($fz+1.0)) (BoxFaces 0.5 1.5 0.5 { param($w,$h) BrassFace $w $h 80 32 })))
    $gem = Make-Elem "finial_gem_$tag" @(($fx+0.5), 13.5, ($fz+0.5)) @(($fx+1.0), 14.5, ($fz+1.0)) (BoxFaces 0.5 1.0 0.5 { param($w,$h) GemFace $w $h }) -light 12
    $gem["shade"] = $false
    [void]$elems.Add($gem)
}

# 8. Ornate Carved Bone Skull & Crossbones Clasp on the Front (-Z) Overhang
$skullFaces = [ordered]@{
    north = FaceObj (Make-UV 28 36 8 10)
    south = BoneFace 8 10
    east  = BoneFace 2 10
    west  = BoneFace 2 10
    up    = BoneFace 8 2
    down  = BoneFace 8 2
}
[void]$elems.Add((Make-Elem "clasp_skull" @(6.0, 7.5, 1.5) @(10.0, 12.5, 2.5) $skullFaces))
# Crossed bones behind jaw (+-45 deg around Z!)
[void]$elems.Add((Make-Elem "crossbone_a" @(5.0, 7.5, 2.0) @(11.0, 8.5, 2.5) (BoxFaces 6.0 1.0 0.5 { param($w,$h) BoneFace $w $h }) -rot ([ordered]@{ origin=@(8,8.0,2.25); axis="z"; angle=45 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "crossbone_b" @(5.0, 7.5, 2.0) @(11.0, 8.5, 2.5) (BoxFaces 6.0 1.0 0.5 { param($w,$h) BoneFace $w $h }) -rot ([ordered]@{ origin=@(8,8.0,2.25); axis="z"; angle=-45 }) -inflate (-0.008)))

$model = [ordered]@{
    parent = "minecraft:block/block"
    textures = [ordered]@{
        "0" = "tomyen:block/soul_cache_atlas"
        particle = "tomyen:block/soul_cache_atlas"
    }
    elements = @($elems)
}

Audit-Model $model "soul_cache"
$json = $model | ConvertTo-Json -Depth 10
[System.IO.File]::WriteAllText("$modDir\soul_cache.json", $json)
Write-Host "Wrote $modDir\soul_cache.json and $texDir\soul_cache_atlas.png"
