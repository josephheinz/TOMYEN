# ==============================================================================
# TOMYEN 3D Block Builder: fiber_power_generator (idle + active)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretched UVs, Mojang Jappa
# ==============================================================================
$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $repoRoot "tools\jappa_3d_helpers.ps1")

$atlasPath = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\block\fiber_power_generator_atlas.png"
$outIdle   = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\fiber_power_generator.json"
$outActive = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\fiber_power_generator_active.json"

$bmp = New-Atlas 128 128

# Calm Mojang Jappa Palettes (matched to fiber_power_generator turnaround concept)
$PAL_SLATE_DARK = @("#1b2128", "#27303a", "#35414f", "#475666", "#5d6f82")
$PAL_SLATE_TRIM = @("#28313c", "#394655", "#4d5d70", "#64778c", "#7f95ad")
$PAL_COPPER_GEN = @("#6b361f", "#944d2d", "#bc6a42", "#d9895d", "#edb087")
$PAL_CERAMIC    = @("#7a705f", "#9e937f", "#bfb5a1", "#dad2c1", "#efeae0")
$PAL_MINT_ON    = @("#0f6b64", "#1ca898", "#42e3c8", "#96fff0", "#ebfffc")
$PAL_MINT_OFF   = @("#133336", "#1c4a4e", "#276469", "#378187", "#50a3a8")

# Helper: Paint 14x12 front/back energy chamber glass + glowing mint-cyan core!
function Paint-CoreWindow($atlas, [int]$rx, [int]$ry, [bool]$active) {
    $bg0  = HexColor "#101c22"
    $bg1  = HexColor "#172930"
    $frm0 = HexColor "#2c414d"
    $frm1 = HexColor "#496675"
    $gl   = HexColor "#8dbec7"
    $c0   = if ($active) { HexColor "#168f84" } else { HexColor "#173c40" }
    $c1   = if ($active) { HexColor "#35dec4" } else { HexColor "#225a60" }
    $c2   = if ($active) { HexColor "#8cffee" } else { HexColor "#357c82" }
    $c3   = if ($active) { HexColor "#e8fffc" } else { HexColor "#54a2a8" }

    $cx = 6.5; $cy = 5.5
    for ($j = 0; $j -lt 12; $j++) {
        for ($i = 0; $i -lt 14; $i++) {
            $border = ($i -eq 0 -or $i -eq 13 -or $j -eq 0 -or $j -eq 11)
            if ($border) {
                $c = if ($j -eq 0 -or $i -eq 0) { $frm1 } else { $frm0 }
                Set-Px $atlas ($rx + $i) ($ry + $j) $c
                continue
            }
            $dx = $i - $cx; $dy = $j - $cy
            $r = [Math]::Sqrt($dx*$dx + $dy*$dy)
            # Subtle diamond energy lattice + bright radial core
            $man = [Math]::Abs($dx) + [Math]::Abs($dy)
            $c = if ((($i + $j) % 2 -eq 0) -and $r -gt 4.2) { $bg1 } else { $bg0 }
            if ([Math]::Abs($man - 5.2) -le 0.55) {
                $c = $c0
            }
            if ($r -le 4.1) { $c = $c0 }
            if ($r -le 3.0) { $c = $c1 }
            if ($r -le 2.0) { $c = $c2 }
            if ($r -le 1.1) { $c = $c3 }
            # Subtle glass diagonal reflection highlight (top-left & bottom-right)
            if (($i -eq 2 -and $j -eq 2) -or ($i -eq 3 -and $j -eq 1) -or ($i -eq 2 -and $j -eq 3)) {
                $c = $gl
            }
            if (($i -eq 11 -and $j -eq 9) -or ($i -eq 10 -and $j -eq 10)) {
                $c = $frm1
            }
            Set-Px $atlas ($rx + $i) ($ry + $j) $c
        }
    }
}

