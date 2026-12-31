# ==============================================================================
# Build script for TOMYEN block: chip_cage
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# Authentic Mojang Jappa hue-shifted palettes for Casino Chip Cage
$P_MAHOGANY   = @("#2e130c", "#471e12", "#632b18", "#823d22", "#a35531")
$P_MAHOG_TOP  = @("#38180e", "#542516", "#73361f", "#94492b", "#b5613b")
$P_FELT       = @("#0c2e1c", "#14472c", "#1e633d", "#2c8252", "#42a36a")
$P_BRASS      = @("#5c3d12", "#8a5e1d", "#bd892f", "#e3b44d", "#fce086")
$P_BRASS_BAR  = @("#6e4914", "#9e6d22", "#cc9635", "#ebc259", "#fff0a3")
$P_STEEL      = @("#3d434d", "#555e6b", "#717c8c", "#929fb0", "#b5c2d1")
$P_LAMP_SHADE = @("#0e3819", "#185928", "#26823a", "#3db050", "#76de7d")
$P_LAMP_GLOW  = @("#9e6b1a", "#d99d29", "#ffd154", "#ffec99", "#ffffdb")
$P_CHIP_RED   = @("#5c1118", "#8f1d27", "#c42e38", "#e85458", "#f78a88")
$P_CHIP_GRN   = @("#0e4722", "#187035", "#259c4a", "#45c469", "#82e89c")
$P_EMERALD    = @("#0c4f28", "#178042", "#26b860", "#59eb8e", "#b5ffd0")

# ------------------------------------------------------------------------------
# 128x128 Atlas Layout (every voxel = 2x2 px)
#   Row 0 (y=0..31):
#     (0,0)   30x30 Mahogany Counter Top (painted w/ subtle green baize mat option at (32,0))
#     (32,0)  30x29 Counter Top WITH green baize customer mat + gold border
#     (64,0)  26x26 Roof Mahogany Plank Cap
#     (92,0)  26x14 Mahogany Lower Panel (front/side/back)
#     (92,16) 24x14 Brass Plinth & Molding strip
#   Row 1 (y=32..63):
#     (0,32)  24x12 Front Mahogany + Emerald Velvet Inlay with gold diamond border
#     (26,32) 24x12 Back Upper Mahogany Panel (wainscot + coin slots)
#     (52,32) 14x6  Cashier Sign Plaque (emerald enamel + gold filigree frame)
#     (68,32) 28x28 Rich Mahogany General Wood (for edges/undersides/posts)
#     (98,32) 28x28 Polished Brass General Plate (for frames/cornices/bars)
#   Row 2 (y=64..95):
#     (0,64)  16x16 Emerald Felt General
#     (18,64) 16x16 Brass Vertical Bar Sheen (bright vertical sheen)
#     (36,64) 16x16 Banker Lamp Green Glass Shade
#     (54,64) 8x8   Banker Lamp Warm Bulb Glow
#     (64,64) 12x12 Steel Pass-Through Tray
#     (78,64) 8x8   Emerald Gem Core
#     (88,64) 8x8   Casino Chip Red Striped Side + Top
#     (98,64) 8x8   Casino Chip Green Striped Side + Top
#     (108,64) 16x16 Deep Mahogany Shadow Wood (underneath/inner back)
# ------------------------------------------------------------------------------
$bmp = New-Atlas 128 128

# Paint base mahogany planks helper
function Paint-MahogPlanks($b, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 10, [bool]$horiz = $true) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $pIdx = if ($horiz) { [int]($j / 5) } else { [int]($i / 5) }
            $seam = if ($horiz) { ($j % 5) -eq 4 } else { ($i % 5) -eq 4 }
            $g = if ($horiz) { SmoothHash ([int]($i / 3)) ($j + $pIdx * 7) ($seed + $pIdx) } else { SmoothHash ($i + $pIdx * 7) ([int]($j / 3)) ($seed + $pIdx) }
            $val = 2.0 + ($g - 0.5) * 1.45 + (($pIdx % 3) - 1) * 0.22
            if ($seam) { $val -= 1.25 }
            elseif ($horiz -and ($j % 5) -eq 0) { $val += 0.35 }
            elseif (-not $horiz -and ($i % 5) -eq 0) { $val += 0.35 }
            # Soft edge bevel
            if ($j -eq 0 -or $i -eq 0) { $val += 0.35 }
            if ($j -eq ($rh - 1) -or $i -eq ($rw - 1)) { $val -= 0.4 }
            Set-Px $b ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

# (0,0) 30x30 Mahogany counter base
Paint-MahogPlanks $bmp 0 0 30 30 $P_MAHOG_TOP 11 $true

