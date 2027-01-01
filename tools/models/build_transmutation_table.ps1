# ==============================================================================
# TOMYEN 3D Block Builder: transmutation_table (idle + working)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretched UVs, Mojang Jappa
# ==============================================================================
$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $repoRoot "tools\jappa_3d_helpers.ps1")

$atlasPath  = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\block\transmutation_table_atlas.png"
$outIdle    = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\transmutation_table.json"
$outWorking = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\transmutation_table_working.json"

$bmp = New-Atlas 128 128

# Custom Mojang Jappa Alchemical Data Center Palettes
$PAL_DEEPSLATE = @("#1b2129", "#28313c", "#374352", "#4b5a6c", "#64768c")
$PAL_SLATE_RIM = @("#262f3b", "#394657", "#4f6075", "#6a7e96", "#8aa0ba")
$PAL_BRASS_AL  = @("#523714", "#7d561f", "#ad7c2e", "#d6a749", "#f2cf74")
$PAL_CYAN_ON   = @("#0f5666", "#1d93a8", "#35d4e3", "#82faf5", "#e0ffff")
$PAL_CYAN_IDLE = @("#12313b", "#1c4b59", "#286c7d", "#3d95a6", "#64c2cf")

# Helper: Paint 24x24 inlaid obsidian-gold-cyan geometric transmutation circle!
function Paint-TransmutationCircle($atlas, [int]$rx, [int]$ry, [bool]$active) {
    $obs0 = HexColor "#171c24"; $obs1 = HexColor "#212833"; $obs2 = HexColor "#2d3745"
    $gld0 = HexColor "#8a6022"; $gld1 = HexColor "#c79438"; $gld2 = HexColor "#f0cb6c"
    $cyn0 = if ($active) { HexColor "#1b8ea3" } else { HexColor "#1a4854" }
    $cyn1 = if ($active) { HexColor "#3be0ed" } else { HexColor "#2b7382" }
    $cyn2 = if ($active) { HexColor "#a8fff9" } else { HexColor "#54a8b8" }
    $cyn3 = if ($active) { HexColor "#ebffff" } else { HexColor "#80d1de" }

    $cx = 11.5; $cy = 11.5
    for ($j = 0; $j -lt 24; $j++) {
        for ($i = 0; $i -lt 24; $i++) {
            $dx = $i - $cx; $dy = $j - $cy
            $ax = [Math]::Abs($dx); $ay = [Math]::Abs($dy)
            $r  = [Math]::Sqrt($dx*$dx + $dy*$dy)
            $man = $ax + $ay

            # Rich obsidian tabletop base with gentle painterly stone variation
            $n = SmoothHash $i $j 91
            $c = if ($n -gt 0.62) { $obs2 } elseif ($n -gt 0.35) { $obs1 } else { $obs0 }

            # Outer antique-gold segmented alchemical ring (r = 9.7..11.2)
            if ($r -ge 9.6 -and $r -le 11.2) {
                $gap = ($ax -lt 0.7 -or $ay -lt 0.7)
                if (-not $gap) {
                    $c = if ($dx + $dy -lt -3) { $gld2 } elseif ($dx + $dy -gt 5) { $gld0 } else { $gld1 }
                } else {
                    # Cyan cardinal emitter nodes breaking the gold ring
                    $c = $cyn1
                }
            }

            # Outer glowing cyan circle (r = 7.8..8.9)
            if ($r -ge 7.8 -and $r -le 8.8) {
                $c = if ($r -ge 8.15 -and $r -le 8.55) { $cyn2 } else { $cyn1 }
            }

            # Inscribed glowing cyan diamond (ax + ay ~= 8.2) & axis square (max(ax,ay) ~= 5.5)
            if ([Math]::Abs($man - 8.2) -le 0.62 -and $r -le 9.0) {
                $c = if ([Math]::Abs($man - 8.2) -le 0.28) { $cyn2 } else { $cyn1 }
            }
            $cheb = [Math]::Max($ax, $ay)
            if ([Math]::Abs($cheb - 5.5) -le 0.52 -and $cheb -le 6.0) {
                $c = if ($ax -gt 4.8 -and $ay -gt 4.8) { $gld2 } else { $cyn1 }
            }

            # Inner arcane circle (r = 3.2..4.1)
            if ($r -ge 3.2 -and $r -le 4.1) {
                $c = if ($r -ge 3.5 -and $r -le 3.85) { $cyn3 } else { $cyn1 }
            }

            # Cardinal radial energy lines from inner circle to outer gold nodes
            if (($ax -le 0.6 -or $ay -le 0.6) -and $r -ge 4.1 -and $r -le 9.4) {
                $c = if ($r -ge 7.5) { $cyn2 } else { $cyn0 }
            }

            # Bright center focal crystal nexus (r <= 1.6)
            if ($r -le 1.6) {
                $c = if ($r -le 0.85) { $cyn3 } else { $cyn2 }
            }

            Set-Px $atlas ($rx + $i) ($ry + $j) $c
        }
    }
}

