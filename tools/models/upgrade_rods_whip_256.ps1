# ==============================================================================
# TOMYEN 256x256 Mojang Jappa Painterly Atlas Upgrade:
#   1. hexed_rod.png       (used by hexed_rod, _bent, _cast)
#   2. whiskerline_rod.png (used by whiskerline_rod, _bent, _cast)
#   3. barbel_lash.png     (used by barbel_lash, barbel_lash_in_hand)
#
# Preserves 100% EXACT normalized UV layout [0..16] across all states/variants!
# Zero model geometry edits, zero broken tips/lines/hooks/whip anchors.
# ==============================================================================
Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TEX_DIR = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"

# Paint a soft painterly cell with full margin (for 8x8 or 16x16 swatch blocks)
function Paint-SwatchCell {
    param(
        $bmp, [int]$cx, [int]$cy, [int]$size,
        [string[]]$pal, [int]$seed = 1, [bool]$sheen = $true
    )
    Paint-JappaPlate $bmp $cx $cy $size $size $pal -seed $seed -softBevel $false -diagSheen $sheen
    # Subtle inner edge lift so tiny 4x4/8x8 cells look hand-shaded, never dead flat
    if ($size -ge 6) {
        $hi = HexColor $pal[3]
        $lo = HexColor $pal[1]
        for ($i = 1; $i -lt ($size - 1); $i++) {
            Set-Px $bmp ($cx + $i) ($cy + 1) $hi
            Set-Px $bmp ($cx + $i) ($cy + $size - 2) $lo
        }
    }
}

# Read pixel color from nearest mapped cell of original image? Better: paint every
# exact 256x256 cell explicitly from our crafted Jappa palettes!
function Blend-Hex([string]$h1, [string]$h2, [double]$t) {
    $c1 = HexColor $h1; $c2 = HexColor $h2
    $r = [int][Math]::Round($c1.R + ($c2.R - $c1.R) * $t)
    $g = [int][Math]::Round($c1.G + ($c2.G - $c1.G) * $t)
    $b = [int][Math]::Round($c1.B + ($c2.B - $c1.B) * $t)
    return [System.Drawing.Color]::FromArgb(255, $r, $g, $b)
}

# ==============================================================================
# 1. hexed_rod.png (256x256)
#    Twisted gnarled dark swamp-wood shaft, tarnished bronze reel & guides,
#    glowing violet-emerald cursed runes & hex charm!
# ==============================================================================
Write-Host "`nUpgrading hexed_rod.png -> 256x256..." -ForegroundColor Cyan
$h = New-Atlas 256 256

# Exact cell grid from hexed_rod*.json (each 0.5 UV cell = 8x8 px; UV inset is +2..+6 inside cell!)
$palSwampWood = @("#1b1310", "#2d1f18", "#422e22", "#5c4230", "#785a42")
$palBronze    = @("#382815", "#594020", "#826030", "#ab8344", "#d1ab62")
$palBronzeHi  = @("#4d381c", "#73542a", "#9e773c", "#c99f54", "#edd07e")
$palVerdigris = @("#223d33", "#32594a", "#457a65", "#5e9e82", "#82c4a6")
$palBone      = @("#5c5442", "#827860", "#ada286", "#d4cbb0", "#f2ecda")
$palMoss      = @("#243616", "#3a5722", "#547d31", "#78a845", "#a9d966")
$palTwine     = @("#473924", "#6b5738", "#917850", "#b89c6c", "#dec492")
$palHexViolet = @("#2b1542", "#4e2478", "#7d3ec4", "#b269f5", "#e2b8ff")
$palHexEmer   = @("#17471d", "#297d32", "#4ad94a", "#99ff7a", "#ebffcf")
$palArcaneTip = @("#44286e", "#6d40ad", "#9d68e8", "#cb9eff", "#f4e6ff")