# (32,0) 30x29 Counter Top WITH green baize mat on front customer zone
Paint-MahogPlanks $bmp 32 0 30 29 $P_MAHOG_TOP 12 $true
# Note: Minecraft UP face maps north (-Z) to v=0 (top of texture region) and south (+Z) to v=bottom
# Customer counter ledge spans z=0.5..3.5 (pixels 0..6), cage sits behind z=3.5..14.0 (pixels 6..27)
# Paint emerald baize mat centered on the teller pass-through & inside floor (x: 4..26, y: 1..25)
Paint-JappaPlate $bmp 38 2 18 5 $P_FELT 21 -softBevel $true -diagSheen $false
# Thin gold inlay border around customer mat
$cB3 = HexColor $P_BRASS[3]; $cB2 = HexColor $P_BRASS[2]; $cB4 = HexColor $P_BRASS[4]
for ($i = 38; $i -lt 56; $i++) { Set-Px $bmp $i 2 $cB3; Set-Px $bmp $i 6 $cB2 }
for ($j = 2; $j -le 6; $j++)  { Set-Px $bmp 38 $j $cB3; Set-Px $bmp 55 $j $cB2 }
# Interior teller floor baize
Paint-JappaPlate $bmp 36 8 22 18 $P_FELT 22 -softBevel $false -diagSheen $false
# Subtle diamond felt weave
$cF1 = HexColor $P_FELT[1]; $cF3 = HexColor $P_FELT[3]
for ($j = 9; $j -lt 25; $j++) {
    for ($i = 37; $i -lt 57; $i++) {
        if ((($i + $j) % 6) -eq 0) { Set-Px $bmp $i $j $cF3 }
        elseif ((($i - $j + 64) % 6) -eq 0) { Set-Px $bmp $i $j $cF1 }
    }
}

# (64,0) 26x26 Roof Mahogany Plank Cap
Paint-MahogPlanks $bmp 64 0 26 26 $P_MAHOG_TOP 17 $true

# (92,0) 26x14 Mahogany Lower Panel
Paint-MahogPlanks $bmp 92 0 26 14 $P_MAHOGANY 23 $true -aoBottom $true

# (92,16) 24x14 Brass Plinth & Molding strip
Paint-JappaPlate $bmp 92 16 24 14 $P_BRASS 31 -diagSheen $true -softBevel $true -rivets $false

# (0,32) 24x12 Front Velvet Emerald Panel with Brass Frame
Paint-JappaPlate $bmp 0 32 24 12 $P_MAHOGANY 41 -softBevel $false -diagSheen $false
# Brass outer frame inside mahogany
for ($i = 2; $i -lt 22; $i++) { Set-Px $bmp ($i) 33 $cB3; Set-Px $bmp ($i) 42 $cB2 }
for ($j = 33; $j -le 42; $j++) { Set-Px $bmp 2 $j $cB3; Set-Px $bmp 21 $j $cB2 }
# Rounded brass corners
Set-Px $bmp 3 34 $cB4; Set-Px $bmp 20 34 $cB3; Set-Px $bmp 3 41 $cB2; Set-Px $bmp 20 41 $cB2
# Plush emerald velvet center
Paint-JappaPlate $bmp 3 34 18 8 $P_FELT 42 -softBevel $true -diagSheen $true
# Subtle tufted velvet diamond highlights
Set-Px $bmp 7 37 $cF3; Set-Px $bmp 12 37 $cF3; Set-Px $bmp 16 37 $cF3
Set-Px $bmp 7 38 $cF1; Set-Px $bmp 12 38 $cF1; Set-Px $bmp 16 38 $cF1

# (26,32) 24x12 Back Upper Mahogany Panel (wainscot interior look)
Paint-MahogPlanks $bmp 26 32 24 12 $P_MAHOGANY 45 $false
# Subtle darker wainscot rails
$cM0 = HexColor $P_MAHOGANY[0]; $cM3 = HexColor $P_MAHOGANY[3]
for ($i = 26; $i -lt 50; $i++) {
    Set-Px $bmp $i 33 $cM3; Set-Px $bmp $i 42 $cM0; Set-Px $bmp $i 43 $cM0
}

