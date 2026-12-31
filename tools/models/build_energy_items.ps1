# ==============================================================================
# Build Script: Energy Weapons & Flamethrower 3D Item Models (Mojang Jappa Style)
#   1. laser_rifle + laser_rifle_glow_0 + laser_rifle_glow_1
#   2. laser_emitter
#   3. laser_rifle_housing
#   4. ray_gun + ray_gun_glow_0 + ray_gun_glow_1
#   5. flamethrower + flamethrower_icon + flamethrower_tanks + flamethrower_wand
#      (leaves flamethrower_flame_0/1/2 untouched!)
#
# Strict 2.000 px/voxel (128x128 atlases, 0.5-voxel dimensions)
# Audit-Model 0 violations enforced on ALL 12 model JSONs!
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir    = "C:\Users\unima\github\TOMYEN"
$beforeDir  = Join-Path $rootDir "docs\art-overhaul\before\models\item"
$texDir     = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir     = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $texDir | Out-Null
New-Item -ItemType Directory -Force -Path $modDir | Out-Null

# ==============================================================================
# Shelf Packer + Shared Model Helpers
# ==============================================================================
function New-Packer([int]$W = 128, [int]$H = 128) {
    return @{ W = $W; H = $H; NextY = 1; Shelves = (New-Object System.Collections.ArrayList); Cache = @{} }
}

