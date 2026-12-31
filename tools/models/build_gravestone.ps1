# ==============================================================================
# Build script for TOMYEN block: gravestone
# Preserves GravestoneRenderer.java epitaph plane (north face at z = 7.5,
# x = 4.5..11.5, y = 5.5..10.5) and soul lantern corner placement.
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone hue-shifted Gothic palette
$P_BRICK  = @("#2c2e36", "#3d404a", "#525663", "#696e7d", "#848999")
$P_STONE  = @("#3a3e47", "#4f5461", "#686e7d", "#858c9e", "#a4abc0")
$P_TRIM   = @("#454a54", "#5c6270", "#767d8f", "#949cae", "#b3bcd1")
$P_PLAQUE = @("#262a33", "#323742", "#414754", "#525969", "#656d80")
$P_MOSS   = @("#1f4240", "#2c5e59", "#3d7d73", "#529e8f", "#73bfaa")
$P_IRON   = @("#1e2128", "#2d323b", "#3f4652", "#555e6e", "#707a8c")
$P_SOUL   = @("#135869", "#1d94a3", "#38d4d4", "#84f7f2", "#d9ffff")

# Paint carved stone bricks region (running bond masonry)
function Paint-GraveBricks {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 1)
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $mortar = $cols[0]
    for ($j = 0; $j -lt $rh; $j++) {
        $row = [int][Math]::Floor($j / 4.0)
        $isHorizMortar = (($j % 4) -eq 3)
        $xOff = if (($row % 2) -eq 1) { 4 } else { 0 }
        for ($i = 0; $i -lt $rw; $i++) {
            $isVertMortar = ((($i + $xOff) % 8) -eq 7)
            if ($isHorizMortar -or $isVertMortar) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $mortar
                continue
            }
            $brickId = $row * 17 + [int][Math]::Floor(($i + $xOff) / 8.0) * 31
            $baseTone = 1.9 + ((Hash2D $brickId 5 $seed) - 0.5) * 0.8
            $val = $baseTone + ((SmoothHash $i $j ($seed + 3)) - 0.5) * 0.9
            if (($j % 4) -eq 0) { $val += 0.65 }
            if ((($i + $xOff) % 8) -eq 0) { $val += 0.4 }
            if (($j % 4) -eq 2) { $val -= 0.4 }
            if ($j -ge ($rh - 1)) { $val -= 0.55 }
            $idx = [int][Math]::Round((ClampVal $val 1 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# Paint weathered moss patch creeping onto stone
function Overlay-Moss {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 11, [string]$edge = "bottom")
    $mCols = @($P_MOSS | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $n = SmoothHash $i $j $seed
            $n2 = Hash2D ([int]($i/2)) ([int]($j/2)) ($seed + 5)
            $t = switch ($edge) {
                "bottom" { ($j / [double][Math]::Max(1, $rh - 1)) }
                "top"    { 1.0 - ($j / [double][Math]::Max(1, $rh - 1)) }
                default  { 0.5 }
            }
            $score = $t * 0.85 + $n * 0.45 + $n2 * 0.35
            if ($score -gt 0.98) {
                $mi = [int][Math]::Round((ClampVal (($score - 0.95) * 7.0) 0 4))
                Set-Px $bmp ($rx + $i) ($ry + $j) $mCols[$mi]
            }
        }
    }
}

# Paint delicate jagged crack line
function Draw-Crack {
    param($bmp, [int]$x0, [int]$y0, [int]$dx, [int]$dy, [int]$steps, [string]$darkHex = "#252930", [string]$hiHex = "#8f96ab")
    $cD = HexColor $darkHex
    $cH = HexColor $hiHex
    $x = $x0; $y = $y0
    for ($s = 0; $s -lt $steps; $s++) {
        Set-Px $bmp $x $y $cD
        Set-Px $bmp $x ($y + 1) $cH
        $x += $dx
        if (($s % 2) -eq 1) { $y += $dy }
    }
}

# Paint full atlas (128x128)
$bmp = New-Atlas 128 128

# --- Region map (strictly non-overlapping!) ---
# [0..31,  0..31]  : Stele main north face (18x20 px = 9x10 vox, reserved cleanly for epitaph)
Paint-JappaPlate $bmp 0 0 20 20 $P_STONE -seed 10 -softBevel $true -aoBottom $true
# Subtle carved stone cracks on upper/lower margins (kept clear of plaque center!)
Draw-Crack $bmp 2 15 1 -1 2 "#414652" "#848b9e"
Draw-Crack $bmp 14 2 1 1 2 "#414652" "#848b9e"
Overlay-Moss $bmp 0 0 20 20 -seed 42 -edge "bottom"

# [24..55, 0..23]  : Recessed epitaph plaque texture (14x10 px = 7x5 vox) -> clean smooth slate!
Paint-JappaPlate $bmp 24 0 14 10 $P_PLAQUE -seed 22 -softBevel $true -diagSheen $false
# Crisp recessed bevel frame + 4 tiny corner mounting studs (far from text)
$cP0 = HexColor $P_PLAQUE[0]; $cP3 = HexColor $P_PLAQUE[3]; $cP4 = HexColor $P_PLAQUE[4]
Set-Px $bmp 25 1 $cP0; Set-Px $bmp 36 1 $cP0; Set-Px $bmp 25 8 $cP0; Set-Px $bmp 36 8 $cP0
Set-Px $bmp 26 1 $cP3; Set-Px $bmp 35 1 $cP3; Set-Px $bmp 26 8 $cP3; Set-Px $bmp 35 8 $cP3
for ($i = 25; $i -le 36; $i++) { Set-Px $bmp $i 0 $cP0; Set-Px $bmp $i 9 $cP3 }
for ($j = 1; $j -le 8; $j++)   { Set-Px $bmp 24 $j $cP0; Set-Px $bmp 37 $j $cP3 }

# [44..75, 0..27]  : Stele general stone / back / sides (32x28 px)
Paint-JappaPlate $bmp 44 0 32 28 $P_STONE -seed 15 -softBevel $true -aoBottom $true
Draw-Crack $bmp 50 11 1 1 4 "#3f4450" "#7f8799"
Draw-Crack $bmp 64 17 1 -1 4 "#3f4450" "#7f8799"
Overlay-Moss $bmp 44 0 32 28 -seed 51 -edge "bottom"

# [80..111, 0..27] : Carved light stone trim (cross, pilasters, arch crown, cornice)
Paint-JappaPlate $bmp 80 0 32 28 $P_TRIM -seed 29 -softBevel $true

# [0..31,  32..59] : Grave brick masonry sides (plinth 28x4, step 24x2)
Paint-GraveBricks $bmp 0 32 32 24 $P_BRICK -seed 77
Overlay-Moss $bmp 0 32 32 24 -seed 88 -edge "top"

# [36..67, 32..59] : Plinth top stone pavers (28x24 px = 14x12 vox)
Paint-GraveBricks $bmp 36 32 28 24 $P_BRICK -seed 91
Overlay-Moss $bmp 36 32 28 24 -seed 93 -edge "bottom"

# [72..103, 32..59]: Soul moss painterly foliage strip (32x28 px)
Paint-JappaPlate $bmp 72 32 32 28 $P_MOSS -seed 61 -softBevel $true -diagSheen $false

# [0..23,  64..87] : Dark wrought iron (soul lantern base/cap/bars/ring)
Paint-JappaPlate $bmp 0 64 24 24 $P_IRON -seed 101 -softBevel $true -diagSheen $true

# [28..47, 64..83] : Glowing cyan soul lantern core (emissive!)
Paint-GlowCore $bmp 28 64 16 16 $P_SOUL
# Add crisp cyan inner frame glint for authentic soul lantern glass feel
$cGL = HexColor "#d9ffff"; $cGM = HexColor "#5ce6e6"; $cGD = HexColor "#1b788a"
for ($k = 0; $k -lt 5; $k++) {
    # 3x5 px glass face at (28, 64)
    Set-Px $bmp 28 (64 + $k) $cGD
    Set-Px $bmp 30 (64 + $k) $cGD
}
Set-Px $bmp 29 64 $cGM; Set-Px $bmp 29 65 $cGL; Set-Px $bmp 29 66 $cGL; Set-Px $bmp 29 67 $cGM; Set-Px $bmp 29 68 $cGD
# Second copy 3x3 at (34, 64) for top/bottom
Paint-GlowCore $bmp 34 64 4 4 $P_SOUL

$atlasPath = Join-Path $TexOutDir "gravestone_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved $atlasPath" -ForegroundColor Cyan

# Helper: auto-map box faces at exact 2.0 px/voxel inside a given atlas region
function BoxFaces([double[]]$f, [double[]]$t, [int]$ox, [int]$oy) {
    $w = [int][Math]::Round(($t[0] - $f[0]) * 2.0)
    $h = [int][Math]::Round(($t[1] - $f[1]) * 2.0)
    $d = [int][Math]::Round(($t[2] - $f[2]) * 2.0)
    return [ordered]@{
        north = FaceObj (Make-UV $ox $oy $w $h)
        south = FaceObj (Make-UV $ox $oy $w $h)
        east  = FaceObj (Make-UV $ox $oy $d $h)
        west  = FaceObj (Make-UV $ox $oy $d $h)
        up    = FaceObj (Make-UV $ox $oy $w $d)
        down  = FaceObj (Make-UV $ox $oy $w $d)
    }
}

$els = New-Object System.Collections.ArrayList

# === 1. STEPPED GOTHIC BRICK PLINTH (y: 0..4.0) ===
[void]$els.Add((Make-Elem "plinth_bot" @(1.0, 0.0, 2.0) @(15.0, 2.0, 14.0) ([ordered]@{
    north = FaceObj (Make-UV 0 32 28 4)
    south = FaceObj (Make-UV 0 36 28 4)
    east  = FaceObj (Make-UV 0 40 24 4)
    west  = FaceObj (Make-UV 0 44 24 4)
    up    = FaceObj (Make-UV 36 32 28 24)
    down  = FaceObj (Make-UV 36 32 28 24)
})))
[void]$els.Add((Make-Elem "plinth_step" @(2.0, 2.0, 3.0) @(14.0, 3.0, 13.0) ([ordered]@{
    north = FaceObj (Make-UV 0 48 24 2)
    south = FaceObj (Make-UV 0 50 24 2)
    east  = FaceObj (Make-UV 0 52 20 2)
    west  = FaceObj (Make-UV 0 54 20 2)
    up    = FaceObj (Make-UV 38 34 24 20)
    down  = FaceObj (Make-UV 38 34 24 20)
})))
# Molded pedestal collar supporting the stele
[void]$els.Add((Make-Elem "stele_pedestal" @(2.5, 3.0, 6.5) @(13.5, 4.0, 11.5) (BoxFaces @(2.5, 3.0, 6.5) @(13.5, 4.0, 11.5) 80 0)))

# === 2. MAIN STELE BODY (north face EXACTLY at z = 7.5 for GravestoneRenderer!) ===
[void]$els.Add((Make-Elem "stele_core" @(3.5, 4.0, 7.5) @(12.5, 13.5, 11.0) ([ordered]@{
    north = FaceObj (Make-UV 0 0 18 19)
    south = FaceObj (Make-UV 44 0 18 19)
    east  = FaceObj (Make-UV 62 0 7 19)
    west  = FaceObj (Make-UV 69 0 7 19)
    up    = FaceObj (Make-UV 44 19 18 7)
    down  = FaceObj (Make-UV 44 19 18 7)
})))
# Fill gap between top of pilasters and inner arch cleanly
[void]$els.Add((Make-Elem "stele_shoulder_fill_w" @(3.0, 11.0, 7.5) @(4.0, 12.5, 11.0) (BoxFaces @(3.0, 11.0, 7.5) @(4.0, 12.5, 11.0) 44 0) -inflate (-0.008)))
[void]$els.Add((Make-Elem "stele_shoulder_fill_e" @(12.0, 11.0, 7.5) @(13.0, 12.5, 11.0) (BoxFaces @(12.0, 11.0, 7.5) @(13.0, 12.5, 11.0) 44 0) -inflate (-0.008)))
# Recessed smooth dark-slate epitaph plaque sits flush at z = 7.5? Wait —
# GravestoneRenderer draws at z = 7.5 - 0.003, so plaque sits behind frames AT z = 7.5!
# We map the crisp plaque texture onto a flush inlay element from z=7.5..8.0 with
# slightly pulled-back stele_core behind it? Wait: avoid coplanar z-fighting!
# Put epitaph_plaque at z = 7.5..8.0 (exact north face z = 7.5!) and split the
# surrounding stele north face into clean side/top margins OR put stele_core at z=7.5
# and epitaph_plaque at z=7.49? No! GravestoneRenderer text is at z = 7.5 - 0.003 = 7.497,
# so let's push stele_core back ONLY behind the plaque? Simplest & 100% z-fight-free:
# Keep stele_core at z=7.5..11.0 for margins, and make a raised frame around x=4.5..11.5, y=5.5..10.5,
# while painting the recessed dark plaque DIRECTLY onto the north face of stele_core at exact pixels!
# Even better: overwrite pixels on stele_core north UV [0..17, 0..18] for exact plaque bounds!

# Left & right sculpted pilasters framing the stele (protruding to z = 7.0)
[void]$els.Add((Make-Elem "pilaster_w" @(2.5, 4.0, 7.0) @(4.0, 12.0, 11.0) (BoxFaces @(2.5, 4.0, 7.0) @(4.0, 12.0, 11.0) 80 0)))
[void]$els.Add((Make-Elem "pilaster_e" @(12.0, 4.0, 7.0) @(13.5, 12.0, 11.0) (BoxFaces @(12.0, 4.0, 7.0) @(13.5, 12.0, 11.0) 80 0)))
# Pilaster flared shoulder capitals (z: 6.5..11.5)
[void]$els.Add((Make-Elem "cap_w" @(2.0, 11.0, 6.5) @(4.5, 12.0, 11.5) (BoxFaces @(2.0, 11.0, 6.5) @(4.5, 12.0, 11.5) 80 0)))
[void]$els.Add((Make-Elem "cap_e" @(11.5, 11.0, 6.5) @(14.0, 12.0, 11.5) (BoxFaces @(11.5, 11.0, 6.5) @(14.0, 12.0, 11.5) 80 0)))
# Bottom sill molding beneath plaque
[void]$els.Add((Make-Elem "plaque_sill" @(4.0, 4.0, 6.5) @(12.0, 5.0, 7.5) (BoxFaces @(4.0, 4.0, 6.5) @(12.0, 5.0, 7.5) 80 0)))

# === 3. SCULPTED GOTHIC POINTED ARCH CROWN (y: 12.0..16.0) ===
# Stepped inner arch stone filling
[void]$els.Add((Make-Elem "arch_core_1" @(4.0, 13.5, 7.5) @(12.0, 14.5, 11.0) (BoxFaces @(4.0, 13.5, 7.5) @(12.0, 14.5, 11.0) 44 0)))
[void]$els.Add((Make-Elem "arch_core_2" @(5.5, 14.5, 7.5) @(10.5, 15.5, 11.0) (BoxFaces @(5.5, 14.5, 7.5) @(10.5, 15.5, 11.0) 44 0)))
# Crisp Gothic stepped arch coping trim (front & back depth 7.0..11.5)
[void]$els.Add((Make-Elem "arch_trim_w1" @(3.0, 12.0, 7.0) @(4.5, 13.5, 11.5) (BoxFaces @(3.0, 12.0, 7.0) @(4.5, 13.5, 11.5) 80 0)))
[void]$els.Add((Make-Elem "arch_trim_e1" @(11.5, 12.0, 7.0) @(13.0, 13.5, 11.5) (BoxFaces @(11.5, 12.0, 7.0) @(13.0, 13.5, 11.5) 80 0)))
[void]$els.Add((Make-Elem "arch_trim_w2" @(4.0, 13.5, 7.0) @(5.5, 14.5, 11.5) (BoxFaces @(4.0, 13.5, 7.0) @(5.5, 14.5, 11.5) 80 0)))
[void]$els.Add((Make-Elem "arch_trim_e2" @(10.5, 13.5, 7.0) @(12.0, 14.5, 11.5) (BoxFaces @(10.5, 13.5, 7.0) @(12.0, 14.5, 11.5) 80 0)))
[void]$els.Add((Make-Elem "arch_trim_w3" @(5.5, 14.5, 7.0) @(7.0, 15.5, 11.5) (BoxFaces @(5.5, 14.5, 7.0) @(7.0, 15.5, 11.5) 80 0)))
[void]$els.Add((Make-Elem "arch_trim_e3" @(9.0, 14.5, 7.0) @(10.5, 15.5, 11.5) (BoxFaces @(9.0, 14.5, 7.0) @(10.5, 15.5, 11.5) 80 0)))
[void]$els.Add((Make-Elem "arch_keystone" @(7.0, 15.0, 6.5) @(9.0, 16.0, 11.5) (BoxFaces @(7.0, 15.0, 6.5) @(9.0, 16.0, 11.5) 80 0)))
# Subtle angled chamfer blocks at shoulders (+-45 deg Z)
[void]$els.Add((Make-Elem "gable_slope_w" @(2.5, 11.5, 7.0) @(4.5, 13.0, 11.0) (BoxFaces @(2.5, 11.5, 7.0) @(4.5, 13.0, 11.0) 80 0) -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(3.5, 12.25, 9.0) }) -inflate (-0.008)))
[void]$els.Add((Make-Elem "gable_slope_e" @(11.5, 11.5, 7.0) @(13.5, 13.0, 11.0) (BoxFaces @(11.5, 11.5, 7.0) @(13.5, 13.0, 11.0) 80 0) -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(12.5, 12.25, 9.0) }) -inflate (-0.008)))

