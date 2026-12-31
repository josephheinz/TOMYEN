# ==============================================================================
# TOMYEN Jappa 3D Model Helper Library (PowerShell 5.1 + System.Drawing)
# Dot-source this file in any 3D model builder script:
#   . "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"
# Guarantees strict 2.000 px/voxel (128x128 atlas) with 0 mixels / 0 stretch.
# ==============================================================================
Add-Type -AssemblyName System.Drawing

function New-Atlas {
    param([int]$W = 128, [int]$H = 128)
    $bmp = New-Object System.Drawing.Bitmap($W, $H, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.Clear([System.Drawing.Color]::Transparent)
    $g.Dispose()
    return $bmp
}

function HexColor([string]$hex, [int]$a = 255) {
    $h = $hex.TrimStart('#')
    $r = [Convert]::ToInt32($h.Substring(0,2), 16)
    $g = [Convert]::ToInt32($h.Substring(2,2), 16)
    $b = [Convert]::ToInt32($h.Substring(4,2), 16)
    return [System.Drawing.Color]::FromArgb($a, $r, $g, $b)
}

function ClampVal([double]$v, [double]$lo, [double]$hi) {
    if ($v -lt $lo) { return $lo }
    if ($v -gt $hi) { return $hi }
    return $v
}

function Set-Px($bmp, [int]$x, [int]$y, $col) {
    if ($x -ge 0 -and $y -ge 0 -and $x -lt $bmp.Width -and $y -lt $bmp.Height) {
        $bmp.SetPixel($x, $y, $col)
    }
}

function Hash2D([int]$ix, [int]$iy, [int]$s) {
    $n = ($ix * 374761393 + $iy * 668265263 + $s * 1442695041) -band 0x7FFFFFFF
    $n = ($n -bxor ($n -shr 13)) * 1274126177
    $n = $n -bxor ($n -shr 16)
    return (($n -band 0xFFFF) / 65535.0)
}

function SmoothHash([int]$x, [int]$y, [int]$seed) {
    $c = Hash2D $x $y $seed
    $l = Hash2D ($x - 1) $y $seed
    $r = Hash2D ($x + 1) $y $seed
    $u = Hash2D $x ($y - 1) $seed
    $d = Hash2D $x ($y + 1) $seed
    return ($c * 0.42 + ($l + $r + $u + $d) * 0.145)
}

# Authentic Mojang Jappa painterly plate filler:
# - 5-tone hue-shifted ramp: [0]=deepest, [1]=shadow, [2]=mid, [3]=highlight, [4]=sheen
# - Soft 1-step top-left highlight & bottom-right shadow bevels (NO harsh black borders)
# - Clumped painterly shading + optional diagonal metallic shimmer + optional rivets/verdigris/AO
function Paint-JappaPlate {
    param(
        $bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh,
        [string[]]$pal,
        [int]$seed = 1,
        [bool]$rivets = $false,
        [bool]$panelSeam = $false,
        [bool]$verdigris = $false,
        [bool]$aoBottom = $false,
        [bool]$aoTop = $false,
        [bool]$diagSheen = $true,
        [bool]$softBevel = $true,
        [bool]$woodGrain = $false
    )
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $verdDark = HexColor "#456b5e"
    $verdMid  = HexColor "#5c8c78"
    $verdHi   = HexColor "#78aa92"

    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $u = if ($rw -gt 1) { $i / [double]($rw - 1) } else { 0.5 }
            $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
            $val = 2.05 + (0.5 - $v) * 0.55 + (0.5 - $u) * 0.25
            if ($woodGrain) {
                $g1 = SmoothHash ([int]($i / 3)) $j $seed
                $val += ($g1 - 0.5) * 1.1
            } else {
                if ($diagSheen) {
                    $val += [Math]::Sin((($i + $j) * 0.42) + $seed * 0.7) * 0.20
                }
                $val += ((SmoothHash $i $j $seed) - 0.5) * 0.40
            }
            if ($softBevel -and $rw -ge 3 -and $rh -ge 3) {
                if ($j -eq 0 -or $i -eq 0) { $val += 0.38 }
                if ($j -eq ($rh - 1) -or $i -eq ($rw - 1)) { $val -= 0.44 }
                if ($j -eq 0 -and $i -eq 0) { $val += 0.18 }
            }
            if ($aoBottom -and $j -ge ($rh - 2)) { $val -= if ($j -eq ($rh - 1)) { 0.75 } else { 0.35 } }
            if ($aoTop -and $j -le 1) { $val -= if ($j -eq 0) { 0.65 } else { 0.28 } }

            $idx = [int][Math]::Round((ClampVal $val 0 4))
            $c = $cols[$idx]

            if ($verdigris -and $rw -ge 6 -and $rh -ge 4) {
                $vn = (SmoothHash ([int]($i / 2)) ([int]($j / 2)) ($seed + 77)) * 0.7 + (SmoothHash $i $j ($seed + 91)) * 0.3
                if ($vn -gt 0.70) {
                    $c = if ($vn -gt 0.76) { $verdHi } elseif ($vn -gt 0.73) { $verdMid } else { $verdDark }
                }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }

    if ($panelSeam -and $rw -ge 8) {
        $midX = [int]($rw / 2)
        for ($j = 1; $j -lt ($rh - 1); $j++) {
            Set-Px $bmp ($rx + $midX) ($ry + $j) $cols[1]
            if (($midX + 1) -lt ($rw - 1)) { Set-Px $bmp ($rx + $midX + 1) ($ry + $j) $cols[3] }
        }
    }

    # Automatic corner rivets intentionally disabled — keeps Mojang Jappa plates calm and clean without noisy dot clutter.
}

# Paint a glowing screen / visor / display panel with diagonal glass glint + glowing accent
function Paint-Screen {
    param(
        $bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh,
        [string]$bgDark = "#12202b", [string]$bgMid = "#1b3342", [string]$sheen = "#2a4f63",
        [string]$glowMid = "#2ec4c4", [string]$glowHi = "#8ef7ef",
        [bool]$scanlines = $true
    )
    $cD = HexColor $bgDark; $cM = HexColor $bgMid; $cS = HexColor $sheen
    $gM = HexColor $glowMid; $gH = HexColor $glowHi
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $c = $cM
            if ($j -eq 0 -or $j -eq ($rh - 1) -or $i -eq 0 -or $i -eq ($rw - 1)) { $c = $cD }
            elseif ((($i + $j) % 5) -eq 1) { $c = $cS }
            elseif ($scanlines -and ($j % 2 -eq 1) -and $i -ge 2 -and $i -le ($rw - 3)) {
                $c = if (($i + $j) % 3 -eq 0) { $gH } else { $gM }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

# Paint a glowing energy core / crystal / plasma strip
function Paint-GlowCore {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal)
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $cx = ($rw - 1) / 2.0; $cy = ($rh - 1) / 2.0
    $maxD = [Math]::Max(1.0, [Math]::Sqrt($cx*$cx + $cy*$cy))
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy)) / $maxD
            $val = 4.2 - $d * 3.8 + ((SmoothHash $i $j 33) - 0.5) * 0.6
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# Paint vertical/horizontal vents / cooling fins / louvers
function Paint-Vents {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [bool]$horizontal = $true)
    $cols = @($pal | ForEach-Object { HexColor $_ })
    Paint-JappaPlate $bmp $rx $ry $rw $rh $pal -seed 55 -softBevel $true
    for ($j = 1; $j -lt ($rh - 1); $j++) {
        for ($i = 1; $i -lt ($rw - 1); $i++) {
            $slat = if ($horizontal) { ($j % 2) -eq 1 } else { ($i % 2) -eq 1 }
            Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($slat) { $cols[0] } else { $cols[2] })
        }
    }
}

