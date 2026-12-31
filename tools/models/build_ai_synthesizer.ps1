# ==============================================================================
# TOMYEN 3D Block Builder: ai_synthesizer (off + on)
# Concept: docs/art-overhaul/concepts/models/ai_synthesizer.jpg
# Atlas:   src/main/resources/assets/tomyen/textures/block/ai_synthesizer_atlas.png (128x128, 2.000 px/voxel)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexDir   = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModelDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexDir   | Out-Null
New-Item -ItemType Directory -Force -Path $ModelDir | Out-Null

$bmp = New-Atlas 128 128

# Smart occupancy packer (zero overlap, packs small plates neatly into gaps)
$script:occ = New-Object 'bool[,]' 128, 128
$script:uvCache = @{}

function Alloc-Rect([int]$w, [int]$h) {
    for ($y = 1; $y -le (127 - $h); $y++) {
        for ($x = 1; $x -le (127 - $w); $x++) {
            $ok = $true
            for ($j = -1; $j -le $h -and $ok; $j++) {
                for ($i = -1; $i -le $w; $i++) {
                    $xx = $x + $i; $yy = $y + $j
                    if ($xx -ge 0 -and $yy -ge 0 -and $xx -lt 128 -and $yy -lt 128 -and $script:occ[$xx, $yy]) {
                        $ok = $false; break
                    }
                }
            }
            if ($ok) {
                for ($j = 0; $j -lt $h; $j++) {
                    for ($i = 0; $i -lt $w; $i++) {
                        $script:occ[($x + $i), ($y + $j)] = $true
                    }
                }
                return @($x, $y)
            }
        }
    }
    throw "Atlas overflow allocating ${w}x${h}!"
}

$script:maxY = 0
function Mark-MaxY([int]$y, [int]$h) { if (($y + $h) -gt $script:maxY) { $script:maxY = $y + $h } }

function Get-PlateUV {
    param(
        [string]$key, [int]$pw, [int]$ph, [string[]]$pal,
        [int]$seed = 1, [bool]$rivets = $false, [bool]$panelSeam = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$diagSheen = $true,
        [bool]$softBevel = $true, [bool]$vents = $false, [bool]$horizVents = $true
    )
    $ck = "${key}_${pw}x${ph}"
    if ($script:uvCache.ContainsKey($ck)) { return $script:uvCache[$ck] }
    $pos = Alloc-Rect $pw $ph
    $rx = [int]$pos[0]; $ry = [int]$pos[1]
    if ($vents) {
        Paint-Vents $bmp $rx $ry $pw $ph $pal -horizontal $horizVents
    } else {
        Paint-JappaPlate $bmp $rx $ry $pw $ph $pal -seed $seed -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -diagSheen $diagSheen -softBevel $softBevel
    }
    $uv = Make-UV $rx $ry $pw $ph
    $script:uvCache[$ck] = $uv
    return $uv
}

# Custom Jappa palettes matching concept art
$PAL_ARMOR_DARK = @("#1f242e", "#2d3442", "#3e4759", "#525d73", "#6a7791")
$PAL_ARMOR_MID  = @("#2a313d", "#3c4554", "#505c6e", "#69778c", "#8695ab")
$PAL_STEEL_LT   = @("#465061", "#5e6a7d", "#7b889c", "#9daac0", "#c2cee0")
$PAL_COPPER_CU  = @("#5c2e1e", "#874730", "#b36544", "#d4865c", "#ebac82")
$PAL_BRASS_TRIM = @("#634419", "#8f6528", "#bd8b3c", "#deb05b", "#f5d78c")
$PAL_CYAN_ON    = @("#0d4f5c", "#188594", "#2bc9cf", "#7bf5f0", "#d4ffff")
$PAL_CYAN_OFF   = @("#18252c", "#21333d", "#2c4452", "#3a5769", "#4b6d80")
$PAL_VIOLET_ON  = @("#3c1466", "#6422a3", "#943fe0", "#c478ff", "#f2ccff")
$PAL_VIOLET_OFF = @("#1d1629", "#2a203b", "#3a2d52", "#4e3e6b", "#645185")

# ---- Bespoke Hero Textures ----

