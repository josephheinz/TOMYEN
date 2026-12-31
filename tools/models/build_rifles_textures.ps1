# ==============================================================================
# Classic Assault Rifles 256x256 Mojang Jappa Texture Overhaul Builder
# Upgrades akm.png, m4.png, galil.png from 64x64 -> crisp 256x256 (4x sharper)
# Preserves 100% exact 4x4 tile UV layout for ALL 85+ animation frames & parts!
# ==============================================================================
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$OutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"
$TS = 64  # Tile size inside 256x256 atlas (4x4 grid)

function Lerp-Color($c0, $c1, [double]$t) {
    $t = ClampVal $t 0.0 1.0
    $r = [int][Math]::Round($c0.R + ($c1.R - $c0.R) * $t)
    $g = [int][Math]::Round($c0.G + ($c1.G - $c0.G) * $t)
    $b = [int][Math]::Round($c0.B + ($c1.B - $c0.B) * $t)
    $a = [int][Math]::Round($c0.A + ($c1.A - $c0.A) * $t)
    return [System.Drawing.Color]::FromArgb($a, $r, $g, $b)
}

function Sample-Ramp([System.Drawing.Color[]]$cols, [double]$v) {
    $max = $cols.Length - 1
    $vc = ClampVal $v 0.0 $max
    $i0 = [int][Math]::Floor($vc)
    $i1 = [Math]::Min($max, $i0 + 1)
    # Quantize slightly toward Mojang Jappa crisp painter steps (3 sub-steps per tone)
    $frac = [Math]::Round(($vc - $i0) * 3.0) / 3.0
    return Lerp-Color $cols[$i0] $cols[$i1] $frac
}

# Soft painterly brushed metal tile (cool hue-shifted ramp, subtle directional grain, ZERO harsh black borders)
function Paint-BrushedMetal {
    param(
        $bmp, [int]$tx, [int]$ty, [string[]]$pal,
        [int]$seed = 1, [bool]$cylindrical = $false, [bool]$vertical = $false,
        [double]$topLift = 0.35, [double]$bottomDrop = 0.35,
        [bool]$softBevel = $false, [double]$grainAmp = 0.42
    )
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $ox = $tx * $TS; $oy = $ty * $TS
    for ($j = 0; $j -lt $TS; $j++) {
        $v = $j / [double]($TS - 1)
        for ($i = 0; $i -lt $TS; $i++) {
            $u = $i / [double]($TS - 1)
            $val = 2.10
            if ($cylindrical) {
                # Round barrel/tube highlight across V (brighter upper ridge, darker belly)
                $val += [Math]::Sin($v * [Math]::PI) * 0.85 - 0.30
                $val += (0.35 - $v) * 0.70
            } else {
                $val += (0.5 - $v) * ($topLift + $bottomDrop)
            }
            # Painterly clumped brushed streak
            if ($vertical) {
                $streak = SmoothHash ([int]($i / 2)) ([int]($j / 10)) $seed
                $fine   = SmoothHash $i ([int]($j / 6)) ($seed + 19)
            } else {
                $streak = SmoothHash ([int]($i / 10)) ([int]($j / 2)) $seed
                $fine   = SmoothHash ([int]($i / 6)) $j ($seed + 19)
            }
            $val += ($streak - 0.5) * $grainAmp * 1.4 + ($fine - 0.5) * $grainAmp * 0.75
            # Subtle diagonal specular sheen
            $val += [Math]::Sin((($i * 0.08) + ($j * 0.11)) + $seed) * 0.16
            if ($softBevel) {
                if ($j -eq 0 -or $j -eq 1) { $val += 0.45 }
                elseif ($j -eq $TS - 1 -or $j -eq $TS - 2) { $val -= 0.50 }
                if ($i -eq 0) { $val += 0.25 }
                elseif ($i -eq $TS - 1) { $val -= 0.30 }
            }
            Set-Px $bmp ($ox + $i) ($oy + $j) (Sample-Ramp $cols $val)
        }
    }
}

# Authentic laminated wood grain (warm hue-shifted walnut/birch/oiled walnut)
function Paint-WoodGrain {
    param(
        $bmp, [int]$tx, [int]$ty, [string[]]$pal,
        [int]$seed = 1, [double]$angleDeg = 0.0, [double]$freq = 0.42,
        [bool]$laminae = $true, [bool]$softBevel = $true, [double]$varnish = 0.22
    )
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $ox = $tx * $TS; $oy = $ty * $TS
    $rad = $angleDeg * [Math]::PI / 180.0
    $ca = [Math]::Cos($rad); $sa = [Math]::Sin($rad)
    for ($j = 0; $j -lt $TS; $j++) {
        $v = $j / [double]($TS - 1)
        for ($i = 0; $i -lt $TS; $i++) {
            $u = $i / [double]($TS - 1)
            $xr = $i * $ca - $j * $sa
            $yr = $i * $sa + $j * $ca
            $warp = (SmoothHash ([int]([Math]::Floor($xr / 9))) ([int]([Math]::Floor($yr / 9))) ($seed + 7) - 0.5) * 4.5
            $warp += [Math]::Sin($xr * 0.11 + $seed) * 2.1
            $ring = [Math]::Sin(($yr + $warp) * $freq)
            $val = 2.05 + $ring * 0.72
            if ($laminae) {
                # Subtle Russian laminated birch/walnut ply bands
                $ply = [Math]::Sin($yr * 0.52 + $warp * 0.28)
                if ($ply -lt -0.78) { $val -= 0.72 }
                elseif ($ply -gt 0.78) { $val += 0.35 }
            }
            # Fine wood fiber streak along grain
            $fiber = SmoothHash ([int]([Math]::Floor($xr / 5))) ([int]([Math]::Floor($yr / 1.5))) ($seed + 31)
            $val += ($fiber - 0.5) * 0.58
            # Warm top-lit varnish sheen
            $val += (0.48 - $v) * 0.42 + [Math]::Sin($u * 3.14) * $varnish
            if ($softBevel) {
                if ($j -le 1) { $val += 0.45 }
                elseif ($j -ge $TS - 2) { $val -= 0.55 }
                if ($i -eq 0) { $val += 0.20 }
                elseif ($i -eq $TS - 1) { $val -= 0.28 }
            }
            Set-Px $bmp ($ox + $i) ($oy + $j) (Sample-Ramp $cols $val)
        }
    }
}