# === 4. CARVED GOTHIC CROSS RELIEF (above RIP text y >= 10.5!) ===
[void]$els.Add((Make-Elem "cross_vert" @(7.5, 10.5, 7.0) @(8.5, 14.5, 7.5) (BoxFaces @(7.5, 10.5, 7.0) @(8.5, 14.5, 7.5) 80 0)))
[void]$els.Add((Make-Elem "cross_bar"  @(6.0, 12.5, 7.0) @(10.0, 13.5, 7.5) (BoxFaces @(6.0, 12.5, 7.0) @(10.0, 13.5, 7.5) 80 0) -inflate (-0.008)))

# === 5. PAINTERLY SOUL MOSS DRAPING (organic irregular 0.5-voxel tufts) ===
[void]$els.Add((Make-Elem "moss_step_r1" @(8.5, 3.0, 3.0) @(12.0, 3.5, 5.5) (BoxFaces @(8.5, 3.0, 3.0) @(12.0, 3.5, 5.5) 72 32)))
[void]$els.Add((Make-Elem "moss_step_r2" @(11.5, 3.0, 4.0) @(13.5, 3.5, 6.5) (BoxFaces @(11.5, 3.0, 4.0) @(13.5, 3.5, 6.5) 76 36) -inflate (-0.008)))
[void]$els.Add((Make-Elem "moss_drape_1" @(9.0, 2.0, 2.5) @(11.5, 3.5, 3.0) (BoxFaces @(9.0, 2.0, 2.5) @(11.5, 3.5, 3.0) 74 34)))
[void]$els.Add((Make-Elem "moss_drape_2" @(9.5, 1.0, 1.5) @(11.0, 2.0, 2.0) (BoxFaces @(9.5, 1.0, 1.5) @(11.0, 2.0, 2.0) 76 36)))
[void]$els.Add((Make-Elem "moss_step_back" @(2.5, 3.0, 11.5) @(7.0, 3.5, 13.0) (BoxFaces @(2.5, 3.0, 11.5) @(7.0, 3.5, 13.0) 72 32)))
[void]$els.Add((Make-Elem "moss_cap_e" @(11.5, 12.0, 7.0) @(13.5, 12.5, 11.0) (BoxFaces @(11.5, 12.0, 7.0) @(13.5, 12.5, 11.0) 74 34) -inflate (-0.008)))
[void]$els.Add((Make-Elem "moss_shoulder_w1" @(2.0, 10.5, 8.0) @(2.5, 12.0, 10.5) (BoxFaces @(2.0, 10.5, 8.0) @(2.5, 12.0, 10.5) 72 32)))
[void]$els.Add((Make-Elem "moss_shoulder_w2" @(2.0, 9.5, 9.0) @(2.5, 10.5, 10.5) (BoxFaces @(2.0, 9.5, 9.0) @(2.5, 10.5, 10.5) 76 36)))

