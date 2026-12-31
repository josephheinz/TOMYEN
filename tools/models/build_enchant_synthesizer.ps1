# ==============================================================================
# TOMYEN 3D Block Builder: enchant_synthesizer (off + on)
# Concept: docs/art-overhaul/concepts/models/enchant_synthesizer.jpg
# Atlas:   src/main/resources/assets/tomyen/textures/block/enchant_synthesizer_atlas.png (128x128, 2.000 px/voxel)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexDir   = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModelDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexDir   | Out-Null
New-Item -ItemType Directory -Force -Path $ModelDir | Out-Null

$bmp = New-Atlas 128 128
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

function Get-PlateUV {
    param(
        [string]$key, [int]$pw, [int]$ph, [string[]]$pal,
        [int]$seed = 1, [bool]$rivets = $false, [bool]$panelSeam = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$diagSheen = $true,
        [bool]$softBevel = $true
    )
    $ck = "${key}_${pw}x${ph}"
    if ($script:uvCache.ContainsKey($ck)) { return $script:uvCache[$ck] }
    $pos = Alloc-Rect $pw $ph
    $rx = [int]$pos[0]; $ry = [int]$pos[1]
    Paint-JappaPlate $bmp $rx $ry $pw $ph $pal -seed $seed -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -diagSheen $diagSheen -softBevel $softBevel
    $uv = Make-UV $rx $ry $pw $ph
    $script:uvCache[$ck] = $uv
    return $uv
}

function Box-Faces {
    param(
        [double[]]$from, [double[]]$to, [string]$matKey, [string[]]$pal,
        [int]$seed = 1, [bool]$rivets = $false, [bool]$panelSeam = $false,
        [bool]$aoBottom = $false, [bool]$aoTop = $false, [bool]$softBevel = $true,
        $overrideUp = $null, $overrideDown = $null, $overrideNorth = $null, $overrideSouth = $null,
        $overrideEast = $null, $overrideWest = $null
    )
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)

    $uNS = Get-PlateUV $matKey $dx $dy $pal -seed $seed -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -softBevel $softBevel
    $uEW = Get-PlateUV $matKey $dz $dy $pal -seed ($seed+1) -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -softBevel $softBevel
    $uUD = Get-PlateUV "${matKey}_ud" $dx $dz $pal -seed ($seed+2) -rivets $rivets -panelSeam $false -aoBottom $false -aoTop $false -softBevel $softBevel

    return [ordered]@{
        north = FaceObj $(if ($overrideNorth) { $overrideNorth } else { $uNS })
        south = FaceObj $(if ($overrideSouth) { $overrideSouth } else { $uNS })
        east  = FaceObj $(if ($overrideEast)  { $overrideEast  } else { $uEW })
        west  = FaceObj $(if ($overrideWest)  { $overrideWest  } else { $uEW })
        up    = FaceObj $(if ($overrideUp)    { $overrideUp    } else { $uUD })
        down  = FaceObj $(if ($overrideDown)  { $overrideDown  } else { $uUD })
    }
}

# Mojang Jappa Palettes matching concept art
$PAL_ARMOR_DARK = @("#1e232e", "#2b3240", "#3d4659", "#515c73", "#697791")
$PAL_ARMOR_MID  = @("#29303d", "#3a4454", "#4e5b6e", "#67758c", "#8493ab")
$PAL_STEEL_LT   = @("#454f61", "#5d697d", "#7a879c", "#9ca9c0", "#c2cde0")
$PAL_COPPER_CU  = @("#5c2d1d", "#8a4830", "#b86846", "#d9885e", "#f0b086")
$PAL_BRASS_TRIM = @("#634517", "#916726", "#c28f3a", "#e3b559", "#f7dc92")
$PAL_CYAN_ON    = @("#0d4f5c", "#188594", "#2bc9cf", "#7bf5f0", "#d4ffff")
$PAL_VIOLET_ON  = @("#3c1466", "#6422a3", "#943fe0", "#c478ff", "#f2ccff")
$PAL_VIOLET_OFF = @("#1d1629", "#2a203b", "#3a2d52", "#4e3e6b", "#645185")

# ---- Bespoke Hero Textures ----

