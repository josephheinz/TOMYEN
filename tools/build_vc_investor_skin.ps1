# ==============================================================================
# TOMYEN Mob Skin Builder: Angry VC Investor ("Sand Hill Road Tech Bro")
# Standard 64x64 Minecraft Classic Player Skin with full 3D outer layers:
#   - HAT: Slicked-back chestnut hair volume + dark wayfarer sunglasses
#   - JACKET: Quilted navy Patagonia fleece vest + collar + zipper + emerald mountain logo
#   - SLEEVES: Rolled sky-blue Oxford cuffs + gold smartwatch on left wrist
#   - PANTS: Khaki cuff hems + brown suede loafers with white soles
# Matches Concept A (vc_investor_concept_a_techbro) in authentic Mojang Jappa style!
# ==============================================================================
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$outSkin    = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\entity\datacenter\vc_investor.png"
$outPreview = "C:\Users\unima\.gemini\antigravity\brain\6a6ca313-3848-4b7d-8860-57a129ce9028\vc_investor_skin_preview.png"

function Hex([string]$h, [int]$a = 255) {
    $h = $h.TrimStart('#')
    return [System.Drawing.Color]::FromArgb($a, [Convert]::ToInt32($h.Substring(0,2),16), [Convert]::ToInt32($h.Substring(2,2),16), [Convert]::ToInt32($h.Substring(4,2),16))
}
function Px($b, [int]$x, [int]$y, $c) {
    if ($x -ge 0 -and $y -ge 0 -and $x -lt $b.Width -and $y -lt $b.Height) { $b.SetPixel($x, $y, $c) }
}
function Fill($b, [int]$x, [int]$y, [int]$w, [int]$h, $c) {
    for ($j = 0; $j -lt $h; $j++) { for ($i = 0; $i -lt $w; $i++) { Px $b ($x+$i) ($y+$j) $c } }
}

# Mojang Jappa Hue-Shifted Palettes (Concept A: Sand Hill Road Tech Bro)
$SKIN0 = Hex "#a66c4c"; $SKIN1 = Hex "#c4845e"; $SKIN2 = Hex "#d99d77"; $SKIN3 = Hex "#e8b490"; $SKIN4 = Hex "#f2c6a6"
$HAIR0 = Hex "#2e1b10"; $HAIR1 = Hex "#472b18"; $HAIR2 = Hex "#613d22"; $HAIR3 = Hex "#7d5130"; $HAIR4 = Hex "#96653e"
$SHAD0 = Hex "#0d1016"; $SHAD1 = Hex "#1a202b"; $SHAD2 = Hex "#2c3647"; $SHAD3 = Hex "#4a5970"
$VEST0 = Hex "#162033"; $VEST1 = Hex "#1f2e47"; $VEST2 = Hex "#2b3f5e"; $VEST3 = Hex "#3a5378"; $VEST4 = Hex "#4d6a94"
$ZIP0  = Hex "#576273"; $ZIP1  = Hex "#8b98ab"; $ZIP2  = Hex "#c4d0e0"
$SHRT0 = Hex "#688eb5"; $SHRT1 = Hex "#83acd4"; $SHRT2 = Hex "#9ec4e8"; $SHRT3 = Hex "#b9daf7"; $SHRT4 = Hex "#d6ecff"
$KHAK0 = Hex "#7a6445"; $KHAK1 = Hex "#997f59"; $KHAK2 = Hex "#b59a70"; $KHAK3 = Hex "#cbb289"; $KHAK4 = Hex "#dec8a2"
$BELT0 = Hex "#382114"; $BELT1 = Hex "#52321e"; $BELT2 = Hex "#6e452b"
$GOLD0 = Hex "#87621a"; $GOLD1 = Hex "#bd8f2c"; $GOLD2 = Hex "#e6be4c"; $GOLD3 = Hex "#fae078"
$SHOE0 = Hex "#422414"; $SHOE1 = Hex "#633820"; $SHOE2 = Hex "#824c2c"; $SHOE3 = Hex "#9e613c"
$SOLE0 = Hex "#b8c0c9"; $SOLE1 = Hex "#e6ebf0"; $SOLE2 = Hex "#f7fafc"
$EMER0 = Hex "#1b7a46"; $EMER1 = Hex "#2ec46b"; $WHT0  = Hex "#f0f5fa"
$EYE_W = Hex "#f0f2f5"; $EYE_I = Hex "#29405c"; $MOUTH = Hex "#7a422e"

