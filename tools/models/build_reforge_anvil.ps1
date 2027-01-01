# ==============================================================================
# TOMYEN 3D Block Builder: reforge_anvil (idle + active)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretched UVs, Mojang Jappa
# ==============================================================================
$ErrorActionPreference = "Stop"
$repoRoot = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $repoRoot "tools\jappa_3d_helpers.ps1")

$atlasPath = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\block\reforge_anvil_atlas.png"
$outIdle   = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\reforge_anvil.json"
$outActive = Join-Path $repoRoot "src\main\resources\assets\tomyen\models\block\reforge_anvil_active.json"

$bmp = New-Atlas 128 128

# Calm Mojang Jappa Anvil / Data Center Palettes (matched to neural_reforge_anvil_turnaround_v2)
$PAL_ANVIL_DARK = @("#1c2026", "#272c34", "#353c46", "#464f5c", "#5b6575")
$PAL_ANVIL_DECK = @("#262b33", "#363d47", "#48515e", "#5e6978", "#788596")
$PAL_BRASS_CLMP = @("#5c3f18", "#875f25", "#b58536", "#dbad4f", "#f5d47a")
$PAL_CYAN_ON    = @("#0f6670", "#1ea3ad", "#42e3e8", "#96fffb", "#ebffff")
$PAL_CYAN_OFF   = @("#133338", "#1d4c54", "#296973", "#3d8b96", "#5ab0ba")

# Helper: Paint 22x20 inlaid antique-gold & cyan calibration grid on top of the anvil forging deck!
function Paint-CalibrationDeck($atlas, [int]$rx, [int]$ry, [bool]$active) {
    $st0 = HexColor "#21262e"; $st1 = HexColor "#2d333d"; $st2 = HexColor "#39414d"
    $g0  = HexColor "#8a6224"; $g1  = HexColor "#c7963c"; $g2  = HexColor "#f2cf74"
    $c0  = if ($active) { HexColor "#1da3b0" } else { HexColor "#1d4c54" }
    $c1  = if ($active) { HexColor "#5ef7f2" } else { HexColor "#327a85" }
    $c2  = if ($active) { HexColor "#e6ffff" } else { HexColor "#5ca8b3" }

    $cx = 10.5; $cy = 9.5
    for ($j = 0; $j -lt 20; $j++) {
        for ($i = 0; $i -lt 22; $i++) {
            $n = SmoothHash $i $j 147
            $c = if ($n -gt 0.62) { $st2 } elseif ($n -gt 0.34) { $st1 } else { $st0 }

            # Outer antique-gold calibration border frame (inset 1px from steel rim)
            $onOuter = (($i -eq 1 -or $i -eq 20) -and $j -ge 1 -and $j -le 18) -or (($j -eq 1 -or $j -eq 18) -and $i -ge 1 -and $i -le 20)
            if ($onOuter) {
                $c = if ($i + $j -lt 16) { $g2 } elseif ($i + $j -gt 28) { $g0 } else { $g1 }
            }

            # Inner cross-grid lines (gold circuit traces)
            if ($i -ge 2 -and $i -le 19 -and $j -ge 2 -and $j -le 17) {
                $dx = [Math]::Abs($i - $cx); $dy = [Math]::Abs($j - $cy)
                $man = $dx + $dy
                # Inscribed gold diamond
                if ([Math]::Abs($man - 7.5) -le 0.65) {
                    $c = if ($i -lt 11) { $g2 } else { $g1 }
                }
                # Inner gold square
                if (([Math]::Abs($dx - 3.5) -le 0.55 -and $dy -le 4.0) -or ([Math]::Abs($dy - 3.5) -le 0.55 -and $dx -le 4.0)) {
                    $c = $g1
                }
                # Cardinal & center glowing cyan calibration nodes
                if (($dx -le 0.7 -and [Math]::Abs($dy - 7.0) -le 0.7) -or ($dy -le 0.7 -and [Math]::Abs($dx - 7.5) -le 0.7)) {
                    $c = $c1
                }
                if (($dx -le 0.7 -and [Math]::Abs($dy - 3.5) -le 0.7) -or ($dy -le 0.7 -and [Math]::Abs($dx - 3.5) -le 0.7)) {
                    $c = $c1
                }
                if ($dx -le 1.2 -and $dy -le 1.2) {
                    $c = if ($dx -le 0.6 -and $dy -le 0.6) { $c2 } else { $c1 }
                }
                # Corner glowing cyan micro-nodes
                if (($i -eq 2 -or $i -eq 19) -and ($j -eq 2 -or $j -eq 17)) {
                    $c = $c0
                }
            }
            Set-Px $atlas ($rx + $i) ($ry + $j) $c
        }
    }
}