# Helper: Paint 12x3 front power-level LED meter bar
function Paint-MeterBar($atlas, [int]$rx, [int]$ry, [bool]$active) {
    $bg  = HexColor "#0e171d"
    $dim = HexColor "#1b363d"
    $c0  = if ($active) { HexColor "#1ca898" } else { HexColor "#1b454a" }
    $c1  = if ($active) { HexColor "#6efce6" } else { HexColor "#2c6b70" }
    $c2  = if ($active) { HexColor "#d8fff8" } else { HexColor "#458e94" }
    $lit = if ($active) { 9 } else { 3 }
    for ($j = 0; $j -lt 3; $j++) {
        for ($i = 0; $i -lt 12; $i++) {
            if ($i -eq 0 -or $i -eq 11 -or $j -eq 0 -or $j -eq 2) {
                Set-Px $atlas ($rx + $i) ($ry + $j) $bg
            } elseif ($i % 2 -eq 0) {
                Set-Px $atlas ($rx + $i) ($ry + $j) $(if ($i -lt $lit) { $c0 } else { $dim })
            } elseif ($i -lt $lit) {
                Set-Px $atlas ($rx + $i) ($ry + $j) $(if ($i -ge ($lit - 2)) { $c2 } else { $c1 })
            } else {
                Set-Px $atlas ($rx + $i) ($ry + $j) $dim
            }
        }
    }
}

# Helper: Paint 10x5 side Fiber Conduit Port Bay (cyan fiber bars + warm amber power contacts)
function Paint-FiberPort($atlas, [int]$rx, [int]$ry, [bool]$active) {
    $bg   = HexColor "#0c1318"
    $frm  = HexColor "#354452"
    $c0   = if ($active) { HexColor "#26c4c0" } else { HexColor "#1a474c" }
    $c1   = if ($active) { HexColor "#8cffef" } else { HexColor "#2f7075" }
    $amb0 = if ($active) { HexColor "#d98b26" } else { HexColor "#5c4221" }
    $amb1 = if ($active) { HexColor "#ffd166" } else { HexColor "#856232" }
    for ($j = 0; $j -lt 5; $j++) {
        for ($i = 0; $i -lt 10; $i++) {
            if ($i -eq 0 -or $i -eq 9 -or $j -eq 0 -or $j -eq 4) {
                Set-Px $atlas ($rx + $i) ($ry + $j) $frm
            } else {
                Set-Px $atlas ($rx + $i) ($ry + $j) $bg
            }
        }
    }
    # Two vertical cyan fiber bars on left (x=2, x=4)
    for ($j = 1; $j -le 3; $j++) {
        Set-Px $atlas ($rx + 2) ($ry + $j) $(if ($j -eq 2) { $c1 } else { $c0 })
        Set-Px $atlas ($rx + 4) ($ry + $j) $(if ($j -eq 1) { $c1 } else { $c0 })
    }
    # Two horizontal amber power bus tabs on right (y=1, y=3)
    Set-Px $atlas ($rx + 6) ($ry + 1) $amb1; Set-Px $atlas ($rx + 7) ($ry + 1) $amb0
    Set-Px $atlas ($rx + 6) ($ry + 3) $amb1; Set-Px $atlas ($rx + 7) ($ry + 3) $amb0
}

# Helper: Paint 24x24 stepped copper transformer deck with recessed dark vent slots
function Paint-CopperTopDeck($atlas, [int]$rx, [int]$ry) {
    Paint-JappaPlate $atlas $rx $ry 24 24 $PAL_COPPER_GEN -seed 210 -softBevel $true
    $ventDark = HexColor "#1b2128"
    $ventRim  = HexColor "#6b361f"
    # Recessed intake vents along front & back of copper top deck
    foreach ($vy in @(3, 19)) {
        for ($i = 4; $i -lt 20; $i++) {
            if ($i % 3 -ne 0) {
                Set-Px $atlas ($rx + $i) ($ry + $vy) $ventDark
                Set-Px $atlas ($rx + $i) ($ry + $vy + 1) $ventDark
            } else {
                Set-Px $atlas ($rx + $i) ($ry + $vy) $ventRim
            }
        }
    }
}

