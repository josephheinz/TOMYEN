# ==============================================================================
# Build script for TOMYEN block family: cluster_terminal (off, on, alert)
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

function Paint-TerminalScreen {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$state)
    # rw=13, rh=10 (6.5 x 5.0 voxels)
    if ($state -eq "off") {
        Paint-Screen $bmp $rx $ry $rw $rh -bgDark "#0c1116" -bgMid "#151d26" -sheen "#233040" -glowMid "#151d26" -glowHi "#1b2530" -scanlines $false
        for ($i = 2; $i -lt 7; $i++) { Set-Px $bmp ($rx + $i) ($ry + 2) (HexColor "#2c3d4f") }
        Set-Px $bmp ($rx + 2) ($ry + 3) (HexColor "#253445")
        return
    }
    if ($state -eq "alert") {
        Paint-Screen $bmp $rx $ry $rw $rh -bgDark "#290a0d" -bgMid "#421114" -sheen "#5c1a1c" -glowMid "#d9362b" -glowHi "#ff9c42" -scanlines $false
        $cRed = HexColor "#f03e30"
        $cAmb = HexColor "#ffb43b"
        $cWht = HexColor "#fff0a6"
        $cDrk = HexColor "#5e1518"
        # Top/bottom warning chevron stripes
        for ($i = 1; $i -lt ($rw - 1); $i++) {
            Set-Px $bmp ($rx + $i) ($ry + 1) $(if ($i % 2 -eq 0) { $cAmb } else { $cDrk })
            Set-Px $bmp ($rx + $i) ($ry + 8) $(if ($i % 2 -eq 1) { $cAmb } else { $cDrk })
        }
        # Big centered exclamation triangle icon
        $cx = $rx + 6
        Set-Px $bmp $cx ($ry + 3) $cWht
        Set-Px $bmp $cx ($ry + 4) $cWht
        Set-Px $bmp $cx ($ry + 5) $cAmb
        Set-Px $bmp $cx ($ry + 7) $cWht
        # Flanking alert bars
        Set-Px $bmp ($rx + 2) ($ry + 4) $cRed; Set-Px $bmp ($rx + 3) ($ry + 4) $cRed
        Set-Px $bmp ($rx + 9) ($ry + 4) $cRed; Set-Px $bmp ($rx + 10) ($ry + 4) $cRed
        Set-Px $bmp ($rx + 2) ($ry + 6) $cAmb; Set-Px $bmp ($rx + 3) ($ry + 6) $cRed
        Set-Px $bmp ($rx + 9) ($ry + 6) $cRed; Set-Px $bmp ($rx + 10) ($ry + 6) $cAmb
        return
    }
    # _on state: Crisp emerald-cyan cluster telemetry readout
    Paint-Screen $bmp $rx $ry $rw $rh -bgDark "#0a1f1e" -bgMid "#10302e" -sheen "#1a4742" -glowMid "#26c49f" -glowHi "#87ffe0" -scanlines $false
    $cG = HexColor "#2fd4a8"
    $cH = HexColor "#99ffe4"
    $cD = HexColor "#1a6354"
    # Header bar
    for ($i = 2; $i -le 10; $i++) { Set-Px $bmp ($rx + $i) ($ry + 2) $cH }
    # Code / telemetry bars
    for ($i = 2; $i -le 7; $i++)  { Set-Px $bmp ($rx + $i) ($ry + 4) $cG }
    for ($i = 2; $i -le 9; $i++)  { Set-Px $bmp ($rx + $i) ($ry + 5) $cD }
    for ($i = 2; $i -le 6; $i++)  { Set-Px $bmp ($rx + $i) ($ry + 6) $cG }
    Set-Px $bmp ($rx + 8) ($ry + 6) $cH
    for ($i = 2; $i -le 4; $i++)  { Set-Px $bmp ($rx + $i) ($ry + 7) $cD }
    Set-Px $bmp ($rx + 9) ($ry + 7) $cG
    Set-Px $bmp ($rx + 10) ($ry + 7) $cH
}