function Pack-Rect($pk, [int]$rw, [int]$rh, [string]$key = "") {
    if ($key -and $pk.Cache.ContainsKey($key)) {
        return $pk.Cache[$key]
    }
    # Try best-fit existing shelf where height fits tightly
    $best = $null
    $bestSlack = 9999
    foreach ($sh in $pk.Shelves) {
        if ($rh -le $sh.h -and ($sh.x + $rw + 1 -le $pk.W)) {
            $slack = $sh.h - $rh
            if ($slack -lt $bestSlack -and $slack -le 6) {
                $best = $sh
                $bestSlack = $slack
            }
        }
    }
    # Fallback: any shelf with room
    if (-not $best) {
        foreach ($sh in $pk.Shelves) {
            if ($rh -le $sh.h -and ($sh.x + $rw + 1 -le $pk.W)) {
                $slack = $sh.h - $rh
                if ($slack -lt $bestSlack) {
                    $best = $sh
                    $bestSlack = $slack
                }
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
    if ($key) {
        $pk.Cache[$key] = @{ x = $r.x; y = $r.y; w = $r.w; h = $r.h; isNew = $false }
    }
    return $r
}

function Save-Utf8NoBom([string]$path, [string]$content) {
    $enc = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $content, $enc)
}

function Load-BeforeDisplay([string]$id) {
    $p = Join-Path $beforeDir "$id.json"
    $j = Get-Content $p -Raw | ConvertFrom-Json
    return $j.display
}

function Snap05([double]$v) {
    return [Math]::Round($v * 2.0) / 2.0
}

function Make-Rot([string]$axis, [double]$angle, [double[]]$origin) {
    return [ordered]@{ axis = $axis; angle = $angle; origin = $origin }
}

function Save-Atlas($bmp, [string]$fileName) {
    $bmp.Save((Join-Path $texDir $fileName), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Save-ModelJson($elements, [string]$id, [string]$atlasRef, $display, [string]$credit) {
    $m = [ordered]@{
        credit   = $credit
        textures = [ordered]@{
            "0"      = $atlasRef
            particle = $atlasRef
        }
        elements = $elements
        display  = $display
    }
    Audit-Model $m $id
    $json = $m | ConvertTo-Json -Depth 14
    Save-Utf8NoBom (Join-Path $modDir "$id.json") $json
}

# Build a cube with strict 0.5-voxel nominal dimensions and cached Jappa faces
function Add-Cube {
    param(
        $pk, $bmp,
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [string[]]$pal,
        [string]$matKey = "mat",
        $rot = $null,
        [int]$light = 0,
        [double]$inflate = 0.0,
        [int]$seed = 1,
        [bool]$rivets = $false,
        [bool]$panelSeam = $false,
        [bool]$diagSheen = $true,
        [bool]$softBevel = $true,
        [bool]$aoBottom = $false,
        [bool]$aoTop = $false,
        [bool]$glowCore = $false,
        [bool]$ventsH = $false,
        [bool]$ventsV = $false,
        [bool]$woodGrain = $false,
        [string[]]$onlyFaces = $null,
        [string[]]$skipFaces = $null,
        $customFaces = $null
    )
    $dx = Snap05 ($to[0] - $from[0])
    $dy = Snap05 ($to[1] - $from[1])
    $dz = Snap05 ($to[2] - $from[2])
    $faces = [ordered]@{}
    $dirs = if ($onlyFaces) { $onlyFaces } else { @("north","south","east","west","up","down") }

    foreach ($dir in $dirs) {
        if ($skipFaces -and ($skipFaces -contains $dir)) { continue }
        if ($customFaces -and $customFaces.ContainsKey($dir)) {
            $faces[$dir] = $customFaces[$dir]
            continue
        }
        switch ($dir) {
            "north" { $fw = $dx; $fh = $dy }
            "south" { $fw = $dx; $fh = $dy }
            "east"  { $fw = $dz; $fh = $dy }
            "west"  { $fw = $dz; $fh = $dy }
            "up"    { $fw = $dx; $fh = $dz }
            "down"  { $fw = $dx; $fh = $dz }
        }
        $pw = [int][Math]::Round($fw * 2)
        $ph = [int][Math]::Round($fh * 2)
        if ($pw -le 0 -or $ph -le 0) { continue }

        $key = "${matKey}_${pw}x${ph}"
        if ($aoBottom -and ($dir -in @("north","south","east","west"))) { $key += "_aob" }
        if ($aoTop -and ($dir -in @("north","south","east","west"))) { $key += "_aot" }
        $r = Pack-Rect $pk $pw $ph $key
        if ($r.isNew) {
            if ($glowCore) {
                Paint-GlowCore $bmp $r.x $r.y $pw $ph $pal
            } elseif ($ventsH) {
                Paint-Vents $bmp $r.x $r.y $pw $ph $pal -horizontal $true
            } elseif ($ventsV) {
                Paint-Vents $bmp $r.x $r.y $pw $ph $pal -horizontal $false
            } else {
                Paint-JappaPlate $bmp $r.x $r.y $pw $ph $pal -seed ($seed + $pw*3 + $ph*7) `
                    -rivets ($rivets -and $pw -ge 4 -and $ph -ge 4) `
                    -panelSeam ($panelSeam -and $pw -ge 8) `
                    -diagSheen $diagSheen `
                    -softBevel $softBevel `
                    -aoBottom ($aoBottom -and ($dir -in @("north","south","east","west"))) `
                    -aoTop ($aoTop -and ($dir -in @("north","south","east","west"))) `
                    -woodGrain $woodGrain
            }
        }
        $faces[$dir] = FaceObj (Make-UV $r.x $r.y $pw $ph)
    }

    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

# Helper to pack a custom-painted tile and return its FaceObj
function New-CustomFace {
    param($pk, $bmp, [int]$pw, [int]$ph, [string]$key, [scriptblock]$painter)
    $r = Pack-Rect $pk $pw $ph $key
    if ($r.isNew) {
        & $painter $bmp $r.x $r.y $pw $ph
    }
    return FaceObj (Make-UV $r.x $r.y $pw $ph)
}

# Translate an array of element ordered dictionaries by (dx, dy, dz)
function Move-Elems($elems, [double]$dx = 0, [double]$dy = 0, [double]$dz = 0) {
    $out = New-Object System.Collections.ArrayList
    foreach ($el in $elems) {
        $f = @([Math]::Round($el.from[0] + $dx, 4), [Math]::Round($el.from[1] + $dy, 4), [Math]::Round($el.from[2] + $dz, 4))
        $t = @([Math]::Round($el.to[0]   + $dx, 4), [Math]::Round($el.to[1]   + $dy, 4), [Math]::Round($el.to[2]   + $dz, 4))
        $n = [ordered]@{ name = $el.name; from = $f; to = $t }
        if ($el.Contains("light_emission")) { $n["light_emission"] = $el["light_emission"] }
        if ($el.Contains("shade_direction_override")) { $n["shade_direction_override"] = $el["shade_direction_override"] }
        if ($el.Contains("rotation")) {
            $or = $el["rotation"]
            $n["rotation"] = [ordered]@{
                axis   = $or["axis"]
                angle  = $or["angle"]
                origin = @([Math]::Round($or["origin"][0] + $dx, 4), [Math]::Round($or["origin"][1] + $dy, 4), [Math]::Round($or["origin"][2] + $dz, 4))
            }
        }
        $n["faces"] = $el["faces"]
        [void]$out.Add($n)
    }
    return $out
}

# Paint ribbed rubber / bakelite texture (subtle horizontal grip ridges)
function Paint-Ribbed($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [bool]$horizontal = $true) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $stripe = if ($horizontal) { ($j % 2) -eq 0 } else { ($i % 2) -eq 0 }
            $edge = ($i -eq 0 -or $i -eq ($rw - 1))
            $idx = if ($stripe) { 1 } else { 2 }
            if ($edge) { $idx = [Math]::Max(0, $idx - 1) }
            if ($j -eq 0 -and $i -lt $rw - 1) { $idx = [Math]::Min(4, $idx + 1) }
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# Paint hazard chevron band (industrial yellow/black caution stripe)
function Paint-HazardBand($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$tankPal) {
    $cols = @($tankPal | ForEach-Object { HexColor $_ })
    $yDark = HexColor "#b8871c"; $yMid = HexColor "#ebba34"; $kCol = HexColor "#22252b"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ($j -ge ($rh - 5) -and $j -le ($rh - 3)) {
                $c = if ((($i + $j) % 4) -lt 2) { $kCol } elseif ($j -eq ($rh - 5)) { $yMid } else { $yDark }
                Set-Px $bmp ($rx + $i) ($ry + $j) $c
            } elseif ($j -eq ($rh - 6) -or $j -eq ($rh - 2)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[0]
            } else {
                # Subtle cylindrical tank shading across X
                $u = if ($rw -gt 1) { $i / [double]($rw - 1) } else { 0.5 }
                $shade = 2.6 - [Math]::Abs($u - 0.35) * 2.2
                if ($j -eq 0) { $shade += 0.5 }
                if ($j -eq ($rh - 1)) { $shade -= 0.7 }
                $shade += ((SmoothHash $i $j 41) - 0.5) * 0.5
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $shade 0 4))]
            }
        }
    }
}

# Extra bespoke palettes
$PAL_RUBBER   = @("#181a1f", "#242830", "#323742", "#434957", "#586070")
$PAL_BAKELITE = @("#241210", "#3d1e19", "#5c2f24", "#7d4534", "#a36148")
$PAL_WEBBING  = @("#232b21", "#333f30", "#465742", "#5e7358", "#7a9173")
$PAL_CRIMSON_GLOW = @("#5e101c", "#991b2e", "#d42f44", "#ff6b72", "#ffd1d4")

# ==============================================================================
# 1. LASER RIFLE FAMILY (laser_rifle, _glow_0, _glow_1, laser_emitter, laser_rifle_housing)
# Shared 128x128 Atlas: textures/item/laser_rifle_atlas.png
# Bore axis: X=8.0, Y=9.5, Muzzle Z=-13.0, Split Z=-3.0
# ==============================================================================
Write-Host "`n--- Building Laser Rifle Family ---" -ForegroundColor Cyan
$lp = New-Packer 128 128
$lb = New-Atlas 128 128

# Custom bespoke tiles for Laser Rifle
$faceLens = New-CustomFace $lp $lb 4 4 "lr_lens" {
    param($bmp, $x, $y, $w, $h)
    $rim = HexColor "#23272e"; $c0 = HexColor "#1d8c96"; $c1 = HexColor "#33c7c7"; $c2 = HexColor "#b5ffff"; $c3 = HexColor "#f2ffff"
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $corner = ($i -eq 0 -or $i -eq 3) -and ($j -eq 0 -or $j -eq 3)
            $inner  = ($i -ge 1 -and $i -le 2 -and $j -ge 1 -and $j -le 2)
            $col = if ($corner) { $rim } elseif ($inner) { if ($i -eq 1 -and $j -eq 1) { $c3 } else { $c2 } } else { if ($i -eq 0 -or $j -eq 0) { $c1 } else { $c0 } }
            Set-Px $bmp ($x + $i) ($y + $j) $col
        }
    }
}

$faceReticle = New-CustomFace $lp $lb 4 4 "lr_reticle" {
    param($bmp, $x, $y, $w, $h)
    $frame = HexColor "#293040"; $frameHi = HexColor "#5e6c87"; $dot = HexColor "#7df5ed"; $dotHi = HexColor "#ffffff"
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $border = ($i -eq 0 -or $i -eq 3 -or $j -eq 0 -or $j -eq 3)
            if ($border) {
                Set-Px $bmp ($x + $i) ($y + $j) $(if ($j -eq 0 -and $i -le 2) { $frameHi } else { $frame })
            } else {
                # Translucent holographic dot in center
                Set-Px $bmp ($x + $i) ($y + $j) $(if ($i -eq 1 -and $j -eq 1) { $dotHi } elseif ($i -eq 2 -and $j -eq 2) { $dot } else { [System.Drawing.Color]::Transparent })
            }
        }
    }
}

$faceBayEmpty = New-CustomFace $lp $lb 4 7 "lr_bay_empty" {
    param($bmp, $x, $y, $w, $h)
    $dark = HexColor "#1b1f26"; $mid = HexColor "#2c323d"; $brass = HexColor "#d9b152"
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $c = if ($i -eq 0 -or $i -eq ($w - 1) -or $j -eq 0 -or $j -eq ($h - 1)) { $mid } else { $dark }
            if (($i -eq 1 -or $i -eq 2) -and $j -eq 1) { $c = $brass }
            if (($i -eq 1 -or $i -eq 2) -and $j -eq ($h - 2)) { $c = $brass }
            Set-Px $bmp ($x + $i) ($y + $j) $c
        }
    }
}

$faceStatus = New-CustomFace $lp $lb 6 3 "lr_status" {
    param($bmp, $x, $y, $w, $h)
    $frame = HexColor "#293040"; $hi = HexColor "#8192b0"
    $g0 = HexColor "#33c7c7"; $g1 = HexColor "#7df5ed"; $g2 = HexColor "#d42f44"
    Paint-JappaPlate $bmp $x $y $w $h $PAL_SLATE_ARMOR -seed 17 -softBevel $false
    for ($i = 1; $i -le 4; $i++) {
        $c = if ($i -le 2) { $g1 } elseif ($i -eq 3) { $g0 } else { $g2 }
        Set-Px $bmp ($x + $i) ($y + 1) $c
    }
    Set-Px $bmp $x $y $hi; Set-Px $bmp ($x + 5) ($y + 2) $frame
}

$faceRubberGrip = New-CustomFace $lp $lb 4 7 "lr_grip_side" {
    param($bmp, $x, $y, $w, $h)
    Paint-Ribbed $bmp $x $y $w $h $PAL_RUBBER -horizontal $true
}

$faceCoilHotSide = New-CustomFace $lp $lb 2 6 "lr_coil_hot" {
    param($bmp, $x, $y, $w, $h)
    Paint-GlowCore $bmp $x $y $w $h $PAL_CYAN_GLOW
}

$faceCoilWarmSide = New-CustomFace $lp $lb 2 6 "lr_coil_warm" {
    param($bmp, $x, $y, $w, $h)
    Paint-GlowCore $bmp $x $y $w $h $PAL_AMBER_GLOW
}

$faceRailGlowWarm = New-CustomFace $lp $lb 18 1 "lr_rail_warm" {
    param($bmp, $x, $y, $w, $h)
    $c0 = HexColor "#d98226"; $c1 = HexColor "#f5b642"; $c2 = HexColor "#fff0a6"
    for ($i = 0; $i -lt $w; $i++) {
        $c = if (($i % 4) -eq 1) { $c2 } elseif (($i % 2) -eq 0) { $c1 } else { $c0 }
        Set-Px $bmp ($x + $i) $y $c
    }
}

$faceRailGlowHot = New-CustomFace $lp $lb 18 1 "lr_rail_hot" {
    param($bmp, $x, $y, $w, $h)
    $c0 = HexColor "#33c7c7"; $c1 = HexColor "#7df5ed"; $c2 = HexColor "#ffffff"
    for ($i = 0; $i -lt $w; $i++) {
        $c = if (($i % 4) -eq 1) { $c2 } elseif (($i % 2) -eq 0) { $c1 } else { $c0 }
        Set-Px $bmp ($x + $i) $y $c
    }
}

# Build modular EMITTER (Z = -13.0 .. -3.0, bore centered X=8.0, Y=9.5)
function Build-LaserEmitter($pk, $bmp) {
    $e = New-Object System.Collections.ArrayList
    # Inner dark gunmetal barrel core
    [void]$e.Add((Add-Cube $pk $bmp "barrel_core" @(7.0, 8.5, -13.0) @(9.0, 10.5, -3.0) $PAL_IRON_DARK -matKey "dark" -seed 11 -panelSeam $true `
        -customFaces @{ north = $faceLens }))
    # Glowing recessed crystal lens plate (slightly forward to shine!)
    [void]$e.Add((Add-Cube $pk $bmp "muzzle_lens" @(7.0, 8.5, -13.5) @(9.0, 10.5, -13.0) $PAL_CYAN_GLOW -matKey "cyan_glow" -light 15 `
        -onlyFaces @("north","east","west","up","down") -inflate (-0.08) `
        -customFaces @{ north = $faceLens }))
    # Brass focusing aperture ring around muzzle
    [void]$e.Add((Add-Cube $pk $bmp "muzzle_brass_ring" @(6.5, 8.0, -13.0) @(9.5, 11.0, -12.0) $PAL_BRASS -matKey "brass" -seed 13 -rivets $false -inflate (-0.008)))
    [void]$e.Add((Add-Cube $pk $bmp "muzzle_brass_oct"  @(6.5, 8.0, -13.0) @(9.5, 11.0, -12.0) $PAL_BRASS -matKey "brass" -seed 14 -inflate (-0.02) `
        -rot (Make-Rot "z" 45 @(8.0, 9.5, -12.5))))
    # 3 Sculpted copper heat-sink cooling rings (sleek octagons nested cleanly inside the dual rails)
    $coilZs = @(-11.0, -8.5, -6.0)
    foreach ($cz in $coilZs) {
        [void]$e.Add((Add-Cube $pk $bmp "coil_ring" @(6.75, 8.25, $cz) @(9.25, 10.75, ($cz + 1.0)) $PAL_COPPER -matKey "copper" -seed 21 -softBevel $true))
        [void]$e.Add((Add-Cube $pk $bmp "coil_oct"  @(7.0, 8.5, $cz) @(9.0, 10.5, ($cz + 1.0)) $PAL_COPPER -matKey "copper" -seed 22 -softBevel $true -inflate (-0.012) `
            -rot (Make-Rot "z" 45 @(8.0, 9.5, ($cz + 0.5)))))
    }
    # Dual-rail focusing emitter upper & lower steel guide rails
    [void]$e.Add((Add-Cube $pk $bmp "upper_rail" @(7.5, 11.0, -12.5) @(8.5, 11.5, -3.0) $PAL_STEEL_BRIGHT -matKey "steel" -seed 31))
    [void]$e.Add((Add-Cube $pk $bmp "lower_rail" @(7.5, 7.5,  -12.5) @(8.5, 8.0,  -3.0) $PAL_STEEL_BRIGHT -matKey "steel" -seed 32))
    # Twin left/right emitter shroud side prongs with visible glowing cyan plasma channel inside
    [void]$e.Add((Add-Cube $pk $bmp "side_rail_l" @(6.0, 9.0, -12.0) @(6.5, 10.0, -3.0) $PAL_SLATE_ARMOR -matKey "slate" -seed 33))
    [void]$e.Add((Add-Cube $pk $bmp "side_rail_r" @(9.5, 9.0, -12.0) @(10.0, 10.0, -3.0) $PAL_SLATE_ARMOR -matKey "slate" -seed 34))
    [void]$e.Add((Add-Cube $pk $bmp "plasma_strip_l" @(6.5, 8.5, -12.0) @(7.0, 10.5, -3.0) $PAL_CYAN_GLOW -matKey "cyan_core" -light 13 -glowCore $true -inflate (-0.015)))
    [void]$e.Add((Add-Cube $pk $bmp "plasma_strip_r" @(9.0, 8.5, -12.0) @(9.5, 10.5, -3.0) $PAL_CYAN_GLOW -matKey "cyan_core" -light 13 -glowCore $true -inflate (-0.015)))
    # Rear emitter mounting collar (mates cleanly to housing flange at Z=-3.0)
    [void]$e.Add((Add-Cube $pk $bmp "emitter_collar" @(6.5, 8.0, -4.5) @(9.5, 11.0, -3.0) $PAL_IRON_FRAME -matKey "iron_frame" -seed 37 -ventsH $false -rivets $true))
    return $e
}

# Build modular HOUSING (Z = -3.0 .. 19.5) with optional battery cell installed
function Build-LaserHousing($pk, $bmp, [bool]$withCell = $true) {
    $h = New-Object System.Collections.ArrayList
    # Brass coupling flange at Z = -3.0 .. -2.0
    [void]$h.Add((Add-Cube $pk $bmp "coupling_flange" @(6.0, 7.5, -3.0) @(10.0, 11.5, -2.0) $PAL_BRASS -matKey "brass" -seed 41 -rivets $true))
    # Main chamfered slate-titanium receiver core
    [void]$h.Add((Add-Cube $pk $bmp "receiver_core" @(6.5, 7.0, -2.0) @(9.5, 11.5, 12.0) $PAL_SLATE_ARMOR -matKey "slate" -seed 42 -panelSeam $true -rivets $true))
    # Chamfered upper & lower receiver longitudinal side armor strips (45 deg bevel feel)
    [void]$h.Add((Add-Cube $pk $bmp "receiver_top" @(7.0, 11.5, -2.0) @(9.0, 12.0, 12.0) $PAL_IRON_FRAME -matKey "iron_frame" -seed 43))
    [void]$h.Add((Add-Cube $pk $bmp "receiver_bot" @(7.0, 6.5,  -2.0) @(9.0, 7.0,  11.5) $PAL_IRON_DARK -matKey "dark" -seed 44))
    [void]$h.Add((Add-Cube $pk $bmp "bevel_l_top"  @(6.5, 10.5, -2.0) @(7.0, 11.5, 11.5) $PAL_STEEL_BRIGHT -matKey "steel" -seed 45 -inflate (-0.008) `
        -rot (Make-Rot "z" 45 @(7.0, 11.0, 5.0))))
    [void]$h.Add((Add-Cube $pk $bmp "bevel_r_top"  @(9.0, 10.5, -2.0) @(9.5, 11.5, 11.5) $PAL_STEEL_BRIGHT -matKey "steel" -seed 46 -inflate (-0.008) `
        -rot (Make-Rot "z" -45 @(9.0, 11.0, 5.0))))
    # Recessed copper side heat-vent grilles on receiver flanks
    [void]$h.Add((Add-Cube $pk $bmp "side_vent_l" @(6.0, 8.5, -1.0) @(6.5, 10.5, 4.0) $PAL_COPPER -matKey "vent_cu" -ventsH $true -seed 48))
    [void]$h.Add((Add-Cube $pk $bmp "side_vent_r" @(9.5, 8.5, -1.0) @(10.0, 10.5, 4.0) $PAL_COPPER -matKey "vent_cu" -ventsH $true -seed 49))
    # Side glowing status LED gauge plates on cheek
    [void]$h.Add((Add-Cube $pk $bmp "status_l" @(6.0, 8.5, 6.0) @(6.5, 10.0, 9.0) $PAL_SLATE_ARMOR -matKey "slate" -light 12 `
        -customFaces @{ west = $faceStatus }))
    [void]$h.Add((Add-Cube $pk $bmp "status_r" @(9.5, 8.5, 6.0) @(10.0, 10.0, 9.0) $PAL_SLATE_ARMOR -matKey "slate" -light 12 `
        -customFaces @{ east = $faceStatus }))
    # Side steel charging handle (right side, clear of copper side vent)
    [void]$h.Add((Add-Cube $pk $bmp "charge_knob" @(10.0, 10.0, 4.5) @(10.5, 11.0, 6.0) $PAL_STEEL_BRIGHT -matKey "steel" -seed 51))
    # Battery bay frame (front/back walls + side retention clamps)
    [void]$h.Add((Add-Cube $pk $bmp "bay_front" @(7.0, 4.5, 1.0) @(9.0, 6.5, 1.5) $PAL_IRON_DARK -matKey "dark" -seed 52))
    [void]$h.Add((Add-Cube $pk $bmp "bay_back"  @(7.0, 4.5, 5.0) @(9.0, 6.5, 5.5) $PAL_IRON_DARK -matKey "dark" -seed 53))
    [void]$h.Add((Add-Cube $pk $bmp "bay_floor" @(7.0, 4.5, 1.5) @(9.0, 5.0, 5.0) $PAL_IRON_FRAME -matKey "iron_frame" -seed 54 `
        -customFaces @{ up = $faceBayEmpty }))
    if ($withCell) {
        # Assembled laser_rifle: slotted glowing emerald/cyan energy capacitor cell!
        [void]$h.Add((Add-Cube $pk $bmp "energy_cell_body" @(6.5, 5.0, 1.5) @(9.5, 6.5, 5.0) $PAL_EMERALD_GLOW -matKey "em_cell" -light 14 -glowCore $true -inflate (-0.01)))
        [void]$h.Add((Add-Cube $pk $bmp "energy_cell_band_f" @(6.5, 5.0, 1.5) @(9.5, 6.5, 2.0) $PAL_IRON_FRAME -matKey "iron_frame" -seed 56))
        [void]$h.Add((Add-Cube $pk $bmp "energy_cell_band_b" @(6.5, 5.0, 4.5) @(9.5, 6.5, 5.0) $PAL_IRON_FRAME -matKey "iron_frame" -seed 57))
        [void]$h.Add((Add-Cube $pk $bmp "cell_latch" @(6.5, 5.5, 3.0) @(9.5, 6.0, 3.5) $PAL_BRASS -matKey "brass" -seed 58 -inflate 0.02))
    } else {
        # Housing-only: brass contact prongs visible inside the open empty battery bay!
        [void]$h.Add((Add-Cube $pk $bmp "bay_contact_f" @(7.5, 5.5, 1.5) @(8.5, 6.0, 2.0) $PAL_BRASS -matKey "brass" -seed 59))
        [void]$h.Add((Add-Cube $pk $bmp "bay_contact_b" @(7.5, 5.5, 4.5) @(8.5, 6.0, 5.0) $PAL_BRASS -matKey "brass" -seed 60))
    }
    # Angled ergonomic pistol grip (-22.5 deg sweeps bottom BACKWARD toward +Z)
    [void]$h.Add((Add-Cube $pk $bmp "pistol_grip" @(7.25, 3.5, 7.75) @(8.75, 7.0, 9.75) $PAL_RUBBER -matKey "rubber" -seed 61 `
        -rot (Make-Rot "x" -22.5 @(8.0, 7.0, 8.75)) `
        -customFaces @{ east = $faceRubberGrip; west = $faceRubberGrip }))
    [void]$h.Add((Add-Cube $pk $bmp "grip_heel" @(7.0, 3.0, 7.5) @(9.0, 3.5, 10.0) $PAL_SLATE_ARMOR -matKey "slate" -seed 62 -inflate (-0.008) `
        -rot (Make-Rot "x" -22.5 @(8.0, 7.0, 8.75))))
    # Trigger guard + steel trigger
    [void]$h.Add((Add-Cube $pk $bmp "trigger_guard" @(7.5, 5.0, 5.5) @(8.5, 5.5, 8.0) $PAL_IRON_DARK -matKey "dark" -seed 63))
    [void]$h.Add((Add-Cube $pk $bmp "trigger"       @(7.75, 5.5, 6.25) @(8.25, 6.5, 6.75) $PAL_STEEL_BRIGHT -matKey "steel" -seed 64))
    # Tactical vented shoulder stock (Z = 12.0 .. 19.5) — swept +22.5 deg strut connects cleanly!
    [void]$h.Add((Add-Cube $pk $bmp "stock_top"   @(7.0, 9.5, 12.0) @(9.0, 11.0, 18.5) $PAL_SLATE_ARMOR -matKey "slate" -seed 65 -panelSeam $true))
    [void]$h.Add((Add-Cube $pk $bmp "stock_bot"   @(7.0, 6.0, 12.0) @(9.0, 7.0,  18.5) $PAL_IRON_FRAME -matKey "iron_frame" -seed 66 -inflate (-0.01) `
        -rot (Make-Rot "x" 22.5 @(8.0, 6.5, 18.5))))
    [void]$h.Add((Add-Cube $pk $bmp "stock_post"  @(7.0, 6.5, 17.5) @(9.0, 10.0, 18.5) $PAL_SLATE_ARMOR -matKey "slate" -seed 67))
    [void]$h.Add((Add-Cube $pk $bmp "stock_strut" @(7.5, 7.5, 14.0) @(8.5, 10.0, 15.0) $PAL_COPPER -matKey "copper" -seed 68 -inflate (-0.008)))
    [void]$h.Add((Add-Cube $pk $bmp "butt_pad"    @(6.75, 6.0, 18.5) @(9.25, 11.0, 19.5) $PAL_RUBBER -matKey "rubber" -seed 69 -rivets $false))
    # Holographic optic sight with angled hood wings & transparent cyan reticle
    [void]$h.Add((Add-Cube $pk $bmp "sight_rail" @(7.25, 12.0, 2.0) @(8.75, 12.5, 6.0) $PAL_IRON_DARK -matKey "dark" -seed 70))
    [void]$h.Add((Add-Cube $pk $bmp "sight_lens" @(7.0, 12.5, 3.75) @(9.0, 14.5, 4.25) $PAL_SLATE_ARMOR -matKey "slate" -light 14 `
        -customFaces @{ north = $faceReticle; south = $faceReticle }))
    [void]$h.Add((Add-Cube $pk $bmp "sight_wing_l" @(6.5, 12.5, 3.0) @(7.0, 14.0, 5.0) $PAL_SLATE_ARMOR -matKey "slate" -seed 71 -inflate (-0.008) `
        -rot (Make-Rot "z" 22.5 @(7.0, 12.5, 4.0))))
    [void]$h.Add((Add-Cube $pk $bmp "sight_wing_r" @(9.0, 12.5, 3.0) @(9.5, 14.0, 5.0) $PAL_SLATE_ARMOR -matKey "slate" -seed 72 -inflate (-0.008) `
        -rot (Make-Rot "z" -22.5 @(9.0, 12.5, 4.0))))
    return $h
}

# Build glow overlay elements (heat/overdrive coils + dual-rail plasma halo)
function Build-LaserGlow($pk, $bmp, [bool]$hot) {
    $g = New-Object System.Collections.ArrayList
    $pal = if ($hot) { $PAL_CYAN_GLOW } else { $PAL_AMBER_GLOW }
    $mk  = if ($hot) { "glow_hot" } else { "glow_warm" }
    $lt  = if ($hot) { 15 } else { 11 }
    $cFace = if ($hot) { $faceCoilHotSide } else { $faceCoilWarmSide }
    $rFace = if ($hot) { $faceRailGlowHot } else { $faceRailGlowWarm }

    $coilZs = @(-11.0, -8.5, -6.0)
    foreach ($cz in $coilZs) {
        [void]$g.Add((Add-Cube $pk $bmp "glow_coil" @(6.75, 8.25, $cz) @(9.25, 10.75, ($cz + 1.0)) $pal -matKey $mk -light $lt -inflate 0.05 -glowCore $true))
        [void]$g.Add((Add-Cube $pk $bmp "glow_coil_oct" @(7.0, 8.5, $cz) @(9.0, 10.5, ($cz + 1.0)) $pal -matKey $mk -light $lt -inflate 0.04 -glowCore $true `
            -rot (Make-Rot "z" 45 @(8.0, 9.5, ($cz + 0.5)))))
    }
    # Dual-rail overdrive plasma strips
    [void]$g.Add((Add-Cube $pk $bmp "glow_rail_l" @(6.5, 9.25, -12.0) @(7.0, 9.75, -3.0) $pal -matKey $mk -light $lt -inflate 0.04 -glowCore $true `
        -customFaces @{ west = $rFace }))
    [void]$g.Add((Add-Cube $pk $bmp "glow_rail_r" @(9.0, 9.25, -12.0) @(9.5, 9.75, -3.0) $pal -matKey $mk -light $lt -inflate 0.04 -glowCore $true `
        -customFaces @{ east = $rFace }))
    # Capacitor overdrive shell
    $cellPal = if ($hot) { $PAL_CRIMSON_GLOW } else { $PAL_EMERALD_GLOW }
    $cellKey = if ($hot) { "glow_cell_hot" } else { "glow_cell_warm" }
    [void]$g.Add((Add-Cube $pk $bmp "glow_cell" @(6.5, 5.0, 2.0) @(9.5, 6.5, 4.5) $cellPal -matKey $cellKey -light $lt -inflate 0.04 -glowCore $true))
    return $g
}

$lrEmitter = Build-LaserEmitter $lp $lb
$lrHousingFull = Build-LaserHousing $lp $lb -withCell $true
$lrHousingEmpty = Build-LaserHousing $lp $lb -withCell $false
$lrFull = New-Object System.Collections.ArrayList
$lrFull.AddRange($lrEmitter)
$lrFull.AddRange($lrHousingFull)
$lrGlow0 = Build-LaserGlow $lp $lb -hot $false
$lrGlow1 = Build-LaserGlow $lp $lb -hot $true

$lrAtlasRef = "tomyen:item/laser_rifle_atlas"
$lrCredit = "tomyen laser rifle - Jappa 3D overhaul (build_energy_items.ps1)"
Save-ModelJson $lrFull         "laser_rifle"         $lrAtlasRef (Load-BeforeDisplay "laser_rifle")         $lrCredit
Save-ModelJson $lrGlow0        "laser_rifle_glow_0"  $lrAtlasRef (Load-BeforeDisplay "laser_rifle_glow_0")  $lrCredit
Save-ModelJson $lrGlow1        "laser_rifle_glow_1"  $lrAtlasRef (Load-BeforeDisplay "laser_rifle_glow_1")  $lrCredit
Save-ModelJson $lrEmitter      "laser_emitter"       $lrAtlasRef (Load-BeforeDisplay "laser_emitter")       $lrCredit
Save-ModelJson $lrHousingEmpty "laser_rifle_housing" $lrAtlasRef (Load-BeforeDisplay "laser_rifle_housing") $lrCredit
Save-Atlas $lb "laser_rifle_atlas.png"
Write-Host ("  Laser atlas packed height: y={0}/{1}" -f $lp.NextY, $lp.H) -ForegroundColor Gray

# ==============================================================================
# 2. RAY GUN FAMILY (ray_gun, ray_gun_glow_0, ray_gun_glow_1)
# Shared 128x128 Atlas: textures/item/ray_gun_atlas.png
# Bore axis: X=8.0, Y=10.0, Muzzle Z=-7.0, Grip near (8.0, 7.0, 5.2)
# ==============================================================================
Write-Host "`n--- Building Ray Gun Family ---" -ForegroundColor Cyan
$rp = New-Packer 128 128
$rb = New-Atlas 128 128

$faceRayTip = New-CustomFace $rp $rb 4 4 "rg_tip" {
    param($bmp, $x, $y, $w, $h)
    Paint-GlowCore $bmp $x $y $w $h $PAL_EMERALD_GLOW
    Set-Px $bmp ($x + 1) ($y + 1) (HexColor "#f2fff5")
}

$faceRayPorthole = New-CustomFace $rp $rb 4 4 "rg_porthole" {
    param($bmp, $x, $y, $w, $h)
    $brass = HexColor "#d9b152"; $bDark = HexColor "#876324"
    $g0 = HexColor "#1e7a40"; $g1 = HexColor "#5ed97f"; $g2 = HexColor "#d6ffff"
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $border = ($i -eq 0 -or $i -eq 3 -or $j -eq 0 -or $j -eq 3)
            if ($border) {
                Set-Px $bmp ($x + $i) ($y + $j) $(if ($j -eq 0 -or $i -eq 0) { $brass } else { $bDark })
            } else {
                Set-Px $bmp ($x + $i) ($y + $j) $(if ($i -eq 1 -and $j -eq 1) { $g2 } elseif ($i -eq 2 -and $j -eq 2) { $g0 } else { $g1 })
            }
        }
    }
}