# ==============================================================================
# Clean Zero-Bleed 128x128 Atlas Layout (Strict 2.000 px/voxel)
# ==============================================================================
# Row 0 (Y=0..31): Primary Slate Chassis, Trim Collars, Copper Transformer Cap
Paint-JappaPlate $bmp  0  0 30 30 $PAL_SLATE_DARK -seed 201 -panelSeam $true -aoBottom $true   # Base/bottom/body (30x30)
Paint-JappaPlate $bmp 32  0 30  6 $PAL_SLATE_TRIM -seed 202 -aoBottom $true                   # Plinth & top collar sides (30x6)
Paint-JappaPlate $bmp 32  8 28 18 $PAL_SLATE_DARK -seed 203 -aoBottom $true -aoTop $true      # Recessed core wall (28x18)
Paint-JappaPlate $bmp 64  0 28 28 $PAL_COPPER_GEN -seed 204 -softBevel $true                  # Copper deck base (28x28)
Paint-CopperTopDeck $bmp 94 0                                                                 # Copper upper vented deck (24x24)

# Row 1 (Y=32..63): Cooling Fin Ribs, Copper Busbars, Ceramic Bushings, Access Hatch
# Horizontal dark-slate heatsink louver ribs (16x16)
Paint-JappaPlate $bmp  0 32 16 16 $PAL_SLATE_DARK -seed 205 -softBevel $false
$finLo = HexColor "#14191f"; $finHi = HexColor "#4d5d70"
for ($j = 0; $j -lt 16; $j++) {
    $fc = if ($j % 2 -eq 0) { $finHi } else { $finLo }
    for ($i = 0; $i -lt 16; $i++) { Set-Px $bmp $i (32 + $j) $fc }
}
# Ribbed ceramic insulator sleeve for V-bushings (8x10)
Paint-JappaPlate $bmp 18 32  8 10 $PAL_CERAMIC -seed 206 -softBevel $false
$cerLo = HexColor "#7a705f"; $cerHi = HexColor "#efeae0"
for ($j = 0; $j -lt 10; $j++) {
    if ($j % 2 -eq 1) {
        for ($i = 0; $i -lt 8; $i++) { Set-Px $bmp (18 + $i) (32 + $j) $cerLo }
    } elseif ($j -gt 0) {
        for ($i = 1; $i -lt 7; $i++) { Set-Px $bmp (18 + $i) (32 + $j) $cerHi }
    }
}
# Copper busbars & electrode tips (12x16)
Paint-JappaPlate $bmp 28 32 12 16 $PAL_COPPER_GEN -seed 207 -softBevel $true
# Side armored steel access hatch (14x12) with subtle inset bevel
Paint-JappaPlate $bmp 42 32 14 12 $PAL_SLATE_TRIM -seed 208 -softBevel $true
Paint-JappaPlate $bmp 45 35  8  6 $PAL_SLATE_DARK -seed 209 -softBevel $true
# General slate trim top/cap (30x30 at Y=64)
Paint-JappaPlate $bmp  0 64 30 30 $PAL_SLATE_TRIM -seed 211 -panelSeam $true

# Row 2 (Y=64..95): Active vs Idle Emissive Elements (Core Window, LED Meter, Fiber Port)
Paint-CoreWindow $bmp 34 64 $true     # Active core window (14x12)
Paint-CoreWindow $bmp 50 64 $false    # Idle core window   (14x12)
Paint-MeterBar   $bmp 66 64 $true     # Active meter bar   (12x3)
Paint-MeterBar   $bmp 66 70 $false    # Idle meter bar     (12x3)
Paint-FiberPort  $bmp 80 64 $true     # Active fiber port  (10x5)
Paint-FiberPort  $bmp 80 72 $false    # Idle fiber port    (10x5)
Paint-GlowCore   $bmp 94 64  8  8 $PAL_MINT_ON   # Active inner orb (8x8)
Paint-GlowCore   $bmp 104 64 8  8 $PAL_MINT_OFF  # Idle inner orb   (8x8)

$atlasDir = Split-Path -Parent $atlasPath
if (-not (Test-Path $atlasDir)) { New-Item -ItemType Directory -Force -Path $atlasDir | Out-Null }
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

