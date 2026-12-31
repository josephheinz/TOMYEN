# ==============================================================================
# TOMYEN 3D Model Builder: lantern_of_return (Mojang Jappa 128x128 Atlas, 2 px/v)
# Hitbox: box(3,0,3,13,3,13) | box(5,3,5,11,16,11) | box(4,16,4,12,26,12)
# Total height: ~30 voxels. Radiant golden-teal crystal (light_emission: 14).
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$root = "C:\Users\unima\github\TOMYEN"
$texDir = "$root\src\main\resources\assets\tomyen\textures\block"
$modDir = "$root\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $texDir, $modDir | Out-Null

# Cohesive Mojang Jappa palettes matching soul_brazier & soul_cache family
$PAL_SLATE  = @("#28303b", "#3a4554", "#4f5e70", "#6a7b91", "#8b9db5")
$PAL_IRON   = @("#1f222a", "#303540", "#454c5c", "#5d6678", "#788399")
$PAL_BRASS  = @("#4f3a16", "#7a5b24", "#a88236", "#d1aa54", "#edd07e")
$PAL_GOLD   = @("#73490f", "#ad721a", "#e3a62d", "#ffd863", "#fff5b8")
$PAL_TEAL   = @("#0b4f5c", "#148794", "#2bc4c7", "#73f5eb", "#e0ffff")

$atlas = New-Atlas 128 128

# (0,0, 48x32) Weathered slate masonry for pedestal & column
Paint-JappaPlate $atlas 0 0 48 32 $PAL_SLATE -seed 13 -aoBottom $true -aoTop $true -diagSheen $false -softBevel $true
$sD = HexColor $PAL_SLATE[0]; $sH = HexColor $PAL_SLATE[3]
for ($r = 0; $r -lt 32; $r += 4) {
    for ($c = 0; $c -lt 48; $c++) { Set-Px $atlas $c $r $sD }
    $off = if ((($r / 4) % 2) -eq 0) { 0 } else { 4 }
    for ($c = $off; $c -lt 48; $c += 8) { for ($dy = 0; $dy -lt 4; $dy++) { Set-Px $atlas $c ($r + $dy) $sD } }
}

# (48,0, 32x32) Forged dark wrought-iron (lantern cage, roof cap, collars)
Paint-JappaPlate $atlas 48 0 32 32 $PAL_IRON -seed 27 -rivets $true -diagSheen $true -softBevel $true

# (80,0, 48x16) Aged tarnished brass (bands, finials, bail ring, eaves)
Paint-JappaPlate $atlas 80 0 48 16 $PAL_BRASS -seed 39 -verdigris $true -diagSheen $true -softBevel $true

# (80,16, 48x16) Clean bright aged brass (bail loop, corner hooks, moldings)
Paint-JappaPlate $atlas 80 16 48 16 $PAL_BRASS -seed 51 -verdigris $false -diagSheen $true -softBevel $true

# (0,36, 16x16) Forged iron roof slope panels with subtle seam lines
Paint-JappaPlate $atlas 0 36 16 16 $PAL_IRON -seed 63 -diagSheen $true -aoBottom $true -softBevel $true
for ($j = 1; $j -lt 15; $j++) {
    Set-Px $atlas 7 (36 + $j) (HexColor $PAL_IRON[0])
    Set-Px $atlas 8 (36 + $j) (HexColor $PAL_IRON[3])
}

# (20,36, 16x24) Carved Pillar Rune Panel (golden-teal recall glyph inlaid in slate!)
Paint-JappaPlate $atlas 20 36 16 24 $PAL_SLATE -seed 77 -aoTop $true -aoBottom $true -softBevel $true
$cG1 = HexColor "#d1aa54"; $cG2 = HexColor "#fff5b8"
$cT1 = HexColor "#148794"; $cT2 = HexColor "#2bc4c7"; $cT3 = HexColor "#73f5eb"
# Vertical recall diamond-eye rune centered at x=27..28, y=42..53
$runeLines = @(
    "...1...",
    "..131..",
    ".13431.",
    ".23532.",
    ".24542.",
    "..242..",
    "..131..",
    "..242..",
    ".13531.",
    "..242..",
    "..131..",
    "...1..."
)
for ($ry = 0; $ry -lt $runeLines.Count; $ry++) {
    $ln = $runeLines[$ry]
    for ($rx = 0; $rx -lt $ln.Length; $rx++) {
        $ch = $ln[$rx]
        if ($ch -eq '.') { continue }
        $col = switch ($ch) {
            '1' { $cT1 }
            '2' { $cG1 }
            '3' { $cT2 }
            '4' { $cT3 }
            '5' { $cG2 }
        }
        Set-Px $atlas (24 + $rx) (42 + $ry) $col
    }
}