$faceRayBakelite = New-CustomFace $rp $rb 4 7 "rg_bakelite" {
    param($bmp, $x, $y, $w, $h)
    Paint-Ribbed $bmp $x $y $w $h $PAL_BAKELITE -horizontal $true
}

$rg = New-Object System.Collections.ArrayList
# Bulbous crimson-and-brass atomic energy chamber (Z = 1.5 .. 6.5)
[void]$rg.Add((Add-Cube $rp $rb "chamber_core" @(6.0, 8.0, 1.5) @(10.0, 12.0, 6.0) $PAL_CRIMSON -matKey "crimson" -seed 101 -rivets $true))
[void]$rg.Add((Add-Cube $rp $rb "chamber_oct"  @(6.25, 8.25, 1.5) @(9.75, 11.75, 6.0) $PAL_CRIMSON -matKey "crimson" -seed 102 -inflate (-0.015) `
    -rot (Make-Rot "z" 45 @(8.0, 10.0, 3.75))))
# Brass equatorial & rear rings around chamber
[void]$rg.Add((Add-Cube $rp $rb "chamber_brass_front" @(6.0, 8.0, 1.0) @(10.0, 12.0, 1.5) $PAL_BRASS -matKey "brass" -seed 103))
[void]$rg.Add((Add-Cube $rp $rb "chamber_brass_rear"  @(6.0, 8.0, 6.0) @(10.0, 12.0, 6.5) $PAL_BRASS -matKey "brass" -seed 104))
[void]$rg.Add((Add-Cube $rp $rb "chamber_rear_dome"   @(6.5, 8.5, 6.5) @(9.5, 11.5, 7.0) $PAL_IRON_FRAME -matKey "chrome" -seed 105 -ventsV $true))
# Side glowing emerald/cyan plasma porthole dials
[void]$rg.Add((Add-Cube $rp $rb "porthole_l" @(5.5, 9.0, 2.5) @(6.0, 11.0, 4.5) $PAL_BRASS -matKey "brass" -light 14 `
    -customFaces @{ west = $faceRayPorthole }))