# Top row 8x8 cells (y=0..8): inner UV is y=2..6, x=cell+2..cell+6
#   (0,0) tip_top bright arcane violet   (8,0) tip_top highlight
Paint-SwatchCell $h 0  0 8 $palArcaneTip 1
Paint-SwatchCell $h 8  0 8 @("#6d40ad","#9d68e8","#cb9eff","#e6ccff","#ffffff") 2
#   (16,0) guide / ferrule tarnished bronze highlight
Paint-SwatchCell $h 16 0 8 $palBronzeHi 3
#   (48,0) (56,0) (64,0) (72,0) tarnished bronze reel / seat / side_plate / crank / ferrule ramp
Paint-SwatchCell $h 48 0 8 $palBronzeHi 4
Paint-SwatchCell $h 56 0 8 $palBronze 5
Paint-SwatchCell $h 64 0 8 @("#2a1e10","#453219","#634925","#856534","#a88346") 6
Paint-SwatchCell $h 72 0 8 @("#1f160c","#332413","#4d381d","#694e2a","#856638") 7
#   (88,0) eye guide: cursed violet-pink glint
Paint-SwatchCell $h 88 0 8 $palHexViolet 8
#   (128,0) (136,0) (144,0) aged bone butt / charm_bone / drum
Paint-SwatchCell $h 128 0 8 @("#827860","#ada286","#d4cbb0","#ebe4ce","#faf7eb") 9
Paint-SwatchCell $h 136 0 8 $palBone 10
Paint-SwatchCell $h 144 0 8 @("#474133","#665d48","#8a7f63","#ada282","#cfc4a4") 11
#   (168,0) (176,0) (192,0) bog moss tufts on grip & charm
Paint-SwatchCell $h 168 0 8 @("#3a5722","#547d31","#78a845","#9fcf63","#c9f089") 12
Paint-SwatchCell $h 176 0 8 $palMoss 13
Paint-SwatchCell $h 192 0 8 @("#19260f","#293d18","#3c5924","#537832","#6e9c44") 14
#   (216,0) swamp wood grip endcap
Paint-SwatchCell $h 216 0 8 $palSwampWood 15
#   (248,0) twine endcap
Paint-SwatchCell $h 248 0 8 $palTwine 16

# Second row 8x8 cells (y=8..16):
#   (0,8) twine cord hanging charm
Paint-SwatchCell $h 0  8 8 $palTwine 17
#   (32,8) (40,8) (48,8) reel knob (glowing cursed emerald-amber hex eye knob!)
Paint-SwatchCell $h 32 8 8 @("#4ad94a","#80f56c","#b8ff9e","#e0ffcf","#ffffff") 18
Paint-SwatchCell $h 40 8 8 $palHexEmer 19
Paint-SwatchCell $h 48 8 8 @("#123015","#1d4d23","#2e7035","#45994d","#64bf6c") 20
#   (72,8) (80,8) (96,8) tarnished bronze-iron hook
Paint-SwatchCell $h 72 8 8 $palBronzeHi 21
Paint-SwatchCell $h 80 8 8 $palBronze 22
Paint-SwatchCell $h 96 8 8 $palVerdigris 23

