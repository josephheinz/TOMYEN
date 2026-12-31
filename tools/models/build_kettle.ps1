# ==============================================================================
# Build script for TOMYEN block family: kettle (kettle, kettle_hung)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# Preserves kettle_hung campfire stakes down to y=-16 and spout on NORTH (-Z).
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa hue-shifted palettes
$P_COPPER_BODY = @("#4d2218", "#783724", "#a85234", "#cf744c", "#eda172")
$P_COPPER_LID  = @("#5c291c", "#8c422c", "#ba6040", "#de855b", "#f5b384")
$P_COPPER_DARK = @("#361812", "#54271c", "#753a28", "#995138", "#bd6d4c")
$P_IRON        = @("#1d2026", "#2c313b", "#3e4552", "#555e6e", "#737e91")
$P_IRON_SOOT   = @("#161517", "#232126", "#333038", "#47444f", "#5e5a68")
$P_BRASS       = @("#543a12", "#825c1f", "#b58631", "#d9ae4e", "#f5d77d")
$P_OAK         = @("#3d2614", "#5c3b20", "#7d5330", "#9e6e44", "#bd8d5d")
$P_STAKE_OAK   = @("#382415", "#543720", "#734d2e", "#916640", "#ad8056")
$P_STAKE_CHAR  = @("#1c1410", "#2c2019", "#402f24", "#574132", "#705542")

$atlas = New-Atlas 128 128

# Helper to paint hammered copper band with soft Mojang Jappa dimples + subtle verdigris
function Paint-HammeredCopper($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 1, [bool]$verdigris = $false, [bool]$aoBottom = $false, [bool]$aoTop = $false) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $pal -seed $seed -verdigris $verdigris -aoBottom $aoBottom -aoTop $aoTop -diagSheen $true -softBevel $true
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 1; $j -lt ($rh - 1); $j += 2) {
        for ($i = 1; $i -lt ($rw - 1); $i += 3) {
            $h = Hash2D $i $j ($seed + 19)
            if ($h -gt 0.68) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[3]
                if ($i + 1 -lt $rw - 1 -and $j + 1 -lt $rh - 1) { Set-Px $bmp ($rx + $i + 1) ($ry + $j + 1) $cols[1] }
            }
        }
    }
}

# Helper to paint clean forged iron band (no noisy stud dots)
function Paint-IronBand($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 10) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_IRON -seed $seed -diagSheen $false -softBevel $true
}

# Helper to paint a vertical wood gradient (charred bottom fading smoothly up to oak top)
function Paint-CharredStake($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 91) {
    $cChar = @($P_STAKE_CHAR | ForEach-Object { HexColor $_ })
    $cOak  = @($P_STAKE_OAK  | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        # j=0 is top (oak), j=rh-1 is bottom (charred)
        $t = $j / [double][Math]::Max(1, ($rh - 1))
        for ($i = 0; $i -lt $rw; $i++) {
            $g = (SmoothHash ([int]($i / 2)) $j $seed) - 0.5
            $tone = ClampVal (2.2 + $g * 1.6 + $(if ($i -eq 0) { 0.5 } elseif ($i -eq $rw - 1) { -0.5 } else { 0 })) 0 4
            $idx = [int][Math]::Round($tone)
            $useChar = ($t + ($g * 0.25)) -gt 0.52
            Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($useChar) { $cChar[$idx] } else { $cOak[$idx] })
        }
    }
}

# --- Atlas Region Layout (128x128 px = 2 px/voxel) ---
# Row 0 (y=0..24): Copper belly & shoulder strips
Paint-HammeredCopper $atlas 0  0  20 8  $P_COPPER_BODY 11 $true  $true  $true   # Belly main side (W=9.0..10.0, H=3.0..4.0)
Paint-HammeredCopper $atlas 22 0  20 20 $P_COPPER_BODY 13 $true  $false $false  # Belly top/down cap (10x10 max)
Paint-HammeredCopper $atlas 44 0  18 6  $P_COPPER_BODY 17 $false $true  $false  # Lower belly side (W=8.0, H=1.0..1.5)
Paint-HammeredCopper $atlas 64 0  18 6  $P_COPPER_LID  23 $false $false $true   # Shoulder side (W=8.0, H=1.0..1.5)
Paint-HammeredCopper $atlas 84 0  14 14 $P_COPPER_LID  29 $false $false $false  # Lid / dome top cap (7x7 max)
Paint-HammeredCopper $atlas 100 0 12 6  $P_COPPER_LID  31 $false $false $false  # Lid side strips
Paint-HammeredCopper $atlas 114 0 10 10 $P_COPPER_DARK 37 $true  $true  $false  # Deep shaded copper / spout base