# (52,32) 14x6 Cashier Sign Plaque (emerald enamel + ornate gold frame + diamond chip emblem)
Paint-JappaPlate $bmp 52 32 14 6 $P_BRASS 51 -softBevel $true -diagSheen $true
Paint-JappaPlate $bmp 54 33 10 4 $P_FELT 52 -softBevel $false -diagSheen $false
# Crisp gold plaque inner corners & clean symmetrical diamond emblem + flanking rules
Set-Px $bmp 53 33 $cB4; Set-Px $bmp 64 33 $cB2
Set-Px $bmp 53 36 $cB2; Set-Px $bmp 64 36 $cB2
Set-Px $bmp 58 34 $cB4; Set-Px $bmp 59 34 $cB4; Set-Px $bmp 58 35 $cB3; Set-Px $bmp 59 35 $cB3
Set-Px $bmp 55 34 $cB2; Set-Px $bmp 56 34 $cB3; Set-Px $bmp 61 34 $cB3; Set-Px $bmp 62 34 $cB2
Set-Px $bmp 55 35 $cB2; Set-Px $bmp 56 35 $cB2; Set-Px $bmp 61 35 $cB2; Set-Px $bmp 62 35 $cB2

# (68,32) 28x28 Rich Mahogany General Wood
Paint-MahogPlanks $bmp 68 32 28 28 $P_MAHOGANY 61 $true

# (98,32) 28x28 Polished Brass General Plate
Paint-JappaPlate $bmp 98 32 28 28 $P_BRASS 63 -diagSheen $true -softBevel $true -rivets $false

# (0,64) 16x16 Emerald Felt General
Paint-JappaPlate $bmp 0 64 16 16 $P_FELT 71 -softBevel $true -diagSheen $false

# (18,64) 16x16 Brass Bar Vertical Metallic Sheen
$colsBB = @($P_BRASS_BAR | ForEach-Object { HexColor $_ })
for ($j = 0; $j -lt 16; $j++) {
    for ($i = 0; $i -lt 16; $i++) {
        $v = 2.0 + [Math]::Sin($j * 0.45) * 0.65 + (0.5 - ($i % 2)) * 0.5 + (SmoothHash $i $j 72 - 0.5) * 0.6
        if ($j -eq 0 -or $j -eq 15) { $v -= 0.7 }
        Set-Px $bmp (18 + $i) (64 + $j) $colsBB[[int][Math]::Round((ClampVal $v 0 4))]
    }
}

# (36,64) 16x16 Banker Lamp Green Glass Shade (translucent emerald glow gradient)
$colsLS = @($P_LAMP_SHADE | ForEach-Object { HexColor $_ })
for ($j = 0; $j -lt 16; $j++) {
    for ($i = 0; $i -lt 16; $i++) {
        $v = 1.6 + ($j / 15.0) * 1.9 + [Math]::Sin(($i + $j) * 0.5) * 0.45
        if ($i -eq 0 -or $i -eq 15) { $v -= 0.55 }
        Set-Px $bmp (36 + $i) (64 + $j) $colsLS[[int][Math]::Round((ClampVal $v 0 4))]
    }
}

# (54,64) 8x8 Warm Lamp Bulb Glow
Paint-GlowCore $bmp 54 64 8 8 $P_LAMP_GLOW

# (64,64) 12x12 Steel Pass-Through Tray
Paint-JappaPlate $bmp 64 64 12 12 $P_STEEL 81 -softBevel $true -diagSheen $true

# (78,64) 8x8 Emerald Gem Core
Paint-GlowCore $bmp 78 64 8 8 $P_EMERALD

# (88,64) 8x8 Casino Chip Red (stacked horizontal chip layers with white rim stripes)
Paint-JappaPlate $bmp 88 64 8 8 $P_CHIP_RED 85 -softBevel $false -diagSheen $false
$cWht = HexColor "#f0ebd8"; $cWhtD = HexColor "#cfc7b2"; $cRedD = HexColor $P_CHIP_RED[0]; $cGrnD = HexColor $P_CHIP_GRN[0]
for ($j = 0; $j -lt 8; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        if ($j % 2 -eq 1) { Set-Px $bmp (88 + $i) (64 + $j) $(if ($i -eq 1 -or $i -eq 4) { $cWhtD } else { $cRedD }) }
        elseif ($i -eq 1 -or $i -eq 4) { Set-Px $bmp (88 + $i) (64 + $j) $cWht }
    }
}

# (98,64) 8x8 Casino Chip Green (stacked horizontal chip layers with white rim stripes)
Paint-JappaPlate $bmp 98 64 8 8 $P_CHIP_GRN 86 -softBevel $false -diagSheen $false
for ($j = 0; $j -lt 8; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        if ($j % 2 -eq 1) { Set-Px $bmp (98 + $i) (64 + $j) $(if ($i -eq 2 -or $i -eq 5) { $cWhtD } else { $cGrnD }) }
        elseif ($i -eq 2 -or $i -eq 5) { Set-Px $bmp (98 + $i) (64 + $j) $cWht }
    }
}