# 1. Front CRT diagnostic screen (14x5 px for 7x2.5 screen) - ON & OFF
$scrW = 14; $scrH = 5
$pScrOn = Alloc-Rect $scrW $scrH
$pScrOff = Alloc-Rect $scrW $scrH
function Paint-AiScreen($rx, $ry, [bool]$on) {
    $bg0 = HexColor $(if ($on) { "#0d1621" } else { "#171c24" })
    $bg1 = HexColor $(if ($on) { "#142433" } else { "#1e2530" })
    $c1  = HexColor $(if ($on) { "#2bc9cf" } else { "#2c3d4a" })
    $c2  = HexColor $(if ($on) { "#8cfaf2" } else { "#3b5061" })
    $v1  = HexColor $(if ($on) { "#8f3ee0" } else { "#352947" })
    $v2  = HexColor $(if ($on) { "#cf8aff" } else { "#46375c" })
    for ($j = 0; $j -lt $scrH; $j++) {
        for ($i = 0; $i -lt $scrW; $i++) {
            $col = if ($i -eq 0 -or $i -eq ($scrW - 1) -or $j -eq 0 -or $j -eq ($scrH - 1)) { $bg0 } else { $bg1 }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
    # Left cyan waveform bars
    for ($i = 1; $i -le 7; $i++) { Set-Px $bmp ($rx + $i) ($ry + 1) $(if ($i -le 5) { $c2 } else { $c1 }) }
    for ($i = 1; $i -le 6; $i++) { Set-Px $bmp ($rx + $i) ($ry + 2) $(if ($i -eq 3 -or $i -eq 4) { $c2 } else { $c1 }) }
    for ($i = 1; $i -le 8; $i++) { Set-Px $bmp ($rx + $i) ($ry + 3) $(if ($i % 2 -eq 1) { $c2 } else { $c1 }) }
    # Right violet stacked status blocks
    for ($i = 10; $i -le 12; $i++) {
        Set-Px $bmp ($rx + $i) ($ry + 1) $v2
        Set-Px $bmp ($rx + $i) ($ry + 2) $v1
        Set-Px $bmp ($rx + $i) ($ry + 3) $v2
    }
}
Paint-AiScreen $pScrOn[0] $pScrOn[1] $true
Paint-AiScreen $pScrOff[0] $pScrOff[1] $false
$uvScrOn  = Make-UV $pScrOn[0]  $pScrOn[1]  $scrW $scrH
$uvScrOff = Make-UV $pScrOff[0] $pScrOff[1] $scrW $scrH

# 2. Emitter ring top/bottom (14x14 px for 7x7 pad) - ON & OFF
$ringSz = 14
$pRingOn = Alloc-Rect $ringSz $ringSz
$pRingOff = Alloc-Rect $ringSz $ringSz
function Paint-EmitterRing($rx, $ry, [bool]$on) {
    Paint-JappaPlate $bmp $rx $ry $ringSz $ringSz $PAL_STEEL_LT -seed 14 -softBevel $true -rivets $false
    $gDark = HexColor $(if ($on) { "#0d4f5c" } else { "#1f2a33" })
    $gMid  = HexColor $(if ($on) { "#2bc9cf" } else { "#2e414f" })
    $gHi   = HexColor $(if ($on) { "#a8fff8" } else { "#425b6e" })
    $well  = HexColor "#1b222c"
    for ($j = 0; $j -lt $ringSz; $j++) {
        for ($i = 0; $i -lt $ringSz; $i++) {
            $dx = $i - 6.5; $dy = $j - 6.5
            $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
            if ($d -ge 4.2 -and $d -le 5.8) {
                $col = if ($d -ge 4.7 -and $d -le 5.3) { $gHi } else { $gMid }
                Set-Px $bmp ($rx + $i) ($ry + $j) $col
            } elseif ($d -gt 5.8 -and $d -le 6.6) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $gDark
            } elseif ($d -lt 3.0) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($d -lt 1.6) { $gMid } else { $well })
            }
        }
    }
}
Paint-EmitterRing $pRingOn[0] $pRingOn[1] $true
Paint-EmitterRing $pRingOff[0] $pRingOff[1] $false
$uvRingOn  = Make-UV $pRingOn[0]  $pRingOn[1]  $ringSz $ringSz
$uvRingOff = Make-UV $pRingOff[0] $pRingOff[1] $ringSz $ringSz

# 3. Hood top armor plate with dark central recessed octagon frame (16x16 px for 8x8)
$pHoodTop = Alloc-Rect 16 16
Paint-JappaPlate $bmp $pHoodTop[0] $pHoodTop[1] 16 16 $PAL_ARMOR_MID -seed 31 -rivets $true -softBevel $true
Paint-JappaPlate $bmp ($pHoodTop[0]+3) ($pHoodTop[1]+3) 10 10 $PAL_ARMOR_DARK -seed 32 -softBevel $true
$uvHoodTop = Make-UV $pHoodTop[0] $pHoodTop[1] 16 16

