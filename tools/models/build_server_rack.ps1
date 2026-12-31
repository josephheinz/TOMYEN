# ==============================================================================
# TOMYEN 3D Model Builder: server_rack (20 variants: f0..f4 x s0..s3)
# Strict 2.000 px/voxel (128x128 Mojang Jappa atlas), 0 mixels, 0 violations.
# ==============================================================================
Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$ATLAS_PATH = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block\server_rack_atlas.png"
$OUT_DIR    = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path (Split-Path $ATLAS_PATH) | Out-Null
New-Item -ItemType Directory -Force -Path $OUT_DIR | Out-Null

# Helper: Fill rectangle on bitmap
function Fill-Rect($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$hex) {
    $c = HexColor $hex
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

# Helper: Draw crisp pixel rivet / brass bolt
function Draw-Bolt($bmp, [int]$x, [int]$y, [string]$hi="#f2d479", [string]$mid="#b58b36", [string]$sh="#593f16") {
    Set-Px $bmp $x $y (HexColor $mid)
    Set-Px $bmp ($x - 1) $y (HexColor $sh)
    Set-Px $bmp $x ($y - 1) (HexColor $hi)
}

# ==============================================================================
# 1. PAINT 128x128 MOJANG JAPPA ATLAS
# ==============================================================================
$bmp = New-Atlas 128 128

# Custom refined hue-shifted gunmetal indigo-slate rack palette
$palRackDark  = @("#1f232c", "#2d3340", "#3e4656", "#535d70", "#6c778c")
$palRackMid   = @("#2a303b", "#3c4454", "#505a6e", "#69758c", "#8694ad")
$palSteel     = @("#4c5563", "#677282", "#8692a3", "#a8b4c4", "#cbd5e3")
$palBrass     = @("#5c3a14", "#8a5a1e", "#b87d2e", "#dca346", "#f5cf73")
$palCopper    = @("#572b1b", "#804028", "#ab5938", "#d17c52", "#eda379")
$palCavity    = @("#101319", "#171c24", "#212834", "#2c3545", "#384357")

# (0, 0, 30, 30): Base/Top outer plate (15x15 voxels)
Paint-JappaPlate $bmp 0 0 30 30 $palRackDark -seed 11 -softBevel $true -diagSheen $true
# Subtle recessed channel border + corner brass plate markings
for ($i = 3; $i -lt 27; $i++) {
    Set-Px $bmp $i 3 (HexColor "#171b22"); Set-Px $bmp $i 26 (HexColor "#535d70")
    Set-Px $bmp 3 $i (HexColor "#171b22"); Set-Px $bmp 26 $i (HexColor "#535d70")
}
foreach ($cx in @(1, 27)) {
    foreach ($cy in @(1, 27)) {
        Fill-Rect $bmp $cx $cy 2 2 "#b87d2e"
        Set-Px $bmp $cx $cy (HexColor "#f5cf73")
        Set-Px $bmp ($cx + 1) ($cy + 1) (HexColor "#5c3a14")
    }
}

# (30, 0, 20, 20): Top exhaust fan cavity background (10x10 voxels)
Paint-JappaPlate $bmp 30 0 20 20 $palCavity -seed 19 -softBevel $false -diagSheen $false
for ($j = 0; $j -lt 20; $j++) {
    for ($i = 0; $i -lt 20; $i++) {
        $dx = $i - 9.5; $dy = $j - 9.5
        $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
        if ($d -ge 8.0 -and $d -le 9.6) {
            $c = if ($dx + $dy -lt 0) { "#505a6e" } else { "#2a303b" }
            Set-Px $bmp (30 + $i) $j (HexColor $c)
        } elseif ($d -ge 6.6 -and $d -lt 8.0) {
            Set-Px $bmp (30 + $i) $j (HexColor "#101319")
        } elseif ($d -lt 2.6) {
            Set-Px $bmp (30 + $i) $j (HexColor $(if ($d -lt 1.3) { "#dca346" } else { "#69758c" }))
        } elseif ($d -lt 6.6) {
            # subtle fan stator shadow spokes
            $ang = [Math]::Atan2($dy, $dx)
            $spoke = [Math]::Abs([Math]::Sin($ang * 4.0))
            if ($spoke -lt 0.35) {
                Set-Px $bmp (30 + $i) $j (HexColor "#252c38")
            }
        }
    }
}
# Clean top fan deck (no noisy yellow bolt dots)

# (50, 0, 24, 24): Side wall exterior (15x12.5 -> 30x25 placed below at (0,30))
# Let's place side wall right at (0, 30, 30, 25)
Paint-JappaPlate $bmp 0 30 30 25 $palRackMid -seed 23 -softBevel $true -diagSheen $true
# Dark recessed louver bay on front-half of side wall (x=4..16, y=3..22)
Paint-JappaPlate $bmp 4 33 12 19 $palCavity -seed 27 -softBevel $false -diagSheen $false
# Riveted removable access panel on back-half (x=18..27, y=3..22)
Paint-JappaPlate $bmp 18 33 9 19 $palRackDark -seed 29 -rivets $true -softBevel $true
# Horizontal seam split on rear panel (matches concept!)
for ($i = 19; $i -lt 26; $i++) {
    Set-Px $bmp $i 45 (HexColor "#252b36")
    Set-Px $bmp $i 46 (HexColor "#535d70")
}
# Recessed top/bottom brass trim ticks
Fill-Rect $bmp 1 30 3 1 "#b87d2e"; Fill-Rect $bmp 26 30 3 1 "#b87d2e"
Fill-Rect $bmp 1 54 3 1 "#8a5a1e"; Fill-Rect $bmp 26 54 3 1 "#8a5a1e"

# (30, 30, 24, 25): Rear back wall exterior (12x12.5 voxels) with twin circular exhaust grilles
Paint-JappaPlate $bmp 30 30 24 25 $palRackMid -seed 31 -softBevel $true -diagSheen $true
# Left & right raised rear seam channels
for ($j = 2; $j -lt 23; $j++) {
    Set-Px $bmp 33 (30 + $j) (HexColor "#1f232c")
    Set-Px $bmp 50 (30 + $j) (HexColor "#1f232c")
}
# Twin circular fan recesses centered at (42, 36.5) and (42, 47.5)
foreach ($fcy in @(36.5, 47.5)) {
    for ($j = 0; $j -lt 11; $j++) {
        for ($i = 0; $i -lt 12; $i++) {
            $px = 36 + $i; $py = [int]([Math]::Floor($fcy - 5)) + $j
            $dx = $px - 41.5; $dy = $py - $fcy
            $d = [Math]::Sqrt($dx*$dx + $dy*$dy)
            if ($d -le 5.2 -and $d -ge 4.1) {
                Set-Px $bmp $px $py (HexColor $(if ($dx + $dy -lt 0) { "#8692a3" } else { "#2a303b" }))
            } elseif ($d -lt 4.1) {
                if ($d -lt 1.3) {
                    Set-Px $bmp $px $py (HexColor "#b87d2e")
                } else {
                    $ang = [Math]::Atan2($dy, $dx)
                    $blade = [Math]::Sin($ang * 5.0 + $d * 0.4)
                    Set-Px $bmp $px $py (HexColor $(if ($blade -gt 0.25) { "#3e4656" } else { "#12161d" }))
                }
            }
        }
    }
}
# Clean rear plate corners

# (54, 0, 30, 25): Interior cavity backplane PCB + inner side walls (visible when empty!)
Paint-JappaPlate $bmp 54 0 30 25 $palCavity -seed 41 -softBevel $false -diagSheen $false
# Vertical copper bus power traces + dark slot connectors
for ($slot = 0; $slot -lt 4; $slot++) {
    $sy = 2 + $slot * 6
    # Slot backplane connector bar
    Fill-Rect $bmp 57 $sy 18 3 "#232a36"
    for ($i = 0; $i -lt 14; $i += 2) {
        Set-Px $bmp (59 + $i) ($sy + 1) (HexColor "#ab5938")
    }
    # Little dark copper vertical bus rails left & right
    Set-Px $bmp 56 ($sy + 1) (HexColor "#b87d2e")
    Set-Px $bmp 75 ($sy + 1) (HexColor "#b87d2e")
}

# (86, 0, 30, 3): Thin rim/edge strips for plates (15x1.5 voxels = 30x3 px)
Paint-JappaPlate $bmp 86 0 30 3 $palRackDark -seed 43 -softBevel $true
Fill-Rect $bmp 87 0 3 3 "#b87d2e"; Fill-Rect $bmp 112 0 3 3 "#b87d2e"
Set-Px $bmp 88 1 (HexColor "#f5cf73"); Set-Px $bmp 113 1 (HexColor "#f5cf73")

# (86, 4, 30, 3): Secondary dark plate rim (no brass corners, for inner lips)
Paint-JappaPlate $bmp 86 4 30 3 $palRackMid -seed 45 -softBevel $true

# (86, 8, 30, 3): Side wall front/back/top/bottom thin edge (15x1.5 voxels -> 30x3 px)
Paint-JappaPlate $bmp 86 8 30 3 $palRackDark -seed 47 -softBevel $true

# (86, 12, 24, 3): Back wall top/bottom edge (12x1.5 = 24x3 px)
Paint-JappaPlate $bmp 86 12 24 3 $palRackDark -seed 49 -softBevel $true

# (68, 88, 30, 25): Horizontally flipped copy of side wall for WEST (-X) face so slats sit right over the dark cavity!
for ($j = 0; $j -lt 25; $j++) {
    for ($i = 0; $i -lt 30; $i++) {
        $srcC = $bmp.GetPixel((29 - $i), (30 + $j))
        Set-Px $bmp (68 + $i) (88 + $j) $srcC
    }
}

# (0, 56, 24, 20): 4 UNIQUE Blade Front Bezels (each 24x5 px, 12x2.5 voxels)
for ($b = 0; $b -lt 4; $b++) {
    $by = 56 + $b * 5
    Paint-JappaPlate $bmp 0 $by 24 5 $palSteel -seed (60 + $b * 7) -softBevel $true -diagSheen $false
    # Subtle dark bevel line along bottom of each blade face
    for ($i = 0; $i -lt 24; $i++) { Set-Px $bmp $i ($by + 4) (HexColor "#3c4454") }
    # Left 4 vertical intake micro-vents (matching concept art!)
    for ($v = 0; $v -lt 4; $v++) {
        $vx = 5 + $v * 2
        Set-Px $bmp $vx ($by + 1) (HexColor "#171c24")
        Set-Px $bmp $vx ($by + 2) (HexColor "#171c24")
        Set-Px $bmp $vx ($by + 3) (HexColor "#252c38")
    }
    # Clean brushed middle faceplate
    # Right copper heat-pipe louver fins aligned directly UNDER the LED bar (px 16..20, rows 2..3)
    for ($f = 0; $f -lt 5; $f++) {
        $fx = 16 + $f
        Set-Px $bmp $fx ($by + 2) (HexColor $(if ($f % 2 -eq 0) { "#ab5938" } else { "#572b1b" }))
        Set-Px $bmp $fx ($by + 3) (HexColor $(if ($f % 2 -eq 0) { "#d17c52" } else { "#804028" }))
    }
    # Tiny dark recessed bezel socket for the LED bar (pixels 16..20, row 1)
    Fill-Rect $bmp 16 ($by + 1) 5 1 "#101319"
    # Right micro-latch seam
    Set-Px $bmp 22 ($by + 2) (HexColor "#2a303b")
}

# (24, 56, 24, 25): Blade top/bottom casing (12x12.5 voxels)
Paint-JappaPlate $bmp 24 56 24 25 $palRackMid -seed 71 -softBevel $true -diagSheen $true
# Subtle internal heat-pipe channel lines on top of blade
for ($i = 4; $i -lt 20; $i += 4) {
    for ($j = 3; $j -lt 22; $j++) {
        Set-Px $bmp (24 + $i) (56 + $j) (HexColor "#2a303b")
    }
}

# (48, 56, 25, 5): Blade side casing (12.5x2.5 voxels)
Paint-JappaPlate $bmp 48 56 25 5 $palRackDark -seed 73 -softBevel $true

# (48, 62, 24, 5): Blade rear casing (12x2.5 voxels)
Paint-JappaPlate $bmp 48 62 24 5 $palCavity -seed 75 -softBevel $true
Fill-Rect $bmp 51 64 6 2 "#ab5938"
Fill-Rect $bmp 63 64 6 2 "#69758c"

# (76, 56, 16, 28): Clean Brushed Steel (rails, grab handles, fan blades, guards, shroud) - NO zebra ticks!
Paint-JappaPlate $bmp 76 56 16 28 $palSteel -seed 81 -softBevel $false -diagSheen $true

# (92, 56, 16, 28): Warm Brass / Copper corner clamps & collar bands
Paint-JappaPlate $bmp 92 56 16 28 $palBrass -seed 85 -softBevel $true -diagSheen $true
# Deeper copper band strip at (92, 70, 16, 14)
Paint-JappaPlate $bmp 92 70 16 14 $palCopper -seed 87 -softBevel $true -diagSheen $true

# (108, 56, 16, 28): Angled side louver slats (cool dark steel with crisp top sheen)
Paint-JappaPlate $bmp 108 56 16 28 $palRackMid -seed 91 -softBevel $true -diagSheen $false
for ($j = 0; $j -lt 28; $j++) {
    Set-Px $bmp 108 (56 + $j) (HexColor "#8694ad")
    Set-Px $bmp 123 (56 + $j) (HexColor "#1f232c")
}

# (0, 82, 24, 24): Corner bumper columns (dark gunmetal with crisp steel highlights)
Paint-JappaPlate $bmp 0 82 24 24 $palRackDark -seed 95 -softBevel $true -diagSheen $true
# Feet strip (24, 82, 12, 12)
Paint-JappaPlate $bmp 24 82 12 12 $palRackDark -seed 97 -softBevel $true

# (0, 108, 32, 10): Status LED bars for s0..s3!
# Each status gets an 8x4 block:
#   off (s0):      (0, 108)
#   green (s1):    (8, 108)
#   amber (s2):    (16, 108)
#   red (s3):      (24, 108)
$ledDefs = @(
    @{ x=0;  c0="#1a2229"; c1="#28333d"; c2="#354452"; c3="#425363" }, # s0 off
    @{ x=8;  c0="#144d2a"; c1="#248f48"; c2="#45d16e"; c3="#b8ffd0" }, # s1 nominal green
    @{ x=16; c0="#66300c"; c1="#bd6319"; c2="#f5a623"; c3="#fff0a6" }, # s2 overheating amber
    @{ x=24; c0="#591216"; c1="#a82228"; c2="#eb4034"; c3="#ffc4b0" }  # s3 meltdown red
)
foreach ($ld in $ledDefs) {
    Fill-Rect $bmp $ld.x 108 8 4 $ld.c0
    Fill-Rect $bmp ($ld.x + 1) 108 6 3 $ld.c1
    Fill-Rect $bmp ($ld.x + 1) 109 4 1 $ld.c2
    Set-Px $bmp ($ld.x + 2) 109 (HexColor $ld.c3)
    Set-Px $bmp ($ld.x + 3) 109 (HexColor $ld.c3)
    # Bright horizontal 5x1 strip ready for blade LED front face (x+1..x+6, y=109)
    Set-Px $bmp ($ld.x + 1) 109 (HexColor $ld.c1)
    Set-Px $bmp ($ld.x + 2) 109 (HexColor $ld.c3)
    Set-Px $bmp ($ld.x + 3) 109 (HexColor $ld.c3)
    Set-Px $bmp ($ld.x + 4) 109 (HexColor $ld.c2)
    Set-Px $bmp ($ld.x + 5) 109 (HexColor $ld.c1)
}

# (40, 82, 24, 24): Recessed louver mesh interior dark strip (for clean top/bottom inner edges)
Paint-JappaPlate $bmp 40 82 24 24 $palCavity -seed 99 -softBevel $false -diagSheen $false

# (68, 88, 28, 28): Fan blade brushed iron accent + brass hub cap (kept empty; 68,88 used by west side wall!)

$bmp.Save($ATLAS_PATH, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $ATLAS_PATH" -ForegroundColor Cyan

# Helper for uniform box faces mapping to a region (px,py) of size matching geometry * 2
function Box-Faces($w, $h, $d, [int]$px, [int]$py, [int]$sidePx=$px, [int]$sidePy=$py, [int]$topPx=$px, [int]$topPy=$py) {
    $wp = [int][Math]::Round($w * 2); $hp = [int][Math]::Round($h * 2); $dp = [int][Math]::Round($d * 2)
    return [ordered]@{
        north = FaceObj (Make-UV $px $py $wp $hp)
        south = FaceObj (Make-UV $px $py $wp $hp)
        east  = FaceObj (Make-UV $sidePx $sidePy $dp $hp)
        west  = FaceObj (Make-UV $sidePx $sidePy $dp $hp)
        up    = FaceObj (Make-UV $topPx $topPy $wp $dp)
        down  = FaceObj (Make-UV $topPx $topPy $wp $dp)
    }
}

# Preserve exact original display transforms
$display = [ordered]@{
    gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
    ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
    fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
    thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
    firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
    firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
}

# ==============================================================================
# 2. GENERATE ALL 20 MODEL VARIANTS (f0..f4 x s0..s3)
# ==============================================================================
for ($filled = 0; $filled -le 4; $filled++) {
    for ($status = 0; $status -le 3; $status++) {
        $els = New-Object System.Collections.ArrayList

        $ledX = $status * 8
        $ledLight = switch ($status) { 0 { 0 } 1 { 12 } 2 { 14 } 3 { 15 } }

        # --- 4 Corner Feet (y=0..0.5) ---
        foreach ($fx in @(1.0, 13.0)) {
            foreach ($fz in @(1.0, 13.0)) {
                $nm = "foot_$([int]$fx)_$([int]$fz)"
                [void]$els.Add((Make-Elem $nm @($fx, 0.0, $fz) @(($fx+2.0), 0.5, ($fz+2.0)) (Box-Faces 2.0 0.5 2.0 24 82)))
            }
        }

        # --- Base Plate (y=0.5..2.0, 15x1.5x15) ---
        [void]$els.Add((Make-Elem "base_plate" @(0.5, 0.5, 0.5) @(15.5, 2.0, 15.5) ([ordered]@{
            north = FaceObj (Make-UV 86 0 30 3)
            south = FaceObj (Make-UV 86 0 30 3)
            east  = FaceObj (Make-UV 86 0 30 3)
            west  = FaceObj (Make-UV 86 0 30 3)
            up    = FaceObj (Make-UV 0 0 30 30)
            down  = FaceObj (Make-UV 0 0 30 30)
        })))

        # --- Top Frame Ring around Recessed Exhaust Fan (y=14.5..15.5, leaves 10x10 opening!) ---
        # Front/Back top beams (15x1x2.5)
        [void]$els.Add((Make-Elem "top_frame_n" @(0.5, 14.5, 0.5) @(15.5, 15.5, 3.0) ([ordered]@{
            north = FaceObj (Make-UV 86 0 30 2)
            south = FaceObj (Make-UV 86 4 30 2)
            east  = FaceObj (Make-UV 86 4 5 2)
            west  = FaceObj (Make-UV 86 4 5 2)
            up    = FaceObj (Make-UV 0 0 30 5)
            down  = FaceObj (Make-UV 0 0 30 5)
        })))
        [void]$els.Add((Make-Elem "top_frame_s" @(0.5, 14.5, 13.0) @(15.5, 15.5, 15.5) ([ordered]@{
            north = FaceObj (Make-UV 86 4 30 2)
            south = FaceObj (Make-UV 86 0 30 2)
            east  = FaceObj (Make-UV 86 4 5 2)
            west  = FaceObj (Make-UV 86 4 5 2)
            up    = FaceObj (Make-UV 0 25 30 5)
            down  = FaceObj (Make-UV 0 25 30 5)
        })))
        # Left/Right top beams (2.5x1x10)
        [void]$els.Add((Make-Elem "top_frame_w" @(0.5, 14.5, 3.0) @(3.0, 15.5, 13.0) ([ordered]@{
            north = FaceObj (Make-UV 86 4 5 2)
            south = FaceObj (Make-UV 86 4 5 2)
            east  = FaceObj (Make-UV 86 4 20 2)
            west  = FaceObj (Make-UV 86 0 20 2)
            up    = FaceObj (Make-UV 0 5 5 20)
            down  = FaceObj (Make-UV 0 5 5 20)
        })))
        [void]$els.Add((Make-Elem "top_frame_e" @(13.0, 14.5, 3.0) @(15.5, 15.5, 13.0) ([ordered]@{
            north = FaceObj (Make-UV 86 4 5 2)
            south = FaceObj (Make-UV 86 4 5 2)
            east  = FaceObj (Make-UV 86 0 20 2)
            west  = FaceObj (Make-UV 86 4 20 2)
            up    = FaceObj (Make-UV 25 5 5 20)
            down  = FaceObj (Make-UV 25 5 5 20)
        })))

        # --- Recessed Exhaust Fan Pit Floor (y=14.0..14.5, 10x10) ---
        [void]$els.Add((Make-Elem "top_fan_deck" @(3.0, 14.0, 3.0) @(13.0, 14.5, 13.0) ([ordered]@{
            north = FaceObj (Make-UV 40 82 20 1)
            south = FaceObj (Make-UV 40 82 20 1)
            east  = FaceObj (Make-UV 40 82 20 1)
            west  = FaceObj (Make-UV 40 82 20 1)
            up    = FaceObj (Make-UV 30 0 20 20)
            down  = FaceObj (Make-UV 0 0 20 20)
        })))

        # --- Raised Brushed-Steel Top Fan Shroud Collar (y=15.5..16.0) ---
        [void]$els.Add((Make-Elem "fan_shroud_n" @(3.0, 15.5, 2.5) @(13.0, 16.0, 3.5) (Box-Faces 10.0 0.5 1.0 76 56)))
        [void]$els.Add((Make-Elem "fan_shroud_s" @(3.0, 15.5, 12.5) @(13.0, 16.0, 13.5) (Box-Faces 10.0 0.5 1.0 76 56)))
        [void]$els.Add((Make-Elem "fan_shroud_w" @(2.5, 15.5, 3.5) @(3.5, 16.0, 12.5) (Box-Faces 1.0 0.5 9.0 76 56)))
        [void]$els.Add((Make-Elem "fan_shroud_e" @(12.5, 15.5, 3.5) @(13.5, 16.0, 12.5) (Box-Faces 1.0 0.5 9.0 76 56)))

        # 4 Brass Corner Clamp Bolts on top shroud
        foreach ($bx in @(2.5, 12.5)) {
            foreach ($bz in @(2.5, 12.5)) {
                [void]$els.Add((Make-Elem "top_brass_$([int]$bx)_$([int]$bz)" @($bx, 15.5, $bz) @(($bx+1.0), 16.0, ($bz+1.0)) (Box-Faces 1.0 0.5 1.0 92 56)))
            }
        }

        # Sculpted Crossed Turbine Blades inside top exhaust pit (rotated 0 & 45 deg Y!)
        [void]$els.Add((Make-Elem "fan_blade_a" @(4.0, 14.5, 7.5) @(12.0, 15.0, 8.5) (Box-Faces 8.0 0.5 1.0 108 56) -inflate (-0.008)))
        [void]$els.Add((Make-Elem "fan_blade_b" @(7.5, 14.5, 4.0) @(8.5, 15.0, 12.0) (Box-Faces 1.0 0.5 8.0 108 56) -inflate (-0.008)))
        [void]$els.Add((Make-Elem "fan_blade_c" @(4.0, 14.5, 7.5) @(12.0, 15.0, 8.5) (Box-Faces 8.0 0.5 1.0 108 56) -rot ([ordered]@{ origin=@(8.0, 14.75, 8.0); axis="y"; angle=45 }) -inflate (-0.008)))
        [void]$els.Add((Make-Elem "fan_blade_d" @(7.5, 14.5, 4.0) @(8.5, 15.0, 12.0) (Box-Faces 1.0 0.5 8.0 108 56) -rot ([ordered]@{ origin=@(8.0, 14.75, 8.0); axis="y"; angle=45 }) -inflate (-0.008)))
        # Brass Center Turbine Hub Cap
        [void]$els.Add((Make-Elem "fan_hub" @(7.0, 14.5, 7.0) @(9.0, 15.5, 9.0) (Box-Faces 2.0 1.0 2.0 92 56)))

        # --- Left & Right Outer Walls (x=0.5..2.0 and 14.0..15.5, y=2.0..14.5) ---
        # In Minecraft Java: WEST u=0 is North(-Z), EAST u=0 is South(+Z)!
        [void]$els.Add((Make-Elem "left_wall" @(0.5, 2.0, 0.5) @(2.0, 14.5, 15.5) ([ordered]@{
            north = FaceObj (Make-UV 86 8 3 25)
            south = FaceObj (Make-UV 86 8 3 25)
            east  = FaceObj (Make-UV 54 0 30 25)
            west  = FaceObj (Make-UV 0 30 30 25)
            up    = FaceObj (Make-UV 86 8 3 30)
            down  = FaceObj (Make-UV 86 8 3 30)
        })))
        [void]$els.Add((Make-Elem "right_wall" @(14.0, 2.0, 0.5) @(15.5, 14.5, 15.5) ([ordered]@{
            north = FaceObj (Make-UV 86 8 3 25)
            south = FaceObj (Make-UV 86 8 3 25)
            east  = FaceObj (Make-UV 68 88 30 25)
            west  = FaceObj (Make-UV 54 0 30 25)
            up    = FaceObj (Make-UV 86 8 3 30)
            down  = FaceObj (Make-UV 86 8 3 30)
        })))

        # --- Back Wall (z=14.0..15.5, x=2.0..14.0, y=2.0..14.5) ---
        [void]$els.Add((Make-Elem "back_wall" @(2.0, 2.0, 14.0) @(14.0, 14.5, 15.5) ([ordered]@{
            north = FaceObj (Make-UV 54 0 24 25)
            south = FaceObj (Make-UV 30 30 24 25)
            east  = FaceObj (Make-UV 86 12 3 25)
            west  = FaceObj (Make-UV 86 12 3 25)
            up    = FaceObj (Make-UV 86 12 24 3)
            down  = FaceObj (Make-UV 86 12 24 3)
        })))

        # --- Sculpted 45-deg Chamfered Vertical Corner Armor Bumpers + Brass Collars ---
        $corners = @(
            @{ n="fl"; x=0.5; z=0.5; ox=1.0; oz=1.0 },
            @{ n="fr"; x=14.5; z=0.5; ox=15.0; oz=1.0 },
            @{ n="bl"; x=0.5; z=14.5; ox=1.0; oz=15.0 },
            @{ n="br"; x=14.5; z=14.5; ox=15.0; oz=15.0 }
        )
        foreach ($c in $corners) {
            [void]$els.Add((Make-Elem "chamfer_$($c.n)" @($c.x, 2.0, $c.z) @(($c.x+1.0), 14.5, ($c.z+1.0)) (Box-Faces 1.0 12.5 1.0 0 82) `
                -rot ([ordered]@{ origin=@($c.ox, 8.25, $c.oz); axis="y"; angle=45 }) -inflate (-0.008)))
            # Brass collar bands flush inside top & bottom plates (zero overlap!)
            [void]$els.Add((Make-Elem "brass_top_$($c.n)" @($c.x, 13.5, $c.z) @(($c.x+1.0), 14.5, ($c.z+1.0)) (Box-Faces 1.0 1.0 1.0 92 56) `
                -rot ([ordered]@{ origin=@($c.ox, 14.0, $c.oz); axis="y"; angle=45 }) -inflate (-0.004)))
            [void]$els.Add((Make-Elem "brass_bot_$($c.n)" @($c.x, 2.0, $c.z) @(($c.x+1.0), 3.0, ($c.z+1.0)) (Box-Faces 1.0 1.0 1.0 92 56) `
                -rot ([ordered]@{ origin=@($c.ox, 2.5, $c.oz); axis="y"; angle=45 }) -inflate (-0.004)))
        }

        # --- Sculpted Angled Side Louver Intake Slats (Left & Right, tilted ±22.5 deg!) ---
        for ($l = 0; $l -lt 5; $l++) {
            $ly = 4.0 + $l * 2.0
            [void]$els.Add((Make-Elem "louver_l_$l" @(0.0, $ly, 2.5) @(0.5, ($ly+1.0), 8.5) (Box-Faces 0.5 1.0 6.0 108 56) `
                -rot ([ordered]@{ origin=@(0.5, ($ly+0.5), 5.5); axis="z"; angle=-22.5 }) -inflate (-0.008)))
            [void]$els.Add((Make-Elem "louver_r_$l" @(15.5, $ly, 2.5) @(16.0, ($ly+1.0), 8.5) (Box-Faces 0.5 1.0 6.0 108 56) `
                -rot ([ordered]@{ origin=@(15.5, ($ly+0.5), 5.5); axis="z"; angle=22.5 }) -inflate (-0.008)))
        }

        # --- Rear Twin Fan Guard Bars (z=15.5..16.0) ---
        foreach ($gy in @(5.0, 10.5)) {
            [void]$els.Add((Make-Elem "rear_guard_h_$([int]$gy)" @(4.0, $gy, 15.5) @(12.0, ($gy+0.5), 16.0) (Box-Faces 8.0 0.5 0.5 76 56)))
        }
        [void]$els.Add((Make-Elem "rear_guard_v" @(7.75, 2.5, 15.5) @(8.25, 13.5, 16.0) (Box-Faces 0.5 11.0 0.5 76 56)))

        # --- Front Vertical Brushed-Steel Mounting Rails ---
        [void]$els.Add((Make-Elem "rail_left" @(1.5, 2.0, 0.0) @(2.0, 14.5, 0.5) (Box-Faces 0.5 12.5 0.5 76 56)))
        [void]$els.Add((Make-Elem "rail_right" @(14.0, 2.0, 0.0) @(14.5, 14.5, 0.5) (Box-Faces 0.5 12.5 0.5 76 56)))

        # --- Chassis Top-Header Power/Status LED Bar (shows s0..s3 even when f0 is empty!) ---
        [void]$els.Add((Make-Elem "header_led" @(6.5, 14.75, 0.0) @(9.5, 15.25, 0.5) ([ordered]@{
            north = FaceObj (Make-UV ($ledX + 1) 109 6 1)
            south = FaceObj (Make-UV ($ledX + 1) 109 6 1)
            east  = FaceObj (Make-UV ($ledX + 1) 109 1 1)
            west  = FaceObj (Make-UV ($ledX + 1) 109 1 1)
            up    = FaceObj (Make-UV ($ledX + 1) 109 6 1)
            down  = FaceObj (Make-UV ($ledX + 1) 109 6 1)
        }) -light $ledLight))

        # --- Bay Divider Shelves (visible clearly when bays are empty!) ---
        for ($d = 1; $d -le 3; $d++) {
            $dy = 2.0 + $d * 3.0
            [void]$els.Add((Make-Elem "bay_shelf_$d" @(2.0, $dy, 1.5) @(14.0, ($dy+0.5), 14.0) (Box-Faces 12.0 0.5 12.5 48 56 48 56 24 56)))
        }

        # --- Installed Server Blades (1..$filled, bottom to top) ---
        for ($b = 0; $b -lt $filled; $b++) {
            $by = 2.5 + $b * 3.0
            $bTexY = 56 + $b * 5
            $bn = $b + 1

            # Blade Main Chassis (12 x 2.5 x 12.5 -> front 24x5 px)
            [void]$els.Add((Make-Elem "blade${bn}_body" @(2.0, $by, 1.0) @(14.0, ($by+2.5), 13.5) ([ordered]@{
                north = FaceObj (Make-UV 0 $bTexY 24 5)
                south = FaceObj (Make-UV 48 62 24 5)
                east  = FaceObj (Make-UV 48 56 25 5)
                west  = FaceObj (Make-UV 48 56 25 5)
                up    = FaceObj (Make-UV 24 56 24 25)
                down  = FaceObj (Make-UV 24 56 24 25)
            })))

            # Left & Right Vertical Brushed-Steel Pull Handles (0.5 x 1.5 x 0.5)
            [void]$els.Add((Make-Elem "blade${bn}_hdl_l" @(2.5, ($by+0.5), 0.5) @(3.0, ($by+2.0), 1.0) (Box-Faces 0.5 1.5 0.5 76 56)))
            [void]$els.Add((Make-Elem "blade${bn}_hdl_r" @(13.0, ($by+0.5), 0.5) @(13.5, ($by+2.0), 1.0) (Box-Faces 0.5 1.5 0.5 76 56)))

            # Crisp Glowing Status LED Bar (2.5 x 0.5 x 0.5 -> 5x1x1 px, light 0/12/14/15)
            [void]$els.Add((Make-Elem "blade${bn}_led" @(10.0, ($by+1.5), 0.5) @(12.5, ($by+2.0), 1.0) ([ordered]@{
                north = FaceObj (Make-UV ($ledX + 1) 109 5 1)
                south = FaceObj (Make-UV ($ledX + 1) 109 5 1)
                east  = FaceObj (Make-UV ($ledX + 1) 109 1 1)
                west  = FaceObj (Make-UV ($ledX + 1) 109 1 1)
                up    = FaceObj (Make-UV ($ledX + 1) 109 5 1)
                down  = FaceObj (Make-UV ($ledX + 1) 109 5 1)
            }) -light $ledLight))
        }

        $model = [ordered]@{
            format_version = "26.3"
            credit = "TOMYEN Jappa 3D Overhaul (build_server_rack.ps1)"
            texture_size = @(128, 128)
            textures = [ordered]@{
                "0" = "tomyen:block/server_rack_atlas"
                particle = "tomyen:block/server_rack_atlas"
            }
            elements = $els
            display = $display
        }

        $label = "server_rack_f${filled}_s${status}"
        Audit-Model $model $label
        $jsonPath = Join-Path $OUT_DIR "$label.json"
        [System.IO.File]::WriteAllText($jsonPath, ($model | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
    }
}
Write-Host "DONE: Generated all 20 server_rack variants!" -ForegroundColor Green
