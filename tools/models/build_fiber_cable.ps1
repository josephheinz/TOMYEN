# ==============================================================================
# TOMYEN 3D Model Builder: fiber_cable (12 exact multipart + standalone JSONs)
# Strict 2.000 px/voxel (128x128 Mojang Jappa atlas), 0 mixels, 0 violations.
# ==============================================================================
Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$ATLAS_PATH = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block\fiber_cable_atlas.png"
$OUT_DIR    = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path (Split-Path $ATLAS_PATH) | Out-Null
New-Item -ItemType Directory -Force -Path $OUT_DIR | Out-Null

function Fill-Rect($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string]$hex) {
    $c = HexColor $hex
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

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

# ==============================================================================
# 1. PAINT 128x128 MOJANG JAPPA ATLAS
# ==============================================================================
$bmp = New-Atlas 128 128

$palDark  = @("#1f242e", "#2d3442", "#3e4759", "#525d73", "#6a7791")
$palSteel = @("#4e5866", "#6a7585", "#8996a8", "#aab7c9", "#cdd9e8")
$palBrass = @("#5c3a14", "#8a5a1e", "#b87d2e", "#dca346", "#f5cf73")
$palCopper= @("#572b1b", "#804028", "#ab5938", "#d17c52", "#eda379")

# (0, 0, 20, 20): Dark armored hub plinth/housing plate
Paint-JappaPlate $bmp 0 0 20 20 $palDark -seed 13 -rivets $true -softBevel $true -diagSheen $true

# (20, 0, 16, 28): Brushed steel collar clamp bands & cross-straps
Paint-JappaPlate $bmp 20 0 16 28 $palSteel -seed 17 -softBevel $true -diagSheen $true

# (36, 0, 16, 16): Warm brass corner bolt caps & brackets
Paint-JappaPlate $bmp 36 0 16 16 $palBrass -seed 23 -softBevel $true -diagSheen $true

# (52, 0, 16, 16): Copper rivets / clamp flange accents
Paint-JappaPlate $bmp 52 0 16 16 $palCopper -seed 29 -softBevel $true -diagSheen $true

# (0, 24, 16, 32): Armored U-channel base/walls + riser column
Paint-JappaPlate $bmp 0 24 16 32 $palDark -seed 31 -softBevel $true -diagSheen $true
# subtle longitudinal bevel highlights
for ($j = 0; $j -lt 32; $j++) {
    Set-Px $bmp 1 (24 + $j) (HexColor "#525d73")
    Set-Px $bmp 14 (24 + $j) (HexColor "#181c24")
}

# (20, 32, 16, 12): Clean steel clamping collar outer cheek
Paint-JappaPlate $bmp 20 32 16 12 $palSteel -seed 37 -softBevel $true -diagSheen $false

# Optical Fiber State Palettes packed vertically in right half of atlas (x=72..126):
#   off (y=0):  dark unlit teal-slate glass
#   on  (y=36): glowing cyan optical core
#   hot (y=72): glowing crimson-orange thermal overload
$states = @(
    @{ name="off"; y=0;  light=0;  pal=@("#121f26", "#1a2d36", "#233d4a", "#2e4e5e", "#3b6275") },
    @{ name="on";  y=36; light=14; pal=@("#0f5e6e", "#1b96ab", "#33d4de", "#8cf9ff", "#e0ffff") },
    @{ name="hot"; y=72; light=15; pal=@("#5e1416", "#a82422", "#e6522e", "#ffa242", "#fff0a6") }
)

foreach ($st in $states) {
    $sy = $st.y
    # Ribbon core strip (x=72..84, h=30) -> covers horizontal arm ribbon (6x10 px) & vertical riser strips (4x25 px)
    $cols = @($st.pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt 30; $j++) {
        for ($i = 0; $i -lt 12; $i++) {
            $cx = 5.5
            $dist = [Math]::Abs($i - $cx) / 5.5
            $pulse = [Math]::Sin($j * 0.65) * 0.45
            $val = 3.85 - $dist * 2.5 + $pulse
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp (72 + $i) ($sy + $j) $cols[$idx]
        }
    }
    # Glowing splitter crystal dome (x=88..98, h=10 -> 8x8 px top + 8x2 px side)
    Paint-GlowCore $bmp 88 $sy 8 8 $st.pal
    # Bright stepped crown jewel (x=98..106, h=8 -> 6x6 px)
    Paint-GlowCore $bmp 98 $sy 6 6 $st.pal
    # Subtle inner glass glint pixel
    if ($st.name -ne "off") {
        Set-Px $bmp 90 ($sy + 2) (HexColor "#ffffff")
        Set-Px $bmp 100 ($sy + 1) (HexColor "#ffffff")
    }
    # End-cap glowing cross-section (x=108..116, h=6 -> 6x3 px) — bright even optical fill
    Paint-GlowCore $bmp 108 $sy 6 3 $st.pal
    # Vertical fiber thin strip (x=116..122, h=28 -> 4x25 px, bright down middle!)
    for ($j = 0; $j -lt 28; $j++) {
        $pulse = [Math]::Sin($j * 0.55) * 0.5
        Set-Px $bmp 116 ($sy + $j) $cols[1]
        Set-Px $bmp 117 ($sy + $j) $cols[[int][Math]::Round((ClampVal (3.2 + $pulse) 0 4))]
        Set-Px $bmp 118 ($sy + $j) $cols[[int][Math]::Round((ClampVal (3.8 + $pulse) 0 4))]
        Set-Px $bmp 119 ($sy + $j) $cols[1]
    }
}

$bmp.Save($ATLAS_PATH, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $ATLAS_PATH" -ForegroundColor Cyan

# Helper: build Hub elements for a given state
function Get-HubElements($st) {
    $sy = $st.y; $lt = $st.light
    $els = New-Object System.Collections.ArrayList

    # Low chamfered octagonal base plinth (y=0..1.0)
    [void]$els.Add((Make-Elem "hub_base_x" @(4.5, 0.0, 5.0) @(11.5, 1.0, 11.0) (Box-Faces 7.0 1.0 6.0 0 0)))
    [void]$els.Add((Make-Elem "hub_base_z" @(5.0, 0.0, 4.5) @(11.0, 1.0, 11.5) (Box-Faces 6.0 1.0 7.0 0 0) -inflate (-0.004)))

    # 4 Chamfered 45-deg Corner Armor Brackets + Brass Corner Bolts
    $corners = @(
        @{ n="nw"; x=4.5; z=4.5; ox=5.25; oz=5.25 },
        @{ n="ne"; x=10.0; z=4.5; ox=10.75; oz=5.25 },
        @{ n="sw"; x=4.5; z=10.0; ox=5.25; oz=10.75 },
        @{ n="se"; x=10.0; z=10.0; ox=10.75; oz=10.75 }
    )
    foreach ($c in $corners) {
        [void]$els.Add((Make-Elem "hub_chamfer_$($c.n)" @($c.x, 0.0, $c.z) @(($c.x+1.5), 1.5, ($c.z+1.5)) (Box-Faces 1.5 1.5 1.5 0 0) `
            -rot ([ordered]@{ origin=@($c.ox, 0.75, $c.oz); axis="y"; angle=45 }) -inflate (-0.008)))
        [void]$els.Add((Make-Elem "hub_bolt_$($c.n)" @(($c.x+0.25), 1.5, ($c.z+0.25)) @(($c.x+1.25), 2.0, ($c.z+1.25)) (Box-Faces 1.0 0.5 1.0 36 0)))
    }

    # Central Armored Core Housing (y=1.0..3.5, 6x2.5x6)
    [void]$els.Add((Make-Elem "hub_body" @(5.0, 1.0, 5.0) @(11.0, 3.5, 11.0) (Box-Faces 6.0 2.5 6.0 0 0)))

    # Luminous Optical Splitter Core Dome (y=3.5..4.5, 4x1x4) — sides sample bright middle band!
    [void]$els.Add((Make-Elem "hub_core" @(6.0, 3.5, 6.0) @(10.0, 4.5, 10.0) ([ordered]@{
        north = FaceObj (Make-UV 88 ($sy + 3) 8 2)
        south = FaceObj (Make-UV 88 ($sy + 3) 8 2)
        east  = FaceObj (Make-UV 88 ($sy + 3) 8 2)
        west  = FaceObj (Make-UV 88 ($sy + 3) 8 2)
        up    = FaceObj (Make-UV 88 $sy 8 8)
        down  = FaceObj (Make-UV 88 $sy 8 8)
    }) -light $lt))

    # Stepped Bright Optical Crown (y=4.5..5.0, 3x0.5x3) — sides sample bright middle row!
    [void]$els.Add((Make-Elem "hub_crown" @(6.5, 4.5, 6.5) @(9.5, 5.0, 9.5) ([ordered]@{
        north = FaceObj (Make-UV 98 ($sy + 2) 6 1)
        south = FaceObj (Make-UV 98 ($sy + 2) 6 1)
        east  = FaceObj (Make-UV 98 ($sy + 2) 6 1)
        west  = FaceObj (Make-UV 98 ($sy + 2) 6 1)
        up    = FaceObj (Make-UV 98 $sy 6 6)
        down  = FaceObj (Make-UV 98 $sy 6 6)
    }) -light $lt))

    # Brushed-Steel Protective Cross-Strap Retainers over optical dome
    [void]$els.Add((Make-Elem "hub_strap_x" @(5.0, 4.5, 7.5) @(11.0, 5.0, 8.5) (Box-Faces 6.0 0.5 1.0 20 0) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "hub_strap_z" @(7.5, 4.5, 5.0) @(8.5, 5.0, 11.0) (Box-Faces 1.0 0.5 6.0 20 0) -inflate (-0.008)))
    # Side vertical legs connecting straps to hub housing
    [void]$els.Add((Make-Elem "hub_leg_w" @(5.0, 3.5, 7.5) @(5.5, 4.5, 8.5) (Box-Faces 0.5 1.0 1.0 20 0)))
    [void]$els.Add((Make-Elem "hub_leg_e" @(10.5, 3.5, 7.5) @(11.0, 4.5, 8.5) (Box-Faces 0.5 1.0 1.0 20 0)))
    [void]$els.Add((Make-Elem "hub_leg_n" @(7.5, 3.5, 5.0) @(8.5, 4.5, 5.5) (Box-Faces 1.0 1.0 0.5 20 0)))
    [void]$els.Add((Make-Elem "hub_leg_s" @(7.5, 3.5, 10.5) @(8.5, 4.5, 11.0) (Box-Faces 1.0 1.0 0.5 20 0)))

    return $els
}

# Helper: build North Arm elements (z=0.0..5.0 flush to block edge!)
function Get-ArmElements($st, [string]$suffix = "") {
    $sy = $st.y; $lt = $st.light
    $els = New-Object System.Collections.ArrayList

    # Armored U-channel base trough (z=0..5.0, y=0..1.5, w=5.0)
    [void]$els.Add((Make-Elem "arm_base$suffix" @(5.5, 0.0, 0.0) @(10.5, 1.5, 5.0) (Box-Faces 5.0 1.5 5.0 0 24)))
    # Twin side armored guard rails flanking the luminous fiber core
    [void]$els.Add((Make-Elem "arm_rail_l$suffix" @(5.5, 1.5, 0.0) @(6.5, 2.5, 5.0) (Box-Faces 1.0 1.0 5.0 0 24)))
    [void]$els.Add((Make-Elem "arm_rail_r$suffix" @(9.5, 1.5, 0.0) @(10.5, 2.5, 5.0) (Box-Faces 1.0 1.0 5.0 0 24)))
    # Luminous fiber-optic core ribbon (flush to z=0, peeks above guard rails for crisp side glow!)
    [void]$els.Add((Make-Elem "arm_fiber$suffix" @(6.5, 1.5, 0.0) @(9.5, 3.0, 5.0) ([ordered]@{
        north = FaceObj (Make-UV 72 ($sy + 4) 6 3)
        south = FaceObj (Make-UV 72 ($sy + 4) 6 3)
        east  = FaceObj (Make-UV 74 $sy 10 3)
        west  = FaceObj (Make-UV 74 $sy 10 3)
        up    = FaceObj (Make-UV 72 $sy 6 10)
        down  = FaceObj (Make-UV 72 $sy 6 10)
    }) -light $lt))
    # Brushed-steel U-arch clamping collar band with copper rivets (z=1.5..3.0, open over fiber core? No, arches snugly over!)
    [void]$els.Add((Make-Elem "arm_collar_l$suffix" @(5.0, 0.0, 1.5) @(6.0, 3.5, 3.0) (Box-Faces 1.0 3.5 1.5 20 32)))
    [void]$els.Add((Make-Elem "arm_collar_r$suffix" @(10.0, 0.0, 1.5) @(11.0, 3.5, 3.0) (Box-Faces 1.0 3.5 1.5 20 32)))
    [void]$els.Add((Make-Elem "arm_collar_top$suffix" @(5.0, 3.0, 1.5) @(11.0, 3.5, 3.0) (Box-Faces 6.0 0.5 1.5 20 0) -inflate (-0.004)))
    # Tiny copper fastener bolts atop collar
    [void]$els.Add((Make-Elem "arm_rivet_l$suffix" @(5.5, 3.5, 2.0) @(6.5, 4.0, 2.5) (Box-Faces 1.0 0.5 0.5 52 0)))
    [void]$els.Add((Make-Elem "arm_rivet_r$suffix" @(9.5, 3.5, 2.0) @(10.5, 4.0, 2.5) (Box-Faces 1.0 0.5 0.5 52 0)))

    return $els
}

# Helper: rotate an element around Y by 0, 90, 180, or 270 degrees (Minecraft CW viewed from +Y!)
function Rotate-ElemY($el, [int]$deg) {
    if ($deg -eq 0) { return $el }
    $f = $el.from; $t = $el.to
    $nf = @(0, $f[1], 0); $nt = @(0, $t[1], 0)
    $faces = [ordered]@{}
    $old = $el.faces
    switch ($deg) {
        90 {
            $nf[0] = [Math]::Round(16.0 - $t[2], 4); $nt[0] = [Math]::Round(16.0 - $f[2], 4)
            $nf[2] = $f[0]; $nt[2] = $t[0]
            if ($old.Contains("north")) { $faces["east"]  = $old["north"] }
            if ($old.Contains("east"))  { $faces["south"] = $old["east"] }
            if ($old.Contains("south")) { $faces["west"]  = $old["south"] }
            if ($old.Contains("west"))  { $faces["north"] = $old["west"] }
            if ($old.Contains("up"))    { $faces["up"]    = FaceObj $old["up"].uv 90 $old["up"].texture }
            if ($old.Contains("down"))  { $faces["down"]  = FaceObj $old["down"].uv 270 $old["down"].texture }
        }
        180 {
            $nf[0] = [Math]::Round(16.0 - $t[0], 4); $nt[0] = [Math]::Round(16.0 - $f[0], 4)
            $nf[2] = [Math]::Round(16.0 - $t[2], 4); $nt[2] = [Math]::Round(16.0 - $f[2], 4)
            if ($old.Contains("north")) { $faces["south"] = $old["north"] }
            if ($old.Contains("east"))  { $faces["west"]  = $old["east"] }
            if ($old.Contains("south")) { $faces["north"] = $old["south"] }
            if ($old.Contains("west"))  { $faces["east"]  = $old["west"] }
            if ($old.Contains("up"))    { $faces["up"]    = FaceObj $old["up"].uv 180 $old["up"].texture }
            if ($old.Contains("down"))  { $faces["down"]  = FaceObj $old["down"].uv 180 $old["down"].texture }
        }
        270 {
            $nf[0] = $f[2]; $nt[0] = $t[2]
            $nf[2] = [Math]::Round(16.0 - $t[0], 4); $nt[2] = [Math]::Round(16.0 - $f[0], 4)
            if ($old.Contains("north")) { $faces["west"]  = $old["north"] }
            if ($old.Contains("west"))  { $faces["south"] = $old["west"] }
            if ($old.Contains("south")) { $faces["east"]  = $old["south"] }
            if ($old.Contains("east"))  { $faces["north"] = $old["east"] }
            if ($old.Contains("up"))    { $faces["up"]    = FaceObj $old["up"].uv 270 $old["up"].texture }
            if ($old.Contains("down"))  { $faces["down"]  = FaceObj $old["down"].uv 90 $old["down"].texture }
        }
    }
    $out = [ordered]@{ name = $el.name; from = $nf; to = $nt }
    if ($el.Contains("light_emission")) { $out["light_emission"] = $el["light_emission"] }
    $out["faces"] = $faces
    return $out
}

# Helper: build Vertical Riser elements (y=3.5..16.0 flush to top block edge!)
function Get-UpElements($st) {
    $sy = $st.y; $lt = $st.light
    $els = New-Object System.Collections.ArrayList

    # Central dark steel riser column (4x12.5x4)
    [void]$els.Add((Make-Elem "riser_post" @(6.0, 3.5, 6.0) @(10.0, 16.0, 10.0) (Box-Faces 4.0 12.5 4.0 0 24)))
    # 4 vertical luminous fiber-optic strips running continuously up all 4 faces (y=3.5..16.0)
    [void]$els.Add((Make-Elem "riser_fiber_n" @(7.0, 3.5, 5.5) @(9.0, 16.0, 6.0) ([ordered]@{
        north = FaceObj (Make-UV 116 $sy 4 25); south = FaceObj (Make-UV 116 $sy 4 25)
        east  = FaceObj (Make-UV 116 $sy 1 25); west  = FaceObj (Make-UV 116 $sy 1 25)
        up    = FaceObj (Make-UV 108 $sy 4 1);  down  = FaceObj (Make-UV 108 $sy 4 1)
    }) -light $lt))
    [void]$els.Add((Make-Elem "riser_fiber_s" @(7.0, 3.5, 10.0) @(9.0, 16.0, 10.5) ([ordered]@{
        north = FaceObj (Make-UV 116 $sy 4 25); south = FaceObj (Make-UV 116 $sy 4 25)
        east  = FaceObj (Make-UV 116 $sy 1 25); west  = FaceObj (Make-UV 116 $sy 1 25)
        up    = FaceObj (Make-UV 108 $sy 4 1);  down  = FaceObj (Make-UV 108 $sy 4 1)
    }) -light $lt))
    [void]$els.Add((Make-Elem "riser_fiber_w" @(5.5, 3.5, 7.0) @(6.0, 16.0, 9.0) ([ordered]@{
        north = FaceObj (Make-UV 116 $sy 1 25); south = FaceObj (Make-UV 116 $sy 1 25)
        east  = FaceObj (Make-UV 116 $sy 4 25); west  = FaceObj (Make-UV 116 $sy 4 25)
        up    = FaceObj (Make-UV 108 $sy 1 4);  down  = FaceObj (Make-UV 108 $sy 1 4)
    }) -light $lt))
    [void]$els.Add((Make-Elem "riser_fiber_e" @(10.0, 3.5, 7.0) @(10.5, 16.0, 9.0) ([ordered]@{
        north = FaceObj (Make-UV 116 $sy 1 25); south = FaceObj (Make-UV 116 $sy 1 25)
        east  = FaceObj (Make-UV 116 $sy 4 25); west  = FaceObj (Make-UV 116 $sy 4 25)
        up    = FaceObj (Make-UV 108 $sy 1 4);  down  = FaceObj (Make-UV 108 $sy 1 4)
    }) -light $lt))

    # Brushed-steel clamping collar bands at y=8.0..9.5 and y=13.0..14.5
    foreach ($cy in @(8.0, 13.0)) {
        [void]$els.Add((Make-Elem "riser_collar_n_$([int]$cy)" @(5.5, $cy, 5.0) @(10.5, ($cy+1.5), 5.5) (Box-Faces 5.0 1.5 0.5 20 0)))
        [void]$els.Add((Make-Elem "riser_collar_s_$([int]$cy)" @(5.5, $cy, 10.5) @(10.5, ($cy+1.5), 11.0) (Box-Faces 5.0 1.5 0.5 20 0)))
        [void]$els.Add((Make-Elem "riser_collar_w_$([int]$cy)" @(5.0, $cy, 5.5) @(5.5, ($cy+1.5), 10.5) (Box-Faces 0.5 1.5 5.0 20 0)))
        [void]$els.Add((Make-Elem "riser_collar_e_$([int]$cy)" @(10.5, $cy, 5.5) @(11.0, ($cy+1.5), 10.5) (Box-Faces 0.5 1.5 5.0 20 0)))
        # 4 brass corner bolt blocks binding collar ring
        foreach ($bx in @(5.0, 10.5)) {
            foreach ($bz in @(5.0, 10.5)) {
                [void]$els.Add((Make-Elem "riser_bolt_$([int]$cy)_$([int]$bx)_$([int]$bz)" @($bx, $cy, $bz) @(($bx+0.5), ($cy+1.5), ($bz+0.5)) (Box-Faces 0.5 1.5 0.5 36 0)))
            }
        }
    }

    return $els
}

$displayCross = [ordered]@{
    gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 2, 0); scale = @(0.7, 0.7, 0.7) }
    ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.3, 0.3, 0.3) }
    fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
}

function Save-Model($els, [string]$label, $disp = $null) {
    $m = [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul (build_fiber_cable.ps1)"
        texture_size = @(128, 128)
        textures = [ordered]@{
            "0" = "tomyen:block/fiber_cable_atlas"
            particle = "tomyen:block/fiber_cable_atlas"
        }
        elements = $els
    }
    if ($disp) { $m["display"] = $disp }
    Audit-Model $m $label
    $path = Join-Path $OUT_DIR "$label.json"
    [System.IO.File]::WriteAllText($path, ($m | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
}

# ==============================================================================
# 2. GENERATE ALL 12 FIBER CABLE MODEL JSONS
# ==============================================================================
foreach ($st in $states) {
    $n = $st.name
    $hubEls = Get-HubElements $st
    $armEls = Get-ArmElements $st
    $upEls  = Get-UpElements  $st

    Save-Model $hubEls "fiber_cable_hub_$n"
    Save-Model $armEls "fiber_cable_arm_$n"
    Save-Model $upEls  "fiber_cable_up_$n"

    # Full 4-way cross standalone model (matches item model fiber_cable_on!)
    $crossEls = New-Object System.Collections.ArrayList
    foreach ($e in $hubEls) { [void]$crossEls.Add($e) }
    foreach ($dir in @(@{d="n";deg=0}, @{d="e";deg=90}, @{d="s";deg=180}, @{d="w";deg=270})) {
        $dirArms = Get-ArmElements $st "_$($dir.d)"
        foreach ($ae in $dirArms) {
            [void]$crossEls.Add((Rotate-ElemY $ae $dir.deg))
        }
    }
    Save-Model $crossEls "fiber_cable_$n" $displayCross
}
Write-Host "DONE: Generated all 12 fiber_cable variants!" -ForegroundColor Green
