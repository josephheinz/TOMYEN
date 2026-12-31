# ==============================================================================
# Build script for TOMYEN block family: fusion_reactor (fusion_reactor, fusion_reactor_on)
# Concept: docs/art-overhaul/concepts/models/fusion_reactor.jpg
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa hue-shifted palettes
$P_STEEL_DARK  = @("#20242c", "#2e3440", "#404857", "#566073", "#707b91")
$P_STEEL_MID   = @("#2d333d", "#414957", "#586273", "#737e91", "#919db3")
$P_IRON_COIL   = @("#242833", "#363c4a", "#4b5366", "#646e85", "#818da6")
$P_BRASS       = @("#5c4014", "#8a6220", "#b88a32", "#deb24e", "#f7d979")
$P_COPPER      = @("#57291c", "#823f2a", "#ad5a3d", "#d17c56", "#eba37a")
$P_AMETHYST    = @("#382059", "#543185", "#7648b3", "#a272db", "#d1aef5")
$P_AMETHYST_ON = @("#4e287d", "#733fb0", "#9c5ee0", "#c692f7", "#efd6ff")
$P_PLASMA_ON   = @("#0c6282", "#14a4c4", "#45e6f5", "#b5ffff", "#ffffff")
$P_PLASMA_OFF  = @("#111d26", "#1a2d3b", "#244154", "#325870", "#467591")
$P_TUBE_ON     = @("#0a4a5e", "#12859e", "#2cd4e0", "#8cf7ff", "#e0ffff")
$P_TUBE_OFF    = @("#142029", "#1d2f3d", "#284052", "#355369", "#466a85")