# 4. Crystal side facets (5x5 px for 2.5x2.5 body) - ON & OFF
function Paint-CrystalTile($rx, $ry, [int]$w, [int]$h, [bool]$on) {
    $pal = if ($on) { $PAL_VIOLET_ON } else { $PAL_VIOLET_OFF }
    Paint-GlowCore $bmp $rx $ry $w $h $pal
    $hi = HexColor $pal[4]
    $lo = HexColor $pal[0]
    Set-Px $bmp ($rx + 1) ($ry + 1) $hi
    if ($w -ge 4 -and $h -ge 4) { Set-Px $bmp ($rx + $w - 1) ($ry + $h - 1) $lo }
}
$pCrysOn  = Alloc-Rect 6 6; Paint-CrystalTile $pCrysOn[0]  $pCrysOn[1]  6 6 $true
$pCrysOff = Alloc-Rect 6 6; Paint-CrystalTile $pCrysOff[0] $pCrysOff[1] 6 6 $false
$uvCrysOn  = Make-UV $pCrysOn[0]  $pCrysOn[1]  6 6
$uvCrysOff = Make-UV $pCrysOff[0] $pCrysOff[1] 6 6

$pCrysTipOn  = Alloc-Rect 4 4; Paint-CrystalTile $pCrysTipOn[0]  $pCrysTipOn[1]  4 4 $true
$pCrysTipOff = Alloc-Rect 4 4; Paint-CrystalTile $pCrysTipOff[0] $pCrysTipOff[1] 4 4 $false
$uvCrysTipOn  = Make-UV $pCrysTipOn[0]  $pCrysTipOn[1]  4 4
$uvCrysTipOff = Make-UV $pCrysTipOff[0] $pCrysTipOff[1] 4 4

$pCrysTipSideOn  = Alloc-Rect 4 2; Paint-CrystalTile $pCrysTipSideOn[0]  $pCrysTipSideOn[1]  4 2 $true
$pCrysTipSideOff = Alloc-Rect 4 2; Paint-CrystalTile $pCrysTipSideOff[0] $pCrysTipSideOff[1] 4 2 $false
$uvCrysTipSideOn  = Make-UV $pCrysTipSideOn[0]  $pCrysTipSideOn[1]  4 2
$uvCrysTipSideOff = Make-UV $pCrysTipSideOff[0] $pCrysTipSideOff[1] 4 2

# 5. Corner cap glow studs (2x2 px top, 2x1 px side)
$pLedOn  = Alloc-Rect 2 2; Paint-GlowCore $bmp $pLedOn[0]  $pLedOn[1]  2 2 $PAL_CYAN_ON
$pLedOff = Alloc-Rect 2 2; Paint-JappaPlate $bmp $pLedOff[0] $pLedOff[1] 2 2 $PAL_STEEL_LT -seed 9 -softBevel $false
$uvLedOn  = Make-UV $pLedOn[0]  $pLedOn[1]  2 2
$uvLedOff = Make-UV $pLedOff[0] $pLedOff[1] 2 2
$uvLedSideOn  = Make-UV $pLedOn[0]  $pLedOn[1]  2 1
$uvLedSideOff = Make-UV $pLedOff[0] $pLedOff[1] 2 1

# 6. Copper pillar shaft with horizontal cooling grooves (3x16 px for 1.5x8)
$pPylShaft = Alloc-Rect 3 16
Paint-JappaPlate $bmp $pPylShaft[0] $pPylShaft[1] 3 16 $PAL_COPPER_CU -seed 22 -softBevel $true
for ($j = 2; $j -lt 15; $j += 3) {
    $d = HexColor $PAL_COPPER_CU[0]
    for ($i = 0; $i -lt 3; $i++) { Set-Px $bmp ($pPylShaft[0]+$i) ($pPylShaft[1]+$j) $d }
}
$uvPylShaft = Make-UV $pPylShaft[0] $pPylShaft[1] 3 16

# 7. Sloped louver hood panel (16x6 px for 8x3, plus rotated 6x16 for E/W up face)
$pHoodLouver = Alloc-Rect 16 6
Paint-Vents $bmp $pHoodLouver[0] $pHoodLouver[1] 16 6 $PAL_ARMOR_MID -horizontal $true
$uvHoodLouver = Make-UV $pHoodLouver[0] $pHoodLouver[1] 16 6
$pHoodLouverEW = Alloc-Rect 6 16
Paint-Vents $bmp $pHoodLouverEW[0] $pHoodLouverEW[1] 6 16 $PAL_ARMOR_MID -horizontal $false
$uvHoodLouverEW = Make-UV $pHoodLouverEW[0] $pHoodLouverEW[1] 6 16