# Exact 2.000 px/voxel UV helper for 128x128 atlas (1 UV unit = 8 px)
function Make-UV([int]$px, [int]$py, [int]$pw, [int]$ph, [int]$atlasW = 128, [int]$atlasH = 128) {
    $sx = 16.0 / $atlasW
    $sy = 16.0 / $atlasH
    return @(
        [Math]::Round($px * $sx, 5),
        [Math]::Round($py * $sy, 5),
        [Math]::Round(($px + $pw) * $sx, 5),
        [Math]::Round(($py + $ph) * $sy, 5)
    )
}

function FaceObj($uv, [int]$rot = 0, [string]$tex = "#0") {
    $f = [ordered]@{ uv = $uv; texture = $tex }
    if ($rot -ne 0) { $f["rotation"] = $rot }
    return $f
}

function Make-Elem {
    param(
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        $faces,
        $rot = $null,
        [int]$light = 0,
        [string]$shadeOverride = $null,
        [double]$inflate = 0.0
    )
    $f0 = @([Math]::Round($from[0] - $inflate, 4), [Math]::Round($from[1] - $inflate, 4), [Math]::Round($from[2] - $inflate, 4))
    $t0 = @([Math]::Round($to[0]   + $inflate, 4), [Math]::Round($to[1]   + $inflate, 4), [Math]::Round($to[2]   + $inflate, 4))
    $el = [ordered]@{ name = $name; from = $f0; to = $t0 }
    if ($light -gt 0) { $el["light_emission"] = $light }
    if ($shadeOverride) { $el["shade_direction_override"] = $shadeOverride }
    if ($rot) { $el["rotation"] = $rot }
    $el["faces"] = $faces
    return $el
}

