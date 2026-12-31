# ==============================================================================
# TOMYEN 3D Model Builder: return_rift (Mojang Jappa 128x128 Atlas, 2.0 px/vox)
# Hitbox: SHAPE box(4,0,6,12,16,10) | INSIDE box(3,0,3,13,28,13) | noCollision
# Floating geometric obsidian-and-gold rift frame + angled shards + swirling
# glowing cyan-violet portal core (light_emission: 15, shade: false).
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$root = "C:\Users\unima\github\TOMYEN"
$texDir = "$root\src\main\resources\assets\tomyen\textures\block"
$modDir = "$root\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $texDir, $modDir | Out-Null

$PAL_OBS    = @("#100e17", "#1a1726", "#282338", "#3b3352", "#524870")
$PAL_OBS_HI = @("#1b1726", "#29233b", "#3d3357", "#574978", "#75639e")
$PAL_GOLD   = @("#664412", "#9e6c20", "#d49b35", "#f5cb5c", "#fff0a6")
$PAL_PORTAL = @("#2d1857", "#542ca3", "#8452e3", "#2ec4d9", "#7df7ff")

$atlas = New-Atlas 128 128

# (0,0, 48x32) Dark sculpted obsidian monolith with violet sheen
Paint-JappaPlate $atlas 0 0 48 32 $PAL_OBS -seed 19 -diagSheen $true -softBevel $true
# Carve subtle crystalline obsidian facets
$oHi = HexColor "#5c4d85"
for ($j = 0; $j -lt 32; $j++) {
    for ($i = 0; $i -lt 48; $i++) {
        if ((($i * 3 + $j) % 19) -eq 0 -and (Hash2D $i $j 303) -gt 0.55) {
            Set-Px $atlas $i $j $oHi
        }
    }
}

# (48,0, 32x32) Obsidian shard highlights (for angled floating shards)
Paint-JappaPlate $atlas 48 0 32 32 $PAL_OBS_HI -seed 31 -diagSheen $true -softBevel $true

# (80,0, 48x16) Antique gold anchor brackets & inlaid runes
Paint-JappaPlate $atlas 80 0 48 16 $PAL_GOLD -seed 43 -diagSheen $true -softBevel $true

# (80,16, 24x8) Glowing gold-cyan-violet rune strip inlay
$cRuneV = HexColor "#9d6eff"; $cRuneC = HexColor "#5eeef5"; $cRuneG = HexColor "#f5cb5c"
for ($j = 0; $j -lt 8; $j++) {
    for ($i = 0; $i -lt 24; $i++) {
        $col = if ($j -eq 0 -or $j -eq 7) { $cRuneG } elseif ((($i + $j) % 4) -eq 0) { $cRuneC } else { $cRuneV }
        Set-Px $atlas (80 + $i) (16 + $j) $col
    }
}

# (0,36, 24x48) Swirling Cyan-Violet Vesica Portal Core Cutout (12.0 x 24.0 voxels!)
$pDeep   = HexColor "#1b0e38"
$pViolet = HexColor "#4d2699"
$pMidV   = HexColor "#7e46e0"
$pTeal   = HexColor "#1aa8bd"
$pCyan   = HexColor "#59f0f2"
$pIce    = HexColor "#d6ffff"
$pWhite  = HexColor "#ffffff"
$pGold   = HexColor "#f5cb5c"