# 1. Arcane circular cyan glyph platter (18x18 px for 9x9 deck) - ON & OFF
$pGlyphOn  = Alloc-Rect 18 18
$pGlyphOff = Alloc-Rect 18 18
function Paint-GlyphPlatter($rx, $ry, [bool]$on) {
    Paint-JappaPlate $bmp $rx $ry 18 18 $PAL_STEEL_LT -seed 14 -softBevel $true
    $bg  = HexColor "#2c3442"
    $gD  = HexColor $(if ($on) { "#0f525e" } else { "#202b36" })
    $gM  = HexColor $(if ($on) { "#2bc9cf" } else { "#2d404f" })
    $gH  = HexColor $(if ($on) { "#a3fff8" } else { "#3e5769" })
    for ($j = 0; $j -lt 18; $j++) {
        for ($i = 0; $i -lt 18; $i++) {
            $dx = $i - 8.5; $dy = $j - 8.5
            $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
            if ($d -ge 5.6 -and $d -le 7.4) {
                $dash = (($i + $j * 2) % 3) -ne 0
                $col = if ($dash) { if ($d -ge 6.2 -and $d -le 6.8) { $gH } else { $gM } } else { $gD }
                Set-Px $bmp ($rx + $i) ($ry + $j) $col
            } elseif ($d -ge 4.2 -and $d -le 4.9) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $gM
            } elseif ($d -lt 3.2) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $bg
            }
        }
    }
}
Paint-GlyphPlatter $pGlyphOn[0]  $pGlyphOn[1]  $true
Paint-GlyphPlatter $pGlyphOff[0] $pGlyphOff[1] $false
$uvGlyphOn  = Make-UV $pGlyphOn[0]  $pGlyphOn[1]  18 18
$uvGlyphOff = Make-UV $pGlyphOff[0] $pGlyphOff[1] 18 18

# 2. Glowing vertical violet arcane rune strip (4x8 px for 2x4 panel) - ON & OFF
$pRuneOn  = Alloc-Rect 4 8
$pRuneOff = Alloc-Rect 4 8
function Paint-RuneStrip($rx, $ry, [bool]$on) {
    $bg = HexColor $(if ($on) { "#1a102b" } else { "#1a1d26" })
    $rM = HexColor $(if ($on) { "#9c3fe0" } else { "#312842" })
    $rH = HexColor $(if ($on) { "#f0bdff" } else { "#423759" })
    for ($j = 0; $j -lt 8; $j++) {
        for ($i = 0; $i -lt 4; $i++) { Set-Px $bmp ($rx + $i) ($ry + $j) $bg }
    }
    # Crisp vertical arcane sigil pattern
    $pts = @(
        @(1,1), @(2,1),
        @(2,2),
        @(1,3), @(2,3),
        @(1,4),
        @(1,5), @(2,5),
        @(2,6),
        @(1,6)
    )
    foreach ($p in $pts) {
        $col = if ((($p[0] + $p[1]) % 3) -eq 0) { $rH } else { $rM }
        Set-Px $bmp ($rx + [int]$p[0]) ($ry + [int]$p[1]) $col
    }
}
Paint-RuneStrip $pRuneOn[0]  $pRuneOn[1]  $true
Paint-RuneStrip $pRuneOff[0] $pRuneOff[1] $false
$uvRuneOn  = Make-UV $pRuneOn[0]  $pRuneOn[1]  4 8
$uvRuneOff = Make-UV $pRuneOff[0] $pRuneOff[1] 4 8

# 3. Arcane Crystal Facets (ON & OFF)
function Paint-Crystal($rx, $ry, [int]$w, [int]$h, [bool]$on) {
    $pal = if ($on) { $PAL_VIOLET_ON } else { $PAL_VIOLET_OFF }
    Paint-GlowCore $bmp $rx $ry $w $h $pal
    if ($w -ge 3 -and $h -ge 3) { Set-Px $bmp ($rx + 1) ($ry + 1) (HexColor $pal[4]) }
}
$pCrysOn  = Alloc-Rect 5 6; Paint-Crystal $pCrysOn[0]  $pCrysOn[1]  5 6 $true
$pCrysOff = Alloc-Rect 5 6; Paint-Crystal $pCrysOff[0] $pCrysOff[1] 5 6 $false
$uvCrysOn  = Make-UV $pCrysOn[0]  $pCrysOn[1]  5 6
$uvCrysOff = Make-UV $pCrysOff[0] $pCrysOff[1] 5 6

