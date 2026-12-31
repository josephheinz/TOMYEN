# ==============================================================================
# Build Script: Weird Ranged & Tech Weapons (Part A) — All 5 3D Models
#   1. cryo_foam_cannon     (Froststeel / Industry)
#   2. anchor_cannon        (Nautical Bronze / Iron)
#   3. smart_lock_swarm_pod (Data Centers / Launchers)
#   4. tesla_arc_welder     (Copper Coil / Industry)
#   5. bass_cannon          (Upgraded Brass Trombone)
#
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, valid numeric
# angles {-45, -22.5, 0, 22.5, 45}, calm rivet-free Mojang Jappa shading.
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

function Default-WeaponDisplay([double]$guiScale = 0.72, [double]$fpScale = 0.65, [double]$tpScale = 0.72) {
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

function Save-WeaponModel([string]$id, $bmp, $elems, $display) {
    $bmp.Save((Join-Path $texDir "$id.png"), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    $m = [ordered]@{
        credit       = "tomyen $id - Mojang Jappa 128x128 3D model (build_tech_weapons_a.ps1)"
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

    $itemDef = [ordered]@{
        model = [ordered]@{
            type  = "minecraft:model"
            model = "tomyen:item/$id"
        }
    }
    Save-Utf8NoBom (Join-Path $itemDir "$id.json") ($itemDef | ConvertTo-Json -Depth 6)
}

# ==============================================================================
# 1. CRYO-FOAM CANNON (Froststeel / Industry)
# ==============================================================================
function Build-CryoFoamCannon {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_FROST_STEEL = @("#3b4c5e", "#566e85", "#7693ad", "#9ebbd4", "#cbe0f2")
    $PAL_FROST_DARK  = @("#24303d", "#354659", "#4a6178", "#65809c", "#88a4bf")
    $PAL_ICE_FOAM    = @("#5fa8bd", "#82cee0", "#ade6f5", "#d4f6ff", "#f2fcff")
    $PAL_CRYO_FLUID  = @("#176d85", "#249db8", "#42d4eb", "#8ef2ff", "#e0ffff")
    $PAL_VALVE_COPP  = @("#5e2c1a", "#8c4427", "#bd6438", "#de8a54", "#f5b682")

    # Custom painter: pressurized cryo-foam tank window (bubbling cyan liquid inside glass + steel straps!)
    $tankSide = New-CustomFace $pk $bmp 12 4 "cryo_tank_side" { param($b,$x,$y,$w,$h)
        $fl = @($PAL_CRYO_FLUID | ForEach-Object { HexColor $_ })
        $st = @($PAL_FROST_STEEL | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($i -eq 0 -or $i -eq ($w - 1) -or $i -eq 5 -or $i -eq 6) {
                    $c = if ($j -eq 0) { $st[4] } elseif ($j -eq ($h - 1)) { $st[0] } else { $st[2] }
                } elseif ($j -eq 0) {
                    $c = if (($i % 3) -eq 1) { $fl[4] } else { $fl[3] }
                } elseif ($j -eq ($h - 1)) {
                    $c = $fl[0]
                } elseif (($i -eq 2 -and $j -eq 1) -or ($i -eq 9 -and $j -eq 2)) {
                    $c = $fl[4] # bubble highlight
                } else {
                    $c = if ($j -eq 1) { $fl[3] } else { $fl[2] }
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }
    $tankTop = New-CustomFace $pk $bmp 4 12 "cryo_tank_top" { param($b,$x,$y,$w,$h)
        $fl = @($PAL_CRYO_FLUID | ForEach-Object { HexColor $_ })
        $st = @($PAL_FROST_STEEL | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                if ($j -eq 0 -or $j -eq ($h - 1) -or $j -eq 5 -or $j -eq 6) {
                    $c = if ($i -eq 0) { $st[4] } elseif ($i -eq ($w - 1)) { $st[0] } else { $st[2] }
                } elseif ($i -eq 1) {
                    $c = $fl[4]
                } elseif ($i -eq 0 -or $i -eq ($w - 1)) {
                    $c = $fl[1]
                } else {
                    $c = $fl[3]
                }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }
    # Custom painter: frosted recessed nozzle bore (8x8)
    $nozzleBore = New-CustomFace $pk $bmp 8 8 "cryo_nozzle_bore" { param($b,$x,$y,$w,$h)
        $ic = @($PAL_ICE_FOAM | ForEach-Object { HexColor $_ })
        $fl = @($PAL_CRYO_FLUID | ForEach-Object { HexColor $_ })
        $deep = HexColor "#132938"
        $cx = 3.5; $cy = 3.5
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 1.6) { $c = $deep }
                elseif ($d -lt 2.4) { $c = $fl[1] }
                elseif ($d -lt 3.0) { $c = $fl[3] }
                else { $c = if ($j -le 1 -or $i -le 1) { $ic[4] } elseif ($j -ge 6 -or $i -ge 6) { $ic[1] } else { $ic[2] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }
    # Custom painter: receiver side with pressure gauge dial (14x6)
    $recvSide = New-CustomFace $pk $bmp 14 6 "cryo_recv_side" { param($b,$x,$y,$w,$h)
        Paint-JappaPlate $b $x $y $w $h $PAL_FROST_STEEL -seed 17 -panelSeam $true
        $dk = HexColor "#24303d"; $wh = HexColor "#edf7fc"; $rd = HexColor "#d94136"
        # Crisp 3x3 circular pressure gauge at x+9..11, y+2..4
        for ($gy = 1; $gy -le 4; $gy++) {
            for ($gx = 9; $gx -le 12; $gx++) {
                $edge = ($gx -eq 9 -or $gx -eq 12 -or $gy -eq 1 -or $gy -eq 4)
                Set-Px $b ($x + $gx) ($y + $gy) $(if ($edge) { $dk } else { $wh })
            }
        }
        Set-Px $b ($x + 11) ($y + 2) $rd # gauge needle!
    }
    # Custom painter: copper valve wheel face (5x5)
    $valveFace = New-CustomFace $pk $bmp 5 5 "cryo_valve_5x5" { param($b,$x,$y,$w,$h)
        $cp = @($PAL_VALVE_COPP | ForEach-Object { HexColor $_ })
        $dk = HexColor "#24303d"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $rim = ($i -eq 0 -or $i -eq 4 -or $j -eq 0 -or $j -eq 4)
                $spoke = ($i -eq 2 -or $j -eq 2)
                if ($rim -and (($i -eq 0 -or $i -eq 4) -and ($j -eq 0 -or $j -eq 4))) { $c = $cp[1] }
                elseif ($rim) { $c = if ($j -eq 0 -or $i -eq 0) { $cp[4] } else { $cp[2] } }
                elseif ($i -eq 2 -and $j -eq 2) { $c = $cp[4] }
                elseif ($spoke) { $c = $cp[3] }
                else { $c = $dk }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Main receiver body
    [void]$elems.Add((Add-Cube $pk $bmp "receiver" @(6.5, 8.5, -1.5) @(9.5, 11.5, 5.5) $PAL_FROST_STEEL "fsteel" -seed 11 -customFaces @{ west = $recvSide; east = $recvSide }))
    # Heavy barrel tube & frosted collar
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_core" @(7.0, 9.0, -4.5) @(9.0, 11.0, -1.5) $PAL_FROST_DARK "fdark" -seed 12))
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_ring" @(6.5, 8.5, -3.0) @(9.5, 11.5, -2.0) $PAL_FROST_STEEL "fsteel" -seed 13))
    # Flared frosted icy-cyan nozzle bell (octagonal stepped cone!)
    [void]$elems.Add((Add-Cube $pk $bmp "nozzle_mid" @(6.5, 8.5, -5.5) @(9.5, 11.5, -4.5) $PAL_ICE_FOAM "icefoam" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "nozzle_bell" @(6.0, 8.0, -7.0) @(10.0, 12.0, -5.5) $PAL_ICE_FOAM "icefoam" -seed 15 -light 8 -customFaces @{ north = $nozzleBore }))
    [void]$elems.Add((Add-Cube $pk $bmp "nozzle_oct" @(6.5, 8.5, -6.5) @(9.5, 11.5, -5.5) $PAL_ICE_FOAM "icefoam_oct" -seed 16 -rot (Make-Rot "z" 45 @(8.0, 10.0, -6.0)) -inflate (-0.01) -skipFaces @("north","south")))

    # Twin pressurized top cryo-foam tanks (left & right!)
    [void]$elems.Add((Add-Cube $pk $bmp "tank_l" @(5.5, 11.5, -1.0) @(7.5, 13.5, 5.0) $PAL_CRYO_FLUID "ctank" -seed 20 -light 11 -customFaces @{ west = $tankSide; east = $tankSide; up = $tankTop }))
    [void]$elems.Add((Add-Cube $pk $bmp "tank_r" @(8.5, 11.5, -1.0) @(10.5, 13.5, 5.0) $PAL_CRYO_FLUID "ctank" -seed 21 -light 11 -customFaces @{ west = $tankSide; east = $tankSide; up = $tankTop }))
    [void]$elems.Add((Add-Cube $pk $bmp "tank_cap_fl" @(6.0, 12.0, -1.5) @(7.0, 13.0, -1.0) $PAL_FROST_STEEL "fsteel" -seed 22))
    [void]$elems.Add((Add-Cube $pk $bmp "tank_cap_fr" @(9.0, 12.0, -1.5) @(10.0, 13.0, -1.0) $PAL_FROST_STEEL "fsteel" -seed 23))
    [void]$elems.Add((Add-Cube $pk $bmp "tank_pipe_l" @(6.0, 10.5, -2.5) @(7.0, 12.0, -1.5) $PAL_FROST_DARK "fdark" -seed 24 -rot (Make-Rot "x" 22.5 @(6.5, 11.5, -1.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tank_pipe_r" @(9.0, 10.5, -2.5) @(10.0, 12.0, -1.5) $PAL_FROST_DARK "fdark" -seed 25 -rot (Make-Rot "x" 22.5 @(9.5, 11.5, -1.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tank_bridge" @(7.5, 12.0, 1.5) @(8.5, 13.0, 2.5) $PAL_FROST_STEEL "fsteel" -seed 26))

    # Side burnished copper hand-wheel valves!
    [void]$elems.Add((Add-Cube $pk $bmp "valve_l" @(6.0, 8.75, 0.75) @(6.5, 11.25, 3.25) $PAL_VALVE_COPP "vcopp" -seed 30 -rot (Make-Rot "x" 45 @(6.25, 10.0, 2.0)) -inflate (-0.008) -customFaces @{ west = $valveFace; east = $valveFace }))
    [void]$elems.Add((Add-Cube $pk $bmp "valve_r" @(9.5, 8.75, 0.75) @(10.0, 11.25, 3.25) $PAL_VALVE_COPP "vcopp" -seed 31 -rot (Make-Rot "x" 45 @(9.75, 10.0, 2.0)) -inflate (-0.008) -customFaces @{ west = $valveFace; east = $valveFace }))

    # Under-barrel frost canister & forward bipod/grip
    [void]$elems.Add((Add-Cube $pk $bmp "under_tank" @(7.0, 6.5, -1.5) @(9.0, 8.5, 2.0) $PAL_ICE_FOAM "ice_under" -seed 34 -light 6 -aoTop $true))
    [void]$elems.Add((Add-Cube $pk $bmp "foregrip" @(7.5, 5.5, -3.5) @(8.5, 9.0, -2.5) $PAL_FROST_STEEL "fsteel" -seed 35))
    [void]$elems.Add((Add-Cube $pk $bmp "foregrip_foot" @(7.0, 5.0, -4.0) @(9.0, 5.5, -2.0) $PAL_ICE_FOAM "icefoam" -seed 36))

    # Trigger guard, copper trigger, angled pistol grip, and frosted frame buttstock
    [void]$elems.Add((Add-Cube $pk $bmp "guard_bot" @(7.5, 6.5, 2.0) @(8.5, 7.0, 4.5) $PAL_FROST_DARK "fdark" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "trigger" @(7.5, 7.25, 3.0) @(8.5, 8.5, 3.5) $PAL_VALVE_COPP "vcopp" -seed 41 -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 3.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.0, 5.0, 4.0) @(9.0, 8.5, 5.5) $PAL_FROST_DARK "fdark" -seed 42 -rot (Make-Rot "x" -22.5 @(8.0, 8.5, 4.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_strut" @(7.0, 9.5, 5.5) @(9.0, 11.0, 8.0) $PAL_FROST_STEEL "fsteel" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_pad" @(6.5, 7.5, 8.0) @(9.5, 11.5, 9.0) $PAL_ICE_FOAM "icefoam" -seed 44))

    Save-WeaponModel "cryo_foam_cannon" $bmp $elems (Default-WeaponDisplay 0.68 0.62 0.70)
}

# ==============================================================================
# 2. ANCHOR CANNON (Nautical Bronze / Iron)
# ==============================================================================
function Build-AnchorCannon {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_NAVAL_IRON  = @("#20242b", "#313742", "#464f5e", "#616c7d", "#818ea3")
    $PAL_BRONZE_WEAR = @("#3d2d20", "#5e4632", "#826346", "#a8835e", "#cca67e")
    $PAL_RUST_BRONZE = @("#472b1d", "#6e422c", "#965c3e", "#bd7b57", "#de9f78")
    $PAL_SHIP_OAK    = @("#382313", "#57381f", "#784f2c", "#99683e", "#ba8657")
    $PAL_ANCHOR_EDGE = @("#38404d", "#556070", "#778496", "#9eadbf", "#c9d7e6")

    # Custom painter: cannon muzzle bore (7x7)
    $muzzleFace = New-CustomFace $pk $bmp 7 7 "anchor_muzzle_7x7" { param($b,$x,$y,$w,$h)
        $ir = @($PAL_NAVAL_IRON | ForEach-Object { HexColor $_ })
        $br = @($PAL_BRONZE_WEAR | ForEach-Object { HexColor $_ })
        $bore = HexColor "#101217"
        $cx = 3.0; $cy = 3.0
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 1.7) { $c = $bore }
                elseif ($d -lt 2.5) { $c = $ir[1] }
                else { $c = if ($j -le 1 -or $i -le 1) { $br[3] } elseif ($j -ge 5 -or $i -ge 5) { $br[0] } else { $br[2] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }
    # Custom painter: chain-wound winch drum (6x6)
    $winchDrum = New-CustomFace $pk $bmp 6 6 "winch_drum_6x6" { param($b,$x,$y,$w,$h)
        $br = @($PAL_BRONZE_WEAR | ForEach-Object { HexColor $_ })
        $ir = @($PAL_NAVAL_IRON | ForEach-Object { HexColor $_ })
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $rim = ($i -eq 0 -or $i -eq 5 -or $j -eq 0 -or $j -eq 5)
                if ($rim) { $c = if ($j -eq 0 -or $i -eq 0) { $br[3] } else { $br[1] } }
                elseif ($i -in @(2, 3) -and $j -in @(2, 3)) { $c = $ir[4] }
                else { $c = $br[2] }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Heavy weathered iron-bronze octagonal cannon barrel
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_main" @(6.5, 8.5, -2.5) @(9.5, 11.5, 5.5) $PAL_NAVAL_IRON "niron" -seed 11 -verdigris $true))
    [void]$elems.Add((Add-Cube $pk $bmp "barrel_oct" @(7.0, 9.0, -2.0) @(9.0, 11.0, 5.0) $PAL_BRONZE_WEAR "bwear" -seed 12 -rot (Make-Rot "z" 45 @(8.0, 10.0, 1.5)) -inflate (-0.012) -skipFaces @("north","south")))
    # Flared bronze muzzle ring + 3 heavy iron reinforcement bands
    [void]$elems.Add((Add-Cube $pk $bmp "muzzle_ring" @(6.25, 8.25, -3.5) @(9.75, 11.75, -2.0) $PAL_BRONZE_WEAR "bwear" -seed 13 -customFaces @{ north = $muzzleFace }))
    [void]$elems.Add((Add-Cube $pk $bmp "band_1" @(6.25, 8.25, -0.5) @(9.75, 11.75, 0.5) $PAL_NAVAL_IRON "niron_b" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "band_2" @(6.25, 8.25, 2.0) @(9.75, 11.75, 3.0) $PAL_NAVAL_IRON "niron_b" -seed 15))
    [void]$elems.Add((Add-Cube $pk $bmp "band_3" @(6.25, 8.25, 4.5) @(9.75, 11.75, 5.5) $PAL_BRONZE_WEAR "bwear" -seed 16))
    # Top iron sight post
    [void]$elems.Add((Add-Cube $pk $bmp "rear_sight" @(7.75, 11.5, 4.5) @(8.25, 12.5, 5.0) $PAL_NAVAL_IRON "niron" -seed 17))

    # MASSIVE protruding barbed iron ship-anchor harpoon! (Classic crisp 2-fluke naval anchor silhouette!)
    [void]$elems.Add((Add-Cube $pk $bmp "anchor_shank" @(7.5, 9.5, -8.5) @(8.5, 10.5, -3.0) $PAL_RUST_BRONZE "rbronze" -seed 20))
    [void]$elems.Add((Add-Cube $pk $bmp "anchor_tip" @(7.25, 9.25, -10.0) @(8.75, 10.75, -8.0) $PAL_ANCHOR_EDGE "aedge" -seed 21 -rot (Make-Rot "z" 45 @(8.0, 10.0, -9.0)) -inflate (-0.008)))
    # Swept-back curved left & right barbed ship-anchor flukes!
    [void]$elems.Add((Add-Cube $pk $bmp "fluke_l1" @(4.5, 9.5, -8.5) @(8.0, 10.5, -7.5) $PAL_ANCHOR_EDGE "aedge" -seed 22 -rot (Make-Rot "y" 45 @(8.0, 10.0, -8.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "fluke_r1" @(8.0, 9.5, -8.5) @(11.5, 10.5, -7.5) $PAL_ANCHOR_EDGE "aedge" -seed 23 -rot (Make-Rot "y" -45 @(8.0, 10.0, -8.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "fluke_barb_l" @(4.25, 9.25, -6.5) @(5.75, 10.75, -5.0) $PAL_ANCHOR_EDGE "aedge" -seed 24 -rot (Make-Rot "y" 22.5 @(5.5, 10.0, -5.75)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "fluke_barb_r" @(10.25, 9.25, -6.5) @(11.75, 10.75, -5.0) $PAL_ANCHOR_EDGE "aedge" -seed 25 -rot (Make-Rot "y" -22.5 @(10.5, 10.0, -5.75)) -inflate (-0.008)))
    # Crossbar stock behind the anchor collar
    [void]$elems.Add((Add-Cube $pk $bmp "anchor_stock" @(7.5, 8.25, -5.0) @(8.5, 11.75, -4.5) $PAL_NAVAL_IRON "niron" -seed 26))

    # Weathered ship-oak wooden carriage & naval rifle buttstock
    [void]$elems.Add((Add-Cube $pk $bmp "wood_carriage" @(6.5, 6.5, 0.5) @(9.5, 8.5, 6.0) $PAL_SHIP_OAK "soak" -seed 30 -woodGrain $true -aoTop $true))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_neck" @(7.0, 7.5, 5.5) @(9.0, 9.5, 7.5) $PAL_SHIP_OAK "soak" -seed 31 -woodGrain $true))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_butt" @(7.0, 6.5, 7.5) @(9.0, 10.0, 9.5) $PAL_SHIP_OAK "soak" -seed 32 -woodGrain $true))
    [void]$elems.Add((Add-Cube $pk $bmp "stock_plate" @(7.0, 6.5, 9.5) @(9.0, 10.0, 10.0) $PAL_BRONZE_WEAR "bwear" -seed 33))
    [void]$elems.Add((Add-Cube $pk $bmp "pistol_grip" @(7.25, 4.5, 4.0) @(8.75, 7.0, 5.5) $PAL_SHIP_OAK "soak" -seed 34 -woodGrain $true -rot (Make-Rot "x" -22.5 @(8.0, 7.0, 4.75)) -inflate (-0.008)))

    # Side-mounted nautical bronze chain winch drum & hand crank (right flank)
    [void]$elems.Add((Add-Cube $pk $bmp "winch_spool" @(9.5, 5.5, 1.0) @(11.5, 8.5, 4.0) $PAL_BRONZE_WEAR "winch" -seed 40 -customFaces @{ east = $winchDrum; west = $winchDrum }))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_chain_wrap" @(9.75, 6.0, 1.5) @(11.25, 8.0, 3.5) $PAL_NAVAL_IRON "niron" -seed 41 -inflate 0.0))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_crank_arm" @(11.5, 6.5, 2.0) @(12.0, 7.5, 4.5) $PAL_RUST_BRONZE "rbronze" -seed 42 -rot (Make-Rot "x" 22.5 @(11.75, 7.0, 2.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_crank_knob" @(11.5, 5.5, 4.0) @(13.0, 6.5, 4.5) $PAL_SHIP_OAK "soak" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "winch_lever" @(10.0, 8.5, 2.5) @(10.5, 10.5, 3.0) $PAL_NAVAL_IRON "niron" -seed 44 -rot (Make-Rot "x" 22.5 @(10.25, 8.5, 2.75)) -inflate (-0.008)))

    # Hanging iron chain slung underneath from winch to front barrel ring!
    [void]$elems.Add((Add-Cube $pk $bmp "chain_front" @(7.5, 6.5, -2.5) @(8.5, 8.5, -1.5) $PAL_NAVAL_IRON "niron" -seed 50 -rot (Make-Rot "x" 22.5 @(8.0, 8.5, -2.0)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "chain_sag1" @(7.5, 5.5, -1.5) @(8.5, 6.5, 0.5) $PAL_ANCHOR_EDGE "aedge" -seed 51 -rot (Make-Rot "x" 22.5 @(8.0, 6.0, -0.5)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "chain_sag2" @(8.0, 5.0, 0.0) @(9.5, 6.0, 2.0) $PAL_NAVAL_IRON "niron" -seed 52 -rot (Make-Rot "x" -22.5 @(8.75, 5.5, 1.0)) -inflate (-0.008)))

    Save-WeaponModel "anchor_cannon" $bmp $elems (Default-WeaponDisplay 0.65 0.60 0.68)
}

# ==============================================================================
# 3. SMART-LOCK SWARM POD (Data Centers / Launchers)
# ==============================================================================
function Build-SmartLockSwarmPod {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_TACT_SLATE  = @("#1f242e", "#2f3645", "#434d61", "#5c6880", "#7c8aa6")
    $PAL_TACT_DARK   = @("#13171f", "#1e232e", "#2b3240", "#3d4659", "#546078")
    $PAL_MISSILE_WHT = @("#7a8594", "#a3aebd", "#cdd6e3", "#e8eef7", "#ffffff")
    $PAL_WARHEAD_RED = @("#691418", "#9e1e23", "#d42c2c", "#f25549", "#ff9685")

    # Custom painter: glowing cyan tactical crosshair radar screen (8x5)
    $radarScreen = New-CustomFace $pk $bmp 8 5 "swarm_radar_8x5" { param($b,$x,$y,$w,$h)
        Paint-Screen $b $x $y $w $h -bgDark "#0a1c24" -bgMid "#10313d" -sheen "#1e4f61" -glowMid "#26c4d4" -glowHi "#9cfaff" -scanlines $false
        $gl = HexColor "#6ef5ff"; $hi = HexColor "#e0ffff"; $rd = HexColor "#ff5247"
        # Crosshair reticle lines
        Set-Px $b ($x + 3) ($y + 2) $hi; Set-Px $b ($x + 4) ($y + 2) $hi
        Set-Px $b ($x + 2) ($y + 2) $gl; Set-Px $b ($x + 5) ($y + 2) $gl
        Set-Px $b ($x + 3) ($y + 1) $gl; Set-Px $b ($x + 4) ($y + 3) $gl
        # Target lock pip
        Set-Px $b ($x + 6) ($y + 1) $rd
    }
    # Custom painter: recessed 3x3 missile bay backing face (10x10)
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
    # Custom painter: rear thruster exhaust vents (10x10)
    $rearVent = New-CustomFace $pk $bmp 10 10 "swarm_rear_10x10" { param($b,$x,$y,$w,$h)
        Paint-Vents $b $x $y $w $h $PAL_TACT_DARK -horizontal $true
        $gl = HexColor "#26c4d4"
        Set-Px $b ($x + 2) ($y + 2) $gl; Set-Px $b ($x + 7) ($y + 2) $gl
    }

    # Main boxy gunmetal missile pod hull
    [void]$elems.Add((Add-Cube $pk $bmp "pod_body" @(5.5, 7.5, -4.5) @(10.5, 12.5, 5.0) $PAL_TACT_SLATE "tslate" -seed 11 -panelSeam $true -customFaces @{ north = $bayFace }))
    # Armored front bezel collar framing the 3x3 missile cells
    [void]$elems.Add((Add-Cube $pk $bmp "bezel_top" @(5.0, 12.0, -5.0) @(11.0, 13.0, -3.5) $PAL_TACT_DARK "tdark" -seed 12))
    [void]$elems.Add((Add-Cube $pk $bmp "bezel_bot" @(5.0, 7.0, -5.0) @(11.0, 8.0, -3.5) $PAL_TACT_DARK "tdark" -seed 13))
    [void]$elems.Add((Add-Cube $pk $bmp "bezel_l" @(5.0, 8.0, -5.0) @(5.5, 12.0, -3.5) $PAL_TACT_DARK "tdark" -seed 14))
    [void]$elems.Add((Add-Cube $pk $bmp "bezel_r" @(10.5, 8.0, -5.0) @(11.0, 12.0, -3.5) $PAL_TACT_DARK "tdark" -seed 15))

    # 3x3 array of 9 protruding micro-missiles (white tubes + red warhead tips!)
    $xs = @(6.0, 7.5, 9.0)
    $ys = @(8.0, 9.5, 11.0)
    $mIdx = 0
    foreach ($mx in $xs) {
        foreach ($my in $ys) {
            $mIdx++
            $mx2 = $mx + 1.0; $my2 = $my + 1.0
            [void]$elems.Add((Add-Cube $pk $bmp "m_body_$mIdx" @($mx, $my, -5.5) @($mx2, $my2, -4.5) $PAL_MISSILE_WHT "mwht" -seed 20 -softBevel $false))
            [void]$elems.Add((Add-Cube $pk $bmp "m_tip_$mIdx" @($mx, $my, -6.0) @($mx2, $my2, -5.5) $PAL_WARHEAD_RED "mred" -seed 21 -softBevel $false))
        }
    }

    # Glowing cyan tactical radar HUD targeting screens on BOTH flanks!
    [void]$elems.Add((Add-Cube $pk $bmp "hud_frame_l" @(5.0, 8.5, -2.0) @(5.5, 11.5, 2.5) $PAL_TACT_DARK "tdark" -seed 30))
    [void]$elems.Add((Add-Cube $pk $bmp "hud_frame_r" @(10.5, 8.5, -2.0) @(11.0, 11.5, 2.5) $PAL_TACT_DARK "tdark" -seed 31))
    [void]$elems.Add((Add-Cube $pk $bmp "hud_screen_l" @(4.75, 8.75, -1.75) @(5.25, 11.25, 2.25) $PAL_TACT_DARK "hud" -seed 32 -light 13 -onlyFaces @("west") -customFaces @{ west = $radarScreen }))
    [void]$elems.Add((Add-Cube $pk $bmp "hud_screen_r" @(10.75, 8.75, -1.75) @(11.25, 11.25, 2.25) $PAL_TACT_DARK "hud" -seed 33 -light 13 -onlyFaces @("east") -customFaces @{ east = $radarScreen }))

    # Rear stepped exhaust thruster housing
    [void]$elems.Add((Add-Cube $pk $bmp "rear_neck" @(6.0, 8.0, 5.0) @(10.0, 12.0, 7.5) $PAL_TACT_SLATE "tslate" -seed 35))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_cap" @(5.5, 7.5, 7.5) @(10.5, 12.5, 9.0) $PAL_TACT_DARK "tdark" -seed 36 -customFaces @{ south = $rearVent }))

    # Top carry handle arch + front comms antenna
    [void]$elems.Add((Add-Cube $pk $bmp "handle_f" @(7.5, 12.5, -0.5) @(8.5, 13.5, 0.5) $PAL_TACT_DARK "tdark" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_b" @(7.5, 12.5, 3.0) @(8.5, 13.5, 4.0) $PAL_TACT_DARK "tdark" -seed 41))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_bar" @(7.5, 13.5, -0.5) @(8.5, 14.0, 4.0) $PAL_TACT_SLATE "tslate" -seed 42))
    [void]$elems.Add((Add-Cube $pk $bmp "antenna_base" @(6.0, 12.5, -3.5) @(7.0, 13.0, -2.5) $PAL_TACT_DARK "tdark" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "antenna_mast" @(6.25, 13.0, -3.25) @(6.75, 15.5, -2.75) $PAL_TACT_SLATE "tslate" -seed 44))

    # Tactical vertical foregrip + trigger guard + angled rear pistol grip
    [void]$elems.Add((Add-Cube $pk $bmp "foregrip" @(7.5, 4.5, -3.0) @(8.5, 7.5, -2.0) $PAL_TACT_DARK "tdark" -seed 46))
    [void]$elems.Add((Add-Cube $pk $bmp "guard" @(7.5, 6.0, 0.0) @(8.5, 7.5, 2.5) $PAL_TACT_DARK "tdark" -seed 47))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_grip" @(7.25, 4.0, 2.0) @(8.75, 7.5, 3.5) $PAL_TACT_DARK "tdark" -seed 48 -rot (Make-Rot "x" -22.5 @(8.0, 7.5, 2.75)) -inflate (-0.008)))

    Save-WeaponModel "smart_lock_swarm_pod" $bmp $elems (Default-WeaponDisplay 0.68 0.62 0.70)
}

# ==============================================================================
# 4. TESLA ARC WELDER (Copper Coil / Industry)
# ==============================================================================
function Build-TeslaArcWelder {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_IND_COPPER  = @("#5c2916", "#8c4324", "#bd6136", "#de8752", "#f5b582")
    $PAL_IND_IRON    = @("#1f232b", "#2f3540", "#444c5c", "#5e687d", "#7d89a1")
    $PAL_ARC_CYAN    = @("#186a87", "#2aa3c9", "#54deff", "#a8f7ff", "#f0ffff")
    $PAL_PORCELAIN   = @("#6d7b8c", "#95a5b8", "#c2d0e0", "#e3edf7", "#ffffff")

    # Custom painter: glowing capacitor charge bar meter (8x5)
    $capMeter = New-CustomFace $pk $bmp 8 5 "tesla_cap_8x5" { param($b,$x,$y,$w,$h)
        $dk = HexColor "#151a22"; $gl = HexColor "#4ce0ff"; $hi = HexColor "#d9ffff"
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $rim = ($i -eq 0 -or $i -eq 7 -or $j -eq 0 -or $j -eq 4)
                if ($rim) { $c = $dk }
                elseif ($i -in @(1, 3, 5)) { $c = if ($j -eq 1) { $hi } else { $gl } }
                else { $c = $dk }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Boxy industrial copper rear generator housing
    [void]$elems.Add((Add-Cube $pk $bmp "housing_main" @(6.0, 8.0, 1.0) @(10.0, 12.0, 6.5) $PAL_IND_COPPER "icopp" -seed 11 -panelSeam $true))
    [void]$elems.Add((Add-Cube $pk $bmp "housing_trim_f" @(6.0, 8.0, 0.5) @(10.0, 12.0, 1.0) $PAL_IND_IRON "iiron" -seed 12))
    [void]$elems.Add((Add-Cube $pk $bmp "housing_butt" @(6.5, 8.5, 6.5) @(9.5, 11.5, 7.5) $PAL_IND_IRON "iiron" -seed 13))
    [void]$elems.Add((Add-Cube $pk $bmp "housing_butt_cap" @(6.5, 8.0, 7.5) @(9.5, 12.0, 8.5) $PAL_IND_COPPER "icopp" -seed 14))

    # Recessed side capacitor charge meters (glowing blue-white vertical bars!)
    [void]$elems.Add((Add-Cube $pk $bmp "cap_box_l" @(5.5, 8.75, 1.75) @(6.0, 11.25, 5.75) $PAL_IND_IRON "iiron" -seed 15 -light 13 -customFaces @{ west = $capMeter }))
    [void]$elems.Add((Add-Cube $pk $bmp "cap_box_r" @(10.0, 8.75, 1.75) @(10.5, 11.25, 5.75) $PAL_IND_IRON "iiron" -seed 16 -light 13 -customFaces @{ east = $capMeter }))

    # Top industrial carry handle + glowing braided power cable arch
    [void]$elems.Add((Add-Cube $pk $bmp "handle_f" @(7.5, 12.0, 1.5) @(8.5, 13.0, 2.5) $PAL_IND_IRON "iiron" -seed 18))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_b" @(7.5, 12.0, 4.5) @(8.5, 13.0, 5.5) $PAL_IND_IRON "iiron" -seed 19))
    [void]$elems.Add((Add-Cube $pk $bmp "handle_top" @(7.5, 13.0, 1.5) @(8.5, 13.5, 5.5) $PAL_IND_IRON "iiron" -seed 20))
    [void]$elems.Add((Add-Cube $pk $bmp "power_cable" @(7.5, 11.5, -0.5) @(8.5, 12.5, 1.5) $PAL_ARC_CYAN "acyan" -seed 21 -light 12 -rot (Make-Rot "x" -22.5 @(8.0, 12.0, 0.5)) -inflate (-0.008)))

    # Transition collar + central glowing plasma core rod
    [void]$elems.Add((Add-Cube $pk $bmp "collar" @(6.5, 8.5, -0.5) @(9.5, 11.5, 0.5) $PAL_IND_IRON "iiron" -seed 22))
    [void]$elems.Add((Add-Cube $pk $bmp "core_rod" @(7.5, 9.5, -6.5) @(8.5, 10.5, -0.5) $PAL_ARC_CYAN "acyan" -seed 23 -light 15))

    # 3 spaced industrial copper induction coil rings encircling the plasma core!
    $ringZs = @(-1.5, -3.5, -5.5)
    $rIdx = 0
    foreach ($rz in $ringZs) {
        $rIdx++
        $rz0 = $rz - 0.25; $rz1 = $rz + 0.25
        $rg0 = $rz - 0.5;  $rg1 = $rz + 0.5
        # Crisp open-spaced copper induction ring around glowing core (x=6.25..9.75, y=8.25..11.75)
        [void]$elems.Add((Add-Cube $pk $bmp "ring_${rIdx}_t" @(6.25, 11.25, $rz0) @(9.75, 11.75, $rz1) $PAL_IND_COPPER "icopp_r" -seed 30))
        [void]$elems.Add((Add-Cube $pk $bmp "ring_${rIdx}_b" @(6.25, 8.25,  $rz0) @(9.75, 8.75,  $rz1) $PAL_IND_COPPER "icopp_r" -seed 31))
        [void]$elems.Add((Add-Cube $pk $bmp "ring_${rIdx}_l" @(6.25, 8.75,  $rz0) @(6.75, 11.25, $rz1) $PAL_IND_COPPER "icopp_r" -seed 32))
        [void]$elems.Add((Add-Cube $pk $bmp "ring_${rIdx}_r" @(9.25, 8.75,  $rz0) @(9.75, 11.25, $rz1) $PAL_IND_COPPER "icopp_r" -seed 33))
        # Glowing cyan arc inner sleeve visible between rings!
        [void]$elems.Add((Add-Cube $pk $bmp "ring_${rIdx}_glow" @(7.0, 9.0, $rg0) @(9.0, 11.0, $rg1) $PAL_ARC_CYAN "acyan_r" -seed 34 -light 13 -rot (Make-Rot "z" 45 @(8.0, 10.0, $rz)) -inflate (-0.012)))
    }

    # Forked front copper arc-welder electrode prongs + seamlessly attached glowing ceramic tips!
    $rotL = Make-Rot "y" 22.5 @(7.0, 10.0, -5.5)
    $rotR = Make-Rot "y" -22.5 @(9.0, 10.0, -5.5)
    $rotT = Make-Rot "x" -22.5 @(8.0, 11.0, -5.5)
    [void]$elems.Add((Add-Cube $pk $bmp "prong_l" @(6.5, 9.5, -8.5) @(7.0, 10.5, -5.5) $PAL_IND_COPPER "icopp" -seed 40 -rot $rotL -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "prong_r" @(9.0, 9.5, -8.5) @(9.5, 10.5, -5.5) $PAL_IND_COPPER "icopp" -seed 41 -rot $rotR -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "prong_t" @(7.5, 11.0, -8.5) @(8.5, 11.5, -5.5) $PAL_IND_COPPER "icopp" -seed 42 -rot $rotT -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "tip_l" @(6.25, 9.5, -9.5) @(7.25, 10.5, -8.5) $PAL_PORCELAIN "porc" -seed 43 -light 15 -rot $rotL -inflate (-0.006)))
    [void]$elems.Add((Add-Cube $pk $bmp "tip_r" @(8.75, 9.5, -9.5) @(9.75, 10.5, -8.5) $PAL_PORCELAIN "porc" -seed 44 -light 15 -rot $rotR -inflate (-0.006)))
    [void]$elems.Add((Add-Cube $pk $bmp "tip_t" @(7.5, 10.75, -9.5) @(8.5, 11.75, -8.5) $PAL_PORCELAIN "porc" -seed 45 -light 15 -rot $rotT -inflate (-0.006)))

    # Angled foregrip + trigger guard + copper-heeled rear pistol grip
    [void]$elems.Add((Add-Cube $pk $bmp "foregrip" @(7.25, 5.0, 0.5) @(8.75, 8.0, 2.0) $PAL_IND_IRON "iiron" -seed 50 -rot (Make-Rot "x" 22.5 @(8.0, 8.0, 1.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "guard" @(7.5, 6.5, 2.0) @(8.5, 7.0, 4.5) $PAL_IND_IRON "iiron" -seed 51))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_grip" @(7.25, 4.5, 4.5) @(8.75, 8.0, 6.0) $PAL_IND_IRON "iiron" -seed 52 -rot (Make-Rot "x" -22.5 @(8.0, 8.0, 5.25)) -inflate (-0.008)))
    [void]$elems.Add((Add-Cube $pk $bmp "grip_heel" @(7.0, 4.0, 5.5) @(9.0, 5.0, 7.0) $PAL_IND_COPPER "icopp" -seed 53 -rot (Make-Rot "x" -22.5 @(8.0, 5.0, 6.0)) -inflate (-0.012)))

    Save-WeaponModel "tesla_arc_welder" $bmp $elems (Default-WeaponDisplay 0.65 0.60 0.68)
}

# ==============================================================================
# 5. BASS CANNON (Upgraded Brass Trombone)
# ==============================================================================
function Build-BassCannon {
    $pk = New-Packer 128 128; $bmp = New-Atlas 128 128
    $elems = New-Object System.Collections.ArrayList

    $PAL_GOLD_BRASS  = @("#6e4b12", "#a3741d", "#d49f2c", "#f2c84b", "#fff099")
    $PAL_WARM_BRASS  = @("#593a0e", "#875c18", "#b88225", "#deb03c", "#fae078")
    $PAL_PEARL_KEY   = @("#9e947e", "#c7bda4", "#e6dec8", "#f7f3e6", "#ffffff")
    $PAL_SONIC_CYAN  = @("#186a87", "#2aa3c9", "#54deff", "#a8f7ff", "#f0ffff")

    # Custom painter: huge golden brass resonance bell throat cavity (10x10)
    $bellCavity = New-CustomFace $pk $bmp 10 10 "bass_cavity_10x10" { param($b,$x,$y,$w,$h)
        $br = @($PAL_GOLD_BRASS | ForEach-Object { HexColor $_ })
        $dk1 = HexColor "#261806"; $dk2 = HexColor "#422a0a"
        $cx = 4.5; $cy = 4.5
        for ($j = 0; $j -lt $h; $j++) {
            for ($i = 0; $i -lt $w; $i++) {
                $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
                if ($d -lt 1.8) { $c = $dk1 }
                elseif ($d -lt 2.8) { $c = $dk2 }
                elseif ($d -lt 3.8) { $c = $br[0] }
                elseif ($d -lt 4.6) { $c = if ($j -lt $cy) { $br[3] } else { $br[1] } }
                else { $c = if ($j -le 1 -or $i -le 1) { $br[4] } else { $br[2] } }
                Set-Px $b ($x + $i) ($y + $j) $c
            }
        }
    }

    # Massive flared golden brass horn bell (hollow outer lip frame + deep recessed acoustic cavity!)
    # Outer lip rim at z = -7.5..-6.0 (6.5 x 6.5 frame surrounding hollow cavity!)
    [void]$elems.Add((Add-Cube $pk $bmp "bell_rim_t" @(4.75, 12.25, -7.5) @(11.25, 13.25, -6.0) $PAL_GOLD_BRASS "gbrass" -seed 11))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_rim_b" @(4.75, 6.75,  -7.5) @(11.25, 7.75,  -6.0) $PAL_GOLD_BRASS "gbrass" -seed 12))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_rim_l" @(4.75, 7.75,  -7.5) @(5.75,  12.25, -6.0) $PAL_GOLD_BRASS "gbrass" -seed 13))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_rim_r" @(10.25, 7.75, -7.5) @(11.25, 12.25, -6.0) $PAL_GOLD_BRASS "gbrass" -seed 14))
    # Recessed inner acoustic cone & throat steps
    [void]$elems.Add((Add-Cube $pk $bmp "bell_inner" @(5.5, 7.5, -6.5) @(10.5, 12.5, -5.0) $PAL_GOLD_BRASS "gbrass_in" -seed 15 -customFaces @{ north = $bellCavity }))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_mid"   @(6.0, 8.0, -5.0) @(10.0, 12.0, -3.5) $PAL_GOLD_BRASS "gbrass" -seed 16))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_mid_o" @(6.5, 8.5, -4.5) @(9.5, 11.5, -3.5) $PAL_WARM_BRASS "wbrass" -seed 17 -rot (Make-Rot "z" 45 @(8.0, 10.0, -4.0)) -inflate (-0.012) -skipFaces @("north","south")))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_neck"  @(6.75, 8.75, -3.5) @(9.25, 11.25, -2.0) $PAL_GOLD_BRASS "gbrass" -seed 18))
    # Recessed gleaming golden brass inner acoustic flare step!
    [void]$elems.Add((Add-Cube $pk $bmp "bell_bevel_t" @(5.75, 11.75, -7.0) @(10.25, 12.25, -6.0) $PAL_WARM_BRASS "wbrass" -seed 19))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_bevel_b" @(5.75, 7.75,  -7.0) @(10.25, 8.25,  -6.0) $PAL_WARM_BRASS "wbrass" -seed 20))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_bevel_l" @(5.75, 8.25,  -7.0) @(6.25,  11.75, -6.0) $PAL_WARM_BRASS "wbrass" -seed 21))
    [void]$elems.Add((Add-Cube $pk $bmp "bell_bevel_r" @(9.75, 8.25,  -7.0) @(10.25, 11.75, -6.0) $PAL_WARM_BRASS "wbrass" -seed 22))

    # Main gleaming brass resonance body tube
    [void]$elems.Add((Add-Cube $pk $bmp "main_tube" @(7.0, 9.0, -2.0) @(9.0, 11.0, 5.5) $PAL_GOLD_BRASS "gbrass" -seed 22))
    [void]$elems.Add((Add-Cube $pk $bmp "tube_ring1" @(6.75, 8.75, -0.5) @(9.25, 11.25, 0.0) $PAL_WARM_BRASS "wbrass" -seed 23))
    [void]$elems.Add((Add-Cube $pk $bmp "tube_ring2" @(6.75, 8.75, 3.5) @(9.25, 11.25, 4.0) $PAL_WARM_BRASS "wbrass" -seed 24))

    # 3 iconic vertical brass trumpet piston valves + ivory pearl buttons on top!
    foreach ($vz in @(-0.5, 1.0, 2.5)) {
        $vz1 = $vz + 1.0; $vs0 = $vz + 0.25; $vs1 = $vz + 0.75
        [void]$elems.Add((Add-Cube $pk $bmp "valve_cyl_$vz" @(7.5, 11.0, $vz) @(8.5, 13.0, $vz1) $PAL_WARM_BRASS "wbrass_v" -seed 30))
        [void]$elems.Add((Add-Cube $pk $bmp "valve_stem_$vz" @(7.75, 13.0, $vs0) @(8.25, 13.5, $vs1) $PAL_GOLD_BRASS "gbrass" -seed 31))
        [void]$elems.Add((Add-Cube $pk $bmp "valve_cap_$vz" @(7.5, 13.5, $vz) @(8.5, 14.0, $vz1) $PAL_PEARL_KEY "pearl" -seed 32))
    }

    # Iconic coiled brass tubing loops underneath (matches Panel 3's signature brass horn coils!)
    [void]$elems.Add((Add-Cube $pk $bmp "coil_drop_f" @(7.5, 6.5, -1.5) @(8.5, 9.0, -0.5) $PAL_WARM_BRASS "wbrass" -seed 40))
    [void]$elems.Add((Add-Cube $pk $bmp "coil_bot_outer" @(7.5, 5.5, -1.0) @(8.5, 6.5, 4.5) $PAL_GOLD_BRASS "gbrass" -seed 41))
    [void]$elems.Add((Add-Cube $pk $bmp "coil_drop_b" @(7.5, 6.5, 4.0) @(8.5, 9.0, 5.0) $PAL_WARM_BRASS "wbrass" -seed 42))
    # Inner nested brass coil loop (adds layered trombone/tuba depth!)
    [void]$elems.Add((Add-Cube $pk $bmp "coil_inner_bar" @(7.5, 7.25, 0.0) @(8.5, 8.25, 3.5) $PAL_GOLD_BRASS "gbrass" -seed 43))
    [void]$elems.Add((Add-Cube $pk $bmp "coil_elbow_f" @(7.5, 6.0, -1.5) @(8.5, 7.0, -0.5) $PAL_WARM_BRASS "wbrass" -seed 44 -rot (Make-Rot "x" 45 @(8.0, 6.5, -1.0)) -inflate (-0.01)))
    [void]$elems.Add((Add-Cube $pk $bmp "coil_elbow_b" @(7.5, 6.0, 4.0) @(8.5, 7.0, 5.0) $PAL_WARM_BRASS "wbrass" -seed 45 -rot (Make-Rot "x" -45 @(8.0, 6.5, 4.5)) -inflate (-0.01)))

    # Rear flared brass mouthpiece / resonance tailpiece!
    [void]$elems.Add((Add-Cube $pk $bmp "rear_throat" @(7.5, 9.5, 5.5) @(8.5, 10.5, 7.5) $PAL_WARM_BRASS "wbrass" -seed 50))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_bell" @(7.0, 8.5, 7.5) @(9.0, 11.5, 8.5) $PAL_GOLD_BRASS "gbrass" -seed 51))
    [void]$elems.Add((Add-Cube $pk $bmp "rear_bell_h" @(6.5, 9.0, 7.5) @(9.5, 11.0, 8.5) $PAL_GOLD_BRASS "gbrass" -seed 52 -inflate (-0.008)))

    Save-WeaponModel "bass_cannon" $bmp $elems (Default-WeaponDisplay 0.66 0.60 0.68)
}

Build-CryoFoamCannon
Build-AnchorCannon
Build-SmartLockSwarmPod
Build-TeslaArcWelder
Build-BassCannon

Write-Host "ALL 5 Weird Ranged & Tech Weapons (Part A) built & audited with 0 violations!" -ForegroundColor Cyan
