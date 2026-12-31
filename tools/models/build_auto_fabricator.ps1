# ==============================================================================
# TOMYEN 3D Block Builder: auto_fabricator (off + on)
# Concept: docs/art-overhaul/concepts/models/auto_fabricator.jpg
# Atlas:   src/main/resources/assets/tomyen/textures/block/auto_fabricator_atlas.png (128x128, 2.000 px/voxel)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexDir   = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModelDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexDir   | Out-Null
New-Item -ItemType Directory -Force -Path $ModelDir | Out-Null

$bmp = New-Atlas 128 128
$script:occ = New-Object 'bool[,]' 128, 128
$script:uvCache = @{}

function Alloc-Rect([int]$w, [int]$h) {
    for ($y = 1; $y -le (127 - $h); $y++) {
        for ($x = 1; $x -le (127 - $w); $x++) {
            $ok = $true
            for ($j = -1; $j -le $h -and $ok; $j++) {
                for ($i = -1; $i -le $w; $i++) {
                    $xx = $x + $i; $yy = $y + $j
                    if ($xx -ge 0 -and $yy -ge 0 -and $xx -lt 128 -and $yy -lt 128 -and $script:occ[$xx, $yy]) {
                        $ok = $false; break
                    }
                }
            }
            if ($ok) {
                for ($j = 0; $j -lt $h; $j++) {
                    for ($i = 0; $i -lt $w; $i++) {
                        $script:occ[($x + $i), ($y + $j)] = $true
                    }
                }
                return @($x, $y)
            }
        }
    }
    throw "Atlas overflow allocating ${w}x${h}!"
}

function Get-PlateUV {
    param(
        [string]$key, [int]$pw, [int]$ph, [string[]]$pal,
        [int]$seed = 1, [bool]$rivets = $false, [bool]$panelSeam = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$diagSheen = $true,
        [bool]$softBevel = $true, [bool]$vents = $false, [bool]$horizVents = $true
    )
    $ck = "${key}_${pw}x${ph}"
    if ($script:uvCache.ContainsKey($ck)) { return $script:uvCache[$ck] }
    $pos = Alloc-Rect $pw $ph
    $rx = [int]$pos[0]; $ry = [int]$pos[1]
    if ($vents) {
        Paint-Vents $bmp $rx $ry $pw $ph $pal -horizontal $horizVents
    } else {
        Paint-JappaPlate $bmp $rx $ry $pw $ph $pal -seed $seed -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -diagSheen $diagSheen -softBevel $softBevel
    }
    $uv = Make-UV $rx $ry $pw $ph
    $script:uvCache[$ck] = $uv
    return $uv
}

function Box-Faces {
    param(
        [double[]]$from, [double[]]$to, [string]$matKey, [string[]]$pal,
        [int]$seed = 1, [bool]$rivets = $false, [bool]$panelSeam = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$vents = $false,
        [bool]$horizVents = $true, [bool]$softBevel = $true,
        $overrideUp = $null, $overrideDown = $null, $overrideNorth = $null, $overrideSouth = $null,
        $overrideEast = $null, $overrideWest = $null
    )
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)

    $uNS = Get-PlateUV $matKey $dx $dy $pal -seed $seed -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -vents $vents -horizVents $horizVents -softBevel $softBevel
    $uEW = Get-PlateUV $matKey $dz $dy $pal -seed ($seed+1) -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -vents $vents -horizVents $horizVents -softBevel $softBevel
    $uUD = Get-PlateUV "${matKey}_ud" $dx $dz $pal -seed ($seed+2) -rivets $rivets -panelSeam $false -aoBottom $false -aoTop $false -vents $false -softBevel $softBevel

    return [ordered]@{
        north = FaceObj $(if ($overrideNorth) { $overrideNorth } else { $uNS })
        south = FaceObj $(if ($overrideSouth) { $overrideSouth } else { $uNS })
        east  = FaceObj $(if ($overrideEast)  { $overrideEast  } else { $uEW })
        west  = FaceObj $(if ($overrideWest)  { $overrideWest  } else { $uEW })
        up    = FaceObj $(if ($overrideUp)    { $overrideUp    } else { $uUD })
        down  = FaceObj $(if ($overrideDown)  { $overrideDown  } else { $uUD })
    }
}

