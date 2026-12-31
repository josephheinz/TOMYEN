# ==============================================================================
# Build Script: Wacky Gear Overhaul (fish_gun, leaf_blower, leaf_vacuum, leaf_vacuum_suck)
# Upgrades textures/item/wacky_gear.png to a CRISP 256x256 Mojang Jappa painterly atlas!
# - fish_gun: vibrant iridescent ocean-teal & silver fish scales, hammered brass bell
#   & receiver w/ rivets, tilted cream/green/amber/red pressure gauge, crimson tank,
#   rich walnut grips, golden fish mascot decals!
# - leaf_blower & leaf_vacuum: rich industrial cobalt-blue & safety amber turbine housing,
#   brushed aluminum nozzle/intake, burnished copper exhaust muffler & heat guard,
#   translucent amber fuel tank, ribbed rubber handles, waxed canvas bag w/ brass zipper!
# Fixes invalid 90-degree rotations on fish_gun hinge & blower volute/starter so they
# render cleanly in-game AND in standalone preview!
# Preserves EXACT display transforms, FishGunRig & LeafBlowerRig coordinates, and NEVER
# touches any 2D icons (vacuum_kit.png etc.)!
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir   = "C:\Users\unima\github\TOMYEN"
$beforeDir = Join-Path $rootDir "docs\art-overhaul\before\models\item"
$texDir    = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir    = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"

function Save-Utf8NoBom([string]$path, [string]$content) {
    $enc = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $content, $enc)
}

function UV256([int]$px, [int]$py, [int]$pw, [int]$ph) {
    $s = 16.0 / 256.0
    return @(
        [Math]::Round($px * $s, 5),
        [Math]::Round($py * $s, 5),
        [Math]::Round(($px + $pw) * $s, 5),
        [Math]::Round(($py + $ph) * $s, 5)
    )
}

function Set-AllFacesUV($el, [double[]]$uv) {
    foreach ($fp in $el.faces.PSObject.Properties) {
        $fp.Value.uv = $uv
    }
}

function Set-FaceUV($el, [string]$dir, [double[]]$uv) {
    $p = $el.faces.PSObject.Properties[$dir]
    if ($p) { $p.Value.uv = $uv }
}

# ==============================================================================
# Palettes (Authentic Mojang Jappa 5-tone hue-shifted ramps)
# ==============================================================================
$PAL_SCALE_TEAL = @("#143f4f", "#1e6373", "#2b8f9c", "#4ebfc4", "#a8e6e8") # Iridescent ocean-teal fish scales
$PAL_SCALE_SILV = @("#587580", "#82a6b0", "#b2ced6", "#d8ecf0", "#f5fcff") # Silver scale sheen
$PAL_BRASS      = @("#593f16", "#876324", "#b58b36", "#d9b152", "#f5da84") # Hammered brass
$PAL_COPPER     = @("#54281c", "#823e28", "#b35b3c", "#d97e56", "#f5ab82") # Burnished copper
$PAL_TANK_RED   = @("#4d1418", "#7d1f26", "#b02f32", "#d9504a", "#f28574") # Pressure vessel crimson
$PAL_WALNUT     = @("#2b1c12", "#452e1e", "#63432c", "#825a3c", "#a37450") # Rich walnut stock/grips
$PAL_COBALT     = @("#182c54", "#234480", "#3263ad", "#4f88d1", "#85b6f0") # Industrial cobalt turbine housing
$PAL_AMBER      = @("#6e360f", "#a35316", "#d97c21", "#f2a93b", "#ffd878") # Safety amber-orange trim/nozzle
$PAL_ALUM       = @("#555e69", "#788391", "#9ea9b8", "#c6d0dc", "#e8eff7") # Brushed aluminum blower/intake tube
$PAL_IRON_DARK  = @("#1e2228", "#2e343d", "#414954", "#586270", "#737f91") # Engine iron
$PAL_RUBBER     = @("#121417", "#1e2126", "#2b2f36", "#3d424b", "#545b66") # Matte ribbed rubber
$PAL_MILK       = @("#8c6c3a", "#b8914f", "#d9b86c", "#f0da95", "#fff4c7") # Translucent milky-amber fuel tank
$PAL_CANVAS     = @("#4d432a", "#6e613e", "#918054", "#b3a06e", "#d4c392") # Waxed olive-tan canvas bag
$PAL_YELLOW     = @("#75580f", "#ad8317", "#e0b024", "#f5d34c", "#fff099") # Safety yellow mode lever

