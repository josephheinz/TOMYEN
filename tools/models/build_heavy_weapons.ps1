# ==============================================================================
# Build Script: Backlog #3 - 5 Oversized Monster Hunter Heavy Weapons
#   1. slag_breaker_maul   (Magmasteel Furnace Warhammer)
#   2. glacier_pike        (Froststeel Cryo-Thruster Crystal Halberd)
#   3. piston_pilebunker   (Steel/Copper Pneumatic Hydraulic Spike Ram)
#   4. star_cleaver        (Star Steel Cosmic Split-Blade Greatsword)
#   5. tectonic_saw_axe    (Tungsten Carbide + Oil Industrial Chainsaw-Greataxe)
#
# Strict 2.000 px/voxel (128x128 atlases, 0.5-voxel dimensions, 0 mixels)
# Valid Minecraft rotations ONLY: {-45, -22.5, 0, 22.5, 45}
# All element coordinates strictly within [-16, 32]
# Audit-Model 0 violations enforced on ALL 5 model JSONs!
# ==============================================================================
$ErrorActionPreference = "Stop"

$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $repoRoot "tools\jappa_3d_helpers.ps1")

$texDir = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\item"
$modDir = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\item"
$itmDir = Join-Path $repoRoot "src\main\resources\assets\tomyen\items"
New-Item -ItemType Directory -Force -Path $texDir | Out-Null
New-Item -ItemType Directory -Force -Path $modDir | Out-Null
New-Item -ItemType Directory -Force -Path $itmDir | Out-Null

# ==============================================================================
# Custom Jappa Material Palettes (5-tone hue-shifted ramps)
# ==============================================================================
$PAL_CHARRED     = @("#1b1a20", "#292630", "#3b3744", "#504b5c", "#696378")
$PAL_MOLTEN      = @("#8a1e0a", "#c73d0c", "#f27816", "#ffc233", "#fff7b8")
$PAL_GOLD_ORNATE = @("#6b4712", "#9e6d1c", "#d19b2e", "#f0c854", "#fff09e")
$PAL_LEATHER     = @("#301e14", "#4a2e1d", "#664028", "#825537", "#9e6d4a")
$PAL_ICE_DEEP    = @("#24527a", "#387ca6", "#5eb0d9", "#9be0fa", "#e3f9ff")
$PAL_ICE_BRIGHT  = @("#458ab8", "#6ec2eb", "#a1e3fc", "#d4f5ff", "#ffffff")
$PAL_FROST_WRAP  = @("#4a5e70", "#6c8499", "#96b1c7", "#c4d9eb", "#edf6ff")
$PAL_STAR_DARK   = @("#151226", "#231d40", "#342c5e", "#4e4485", "#7267ad")
$PAL_STAR_EDGE   = @("#4d5370", "#6d7599", "#939dc2", "#bcc6e8", "#e8eeff")
$PAL_COSMIC_CORE = @("#581c87", "#8b2fc9", "#c759ff", "#f2a6ff", "#ffffff")
$PAL_HILT_PURPLE = @("#221636", "#362354", "#4d3375", "#694999", "#8d6cc2")
$PAL_TUNGSTEN    = @("#252930", "#383e47", "#4e5663", "#697382", "#8a95a6")
$PAL_CARBIDE     = @("#3b414a", "#545d69", "#727d8c", "#95a1b3", "#bec9d9")
$PAL_OIL_AMBER   = @("#7a3706", "#b55a0b", "#e68a19", "#ffc038", "#fff099")
$PAL_RUST_BRONZE = @("#4d2c1e", "#70422b", "#965b3c", "#ba7750", "#d9986e")

# ==============================================================================
# Shelf Packer & Shared Builders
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
        }
    }
}

function Save-WeaponModel($elements, [string]$id, $display) {
    $atlasRef = "tomyen:item/${id}_atlas"
    Assert-CoordBounds $elements $id
    $m = [ordered]@{
        credit       = "TOMYEN Heavy Weapon ($id) - 2.000 px/voxel Jappa 3D"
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

    # Item definition JSON (MC 26.3 / 1.21.4+ assets/tomyen/items/<id>.json)
    $itemDef = [ordered]@{
        model = [ordered]@{
            type  = "minecraft:model"
            model = "tomyen:item/$id"
        }
    }
    Save-Utf8NoBom (Join-Path $itmDir "$id.json") ($itemDef | ConvertTo-Json -Depth 6)
}

# Add a cube with strict 0.5-voxel nominal dimensions and cached Jappa faces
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

# Diagonal wrapped grip painter (leather / frosted cloth / purple cord)
function Paint-GripWrap($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$period = 5, [int]$seed = 7) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $band = ($i + $j) % $period
            $val = if ($band -eq 0) { 0.4 } elseif ($band -eq 1) { 3.4 } elseif ($band -eq ($period - 1)) { 1.2 } else { 2.3 }
            $val += ((SmoothHash $i $j $seed) - 0.5) * 0.45
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# Charred magmasteel block with clean contiguous glowing molten fissures
function Paint-MagmaCracked($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 11) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $PAL_CHARRED -seed $seed -softBevel $true -diagSheen $false
    $mHot  = HexColor "#fff0a6"
    $mMid  = HexColor "#f58a1f"
    $mDark = HexColor "#b8360c"
    # Carve 2-3 clean contiguous jagged glowing lava veins (no scattered dot noise)
    $y1 = [int]($rh * 0.28)
    for ($i = 1; $i -lt ($rw - 1); $i++) {
        $off = [int]([Math]::Round([Math]::Sin($i * 0.65 + $seed) * 1.1))
        $yy = $y1 + $off
        if ($yy -ge 1 -and $yy -lt ($rh - 1)) {
            $col = if ((($i + $seed) % 4) -eq 0) { $mHot } else { $mMid }
            Set-Px $bmp ($rx + $i) ($ry + $yy) $col
            if ($yy + 1 -lt ($rh - 1)) { Set-Px $bmp ($rx + $i) ($ry + $yy + 1) $mDark }
        }
    }
    $y2 = [int]($rh * 0.68)
    for ($i = 1; $i -lt ($rw - 1); $i++) {
        if ($i -gt ($rw * 0.15) -and $i -lt ($rw * 0.88)) {
            $off = [int]([Math]::Round([Math]::Cos($i * 0.75 + $seed * 2) * 1.2))
            $yy = $y2 + $off
            if ($yy -ge 1 -and $yy -lt ($rh - 1)) {
                $col = if ((($i + $seed) % 5) -eq 1) { $mHot } else { $mMid }
                Set-Px $bmp ($rx + $i) ($ry + $yy) $col
                if ($yy - 1 -ge 1) { Set-Px $bmp ($rx + $i) ($ry + $yy - 1) $mDark }
            }
        }
    }
}

# Cosmic starry blade texture (deep indigo with crisp golden pixel stars & soft nebula gradient)
function Paint-StarBlade($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 19) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $PAL_STAR_DARK -seed $seed -softBevel $true -diagSheen $true
    $starHi  = HexColor "#fff7c2"
    $starMid = HexColor "#f0c24d"
    $nebSoft = HexColor "#493178"
    for ($j = 1; $j -lt ($rh - 1); $j++) {
        for ($i = 1; $i -lt ($rw - 1); $i++) {
            $nb = SmoothHash $i $j ($seed + 43)
            if ($nb -gt 0.72) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $nebSoft
            }
        }
    }
    # Crisp hand-spaced golden constellation sparkles
    for ($j = 2; $j -lt ($rh - 2); $j += 4) {
        for ($i = 1; $i -lt ($rw - 1); $i += 3) {
            $h = Hash2D $i $j ($seed + 101)
            if ($h -gt 0.62) {
                $sx = $rx + $i
                $sy = $ry + $j + ([int]($h * 10) % 2)
                if ($sy -lt ($ry + $rh - 1)) {
                    Set-Px $bmp $sx $sy $(if ($h -gt 0.82) { $starHi } else { $starMid })
                }
            }
        }
    }
}