# Helper for box faces with auto exact UV dimensions (from integer 0.5-voxel math)
function Box-Faces {
    param(
        [double[]]$from, [double[]]$to, [string]$matKey, [string[]]$pal,
        [int]$seed = 1, [bool]$rivets = $false, [bool]$panelSeam = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$vents = $false,
        [bool]$horizVents = $true, [bool]$softBevel = $true,
        $overrideUp = $null, $overrideDown = $null, $overrideNorth = $null, $overrideSouth = $null,
        $overrideEast = $null, $overrideWest = $null
    )
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)

    $uNS = Get-PlateUV $matKey $dx $dy $pal -seed $seed -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -vents $vents -horizVents $horizVents -softBevel $softBevel
    $uEW = Get-PlateUV $matKey $dz $dy $pal -seed ($seed+1) -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -vents $vents -horizVents $horizVents -softBevel $softBevel
    $uUD = Get-PlateUV "${matKey}_ud" $dx $dz $pal -seed ($seed+2) -rivets $rivets -panelSeam $false -aoBottom $false -aoTop $false -vents $false -softBevel $softBevel

    return [ordered]@{
        north = FaceObj $(if ($overrideNorth) { $overrideNorth } else { $uNS })
        south = FaceObj $(if ($overrideSouth) { $overrideSouth } else { $uNS })
        east  = FaceObj $(if ($overrideEast)  { $overrideEast  } else { $uEW })
        west  = FaceObj $(if ($overrideWest)  { $overrideWest  } else { $uEW })
        up    = FaceObj $(if ($overrideUp)    { $overrideUp    } else { $uUD })
        down  = FaceObj $(if ($overrideDown)  { $overrideDown  } else { $uUD })
    }
}

