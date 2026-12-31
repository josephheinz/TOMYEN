# ==============================================================================
# Build Script: Weird Ranged & Tech Weapons (Part A) — Hero-Tier 3D Remodel
#   1. cryo_foam_cannon     (Froststeel / Pressurized Cryo-Foam Cannon)
#   2. anchor_cannon        (Nautical Oak-Carriage & Iron Anchor Cannon)
#   3. smart_lock_swarm_pod (Olive-Drab Micro-Missile Smart-Lock Swarm Pod)
#   4. tesla_arc_welder     (Copper-Coil & Twin-Jaw Tesla Arc Welder)
#   5. bass_cannon          (Flared Octagonal Brass Horn Bass Cannon)
#
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, valid numeric
# angles {-45, -22.5, 0, 22.5, 45}, calm painterly Mojang Jappa shading.
# ==============================================================================
$ErrorActionPreference = "Stop"

$scriptDir = Split-Path -Parent $MyInvocation.MyCommand.Path
$rootDir   = Split-Path -Parent (Split-Path -Parent $scriptDir)
. (Join-Path $rootDir "tools\jappa_3d_helpers.ps1")

$texDir = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $texDir, $modDir | Out-Null

# ==============================================================================
# Shared Packer & Sculpted Geometry Helpers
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
            if ($slack -lt $bestSlack -and $slack -le 4) { $best = $sh; $bestSlack = $slack }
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
    return [ordered]@{ axis = $axis; angle = $angle; origin = @([double]$origin[0], [double]$origin[1], [double]$origin[2]) }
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
        [int]$seed = 1, [bool]$softBevel = $true, [bool]$woodGrain = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$diagSheen = $true,
        [bool]$panelSeam = $false, [bool]$verdigris = $false,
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
            Paint-JappaPlate $bmp $r.x $r.y $pw $ph $pal -seed ($seed + $pw * 3 + $ph * 7) `
                -rivets $false -panelSeam ($panelSeam -and $pw -ge 8) -verdigris $verdigris `
                -diagSheen $diagSheen -softBevel $softBevel -woodGrain $woodGrain `
                -aoBottom ($aoBottom -and ($dir -in @("north","south","east","west"))) `
                -aoTop ($aoTop -and ($dir -in @("north","south","east","west")))
        }
        $faces[$dir] = FaceObj (Make-UV $r.x $r.y $pw $ph)
    }
    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

# Solid regular octagonal prism along Z (4 matched slabs, zero star spikes, zero z-fighting!)
function Add-OctPrismZ {
    param(
        $elems, $pk, $bmp, [string]$name,
        [double]$cx, [double]$cy, [double]$z0, [double]$z1,
        [double]$diam, [double]$flat,
        [string[]]$pal, [string]$matKey = "oct",
        [int]$light = 0, [int]$seed = 1, [bool]$verdigris = $false,
        [bool]$softBevel = $true, [bool]$skipCaps = $false,
        $capNorth = $null, $capSouth = $null
    )
    $r = $diam / 2.0; $h = $flat / 2.0; $cz = ($z0 + $z1) / 2.0
    $sk = if ($skipCaps) { @("north","south") } else { $null }
    $cf0 = @{}
    if ($capNorth) { $cf0["north"] = $capNorth }
    if ($capSouth) { $cf0["south"] = $capSouth }
    $cfArg = if ($cf0.Count -gt 0) { $cf0 } else { $null }

    $xL = $cx - $r; $xR = $cx + $r; $yB = $cy - $h; $yT = $cy + $h
    $xHL = $cx - $h; $xHR = $cx + $h; $yRB = $cy - $r; $yRT = $cy + $r
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_h"  @($xL,  $yB,  $z0) @($xR,  $yT,  $z1) $pal $matKey -seed $seed -light $light -verdigris $verdigris -softBevel $softBevel -skipFaces $sk -customFaces $cfArg))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_v"  @($xHL, $yRB, $z0) @($xHR, $yRT, $z1) $pal $matKey -seed ($seed + 1) -light $light -verdigris $verdigris -softBevel $softBevel -inflate (-0.006) -skipFaces $sk))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_d1" @($xL,  $yB,  $z0) @($xR,  $yT,  $z1) $pal $matKey -seed ($seed + 2) -light $light -verdigris $verdigris -softBevel $softBevel -rot (Make-Rot "z" 45  @($cx, $cy, $cz)) -inflate (-0.012) -skipFaces $sk))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_d2" @($xL,  $yB,  $z0) @($xR,  $yT,  $z1) $pal $matKey -seed ($seed + 3) -light $light -verdigris $verdigris -softBevel $softBevel -rot (Make-Rot "z" -45 @($cx, $cy, $cz)) -inflate (-0.018) -skipFaces $sk))
}

# Solid regular octagonal drum along X (for side winches, wheels, gauges!)
function Add-OctPrismX {
    param(
        $elems, $pk, $bmp, [string]$name,
        [double]$x0, [double]$x1, [double]$cy, [double]$cz,
        [double]$diam, [double]$flat,
        [string[]]$pal, [string]$matKey = "octx",
        [int]$light = 0, [int]$seed = 1, [bool]$softBevel = $true
    )
    $r = $diam / 2.0; $h = $flat / 2.0; $cx = ($x0 + $x1) / 2.0
    $yB = $cy - $h; $yT = $cy + $h; $zF = $cz - $r; $zB = $cz + $r
    $yRB = $cy - $r; $yRT = $cy + $r; $zHF = $cz - $h; $zHB = $cz + $h
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_h"  @($x0, $yB,  $zF)  @($x1, $yT,  $zB)  $pal $matKey -seed $seed -light $light -softBevel $softBevel))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_v"  @($x0, $yRB, $zHF) @($x1, $yRT, $zHB) $pal $matKey -seed ($seed + 1) -light $light -softBevel $softBevel -inflate (-0.006)))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_d1" @($x0, $yB,  $zF)  @($x1, $yT,  $zB)  $pal $matKey -seed ($seed + 2) -light $light -softBevel $softBevel -rot (Make-Rot "x" 45  @($cx, $cy, $cz)) -inflate (-0.012)))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_d2" @($x0, $yB,  $zF)  @($x1, $yT,  $zB)  $pal $matKey -seed ($seed + 3) -light $light -softBevel $softBevel -rot (Make-Rot "x" -45 @($cx, $cy, $cz)) -inflate (-0.018)))
}

# True 8-stave HOLLOW octagonal ring / horn bell tier / induction coil along Z!
function Add-OctRingZ {
    param(
        $elems, $pk, $bmp, [string]$name,
        [double]$cx, [double]$cy, [double]$z0, [double]$z1,
        [double]$outerDiam, [double]$staveW, [double]$wallT,
        [string[]]$pal, [string]$matKey = "oring",
        [string[]]$innerPal = $null, [string]$innerKey = "",
        [int]$light = 0, [int]$seed = 1, [bool]$softBevel = $true
    )
    $r = $outerDiam / 2.0; $hw = $staveW / 2.0; $cz = ($z0 + $z1) / 2.0
    $dz = Snap05 ($z1 - $z0)
    $inFaceH = $null; $inFaceV = $null
    if ($innerPal) {
        $ikey = if ($innerKey) { $innerKey } else { "${matKey}_in" }
        $pwH = [int][Math]::Round($staveW * 2); $phH = [int][Math]::Round($dz * 2)
        $rH = Pack-Rect $pk $pwH $phH "${ikey}_h_${pwH}x${phH}"
        if ($rH.isNew) { Paint-JappaPlate $bmp $rH.x $rH.y $pwH $phH $innerPal -seed ($seed + 41) -softBevel $false -diagSheen $true }
        $inFaceH = FaceObj (Make-UV $rH.x $rH.y $pwH $phH)

        $pwV = [int][Math]::Round($dz * 2); $phV = [int][Math]::Round($staveW * 2)
        $rV = Pack-Rect $pk $pwV $phV "${ikey}_v_${pwV}x${phV}"
        if ($rV.isNew) { Paint-JappaPlate $bmp $rV.x $rV.y $pwV $phV $innerPal -seed ($seed + 42) -softBevel $false -diagSheen $true }
        $inFaceV = FaceObj (Make-UV $rV.x $rV.y $pwV $phV)
    }

    $cfT = if ($inFaceH) { @{ down = $inFaceH } } else { $null }
    $cfB = if ($inFaceH) { @{ up   = $inFaceH } } else { $null }
    $cfL = if ($inFaceV) { @{ east = $inFaceV } } else { $null }
    $cfR = if ($inFaceV) { @{ west = $inFaceV } } else { $null }

    $x0 = $cx - $hw; $x1 = $cx + $hw
    $yTop0 = $cy + $r - $wallT; $yTop1 = $cy + $r
    $yBot0 = $cy - $r;          $yBot1 = $cy - $r + $wallT
    $xL0 = $cx - $r;            $xL1 = $cx - $r + $wallT
    $xR0 = $cx + $r - $wallT;   $xR1 = $cx + $r
    $y0 = $cy - $hw; $y1 = $cy + $hw

    # 4 orthogonal staves (top, bottom, left, right)
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_t" @($x0,  $yTop0, $z0) @($x1,  $yTop1, $z1) $pal $matKey -seed $seed -light $light -softBevel $softBevel -customFaces $cfT))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_b" @($x0,  $yBot0, $z0) @($x1,  $yBot1, $z1) $pal $matKey -seed ($seed+1) -light $light -softBevel $softBevel -customFaces $cfB))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_l" @($xL0, $y0,    $z0) @($xL1, $y1,    $z1) $pal $matKey -seed ($seed+2) -light $light -softBevel $softBevel -customFaces $cfL))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_r" @($xR0, $y0,    $z0) @($xR1, $y1,    $z1) $pal $matKey -seed ($seed+3) -light $light -softBevel $softBevel -customFaces $cfR))

    # 4 diagonal staves (top-left, bottom-right, top-right, bottom-left) with tiny negative inflate to prevent z-fighting
    $rotP = Make-Rot "z" 45  @($cx, $cy, $cz)
    $rotN = Make-Rot "z" -45 @($cx, $cy, $cz)
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_tl" @($x0, $yTop0, $z0) @($x1, $yTop1, $z1) $pal $matKey -seed ($seed+4) -light $light -softBevel $softBevel -rot $rotP -inflate (-0.008) -customFaces $cfT))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_br" @($x0, $yBot0, $z0) @($x1, $yBot1, $z1) $pal $matKey -seed ($seed+5) -light $light -softBevel $softBevel -rot $rotP -inflate (-0.008) -customFaces $cfB))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_tr" @($x0, $yTop0, $z0) @($x1, $yTop1, $z1) $pal $matKey -seed ($seed+6) -light $light -softBevel $softBevel -rot $rotN -inflate (-0.008) -customFaces $cfT))
    [void]$elems.Add((Add-Cube $pk $bmp "${name}_bl" @($x0, $yBot0, $z0) @($x1, $yBot1, $z1) $pal $matKey -seed ($seed+7) -light $light -softBevel $softBevel -rot $rotN -inflate (-0.008) -customFaces $cfB))
}