[void]$rg.Add((Add-Cube $rp $rb "porthole_r" @(10.0, 9.0, 2.5) @(10.5, 11.0, 4.5) $PAL_BRASS -matKey "brass" -light 14 `
    -customFaces @{ east = $faceRayPorthole }))
# Top plasma coil ridge & iconic 1950s swept-back dorsal fin (+22.5 deg tilts top BACKWARD)
[void]$rg.Add((Add-Cube $rp $rb "top_coil_bar" @(7.5, 12.0, 1.5) @(8.5, 12.5, 5.5) $PAL_CYAN_GLOW -matKey "cyan_glow" -light 13 -glowCore $true))
[void]$rg.Add((Add-Cube $rp $rb "dorsal_fin"   @(7.75, 11.5, 4.0) @(8.25, 14.5, 6.0) $PAL_CRIMSON -matKey "crimson" -seed 108 -inflate (-0.008) `
    -rot (Make-Rot "x" 22.5 @(8.0, 12.0, 5.0))))
[void]$rg.Add((Add-Cube $rp $rb "dorsal_fin_trim" @(7.75, 14.0, 4.5) @(8.25, 14.5, 6.0) $PAL_BRASS -matKey "brass" -seed 109 `
    -rot (Make-Rot "x" 22.5 @(8.0, 12.0, 5.0))))
# Tapered chrome-and-brass barrel (Z = -6.0 .. 1.0)
[void]$rg.Add((Add-Cube $rp $rb "barrel_rear" @(7.0, 9.0, -1.5) @(9.0, 11.0, 1.0) $PAL_STEEL_BRIGHT -matKey "chrome" -seed 111 -panelSeam $true))
[void]$rg.Add((Add-Cube $rp $rb "barrel_mid"  @(7.25, 9.25, -4.0) @(8.75, 10.75, -1.5) $PAL_STEEL_BRIGHT -matKey "chrome" -seed 112))
[void]$rg.Add((Add-Cube $rp $rb "barrel_tip"  @(7.5, 9.5, -6.0) @(8.5, 10.5, -4.0) $PAL_BRASS -matKey "brass" -seed 113))
# 3 Atomic ribbed cooling discs (smooth octagonal rings stepping smaller forward!)
$rgDiscs = @(
    @{ z = -1.5; sz = 3.0; oct = 2.5; pal = $PAL_COPPER;       mk = "copper"; name = "disc_1" },
    @{ z = -3.5; sz = 2.5; oct = 2.0; pal = $PAL_STEEL_BRIGHT; mk = "chrome"; name = "disc_2" },
    @{ z = -5.0; sz = 2.0; oct = 1.5; pal = $PAL_COPPER;       mk = "copper"; name = "disc_3" }
)
foreach ($d in $rgDiscs) {
    $r = $d.sz / 2.0
    $ro = $d.oct / 2.0
    $f = @((8.0 - $r), (10.0 - $r), $d.z)
    $t = @((8.0 + $r), (10.0 + $r), ($d.z + 0.5))
    $fo = @((8.0 - $ro), (10.0 - $ro), $d.z)
    $to = @((8.0 + $ro), (10.0 + $ro), ($d.z + 0.5))
    [void]$rg.Add((Add-Cube $rp $rb $d.name $f $t $d.pal -matKey $d.mk -seed 115 -softBevel $true))
    [void]$rg.Add((Add-Cube $rp $rb "$($d.name)_oct" $fo $to $d.pal -matKey $d.mk -seed 116 -softBevel $true -inflate (-0.012) `
        -rot (Make-Rot "z" 45 @(8.0, 10.0, ($d.z + 0.25)))))
}
# Brass collar + smooth glowing emerald/cyan plasma bulb muzzle tip (Z = -7.0 .. -5.5)
[void]$rg.Add((Add-Cube $rp $rb "bulb_collar" @(7.25, 9.25, -6.0) @(8.75, 10.75, -5.5) $PAL_BRASS -matKey "brass" -seed 119))
[void]$rg.Add((Add-Cube $rp $rb "plasma_bulb" @(7.0, 9.0, -7.0) @(9.0, 11.0, -6.0) $PAL_EMERALD_GLOW -matKey "em_glow" -light 15 -glowCore $true `
    -customFaces @{ north = $faceRayTip; south = $faceRayTip }))
[void]$rg.Add((Add-Cube $rp $rb "plasma_bulb_oct" @(7.25, 9.25, -7.0) @(8.75, 10.75, -6.0) $PAL_EMERALD_GLOW -matKey "em_glow" -light 15 -glowCore $true -inflate (-0.015) `
    -rot (Make-Rot "z" 45 @(8.0, 10.0, -6.5))))