# Clean domed pixel rivet (aspect-compensated, ZERO halo/cross artifacts!)
function Draw-Rivet($bmp, [int]$cx, [int]$cy, [int]$rx, [int]$ry, $colRim, $colHi, $colSh) {
    for ($dy = -$ry; $dy -le $ry; $dy++) {
        for ($dx = -$rx; $dx -le $rx; $dx++) {
            $nx = $dx / [double][Math]::Max(1, $rx)
            $ny = $dy / [double][Math]::Max(1, $ry)
            $d2 = $nx*$nx + $ny*$ny
            if ($d2 -le 1.15) {
                $c = if ($ny -le -0.25) { $colHi } elseif ($ny -ge 0.35) { $colSh } else { $colRim }
                Set-Px $bmp ($cx + $dx) ($cy + $dy) $c
            }
        }
    }
}

# Draw beveled recessed rectangle (ejection ports, vents, cooling slots)
function Draw-RecessedRect($bmp, [int]$x0, [int]$y0, [int]$x1, [int]$y1, $colDeep, $colInner, $colTopSh, $colBotHi, [int]$rim = 2) {
    for ($y = $y0 - $rim; $y -le $y1 + $rim; $y++) {
        for ($x = $x0 - $rim; $x -le $x1 + $rim; $x++) {
            if ($x -ge $x0 -and $x -le $x1 -and $y -ge $y0 -and $y -le $y1) {
                $c = if ($y -le $y0 + 1 -or $x -le $x0 + 1) { $colDeep } else { $colInner }
                Set-Px $bmp $x $y $c
            } elseif ($y -lt $y0) {
                Set-Px $bmp $x $y $colTopSh
            } elseif ($y -gt $y1) {
                Set-Px $bmp $x $y $colBotHi
            } elseif ($x -lt $x0) {
                Set-Px $bmp $x $y $colTopSh
            } else {
                Set-Px $bmp $x $y $colBotHi
            }
        }
    }
}

# Muzzle front face with chamfered octagonal bore opening
function Paint-MuzzleFace($bmp, [int]$tx, [int]$ty, [string[]]$pal, [int]$boreHalf = 11, [int]$seed = 1) {
    Paint-BrushedMetal $bmp $tx $ty $pal -seed $seed -topLift 0.45 -bottomDrop 0.45 -softBevel $true -grainAmp 0.30
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $boreDeep = HexColor "#07090d"
    $boreRim  = HexColor "#141820"
    $ox = $tx * $TS; $oy = $ty * $TS
    $c = 32
    for ($j = 0; $j -lt $TS; $j++) {
        for ($i = 0; $i -lt $TS; $i++) {
            $dx = [Math]::Abs($i - $c + 0.5)
            $dy = [Math]::Abs($j - $c + 0.5)
            $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
            if ($d -le $boreHalf - 1.5) {
                Set-Px $bmp ($ox + $i) ($oy + $j) $boreDeep
            } elseif ($d -le $boreHalf + 1.0) {
                Set-Px $bmp ($ox + $i) ($oy + $j) $boreRim
            } elseif ($d -le $boreHalf + 3.5) {
                # Chamfered steel muzzle crown catching light
                $crown = if ($j -gt $c) { $cols[3] } elseif ($j -lt $c - 2) { $cols[0] } else { $cols[2] }
                Set-Px $bmp ($ox + $i) ($oy + $j) $crown
            } elseif ($d -le $boreHalf + 6.0) {
                $ring = if ($j -lt $c) { $cols[3] } else { $cols[1] }
                Set-Px $bmp ($ox + $i) ($oy + $j) $ring
            }
        }
    }
}

# Checkered / stippled polymer grip texture
function Paint-StippledPolymer($bmp, [int]$tx, [int]$ty, [string[]]$pal, [int]$cell = 8, [int]$seed = 1) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $ox = $tx * $TS; $oy = $ty * $TS
    for ($j = 0; $j -lt $TS; $j++) {
        $v = $j / [double]($TS - 1)
        for ($i = 0; $i -lt $TS; $i++) {
            # Crisp diamond knurl pattern
            $a = (($i + $j) % $cell) / [double]$cell
            $b = (($i - $j + 256) % $cell) / [double]$cell
            $da = [Math]::Abs($a - 0.5) * 2.0
            $db = [Math]::Abs($b - 0.5) * 2.0
            $pyr = 1.0 - [Math]::Max($da, $db)
            $val = 1.2 + $pyr * 1.95
            if ($da -gt 0.78 -or $db -gt 0.78) { $val -= 0.75 }
            $val += (0.5 - $v) * 0.45 + (SmoothHash ([int]($i/2)) ([int]($j/2)) $seed - 0.5) * 0.35
            Set-Px $bmp ($ox + $i) ($oy + $j) (Sample-Ramp $cols $val)
        }
    }
}

# ==============================================================================
# 1. AKM ATLAS (256x256)
# ==============================================================================
Write-Host "Building akm.png (256x256)..."
$akm = New-Atlas 256 256

# Palettes — iconic Russian AKM contrast!
$akBlued   = @("#1f242c", "#2d3542", "#3e4859", "#546175", "#708099")  # Cool blued stamped steel (lifted!)
$akDarkSt  = @("#171b22", "#232a35", "#323b4a", "#455063", "#5c6a82")  # Slightly darker hardware steel
$akSilver  = @("#4d5663", "#697587", "#8794a8", "#a7b3c4", "#cad4e3")  # Satin machined bolt carrier / retainer / sights
$akBolt    = @("#677180", "#8792a3", "#a9b4c4", "#cad4e0", "#e8eef7")  # Gleaming brushed bolt carrier inside port
$akStockW  = @("#4f230f", "#733517", "#994c21", "#bd6730", "#d9894c")  # Rich warm Russian laminated walnut/birch
$akHandW   = @("#451e0c", "#662d14", "#8c421c", "#b05c29", "#cf7b42")  # Slightly richer amber-walnut handguard/grip
$akBakelite= @("#5c1d0d", "#872e14", "#b5431c", "#d65d29", "#ed8247")  # Authentic burnt-orange Russian Bakelite!