# Row 24 (y=24..44): Iron, soot foot, brass, wood grip
Paint-IronBand       $atlas 0  24 22 4  41                                       # Riveted waist band (W<=10, H<=2)
Paint-JappaPlate     $atlas 24 24 18 4  $P_IRON_SOOT  43 -aoBottom $true -diagSheen $false  # Soot foot ring side
Paint-JappaPlate     $atlas 44 24 16 16 $P_IRON_SOOT  47 -diagSheen $false       # Foot top/down cap
Paint-JappaPlate     $atlas 62 24 16 6  $P_IRON       53 -rivets $true -diagSheen $false    # Iron collar / hinge ears
Paint-JappaPlate     $atlas 80 24 16 16 $P_IRON       59 -diagSheen $false       # Iron flat / bail / hook
Paint-JappaPlate     $atlas 98 24 14 14 $P_BRASS      61 -diagSheen $true        # Brass knob / lip / ferrules
Paint-JappaPlate     $atlas 114 24 12 8 $P_OAK        67 -woodGrain $true -diagSheen $false # Oak grip

# Row 44 (y=44..72): Spout copper + brass lip + small brackets
Paint-HammeredCopper $atlas 0  44 12 10 $P_COPPER_BODY 71 $false $false $false   # Spout sides
Paint-JappaPlate     $atlas 14 44 8  8  $P_BRASS       73 -diagSheen $true       # Brass lip / steam vent
Paint-JappaPlate     $atlas 24 44 16 16 $P_COPPER_LID  79 -diagSheen $true       # Spout flare / extra copper cap
Paint-JappaPlate     $atlas 42 44 16 16 $P_OAK         83 -woodGrain $true -diagSheen $false # Extra oak cap/sides
Paint-JappaPlate     $atlas 60 44 16 4  $P_IRON        89 -diagSheen $false      # Bail iron bar (long)

# Row 44..116, x=80..128: Hung campfire timber stakes & crossbar (strictly 2 px/voxel!)
# Stake lower charred-to-oak gradient section (height 16 voxels = 32 px, width 1.5 voxels = 3 px)
Paint-CharredStake   $atlas 80 44 6  32 91
Paint-CharredStake   $atlas 88 44 6  32 93
# Dedicated hollow brass spout mouth top cap (4x4 px = 2.0x2.0 voxels!)
Paint-JappaPlate     $atlas 114 44 4 4 $P_BRASS 77 -diagSheen $false -softBevel $true
$holeDark = HexColor "#1b1210"; $holeMid = HexColor "#36201a"
Set-Px $atlas 115 45 $holeDark; Set-Px $atlas 116 45 $holeDark
Set-Px $atlas 115 46 $holeMid;  Set-Px $atlas 116 46 $holeDark
# Stake upper oak section (height 14 voxels = 28 px, width 1.5 voxels = 3 px)
Paint-JappaPlate     $atlas 96 44 6  28 $P_STAKE_OAK   97 -woodGrain $true -diagSheen $false
Paint-JappaPlate     $atlas 104 44 6 28 $P_STAKE_OAK   99 -woodGrain $true -diagSheen $false
# Crossbar weathered timber (length 16 voxels = 32 px, thickness 1 voxel = 2 px)
Paint-JappaPlate     $atlas 0  78 32 4  $P_STAKE_OAK  101 -woodGrain $true -diagSheen $false
Paint-JappaPlate     $atlas 0  84 32 4  $P_STAKE_OAK  103 -woodGrain $true -diagSheen $false
# Fork prongs & end caps
Paint-JappaPlate     $atlas 36 78 12 12 $P_STAKE_OAK  107 -woodGrain $true -diagSheen $false
Paint-JappaPlate     $atlas 50 78 10 10 $P_STAKE_CHAR 109 -woodGrain $true -diagSheen $false
# Iron stake bands & hook
Paint-JappaPlate     $atlas 62 78 12 12 $P_IRON       113 -rivets $true -diagSheen $false