$pCrysCapOn  = Alloc-Rect 5 5; Paint-Crystal $pCrysCapOn[0]  $pCrysCapOn[1]  5 5 $true
$pCrysCapOff = Alloc-Rect 5 5; Paint-Crystal $pCrysCapOff[0] $pCrysCapOff[1] 5 5 $false
$uvCrysCapOn  = Make-UV $pCrysCapOn[0]  $pCrysCapOn[1]  5 5
$uvCrysCapOff = Make-UV $pCrysCapOff[0] $pCrysCapOff[1] 5 5

$pTipOn  = Alloc-Rect 3 2; Paint-Crystal $pTipOn[0]  $pTipOn[1]  3 2 $true
$pTipOff = Alloc-Rect 3 2; Paint-Crystal $pTipOff[0] $pTipOff[1] 3 2 $false
$uvTipOn  = Make-UV $pTipOn[0]  $pTipOn[1]  3 2
$uvTipOff = Make-UV $pTipOff[0] $pTipOff[1] 3 2

$pTipCapOn  = Alloc-Rect 3 3; Paint-Crystal $pTipCapOn[0]  $pTipCapOn[1]  3 3 $true
$pTipCapOff = Alloc-Rect 3 3; Paint-Crystal $pTipCapOff[0] $pTipCapOff[1] 3 3 $false
$uvTipCapOn  = Make-UV $pTipCapOn[0]  $pTipCapOn[1]  3 3
$uvTipCapOff = Make-UV $pTipCapOff[0] $pTipCapOff[1] 3 3

# 4. Corner focus crystal orbs (3x3 px for 1.5x1.5 orb)
$pOrbOn  = Alloc-Rect 3 3; Paint-Crystal $pOrbOn[0]  $pOrbOn[1]  3 3 $true
$pOrbOff = Alloc-Rect 3 3; Paint-Crystal $pOrbOff[0] $pOrbOff[1] 3 3 $false
$uvOrbOn  = Make-UV $pOrbOn[0]  $pOrbOn[1]  3 3
$uvOrbOff = Make-UV $pOrbOff[0] $pOrbOff[1] 3 3

# 5. Cyan halo energy ring segment (12x1 px side, 12x1 px top for 6x0.5 bar)
$pHalo = Alloc-Rect 12 2
Paint-GlowCore $bmp $pHalo[0] $pHalo[1] 12 2 $PAL_CYAN_ON
$uvHaloLong = Make-UV $pHalo[0] $pHalo[1] 12 1
$uvHaloEnd  = Make-UV $pHalo[0] $pHalo[1] 1 1

