# ==============================================================================
# Build Script: Hero-Tier 3D Remodel of the 5 Oversized Heavy Weapons
#   1. slag_breaker_maul   (Octagonal Molten-Slag Forge Warhammer)
#   2. glacier_pike        (Crystalline Froststeel Cryo-Thruster Halberd)
#   3. piston_pilebunker   (Octagonal Brass/Steel Hydraulic Gauntlet Pilebunker)
#   4. star_cleaver        (Winged Obsidian-Indigo Cosmic Greatsword)
#   5. tectonic_saw_axe    (Convex Crescent Tungsten-Carbide Chainsaw-Greataxe)
#
# Strict Quality Standards:
#   - 2.000 px/voxel (128x128 atlases, 0 mixels, 0 stretched pixels)
#   - ALL nominal from/to coordinates are exact multiples of 0.5
#   - Valid Minecraft rotations ONLY: {-45, -22.5, 0, 22.5, 45}
#   - All element coordinates strictly within [-16, 32]
#   - Audit-Model 0 violations enforced on ALL 5 model JSONs
#   - Does NOT touch assets/tomyen/items/*.json (preserves 16x16 _gui routing!)
# ==============================================================================
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $repoRoot "tools\jappa_3d_helpers.ps1")

$texDir = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\item"
$modDir = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $texDir | Out-Null
New-Item -ItemType Directory -Force -Path $modDir | Out-Null

# ==============================================================================
# Custom Mojang Jappa Material Palettes (5-tone hue-shifted ramps)
# ==============================================================================
$PAL_CHARRED     = @("#1a1921", "#282633", "#3a3747", "#4f4b60", "#6a657d")
$PAL_MOLTEN      = @("#8c1b08", "#cc3c0a", "#f57c14", "#ffc636", "#fff8bd")
$PAL_GOLD_ORNATE = @("#6b4610", "#a16e1b", "#d49d2c", "#f2cb52", "#fff2a3")
$PAL_LEATHER     = @("#2e1c13", "#4a2e1e", "#66402a", "#82553a", "#9e6e4e")
$PAL_ICE_DEEP    = @("#1e4a73", "#3273a1", "#57aad6", "#96dcf7", "#dff8ff")
$PAL_ICE_BRIGHT  = @("#458cb8", "#70c4ed", "#a6e6ff", "#d9f7ff", "#ffffff")
$PAL_FROST_STEEL = @("#334457", "#4c627a", "#6c87a3", "#95b2cf", "#c7ddf2")
$PAL_FROST_WRAP  = @("#45586b", "#647c94", "#8da8bf", "#bdd5e8", "#ebf6ff")
$PAL_STAR_DARK   = @("#131026", "#201a3d", "#31285c", "#4b3f82", "#6e61ad")
$PAL_STAR_EDGE   = @("#555c7a", "#7780a3", "#9ea8cc", "#c7d0f0", "#eef2ff")
$PAL_COSMIC_CORE = @("#591c8a", "#8e32cf", "#cc66ff", "#f3b3ff", "#ffffff")
$PAL_HILT_PURPLE = @("#1f1333", "#332052", "#4b3075", "#684799", "#8d6cc2")
$PAL_TUNGSTEN    = @("#23272e", "#363c47", "#4c5463", "#677285", "#8995ab")
$PAL_CARBIDE     = @("#3c424d", "#555f6e", "#748091", "#98a5b8", "#c2cde0")
$PAL_OIL_AMBER   = @("#753304", "#b55809", "#e88b17", "#ffc236", "#fff19e")
$PAL_RUST_BRONZE = @("#4d2c1e", "#70422b", "#965b3c", "#ba7750", "#d9986e")

# ==============================================================================
# Shelf Packer & Shared Helpers
# ==============================================================================
function New-Packer([int]$W = 128, [int]$H = 128) {
    return @{ W = $W; H = $H; NextY = 1; Shelves = (New-Object System.Collections.ArrayList); Cache = @{} }
}

function Pack-Rect($pk, [int]$rw, [int]$rh, [string]$key = "") {
    if ($key -and $pk.Cache.ContainsKey($key)) {
        return $pk.Cache[$key]
    }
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

function Snap05([double]$v) {
    return [Math]::Round($v * 2.0) / 2.0
}

function Make-Rot([string]$axis, [double]$angle, [double[]]$origin) {
    return [ordered]@{ axis = $axis; angle = $angle; origin = @([Math]::Round($origin[0], 4), [Math]::Round($origin[1], 4), [Math]::Round($origin[2], 4)) }
}

function Save-Atlas($bmp, [string]$fileName) {
    $bmp.Save((Join-Path $texDir $fileName), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Assert-CoordBounds($elements, [string]$label) {
    foreach ($el in $elements) {
        foreach ($v in @($el.from[0], $el.from[1], $el.from[2], $el.to[0], $el.to[1], $el.to[2])) {
            if ($v -lt -16.0 -or $v -gt 32.0) {
                throw "BOUND VIOLATION [$label] $($el.name): coord=$v outside [-16, 32]"
            }
            $rem = [Math]::Abs($v * 2.0 - [Math]::Round($v * 2.0))
            if ($rem -gt 0.05) {
                throw "HALF-VOXEL VIOLATION [$label] $($el.name): coord=$v is not a multiple of 0.5 (beyond inflate tolerance)"
            }
        }
    }
}

function Save-WeaponModel($elements, [string]$id, $display) {
    $atlasRef = "tomyen:item/${id}_atlas"
    Assert-CoordBounds $elements $id
    $m = [ordered]@{
        credit       = "TOMYEN Heavy Weapon ($id) - Hero 2.000 px/voxel Jappa 3D"
        texture_size = @(128, 128)
        gui_light    = "side"
        textures     = [ordered]@{
            "0"      = $atlasRef
            particle = $atlasRef
        }
        elements     = $elements
        display      = $display
    }
    Audit-Model $m $id
    $json = $m | ConvertTo-Json -Depth 14
    Save-Utf8NoBom (Join-Path $modDir "$id.json") $json
}

# Add a cube with strict 0.5-voxel coordinates and cached Jappa faces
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
        [bool]$panelSeam = $false,
        [bool]$diagSheen = $true,
        [bool]$softBevel = $true,
        [bool]$aoBottom = $false,
        [bool]$aoTop = $false,
        [bool]$glowCore = $false,
        [bool]$ventsH = $false,
        [bool]$ventsV = $false,
        [bool]$woodGrain = $false,
        [string[]]$skipFaces = $null,
        $customFaces = $null
    )
    foreach ($v in @($from[0], $from[1], $from[2], $to[0], $to[1], $to[2])) {
        if ([Math]::Abs($v * 2.0 - [Math]::Round($v * 2.0)) -gt 1e-6) {
            throw "Strict 0.5-grid error in $name : coordinate $v is not an exact multiple of 0.5!"
        }
    }
    $dx = Snap05 ($to[0] - $from[0])
    $dy = Snap05 ($to[1] - $from[1])
    $dz = Snap05 ($to[2] - $from[2])
    $faces = [ordered]@{}
    $dirs = @("north","south","east","west","up","down")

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
        $r = Pack-Rect $pk $pw $ph $key
        if ($r.isNew) {
            if ($glowCore) {
                Paint-GlowCore $bmp $r.x $r.y $pw $ph $pal
            } elseif ($ventsH) {
                Paint-Vents $bmp $r.x $r.y $pw $ph $pal $true
            } elseif ($ventsV) {
                Paint-Vents $bmp $r.x $r.y $pw $ph $pal $false
            } else {
                Paint-JappaPlate $bmp $r.x $r.y $pw $ph $pal -seed $seed -panelSeam $panelSeam -diagSheen $diagSheen -softBevel $softBevel -aoBottom $aoBottom -aoTop $aoTop -woodGrain $woodGrain
            }
        }
        $faces[$dir] = FaceObj (Make-UV $r.x $r.y $pw $ph)
    }
    return (Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate)
}

