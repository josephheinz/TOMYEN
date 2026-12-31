# ==============================================================================
# TOMYEN Final Item Atlases Builder (256x256 Mojang Jappa Painterly Upgrades)
# Upgrades:
#   1. textures/block/bathtub.png (256x256) - 100% UV-compatible with BOTH
#      models/item/bathtub.json AND models/item/bathtub_boat.json
#   2. textures/block/giant_fish_mount.png (256x256) - 100% UV-compatible with
#      models/item/giant_fish_mount.json
#
# Does NOT touch bathtub_head.json, bathtub_foot.json, bathtub_atlas.png,
# giant_fish_mount_*.json, giant_fish_mount_atlas.png, or m4.png!
# ==============================================================================
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$BeforeTex = "C:\Users\unima\github\TOMYEN\docs\art-overhaul\before\textures\block"
$OutTex    = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModelsDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\item"

function HexRamp([string[]]$hexes) {
    return @($hexes | ForEach-Object { HexColor $_ })
}

function Lerp-Color($c1, $c2, [double]$t) {
    $t = ClampVal $t 0.0 1.0
    $r = [int][Math]::Round($c1.R + ($c2.R - $c1.R) * $t)
    $g = [int][Math]::Round($c1.G + ($c2.G - $c1.G) * $t)
    $b = [int][Math]::Round($c1.B + ($c2.B - $c1.B) * $t)
    return [System.Drawing.Color]::FromArgb(255, $r, $g, $b)
}

function Sample-Ramp($cols, [double]$t) {
    $t = ClampVal $t 0.0 1.0
    $n = $cols.Count - 1
    $pos = $t * $n
    $i0 = [int][Math]::Floor($pos)
    $i1 = [Math]::Min($n, $i0 + 1)
    # Snap subtly to 9 stepped tones (authentic Mojang crispness without mushy gradients)
    $f = [Math]::Round(($pos - $i0) * 2.0) / 2.0
    return Lerp-Color $cols[$i0] $cols[$i1] $f
}

function Get-Lum($c) {
    return (0.299 * $c.R + 0.587 * $c.G + 0.114 * $c.B) / 255.0
}

# Precomputed 5-tone hue-shifted Mojang Jappa ramps matching upgraded atlases
$script:P_PORCELAIN  = HexRamp @("#95a5b8", "#bac8d6", "#dae3ec", "#edf2f7", "#fbfdfe")
$script:P_BRASS      = HexRamp @("#5c3f14", "#875f20", "#b58830", "#dbb24b", "#f5d87a")
$script:P_BRONZE     = HexRamp @("#2b1c0b", "#402a11", "#593b18", "#785124", "#996b34")
$script:P_RED_VALVE  = HexRamp @("#6b191c", "#9e2629", "#d13f3c", "#eb6c63", "#f7a499")
$script:P_BLUE_VALVE = HexRamp @("#163366", "#214f9c", "#3578d4", "#63a4f2", "#9eccfa")
$script:P_DUCK_BODY  = HexRamp @("#b07912", "#d6a01e", "#f0c83c", "#fae06e", "#fff4ad")
$script:P_DUCK_BEAK  = HexRamp @("#99420a", "#c95f14", "#eb8023", "#fca544", "#ffc875")
$script:P_OAK        = HexRamp @("#4a3119", "#6b4927", "#8f653b", "#b58652", "#d4a872")
$script:P_SOAP       = HexRamp @("#9c566d", "#c77993", "#e6a6bb", "#f7cedc", "#ffebf2")
$script:P_MOTOR_DARK = HexRamp @("#191c22", "#292f38", "#3c4552", "#535f70", "#6e7c91")
$script:P_MOTOR_RED  = HexRamp @("#781818", "#ad2522", "#dc4234", "#f26b55", "#ff9c87")
$script:P_STEEL      = HexRamp @("#474f5c", "#636e7e", "#8592a3", "#acb8c9", "#d6e0ed")
$script:P_RUBBER     = HexRamp @("#16181c", "#23272e", "#343a44", "#49515e", "#616a78")
$script:P_FUEL_GOLD  = HexRamp @("#6e4b14", "#99691e", "#c48d2d", "#e6b44a", "#f7d47c")
$script:P_GOLD_BADGE = HexRamp @("#a65b12", "#d9821f", "#f5a631", "#ffd166", "#fff0b3")