$pw = 24; $ph = 48
$cx = ($pw - 1) / 2.0
$cy = ($ph - 1) / 2.0
for ($py = 0; $py -lt $ph; $py++) {
    for ($px = 0; $px -lt $pw; $px++) {
        $nx = [Math]::Abs($px - $cx) / 11.2
        $ny = [Math]::Abs($py - $cy) / 23.8
        # Pointed vesica/diamond-lens contour hugging the obsidian frame arms tightly
        $edge = $nx / [Math]::Max(0.10, [Math]::Pow(1.0 - $ny * $ny, 0.85))
        if ($ny -ge 0.995 -or $edge -gt 1.0) { continue }

        # Swirling spiral vortex angle + radius!
        $dx = ($px - $cx) / 9.5
        $dy = ($py - $cy) / 21.0
        $rad = [Math]::Sqrt($dx*$dx + $dy*$dy)
        $ang = [Math]::Atan2($dy, $dx)
        $swirl = [Math]::Sin($ang * 3.0 + $rad * 10.0) * 0.12 + ((SmoothHash $px $py 77) - 0.5) * 0.10
        $d = $edge + $swirl

        $col = if ($d -lt 0.24) { $pWhite }
               elseif ($d -lt 0.42) { $pIce }
               elseif ($d -lt 0.60) { $pCyan }
               elseif ($d -lt 0.74) { $pTeal }
               elseif ($d -lt 0.87) { $pMidV }
               elseif ($d -lt 0.96) { $pViolet }
               else { $pDeep }

        # Crisp gold geometric sigil ticks along outer rim at cardinal/diagonal points
        if ($edge -ge 0.88 -and $edge -le 0.98 -and (($py % 6) -eq 0 -or [Math]::Abs($py - $cy) -lt 1.0)) {
            $col = $pGold
        }
        Set-Px $atlas $px (36 + $py) $col
    }
}

# (28,36, 16x32) Secondary Inner Violet-Cyan Energy Echo Cutout (8.0 x 16.0 voxels)
$sw = 16; $sh = 32
$scx = ($sw - 1) / 2.0; $scy = ($sh - 1) / 2.0
for ($py = 0; $py -lt $sh; $py++) {
    for ($px = 0; $px -lt $sw; $px++) {
        $nx = [Math]::Abs($px - $scx) / 6.8
        $ny = [Math]::Abs($py - $scy) / 15.0
        $edge = $nx / [Math]::Max(0.08, [Math]::Pow(1.0 - $ny * $ny, 0.75))
        if ($ny -ge 0.99 -or $edge -gt 1.0) { continue }
        # Leave delicate ring gap near very center for volumetric depth feel
        $col = if ($edge -lt 0.30) { $pIce }
               elseif ($edge -lt 0.55) { $pCyan }
               elseif ($edge -lt 0.80) { $pMidV }
               else { $pViolet }
        Set-Px $atlas (28 + $px) (36 + $py) $col
    }
}

# (48,36, 16x16) Ground energy ripple glow tile (used flat at y=0.5 under rift)
Paint-GlowCore $atlas 48 36 16 16 @("#1b0e38", "#542ca3", "#1aa8bd", "#59f0f2", "#d6ffff")

# (68,36, 8x8) Bright violet-cyan glow rune face
Paint-GlowCore $atlas 68 36 8 8 $PAL_PORTAL

