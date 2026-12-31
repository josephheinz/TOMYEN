# ==============================================================================
# Build Script: shrimp_pistol (All 7 animation frames: base + f1..f6)
# Mojang Jappa Sculpted Crustacean Pistol — Strict 2.000 px/voxel (128x128 atlas)
# Audit-Model 0 violations enforced on ALL 7 model JSONs!
# Preserves exact display transforms, SP_MUZZLE=-3.9, SP_BY=10.0, SP_GRIP, SP_TRAVEL=1.8
# Leaves shrimp_pistol_flash_0..2.json untouched!
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir   = "C:\Users\unima\github\TOMYEN"
$beforeDir = Join-Path $rootDir "docs\art-overhaul\before\models\item"
$texDir    = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir    = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $texDir | Out-Null
New-Item -ItemType Directory -Force -Path $modDir | Out-Null

# Shelf packer for 128x128 atlas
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
        [int]$seed = 1, [bool]$rivets = $false, [bool]$softBevel = $true,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$diagSheen = $true,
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
        if ($aoBottom -and ($dir -in @("north","south","east","west"))) { $key += "_aob" }
        if ($aoTop -and ($dir -in @("north","south","east","west"))) { $key += "_aot" }
        $r = Pack-Rect $pk $pw $ph $key
        if ($r.isNew) {
            Paint-JappaPlate $bmp $r.x $r.y $pw $ph $pal -seed ($seed + $pw*3 + $ph*7) `
                -rivets ($rivets -and $pw -ge 4 -and $ph -ge 4) `
                -diagSheen $diagSheen -softBevel $softBevel `
                -aoBottom ($aoBottom -and ($dir -in @("north","south","east","west"))) `
                -aoTop ($aoTop -and ($dir -in @("north","south","east","west")))
        }
        $faces[$dir] = FaceObj (Make-UV $r.x $r.y $pw $ph)
    }
    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

function Move-Elems($elems, [double]$dx = 0, [double]$dy = 0, [double]$dz = 0) {
    $out = New-Object System.Collections.ArrayList
    foreach ($el in $elems) {
        $f = @([Math]::Round($el.from[0] + $dx, 4), [Math]::Round($el.from[1] + $dy, 4), [Math]::Round($el.from[2] + $dz, 4))
        $t = @([Math]::Round($el.to[0]   + $dx, 4), [Math]::Round($el.to[1]   + $dy, 4), [Math]::Round($el.to[2]   + $dz, 4))
        $n = [ordered]@{ name = $el.name; from = $f; to = $t }
        if ($el.Contains("light_emission")) { $n["light_emission"] = $el["light_emission"] }
        if ($el.Contains("rotation")) {
            $or = $el["rotation"]
            $n["rotation"] = [ordered]@{
                axis = $or["axis"]; angle = $or["angle"]
                origin = @([Math]::Round($or["origin"][0] + $dx, 4), [Math]::Round($or["origin"][1] + $dy, 4), [Math]::Round($or["origin"][2] + $dz, 4))
            }
        }
        $n["faces"] = $el["faces"]
        [void]$out.Add($n)
    }
    return $out
}

# ==============================================================================
# Palettes (Authentic Mojang Jappa Coral Crustacean + Brass + Creamy Belly)
# ==============================================================================
$PAL_CORAL   = @("#732622", "#aa3e30", "#db5d42", "#f28c63", "#ffc19c") # Glossy coral-orange carapace
$PAL_CORAL_D = @("#5e1e1c", "#8f3228", "#bd4a36", "#d97050", "#f2a17e") # Deep segment shell
$PAL_CREAM   = @("#a67159", "#cc977c", "#e8b99c", "#f7d8c0", "#fff0e0") # Creamy peach underside plates
$PAL_BRASS   = @("#593f16", "#876324", "#b58b36", "#d9b152", "#f5da84") # Flared ornate brass nozzle & guard
$PAL_EYE     = @("#090c10", "#11181f", "#18242e", "#263a47", "#b5f2ed") # Glossy obsidian stalk eye