$bmp = New-Object System.Drawing.Bitmap(64, 64, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [System.Drawing.Graphics]::FromImage($bmp)
$g.Clear([System.Drawing.Color]::Transparent)
$g.Dispose()

# ==============================================================================
# 1. HEAD BASE (0,0 .. 31,15)
# ==============================================================================
# Top (8,0 8x8): Slicked-back chestnut hair with subtle combed streaks
Fill $bmp 8 0 8 8 $HAIR2
for ($i = 0; $i -lt 8; $i++) {
    for ($j = 0; $j -lt 8; $j++) {
        $c = if (($i % 2 -eq 0) -and ($j -ge 1 -and $j -le 6)) { $HAIR3 } elseif ($j -eq 0 -or $j -eq 7) { $HAIR1 } else { $HAIR2 }
        if (($i -eq 3 -or $i -eq 4) -and $j -ge 2 -and $j -le 5) { $c = $HAIR4 }
        Px $bmp (8+$i) $j $c
    }
}
# Bottom (16,0 8x8): Chin underside
Fill $bmp 16 0 8 8 $SKIN1
Fill $bmp 17 1 6 6 $SKIN2
Fill $bmp 16 6 8 2 $HAIR0 # nape edge

# Front Face (8,8 8x8): Angry Tech Bro!
Fill $bmp 8 8 8 8 $SKIN3
# Cheek/jaw shading & warm forehead highlight
for ($i = 0; $i -lt 8; $i++) { Px $bmp (8+$i) 15 $SKIN1 }
for ($j = 8; $j -lt 16; $j++) { Px $bmp 8 $j $SKIN2; Px $bmp 15 $j $SKIN2 }
Fill $bmp 10 9 4 2 $SKIN4
# Hairline along top of forehead (widow's peak / swept back)
Fill $bmp 8 8 8 1 $HAIR1
Px $bmp 8 9 $HAIR1; Px $bmp 15 9 $HAIR1
Px $bmp 11 8 $HAIR2; Px $bmp 12 8 $HAIR2
# Angry furrowed V-shaped eyebrows (row 10-11)!
Px $bmp 9 10 $HAIR0; Px $bmp 10 10 $HAIR0; Px $bmp 10 11 $HAIR1
Px $bmp 14 10 $HAIR0; Px $bmp 13 10 $HAIR0; Px $bmp 13 11 $HAIR1
# Subtle brow crease shadow between eyes
Px $bmp 11 11 $SKIN1; Px $bmp 12 11 $SKIN1
# Angry glaring eyes underneath sunglasses (row 12)
Px $bmp 9 12 $EYE_W; Px $bmp 10 12 $EYE_I
Px $bmp 13 12 $EYE_I; Px $bmp 14 12 $EYE_W
# Subtle nose bridge & tip
Px $bmp 11 12 $SKIN2; Px $bmp 12 12 $SKIN2
Px $bmp 11 13 $SKIN1; Px $bmp 12 13 $SKIN1
# Stern downturned scowling mouth (row 14)
Px $bmp 10 14 $MOUTH; Px $bmp 11 14 $MOUTH; Px $bmp 12 14 $MOUTH; Px $bmp 13 14 $MOUTH
Px $bmp 10 15 $SKIN0; Px $bmp 13 15 $SKIN0

# Right Side of Head (0,8 8x8) & Left Side of Head (16,8 8x8)
foreach ($sx in @(0, 16)) {
    Fill $bmp $sx 8 8 8 $HAIR2
    for ($j = 8; $j -lt 16; $j++) {
        for ($i = 0; $i -lt 8; $i++) {
            $c = if ($j -eq 8) { $HAIR3 } elseif ((($i + $j) % 3) -eq 0) { $HAIR1 } else { $HAIR2 }
            Px $bmp ($sx+$i) $j $c
        }
    }
    # Side skin / ear / sideburn fade (front edge is x=7 on Right side [0..7], x=0 on Left side [16..23])
    if ($sx -eq 0) {
        Fill $bmp 4 11 4 5 $SKIN3
        Fill $bmp 4 14 4 2 $SKIN2
        Px $bmp 4 11 $HAIR1; Px $bmp 4 12 $HAIR1 # clean sideburn
        Px $bmp 5 12 $SKIN2; Px $bmp 5 13 $SKIN1 # ear shading
        Px $bmp 7 9 $SKIN3; Px $bmp 7 10 $SKIN3; Px $bmp 6 10 $SKIN2
    } else {
        Fill $bmp 16 11 4 5 $SKIN3
        Fill $bmp 16 14 4 2 $SKIN2
        Px $bmp 19 11 $HAIR1; Px $bmp 19 12 $HAIR1 # clean sideburn
        Px $bmp 18 12 $SKIN2; Px $bmp 18 13 $SKIN1 # ear shading
        Px $bmp 16 9 $SKIN3; Px $bmp 16 10 $SKIN3; Px $bmp 17 10 $SKIN2
    }
}

# Back of Head (24,8 8x8): Clean tapered barbershop back fade!
Fill $bmp 24 8 8 7 $HAIR2
for ($j = 8; $j -lt 15; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        $c = if ($j -le 9) { $HAIR3 } elseif ($j -ge 13) { $HAIR1 } elseif (($i % 2) -eq 0) { $HAIR2 } else { $HAIR1 }
        Px $bmp (24+$i) $j $c
    }
}
Fill $bmp 25 15 6 1 $SKIN2 # clean neck hairline
Px $bmp 24 15 $HAIR0; Px $bmp 31 15 $HAIR0