# HERO TEXTURED STRIPS:
#   5x shaft segments at x=104, 112, 120, 128, 136, y=8..40 (each 8x32 px)
#   Gnarled dark swamp wood shifting upward into cursed violet-silver bark with glowing violet-emerald runes!
for ($seg = 0; $seg -lt 5; $seg++) {
    $sx = 104 + $seg * 8
    $t = $seg / 4.0
    $rDark = Blend-Hex "#1c1411" "#38244f" $t
    $rMid1 = Blend-Hex "#33221a" "#5b3b80" $t
    $rMid2 = Blend-Hex "#4d3426" "#845cb5" $t
    $rHi   = Blend-Hex "#6e4e38" "#b896e8" $t
    $rSheen= Blend-Hex "#916f52" "#e6d4ff" $t
    for ($j = 0; $j -lt 32; $j++) {
        # Twisting gnarled woodgrain wave
        $twist = [Math]::Sin($j * 0.45 + $seg * 1.1) * 1.2
        for ($i = 0; $i -lt 8; $i++) {
            $pos = $i + $twist
            $n = (SmoothHash $i $j (20 + $seg * 7)) - 0.5
            $col = if     ($pos -lt 1.2) { $rHi }
                   elseif ($pos -lt 3.0) { if ($n -gt 0.25) { $rSheen } else { $rMid2 } }
                   elseif ($pos -lt 5.2) { if ($n -lt -0.2) { $rDark } else { $rMid1 } }
                   else                  { $rDark }
            # Bark knot / dark twist groove every 7 px
            if (($j + $i + $seg * 3) % 9 -eq 0 -and $i -ge 2 -and $i -le 6) {
                $col = Blend-Hex "#140e0c" "#29183b" $t
            }
            Set-Px $h ($sx + $i) (8 + $j) $col
        }
    }
    # Subtle bronze lashing band at bottom of each segment + glowing hex rune glyphs!
    for ($i = 0; $i -lt 8; $i++) {
        Set-Px $h ($sx + $i) 38 (HexColor "#826030")
        Set-Px $h ($sx + $i) 39 (HexColor "#594020")
    }
    $runeCol = if ($seg % 2 -eq 0) { HexColor "#8cff78" } else { HexColor "#cf82ff" }
    $runeHi  = if ($seg % 2 -eq 0) { HexColor "#e8ffd6" } else { HexColor "#f6e3ff" }
    # Crisp glowing diamond/sigil rune etched mid-segment
    Set-Px $h ($sx + 3) 18 $runeCol; Set-Px $h ($sx + 4) 18 $runeHi
    Set-Px $h ($sx + 2) 19 $runeCol; Set-Px $h ($sx + 5) 19 $runeCol
    Set-Px $h ($sx + 3) 20 $runeHi;  Set-Px $h ($sx + 4) 20 $runeCol
    # Secondary small rune tick
    Set-Px $h ($sx + 3) 29 $runeCol; Set-Px $h ($sx + 4) 30 $runeCol
}

#   bogwood grip: x=144..160, y=8..40 (16x32 px) — gnarled twisted dark swamp wood + moss crevices!
Paint-JappaPlate $h 144 8 16 32 $palSwampWood -seed 44 -woodGrain $true -softBevel $false
for ($j = 0; $j -lt 32; $j++) {
    $swirl = [int][Math]::Round([Math]::Sin($j * 0.38) * 1.4)
    $gx1 = 144 + ((4 + $swirl + 16) % 16)
    $gx2 = 144 + ((11 + $swirl + 16) % 16)
    Set-Px $h $gx1 (8 + $j) (HexColor "#18100c")
    Set-Px $h ($gx2) (8 + $j) (HexColor "#241913")
    if ($j % 6 -eq 2) { Set-Px $h (144 + (($j * 3) % 14)) (8 + $j) (HexColor "#547d31") }
    if ($j % 9 -eq 4) { Set-Px $h (144 + (($j * 5) % 14)) (8 + $j) (HexColor "#78a845") }
}
# Subtle glowing violet hex-vein curving down grip
for ($j = 10; $j -lt 24; $j++) {
    $vx = 144 + 7 + [int][Math]::Round([Math]::Sin($j * 0.5) * 2.0)
    Set-Px $h $vx (8 + $j) (HexColor $(if ($j % 3 -eq 0) { "#c47dff" } else { "#7d3ec4" }))
}

#   twine wrap: x=160..176, y=8..16 (16x8 px) — diagonal braided hemp cord + antique bronze edge stitch!
for ($j = 0; $j -lt 8; $j++) {
    for ($i = 0; $i -lt 16; $i++) {
        $p = ($i + $j * 2) % 6
        $col = switch ($p) {
            0 { "#dec492" }
            1 { "#b89c6c" }
            2 { "#917850" }
            3 { "#6b5738" }
            4 { "#473924" }
            default { "#826030" }
        }
        Set-Px $h (160 + $i) (8 + $j) (HexColor $col)
    }
}