# (108,64) 16x16 Deep Mahogany Shadow Wood
Paint-MahogPlanks $bmp 108 64 16 16 @("#1f0c07", "#30140c", "#451e12", "#5c2a1a", "#753824") 91 $true

# Save Atlas PNG
$atlasPath = Join-Path $TexOutDir "chip_cage_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $atlasPath" -ForegroundColor Cyan

# Helper: BoxFaces using exact 2.000 px/voxel
function BoxFaces([double[]]$f, [double[]]$t, [int]$ax, [int]$ay, [string]$tex = "#0") {
    $dx = [int][Math]::Round(($t[0] - $f[0]) * 2.0)
    $dy = [int][Math]::Round(($t[1] - $f[1]) * 2.0)
    $dz = [int][Math]::Round(($t[2] - $f[2]) * 2.0)
    return [ordered]@{
        north = FaceObj (Make-UV $ax $ay $dx $dy) 0 $tex
        south = FaceObj (Make-UV $ax $ay $dx $dy) 0 $tex
        east  = FaceObj (Make-UV $ax $ay $dz $dy) 0 $tex
        west  = FaceObj (Make-UV $ax $ay $dz $dy) 0 $tex
        up    = FaceObj (Make-UV $ax $ay $dx $dz) 0 $tex
        down  = FaceObj (Make-UV $ax $ay $dx $dz) 0 $tex
    }
}

$els = New-Object System.Collections.ArrayList

# === 1. LOWER MAHOGANY CABINET BASE (y: 0..6.5) ===
# Recessed mahogany core
[void]$els.Add((Make-Elem "cabinet_core" @(2.0, 0.5, 2.0) @(14.0, 6.0, 14.0) ([ordered]@{
    north = FaceObj (Make-UV 0 32 24 11)
    south = FaceObj (Make-UV 92 0 24 11)
    east  = FaceObj (Make-UV 92 0 24 11)
    west  = FaceObj (Make-UV 92 0 24 11)
    up    = FaceObj (Make-UV 68 32 24 24)
    down  = FaceObj (Make-UV 108 64 16 16) # wait override down below!
})))
$els[$els.Count - 1].faces.down = FaceObj (Make-UV 68 32 24 24)

# Brass baseboard plinth connecting feet
[void]$els.Add((Make-Elem "plinth_base" @(1.5, 0.0, 1.5) @(14.5, 0.5, 14.5) (BoxFaces @(1.5, 0.0, 1.5) @(14.5, 0.5, 14.5) 98 32)))
# Under-counter brass molding collar
[void]$els.Add((Make-Elem "counter_molding" @(1.0, 6.0, 1.0) @(15.0, 6.5, 14.5) (BoxFaces @(1.0, 6.0, 1.0) @(15.0, 6.5, 14.5) 98 32)))

# 4 Sculpted Neo-Classical Corner Pilasters (stepped brass base + mahogany shaft + brass capital)
$corners = @(
    @{ n="nw"; x0=1.0;  z0=1.0  },
    @{ n="ne"; x0=13.0; z0=1.0  },
    @{ n="sw"; x0=1.0;  z0=13.0 },
    @{ n="se"; x0=13.0; z0=13.0 }
)
foreach ($c in $corners) {
    $cx = $c.x0; $cz = $c.z0; $cn = $c.n
    # Wide brass plinth foot
    [void]$els.Add((Make-Elem "pilaster_foot_$cn" @($cx, 0.0, $cz) @(($cx+2.0), 1.0, ($cz+2.0)) (BoxFaces @($cx, 0.0, $cz) @(($cx+2.0), 1.0, ($cz+2.0)) 98 32) -inflate (-0.004)))
    # Use clean 0.5-aligned 1.5x0.5x1.5 shifted to match corner visually
    $ox = if ($cx -lt 8) { $cx + 0.5 } else { $cx }
    $oz = if ($cz -lt 8) { $cz + 0.5 } else { $cz }
    [void]$els.Add((Make-Elem "pilaster_collar_$cn" @($ox, 1.0, $oz) @(($ox+1.5), 1.5, ($oz+1.5)) (BoxFaces @($ox, 1.0, $oz) @(($ox+1.5), 1.5, ($oz+1.5)) 98 32) -inflate (-0.004)))
    # Mahogany column shaft
    [void]$els.Add((Make-Elem "pilaster_shaft_$cn" @($ox, 1.5, $oz) @(($ox+1.5), 5.5, ($oz+1.5)) (BoxFaces @($ox, 1.5, $oz) @(($ox+1.5), 5.5, ($oz+1.5)) 68 32) -inflate (-0.004)))
    # Brass capital
    [void]$els.Add((Make-Elem "pilaster_cap_$cn" @($ox, 5.5, $oz) @(($ox+1.5), 6.0, ($oz+1.5)) (BoxFaces @($ox, 5.5, $oz) @(($ox+1.5), 6.0, ($oz+1.5)) 98 32) -inflate (-0.004)))
}