# Strict 0-Mixel, 0-Stretch UV Auditor (target = 2.000 px/voxel on 128x128 atlas)
function Audit-Model($model, [string]$label, [double]$targetDens = 2.0, [int]$atlasW = 128, [int]$atlasH = 128) {
    $violations = 0
    $faceCount = 0
    $validAngles = @(-45, -22.5, 0, 22.5, 45)
    foreach ($el in $model.elements) {
        if ($el.Contains("rotation") -and $el["rotation"]) {
            $ang = [double]$el["rotation"]["angle"]
            if ($validAngles -notcontains $ang) {
                Write-Host "  ANGLE VIOLATION [$label] $($el.name): angle=$ang not in {-45,-22.5,0,22.5,45}" -ForegroundColor Red
                $violations++
            }
        }
        $dx = [Math]::Round(($el.to[0] - $el.from[0]) * 2.0) / 2.0
        $dy = [Math]::Round(($el.to[1] - $el.from[1]) * 2.0) / 2.0
        $dz = [Math]::Round(($el.to[2] - $el.from[2]) * 2.0) / 2.0
        foreach ($dir in @("north","south","east","west","up","down")) {
            $face = $el.faces[$dir]
            if (-not $face) { continue }
            $faceCount++
            switch ($dir) {
                "north" { $fw = $dx; $fh = $dy }
                "south" { $fw = $dx; $fh = $dy }
                "east"  { $fw = $dz; $fh = $dy }
                "west"  { $fw = $dz; $fh = $dy }
                "up"    { $fw = $dx; $fh = $dz }
                "down"  { $fw = $dx; $fh = $dz }
            }
            if ($fw -le 0 -or $fh -le 0) { continue }
            $uv = $face.uv
            $uwPx = [Math]::Abs($uv[2] - $uv[0]) * ($atlasW / 16.0)
            $uhPx = [Math]::Abs($uv[3] - $uv[1]) * ($atlasH / 16.0)
            $r = if ($face.Contains("rotation")) { $face["rotation"] } else { 0 }
            if ($r -eq 90 -or $r -eq 270) { $tmp = $uwPx; $uwPx = $uhPx; $uhPx = $tmp }
            $densW = $uwPx / $fw
            $densH = $uhPx / $fh
            if ([Math]::Abs($densW - $targetDens) -gt 0.03 -or [Math]::Abs($densH - $targetDens) -gt 0.03) {
                Write-Host "  UV VIOLATION [$label] $($el.name).$dir : geom=${fw}x${fh}, uvPx=${uwPx}x${uhPx}, dens=$([Math]::Round($densW,3))x$([Math]::Round($densH,3))" -ForegroundColor Red
                $violations++
            }
        }
    }
    Write-Host "AUDIT [$label]: $($model.elements.Count) cubes, $faceCount faces, $violations violations." -ForegroundColor $(if ($violations -eq 0) { "Green" } else { "Red" })
    if ($violations -gt 0) { throw "Audit failed for $label!" }
}

# Standard Mojang Jappa Material Palettes (ready to reuse!)
$script:PAL_IRON_DARK   = @("#23272e", "#343a44", "#474f5c", "#5d6675", "#768191")
$script:PAL_IRON_FRAME  = @("#333842", "#49515e", "#616b7a", "#7e8a9c", "#9da9ba")
$script:PAL_STEEL_BRIGHT= @("#5d6673", "#7d8794", "#a0aab8", "#c2ccd9", "#e0e8f2")
$script:PAL_SLATE_ARMOR = @("#293040", "#424d63", "#5e6c87", "#8192b0", "#a6b8d4")
$script:PAL_COPPER      = @("#5e2e20", "#874430", "#b36044", "#d6825c", "#eda77e")
$script:PAL_BRASS       = @("#593f16", "#876324", "#b58b36", "#d9b152", "#f2d479")
$script:PAL_PATINA      = @("#2c5446", "#3f7561", "#57997f", "#73ba9d", "#9ad9be")
$script:PAL_CRIMSON     = @("#4d171c", "#782329", "#a63438", "#cf524e", "#eb8273")
$script:PAL_COBALT      = @("#1a2b4d", "#264273", "#365f9e", "#5282c7", "#84b0eb")
$script:PAL_CYAN_GLOW   = @("#125763", "#1d8c96", "#33c7c7", "#7df5ed", "#d6ffff")
$script:PAL_AMBER_GLOW  = @("#66320f", "#a35518", "#d98226", "#f5b642", "#fff0a6")
$script:PAL_EMERALD_GLOW= @("#144d2a", "#1e7a40", "#32ad5b", "#5ed97f", "#b0fcc4")
$script:PAL_OAK_WOOD    = @("#4a331d", "#6b4c2d", "#8c6841", "#ad8657", "#cfa978")
$script:PAL_DARK_WOOD   = @("#261a10", "#3b2818", "#543a24", "#705034", "#8f6b49")
$script:PAL_STONE       = @("#3a3c42", "#52555e", "#6e727d", "#8d929e", "#b0b5c2")
$script:PAL_PCB_GREEN   = @("#143624", "#1d5235", "#297049", "#3c9160", "#61b582")
$script:PAL_VOID_PURPLE = @("#1f1533", "#342254", "#4e347a", "#724fa8", "#a480d9")
$script:PAL_BONE        = @("#6e6858", "#948d7a", "#b8b09c", "#d6cfb8", "#f0ebd8")