# (0,0) Gun steel: barrel, gas tube, gas block, front sight, buttplate, trigger guard, selector
Paint-BrushedMetal $akm 0 0 $akDarkSt -seed 11 -topLift 0.55 -bottomDrop 0.45 -grainAmp 0.42
# Top light chamfer band matching original UV intent for horizontal bars
$c0 = @($akDarkSt | ForEach-Object { HexColor $_ })
for ($j = 0; $j -lt 5; $j++) {
    for ($i = 0; $i -lt $TS; $i++) {
        $v = if ($j -le 2) { 3.6 } else { 2.8 }
        Set-Px $akm $i $j (Sample-Ramp $c0 ($v + (SmoothHash ([int]($i/6)) $j 12 - 0.5)*0.3))
    }
}

# (0,1) Stock wood: rich laminated walnut/birch horizontal grain
Paint-WoodGrain $akm 0 1 $akStockW -seed 21 -angleDeg 2.0 -freq 0.34 -laminae $true -softBevel $true -varnish 0.25

# (0,2) Muzzle brake front face (chamfered crown + crisp dark bore)
Paint-MuzzleFace $akm 0 2 $akDarkSt -boreHalf 13 -seed 31

# (0,3) Drum hub (machined concentric brushed steel cap + center bolt)
Paint-BrushedMetal $akm 0 3 $akBlued -seed 41 -topLift 0.40 -bottomDrop 0.40 -grainAmp 0.30
$cs = @($akSilver | ForEach-Object { HexColor $_ })
$cb = @($akBlued  | ForEach-Object { HexColor $_ })
for ($j = 0; $j -lt $TS; $j++) {
    for ($i = 0; $i -lt $TS; $i++) {
        $dx = $i - 31.5; $dy = $j - 31.5
        $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
        $ang = [Math]::Atan2($dy, $dx)
        if ($d -le 13) {
            $bv = 2.8 + [Math]::Cos($ang * 2.0) * 0.55 - ($d / 13.0) * 0.3
            Set-Px $akm ($i) (192 + $j) (Sample-Ramp $cs $bv)
        } elseif ($d -le 16) {
            Set-Px $akm ($i) (192 + $j) $cb[0]
        } elseif ($d -le 26) {
            $ring = 2.4 + [Math]::Sin($d * 0.9) * 0.35 + (0.5 - $j / 64.0) * 0.5
            Set-Px $akm ($i) (192 + $j) (Sample-Ramp $cb $ring)
        }
    }
}

# (1,0) Receiver shell (north/south/up/down/west): blued steel + bottom edge lip
Paint-BrushedMetal $akm 1 0 $akBlued -seed 51 -topLift 0.60 -bottomDrop 0.45 -grainAmp 0.38
for ($i = 0; $i -lt $TS; $i++) {
    Set-Px $akm (64 + $i) 0 $cb[4]
    Set-Px $akm (64 + $i) 1 $cb[3]
    Set-Px $akm (64 + $i) 2 $cb[3]
    Set-Px $akm (64 + $i) 61 $cb[0]
    Set-Px $akm (64 + $i) 62 $cb[0]
    Set-Px $akm (64 + $i) 63 $cb[0]
}
# Subtle bolt guide & selector shadow hint on west side
for ($i = 10; $i -lt 54; $i++) {
    Set-Px $akm (64 + $i) 28 $cb[1]
    Set-Px $akm (64 + $i) 29 $cb[3]
}

# (1,1) Upper handguard & pistol grip wood (warm diagonal laminae so grip looks rich & carved!)
Paint-WoodGrain $akm 1 1 $akHandW -seed 61 -angleDeg -30.0 -freq 0.38 -laminae $true -softBevel $true -varnish 0.18

# (1,2) Iconic Russian BAKELITE magazine! Burnt-orange/terracotta resin + subtle fibers + molded ribs + steel feed lip
$bkCols = @($akBakelite | ForEach-Object { HexColor $_ })
$ox = 64; $oy = 128
for ($j = 0; $j -lt $TS; $j++) {
    $v = $j / [double]($TS - 1)
    for ($i = 0; $i -lt $TS; $i++) {
        $u = $i / [double]($TS - 1)
        # Authentic Bakelite organic swirling phenolic fiber texture
        $swirl = (SmoothHash ([int]($i / 4)) ([int]($j / 7)) 71 - 0.5) * 1.15
        $swirl += [Math]::Sin($i * 0.19 + $j * 0.12) * 0.35
        $fleck = SmoothHash $i ([int]($j / 2)) 79
        $val = 2.05 + $swirl * 0.55 + ($fleck - 0.5) * 0.45
        # Soft side curvature shading (brighter center ridge, richer dark flanks)
        $val += (0.5 - [Math]::Abs($u - 0.5) * 1.2) * 0.55
        # 4 molded horizontal reinforcement ribs (soft sculpted Bakelite!)
        $ribPhase = ($j % 16)
        if ($ribPhase -ge 1 -and $ribPhase -le 2) { $val += 0.58 }
        elseif ($ribPhase -eq 3 -or $ribPhase -eq 4) { $val += 0.20 }
        elseif ($ribPhase -ge 12 -and $ribPhase -le 14) { $val -= 0.65 }
        # Top steel feed-lip metallic tint (very subtle top strip)
        if ($j -le 2) {
            Set-Px $akm ($ox + $i) ($oy + $j) (Sample-Ramp $cb (2.8 - $j * 0.4))
            continue
        }
        Set-Px $akm ($ox + $i) ($oy + $j) (Sample-Ramp $bkCols $val)
    }
}