# ==============================================================================
# 2. HAT OUTER LAYER (32,0 .. 63,15) — 3D Slicked Hair + Dark Wayfarer Shades!
# ==============================================================================
# Top hair quiff volume (40,0 8x8)
Fill $bmp 40 0 8 7 $HAIR3
for ($i = 0; $i -lt 8; $i++) {
    Px $bmp (40+$i) 0 $HAIR2
    if ($i -ge 2 -and $i -le 5) { Px $bmp (40+$i) 1 $HAIR4; Px $bmp (40+$i) 2 $HAIR4 }
    if ($i % 2 -eq 1) { Px $bmp (40+$i) 4 $HAIR2; Px $bmp (40+$i) 5 $HAIR2 }
}
# Front (40,8 8x8): Swept hair fringe on row 8 + Sleek Dark Wayfarer Shades on rows 11..12!
Fill $bmp 40 8 8 1 $HAIR2
Px $bmp 42 8 $HAIR4; Px $bmp 43 8 $HAIR4; Px $bmp 44 8 $HAIR3
Px $bmp 40 9 $HAIR1; Px $bmp 47 9 $HAIR1
# Wayfarer sunglasses bridge & chunky frames (rows 11..12, leaving angry brows on row 10 visible!)
Px $bmp 40 11 $SHAD0; Px $bmp 41 11 $SHAD1; Px $bmp 42 11 $SHAD1; Px $bmp 43 11 $SHAD0
Px $bmp 44 11 $SHAD0; Px $bmp 45 11 $SHAD1; Px $bmp 46 11 $SHAD1; Px $bmp 47 11 $SHAD0
Px $bmp 41 12 $SHAD0; Px $bmp 42 12 $SHAD2; Px $bmp 45 12 $SHAD0; Px $bmp 46 12 $SHAD2
# Crisp diagonal lens specular gleam!
Px $bmp 41 11 $SHAD3; Px $bmp 45 11 $SHAD3

# Right Side Hat (32,8 8x8): Hair cap + sunglasses temple arm hooking over ear!
Fill $bmp 32 8 7 3 $HAIR2
Fill $bmp 32 8 7 1 $HAIR3
Px $bmp 39 11 $SHAD0; Px $bmp 38 11 $SHAD1; Px $bmp 37 11 $SHAD1; Px $bmp 36 11 $SHAD0; Px $bmp 35 12 $SHAD0

# Left Side Hat (48,8 8x8): Hair cap + sunglasses temple arm hooking over ear!
Fill $bmp 49 8 7 3 $HAIR2
Fill $bmp 49 8 7 1 $HAIR3
Px $bmp 48 11 $SHAD0; Px $bmp 49 11 $SHAD1; Px $bmp 50 11 $SHAD1; Px $bmp 51 11 $SHAD0; Px $bmp 52 12 $SHAD0

