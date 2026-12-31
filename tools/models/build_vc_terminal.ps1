# ==============================================================================
# Build script for TOMYEN block family: vc_terminal (off, on)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

$P_DARK   = $script:PAL_IRON_DARK
$P_FRAME  = $script:PAL_IRON_FRAME
$P_STEEL  = $script:PAL_STEEL_BRIGHT
$P_SLATE  = $script:PAL_SLATE_ARMOR
$P_BRASS  = $script:PAL_BRASS
$P_COPPER = $script:PAL_COPPER
$P_WOOD   = $script:PAL_DARK_WOOD

function Paint-CandlestickScreen {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$state, [bool]$isLeft = $true)
    # rw=13, rh=9 (6.5 x 4.5 voxels)
    if ($state -eq "off") {
        Paint-Screen $bmp $rx $ry $rw $rh -bgDark "#0d1217" -bgMid "#161e26" -sheen "#243240" -glowMid "#161e26" -glowHi "#1c2630" -scanlines $false
        for ($i = 2; $i -le 6; $i++) { Set-Px $bmp ($rx + $i) ($ry + 2) (HexColor "#2b3a4a") }
        return
    }
    Paint-Screen $bmp $rx $ry $rw $rh -bgDark "#0d1a1f" -bgMid "#14272e" -sheen "#1e3a42" -glowMid "#1a6e59" -glowHi "#45e68b" -scanlines $false
    $cUp  = HexColor "#3ee67c"
    $cUpH = HexColor "#a8ffc2"
    $cDn  = HexColor "#f09432"
    $cDnH = HexColor "#ffd07a"
    $cGrid= HexColor "#1b363d"
    # Subtle horizontal gridline
    for ($i = 1; $i -lt ($rw - 1); $i++) {
        Set-Px $bmp ($rx + $i) ($ry + 2) $cGrid
        Set-Px $bmp ($rx + $i) ($ry + 6) $cGrid
    }
    # Candlestick bars (x, topY, botY, isUp)
    $bars = if ($isLeft) {
        @(
            @(2, 5, 7, $true), @(4, 4, 6, $true), @(6, 5, 7, $false),
            @(8, 3, 6, $true), @(10, 2, 5, $true)
        )
    } else {
        @(
            @(2, 3, 6, $false), @(4, 4, 7, $false), @(6, 3, 5, $true),
            @(8, 2, 5, $true), @(10, 1, 4, $true)
        )
    }
    foreach ($b in $bars) {
        $bx = $rx + $b[0]
        $y0 = $b[1]; $y1 = $b[2]; $up = $b[3]
        $col = if ($up) { $cUp } else { $cDn }
        $hi  = if ($up) { $cUpH } else { $cDnH }
        for ($yy = $y0; $yy -le $y1; $yy++) {
            Set-Px $bmp $bx ($ry + $yy) $(if ($yy -eq $y0) { $hi } else { $col })
        }
    }
}

function Paint-VcTicker {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$state)
    # rw=18, rh=3 (9.0 x 1.5 voxels)
    if ($state -eq "off") {
        Paint-JappaPlate $bmp $rx $ry $rw $rh @("#0f1f18","#142b21","#193629","#204535","#25523e") -seed 88 -softBevel $true
        return
    }
    $cBg  = HexColor "#0e291d"
    $cMid = HexColor "#21a858"
    $cHi  = HexColor "#5ff595"
    $cPk  = HexColor "#d4ffe0"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $c = $cBg
            if ($j -eq 1 -and ($i -ge 1) -and ($i -le ($rw - 2))) {
                $pat = $i % 4
                $c = if ($pat -eq 0) { $cBg } elseif ($pat -eq 2) { $cPk } elseif ($pat -eq 1) { $cHi } else { $cMid }
            } elseif (($j -eq 0 -or $j -eq 2) -and ($i -ge 1) -and ($i -le ($rw - 2)) -and ($i % 4 -eq 2)) {
                $c = $cMid
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

function Paint-VcKeyboard {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh)
    # rw=14, rh=6 (7.0 x 3.0 voxels)
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_FRAME -seed 51 -softBevel $true -diagSheen $false
    $kA = HexColor "#9ca6b5"
    $kB = HexColor "#c7d0de"
    $kD = HexColor "#242930"
    for ($j = 1; $j -le 4; $j++) {
        for ($i = 1; $i -le 12; $i++) {
            if (($j % 2) -eq 1) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $(if (($i % 2) -eq 1) { $kB } else { $kD })
            } else {
                Set-Px $bmp ($rx + $i) ($ry + $j) $kD
            }
        }
    }
    for ($i = 4; $i -le 9; $i++) { Set-Px $bmp ($rx + $i) ($ry + 4) $kA }
}

