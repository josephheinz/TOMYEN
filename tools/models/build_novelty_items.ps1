# ==============================================================================
# Build Script: 5 Iconic Sculpted 3D Novelty & Weapon Item Models (Mojang Jappa)
#   1. backwards_bow       (models/item/backwards_bow.json)
#   2. smart_homing_bow    (models/item/smart_homing_bow.json)
#   3. seven_handled_sword (models/item/seven_handled_sword.json)
#   4. edible_iron_boots   (models/item/edible_iron_boots.json)
#   5. fish_fish_fish      (models/item/fish_fish_fish.json)
#
# Strict 2.000 px/voxel (128x128 atlas per item) - 0 mixels, 0 stretch, 0 errors
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir = "C:\Users\unima\github\TOMYEN"
$texDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $texDir | Out-Null
New-Item -ItemType Directory -Force -Path $modDir | Out-Null

# ==============================================================================
# Shared Shelf Packer + Exact UV Helpers
# ==============================================================================
function New-Packer([int]$W = 128, [int]$H = 128) {
    return @{ W = $W; H = $H; X = 1; Y = 1; RowH = 0; Cache = @{} }
}

function Pack-Rect($pk, [int]$rw, [int]$rh, [string]$key = "") {
    if ($key -and $pk.Cache.ContainsKey($key)) {
        return $pk.Cache[$key]
    }
    if ($pk.X + $rw + 1 -gt $pk.W) {
        $pk.X = 1
        $pk.Y += $pk.RowH + 1
        $pk.RowH = 0
    }
    if ($pk.Y + $rh + 1 -gt $pk.H) {
        throw "Atlas overflow packing ${rw}x${rh} (key='$key') at y=$($pk.Y)!"
    }
    $r = @{ x = $pk.X; y = $pk.Y; w = $rw; h = $rh; isNew = $true }
    $pk.X += $rw + 1
    if ($rh -gt $pk.RowH) { $pk.RowH = $rh }
    if ($key) { $pk.Cache[$key] = @{ x = $r.x; y = $r.y; w = $r.w; h = $r.h; isNew = $false } }
    return $r
}

function Save-Utf8NoBom([string]$path, [string]$content) {
    $enc = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $content, $enc)
}

function Save-Model($model, [string]$id, $bmp, [string]$atlasName) {
    Audit-Model $model $id
    $bmp.Save((Join-Path $texDir $atlasName), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    $json = $model | ConvertTo-Json -Depth 12
    Save-Utf8NoBom (Join-Path $modDir "$id.json") $json
}

function RotSpec([double]$x, [double]$y, [double]$z, [string]$axis, [double]$angle) {
    return [ordered]@{ origin = @($x, $y, $z); axis = $axis; angle = $angle }
}

function Fill-RectPx($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, $col) {
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

function Add-JappaCube {
    param(
        $pk, $bmp,
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [string[]]$pal,
        [string]$matKey = "",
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
        [bool]$woodGrain = $false,
        [bool]$glowCore = $false,
        [string[]]$upPal = $null,
        [string[]]$downPal = $null,
        [hashtable]$customPainters = @{}
    )
    $dx = [Math]::Round(($to[0] - $from[0]) * 2.0) / 2.0
    $dy = [Math]::Round(($to[1] - $from[1]) * 2.0) / 2.0
    $dz = [Math]::Round(($to[2] - $from[2]) * 2.0) / 2.0
    if ($dx -le 0 -or $dy -le 0 -or $dz -le 0) {
        throw "Invalid zero/neg dimension on $name : ${dx}x${dy}x${dz}"
    }
    $faces = [ordered]@{}
    $dims = @{
        north = @([int]($dx * 2), [int]($dy * 2))
        south = @([int]($dx * 2), [int]($dy * 2))
        east  = @([int]($dz * 2), [int]($dy * 2))
        west  = @([int]($dz * 2), [int]($dy * 2))
        up    = @([int]($dx * 2), [int]($dz * 2))
        down  = @([int]($dx * 2), [int]($dz * 2))
    }
    foreach ($dir in @("north","south","east","west","up","down")) {
        $pw = $dims[$dir][0]
        $ph = $dims[$dir][1]
        $hasCustom = $customPainters.ContainsKey($dir)
        $fPal = $pal
        if ($dir -eq "up" -and $upPal) { $fPal = $upPal }
        if ($dir -eq "down" -and $downPal) { $fPal = $downPal }
        $cacheKey = ""
        if (-not $hasCustom -and $matKey) {
            $faceGrp = if ($dir -eq "up" -and $upPal) { "up" } elseif ($dir -eq "down" -and $downPal) { "down" } else { "side" }
            $cacheKey = "${matKey}_${faceGrp}_${pw}x${ph}"
        }
        $rc = Pack-Rect $pk $pw $ph $cacheKey
        if ($rc.isNew) {
            if ($hasCustom) {
                & $customPainters[$dir] $bmp $rc.x $rc.y $pw $ph
            } elseif ($glowCore) {
                Paint-GlowCore $bmp $rc.x $rc.y $pw $ph $fPal
            } else {
                Paint-JappaPlate $bmp $rc.x $rc.y $pw $ph $fPal -seed ($seed + $dir.Length) -rivets ($rivets -and $pw -ge 4 -and $ph -ge 4) -panelSeam ($panelSeam -and $pw -ge 8 -and $ph -ge 4) -aoBottom $aoBottom -aoTop $aoTop -diagSheen $diagSheen -softBevel $softBevel -woodGrain $woodGrain
            }
        }
        $faces[$dir] = FaceObj (Make-UV $rc.x $rc.y $pw $ph $pk.W $pk.H) 0 "#0"
    }
    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

# Custom painter helpers
function Paint-LeatherWrap($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [bool]$vertical = $false) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $t = if ($vertical) { ($i + [int]($j / 2)) % 3 } else { ($j + [int]($i / 2)) % 3 }
            $edge = ($i -eq 0 -or $i -eq ($rw - 1) -or $j -eq 0 -or $j -eq ($rh - 1))
            $idx = if ($t -eq 0) { 1 } elseif ($t -eq 1) { 3 } else { 2 }
            if ($edge -and $idx -gt 1) { $idx-- }
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

function Paint-CautionWrap($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $y1 = HexColor "#f2c144"; $y2 = HexColor "#c99224"
    $k1 = HexColor "#2c2824"; $k2 = HexColor "#453d34"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $band = ($j -eq 0 -or $j -eq ($rh - 1))
            if ($band) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $(if (($i + $j) % 2 -eq 0) { $k2 } else { $k1 })
            } else {
                $stripe = (($i + $j) % 4) -lt 2
                Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($stripe) { if ($i % 2 -eq 0) { $y1 } else { $y2 } } else { $k1 })
            }
        }
    }
}