# Back Hat (56,8 8x8): Upper hair volume
Fill $bmp 56 8 8 4 $HAIR2
Fill $bmp 56 8 8 1 $HAIR3

# ==============================================================================
# 3. TORSO BASE (16,16 .. 39,31) — Crisp Sky-Blue Oxford Button-Down + Leather Belt
# ==============================================================================
# Top (20,16 8x4) & Bottom (28,16 8x4)
Fill $bmp 20 16 8 4 $SHRT2
Fill $bmp 22 16 4 3 $SKIN2 # neck base
Fill $bmp 28 16 8 4 $KHAK1

# Front (20,20 8x12): Oxford shirt + open collar + center buttons + belt at row 11
Fill $bmp 20 20 8 11 $SHRT2
for ($j = 0; $j -lt 11; $j++) {
    Px $bmp 20 (20+$j) $SHRT1; Px $bmp 27 (20+$j) $SHRT1
    Px $bmp 23 (20+$j) $SHRT3; Px $bmp 24 (20+$j) $SHRT1 # button placket
    if ($j -gt 1 -and ($j % 2 -eq 1)) { Px $bmp 23 (20+$j) $SHRT4 } # shirt buttons
}
# Open V-neck collar showing neck skin
Px $bmp 23 20 $SKIN2; Px $bmp 24 20 $SKIN2
Px $bmp 23 21 $SKIN1; Px $bmp 24 21 $SKIN2
Px $bmp 22 20 $SHRT4; Px $bmp 25 20 $SHRT4 # crisp collar tips
Px $bmp 22 21 $SHRT3; Px $bmp 25 21 $SHRT3
# Dark brown leather belt + brass buckle on row 11 (y=31)
Fill $bmp 20 31 8 1 $BELT1
Px $bmp 20 31 $BELT0; Px $bmp 27 31 $BELT0
Px $bmp 23 31 $GOLD2; Px $bmp 24 31 $GOLD1

# Sides (16,20 4x12 & 28,20 4x12) + Back (32,20 8x12)
Fill $bmp 16 20 4 11 $SHRT1; Fill $bmp 16 31 4 1 $BELT1
Fill $bmp 28 20 4 11 $SHRT1; Fill $bmp 28 31 4 1 $BELT1
Fill $bmp 32 20 8 11 $SHRT2; Fill $bmp 32 31 8 1 $BELT1
for ($i = 0; $i -lt 8; $i++) { Px $bmp (32+$i) 20 $SHRT3 }

# ==============================================================================
# 4. JACKET OUTER LAYER (16,32 .. 39,47) — Iconic Quilted Navy Patagonia Vest!
# ==============================================================================
# Top shoulders of vest (20,32 8x4)
Fill $bmp 20 32 8 4 $VEST2
Fill $bmp 22 32 4 3 ([System.Drawing.Color]::Transparent) # open neck hole
Px $bmp 21 32 $VEST3; Px $bmp 26 32 $VEST3
Px $bmp 21 35 $VEST1; Px $bmp 26 35 $VEST1

# Front of Vest (20,36 8x11, leaving y=47 transparent so leather belt & buckle pop cleanly!)
for ($j = 0; $j -lt 11; $j++) {
    $isQuilt = ($j -ge 2 -and ($j % 2 -eq 0))
    for ($i = 0; $i -lt 8; $i++) {
        # Leave open V-collar at top center so sky-blue Oxford collar shows!
        if ($j -eq 0 -and ($i -eq 3 -or $i -eq 4)) { continue }
        if ($j -eq 1 -and ($i -eq 3 -or $i -eq 4)) { continue }
        $c = if ($isQuilt) { $VEST1 } elseif ($j -eq 10) { $VEST0 } elseif ($i -eq 0 -or $i -eq 7) { $VEST1 } else { $VEST2 }
        if (-not $isQuilt -and ($i -eq 1 -or $i -eq 2 -or $i -eq 5 -or $i -eq 6) -and $j -lt 9) { $c = $VEST3 }
        Px $bmp (20+$i) (36+$j) $c
    }
}
# High stand-up vest collar lapels framing the open V
Px $bmp 22 36 $VEST3; Px $bmp 25 36 $VEST3
Px $bmp 22 37 $VEST4; Px $bmp 25 37 $VEST4
# Center silver zipper + pull tab!
for ($j = 2; $j -lt 11; $j++) {
    Px $bmp 23 (36+$j) $(if ($j -eq 2) { $ZIP2 } elseif ($j % 2 -eq 0) { $ZIP1 } else { $ZIP0 })
    Px $bmp 24 (36+$j) $VEST0
}
# Iconic tiny Patagonia emerald/snow mountain badge on left chest (x=25..26, y=39)!
Px $bmp 25 39 $EMER1; Px $bmp 26 39 $EMER0
Px $bmp 26 38 $WHT0
# Subtle lower side zip pockets
Px $bmp 21 43 $VEST0; Px $bmp 21 44 $VEST0
Px $bmp 26 43 $VEST0; Px $bmp 26 44 $VEST0

