# ==============================================================================
# Build Script: Hero 3D Remodel Pass — All 7 Trick & Transforming Weapons (9 Models)
# Mojang Jappa / Create-Mod Sculpted Voxel Craft
# - Strict 2.000 px/voxel (128x128 atlases), 0 mixels, 0 stretch
# - Every uninflated from/to coordinate is an exact multiple of 0.5 in [-16, 32]
# - Valid numeric angles ONLY (-45, -22.5, 0, 22.5, 45)
# - Audit-Model 0 violations enforced on ALL 9 model JSONs!
# ==============================================================================
$ErrorActionPreference = "Stop"

$toolsDir = Split-Path $PSScriptRoot -Parent
$rootDir  = Split-Path $toolsDir -Parent
. (Join-Path $toolsDir "jappa_3d_helpers.ps1")

$texDir = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $texDir | Out-Null
New-Item -ItemType Directory -Force -Path $modDir | Out-Null

# ==============================================================================
# Shelf Packer & Strict 0.5-Grid Geometry Helpers (2.000 px/voxel)
# ==============================================================================
function New-Packer([int]$W = 128, [int]$H = 128) {
    return @{ W = $W; H = $H; NextY = 1; Shelves = (New-Object System.Collections.ArrayList); Cache = @{} }
}
function Pack-Rect($pk, [int]$rw, [int]$rh, [string]$key = "") {
    if ($key -and $pk.Cache.ContainsKey($key)) { return $pk.Cache[$key] }
    $best = $null; $bestSlack = 9999
    foreach ($sh in $pk.Shelves) {
        if ($rh -le $sh.h -and ($sh.x + $rw + 1 -le $pk.W)) {
            $slack = $sh.h - $rh
            if ($slack -lt $bestSlack -and $slack -le 6) { $best = $sh; $bestSlack = $slack }
        }
    }
    if (-not $best) {
        foreach ($sh in $pk.Shelves) {
            if ($rh -le $sh.h -and ($sh.x + $rw + 1 -le $pk.W)) {
                $slack = $sh.h - $rh
                if ($slack -lt $bestSlack) { $best = $sh; $bestSlack = $slack }
            }
        }
    }
    if (-not $best) {
        if ($pk.NextY + $rh + 1 -gt $pk.H) {
            throw "Atlas overflow packing ${rw}x${rh} (key='$key') at y=$($pk.NextY)!"
        }
        $best = @{ y = $pk.NextY; h = $rh; x = 1 }
        [void]$pk.Shelves.Add($best)
        $pk.NextY += $rh + 1
    }
    $r = @{ x = $best.x; y = $best.y; w = $rw; h = $rh; isNew = $true }
    $best.x += $rw + 1
    if ($key) { $pk.Cache[$key] = @{ x = $r.x; y = $r.y; w = $r.w; h = $r.h; isNew = $false } }
    return $r
}
function Snap05([double]$v) { return [Math]::Round($v * 2.0) / 2.0 }
function Assert-HalfGrid([string]$name, [double[]]$from, [double[]]$to, $rot = $null) {
    if ($from.Count -ne 3 -or $to.Count -ne 3) { throw "Element '$name': from/to must have 3 elements!" }
    for ($i = 0; $i -lt 3; $i++) {
        foreach ($v in @($from[$i], $to[$i])) {
            if ([Math]::Abs($v * 2.0 - [Math]::Round($v * 2.0)) -gt 1e-6) {
                throw "Element '$name': coord $v is NOT an exact multiple of 0.5!"
            }
            if ($v -lt -16.0 -or $v -gt 32.0) {
                throw "Element '$name': coord $v outside [-16, 32]!"
            }
        }
        if ($to[$i] -le $from[$i]) {
            throw "Element '$name': non-positive extent on axis $i ($($from[$i])..$($to[$i]))!"
        }
    }
    if ($rot) {
        if ($rot.origin.Count -ne 3) { throw "Element '$name': rotation.origin must have 3 elements!" }
        $validAngles = @(-45.0, -22.5, 0.0, 22.5, 45.0)
        if ($validAngles -notcontains [double]$rot.angle) {
            throw "Element '$name': invalid rotation angle $($rot.angle)!"
        }
    }
}
function Make-Rot([string]$axis, [double]$angle, [double[]]$origin) {
    return [ordered]@{ axis = $axis; angle = $angle; origin = $origin }
}
function Save-Utf8NoBom([string]$path, [string]$content) {
    $enc = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $content, $enc)
}
function New-CustomFace($pk, $bmp, [int]$pw, [int]$ph, [string]$key, [scriptblock]$painter) {
    $r = Pack-Rect $pk $pw $ph $key
    if ($r.isNew) { & $painter $bmp $r.x $r.y $pw $ph }
    return FaceObj (Make-UV $r.x $r.y $pw $ph)
}