# === 6. WROUGHT-IRON SOUL LANTERN (front-left plinth corner x=2..4.5, z=3.5..6.0) ===
[void]$els.Add((Make-Elem "lantern_base" @(2.0, 3.0, 3.5) @(4.5, 3.5, 6.0) (BoxFaces @(2.0, 3.0, 3.5) @(4.5, 3.5, 6.0) 0 64)))
[void]$els.Add((Make-Elem "lantern_core" @(2.5, 3.5, 4.0) @(4.0, 6.0, 5.5) ([ordered]@{
    north = FaceObj (Make-UV 28 64 3 5)
    south = FaceObj (Make-UV 28 64 3 5)
    east  = FaceObj (Make-UV 28 64 3 5)
    west  = FaceObj (Make-UV 28 64 3 5)
    up    = FaceObj (Make-UV 34 64 3 3)
    down  = FaceObj (Make-UV 34 64 3 3)
}) -light 12 -inflate (-0.008)))
# Tiny iron corner struts framing the soul glass!
[void]$els.Add((Make-Elem "lantern_bar_nw" @(2.0, 3.5, 3.5) @(2.5, 6.0, 4.0) (BoxFaces @(2.0, 3.5, 3.5) @(2.5, 6.0, 4.0) 4 68)))
[void]$els.Add((Make-Elem "lantern_bar_ne" @(4.0, 3.5, 3.5) @(4.5, 6.0, 4.0) (BoxFaces @(4.0, 3.5, 3.5) @(4.5, 6.0, 4.0) 4 68)))
[void]$els.Add((Make-Elem "lantern_bar_sw" @(2.0, 3.5, 5.5) @(2.5, 6.0, 6.0) (BoxFaces @(2.0, 3.5, 5.5) @(2.5, 6.0, 6.0) 4 68)))
[void]$els.Add((Make-Elem "lantern_bar_se" @(4.0, 3.5, 5.5) @(4.5, 6.0, 6.0) (BoxFaces @(4.0, 3.5, 5.5) @(4.5, 6.0, 6.0) 4 68)))
# Cap + dome + diamond handle bail
[void]$els.Add((Make-Elem "lantern_cap"  @(2.0, 6.0, 3.5) @(4.5, 6.5, 6.0) (BoxFaces @(2.0, 6.0, 3.5) @(4.5, 6.5, 6.0) 0 64)))
[void]$els.Add((Make-Elem "lantern_dome" @(2.5, 6.5, 4.0) @(4.0, 7.0, 5.5) (BoxFaces @(2.5, 6.5, 4.0) @(4.0, 7.0, 5.5) 2 66)))
[void]$els.Add((Make-Elem "lantern_bail" @(2.5, 7.0, 4.5) @(4.0, 8.0, 5.0) (BoxFaces @(2.5, 7.0, 4.5) @(4.0, 8.0, 5.0) 4 68) -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(3.25, 7.5, 4.75) })))