function Paint-Face256 {
    param(
        $dst,
        $src,
        [int]$x0, [int]$y0, [int]$x1, [int]$y1,
        [string]$tag,
        [int]$seed = 1,
        [bool]$isHorizontalFace = $false
    )
    $sx0 = [Math]::Max(0, [Math]::Min($src.Width,  $x0))
    $sy0 = [Math]::Max(0, [Math]::Min($src.Height, $y0))
    $sx1 = [Math]::Max(0, [Math]::Min($src.Width,  $x1))
    $sy1 = [Math]::Max(0, [Math]::Min($src.Height, $y1))
    if ($sx1 -le $sx0 -or $sy1 -le $sy0) { return }

    $rw = ($sx1 - $sx0) * 2
    $rh = ($sy1 - $sy0) * 2

    for ($j = 0; $j -lt $rh; $j++) {
        $sy = $sy0 + [int][Math]::Floor($j / 2.0)
        $fy = $j / [double][Math]::Max(1, $rh - 1)
        for ($i = 0; $i -lt $rw; $i++) {
            $sx = $sx0 + [int][Math]::Floor($i / 2.0)
            $sc = $src.GetPixel($sx, $sy)
            if ($sc.A -lt 20) { continue }

            $lum = Get-Lum $sc
            $isRed    = ($sc.R - $sc.G -gt 45) -and ($sc.R - $sc.B -gt 45)
            $isBlue   = ($sc.B - $sc.R -gt 40) -and ($sc.B - $sc.G -gt 15)
            $isGold   = ($sc.R -gt 140) -and ($sc.G -gt 105) -and ($sc.B -lt $sc.G - 22)
            $isOrange = ($sc.R - $sc.G -gt 35) -and ($sc.G - $sc.B -gt 35) -and ($sc.R -gt 180)
            $isBrown  = ($sc.R -gt $sc.B + 18) -and ($sc.R -gt $sc.G + 8) -and ($lum -lt 0.55)

            # Soft painterly sub-pixel modulation (zero flat noise!)
            $shimmer = [Math]::Sin((($i + $j) * 0.28) + $seed * 0.5) * 0.045
            $clump   = ((SmoothHash ([int]($i / 2)) ([int]($j / 2)) $seed) - 0.5) * 0.08
            $bevel   = 0.0
            if ($rw -ge 4 -and $rh -ge 4) {
                if ($j -eq 0 -or $i -eq 0) { $bevel += 0.09 }
                if ($j -eq ($rh - 1) -or $i -eq ($rw - 1)) { $bevel -= 0.11 }
            }

            $outCol = $sc
            switch ($tag) {
                "porcelain" {
                    if ($lum -lt 0.25) {
                        $outCol = HexColor "#1b2029"
                    } else {
                        $t = ClampVal ($lum * 1.15 - 0.22 + $shimmer * 0.8 + $clump * 0.7 + $bevel * 0.75) 0.05 1.0
                        if ($isHorizontalFace) {
                            $t = ClampVal ($t + 0.08) 0.15 1.0
                        } else {
                            $t += (0.45 - $fy) * 0.10
                            if ($j -ge ($rh - 2) -and $rh -ge 6) { $t -= 0.14 }
                        }
                        $outCol = Sample-Ramp $script:P_PORCELAIN $t
                    }
                }
                "faucet_brass" {
                    $t = ClampVal ($lum * 0.9 - 0.05 + $shimmer * 1.4 + $bevel * 1.1 + (0.45 - $fy) * 0.22) 0.20 0.98
                    $outCol = Sample-Ramp $script:P_BRASS $t
                }
                "drain_brass" {
                    if ($lum -lt 0.35) {
                        $t = ClampVal ($lum * 1.3 + $bevel * 0.7) 0.05 0.72
                        $outCol = Sample-Ramp $script:P_RUBBER $t
                    } else {
                        $t = ClampVal ($lum * 0.85 + $shimmer * 1.2 + $bevel * 1.0) 0.28 0.98
                        $outCol = Sample-Ramp $script:P_BRASS $t
                    }
                }
                "valve_red" {
                    if ($isRed -or $lum -gt 0.2) {
                        $t = ClampVal ($lum * 1.2 + $bevel * 1.2) 0.22 0.98
                        $outCol = Sample-Ramp $script:P_RED_VALVE $t
                    } else {
                        $outCol = HexColor "#4d1215"
                    }
                }
                "valve_blue" {
                    if ($isBlue -or $lum -gt 0.2) {
                        $t = ClampVal ($lum * 1.15 + $bevel * 1.2) 0.22 0.98
                        $outCol = Sample-Ramp $script:P_BLUE_VALVE $t
                    } else {
                        $outCol = HexColor "#102854"
                    }
                }
                "foot_brass" {
                    if ($isBrown -and $lum -lt 0.42) {
                        $t = ClampVal ($lum * 1.4 + $bevel * 0.9 + $clump) 0.1 0.92
                        $outCol = Sample-Ramp $script:P_BRONZE $t
                    } else {
                        $t = ClampVal ($lum * 1.05 - 0.06 + $shimmer * 1.3 + $bevel * 1.1 + $clump * 0.7) 0.12 0.98
                        $outCol = Sample-Ramp $script:P_BRASS $t
                    }
                }
                "duck" {
                    if ($lum -lt 0.2) {
                        $outCol = HexColor "#161a21"
                    } elseif ($isOrange) {
                        $t = ClampVal ($lum * 1.05 + $bevel * 0.8 + $clump * 0.5) 0.2 0.98
                        $outCol = Sample-Ramp $script:P_DUCK_BEAK $t
                    } else {
                        $t = ClampVal ($lum * 1.08 - 0.08 + $shimmer * 0.9 + $bevel * 0.85 + $clump * 0.55) 0.15 0.98
                        $outCol = Sample-Ramp $script:P_DUCK_BODY $t
                    }
                }
                "wood_bench" {
                    $grain = (SmoothHash ([int]($i / 4)) $j ($seed + 19)) - 0.5
                    $t = ClampVal ($lum * 1.02 - 0.08 + $grain * 0.34 + $bevel * 0.95) 0.08 0.95
                    $outCol = Sample-Ramp $script:P_OAK $t
                }
                "soap" {
                    $t = ClampVal ($lum * 1.12 - 0.14 + $bevel * 1.1 + $shimmer * 0.6) 0.15 0.98
                    $outCol = Sample-Ramp $script:P_SOAP $t
                }
                "motor" {
                    if ($isRed) {
                        $t = ClampVal ($lum * 1.25 + $bevel * 0.85 + $shimmer * 0.7) 0.22 0.95
                        $outCol = Sample-Ramp $script:P_MOTOR_RED $t
                    } elseif ($isOrange) {
                        $t = ClampVal ($lum * 1.1 + $bevel * 0.6) 0.25 0.98
                        $outCol = Sample-Ramp $script:P_GOLD_BADGE $t
                    } elseif ($lum -gt 0.82) {
                        $outCol = HexColor "#f5f1e6"
                    } elseif ($lum -gt 0.36) {
                        $t = ClampVal ($lum * 1.18 - 0.18 + $shimmer * 1.0 + $bevel * 0.9 + $clump * 0.6) 0.14 0.95
                        $outCol = Sample-Ramp $script:P_STEEL $t
                    } else {
                        $t = ClampVal ($lum * 1.7 + $shimmer * 0.8 + $bevel * 0.9 + $clump * 0.6) 0.06 0.88
                        $outCol = Sample-Ramp $script:P_MOTOR_DARK $t
                    }
                }
                "motor_clamp" {
                    $t = ClampVal ($lum * 1.08 - 0.05 + $shimmer * 1.0 + $bevel * 1.0) 0.15 0.96
                    $outCol = Sample-Ramp $script:P_STEEL $t
                }
                "tiller" {
                    if ($lum -gt 0.55) {
                        $t = ClampVal ($lum * 1.05 + $shimmer * 0.9 + $bevel * 0.9) 0.2 0.98
                        $outCol = Sample-Ramp $script:P_STEEL $t
                    } else {
                        $t = ClampVal ($lum * 1.6 + $bevel * 0.9) 0.06 0.86
                        $outCol = Sample-Ramp $script:P_RUBBER $t
                    }
                }
                "propeller" {
                    $t = ClampVal ($lum * 1.08 - 0.08 + $shimmer * 1.2 + $bevel * 1.0) 0.18 0.98
                    $outCol = Sample-Ramp $script:P_STEEL $t
                }
                "fuel_tank" {
                    if ($isGold -or $isOrange) {
                        $t = ClampVal ($lum * 1.08 - 0.06 + $shimmer * 1.1 + $bevel * 1.0) 0.18 0.96
                        $outCol = Sample-Ramp $script:P_FUEL_GOLD $t
                    } elseif ($lum -gt 0.34) {
                        $t = ClampVal ($lum * 1.08 - 0.05 + $shimmer * 1.0 + $bevel * 0.95) 0.16 0.95
                        $outCol = Sample-Ramp $script:P_STEEL $t
                    } else {
                        $t = ClampVal ($lum * 1.7 + $bevel * 0.9) 0.06 0.84
                        $outCol = Sample-Ramp $script:P_RUBBER $t
                    }
                }
            }

            Set-Px $dst ($sx0 * 2 + $i) ($sy0 * 2 + $j) $outCol
        }
    }
}

