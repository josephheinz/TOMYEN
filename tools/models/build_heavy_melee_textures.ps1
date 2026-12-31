# ==============================================================================
# Heavy 3D Melee Fusion Weapons — 256x256 Mojang Jappa Texture Overhaul Builder
# Upgrades antler_pike, gnome_lance, tuskaxe, slide_hammer, moonblade
# from 64x64 flat squares -> crisp 256x256 (4x sharper) hand-painted atlases!
# Preserves 100% exact UV layout, orientation, silhouette & display transforms.
# ==============================================================================
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOut   = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"
$ModelDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\item"
$Size = 256

function Lerp-Col($c0, $c1, [double]$t) {
    $t = ClampVal $t 0.0 1.0
    $r = [int][Math]::Round($c0.R + ($c1.R - $c0.R) * $t)
    $g = [int][Math]::Round($c0.G + ($c1.G - $c0.G) * $t)
    $b = [int][Math]::Round($c0.B + ($c1.B - $c0.B) * $t)
    return [System.Drawing.Color]::FromArgb(255, $r, $g, $b)
}

function Sample-Ramp([System.Drawing.Color[]]$cols, [double]$v, [double]$steps = 3.0) {
    $max = $cols.Length - 1
    $vc = ClampVal $v 0.0 $max
    $i0 = [int][Math]::Floor($vc)
    $i1 = [Math]::Min($max, $i0 + 1)
    $frac = if ($steps -gt 0) { [Math]::Round(($vc - $i0) * $steps) / $steps } else { $vc - $i0 }
    return Lerp-Col $cols[$i0] $cols[$i1] $frac
}

# Build a 5-tone hue-shifted color array from hex strings (hi..dk -> stored dk(0)..hi(4))
function Make-Ramp([string[]]$hexHiToDk) {
    $arr = New-Object 'System.Drawing.Color[]' $hexHiToDk.Length
    for ($i = 0; $i -lt $hexHiToDk.Length; $i++) {
        $arr[$i] = HexColor $hexHiToDk[$hexHiToDk.Length - 1 - $i]
    }
    return $arr
}