# Vest Sides (16,36 4x11 & 28,36 4x11)
foreach ($vx in @(16, 28)) {
    for ($j = 0; $j -lt 11; $j++) {
        $isQuilt = ($j -ge 2 -and ($j % 2 -eq 0))
        for ($i = 0; $i -lt 4; $i++) {
            $c = if ($isQuilt) { $VEST1 } elseif ($j -eq 10) { $VEST0 } else { $VEST2 }
            if ($j -lt 3 -and ($i -eq 1 -or $i -eq 2)) { continue } # clean armhole cutout!
            Px $bmp ($vx+$i) (36+$j) $c
        }
    }
}

# Vest Back (32,36 8x11): Clean horizontal puffer quilting!
for ($j = 0; $j -lt 11; $j++) {
    $isQuilt = ($j -ge 2 -and ($j % 2 -eq 0))
    for ($i = 0; $i -lt 8; $i++) {
        $c = if ($isQuilt) { $VEST1 } elseif ($j -eq 10) { $VEST0 } elseif ($i -eq 0 -or $i -eq 7) { $VEST1 } else { $VEST2 }
        if ($j -eq 0 -and $i -ge 1 -and $i -le 6) { $c = $VEST3 }
        Px $bmp (32+$i) (36+$j) $c
    }
}

# ==============================================================================
# 5. ARMS (Base = Rolled Sky-Blue Oxford + Forearm/Hand; Outer = 3D Folded Cuff + Gold Smartwatch!)
# ==============================================================================
function Paint-Arm([int]$bx, [int]$by, [int]$sx, [int]$sy, [bool]$hasWatch) {
    # Top (bx+4, by, 4x4): Sky-blue shirt shoulder
    Fill $bmp ($bx+4) $by 4 4 $SHRT3
    for ($i = 0; $i -lt 4; $i++) { Px $bmp ($bx+4+$i) ($by+3) $SHRT2 }
    # Bottom (bx+8, by, 4x4): Hand palm underside
    Fill $bmp ($bx+8) $by 4 4 $SKIN2
    Fill $bmp ($bx+9) ($by+1) 2 2 $SKIN1

    # 4 sides around arm: x offsets 0, 4, 8, 12 at y = by+4 .. by+15 (height 12)
    for ($side = 0; $side -lt 4; $side++) {
        $fx = $bx + $side * 4
        # Upper shirt sleeve (rows 0..6)
        for ($j = 0; $j -lt 7; $j++) {
            for ($i = 0; $i -lt 4; $i++) {
                $c = if ($i -eq 0) { $SHRT3 } elseif ($i -eq 3) { $SHRT1 } else { $SHRT2 }
                if ($j -eq 6) { $c = $SHRT0 } # shadow under rolled cuff
                Px $bmp ($fx+$i) ($by+4+$j) $c
            }
        }
        # Exposed forearm & hand (rows 7..11)
        for ($j = 7; $j -lt 12; $j++) {
            for ($i = 0; $i -lt 4; $i++) {
                $c = if ($j -eq 7) { $SKIN1 } elseif ($j -eq 11) { $SKIN2 } elseif ($i -eq 0) { $SKIN3 } elseif ($i -eq 3) { $SKIN1 } else { $SKIN2 }
                Px $bmp ($fx+$i) ($by+4+$j) $c
            }
        }
        # Subtle finger crease on hand bottom
        Px $bmp ($fx+1) ($by+14) $SKIN1; Px $bmp ($fx+2) ($by+14) $SKIN1

        # OUTER SLEEVE LAYER: 3D Rolled Oxford Cuff (rows 5..6)
        $ox = $sx + $side * 4
        for ($i = 0; $i -lt 4; $i++) {
            Px $bmp ($ox+$i) ($sy+4+5) $(if ($i -eq 0 -or $i -eq 1) { $SHRT4 } else { $SHRT3 })
            Px $bmp ($ox+$i) ($sy+4+6) $(if ($i -eq 3) { $SHRT1 } else { $SHRT2 })
        }

        # OUTER SLEEVE LAYER: Gold Smartwatch on Left Wrist (row 9)!
        if ($hasWatch) {
            for ($i = 0; $i -lt 4; $i++) {
                $wc = if ($i -eq 0) { $GOLD3 } elseif ($i -eq 3) { $GOLD1 } else { $GOLD2 }
                Px $bmp ($ox+$i) ($sy+4+9) $wc
            }
            # Dark obsidian smartwatch screen on outer/front side (side==2 is outer left arm)
            if ($side -eq 2) {
                Px $bmp ($ox+1) ($sy+4+8) $GOLD2; Px $bmp ($ox+2) ($sy+4+8) $GOLD2
                Px $bmp ($ox+1) ($sy+4+9) $SHAD1; Px $bmp ($ox+2) ($sy+4+9) $SHAD0
            }
        }
    }
}
Paint-Arm 40 16 40 32 $false  # Right arm
Paint-Arm 32 48 48 48 $true   # Left arm (with Gold Smartwatch!)