# Custom Painter: Segmented glossy crustacean carapace flanks (overlapping curved plates!)
function Paint-CarapaceSide($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$flip = $false) {
    $c = @($PAL_CORAL | ForEach-Object { HexColor $_ })
    $cr = @($PAL_CREAM | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $u = if ($flip) { ($rw - 1 - $i) } else { $i }
            # Soft rounded overlapping coral carapace plates (authentic Mojang Jappa style!)
            $shift = if ($j -eq ($rh - 1)) { 1 } else { 0 }
            $sIdx = ($u + $shift) % 4
            if ($j -eq ($rh - 1)) {
                # Smooth creamy peach scalloped belly rim
                $col = if ($sIdx -eq 0) { $cr[1] } elseif ($sIdx -eq 3) { $cr[3] } else { $cr[2] }
            } elseif ($j -eq 0) {
                # Soft glossy dorsal highlight
                $col = if ($sIdx -eq 0) { $c[2] } elseif ($sIdx -eq 2) { $c[4] } else { $c[3] }
            } elseif ($sIdx -eq 0) {
                # Gentle terracotta segment overlap seam (no harsh dark bars!)
                $col = $c[1]
            } elseif ($sIdx -eq 3) {
                # Soft warm highlight rim before seam
                $col = if ($j -eq 1) { $c[4] } else { $c[3] }
            } else {
                # Smooth warm coral-orange carapace plate
                $col = if ($j -eq 1) { $c[3] } else { $c[2] }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

# Custom Painter: Segmented dorsal carapace top (arched glossy coral ridge)
function Paint-CarapaceTop($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $c = @($PAL_CORAL | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $seg = $j % 4
            $mid = [Math]::Abs($i - ($rw - 1) / 2.0)
            if ($seg -eq 0) { $col = $c[1] }
            elseif ($seg -eq 3) { $col = if ($mid -lt 1.5) { $c[4] } else { $c[3] } }
            elseif ($mid -lt 1.0) { $col = $c[4] }
            elseif ($mid -gt ($rw * 0.35)) { $col = $c[1] }
            else { $col = $c[2] }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

# Custom Painter: Fanned translucent coral shrimp tail fin blade (sight blade)
function Paint-TailFin($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $c = @($PAL_CORAL | ForEach-Object { HexColor $_ })
    $cr = @($PAL_CREAM | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $rib = (($i % 2) -eq 0)
            if ($j -eq 0) { $col = if ($i -eq 1) { $cr[4] } else { $cr[3] } }
            elseif ($j -eq 1) { $col = if ($rib) { $c[4] } else { $cr[2] } }
            elseif ($j -eq ($rh - 1)) { $col = $c[1] }
            else { $col = if ($rib) { $c[3] } else { $c[2] } }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

# Custom Painter: Brass bubble nozzle bore face (north)
function Paint-BubbleBore($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $br = @($PAL_BRASS | ForEach-Object { HexColor $_ })
    $boreDark = HexColor "#120d0e"
    $boreMid  = HexColor "#2e1c1a"
    $cx = ($rw - 1) / 2.0; $cy = ($rh - 1) / 2.0
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
            if ($d -lt 1.35) { $col = $boreDark }
            elseif ($d -lt 2.0) { $col = $boreMid }
            elseif ($d -lt 2.75) { $col = if ($j -lt $cy) { $br[4] } elseif ($i -lt $cx) { $br[3] } else { $br[1] } }
            else { $col = if ($j -eq 0) { $br[4] } elseif ($j -eq ($rh - 1)) { $br[0] } else { $br[2] } }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

# Custom Painter: Glossy black stalk eye face with crisp white specular glint
function Paint-EyeFace($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $e = @($PAL_EYE | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ($i -eq 0 -and $j -eq 0) { $col = HexColor "#ffffff" }
            elseif ($i -eq 1 -and $j -eq 0) { $col = $e[4] }
            elseif ($j -eq ($rh - 1)) { $col = $e[1] }
            else { $col = $e[0] }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

# ==============================================================================
# Build Atlas & Model Geometry
# ==============================================================================
$pk  = New-Packer 128 128
$bmp = New-Atlas 128 128

$static = New-Object System.Collections.ArrayList

# --- Creamy underside lower receiver / belly frame ---
[void]$static.Add((Add-Cube $pk $bmp "belly_frame" @(7.0, 8.0, -1.5) @(9.0, 9.5, 6.0) $PAL_CREAM "cream_belly" -seed 11 -aoTop $true))
# Forward chin taper (gives cute curved shrimp head nose!)
[void]$static.Add((Add-Cube $pk $bmp "rostrum_chin" @(7.0, 8.5, -2.5) @(9.0, 9.5, -1.5) $PAL_CREAM "cream_chin" -seed 12))
# Underside scalloped pleopod keel tabs
[void]$static.Add((Add-Cube $pk $bmp "belly_keel_1" @(7.5, 7.5, -0.5) @(8.5, 8.0, 1.0) $PAL_CREAM "cream_keel" -seed 13))
[void]$static.Add((Add-Cube $pk $bmp "belly_keel_2" @(7.5, 7.5, 1.5)  @(8.5, 8.0, 2.5) $PAL_CREAM "cream_keel" -seed 14))

# --- Coral inner barrel neck (connects frame to brass bubble muzzle) ---
[void]$static.Add((Add-Cube $pk $bmp "barrel_neck" @(7.0, 9.0, -2.5) @(9.0, 11.0, -1.0) $PAL_CORAL "coral_neck" -seed 15))
# Tiny sculpted cheek plate flare wrapping front snout (cleanly clear of rostrum_chin to eliminate z-fighting!)
[void]$static.Add((Add-Cube $pk $bmp "cheek_l" @(6.25, 9.5, -1.5) @(6.75, 11.0, 0.0) $PAL_CORAL_D "coral_cheek" -seed 16 -rot (Make-Rot "y" 22.5 @(6.75, 10.25, -1.5)) -inflate (-0.012)))
[void]$static.Add((Add-Cube $pk $bmp "cheek_r" @(9.25, 9.5, -1.5) @(9.75, 11.0, 0.0) $PAL_CORAL_D "coral_cheek" -seed 17 -rot (Make-Rot "y" -22.5 @(9.25, 10.25, -1.5)) -inflate (-0.012)))

# --- Brass Bubble Barrel Nozzle (muzzle face at z = -4.0, bore centered on y=10.0!) ---
# Narrow throat ring (z = -3.0..-2.5)
[void]$static.Add((Add-Cube $pk $bmp "muzzle_throat" @(7.0, 9.0, -3.0) @(9.0, 11.0, -2.5) $PAL_BRASS "brass_throat" -seed 20))
# Flared brass bell lip (z = -4.0..-3.0) — crisp octagonal bubble horn!
$boreFace = New-CustomFace $pk $bmp 5 5 "bubble_bore_5x5" { param($b,$x,$y,$w,$h) Paint-BubbleBore $b $x $y $w $h }
[void]$static.Add((Add-Cube $pk $bmp "muzzle_bell" @(6.75, 8.75, -4.0) @(9.25, 11.25, -3.0) $PAL_BRASS "brass_bell" -seed 21 -customFaces @{ north = $boreFace }))
[void]$static.Add((Add-Cube $pk $bmp "muzzle_ring_oct" @(7.0, 9.0, -3.5) @(9.0, 11.0, -3.0) $PAL_BRASS "brass_oct" -seed 22 -rot (Make-Rot "z" 45 @(8.0, 10.0, -3.25)) -inflate (-0.008) -skipFaces @("north","south")))
# Tiny front bubble sight bead on nozzle top
[void]$static.Add((Add-Cube $pk $bmp "front_bead" @(7.75, 11.25, -3.75) @(8.25, 11.75, -3.25) $PAL_BRASS "brass_bead" -seed 23))

# --- Twin Glossy Black Stalk Eyes (cute iconic shrimp silhouette on the front!) ---
[void]$static.Add((Add-Cube $pk $bmp "eye_stalk_l" @(6.5, 11.0, -2.0) @(7.0, 12.0, -1.5) $PAL_CORAL "coral_stalk" -seed 24 -rot (Make-Rot "z" 22.5 @(7.0, 11.0, -1.75)) -inflate (-0.008)))
[void]$static.Add((Add-Cube $pk $bmp "eye_stalk_r" @(9.0, 11.0, -2.0) @(9.5, 12.0, -1.5) $PAL_CORAL "coral_stalk" -seed 25 -rot (Make-Rot "z" -22.5 @(9.0, 11.0, -1.75)) -inflate (-0.008)))
$eyeFace = New-CustomFace $pk $bmp 2 2 "eye_front_2x2" { param($b,$x,$y,$w,$h) Paint-EyeFace $b $x $y $w $h }
$eyeDark = New-CustomFace $pk $bmp 2 2 "eye_dark_2x2" { param($b,$x,$y,$w,$h)
    $e = @($PAL_EYE | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            Set-Px $b ($x + $i) ($y + $j) $(if ($j -eq 0 -and $i -eq 0) { $e[2] } elseif ($j -eq 0) { $e[1] } else { $e[0] })
        }
    }
}
[void]$static.Add((Add-Cube $pk $bmp "eye_orb_l" @(6.0, 12.0, -2.5) @(7.0, 13.0, -1.5) $PAL_EYE "eye_orb" -seed 26 -rot (Make-Rot "z" 22.5 @(7.0, 11.0, -1.75)) -inflate (-0.008) -customFaces @{ north = $eyeFace; south = $eyeDark; east = $eyeDark; west = $eyeDark; up = $eyeDark; down = $eyeDark }))
[void]$static.Add((Add-Cube $pk $bmp "eye_orb_r" @(9.0, 12.0, -2.5) @(10.0, 13.0, -1.5) $PAL_EYE "eye_orb" -seed 27 -rot (Make-Rot "z" -22.5 @(9.0, 11.0, -1.75)) -inflate (-0.008) -customFaces @{ north = $eyeFace; south = $eyeDark; east = $eyeDark; west = $eyeDark; up = $eyeDark; down = $eyeDark }))

# --- Brass Trigger Guard & Trigger (ornate rounded loop) ---
[void]$static.Add((Add-Cube $pk $bmp "guard_front"  @(7.75, 6.5, 1.5) @(8.25, 8.0, 2.0) $PAL_BRASS "brass_guard" -seed 30))
[void]$static.Add((Add-Cube $pk $bmp "guard_bottom" @(7.75, 6.0, 2.0) @(8.25, 6.5, 4.5) $PAL_BRASS "brass_guard" -seed 31))
[void]$static.Add((Add-Cube $pk $bmp "guard_corner" @(7.75, 6.0, 1.5) @(8.25, 6.5, 2.0) $PAL_BRASS "brass_guard" -seed 32))
[void]$static.Add((Add-Cube $pk $bmp "trigger_blade" @(7.75, 6.75, 3.0) @(8.25, 8.0, 3.5) $PAL_BRASS "brass_trig" -seed 33 -rot (Make-Rot "x" -22.5 @(8.0, 8.0, 3.25)) -inflate (-0.008)))

# --- Curved Shrimp-Tail Trigger Grip (4 sculpted overlapping coral segments!) ---
# Curves gracefully downward and back, stepped cleanly to avoid coplanar z-fighting!
[void]$static.Add((Add-Cube $pk $bmp "tail_grip_1" @(7.0, 6.5, 4.0) @(9.0, 8.5, 6.5) $PAL_CORAL "coral_grip" -seed 40 -rot (Make-Rot "x" -22.5 @(8.0, 8.0, 5.25)) -inflate (-0.012)))
[void]$static.Add((Add-Cube $pk $bmp "tail_grip_1_b" @(7.25, 6.5, 3.5) @(8.75, 8.0, 4.0) $PAL_CREAM "cream_grip" -seed 41 -rot (Make-Rot "x" -22.5 @(8.0, 8.0, 5.25)) -inflate (-0.018)))

[void]$static.Add((Add-Cube $pk $bmp "tail_grip_2" @(7.0, 5.0, 4.5) @(9.0, 7.0, 7.0) $PAL_CORAL_D "coral_grip2" -seed 42 -rot (Make-Rot "x" -22.5 @(8.0, 6.5, 5.75)) -inflate (-0.035)))
[void]$static.Add((Add-Cube $pk $bmp "tail_grip_2_b" @(7.25, 5.0, 4.0) @(8.75, 6.5, 4.5) $PAL_CREAM "cream_grip" -seed 43 -rot (Make-Rot "x" -22.5 @(8.0, 6.5, 5.75)) -inflate (-0.04)))

[void]$static.Add((Add-Cube $pk $bmp "tail_grip_3" @(7.25, 3.5, 4.75) @(8.75, 5.5, 6.75) $PAL_CORAL "coral_grip3" -seed 44 -inflate (-0.008)))
[void]$static.Add((Add-Cube $pk $bmp "tail_grip_3_b" @(7.5, 3.5, 4.25) @(8.5, 5.0, 4.75) $PAL_CREAM "cream_grip" -seed 45 -inflate (-0.012)))

# Curled tail-tip heel cap (brass/coral butt plate curving forward!)
[void]$static.Add((Add-Cube $pk $bmp "tail_grip_4" @(7.25, 2.5, 4.0) @(8.75, 3.5, 6.0) $PAL_CORAL_D "coral_grip4" -seed 46 -rot (Make-Rot "x" 22.5 @(8.0, 3.5, 5.0)) -inflate (-0.012)))
[void]$static.Add((Add-Cube $pk $bmp "tail_heel_cap" @(7.25, 2.0, 3.75) @(8.75, 2.5, 5.25) $PAL_BRASS "brass_cap" -seed 47 -rot (Make-Rot "x" 22.5 @(8.0, 3.5, 5.0)) -inflate (-0.02)))

# ==============================================================================
# Moving Slide Assembly (slides +dz = 0..1.8 across frames f0..f6!)
# ==============================================================================
$slide = New-Object System.Collections.ArrayList

# Main segmented coral-orange carapace slide (15 x 4 px flanks!)
$sideW = New-CustomFace $pk $bmp 15 4 "carapace_side_w" { param($b,$x,$y,$w,$h) Paint-CarapaceSide $b $x $y $w $h $false }
$sideE = New-CustomFace $pk $bmp 15 4 "carapace_side_e" { param($b,$x,$y,$w,$h) Paint-CarapaceSide $b $x $y $w $h $true }
$topF  = New-CustomFace $pk $bmp 6 15 "carapace_top_6x15" { param($b,$x,$y,$w,$h) Paint-CarapaceTop $b $x $y $w $h }
[void]$slide.Add((Add-Cube $pk $bmp "carapace_slide" @(6.5, 9.5, -1.0) @(9.5, 11.5, 6.5) $PAL_CORAL "coral_slide" -seed 50 `
    -customFaces @{ west = $sideW; east = $sideE; up = $topF }))

# Dorsal ridge armor plates (sculpted stepping crest!)
[void]$slide.Add((Add-Cube $pk $bmp "dorsal_plate_1" @(7.0, 11.5, -0.5) @(9.0, 12.0, 1.5) $PAL_CORAL "coral_dors1" -seed 51))
[void]$slide.Add((Add-Cube $pk $bmp "dorsal_plate_2" @(7.0, 11.5, 3.5)  @(9.0, 12.0, 5.5) $PAL_CORAL "coral_dors2" -seed 52))
# Brass loading gate hatch on top center (preserved at SP_PORT ~ z=2.8, y=11.6)
[void]$slide.Add((Add-Cube $pk $bmp "loading_gate" @(7.5, 11.5, 1.75) @(8.5, 12.0, 3.25) $PAL_BRASS "brass_gate" -seed 53 -rivets $false))

# Delicate fanned shrimp tail fins as rear iron sights! (Swept back at -45 deg on X axis!)
$finFace = New-CustomFace $pk $bmp 3 5 "tail_fin_3x5" { param($b,$x,$y,$w,$h) Paint-TailFin $b $x $y $w $h }
$finSide = New-CustomFace $pk $bmp 1 5 "tail_fin_edge" { param($b,$x,$y,$w,$h)
    $cr = @($PAL_CREAM | ForEach-Object { HexColor $_ })
    $c  = @($PAL_CORAL | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $h; $j++) { Set-Px $b $x ($y + $j) $(if ($j -eq 0) { $cr[4] } else { $c[2] }) }
}
# Left & Right rear sight tail fans (swept backward at +45 on X tilts TOP backward +Z, clear V-notch between blades!)
[void]$slide.Add((Add-Cube $pk $bmp "tail_sight_l" @(6.25, 11.5, 5.5) @(7.75, 14.0, 6.0) $PAL_CORAL "tail_fin" -seed 54 `
    -rot (Make-Rot "x" 45 @(7.0, 11.5, 5.75)) -inflate (-0.008) `
    -customFaces @{ north = $finFace; south = $finFace; east = $finSide; west = $finSide }))
[void]$slide.Add((Add-Cube $pk $bmp "tail_sight_r" @(8.25, 11.5, 5.5) @(9.75, 14.0, 6.0) $PAL_CORAL "tail_fin" -seed 55 `
    -rot (Make-Rot "x" 45 @(9.0, 11.5, 5.75)) -inflate (-0.008) `
    -customFaces @{ north = $finFace; south = $finFace; east = $finSide; west = $finSide }))

# Center telson spike between tail fins (forms authentic 3-blade shrimp tail iron sight notch!)
[void]$slide.Add((Add-Cube $pk $bmp "tail_telson" @(7.75, 11.5, 5.5) @(8.25, 12.5, 6.0) $PAL_CORAL_D "coral_telson" -seed 56 -rot (Make-Rot "x" 45 @(8.0, 11.5, 5.75)) -inflate (-0.008)))

# Brass rear racking knob (preserved at SP_WORK ~ z=7.0, y=10.4)
[void]$slide.Add((Add-Cube $pk $bmp "rack_knob" @(7.5, 10.0, 6.5) @(8.5, 11.0, 7.0) $PAL_BRASS "brass_knob" -seed 57))

# Save 128x128 Atlas
$bmp.Save((Join-Path $texDir "shrimp_pistol.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()

# Load preserved display transforms from before/
$beforeJson = Get-Content (Join-Path $beforeDir "shrimp_pistol.json") -Raw | ConvertFrom-Json
$displays = $beforeJson.display

# Emit ALL 7 frames: shrimp_pistol.json (f0) + shrimp_pistol_f1..f6.json
$SP_TRAVEL = 1.8
$FRAMES = 6
for ($k = 0; $k -le $FRAMES; $k++) {
    $dz = [Math]::Round($SP_TRAVEL * $k / $FRAMES, 4)
    $movedSlide = Move-Elems $slide 0 0 $dz
    $elems = New-Object System.Collections.ArrayList
    foreach ($e in $static) { [void]$elems.Add($e) }
    foreach ($e in $movedSlide) { [void]$elems.Add($e) }

    $id = if ($k -eq 0) { "shrimp_pistol" } else { "shrimp_pistol_f$k" }
    $m = [ordered]@{
        credit       = "tomyen $id - Mojang Jappa overhaul (build_shrimp_pistol.ps1)"
        texture_size = @(128, 128)
        textures     = [ordered]@{
            "0"      = "tomyen:item/shrimp_pistol"
            particle = "tomyen:item/shrimp_pistol"
        }
        elements     = $elems
        display      = $displays
    }
    Audit-Model $m $id
    Save-Utf8NoBom (Join-Path $modDir "$id.json") ($m | ConvertTo-Json -Depth 14)
}
Write-Host "Successfully built shrimp_pistol (base + f1..f6) with 128x128 Jappa atlas!" -ForegroundColor Cyan
