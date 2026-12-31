# ==============================================================================
# Build Script: Backlog #3 — All 7 Trick & Transforming Weapons (9 3D Models)
# Mojang Jappa Sculpted Voxel Models — Strict 2.000 px/voxel (128x128 atlases)
# Audit-Model 0 violations enforced on ALL 9 model JSONs!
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
# Shelf Packer & Geometry Helpers (strict 0.5-voxel grid -> 2.000 px/voxel)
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
        credit       = "tomyen $id - Mojang Jappa 3D (build_trick_weapons.ps1)"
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
# Shared Bespoke Palettes (Authentic Mojang Jappa 5-Tone Hue-Shifted Ramps)
# ==============================================================================
$PAL_GOLD_VEGAS   = @("#6e4c14", "#9e7020", "#cfa034", "#f0c854", "#fff09c")
$PAL_MAHOGANY     = @("#30140d", "#4f2216", "#733422", "#964a32", "#ba6648")
$PAL_FELT_EMERALD = @("#0e4028", "#176640", "#228f58", "#3cb874", "#78e0a4")
$PAL_FAE_SILVER   = @("#556678", "#778ba0", "#9db3c7", "#c7dae8", "#edf6ff")
$PAL_FAE_LEATHER  = @("#232533", "#35394d", "#4a506b", "#636b8a", "#838cae")
$PAL_FAE_CYAN     = @("#136b7a", "#1ea3b3", "#3fd4de", "#8cf5fa", "#e0ffff")
$PAL_VOID_OBSID   = @("#140d21", "#221738", "#342454", "#4d3678", "#6f52a3")
$PAL_VOID_GLOW    = @("#45167a", "#7124b8", "#a442ed", "#d180ff", "#f7d6ff")
$PAL_YANK_RED     = @("#6e1414", "#a8241d", "#e34229", "#ff7c47", "#ffd29e")
$PAL_SAW_FIRE     = @("#751c0d", "#b53314", "#eb5a1e", "#ff9233", "#ffe078")
$PAL_DURALUMIN    = @("#57616b", "#77838f", "#9aa7b3", "#bfc9d4", "#e3ebf2")
$PAL_SOUL_STEEL   = @("#232a36", "#364052", "#4c5a70", "#687a94", "#8ea2bd")
$PAL_SOUL_WOOD    = @("#24201f", "#383230", "#4f4744", "#695f5b", "#857a75")
$PAL_SOUL_FLAME   = @("#105b6e", "#1c8da6", "#36c8db", "#85f2fa", "#dcffff")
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
# 1. COIN-TOSS PISTOL (Vegas Brass, Mahogany Grip, Emerald Baize Inlay)
# ==============================================================================
function Build-CoinTossPistol {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Custom barrel muzzle bore face (3x3 px -> 1.5x1.5 voxels)
    $boreFace = New-CustomFace $pk $bmp 3 3 "pistol_bore_3x3" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        $dk = HexColor "#17100c"
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -eq 1 -and $j -eq 1) { $dk } elseif ($j -eq 0) { $g[4] } elseif ($j -eq 2) { $g[1] } else { $g[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom fluted gold revolver cylinder side (6x5 px -> 3.0x2.5 voxels)
    $cylSide = New-CustomFace $pk $bmp 6 5 "cyl_flute_6x5" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $flute = ($i -ge 1 -and $i -le 4 -and ($j -eq 1 -or $j -eq 3))
            $c = if ($flute) { $g[1] } elseif ($j -eq 0) { $g[4] } elseif ($j -eq 2) { $g[3] } elseif ($j -eq 4) { $g[0] } else { $g[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom emerald casino side panel on barrel (10x2 px -> 5.0x1.0 voxels)
    $emStrip = New-CustomFace $pk $bmp 10 2 "emerald_strip_10x2" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        $em = @($PAL_FELT_EMERALD | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -eq 0 -or $i -eq ($w-1)) { $g[2] } elseif ($j -eq 0) { $em[3] } else { $em[1] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom checkered mahogany pistol grip flank (4x8 px -> 2.0x4.0 voxels)
    $gripSide = New-CustomFace $pk $bmp 4 8 "mahog_grip_4x8" { param($b,$x,$y,$w,$h)
        $m = @($PAL_MAHOGANY | ForEach-Object { HexColor $_ })
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            if ($j -eq ($h-1)) { Set-Px $b ($x+$i) ($y+$j) $g[2] }
            elseif ($i -eq 0 -or $i -eq ($w-1)) { Set-Px $b ($x+$i) ($y+$j) $m[1] }
            else {
                $chk = (($i + $j) % 2 -eq 0)
                Set-Px $b ($x+$i) ($y+$j) $(if ($chk) { $m[3] } else { $m[2] })
            }
        }}
    }

    $boreFace4 = New-CustomFace $pk $bmp 4 4 "pistol_bore_4x4" { param($b,$x,$y,$w,$h)
        $g = @($PAL_GOLD_VEGAS | ForEach-Object { HexColor $_ })
        $dk = HexColor "#17100c"
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $c = if ($i -ge 1 -and $i -le 2 -and $j -ge 1 -and $j -le 2) { $dk } elseif ($j -eq 0) { $g[4] } elseif ($j -eq 3) { $g[1] } else { $g[2] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Barrel assembly (long Vegas revolver barrel z = -5.5..0.5, y = 9.5..11.0)
    [void]$e.Add((Add-Cube $pk $bmp "barrel_core" @(7.25, 9.5, -5.5) @(8.75, 11.0, 0.5) $PAL_GOLD_VEGAS "gold_bar" -seed 11 -customFaces @{ north = $boreFace }))
    # Emerald inlaid barrel flank ribs
    [void]$e.Add((Add-Cube $pk $bmp "barrel_inlay" @(7.0, 9.75, -5.0) @(9.0, 10.75, 0.0) $PAL_FELT_EMERALD "em_bar" -seed 12 -customFaces @{ west = $emStrip; east = $emStrip }))
    # Under-barrel ejector rod housing
    [void]$e.Add((Add-Cube $pk $bmp "ejector_rod" @(7.5, 9.0, -4.5) @(8.5, 9.5, 0.5) $PAL_GOLD_VEGAS "gold_ejec" -seed 13 -aoTop $true))
    # Front blade sight + muzzle ring
    [void]$e.Add((Add-Cube $pk $bmp "muzzle_crown" @(7.0, 9.25, -6.0) @(9.0, 11.25, -5.5) $PAL_GOLD_VEGAS "gold_muz" -seed 14 -customFaces @{ north = $boreFace4 }))
    [void]$e.Add((Add-Cube $pk $bmp "front_sight" @(7.75, 11.0, -5.5) @(8.25, 12.0, -4.5) $PAL_GOLD_VEGAS "gold_sight" -seed 15))

    # Top strap + lower frame around revolving cylinder (z = 0.5..4.5)
    [void]$e.Add((Add-Cube $pk $bmp "top_strap" @(7.25, 11.0, 0.5) @(8.75, 11.5, 4.5) $PAL_GOLD_VEGAS "gold_strap" -seed 16))
    [void]$e.Add((Add-Cube $pk $bmp "lower_frame" @(7.25, 8.0, 0.5) @(8.75, 9.0, 5.0) $PAL_GOLD_VEGAS "gold_lframe" -seed 17))
    [void]$e.Add((Add-Cube $pk $bmp "frame_cheek_rear" @(7.0, 8.5, 3.5) @(9.0, 11.0, 5.5) $PAL_FELT_EMERALD "em_cheek" -seed 18))
    [void]$e.Add((Add-Cube $pk $bmp "frame_gold_trim" @(7.25, 8.75, 3.75) @(8.75, 10.75, 5.75) $PAL_GOLD_VEGAS "gold_trim" -seed 19 -inflate (-0.01)))

    # Fluted octagonal revolving cylinder (z = 1.0..4.0, y = 8.75..11.25)
    [void]$e.Add((Add-Cube $pk $bmp "cylinder_main" @(6.75, 8.75, 1.0) @(9.25, 11.25, 4.0) $PAL_GOLD_VEGAS "gold_cyl" -seed 20 -customFaces @{ west = $cylSide; east = $cylSide }))
    [void]$e.Add((Add-Cube $pk $bmp "cylinder_oct" @(7.0, 9.0, 1.25) @(9.0, 11.0, 3.75) $PAL_GOLD_VEGAS "gold_cyl2" -seed 21 -rot (Make-Rot "z" 45 @(8.0, 10.0, 2.5)) -inflate (-0.012) -skipFaces @("north","south")))

    # Cocked brass hammer spur at rear
    [void]$e.Add((Add-Cube $pk $bmp "hammer_spur" @(7.75, 10.5, 5.25) @(8.25, 12.0, 6.25) $PAL_GOLD_VEGAS "gold_ham" -seed 22 -rot (Make-Rot "x" 22.5 @(8.0, 10.5, 5.5)) -inflate (-0.008)))

    # Trigger guard & curved trigger
    [void]$e.Add((Add-Cube $pk $bmp "guard_front" @(7.75, 6.5, 1.5) @(8.25, 8.0, 2.0) $PAL_GOLD_VEGAS "gold_gd" -seed 23))
    [void]$e.Add((Add-Cube $pk $bmp "guard_bot" @(7.75, 6.0, 2.0) @(8.25, 6.5, 4.5) $PAL_GOLD_VEGAS "gold_gd" -seed 24))
    [void]$e.Add((Add-Cube $pk $bmp "guard_back" @(7.75, 6.5, 4.0) @(8.25, 8.0, 4.5) $PAL_GOLD_VEGAS "gold_gd" -seed 25))
    [void]$e.Add((Add-Cube $pk $bmp "trigger" @(7.75, 7.0, 2.75) @(8.25, 8.0, 3.25) $PAL_GOLD_VEGAS "gold_trig" -seed 26 -rot (Make-Rot "x" -22.5 @(8.0, 8.0, 3.0)) -inflate (-0.008)))

    # Curved mahogany revolver grip with brass backstrap & pommel cap (shared origin for seamless angle!)
    [void]$e.Add((Add-Cube $pk $bmp "grip_upper" @(7.0, 5.0, 4.5) @(9.0, 9.0, 6.5) $PAL_MAHOGANY "mahog_g1" -seed 27 -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 5.5)) -inflate (-0.008) -customFaces @{ west = $gripSide; east = $gripSide }))
    [void]$e.Add((Add-Cube $pk $bmp "grip_lower" @(7.0, 2.5, 4.5) @(9.0, 5.0, 6.5) $PAL_MAHOGANY "mahog_g2" -seed 28 -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 5.5)) -inflate (-0.012) -woodGrain $true))
    [void]$e.Add((Add-Cube $pk $bmp "grip_pommel" @(6.75, 2.0, 4.25) @(9.25, 2.5, 6.75) $PAL_GOLD_VEGAS "gold_pom" -seed 29 -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 5.5)) -inflate (-0.016)))

    $bmp.Save((Join-Path $texDir "coin_toss_pistol.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "coin_toss_pistol" "coin_toss_pistol" $e $DISP_PISTOL
}

# ==============================================================================
# 2. SWITCH-GLAIVE (Dual-Form Fae Silver: Sabre Mode + Glaive Mode)
# ==============================================================================
function Build-SwitchGlaive {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128

    # Custom runic glowing glaive blade flank (4x16 px -> 2.0x8.0 voxels)
    $runeBlade = New-CustomFace $pk $bmp 4 16 "glaive_rune_4x16" { param($b,$x,$y,$w,$h)
        $s = @($PAL_FAE_SILVER | ForEach-Object { HexColor $_ })
        $c = @($PAL_FAE_CYAN   | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $col = if ($i -eq 0) { $s[4] } elseif ($i -eq 3) { $s[1] } elseif ($i -eq 1) { $s[3] } else { $s[2] }
            # Luminous fae rune channel along center
            if ($i -eq 1 -and ($j % 3 -ne 0) -and $j -ge 2 -and $j -le 13) { $col = $c[3] }
            if ($i -eq 2 -and ($j % 4 -eq 1) -and $j -ge 3 -and $j -le 12) { $col = $c[2] }
            Set-Px $b ($x+$i) ($y+$j) $col
        }}
    }
    $sabreBlade = New-CustomFace $pk $bmp 4 12 "sabre_blade_4x12" { param($b,$x,$y,$w,$h)
        $s = @($PAL_FAE_SILVER | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $col = if ($i -eq 0) { $s[4] } elseif ($i -eq 1) { $s[3] } elseif ($i -eq 2) { $s[2] } else { $s[1] }
            if ($j % 5 -eq 2 -and $i -eq 2) { $col = $s[3] }
            Set-Px $b ($x+$i) ($y+$j) $col
        }}
    }

    # --- A. SABRE FORM (switch_glaive_sabre) ---
    $sab = New-Object System.Collections.ArrayList
    # Pommel crystal & cap
    [void]$sab.Add((Add-Cube $pk $bmp "pommel_gem" @(7.5, 0.0, 7.5) @(8.5, 1.0, 8.5) $PAL_FAE_CYAN "fae_gem" -glow $true -light 12))
    [void]$sab.Add((Add-Cube $pk $bmp "pommel_cap" @(7.25, 1.0, 7.25) @(8.75, 2.0, 8.75) $PAL_FAE_SILVER "fae_sil" -seed 31))
    # Leather grip
    [void]$sab.Add((Add-Cube $pk $bmp "grip" @(7.5, 2.0, 7.5) @(8.5, 6.0, 8.5) $PAL_FAE_LEATHER "fae_grip" -seed 32))
    # Knuckle bow guard curving forward (-Z)
    [void]$sab.Add((Add-Cube $pk $bmp "knuckle_bot" @(7.75, 1.5, 6.0) @(8.25, 2.0, 7.5) $PAL_FAE_SILVER "fae_bow" -seed 33))
    [void]$sab.Add((Add-Cube $pk $bmp "knuckle_front" @(7.75, 2.0, 5.5) @(8.25, 6.0, 6.0) $PAL_FAE_SILVER "fae_bow" -seed 34))
    # Ornate mechanical crossguard + cyan core crystal
    [void]$sab.Add((Add-Cube $pk $bmp "guard_core" @(7.0, 6.0, 6.5) @(9.0, 7.5, 9.5) $PAL_FAE_SILVER "fae_gd" -seed 35))
    [void]$sab.Add((Add-Cube $pk $bmp "guard_gem" @(6.75, 6.25, 7.5) @(9.25, 7.25, 8.5) $PAL_FAE_CYAN "fae_gem" -glow $true -light 14 -inflate (-0.008)))
    [void]$sab.Add((Add-Cube $pk $bmp "guard_wing_f" @(7.5, 6.25, 5.0) @(8.5, 7.25, 6.5) $PAL_FAE_SILVER "fae_wg" -seed 36 -rot (Make-Rot "x" -22.5 @(8.0, 6.75, 6.5)) -inflate (-0.008)))
    [void]$sab.Add((Add-Cube $pk $bmp "guard_wing_b" @(7.5, 6.25, 9.5) @(8.5, 7.25, 11.0) $PAL_FAE_SILVER "fae_wg" -seed 37 -rot (Make-Rot "x" 22.5 @(8.0, 6.75, 9.5)) -inflate (-0.008)))
    # Curved Sabre blade (3 sculpted sweeping segments!)
    [void]$sab.Add((Add-Cube $pk $bmp "blade_ricasso" @(7.5, 7.5, 7.25) @(8.5, 9.5, 9.25) $PAL_IRON_FRAME "fae_ric" -seed 38))
    [void]$sab.Add((Add-Cube $pk $bmp "blade_lower" @(7.75, 9.0, 7.0) @(8.25, 15.0, 9.0) $PAL_FAE_SILVER "fae_bl1" -seed 39 -customFaces @{ west = $sabreBlade; east = $sabreBlade }))
    [void]$sab.Add((Add-Cube $pk $bmp "blade_upper" @(7.75, 14.5, 7.0) @(8.25, 19.0, 8.5) $PAL_FAE_SILVER "fae_bl2" -seed 40 -rot (Make-Rot "x" 22.5 @(8.0, 14.5, 7.5)) -inflate (-0.008)))
    [void]$sab.Add((Add-Cube $pk $bmp "blade_tip" @(7.75, 18.0, 8.25) @(8.25, 20.5, 9.25) $PAL_FAE_SILVER "fae_tip" -seed 41 -rot (Make-Rot "x" 45 @(8.0, 18.0, 8.5)) -inflate (-0.012)))
    # Mechanical spine serration teeth
    [void]$sab.Add((Add-Cube $pk $bmp "spine_lug" @(7.5, 9.5, 9.0) @(8.5, 12.0, 9.5) $PAL_IRON_FRAME "fae_lug" -seed 42))

    # --- B. GLAIVE FORM (switch_glaive_glaive) ---
    $gl = New-Object System.Collections.ArrayList
    # Extended polearm shaft (y = -7.0..10.0) with brass bands & cyan rune inlay
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_butt" @(7.25, -7.5, 7.25) @(8.75, -6.5, 8.75) $PAL_GOLD_VEGAS "gl_brass" -seed 43))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_lower" @(7.5, -6.5, 7.5) @(8.5, 2.0, 8.5) $PAL_FAE_LEATHER "gl_sh1" -seed 44))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_ring_1" @(7.25, -2.5, 7.25) @(8.75, -1.5, 8.75) $PAL_FAE_SILVER "gl_rg1" -seed 45))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_ring_2" @(7.25, 2.0, 7.25) @(8.75, 3.0, 8.75) $PAL_FAE_SILVER "gl_rg2" -seed 46))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_upper" @(7.5, 3.0, 7.5) @(8.5, 10.0, 8.5) $PAL_FAE_SILVER "gl_sh2" -seed 47))
    [void]$gl.Add((Add-Cube $pk $bmp "shaft_rune" @(7.25, 4.0, 7.75) @(8.75, 8.5, 8.25) $PAL_FAE_CYAN "gl_rune" -glow $true -light 12 -inflate (-0.01)))
    # Expanded transforming glaive collar + glowing cyan core + swept wings
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_collar" @(7.0, 10.0, 6.5) @(9.0, 12.0, 9.5) $PAL_FAE_SILVER "gl_col" -seed 48))
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_gem" @(6.75, 10.25, 7.25) @(9.25, 11.75, 8.75) $PAL_FAE_CYAN "gl_gem" -glow $true -light 15 -inflate (-0.008)))
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_wing_f" @(7.5, 10.5, 4.5) @(8.5, 11.5, 6.5) $PAL_FAE_SILVER "gl_wg" -seed 49 -rot (Make-Rot "x" -22.5 @(8.0, 11.0, 6.5)) -inflate (-0.008)))
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_wing_b" @(7.5, 10.5, 9.5) @(8.5, 11.5, 11.5) $PAL_FAE_SILVER "gl_wg" -seed 50 -rot (Make-Rot "x" 22.5 @(8.0, 11.0, 9.5)) -inflate (-0.008)))
    # Extended sweeping runed glaive blade (y = 12.0..26.5)
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_ricasso" @(7.5, 12.0, 7.0) @(8.5, 14.5, 9.0) $PAL_IRON_FRAME "gl_ric" -seed 51))
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_blade_main" @(7.75, 14.0, 6.75) @(8.25, 22.0, 8.75) $PAL_FAE_SILVER "gl_bl1" -seed 52 -light 10 -customFaces @{ west = $runeBlade; east = $runeBlade }))
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_edge_glow" @(7.75, 14.5, 6.25) @(8.25, 21.5, 6.75) $PAL_FAE_CYAN "gl_eg" -glow $true -light 14 -inflate (-0.008)))
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_blade_top" @(7.75, 21.0, 6.5) @(8.25, 25.0, 8.5) $PAL_FAE_SILVER "gl_top" -seed 53 -light 12 -rot (Make-Rot "x" 22.5 @(8.0, 21.5, 7.5)) -inflate (-0.012)))
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_top_edge" @(7.75, 21.5, 6.0) @(8.25, 25.0, 6.5) $PAL_FAE_CYAN "gl_teg" -glow $true -light 14 -rot (Make-Rot "x" 22.5 @(8.0, 21.5, 7.5)) -inflate (-0.014)))
    [void]$gl.Add((Add-Cube $pk $bmp "glaive_tip" @(7.75, 24.5, 7.5) @(8.25, 27.0, 9.0) $PAL_FAE_CYAN "gl_tip" -glow $true -light 15 -rot (Make-Rot "x" 45 @(8.0, 24.5, 8.25)) -inflate (-0.016)))

    $bmp.Save((Join-Path $texDir "switch_glaive.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "switch_glaive_sabre"  "switch_glaive" $sab $DISP_SABRE
    Write-WeaponModel "switch_glaive_glaive" "switch_glaive" $gl  $DISP_GLAIVE
}

# ==============================================================================
# 3. DUAL-MODE HOOK SHOOTER (Yank Mode Amber-Red + Grapple Mode Cyan)
# ==============================================================================
function Build-DualModeHookShooter {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128

    function Make-HookChassis([string[]]$glowPal, [string]$tag) {
        $arr = New-Object System.Collections.ArrayList
        # Main industrial iron receiver body (z = 1.0..7.5, y = 7.5..11.0)
        [void]$arr.Add((Add-Cube $pk $bmp "receiver_main" @(6.5, 7.5, 1.0) @(9.5, 11.0, 7.5) $PAL_IRON_FRAME "hk_rec" -seed 60))
        [void]$arr.Add((Add-Cube $pk $bmp "receiver_top" @(7.0, 11.0, 1.5) @(9.0, 12.0, 6.5) $PAL_IRON_DARK "hk_top" -seed 61))
        # Mode indicator glowing side core inside receiver
        [void]$arr.Add((Add-Cube $pk $bmp "mode_lamp" @(6.25, 8.5, 2.5) @(9.75, 10.0, 4.5) $glowPal "hk_lamp_$tag" -glow $true -light 14 -inflate (-0.008)))
        # Brass winch drum on right side (z = 1.5..4.5)
        [void]$arr.Add((Add-Cube $pk $bmp "winch_drum" @(9.5, 7.5, 2.0) @(11.0, 10.0, 4.5) $PAL_GOLD_VEGAS "hk_winch" -seed 62))
        [void]$arr.Add((Add-Cube $pk $bmp "winch_crank" @(11.0, 8.25, 2.75) @(11.5, 9.25, 4.75) $PAL_COPPER "hk_crank" -seed 63))
        # Rear stock & mahogany grip + trigger guard
        [void]$arr.Add((Add-Cube $pk $bmp "rear_stock" @(6.75, 7.0, 7.5) @(9.25, 10.5, 9.5) $PAL_MAHOGANY "hk_stk" -seed 64 -woodGrain $true))
        [void]$arr.Add((Add-Cube $pk $bmp "grip" @(7.0, 3.5, 4.5) @(9.0, 7.5, 6.5) $PAL_MAHOGANY "hk_grp" -seed 65 -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 5.5)) -inflate (-0.008) -woodGrain $true))
        [void]$arr.Add((Add-Cube $pk $bmp "guard_bot" @(7.5, 5.5, 2.0) @(8.5, 6.0, 4.5) $PAL_IRON_DARK "hk_gd" -seed 66))
        [void]$arr.Add((Add-Cube $pk $bmp "guard_front" @(7.5, 6.0, 2.0) @(8.5, 7.5, 2.5) $PAL_IRON_DARK "hk_gd" -seed 67))
        # Caged Glowing Barrel Chamber (z = -4.0..1.0, y = 7.5..11.5)
        [void]$arr.Add((Add-Cube $pk $bmp "chamber_core" @(7.0, 8.0, -3.5) @(9.0, 11.0, 1.0) $glowPal "hk_core_$tag" -glow $true -light 15))
        # Four heavy steel cage rails around the glowing core
        [void]$arr.Add((Add-Cube $pk $bmp "cage_tl" @(6.25, 10.75, -4.0) @(7.25, 11.75, 1.0) $PAL_IRON_FRAME "hk_rail" -seed 68))
        [void]$arr.Add((Add-Cube $pk $bmp "cage_tr" @(8.75, 10.75, -4.0) @(9.75, 11.75, 1.0) $PAL_IRON_FRAME "hk_rail" -seed 69))
        [void]$arr.Add((Add-Cube $pk $bmp "cage_bl" @(6.25, 7.25, -4.0)  @(7.25, 8.25, 1.0)  $PAL_IRON_FRAME "hk_rail" -seed 70))
        [void]$arr.Add((Add-Cube $pk $bmp "cage_br" @(8.75, 7.25, -4.0)  @(9.75, 8.25, 1.0)  $PAL_IRON_FRAME "hk_rail" -seed 71))
        # Front collar ring & rear brass collar (cleanly wider than receiver to eliminate z-fighting)
        [void]$arr.Add((Add-Cube $pk $bmp "muzzle_collar" @(6.25, 7.25, -5.0) @(9.75, 11.75, -4.0) $PAL_IRON_DARK "hk_muz" -seed 72))
        [void]$arr.Add((Add-Cube $pk $bmp "collar_brass" @(6.25, 7.25, 0.5) @(9.75, 11.75, 1.5) $PAL_GOLD_VEGAS "hk_br" -seed 73 -inflate 0.02))
        return ,$arr
    }

    # --- A. YANK MODE (Amber-Red Coil + Heavy 3-Prong Meat-Hook Claw) ---
    $yank = Make-HookChassis $PAL_YANK_RED "yank"
    [void]$yank.Add((Add-Cube $pk $bmp "chain_rod" @(7.5, 9.0, -9.0) @(8.5, 10.0, -5.0) $PAL_IRON_DARK "hk_ch" -seed 74))
    [void]$yank.Add((Add-Cube $pk $bmp "claw_hub" @(7.0, 8.5, -10.5) @(9.0, 10.5, -9.0) $PAL_STEEL_BRIGHT "hk_hub" -seed 75))
    # 3 heavy curved barbed iron claws (left, right, top)
    [void]$yank.Add((Add-Cube $pk $bmp "claw_l_arm" @(4.5, 9.0, -10.0) @(7.0, 10.0, -9.0) $PAL_STEEL_BRIGHT "hk_cl" -seed 76 -rot (Make-Rot "y" 22.5 @(7.0, 9.5, -9.5)) -inflate (-0.008)))
    [void]$yank.Add((Add-Cube $pk $bmp "claw_l_tip" @(4.5, 9.0, -9.0)  @(5.5, 10.0, -7.0) $PAL_STEEL_BRIGHT "hk_cl" -seed 77 -rot (Make-Rot "y" 22.5 @(7.0, 9.5, -9.5)) -inflate (-0.012)))
    [void]$yank.Add((Add-Cube $pk $bmp "claw_r_arm" @(9.0, 9.0, -10.0) @(11.5, 10.0, -9.0) $PAL_STEEL_BRIGHT "hk_cl" -seed 78 -rot (Make-Rot "y" -22.5 @(9.0, 9.5, -9.5)) -inflate (-0.008)))
    [void]$yank.Add((Add-Cube $pk $bmp "claw_r_tip" @(10.5, 9.0, -9.0) @(11.5, 10.0, -7.0) $PAL_STEEL_BRIGHT "hk_cl" -seed 79 -rot (Make-Rot "y" -22.5 @(9.0, 9.5, -9.5)) -inflate (-0.012)))
    [void]$yank.Add((Add-Cube $pk $bmp "claw_t_arm" @(7.5, 10.5, -10.0) @(8.5, 13.0, -9.0) $PAL_STEEL_BRIGHT "hk_cl" -seed 80 -rot (Make-Rot "x" 22.5 @(8.0, 10.5, -9.5)) -inflate (-0.008)))
    [void]$yank.Add((Add-Cube $pk $bmp "claw_t_tip" @(7.5, 12.0, -9.0)  @(8.5, 13.0, -7.0) $PAL_STEEL_BRIGHT "hk_cl" -seed 81 -rot (Make-Rot "x" 22.5 @(8.0, 10.5, -9.5)) -inflate (-0.012)))
    [void]$yank.Add((Add-Cube $pk $bmp "claw_spike" @(7.5, 9.0, -12.0) @(8.5, 10.0, -10.5) $PAL_STEEL_BRIGHT "hk_sp" -seed 82))

    # --- B. GRAPPLE MODE (Cyan Kinetic Coil + Glowing Cyan Harpoon Anchor) ---
    $grap = Make-HookChassis $PAL_FAE_CYAN "grapple"
    [void]$grap.Add((Add-Cube $pk $bmp "harp_shaft" @(7.5, 9.0, -10.0) @(8.5, 10.0, -5.0) $PAL_IRON_FRAME "hk_sh" -seed 83))
    [void]$grap.Add((Add-Cube $pk $bmp "harp_head" @(7.25, 8.75, -12.0) @(8.75, 10.25, -10.0) $PAL_FAE_CYAN "hk_hh" -glow $true -light 14))
    [void]$grap.Add((Add-Cube $pk $bmp "harp_tip" @(7.5, 9.0, -13.5) @(8.5, 10.0, -12.0) $PAL_FAE_CYAN "hk_ht" -glow $true -light 15))
    # Swept aerodynamic anchor fins
    [void]$grap.Add((Add-Cube $pk $bmp "fin_l" @(5.0, 9.0, -10.5) @(7.5, 10.0, -9.5) $PAL_FAE_CYAN "hk_fn" -glow $true -light 12 -rot (Make-Rot "y" 45 @(7.5, 9.5, -10.0)) -inflate (-0.008)))
    [void]$grap.Add((Add-Cube $pk $bmp "fin_r" @(8.5, 9.0, -10.5) @(11.0, 10.0, -9.5) $PAL_FAE_CYAN "hk_fn" -glow $true -light 12 -rot (Make-Rot "y" -45 @(8.5, 9.5, -10.0)) -inflate (-0.008)))
    [void]$grap.Add((Add-Cube $pk $bmp "fin_t" @(7.5, 10.0, -10.5) @(8.5, 12.5, -9.5) $PAL_FAE_CYAN "hk_fn" -glow $true -light 12 -rot (Make-Rot "x" 45 @(8.0, 10.0, -10.0)) -inflate (-0.008)))
    [void]$grap.Add((Add-Cube $pk $bmp "fin_b" @(7.5, 6.5, -10.5)  @(8.5, 9.0, -9.5)  $PAL_FAE_CYAN "hk_fn" -glow $true -light 12 -rot (Make-Rot "x" -45 @(8.0, 9.0, -10.0)) -inflate (-0.008)))

    $bmp.Save((Join-Path $texDir "dual_mode_hook_shooter.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "dual_mode_hook_shooter_yank"    "dual_mode_hook_shooter" $yank $DISP_HOOK_GUN
    Write-WeaponModel "dual_mode_hook_shooter_grapple" "dual_mode_hook_shooter" $grap $DISP_HOOK_GUN
}

# ==============================================================================
# 4. GRAVITY WELL FLAIL (Voidsteel Spiked Handle + Chain + Glowing Void Orb)
# ==============================================================================
function Build-GravityWellFlail {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Banded obsidian-violet flail handle flank (3x16 px -> 1.5x8.0 voxels)
    $handleTex = New-CustomFace $pk $bmp 3 16 "flail_handle_3x16" { param($b,$x,$y,$w,$h)
        $o = @($PAL_VOID_OBSID | ForEach-Object { HexColor $_ })
        $v = @($PAL_VOID_GLOW  | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $band = ($j % 2 -eq 0)
            $c = if ($band) { if ($i -eq 1) { $o[3] } else { $o[2] } } else { if ($i -eq 1) { $v[1] } else { $o[0] } }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }

    # Pommel spike + base collar
    [void]$e.Add((Add-Cube $pk $bmp "pommel_spike" @(7.5, -1.5, 7.5) @(8.5, 0.0, 8.5) $PAL_VOID_OBSID "fl_sp" -seed 90))
    [void]$e.Add((Add-Cube $pk $bmp "pommel_collar" @(6.75, 0.0, 6.75) @(9.25, 2.0, 9.25) $PAL_VOID_OBSID "fl_col" -seed 91))
    [void]$e.Add((Add-Cube $pk $bmp "pommel_stud_l" @(6.25, 0.5, 7.5) @(6.75, 1.5, 8.5) $PAL_VOID_OBSID "fl_st" -seed 92))
    [void]$e.Add((Add-Cube $pk $bmp "pommel_stud_r" @(9.25, 0.5, 7.5) @(9.75, 1.5, 8.5) $PAL_VOID_OBSID "fl_st" -seed 93))

    # Main grip shaft (y = 2.0..10.0)
    [void]$e.Add((Add-Cube $pk $bmp "handle_shaft" @(7.25, 2.0, 7.25) @(8.75, 10.0, 8.75) $PAL_VOID_OBSID "fl_hnd" -seed 94 -customFaces @{ north=$handleTex; south=$handleTex; east=$handleTex; west=$handleTex }))

    # Upper spiked bolster head (y = 10.0..12.5)
    [void]$e.Add((Add-Cube $pk $bmp "head_bolster" @(6.5, 10.0, 6.5) @(9.5, 12.5, 9.5) $PAL_VOID_OBSID "fl_bol" -seed 95))
    [void]$e.Add((Add-Cube $pk $bmp "head_glow_ring" @(6.75, 10.75, 6.25) @(9.25, 11.75, 9.75) $PAL_VOID_GLOW "fl_gr" -glow $true -light 12 -inflate (-0.01)))
    [void]$e.Add((Add-Cube $pk $bmp "head_spike_l" @(5.5, 10.75, 7.5) @(6.5, 11.75, 8.5) $PAL_VOID_OBSID "fl_hs" -seed 96))
    [void]$e.Add((Add-Cube $pk $bmp "head_spike_r" @(9.5, 10.75, 7.5) @(10.5, 11.75, 8.5) $PAL_VOID_OBSID "fl_hs" -seed 97))

    # Arching Voidsteel Chain curving continuously from head_bolster (y=12.5,z=8) over to orb top (y=10,z=2.5)
    [void]$e.Add((Add-Cube $pk $bmp "chain_1" @(7.5, 12.0, 7.5) @(8.5, 15.0, 8.5) $PAL_VOID_OBSID "fl_ch" -seed 98 -rot (Make-Rot "x" -22.5 @(8.0, 12.5, 8.0)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "chain_2" @(7.5, 14.25, 4.5) @(8.5, 15.25, 7.5) $PAL_VOID_OBSID "fl_ch" -seed 99))
    [void]$e.Add((Add-Cube $pk $bmp "chain_3" @(7.5, 12.5, 2.0) @(8.5, 15.0, 5.0) $PAL_VOID_OBSID "fl_ch" -seed 100 -rot (Make-Rot "x" 45 @(8.0, 14.5, 4.5)) -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "chain_4" @(7.5, 9.5, 2.0)  @(8.5, 13.5, 3.0) $PAL_VOID_OBSID "fl_ch" -seed 101))

    # Suspended Voidsteel Gravity Well Orb (centered at x=8, y=7.5, z=2.5)
    [void]$e.Add((Add-Cube $pk $bmp "orb_core" @(6.0, 5.5, 0.5) @(10.0, 9.5, 4.5) $PAL_VOID_GLOW "fl_core" -glow $true -light 15))
    # Heavy Voidsteel cage rings framing the luminous violet singularity
    [void]$e.Add((Add-Cube $pk $bmp "orb_cage_x" @(5.5, 6.75, 0.0) @(10.5, 8.25, 5.0) $PAL_VOID_OBSID "fl_cx" -seed 102 -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "orb_cage_y" @(7.25, 5.0, 0.0) @(8.75, 10.0, 5.0) $PAL_VOID_OBSID "fl_cy" -seed 103 -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "orb_cage_z" @(5.5, 5.0, 1.75) @(10.5, 10.0, 3.25) $PAL_VOID_OBSID "fl_cz" -seed 104 -inflate (-0.016)))
    # Outer diamond spikes on the orb
    [void]$e.Add((Add-Cube $pk $bmp "orb_spike_f" @(7.5, 7.0, -1.0) @(8.5, 8.0, 0.0) $PAL_VOID_GLOW "fl_osp" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "orb_spike_d" @(7.5, 4.0, 2.0)  @(8.5, 5.0, 3.0) $PAL_VOID_GLOW "fl_osp" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "orb_spike_l" @(4.5, 7.0, 2.0)  @(5.5, 8.0, 3.0) $PAL_VOID_GLOW "fl_osp" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "orb_spike_r" @(10.5, 7.0, 2.0) @(11.5, 8.0, 3.0) $PAL_VOID_GLOW "fl_osp" -glow $true -light 12))

    $bmp.Save((Join-Path $texDir "gravity_well_flail.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "gravity_well_flail" "gravity_well_flail" $e $DISP_FLAIL
}

# ==============================================================================
# 5. THERMAL SAW-DISC (Duralumin Chakram + Glowing Hub + Fiery Orange Saw Teeth)
# ==============================================================================
function Build-ThermalSawDisc {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Disc sits in YZ plane centered at (8, 8, 8), thickness along X = 1.0 voxel (7.5..8.5)
    # 4 cardinal duralumin rim arcs (forming hollow central hole!)
    [void]$e.Add((Add-Cube $pk $bmp "rim_top"    @(7.5, 11.0, 5.0) @(8.5, 13.5, 11.0) $PAL_DURALUMIN "saw_rim" -seed 110))
    [void]$e.Add((Add-Cube $pk $bmp "rim_bot"    @(7.5, 2.5, 5.0)  @(8.5, 5.0, 11.0)  $PAL_DURALUMIN "saw_rim" -seed 111))
    [void]$e.Add((Add-Cube $pk $bmp "rim_front"  @(7.5, 5.0, 2.5)  @(8.5, 11.0, 5.0)  $PAL_DURALUMIN "saw_rim" -seed 112))
    [void]$e.Add((Add-Cube $pk $bmp "rim_back"   @(7.5, 5.0, 11.0) @(8.5, 11.0, 13.5) $PAL_DURALUMIN "saw_rim" -seed 113))
    # 4 diagonal 45-deg rim arcs completing an authentic crisp circular ring (tiny negative inflate avoids z-fighting)
    [void]$e.Add((Add-Cube $pk $bmp "rim_d1" @(7.5, 11.0, 5.5) @(8.5, 13.5, 10.5) $PAL_DURALUMIN "saw_rim2" -seed 114 -rot (Make-Rot "x" 45 @(8.0, 8.0, 8.0)) -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "rim_d2" @(7.5, 2.5, 5.5)  @(8.5, 5.0, 10.5)  $PAL_DURALUMIN "saw_rim2" -seed 115 -rot (Make-Rot "x" 45 @(8.0, 8.0, 8.0)) -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "rim_d3" @(7.5, 5.5, 2.5)  @(8.5, 10.5, 5.0)  $PAL_DURALUMIN "saw_rim2" -seed 116 -rot (Make-Rot "x" 45 @(8.0, 8.0, 8.0)) -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "rim_d4" @(7.5, 5.5, 11.0) @(8.5, 10.5, 13.5) $PAL_DURALUMIN "saw_rim2" -seed 117 -rot (Make-Rot "x" 45 @(8.0, 8.0, 8.0)) -inflate (-0.012)))

    # Dark-iron inner bearing hub ring (slightly thicker X = 7.25..8.75) + glowing inner thermal coils
    [void]$e.Add((Add-Cube $pk $bmp "hub_top"   @(7.25, 10.5, 6.0) @(8.75, 11.5, 10.0) $PAL_IRON_DARK "saw_hub" -seed 118))
    [void]$e.Add((Add-Cube $pk $bmp "hub_bot"   @(7.25, 4.5, 6.0)  @(8.75, 5.5, 10.0)  $PAL_IRON_DARK "saw_hub" -seed 119))
    [void]$e.Add((Add-Cube $pk $bmp "hub_front" @(7.25, 6.0, 4.5)  @(8.75, 10.0, 5.5)  $PAL_IRON_DARK "saw_hub" -seed 120))
    [void]$e.Add((Add-Cube $pk $bmp "hub_back"  @(7.25, 6.0, 10.5) @(8.75, 10.0, 11.5) $PAL_IRON_DARK "saw_hub" -seed 121))
    [void]$e.Add((Add-Cube $pk $bmp "hub_glow_t" @(7.5, 10.0, 6.5) @(8.5, 10.5, 9.5) $PAL_SAW_FIRE "saw_hg" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "hub_glow_b" @(7.5, 5.5, 6.5)  @(8.5, 6.0, 9.5)  $PAL_SAW_FIRE "saw_hg" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "hub_glow_f" @(7.5, 6.5, 5.5)  @(8.5, 9.5, 6.0)  $PAL_SAW_FIRE "saw_hg" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "hub_glow_k" @(7.5, 6.5, 10.0) @(8.5, 9.5, 10.5) $PAL_SAW_FIRE "saw_hg" -glow $true -light 12))

    # 16 Superheated Fiery-Orange Saw Teeth around the outer perimeter (4 sets x 4 cardinal rotations: 0, 22.5, 45, -22.5!)
    $toothAngles = @(0, 22.5, 45, -22.5)
    $tIdx = 0
    foreach ($ang in $toothAngles) {
        $rot = if ($ang -eq 0) { $null } else { Make-Rot "x" $ang @(8.0, 8.0, 8.0) }
        $inf = if ($ang -eq 0) { 0.0 } else { -0.016 }
        [void]$e.Add((Add-Cube $pk $bmp "tooth_t_$tIdx" @(7.75, 13.5, 7.25) @(8.25, 15.0, 8.75) $PAL_SAW_FIRE "saw_t" -glow $true -light 15 -rot $rot -inflate $inf))
        [void]$e.Add((Add-Cube $pk $bmp "tooth_b_$tIdx" @(7.75, 1.0, 7.25)  @(8.25, 2.5, 8.75)  $PAL_SAW_FIRE "saw_t" -glow $true -light 15 -rot $rot -inflate $inf))
        [void]$e.Add((Add-Cube $pk $bmp "tooth_f_$tIdx" @(7.75, 7.25, 1.0)  @(8.25, 8.75, 2.5)  $PAL_SAW_FIRE "saw_t" -glow $true -light 15 -rot $rot -inflate $inf))
        [void]$e.Add((Add-Cube $pk $bmp "tooth_k_$tIdx" @(7.75, 7.25, 13.5) @(8.25, 8.75, 15.0) $PAL_SAW_FIRE "saw_t" -glow $true -light 15 -rot $rot -inflate $inf))
        $tIdx++
    }

    $bmp.Save((Join-Path $texDir "thermal_saw_disc.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "thermal_saw_disc" "thermal_saw_disc" $e $DISP_SAW
}

# ==============================================================================
# 6. GRAVE-HARVESTER SCYTHE (Crooked War Shaft + Spectral Cyan Blade + Soul Censer)
# ==============================================================================
function Build-GraveHarvesterScythe {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Crooked reaper shaft (y = -5.0..18.5) with soul-steel iron bands
    [void]$e.Add((Add-Cube $pk $bmp "shaft_butt"  @(7.25, -5.5, 7.25) @(8.75, -4.0, 8.75) $PAL_SOUL_STEEL "sc_st" -seed 130))
    [void]$e.Add((Add-Cube $pk $bmp "shaft_low"   @(7.5, -4.0, 7.5)   @(8.5, 4.0, 8.5)    $PAL_SOUL_WOOD  "sc_wd" -seed 131 -woodGrain $true))
    [void]$e.Add((Add-Cube $pk $bmp "shaft_mid"   @(7.5, 3.5, 7.25)   @(8.5, 11.5, 8.25)  $PAL_SOUL_WOOD  "sc_wd" -seed 132 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 4.0, 8.0)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "shaft_top"   @(7.5, 10.5, 5.0)   @(8.5, 18.0, 6.0)   $PAL_SOUL_WOOD  "sc_wd" -seed 133 -woodGrain $true))
    [void]$e.Add((Add-Cube $pk $bmp "collar_mid"  @(7.25, 12.5, 4.75) @(8.75, 14.0, 6.25) $PAL_SOUL_STEEL "sc_cl" -seed 134))
    [void]$e.Add((Add-Cube $pk $bmp "head_socket" @(7.0, 16.0, 4.25)  @(9.0, 19.0, 6.75)  $PAL_SOUL_STEEL "sc_hd" -seed 135))
    # Rear counter-spike on scythe head (glowing soul-tip!)
    [void]$e.Add((Add-Cube $pk $bmp "head_back_spike" @(7.5, 17.5, 6.75) @(8.5, 18.5, 9.25) $PAL_SOUL_FLAME "sc_bsp" -glow $true -light 12 -rot (Make-Rot "x" 22.5 @(8.0, 18.0, 6.75)) -inflate (-0.008)))

    # Sweeping Spectral Cyan Scythe Blade (smooth continuous crescent curving forward -Z and downward!)
    # Note: axis "x", -angle tilts front (-Z) DOWN (-Y)! Wait: +angle tilts +Z DOWN, so -angle tilts -Z DOWN!
    # Let's verify: (0, y, z) -> ry = y*c - z*s, rz = y*s + z*c. For z < 0 (front), ry = -z*s.
    # If angle > 0 (s > 0), z < 0 moves UP (+Y)! If angle < 0 (s < 0), z < 0 moves DOWN (-Y)!
    [void]$e.Add((Add-Cube $pk $bmp "blade_spine_1" @(7.5, 17.0, 0.5)  @(8.5, 18.5, 4.5)  $PAL_SOUL_STEEL "sc_sp1" -seed 136))
    [void]$e.Add((Add-Cube $pk $bmp "blade_glow_1"  @(7.75, 15.5, 0.5) @(8.25, 17.5, 4.5) $PAL_SOUL_FLAME "sc_bl1" -glow $true -light 14 -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "blade_glow_2"  @(7.75, 15.25, -3.0) @(8.25, 17.75, 1.0) $PAL_SOUL_FLAME "sc_bl2" -glow $true -light 14 -rot (Make-Rot "x" -22.5 @(8.0, 17.0, 0.75)) -inflate (-0.01)))
    [void]$e.Add((Add-Cube $pk $bmp "blade_glow_3"  @(7.75, 14.0, -6.0)  @(8.25, 16.0, -2.0) $PAL_SOUL_FLAME "sc_bl3" -glow $true -light 15 -rot (Make-Rot "x" -45 @(8.0, 15.5, -2.5)) -inflate (-0.012)))
    [void]$e.Add((Add-Cube $pk $bmp "blade_tip"     @(7.75, 9.0, -5.5)   @(8.25, 13.5, -4.0) $PAL_SOUL_FLAME "sc_tip" -glow $true -light 15 -rot (Make-Rot "x" 22.5 @(8.0, 13.0, -4.75)) -inflate (-0.014)))

    # Hanging Iron Chain & Soul Censer Lantern beneath the blade collar!
    [void]$e.Add((Add-Cube $pk $bmp "censer_hook"  @(7.75, 14.5, 3.0) @(8.25, 15.5, 4.5) $PAL_SOUL_STEEL "sc_ch" -seed 137))
    [void]$e.Add((Add-Cube $pk $bmp "censer_chain" @(7.75, 11.0, 2.75) @(8.25, 14.5, 3.25) $PAL_SOUL_STEEL "sc_ch" -seed 138))
    [void]$e.Add((Add-Cube $pk $bmp "censer_cap"   @(7.0, 10.5, 2.0) @(9.0, 11.0, 4.0) $PAL_SOUL_STEEL "sc_cc" -seed 139))
    [void]$e.Add((Add-Cube $pk $bmp "censer_core"  @(7.25, 8.5, 2.25) @(8.75, 10.5, 3.75) $PAL_SOUL_FLAME "sc_lan" -glow $true -light 15))
    [void]$e.Add((Add-Cube $pk $bmp "censer_base"  @(7.0, 8.0, 2.0) @(9.0, 8.5, 4.0) $PAL_SOUL_STEEL "sc_cb" -seed 140))

    $bmp.Save((Join-Path $texDir "grave_harvester_scythe.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "grave_harvester_scythe" "grave_harvester_scythe" $e $DISP_SCYTHE
}

# ==============================================================================
# 7. POGO-LANCE (Pneumatic Blast-Hammer Base + Copper Spring + Hazard Collar + Ram)
# ==============================================================================
function Build-PogoLance {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $e = New-Object System.Collections.ArrayList

    # Custom black-and-yellow industrial hazard stripe collar (6x4 px -> 3.0x2.0 voxels)
    $hazardFace = New-CustomFace $pk $bmp 6 4 "hazard_6x4" { param($b,$x,$y,$w,$h)
        $yl = @($PAL_HAZARD_YEL | ForEach-Object { HexColor $_ })
        $dk = @($PAL_IRON_DARK  | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $stripe = ((($i + $j) % 4) -lt 2)
            $c = if ($stripe) { if ($j -eq 0) { $yl[4] } elseif ($j -eq 3) { $yl[1] } else { $yl[3] } }
                 else { if ($j -eq 0) { $dk[2] } else { $dk[0] } }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }
    # Custom ribbed pneumatic copper spring cylinder (4x8 px -> 2.0x4.0 voxels)
    $springFace = New-CustomFace $pk $bmp 4 8 "spring_coil_4x8" { param($b,$x,$y,$w,$h)
        $cp = @($PAL_COPPER    | ForEach-Object { HexColor $_ })
        $dk = @($PAL_IRON_DARK | ForEach-Object { HexColor $_ })
        for ($j=0;$j -lt $h;$j++) { for ($i=0;$i -lt $w;$i++) {
            $coil = (($j % 2) -eq 0)
            $c = if ($coil) { if ($i -eq 1) { $cp[4] } elseif ($i -eq 2) { $cp[3] } else { $cp[1] } } else { $dk[0] }
            Set-Px $b ($x+$i) ($y+$j) $c
        }}
    }

    # Heavy pneumatic blast-hammer impact base (y = 0.0..4.0)
    [void]$e.Add((Add-Cube $pk $bmp "base_pad"    @(6.0, 0.0, 6.0)   @(10.0, 1.5, 10.0) $PAL_IRON_DARK  "pg_pad" -seed 150))
    [void]$e.Add((Add-Cube $pk $bmp "base_block"  @(6.25, 1.5, 6.25) @(9.75, 4.0, 9.75) $PAL_IRON_FRAME "pg_blk" -seed 151))
    [void]$e.Add((Add-Cube $pk $bmp "base_oct"    @(6.5, 1.5, 6.5)   @(9.5, 4.0, 9.5)   $PAL_STEEL_BRIGHT "pg_oct" -seed 152 -rot (Make-Rot "y" 45 @(8.0, 2.75, 8.0)) -inflate (-0.012) -skipFaces @("up","down")))

    # Exposed copper recoil spring & central piston rod (y = 4.0..8.0)
    [void]$e.Add((Add-Cube $pk $bmp "spring_core" @(7.0, 4.0, 7.0) @(9.0, 8.0, 9.0) $PAL_COPPER "pg_spr" -seed 153 -customFaces @{ north=$springFace; south=$springFace; east=$springFace; west=$springFace }))

    # Twin industrial side grab-handles framing the recoil spring
    [void]$e.Add((Add-Cube $pk $bmp "handle_l_bar" @(5.0, 4.0, 7.5) @(5.5, 8.5, 8.5) $PAL_IRON_FRAME "pg_hl" -seed 154))
    [void]$e.Add((Add-Cube $pk $bmp "handle_l_bot" @(5.5, 3.5, 7.5) @(6.5, 4.0, 8.5) $PAL_IRON_DARK  "pg_hl" -seed 155))
    [void]$e.Add((Add-Cube $pk $bmp "handle_l_top" @(5.5, 8.0, 7.5) @(6.5, 8.5, 8.5) $PAL_IRON_DARK "pg_hl" -seed 156))
    [void]$e.Add((Add-Cube $pk $bmp "handle_r_bar" @(10.5, 4.0, 7.5) @(11.0, 8.5, 8.5) $PAL_IRON_FRAME "pg_hr" -seed 157))
    [void]$e.Add((Add-Cube $pk $bmp "handle_r_bot" @(9.5, 3.5, 7.5) @(10.5, 4.0, 8.5) $PAL_IRON_DARK  "pg_hr" -seed 158))
    [void]$e.Add((Add-Cube $pk $bmp "handle_r_top" @(9.5, 8.0, 7.5) @(10.5, 8.5, 8.5) $PAL_IRON_DARK "pg_hr" -seed 159))

    # Yellow-and-black hazard-stripe pneumatic blast collar (y = 8.0..10.0)
    [void]$e.Add((Add-Cube $pk $bmp "hazard_collar" @(6.5, 8.0, 6.5) @(9.5, 10.0, 9.5) $PAL_HAZARD_YEL "pg_haz" -seed 160 -customFaces @{ north=$hazardFace; south=$hazardFace; east=$hazardFace; west=$hazardFace }))

    # Pressurized upper piston housing + glowing amber pressure coil vents (y = 10.0..15.0)
    [void]$e.Add((Add-Cube $pk $bmp "piston_glow" @(7.25, 10.0, 7.25) @(8.75, 14.5, 8.75) $PAL_AMBER_GLOW "pg_glw" -glow $true -light 12))
    [void]$e.Add((Add-Cube $pk $bmp "piston_rib_1" @(6.75, 11.0, 6.75) @(9.25, 11.5, 9.25) $PAL_IRON_FRAME "pg_rb" -seed 161))
    [void]$e.Add((Add-Cube $pk $bmp "piston_rib_2" @(6.75, 12.5, 6.75) @(9.25, 13.0, 9.25) $PAL_IRON_FRAME "pg_rb" -seed 162))
    [void]$e.Add((Add-Cube $pk $bmp "piston_cap"   @(6.75, 14.0, 6.75) @(9.25, 15.0, 9.25)  $PAL_IRON_DARK  "pg_cp" -seed 163))

    # Tapered hardened steel blast-lance spike ram (y = 15.0..21.5)
    [void]$e.Add((Add-Cube $pk $bmp "lance_shaft" @(7.25, 15.0, 7.25) @(8.75, 18.5, 8.75) $PAL_STEEL_BRIGHT "pg_sh" -seed 164))
    [void]$e.Add((Add-Cube $pk $bmp "lance_cone"  @(7.0, 18.5, 7.0)   @(9.0, 20.0, 9.0)   $PAL_STEEL_BRIGHT "pg_cn" -seed 165 -rot (Make-Rot "y" 45 @(8.0, 19.25, 8.0)) -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "lance_tip"   @(7.5, 20.0, 7.5)   @(8.5, 21.5, 8.5)   $PAL_STEEL_BRIGHT "pg_tp" -seed 166))

    $bmp.Save((Join-Path $texDir "pogo_lance.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-WeaponModel "pogo_lance" "pogo_lance" $e $DISP_LANCE
}

# Run all 7 builders!
Build-CoinTossPistol
Build-SwitchGlaive
Build-DualModeHookShooter
Build-GravityWellFlail
Build-ThermalSawDisc
Build-GraveHarvesterScythe
Build-PogoLance

Write-Host "ALL 9 Trick & Transforming Weapon 3D Models built with 0 Audit-Model violations!" -ForegroundColor Cyan