function Paint-VcAtlas([string]$state, [string]$outPath) {
    $bmp = New-Atlas 128 128

    # Row 0 (y: 0..28): Desk wood inlay, dark steel sides, top slab
    # [0,0, 18x10] Executive walnut wood front inlay (9.0 x 5.0 vox)
    Paint-JappaPlate $bmp 0 0 18 10 $P_WOOD -seed 11 -woodGrain $true -aoBottom $true -aoTop $true -softBevel $true
    # subtle vertical wainscoting groove lines
    foreach ($gx in @(4, 9, 13)) {
        for ($j = 1; $j -le 8; $j++) { Set-Px $bmp $gx $j (HexColor "#24170e") }
    }
    # [20,0, 23x10] Desk side steel panel (11.5 x 5.0 vox)
    Paint-JappaPlate $bmp 20 0 23 10 $P_DARK -seed 12 -rivets $true -aoBottom $true -aoTop $true
    # [45,0, 28x25] Desktop dark slate surface (14.0 x 12.5 vox)
    Paint-JappaPlate $bmp 45 0 28 25 $P_SLATE -seed 13 -rivets $true -diagSheen $true
    # [75,0, 26x10] Desk rear cabinet steel panel (13.0 x 5.0 vox)
    Paint-JappaPlate $bmp 75 0 26 10 $P_DARK -seed 14 -rivets $true -panelSeam $true -aoBottom $true

    # Row 1 (y: 28..50): Dual candlestick screens, ticker bar, keyboard, trackpad
    # [0,28, 13x9] Left monitor candlestick screen (6.5 x 4.5 vox)
    Paint-CandlestickScreen $bmp 0 28 13 9 $state -isLeft $true
    # [16,28, 13x9] Right monitor candlestick screen (6.5 x 4.5 vox)
    Paint-CandlestickScreen $bmp 16 28 13 9 $state -isLeft $false
    # [32,28, 18x3] Overhead emerald ticker bar (9.0 x 1.5 vox)
    Paint-VcTicker $bmp 32 28 18 3 $state
    # [52,28, 14x6] Keyboard deck top (7.0 x 3.0 vox)
    Paint-VcKeyboard $bmp 52 28 14 6
    # [68,28, 5x5] Brass-rimmed trackpad top (2.5 x 2.5 vox)
    Paint-JappaPlate $bmp 68 28 5 5 $P_BRASS -seed 61 -softBevel $true -diagSheen $false
    for ($j = 1; $j -le 3; $j++) {
        for ($i = 1; $i -le 3; $i++) { Set-Px $bmp (68 + $i) (28 + $j) (HexColor "#2a303a") }
    }
    Set-Px $bmp 70 30 (HexColor "#3c4554")

    # Row 2 (y: 44..72): Reusable materials + brass louvers
    # [0,44, 30x25] Burnished gold/brass trim (15x12.5 vox)
    Paint-JappaPlate $bmp 0 44 30 25 $P_BRASS -seed 21 -rivets $false -diagSheen $true
    # [32,44, 28x24] Dark iron / steel housing
    Paint-JappaPlate $bmp 32 44 28 24 $P_DARK -seed 22 -rivets $false -diagSheen $true
    # [62,44, 26x24] Iron frame / monitor bezels / arm
    Paint-JappaPlate $bmp 62 44 26 24 $P_FRAME -seed 23 -rivets $false -diagSheen $true
    # [90,44, 20x18] Copper conduit pipes
    Paint-JappaPlate $bmp 90 44 20 18 $P_COPPER -seed 24 -rivets $false -diagSheen $true
    # [112,44, 8x6] Side brass ventilation louver (4.0 x 3.0 vox)
    Paint-Vents $bmp 112 44 8 6 $P_BRASS -horizontal $true

    # Row 3 (y: 72..96): Steel bright, rivets, pilasters
    Paint-JappaPlate $bmp 0 72 24 16 $P_STEEL -seed 31 -rivets $false -diagSheen $true
    Paint-JappaPlate $bmp 26 72 24 16 $P_DARK -seed 32 -rivets $true -aoBottom $true
    Paint-JappaPlate $bmp 52 72 24 16 $P_BRASS -seed 33 -rivets $true -softBevel $true

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function BoxFaces([double[]]$from, [double[]]$to, [int]$ax, [int]$ay, [string]$tex = "#0") {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2)
    return [ordered]@{
        north = FaceObj (Make-UV $ax $ay $dx $dy) 0 $tex
        south = FaceObj (Make-UV $ax $ay $dx $dy) 0 $tex
        east  = FaceObj (Make-UV $ax $ay $dz $dy) 0 $tex
        west  = FaceObj (Make-UV $ax $ay $dz $dy) 0 $tex
        up    = FaceObj (Make-UV $ax $ay $dx $dz) 0 $tex
        down  = FaceObj (Make-UV $ax $ay $dx $dz) 0 $tex
    }
}