function Default-WeaponDisplay([double]$guiScale = 0.70, [double]$fpScale = 0.64, [double]$tpScale = 0.72) {
    return [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0.0, 0.5, 0.5); scale = @($tpScale, $tpScale, $tpScale) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0); translation = @(0.0, 0.5, 0.5); scale = @($tpScale, $tpScale, $tpScale) }
        firstperson_righthand = [ordered]@{ rotation = @(0, -8, 0); translation = @(-1.0, 3.0, 0.8); scale = @($fpScale, $fpScale, $fpScale) }
        firstperson_lefthand  = [ordered]@{ rotation = @(0, -8, 0); translation = @(-1.0, 3.0, 0.8); scale = @($fpScale, $fpScale, $fpScale) }
        gui                   = [ordered]@{ rotation = @(24, -132, 0); translation = @(-0.25, -0.75, 0.0); scale = @($guiScale, $guiScale, $guiScale) }
        ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0.0, 2.0, 0.0); scale = @(0.48, 0.48, 0.48) }
        fixed                 = [ordered]@{ rotation = @(0, -90, 0); translation = @(0.0, -0.5, 0.0); scale = @(0.82, 0.82, 0.82) }
    }
}

# Only writes models/item/<id>.json and textures/item/<id>.png (never touches items/*.json!)
function Save-WeaponModel([string]$id, $bmp, $elems, $display) {
    $bmp.Save((Join-Path $texDir "$id.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    $m = [ordered]@{
        credit       = "tomyen $id - Hero Mojang Jappa 128x128 3D model (build_tech_weapons_a.ps1)"
        texture_size = @(128, 128)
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
# 1. CRYO-FOAM CANNON (Froststeel / Pressurized Cryo-Foam Cannon)
#    Matches sprite: bright frost-white/silver chassis, twin glowing cyan cryo
#    tanks on top, glowing cyan side core window, octagonal frosted flared bell,
#    round under-barrel frost canister, open-frame skeleton buttstock!
# ==============================================================================
function Build-CryoFoamCannon {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_FROST_WHITE = @("#587085", "#7d99b0", "#a6c2d9", "#cde2f2", "#eef7ff")
    $PAL_FROST_STEEL = @("#334454", "#4d647a", "#6b88a3", "#90adc7", "#bad4eb")
    $PAL_FROST_DARK  = @("#1f2b38", "#2f4052", "#435970", "#5d7791", "#7e9bb8")
    $PAL_ICE_FOAM    = @("#55a1ba", "#7cc7de", "#a8e3f5", "#d4f5ff", "#f5fdff")
    $PAL_CRYO_FLUID  = @("#146b87", "#219fc2", "#42d9f5", "#94f4ff", "#e8ffff")
    $PAL_VALVE_COPP  = @("#5e2c1a", "#8c4427", "#bd6438", "#de8a54", "#f5b682")

    # Painterly receiver side with clean frost-white paneling + crisp pressure dial near front-top
    $recvSideW = New-CustomFace $pk $bmp 14 5 "cryo_recv_w_14x5" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_FROST_WHITE -seed 17 -panelSeam $false
        $dk = HexColor "#243240"; $wh = HexColor "#edf7fc"; $rd = HexColor "#d94136"
        # Compact circular pressure gauge near front (low Z = left on west face: x+1..3, y+1..3)
        for ($gy = 1; $gy -le 3; $gy++) {
            for ($gx = 1; $gx -le 3; $gx++) {
                $edge = ($gx -eq 1 -or $gx -eq 3 -or $gy -eq 1 -or $gy -eq 3)
                Set-Px $b ($x + $gx) ($y + $gy) $(if ($edge) { $dk } else { $wh })
            }
        }
        Set-Px $b ($x + 2) ($y + 1) $wh; Set-Px $b ($x + 3) ($y + 2) $rd
    }
    $recvSideE = New-CustomFace $pk $bmp 14 5 "cryo_recv_e_14x5" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_FROST_WHITE -seed 18 -panelSeam $false
        $dk = HexColor "#243240"; $wh = HexColor "#edf7fc"; $rd = HexColor "#d94136"
        # Compact circular pressure gauge near front (low Z = right on east face: x+10..12, y+1..3)
        for ($gy = 1; $gy -le 3; $gy++) {
            for ($gx = 10; $gx -le 12; $gx++) {
                $edge = ($gx -eq 10 -or $gx -eq 12 -or $gy -eq 1 -or $gy -eq 3)
                Set-Px $b ($x + $gx) ($y + $gy) $(if ($edge) { $dk } else { $wh })
            }
        }
        Set-Px $b ($x + 11) ($y + 1) $wh; Set-Px $b ($x + 10) ($y + 2) $rd
    }

    # Glowing framed cyan cryo-chamber window (5x3) matching the bright cyan core in cryo_foam_cannon_gui.png!
    $sideWin = New-CustomFace $pk $bmp 5 3 "cryo_win_5x3" { param($b,$x,$y,$w,$h)
        $fl = @($PAL_CRYO_FLUID | ForEach-Object { HexColor $_ })
        $dk = HexColor "#243240"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $c = if ($j -eq 0 -and ($i -eq 1 -or $i -eq 2)) { $fl[4] }
                     elseif ($j -eq 2) { $fl[1] }
                     elseif ($i -eq 0 -or $i -eq 4) { $fl[2] }
                     else { $fl[3] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
        Set-Px $b $x $y $dk; Set-Px $b ($x + 4) ($y + 2) $dk
    }

    # Deep recessed cryo bore backing inside hollow octagonal nozzle
    $nozzleCore = New-CustomFace $pk $bmp 5 5 "cryo_bore_5x5" { param($b,$x,$y,$w,$h)
        $fl = @($PAL_CRYO_FLUID | ForEach-Object { HexColor $_ })
        $deep = HexColor "#0c2130"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - 2.0)*($i - 2.0) + ($j - 2.0)*($j - 2.0))
                $c = if ($d -lt 1.1) { $deep } elseif ($d -lt 1.9) { $fl[1] } else { $fl[3] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Sculpted chamfered frost-white receiver chassis
    [void]$elems.Add((Add-Cube $pk $bmp "recv_core" @(6.5, 8.75, -1.5) @(9.5, 11.25, 5.5) $PAL_FROST_WHITE "fwhite" -seed 11 -customFaces @{ west = $recvSideW; east = $recvSideE }))
    [void]$elems.Add((Add-Cube $pk $bmp "recv_top_bevel" @(7.0, 11.25, -1.5) @(9.0, 11.75, 5.0) $PAL_FROST_STEEL "fsteel" -seed 12))
    [void]$elems.Add((Add-Cube $pk $bmp "recv_bot_bevel" @(7.0, 8.25, -1.5) @(9.0, 8.75, 5.0) $PAL_FROST_DARK "fdark" -seed 13))
    # Framed glowing cyan side core window cleanly centered between front gauge and rear copper valve!
    [void]$elems.Add((Add-Cube $pk $bmp "side_frame_l" @(6.25, 9.0,  0.0) @(6.75, 11.0, 3.0) $PAL_FROST_DARK "fdark_wf" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "side_frame_r" @(9.25, 9.0,  0.0) @(9.75, 11.0, 3.0) $PAL_FROST_DARK "fdark_wf" -seed 15))
    [void]$elems.Add((Add-Cube $pk $bmp "side_glow_l"  @(6.0,  9.25, 0.25) @(6.5, 10.75, 2.75) $PAL_CRYO_FLUID "cglow" -seed 16 -light 13 -onlyFaces @("west") -customFaces @{ west = $sideWin }))
    [void]$elems.Add((Add-Cube $pk $bmp "side_glow_r"  @(9.5,  9.25, 0.25) @(10.0, 10.75, 2.75) $PAL_CRYO_FLUID "cglow" -seed 17 -light 13 -onlyFaces @("east") -customFaces @{ east = $sideWin }))

    # 2. Octagonal heavy barrel + ribbed froststeel cooling collars
    Add-OctPrismZ $elems $pk $bmp "barrel" 8.0 10.0 -5.0 -1.5 2.5 1.0 $PAL_FROST_STEEL "fsteel_b" -seed 20
    Add-OctPrismZ $elems $pk $bmp "collar_rear" 8.0 10.0 -2.5 -1.5 3.5 1.5 $PAL_FROST_WHITE "fwhite_c" -seed 21
    Add-OctPrismZ $elems $pk $bmp "collar_mid"  8.0 10.0 -4.5 -3.5 3.0 1.5 $PAL_FROST_DARK  "fdark_c"  -seed 22

    # 3. TRUE HOLLOW OCTAGONAL FLARED FROST NOZZLE BELL (airtight overlapping 2-tier cone!)
    Add-OctRingZ $elems $pk $bmp "nozzle_t1" 8.0 10.0 -6.5 -5.0 3.5 1.5 0.5 $PAL_ICE_FOAM "ice_r1" -innerPal $PAL_CRYO_FLUID -innerKey "c_in1" -light 6 -seed 24
    Add-OctRingZ $elems $pk $bmp "nozzle_t2" 8.0 10.0 -7.5 -6.0 4.5 2.0 0.5 $PAL_ICE_FOAM "ice_r2" -innerPal $PAL_CRYO_FLUID -innerKey "c_in2" -light 9 -seed 25
    # Deep recessed glowing cryo bore throat behind the hollow nozzle lip
    [void]$elems.Add((Add-Cube $pk $bmp "nozzle_throat" @(6.75, 8.75, -5.25) @(9.25, 11.25, -4.75) $PAL_CRYO_FLUID "cbore" -seed 26 -light 10 -onlyFaces @("north") -customFaces @{ north = $nozzleCore }))

    # 4. Twin sculpted octagonal pressurized top cryo-foam tanks + steel bands & sleek stepped feed pipes!
    foreach ($side in @(-1, 1)) {
        $tx = 8.0 + $side * 1.5
        $tag = if ($side -lt 0) { "l" } else { "r" }
        Add-OctPrismZ $elems $pk $bmp "tank_$tag" $tx 12.75 -0.5 4.5 2.0 1.0 $PAL_CRYO_FLUID "ctank_fl" -light 12 -seed (30 + $side) -softBevel $false
        # Steel endcaps & central compression clamp band
        Add-OctPrismZ $elems $pk $bmp "tcap_f_$tag" $tx 12.75 -1.0 -0.5 2.0 1.0 $PAL_FROST_WHITE "fwhite_tc" -seed 33
        Add-OctPrismZ $elems $pk $bmp "tcap_b_$tag" $tx 12.75  4.5  5.0 2.0 1.0 $PAL_FROST_WHITE "fwhite_tc" -seed 34
        Add-OctPrismZ $elems $pk $bmp "tband_$tag"  $tx 12.75  1.5  2.5 2.5 1.0 $PAL_FROST_STEEL "fsteel_tb" -seed 35
        # Sleek slender manifold feed pipe diving cleanly from tank front cap down into rear barrel collar!
        $px0 = $tx - 0.25; $px1 = $tx + 0.25
        [void]$elems.Add((Add-Cube $pk $bmp "pipe_h_$tag" @($px0, 12.25, -2.0) @($px1, 12.75, -1.0) $PAL_FROST_DARK "fdark_p" -seed 36))
        [void]$elems.Add((Add-Cube $pk $bmp "pipe_v_$tag" @($px0, 10.75, -2.25) @($px1, 12.75, -1.75) $PAL_FROST_DARK "fdark_p" -seed 37 -inflate (-0.006)))
    }
    # Central saddle bridge uniting both tanks to the receiver spine
    [void]$elems.Add((Add-Cube $pk $bmp "tank_saddle_f" @(6.5, 11.5, -0.5) @(9.5, 12.5, 0.5) $PAL_FROST_STEEL "fsteel" -seed 38))
    [void]$elems.Add((Add-Cube $pk $bmp "tank_saddle_b" @(6.5, 11.5, 3.5) @(9.5, 12.5, 4.5) $PAL_FROST_STEEL "fsteel" -seed 39))

    # 5. Sculpted burnished copper mini-valve wheel positioned cleanly behind the cryo window (z = 4.25)!
    foreach ($side in @(-1, 1)) {
        $tag = if ($side -lt 0) { "l" } else { "r" }
        $vx0 = if ($side -lt 0) { 6.0 } else { 9.5 }
        $vx1 = $vx0 + 0.5
        $vcx = ($vx0 + $vx1) / 2.0
        [void]$elems.Add((Add-Cube $pk $bmp "v_spoke1_$tag" @($vx0, 9.75, 3.5)  @($vx1, 10.25, 5.0)  $PAL_VALVE_COPP "vcopp" -seed 40))
        [void]$elems.Add((Add-Cube $pk $bmp "v_spoke2_$tag" @($vx0, 9.25, 4.0)  @($vx1, 10.75, 4.5)  $PAL_VALVE_COPP "vcopp" -seed 41 -inflate (-0.006)))
        [void]$elems.Add((Add-Cube $pk $bmp "v_rim1_$tag"   @($vx0, 9.5,  3.75) @($vx1, 10.5,  4.75) $PAL_VALVE_COPP "vcopp_r" -seed 42 -rot (Make-Rot "x" 45 @($vcx, 10.0, 4.25)) -inflate (-0.012)))
    }

    # 6. Under-barrel rounded octagonal cryo drum canister (matches 16x sprite's round under-canister!) + compact forward brace
    Add-OctPrismZ $elems $pk $bmp "under_drum" 8.0 7.25 -2.5 1.5 2.5 1.0 $PAL_ICE_FOAM "ice_drum" -light 7 -seed 45
    Add-OctPrismZ $elems $pk $bmp "under_cap_f" 8.0 7.25 -3.0 -2.5 2.5 1.0 $PAL_FROST_STEEL "fsteel_ud" -seed 46
    [void]$elems.Add((Add-Cube $pk $bmp "under_mount" @(7.25, 8.0, -2.5) @(8.75, 9.0, 1.0) $PAL_FROST_DARK "fdark" -seed 47))
    # Compact angled foregrip under barrel collar
    [void]$elems.Add((Add-Cube $pk $bmp "foregrip" @(7.5, 5.5, -4.0) @(8.5, 8.5, -3.0) $PAL_FROST_DARK "fdark" -seed 48 -rot (Make-Rot "x" 22.5 @(8.0, 8.5, -3.5)) -inflate (-0.008)))

    # 7. Ergonomic trigger guard, copper trigger, angled pistol grip & TRUE OPEN-FRAME SKELETON BUTTSTOCK (matches sprite!)
    [void]$elems.Add((Add-Cube $pk $bmp "guard_bot" @(7.5, 6.5, 1.5) @(8.5, 7.0, 4.0) $PAL_FROST_DARK "fdark" -seed 50))
    [void]$elems.Add((Add-Cube $pk $bmp "guard_f"   @(7.5, 6.5, 1.5) @(8.5, 8.5, 2.0) $PAL_FROST_DARK "fdark" -seed 51))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger"   @(7.75, 7.25, 2.75) @(8.25, 8.25, 3.25) $PAL_VALVE_COPP "vcopp" -seed 52 -rot (Make-Rot "x" -22.5 @(8.0, 8.25, 3.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.25, 4.75, 3.75) @(8.75, 8.25, 5.25) $PAL_FROST_DARK "fdark" -seed 53 -rot (Make-Rot "x" -22.5 @(8.0, 8.25, 4.5)) -inflate (-0.008)))
    # Open-frame skeleton buttstock: upper cheek bar, clean lower strut joining receiver-bottom to stock pad!
    [void]$elems.Add((Add-Cube $pk $bmp "stock_top"   @(7.25, 10.25, 5.5) @(8.75, 11.25, 8.5) $PAL_FROST_WHITE "fwhite" -seed 54))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_brace" @(7.5,  7.5,   5.0) @(8.5,  8.5,   8.5) $PAL_FROST_STEEL "fsteel" -seed 55))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_pad"   @(7.0,  7.0,   8.5) @(9.0,  11.5,  9.5) $PAL_ICE_FOAM "icefoam" -seed 56))

    Save-WeaponModel "cryo_foam_cannon" $bmp $elems (Default-WeaponDisplay 0.68 0.62 0.70)
}