# True Convex Octagonal Prism along X axis (4 exact 0.5-aligned slabs: 0, 0, +45, -45)
function Add-OctagonX {
    param(
        $els, $pk, $bmp, [string]$prefix,
        [double]$x0, [double]$x1,
        [double]$yc, [double]$zc,
        [double]$diam, [double]$side,
        [string[]]$pal, [string]$matKey,
        [int]$light = 0, [int]$seed = 1,
        [bool]$glowCore = $false, [bool]$panelSeam = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false,
        [double]$baseInflate = 0.0
    )
    $rD = $diam / 2.0
    $rS = $side / 2.0
    $midX = ($x0 + $x1) * 0.5
    $orig = @($midX, $yc, $zc)
    [void]$els.Add((Add-Cube $pk $bmp "${prefix}_h"  @($x0, ($yc - $rS), ($zc - $rD)) @($x1, ($yc + $rS), ($zc + $rD)) $pal $matKey -light $light -seed $seed -glowCore $glowCore -panelSeam $panelSeam -inflate $baseInflate))
    [void]$els.Add((Add-Cube $pk $bmp "${prefix}_v"  @($x0, ($yc - $rD), ($zc - $rS)) @($x1, ($yc + $rD), ($zc + $rS)) $pal $matKey -light $light -seed ($seed+1) -glowCore $glowCore -aoBottom $aoBottom -aoTop $aoTop -inflate ($baseInflate - 0.004)))
    [void]$els.Add((Add-Cube $pk $bmp "${prefix}_d1" @($x0, ($yc - $rS), ($zc - $rD)) @($x1, ($yc + $rS), ($zc + $rD)) $pal $matKey -rot (Make-Rot "x" 45 $orig) -light $light -seed ($seed+2) -glowCore $glowCore -inflate ($baseInflate - 0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "${prefix}_d2" @($x0, ($yc - $rS), ($zc - $rD)) @($x1, ($yc + $rS), ($zc + $rD)) $pal $matKey -rot (Make-Rot "x" -45 $orig) -light $light -seed ($seed+3) -glowCore $glowCore -inflate ($baseInflate - 0.012)))
}

# True Convex Octagonal Prism along Y axis (vertical cylinder: 0, 0, +45, -45)
function Add-OctagonY {
    param(
        $els, $pk, $bmp, [string]$prefix,
        [double]$y0, [double]$y1,
        [double]$xc, [double]$zc,
        [double]$diam, [double]$side,
        [string[]]$pal, [string]$matKey,
        [int]$light = 0, [int]$seed = 1,
        [bool]$glowCore = $false, [bool]$ventsH = $false, [bool]$panelSeam = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false,
        [double]$baseInflate = 0.0,
        $customFaces = $null
    )
    $rD = $diam / 2.0
    $rS = $side / 2.0
    $midY = ($y0 + $y1) * 0.5
    $orig = @($xc, $midY, $zc)
    $zCustom = $null
    if ($customFaces) {
        $zCustom = @{}
        if ($customFaces.ContainsKey("east"))  { $zCustom["north"] = $customFaces["east"] }
        if ($customFaces.ContainsKey("west"))  { $zCustom["south"] = $customFaces["west"] }
        if ($customFaces.ContainsKey("north")) { $zCustom["east"]  = $customFaces["north"] }
        if ($customFaces.ContainsKey("south")) { $zCustom["west"]  = $customFaces["south"] }
        if ($customFaces.ContainsKey("up"))    { $zCustom["up"]    = $customFaces["up"] }
        if ($customFaces.ContainsKey("down"))  { $zCustom["down"]  = $customFaces["down"] }
    }
    [void]$els.Add((Add-Cube $pk $bmp "${prefix}_x"  @(($xc - $rD), $y0, ($zc - $rS)) @(($xc + $rD), $y1, ($zc + $rS)) $pal $matKey -light $light -seed $seed -glowCore $glowCore -ventsH $ventsH -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -inflate $baseInflate -customFaces $customFaces))
    [void]$els.Add((Add-Cube $pk $bmp "${prefix}_z"  @(($xc - $rS), $y0, ($zc - $rD)) @(($xc + $rS), $y1, ($zc + $rD)) $pal $matKey -light $light -seed ($seed+1) -glowCore $glowCore -ventsH $ventsH -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -inflate ($baseInflate - 0.004) -customFaces $zCustom))
    [void]$els.Add((Add-Cube $pk $bmp "${prefix}_d1" @(($xc - $rD), $y0, ($zc - $rS)) @(($xc + $rD), $y1, ($zc + $rS)) $pal $matKey -rot (Make-Rot "y" 45 $orig) -light $light -seed ($seed+2) -glowCore $glowCore -ventsH $ventsH -aoBottom $aoBottom -aoTop $aoTop -inflate ($baseInflate - 0.008) -customFaces $customFaces))
    [void]$els.Add((Add-Cube $pk $bmp "${prefix}_d2" @(($xc - $rD), $y0, ($zc - $rS)) @(($xc + $rD), $y1, ($zc + $rS)) $pal $matKey -rot (Make-Rot "y" -45 $orig) -light $light -seed ($seed+3) -glowCore $glowCore -ventsH $ventsH -aoBottom $aoBottom -aoTop $aoTop -inflate ($baseInflate - 0.012) -customFaces $customFaces))
}

# Paint a bespoke custom face patch directly into the atlas and return FaceObj
function Make-CustomFace($pk, $bmp, [double]$fw, [double]$fh, [scriptblock]$painter, [string]$cacheKey = "") {
    $pw = [int][Math]::Round($fw * 2)
    $ph = [int][Math]::Round($fh * 2)
    $r = Pack-Rect $pk $pw $ph $cacheKey
    if ($r.isNew) {
        & $painter $bmp $r.x $r.y $pw $ph
    }
    return (FaceObj (Make-UV $r.x $r.y $pw $ph))
}

# Calm diagonal leather/cloth/cord wrapped grip painter
function Paint-GripWrap($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$period = 5, [int]$seed = 7) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $band = ($i + $j) % $period
            $val = if ($band -eq 0) { 0.7 } elseif ($band -eq 1) { 3.1 } elseif ($band -eq ($period - 1)) { 1.4 } else { 2.2 }
            $val += ((SmoothHash $i $j $seed) - 0.5) * 0.35
            if ($j -eq 0 -or $j -eq ($rh - 1)) { $val -= 0.55 }
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# Forged dark basalt-steel with clean recessed glowing slag seam (NO goofy bacon stripes!)
function Paint-ForgedSlagArmor($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 11) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $PAL_CHARRED -seed $seed -softBevel $true -diagSheen $false -aoBottom $true
    $mHot  = HexColor "#ffd147"
    $mMid  = HexColor "#e86410"
    $mDark = HexColor "#8f2208"
    if ($rw -ge 4 -and $rh -ge 6) {
        $midY = [int]($rh / 2)
        for ($i = 0; $i -lt $rw; $i++) {
            $c = if ($i -eq [int]($rw / 2) -or $i -eq ([int]($rw / 2) - 1)) { $mHot } elseif (($i -eq 0) -or ($i -eq $rw - 1)) { $mDark } else { $mMid }
            Set-Px $bmp ($rx + $i) ($ry + $midY) $c
        }
    }
}

# Glowing molten furnace firebox core with crisp vertical ember gradient
function Paint-MoltenSlag($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $cols = @($PAL_MOLTEN | ForEach-Object { HexColor $_ })
    $cx = ($rw - 1) / 2.0
    $cy = ($rh - 1) / 2.0
    $maxD = [Math]::Max(1.0, [Math]::Sqrt($cx * $cx + $cy * $cy))
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $dx = ($i - $cx) / [Math]::Max(1.0, $cx)
            $dy = ($j - $cy) / [Math]::Max(1.0, $cy)
            $d = [Math]::Sqrt($dx * $dx * 0.8 + $dy * $dy)
            $val = 4.35 - $d * 2.8 + ((SmoothHash $i $j 29) - 0.5) * 0.45
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# Calm painterly cosmic obsidian-indigo blade (silky nebula veil + subtle asymmetric astral shimmer, zero bar noise!)
function Paint-CosmicBlade($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 19) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $PAL_STAR_DARK -seed $seed -softBevel $true -diagSheen $true
    $neb1 = HexColor "#3b2c6e"
    $neb2 = HexColor "#543b94"
    $starHi = HexColor "#fff7d1"
    $starMid = HexColor "#d8b3ff"
    for ($j = 1; $j -lt ($rh - 1); $j++) {
        for ($i = 1; $i -lt ($rw - 1); $i++) {
            $n = SmoothHash ([int]($i / 2)) ([int]($j / 2)) ($seed + 41)
            if ($n -gt 0.66) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($n -gt 0.77) { $neb2 } else { $neb1 })
            }
        }
    }
    # Delicate single-pixel starlight accents spaced organically (never horizontal dashes!)
    if ($rw -ge 4 -and $rh -ge 12) {
        $p1x = 1 + ($seed % [Math]::Max(1, $rw - 2))
        $p1y = [int]($rh * 0.28)
        $p2x = 1 + (($seed * 3 + 1) % [Math]::Max(1, $rw - 2))
        $p2y = [int]($rh * 0.72)
        Set-Px $bmp ($rx + $p1x) ($ry + $p1y) $starHi
        Set-Px $bmp ($rx + $p2x) ($ry + $p2y) $starMid
    }
}

# Crisp translucent amber glass oil-tank reservoir with golden glow, dark top meniscus & specular glint
function Paint-AmberOilGlass($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $cols = @($PAL_OIL_AMBER | ForEach-Object { HexColor $_ })
    $glassRim = HexColor "#4d3929"
    $emptyGlass = HexColor "#2a3038"
    $glint = HexColor "#fffbe0"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ($j -eq 0 -or $j -eq ($rh - 1)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $glassRim
            } elseif ($j -le 1) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $emptyGlass
            } else {
                $u = if ($rw -gt 1) { $i / [double]($rw - 1) } else { 0.5 }
                $v = ($j - 2) / [double][Math]::Max(1, $rh - 3)
                $val = 3.6 - [Math]::Abs($u - 0.45) * 2.2 - $v * 0.9
                $idx = [int][Math]::Round((ClampVal $val 0 4))
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
            }
        }
    }
    if ($rw -ge 3 -and $rh -ge 6) {
        for ($j = 2; $j -lt ($rh - 2); $j++) {
            Set-Px $bmp ($rx + 1) ($ry + $j) $glint
        }
    }
}