function Paint-BraidedString($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $v = ($j % 4)
            $idx = if ($v -eq 0) { 4 } elseif ($v -eq 2) { 1 } else { 3 }
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

function Paint-Feather($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $cD = HexColor "#781d22"; $cM = HexColor "#b53336"; $cH = HexColor "#e06458"; $cCream = HexColor "#ede2cc"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $col = if ($i -eq 0) { $cCream } elseif (($i + $j) % 2 -eq 0) { $cH } elseif ($j % 2 -eq 0) { $cM } else { $cD }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

# Shared rich Jappa palettes
$PAL_LEATHER   = @("#2e1b12", "#4a2c1c", "#6e4229", "#945e3b", "#b87e54")
$PAL_HORN      = @("#1c1a1e", "#2e2930", "#453e47", "#615763", "#827782")
$PAL_FLAX      = @("#786d59", "#9c9076", "#bfb399", "#ded3bb", "#f5eedc")
$PAL_CARBON    = @("#181c24", "#232a36", "#313b4a", "#435063", "#5c6d85")
$PAL_TITANIUM  = @("#2e3542", "#444e61", "#5f6c85", "#7f90ad", "#a8bad6")
$PAL_STEEL_SW  = @("#4d5663", "#6e7a8c", "#95a3b5", "#bcc9d9", "#e6eef7")
$PAL_STEEL_DRK = @("#22262e", "#333945", "#485161", "#616c80", "#7f8ca3")
$PAL_RED_GLOW  = @("#661218", "#9e1c26", "#d9323a", "#ff6859", "#ffd1c4")
$PAL_RUBY      = @("#590f18", "#8f1928", "#c92c3e", "#f05966", "#ffbfc2")
$PAL_SAPPHIRE  = @("#122459", "#1d3d8c", "#2d61bd", "#5994e8", "#bfd9ff")
$PAL_AMETHYST  = @("#36154f", "#572480", "#7c3bb0", "#aa66db", "#e3c2ff")
$PAL_GOLD_GEM  = @("#664410", "#a16e1a", "#d69d2c", "#f7cc54", "#fff4b8")
$PAL_WAFFLE    = @("#6e431a", "#996027", "#c4843a", "#e3ad5e", "#f7d492")
$PAL_CRUMB     = @("#593314", "#854f20", "#b37332", "#d99b4e", "#f0c67a")
$PAL_IRON_BOOT = @("#383f4a", "#525c6b", "#707d8f", "#92a0b3", "#b8c6d9")
$PAL_IRON_SOLE = @("#1f2329", "#2e343d", "#414954", "#586270", "#737f8f")
$PAL_FISH_BLUE = @("#143452", "#1e517d", "#2c73a8", "#4d9cd1", "#8ccaf0")
$PAL_FISH_TEAL = @("#11404a", "#1c6370", "#298b99", "#4bb8c2", "#91e3e8")
$PAL_FISH_BELLY= @("#5f7e94", "#85a6bd", "#b0cde0", "#d4e7f2", "#eef7fc")
$PAL_FISH_FIN  = @("#6b451c", "#9e692c", "#cf9142", "#ebba67", "#fce29d")
$PAL_FISH_MOUTH= @("#121a24", "#1d2938", "#2d3f54", "#445c78", "#5f7ea1")

# ==============================================================================
# 1. BACKWARDS BOW (Sculpted recurve bow strung hilariously backwards!)
# ==============================================================================
Write-Host "Building backwards_bow..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas
$els = New-Object System.Collections.ArrayList

# Oak riser core & sculpted grip (at z = 9..11, bowing OUT toward +Z; ends flush inside limb sockets!)
[void]$els.Add((Add-JappaCube $pk $bmp "riser_core" @(7.25, 5.5, 9.0) @(8.75, 10.5, 10.5) $PAL_OAK_WOOD "oak" -woodGrain $true -seed 11))
# Front belly spine bulge (emphasizes wrong-way recurve curve!)
[void]$els.Add((Add-JappaCube $pk $bmp "riser_belly" @(7.5, 5.5, 10.5) @(8.5, 10.5, 11.0) $PAL_DARK_WOOD "dw" -woodGrain $true -seed 13))
# Caution leather grip wrap (cheeky yellow-black hazard tape!)
[void]$els.Add((Add-JappaCube $pk $bmp "grip_caution_wrap" @(7.0, 6.5, 8.75) @(9.0, 9.5, 10.75) $PAL_BRASS "grip" -inflate (-0.008) `
    -customPainters @{
        north = { param($b,$x,$y,$w,$h) Paint-CautionWrap $b $x $y $w $h }
        south = { param($b,$x,$y,$w,$h) Paint-CautionWrap $b $x $y $w $h }
        east  = { param($b,$x,$y,$w,$h) Paint-CautionWrap $b $x $y $w $h }
        west  = { param($b,$x,$y,$w,$h) Paint-CautionWrap $b $x $y $w $h }
    }))
# Brass grip ferrules (top & bottom trim collars with rivets)
[void]$els.Add((Add-JappaCube $pk $bmp "grip_collar_top" @(7.0, 9.5, 8.75) @(9.0, 10.0, 10.75) $PAL_BRASS "br" -rivets $true -seed 15))
[void]$els.Add((Add-JappaCube $pk $bmp "grip_collar_bot" @(7.0, 6.0, 8.75) @(9.0, 6.5, 10.75) $PAL_BRASS "br" -rivets $true -seed 16))
# Side brass arrow shelf rest
[void]$els.Add((Add-JappaCube $pk $bmp "arrow_shelf" @(8.5, 7.0, 8.5) @(9.5, 7.5, 10.5) $PAL_BRASS "br_s" -seed 17))
# Upper riser-to-limb dark horn socket (no overlap with tilted limb face!)
[void]$els.Add((Add-JappaCube $pk $bmp "limb_socket_top" @(7.0, 10.5, 9.0) @(9.0, 11.5, 11.0) $PAL_HORN "hn" -rivets $true -seed 18))
[void]$els.Add((Add-JappaCube $pk $bmp "limb_socket_bot" @(7.0, 4.5, 9.0) @(9.0, 5.5, 11.0) $PAL_HORN "hn" -rivets $true -seed 19))

# Upper recurve limb: mid oak + dark horn laminate sweeping forward (-22.5 deg around X)
$rTopMid = RotSpec 8.0 11.5 9.75 "x" -22.5
[void]$els.Add((Add-JappaCube $pk $bmp "limb_top_oak" @(7.25, 11.5, 9.25) @(8.75, 16.0, 10.25) $PAL_OAK_WOOD "oak" -rot $rTopMid -woodGrain $true -seed 21 -inflate (-0.012)))
[void]$els.Add((Add-JappaCube $pk $bmp "limb_top_horn" @(7.5, 11.5, 10.25) @(8.5, 15.5, 10.75) $PAL_HORN "hn" -rot $rTopMid -seed 22 -inflate (-0.012)))
# Upper outer recurve siyah tip curving sharply forward (-45 deg) to meet string at z ~ 6.5
$rTopTip = RotSpec 8.0 15.2 8.2 "x" -45
[void]$els.Add((Add-JappaCube $pk $bmp "limb_top_siyah" @(7.5, 15.0, 7.75) @(8.5, 18.0, 8.75) $PAL_DARK_WOOD "dw" -rot $rTopTip -woodGrain $true -seed 23))
# Brass nock tip cap on upper limb
[void]$els.Add((Add-JappaCube $pk $bmp "nock_cap_top" @(7.25, 17.5, 7.5) @(8.75, 18.5, 9.0) $PAL_BRASS "br" -rot $rTopTip -seed 24))

# Lower recurve limb: mirrored (+22.5 deg around X)
$rBotMid = RotSpec 8.0 4.5 9.75 "x" 22.5
[void]$els.Add((Add-JappaCube $pk $bmp "limb_bot_oak" @(7.25, 0.0, 9.25) @(8.75, 4.5, 10.25) $PAL_OAK_WOOD "oak" -rot $rBotMid -woodGrain $true -seed 25 -inflate (-0.012)))
[void]$els.Add((Add-JappaCube $pk $bmp "limb_bot_horn" @(7.5, 0.5, 10.25) @(8.5, 4.5, 10.75) $PAL_HORN "hn" -rot $rBotMid -seed 26 -inflate (-0.012)))
# Lower outer recurve siyah tip (+45 deg around X)
$rBotTip = RotSpec 8.0 0.8 8.2 "x" 45
[void]$els.Add((Add-JappaCube $pk $bmp "limb_bot_siyah" @(7.5, -2.0, 7.75) @(8.5, 1.0, 8.75) $PAL_DARK_WOOD "dw" -rot $rBotTip -woodGrain $true -seed 27))
[void]$els.Add((Add-JappaCube $pk $bmp "nock_cap_bot" @(7.25, -2.5, 7.5) @(8.75, -1.5, 9.0) $PAL_BRASS "br" -rot $rBotTip -seed 28))

# Taut braided flax bowstring stretched straight across the WRONG (front) side!
[void]$els.Add((Add-JappaCube $pk $bmp "string_wrong_side" @(7.75, -1.5, 6.0) @(8.25, 17.5, 6.5) $PAL_FLAX "str" `
    -customPainters @{
        north = { param($b,$x,$y,$w,$h) Paint-BraidedString $b $x $y $w $h $PAL_FLAX }
        south = { param($b,$x,$y,$w,$h) Paint-BraidedString $b $x $y $w $h $PAL_FLAX }
        east  = { param($b,$x,$y,$w,$h) Paint-BraidedString $b $x $y $w $h $PAL_FLAX }
        west  = { param($b,$x,$y,$w,$h) Paint-BraidedString $b $x $y $w $h $PAL_FLAX }
    }))
# Serving wrap at arrow nock point
[void]$els.Add((Add-JappaCube $pk $bmp "string_serving" @(7.5, 7.0, 5.75) @(8.5, 9.0, 6.75) $PAL_CRIMSON "srv" -seed 29))

# Arrow pointed dead straight BACK toward the archer's face (+Z)!
[void]$els.Add((Add-JappaCube $pk $bmp "arrow_shaft" @(7.75, 7.75, 5.5) @(8.25, 8.25, 15.5) $PAL_OAK_WOOD "ash" -woodGrain $true -seed 31 -inflate (-0.012)))
# Crimson fletching feathers right at the front string side
[void]$els.Add((Add-JappaCube $pk $bmp "fletch_top" @(7.75, 8.25, 6.75) @(8.25, 9.25, 8.75) $PAL_CRIMSON "flt" `
    -customPainters @{
        east = { param($b,$x,$y,$w,$h) Paint-Feather $b $x $y $w $h }
        west = { param($b,$x,$y,$w,$h) Paint-Feather $b $x $y $w $h }
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "fletch_bot" @(7.75, 6.75, 6.75) @(8.25, 7.75, 8.75) $PAL_CRIMSON "flt" `
    -customPainters @{
        east = { param($b,$x,$y,$w,$h) Paint-Feather $b $x $y $w $h }
        west = { param($b,$x,$y,$w,$h) Paint-Feather $b $x $y $w $h }
    }))
# Brass ferrule behind glowing warning-red broadhead
[void]$els.Add((Add-JappaCube $pk $bmp "arrow_ferrule" @(7.5, 7.5, 15.0) @(8.5, 8.5, 15.5) $PAL_BRASS "br" -seed 32))
# Sculpted diamond-beveled glowing warning-red broadhead pointing AT THE USER (+Z)!
[void]$els.Add((Add-JappaCube $pk $bmp "broadhead_base" @(7.0, 7.5, 15.5) @(9.0, 8.5, 17.0) $PAL_RED_GLOW "bh" -light 11 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "broadhead_ridge" @(7.5, 7.0, 15.5) @(8.5, 9.0, 17.0) $PAL_RED_GLOW "bh2" -light 11 -glowCore $true -inflate (-0.008)))
[void]$els.Add((Add-JappaCube $pk $bmp "broadhead_tip" @(7.5, 7.5, 17.0) @(8.5, 8.5, 18.5) $PAL_RED_GLOW "bht" -light 13 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "broadhead_barb_l" @(6.5, 7.75, 15.0) @(7.5, 8.25, 16.5) $PAL_RED_GLOW "bhb" -light 10 -rot (RotSpec 7.5 8.0 16.0 "y" -22.5) -inflate (-0.008)))
[void]$els.Add((Add-JappaCube $pk $bmp "broadhead_barb_r" @(8.5, 7.75, 15.0) @(9.5, 8.25, 16.5) $PAL_RED_GLOW "bhb" -light 10 -rot (RotSpec 8.5 8.0 16.0 "y" 22.5) -inflate (-0.008)))

$modelBackBow = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/backwards_bow_atlas"; particle = "tomyen:item/backwards_bow_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(0, 90, -35); translation = @(0.5, 0, 0); scale = @(0.7, 0.7, 0.7) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.45, 0.45, 0.45) }
        fixed = [ordered]@{ rotation = @(0, 90, 0); translation = @(0, 0, 0); scale = @(0.7, 0.7, 0.7) }
        thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 1, 1); scale = @(0.85, 0.85, 0.85) }
        thirdperson_lefthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 1, 1); scale = @(0.85, 0.85, 0.85) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 5, 0); translation = @(1.5, 2, -1); scale = @(0.75, 0.75, 0.75) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, -5, 0); translation = @(1.5, 2, -1); scale = @(0.75, 0.75, 0.75) }
    }
}
Save-Model $modelBackBow "backwards_bow" $bmp "backwards_bow_atlas.png"