function Paint-DialGauge {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$hot = $false)
    # rw=5, rh=4 (2.5 x 2.0 voxels)
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_BRASS -seed 77 -softBevel $true -diagSheen $false
    $bg  = HexColor "#e6dec8"
    $sh  = HexColor "#bfb69f"
    $red = HexColor "#b83028"
    $ndl = HexColor "#242830"
    for ($j = 1; $j -le ($rh - 2); $j++) {
        for ($i = 1; $i -le ($rw - 2); $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($j -eq 1) { $bg } else { $sh })
        }
    }
    Set-Px $bmp ($rx + 3) ($ry + 1) $red
    if ($hot) {
        Set-Px $bmp ($rx + 2) ($ry + 2) $ndl
        Set-Px $bmp ($rx + 3) ($ry + 1) (HexColor "#f03e30")
    } else {
        Set-Px $bmp ($rx + 2) ($ry + 2) $ndl
        Set-Px $bmp ($rx + 1) ($ry + 1) $ndl
    }
}

function Paint-KeyboardTop {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh)
    # rw=14, rh=5 (7.0 x 2.5 voxels)
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_FRAME -seed 42 -softBevel $true -diagSheen $false
    $kA = HexColor "#adb6c4"
    $kB = HexColor "#cfd6e0"
    $kD = HexColor "#292e36"
    for ($j = 1; $j -le 3; $j += 2) {
        for ($i = 1; $i -le 12; $i++) {
            if (($i % 2) -eq 1) { Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($j -eq 1) { $kB } else { $kA }) }
            else                { Set-Px $bmp ($rx + $i) ($ry + $j) $kD }
        }
    }
    # Spacebar highlight row
    for ($i = 4; $i -le 9; $i++) { Set-Px $bmp ($rx + $i) ($ry + 3) $kB }
}