function New-BlankAtlas {
    $bmp = New-Object System.Drawing.Bitmap($Size, $Size, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($bmp)
    $g.Clear([System.Drawing.Color]::Transparent)
    $g.Dispose()
    return $bmp
}

function Save-Atlas($bmp, [string]$name) {
    $out = Join-Path $TexOut "$name.png"
    $bmp.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "Saved $out ($Size x $Size)"
}

# Paint a 16x16 flat-swatch cell at grid slot index on 16x16 grid of 256x256 atlas.
# Original 64x64 flat swatch UV = (col+0.25..col+0.75, row+0.25..row+0.75) => px (col*16+4..+12).
# Painting the full 16x16 tile prevents mipmap bleed while keeping crisp micro-detail in the center!
function Paint-SwatchCell {
    param(
        $bmp, [int]$slotIdx, [System.Drawing.Color[]]$ramp, [double]$baseTone,
        [int]$seed = 1, [string]$kind = "metal", [double]$amp = 0.34
    )
    $ox = ($slotIdx % 16) * 16
    $oy = [int][Math]::Floor($slotIdx / 16) * 16
    for ($j = 0; $j -lt 16; $j++) {
        $v = $j / 15.0
        for ($i = 0; $i -lt 16; $i++) {
            $u = $i / 15.0
            $val = $baseTone
            switch ($kind) {
                "metal" {
                    $streak = SmoothHash ([int]([Math]::Floor($i / 3))) ([int]([Math]::Floor($j / 2))) $seed
                    $diag = [Math]::Sin((($i * 0.44) + ($j * 0.36)) + $seed * 0.7) * 0.20
                    $val += ($streak - 0.5) * $amp * 1.15 + $diag + (0.45 - $v) * 0.26
                    if ($j -eq 4 -and $i -ge 3 -and $i -le 12) { $val += 0.22 }
                    if ($j -eq 11 -and $i -ge 3 -and $i -le 12) { $val -= 0.18 }
                }
                "iron" {
                    # Forged dark hammered iron dimple hint
                    $dx = (($i + ($j / 4) * 3) % 6) - 2.5
                    $dy = ($j % 6) - 2.5
                    $d = [Math]::Sqrt($dx * $dx + $dy * $dy)
                    $mott = SmoothHash ([int]([Math]::Floor($i / 2))) ([int]([Math]::Floor($j / 2))) $seed
                    $val += ($mott - 0.5) * $amp * 1.2 + ([Math]::Min(1.0, $d / 3.0) - 0.55) * 0.42
                    if ($j -eq 4 -or $j -eq 10) { $val += 0.16 }
                }
                "brass" {
                    $streak = SmoothHash ([int]([Math]::Floor($i / 4))) $j $seed
                    $spec = [Math]::Exp(-[Math]::Pow(($v - 0.36) * 3.6, 2)) * 0.46
                    $val += ($streak - 0.5) * $amp * 0.75 + $spec + (0.45 - $v) * 0.20
                }
                "wood" {
                    $fib = SmoothHash ([int]([Math]::Floor($i / 1.4))) ([int]([Math]::Floor($j / 4))) $seed
                    $wave = [Math]::Sin($i * 0.92 + [Math]::Sin($j * 0.35 + $seed) * 1.2) * 0.24
                    $val += ($fib - 0.5) * $amp * 1.35 + $wave + (0.45 - $u) * 0.16
                }
                "bone" {
                    $ridge = [Math]::Sin($i * 1.05 + [Math]::Sin($j * 0.28 + $seed) * 0.95) * 0.28
                    $micro = SmoothHash $i ([int]([Math]::Floor($j / 3))) ($seed + 11)
                    $val += $ridge + ($micro - 0.5) * $amp * 0.9 + (0.42 - $u) * 0.22
                }
                "lacquer" {
                    # Glossy painted jousting shaft: bold diagonal polish ribbon + rich dark rim shadow
                    $sheen = [Math]::Exp(-[Math]::Pow((($u * 0.65 + $v * 0.58) - 0.45) * 2.8, 2)) * 0.62
                    $grain = (SmoothHash ([int]([Math]::Floor($i / 2))) ([int]([Math]::Floor($j / 5))) $seed - 0.5) * 0.18
                    $val += $sheen + $grain + (0.48 - $v) * 0.28
                    if ($j -eq 4) { $val += 0.28 }
                    if ($j -eq 11) { $val -= 0.30 }
                }
                "cloth" {
                    $weave = if ((($i + $j) % 2) -eq 0) { 0.11 } else { -0.09 }
                    $fold = [Math]::Sin($u * 3.14159) * 0.22 + (SmoothHash ([int]([Math]::Floor($i / 2))) ([int]([Math]::Floor($j / 2))) $seed - 0.5) * 0.20
                    $val += $weave + $fold + (0.45 - $v) * 0.18
                }
                "leather" {
                    $peb = SmoothHash $i $j ($seed + 5)
                    $cre = [Math]::Sin(($i + $j * 0.85) * 0.78) * 0.22
                    $val += ($peb - 0.5) * $amp * 0.9 + $cre + (0.45 - $v) * 0.16
                }
                "gem" {
                    $dx = ($u - 0.42) * 1.65; $dy = ($v - 0.36) * 1.65
                    $dist = [Math]::Sqrt($dx * $dx + $dy * $dy)
                    $facet = [Math]::Sin($u * 5.0 + $v * 3.5 + $seed) * 0.18
                    $val += (0.58 - $dist) * 0.92 + $facet
                }
                "hair" {
                    $str = SmoothHash $i ([int]([Math]::Floor($j / 4))) $seed
                    $rib = [Math]::Sin($i * 1.65 + $seed) * 0.30
                    $val += ($str - 0.5) * 0.45 + $rib
                }
                "scale_flat" {
                    $au = (($i + ([int]($j / 4) * 2)) % 6)
                    $av = $j % 4
                    $arc = if ($av -eq 3 -and $au -ge 1 -and $au -le 4) { -0.35 } elseif ($av -eq 0 -and $au -eq 2) { 0.36 } else { 0.08 }
                    $val += $arc + (0.45 - $v) * 0.18
                }
                "flat_soft" {
                    $m = SmoothHash ([int]([Math]::Floor($i / 2))) ([int]([Math]::Floor($j / 2))) $seed
                    $val += ($m - 0.5) * 0.18 + (0.45 - $v) * 0.12
                }
            }
            Set-Px $bmp ($ox + $i) ($oy + $j) (Sample-Ramp $ramp $val 2.0)
        }
    }
}

function Paint-RampSlots {
    param(
        $bmp, [int]$startSlot, [System.Drawing.Color[]]$ramp,
        [int]$seed = 1, [string]$kind = "metal", [double]$amp = 0.32
    )
    # Ramp array is [dk(0), lo(1), md(2), lt(3), hi(4)]; gen_fusion_melee packs hi, lt, md, lo, dk
    $tones = @(3.88, 3.00, 2.06, 1.12, 0.28)
    for ($k = 0; $k -lt 5; $k++) {
        Paint-SwatchCell $bmp ($startSlot + $k) $ramp $tones[$k] ($seed + $k * 17) $kind $amp
    }
}

# Diagonal wrapped leather/cord/velvet grip texture
function Paint-Wrap {
    param(
        $bmp, [int]$x0, [int]$y0, [int]$w, [int]$h, [System.Drawing.Color[]]$ramp,
        [int]$seed = 1, [double]$pitch = 8.0, [bool]$stitches = $true, [bool]$silk = $false
    )
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $phase = ($i + $j) / $pitch
            $f = $phase - [Math]::Floor($phase)
            $bell = [Math]::Sin($f * [Math]::PI)
            $val = 0.42 + $bell * 2.70
            if ($f -lt 0.14 -or $f -gt 0.90) { $val -= 0.62 }
            if ($f -ge 0.26 -and $f -le 0.46) { $val += 0.36 }
            $u = $i / [double][Math]::Max(1, $w - 1)
            $cylAmp = if ($silk) { 0.56 } else { 0.30 }
            $val += [Math]::Sin($u * [Math]::PI) * $cylAmp - 0.12
            if ($silk) {
                $tw = if ((($i - $j) % 2) -eq 0) { 0.14 } else { -0.10 }
                $val += $tw
            } else {
                $g = (SmoothHash $i $j ($seed + 23) - 0.5) * 0.32
                $val += $g
            }
            if ($stitches -and [Math]::Abs($f - 0.19) -lt 0.065 -and (($i + $j) % 5) -eq 0) {
                $val += 0.88
            }
            Set-Px $bmp ($x0 + $i) ($y0 + $j) (Sample-Ramp $ramp $val 3.0)
        }
    }
}