# ==============================================================================
# 1. BUILD textures/block/bathtub.png (256x256)
# ==============================================================================
Write-Host "Building textures/block/bathtub.png (256x256)..." -ForegroundColor Cyan
$srcTub = New-Object System.Drawing.Bitmap("$BeforeTex\bathtub.png")
$dstTub = New-Atlas 256 256

# Crisp 2x2 upscale fallback for any unreferenced corner pixel
for ($y = 0; $y -lt $srcTub.Height; $y++) {
    for ($x = 0; $x -lt $srcTub.Width; $x++) {
        $c = $srcTub.GetPixel($x, $y)
        if ($c.A -lt 20) { continue }
        for ($dy = 0; $dy -lt 2; $dy++) {
            for ($dx = 0; $dx -lt 2; $dx++) {
                Set-Px $dstTub ($x * 2 + $dx) ($y * 2 + $dy) $c
            }
        }
    }
}

$mBoat = Get-Content "$ModelsDir\bathtub_boat.json" -Raw | ConvertFrom-Json
function Get-TubPartTag($el, $idx) {
    if ($el.name -ne "tub") {
        if ($el.name -match "foot") { return "foot_brass" }
        if ($el.name -match "blade") { return "propeller" }
        return $el.name
    }
    if ($idx -le 28) { return "porcelain" }
    if ($idx -ge 29 -and $idx -le 35) { return "faucet_brass" }
    if ($idx -eq 36) { return "valve_red" }
    if ($idx -ge 37 -and $idx -le 39) { return "faucet_brass" }
    if ($idx -eq 40) { return "valve_blue" }
    if ($idx -ge 41 -and $idx -le 44) { return "drain_brass" }
    if ($idx -ge 45 -and $idx -le 48) { return "motor_clamp" }
    if ($idx -ge 49 -and $idx -le 54) { return "fuel_tank" }
    if ($idx -ge 55 -and $idx -le 56) { return "wood_bench" }
    if ($idx -eq 57) { return "soap" }
    return "porcelain"
}