#   cursed line: x=176..184, y=8..16 (8x8 px) — shimmering pale violet-emerald silk line!
for ($j = 0; $j -lt 8; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        $c = if (($i + $j) % 4 -eq 0) { "#dcffbd" }
             elseif (($i + $j) % 2 -eq 0) { "#a9e894" }
             else { "#b99cf2" }
        Set-Px $h (176 + $i) (8 + $j) (HexColor $c)
    }
}

#   glow hex-eye: x=184..192, y=8..16 (8x8 px) — blazing cursed emerald core w/ violet arcane iris ring!
$eyePal = @("#5e2899", "#3ba33a", "#78f259", "#caff9e", "#ffffff")
Paint-GlowCore $h 184 8 8 8 $eyePal
# Dark vertical pupil slit in center for menacing hag-eye personality!
Set-Px $h 187 10 (HexColor "#250f3d"); Set-Px $h 188 10 (HexColor "#250f3d")
Set-Px $h 187 11 (HexColor "#160726"); Set-Px $h 188 11 (HexColor "#250f3d")
Set-Px $h 187 12 (HexColor "#160726"); Set-Px $h 188 12 (HexColor "#250f3d")
Set-Px $h 187 13 (HexColor "#250f3d"); Set-Px $h 188 13 (HexColor "#250f3d")
Set-Px $h 186 10 (HexColor "#ffffff") # crisp glint

$h.Save("$TEX_DIR\hexed_rod.png", [System.Drawing.Imaging.ImageFormat]::Png)
$h.Dispose()
Write-Host "Saved hexed_rod.png (256x256)" -ForegroundColor Green


# ==============================================================================
# 2. whiskerline_rod.png (256x256)
#    Rich oiled cedar & woven river-reed grip, gleaming brass & copper geared
#    catfish reel, glowing pearlescent catfish-whisker tip & brass line guides!
# ==============================================================================
Write-Host "`nUpgrading whiskerline_rod.png -> 256x256..." -ForegroundColor Cyan
$w = New-Atlas 256 256

$palCedar     = @("#381f12", "#59321c", "#824b2a", "#ad6a3e", "#d4905c")
$palReed      = @("#5c5228", "#85773c", "#b09e54", "#d6c576", "#f2e6a2")
$palBrass     = @("#4f3510", "#825a1e", "#b58330", "#e0b34c", "#fae084")
$palCopper    = @("#472014", "#703420", "#9e4d30", "#cc7049", "#f0a075")
$palSteelRod  = @("#242a33", "#384252", "#505d73", "#70809c", "#9ab0cf")
$palPearlWhsk = @("#5e7878", "#85a6a3", "#b4d4cc", "#dcf2e9", "#f7fffa")
$palHookBrass = @("#523a14", "#825f24", "#b88a38", "#e3bc5b", "#fff09c")

# Top row 8x8 cells (y=0..8):
#   (0,0) eye guide: gleaming pearlescent gold-brass eye!
Paint-SwatchCell $w 0  0 8 @("#b58330","#e0b34c","#fae084","#fff7cc","#ffffff") 1
#   (8,0) (16,0) (24,0) (32,0) gleaming brass & copper geared reel / ferrule / crank / guides / claw prongs!
Paint-SwatchCell $w 8  0 8 $palBrass 2
Paint-SwatchCell $w 16 0 8 $palCopper 3
Paint-SwatchCell $w 24 0 8 @("#3d250d","#633e18","#8f5b24","#bd7d36","#e3a554") 4
Paint-SwatchCell $w 32 0 8 @("#6e4c16","#a37426","#d6a03c","#f5cb62","#ffeda6") 5
#   (56,0) oiled cedar grip endcap
Paint-SwatchCell $w 56 0 8 $palCedar 6
#   (168,0) (176,0) (184,0) wooden crank knob (warm oiled cedar/brass!)
Paint-SwatchCell $w 168 0 8 @("#824b2a","#ad6a3e","#d4905c","#edb685","#ffe0bd") 7
Paint-SwatchCell $w 176 0 8 $palCedar 8
Paint-SwatchCell $w 184 0 8 @("#26140b","#3d2112","#57311b","#754528","#945a36") 9
#   (208,0) (216,0) (232,0) gleaming brass/copper fishhook
Paint-SwatchCell $w 208 0 8 $palHookBrass 10
Paint-SwatchCell $w 216 0 8 $palBrass 11
Paint-SwatchCell $w 232 0 8 $palCopper 12