# ==============================================================================
# 2. SMART HOMING BOW (High-tech compound tactical homing bow)
# ==============================================================================
Write-Host "Building smart_homing_bow..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas
$els = New-Object System.Collections.ArrayList

# Skeletonized chamfered dark-titanium riser
[void]$els.Add((Add-JappaCube $pk $bmp "riser_grip_core" @(7.25, 4.5, 5.25) @(8.75, 11.5, 6.75) $PAL_TITANIUM "ti" -rivets $true -seed 41))
# Front beveled armor spine
[void]$els.Add((Add-JappaCube $pk $bmp "riser_front_rail" @(7.5, 4.0, 4.75) @(8.5, 12.0, 5.25) $PAL_CARBON "cb" -seed 42))
# Textured grip sleeve
[void]$els.Add((Add-JappaCube $pk $bmp "riser_grip_pad" @(7.0, 5.5, 5.75) @(9.0, 7.5, 7.25) $PAL_CARBON "grp" -inflate (-0.008) `
    -customPainters @{
        east = { param($b,$x,$y,$w,$h) Paint-Vents $b $x $y $w $h $PAL_CARBON $true }
        west = { param($b,$x,$y,$w,$h) Paint-Vents $b $x $y $w $h $PAL_CARBON $true }
    }))
# Glowing cyan telemetry strip embedded along riser side spine
[void]$els.Add((Add-JappaCube $pk $bmp "riser_cyan_strip" @(7.0, 8.0, 5.5) @(9.0, 10.5, 6.0) $PAL_CYAN_GLOW "cyn" -light 14 -glowCore $true -inflate (-0.008)))
# Glowing cyan arrow rest cradle
[void]$els.Add((Add-JappaCube $pk $bmp "arrow_rest_base" @(8.5, 7.5, 4.5) @(9.5, 8.0, 6.0) $PAL_BRASS "br" -seed 43))
[void]$els.Add((Add-JappaCube $pk $bmp "arrow_rest_glow" @(8.75, 8.0, 5.0) @(9.25, 8.5, 5.5) $PAL_CYAN_GLOW "cyn_r" -light 14 -glowCore $true))

# Copper/brass limb pocket clamps (top & bottom)
[void]$els.Add((Add-JappaCube $pk $bmp "pocket_top" @(7.0, 11.0, 5.0) @(9.0, 12.5, 7.0) $PAL_BRASS "br_p" -rivets $true -seed 44))
[void]$els.Add((Add-JappaCube $pk $bmp "pocket_bot" @(7.0, 3.5, 5.0) @(9.0, 5.0, 7.0) $PAL_BRASS "br_p" -rivets $true -seed 45))

# Twin split angled carbon-slate compound limbs (+22.5 upper / -22.5 lower -> sweep back toward +Z)
$rSmartTop = RotSpec 8.0 12.0 6.0 "x" 22.5
[void]$els.Add((Add-JappaCube $pk $bmp "limb_up_main" @(7.0, 12.0, 5.5) @(9.0, 17.5, 6.5) $PAL_CARBON "cb" -rot $rSmartTop -panelSeam $true -seed 46 -inflate (-0.008)))
[void]$els.Add((Add-JappaCube $pk $bmp "limb_up_spine" @(7.5, 12.5, 5.0) @(8.5, 17.0, 5.5) $PAL_TITANIUM "ti" -rot $rSmartTop -seed 47 -inflate (-0.008)))
[void]$els.Add((Add-JappaCube $pk $bmp "limb_up_accent" @(7.5, 13.5, 6.5) @(8.5, 16.0, 7.0) $PAL_COPPER "cu" -rot $rSmartTop -seed 48 -inflate (-0.008)))

$rSmartBot = RotSpec 8.0 4.0 6.0 "x" -22.5
[void]$els.Add((Add-JappaCube $pk $bmp "limb_dn_main" @(7.0, -1.5, 5.5) @(9.0, 4.0, 6.5) $PAL_CARBON "cb" -rot $rSmartBot -panelSeam $true -seed 49 -inflate (-0.008)))
[void]$els.Add((Add-JappaCube $pk $bmp "limb_dn_spine" @(7.5, -1.0, 5.0) @(8.5, 3.5, 5.5) $PAL_TITANIUM "ti" -rot $rSmartBot -seed 50 -inflate (-0.008)))
[void]$els.Add((Add-JappaCube $pk $bmp "limb_dn_accent" @(7.5, 0.0, 6.5) @(8.5, 2.5, 7.0) $PAL_COPPER "cu" -rot $rSmartBot -seed 51 -inflate (-0.008)))

# Sculpted octagonal eccentric pulley cams (layered square + 45-deg diamond + steel axle + glowing core)
[void]$els.Add((Add-JappaCube $pk $bmp "cam_top_wheel" @(7.25, 16.5, 7.5) @(8.75, 18.5, 9.5) $PAL_BRASS "cam" -seed 52))
[void]$els.Add((Add-JappaCube $pk $bmp "cam_top_oct" @(7.5, 16.5, 7.5) @(8.5, 18.5, 9.5) $PAL_COPPER "cam2" -rot (RotSpec 8.0 17.5 8.5 "x" 45) -inflate (-0.008) -seed 53))
[void]$els.Add((Add-JappaCube $pk $bmp "cam_top_axle" @(6.75, 17.25, 8.25) @(9.25, 17.75, 8.75) $PAL_CYAN_GLOW "cyn_ax" -light 12 -glowCore $true))

[void]$els.Add((Add-JappaCube $pk $bmp "cam_bot_wheel" @(7.25, -2.5, 7.5) @(8.75, -0.5, 9.5) $PAL_BRASS "cam" -seed 54))
[void]$els.Add((Add-JappaCube $pk $bmp "cam_bot_oct" @(7.5, -2.5, 7.5) @(8.5, -0.5, 9.5) $PAL_COPPER "cam2" -rot (RotSpec 8.0 -1.5 8.5 "x" 45) -inflate (-0.008) -seed 55))
[void]$els.Add((Add-JappaCube $pk $bmp "cam_bot_axle" @(6.75, -1.75, 8.25) @(9.25, -1.25, 8.75) $PAL_CYAN_GLOW "cyn_ax" -light 12 -glowCore $true))

# Plasma cyan main bowstring + subtle parallel power-bus cables
[void]$els.Add((Add-JappaCube $pk $bmp "energy_string" @(7.75, -1.5, 9.0) @(8.25, 17.5, 9.5) $PAL_CYAN_GLOW "es" -light 15 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "bus_cable_l" @(7.0, -1.0, 8.0) @(7.5, 17.0, 8.5) $PAL_TITANIUM "cbl" -seed 56))

# Forward tactical stabilizer rod + copper damper + glowing tip
[void]$els.Add((Add-JappaCube $pk $bmp "stab_mount" @(7.25, 5.0, 4.0) @(8.75, 6.5, 5.0) $PAL_BRASS "br" -seed 57))
[void]$els.Add((Add-JappaCube $pk $bmp "stab_rod" @(7.5, 5.25, 1.5) @(8.5, 6.25, 4.0) $PAL_CARBON "cb" -seed 58))
[void]$els.Add((Add-JappaCube $pk $bmp "stab_tip_ring" @(7.25, 5.0, 1.0) @(8.75, 6.5, 1.5) $PAL_BRASS "br_t" -seed 59))
[void]$els.Add((Add-JappaCube $pk $bmp "stab_tip_glow" @(7.5, 5.25, 0.5) @(8.5, 6.25, 1.0) $PAL_CYAN_GLOW "cyn_t" -light 13 -glowCore $true))

# Holographic targeting optic hood & crosshair screen!
[void]$els.Add((Add-JappaCube $pk $bmp "sight_arm" @(7.5, 9.0, 2.5) @(8.5, 10.0, 5.0) $PAL_TITANIUM "ti" -seed 60))
[void]$els.Add((Add-JappaCube $pk $bmp "sight_hood_top" @(6.75, 11.0, 1.5) @(9.25, 11.5, 3.0) $PAL_CARBON "cb" -seed 61))
[void]$els.Add((Add-JappaCube $pk $bmp "sight_hood_bot" @(6.75, 8.5, 1.5) @(9.25, 9.0, 3.0) $PAL_CARBON "cb" -seed 62))
[void]$els.Add((Add-JappaCube $pk $bmp "sight_hood_l" @(6.5, 8.5, 1.5) @(7.0, 11.5, 3.0) $PAL_TITANIUM "ti" -seed 63))
[void]$els.Add((Add-JappaCube $pk $bmp "sight_hood_r" @(9.0, 8.5, 1.5) @(9.5, 11.5, 3.0) $PAL_TITANIUM "ti" -seed 64))
[void]$els.Add((Add-JappaCube $pk $bmp "holo_screen" @(7.0, 9.0, 2.0) @(9.0, 11.0, 2.5) $PAL_CYAN_GLOW "holo" -light 15 `
    -customPainters @{
        north = { param($b,$x,$y,$w,$h)
            Paint-Screen $b $x $y $w $h "#0e2933" "#144252" "#21677a" "#3be8e8" "#b8ffff" $false
            # Crosshair reticle dots
            $cx = [int]($w / 2); $cy = [int]($h / 2)
            $hi = HexColor "#d6ffff"
            Set-Px $b ($x+$cx) ($y+$cy) $hi
            Set-Px $b ($x+$cx-1) ($y+$cy) $hi
            Set-Px $b ($x+$cx+1) ($y+$cy) $hi
            Set-Px $b ($x+$cx) ($y+$cy-1) $hi
            Set-Px $b ($x+$cx) ($y+$cy+1) $hi
        }
        south = { param($b,$x,$y,$w,$h)
            Paint-Screen $b $x $y $w $h "#0e2933" "#144252" "#21677a" "#3be8e8" "#b8ffff" $false
            $cx = [int]($w / 2); $cy = [int]($h / 2)
            $hi = HexColor "#d6ffff"
            Set-Px $b ($x+$cx) ($y+$cy) $hi
            Set-Px $b ($x+$cx-1) ($y+$cy) $hi
            Set-Px $b ($x+$cx+1) ($y+$cy) $hi
            Set-Px $b ($x+$cx) ($y+$cy-1) $hi
            Set-Px $b ($x+$cx) ($y+$cy+1) $hi
        }
    }))