$faceCount = 0
for ($i = 0; $i -lt $mBoat.elements.Count; $i++) {
    $el = $mBoat.elements[$i]
    $tag = Get-TubPartTag $el $i
    foreach ($p in $el.faces.PSObject.Properties) {
        $uv = $p.Value.uv
        $x0 = [Math]::Floor([Math]::Min($uv[0], $uv[2]) * 8.0)
        $x1 = [Math]::Ceiling([Math]::Max($uv[0], $uv[2]) * 8.0)
        $y0 = [Math]::Floor([Math]::Min($uv[1], $uv[3]) * 8.0)
        $y1 = [Math]::Ceiling([Math]::Max($uv[1], $uv[3]) * 8.0)
        $isHoriz = ($p.Name -eq "up" -or $p.Name -eq "down")
        Paint-Face256 -dst $dstTub -src $srcTub -x0 $x0 -y0 $y0 -x1 $x1 -y1 $y1 -tag $tag -seed ($i * 7 + 3) -isHorizontalFace $isHoriz
        $faceCount++
    }
}

# Hand-craft crisp brass drain ring around inner tub drain: 128px=(30..31,54..55) -> 256px=(60..63,108..111)
$brassRing = HexColor "#b58830"
$brassHi   = HexColor "#f5d87a"
$drainHole = HexColor "#141820"
$drainDeep = HexColor "#0b0d12"
for ($dy = -1; $dy -le 4; $dy++) {
    for ($dx = -1; $dx -le 4; $dx++) {
        $px = 60 + $dx; $py = 108 + $dy
        if ($dx -eq -1 -or $dx -eq 4 -or $dy -eq -1 -or $dy -eq 4) {
            if (($dx -eq -1 -or $dx -eq 4) -and ($dy -eq -1 -or $dy -eq 4)) { continue }
            Set-Px $dstTub $px $py $(if ($dy -eq -1 -or $dx -eq -1) { $brassHi } else { $brassRing })
        } elseif ($dx -ge 1 -and $dx -le 2 -and $dy -ge 1 -and $dy -le 2) {
            Set-Px $dstTub $px $py $drainDeep
        } else {
            Set-Px $dstTub $px $py $drainHole
        }
    }
}