# ==============================================================================
# 1. SLAG-BREAKER MAUL (Magmasteel Furnace Warhammer)
# ==============================================================================
function Build-SlagBreakerMaul {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Pommel gem & heavy forged pommel block (Y = -10..-6.5)
    [void]$els.Add((Add-Cube $pk $bmp "pommel_ember" @(7.5,-10.0,7.5) @(8.5,-9.5,8.5) $PAL_MOLTEN "molten" -glowCore $true -light 14))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_cap" @(6.5,-9.5,6.5) @(9.5,-7.0,9.5) $PAL_IRON_DARK "iron_dark" -seed 2 -aoTop $true))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_ring" @(7.0,-7.0,7.0) @(9.0,-6.0,9.0) $PAL_BRASS "brass" -seed 3))

    # Long dark forged handle + diagonal leather wrap sleeve (Y = -6.0..14.0)
    $wrapFace = Make-CustomFace $pk $bmp 2.5 10.0 {
        param($b,$x,$y,$w,$h)
        Paint-GripWrap $b $x $y $w $h $PAL_LEATHER 5 17
    } "maul_grip_25x100"
    $wrapFaces = @{ north=$wrapFace; south=$wrapFace; east=$wrapFace; west=$wrapFace }
    [void]$els.Add((Add-Cube $pk $bmp "grip_wrap" @(6.75,-5.5,6.75) @(9.25,4.5,9.25) $PAL_LEATHER "leather" -customFaces $wrapFaces -seed 4))
    [void]$els.Add((Add-Cube $pk $bmp "haft_upper" @(7.0,4.5,7.0) @(9.0,13.0,9.0) $PAL_CHARRED "charred" -seed 5 -aoTop $true))

    # Brass neck collar & stepped head seat (Y = 12.5..15.5)
    [void]$els.Add((Add-Cube $pk $bmp "neck_collar_brass" @(6.0,12.5,6.0) @(10.0,14.0,10.0) $PAL_BRASS "brass" -seed 6))
    [void]$els.Add((Add-Cube $pk $bmp "neck_seat_iron" @(5.5,14.0,5.5) @(10.5,15.5,10.5) $PAL_IRON_DARK "iron_dark" -seed 7))

    # Central Furnace Core (Y = 15.5..28.0, X = 4.5..11.5, Z = 3.5..12.5)
    [void]$els.Add((Add-Cube $pk $bmp "furnace_bottom" @(4.5,15.5,3.5) @(11.5,18.0,12.5) $PAL_CHARRED "charred" -seed 8 -aoBottom $true))
    [void]$els.Add((Add-Cube $pk $bmp "furnace_top" @(4.5,25.0,3.5) @(11.5,28.0,12.5) $PAL_CHARRED "charred" -seed 9))

    # Glowing molten furnace firebox core (recessed behind grate bars!)
    $glowFace = Make-CustomFace $pk $bmp 5.0 7.0 {
        param($b,$x,$y,$w,$h)
        Paint-GlowCore $b $x $y $w $h $PAL_MOLTEN
    } "maul_furnace_core"
    [void]$els.Add((Add-Cube $pk $bmp "furnace_magma_core" @(5.5,18.0,4.0) @(10.5,25.0,12.0) $PAL_MOLTEN "molten" -glowCore $true -light 15 -customFaces @{north=$glowFace; south=$glowFace}))

    # Vertical iron furnace grate bars on North (-Z) and South (+Z) -> creates 3 glowing molten slots!
    foreach ($gx in @(5.0, 6.75, 8.75, 10.5)) {
        [void]$els.Add((Add-Cube $pk $bmp "grate_n_$gx" @($gx,18.0,3.5) @(($gx+0.5),25.0,4.0) $PAL_IRON_DARK "iron_dark" -seed 10))
        [void]$els.Add((Add-Cube $pk $bmp "grate_s_$gx" @($gx,18.0,12.0) @(($gx+0.5),25.0,12.5) $PAL_IRON_DARK "iron_dark" -seed 10))
    }
    # Horizontal furnace lip trim above/below grate
    [void]$els.Add((Add-Cube $pk $bmp "grate_frame_n_bot" @(5.0,17.5,3.0) @(11.0,18.5,4.0) $PAL_IRON_FRAME "iron_frame" -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "grate_frame_n_top" @(5.0,24.5,3.0) @(11.0,25.5,4.0) $PAL_IRON_FRAME "iron_frame" -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "grate_frame_s_bot" @(5.0,17.5,12.0) @(11.0,18.5,13.0) $PAL_IRON_FRAME "iron_frame" -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "grate_frame_s_top" @(5.0,24.5,12.0) @(11.0,25.5,13.0) $PAL_IRON_FRAME "iron_frame" -seed 12))

    # Twin Massive Brass Vertical Straps wrapping the head (X = 3.5..5.0 and X = 11.0..12.5)
    [void]$els.Add((Add-Cube $pk $bmp "brass_strap_left"  @(3.5,15.0,3.0) @(5.0,28.5,13.0) $PAL_BRASS "brass" -seed 13 -panelSeam $false))
    [void]$els.Add((Add-Cube $pk $bmp "brass_strap_right" @(11.0,15.0,3.0) @(12.5,28.5,13.0) $PAL_BRASS "brass" -seed 14 -panelSeam $false))

    # Left & Right Heavy Cracked-Magma Hammer Blocks (X = 0.0..3.5 and X = 12.5..16.0)
    $crackedSide = Make-CustomFace $pk $bmp 3.5 12.5 {
        param($b,$x,$y,$w,$h)
        Paint-MagmaCracked $b $x $y $w $h 21
    } "maul_cracked_35x125"
    $crackedTop = Make-CustomFace $pk $bmp 3.5 9.0 {
        param($b,$x,$y,$w,$h)
        Paint-MagmaCracked $b $x $y $w $h 29
    } "maul_cracked_35x90"
    $crackedEnd = Make-CustomFace $pk $bmp 9.0 12.5 {
        param($b,$x,$y,$w,$h)
        Paint-MagmaCracked $b $x $y $w $h 37
    } "maul_cracked_90x125"
    $blkFaces = @{ north=$crackedSide; south=$crackedSide; up=$crackedTop; down=$crackedTop; west=$crackedEnd; east=$crackedEnd }
    [void]$els.Add((Add-Cube $pk $bmp "head_block_left"  @(0.0,15.5,3.5) @(3.5,28.0,12.5) $PAL_CHARRED "charred" -customFaces $blkFaces -light 5))
    [void]$els.Add((Add-Cube $pk $bmp "head_block_right" @(12.5,15.5,3.5) @(16.0,28.0,12.5) $PAL_CHARRED "charred" -customFaces $blkFaces -light 5))

    # Raised Forged Striking Faces (Left -X and Right +X) with beveled chamfers
    $strikeEnd = Make-CustomFace $pk $bmp 7.0 10.5 {
        param($b,$x,$y,$w,$h)
        Paint-MagmaCracked $b $x $y $w $h 45
    } "maul_strike_70x105"
    [void]$els.Add((Add-Cube $pk $bmp "strike_plate_left"  @(-1.0,16.5,4.5) @(0.0,27.0,11.5) $PAL_IRON_DARK "iron_dark" -customFaces @{west=$strikeEnd} -light 4))
    [void]$els.Add((Add-Cube $pk $bmp "strike_plate_right" @(16.0,16.5,4.5) @(17.0,27.0,11.5) $PAL_IRON_DARK "iron_dark" -customFaces @{east=$strikeEnd} -light 4))

    # Sculpted 22.5-degree heavy iron corner gussets framing top & bottom edges of the head
    [void]$els.Add((Add-Cube $pk $bmp "chamfer_l_top" @(0.5,27.0,4.0) @(3.5,28.5,12.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" 22.5 @(3.5,28.0,8.0)) -inflate (-0.008) -seed 15))
    [void]$els.Add((Add-Cube $pk $bmp "chamfer_r_top" @(12.5,27.0,4.0) @(15.5,28.5,12.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" -22.5 @(12.5,28.0,8.0)) -inflate (-0.008) -seed 16))
    [void]$els.Add((Add-Cube $pk $bmp "chamfer_l_bot" @(0.5,15.0,4.0) @(3.5,16.5,12.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" -22.5 @(3.5,15.5,8.0)) -inflate (-0.008) -seed 17))
    [void]$els.Add((Add-Cube $pk $bmp "chamfer_r_bot" @(12.5,15.0,4.0) @(15.5,16.5,12.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" 22.5 @(12.5,15.5,8.0)) -inflate (-0.008) -seed 18))

    # Top Chimney Vent Cap (Y = 28.0..30.5)
    [void]$els.Add((Add-Cube $pk $bmp "chimney_base" @(5.5,28.0,5.5) @(10.5,29.5,10.5) $PAL_IRON_DARK "iron_dark" -seed 19))
    [void]$els.Add((Add-Cube $pk $bmp "chimney_cap"  @(6.5,29.5,6.5) @(9.5,30.5,9.5) $PAL_IRON_FRAME "iron_frame" -seed 20))
    [void]$els.Add((Add-Cube $pk $bmp "chimney_glow" @(7.0,30.0,7.0) @(9.0,30.5,9.0) $PAL_MOLTEN "molten" -glowCore $true -light 14 -inflate (-0.008)))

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
# 2. GLACIER PIKE (Froststeel Cryo-Thruster Crystal Halberd)
# ==============================================================================
function Build-GlacierPike {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Icy Crystal Pommel Spike (Y = -12.0..-6.5)
    [void]$els.Add((Add-Cube $pk $bmp "pommel_tip" @(7.5,-12.0,7.5) @(8.5,-10.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 10))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_crystal" @(7.0,-10.0,7.0) @(9.0,-7.5,9.0) $PAL_ICE_DEEP "ice_deep" -rot (Make-Rot "y" 45 @(8.0,-8.75,8.0)) -light 8 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_ferrule" @(7.0,-7.5,7.0) @(9.0,-6.5,9.0) $PAL_STEEL_BRIGHT "steel_bright" -seed 2))

    # Long Frosted Wrapped Polearm Shaft (Y = -6.5..17.0)
    $frostWrap = Make-CustomFace $pk $bmp 1.5 14.0 {
        param($b,$x,$y,$w,$h)
        Paint-GripWrap $b $x $y $w $h $PAL_FROST_WRAP 6 33
    } "pike_shaft_wrap"
    [void]$els.Add((Add-Cube $pk $bmp "shaft_lower" @(7.25,-6.5,7.25) @(8.75,7.5,8.75) $PAL_FROST_WRAP "frost_wrap" -customFaces @{north=$frostWrap; south=$frostWrap; east=$frostWrap; west=$frostWrap}))
    [void]$els.Add((Add-Cube $pk $bmp "shaft_upper" @(7.25,7.5,7.25) @(8.75,17.0,8.75) $PAL_SLATE_ARMOR "slate" -seed 4))
    [void]$els.Add((Add-Cube $pk $bmp "shaft_collar_mid" @(6.75,7.0,6.75) @(9.25,8.5,9.25) $PAL_STEEL_BRIGHT "steel_bright" -seed 5))
    [void]$els.Add((Add-Cube $pk $bmp "shaft_collar_top" @(6.75,15.5,6.75) @(9.25,17.0,9.25) $PAL_BRASS "brass" -seed 6))

    # Central Brass Halberd Head Mount & Glowing Cryo Gem (Y = 17.0..22.5)
    [void]$els.Add((Add-Cube $pk $bmp "head_brass_core" @(6.5,17.0,6.75) @(9.5,22.5,9.25) $PAL_GOLD_ORNATE "gold" -seed 7))
    [void]$els.Add((Add-Cube $pk $bmp "head_gem_n" @(7.25,18.5,6.25) @(8.75,21.0,6.75) $PAL_ICE_BRIGHT "ice_bright" -glowCore $true -light 14))
    [void]$els.Add((Add-Cube $pk $bmp "head_gem_s" @(7.25,18.5,9.25) @(8.75,21.0,9.75) $PAL_ICE_BRIGHT "ice_bright" -glowCore $true -light 14))

    # Twin Angled Brass Cryo-Thrusters on Upper Rear (-X, angled down-and-back at +45 deg around Z!)
    # Upper thruster pod
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_mount" @(5.0,14.5,7.25) @(7.5,15.5,8.75) $PAL_IRON_FRAME "iron_frame" -seed 8))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_body"  @(3.0,13.0,7.0) @(6.5,15.0,9.0) $PAL_BRASS "brass" -rot (Make-Rot "z" 22.5 @(6.5,14.0,8.0)) -seed 9))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_band"  @(4.5,12.75,6.75) @(5.5,15.25,9.25) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" 22.5 @(6.5,14.0,8.0)) -inflate (-0.008) -seed 10))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_u_nozzle" @(2.0,13.25,7.25) @(3.0,14.75,8.75) $PAL_CYAN_GLOW "cyan_glow" -rot (Make-Rot "z" 22.5 @(6.5,14.0,8.0)) -glowCore $true -light 14))
    # Lower thruster pod
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_mount" @(5.0,11.5,7.25) @(7.5,12.5,8.75) $PAL_IRON_FRAME "iron_frame" -seed 11))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_body"  @(3.0,10.0,7.0) @(6.5,12.0,9.0) $PAL_BRASS "brass" -rot (Make-Rot "z" 22.5 @(6.5,11.0,8.0)) -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_band"  @(4.5,9.75,6.75) @(5.5,12.25,9.25) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" 22.5 @(6.5,11.0,8.0)) -inflate (-0.008) -seed 13))
    [void]$els.Add((Add-Cube $pk $bmp "thruster_l_nozzle" @(2.0,10.25,7.25) @(3.0,11.75,8.75) $PAL_CYAN_GLOW "cyan_glow" -rot (Make-Rot "z" 22.5 @(6.5,11.0,8.0)) -glowCore $true -light 14))

    # Tall Jagged Frost-Crystal Spearhead Tip (Y = 22.5..31.5)
    [void]$els.Add((Add-Cube $pk $bmp "spear_base" @(6.75,22.5,7.25) @(9.25,26.0,8.75) $PAL_ICE_DEEP "ice_deep" -light 8 -seed 14))
    [void]$els.Add((Add-Cube $pk $bmp "spear_mid"  @(7.25,26.0,7.5) @(8.75,29.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 10 -seed 15))
    [void]$els.Add((Add-Cube $pk $bmp "spear_tip"  @(7.5,29.5,7.5) @(8.5,31.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 12 -seed 16))
    # Angled crystal side facets on spearhead
    [void]$els.Add((Add-Cube $pk $bmp "spear_fin_l" @(6.25,22.5,7.5) @(7.25,26.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(7.25,22.5,8.0)) -light 9 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "spear_fin_r" @(8.75,22.5,7.5) @(9.75,26.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" 22.5 @(8.75,22.5,8.0)) -light 9 -inflate (-0.008)))

    # Massive Sweeping Curved Crystal Halberd Axe Blade (Front +X, X = 9.5..17.5, Y = 11.5..27.0)
    # Brass & froststeel inner mounting ribs
    [void]$els.Add((Add-Cube $pk $bmp "blade_bracket_top" @(9.5,20.0,7.0) @(12.0,22.0,9.0) $PAL_GOLD_ORNATE "gold" -seed 17))
    [void]$els.Add((Add-Cube $pk $bmp "blade_bracket_bot" @(9.5,16.5,7.25) @(11.5,18.0,8.75) $PAL_STEEL_BRIGHT "steel_bright" -seed 18))
    # Main crescent crystal axe core (wide dramatic sweeping crescent!)
    [void]$els.Add((Add-Cube $pk $bmp "axe_core_mid"  @(10.5,15.0,7.25) @(15.0,23.5,8.75) $PAL_ICE_DEEP "ice_deep" -light 7 -seed 19))
    [void]$els.Add((Add-Cube $pk $bmp "axe_edge_mid"  @(15.0,14.5,7.5) @(17.0,24.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 11 -seed 20))
    # Upper sweeping crescent horn (rot Z = +22.5 sweeps top inward toward tip like a curved halberd hook!)
    [void]$els.Add((Add-Cube $pk $bmp "axe_horn_up_core" @(11.0,22.5,7.25) @(15.5,27.0,8.75) $PAL_ICE_DEEP "ice_deep" -rot (Make-Rot "z" 22.5 @(13.5,23.0,8.0)) -light 8 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "axe_horn_up_edge" @(15.0,23.0,7.5) @(17.0,28.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" 22.5 @(13.5,23.0,8.0)) -light 12 -inflate (-0.008)))
    # Lower sweeping crescent beard (rot Z = -22.5 sweeps bottom back toward shaft like a sweeping axe beard!)
    [void]$els.Add((Add-Cube $pk $bmp "axe_beard_core" @(11.0,11.5,7.25) @(15.5,16.0,8.75) $PAL_ICE_DEEP "ice_deep" -rot (Make-Rot "z" -22.5 @(13.5,15.5,8.0)) -light 8 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "axe_beard_edge" @(15.0,10.0,7.5) @(17.0,15.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(13.5,15.5,8.0)) -light 12 -inflate (-0.008)))
    # Jagged razor crystal outer center edge
    [void]$els.Add((Add-Cube $pk $bmp "axe_jag_mid" @(16.5,17.0,7.5) @(18.0,21.5,8.5) $PAL_ICE_BRIGHT "ice_bright" -light 13 -inflate (-0.008)))

    # Rear Crystal Pick / Counter-Spike (-X, X = 1.5..6.5, Y = 18.5..22.0)
    [void]$els.Add((Add-Cube $pk $bmp "back_pick_base" @(4.0,18.5,7.25) @(6.5,21.5,8.75) $PAL_ICE_DEEP "ice_deep" -rot (Make-Rot "z" -22.5 @(6.5,20.0,8.0)) -light 8 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "back_pick_tip"  @(1.5,19.0,7.5) @(4.5,21.0,8.5) $PAL_ICE_BRIGHT "ice_bright" -rot (Make-Rot "z" -22.5 @(6.5,20.0,8.0)) -light 12 -inflate (-0.008)))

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
# 3. PISTON PILEBUNKER (Arm-Mounted Pneumatic Hydraulic Spike Ram)
# ==============================================================================
function Build-PistonPilebunker {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Base Armored Forearm Sleeve / Gauntlet Collar (Y = -4.0..12.0)
    [void]$els.Add((Add-Cube $pk $bmp "gauntlet_cuff" @(4.5,-4.0,4.5) @(11.5,-2.0,11.5) $PAL_IRON_DARK "iron_dark" -seed 2 -aoTop $true))
    [void]$els.Add((Add-Cube $pk $bmp "main_casing"   @(4.0,-2.0,4.0) @(12.0,12.0,12.0) $PAL_IRON_FRAME "iron_frame" -seed 3 -panelSeam $true))
    # Corner Heavy Reinforcement Rails
    [void]$els.Add((Add-Cube $pk $bmp "rail_fl" @(3.5,-2.5,3.5) @(5.0,12.0,5.0) $PAL_TUNGSTEN "tungsten" -seed 4))
    [void]$els.Add((Add-Cube $pk $bmp "rail_fr" @(11.0,-2.5,3.5) @(12.5,12.0,5.0) $PAL_TUNGSTEN "tungsten" -seed 5))
    [void]$els.Add((Add-Cube $pk $bmp "rail_bl" @(3.5,-2.5,11.0) @(5.0,12.0,12.5) $PAL_TUNGSTEN "tungsten" -seed 6))
    [void]$els.Add((Add-Cube $pk $bmp "rail_br" @(11.0,-2.5,11.0) @(12.5,12.0,12.5) $PAL_TUNGSTEN "tungsten" -seed 7))

    # Front Pressure Gauge Dial (-Z face) + Brass Bezel + Copper Feed Pipes
    $gaugeFace = Make-CustomFace $pk $bmp 3.0 3.0 {
        param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_BRASS -seed 40 -softBevel $true
        $bg   = HexColor "#f2efe6"
        $rim  = HexColor "#c7c0ae"
        $red  = HexColor "#c93228"
        $dark = HexColor "#22252b"
        for ($j = 1; $j -lt ($h - 1); $j++) {
            for ($i = 1; $i -lt ($w - 1); $i++) {
                Set-Px $b ($x + $i) ($y + $j) $bg
            }
        }
        Set-Px $b ($x + $w - 2) ($y + 1) $red
        Set-Px $b ($x + $w - 2) ($y + 2) $red
        Set-Px $b ($x + 2) ($y + 3) $dark
        Set-Px $b ($x + 3) ($y + 2) $dark
        Set-Px $b ($x + 3) ($y + 3) $dark
        Set-Px $b ($x + 1) ($y + $h - 2) $rim
    } "pilebunker_gauge_30x30"
    [void]$els.Add((Add-Cube $pk $bmp "pressure_gauge" @(6.5,3.5,3.0) @(9.5,6.5,4.0) $PAL_BRASS "brass" -customFaces @{north=$gaugeFace} -light 6))
    [void]$els.Add((Add-Cube $pk $bmp "front_pipe_top" @(7.5,6.5,2.5) @(8.5,10.5,3.5) $PAL_COPPER "copper" -seed 8))
    [void]$els.Add((Add-Cube $pk $bmp "front_pipe_top_elbow" @(7.5,9.5,3.5) @(8.5,10.5,4.0) $PAL_BRASS "brass" -seed 9))
    [void]$els.Add((Add-Cube $pk $bmp "front_pipe_bot" @(7.5,0.5,2.5) @(8.5,3.5,3.5) $PAL_COPPER "copper" -seed 10))
    [void]$els.Add((Add-Cube $pk $bmp "front_pipe_bot_elbow" @(7.5,0.5,3.5) @(8.5,1.5,4.0) $PAL_BRASS "brass" -seed 11))

    # Left-Side Copper Pneumatic Pressure Tank (-X, X = 1.0..4.0, Y = 1.5..9.5)
    [void]$els.Add((Add-Cube $pk $bmp "tank_body" @(1.0,2.0,6.5) @(3.5,9.0,9.5) $PAL_COPPER "copper" -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "tank_band_bot" @(0.75,3.0,6.25) @(3.75,4.0,9.75) $PAL_IRON_DARK "iron_dark" -seed 13))
    [void]$els.Add((Add-Cube $pk $bmp "tank_band_top" @(0.75,7.0,6.25) @(3.75,8.0,9.75) $PAL_IRON_DARK "iron_dark" -seed 14))
    [void]$els.Add((Add-Cube $pk $bmp "tank_pipe_top" @(2.0,9.0,7.5) @(4.0,10.0,8.5) $PAL_COPPER "copper" -seed 15))
    [void]$els.Add((Add-Cube $pk $bmp "tank_pipe_bot" @(2.0,1.0,7.5) @(4.0,2.0,8.5) $PAL_COPPER "copper" -seed 16))
    [void]$els.Add((Add-Cube $pk $bmp "tank_side_knob" @(0.0,5.0,7.5) @(1.0,6.0,8.5) $PAL_BRASS "brass" -seed 17))

    # Right-Side Copper Hydraulic Cylinder & Brass Valve Wheel (+X, X = 12.0..15.5)
    [void]$els.Add((Add-Cube $pk $bmp "side_hyd_cyl" @(12.0,2.5,6.5) @(14.5,9.5,9.5) $PAL_RUST_BRONZE "rust_bronze" -seed 18))
    [void]$els.Add((Add-Cube $pk $bmp "side_hyd_cap_t" @(11.5,9.5,6.0) @(14.5,10.5,10.0) $PAL_IRON_DARK "iron_dark" -seed 19))
    [void]$els.Add((Add-Cube $pk $bmp "side_hyd_cap_b" @(11.5,1.5,6.0) @(14.5,2.5,10.0) $PAL_IRON_DARK "iron_dark" -seed 20))
    # Brass hand-wheel valve (crossed bars at 0 & 45 deg)
    [void]$els.Add((Add-Cube $pk $bmp "valve_stem" @(14.5,5.5,7.5) @(15.5,6.5,8.5) $PAL_IRON_DARK "iron_dark" -seed 21))
    [void]$els.Add((Add-Cube $pk $bmp "valve_wheel_a" @(15.0,4.5,6.5) @(15.5,7.5,9.5) $PAL_BRASS "brass" -seed 22))
    [void]$els.Add((Add-Cube $pk $bmp "valve_wheel_b" @(15.0,4.5,6.5) @(15.5,7.5,9.5) $PAL_BRASS "brass" -rot (Make-Rot "x" 45 @(15.25,6.0,8.0)) -inflate (-0.008) -seed 23))

    # Open Ribbed Pneumatic Piston Cage (Y = 12.0..19.0)
    [void]$els.Add((Add-Cube $pk $bmp "cage_flange_bot" @(3.5,12.0,3.5) @(12.5,13.5,12.5) $PAL_STEEL_BRIGHT "steel_bright" -seed 24))
    [void]$els.Add((Add-Cube $pk $bmp "piston_inner_ram" @(6.0,13.5,6.0) @(10.0,17.5,10.0) $PAL_TUNGSTEN "tungsten" -ventsH $true -seed 25))
    # 4 corner cage guide struts
    [void]$els.Add((Add-Cube $pk $bmp "cage_strut_fl" @(4.0,13.5,4.0) @(5.5,17.5,5.5) $PAL_IRON_FRAME "iron_frame" -seed 26))
    [void]$els.Add((Add-Cube $pk $bmp "cage_strut_fr" @(10.5,13.5,4.0) @(12.0,17.5,5.5) $PAL_IRON_FRAME "iron_frame" -seed 27))
    [void]$els.Add((Add-Cube $pk $bmp "cage_strut_bl" @(4.0,13.5,10.5) @(5.5,17.5,12.0) $PAL_IRON_FRAME "iron_frame" -seed 28))
    [void]$els.Add((Add-Cube $pk $bmp "cage_strut_br" @(10.5,13.5,10.5) @(12.0,17.5,12.0) $PAL_IRON_FRAME "iron_frame" -seed 29))
    [void]$els.Add((Add-Cube $pk $bmp "cage_flange_top" @(3.5,17.5,3.5) @(12.5,19.0,12.5) $PAL_STEEL_BRIGHT "steel_bright" -seed 30))

    # Massive Armor-Piercing Steel Pilebunker Spike (Y = 19.0..30.0)
    # Base buttress fins tapering into the spike
    [void]$els.Add((Add-Cube $pk $bmp "spike_fin_l" @(5.0,18.5,7.0) @(6.5,22.0,9.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" -22.5 @(6.5,19.0,8.0)) -inflate (-0.008) -seed 31))
    [void]$els.Add((Add-Cube $pk $bmp "spike_fin_r" @(9.5,18.5,7.0) @(11.0,22.0,9.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" 22.5 @(9.5,19.0,8.0)) -inflate (-0.008) -seed 32))
    [void]$els.Add((Add-Cube $pk $bmp "spike_fin_n" @(7.0,18.5,5.0) @(9.0,22.0,6.5) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "x" 22.5 @(8.0,19.0,6.5)) -inflate (-0.008) -seed 33))
    [void]$els.Add((Add-Cube $pk $bmp "spike_fin_s" @(7.0,18.5,9.5) @(9.0,22.0,11.0) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "x" -22.5 @(8.0,19.0,9.5)) -inflate (-0.008) -seed 34))
    # Octagonal heavy steel spike body & stepped razor point
    [void]$els.Add((Add-Cube $pk $bmp "spike_shaft_a" @(6.5,19.0,6.5) @(9.5,25.5,9.5) $PAL_CARBIDE "carbide" -seed 35))
    [void]$els.Add((Add-Cube $pk $bmp "spike_shaft_b" @(6.5,19.0,6.5) @(9.5,25.5,9.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "y" 45 @(8.0,22.0,8.0)) -inflate (-0.008) -seed 36))
    [void]$els.Add((Add-Cube $pk $bmp "spike_taper_1" @(7.0,25.5,7.0) @(9.0,28.0,9.0) $PAL_STEEL_BRIGHT "steel_bright" -seed 37))
    [void]$els.Add((Add-Cube $pk $bmp "spike_tip"     @(7.5,28.0,7.5) @(8.5,30.0,8.5) $PAL_STEEL_BRIGHT "steel_bright" -seed 38))

    # Arm-mounted gauntlet display transforms: wraps around forearm pointing forward!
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
# 4. STAR-CLEAVER (Star Steel Cosmic Split-Blade Greatsword)
# ==============================================================================
function Build-StarCleaver {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Cosmic Crystal Pommel (Y = -11.0..-7.5)
    [void]$els.Add((Add-Cube $pk $bmp "pommel_gem" @(7.0,-11.0,7.0) @(9.0,-9.0,9.0) $PAL_COSMIC_CORE "cosmic_core" -glowCore $true -light 14))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_gem_rot" @(7.0,-11.0,7.0) @(9.0,-9.0,9.0) $PAL_COSMIC_CORE "cosmic_core" -rot (Make-Rot "y" 45 @(8.0,-10.0,8.0)) -glowCore $true -light 14 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "pommel_gold_cap" @(6.5,-9.0,6.5) @(9.5,-7.5,9.5) $PAL_GOLD_ORNATE "gold" -seed 2))

    # Ribbed Purple Cosmic Hilt (Y = -7.5..-1.0)
    $hiltWrap = Make-CustomFace $pk $bmp 1.5 6.5 {
        param($b,$x,$y,$w,$h)
        Paint-GripWrap $b $x $y $w $h $PAL_HILT_PURPLE 4 51
    } "cleaver_hilt_wrap"
    [void]$els.Add((Add-Cube $pk $bmp "hilt_grip" @(7.25,-7.5,7.25) @(8.75,-1.0,8.75) $PAL_HILT_PURPLE "hilt_purple" -customFaces @{north=$hiltWrap; south=$hiltWrap; east=$hiltWrap; west=$hiltWrap}))

    # Grand Golden Winged Crossguard (Y = -1.5..3.0, X = 0.0..16.0)
    $emblemFace = Make-CustomFace $pk $bmp 3.0 3.5 {
        param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_GOLD_ORNATE -seed 11 -softBevel $true
        $bg = HexColor "#221a45"; $st = HexColor "#fff3b0"; $gl = HexColor "#c759ff"
        for ($j = 1; $j -lt ($h - 1); $j++) {
            for ($i = 1; $i -lt ($w - 1); $i++) { Set-Px $b ($x+$i) ($y+$j) $bg }
        }
        $cx = [int]($w / 2); $cy = [int]($h / 2)
        Set-Px $b ($x+$cx) ($y+$cy) $st
        Set-Px $b ($x+$cx-1) ($y+$cy) $gl; Set-Px $b ($x+$cx+1) ($y+$cy) $gl
        Set-Px $b ($x+$cx) ($y+$cy-1) $gl; Set-Px $b ($x+$cx) ($y+$cy+1) $gl
    } "cleaver_guard_emblem"
    [void]$els.Add((Add-Cube $pk $bmp "guard_center" @(6.5,-1.5,6.5) @(9.5,2.0,9.5) $PAL_GOLD_ORNATE "gold" -customFaces @{north=$emblemFace; south=$emblemFace} -light 6))
    # Winged crossguard feathers (Left -X and Right +X, regal sweeping golden wings!)
    [void]$els.Add((Add-Cube $pk $bmp "wing_l_top" @(0.0,0.0,7.0) @(6.5,2.0,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -22.5 @(6.5,1.0,8.0)) -seed 3 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_l_mid" @(1.5,-1.5,7.25) @(6.5,0.0,8.75) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -22.5 @(6.5,-0.5,8.0)) -seed 4 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_r_top" @(9.5,0.0,7.0) @(16.0,2.0,9.0) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 22.5 @(9.5,1.0,8.0)) -seed 5 -inflate (-0.008)))
    [void]$els.Add((Add-Cube $pk $bmp "wing_r_mid" @(9.5,-1.5,7.25) @(14.5,0.0,8.75) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 22.5 @(9.5,-0.5,8.0)) -seed 6 -inflate (-0.008)))

    # Lower Broad Cosmic Blade Collar & Shoulders (Y = 2.0..7.5)
    $starBaseL = Make-CustomFace $pk $bmp 4.0 5.5 { param($b,$x,$y,$w,$h) Paint-StarBlade $b $x $y $w $h 61 } "cleaver_base_40x55"
    [void]$els.Add((Add-Cube $pk $bmp "blade_base_l" @(3.5,2.0,7.0) @(7.5,7.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$starBaseL; south=$starBaseL}))
    [void]$els.Add((Add-Cube $pk $bmp "blade_base_r" @(8.5,2.0,7.0) @(12.5,7.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$starBaseL; south=$starBaseL}))
    [void]$els.Add((Add-Cube $pk $bmp "blade_base_center_gold" @(7.5,2.0,7.25) @(8.5,7.5,8.75) $PAL_GOLD_ORNATE "gold" -light 10 -seed 7))
    # Notched outer steel shoulders
    [void]$els.Add((Add-Cube $pk $bmp "shoulder_edge_l" @(2.5,3.5,7.5) @(3.5,7.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 8))
    [void]$els.Add((Add-Cube $pk $bmp "shoulder_edge_r" @(12.5,3.5,7.5) @(13.5,7.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 9))

    # Glowing Violet-Gold Gravity Core Chamber (Y = 7.5..13.5, centered at (8.0, 10.5, 8.0))
    # Radiant unobstructed violet-white starlight diamond core!
    [void]$els.Add((Add-Cube $pk $bmp "gravity_core_cube" @(6.75,9.25,7.0) @(9.25,11.75,9.0) $PAL_COSMIC_CORE "cosmic_core" -glowCore $true -light 15))
    [void]$els.Add((Add-Cube $pk $bmp "gravity_core_diamond" @(6.75,9.25,7.0) @(9.25,11.75,9.0) $PAL_COSMIC_CORE "cosmic_core" -rot (Make-Rot "z" 45 @(8.0,10.5,8.0)) -glowCore $true -light 15 -inflate (-0.008)))
    # Clean Golden Diamond Perimeter Bezel framing OUTSIDE the core (never obscuring the gem!)
    [void]$els.Add((Add-Cube $pk $bmp "core_frame_tl" @(5.0,12.5,6.75) @(8.0,13.5,9.25) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 45 @(8.0,13.5,8.0)) -light 9 -inflate (-0.008) -seed 10))
    [void]$els.Add((Add-Cube $pk $bmp "core_frame_tr" @(8.0,12.5,6.75) @(11.0,13.5,9.25) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -45 @(8.0,13.5,8.0)) -light 9 -inflate (-0.008) -seed 11))
    [void]$els.Add((Add-Cube $pk $bmp "core_frame_bl" @(5.0,7.5,6.75) @(8.0,8.5,9.25) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" -45 @(8.0,7.5,8.0)) -light 9 -inflate (-0.008) -seed 12))
    [void]$els.Add((Add-Cube $pk $bmp "core_frame_br" @(8.0,7.5,6.75) @(11.0,8.5,9.25) $PAL_GOLD_ORNATE "gold" -rot (Make-Rot "z" 45 @(8.0,7.5,8.0)) -light 9 -inflate (-0.008) -seed 13))

    # Flanking blade plates around the gravity core (Y = 7.5..13.5)
    $starFlank = Make-CustomFace $pk $bmp 2.5 6.0 { param($b,$x,$y,$w,$h) Paint-StarBlade $b $x $y $w $h 73 } "cleaver_flank_25x60"
    [void]$els.Add((Add-Cube $pk $bmp "core_flank_l" @(3.5,7.5,7.0) @(6.0,13.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$starFlank; south=$starFlank}))
    [void]$els.Add((Add-Cube $pk $bmp "core_flank_r" @(10.0,7.5,7.0) @(12.5,13.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$starFlank; south=$starFlank}))
    [void]$els.Add((Add-Cube $pk $bmp "core_edge_l"  @(2.5,7.5,7.5) @(3.5,13.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 14))
    [void]$els.Add((Add-Cube $pk $bmp "core_edge_r"  @(12.5,7.5,7.5) @(13.5,13.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 15))

    # Split Twin-Prong Cosmic Greatsword Blade (Y = 13.5..27.5, 1-voxel glowing split gap at X = 7.5..8.5!)
    $starProng = Make-CustomFace $pk $bmp 3.5 14.0 { param($b,$x,$y,$w,$h) Paint-StarBlade $b $x $y $w $h 87 } "cleaver_prong_35x140"
    [void]$els.Add((Add-Cube $pk $bmp "prong_body_l" @(3.5,13.5,7.0) @(7.0,27.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$starProng; south=$starProng}))
    [void]$els.Add((Add-Cube $pk $bmp "prong_body_r" @(9.0,13.5,7.0) @(12.5,27.5,9.0) $PAL_STAR_DARK "star_dark" -customFaces @{north=$starProng; south=$starProng}))
    # Glowing gold inner split rails lining X = 7.0..7.5 and X = 8.5..9.0
    [void]$els.Add((Add-Cube $pk $bmp "split_rail_l" @(7.0,13.5,7.5) @(7.5,29.0,8.5) $PAL_GOLD_ORNATE "gold" -light 12 -seed 16))
    [void]$els.Add((Add-Cube $pk $bmp "split_rail_r" @(8.5,13.5,7.5) @(9.0,29.0,8.5) $PAL_GOLD_ORNATE "gold" -light 12 -seed 17))
    # Honed cool-steel outer bevel edges
    [void]$els.Add((Add-Cube $pk $bmp "prong_edge_l" @(2.5,13.5,7.5) @(3.5,27.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 18))
    [void]$els.Add((Add-Cube $pk $bmp "prong_edge_r" @(12.5,13.5,7.5) @(13.5,27.5,8.5) $PAL_STAR_EDGE "star_edge" -seed 19))

    # Pointed Twin Split Greatsword Tips (Y = 27.5..31.5)
    [void]$els.Add((Add-Cube $pk $bmp "tip_core_l" @(4.5,27.5,7.0) @(7.5,29.5,9.0) $PAL_STAR_DARK "star_dark" -seed 20))
    [void]$els.Add((Add-Cube $pk $bmp "tip_core_r" @(8.5,27.5,7.0) @(11.5,29.5,9.0) $PAL_STAR_DARK "star_dark" -seed 21))
    [void]$els.Add((Add-Cube $pk $bmp "tip_point_l" @(6.0,29.5,7.25) @(7.5,31.5,8.75) $PAL_STAR_EDGE "star_edge" -seed 22))
    [void]$els.Add((Add-Cube $pk $bmp "tip_point_r" @(8.5,29.5,7.25) @(10.0,31.5,8.75) $PAL_STAR_EDGE "star_edge" -seed 23))
    # Crisp 45-degree beveled outer cutting tips converging neatly onto the twin points
    [void]$els.Add((Add-Cube $pk $bmp "tip_bevel_l" @(2.5,27.5,7.5) @(3.5,32.0,8.5) $PAL_STAR_EDGE "star_edge" -rot (Make-Rot "z" -45 @(3.0,27.5,8.0)) -inflate (-0.008) -seed 24))
    [void]$els.Add((Add-Cube $pk $bmp "tip_bevel_r" @(12.5,27.5,7.5) @(13.5,32.0,8.5) $PAL_STAR_EDGE "star_edge" -rot (Make-Rot "z" 45 @(13.0,27.5,8.0)) -inflate (-0.008) -seed 25))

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
# 5. TECTONIC SAW-AXE (Tungsten Carbide + Oil Industrial Chainsaw-Greataxe)
# ==============================================================================
function Build-TectonicSawAxe {
    $bmp = New-Atlas 128 128
    $pk  = New-Packer 128 128
    $els = New-Object System.Collections.ArrayList

    # Pommel & Leather-Wrapped Industrial Grip + Knuckle Guard Loop (Y = -10.5..2.0)
    [void]$els.Add((Add-Cube $pk $bmp "pommel_block" @(6.5,-10.5,6.5) @(9.5,-8.5,9.5) $PAL_TUNGSTEN "tungsten" -seed 2))
    $sawGrip = Make-CustomFace $pk $bmp 2.0 10.0 {
        param($b,$x,$y,$w,$h)
        Paint-GripWrap $b $x $y $w $h $PAL_LEATHER 4 77
    } "saw_grip_20x100"
    [void]$els.Add((Add-Cube $pk $bmp "grip_handle" @(7.0,-8.5,7.0) @(9.0,1.5,9.0) $PAL_LEATHER "leather" -customFaces @{north=$sawGrip; south=$sawGrip; east=$sawGrip; west=$sawGrip}))
    # Industrial steel knuckle-guard / trigger-bar loop on +X side
    [void]$els.Add((Add-Cube $pk $bmp "guard_bar_bot" @(9.5,-9.5,7.5) @(11.5,-8.5,8.5) $PAL_CARBIDE "carbide" -seed 3))
    [void]$els.Add((Add-Cube $pk $bmp "guard_bar_mid" @(10.5,-8.5,7.5) @(11.5,1.0,8.5) $PAL_CARBIDE "carbide" -seed 4))
    [void]$els.Add((Add-Cube $pk $bmp "guard_bar_top" @(9.0,0.5,7.5) @(11.5,1.5,8.5) $PAL_CARBIDE "carbide" -seed 5))

    # Heavy Mechanical Motor Spine & Upper Drive Head (Y = 1.5..26.0)
    [void]$els.Add((Add-Cube $pk $bmp "spine_lower" @(6.5,1.5,6.5) @(9.5,11.0,9.5) $PAL_TUNGSTEN "tungsten" -seed 6))
    [void]$els.Add((Add-Cube $pk $bmp "spine_vent_box" @(6.0,11.0,6.0) @(9.5,17.5,10.0) $PAL_IRON_FRAME "iron_frame" -ventsH $true -seed 7))
    [void]$els.Add((Add-Cube $pk $bmp "motor_head" @(5.5,17.5,5.5) @(10.5,25.0,10.5) $PAL_TUNGSTEN "tungsten" -seed 8 -panelSeam $true))
    [void]$els.Add((Add-Cube $pk $bmp "motor_head_cap" @(6.5,25.0,6.5) @(9.5,26.0,9.5) $PAL_CARBIDE "carbide" -seed 9))
    # Copper/bronze structural side strut linking lower spine to saw mount
    [void]$els.Add((Add-Cube $pk $bmp "bronze_brace" @(8.5,9.0,6.25) @(10.5,17.5,9.75) $PAL_RUST_BRONZE "rust_bronze" -seed 10))

    # Exposed Steel Drive Gears peeking behind the saw mount (X = 9.5..12.0, Y = 13.5..18.5)
    [void]$els.Add((Add-Cube $pk $bmp "gear_a" @(9.5,14.5,7.5) @(12.5,17.5,8.5) $PAL_STEEL_BRIGHT "steel_bright" -seed 11))
    [void]$els.Add((Add-Cube $pk $bmp "gear_b" @(9.5,14.5,7.5) @(12.5,17.5,8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 45 @(11.0,16.0,8.0)) -inflate (-0.008) -seed 12))

    # Glowing Translucent Amber Oil Tank (Lower Back -X, X = 1.5..5.5, Y = 4.0..11.5)
    [void]$els.Add((Add-Cube $pk $bmp "oil_tank_cap_b" @(2.0,4.0,6.0) @(5.5,5.0,10.0) $PAL_IRON_DARK "iron_dark" -seed 13))
    [void]$els.Add((Add-Cube $pk $bmp "oil_tank_glass" @(2.5,5.0,6.5) @(5.0,10.5,9.5) $PAL_OIL_AMBER "oil_amber" -glowCore $true -light 14))
    [void]$els.Add((Add-Cube $pk $bmp "oil_tank_cap_t" @(2.0,10.5,6.0) @(5.5,11.5,10.0) $PAL_IRON_DARK "iron_dark" -seed 14))
    [void]$els.Add((Add-Cube $pk $bmp "oil_tank_strap" @(2.0,7.25,6.0) @(6.5,8.25,10.0) $PAL_CARBIDE "carbide" -seed 15))
    [void]$els.Add((Add-Cube $pk $bmp "oil_feed_pipe"  @(3.5,11.5,7.5) @(6.0,12.5,8.5) $PAL_COPPER "copper" -seed 16))

    # Perforated Copper Exhaust Pipe / Muffler (Upper Back -X, X = 2.0..5.5, Y = 17.5..28.0)
    $mufflerFace = Make-CustomFace $pk $bmp 2.0 6.0 {
        param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_COPPER -seed 31 -softBevel $true
        $hole = HexColor "#26150e"
        for ($j = 1; $j -lt ($h - 1); $j += 2) {
            Set-Px $b ($x + 1) ($y + $j) $hole
            if ($w -gt 3) { Set-Px $b ($x + $w - 2) ($y + $j) $hole }
        }
    } "saw_muffler_20x60"
    [void]$els.Add((Add-Cube $pk $bmp "exhaust_elbow" @(3.5,18.0,7.0) @(5.5,19.5,9.0) $PAL_COPPER "copper" -seed 17))
    [void]$els.Add((Add-Cube $pk $bmp "exhaust_muffler" @(2.5,19.5,7.0) @(4.5,25.5,9.0) $PAL_COPPER "copper" -customFaces @{north=$mufflerFace; south=$mufflerFace; west=$mufflerFace; east=$mufflerFace}))
    [void]$els.Add((Add-Cube $pk $bmp "exhaust_tailpipe" @(2.5,25.0,7.25) @(4.0,28.0,8.75) $PAL_IRON_FRAME "iron_frame" -rot (Make-Rot "z" 22.5 @(3.5,25.5,8.0)) -inflate (-0.008) -seed 18))

    # Massive Curved Tungsten-Carbide Chainsaw-Greataxe Blade (Front +X, X = 10.0..17.5, Y = 7.0..26.5)
    # Copper/bronze heavy blade clamp yoke
    [void]$els.Add((Add-Cube $pk $bmp "blade_yoke" @(10.5,20.0,6.5) @(12.5,23.5,9.5) $PAL_COPPER "copper" -seed 19))
    # Crescent saw-bar core (3 sculpted segments: upper -22.5, middle vertical, lower +22.5)
    [void]$els.Add((Add-Cube $pk $bmp "saw_bar_mid" @(12.0,12.5,7.0) @(16.0,21.5,9.0) $PAL_CARBIDE "carbide" -seed 20 -panelSeam $true))
    [void]$els.Add((Add-Cube $pk $bmp "saw_bar_up"  @(11.5,20.5,7.0) @(15.5,25.5,9.0) $PAL_CARBIDE "carbide" -rot (Make-Rot "z" -22.5 @(12.5,21.0,8.0)) -inflate (-0.008) -seed 21))
    [void]$els.Add((Add-Cube $pk $bmp "saw_bar_bot" @(11.0,8.0,7.0) @(15.0,13.5,9.0) $PAL_CARBIDE "carbide" -rot (Make-Rot "z" 22.5 @(12.5,13.0,8.0)) -inflate (-0.008) -seed 22))
    # Recessed dark chain guide groove along outer edge
    [void]$els.Add((Add-Cube $pk $bmp "chain_track_mid" @(15.5,12.5,7.5) @(16.5,21.5,8.5) $PAL_IRON_DARK "iron_dark" -seed 23))
    [void]$els.Add((Add-Cube $pk $bmp "chain_track_up"  @(15.0,20.5,7.5) @(16.0,25.5,8.5) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" -22.5 @(12.5,21.0,8.0)) -inflate (-0.008) -seed 24))
    [void]$els.Add((Add-Cube $pk $bmp "chain_track_bot" @(14.5,8.0,7.5) @(15.5,13.5,8.5) $PAL_IRON_DARK "iron_dark" -rot (Make-Rot "z" 22.5 @(12.5,13.0,8.0)) -inflate (-0.008) -seed 25))

    # Row of Sharp Honed Carbide Chainsaw Teeth around the entire curved outer rim!
    # Vertical front edge teeth (Y = 12.5..21.5)
    $tIdx = 0
    foreach ($ty in @(12.5, 14.5, 16.5, 18.5, 20.5)) {
        $tIdx++
        [void]$els.Add((Add-Cube $pk $bmp "tooth_mid_$tIdx" @(16.0,$ty,7.5) @(17.5,($ty+1.0),8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 45 @(16.5,($ty+0.5),8.0)) -inflate (-0.008) -seed (30+$tIdx)))
    }
    # Upper curved edge teeth (angled -22.5 around saw_bar_up pivot)
    foreach ($ty in @(22.0, 24.0)) {
        $tIdx++
        [void]$els.Add((Add-Cube $pk $bmp "tooth_up_$tIdx" @(15.5,$ty,7.5) @(17.0,($ty+1.0),8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" -22.5 @(12.5,21.0,8.0)) -inflate (-0.008) -seed (40+$tIdx)))
    }
    # Top nose teeth
    [void]$els.Add((Add-Cube $pk $bmp "tooth_top_1" @(13.5,25.0,7.5) @(15.0,26.5,8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" -45 @(14.0,25.5,8.0)) -inflate (-0.008) -seed 45))
    [void]$els.Add((Add-Cube $pk $bmp "tooth_top_2" @(11.5,24.5,7.5) @(13.0,26.0,8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" -22.5 @(12.0,25.0,8.0)) -inflate (-0.008) -seed 46))
    # Lower curved beard teeth (angled +22.5 around saw_bar_bot pivot)
    foreach ($ty in @(10.5, 8.5)) {
        $tIdx++
        [void]$els.Add((Add-Cube $pk $bmp "tooth_bot_$tIdx" @(15.0,$ty,7.5) @(16.5,($ty+1.0),8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 22.5 @(12.5,13.0,8.0)) -inflate (-0.008) -seed (50+$tIdx)))
    }
    # Bottom tip teeth
    [void]$els.Add((Add-Cube $pk $bmp "tooth_tip_1" @(12.5,7.0,7.5) @(14.0,8.5,8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 45 @(13.0,7.5,8.0)) -inflate (-0.008) -seed 55))
    [void]$els.Add((Add-Cube $pk $bmp "tooth_tip_2" @(10.5,7.5,7.5) @(12.0,9.0,8.5) $PAL_STEEL_BRIGHT "steel_bright" -rot (Make-Rot "z" 22.5 @(11.0,8.0,8.0)) -inflate (-0.008) -seed 56))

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

Write-Host "Building 5 Oversized Heavy Weapon 3D Models..." -ForegroundColor Cyan
Build-SlagBreakerMaul
Build-GlacierPike
Build-PistonPilebunker
Build-StarCleaver
Build-TectonicSawAxe
Write-Host "ALL 5 HEAVY WEAPON MODELS BUILT & AUDITED CLEAN!" -ForegroundColor Green