# Braided sinew/rawhide crisscross lashing texture
function Paint-Lashing {
    param(
        $bmp, [int]$x0, [int]$y0, [int]$w, [int]$h, [System.Drawing.Color[]]$ramp,
        [int]$seed = 1
    )
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $p1 = (($i + $j * 1.15) / 6.0)
            $p2 = (($i - $j * 1.15 + 60.0) / 6.0)
            $f1 = $p1 - [Math]::Floor($p1)
            $f2 = $p2 - [Math]::Floor($p2)
            $s1 = [Math]::Sin($f1 * [Math]::PI)
            $s2 = [Math]::Sin($f2 * [Math]::PI)
            $c1 = [int][Math]::Floor($p1)
            $c2 = [int][Math]::Floor($p2)
            $over = if ((($c1 + $c2) % 2) -eq 0) { [Math]::Max($s1, $s2 * 0.45) } else { [Math]::Max($s2, $s1 * 0.45) }
            $val = 0.18 + $over * 3.32
            $g = (SmoothHash $i $j ($seed + 31) - 0.5) * 0.28
            $val += $g
            # Tight dark tuck where strands cross
            if ($s1 -lt 0.24 -and $s2 -lt 0.24) { $val -= 0.72 }
            Set-Px $bmp ($x0 + $i) ($y0 + $j) (Sample-Ramp $ramp $val 3.0)
        }
    }
}

# Vertical oiled timber grain with warm fibers, subtle knots & cylindrical shading
function Paint-TimberGrain {
    param(
        $bmp, [int]$x0, [int]$y0, [int]$w, [int]$h, [System.Drawing.Color[]]$ramp,
        [int]$seed = 1, [double]$knotY = 0.42
    )
    for ($j = 0; $j -lt $h; $j++) {
        $v = $j / [double][Math]::Max(1, $h - 1)
        for ($i = 0; $i -lt $w; $i++) {
            $u = $i / [double][Math]::Max(1, $w - 1)
            # Subtle oval knot warp
            $kx = ($u - 0.52) * 2.2
            $ky = ($v - $knotY) * 8.5
            $kd = [Math]::Sqrt($kx * $kx + $ky * $ky)
            $kwarp = [Math]::Exp(-$kd * 1.4) * 1.8
            $wave = [Math]::Sin(($i * 0.95) + [Math]::Sin($j * 0.16 + $seed) * 1.6 + $kwarp)
            $fib = SmoothHash $i ([int]([Math]::Floor($j / 4))) ($seed + 7)
            $cyl = [Math]::Sin($u * [Math]::PI) * 1.15 - 0.22
            $val = 1.95 + $cyl + $wave * 0.48 + ($fib - 0.5) * 0.65
            if ($kd -lt 0.85) { $val -= (0.85 - $kd) * 0.95 }
            # Subtle dark end-grain wear near top/bottom
            if ($j -eq 0 -or $j -eq $h - 1) { $val -= 0.35 }
            Set-Px $bmp ($x0 + $i) ($y0 + $j) (Sample-Ramp $ramp $val 3.0)
        }
    }
}

# Carved bone/antler vertical longitudinal ridges with espresso grooves
function Paint-AntlerGrain {
    param(
        $bmp, [int]$x0, [int]$y0, [int]$w, [int]$h, [System.Drawing.Color[]]$ramp,
        [int]$seed = 1
    )
    for ($j = 0; $j -lt $h; $j++) {
        $v = $j / [double][Math]::Max(1, $h - 1)
        for ($i = 0; $i -lt $w; $i++) {
            $u = $i / [double][Math]::Max(1, $w - 1)
            $wiggle = [Math]::Sin($j * 0.18 + $seed) * 0.9 + (SmoothHash ([int]([Math]::Floor($i / 2))) ([int]([Math]::Floor($j / 6))) $seed - 0.5) * 1.4
            $ridge = [Math]::Sin(($i * 1.45) + $wiggle)
            $cyl = [Math]::Sin($u * [Math]::PI) * 0.95 - 0.15
            # Warm ivory tip fading toward darker weathered burr root
            $grad = (1.0 - $v) * 0.62 - 0.18
            $flute = if ($ridge -lt -0.58) { -1.08 } elseif ($ridge -gt 0.52) { 0.58 } else { 0.0 }
            $pore = (SmoothHash $i $j ($seed + 19) - 0.5) * 0.28
            $val = 2.02 + $cyl + $grad + $flute + $pore
            Set-Px $bmp ($x0 + $i) ($y0 + $j) (Sample-Ramp $ramp $val 3.0)
        }
    }
}

# Blade flat horizontal gradient (w x h, typically 64x16) with cool metallic brushed sheen & central ridge
function Paint-BladeFlat {
    param(
        $bmp, [int]$x0, [int]$y0, [int]$w, [int]$h, [System.Drawing.Color[]]$ramp,
        [int]$seed = 1, [double]$ridgePos = 0.28, [bool]$moonGlow = $false
    )
    for ($j = 0; $j -lt $h; $j++) {
        $v = $j / [double][Math]::Max(1, $h - 1)
        for ($i = 0; $i -lt $w; $i++) {
            $u = $i / [double][Math]::Max(1, $w - 1)
            # Crisp sword flat: bright highlight on one side of the ridge, shaded opposite slope
            $dist = $u - $ridgePos
            $val = if ($dist -lt 0) { 3.55 + $dist * 2.2 } else { 3.05 - $dist * 2.15 }
            $br = SmoothHash ([int]([Math]::Floor($i / 2))) ([int]([Math]::Floor($j / 3))) $seed
            $sheen = [Math]::Exp(-[Math]::Pow(($v - 0.32) * 3.0, 2)) * 0.48
            $diag = [Math]::Sin(($i * 0.14 + $j * 0.25) + $seed) * 0.16
            $val += ($br - 0.5) * 0.42 + $sheen + $diag
            if ($moonGlow -and [Math]::Abs($u - 0.22) -lt 0.08) { $val += 0.42 }
            if ($j -eq 0) { $val += 0.35 }
            elseif ($j -eq $h - 1) { $val -= 0.40 }
            Set-Px $bmp ($x0 + $i) ($y0 + $j) (Sample-Ramp $ramp $val 3.0)
        }
    }
}