function Build-EnchantSynthesizer([bool]$on) {
    $els = New-Object System.Collections.ArrayList
    $lgt = if ($on) { 12 } else { 0 }

    # --- 1. Stepped Octagonal Armored Altar Pedestal (y = 0..6.5) ---
    [void]$els.Add((Make-Elem "altar_plinth" @(1, 0, 1) @(15, 1.5, 15) (Box-Faces @(1,0,1) @(15,1.5,15) "dk_pl" $PAL_ARMOR_DARK -seed 1 -rivets $true -aoBottom $true)))
    [void]$els.Add((Make-Elem "altar_body"   @(1.5, 1.5, 1.5) @(14.5, 6.5, 14.5) (Box-Faces @(1.5,1.5,1.5) @(14.5,6.5,14.5) "alt_mid" $PAL_ARMOR_MID -seed 3 -rivets $true -aoBottom $true)))

    # 4 corner armor bases + tall sculpted copper-collared corner pylon buttresses
    foreach ($c in @(@(0.5,0.5,"nw"), @(12.5,0.5,"ne"), @(0.5,12.5,"sw"), @(12.5,12.5,"se"))) {
        $cx = [double]$c[0]; $cz = [double]$c[1]; $tag = $c[2]
        # Stepped lower steel armor boot
        [void]$els.Add((Make-Elem "foot_$tag" @($cx, 0, $cz) @(($cx+3), 1.5, ($cz+3)) (Box-Faces @($cx,0,$cz) @(($cx+3),1.5,($cz+3)) "st_ft" $PAL_STEEL_LT -seed 5 -aoBottom $true) -inflate (-0.008)))
        # Corner dark steel column shaft
        [void]$els.Add((Make-Elem "col_$tag" @(($cx+0.5), 1.5, ($cz+0.5)) @(($cx+2.5), 5, ($cz+2.5)) (Box-Faces @(($cx+0.5),1.5,($cz+0.5)) @(($cx+2.5),5,($cz+2.5)) "dk_col" $PAL_ARMOR_DARK -seed 6) -inflate (-0.008)))
        # Prominent copper shoulder armor collar at y=5..6.5
        [void]$els.Add((Make-Elem "collar_base_$tag" @($cx, 5, $cz) @(($cx+3), 6.5, ($cz+3)) (Box-Faces @($cx,5,$cz) @(($cx+3),6.5,($cz+3)) "cu_col" $PAL_COPPER_CU -seed 7 -rivets $false) -inflate (-0.008)))
    }

    # --- 2. Symmetric Violet Arcane Rune Strips on ALL 4 Sides (N, S, E, W) ---
    $rUv = if ($on) { $uvRuneOn } else { $uvRuneOff }
    # North (-Z)
    [void]$els.Add((Make-Elem "rune_frame_n" @(6, 1.5, 1) @(10, 6, 1.5) (Box-Faces @(6,1.5,1) @(10,6,1.5) "rf_st" $PAL_STEEL_LT -seed 9)))
    [void]$els.Add((Make-Elem "rune_glow_n"  @(7, 2, 0.5) @(9, 6, 1) (Box-Faces @(7,2,0.5) @(9,6,1) "rg_dk" $PAL_ARMOR_DARK -seed 10 -overrideNorth $rUv) -light $lgt -inflate (-0.004)))
    # South (+Z)
    [void]$els.Add((Make-Elem "rune_frame_s" @(6, 1.5, 14.5) @(10, 6, 15) (Box-Faces @(6,1.5,14.5) @(10,6,15) "rf_st" $PAL_STEEL_LT -seed 9)))
    [void]$els.Add((Make-Elem "rune_glow_s"  @(7, 2, 15) @(9, 6, 15.5) (Box-Faces @(7,2,15) @(9,6,15.5) "rg_dk" $PAL_ARMOR_DARK -seed 10 -overrideSouth $rUv) -light $lgt -inflate (-0.004)))
    # West (-X)
    [void]$els.Add((Make-Elem "rune_frame_w" @(1, 1.5, 6) @(1.5, 6, 10) (Box-Faces @(1,1.5,6) @(1.5,6,10) "rf_st" $PAL_STEEL_LT -seed 9)))
    [void]$els.Add((Make-Elem "rune_glow_w"  @(0.5, 2, 7) @(1, 6, 9) (Box-Faces @(0.5,2,7) @(1,6,9) "rg_dk" $PAL_ARMOR_DARK -seed 10 -overrideWest $rUv) -light $lgt -inflate (-0.004)))
    # East (+X)
    [void]$els.Add((Make-Elem "rune_frame_e" @(14.5, 1.5, 6) @(15, 6, 10) (Box-Faces @(14.5,1.5,6) @(15,6,10) "rf_st" $PAL_STEEL_LT -seed 9)))
    [void]$els.Add((Make-Elem "rune_glow_e"  @(15, 2, 7) @(15.5, 6, 9) (Box-Faces @(15,2,7) @(15.5,6,9) "rg_dk" $PAL_ARMOR_DARK -seed 10 -overrideEast $rUv) -light $lgt -inflate (-0.004)))

    # --- 3. Raised Focus Platter & Glowing Cyan Glyph Ring (y = 6.5..8) ---
    $gUv = if ($on) { $uvGlyphOn } else { $uvGlyphOff }
    [void]$els.Add((Make-Elem "terrace_mid"   @(2.5, 6.5, 2.5) @(13.5, 7.5, 13.5) (Box-Faces @(2.5,6.5,2.5) @(13.5,7.5,13.5) "ter_dk" $PAL_ARMOR_DARK -seed 12 -rivets $true)))
    [void]$els.Add((Make-Elem "focus_platter" @(3.5, 7.5, 3.5) @(12.5, 8, 12.5) (Box-Faces @(3.5,7.5,3.5) @(12.5,8,12.5) "plat_st" $PAL_STEEL_LT -seed 14 -overrideUp $gUv) -light $lgt))

    # Central copper cradle ring + 4 upward-angled holding prongs (y=8..9.5)
    [void]$els.Add((Make-Elem "cradle_base" @(6, 8, 6) @(10, 8.5, 10) (Box-Faces @(6,8,6) @(10,8.5,10) "cr_cu" $PAL_COPPER_CU -seed 16)))
    foreach ($pr in @(@(6,6,"nw"), @(9,6,"ne"), @(6,9,"sw"), @(9,9,"se"))) {
        $px0 = [double]$pr[0]; $pz0 = [double]$pr[1]; $tag = $pr[2]
        [void]$els.Add((Make-Elem "prong_$tag" @($px0, 8.5, $pz0) @(($px0+1), 9.5, ($pz0+1)) (Box-Faces @($px0,8.5,$pz0) @(($px0+1),9.5,($pz0+1)) "pr_cu" $PAL_COPPER_CU -seed 17)))
    }

    # --- 4. 4x Tall Corner Conduit Pylons + Brass Focus Fins + Floating Amethyst Orbs ---
    $orbUv = if ($on) { $uvOrbOn } else { $uvOrbOff }
    $of = [ordered]@{ north=FaceObj $orbUv; south=FaceObj $orbUv; east=FaceObj $orbUv; west=FaceObj $orbUv; up=FaceObj $orbUv; down=FaceObj $orbUv }
    $pylons = @(
        @{ tag="nw"; x=1.25; z=1.25; finAngZ=-22.5; finX=2.5;  finZ=1.5 },
        @{ tag="ne"; x=13.25;z=1.25; finAngZ=22.5;  finX=13.0; finZ=1.5 },
        @{ tag="sw"; x=1.25; z=13.25;finAngZ=-22.5; finX=2.5;  finZ=13.5 },
        @{ tag="se"; x=13.25;z=13.25;finAngZ=22.5;  finX=13.0; finZ=13.5 }
    )
    foreach ($p in $pylons) {
        $px0 = $p.x; $pz0 = $p.z; $tag = $p.tag
        # Dark steel vertical spire (1.5 x 5.5 x 1.5)
        [void]$els.Add((Make-Elem "pylon_$tag" @($px0, 6.5, $pz0) @(($px0+1.5), 12, ($pz0+1.5)) (Box-Faces @($px0,6.5,$pz0) @(($px0+1.5),12,($pz0+1.5)) "pyl_dk" $PAL_ARMOR_DARK -seed 20)))
        # Mid copper band collar
        [void]$els.Add((Make-Elem "pband_$tag" @(($px0-0.25), 9, ($pz0-0.25)) @(($px0+1.75), 9.5, ($pz0+1.75)) (Box-Faces @(($px0-0.25),9,($pz0-0.25)) @(($px0+1.75),9.5,($pz0+1.75)) "cu_bd" $PAL_COPPER_CU -seed 21) -inflate (-0.008)))
        # Brass upper focus fin flaring cleanly INWARD at 22.5 deg toward crystal!
        $fx = $p.finX; $fz = $p.finZ
        [void]$els.Add((Make-Elem "fin_$tag" @($fx, 10.5, $fz) @(($fx+0.5), 13.5, ($fz+1)) (Box-Faces @($fx,10.5,$fz) @(($fx+0.5),13.5,($fz+1)) "fin_br" $PAL_BRASS_TRIM -seed 22) -rot @{ angle=$p.finAngZ; axis="z"; origin=@(($fx+0.25), 10.5, ($fz+0.5)) } -inflate (-0.008)))
        # Levitating violet focus orb above pylon tip (y=13.5..15)
        [void]$els.Add((Make-Elem "orb_$tag" @($px0, 13.5, $pz0) @(($px0+1.5), 15, ($pz0+1.5)) $of -rot @{ angle=45; axis="y"; origin=@(($px0+0.75), 14.25, ($pz0+0.75)) } -light $lgt))
    }

    # --- 5. Central Tilted Faceted Arcane Crystal Core (y = 9..13.5) ---
    $cUv = if ($on) { $uvCrysOn } else { $uvCrysOff }
    $ccUv = if ($on) { $uvCrysCapOn } else { $uvCrysCapOff }
    $tUv = if ($on) { $uvTipOn } else { $uvTipOff }
    $tcUv = if ($on) { $uvTipCapOn } else { $uvTipCapOff }
    $cf = [ordered]@{ north=FaceObj $cUv; south=FaceObj $cUv; east=FaceObj $cUv; west=FaceObj $cUv; up=FaceObj $ccUv; down=FaceObj $ccUv }
    $tf = [ordered]@{ north=FaceObj $tUv; south=FaceObj $tUv; east=FaceObj $tUv; west=FaceObj $tUv; up=FaceObj $tcUv; down=FaceObj $tcUv }

    # Tilt entire crystal diamond coherently around pivot (8, 11.25, 8)
    $cRot = @{ angle = -22.5; axis = "z"; origin = @(8, 11.25, 8) }
    [void]$els.Add((Make-Elem "crystal_core" @(6.75, 9.75, 6.75) @(9.25, 12.75, 9.25) $cf -rot $cRot -light $lgt))
    [void]$els.Add((Make-Elem "crystal_top"  @(7.25, 12.75, 7.25) @(8.75, 13.75, 8.75) $tf -rot $cRot -light $lgt))
    [void]$els.Add((Make-Elem "crystal_bot"  @(7.25, 8.75, 7.25) @(8.75, 9.75, 8.75) $tf -rot $cRot -light $lgt))

    # --- 6. Glowing Cyan Arcane Orbiting Halo Ring (ON only!) ---
    if ($on) {
        $hfLongNS = [ordered]@{ north=FaceObj $uvHaloLong; south=FaceObj $uvHaloLong; east=FaceObj $uvHaloEnd; west=FaceObj $uvHaloEnd; up=FaceObj $uvHaloLong; down=FaceObj $uvHaloLong }
        $hfLongEW = [ordered]@{ north=FaceObj $uvHaloEnd; south=FaceObj $uvHaloEnd; east=FaceObj $uvHaloLong; west=FaceObj $uvHaloLong; up=FaceObj (Make-UV $pHalo[0] $pHalo[1] 1 12); down=FaceObj (Make-UV $pHalo[0] $pHalo[1] 1 12) }
        # Wait: uvHaloLong is 12x1 px; for E/W up/down faces of size 0.5x6 (1x12 px), rotate UV 90 deg!
        $hfLongEW.up   = FaceObj $uvHaloLong 90
        $hfLongEW.down = FaceObj $uvHaloLong 90

        # Square inner halo ring
        [void]$els.Add((Make-Elem "halo_n" @(5, 11, 5)    @(11, 11.5, 5.5) $hfLongNS -light 12))
        [void]$els.Add((Make-Elem "halo_s" @(5, 11, 10.5) @(11, 11.5, 11)  $hfLongNS -light 12))
        [void]$els.Add((Make-Elem "halo_w" @(5, 11, 5)    @(5.5, 11.5, 11) $hfLongEW -light 12 -inflate (-0.004)))
        [void]$els.Add((Make-Elem "halo_e" @(10.5, 11, 5) @(11, 11.5, 11)  $hfLongEW -light 12 -inflate (-0.004)))
        # 45-degree rotated complete square halo -> seamless octagonal energy halo!
        $hRot = @{ angle = 45; axis = "y"; origin = @(8, 11.25, 8) }
        [void]$els.Add((Make-Elem "halo_dn" @(5, 11, 5)    @(11, 11.5, 5.5) $hfLongNS -rot $hRot -light 12 -inflate (-0.008)))
        [void]$els.Add((Make-Elem "halo_ds" @(5, 11, 10.5) @(11, 11.5, 11)  $hfLongNS -rot $hRot -light 12 -inflate (-0.008)))
        [void]$els.Add((Make-Elem "halo_dw" @(5, 11, 5)    @(5.5, 11.5, 11) $hfLongEW -rot $hRot -light 12 -inflate (-0.012)))
        [void]$els.Add((Make-Elem "halo_de" @(10.5, 11, 5) @(11, 11.5, 11)  $hfLongEW -rot $hRot -light 12 -inflate (-0.012)))
    }

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Remodel"
        textures = [ordered]@{
            "0" = "tomyen:block/enchant_synthesizer_atlas"
            "particle" = "tomyen:block/enchant_synthesizer_atlas"
        }
        elements = @($els)
        display = [ordered]@{
            gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
            ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
            fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
            thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
            firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
            firstperson_lefthand  = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        }
    }
}

$mOff = Build-EnchantSynthesizer $false
$mOn  = Build-EnchantSynthesizer $true

Audit-Model $mOff "enchant_synthesizer_off"
Audit-Model $mOn  "enchant_synthesizer_on"

$atlasPath = Join-Path $TexDir "enchant_synthesizer_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

$mOff | ConvertTo-Json -Depth 12 | Set-Content (Join-Path $ModelDir "enchant_synthesizer_off.json") -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content (Join-Path $ModelDir "enchant_synthesizer_on.json") -Encoding UTF8
Write-Host "Wrote enchant_synthesizer_off.json & enchant_synthesizer_on.json" -ForegroundColor Green