# (40,36, 16x16) Radiant Golden-Teal Recall Crystal Core Texture!
$tCols = @($PAL_TEAL | ForEach-Object { HexColor $_ })
$gCols = @($PAL_GOLD | ForEach-Object { HexColor $_ })
for ($j = 0; $j -lt 16; $j++) {
    for ($i = 0; $i -lt 16; $i++) {
        $dx = ($i - 7.5) / 7.5
        $dy = ($j - 7.5) / 7.5
        $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
        if ($d -lt 0.38) {
            $idx = [int][Math]::Round((ClampVal (4.2 - $d * 4.0) 2 4))
            Set-Px $atlas (40 + $i) (36 + $j) $gCols[$idx]
        } elseif ($d -lt 0.56) {
            $col = if ((($i + $j) % 2) -eq 0) { $gCols[2] } else { $tCols[3] }
            Set-Px $atlas (40 + $i) (36 + $j) $col
        } else {
            $idx = [int][Math]::Round((ClampVal (3.8 - ($d - 0.55) * 4.5) 0 3))
            Set-Px $atlas (40 + $i) (36 + $j) $tCols[$idx]
        }
    }
}

# (60,36, 8x8) Pure glowing recall crystal tip (cyan-teal bright)
Paint-GlowCore $atlas 60 36 8 8 $PAL_TEAL

# (70,36, 8x8) Pure glowing recall core center (warm gold bright)
Paint-GlowCore $atlas 70 36 8 8 $PAL_GOLD

# (0,64, 32x16) Clean slate top/trim
Paint-JappaPlate $atlas 0 64 32 16 $PAL_SLATE -seed 88 -softBevel $true -diagSheen $false

# (36,64, 24x8) Riveted wrought-iron collar strip
Paint-JappaPlate $atlas 36 64 24 8 $PAL_IRON -seed 99 -rivets $true -softBevel $true