# ==============================================================================
# Clean Zero-Bleed 128x128 Atlas Layout (Strict 2.000 px/voxel)
# ==============================================================================
# Row 0 (Y=0..31): Anvil Plinth, Waist, Deck & Brass Clamps
Paint-JappaPlate $bmp  0  0 30 30 $PAL_ANVIL_DARK -seed 301 -panelSeam $true -aoBottom $true   # Plinth/base (30x30)
Paint-JappaPlate $bmp 32  0 30  6 $PAL_ANVIL_DECK -seed 302 -aoBottom $true                    # Plinth rim & top collar (30x6)
Paint-JappaPlate $bmp 32  8 26 14 $PAL_ANVIL_DARK -seed 303 -aoBottom $true -aoTop $true       # Anvil waist & head walls (26x14)
Paint-JappaPlate $bmp 62  0 26 24 $PAL_ANVIL_DECK -seed 304 -softBevel $true                   # Forging deck side/top & horn (26x24)
Paint-JappaPlate $bmp 92  0 18 18 $PAL_BRASS_CLMP -seed 305 -softBevel $true -aoBottom $true -rivets $false   # Smooth brushed antique brass clamps (18x18)
Paint-JappaPlate $bmp 112 0 14 14 $PAL_ANVIL_DARK -seed 306 -softBevel $true                   # Port keystones (14x14)
# Dark recessed fiber port opening on keystone (4x4 centered inside 112,0)
for ($j = 4; $j -lt 8; $j++) {
    for ($i = 3; $i -lt 7; $i++) { Set-Px $bmp (112 + $i) $j (HexColor "#0e1318") }
}

# Row 1 (Y=32..63): Glowing Fiber Strips, Cyan Laser Emitters, Holographic Halo Strips
$cOn0 = HexColor "#22c4cc"; $cOn1 = HexColor "#8ffff9"; $gOn = HexColor "#f2cf74"
$cOff0 = HexColor "#1b4a52"; $cOff1 = HexColor "#317480"; $gOff = HexColor "#8a6224"
for ($i = 0; $i -lt 28; $i++) {
    # Plinth fiber channel ON (0,32, 28x2) & OFF (0,36, 28x2)
    Set-Px $bmp $i 32 $(if ($i % 6 -eq 2) { $cOn1 } else { $cOn0 })
    Set-Px $bmp $i 33 $cOn1
    Set-Px $bmp $i 36 $cOff0
    Set-Px $bmp $i 37 $cOff1
    # Holographic halo gold-cyan alternating ring strip ON (0,42, 28x2) & OFF (0,46, 28x2)
    $isGold = (($i / 2) % 2 -eq 0)
    Set-Px $bmp $i 42 $(if ($isGold) { $gOn } else { $cOn1 })
    Set-Px $bmp $i 43 $(if ($isGold) { $gOn } else { $cOn0 })
    Set-Px $bmp $i 46 $(if ($isGold) { $gOff } else { $cOff1 })
    Set-Px $bmp $i 47 $(if ($isGold) { $gOff } else { $cOff0 })
}
# Crystal laser calibration emitters ON (32,32, 12x12) & OFF (46,32, 12x12)
Paint-GlowCore $bmp 32 32 12 12 $PAL_CYAN_ON
Paint-GlowCore $bmp 46 32 12 12 $PAL_CYAN_OFF

# Row 2 (Y=64..95): Two Dedicated 22x20 Inlaid Calibration Decks (ACTIVE + IDLE)
Paint-CalibrationDeck $bmp  0 64 $true
Paint-CalibrationDeck $bmp 26 64 $false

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