# ==============================================================================
# 6. LEGS (Base = Khaki Chinos + Brown Suede Loafers w/ White Soles; Outer = 3D Cuff + Loafer Vamp!)
# ==============================================================================
function Paint-Leg([int]$bx, [int]$by, [int]$px, [int]$py, [bool]$isLeft) {
    # Top (bx+4, by, 4x4) & Bottom (bx+8, by, 4x4: white shoe sole!)
    Fill $bmp ($bx+4) $by 4 4 $KHAK1
    Fill $bmp ($bx+8) $by 4 4 $SOLE1
    Fill $bmp ($bx+9) ($by+1) 2 2 $SOLE0

    for ($side = 0; $side -lt 4; $side++) {
        $fx = $bx + $side * 4
        # Row 0: Belt/waistline blend
        for ($i = 0; $i -lt 4; $i++) { Px $bmp ($fx+$i) ($by+4) $KHAK1 }
        # Rows 1..9: Warm khaki chinos with crisp vertical crease shading!
        for ($j = 1; $j -le 9; $j++) {
            for ($i = 0; $i -lt 4; $i++) {
                $c = if ($i -eq 1) { $KHAK3 } elseif ($i -eq 0 -or $i -eq 3) { $KHAK1 } else { $KHAK2 }
                if ($j -eq 1) { $c = $KHAK1 }
                if ($j -eq 9) { $c = $KHAK0 } # cuff shadow
                Px $bmp ($fx+$i) ($by+4+$j) $c
            }
        }
        # Row 10: Rich brown leather loafer upper
        for ($i = 0; $i -lt 4; $i++) {
            $sc = if ($side -eq 1 -and ($i -eq 1 -or $i -eq 2)) { $SHOE3 } elseif ($i -eq 0 -or $i -eq 3) { $SHOE1 } else { $SHOE2 }
            Px $bmp ($fx+$i) ($by+4+10) $sc
        }
        # Row 11: Crisp white loafer sneaker sole!
        for ($i = 0; $i -lt 4; $i++) {
            Px $bmp ($fx+$i) ($by+4+11) $(if ($side -eq 1) { $SOLE2 } else { $SOLE1 })
        }

        # OUTER PANTS LAYER: Raised khaki trouser cuff hem (row 9) + loafer upper lip (row 10 front)
        $ox = $px + $side * 4
        for ($i = 0; $i -lt 4; $i++) {
            Px $bmp ($ox+$i) ($py+4+9) $(if ($i -eq 1) { $KHAK4 } elseif ($i -eq 3) { $KHAK1 } else { $KHAK3 })
        }
        if ($side -eq 1) {
            # Raised brown loafer toebox detail on front
            Px $bmp ($ox+1) ($py+4+10) $SHOE3; Px $bmp ($ox+2) ($py+4+10) $SHOE2
        }
    }
}
Paint-Leg 0  16 0 32 $false  # Right leg
Paint-Leg 16 48 0 48 $true   # Left leg