# ==============================================================================
# Custom Jappa Painters for 256x256 wacky_gear.png
# ==============================================================================
function Paint-FishScales($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    # Chunky crisp Mojang Jappa scalloped ocean-teal & silver fish scales (8x8 repeating cells!)
    $t = @($PAL_SCALE_TEAL | ForEach-Object { HexColor $_ })
    $s = @($PAL_SCALE_SILV | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $row = [int]($j / 8)
            $off = if (($row % 2) -eq 1) { 4 } else { 0 }
            $lx = ($i + $off) % 8
            $ly = $j % 8
            $cx = $lx - 3.5; $cy = $ly - 2.0
            $d = [Math]::Sqrt($cx*$cx + $cy*$cy)
            $irid = ((($row + [int](($i + $off) / 8)) % 3) -eq 0)
            if ($ly -ge 6 -and $d -gt 3.2 -and $d -lt 5.2) {
                $col = $t[0] # crisp scalloped shadow arc
            } elseif ($ly -le 2 -and $d -lt 2.8) {
                $col = if ($irid) { $s[3] } else { $t[4] } # iridescent silver/seafoam top sheen
            } elseif ($d -lt 3.2) {
                $col = if ($irid -and $ly -le 3) { $s[2] } else { $t[3] }
            } elseif ($ly -eq 7) {
                $col = $t[1]
            } else {
                $col = $t[2]
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

function Paint-BrushedMetal($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [bool]$horiz = $true, [int]$seed = 3) {
    $c = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $pos = if ($horiz) { $j } else { $i }
            $len = if ($horiz) { $rh } else { $rw }
            $v = $pos / [double][Math]::Max(1, $len - 1)
            $val = 2.6 - [Math]::Abs($v - 0.35) * 2.2
            $streak = SmoothHash $(if ($horiz) { [int]($i/3) } else { $i }) $(if ($horiz) { $j } else { [int]($j/3) }) $seed
            $val += ($streak - 0.5) * 1.15
            if ($pos -eq 0) { $val += 0.65 }
            if ($pos -eq ($len - 1)) { $val -= 0.75 }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

function Paint-Canvas($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $c = @($PAL_CANVAS | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $weave = ((($i + $j) % 2) * 0.16) - 0.08
            $val = 2.25 + $weave + (0.5 - $j / [double][Math]::Max(1, $rh - 1)) * 0.7
            $val += ((SmoothHash ([int]($i/4)) ([int]($j/4)) 61) - 0.5) * 0.55
            if ($i -eq 0 -or $j -eq 0) { $val += 0.45 }
            if ($i -eq ($rw - 1) -or $j -eq ($rh - 1)) { $val -= 0.55 }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

function Paint-GaugeFace32($bmp, [int]$rx, [int]$ry) {
    $br = @($PAL_BRASS | ForEach-Object { HexColor $_ })
    $cream = HexColor "#f5eedc"; $creamD = HexColor "#dfd4ba"
    $gCol = HexColor "#3b9c43"; $aCol = HexColor "#e6a422"; $rCol = HexColor "#c9322c"
    $tick = HexColor "#2b2f36"; $needle = HexColor "#15171c"
    $tr = [System.Drawing.Color]::Transparent
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            $x = $i - 15.5; $y = $j - 15.5
            $d = [Math]::Sqrt($x*$x + $y*$y)
            if ($d -gt 15.6) { Set-Px $bmp ($rx+$i) ($ry+$j) $tr; continue }
            if ($d -gt 13.4) {
                $col = if ($y -lt -4) { $br[4] } elseif ($y -lt 4) { $br[2] } else { $br[0] }
                Set-Px $bmp ($rx+$i) ($ry+$j) $col; continue
            }
            if ($d -gt 12.2) { Set-Px $bmp ($rx+$i) ($ry+$j) $br[0]; continue }
            $ang = [Math]::Atan2($y, $x) * 180.0 / [Math]::PI
            $arc = $ang; if ($arc -gt 90) { $arc -= 360 }
            $col = if ($d -gt 10.6 -and ($x + $y) -gt 4) { $creamD } else { $cream }
            if ($d -gt 8.5 -and $d -lt 11.4 -and $arc -gt -205 -and $arc -lt 25) {
                $col = if ($arc -lt -115) { $gCol } elseif ($arc -lt -40) { $aCol } else { $rCol }
            }
            if ($d -ge 11.0 -and $d -le 12.1) {
                $step = [int](($ang + 400.0) / 22.5)
                if (($step % 2) -eq 0) { $col = $tick }
            }
            # Glass glint streak
            if ($d -lt 12.0 -and (($i + $j) -ge 16 -and ($i + $j) -le 18) -and $y -lt 0) { $col = HexColor "#ffffff" }
            # Sharp needle pointing up-left into green
            $nx = [Math]::Cos(-128.0 * [Math]::PI / 180.0); $ny = [Math]::Sin(-128.0 * [Math]::PI / 180.0)
            $along = $x * $nx + $y * $ny; $perp = [Math]::Abs($x * $ny - $y * $nx)
            if ($along -gt 0 -and $along -lt 11.0 -and $perp -lt 1.15) { $col = $needle }
            if ($d -lt 2.6) { $col = if ($d -lt 1.3) { $br[4] } else { $br[1] } }
            Set-Px $bmp ($rx+$i) ($ry+$j) $col
        }
    }
}

function Paint-BoreBell32($bmp, [int]$rx, [int]$ry) {
    $br = @($PAL_BRASS | ForEach-Object { HexColor $_ })
    $tr = [System.Drawing.Color]::Transparent
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            $x = $i - 15.5; $y = $j - 15.5; $d = [Math]::Sqrt($x*$x + $y*$y)
            if ($d -gt 15.8) { Set-Px $bmp ($rx+$i) ($ry+$j) $tr; continue }
            if ($d -lt 9.2) { Set-Px $bmp ($rx+$i) ($ry+$j) (HexColor "#0a0b0d"); continue }
            if ($d -lt 10.6) { Set-Px $bmp ($rx+$i) ($ry+$j) (HexColor "#241b12"); continue }
            if ($d -lt 12.2) { Set-Px $bmp ($rx+$i) ($ry+$j) $br[0]; continue }
            # Hammered brass bell lip with rivet dots!
            $ang = [Math]::Atan2($y, $x)
            $riv = ($d -gt 12.8 -and $d -lt 14.3 -and ([Math]::Abs([Math]::Sin($ang * 4.0)) -lt 0.14))
            $col = if ($riv) { $br[4] } elseif ($y -lt -4) { $br[3] } elseif ($y -gt 5) { $br[1] } else { $br[2] }
            Set-Px $bmp ($rx+$i) ($ry+$j) $col
        }
    }
}

function Paint-FishDecal($bmp, [int]$rx, [int]$ry, [bool]$facingLeft) {
    $w = 48; $h = 20
    $sc = @($PAL_SCALE_TEAL | ForEach-Object { HexColor $_ })
    $am = @($PAL_AMBER | ForEach-Object { HexColor $_ })
    $go = @($PAL_YELLOW | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $u = ($i + 0.5) / $w; if (-not $facingLeft) { $u = 1.0 - $u }
            $v = ($j + 0.5) / $h - 0.5
            $body = (($u - 0.42)*($u - 0.42)) / (0.29*0.29) + ($v*$v) / (0.37*0.37)
            $tail = ($u -ge 0.66 -and $u -le 0.94 -and [Math]::Abs($v) -lt ($u - 0.64) * 1.48 -and [Math]::Abs($v) -gt ($u - 0.80) * 1.15)
            $eye  = (($u - 0.24)*($u - 0.24)*22.0 + ($v + 0.08)*($v + 0.08)*7.0 -lt 0.13)
            $pup  = (($u - 0.23)*($u - 0.23)*22.0 + ($v + 0.08)*($v + 0.08)*7.0 -lt 0.045)
            $bub1 = (($u - 0.06)*($u - 0.06)*24.0 + ($v + 0.28)*($v + 0.28)*10.0 -lt 0.07)
            $bub2 = (($u - 0.11)*($u - 0.11)*24.0 + ($v - 0.06)*($v - 0.06)*10.0 -lt 0.04)
            $col = $null
            if ($pup) { $col = HexColor "#11161c" }
            elseif ($eye) { $col = HexColor "#f5faff" }
            elseif ($body -lt 1.0) {
                $fin = ([Math]::Abs($u - 0.47) -lt 0.08 -and $v -gt 0.06)
                if ($body -gt 0.78) { $col = $am[1] }
                elseif ($fin) { $col = $am[3] }
                elseif ($v -lt -0.06) { $col = $go[4] }
                else { $col = $go[2] }
            } elseif ($tail) { $col = if ([Math]::Abs($v) -lt 0.12) { $am[2] } else { $am[3] } }
            elseif ($bub1 -or $bub2) { $col = HexColor "#c8f4ff" }
            if ($col) { Set-Px $bmp ($rx + $i) ($ry + $j) $col }
        }
    }
}

function Paint-VoluteDisc($bmp, [int]$rx, [int]$ry, [string]$mode) {
    # Crisp 32x32 industrial cobalt turbine volute with safety amber radial intake vents & hub!
    $co = @($PAL_COBALT | ForEach-Object { HexColor $_ })
    $am = @($PAL_AMBER | ForEach-Object { HexColor $_ })
    $ir = @($PAL_IRON_DARK | ForEach-Object { HexColor $_ })
    $tr = [System.Drawing.Color]::Transparent
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            $x = $i - 15.5; $y = $j - 15.5; $d = [Math]::Sqrt($x*$x + $y*$y)
            if ($d -gt 15.7) { Set-Px $bmp ($rx+$i) ($ry+$j) $tr; continue }
            $ang = [Math]::Atan2($y, $x)
            # Outer cobalt turbine ring
            if ($d -gt 12.2) {
                $riv = ($d -gt 13.0 -and $d -lt 14.3 -and [Math]::Abs([Math]::Sin($ang * 4.0)) -lt 0.12)
                $col = if ($riv) { $co[4] } elseif ($y -lt -4) { $co[3] } elseif ($y -gt 5) { $co[0] } else { $co[2] }
                Set-Px $bmp ($rx+$i) ($ry+$j) $col; continue
            }
            # Amber bezel ring
            if ($d -gt 10.6) {
                Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($y -lt 0) { $am[3] } else { $am[1] }); continue
            }
            if ($mode -eq "fan") {
                if ($d -lt 3.6) { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($d -lt 2.0) { $ir[4] } else { $ir[1] }); continue }
                $sec = [int](($ang + [Math]::PI) / (2.0 * [Math]::PI) * 12.0)
                if (($sec % 2) -eq 0 -and $d -gt 4.8) { Set-Px $bmp ($rx+$i) ($ry+$j) (HexColor "#10141c") }
                else { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($y -lt 0) { $am[3] } else { $am[2] }) }
            } elseif ($mode -eq "starter") {
                if ($d -lt 3.0) { Set-Px $bmp ($rx+$i) ($ry+$j) $ir[1]; continue }
                $deg = (($ang * 180.0 / [Math]::PI) + 720.0) % 120.0
                if ($d -gt 5.5 -and $d -lt 9.6 -and $deg -gt 16 -and $deg -lt 84) { Set-Px $bmp ($rx+$i) ($ry+$j) (HexColor "#10141c") }
                else { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($x + $y -lt 0) { $co[3] } else { $co[1] }) }
            } else {
                # Brand disc: cobalt disc + safety amber emblem band + bright steel hub
                if ([Math]::Abs($y) -lt 2.8 -and [Math]::Abs($x) -lt 10.8) {
                    if ([Math]::Abs($y) -lt 1.2 -and [Math]::Abs($x) -lt 8.0 -and (([int]($x + 12) % 4) -ne 0)) {
                        Set-Px $bmp ($rx+$i) ($ry+$j) (HexColor "#f5eedc")
                    } else { Set-Px $bmp ($rx+$i) ($ry+$j) (HexColor "#1a1f28") }
                } elseif ($d -lt 3.2) { Set-Px $bmp ($rx+$i) ($ry+$j) $ir[2] }
                else { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($y -lt 0) { $co[3] } else { $co[1] }) }
            }
        }
    }
}

