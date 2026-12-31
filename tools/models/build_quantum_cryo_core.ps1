# ==============================================================================
# Build Script: quantum_cryo_core (off & on) — Polished Zero-Bleed Edition
# Strict 2.000 px/voxel (128x128 atlas) - 0 mixels, 0 stretched UVs, 0 bleed
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir = "C:\Users\unima\github\TOMYEN"
$texOut  = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\block\quantum_cryo_core_atlas.png"
$modDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\models\block"

$PAL_GUNMETAL  = @("#262b34", "#38404d", "#4c5666", "#647082", "#818fa3")
$PAL_STEEL     = @("#454e5c", "#5d6878", "#788596", "#96a4b5", "#b8c5d6")
$PAL_FROST     = @("#607387", "#7e95ad", "#a1b8cc", "#c7dae8", "#e8f4fc")
$PAL_COPPER    = @("#5c2d1f", "#85432e", "#b05e42", "#d4805a", "#edaa82")
$PAL_BRASS     = @("#573e15", "#825f23", "#ad8433", "#d4ab4e", "#f0d278")
$PAL_CYAN_ON   = @("#0f4f63", "#1b8199", "#30bdd4", "#76ecf5", "#d9ffff")
$PAL_QUANTUM   = @("#2c1e66", "#4b38a3", "#7364d9", "#a3a2f7", "#ebf2ff")
$PAL_GLASS_OFF = @("#1b2833", "#283b4a", "#385163", "#4e6d82", "#6e8fa3")

function Add-FrostTrim($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 11) {
    $f1 = HexColor "#6d8094"
    $f2 = HexColor "#8ca3b8"
    for ($i = 1; $i -lt ($rw - 1); $i++) {
        $h = SmoothHash ([int]($i / 2)) 0 $seed
        if ($h -gt 0.68) {
            Set-Px $bmp ($rx + $i) $ry $(if ($h -gt 0.78) { $f2 } else { $f1 })
        }
    }
}

