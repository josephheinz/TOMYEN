# ==============================================================================
# Build Script: 5 Ranged Item Fusions — Hero-Tier Mojang Jappa 128x128 3D Models
#   1. chum_cannon       (Fish Gun + Remington 870)
#   2. harpoon_hookshot  (Grapple Claw + Harpoon Gun)
#   3. holy_ray          (Crucifix + Ray Gun)
#   4. feather_duster    (Shrimp Pistol + Crow Feather)
#   5. soul_gale         (Leaf Blower + Soul Vacuum)
#
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, valid numeric
# angles {-45, -22.5, 0, 22.5, 45}, coordinates within [-16, 32], calm
# rivet-free Mojang Jappa shading, true zero-spike octagons, mirrored side
# details, and 0 Audit-Model violations enforced!
# ==============================================================================
$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$rootDir   = Split-Path -Parent (Split-Path -Parent $scriptDir)
. (Join-Path $rootDir "tools\jappa_3d_helpers.ps1")

$texDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $texDir, $modDir | Out-Null

# ==============================================================================
# Shared Packer & Geometry Helpers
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
    return [ordered]@{ axis = $axis; angle = [double]$angle; origin = @([double]$origin[0], [double]$origin[1], [double]$origin[2]) }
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

# Creates a matched pair @{ west = FaceObj; east = FaceObj } where east is horizontally mirrored
# so asymmetric side details (eyes, ejection ports, gills) always face the exact same world -Z front!
function New-SideFacePair($pk, $bmp, [int]$pw, [int]$ph, [string]$key, [scriptblock]$painter) {
    $rw = Pack-Rect $pk $pw $ph "${key}_w"
    if ($rw.isNew) { & $painter $bmp $rw.x $rw.y $pw $ph }
    $re = Pack-Rect $pk $pw $ph "${key}_e"
    if ($re.isNew) {
        for ($j = 0; $j -lt $ph; $j++) {
            for ($i = 0; $i -lt $pw; $i++) {
                $col = $bmp.GetPixel($rw.x + $i, $rw.y + $j)
                $bmp.SetPixel($re.x + ($pw - 1 - $i), $re.y + $j, $col)
            }
        }
    }
    return @{ west = (FaceObj (Make-UV $rw.x $rw.y $pw $ph)); east = (FaceObj (Make-UV $re.x $re.y $pw $ph)) }
}

function Assert-CoordBounds($elements, [string]$label) {
    foreach ($el in $elements) {
        foreach ($v in @($el.from[0], $el.from[1], $el.from[2], $el.to[0], $el.to[1], $el.to[2])) {
            if ($v -lt -16.0 -or $v -gt 32.0) {
                throw "BOUND VIOLATION [$label] $($el.name): coord=$v outside [-16, 32]"
            }
        }
        $dx = [Math]::Abs(($el.to[0] - $el.from[0]))
        $dy = [Math]::Abs(($el.to[1] - $el.from[1]))
        $dz = [Math]::Abs(($el.to[2] - $el.from[2]))
        foreach ($dim in @($dx, $dy, $dz)) {
            $rem = [Math]::Abs(($dim * 2.0) - [Math]::Round($dim * 2.0))
            if ($rem -gt 0.05) {
                throw "HALF-VOXEL VIOLATION [$label] $($el.name): dim=$dim not multiple of 0.5"
            }
        }
    }
}

function Add-Cube {
    param(
        $pk, $bmp, [string]$name, [double[]]$from, [double[]]$to, [string[]]$pal,
        [string]$matKey = "mat", $rot = $null, [int]$light = 0, [double]$inflate = 0.0,
        [int]$seed = 1, [bool]$softBevel = $true, [bool]$woodGrain = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$diagSheen = $true,
        [bool]$panelSeam = $false, [bool]$verdigris = $false, [bool]$glowCore = $false,
        [bool]$ventsH = $false, [bool]$ventsV = $false,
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
            if ($glowCore) {
                Paint-GlowCore $bmp $r.x $r.y $pw $ph $pal
            } elseif ($ventsH) {
                Paint-Vents $bmp $r.x $r.y $pw $ph $pal -horizontal $true
            } elseif ($ventsV) {
                Paint-Vents $bmp $r.x $r.y $pw $ph $pal -horizontal $false
            } else {
                Paint-JappaPlate $bmp $r.x $r.y $pw $ph $pal -seed ($seed + $pw * 3 + $ph * 7) `
                    -rivets $false -panelSeam ($panelSeam -and $pw -ge 8) -verdigris $verdigris `
                    -diagSheen $diagSheen -softBevel $softBevel -woodGrain $woodGrain `
                    -aoBottom ($aoBottom -and ($dir -in @("north","south","east","west"))) `
                    -aoTop ($aoTop -and ($dir -in @("north","south","east","west")))
            }
        }
        $faces[$dir] = FaceObj (Make-UV $r.x $r.y $pw $ph)
    }
    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

# True zero-spike 8-sided octagonal prism along Z (4 overlapping D x F slabs: 0 deg & 45 deg)
function Add-OctZ {
    param(
        $elems, $pk, $bmp, [string]$prefix, [double]$cx, [double]$cy, [double]$z0, [double]$z1,
        [double]$diam, [double]$facet, [string[]]$pal, [string]$matKey, [int]$seed = 10, [int]$light = 0,
        [string[]]$skipEnds = $null
    )
    $hd = $diam / 2.0; $hf = $facet / 2.0; $cz = ($z0 + $z1) / 2.0
    $rot45 = Make-Rot "z" 45 @($cx, $cy, $cz)
    [void]$elems.Add((Add-Cube $pk $bmp "${prefix}_h" @(($cx - $hd), ($cy - $hf), $z0) @(($cx + $hd), ($cy + $hf), $z1) $pal $matKey -seed $seed -light $light -skipFaces $skipEnds))
    [void]$elems.Add((Add-Cube $pk $bmp "${prefix}_v" @(($cx - $hf), ($cy - $hd), $z0) @(($cx + $hf), ($cy + $hd), $z1) $pal $matKey -seed ($seed+1) -light $light -inflate (-0.004) -skipFaces $skipEnds))
    [void]$elems.Add((Add-Cube $pk $bmp "${prefix}_d1" @(($cx - $hd), ($cy - $hf), $z0) @(($cx + $hd), ($cy + $hf), $z1) $pal $matKey -seed ($seed+2) -light $light -rot $rot45 -inflate (-0.008) -skipFaces $skipEnds))
    [void]$elems.Add((Add-Cube $pk $bmp "${prefix}_d2" @(($cx - $hf), ($cy - $hd), $z0) @(($cx + $hf), ($cy + $hd), $z1) $pal $matKey -seed ($seed+3) -light $light -rot $rot45 -inflate (-0.011) -skipFaces $skipEnds))
}

# True zero-spike 8-sided octagonal drum along X (4 overlapping D x F slabs: 0 deg & 45 deg)
function Add-OctX {
    param(
        $elems, $pk, $bmp, [string]$prefix, [double]$x0, [double]$x1, [double]$cy, [double]$cz,
        [double]$diam, [double]$facet, [string[]]$pal, [string]$matKey, [int]$seed = 10, [int]$light = 0,
        [string[]]$skipEnds = $null
    )
    $hd = $diam / 2.0; $hf = $facet / 2.0; $cx = ($x0 + $x1) / 2.0
    $rot45 = Make-Rot "x" 45 @($cx, $cy, $cz)
    [void]$elems.Add((Add-Cube $pk $bmp "${prefix}_h" @($x0, ($cy - $hf), ($cz - $hd)) @($x1, ($cy + $hf), ($cz + $hd)) $pal $matKey -seed $seed -light $light -skipFaces $skipEnds))
    [void]$elems.Add((Add-Cube $pk $bmp "${prefix}_v" @($x0, ($cy - $hd), ($cz - $hf)) @($x1, ($cy + $hd), ($cz + $hf)) $pal $matKey -seed ($seed+1) -light $light -inflate (-0.004) -skipFaces $skipEnds))
    [void]$elems.Add((Add-Cube $pk $bmp "${prefix}_d1" @($x0, ($cy - $hf), ($cz - $hd)) @($x1, ($cy + $hf), ($cz + $hd)) $pal $matKey -seed ($seed+2) -light $light -rot $rot45 -inflate (-0.008) -skipFaces $skipEnds))
    [void]$elems.Add((Add-Cube $pk $bmp "${prefix}_d2" @($x0, ($cy - $hd), ($cz - $hf)) @($x1, ($cy + $hd), ($cz + $hf)) $pal $matKey -seed ($seed+3) -light $light -rot $rot45 -inflate (-0.011) -skipFaces $skipEnds))
}

function Default-WeaponDisplay([double]$guiScale = 0.64, [double]$fpScale = 0.58, [double]$tpScale = 0.66, [double[]]$guiTrans = @(-0.25, -0.5, 0.0)) {
    return [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0.0, 0.5, 0.5); scale = @($tpScale, $tpScale, $tpScale) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0); translation = @(0.0, 0.5, 0.5); scale = @($tpScale, $tpScale, $tpScale) }
        firstperson_righthand = [ordered]@{ rotation = @(0, -8, 0); translation = @(-1.0, 2.8, 0.8); scale = @($fpScale, $fpScale, $fpScale) }
        firstperson_lefthand  = [ordered]@{ rotation = @(0, -8, 0); translation = @(-1.0, 2.8, 0.8); scale = @($fpScale, $fpScale, $fpScale) }
        gui                   = [ordered]@{ rotation = @(24, -132, 0); translation = $guiTrans; scale = @($guiScale, $guiScale, $guiScale) }
        ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0.0, 2.0, 0.0); scale = @(0.46, 0.46, 0.46) }
        fixed                 = [ordered]@{ rotation = @(0, -90, 0); translation = @(0.0, -0.5, 0.0); scale = @(0.80, 0.80, 0.80) }
    }
}