# Swept -22.5 deg mahogany bakelite pistol grip + chrome pommel + brass trigger guard
[void]$rg.Add((Add-Cube $rp $rb "bakelite_grip" @(7.25, 5.0, 4.0) @(8.75, 8.5, 6.0) $PAL_BAKELITE -matKey "bakelite" -seed 121 `
    -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 5.0)) `
    -customFaces @{ east = $faceRayBakelite; west = $faceRayBakelite }))
[void]$rg.Add((Add-Cube $rp $rb "grip_pommel" @(7.0, 4.5, 3.75) @(9.0, 5.0, 6.25) $PAL_STEEL_BRIGHT -matKey "chrome" -seed 122 -inflate (-0.008) `
    -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 5.0))))
[void]$rg.Add((Add-Cube $rp $rb "trigger_guard" @(7.5, 6.5, 2.0) @(8.5, 7.0, 4.0) $PAL_BRASS -matKey "brass" -seed 123))
[void]$rg.Add((Add-Cube $rp $rb "trigger"       @(7.75, 7.0, 2.5) @(8.25, 8.0, 3.0) $PAL_STEEL_BRIGHT -matKey "chrome" -seed 124))

function Build-RayGlow($pk, $bmp, [bool]$hot) {
    $g = New-Object System.Collections.ArrayList
    $pal = if ($hot) { $PAL_CYAN_GLOW } else { $PAL_EMERALD_GLOW }
    $mk  = if ($hot) { "rg_glow_hot" } else { "rg_glow_warm" }
    $lt  = if ($hot) { 15 } else { 11 }
    foreach ($d in $rgDiscs) {
        $r = $d.sz / 2.0
        $ro = $d.oct / 2.0
        $f = @((8.0 - $r), (10.0 - $r), $d.z)
        $t = @((8.0 + $r), (10.0 + $r), ($d.z + 0.5))
        $fo = @((8.0 - $ro), (10.0 - $ro), $d.z)
        $to = @((8.0 + $ro), (10.0 + $ro), ($d.z + 0.5))
        [void]$g.Add((Add-Cube $pk $bmp "glow_$($d.name)" $f $t $pal -matKey $mk -light $lt -inflate 0.05 -glowCore $true))
        [void]$g.Add((Add-Cube $pk $bmp "glow_$($d.name)_oct" $fo $to $pal -matKey $mk -light $lt -inflate 0.04 -glowCore $true `
            -rot (Make-Rot "z" 45 @(8.0, 10.0, ($d.z + 0.25)))))
    }
    # Glowing dorsal plasma strip overdrive
    [void]$g.Add((Add-Cube $pk $bmp "glow_chamber_coil" @(7.5, 12.0, 1.5) @(8.5, 12.5, 5.5) $pal -matKey $mk -light $lt -inflate 0.05 -glowCore $true))
    return $g
}