# Extra clean tile for charred bottom/top soot shading on copper lower belly
$sootDark = HexColor "#241914"
for ($i = 0; $i -lt 18; $i++) {
    Set-Px $atlas (44 + $i) (0 + 5) $sootDark
}
# Paint crisp horizontal dark band + glint on brass lip region
$bDeep = HexColor "#543a12"; $bHi = HexColor "#fff0a6"
for ($i = 0; $i -lt 8; $i++) { Set-Px $atlas (14 + $i) 51 $bDeep }
Set-Px $atlas 15 45 $bHi; Set-Px $atlas 16 45 $bHi

# Save atlas PNG
$atlasPath = Join-Path $TexOutDir "kettle_atlas.png"
$atlas.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()
Write-Host "Saved $atlasPath"

# UV builder helper for an axis-aligned or rotated box centered in atlas region (rx, ry)
function BoxFaces([double[]]$from, [double[]]$to, [int]$sx, [int]$sy, [int]$tx, [int]$ty, [int]$ux = -1, [int]$uy = -1) {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    if ($ux -lt 0) { $ux = $tx; $uy = $ty }
    $sideNS = Make-UV $sx $sy $dx $dy
    $sideEW = Make-UV $sx $sy $dz $dy
    $cap    = Make-UV $tx $ty $dx $dz
    $capD   = Make-UV $ux $uy $dx $dz
    return [ordered]@{
        north = FaceObj $sideNS
        south = FaceObj $sideNS
        east  = FaceObj $sideEW
        west  = FaceObj $sideEW
        up    = FaceObj $cap
        down  = FaceObj $capD
    }
}

# Build octagonal ring helper (4 slabs: 0° pair + 45° pair with -0.008 inflate to eliminate z-fighting)
function Add-OctRing($list, [string]$prefix, [double]$y0, [double]$y1, [double]$W, [double]$S, [int]$sx, [int]$sy, [int]$tx, [int]$ty, [int]$dyPxOff = 0) {
    $hW = $W / 2.0; $hS = $S / 2.0
    $yMid = ($y0 + $y1) / 2.0
    $fA = @((8 - $hS), $y0, (8 - $hW)); $tA = @((8 + $hS), $y1, (8 + $hW))
    $fB = @((8 - $hW), $y0, (8 - $hS)); $tB = @((8 + $hW), $y1, (8 + $hS))
    # 0 deg pair
    [void]$list.Add((Make-Elem "${prefix}_0a" $fA $tA (BoxFaces $fA $tA $sx ($sy+$dyPxOff) $tx $ty)))
    [void]$list.Add((Make-Elem "${prefix}_0b" $fB $tB (BoxFaces $fB $tB $sx ($sy+$dyPxOff) $tx $ty) -inflate (-0.012)))
    # 45 deg pair (staggered negative inflate completely eliminates z-fighting on horizontal caps!)
    $rot45 = [ordered]@{ angle = 45; axis = "y"; origin = @(8, $yMid, 8) }
    [void]$list.Add((Make-Elem "${prefix}_45a" $fA $tA (BoxFaces $fA $tA $sx ($sy+$dyPxOff) $tx $ty) -rot $rot45 -inflate (-0.024)))
    [void]$list.Add((Make-Elem "${prefix}_45b" $fB $tB (BoxFaces $fB $tB $sx ($sy+$dyPxOff) $tx $ty) -rot $rot45 -inflate (-0.036)))
}