function Add-Cube {
    param(
        $pk, $bmp, [string]$name, [double[]]$from, [double[]]$to, [string[]]$pal,
        [string]$matKey = "mat", $rot = $null, [int]$light = 0, [double]$inflate = 0.0,
        [int]$seed = 1, [bool]$softBevel = $true, [bool]$aoBottom = $false, [bool]$aoTop = $false,
        [bool]$diagSheen = $true, [bool]$woodGrain = $false, [bool]$glow = $false,
        [string[]]$onlyFaces = $null, [string[]]$skipFaces = $null, $customFaces = $null
    )
    Assert-HalfGrid $name $from $to $rot
    $dx = Snap05 ($to[0] - $from[0]); $dy = Snap05 ($to[1] - $from[1]); $dz = Snap05 ($to[2] - $from[2])
    $faces = [ordered]@{}
    $dirs = if ($onlyFaces) { $onlyFaces } else { @("north","south","east","west","up","down") }
    foreach ($dir in $dirs) {
        if ($skipFaces -and ($skipFaces -contains $dir)) { continue }
        if ($customFaces -and $customFaces.ContainsKey($dir)) { $faces[$dir] = $customFaces[$dir]; continue }
        switch ($dir) {
            "north" { $fw = $dx; $fh = $dy }
            "south" { $fw = $dx; $fh = $dy }
            "east"  { $fw = $dz; $fh = $dy }
            "west"  { $fw = $dz; $fh = $dy }
            "up"    { $fw = $dx; $fh = $dz }
            "down"  { $fw = $dx; $fh = $dz }
        }
        $pw = [int][Math]::Round($fw * 2); $ph = [int][Math]::Round($fh * 2)
        if ($pw -le 0 -or $ph -le 0) { continue }
        $key = "${matKey}_${pw}x${ph}"
        if ($glow) { $key += "_glow" }
        if ($aoBottom -and ($dir -in @("north","south","east","west"))) { $key += "_aob" }
        if ($aoTop -and ($dir -in @("north","south","east","west"))) { $key += "_aot" }
        $r = Pack-Rect $pk $pw $ph $key
        if ($r.isNew) {
            if ($glow) {
                Paint-GlowCore $bmp $r.x $r.y $pw $ph $pal
            } else {
                Paint-JappaPlate $bmp $r.x $r.y $pw $ph $pal -seed ($seed + $pw*3 + $ph*7) `
                    -diagSheen $diagSheen -softBevel $softBevel -woodGrain $woodGrain `
                    -aoBottom ($aoBottom -and ($dir -in @("north","south","east","west"))) `
                    -aoTop ($aoTop -and ($dir -in @("north","south","east","west")))
            }
        }
        $faces[$dir] = FaceObj (Make-UV $r.x $r.y $pw $ph)
    }
    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

function Write-WeaponModel([string]$id, [string]$texName, $elems, $display) {
    $m = [ordered]@{
        credit       = "tomyen $id - Mojang Jappa Hero 3D (build_trick_weapons.ps1)"
        texture_size = @(128, 128)
        textures     = [ordered]@{
            "0"      = "tomyen:item/$texName"
            particle = "tomyen:item/$texName"
        }
        elements     = $elems
        display      = $display
    }
    Audit-Model $m $id
    Save-Utf8NoBom (Join-Path $modDir "$id.json") ($m | ConvertTo-Json -Depth 14)
}

# ==============================================================================
# Shared Bespoke Palettes (Calm 5-Tone Hue-Shifted Mojang Jappa Ramps)
# ==============================================================================
$PAL_GOLD_VEGAS   = @("#6e4912", "#a36e1c", "#d49f2e", "#f2c852", "#fff2a3")
$PAL_BRASS_AGED   = @("#4f3412", "#78511c", "#a37328", "#cc993d", "#ebd075")
$PAL_CRIMSON_ENAM = @("#470d17", "#731724", "#a32333", "#cf3c49", "#ed6b70")
$PAL_MAHOGANY     = @("#30130c", "#522115", "#783220", "#9e4830", "#c2674c")
$PAL_FAE_SILVER   = @("#556678", "#768ba1", "#9cb4c9", "#c7dce8", "#eef7ff")
$PAL_FAE_STEEL    = @("#2a3444", "#3d4c63", "#556885", "#748aa8", "#9bb3cf")
$PAL_FAE_LEATHER  = @("#1f2230", "#30354a", "#444b66", "#5c6587", "#7a84a8")
$PAL_FAE_CYAN     = @("#0f6170", "#1999a8", "#3ad4de", "#8cf5fa", "#e3ffff")
$PAL_VOID_OBSID   = @("#140d21", "#231738", "#352454", "#4f377a", "#7053a6")
$PAL_VOID_GLOW    = @("#45167a", "#7124b8", "#a442ed", "#d485ff", "#fae0ff")
$PAL_YANK_RED     = @("#6e1414", "#ab241c", "#e64527", "#ff8047", "#ffd8a1")
$PAL_SAW_FIRE     = @("#751a0c", "#b83112", "#ed5a1c", "#ff9433", "#ffe680")
$PAL_DURALUMIN    = @("#55606b", "#75828f", "#9aa8b5", "#c2cdd9", "#e6eef5")
$PAL_SOUL_STEEL   = @("#202633", "#323c4f", "#48566e", "#667996", "#8fa5c4")
$PAL_REAPER_BLADE = @("#445766", "#637d8f", "#8aa8ba", "#b6d4e3", "#e3f5fc")
$PAL_SOUL_WOOD    = @("#24201f", "#383230", "#4f4744", "#695f5b", "#857a75")
$PAL_BONE_TRIM    = @("#696354", "#8f8875", "#b5ad98", "#d6ceb8", "#ede8d5")
$PAL_SOUL_FLAME   = @("#0e5c6e", "#1a92ab", "#38cce0", "#87f4fc", "#e0ffff")
$PAL_HAZARD_YEL   = @("#73530c", "#a87b14", "#d9a721", "#f5cb3d", "#ffea82")

# Shared Display Transforms
$DISP_PISTOL = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 0.2, 2.5);   scale = @(0.72, 0.72, 0.72) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 0.2, 2.5);   scale = @(0.72, 0.72, 0.72) }
    firstperson_righthand = [ordered]@{ rotation = @(0, -4, 0);   translation = @(-0.5, 3.2, -1.0); scale = @(0.72, 0.72, 0.72) }
    firstperson_lefthand  = [ordered]@{ rotation = @(0, -4, 0);   translation = @(-0.5, 3.2, -1.0); scale = @(0.72, 0.72, 0.72) }
    gui                   = [ordered]@{ rotation = @(0, -90, 0);  translation = @(-3.5, 0.8, 0.0);  scale = @(1.12, 1.12, 1.12) }
    ground                = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 2.2, 1.8);   scale = @(0.55, 0.55, 0.55) }
    fixed                 = [ordered]@{ rotation = @(0, 90, 0);   translation = @(3.5, 0.8, 0.0);   scale = @(1.12, 1.12, 1.12) }
}
$DISP_HOOK_GUN = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 0.0, 2.0);   scale = @(0.68, 0.68, 0.68) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 0.0, 2.0);   scale = @(0.68, 0.68, 0.68) }
    firstperson_righthand = [ordered]@{ rotation = @(0, -5, 0);   translation = @(-0.6, 2.6, -1.2); scale = @(0.68, 0.68, 0.68) }
    firstperson_lefthand  = [ordered]@{ rotation = @(0, -5, 0);   translation = @(-0.6, 2.6, -1.2); scale = @(0.68, 0.68, 0.68) }
    gui                   = [ordered]@{ rotation = @(18, -58, -14); translation = @(-0.8, 0.4, 0.0); scale = @(0.86, 0.86, 0.86) }
    ground                = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 2.2, 1.0);   scale = @(0.48, 0.48, 0.48) }
    fixed                 = [ordered]@{ rotation = @(0, 90, 0);   translation = @(1.5, 0.4, 0.0);   scale = @(0.86, 0.86, 0.86) }
}
$DISP_SABRE = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 4.0, 1.0);   scale = @(0.92, 0.92, 0.92) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 4.0, 1.0);   scale = @(0.92, 0.92, 0.92) }
    firstperson_righthand = [ordered]@{ rotation = @(-10, -5, 6); translation = @(1.4, 2.8, -0.5);  scale = @(0.85, 0.85, 0.85) }
    firstperson_lefthand  = [ordered]@{ rotation = @(-10, 5, -6); translation = @(1.4, 2.8, -0.5);  scale = @(0.85, 0.85, 0.85) }
    gui                   = [ordered]@{ rotation = @(0, -90, 42); translation = @(-1.0, -1.0, 0.0); scale = @(0.76, 0.76, 0.76) }
    ground                = [ordered]@{ rotation = @(0, 0, 45);   translation = @(0.0, 3.0, 0.0);   scale = @(0.50, 0.50, 0.50) }
    fixed                 = [ordered]@{ rotation = @(0, 90, -42); translation = @(1.0, -1.0, 0.0);  scale = @(0.78, 0.78, 0.78) }
}
$DISP_GLAIVE = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 4.5, 1.0);   scale = @(0.98, 0.98, 0.98) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 4.5, 1.0);   scale = @(0.98, 0.98, 0.98) }
    firstperson_righthand = [ordered]@{ rotation = @(-14, -6, 6); translation = @(1.6, 1.8, -1.2);  scale = @(0.85, 0.85, 0.85) }
    firstperson_lefthand  = [ordered]@{ rotation = @(-14, 6, -6); translation = @(1.6, 1.8, -1.2);  scale = @(0.85, 0.85, 0.85) }
    gui                   = [ordered]@{ rotation = @(0, -90, 45); translation = @(-0.4, -0.4, 0.0); scale = @(0.50, 0.50, 0.50) }
    ground                = [ordered]@{ rotation = @(0, 0, 45);   translation = @(0.0, 4.0, 0.0);   scale = @(0.42, 0.42, 0.42) }
    fixed                 = [ordered]@{ rotation = @(0, 90, -45); translation = @(0.4, -0.4, 0.0);  scale = @(0.54, 0.54, 0.54) }
}
$DISP_FLAIL = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 3.6, 1.2);   scale = @(0.88, 0.88, 0.88) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 3.6, 1.2);   scale = @(0.88, 0.88, 0.88) }
    firstperson_righthand = [ordered]@{ rotation = @(-8, -8, 4);  translation = @(1.4, 2.2, -0.6);  scale = @(0.82, 0.82, 0.82) }
    firstperson_lefthand  = [ordered]@{ rotation = @(-8, 8, -4);  translation = @(1.4, 2.2, -0.6);  scale = @(0.82, 0.82, 0.82) }
    gui                   = [ordered]@{ rotation = @(15, -72, 22); translation = @(0.8, 0.6, 0.0);  scale = @(0.80, 0.80, 0.80) }
    ground                = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 2.6, 0.0);   scale = @(0.52, 0.52, 0.52) }
    fixed                 = [ordered]@{ rotation = @(0, 90, 0);   translation = @(-1.0, 0.6, 0.0);  scale = @(0.82, 0.82, 0.82) }
}
$DISP_SAW = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 80);   translation = @(0.0, 1.0, 0.8);   scale = @(0.72, 0.72, 0.72) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, -80);  translation = @(0.0, 1.0, 0.8);   scale = @(0.72, 0.72, 0.72) }
    firstperson_righthand = [ordered]@{ rotation = @(8, -12, 72); translation = @(1.4, 2.2, -0.8);  scale = @(0.68, 0.68, 0.68) }
    firstperson_lefthand  = [ordered]@{ rotation = @(8, 12, -72); translation = @(1.4, 2.2, -0.8);  scale = @(0.68, 0.68, 0.68) }
    gui                   = [ordered]@{ rotation = @(16, -72, 0); translation = @(0.0, 0.0, 0.0);   scale = @(0.92, 0.92, 0.92) }
    ground                = [ordered]@{ rotation = @(0, 0, 90);   translation = @(0.0, 2.4, 0.0);   scale = @(0.54, 0.54, 0.54) }
    fixed                 = [ordered]@{ rotation = @(0, 90, 0);   translation = @(0.0, 0.0, 0.0);   scale = @(0.96, 0.96, 0.96) }
}
$DISP_SCYTHE = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 3.2, 1.2);   scale = @(0.96, 0.96, 0.96) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 3.2, 1.2);   scale = @(0.96, 0.96, 0.96) }
    firstperson_righthand = [ordered]@{ rotation = @(-8, -8, 6);  translation = @(1.6, 1.2, -1.0);  scale = @(0.80, 0.80, 0.80) }
    firstperson_lefthand  = [ordered]@{ rotation = @(-8, 8, -6);  translation = @(1.6, 1.2, -1.0);  scale = @(0.80, 0.80, 0.80) }
    gui                   = [ordered]@{ rotation = @(0, -90, 32); translation = @(-0.8, 0.2, 0.0);  scale = @(0.58, 0.58, 0.58) }
    ground                = [ordered]@{ rotation = @(0, 0, 35);   translation = @(0.0, 3.8, 0.0);   scale = @(0.44, 0.44, 0.44) }
    fixed                 = [ordered]@{ rotation = @(0, 90, -32); translation = @(0.8, 0.2, 0.0);   scale = @(0.62, 0.62, 0.62) }
}
$DISP_LANCE = [ordered]@{
    thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 2.2, 1.2);   scale = @(0.92, 0.92, 0.92) }
    thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0.0, 2.2, 1.2);   scale = @(0.92, 0.92, 0.92) }
    firstperson_righthand = [ordered]@{ rotation = @(-18, -6, 6); translation = @(1.4, 1.4, -0.8);  scale = @(0.80, 0.80, 0.80) }
    firstperson_lefthand  = [ordered]@{ rotation = @(-18, 6, -6); translation = @(1.4, 1.4, -0.8);  scale = @(0.80, 0.80, 0.80) }
    gui                   = [ordered]@{ rotation = @(0, -90, 42); translation = @(-1.2, -1.2, 0.0); scale = @(0.66, 0.66, 0.66) }
    ground                = [ordered]@{ rotation = @(0, 0, 45);   translation = @(0.0, 3.2, 0.0);   scale = @(0.46, 0.46, 0.46) }
    fixed                 = [ordered]@{ rotation = @(0, 90, -42); translation = @(1.2, -1.2, 0.0);  scale = @(0.70, 0.70, 0.70) }
}

# ==============================================================================
# 1. COIN-TOSS PISTOL (Casino Marksman Revolver — Crimson & Gold Octagonal Barrel)
# Centered on cx = 7.75 (exact 0.5 grid for 0.5 / 1.5 / 2.5 widths)
# ==============================================================================
function Build-CoinTossPistol {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Dark gun-bore muzzle crown face (3x3 px -> 1.5x1.5 voxels)
    $boreFace = New-CustomFace $pk $bmp 3 3 "pistol_bore_3x3" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        $dk = HexColor "#140c0a"
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -eq 1 -and $j -eq 1) { $dk } elseif ($j -eq 0) { $g[4] } elseif ($j -eq 2) { $g[1] } else { $g[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Fluted octagonal gold revolver cylinder flank (6x5 px -> 3.0x2.5 voxels)
    $cylSide = New-CustomFace $pk $bmp 6 5 "cyl_flute_6x5" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $flute = ($i -ge 1 -and $i -le 4 -and ($j -eq 1 -or $j -eq 3))
            $c = if ($flute) { $g[0] } elseif ($j -eq 0) { $g[4] } elseif ($j -eq 2) { $g[3] } elseif ($j -eq 4) { $g[1] } else { $g[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Vented top barrel rib flank (13x1 px -> 6.5x0.5 voxels)
    $ventRib = New-CustomFace $pk $bmp 13 1 "vent_rib_13x1" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        $dk = HexColor "#1c120d"
        for ($i=0;$i -lt $w;$i++) {
            $isSlot = ($i -ge 2 -and $i -le 10 -and ($i % 3 -ne 0))
            Set-Px $b ($x+$i) $y $(if ($isSlot) { $dk } else { $g[3] })
        }
    }
    # Crimson enameled barrel side inlay with gold filigree borders (11x1 px -> 5.5x0.5 voxels)
    $crimInlay = New-CustomFace $pk $bmp 11 1 "crim_inlay_11x1" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS   | ForEach-Object { HexColor $_ })
        $r = @($PAL_CRIMSON_ENAM | ForEach-Object { HexColor $_ })
        for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -eq 0 -or $i -eq ($w-1)) { $g[3] } elseif ($i -eq 5) { $g[2] } elseif ($i % 2 -eq 0) { $r[3] } else { $r[2] }
            Set-Px $b ($x+$i) $y $c
        }
    }
    # Engraved crimson-and-gold recoil shield side panel (2x6 px -> 1.0x3.0 voxels)
    $shieldSide = New-CustomFace $pk $bmp 2 6 "shield_side_2x6" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS   | ForEach-Object { HexColor $_ })
        $r = @($PAL_CRIMSON_ENAM | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($j -eq 0) { $g[4] } elseif ($j -eq ($h-1)) { $g[1] } elseif ($j -eq 2 -or $j -eq 3) { if ($i -eq 0) { $r[3] } else { $r[2] } } else { $g[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Sculpted mahogany-and-crimson checkered pistol grip scales (4x11 px -> 2.0x5.5 voxels)
    $gripScale = New-CustomFace $pk $bmp 4 11 "grip_scale_4x11" { param($b,$x,$y,$w,$h)
        $m = @($PAL_MAHOGANY     | ForEach-Object { HexColor $_ })
        $r = @($PAL_CRIMSON_ENAM | ForEach-Object { HexColor $_ })
        $g = @($PAL_GOLD_VEGAS   | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            if (($i -eq 1 -or $i -eq 2) -and $j -eq 5) { Set-Px $b ($x+$i) ($y+$j) $g[3] }
            elseif ($j -eq 0 -or $j -eq ($h-1)) { Set-Px $b ($x+$i) ($y+$j) $m[1] }
            elseif (($i -eq 1 -or $i -eq 2) -and $j -ge 2 -and $j -le 8) { Set-Px $b ($x+$i) ($y+$j) $(if ((($i+$j) % 2) -eq 0) { $r[3] } else { $r[2] }) }
            else { Set-Px $b ($x+$i) ($y+$j) $(if ((($i+$j) % 2) -eq 0) { $m[3] } else { $m[2] }) }
        }}
    }

    # --- Tapered Vented Crimson-and-Gold Octagonal Barrel (z = -7.0..0.5, cy = 10.25) ---
    [void]$e.Add((Add-Cube $pk $bmp "barrel_core_0"  @(7.0, 9.5, -6.5) @(8.5, 11.0, 0.5) $PAL_GOLD_VEGAS "ctp_b0" -seed 11 -customFaces @{ north = $boreFace }))
    [void]$e.Add((Add-Cube $pk $bmp "barrel_core_45" @(7.0, 9.5, -6.0) @(8.5, 11.0, 0.5) $PAL_GOLD_VEGAS "ctp_b45" -seed 12 -rot (Make-Rot "z" 45 @(7.75, 10.25, -2.75)) -inflate (-0.012) -skipFaces @("north","south")))
    # Crimson enameled barrel side flutes
    [void]$e.Add((Add-Cube $pk $bmp "barrel_crim_l"  @(6.5, 10.0, -5.5) @(7.0, 10.5, 0.0) $PAL_CRIMSON_ENAM "ctp_cr" -seed 13 -customFaces @{ west = $crimInlay }))
    [void]$e.Add((Add-Cube $pk $bmp "barrel_crim_r"  @(8.5, 10.0, -5.5) @(9.0, 10.5, 0.0) $PAL_CRIMSON_ENAM "ctp_cr" -seed 14 -customFaces @{ east = $crimInlay }))
    # Ventilated top rib + under-barrel shroud & ejector rod
    [void]$e.Add((Add-Cube $pk $bmp "vent_rib"       @(7.5, 11.0, -6.5) @(8.0, 11.5, 0.0) $PAL_GOLD_VEGAS "ctp_vr" -seed 15 -customFaces @{ west = $ventRib; east = $ventRib }))
    [void]$e.Add((Add-Cube $pk $bmp "underlug"       @(7.0, 9.0, -5.5)  @(8.5, 9.5, 0.5)  $PAL_BRASS_AGED "ctp_ul" -seed 16 -aoTop $true))
    [void]$e.Add((Add-Cube $pk $bmp "ejector_rod"    @(7.5, 8.5, -5.0)  @(8.0, 9.0, 0.0)  $PAL_GOLD_VEGAS "ctp_ej" -seed 17 -aoTop $true))
    # Clean solid muzzle crown & angled ramp front sight
    [void]$e.Add((Add-Cube $pk $bmp "muzzle_crown_0" @(7.0, 9.5, -7.0)  @(8.5, 11.0, -6.5) $PAL_GOLD_VEGAS "ctp_mz" -seed 18 -customFaces @{ north = $boreFace }))
    [void]$e.Add((Add-Cube $pk $bmp "front_sight"    @(7.5, 11.5, -6.5) @(8.0, 12.5, -5.5) $PAL_GOLD_VEGAS "ctp_fs" -seed 20 -rot (Make-Rot "x" -22.5 @(7.75, 11.5, -6.0)) -inflate (-0.008)))

    # --- Engraved Brass Frame & Fluted Octagonal Gold Cylinder (z = 0.5..6.0) ---
    [void]$e.Add((Add-Cube $pk $bmp "top_strap"      @(7.0, 11.0, 0.5)  @(8.5, 11.5, 5.0) $PAL_GOLD_VEGAS "ctp_ts" -seed 21))
    [void]$e.Add((Add-Cube $pk $bmp "rear_sight_l"   @(7.0, 11.5, 4.0)  @(7.5, 12.0, 4.5) $PAL_GOLD_VEGAS "ctp_rs" -seed 22))
    [void]$e.Add((Add-Cube $pk $bmp "rear_sight_r"   @(8.0, 11.5, 4.0)  @(8.5, 12.0, 4.5) $PAL_GOLD_VEGAS "ctp_rs" -seed 23))
    [void]$e.Add((Add-Cube $pk $bmp "lower_frame"    @(7.0, 8.0, 0.5)   @(8.5, 9.0, 5.0)  $PAL_BRASS_AGED "ctp_lf" -seed 24))
    [void]$e.Add((Add-Cube $pk $bmp "cylinder_0"     @(6.5, 9.0, 1.0)   @(9.0, 11.5, 4.0) $PAL_GOLD_VEGAS "ctp_c0" -seed 25 -customFaces @{ west = $cylSide; east = $cylSide }))
    [void]$e.Add((Add-Cube $pk $bmp "cylinder_45"    @(6.5, 9.0, 1.0)   @(9.0, 11.5, 4.0) $PAL_GOLD_VEGAS "ctp_c45" -seed 26 -rot (Make-Rot "z" 45 @(7.75, 10.25, 2.5)) -inflate (-0.014) -skipFaces @("north","south")))
    # Recoil shield + engraved crimson frame cheeks + swept rear tang
    [void]$e.Add((Add-Cube $pk $bmp "recoil_shield"  @(6.5, 8.5, 4.0)   @(9.0, 11.5, 5.0) $PAL_GOLD_VEGAS "ctp_sh" -seed 27 -customFaces @{ west = $shieldSide; east = $shieldSide }))
    [void]$e.Add((Add-Cube $pk $bmp "frame_tang"     @(7.0, 8.5, 5.0)   @(8.5, 11.0, 6.0) $PAL_BRASS_AGED "ctp_tg" -seed 28))
    [void]$e.Add((Add-Cube $pk $bmp "cheek_crim_l"   @(6.5, 9.0, 5.0)   @(7.0, 10.5, 6.0) $PAL_CRIMSON_ENAM "ctp_ck" -seed 29))
    [void]$e.Add((Add-Cube $pk $bmp "cheek_crim_r"   @(8.5, 9.0, 5.0)   @(9.0, 10.5, 6.0) $PAL_CRIMSON_ENAM "ctp_ck" -seed 30))

    # --- Sculpted Two-Part Cocked Brass Hammer ---
    [void]$e.Add((Add-Cube $pk $bmp "hammer_body"    @(7.5, 10.5, 5.0)  @(8.0, 12.0, 6.0) $PAL_GOLD_VEGAS "ctp_hm" -seed 31 -rot (Make-Rot "x" 22.5 @(7.75, 10.5, 5.5)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "hammer_spur"    @(7.5, 11.5, 5.5)  @(8.0, 12.5, 6.5) $PAL_GOLD_VEGAS "ctp_hs" -seed 32 -rot (Make-Rot "x" 45 @(7.75, 11.5, 5.5)) -inflate (-0.012)))

    # --- Curved Brass Trigger Guard & Swept Trigger ---
    [void]$e.Add((Add-Cube $pk $bmp "guard_front"    @(7.5, 6.5, 1.5)   @(8.0, 8.0, 2.0)  $PAL_GOLD_VEGAS "ctp_gd" -seed 33 -rot (Make-Rot "x" -22.5 @(7.75, 8.0, 1.5)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "guard_bot"      @(7.5, 6.0, 2.0)   @(8.0, 6.5, 4.5)  $PAL_GOLD_VEGAS "ctp_gd" -seed 34))
    [void]$e.Add((Add-Cube $pk $bmp "guard_back"     @(7.5, 6.5, 4.0)   @(8.0, 8.0, 4.5)  $PAL_GOLD_VEGAS "ctp_gd" -seed 35 -rot (Make-Rot "x" 22.5 @(7.75, 8.0, 4.5)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "trigger"        @(7.5, 6.5, 2.5)   @(8.0, 8.0, 3.0)  $PAL_GOLD_VEGAS "ctp_tr" -seed 36 -rot (Make-Rot "x" -22.5 @(7.75, 8.0, 2.75)) -inflate (-0.008)))

    # --- Sculpted Angled Mahogany-and-Crimson Revolver Grip (-22.5 deg, shared origin) ---
    $gripOrig = @(7.75, 8.5, 5.5)
    [void]$e.Add((Add-Cube $pk $bmp "grip_frame"     @(7.0, 2.5, 4.5)   @(8.5, 8.5, 6.5)  $PAL_GOLD_VEGAS "ctp_gf" -seed 37 -rot (Make-Rot "x" -22.5 $gripOrig) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "grip_scale_l"   @(6.5, 2.5, 4.5)   @(7.0, 8.0, 6.5)  $PAL_MAHOGANY   "ctp_gs" -seed 38 -rot (Make-Rot "x" -22.5 $gripOrig) -inflate (-0.010) -customFaces @{ west = $gripScale }))
    [void]$e.Add((Add-Cube $pk $bmp "grip_scale_r"   @(8.5, 2.5, 4.5)   @(9.0, 8.0, 6.5)  $PAL_MAHOGANY   "ctp_gs" -seed 39 -rot (Make-Rot "x" -22.5 $gripOrig) -inflate (-0.010) -customFaces @{ east = $gripScale }))
    [void]$e.Add((Add-Cube $pk $bmp "grip_pommel"    @(6.5, 2.0, 4.5)   @(9.0, 2.5, 7.0)  $PAL_GOLD_VEGAS "ctp_pm" -seed 40 -rot (Make-Rot "x" -22.5 $gripOrig) -inflate (-0.014)))
    [void]$e.Add((Add-Cube $pk $bmp "lanyard_ring"   @(7.5, 1.5, 5.5)   @(8.0, 2.0, 6.5)  $PAL_BRASS_AGED "ctp_lr" -seed 41 -rot (Make-Rot "x" -22.5 $gripOrig) -inflate (-0.016)))

    $bmp.Save((Join-Path $texDir "coin_toss_pistol.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "coin_toss_pistol" "coin_toss_pistol" $e $DISP_PISTOL
}

# ==============================================================================
# 2 & 3. SWITCH-GLAIVE (Sabre Form + Extended Glaive Form)
# Centered on cx = 7.75 (exact 0.5 grid for 0.5 blades, 1.5 shafts/guards)
# ==============================================================================
function Build-SwitchGlaive {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128

    # Custom wrapped leather hilt with silver diagonal bindings (2x9 px -> 1.0x4.5 voxels)
    $wrapTex = New-CustomFace $pk $bmp 2 9 "sg_wrap_2x9" { param($b,$x,$y,$w,$h)
        $l = @($PAL_FAE_LEATHER | ForEach-Object { HexColor $_ })
        $s = @($PAL_FAE_SILVER  | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $wire = (($j + $i) % 3 -eq 0)
            $c = if ($wire) { $s[2] } elseif ($i -eq 0) { $l[3] } else { $l[1] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom graceful sabre blade flank with fuller & razor bevel (5x12 px -> 2.5x6.0 voxels)
    $sabreFlank = New-CustomFace $pk $bmp 5 12 "sg_sabre_5x12" { param($b,$x,$y,$w,$h)
        $s = @($PAL_FAE_SILVER | ForEach-Object { HexColor $_ })
        $d = @($PAL_FAE_STEEL  | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -eq 0) { $s[4] }
                 elseif ($i -eq 1) { $s[3] }
                 elseif ($i -eq 2) { if ($j -ge 1 -and $j -le 10) { $d[3] } else { $s[2] } }
                 elseif ($i -eq 3) { $s[2] }
                 else { $d[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom wide crescent glaive blade flank with runic cyan channel & bright silver edge (7x13 px -> 3.5x6.5 voxels)
    $glaiveFlank = New-CustomFace $pk $bmp 7 13 "sg_glaive_7x13" { param($b,$x,$y,$w,$h)
        $s = @($PAL_FAE_SILVER | ForEach-Object { HexColor $_ })
        $d = @($PAL_FAE_STEEL  | ForEach-Object { HexColor $_ })
        $c = @($PAL_FAE_CYAN   | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $col = if ($i -eq 0) { $c[4] }
                   elseif ($i -eq 1) { $s[4] }
                   elseif ($i -eq 2) { $s[3] }
                   elseif ($i -eq 3) { if ($j -ge 2 -and $j -le 10 -and ($j % 2 -eq 0)) { $c[3] } else { $s[2] } }
                   elseif ($i -eq 4) { if ($j -ge 3 -and $j -le 9 -and ($j % 3 -eq 1)) { $c[2] } else { $d[3] } }
                   elseif ($i -eq 5) { $d[2] }
                   else { $d[1] }
            Set-Px $b ($x+$i) ($y+$j) $col
        }}
    }
    # Custom upper glaive blade flank (6x9 px -> 3.0x4.5 voxels)
    $glaiveUpper = New-CustomFace $pk $bmp 6 9 "sg_glup_6x9" { param($b,$x,$y,$w,$h)
        $s = @($PAL_FAE_SILVER | ForEach-Object { HexColor $_ })
        $d = @($PAL_FAE_STEEL  | ForEach-Object { HexColor $_ })
        $c = @($PAL_FAE_CYAN   | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $col = if ($i -eq 0) { $c[4] }
                   elseif ($i -eq 1) { $s[4] }
                   elseif ($i -eq 2) { if ($j -ge 1 -and $j -le 6 -and ($j % 2 -eq 1)) { $c[3] } else { $s[3] } }
                   elseif ($i -eq 3) { $s[2] }
                   elseif ($i -eq 4) { $d[3] }
                   else { $d[1] }
            Set-Px $b ($x+$i) ($y+$j) $col
        }}
    }

    # --- A. SABRE FORM (switch_glaive_sabre) ---
    $sab = New-Object System.Collections.ArrayList
    # Pommel crystal & sculpted flared silver pommel
    [void]$sab.Add((Add-Cube $pk $bmp "pommel_gem"   @(7.5, -0.5, 7.5) @(8.0, 0.5, 8.5)  $PAL_FAE_CYAN   "sg_gem" -glow $true -light 12))
    [void]$sab.Add((Add-Cube $pk $bmp "pommel_cap"   @(7.0, 0.5, 7.0)  @(8.5, 1.5, 9.0)  $PAL_FAE_SILVER "sg_pm"  -seed 31))
    [void]$sab.Add((Add-Cube $pk $bmp "pommel_bevel" @(7.0, 1.0, 7.5)  @(8.5, 2.0, 8.5)  $PAL_FAE_STEEL  "sg_pmb" -seed 32 -rot (Make-Rot "y" 45 @(7.75, 1.5, 8.0)) -inflate (-0.010)))
    # Wrapped ergonomic hilt
    [void]$sab.Add((Add-Cube $pk $bmp "hilt_grip"    @(7.0, 1.5, 7.5)  @(8.5, 6.0, 8.5)  $PAL_FAE_LEATHER "sg_grp" -seed 33 -customFaces @{ west = $wrapTex; east = $wrapTex }))
    # Swept S-curved steel knuckle guard (pommel -> front bow -> front quillon, seamless!)
    [void]$sab.Add((Add-Cube $pk $bmp "knuckle_low"  @(7.5, 1.0, 5.0)  @(8.0, 1.5, 7.5)  $PAL_FAE_SILVER "sg_kn1" -seed 34 -rot (Make-Rot "x" 22.5 @(7.75, 1.25, 7.0)) -inflate (-0.008)))
    [void]$sab.Add((Add-Cube $pk $bmp "knuckle_mid"  @(7.5, 2.0, 5.0)  @(8.0, 6.0, 5.5)  $PAL_FAE_SILVER "sg_kn2" -seed 35))
    [void]$sab.Add((Add-Cube $pk $bmp "knuckle_top"  @(7.5, 5.5, 5.0)  @(8.0, 6.5, 6.5)  $PAL_FAE_SILVER "sg_kn3" -seed 36 -rot (Make-Rot "x" -22.5 @(7.75, 6.0, 5.25)) -inflate (-0.008)))
    # Ornate swept steel handguard cradling faceted glowing teal fae gem (light 12)
    [void]$sab.Add((Add-Cube $pk $bmp "guard_core"   @(7.0, 6.0, 6.5)  @(8.5, 7.5, 9.5)  $PAL_FAE_SILVER "sg_gd"  -seed 37))
    [void]$sab.Add((Add-Cube $pk $bmp "guard_bezel"  @(6.5, 6.0, 7.0)  @(9.0, 7.5, 9.0)  $PAL_FAE_STEEL  "sg_bz"  -seed 38 -inflate (-0.012)))
    [void]$sab.Add((Add-Cube $pk $bmp "guard_gem"    @(6.5, 6.5, 7.5)  @(9.0, 7.5, 8.5)  $PAL_FAE_CYAN   "sg_gem2" -glow $true -light 12 -rot (Make-Rot "x" 45 @(7.75, 7.0, 8.0)) -inflate (-0.004)))
    [void]$sab.Add((Add-Cube $pk $bmp "quillon_f"    @(7.0, 6.5, 4.5)  @(8.5, 7.5, 6.5)  $PAL_FAE_SILVER "sg_qf"  -seed 39 -rot (Make-Rot "x" -22.5 @(7.75, 7.0, 6.5)) -inflate (-0.008)))
    [void]$sab.Add((Add-Cube $pk $bmp "quillon_b"    @(7.0, 6.5, 9.5)  @(8.5, 7.5, 11.5) $PAL_FAE_SILVER "sg_qb"  -seed 40 -rot (Make-Rot "x" 22.5 @(7.75, 7.0, 9.5)) -inflate (-0.008)))
    [void]$sab.Add((Add-Cube $pk $bmp "quillon_b_tip" @(7.5, 6.0, 11.0) @(8.0, 7.0, 12.0) $PAL_FAE_STEEL "sg_qbt" -seed 41 -rot (Make-Rot "x" 45 @(7.75, 6.5, 11.0)) -inflate (-0.012)))
    # Mechanical ricasso & graceful curved fae-silver sabre blade (seamless front edge pivot!)
    [void]$sab.Add((Add-Cube $pk $bmp "blade_ricasso" @(7.0, 7.5, 7.0)  @(8.5, 9.5, 9.0)  $PAL_FAE_STEEL  "sg_ric" -seed 42))
    [void]$sab.Add((Add-Cube $pk $bmp "spine_lug"     @(7.5, 8.5, 9.0)  @(8.0, 11.5, 9.5) $PAL_FAE_STEEL  "sg_lug" -seed 43))
    [void]$sab.Add((Add-Cube $pk $bmp "blade_lower"   @(7.5, 9.0, 6.5)  @(8.0, 15.0, 9.0) $PAL_FAE_SILVER "sg_bl1" -seed 44 -customFaces @{ west = $sabreFlank; east = $sabreFlank }))
    [void]$sab.Add((Add-Cube $pk $bmp "blade_upper"   @(7.5, 14.5, 6.5) @(8.0, 19.0, 8.5) $PAL_FAE_SILVER "sg_bl2" -seed 45 -rot (Make-Rot "x" 22.5 @(7.75, 15.0, 6.5)) -inflate (-0.008)))
    [void]$sab.Add((Add-Cube $pk $bmp "blade_tip"     @(7.5, 18.0, 8.0) @(8.0, 21.0, 9.5) $PAL_FAE_SILVER "sg_tip" -seed 46 -rot (Make-Rot "x" 22.5 @(7.75, 18.5, 8.0)) -inflate (-0.014)))

    # --- B. GLAIVE FORM (switch_glaive_glaive) ---
    $gl = New-Object System.Collections.ArrayList
    # Extended polearm shaft (y = -9.0..10.0) with silver collars & glowing teal seam bands
    [void]$gl.Add((Add-Cube $pk $bmp "butt_tip"      @(7.5, -9.5, 7.5) @(8.0, -8.5, 8.0) $PAL_FAE_CYAN   "gl_bt"  -glow $true -light 11))
    [void]$gl.Add((Add-Cube $pk $bmp "butt_cap"      @(6.5, -8.5, 6.5) @(9.0, -7.5, 9.0) $PAL_GOLD_VEGAS "gl_bc"  -seed 47))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_lower"   @(7.0, -7.5, 7.0) @(8.5, 0.5, 8.5)  $PAL_FAE_LEATHER "gl_s1" -seed 48))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_band_1"  @(6.5, -4.0, 6.5) @(9.0, -3.0, 9.0) $PAL_FAE_SILVER "gl_r1"  -seed 49))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_seam_1"  @(7.0, -3.0, 7.0) @(8.5, -2.5, 8.5) $PAL_FAE_CYAN   "gl_sm1" -glow $true -light 12 -inflate (-0.004)))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_band_2"  @(6.5, 0.5, 6.5)  @(9.0, 1.5, 9.0)  $PAL_FAE_SILVER "gl_r2"  -seed 50))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_upper"   @(7.0, 1.5, 7.0)  @(8.5, 10.0, 8.5) $PAL_FAE_SILVER "gl_s2"  -seed 51))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_seam_2"  @(7.0, 5.0, 7.0)  @(8.5, 5.5, 8.5)  $PAL_FAE_CYAN   "gl_sm2" -glow $true -light 12 -inflate (-0.004)))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_rune_v"  @(7.5, 2.5, 6.5)  @(8.0, 9.0, 9.0)  $PAL_FAE_CYAN   "gl_rv"  -glow $true -light 12 -inflate (-0.010)))
    # Unfolded transforming glaive guard & glowing teal diamond core
    [void]$gl.Add((Add-Cube $pk $bmp "gl_collar"     @(7.0, 10.0, 6.0) @(8.5, 12.0, 9.5) $PAL_FAE_SILVER "gl_col" -seed 52))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_bezel"      @(6.5, 10.0, 6.5) @(9.0, 12.0, 9.0) $PAL_FAE_STEEL  "gl_bz"  -seed 53 -inflate (-0.012)))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_gem"        @(6.5, 10.5, 7.0) @(9.0, 12.0, 8.5) $PAL_FAE_CYAN   "gl_gem" -glow $true -light 14 -rot (Make-Rot "x" 45 @(7.75, 11.25, 7.75)) -inflate (-0.004)))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_wing_f"     @(7.0, 10.5, 3.5) @(8.5, 11.5, 6.5) $PAL_FAE_SILVER "gl_wf"  -seed 54 -rot (Make-Rot "x" -22.5 @(7.75, 11.0, 6.0)) -inflate (-0.008)))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_wing_b"     @(7.0, 10.5, 9.0) @(8.5, 11.5, 12.0) $PAL_FAE_SILVER "gl_wb" -seed 55 -rot (Make-Rot "x" 22.5 @(7.75, 11.0, 9.5)) -inflate (-0.008)))
    # Wide flared fae-silver crescent glaive blade + sleek angled back-spur + continuous glowing cyan edge!
    [void]$gl.Add((Add-Cube $pk $bmp "gl_ricasso"    @(7.0, 12.0, 6.5) @(8.5, 14.5, 9.0) $PAL_FAE_STEEL  "gl_ric" -seed 56))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_back_spur"  @(7.5, 13.5, 8.5) @(8.0, 16.0, 10.0) $PAL_FAE_SILVER "gl_sp" -seed 57 -rot (Make-Rot "x" 22.5 @(7.75, 14.0, 9.0)) -inflate (-0.008)))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_blade_1"    @(7.5, 14.0, 5.5) @(8.0, 20.5, 9.0) $PAL_FAE_SILVER "gl_b1"  -seed 58 -light 8 -customFaces @{ west = $glaiveFlank; east = $glaiveFlank }))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_edge_1"     @(7.5, 14.5, 5.0) @(8.0, 20.5, 5.5) $PAL_FAE_CYAN   "gl_e1"  -glow $true -light 13 -inflate (-0.008)))
    $glRot2 = Make-Rot "x" 22.5 @(7.75, 20.5, 5.5)
    [void]$gl.Add((Add-Cube $pk $bmp "gl_blade_2"    @(7.5, 20.0, 5.5) @(8.0, 24.5, 8.5) $PAL_FAE_SILVER "gl_b2"  -seed 59 -light 10 -rot $glRot2 -inflate (-0.010) -customFaces @{ west = $glaiveUpper; east = $glaiveUpper }))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_edge_2"     @(7.5, 20.0, 5.0) @(8.0, 24.5, 5.5) $PAL_FAE_CYAN   "gl_e2"  -glow $true -light 14 -rot $glRot2 -inflate (-0.012)))
    $glRot3 = Make-Rot "x" 45 @(7.75, 24.5, 6.5)
    [void]$gl.Add((Add-Cube $pk $bmp "gl_tip_steel"  @(7.5, 23.5, 7.0) @(8.0, 26.5, 9.0) $PAL_FAE_SILVER "gl_tps" -seed 60 -light 10 -rot $glRot3 -inflate (-0.014)))
    [void]$gl.Add((Add-Cube $pk $bmp "gl_tip_edge"   @(7.5, 23.5, 6.5) @(8.0, 26.5, 7.0) $PAL_FAE_CYAN   "gl_tpe" -glow $true -light 14 -rot $glRot3 -inflate (-0.016)))

    $bmp.Save((Join-Path $texDir "switch_glaive.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "switch_glaive_sabre"  "switch_glaive" $sab $DISP_SABRE
    Write-WeaponModel "switch_glaive_glaive" "switch_glaive" $gl  $DISP_GLAIVE
}

# ==============================================================================
# 4 & 5. DUAL-MODE HOOK SHOOTER (Yank Mode Red-Hot Meat-Hook + Grapple Cyan Pincers)
# Centered on cx = 7.75 (exact 0.5 grid)
# ==============================================================================
function Build-DualModeHookShooter {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128

    # Custom coiled winch drum texture (3x4 px -> 1.5x2.0 voxels)
    $winchCoil = New-CustomFace $pk $bmp 3 4 "hk_winch_3x4" { param($b,$x,$y,$w,$h)
        $g = @($PAL_BRASS_AGED | ForEach-Object { HexColor $_ })
        $d = @($PAL_IRON_DARK  | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -eq 1) { if ($j % 2 -eq 0) { $d[3] } else { $d[1] } }
                 elseif ($j -eq 0) { $g[4] } elseif ($j -eq 3) { $g[1] } else { $g[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom slotted industrial cooling receiver flank with glowing status window (11x5 px -> 5.5x2.5 voxels)
    function Make-RecPanel([string[]]$glowPal, [string]$tag) {
        return New-CustomFace $pk $bmp 11 5 "hk_rec_${tag}_11x5" { param($b,$x,$y,$w,$h)
            $ir = @($PAL_IRON_FRAME | ForEach-Object { HexColor $_ })
            $dk = @($PAL_IRON_DARK  | ForEach-Object { HexColor $_ })
            $gl = @($glowPal        | ForEach-Object { HexColor $_ })
            for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
                $c = if ($j -eq 0) { $ir[3] } elseif ($j -eq 4) { $dk[0] } elseif ($i -eq 0 -or $i -eq 10) { $dk[1] } else { $ir[1] }
                # Slotted glowing mode status core window (i = 3..6, j = 1..3)
                if ($i -ge 3 -and $i -le 6 -and $j -ge 1 -and $j -le 3) {
                    if ($j -eq 2) { $c = if ($i -eq 4 -or $i -eq 5) { $gl[4] } else { $gl[3] } }
                    else { $c = $gl[2] }
                } elseif ($i -eq 8 -and ($j -eq 1 -or $j -eq 3)) { $c = $dk[0] }
                Set-Px $b ($x+$i) ($y+$j) $c
            }}
        }
    }

    function Make-HookChassis([string[]]$glowPal, [string]$tag) {
        $arr = New-Object System.Collections.ArrayList
        $recFace = Make-RecPanel $glowPal $tag
        # Industrial chamfered dark-iron receiver (unobstructed side status window!)
        [void]$arr.Add((Add-Cube $pk $bmp "receiver_0"   @(6.5, 8.5, 1.5)  @(9.0, 11.0, 7.0) $PAL_IRON_DARK "hk_rec_$tag" -seed 60 -customFaces @{ west = $recFace; east = $recFace }))
        [void]$arr.Add((Add-Cube $pk $bmp "receiver_top" @(7.0, 11.0, 1.5) @(8.5, 11.5, 7.0) $PAL_IRON_FRAME "hk_rtop" -seed 61))
        [void]$arr.Add((Add-Cube $pk $bmp "top_rail"     @(7.0, 11.0, -4.0) @(8.5, 11.5, 1.5) $PAL_IRON_DARK "hk_rail" -seed 62))
        [void]$arr.Add((Add-Cube $pk $bmp "rear_sight"   @(7.0, 11.5, 5.5) @(8.5, 12.0, 6.5) $PAL_IRON_FRAME "hk_sgt" -seed 63))
        # Recessed glowing status core chamber inside 4 heavy cage rails (z = -4.0..1.5)
        [void]$arr.Add((Add-Cube $pk $bmp "chamber_core" @(7.0, 9.0, -3.5) @(8.5, 10.5, 1.5) $glowPal "hk_core_$tag" -glow $true -light 14))
        [void]$arr.Add((Add-Cube $pk $bmp "cage_tl"      @(6.5, 10.5, -4.0) @(7.0, 11.0, 1.5) $PAL_IRON_FRAME "hk_cg" -seed 64))
        [void]$arr.Add((Add-Cube $pk $bmp "cage_tr"      @(8.5, 10.5, -4.0) @(9.0, 11.0, 1.5) $PAL_IRON_FRAME "hk_cg" -seed 65))
        [void]$arr.Add((Add-Cube $pk $bmp "cage_bl"      @(6.5, 8.5, -4.0)  @(7.0, 9.0, 1.5)  $PAL_IRON_FRAME "hk_cg" -seed 66))
        [void]$arr.Add((Add-Cube $pk $bmp "cage_br"      @(8.5, 8.5, -4.0)  @(9.0, 9.0, 1.5)  $PAL_IRON_FRAME "hk_cg" -seed 67))
        # Mid cooling rib bars around glowing chamber
        [void]$arr.Add((Add-Cube $pk $bmp "rib_top"      @(6.5, 10.5, -1.5) @(9.0, 11.0, -1.0) $PAL_IRON_DARK "hk_rb" -seed 68 -inflate (-0.006)))
        [void]$arr.Add((Add-Cube $pk $bmp "rib_bot"      @(6.5, 8.5, -1.5)  @(9.0, 9.0, -1.0)  $PAL_IRON_DARK "hk_rb" -seed 69 -inflate (-0.006)))
        # Brass pressure collar + reinforced muzzle housing (clean flush profile!)
        [void]$arr.Add((Add-Cube $pk $bmp "brass_col_0"  @(6.5, 8.5, 1.0)  @(9.0, 11.0, 2.0) $PAL_GOLD_VEGAS "hk_bc0" -seed 70 -inflate (-0.004)))
        [void]$arr.Add((Add-Cube $pk $bmp "brass_cap_t"  @(7.0, 11.0, 1.0) @(8.5, 11.5, 2.0) $PAL_BRASS_AGED "hk_bct" -seed 71 -inflate (-0.004)))
        [void]$arr.Add((Add-Cube $pk $bmp "muzzle_0"     @(6.5, 8.5, -5.0) @(9.0, 11.0, -3.5) $PAL_IRON_DARK "hk_mz0" -seed 72))
        [void]$arr.Add((Add-Cube $pk $bmp "muzzle_top"   @(7.0, 11.0, -5.0) @(8.5, 11.5, -4.0) $PAL_IRON_FRAME "hk_mzt" -seed 73))
        # Side octagonal chain-drum winch + rigidly attached crank arm & knob on +X flank
        [void]$arr.Add((Add-Cube $pk $bmp "winch_mount"  @(9.0, 9.0, 2.0)  @(9.5, 10.5, 4.5)  $PAL_IRON_DARK "hk_wm" -seed 74))
        [void]$arr.Add((Add-Cube $pk $bmp "winch_drum_0" @(9.5, 8.5, 2.0)  @(11.0, 10.5, 4.0) $PAL_BRASS_AGED "hk_wd0" -seed 75 -customFaces @{ up = $winchCoil; down = $winchCoil }))
        [void]$arr.Add((Add-Cube $pk $bmp "winch_drum_45" @(9.5, 8.5, 2.0) @(11.0, 10.5, 4.0) $PAL_GOLD_VEGAS "hk_wd45" -seed 76 -rot (Make-Rot "x" 45 @(10.25, 9.5, 3.0)) -inflate (-0.012) -skipFaces @("east","west")))
        $crankRot = Make-Rot "x" -22.5 @(11.25, 9.25, 3.0)
        [void]$arr.Add((Add-Cube $pk $bmp "winch_crank"  @(11.0, 9.0, 2.5) @(11.5, 9.5, 4.5)  $PAL_IRON_FRAME "hk_wc" -seed 77 -rot $crankRot -inflate (-0.008)))
        [void]$arr.Add((Add-Cube $pk $bmp "winch_knob"   @(11.5, 8.5, 4.0) @(12.5, 9.5, 5.0)  $PAL_MAHOGANY   "hk_wk" -seed 78 -rot $crankRot -inflate (-0.010) -woodGrain $true))
        # Buttstock, angled pistol grip (-22.5 deg), trigger guard & angled foregrip!
        [void]$arr.Add((Add-Cube $pk $bmp "rear_stock"   @(6.5, 8.0, 7.0)  @(9.0, 10.5, 9.0)  $PAL_MAHOGANY   "hk_stk" -seed 79 -woodGrain $true))
        [void]$arr.Add((Add-Cube $pk $bmp "stock_plate"  @(6.5, 8.0, 9.0)  @(9.0, 10.5, 9.5)  $PAL_IRON_DARK  "hk_stp" -seed 80))
        [void]$arr.Add((Add-Cube $pk $bmp "pistol_grip"  @(7.0, 4.5, 4.5)  @(8.5, 8.5, 6.5)   $PAL_MAHOGANY   "hk_grp" -seed 81 -rot (Make-Rot "x" -22.5 @(7.75, 8.5, 5.5)) -inflate (-0.008) -woodGrain $true))
        [void]$arr.Add((Add-Cube $pk $bmp "guard_bot"    @(7.5, 6.5, 2.5)  @(8.0, 7.0, 4.5)   $PAL_IRON_DARK  "hk_gd"  -seed 82))
        [void]$arr.Add((Add-Cube $pk $bmp "guard_front"  @(7.5, 7.0, 2.5)  @(8.0, 8.5, 3.0)   $PAL_IRON_DARK  "hk_gd"  -seed 83))
        [void]$arr.Add((Add-Cube $pk $bmp "foregrip_lug" @(7.0, 7.5, -2.5) @(8.5, 8.5, -0.5)  $PAL_IRON_DARK  "hk_fgc" -seed 84))
        [void]$arr.Add((Add-Cube $pk $bmp "foregrip"     @(7.0, 5.5, -2.0) @(8.5, 8.0, -0.5)  $PAL_IRON_FRAME "hk_fg"  -seed 85 -rot (Make-Rot "x" 22.5 @(7.75, 8.0, -1.5)) -inflate (-0.008)))
        return ,$arr
    }

    # --- A. YANK MODE (Glowing Amber-Red Core + Menacing Curved Barbed Red-Hot Meat-Hook Claw) ---
    $yank = Make-HookChassis $PAL_YANK_RED "yank"
    [void]$yank.Add((Add-Cube $pk $bmp "yank_rod"     @(7.5, 9.5, -8.5)  @(8.0, 10.0, -5.0)  $PAL_IRON_DARK "yk_rd" -seed 86))
    [void]$yank.Add((Add-Cube $pk $bmp "yank_shackle" @(7.0, 9.0, -7.5)  @(8.5, 10.5, -6.5)  $PAL_IRON_FRAME "yk_sh" -seed 87 -rot (Make-Rot "z" 45 @(7.75, 9.75, -7.0)) -inflate (-0.008)))
    [void]$yank.Add((Add-Cube $pk $bmp "yank_hub"     @(7.0, 9.0, -10.0) @(8.5, 10.5, -8.5)  $PAL_IRON_DARK "yk_hb" -seed 88))
    [void]$yank.Add((Add-Cube $pk $bmp "yank_spike"   @(7.5, 9.5, -11.5) @(8.0, 10.0, -10.0) $PAL_YANK_RED  "yk_sp" -glow $true -light 12))
    # 4 curved inward-hooking red-hot barbed meat-hook flukes (Top, Bottom, Left, Right)
    # Top fluke: arm lifts +Y & sweeps back; red-hot barb hooks INWARD-DOWN (+22.5 tilts +Z DOWN!)
    [void]$yank.Add((Add-Cube $pk $bmp "fluke_t_arm"  @(7.5, 10.0, -10.0) @(8.0, 12.5, -9.0) $PAL_IRON_FRAME "yk_fa" -seed 89 -rot (Make-Rot "x" 22.5 @(7.75, 10.0, -9.5)) -inflate (-0.008)))
    [void]$yank.Add((Add-Cube $pk $bmp "fluke_t_barb" @(7.5, 11.5, -9.0)  @(8.0, 12.5, -6.5) $PAL_YANK_RED   "yk_fb" -glow $true -light 13 -rot (Make-Rot "x" 22.5 @(7.75, 12.0, -8.5)) -inflate (-0.012)))
    # Bottom fluke: arm drops -Y & sweeps back; red-hot barb hooks INWARD-UP (-22.5 tilts +Z UP!)
    [void]$yank.Add((Add-Cube $pk $bmp "fluke_b_arm"  @(7.5, 7.0, -10.0)  @(8.0, 9.5, -9.0)  $PAL_IRON_FRAME "yk_fa" -seed 90 -rot (Make-Rot "x" -22.5 @(7.75, 9.5, -9.5)) -inflate (-0.008)))
    [void]$yank.Add((Add-Cube $pk $bmp "fluke_b_barb" @(7.5, 7.0, -9.0)   @(8.0, 8.0, -6.5)  $PAL_YANK_RED   "yk_fb" -glow $true -light 13 -rot (Make-Rot "x" -22.5 @(7.75, 7.5, -8.5)) -inflate (-0.012)))
    # Left fluke: arm extends -X & sweeps back; red-hot barb hooks INWARD-RIGHT (+22.5 tilts +Z to +X!)
    [void]$yank.Add((Add-Cube $pk $bmp "fluke_l_arm"  @(4.5, 9.5, -10.0)  @(7.0, 10.0, -9.0) $PAL_IRON_FRAME "yk_fa" -seed 91 -rot (Make-Rot "y" 22.5 @(7.0, 9.75, -9.5)) -inflate (-0.008)))
    [void]$yank.Add((Add-Cube $pk $bmp "fluke_l_barb" @(4.5, 9.5, -9.0)   @(5.5, 10.0, -6.5) $PAL_YANK_RED   "yk_fb" -glow $true -light 13 -rot (Make-Rot "y" 22.5 @(5.0, 9.75, -8.5)) -inflate (-0.012)))
    # Right fluke: arm extends +X & sweeps back; red-hot barb hooks INWARD-LEFT (-22.5 tilts +Z to -X!)
    [void]$yank.Add((Add-Cube $pk $bmp "fluke_r_arm"  @(8.5, 9.5, -10.0)  @(11.0, 10.0, -9.0) $PAL_IRON_FRAME "yk_fa" -seed 92 -rot (Make-Rot "y" -22.5 @(8.5, 9.75, -9.5)) -inflate (-0.008)))
    [void]$yank.Add((Add-Cube $pk $bmp "fluke_r_barb" @(10.0, 9.5, -9.0)  @(11.0, 10.0, -6.5) $PAL_YANK_RED   "yk_fb" -glow $true -light 13 -rot (Make-Rot "y" -22.5 @(10.5, 9.75, -8.5)) -inflate (-0.012)))

    # --- B. GRAPPLE MODE (Glowing Bright Cyan Core + Sleek Splayed Cyan-Tipped Grappling Prongs) ---
    $grap = Make-HookChassis $PAL_FAE_CYAN "grapple"
    [void]$grap.Add((Add-Cube $pk $bmp "grap_rod"     @(7.5, 9.5, -8.5)  @(8.0, 10.0, -5.0)  $PAL_IRON_FRAME "gp_rd" -seed 93))
    [void]$grap.Add((Add-Cube $pk $bmp "grap_hub"     @(7.0, 9.0, -9.5)  @(8.5, 10.5, -8.0)  $PAL_IRON_DARK  "gp_hb" -seed 94))
    [void]$grap.Add((Add-Cube $pk $bmp "grap_emitter" @(7.5, 9.5, -11.0) @(8.0, 10.0, -9.5)  $PAL_FAE_CYAN   "gp_em" -glow $true -light 14))
    # 4 sleek splayed grappling pincer prongs (+/-45 deg outward arms + +/-22.5 deg tightly joined forward-hooking cyan tips!)
    [void]$grap.Add((Add-Cube $pk $bmp "prong_t_arm"  @(7.5, 10.0, -11.5) @(8.0, 10.5, -9.0) $PAL_STEEL_BRIGHT "gp_pa" -seed 95 -rot (Make-Rot "x" 45 @(7.75, 10.0, -9.0)) -inflate (-0.008)))
    [void]$grap.Add((Add-Cube $pk $bmp "prong_t_tip"  @(7.5, 11.5, -13.5) @(8.0, 12.0, -10.0) $PAL_FAE_CYAN    "gp_pt" -glow $true -light 14 -rot (Make-Rot "x" -22.5 @(7.75, 11.75, -10.5)) -inflate (-0.012)))
    [void]$grap.Add((Add-Cube $pk $bmp "prong_b_arm"  @(7.5, 9.0, -11.5)  @(8.0, 9.5, -9.0)  $PAL_STEEL_BRIGHT "gp_pa" -seed 96 -rot (Make-Rot "x" -45 @(7.75, 9.5, -9.0)) -inflate (-0.008)))
    [void]$grap.Add((Add-Cube $pk $bmp "prong_b_tip"  @(7.5, 7.5, -13.5)  @(8.0, 8.0, -10.0) $PAL_FAE_CYAN     "gp_pt" -glow $true -light 14 -rot (Make-Rot "x" 22.5 @(7.75, 7.75, -10.5)) -inflate (-0.012)))
    [void]$grap.Add((Add-Cube $pk $bmp "prong_l_arm"  @(7.0, 9.5, -11.5)  @(7.5, 10.0, -9.0) $PAL_STEEL_BRIGHT "gp_pa" -seed 97 -rot (Make-Rot "y" 45 @(7.5, 9.75, -9.0)) -inflate (-0.008)))
    [void]$grap.Add((Add-Cube $pk $bmp "prong_l_tip"  @(5.5, 9.5, -13.5)  @(6.0, 10.0, -10.0) $PAL_FAE_CYAN    "gp_pt" -glow $true -light 14 -rot (Make-Rot "y" -22.5 @(5.75, 9.75, -10.5)) -inflate (-0.012)))
    [void]$grap.Add((Add-Cube $pk $bmp "prong_r_arm"  @(8.0, 9.5, -11.5)  @(8.5, 10.0, -9.0) $PAL_STEEL_BRIGHT "gp_pa" -seed 98 -rot (Make-Rot "y" -45 @(8.0, 9.75, -9.0)) -inflate (-0.008)))
    [void]$grap.Add((Add-Cube $pk $bmp "prong_r_tip"  @(9.5, 9.5, -13.5)  @(10.0, 10.0, -10.0) $PAL_FAE_CYAN   "gp_pt" -glow $true -light 14 -rot (Make-Rot "y" 22.5 @(9.75, 9.75, -10.5)) -inflate (-0.012)))

    $bmp.Save((Join-Path $texDir "dual_mode_hook_shooter.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "dual_mode_hook_shooter_yank"    "dual_mode_hook_shooter" $yank $DISP_HOOK_GUN
    Write-WeaponModel "dual_mode_hook_shooter_grapple" "dual_mode_hook_shooter" $grap $DISP_HOOK_GUN
}

# ==============================================================================
# 6. GRAVITY WELL FLAIL (Voidsteel Handle + Articulated Chain + Spiked Octagonal Void Orb + Orbiting Collar)
# Centered on cx = 7.75 (exact 0.5 grid)
# ==============================================================================
function Build-GravityWellFlail {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Banded voidsteel & violet leather handle flank (3x17 px -> 1.5x8.5 voxels)
    $handleTex = New-CustomFace $pk $bmp 3 17 "fl_handle_3x17" { param($b,$x,$y,$w,$h)
        $o = @($PAL_VOID_OBSID | ForEach-Object { HexColor $_ })
        $v = @($PAL_VOID_GLOW  | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $band = ($j % 2 -eq 0)
            $c = if ($band) { if ($i -eq 1) { $o[4] } else { $o[2] } }
                 else { if ($i -eq 1) { $v[2] } else { $o[0] } }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }

    # --- Sculpted Voidsteel Mace Handle (y = -2.0..12.5, cz = 7.75) ---
    [void]$e.Add((Add-Cube $pk $bmp "pommel_spike"  @(7.5, -2.0, 7.5) @(8.0, -0.5, 8.0) $PAL_VOID_OBSID "fl_sp" -seed 100 -rot (Make-Rot "y" 45 @(7.75, -1.25, 7.75))))
    [void]$e.Add((Add-Cube $pk $bmp "pommel_cap_0"  @(6.5, -0.5, 6.5) @(9.0, 1.5, 9.0)  $PAL_VOID_OBSID "fl_pm" -seed 101))
    [void]$e.Add((Add-Cube $pk $bmp "pommel_cap_45" @(6.5, -0.5, 6.5) @(9.0, 1.5, 9.0)  $PAL_VOID_OBSID "fl_pm2" -seed 102 -rot (Make-Rot "y" 45 @(7.75, 0.5, 7.75)) -inflate (-0.012) -skipFaces @("up","down")))
    [void]$e.Add((Add-Cube $pk $bmp "pommel_stud_l" @(6.0, 0.0, 7.5)  @(6.5, 1.0, 8.0)  $PAL_VOID_GLOW  "fl_st" -glow $true -light 11))
    [void]$e.Add((Add-Cube $pk $bmp "pommel_stud_r" @(9.0, 0.0, 7.5)  @(9.5, 1.0, 8.0)  $PAL_VOID_GLOW  "fl_st" -glow $true -light 11))

    [void]$e.Add((Add-Cube $pk $bmp "handle_shaft"  @(7.0, 1.5, 7.0)  @(8.5, 10.0, 8.5) $PAL_VOID_OBSID "fl_hnd" -seed 103 -customFaces @{ north=$handleTex; south=$handleTex; east=$handleTex; west=$handleTex }))
    [void]$e.Add((Add-Cube $pk $bmp "grip_band_1"   @(7.0, 4.0, 7.0)  @(8.5, 4.5, 8.5)  $PAL_VOID_GLOW  "fl_gb" -glow $true -light 11 -inflate 0.04))
    [void]$e.Add((Add-Cube $pk $bmp "grip_band_2"   @(7.0, 7.5, 7.0)  @(8.5, 8.0, 8.5)  $PAL_VOID_GLOW  "fl_gb" -glow $true -light 11 -inflate 0.04))

    # Upper Spiked Octagonal Bolster Head (y = 10.0..12.5)
    [void]$e.Add((Add-Cube $pk $bmp "bolster_0"     @(6.5, 10.0, 6.5) @(9.0, 12.5, 9.0) $PAL_VOID_OBSID "fl_bl0" -seed 106))
    [void]$e.Add((Add-Cube $pk $bmp "bolster_45"    @(6.5, 10.0, 6.5) @(9.0, 12.5, 9.0) $PAL_VOID_OBSID "fl_bl45" -seed 107 -rot (Make-Rot "y" 45 @(7.75, 11.25, 7.75)) -inflate (-0.012) -skipFaces @("up","down")))
    [void]$e.Add((Add-Cube $pk $bmp "bolster_glow"  @(6.5, 11.0, 6.5) @(9.0, 11.5, 9.0) $PAL_VOID_GLOW  "fl_bg" -glow $true -light 12 -inflate (-0.004)))
    [void]$e.Add((Add-Cube $pk $bmp "bolster_sp_l"  @(5.5, 11.0, 7.5) @(6.5, 11.5, 8.0) $PAL_VOID_OBSID "fl_bsp" -seed 108))
    [void]$e.Add((Add-Cube $pk $bmp "bolster_sp_r"  @(9.0, 11.0, 7.5) @(10.0, 11.5, 8.0) $PAL_VOID_OBSID "fl_bsp" -seed 109))
    [void]$e.Add((Add-Cube $pk $bmp "bolster_sp_f"  @(7.5, 11.0, 5.5) @(8.0, 11.5, 6.5) $PAL_VOID_OBSID "fl_bsp" -seed 110))
    [void]$e.Add((Add-Cube $pk $bmp "bolster_sp_b"  @(7.5, 11.0, 9.0) @(8.0, 11.5, 10.0) $PAL_VOID_OBSID "fl_bsp" -seed 111))

    # --- Mathematically Verified Gap-Free Articulated Chain Arch (bolster y=12.5,z=7.75 -> orb y=9.0,z=1.25) ---
    [void]$e.Add((Add-Cube $pk $bmp "chain_1"       @(7.5, 12.0, 7.0) @(8.0, 14.5, 8.0) $PAL_VOID_OBSID "fl_ch1" -seed 112 -rot (Make-Rot "x" -22.5 @(7.75, 12.5, 7.5)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "chain_2"       @(7.0, 13.5, 5.0) @(8.5, 14.5, 7.0) $PAL_VOID_OBSID "fl_ch2" -seed 113 -rot (Make-Rot "x" 45 @(7.75, 14.0, 6.5)) -inflate (-0.010)))
    [void]$e.Add((Add-Cube $pk $bmp "chain_3"       @(7.5, 14.5, 3.0) @(8.0, 15.5, 5.5) $PAL_VOID_OBSID "fl_ch3" -seed 114))
    [void]$e.Add((Add-Cube $pk $bmp "chain_4"       @(7.0, 14.5, 1.0) @(8.5, 15.5, 3.5) $PAL_VOID_OBSID "fl_ch4" -seed 115 -rot (Make-Rot "x" -45 @(7.75, 15.0, 3.0)) -inflate (-0.010)))
    [void]$e.Add((Add-Cube $pk $bmp "chain_5"       @(7.5, 11.0, 1.0) @(8.0, 14.0, 2.0) $PAL_VOID_OBSID "fl_ch5" -seed 116))
    [void]$e.Add((Add-Cube $pk $bmp "chain_6"       @(7.0, 9.5, 1.0)  @(8.5, 11.5, 1.5) $PAL_VOID_OBSID "fl_ch6" -seed 117))
    [void]$e.Add((Add-Cube $pk $bmp "orb_shackle"   @(7.5, 8.5, 0.5)  @(8.0, 10.0, 1.5) $PAL_VOID_OBSID "fl_osh" -seed 118))

    # --- Dramatic Spiked Octagonal Violet-Purple Glowing Void Orb Morningstar (light 14, center 7.75, 7.25, 1.25) ---
    $orbC = @(7.75, 7.25, 1.25)
    [void]$e.Add((Add-Cube $pk $bmp "orb_core_0"    @(6.0, 5.5, -0.5) @(9.5, 9.0, 3.0)  $PAL_VOID_GLOW "fl_orb" -glow $true -light 14))
    [void]$e.Add((Add-Cube $pk $bmp "orb_core_y45"  @(6.0, 5.5, -0.5) @(9.5, 9.0, 3.0)  $PAL_VOID_GLOW "fl_orb" -glow $true -light 14 -rot (Make-Rot "y" 45 $orbC) -inflate (-0.010)))
    [void]$e.Add((Add-Cube $pk $bmp "orb_core_x45"  @(6.0, 5.5, -0.5) @(9.5, 9.0, 3.0)  $PAL_VOID_GLOW "fl_orb" -glow $true -light 14 -rot (Make-Rot "x" 45 $orbC) -inflate (-0.018)))
    # Orbiting Dark-Voidsteel Gravity Ring Collar (tilted 22.5 deg floating cleanly clear of handle!)
    $ringRot = Make-Rot "x" 22.5 $orbC
    [void]$e.Add((Add-Cube $pk $bmp "orbit_ring_f"  @(5.0, 7.0, -1.5) @(10.5, 7.5, -1.0) $PAL_VOID_OBSID "fl_rng" -seed 120 -rot $ringRot -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "orbit_ring_b"  @(5.0, 7.0, 3.5)  @(10.5, 7.5, 4.0)  $PAL_VOID_OBSID "fl_rng" -seed 121 -rot $ringRot -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "orbit_ring_l"  @(5.0, 7.0, -1.0) @(5.5, 7.5, 3.5)   $PAL_VOID_OBSID "fl_rng" -seed 122 -rot $ringRot -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "orbit_ring_r"  @(10.0, 7.0, -1.0) @(10.5, 7.5, 3.5) $PAL_VOID_OBSID "fl_rng" -seed 123 -rot $ringRot -inflate (-0.012)))
    # 10 Crisp Radiating Morningstar Spikes (cardinal + 45-deg diagonals!)
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_d"      @(7.5, 4.0, 1.0)  @(8.0, 5.5, 1.5)   $PAL_VOID_GLOW "fl_osp" -glow $true -light 14))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_f"      @(7.5, 7.0, -2.0) @(8.0, 7.5, -0.5)  $PAL_VOID_GLOW "fl_osp" -glow $true -light 14))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_b"      @(7.5, 7.0, 3.0)  @(8.0, 7.5, 4.5)   $PAL_VOID_GLOW "fl_osp" -glow $true -light 14))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_l"      @(4.5, 7.0, 1.0)  @(6.0, 7.5, 1.5)   $PAL_VOID_GLOW "fl_osp" -glow $true -light 14))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_r"      @(9.5, 7.0, 1.0)  @(11.0, 7.5, 1.5)  $PAL_VOID_GLOW "fl_osp" -glow $true -light 14))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_d1"     @(7.5, 4.0, 1.0)  @(8.0, 5.5, 1.5)   $PAL_VOID_GLOW "fl_osp" -glow $true -light 14 -rot (Make-Rot "x" 45 $orbC) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_d2"     @(7.5, 4.0, 1.0)  @(8.0, 5.5, 1.5)   $PAL_VOID_GLOW "fl_osp" -glow $true -light 14 -rot (Make-Rot "x" -45 $orbC) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_d3"     @(7.5, 9.0, 1.0)  @(8.0, 10.5, 1.5)  $PAL_VOID_GLOW "fl_osp" -glow $true -light 14 -rot (Make-Rot "x" -45 $orbC) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_d4"     @(7.5, 4.0, 1.0)  @(8.0, 5.5, 1.5)   $PAL_VOID_GLOW "fl_osp" -glow $true -light 14 -rot (Make-Rot "z" 45 $orbC) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "orb_sp_d5"     @(7.5, 4.0, 1.0)  @(8.0, 5.5, 1.5)   $PAL_VOID_GLOW "fl_osp" -glow $true -light 14 -rot (Make-Rot "z" -45 $orbC) -inflate (-0.008)))

    $bmp.Save((Join-Path $texDir "gravity_well_flail.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "gravity_well_flail" "gravity_well_flail" $e $DISP_FLAIL
}

# ==============================================================================
# 7. THERMAL SAW-DISC (Layered Octagonal Duralumin Chakram + 8 Raked Fiery Saw Teeth)
# Centered on (7.75, 8.0, 8.0) (exact 0.5 grid)
# ==============================================================================
function Build-ThermalSawDisc {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Custom brushed duralumin rim plate with machined cooling vent slots (8x5 px -> 4.0x2.5 voxels)
    $ventRimH = New-CustomFace $pk $bmp 8 5 "saw_vent_h_8x5" { param($b,$x,$y,$w,$h)
        $d = @($PAL_DURALUMIN | ForEach-Object { HexColor $_ })
        $dk = HexColor "#22272e"
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($j -eq 0) { $d[4] } elseif ($j -eq 4) { $d[1] } elseif ($j -eq 1) { $d[3] } else { $d[2] }
            if ($j -eq 2 -and ($i -eq 1 -or $i -eq 3 -or $i -eq 5)) { $c = $dk }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    $ventRimV = New-CustomFace $pk $bmp 5 8 "saw_vent_v_5x8" { param($b,$x,$y,$w,$h)
        $d = @($PAL_DURALUMIN | ForEach-Object { HexColor $_ })
        $dk = HexColor "#22272e"
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -eq 0) { $d[4] } elseif ($i -eq 4) { $d[1] } elseif ($i -eq 1) { $d[3] } else { $d[2] }
            if ($i -eq 2 -and ($j -eq 1 -or $j -eq 3 -or $j -eq 5)) { $c = $dk }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom heated superheated shark-fin sawtooth gradient (3x4 px -> 1.5x2.0 and 4x3 px -> 2.0x1.5)
    $toothHotV = New-CustomFace $pk $bmp 3 4 "saw_tooth_3x4" { param($b,$x,$y,$w,$h)
        $f = @($PAL_SAW_FIRE | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $heat = 4 - [int](($j * 0.9) + ($i * 0.5))
            if ($heat -lt 0) { $heat = 0 } elseif ($heat -gt 4) { $heat = 4 }
            Set-Px $b ($x+$i) ($y+$j) $f[$heat]
        }}
    }
    $toothHotH = New-CustomFace $pk $bmp 4 3 "saw_tooth_4x3" { param($b,$x,$y,$w,$h)
        $f = @($PAL_SAW_FIRE | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $heat = 4 - [int](($i * 0.9) + ($j * 0.5))
            if ($heat -lt 0) { $heat = 0 } elseif ($heat -gt 4) { $heat = 4 }
            Set-Px $b ($x+$i) ($y+$j) $f[$heat]
        }}
    }

    $discC = @(7.75, 8.0, 8.0)

    # --- Layer 1: Exact Regular-Octagon Machined Duralumin Disc Ring (width 4.0 = 2*5*tan(22.5), ZERO protruding corners!) ---
    [void]$e.Add((Add-Cube $pk $bmp "rim_top"   @(7.5, 10.5, 6.0) @(8.0, 13.0, 10.0) $PAL_DURALUMIN "saw_rh" -seed 130 -customFaces @{ west = $ventRimH; east = $ventRimH }))
    [void]$e.Add((Add-Cube $pk $bmp "rim_bot"   @(7.5, 3.0, 6.0)  @(8.0, 5.5, 10.0)  $PAL_DURALUMIN "saw_rh" -seed 131 -customFaces @{ west = $ventRimH; east = $ventRimH }))
    [void]$e.Add((Add-Cube $pk $bmp "rim_front" @(7.5, 6.0, 3.0)  @(8.0, 10.0, 5.5)  $PAL_DURALUMIN "saw_rv" -seed 132 -customFaces @{ west = $ventRimV; east = $ventRimV }))
    [void]$e.Add((Add-Cube $pk $bmp "rim_back"  @(7.5, 6.0, 10.5) @(8.0, 10.0, 13.0) $PAL_DURALUMIN "saw_rv" -seed 133 -customFaces @{ west = $ventRimV; east = $ventRimV }))
    $rot45 = Make-Rot "x" 45 $discC
    [void]$e.Add((Add-Cube $pk $bmp "rim_d1"    @(7.5, 10.5, 6.0) @(8.0, 13.0, 10.0) $PAL_DURALUMIN "saw_rd" -seed 134 -rot $rot45 -inflate (-0.014)))
    [void]$e.Add((Add-Cube $pk $bmp "rim_d2"    @(7.5, 3.0, 6.0)  @(8.0, 5.5, 10.0)  $PAL_DURALUMIN "saw_rd" -seed 135 -rot $rot45 -inflate (-0.014)))
    [void]$e.Add((Add-Cube $pk $bmp "rim_d3"    @(7.5, 6.0, 3.0)  @(8.0, 10.0, 5.5)  $PAL_DURALUMIN "saw_rd" -seed 136 -rot $rot45 -inflate (-0.014)))
    [void]$e.Add((Add-Cube $pk $bmp "rim_d4"    @(7.5, 6.0, 10.5) @(8.0, 10.0, 13.0) $PAL_DURALUMIN "saw_rd" -seed 137 -rot $rot45 -inflate (-0.014)))

    # --- Layer 2: Clean Regular-Octagon Recessed Dark-Iron Bearing Hub (x = 7.0..8.5, hollow bore 6.5..9.5) ---
    [void]$e.Add((Add-Cube $pk $bmp "hub_t"     @(7.0, 9.5, 6.5)  @(8.5, 11.0, 9.5)  $PAL_IRON_DARK "saw_hb" -seed 138))
    [void]$e.Add((Add-Cube $pk $bmp "hub_b"     @(7.0, 5.0, 6.5)  @(8.5, 6.5, 9.5)   $PAL_IRON_DARK "saw_hb" -seed 139))
    [void]$e.Add((Add-Cube $pk $bmp "hub_f"     @(7.0, 6.5, 5.0)  @(8.5, 9.5, 6.5)   $PAL_IRON_DARK "saw_hb" -seed 140))
    [void]$e.Add((Add-Cube $pk $bmp "hub_k"     @(7.0, 6.5, 9.5)  @(8.5, 9.5, 11.0)  $PAL_IRON_DARK "saw_hb" -seed 141))
    [void]$e.Add((Add-Cube $pk $bmp "hub_d1"    @(7.0, 9.5, 6.5)  @(8.5, 11.0, 9.5)  $PAL_IRON_DARK "saw_hbd" -seed 142 -rot $rot45 -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "hub_d2"    @(7.0, 5.0, 6.5)  @(8.5, 6.5, 9.5)   $PAL_IRON_DARK "saw_hbd" -seed 143 -rot $rot45 -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "hub_d3"    @(7.0, 6.5, 5.0)  @(8.5, 9.5, 6.5)   $PAL_IRON_DARK "saw_hbd" -seed 144 -rot $rot45 -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "hub_d4"    @(7.0, 6.5, 9.5)  @(8.5, 9.5, 11.0)  $PAL_IRON_DARK "saw_hbd" -seed 145 -rot $rot45 -inflate (-0.012)))
    # Glowing inner thermal bearing coils tucked inside the arbor hole
    [void]$e.Add((Add-Cube $pk $bmp "coil_t"    @(7.5, 9.0, 7.0)  @(8.0, 9.5, 9.0)   $PAL_SAW_FIRE "saw_cl" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "coil_b"    @(7.5, 6.5, 7.0)  @(8.0, 7.0, 9.0)   $PAL_SAW_FIRE "saw_cl" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "coil_f"    @(7.5, 7.0, 6.5)  @(8.0, 9.0, 7.0)   $PAL_SAW_FIRE "saw_cl" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "coil_k"    @(7.5, 7.0, 9.0)  @(8.0, 9.0, 9.5)   $PAL_SAW_FIRE "saw_cl" -glow $true -light 12))

    # --- Layer 3: 8 Symmetric Clockwise-Raked Fiery-Orange Serrated Saw Teeth (light_emission: 13) ---
    # 4 cardinal teeth (+22.5 deg raked clockwise) + 4 diagonal teeth (-22.5 deg relative to 0 -> +22.5 deg relative to 45!)
    [void]$e.Add((Add-Cube $pk $bmp "tooth_n"   @(7.5, 12.0, 7.0)  @(8.0, 14.0, 8.5)  $PAL_SAW_FIRE "saw_t1" -glow $true -light 13 -rot (Make-Rot "x" 22.5 @(7.75, 12.5, 8.0)) -inflate (-0.008) -customFaces @{ west = $toothHotV; east = $toothHotV }))
    [void]$e.Add((Add-Cube $pk $bmp "tooth_e"   @(7.5, 7.5, 12.0)  @(8.0, 9.0, 14.0)  $PAL_SAW_FIRE "saw_t2" -glow $true -light 13 -rot (Make-Rot "x" 22.5 @(7.75, 8.0, 12.5)) -inflate (-0.008) -customFaces @{ west = $toothHotH; east = $toothHotH }))
    [void]$e.Add((Add-Cube $pk $bmp "tooth_s"   @(7.5, 2.0, 7.5)   @(8.0, 4.0, 9.0)   $PAL_SAW_FIRE "saw_t1" -glow $true -light 13 -rot (Make-Rot "x" 22.5 @(7.75, 3.5, 8.0))  -inflate (-0.008) -customFaces @{ west = $toothHotV; east = $toothHotV }))
    [void]$e.Add((Add-Cube $pk $bmp "tooth_w"   @(7.5, 7.0, 2.0)   @(8.0, 8.5, 4.0)   $PAL_SAW_FIRE "saw_t2" -glow $true -light 13 -rot (Make-Rot "x" 22.5 @(7.75, 8.0, 3.5))  -inflate (-0.008) -customFaces @{ west = $toothHotH; east = $toothHotH }))
    [void]$e.Add((Add-Cube $pk $bmp "tooth_ne"  @(7.5, 10.5, 10.5) @(8.0, 12.5, 12.0) $PAL_SAW_FIRE "saw_t1" -glow $true -light 13 -rot (Make-Rot "x" -22.5 @(7.75, 11.5, 11.5)) -inflate (-0.010) -customFaces @{ west = $toothHotV; east = $toothHotV }))
    [void]$e.Add((Add-Cube $pk $bmp "tooth_se"  @(7.5, 4.0, 10.5)  @(8.0, 5.5, 12.5)  $PAL_SAW_FIRE "saw_t2" -glow $true -light 13 -rot (Make-Rot "x" -22.5 @(7.75, 4.5, 11.5))  -inflate (-0.010) -customFaces @{ west = $toothHotH; east = $toothHotH }))
    [void]$e.Add((Add-Cube $pk $bmp "tooth_sw"  @(7.5, 3.5, 4.0)   @(8.0, 5.5, 5.5)   $PAL_SAW_FIRE "saw_t1" -glow $true -light 13 -rot (Make-Rot "x" -22.5 @(7.75, 4.5, 4.5))   -inflate (-0.010) -customFaces @{ west = $toothHotV; east = $toothHotV }))
    [void]$e.Add((Add-Cube $pk $bmp "tooth_nw"  @(7.5, 10.5, 3.5)  @(8.0, 12.0, 5.5)  $PAL_SAW_FIRE "saw_t2" -glow $true -light 13 -rot (Make-Rot "x" -22.5 @(7.75, 11.5, 4.5))  -inflate (-0.010) -customFaces @{ west = $toothHotH; east = $toothHotH }))

    $bmp.Save((Join-Path $texDir "thermal_saw_disc.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "thermal_saw_disc" "thermal_saw_disc" $e $DISP_SAW
}

# ==============================================================================
# 8. GRAVE-HARVESTER SCYTHE (Sweeping Soul-Steel Crescent Blade + Hanging Soul Censer)
# Centered on cx = 7.75 (exact 0.5 grid)
# ==============================================================================
function Build-GraveHarvesterScythe {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Custom spectral soul-steel blade flank (top dark steel -> pale cool steel -> glowing teal bottom edge) (8x4 px -> 4.0x2.0 voxels)
    $scytheBlade1 = New-CustomFace $pk $bmp 8 4 "sc_blade1_8x4" { param($b,$x,$y,$w,$h)
        $r = @($PAL_REAPER_BLADE | ForEach-Object { HexColor $_ })
        $s = @($PAL_SOUL_STEEL   | ForEach-Object { HexColor $_ })
        $t = @($PAL_SOUL_FLAME   | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($j -eq 0) { $s[3] }
                 elseif ($j -eq 1) { if ($i % 3 -eq 1) { $r[4] } else { $r[3] } }
                 elseif ($j -eq 2) { $r[4] }
                 else { $t[3] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    $scytheBlade2 = New-CustomFace $pk $bmp 9 5 "sc_blade2_9x5" { param($b,$x,$y,$w,$h)
        $r = @($PAL_REAPER_BLADE | ForEach-Object { HexColor $_ })
        $s = @($PAL_SOUL_STEEL   | ForEach-Object { HexColor $_ })
        $t = @($PAL_SOUL_FLAME   | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($j -eq 0) { $s[2] }
                 elseif ($j -eq 1) { $r[2] }
                 elseif ($j -eq 2) { if ($i % 3 -eq 1) { $r[4] } else { $r[3] } }
                 elseif ($j -eq 3) { $r[4] }
                 else { $t[3] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom wispy soul flame lantern core (3x5 px -> 1.5x2.5 voxels)
    $soulLantern = New-CustomFace $pk $bmp 3 5 "sc_lan_3x5" { param($b,$x,$y,$w,$h)
        $t = @($PAL_SOUL_FLAME | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -eq 1 -and ($j -eq 2 -or $j -eq 3)) { $t[4] }
                 elseif ($i -eq 1 -and $j -eq 1) { $t[3] }
                 elseif ($j -eq 0 -or $j -eq 4) { $t[1] }
                 else { $t[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }

    # --- Canted Dark Iron-and-Bone Polearm Shaft (y = -7.0..18.5) ---
    [void]$e.Add((Add-Cube $pk $bmp "butt_claw"     @(7.5, -7.0, 8.0) @(8.0, -5.5, 9.0) $PAL_SOUL_STEEL "sc_bc" -seed 150 -rot (Make-Rot "x" 22.5 @(7.75, -5.5, 8.5)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "butt_ferrule"  @(7.0, -5.5, 7.5) @(8.5, -4.0, 9.0) $PAL_SOUL_STEEL "sc_bf" -seed 151))
    [void]$e.Add((Add-Cube $pk $bmp "shaft_low"     @(7.0, -4.0, 7.5) @(8.5, 4.5, 8.5)  $PAL_SOUL_WOOD  "sc_wl" -seed 152 -woodGrain $true))
    [void]$e.Add((Add-Cube $pk $bmp "bone_wrap_1"   @(6.5, 3.5, 7.0)  @(9.0, 4.0, 9.0)  $PAL_BONE_TRIM  "sc_bn" -seed 153 -inflate (-0.006)))
    [void]$e.Add((Add-Cube $pk $bmp "shaft_mid"     @(7.0, 4.0, 7.5)  @(8.5, 11.5, 8.5) $PAL_SOUL_WOOD  "sc_wm" -seed 154 -woodGrain $true -rot (Make-Rot "x" -22.5 @(7.75, 4.0, 8.0)) -inflate (-0.010)))
    [void]$e.Add((Add-Cube $pk $bmp "collar_mid"    @(6.5, 10.5, 4.0) @(9.0, 12.0, 6.0) $PAL_SOUL_STEEL "sc_cm" -seed 155))
    [void]$e.Add((Add-Cube $pk $bmp "shaft_top"     @(7.0, 11.5, 4.5) @(8.5, 18.0, 5.5) $PAL_SOUL_WOOD  "sc_wt" -seed 156 -woodGrain $true))
    [void]$e.Add((Add-Cube $pk $bmp "bone_wrap_2"   @(6.5, 14.5, 4.0) @(9.0, 15.0, 6.0) $PAL_BONE_TRIM  "sc_bn2" -seed 157 -inflate (-0.006)))

    # --- Sculpted Soul-Steel Socket Collar & Rear Counter-Spur ---
    [void]$e.Add((Add-Cube $pk $bmp "head_socket"   @(6.5, 16.5, 4.0) @(9.0, 19.0, 6.5) $PAL_SOUL_STEEL "sc_hd" -seed 158))
    [void]$e.Add((Add-Cube $pk $bmp "head_crest"    @(7.0, 19.0, 4.0) @(8.5, 19.5, 6.0) $PAL_SOUL_STEEL "sc_hc" -seed 159))
    [void]$e.Add((Add-Cube $pk $bmp "rear_spur"     @(7.5, 17.5, 6.5) @(8.0, 19.0, 9.0) $PAL_SOUL_STEEL "sc_rs" -seed 160 -rot (Make-Rot "x" 22.5 @(7.75, 18.0, 6.5)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "rear_spur_tip" @(7.5, 18.0, 8.5) @(8.0, 19.0, 10.0) $PAL_SOUL_FLAME "sc_rst" -glow $true -light 12 -rot (Make-Rot "x" 22.5 @(7.75, 18.0, 6.5)) -inflate (-0.012)))

    # --- Wide Curved Multi-Segment Soul-Steel Crescent Scythe Blade + Glowing Teal Edge (zero z-fight!) ---
    # Segment 1 (cleanly meets head_socket at z=4.0 and spine_1 at y=17.5)
    [void]$e.Add((Add-Cube $pk $bmp "spine_1"       @(7.0, 17.5, 0.0)  @(8.5, 19.0, 4.0) $PAL_SOUL_STEEL   "sc_s1" -seed 161))
    [void]$e.Add((Add-Cube $pk $bmp "blade_1"       @(7.5, 15.5, 0.0)  @(8.0, 17.5, 4.0) $PAL_REAPER_BLADE "sc_b1" -seed 162 -customFaces @{ west = $scytheBlade1; east = $scytheBlade1 }))
    [void]$e.Add((Add-Cube $pk $bmp "edge_1"        @(7.5, 15.0, 0.0)  @(8.0, 15.5, 4.0) $PAL_SOUL_FLAME   "sc_e1" -glow $true -light 13 -inflate (-0.008)))
    # Segment 2 (-22.5 deg sweep)
    $r2 = Make-Rot "x" -22.5 @(7.75, 18.0, 0.5)
    [void]$e.Add((Add-Cube $pk $bmp "spine_2"       @(7.0, 17.5, -4.0) @(8.5, 18.5, 0.5) $PAL_SOUL_STEEL   "sc_s2" -seed 163 -rot $r2 -inflate (-0.010)))
    [void]$e.Add((Add-Cube $pk $bmp "blade_2"       @(7.5, 15.5, -4.0) @(8.0, 18.0, 0.5) $PAL_REAPER_BLADE "sc_b2" -seed 164 -rot $r2 -inflate (-0.012) -customFaces @{ west = $scytheBlade2; east = $scytheBlade2 }))
    [void]$e.Add((Add-Cube $pk $bmp "edge_2"        @(7.5, 15.0, -4.0) @(8.0, 15.5, 0.5) $PAL_SOUL_FLAME   "sc_e2" -glow $true -light 13 -rot $r2 -inflate (-0.014)))
    # Segment 3 (-45 deg sweep)
    $r3 = Make-Rot "x" -45 @(7.75, 16.5, -3.5)
    [void]$e.Add((Add-Cube $pk $bmp "spine_3"       @(7.5, 16.0, -7.5) @(8.0, 17.0, -3.0) $PAL_SOUL_STEEL  "sc_s3" -seed 165 -rot $r3 -inflate (-0.014)))
    [void]$e.Add((Add-Cube $pk $bmp "blade_3"       @(7.5, 14.5, -7.5) @(8.0, 16.5, -3.0) $PAL_REAPER_BLADE "sc_b3" -seed 166 -rot $r3 -inflate (-0.016)))
    [void]$e.Add((Add-Cube $pk $bmp "edge_3"        @(7.5, 14.0, -7.5) @(8.0, 14.5, -3.0) $PAL_SOUL_FLAME  "sc_e3" -glow $true -light 14 -rot $r3 -inflate (-0.018)))
    # Segment 4 (wicked downturned crescent tip curving seamlessly inward)
    $r4 = Make-Rot "x" -22.5 @(7.75, 13.5, -6.0)
    [void]$e.Add((Add-Cube $pk $bmp "blade_tip"     @(7.5, 9.5, -6.5)  @(8.0, 14.0, -5.5) $PAL_REAPER_BLADE "sc_bt" -seed 167 -rot $r4 -inflate (-0.020)))
    [void]$e.Add((Add-Cube $pk $bmp "edge_tip"      @(7.5, 9.0, -5.5)  @(8.0, 13.5, -5.0) $PAL_SOUL_FLAME   "sc_et" -glow $true -light 14 -rot $r4 -inflate (-0.022)))

    # --- Sculpted Hanging Soul Censer Lantern (light_emission: 14) on 3-Link Chain ---
    [void]$e.Add((Add-Cube $pk $bmp "censer_hook"   @(7.5, 14.5, 2.5)  @(8.0, 15.0, 4.5)  $PAL_SOUL_STEEL "sc_hk" -seed 168 -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "censer_ch1"    @(7.5, 13.5, 2.5)  @(8.0, 14.5, 3.0)  $PAL_SOUL_STEEL "sc_c1" -seed 169))
    [void]$e.Add((Add-Cube $pk $bmp "censer_ch2"    @(7.0, 12.5, 2.5)  @(8.5, 14.0, 3.0)  $PAL_SOUL_STEEL "sc_c2" -seed 170 -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "censer_ch3"    @(7.5, 11.5, 2.5)  @(8.0, 13.0, 3.0)  $PAL_SOUL_STEEL "sc_c3" -seed 171))
    # Gothic peaked roof cap + 4 corner mullions + glowing soul flame core + tapered chalice base
    [void]$e.Add((Add-Cube $pk $bmp "censer_spire"  @(7.5, 11.0, 2.5)  @(8.0, 12.0, 3.0)  $PAL_SOUL_STEEL "sc_sp" -seed 172))
    [void]$e.Add((Add-Cube $pk $bmp "censer_roof"   @(6.5, 10.5, 1.5)  @(9.0, 11.0, 4.0)  $PAL_SOUL_STEEL "sc_rf" -seed 173))
    [void]$e.Add((Add-Cube $pk $bmp "censer_roof45" @(6.5, 10.5, 1.5)  @(9.0, 11.0, 4.0)  $PAL_SOUL_STEEL "sc_rf2" -seed 174 -rot (Make-Rot "y" 45 @(7.75, 10.75, 2.75)) -inflate (-0.010)))
    [void]$e.Add((Add-Cube $pk $bmp "censer_flame"  @(7.0, 8.0, 2.0)   @(8.5, 10.5, 3.5)  $PAL_SOUL_FLAME "sc_fl" -glow $true -light 14 -customFaces @{ north=$soulLantern; south=$soulLantern; east=$soulLantern; west=$soulLantern }))
    [void]$e.Add((Add-Cube $pk $bmp "censer_bar_fl" @(6.5, 8.0, 1.5)   @(7.0, 10.5, 2.0)  $PAL_SOUL_STEEL "sc_mb" -seed 175))
    [void]$e.Add((Add-Cube $pk $bmp "censer_bar_fr" @(8.5, 8.0, 1.5)   @(9.0, 10.5, 2.0)  $PAL_SOUL_STEEL "sc_mb" -seed 176))
    [void]$e.Add((Add-Cube $pk $bmp "censer_bar_bl" @(6.5, 8.0, 3.5)   @(7.0, 10.5, 4.0)  $PAL_SOUL_STEEL "sc_mb" -seed 177))
    [void]$e.Add((Add-Cube $pk $bmp "censer_bar_br" @(8.5, 8.0, 3.5)   @(9.0, 10.5, 4.0)  $PAL_SOUL_STEEL "sc_mb" -seed 178))
    [void]$e.Add((Add-Cube $pk $bmp "censer_base"   @(6.5, 7.5, 1.5)   @(9.0, 8.0, 4.0)   $PAL_SOUL_STEEL "sc_bs" -seed 179))
    [void]$e.Add((Add-Cube $pk $bmp "censer_cup"    @(7.0, 7.0, 2.0)   @(8.5, 7.5, 3.5)   $PAL_SOUL_STEEL "sc_cp" -seed 180 -rot (Make-Rot "y" 45 @(7.75, 7.25, 2.75)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "censer_drop"   @(7.5, 6.5, 2.5)   @(8.0, 7.0, 3.0)   $PAL_SOUL_STEEL "sc_dp" -seed 181))

    $bmp.Save((Join-Path $texDir "grave_harvester_scythe.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "grave_harvester_scythe" "grave_harvester_scythe" $e $DISP_SCYTHE
}

# ==============================================================================
# 9. POGO-LANCE (Heavy Brass-and-Steel Pneumatic Blast-Lance — Wide Brass Crossguard,
#    True 3D Stacked Helical Steel Coil-Spring around Central Piston Rod,
#    Pressure-Collar Ribs, & Flared Heavy Conical Blast-Hammer Head!)
# Centered on (8.0, y, 8.0) (exact 0.5 grid)
# ==============================================================================
function Build-PogoLance {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Custom brass-and-black pressure-collar band texture (6x2 px -> 3.0x1.0 voxels)
    $pressureBand = New-CustomFace $pk $bmp 6 2 "pg_band_6x2" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        $d = @($PAL_IRON_DARK  | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $stripe = ((($i + $j) % 3) -ne 0)
            $c = if ($stripe) { if ($j -eq 0) { $g[4] } else { $g[2] } } else { $d[0] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom heavy pneumatic blast-head flank with brass rim & machined steel sheen (8x4 px -> 4.0x2.0 voxels)
    $blastFace = New-CustomFace $pk $bmp 8 4 "pg_blast_8x4" { param($b,$x,$y,$w,$h)
        $s = @($PAL_STEEL_BRIGHT | ForEach-Object { HexColor $_ })
        $b2 = @($PAL_BRASS_AGED  | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($j -eq 3) { if ($i -eq 1 -or $i -eq 6) { $b2[4] } else { $b2[2] } }
                 elseif ($j -eq 0) { $s[4] }
                 elseif ($i -eq 0 -or $i -eq 7) { $s[1] }
                 elseif ($j -eq 1) { $s[3] }
                 else { $s[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }

    # --- 1. Heavy Steel Pommel & Wrapped Grip (y = -2.0..3.5) ---
    [void]$e.Add((Add-Cube $pk $bmp "pommel_0"     @(7.0, -2.0, 7.0) @(9.0, -0.5, 9.0) $PAL_STEEL_BRIGHT "pg_pm0" -seed 190))
    [void]$e.Add((Add-Cube $pk $bmp "pommel_45"    @(7.0, -2.0, 7.0) @(9.0, -0.5, 9.0) $PAL_STEEL_BRIGHT "pg_pm45" -seed 191 -rot (Make-Rot "y" 45 @(8.0, -1.25, 8.0)) -inflate (-0.012) -skipFaces @("up","down")))
    [void]$e.Add((Add-Cube $pk $bmp "grip_shaft"   @(7.5, -0.5, 7.5) @(8.5, 3.5, 8.5)  $PAL_MAHOGANY   "pg_grp" -seed 192 -woodGrain $true))
    [void]$e.Add((Add-Cube $pk $bmp "grip_ferrule" @(7.0, 1.0, 7.0)  @(9.0, 1.5, 9.0)  $PAL_GOLD_VEGAS "pg_gfr" -seed 193))

    # --- 2. Wide Ornate Brass Crossguard (y = 3.5..5.5, spanning z = 3.5..12.5!) ---
    [void]$e.Add((Add-Cube $pk $bmp "guard_hub_0"  @(6.5, 3.5, 6.5)  @(9.5, 5.5, 9.5)  $PAL_GOLD_VEGAS "pg_gh0" -seed 194))
    [void]$e.Add((Add-Cube $pk $bmp "guard_hub_45" @(6.5, 3.5, 6.5)  @(9.5, 5.5, 9.5)  $PAL_GOLD_VEGAS "pg_gh45" -seed 195 -rot (Make-Rot "y" 45 @(8.0, 4.5, 8.0)) -inflate (-0.012) -skipFaces @("up","down")))
    [void]$e.Add((Add-Cube $pk $bmp "guard_wing_f" @(7.0, 4.0, 4.0)  @(9.0, 5.0, 6.5)  $PAL_GOLD_VEGAS "pg_gwf" -seed 196 -rot (Make-Rot "x" -22.5 @(8.0, 4.5, 6.5)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "guard_cap_f"  @(7.0, 3.5, 3.5)  @(9.0, 5.0, 4.5)  $PAL_BRASS_AGED "pg_gcf" -seed 197 -rot (Make-Rot "x" -22.5 @(8.0, 4.5, 6.5)) -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "guard_wing_b" @(7.0, 4.0, 9.5)  @(9.0, 5.0, 12.0) $PAL_GOLD_VEGAS "pg_gwb" -seed 198 -rot (Make-Rot "x" 22.5 @(8.0, 4.5, 9.5)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "guard_cap_b"  @(7.0, 3.5, 11.5) @(9.0, 5.0, 12.5) $PAL_BRASS_AGED "pg_gcb" -seed 199 -rot (Make-Rot "x" 22.5 @(8.0, 4.5, 9.5)) -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "guard_boss_l" @(6.0, 4.0, 7.0)  @(6.5, 5.0, 9.0)  $PAL_BRASS_AGED "pg_gbl" -seed 200))
    [void]$e.Add((Add-Cube $pk $bmp "guard_boss_r" @(9.5, 4.0, 7.0)  @(10.0, 5.0, 9.0) $PAL_BRASS_AGED "pg_gbr" -seed 201))

    # --- 3. Prominent Sculpted 3D Stacked Steel Coil-Spring Barrel around Central Piston Rod (y = 5.5..13.5) ---
    [void]$e.Add((Add-Cube $pk $bmp "piston_rod"   @(7.5, 5.5, 7.5)  @(8.5, 14.0, 8.5) $PAL_IRON_DARK  "pg_rod" -seed 202))
    # 5 true 3D hollow helical steel coils tilted 22.5 deg with real open air gaps exposing the piston rod!
    $coilYs = @(6.0, 7.5, 9.0, 10.5, 12.0)
    $cIdx = 0
    foreach ($cy in $coilYs) {
        $cRot = Make-Rot "x" 22.5 @(8.0, ($cy + 0.25), 8.0)
        [void]$e.Add((Add-Cube $pk $bmp "coil_${cIdx}_f" @(6.5, $cy, 6.5) @(9.5, ($cy + 0.5), 7.0) $PAL_STEEL_BRIGHT "pg_cf" -seed (210 + $cIdx) -rot $cRot -inflate (-0.008)))
        [void]$e.Add((Add-Cube $pk $bmp "coil_${cIdx}_b" @(6.5, $cy, 9.0) @(9.5, ($cy + 0.5), 9.5) $PAL_STEEL_BRIGHT "pg_cb" -seed (220 + $cIdx) -rot $cRot -inflate (-0.008)))
        [void]$e.Add((Add-Cube $pk $bmp "coil_${cIdx}_l" @(6.5, $cy, 7.0) @(7.0, ($cy + 0.5), 9.0) $PAL_DURALUMIN    "pg_cl" -seed (230 + $cIdx) -rot $cRot -inflate (-0.012)))
        [void]$e.Add((Add-Cube $pk $bmp "coil_${cIdx}_r" @(9.0, $cy, 7.0) @(9.5, ($cy + 0.5), 9.0) $PAL_DURALUMIN    "pg_cr" -seed (240 + $cIdx) -rot $cRot -inflate (-0.012)))
        $cIdx++
    }

    # --- 4. Heavy Brass & Steel Pressure-Collar Ribs (y = 13.5..17.0) ---
    [void]$e.Add((Add-Cube $pk $bmp "press_base"   @(6.5, 13.5, 6.5) @(9.5, 14.5, 9.5) $PAL_GOLD_VEGAS "pg_pb"  -seed 250 -customFaces @{ north=$pressureBand; south=$pressureBand; east=$pressureBand; west=$pressureBand }))
    [void]$e.Add((Add-Cube $pk $bmp "press_core"   @(7.0, 14.5, 7.0) @(9.0, 16.5, 9.0) $PAL_AMBER_GLOW "pg_pc"  -glow $true -light 11))
    [void]$e.Add((Add-Cube $pk $bmp "press_rib_1"  @(6.5, 14.5, 6.5) @(9.5, 15.0, 9.5) $PAL_GOLD_VEGAS "pg_pr1" -seed 251 -rot (Make-Rot "y" 45 @(8.0, 14.75, 8.0)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "press_rib_2"  @(6.5, 15.5, 6.5) @(9.5, 16.0, 9.5) $PAL_GOLD_VEGAS "pg_pr2" -seed 252))
    [void]$e.Add((Add-Cube $pk $bmp "press_neck"   @(7.0, 16.0, 7.0) @(9.0, 17.0, 9.0) $PAL_IRON_DARK  "pg_pnk" -seed 253))

    # --- 5. Flared Heavy Conical Blast-Hammer Head (y = 17.0..22.5, unified steel & brass octagon!) ---
    [void]$e.Add((Add-Cube $pk $bmp "blast_head_0"  @(6.0, 17.0, 6.0) @(10.0, 19.0, 10.0) $PAL_STEEL_BRIGHT "pg_bh0" -seed 254 -customFaces @{ north=$blastFace; south=$blastFace; east=$blastFace; west=$blastFace }))
    [void]$e.Add((Add-Cube $pk $bmp "blast_head_45" @(6.0, 17.0, 6.0) @(10.0, 19.0, 10.0) $PAL_STEEL_BRIGHT "pg_bh45" -seed 255 -rot (Make-Rot "y" 45 @(8.0, 18.0, 8.0)) -inflate (-0.012) -skipFaces @("up","down") -customFaces @{ north=$blastFace; south=$blastFace; east=$blastFace; west=$blastFace }))
    [void]$e.Add((Add-Cube $pk $bmp "blast_cone_0"  @(6.5, 19.0, 6.5) @(9.5, 20.5, 9.5)   $PAL_STEEL_BRIGHT "pg_bc0" -seed 256))
    [void]$e.Add((Add-Cube $pk $bmp "blast_cone_45" @(6.5, 19.0, 6.5) @(9.5, 20.5, 9.5)   $PAL_STEEL_BRIGHT "pg_bc45" -seed 257 -rot (Make-Rot "y" 45 @(8.0, 19.75, 8.0)) -inflate (-0.010) -skipFaces @("up","down")))
    [void]$e.Add((Add-Cube $pk $bmp "blast_tip_0"   @(7.0, 20.5, 7.0) @(9.0, 21.5, 9.0)   $PAL_STEEL_BRIGHT "pg_bt0" -seed 258))
    [void]$e.Add((Add-Cube $pk $bmp "blast_tip_45"  @(7.0, 20.5, 7.0) @(9.0, 21.5, 9.0)   $PAL_STEEL_BRIGHT "pg_bt45" -seed 259 -rot (Make-Rot "y" 45 @(8.0, 21.0, 8.0)) -inflate (-0.008) -skipFaces @("up","down")))
    [void]$e.Add((Add-Cube $pk $bmp "blast_nose"    @(7.5, 21.5, 7.5) @(8.5, 22.5, 8.5)   $PAL_STEEL_BRIGHT "pg_bns" -seed 260))

    $bmp.Save((Join-Path $texDir "pogo_lance.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "pogo_lance" "pogo_lance" $e $DISP_LANCE
}

# Run all 7 builders (9 3D models)!
Build-CoinTossPistol
Build-SwitchGlaive
Build-DualModeHookShooter
Build-GravityWellFlail
Build-ThermalSawDisc
Build-GraveHarvesterScythe
Build-PogoLance

Write-Host "ALL 9 Trick & Transforming Weapon 3D Models built with 0 Audit-Model violations!" -ForegroundColor Cyan