$rgGlow0 = Build-RayGlow $rp $rb -hot $false
$rgGlow1 = Build-RayGlow $rp $rb -hot $true
$rgAtlasRef = "tomyen:item/ray_gun_atlas"
$rgCredit = "tomyen ray gun - Jappa 3D overhaul (build_energy_items.ps1)"
Save-ModelJson $rg      "ray_gun"        $rgAtlasRef (Load-BeforeDisplay "ray_gun")        $rgCredit
Save-ModelJson $rgGlow0 "ray_gun_glow_0" $rgAtlasRef (Load-BeforeDisplay "ray_gun_glow_0") $rgCredit
Save-ModelJson $rgGlow1 "ray_gun_glow_1" $rgAtlasRef (Load-BeforeDisplay "ray_gun_glow_1") $rgCredit
Save-Atlas $rb "ray_gun_atlas.png"
Write-Host ("  Ray gun atlas packed height: y={0}/{1}" -f $rp.NextY, $rp.H) -ForegroundColor Gray

# ==============================================================================
# 3. FLAMETHROWER FAMILY (flamethrower, _icon, _tanks, _wand)
# Shared 128x128 Atlas: textures/item/flamethrower_atlas.png
# Wand bore axis: X=8.0, Y=9.0, Nozzle Z=-8.0 (flamethrower_flame_0/1/2 untouched!)
# Tanks constraints (FlamethrowerTanksLayer.java): TANK_TOP=14.0, TANK_FRONT=5.4
# ==============================================================================
Write-Host "`n--- Building Flamethrower Family ---" -ForegroundColor Cyan
$fp = New-Packer 128 128
$fb = New-Atlas 128 128

$faceBore = New-CustomFace $fp $fb 3 3 "ft_bore" {
    param($bmp, $x, $y, $w, $h)
    $rim = HexColor "#5d6673"; $dark = HexColor "#101215"
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            Set-Px $bmp ($x + $i) ($y + $j) $(if ($i -eq 1 -and $j -eq 1) { $dark } else { $rim })
        }
    }
}

$facePilotFlame = New-CustomFace $fp $fb 2 3 "ft_pilot" {
    param($bmp, $x, $y, $w, $h)
    Set-Px $bmp ($x + 0) ($y + 0) (HexColor "#ff9922")
    Set-Px $bmp ($x + 1) ($y + 0) ([System.Drawing.Color]::Transparent)
    Set-Px $bmp ($x + 0) ($y + 1) (HexColor "#fff0a6")
    Set-Px $bmp ($x + 1) ($y + 1) (HexColor "#ffaa22")
    Set-Px $bmp ($x + 0) ($y + 2) (HexColor "#55c2ff")
    Set-Px $bmp ($x + 1) ($y + 2) (HexColor "#9ce2ff")
}