# Paint 6x6 px cardinal glowing port face (clean glowing icy-cyan ring + deep bore + brass chamfer corners!)
function Paint-PortFace6($bmp, [int]$rx, [int]$ry, [bool]$active) {
    $bM = HexColor "#ad8433"
    $bH = HexColor "#d4ab4e"
    $gD = if ($active) { HexColor "#1b8199" } else { HexColor "#223340" }
    $gM = if ($active) { HexColor "#30bdd4" } else { HexColor "#31495c" }
    $gH = if ($active) { HexColor "#b0ffff" } else { HexColor "#54768c" }
    $bk = HexColor "#0e131a"
    $dk = HexColor "#18212e"
    for ($j = 0; $j -lt 6; $j++) {
        for ($i = 0; $i -lt 6; $i++) {
            $cx = [Math]::Abs($i - 2.5)
            $cy = [Math]::Abs($j - 2.5)
            $m = $cx + $cy
            if ($m -ge 4.5) {
                # Match brass flange seamlessly at 4 corners!
                $c = if ($i -le 1 -and $j -le 1) { $bH } else { $bM }
            } elseif ($cx -le 0.6 -and $cy -le 0.6) {
                $c = $bk
            } elseif ($m -le 1.6) {
                $c = if ($active) { $gH } else { $dk }
            } elseif ($i -le 2 -and $j -le 2) {
                $c = $gH
            } elseif ($i -ge 3 -and $j -ge 3) {
                $c = $gD
            } else {
                $c = $gM
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

# Paint glowing faceted quantum cryo crystal (8x8 px)
function Paint-QuantumCrystal($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$active) {
    $pal = if ($active) { $PAL_QUANTUM } else { $PAL_GLASS_OFF }
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $cyH = HexColor "#c7ffff"
    $cyM = HexColor "#5ce6f2"
    $cx = ($rw - 1) * 0.5
    $cy = ($rh - 1) * 0.5
    $maxD = [Math]::Max(1.0, [Math]::Sqrt($cx*$cx + $cy*$cy))
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy)) / $maxD
            $val = 4.2 - $d * 3.4 + ((SmoothHash $i $j 51) - 0.5) * 0.55
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            $c = $cols[$idx]
            if ($active -and $d -gt 0.72) {
                $c = if ($i -le $cx -and $j -le $cy) { $cyH } else { $cyM }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

# Paint vertical quantum energy beam (4x20 px)
function Paint-PlasmaBeam($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$active) {
    $pal = if ($active) { $PAL_CYAN_ON } else { $PAL_GLASS_OFF }
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $edge = ($i -eq 0 -or $i -eq ($rw - 1))
            $val = if ($edge) { 1.8 } else { 3.7 }
            $val += [Math]::Sin($j * 0.75) * 0.45
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# Paint vertical corner pillar status light strip (2x8 px)
function Paint-PillarLED($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$active) {
    $pal = if ($active) { $PAL_CYAN_ON } else { $PAL_GLASS_OFF }
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $bd = HexColor "#1b222c"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ($j -eq 0 -or $j -eq ($rh - 1)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $bd
            } elseif ($active) {
                $v = if ($j -eq 2 -or $j -eq 3) { 4 } else { 3 }
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$v]
            } else {
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[1]
            }
        }
    }
}

# ==============================================================================
# Clean Zero-Bleed 128x128 Atlas Layout
# ==============================================================================
$atlas = New-Atlas 128 128

# Row 0 (Y=0..31): Pedestal, Top Cap, Emitter Dishes, Collar Well
Paint-JappaPlate $atlas  0  0 30 30 $PAL_GUNMETAL -seed 10 -rivets $true -panelSeam $true   # Pedestal / cap top (15x15)
Paint-JappaPlate $atlas 32  0 30  4 $PAL_GUNMETAL -seed 12 -rivets $true -aoBottom $true    # Pedestal side (30x4)
Add-FrostTrim    $atlas 32  0 30  4 13
Paint-JappaPlate $atlas 32  6 30  3 $PAL_STEEL    -seed 14 -rivets $true -aoTop $true       # Top cap side (30x3)
Add-FrostTrim    $atlas 32  6 30  3 15
Paint-JappaPlate $atlas 32 11 20 20 $PAL_STEEL    -seed 17 -rivets $true -panelSeam $true   # Emitter dish top (18..20)
Paint-JappaPlate $atlas 54 11 18  4 $PAL_STEEL    -seed 19 -rivets $true -aoBottom $true    # Emitter dish side (18x4)
Paint-JappaPlate $atlas 74  0 20 20 $PAL_GUNMETAL -seed 21 -rivets $true -aoBottom $true    # Pillar top / shoe
Paint-JappaPlate $atlas 96  0 16 16 $PAL_FROST    -seed 23 -rivets $true -softBevel $true   # Frost utility plate
Paint-JappaPlate $atlas 114 0 12 12 $PAL_GUNMETAL -seed 25 -rivets $false                   # Dark top collar well floor (12x12)

# Row 1 (Y=32..69): Pillars, Flange, FULL-SIZE Copper & Brass Gyro Ring Blocks!
Paint-JappaPlate $atlas  0 32  6 24 $PAL_GUNMETAL -seed 27 -rivets $true -aoBottom $true -aoTop $true # Corner pillar (3..6 x 23)
Add-FrostTrim    $atlas  0 32  6 24 28
Paint-JappaPlate $atlas  8 32 10  4 $PAL_STEEL    -seed 30 -rivets $true -softBevel $true   # Top flange wall (10x4)
Add-FrostTrim    $atlas  8 32 10  4 31
Paint-JappaPlate $atlas 20 32 10  4 $PAL_FROST    -seed 33 -softBevel $true                 # Top flange rim
# Clean smooth machined brass for octagonal port hubs (ZERO busy speckles!)
Paint-JappaPlate $atlas 32 32 12 12 $PAL_BRASS    -seed 39 -rivets $false -softBevel $true  # Brass port flange (12x12)
Paint-JappaPlate $atlas 46 32 12 12 $PAL_STEEL    -seed 43 -rivets $true                    # Corner shoe cap
# Dedicated wide zero-bleed copper & bronze-copper tiles for Gyro Rings A & B!
Paint-JappaPlate $atlas 60 32 22 22 $PAL_COPPER   -seed 35 -rivets $false -softBevel $true  # Ring A copper (22x22 safe!)
Paint-JappaPlate $atlas 84 32 22 22 $PAL_BRASS    -seed 37 -rivets $false -softBevel $true  # Ring B warm brass (22x22 safe!)
Paint-JappaPlate $atlas 108 32 18 18 $PAL_COPPER  -seed 41 -rivets $false -softBevel $true  # Copper trim utility

# Dedicated Unique Port Faces & Status LEDs (Y=56..71)
Paint-PortFace6  $atlas  0 56 $true                                                         # Port face ON  (6x6)
Paint-PortFace6  $atlas  8 56 $false                                                        # Port face OFF (6x6)
Paint-PillarLED  $atlas 16 56  2  8 $true                                                   # Pillar LED ON  (2x8)
Paint-PillarLED  $atlas 20 56  2  8 $false                                                  # Pillar LED OFF (2x8)
Paint-JappaPlate $atlas 24 56  8  8 $PAL_CYAN_ON  -seed 45 -softBevel $false                # LED side ON
Paint-JappaPlate $atlas 34 56  8  8 $PAL_GLASS_OFF -seed 46 -softBevel $false               # LED side OFF

# Dedicated Quantum Core Glow & Plasma Beam Row (Y=72..127)
Paint-QuantumCrystal $atlas  0 72  8  8 $true                                               # Quantum crystal ON  (8x8)
Paint-QuantumCrystal $atlas 10 72  8  8 $false                                              # Quantum crystal OFF (8x8)
Paint-GlowCore       $atlas 20 72 16 16 $PAL_CYAN_ON                                        # Outer crystal / emitter glow ON (16x16)
Paint-JappaPlate     $atlas 38 72 16 16 $PAL_GLASS_OFF -seed 52 -softBevel $true            # Outer crystal / emitter OFF (16x16)
Paint-PlasmaBeam     $atlas 56 72  4 20 $true                                               # Vertical plasma beam ON  (4x20)
Paint-PlasmaBeam     $atlas 62 72  4 20 $false                                              # Vertical plasma beam OFF (4x20)
Paint-GlowCore       $atlas 68 72 16 16 $PAL_QUANTUM                                        # Inner quantum heart ON  (16x16)
Paint-JappaPlate     $atlas 86 72 16 16 $PAL_GLASS_OFF -seed 55 -softBevel $true            # Inner quantum heart OFF (16x16)

$atlas.Save($texOut, [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()
Write-Host "Saved zero-bleed atlas: $texOut"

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

function Add-OctagonLayer($list, [string]$baseName, [double]$y0, [double]$y1, [double]$diam, [double]$flatW,
                          [int]$sideX, [int]$sideY, [int]$topX, [int]$topY, [int]$light = 0, [double]$rotInflate = -0.008) {
    $r = $diam * 0.5
    $hw = $flatW * 0.5
    $yc = ($y0 + $y1) * 0.5
    $dy = $y1 - $y0
    $list.Add((Make-Elem "${baseName}_a" @((8 - $hw), $y0, (8 - $r)) @((8 + $hw), $y1, (8 + $r)) (BoxFaces $flatW $dy $diam $sideX $sideY $topX $topY) -light $light)) | Out-Null
    $list.Add((Make-Elem "${baseName}_b" @((8 - $r), $y0, (8 - $hw)) @((8 + $r), $y1, (8 + $hw)) (BoxFaces $diam $dy $flatW $sideX $sideY $topX $topY) -light $light -inflate -0.004)) | Out-Null
    $rot45 = [ordered]@{ origin = @(8, $yc, 8); axis = "y"; angle = 45 }
    $list.Add((Make-Elem "${baseName}_c" @((8 - $hw), $y0, (8 - $r)) @((8 + $hw), $y1, (8 + $r)) (BoxFaces $flatW $dy $diam $sideX $sideY $topX $topY) -rot $rot45 -light $light -inflate $rotInflate)) | Out-Null
    $list.Add((Make-Elem "${baseName}_d" @((8 - $r), $y0, (8 - $hw)) @((8 + $r), $y1, (8 + $hw)) (BoxFaces $diam $dy $flatW $sideX $sideY $topX $topY) -rot $rot45 -light $light -inflate ($rotInflate - 0.004))) | Out-Null
}

function Build-QuantumCryoCore([bool]$active) {
    $els = New-Object System.Collections.ArrayList

    $portX   = if ($active) { 0 } else { 8 }
    $ledX    = if ($active) { 16 } else { 20 }
    $ledSdX  = if ($active) { 24 } else { 34 }
    $crysX   = if ($active) { 0 } else { 10 }
    $emitX   = if ($active) { 20 } else { 38 }
    $beamX   = if ($active) { 56 } else { 62 }
    $heartX  = if ($active) { 68 } else { 86 }
    $glowL   = if ($active) { 12 } else { 0 }
    $coreL   = if ($active) { 15 } else { 0 }
    $portL   = if ($active) { 14 } else { 0 }

    # 1. Heavy Chamfered Base Pedestal (Y=0..2.0) & Top Cap (Y=13.5..15.0)
    $els.Add((Make-Elem "base_pedestal" @(0.5, 0, 0.5) @(15.5, 2.0, 15.5) (BoxFaces 15 2.0 15 32 0 0 0))) | Out-Null
    $els.Add((Make-Elem "top_cap" @(0.5, 13.5, 0.5) @(15.5, 15.0, 15.5) (BoxFaces 15 1.5 15 32 6 0 0))) | Out-Null

    # 2. Central Lower & Upper Octagonal Emitter Dishes
    Add-OctagonLayer $els "emitter_lo" 2.0 3.0 9 4.0 54 11 32 11
    $els.Add((Make-Elem "emitter_glow_lo" @(6, 3.0, 6) @(10, 3.5, 10) (BoxFaces 4 0.5 4 $emitX 72 $emitX 72) -light $glowL)) | Out-Null
    Add-OctagonLayer $els "emitter_hi" 12.5 13.5 9 4.0 54 11 32 11
    $els.Add((Make-Elem "emitter_glow_hi" @(6, 12.0, 6) @(10, 12.5, 10) (BoxFaces 4 0.5 4 $emitX 72 $emitX 72) -light $glowL)) | Out-Null

    # 3. Raised Hollow Octagonal Top Collar Flange (Y=15.0..16.0) + clean recessed floor (Y=15.0..15.5, NO z-fight!)
    Add-OctagonLayer $els "top_flange_floor" 15.0 15.5 6.0 2.5 8 32 114 0
    $tfA = BoxFaces 3.5 1.0 1.0 8 32 20 32
    $tfB = BoxFaces 1.0 1.0 3.5 8 32 20 32
    $rot45T = [ordered]@{ origin = @(8, 15.5, 8); axis = "y"; angle = 45 }
    $els.Add((Make-Elem "top_fl_n"  @(6.25, 15.0, 3.5)  @(9.75, 16.0, 4.5)  $tfA)) | Out-Null
    $els.Add((Make-Elem "top_fl_s"  @(6.25, 15.0, 11.5) @(9.75, 16.0, 12.5) $tfA)) | Out-Null
    $els.Add((Make-Elem "top_fl_w"  @(3.5, 15.0, 6.25)  @(4.5, 16.0, 9.75)  $tfB)) | Out-Null
    $els.Add((Make-Elem "top_fl_e"  @(11.5, 15.0, 6.25) @(12.5, 16.0, 9.75) $tfB)) | Out-Null
    $els.Add((Make-Elem "top_fl_nw" @(6.25, 15.0, 3.5)  @(9.75, 16.0, 4.5)  $tfA -rot $rot45T -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "top_fl_se" @(6.25, 15.0, 11.5) @(9.75, 16.0, 12.5) $tfA -rot $rot45T -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "top_fl_sw" @(3.5, 15.0, 6.25)  @(4.5, 16.0, 9.75)  $tfB -rot $rot45T -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "top_fl_ne" @(11.5, 15.0, 6.25) @(12.5, 16.0, 9.75) $tfB -rot $rot45T -inflate -0.008)) | Out-Null

    # 4. Four Sculpted Corner Containment Pillars + Stepped Shoes + Recessed LED Strips
    $pilF = BoxFaces 1.5 11.5 1.5 0 32 74 0
    $shoeF = BoxFaces 2.5 2.0 2.5 0 32 46 32
    $ledF = [ordered]@{
        north = FaceObj (Make-UV $ledX 56 2 8)
        south = FaceObj (Make-UV $ledX 56 2 8)
        east  = FaceObj (Make-UV $ledX 56 2 8)
        west  = FaceObj (Make-UV $ledX 56 2 8)
        up    = FaceObj (Make-UV $ledSdX 56 2 2)
        down  = FaceObj (Make-UV $ledSdX 56 2 2)
    }
    foreach ($c in @(
        @("nw", 1.0, 1.0, 0.5, 0.5, 0.5, 0.5),
        @("ne", 13.5, 1.0, 13.0, 0.5, 14.5, 0.5),
        @("sw", 1.0, 13.5, 0.5, 13.0, 0.5, 14.5),
        @("se", 13.5, 13.5, 13.0, 13.0, 14.5, 14.5)
    )) {
        $n = $c[0]; $px = $c[1]; $pz = $c[2]; $sx = $c[3]; $sz = $c[4]; $lx = $c[5]; $lz = $c[6]
        $els.Add((Make-Elem "pillar_$n" @($px, 2.0, $pz) @(($px + 1.5), 13.5, ($pz + 1.5)) $pilF)) | Out-Null
        $els.Add((Make-Elem "shoe_lo_$n" @($sx, 2.0, $sz) @(($sx + 2.5), 4.0, ($sz + 2.5)) $shoeF)) | Out-Null
        $els.Add((Make-Elem "shoe_hi_$n" @($sx, 11.5, $sz) @(($sx + 2.5), 13.5, ($sz + 2.5)) $shoeF)) | Out-Null
        $els.Add((Make-Elem "led_lo_$n" @($lx, 2.5, $lz) @(($lx + 1.0), 6.5, ($lz + 1.0)) $ledF -light $glowL -inflate -0.008)) | Out-Null
        $els.Add((Make-Elem "led_hi_$n" @($lx, 9.0, $lz) @(($lx + 1.0), 13.0, ($lz + 1.0)) $ledF -light $glowL -inflate -0.008)) | Out-Null
    }

    # 5. Four Sleek Cardinal Octagonal Brass Pipe Ports (D=5.0, W=2.0 — wide sightlines into core!)
    $brFlNS  = BoxFaces 2.0 5.0 1.0 32 32 32 32
    $brFlNS2 = BoxFaces 5.0 2.0 1.0 32 32 32 32
    $portCapNS = [ordered]@{
        north = FaceObj (Make-UV $portX 56 6 6)
        south = FaceObj (Make-UV $portX 56 6 6)
        east  = FaceObj (Make-UV 32 32 1 6)
        west  = FaceObj (Make-UV 32 32 1 6)
        up    = FaceObj (Make-UV 32 32 6 1)
        down  = FaceObj (Make-UV 32 32 6 1)
    }
    $rotZ45 = [ordered]@{ origin = @(8, 8, 8); axis = "z"; angle = 45 }
    # North port (-Z)
    $els.Add((Make-Elem "port_na" @(7.0, 5.5, 1.0) @(9.0, 10.5, 2.0) $brFlNS)) | Out-Null
    $els.Add((Make-Elem "port_nb" @(5.5, 7.0, 1.0) @(10.5, 9.0, 2.0) $brFlNS2 -inflate -0.004)) | Out-Null
    $els.Add((Make-Elem "port_nc" @(7.0, 5.5, 1.0) @(9.0, 10.5, 2.0) $brFlNS -rot $rotZ45 -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "port_nd" @(5.5, 7.0, 1.0) @(10.5, 9.0, 2.0) $brFlNS2 -rot $rotZ45 -inflate -0.012)) | Out-Null
    $els.Add((Make-Elem "port_face_n" @(6.5, 6.5, 0.5) @(9.5, 9.5, 1.0) $portCapNS -light $portL)) | Out-Null
    # South port (+Z)
    $els.Add((Make-Elem "port_sa" @(7.0, 5.5, 14.0) @(9.0, 10.5, 15.0) $brFlNS)) | Out-Null
    $els.Add((Make-Elem "port_sb" @(5.5, 7.0, 14.0) @(10.5, 9.0, 15.0) $brFlNS2 -inflate -0.004)) | Out-Null
    $els.Add((Make-Elem "port_sc" @(7.0, 5.5, 14.0) @(9.0, 10.5, 15.0) $brFlNS -rot $rotZ45 -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "port_sd" @(5.5, 7.0, 14.0) @(10.5, 9.0, 15.0) $brFlNS2 -rot $rotZ45 -inflate -0.012)) | Out-Null
    $els.Add((Make-Elem "port_face_s" @(6.5, 6.5, 15.0) @(9.5, 9.5, 15.5) $portCapNS -light $portL)) | Out-Null

    $brFlEW  = BoxFaces 1.0 5.0 2.0 32 32 32 32
    $brFlEW2 = BoxFaces 1.0 2.0 5.0 32 32 32 32
    $portCapEW = [ordered]@{
        east  = FaceObj (Make-UV $portX 56 6 6)
        west  = FaceObj (Make-UV $portX 56 6 6)
        north = FaceObj (Make-UV 32 32 1 6)
        south = FaceObj (Make-UV 32 32 1 6)
        up    = FaceObj (Make-UV 32 32 1 6)
        down  = FaceObj (Make-UV 32 32 1 6)
    }
    $rotX45 = [ordered]@{ origin = @(8, 8, 8); axis = "x"; angle = 45 }
    # West port (-X)
    $els.Add((Make-Elem "port_wa" @(1.0, 5.5, 7.0) @(2.0, 10.5, 9.0) $brFlEW)) | Out-Null
    $els.Add((Make-Elem "port_wb" @(1.0, 7.0, 5.5) @(2.0, 9.0, 10.5) $brFlEW2 -inflate -0.004)) | Out-Null
    $els.Add((Make-Elem "port_wc" @(1.0, 5.5, 7.0) @(2.0, 10.5, 9.0) $brFlEW -rot $rotX45 -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "port_wd" @(1.0, 7.0, 5.5) @(2.0, 9.0, 10.5) $brFlEW2 -rot $rotX45 -inflate -0.012)) | Out-Null
    $els.Add((Make-Elem "port_face_w" @(0.5, 6.5, 6.5) @(1.0, 9.5, 9.5) $portCapEW -light $portL)) | Out-Null
    # East port (+X)
    $els.Add((Make-Elem "port_ea" @(14.0, 5.5, 7.0) @(15.0, 10.5, 9.0) $brFlEW)) | Out-Null
    $els.Add((Make-Elem "port_eb" @(14.0, 7.0, 5.5) @(15.0, 9.0, 10.5) $brFlEW2 -inflate -0.004)) | Out-Null
    $els.Add((Make-Elem "port_ec" @(14.0, 5.5, 7.0) @(15.0, 10.5, 9.0) $brFlEW -rot $rotX45 -inflate -0.008)) | Out-Null
    $els.Add((Make-Elem "port_ed" @(14.0, 7.0, 5.5) @(15.0, 9.0, 10.5) $brFlEW2 -rot $rotX45 -inflate -0.012)) | Out-Null
    $els.Add((Make-Elem "port_face_e" @(15.0, 6.5, 6.5) @(15.5, 9.5, 9.5) $portCapEW -light $portL)) | Out-Null

    # 6. Dual Interlocking Angled Copper & Brass Magnetic Containment Rings (ZERO UV bleed!)
    $barNS  = BoxFaces 10.0 1.0 1.0 60 32 60 32
    $barEW  = BoxFaces 1.0 1.0 8.0 60 32 60 32
    $rotRA = [ordered]@{ origin = @(8, 8, 8); axis = "z"; angle = 22.5 }
    $els.Add((Make-Elem "ring_a_n" @(3.0, 7.5, 3.0) @(13.0, 8.5, 4.0)  $barNS -rot $rotRA)) | Out-Null
    $els.Add((Make-Elem "ring_a_s" @(3.0, 7.5, 12.0) @(13.0, 8.5, 13.0) $barNS -rot $rotRA)) | Out-Null
    $els.Add((Make-Elem "ring_a_w" @(3.0, 7.5, 4.0) @(4.0, 8.5, 12.0)  $barEW -rot $rotRA)) | Out-Null
    $els.Add((Make-Elem "ring_a_e" @(12.0, 7.5, 4.0) @(13.0, 8.5, 12.0) $barEW -rot $rotRA)) | Out-Null

    $barNS2 = BoxFaces 9.0 1.0 1.0 84 32 84 32
    $barEW2 = BoxFaces 1.0 1.0 7.0 84 32 84 32
    $rotRB = [ordered]@{ origin = @(8, 8, 8); axis = "x"; angle = -22.5 }
    $els.Add((Make-Elem "ring_b_n" @(3.5, 7.5, 3.5) @(12.5, 8.5, 4.5)  $barNS2 -rot $rotRB -inflate -0.01)) | Out-Null
    $els.Add((Make-Elem "ring_b_s" @(3.5, 7.5, 11.5) @(12.5, 8.5, 12.5) $barNS2 -rot $rotRB -inflate -0.01)) | Out-Null
    $els.Add((Make-Elem "ring_b_w" @(3.5, 7.5, 4.5) @(4.5, 8.5, 11.5)  $barEW2 -rot $rotRB -inflate -0.01)) | Out-Null
    $els.Add((Make-Elem "ring_b_e" @(11.5, 7.5, 4.5) @(12.5, 8.5, 11.5) $barEW2 -rot $rotRB -inflate -0.01)) | Out-Null

    # 7. Vertical Quantum Plasma Beam connecting lower & upper emitter dishes
    $els.Add((Make-Elem "beam_vert" @(7.0, 3.0, 7.0) @(9.0, 12.5, 9.0) (BoxFaces 2.0 9.5 2.0 $beamX 72 $emitX 72) -light $coreL)) | Out-Null

    # 8. Levitating Multi-Faceted Quantum Cryo Core Crystal!
    $crysFaces = BoxFaces 4.0 4.0 4.0 $crysX 72 $crysX 72
    $els.Add((Make-Elem "core_crystal_y" @(6.0, 6.0, 6.0) @(10.0, 10.0, 10.0) $crysFaces -rot ([ordered]@{ origin = @(8, 8, 8); axis = "y"; angle = 45 }) -light $coreL)) | Out-Null
    $els.Add((Make-Elem "core_crystal_x" @(6.0, 6.0, 6.0) @(10.0, 10.0, 10.0) $crysFaces -rot ([ordered]@{ origin = @(8, 8, 8); axis = "x"; angle = 45 }) -light $coreL -inflate -0.012)) | Out-Null
    $els.Add((Make-Elem "core_heart" @(6.5, 6.5, 6.5) @(9.5, 9.5, 9.5) (BoxFaces 3.0 3.0 3.0 $heartX 72 $heartX 72) -light $coreL -inflate -0.008)) | Out-Null

    $display = [ordered]@{
        gui                  = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
        ground               = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
        fixed                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
        thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
        firstperson_righthand= [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
    }

    return [ordered]@{
        format_version = "26.3"
        credit         = "TOMYEN Jappa 3D Overhaul"
        textures       = [ordered]@{
            "0"      = "tomyen:block/quantum_cryo_core_atlas"
            particle = "tomyen:block/quantum_cryo_core_atlas"
        }
        elements       = $els
        display        = $display
    }
}

$mOff = Build-QuantumCryoCore $false
$mOn  = Build-QuantumCryoCore $true
Audit-Model $mOff "quantum_cryo_core_off"
Audit-Model $mOn  "quantum_cryo_core_on"

[System.IO.File]::WriteAllText((Join-Path $modDir "quantum_cryo_core_off.json"), ($mOff | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
[System.IO.File]::WriteAllText((Join-Path $modDir "quantum_cryo_core_on.json"),  ($mOn  | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "Wrote polished quantum_cryo_core_off.json and quantum_cryo_core_on.json"