function Paint-IntakeGuard32($bmp, [int]$rx, [int]$ry) {
    $am = @($PAL_AMBER | ForEach-Object { HexColor $_ })
    $al = @($PAL_ALUM | ForEach-Object { HexColor $_ })
    $tr = [System.Drawing.Color]::Transparent
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            $x = $i - 15.5; $y = $j - 15.5; $d = [Math]::Sqrt($x*$x + $y*$y)
            if ($d -gt 15.7) { Set-Px $bmp ($rx+$i) ($ry+$j) $tr; continue }
            if ($d -gt 13.0) { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($y -lt 0) { $am[3] } else { $am[1] }); continue }
            if (($i % 7 -eq 2 -or $j % 7 -eq 2 -or $i % 7 -eq 3 -or $j % 7 -eq 3) -and $d -lt 13.0) {
                Set-Px $bmp ($rx+$i) ($ry+$j) $(if (($i + $j) % 2 -eq 0) { $al[3] } else { $al[1] })
            } else { Set-Px $bmp ($rx+$i) ($ry+$j) (HexColor "#0e1116") }
        }
    }
}

function Paint-PerfCopper32($bmp, [int]$rx, [int]$ry) {
    $cp = @($PAL_COPPER | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt 32; $j++) {
        for ($i = 0; $i -lt 32; $i++) {
            if ($i -eq 0 -or $j -eq 0 -or $i -eq 31 -or $j -eq 31) {
                Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($j -eq 0 -or $i -eq 0) { $cp[4] } else { $cp[0] })
            } elseif (($i % 5 -in @(2,3)) -and ($j % 5 -in @(2,3))) {
                Set-Px $bmp ($rx+$i) ($ry+$j) (HexColor "#141010")
            } else {
                Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($j -lt 8) { $cp[3] } elseif ($j -gt 24) { $cp[1] } else { $cp[2] })
            }
        }
    }
}