# HERO TEXTURED STRIPS:
#   steel (x=240..248, y=0..32, 8x32 px) — smooth burnished gunmetal-steel rod upper shaft w/ clean brass ferrule bands!
for ($j = 0; $j -lt 32; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        $col = if     ($i -le 1) { $palSteelRod[4] }
               elseif ($i -le 3) { $palSteelRod[3] }
               elseif ($i -le 5) { $palSteelRod[2] }
               else              { $palSteelRod[1] }
        # Clean wide brass ferrule ring only at top & bottom joints (calm readable Jappa metal!)
        if ($j -le 2 -or $j -ge 30) { $col = $palBrass[[Math]::Min(4, 4 - [int]($i / 2))] }
        elseif ($j -eq 15 -or $j -eq 16) { $col = $palSteelRod[4] }
        Set-Px $w (240 + $i) $j (HexColor $col)
    }
}
#   steel_dark (x=248..256, y=0..32, 8x32 px) — sleek dark blued-steel lower shaft w/ single gleaming brass band!
for ($j = 0; $j -lt 32; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        $col = if     ($i -le 1) { $palSteelRod[3] }
               elseif ($i -le 3) { $palSteelRod[2] }
               elseif ($i -le 5) { $palSteelRod[1] }
               else              { $palSteelRod[0] }
        if ($j -ge 29) { $col = $palBrass[[Math]::Min(4, 4 - [int]($i / 2))] }
        elseif ($j -eq 14) { $col = $palCopper[2] }
        Set-Px $w (248 + $i) $j (HexColor $col)
    }
}

#   leather grip (x=0..32, y=8..24, 32x16 px) — rich oiled cedar wood slats laced with woven river-reed cord!
Paint-JappaPlate $w 0 8 32 16 $palCedar -seed 42 -woodGrain $true -softBevel $false
for ($j = 0; $j -lt 16; $j++) {
    $isReed = ($j -eq 3 -or $j -eq 4 -or $j -eq 11 -or $j -eq 12)
    $isSeam = ($j -eq 2 -or $j -eq 5 -or $j -eq 10 -or $j -eq 13)
    for ($i = 0; $i -lt 32; $i++) {
        if ($isReed) {
            # Crisp woven river-reed crosshatch!
            $weave = (($i + $j * 2) % 4)
            $rc = switch ($weave) { 0 { "#f2e6a2" } 1 { "#d6c576" } 2 { "#b09e54" } default { "#85773c" } }
            Set-Px $w $i (8 + $j) (HexColor $rc)
        } elseif ($isSeam) {
            Set-Px $w $i (8 + $j) (HexColor "#29160c")
        }
    }
}
# Brass nail rivets along cedar grip edge
foreach ($rx in @(3, 11, 19, 27)) {
    Set-Px $w $rx 15 (HexColor "#e0b34c")
    Set-Px $w ($rx + 1) 15 (HexColor "#825a1e")
}

