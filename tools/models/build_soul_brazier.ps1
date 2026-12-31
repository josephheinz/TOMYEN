# ==============================================================================
# TOMYEN 3D Model Builder: soul_brazier (Mojang Jappa 128x128 Atlas, 2.0 px/vox)
# Matches concept: docs/art-overhaul/concepts/models/soul_brazier.jpg
# Hitbox: box(2,0,2,14,6,14) | box(1,6,1,15,12,15) | light_emission: 14
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$root = "C:\Users\unima\github\TOMYEN"
$texDir = "$root\src\main\resources\assets\tomyen\textures\block"
$modDir = "$root\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $texDir, $modDir | Out-Null

# Cohesive Mojang Jappa palettes matching concept art
$PAL_IRON   = @("#1f222a", "#303440", "#454a5a", "#5c6375", "#768096")
$PAL_IRON_L = @("#2c303b", "#404656", "#586073", "#737c91", "#919bb3")
$PAL_BRASS  = @("#4d3918", "#755825", "#a17d37", "#c9a351", "#e6c675")
$PAL_BONE   = @("#5c5649", "#857d6b", "#aba38e", "#cdc6b2", "#ebe5d3")
$PAL_CHAR   = @("#10141a", "#192129", "#24303a", "#31424f", "#3f5563")
$PAL_SOUL   = @("#0b4f5c", "#148794", "#28c2c7", "#6ef2eb", "#dbffff")

$atlas = New-Atlas 128 128

# --- Region Map on 128x128 Atlas (2.000 px/voxel) ---
# (0,0, 48x32)   : Iron dark forged plates (legs, ring, under-bowl, interior)
Paint-JappaPlate $atlas 0 0 48 32 $PAL_IRON -seed 11 -rivets $false -diagSheen $true -softBevel $true
# (48,0, 32x32)  : Iron light beveled (feet, ring struts, rim caps)
Paint-JappaPlate $atlas 48 0 32 32 $PAL_IRON_L -seed 22 -rivets $true -diagSheen $true -softBevel $true
# (80,0, 48x16)  : Tarnished brass trim & horns (with subtle patina specks)
Paint-JappaPlate $atlas 80 0 48 16 $PAL_BRASS -seed 33 -verdigris $true -diagSheen $true -softBevel $true
# (80,16, 24x24) : Bone skull & relief tiles
Paint-JappaPlate $atlas 80 16 24 24 $PAL_BONE -seed 44 -diagSheen $false -softBevel $true

# Dedicated Soul-Rune Basin Wall panels (0,32, 64x16 -> four 16x16 tiles, we use 15x9 etc.)
# Each main flared basin wall face is 7.0x4.5 voxels = 14x9 px! Let's paint 2 distinct rune panels + 2 corner rune panels
# Panel A (0,36, 14x9): Outer flared wall with carved glowing cyan runes flanking center
Paint-JappaPlate $atlas 0 36 14 9 $PAL_IRON -seed 61 -aoBottom $true -aoTop $true -softBevel $true
$cRuneD = HexColor "#148794"
$cRuneM = HexColor "#28c2c7"
$cRuneH = HexColor "#6ef2eb"
$cVoid  = HexColor "#141820"
# Left rune glyph
Set-Px $atlas 1 40 $cRuneM; Set-Px $atlas 2 40 $cRuneH; Set-Px $atlas 2 41 $cRuneM; Set-Px $atlas 2 42 $cRuneD; Set-Px $atlas 1 42 $cRuneM
Set-Px $atlas 3 41 $cRuneD; Set-Px $atlas 3 43 $cRuneM
# Right rune glyph
Set-Px $atlas 11 40 $cRuneM; Set-Px $atlas 12 40 $cRuneH; Set-Px $atlas 11 41 $cRuneM; Set-Px $atlas 11 42 $cRuneD; Set-Px $atlas 12 42 $cRuneM
Set-Px $atlas 10 41 $cRuneD; Set-Px $atlas 10 43 $cRuneM