# Helper: Paint front telemetry progress bar (16x2 px = 8x1 voxels!)
function Paint-TelemetryBar($atlas, [int]$rx, [int]$ry, [bool]$active) {
    $bg  = HexColor "#0c151c"
    $dim = HexColor "#1a3c47"
    $c1  = if ($active) { HexColor "#26bfd1" } else { HexColor "#1d4e5c" }
    $c2  = if ($active) { HexColor "#8efcf5" } else { HexColor "#358091" }
    $c3  = if ($active) { HexColor "#e6ffff" } else { HexColor "#54a8b8" }
    for ($j = 0; $j -lt 2; $j++) {
        for ($i = 0; $i -lt 16; $i++) {
            $litLimit = if ($active) { 12 } else { 5 }
            if ($i % 2 -eq 1 -and $i -lt 15) {
                # Subtle segmented bar ticks
                Set-Px $atlas ($rx + $i) ($ry + $j) $(if ($i -lt $litLimit) { $c1 } else { $bg })
            } elseif ($i -lt $litLimit) {
                Set-Px $atlas ($rx + $i) ($ry + $j) $(if ($j -eq 0 -and $i -ge ($litLimit - 3)) { $c3 } elseif ($j -eq 0) { $c2 } else { $c1 })
            } else {
                Set-Px $atlas ($rx + $i) ($ry + $j) $dim
            }
        }
    }
}

# ==============================================================================
# Clean Zero-Bleed 128x128 Atlas Layout (Strict 2.000 px/voxel)
# ==============================================================================
# Row 0 (Y=0..31): Tabletop & Base Plinth Plates
Paint-JappaPlate $bmp  0  0 30 30 $PAL_DEEPSLATE -seed 101 -panelSeam $true -aoBottom $true   # Base/bottom 30x30
Paint-JappaPlate $bmp 32  0 30  4 $PAL_SLATE_RIM -seed 102 -aoBottom $true                    # Tabletop rim side (30x4)
Paint-JappaPlate $bmp 32  6 30  3 $PAL_DEEPSLATE -seed 103 -aoBottom $true                    # Plinth foot/rim side (30x3)
Paint-JappaPlate $bmp 32 11 30  4 $PAL_SLATE_RIM -seed 104 -softBevel $true                   # Tabletop border rails top (30x4)
Paint-JappaPlate $bmp 64  0 24 14 $PAL_DEEPSLATE -seed 105 -panelSeam $false -aoBottom $true -aoTop $true # Pedestal wall (24x14)
Paint-JappaPlate $bmp 90  0 18 18 $PAL_SLATE_RIM -seed 106 -aoBottom $true                    # Center plinth keystones & bezel (18x18)
Paint-JappaPlate $bmp 110 0 16 16 $PAL_BRASS_AL  -seed 107 -softBevel $true                   # Antique brass corner brackets & pylons (16x16)

# Row 1 (Y=32..63): Glowing Fiber Strips, Brass Ribbed Barrel, Prism Tips, Telemetry Bars
# Uniform luminous cyan fiber strip ON (28x2) & calm dim cyan OFF (28x2)
$fOn0 = HexColor "#26c4d6"; $fOn1 = HexColor "#8efcf5"
$fOff0 = HexColor "#1b4552"; $fOff1 = HexColor "#2d6d7d"
for ($i = 0; $i -lt 28; $i++) {
    Set-Px $bmp $i 32 $(if ($i % 5 -eq 2) { $fOn1 } else { $fOn0 })
    Set-Px $bmp $i 33 $fOn1
    Set-Px $bmp $i 36 $fOff0
    Set-Px $bmp $i 37 $fOff1
}
Paint-TelemetryBar $bmp 32 32 $true                                                           # Front telemetry bar ON  (16x2)
Paint-TelemetryBar $bmp 32 36 $false                                                          # Front telemetry bar OFF (16x2)
Paint-GlowCore   $bmp 52 32  6  6 $PAL_CYAN_ON                                                # Emitter crystal tip ON  (6x6)
Paint-GlowCore   $bmp 60 32  6  6 $PAL_CYAN_IDLE                                              # Emitter crystal tip OFF (6x6)
# Soft ribbed antique-brass emitter arm plate (12x12)
Paint-JappaPlate $bmp 70 32 12 12 $PAL_BRASS_AL  -seed 115 -softBevel $true
$bDark = HexColor "#7d561f"; $bHi = HexColor "#e8c062"
for ($j = 2; $j -lt 11; $j += 3) {
    for ($i = 0; $i -lt 12; $i++) {
        Set-Px $bmp (70 + $i) (32 + $j) $bDark
        if (($j + 1) -lt 12) { Set-Px $bmp (70 + $i) (32 + $j + 1) $bHi }
    }
}
Paint-JappaPlate $bmp 86 32 20 20 $PAL_DEEPSLATE -seed 118 -softBevel $true                   # Utility slate trim (20x20)