#   wound spool & guide wraps (x=32..64, y=8..24, 32x16 px) — glowing pearlescent catfish-whisker spool coils!
for ($j = 0; $j -lt 16; $j++) {
    $band = $j % 4
    for ($i = 0; $i -lt 32; $i++) {
        $shimmer = [Math]::Sin($i * 0.45 + $j * 0.6)
        $col = if ($band -eq 0) {
            if ($shimmer -gt 0.3) { "#f7fffa" } else { "#dcf2e9" }
        } elseif ($band -eq 1) {
            if ($shimmer -gt 0.2) { "#b8e6e0" } else { "#b4d4cc" }
        } elseif ($band -eq 2) {
            if ($shimmer -gt 0.4) { "#94dbd8" } else { "#85a6a3" }
        } else {
            "#5e7878"
        }
        # Brass micro-binding glint
        if ($i -eq 0 -or $i -eq 31) { $col = $palBrass[2] }
        Set-Px $w (32 + $i) (8 + $j) (HexColor $col)
    }
}

#   barbel (x=64..72, y=8..40, 8x32 px) — iridescent pearlescent catfish whisker strand w/ teal ring nodes!
for ($j = 0; $j -lt 32; $j++) {
    $ring = ($j % 6 -eq 5)
    for ($i = 0; $i -lt 8; $i++) {
        $col = if ($ring) {
            if ($i -le 3) { "#7fd9cc" } else { "#4d7d78" }
        } else {
            switch ($i) {
                0 { "#f7fffa" }
                1 { "#dcf2e9" }
                2 { "#dcf2e9" }
                3 { "#b4d4cc" }
                4 { "#b4d4cc" }
                5 { "#85a6a3" }
                6 { "#6c8c89" }
                default { "#516e6c" }
            }
        }
        Set-Px $w (64 + $i) (8 + $j) (HexColor $col)
    }
}

#   line (x=72..80, y=8..16, 8x8 px) — glowing pearlescent-teal whisker line!
for ($j = 0; $j -lt 8; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        $c = if (($i + $j) % 4 -eq 0) { "#f2fffb" }
             elseif (($i + $j) % 2 -eq 0) { "#b8f0e4" }
             else { "#7dc7bd" }
        Set-Px $w (72 + $i) (8 + $j) (HexColor $c)
    }
}

$w.Save("$TEX_DIR\whiskerline_rod.png", [System.Drawing.Imaging.ImageFormat]::Png)
$w.Dispose()
Write-Host "Saved whiskerline_rod.png (256x256)" -ForegroundColor Green


# ==============================================================================
# 3. barbel_lash.png (256x256)
#    Carved bone & walnut handle with gleaming brass ferrules, braided
#    iridescent catfish-barbel whip cord with luminous blue-teal tips!
# ==============================================================================
Write-Host "`nUpgrading barbel_lash.png -> 256x256..." -ForegroundColor Cyan
$b = New-Atlas 256 256

$palWalnut   = @("#24150e", "#3d2417", "#5c3723", "#805034", "#a8704c")
$palCarvBone = @("#695f4d", "#948870", "#bfb49b", "#dfd7c2", "#f5f0e3")
$palBrassF   = @("#4d330e", "#7d551b", "#b07c2c", "#dbb048", "#fae07f")
$palIrisCord = @("#244c59", "#377382", "#58a6ad", "#8ce0db", "#d8fffc")
$palIrisTip  = @("#1d5f78", "#2d92ad", "#4fd1de", "#9bf7f7", "#e8ffff")

# Exact 16x16 swatch cells from barbel_lash*.json (inner UV is +4..+12 inside each 16x16 cell!)
# Row 0 (y=0..16):
#   (48,0) grip endcap dark carved walnut
Paint-SwatchCell $b 48  0 16 $palWalnut 1
#   (96,0) (112,0) (128,0) (144,0) gleaming brass ferrule/collar/knot/band ramp!
Paint-SwatchCell $b 96  0 16 @("#b07c2c","#dbb048","#fae07f","#fff2b8","#ffffff") 2
Paint-SwatchCell $b 112 0 16 $palBrassF 3
Paint-SwatchCell $b 128 0 16 @("#33220a","#543812","#78521c","#9e6f28","#c7923a") 4
Paint-SwatchCell $b 144 0 16 $palIrisTip 5 # luminous teal-blue knot tip accent!
#   (176,0) (192,0) (208,0) carved bone & walnut catfish head/snout/gill ramp!
Paint-SwatchCell $b 176 0 16 @("#948870","#bfb49b","#dfd7c2","#ede8d8","#faf7ef") 6
Paint-SwatchCell $b 192 0 16 $palWalnut 7
Paint-SwatchCell $b 208 0 16 @("#1a0f0a","#2e1b11","#472a1c","#663f2b","#87563c") 8

