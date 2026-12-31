# ==============================================================================
# Build script for TOMYEN block family: ai_kiosk (off, on, glitch)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# Palette aliases
$P_DARK   = $script:PAL_IRON_DARK
$P_FRAME  = $script:PAL_IRON_FRAME
$P_STEEL  = $script:PAL_STEEL_BRIGHT
$P_SLATE  = $script:PAL_SLATE_ARMOR
$P_BRASS  = $script:PAL_BRASS
$P_COPPER = $script:PAL_COPPER

function Paint-KioskScreen {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$state)
    # rw=18, rh=12 (9.0 x 6.0 voxels)
    if ($state -eq "off") {
        Paint-Screen $bmp $rx $ry $rw $rh -bgDark "#0d1218" -bgMid "#161f29" -sheen "#243242" -glowMid "#161f29" -glowHi "#1c2733" -scanlines $false
        # Soft diagonal CRT reflection glint
        for ($i = 2; $i -lt 9; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + 2) (HexColor "#2d3f52")
        }
        Set-Px $bmp ($rx + 2) ($ry + 3) (HexColor "#2d3f52")
        Set-Px $bmp ($rx + 3) ($ry + 3) (HexColor "#243242")
        return
    }
    if ($state -eq "glitch") {
        Paint-Screen $bmp $rx $ry $rw $rh -bgDark "#1a0b24" -bgMid "#291138" -sheen "#3d1a52" -glowMid "#9e2ec4" -glowHi "#ff66ea" -scanlines $false
        $cMag  = HexColor "#e040fb"
        $cPink = HexColor "#ff94f5"
        $cCyn  = HexColor "#38f0e8"
        $cCyb  = HexColor "#129199"
        $cBlk  = HexColor "#12061c"
        # Corrupted horizontal tear bands
        for ($i = 1; $i -lt ($rw - 1); $i++) {
            Set-Px $bmp ($rx + $i) ($ry + 2) $(if ($i % 3 -eq 0) { $cCyn } else { $cMag })
            Set-Px $bmp ($rx + $i) ($ry + 6) $(if ($i % 2 -eq 0) { $cPink } else { $cBlk })
            Set-Px $bmp ($rx + $i) ($ry + 9) $(if ($i % 4 -lt 2) { $cCyb } else { $cMag })
        }
        # Glitchy jagged waveform & broken UI box
        $wave = @(4,5,3,6,2,7,3,5,4,8,3,4,6,3,5,4)
        for ($i = 1; $i -lt ($rw - 1); $i++) {
            $wy = $wave[$i - 1]
            Set-Px $bmp ($rx + $i) ($ry + $wy) $(if ($i % 3 -eq 1) { $cCyn } else { $cPink })
            if (($i % 5) -eq 0) { Set-Px $bmp ($rx + $i) ($ry + $wy - 1) $cMag }
        }
        # Corner error block
        for ($i = 12; $i -le 15; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + 8) $cCyn
            Set-Px $bmp ($rx + $i) ($ry + 10) $cMag
        }
        return
    }
    # Active _on state: Crisp cyan/emerald AI neural waveform CRT
    Paint-Screen $bmp $rx $ry $rw $rh -bgDark "#0c1d24" -bgMid "#122b33" -sheen "#1d454f" -glowMid "#1aa8a8" -glowHi "#7ef7eb" -scanlines $false
    $cBorder = HexColor "#236b73"
    $cWaveD  = HexColor "#24b8a8"
    $cWaveM  = HexColor "#4cf2dc"
    $cWaveH  = HexColor "#c7fff7"
    $cDim    = HexColor "#1b535e"
    # Header status bar
    for ($i = 2; $i -le 8; $i++)  { Set-Px $bmp ($rx + $i) ($ry + 2) $cWaveM }
    for ($i = 12; $i -le 15; $i++){ Set-Px $bmp ($rx + $i) ($ry + 2) $cDim }
    Set-Px $bmp ($rx + 15) ($ry + 2) $cWaveH
    # Central waveform frame ticks
    for ($i = 2; $i -le 15; $i++) {
        Set-Px $bmp ($rx + $i) ($ry + 3) $cBorder
        Set-Px $bmp ($rx + $i) ($ry + 8) $cBorder
    }
    # AI heartbeat / voice waveform centered cleanly on row 5..6
    for ($i = 2; $i -le 15; $i++) { Set-Px $bmp ($rx + $i) ($ry + 6) $cDim }
    $wy = @(6, 6, 5, 6, 4, 5, 6, 7, 5, 4, 6, 6, 5, 6)
    for ($k = 0; $k -lt $wy.Count; $k++) {
        $px = $rx + 2 + $k
        $py = $ry + $wy[$k]
        $isPeak = ($wy[$k] -eq 4 -or $wy[$k] -eq 7)
        Set-Px $bmp $px $py $(if ($isPeak) { $cWaveH } else { $cWaveM })
    }
    # Bottom prompt lines + mini card
    for ($i = 2; $i -le 7; $i++)  { Set-Px $bmp ($rx + $i) ($ry + 9) $cWaveD }
    for ($i = 2; $i -le 5; $i++)  { Set-Px $bmp ($rx + $i) ($ry + 10) $cBorder }
    for ($i = 11; $i -le 15; $i++){ Set-Px $bmp ($rx + $i) ($ry + 9) $cWaveM }
    for ($i = 11; $i -le 15; $i++){ Set-Px $bmp ($rx + $i) ($ry + 10) $cDim }
}