# Micro homing antenna tilted back (+22.5 deg) flush on top of hood
[void]$els.Add((Add-JappaCube $pk $bmp "homing_antenna" @(8.75, 11.5, 2.5) @(9.25, 13.5, 3.0) $PAL_BRASS "ant" -rot (RotSpec 9.0 11.5 2.75 "x" 22.5) -seed 65))

# Laser lock-on emitter pod (below optic, glowing crimson diode!)
[void]$els.Add((Add-JappaCube $pk $bmp "laser_housing" @(7.25, 7.25, 3.5) @(8.75, 8.25, 5.0) $PAL_COPPER "cu" -seed 66))
[void]$els.Add((Add-JappaCube $pk $bmp "laser_diode" @(7.5, 7.5, 3.0) @(8.5, 8.0, 3.5) $PAL_RED_GLOW "ld" -light 15 -glowCore $true))

$modelSmartBow = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/smart_homing_bow_atlas"; particle = "tomyen:item/smart_homing_bow_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(0, 90, -35); translation = @(0.5, 0, 0); scale = @(0.75, 0.75, 0.75) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.45, 0.45, 0.45) }
        fixed = [ordered]@{ rotation = @(0, 90, 0); translation = @(0, 0, 0); scale = @(0.75, 0.75, 0.75) }
        thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 1, 1); scale = @(0.85, 0.85, 0.85) }
        thirdperson_lefthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 1, 1); scale = @(0.85, 0.85, 0.85) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 5, 0); translation = @(1.5, 2, 0); scale = @(0.75, 0.75, 0.75) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, -5, 0); translation = @(1.5, 2, 0); scale = @(0.75, 0.75, 0.75) }
    }
}
Save-Model $modelSmartBow "smart_homing_bow" $bmp "smart_homing_bow_atlas.png"

# ==============================================================================
# 3. SEVEN HANDLED SWORD (Epic forged greatsword with 7 full ornate hilts!)
# ==============================================================================
Write-Host "Building seven_handled_sword..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas
$els = New-Object System.Collections.ArrayList

# Forged-steel diamond-beveled broadsword blade
[void]$els.Add((Add-JappaCube $pk $bmp "blade_core" @(6.5, 7.0, 7.5) @(9.5, 23.0, 8.5) $PAL_STEEL_SW "st" -diagSheen $true -seed 71))
# Central dark fuller spine ridge (recessed visual contrast!)
[void]$els.Add((Add-JappaCube $pk $bmp "blade_fuller" @(7.5, 7.5, 7.25) @(8.5, 22.0, 8.75) $PAL_STEEL_DRK "sd" -panelSeam $false -seed 72))
# Tapered razor tip (layered steps + clean angled shoulder bevels)
[void]$els.Add((Add-JappaCube $pk $bmp "blade_taper_1" @(7.0, 23.0, 7.5) @(9.0, 25.5, 8.5) $PAL_STEEL_SW "st" -seed 73))
[void]$els.Add((Add-JappaCube $pk $bmp "blade_taper_2" @(7.5, 25.5, 7.75) @(8.5, 27.5, 8.25) $PAL_STEEL_SW "st2" -seed 74))
[void]$els.Add((Add-JappaCube $pk $bmp "blade_edge_l" @(6.75, 22.75, 7.75) @(7.75, 25.75, 8.25) $PAL_STEEL_SW "st_e" -rot (RotSpec 7.0 23.0 8.0 "z" -22.5) -inflate (-0.014) -seed 75))
[void]$els.Add((Add-JappaCube $pk $bmp "blade_edge_r" @(8.25, 22.75, 7.75) @(9.25, 25.75, 8.25) $PAL_STEEL_SW "st_e" -rot (RotSpec 9.0 23.0 8.0 "z" 22.5) -inflate (-0.014) -seed 76))