# Row 1 (y=16..32):
#   (16,16) head belly carved bone w/ soft warm ivory grain & carved seam
Paint-JappaPlate $b 16 16 16 16 $palCarvBone -seed 91 -woodGrain $true -softBevel $true
for ($i = 18; $i -lt 30; $i += 3) { Set-Px $b $i 22 (HexColor "#948870"); Set-Px $b $i 23 (HexColor "#f5f0e3") }
#   (32,16) snout bottom bone shadow w/ carved tooth/gill lines
Paint-JappaPlate $b 32 16 16 16 @("#52493b","#736754","#968871","#baab92","#d9ccb4") -seed 95 -softBevel $true
for ($i = 34; $i -lt 46; $i += 3) { Set-Px $b $i 21 (HexColor "#52493b") }
#   (80,16) (112,16) whisker wrap caps: iridescent blue-teal!
Paint-SwatchCell $b 80  16 16 $palIrisCord 11
Paint-SwatchCell $b 112 16 16 $palIrisTip 12
#   (144,16) bright eye white w/ warm glint
Paint-SwatchCell $b 144 16 16 @("#cfc7b4","#e6e0d2","#f5f2e8","#fcfaf2","#ffffff") 13
#   (160,16) dark pupil
Paint-SwatchCell $b 160 16 16 @("#05070a","#0b0e14","#131821","#1d2430","#283242") 14
#   (176,16) mouth cavity dark carved walnut
Paint-SwatchCell $b 176 16 16 @("#0d0806","#170e0b","#241712","#36231b","#4a3126") 15

# HERO TEXTURED PANELS:
#   head skin (x=0..64, y=32..64, 64x32 px) — carved walnut & aged ivory bone catfish head w/ brass-trimmed ridges!
Paint-JappaPlate $b 0 32 64 32 $palWalnut -seed 61 -woodGrain $true -softBevel $false
for ($j = 0; $j -lt 32; $j++) {
    for ($i = 0; $i -lt 64; $i++) {
        # Carved ivory bone dorsal ridge running smoothly down center
        if ($j -ge 4 -and $j -le 11) {
            $bv = if ($j -eq 4 -or $j -eq 11) { $palCarvBone[1] } elseif ($j -le 7) { $palCarvBone[3] } else { $palCarvBone[2] }
            if ($i % 8 -eq 0) { $bv = $palBrassF[3] }
            Set-Px $b $i (32 + $j) (HexColor $bv)
        }
        # Brass-riveted cheek band accents
        if ($j -eq 22 -or $j -eq 23) {
            $bc = if ($j -eq 22) { $palBrassF[3] } else { $palBrassF[1] }
            Set-Px $b $i (32 + $j) (HexColor $bc)
        }
    }
}
# Crisp teal-blue catfish scale shimmer dots flanking ridge
for ($i = 4; $i -lt 60; $i += 6) {
    Set-Px $b $i 46 (HexColor "#58a6ad"); Set-Px $b ($i + 1) 46 (HexColor "#8ce0db")
    Set-Px $b ($i + 2) 50 (HexColor "#377382")
}