# Panel B (16,36, 8x9): Corner flared bevel wall with glowing cyan rune (4.0x4.5 vox = 8x9 px)
Paint-JappaPlate $atlas 16 36 8 9 $PAL_IRON -seed 72 -aoBottom $true -aoTop $true -softBevel $true
Set-Px $atlas 18 38 $cRuneD; Set-Px $atlas 19 38 $cRuneH; Set-Px $atlas 20 38 $cRuneM
Set-Px $atlas 19 39 $cRuneM; Set-Px $atlas 18 40 $cRuneH; Set-Px $atlas 20 40 $cRuneD
Set-Px $atlas 19 41 $cRuneM; Set-Px $atlas 20 42 $cRuneH; Set-Px $atlas 18 42 $cRuneD
Set-Px $atlas 19 43 $cRuneD

# Glowing Rune Strip (32,36, 16x16) for emissive rune inlays if needed
Paint-GlowCore $atlas 32 36 16 16 $PAL_SOUL

# Dedicated Skull Face (80,40, 8x8 -> 4.0x4.0 voxels = 8x8 px, cutout silhouette)
# Leave outer bottom corners transparent for sculpted skull jaw!
$boneCols = @($PAL_BONE | ForEach-Object { HexColor $_ })
$skullMask = @(
    ".134321.",
    "13444321",
    "13433421",
    "12002001",
    "12003001",
    ".123021.",
    "..1232..",
    "..1010.."
)
for ($sy = 0; $sy -lt 8; $sy++) {
    $row = $skullMask[$sy]
    for ($sx = 0; $sx -lt 8; $sx++) {
        $ch = $row[$sx]
        if ($ch -eq '.') { continue }
        $col = switch ($ch) {
            '0' { $cVoid }
            '1' { $boneCols[1] }
            '2' { $boneCols[2] }
            '3' { $boneCols[3] }
            '4' { $boneCols[4] }
        }
        Set-Px $atlas (80 + $sx) (40 + $sy) $col
    }
}

# Riveted brass band strip (80,16... already bone; put brass strip at 0,48, 32x6)
Paint-JappaPlate $atlas 0 48 32 6 $PAL_BRASS -seed 88 -rivets $true -verdigris $true -softBevel $true

# Charcoal & glowing soul-coal bed (0,64, 24x24 -> 12x12 vox max)
Paint-JappaPlate $atlas 0 64 24 24 $PAL_CHAR -seed 99 -diagSheen $false -softBevel $false
for ($j = 0; $j -lt 24; $j++) {
    for ($i = 0; $i -lt 24; $i++) {
        $h = Hash2D $i $j 123
        if ($h -gt 0.78) {
            Set-Px $atlas $i (64 + $j) (HexColor $(if ($h -gt 0.90) { "#6ef2eb" } else { "#28c2c7" }))
        } elseif ($h -gt 0.65 -and (($i + $j) % 3 -eq 0)) {
            Set-Px $atlas $i (64 + $j) (HexColor "#148794")
        }
    }
}

# Coal chunk face (28,64, 8x8)
Paint-JappaPlate $atlas 28 64 8 8 $PAL_CHAR -seed 131 -softBevel $true
Set-Px $atlas 30 66 $cRuneM; Set-Px $atlas 31 67 $cRuneH; Set-Px $atlas 33 69 $cRuneM; Set-Px $atlas 32 70 $cRuneD

