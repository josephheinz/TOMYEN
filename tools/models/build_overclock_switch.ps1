# ==============================================================================
# TOMYEN 3D Model Builder: overclock_switch (2 variants: _off, _on)
# Strict 2.000 px/voxel (128x128 Mojang Jappa atlas), 0 mixels, 0 violations.
# ==============================================================================
Set-StrictMode -Version Latest
$ErrorActionPreference = "Stop"

. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$ATLAS_PATH = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block\overclock_switch_atlas.png"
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

$palIron   = @("#1e222b", "#2c3240", "#3d4557", "#525c73", "#6b7791")
$palDeck   = @("#191d24", "#242933", "#323947", "#434c5e", "#58637a")
$palSteel  = @("#4d5663", "#687385", "#8693a6", "#a8b5c7", "#cbd6e6")
$palCopper = @("#572b1b", "#804028", "#ab5938", "#d17c52", "#eda379")
$palBrass  = @("#5c3a14", "#8a5a1e", "#b87d2e", "#dca346", "#f5cf73")

# (0, 0, 26, 26): Cast-iron plinth base (13x13 voxels)
Paint-JappaPlate $bmp 0 0 26 26 $palIron -seed 11 -rivets $true -softBevel $true -diagSheen $true

# (26, 0, 22, 22): Mid shoulder plate (11x11 voxels)
Paint-JappaPlate $bmp 26 0 22 22 $palIron -seed 17 -rivets $true -softBevel $true -diagSheen $true

# (48, 0, 18, 18): Dark ceramic insulator deck (9x9 voxels)
Paint-JappaPlate $bmp 48 0 18 18 $palDeck -seed 23 -softBevel $true -diagSheen $false
# Crisp recessed ceramic channels + contact bolt pads
for ($i = 3; $i -lt 15; $i++) {
    Set-Px $bmp $i 8 (HexColor "#14181f")
    Set-Px $bmp $i 9 (HexColor "#323947")
}
foreach ($bx in @(4, 13)) {
    foreach ($by in @(3, 14)) {
        Set-Px $bmp (48 + $bx) $by (HexColor "#b87d2e")
    }
}

# (0, 28, 24, 3): Crisp diagonal Yellow/Charcoal Caution Hazard Stripe (12x1.5 voxels = 24x3 px)
for ($j = 0; $j -lt 3; $j++) {
    for ($i = 0; $i -lt 24; $i++) {
        $phase = (($i + $j) % 6)
        $c = if ($phase -lt 3) {
            if ($j -eq 0) { "#f2c43d" } elseif ($j -eq 2) { "#b88218" } else { "#dba325" }
        } else {
            if ($j -eq 0) { "#2c313b" } else { "#1a1e24" }
        }
        Set-Px $bmp $i (28 + $j) (HexColor $c)
    }
}

# (26, 28, 26, 4): Sloped cast-iron skirt armor strip (13x1.5 voxels)
Paint-JappaPlate $bmp 26 28 26 4 $palIron -seed 31 -softBevel $true -diagSheen $true

# (0, 34, 16, 16): Heavy Copper contact jaws & hinge blocks
Paint-JappaPlate $bmp 0 34 16 16 $palCopper -seed 37 -softBevel $true -diagSheen $true

# (16, 34, 16, 16): Warm Brass grounding lug caps & pivot pins
Paint-JappaPlate $bmp 16 34 16 16 $palBrass -seed 41 -softBevel $true -diagSheen $true

# (32, 34, 16, 20): Brushed Steel lever arms & handle end-caps
Paint-JappaPlate $bmp 32 34 16 20 $palSteel -seed 47 -softBevel $true -diagSheen $true

# (48, 22, 16, 16): Side ground-lug steel/iron bracket
Paint-JappaPlate $bmp 48 22 16 16 $palIron -seed 53 -softBevel $true -diagSheen $true