# Row 2 (Y=64..95): Two Dedicated 24x24 Inlaid Transmutation Circles (WORKING + IDLE)
Paint-TransmutationCircle $bmp  0 64 $true                                                    # Transmutation circle WORKING (24x24)
Paint-TransmutationCircle $bmp 28 64 $false                                                   # Transmutation circle IDLE    (24x24)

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

function Build-TransmutationTable([bool]$working) {
    $els = New-Object System.Collections.ArrayList

    $fiberY = if ($working) { 32 } else { 36 }
    $barY   = if ($working) { 32 } else { 36 }
    $tipX   = if ($working) { 52 } else { 60 }
    $circX  = if ($working) { 0 }  else { 28 }
    $glowL  = if ($working) { 13 } else { 5 }
    $tipL   = if ($working) { 15 } else { 7 }

    # 1. Stepped Deepslate-Steel Plinth Base (Y=0..3.0) + Glowing Cyan Fiber Band + 4 Cardinal Keystones
    [void]$els.Add((Make-Elem "plinth_foot" @(0.5, 0.0, 0.5) @(15.5, 1.0, 15.5) (BoxFaces 15.0 1.0 15.0 32 6 0 0)))
    [void]$els.Add((Make-Elem "plinth_fiber" @(1.0, 1.0, 1.0) @(15.0, 1.5, 15.0) (BoxFaces 14.0 0.5 14.0 0 $fiberY 0 0) -light $glowL))
    [void]$els.Add((Make-Elem "plinth_mid" @(0.5, 1.5, 0.5) @(15.5, 2.5, 15.5) (BoxFaces 15.0 1.0 15.0 32 6 0 0)))
    [void]$els.Add((Make-Elem "plinth_step" @(1.5, 2.5, 1.5) @(14.5, 3.0, 14.5) (BoxFaces 13.0 0.5 13.0 32 0 0 0)))

    # 4 Cardinal Center Keystones interrupting the cyan fiber band (matching turnaround!)
    [void]$els.Add((Make-Elem "keystone_n" @(6.0, 0.0, 0.0)  @(10.0, 2.5, 1.5)  (BoxFaces 4.0 2.5 1.5 90 0 90 0) -inflate (-0.004)))
    [void]$els.Add((Make-Elem "keystone_s" @(6.0, 0.0, 14.5) @(10.0, 2.5, 16.0) (BoxFaces 4.0 2.5 1.5 90 0 90 0) -inflate (-0.004)))
    [void]$els.Add((Make-Elem "keystone_w" @(0.0, 0.0, 6.0)  @(1.5, 2.5, 10.0)  (BoxFaces 1.5 2.5 4.0 90 0 90 0) -inflate (-0.004)))
    [void]$els.Add((Make-Elem "keystone_e" @(14.5, 0.0, 6.0) @(16.0, 2.5, 10.0) (BoxFaces 1.5 2.5 4.0 90 0 90 0) -inflate (-0.004)))

    # 2. Main Dark Slate-Steel Pedestal Body (Y=3.0..10.0)
    [void]$els.Add((Make-Elem "pedestal_body" @(2.0, 3.0, 2.0) @(14.0, 10.0, 14.0) (BoxFaces 12.0 7.0 12.0 64 0 0 0)))

    # Front (-Z North) Recessed Telemetry Progress Bar & Slate Bezel Frame
    [void]$els.Add((Make-Elem "bezel_top"   @(3.5, 7.0, 1.5) @(12.5, 7.5, 2.0) (BoxFaces 9.0 0.5 0.5 90 0 90 0)))
    [void]$els.Add((Make-Elem "bezel_bot"   @(3.5, 5.5, 1.5) @(12.5, 6.0, 2.0) (BoxFaces 9.0 0.5 0.5 90 0 90 0)))
    [void]$els.Add((Make-Elem "bezel_left"  @(3.5, 6.0, 1.5) @(4.0,  7.0, 2.0) (BoxFaces 0.5 1.0 0.5 90 0 90 0)))
    [void]$els.Add((Make-Elem "bezel_right" @(12.0, 6.0, 1.5) @(12.5, 7.0, 2.0) (BoxFaces 0.5 1.0 0.5 90 0 90 0)))
    $barFaces = [ordered]@{
        north = FaceObj (Make-UV 32 $barY 16 2)
        south = FaceObj (Make-UV 32 $barY 16 2)
        east  = FaceObj (Make-UV 32 $barY 1 2)
        west  = FaceObj (Make-UV 32 $barY 1 2)
        up    = FaceObj (Make-UV 32 $barY 16 1)
        down  = FaceObj (Make-UV 32 $barY 16 1)
    }
    [void]$els.Add((Make-Elem "telemetry_bar" @(4.0, 6.0, 1.5) @(12.0, 7.0, 2.0) $barFaces -light $tipL -inflate (-0.01)))

    # 8 Antique-Brass Stepped Corner Brackets (4 Lower + 4 Upper)
    $brCap = BoxFaces 2.0 1.0 2.0 110 0 110 0
    $brLug = BoxFaces 1.5 1.0 1.5 110 0 110 0
    foreach ($cr in @(
        @("nw", 1.5, 1.5, 1.5, 1.5),
        @("ne", 12.5, 1.5, 13.0, 1.5),
        @("sw", 1.5, 12.5, 1.5, 13.0),
        @("se", 12.5, 12.5, 13.0, 13.0)
    )) {
        $n = $cr[0]; $cx = $cr[1]; $cz = $cr[2]; $lx = $cr[3]; $lz = $cr[4]
        [void]$els.Add((Make-Elem "br_lo_cap_$n" @($cx, 3.0, $cz) @(($cx + 2.0), 4.0, ($cz + 2.0)) $brCap -inflate (-0.004)))
        [void]$els.Add((Make-Elem "br_lo_lug_$n" @($lx, 4.0, $lz) @(($lx + 1.5), 5.0, ($lz + 1.5)) $brLug -inflate (-0.006)))
        [void]$els.Add((Make-Elem "br_hi_cap_$n" @($cx, 9.0, $cz) @(($cx + 2.0), 10.0, ($cz + 2.0)) $brCap -inflate (-0.004)))
        [void]$els.Add((Make-Elem "br_hi_lug_$n" @($lx, 8.0, $lz) @(($lx + 1.5), 9.0, ($lz + 1.5)) $brLug -inflate (-0.006)))
    }

    # 3. Overhanging Slate-Steel Tabletop (Y=10.0..12.0) + Glowing Inlaid Cyan-Gold Transmutation Circle
    [void]$els.Add((Make-Elem "table_slab"   @(0.5, 10.0, 0.5)  @(15.5, 11.5, 15.5) (BoxFaces 15.0 1.5 15.0 32 0 0 0)))
    [void]$els.Add((Make-Elem "table_rim_n"  @(0.5, 11.5, 0.5)  @(15.5, 12.0, 2.0)  (BoxFaces 15.0 0.5 1.5 32 0 32 11)))
    [void]$els.Add((Make-Elem "table_rim_s"  @(0.5, 11.5, 14.0) @(15.5, 12.0, 15.5) (BoxFaces 15.0 0.5 1.5 32 0 32 11)))
    [void]$els.Add((Make-Elem "table_rim_w"  @(0.5, 11.5, 2.0)  @(2.0,  12.0, 14.0) (BoxFaces 1.5 0.5 12.0 32 0 86 32)))
    [void]$els.Add((Make-Elem "table_rim_e"  @(14.0, 11.5, 2.0) @(15.5, 12.0, 14.0) (BoxFaces 1.5 0.5 12.0 32 0 86 32)))

    $circFaces = [ordered]@{
        north = FaceObj (Make-UV 86 32 24 1)
        south = FaceObj (Make-UV 86 32 24 1)
        east  = FaceObj (Make-UV 86 32 24 1)
        west  = FaceObj (Make-UV 86 32 24 1)
        up    = FaceObj (Make-UV $circX 64 24 24)
        down  = FaceObj (Make-UV 0 0 24 24)
    }
    [void]$els.Add((Make-Elem "transmutation_circle" @(2.0, 11.5, 2.0) @(14.0, 12.0, 14.0) $circFaces -light $glowL))

    # 4. Four Sculpted Angled Brass Emitter Pylons + Glowing Cyan Crystal Prism Tips (at the 4 corners!)
    # Each pylon sits on a solid brass corner collar, rises into a 22.5-deg lower arm and 45-deg inward upper emitter
    # arm, topped with a flush glowing cyan prism tip pointing straight at the levitating hologram!
    $footF  = BoxFaces 2.5 1.0 2.5 110 0 110 0
    $arm1F  = BoxFaces 1.5 2.0 1.5 70 32 110 0
    $arm2F  = BoxFaces 1.5 2.0 1.5 70 32 110 0
    $tipF   = BoxFaces 1.0 1.0 1.0 $tipX 32 $tipX 32

    # NW (-X, -Z) & SW (-X, +Z) lean RIGHT (+X => z: -22.5 / -45)
    # NE (+X, -Z) & SE (+X, +Z) lean LEFT  (-X => z: +22.5 / +45)
    # Slightly tucked in Z toward the corners so they frame the 4 corners cleanly from 3/4, Front, and Side!
    foreach ($py in @(
        @{ n="nw"; fx=1.0; fz=1.0; ax=1.5; az=1.5; ox=2.25; oz=2.25; a1=-22.5; a2=-45; ux=2.0; uz=2.0; uox=2.75; uoz=2.75; tx=2.25; tz=2.25 },
        @{ n="ne"; fx=12.5; fz=1.0; ax=13.0; az=1.5; ox=13.75; oz=2.25; a1=22.5; a2=45; ux=12.5; uz=2.0; uox=13.25; uoz=2.75; tx=12.75; tz=2.25 },
        @{ n="sw"; fx=1.0; fz=12.5; ax=1.5; az=13.0; ox=2.25; oz=13.75; a1=-22.5; a2=-45; ux=2.0; uz=12.5; uox=2.75; uoz=13.25; tx=2.25; tz=12.75 },
        @{ n="se"; fx=12.5; fz=12.5; ax=13.0; az=13.0; ox=13.75; oz=13.75; a1=22.5; a2=45; ux=12.5; uz=12.5; uox=13.25; uoz=13.25; tx=12.75; tz=12.75 }
    )) {
        $n = $py.n
        [void]$els.Add((Make-Elem "pylon_foot_$n" @($py.fx, 12.0, $py.fz) @(($py.fx + 2.5), 13.0, ($py.fz + 2.5)) $footF))
        [void]$els.Add((Make-Elem "pylon_lo_$n"   @($py.ax, 12.5, $py.az) @(($py.ax + 1.5), 14.5, ($py.az + 1.5)) $arm1F `
            -rot ([ordered]@{ origin = @($py.ox, 12.5, $py.oz); axis = "z"; angle = $py.a1 }) -inflate (-0.006)))
        [void]$els.Add((Make-Elem "pylon_hi_$n"   @($py.ux, 14.0, $py.uz) @(($py.ux + 1.5), 16.0, ($py.uz + 1.5)) $arm2F `
            -rot ([ordered]@{ origin = @($py.uox, 14.0, $py.uoz); axis = "z"; angle = $py.a2 }) -inflate (-0.01)))
        # Flush cyan prism tip sharing EXACT same pivot & 45-deg angle as pylon_hi!
        [void]$els.Add((Make-Elem "pylon_tip_$n"  @($py.tx, 16.0, $py.tz) @(($py.tx + 1.0), 17.0, ($py.tz + 1.0)) $tipF `
            -rot ([ordered]@{ origin = @($py.uox, 14.0, $py.uoz); axis = "z"; angle = $py.a2 }) -light $tipL))
    }

    return [ordered]@{
        format_version = "26.3"
        credit         = "TOMYEN Jappa 3D Overhaul - AI Transmutation Table"
        textures       = [ordered]@{
            "0"      = "tomyen:block/transmutation_table_atlas"
            particle = "tomyen:block/transmutation_table_atlas"
        }
        elements       = $els
        display        = [ordered]@{
            gui                  = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, -0.5, 0); scale = @(0.60, 0.60, 0.60) }
            ground               = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
            thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
            firstperson_righthand= [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
            firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        }
    }
}

$mIdle    = Build-TransmutationTable $false
$mWorking = Build-TransmutationTable $true
Audit-Model $mIdle    "transmutation_table"
Audit-Model $mWorking "transmutation_table_working"

[System.IO.File]::WriteAllText($outIdle,    ($mIdle    | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
[System.IO.File]::WriteAllText($outWorking, ($mWorking | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "Wrote $outIdle and $outWorking" -ForegroundColor Green