# (2,0) Receiver RIGHT side (receiver.east — aspect ratio ~3.8:1 -> 1px wide ~ 3.8px tall in 3D!)
# u=0 is REAR (+Z), u=63 is FRONT (-Z), v=0 is TOP, v=63 is BOTTOM
Paint-BrushedMetal $akm 2 0 $akBlued -seed 81 -topLift 0.65 -bottomDrop 0.50 -grainAmp 0.34
$ox = 128; $oy = 0
# Top dust-cover flange bevel & bottom rail seam
for ($i = 0; $i -lt $TS; $i++) {
    Set-Px $akm ($ox + $i) 0 $cb[4]
    Set-Px $akm ($ox + $i) 1 $cb[4]
    Set-Px $akm ($ox + $i) 2 $cb[3]
    Set-Px $akm ($ox + $i) 61 $cb[0]
    Set-Px $akm ($ox + $i) 62 $cb[0]
    Set-Px $akm ($ox + $i) 63 $cb[1]
}
# Recessed ejection port (x=13..42, y=12..34) with GLEAMING BRUSHED SILVER BOLT CARRIER inside!
$cbt = @($akBolt | ForEach-Object { HexColor $_ })
Draw-RecessedRect $akm ($ox + 13) 12 ($ox + 42) 34 (HexColor "#10141b") (HexColor "#1b212b") $cb[0] $cb[3] -rim 2
for ($j = 14; $j -le 32; $j++) {
    for ($i = 15; $i -le 40; $i++) {
        # Bolt carrier body + diagonal lightening cut
        $bv = 2.6 + (0.5 - ($j - 14) / 18.0) * 1.4
        $bv += (SmoothHash ([int]($i / 4)) $j 88 - 0.5) * 0.45
        if ($j -eq 14 -or $j -eq 15) { $bv = 4.0 }
        elseif ($j -ge 28) { $bv -= 1.0 }
        # Dark recessed extractor groove
        if ($j -ge 22 -and $j -le 24 -and $i -ge 18 -and $i -le 35) { $bv -= 1.3 }
        Set-Px $akm ($ox + $i) $j (Sample-Ramp $cbt $bv)
    }
}
# AKM stamped magwell dimple (aspect-compensated ellipse!)
for ($j = 39; $j -le 51; $j++) {
    for ($i = 37; $i -le 48; $i++) {
        $dx = ($i - 42.5) / 5.5; $dy = ($j - 45.0) / 6.0
        $d2 = $dx*$dx + $dy*$dy
        if ($d2 -le 1.0) {
            $c = if ($dy -lt -0.25) { $cb[0] } elseif ($dy -gt 0.4) { $cb[3] } else { $cb[1] }
            Set-Px $akm ($ox + $i) $j $c
        }
    }
}
# Aspect-compensated round stamped trunnion & trigger rivets (1x4 = ~round in 3D!)
foreach ($rv in @(@(5,16), @(5,46), @(9,26), @(22,50), @(31,50), @(53,16), @(53,46), @(58,28), @(58,44))) {
    Draw-Rivet $akm ($ox + $rv[0]) $rv[1] 1 4 $cb[2] $cb[4] $cb[0]
}
# Subtle selector notch marks
Set-Px $akm ($ox + 10) 40 $cb[0]; Set-Px $akm ($ox + 10) 41 $cb[0]
Set-Px $akm ($ox + 10) 49 $cb[0]; Set-Px $akm ($ox + 10) 50 $cb[0]

# (2,1) Lower handguard wood: warm golden-amber Russian laminated walnut with sculpted palm swell ribs
Paint-WoodGrain $akm 2 1 $akStockW -seed 91 -angleDeg 0.0 -freq 0.36 -laminae $true -softBevel $true -varnish 0.28
$ox = 128; $oy = 64
$hwCols = @($akStockW | ForEach-Object { HexColor $_ })
# Soft horizontal sculpted palm-swell contour grooves (authentic AKM lower handguard!)
foreach ($gy in @(20, 42)) {
    for ($i = 4; $i -lt 60; $i++) {
        Set-Px $akm ($ox + $i) ($oy + $gy)     $hwCols[0]
        Set-Px $akm ($ox + $i) ($oy + $gy + 1) $hwCols[1]
        Set-Px $akm ($ox + $i) ($oy + $gy + 2) $hwCols[3]
        Set-Px $akm ($ox + $i) ($oy + $gy + 3) $hwCols[4]
    }
}

# (2,2) Drum outer rim band (blued steel + 3 crisp pressed stiffening ribs)
Paint-BrushedMetal $akm 2 2 $akDarkSt -seed 101 -vertical $true -topLift 0.35 -bottomDrop 0.35 -grainAmp 0.32
$ox = 128; $oy = 128
foreach ($rx in @(14, 31, 48)) {
    for ($j = 0; $j -lt $TS; $j++) {
        Set-Px $akm ($ox + $rx - 2) ($oy + $j) $cb[0]
        Set-Px $akm ($ox + $rx - 1) ($oy + $j) $cb[0]
        Set-Px $akm ($ox + $rx)     ($oy + $j) $cb[3]
        Set-Px $akm ($ox + $rx + 1) ($oy + $j) $cb[4]
        Set-Px $akm ($ox + $rx + 2) ($oy + $j) $cb[2]
    }
}

# (3,0) Dust cover: blued stamped steel with 3 subtle pressed transverse ribs (NO harsh black stripes!)
Paint-BrushedMetal $akm 3 0 $akBlued -seed 111 -topLift 0.65 -bottomDrop 0.40 -grainAmp 0.32
$ox = 192; $oy = 0
foreach ($rx in @(13, 30, 47)) {
    for ($j = 2; $j -lt $TS - 2; $j++) {
        $sheen = if ($j -lt 16) { 0.3 } else { 0.0 }
        Set-Px $akm ($ox + $rx - 2) ($oy + $j) $cb[1]
        Set-Px $akm ($ox + $rx - 1) ($oy + $j) $cb[0]
        Set-Px $akm ($ox + $rx)     ($oy + $j) $cb[0]
        Set-Px $akm ($ox + $rx + 1) ($oy + $j) (Sample-Ramp $cb (3.3 + $sheen))
        Set-Px $akm ($ox + $rx + 2) ($oy + $j) (Sample-Ramp $cb (3.8 + $sheen))
        Set-Px $akm ($ox + $rx + 3) ($oy + $j) $cb[3]
    }
}