# Raised velvet inlay frame accents on front face (subtle 0.5 depth relief!)
[void]$els.Add((Make-Elem "front_velvet_relief" @(3.5, 1.5, 1.5) @(12.5, 5.5, 2.0) ([ordered]@{
    north = FaceObj (Make-UV 2 33 18 8)
    south = FaceObj (Make-UV 0 64 16 8) # wait override
    east  = FaceObj (Make-UV 98 32 1 8)
    west  = FaceObj (Make-UV 98 32 1 8)
    up    = FaceObj (Make-UV 98 32 18 1)
    down  = FaceObj (Make-UV 98 32 18 1)
})))
$els[$els.Count - 1].faces.south = FaceObj (Make-UV 2 33 18 8)

# === 2. OVERHANGING POLISHED MAHOGANY COUNTER (y: 6.5..7.5) ===
[void]$els.Add((Make-Elem "counter_slab" @(0.5, 6.5, 0.5) @(15.5, 7.5, 15.0) ([ordered]@{
    north = FaceObj (Make-UV 0 0 30 2)
    south = FaceObj (Make-UV 0 0 30 2)
    east  = FaceObj (Make-UV 0 0 29 2)
    west  = FaceObj (Make-UV 0 0 29 2)
    up    = FaceObj (Make-UV 32 0 30 29)
    down  = FaceObj (Make-UV 0 0 30 29)
})))

# === 3. UPPER BOOTH BACK WALL & REAR POSTS (y: 7.5..13.0) ===
[void]$els.Add((Make-Elem "back_wall" @(2.0, 7.5, 13.0) @(14.0, 13.0, 14.0) ([ordered]@{
    north = FaceObj (Make-UV 26 32 24 11)
    south = FaceObj (Make-UV 92 0 24 11)
    east  = FaceObj (Make-UV 68 32 2 11)
    west  = FaceObj (Make-UV 68 32 2 11)
    up    = FaceObj (Make-UV 68 32 24 2)
    down  = FaceObj (Make-UV 68 32 24 2)
})))
[void]$els.Add((Make-Elem "rear_post_w" @(1.5, 7.5, 12.5) @(2.5, 13.0, 14.5) (BoxFaces @(1.5, 7.5, 12.5) @(2.5, 13.0, 14.5) 68 32)))
[void]$els.Add((Make-Elem "rear_post_e" @(13.5, 7.5, 12.5) @(14.5, 13.0, 14.5) (BoxFaces @(13.5, 7.5, 12.5) @(14.5, 13.0, 14.5) 68 32)))

# Brass cage corner uprights (front-left & front-right of teller cage at z=3.5)
[void]$els.Add((Make-Elem "cage_post_w" @(1.5, 7.5, 3.5) @(2.5, 13.0, 4.5) (BoxFaces @(1.5, 7.5, 3.5) @(2.5, 13.0, 4.5) 98 32)))
[void]$els.Add((Make-Elem "cage_post_e" @(13.5, 7.5, 3.5) @(14.5, 13.0, 4.5) (BoxFaces @(13.5, 7.5, 3.5) @(14.5, 13.0, 4.5) 98 32)))

# Horizontal brass cage rails (bottom sill, mid transom, top header)
# Front bottom sills flanking cashier pass-through (opening x: 5.5..10.5)
[void]$els.Add((Make-Elem "rail_f_bot_w" @(2.5, 7.5, 3.5) @(5.5, 8.0, 4.0) (BoxFaces @(2.5, 7.5, 3.5) @(5.5, 8.0, 4.0) 98 32)))
[void]$els.Add((Make-Elem "rail_f_bot_e" @(10.5, 7.5, 3.5) @(13.5, 8.0, 4.0) (BoxFaces @(10.5, 7.5, 3.5) @(13.5, 8.0, 4.0) 98 32)))
# Front transom above arch & top rail
[void]$els.Add((Make-Elem "rail_f_mid" @(2.5, 11.5, 3.5) @(13.5, 12.0, 4.0) (BoxFaces @(2.5, 11.5, 3.5) @(13.5, 12.0, 4.0) 98 32)))
[void]$els.Add((Make-Elem "rail_f_top" @(2.5, 12.5, 3.5) @(13.5, 13.0, 4.0) (BoxFaces @(2.5, 12.5, 3.5) @(13.5, 13.0, 4.0) 98 32)))