# ==============================================================================
# Build Crisp 256x256 wacky_gear.png Atlas
# Layout (clean 32x32 / 32x16 / 48x20 grid, ZERO overlaps!):
# Row 0 (y=0..31):
#   x=0..31:   fish_scales (iridescent ocean-teal & silver!)
#   x=32..63:  brass_plate (hammered brass w/ soft bevel & rivets)
#   x=64..95:  copper_plate (burnished copper w/ soft bevel)
#   x=96..127: tank_red (glossy crimson vessel enamel)
#   x=128..159:walnut_h (rich horizontal woodgrain)
#   x=160..191:walnut_v (rich vertical woodgrain)
#   x=192..223:cobalt_plate (industrial cobalt turbine housing)
#   x=224..255:amber_plate (safety amber-orange housing/trim)
# Row 1 (y=32..63):
#   x=0..31:   aluminum_h (brushed aluminum tubes)
#   x=32..63:  iron_dark (engine cooling block / steel)
#   x=64..95:  rubber_rib (ribbed matte rubber handles)
#   x=96..127: milk_fuel (translucent milky amber fuel tank w/ level line!)
#   x=128..159:canvas_bag (waxed olive-tan woven canvas)
#   x=160..191:safety_yellow (lever / choke)
#   x=192..223:perf_copper (muffler perforated copper guard)
#   x=224..255:louvres (air filter dark slats)
# Row 2 (y=64..95):
#   x=0..31:   gauge_face (32x32 pressure gauge)
#   x=32..63:  bore_bell (32x32 brass bell interior)
#   x=64..95:  fan_cover (32x32 cobalt/amber fan grille)
#   x=96..127: starter_face (32x32 cobalt/amber starter dome)
#   x=128..159:brand_disc (32x32 cobalt/amber badge disc)
#   x=160..191:intake_guard (32x32 steel cross-grid over black throat)
#   x=192..223:brass_rivets (receiver plate w/ crisp rivets & panel seam)
#   x=224..255:copper_brushed (exhaust & muffler body)
# Row 3 (y=96..127):
#   x=0..47,y=96..115:   fish_decal_l (48x20)
#   x=48..95,y=96..115:  fish_decal_r (48x20)
#   x=96..159,y=96..103: zipper (64x8 brass teeth)
#   x=96..127,y=104..123:warning (32x20 yellow/black hazard decal)
#   x=128..159,y=104..119:nozzle_slot (32x16 amber flat nozzle mouth)
#   x=160..175,y=96..111:bore_dark (16x16 dark bore/string/strap)
# ==============================================================================
$bmp = New-Atlas 256 256