# Hand-craft tiny brass corner rivets on the oak bench plank top face
$benchTop = $mBoat.elements[55].faces.up.uv
$bx0 = [int][Math]::Round([Math]::Min($benchTop[0], $benchTop[2]) * 16.0)
$by0 = [int][Math]::Round([Math]::Min($benchTop[1], $benchTop[3]) * 16.0)
$bx1 = [int][Math]::Round([Math]::Max($benchTop[0], $benchTop[2]) * 16.0)
$by1 = [int][Math]::Round([Math]::Max($benchTop[1], $benchTop[3]) * 16.0)
# Ensure no transparent edge gaps strictly inside wood_bench UV faces (do not touch adjacent porcelain!)
foreach ($p in $mBoat.elements[55].faces.PSObject.Properties) {
    $u = $p.Value.uv
    $ux0 = [int][Math]::Floor([Math]::Min($u[0], $u[2]) * 16.0)
    $uy0 = [int][Math]::Floor([Math]::Min($u[1], $u[3]) * 16.0)
    $ux1 = [int][Math]::Ceiling([Math]::Max($u[0], $u[2]) * 16.0)
    $uy1 = [int][Math]::Ceiling([Math]::Max($u[1], $u[3]) * 16.0)
    for ($y = $uy0; $y -lt $uy1; $y++) {
        for ($x = $ux0; $x -lt $ux1; $x++) {
            $cur = $dstTub.GetPixel($x, $y)
            if ($cur.A -lt 255) {
                $g = (SmoothHash ([int]($x / 4)) $y 103) - 0.5
                Set-Px $dstTub $x $y (Sample-Ramp $script:P_OAK (ClampVal (0.48 + $g * 0.25) 0.15 0.85))
            }
        }
    }
}
if (($bx1 - $bx0) -ge 16 -and ($by1 - $by0) -ge 4) {
    $nailD = HexColor "#5c3f14"; $nailH = HexColor "#dbb24b"
    foreach ($nx in @(($bx0 + 3), ($bx1 - 4))) {
        Set-Px $dstTub $nx ($by0 + 1) $nailH
        Set-Px $dstTub $nx ($by1 - 2) $nailD
    }
}

$tubOutPath = "$OutTex\bathtub.png"
$dstTub.Save($tubOutPath, [System.Drawing.Imaging.ImageFormat]::Png)
$dstTub.Dispose()
$srcTub.Dispose()
Write-Host "  Saved $tubOutPath ($faceCount painted faces, 256x256)" -ForegroundColor Green

# ==============================================================================
# 2. BUILD textures/block/giant_fish_mount.png (256x256)
# ==============================================================================
Write-Host "Building textures/block/giant_fish_mount.png (256x256)..." -ForegroundColor Cyan
$srcPlaque = New-Object System.Drawing.Bitmap("$BeforeTex\giant_fish_mount.png")
$dstPlaque = New-Atlas 256 256

# Match giant_fish_mount_atlas.png carved dark-oak & gilded-brass palette!
$pBoardOak  = HexRamp @("#1f130c", "#301e13", "#452c1c", "#5c3922", "#784c2f")
$pBevelOak  = HexRamp @("#24150d", "#382214", "#4d301e", "#69432b", "#87593b")
$pFieldOak  = HexRamp @("#362013", "#452c1c", "#5c3922", "#6e462d", "#8a5a3a")
$pGoldPlate = HexRamp @("#5c3b13", "#996517", "#cc9126", "#f0c243", "#ffe682")