function Save-WeaponModel([string]$id, $bmp, $elems, $display) {
    Assert-CoordBounds $elems $id
    $bmp.Save((Join-Path $texDir "$id.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    $m = [ordered]@{
        credit       = "tomyen $id - Hero Mojang Jappa 128x128 3D model (build_ranged_fusions.ps1)"
        texture_size = @(128, 128)
        gui_light    = "side"
        textures     = [ordered]@{
            "0"      = "tomyen:item/$id"
            particle = "tomyen:item/$id"
        }
        elements     = $elems
        display      = $display
    }
    Audit-Model $m $id
    Save-Utf8NoBom (Join-Path $modDir "$id.json") ($m | ConvertTo-Json -Depth 14)
}

# ==============================================================================
# 1. CHUM CANNON (Fish Gun + Remington 870)
#    Sleek wooden fish-tail stock, sculpted Remington receiver + ejection port,
#    TRUE smooth octagonal tin chum drum with raised circular brass hubs,
#    grooved oak pump wrapped in lush draped seaweed fronds, and expressive
#    gaping scaly blue-teal fish head with properly mirrored eyes & gills!
# ==============================================================================
function Build-ChumCannon {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_STEEL_REC  = @("#282e38", "#3d4654", "#556173", "#738296", "#97a6ba")
    $PAL_STEEL_DARK = @("#1b1f26", "#2b313b", "#3e4654", "#556070", "#717e91")
    $PAL_DRUM_TIN   = @("#384c52", "#516c73", "#708e96", "#93b2ba", "#bbd5db")
    $PAL_OAK        = @("#4d3018", "#6e4724", "#946436", "#b8824c", "#d9a56e")
    $PAL_OAK_FIN    = @("#7d5e3d", "#a38059", "#c7a379", "#e3c59e", "#f5e3c6")
    $PAL_FISH_TEAL  = @("#1f4d5e", "#2f7085", "#4799ad", "#6ec2d1", "#9ee3eb")
    $PAL_FISH_BELLY = @("#44706c", "#609690", "#82bdb5", "#addbd4", "#d6f2ec")
    $PAL_SEAWEED    = @("#1d401b", "#2d6126", "#448534", "#62ab48", "#89cf67")
    $PAL_MOUTH_DARK = @("#1a151c", "#2d2029", "#452d38", "#663f4c", "#8c5766")

    # Mirrored side pair: Remington receiver side with recessed ejection port & brass cartridge glint (14x6)
    $recSides = New-SideFacePair $pk $bmp 14 6 "chum_rec_14x6" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_STEEL_REC -seed 11 -panelSeam $false -aoBottom $true
        $dk = HexColor "#1b1f26"; $bolt = HexColor "#8796ab"; $brass = HexColor "#d9b152"; $rim = HexColor "#738296"
        for ($j = 1; $j -le 3; $j++) {
            for ($i = 3; $i -le 8; $i++) {
                $c = if ($j -eq 1) { $dk } elseif ($j -eq 2 -and $i -ge 5 -and $i -le 7) { $bolt } elseif ($j -eq 2 -and $i -eq 4) { $brass } else { $dk }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
        for ($i = 3; $i -le 8; $i++) { Set-Px $b ($x + $i) ($y + 4) $rim }
    }

    # Circular raised brass & tin drum hub cap (5x5)
    $drumHubFace = New-CustomFace $pk $bmp 5 5 "chum_hub_5x5" { param($b,$x,$y,$w,$h)
        $tin = @($PAL_DRUM_TIN | ForEach-Object { HexColor $_ })
        $br  = @($PAL_BRASS | ForEach-Object { HexColor $_ })
        $cx = 2.0; $cy = 2.0
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 0.8) { $c = $tin[0] }
                elseif ($d -lt 1.7) { $c = if ($i + $j -lt 4) { $br[4] } else { $br[2] } }
                else { $c = if ($j -lt 2) { $tin[3] } else { $tin[1] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Mirrored side pair: Smooth painterly Jappa fish head (8x8) — eye ALWAYS at front (-Z), gill ALWAYS at rear (+Z)!
    $fishHeadSides = New-SideFacePair $pk $bmp 8 8 "chum_fish_head_8x8" { param($b,$x,$y,$w,$h)
        $tl = @($PAL_FISH_TEAL | ForEach-Object { HexColor $_ })
        $bl = @($PAL_FISH_BELLY | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -ge 6) {
                    $c = if ($j -eq 6) { $bl[3] } else { $bl[2] }
                } else {
                    $base = 3.5 - ($j * 0.42)
                    $scallop = if ((($i + ($j % 2) * 2) % 3) -eq 0 -and $j -ge 1 -and $j -le 4) { 0.55 } else { 0.0 }
                    $idx = [int][Math]::Round((ClampVal ($base + $scallop) 1 4))
                    $c = $tl[$idx]
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
        # Subtle curved gill slit near rear (i=6)
        for ($j = 2; $j -le 5; $j++) { Set-Px $b ($x + 6) ($y + $j) $tl[0] }
        # Expressive crisp fish eye near front-upper (i=1..3, j=1..3)
        $cream = HexColor "#f5f2dc"; $rim = HexColor "#1f4d5e"; $pupil = HexColor "#12171f"; $glint = HexColor "#ffffff"
        for ($ey = 1; $ey -le 3; $ey++) {
            for ($ex = 1; $ex -le 3; $ex++) { Set-Px $b ($x + $ex) ($y + $ey) $cream }
        }
        Set-Px $b ($x + 1) ($y + 1) $rim; Set-Px $b ($x + 3) ($y + 3) $rim
        Set-Px $b ($x + 2) ($y + 2) $pupil
        Set-Px $b ($x + 1) ($y + 2) $glint
    }

    # Mirrored side pair: Fish upper snout (7x4) with smooth teal sheen & crisp pixel teeth
    $fishSnoutSides = New-SideFacePair $pk $bmp 7 4 "chum_fish_snout_7x4" { param($b,$x,$y,$w,$h)
        $tl = @($PAL_FISH_TEAL | ForEach-Object { HexColor $_ })
        $bl = @($PAL_FISH_BELLY | ForEach-Object { HexColor $_ })
        $dk = HexColor "#163542"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -eq 3) { $c = if (($i % 2) -eq 0) { $bl[4] } else { $dk } }
                elseif ($j -eq 0) { $c = if ($i -le 4) { $tl[4] } else { $tl[3] } }
                elseif ($j -eq 1) { $c = $tl[3] }
                else { $c = $tl[2] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    $fishCrownTop = New-CustomFace $pk $bmp 8 8 "chum_fish_crown_8x8" { param($b,$x,$y,$w,$h)
        $tl = @($PAL_FISH_TEAL | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $edge = ($i -eq 0 -or $i -eq ($w - 1))
                $ridge = ($i -eq 3 -or $i -eq 4)
                $c = if ($edge) { $tl[1] } elseif ($ridge) { $tl[4] } elseif (($j % 2) -eq 0) { $tl[3] } else { $tl[2] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    $pumpWood = New-CustomFace $pk $bmp 7 4 "chum_pump_7x4" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_OAK -seed 41 -woodGrain $true
        $dk = HexColor "#4d3018"; $hi = HexColor "#d9a56e"
        foreach ($gx in @(1, 3, 5)) {
            for ($j = 1; $j -le 2; $j++) { Set-Px $b ($x + $gx) ($y + $j) $dk }
            Set-Px $b ($x + $gx) ($y + 0) $hi
        }
    }

    $throatFront = New-CustomFace $pk $bmp 6 4 "chum_throat_6x4" { param($b,$x,$y,$w,$h)
        $mt = @($PAL_MOUTH_DARK | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($i -eq 0 -or $i -eq ($w - 1) -or $j -eq 0 -or $j -eq ($h - 1)) { $c = $mt[0] }
                elseif ($j -eq 2 -and $i -ge 2 -and $i -le 3) { $c = $mt[4] }
                else { $c = $mt[1] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Sculpted Wooden Fish-Tail Shotgun Stock (z = 5.0..13.5) — seamless curved lobes!
    [void]$elems.Add((Add-Cube $pk $bmp "stock_wrist" @(7.0, 7.0, 5.0) @(9.0, 9.0, 8.0) $PAL_OAK "oak" -seed 10 -woodGrain $true -rot (Make-Rot "x" 22.5 @(8.0, 8.5, 5.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_body" @(6.75, 5.5, 7.5) @(9.25, 8.5, 11.0) $PAL_OAK "oak" -seed 11 -woodGrain $true))
    [void]$elems.Add((Add-Cube $pk $bmp "tail_lobe_up" @(7.25, 7.25, 10.0) @(8.75, 9.75, 12.5) $PAL_OAK "oak" -seed 12 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 10.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tail_lobe_dn" @(7.25, 4.75, 10.0) @(8.75, 7.25, 12.5) $PAL_OAK "oak" -seed 13 -woodGrain $true -rot (Make-Rot "x" 22.5 @(8.0, 7.0, 10.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tail_tip_up" @(7.5, 7.5, 12.0) @(8.5, 10.0, 13.5) $PAL_OAK_FIN "oakfin" -seed 14 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 10.5)) -inflate (-0.012)))
    [void]$elems.Add((Add-Cube $pk $bmp "tail_tip_dn" @(7.5, 4.5, 12.0) @(8.5, 7.0, 13.5) $PAL_OAK_FIN "oakfin" -seed 15 -woodGrain $true -rot (Make-Rot "x" 22.5 @(8.0, 7.0, 10.5)) -inflate (-0.012)))

    # 2. Sculpted Remington 870 Receiver + Chamfered Crown + Open Trigger Guard (z = -1.5..5.5)
    [void]$elems.Add((Add-Cube $pk $bmp "receiver_main" @(6.5, 7.0, -1.5) @(9.5, 10.0, 5.5) $PAL_STEEL_REC "steelrec" -seed 20 -customFaces $recSides))
    [void]$elems.Add((Add-Cube $pk $bmp "receiver_crown" @(7.0, 10.0, -1.5) @(9.0, 10.5, 5.0) $PAL_STEEL_REC "steelrec" -seed 21))
    [void]$elems.Add((Add-Cube $pk $bmp "top_vent_rib" @(7.5, 10.5, -1.0) @(8.5, 11.0, 4.5) $PAL_STEEL_DARK "steeldark" -seed 22))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_sight" @(7.25, 11.0, 3.5) @(8.75, 11.5, 4.5) $PAL_STEEL_REC "steelrec" -seed 23))
    [void]$elems.Add((Add-Cube $pk $bmp "tg_bottom" @(7.5, 5.5, 2.5) @(8.5, 6.0, 5.5) $PAL_STEEL_DARK "steeldark" -seed 24))
    [void]$elems.Add((Add-Cube $pk $bmp "tg_front" @(7.5, 5.5, 2.5) @(8.5, 7.0, 3.0) $PAL_STEEL_DARK "steeldark" -seed 25))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_blade" @(7.75, 6.0, 3.75) @(8.25, 7.0, 4.25) $PAL_BRASS "brass" -seed 26 -rot (Make-Rot "x" 22.5 @(8.0, 7.0, 4.0)) -inflate (-0.008)))

    # 3. TRUE Smooth Zero-Spike Octagonal Cylindrical Chum Drum Magazine! (center y=5.0, z=1.0, D=3.5, F=1.5)
    Add-OctX $elems $pk $bmp "drum" 6.0 10.0 5.0 1.0 3.5 1.5 $PAL_DRUM_TIN "drumtin" -seed 30
    [void]$elems.Add((Add-Cube $pk $bmp "drum_hub_l" @(5.5, 3.75, -0.25) @(6.0, 6.25, 2.25) $PAL_DRUM_TIN "drumtin" -seed 34 -customFaces @{ west = $drumHubFace }))
    [void]$elems.Add((Add-Cube $pk $bmp "drum_hub_r" @(10.0, 3.75, -0.25) @(10.5, 6.25, 2.25) $PAL_DRUM_TIN "drumtin" -seed 35 -customFaces @{ east = $drumHubFace }))
    Add-OctX $elems $pk $bmp "drum_strap" 7.5 8.5 5.0 1.0 4.0 1.5 $PAL_BRASS "brass" -seed 36
    [void]$elems.Add((Add-Cube $pk $bmp "drum_feed" @(7.0, 6.5, 0.0) @(9.0, 7.5, 2.0) $PAL_STEEL_DARK "steeldark" -seed 38))

    # 4. Twin Shotgun Barrel + Grooved Oak Pump + Lush Draped Seaweed Collar (z = -5.5..-1.5)
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_upper" @(7.25, 8.75, -5.5) @(8.75, 10.25, -1.5) $PAL_STEEL_DARK "steeldark" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "mag_tube" @(7.5, 7.75, -5.5) @(8.5, 8.75, -1.5) $PAL_STEEL_REC "steelrec" -seed 41))
    [void]$elems.Add((Add-Cube $pk $bmp "pump_forend" @(6.75, 6.75, -5.0) @(9.25, 8.75, -1.5) $PAL_OAK "oak" -seed 42 -customFaces @{ west = $pumpWood; east = $pumpWood }))
    [void]$elems.Add((Add-Cube $pk $bmp "seaweed_collar_low" @(6.25, 6.5, -5.5) @(9.75, 8.5, -3.5) $PAL_SEAWEED "seaweed" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "seaweed_collar_hi" @(6.5, 8.25, -5.5) @(9.5, 9.75, -4.0) $PAL_SEAWEED "seaweed" -seed 44 -rot (Make-Rot "x" -22.5 @(8.0, 9.0, -4.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "kelp_frond_l1" @(6.0, 3.75, -5.25) @(6.5, 6.75, -4.25) $PAL_SEAWEED "seaweed" -seed 45 -rot (Make-Rot "z" 22.5 @(6.25, 6.5, -4.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "kelp_frond_l2" @(6.25, 4.5, -4.0) @(6.75, 7.0, -3.0) $PAL_SEAWEED "seaweed" -seed 46 -rot (Make-Rot "x" 22.5 @(6.5, 6.75, -3.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "kelp_frond_r1" @(9.5, 3.75, -5.25) @(10.0, 6.75, -4.25) $PAL_SEAWEED "seaweed" -seed 47 -rot (Make-Rot "z" -22.5 @(9.75, 6.5, -4.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "kelp_frond_r2" @(9.25, 4.5, -4.0) @(9.75, 7.0, -3.0) $PAL_SEAWEED "seaweed" -seed 48 -rot (Make-Rot "x" 22.5 @(9.5, 6.75, -3.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "kelp_frond_bot" @(7.5, 4.5, -5.5) @(8.5, 7.0, -5.0) $PAL_SEAWEED "seaweed" -seed 49 -rot (Make-Rot "x" 22.5 @(8.0, 6.75, -5.25)) -inflate (-0.008)))

    # 5. Expressive Sculpted Scaly Blue-Teal Fish-Head Muzzle (z = -12.5..-5.0)
    $fishHeadFaces = @{ west = $fishHeadSides.west; east = $fishHeadSides.east; up = $fishCrownTop }
    [void]$elems.Add((Add-Cube $pk $bmp "fish_head" @(6.0, 6.5, -9.0) @(10.0, 10.5, -5.0) $PAL_FISH_TEAL "fishteal" -seed 50 -customFaces $fishHeadFaces))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_brow" @(6.5, 10.5, -9.5) @(9.5, 11.0, -5.5) $PAL_FISH_TEAL "fishteal" -seed 51))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_dorsal_a" @(7.5, 11.0, -8.0) @(8.5, 12.0, -5.5) $PAL_FISH_BELLY "fishbelly" -seed 52))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_dorsal_b" @(7.75, 11.5, -7.5) @(8.25, 12.5, -5.5) $PAL_FISH_TEAL "fishteal" -seed 53 -rot (Make-Rot "x" 22.5 @(8.0, 11.5, -6.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_snout" @(6.0, 8.5, -12.5) @(10.0, 10.5, -9.0) $PAL_FISH_TEAL "fishteal" -seed 54 -customFaces $fishSnoutSides))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_snout_cap" @(6.5, 10.5, -12.0) @(9.5, 11.0, -9.5) $PAL_FISH_TEAL "fishteal" -seed 55))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_throat" @(6.5, 7.0, -10.0) @(9.5, 9.0, -8.5) $PAL_MOUTH_DARK "mouthdk" -seed 56 -customFaces @{ north = $throatFront }))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_cheek_l" @(6.0, 7.0, -10.5) @(6.5, 8.5, -9.0) $PAL_FISH_TEAL "fishteal" -seed 57))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_cheek_r" @(9.5, 7.0, -10.5) @(10.0, 8.5, -9.0) $PAL_FISH_TEAL "fishteal" -seed 58))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_lower_jaw" @(6.5, 6.25, -11.5) @(9.5, 7.25, -8.5) $PAL_FISH_BELLY "fishbelly" -seed 59 -rot (Make-Rot "x" -22.5 @(8.0, 7.25, -8.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_chin_lip" @(6.75, 6.75, -11.5) @(9.25, 7.75, -11.0) $PAL_FISH_BELLY "fishbelly" -seed 60 -rot (Make-Rot "x" -22.5 @(8.0, 7.25, -8.5)) -inflate (-0.008)))

    Save-WeaponModel "chum_cannon" $bmp $elems (Default-WeaponDisplay 0.58 0.56 0.64 @(-0.2, -0.5, 0.0))
}

# ==============================================================================
# 2. HARPOON HOOKSHOT (Grapple Claw + Harpoon Gun)
#    Sleek nautical patina-steel & warm-brass pneumatic launcher, compact wooden
#    butt + angled wooden grip, slender silver pneumatic tubing, TRUE smooth
#    octagonal winch & muzzle collar, tapered razor-sharp 3-prong grapple claws,
#    and a dramatic 4-barb steel harpoon spear!
# ==============================================================================
function Build-HarpoonHookshot {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_PATINA_ARM = @("#25473c", "#376958", "#4d8c75", "#6eb097", "#99d6be")
    $PAL_GUNMETAL   = @("#222730", "#343b47", "#4a5463", "#667487", "#8998ad")
    $PAL_PIPE_SILV  = @("#555f6e", "#768396", "#9caabd", "#c4d1e3", "#eaf2fa")
    $PAL_CLAW_YEL   = @("#7d540d", "#b57c16", "#e6ac26", "#ffd34d", "#fff29e")
    $PAL_CABLE_GRY  = @("#454c57", "#616a78", "#828e9e", "#a8b4c7", "#d1dbe8")
    $PAL_SPEAR_STL  = @("#4c5769", "#6f7e94", "#96a6bd", "#c2d1e6", "#edf5ff")
    $PAL_GRIP_WOOD  = @("#3d2513", "#5e3b1f", "#82542e", "#a66f40", "#c78e5c")

    $recSides = New-SideFacePair $pk $bmp 18 6 "harpoon_rec_18x6" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_PATINA_ARM -seed 11 -verdigris $true -aoBottom $true
        $gd = @($PAL_CLAW_YEL | ForEach-Object { HexColor $_ })
        $gm = @($PAL_GUNMETAL | ForEach-Object { HexColor $_ })
        for ($i = 1; $i -lt ($w - 1); $i++) {
            Set-Px $b ($x + $i) ($y + 2) $gd[3]
            Set-Px $b ($x + $i) ($y + 3) $gd[2]
        }
        for ($i = 12; $i -le 15; $i++) {
            Set-Px $b ($x + $i) ($y + 1) $gm[0]
            Set-Px $b ($x + $i) ($y + 4) $gm[1]
        }
    }

    $cableWrap = New-CustomFace $pk $bmp 6 3 "harpoon_cable_6x3" { param($b,$x,$y,$w,$h)
        $cb = @($PAL_CABLE_GRY | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $strand = ($i % 2)
                $shade = if ($j -eq 0) { 3 + $strand } elseif ($j -eq 1) { 2 + $strand } else { 1 - $strand }
                Set-Px $b ($x + $i) ($y + $j) $cb[(ClampVal $shade 0 4)]
            }
        }
    }

    $winchFlange = New-CustomFace $pk $bmp 7 7 "harpoon_flange_7x7" { param($b,$x,$y,$w,$h)
        $pt = @($PAL_PATINA_ARM | ForEach-Object { HexColor $_ })
        $gd = @($PAL_CLAW_YEL | ForEach-Object { HexColor $_ })
        $cx = 3.0; $cy = 3.0
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 1.1) { $c = $gd[4] }
                elseif ($d -lt 2.0) { $c = if ($j -lt 3) { $gd[3] } else { $gd[1] } }
                elseif ($d -lt 3.0) { $c = if ($i + $j -lt 6) { $pt[3] } else { $pt[2] } }
                else { $c = $pt[1] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Compact Wooden Butt + Angled Wooden Pistol Grip + Trigger Guard (z = 3.0..10.5)
    [void]$elems.Add((Add-Cube $pk $bmp "rear_wood_butt" @(6.75, 7.25, 8.0) @(9.25, 10.25, 10.0) $PAL_GRIP_WOOD "gripwood" -seed 10 -woodGrain $true))
    [void]$elems.Add((Add-Cube $pk $bmp "butt_plate" @(6.75, 7.25, 10.0) @(9.25, 10.25, 10.5) $PAL_GUNMETAL "gunmetal" -seed 11))
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.0, 3.5, 5.5) @(9.0, 7.5, 7.5) $PAL_GRIP_WOOD "gripwood" -seed 12 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 6.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_pommel" @(6.75, 3.0, 6.5) @(9.25, 4.0, 8.5) $PAL_PATINA_ARM "patina" -seed 13 -rot (Make-Rot "x" -22.5 @(8.0, 3.75, 7.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tg_bot" @(7.5, 5.5, 3.0) @(8.5, 6.0, 5.5) $PAL_GUNMETAL "gunmetal" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "tg_front" @(7.5, 5.5, 3.0) @(8.5, 7.5, 3.5) $PAL_GUNMETAL "gunmetal" -seed 15))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger" @(7.75, 6.0, 4.25) @(8.25, 7.5, 4.75) $PAL_CLAW_YEL "clawyel" -seed 16))

    # 2. Sleek Patina, Gunmetal & Warm-Brass Pneumatic Receiver (z = -1.0..8.0)
    [void]$elems.Add((Add-Cube $pk $bmp "receiver_core" @(6.5, 7.5, -1.0) @(9.5, 10.5, 8.0) $PAL_PATINA_ARM "patina" -seed 20 -customFaces $recSides))
    [void]$elems.Add((Add-Cube $pk $bmp "receiver_top_rail" @(7.0, 10.5, -0.5) @(9.0, 11.0, 7.5) $PAL_GUNMETAL "gunmetal" -seed 21))
    [void]$elems.Add((Add-Cube $pk $bmp "brass_band_front" @(6.25, 7.25, 1.0) @(9.75, 10.75, 2.5) $PAL_CLAW_YEL "clawyel" -seed 22))
    [void]$elems.Add((Add-Cube $pk $bmp "brass_band_rear" @(6.25, 7.25, 5.5) @(9.75, 10.75, 6.5) $PAL_CLAW_YEL "clawyel" -seed 23))
    # Slender 0.5-voxel Silver Pneumatic Pressure Tubing with crisp end-mount posts!
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_top_rear" @(7.75, 11.5, 1.5) @(8.25, 12.0, 7.0) $PAL_PIPE_SILV "pipesilv" -seed 24))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_post_r" @(7.75, 11.0, 6.5) @(8.25, 11.5, 7.0) $PAL_GUNMETAL "gunmetal" -seed 25))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_post_m" @(7.75, 11.0, 1.5) @(8.25, 11.5, 2.0) $PAL_GUNMETAL "gunmetal" -seed 26))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_top_front" @(7.75, 11.0, -4.5) @(8.25, 11.5, 1.5) $PAL_PIPE_SILV "pipesilv" -seed 27))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_post_f" @(7.75, 10.0, -4.5) @(8.25, 11.0, -4.0) $PAL_GUNMETAL "gunmetal" -seed 28))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_side_l" @(5.75, 8.75, 0.0) @(6.25, 9.25, 6.5) $PAL_PIPE_SILV "pipesilv" -seed 29))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_side_r" @(9.75, 8.75, 0.0) @(10.25, 9.25, 6.5) $PAL_PIPE_SILV "pipesilv" -seed 30))

    # 3. TRUE Smooth Octagonal Underslung Cable Winch Drum (z = -1.25..2.25, y = 3.75..7.25)
    Add-OctX $elems $pk $bmp "winch_spool" 6.5 9.5 5.5 0.5 3.0 1.5 $PAL_CABLE_GRY "cable" -seed 31 -skipEnds @("east","west")
    [void]$elems.Add((Add-Cube $pk $bmp "winch_flange_l" @(6.0, 3.75, -1.25) @(6.5, 7.25, 2.25) $PAL_PATINA_ARM "patina" -seed 33 -customFaces @{ west = $winchFlange; east = $winchFlange }))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_flange_r" @(9.5, 3.75, -1.25) @(10.0, 7.25, 2.25) $PAL_PATINA_ARM "patina" -seed 34 -customFaces @{ west = $winchFlange; east = $winchFlange }))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_crank_l" @(5.5, 5.25, 0.25) @(6.0, 5.75, 0.75) $PAL_CLAW_YEL "clawyel" -seed 35))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_cable_feed" @(7.75, 6.5, -5.5) @(8.25, 7.0, -1.0) $PAL_CABLE_GRY "cable" -seed 36))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_cable_tail" @(7.75, 2.5, 0.25) @(8.25, 4.0, 0.75) $PAL_CABLE_GRY "cable" -seed 37))

    # 4. Pneumatic Barrel, Brass Under-Tube & TRUE Smooth Octagonal Grapple Collar (z = -7.0..-1.0)
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_main" @(7.0, 8.25, -5.5) @(9.0, 10.25, -1.0) $PAL_GUNMETAL "gunmetal" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_under" @(7.5, 7.25, -5.5) @(8.5, 8.25, -1.0) $PAL_CLAW_YEL "clawyel" -seed 41))
    Add-OctZ $elems $pk $bmp "collar_pat" 8.0 9.25 -6.0 -5.0 3.0 1.5 $PAL_PATINA_ARM "patina" -seed 42
    Add-OctZ $elems $pk $bmp "collar_brs" 8.0 9.25 -7.0 -6.0 3.5 1.5 $PAL_CLAW_YEL "clawyel" -seed 46

    # 5. Dramatic Articulated 3-Prong Mechanical Grapple Claw with Tapered Steel Talon Tips!
    # Top Prong
    [void]$elems.Add((Add-Cube $pk $bmp "claw_top_arm" @(7.5, 10.5, -9.5) @(8.5, 11.5, -6.5) $PAL_CLAW_YEL "clawyel" -seed 50 -rot (Make-Rot "x" 22.5 @(8.0, 10.75, -6.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_top_joint" @(7.5, 11.5, -9.5) @(8.5, 12.5, -8.5) $PAL_GUNMETAL "gunmetal" -seed 51))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_top_tip_a" @(7.5, 11.5, -11.0) @(8.5, 12.5, -9.0) $PAL_SPEAR_STL "spearstl" -seed 52 -rot (Make-Rot "x" -22.5 @(8.0, 12.0, -9.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_top_tip_b" @(7.75, 11.75, -12.5) @(8.25, 12.25, -11.0) $PAL_SPEAR_STL "spearstl" -seed 53 -rot (Make-Rot "x" -22.5 @(8.0, 12.0, -9.0)) -inflate (-0.008)))

    # Bottom-Left Prong
    [void]$elems.Add((Add-Cube $pk $bmp "claw_bl_arm" @(5.5, 7.25, -9.5) @(6.5, 8.25, -6.5) $PAL_CLAW_YEL "clawyel" -seed 54 -rot (Make-Rot "y" 22.5 @(6.25, 7.75, -6.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_bl_joint" @(4.5, 7.25, -9.5) @(5.5, 8.25, -8.5) $PAL_GUNMETAL "gunmetal" -seed 55))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_bl_tip_a" @(4.5, 7.25, -11.0) @(5.5, 8.25, -9.0) $PAL_SPEAR_STL "spearstl" -seed 56 -rot (Make-Rot "y" -22.5 @(5.0, 7.75, -9.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_bl_tip_b" @(4.75, 7.5, -12.5) @(5.25, 8.0, -11.0) $PAL_SPEAR_STL "spearstl" -seed 57 -rot (Make-Rot "y" -22.5 @(5.0, 7.75, -9.0)) -inflate (-0.008)))

    # Bottom-Right Prong
    [void]$elems.Add((Add-Cube $pk $bmp "claw_br_arm" @(9.5, 7.25, -9.5) @(10.5, 8.25, -6.5) $PAL_CLAW_YEL "clawyel" -seed 58 -rot (Make-Rot "y" -22.5 @(9.75, 7.75, -6.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_br_joint" @(10.5, 7.25, -9.5) @(11.5, 8.25, -8.5) $PAL_GUNMETAL "gunmetal" -seed 59))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_br_tip_a" @(10.5, 7.25, -11.0) @(11.5, 8.25, -9.0) $PAL_SPEAR_STL "spearstl" -seed 60 -rot (Make-Rot "y" 22.5 @(11.0, 7.75, -9.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_br_tip_b" @(10.75, 7.5, -12.5) @(11.25, 8.0, -11.0) $PAL_SPEAR_STL "spearstl" -seed 61 -rot (Make-Rot "y" 22.5 @(11.0, 7.75, -9.0)) -inflate (-0.008)))

    # 6. Dramatic Razor-Sharp 4-Barb Steel Harpoon Spearhead Jutting Forward (z = -16.0..-6.5)
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_shaft" @(7.75, 9.0, -13.5) @(8.25, 9.5, -6.5) $PAL_GUNMETAL "gunmetal" -seed 62))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_head_base" @(7.5, 8.75, -14.5) @(8.5, 9.75, -13.0) $PAL_SPEAR_STL "spearstl" -seed 63))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_needle" @(7.75, 9.0, -16.0) @(8.25, 9.5, -14.5) $PAL_SPEAR_STL "spearstl" -seed 64))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_barb_l" @(6.0, 9.0, -14.5) @(8.0, 9.5, -14.0) $PAL_SPEAR_STL "spearstl" -seed 65 -rot (Make-Rot "y" 45 @(8.0, 9.25, -14.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_barb_r" @(8.0, 9.0, -14.5) @(10.0, 9.5, -14.0) $PAL_SPEAR_STL "spearstl" -seed 66 -rot (Make-Rot "y" -45 @(8.0, 9.25, -14.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_barb_u" @(7.75, 9.25, -14.5) @(8.25, 11.25, -14.0) $PAL_SPEAR_STL "spearstl" -seed 67 -rot (Make-Rot "x" 45 @(8.0, 9.25, -14.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_barb_d" @(7.75, 7.25, -14.5) @(8.25, 9.25, -14.0) $PAL_SPEAR_STL "spearstl" -seed 68 -rot (Make-Rot "x" -45 @(8.0, 9.25, -14.5)) -inflate (-0.008)))

    Save-WeaponModel "harpoon_hookshot" $bmp $elems (Default-WeaponDisplay 0.56 0.55 0.63 @(-0.2, -0.5, 0.0))
}

# ==============================================================================
# 3. HOLY RAY (Crucifix + Ray Gun)
#    Luminous pearl-silver octagonal retro-raygun body, seamless swept golden
#    dorsal rocket fin, TRUE smooth octagonal gold collar & sun-halo emitter
#    dish (recessed glowing sunburst lens!), delicate glowing crucifix sight,
#    and 4 graduated ornate 8-point angelic golden emitter fin rings!
# ==============================================================================
function Build-HolyRay {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_PEARL_CHR  = @("#68768a", "#92a2b8", "#c0d0e3", "#e6effa", "#ffffff")
    $PAL_PEARL_SHD  = @("#4b5769", "#6c7b91", "#93a3ba", "#bccbe0", "#e3ecf7")
    $PAL_GOLD_ORN   = @("#7a4f0c", "#b57a16", "#e6ad29", "#ffd954", "#fff5b8")
    $PAL_HOLY_GLOW  = @("#d4951e", "#f5c13b", "#ffe478", "#fff7c7", "#ffffff")

    # Radiant recessed sunburst lens inside golden halo emitter dish (5x5)
    $dishLens = New-CustomFace $pk $bmp 5 5 "holy_lens_5x5" { param($b,$x,$y,$w,$h)
        $gl = @($PAL_HOLY_GLOW | ForEach-Object { HexColor $_ })
        $cx = 2.0; $cy = 2.0
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 0.9) { $c = $gl[4] }
                elseif ($d -lt 1.6) { $c = $gl[3] }
                elseif ($d -lt 2.3) { $c = $gl[2] }
                else { $c = $gl[0] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    $bodySides = New-SideFacePair $pk $bmp 14 6 "holy_body_14x6" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_PEARL_CHR -seed 15 -panelSeam $false -aoBottom $true
        $gd = @($PAL_GOLD_ORN | ForEach-Object { HexColor $_ })
        for ($i = 1; $i -le 12; $i++) { Set-Px $b ($x + $i) ($y + 3) $gd[2] }
        foreach ($px in @(3, 6, 9)) {
            Set-Px $b ($x + $px) ($y + 2) $gd[4]
            Set-Px $b ($x + $px) ($y + 3) $gd[3]
        }
        for ($j = 1; $j -le 4; $j++) { Set-Px $b ($x + 6) ($y + $j) $gd[3] }
        Set-Px $b ($x + 6) ($y + 2) $gd[4]
    }

    # 1. Sculpted Octagonal Pearl-Chrome Retro Fuselage (z = -1.0..6.0)
    [void]$elems.Add((Add-Cube $pk $bmp "body_wide" @(5.75, 7.75, -1.0) @(10.25, 10.75, 6.0) $PAL_PEARL_CHR "pearlchr" -seed 10 -customFaces $bodySides))
    [void]$elems.Add((Add-Cube $pk $bmp "body_tall" @(6.5, 7.0, -0.5) @(9.5, 11.5, 5.5) $PAL_PEARL_CHR "pearlchr" -seed 11))
    [void]$elems.Add((Add-Cube $pk $bmp "body_belly_trim" @(7.0, 6.75, 0.0) @(9.0, 7.25, 5.0) $PAL_PEARL_SHD "pearlshd" -seed 12))
    # Stepped rear golden turbine cap & glowing tail finial!
    Add-OctZ $elems $pk $bmp "rear_ring" 8.0 9.25 5.5 6.5 3.5 1.5 $PAL_GOLD_ORN "goldorn" -seed 13
    [void]$elems.Add((Add-Cube $pk $bmp "rear_dome" @(6.75, 8.0, 6.5) @(9.25, 10.5, 7.5) $PAL_PEARL_CHR "pearlchr" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_gem" @(7.25, 8.5, 7.5) @(8.75, 10.0, 8.5) $PAL_HOLY_GLOW "holyglow" -seed 15 -light 13 -glowCore $true))
    # Seamless swept-back golden dorsal rocket fin!
    [void]$elems.Add((Add-Cube $pk $bmp "dorsal_base" @(7.5, 11.0, 2.0) @(8.5, 12.0, 6.0) $PAL_GOLD_ORN "goldorn" -seed 16 -light 8))
    [void]$elems.Add((Add-Cube $pk $bmp "dorsal_blade" @(7.75, 11.0, 2.5) @(8.25, 12.5, 6.5) $PAL_HOLY_GLOW "holyglow" -seed 17 -light 12 -rot (Make-Rot "x" -22.5 @(8.0, 11.25, 2.5)) -inflate (-0.008)))

    # 2. Angled Pearl-Chrome & Gold Pistol Grip + Open Gold Trigger Guard (z = -0.5..5.5)
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.0, 3.0, 2.5) @(9.0, 7.5, 4.5) $PAL_PEARL_CHR "pearlchr" -seed 20 -rot (Make-Rot "x" -22.5 @(8.0, 7.25, 3.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_gold_inlay" @(7.5, 3.5, 2.25) @(8.5, 7.0, 4.75) $PAL_GOLD_ORN "goldorn" -seed 21 -rot (Make-Rot "x" -22.5 @(8.0, 7.25, 3.5)) -inflate (-0.012)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_pommel" @(6.75, 2.5, 3.5) @(9.25, 3.5, 6.0) $PAL_GOLD_ORN "goldorn" -seed 22 -rot (Make-Rot "x" -22.5 @(8.0, 3.25, 4.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tg_bot" @(7.5, 5.5, -0.5) @(8.5, 6.0, 2.5) $PAL_GOLD_ORN "goldorn" -seed 23))
    [void]$elems.Add((Add-Cube $pk $bmp "tg_front" @(7.5, 5.5, -0.5) @(8.5, 7.0, 0.0) $PAL_GOLD_ORN "goldorn" -seed 24))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_holy" @(7.75, 6.0, 1.0) @(8.25, 7.0, 1.5) $PAL_HOLY_GLOW "holyglow" -seed 25 -light 10))

    # 3. TRUE Smooth Octagonal Gilded Front Collar & Delicate Glowing Crucifix Sight (z = -3.0..-1.0)
    Add-OctZ $elems $pk $bmp "collar_outer" 8.0 9.25 -2.5 -1.0 4.0 1.5 $PAL_GOLD_ORN "goldorn" -seed 30 -light 6
    Add-OctZ $elems $pk $bmp "collar_step" 8.0 9.25 -3.0 -2.5 3.0 1.5 $PAL_GOLD_ORN "goldorn" -seed 34 -light 8
    # Delicate Ornate Glowing Crucifix Top Sight
    [void]$elems.Add((Add-Cube $pk $bmp "cross_pedestal" @(7.25, 11.0, -2.25) @(8.75, 12.0, -1.25) $PAL_GOLD_ORN "goldorn" -seed 38 -light 10))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_shaft" @(7.5, 12.0, -2.0) @(8.5, 16.5, -1.5) $PAL_HOLY_GLOW "holyglow" -seed 39 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_arm" @(6.0, 14.0, -2.0) @(10.0, 15.0, -1.5) $PAL_HOLY_GLOW "holyglow" -seed 40 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_gem" @(7.5, 14.0, -2.25) @(8.5, 15.0, -1.25) $PAL_HOLY_GLOW "holyglow" -seed 41 -light 15 -glowCore $true))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_finial_u" @(7.75, 16.5, -2.0) @(8.25, 17.0, -1.5) $PAL_GOLD_ORN "goldorn" -seed 42 -light 13))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_finial_l" @(5.5, 14.25, -2.0) @(6.0, 14.75, -1.5) $PAL_GOLD_ORN "goldorn" -seed 43 -light 13))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_finial_r" @(10.0, 14.25, -2.0) @(10.5, 14.75, -1.5) $PAL_GOLD_ORN "goldorn" -seed 44 -light 13))

    # 4. Graceful Tapered Barrel & 4 Ornate Graduated Winged/Octagonal Angelic Emitter Coils (z = -9.5..-3.0)
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_core" @(7.25, 8.5, -9.5) @(8.75, 10.0, -3.0) $PAL_GOLD_ORN "goldorn" -seed 45 -light 9))
    # Ring 1 (z=-4.0..-3.5): Sculpted wide angelic golden wing-fins + inner octagonal ring!
    [void]$elems.Add((Add-Cube $pk $bmp "fin1_ring" @(6.5, 7.75, -4.0) @(9.5, 10.75, -3.5) $PAL_GOLD_ORN "goldorn" -seed 46 -light 12 -rot (Make-Rot "z" 45 @(8.0, 9.25, -3.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "fin1_v" @(7.75, 6.0, -4.0) @(8.25, 12.5, -3.5) $PAL_HOLY_GLOW "holyglow" -seed 47 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "fin1_h" @(4.75, 9.0, -4.0) @(11.25, 9.5, -3.5) $PAL_HOLY_GLOW "holyglow" -seed 48 -light 14))
    # Ring 2 (z=-5.5..-5.0)
    [void]$elems.Add((Add-Cube $pk $bmp "fin2_ring" @(6.75, 8.0, -5.5) @(9.25, 10.5, -5.0) $PAL_GOLD_ORN "goldorn" -seed 49 -light 12 -rot (Make-Rot "z" 45 @(8.0, 9.25, -5.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "fin2_v" @(7.75, 6.5, -5.5) @(8.25, 12.0, -5.0) $PAL_HOLY_GLOW "holyglow" -seed 50 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "fin2_h" @(5.25, 9.0, -5.5) @(10.75, 9.5, -5.0) $PAL_HOLY_GLOW "holyglow" -seed 51 -light 14))
    # Ring 3 (z=-7.0..-6.5)
    [void]$elems.Add((Add-Cube $pk $bmp "fin3_ring" @(7.0, 8.25, -7.0) @(9.0, 10.25, -6.5) $PAL_GOLD_ORN "goldorn" -seed 52 -light 12 -rot (Make-Rot "z" 45 @(8.0, 9.25, -6.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "fin3_v" @(7.75, 7.0, -7.0) @(8.25, 11.5, -6.5) $PAL_HOLY_GLOW "holyglow" -seed 53 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "fin3_h" @(5.75, 9.0, -7.0) @(10.25, 9.5, -6.5) $PAL_HOLY_GLOW "holyglow" -seed 54 -light 14))
    # Ring 4 (z=-8.5..-8.0)
    [void]$elems.Add((Add-Cube $pk $bmp "fin4_v" @(7.75, 7.5, -8.5) @(8.25, 11.0, -8.0) $PAL_HOLY_GLOW "holyglow" -seed 55 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "fin4_h" @(6.25, 9.0, -8.5) @(9.75, 9.5, -8.0) $PAL_HOLY_GLOW "holyglow" -seed 56 -light 14))

    # 5. TRUE Smooth Octagonal Sun-Halo Emitter Dish with Recessed Radiant Lens! (z = -12.0..-9.5)
    [void]$elems.Add((Add-Cube $pk $bmp "dish_neck" @(7.0, 8.25, -10.5) @(9.0, 10.25, -9.5) $PAL_GOLD_ORN "goldorn" -seed 57 -light 12))
    Add-OctZ $elems $pk $bmp "dish_outer" 8.0 9.25 -11.5 -10.5 3.5 1.5 $PAL_GOLD_ORN "goldorn" -seed 58 -light 14
    # Recessed bright golden halo rim walls around glowing inner sunburst lens!
    [void]$elems.Add((Add-Cube $pk $bmp "dish_rim_t" @(6.5, 10.5, -12.0) @(9.5, 11.0, -11.5) $PAL_GOLD_ORN "goldorn" -seed 62 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "dish_rim_b" @(6.5, 7.5, -12.0) @(9.5, 8.0, -11.5) $PAL_GOLD_ORN "goldorn" -seed 63 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "dish_rim_l" @(6.25, 8.0, -12.0) @(6.75, 10.5, -11.5) $PAL_GOLD_ORN "goldorn" -seed 64 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "dish_rim_r" @(9.25, 8.0, -12.0) @(9.75, 10.5, -11.5) $PAL_GOLD_ORN "goldorn" -seed 65 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "dish_lens" @(6.75, 8.0, -11.75) @(9.25, 10.5, -11.25) $PAL_HOLY_GLOW "holyglow" -seed 66 -light 15 -customFaces @{ north = $dishLens }))

    Save-WeaponModel "holy_ray" $bmp $elems (Default-WeaponDisplay 0.62 0.58 0.66 @(-0.2, -0.7, 0.0))
}

# ==============================================================================
# 4. FEATHER DUSTER (Shrimp Pistol + Crow Feather)
#    Adorable sculpted segmented coral-orange shrimp pistol (mirrored glossy
#    black eyes on BOTH sides, peach belly & curved swimmeret legs, curled
#    shrimp tail, sleek tucked rear crow-feather accent), AND a lush, blade-thin
#    layered obsidian-indigo crow-feather duster fan around the steel dart!
# ==============================================================================
function Build-FeatherDuster {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_SHRIMP     = @("#943820", "#c45233", "#eb754d", "#ff9e75", "#ffccb0")
    $PAL_SHRIMP_LT  = @("#a36b50", "#c98f70", "#e8b392", "#fad1ae", "#ffead4")
    $PAL_FEATHER    = @("#0c0e17", "#141826", "#20273d", "#313d5c", "#4b5b85")
    $PAL_GRIP_DARK  = @("#1c202b", "#2d3342", "#434b5e", "#5c667d", "#7a87a1")
    $PAL_DART_STEEL = @("#4f5a6b", "#738299", "#9baac2", "#c7d5e8", "#f0f6ff")

    # Mirrored side pair: Shrimp head (6x6) — cute glossy black eye ALWAYS at front (-Z)!
    $shrimpHeadSides = New-SideFacePair $pk $bmp 6 6 "shrimp_head_6x6" { param($b,$x,$y,$w,$h)
        $sh = @($PAL_SHRIMP | ForEach-Object { HexColor $_ })
        $lt = @($PAL_SHRIMP_LT | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -eq 5) { $c = $lt[3] }
                elseif ($j -eq 0) { $c = $sh[4] }
                elseif ($j -le 2) { $c = $sh[3] }
                else { $c = $sh[2] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
        $eye = HexColor "#0c0e17"; $glint = HexColor "#e6f0ff"
        Set-Px $b ($x + 1) ($y + 2) $eye; Set-Px $b ($x + 2) ($y + 2) $eye
        Set-Px $b ($x + 1) ($y + 3) $eye; Set-Px $b ($x + 2) ($y + 3) $eye
        Set-Px $b ($x + 1) ($y + 2) $glint
    }

    $shrimpSegSides = New-SideFacePair $pk $bmp 5 7 "shrimp_seg_5x7" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_SHRIMP -seed 12 -softBevel $true -aoBottom $true
        $hi = HexColor "#ffccb0"; $dk = HexColor "#943820"
        for ($j = 1; $j -le 5; $j++) {
            Set-Px $b ($x + 0) ($y + $j) $hi
            Set-Px $b ($x + ($w - 1)) ($y + $j) $dk
        }
    }

    # Calm glossy obsidian-indigo crow feather flat vane painter (subtle dark iridescence, zero noisy blocks!)
    $featherTop9x3 = New-CustomFace $pk $bmp 3 9 "crow_flat_3x9" { param($b,$x,$y,$w,$h)
        $fe = @($PAL_FEATHER | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($i -eq 1) {
                    $c = if ($j -le 2) { $fe[4] } elseif ($j -le 5) { $fe[3] } else { $fe[2] } # subtle center quill!
                } else {
                    $c = if (($j % 3) -eq 0) { $fe[2] } elseif ($j -eq ($h - 1)) { $fe[0] } else { $fe[1] }
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    $featherSide9x3 = New-CustomFace $pk $bmp 9 3 "crow_side_9x3" { param($b,$x,$y,$w,$h)
        $fe = @($PAL_FEATHER | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -eq 1) {
                    $c = if ($i -le 2) { $fe[4] } elseif ($i -le 5) { $fe[3] } else { $fe[2] }
                } else {
                    $c = if (($i % 3) -eq 0) { $fe[2] } else { $fe[1] }
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Sculpted Segmented Coral-Orange Shrimp Pistol Body (z = -4.0..6.0)
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_head" @(6.5, 7.5, -4.0) @(9.5, 10.5, -1.0) $PAL_SHRIMP "shrimp" -seed 10 -customFaces $shrimpHeadSides))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_rostrum" @(7.75, 10.5, -4.0) @(8.25, 11.0, -3.0) $PAL_SHRIMP "shrimp" -seed 11))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_seg1" @(6.25, 7.5, -1.0) @(9.75, 11.0, 1.5) $PAL_SHRIMP "shrimp" -seed 12 -customFaces $shrimpSegSides))
    [void]$elems.Add((Add-Cube $pk $bmp "top_breech" @(7.25, 11.0, -0.5) @(8.75, 11.5, 1.5) $PAL_GRIP_DARK "gripdk" -seed 13))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_seg2" @(6.5, 7.5, 1.5) @(9.5, 10.5, 3.5) $PAL_SHRIMP "shrimp" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_tail" @(6.75, 7.0, 3.5) @(9.25, 9.5, 5.5) $PAL_SHRIMP "shrimp" -seed 15 -rot (Make-Rot "x" 22.5 @(8.0, 8.5, 3.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_tail_fan" @(7.0, 5.5, 5.0) @(9.0, 7.5, 6.5) $PAL_SHRIMP_LT "shrimplt" -seed 16 -rot (Make-Rot "x" 45 @(8.0, 7.5, 5.0)) -inflate (-0.012)))
    # Pale peach ventral belly + cute angled shrimp swimmeret legs!
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_belly" @(6.75, 6.5, -3.5) @(9.25, 7.5, 1.5) $PAL_SHRIMP_LT "shrimplt" -seed 17))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_leg_fl" @(7.0, 5.25, -3.25) @(7.5, 6.75, -2.75) $PAL_SHRIMP "shrimp" -seed 18 -rot (Make-Rot "x" 22.5 @(7.25, 6.75, -3.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_leg_fr" @(8.5, 5.25, -3.25) @(9.0, 6.75, -2.75) $PAL_SHRIMP "shrimp" -seed 19 -rot (Make-Rot "x" 22.5 @(8.75, 6.75, -3.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_leg_bl" @(7.0, 5.25, -1.75) @(7.5, 6.75, -1.25) $PAL_SHRIMP "shrimp" -seed 20 -rot (Make-Rot "x" 22.5 @(7.25, 6.75, -1.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_leg_br" @(8.5, 5.25, -1.75) @(9.0, 6.75, -1.25) $PAL_SHRIMP "shrimp" -seed 21 -rot (Make-Rot "x" 22.5 @(8.75, 6.75, -1.5)) -inflate (-0.008)))

    # 2. Coral-Trimmed Ergonomic Pistol Grip & Open Trigger Guard (z = -0.5..5.0) — zero z-fighting!
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.0, 3.0, 2.0) @(9.0, 7.5, 4.0) $PAL_SHRIMP "shrimp" -seed 22 -rot (Make-Rot "x" -22.5 @(8.0, 7.25, 3.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_panel_l" @(6.5, 4.0, 2.5) @(7.0, 6.5, 3.5) $PAL_GRIP_DARK "gripdk" -seed 23 -rot (Make-Rot "x" -22.5 @(8.0, 7.25, 3.0)) -inflate (-0.012)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_panel_r" @(9.0, 4.0, 2.5) @(9.5, 6.5, 3.5) $PAL_GRIP_DARK "gripdk" -seed 24 -rot (Make-Rot "x" -22.5 @(8.0, 7.25, 3.0)) -inflate (-0.012)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_butt" @(6.75, 2.5, 3.0) @(9.25, 3.5, 5.0) $PAL_SHRIMP "shrimp" -seed 25 -rot (Make-Rot "x" -22.5 @(8.0, 3.25, 4.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tg_bot" @(7.5, 5.5, -0.5) @(8.5, 6.0, 2.0) $PAL_SHRIMP "shrimp" -seed 26))
    [void]$elems.Add((Add-Cube $pk $bmp "tg_front" @(7.5, 5.5, -0.5) @(8.5, 6.5, 0.0) $PAL_SHRIMP "shrimp" -seed 27))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_dark" @(7.75, 6.0, 0.75) @(8.25, 7.0, 1.25) $PAL_GRIP_DARK "gripdk" -seed 28))

    # 3. Sleek Tucked Rear Crow-Feather Tail Accent (matches GUI sprite's compact rear dark feather!)
    [void]$elems.Add((Add-Cube $pk $bmp "rear_crest_a" @(7.25, 10.25, 2.5) @(8.75, 10.75, 6.0) $PAL_FEATHER "feather" -seed 30 -rot (Make-Rot "x" -22.5 @(8.0, 10.5, 2.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_crest_tip" @(7.5, 10.25, 5.5) @(8.5, 10.75, 7.0) $PAL_FEATHER "feather" -seed 31 -rot (Make-Rot "x" -22.5 @(8.0, 10.5, 2.5)) -inflate (-0.012)))
    # Sleek flat tucked cheek feathers hugging the shrimp sides (NO stiff sideways airplane wings!)
    [void]$elems.Add((Add-Cube $pk $bmp "cheek_feather_l" @(5.75, 8.25, 0.0) @(6.25, 9.75, 4.5) $PAL_FEATHER "feather" -seed 32 -rot (Make-Rot "x" -22.5 @(6.0, 9.0, 0.5)) -inflate (-0.008) -customFaces @{ west = $featherSide9x3; east = $featherSide9x3 }))
    [void]$elems.Add((Add-Cube $pk $bmp "cheek_feather_r" @(9.75, 8.25, 0.0) @(10.25, 9.75, 4.5) $PAL_FEATHER "feather" -seed 33 -rot (Make-Rot "x" -22.5 @(10.0, 9.0, 0.5)) -inflate (-0.008) -customFaces @{ west = $featherSide9x3; east = $featherSide9x3 }))

    # 4. Lush, Blade-Thin Layered Obsidian-Indigo Crow-Feather Duster Muzzle Fan + Cavitation Dart! (z = -12.5..-4.0)
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_ferrule" @(7.0, 8.0, -5.5) @(9.0, 10.0, -4.0) $PAL_GRIP_DARK "gripdk" -seed 40))
    # Blade-thin (0.5 thick!) tapered flat crow-feather plumes radiating forward in a lush 2-tier duster rosette!
    # Top flat plumes (width 1.5, thickness 0.5!)
    [void]$elems.Add((Add-Cube $pk $bmp "plume_t1" @(7.25, 9.5, -9.5) @(8.75, 10.0, -5.0) $PAL_FEATHER "feather" -seed 41 -rot (Make-Rot "x" 22.5 @(8.0, 9.5, -5.0)) -inflate (-0.006) -customFaces @{ up = $featherTop9x3; down = $featherTop9x3 }))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_t1_tip" @(7.5, 9.5, -10.5) @(8.5, 10.0, -9.0) $PAL_FEATHER "feather" -seed 42 -rot (Make-Rot "x" 22.5 @(8.0, 9.5, -5.0)) -inflate (-0.010)))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_t2" @(7.25, 9.5, -9.0) @(8.75, 10.0, -4.5) $PAL_FEATHER "feather" -seed 43 -rot (Make-Rot "x" 45 @(8.0, 9.5, -4.75)) -inflate (-0.008) -customFaces @{ up = $featherTop9x3; down = $featherTop9x3 }))
    # Bottom flat plumes (width 1.5, thickness 0.5!)
    [void]$elems.Add((Add-Cube $pk $bmp "plume_b1" @(7.25, 8.0, -9.5) @(8.75, 8.5, -5.0) $PAL_FEATHER "feather" -seed 44 -rot (Make-Rot "x" -22.5 @(8.0, 8.5, -5.0)) -inflate (-0.006) -customFaces @{ up = $featherTop9x3; down = $featherTop9x3 }))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_b1_tip" @(7.5, 8.0, -10.5) @(8.5, 8.5, -9.0) $PAL_FEATHER "feather" -seed 45 -rot (Make-Rot "x" -22.5 @(8.0, 8.5, -5.0)) -inflate (-0.010)))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_b2" @(7.25, 8.0, -9.0) @(8.75, 8.5, -4.5) $PAL_FEATHER "feather" -seed 46 -rot (Make-Rot "x" -45 @(8.0, 8.5, -4.75)) -inflate (-0.008) -customFaces @{ up = $featherTop9x3; down = $featherTop9x3 }))
    # Left flat plumes (height 1.5, thickness 0.5!)
    [void]$elems.Add((Add-Cube $pk $bmp "plume_l1" @(7.0, 8.25, -9.5) @(7.5, 9.75, -5.0) $PAL_FEATHER "feather" -seed 47 -rot (Make-Rot "y" 22.5 @(7.5, 9.0, -5.0)) -inflate (-0.006) -customFaces @{ west = $featherSide9x3; east = $featherSide9x3 }))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_l1_tip" @(7.0, 8.5, -10.5) @(7.5, 9.5, -9.0) $PAL_FEATHER "feather" -seed 48 -rot (Make-Rot "y" 22.5 @(7.5, 9.0, -5.0)) -inflate (-0.010)))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_l2" @(7.0, 8.25, -9.0) @(7.5, 9.75, -4.5) $PAL_FEATHER "feather" -seed 49 -rot (Make-Rot "y" 45 @(7.5, 9.0, -4.75)) -inflate (-0.008) -customFaces @{ west = $featherSide9x3; east = $featherSide9x3 }))
    # Right flat plumes (height 1.5, thickness 0.5!)
    [void]$elems.Add((Add-Cube $pk $bmp "plume_r1" @(8.5, 8.25, -9.5) @(9.0, 9.75, -5.0) $PAL_FEATHER "feather" -seed 50 -rot (Make-Rot "y" -22.5 @(8.5, 9.0, -5.0)) -inflate (-0.006) -customFaces @{ west = $featherSide9x3; east = $featherSide9x3 }))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_r1_tip" @(8.5, 8.5, -10.5) @(9.0, 9.5, -9.0) $PAL_FEATHER "feather" -seed 51 -rot (Make-Rot "y" -22.5 @(8.5, 9.0, -5.0)) -inflate (-0.010)))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_r2" @(8.5, 8.25, -9.0) @(9.0, 9.75, -4.5) $PAL_FEATHER "feather" -seed 52 -rot (Make-Rot "y" -45 @(8.5, 9.0, -4.75)) -inflate (-0.008) -customFaces @{ west = $featherSide9x3; east = $featherSide9x3 }))
    # Diagonal upper/lower feather shoulders (0.5 thin!) for a lush rounded duster silhouette!
    [void]$elems.Add((Add-Cube $pk $bmp "plume_ul" @(6.25, 9.5, -9.0) @(7.75, 10.0, -4.5) $PAL_FEATHER "feather" -seed 53 -rot (Make-Rot "x" 22.5 @(7.0, 9.5, -5.0)) -inflate (-0.012) -customFaces @{ up = $featherTop9x3; down = $featherTop9x3 }))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_ur" @(8.25, 9.5, -9.0) @(9.75, 10.0, -4.5) $PAL_FEATHER "feather" -seed 54 -rot (Make-Rot "x" 22.5 @(9.0, 9.5, -5.0)) -inflate (-0.012) -customFaces @{ up = $featherTop9x3; down = $featherTop9x3 }))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_dl" @(6.25, 8.0, -9.0) @(7.75, 8.5, -4.5) $PAL_FEATHER "feather" -seed 55 -rot (Make-Rot "x" -22.5 @(7.0, 8.5, -5.0)) -inflate (-0.012) -customFaces @{ up = $featherTop9x3; down = $featherTop9x3 }))
    [void]$elems.Add((Add-Cube $pk $bmp "plume_dr" @(8.25, 8.0, -9.0) @(9.75, 8.5, -4.5) $PAL_FEATHER "feather" -seed 56 -rot (Make-Rot "x" -22.5 @(9.0, 8.5, -5.0)) -inflate (-0.012) -customFaces @{ up = $featherTop9x3; down = $featherTop9x3 }))
    # Slender cavitation dart projecting right through the heart of the crow-feather duster!
    [void]$elems.Add((Add-Cube $pk $bmp "dart_shaft" @(7.75, 8.75, -11.0) @(8.25, 9.25, -5.5) $PAL_SHRIMP_LT "shrimplt" -seed 57))
    [void]$elems.Add((Add-Cube $pk $bmp "dart_tip" @(7.75, 8.75, -12.5) @(8.25, 9.25, -11.0) $PAL_DART_STEEL "dartstl" -seed 58))

    Save-WeaponModel "feather_duster" $bmp $elems (Default-WeaponDisplay 0.66 0.60 0.68 @(-0.2, -0.3, 0.0))
}

# ==============================================================================
# 5. SOUL GALE (Leaf Blower + Soul Vacuum)
#    Chamfered industrial yellow blower housing with recessed circular turbine
#    grilles, clean enclosed rear D-handle & crimson trigger, angled wooden
#    carry handle, TRUE smooth octagonal blast duct, TRUE 3D hollow flared
#    steel blast nozzle with deep glowing cyan vortex core, and tilted glowing
#    cyan glass soul canister with adorable twin ghostly soul-skull spirits!
# ==============================================================================
function Build-SoulGale {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_BLOWER_YEL = @("#80530c", "#b87c16", "#e8a825", "#ffd04a", "#ffef99")
    $PAL_BLOWER_STL = @("#262c36", "#3c4452", "#566275", "#76859c", "#9baac2")
    $PAL_STEEL_LT   = @("#4d5769", "#6c798f", "#909fb8", "#b8c7de", "#e2ebf7")
    $PAL_SOUL_GLASS = @("#125a66", "#1e94a1", "#3ad1d6", "#8af7f2", "#e6ffff")
    $PAL_HANDLE_WD  = @("#3b291c", "#573d2a", "#75543b", "#966f51", "#ba906e")
    $PAL_TRIGGER_RD = @("#701515", "#a62222", "#db3535", "#f75959", "#ff9999")

    # Circular recessed turbine intake grille pod (8x8)
    $intakeGrille = New-CustomFace $pk $bmp 8 8 "soulgale_grille_8x8" { param($b,$x,$y,$w,$h)
        $yl = @($PAL_BLOWER_YEL | ForEach-Object { HexColor $_ })
        $st = @($PAL_BLOWER_STL | ForEach-Object { HexColor $_ })
        $cx = 3.5; $cy = 3.5
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -gt 3.6) { $c = if ($j -lt 4) { $yl[3] } else { $yl[1] } }
                elseif ($d -gt 2.8) { $c = if ($i + $j -lt 7) { $st[3] } else { $st[1] } }
                elseif ($d -lt 1.0) { $c = $st[4] }
                else { $c = if (($j % 2) -eq 0) { $st[0] } else { $st[2] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Luminous cyan glass soul tank side (8x10) with crisp rounded ghost-skull wisp spirits!
    $soulJarSide = New-CustomFace $pk $bmp 8 10 "soulgale_jar_8x10" { param($b,$x,$y,$w,$h)
        $gl = @($PAL_SOUL_GLASS | ForEach-Object { HexColor $_ })
        $eye = HexColor "#0b2e38"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($i -eq 0 -or $i -eq ($w - 1) -or $j -eq 0 -or $j -eq ($h - 1)) {
                    $c = if ($j -eq 0 -or $i -eq 0) { $gl[3] } else { $gl[1] }
                } elseif ($i -eq 1 -and $j -ge 1 -and $j -le 8) {
                    $c = $gl[3] # glossy cyan glass highlight strip
                } else {
                    $c = if ($j -le 4) { $gl[2] } else { $gl[1] }
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
        # Adorable Ghost-Skull Spirit #1 (upper-left, clean 3px white skull dome + twin dark eyes + wispy tail!)
        Set-Px $b ($x + 1) ($y + 1) $gl[3]; Set-Px $b ($x + 2) ($y + 1) $gl[4]; Set-Px $b ($x + 3) ($y + 1) $gl[3]
        Set-Px $b ($x + 1) ($y + 2) $gl[4]; Set-Px $b ($x + 2) ($y + 2) $gl[4]; Set-Px $b ($x + 3) ($y + 2) $gl[4]
        Set-Px $b ($x + 1) ($y + 3) $eye;   Set-Px $b ($x + 2) ($y + 3) $gl[4]; Set-Px $b ($x + 3) ($y + 3) $eye
        Set-Px $b ($x + 2) ($y + 4) $gl[4]; Set-Px $b ($x + 2) ($y + 5) $gl[3]; Set-Px $b ($x + 1) ($y + 6) $gl[3]

        # Adorable Ghost-Skull Spirit #2 (lower-right, glowing ethereal skull wisp!)
        Set-Px $b ($x + 4) ($y + 4) $gl[3]; Set-Px $b ($x + 5) ($y + 4) $gl[4]; Set-Px $b ($x + 6) ($y + 4) $gl[3]
        Set-Px $b ($x + 4) ($y + 5) $gl[4]; Set-Px $b ($x + 5) ($y + 5) $gl[4]; Set-Px $b ($x + 6) ($y + 5) $gl[4]
        Set-Px $b ($x + 4) ($y + 6) $eye;   Set-Px $b ($x + 5) ($y + 6) $gl[4]; Set-Px $b ($x + 6) ($y + 6) $eye
        Set-Px $b ($x + 5) ($y + 7) $gl[4]; Set-Px $b ($x + 5) ($y + 8) $gl[3]
    }

    # Recessed glowing cyan soul-vortex core inside hollow blast nozzle (6x6)
    $vortexCore = New-CustomFace $pk $bmp 6 6 "soulgale_vortex_6x6" { param($b,$x,$y,$w,$h)
        $gl = @($PAL_SOUL_GLASS | ForEach-Object { HexColor $_ })
        $dk = HexColor "#101820"
        $cx = 2.5; $cy = 2.5
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 1.1) { $c = $gl[4] }
                elseif ($d -lt 2.0) { $c = $gl[3] }
                elseif ($d -lt 2.7) { $c = $gl[2] }
                elseif ($d -lt 3.2) { $c = $gl[0] }
                else { $c = $dk }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Chamfered Industrial Yellow Leaf Blower Turbine Housing (z = -0.5..6.0) — zero z-fighting!
    [void]$elems.Add((Add-Cube $pk $bmp "turbine_core" @(5.25, 5.0, -0.5) @(10.75, 10.0, 5.5) $PAL_BLOWER_YEL "blowyel" -seed 10))
    [void]$elems.Add((Add-Cube $pk $bmp "turbine_top_cap" @(5.75, 10.0, 0.0) @(10.25, 10.5, 5.0) $PAL_BLOWER_YEL "blowyel" -seed 11 -skipFaces @("down")))
    [void]$elems.Add((Add-Cube $pk $bmp "turbine_rear_cap" @(5.75, 5.5, 5.5) @(10.25, 9.5, 6.0) $PAL_BLOWER_YEL "blowyel" -seed 12 -skipFaces @("north")))
    [void]$elems.Add((Add-Cube $pk $bmp "turbine_skid" @(5.5, 4.5, -0.5) @(10.5, 5.0, 5.5) $PAL_BLOWER_STL "blowstl" -seed 13 -skipFaces @("up")))
    [void]$elems.Add((Add-Cube $pk $bmp "intake_pod_l" @(4.75, 5.5, 0.5) @(5.25, 9.5, 4.5) $PAL_BLOWER_YEL "blowyel" -seed 14 -customFaces @{ west = $intakeGrille } -skipFaces @("east")))
    [void]$elems.Add((Add-Cube $pk $bmp "intake_pod_r" @(10.75, 5.5, 0.5) @(11.25, 9.5, 4.5) $PAL_BLOWER_YEL "blowyel" -seed 15 -customFaces @{ east = $intakeGrille } -skipFaces @("west")))

    # 2. Clean Enclosed Rear Yellow D-Handle & Crimson Safety Trigger (z = 5.5..10.0)
    [void]$elems.Add((Add-Cube $pk $bmp "dhandle_top" @(7.0, 9.0, 5.5) @(9.0, 10.0, 10.0) $PAL_BLOWER_YEL "blowyel" -seed 20))
    [void]$elems.Add((Add-Cube $pk $bmp "dhandle_bot" @(7.0, 5.0, 5.5) @(9.0, 6.0, 10.0) $PAL_BLOWER_YEL "blowyel" -seed 21))
    [void]$elems.Add((Add-Cube $pk $bmp "dhandle_grip" @(7.25, 6.0, 8.5) @(8.75, 9.0, 10.0) $PAL_BLOWER_STL "blowstl" -seed 22))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_red" @(7.5, 7.5, 7.5) @(8.5, 9.0, 8.5) $PAL_TRIGGER_RD "trigred" -seed 23))

    # 3. Heavy Ribbed Front Transition Collar & Angled Wooden Carry Handle (z = -3.5..-0.5)
    [void]$elems.Add((Add-Cube $pk $bmp "front_collar" @(5.5, 5.25, -3.5) @(10.5, 9.75, -0.5) $PAL_BLOWER_STL "blowstl" -seed 26 -panelSeam $true))
    [void]$elems.Add((Add-Cube $pk $bmp "front_collar_cap" @(6.0, 4.75, -3.0) @(10.0, 10.25, -1.0) $PAL_BLOWER_STL "blowstl" -seed 27))
    [void]$elems.Add((Add-Cube $pk $bmp "front_collar_rib" @(5.25, 5.5, -2.5) @(10.75, 9.5, -1.5) $PAL_STEEL_LT "steellt" -seed 28))
    [void]$elems.Add((Add-Cube $pk $bmp "carry_strut_l" @(5.75, 9.5, -2.75) @(6.75, 12.5, -1.75) $PAL_BLOWER_STL "blowstl" -seed 29 -rot (Make-Rot "x" -22.5 @(8.0, 9.75, -2.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "carry_strut_r" @(9.25, 9.5, -2.75) @(10.25, 12.5, -1.75) $PAL_BLOWER_STL "blowstl" -seed 30 -rot (Make-Rot "x" -22.5 @(8.0, 9.75, -2.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "carry_bar" @(5.5, 12.0, -4.0) @(10.5, 13.0, -2.5) $PAL_HANDLE_WD "handwd" -seed 31 -woodGrain $true))

    # 4. TRUE Smooth Octagonal Blast Duct, Yellow Band & TRUE 3D Hollow Flared Nozzle (z = -12.0..-3.5)
    Add-OctZ $elems $pk $bmp "nozzle_duct" 8.0 7.5 -8.0 -3.5 3.5 1.5 $PAL_BLOWER_STL "blowstl" -seed 32
    Add-OctZ $elems $pk $bmp "nozzle_band" 8.0 7.5 -9.0 -8.0 4.0 1.5 $PAL_BLOWER_YEL "blowyel" -seed 36
    # TRUE 3D Hollow Flared Steel Blast Mouth (4 sculpted perimeter walls + deep glowing cyan vortex core!)
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_wall_top" @(5.5, 9.0, -12.0) @(10.5, 10.0, -9.0) $PAL_STEEL_LT "steellt" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_wall_bot" @(5.5, 5.0, -12.0) @(10.5, 6.0, -9.0) $PAL_STEEL_LT "steellt" -seed 41))
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_wall_l" @(5.5, 6.0, -12.0) @(6.5, 9.0, -9.0) $PAL_STEEL_LT "steellt" -seed 42))
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_wall_r" @(9.5, 6.0, -12.0) @(10.5, 9.0, -9.0) $PAL_STEEL_LT "steellt" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_vortex_core" @(6.5, 6.0, -10.0) @(9.5, 9.0, -9.0) $PAL_SOUL_GLASS "soulglass" -seed 44 -light 14 -customFaces @{ north = $vortexCore }))

    # 5. Tilted Glowing Spectral Cyan Soul Canister Mounted Cleanly on Top! (zero z-fighting!)
    $jarOrig = @(8.0, 10.75, 2.5)
    $jarRot  = Make-Rot "x" 22.5 $jarOrig
    [void]$elems.Add((Add-Cube $pk $bmp "canister_socket" @(5.75, 10.5, 0.25) @(10.25, 11.5, 4.75) $PAL_BLOWER_STL "blowstl" -seed 45 -skipFaces @("down")))
    [void]$elems.Add((Add-Cube $pk $bmp "canister_glass" @(6.0, 10.75, 0.5) @(10.0, 15.75, 4.5) $PAL_SOUL_GLASS "soulglass" -seed 46 -light 14 -rot $jarRot -inflate (-0.008) -customFaces @{ north = $soulJarSide; south = $soulJarSide; east = $soulJarSide; west = $soulJarSide }))
    [void]$elems.Add((Add-Cube $pk $bmp "canister_cap" @(5.75, 15.75, 0.25) @(10.25, 16.75, 4.75) $PAL_STEEL_LT "steellt" -seed 47 -light 6 -rot $jarRot -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "canister_valve" @(7.0, 16.75, 1.5) @(9.0, 17.25, 3.5) $PAL_BLOWER_STL "blowstl" -seed 48 -rot $jarRot -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "jar_strut_fl" @(5.75, 10.75, 0.25) @(6.25, 15.75, 0.75) $PAL_BLOWER_STL "blowstl" -seed 49 -rot $jarRot -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "jar_strut_fr" @(9.75, 10.75, 0.25) @(10.25, 15.75, 0.75) $PAL_BLOWER_STL "blowstl" -seed 50 -rot $jarRot -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "jar_strut_bl" @(5.75, 10.75, 4.25) @(6.25, 15.75, 4.75) $PAL_BLOWER_STL "blowstl" -seed 51 -rot $jarRot -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "jar_strut_br" @(9.75, 10.75, 4.25) @(10.25, 15.75, 4.75) $PAL_BLOWER_STL "blowstl" -seed 52 -rot $jarRot -inflate (-0.008)))

    Save-WeaponModel "soul_gale" $bmp $elems (Default-WeaponDisplay 0.60 0.56 0.64 @(-0.2, -0.8, 0.0))
}

# ==============================================================================
# Run All 5 Builders!
# ==============================================================================
Write-Host "Building all 5 Hero-Tier Ranged Item Fusion 3D models..." -ForegroundColor Cyan
Build-ChumCannon
Build-HarpoonHookshot
Build-HolyRay
Build-FeatherDuster
Build-SoulGale
Write-Host "ALL 5 RANGED FUSION 3D MODELS BUILT & AUDITED SUCCESSFULLY!" -ForegroundColor Green