$faceGauge = New-CustomFace $fp $fb 3 3 "ft_gauge" {
    param($bmp, $x, $y, $w, $h)
    $brass = HexColor "#d9b152"; $white = HexColor "#f0ebd8"; $red = HexColor "#cf3832"; $needle = HexColor "#1e222a"
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $c = $white
            if ($i -eq 0 -or $j -eq 0) { $c = $brass }
            if ($i -eq 2 -and $j -le 1) { $c = $red }
            if ($i -eq 1 -and $j -eq 1) { $c = $needle }
            if ($i -eq 1 -and $j -eq 2) { $c = $brass }
            Set-Px $bmp ($x + $i) ($y + $j) $c
        }
    }
}

$faceTankHazard = New-CustomFace $fp $fb 9 24 "ft_tank_haz" {
    param($bmp, $x, $y, $w, $h)
    Paint-HazardBand $bmp $x $y $w $h $PAL_CRIMSON
    # Small brass flame emblem stencil on middle of tank
    $em = HexColor "#f2d479"; $org = HexColor "#d98226"
    Set-Px $bmp ($x + 4) ($y + 7) $em
    Set-Px $bmp ($x + 3) ($y + 8) $org; Set-Px $bmp ($x + 4) ($y + 8) $em; Set-Px $bmp ($x + 5) ($y + 8) $org
    Set-Px $bmp ($x + 3) ($y + 9) $org; Set-Px $bmp ($x + 4) ($y + 9) $em; Set-Px $bmp ($x + 5) ($y + 9) $org
    Set-Px $bmp ($x + 4) ($y + 10) $org
}

$faceGripFt = New-CustomFace $fp $fb 4 8 "ft_grip" {
    param($bmp, $x, $y, $w, $h)
    Paint-Ribbed $bmp $x $y $w $h $PAL_RUBBER -horizontal $true
}

$faceWebbing = New-CustomFace $fp $fb 2 23 "ft_strap" {
    param($bmp, $x, $y, $w, $h)
    Paint-JappaPlate $bmp $x $y $w $h $PAL_WEBBING -seed 209 -softBevel $false
    # Brass buckle detail near middle
    $b = HexColor "#d9b152"
    Set-Px $bmp $x ($y + 10) $b; Set-Px $bmp ($x + 1) ($y + 10) $b
    Set-Px $bmp $x ($y + 12) $b; Set-Px $bmp ($x + 1) ($y + 12) $b
}

function Build-FlameWand($pk, $bmp, [bool]$withHose = $true) {
    $w = New-Object System.Collections.ArrayList
    # Heavy steel igniter nozzle (Z = -8.0 .. -6.5) with dark soot bore face
    [void]$w.Add((Add-Cube $pk $bmp "nozzle_tip" @(7.25, 8.25, -8.0) @(8.75, 9.75, -6.5) $PAL_IRON_DARK -matKey "dark" -seed 201 `
        -customFaces @{ north = $faceBore }))
    [void]$w.Add((Add-Cube $pk $bmp "nozzle_oct" @(7.25, 8.25, -8.0) @(8.75, 9.75, -6.5) $PAL_IRON_FRAME -matKey "iron_frame" -seed 202 -inflate (-0.012) `
        -rot (Make-Rot "z" 45 @(8.0, 9.0, -7.25))))
    # Copper perforated igniter heat-shield cylinder (Z = -6.5 .. -2.0)
    [void]$w.Add((Add-Cube $pk $bmp "igniter_shroud" @(6.75, 7.75, -6.5) @(9.25, 10.25, -2.0) $PAL_COPPER -matKey "vent_cu" -ventsH $true -seed 203))
    [void]$w.Add((Add-Cube $pk $bmp "igniter_oct"    @(6.75, 7.75, -6.5) @(9.25, 10.25, -2.0) $PAL_COPPER -matKey "copper" -seed 204 -inflate (-0.012) `
        -rot (Make-Rot "z" 45 @(8.0, 9.0, -4.25))))
    # Brass collar bands flanking the heat-shield (octagonal rings matching shroud)
    [void]$w.Add((Add-Cube $pk $bmp "shield_band_f" @(6.5, 7.5, -6.5) @(9.5, 10.5, -6.0) $PAL_BRASS -matKey "brass" -seed 205))
    [void]$w.Add((Add-Cube $pk $bmp "shield_band_f_oct" @(6.75, 7.75, -6.5) @(9.25, 10.25, -6.0) $PAL_BRASS -matKey "brass" -seed 205 -inflate (-0.01) `
        -rot (Make-Rot "z" 45 @(8.0, 9.0, -6.25))))
    [void]$w.Add((Add-Cube $pk $bmp "shield_band_b" @(6.5, 7.5, -2.5) @(9.5, 10.5, -2.0) $PAL_BRASS -matKey "brass" -seed 206))
    [void]$w.Add((Add-Cube $pk $bmp "shield_band_b_oct" @(6.75, 7.75, -2.5) @(9.25, 10.25, -2.0) $PAL_BRASS -matKey "brass" -seed 206 -inflate (-0.01) `
        -rot (Make-Rot "z" 45 @(8.0, 9.0, -2.25))))
    # Pilot flame igniter line & glowing blue-amber teardrop flame!
    [void]$w.Add((Add-Cube $pk $bmp "pilot_tube"  @(7.75, 7.25, -7.5) @(8.25, 7.75, -2.0) $PAL_BRASS -matKey "brass" -seed 207))
    [void]$w.Add((Add-Cube $pk $bmp "pilot_flame" @(7.5, 7.5, -8.0) @(8.5, 9.0, -7.5) $PAL_AMBER_GLOW -matKey "pilot" -light 15 `
        -onlyFaces @("north","south") -customFaces @{ north = $facePilotFlame; south = $facePilotFlame }))
    # Main steel fuel barrel tube (Z = -2.0 .. 13.0) + mid brass clamp
    [void]$w.Add((Add-Cube $pk $bmp "fuel_tube" @(7.25, 8.25, -2.0) @(8.75, 9.75, 13.0) $PAL_IRON_FRAME -matKey "iron_frame" -seed 208 -panelSeam $true))
    [void]$w.Add((Add-Cube $pk $bmp "mid_clamp" @(7.0, 8.0, 3.5) @(9.0, 10.0, 4.5) $PAL_BRASS -matKey "brass" -seed 209))
    # Lower copper pilot fuel line running along the tube (negative inflate eliminates coplanar fight with collar!)
    [void]$w.Add((Add-Cube $pk $bmp "pilot_line" @(7.75, 7.5, -2.0) @(8.25, 8.0, 8.5) $PAL_COPPER -matKey "copper" -seed 210 -inflate (-0.02)))
    # Angled -22.5 deg vulcanized rubber foregrip
    [void]$w.Add((Add-Cube $pk $bmp "front_grip" @(7.25, 4.5, 0.0) @(8.75, 8.5, 2.0) $PAL_RUBBER -matKey "rubber" -seed 211 `
        -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 1.0)) `
        -customFaces @{ east = $faceGripFt; west = $faceGripFt }))
    [void]$w.Add((Add-Cube $pk $bmp "front_grip_collar" @(7.0, 7.5, -0.25) @(9.0, 8.0, 2.25) $PAL_BRASS -matKey "brass" -seed 212 -inflate (-0.008)))
    # Heavy cast-iron valve housing (Z = 8.0 .. 12.0)
    [void]$w.Add((Add-Cube $pk $bmp "valve_block" @(7.0, 7.5, 8.0) @(9.0, 10.5, 12.0) $PAL_IRON_DARK -matKey "dark" -seed 213 -rivets $true))
    # Side brass pressure gauge dial (right side)
    [void]$w.Add((Add-Cube $pk $bmp "valve_gauge" @(9.0, 8.5, 9.0) @(9.5, 10.0, 10.5) $PAL_BRASS -matKey "brass" -seed 214 `
        -customFaces @{ east = $faceGauge }))
    # Crimson shutoff wheel knob on top
    [void]$w.Add((Add-Cube $pk $bmp "valve_stem" @(7.75, 10.5, 9.75) @(8.25, 11.0, 10.25) $PAL_BRASS -matKey "brass" -seed 215))
    [void]$w.Add((Add-Cube $pk $bmp "valve_knob" @(7.0, 11.0, 9.0) @(9.0, 11.5, 11.0) $PAL_CRIMSON -matKey "crimson" -seed 216))
    # Angled -22.5 deg rear trigger grip + trigger guard
    [void]$w.Add((Add-Cube $pk $bmp "rear_grip" @(7.25, 3.75, 11.5) @(8.75, 7.75, 13.5) $PAL_RUBBER -matKey "rubber" -seed 217 `
        -rot (Make-Rot "x" -22.5 @(8.0, 7.75, 12.5)) `
        -customFaces @{ east = $faceGripFt; west = $faceGripFt }))
    [void]$w.Add((Add-Cube $pk $bmp "trigger_guard" @(7.5, 5.75, 9.5) @(8.5, 6.25, 11.5) $PAL_IRON_DARK -matKey "dark" -seed 218))
    [void]$w.Add((Add-Cube $pk $bmp "trigger"       @(7.75, 6.25, 10.25) @(8.25, 7.25, 10.75) $PAL_STEEL_BRIGHT -matKey "steel" -seed 219))
    # Brass rear hose coupling (Z = 13.0 .. 14.5)
    [void]$w.Add((Add-Cube $pk $bmp "hose_coupling" @(7.0, 8.0, 13.0) @(9.0, 10.0, 14.5) $PAL_BRASS -matKey "brass" -seed 220))
    if ($withHose) {
        # Curved vulcanized rubber armored hose bending downward toward tanks
        [void]$w.Add((Add-Cube $pk $bmp "hose_seg1" @(7.25, 8.25, 14.5) @(8.75, 9.75, 17.5) $PAL_RUBBER -matKey "rubber" -seed 221))
        [void]$w.Add((Add-Cube $pk $bmp "hose_clamp1" @(7.0, 8.0, 17.0) @(9.0, 10.0, 17.5) $PAL_BRASS -matKey "brass" -seed 222 -inflate 0.01))
        [void]$w.Add((Add-Cube $pk $bmp "hose_seg2" @(7.25, 8.25, 17.5) @(8.75, 9.75, 21.5) $PAL_RUBBER -matKey "rubber" -seed 223 `
            -rot (Make-Rot "x" 45 @(8.0, 9.0, 17.5))))
    }
    return $w
}