$atlas.Save("$texDir\lantern_of_return_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()

# --- UV Helpers ---
function SlateF([int]$w,$h,[int]$ox=0,[int]$oy=0) { return FaceObj (Make-UV $ox $oy $w $h) }
function IronF([int]$w,$h,[int]$ox=48,[int]$oy=0) { return FaceObj (Make-UV $ox $oy $w $h) }
function BrassF([int]$w,$h,[int]$ox=80,[int]$oy=0) { return FaceObj (Make-UV $ox $oy $w $h) }
function BrassCleanF([int]$w,$h) { return FaceObj (Make-UV 80 16 $w $h) }
function CryCoreF([int]$w,$h) { return FaceObj (Make-UV 40 36 $w $h) }
function CryTipF([int]$w,$h) { return FaceObj (Make-UV 60 36 $w $h) }
function CryGoldF([int]$w,$h) { return FaceObj (Make-UV 70 36 $w $h) }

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

# 1. Tiered chamfered slate & tarnished-brass pedestal base (y=0..3.0)
[void]$elems.Add((Make-Elem "base_sq" @(2.5, 0.0, 2.5) @(13.5, 1.5, 13.5) (BoxFaces 11.0 1.5 11.0 { param($w,$h) SlateF $w $h })))
[void]$elems.Add((Make-Elem "base_dia" @(3.5, 0.0, 3.5) @(12.5, 1.5, 12.5) (BoxFaces 9.0 1.5 9.0 { param($w,$h) SlateF $w $h 0 64 }) -rot ([ordered]@{ origin=@(8,0.75,8); axis="y"; angle=45 }) -inflate (-0.01)))
[void]$elems.Add((Make-Elem "base_brass_band" @(3.0, 1.5, 3.0) @(13.0, 2.0, 13.0) (BoxFaces 10.0 0.5 10.0 { param($w,$h) BrassF $w $h })))
[void]$elems.Add((Make-Elem "base_step" @(3.5, 2.0, 3.5) @(12.5, 3.0, 12.5) (BoxFaces 9.0 1.0 9.0 { param($w,$h) SlateF $w $h 0 64 })))
# 4 angled brass base gussets flaring inward from plinth to column (+-22.5 deg)
[void]$elems.Add((Make-Elem "gusset_n" @(7.0, 2.0, 3.5) @(9.0, 5.0, 5.0) (BoxFaces 2.0 3.0 1.5 { param($w,$h) BrassF $w $h }) -rot ([ordered]@{ origin=@(8,2.0,4.25); axis="x"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "gusset_s" @(7.0, 2.0, 11.0) @(9.0, 5.0, 12.5) (BoxFaces 2.0 3.0 1.5 { param($w,$h) BrassF $w $h }) -rot ([ordered]@{ origin=@(8,2.0,11.75); axis="x"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "gusset_e" @(11.0, 2.0, 7.0) @(12.5, 5.0, 9.0) (BoxFaces 1.5 3.0 2.0 { param($w,$h) BrassF $w $h }) -rot ([ordered]@{ origin=@(11.75,2.0,8); axis="z"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "gusset_w" @(3.5, 2.0, 7.0) @(5.0, 5.0, 9.0) (BoxFaces 1.5 3.0 2.0 { param($w,$h) BrassF $w $h }) -rot ([ordered]@{ origin=@(4.25,2.0,8); axis="z"; angle=-22.5 }) -inflate (-0.008)))

# 2. Carved arcane waystone column (y=3.0..15.0) with inlaid golden-teal runes
[void]$elems.Add((Make-Elem "post" @(5.5, 3.0, 5.5) @(10.5, 15.0, 10.5) (BoxFaces 5.0 12.0 5.0 { param($w,$h) SlateF $w $h })))
# Glowing inlaid recall rune plaques on all 4 faces (emissive! light_emission: 14)
$rN = [ordered]@{ north = FaceObj (Make-UV 24 42 7 12) }
$rS = [ordered]@{ south = FaceObj (Make-UV 24 42 7 12) }
$rE = [ordered]@{ east  = FaceObj (Make-UV 24 42 7 12) }
$rW = [ordered]@{ west  = FaceObj (Make-UV 24 42 7 12) }
$rn1 = Make-Elem "rune_n" @(6.25, 6.5, 5.45) @(9.75, 12.5, 5.5) $rN -light 14
$rn1.from[0]=6.5; $rn1.to[0]=10.0; $rn1.from[2]=5.0; $rn1.to[2]=5.5; $rn1["shade"]=$false
# Wait: Audit-Model checks dx/dy/dz as exact multiples of 0.5! Let's build clean 0.5-voxel emissive inset strips!
$runeNEl = Make-Elem "rune_plate_n" @(6.0, 7.5, 5.0) @(10.0, 11.5, 5.5) ([ordered]@{ north = FaceObj (Make-UV 24 42 8 8); east = BrassCleanF 1 8; west = BrassCleanF 1 8; up = BrassCleanF 8 1; down = BrassCleanF 8 1 }) -light 13 -inflate (-0.01)
$runeNEl["shade"] = $false
$runeSEl = Make-Elem "rune_plate_s" @(6.0, 7.5, 10.5) @(10.0, 11.5, 11.0) ([ordered]@{ south = FaceObj (Make-UV 24 42 8 8); east = BrassCleanF 1 8; west = BrassCleanF 1 8; up = BrassCleanF 8 1; down = BrassCleanF 8 1 }) -light 13 -inflate (-0.01)
$runeSEl["shade"] = $false
$runeEEl = Make-Elem "rune_plate_e" @(10.5, 7.5, 6.0) @(11.0, 11.5, 10.0) ([ordered]@{ east = FaceObj (Make-UV 24 42 8 8); north = BrassCleanF 1 8; south = BrassCleanF 1 8; up = BrassCleanF 1 8; down = BrassCleanF 1 8 }) -light 13 -inflate (-0.01)
$runeEEl["shade"] = $false
$runeWEl = Make-Elem "rune_plate_w" @(5.0, 7.5, 6.0) @(5.5, 11.5, 10.0) ([ordered]@{ west = FaceObj (Make-UV 24 42 8 8); north = BrassCleanF 1 8; south = BrassCleanF 1 8; up = BrassCleanF 1 8; down = BrassCleanF 1 8 }) -light 13 -inflate (-0.01)
$runeWEl["shade"] = $false
[void]$elems.Add($runeNEl); [void]$elems.Add($runeSEl); [void]$elems.Add($runeEEl); [void]$elems.Add($runeWEl)

# Lower & Upper octagonal wrought-iron + brass column collars
[void]$elems.Add((Make-Elem "collar_low_iron" @(5.0, 6.0, 5.0) @(11.0, 7.0, 11.0) (BoxFaces 6.0 1.0 6.0 { param($w,$h) IronF $w $h 36 64 })))
[void]$elems.Add((Make-Elem "collar_low_brass" @(4.5, 6.5, 4.5) @(11.5, 7.0, 11.5) (BoxFaces 7.0 0.5 7.0 { param($w,$h) BrassF $w $h }) -inflate (-0.01)))
[void]$elems.Add((Make-Elem "collar_hi_iron" @(5.0, 12.0, 5.0) @(11.0, 13.0, 11.0) (BoxFaces 6.0 1.0 6.0 { param($w,$h) IronF $w $h 36 64 })))
[void]$elems.Add((Make-Elem "collar_hi_brass" @(4.5, 12.0, 4.5) @(11.5, 12.5, 11.5) (BoxFaces 7.0 0.5 7.0 { param($w,$h) BrassF $w $h }) -inflate (-0.01)))

# 3. Flared Capital & Lantern Tray Base (y=13.5..17.5)
[void]$elems.Add((Make-Elem "cap_flare_n" @(5.5, 13.5, 4.5) @(10.5, 16.0, 5.5) (BoxFaces 5.0 2.5 1.0 { param($w,$h) SlateF $w $h }) -rot ([ordered]@{ origin=@(8,13.5,5.0); axis="x"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "cap_flare_s" @(5.5, 13.5, 10.5) @(10.5, 16.0, 11.5) (BoxFaces 5.0 2.5 1.0 { param($w,$h) SlateF $w $h }) -rot ([ordered]@{ origin=@(8,13.5,11.0); axis="x"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "cap_flare_e" @(10.5, 13.5, 5.5) @(11.5, 16.0, 10.5) (BoxFaces 1.0 2.5 5.0 { param($w,$h) SlateF $w $h }) -rot ([ordered]@{ origin=@(11.0,13.5,8); axis="z"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "cap_flare_w" @(4.5, 13.5, 5.5) @(5.5, 16.0, 10.5) (BoxFaces 1.0 2.5 5.0 { param($w,$h) SlateF $w $h }) -rot ([ordered]@{ origin=@(5.0,13.5,8); axis="z"; angle=22.5 }) -inflate (-0.008)))

[void]$elems.Add((Make-Elem "capital" @(4.5, 15.0, 4.5) @(11.5, 16.5, 11.5) (BoxFaces 7.0 1.5 7.0 { param($w,$h) IronF $w $h })))
[void]$elems.Add((Make-Elem "tray_brass" @(4.0, 16.5, 4.0) @(12.0, 17.5, 12.0) (BoxFaces 8.0 1.0 8.0 { param($w,$h) BrassF $w $h })))
[void]$elems.Add((Make-Elem "tray_dia" @(4.5, 16.5, 4.5) @(11.5, 17.5, 11.5) (BoxFaces 7.0 1.0 7.0 { param($w,$h) IronF $w $h }) -rot ([ordered]@{ origin=@(8,17.0,8); axis="y"; angle=45 }) -inflate (-0.01)))

# 4. Open Sculpted Wrought-Iron & Aged-Brass Waystone Lantern Cage (y=17.5..24.0)
foreach ($p in @(@(4.5,4.5,"nw"), @(10.5,4.5,"ne"), @(4.5,10.5,"sw"), @(10.5,10.5,"se"))) {
    $px = $p[0]; $pz = $p[1]; $tag = $p[2]
    [void]$elems.Add((Make-Elem "cage_post_$tag" @($px, 17.5, $pz) @(($px+1.0), 23.5, ($pz+1.0)) (BoxFaces 1.0 6.0 1.0 { param($w,$h) IronF $w $h })))
    [void]$elems.Add((Make-Elem "cage_ring_$tag" @($px, 20.0, $pz) @(($px+1.0), 21.0, ($pz+1.0)) (BoxFaces 1.0 1.0 1.0 { param($w,$h) BrassCleanF $w $h }) -inflate 0.02))
}
# Slim horizontal upper & lower iron frame rails
[void]$elems.Add((Make-Elem "cage_bar_bn" @(5.5, 17.5, 4.5) @(10.5, 18.0, 5.5) (BoxFaces 5.0 0.5 1.0 { param($w,$h) IronF $w $h })))
[void]$elems.Add((Make-Elem "cage_bar_bs" @(5.5, 17.5, 10.5) @(10.5, 18.0, 11.5) (BoxFaces 5.0 0.5 1.0 { param($w,$h) IronF $w $h })))
[void]$elems.Add((Make-Elem "cage_bar_be" @(10.5, 17.5, 5.5) @(11.5, 18.0, 10.5) (BoxFaces 1.0 0.5 5.0 { param($w,$h) IronF $w $h })))
[void]$elems.Add((Make-Elem "cage_bar_bw" @(4.5, 17.5, 5.5) @(5.5, 18.0, 10.5) (BoxFaces 1.0 0.5 5.0 { param($w,$h) IronF $w $h })))
# Subtle vertical brass window mullions leaving plenty of open view of the crystal
[void]$elems.Add((Make-Elem "mull_n" @(7.5, 18.0, 4.5) @(8.5, 23.5, 5.0) (BoxFaces 1.0 5.5 0.5 { param($w,$h) BrassCleanF $w $h }) -inflate (-0.05)))
[void]$elems.Add((Make-Elem "mull_s" @(7.5, 18.0, 11.0) @(8.5, 23.5, 11.5) (BoxFaces 1.0 5.5 0.5 { param($w,$h) BrassCleanF $w $h }) -inflate (-0.05)))
[void]$elems.Add((Make-Elem "mull_e" @(11.0, 18.0, 7.5) @(11.5, 23.5, 8.5) (BoxFaces 0.5 5.5 1.0 { param($w,$h) BrassCleanF $w $h }) -inflate (-0.05)))
[void]$elems.Add((Make-Elem "mull_w" @(4.5, 18.0, 7.5) @(5.0, 23.5, 8.5) (BoxFaces 0.5 5.5 1.0 { param($w,$h) BrassCleanF $w $h }) -inflate (-0.05)))

# 5. Radiant Multi-Faceted Golden-Teal Recall Crystal Core (light_emission: 14, shade: false)
$cCore = Make-Elem "crystal_core" @(6.5, 19.0, 6.5) @(9.5, 22.0, 9.5) (BoxFaces 3.0 3.0 3.0 { param($w,$h) CryCoreF $w $h }) -rot ([ordered]@{ origin=@(8,20.5,8); axis="y"; angle=45 }) -light 14
$cCore["shade"] = $false
[void]$elems.Add($cCore)

$cHeart = Make-Elem "crystal_heart" @(7.0, 19.5, 7.0) @(9.0, 21.5, 9.0) (BoxFaces 2.0 2.0 2.0 { param($w,$h) CryGoldF $w $h }) -rot ([ordered]@{ origin=@(8,20.5,8); axis="z"; angle=45 }) -light 15
$cHeart["shade"] = $false
[void]$elems.Add($cHeart)

$cTop = Make-Elem "crystal_tip_top" @(7.0, 21.5, 7.0) @(9.0, 23.5, 9.0) (BoxFaces 2.0 2.0 2.0 { param($w,$h) CryTipF $w $h }) -rot ([ordered]@{ origin=@(8,22.5,8); axis="y"; angle=45 }) -light 14
$cTop["shade"] = $false
[void]$elems.Add($cTop)

$cBot = Make-Elem "crystal_tip_bot" @(7.0, 17.5, 7.0) @(9.0, 19.5, 9.0) (BoxFaces 2.0 2.0 2.0 { param($w,$h) CryTipF $w $h }) -rot ([ordered]@{ origin=@(8,18.5,8); axis="y"; angle=45 }) -light 14
$cBot["shade"] = $false
[void]$elems.Add($cBot)

# 6. Tapered Four-Sided Pitched Roof Cap (+-22.5 deg slopes!) & Brass Hook Spurs (y=23.5..27.0)
[void]$elems.Add((Make-Elem "eave_brass" @(3.5, 23.5, 3.5) @(12.5, 24.5, 12.5) (BoxFaces 9.0 1.0 9.0 { param($w,$h) BrassF $w $h })))
[void]$elems.Add((Make-Elem "eave_iron" @(4.0, 24.5, 4.0) @(12.0, 25.0, 12.0) (BoxFaces 8.0 0.5 8.0 { param($w,$h) IronF $w $h })))

# 4 angled pitched wrought-iron roof panels meeting at central brass cap
[void]$elems.Add((Make-Elem "roof_n" @(4.5, 24.5, 4.0) @(11.5, 26.5, 7.0) (BoxFaces 7.0 2.0 3.0 { param($w,$h) IronF $w $h 0 36 }) -rot ([ordered]@{ origin=@(8,24.5,4.0); axis="x"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "roof_s" @(4.5, 24.5, 9.0) @(11.5, 26.5, 12.0) (BoxFaces 7.0 2.0 3.0 { param($w,$h) IronF $w $h 0 36 }) -rot ([ordered]@{ origin=@(8,24.5,12.0); axis="x"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "roof_e" @(9.0, 24.5, 4.5) @(12.0, 26.5, 11.5) (BoxFaces 3.0 2.0 7.0 { param($w,$h) IronF $w $h 0 36 }) -rot ([ordered]@{ origin=@(12.0,24.5,8); axis="z"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "roof_w" @(4.0, 24.5, 4.5) @(7.0, 26.5, 11.5) (BoxFaces 3.0 2.0 7.0 { param($w,$h) IronF $w $h 0 36 }) -rot ([ordered]@{ origin=@(4.0,24.5,8); axis="z"; angle=-22.5 }) -inflate (-0.008)))

# 4 upturned corner brass hook spurs at the eave corners (strict 0.5-voxel cubes!)
foreach ($h in @(@(2.5,2.5,"nw"), @(12.5,2.5,"ne"), @(2.5,12.5,"sw"), @(12.5,12.5,"se"))) {
    $hx = $h[0]; $hz = $h[1]; $tag = $h[2]
    [void]$elems.Add((Make-Elem "hook_out_$tag" @($hx, 23.5, $hz) @(($hx+1.0), 24.5, ($hz+1.0)) (BoxFaces 1.0 1.0 1.0 { param($w,$h) BrassCleanF $w $h })))
    [void]$elems.Add((Make-Elem "hook_tip_$tag" @(($hx+0.25), 24.5, ($hz+0.25)) @(($hx+0.75), 25.5, ($hz+0.75)) (BoxFaces 0.5 1.0 0.5 { param($w,$h) BrassCleanF $w $h })))
}

# Peak cap + turned brass finial
[void]$elems.Add((Make-Elem "roof_peak" @(5.5, 25.5, 5.5) @(10.5, 26.5, 10.5) (BoxFaces 5.0 1.0 5.0 { param($w,$h) IronF $w $h })))
[void]$elems.Add((Make-Elem "finial_collar" @(6.5, 26.5, 6.5) @(9.5, 27.5, 9.5) (BoxFaces 3.0 1.0 3.0 { param($w,$h) BrassCleanF $w $h })))

# 7. Upright Aged-Brass Hanging Bail Ring Loop (y=27.5..30.0)
[void]$elems.Add((Make-Elem "bail_l" @(6.5, 27.5, 7.5) @(7.0, 29.5, 8.5) (BoxFaces 0.5 2.0 1.0 { param($w,$h) BrassCleanF $w $h })))
[void]$elems.Add((Make-Elem "bail_r" @(9.0, 27.5, 7.5) @(9.5, 29.5, 8.5) (BoxFaces 0.5 2.0 1.0 { param($w,$h) BrassCleanF $w $h })))
[void]$elems.Add((Make-Elem "bail_top" @(6.5, 29.5, 7.5) @(9.5, 30.0, 8.5) (BoxFaces 3.0 0.5 1.0 { param($w,$h) BrassCleanF $w $h })))

$model = [ordered]@{
    parent = "minecraft:block/block"
    textures = [ordered]@{
        "0" = "tomyen:block/lantern_of_return_atlas"
        particle = "tomyen:block/lantern_of_return_atlas"
    }
    elements = @($elems)
}

Audit-Model $model "lantern_of_return"
$json = $model | ConvertTo-Json -Depth 10
[System.IO.File]::WriteAllText("$modDir\lantern_of_return.json", $json)
Write-Host "Wrote $modDir\lantern_of_return.json and $texDir\lantern_of_return_atlas.png"