function Build-KettleElements([bool]$hung) {
    $els = New-Object System.Collections.ArrayList

    # 1. Soot-darkened cast-iron octagonal foot ring (y=0..1.0)
    Add-OctRing $els "foot" 0.0 1.0 7.0 3.0 24 24 44 24

    # 2. Lower hammered copper belly curve (y=1.0..2.0)
    Add-OctRing $els "belly_low" 1.0 2.0 8.0 3.5 44 0 22 0

    # 3. Main hammered copper belly (y=2.0..5.0)
    Add-OctRing $els "belly_main" 2.0 5.0 9.0 4.0 0 0 22 0

    # 4. Riveted cast-iron waist band wrapping the belly (y=3.0..4.0)
    Add-OctRing $els "waist_band" 3.0 4.0 9.5 4.0 0 24 80 24

    # 5. Upper tapered shoulder (y=5.0..6.0)
    Add-OctRing $els "shoulder" 5.0 6.0 8.0 3.5 64 0 84 0

    # 6. Iron neck collar (y=6.0..7.0)
    Add-OctRing $els "neck_collar" 6.0 7.0 6.0 2.5 62 24 80 24

    # 7. Domed hammered copper lid (y=7.0..8.0) + lid crown (y=8.0..8.5)
    Add-OctRing $els "lid_rim" 7.0 7.5 5.5 2.5 100 0 84 0
    Add-OctRing $els "lid_dome" 7.5 8.0 4.5 2.0 100 0 84 0

    # 8. Brass lid finial stem & turned knob (y=8.0..10.0)
    $ksF = @(7.5, 8.0, 7.5); $ksT = @(8.5, 8.5, 8.5)
    [void]$els.Add((Make-Elem "knob_stem" $ksF $ksT (BoxFaces $ksF $ksT 80 24 80 24)))
    $knF = @(7.0, 8.5, 7.0); $knT = @(9.0, 9.5, 9.0)
    [void]$els.Add((Make-Elem "knob_body" $knF $knT (BoxFaces $knF $knT 98 24 98 24)))
    $kcF = @(7.5, 9.5, 7.5); $kcT = @(8.5, 10.0, 8.5)
    [void]$els.Add((Make-Elem "knob_cap" $kcF $kcT (BoxFaces $kcF $kcT 98 24 98 24)))

    # 9. Tiny brass steam whistle vent on lid side (x=9.0..10.0, z=6.0..7.0)
    $vF = @(9.0, 7.5, 6.0); $vT = @(10.0, 8.5, 7.0)
    [void]$els.Add((Make-Elem "steam_vent" $vF $vT (BoxFaces $vF $vT 14 44 14 44)))

    # 10. Sculpted S-curved gooseneck spout facing NORTH (-Z)
    # 10a. Riveted cast-iron spout mount flange embedded on front belly
    $sfF = @(6.5, 2.5, 2.5); $sfT = @(9.5, 5.0, 4.0)
    [void]$els.Add((Make-Elem "spout_flange" $sfF $sfT (BoxFaces $sfF $sfT 62 24 80 24)))
    # 10b. Lower angled copper spout pipe (+45 deg x tilts -Z UP)
    $slF = @(7.0, 3.0, 0.5); $slT = @(9.0, 4.5, 3.5)
    [void]$els.Add((Make-Elem "spout_lower" $slF $slT (BoxFaces $slF $slT 0 44 24 44) -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(8, 3.75, 3.5) })))
    # 10c. Mid elbow sleeve (+22.5 deg x)
    $smF = @(7.0, 5.0, 0.75); $smT = @(9.0, 6.5, 2.25)
    [void]$els.Add((Make-Elem "spout_elbow" $smF $smT (BoxFaces $smF $smT 14 44 14 44) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 5.75, 1.5) }) -inflate (-0.01)))
    # 10d. Upper copper spout neck (-22.5 deg x tilts top forward -Z)
    $suF = @(7.25, 6.0, 1.0); $suT = @(8.75, 8.5, 2.5)
    [void]$els.Add((Make-Elem "spout_upper" $suF $suT (BoxFaces $suF $suT 0 44 24 44) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 6.0, 1.75) })))
    # 10e. Sleek flared brass pouring lip with dark hollow mouth (coaxial -22.5 deg x)
    $spF = @(7.0, 8.25, 0.75); $spT = @(9.0, 8.75, 2.75)
    [void]$els.Add((Make-Elem "spout_lip" $spF $spT (BoxFaces $spF $spT 14 44 114 44 98 24) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 6.0, 1.75) })))

    # 11. Arched Forged Cast-Iron Bail Handle with Oak Grip & Brass Ferrules
    # Riveted hinge ears on West & East shoulders
    $ewF = @(2.5, 5.0, 7.0); $ewT = @(4.0, 6.5, 9.0)
    [void]$els.Add((Make-Elem "ear_west" $ewF $ewT (BoxFaces $ewF $ewT 62 24 80 24)))
    $eeF = @(12.0, 5.0, 7.0); $eeT = @(13.5, 6.5, 9.0)
    [void]$els.Add((Make-Elem "ear_east" $eeF $eeT (BoxFaces $eeF $eeT 62 24 80 24)))
    # Brass pivot rivets sticking out slightly on sides
    $rwF = @(2.0, 5.5, 7.5); $rwT = @(2.5, 6.0, 8.5)
    [void]$els.Add((Make-Elem "rivet_west" $rwF $rwT (BoxFaces $rwF $rwT 98 24 98 24)))
    $reF = @(13.5, 5.5, 7.5); $reT = @(14.0, 6.0, 8.5)
    [void]$els.Add((Make-Elem "rivet_east" $reF $reT (BoxFaces $reF $reT 98 24 98 24)))

    # Side bail arms angled inward toward top bar (axis z: -22.5 tilts top +X; +22.5 tilts top -X)
    $bwF = @(3.0, 6.0, 7.5); $bwT = @(4.0, 11.0, 8.5)
    [void]$els.Add((Make-Elem "bail_west" $bwF $bwT (BoxFaces $bwF $bwT 80 24 80 24) -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(3.5, 6.0, 8.0) })))
    $beF = @(12.0, 6.0, 7.5); $beT = @(13.0, 11.0, 8.5)
    [void]$els.Add((Make-Elem "bail_east" $beF $beT (BoxFaces $beF $beT 80 24 80 24) -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(12.5, 6.0, 8.0) })))

    # Bail crown crossbar
    $btF = @(5.0, 10.0, 7.5); $btT = @(11.0, 11.0, 8.5)
    [void]$els.Add((Make-Elem "bail_top" $btF $btT (BoxFaces $btF $btT 60 44 60 44)))

    # Brass end ferrules + carved oak center grip
    $fwF = @(5.5, 9.75, 7.25); $fwT = @(6.0, 11.25, 8.75)
    [void]$els.Add((Make-Elem "grip_ferrule_w" $fwF $fwT (BoxFaces $fwF $fwT 98 24 98 24)))
    $feF = @(10.0, 9.75, 7.25); $feT = @(10.5, 11.25, 8.75)
    [void]$els.Add((Make-Elem "grip_ferrule_e" $feF $feT (BoxFaces $feF $feT 98 24 98 24)))
    $grF = @(6.0, 9.75, 7.25); $grT = @(10.0, 11.25, 8.75)
    [void]$els.Add((Make-Elem "grip_oak" $grF $grT (BoxFaces $grF $grT 114 24 42 44)))

    if ($hung) {
        # Campfire forked timber stakes (extends down to y=-16.0 to straddle campfire below!)
        # Lower charred stake segments (y=-16..0)
        $swlF = @(0.0, -16.0, 7.25); $swlT = @(1.5, 0.0, 8.75)
        [void]$els.Add((Make-Elem "stake_west_low" $swlF $swlT (BoxFaces $swlF $swlT 80 44 50 78)))
        $selF = @(14.5, -16.0, 7.25); $selT = @(16.0, 0.0, 8.75)
        [void]$els.Add((Make-Elem "stake_east_low" $selF $selT (BoxFaces $selF $selT 88 44 50 78)))

        # Upper weathered oak stake segments (y=0..13.5)
        $swuF = @(0.0, 0.0, 7.25); $swuT = @(1.5, 13.5, 8.75)
        [void]$els.Add((Make-Elem "stake_west_up" $swuF $swuT (BoxFaces $swuF $swuT 96 44 36 78)))
        $seuF = @(14.5, 0.0, 7.25); $seuT = @(16.0, 13.5, 8.75)
        [void]$els.Add((Make-Elem "stake_east_up" $seuF $seuT (BoxFaces $seuF $seuT 104 44 36 78)))

        # Iron binding collars beneath the forks
        $cbwF = @(-0.25, 12.5, 7.0); $cbwT = @(1.75, 13.5, 9.0)
        [void]$els.Add((Make-Elem "stake_band_w" $cbwF $cbwT (BoxFaces $cbwF $cbwT 62 78 80 24)))
        $cbeF = @(14.25, 12.5, 7.0); $cbeT = @(16.25, 13.5, 9.0)
        [void]$els.Add((Make-Elem "stake_band_e" $cbeF $cbeT (BoxFaces $cbeF $cbeT 62 78 80 24)))

        # Angled Y-fork prongs cradling the crossbar along Z (+22.5 x tilts top +Z; -22.5 x tilts top -Z)
        $pw1F = @(0.25, 13.25, 7.5); $pw1T = @(1.25, 15.75, 8.5)
        [void]$els.Add((Make-Elem "fork_west_n" $pw1F $pw1T (BoxFaces $pw1F $pw1T 36 78 36 78) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(0.75, 13.25, 8.0) })))
        [void]$els.Add((Make-Elem "fork_west_s" $pw1F $pw1T (BoxFaces $pw1F $pw1T 36 78 36 78) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(0.75, 13.25, 8.0) }) -inflate (-0.008)))

        $pe1F = @(14.75, 13.25, 7.5); $pe1T = @(15.75, 15.75, 8.5)
        [void]$els.Add((Make-Elem "fork_east_n" $pe1F $pe1T (BoxFaces $pe1F $pe1T 36 78 36 78) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(15.25, 13.25, 8.0) })))
        [void]$els.Add((Make-Elem "fork_east_s" $pe1F $pe1T (BoxFaces $pe1F $pe1T 36 78 36 78) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(15.25, 13.25, 8.0) }) -inflate (-0.008)))

        # Crossbar resting in forks (y=13.5..14.5)
        $barF = @(0.0, 13.5, 7.5); $barT = @(16.0, 14.5, 8.5)
        [void]$els.Add((Make-Elem "crossbar" $barF $barT (BoxFaces $barF $barT 0 78 0 84)))

        # Iron crossbar collars at fork contact & center hook anchor
        $hbwF = @(0.25, 13.25, 7.25); $hbwT = @(1.25, 14.75, 8.75)
        [void]$els.Add((Make-Elem "bar_collar_w" $hbwF $hbwT (BoxFaces $hbwF $hbwT 80 24 80 24)))
        $hbeF = @(14.75, 13.25, 7.25); $hbeT = @(15.75, 14.75, 8.75)
        [void]$els.Add((Make-Elem "bar_collar_e" $hbeF $hbeT (BoxFaces $hbeF $hbeT 80 24 80 24)))
        $hbcF = @(7.25, 13.25, 7.25); $hbcT = @(8.75, 14.75, 8.75)
        [void]$els.Add((Make-Elem "bar_collar_mid" $hbcF $hbcT (BoxFaces $hbcF $hbcT 62 78 80 24)))

        # Forged iron hanging hook / chain link descending to bail grip
        $hkF = @(7.5, 11.75, 7.5); $hkT = @(8.5, 13.25, 8.5)
        [void]$els.Add((Make-Elem "hook_stem" $hkF $hkT (BoxFaces $hkF $hkT 80 24 80 24)))
        $hrF = @(7.25, 11.0, 7.0); $hrT = @(8.75, 12.0, 9.0)
        [void]$els.Add((Make-Elem "hook_cradle" $hrF $hrT (BoxFaces $hrF $hrT 80 24 80 24)))
    }

    return $els
}

function Write-KettleModel([string]$name, [bool]$hung) {
    $model = [ordered]@{
        parent   = "minecraft:block/block"
        textures = [ordered]@{
            "0"      = "tomyen:block/kettle_atlas"
            particle = "tomyen:block/kettle_atlas"
        }
        elements = (Build-KettleElements $hung)
    }
    Audit-Model $model $name 2.0 128 128
    $outPath = Join-Path $ModOutDir "$name.json"
    $json = $model | ConvertTo-Json -Depth 12
    [System.IO.File]::WriteAllText($outPath, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outPath ($($model.elements.Count) elements)"
}

Write-KettleModel "kettle" $false
Write-KettleModel "kettle_hung" $true