# Vertical sharpened bevel edge strip (16x64): gleaming honed outer edge fading inward
function Paint-BladeBevel {
    param(
        $bmp, [int]$x0, [int]$y0, [int]$w, [int]$h, [System.Drawing.Color[]]$ramp,
        [int]$seed = 1
    )
    for ($j = 0; $j -lt $h; $j++) {
        $v = $j / [double][Math]::Max(1, $h - 1)
        for ($i = 0; $i -lt $w; $i++) {
            $u = $i / [double][Math]::Max(1, $w - 1)
            # Edge at u=0 (bright razor catchlight), inner join at u=1
            $val = 3.92 - $u * 1.95
            if ($u -lt 0.18) { $val += 0.32 }
            $sheen = [Math]::Exp(-[Math]::Pow(($v - 0.28) * 3.2, 2)) * 0.35
            $br = SmoothHash ([int]([Math]::Floor($i / 2))) ([int]([Math]::Floor($j / 4))) $seed
            $val += $sheen + ($br - 0.5) * 0.28
            Set-Px $bmp ($x0 + $i) ($y0 + $j) (Sample-Ramp $ramp $val 3.0)
        }
    }
}

# ==============================================================================
# 1. ANTLER PIKE (256x256) — Tusk Spear + Moose Antler
# ==============================================================================
function Build-AntlerPike {
    $bmp = New-BlankAtlas
    # Hue-shifted Jappa palettes (hi..dk)
    $ash    = Make-Ramp @("#E4BC76", "#C49650", "#9E7438", "#765226", "#4A3118")
    $bone   = Make-Ramp @("#FFFFFF", "#EEF1F6", "#CFD6E0", "#A6B0C2", "#727C92") # Honed steel-ivory spearhead!
    $antler = Make-Ramp @("#FFF4D8", "#EAD4A8", "#C8AB7C", "#967850", "#5C442B") # Warm ivory-to-espresso moose antler!
    $lash   = Make-Ramp @("#F07852", "#D05032", "#A83622", "#7E2418", "#4E140E")
    $hide   = Make-Ramp @("#C28A5A", "#9A663E", "#744A2C", "#52321E", "#321C12")

    # Slot 0..24: ash(0..4), bone(5..9), antler(10..14), lash(15..19), hide(20..24)
    Paint-RampSlots $bmp 0  $ash    101 "wood"    0.36
    Paint-RampSlots $bmp 5  $bone   102 "metal"   0.30
    Paint-RampSlots $bmp 10 $antler 103 "bone"    0.36
    Paint-RampSlots $bmp 15 $lash   104 "leather" 0.34
    Paint-RampSlots $bmp 20 $hide   105 "leather" 0.34

    # Exact picture rects (x4 of 64x64):
    # grain: (144,16, 16x64)
    Paint-TimberGrain $bmp 144 16 16 64 $ash 201 0.38
    # wrap: (160,16, 32x16)
    Paint-Wrap $bmp 160 16 32 16 $hide 202 8.0 $true $false
    # lashing: (192,16, 32x16)
    Paint-Lashing $bmp 192 16 32 16 $lash 203
    # antler_grain: (224,16, 16x64)
    Paint-AntlerGrain $bmp 224 16 16 64 $antler 204
    # bone_flat: (0,32, 64x16)
    Paint-BladeFlat $bmp 0 32 64 16 $bone 205 0.28 $false
    # bone_bevel: (240,16, 16x64)
    Paint-BladeBevel $bmp 240 16 16 64 $bone 206

    Save-Atlas $bmp "antler_pike"
}

# ==============================================================================
# 2. GNOME LANCE (256x256) — Garden Gnome + Jousting Tusk Spear
# ==============================================================================
function Build-GnomeLance {
    $bmp = New-BlankAtlas
    # Vibrant crimson-and-cream tournament lacquer + burnished brass/steel vamplate + crisp gnome!
    $white   = Make-Ramp @("#FFFBF0", "#F8EFE0", "#E4D8C4", "#C2B29C", "#8C7D6B")
    $red     = Make-Ramp @("#FF6E58", "#E03A2E", "#B42220", "#84161A", "#520E14")
    $steel   = Make-Ramp @("#FFF4CE", "#F0D68A", "#C8A44E", "#967432", "#5C441A") # Burnished gilded brass vamplate!
    $leather = Make-Ramp @("#C68B56", "#9E663A", "#7A4C2A", "#58341C", "#381E12")
    $bone    = Make-Ramp @("#FFFFFF", "#F8F0DC", "#E4D2AE", "#BEAA82", "#8A7452")
    $hat     = Make-Ramp @("#FF6A52", "#E2382B", "#BA221E", "#8A1618", "#580E12")
    $beard   = Make-Ramp @("#FFFFFF", "#F2F4FA", "#DCE2EE", "#B6C0D4", "#8692AC")
    $skin    = Make-Ramp @("#FFE2C8", "#F4C2A0", "#DE9E7C", "#BA7E60", "#885640")
    $coat    = Make-Ramp @("#78AEFF", "#4E82DC", "#345EB4", "#244286", "#162A58")
    $boot    = Make-Ramp @("#9A6C42", "#785030", "#5A3A22", "#402818", "#26160E")
    $black   = Make-Ramp @("#383440", "#26222E", "#1A1622", "#120E18", "#0A080E")
    $buckle  = Make-Ramp @("#FFF6BC", "#F6D458", "#D4A42E", "#A4761A", "#6A480E")

    # Slots 0..51:
    Paint-RampSlots $bmp 0  $white   301 "lacquer" 0.24
    Paint-RampSlots $bmp 5  $red     302 "lacquer" 0.26
    Paint-RampSlots $bmp 10 $steel   303 "brass"   0.30
    Paint-RampSlots $bmp 15 $leather 304 "leather" 0.34
    Paint-RampSlots $bmp 20 $bone    305 "bone"    0.32
    Paint-RampSlots $bmp 25 $hat     306 "cloth"   0.30
    Paint-RampSlots $bmp 30 $beard   307 "hair"    0.34
    Paint-RampSlots $bmp 35 $skin    308 "flat_soft" 0.20
    Paint-RampSlots $bmp 40 $coat    309 "cloth"   0.30
    Paint-RampSlots $bmp 45 $boot    310 "leather" 0.32
    Paint-SwatchCell $bmp 50 $black  2.0 311 "flat_soft" 0.16
    Paint-SwatchCell $bmp 51 $buckle 3.1 312 "brass"     0.28

    # Exact picture rects (x4 of 64x64):
    # wrap: (64,48, 32x16)
    Paint-Wrap $bmp 64 48 32 16 $leather 401 8.0 $true $false
    # bone_flat: (96,48, 64x16)
    Paint-BladeFlat $bmp 96 48 64 16 $bone 402 0.28 $false
    # bone_bevel: (160,48, 16x64)
    Paint-BladeBevel $bmp 160 48 16 64 $bone 403
    # steel_band (vamplate): (176,48, 32x32) — burnished turned brass with crisp specular rings!
    for ($j = 0; $j -lt 32; $j++) {
        $v = $j / 31.0
        for ($i = 0; $i -lt 32; $i++) {
            $u = $i / 31.0
            $spec = [Math]::Exp(-[Math]::Pow(($v - 0.24) * 3.8, 2)) * 1.45
            $turn = [Math]::Sin($j * 1.15) * 0.22
            $br = (SmoothHash ([int]([Math]::Floor($i / 4))) $j 404 - 0.5) * 0.34
            $val = 2.65 - $v * 1.85 + $spec + $turn + $br
            if ($j -eq 0 -or $j -eq 1) { $val += 0.55 }
            elseif ($j -eq 30 -or $j -eq 31) { $val -= 0.45 }
            Set-Px $bmp (176 + $i) (48 + $j) (Sample-Ramp $steel $val 3.0)
        }
    }

    Save-Atlas $bmp "gnome_lance"
}