function BoxFaces([double]$dx, [double]$dy, [double]$dz, [int]$sideX, [int]$sideY, [int]$topX, [int]$topY, [string]$tex = "#0") {
    $wX = [int][Math]::Round($dx * 2)
    $hY = [int][Math]::Round($dy * 2)
    $dZ = [int][Math]::Round($dz * 2)
    return [ordered]@{
        north = FaceObj (Make-UV $sideX $sideY $wX $hY) 0 $tex
        south = FaceObj (Make-UV $sideX $sideY $wX $hY) 0 $tex
        east  = FaceObj (Make-UV $sideX $sideY $dZ $hY) 0 $tex
        west  = FaceObj (Make-UV $sideX $sideY $dZ $hY) 0 $tex
        up    = FaceObj (Make-UV $topX  $topY  $wX $dZ) 0 $tex
        down  = FaceObj (Make-UV $topX  $topY  $wX $dZ) 0 $tex
    }
}

function Build-FiberPowerGenerator([bool]$active) {
    $els = New-Object System.Collections.ArrayList

    $coreX = if ($active) { 34 } else { 50 }
    $barY  = if ($active) { 64 } else { 70 }
    $portY = if ($active) { 64 } else { 72 }
    $orbX  = if ($active) { 94 } else { 104 }
    $glowL = if ($active) { 14 } else { 4 }
    $barL  = if ($active) { 12 } else { 3 }

    # 1. Heavy Dark-Slate Base Plinth (0.5..15.5, y=0..2.5)
    [void]$els.Add((Make-Elem "base_plinth" @(0.5, 0.0, 0.5) @(15.5, 2.5, 15.5) (BoxFaces 15.0 2.5 15.0 32 0 0 0)))

    # 2. Recessed Main Chassis Body (1.5..14.5, y=2.5..10.0)
    [void]$els.Add((Make-Elem "chassis_body" @(1.5, 2.5, 1.5) @(14.5, 10.0, 14.5) (BoxFaces 13.0 7.5 13.0 32 8 0 0)))

    # 3. Heavy Upper Slate Collar Frame (0.5..15.5, y=10.0..12.0)
    [void]$els.Add((Make-Elem "upper_collar" @(0.5, 10.0, 0.5) @(15.5, 12.0, 15.5) (BoxFaces 15.0 2.0 15.0 32 0 0 64)))

    # 4. Four Sculpted Corner Heatsink Fin Stacks (wrapped ribs at all 4 corners, y=2.5..10.0)
    $corners = @(
        @("nw", 0.5, 3.0,  0.5, 3.0),
        @("ne", 13.0, 15.5, 0.5, 3.0),
        @("sw", 0.5, 3.0,  13.0, 15.5),
        @("se", 13.0, 15.5, 13.0, 15.5)
    )
    foreach ($c in $corners) {
        [void]$els.Add((Make-Elem "fin_$($c[0])" @($c[1], 2.5, $c[3]) @($c[2], 10.0, $c[4]) (BoxFaces 2.5 7.5 2.5 0 32 0 64)))
    }

    # 5. Four Vertical Copper Busbar Struts flanking Front (-Z) and Back (+Z) core bays
    $busbars = @(
        @("fl", 3.0, 4.5, 1.0, 2.0),
        @("fr", 11.5, 13.0, 1.0, 2.0),
        @("bl", 3.0, 4.5, 14.0, 15.0),
        @("br", 11.5, 13.0, 14.0, 15.0)
    )
    foreach ($b in $busbars) {
        [void]$els.Add((Make-Elem "busbar_$($b[0])" @($b[1], 2.5, $b[3]) @($b[2], 10.0, $b[4]) (BoxFaces 1.5 7.5 1.0 28 32 64 0)))
    }

    # 6. Front (-Z) & Back (+Z) Glowing Mint-Cyan Energy Core Viewports (4.5..11.5, y=3.5..9.5)
    $frontCoreFaces = [ordered]@{
        north = FaceObj (Make-UV $coreX 64 14 12) 0 "#0"
        south = FaceObj (Make-UV 32 8 14 12) 0 "#0"
        east  = FaceObj (Make-UV 32 0 1 12) 0 "#0"
        west  = FaceObj (Make-UV 32 0 1 12) 0 "#0"
        up    = FaceObj (Make-UV 32 0 14 1) 0 "#0"
        down  = FaceObj (Make-UV 32 0 14 1) 0 "#0"
    }
    [void]$els.Add((Make-Elem "core_front" @(4.5, 3.5, 1.0) @(11.5, 9.5, 1.5) $frontCoreFaces -light $glowL))

    $backCoreFaces = [ordered]@{
        north = FaceObj (Make-UV 32 8 14 12) 0 "#0"
        south = FaceObj (Make-UV $coreX 64 14 12) 0 "#0"
        east  = FaceObj (Make-UV 32 0 1 12) 0 "#0"
        west  = FaceObj (Make-UV 32 0 1 12) 0 "#0"
        up    = FaceObj (Make-UV 32 0 14 1) 0 "#0"
        down  = FaceObj (Make-UV 32 0 14 1) 0 "#0"
    }
    [void]$els.Add((Make-Elem "core_back" @(4.5, 3.5, 14.5) @(11.5, 9.5, 15.0) $backCoreFaces -light $glowL))

    # 7. Front (-Z) Recessed Power Telemetry LED Meter Bar (5.0..11.0, y=0.5..2.0)
    $meterFaces = [ordered]@{
        north = FaceObj (Make-UV 66 $barY 12 3) 0 "#0"
        south = FaceObj (Make-UV 32 0 12 3) 0 "#0"
        east  = FaceObj (Make-UV 32 0 1 3) 0 "#0"
        west  = FaceObj (Make-UV 32 0 1 3) 0 "#0"
        up    = FaceObj (Make-UV 32 0 12 1) 0 "#0"
        down  = FaceObj (Make-UV 32 0 12 1) 0 "#0"
    }
    [void]$els.Add((Make-Elem "front_meter" @(5.0, 0.5, 0.0) @(11.0, 2.0, 0.5) $meterFaces -light $barL))

    # 8. Side (East & West) Armored Access Hatches (4.5..11.5, y=4.0..10.0) + Lower Fiber Conduit Port Bays (5.5..10.5, y=0.5..3.0)
    $westHatch = [ordered]@{
        west  = FaceObj (Make-UV 42 32 14 12) 0 "#0"
        east  = FaceObj (Make-UV 32 8 14 12) 0 "#0"
        north = FaceObj (Make-UV 32 0 1 12) 0 "#0"
        south = FaceObj (Make-UV 32 0 1 12) 0 "#0"
        up    = FaceObj (Make-UV 32 0 1 14) 0 "#0"
        down  = FaceObj (Make-UV 32 0 1 14) 0 "#0"
    }
    [void]$els.Add((Make-Elem "hatch_west" @(1.0, 4.0, 4.5) @(1.5, 10.0, 11.5) $westHatch))

    $eastHatch = [ordered]@{
        east  = FaceObj (Make-UV 42 32 14 12) 0 "#0"
        west  = FaceObj (Make-UV 32 8 14 12) 0 "#0"
        north = FaceObj (Make-UV 32 0 1 12) 0 "#0"
        south = FaceObj (Make-UV 32 0 1 12) 0 "#0"
        up    = FaceObj (Make-UV 32 0 1 14) 0 "#0"
        down  = FaceObj (Make-UV 32 0 1 14) 0 "#0"
    }
    [void]$els.Add((Make-Elem "hatch_east" @(14.5, 4.0, 4.5) @(15.0, 10.0, 11.5) $eastHatch))

    $westPort = [ordered]@{
        west  = FaceObj (Make-UV 80 $portY 10 5) 0 "#0"
        east  = FaceObj (Make-UV 32 0 10 5) 0 "#0"
        north = FaceObj (Make-UV 32 0 1 5) 0 "#0"
        south = FaceObj (Make-UV 32 0 1 5) 0 "#0"
        up    = FaceObj (Make-UV 32 0 1 10) 0 "#0"
        down  = FaceObj (Make-UV 32 0 1 10) 0 "#0"
    }
    [void]$els.Add((Make-Elem "port_west" @(0.0, 0.5, 5.5) @(0.5, 3.0, 10.5) $westPort -light $barL))

    $eastPort = [ordered]@{
        east  = FaceObj (Make-UV 80 $portY 10 5) 0 "#0"
        west  = FaceObj (Make-UV 32 0 10 5) 0 "#0"
        north = FaceObj (Make-UV 32 0 1 5) 0 "#0"
        south = FaceObj (Make-UV 32 0 1 5) 0 "#0"
        up    = FaceObj (Make-UV 32 0 1 10) 0 "#0"
        down  = FaceObj (Make-UV 32 0 1 10) 0 "#0"
    }
    [void]$els.Add((Make-Elem "port_east" @(15.5, 0.5, 5.5) @(16.0, 3.0, 10.5) $eastPort -light $barL))

    # 9. Stepped Copper Transformer Top Cap (2 tiers: y=12.0..13.0 and y=13.0..13.5)
    [void]$els.Add((Make-Elem "copper_cap_lo" @(1.5, 12.0, 1.5) @(14.5, 13.0, 14.5) (BoxFaces 13.0 1.0 13.0 64 0 64 0)))
    [void]$els.Add((Make-Elem "copper_cap_hi" @(2.5, 13.0, 2.5) @(13.5, 13.5, 13.5) (BoxFaces 11.0 0.5 11.0 64 0 94 0)))

    # 10. Twin Sculpted V-Angled (+22.5 / -22.5 deg on Z) High-Voltage Ceramic & Copper Transformer Bushings!
    $rotLeft  = [ordered]@{ origin = @(5.5, 13.0, 8.0);  axis = "z"; angle = 22.5 }
    $rotRight = [ordered]@{ origin = @(10.5, 13.0, 8.0); axis = "z"; angle = -22.5 }

    # Copper base collars
    [void]$els.Add((Make-Elem "bushing_base_l" @(4.5, 12.5, 7.0) @(6.5, 13.5, 9.0)  (BoxFaces 2.0 1.0 2.0 28 32 64 0) -rot $rotLeft  -inflate (-0.006)))
    [void]$els.Add((Make-Elem "bushing_base_r" @(9.5, 12.5, 7.0) @(11.5, 13.5, 9.0) (BoxFaces 2.0 1.0 2.0 28 32 64 0) -rot $rotRight -inflate (-0.006)))

    # Ribbed porcelain insulator barrels
    [void]$els.Add((Make-Elem "bushing_body_l" @(4.5, 13.5, 7.0) @(6.5, 16.5, 9.0)  (BoxFaces 2.0 3.0 2.0 18 32 18 32) -rot $rotLeft))
    [void]$els.Add((Make-Elem "bushing_body_r" @(9.5, 13.5, 7.0) @(11.5, 16.5, 9.0) (BoxFaces 2.0 3.0 2.0 18 32 18 32) -rot $rotRight))

    # Copper electrode tips (glow gently with mint-cyan spark node on top when active!)
    [void]$els.Add((Make-Elem "bushing_tip_l"  @(5.0, 16.5, 7.5) @(6.0, 17.0, 8.5)  (BoxFaces 1.0 0.5 1.0 28 32 $orbX 64) -rot $rotLeft  -light $(if ($active) { 10 } else { 0 })))
    [void]$els.Add((Make-Elem "bushing_tip_r"  @(10.0, 16.5, 7.5) @(11.0, 17.0, 8.5) (BoxFaces 1.0 0.5 1.0 28 32 $orbX 64) -rot $rotRight -light $(if ($active) { 10 } else { 0 })))

    return [ordered]@{
        format_version = "26.3"
        credit         = "TOMYEN Jappa 3D - Fiber Power Generator (2.000 px/voxel)"
        gui_light      = "front"
        texture_size   = @(128, 128)
        textures       = [ordered]@{
            "0"      = "tomyen:block/fiber_power_generator_atlas"
            particle = "tomyen:block/fiber_power_generator_atlas"
        }
        elements       = $els
        display        = [ordered]@{
            gui                   = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, -0.5, 0); scale = @(0.625, 0.625, 0.625) }
            ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed                 = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
            thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
            firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
            firstperson_lefthand  = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        }
    }
}

$idleModel   = Build-FiberPowerGenerator $false
$activeModel = Build-FiberPowerGenerator $true

Audit-Model $idleModel   "fiber_power_generator (idle)"
Audit-Model $activeModel "fiber_power_generator (active)"

[System.IO.File]::WriteAllText($outIdle,   ($idleModel   | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
[System.IO.File]::WriteAllText($outActive, ($activeModel | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "DONE! Built idle & active fiber_power_generator models cleanly." -ForegroundColor Green