# Mojang Jappa Palettes matching concept art
$PAL_ARMOR_DARK = @("#1f242e", "#2d3442", "#3e4759", "#525d73", "#6a7791")
$PAL_ARMOR_MID  = @("#2a313d", "#3c4554", "#505c6e", "#69778c", "#8695ab")
$PAL_STEEL_LT   = @("#465061", "#5e6a7d", "#7b889c", "#9daac0", "#c2cee0")
$PAL_COPPER_CU  = @("#5c2e1e", "#874730", "#b36544", "#d4865c", "#ebac82")
$PAL_BRASS_TRIM = @("#634419", "#8f6528", "#bd8b3c", "#deb05b", "#f5d78c")
$PAL_CYAN_ON    = @("#0d4f5c", "#188594", "#2bc9cf", "#7bf5f0", "#d4ffff")
$PAL_EMER_ON    = @("#124d2c", "#1e7a45", "#31b867", "#6ef29c", "#ccffdc")
$PAL_EMER_OFF   = @("#192920", "#22382c", "#2d4a3a", "#3a5e4a", "#48735b")

# ---- Bespoke Hero Textures ----

# 1. Holographic cyan build-plate grid (16x16 px for 8x8 plate) - ON & OFF
$pGridOn  = Alloc-Rect 16 16
$pGridOff = Alloc-Rect 16 16
function Paint-HoloGrid($rx, $ry, [bool]$on) {
    $bg  = HexColor $(if ($on) { "#102838" } else { "#1f2630" })
    $ln  = HexColor $(if ($on) { "#2bc9cf" } else { "#313c4a" })
    $hi  = HexColor $(if ($on) { "#9cfff8" } else { "#445263" })
    $rim = HexColor $(if ($on) { "#5df0ed" } else { "#2c3542" })
    for ($j = 0; $j -lt 16; $j++) {
        for ($i = 0; $i -lt 16; $i++) {
            $border = ($i -eq 0 -or $i -eq 15 -or $j -eq 0 -or $j -eq 15)
            $grid   = (($i % 3) -eq 0 -or ($j % 3) -eq 0)
            $center = ($i -ge 5 -and $i -le 10 -and $j -ge 5 -and $j -le 10)
            $col = if ($border) { $rim } elseif ($grid -and $center) { $hi } elseif ($grid) { $ln } else { $bg }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}
Paint-HoloGrid $pGridOn[0]  $pGridOn[1]  $true
Paint-HoloGrid $pGridOff[0] $pGridOff[1] $false
$uvGridOn  = Make-UV $pGridOn[0]  $pGridOn[1]  16 16
$uvGridOff = Make-UV $pGridOff[0] $pGridOff[1] 16 16

# 2. Front angled operator console screen (14x6 px for 7x3) - ON & OFF
$pConOn  = Alloc-Rect 14 6
$pConOff = Alloc-Rect 14 6
function Paint-FabConsole($rx, $ry, [bool]$on) {
    Paint-JappaPlate $bmp $rx $ry 14 6 $PAL_ARMOR_MID -seed 12 -softBevel $true
    $bg0  = HexColor $(if ($on) { "#0f1c26" } else { "#181e26" })
    $cyM  = HexColor $(if ($on) { "#2bc9cf" } else { "#2b3d4a" })
    $cyH  = HexColor $(if ($on) { "#94fff8" } else { "#3b5061" })
    $emM  = HexColor $(if ($on) { "#31b867" } else { "#263d30" })
    $emH  = HexColor $(if ($on) { "#8fffa9" } else { "#355443" })
    $br   = HexColor "#deb05b"
    $btn  = HexColor "#c2cee0"
    # Left screen recess (x=1..8, y=1..4)
    for ($j = 1; $j -le 4; $j++) {
        for ($i = 1; $i -le 8; $i++) { Set-Px $bmp ($rx + $i) ($ry + $j) $bg0 }
    }
    # Top cyan progress bar + bottom emerald bar
    for ($i = 2; $i -le 7; $i++) { Set-Px $bmp ($rx + $i) ($ry + 1) $(if ($i -le 5) { $cyH } else { $cyM }) }
    for ($i = 2; $i -le 6; $i++) { Set-Px $bmp ($rx + $i) ($ry + 3) $(if ($i -le 4) { $emH } else { $emM }) }
    # Right toggle levers & indicator switches
    Set-Px $bmp ($rx + 10) ($ry + 1) $br;  Set-Px $bmp ($rx + 10) ($ry + 2) $bg0; Set-Px $bmp ($rx + 10) ($ry + 3) $br
    Set-Px $bmp ($rx + 12) ($ry + 1) $btn; Set-Px $bmp ($rx + 12) ($ry + 2) $bg0; Set-Px $bmp ($rx + 12) ($ry + 3) $(if ($on) { $emH } else { $PAL_EMER_OFF[2] | ForEach-Object { HexColor $_ } })
    Set-Px $bmp ($rx + 12) ($ry + 4) $br
}
Paint-FabConsole $pConOn[0]  $pConOn[1]  $true
Paint-FabConsole $pConOff[0] $pConOff[1] $false
$uvConOn  = Make-UV $pConOn[0]  $pConOn[1]  14 6
$uvConOff = Make-UV $pConOff[0] $pConOff[1] 14 6

# 3. Copper side radiator louvers (18x8 px for 9x4 bay)
$pRad = Alloc-Rect 18 8
Paint-Vents $bmp $pRad[0] $pRad[1] 18 8 $PAL_COPPER_CU -horizontal $true
# Dark steel center mounting divider
for ($j = 1; $j -lt 7; $j++) {
    Set-Px $bmp ($pRad[0] + 8) ($pRad[1] + $j) (HexColor $PAL_COPPER_CU[0])
    Set-Px $bmp ($pRad[0] + 9) ($pRad[1] + $j) (HexColor $PAL_COPPER_CU[1])
}
$uvRad = Make-UV $pRad[0] $pRad[1] 18 8

# 4. Emerald top status beacon (3x2 px side, 3x3 px top)
$pBecOn  = Alloc-Rect 3 3; Paint-GlowCore $bmp $pBecOn[0]  $pBecOn[1]  3 3 $PAL_EMER_ON
$pBecOff = Alloc-Rect 3 3; Paint-JappaPlate $bmp $pBecOff[0] $pBecOff[1] 3 3 $PAL_EMER_OFF -seed 9
$uvBecTopOn  = Make-UV $pBecOn[0]  $pBecOn[1]  3 3
$uvBecTopOff = Make-UV $pBecOff[0] $pBecOff[1] 3 3
$uvBecSideOn  = Make-UV $pBecOn[0]  $pBecOn[1]  3 2
$uvBecSideOff = Make-UV $pBecOff[0] $pBecOff[1] 3 2

# 5. Cyan laser beam (1x2 px for 0.5x1 beam)
$pBeam = Alloc-Rect 2 2
Paint-GlowCore $bmp $pBeam[0] $pBeam[1] 2 2 $PAL_CYAN_ON
$uvBeam = Make-UV $pBeam[0] $pBeam[1] 1 2

function Build-AutoFabricator([bool]$on) {
    $els = New-Object System.Collections.ArrayList
    $lgt = if ($on) { 12 } else { 0 }

    # --- 1. Heavy Armored Base Cabinet (y = 0..7) ---
    [void]$els.Add((Make-Elem "base_plinth" @(1, 0, 1) @(15, 1, 15) (Box-Faces @(1,0,1) @(15,1,15) "dark_pl" $PAL_ARMOR_DARK -seed 1 -aoBottom $true)))
    [void]$els.Add((Make-Elem "base_body"   @(1.5, 1, 1.5) @(14.5, 6.5, 14.5) (Box-Faces @(1.5,1,1.5) @(14.5,6.5,14.5) "base_mid" $PAL_ARMOR_MID -seed 3 -rivets $true -aoBottom $true)))

    # 4 corner armor pillars (1..3 & 13..15, y=0..7)
    foreach ($c in @(@(1,1,"nw"), @(13,1,"ne"), @(1,13,"sw"), @(13,13,"se"))) {
        $cx = [double]$c[0]; $cz = [double]$c[1]; $tag = $c[2]
        [void]$els.Add((Make-Elem "cpillar_$tag" @($cx, 0, $cz) @(($cx+2), 7, ($cz+2)) (Box-Faces @($cx,0,$cz) @(($cx+2),7,($cz+2)) "cpill" $PAL_ARMOR_DARK -seed 5 -rivets $true -aoBottom $true) -inflate (-0.008)))
        # Top cap plate on each corner pillar (y=6.5..7.5)
        [void]$els.Add((Make-Elem "ccap_$tag" @(($cx-0.5), 6.5, ($cz-0.5)) @(($cx+2.5), 7.5, ($cz+2.5)) (Box-Faces @(($cx-0.5),6.5,($cz-0.5)) @(($cx+2.5),7.5,($cz+2.5)) "ccap" $PAL_STEEL_LT -seed 6 -rivets $false) -inflate (-0.008)))
    }

    # Left & Right recessed copper radiator louver bays (West & East)
    [void]$els.Add((Make-Elem "rad_frame_w" @(1, 1.5, 3) @(1.5, 6, 13) (Box-Faces @(1,1.5,3) @(1.5,6,13) "rad_fr" $PAL_ARMOR_DARK -seed 7)))
    [void]$els.Add((Make-Elem "rad_bay_w"   @(0.5, 2, 3.5) @(1, 6, 12.5) (Box-Faces @(0.5,2,3.5) @(1,6,12.5) "rad_cu" $PAL_COPPER_CU -seed 8 -overrideWest $uvRad) -inflate (-0.004)))
    [void]$els.Add((Make-Elem "rad_frame_e" @(14.5, 1.5, 3) @(15, 6, 13) (Box-Faces @(14.5,1.5,3) @(15,6,13) "rad_fr" $PAL_ARMOR_DARK -seed 7)))
    [void]$els.Add((Make-Elem "rad_bay_e"   @(15, 2, 3.5) @(15.5, 6, 12.5) (Box-Faces @(15,2,3.5) @(15.5,6,12.5) "rad_cu" $PAL_COPPER_CU -seed 8 -overrideEast $uvRad) -inflate (-0.004)))

    # Back armored vent plate (South +Z)
    [void]$els.Add((Make-Elem "back_vent" @(4, 2, 14.5) @(12, 5.5, 15) (Box-Faces @(4,2,14.5) @(12,5.5,15) "bk_vent" $PAL_ARMOR_DARK -seed 9 -vents $true -horizVents $true)))
    [void]$els.Add((Make-Elem "back_pipe" @(4.5, 5.5, 14.5) @(11.5, 6.5, 15.5) (Box-Faces @(4.5,5.5,14.5) @(11.5,6.5,15.5) "bk_cu" $PAL_COPPER_CU -seed 10 -softBevel $true)))

    # Front Angled Operator Console (North -Z)
    $conUv = if ($on) { $uvConOn } else { $uvConOff }
    [void]$els.Add((Make-Elem "console_body" @(3.5, 2, 0.5) @(12.5, 5.5, 2) (Box-Faces @(3.5,2,0.5) @(12.5,5.5,2) "con_h" $PAL_ARMOR_DARK -seed 11 -rivets $true) -rot @{ angle=22.5; axis="x"; origin=@(8, 2, 2) } -inflate (-0.008)))
    [void]$els.Add((Make-Elem "console_face" @(4.5, 2.5, 0) @(11.5, 5.5, 0.5) (Box-Faces @(4.5,2.5,0) @(11.5,5.5,0.5) "con_f" $PAL_ARMOR_MID -seed 12 -overrideNorth $conUv) -rot @{ angle=22.5; axis="x"; origin=@(8, 2, 2) } -light $lgt -inflate (-0.004)))

    # --- 2. Build Plate & Holographic Cyan Grid (y = 6.5..7.5) ---
    $gridUv = if ($on) { $uvGridOn } else { $uvGridOff }
    [void]$els.Add((Make-Elem "deck_rim"    @(2.5, 6.5, 2.5) @(13.5, 7, 13.5) (Box-Faces @(2.5,6.5,2.5) @(13.5,7,13.5) "deck_dk" $PAL_ARMOR_DARK -seed 15 -rivets $true)))
    [void]$els.Add((Make-Elem "build_plate" @(3.5, 7, 3.5) @(12.5, 7.5, 12.5) (Box-Faces @(3.5,7,3.5) @(12.5,7.5,12.5) "plate_st" $PAL_STEEL_LT -seed 16)))
    [void]$els.Add((Make-Elem "holo_grid"   @(4, 7.5, 4) @(12, 8, 12) (Box-Faces @(4,7.5,4) @(12,8,12) "holo_side" $PAL_ARMOR_MID -seed 17 -overrideUp $gridUv) -light $lgt -inflate (-0.004)))

    # --- 3. Arched Overhead Gantry Frame (Left West & Right East) ---
    foreach ($side in @(@(1, "w"), @(13.5, "e"))) {
        $x0 = [double]$side[0]; $tag = $side[1]
        # Vertical lower legs (front & back)
        [void]$els.Add((Make-Elem "leg_n_$tag" @($x0, 7.5, 1.5) @(($x0+1.5), 11, 3) (Box-Faces @($x0,7.5,1.5) @(($x0+1.5),11,3) "gantry" $PAL_ARMOR_MID -seed 20 -rivets $false)))
        [void]$els.Add((Make-Elem "leg_s_$tag" @($x0, 7.5, 13)  @(($x0+1.5), 11, 14.5) (Box-Faces @($x0,7.5,13) @(($x0+1.5),11,14.5) "gantry" $PAL_ARMOR_MID -seed 20 -rivets $false)))
        # Angled 45-degree upper knee elbows curving inward to top guide rail!
        [void]$els.Add((Make-Elem "knee_n_$tag" @($x0, 11, 1.5) @(($x0+1.5), 14, 3) (Box-Faces @($x0,11,1.5) @(($x0+1.5),14,3) "gantry_k" $PAL_STEEL_LT -seed 21) -rot @{ angle=45; axis="x"; origin=@(($x0+0.75), 11, 2.25) } -inflate (-0.008)))
        [void]$els.Add((Make-Elem "knee_s_$tag" @($x0, 11, 13) @(($x0+1.5), 14, 14.5) (Box-Faces @($x0,11,13) @(($x0+1.5),14,14.5) "gantry_k" $PAL_STEEL_LT -seed 21) -rot @{ angle=-45; axis="x"; origin=@(($x0+0.75), 11, 13.75) } -inflate (-0.008)))
        # Top longitudinal guide rail
        [void]$els.Add((Make-Elem "rail_$tag" @($x0, 12.5, 3) @(($x0+1.5), 14, 13) (Box-Faces @($x0,12.5,3) @(($x0+1.5),14,13) "rail" $PAL_STEEL_LT -seed 22 -rivets $true)))
    }

    # --- 4. Cross-Bridge, Twin Brass Feed Spools & Emerald Beacon ---
    [void]$els.Add((Make-Elem "cross_bridge" @(2, 12.5, 6.5) @(14, 14, 9.5) (Box-Faces @(2,12.5,6.5) @(14,14,9.5) "bridge" $PAL_STEEL_LT -seed 24 -rivets $true)))
    [void]$els.Add((Make-Elem "carriage_top" @(6, 13.5, 6) @(10, 14.5, 10) (Box-Faces @(6,13.5,6) @(10,14.5,10) "car_t" $PAL_ARMOR_DARK -seed 25 -rivets $true) -inflate (-0.008)))

    # Twin brass feed spools flanking the beacon (West & East of center)
    foreach ($sp in @(@(4.5, "w"), @(10.5, "e"))) {
        $sx = [double]$sp[0]; $tag = $sp[1]
        [void]$els.Add((Make-Elem "spool_core_$tag" @($sx, 14, 7) @(($sx+1), 15.5, 9) (Box-Faces @($sx,14,7) @(($sx+1),15.5,9) "sp_core" $PAL_ARMOR_DARK -seed 26)))
        [void]$els.Add((Make-Elem "spool_fl1_$tag"  @(($sx-0.5), 13.5, 6.5) @($sx, 16, 9.5) (Box-Faces @(($sx-0.5),13.5,6.5) @($sx,16,9.5) "sp_br" $PAL_BRASS_TRIM -seed 27) -inflate (-0.008)))
        [void]$els.Add((Make-Elem "spool_fl2_$tag"  @(($sx+1), 13.5, 6.5) @(($sx+1.5), 16, 9.5) (Box-Faces @(($sx+1),13.5,6.5) @(($sx+1.5),16,9.5) "sp_br" $PAL_BRASS_TRIM -seed 27) -inflate (-0.008)))
    }

    # Central Emerald Beacon
    $bTop = if ($on) { $uvBecTopOn } else { $uvBecTopOff }
    $bSide = if ($on) { $uvBecSideOn } else { $uvBecSideOff }
    [void]$els.Add((Make-Elem "beacon_base" @(7, 14.5, 7) @(9, 15, 9) (Box-Faces @(7,14.5,7) @(9,15,9) "bec_b" $PAL_ARMOR_DARK -seed 28)))
    [void]$els.Add((Make-Elem "beacon_lens" @(7.25, 15, 7.25) @(8.75, 16, 8.75) (Box-Faces @(7.25,15,7.25) @(8.75,16,8.75) "bec_l" $PAL_EMER_OFF -seed 29 -overrideUp $bTop -overrideNorth $bSide -overrideSouth $bSide -overrideEast $bSide -overrideWest $bSide) -light $lgt))

    # --- 5. Tapered Copper Laser Nozzle + Active Beam ---
    [void]$els.Add((Make-Elem "print_head"    @(6, 11, 6.5) @(10, 12.5, 9.5) (Box-Faces @(6,11,6.5) @(10,12.5,9.5) "head" $PAL_ARMOR_MID -seed 30 -rivets $true)))
    [void]$els.Add((Make-Elem "nozzle_collar" @(6.5, 10, 6.5) @(9.5, 11, 9.5) (Box-Faces @(6.5,10,6.5) @(9.5,11,9.5) "noz_cu" $PAL_COPPER_CU -seed 31)))
    [void]$els.Add((Make-Elem "nozzle_mid"    @(7, 9, 7) @(9, 10, 9) (Box-Faces @(7,9,7) @(9,10,9) "noz_cu2" $PAL_COPPER_CU -seed 32)))
    [void]$els.Add((Make-Elem "nozzle_tip"    @(7.5, 8.5, 7.5) @(8.5, 9, 8.5) (Box-Faces @(7.5,8.5,7.5) @(8.5,9,8.5) "noz_br" $PAL_BRASS_TRIM -seed 33)))

    if ($on) {
        $bf = [ordered]@{
            north = FaceObj $uvBeam; south = FaceObj $uvBeam; east = FaceObj $uvBeam; west = FaceObj $uvBeam
            up = FaceObj (Make-UV $pBeam[0] $pBeam[1] 1 1); down = FaceObj (Make-UV $pBeam[0] $pBeam[1] 1 1)
        }
        [void]$els.Add((Make-Elem "laser_beam" @(7.75, 7.5, 7.75) @(8.25, 8.5, 8.25) $bf -light 12))
    }

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Remodel"
        textures = [ordered]@{
            "0" = "tomyen:block/auto_fabricator_atlas"
            "particle" = "tomyen:block/auto_fabricator_atlas"
        }
        elements = @($els)
        display = [ordered]@{
            gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
            ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
            thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
            firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
            firstperson_lefthand  = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        }
    }
}

$mOff = Build-AutoFabricator $false
$mOn  = Build-AutoFabricator $true

Audit-Model $mOff "auto_fabricator_off"
Audit-Model $mOn  "auto_fabricator_on"

$atlasPath = Join-Path $TexDir "auto_fabricator_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

$mOff | ConvertTo-Json -Depth 12 | Set-Content (Join-Path $ModelDir "auto_fabricator_off.json") -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content (Join-Path $ModelDir "auto_fabricator_on.json") -Encoding UTF8
Write-Host "Wrote auto_fabricator_off.json & auto_fabricator_on.json" -ForegroundColor Green