# (3,1) Bright machined brushed steel (charging handle, retainer, rear sight leaf, trigger)
Paint-BrushedMetal $akm 3 1 $akSilver -seed 121 -topLift 0.55 -bottomDrop 0.45 -softBevel $true -grainAmp 0.36

# (3,2) Drum front/back face (PURE radial symmetry -> ZERO seams across 0/22.5/45 deg overlapping slabs!)
$ox = 192; $oy = 128
for ($j = 0; $j -lt $TS; $j++) {
    for ($i = 0; $i -lt $TS; $i++) {
        $dx = $i - 31.5; $dy = $j - 31.5
        $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
        # Strictly radial turned-steel grooves (no angle term -> seamless across rotated slabs!)
        $concentric = [Math]::Sin($d * 0.42) * 0.30
        $val = 2.05 + $concentric - ($d / 44.0) * 0.55
        if ($d -ge 27.5) { $val -= 0.55 }
        elseif ($d -ge 23.0 -and $d -lt 25.5) { $val += 0.65 }
        elseif ($d -ge 13.0 -and $d -lt 15.0) { $val += 0.50 }
        elseif ($d -ge 10.5 -and $d -lt 12.0) { $val -= 0.50 }
        Set-Px $akm ($ox + $i) ($oy + $j) (Sample-Ramp $cb $val)
    }
}

$akm.Save("$OutDir\akm.png", [System.Drawing.Imaging.ImageFormat]::Png)
$akm.Dispose()
Write-Host "Saved $OutDir\akm.png" -ForegroundColor Green

# ==============================================================================
# 2. M4 ATLAS (256x256)
# ==============================================================================
Write-Host "Building m4.png (256x256)..."
$m4 = New-Atlas 256 256

# Palettes — crisp anodized cool-gunmetal military aluminum!
$m4Alum   = @("#202630", "#2f3845", "#434f61", "#5b6a80", "#798ca6")   # Lifted anodized receiver aluminum
$m4Rail   = @("#181d25", "#272f3b", "#3d4859", "#5c6c85", "#8698b3")   # High-contrast Picatinny rails
$m4Barrel = @("#1b2028", "#272e3a", "#37404f", "#4d586b", "#69778f")   # Parkerized barrel & buffer tube
$m4Poly   = @("#1a1e24", "#262b33", "#353c47", "#495261", "#616c7d")   # Contrasting dark-slate matte polymer
$m4Stanag = @("#2d343d", "#404954", "#576270", "#738091", "#93a1b3")   # Metallic gray USGI STANAG mag
$m4Steel  = @("#4a5361", "#657082", "#828fa3", "#a2aec2", "#c3cedf")   # Satin machined steel hardware
$m4Bolt   = @("#677180", "#8792a3", "#a9b4c4", "#cad4e0", "#e8eef7")   # Bright brushed bolt carrier inside port

$ma = @($m4Alum   | ForEach-Object { HexColor $_ })
$mr = @($m4Rail   | ForEach-Object { HexColor $_ })
$mb = @($m4Barrel | ForEach-Object { HexColor $_ })
$mp = @($m4Poly   | ForEach-Object { HexColor $_ })
$ms = @($m4Stanag | ForEach-Object { HexColor $_ })
$mt = @($m4Steel  | ForEach-Object { HexColor $_ })

# (0,0) Receiver/hardware anodized cool-gunmetal aluminum
Paint-BrushedMetal $m4 0 0 $m4Alum -seed 201 -topLift 0.55 -bottomDrop 0.45 -grainAmp 0.36
for ($i = 0; $i -lt $TS; $i++) {
    Set-Px $m4 $i 0 $ma[4]; Set-Px $m4 $i 1 $ma[3]
    Set-Px $m4 $i 62 $ma[0]; Set-Px $m4 $i 63 $ma[0]
}

# (0,1) Barrel & buffer tube (cylindrical satin parkerized steel with bright top ridge)
Paint-BrushedMetal $m4 0 1 $m4Barrel -seed 211 -cylindrical $true -grainAmp 0.30
$ox = 0; $oy = 64
for ($j = 0; $j -lt 10; $j++) {
    for ($i = 0; $i -lt $TS; $i++) {
        $bv = if ($j -le 4) { 3.5 } else { 2.7 }
        Set-Px $m4 ($ox + $i) ($oy + $j) (Sample-Ramp $mb ($bv + (SmoothHash ([int]($i/8)) $j 213 - 0.5)*0.25))
    }
}