# Sculpted Cyan Soul-Fire Cutout Sprites (emissive! light_emission: 14)
# Large primary flame sprite (48,64, 16x20 -> 8.0 x 10.0 voxels)
$flameA = @(
    ".......3........",
    "......232.......",
    "......243...2...",
    "..1...342..23...",
    "..21.2343..32...",
    "..23.2443.232...",
    "..33234442342...",
    ".1343345433431..",
    ".2344455544432..",
    ".2445555554442..",
    "124455555554321.",
    "134555555554431.",
    "134555555555431.",
    "134555555555431.",
    ".2455555555542..",
    ".2345555555432..",
    ".1344555554431..",
    "..23445554432...",
    "..12344444321...",
    "...123333321...."
)
# Secondary side/lick flame sprite (68,64, 12x16 -> 6.0 x 8.0 voxels)
$flameB = @(
    ".....2......",
    "....232.....",
    "..1.342..1..",
    "..22343.22..",
    "..33443.32..",
    ".1344542331.",
    ".2345543432.",
    ".2445554432.",
    "124555554421",
    "134555555431",
    ".2455555542.",
    ".2455555542.",
    ".2345555432.",
    "..23455432..",
    "..12344321..",
    "...122221..."
)
$sCols = @($PAL_SOUL | ForEach-Object { HexColor $_ })
$sWhite = HexColor "#f2ffff"
function Paint-Flame($ox, $oy, $rows) {
    for ($ry = 0; $ry -lt $rows.Count; $ry++) {
        $line = $rows[$ry]
        for ($rx = 0; $rx -lt $line.Length; $rx++) {
            $ch = $line[$rx]
            if ($ch -eq '.') { continue }
            $col = switch ($ch) {
                '1' { $sCols[0] }
                '2' { $sCols[1] }
                '3' { $sCols[2] }
                '4' { $sCols[3] }
                '5' { $sCols[4] }
            }
            if ($ch -eq '5' -and $ry -ge ($rows.Count - 8) -and $rx -ge 5 -and $rx -le 10) {
                $col = $sWhite
            }
            Set-Px $atlas ($ox + $rx) ($oy + $ry) $col
        }
    }
}
Paint-Flame 48 64 $flameA
Paint-Flame 68 64 $flameB

# Bright ember core tile (84,64, 8x8)
Paint-GlowCore $atlas 84 64 8 8 @("#148794", "#28c2c7", "#6ef2eb", "#dbffff", "#ffffff")

# Brass ankle strap / detail (96,64, 16x16)
Paint-JappaPlate $atlas 96 64 16 16 $PAL_BRASS -seed 144 -softBevel $true -verdigris $false

# Iron inner ring / rivets (0,96, 32x16)
Paint-JappaPlate $atlas 0 96 32 16 $PAL_IRON -seed 155 -rivets $true -aoBottom $true -softBevel $true