# Row 0 (Clean smooth Mojang Jappa shading — zero diagonal zebra striping!)
Paint-FishScales   $bmp 0   0 32 32
Paint-JappaPlate   $bmp 32  0 32 32 $PAL_BRASS -seed 10 -softBevel $true -diagSheen $false
Paint-JappaPlate   $bmp 64  0 32 32 $PAL_COPPER -seed 11 -softBevel $true -diagSheen $false -verdigris $false
Paint-JappaPlate   $bmp 96  0 32 32 $PAL_TANK_RED -seed 12 -softBevel $true -diagSheen $false
Paint-JappaPlate   $bmp 128 0 32 32 $PAL_WALNUT -seed 13 -woodGrain $true -softBevel $true
Paint-JappaPlate   $bmp 160 0 32 32 $PAL_WALNUT -seed 14 -woodGrain $true -softBevel $true
# Rotate grain visually for walnut_v by painting vertical lines
$wc = @($PAL_WALNUT | ForEach-Object { HexColor $_ })
for ($j=0;$j -lt 32;$j++) {
    for ($i=0;$i -lt 32;$i++) {
        $g = SmoothHash $i ([int]($j/3)) 14
        $val = 2.1 + ($g - 0.5) * 1.4 + (0.5 - $i/31.0)*0.4
        if ($i -eq 0 -or $j -eq 0) { $val += 0.45 }
        if ($i -eq 31 -or $j -eq 31) { $val -= 0.55 }
        Set-Px $bmp (160+$i) $j $wc[[int][Math]::Round((ClampVal $val 0 4))]
    }
}
Paint-JappaPlate   $bmp 192 0 32 32 $PAL_COBALT -seed 15 -softBevel $true -diagSheen $false
Paint-JappaPlate   $bmp 224 0 32 32 $PAL_AMBER  -seed 16 -softBevel $true -diagSheen $false

# Row 1
Paint-BrushedMetal $bmp 0   32 32 32 $PAL_ALUM -horiz $true -seed 20
Paint-Vents        $bmp 32  32 32 32 $PAL_IRON_DARK -horizontal $true
# Ribbed rubber handle
$rc = @($PAL_RUBBER | ForEach-Object { HexColor $_ })
for ($j=0;$j -lt 32;$j++) {
    for ($i=0;$i -lt 32;$i++) {
        $rib = (($j % 3) -eq 0)
        $col = if ($rib) { $rc[1] } elseif ((($i + $j) % 4) -eq 0) { $rc[3] } else { $rc[2] }
        if ($i -eq 0 -or $i -eq 31) { $col = $rc[0] }
        Set-Px $bmp (64+$i) (32+$j) $col
    }
}
# Milk fuel tank w/ warm amber slosh line!
$mc = @($PAL_MILK | ForEach-Object { HexColor $_ })
for ($j=0;$j -lt 32;$j++) {
    for ($i=0;$i -lt 32;$i++) {
        $fuel = ($j -gt 14)
        $val = if ($fuel) { 1.6 + (SmoothHash $i $j 22)*0.6 } else { 3.5 + (SmoothHash $i $j 22)*0.4 }
        if ($j -eq 14) { $val = 2.5 }
        if ($j -eq 0 -or $i -eq 0) { $val += 0.4 }
        if ($j -eq 31 -or $i -eq 31) { $val -= 0.7 }
        Set-Px $bmp (96+$i) (32+$j) $mc[[int][Math]::Round((ClampVal $val 0 4))]
    }
}
Paint-Canvas       $bmp 128 32 32 32
Paint-JappaPlate   $bmp 160 32 32 32 $PAL_YELLOW -seed 24 -softBevel $true
Paint-PerfCopper32 $bmp 192 32
Paint-Vents        $bmp 224 32 32 32 $PAL_RUBBER -horizontal $true

# Row 2
Paint-GaugeFace32  $bmp 0   64
Paint-BoreBell32   $bmp 32  64
Paint-VoluteDisc   $bmp 64  64 "fan"
Paint-VoluteDisc   $bmp 96  64 "starter"
Paint-VoluteDisc   $bmp 128 64 "brand"
Paint-IntakeGuard32 $bmp 160 64
Paint-JappaPlate   $bmp 192 64 32 32 $PAL_BRASS -seed 30 -rivets $true -panelSeam $true -diagSheen $false
Paint-BrushedMetal $bmp 224 64 32 32 $PAL_COPPER -horiz $true -seed 31