# ==============================================================================
# 2. ANCHOR CANNON (Nautical Oak-Carriage & Forged-Iron Anchor Cannon)
#    Matches sprite: heavy dark-iron octagonal naval cannon with bronze bands,
#    rear cascabel knob, carved ship-oak wheeled carriage with iron axle hub,
#    compact brass side winch, and a massive bright-iron swept ship's anchor!
# ==============================================================================
function Build-AnchorCannon {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_NAVAL_IRON  = @("#20242c", "#323845", "#485163", "#636f85", "#8593ab")
    $PAL_BRONZE_TRIM = @("#47311b", "#6e4d29", "#996c38", "#c28e4c", "#e3b56f")
    $PAL_RUST_BRONZE = @("#4a2c1c", "#73442a", "#9c5f3b", "#c27f54", "#e3a476")
    $PAL_SHIP_OAK    = @("#402713", "#633d1d", "#875529", "#ab703a", "#cc8f54")
    $PAL_ANCHOR_STL  = @("#434c5c", "#647085", "#8a99b0", "#b3c2d6", "#dce8f5")

    # Custom painter: recessed dark cannon bore inside hollow bronze muzzle
    $cannonBore = New-CustomFace $pk $bmp 5 5 "anchor_bore_5x5" { param($b,$x,$y,$w,$h)
        $ir = @($PAL_NAVAL_IRON | ForEach-Object { HexColor $_ })
        $deep = HexColor "#0e1014"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - 2.0)*($i - 2.0) + ($j - 2.0)*($j - 2.0))
                Set-Px $b ($x + $i) ($y + $j) $(if ($d -lt 1.6) { $deep } else { $ir[1] })
            }
        }
    }

    # Custom painter: oak carriage side cheek with iron wheel hub bolt (matches 16x sprite!)
    $oakSide = New-CustomFace $pk $bmp 12 6 "oak_cheek_12x6" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_SHIP_OAK -seed 31 -woodGrain $true -aoTop $true
        $ir0 = HexColor "#20242c"; $ir2 = HexColor "#485163"; $ir4 = HexColor "#8593ab"
        # Crisp iron axle hub bolt at center-bottom (x+5..6, y+3..4) matching anchor_cannon_gui.png!
        for ($gy = 2; $gy -le 4; $gy++) {
            for ($gx = 4; $gx -le 6; $gx++) {
                $edge = ($gx -eq 4 -or $gx -eq 6 -or $gy -eq 2 -or $gy -eq 4)
                Set-Px $b ($x + $gx) ($y + $gy) $(if ($edge) { $ir0 } else { $ir4 })
            }
        }
        Set-Px $b ($x + 5) ($y + 2) $ir2; Set-Px $b ($x + 4) ($y + 3) $ir2
    }

    # 1. Sculpted heavy octagonal cast-iron naval cannon barrel (tapered from breech to muzzle!)
    Add-OctPrismZ $elems $pk $bmp "barrel_breech" 8.0 10.0  1.5  5.5 3.5 1.5 $PAL_NAVAL_IRON "niron_br" -seed 11 -verdigris $true
    Add-OctPrismZ $elems $pk $bmp "barrel_front"  8.0 10.0 -2.5  1.5 3.0 1.5 $PAL_NAVAL_IRON "niron_fr" -seed 12 -verdigris $true
    # Heavy bronze/iron reinforcing rings along barrel + rear cascabel knob (matches sprite!)
    Add-OctPrismZ $elems $pk $bmp "band_mid"   8.0 10.0  0.5  1.5 3.5 1.5 $PAL_BRONZE_TRIM "btrim" -seed 13
    Add-OctPrismZ $elems $pk $bmp "band_rear"  8.0 10.0  4.5  5.5 4.0 1.5 $PAL_BRONZE_TRIM "btrim_r" -seed 14
    Add-OctPrismZ $elems $pk $bmp "breech_cap" 8.0 10.0  5.5  6.5 2.5 1.0 $PAL_NAVAL_IRON  "niron_c" -seed 15
    Add-OctPrismZ $elems $pk $bmp "cascabel"   8.0 10.0  6.5  7.5 1.5 1.0 $PAL_BRONZE_TRIM "btrim_k" -seed 16
    # TRUE HOLLOW OCTAGONAL FLARED BRONZE MUZZLE RING + dark recessed bore (ZERO coplanar z-fighting!)
    Add-OctRingZ  $elems $pk $bmp "muzzle_lip" 8.0 10.0 -4.0 -2.5 4.0 1.5 0.5 $PAL_BRONZE_TRIM "btrim_m" -innerPal $PAL_NAVAL_IRON -innerKey "n_in" -seed 17
    [void]$elems.Add((Add-Cube $pk $bmp "bore_back" @(6.75, 8.75, -3.25) @(9.25, 11.25, -2.75) $PAL_NAVAL_IRON "abore" -seed 18 -onlyFaces @("north") -customFaces @{ north = $cannonBore }))
    # Rear iron sight bead
    [void]$elems.Add((Add-Cube $pk $bmp "rear_sight" @(7.75, 11.75, 4.5) @(8.25, 12.75, 5.0) $PAL_NAVAL_IRON "niron" -seed 19))

    # 2. HERO FORGED-IRON SHIP'S ANCHOR protruding cleanly from the hollow muzzle!
    #    Mathematically continuous circular crescent arc (45° inner -> 22.5° outer) + forged spade flukes!
    [void]$elems.Add((Add-Cube $pk $bmp "anchor_shank" @(7.5, 9.5, -10.0) @(8.5, 10.5, -2.5) $PAL_ANCHOR_STL "astl" -seed 20))
    [void]$elems.Add((Add-Cube $pk $bmp "anchor_crown" @(7.25, 9.5, -10.5) @(8.75, 10.5, -9.5) $PAL_ANCHOR_STL "astl" -seed 21))
    [void]$elems.Add((Add-Cube $pk $bmp "anchor_point" @(7.25, 9.5, -11.0) @(8.75, 10.5, -9.5) $PAL_ANCHOR_STL "astl_p" -seed 22 -rot (Make-Rot "y" 45 @(8.0, 10.0, -10.25)) -inflate (-0.008)))
    # Smoothly curved left & right anchor arms:
    # Inner segment (2.5 long) sweeps from crown (8.0, -9.5) at ±45° to (6.23, -7.73) / (9.77, -7.73)
    [void]$elems.Add((Add-Cube $pk $bmp "arm_l1" @(5.5, 9.5, -10.0) @(8.0,  10.5, -9.0) $PAL_ANCHOR_STL "astl" -seed 23 -rot (Make-Rot "y"  45 @(8.0, 10.0, -9.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "arm_r1" @(8.0, 9.5, -10.0) @(10.5, 10.5, -9.0) $PAL_ANCHOR_STL "astl" -seed 24 -rot (Make-Rot "y" -45 @(8.0, 10.0, -9.5)) -inflate (-0.008)))
    # Outer segment continues smoothly from (6.25, -7.75) / (9.75, -7.75) backward along a circular arc (±22.5° outward-back!)
    [void]$elems.Add((Add-Cube $pk $bmp "arm_l2" @(5.75, 9.5, -8.0) @(6.75, 10.5, -5.5) $PAL_ANCHOR_STL "astl" -seed 25 -rot (Make-Rot "y" -22.5 @(6.25, 10.0, -7.75)) -inflate (-0.012)))
    [void]$elems.Add((Add-Cube $pk $bmp "arm_r2" @(9.25, 9.5, -8.0) @(10.25, 10.5, -5.5) $PAL_ANCHOR_STL "astl" -seed 26 -rot (Make-Rot "y"  22.5 @(9.75, 10.0, -7.75)) -inflate (-0.012)))
    # Crisp forged arrowhead spade flukes seated squarely at the exact tips (5.5, -5.75) & (10.5, -5.75)!
    [void]$elems.Add((Add-Cube $pk $bmp "fluke_l" @(4.75, 9.5, -6.5) @(6.25, 10.5, -5.0) $PAL_ANCHOR_STL "astl_f" -seed 27 -rot (Make-Rot "y"  22.5 @(5.5,  10.0, -5.75)) -inflate (-0.006)))
    [void]$elems.Add((Add-Cube $pk $bmp "fluke_r" @(9.75, 9.5, -6.5) @(11.25, 10.5, -5.0) $PAL_ANCHOR_STL "astl_f" -seed 28 -rot (Make-Rot "y" -22.5 @(10.5, 10.0, -5.75)) -inflate (-0.006)))
    # Authentic perpendicular naval anchor stock bar near the muzzle collar
    [void]$elems.Add((Add-Cube $pk $bmp "anchor_stock" @(7.5, 8.25, -5.25) @(8.5, 11.75, -4.75) $PAL_RUST_BRONZE "rbronze" -seed 29))

    # 3. CARVED SHIP-OAK NAVAL CARRIAGE & ERGONOMIC STOCK (matches warm oak carriage in 16x sprite!)
    [void]$elems.Add((Add-Cube $pk $bmp "oak_carriage" @(6.25, 6.25, -0.5) @(9.75, 9.25, 5.5) $PAL_SHIP_OAK "soak_ch" -seed 30 -woodGrain $true -customFaces @{ west = $oakSide; east = $oakSide }))
    [void]$elems.Add((Add-Cube $pk $bmp "oak_step_f"   @(6.5,  6.25, -2.0) @(9.5,  8.5,  -0.5) $PAL_SHIP_OAK "soak" -seed 31 -woodGrain $true -aoTop $true))
    # Bronze trunnion brackets strapping the barrel onto the oak carriage + 3D iron axle hub boss on left flank
    [void]$elems.Add((Add-Cube $pk $bmp "trunnion_l" @(6.0, 8.5, 0.5) @(6.5, 10.5, 1.5) $PAL_BRONZE_TRIM "btrim" -seed 32))
    [void]$elems.Add((Add-Cube $pk $bmp "trunnion_r" @(9.5, 8.5, 0.5) @(10.0, 10.5, 1.5) $PAL_BRONZE_TRIM "btrim" -seed 33))
    Add-OctPrismX $elems $pk $bmp "axle_hub_l" 5.75 6.25 7.5 2.0 1.5 1.0 $PAL_NAVAL_IRON "niron_hb" -seed 33
    # Carved wooden naval rifle grip + brass-capped buttstock extending aft of the carriage
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.25, 4.5, 3.75) @(8.75, 7.0, 5.25) $PAL_SHIP_OAK "soak" -seed 34 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 7.0, 4.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_neck"  @(7.0,  7.25, 5.5) @(9.0, 9.25, 7.5) $PAL_SHIP_OAK "soak" -seed 35 -woodGrain $true))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_butt"  @(7.0,  6.5,  7.5) @(9.0, 9.5,  9.5) $PAL_SHIP_OAK "soak" -seed 36 -woodGrain $true))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_plate" @(7.0,  6.5,  9.5) @(9.0, 9.5, 10.0) $PAL_BRONZE_TRIM "btrim" -seed 37))

    # 4. Compact octagonal nautical bronze side winch drum & crank (right flank, engineered & clean!)
    Add-OctPrismX $elems $pk $bmp "winch_flange_in"  9.75 10.25 7.5 2.0 2.5 1.0 $PAL_BRONZE_TRIM "btrim_w" -seed 40
    Add-OctPrismX $elems $pk $bmp "winch_drum_core" 10.25 11.25 7.5 2.0 2.0 1.0 $PAL_NAVAL_IRON  "niron_w" -seed 41
    Add-OctPrismX $elems $pk $bmp "winch_flange_out" 11.25 11.75 7.5 2.0 2.5 1.0 $PAL_BRONZE_TRIM "btrim_w" -seed 42
    [void]$elems.Add((Add-Cube $pk $bmp "crank_arm"  @(11.75, 7.0, 1.75) @(12.25, 8.0, 3.75) $PAL_RUST_BRONZE "rbronze" -seed 43 -rot (Make-Rot "x" 22.5 @(12.0, 7.5, 2.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "crank_knob" @(12.25, 6.5, 3.25) @(13.25, 7.5, 3.75) $PAL_SHIP_OAK "soak" -seed 44))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_pawl" @(10.25, 8.75, 2.0) @(10.75, 10.25, 2.5) $PAL_NAVAL_IRON "niron" -seed 45 -rot (Make-Rot "x" 22.5 @(10.5, 8.75, 2.25)) -inflate (-0.008)))

    # 5. Seamless 100%-connected draped 0.5-voxel iron anchor chain from muzzle collar back into winch drum!
    [void]$elems.Add((Add-Cube $pk $bmp "chain_1" @(8.75, 6.25, -3.25) @(9.25, 8.75, -2.75) $PAL_NAVAL_IRON "niron_ch" -seed 50 -inflate (-0.004)))
    [void]$elems.Add((Add-Cube $pk $bmp "chain_2" @(9.0,  6.0,  -3.25) @(9.5,  6.5,  -0.75) $PAL_ANCHOR_STL "astl_ch"  -seed 51 -inflate (-0.006)))
    [void]$elems.Add((Add-Cube $pk $bmp "chain_3" @(9.0,  6.0,  -1.0)  @(9.5,  6.5,   1.5)  $PAL_NAVAL_IRON "niron_ch" -seed 52 -rot (Make-Rot "y" 22.5 @(9.25, 6.25, -1.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "chain_4" @(10.0, 6.0,   1.25) @(10.5, 7.5,   1.75) $PAL_ANCHOR_STL "astl_ch"  -seed 53 -inflate (-0.004)))

    Save-WeaponModel "anchor_cannon" $bmp $elems (Default-WeaponDisplay 0.65 0.60 0.68)
}

# ==============================================================================
# 3. SMART-LOCK SWARM POD (Olive-Drab Military Micro-Missile Swarm Pod)
#    Matches sprite: military olive-drab armored hull, recessed dark 3x3 grid
#    of 9 crisp crimson micro-missiles, top optical targeting scope with bright
#    glowing green lens, side glowing smart-lock radar HUD, & dark steel trim!
# ==============================================================================
function Build-SmartLockSwarmPod {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_MIL_OLIVE   = @("#2c381c", "#44572b", "#60783c", "#809c51", "#a9c272")
    $PAL_OLIVE_DARK  = @("#1f2915", "#303f1f", "#45592d", "#5e753f", "#7d9658")
    $PAL_TACT_SLATE  = @("#1e232c", "#2e3542", "#424c5e", "#5b677d", "#7a88a3")
    $PAL_TACT_DARK   = @("#12161d", "#1d222c", "#2a313f", "#3c4557", "#525e75")
    $PAL_MISSILE_WHT = @("#7a8594", "#a3aebd", "#cdd6e3", "#e8eef7", "#ffffff")
    $PAL_WARHEAD_RED = @("#691216", "#a11c21", "#d92b2b", "#f55347", "#ff998a")
    $PAL_SCOPE_GREEN = @("#125921", "#1d8c33", "#38cf4e", "#80ff88", "#e0ffe3")

    # Custom painter: glowing tactical crosshair radar HUD screen (8x5)
    $radarScreen = New-CustomFace $pk $bmp 8 5 "swarm_radar_8x5" { param($b,$x,$y,$w,$h)
        Paint-Screen $b $x $y $w $h -bgDark "#0a1f1c" -bgMid "#103830" -sheen "#1e594c" -glowMid "#2cd99b" -glowHi "#a3ffe0" -scanlines $false
        $gl = HexColor "#54f5b8"; $hi = HexColor "#e0fff5"; $rd = HexColor "#ff4d42"
        Set-Px $b ($x + 3) ($y + 2) $hi; Set-Px $b ($x + 4) ($y + 2) $hi
        Set-Px $b ($x + 2) ($y + 2) $gl; Set-Px $b ($x + 5) ($y + 2) $gl
        Set-Px $b ($x + 3) ($y + 1) $gl; Set-Px $b ($x + 4) ($y + 3) $gl
        Set-Px $b ($x + 6) ($y + 1) $rd; Set-Px $b ($x + 1) ($y + 3) $rd
    }

    # Custom painter: glowing emerald-lime smart-lock scope lens (3x3, sits 100% flush inside octagonal hood!)
    $scopeLens = New-CustomFace $pk $bmp 3 3 "swarm_lens_3x3" { param($b,$x,$y,$w,$h)
        $gr = @($PAL_SCOPE_GREEN | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $c = if ($i -eq 0 -and $j -eq 0) { $gr[4] }
                     elseif ($i -eq 2 -and $j -eq 2) { $gr[1] }
                     elseif ($i -eq 1 -and $j -eq 1) { $gr[3] }
                     else { $gr[2] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Custom painter: dark recessed 3x3 missile launch bay backing (10x10)
    $bayFace = New-CustomFace $pk $bmp 10 10 "swarm_bay_10x10" { param($b,$x,$y,$w,$h)
        $dk = @($PAL_TACT_DARK | ForEach-Object { HexColor $_ })
        $sl = @($PAL_TACT_SLATE | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $rim = ($i -eq 0 -or $i -eq 9 -or $j -eq 0 -or $j -eq 9)
                $grid = (($i % 3) -eq 0 -or ($j % 3) -eq 0)
                Set-Px $b ($x + $i) ($y + $j) $(if ($rim) { $sl[2] } elseif ($grid) { $dk[2] } else { $dk[0] })
            }
        }
    }

    # Custom painter: rear backblast exhaust grille (9x9)
    $rearVent = New-CustomFace $pk $bmp 9 9 "swarm_rear_9x9" { param($b,$x,$y,$w,$h)
        Paint-Vents $b $x $y $w $h $PAL_TACT_DARK -horizontal $true
        $gl = HexColor "#38cf4e"
        Set-Px $b ($x + 2) ($y + 1) $gl; Set-Px $b ($x + 6) ($y + 1) $gl
    }

    # 1. Chamfered military olive-drab armored launcher pod body
    [void]$elems.Add((Add-Cube $pk $bmp "pod_core" @(5.5, 7.5, -4.0) @(10.5, 12.5, 4.5) $PAL_MIL_OLIVE "molive" -seed 11 -panelSeam $true -customFaces @{ north = $bayFace }))
    # Sculpted chamfered olive-dark top & bottom armor plates + dark steel corner reinforcement rails
    [void]$elems.Add((Add-Cube $pk $bmp "pod_top_plate" @(6.0, 12.5, -3.5) @(10.0, 13.0, 4.0) $PAL_MIL_OLIVE "molive" -seed 12))
    [void]$elems.Add((Add-Cube $pk $bmp "pod_bot_plate" @(6.0, 7.0,  -3.5) @(10.0, 7.5,  4.0) $PAL_OLIVE_DARK "odark" -seed 13))
    # Armored olive front shroud bezel framing the 3x3 missile cells
    [void]$elems.Add((Add-Cube $pk $bmp "bezel_top" @(5.0, 12.5, -5.0) @(11.0, 13.0, -3.5) $PAL_MIL_OLIVE "molive_b" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "bezel_bot" @(5.0, 7.0,  -5.0) @(11.0, 7.5,  -3.5) $PAL_OLIVE_DARK "odark_b" -seed 15))
    [void]$elems.Add((Add-Cube $pk $bmp "bezel_l"   @(5.0, 7.5,  -5.0) @(5.5,  12.5, -3.5) $PAL_MIL_OLIVE "molive_b" -seed 16))
    [void]$elems.Add((Add-Cube $pk $bmp "bezel_r"   @(10.5, 7.5, -5.0) @(11.0, 12.5, -3.5) $PAL_MIL_OLIVE "molive_b" -seed 17))
    # Inner dark gunmetal bezel liner right around the 3x3 grid (matches crisp black frame in sprite!)
    [void]$elems.Add((Add-Cube $pk $bmp "liner_t" @(5.5, 12.0, -5.0) @(10.5, 12.5, -4.0) $PAL_TACT_DARK "tdark" -seed 18))
    [void]$elems.Add((Add-Cube $pk $bmp "liner_b" @(5.5, 7.5,  -5.0) @(10.5, 8.0,  -4.0) $PAL_TACT_DARK "tdark" -seed 19))

    # 2. 3x3 array of 9 sculpted micro-missiles seated cleanly inside the recessed bay!
    $xs = @(6.0, 7.5, 9.0)
    $ys = @(8.0, 9.5, 11.0)
    $mIdx = 0
    foreach ($mx in $xs) {
        foreach ($my in $ys) {
            $mIdx++
            $mx2 = $mx + 1.0; $my2 = $my + 1.0
            # Sleek white missile collar + slightly narrower crimson warhead nosecone!
            [void]$elems.Add((Add-Cube $pk $bmp "m_body_$mIdx" @($mx, $my, -5.0) @($mx2, $my2, -4.0) $PAL_MISSILE_WHT "mwht" -seed 20 -softBevel $false))
            $tx0 = $mx + 0.25; $ty0 = $my + 0.25; $tx1 = $mx2 - 0.25; $ty1 = $my2 - 0.25
            [void]$elems.Add((Add-Cube $pk $bmp "m_tip_$mIdx"  @($tx0, $ty0, -5.5) @($tx1, $ty1, -5.0) $PAL_WARHEAD_RED "mred" -seed 21 -softBevel $false -light 4))
        }
    }

    # 3. TOP SMART-LOCK OPTICAL TARGETING SCOPE WITH BRIGHT GLOWING GREEN LENS (Matches 16x Sprite!)
    [void]$elems.Add((Add-Cube $pk $bmp "scope_mount" @(7.0, 12.5, -3.0) @(9.0, 13.5, -0.5) $PAL_TACT_DARK "tdark" -seed 24))
    Add-OctPrismZ $elems $pk $bmp "scope_tube" 8.0 14.25 -3.5 0.0 2.0 1.0 $PAL_OLIVE_DARK "odark_sc" -seed 25
    Add-OctRingZ  $elems $pk $bmp "scope_hood" 8.0 14.25 -4.0 -3.5 2.5 1.0 0.5 $PAL_MIL_OLIVE "molive_sc" -seed 26
    [void]$elems.Add((Add-Cube $pk $bmp "scope_lens" @(7.25, 13.5, -3.75) @(8.75, 15.0, -3.25) $PAL_SCOPE_GREEN "slens" -seed 27 -light 14 -onlyFaces @("north") -customFaces @{ north = $scopeLens }))
    # Dark steel chamfered side armor ribs seated cleanly outside pod_core (ZERO coplanar overlap!)
    [void]$elems.Add((Add-Cube $pk $bmp "rail_l" @(5.0,  12.0, -3.5) @(5.5,  12.5, 4.0) $PAL_TACT_DARK "tdark_r" -seed 28))
    [void]$elems.Add((Add-Cube $pk $bmp "rail_r" @(10.5, 12.0, -3.5) @(11.0, 12.5, 4.0) $PAL_TACT_DARK "tdark_r" -seed 29))

    # Rear low-profile carry handle & comms antenna behind the scope
    [void]$elems.Add((Add-Cube $pk $bmp "handle_f"   @(7.5, 13.0, 0.5) @(8.5, 14.0, 1.5) $PAL_TACT_DARK "tdark" -seed 28))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_b"   @(7.5, 13.0, 3.0) @(8.5, 14.0, 4.0) $PAL_TACT_DARK "tdark" -seed 29))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_bar" @(7.5, 14.0, 0.5) @(8.5, 14.5, 4.0) $PAL_TACT_SLATE "tslate" -seed 30))
    [void]$elems.Add((Add-Cube $pk $bmp "ant_base"   @(5.75, 12.5, -3.0) @(6.75, 13.0, -2.0) $PAL_TACT_DARK "tdark" -seed 31))
    [void]$elems.Add((Add-Cube $pk $bmp "ant_mast"   @(6.0,  13.0, -2.75) @(6.5, 15.5, -2.25) $PAL_TACT_SLATE "tslate" -seed 32))

    # 4. Side olive armored sensor pods + recessed glowing tactical crosshair radar HUDs on BOTH flanks!
    [void]$elems.Add((Add-Cube $pk $bmp "hud_pod_l" @(5.0,  8.25, -2.0) @(5.5,  11.75, 2.5) $PAL_OLIVE_DARK "odark_h" -seed 34))
    [void]$elems.Add((Add-Cube $pk $bmp "hud_pod_r" @(10.5, 8.25, -2.0) @(11.0, 11.75, 2.5) $PAL_OLIVE_DARK "odark_h" -seed 35))
    [void]$elems.Add((Add-Cube $pk $bmp "hud_scr_l" @(4.75, 8.75, -1.75) @(5.25, 11.25, 2.25) $PAL_TACT_DARK "hud" -seed 36 -light 13 -onlyFaces @("west") -customFaces @{ west = $radarScreen }))
    [void]$elems.Add((Add-Cube $pk $bmp "hud_scr_r" @(10.75, 8.75, -1.75) @(11.25, 11.25, 2.25) $PAL_TACT_DARK "hud" -seed 37 -light 13 -onlyFaces @("east") -customFaces @{ east = $radarScreen }))

    # 5. Stepped rear exhaust thruster housing (gunmetal steel contrast!)
    [void]$elems.Add((Add-Cube $pk $bmp "rear_neck" @(6.0, 8.0, 4.5) @(10.0, 12.0, 7.0) $PAL_TACT_SLATE "tslate" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_cap"  @(5.75, 7.75, 7.0) @(10.25, 12.25, 8.5) $PAL_TACT_DARK "tdark" -seed 41 -customFaces @{ south = $rearVent }))

    # 6. Tactical vertical foregrip + trigger guard + angled rear pistol grip
    [void]$elems.Add((Add-Cube $pk $bmp "foregrip"  @(7.5, 4.5, -3.0) @(8.5, 7.5, -2.0) $PAL_TACT_DARK "tdark" -seed 44))
    [void]$elems.Add((Add-Cube $pk $bmp "guard_bot" @(7.5, 5.5, 0.0) @(8.5, 6.0, 2.5) $PAL_TACT_DARK "tdark" -seed 45))
    [void]$elems.Add((Add-Cube $pk $bmp "guard_f"   @(7.5, 6.0, 0.0) @(8.5, 7.5, 0.5) $PAL_TACT_DARK "tdark" -seed 46))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_grip" @(7.25, 4.0, 2.0) @(8.75, 7.5, 3.5) $PAL_TACT_DARK "tdark" -seed 47 -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 2.75)) -inflate (-0.008)))

    Save-WeaponModel "smart_lock_swarm_pod" $bmp $elems (Default-WeaponDisplay 0.68 0.62 0.70)
}

# ==============================================================================
# 4. TESLA ARC WELDER (Copper-Coil & Curved Twin-Jaw Tesla Arc Welder)
#    Matches sprite: industrial steel-grey & copper generator body, curved rear
#    copper power conduit, 4 octagonal copper induction coil rings around a
#    glowing cyan plasma core, and curved twin steel-and-copper caliper jaws
#    cradling a luminous 3D cyan-white electric cross-spark!
# ==============================================================================
function Build-TeslaArcWelder {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_IND_COPPER  = @("#5c2814", "#8f4222", "#c46233", "#e68b52", "#ffbc85")
    $PAL_COPPER_DARK = @("#3d1b0e", "#612d17", "#874223", "#ab5d35", "#cc7e52")
    $PAL_IND_STEEL   = @("#2c323d", "#424b59", "#5c677a", "#7e8ba1", "#a9b7cf")
    $PAL_IND_IRON    = @("#1b1f26", "#2b303b", "#3f4757", "#586275", "#768299")
    $PAL_ARC_CYAN    = @("#156b8a", "#26a8d1", "#54e3ff", "#aff8ff", "#f5ffff")
    $PAL_PORCELAIN   = @("#748294", "#9aa9bd", "#c7d5e6", "#e6f0fa", "#ffffff")

    # Custom painter: recessed glowing capacitor charge bar meter (7x4)
    $capMeter = New-CustomFace $pk $bmp 7 4 "tesla_cap_7x4" { param($b,$x,$y,$w,$h)
        $dk = HexColor "#141921"; $gl = HexColor "#4ce3ff"; $hi = HexColor "#e0ffff"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $rim = ($i -eq 0 -or $i -eq 6 -or $j -eq 0 -or $j -eq 3)
                if ($rim) { $c = $dk }
                elseif ($i -in @(1, 3, 5)) { $c = if ($j -eq 1) { $hi } else { $gl } }
                else { $c = $dk }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. Sculpted chamfered industrial steel & copper rear generator chassis (harmonizes sprite steel + concept copper!)
    [void]$elems.Add((Add-Cube $pk $bmp "housing_core"  @(6.25, 8.25, 1.0) @(9.75, 11.75, 6.0) $PAL_IND_STEEL "isteel" -seed 11 -panelSeam $true))
    [void]$elems.Add((Add-Cube $pk $bmp "housing_top"   @(6.75, 11.75, 1.5) @(9.25, 12.25, 5.5) $PAL_IND_COPPER "icopp" -seed 12))
    [void]$elems.Add((Add-Cube $pk $bmp "housing_bot"   @(6.75, 7.75,  1.5) @(9.25, 8.25,  5.5) $PAL_IND_IRON "iiron" -seed 13))
    [void]$elems.Add((Add-Cube $pk $bmp "housing_front" @(6.0,  8.0,   0.5) @(10.0, 12.0,  1.0) $PAL_IND_IRON "iiron" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "housing_butt"  @(6.5,  8.5,   6.0) @(9.5,  11.5,  7.0) $PAL_IND_IRON "iiron" -seed 15))
    [void]$elems.Add((Add-Cube $pk $bmp "housing_cap"   @(6.5,  8.25,  7.0) @(9.5,  11.75, 7.5) $PAL_IND_COPPER "icopp" -seed 16))

    # Recessed glowing capacitor charge bars on BOTH flanks
    [void]$elems.Add((Add-Cube $pk $bmp "cap_box_l" @(5.75, 9.0, 1.75) @(6.25, 11.0, 5.25) $PAL_IND_IRON "iiron" -seed 17 -light 13 -customFaces @{ west = $capMeter }))
    [void]$elems.Add((Add-Cube $pk $bmp "cap_box_r" @(9.75, 9.0, 1.75) @(10.25, 11.0, 5.25) $PAL_IND_IRON "iiron" -seed 18 -light 13 -customFaces @{ east = $capMeter }))

    # Iconic arched copper rear power conduit (matches curved orange conduit on top-rear of 16x sprite!) + carry handle
    [void]$elems.Add((Add-Cube $pk $bmp "conduit_b"  @(7.5, 11.25, 5.5) @(8.5, 12.75, 6.5) $PAL_IND_COPPER "icopp" -seed 19 -rot (Make-Rot "x" 22.5 @(8.0, 11.25, 6.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_f"   @(7.5, 12.25, 1.5) @(8.5, 13.25, 2.5) $PAL_IND_IRON "iiron" -seed 20))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_b"   @(7.5, 12.25, 4.5) @(8.5, 13.25, 5.5) $PAL_IND_IRON "iiron" -seed 21))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_top" @(7.5, 13.25, 1.5) @(8.5, 13.75, 5.5) $PAL_IND_IRON "iiron" -seed 22))
    # Glowing cyan braided power feed diving into the front coil collar
    [void]$elems.Add((Add-Cube $pk $bmp "power_feed" @(7.5, 11.25, -0.5) @(8.5, 12.25, 1.5) $PAL_ARC_CYAN "acyan" -seed 23 -light 13 -rot (Make-Rot "x" -22.5 @(8.0, 11.75, 0.5)) -inflate (-0.008)))

    # 2. Octagonal heavy iron neck collar + glowing cyan central plasma core rod
    Add-OctPrismZ $elems $pk $bmp "neck_collar" 8.0 10.0 -0.5 0.5 3.5 1.5 $PAL_IND_IRON "iiron_nc" -seed 24
    Add-OctPrismZ $elems $pk $bmp "core_shaft"  8.0 10.0 -6.0 -0.5 1.5 1.0 $PAL_ARC_CYAN "acyan_core" -light 15 -seed 25 -softBevel $false

    # 3. FOUR TIGHTLY STEPPED OCTAGONAL COPPER INDUCTION COIL RINGS (matches iconic banded copper barrel in sprite & concept!)
    $ringZs = @(-1.25, -2.5, -3.75, -5.0)
    $rIdx = 0
    foreach ($rz in $ringZs) {
        $rIdx++
        $rz0 = $rz - 0.25; $rz1 = $rz + 0.25
        # Hollow octagonal copper induction ring cleanly encircling the glowing cyan core!
        Add-OctRingZ $elems $pk $bmp "coil_$rIdx" 8.0 10.0 $rz0 $rz1 3.5 1.5 0.5 $PAL_IND_COPPER "icopp_c" -innerPal $PAL_COPPER_DARK -innerKey "icopp_in" -seed (30 + $rIdx)
    }
    # Front heavy steel yoke collar anchoring the curved caliper arc jaws!
    Add-OctRingZ $elems $pk $bmp "jaw_yoke" 8.0 10.0 -6.0 -5.5 3.5 1.5 0.5 $PAL_IND_STEEL "isteel_yk" -seed 36

    # 4. ICONIC CURVED TWIN-CALIPER STEEL-AND-COPPER ARC-WELDER JAWS (Matches 16x Sprite silhouette!)
    #    Left & Right jaws splay cleanly outward at ±45° from yoke, sweep forward straight, then curve INWARD at ±22.5°!
    # Left jaw (x < 8): root (+45° splays -X), straight mid, tip (-22.5° curves INWARD toward +X!)
    [void]$elems.Add((Add-Cube $pk $bmp "jaw_l_root" @(6.0, 9.5, -7.25) @(7.0, 10.5, -5.75) $PAL_IND_STEEL "isteel" -seed 40 -rot (Make-Rot "y"  45 @(6.5, 10.0, -5.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "jaw_l_mid"  @(5.25, 9.5, -9.0) @(6.25, 10.5, -6.5)  $PAL_IND_STEEL "isteel" -seed 41))
    [void]$elems.Add((Add-Cube $pk $bmp "jaw_l_tip"  @(5.25, 9.5, -10.75) @(6.25, 10.5, -8.75) $PAL_IND_COPPER "icopp" -seed 42 -rot (Make-Rot "y" -22.5 @(5.75, 10.0, -8.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "elec_l"     @(6.25, 9.75, -10.5) @(6.75, 10.25, -10.0) $PAL_PORCELAIN  "porc"  -seed 43 -light 14))

    # Right jaw (x > 8): root (-45° splays +X), straight mid, tip (+22.5° curves INWARD toward -X!)
    [void]$elems.Add((Add-Cube $pk $bmp "jaw_r_root" @(9.0, 9.5, -7.25) @(10.0, 10.5, -5.75) $PAL_IND_STEEL "isteel" -seed 44 -rot (Make-Rot "y" -45 @(9.5, 10.0, -5.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "jaw_r_mid"  @(9.75, 9.5, -9.0) @(10.75, 10.5, -6.5)  $PAL_IND_STEEL "isteel" -seed 45))
    [void]$elems.Add((Add-Cube $pk $bmp "jaw_r_tip"  @(9.75, 9.5, -10.75) @(10.75, 10.5, -8.75) $PAL_IND_COPPER "icopp" -seed 46 -rot (Make-Rot "y"  22.5 @(10.25, 10.0, -8.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "elec_r"     @(9.25, 9.75, -10.5) @(9.75, 10.25, -10.0) $PAL_PORCELAIN  "porc"  -seed 47 -light 14))

    # Sleek slender upper copper stabilizer rail (stays clean above the spark without blocking it!)
    [void]$elems.Add((Add-Cube $pk $bmp "jaw_t_arm"  @(7.75, 11.25, -8.5) @(8.25, 11.75, -5.5) $PAL_IND_COPPER "icopp" -seed 48 -rot (Make-Rot "x" -22.5 @(8.0, 11.5, -6.0)) -inflate (-0.008)))

    # 5. LUMINOUS CRISP 3D CYAN-WHITE ELECTRIC CROSS-SPARK BRIDGING THE INWARD-CURVING JAWS! (Unmistakable match to 16x sprite!)
    [void]$elems.Add((Add-Cube $pk $bmp "arc_bridge" @(6.75, 9.75, -10.5) @(9.25, 10.25, -10.0) $PAL_ARC_CYAN "acyan_sp" -seed 50 -light 15 -softBevel $false))
    [void]$elems.Add((Add-Cube $pk $bmp "arc_flare1" @(7.75, 8.75, -10.5) @(8.25, 11.25, -10.0) $PAL_ARC_CYAN "acyan_sp" -seed 51 -light 15 -softBevel $false -inflate (-0.006)))
    [void]$elems.Add((Add-Cube $pk $bmp "arc_core"   @(7.5,  9.5,  -10.5) @(8.5,  10.5,  -10.0) $PAL_PORCELAIN "arc_c"   -seed 52 -light 15 -softBevel $false -rot (Make-Rot "z" 45 @(8.0, 10.0, -10.25)) -inflate (-0.012)))

    # 6. Ergonomic copper-accented pistol grip, trigger guard & angled industrial foregrip
    [void]$elems.Add((Add-Cube $pk $bmp "foregrip"  @(7.25, 5.5,  0.5) @(8.75, 8.0, 2.0) $PAL_IND_IRON "iiron" -seed 54 -rot (Make-Rot "x"  22.5 @(8.0, 8.0, 1.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "guard_bot" @(7.5,  6.5,  2.0) @(8.5,  7.0, 4.5) $PAL_IND_IRON "iiron" -seed 55))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_grip" @(7.25, 4.5,  4.25) @(8.75, 8.0, 5.75) $PAL_IND_COPPER "icopp" -seed 56 -rot (Make-Rot "x" -22.5 @(8.0, 8.0, 5.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_heel" @(7.0,  4.0,  5.25) @(9.0,  5.0, 6.75) $PAL_IND_IRON "iiron" -seed 57 -rot (Make-Rot "x" -22.5 @(8.0, 5.0, 5.75)) -inflate (-0.012)))

    Save-WeaponModel "tesla_arc_welder" $bmp $elems (Default-WeaponDisplay 0.65 0.60 0.68)
}

# ==============================================================================
# 5. BASS CANNON (Sculpted Octagonal Flared Golden Brass Horn Cannon)
#    Harmonizes BOTH sprite & concept:
#    - Huge TRUE 8-SIDED OCTAGONAL flared gleaming golden brass horn bell with
#      deep recessed acoustic throat + glowing cyan sonic resonance ring inside!
#    - 3 vertical brass trumpet piston valves with ivory pearl buttons on top +
#      coiled brass resonance tubing loops underneath!
#    - Dark gunmetal-iron breech collar + warm oak under-carriage / grip cradle
#      with iron hub bolts (matching the rich Gold + Iron + Oak color story of
#      bass_cannon_gui.png so it pops instead of looking flat mustard-yellow!).
# ==============================================================================
function Build-BassCannon {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_GOLD_BRASS  = @("#6e490f", "#a6731a", "#dba329", "#f7ce4f", "#fff4a8")
    $PAL_WARM_BRASS  = @("#54360a", "#825614", "#b57d21", "#deaa38", "#fae078")
    $PAL_DEEP_BRONZE = @("#2b1905", "#472b0a", "#6b4312", "#8f5e1c", "#b87f2c")
    $PAL_BREECH_IRON = @("#212630", "#343b4a", "#4b5569", "#66738c", "#8a98b3")
    $PAL_CARRIAGE_OK = @("#422813", "#663f1d", "#8c592a", "#b0743b", "#d19556")
    $PAL_PEARL_KEY   = @("#9e947e", "#c7bda4", "#e6dec8", "#f7f3e6", "#ffffff")
    $PAL_SONIC_CYAN  = @("#146c8a", "#26a8d1", "#54e3ff", "#aff8ff", "#f5ffff")

    # Custom painter: deep recessed acoustic subwoofer cone + brass phase plug inside the flared horn throat!
    $speakerCone = New-CustomFace $pk $bmp 7 7 "bass_cone_7x7" { param($b,$x,$y,$w,$h)
        $br = @($PAL_GOLD_BRASS | ForEach-Object { HexColor $_ })
        $dk1 = HexColor "#1c1004"; $dk2 = HexColor "#382108"; $dk3 = HexColor "#54330c"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - 3.0)*($i - 3.0) + ($j - 3.0)*($j - 3.0))
                if ($d -lt 1.0) { $c = $br[4] }       # gleaming central brass acoustic phase-plug dome!
                elseif ($d -lt 1.6) { $c = $br[2] }   # gold dome rim
                elseif ($d -lt 2.3) { $c = $dk1 }     # deep dark bass resonance throat
                elseif ($d -lt 3.0) { $c = $dk2 }     # dark bronze cone wall
                else { $c = $dk3 }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # 1. MASSIVE TRUE 8-SIDED OCTAGONAL FLARED GOLDEN BRASS HORN BELL (3 airtight overlapping hollow tiers!)
    # Tier 3 (outermost flared lip): diameter 7.0, staveW 3.0, wallT 0.5 at z = -8.0 .. -6.0
    Add-OctRingZ $elems $pk $bmp "bell_outer" 8.0 10.0 -8.0 -6.0 7.0 3.0 0.5 $PAL_GOLD_BRASS "gbrass_b3" -innerPal $PAL_WARM_BRASS -innerKey "wbr_in3" -seed 11
    # Tier 2 (mid acoustic flare): diameter 6.0, staveW 2.5, wallT 0.5 at z = -6.5 .. -4.5 (seals cleanly inside outer!)
    Add-OctRingZ $elems $pk $bmp "bell_mid"   8.0 10.0 -6.5 -4.5 6.0 2.5 0.5 $PAL_GOLD_BRASS "gbrass_b2" -innerPal $PAL_DEEP_BRONZE -innerKey "dbr_in2" -seed 12
    # Tier 1 (inner horn taper): diameter 5.0, staveW 2.0, wallT 0.5 at z = -5.0 .. -3.0 (seals cleanly inside mid!)
    Add-OctRingZ $elems $pk $bmp "bell_inner" 8.0 10.0 -5.0 -3.0 5.0 2.0 0.5 $PAL_WARM_BRASS "wbrass_b1" -innerPal $PAL_DEEP_BRONZE -innerKey "dbr_in1" -seed 13
    # Integrated glowing cyan acoustic oscillator ring cleanly inset inside bell_inner (diam 4.0 vs 5.0, ZERO z-fighting!)
    Add-OctRingZ $elems $pk $bmp "sonic_ring" 8.0 10.0 -5.0 -4.5 4.0 1.5 0.5 $PAL_SONIC_CYAN "scyan_r" -light 14 -seed 14 -softBevel $false
    # Recessed subwoofer acoustic cone & central brass phase dome behind the sonic ring (ZERO coplanar overlap!)
    [void]$elems.Add((Add-Cube $pk $bmp "bell_throat" @(6.25, 8.25, -4.25) @(9.75, 11.75, -3.75) $PAL_DEEP_BRONZE "bcone" -seed 15 -onlyFaces @("north") -customFaces @{ north = $speakerCone }))
    # Tapered golden brass neck transitioning from bell into body
    Add-OctPrismZ $elems $pk $bmp "bell_neck"  8.0 10.0 -3.5 -1.5 3.5 1.5 $PAL_GOLD_BRASS "gbrass_nk" -seed 16
    Add-OctPrismZ $elems $pk $bmp "neck_ring"  8.0 10.0 -2.0 -1.5 4.0 1.5 $PAL_WARM_BRASS "wbrass_nr" -seed 17

    # 2. Main golden brass resonance tube + DARK IRON BREECH CHAMBER (matches bass_cannon_gui.png contrast!)
    Add-OctPrismZ $elems $pk $bmp "main_tube"   8.0 10.0 -1.5  3.0 2.5 1.0 $PAL_GOLD_BRASS  "gbrass_mt" -seed 20
    Add-OctPrismZ $elems $pk $bmp "iron_breech" 8.0 10.0  3.0  6.0 3.0 1.5 $PAL_BREECH_IRON "biron_br"  -seed 21
    Add-OctPrismZ $elems $pk $bmp "breech_band" 8.0 10.0  3.0  3.5 3.5 1.5 $PAL_WARM_BRASS  "wbrass_bb" -seed 22
    Add-OctPrismZ $elems $pk $bmp "breech_end"  8.0 10.0  5.5  6.5 3.5 1.5 $PAL_GOLD_BRASS  "gbrass_be" -seed 23
    # Rear brass resonance knob / flared mouthpiece tailpiece
    Add-OctPrismZ $elems $pk $bmp "rear_throat" 8.0 10.0  6.5  7.5 1.5 1.0 $PAL_WARM_BRASS  "wbrass_rt" -seed 24
    Add-OctPrismZ $elems $pk $bmp "rear_bell"   8.0 10.0  7.5  8.5 2.5 1.0 $PAL_GOLD_BRASS  "gbrass_rb" -seed 25
    # Subtle glowing cyan acoustic pressure ports on left/right of the iron breech
    [void]$elems.Add((Add-Cube $pk $bmp "port_l" @(6.25, 9.5, 4.0) @(6.75, 10.5, 5.0) $PAL_SONIC_CYAN "scyan_p" -seed 26 -light 13 -onlyFaces @("west")))
    [void]$elems.Add((Add-Cube $pk $bmp "port_r" @(9.25, 9.5, 4.0) @(9.75, 10.5, 5.0) $PAL_SONIC_CYAN "scyan_p" -seed 27 -light 13 -onlyFaces @("east")))

    # 3. THREE ICONIC VERTICAL BRASS TRUMPET PISTON VALVES + IVORY PEARL BUTTONS ON TOP!
    foreach ($vz in @(-1.0, 0.5, 2.0)) {
        $vz1 = $vz + 1.0; $vs0 = $vz + 0.25; $vs1 = $vz + 0.75
        [void]$elems.Add((Add-Cube $pk $bmp "valve_cyl_$vz"  @(7.5, 11.25, $vz)  @(8.5, 13.25, $vz1) $PAL_WARM_BRASS "wbrass_v" -seed 30))
        [void]$elems.Add((Add-Cube $pk $bmp "valve_stem_$vz" @(7.75, 13.25, $vs0) @(8.25, 13.75, $vs1) $PAL_GOLD_BRASS "gbrass"   -seed 31))
        [void]$elems.Add((Add-Cube $pk $bmp "valve_cap_$vz"  @(7.5, 13.75, $vz)  @(8.5, 14.25, $vz1) $PAL_PEARL_KEY  "pearl"    -seed 32))
    }

    # 4. Coiled brass resonance tubing loop hugging the forward belly + warm oak under-carriage & grip (matches sprite!)
    # Forward brass resonance coil under the golden tube
    [void]$elems.Add((Add-Cube $pk $bmp "coil_drop_f" @(7.5, 6.75, -2.5) @(8.5, 9.25, -1.5) $PAL_WARM_BRASS "wbrass" -seed 36))
    [void]$elems.Add((Add-Cube $pk $bmp "coil_bot"    @(7.5, 6.0,  -2.0) @(8.5, 7.0,   1.5) $PAL_GOLD_BRASS "gbrass" -seed 37))
    [void]$elems.Add((Add-Cube $pk $bmp "coil_elbow"  @(7.5, 6.25, -2.5) @(8.5, 7.25, -1.5) $PAL_WARM_BRASS "wbrass" -seed 38 -rot (Make-Rot "x" 45 @(8.0, 6.75, -2.0)) -inflate (-0.01)))
    [void]$elems.Add((Add-Cube $pk $bmp "coil_inner"  @(7.5, 7.75, -1.5) @(8.5, 8.75,  1.5) $PAL_GOLD_BRASS "gbrass" -seed 39))

    # Sculpted stepped warm-oak acoustic cannon carriage cradle + 3D iron wheel hub bosses on BOTH flanks!
    [void]$elems.Add((Add-Cube $pk $bmp "oak_cradle_main" @(6.5, 6.25, 1.5) @(9.5, 8.75, 5.5) $PAL_CARRIAGE_OK "oak_cr" -seed 40 -woodGrain $true -aoTop $true))
    [void]$elems.Add((Add-Cube $pk $bmp "oak_cradle_step" @(6.75, 6.25, 5.5) @(9.25, 8.25, 6.5) $PAL_CARRIAGE_OK "oak_cr" -seed 41 -woodGrain $true -aoTop $true))
    Add-OctPrismX $elems $pk $bmp "oak_hub_l" 6.0 6.5 7.5 3.5 1.5 1.0 $PAL_BREECH_IRON "biron_hb" -seed 42
    Add-OctPrismX $elems $pk $bmp "oak_hub_r" 9.5 10.0 7.5 3.5 1.5 1.0 $PAL_BREECH_IRON "biron_hb" -seed 43
    # Brass retaining straps tying the iron breech cleanly to the oak carriage
    [void]$elems.Add((Add-Cube $pk $bmp "strap_l" @(6.25, 8.25, 3.0) @(6.75, 9.75, 3.5) $PAL_WARM_BRASS "wbrass" -seed 44))
    [void]$elems.Add((Add-Cube $pk $bmp "strap_r" @(9.25, 8.25, 3.0) @(9.75, 9.75, 3.5) $PAL_WARM_BRASS "wbrass" -seed 45))
    # Angled brass-heeled wooden pistol grip seated cleanly beneath the carriage
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.25, 4.25, 3.5) @(8.75, 6.75, 5.0) $PAL_CARRIAGE_OK "oak_g" -seed 46 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 6.75, 4.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_cap"    @(7.25, 3.75, 4.25) @(8.75, 4.75, 5.75) $PAL_GOLD_BRASS "gbrass" -seed 47 -rot (Make-Rot "x" -22.5 @(8.0, 4.75, 5.0)) -inflate (-0.012)))

    Save-WeaponModel "bass_cannon" $bmp $elems (Default-WeaponDisplay 0.66 0.60 0.68)
}

Build-CryoFoamCannon
Build-AnchorCannon
Build-SmartLockSwarmPod
Build-TeslaArcWelder
Build-BassCannon

Write-Host "ALL 5 Hero-Tier Tech Weapons (Part A) built & audited with 0 violations!" -ForegroundColor Cyan