# Side rails (West & East)
foreach ($sx in @(@{n="w"; x=1.5}, @{n="e"; x=14.0})) {
    $sn = $sx.n; $xx = $sx.x
    [void]$els.Add((Make-Elem "rail_${sn}_bot" @($xx, 7.5, 4.5) @(($xx+0.5), 8.0, 12.5) (BoxFaces @($xx, 7.5, 4.5) @(($xx+0.5), 8.0, 12.5) 98 32)))
    [void]$els.Add((Make-Elem "rail_${sn}_mid" @($xx, 9.0, 4.5) @(($xx+0.5), 9.5, 12.5) (BoxFaces @($xx, 9.0, 4.5) @(($xx+0.5), 9.5, 12.5) 98 32)))
    [void]$els.Add((Make-Elem "rail_${sn}_top" @($xx, 12.5, 4.5) @(($xx+0.5), 13.0, 12.5) (BoxFaces @($xx, 12.5, 4.5) @(($xx+0.5), 13.0, 12.5) 98 32)))
}

# Vertical brass grille bars — FRONT (leaving open arched window x: 5.5..10.5, y: 7.5..10.5)
foreach ($bx in @(3.0, 4.0, 11.5, 12.5)) {
    [void]$els.Add((Make-Elem "bar_f_$bx" @($bx, 8.0, 3.5) @(($bx+0.5), 12.5, 4.0) (BoxFaces @($bx, 8.0, 3.5) @(($bx+0.5), 12.5, 4.0) 18 64)))
}
# Short upper bars directly above the arched pass-through window (mirror-symmetric around x=8.0)
foreach ($bx in @(6.0, 7.0, 8.5, 9.5)) {
    $yBot = if ($bx -eq 6.0 -or $bx -eq 9.5) { 10.0 } else { 11.0 }
    [void]$els.Add((Make-Elem "bar_fa_$bx" @($bx, $yBot, 3.5) @(($bx+0.5), 12.5, 4.0) (BoxFaces @($bx, $yBot, 3.5) @(($bx+0.5), 12.5, 4.0) 18 64)))
}