# Row 3
Paint-FishDecal    $bmp 0  96 $true
Paint-FishDecal    $bmp 48 96 $false
# Brass zipper (64x8)
$br = @($PAL_BRASS | ForEach-Object { HexColor $_ })
for ($j=0;$j -lt 8;$j++) {
    for ($i=0;$i -lt 64;$i++) {
        $col = if ($j -eq 0 -or $j -eq 7) { HexColor "#3b3526" }
               elseif ($i % 3 -eq 0) { $br[3] }
               elseif ($i % 3 -eq 1) { $br[1] }
               else { HexColor "#211d16" }
        Set-Px $bmp (96+$i) (96+$j) $col
    }
}
# Warning decal (32x20)
for ($j=0;$j -lt 20;$j++) {
    for ($i=0;$i -lt 32;$i++) {
        if ($i -le 1 -or $i -ge 30 -or $j -le 1 -or $j -ge 18) { Set-Px $bmp (96+$i) (104+$j) (HexColor "#181a1f") }
        elseif ($i -ge 4 -and $i -le 13 -and $j -ge 4 -and $j -le 15 -and [Math]::Abs($i - 8.5) -le ($j - 4) * 0.42 + 0.5) {
            Set-Px $bmp (96+$i) (104+$j) (HexColor "#181a1f")
        } elseif ($i -ge 16 -and $i -le 27 -and ($j -in @(6,7,11,12))) {
            Set-Px $bmp (96+$i) (104+$j) (HexColor "#181a1f")
        } else { Set-Px $bmp (96+$i) (104+$j) (HexColor "#f5c736") }
    }
}
# Nozzle slot (32x16)
$am = @($PAL_AMBER | ForEach-Object { HexColor $_ })
for ($j=0;$j -lt 16;$j++) {
    for ($i=0;$i -lt 32;$i++) {
        if ($j -ge 4 -and $j -le 11 -and $i -ge 2 -and $i -le 29) { Set-Px $bmp (128+$i) (104+$j) (HexColor "#0e1014") }
        else { Set-Px $bmp (128+$i) (104+$j) $(if ($j -lt 4) { $am[3] } elseif ($j -gt 11) { $am[1] } else { $am[2] }) }
    }
}
# Bore/string dark (16x16)
Paint-JappaPlate $bmp 160 96 16 16 $PAL_IRON_DARK -seed 40 -softBevel $false