$atlas.Save("$texDir\return_rift_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()

# --- UV Helpers ---
function ObsF([int]$w,$h,[int]$ox=0,[int]$oy=0) { return FaceObj (Make-UV $ox $oy $w $h) }
function ObsHiF([int]$w,$h) { return FaceObj (Make-UV 48 0 $w $h) }
function GoldF([int]$w,$h) { return FaceObj (Make-UV 80 0 $w $h) }
function RuneF([int]$w,$h) { return FaceObj (Make-UV 80 16 $w $h) }
function GlowF([int]$w,$h) { return FaceObj (Make-UV 68 36 $w $h) }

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

# 1. Ground Rift Energy Anchor Halo (floating subtly at y=0..0.5, bright cyan-violet)
$gHalo = Make-Elem "ground_halo" @(4.5, 0.0, 4.5) @(11.5, 0.5, 11.5) ([ordered]@{
    up    = FaceObj (Make-UV 48 36 14 14)
    down  = FaceObj (Make-UV 48 36 14 14)
    north = ObsF 14 1
    south = ObsF 14 1
    east  = ObsF 14 1
    west  = ObsF 14 1
}) -rot ([ordered]@{ origin=@(8,0.25,8); axis="y"; angle=45 }) -light 12 -inflate (-0.01)
$gHalo["shade"] = $false
[void]$elems.Add($gHalo)

# 2. Bottom & Top Gilded Obsidian Anchor Keystones (diamond apexes!)
[void]$elems.Add((Make-Elem "key_bot_obs" @(6.5, 0.5, 6.5) @(9.5, 3.0, 9.5) (BoxFaces 3.0 2.5 3.0 { param($w,$h) ObsF $w $h }) -rot ([ordered]@{ origin=@(8,1.75,8); axis="y"; angle=45 })))
[void]$elems.Add((Make-Elem "key_bot_gold" @(6.0, 2.0, 6.5) @(10.0, 3.0, 9.5) (BoxFaces 4.0 1.0 3.0 { param($w,$h) GoldF $w $h })))
[void]$elems.Add((Make-Elem "key_top_obs" @(6.5, 25.0, 6.5) @(9.5, 28.0, 9.5) (BoxFaces 3.0 3.0 3.0 { param($w,$h) ObsF $w $h }) -rot ([ordered]@{ origin=@(8,26.5,8); axis="y"; angle=45 })))
[void]$elems.Add((Make-Elem "key_top_gold" @(6.0, 25.0, 6.5) @(10.0, 26.0, 9.5) (BoxFaces 4.0 1.0 3.0 { param($w,$h) GoldF $w $h })))
# Top crown spike
[void]$elems.Add((Make-Elem "key_top_spire" @(7.5, 27.5, 7.5) @(8.5, 29.0, 8.5) (BoxFaces 1.0 1.5 1.0 { param($w,$h) GoldF $w $h }) -rot ([ordered]@{ origin=@(8,28.25,8); axis="y"; angle=45 })))

# 3. Four Segmented Angled Obsidian Monolith Frame Arms (+-22.5 deg around Z!)
# Lower-left: pivot at bottom (6.5, 2.5, 8) -> tilts LEFT (-X) going UP => axis="z", angle=+22.5
[void]$elems.Add((Make-Elem "arm_ll" @(6.0, 2.5, 6.5) @(8.0, 14.5, 9.5) (BoxFaces 2.0 12.0 3.0 { param($w,$h) ObsF $w $h }) -rot ([ordered]@{ origin=@(7.0,2.5,8); axis="z"; angle=22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "arm_lr" @(8.0, 2.5, 6.5) @(10.0, 14.5, 9.5) (BoxFaces 2.0 12.0 3.0 { param($w,$h) ObsF $w $h }) -rot ([ordered]@{ origin=@(9.0,2.5,8); axis="z"; angle=-22.5 }) -inflate (-0.008)))
# Upper-left: pivot at top (7.0, 25.5, 8) -> tilts LEFT (-X) going DOWN => axis="z", angle=-22.5
[void]$elems.Add((Make-Elem "arm_ul" @(6.0, 13.5, 6.5) @(8.0, 25.5, 9.5) (BoxFaces 2.0 12.0 3.0 { param($w,$h) ObsF $w $h }) -rot ([ordered]@{ origin=@(7.0,25.5,8); axis="z"; angle=-22.5 }) -inflate (-0.008)))
[void]$elems.Add((Make-Elem "arm_ur" @(8.0, 13.5, 6.5) @(10.0, 25.5, 9.5) (BoxFaces 2.0 12.0 3.0 { param($w,$h) ObsF $w $h }) -rot ([ordered]@{ origin=@(9.0,25.5,8); axis="z"; angle=22.5 }) -inflate (-0.008)))

# Gold inlaid rune trims hugging the four angled monolith arms
foreach ($r in @(
    @("rune_ll", @(6.5, 5.5, 6.0), @(7.5, 11.5, 6.5), @(7.0,2.5,8), 22.5),
    @("rune_lr", @(8.5, 5.5, 6.0), @(9.5, 11.5, 6.5), @(9.0,2.5,8), -22.5),
    @("rune_ul", @(6.5, 16.5, 6.0), @(7.5, 22.5, 6.5), @(7.0,25.5,8), -22.5),
    @("rune_ur", @(8.5, 16.5, 6.0), @(9.5, 22.5, 6.5), @(9.0,25.5,8), 22.5),
    @("rune_ll_b", @(6.5, 5.5, 9.5), @(7.5, 11.5, 10.0), @(7.0,2.5,8), 22.5),
    @("rune_lr_b", @(8.5, 5.5, 9.5), @(9.5, 11.5, 10.0), @(9.0,2.5,8), -22.5),
    @("rune_ul_b", @(6.5, 16.5, 9.5), @(7.5, 22.5, 10.0), @(7.0,25.5,8), -22.5),
    @("rune_ur_b", @(8.5, 16.5, 9.5), @(9.5, 22.5, 10.0), @(9.0,25.5,8), 22.5)
)) {
    $rn = Make-Elem $r[0] $r[1] $r[2] (BoxFaces 1.0 6.0 0.5 { param($w,$h) RuneF $w $h }) -rot ([ordered]@{ origin=$r[3]; axis="z"; angle=$r[4] }) -light 14 -inflate (-0.015)
    $rn["shade"] = $false
    [void]$elems.Add($rn)
}

# Left & Right Horizontal Gold Anchor Clamps at the widest waist (y=12.5..15.5)
[void]$elems.Add((Make-Elem "waist_l_gold" @(1.5, 12.5, 6.0) @(3.5, 15.5, 10.0) (BoxFaces 2.0 3.0 4.0 { param($w,$h) GoldF $w $h })))
[void]$elems.Add((Make-Elem "waist_l_tip" @(0.5, 13.5, 7.0) @(1.5, 14.5, 9.0) (BoxFaces 1.0 1.0 2.0 { param($w,$h) ObsHiF $w $h })))
[void]$elems.Add((Make-Elem "waist_r_gold" @(12.5, 12.5, 6.0) @(14.5, 15.5, 10.0) (BoxFaces 2.0 3.0 4.0 { param($w,$h) GoldF $w $h })))
[void]$elems.Add((Make-Elem "waist_r_tip" @(14.5, 13.5, 7.0) @(15.5, 14.5, 9.0) (BoxFaces 1.0 1.0 2.0 { param($w,$h) ObsHiF $w $h })))

# 4. Detached Floating Angled Obsidian-and-Gold Anchor Shards (dynamic depth!)
[void]$elems.Add((Make-Elem "shard_ul_1" @(1.5, 20.5, 4.5) @(3.0, 23.0, 6.0) (BoxFaces 1.5 2.5 1.5 { param($w,$h) ObsHiF $w $h }) -rot ([ordered]@{ origin=@(2.25,21.75,5.25); axis="z"; angle=-22.5 })))
[void]$elems.Add((Make-Elem "shard_ul_cap" @(1.5, 22.5, 4.5) @(3.0, 23.0, 6.0) (BoxFaces 1.5 0.5 1.5 { param($w,$h) GoldF $w $h }) -rot ([ordered]@{ origin=@(2.25,21.75,5.25); axis="z"; angle=-22.5 }) -inflate 0.015))

[void]$elems.Add((Make-Elem "shard_ur_1" @(13.0, 19.5, 10.0) @(14.5, 22.0, 11.5) (BoxFaces 1.5 2.5 1.5 { param($w,$h) ObsHiF $w $h }) -rot ([ordered]@{ origin=@(13.75,20.75,10.75); axis="z"; angle=45 })))
[void]$elems.Add((Make-Elem "shard_ur_cap" @(13.0, 21.5, 10.0) @(14.5, 22.0, 11.5) (BoxFaces 1.5 0.5 1.5 { param($w,$h) GoldF $w $h }) -rot ([ordered]@{ origin=@(13.75,20.75,10.75); axis="z"; angle=45 }) -inflate 0.015))

[void]$elems.Add((Make-Elem "shard_ll_1" @(2.0, 5.5, 9.5) @(3.5, 8.0, 11.0) (BoxFaces 1.5 2.5 1.5 { param($w,$h) ObsHiF $w $h }) -rot ([ordered]@{ origin=@(2.75,6.75,10.25); axis="x"; angle=22.5 })))
[void]$elems.Add((Make-Elem "shard_ll_g" @(2.0, 5.5, 9.5) @(3.5, 6.0, 11.0) (BoxFaces 1.5 0.5 1.5 { param($w,$h) GoldF $w $h }) -rot ([ordered]@{ origin=@(2.75,6.75,10.25); axis="x"; angle=22.5 }) -inflate 0.015))

[void]$elems.Add((Make-Elem "shard_lr_1" @(12.5, 6.5, 5.0) @(14.0, 9.0, 6.5) (BoxFaces 1.5 2.5 1.5 { param($w,$h) ObsHiF $w $h }) -rot ([ordered]@{ origin=@(13.25,7.75,5.75); axis="y"; angle=45 })))
[void]$elems.Add((Make-Elem "shard_lr_g" @(12.5, 8.5, 5.0) @(14.0, 9.0, 6.5) (BoxFaces 1.5 0.5 1.5 { param($w,$h) GoldF $w $h }) -rot ([ordered]@{ origin=@(13.25,7.75,5.75); axis="y"; angle=45 }) -inflate 0.015))

# Tiny orbiting energy crystal motes
foreach ($m in @(
    @("mote_1", @(3.5, 16.5, 5.5), 1.0, 14),
    @("mote_2", @(12.0, 11.0, 10.5), 1.0, 14),
    @("mote_3", @(4.0, 9.5, 6.0), 1.0, 15),
    @("mote_4", @(11.5, 17.5, 5.5), 1.0, 15)
)) {
    $mp = $m[1]; $ms = $m[2]
    $mEl = Make-Elem $m[0] $mp @(($mp[0]+$ms), ($mp[1]+$ms), ($mp[2]+$ms)) (BoxFaces $ms $ms $ms { param($w,$h) GlowF $w $h }) -rot ([ordered]@{ origin=@(($mp[0]+0.5),($mp[1]+0.5),($mp[2]+0.5)); axis="y"; angle=45 }) -light $m[3]
    $mEl["shade"] = $false
    [void]$elems.Add($mEl)
}

# 5. Volumetric Swirling Cyan-Violet Portal Core (light_emission: 15, shade: false)
# Primary center cutout plane (12.0 x 24.0 voxels => UV 24x48 px at 0,36)
$pMain = [ordered]@{ north = FaceObj (Make-UV 0 36 24 48); south = FaceObj (Make-UV 0 36 24 48) }
$core1 = Make-Elem "portal_core_main" @(2.0, 2.0, 8.0) @(14.0, 26.0, 8.0) $pMain -light 15
$core1["shade"] = $false
[void]$elems.Add($core1)

# Secondary front & back echo cutout planes (8.0 x 16.0 voxels => UV 16x32 px at 28,36)
$pEcho = [ordered]@{ north = FaceObj (Make-UV 28 36 16 32); south = FaceObj (Make-UV 28 36 16 32) }
$echoF = Make-Elem "portal_echo_front" @(4.0, 6.0, 7.0) @(12.0, 22.0, 7.0) $pEcho -light 15
$echoF["shade"] = $false
[void]$elems.Add($echoF)

$echoB = Make-Elem "portal_echo_back" @(4.0, 6.0, 9.0) @(12.0, 22.0, 9.0) $pEcho -light 15
$echoB["shade"] = $false
[void]$elems.Add($echoB)

# Orthogonal side energy gleam ribbon so side profile also glows vividly!
$pSide = [ordered]@{ east = FaceObj (Make-UV 28 36 16 32); west = FaceObj (Make-UV 28 36 16 32) }
$echoSide = Make-Elem "portal_echo_side" @(8.0, 6.0, 4.0) @(8.0, 22.0, 12.0) $pSide -rot ([ordered]@{ origin=@(8,14,8); axis="y"; angle=45 }) -light 15
$echoSide["shade"] = $false
[void]$elems.Add($echoSide)

$model = [ordered]@{
    parent = "minecraft:block/block"
    textures = [ordered]@{
        "0" = "tomyen:block/return_rift_atlas"
        particle = "tomyen:block/return_rift_atlas"
    }
    elements = @($elems)
}

Audit-Model $model "return_rift"
$json = $model | ConvertTo-Json -Depth 10
[System.IO.File]::WriteAllText("$modDir\return_rift.json", $json)
Write-Host "Wrote $modDir\return_rift.json and $texDir\return_rift_atlas.png"