# --- Paint crisp recessed dark-slate plaque directly inside stele_core north UV [0..17, 0..18] ---
# stele_core spans x:3.5..12.5 (18 px), y:4.0..13.5 (19 px).
# Plaque spans x:4.5..11.5 (px i = 2..15), y:5.5..10.5 (px j from top: y=13.5 -> j=0; y=10.5 -> j=6; y=5.5 -> j=16)
$bmp2 = [System.Drawing.Bitmap]::FromFile($atlasPath)
$bmpMem = New-Object System.Drawing.Bitmap($bmp2)
$bmp2.Dispose()
Paint-JappaPlate $bmpMem 2 6 14 10 $P_PLAQUE -seed 22 -softBevel $true -diagSheen $false
# Crisp recessed bevel frame & subtle corner mounting studs (never compete with text!)
$cP1 = HexColor $P_PLAQUE[1]; $cP3 = HexColor $P_PLAQUE[3]; $cStD = HexColor $P_STONE[1]
for ($i = 2; $i -le 15; $i++) { Set-Px $bmpMem $i 6 $cStD; Set-Px $bmpMem $i 15 $cP3 }
for ($j = 6; $j -le 15; $j++) { Set-Px $bmpMem 2 $j $cStD; Set-Px $bmpMem 15 $j $cP3 }
Set-Px $bmpMem 3 7 $cP1; Set-Px $bmpMem 14 7 $cP1; Set-Px $bmpMem 3 14 $cP1; Set-Px $bmpMem 14 14 $cP1
$bmpMem.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmpMem.Dispose()

$model = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{
        "0" = "tomyen:block/gravestone_atlas"
        "particle" = "tomyen:block/gravestone_atlas"
    }
    elements = @($els)
    display = [ordered]@{
        gui                  = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0);   scale = @(0.625, 0.625, 0.625) }
        ground               = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 3, 0);   scale = @(0.25, 0.25, 0.25) }
        fixed                = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 0, 0);   scale = @(0.5, 0.5, 0.5) }
        thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0);  translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
        firstperson_righthand= [ordered]@{ rotation = @(0, 45, 0);   translation = @(0, 0, 0);   scale = @(0.4, 0.4, 0.4) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0);  translation = @(0, 0, 0);   scale = @(0.4, 0.4, 0.4) }
    }
}

Audit-Model $model "gravestone"
$outJson = Join-Path $ModOutDir "gravestone.json"
[System.IO.File]::WriteAllText($outJson, ($model | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "Wrote $outJson" -ForegroundColor Cyan