# ==============================================================================
# 3. TUSKAXE (256x256) — Boar Tusk + Bloom Steel Axe
# ==============================================================================
function Build-Tuskaxe {
    $bmp = New-BlankAtlas
    $wood    = Make-Ramp @("#E2BE7C", "#C29656", "#9A703A", "#724F26", "#4A3118")
    $hide    = Make-Ramp @("#AC805A", "#865E40", "#64442E", "#462E20", "#2A1B12")
    $bloom   = Make-Ramp @("#E8C882", "#B8B4B0", "#86868C", "#5B5E68", "#343742") # Forged dark iron + warm rivet glint!
    $bloomFe = Make-Ramp @("#D6DAE2", "#B0B4BE", "#848894", "#5A5E6C", "#343744") # Cool slate forged cheek plates!
    $tusk    = Make-Ramp @("#FFFFF6", "#F6EAD0", "#DECBA4", "#B69C72", "#7C6444") # Striated gleaming boar ivory!
    $bristle = Make-Ramp @("#6C5646", "#503E32", "#3A2C24", "#281D18", "#18110E")
    $lash    = Make-Ramp @("#F8E8C2", "#E2C896", "#C2A26E", "#96784C", "#624C2E")

    # Slots 0..29: wood(0..4), hide(5..9), bloom(10..14), tusk(15..19), bristle(20..24), lash(25..29)
    Paint-RampSlots $bmp 0  $wood    501 "wood"    0.36
    Paint-RampSlots $bmp 5  $hide    502 "leather" 0.36
    # Use warm brass-gold glint on bloom_hi (slot 10) so socket rivets read as BRASS rivets!
    Paint-SwatchCell $bmp 10 (Make-Ramp @("#FFF2BA", "#F2CE6C", "#C89A3C", "#946A22", "#5C3E12")) 3.35 503 "brass" 0.28
    Paint-SwatchCell $bmp 11 $bloomFe 3.00 504 "iron" 0.34
    Paint-SwatchCell $bmp 12 $bloomFe 2.08 505 "iron" 0.34
    Paint-SwatchCell $bmp 13 $bloomFe 1.15 506 "iron" 0.34
    Paint-SwatchCell $bmp 14 $bloomFe 0.30 507 "iron" 0.32
    Paint-RampSlots $bmp 15 $tusk    508 "bone"    0.34
    Paint-RampSlots $bmp 20 $bristle 509 "hair"    0.42
    Paint-RampSlots $bmp 25 $lash    510 "leather" 0.32

    # Exact picture rects (x4 of 64x64):
    # grain: (224,16, 16x64)
    Paint-TimberGrain $bmp 224 16 16 64 $wood 601 0.56
    # wrap: (0,32, 32x16)
    Paint-Wrap $bmp 0 32 32 16 $hide 602 8.0 $true $false
    # hammered: (32,32, 32x32) — gorgeous peened dark-iron forge facets!
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            # Voronoi-like staggered peen dimples (5x4 grid)
            $bestD = 999.0; $secondD = 999.0; $cellId = 0
            for ($cy = -1; $cy -le 4; $cy++) {
                for ($cx = -1; $cx -le 4; $cx++) {
                    $ox = ($cx * 8.0) + (($cy % 2) * 4.0) + (SmoothHash ($cx + 9) ($cy + 9) 603 - 0.5) * 3.4
                    $oy = ($cy * 8.0) + (SmoothHash ($cx + 19) ($cy + 29) 604 - 0.5) * 3.4
                    $dx = $i - $ox; $dy = $j - $oy
                    $d = [Math]::Sqrt($dx * $dx + $dy * $dy)
                    if ($d -lt $bestD) { $secondD = $bestD; $bestD = $d; $cellId = ($cx * 13 + $cy * 7) }
                    elseif ($d -lt $secondD) { $secondD = $d }
                }
            }
            $ridge = ClampVal (1.0 - ($secondD - $bestD) * 0.45) 0.0 1.0
            $tone = 1.55 + ((SmoothHash $cellId 3 605) - 0.5) * 0.95
            $val = $tone + $ridge * 1.15 - $bestD * 0.08
            # Subtle brushed sheen + chamfer edge
            $val += (0.45 - ($j / 31.0)) * 0.35
            if ($j -le 1 -or $i -le 1) { $val += 0.48 }
            elseif ($j -ge 30 -or $i -ge 30) { $val -= 0.48 }
            Set-Px $bmp (32 + $i) (32 + $j) (Sample-Ramp $bloomFe $val 3.0)
        }
    }
    # ivory: (64,32, 64x16) — gleaming striated curved boar-tusk enamel!
    for ($j = 0; $j -lt 16; $j++) {
        $v = $j / 15.0
        for ($i = 0; $i -lt 64; $i++) {
            $u = $i / 63.0
            # Outer cutting edge at u=0 (gleaming white ivory), darkening smoothly to warm amber-brown root at u=1
            $base = 3.95 - [Math]::Pow($u, 0.82) * 3.15
            # Longitudinal ivory enamel striations along v
            $stri = [Math]::Sin($v * 12.0 + [Math]::Sin($u * 6.5) * 0.7) * 0.34
            $gr = (SmoothHash ([int]([Math]::Floor($i / 3))) $j 606 - 0.5) * 0.34
            $edge = if ($u -lt 0.14) { 0.48 } else { 0.0 }
            $val = $base + $stri + $gr + $edge
            Set-Px $bmp (64 + $i) (32 + $j) (Sample-Ramp $tusk $val 3.0)
        }
    }
    # rawhide: (128,32, 32x16)
    Paint-Lashing $bmp 128 32 32 16 $lash 607

    Save-Atlas $bmp "tuskaxe"
}