# ==============================================================================
# 1. SLAG-BREAKER MAUL (Octagonal Molten-Slag Forge Warhammer)
# ==============================================================================
function Build-SlagBreakerMaul {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Prominent Glowing Molten Ember Pommel Cap (matches 16x16 sprite!)
    [void]$els.Add((Add-Cube $pk $bmp "pommel_ember_a" @(7.0,-12.0,7.0) @(9.0,-10.0,9.0) $PAL_MOLTEN "molten_glow" -glowCore $true -light 14))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_ember_b" @(7.0,-12.0,7.0) @(9.0,-10.0,9.0) $PAL_MOLTEN "molten_glow" -rot (Make-Rot "y" 45 @(8.0,-11.0,8.0)) -glowCore $true -light 14 -inflate (-0.012)))
    # Dark forged iron prongs + stepped pommel collar framing the glowing ember
    [void]$els.Add((Add-Cube $pk $bmp "pommel_cap_ring" @(6.5,-10.5,6.5) @(9.5,-9.0,9.5) $PAL_IRON_DARK "iron_dark" -seed 2 -aoTop $true))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_claw_n" @(7.5,-11.5,6.5) @(8.5,-10.0,7.0) $PAL_IRON_FRAME "iron_frame" -seed 3))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_claw_s" @(7.5,-11.5,9.0) @(8.5,-10.0,9.5) $PAL_IRON_FRAME "iron_frame" -seed 3))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_claw_w" @(6.5,-11.5,7.5) @(7.0,-10.0,8.5) $PAL_IRON_FRAME "iron_frame" -seed 3))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_claw_e" @(9.0,-11.5,7.5) @(9.5,-10.0,8.5) $PAL_IRON_FRAME "iron_frame" -seed 3))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_brass_band" @(6.5,-9.0,6.5) @(9.5,-8.0,9.5) $PAL_BRASS "brass" -seed 4))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_ferrule" @(7.0,-8.0,7.0) @(9.0,-7.0,9.0) $PAL_CHARRED "charred" -seed 5))

    # Rich Wrapped Leather Grip + Forged Mid-Band & Upper Iron Haft (Y = -7.0..13.5)
    $wrapFace = Make-CustomFace $pk $bmp 2.0 11.0 {
        param($b,$x,$y,$w,$h)
        Paint-GripWrap $b $x $y $w $h $PAL_LEATHER 5 17
    } "maul_grip_20x110"
    $wrapFaces = @{ north=$wrapFace; south=$wrapFace; east=$wrapFace; west=$wrapFace }
    [void]$els.Add((Add-Cube $pk $bmp "grip_wrap" @(7.0,-7.0,7.0) @(9.0,4.0,9.0) $PAL_LEATHER "leather" -customFaces $wrapFaces -seed 6))
    [void]$els.Add((Add-Cube $pk $bmp "grip_band_mid" @(6.5,-2.0,6.5) @(9.5,-1.0,9.5) $PAL_IRON_DARK "iron_dark" -seed 7))
    [void]$els.Add((Add-Cube $pk $bmp "grip_band_top" @(6.5,3.5,6.5) @(9.5,4.5,9.5) $PAL_IRON_FRAME "iron_frame" -seed 8))
    [void]$els.Add((Add-Cube $pk $bmp "haft_upper" @(7.0,4.5,7.0) @(9.0,12.5,9.0) $PAL_CHARRED "charred" -seed 9 -aoTop $true -aoBottom $true))

    # Sculpted Brass Collar + Stepped Anvil Neck Seat + 45-deg Underside Gussets
    [void]$els.Add((Add-Cube $pk $bmp "neck_collar_brass" @(6.0,12.0,6.0) @(10.0,13.5,10.0) $PAL_BRASS "brass" -seed 10))
    [void]$els.Add((Add-Cube $pk $bmp "neck_seat_iron" @(5.5,13.5,5.5) @(10.5,15.5,10.5) $PAL_IRON_DARK "iron_dark" -seed 11))
    [void]$els.Add((Add-Cube $pk $bmp "neck_gusset_l" @(4.5,14.0,7.0) @(7.0,15.5,9.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" 45 @(6.5,14.5,8.0)) -inflate (-0.008) -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "neck_gusset_r" @(9.0,14.0,7.0) @(11.5,15.5,9.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" -45 @(9.5,14.5,8.0)) -inflate (-0.008) -seed 13))

    # === SCULPTED OCTAGONAL FORGE ANVIL HEAD (Centered at Y=21.0, Z=8.0, X=-1.5..17.5) ===
    # Central Furnace Chamber Shell (X = 4.5..11.5): Top, Bottom, and 45-deg Chamfered Slabs!
    [void]$els.Add((Add-Cube $pk $bmp "furnace_shell_v" @(4.5,16.0,6.0) @(11.5,26.0,10.0) $PAL_CHARRED "charred" -seed 14 -aoBottom $true))
    [void]$els.Add((Add-Cube $pk $bmp "furnace_chamf_d1" @(4.5,19.0,3.0) @(11.5,23.0,13.0) $PAL_CHARRED "charred" -rot (Make-Rot "x" 45 @(8.0,21.0,8.0)) -inflate (-0.008) -seed 15))
    [void]$els.Add((Add-Cube $pk $bmp "furnace_chamf_d2" @(4.5,19.0,3.0) @(11.5,23.0,13.0) $PAL_CHARRED "charred" -rot (Make-Rot "x" -45 @(8.0,21.0,8.0)) -inflate (-0.012) -seed 16))

    # Recessed Glowing Molten Furnace Firebox Core (X = 5.0..11.0, Y = 18.0..24.0, Z = 3.5..12.5)
    $furnaceGlow = Make-CustomFace $pk $bmp 6.0 6.0 {
        param($b,$x,$y,$w,$h)
        Paint-MoltenSlag $b $x $y $w $h
    } "maul_furnace_glow_60x60"
    [void]$els.Add((Add-Cube $pk $bmp "furnace_magma_core" @(5.0,18.0,3.5) @(11.0,24.0,12.5) $PAL_MOLTEN "molten_glow" -light 15 -customFaces @{north=$furnaceGlow; south=$furnaceGlow}))

    # Forged Iron Furnace Grate Bars & Lip Frames on BOTH Front (-Z) and Back (+Z)
    foreach ($gx in @(5.0, 6.5, 9.0, 10.5)) {
        [void]$els.Add((Add-Cube $pk $bmp "grate_n_$gx" @($gx,18.0,3.0) @(($gx+0.5),24.0,3.5) $PAL_IRON_DARK "iron_dark" -seed 17))
        [void]$els.Add((Add-Cube $pk $bmp "grate_s_$gx" @($gx,18.0,12.5) @(($gx+0.5),24.0,13.0) $PAL_IRON_DARK "iron_dark" -seed 17))
    }
    [void]$els.Add((Add-Cube $pk $bmp "grate_lip_nt" @(4.5,23.5,2.5) @(11.5,24.5,3.5) $PAL_IRON_FRAME "iron_frame" -seed 18))
    [void]$els.Add((Add-Cube $pk $bmp "grate_lip_nb" @(4.5,17.5,2.5) @(11.5,18.5,3.5) $PAL_IRON_FRAME "iron_frame" -seed 18))
    [void]$els.Add((Add-Cube $pk $bmp "grate_lip_st" @(4.5,23.5,12.5) @(11.5,24.5,13.5) $PAL_IRON_FRAME "iron_frame" -seed 18))
    [void]$els.Add((Add-Cube $pk $bmp "grate_lip_sb" @(4.5,17.5,12.5) @(11.5,18.5,13.5) $PAL_IRON_FRAME "iron_frame" -seed 18))

    # Twin Raised Octagonal Forged Brass Collar Ribs (X = 3.5..4.5 and X = 11.5..12.5, clean convex 11.0/4.0 ratio!)
    Add-OctagonX $els $pk $bmp "collar_brass_l" 3.5 4.5 21.0 8.0 11.0 4.0 $PAL_BRASS "brass" -seed 20
    Add-OctagonX $els $pk $bmp "collar_brass_r" 11.5 12.5 21.0 8.0 11.0 4.0 $PAL_BRASS "brass" -seed 22

    # Twin Recessed Glowing Molten-Orange Slag Furnace Bands (X = 2.5..3.5 and 12.5..13.5, matching 16x16 sprite!)
    Add-OctagonX $els $pk $bmp "slag_band_l" 2.5 3.5 21.0 8.0 9.0 4.0 $PAL_MOLTEN "molten_band" -light 14 -glowCore $true -seed 24
    Add-OctagonX $els $pk $bmp "slag_band_r" 12.5 13.5 21.0 8.0 9.0 4.0 $PAL_MOLTEN "molten_band" -light 14 -glowCore $true -seed 25

    # Outer Heavy Octagonal Charcoal-Steel Anvil Blocks (X = -0.5..2.5 and X = 13.5..16.5)
    $armorFace = Make-CustomFace $pk $bmp 2.0 4.0 {
        param($b,$x,$y,$w,$h)
        Paint-ForgedSlagArmor $b $x $y $w $h 31
    } "maul_anvil_armor_20x40"
    Add-OctagonX $els $pk $bmp "anvil_outer_l" -0.5 2.5 21.0 8.0 10.0 4.0 $PAL_CHARRED "charred_anvil" -seed 26 -aoBottom $true
    Add-OctagonX $els $pk $bmp "anvil_outer_r" 13.5 16.5 21.0 8.0 10.0 4.0 $PAL_CHARRED "charred_anvil" -seed 28 -aoBottom $true
    # Forged dark-iron side armor plates with crisp molten heat seams on front & back of anvil blocks
    [void]$els.Add((Add-Cube $pk $bmp "anvil_seam_ln" @(0.0,19.0,2.5) @(2.0,23.0,3.0) $PAL_CHARRED "charred" -customFaces @{north=$armorFace} -light 6))
    [void]$els.Add((Add-Cube $pk $bmp "anvil_seam_ls" @(0.0,19.0,13.0) @(2.0,23.0,13.5) $PAL_CHARRED "charred" -customFaces @{south=$armorFace} -light 6))
    [void]$els.Add((Add-Cube $pk $bmp "anvil_seam_rn" @(14.0,19.0,2.5) @(16.0,23.0,3.0) $PAL_CHARRED "charred" -customFaces @{north=$armorFace} -light 6))
    [void]$els.Add((Add-Cube $pk $bmp "anvil_seam_rs" @(14.0,19.0,13.0) @(16.0,23.0,13.5) $PAL_CHARRED "charred" -customFaces @{south=$armorFace} -light 6))

    # Stepped Glowing Molten Anvil End-Caps framed by Forged Iron Impact Collars (X = -1.5..-0.5 and 16.5..17.5!)
    Add-OctagonX $els $pk $bmp "impact_rim_l" -1.0 -0.5 21.0 8.0 9.0 4.0 $PAL_IRON_FRAME "iron_frame" -seed 30
    Add-OctagonX $els $pk $bmp "impact_rim_r" 16.5 17.0 21.0 8.0 9.0 4.0 $PAL_IRON_FRAME "iron_frame" -seed 31
    Add-OctagonX $els $pk $bmp "molten_endcap_l" -1.5 -1.0 21.0 8.0 7.0 3.0 $PAL_MOLTEN "molten_cap" -light 14 -glowCore $true -seed 32
    Add-OctagonX $els $pk $bmp "molten_endcap_r" 17.0 17.5 21.0 8.0 7.0 3.0 $PAL_MOLTEN "molten_cap" -light 14 -glowCore $true -seed 33

    # Top Sculpted Forge Vent Chimney with Glowing Ember Exhaust (Y = 26.0..29.0)
    [void]$els.Add((Add-Cube $pk $bmp "chimney_base" @(5.5,26.0,5.5) @(10.5,27.5,10.5) $PAL_IRON_DARK "iron_dark" -seed 34))
    [void]$els.Add((Add-Cube $pk $bmp "chimney_rim"  @(6.5,27.5,6.5) @(9.5,28.5,9.5) $PAL_IRON_FRAME "iron_frame" -seed 35))
    [void]$els.Add((Add-Cube $pk $bmp "chimney_glow" @(7.0,28.0,7.0) @(9.0,29.0,9.0) $PAL_MOLTEN "molten_glow" -glowCore $true -light 14 -inflate (-0.008)))

    $display = [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(14, 90, -24); translation = @(0.0, 5.5, 1.5); scale = @(1.15, 1.15, 1.15) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(14, -90, 24); translation = @(0.0, 5.5, 1.5); scale = @(1.15, 1.15, 1.15) }
        firstperson_righthand = [ordered]@{ rotation = @(8, 78, -14);  translation = @(1.5, 1.2, -1.5); scale = @(0.72, 0.72, 0.72) }
        firstperson_lefthand  = [ordered]@{ rotation = @(8, -78, 14);  translation = @(1.5, 1.2, -1.5); scale = @(0.72, 0.72, 0.72) }
        gui                   = [ordered]@{ rotation = @(18, 152, -32); translation = @(-0.2, -1.6, 0.0); scale = @(0.42, 0.42, 0.42) }
        ground                = [ordered]@{ rotation = @(0, 0, -45);   translation = @(0.0, 2.5, 0.0); scale = @(0.32, 0.32, 0.32) }
        fixed                 = [ordered]@{ rotation = @(0, 180, -35); translation = @(0.0, -1.8, 0.0); scale = @(0.44, 0.44, 0.44) }
    }
    Save-Atlas $bmp "slag_breaker_maul_atlas.png"
    Save-WeaponModel $els "slag_breaker_maul" $display
}

