# ==============================================================================
# Build Isle Ghost Shader seamless 64x64 spectral textures:
#   - assets/tomyen/textures/entity/isle/ghost_shimmer.png
#       Vertical rising spectral shimmer wisps (for RenderTypes.breezeWind / swirl)
#   - assets/tomyen/textures/entity/isle/ghost_rim.png
#       Luminous cyan-aqua Fresnel rim sheen (for 1.045x inflated energySwirl pass)
#   - assets/tomyen/textures/entity/revenant/revenant_eyes.png
#       Crisp glowing cyan-white eyes with subtle aqua halo (matching Panel 3!)
# ==============================================================================
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$RootDir = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$IsleTexDir = Join-Path $RootDir "src\main\resources\assets\tomyen\textures\entity\isle"
$RevTexDir  = Join-Path $RootDir "src\main\resources\assets\tomyen\textures\entity\revenant"
New-Item -ItemType Directory -Force -Path $IsleTexDir, $RevTexDir | Out-Null

function Clamp([double]$v, [double]$lo, [double]$hi) {
    if ($v -lt $lo) { return $lo }
    if ($v -gt $hi) { return $hi }
    return $v
}

# Seamless periodic 2D wave noise on [0..63] x [0..63]
function PeriodicSpectral([int]$x, [int]$y, [int]$size, [double]$phase) {
    $u = ($x / [double]$size) * 2.0 * [Math]::PI
    $v = ($y / [double]$size) * 2.0 * [Math]::PI
    $w1 = [Math]::Sin($u * 3.0 + [Math]::Sin($v * 2.0 + $phase) * 1.4)
    $w2 = [Math]::Cos($v * 4.0 - $u * 2.0 + $phase * 0.7) * 0.65
    $w3 = [Math]::Sin($u * 6.0 + $v * 2.0 + $phase * 1.3) * 0.45
    $w4 = [Math]::Cos($v * 8.0 + [Math]::Sin($u * 4.0) * 1.1) * 0.30
    return ($w1 + $w2 + $w3 + $w4) / 2.4
}

# 1. ghost_shimmer.png (64x64) — Vertical rising spectral cyan-aqua shimmer bands & wisps
$shimmer = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt 64; $y++) {
    for ($x = 0; $x -lt 64; $x++) {
        $n = PeriodicSpectral $x $y 64 0.4
        # Vertical wisp curtains (stronger vertical continuity)
        $u = ($x / 64.0) * 2.0 * [Math]::PI
        $v = ($y / 64.0) * 2.0 * [Math]::PI
        $curtain = [Math]::Sin($u * 4.0 + [Math]::Sin($v * 1.0) * 1.2) * 0.5 + 0.5
        $band    = [Math]::Sin($v * 3.0 + $u * 1.0) * 0.5 + 0.5
        $intensity = Clamp (($n * 0.5 + 0.5) * 0.55 + $curtain * $band * 0.65 - 0.18) 0.0 1.0
        # Smooth spectral cyan-aqua ramp (#0d3b47 -> #2ed4e6 -> #9cffff -> #e8ffff)
        $a = [int][Math]::Round((Clamp ([Math]::Pow($intensity, 1.35) * 215.0) 0 215))
        $r = [int][Math]::Round((Clamp (38 + $intensity * 190) 0 255))
        $g = [int][Math]::Round((Clamp (185 + $intensity * 70) 0 255))
        $b = [int][Math]::Round((Clamp (210 + $intensity * 45) 0 255))
        $shimmer.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, $r, $g, $b))
    }
}
$shimmerPath = Join-Path $IsleTexDir "ghost_shimmer.png"
$shimmer.Save($shimmerPath, [System.Drawing.Imaging.ImageFormat]::Png)
$shimmer.Dispose()
Write-Host "Wrote $shimmerPath" -ForegroundColor Cyan

# 2. ghost_rim.png (64x64) — Luminous cyan-aqua Fresnel rim sheen (designed for additive energySwirl!)
# Additive blending adds RGB directly, so dark gaps stay near-zero (keeping the smoky dark-teal body crisp!)
# while thin luminous cyan-aqua filaments & rising spectral veins glow cleanly along silhouette edges!
$rim = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
for ($y = 0; $y -lt 64; $y++) {
    for ($x = 0; $x -lt 64; $x++) {
        $u = ($x / 64.0) * 2.0 * [Math]::PI
        $v = ($y / 64.0) * 2.0 * [Math]::PI
        $n = PeriodicSpectral $x $y 64 1.9
        # Sharp, delicate spectral cyan-aqua edge filaments on a deep dark transparent field
        $vein1 = [Math]::Pow([Math]::Abs([Math]::Sin($u * 2.0 + [Math]::Sin($v * 2.0) * 0.85)), 5.0)
        $vein2 = [Math]::Pow([Math]::Abs([Math]::Sin($v * 3.0 - [Math]::Cos($u * 2.0) * 0.7)), 4.5)
        $shimmerBand = [Math]::Pow([Math]::Max(0.0, [Math]::Sin($v * 2.0 + $u * 1.0)), 3.0) * 0.35
        $glow = Clamp (($vein1 * 0.65) + ($vein2 * 0.50) + $shimmerBand + ($n * 0.14) - 0.08) 0.0 1.0
        $r = [int][Math]::Round((Clamp ($glow * 135) 0 255))
        $g = [int][Math]::Round((Clamp ($glow * 242) 0 255))
        $b = [int][Math]::Round((Clamp ($glow * 255) 0 255))
        $a = [int][Math]::Round((Clamp ($glow * 255) 0 255))
        $rim.SetPixel($x, $y, [System.Drawing.Color]::FromArgb($a, $r, $g, $b))
    }
}
$rimPath = Join-Path $IsleTexDir "ghost_rim.png"
$rim.Save($rimPath, [System.Drawing.Imaging.ImageFormat]::Png)
$rim.Dispose()
Write-Host "Wrote $rimPath" -ForegroundColor Cyan

# 3. Enhance revenant_eyes.png (64x64 player skin UV: head front face is x=8..15, y=8..15; hat overlay x=40..47, y=8..15)
$eyes = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [System.Drawing.Graphics]::FromImage($eyes)
$g.Clear([System.Drawing.Color]::FromArgb(0, 0, 0, 0))
$g.Dispose()
$core   = [System.Drawing.Color]::FromArgb(255, 225, 255, 255)
$iris   = [System.Drawing.Color]::FromArgb(245, 110, 245, 255)
$halo   = [System.Drawing.Color]::FromArgb(120,  55, 215, 235)
# Draw glowing 2x1 cyan-white eyes on standard face (y=11, x=9..10 and x=13..14) + soft 1px halo on hat (x=41..42, 45..46)
foreach ($ox in @(8, 40)) {
    # Halo above & below eyes
    foreach ($ex in @(1, 2, 5, 6)) {
        $eyes.SetPixel($ox + $ex, 10, $halo)
        $eyes.SetPixel($ox + $ex, 12, $halo)
    }
    # Bright glowing eyes
    $eyes.SetPixel($ox + 1, 11, $iris)
    $eyes.SetPixel($ox + 2, 11, $core)
    $eyes.SetPixel($ox + 5, 11, $core)
    $eyes.SetPixel($ox + 6, 11, $iris)
}
$eyesPath = Join-Path $RevTexDir "revenant_eyes.png"
$eyes.Save($eyesPath, [System.Drawing.Imaging.ImageFormat]::Png)
$eyes.Dispose()
Write-Host "Wrote $eyesPath" -ForegroundColor Cyan
Write-Host "ALL ISLE GHOST SHADER TEXTURES GENERATED!" -ForegroundColor Green