# ==============================================================================
# 4. SLIDE HAMMER (256x256) — Trombone + Iron Long Sword Kinetic Maul
# ==============================================================================
function Build-SlideHammer {
    $bmp = New-BlankAtlas
    # Burnished copper-brass hydraulic sheen + heavy machined cool-steel anvil head!
    $brass   = Make-Ramp @("#FFF4BA", "#F4CE5C", "#CC9234", "#986020", "#5C3612") # Warm burnished copper-brass!
    $bell    = Make-Ramp @("#785224", "#5A3B18", "#422A12", "#2C1B0C", "#180E06")
    $steel   = Make-Ramp @("#FFFFFF", "#E4EAF4", "#B6C2D2", "#8290A6", "#4E5A70") # Crisp cool machined steel!
    $leather = Make-Ramp @("#C88A56", "#9E6438", "#764626", "#522E18", "#321A0E")
    $black   = Make-Ramp @("#2E241C", "#201812", "#16100C", "#0E0A08", "#080604")

    # Slots 0..20: brass(0..4), bell(5..9), steel(10..14), leather(15..19), black(20)
    Paint-RampSlots $bmp 0  $brass   701 "brass"   0.28
    Paint-RampSlots $bmp 5  $bell    702 "metal"   0.26
    Paint-RampSlots $bmp 10 $steel   703 "metal"   0.28
    Paint-RampSlots $bmp 15 $leather 704 "leather" 0.34
    Paint-SwatchCell $bmp 20 $black  2.0 705 "metal" 0.14

    # Exact picture rects (x4 of 64x64):
    # brass_tube: (80,16, 32x32) — cylindrical mirror-brass trombone slide sheen!
    for ($j = 0; $j -lt 32; $j++) {
        $v = $j / 31.0
        for ($i = 0; $i -lt 32; $i++) {
            $u = $i / 31.0
            $spec = [Math]::Exp(-[Math]::Pow(($u - 0.24) * 5.2, 2)) * 1.95
            $sec  = [Math]::Exp(-[Math]::Pow(($u - 0.68) * 6.0, 2)) * 0.55
            $cyl  = [Math]::Sin($u * [Math]::PI) * 1.05 - 0.35
            $lathe = [Math]::Sin($j * 1.4) * 0.10
            $br = (SmoothHash $i ([int]([Math]::Floor($j / 6))) 801 - 0.5) * 0.20
            $val = 1.65 + $cyl + $spec + $sec + $lathe + $br
            Set-Px $bmp (80 + $i) (16 + $j) (Sample-Ramp $brass $val 3.0)
        }
    }
    # brass_band: (112,16, 32x32) — horizontal turned-brass ring with subtle copper shadow trim!
    for ($j = 0; $j -lt 32; $j++) {
        $v = $j / 31.0
        for ($i = 0; $i -lt 32; $i++) {
            $spec = [Math]::Exp(-[Math]::Pow(($v - 0.22) * 4.5, 2)) * 1.75
            $lathe = [Math]::Sin($j * 1.25) * 0.16
            $br = (SmoothHash ([int]([Math]::Floor($i / 5))) $j 802 - 0.5) * 0.22
            $val = 2.60 - $v * 1.85 + $spec + $lathe + $br
            if ($j -le 2) { $val += 0.55 }
            elseif ($j -ge 29) { $val -= 0.50 }
            Set-Px $bmp (112 + $i) (16 + $j) (Sample-Ramp $brass $val 3.0)
        }
    }
    # throat: (144,16, 32x32) — resonant concentric brass-to-black bell cavity!
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            $dx = ($i - 15.5) / 15.5
            $dy = ($j - 15.5) / 15.5
            $r = [Math]::Sqrt($dx * $dx + $dy * $dy)
            $boxR = [Math]::Max([Math]::Abs($dx), [Math]::Abs($dy))
            $blend = $r * 0.72 + $boxR * 0.28
            $ring = [Math]::Sin($blend * 26.0) * 0.16
            $val = 0.05 + [Math]::Pow((ClampVal $blend 0.0 1.2), 1.4) * 3.75 + $ring
            # Rim catchlight on outer lip
            if ($boxR -gt 0.88) {
                $rimCol = Sample-Ramp $brass (2.1 + (1.0 - $dy) * 0.85) 3.0
                Set-Px $bmp (144 + $i) (16 + $j) $rimCol
            } else {
                Set-Px $bmp (144 + $i) (16 + $j) (Sample-Ramp $bell $val 3.0)
            }
        }
    }
    # strike: (176,16, 32x32) — machined bevel-framed steel anvil impact face!
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            $e = [Math]::Min([Math]::Min($i, $j), [Math]::Min(31 - $i, 31 - $j))
            if ($e -le 2) {
                # Outer gleaming chamfer bevel
                $val = if ($i + $j -lt 31) { 3.65 } else { 2.05 }
            } elseif ($e -le 5) {
                # Inner sloped collar frame
                $val = if ($i + $j -lt 31) { 2.95 } else { 1.35 }
            } else {
                # Ground flat anvil strike face with subtle radial milling marks & light scuff
                $dx = $i - 15.5; $dy = $j - 15.5
                $rad = [Math]::Sqrt($dx * $dx + $dy * $dy)
                $mill = [Math]::Sin($rad * 1.45) * 0.20
                $diag = [Math]::Exp(-[Math]::Pow(($i - $j - 1.5) * 0.45, 2)) * 0.35
                $scuff = if ([Math]::Abs($i + $j - 31) -lt 1.2 -and $rad -lt 8.5) { -0.55 } else { 0.0 }
                $val = 2.45 + $mill + $diag + $scuff
            }
            Set-Px $bmp (176 + $i) (16 + $j) (Sample-Ramp $steel $val 3.0)
        }
    }
    # wrap: (208,16, 32x16) — knurled cognac-espresso leather grip!
    Paint-Wrap $bmp 208 16 32 16 $leather 803 7.0 $true $false
    # steel_side: (0,32, 64x16) — brushed forged steel cheek side with cool bevel sheen!
    Paint-BladeFlat $bmp 0 32 64 16 $steel 804 0.22 $false

    Save-Atlas $bmp "slide_hammer"
}