function Build-ReforgeAnvil([bool]$active) {
    $els = New-Object System.Collections.ArrayList

    $fiberY = if ($active) { 32 } else { 36 }
    $haloY  = if ($active) { 42 } else { 46 }
    $cryX   = if ($active) { 32 } else { 46 }
    $deckX  = if ($active) { 0 }  else { 26 }
    $glowL  = if ($active) { 14 } else { 5 }
    $ringL  = if ($active) { 15 } else { 6 }

    # 1. Stepped Dark-Slate Plinth Base (Y=0..3.0) with Recessed Cyan Fiber Conduit Band & 4 Cardinal Port Keystones
    [void]$els.Add((Make-Elem "plinth_bot"   @(0.5, 0.0, 0.5) @(15.5, 1.0, 15.5) (BoxFaces 15.0 1.0 15.0 32 0 0 0)))
    [void]$els.Add((Make-Elem "plinth_fiber" @(1.0, 1.0, 1.0) @(15.0, 1.5, 15.0) (BoxFaces 14.0 0.5 14.0 0 $fiberY 0 0) -light $glowL))
    [void]$els.Add((Make-Elem "plinth_top"   @(0.5, 1.5, 0.5) @(15.5, 3.0, 15.5) (BoxFaces 15.0 1.5 15.0 32 0 0 0)))

    # 4 Cardinal Fiber Port Keystones interrupting the plinth fiber band
    [void]$els.Add((Make-Elem "port_n" @(6.0, 0.0, 0.0)  @(10.0, 2.5, 1.5)  (BoxFaces 4.0 2.5 1.5 112 0 32 0) -inflate (-0.004)))
    [void]$els.Add((Make-Elem "port_s" @(6.0, 0.0, 14.5) @(10.0, 2.5, 16.0) (BoxFaces 4.0 2.5 1.5 112 0 32 0) -inflate (-0.004)))
    [void]$els.Add((Make-Elem "port_w" @(0.0, 0.0, 6.0)  @(1.5, 2.5, 10.0)  (BoxFaces 1.5 2.5 4.0 112 0 32 0) -inflate (-0.004)))
    [void]$els.Add((Make-Elem "port_e" @(14.5, 0.0, 6.0) @(16.0, 2.5, 10.0) (BoxFaces 1.5 2.5 4.0 112 0 32 0) -inflate (-0.004)))

    # 2. Heavy Anvil Waist Pedestal (3.5..12.5, Y=3.0..7.0) + 4 Antique-Brass Corner Clamp Brackets
    [void]$els.Add((Make-Elem "anvil_waist_lo" @(3.0, 3.0, 3.5) @(13.0, 4.5, 13.0) (BoxFaces 10.0 1.5 9.5 32 8 0 0)))
    [void]$els.Add((Make-Elem "anvil_waist_hi" @(4.0, 4.5, 4.5) @(12.0, 7.0, 12.5) (BoxFaces 8.0 2.5 8.0 32 8 0 0)))

    $clampF = BoxFaces 2.0 2.0 2.0 92 0 92 0
    foreach ($cl in @(
        @("nw", 2.5, 3.0),
        @("ne", 11.5, 3.0),
        @("sw", 2.5, 11.5),
        @("se", 11.5, 11.5)
    )) {
        [void]$els.Add((Make-Elem "brass_clamp_$($cl[0])" @($cl[1], 3.0, $cl[2]) @(($cl[1] + 2.0), 5.0, ($cl[2] + 2.0)) $clampF -inflate (-0.005)))
    }

    # 3. Massive Classic Blacksmith Anvil Head (X=1.5..14.5, Y=7.0..10.5, Z=3.5..14.5) + Protruding North Horn (Z=0.5..3.5)!
    [void]$els.Add((Make-Elem "anvil_head" @(1.5, 7.0, 3.5) @(14.5, 10.5, 14.5) (BoxFaces 13.0 3.5 11.0 32 8 62 0)))
    # Tapered two-step classic anvil horn protruding forward (-Z)
    [void]$els.Add((Make-Elem "anvil_horn_base" @(4.5, 7.5, 1.5) @(11.5, 10.0, 3.5) (BoxFaces 7.0 2.5 2.0 62 0 62 0)))
    [void]$els.Add((Make-Elem "anvil_horn_tip"  @(5.5, 8.0, 0.0) @(10.5, 9.5,  1.5) (BoxFaces 5.0 1.5 1.5 62 0 62 0)))

    # 4. Inlaid Antique-Gold & Cyan Calibration Matrix Top Plate (X=2.5..13.5 [11vox=22px], Z=4.0..14.0 [10vox=20px], Y=10.5..11.0)
    $deckFaces = [ordered]@{
        up    = FaceObj (Make-UV $deckX 64 22 20) 0 "#0"
        down  = FaceObj (Make-UV 0 0 22 20) 0 "#0"
        north = FaceObj (Make-UV 62 0 22 1) 0 "#0"
        south = FaceObj (Make-UV 62 0 22 1) 0 "#0"
        east  = FaceObj (Make-UV 62 0 20 1) 0 "#0"
        west  = FaceObj (Make-UV 62 0 20 1) 0 "#0"
    }
    [void]$els.Add((Make-Elem "calibration_deck" @(2.5, 10.5, 4.0) @(13.5, 11.0, 14.0) $deckFaces -light $(if ($active) { 10 } else { 3 })))

    # 5. Two Rear-Corner 45-deg Angled Cyan Crystal Laser Calibration Emitters (tucked cleanly at back corners!)
    $rotLaserL = [ordered]@{ origin = @(2.5, 10.5, 14.0); axis = "z"; angle = -45 }
    $rotLaserR = [ordered]@{ origin = @(13.5, 10.5, 14.0); axis = "z"; angle = 45 }
    $laserBaseF = BoxFaces 2.0 1.0 2.0 32 0 32 0
    $laserCryF  = BoxFaces 1.5 2.5 1.5 $cryX 32 $cryX 32

    [void]$els.Add((Make-Elem "laser_mount_l" @(1.5, 10.0, 13.0) @(3.5, 11.0, 15.0)  $laserBaseF -rot $rotLaserL -inflate (-0.006)))
    [void]$els.Add((Make-Elem "laser_mount_r" @(12.5, 10.0, 13.0) @(14.5, 11.0, 15.0) $laserBaseF -rot $rotLaserR -inflate (-0.006)))
    [void]$els.Add((Make-Elem "laser_cry_l"   @(1.5, 10.5, 13.0) @(3.0, 13.0, 14.5)  $laserCryF  -rot $rotLaserL -light $ringL))
    [void]$els.Add((Make-Elem "laser_cry_r"   @(13.0, 10.5, 13.0) @(14.5, 13.0, 14.5) $laserCryF -rot $rotLaserR -light $ringL))

    # 6. Hovering Cyan-and-Gold Holographic Calibration Halo Ring (Y=14.5..15.0, sleek stepped octagon centered over the deck!)
    $railNS = BoxFaces 4.0 0.5 0.5 0 $haloY 0 $haloY
    $railEW = BoxFaces 0.5 0.5 4.0 0 $haloY 0 $haloY
    $stepH  = BoxFaces 1.0 0.5 0.5 0 $haloY 0 $haloY
    $stepV  = BoxFaces 0.5 0.5 1.0 0 $haloY 0 $haloY
    [void]$els.Add((Make-Elem "halo_n"   @(6.0, 14.5, 5.5)  @(10.0, 15.0, 6.0)  $railNS -light $ringL))
    [void]$els.Add((Make-Elem "halo_s"   @(6.0, 14.5, 12.0) @(10.0, 15.0, 12.5) $railNS -light $ringL))
    [void]$els.Add((Make-Elem "halo_w"   @(4.5, 14.5, 7.0)  @(5.0,  15.0, 11.0) $railEW -light $ringL))
    [void]$els.Add((Make-Elem "halo_e"   @(11.0, 14.5, 7.0) @(11.5, 15.0, 11.0) $railEW -light $ringL))
    [void]$els.Add((Make-Elem "halo_nw1" @(5.0, 14.5, 6.0)  @(6.0,  15.0, 6.5)  $stepH  -light $ringL -inflate (-0.004)))
    [void]$els.Add((Make-Elem "halo_nw2" @(4.5, 14.5, 6.5)  @(5.0,  15.0, 7.5)  $stepV  -light $ringL -inflate (-0.004)))
    [void]$els.Add((Make-Elem "halo_ne1" @(10.0, 14.5, 6.0) @(11.0, 15.0, 6.5)  $stepH  -light $ringL -inflate (-0.004)))
    [void]$els.Add((Make-Elem "halo_ne2" @(11.0, 14.5, 6.5) @(11.5, 15.0, 7.5)  $stepV  -light $ringL -inflate (-0.004)))
    [void]$els.Add((Make-Elem "halo_sw1" @(5.0, 14.5, 11.5) @(6.0,  15.0, 12.0) $stepH  -light $ringL -inflate (-0.004)))
    [void]$els.Add((Make-Elem "halo_sw2" @(4.5, 14.5, 10.5) @(5.0,  15.0, 11.5) $stepV  -light $ringL -inflate (-0.004)))
    [void]$els.Add((Make-Elem "halo_se1" @(10.0, 14.5, 11.5) @(11.0, 15.0, 12.0) $stepH -light $ringL -inflate (-0.004)))
    [void]$els.Add((Make-Elem "halo_se2" @(11.0, 14.5, 10.5) @(11.5, 15.0, 11.5) $stepV -light $ringL -inflate (-0.004)))

    return [ordered]@{
        format_version = "26.3"
        credit         = "TOMYEN Jappa 3D - Neural Reforge Anvil (2.000 px/voxel)"
        gui_light      = "front"
        texture_size   = @(128, 128)
        textures       = [ordered]@{
            "0"      = "tomyen:block/reforge_anvil_atlas"
            particle = "tomyen:block/reforge_anvil_atlas"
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

$idleModel   = Build-ReforgeAnvil $false
$activeModel = Build-ReforgeAnvil $true

Audit-Model $idleModel   "reforge_anvil (idle)"
Audit-Model $activeModel "reforge_anvil (active)"

[System.IO.File]::WriteAllText($outIdle,   ($idleModel   | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
[System.IO.File]::WriteAllText($outActive, ($activeModel | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "DONE! Built idle & active reforge_anvil models cleanly." -ForegroundColor Green