# Sculpted arched brass window frame (angled ±45° & ±22.5° arch segments framing the pass-through!)
[void]$els.Add((Make-Elem "arch_pier_w" @(5.0, 7.5, 3.5) @(5.5, 9.5, 4.0) (BoxFaces @(5.0, 7.5, 3.5) @(5.5, 9.5, 4.0) 98 32)))
[void]$els.Add((Make-Elem "arch_pier_e" @(10.5, 7.5, 3.5) @(11.0, 9.5, 4.0) (BoxFaces @(10.5, 7.5, 3.5) @(11.0, 9.5, 4.0) 98 32)))
[void]$els.Add((Make-Elem "arch_curve_w1" @(5.0, 9.5, 3.5) @(5.5, 11.0, 4.0) (BoxFaces @(5.0, 9.5, 3.5) @(5.5, 11.0, 4.0) 98 32) -rot ([ordered]@{ origin=@(5.25, 9.5, 3.75); axis="z"; angle=-45 }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "arch_curve_e1" @(10.5, 9.5, 3.5) @(11.0, 11.0, 4.0) (BoxFaces @(10.5, 9.5, 3.5) @(11.0, 11.0, 4.0) 98 32) -rot ([ordered]@{ origin=@(10.75, 9.5, 3.75); axis="z"; angle=45 }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "arch_curve_w2" @(6.0, 10.5, 3.5) @(8.0, 11.0, 4.0) (BoxFaces @(6.0, 10.5, 3.5) @(8.0, 11.0, 4.0) 98 32) -rot ([ordered]@{ origin=@(6.0, 10.75, 3.75); axis="z"; angle=22.5 }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "arch_curve_e2" @(8.0, 10.5, 3.5) @(10.0, 11.0, 4.0) (BoxFaces @(8.0, 10.5, 3.5) @(10.0, 11.0, 4.0) 98 32) -rot ([ordered]@{ origin=@(10.0, 10.75, 3.75); axis="z"; angle=-22.5 }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "arch_keystone" @(7.5, 10.5, 3.5) @(8.5, 11.5, 4.0) (BoxFaces @(7.5, 10.5, 3.5) @(8.5, 11.5, 4.0) 98 32) -inflate (-0.004)))

# Vertical brass grille bars — SIDES (West & East)
foreach ($sx in @(@{n="w"; x=1.5}, @{n="e"; x=14.0})) {
    $sn = $sx.n; $xx = $sx.x
    foreach ($bz in @(5.0, 6.0, 7.0, 8.0, 9.0, 10.0, 11.0)) {
        [void]$els.Add((Make-Elem "bar_${sn}_$bz" @($xx, 8.0, $bz) @(($xx+0.5), 12.5, ($bz+0.5)) (BoxFaces @($xx, 8.0, $bz) @(($xx+0.5), 12.5, ($bz+0.5)) 18 64)))
    }
}

# === 4. COUNTERTOP PROPS (y: 7.5+) ===
# 4a. Emerald Banker's Lamp (front-right counter corner)
[void]$els.Add((Make-Elem "lamp_base" @(11.5, 7.5, 1.5) @(13.5, 8.0, 3.0) (BoxFaces @(11.5, 7.5, 1.5) @(13.5, 8.0, 3.0) 98 32)))
[void]$els.Add((Make-Elem "lamp_stem" @(12.0, 8.0, 2.0) @(12.5, 10.0, 2.5) (BoxFaces @(12.0, 8.0, 2.0) @(12.5, 10.0, 2.5) 18 64)))
[void]$els.Add((Make-Elem "lamp_bulb" @(11.5, 9.5, 1.5) @(13.0, 10.0, 2.5) (BoxFaces @(11.5, 9.5, 1.5) @(13.0, 10.0, 2.5) 54 64) -light 14 -inflate (-0.01)))
[void]$els.Add((Make-Elem "lamp_shade_top" @(11.0, 10.0, 1.0) @(13.5, 10.5, 2.5) (BoxFaces @(11.0, 10.0, 1.0) @(13.5, 10.5, 2.5) 36 64) -light 6))
[void]$els.Add((Make-Elem "lamp_shade_f" @(11.0, 9.5, 1.0) @(13.5, 10.5, 1.5) (BoxFaces @(11.0, 9.5, 1.0) @(13.5, 10.5, 1.5) 36 64) -rot ([ordered]@{ origin=@(12.25, 10.5, 1.25); axis="x"; angle=22.5 }) -light 6 -inflate (-0.008)))
[void]$els.Add((Make-Elem "lamp_shade_b" @(11.0, 9.5, 2.0) @(13.5, 10.5, 2.5) (BoxFaces @(11.0, 9.5, 2.0) @(13.5, 10.5, 2.5) 36 64) -rot ([ordered]@{ origin=@(12.25, 10.5, 2.25); axis="x"; angle=-22.5 }) -light 6 -inflate (-0.008)))

# 4b. Emerald Pass-Through Tray (center-right counter inside window)
[void]$els.Add((Make-Elem "tray_frame" @(8.5, 7.5, 1.5) @(10.5, 8.0, 3.5) (BoxFaces @(8.5, 7.5, 1.5) @(10.5, 8.0, 3.5) 64 64)))
[void]$els.Add((Make-Elem "tray_emerald" @(9.0, 7.5, 2.0) @(10.0, 8.0, 3.0) (BoxFaces @(9.0, 7.5, 2.0) @(10.0, 8.0, 3.0) 78 64) -light 10 -inflate 0.02))

# 4c. Casino Chip Stacks (front-left counter)
[void]$els.Add((Make-Elem "chips_green_tall" @(2.0, 7.5, 1.5) @(3.5, 9.5, 3.0) (BoxFaces @(2.0, 7.5, 1.5) @(3.5, 9.5, 3.0) 98 64)))
[void]$els.Add((Make-Elem "chips_red_mid" @(3.5, 7.5, 1.0) @(5.0, 9.0, 2.5) (BoxFaces @(3.5, 7.5, 1.0) @(5.0, 9.0, 2.5) 88 64)))
[void]$els.Add((Make-Elem "chips_green_low" @(2.5, 7.5, 0.5) @(4.0, 8.0, 2.0) (BoxFaces @(2.5, 7.5, 0.5) @(4.0, 8.0, 2.0) 98 64) -rot ([ordered]@{ origin=@(3.25, 7.75, 1.25); axis="y"; angle=22.5 }) -inflate (-0.008)))

# === 5. STEPPED BRASS & MAHOGANY CORNICE ROOF (y: 13.0..15.0) ===
[void]$els.Add((Make-Elem "roof_core" @(1.5, 13.0, 2.5) @(14.5, 14.5, 14.5) ([ordered]@{
    north = FaceObj (Make-UV 68 32 26 3)
    south = FaceObj (Make-UV 68 32 26 3)
    east  = FaceObj (Make-UV 68 32 24 3)
    west  = FaceObj (Make-UV 68 32 24 3)
    up    = FaceObj (Make-UV 64 0 26 24)
    down  = FaceObj (Make-UV 64 0 26 24)
})))
# Lower brass cornice trim ring
[void]$els.Add((Make-Elem "cornice_brass_lo" @(1.0, 13.5, 2.0) @(15.0, 14.0, 15.0) (BoxFaces @(1.0, 13.5, 2.0) @(15.0, 14.0, 15.0) 98 32) -inflate (-0.004)))
# Upper brass crown cornice (solid step matching core width cleanly)
[void]$els.Add((Make-Elem "cornice_brass_hi" @(1.0, 14.0, 2.0) @(15.0, 14.5, 15.0) (BoxFaces @(1.0, 14.0, 2.0) @(15.0, 14.5, 15.0) 98 32) -inflate (-0.004)))
# Slight outer brass lip around front/sides/back
[void]$els.Add((Make-Elem "cornice_lip_w" @(0.5, 14.0, 1.5) @(1.0, 14.5, 15.5) (BoxFaces @(0.5, 14.0, 1.5) @(1.0, 14.5, 15.5) 98 32)))
[void]$els.Add((Make-Elem "cornice_lip_e" @(15.0, 14.0, 1.5) @(15.5, 14.5, 15.5) (BoxFaces @(15.0, 14.0, 1.5) @(15.5, 14.5, 15.5) 98 32)))
[void]$els.Add((Make-Elem "cornice_lip_n" @(1.0, 14.0, 1.5) @(15.0, 14.5, 2.0) (BoxFaces @(1.0, 14.0, 1.5) @(15.0, 14.5, 2.0) 98 32)))
[void]$els.Add((Make-Elem "cornice_lip_s" @(1.0, 14.0, 15.0) @(15.0, 14.5, 15.5) (BoxFaces @(1.0, 14.0, 15.0) @(15.0, 14.5, 15.5) 98 32)))
# Mahogany plank inset roof cap
[void]$els.Add((Make-Elem "roof_plank_cap" @(1.5, 14.5, 2.5) @(14.5, 15.0, 14.5) ([ordered]@{
    north = FaceObj (Make-UV 68 32 26 1)
    south = FaceObj (Make-UV 68 32 26 1)
    east  = FaceObj (Make-UV 68 32 24 1)
    west  = FaceObj (Make-UV 68 32 24 1)
    up    = FaceObj (Make-UV 64 0 26 24)
    down  = FaceObj (Make-UV 64 0 26 24)
})))

# === 6. ORNATE CASHIER PLAQUE SIGN (top front crest) ===
[void]$els.Add((Make-Elem "sign_plaque" @(4.5, 13.0, 1.0) @(11.5, 16.0, 2.0) ([ordered]@{
    north = FaceObj (Make-UV 52 32 14 6)
    south = FaceObj (Make-UV 98 32 14 6)
    east  = FaceObj (Make-UV 98 32 2 6)
    west  = FaceObj (Make-UV 98 32 2 6)
    up    = FaceObj (Make-UV 98 32 14 2)
    down  = FaceObj (Make-UV 98 32 14 2)
})))
# Side chamfered brass ears flanking the plaque
[void]$els.Add((Make-Elem "sign_ear_w" @(4.0, 13.5, 1.0) @(4.5, 15.5, 2.0) (BoxFaces @(4.0, 13.5, 1.0) @(4.5, 15.5, 2.0) 98 32)))
[void]$els.Add((Make-Elem "sign_ear_e" @(11.5, 13.5, 1.0) @(12.0, 15.5, 2.0) (BoxFaces @(11.5, 13.5, 1.0) @(12.0, 15.5, 2.0) 98 32)))
# Diagonal top brass corner crest accents
[void]$els.Add((Make-Elem "sign_cap_w" @(4.0, 15.0, 1.0) @(5.0, 16.0, 2.0) (BoxFaces @(4.0, 15.0, 1.0) @(5.0, 16.0, 2.0) 98 32) -rot ([ordered]@{ origin=@(4.5, 15.5, 1.5); axis="z"; angle=45 }) -inflate (-0.01)))
[void]$els.Add((Make-Elem "sign_cap_e" @(11.0, 15.0, 1.0) @(12.0, 16.0, 2.0) (BoxFaces @(11.0, 15.0, 1.0) @(12.0, 16.0, 2.0) 98 32) -rot ([ordered]@{ origin=@(11.5, 15.5, 1.5); axis="z"; angle=-45 }) -inflate (-0.01)))

$model = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{
        "0" = "tomyen:block/chip_cage_atlas"
        particle = "tomyen:block/chip_cage_atlas"
    }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
        fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
        thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
    }
}

Audit-Model $model "chip_cage"

$outJson = Join-Path $ModOutDir "chip_cage.json"
$jsonText = $model | ConvertTo-Json -Depth 12
[System.IO.File]::WriteAllText($outJson, $jsonText, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Saved model: $outJson" -ForegroundColor Green