# (0,2) Upper receiver RIGHT side (upper_receiver.east — aspect ~3.5:1)
Paint-BrushedMetal $m4 0 2 $m4Alum -seed 221 -topLift 0.65 -bottomDrop 0.48 -grainAmp 0.32
$ox = 0; $oy = 128
# Top Picatinny interface seam & lower receiver split line
for ($i = 0; $i -lt $TS; $i++) {
    Set-Px $m4 ($ox + $i) ($oy + 0) $ma[4]; Set-Px $m4 ($ox + $i) ($oy + 1) $ma[4]
    Set-Px $m4 ($ox + $i) ($oy + 61) $ma[0]; Set-Px $m4 ($ox + $i) ($oy + 62) $ma[0]
    Set-Px $m4 ($ox + $i) ($oy + 63) $ma[2]
}
# Ejection port recess (x=14..42, y=18..38) + gleaming brushed steel bolt carrier + flipped-down dust cover!
Draw-RecessedRect $m4 ($ox + 14) ($oy + 18) ($ox + 42) ($oy + 38) (HexColor "#0e1217") (HexColor "#1a2029") $ma[0] $ma[4] -rim 2
# Brushed steel bolt carrier inside ejection port
$mbt = @($m4Bolt | ForEach-Object { HexColor $_ })
for ($j = 20; $j -le 35; $j++) {
    for ($i = 16; $i -le 40; $i++) {
        $bv = 2.6 + (0.5 - ($j - 20) / 15.0) * 1.3 + (SmoothHash ([int]($i/3)) $j 225 - 0.5) * 0.35
        if ($j -eq 27 -or $j -eq 28) { $bv -= 1.2 } # carrier groove
        Set-Px $m4 ($ox + $i) ($oy + $j) (Sample-Ramp $mbt $bv)
    }
}
# Flipped-down dust cover plate just below ejection port
for ($j = 40; $j -le 49; $j++) {
    for ($i = 15; $i -le 41; $i++) {
        $v = if ($j -eq 40) { 4.0 } elseif ($j -eq 49) { 0.8 } else { 2.2 + (SmoothHash ([int]($i/4)) $j 227 - 0.5)*0.3 }
        Set-Px $m4 ($ox + $i) ($oy + $j) (Sample-Ramp $ma $v)
    }
}
# Subtle round receiver pin + forward assist housing seam
Draw-Rivet $m4 ($ox + 7) ($oy + 30) 1 3 $ma[2] $ma[4] $ma[0]
Draw-Rivet $m4 ($ox + 56) ($oy + 45) 1 3 $ma[2] $ma[4] $ma[0]

# (0,3) Buttpad (matte tactical rubber with horizontal anti-slip ribs)
Paint-BrushedMetal $m4 0 3 $m4Poly -seed 231 -topLift 0.35 -bottomDrop 0.35 -grainAmp 0.30
$ox = 0; $oy = 192
for ($j = 0; $j -lt $TS; $j++) {
    $r = $j % 8
    if ($r -eq 0 -or $r -eq 1) {
        for ($i = 2; $i -lt $TS - 2; $i++) { Set-Px $m4 ($ox + $i) ($oy + $j) $mp[0] }
    } elseif ($r -eq 2) {
        for ($i = 2; $i -lt $TS - 2; $i++) { Set-Px $m4 ($ox + $i) ($oy + $j) $mp[3] }
    }
}

# (1,0) Handguard body (anodized gunmetal M-LOK / tactical shroud with crisp recessed beveled vent slots!)
Paint-BrushedMetal $m4 1 0 $m4Alum -seed 241 -topLift 0.60 -bottomDrop 0.45 -grainAmp 0.32
$ox = 64; $oy = 0
$rows = @(14, 40)
foreach ($ry in $rows) {
    $offset = if ($ry -eq 40) { 8 } else { 0 }
    for ($k = 0; $k -lt 4; $k++) {
        $sx0 = $ox + 4 + $k * 15 + $offset
        $sx1 = $sx0 + 6
        if ($sx1 -gt $ox + 61) { continue }
        Draw-RecessedRect $m4 $sx0 ($oy + $ry) $sx1 ($oy + $ry + 9) (HexColor "#0d1117") (HexColor "#171d26") $ma[0] $ma[4] -rim 1
    }
}

# (1,1) STANAG metallic aluminum magazine with crisp pressed horizontal reinforcement ribs!
Paint-BrushedMetal $m4 1 1 $m4Stanag -seed 251 -topLift 0.55 -bottomDrop 0.40 -grainAmp 0.34
$ox = 64; $oy = 64
for ($j = 0; $j -lt $TS; $j++) {
    $r = $j % 16
    for ($i = 0; $i -lt $TS; $i++) {
        $u = $i / [double]($TS - 1)
        $curve = (0.5 - [Math]::Abs($u - 0.5) * 1.1) * 0.55
        $v = 2.15 + $curve + (SmoothHash ([int]($i/5)) ([int]($j/3)) 253 - 0.5) * 0.40
        if ($r -eq 0 -or $r -eq 1) { $v += 0.68 }
        elseif ($r -eq 2 -or $r -eq 3) { $v += 0.22 }
        elseif ($r -ge 12 -and $r -le 14) { $v -= 0.72 }
        Set-Px $m4 ($ox + $i) ($oy + $j) (Sample-Ramp $ms $v)
    }
}

# (1,2) Lower receiver / magwell sides (east/west — aspect ratio ~4.75:1!)
Paint-BrushedMetal $m4 1 2 $m4Alum -seed 261 -topLift 0.55 -bottomDrop 0.45 -grainAmp 0.32
$ox = 64; $oy = 128
# Top upper-receiver mating line & bottom bevel
for ($i = 0; $i -lt $TS; $i++) {
    Set-Px $m4 ($ox + $i) ($oy + 0) $ma[0]; Set-Px $m4 ($ox + $i) ($oy + 1) $ma[0]
    Set-Px $m4 ($ox + $i) ($oy + 2) $ma[3]
    Set-Px $m4 ($ox + $i) ($oy + 61) $ma[0]; Set-Px $m4 ($ox + $i) ($oy + 62) $ma[0]
}
# Aspect-compensated round takedown pins, trigger & hammer pins (1px wide x 5-6px tall = CRISP round dots!)
Draw-Rivet $m4 ($ox + 10) ($oy + 16) 1 5 $mt[1] $mt[4] $ma[0]  # rear takedown pin
Draw-Rivet $m4 ($ox + 51) ($oy + 16) 1 5 $mt[1] $mt[4] $ma[0]  # front pivot pin
Draw-Rivet $m4 ($ox + 22) ($oy + 38) 1 4 $mt[1] $mt[3] $ma[0]  # trigger pin
Draw-Rivet $m4 ($ox + 32) ($oy + 28) 1 4 $mt[1] $mt[3] $ma[0]  # hammer pin
# Subtle recessed mag-release bar & stamped selector tick
for ($j = 26; $j -le 36; $j++) {
    Set-Px $m4 ($ox + 44) ($oy + $j) $ma[0]
    Set-Px $m4 ($ox + 45) ($oy + $j) $ma[3]
}