# (68, 0, 14, 12): OFF insulated dark crimson bakelite ribbed handle (7x2 voxels = 14x4 px)
for ($j = 0; $j -lt 4; $j++) {
    for ($i = 0; $i -lt 14; $i++) {
        $rib = (($i % 2) -eq 0)
        $c = if ($j -eq 0) { $(if ($rib) { "#7d2930" } else { "#631e24" }) }
             elseif ($j -eq 3) { $(if ($rib) { "#3d1014" } else { "#2c0a0d" }) }
             else { $(if ($rib) { "#611c22" } else { "#4a1318" }) }
        Set-Px $bmp (68 + $i) $j (HexColor $c)
    }
}
# OFF handle end/side cap pattern (68, 5, 4, 4)
Paint-JappaPlate $bmp 68 5 4 4 @("#2c0a0d", "#421115", "#5c1a20", "#73232a", "#8a3038") -seed 61 -softBevel $true

# (68, 12, 14, 12): ON blazing glowing overclock crimson-red ribbed handle!
for ($j = 0; $j -lt 4; $j++) {
    for ($i = 0; $i -lt 14; $i++) {
        $rib = (($i % 2) -eq 0)
        $c = if ($j -eq 0) { $(if ($rib) { "#ff9473" } else { "#e04f3d" }) }
             elseif ($j -eq 3) { $(if ($rib) { "#8c1e1e" } else { "#691216" }) }
             else { $(if ($rib) { "#e84a35" } else { "#bd2d26" }) }
        Set-Px $bmp (68 + $i) (12 + $j) (HexColor $c)
    }
}
Paint-GlowCore $bmp 68 17 4 4 @("#691216", "#a82020", "#de3f2c", "#ff8459", "#ffd1a8")

# (86, 0, 12, 12): Rear Turret Pressure Gauge Dial face (6x3 px at 86,0)
Paint-JappaPlate $bmp 86 0 6 3 $palIron -seed 67 -softBevel $true
# Crisp tiny analog dial on (87..90, 0..2)
Fill-Rect $bmp 87 0 4 3 "#d8dce3"
Set-Px $bmp 87 0 (HexColor "#9ea5b0"); Set-Px $bmp 90 0 (HexColor "#c9342c")
Set-Px $bmp 89 1 (HexColor "#c9342c"); Set-Px $bmp 88 2 (HexColor "#1e222b")
Set-Px $bmp 89 2 (HexColor "#4a5261")

# (86, 6, 8, 8): OFF beacon dome (unlit amber-brown glass)
Paint-GlowCore $bmp 86 6 4 4 @("#291a12", "#3b2518", "#4d3120", "#5e3d28", "#704930")
# (92, 6, 8, 8): ON beacon dome (blazing amber-red overclock lamp!)
Paint-GlowCore $bmp 92 6 4 4 @("#731610", "#c23215", "#f27824", "#ffc145", "#fff7b8")
Set-Px $bmp 93 7 (HexColor "#ffffff")

# (0, 56, 16, 16): Recessed ceramic bolt plate for skirt ends / small iron caps
Paint-JappaPlate $bmp 0 56 16 16 $palDeck -seed 71 -softBevel $true

$bmp.Save($ATLAS_PATH, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $ATLAS_PATH" -ForegroundColor Cyan

# Exact existing display transforms preserved
$display = [ordered]@{
    gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
    ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.25, 0.25, 0.25) }
    fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
    thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
    firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
    firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 0, 0); scale = @(0.4, 0.4, 0.4) }
}