function Paint-FusionAtlas([bool]$on, [string]$outPath) {
    $bmp = New-Atlas 128 128

    # Region 1 (0,0 32x32): Riveted dark steel plinth & frame plate
    Paint-JappaPlate $bmp 0 0 32 32 $P_STEEL_DARK -seed 11 -rivets $true -panelSeam $true -aoBottom $true
    # Region 2 (32,0 32x32): Lighter brushed slate-steel crown & pillar armor
    Paint-JappaPlate $bmp 32 0 32 32 $P_STEEL_MID -seed 22 -rivets $true -panelSeam $true
    # Region 3 (64,0 32x24): Heavy ribbed tokamak coil iron
    Paint-JappaPlate $bmp 64 0 32 24 $P_IRON_COIL -seed 33 -softBevel $true
    for ($i = 2; $i -lt 30; $i += 4) {
        for ($j = 1; $j -lt 23; $j++) {
            Set-Px $bmp (64 + $i) $j (HexColor $P_IRON_COIL[0])
            Set-Px $bmp (64 + $i + 1) $j (HexColor $P_IRON_COIL[3])
        }
    }

    # Region 4 (96,0 32x16): Warm polished brass clamps & trim
    Paint-JappaPlate $bmp 96 0 32 16 $P_BRASS -seed 44 -rivets $true -softBevel $true

    # Region 5 (96,16 32x16): Copper magnetic coil wraps & feed pipes
    Paint-JappaPlate $bmp 96 16 32 16 $P_COPPER -seed 55 -softBevel $true
    for ($j = 2; $j -lt 14; $j += 3) {
        for ($i = 1; $i -lt 31; $i++) {
            Set-Px $bmp (96 + $i) (16 + $j) (HexColor $P_COPPER[0])
            Set-Px $bmp (96 + $i) (16 + $j + 1) (HexColor $P_COPPER[4])
        }
    }

    # Region 6 (0,32 32x8): Cooling louvers / vents for plinth sides & front
    Paint-Vents $bmp 0 32 32 8 $P_STEEL_DARK -horizontal $true

    # Region 7 (32,32 16x6): Front telemetry readout screen (8x4 = 4x2 voxels)
    if ($on) {
        Paint-Screen $bmp 32 32 16 8 -bgDark "#102833" -bgMid "#1a4d5c" -sheen "#308291" -glowMid "#2cd4e0" -glowHi "#c4ffff" -scanlines $false
        # Crisp waveform tightly inside (32..39, 32..34) so the 4x1.5 front screen reads clearly!
        Set-Px $bmp 33 33 (HexColor "#45e6f5")
        Set-Px $bmp 34 32 (HexColor "#b5ffff")
        Set-Px $bmp 35 33 (HexColor "#ffffff")
        Set-Px $bmp 36 33 (HexColor "#45e6f5")
        Set-Px $bmp 37 32 (HexColor "#b5ffff")
        Set-Px $bmp 38 33 (HexColor "#45e6f5")
        Set-Px $bmp 33 34 (HexColor "#ff9933")
        Set-Px $bmp 35 34 (HexColor "#6bff9e")
        Set-Px $bmp 37 34 (HexColor "#45e6f5")
    } else {
        Paint-Screen $bmp 32 32 16 8 -bgDark "#12181f" -bgMid "#1b242e" -sheen "#273545" -glowMid "#223442" -glowHi "#30485c" -scanlines $false
    }

    # Region 8 (48,32 16x6): Analog dial gauges & indicator buttons panel (front_dials is 6x4 px = 48..53, 32..35)
    Paint-JappaPlate $bmp 48 32 16 6 $P_STEEL_DARK -seed 66 -softBevel $true
    # Tight 2x2 left gauge (49..50, 33..34) + right indicator LEDs (52, 33..34)
    Set-Px $bmp 49 33 (HexColor "#cfd8e3"); Set-Px $bmp 50 33 (HexColor "#cfd8e3")
    Set-Px $bmp 49 34 (HexColor "#9aa8ba"); Set-Px $bmp 50 34 (HexColor $(if ($on) { "#e04838" } else { "#2c323b" }))
    Set-Px $bmp 52 33 (HexColor $(if ($on) { "#3ce6ff" } else { "#2a333d" }))
    Set-Px $bmp 52 34 (HexColor $(if ($on) { "#f5b642" } else { "#2a333d" }))
    Set-Px $bmp 53 33 (HexColor $(if ($on) { "#5cf088" } else { "#2a333d" }))

    # Region 9 (0,48 16x16): Plasma core glow / dormant core
    $corePal = if ($on) { $P_PLASMA_ON } else { $P_PLASMA_OFF }
    Paint-GlowCore $bmp 0 48 16 16 $corePal
    if ($on) {
        # Sparkle core flare cross
        Set-Px $bmp 7 55 (HexColor "#ffffff"); Set-Px $bmp 8 55 (HexColor "#ffffff")
        Set-Px $bmp 7 56 (HexColor "#ffffff"); Set-Px $bmp 8 56 (HexColor "#ffffff")
    }

    # Region 10 (16,48 8x16): Pillar plasma conduit glass strip
    $tPal = if ($on) { $P_TUBE_ON } else { $P_TUBE_OFF }
    for ($j = 0; $j -lt 16; $j++) {
        for ($i = 0; $i -lt 8; $i++) {
            $edge = ($i -eq 0 -or $i -eq 7)
            $tone = if ($edge) { 0 } elseif ($i -eq 1 -or $i -eq 6) { 1 } elseif ($i -eq 2 -or $i -eq 5) { 2 } else { 3 }
            if ($on -and ($j % 4 -eq 1) -and ($i -eq 3 -or $i -eq 4)) { $tone = 4 }
            Set-Px $bmp (16 + $i) (48 + $j) (HexColor $tPal[$tone])
        }
    }

    # Region 11 (24,48 16x16): Amethyst exotic stabilizer crystal
    $amPal = if ($on) { $P_AMETHYST_ON } else { $P_AMETHYST }
    Paint-JappaPlate $bmp 24 48 16 16 $amPal -seed 77 -diagSheen $true -softBevel $true
    # Crisp crystal facet highlight streaks
    for ($k = 2; $k -lt 12; $k++) {
        Set-Px $bmp (24 + $k) (48 + 14 - $k) (HexColor $amPal[4])
    }

    # Region 12 (40,48 32x32): Recessed top deck grating / base deck
    Paint-JappaPlate $bmp 40 48 32 32 $P_STEEL_DARK -seed 88 -softBevel $true
    for ($j = 2; $j -lt 30; $j += 4) {
        for ($i = 2; $i -lt 30; $i++) {
            Set-Px $bmp (40 + $i) (48 + $j) (HexColor $P_STEEL_DARK[0])
            Set-Px $bmp (40 + $i) (48 + $j + 1) (HexColor $P_STEEL_MID[1])
        }
    }

    # Region 13 (0,80 16x16): Small riveted brass/copper block fill
    Paint-JappaPlate $bmp 0 80 16 16 $P_BRASS -seed 99 -softBevel $true

    # Region 14 (16,80 16x16): Small copper solid pipe fill
    Paint-JappaPlate $bmp 16 80 16 16 $P_COPPER -seed 101 -softBevel $true

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Build-FusionModel([bool]$on, [string]$texName, [string]$outJson) {
    $elems = New-Object System.Collections.ArrayList
    $glowLight = if ($on) { 15 } else { 0 }
    $amLight   = if ($on) { 8 } else { 0 }

    # Helper: auto-assign exact 2.000 px/voxel UVs on a box from a chosen atlas region origin (ox, oy)
    function Add-Box {
        param(
            [string]$name,
            [double[]]$from,
            [double[]]$to,
            [int]$ox, [int]$oy,
            $rot = $null,
            [int]$light = 0,
            [double]$inflate = 0.0,
            [string]$shadeOverride = $null,
            [int]$oxUp = -1, [int]$oyUp = -1,
            [int]$oxN  = -1, [int]$oyN  = -1
        )
        $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
        $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
        $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
        $uOx = if ($oxUp -ge 0) { $oxUp } else { $ox }
        $uOy = if ($oyUp -ge 0) { $oyUp } else { $oy }
        $nOx = if ($oxN -ge 0) { $oxN } else { $ox }
        $nOy = if ($oyN -ge 0) { $oyN } else { $oy }

        $faces = [ordered]@{
            north = FaceObj (Make-UV $nOx $nOy $dx $dy)
            south = FaceObj (Make-UV $ox  $oy  $dx $dy)
            east  = FaceObj (Make-UV $ox  $oy  $dz $dy)
            west  = FaceObj (Make-UV $ox  $oy  $dz $dy)
            up    = FaceObj (Make-UV $uOx $uOy $dx $dz)
            down  = FaceObj (Make-UV $ox  $oy  $dx $dz)
        }
        [void]$elems.Add((Make-Elem $name $from $to $faces -rot $rot -light $light -inflate $inflate -shadeOverride $shadeOverride))
    }

    # --- 1. Heavy Chamfered Steel Plinth (y=0..3.5, x/z=0..16) ---
    Add-Box "plinth_skirt"    @(0, 0, 0)         @(16, 0.5, 16)    0 0
    Add-Box "plinth_core"     @(0.5, 0.5, 0.5)   @(15.5, 3, 15.5)  0 0 -oxUp 40 -oyUp 48
    Add-Box "plinth_step"     @(1.5, 3, 1.5)     @(14.5, 3.5, 14.5) 32 0 -oxUp 40 -oyUp 48

    # 4 corner armor bumpers (flush to 0..16)
    Add-Box "plinth_c_nw" @(0, 0.5, 0)     @(2.5, 3, 2.5)     32 0
    Add-Box "plinth_c_ne" @(13.5, 0.5, 0)  @(16, 3, 2.5)      32 0
    Add-Box "plinth_c_sw" @(0, 0.5, 13.5)  @(2.5, 3, 16)      32 0
    Add-Box "plinth_c_se" @(13.5, 0.5, 13.5) @(16, 3, 16)     32 0

    # Front (-Z, North) recessed louvers + telemetry readout + analog dial gauges
    Add-Box "front_louver"   @(2.5, 0.5, 0)  @(5.5, 2.5, 0.5)  0 32
    Add-Box "front_screen"   @(6, 1, 0)      @(10, 2.5, 0.5)   32 32 -light $glowLight
    Add-Box "front_scr_lip"  @(6, 0.5, 0)    @(10, 1, 0.5)     96 0
    Add-Box "front_dials"    @(10.5, 0.5, 0) @(13.5, 2.5, 0.5) 48 32

    # Side & Back cooling louver banks (flush at 0..0.5 / 15.5..16)
    Add-Box "louver_s_l" @(2.5, 0.5, 15.5) @(7, 2.5, 16)    0 32
    Add-Box "louver_s_r" @(9, 0.5, 15.5)   @(13.5, 2.5, 16) 0 32
    Add-Box "louver_w_n" @(0, 0.5, 2.5)    @(0.5, 2.5, 7)   0 32
    Add-Box "louver_w_s" @(0, 0.5, 9)      @(0.5, 2.5, 13.5) 0 32
    Add-Box "louver_e_n" @(15.5, 0.5, 2.5) @(16, 2.5, 7)    0 32
    Add-Box "louver_e_s" @(15.5, 0.5, 9)   @(16, 2.5, 13.5) 0 32

    # --- 2. Four Heavy Corner Pillars with Brass Clamps & Plasma Conduits (y=3..12) ---
    $corners = @(
        @{ tag="nw"; px=0.5; pz=0.5; tx=0.5; tz=1.0; sx=-1; sz=-1 },
        @{ tag="ne"; px=13.0; pz=0.5; tx=15.0; tz=1.0; sx=1; sz=-1 },
        @{ tag="sw"; px=0.5; pz=13.0; tx=0.5; tz=14.5; sx=-1; sz=1 },
        @{ tag="se"; px=13.0; pz=13.0; tx=15.0; tz=14.5; sx=1; sz=1 }
    )
    foreach ($c in $corners) {
        $px = $c.px; $pz = $c.pz; $tag = $c.tag
        # Main slate-steel pillar shaft (2.5x9x2.5)
        Add-Box "pillar_$tag" @($px, 3, $pz) @(($px+2.5), 12, ($pz+2.5)) 32 0
        # Brass clamping collars near bottom and top
        Add-Box "clamp_bot_$tag" @(($px-0.5), 3.5, ($pz-0.5)) @(($px+3), 4.5, ($pz+3)) 96 0 -inflate (-0.008)
        Add-Box "clamp_top_$tag" @(($px-0.5), 10.5, ($pz-0.5)) @(($px+3), 11.5, ($pz+3)) 96 0 -inflate (-0.008)
        # Mid slim brass band
        Add-Box "clamp_mid_$tag" @(($px-0.5), 7, ($pz-0.5)) @(($px+3), 7.5, ($pz+3)) 96 0 -inflate (-0.008)
        # Glowing cyan plasma conduit tubes split around mid brass band (zero z-fighting!)
        $tubeX = if ($c.sx -lt 0) { $px - 0.5 } else { $px + 2.5 }
        Add-Box "tube_xlo_$tag" @($tubeX, 4.5, ($pz+0.5)) @(($tubeX+0.5), 7, ($pz+2)) 16 48 -light $glowLight -inflate (-0.008)
        Add-Box "tube_xhi_$tag" @($tubeX, 7.5, ($pz+0.5)) @(($tubeX+0.5), 10.5, ($pz+2)) 16 48 -light $glowLight -inflate (-0.008)
        $tubeZ = if ($c.sz -lt 0) { $pz - 0.5 } else { $pz + 2.5 }
        Add-Box "tube_zlo_$tag" @(($px+0.5), 4.5, $tubeZ) @(($px+2), 7, ($tubeZ+0.5)) 16 48 -light $glowLight -inflate (-0.008)
        Add-Box "tube_zhi_$tag" @(($px+0.5), 7.5, $tubeZ) @(($px+2), 10.5, ($tubeZ+0.5)) 16 48 -light $glowLight -inflate (-0.008)
    }

    # --- 3. Heavy Crown Cap Frame & Brass Corner Straps (y=12..14) ---
    Add-Box "crown_n" @(0.5, 12, 0.5)   @(15.5, 13.5, 3.5)   32 0
    Add-Box "crown_s" @(0.5, 12, 12.5)  @(15.5, 13.5, 15.5)  32 0
    Add-Box "crown_w" @(0.5, 12, 3.5)   @(3.5, 13.5, 12.5)   32 0
    Add-Box "crown_e" @(12.5, 12, 3.5)  @(15.5, 13.5, 12.5)  32 0
    # Recessed inner deck sits 0.5 below crown rim (zero coplanar z-fighting!)
    Add-Box "crown_deck" @(3.5, 12, 3.5) @(12.5, 13, 12.5) 0 0 -oxUp 40 -oyUp 48
    Add-Box "crown_step" @(4, 13, 4) @(12, 14, 12) 32 0 -oxUp 40 -oyUp 48

    # Crown brass reinforcement straps wrapping over edges (matching concept!)
    Add-Box "strap_n_l" @(3, 12, 0)     @(4, 14, 3.5)    96 0 -inflate 0.01
    Add-Box "strap_n_r" @(12, 12, 0)    @(13, 14, 3.5)   96 0 -inflate 0.01
    Add-Box "strap_s_l" @(3, 12, 12.5)  @(4, 14, 16)     96 0 -inflate 0.01
    Add-Box "strap_s_r" @(12, 12, 12.5) @(13, 14, 16)    96 0 -inflate 0.01
    Add-Box "strap_w_n" @(0, 12, 3)     @(3.5, 14, 4)    96 0 -inflate 0.01
    Add-Box "strap_w_s" @(0, 12, 12)    @(3.5, 14, 13)   96 0 -inflate 0.01
    Add-Box "strap_e_n" @(12.5, 12, 3)  @(16, 14, 4)     96 0 -inflate 0.01
    Add-Box "strap_e_s" @(12.5, 12, 12) @(16, 14, 13)    96 0 -inflate 0.01

    # --- 4. Top Amethyst Exotic Stabilizer Module (y=14..16) ---
    Add-Box "stab_base" @(5.5, 14, 5.5) @(10.5, 14.5, 10.5) 0 0
    # Center tall amethyst crystal prism
    Add-Box "am_core" @(6.5, 14.5, 6.5) @(9.5, 16, 9.5) 24 48 -light $amLight
    # 4 corner angled amethyst shards flanking core
    Add-Box "am_n" @(7, 14.5, 5.5) @(9, 15.5, 7) 24 48 -light $amLight -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 14.5, 6.5) }) -inflate (-0.008)
    Add-Box "am_s" @(7, 14.5, 9) @(9, 15.5, 10.5) 24 48 -light $amLight -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 14.5, 9.5) }) -inflate (-0.008)
    Add-Box "am_w" @(5.5, 14.5, 7) @(7, 15.5, 9) 24 48 -light $amLight -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(6.5, 14.5, 8) }) -inflate (-0.008)
    Add-Box "am_e" @(9, 14.5, 7) @(10.5, 15.5, 9) 24 48 -light $amLight -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(9.5, 14.5, 8) }) -inflate (-0.008)
    # 4 sleek brass stabilizer prongs hugging the crystal sides (open top!)
    Add-Box "claw_n" @(7.5, 14, 5) @(8.5, 15.5, 5.5) 96 0 -inflate (-0.008)
    Add-Box "claw_s" @(7.5, 14, 10.5) @(8.5, 15.5, 11) 96 0 -inflate (-0.008)
    Add-Box "claw_w" @(5, 14, 7.5) @(5.5, 15.5, 8.5) 96 0 -inflate (-0.008)
    Add-Box "claw_e" @(10.5, 14, 7.5) @(11, 15.5, 8.5) 96 0 -inflate (-0.008)

    # --- 5. Lower Copper Conduit Ring & Feed Pipes (y=3.5..5.0) ---
    Add-Box "cu_ring_n" @(4, 3.5, 3.5)   @(12, 4, 4)    16 80
    Add-Box "cu_ring_s" @(4, 3.5, 12)    @(12, 4, 12.5) 16 80
    Add-Box "cu_ring_w" @(3.5, 3.5, 4)   @(4, 4, 12)    16 80
    Add-Box "cu_ring_e" @(12, 3.5, 4)    @(12.5, 4, 12) 16 80
    # 4 vertical copper riser pipes from corner plinth into containment base
    Add-Box "cu_pipe_nw" @(3.5, 3.5, 3.5)   @(4.5, 5, 4.5)   96 16 -inflate (-0.008)
    Add-Box "cu_pipe_ne" @(11.5, 3.5, 3.5)  @(12.5, 5, 4.5)  96 16 -inflate (-0.008)
    Add-Box "cu_pipe_sw" @(3.5, 3.5, 11.5)  @(4.5, 5, 12.5)  96 16 -inflate (-0.008)
    Add-Box "cu_pipe_se" @(11.5, 3.5, 11.5) @(12.5, 5, 12.5) 96 16 -inflate (-0.008)

    # --- 6. Slim Open Octagonal Tokamak Magnetic Containment Rings (center = 8, 8, 8) ---
    # Ring A: XY plane (faces North/South) - wider radius (4.0) with slim copper collars so plasma BLAZES through!
    Add-Box "ringA_top"  @(6.5, 11.5, 7.5) @(9.5, 12, 8.5) 64 0 -inflate (-0.008)
    Add-Box "ringA_bot"  @(6.5, 4, 7.5)    @(9.5, 4.5, 8.5) 64 0 -inflate (-0.008)
    Add-Box "ringA_left" @(4, 6.5, 7.5)    @(4.5, 9.5, 8.5) 64 0 -inflate (-0.008)
    Add-Box "ringA_rgt"  @(11.5, 6.5, 7.5) @(12, 9.5, 8.5)  64 0 -inflate (-0.008)
    Add-Box "ringA_d1" @(6.5, 11.5, 7.5) @(9.5, 12, 8.5) 64 0 -rot ([ordered]@{ angle = 45;  axis = "z"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "ringA_d2" @(6.5, 11.5, 7.5) @(9.5, 12, 8.5) 64 0 -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "ringA_d3" @(6.5, 4, 7.5)    @(9.5, 4.5, 8.5) 64 0 -rot ([ordered]@{ angle = 45;  axis = "z"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "ringA_d4" @(6.5, 4, 7.5)    @(9.5, 4.5, 8.5) 64 0 -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(8, 8, 8) }) -inflate (-0.008)
    # Sleek copper coil collars wrapping Ring A (leaves huge bright sightline to core!)
    Add-Box "coilA_top"  @(7.5, 11, 7) @(8.5, 12, 9)   96 16 -inflate (-0.008)
    Add-Box "coilA_bot"  @(7.5, 4, 7)  @(8.5, 5, 9)    96 16 -inflate (-0.008)
    Add-Box "coilA_left" @(3.5, 7.5, 7) @(4.5, 8.5, 9) 96 16 -inflate (-0.008)
    Add-Box "coilA_rgt"  @(11.5, 7.5, 7) @(12.5, 8.5, 9) 96 16 -inflate (-0.008)

    # Ring B: ZY plane (faces East/West)
    Add-Box "ringB_top"  @(7.5, 11.5, 6.5) @(8.5, 12, 9.5) 64 0 -inflate (-0.008)
    Add-Box "ringB_bot"  @(7.5, 4, 6.5)    @(8.5, 4.5, 9.5) 64 0 -inflate (-0.008)
    Add-Box "ringB_n"    @(7.5, 6.5, 4)    @(8.5, 9.5, 4.5) 64 0 -inflate (-0.008)
    Add-Box "ringB_s"    @(7.5, 6.5, 11.5) @(8.5, 9.5, 12)  64 0 -inflate (-0.008)
    Add-Box "ringB_d1" @(7.5, 11.5, 6.5) @(8.5, 12, 9.5) 64 0 -rot ([ordered]@{ angle = 45;  axis = "x"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "ringB_d2" @(7.5, 11.5, 6.5) @(8.5, 12, 9.5) 64 0 -rot ([ordered]@{ angle = -45; axis = "x"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "ringB_d3" @(7.5, 4, 6.5)    @(8.5, 4.5, 9.5) 64 0 -rot ([ordered]@{ angle = 45;  axis = "x"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "ringB_d4" @(7.5, 4, 6.5)    @(8.5, 4.5, 9.5) 64 0 -rot ([ordered]@{ angle = -45; axis = "x"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "coilB_n" @(7, 7.5, 3.5)  @(9, 8.5, 4.5)   96 16 -inflate (-0.008)
    Add-Box "coilB_s" @(7, 7.5, 11.5) @(9, 8.5, 12.5)  96 16 -inflate (-0.008)

    # Diagonal copper injector pins aiming straight into plasma core from 45 deg
    Add-Box "inj_nw" @(7.5, 10.5, 7.5) @(8.5, 11.5, 8.5) 96 16 -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "inj_ne" @(7.5, 10.5, 7.5) @(8.5, 11.5, 8.5) 96 16 -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "inj_sw" @(7.5, 4.5, 7.5)  @(8.5, 5.5, 8.5)  96 16 -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "inj_se" @(7.5, 4.5, 7.5)  @(8.5, 5.5, 8.5)  96 16 -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(8, 8, 8) }) -inflate (-0.008)

    # --- 7. Incandescent Plasma Core (HUGE radiant star-sphere at center 8, 8, 8!) ---
    Add-Box "plasma_core_a" @(6, 6, 6) @(10, 10, 10) 0 48 -light $glowLight
    Add-Box "plasma_core_b" @(6, 6, 6) @(10, 10, 10) 0 48 -light $glowLight -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(8, 8, 8) }) -inflate (-0.008)
    Add-Box "plasma_core_c" @(6, 6, 6) @(10, 10, 10) 0 48 -light $glowLight -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(8, 8, 8) }) -inflate (-0.008)

    # Bright incandescent plasma corona wisps when ON
    if ($on) {
        Add-Box "plasma_flare_top" @(7.5, 10, 7.5) @(8.5, 11, 8.5) 4 52 -light 15
        Add-Box "plasma_flare_bot" @(7.5, 5, 7.5)  @(8.5, 6, 8.5)  4 52 -light 15
    }

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
        fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
        thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
    }

    $model = [ordered]@{
        parent = "minecraft:block/block"
        ambientocclusion = $false
        textures = [ordered]@{
            "0" = "tomyen:block/$texName"
            particle = "tomyen:block/$texName"
        }
        display = $display
        elements = $elems.ToArray()
    }

    $label = if ($on) { "fusion_reactor_on" } else { "fusion_reactor" }
    Audit-Model $model $label
    $json = $model | ConvertTo-Json -Depth 10
    [System.IO.File]::WriteAllText($outJson, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outJson ($($elems.Count) cubes)"
}

Paint-FusionAtlas $false (Join-Path $TexOutDir "fusion_reactor_atlas.png")
Paint-FusionAtlas $true  (Join-Path $TexOutDir "fusion_reactor_on_atlas.png")

Build-FusionModel $false "fusion_reactor_atlas"    (Join-Path $ModOutDir "fusion_reactor.json")
Build-FusionModel $true  "fusion_reactor_on_atlas" (Join-Path $ModOutDir "fusion_reactor_on.json")