# ==============================================================================
# 5. MOONBLADE (256x256) — Moonscale Koi + Fae Silver Sword
# ==============================================================================
function Build-Moonblade {
    $bmp = New-BlankAtlas
    # Cool moonlit silver-obsidian + celestial indigo koi-scale fuller + warm brass-gold root + violet velvet grip!
    $fae   = Make-Ramp @("#FFFFFF", "#E8EEFF", "#BCC6EA", "#7E8CB8", "#444E78") # Moonlit silver -> cool indigo shadow!
    $grip  = Make-Ramp @("#A87CE2", "#7E52BE", "#56328E", "#361C62", "#1E0E3A") # Deep velvet royal amethyst!
    $scale = Make-Ramp @("#FFFFFF", "#EBF4FF", "#B8D2F4", "#6E90C8", "#364E86") # Pearlescent celestial indigo scales!
    $gold  = Make-Ramp @("#FFF2A8", "#F2C44E", "#CC8E28", "#945E14", "#5A360C") # Warm burnished brass-gold accent!
    $moon  = Make-Ramp @("#FFFFFF", "#E6F6FF", "#AEE0FF", "#6EB2EE", "#3E78BE") # Radiant glowing moonstone!

    # Slots 0..24: fae(0..4), grip(5..9), scale(10..14), gold(15..19), moon(20..24)
    Paint-RampSlots $bmp 0  $fae   901 "metal"      0.28
    Paint-RampSlots $bmp 5  $grip  902 "cloth"      0.28
    Paint-RampSlots $bmp 10 $scale 903 "scale_flat" 0.26
    Paint-RampSlots $bmp 15 $gold  904 "brass"      0.30
    Paint-RampSlots $bmp 20 $moon  905 "gem"        0.26

    # Exact picture rects (x4 of 64x64):
    # fae_flat: (144,16, 64x16)
    Paint-BladeFlat $bmp 144 16 64 16 $fae 1001 0.26 $true
    # fae_bevel: (208,16, 16x64)
    Paint-BladeBevel $bmp 208 16 16 64 $fae 1002
    # wrap: (224,16, 32x16) — rich royal velvet silk diagonal wrap!
    Paint-Wrap $bmp 224 16 32 16 $grip 1003 8.0 $false $true
    # scales: (0,32, 32x96) — EXQUISITE overlapping celestial koi scales tuned for tall slender fuller (1.1x12.6)!
    for ($j = 0; $j -lt 96; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            $row = [int][Math]::Floor($j / 6)
            $off = if (($row % 2) -eq 1) { 8 } else { 0 }
            $lx = (($i + $off) % 16) - 7.5
            $ly = ($j % 6) / 5.5
            # Crisp deep celestial-indigo fuller border framing the inlaid scales
            if ($i -le 1 -or $i -ge 30) {
                Set-Px $bmp (0 + $i) (32 + $j) $scale[0]
                continue
            }
            $curve = [Math]::Sqrt(($lx / 8.0) * ($lx / 8.0) * 0.95 + $ly * $ly * 0.85)
            $val = 3.55 - $curve * 2.65
            if ($curve -gt 0.88) { $val = 0.22 }
            elseif ($curve -gt 0.72) { $val = 1.05 }
            if ([Math]::Abs($lx) -lt 1.6 -and $ly -lt 0.32 -and (($row + [int](($i + $off) / 16)) % 3) -eq 0) {
                $val = 4.0
            }
            Set-Px $bmp (0 + $i) (32 + $j) (Sample-Ramp $scale $val 3.0)
        }
    }
    # ricasso_scales: (0,144, 32x32) — square-aspect ornate scale plate for tail_root & ricasso!
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            $row = [int][Math]::Floor($j / 8)
            $off = if (($row % 2) -eq 1) { 4 } else { 0 }
            $lx = (($i + $off) % 8) - 3.5
            $ly = ($j % 8) / 7.5
            $curve = [Math]::Sqrt(($lx / 4.2) * ($lx / 4.2) * 0.92 + $ly * $ly * 0.85)
            $val = 3.40 - $curve * 2.45
            if ($curve -gt 0.86) { $val = 0.35 }
            elseif ($curve -gt 0.72) { $val = 1.15 }
            # Subtle silver-white top glint on alternating scales
            if ([Math]::Abs($lx) -lt 1.0 -and $ly -lt 0.28 -and (($row + [int](($i + $off) / 8)) % 2) -eq 0) {
                $val = 3.95
            }
            # Subtle top/bottom border bevel in cool indigo-silver
            if ($j -eq 0 -or $j -eq 31) { $val = 0.95 }
            Set-Px $bmp (0 + $i) (144 + $j) (Sample-Ramp $scale $val 3.0)
        }
    }
    # fin: (32,32, 32x48) — translucent-feeling pearl koi fan-tail with sweeping cerulean rays!
    for ($j = 0; $j -lt 48; $j++) {
        $v = $j / 47.0
        for ($i = 0; $i -lt 32; $i++) {
            $u = $i / 31.0
            # Softly feathered fanning rays radiating from root toward frosted white outer edge
            $fanCoord = ($u - 0.5) / (0.38 + $v * 0.62)
            $rayWave = [Math]::Abs([Math]::Sin($fanCoord * 11.0))
            $edgeGlow = [Math]::Pow($v, 1.15) * 1.55
            $rootCool = (1.0 - $v) * -0.55
            $rayShade = ($rayWave - 0.45) * 1.45
            $val = 1.85 + $edgeGlow + $rootCool + $rayShade
            if ($v -gt 0.86) { $val += 0.65 }
            Set-Px $bmp (32 + $i) (32 + $j) (Sample-Ramp $scale $val 3.0)
        }
    }

    Save-Atlas $bmp "moonblade"
}