$atlas.Save("$texDir\soul_brazier_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()

# --- UV Helpers ---
function IronFace([int]$wPx, [int]$hPx, [int]$ox = 0, [int]$oy = 0) { return FaceObj (Make-UV $ox $oy $wPx $hPx) }
function IronLFace([int]$wPx, [int]$hPx, [int]$ox = 48, [int]$oy = 0) { return FaceObj (Make-UV $ox $oy $wPx $hPx) }
function BrassFace([int]$wPx, [int]$hPx, [int]$ox = 80, [int]$oy = 0) { return FaceObj (Make-UV $ox $oy $wPx $hPx) }
function BoneFace([int]$wPx, [int]$hPx, [int]$ox = 80, [int]$oy = 16) { return FaceObj (Make-UV $ox $oy $wPx $hPx) }
function CoalFace([int]$wPx, [int]$hPx, [int]$ox = 28, [int]$oy = 64) { return FaceObj (Make-UV $ox $oy $wPx $hPx) }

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

# 1. Four splayed wrought-iron tripod legs (N, S, E, W) at +-22.5 deg + chunky claw feet
# North leg: foot at z=2.0..3.5, tilted +22.5 around x so top leans inward toward z=8
[void]$elems.Add((Make-Elem "leg_n" @(7.0, 0.5, 2.5) @(9.0, 7.5, 4.0) (BoxFaces 2.0 7.0 1.5 { param($w,$h) IronFace $w $h }) -rot ([ordered]@{ origin=@(8,0.5,3.25); axis="x"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "leg_s" @(7.0, 0.5, 12.0) @(9.0, 7.5, 13.5) (BoxFaces 2.0 7.0 1.5 { param($w,$h) IronFace $w $h }) -rot ([ordered]@{ origin=@(8,0.5,12.75); axis="x"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "leg_e" @(12.0, 0.5, 7.0) @(13.5, 7.5, 9.0) (BoxFaces 1.5 7.0 2.0 { param($w,$h) IronFace $w $h }) -rot ([ordered]@{ origin=@(12.75,0.5,8); axis="z"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "leg_w" @(2.5, 0.5, 7.0) @(4.0, 7.5, 9.0) (BoxFaces 1.5 7.0 2.0 { param($w,$h) IronFace $w $h }) -rot ([ordered]@{ origin=@(3.25,0.5,8); axis="z"; angle=-22.5 }) -inflate (-0.008)))

# Chunky clawed feet sitting cleanly at y=0
[void]$elems.Add((Make-Elem "foot_n" @(6.5, 0.0, 1.5) @(9.5, 1.5, 4.0) (BoxFaces 3.0 1.5 2.5 { param($w,$h) IronLFace $w $h })))
[void]$elems.Add((Make-Elem "foot_s" @(6.5, 0.0, 12.0) @(9.5, 1.5, 14.5) (BoxFaces 3.0 1.5 2.5 { param($w,$h) IronLFace $w $h })))
[void]$elems.Add((Make-Elem "foot_e" @(12.0, 0.0, 6.5) @(14.5, 1.5, 9.5) (BoxFaces 2.5 1.5 3.0 { param($w,$h) IronLFace $w $h })))
[void]$elems.Add((Make-Elem "foot_w" @(1.5, 0.0, 6.5) @(4.0, 1.5, 9.5) (BoxFaces 2.5 1.5 3.0 { param($w,$h) IronLFace $w $h })))

# Claw toes slightly projecting outward
[void]$elems.Add((Make-Elem "toe_n" @(7.0, 0.0, 1.0) @(9.0, 1.0, 2.0) (BoxFaces 2.0 1.0 1.0 { param($w,$h) IronFace $w $h })))
[void]$elems.Add((Make-Elem "toe_s" @(7.0, 0.0, 14.0) @(9.0, 1.0, 15.0) (BoxFaces 2.0 1.0 1.0 { param($w,$h) IronFace $w $h })))
[void]$elems.Add((Make-Elem "toe_e" @(14.0, 0.0, 7.0) @(15.0, 1.0, 9.0) (BoxFaces 1.0 1.0 2.0 { param($w,$h) IronFace $w $h })))
[void]$elems.Add((Make-Elem "toe_w" @(1.0, 0.0, 7.0) @(2.0, 1.0, 9.0) (BoxFaces 1.0 1.0 2.0 { param($w,$h) IronFace $w $h })))

# 2. Octagonal riveted iron cross-brace ring at y=3.5..4.5
[void]$elems.Add((Make-Elem "ring_n" @(5.0, 3.5, 3.5) @(11.0, 4.5, 4.5) (BoxFaces 6.0 1.0 1.0 { param($w,$h) IronFace $w $h 0 96 })))
[void]$elems.Add((Make-Elem "ring_s" @(5.0, 3.5, 11.5) @(11.0, 4.5, 12.5) (BoxFaces 6.0 1.0 1.0 { param($w,$h) IronFace $w $h 0 96 })))
[void]$elems.Add((Make-Elem "ring_e" @(11.5, 3.5, 5.0) @(12.5, 4.5, 11.0) (BoxFaces 1.0 1.0 6.0 { param($w,$h) IronFace $w $h 0 96 })))
[void]$elems.Add((Make-Elem "ring_w" @(3.5, 3.5, 5.0) @(4.5, 4.5, 11.0) (BoxFaces 1.0 1.0 6.0 { param($w,$h) IronFace $w $h 0 96 })))
# Diagonal octagonal ring braces (45 deg) - slightly recessed to prevent z-fighting
[void]$elems.Add((Make-Elem "ring_nw" @(3.5, 3.5, 4.5) @(6.5, 4.5, 5.5) (BoxFaces 3.0 1.0 1.0 { param($w,$h) IronLFace $w $h }) -rot ([ordered]@{ origin=@(5.0,4.0,5.0); axis="y"; angle=45 }) -inflate (-0.025)))
[void]$elems.Add((Make-Elem "ring_ne" @(9.5, 3.5, 4.5) @(12.5, 4.5, 5.5) (BoxFaces 3.0 1.0 1.0 { param($w,$h) IronLFace $w $h }) -rot ([ordered]@{ origin=@(11.0,4.0,5.0); axis="y"; angle=-45 }) -inflate (-0.025)))
[void]$elems.Add((Make-Elem "ring_sw" @(3.5, 3.5, 10.5) @(6.5, 4.5, 11.5) (BoxFaces 3.0 1.0 1.0 { param($w,$h) IronLFace $w $h }) -rot ([ordered]@{ origin=@(5.0,4.0,11.0); axis="y"; angle=-45 }) -inflate (-0.025)))
[void]$elems.Add((Make-Elem "ring_se" @(9.5, 3.5, 10.5) @(12.5, 4.5, 11.5) (BoxFaces 3.0 1.0 1.0 { param($w,$h) IronLFace $w $h }) -rot ([ordered]@{ origin=@(11.0,4.0,11.0); axis="y"; angle=45 }) -inflate (-0.025)))

# 3. Basin bottom bowl & lower brass trim collar
[void]$elems.Add((Make-Elem "bowl_base_sq" @(4.5, 5.5, 4.5) @(11.5, 7.0, 11.5) (BoxFaces 7.0 1.5 7.0 { param($w,$h) IronFace $w $h })))
[void]$elems.Add((Make-Elem "bowl_base_dia" @(4.5, 5.5, 4.5) @(11.5, 7.0, 11.5) (BoxFaces 7.0 1.5 7.0 { param($w,$h) IronFace $w $h }) -rot ([ordered]@{ origin=@(8,6.25,8); axis="y"; angle=45 }) -inflate (-0.01)))
# Lower tarnished brass band around base of bowl
[void]$elems.Add((Make-Elem "brass_low_sq" @(4.0, 6.5, 4.0) @(12.0, 7.5, 12.0) (BoxFaces 8.0 1.0 8.0 { param($w,$h) BrassFace $w $h 0 48 })))
[void]$elems.Add((Make-Elem "brass_low_dia" @(4.0, 6.5, 4.0) @(12.0, 7.5, 12.0) (BoxFaces 8.0 1.0 8.0 { param($w,$h) BrassFace $w $h 0 48 }) -rot ([ordered]@{ origin=@(8,7.0,8); axis="y"; angle=45 }) -inflate (-0.01)))

# 4. Flared octagonal angled iron basin walls (+-22.5 deg flare outward!) with rune glyphs
$wallFacesN = [ordered]@{
    north = FaceObj (Make-UV 0 36 14 9)
    south = FaceObj (Make-UV 0 0 14 9)
    east  = FaceObj (Make-UV 0 0 3 9)
    west  = FaceObj (Make-UV 0 0 3 9)
    up    = FaceObj (Make-UV 48 0 14 3)
    down  = FaceObj (Make-UV 0 0 14 3)
}
$wallFacesS = [ordered]@{
    north = FaceObj (Make-UV 0 0 14 9)
    south = FaceObj (Make-UV 0 36 14 9)
    east  = FaceObj (Make-UV 0 0 3 9)
    west  = FaceObj (Make-UV 0 0 3 9)
    up    = FaceObj (Make-UV 48 0 14 3)
    down  = FaceObj (Make-UV 0 0 14 3)
}
$wallFacesE = [ordered]@{
    north = FaceObj (Make-UV 0 0 3 9)
    south = FaceObj (Make-UV 0 0 3 9)
    east  = FaceObj (Make-UV 0 36 14 9)
    west  = FaceObj (Make-UV 0 0 14 9)
    up    = FaceObj (Make-UV 48 0 3 14)
    down  = FaceObj (Make-UV 0 0 3 14)
}
$wallFacesW = [ordered]@{
    north = FaceObj (Make-UV 0 0 3 9)
    south = FaceObj (Make-UV 0 0 3 9)
    east  = FaceObj (Make-UV 0 0 14 9)
    west  = FaceObj (Make-UV 0 36 14 9)
    up    = FaceObj (Make-UV 48 0 3 14)
    down  = FaceObj (Make-UV 0 0 3 14)
}

# North wall: flare outward (-Z) => axis="x", angle=-22.5
[void]$elems.Add((Make-Elem "wall_n" @(4.5, 7.0, 2.5) @(11.5, 11.5, 4.0) $wallFacesN -rot ([ordered]@{ origin=@(8,7.0,3.25); axis="x"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "wall_s" @(4.5, 7.0, 12.0) @(11.5, 11.5, 13.5) $wallFacesS -rot ([ordered]@{ origin=@(8,7.0,12.75); axis="x"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "wall_e" @(12.0, 7.0, 4.5) @(13.5, 11.5, 11.5) $wallFacesE -rot ([ordered]@{ origin=@(12.75,7.0,8); axis="z"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "wall_w" @(2.5, 7.0, 4.5) @(4.0, 11.5, 11.5) $wallFacesW -rot ([ordered]@{ origin=@(3.25,7.0,8); axis="z"; angle=22.5 }) -inflate (-0.008)))

# 4 angled corner bevel walls (y-axis 45 deg, closing the octagon!) with glowing cyan corner runes
$cornerFaces = [ordered]@{
    north = FaceObj (Make-UV 16 36 8 7)
    south = FaceObj (Make-UV 16 36 8 7)
    east  = FaceObj (Make-UV 0 0 3 7)
    west  = FaceObj (Make-UV 0 0 3 7)
    up    = FaceObj (Make-UV 48 0 8 3)
    down  = FaceObj (Make-UV 0 0 8 3)
}
[void]$elems.Add((Make-Elem "corner_nw" @(2.0, 7.0, 3.0) @(6.0, 10.5, 4.5) $cornerFaces -rot ([ordered]@{ origin=@(4.0,8.75,3.75); axis="y"; angle=45 }) -inflate (-0.012)))
[void]$elems.Add((Make-Elem "corner_ne" @(10.0, 7.0, 3.0) @(14.0, 10.5, 4.5) $cornerFaces -rot ([ordered]@{ origin=@(12.0,8.75,3.75); axis="y"; angle=-45 }) -inflate (-0.012)))
[void]$elems.Add((Make-Elem "corner_sw" @(2.0, 7.0, 11.5) @(6.0, 10.5, 13.0) $cornerFaces -rot ([ordered]@{ origin=@(4.0,8.75,12.25); axis="y"; angle=-45 }) -inflate (-0.012)))
[void]$elems.Add((Make-Elem "corner_se" @(10.0, 7.0, 11.5) @(14.0, 10.5, 13.0) $cornerFaces -rot ([ordered]@{ origin=@(12.0,8.75,12.25); axis="y"; angle=45 }) -inflate (-0.012)))

# 5. Embossed Pale Bone Skull Reliefs on all 4 primary flared walls (matching exact +-22.5 deg!)
$skullFacesN = [ordered]@{ north = FaceObj (Make-UV 80 40 8 8); south = BoneFace 8 8; east = BoneFace 1 8; west = BoneFace 1 8; up = BoneFace 8 1; down = BoneFace 8 1 }
$skullFacesS = [ordered]@{ north = BoneFace 8 8; south = FaceObj (Make-UV 80 40 8 8); east = BoneFace 1 8; west = BoneFace 1 8; up = BoneFace 8 1; down = BoneFace 8 1 }
$skullFacesE = [ordered]@{ north = BoneFace 1 8; south = BoneFace 1 8; east = FaceObj (Make-UV 80 40 8 8); west = BoneFace 8 8; up = BoneFace 1 8; down = BoneFace 1 8 }
$skullFacesW = [ordered]@{ north = BoneFace 1 8; south = BoneFace 1 8; east = BoneFace 8 8; west = FaceObj (Make-UV 80 40 8 8); up = BoneFace 1 8; down = BoneFace 1 8 }

[void]$elems.Add((Make-Elem "skull_n" @(6.0, 7.5, 2.0) @(10.0, 11.5, 2.5) $skullFacesN -rot ([ordered]@{ origin=@(8,7.0,3.25); axis="x"; angle=-22.5 })))
[void]$elems.Add((Make-Elem "skull_s" @(6.0, 7.5, 13.5) @(10.0, 11.5, 14.0) $skullFacesS -rot ([ordered]@{ origin=@(8,7.0,12.75); axis="x"; angle=22.5 })))
[void]$elems.Add((Make-Elem "skull_e" @(13.5, 7.5, 6.0) @(14.0, 11.5, 10.0) $skullFacesE -rot ([ordered]@{ origin=@(12.75,7.0,8); axis="z"; angle=-22.5 })))
[void]$elems.Add((Make-Elem "skull_w" @(2.0, 7.5, 6.0) @(2.5, 11.5, 10.0) $skullFacesW -rot ([ordered]@{ origin=@(3.25,7.0,8); axis="z"; angle=22.5 })))

# 6. Flared upper tarnished-brass rim crown & 4 protruding corner horn finials
$rimFn = { param($w,$h) BrassFace $w $h 96 64 }
[void]$elems.Add((Make-Elem "rim_n" @(2.5, 10.5, 1.0) @(13.5, 11.5, 2.5) (BoxFaces 11.0 1.0 1.5 $rimFn)))
[void]$elems.Add((Make-Elem "rim_s" @(2.5, 10.5, 13.5) @(13.5, 11.5, 15.0) (BoxFaces 11.0 1.0 1.5 $rimFn)))
[void]$elems.Add((Make-Elem "rim_e" @(13.5, 10.5, 2.5) @(15.0, 11.5, 13.5) (BoxFaces 1.5 1.0 11.0 $rimFn)))
[void]$elems.Add((Make-Elem "rim_w" @(1.0, 10.5, 2.5) @(2.5, 11.5, 13.5) (BoxFaces 1.5 1.0 11.0 $rimFn)))

# Stepped corner rim brackets + horn finials matching the concept's distinctive silhouette!
foreach ($c in @(@(1.0,1.0,"nw"), @(13.5,1.0,"ne"), @(1.0,13.5,"sw"), @(13.5,13.5,"se"))) {
    $cx = $c[0]; $cz = $c[1]; $tag = $c[2]
    [void]$elems.Add((Make-Elem "horn_base_$tag" @($cx, 10.5, $cz) @(($cx+1.5), 12.0, ($cz+1.5)) (BoxFaces 1.5 1.5 1.5 { param($w,$h) BrassFace $w $h 80 0 })))
    [void]$elems.Add((Make-Elem "horn_tip_$tag" @(($cx+0.5), 12.0, ($cz+0.5)) @(($cx+1.0), 13.5, ($cz+1.0)) (BoxFaces 0.5 1.5 0.5 { param($w,$h) BrassFace $w $h 96 64 })))
}
# Mid-rim brass clasps
foreach ($m in @(@(7.5,1.0,"n"), @(7.5,13.5,"s"), @(13.5,7.5,"e"), @(1.0,7.5,"w"))) {
    $mx = $m[0]; $mz = $m[1]; $tag = $m[2]
    $mw = if ($tag -in @("n","s")) { 1.0 } else { 1.5 }
    $md = if ($tag -in @("n","s")) { 1.5 } else { 1.0 }
    [void]$elems.Add((Make-Elem "clasp_$tag" @($mx, 10.5, $mz) @(($mx+$mw), 12.5, ($mz+$md)) (BoxFaces $mw 2.0 $md { param($w,$h) BrassFace $w $h 96 64 }) -inflate 0.01))
}

# 7. Interior glowing charcoal & soul-coal bed + angled coal nuggets
$bedFaces = [ordered]@{
    north = FaceObj (Make-UV 0 64 20 3)
    south = FaceObj (Make-UV 0 64 20 3)
    east  = FaceObj (Make-UV 0 64 20 3)
    west  = FaceObj (Make-UV 0 64 20 3)
    up    = FaceObj (Make-UV 0 64 20 20)
    down  = FaceObj (Make-UV 0 0 20 20)
}
[void]$elems.Add((Make-Elem "coal_bed" @(3.0, 8.0, 3.0) @(13.0, 9.5, 13.0) $bedFaces -light 12))
[void]$elems.Add((Make-Elem "coal_1" @(4.5, 9.0, 4.5) @(7.0, 10.5, 7.0) (BoxFaces 2.5 1.5 2.5 { param($w,$h) CoalFace $w $h }) -rot ([ordered]@{ origin=@(5.75,9.75,5.75); axis="y"; angle=22.5 }) -light 10))
[void]$elems.Add((Make-Elem "coal_2" @(9.0, 9.0, 5.0) @(11.5, 10.5, 7.5) (BoxFaces 2.5 1.5 2.5 { param($w,$h) CoalFace $w $h }) -rot ([ordered]@{ origin=@(10.25,9.75,6.25); axis="x"; angle=22.5 }) -light 10))
[void]$elems.Add((Make-Elem "coal_3" @(5.0, 9.0, 9.0) @(7.5, 10.5, 11.5) (BoxFaces 2.5 1.5 2.5 { param($w,$h) CoalFace $w $h }) -rot ([ordered]@{ origin=@(6.25,9.75,10.25); axis="z"; angle=-22.5 }) -light 10))
[void]$elems.Add((Make-Elem "coal_4" @(8.5, 9.0, 8.5) @(11.0, 11.0, 11.0) (BoxFaces 2.5 2.0 2.5 { param($w,$h) CoalFace $w $h }) -rot ([ordered]@{ origin=@(9.75,10.0,9.75); axis="y"; angle=45 }) -light 10))

# 8. Volumetric sculpted Cyan Soul-Fire Ember Core & Flickering Flames (light_emission: 14, shade: false)
$emberFaces = [ordered]@{
    north = FaceObj (Make-UV 85 65 6 6)
    south = FaceObj (Make-UV 85 65 6 6)
    east  = FaceObj (Make-UV 85 65 6 6)
    west  = FaceObj (Make-UV 85 65 6 6)
    up    = FaceObj (Make-UV 85 65 6 6)
    down  = FaceObj (Make-UV 85 65 6 6)
}
$emberEl = Make-Elem "soul_ember_core" @(6.5, 9.0, 6.5) @(9.5, 12.0, 9.5) $emberFaces -rot ([ordered]@{ origin=@(8,10.5,8); axis="y"; angle=45 }) -light 14
$emberEl["shade"] = $false
[void]$elems.Add($emberEl)

# Primary crossed cutout flame planes (8.0 x 10.0 voxels => UV 16x20 px at 48,64)
$fMain = [ordered]@{ north = FaceObj (Make-UV 48 64 16 20); south = FaceObj (Make-UV 48 64 16 20) }
$f1 = Make-Elem "flame_main_a" @(4.0, 9.5, 8.0) @(12.0, 19.5, 8.0) $fMain -rot ([ordered]@{ origin=@(8,14.5,8); axis="y"; angle=45 }) -light 14
$f1["shade"] = $false
[void]$elems.Add($f1)

$f2 = Make-Elem "flame_main_b" @(4.0, 9.5, 8.0) @(12.0, 19.5, 8.0) $fMain -rot ([ordered]@{ origin=@(8,14.5,8); axis="y"; angle=-45 }) -light 14
$f2["shade"] = $false
[void]$elems.Add($f2)

# Secondary orthogonal flame tongues (6.0 x 8.0 voxels => UV 12x16 px at 68,64)
$fSubNS = [ordered]@{ north = FaceObj (Make-UV 68 64 12 16); south = FaceObj (Make-UV 68 64 12 16) }
$fSubEW = [ordered]@{ east  = FaceObj (Make-UV 68 64 12 16); west  = FaceObj (Make-UV 68 64 12 16) }
$f3 = Make-Elem "flame_sub_ns" @(5.0, 9.5, 8.0) @(11.0, 17.5, 8.0) $fSubNS -light 14
$f3["shade"] = $false
[void]$elems.Add($f3)

$f4 = Make-Elem "flame_sub_ew" @(8.0, 9.5, 5.0) @(8.0, 17.5, 11.0) $fSubEW -light 14
$f4["shade"] = $false
[void]$elems.Add($f4)

$model = [ordered]@{
    parent = "minecraft:block/block"
    textures = [ordered]@{
        "0" = "tomyen:block/soul_brazier_atlas"
        particle = "tomyen:block/soul_brazier_atlas"
    }
    elements = @($elems)
}

Audit-Model $model "soul_brazier"
$json = $model | ConvertTo-Json -Depth 10
[System.IO.File]::WriteAllText("$modDir\soul_brazier.json", $json)
Write-Host "Wrote $modDir\soul_brazier.json and $texDir\soul_brazier_atlas.png"