# Ornate stepped brass & dark-iron crossguard with central ruby medallion
[void]$els.Add((Add-JappaCube $pk $bmp "crossguard_bar" @(3.5, 5.75, 7.0) @(12.5, 7.25, 9.0) $PAL_STEEL_DRK "cg" -rivets $true -seed 77))
[void]$els.Add((Add-JappaCube $pk $bmp "crossguard_center" @(6.0, 5.5, 6.75) @(10.0, 7.5, 9.25) $PAL_BRASS "br" -rivets $true -seed 78))
[void]$els.Add((Add-JappaCube $pk $bmp "crossguard_gem" @(7.25, 5.75, 6.5) @(8.75, 7.25, 9.5) $PAL_RUBY "rb" -light 6 -glowCore $true))

# HANDLE 1: Main bottom hilt + brass collar + ribbed leather + jeweled pommel (RUBY)
[void]$els.Add((Add-JappaCube $pk $bmp "h1_collar" @(7.0, 4.75, 7.0) @(9.0, 5.5, 9.0) $PAL_BRASS "br" -seed 80))
[void]$els.Add((Add-JappaCube $pk $bmp "h1_grip" @(7.25, 0.75, 7.25) @(8.75, 4.75, 8.75) $PAL_LEATHER "lth" `
    -customPainters @{
        north = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $false }
        south = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $false }
        east  = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $false }
        west  = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $false }
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "h1_pommel" @(6.75, -0.75, 6.75) @(9.25, 0.75, 9.25) $PAL_BRASS "br_p" -seed 81))
[void]$els.Add((Add-JappaCube $pk $bmp "h1_gem" @(7.25, -1.5, 7.25) @(8.75, -0.75, 8.75) $PAL_RUBY "gm_r" -light 8 -glowCore $true))

# HANDLE 2: Left crossguard handle (SAPPHIRE pommel)
[void]$els.Add((Add-JappaCube $pk $bmp "h2_collar" @(3.0, 5.5, 7.0) @(3.75, 7.5, 9.0) $PAL_BRASS "br" -seed 82))
[void]$els.Add((Add-JappaCube $pk $bmp "h2_grip" @(0.0, 5.75, 7.25) @(3.0, 7.25, 8.75) $PAL_LEATHER "lth_h" `
    -customPainters @{
        north = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        south = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        up    = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        down  = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "h2_pommel" @(-1.0, 5.5, 7.0) @(0.0, 7.5, 9.0) $PAL_BRASS "br_s" -seed 83))
[void]$els.Add((Add-JappaCube $pk $bmp "h2_gem" @(-1.5, 6.0, 7.5) @(-1.0, 7.0, 8.5) $PAL_SAPPHIRE "gm_b" -light 6 -glowCore $true))

# HANDLE 3: Right crossguard handle (EMERALD pommel)
[void]$els.Add((Add-JappaCube $pk $bmp "h3_collar" @(12.25, 5.5, 7.0) @(13.0, 7.5, 9.0) $PAL_BRASS "br" -seed 84))
[void]$els.Add((Add-JappaCube $pk $bmp "h3_grip" @(13.0, 5.75, 7.25) @(16.0, 7.25, 8.75) $PAL_LEATHER "lth_h" `
    -customPainters @{
        north = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        south = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        up    = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        down  = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "h3_pommel" @(16.0, 5.5, 7.0) @(17.0, 7.5, 9.0) $PAL_BRASS "br_s" -seed 85))
[void]$els.Add((Add-JappaCube $pk $bmp "h3_gem" @(17.0, 6.0, 7.5) @(17.5, 7.0, 8.5) $PAL_EMERALD_GLOW "gm_e" -light 6 -glowCore $true))

# HANDLE 4: Mid-left angled blade handle (+22.5 deg around Z, AMETHYST pommel!)
$rH4 = RotSpec 6.75 12.75 8.0 "z" 22.5
[void]$els.Add((Add-JappaCube $pk $bmp "h4_collar" @(6.0, 12.0, 7.0) @(7.0, 13.5, 9.0) $PAL_BRASS "br_m" -rot $rH4 -inflate (-0.008) -seed 86))
[void]$els.Add((Add-JappaCube $pk $bmp "h4_grip" @(2.5, 12.0, 7.25) @(6.0, 13.5, 8.75) $PAL_LEATHER "lth_h2" -rot $rH4 -inflate (-0.008) `
    -customPainters @{
        north = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        south = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        up    = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        down  = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "h4_pommel" @(1.5, 11.75, 7.0) @(2.5, 13.75, 9.0) $PAL_BRASS "br_s" -rot $rH4 -seed 87))
[void]$els.Add((Add-JappaCube $pk $bmp "h4_gem" @(1.0, 12.25, 7.5) @(1.5, 13.25, 8.5) $PAL_AMETHYST "gm_a" -rot $rH4 -light 6 -glowCore $true))

# HANDLE 5: High-right angled blade handle (-22.5 deg around Z, AMBER/GOLD pommel!)
$rH5 = RotSpec 9.25 17.25 8.0 "z" -22.5
[void]$els.Add((Add-JappaCube $pk $bmp "h5_collar" @(9.0, 16.5, 7.0) @(10.0, 18.0, 9.0) $PAL_BRASS "br_m" -rot $rH5 -inflate (-0.008) -seed 88))
[void]$els.Add((Add-JappaCube $pk $bmp "h5_grip" @(10.0, 16.5, 7.25) @(13.5, 18.0, 8.75) $PAL_LEATHER "lth_h2" -rot $rH5 -inflate (-0.008) `
    -customPainters @{
        north = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        south = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        up    = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        down  = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "h5_pommel" @(13.5, 16.25, 7.0) @(14.5, 18.25, 9.0) $PAL_BRASS "br_s" -rot $rH5 -seed 89))
[void]$els.Add((Add-JappaCube $pk $bmp "h5_gem" @(14.5, 16.75, 7.5) @(15.0, 17.75, 8.5) $PAL_GOLD_GEM "gm_g" -rot $rH5 -light 6 -glowCore $true))

# HANDLE 6: Front flat blade handle (-Z side, CYAN pommel!)
[void]$els.Add((Add-JappaCube $pk $bmp "h6_collar" @(7.0, 14.25, 6.75) @(9.0, 15.75, 7.5) $PAL_BRASS "br_f" -seed 90))
[void]$els.Add((Add-JappaCube $pk $bmp "h6_grip" @(7.25, 14.25, 3.25) @(8.75, 15.75, 6.75) $PAL_LEATHER "lth_z" `
    -customPainters @{
        east = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        west = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        up   = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $false }
        down = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $false }
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "h6_pommel" @(7.0, 14.0, 2.25) @(9.0, 16.0, 3.25) $PAL_BRASS "br_z" -seed 91))
[void]$els.Add((Add-JappaCube $pk $bmp "h6_gem" @(7.5, 14.5, 1.75) @(8.5, 15.5, 2.25) $PAL_CYAN_GLOW "gm_c" -light 8 -glowCore $true))

# HANDLE 7: Back flat blade handle (+Z side, CRIMSON pommel!)
[void]$els.Add((Add-JappaCube $pk $bmp "h7_collar" @(7.0, 9.75, 8.5) @(9.0, 11.25, 9.25) $PAL_BRASS "br_f" -seed 92))
[void]$els.Add((Add-JappaCube $pk $bmp "h7_grip" @(7.25, 9.75, 9.25) @(8.75, 11.25, 12.75) $PAL_LEATHER "lth_z" `
    -customPainters @{
        east = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        west = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $true }
        up   = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $false }
        down = { param($b,$x,$y,$w,$h) Paint-LeatherWrap $b $x $y $w $h $PAL_LEATHER $false }
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "h7_pommel" @(7.0, 9.5, 12.75) @(9.0, 11.5, 13.75) $PAL_BRASS "br_z" -seed 93))
[void]$els.Add((Add-JappaCube $pk $bmp "h7_gem" @(7.5, 10.0, 13.75) @(8.5, 11.0, 14.25) $PAL_CRIMSON "gm_cr" -light 6 -glowCore $true))

$modelSevenSword = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/seven_handled_sword_atlas"; particle = "tomyen:item/seven_handled_sword_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(0, 0, -45); translation = @(0, -1, 0); scale = @(0.65, 0.65, 0.65) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.45, 0.45, 0.45) }
        fixed = [ordered]@{ rotation = @(0, 180, -45); translation = @(0, -1, 0); scale = @(0.75, 0.75, 0.75) }
        thirdperson_righthand = [ordered]@{ rotation = @(0, 90, 0); translation = @(0, 3.5, 1); scale = @(0.85, 0.85, 0.85) }
        thirdperson_lefthand = [ordered]@{ rotation = @(0, -90, 0); translation = @(0, 3.5, 1); scale = @(0.85, 0.85, 0.85) }
        firstperson_righthand = [ordered]@{ rotation = @(-12, 90, 0); translation = @(1.5, 3, 1); scale = @(0.75, 0.75, 0.75) }
        firstperson_lefthand = [ordered]@{ rotation = @(-12, -90, 0); translation = @(1.5, 3, 1); scale = @(0.75, 0.75, 0.75) }
    }
}
Save-Model $modelSevenSword "seven_handled_sword" $bmp "seven_handled_sword_atlas.png"

# ==============================================================================
# 4. EDIBLE IRON BOOTS (Riveted sabaton boots + comical wafer-iron chomp!)
# ==============================================================================
Write-Host "Building edible_iron_boots..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas
$els = New-Object System.Collections.ArrayList

# Helper to paint golden crispy wafer-biscuit interior cross-section (continuous, NO dark box borders!)
$paintWafer = { param($b,$x,$y,$w,$h)
    $c0 = HexColor "#854f20"; $c1 = HexColor "#b57431"; $c2 = HexColor "#d99d4c"; $c3 = HexColor "#f0c675"; $c4 = HexColor "#fce5ad"
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $wafer = (($j % 2) -eq 0)
            $n = SmoothHash $i $j 91
            $col = if ($wafer) {
                if ($n -gt 0.58) { $c4 } else { $c3 }
            } else {
                if ($n -gt 0.62) { $c2 } elseif ($n -gt 0.35) { $c1 } else { $c0 }
            }
            Set-Px $b ($x+$i) ($y+$j) $col
        }
    }
}

# --- LEFT BOOT (INTACT, x = 1.5..6.5) ---
[void]$els.Add((Add-JappaCube $pk $bmp "l_sole" @(1.75, 2.0, 4.0) @(6.75, 3.0, 12.0) $PAL_IRON_SOLE "sl" -seed 101))
[void]$els.Add((Add-JappaCube $pk $bmp "l_heel_step" @(2.0, 1.5, 9.0) @(6.5, 2.0, 12.0) $PAL_IRON_SOLE "sl_h" -seed 102))
[void]$els.Add((Add-JappaCube $pk $bmp "l_foot_main" @(2.0, 3.0, 6.0) @(6.5, 6.0, 11.5) $PAL_IRON_BOOT "ib" -seed 103))
# Articulated angled medieval sabaton toe cap (+22.5 deg slopes nose DOWN toward -Z!)
[void]$els.Add((Add-JappaCube $pk $bmp "l_toe_lame" @(2.25, 3.5, 4.0) @(6.25, 5.5, 6.0) $PAL_STEEL_SW "ts" -rot (RotSpec 4.25 4.25 6.0 "x" 22.5) -inflate (-0.012) -seed 104))
[void]$els.Add((Add-JappaCube $pk $bmp "l_toe_tip" @(2.5, 3.0, 3.5) @(6.0, 4.5, 5.0) $PAL_IRON_BOOT "ib_t" -seed 105))
# Overlapping instep lame ridge
[void]$els.Add((Add-JappaCube $pk $bmp "l_instep_ridge" @(2.5, 5.5, 6.0) @(6.0, 6.5, 7.5) $PAL_STEEL_SW "ts_r" -rot (RotSpec 4.25 6.0 7.0 "x" 22.5) -inflate (-0.012) -seed 106))
# Shin greave shaft
[void]$els.Add((Add-JappaCube $pk $bmp "l_shaft" @(2.0, 6.0, 7.0) @(6.5, 11.0, 11.5) $PAL_IRON_BOOT "ib_sh" -panelSeam $true -seed 107))
# Brass side ankle strap & buckle
[void]$els.Add((Add-JappaCube $pk $bmp "l_strap" @(1.75, 6.75, 6.75) @(6.75, 7.75, 11.75) $PAL_LEATHER "lth_s" -seed 108))
[void]$els.Add((Add-JappaCube $pk $bmp "l_buckle" @(1.5, 6.5, 8.25) @(2.0, 8.0, 9.75) $PAL_BRASS "bkl" -seed 109))
# Flared rolled cuff collar + dark recessed interior (well below rim -> 0 z-fight!)
[void]$els.Add((Add-JappaCube $pk $bmp "l_cuff_front" @(1.75, 10.5, 6.75) @(6.75, 11.5, 7.75) $PAL_STEEL_SW "cf" -seed 110))
[void]$els.Add((Add-JappaCube $pk $bmp "l_cuff_back" @(1.75, 10.5, 10.75) @(6.75, 11.5, 11.75) $PAL_STEEL_SW "cf" -seed 111))
[void]$els.Add((Add-JappaCube $pk $bmp "l_cuff_l" @(1.75, 10.5, 7.75) @(2.75, 11.5, 10.75) $PAL_IRON_BOOT "cf_s" -seed 112))
[void]$els.Add((Add-JappaCube $pk $bmp "l_cuff_r" @(5.75, 10.5, 7.75) @(6.75, 11.5, 10.75) $PAL_IRON_BOOT "cf_s" -seed 113))
[void]$els.Add((Add-JappaCube $pk $bmp "l_interior" @(2.75, 9.75, 7.75) @(5.75, 10.75, 10.75) $PAL_IRON_SOLE "int" -seed 114 -inflate (-0.012)))

# --- RIGHT BOOT (COMICALLY BITTEN! x = 9.25..14.25) ---
[void]$els.Add((Add-JappaCube $pk $bmp "r_sole_bitten" @(9.25, 2.0, 6.5) @(14.25, 3.0, 12.0) $PAL_IRON_SOLE "sl" -seed 115))
[void]$els.Add((Add-JappaCube $pk $bmp "r_heel_step" @(9.5, 1.5, 9.0) @(14.0, 2.0, 12.0) $PAL_IRON_SOLE "sl_h" -seed 116))
# Intact rear heel & shin shaft
[void]$els.Add((Add-JappaCube $pk $bmp "r_shaft" @(9.5, 3.0, 8.5) @(14.0, 11.0, 11.5) $PAL_IRON_BOOT "ib_sh" -panelSeam $true -seed 117))
# Remaining chewed left edge of toe
[void]$els.Add((Add-JappaCube $pk $bmp "r_toe_remnant" @(9.5, 3.0, 6.5) @(11.5, 5.5, 8.5) $PAL_IRON_BOOT "ib_r" -seed 118))
# Chewed metallic lip fragments framing the chomp!
[void]$els.Add((Add-JappaCube $pk $bmp "r_chomp_lip_l" @(11.5, 3.0, 7.5) @(12.0, 4.5, 8.5) $PAL_STEEL_SW "lip" -seed 119))
[void]$els.Add((Add-JappaCube $pk $bmp "r_chomp_lip_r" @(13.5, 3.0, 7.5) @(14.0, 6.0, 8.5) $PAL_STEEL_SW "lip" -seed 120))
# Exposed GOLDEN-BROWN CRISPY WAFER-IRON interior inside the giant bite notch!
[void]$els.Add((Add-JappaCube $pk $bmp "bite_wafer_low" @(11.5, 3.0, 7.0) @(13.5, 5.0, 8.5) $PAL_WAFFLE "wf" -inflate (-0.008) `
    -customPainters @{
        north = $paintWafer; east = $paintWafer; west = $paintWafer; up = $paintWafer
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "bite_wafer_mid" @(10.0, 5.0, 7.5) @(13.5, 8.0, 8.5) $PAL_WAFFLE "wf2" -inflate (-0.008) `
    -customPainters @{
        north = $paintWafer; east = $paintWafer; west = $paintWafer; up = $paintWafer; down = $paintWafer
    }))
[void]$els.Add((Add-JappaCube $pk $bmp "bite_wafer_upper" @(10.5, 8.0, 8.0) @(13.0, 9.5, 8.5) $PAL_CRUMB "wf3" -inflate (-0.008) `
    -customPainters @{ north = $paintWafer; up = $paintWafer }))
# Brass ankle strap & buckle on intact rear half
[void]$els.Add((Add-JappaCube $pk $bmp "r_strap" @(9.25, 6.75, 8.5) @(14.25, 7.75, 11.75) $PAL_LEATHER "lth_s" -seed 121))
[void]$els.Add((Add-JappaCube $pk $bmp "r_buckle" @(14.0, 6.5, 9.25) @(14.5, 8.0, 10.75) $PAL_BRASS "bkl" -seed 122))
# Flared rolled cuff collar + recessed interior
[void]$els.Add((Add-JappaCube $pk $bmp "r_cuff_front" @(9.25, 10.5, 8.25) @(14.25, 11.5, 9.25) $PAL_STEEL_SW "cf" -seed 123))
[void]$els.Add((Add-JappaCube $pk $bmp "r_cuff_back" @(9.25, 10.5, 10.75) @(14.25, 11.5, 11.75) $PAL_STEEL_SW "cf" -seed 124))
[void]$els.Add((Add-JappaCube $pk $bmp "r_cuff_l" @(9.25, 10.5, 9.25) @(10.25, 11.5, 10.75) $PAL_IRON_BOOT "cf_s" -seed 125))
[void]$els.Add((Add-JappaCube $pk $bmp "r_cuff_r" @(13.25, 10.5, 9.25) @(14.25, 11.5, 10.75) $PAL_IRON_BOOT "cf_s" -seed 126))
[void]$els.Add((Add-JappaCube $pk $bmp "r_interior" @(10.25, 9.75, 9.25) @(13.25, 10.75, 10.75) $PAL_IRON_SOLE "int" -seed 127 -inflate (-0.012)))

# Scattered crunchy golden-brown wafer crumbs & 1 metallic flake!
[void]$els.Add((Add-JappaCube $pk $bmp "crumb_1" @(11.5, 1.5, 4.0) @(12.5, 2.5, 5.0) $PAL_CRUMB "crm" -rot (RotSpec 12.0 2.0 4.5 "y" 22.5) -seed 128))
[void]$els.Add((Add-JappaCube $pk $bmp "crumb_2" @(13.0, 1.5, 5.0) @(14.0, 2.0, 6.0) $PAL_WAFFLE "crm2" -rot (RotSpec 13.5 1.75 5.5 "y" -22.5) -seed 129))
[void]$els.Add((Add-JappaCube $pk $bmp "crumb_3" @(10.0, 1.5, 4.5) @(10.5, 2.0, 5.0) $PAL_CRUMB "crm3" -rot (RotSpec 10.25 1.75 4.75 "y" 45) -seed 130))
[void]$els.Add((Add-JappaCube $pk $bmp "iron_flake" @(12.5, 1.5, 3.0) @(13.5, 2.0, 3.5) $PAL_STEEL_SW "flk" -rot (RotSpec 13.0 1.75 3.25 "y" 22.5) -seed 131))

$modelBoots = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{ "0" = "tomyen:item/edible_iron_boots_atlas"; particle = "tomyen:item/edible_iron_boots_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(24, 145, 0); translation = @(0, 0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 135, 0); translation = @(0, 1.5, 1); scale = @(0.55, 0.55, 0.55) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 135, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
        firstperson_lefthand = [ordered]@{ rotation = @(10, -135, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
    }
}
Save-Model $modelBoots "edible_iron_boots" $bmp "edible_iron_boots_atlas.png"

# ==============================================================================
# 5. FISH FISH FISH (Absurdly majestic 3-fish stacked diagonal club/sword!)
# ==============================================================================
Write-Host "Building fish_fish_fish..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas
$els = New-Object System.Collections.ArrayList

# Custom Mojang-style smooth fish scale & crisp glossy eye painters
$paintFishScales = { param($b,$x,$y,$w,$h,$palA,$palB)
    $ca = @($palA | ForEach-Object { HexColor $_ })
    $cb = @($palB | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            # Dorsal (local -X -> small i) rich teal-blue grading softly into silver belly (large i)
            $t = if ($w -gt 1) { $i / [double]($w - 1) } else { 0.5 }
            $wave = [Math]::Sin((($i + $j) * 0.85)) * 0.35 + ((SmoothHash $i $j 77) - 0.5) * 0.65
            # Soft diagonal fish-scale sheen band (NO dark waffle holes!)
            $diagSh = if ((($i + $j) % 4) -eq 0) { 0.45 } else { 0.0 }
            $usePal = if ($t -lt 0.62) { $ca } else { $cb }
            $val = 2.6 + (0.4 - $t * 0.6) + $wave + $diagSh
            # Subtle curved dark gill stripe near the head (low j)
            if ($j -eq 1 -and $t -gt 0.15 -and $t -lt 0.85) { $val -= 0.9 }
            if ($j -eq 2 -and ($t -gt 0.35 -and $t -lt 0.65)) { $val -= 0.6 }
            $idx = [int][Math]::Round((ClampVal $val 1 4))
            Set-Px $b ($x+$i) ($y+$j) $usePal[$idx]
        }
    }
}

$paintFishEye = { param($b,$x,$y,$w,$h)
    $wht = HexColor "#edf5fc"; $blu = HexColor "#aac6de"; $drk = HexColor "#0f1724"; $glint = HexColor "#ffffff"
    if ($w -le 2 -or $h -le 2) {
        # Crisp readable 2x2 cartoon fish eye (dark pupil + white specular glint!)
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $col = if ($i -eq 0 -and $j -eq 0) { $glint } elseif ($i -eq 0 -and $j -eq 1) { $drk } else { $wht }
                Set-Px $b ($x+$i) ($y+$j) $col
            }
        }
    } else {
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $col = if ($i -eq 0 -and $j -eq 0) { $glint }
                       elseif ($i -le ($w - 2) -and $j -ge 1 -and $j -le ($h - 1)) { $drk }
                       elseif ($j -eq ($h - 1)) { $blu }
                       else { $wht }
                Set-Px $b ($x+$i) ($y+$j) $col
            }
        }
        Set-Px $b ($x + $w - 1) ($y + 0) $glint
    }
}