function Build-AiSynthesizer([bool]$on) {
    $els = New-Object System.Collections.ArrayList
    $lgt = if ($on) { 12 } else { 0 }

    # --- 1. Armored Pedestal Base (y = 0..4) ---
    [void]$els.Add((Make-Elem "base_skirt" @(1, 0, 1) @(15, 1.5, 15) (Box-Faces @(1,0,1) @(15,1.5,15) "dark_skirt" $PAL_ARMOR_DARK -seed 1 -rivets $false -aoBottom $true)))
    [void]$els.Add((Make-Elem "base_core"  @(1.5, 1.5, 1.5) @(14.5, 4, 14.5) (Box-Faces @(1.5,1.5,1.5) @(14.5,4,14.5) "base_mid" $PAL_ARMOR_MID -seed 3 -rivets $true -aoBottom $true -panelSeam $true)))

    # 4 corner raised mounting pads on base top (y=3.5..4.5)
    foreach ($c in @(@(1,1,"fl"), @(12,1,"fr"), @(1,12,"bl"), @(12,12,"br"))) {
        $cx = [double]$c[0]; $cz = [double]$c[1]; $tag = $c[2]
        [void]$els.Add((Make-Elem "pad_$tag" @($cx, 3.5, $cz) @(($cx+3), 4.5, ($cz+3)) (Box-Faces @($cx,3.5,$cz) @(($cx+3),4.5,($cz+3)) "pad_arm" $PAL_STEEL_LT -seed 5 -rivets $false) -inflate (-0.008)))
    }

    # Side & back recessed armored vent plates
    [void]$els.Add((Make-Elem "vent_w" @(1, 1.5, 5) @(1.5, 3.5, 11) (Box-Faces @(1,1.5,5) @(1.5,3.5,11) "base_vent" $PAL_ARMOR_DARK -seed 7 -vents $true -horizVents $true)))
    [void]$els.Add((Make-Elem "vent_e" @(14.5, 1.5, 5) @(15, 3.5, 11) (Box-Faces @(14.5,1.5,5) @(15,3.5,11) "base_vent" $PAL_ARMOR_DARK -seed 7 -vents $true -horizVents $true)))
    [void]$els.Add((Make-Elem "vent_s" @(5, 1.5, 14.5) @(11, 3.5, 15) (Box-Faces @(5,1.5,14.5) @(11,3.5,15) "base_vent" $PAL_ARMOR_DARK -seed 7 -vents $true -horizVents $true)))

    # 4 angled corner buttress feet (top leans INWARD against pedestal!)
    $buttress = @(
        @{ n="foot_fl"; f=@(0.5,0,1.5);  t=@(2,2.5,3.5);   a="z"; ang=-22.5; o=@(2,0,2.5) },
        @{ n="foot_fr"; f=@(14,0,1.5);   t=@(15.5,2.5,3.5); a="z"; ang=22.5; o=@(14,0,2.5) },
        @{ n="foot_bl"; f=@(0.5,0,12.5); t=@(2,2.5,14.5);  a="z"; ang=-22.5; o=@(2,0,13.5) },
        @{ n="foot_br"; f=@(14,0,12.5);  t=@(15.5,2.5,14.5);a="z"; ang=22.5; o=@(14,0,13.5) }
    )
    foreach ($b in $buttress) {
        [void]$els.Add((Make-Elem $b.n $b.f $b.t (Box-Faces $b.f $b.t "foot" $PAL_ARMOR_MID -seed 11 -rivets $false -aoBottom $true) -rot @{ angle=$b.ang; axis=$b.a; origin=$b.o } -inflate (-0.008)))
    }

    # --- 2. Angled Front CRT Diagnostic Console (North -Z) ---
    # Tilting TOP backward (+Z) means axis="x", angle=+22.5!
    $scrUv = if ($on) { $uvScrOn } else { $uvScrOff }
    [void]$els.Add((Make-Elem "console_housing" @(3.5, 0.5, 0) @(12.5, 4, 2) (Box-Faces @(3.5,0.5,0) @(12.5,4,2) "con_h" $PAL_ARMOR_DARK -seed 15 -rivets $true) -rot @{ angle=22.5; axis="x"; origin=@(8, 0.5, 2) } -inflate (-0.008)))
    [void]$els.Add((Make-Elem "console_screen"  @(4.5, 1, -0.5) @(11.5, 3.5, 0) (Box-Faces @(4.5,1,-0.5) @(11.5,3.5,0) "con_b" $PAL_ARMOR_DARK -seed 16 -overrideNorth $scrUv) -rot @{ angle=22.5; axis="x"; origin=@(8, 0.5, 2) } -light $lgt -inflate (-0.004)))

    # --- 3. Inner Chamber Emitter Pads (Lower y=4..5.5, Upper y=10.5..12) ---
    $ringUv = if ($on) { $uvRingOn } else { $uvRingOff }
    [void]$els.Add((Make-Elem "pad_low_base" @(4, 4, 4) @(12, 5, 12) (Box-Faces @(4,4,4) @(12,5,12) "emit_b" $PAL_STEEL_LT -seed 17 -aoBottom $true)))
    [void]$els.Add((Make-Elem "pad_low_oct"  @(4.5, 4.5, 4.5) @(11.5, 5, 11.5) (Box-Faces @(4.5,4.5,4.5) @(11.5,5,11.5) "emit_ring_side" $PAL_ARMOR_MID -seed 18) -rot @{ angle=45; axis="y"; origin=@(8, 4.75, 8) } -inflate (-0.008)))
    [void]$els.Add((Make-Elem "pad_low_glow" @(4.5, 5, 4.5) @(11.5, 5.5, 11.5) (Box-Faces @(4.5,5,4.5) @(11.5,5.5,11.5) "emit_ring_side" $PAL_STEEL_LT -seed 19 -overrideUp $ringUv) -light $lgt))

    [void]$els.Add((Make-Elem "pad_hi_base" @(4, 11, 4) @(12, 12, 12) (Box-Faces @(4,11,4) @(12,12,12) "emit_b" $PAL_STEEL_LT -seed 17 -aoTop $true)))
    [void]$els.Add((Make-Elem "pad_hi_oct"  @(4.5, 11, 4.5) @(11.5, 11.5, 11.5) (Box-Faces @(4.5,11,4.5) @(11.5,11.5,11.5) "emit_ring_side" $PAL_ARMOR_MID -seed 18) -rot @{ angle=45; axis="y"; origin=@(8, 11.25, 8) } -inflate (-0.008)))
    [void]$els.Add((Make-Elem "pad_hi_glow" @(4.5, 10.5, 4.5) @(11.5, 11, 11.5) (Box-Faces @(4.5,10.5,4.5) @(11.5,11,11.5) "emit_ring_side" $PAL_STEEL_LT -seed 19 -overrideDown $ringUv) -light $lgt))

    # --- 4. 4x Copper & Brass Corner Pylons + Diagonal Struts ---
    $corners = @(
        @{ tag="fl"; x=1.5; z=1.5; sx=1; sz=1 },
        @{ tag="fr"; x=13;  z=1.5; sx=-1; sz=1 },
        @{ tag="bl"; x=1.5; z=13;  sx=1; sz=-1 },
        @{ tag="br"; x=13;  z=13;  sx=-1; sz=-1 }
    )
    foreach ($p in $corners) {
        $px0 = $p.x; $pz0 = $p.z; $tag = $p.tag
        # Copper shaft (1.5 x 8 x 1.5)
        $sf = Box-Faces @($px0,4,$pz0) @(($px0+1.5),12,($pz0+1.5)) "pyl_cu" $PAL_COPPER_CU -seed 22 -overrideNorth $uvPylShaft -overrideSouth $uvPylShaft -overrideEast $uvPylShaft -overrideWest $uvPylShaft
        [void]$els.Add((Make-Elem "pylon_$tag" @($px0, 4, $pz0) @(($px0+1.5), 12, ($pz0+1.5)) $sf))
        # 3 sleek brass collar rings (bottom, middle, top)
        foreach ($ry in @(4.5, 7.5, 11)) {
            [void]$els.Add((Make-Elem "collar_${tag}_$ry" @(($px0-0.25), $ry, ($pz0-0.25)) @(($px0+1.75), ($ry+0.5), ($pz0+1.75)) (Box-Faces @(($px0-0.25),$ry,($pz0-0.25)) @(($px0+1.75),($ry+0.5),($pz0+1.75)) "brass" $PAL_BRASS_TRIM -seed 25 -softBevel $true) -inflate (-0.008)))
        }
    }

    # Diagonal copper gusset braces connecting base inner deck to mid-pillars (4x lower + 4x upper)
    # Using X-axis tilt for N/S struts and Z-axis tilt for E/W struts at ±45°
    $braces = @(
        # Lower front-left & front-right (running inward along X, tilting up around Z)
        @{ n="br_l_fl"; f=@(2.5, 4.5, 1.5); t=@(5.5, 5.5, 2.5); a="z"; ang=-45; o=@(2.5, 5, 2) },
        @{ n="br_l_fr"; f=@(10.5, 4.5, 1.5); t=@(13.5, 5.5, 2.5); a="z"; ang=45; o=@(13.5, 5, 2) },
        @{ n="br_l_bl"; f=@(2.5, 4.5, 13.5); t=@(5.5, 5.5, 14.5); a="z"; ang=-45; o=@(2.5, 5, 14) },
        @{ n="br_l_br"; f=@(10.5, 4.5, 13.5); t=@(13.5, 5.5, 14.5); a="z"; ang=45; o=@(13.5, 5, 14) },
        # Upper front & back
        @{ n="br_u_fl"; f=@(2.5, 10.5, 1.5); t=@(5.5, 11.5, 2.5); a="z"; ang=45; o=@(2.5, 11, 2) },
        @{ n="br_u_fr"; f=@(10.5, 10.5, 1.5); t=@(13.5, 11.5, 2.5); a="z"; ang=-45; o=@(13.5, 11, 2) },
        @{ n="br_u_bl"; f=@(2.5, 10.5, 13.5); t=@(5.5, 11.5, 14.5); a="z"; ang=45; o=@(2.5, 11, 14) },
        @{ n="br_u_br"; f=@(10.5, 10.5, 13.5); t=@(13.5, 11.5, 14.5); a="z"; ang=-45; o=@(13.5, 11, 14) }
    )
    # Wait: check brace sign! For br_l_fl at pivot (2.5, 5, 2), arm extends to +X (5.5).
    # In Z-rot: rx = x*c - y*s, ry = x*s + y*c.
    # For x=+3, angle=-45 => ry = 3*(-0.707) = -2.12 (goes DOWN from pillar toward pad? No, we want it going UP toward mid-pillar OR down from mid-pillar toward pad!).
    # Wait: at y=4.5..5.5 near base deck: pillar is at x=2.5 (outer), pad is at x=5.5 (inner).
    # So going DOWN from pillar (y=7 -> y=4.5) to base deck (x=5.5) means angle=-45 from pivot at (2.5, 7, 2)!
    # Let's place lower braces pivoting at the pillar midpoint (y=6.5) angling DOWN-INWARD to the base deck, and upper braces pivoting at y=9.5 angling UP-INWARD to the hood!
    $bracesFixed = @(
        @{ n="br_l_fl"; f=@(2.5, 6, 1.75); t=@(5, 7, 2.75); a="z"; ang=-45; o=@(2.5, 6.5, 2.25) },
        @{ n="br_l_fr"; f=@(11, 6, 1.75); t=@(13.5, 7, 2.75); a="z"; ang=45; o=@(13.5, 6.5, 2.25) },
        @{ n="br_l_bl"; f=@(2.5, 6, 13.25); t=@(5, 7, 14.25); a="z"; ang=-45; o=@(2.5, 6.5, 13.75) },
        @{ n="br_l_br"; f=@(11, 6, 13.25); t=@(13.5, 7, 14.25); a="z"; ang=45; o=@(13.5, 6.5, 13.75) },
        @{ n="br_u_fl"; f=@(2.5, 9, 1.75); t=@(5, 10, 2.75); a="z"; ang=45; o=@(2.5, 9.5, 2.25) },
        @{ n="br_u_fr"; f=@(11, 9, 1.75); t=@(13.5, 10, 2.75); a="z"; ang=-45; o=@(13.5, 9.5, 2.25) },
        @{ n="br_u_bl"; f=@(2.5, 9, 13.25); t=@(5, 10, 14.25); a="z"; ang=45; o=@(2.5, 9.5, 13.75) },
        @{ n="br_u_br"; f=@(11, 9, 13.25); t=@(13.5, 10, 14.25); a="z"; ang=-45; o=@(13.5, 9.5, 13.75) }
    )
    foreach ($br in $bracesFixed) {
        [void]$els.Add((Make-Elem $br.n $br.f $br.t (Box-Faces $br.f $br.t "brace_cu" $PAL_COPPER_CU -seed 28 -softBevel $true) -rot @{ angle=$br.ang; axis=$br.a; origin=$br.o } -inflate (-0.008)))
    }

    # --- 5. Sculpted Chamfered Upper Emitter Hood (y = 12..15.5) ---
    [void]$els.Add((Make-Elem "hood_base" @(1, 12, 1) @(15, 13.5, 15) (Box-Faces @(1,12,1) @(15,13.5,15) "hood_b" $PAL_ARMOR_DARK -seed 30 -rivets $true -aoTop $true)))
    [void]$els.Add((Make-Elem "hood_core" @(4, 13.5, 4) @(12, 15, 12) (Box-Faces @(4,13.5,4) @(12,15,12) "hood_c" $PAL_ARMOR_MID -seed 31 -overrideUp $uvHoodTop)))

    # 4 Sloped armored louver skirts around top perimeter (DOMED hood: outer edge drops DOWN!)
    [void]$els.Add((Make-Elem "hood_slope_n" @(4, 13.5, 1) @(12, 15, 4) (Box-Faces @(4,13.5,1) @(12,15,4) "hood_sl" $PAL_ARMOR_MID -seed 33 -vents $true -horizVents $true -overrideUp $uvHoodLouver) -rot @{ angle=-22.5; axis="x"; origin=@(8, 13.5, 4) } -inflate (-0.008)))
    [void]$els.Add((Make-Elem "hood_slope_s" @(4, 13.5, 12) @(12, 15, 15) (Box-Faces @(4,13.5,12) @(12,15,15) "hood_sl" $PAL_ARMOR_MID -seed 33 -vents $true -horizVents $true -overrideUp $uvHoodLouver) -rot @{ angle=22.5; axis="x"; origin=@(8, 13.5, 12) } -inflate (-0.008)))
    [void]$els.Add((Make-Elem "hood_slope_w" @(1, 13.5, 4) @(4, 15, 12) (Box-Faces @(1,13.5,4) @(4,15,12) "hood_sl_ew" $PAL_ARMOR_MID -seed 34 -vents $true -horizVents $false -overrideUp $uvHoodLouverEW) -rot @{ angle=22.5; axis="z"; origin=@(4, 13.5, 8) } -inflate (-0.008)))
    [void]$els.Add((Make-Elem "hood_slope_e" @(12, 13.5, 4) @(15, 15, 12) (Box-Faces @(12,13.5,4) @(15,15,12) "hood_sl_ew" $PAL_ARMOR_MID -seed 34 -vents $true -horizVents $false -overrideUp $uvHoodLouverEW) -rot @{ angle=-22.5; axis="z"; origin=@(12, 13.5, 8) } -inflate (-0.008)))

    # 4 Corner armor caps + glowing top indicator studs
    $ledUv = if ($on) { $uvLedOn } else { $uvLedOff }
    $ledSideUv = if ($on) { $uvLedSideOn } else { $uvLedSideOff }
    foreach ($hc in @(@(1,1,"fl"), @(12,1,"fr"), @(1,12,"bl"), @(12,12,"br"))) {
        $cx = [double]$hc[0]; $cz = [double]$hc[1]; $tag = $hc[2]
        [void]$els.Add((Make-Elem "hcap_$tag" @($cx, 13.5, $cz) @(($cx+3), 14.5, ($cz+3)) (Box-Faces @($cx,13.5,$cz) @(($cx+3),14.5,($cz+3)) "hcap" $PAL_STEEL_LT -seed 36) -inflate (-0.008)))
        [void]$els.Add((Make-Elem "hstud_$tag" @(($cx+1), 14.5, ($cz+1)) @(($cx+2), 15, ($cz+2)) (Box-Faces @(($cx+1),14.5,($cz+1)) @(($cx+2),15,($cz+2)) "hstud" $PAL_STEEL_LT -seed 37 -overrideUp $ledUv -overrideNorth $ledSideUv -overrideSouth $ledSideUv -overrideEast $ledSideUv -overrideWest $ledSideUv) -light $lgt))
    }

    # Top copper/brass conduit clamp arches framing the central dark vent hub (y=15..16)
    $pipes = @(
        @{ n="pipe_n1"; f=@(6,15,4.5);  t=@(7,16,6) },
        @{ n="pipe_n2"; f=@(9,15,4.5);  t=@(10,16,6) },
        @{ n="pipe_s1"; f=@(6,15,10);   t=@(7,16,11.5) },
        @{ n="pipe_s2"; f=@(9,15,10);   t=@(10,16,11.5) },
        @{ n="pipe_w1"; f=@(4.5,15,6);  t=@(6,16,7) },
        @{ n="pipe_w2"; f=@(4.5,15,9);  t=@(6,16,10) },
        @{ n="pipe_e1"; f=@(10,15,6);   t=@(11.5,16,7) },
        @{ n="pipe_e2"; f=@(10,15,9);   t=@(11.5,16,10) }
    )
    foreach ($pp in $pipes) {
        [void]$els.Add((Make-Elem $pp.n $pp.f $pp.t (Box-Faces $pp.f $pp.t "pipe_cu" $PAL_BRASS_TRIM -seed 40 -softBevel $true) -inflate (-0.004)))
    }
    [void]$els.Add((Make-Elem "top_hub_frame" @(5.5, 15, 5.5) @(10.5, 15.5, 10.5) (Box-Faces @(5.5,15,5.5) @(10.5,15.5,10.5) "top_hub" $PAL_ARMOR_DARK -seed 42 -rivets $true) -inflate (-0.008)))

    # --- 6. Floating Faceted Violet Neural Crystal Core (y = 5.5..10.5) ---
    $cUv   = if ($on) { $uvCrysOn } else { $uvCrysOff }
    $ctUv  = if ($on) { $uvCrysTipOn } else { $uvCrysTipOff }
    $ctsUv = if ($on) { $uvCrysTipSideOn } else { $uvCrysTipSideOff }
    $cf = [ordered]@{
        north = FaceObj $cUv; south = FaceObj $cUv; east = FaceObj $cUv; west = FaceObj $cUv; up = FaceObj $cUv; down = FaceObj $cUv
    }
    $ctf = [ordered]@{
        north = FaceObj $ctsUv; south = FaceObj $ctsUv; east = FaceObj $ctsUv; west = FaceObj $ctsUv; up = FaceObj $ctUv; down = FaceObj $ctUv
    }
    [void]$els.Add((Make-Elem "crystal_mid" @(6.5, 6.5, 6.5) @(9.5, 9.5, 9.5) $cf -rot @{ angle=45; axis="y"; origin=@(8, 8, 8) } -light $lgt))
    [void]$els.Add((Make-Elem "crystal_top" @(7, 9.5, 7) @(9, 10.5, 9) $ctf -rot @{ angle=45; axis="y"; origin=@(8, 8, 8) } -light $lgt))
    [void]$els.Add((Make-Elem "crystal_bot" @(7, 5.5, 7) @(9, 6.5, 9) $ctf -rot @{ angle=45; axis="y"; origin=@(8, 8, 8) } -light $lgt))

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Remodel"
        textures = [ordered]@{
            "0" = "tomyen:block/ai_synthesizer_atlas"
            "particle" = "tomyen:block/ai_synthesizer_atlas"
        }
        elements = @($els)
        display = [ordered]@{
            gui   = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
            ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
        }
    }
}

$mOff = Build-AiSynthesizer $false
$mOn  = Build-AiSynthesizer $true

Audit-Model $mOff "ai_synthesizer_off"
Audit-Model $mOn  "ai_synthesizer_on"

$atlasPath = Join-Path $TexDir "ai_synthesizer_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

$mOff | ConvertTo-Json -Depth 12 | Set-Content (Join-Path $ModelDir "ai_synthesizer_off.json") -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content (Join-Path $ModelDir "ai_synthesizer_on.json") -Encoding UTF8
Write-Host "Wrote ai_synthesizer_off.json & ai_synthesizer_on.json" -ForegroundColor Green