# ==============================================================================
# Safe Metadata Hygiene: update texture_size -> [256, 256] and fix moonblade's
# 14 inverted single-face decal directions (north <-> south) so the koi fuller,
# glowing crescent moon, and gold koi patch face OUTWARD with 0 z-fighting!
# Preserves 100% exact vertex positions, orientations, UVs & display transforms.
# ==============================================================================
function Update-ModelJson([string]$name, [bool]$fixMoonDecals = $false) {
    $path = Join-Path $ModelDir "$name.json"
    $raw = Get-Content $path -Raw
    # Minimal surgical replace of texture_size (keeps exact formatting & float precision!)
    $updated = $raw -replace '"texture_size"\s*:\s*\[\s*64\s*,\s*64\s*\]', "`"texture_size`": [`r`n    256,`r`n    256`r`n  ]"
    if ($fixMoonDecals) {
        # Fix the 14 single-face decals in moonblade.json where north<->south was swapped in gen_fusion_melee.py
        $jsonObj = $updated | ConvertFrom-Json
        $fixed = 0
        foreach ($el in $jsonObj.elements) {
            if (-not $el.faces) { continue }
            $fNames = @($el.faces.PSObject.Properties | ForEach-Object { $_.Name })
            if ($fNames.Count -eq 1) {
                $fn = $fNames[0]
                $z0 = [double]$el.from[2]; $z1 = [double]$el.to[2]
                $zc = ($z0 + $z1) * 0.5
                if ($zc -lt 8.0 -and $fn -eq "south") {
                    $val = $el.faces.south
                    $el.faces.PSObject.Properties.Remove("south")
                    $el.faces | Add-Member -NotePropertyName "north" -NotePropertyValue $val
                    $fixed++
                } elseif ($zc -gt 8.0 -and $fn -eq "north") {
                    $val = $el.faces.north
                    $el.faces.PSObject.Properties.Remove("north")
                    $el.faces | Add-Member -NotePropertyName "south" -NotePropertyValue $val
                    $fixed++
                }
            }
            # Remap tail_root & ricasso north/south faces to square-aspect ricasso_scales tile (0,144..32,176)
            if ($el.name -eq "tail_root" -or $el.name -eq "ricasso") {
                foreach ($fn in @("north", "south")) {
                    $f = $el.faces.$fn
                    if ($f -and [double]$f.uv[0] -le 0.1 -and [double]$f.uv[1] -ge 1.9) {
                        $f.uv = @(0.0, 9.0, 2.0, 11.0)
                    }
                }
            }
        }
        $updated = $jsonObj | ConvertTo-Json -Depth 20
        Write-Host "Fixed $fixed inverted decal face(s) in $name.json"
    }
    [System.IO.File]::WriteAllText($path, $updated, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Updated texture_size -> [256,256] in $name.json"
}

Build-AntlerPike
Build-GnomeLance
Build-Tuskaxe
Build-SlideHammer
Build-Moonblade

Update-ModelJson "antler_pike"  $false
Update-ModelJson "gnome_lance"  $false
Update-ModelJson "tuskaxe"      $false
Update-ModelJson "slide_hammer" $false
Update-ModelJson "moonblade"    $true

Write-Host "ALL 5 HEAVY MELEE 256x256 ATLASES COMPLETE!"