$paintFishFin = { param($b,$x,$y,$w,$h)
    $c0 = HexColor "#2c5f7d"; $c1 = HexColor "#4d8eb0"; $c2 = HexColor "#cf9142"; $c3 = HexColor "#f2c66d"
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $rib = (($i % 2) -eq 0)
            $tip = ($j -eq 0 -or $j -eq ($h - 1))
            $col = if ($tip) { if ($rib) { $c3 } else { $c2 } } else { if ($rib) { $c1 } else { $c0 } }
            Set-Px $b ($x+$i) ($y+$j) $col
        }
    }
}

# Helper to add one complete sculpted fish centered at ($cx, $cy, 8.0) tilted -45 deg around Z
function Add-SculptedFish {
    param(
        [string]$prefix,
        [double]$cx, [double]$cy,
        [double]$bw, [double]$bh, [double]$bd,   # body width(X dorsal-belly), height(Y tail-mouth), depth(Z)
        [double]$eyeSize,
        [double]$tailLen,
        [string[]]$mainPal
    )
    $rotBody = RotSpec $cx $cy 8.0 "z" -45
    $scalePainters = @{
        east  = { param($b,$x,$y,$w,$h) & $paintFishScales $b $x $y $w $h $mainPal $PAL_FISH_BELLY }
        west  = { param($b,$x,$y,$w,$h) & $paintFishScales $b $x $y $w $h $mainPal $PAL_FISH_BELLY }
        north = { param($b,$x,$y,$w,$h) & $paintFishScales $b $x $y $w $h $mainPal $PAL_FISH_BELLY }
        south = { param($b,$x,$y,$w,$h) & $paintFishScales $b $x $y $w $h $mainPal $PAL_FISH_BELLY }
    }
    $eyePainters = @{
        north = $paintFishEye; south = $paintFishEye
    }
    $finPainters = @{
        north = $paintFishFin; south = $paintFishFin; east = $paintFishFin; west = $paintFishFin
    }

    # Main plump body
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_body" `
        @(($cx - $bw/2), ($cy - $bh/2), (8.0 - $bd/2)) `
        @(($cx + $bw/2), ($cy + $bh/2), (8.0 + $bd/2)) `
        $mainPal "${prefix}_bd" -rot $rotBody -customPainters $scalePainters))

    # Tapered belly keel (+X side in local frame)
    $bellyW = [Math]::Max(0.5, [Math]::Round(($bw * 0.25) * 2) / 2)
    $bellyH = [Math]::Max(1.0, [Math]::Round(($bh * 0.70) * 2) / 2)
    $bellyD = [Math]::Max(1.0, [Math]::Round(($bd * 0.70) * 2) / 2)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_belly" `
        @(($cx + $bw/2 - 0.5), ($cy - $bellyH/2), (8.0 - $bellyD/2)) `
        @(($cx + $bw/2 + $bellyW - 0.5), ($cy + $bellyH/2), (8.0 + $bellyD/2)) `
        $PAL_FISH_BELLY "${prefix}_bl" -rot $rotBody -inflate (-0.008) -seed 141))

    # Raised dorsal hump (-X side in local frame)
    $dorsH = [Math]::Max(1.0, [Math]::Round(($bh * 0.65) * 2) / 2)
    $dorsD = [Math]::Max(1.0, [Math]::Round(($bd * 0.65) * 2) / 2)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_dorsal_hump" `
        @(($cx - $bw/2 - 0.5), ($cy - $dorsH/2), (8.0 - $dorsD/2)) `
        @(($cx - $bw/2), ($cy + $dorsH/2), (8.0 + $dorsD/2)) `
        $mainPal "${prefix}_dh" -rot $rotBody -inflate (-0.008) -seed 142))

    # Finned dorsal ridge with amber-gold tips (-X side)
    $dfH = [Math]::Max(1.0, [Math]::Round(($bh * 0.50) * 2) / 2)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_dorsal_fin" `
        @(($cx - $bw/2 - 1.5), ($cy - $dfH/2), 7.75) `
        @(($cx - $bw/2 - 0.5), ($cy + $dfH/2), 8.25) `
        $PAL_FISH_FIN "${prefix}_df" -rot $rotBody -customPainters $finPainters))

    # Snout collar & open mouth cavity (+Y side in local frame)
    $snW = [Math]::Max(1.0, [Math]::Round(($bw * 0.72) * 2) / 2)
    $snD = [Math]::Max(1.0, [Math]::Round(($bd * 0.75) * 2) / 2)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_snout" `
        @(($cx - $snW/2), ($cy + $bh/2 - 0.5), (8.0 - $snD/2)) `
        @(($cx + $snW/2), ($cy + $bh/2 + 1.0), (8.0 + $snD/2)) `
        $mainPal "${prefix}_sn" -rot $rotBody -inflate (-0.008) -seed 143))
    $mW = [Math]::Max(0.5, [Math]::Round(($snW * 0.55) * 2) / 2)
    $mD = [Math]::Max(0.5, [Math]::Round(($snD * 0.55) * 2) / 2)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_mouth_hole" `
        @(($cx - $mW/2), ($cy + $bh/2 + 0.5), (8.0 - $mD/2)) `
        @(($cx + $mW/2), ($cy + $bh/2 + 1.0), (8.0 + $mD/2)) `
        $PAL_FISH_MOUTH "${prefix}_mh" -rot $rotBody -seed 144))

    # Glossy protruding eyes (north & south faces near snout)
    $eyY = $cy + $bh/2 - $eyeSize - 0.25
    $eyX = $cx - $bw/2 + $eyeSize/2 + 0.5
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_eyes" `
        @(($eyX - $eyeSize/2), $eyY, (8.0 - $bd/2 - 0.5)) `
        @(($eyX + $eyeSize/2), ($eyY + $eyeSize), (8.0 + $bd/2 + 0.5)) `
        $PAL_FISH_BELLY "${prefix}_ey" -rot $rotBody -customPainters $eyePainters))

    # Paired side pectoral fins (+X lower flank, amber-tipped)
    $pfLen = [Math]::Max(1.0, [Math]::Round(($bw * 0.35) * 2) / 2)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_pec_fin" `
        @(($cx + $bw/2 - 0.25), ($cy - 0.5), 7.75) `
        @(($cx + $bw/2 + $pfLen - 0.25), ($cy + 0.5), 8.25) `
        $PAL_FISH_FIN "${prefix}_pf" -rot $rotBody -customPainters $finPainters))

    # Rear tail peduncle (-Y side)
    $pdW = [Math]::Max(1.0, [Math]::Round(($bw * 0.48) * 2) / 2)
    $pdD = [Math]::Max(1.0, [Math]::Round(($bd * 0.48) * 2) / 2)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_peduncle" `
        @(($cx - $pdW/2), ($cy - $bh/2 - 0.5), (8.0 - $pdD/2)) `
        @(($cx + $pdW/2), ($cy - $bh/2 + 0.5), (8.0 + $pdD/2)) `
        $mainPal "${prefix}_pd" -rot $rotBody -inflate (-0.008) -seed 145))

    # EXACT SYMMETRIC FORKED V-TAIL around the -45 deg diagonal!
    # Tail pivot in world space: offset (0, -bh/2 - 0.5) rotated -45 deg -> (-d*0.7071, -d*0.7071)
    $tOff = ($bh / 2.0 + 0.5) * 0.70710678
    $tpx = [Math]::Round(($cx - $tOff) * 2) / 2
    $tpy = [Math]::Round(($cy - $tOff) * 2) / 2
    $fwT = [Math]::Max(1.0, [Math]::Round(($pdW * 0.65) * 2) / 2)
    # Lobe 1: vertical -Y rotated -22.5 deg (points steeper down-left)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_tail_lobe_a" `
        @(($tpx - $fwT/2), ($tpy - $tailLen), 7.75) `
        @(($tpx + $fwT/2), $tpy, 8.25) `
        $PAL_FISH_FIN "${prefix}_tl" -rot (RotSpec $tpx $tpy 8.0 "z" -22.5) -customPainters $finPainters -inflate (-0.008)))
    # Lobe 2: horizontal -X rotated +22.5 deg (slightly inset Z -> ZERO z-fighting!)
    [void]$els.Add((Add-JappaCube $pk $bmp "${prefix}_tail_lobe_b" `
        @(($tpx - $tailLen), ($tpy - $fwT/2), 7.75) `
        @($tpx, ($tpy + $fwT/2), 8.25) `
        $PAL_FISH_FIN "${prefix}_tl" -rot (RotSpec $tpx $tpy 8.0 "z" 22.5) -customPainters $finPainters -inflate (-0.022)))
}

# 1) Small GRIP FISH (tail bottom-left, mouth biting straight into middle fish's tail!)
Add-SculptedFish -prefix "grip_fish" -cx 3.5 -cy 3.5 -bw 2.0 -bh 4.0 -bd 2.0 -eyeSize 1.0 -tailLen 2.0 -mainPal $PAL_FISH_BLUE
# 2) Medium MIDDLE FISH (ocean-teal shimmer contrast!)
Add-SculptedFish -prefix "mid_fish" -cx 9.0 -cy 9.0 -bw 3.0 -bh 5.0 -bd 3.0 -eyeSize 1.0 -tailLen 2.5 -mainPal $PAL_FISH_TEAL
# 3) Absurdly chonky BOSS CLUB FISH (massive sculpted crown jewel at the tip!)
Add-SculptedFish -prefix "club_fish" -cx 16.0 -cy 16.0 -bw 5.0 -bh 7.0 -bd 4.0 -eyeSize 1.5 -tailLen 3.5 -mainPal $PAL_FISH_BLUE

$modelFish = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    gui_light = "front"
    textures = [ordered]@{ "0" = "tomyen:item/fish_fish_fish_atlas"; particle = "tomyen:item/fish_fish_fish_atlas" }
    elements = $els
    display = [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(0, -90, 55); translation = @(0, 4.0, 0.5); scale = @(0.85, 0.85, 0.85) }
        thirdperson_lefthand = [ordered]@{ rotation = @(0, 90, -55); translation = @(0, 4.0, 0.5); scale = @(0.85, 0.85, 0.85) }
        firstperson_righthand = [ordered]@{ rotation = @(0, -90, 25); translation = @(1.13, 3.2, 1.13); scale = @(0.68, 0.68, 0.68) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 90, -25); translation = @(1.13, 3.2, 1.13); scale = @(0.68, 0.68, 0.68) }
        gui = [ordered]@{ rotation = @(0, 0, 0); translation = @(-2.325, -1.793, 0); scale = @(0.723, 0.723, 0.723) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(-1.163, 1.104, 0); scale = @(0.361, 0.361, 0.361) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(2.325, -1.793, 0); scale = @(0.723, 0.723, 0.723) }
    }
}
Save-Model $modelFish "fish_fish_fish" $bmp "fish_fish_fish_atlas.png"

Write-Host "`nALL 5 NOVELTY ITEM MODELS BUILT & AUDITED SUCCESSFULLY!" -ForegroundColor Green