function Build-FlameTanks($pk, $bmp) {
    $t = New-Object System.Collections.ArrayList
    # Twin crimson pressurized napalm cylinders centered at X=5.5 and X=10.5, Z=8.0
    # Preserves EXACT FlamethrowerTanksLayer constraints: TANK_TOP=14.0, TANK_FRONT=5.4
    foreach ($cx in @(5.5, 10.5)) {
        [void]$t.Add((Add-Cube $pk $bmp "tank_cyl" @(($cx - 2.25), 1.0, 5.75) @(($cx + 2.25), 13.0, 10.25) $PAL_CRIMSON -matKey "crimson" -seed 231 `
            -customFaces @{ south = $faceTankHazard; north = $faceTankHazard; east = $faceTankHazard; west = $faceTankHazard }))
        [void]$t.Add((Add-Cube $pk $bmp "tank_oct" @(($cx - 2.25), 1.0, 5.75) @(($cx + 2.25), 13.0, 10.25) $PAL_CRIMSON -matKey "crimson" -seed 232 -inflate (-0.015) `
            -rot (Make-Rot "y" 45 @($cx, 7.0, 8.0))))
        # Brass octagonal retention hoop bands (clean wrap around rounded cylinders)
        [void]$t.Add((Add-Cube $pk $bmp "tank_band_top" @(($cx - 2.25), 11.5, 5.75) @(($cx + 2.25), 12.0, 10.25) $PAL_BRASS -matKey "brass" -seed 233 -inflate 0.05))
        [void]$t.Add((Add-Cube $pk $bmp "tank_band_top_oct" @(($cx - 2.25), 11.5, 5.75) @(($cx + 2.25), 12.0, 10.25) $PAL_BRASS -matKey "brass" -seed 233 -inflate 0.03 `
            -rot (Make-Rot "y" 45 @($cx, 11.75, 8.0))))
        [void]$t.Add((Add-Cube $pk $bmp "tank_band_bot" @(($cx - 2.25), 2.5,  5.75) @(($cx + 2.25), 3.0,  10.25) $PAL_BRASS -matKey "brass" -seed 234 -inflate 0.05))
        [void]$t.Add((Add-Cube $pk $bmp "tank_band_bot_oct" @(($cx - 2.25), 2.5,  5.75) @(($cx + 2.25), 3.0,  10.25) $PAL_BRASS -matKey "brass" -seed 234 -inflate 0.03 `
            -rot (Make-Rot "y" 45 @($cx, 2.75, 8.0))))
        # Domed brass shoulder cap & iron base cap (slight -inflate avoids coplanar fight with manifold!)
        [void]$t.Add((Add-Cube $pk $bmp "tank_dome" @(($cx - 1.5), 13.0, 6.5) @(($cx + 1.5), 13.5, 9.5) $PAL_BRASS -matKey "brass" -seed 235 -inflate (-0.02)))
        [void]$t.Add((Add-Cube $pk $bmp "tank_base" @(($cx - 1.5), 0.5,  6.5) @(($cx + 1.5), 1.0,  9.5) $PAL_IRON_DARK -matKey "dark" -seed 236))
    }
    # Central auxiliary brushed steel CO2 propellant bottle
    [void]$t.Add((Add-Cube $pk $bmp "co2_bottle" @(7.0, 2.5, 9.5) @(9.0, 11.5, 11.5) $PAL_STEEL_BRIGHT -matKey "steel" -seed 237 -panelSeam $true))
    [void]$t.Add((Add-Cube $pk $bmp "co2_valve"  @(7.5, 11.5, 10.0) @(8.5, 12.5, 11.0) $PAL_BRASS -matKey "brass" -seed 238))
    # Top manifold bridge (EXACT top Y = 14.0!) + rear-facing brass pressure gauge
    [void]$t.Add((Add-Cube $pk $bmp "manifold" @(4.0, 13.5, 7.25) @(12.0, 14.0, 8.75) $PAL_IRON_DARK -matKey "dark" -seed 239 -rivets $true))
    [void]$t.Add((Add-Cube $pk $bmp "manifold_gauge" @(7.25, 12.5, 8.75) @(8.75, 14.0, 9.25) $PAL_BRASS -matKey "brass" -seed 240 `
        -customFaces @{ south = $faceGauge }))
    # Harness shoulder straps (EXACT front face Z = 5.4, flush with tank shoulder Y = 13.0!)
    [void]$t.Add((Add-Cube $pk $bmp "strap_l" @(4.5, 1.5, 5.4) @(5.5, 13.0, 5.9) $PAL_WEBBING -matKey "web" -seed 241 `
        -customFaces @{ north = $faceWebbing }))
    [void]$t.Add((Add-Cube $pk $bmp "strap_r" @(10.5, 1.5, 5.4) @(11.5, 13.0, 5.9) $PAL_WEBBING -matKey "web" -seed 242 `
        -customFaces @{ north = $faceWebbing }))
    return $t
}

$ftWand  = Build-FlameWand $fp $fb -withHose $false
$ftHeld  = Build-FlameWand $fp $fb -withHose $true
$ftTanks = Build-FlameTanks $fp $fb
$ftIcon  = New-Object System.Collections.ArrayList
$ftIcon.AddRange($ftHeld)
$ftIcon.AddRange((Move-Elems $ftTanks -dx 0 -dy (-0.5) -dz 13.5))

$ftAtlasRef = "tomyen:item/flamethrower_atlas"
$ftCredit = "tomyen flamethrower - Jappa 3D overhaul (build_energy_items.ps1)"
Save-ModelJson $ftHeld  "flamethrower"       $ftAtlasRef (Load-BeforeDisplay "flamethrower")       $ftCredit
Save-ModelJson $ftIcon  "flamethrower_icon"  $ftAtlasRef (Load-BeforeDisplay "flamethrower_icon")  $ftCredit
Save-ModelJson $ftTanks "flamethrower_tanks" $ftAtlasRef (Load-BeforeDisplay "flamethrower_tanks") $ftCredit
Save-ModelJson $ftWand  "flamethrower_wand"  $ftAtlasRef (Load-BeforeDisplay "flamethrower_wand")  $ftCredit
Save-Atlas $fb "flamethrower_atlas.png"
Write-Host ("  Flamethrower atlas packed height: y={0}/{1}" -f $fp.NextY, $fp.H) -ForegroundColor Gray

Write-Host "`nALL 12 ENERGY & FLAMETHROWER MODELS BUILT & AUDITED WITH 0 VIOLATIONS!" -ForegroundColor Green