#   brass ferrule / knot (x=64..96, y=32..64, 32x32 px) — sculpted gleaming brass ferrule w/ teal gem inlay & rivets!
Paint-JappaPlate $b 64 32 32 32 $palBrassF -seed 73 -rivets $true -softBevel $true -diagSheen $true
# Luminous iridescent teal inlay ring wrapping around ferrule waist
for ($j = 12; $j -le 19; $j++) {
    for ($i = 2; $i -lt 30; $i++) {
        $col = if ($j -eq 12 -or $j -eq 19) { "#2d1e08" }
               elseif ($j -eq 14 -or $j -eq 15) { if (($i + $j) % 3 -eq 0) { "#e8ffff" } else { "#8ce0db" } }
               elseif ($j -eq 16) { "#4fd1de" }
               else { "#2d92ad" }
        Set-Px $b (64 + $i) (32 + $j) (HexColor $col)
    }
}
# Subtle vertical brass fluting lines top & bottom
for ($i = 4; $i -lt 28; $i += 4) {
    for ($j = 3; $j -lt 11; $j++) { Set-Px $b (64 + $i) (32 + $j) (HexColor "#7d551b") }
    for ($j = 21; $j -lt 29; $j++) { Set-Px $b (64 + $i) (32 + $j) (HexColor "#4d330e") }
}

#   braid grip (x=192..224, y=16..80, 32x64 px) — braided carved walnut & aged bone leather diamond plait!
for ($j = 0; $j -lt 64; $j++) {
    for ($i = 0; $i -lt 32; $i++) {
        $d1 = ($i + $j) % 12
        $d2 = ($i - $j + 128) % 12
        if ($d1 -lt 3 -or $d2 -lt 3) {
            $col = if ($d1 -eq 1 -or $d2 -eq 1) { "#a8704c" }
                   elseif ($d1 -eq 0 -or $d2 -eq 0) { "#805034" }
                   else { "#5c3723" }
        } elseif ($d1 -eq 6 -and $d2 -eq 6) {
            # Tiny carved bone/brass bead at diamond center!
            $col = "#dbb048"
        } else {
            $col = if (($i + $j) % 2 -eq 0) { "#2d1a11" } else { "#1f120b" }
        }
        # Subtle brass micro-wire seam down edges
        if ($i -eq 0 -or $i -eq 31) { $col = "#b07c2c" }
        Set-Px $b (192 + $i) (16 + $j) (HexColor $col)
    }
}

#   barbel whip cord (x=224..240, y=16..80, 16x64 px) — SMOOTH BRAIDED IRIDESCENT CATFISH-BARBEL WHIP CORD w/ luminous blue-teal tips!
for ($j = 0; $j -lt 64; $j++) {
    $fade = $j / 63.0
    $isRing = ($j % 10 -eq 9)
    for ($i = 0; $i -lt 16; $i++) {
        $plait = (($i + $j) % 8)
        if ($isRing) {
            # Iridescent gleaming teal-blue ring band
            $col = if ($i -le 5) { "#e8ffff" } elseif ($i -le 11) { "#5de0ed" } else { "#246e82" }
        } else {
            # Smooth pearlescent carved bone -> luminous cyan-teal along lash (soft Jappa contrast!)
            $base = if     ($plait -lt 2) { Blend-Hex "#f2ede0" "#d8fffc" $fade }
                    elseif ($plait -lt 5) { Blend-Hex "#d9d0ba" "#98e8e4" $fade }
                    else                  { Blend-Hex "#b3a890" "#5bc4d1" $fade }
            # Soft cylindrical shading
            if ($i -le 2) { $base = Blend-Hex ("#{0:x2}{1:x2}{2:x2}" -f $base.R,$base.G,$base.B) "#ffffff" 0.22 }
            elseif ($i -ge 13) { $base = Blend-Hex ("#{0:x2}{1:x2}{2:x2}" -f $base.R,$base.G,$base.B) "#204d5e" 0.35 }
            Set-Px $b (224 + $i) (16 + $j) $base
            continue
        }
        Set-Px $b (224 + $i) (16 + $j) (HexColor $col)
    }
}

$b.Save("$TEX_DIR\barbel_lash.png", [System.Drawing.Imaging.ImageFormat]::Png)
$b.Dispose()
Write-Host "Saved barbel_lash.png (256x256)" -ForegroundColor Green