function Build-VcModel([string]$state, [string]$atlasName) {
    $glowLight = if ($state -eq "on") { 12 } else { 0 }
    $els = New-Object System.Collections.ArrayList

    # === 1. EXECUTIVE DESK CABINET (y: 0..7.0) ===
    # Bottom burnished brass plinth trim band (x: 1..15, z: 2..14.5)
    [void]$els.Add((Make-Elem "brass_trim_bot" @(1.0, 0.0, 2.0) @(15.0, 0.5, 14.5) (BoxFaces @(1.0, 0.0, 2.0) @(15.0, 0.5, 14.5) 0 44) -inflate (-0.012)))
    # Lower plinth dark step
    [void]$els.Add((Make-Elem "desk_plinth" @(1.5, 0.5, 2.5) @(14.5, 1.0, 14.0) (BoxFaces @(1.5, 0.5, 2.5) @(14.5, 1.0, 14.0) 32 44) -inflate (-0.012)))
    # Main cabinet core (walnut front inlay!)
    [void]$els.Add((Make-Elem "desk_core" @(1.5, 1.0, 2.5) @(14.5, 6.0, 14.0) ([ordered]@{
        north = FaceObj (Make-UV 32 44 26 10)
        south = FaceObj (Make-UV 75 0 26 10)
        east  = FaceObj (Make-UV 20 0 23 10)
        west  = FaceObj (Make-UV 20 0 23 10)
        up    = FaceObj (Make-UV 32 44 26 23)
        down  = FaceObj (Make-UV 32 44 26 23)
    })))
    # Warm walnut front recessed panel (9.0 x 5.0 vox = 18x10 px)
    [void]$els.Add((Make-Elem "wood_inlay_f" @(3.5, 1.0, 2.0) @(12.5, 6.0, 2.5) ([ordered]@{
        north = FaceObj (Make-UV 0 0 18 10)
        south = FaceObj (Make-UV 0 0 18 10)
        east  = FaceObj (Make-UV 32 44 1 10)
        west  = FaceObj (Make-UV 32 44 1 10)
        up    = FaceObj (Make-UV 0 0 18 1)
        down  = FaceObj (Make-UV 0 0 18 1)
    })))
    # 4 Corner dark-steel pilasters framing the walnut inlay & sides
    [void]$els.Add((Make-Elem "pilaster_nw" @(1.5, 1.0, 1.5) @(3.5, 6.0, 3.0) (BoxFaces @(1.5, 1.0, 1.5) @(3.5, 6.0, 3.0) 26 72)))
    [void]$els.Add((Make-Elem "pilaster_ne" @(12.5, 1.0, 1.5) @(14.5, 6.0, 3.0) (BoxFaces @(12.5, 1.0, 1.5) @(14.5, 6.0, 3.0) 26 72)))
    [void]$els.Add((Make-Elem "pilaster_foot_nw" @(1.0, 0.5, 1.5) @(3.5, 1.0, 3.5) (BoxFaces @(1.0, 0.5, 1.5) @(3.5, 1.0, 3.5) 0 44)))
    [void]$els.Add((Make-Elem "pilaster_foot_ne" @(12.5, 0.5, 1.5) @(15.0, 1.0, 3.5) (BoxFaces @(12.5, 0.5, 1.5) @(15.0, 1.0, 3.5) 0 44)))

    # Brass side ventilation louvers (East & West)
    [void]$els.Add((Make-Elem "vent_brass_e" @(14.5, 2.0, 6.5) @(15.0, 5.0, 10.5) ([ordered]@{
        north = FaceObj (Make-UV 0 44 1 6)
        south = FaceObj (Make-UV 0 44 1 6)
        east  = FaceObj (Make-UV 112 44 8 6)
        west  = FaceObj (Make-UV 0 44 8 6)
        up    = FaceObj (Make-UV 0 44 1 8)
        down  = FaceObj (Make-UV 0 44 1 8)
    })))
    [void]$els.Add((Make-Elem "vent_brass_w" @(1.0, 2.0, 6.5) @(1.5, 5.0, 10.5) ([ordered]@{
        north = FaceObj (Make-UV 0 44 1 6)
        south = FaceObj (Make-UV 0 44 1 6)
        west  = FaceObj (Make-UV 112 44 8 6)
        east  = FaceObj (Make-UV 0 44 8 6)
        up    = FaceObj (Make-UV 0 44 1 8)
        down  = FaceObj (Make-UV 0 44 1 8)
    })))
    # Side copper power conduits exiting rear corners
    [void]$els.Add((Make-Elem "conduit_e" @(14.5, 1.5, 11.5) @(15.0, 2.0, 14.0) (BoxFaces @(14.5, 1.5, 11.5) @(15.0, 2.0, 14.0) 90 44)))
    [void]$els.Add((Make-Elem "conduit_e_up" @(14.5, 2.0, 13.0) @(15.0, 5.5, 13.5) (BoxFaces @(14.5, 2.0, 13.0) @(15.0, 5.5, 13.5) 90 44)))
    [void]$els.Add((Make-Elem "conduit_w" @(1.0, 1.5, 11.5) @(1.5, 2.0, 14.0) (BoxFaces @(1.0, 1.5, 11.5) @(1.5, 2.0, 14.0) 90 44)))
    [void]$els.Add((Make-Elem "conduit_w_up" @(1.0, 2.0, 13.0) @(1.5, 5.5, 13.5) (BoxFaces @(1.0, 2.0, 13.0) @(1.5, 5.5, 13.5) 90 44)))

    # Top burnished brass trim band + desktop dark slate slab
    [void]$els.Add((Make-Elem "brass_trim_top" @(1.0, 6.0, 2.0) @(15.0, 6.5, 14.5) (BoxFaces @(1.0, 6.0, 2.0) @(15.0, 6.5, 14.5) 0 44) -inflate (-0.012)))
    [void]$els.Add((Make-Elem "desktop_slab"   @(1.0, 6.5, 2.0) @(15.0, 7.0, 14.5) ([ordered]@{
        north = FaceObj (Make-UV 62 44 28 1)
        south = FaceObj (Make-UV 62 44 28 1)
        east  = FaceObj (Make-UV 62 44 25 1)
        west  = FaceObj (Make-UV 62 44 25 1)
        up    = FaceObj (Make-UV 45 0 28 25)
        down  = FaceObj (Make-UV 32 44 28 25)
    })))

    # === 2. DESKTOP KEYBOARD & BRASS TRACKPAD ===
    # Pivot on FRONT edge z=2.5 so back rises UP and front rests cleanly on desktop with zero clipping!
    $kbRot = [ordered]@{ angle = -22.5; axis = "x"; origin = @(6.0, 7.0, 2.5) }
    [void]$els.Add((Make-Elem "keyboard" @(2.5, 7.0, 2.5) @(9.5, 7.5, 5.5) ([ordered]@{
        north = FaceObj (Make-UV 62 44 14 1)
        south = FaceObj (Make-UV 62 44 14 1)
        east  = FaceObj (Make-UV 62 44 6 1)
        west  = FaceObj (Make-UV 62 44 6 1)
        up    = FaceObj (Make-UV 52 28 14 6)
        down  = FaceObj (Make-UV 32 44 14 6)
    }) -rot $kbRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "trackpad" @(11.0, 7.0, 3.0) @(13.5, 7.5, 5.5) ([ordered]@{
        north = FaceObj (Make-UV 0 44 5 1)
        south = FaceObj (Make-UV 0 44 5 1)
        east  = FaceObj (Make-UV 0 44 5 1)
        west  = FaceObj (Make-UV 0 44 5 1)
        up    = FaceObj (Make-UV 68 28 5 5)
        down  = FaceObj (Make-UV 0 44 5 5)
    })))

    # === 3. ARTICULATED STEEL-AND-BRASS MONITOR STAND ===
    [void]$els.Add((Make-Elem "stand_base" @(6.0, 7.0, 9.0) @(10.0, 7.5, 12.5) (BoxFaces @(6.0, 7.0, 9.0) @(10.0, 7.5, 12.5) 0 44)))
    $armRot = [ordered]@{ angle = 22.5; axis = "x"; origin = @(8.0, 7.5, 10.75) }
    [void]$els.Add((Make-Elem "stand_arm_low" @(7.0, 7.5, 10.0) @(9.0, 10.5, 11.5) (BoxFaces @(7.0, 7.5, 10.0) @(9.0, 10.5, 11.5) 62 44) -rot $armRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "stand_joint_brass" @(7.0, 9.5, 10.5) @(9.0, 11.0, 12.0) (BoxFaces @(7.0, 9.5, 10.5) @(9.0, 11.0, 12.0) 0 44) -inflate (-0.016)))
    [void]$els.Add((Make-Elem "stand_arm_hi" @(7.0, 11.0, 10.0) @(9.0, 13.0, 11.5) (BoxFaces @(7.0, 11.0, 10.0) @(9.0, 13.0, 11.5) 62 44)))
    [void]$els.Add((Make-Elem "stand_yoke" @(5.0, 10.5, 9.0) @(11.0, 12.0, 10.5) (BoxFaces @(5.0, 10.5, 9.0) @(11.0, 12.0, 10.5) 0 44) -inflate (-0.020)))

    # === 4. DUAL CONCAVE WRAP-AROUND MONITORS (-22.5 deg on -X, +22.5 deg on +X!) ===
    # Origin [8.0, 11.0, 8.5]: outer wings wrap FORWARD (-Z) toward trader!
    $rotR = [ordered]@{ angle = -22.5; axis = "y"; origin = @(8.0, 11.0, 8.5) } # x < 8 (viewer RIGHT)
    $rotL = [ordered]@{ angle =  22.5; axis = "y"; origin = @(8.0, 11.0, 8.5) } # x > 8 (viewer LEFT)

    # Viewer-Right Monitor (-X side: x 0.5..7.5)
    [void]$els.Add((Make-Elem "mon_r_body" @(0.5, 8.5, 7.5) @(7.5, 14.0, 9.0) (BoxFaces @(0.5, 8.5, 7.5) @(7.5, 14.0, 9.0) 32 44) -rot $rotR -inflate (-0.008)))
    # Brass corner bumper clips on Monitor R
    [void]$els.Add((Make-Elem "mon_r_c1" @(0.5, 13.0, 7.0) @(1.5, 14.0, 8.0) (BoxFaces @(0.5, 13.0, 7.0) @(1.5, 14.0, 8.0) 0 44) -rot $rotR))
    [void]$els.Add((Make-Elem "mon_r_c2" @(6.5, 13.0, 7.0) @(7.5, 14.0, 8.0) (BoxFaces @(6.5, 13.0, 7.0) @(7.5, 14.0, 8.0) 0 44) -rot $rotR))
    [void]$els.Add((Make-Elem "mon_r_c3" @(0.5, 8.5,  7.0) @(1.5, 9.5,  8.0) (BoxFaces @(0.5, 8.5,  7.0) @(1.5, 9.5,  8.0) 0 44) -rot $rotR))
    [void]$els.Add((Make-Elem "mon_r_c4" @(6.5, 8.5,  7.0) @(7.5, 9.5,  8.0) (BoxFaces @(6.5, 8.5,  7.0) @(7.5, 9.5,  8.0) 0 44) -rot $rotR))
    # Screen R (6.5 x 4.5 vox = 13x9 px!)
    [void]$els.Add((Make-Elem "screen_r" @(1.0, 9.0, 7.0) @(7.5, 13.5, 7.5) ([ordered]@{
        north = FaceObj (Make-UV 0 28 13 9)
        south = FaceObj (Make-UV 32 44 13 9)
        east  = FaceObj (Make-UV 32 44 1 9)
        west  = FaceObj (Make-UV 32 44 1 9)
        up    = FaceObj (Make-UV 32 44 13 1)
        down  = FaceObj (Make-UV 32 44 13 1)
    }) -rot $rotR -light $glowLight -inflate (-0.012)))
    # Frame bezel inner strip so screen is framed on all 4 sides cleanly (bump outer edge slightly left!)
    # Adjusting screen_r x to 1.0..7.0 (12x9) -> Wait: use 1.0..7.0 would violate UV 13x9; keep 1.0..7.5 and add thin outer lip!
    # Actually better: body is 0.5..7.5, screen is 0.75? No, shift c1..c4 slightly flush and screen sits nicely inside at 1.0..7.5!

    # Viewer-Left Monitor (+X side: x 8.5..15.5)
    [void]$els.Add((Make-Elem "mon_l_body" @(8.5, 8.5, 7.5) @(15.5, 14.0, 9.0) (BoxFaces @(8.5, 8.5, 7.5) @(15.5, 14.0, 9.0) 32 44) -rot $rotL -inflate (-0.008)))
    # Brass corner bumper clips on Monitor L
    [void]$els.Add((Make-Elem "mon_l_c1" @(8.5,  13.0, 7.0) @(9.5,  14.0, 8.0) (BoxFaces @(8.5,  13.0, 7.0) @(9.5,  14.0, 8.0) 0 44) -rot $rotL))
    [void]$els.Add((Make-Elem "mon_l_c2" @(14.5, 13.0, 7.0) @(15.5, 14.0, 8.0) (BoxFaces @(14.5, 13.0, 7.0) @(15.5, 14.0, 8.0) 0 44) -rot $rotL))
    [void]$els.Add((Make-Elem "mon_l_c3" @(8.5,  8.5,  7.0) @(9.5,  9.5,  8.0) (BoxFaces @(8.5,  8.5,  7.0) @(9.5,  9.5,  8.0) 0 44) -rot $rotL))
    [void]$els.Add((Make-Elem "mon_l_c4" @(14.5, 8.5,  7.0) @(15.5, 9.5,  8.0) (BoxFaces @(14.5, 8.5,  7.0) @(15.5, 9.5,  8.0) 0 44) -rot $rotL))
    # Screen L (6.5 x 4.5 vox = 13x9 px!)
    [void]$els.Add((Make-Elem "screen_l" @(8.5, 9.0, 7.0) @(15.0, 13.5, 7.5) ([ordered]@{
        north = FaceObj (Make-UV 16 28 13 9)
        south = FaceObj (Make-UV 32 44 13 9)
        east  = FaceObj (Make-UV 32 44 1 9)
        west  = FaceObj (Make-UV 32 44 1 9)
        up    = FaceObj (Make-UV 32 44 13 1)
        down  = FaceObj (Make-UV 32 44 13 1)
    }) -rot $rotL -light $glowLight -inflate (-0.012)))

    # === 5. OVERHEAD BRASS-FRAMED EMERALD TICKER BAR ===
    [void]$els.Add((Make-Elem "ticker_riser" @(7.5, 12.5, 10.5) @(8.5, 15.0, 11.5) (BoxFaces @(7.5, 12.5, 10.5) @(8.5, 15.0, 11.5) 0 44)))
    [void]$els.Add((Make-Elem "ticker_arm_back" @(3.0, 15.0, 10.0) @(13.0, 15.5, 11.0) (BoxFaces @(3.0, 15.0, 10.0) @(13.0, 15.5, 11.0) 0 44)))
    # Side brass end-cap brackets extending forward to hold ticker bar
    [void]$els.Add((Make-Elem "ticker_cap_w" @(2.5, 14.5, 8.5) @(3.5, 16.5, 10.5) (BoxFaces @(2.5, 14.5, 8.5) @(3.5, 16.5, 10.5) 0 44)))
    [void]$els.Add((Make-Elem "ticker_cap_e" @(12.5, 14.5, 8.5) @(13.5, 16.5, 10.5) (BoxFaces @(12.5, 14.5, 8.5) @(13.5, 16.5, 10.5) 0 44)))
    # Top & bottom brass rails framing the glowing emerald ticker screen
    [void]$els.Add((Make-Elem "ticker_rail_top" @(3.5, 16.0, 8.5) @(12.5, 16.5, 9.5) (BoxFaces @(3.5, 16.0, 8.5) @(12.5, 16.5, 9.5) 0 44)))
    [void]$els.Add((Make-Elem "ticker_rail_bot" @(3.5, 14.0, 8.5) @(12.5, 14.5, 9.5) (BoxFaces @(3.5, 14.0, 8.5) @(12.5, 14.5, 9.5) 0 44)))
    # Glowing emerald stock ticker display (9.0 x 1.5 vox = 18x3 px! Solid dark steel back face!)
    [void]$els.Add((Make-Elem "stonks_ticker" @(3.5, 14.5, 8.5) @(12.5, 16.0, 9.5) ([ordered]@{
        north = FaceObj (Make-UV 32 28 18 3)
        south = FaceObj (Make-UV 32 44 18 3)
        east  = FaceObj (Make-UV 0 44 2 3)
        west  = FaceObj (Make-UV 0 44 2 3)
        up    = FaceObj (Make-UV 0 44 18 2)
        down  = FaceObj (Make-UV 0 44 18 2)
    }) -light $glowLight -inflate (-0.008)))

    $model = [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/$atlasName"
            "particle" = "tomyen:block/$atlasName"
        }
        elements = @($els)
        display = [ordered]@{
            gui    = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
            ground = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed  = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
        }
    }
    Audit-Model $model "vc_terminal_$state"
    $json = $model | ConvertTo-Json -Depth 12
    $outJson = Join-Path $ModOutDir "vc_terminal_$state.json"
    [System.IO.File]::WriteAllText($outJson, $json, [System.Text.UTF8Encoding]::new($false))
    Write-Host "Wrote $outJson" -ForegroundColor Cyan
}

Paint-VcAtlas "on"  (Join-Path $TexOutDir "vc_terminal_atlas.png")
Paint-VcAtlas "off" (Join-Path $TexOutDir "vc_terminal_off_atlas.png")

Build-VcModel "on"  "vc_terminal_atlas"
Build-VcModel "off" "vc_terminal_off_atlas"