$dir = Split-Path -Parent $outSkin
if (-not (Test-Path $dir)) { New-Item -ItemType Directory -Force -Path $dir | Out-Null }
$bmp.Save($outSkin, [System.Drawing.Imaging.ImageFormat]::Png)

# ==============================================================================
# 7. RENDER CLEAN FRONT & BACK COMPOSITE CHARACTER PREVIEW (16x zoom!)
# ==============================================================================
function Blit-Region($src, $dst, [int]$sx, [int]$sy, [int]$w, [int]$h, [int]$dx, [int]$dy, [int]$scale, [bool]$alphaOver = $false) {
    for ($j = 0; $j -lt $h; $j++) {
        for ($i = 0; $i -lt $w; $i++) {
            $c = $src.GetPixel($sx + $i, $sy + $j)
            if ($alphaOver -and $c.A -lt 128) { continue }
            for ($yy = 0; $yy -lt $scale; $yy++) {
                for ($xx = 0; $xx -lt $scale; $xx++) {
                    $dst.SetPixel(($dx + $i) * $scale + $xx, ($dy + $j) * $scale + $yy, $c)
                }
            }
        }
    }
}

$sc = 12
$prev = New-Object System.Drawing.Bitmap((40 * $sc), (36 * $sc), [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$pg = [System.Drawing.Graphics]::FromImage($prev)
$pg.Clear((Hex "#1e222b"))
$pg.Dispose()

# FRONT VIEW (x=2..17, y=2..33)
Blit-Region $bmp $prev  8  8 8  8  6  2 $sc $false # head front
Blit-Region $bmp $prev 40  8 8  8  6  2 $sc $true  # hat front
Blit-Region $bmp $prev 20 20 8 12  6 10 $sc $false # body front
Blit-Region $bmp $prev 20 36 8 12  6 10 $sc $true  # jacket front
Blit-Region $bmp $prev 44 20 4 12  2 10 $sc $false # right arm front (viewer left)
Blit-Region $bmp $prev 44 36 4 12  2 10 $sc $true  # right sleeve front
Blit-Region $bmp $prev 36 52 4 12 14 10 $sc $false # left arm front (viewer right)
Blit-Region $bmp $prev 52 52 4 12 14 10 $sc $true  # left sleeve front
Blit-Region $bmp $prev  4 20 4 12  6 22 $sc $false # right leg front
Blit-Region $bmp $prev  4 36 4 12  6 22 $sc $true  # right pants front
Blit-Region $bmp $prev 20 52 4 12 10 22 $sc $false # left leg front
Blit-Region $bmp $prev  4 52 4 12 10 22 $sc $true  # left pants front

# BACK VIEW (x=22..37, y=2..33)
Blit-Region $bmp $prev 24  8 8  8 26  2 $sc $false # head back
Blit-Region $bmp $prev 56  8 8  8 26  2 $sc $true  # hat back
Blit-Region $bmp $prev 32 20 8 12 26 10 $sc $false # body back
Blit-Region $bmp $prev 32 36 8 12 26 10 $sc $true  # jacket back
Blit-Region $bmp $prev 44 52 4 12 22 10 $sc $false # left arm back (viewer left)
Blit-Region $bmp $prev 60 52 4 12 22 10 $sc $true  # left sleeve back
Blit-Region $bmp $prev 52 20 4 12 34 10 $sc $false # right arm back (viewer right)
Blit-Region $bmp $prev 52 36 4 12 34 10 $sc $true  # right sleeve back
Blit-Region $bmp $prev 28 52 4 12 26 22 $sc $false # left leg back
Blit-Region $bmp $prev 12 52 4 12 26 22 $sc $true  # left pants back
Blit-Region $bmp $prev 12 20 4 12 30 22 $sc $false # right leg back
Blit-Region $bmp $prev 12 36 4 12 30 22 $sc $true  # right pants back

$prev.Save($outPreview, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose(); $prev.Dispose()
Write-Host "Built Sand Hill Road Tech Bro 64x64 skin -> $outSkin" -ForegroundColor Green
Write-Host "Rendered preview -> $outPreview" -ForegroundColor Cyan