# (2,0) Picatinny rail TOP/BOTTOM (8 high-contrast horizontal chamfered teeth!)
$ox = 128; $oy = 0
for ($j = 0; $j -lt $TS; $j++) {
    $slot = $j % 8
    for ($i = 0; $i -lt $TS; $i++) {
        $edge = if ($i -le 3 -or $i -ge 60) { 0.35 } else { 0.0 }
        if ($slot -le 2) {
            # Deep recessed anodized slot
            $v = 0.55 + (SmoothHash ([int]($i/4)) $j 271 - 0.5)*0.22
        } elseif ($slot -eq 3) {
            # Crisp sunlit chamfered leading edge!
            $v = 3.85 + $edge
        } elseif ($slot -eq 4 -or $slot -eq 5) {
            # Raised rail crest
            $v = 2.95 + $edge + (SmoothHash ([int]($i/6)) $j 273 - 0.5)*0.28
        } elseif ($slot -eq 6) {
            $v = 2.40 + $edge
        } else {
            $v = 1.25
        }
        Set-Px $m4 ($ox + $i) ($oy + $j) (Sample-Ramp $mr $v)
    }
}

# (2,1) Pistol grip (contrasting matte dark-slate diamond-stippled polymer!)
Paint-StippledPolymer $m4 2 1 $m4Poly -cell 8 -seed 281

# (2,2) Bright brushed steel accents (charging handle, forward assist, delta ring, castle nut, trigger, sight posts)
Paint-BrushedMetal $m4 2 2 $m4Steel -seed 291 -topLift 0.60 -bottomDrop 0.45 -softBevel $true -grainAmp 0.36

# (3,0) Picatinny rail SIDE (top half y=0..31: vertical teeth matching (2,0); bottom half y=32..63: dark dovetail base!)
$ox = 192; $oy = 0
for ($j = 0; $j -lt $TS; $j++) {
    for ($i = 0; $i -lt $TS; $i++) {
        if ($j -lt 32) {
            $slot = $i % 8
            $v = if ($slot -le 2) { 0.55 } elseif ($slot -eq 3) { 3.90 } elseif ($slot -le 5) { 2.95 } elseif ($slot -eq 6) { 2.35 } else { 1.20 }
            if ($j -le 2) { $v += 0.45 }
            $v += (SmoothHash $i ([int]($j/4)) 301 - 0.5)*0.22
            Set-Px $m4 ($ox + $i) ($oy + $j) (Sample-Ramp $mr $v)
        } else {
            $v = 1.75 + (0.5 - ($j - 32) / 31.0) * 0.65 + (SmoothHash ([int]($i/6)) $j 303 - 0.5)*0.24
            if ($j -eq 32 -or $j -eq 33) { $v = 0.70 } # crisp shadow crease below teeth!
            elseif ($j -eq 34) { $v = 3.20 }
            Set-Px $m4 ($ox + $i) ($oy + $j) (Sample-Ramp $ma $v)
        }
    }
}

# (3,1) SOPMOD stock (contrasting matte dark-slate fiberglass polymer with soft cheek-weld highlight!)
Paint-BrushedMetal $m4 3 1 $m4Poly -seed 311 -topLift 0.72 -bottomDrop 0.50 -grainAmp 0.28
$ox = 192; $oy = 64
for ($i = 0; $i -lt $TS; $i++) {
    Set-Px $m4 ($ox + $i) ($oy + 0) $mp[4]; Set-Px $m4 ($ox + $i) ($oy + 1) $mp[4]
    Set-Px $m4 ($ox + $i) ($oy + 2) $mp[3]
    Set-Px $m4 ($ox + $i) ($oy + 3) $mp[3]
    Set-Px $m4 ($ox + $i) ($oy + 62) $mp[0]; Set-Px $m4 ($ox + $i) ($oy + 63) $mp[0]
}
# Subtle molded cheek-weld panel seam
for ($i = 6; $i -lt 58; $i++) {
    Set-Px $m4 ($ox + $i) ($oy + 24) $mp[0]
    Set-Px $m4 ($ox + $i) ($oy + 25) $mp[3]
}

# (3,2) Flash hider front (chamfered blackened-steel birdcage face + crisp bore)
Paint-MuzzleFace $m4 3 2 $m4Barrel -boreHalf 13 -seed 321

$m4.Save("$OutDir\m4.png", [System.Drawing.Imaging.ImageFormat]::Png)
$m4.Dispose()
Write-Host "Saved $OutDir\m4.png" -ForegroundColor Green

# ==============================================================================
# 3. GALIL ATLAS (256x256)
# ==============================================================================
Write-Host "Building galil.png (256x256)..."
$galil = New-Atlas 256 256

# Palettes — iconic Israeli Galil ARM: milled gunmetal + rich dark oiled walnut + matte tubular stock!
$glMilled  = @("#232933", "#343d4b", "#485466", "#607087", "#7f92ad")  # Clean brushed milled gunmetal receiver
$glHardSt  = @("#1b2028", "#28303c", "#394354", "#4f5c73", "#697994")  # Blued barrel/gas/ferrule steel
$glTubeSt  = @("#282f3a", "#3a4452", "#515e70", "#6c7c91", "#8c9eb5")  # Matte tubular folding steel stock
$glWalnut  = @("#362012", "#4e2f1b", "#6b4226", "#8a5734", "#ab7146")  # Rich warm dark oiled walnut forend!
$glMagSt   = @("#1c222b", "#29323f", "#3a4759", "#4f6078", "#6b809e")  # Dark blued curved steel magazine
$glGrip    = @("#1a1e24", "#262c34", "#353d48", "#485261", "#606c7f")  # Matte dark-slate rubber/polymer grip
$glSilver  = @("#38404d", "#4f596b", "#69768c", "#8695ad", "#a6b6cc")  # Satin gunmetal bipod / charging handle / trigger

$gm = @($glMilled | ForEach-Object { HexColor $_ })
$gh = @($glHardSt | ForEach-Object { HexColor $_ })
$gt = @($glTubeSt | ForEach-Object { HexColor $_ })
$gs = @($glMagSt  | ForEach-Object { HexColor $_ })