function Paint-KioskKeypadDeck {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh)
    # rw=22, rh=6 (11.0 x 3.0 voxels)
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_FRAME -seed 14 -softBevel $true -diagSheen $false
    $kDark = HexColor "#262b33"
    $kKey  = HexColor "#9ca6b5"
    $kHi   = HexColor "#cbd3de"
    $kAmb  = HexColor "#d99b38"
    $kSlot = HexColor "#15191f"
    $kPap  = HexColor "#dedad0"
    $kPapS = HexColor "#b5b0a4"
    # Left keypad grid (3 rows x 4 cols)
    for ($r = 0; $r -lt 2; $r++) {
        for ($c = 0; $c -lt 4; $c++) {
            $kx = $rx + 2 + $c * 2
            $ky = $ry + 1 + $r * 2
            Set-Px $bmp $kx $ky $kHi
            Set-Px $bmp ($kx + 1) $ky $kDark
        }
    }
    # Amber confirm button
    Set-Px $bmp ($rx + 10) ($ry + 1) $kAmb
    Set-Px $bmp ($rx + 10) ($ry + 2) (HexColor "#8f611b")
    Set-Px $bmp ($rx + 11) ($ry + 1) (HexColor "#f2c96b")
    # Small status key
    Set-Px $bmp ($rx + 10) ($ry + 4) $kKey
    # Right recessed receipt pickup tray
    for ($j = 1; $j -le 4; $j++) {
        for ($i = 13; $i -le 19; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $kSlot
        }
    }
    for ($i = 14; $i -le 18; $i++) {
        Set-Px $bmp ($rx + $i) ($ry + 2) $kPap
        Set-Px $bmp ($rx + $i) ($ry + 3) $kPapS
    }
}