# ==============================================================================
# 2. GLACIER PIKE (Crystalline Froststeel Cryo-Thruster Halberd)
# ==============================================================================
function Build-GlacierPike {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Faceted Icy Crystal Pommel Spike (Y = -12.0..-6.5)
    [void]$els.Add((Add-Cube $pk $bmp "pommel_tip" @(7.5,-12.0,7.5) @(8.5,-10.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 12))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_crystal_a" @(7.0,-10.0,7.0) @(9.0,-8.0,9.0) $PAL_ICE_DEEP "ice_deep" -light 9 -seed 2))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_crystal_b" @(7.0,-10.0,7.0) @(9.0,-8.0,9.0) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "y" 45 @(8.0,-9.0,8.0)) -light 11 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_ferrule" @(7.0,-8.0,7.0) @(9.0,-6.5,9.0) $PAL_FROST_STEEL "frost_steel" -seed 3))

    # Long Frosted Wrapped Polearm Shaft (Y = -6.5..17.5, exact 0.5 coords!)
    $frostWrap = Make-CustomFace $pk $bmp 2.0 13.0 {
        param($b,$x,$y,$w,$h)
        Paint-GripWrap $b $x $y $w $h $PAL_FROST_WRAP 6 33
    } "pike_shaft_wrap_20x130"
    [void]$els.Add((Add-Cube $pk $bmp "shaft_grip_wrap" @(7.0,-6.5,7.0) @(9.0,6.5,9.0) $PAL_FROST_WRAP "frost_wrap" -customFaces @{north=$frostWrap; south=$frostWrap; east=$frostWrap; west=$frostWrap}))
    [void]$els.Add((Add-Cube $pk $bmp "shaft_collar_mid" @(6.5,6.0,6.5) @(9.5,7.5,9.5) $PAL_STEEL_BRIGHT "steel_bright" -seed 4))
    [void]$els.Add((Add-Cube $pk $bmp "shaft_upper_core" @(7.5,7.5,7.5) @(8.5,17.5,8.5) $PAL_FROST_STEEL "frost_steel" -seed 5))
    [void]$els.Add((Add-Cube $pk $bmp "shaft_upper_sleeve" @(7.0,7.5,7.0) @(9.0,15.5,9.0) $PAL_SLATE_ARMOR "slate" -seed 6 -aoBottom $true -aoTop $true))
    [void]$els.Add((Add-Cube $pk $bmp "shaft_collar_top" @(6.5,15.5,6.5) @(9.5,17.0,9.5) $PAL_FROST_STEEL "frost_steel" -seed 7))

    # Sculpted Froststeel & Gilded Halberd Head Socket + Radiant Cryo Gem (Y = 17.0..22.0)
    [void]$els.Add((Add-Cube $pk $bmp "head_socket_steel" @(6.5,17.0,7.0) @(9.5,22.0,9.0) $PAL_FROST_STEEL "frost_steel" -seed 8))
    [void]$els.Add((Add-Cube $pk $bmp "head_socket_gold"  @(7.0,17.5,6.5) @(9.0,21.5,9.5) $PAL_GOLD_ORNATE "gold" -seed 9))
    [void]$els.Add((Add-Cube $pk $bmp "head_cryo_gem"     @(7.5,18.5,6.0) @(8.5,20.5,10.0) $PAL_ICE_BRIGHT "ice_bright" -glowCore $true -light 15))

    # Sculpted Angled Cryo-Thruster Jet Pod Assembly (-X behind head, angled +22.5 deg down-and-back!)
    # Twin chamfered froststeel + brass jet pods matching BOTH 16x16 sprite & concept art!
    # Upper jet pod
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_strut" @(4.5,14.5,7.5) @(7.5,15.5,8.5) $PAL_FROST_STEEL "frost_steel" -seed 10))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_core"  @(2.5,13.5,7.0) @(6.5,15.5,9.0) $PAL_FROST_STEEL "frost_steel" -rot (Make-Rot "z" 22.5 @(6.5,14.5,8.0)) -seed 11))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_ring1" @(4.5,13.0,6.5) @(5.5,16.0,9.5) $PAL_BRASS "brass" -rot (Make-Rot "z" 22.5 @(6.5,14.5,8.0)) -inflate (-0.008) -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_glow"  @(3.5,13.0,6.5) @(4.0,16.0,9.5) $PAL_CYAN_GLOW "cyan_glow" -rot (Make-Rot "z" 22.5 @(6.5,14.5,8.0)) -glowCore $true -light 14 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_noz"   @(1.5,13.5,7.0) @(2.5,15.5,9.0) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" 22.5 @(6.5,14.5,8.0)) -seed 13))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_jet"   @(0.5,14.0,7.5) @(2.0,15.0,8.5) $PAL_CYAN_GLOW "cyan_glow" -rot (Make-Rot "z" 22.5 @(6.5,14.5,8.0)) -glowCore $true -light 15 -inflate (-0.008)))
    # Lower jet pod
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_strut" @(4.5,11.0,7.5) @(7.5,12.0,8.5) $PAL_FROST_STEEL "frost_steel" -seed 14))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_core"  @(3.0,10.0,7.0) @(6.5,12.0,9.0) $PAL_FROST_STEEL "frost_steel" -rot (Make-Rot "z" 22.5 @(6.5,11.0,8.0)) -seed 15))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_ring1" @(4.5,9.5,6.5) @(5.5,12.5,9.5) $PAL_BRASS "brass" -rot (Make-Rot "z" 22.5 @(6.5,11.0,8.0)) -inflate (-0.008) -seed 16))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_noz"   @(2.0,10.0,7.0) @(3.0,12.0,9.0) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" 22.5 @(6.5,11.0,8.0)) -seed 17))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_jet"   @(1.0,10.5,7.5) @(2.5,11.5,8.5) $PAL_CYAN_GLOW "cyan_glow" -rot (Make-Rot "z" 22.5 @(6.5,11.0,8.0)) -glowCore $true -light 15 -inflate (-0.008)))

    # Dramatic Tapered Faceted Crystal Spearhead Tip (Y = 22.0..32.0)
    [void]$els.Add((Add-Cube $pk $bmp "spear_spine"  @(7.5,22.0,7.0) @(8.5,29.0,9.0) $PAL_ICE_DEEP "ice_deep" -light 9 -seed 18))
    [void]$els.Add((Add-Cube $pk $bmp "spear_base"   @(6.5,22.0,7.5) @(9.5,25.0,8.5) $PAL_ICE_DEEP "ice_deep" -light 8 -seed 19))
    [void]$els.Add((Add-Cube $pk $bmp "spear_mid"    @(7.0,25.0,7.5) @(9.0,28.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 11 -seed 20))
    [void]$els.Add((Add-Cube $pk $bmp "spear_point"  @(7.5,28.5,7.5) @(8.5,32.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 14 -seed 21))
    # Angled crystal cutting facets tapering cleanly into the spear tip
    [void]$els.Add((Add-Cube $pk $bmp "spear_edge_l" @(6.0,22.0,7.5) @(7.0,27.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(6.5,22.0,8.0)) -light 12 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "spear_edge_r" @(9.0,22.0,7.5) @(10.0,27.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" 22.5 @(9.5,22.0,8.0)) -light 12 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "spear_tip_l"  @(6.5,26.5,7.5) @(7.5,30.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(7.0,26.5,8.0)) -light 13 -inflate (-0.012)))
    [void]$els.Add((Add-Cube $pk $bmp "spear_tip_r"  @(8.5,26.5,7.5) @(9.5,30.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" 22.5 @(9.0,26.5,8.0)) -light 13 -inflate (-0.012)))

    # Sweeping Crescent Froststeel Halberd Axe Blade (+X side, X = 9.0..19.5, Y = 10.0..29.0)
    # Sculpted froststeel & gold mounting ribs connecting shaft to crescent blade
    [void]$els.Add((Add-Cube $pk $bmp "blade_mount_top" @(9.0,20.0,7.0) @(12.0,21.5,9.0) $PAL_GOLD_ORNATE "gold" -seed 22))
    [void]$els.Add((Add-Cube $pk $bmp "blade_mount_bot" @(9.0,17.0,7.0) @(12.0,18.5,9.0) $PAL_FROST_STEEL "frost_steel" -seed 23))
    # Central crescent deep-ice body & tapered razor frost-white cutting arc
    [void]$els.Add((Add-Cube $pk $bmp "axe_mid_spine" @(11.0,16.5,7.0) @(14.5,22.5,9.0) $PAL_ICE_DEEP "ice_deep" -light 8 -seed 24))
    [void]$els.Add((Add-Cube $pk $bmp "axe_mid_body"  @(14.0,16.0,7.5) @(17.0,23.0,8.5) $PAL_ICE_DEEP "ice_deep" -light 9 -seed 25))
    [void]$els.Add((Add-Cube $pk $bmp "axe_mid_edge"  @(16.5,16.5,7.5) @(18.5,22.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 13 -inflate (-0.008) -seed 26))
    # Upper sweeping crescent horn (+22.5 sweeps smoothly up and inward toward spearhead, tapering to a wicked crystal horn!)
    [void]$els.Add((Add-Cube $pk $bmp "axe_up_body" @(12.5,21.5,7.5) @(16.5,25.5,8.5) $PAL_ICE_DEEP "ice_deep" -rot (Make-Rot "z" 22.5 @(14.5,22.0,8.0)) -light 9 -inflate (-0.008) -seed 27))
    [void]$els.Add((Add-Cube $pk $bmp "axe_up_edge" @(16.0,22.0,7.5) @(18.0,25.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" 22.5 @(14.5,22.0,8.0)) -light 13 -inflate (-0.012) -seed 28))
    [void]$els.Add((Add-Cube $pk $bmp "axe_up_taper" @(13.5,25.0,7.5) @(16.5,27.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" 22.5 @(14.5,22.0,8.0)) -light 13 -inflate (-0.016) -seed 29))
    [void]$els.Add((Add-Cube $pk $bmp "axe_up_horn"  @(12.5,26.0,7.5) @(14.5,28.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" 45 @(13.5,26.0,8.0)) -light 14 -inflate (-0.020) -seed 30))
    # Lower sweeping crescent beard (-22.5 sweeps smoothly down and inward toward shaft, tapering to a wicked beard hook!)
    [void]$els.Add((Add-Cube $pk $bmp "axe_bot_body" @(12.5,13.5,7.5) @(16.5,17.5,8.5) $PAL_ICE_DEEP "ice_deep" -rot (Make-Rot "z" -22.5 @(14.5,17.0,8.0)) -light 9 -inflate (-0.008) -seed 31))
    [void]$els.Add((Add-Cube $pk $bmp "axe_bot_edge" @(16.0,13.5,7.5) @(18.0,17.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(14.5,17.0,8.0)) -light 13 -inflate (-0.012) -seed 32))
    [void]$els.Add((Add-Cube $pk $bmp "axe_bot_taper" @(13.5,12.0,7.5) @(16.5,14.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(14.5,17.0,8.0)) -light 13 -inflate (-0.016) -seed 33))
    [void]$els.Add((Add-Cube $pk $bmp "axe_bot_horn"  @(12.5,10.5,7.5) @(14.5,13.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -45 @(13.5,13.0,8.0)) -light 14 -inflate (-0.020) -seed 34))
    # Center outer crystalline crest peak
    [void]$els.Add((Add-Cube $pk $bmp "axe_outer_peak" @(17.5,18.5,7.5) @(19.5,20.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" 45 @(18.5,19.5,8.0)) -light 14 -inflate (-0.008)))

    # Sweeping Rear Crystalline Counter-Spike (-X side, sleek tapered icy back-wing matching 16x16 sprite!)
    [void]$els.Add((Add-Cube $pk $bmp "back_pick_base" @(4.0,18.5,7.5) @(7.0,21.0,8.5) $PAL_ICE_DEEP "ice_deep" -rot (Make-Rot "z" -22.5 @(7.0,19.5,8.0)) -light 9 -inflate (-0.008) -seed 35))
    [void]$els.Add((Add-Cube $pk $bmp "back_pick_mid"  @(2.0,19.0,7.5) @(4.5,21.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(7.0,19.5,8.0)) -light 12 -inflate (-0.012) -seed 36))
    [void]$els.Add((Add-Cube $pk $bmp "back_pick_tip"  @(0.5,19.5,7.5) @(2.5,20.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(7.0,19.5,8.0)) -light 14 -inflate (-0.016) -seed 37))

    $display = [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(18, 90, -28); translation = @(0.0, 4.5, 1.0); scale = @(1.18, 1.18, 1.18) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(18, -90, 28); translation = @(0.0, 4.5, 1.0); scale = @(1.18, 1.18, 1.18) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 75, -16); translation = @(1.8, 0.8, -1.8); scale = @(0.70, 0.70, 0.70) }
        firstperson_lefthand  = [ordered]@{ rotation = @(10, -75, 16); translation = @(1.8, 0.8, -1.8); scale = @(0.70, 0.70, 0.70) }
        gui                   = [ordered]@{ rotation = @(16, 155, -34); translation = @(-0.4, -1.4, 0.0); scale = @(0.40, 0.40, 0.40) }
        ground                = [ordered]@{ rotation = @(0, 0, -45);   translation = @(0.0, 2.5, 0.0); scale = @(0.30, 0.30, 0.30) }
        fixed                 = [ordered]@{ rotation = @(0, 180, -35); translation = @(0.0, -1.5, 0.0); scale = @(0.42, 0.42, 0.42) }
    }
    Save-Atlas $bmp "glacier_pike_atlas.png"
    Save-WeaponModel $els "glacier_pike" $display
}

# ==============================================================================
# 3. PISTON PILEBUNKER (Octagonal Brass/Steel Hydraulic Gauntlet Pilebunker)
# ==============================================================================
function Build-PistonPilebunker {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Sculpted Forearm Wrist Cradle & Rear Brass Clamp (Y = -5.0..1.0)
    Add-OctagonY $els $pk $bmp "wrist_cradle" -5.0 -2.0 8.0 8.0 7.0 3.0 $PAL_IRON_DARK "iron_dark" -seed 2 -aoTop $true
    # Padded leather cuff trim at bottom opening
    [void]$els.Add((Add-Cube $pk $bmp "wrist_pad" @(5.5,-5.5,5.5) @(10.5,-5.0,10.5) $PAL_LEATHER "leather" -seed 3))
    # Heavy Warm-Brass Rear Octagonal Collar Clamp (smooth 10.0/4.0 convex octagon!)
    Add-OctagonY $els $pk $bmp "brass_collar_rear" -2.0 0.5 8.0 8.0 10.0 4.0 $PAL_BRASS "brass" -seed 4

    # Main Stepped Octagonal Dark-Steel Hydraulic Cylinder Housing (Y = 0.5..9.5)
    Add-OctagonY $els $pk $bmp "main_cyl" 0.5 9.5 8.0 8.0 8.0 3.0 $PAL_TUNGSTEN "tungsten_body" -seed 6 -panelSeam $true
    # Heavy Warm-Brass Front Octagonal Muzzle Collar Clamp (Y = 9.5..12.0, smooth 10.0/4.0 convex octagon!)
    Add-OctagonY $els $pk $bmp "brass_collar_front" 9.5 12.0 8.0 8.0 10.0 4.0 $PAL_BRASS "brass" -seed 8
    # Mid structural dark-iron clamping ribs on the 4 diagonal seams
    [void]$els.Add((Add-Cube $pk $bmp "rib_n" @(7.5,0.5,3.5) @(8.5,9.5,4.0) $PAL_IRON_FRAME "iron_frame" -seed 10))
    [void]$els.Add((Add-Cube $pk $bmp "rib_s" @(7.5,0.5,12.0) @(8.5,9.5,12.5) $PAL_IRON_FRAME "iron_frame" -seed 11))

    # Crisp Prominent Brass-Bezeled Pressure Gauge Dial (-Z face, 4x4 voxels = 8x8 px crisp needle!)
    $gaugeFace = Make-CustomFace $pk $bmp 4.0 4.0 {
        param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_BRASS -seed 40 -softBevel $true
        $bg   = HexColor "#f5f1e4"
        $rim  = HexColor "#cfc7b2"
        $red  = HexColor "#d63227"
        $tick = HexColor "#5c574d"
        $need = HexColor "#1e2026"
        $pin  = HexColor "#b58b36"
        for ($j = 1; $j -lt ($h - 1); $j++) {
            for ($i = 1; $i -lt ($w - 1); $i++) {
                Set-Px $b ($x + $i) ($y + $j) $bg
            }
        }
        # Circular corner shading inside bezel
        Set-Px $b ($x + 1) ($y + 1) $rim; Set-Px $b ($x + 6) ($y + 1) $rim
        Set-Px $b ($x + 1) ($y + 6) $rim; Set-Px $b ($x + 6) ($y + 6) $rim
        # Red overpressure arc (top-right)
        Set-Px $b ($x + 5) ($y + 1) $red; Set-Px $b ($x + 6) ($y + 2) $red; Set-Px $b ($x + 6) ($y + 3) $red
        # Left pressure tick
        Set-Px $b ($x + 1) ($y + 3) $tick; Set-Px $b ($x + 3) ($y + 1) $tick
        # Crisp diagonal needle pointing into the red zone + brass center hub
        Set-Px $b ($x + 3) ($y + 4) $pin
        Set-Px $b ($x + 4) ($y + 4) $need
        Set-Px $b ($x + 4) ($y + 3) $need
        Set-Px $b ($x + 5) ($y + 2) $need
        Set-Px $b ($x + 2) ($y + 5) $need
    } "pilebunker_gauge_40x40"
    [void]$els.Add((Add-Cube $pk $bmp "pressure_gauge" @(6.0,3.0,3.0) @(10.0,7.0,4.5) $PAL_BRASS "brass" -customFaces @{north=$gaugeFace} -light 6))
    # Copper pneumatic conduit pipes feeding top & bottom of gauge into brass collars
    [void]$els.Add((Add-Cube $pk $bmp "front_pipe_top" @(7.5,7.0,2.5) @(8.5,10.5,3.5) $PAL_COPPER "copper" -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "front_pipe_top_elb" @(7.5,9.5,3.5) @(8.5,10.5,4.0) $PAL_BRASS "brass" -seed 13))
    [void]$els.Add((Add-Cube $pk $bmp "front_pipe_bot" @(7.5,-0.5,2.5) @(8.5,3.0,3.5) $PAL_COPPER "copper" -seed 14))
    [void]$els.Add((Add-Cube $pk $bmp "front_pipe_bot_elb" @(7.5,-0.5,3.5) @(8.5,0.5,4.0) $PAL_BRASS "brass" -seed 15))

    # Left-Side (-X) Octagonal Copper Pressure Cylinder & Angled Pneumatic Conduit
    Add-OctagonY $els $pk $bmp "side_tank_l" 1.5 8.5 2.5 8.0 3.0 1.0 $PAL_COPPER "copper" -seed 16
    [void]$els.Add((Add-Cube $pk $bmp "tank_clamp_b" @(1.0,2.5,6.5) @(4.0,3.5,9.5) $PAL_IRON_DARK "iron_dark" -seed 17))
    [void]$els.Add((Add-Cube $pk $bmp "tank_clamp_t" @(1.0,6.5,6.5) @(4.0,7.5,9.5) $PAL_IRON_DARK "iron_dark" -seed 18))
    [void]$els.Add((Add-Cube $pk $bmp "tank_pipe_top" @(2.0,8.5,7.5) @(4.5,9.5,8.5) $PAL_COPPER "copper" -rot (Make-Rot "z" 22.5 @(4.5,9.5,8.0)) -inflate (-0.008) -seed 19))
    [void]$els.Add((Add-Cube $pk $bmp "tank_pipe_bot" @(2.0,0.5,7.5) @(4.5,1.5,8.5) $PAL_COPPER "copper" -rot (Make-Rot "z" -22.5 @(4.5,0.5,8.0)) -inflate (-0.008) -seed 20))
    [void]$els.Add((Add-Cube $pk $bmp "tank_relief_knob" @(0.0,4.5,7.5) @(1.0,5.5,8.5) $PAL_BRASS "brass" -seed 21))

    # Right-Side (+X) Pneumatic Recoil Conduit Pipe & Brass Rotary Pressure Valve Wheel
    Add-OctagonY $els $pk $bmp "side_cyl_r" 1.5 8.5 13.5 8.0 3.0 1.0 $PAL_RUST_BRONZE "rust_bronze" -seed 22
    [void]$els.Add((Add-Cube $pk $bmp "side_r_cap_t" @(12.0,8.5,6.5) @(15.0,9.5,9.5) $PAL_IRON_DARK "iron_dark" -seed 23))
    [void]$els.Add((Add-Cube $pk $bmp "side_r_cap_b" @(12.0,0.5,6.5) @(15.0,1.5,9.5) $PAL_IRON_DARK "iron_dark" -seed 24))
    [void]$els.Add((Add-Cube $pk $bmp "side_r_conduit" @(12.0,9.5,7.5) @(13.5,12.5,8.5) $PAL_COPPER "copper" -rot (Make-Rot "z" 22.5 @(12.5,9.5,8.0)) -inflate (-0.008) -seed 25))
    [void]$els.Add((Add-Cube $pk $bmp "side_r_fitting" @(11.0,11.5,7.0) @(13.0,12.5,9.0) $PAL_BRASS "brass" -seed 25))
    # Brass rotary valve handwheel
    [void]$els.Add((Add-Cube $pk $bmp "valve_stem" @(14.5,4.5,7.5) @(15.5,5.5,8.5) $PAL_IRON_DARK "iron_dark" -seed 26))
    [void]$els.Add((Add-Cube $pk $bmp "valve_wheel_a" @(15.5,3.5,6.5) @(16.0,6.5,9.5) $PAL_BRASS "brass" -seed 27))
    [void]$els.Add((Add-Cube $pk $bmp "valve_wheel_b" @(15.5,3.5,6.5) @(16.0,6.5,9.5) $PAL_BRASS "brass" -rot (Make-Rot "x" 45 @(15.75,5.0,8.0)) -inflate (-0.008) -seed 28))

    # Open Ribbed Hydraulic Recoil Piston Cage (Y = 12.0..18.0)
    Add-OctagonY $els $pk $bmp "piston_core_ram" 12.0 17.0 8.0 8.0 5.0 2.0 $PAL_CARBIDE "carbide_vents" -ventsH $true -seed 29
    # 4 heavy guide struts seated cleanly INSIDE both front brass collar and muzzle crown!
    [void]$els.Add((Add-Cube $pk $bmp "cage_strut_fl" @(5.0,12.0,5.0) @(6.0,16.5,6.0) $PAL_IRON_FRAME "iron_frame" -seed 30))
    [void]$els.Add((Add-Cube $pk $bmp "cage_strut_fr" @(10.0,12.0,5.0) @(11.0,16.5,6.0) $PAL_IRON_FRAME "iron_frame" -seed 31))
    [void]$els.Add((Add-Cube $pk $bmp "cage_strut_bl" @(5.0,12.0,10.0) @(6.0,16.5,11.0) $PAL_IRON_FRAME "iron_frame" -seed 32))
    [void]$els.Add((Add-Cube $pk $bmp "cage_strut_br" @(10.0,12.0,10.0) @(11.0,16.5,11.0) $PAL_IRON_FRAME "iron_frame" -seed 33))
    # Stepped Octagonal Muzzle Crown (Steel + Brass Cap)
    Add-OctagonY $els $pk $bmp "muzzle_crown" 16.5 18.0 8.0 8.0 8.0 3.0 $PAL_STEEL_BRIGHT "steel_bright" -seed 34

    # Fierce Tapered Multi-Stage Steel Ramming Spike (Y = 18.0..32.0!)
    # Stage 1: Octagonal heavy tungsten shock collar + 4 angled 22.5-deg armor-piercing gusset fins
    Add-OctagonY $els $pk $bmp "spike_collar" 18.0 20.0 8.0 8.0 5.0 2.0 $PAL_TUNGSTEN "tungsten" -seed 35
    [void]$els.Add((Add-Cube $pk $bmp "spike_fin_l" @(5.0,18.0,7.5) @(6.5,22.5,8.5) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" -22.5 @(6.5,18.0,8.0)) -inflate (-0.008) -seed 36))
    [void]$els.Add((Add-Cube $pk $bmp "spike_fin_r" @(9.5,18.0,7.5) @(11.0,22.5,8.5) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" 22.5 @(9.5,18.0,8.0)) -inflate (-0.008) -seed 37))
    [void]$els.Add((Add-Cube $pk $bmp "spike_fin_n" @(7.5,18.0,5.0) @(8.5,22.5,6.5) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "x" 22.5 @(8.0,18.0,6.5)) -inflate (-0.008) -seed 38))
    [void]$els.Add((Add-Cube $pk $bmp "spike_fin_s" @(7.5,18.0,9.5) @(8.5,22.5,11.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "x" -22.5 @(8.0,18.0,9.5)) -inflate (-0.008) -seed 39))
    # Stage 2: Sleek long octagonal honed steel ram shaft (Y = 20.0..26.0)
    Add-OctagonY $els $pk $bmp "spike_shaft" 20.0 26.0 8.0 8.0 3.0 1.0 $PAL_CARBIDE "carbide" -seed 40
    # Stage 3: Tapered faceted bright-steel spear blade (Y = 26.0..29.5)
    [void]$els.Add((Add-Cube $pk $bmp "spike_taper_a" @(7.0,26.0,7.0) @(9.0,29.5,9.0) $PAL_STEEL_BRIGHT "steel_bright" -seed 41))
    [void]$els.Add((Add-Cube $pk $bmp "spike_taper_b" @(7.0,26.0,7.0) @(9.0,29.5,9.0) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "y" 45 @(8.0,27.5,8.0)) -inflate (-0.008) -seed 42))
    # Stage 4: Razor needle tip (Y = 29.5..32.0)
    [void]$els.Add((Add-Cube $pk $bmp "spike_needle" @(7.5,29.5,7.5) @(8.5,32.0,8.5) $PAL_STEEL_BRIGHT "steel_bright" -seed 43))

    $display = [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(72, 0, 0);    translation = @(0.0, 0.5, 2.5);  scale = @(0.92, 0.92, 0.92) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(72, 180, 0);  translation = @(0.0, 0.5, 2.5);  scale = @(0.92, 0.92, 0.92) }
        firstperson_righthand = [ordered]@{ rotation = @(56, -14, -8); translation = @(1.8, -1.8, -1.8); scale = @(0.68, 0.68, 0.68) }
        firstperson_lefthand  = [ordered]@{ rotation = @(56, 14, 8);   translation = @(1.8, -1.8, -1.8); scale = @(0.68, 0.68, 0.68) }
        gui                   = [ordered]@{ rotation = @(20, 152, -30); translation = @(0.0, -1.4, 0.0); scale = @(0.48, 0.48, 0.48) }
        ground                = [ordered]@{ rotation = @(0, 0, -45);   translation = @(0.0, 2.0, 0.0);  scale = @(0.34, 0.34, 0.34) }
        fixed                 = [ordered]@{ rotation = @(0, 180, -30); translation = @(0.0, -1.5, 0.0); scale = @(0.48, 0.48, 0.48) }
    }
    Save-Atlas $bmp "piston_pilebunker_atlas.png"
    Save-WeaponModel $els "piston_pilebunker" $display
}

# ==============================================================================
# 4. STAR-CLEAVER (Winged Obsidian-Indigo Cosmic Greatsword)
# ==============================================================================
function Build-StarCleaver {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Faceted Gilded Star Pommel cradling Glowing Violet Starlight Gem (Y = -12.0..-8.0)
    [void]$els.Add((Add-Cube $pk $bmp "pommel_gem_a" @(7.0,-12.0,7.0) @(9.0,-10.0,9.0) $PAL_COSMIC_CORE "cosmic_core" -glowCore $true -light 14))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_gem_b" @(7.0,-12.0,7.0) @(9.0,-10.0,9.0) $PAL_COSMIC_CORE "cosmic_core" -rot (Make-Rot "y" 45 @(8.0,-11.0,8.0)) -glowCore $true -light 14 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_star_a" @(6.5,-10.5,6.5) @(9.5,-8.5,9.5) $PAL_GOLD_ORNATE "gold" -seed 2))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_star_b" @(6.5,-10.5,6.5) @(9.5,-8.5,9.5) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "y" 45 @(8.0,-9.5,8.0)) -inflate (-0.008) -seed 3))

    # Ribbed Purple Cosmic Grip (Y = -8.5..-1.5)
    $hiltWrap = Make-CustomFace $pk $bmp 2.0 7.0 {
        param($b,$x,$y,$w,$h)
        Paint-GripWrap $b $x $y $w $h $PAL_HILT_PURPLE 4 51
    } "cleaver_hilt_20x70"
    [void]$els.Add((Add-Cube $pk $bmp "hilt_grip" @(7.0,-8.5,7.0) @(9.0,-1.5,9.0) $PAL_HILT_PURPLE "hilt_purple" -customFaces @{north=$hiltWrap; south=$hiltWrap; east=$hiltWrap; west=$hiltWrap}))
    [void]$els.Add((Add-Cube $pk $bmp "hilt_ferrule" @(6.5,-2.5,6.5) @(9.5,-1.5,9.5) $PAL_GOLD_ORNATE "gold" -seed 4))

    # Sculpted Gilded Winged Crossguard with Proud Glowing Purple Starlight Gem (Y = -2.0..3.0, X = -0.5..16.5)
    [void]$els.Add((Add-Cube $pk $bmp "guard_housing" @(6.0,-1.5,6.5) @(10.0,2.0,9.5) $PAL_GOLD_ORNATE "gold" -seed 5))
    [void]$els.Add((Add-Cube $pk $bmp "guard_inset"   @(6.5,-1.0,6.5) @(9.5,1.5,9.5) $PAL_STAR_DARK "star_dark" -inflate (-0.008) -seed 6))
    # Proud radiant faceted violet-white starlight crossguard gem visible on BOTH front & back!
    [void]$els.Add((Add-Cube $pk $bmp "guard_gem_core" @(7.0,-0.5,6.0) @(9.0,1.5,10.0) $PAL_COSMIC_CORE "cosmic_core" -glowCore $true -light 15))
    [void]$els.Add((Add-Cube $pk $bmp "guard_gem_dia"  @(7.0,-0.5,6.0) @(9.0,1.5,10.0) $PAL_COSMIC_CORE "cosmic_core" -rot (Make-Rot "z" 45 @(8.0,0.5,8.0)) -glowCore $true -light 15 -inflate (-0.008)))

    # Regal Multi-Feathered Gilded Wings (flaring grandly outward at +-22.5 deg!)
    [void]$els.Add((Add-Cube $pk $bmp "wing_l_pinion1" @(-0.5,0.0,7.0) @(6.5,1.5,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 22.5 @(6.5,1.0,8.0)) -seed 7 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_l_pinion2" @(1.0,-1.5,7.5) @(6.5,0.0,8.5) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 22.5 @(6.5,-0.5,8.0)) -seed 8 -inflate (-0.012)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_l_pinion3" @(2.5,-2.5,7.5) @(6.5,-1.0,8.5) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 22.5 @(6.5,-1.5,8.0)) -seed 9 -inflate (-0.016)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_l_curl"    @(2.5,1.0,7.0) @(6.5,2.0,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -22.5 @(6.5,1.5,8.0)) -seed 10 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_r_pinion1" @(9.5,0.0,7.0) @(16.5,1.5,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -22.5 @(9.5,1.0,8.0)) -seed 11 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_r_pinion2" @(9.5,-1.5,7.5) @(15.0,0.0,8.5) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -22.5 @(9.5,-0.5,8.0)) -seed 12 -inflate (-0.012)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_r_pinion3" @(9.5,-2.5,7.5) @(13.5,-1.0,8.5) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -22.5 @(9.5,-1.5,8.0)) -seed 13 -inflate (-0.016)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_r_curl"    @(9.5,1.0,7.0) @(13.5,2.0,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 22.5 @(9.5,1.5,8.0)) -seed 14 -inflate (-0.008)))

    # === WIDE MULTI-TIERED OBSIDIAN-INDIGO BROADSWORD BLADE (X = 4.0..12.0, Y = 2.0..27.5) ===
    # Lower Ricasso & Blade Shoulders (Y = 2.0..7.5)
    $cosmicLowerL = Make-CustomFace $pk $bmp 2.5 5.5 { param($b,$x,$y,$w,$h) Paint-CosmicBlade $b $x $y $w $h 61 } "cleaver_lowL_25x55"
    $cosmicLowerR = Make-CustomFace $pk $bmp 2.5 5.5 { param($b,$x,$y,$w,$h) Paint-CosmicBlade $b $x $y $w $h 67 } "cleaver_lowR_25x55"
    [void]$els.Add((Add-Cube $pk $bmp "blade_low_l" @(4.5,2.0,7.0) @(7.0,7.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$cosmicLowerL; south=$cosmicLowerR}))
    [void]$els.Add((Add-Cube $pk $bmp "blade_low_r" @(9.0,2.0,7.0) @(11.5,7.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$cosmicLowerR; south=$cosmicLowerL}))
    [void]$els.Add((Add-Cube $pk $bmp "blade_edge_low_l" @(4.0,2.5,7.5) @(4.5,7.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 15))
    [void]$els.Add((Add-Cube $pk $bmp "blade_edge_low_r" @(11.5,2.5,7.5) @(12.0,7.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 16))
    # Lower recessed glowing lavender-white fuller core + thin gilded fuller rails
    [void]$els.Add((Add-Cube $pk $bmp "fuller_glow_low" @(7.5,2.0,7.5) @(8.5,7.5,8.5) $PAL_COSMIC_CORE "cosmic_core" -glowCore $true -light 14))
    [void]$els.Add((Add-Cube $pk $bmp "fuller_rail_ll"  @(7.0,2.0,7.0) @(7.5,7.5,9.0) $PAL_GOLD_ORNATE "gold" -light 6 -seed 17))
    [void]$els.Add((Add-Cube $pk $bmp "fuller_rail_lr"  @(8.5,2.0,7.0) @(9.0,7.5,9.0) $PAL_GOLD_ORNATE "gold" -light 6 -seed 18))

    # Central Glowing Starlight Gravity Core Chamber (Y = 7.5..12.5, centered at (8.0, 10.0, 8.0))
    [void]$els.Add((Add-Cube $pk $bmp "core_gem_a" @(7.0,9.0,7.0) @(9.0,11.0,9.0) $PAL_COSMIC_CORE "cosmic_core" -glowCore $true -light 15))
    [void]$els.Add((Add-Cube $pk $bmp "core_gem_b" @(7.0,9.0,7.0) @(9.0,11.0,9.0) $PAL_COSMIC_CORE "cosmic_core" -rot (Make-Rot "z" 45 @(8.0,10.0,8.0)) -glowCore $true -light 15 -inflate (-0.008)))
    # Crisp gilded diamond bezel framing outside the core gem
    [void]$els.Add((Add-Cube $pk $bmp "core_bez_tl" @(5.5,12.0,7.0) @(8.0,12.5,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 45 @(8.0,12.5,8.0)) -light 8 -inflate (-0.008) -seed 19))
    [void]$els.Add((Add-Cube $pk $bmp "core_bez_tr" @(8.0,12.0,7.0) @(10.5,12.5,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -45 @(8.0,12.5,8.0)) -light 8 -inflate (-0.008) -seed 20))
    [void]$els.Add((Add-Cube $pk $bmp "core_bez_bl" @(5.5,7.5,7.0) @(8.0,8.0,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -45 @(8.0,7.5,8.0)) -light 8 -inflate (-0.008) -seed 21))
    [void]$els.Add((Add-Cube $pk $bmp "core_bez_br" @(8.0,7.5,7.0) @(10.5,8.0,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 45 @(8.0,7.5,8.0)) -light 8 -inflate (-0.008) -seed 22))
    # Flanking obsidian-indigo blade walls around the core
    $cosmicFlank = Make-CustomFace $pk $bmp 2.0 5.0 { param($b,$x,$y,$w,$h) Paint-CosmicBlade $b $x $y $w $h 73 } "cleaver_flk_20x50"
    [void]$els.Add((Add-Cube $pk $bmp "core_flank_l" @(4.5,7.5,7.0) @(6.5,12.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$cosmicFlank; south=$cosmicFlank}))
    [void]$els.Add((Add-Cube $pk $bmp "core_flank_r" @(9.5,7.5,7.0) @(11.5,12.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$cosmicFlank; south=$cosmicFlank}))
    [void]$els.Add((Add-Cube $pk $bmp "core_edge_l"  @(4.0,7.5,7.5) @(4.5,12.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 23))
    [void]$els.Add((Add-Cube $pk $bmp "core_edge_r"  @(11.5,7.5,7.5) @(12.0,12.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 24))

    # Main Upper Broadsword Blade with Recessed Glowing Lavender-White Fuller Core (Y = 12.5..27.5)
    $cosmicMainL = Make-CustomFace $pk $bmp 2.5 15.0 { param($b,$x,$y,$w,$h) Paint-CosmicBlade $b $x $y $w $h 89 } "cleaver_mainL_25x150"
    $cosmicMainR = Make-CustomFace $pk $bmp 2.5 15.0 { param($b,$x,$y,$w,$h) Paint-CosmicBlade $b $x $y $w $h 97 } "cleaver_mainR_25x150"
    [void]$els.Add((Add-Cube $pk $bmp "blade_main_l" @(4.5,12.5,7.0) @(7.0,27.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$cosmicMainL; south=$cosmicMainR}))
    [void]$els.Add((Add-Cube $pk $bmp "blade_main_r" @(9.0,12.5,7.0) @(11.5,27.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$cosmicMainR; south=$cosmicMainL}))
    # Sleek honed silver-lavender cutting edges flowing seamlessly into the 45-deg diamond point
    [void]$els.Add((Add-Cube $pk $bmp "blade_edge_l" @(4.0,12.5,7.5) @(4.5,27.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 25))
    [void]$els.Add((Add-Cube $pk $bmp "blade_edge_r" @(11.5,12.5,7.5) @(12.0,27.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 26))
    # Recessed glowing lavender-white fuller core + slim gilded fuller rails
    [void]$els.Add((Add-Cube $pk $bmp "fuller_glow_main" @(7.5,12.5,7.5) @(8.5,27.5,8.5) $PAL_COSMIC_CORE "cosmic_core" -glowCore $true -light 14))
    [void]$els.Add((Add-Cube $pk $bmp "fuller_rail_ml"   @(7.0,12.5,7.0) @(7.5,27.5,9.0) $PAL_GOLD_ORNATE "gold" -light 7 -seed 27))
    [void]$els.Add((Add-Cube $pk $bmp "fuller_rail_mr"   @(8.5,12.5,7.0) @(9.0,27.5,9.0) $PAL_GOLD_ORNATE "gold" -light 7 -seed 28))

    # Crisp Gap-Free 3-Layered 45-Degree Tapered Diamond Greatsword Point (centered at (8.0, 27.5, 8.0) -> apex Y=31.74!)
    [void]$els.Add((Add-Cube $pk $bmp "tip_edge_diamond"   @(5.0,24.5,7.5) @(11.0,30.5,8.5) $PAL_STAR_EDGE "star_edge" -rot (Make-Rot "z" 45 @(8.0,27.5,8.0)) -inflate (-0.008) -seed 29))
    [void]$els.Add((Add-Cube $pk $bmp "tip_core_diamond"   @(5.5,25.0,7.0) @(10.5,30.0,9.0) $PAL_STAR_DARK "star_dark" -rot (Make-Rot "z" 45 @(8.0,27.5,8.0)) -inflate (-0.012) -seed 30))
    [void]$els.Add((Add-Cube $pk $bmp "tip_fuller_diamond" @(7.0,26.5,7.5) @(9.0,28.5,8.5) $PAL_COSMIC_CORE "cosmic_core" -rot (Make-Rot "z" 45 @(8.0,27.5,8.0)) -glowCore $true -light 14 -inflate (-0.004)))

    $display = [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(12, 90, -28); translation = @(0.0, 5.0, 1.5); scale = @(1.20, 1.20, 1.20) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(12, -90, 28); translation = @(0.0, 5.0, 1.5); scale = @(1.20, 1.20, 1.20) }
        firstperson_righthand = [ordered]@{ rotation = @(8, 72, -16);  translation = @(1.6, 1.0, -1.6); scale = @(0.72, 0.72, 0.72) }
        firstperson_lefthand  = [ordered]@{ rotation = @(8, -72, 16);  translation = @(1.6, 1.0, -1.6); scale = @(0.72, 0.72, 0.72) }
        gui                   = [ordered]@{ rotation = @(14, 158, -36); translation = @(-0.2, -1.5, 0.0); scale = @(0.40, 0.40, 0.40) }
        ground                = [ordered]@{ rotation = @(0, 0, -45);   translation = @(0.0, 2.5, 0.0); scale = @(0.30, 0.30, 0.30) }
        fixed                 = [ordered]@{ rotation = @(0, 180, -35); translation = @(0.0, -1.6, 0.0); scale = @(0.42, 0.42, 0.42) }
    }
    Save-Atlas $bmp "star_cleaver_atlas.png"
    Save-WeaponModel $els "star_cleaver" $display
}

# ==============================================================================
# 5. TECTONIC SAW-AXE (Convex Crescent Tungsten-Carbide Chainsaw-Greataxe)
# ==============================================================================
function Build-TectonicSawAxe {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Sturdy Chamfered Pommel, Ribbed Throttle Grip & Protective Knuckle-Guard (Y = -11.5..2.0)
    [void]$els.Add((Add-Cube $pk $bmp "pommel_end_brass" @(7.0,-11.5,7.0) @(9.0,-11.0,9.0) $PAL_BRASS "brass" -seed 2))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_block" @(6.5,-11.0,6.5) @(9.5,-9.0,9.5) $PAL_TUNGSTEN "tungsten" -seed 3 -aoTop $true))
    $sawGrip = Make-CustomFace $pk $bmp 2.0 10.5 {
        param($b,$x,$y,$w,$h)
        Paint-GripWrap $b $x $y $w $h $PAL_LEATHER 4 77
    } "saw_grip_20x105"
    [void]$els.Add((Add-Cube $pk $bmp "grip_handle" @(7.0,-9.0,7.0) @(9.0,1.5,9.0) $PAL_LEATHER "leather" -customFaces @{north=$sawGrip; south=$sawGrip; east=$sawGrip; west=$sawGrip}))
    # Industrial throttle trigger & knuckle guard bar on +X side
    [void]$els.Add((Add-Cube $pk $bmp "guard_bar_bot" @(9.5,-10.5,7.5) @(11.5,-9.5,8.5) $PAL_CARBIDE "carbide" -seed 4))
    [void]$els.Add((Add-Cube $pk $bmp "guard_bar_mid" @(10.5,-9.5,7.5) @(11.5,1.0,8.5) $PAL_CARBIDE "carbide" -seed 5))
    [void]$els.Add((Add-Cube $pk $bmp "guard_bar_top" @(9.0,0.5,7.5) @(11.5,1.5,8.5) $PAL_CARBIDE "carbide" -seed 6))
    [void]$els.Add((Add-Cube $pk $bmp "throttle_trigger" @(9.0,-2.0,7.5) @(10.0,-0.5,8.5) $PAL_BRASS "brass" -rot (Make-Rot "z" -22.5 @(9.0,-0.5,8.0)) -inflate (-0.008) -seed 7))

    # Heavy Tungsten-Carbide Mechanical Motor Spine & Upper Drive Head (Y = 1.5..27.0)
    [void]$els.Add((Add-Cube $pk $bmp "spine_lower" @(6.5,1.5,6.5) @(9.5,10.5,9.5) $PAL_TUNGSTEN "tungsten" -seed 8 -panelSeam $true))
    [void]$els.Add((Add-Cube $pk $bmp "spine_vents" @(6.0,10.5,6.0) @(9.5,17.5,10.0) $PAL_IRON_FRAME "iron_frame" -ventsH $true -seed 9))
    [void]$els.Add((Add-Cube $pk $bmp "motor_head"  @(5.5,17.5,6.0) @(10.5,25.0,10.0) $PAL_TUNGSTEN "tungsten" -seed 10 -panelSeam $true))
    [void]$els.Add((Add-Cube $pk $bmp "motor_crown" @(6.5,25.0,6.5) @(9.5,26.5,9.5) $PAL_CARBIDE "carbide" -seed 11))
    # Bronze structural drive strut linking lower spine to saw mount
    [void]$els.Add((Add-Cube $pk $bmp "bronze_brace" @(9.0,10.0,6.5) @(10.5,18.0,9.5) $PAL_RUST_BRONZE "rust_bronze" -seed 12))

    # Exposed Steel Mechanical Drive Gear peeking cleanly behind the crescent saw mount!
    [void]$els.Add((Add-Cube $pk $bmp "gear_a" @(9.5,13.5,7.5) @(13.5,17.5,8.5) $PAL_STEEL_BRIGHT "steel_bright" -seed 13))
    [void]$els.Add((Add-Cube $pk $bmp "gear_b" @(9.5,13.5,7.5) @(13.5,17.5,8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 45 @(11.5,15.5,8.0)) -inflate (-0.008) -seed 14))
    [void]$els.Add((Add-Cube $pk $bmp "gear_hub" @(11.0,15.0,7.0) @(12.0,16.0,9.0) $PAL_BRASS "brass" -seed 15))

    # Visible Octagonal Amber Glass Oil-Tank Reservoir + Brass Fuel Line (snugly mounted at -X!)
    $oilGlassFace = Make-CustomFace $pk $bmp 3.0 5.5 {
        param($b,$x,$y,$w,$h)
        Paint-AmberOilGlass $b $x $y $w $h
    } "saw_oil_glass_30x55"
    $oilNarrowFace = Make-CustomFace $pk $bmp 1.0 5.5 {
        param($b,$x,$y,$w,$h)
        Paint-AmberOilGlass $b $x $y $w $h
    } "saw_oil_glass_10x55"
    Add-OctagonY $els $pk $bmp "oil_cap_bot" 4.0 5.0 4.0 8.0 3.0 1.0 $PAL_IRON_DARK "iron_dark" -seed 16
    Add-OctagonY $els $pk $bmp "oil_glass"   5.0 10.5 4.0 8.0 3.0 1.0 $PAL_OIL_AMBER "oil_amber" -light 14 -glowCore $true -customFaces @{north=$oilGlassFace; south=$oilGlassFace; east=$oilNarrowFace; west=$oilNarrowFace}
    Add-OctagonY $els $pk $bmp "oil_cap_top" 10.5 11.5 4.0 8.0 3.0 1.0 $PAL_IRON_DARK "iron_dark" -seed 17
    # Clean proud octagonal oil-tank clamping collar + mounting arm (wraps cleanly outside the glass with zero clipping!)
    Add-OctagonY $els $pk $bmp "oil_clamp_ring" 7.0 8.0 4.0 8.0 4.0 2.0 $PAL_CARBIDE "carbide" -seed 18
    [void]$els.Add((Add-Cube $pk $bmp "oil_clamp_arm" @(5.0,7.0,7.0) @(6.5,8.0,9.0) $PAL_IRON_DARK "iron_dark" -seed 18))
    # Brass fuel line routing cleanly up into the motor spine
    [void]$els.Add((Add-Cube $pk $bmp "fuel_line_v" @(3.5,11.5,7.5) @(4.5,14.0,8.5) $PAL_BRASS "brass" -seed 19))
    [void]$els.Add((Add-Cube $pk $bmp "fuel_line_h" @(4.5,13.0,7.5) @(6.5,14.0,8.5) $PAL_BRASS "brass" -seed 20))

    # Perforated Copper Exhaust Muffler & Tapered Curved Tungsten Back-Beak (-X upper, matches 16x16 & concept!)
    $mufflerFace = Make-CustomFace $pk $bmp 2.0 5.5 {
        param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_COPPER -seed 31 -softBevel $true
        $hole = HexColor "#26150e"
        for ($j = 1; $j -lt ($h - 1); $j += 2) {
            Set-Px $b ($x + 1) ($y + $j) $hole
            if ($w -gt 3) { Set-Px $b ($x + $w - 2) ($y + $j) $hole }
        }
    } "saw_muffler_20x55"
    [void]$els.Add((Add-Cube $pk $bmp "exhaust_elbow"   @(3.5,18.0,7.0) @(5.5,19.5,9.0) $PAL_COPPER "copper" -seed 21))
    [void]$els.Add((Add-Cube $pk $bmp "exhaust_muffler" @(3.0,19.5,7.0) @(5.0,25.0,9.0) $PAL_COPPER "copper" -customFaces @{north=$mufflerFace; south=$mufflerFace; west=$mufflerFace; east=$mufflerFace}))
    # Swept tapered rear tungsten axe-beak crowning the motor head (-22.5 sweeps back-and-up!)
    [void]$els.Add((Add-Cube $pk $bmp "back_beak_base" @(2.5,24.5,7.0) @(6.5,26.5,9.0) $PAL_CARBIDE "carbide" -rot (Make-Rot "z" -22.5 @(6.5,25.5,8.0)) -inflate (-0.008) -seed 22))
    [void]$els.Add((Add-Cube $pk $bmp "back_beak_tip"  @(1.0,25.5,7.5) @(3.0,26.5,8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" -22.5 @(6.5,25.5,8.0)) -inflate (-0.012) -seed 23))

    # === WIDE CONVEX CRESCENT TUNGSTEN-CARBIDE CHAINSAW-GREATAXE BLADE (+X side!) ===
    # Heavy Copper/Bronze Blade Clamp Yoke
    [void]$els.Add((Add-Cube $pk $bmp "blade_yoke" @(10.0,19.5,6.5) @(12.5,23.5,9.5) $PAL_COPPER "copper" -seed 24))
    [void]$els.Add((Add-Cube $pk $bmp "blade_yoke_bot" @(10.0,11.0,7.0) @(12.0,13.0,9.0) $PAL_IRON_DARK "iron_dark" -seed 25))

    # Seamless Convex Crescent Saw-Bar Core:
    # Mid vertical + Upper (+22.5 curves INWARD over top!) + Lower (-22.5 curves INWARD at beard!)
    [void]$els.Add((Add-Cube $pk $bmp "saw_bar_mid" @(12.0,12.5,7.0) @(16.5,21.0,9.0) $PAL_CARBIDE "carbide" -seed 26))
    [void]$els.Add((Add-Cube $pk $bmp "saw_bar_up"  @(11.5,19.5,7.0) @(16.5,25.5,9.0) $PAL_CARBIDE "carbide" -rot (Make-Rot "z" 22.5 @(14.0,20.5,8.0)) -inflate (-0.008) -seed 27))
    [void]$els.Add((Add-Cube $pk $bmp "saw_bar_bot" @(11.5,8.0,7.0) @(16.5,14.0,9.0) $PAL_CARBIDE "carbide" -rot (Make-Rot "z" -22.5 @(14.0,13.0,8.0)) -inflate (-0.008) -seed 28))

    # Dark Recessed Chain-Guide Track hugging the entire convex crescent perimeter
    [void]$els.Add((Add-Cube $pk $bmp "chain_mid" @(16.5,12.5,7.5) @(17.0,21.0,8.5) $PAL_IRON_DARK "iron_dark" -seed 29))
    [void]$els.Add((Add-Cube $pk $bmp "chain_up"  @(16.5,20.0,7.5) @(17.0,25.5,8.5) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" 22.5 @(14.0,20.5,8.0)) -inflate (-0.008) -seed 30))
    [void]$els.Add((Add-Cube $pk $bmp "chain_top" @(11.5,25.5,7.5) @(17.0,26.0,8.5) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" 22.5 @(14.0,20.5,8.0)) -inflate (-0.012) -seed 31))
    [void]$els.Add((Add-Cube $pk $bmp "chain_bot" @(16.5,8.0,7.5) @(17.0,13.5,8.5) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" -22.5 @(14.0,13.0,8.0)) -inflate (-0.008) -seed 32))
    [void]$els.Add((Add-Cube $pk $bmp "chain_end" @(11.5,7.5,7.5) @(17.0,8.0,8.5) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" -22.5 @(14.0,13.0,8.0)) -inflate (-0.012) -seed 33))

    # Continuous Perimeter of Razor-Sharp 45-Deg Serrated Steel Sawteeth welded cleanly onto the curved chain track!
    $tIdx = 0
    # Middle vertical cutting edge (Y = 12.5..20.5)
    foreach ($ty in @(12.5, 14.5, 16.5, 18.5, 20.5)) {
        $tIdx++
        [void]$els.Add((Add-Cube $pk $bmp "tooth_mid_$tIdx" @(16.5,$ty,7.5) @(17.5,($ty+1.0),8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 45 @(16.5,($ty+0.5),8.0)) -inflate (-0.008) -seed (40+$tIdx)))
    }
    # Upper convex arc & nose sharp 45-deg teeth (exact world-space centers along rotated chain_up & chain_top!)
    foreach ($pt in @(@(16.0,22.5), @(15.5,24.5), @(14.5,26.0), @(12.5,25.5), @(10.5,25.0))) {
        $tIdx++
        $cx = $pt[0]; $cy = $pt[1]
        [void]$els.Add((Add-Cube $pk $bmp "tooth_arc_u_$tIdx" @(($cx-0.5),($cy-0.5),7.5) @(($cx+0.5),($cy+0.5),8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 45 @($cx,$cy,8.0)) -inflate (-0.012) -seed (50+$tIdx)))
    }
    # Lower convex beard arc sharp 45-deg teeth (exact world-space centers along rotated chain_bot & chain_end!)
    foreach ($pt in @(@(16.0,11.0), @(15.5,9.0), @(14.5,7.5), @(12.5,8.0), @(10.5,8.5))) {
        $tIdx++
        $cx = $pt[0]; $cy = $pt[1]
        [void]$els.Add((Add-Cube $pk $bmp "tooth_arc_d_$tIdx" @(($cx-0.5),($cy-0.5),7.5) @(($cx+0.5),($cy+0.5),8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 45 @($cx,$cy,8.0)) -inflate (-0.012) -seed (65+$tIdx)))
    }

    $display = [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(14, 90, -24); translation = @(0.0, 5.0, 1.5); scale = @(1.18, 1.18, 1.18) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(14, -90, 24); translation = @(0.0, 5.0, 1.5); scale = @(1.18, 1.18, 1.18) }
        firstperson_righthand = [ordered]@{ rotation = @(8, 76, -14);  translation = @(1.6, 1.0, -1.6); scale = @(0.72, 0.72, 0.72) }
        firstperson_lefthand  = [ordered]@{ rotation = @(8, -76, 14);  translation = @(1.6, 1.0, -1.6); scale = @(0.72, 0.72, 0.72) }
        gui                   = [ordered]@{ rotation = @(18, 152, -32); translation = @(-0.3, -1.5, 0.0); scale = @(0.42, 0.42, 0.42) }
        ground                = [ordered]@{ rotation = @(0, 0, -45);   translation = @(0.0, 2.5, 0.0); scale = @(0.32, 0.32, 0.32) }
        fixed                 = [ordered]@{ rotation = @(0, 180, -35); translation = @(0.0, -1.6, 0.0); scale = @(0.44, 0.44, 0.44) }
    }
    Save-Atlas $bmp "tectonic_saw_axe_atlas.png"
    Save-WeaponModel $els "tectonic_saw_axe" $display
}

Write-Host "Building Hero-Tier 3D Remodels of 5 Oversized Heavy Weapons..." -ForegroundColor Cyan
Build-SlagBreakerMaul
Build-GlacierPike
Build-PistonPilebunker
Build-StarCleaver
Build-TectonicSawAxe
Write-Host "ALL 5 HEAVY WEAPON MODELS BUILT & AUDITED CLEAN!" -ForegroundColor Green