for ($y = 0; $y -lt $srcPlaque.Height; $y++) {
    for ($x = 0; $x -lt $srcPlaque.Width; $x++) {
        $c = $srcPlaque.GetPixel($x, $y)
        if ($c.A -lt 20) { continue }

        $lum = Get-Lum $c
        $isGold = ($c.R -gt 120) -and ($c.G -gt 85) -and ($c.B -lt $c.G - 20)

        for ($dy = 0; $dy -lt 2; $dy++) {
            for ($dx = 0; $dx -lt 2; $dx++) {
                $px = $x * 2 + $dx
                $py = $y * 2 + $dy

                $inPlate = ($x -ge 96 -and $x -lt 114 -and $y -lt 7) -or ($x -ge 126 -and $y -lt 5)
                if ($isGold -or $inPlate) {
                    $shimmer = [Math]::Sin((($px + $py) * 0.35)) * 0.08
                    $t = ClampVal ($lum * 1.1 - 0.1 + $shimmer) 0.15 0.98
                    if ($px -ge 192 -and $px -lt 224 -and $py -le 7) {
                        if ($py -eq 0 -or $px -eq 192) { $t = [Math]::Min(0.98, $t + 0.22) }
                        if ($py -eq 7 -or $px -eq 223) { $t = [Math]::Max(0.10, $t - 0.28) }
                    }
                    Set-Px $dstPlaque $px $py (Sample-Ramp $pGoldPlate $t)
                } else {
                    $grainH = (SmoothHash ([int]($px / 6)) $py 42) - 0.5
                    $grainFine = (SmoothHash ([int]($px / 3)) ([int]($py / 2)) 77) - 0.5
                    $val = $lum * 2.2 - 0.12 + $grainH * 0.30 + $grainFine * 0.12

                    if ($y -le 33) {
                        $t = ClampVal ($val + 0.22) 0.12 0.92
                        if ($y -le 2) { $t += 0.08 }
                        if ($y -ge 30) { $t -= 0.10 }
                        Set-Px $dstPlaque $px $py (Sample-Ramp $pFieldOak $t)
                    } elseif ($y -le 62) {
                        $t = ClampVal ($val + 0.14) 0.08 0.90
                        Set-Px $dstPlaque $px $py (Sample-Ramp $pBevelOak $t)
                    } else {
                        $t = ClampVal ($val + 0.08) 0.05 0.85
                        Set-Px $dstPlaque $px $py (Sample-Ramp $pBoardOak $t)
                    }
                }
            }
        }
    }
}

# Crisp engraved plate details & 4 corner rivets on giant_fish_mount nameplate
$mPlaque = Get-Content "$ModelsDir\giant_fish_mount.json" -Raw | ConvertFrom-Json
$plateEl = $mPlaque.elements | Where-Object { $_.name -eq "plate" } | Select-Object -First 1
if ($plateEl) {
    $pu = $plateEl.faces.north.uv
    $px0 = [int][Math]::Round([Math]::Min($pu[0], $pu[2]) * 16.0)
    $py0 = [int][Math]::Round([Math]::Min($pu[1], $pu[3]) * 16.0)
    $px1 = [int][Math]::Round([Math]::Max($pu[0], $pu[2]) * 16.0)
    $py1 = [int][Math]::Round([Math]::Max($pu[1], $pu[3]) * 16.0)
    $rivetD = HexColor "#52340f"
    $rivetH = HexColor "#ffe896"
    $engrave = HexColor "#875916"
    if (($px1 - $px0) -ge 16 -and ($py1 - $py0) -ge 6) {
        for ($x = $px0; $x -lt $px1; $x++) {
            Set-Px $dstPlaque $x $py0 $rivetH
            Set-Px $dstPlaque $x ($py1 - 1) $rivetD
        }
        foreach ($pt in @(@(($px0+2), ($py0+2)), @(($px1-3), ($py0+2)), @(($px0+2), ($py1-3)), @(($px1-3), ($py1-3)))) {
            Set-Px $dstPlaque $pt[0] $pt[1] $rivetD
        }
        $midY = [int][Math]::Floor(($py0 + $py1) / 2.0)
        for ($x = ($px0 + 8); $x -lt ($px1 - 8); $x++) {
            if (($x % 3) -ne 0) {
                Set-Px $dstPlaque $x $midY $engrave
            }
        }
    }
}

$plaqueOutPath = "$OutTex\giant_fish_mount.png"
$dstPlaque.Save($plaqueOutPath, [System.Drawing.Imaging.ImageFormat]::Png)
$dstPlaque.Dispose()
$srcPlaque.Dispose()
Write-Host "  Saved $plaqueOutPath (256x256)" -ForegroundColor Green