function Paint-KioskAtlas([string]$state, [string]$outPath) {
    $bmp = New-Atlas 128 128

    # Row 0 (y: 0..24): Large iron chassis panels
    # [0,0, 20x10] lower cabinet front (10x5 vox)
    Paint-JappaPlate $bmp 0 0 20 10 $P_DARK -seed 11 -rivets $true -aoBottom $true -aoTop $true
    # subtle hatch seam on lower front
    for ($j = 2; $j -le 7; $j++) {
        Set-Px $bmp 10 $j (HexColor "#1a1d24")
        Set-Px $bmp 11 $j (HexColor "#4e5666")
    }
    # [22,0, 16x10] lower cabinet side (8x5 vox)
    Paint-JappaPlate $bmp 22 0 16 10 $P_DARK -seed 12 -rivets $true -aoBottom $true -aoTop $true
    # [40,0, 20x12] rear lower cabinet (10x6 vox)
    Paint-JappaPlate $bmp 40 0 20 12 $P_DARK -seed 13 -rivets $true -panelSeam $true -aoBottom $true
    # [62,0, 20x14] rear upper cabinet (10x7 vox)
    Paint-JappaPlate $bmp 62 0 20 14 $P_DARK -seed 14 -rivets $true -panelSeam $true -aoTop $true
    # [84,0, 15x14] upper cabinet side (7.5x7 vox)
    Paint-JappaPlate $bmp 84 0 15 14 $P_DARK -seed 15 -rivets $true -aoTop $true
    # [100,0, 24x22] plinth & canopy large horizontal slab (12x11 vox)
    Paint-JappaPlate $bmp 100 0 24 22 $P_SLATE -seed 16 -rivets $true -diagSheen $true

    # Row 1 (y: 24..48): Screen, keypad, marquee, LEDs
    # [0,24, 18x12] AI Kiosk Screen (9.0 x 6.0 vox)
    Paint-KioskScreen $bmp 0 24 18 12 $state
    # [20,24, 22x6] Angled keypad & receipt tray top (11.0 x 3.0 vox)
    Paint-KioskKeypadDeck $bmp 20 24 22 6
    # [44,24, 18x3] Canopy glowing marquee bar (9.0 x 1.5 vox)
    if ($state -eq "off") {
        Paint-JappaPlate $bmp 44 24 18 3 @("#112124","#162b2e","#1c3638","#244447","#2b5254") -seed 41 -softBevel $true
    } elseif ($state -eq "glitch") {
        Paint-GlowCore $bmp 44 24 18 3 @("#40104a","#7d1e8c","#c932db","#f56ef7","#ffd4ff")
        Set-Px $bmp 49 25 (HexColor "#38f0e8")
        Set-Px $bmp 55 25 (HexColor "#1a0b24")
    } else {
        Paint-GlowCore $bmp 44 24 18 3 @("#0f4d4b","#1a877d","#2ec4b3","#6ff2dd","#d4fff7")
    }
    # [64,24, 4x4] Card tap LED pad (2x2 vox area, we sample 2x2)
    if ($state -eq "off") {
        Paint-JappaPlate $bmp 64 24 4 4 @("#0f2419","#143022","#1b402d","#214d36","#275c41") -seed 51 -softBevel $false
    } elseif ($state -eq "glitch") {
        Paint-GlowCore $bmp 64 24 4 4 @("#4a145c","#8824ab","#cc49f5","#f29bff","#ffe0ff")
    } else {
        Paint-GlowCore $bmp 64 24 4 4 @("#0e4722","#1a7d39","#2ec45c","#6ff28e","#d4ffdc")
    }

    # Row 2 (y: 40..66): Frame, Steel, Brass, Copper, Vents
    # [0,40, 26x22] Reusable iron dark frame / bezel region
    Paint-JappaPlate $bmp 0 40 26 22 $P_FRAME -seed 22 -rivets $false -diagSheen $true
    # [28,40, 24x22] Reusable dark slate chassis region
    Paint-JappaPlate $bmp 28 40 24 22 $P_DARK -seed 23 -rivets $false -diagSheen $true
    # [54,40, 22x20] Reusable brushed steel / trim region
    Paint-JappaPlate $bmp 54 40 22 20 $P_STEEL -seed 24 -rivets $false -diagSheen $true
    # [78,40, 20x18] Reusable brass corner / flange region
    Paint-JappaPlate $bmp 78 40 20 18 $P_BRASS -seed 25 -rivets $false -diagSheen $true
    # [100,40, 20x20] Reusable copper pipe / conduit region
    Paint-JappaPlate $bmp 100 40 20 20 $P_COPPER -seed 26 -rivets $false -diagSheen $true

    # Row 3 (y: 66..92): Copper vents, rear service grille, canopy side/front
    # [0,66, 8x7] Side copper cooling vent louver (4.0 x 3.5 vox)
    Paint-Vents $bmp 0 66 8 7 $P_COPPER -horizontal $true
    # [10,66, 12x10] Rear copper vent grille (6.0 x 5.0 vox)
    Paint-Vents $bmp 10 66 12 10 $P_COPPER -horizontal $true
    # [24,66, 22x6] Canopy top front bar / bezel trim (11x3 vox)
    Paint-JappaPlate $bmp 24 66 22 6 $P_FRAME -seed 31 -rivets $true -softBevel $true
    # [48,66, 24x6] Lower deck underside / front apron (12x3 vox)
    Paint-JappaPlate $bmp 48 66 24 6 $P_SLATE -seed 32 -rivets $true -aoBottom $true
    # [74,66, 20x6] Under-screen status dot strip (brass indicators!)
    Paint-JappaPlate $bmp 74 66 20 6 $P_DARK -seed 33 -softBevel $true
    Set-Px $bmp 87 68 (HexColor "#d99b38")
    Set-Px $bmp 89 68 (HexColor "#d99b38")
    Set-Px $bmp 91 68 (HexColor "#d99b38")

    # [96,66, 24x5] Base plinth front/side (12x2.5)
    Paint-JappaPlate $bmp 96 66 24 5 $P_FRAME -seed 34 -rivets $true -aoBottom $true

    # [0,84, 24x16] Upper steel backing / bezel slab
    Paint-JappaPlate $bmp 0 84 24 16 $P_SLATE -seed 35 -rivets $false -diagSheen $true

    # Tiny brass rivet block [28,84, 16x16] for small feet & caps
    Paint-JappaPlate $bmp 28 84 16 16 $P_BRASS -seed 36 -rivets $true -softBevel $true
    # Tiny dark iron cap [46,84, 16x16]
    Paint-JappaPlate $bmp 46 84 16 16 $P_DARK -seed 37 -rivets $true -softBevel $true

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

# Helper to build 6 auto-mapped faces from a material anchor (px, py) on 128x128 atlas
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

function Build-KioskModel([string]$state, [string]$atlasName) {
    $isLit = ($state -eq "on" -or $state -eq "glitch")
    $glowLight = if ($isLit) { 12 } else { 0 }
    $ledLight  = if ($isLit) { 14 } else { 0 }

    $els = New-Object System.Collections.ArrayList

    # === 1. BASE PLINTH + BRASS CORNER FEET (y: 0..2.0) ===
    [void]$els.Add((Make-Elem "plinth_core" @(2.0, 0.0, 3.0) @(14.0, 1.5, 14.0) ([ordered]@{
        north = FaceObj (Make-UV 96 66 24 3)
        south = FaceObj (Make-UV 96 66 24 3)
        east  = FaceObj (Make-UV 96 66 22 3)
        west  = FaceObj (Make-UV 96 66 22 3)
        up    = FaceObj (Make-UV 100 0 24 22)
        down  = FaceObj (Make-UV 100 0 24 22)
    }) -inflate (-0.012)))
    # 4 Brass corner bumper blocks (chunky y=0..2.0 eliminates any coplanar top z-fighting!)
    [void]$els.Add((Make-Elem "foot_ne" @(12.5, 0.0, 2.5) @(14.5, 2.0, 4.5) (BoxFaces @(12.5, 0.0, 2.5) @(14.5, 2.0, 4.5) 78 40)))
    [void]$els.Add((Make-Elem "foot_nw" @(1.5,  0.0, 2.5) @(3.5,  2.0, 4.5) (BoxFaces @(1.5,  0.0, 2.5) @(3.5,  2.0, 4.5) 78 40)))
    [void]$els.Add((Make-Elem "foot_se" @(12.5, 0.0, 12.5) @(14.5, 2.0, 14.5) (BoxFaces @(12.5, 0.0, 12.5) @(14.5, 2.0, 14.5) 78 40)))
    [void]$els.Add((Make-Elem "foot_sw" @(1.5,  0.0, 12.5) @(3.5,  2.0, 14.5) (BoxFaces @(1.5,  0.0, 12.5) @(3.5,  2.0, 14.5) 78 40)))
    # Chamfered plinth collar step
    [void]$els.Add((Make-Elem "plinth_step" @(2.5, 1.5, 4.0) @(13.5, 2.0, 13.5) (BoxFaces @(2.5, 1.5, 4.0) @(13.5, 2.0, 13.5) 28 40) -inflate (-0.012)))

    # === 2. LOWER & UPPER PEDESTAL CABINET (y: 2.0..13.5) ===
    [void]$els.Add((Make-Elem "lower_cabinet" @(3.0, 2.0, 5.0) @(13.0, 7.0, 13.0) ([ordered]@{
        north = FaceObj (Make-UV 0 0 20 10)
        south = FaceObj (Make-UV 40 0 20 10)
        east  = FaceObj (Make-UV 22 0 16 10)
        west  = FaceObj (Make-UV 22 0 16 10)
        up    = FaceObj (Make-UV 28 40 20 16)
        down  = FaceObj (Make-UV 28 40 20 16)
    })))
    # Upper rear pedestal behind tilted CRT (z: 7.5..13.0 so +22.5 tilted screen never clips!)
    [void]$els.Add((Make-Elem "upper_cabinet" @(3.0, 7.0, 7.5) @(13.0, 13.5, 13.0) ([ordered]@{
        north = FaceObj (Make-UV 62 0 20 13)
        south = FaceObj (Make-UV 62 0 20 13)
        east  = FaceObj (Make-UV 84 0 11 13)
        west  = FaceObj (Make-UV 84 0 11 13)
        up    = FaceObj (Make-UV 28 40 20 11)
        down  = FaceObj (Make-UV 28 40 20 11)
    })))

    # Side framed copper cooling vents (East & West on lower cabinet)
    [void]$els.Add((Make-Elem "vent_frame_e" @(13.0, 2.5, 7.0) @(13.5, 6.0, 11.0) ([ordered]@{
        north = FaceObj (Make-UV 0 40 1 7)
        south = FaceObj (Make-UV 0 40 1 7)
        east  = FaceObj (Make-UV 0 66 8 7)
        west  = FaceObj (Make-UV 0 40 8 7)
        up    = FaceObj (Make-UV 0 40 1 8)
        down  = FaceObj (Make-UV 0 40 1 8)
    })))
    [void]$els.Add((Make-Elem "vent_frame_w" @(2.5, 2.5, 7.0) @(3.0, 6.0, 11.0) ([ordered]@{
        north = FaceObj (Make-UV 0 40 1 7)
        south = FaceObj (Make-UV 0 40 1 7)
        west  = FaceObj (Make-UV 0 66 8 7)
        east  = FaceObj (Make-UV 0 40 8 7)
        up    = FaceObj (Make-UV 0 40 1 8)
        down  = FaceObj (Make-UV 0 40 1 8)
    })))
    # Rear copper service vent grille
    [void]$els.Add((Make-Elem "vent_rear" @(5.0, 2.5, 13.0) @(11.0, 7.5, 13.5) ([ordered]@{
        north = FaceObj (Make-UV 0 40 12 10)
        south = FaceObj (Make-UV 10 66 12 10)
        east  = FaceObj (Make-UV 0 40 1 10)
        west  = FaceObj (Make-UV 0 40 1 10)
        up    = FaceObj (Make-UV 0 40 12 1)
        down  = FaceObj (Make-UV 0 40 12 1)
    })))

    # === 3. COPPER CONDUIT PIPE (East/+X side, matching concept!) ===
    [void]$els.Add((Make-Elem "pipe_flange_top" @(13.0, 11.5, 10.0) @(14.5, 13.0, 12.0) (BoxFaces @(13.0, 11.5, 10.0) @(14.5, 13.0, 12.0) 78 40)))
    [void]$els.Add((Make-Elem "pipe_flange_bot" @(13.0, 3.0, 10.0) @(14.5, 4.5, 12.0) (BoxFaces @(13.0, 3.0, 10.0) @(14.5, 4.5, 12.0) 78 40)))
    [void]$els.Add((Make-Elem "pipe_vert" @(13.5, 4.5, 10.5) @(14.5, 11.5, 11.5) (BoxFaces @(13.5, 4.5, 10.5) @(14.5, 11.5, 11.5) 100 40)))
    [void]$els.Add((Make-Elem "pipe_clamp_mid" @(13.0, 7.0, 10.0) @(15.0, 8.0, 12.0) (BoxFaces @(13.0, 7.0, 10.0) @(15.0, 8.0, 12.0) 78 40) -inflate (-0.008)))
    # Symmetric sleek cable bar on West/-X upper side
    [void]$els.Add((Make-Elem "cable_clamp_w" @(2.5, 8.5, 10.0) @(3.0, 12.0, 11.5) (BoxFaces @(2.5, 8.5, 10.0) @(3.0, 12.0, 11.5) 100 40)))

    # === 4. TOP CANOPY & RECESSED MARQUEE (y: 13.0..16.0) ===
    [void]$els.Add((Make-Elem "canopy_main" @(2.0, 13.5, 3.5) @(14.0, 16.0, 13.5) ([ordered]@{
        north = FaceObj (Make-UV 48 66 24 5)
        south = FaceObj (Make-UV 48 66 24 5)
        east  = FaceObj (Make-UV 0 40 20 5)
        west  = FaceObj (Make-UV 0 40 20 5)
        up    = FaceObj (Make-UV 100 0 24 20)
        down  = FaceObj (Make-UV 28 40 24 20)
    })))
    # Marquee outer brow frame (z: 2.5..3.5)
    [void]$els.Add((Make-Elem "marquee_top" @(2.0, 15.5, 2.5) @(14.0, 16.0, 3.5) (BoxFaces @(2.0, 15.5, 2.5) @(14.0, 16.0, 3.5) 0 40)))
    [void]$els.Add((Make-Elem "marquee_bot" @(2.0, 13.5, 2.5) @(14.0, 14.0, 3.5) (BoxFaces @(2.0, 13.5, 2.5) @(14.0, 14.0, 3.5) 0 40)))
    [void]$els.Add((Make-Elem "marquee_cheek_w" @(2.0, 14.0, 2.5) @(3.5, 15.5, 3.5) (BoxFaces @(2.0, 14.0, 2.5) @(3.5, 15.5, 3.5) 0 40)))
    [void]$els.Add((Make-Elem "marquee_cheek_e" @(12.5, 14.0, 2.5) @(14.0, 15.5, 3.5) (BoxFaces @(12.5, 14.0, 2.5) @(14.0, 15.5, 3.5) 0 40)))
    # Glowing marquee lens recessed inside brow frame (z: 3.0..3.5, 9.0x1.5 = 18x3 px)
    [void]$els.Add((Make-Elem "marquee_glow" @(3.5, 14.0, 3.0) @(12.5, 15.5, 3.5) ([ordered]@{
        north = FaceObj (Make-UV 44 24 18 3)
        south = FaceObj (Make-UV 44 24 18 3)
        east  = FaceObj (Make-UV 44 24 1 3)
        west  = FaceObj (Make-UV 44 24 1 3)
        up    = FaceObj (Make-UV 44 24 18 1)
        down  = FaceObj (Make-UV 44 24 18 1)
    }) -light $glowLight))
    # Brass corner caps on canopy top front
    [void]$els.Add((Make-Elem "canopy_rivet_w" @(2.0, 15.5, 2.5) @(3.0, 16.0, 3.5) (BoxFaces @(2.0, 15.5, 2.5) @(3.0, 16.0, 3.5) 78 40) -inflate 0.01))
    # Undo inflate above (keep exact 0.5 coords for audit): replace last
    $els.RemoveAt($els.Count - 1)
    [void]$els.Add((Make-Elem "canopy_under_lip" @(3.0, 13.0, 4.5) @(13.0, 13.5, 6.5) (BoxFaces @(3.0, 13.0, 4.5) @(13.0, 13.5, 6.5) 28 40)))

    # === 5. TILTED CRT MONITOR BEZEL & SCREEN (+22.5 deg X = top tilts back!) ===
    $crtRot = [ordered]@{ angle = 22.5; axis = "x"; origin = @(8.0, 7.5, 5.0) }
    # Backing shell connecting bezel solidly into upper cabinet
    [void]$els.Add((Make-Elem "crt_body" @(3.0, 7.0, 5.0) @(13.0, 13.5, 8.5) (BoxFaces @(3.0, 7.0, 5.0) @(13.0, 13.5, 8.5) 0 84) -rot $crtRot -inflate (-0.012)))
    # Outer CRT bezel frame (protruding forward to z=4.0)
    [void]$els.Add((Make-Elem "bezel_top" @(2.5, 13.0, 4.0) @(13.5, 14.0, 6.0) (BoxFaces @(2.5, 13.0, 4.0) @(13.5, 14.0, 6.0) 0 40) -rot $crtRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "bezel_bot" @(2.5, 6.5, 4.0) @(13.5, 7.5, 6.0) (BoxFaces @(2.5, 6.5, 4.0) @(13.5, 7.5, 6.0) 0 40) -rot $crtRot -inflate (-0.008)))
    # Side cheeks sealed deeper into cabinet (z: 4.0..6.5)
    [void]$els.Add((Make-Elem "bezel_w" @(2.5, 7.0, 4.0) @(3.5, 13.0, 6.5) (BoxFaces @(2.5, 7.0, 4.0) @(3.5, 13.0, 6.5) 0 40) -rot $crtRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "bezel_e" @(12.5, 7.0, 4.0) @(13.5, 13.0, 6.5) (BoxFaces @(12.5, 7.0, 4.0) @(13.5, 13.0, 6.5) 0 40) -rot $crtRot -inflate (-0.008)))
    # AI Kiosk Screen recessed cleanly inside bezel (x: 3.5..12.5, y: 7.0..13.0, z: 4.5..5.0 -> 18x12 px!)
    [void]$els.Add((Make-Elem "kiosk_screen" @(3.5, 7.0, 4.5) @(12.5, 13.0, 5.0) ([ordered]@{
        north = FaceObj (Make-UV 0 24 18 12)
        south = FaceObj (Make-UV 28 40 18 12)
        east  = FaceObj (Make-UV 0 40 1 12)
        west  = FaceObj (Make-UV 0 40 1 12)
        up    = FaceObj (Make-UV 0 40 18 1)
        down  = FaceObj (Make-UV 0 40 18 1)
    }) -rot $crtRot -light $glowLight -inflate (-0.008)))

    # === 6. ANGLED KEYPAD & RECEIPT PICKUP LEDGE (-22.5 deg X = front dips down!) ===
    [void]$els.Add((Make-Elem "tray_shelf" @(2.5, 5.5, 3.5) @(13.5, 6.5, 5.5) ([ordered]@{
        north = FaceObj (Make-UV 48 66 22 2)
        south = FaceObj (Make-UV 48 66 22 2)
        east  = FaceObj (Make-UV 0 40 4 2)
        west  = FaceObj (Make-UV 0 40 4 2)
        up    = FaceObj (Make-UV 0 40 22 4)
        down  = FaceObj (Make-UV 28 40 22 4)
    }) -inflate (-0.012)))
    $deckRot = [ordered]@{ angle = -22.5; axis = "x"; origin = @(8.0, 6.5, 5.0) }
    [void]$els.Add((Make-Elem "keypad_deck" @(2.5, 6.0, 2.0) @(13.5, 7.0, 5.0) ([ordered]@{
        north = FaceObj (Make-UV 48 66 22 2)
        south = FaceObj (Make-UV 0 40 22 2)
        east  = FaceObj (Make-UV 0 40 6 2)
        west  = FaceObj (Make-UV 0 40 6 2)
        up    = FaceObj (Make-UV 20 24 22 6)
        down  = FaceObj (Make-UV 28 40 22 6)
    }) -rot $deckRot -inflate (-0.008)))

    # Under-bezel 3-dot brass status strip
    [void]$els.Add((Make-Elem "status_strip" @(3.0, 6.5, 4.5) @(13.0, 7.5, 5.5) ([ordered]@{
        north = FaceObj (Make-UV 74 66 20 2)
        south = FaceObj (Make-UV 28 40 20 2)
        east  = FaceObj (Make-UV 28 40 2 2)
        west  = FaceObj (Make-UV 28 40 2 2)
        up    = FaceObj (Make-UV 28 40 20 2)
        down  = FaceObj (Make-UV 28 40 20 2)
    })))

    # === 7. SIDE-MOUNTED CARD READER HOUSING (East/+X side, matching concept!) ===
    [void]$els.Add((Make-Elem "reader_body" @(13.0, 7.0, 6.0) @(14.5, 10.5, 8.5) (BoxFaces @(13.0, 7.0, 6.0) @(14.5, 10.5, 8.5) 54 40)))
    # Brass edge trim collar
    [void]$els.Add((Make-Elem "reader_brass_trim" @(13.0, 7.0, 6.0) @(15.0, 7.5, 8.5) (BoxFaces @(13.0, 7.0, 6.0) @(15.0, 7.5, 8.5) 78 40) -inflate (-0.008)))
    # Angled upper swipe chute
    $rdrRot = [ordered]@{ angle = 22.5; axis = "x"; origin = @(13.75, 9.5, 7.5) }
    [void]$els.Add((Make-Elem "reader_chute" @(13.0, 8.5, 6.5) @(14.5, 11.5, 8.5) (BoxFaces @(13.0, 8.5, 6.5) @(14.5, 11.5, 8.5) 78 40) -rot $rdrRot -inflate (-0.008)))
    # Inner steel swipe slot plate
    [void]$els.Add((Make-Elem "reader_slot" @(14.5, 8.0, 7.0) @(15.0, 10.5, 8.5) (BoxFaces @(14.5, 8.0, 7.0) @(15.0, 10.5, 8.5) 46 84) -rot $rdrRot -inflate (-0.008)))
    # Glowing NFC tap pad LED on North face of card reader
    [void]$els.Add((Make-Elem "card_tap_led" @(13.5, 7.5, 5.5) @(14.5, 8.5, 6.0) ([ordered]@{
        north = FaceObj (Make-UV 64 24 2 2)
        south = FaceObj (Make-UV 64 24 2 2)
        east  = FaceObj (Make-UV 64 24 1 2)
        west  = FaceObj (Make-UV 64 24 1 2)
        up    = FaceObj (Make-UV 64 24 2 1)
        down  = FaceObj (Make-UV 64 24 2 1)
    }) -light $ledLight))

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
    Audit-Model $model "ai_kiosk_$state"
    $json = $model | ConvertTo-Json -Depth 12
    $outJson = Join-Path $ModOutDir "ai_kiosk_$state.json"
    [System.IO.File]::WriteAllText($outJson, $json, [System.Text.UTF8Encoding]::new($false))
    Write-Host "Wrote $outJson" -ForegroundColor Cyan
}

Paint-KioskAtlas "on"     (Join-Path $TexOutDir "ai_kiosk_atlas.png")
Paint-KioskAtlas "off"    (Join-Path $TexOutDir "ai_kiosk_off_atlas.png")
Paint-KioskAtlas "glitch" (Join-Path $TexOutDir "ai_kiosk_glitch_atlas.png")

Build-KioskModel "on"     "ai_kiosk_atlas"
Build-KioskModel "off"    "ai_kiosk_off_atlas"
Build-KioskModel "glitch" "ai_kiosk_glitch_atlas"