# ==============================================================================
# 2. GENERATE BOTH VARIANTS (_off & _on)
# ==============================================================================
foreach ($st in @(
    @{ suffix="off"; angle=45;  hdlY=0;  capY=5;  bcnX=86; light=0 },
    @{ suffix="on";  angle=-45; hdlY=12; capY=17; bcnX=92; light=15 }
)) {
    $els = New-Object System.Collections.ArrayList

    # --- Heavy Cast-Iron Base Core (y=0..1.5, 13x1.5x13) ---
    [void]$els.Add((Make-Elem "plinth_base" @(1.5, 0.0, 1.5) @(14.5, 1.5, 14.5) (Box-Faces 13.0 1.5 13.0 26 28 26 28 0 0)))

    # --- Sculpted 22.5-deg Sloped Armor Skirts around lower plinth (Create-mod bevel!) ---
    [void]$els.Add((Make-Elem "skirt_n" @(2.0, 0.0, 1.5) @(14.0, 1.5, 2.5) (Box-Faces 12.0 1.5 1.0 26 28) `
        -rot ([ordered]@{ origin=@(8.0, 1.5, 2.0); axis="x"; angle=22.5 }) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "skirt_s" @(2.0, 0.0, 13.5) @(14.0, 1.5, 14.5) (Box-Faces 12.0 1.5 1.0 26 28) `
        -rot ([ordered]@{ origin=@(8.0, 1.5, 14.0); axis="x"; angle=-22.5 }) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "skirt_w" @(1.5, 0.0, 2.0) @(2.5, 1.5, 14.0) (Box-Faces 1.0 1.5 12.0 26 28) `
        -rot ([ordered]@{ origin=@(2.0, 1.5, 8.0); axis="z"; angle=-22.5 }) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "skirt_e" @(13.5, 0.0, 2.0) @(14.5, 1.5, 14.0) (Box-Faces 1.0 1.5 12.0 26 28) `
        -rot ([ordered]@{ origin=@(14.0, 1.5, 8.0); axis="z"; angle=22.5 }) -inflate (-0.008)))

    # --- Recessed Hazard Caution Stripe Collar Tier (y=1.5..3.0, 12x1.5x12) ---
    [void]$els.Add((Make-Elem "caution_collar" @(2.0, 1.5, 2.0) @(14.0, 3.0, 14.0) (Box-Faces 12.0 1.5 12.0 0 28 0 28 0 0)))

    # --- Mid Cast-Iron Stepped Shoulder (y=3.0..4.0, 11x1.0x11) ---
    [void]$els.Add((Make-Elem "mid_shoulder" @(2.5, 3.0, 2.5) @(13.5, 4.0, 13.5) (Box-Faces 11.0 1.0 11.0 26 28 26 28 26 0)))

    # --- Upper Dark Ceramic Insulator Deck (y=4.0..5.0, 9x1.0x9) ---
    [void]$els.Add((Make-Elem "insulator_deck" @(3.5, 4.0, 3.5) @(12.5, 5.0, 12.5) (Box-Faces 9.0 1.0 9.0 0 56 0 56 48 0)))

    # --- Heavy Side Copper/Brass Grounding Lugs (West & East) ---
    foreach ($side in @(@{n="w"; x0=0.5; x1=2.0; cx0=1.0; cx1=2.0}, @{n="e"; x0=14.0; x1=15.5; cx0=14.0; cx1=15.0})) {
        [void]$els.Add((Make-Elem "lug_base_$($side.n)" @($side.x0, 0.0, 6.5) @($side.x1, 1.0, 9.5) (Box-Faces 1.5 1.0 3.0 0 34)))
        [void]$els.Add((Make-Elem "lug_body_$($side.n)" @($side.cx0, 1.0, 6.5) @($side.cx1, 3.0, 9.5) (Box-Faces 1.0 2.0 3.0 0 34)))
        [void]$els.Add((Make-Elem "lug_cap_$($side.n)" @($side.cx0, 3.0, 7.0) @($side.cx1, 3.5, 9.0) (Box-Faces 1.0 0.5 2.0 16 34)))
    }

    # --- Front Twin Slotted Copper Knife-Switch Contact Jaws (North, z=4.0..6.5) ---
    foreach ($j in @(@{n="l"; x=4.5}, @{n="r"; x=9.5})) {
        [void]$els.Add((Make-Elem "jaw_pad_$($j.n)" @($j.x, 5.0, 4.0) @(($j.x+2.0), 5.5, 6.5) (Box-Faces 2.0 0.5 2.5 0 34)))
        [void]$els.Add((Make-Elem "jaw_clip_a_$($j.n)" @($j.x, 5.5, 4.0) @(($j.x+0.5), 7.5, 6.0) (Box-Faces 0.5 2.0 2.0 0 34)))
        [void]$els.Add((Make-Elem "jaw_clip_b_$($j.n)" @(($j.x+1.5), 5.5, 4.0) @(($j.x+2.0), 7.5, 6.0) (Box-Faces 0.5 2.0 2.0 0 34)))
    }

    # --- Rear Twin Copper Pivot Hinge Blocks + Brass Pin Caps (South, z=8.0..10.5) ---
    foreach ($h in @(@{n="l"; x=4.5; px=4.0}, @{n="r"; x=9.5; px=11.5})) {
        [void]$els.Add((Make-Elem "hinge_pad_$($h.n)" @($h.x, 5.0, 8.0) @(($h.x+2.0), 5.5, 10.5) (Box-Faces 2.0 0.5 2.5 0 34)))
        [void]$els.Add((Make-Elem "hinge_blk_$($h.n)" @($h.x, 5.5, 8.0) @(($h.x+2.0), 7.5, 10.0) (Box-Faces 2.0 2.0 2.0 0 34)))
        [void]$els.Add((Make-Elem "hinge_pin_$($h.n)" @($h.px, 6.0, 8.5) @(($h.px+0.5), 7.0, 9.5) (Box-Faces 0.5 1.0 1.0 16 34)))
    }

    # --- Rear Status Turret, Analog Pressure Gauge Dial & Glowing Beacon Lamp ---
    [void]$els.Add((Make-Elem "status_turret" @(6.5, 5.0, 10.5) @(9.5, 6.5, 12.5) ([ordered]@{
        north = FaceObj (Make-UV 86 0 6 3)
        south = FaceObj (Make-UV 86 0 6 3)
        east  = FaceObj (Make-UV 48 22 4 3)
        west  = FaceObj (Make-UV 48 22 4 3)
        up    = FaceObj (Make-UV 48 22 6 4)
        down  = FaceObj (Make-UV 48 22 6 4)
    })))
    [void]$els.Add((Make-Elem "beacon_collar" @(6.5, 6.5, 10.5) @(9.5, 7.0, 12.5) (Box-Faces 3.0 0.5 2.0 16 34)))
    [void]$els.Add((Make-Elem "beacon_lamp" @(7.0, 7.0, 10.5) @(9.0, 8.5, 12.5) (Box-Faces 2.0 1.5 2.0 $st.bcnX 6 $st.bcnX 6 $st.bcnX 6) -light $st.light))

    # --- Rigid Rotating Knife-Switch Lever Yoke (pivots around [8.0, 6.5, 9.0]!) ---
    $rot = [ordered]@{ origin = @(8.0, 6.5, 9.0); axis = "x"; angle = $st.angle }

    # Twin brushed-steel lever blade arms (1x7x1)
    [void]$els.Add((Make-Elem "lever_arm_l" @(5.0, 6.0, 8.5) @(6.0, 13.0, 9.5) (Box-Faces 1.0 7.0 1.0 32 34) -rot $rot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "lever_arm_r" @(10.0, 6.0, 8.5) @(11.0, 13.0, 9.5) (Box-Faces 1.0 7.0 1.0 32 34) -rot $rot -inflate (-0.008)))

    # Thick ribbed insulated crossbar handle (7x2x2)
    [void]$els.Add((Make-Elem "lever_handle" @(4.5, 12.0, 8.0) @(11.5, 14.0, 10.0) ([ordered]@{
        north = FaceObj (Make-UV 68 $st.hdlY 14 4)
        south = FaceObj (Make-UV 68 $st.hdlY 14 4)
        east  = FaceObj (Make-UV 68 $st.capY 4 4)
        west  = FaceObj (Make-UV 68 $st.capY 4 4)
        up    = FaceObj (Make-UV 68 $st.hdlY 14 4)
        down  = FaceObj (Make-UV 68 $st.hdlY 14 4)
    }) -rot $rot -light $st.light))

    # Chunky brushed-steel handle end-caps (0.5x2.0x2.0)
    [void]$els.Add((Make-Elem "handle_cap_l" @(4.0, 12.0, 8.0) @(4.5, 14.0, 10.0) (Box-Faces 0.5 2.0 2.0 32 34) -rot $rot))
    [void]$els.Add((Make-Elem "handle_cap_r" @(11.5, 12.0, 8.0) @(12.0, 14.0, 10.0) (Box-Faces 0.5 2.0 2.0 32 34) -rot $rot))

    $model = [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul (build_overclock_switch.ps1)"
        texture_size = @(128, 128)
        textures = [ordered]@{
            "0" = "tomyen:block/overclock_switch_atlas"
            particle = "tomyen:block/overclock_switch_atlas"
        }
        elements = $els
        display = $display
    }

    $label = "overclock_switch_$($st.suffix)"
    Audit-Model $model $label
    $jsonPath = Join-Path $OUT_DIR "$label.json"
    [System.IO.File]::WriteAllText($jsonPath, ($model | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
}
Write-Host "DONE: Generated both overclock_switch variants!" -ForegroundColor Green