function Paint-ClusterAtlas([string]$state, [string]$outPath) {
    $bmp = New-Atlas 128 128

    # Row 0 (y: 0..24): Large cabinet faces
    # [0,0, 24x10] Front desk cabinet (12.0 x 5.0 vox) with double access hatches
    Paint-JappaPlate $bmp 0 0 24 10 $P_DARK -seed 11 -rivets $true -panelSeam $true -aoBottom $true -aoTop $true
    # [26,0, 21x10] Desk side panels (10.5 x 5.0 vox)
    Paint-JappaPlate $bmp 26 0 21 10 $P_DARK -seed 12 -rivets $true -aoBottom $true -aoTop $true
    # [49,0, 24x14] Monitor back & cabinet large panels
    Paint-JappaPlate $bmp 49 0 24 14 $P_SLATE -seed 13 -rivets $true -diagSheen $true
    # [75,0, 26x24] Large base/top dark steel plates (13x12)
    Paint-JappaPlate $bmp 75 0 26 24 $P_DARK -seed 14 -rivets $true -diagSheen $true
    # [103,0, 24x22] Reusable frame steel (12x11)
    Paint-JappaPlate $bmp 103 0 24 22 $P_FRAME -seed 15 -rivets $false -diagSheen $true

    # Row 1 (y: 26..48): Bespoke Screen, Gauges, Keyboard, Kill Switch, Beacon
    # [0,26, 13x10] CRT Terminal Screen
    Paint-TerminalScreen $bmp 0 26 13 10 $state
    # [16,26, 5x4] Analog gauge top (normal)
    Paint-DialGauge $bmp 16 26 5 4 -hot ($state -eq "alert")
    # [23,26, 5x4] Analog gauge bottom (warm/hot)
    Paint-DialGauge $bmp 23 26 5 4 -hot $true
    # [30,26, 14x5] Mechanical keyboard top
    Paint-KeyboardTop $bmp 30 26 14 5
    # [46,26, 4x4] Kill switch button
    if ($state -eq "off") {
        Paint-JappaPlate $bmp 46 26 4 4 @("#3d1216","#571a1f","#73242a","#8f3239","#a84047") -seed 61 -softBevel $true
    } elseif ($state -eq "alert") {
        Paint-GlowCore $bmp 46 26 4 4 @("#991818","#de2c1f","#ff5e2b","#ffac42","#fff6b8")
    } else {
        Paint-GlowCore $bmp 46 26 4 4 @("#6b1418","#a82329","#e33b3b","#ff7666","#ffd4cc")
    }
    # [52,26, 4x4] Antenna beacon cube
    if ($state -eq "off") {
        Paint-JappaPlate $bmp 52 26 4 4 @("#381115","#4f181d","#692127","#822c33","#993840") -seed 62 -softBevel $true
    } elseif ($state -eq "alert") {
        Paint-GlowCore $bmp 52 26 4 4 @("#a61616","#e82e1e","#ff6529","#ffb545","#fff8c4")
    } else {
        Paint-GlowCore $bmp 52 26 4 4 @("#73161a","#b8252b","#ed3e3b","#ff7a6b","#ffdad4")
    }

    # Row 2 (y: 42..68): Brass louvers, side vents, brass trim, copper heatsink, steel mast
    # [0,42, 8x8] Brass louvered vent (4.0 x 4.0 vox)
    Paint-Vents $bmp 0 42 8 8 $P_BRASS -horizontal $true
    # [10,42, 8x7] West dark iron vent (4.0 x 3.5 vox)
    Paint-Vents $bmp 10 42 8 7 $P_FRAME -horizontal $true
    # [20,42, 26x18] Reusable brass trim & collars
    Paint-JappaPlate $bmp 20 42 26 18 $P_BRASS -seed 21 -rivets $false -diagSheen $true
    # [48,42, 24x22] Reusable copper heatsink fins
    Paint-JappaPlate $bmp 48 42 24 22 $P_COPPER -seed 22 -rivets $false -diagSheen $true
    # Vertical ribbing highlight on copper fins
    for ($i = 0; $i -lt 24; $i += 4) {
        for ($j = 1; $j -lt 21; $j++) {
            Set-Px $bmp (48 + $i) (42 + $j) (HexColor "#f0a97f")
        }
    }
    # [74,42, 24x22] Reusable bright steel (antenna/keys/bumpers)
    Paint-JappaPlate $bmp 74 42 24 22 $P_STEEL -seed 23 -rivets $false -diagSheen $true
    # [100,42, 26x22] Console deck slate
    Paint-JappaPlate $bmp 100 42 26 22 $P_SLATE -seed 24 -rivets $true -diagSheen $true

    # Row 3 (y: 70..96): Reusable dark frame & plinth borders
    Paint-JappaPlate $bmp 0 70 28 16 $P_FRAME -seed 31 -rivets $true -aoBottom $true
    Paint-JappaPlate $bmp 30 70 28 16 $P_DARK -seed 32 -rivets $true -aoBottom $true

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

function Build-ClusterModel([string]$state, [string]$atlasName) {
    $isLit = ($state -eq "on" -or $state -eq "alert")
    $scrLight = if ($isLit) { 12 } else { 0 }
    $btnLight = if ($state -eq "alert") { 15 } elseif ($state -eq "on") { 14 } else { 0 }

    $els = New-Object System.Collections.ArrayList

    # === 1. BASE PLINTH + STEEL CORNER BUMPERS (y: 0..2.0) ===
    [void]$els.Add((Make-Elem "plinth_base" @(1.5, 0.0, 2.0) @(14.5, 1.5, 14.0) (BoxFaces @(1.5, 0.0, 2.0) @(14.5, 1.5, 14.0) 0 70)))
    # 4 Steel reinforced corner gussets
    [void]$els.Add((Make-Elem "bump_ne" @(13.0, 0.0, 1.5) @(15.0, 1.5, 3.5) (BoxFaces @(13.0, 0.0, 1.5) @(15.0, 1.5, 3.5) 74 42)))
    [void]$els.Add((Make-Elem "bump_nw" @(1.0,  0.0, 1.5) @(3.0,  1.5, 3.5) (BoxFaces @(1.0,  0.0, 1.5) @(3.0,  1.5, 3.5) 74 42)))
    [void]$els.Add((Make-Elem "bump_se" @(13.0, 0.0, 12.5) @(15.0, 1.5, 14.5) (BoxFaces @(13.0, 0.0, 12.5) @(15.0, 1.5, 14.5) 74 42)))
    [void]$els.Add((Make-Elem "bump_sw" @(1.0,  0.0, 12.5) @(3.0,  1.5, 14.5) (BoxFaces @(1.0,  0.0, 12.5) @(3.0,  1.5, 14.5) 74 42)))
    [void]$els.Add((Make-Elem "plinth_collar" @(2.0, 1.5, 2.5) @(14.0, 2.0, 13.5) (BoxFaces @(2.0, 1.5, 2.5) @(14.0, 2.0, 13.5) 30 70)))

    # === 2. DESK CABINET BODY (y: 2.0..7.0) ===
    [void]$els.Add((Make-Elem "desk_body" @(2.0, 2.0, 3.0) @(14.0, 7.0, 13.5) ([ordered]@{
        north = FaceObj (Make-UV 0 0 24 10)
        south = FaceObj (Make-UV 0 0 24 10)
        east  = FaceObj (Make-UV 26 0 21 10)
        west  = FaceObj (Make-UV 26 0 21 10)
        up    = FaceObj (Make-UV 75 0 24 21)
        down  = FaceObj (Make-UV 75 0 24 21)
    })))
    # Side recessed lower vents (desk)
    [void]$els.Add((Make-Elem "desk_vent_e" @(14.0, 2.5, 8.5) @(14.5, 6.0, 12.5) ([ordered]@{
        north = FaceObj (Make-UV 103 0 1 7)
        south = FaceObj (Make-UV 103 0 1 7)
        east  = FaceObj (Make-UV 10 42 8 7)
        west  = FaceObj (Make-UV 103 0 8 7)
        up    = FaceObj (Make-UV 103 0 1 8)
        down  = FaceObj (Make-UV 103 0 1 8)
    })))
    [void]$els.Add((Make-Elem "desk_vent_w" @(1.5, 2.5, 8.5) @(2.0, 6.0, 12.5) ([ordered]@{
        north = FaceObj (Make-UV 103 0 1 7)
        south = FaceObj (Make-UV 103 0 1 7)
        west  = FaceObj (Make-UV 10 42 8 7)
        east  = FaceObj (Make-UV 103 0 8 7)
        up    = FaceObj (Make-UV 103 0 1 8)
        down  = FaceObj (Make-UV 103 0 1 8)
    })))

    # === 3. UPPER MONITOR HOUSING (West/-X side: 2.0..10.5) & GLARE HOOD ===
    [void]$els.Add((Make-Elem "monitor_core" @(2.0, 7.0, 6.0) @(10.5, 14.0, 13.5) ([ordered]@{
        north = FaceObj (Make-UV 103 0 17 14)
        south = FaceObj (Make-UV 49 0 17 14)
        east  = FaceObj (Make-UV 49 0 15 14)
        west  = FaceObj (Make-UV 49 0 15 14)
        up    = FaceObj (Make-UV 49 0 17 15)
        down  = FaceObj (Make-UV 49 0 17 15)
    })))
    [void]$els.Add((Make-Elem "monitor_cap" @(2.5, 14.0, 6.5) @(10.0, 14.5, 13.0) (BoxFaces @(2.5, 14.0, 6.5) @(10.0, 14.5, 13.0) 103 0)))

    # Protruding CRT Glare Hood (z: 4.0..6.0)
    [void]$els.Add((Make-Elem "hood_top" @(2.0, 13.0, 4.0) @(10.5, 14.0, 6.0) (BoxFaces @(2.0, 13.0, 4.0) @(10.5, 14.0, 6.0) 103 0)))
    [void]$els.Add((Make-Elem "hood_w"   @(2.0, 7.0, 4.5)  @(3.0, 13.0, 6.0)  (BoxFaces @(2.0, 7.0, 4.5)  @(3.0, 13.0, 6.0)  103 0)))
    [void]$els.Add((Make-Elem "hood_e"   @(9.5, 7.0, 4.5)  @(10.5, 13.0, 6.0) (BoxFaces @(9.5, 7.0, 4.5)  @(10.5, 13.0, 6.0) 103 0)))
    [void]$els.Add((Make-Elem "hood_bot" @(3.0, 7.0, 5.0)  @(9.5, 8.0, 6.0)   (BoxFaces @(3.0, 7.0, 5.0)  @(9.5, 8.0, 6.0)   103 0)))

    # Recessed Emissive CRT Screen (6.5 x 5.0 vox = 13x10 px)
    [void]$els.Add((Make-Elem "terminal_screen" @(3.0, 8.0, 5.5) @(9.5, 13.0, 6.0) ([ordered]@{
        north = FaceObj (Make-UV 0 26 13 10)
        south = FaceObj (Make-UV 75 0 13 10)
        east  = FaceObj (Make-UV 103 0 1 10)
        west  = FaceObj (Make-UV 103 0 1 10)
        up    = FaceObj (Make-UV 103 0 13 1)
        down  = FaceObj (Make-UV 103 0 13 1)
    }) -light $scrLight -inflate (-0.008)))

    # West side vent on monitor housing
    [void]$els.Add((Make-Elem "mon_vent_w" @(1.5, 8.5, 7.5) @(2.0, 12.0, 11.5) ([ordered]@{
        north = FaceObj (Make-UV 103 0 1 7)
        south = FaceObj (Make-UV 103 0 1 7)
        west  = FaceObj (Make-UV 10 42 8 7)
        east  = FaceObj (Make-UV 103 0 8 7)
        up    = FaceObj (Make-UV 103 0 1 8)
        down  = FaceObj (Make-UV 103 0 1 8)
    })))

    # === 4. RIGHT INSTRUMENT TOWER (East/+X side: 10.5..14.0) ===
    [void]$els.Add((Make-Elem "tower_body" @(10.5, 7.0, 5.5) @(14.0, 13.0, 13.5) ([ordered]@{
        north = FaceObj (Make-UV 100 42 7 12)
        south = FaceObj (Make-UV 49 0 7 12)
        east  = FaceObj (Make-UV 49 0 16 12)
        west  = FaceObj (Make-UV 49 0 16 12)
        up    = FaceObj (Make-UV 100 42 7 16)
        down  = FaceObj (Make-UV 100 42 7 16)
    })))
    # Two stacked round brass analog dial gauges on North face of tower
    [void]$els.Add((Make-Elem "gauge_top" @(11.0, 10.5, 5.0) @(13.5, 12.5, 5.5) ([ordered]@{
        north = FaceObj (Make-UV 16 26 5 4)
        south = FaceObj (Make-UV 20 42 5 4)
        east  = FaceObj (Make-UV 20 42 1 4)
        west  = FaceObj (Make-UV 20 42 1 4)
        up    = FaceObj (Make-UV 20 42 5 1)
        down  = FaceObj (Make-UV 20 42 5 1)
    })))
    [void]$els.Add((Make-Elem "gauge_bot" @(11.0, 8.0, 5.0) @(13.5, 10.0, 5.5) ([ordered]@{
        north = FaceObj (Make-UV 23 26 5 4)
        south = FaceObj (Make-UV 20 42 5 4)
        east  = FaceObj (Make-UV 20 42 1 4)
        west  = FaceObj (Make-UV 20 42 1 4)
        up    = FaceObj (Make-UV 20 42 5 1)
        down  = FaceObj (Make-UV 20 42 5 1)
    })))
    # Big Brass Louvered Vent on East (+X) side of tower!
    [void]$els.Add((Make-Elem "tower_vent_brass" @(14.0, 8.0, 7.5) @(14.5, 12.0, 11.5) ([ordered]@{
        north = FaceObj (Make-UV 20 42 1 8)
        south = FaceObj (Make-UV 20 42 1 8)
        east  = FaceObj (Make-UV 0 42 8 8)
        west  = FaceObj (Make-UV 20 42 8 8)
        up    = FaceObj (Make-UV 20 42 1 8)
        down  = FaceObj (Make-UV 20 42 1 8)
    })))

    # === 5. ANGLED KEYBOARD DECK & EMERGENCY KILL SWITCH (-22.5 deg X) ===
    [void]$els.Add((Make-Elem "deck_support" @(2.0, 5.0, 2.0) @(14.0, 7.0, 5.5) (BoxFaces @(2.0, 5.0, 2.0) @(14.0, 7.0, 5.5) 30 70) -inflate (-0.012)))
    $deckRot = [ordered]@{ angle = -22.5; axis = "x"; origin = @(8.0, 7.0, 5.0) }
    [void]$els.Add((Make-Elem "console_deck" @(1.5, 6.0, 1.5) @(14.5, 7.5, 5.5) (BoxFaces @(1.5, 6.0, 1.5) @(14.5, 7.5, 5.5) 100 42) -rot $deckRot -inflate (-0.008)))
    # Mechanical keyboard plate (7.0 x 2.5 vox = 14x5 px)
    [void]$els.Add((Make-Elem "keyboard_plate" @(2.5, 7.5, 2.0) @(9.5, 8.0, 4.5) ([ordered]@{
        north = FaceObj (Make-UV 103 0 14 1)
        south = FaceObj (Make-UV 103 0 14 1)
        east  = FaceObj (Make-UV 103 0 5 1)
        west  = FaceObj (Make-UV 103 0 5 1)
        up    = FaceObj (Make-UV 30 26 14 5)
        down  = FaceObj (Make-UV 103 0 14 5)
    }) -rot $deckRot -inflate (-0.008)))
    # Brass collar base for Emergency Kill Switch
    [void]$els.Add((Make-Elem "kill_collar" @(10.5, 7.5, 2.0) @(13.5, 8.0, 4.5) (BoxFaces @(10.5, 7.5, 2.0) @(13.5, 8.0, 4.5) 20 42) -rot $deckRot -inflate (-0.008)))
    # Glowing Red Emergency Kill Switch button!
    [void]$els.Add((Make-Elem "kill_switch_btn" @(11.0, 8.0, 2.5) @(13.0, 9.0, 4.0) ([ordered]@{
        north = FaceObj (Make-UV 46 26 4 2)
        south = FaceObj (Make-UV 46 26 4 2)
        east  = FaceObj (Make-UV 46 26 3 2)
        west  = FaceObj (Make-UV 46 26 3 2)
        up    = FaceObj (Make-UV 46 26 4 3)
        down  = FaceObj (Make-UV 46 26 4 3)
    }) -rot $deckRot -light $btnLight))

    # === 6. STEPPED RADIO ANTENNA MAST (centered at x=12.0, z=10.5!) ===
    [void]$els.Add((Make-Elem "ant_base_brass" @(11.0, 13.0, 9.5) @(13.0, 14.0, 11.5) (BoxFaces @(11.0, 13.0, 9.5) @(13.0, 14.0, 11.5) 20 42)))
    [void]$els.Add((Make-Elem "ant_lower"      @(11.5, 14.0, 10.0) @(12.5, 16.0, 11.0) (BoxFaces @(11.5, 14.0, 10.0) @(12.5, 16.0, 11.0) 103 0)))
    [void]$els.Add((Make-Elem "ant_ring_brass" @(11.0, 15.5, 9.5) @(13.0, 16.0, 11.5) (BoxFaces @(11.0, 15.5, 9.5) @(13.0, 16.0, 11.5) 20 42) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "ant_upper"      @(11.5, 16.0, 10.0) @(12.5, 18.5, 11.0) (BoxFaces @(11.5, 16.0, 10.0) @(12.5, 18.5, 11.0) 74 42)))
    [void]$els.Add((Make-Elem "antenna_tip"    @(11.0, 18.5, 9.5) @(13.0, 20.5, 11.5) ([ordered]@{
        north = FaceObj (Make-UV 52 26 4 4)
        south = FaceObj (Make-UV 52 26 4 4)
        east  = FaceObj (Make-UV 52 26 4 4)
        west  = FaceObj (Make-UV 52 26 4 4)
        up    = FaceObj (Make-UV 52 26 4 4)
        down  = FaceObj (Make-UV 52 26 4 4)
    }) -light $btnLight))

    # === 7. REAR VERTICAL COPPER HEATSINK FIN ARRAY (6 extruded ribs!) ===
    [void]$els.Add((Make-Elem "hs_plate" @(2.5, 2.5, 13.5) @(13.5, 13.0, 14.0) (BoxFaces @(2.5, 2.5, 13.5) @(13.5, 13.0, 14.0) 30 70)))
    foreach ($fx in @(3.0, 5.0, 7.0, 9.0, 11.0, 13.0)) {
        [void]$els.Add((Make-Elem ("hs_fin_" + [int]$fx) @($fx, 2.5, 14.0) @(($fx + 0.5), 13.0, 15.0) (BoxFaces @($fx, 2.5, 14.0) @(($fx + 0.5), 13.0, 15.0) 48 42)))
    }

    $model = [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/$atlasName"
            "particle" = "tomyen:block/$atlasName"
        }
        elements = @($els)
        display = [ordered]@{
            gui                  = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0);   scale = @(0.625, 0.625, 0.625) }
            ground               = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 3, 0);   scale = @(0.25, 0.25, 0.25) }
            fixed                = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 0, 0);   scale = @(0.5, 0.5, 0.5) }
            thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0);  translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
            firstperson_righthand= [ordered]@{ rotation = @(0, 45, 0);   translation = @(0, 0, 0);   scale = @(0.4, 0.4, 0.4) }
            firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0);  translation = @(0, 0, 0);   scale = @(0.4, 0.4, 0.4) }
        }
    }
    Audit-Model $model "cluster_terminal_$state"
    $json = $model | ConvertTo-Json -Depth 12
    $outJson = Join-Path $ModOutDir "cluster_terminal_$state.json"
    [System.IO.File]::WriteAllText($outJson, $json, [System.Text.UTF8Encoding]::new($false))
    Write-Host "Wrote $outJson" -ForegroundColor Cyan
}

Paint-ClusterAtlas "on"    (Join-Path $TexOutDir "cluster_terminal_atlas.png")
Paint-ClusterAtlas "off"   (Join-Path $TexOutDir "cluster_terminal_off_atlas.png")
Paint-ClusterAtlas "alert" (Join-Path $TexOutDir "cluster_terminal_alert_atlas.png")

Build-ClusterModel "on"    "cluster_terminal_atlas"
Build-ClusterModel "off"   "cluster_terminal_off_atlas"
Build-ClusterModel "alert" "cluster_terminal_alert_atlas"