# (0,0) Hardware steel (barrel, gas tube, gas block, sights, top cover, carry handle, ferrules, selector)
Paint-BrushedMetal $galil 0 0 $glHardSt -seed 401 -topLift 0.55 -bottomDrop 0.45 -grainAmp 0.36
for ($j = 0; $j -lt 5; $j++) {
    for ($i = 0; $i -lt $TS; $i++) {
        Set-Px $galil $i $j (Sample-Ramp $gh (3.5 - $j * 0.16 + (SmoothHash ([int]($i/6)) $j 403 - 0.5)*0.22))
    }
}

# (0,1) Flash hider front (chamfered muzzle crown + crisp dark bore)
Paint-MuzzleFace $galil 0 1 $glHardSt -boreHalf 13 -seed 411

# (0,2) Folding tubular steel stock struts (crisp cylindrical steel highlight!)
Paint-BrushedMetal $galil 0 2 $glTubeSt -seed 421 -cylindrical $true -grainAmp 0.28
$ox = 0; $oy = 128
for ($i = 0; $i -lt $TS; $i++) {
    Set-Px $galil ($ox + $i) ($oy + 0) $gt[4]
    Set-Px $galil ($ox + $i) ($oy + 1) $gt[4]
    Set-Px $galil ($ox + $i) ($oy + 62) $gt[0]
    Set-Px $galil ($ox + $i) ($oy + 63) $gt[0]
}

# (1,0) Milled gunmetal receiver (CNC mill lines, top bevel, subtle lightening cut & round rivets!)
Paint-BrushedMetal $galil 1 0 $glMilled -seed 431 -topLift 0.65 -bottomDrop 0.48 -grainAmp 0.34
$ox = 64; $oy = 0
for ($i = 0; $i -lt $TS; $i++) {
    Set-Px $galil ($ox + $i) 0 $gm[4]; Set-Px $galil ($ox + $i) 1 $gm[4]
    Set-Px $galil ($ox + $i) 2 $gm[3]; Set-Px $galil ($ox + $i) 3 $gm[3]
    Set-Px $galil ($ox + $i) 61 $gm[0]; Set-Px $galil ($ox + $i) 62 $gm[0]; Set-Px $galil ($ox + $i) 63 $gm[0]
}
# Iconic milled Galil lightening cut recess (subtle sculpted rectangle along upper-center receiver)
Draw-RecessedRect $galil ($ox + 16) 14 ($ox + 48) 28 $gm[0] $gm[1] $gm[0] $gm[4] -rim 1
# Aspect-compensated round rivets / selector pivot (3.8:1 -> 1x4!)
foreach ($rv in @(@(6,18), @(6,44), @(57,18), @(57,44), @(26,44), @(42,46))) {
    Draw-Rivet $galil ($ox + $rv[0]) $rv[1] 1 4 $gm[2] $gm[4] $gm[0]
}

# (1,1) Flash hider sides (birdcage / slotted brake steel with 4 crisp longitudinal vent slots!)
Paint-BrushedMetal $galil 1 1 $glHardSt -seed 441 -vertical $true -topLift 0.45 -bottomDrop 0.40 -grainAmp 0.28
$ox = 64; $oy = 64
foreach ($vx in @(8, 22, 36, 50)) {
    Draw-RecessedRect $galil ($ox + $vx) ($oy + 8) ($ox + $vx + 4) ($oy + 55) (HexColor "#0a0d12") (HexColor "#141922") $gh[0] $gh[4] -rim 1
}

# (2,0) FOREND WOOD: rich dark oiled walnut with 4 crisp recessed vertical cooling vents!
Paint-WoodGrain $galil 2 0 $glWalnut -seed 451 -angleDeg 0.0 -freq 0.40 -laminae $false -softBevel $true -varnish 0.28
$ox = 128; $oy = 0
$gwCols = @($glWalnut | ForEach-Object { HexColor $_ })
foreach ($vx in @(7, 21, 35, 49)) {
    Draw-RecessedRect $galil ($ox + $vx) ($oy + 12) ($ox + $vx + 5) ($oy + 52) (HexColor "#120b06") (HexColor "#21140b") $gwCols[0] $gwCols[3] -rim 2
}

# (2,1) Bright brushed steel (bipod_folded, charging_handle, trigger)
Paint-BrushedMetal $galil 2 1 $glSilver -seed 461 -topLift 0.60 -bottomDrop 0.45 -softBevel $true -grainAmp 0.34

# (3,0) Pistol grip & buttplate (crisp matte dark-slate diamond-checkered rubber/polymer!)
Paint-StippledPolymer $galil 3 0 $glGrip -cell 8 -seed 471

# (3,1) Dark blued-steel curved magazine (sleek cool blue-slate + sculpted pressed horizontal ribs!)
Paint-BrushedMetal $galil 3 1 $glMagSt -seed 481 -topLift 0.50 -bottomDrop 0.40 -grainAmp 0.32
$ox = 192; $oy = 64
for ($j = 0; $j -lt $TS; $j++) {
    $r = $j % 16
    for ($i = 0; $i -lt $TS; $i++) {
        $u = $i / [double]($TS - 1)
        $curve = (0.5 - [Math]::Abs($u - 0.5) * 1.1) * 0.58
        $v = 2.05 + $curve + (SmoothHash ([int]($i/5)) ([int]($j/3)) 483 - 0.5) * 0.36
        if ($r -eq 0 -or $r -eq 1) { $v += 0.65 }
        elseif ($r -eq 2 -or $r -eq 3) { $v += 0.22 }
        elseif ($r -ge 12 -and $r -le 14) { $v -= 0.70 }
        Set-Px $galil ($ox + $i) ($oy + $j) (Sample-Ramp $gs $v)
    }
}

$galil.Save("$OutDir\galil.png", [System.Drawing.Imaging.ImageFormat]::Png)
$galil.Dispose()
Write-Host "Saved $OutDir\galil.png" -ForegroundColor Green