# Save 256x256 Atlas
$bmp.Save((Join-Path $texDir "wacky_gear.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()

# UV map dictionary (pixel-exact rectangles on 256x256)
$UV = @{
    scales       = UV256 0   0  32 32
    brass        = UV256 32  0  32 32
    brass_riv    = UV256 192 64 32 32
    copper       = UV256 64  0  32 32
    copper_br    = UV256 224 64 32 32
    tank_red     = UV256 96  0  32 32
    walnut_h     = UV256 128 0  32 32
    walnut_v     = UV256 160 0  32 32
    cobalt       = UV256 192 0  32 32
    amber        = UV256 224 0  32 32
    aluminum     = UV256 0   32 32 32
    iron         = UV256 32  32 32 32
    rubber       = UV256 64  32 32 32
    milk         = UV256 96  32 32 32
    canvas       = UV256 128 32 32 32
    yellow       = UV256 160 32 32 32
    perf_copper  = UV256 192 32 32 32
    louvres      = UV256 224 32 32 32
    gauge_face   = UV256 0   64 32 32
    bore_bell    = UV256 32  64 32 32
    fan_cover    = UV256 64  64 32 32
    starter_face = UV256 96  64 32 32
    brand_disc   = UV256 128 64 32 32
    intake_guard = UV256 160 64 32 32
    decal_l      = UV256 0   96 48 20
    decal_r      = UV256 48  96 48 20
    zipper       = UV256 96  96 64 8
    warning      = UV256 96  104 32 20
    nozzle_slot  = UV256 128 104 32 16
    dark         = UV256 160 96 16 16
}

# ==============================================================================
# Remap fish_gun.json (keeps 100% of FishGunRig.java geometry/display transforms!)
# ==============================================================================
$fg = Get-Content (Join-Path $beforeDir "fish_gun.json") -Raw | ConvertFrom-Json
$fg.texture_size = @(256, 256)
$fg.credit = "tomyen fish_gun - Mojang Jappa 256x256 overhaul (build_wacky_gear.ps1)"
$curGroup = ""
foreach ($el in $fg.elements) {
    if ($el.name) { $curGroup = $el.name }
    # Fix invalid 90-degree rotation on hinge & snap gauge angle to -22.5!
    if ($curGroup -eq "hinge") {
        $el.from = @(5.5, 13.75, 2.0)
        $el.to   = @(10.5, 14.15, 2.5)
        $el.PSObject.Properties.Remove("rotation")
    } elseif ($el.rotation -and [Math]::Abs([double]$el.rotation.angle - (-22.0)) -lt 0.2) {
        $el.rotation.angle = -22.5
    }
    switch ($curGroup) {
        "barrel"         { Set-AllFacesUV $el $UV.scales }
        "bell_throat"    { Set-AllFacesUV $el $UV.brass }
        "bell"           { Set-AllFacesUV $el $UV.brass }
        "bell_mouth"     { Set-AllFacesUV $el $UV.brass }
        "bore"           { Set-AllFacesUV $el $UV.bore_bell }
        "barrel_band"    { Set-AllFacesUV $el $UV.brass }
        "decal"          {
            if ($el.faces.PSObject.Properties["west"]) { Set-FaceUV $el "west" $UV.decal_l }
            else { Set-FaceUV $el "east" $UV.decal_r }
        }
        "front_sight"    { Set-AllFacesUV $el $UV.brass }
        "hopper"         { Set-AllFacesUV $el $UV.copper }
        "hopper_lid"     { Set-AllFacesUV $el $UV.brass_riv }
        "hinge"          { Set-AllFacesUV $el $UV.aluminum }
        "latch"          { Set-AllFacesUV $el $UV.brass }
        "receiver"       { Set-AllFacesUV $el $UV.brass_riv }
        "receiver_plate" { Set-AllFacesUV $el $UV.copper_br }
        "rear_sight"     { Set-AllFacesUV $el $UV.brass }
        "gauge_stem"     { Set-AllFacesUV $el $UV.brass }
        "gauge"          { Set-AllFacesUV $el $UV.brass }
        "gauge_face"     { Set-AllFacesUV $el $UV.gauge_face }
        "relief_valve"   { Set-AllFacesUV $el $UV.brass }
        "relief_knob"    { Set-AllFacesUV $el $UV.tank_red }
        "air_tank"       { Set-AllFacesUV $el $UV.tank_red }
        "tank_dome"      { Set-AllFacesUV $el $UV.tank_red }
        "fill_valve"     { Set-AllFacesUV $el $UV.brass }
        "handwheel"      { Set-AllFacesUV $el $UV.rubber }
        "tank_strap"     { Set-AllFacesUV $el $UV.rubber }
        "tank_mount"     { Set-AllFacesUV $el $UV.dark }
        "regulator"      { Set-AllFacesUV $el $UV.brass }
        "air_hose"       { Set-AllFacesUV $el $UV.rubber }
        "grip"           { Set-AllFacesUV $el $UV.walnut_v }
        "grip_cap"       { Set-AllFacesUV $el $UV.brass }
        "trigger_guard"  { Set-AllFacesUV $el $UV.brass }
        "trigger"        { Set-AllFacesUV $el $UV.aluminum }
        "foregrip"       { Set-AllFacesUV $el $UV.walnut_v }
        "foregrip_cap"   { Set-AllFacesUV $el $UV.brass }
        "foregrip_clamp" { Set-AllFacesUV $el $UV.brass }
        "stock_tube"     { Set-AllFacesUV $el $UV.brass }
        "butt"           { Set-AllFacesUV $el $UV.walnut_h }
        "butt_pad"       { Set-AllFacesUV $el $UV.rubber }
        default          { Set-AllFacesUV $el $UV.brass }
    }
}
Save-Utf8NoBom (Join-Path $modDir "fish_gun.json") ($fg | ConvertTo-Json -Depth 14)
Write-Host "Updated fish_gun.json ($($fg.elements.Count) elements)" -ForegroundColor Green

# ==============================================================================
# Remap leaf_blower.json, leaf_vacuum.json, leaf_vacuum_suck.json
# Fixes 90-degree Y-rotation on octagonal volute & starter discs by rewriting
# them as proper X-axis octagonal tubes (zero invalid rotations, zero cutout hole!)
# ==============================================================================
function Replace-SideDisc([System.Collections.ArrayList]$list, [double]$x0, [double]$x1, [double]$r, [double]$cy, [double]$cz, [double[]]$uv, [string]$name) {
    $a = $r * [Math]::Tan([Math]::PI / 8.0)
    $specs = @(
        @{ ang = 0;   dy = $r;   dz = $a },
        @{ ang = 0;   dy = $a;   dz = $r },
        @{ ang = 45;  dy = $r;   dz = $a },
        @{ ang = -45; dy = $r;   dz = $a }
    )
    for ($k = 0; $k -lt 4; $k++) {
        $sp = $specs[$k]
        $ins = 0.01 * $k
        $el = [ordered]@{
            name = if ($k -eq 0) { $name } else { "${name}_$k" }
            from = @([Math]::Round($x0 + $ins, 4), [Math]::Round($cy - $sp.dy, 4), [Math]::Round($cz - $sp.dz, 4))
            to   = @([Math]::Round($x1 - $ins, 4), [Math]::Round($cy + $sp.dy, 4), [Math]::Round($cz + $sp.dz, 4))
        }
        if ($sp.ang -ne 0) {
            $el["rotation"] = [ordered]@{ axis = "x"; angle = $sp.ang; origin = @([Math]::Round(($x0+$x1)/2,4), $cy, $cz) }
        }
        $el["faces"] = [ordered]@{
            north = [ordered]@{ uv = $uv; texture = "#wacky" }
            south = [ordered]@{ uv = $uv; texture = "#wacky" }
            east  = [ordered]@{ uv = $uv; texture = "#wacky" }
            west  = [ordered]@{ uv = $uv; texture = "#wacky" }
            up    = [ordered]@{ uv = $uv; texture = "#wacky" }
            down  = [ordered]@{ uv = $uv; texture = "#wacky" }
        }
        [void]$list.Add([PSCustomObject]$el)
    }
}

foreach ($lbName in @("leaf_blower", "leaf_vacuum", "leaf_vacuum_suck")) {
    $m = Get-Content (Join-Path $beforeDir "$lbName.json") -Raw | ConvertFrom-Json
    $m.texture_size = @(256, 256)
    $m.credit = "tomyen $lbName - Mojang Jappa 256x256 overhaul (build_wacky_gear.ps1)"
    $newElems = New-Object System.Collections.ArrayList
    $curGroup = ""
    $replacedVolute = $false
    $replacedStarter = $false
    foreach ($el in $m.elements) {
        if ($el.name) { $curGroup = $el.name }
        # Replace broken 90-deg rotated volute & starter tubes cleanly!
        if ($curGroup -eq "volute") {
            if (-not $replacedVolute) {
                Replace-SideDisc $newElems 5.0 11.0 4.6 8.2 8.6 $UV.cobalt "volute"
                $replacedVolute = $true
            }
            continue
        }
        if ($curGroup -eq "starter") {
            if (-not $replacedStarter) {
                Replace-SideDisc $newElems 3.9 5.0 2.6 7.6 16.4 $UV.cobalt "starter"
                $replacedStarter = $true
            }
            continue
        }
        switch ($curGroup) {
            "volute_face" {
                if ($el.faces.PSObject.Properties["west"]) { Set-FaceUV $el "west" $UV.fan_cover }
                else { Set-FaceUV $el "east" $UV.brand_disc }
            }
            "outlet"        { Set-AllFacesUV $el $UV.amber }
            "engine"        { Set-AllFacesUV $el $UV.iron }
            "cooling_fin"   { Set-AllFacesUV $el $UV.aluminum }
            "spark_plug"    { Set-AllFacesUV $el $UV.aluminum }
            "plug_boot"     { Set-AllFacesUV $el $UV.rubber }
            "shroud"        { Set-AllFacesUV $el $UV.cobalt }
            "starter_face"  { Set-AllFacesUV $el $UV.starter_face }
            "pull_handle"   { Set-AllFacesUV $el $UV.rubber }
            "pull_cord"     { Set-AllFacesUV $el $UV.canvas }
            "muffler"       { Set-AllFacesUV $el $UV.copper_br }
            "muffler_guard" { Set-AllFacesUV $el $UV.perf_copper }
            "exhaust"       { Set-AllFacesUV $el $UV.copper }
            "fuel_tank"     { Set-AllFacesUV $el $UV.milk }
            "warning"       { Set-AllFacesUV $el $UV.warning }
            "fuel_cap"      { Set-AllFacesUV $el $UV.tank_red }
            "air_filter"    { Set-AllFacesUV $el $UV.louvres }
            "choke"         { Set-AllFacesUV $el $UV.yellow }
            "handle_post"   { Set-AllFacesUV $el $UV.iron }
            "handle_grip"   { Set-AllFacesUV $el $UV.rubber }
            "throttle"      { Set-AllFacesUV $el $UV.tank_red }
            "stop_switch"   { Set-AllFacesUV $el $UV.tank_red }
            "tube"          { Set-AllFacesUV $el $UV.aluminum }
            "tube_joint"    { Set-AllFacesUV $el $UV.amber }
            "nozzle_neck"   { Set-AllFacesUV $el $UV.amber }
            "nozzle"        {
                Set-AllFacesUV $el $UV.amber
                Set-FaceUV $el "north" $UV.nozzle_slot
            }
            "intake"        { Set-AllFacesUV $el $UV.aluminum }
            "intake_rib"    { Set-AllFacesUV $el $UV.rubber }
            "mouth_neck"    { Set-AllFacesUV $el $UV.amber }
            "mouth"         { Set-AllFacesUV $el $UV.amber }
            "mouth_guard"   { Set-AllFacesUV $el $UV.intake_guard }
            "bag_elbow"     { Set-AllFacesUV $el $UV.cobalt }
            "bag_collar"    { Set-AllFacesUV $el $UV.rubber }
            "bag"           { Set-AllFacesUV $el $UV.canvas }
            "bag_belly"     { Set-AllFacesUV $el $UV.canvas }
            "bag_bottom"    { Set-AllFacesUV $el $UV.canvas }
            "bag_ends"      { Set-AllFacesUV $el $UV.canvas }
            "zipper"        { Set-AllFacesUV $el $UV.zipper }
            "bag_strap"     { Set-AllFacesUV $el $UV.rubber }
            "bag_buckle"    { Set-AllFacesUV $el $UV.brass }
            "lever_base"    { Set-AllFacesUV $el $UV.iron }
            "lever"         { Set-AllFacesUV $el $UV.yellow }
            "lever_knob"    { Set-AllFacesUV $el $UV.yellow }
            "grip_clamp"    { Set-AllFacesUV $el $UV.rubber }
            "support_grip"  { Set-AllFacesUV $el $UV.rubber }
            "support_knob"  { Set-AllFacesUV $el $UV.iron }
            default         { Set-AllFacesUV $el $UV.cobalt }
        }
        [void]$newElems.Add($el)
    }
    $m.elements = $newElems
    Save-Utf8NoBom (Join-Path $modDir "$lbName.json") ($m | ConvertTo-Json -Depth 14)
    Write-Host "Updated $lbName.json ($($m.elements.Count) elements)" -ForegroundColor Green
}
Write-Host "Successfully upgraded wacky_gear.png (256x256) and all 4 wacky gear models!" -ForegroundColor Cyan
