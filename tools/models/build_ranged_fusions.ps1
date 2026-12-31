# ==============================================================================
# Build Script: 5 Ranged Item Fusions — Mojang Jappa 128x128 3D Models
#   1. chum_cannon       (Fish Gun + Remington 870)
#   2. harpoon_hookshot  (Grapple Claw + Harpoon Gun)
#   3. holy_ray          (Crucifix + Ray Gun)
#   4. feather_duster    (Shrimp Pistol + Crow Feather)
#   5. soul_gale         (Leaf Blower + Soul Vacuum)
#
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, valid numeric
# angles {-45, -22.5, 0, 22.5, 45}, coordinates within [-16, 32], calm
# rivet-free Mojang Jappa shading, and 0 Audit-Model violations enforced!
# ==============================================================================
$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$rootDir   = Split-Path -Parent (Split-Path -Parent $scriptDir)
. (Join-Path $rootDir "tools\jappa_3d_helpers.ps1")

$texDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"
$itemDir = Join-Path $rootDir "src\main\resources\assets\tomyen\items"
New-Item -ItemType Directory -Force -Path $texDir, $modDir, $itemDir | Out-Null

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

function Assert-CoordBounds($elements, [string]$label) {
    foreach ($el in $elements) {
        foreach ($v in @($el.from[0], $el.from[1], $el.from[2], $el.to[0], $el.to[1], $el.to[2])) {
            if ($v -lt -16.0 -or $v -gt 32.0) {
                throw "BOUND VIOLATION [$label] $($el.name): coord=$v outside [-16, 32]"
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

function Default-WeaponDisplay([double]$guiScale = 0.68, [double]$fpScale = 0.62, [double]$tpScale = 0.70, [double[]]$guiTrans = @(-0.25, -0.5, 0.0)) {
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
        credit       = "tomyen $id - Mojang Jappa 128x128 3D model (build_ranged_fusions.ps1)"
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

    $itemDef = [ordered]@{
        model = [ordered]@{
            type  = "minecraft:model"
            model = "tomyen:item/$id"
        }
    }
    Save-Utf8NoBom (Join-Path $itemDir "$id.json") ($itemDef | ConvertTo-Json -Depth 6)
}

# ==============================================================================
# 1. CHUM CANNON (Fish Gun + Remington 870)
# ==============================================================================
function Build-ChumCannon {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_STEEL_REC  = @("#292f38", "#3d4654", "#545f70", "#717e91", "#93a1b5")
    $PAL_STEEL_DARK = @("#1c2026", "#2c323b", "#3e4652", "#55606e", "#717e8f")
    $PAL_DRUM_TIN   = @("#384a4f", "#516970", "#6f8a91", "#92adb3", "#b8cfd4")
    $PAL_OAK        = @("#4d3119", "#6e4826", "#916238", "#b37e4d", "#d49f6c")
    $PAL_OAK_FIN    = @("#7a5a3a", "#9e7a54", "#c29d74", "#dec099", "#f2dec2")
    $PAL_FISH_TEAL  = @("#224c5c", "#326c80", "#4990a3", "#6db4c2", "#9bd6de")
    $PAL_FISH_BELLY = @("#446e6b", "#60948e", "#82b8b0", "#aad6cf", "#d4ede8")
    $PAL_SEAWEED    = @("#1f3d1d", "#2f5c28", "#457d36", "#629e4a", "#86bd68")
    $PAL_MOUTH_DARK = @("#14262b", "#1e3840", "#2a4e57", "#3a6873", "#4e838f")

    # Custom painter: Remington receiver side with ejection port (14x7)
    $recSide = New-CustomFace $pk $bmp 14 7 "chum_rec_side" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_STEEL_REC -seed 11 -panelSeam $false
        $dk = HexColor "#1c2026"; $lt = HexColor "#717e91"; $md = HexColor "#3d4654"
        # Ejection port slot at front-upper receiver
        for ($j = 1; $j -le 3; $j++) {
            for ($i = 2; $i -le 7; $i++) {
                Set-Px $b ($x + $i) ($y + $j) $(if ($j -eq 1) { $dk } else { $md })
            }
        }
        for ($i = 2; $i -le 7; $i++) { Set-Px $b ($x + $i) ($y + 4) $lt }
    }

    # Custom painter: Chum drum magazine side face (8x8) with brass band & concentric hub
    $drumFace = New-CustomFace $pk $bmp 8 8 "chum_drum_side" { param($b,$x,$y,$w,$h)
        $tin = @($PAL_DRUM_TIN | ForEach-Object { HexColor $_ })
        $br  = @($PAL_BRASS | ForEach-Object { HexColor $_ })
        $cx = 3.5; $cy = 3.5
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 1.3) { $c = $tin[0] }
                elseif ($d -lt 2.2) { $c = if ($j -lt 3) { $br[4] } else { $br[2] } }
                elseif ($d -lt 3.4) { $c = if ($i + $j -lt 6) { $tin[3] } else { $tin[2] } }
                else { $c = if ($j -lt 4) { $tin[2] } else { $tin[1] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Custom painter: Scaly blue-green fish head side with crisp fish eye! (8x8)
    $fishHeadSide = New-CustomFace $pk $bmp 8 8 "chum_fish_head_side" { param($b,$x,$y,$w,$h)
        $tl = @($PAL_FISH_TEAL | ForEach-Object { HexColor $_ })
        $bl = @($PAL_FISH_BELLY | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -ge 6) {
                    $c = if ((($i + $j) % 2) -eq 0) { $bl[3] } else { $bl[2] }
                } else {
                    # Subtle fish scales pattern
                    $sc = (($i + ($j % 2)) % 2)
                    $idx = if ($j -le 1) { 3 - $sc } elseif ($j -le 3) { 2 + $sc } else { 1 + $sc }
                    $c = $tl[$idx]
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
        # Crisp Jappa fish eye (3x3 pale cream ring + dark pupil) near front-top
        $cream = HexColor "#f2f0dc"; $rim = HexColor "#1e3840"; $pupil = HexColor "#12171c"
        for ($ey = 1; $ey -le 3; $ey++) {
            for ($ex = 1; $ex -le 3; $ex++) {
                Set-Px $b ($x + $ex) ($y + $ey) $cream
            }
        }
        Set-Px $b ($x + 2) ($y + 2) $pupil
        Set-Px $b ($x + 1) ($y + 1) $rim
    }

    # Custom painter: Fish snout side with scales & pale teeth lip (7x4)
    $fishSnoutSide = New-CustomFace $pk $bmp 7 4 "chum_fish_snout_side" { param($b,$x,$y,$w,$h)
        $tl = @($PAL_FISH_TEAL | ForEach-Object { HexColor $_ })
        $bl = @($PAL_FISH_BELLY | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -eq 3) {
                    $c = if (($i % 2) -eq 0) { $bl[4] } else { $bl[1] } # toothy lip!
                } else {
                    $c = $tl[(ClampVal (3 - $j + (($i % 2) * 0.5)) 1 4)]
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Custom painter: Fish head scales back/top (8x8)
    $fishScaleTop = New-CustomFace $pk $bmp 8 8 "chum_fish_top" { param($b,$x,$y,$w,$h)
        $tl = @($PAL_FISH_TEAL | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $sc = (($i + ($j % 2)) % 2)
                $idx = if ($i -eq 0 -or $i -eq ($w - 1)) { 1 } else { 2 + $sc }
                Set-Px $b ($x + $i) ($y + $j) $tl[$idx]
            }
        }
    }

    # 1. Oak Fish-Tail Stock (z = 4.5..14.0)
    [void]$elems.Add((Add-Cube $pk $bmp "stock_neck" @(6.75, 6.75, 4.5) @(9.25, 9.25, 8.0) $PAL_OAK "oak" -seed 10 -woodGrain $true -rot (Make-Rot "x" 22.5 @(8.0, 8.5, 5.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_body" @(6.5, 5.5, 7.5) @(9.5, 8.5, 11.5) $PAL_OAK "oak" -seed 11 -woodGrain $true))
    [void]$elems.Add((Add-Cube $pk $bmp "tail_upper" @(7.0, 7.0, 10.5) @(9.0, 10.5, 13.0) $PAL_OAK "oak" -seed 12 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 11.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tail_lower" @(7.0, 4.5, 10.5) @(9.0, 7.5, 13.0) $PAL_OAK "oak" -seed 13 -woodGrain $true -rot (Make-Rot "x" 22.5 @(8.0, 7.0, 11.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tail_tip_up" @(7.25, 8.5, 12.5) @(8.75, 11.0, 13.5) $PAL_OAK_FIN "oakfin" -seed 14 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 12.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tail_tip_dn" @(7.25, 4.0, 12.5) @(8.75, 6.5, 13.5) $PAL_OAK_FIN "oakfin" -seed 15 -woodGrain $true -rot (Make-Rot "x" 22.5 @(8.0, 6.5, 12.5)) -inflate (-0.008)))

    # 2. Steel Remington 870 Receiver + Top Rail + Trigger Guard (z = -1.5..5.5)
    [void]$elems.Add((Add-Cube $pk $bmp "receiver" @(6.5, 7.0, -1.5) @(9.5, 10.5, 5.5) $PAL_STEEL_REC "steelrec" -seed 20 -customFaces @{ west = $recSide; east = $recSide }))
    [void]$elems.Add((Add-Cube $pk $bmp "top_rail" @(7.25, 10.5, -1.0) @(8.75, 11.0, 4.5) $PAL_STEEL_DARK "steeldark" -seed 21))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_sight" @(7.25, 11.0, 3.0) @(8.75, 11.5, 4.0) $PAL_STEEL_REC "steelrec" -seed 22))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_guard" @(7.5, 5.5, 2.5) @(8.5, 7.0, 5.0) $PAL_STEEL_DARK "steeldark" -seed 23))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_blade" @(7.75, 6.0, 3.25) @(8.25, 7.0, 3.75) $PAL_BRASS "brass" -seed 24))

    # 3. Underslung Cylindrical Chum Drum Magazine (z = -1.0..3.0, y = 3.5..7.5)
    [void]$elems.Add((Add-Cube $pk $bmp "chum_drum_core" @(5.75, 3.5, -1.0) @(10.25, 7.5, 3.0) $PAL_DRUM_TIN "drumtin" -seed 30 -customFaces @{ west = $drumFace; east = $drumFace }))
    [void]$elems.Add((Add-Cube $pk $bmp "chum_drum_oct" @(6.25, 4.0, -0.5) @(9.75, 7.0, 2.5) $PAL_DRUM_TIN "drumtin_o" -seed 31 -rot (Make-Rot "x" 45 @(8.0, 5.5, 1.0)) -inflate (-0.01) -skipFaces @("east","west")))
    [void]$elems.Add((Add-Cube $pk $bmp "chum_drum_band" @(7.5, 3.25, -1.25) @(8.5, 7.75, 3.25) $PAL_BRASS "brass" -seed 32))
    [void]$elems.Add((Add-Cube $pk $bmp "chum_drum_feed" @(7.0, 6.5, 0.0) @(9.0, 7.5, 2.0) $PAL_STEEL_DARK "steeldark" -seed 33))

    # 4. Steel Barrel Tube + Oak Pump Forend + Draping Seaweed (z = -5.5..-1.5)
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_tube" @(7.0, 8.75, -5.0) @(9.0, 10.25, -1.5) $PAL_STEEL_DARK "steeldark" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "pump_tube" @(6.75, 6.75, -5.5) @(9.25, 8.75, -1.5) $PAL_OAK "oak" -seed 41 -woodGrain $true))
    # Seaweed wrapped around pump grip & hanging fronds!
    [void]$elems.Add((Add-Cube $pk $bmp "seaweed_wrap_a" @(6.25, 6.25, -5.25) @(9.75, 8.75, -3.75) $PAL_SEAWEED "seaweed" -seed 42))
    [void]$elems.Add((Add-Cube $pk $bmp "seaweed_wrap_b" @(6.5, 6.5, -3.25) @(9.5, 8.5, -2.25) $PAL_SEAWEED "seaweed" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "seaweed_frond_l" @(6.25, 3.75, -4.75) @(6.75, 6.75, -3.75) $PAL_SEAWEED "seaweed" -seed 44 -rot (Make-Rot "z" 22.5 @(6.5, 6.5, -4.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "seaweed_frond_r" @(9.25, 4.0, -4.5) @(9.75, 6.5, -3.5) $PAL_SEAWEED "seaweed" -seed 45 -rot (Make-Rot "z" -22.5 @(9.5, 6.5, -4.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "seaweed_frond_m" @(7.5, 4.5, -5.5) @(8.5, 7.0, -5.0) $PAL_SEAWEED "seaweed" -seed 46 -rot (Make-Rot "x" 22.5 @(8.0, 6.75, -5.25)) -inflate (-0.008)))

    # 5. Gaping Scaly Fish-Head Barrel (z = -12.0..-4.5)
    [void]$elems.Add((Add-Cube $pk $bmp "fish_head_rear" @(6.0, 6.5, -8.5) @(10.0, 10.5, -4.5) $PAL_FISH_TEAL "fishteal" -seed 50 -customFaces @{ west = $fishHeadSide; east = $fishHeadSide; up = $fishScaleTop }))
    # Dorsal fin crest on top of fish head
    [void]$elems.Add((Add-Cube $pk $bmp "fish_dorsal_base" @(7.5, 10.5, -7.5) @(8.5, 11.5, -5.0) $PAL_FISH_BELLY "fishbelly" -seed 51))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_dorsal_tip" @(7.5, 11.5, -6.5) @(8.5, 12.5, -5.0) $PAL_FISH_TEAL "fishteal" -seed 52))
    # Upper snout / jaw jutting forward over dark throat
    [void]$elems.Add((Add-Cube $pk $bmp "fish_upper_jaw" @(6.0, 8.5, -12.0) @(10.0, 10.5, -8.5) $PAL_FISH_TEAL "fishteal" -seed 53 -customFaces @{ west = $fishSnoutSide; east = $fishSnoutSide }))
    # Recessed dark mouth throat bore
    [void]$elems.Add((Add-Cube $pk $bmp "fish_throat" @(6.5, 7.0, -9.5) @(9.5, 9.0, -8.0) $PAL_MOUTH_DARK "mouthdk" -seed 54))
    # Gaping lower jaw & chin!
    [void]$elems.Add((Add-Cube $pk $bmp "fish_lower_jaw" @(6.25, 5.5, -11.5) @(9.75, 7.0, -8.0) $PAL_FISH_BELLY "fishbelly" -seed 55 -rot (Make-Rot "x" -22.5 @(8.0, 7.0, -8.25)) -inflate (-0.008)))
    # Side cheeks framing the open mouth
    [void]$elems.Add((Add-Cube $pk $bmp "fish_cheek_l" @(6.0, 7.0, -10.0) @(6.5, 9.0, -8.5) $PAL_FISH_TEAL "fishteal" -seed 56))
    [void]$elems.Add((Add-Cube $pk $bmp "fish_cheek_r" @(9.5, 7.0, -10.0) @(10.0, 9.0, -8.5) $PAL_FISH_TEAL "fishteal" -seed 57))

    Save-WeaponModel "chum_cannon" $bmp $elems (Default-WeaponDisplay 0.60 0.56 0.64 @(-0.2, -0.5, 0.0))
}

# ==============================================================================
# 2. HARPOON HOOKSHOT (Grapple Claw + Harpoon Gun)
# ==============================================================================
function Build-HarpoonHookshot {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_PATINA_ARM = @("#26473b", "#386957", "#4f8a73", "#6fad94", "#97d1b9")
    $PAL_GUNMETAL   = @("#232830", "#353c47", "#4b5563", "#667385", "#8796ab")
    $PAL_PIPE_SILV  = @("#555e6b", "#768294", "#9ba8ba", "#c2cee0", "#e6eef7")
    $PAL_CLAW_YEL   = @("#7d5610", "#b37e19", "#e0a928", "#fad04b", "#fff099")
    $PAL_CABLE_GRY  = @("#454c57", "#616a78", "#828d9e", "#a7b3c4", "#cfd9e8")
    $PAL_SPEAR_STL  = @("#4b5566", "#6c7a8f", "#92a2b8", "#bccbe0", "#e8f2ff")
    $PAL_GRIP_WOOD  = @("#382313", "#57381f", "#784f2c", "#99683e", "#ba8657")

    # Custom painter: coiled winch cable spool (6x6)
    $cableWrap = New-CustomFace $pk $bmp 6 6 "harpoon_cable_6x6" { param($b,$x,$y,$w,$h)
        $cb = @($PAL_CABLE_GRY | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $strand = ($i % 2)
                $shade = if ($j -eq 0) { 4 } elseif ($j -eq ($h - 1)) { 0 } elseif ($j -le 2) { 3 - $strand } else { 1 + $strand }
                Set-Px $b ($x + $i) ($y + $j) $cb[$shade]
            }
        }
    }

    # Custom painter: winch drum side flange (7x7)
    $winchFlange = New-CustomFace $pk $bmp 7 7 "harpoon_flange_7x7" { param($b,$x,$y,$w,$h)
        $pt = @($PAL_PATINA_ARM | ForEach-Object { HexColor $_ })
        $br = @($PAL_BRASS | ForEach-Object { HexColor $_ })
        $cx = 3.0; $cy = 3.0
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 1.2) { $c = $br[3] }
                elseif ($d -lt 2.4) { $c = $pt[2] }
                else { $c = if ($j -lt 3) { $pt[3] } else { $pt[1] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Patina & Gunmetal Pneumatic Receiver (z = 0.0..8.0)
    [void]$elems.Add((Add-Cube $pk $bmp "receiver_core" @(6.25, 7.5, 0.0) @(9.75, 11.0, 8.0) $PAL_PATINA_ARM "patina" -seed 10 -panelSeam $true -verdigris $true))
    [void]$elems.Add((Add-Cube $pk $bmp "receiver_brass_band" @(6.0, 7.25, 2.0) @(10.0, 11.25, 3.5) $PAL_BRASS "brass" -seed 11))
    [void]$elems.Add((Add-Cube $pk $bmp "receiver_rear_cap" @(6.5, 7.5, 8.0) @(9.5, 11.5, 9.5) $PAL_GUNMETAL "gunmetal" -seed 12))
    # Pneumatic pressure tubing along top & sides
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_top_back" @(7.5, 11.5, 2.0) @(8.5, 12.5, 7.0) $PAL_PIPE_SILV "pipesilv" -seed 13))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_top_post_r" @(7.5, 11.0, 6.0) @(8.5, 11.5, 7.0) $PAL_GUNMETAL "gunmetal" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_top_post_f" @(7.5, 11.0, 2.0) @(8.5, 11.5, 3.0) $PAL_GUNMETAL "gunmetal" -seed 15))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_top_front" @(7.5, 11.0, -3.5) @(8.5, 12.0, 1.5) $PAL_PIPE_SILV "pipesilv" -seed 16))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_side_l" @(5.25, 9.0, 1.0) @(6.25, 10.0, 6.5) $PAL_PIPE_SILV "pipesilv" -seed 17))
    [void]$elems.Add((Add-Cube $pk $bmp "pipe_side_r" @(9.75, 9.0, 1.0) @(10.75, 10.0, 6.5) $PAL_PIPE_SILV "pipesilv" -seed 18))

    # 2. Wooden Grip & Trigger Guard (z = 4.5..8.0)
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.0, 3.5, 5.5) @(9.0, 7.5, 7.5) $PAL_GRIP_WOOD "gripwood" -seed 20 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 6.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_cap" @(6.75, 3.25, 6.5) @(9.25, 4.25, 8.5) $PAL_PATINA_ARM "patina" -seed 21 -rot (Make-Rot "x" -22.5 @(8.0, 4.0, 7.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_guard" @(7.5, 5.5, 3.0) @(8.5, 7.5, 5.5) $PAL_GUNMETAL "gunmetal" -seed 22))

    # 3. Underslung Winch Drum with Coiled Steel Cable (z = -1.5..3.0, y = 3.5..7.5)
    [void]$elems.Add((Add-Cube $pk $bmp "winch_spool" @(6.5, 4.0, -1.0) @(9.5, 7.0, 2.0) $PAL_CABLE_GRY "cable" -seed 30 -customFaces @{ north = $cableWrap; south = $cableWrap; down = $cableWrap; up = $cableWrap }))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_flange_l" @(5.5, 3.75, -1.25) @(6.5, 7.25, 2.25) $PAL_PATINA_ARM "patina" -seed 31 -customFaces @{ west = $winchFlange; east = $winchFlange }))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_flange_r" @(9.5, 3.75, -1.25) @(10.5, 7.25, 2.25) $PAL_PATINA_ARM "patina" -seed 32 -customFaces @{ west = $winchFlange; east = $winchFlange }))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_tail" @(7.75, 2.25, 0.25) @(8.25, 4.25, 0.75) $PAL_CABLE_GRY "cable" -seed 33))

    # 4. Pneumatic Barrel, Under-Tube & Front Grapple Collar (z = -6.5..0.0)
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_main" @(6.75, 8.25, -5.0) @(9.25, 10.75, 0.0) $PAL_GUNMETAL "gunmetal" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_under" @(7.25, 7.0, -4.5) @(8.75, 8.5, 0.0) $PAL_BRASS "brass" -seed 41))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_collar" @(6.25, 7.75, -6.5) @(9.75, 11.25, -4.5) $PAL_PATINA_ARM "patina" -seed 42))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_collar_ring" @(6.5, 8.0, -7.0) @(9.5, 11.0, -6.5) $PAL_BRASS "brass" -seed 43))

    # 5. Three-Pronged Yellow & Steel Mechanical Grapple Claw around the Spearhead! (z = -10.5..-6.0)
    # Top prong
    [void]$elems.Add((Add-Cube $pk $bmp "claw_top_arm" @(7.5, 10.5, -8.5) @(8.5, 11.5, -6.0) $PAL_CLAW_YEL "clawyel" -seed 50 -rot (Make-Rot "x" 22.5 @(8.0, 10.75, -6.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_top_tip" @(7.5, 11.0, -10.5) @(8.5, 12.0, -8.0) $PAL_SPEAR_STL "spearstl" -seed 51 -rot (Make-Rot "x" -22.5 @(8.0, 11.5, -8.25)) -inflate (-0.008)))
    # Bottom-left prong
    [void]$elems.Add((Add-Cube $pk $bmp "claw_bl_arm" @(5.0, 7.25, -8.5) @(6.5, 8.25, -6.0) $PAL_CLAW_YEL "clawyel" -seed 52 -rot (Make-Rot "y" -22.5 @(6.5, 7.75, -6.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_bl_tip" @(5.0, 7.25, -10.5) @(6.0, 8.25, -8.0) $PAL_SPEAR_STL "spearstl" -seed 53 -rot (Make-Rot "y" 22.5 @(5.5, 7.75, -8.25)) -inflate (-0.008)))
    # Bottom-right prong
    [void]$elems.Add((Add-Cube $pk $bmp "claw_br_arm" @(9.5, 7.25, -8.5) @(11.0, 8.25, -6.0) $PAL_CLAW_YEL "clawyel" -seed 54 -rot (Make-Rot "y" 22.5 @(9.5, 7.75, -6.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "claw_br_tip" @(10.0, 7.25, -10.5) @(11.0, 8.25, -8.0) $PAL_SPEAR_STL "spearstl" -seed 55 -rot (Make-Rot "y" -22.5 @(10.5, 7.75, -8.25)) -inflate (-0.008)))

    # 6. Barbed Iron Harpoon Spearhead Jutting Forward (z = -15.0..-6.5)
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_shaft" @(7.5, 9.0, -13.0) @(8.5, 10.0, -6.5) $PAL_GUNMETAL "gunmetal" -seed 60))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_tip_core" @(7.5, 9.0, -15.0) @(8.5, 10.0, -13.0) $PAL_SPEAR_STL "spearstl" -seed 61))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_barb_l" @(6.5, 9.0, -13.5) @(8.0, 10.0, -12.0) $PAL_SPEAR_STL "spearstl" -seed 62 -rot (Make-Rot "y" -45 @(8.0, 9.5, -13.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_barb_r" @(8.0, 9.0, -13.5) @(9.5, 10.0, -12.0) $PAL_SPEAR_STL "spearstl" -seed 63 -rot (Make-Rot "y" 45 @(8.0, 9.5, -13.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "harpoon_barb_u" @(7.5, 9.5, -13.5) @(8.5, 11.0, -12.0) $PAL_SPEAR_STL "spearstl" -seed 64 -rot (Make-Rot "x" 45 @(8.0, 9.5, -13.25)) -inflate (-0.008)))

    Save-WeaponModel "harpoon_hookshot" $bmp $elems (Default-WeaponDisplay 0.58 0.56 0.64 @(-0.2, -0.5, 0.0))
}

# ==============================================================================
# 3. HOLY RAY (Crucifix + Ray Gun)
# ==============================================================================
function Build-HolyRay {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_CHROME     = @("#556173", "#7b899e", "#a4b3c7", "#cfdced", "#f2f7fc")
    $PAL_CHROME_DK  = @("#39424f", "#535f70", "#738296", "#98a8bd", "#c2d0e3")
    $PAL_GOLD_ORN   = @("#734c0e", "#ab761a", "#dea52a", "#fad04b", "#fff2a6")
    $PAL_HOLY_GLOW  = @("#c98c1c", "#f0b835", "#ffdf6b", "#fff4b8", "#ffffff")

    # Custom painter: radiant golden emitter dish front face (7x7)
    $dishFront = New-CustomFace $pk $bmp 7 7 "holy_dish_7x7" { param($b,$x,$y,$w,$h)
        $gl = @($PAL_HOLY_GLOW | ForEach-Object { HexColor $_ })
        $gd = @($PAL_GOLD_ORN | ForEach-Object { HexColor $_ })
        $cx = 3.0; $cy = 3.0
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 1.3) { $c = $gl[4] }
                elseif ($d -lt 2.2) { $c = $gl[3] }
                elseif ($d -lt 2.9) { $c = $gl[2] }
                else { $c = if ($j -lt 3) { $gd[3] } else { $gd[1] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Custom painter: chrome receiver side with inlaid golden cross medallion (13x7)
    $bodySide = New-CustomFace $pk $bmp 13 7 "holy_body_side" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_CHROME -seed 15 -panelSeam $false
        $gd = @($PAL_GOLD_ORN | ForEach-Object { HexColor $_ })
        # Subtle inlaid gold horizontal line + cross emblem
        for ($i = 1; $i -le 11; $i++) { Set-Px $b ($x + $i) ($y + 3) $gd[2] }
        for ($j = 1; $j -le 5; $j++) { Set-Px $b ($x + 5) ($y + $j) $gd[3] }
        Set-Px $b ($x + 5) ($y + 3) $gd[4]
        Set-Px $b ($x + 4) ($y + 3) $gd[3]
        Set-Px $b ($x + 6) ($y + 3) $gd[3]
    }

    # 1. Retro-Scifi Chrome Cylindrical Receiver Body (z = -0.5..6.0)
    [void]$elems.Add((Add-Cube $pk $bmp "body_main" @(5.5, 7.5, -0.5) @(10.5, 11.0, 6.0) $PAL_CHROME "chrome" -seed 10 -customFaces @{ west = $bodySide; east = $bodySide }))
    [void]$elems.Add((Add-Cube $pk $bmp "body_top_bevel" @(6.5, 11.0, 0.0) @(9.5, 12.0, 5.5) $PAL_CHROME "chrome" -seed 11))
    [void]$elems.Add((Add-Cube $pk $bmp "body_bot_bevel" @(6.5, 6.5, 0.0) @(9.5, 7.5, 5.5) $PAL_CHROME_DK "chromedk" -seed 12))
    # Rear stepped golden emitter cap
    [void]$elems.Add((Add-Cube $pk $bmp "rear_ring" @(6.25, 7.75, 6.0) @(9.75, 10.75, 7.5) $PAL_GOLD_ORN "goldorn" -seed 13))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_bulb" @(7.0, 8.25, 7.5) @(9.0, 10.25, 8.5) $PAL_HOLY_GLOW "holyglow" -seed 14 -light 12 -glowCore $true))
    # Swept-back golden dorsal tail fin
    [void]$elems.Add((Add-Cube $pk $bmp "dorsal_fin_a" @(7.5, 11.5, 3.0) @(8.5, 13.0, 6.5) $PAL_GOLD_ORN "goldorn" -seed 15 -light 8 -rot (Make-Rot "x" 22.5 @(8.0, 11.5, 4.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "dorsal_fin_b" @(7.5, 12.5, 4.5) @(8.5, 13.5, 7.5) $PAL_HOLY_GLOW "holyglow" -seed 16 -light 11 -rot (Make-Rot "x" 22.5 @(8.0, 12.5, 5.5)) -inflate (-0.008)))

    # 2. Angled Chrome & Gold Pistol Grip + Gold Trigger Guard (z = 1.5..5.5)
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.0, 3.0, 2.5) @(9.0, 7.0, 4.5) $PAL_CHROME "chrome" -seed 20 -rot (Make-Rot "x" -22.5 @(8.0, 7.0, 3.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_pommel" @(6.75, 2.5, 3.25) @(9.25, 3.5, 5.75) $PAL_GOLD_ORN "goldorn" -seed 21 -rot (Make-Rot "x" -22.5 @(8.0, 3.0, 4.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_guard" @(7.5, 5.25, -0.5) @(8.5, 6.75, 2.5) $PAL_GOLD_ORN "goldorn" -seed 22))

    # 3. Gilded Front Collar + Tall Glowing Golden Crucifix Top Sight! (z = -2.5..-0.5)
    [void]$elems.Add((Add-Cube $pk $bmp "front_collar" @(5.75, 7.25, -2.5) @(10.25, 11.25, -0.5) $PAL_GOLD_ORN "goldorn" -seed 30 -light 6))
    # Glowing Golden Crucifix mounted on top!
    [void]$elems.Add((Add-Cube $pk $bmp "cross_base" @(7.25, 11.0, -2.25) @(8.75, 12.0, -0.75) $PAL_GOLD_ORN "goldorn" -seed 31 -light 10))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_vertical" @(7.5, 12.0, -2.0) @(8.5, 16.5, -1.0) $PAL_HOLY_GLOW "holyglow" -seed 32 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_arm" @(6.0, 14.25, -2.0) @(10.0, 15.25, -1.0) $PAL_HOLY_GLOW "holyglow" -seed 33 -light 14))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_finial_u" @(7.25, 16.0, -2.25) @(8.75, 17.0, -0.75) $PAL_GOLD_ORN "goldorn" -seed 34 -light 13))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_finial_l" @(5.0, 14.0, -2.25) @(6.0, 15.5, -0.75) $PAL_GOLD_ORN "goldorn" -seed 35 -light 13))
    [void]$elems.Add((Add-Cube $pk $bmp "cross_finial_r" @(10.0, 14.0, -2.25) @(11.0, 15.5, -0.75) $PAL_GOLD_ORN "goldorn" -seed 36 -light 13))

    # 4. Forward Barrel & 4-Way Graduated Glowing Golden Emitter Fins (z = -9.0..-2.5)
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_rod" @(7.0, 8.25, -9.5) @(9.0, 10.25, -2.5) $PAL_GOLD_ORN "goldorn" -seed 40 -light 8))
    # Fin Ring 1 (largest, near receiver)
    [void]$elems.Add((Add-Cube $pk $bmp "fin1_v" @(7.5, 6.25, -4.0) @(8.5, 12.25, -3.0) $PAL_HOLY_GLOW "holyglow" -seed 41 -light 13))
    [void]$elems.Add((Add-Cube $pk $bmp "fin1_h" @(5.0, 8.75, -4.0) @(11.0, 9.75, -3.0) $PAL_HOLY_GLOW "holyglow" -seed 42 -light 13))
    # Fin Ring 2 (medium)
    [void]$elems.Add((Add-Cube $pk $bmp "fin2_v" @(7.5, 6.75, -6.0) @(8.5, 11.75, -5.0) $PAL_HOLY_GLOW "holyglow" -seed 43 -light 13))
    [void]$elems.Add((Add-Cube $pk $bmp "fin2_h" @(5.5, 8.75, -6.0) @(10.5, 9.75, -5.0) $PAL_HOLY_GLOW "holyglow" -seed 44 -light 13))
    # Fin Ring 3 (compact)
    [void]$elems.Add((Add-Cube $pk $bmp "fin3_v" @(7.5, 7.25, -8.0) @(8.5, 11.25, -7.0) $PAL_HOLY_GLOW "holyglow" -seed 45 -light 13))
    [void]$elems.Add((Add-Cube $pk $bmp "fin3_h" @(6.0, 8.75, -8.0) @(10.0, 9.75, -7.0) $PAL_HOLY_GLOW "holyglow" -seed 46 -light 13))

    # 5. Angelic Glowing Dish Muzzle (z = -11.5..-9.0)
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_dish" @(6.25, 7.5, -11.0) @(9.75, 11.0, -9.5) $PAL_GOLD_ORN "goldorn" -seed 50 -light 15 -customFaces @{ north = $dishFront }))
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_halo" @(6.5, 7.75, -10.5) @(9.5, 10.75, -9.5) $PAL_HOLY_GLOW "holyglow_o" -seed 51 -light 14 -rot (Make-Rot "z" 45 @(8.0, 9.25, -10.0)) -inflate (-0.01) -skipFaces @("north","south")))

    Save-WeaponModel "holy_ray" $bmp $elems (Default-WeaponDisplay 0.64 0.58 0.66 @(-0.2, -0.7, 0.0))
}

# ==============================================================================
# 4. FEATHER DUSTER (Shrimp Pistol + Crow Feather)
# ==============================================================================
function Build-FeatherDuster {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_SHRIMP     = @("#8f3822", "#bf5234", "#e6734e", "#fa9a73", "#ffc7ab")
    $PAL_SHRIMP_LT  = @("#9e684e", "#c48a6c", "#e3ad8d", "#f5cca9", "#ffe6cf")
    $PAL_FEATHER    = @("#10121a", "#1a1e2e", "#283047", "#3d4866", "#5c6c91")
    $PAL_GRIP_DARK  = @("#1d2029", "#2e3340", "#424959", "#5a6375", "#768196")
    $PAL_DART_STEEL = @("#4e5869", "#728096", "#99a8bf", "#c4d2e6", "#edf4ff")

    # Custom painter: shrimp head side with cute black shrimp eye & peach belly (7x6)
    $shrimpHeadSide = New-CustomFace $pk $bmp 7 6 "shrimp_head_7x6" { param($b,$x,$y,$w,$h)
        $sh = @($PAL_SHRIMP | ForEach-Object { HexColor $_ })
        $lt = @($PAL_SHRIMP_LT | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -eq 5) { $c = $lt[3] }
                elseif ($j -eq 0) { $c = $sh[4] }
                else { $c = $sh[(ClampVal (3 - $j * 0.45) 1 3)] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
        # Crisp glossy black shrimp eye near front!
        $eye = HexColor "#10121a"; $glint = HexColor "#dbe8ff"
        Set-Px $b ($x + 1) ($y + 2) $eye; Set-Px $b ($x + 2) ($y + 2) $eye
        Set-Px $b ($x + 1) ($y + 3) $eye; Set-Px $b ($x + 2) ($y + 3) $eye
        Set-Px $b ($x + 1) ($y + 2) $glint
    }

    # Custom painter: glossy jet-black crow feather blade with subtle indigo barb sheen (9x2)
    $featherBlade = New-CustomFace $pk $bmp 9 2 "crow_feather_9x2" { param($b,$x,$y,$w,$h)
        $fe = @($PAL_FEATHER | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -eq 0) { $c = if (($i % 3) -eq 0) { $fe[3] } else { $fe[2] } }
                else { $c = if (($i % 2) -eq 0) { $fe[1] } else { $fe[0] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Segmented Coral-Orange Shrimp Pistol Body (z = -4.5..6.5)
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_head" @(6.5, 7.5, -4.5) @(9.5, 10.5, -1.0) $PAL_SHRIMP "shrimp" -seed 10 -customFaces @{ west = $shrimpHeadSide; east = $shrimpHeadSide }))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_seg1" @(6.25, 7.5, -1.0) @(9.75, 11.0, 2.0) $PAL_SHRIMP "shrimp" -seed 11))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_seg2" @(6.5, 7.5, 2.0) @(9.5, 10.5, 4.5) $PAL_SHRIMP "shrimp" -seed 12))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_tail_cap" @(6.75, 7.0, 4.5) @(9.25, 10.0, 6.5) $PAL_SHRIMP "shrimp" -seed 13 -rot (Make-Rot "x" 22.5 @(8.0, 8.5, 4.5)) -inflate (-0.008)))
    # Top breech slide cutout & front nose bump
    [void]$elems.Add((Add-Cube $pk $bmp "top_breech" @(7.25, 10.5, -0.5) @(8.75, 11.5, 2.0) $PAL_GRIP_DARK "gripdk" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_nose_horn" @(7.5, 10.5, -4.0) @(8.5, 11.5, -3.0) $PAL_SHRIMP "shrimp" -seed 15))
    # Pale peach ventral plates & tiny shrimp feelers underneath!
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_belly" @(6.75, 6.5, -4.0) @(9.25, 7.5, 2.0) $PAL_SHRIMP_LT "shrimplt" -seed 16))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_leg_l" @(7.0, 5.0, -3.25) @(7.5, 7.0, -2.75) $PAL_SHRIMP "shrimp" -seed 17 -rot (Make-Rot "x" 22.5 @(7.25, 6.75, -3.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "shrimp_leg_r" @(8.5, 5.0, -2.25) @(9.0, 7.0, -1.75) $PAL_SHRIMP "shrimp" -seed 18 -rot (Make-Rot "x" 22.5 @(8.75, 6.75, -2.0)) -inflate (-0.008)))

    # 2. Angled Dark Grip + Coral Buttplate + Trigger Guard (z = 0.0..5.5)
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.0, 3.0, 2.5) @(9.0, 7.5, 4.5) $PAL_GRIP_DARK "gripdk" -seed 20 -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 3.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_butt" @(6.75, 2.5, 3.0) @(9.25, 3.5, 5.5) $PAL_SHRIMP "shrimp" -seed 21 -rot (Make-Rot "x" -22.5 @(8.0, 3.25, 4.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_guard" @(7.5, 5.5, -0.5) @(8.5, 7.0, 2.5) $PAL_SHRIMP "shrimp" -seed 22))

    # 3. Glossy Jet-Black Crow Feathers Swept Back Along Slide & Grip!
    [void]$elems.Add((Add-Cube $pk $bmp "feather_top_l" @(6.0, 10.5, 0.5) @(6.5, 11.5, 5.0) $PAL_FEATHER "feather" -seed 30 -rot (Make-Rot "x" 22.5 @(6.25, 10.5, 1.0)) -inflate (-0.008) -customFaces @{ west = $featherBlade; east = $featherBlade }))
    [void]$elems.Add((Add-Cube $pk $bmp "feather_top_r" @(9.5, 10.5, 0.5) @(10.0, 11.5, 5.0) $PAL_FEATHER "feather" -seed 31 -rot (Make-Rot "x" 22.5 @(9.75, 10.5, 1.0)) -inflate (-0.008) -customFaces @{ west = $featherBlade; east = $featherBlade }))
    [void]$elems.Add((Add-Cube $pk $bmp "feather_mid_l" @(5.75, 8.0, -1.5) @(6.25, 9.0, 3.0) $PAL_FEATHER "feather" -seed 32 -rot (Make-Rot "y" -22.5 @(6.0, 8.5, -1.0)) -inflate (-0.008) -customFaces @{ west = $featherBlade; east = $featherBlade }))
    [void]$elems.Add((Add-Cube $pk $bmp "feather_mid_r" @(9.75, 8.0, -1.5) @(10.25, 9.0, 3.0) $PAL_FEATHER "feather" -seed 33 -rot (Make-Rot "y" 22.5 @(10.0, 8.5, -1.0)) -inflate (-0.008) -customFaces @{ west = $featherBlade; east = $featherBlade }))
    [void]$elems.Add((Add-Cube $pk $bmp "feather_grip_l" @(6.25, 4.25, 3.5) @(6.75, 5.25, 8.0) $PAL_FEATHER "feather" -seed 34 -rot (Make-Rot "x" -45 @(6.5, 5.0, 4.0)) -inflate (-0.008) -customFaces @{ west = $featherBlade; east = $featherBlade }))
    [void]$elems.Add((Add-Cube $pk $bmp "feather_grip_r" @(9.25, 4.25, 3.5) @(9.75, 5.25, 8.0) $PAL_FEATHER "feather" -seed 35 -rot (Make-Rot "x" -45 @(9.5, 5.0, 4.0)) -inflate (-0.008) -customFaces @{ west = $featherBlade; east = $featherBlade }))

    # 4. Slender Silent Dart Barrel & Loaded Feather-Fletched Cavitation Dart! (z = -12.5..-4.5)
    [void]$elems.Add((Add-Cube $pk $bmp "dart_collar" @(7.25, 8.25, -6.0) @(8.75, 9.75, -4.5) $PAL_GRIP_DARK "gripdk" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "dart_shaft" @(7.75, 8.75, -11.0) @(8.25, 9.25, -6.0) $PAL_SHRIMP_LT "shrimplt" -seed 41))
    [void]$elems.Add((Add-Cube $pk $bmp "dart_tip" @(7.75, 8.75, -12.5) @(8.25, 9.25, -11.0) $PAL_DART_STEEL "dartstl" -seed 42))
    # Crow-feather dart fletching fins
    [void]$elems.Add((Add-Cube $pk $bmp "dart_fletch_v" @(7.75, 8.0, -9.5) @(8.25, 10.0, -7.0) $PAL_FEATHER "feather" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "dart_fletch_h" @(7.0, 8.75, -9.5) @(9.0, 9.25, -7.0) $PAL_FEATHER "feather" -seed 44))

    Save-WeaponModel "feather_duster" $bmp $elems (Default-WeaponDisplay 0.70 0.64 0.72 @(-0.2, -0.3, 0.0))
}

# ==============================================================================
# 5. SOUL GALE (Leaf Blower + Soul Vacuum)
# ==============================================================================
function Build-SoulGale {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_BLOWER_YEL = @("#7d520e", "#b07817", "#dfa224", "#f7c845", "#ffeb8f")
    $PAL_BLOWER_STL = @("#282e38", "#3e4654", "#586375", "#768499", "#9aa9bf")
    $PAL_STEEL_LT   = @("#4d5666", "#6b768a", "#8e9bb0", "#b5c2d6", "#dde6f5")
    $PAL_SOUL_GLASS = @("#125a66", "#1e919e", "#3cc9cf", "#8af5f0", "#e3ffff")
    $PAL_HANDLE_WD  = @("#38281c", "#523b29", "#6e513a", "#8c6a4e", "#ad8868")
    $PAL_TRIGGER_RD = @("#6e1414", "#a32121", "#d63333", "#f25757", "#ff9494")

    # Custom painter: industrial yellow housing side with dark horizontal intake louver panel (14x10)
    $housingSide = New-CustomFace $pk $bmp 14 10 "soulgale_house_14x10" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_BLOWER_YEL -seed 11 -softBevel $true
        $st = @($PAL_BLOWER_STL | ForEach-Object { HexColor $_ })
        # Recessed dark steel vent louver block in middle
        for ($j = 2; $j -le 7; $j++) {
            for ($i = 3; $i -le 10; $i++) {
                $edge = ($i -eq 3 -or $i -eq 10 -or $j -eq 2 -or $j -eq 7)
                if ($edge) { $c = $st[2] }
                else { $c = if (($j % 2) -eq 1) { $st[0] } else { $st[1] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Custom painter: glowing spectral cyan soul canister side with 2 swirling ghostly faces! (8x9)
    $soulJarSide = New-CustomFace $pk $bmp 8 9 "soulgale_jar_8x9" { param($b,$x,$y,$w,$h)
        $gl = @($PAL_SOUL_GLASS | ForEach-Object { HexColor $_ })
        $eye = HexColor "#103a45"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($i -eq 0 -or $i -eq ($w - 1) -or $j -eq 0 -or $j -eq ($h - 1)) {
                    $c = if ($j -eq 0 -or $i -eq 0) { $gl[3] } else { $gl[1] }
                } else {
                    $c = if ($i -eq 1) { $gl[3] } else { $gl[2] }
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
        # Ghostly swirling soul face 1 (left-upper)
        for ($gy = 2; $gy -le 4; $gy++) {
            for ($gx = 1; $gx -le 3; $gx++) { Set-Px $b ($x + $gx) ($y + $gy) $gl[4] }
        }
        Set-Px $b ($x + 1) ($y + 3) $eye; Set-Px $b ($x + 3) ($y + 3) $eye
        Set-Px $b ($x + 2) ($y + 5) $gl[3]; Set-Px $b ($x + 2) ($y + 6) $gl[3]
        # Ghostly swirling soul face 2 (right-lower)
        for ($gy = 3; $gy -le 5; $gy++) {
            for ($gx = 4; $gx -le 6; $gx++) { Set-Px $b ($x + $gx) ($y + $gy) $gl[4] }
        }
        Set-Px $b ($x + 4) ($y + 4) $eye; Set-Px $b ($x + 6) ($y + 4) $eye
        Set-Px $b ($x + 5) ($y + 6) $gl[3]; Set-Px $b ($x + 5) ($y + 7) $gl[3]
    }

    # Custom painter: square hollow blast nozzle front mouth (10x9) with faint spectral cyan inner glow!
    $nozzleFront = New-CustomFace $pk $bmp 10 9 "soulgale_nozzle_10x9" { param($b,$x,$y,$w,$h)
        $st = @($PAL_STEEL_LT | ForEach-Object { HexColor $_ })
        $dk = HexColor "#151a21"; $cy = HexColor "#1e6e7a"; $cyHi = HexColor "#3cc9cf"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($i -eq 0 -or $i -eq ($w - 1) -or $j -eq 0 -or $j -eq ($h - 1)) {
                    $c = if ($j -eq 0 -or $i -eq 0) { $st[4] } else { $st[1] }
                } elseif ($i -eq 1 -or $i -eq ($w - 2) -or $j -eq 1 -or $j -eq ($h - 2)) {
                    $c = $st[0]
                } elseif ($i -ge 3 -and $i -le 6 -and $j -ge 3 -and $j -le 5) {
                    $c = if ($i -eq 4 -or $i -eq 5) { $cyHi } else { $cy }
                } else {
                    $c = $dk
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Heavy Yellow Industrial Leaf Blower Turbine Housing (z = -1.0..6.0)
    [void]$elems.Add((Add-Cube $pk $bmp "turbine_housing" @(5.0, 5.0, -1.0) @(11.0, 10.0, 6.0) $PAL_BLOWER_YEL "blowyel" -seed 10 -customFaces @{ west = $housingSide; east = $housingSide }))
    [void]$elems.Add((Add-Cube $pk $bmp "turbine_skid" @(5.25, 4.5, -0.5) @(10.75, 5.0, 5.5) $PAL_BLOWER_STL "blowstl" -seed 11))
    [void]$elems.Add((Add-Cube $pk $bmp "front_collar" @(5.5, 5.25, -3.5) @(10.5, 10.25, -1.0) $PAL_BLOWER_STL "blowstl" -seed 12 -panelSeam $true))
    [void]$elems.Add((Add-Cube $pk $bmp "front_collar_rib" @(5.25, 5.5, -2.5) @(10.75, 10.0, -1.5) $PAL_STEEL_LT "steellt" -seed 13))

    # 2. Rear Yellow D-Handle + Dark Grip + Crimson Trigger (z = 6.0..10.5)
    [void]$elems.Add((Add-Cube $pk $bmp "rear_handle_top" @(7.0, 9.0, 6.0) @(9.0, 10.5, 9.5) $PAL_BLOWER_YEL "blowyel" -seed 20 -rot (Make-Rot "x" 22.5 @(8.0, 9.5, 6.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_handle_grip" @(7.25, 6.0, 8.0) @(8.75, 9.5, 9.5) $PAL_BLOWER_STL "blowstl" -seed 21 -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 8.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_handle_bot" @(7.0, 5.5, 6.0) @(9.0, 7.0, 9.0) $PAL_BLOWER_YEL "blowyel" -seed 22))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger_red" @(7.5, 7.5, 7.0) @(8.5, 9.0, 8.0) $PAL_TRIGGER_RD "trigred" -seed 23))

    # 3. Top Front Carry Handle Arch (z = -3.0..0.5, y = 10.0..13.0)
    [void]$elems.Add((Add-Cube $pk $bmp "carry_post_l" @(6.0, 10.0, -2.75) @(7.0, 12.5, -1.75) $PAL_BLOWER_STL "blowstl" -seed 24))
    [void]$elems.Add((Add-Cube $pk $bmp "carry_post_r" @(9.0, 10.0, -2.75) @(10.0, 12.5, -1.75) $PAL_BLOWER_STL "blowstl" -seed 25))
    [void]$elems.Add((Add-Cube $pk $bmp "carry_bar" @(5.75, 12.0, -3.0) @(10.25, 13.0, -1.5) $PAL_HANDLE_WD "handwd" -seed 26 -woodGrain $true))

    # 4. Square Tapered Industrial Steel & Yellow-Banded Blast Nozzle (z = -11.5..-3.5)
    [void]$elems.Add((Add-Cube $pk $bmp "nozzle_duct" @(6.25, 5.75, -7.5) @(9.75, 9.25, -3.5) $PAL_BLOWER_STL "blowstl" -seed 30))
    [void]$elems.Add((Add-Cube $pk $bmp "nozzle_yellow_band" @(6.0, 5.5, -8.5) @(10.0, 9.5, -7.5) $PAL_BLOWER_YEL "blowyel" -seed 31))
    [void]$elems.Add((Add-Cube $pk $bmp "nozzle_mouth" @(5.5, 5.25, -11.5) @(10.5, 9.75, -8.5) $PAL_STEEL_LT "steellt" -seed 32 -customFaces @{ north = $nozzleFront }))

    # 5. Glowing Spectral Cyan Soul Vacuum Canister Mounted on Top! (z = 0.0..5.0, y = 10.0..16.5)
    [void]$elems.Add((Add-Cube $pk $bmp "canister_base" @(5.75, 10.0, 0.25) @(10.25, 11.0, 4.75) $PAL_BLOWER_STL "blowstl" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "canister_glass" @(6.0, 11.0, 0.5) @(10.0, 15.5, 4.5) $PAL_SOUL_GLASS "soulglass" -seed 41 -light 14 -customFaces @{ north = $soulJarSide; south = $soulJarSide; east = $soulJarSide; west = $soulJarSide }))
    [void]$elems.Add((Add-Cube $pk $bmp "canister_cap" @(6.25, 15.5, 0.75) @(9.75, 16.5, 4.25) $PAL_STEEL_LT "steellt" -seed 42 -light 6))
    # Corner metal struts hugging the glass soul canister
    [void]$elems.Add((Add-Cube $pk $bmp "jar_strut_fl" @(5.75, 11.0, 0.25) @(6.25, 15.5, 0.75) $PAL_BLOWER_STL "blowstl" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "jar_strut_fr" @(9.75, 11.0, 0.25) @(10.25, 15.5, 0.75) $PAL_BLOWER_STL "blowstl" -seed 44))
    [void]$elems.Add((Add-Cube $pk $bmp "jar_strut_bl" @(5.75, 11.0, 4.25) @(6.25, 15.5, 4.75) $PAL_BLOWER_STL "blowstl" -seed 45))
    [void]$elems.Add((Add-Cube $pk $bmp "jar_strut_br" @(9.75, 11.0, 4.25) @(10.25, 15.5, 4.75) $PAL_BLOWER_STL "blowstl" -seed 46))

    Save-WeaponModel "soul_gale" $bmp $elems (Default-WeaponDisplay 0.62 0.56 0.64 @(-0.2, -0.8, 0.0))
}

# ==============================================================================
# Run All 5 Builders!
# ==============================================================================
Write-Host "Building all 5 Ranged Item Fusion 3D models..." -ForegroundColor Cyan
Build-ChumCannon
Build-HarpoonHookshot
Build-HolyRay
Build-FeatherDuster
Build-SoulGale
Write-Host "ALL 5 RANGED FUSION 3D MODELS BUILT & AUDITED SUCCESSFULLY!" -ForegroundColor Green
