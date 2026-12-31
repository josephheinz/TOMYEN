# ==============================================================================
# Build script for TOMYEN block: bone_pile
# Grounded dusty ash mound + detailed weathered skull + 3 rigid-body femurs
# (ZERO floating knobs!) + curved rib fragments + vertebrae cluster.
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone bleached parchment bone + warm taupe shadows + cool ash earth
$P_BONE   = @("#6b6352", "#918771", "#b8ae96", "#d9d0b8", "#f2ecda")
$P_BONE_D = @("#544d3f", "#736a58", "#948973", "#b8ac95", "#d4c9b2")
$P_ASH    = @("#292626", "#3b3736", "#4f4a48", "#66605c", "#807974")
$P_DUST   = @("#383430", "#4d4741", "#665e56", "#80766c", "#9c9184")
$P_SOCKET = @("#141210", "#1f1c18", "#2b2622", "#3b352e", "#4d453d")

$bmp = New-Atlas 128 128

# --- [0..7, 0..6] : Skull Front Face (8x7 px = 4.0 x 3.5 vox) ---
Paint-JappaPlate $bmp 0 0 8 7 $P_BONE -seed 11 -softBevel $true -diagSheen $false
$cEye  = HexColor "#141110"
$cEye2 = HexColor "#26211d"
$cCrk  = HexColor "#7d7360"
$cHi   = HexColor "#f2ecda"
# Subtle brow highlight
Set-Px $bmp 1 1 $cHi; Set-Px $bmp 2 1 $cHi; Set-Px $bmp 5 1 $cHi; Set-Px $bmp 6 1 $cHi
# Left eye socket (2x2 px)
Set-Px $bmp 1 2 $cEye; Set-Px $bmp 2 2 $cEye; Set-Px $bmp 1 3 $cEye2; Set-Px $bmp 2 3 $cEye
# Right eye socket (2x2 px)
Set-Px $bmp 5 2 $cEye; Set-Px $bmp 6 2 $cEye; Set-Px $bmp 5 3 $cEye; Set-Px $bmp 6 3 $cEye2
# Nasal bridge shadow + triangular nose cavity
Set-Px $bmp 3 4 $cEye; Set-Px $bmp 4 4 $cEye2
Set-Px $bmp 3 5 $cCrk; Set-Px $bmp 4 5 $cCrk
# Subtle cheekbone highlights & hairline crack on forehead
Set-Px $bmp 0 4 (HexColor $P_BONE[3]); Set-Px $bmp 7 4 (HexColor $P_BONE[3])
Set-Px $bmp 4 0 $cCrk; Set-Px $bmp 4 1 $cCrk

# --- [12..17, 0..1] : Skull Jaw / Teeth Front (6x2 px = 3.0 x 1.0 vox) ---
Paint-JappaPlate $bmp 12 0 6 2 $P_BONE_D -seed 17 -softBevel $false -diagSheen $false
# Crisp alternating ivory teeth & dark gaps
for ($t = 0; $t -lt 6; $t++) {
    if ($t % 2 -eq 0) {
        Set-Px $bmp (12 + $t) 0 (HexColor $P_BONE[4])
        Set-Px $bmp (12 + $t) 1 (HexColor $P_BONE[2])
    } else {
        Set-Px $bmp (12 + $t) 0 (HexColor $P_BONE[1])
        Set-Px $bmp (12 + $t) 1 (HexColor "#29231d")
    }
}

# --- [20..47, 0..23] : Bleached Bone General / Cranium Sides & Top ---
Paint-JappaPlate $bmp 20 0 28 24 $P_BONE -seed 23 -softBevel $true -aoBottom $true -diagSheen $false
# Subtle bone suture/crack on cranium top region [20..27, 0..7]
Set-Px $bmp 23 2 $cCrk; Set-Px $bmp 24 3 $cCrk; Set-Px $bmp 24 4 $cCrk; Set-Px $bmp 25 5 $cCrk

# --- [52..79, 0..23] : Darker Aged Bone / Knobs / Ribs / Vertebrae ---
Paint-JappaPlate $bmp 52 0 28 24 $P_BONE_D -seed 31 -softBevel $true -diagSheen $false

# --- [0..31, 28..55] : Dusty Ash Mound Surface (32x28 px) ---
Paint-JappaPlate $bmp 0 28 32 28 $P_ASH -seed 45 -softBevel $true -diagSheen $false
# Mix warm pale ash-dust drifts across the center where bones rest
$dCols = @($P_DUST | ForEach-Object { HexColor $_ })
for ($j = 0; $j -lt 28; $j++) {
    for ($i = 0; $i -lt 32; $i++) {
        $dx = ($i - 15.5) / 15.5; $dy = ($j - 13.5) / 13.5
        $dist = [Math]::Sqrt($dx*$dx + $dy*$dy)
        $n = SmoothHash $i $j 77
        if ($dist -lt 0.78 -and $n -gt 0.48) {
            $di = [int][Math]::Round((ClampVal (($n - 0.42) * 8.0) 0 4))
            Set-Px $bmp $i (28 + $j) $dCols[$di]
        }
    }
}

# --- [36..67, 28..55] : Mound Edge / Ash Shadow ---
Paint-JappaPlate $bmp 36 28 32 28 $P_ASH -seed 51 -softBevel $true -aoBottom $true -diagSheen $false

# --- [0..15, 60..71] : Vertebra disc top/side texture (dark center hole!) ---
Paint-JappaPlate $bmp 0 60 16 12 $P_BONE_D -seed 88 -softBevel $true -diagSheen $false
Set-Px $bmp 1 61 (HexColor "#29231d")

$atlasPath = Join-Path $TexOutDir "bone_pile_atlas.png"
$bmp.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved $atlasPath" -ForegroundColor Cyan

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

# === 1. IRREGULAR DUSTY ASH & EARTH MOUND BASE (y: 0.0..1.0) ===
[void]$els.Add((Make-Elem "ash_base_main" @(1.5, 0.0, 2.0) @(14.5, 0.5, 14.0) ([ordered]@{
    north = FaceObj (Make-UV 36 28 26 1)
    south = FaceObj (Make-UV 36 29 26 1)
    east  = FaceObj (Make-UV 36 30 24 1)
    west  = FaceObj (Make-UV 36 31 24 1)
    up    = FaceObj (Make-UV 2 29 26 24)
    down  = FaceObj (Make-UV 36 32 26 24)
})))
[void]$els.Add((Make-Elem "ash_base_ext_e" @(13.0, 0.0, 4.0) @(15.0, 0.5, 11.5) (BoxFaces @(13.0, 0.0, 4.0) @(15.0, 0.5, 11.5) 36 32) -inflate (-0.008)))
[void]$els.Add((Make-Elem "ash_base_ext_w" @(1.0,  0.0, 4.5) @(2.0,  0.5, 12.0) (BoxFaces @(1.0,  0.0, 4.5) @(2.0,  0.5, 12.0) 36 32) -inflate (-0.008)))
[void]$els.Add((Make-Elem "ash_hump_center" @(3.0, 0.5, 3.5) @(12.0, 1.0, 12.0) ([ordered]@{
    north = FaceObj (Make-UV 36 34 18 1)
    south = FaceObj (Make-UV 36 35 18 1)
    east  = FaceObj (Make-UV 36 36 17 1)
    west  = FaceObj (Make-UV 36 37 17 1)
    up    = FaceObj (Make-UV 4 32 18 17)
    down  = FaceObj (Make-UV 36 38 18 17)
})))

# === 2. DETAILED WEATHERED SKULL (rigid -22.5 deg Y group!) ===
$skullRot = [ordered]@{ angle = -22.5; axis = "y"; origin = @(6.0, 2.5, 5.5) }
[void]$els.Add((Make-Elem "skull_cranium" @(4.0, 1.0, 3.5) @(8.0, 4.5, 7.5) ([ordered]@{
    north = FaceObj (Make-UV 0 0 8 7)
    south = FaceObj (Make-UV 20 0 8 7)
    east  = FaceObj (Make-UV 28 0 8 7)
    west  = FaceObj (Make-UV 28 7 8 7)
    up    = FaceObj (Make-UV 20 0 8 8)
    down  = FaceObj (Make-UV 20 8 8 8)
}) -rot $skullRot))
# Rounded cranium dome cap
[void]$els.Add((Make-Elem "skull_crown" @(4.5, 4.5, 4.0) @(7.5, 5.0, 7.0) (BoxFaces @(4.5, 4.5, 4.0) @(7.5, 5.0, 7.0) 20 0) -rot $skullRot))
# Protruding sculpted jawbone with teeth
[void]$els.Add((Make-Elem "skull_jaw" @(4.5, 0.5, 3.0) @(7.5, 1.5, 5.0) ([ordered]@{
    north = FaceObj (Make-UV 12 0 6 2)
    south = FaceObj (Make-UV 52 0 6 2)
    east  = FaceObj (Make-UV 52 2 4 2)
    west  = FaceObj (Make-UV 52 4 4 2)
    up    = FaceObj (Make-UV 52 0 6 4)
    down  = FaceObj (Make-UV 52 0 6 4)
}) -rot $skullRot -inflate (-0.008)))

# === 3. FEMUR 1 (foreground-right, horizontal, +22.5 deg Y, RIGID GROUP!) ===
$f1Rot = [ordered]@{ angle = 22.5; axis = "y"; origin = @(9.0, 1.0, 9.5) }
[void]$els.Add((Make-Elem "femur1_shaft"  @(6.0, 0.5, 9.0) @(12.0, 1.5, 10.0) (BoxFaces @(6.0, 0.5, 9.0) @(12.0, 1.5, 10.0) 20 10) -rot $f1Rot))
[void]$els.Add((Make-Elem "femur1_knob_l" @(5.0, 0.5, 8.5) @(6.0,  1.5, 10.5) (BoxFaces @(5.0, 0.5, 8.5) @(6.0,  1.5, 10.5) 52 0) -rot $f1Rot))
[void]$els.Add((Make-Elem "femur1_knob_r" @(12.0, 0.5, 8.5) @(13.0, 1.5, 10.5) (BoxFaces @(12.0, 0.5, 8.5) @(13.0, 1.5, 10.5) 52 0) -rot $f1Rot))

# === 4. FEMUR 2 (crossed on left, -45 deg Y, RIGID GROUP!) ===
$f2Rot = [ordered]@{ angle = -45; axis = "y"; origin = @(5.5, 1.0, 11.0) }
[void]$els.Add((Make-Elem "femur2_shaft"  @(2.5, 0.5, 10.5) @(8.5, 1.5, 11.5) (BoxFaces @(2.5, 0.5, 10.5) @(8.5, 1.5, 11.5) 20 12) -rot $f2Rot))
[void]$els.Add((Make-Elem "femur2_knob_l" @(1.5, 0.5, 10.0) @(2.5, 1.5, 12.0) (BoxFaces @(1.5, 0.5, 10.0) @(2.5, 1.5, 12.0) 54 2) -rot $f2Rot))
[void]$els.Add((Make-Elem "femur2_knob_r" @(8.5, 0.5, 10.0) @(9.5, 1.5, 12.0) (BoxFaces @(8.5, 0.5, 10.0) @(9.5, 1.5, 12.0) 54 2) -rot $f2Rot))

# === 5. FEMUR 3 (propped diagonally over center mound, -22.5 deg Z, RIGID GROUP!) ===
$f3Rot = [ordered]@{ angle = -22.5; axis = "z"; origin = @(12.0, 1.5, 11.0) }
[void]$els.Add((Make-Elem "femur3_shaft"  @(7.0, 1.5, 10.5) @(12.0, 2.5, 11.5) (BoxFaces @(7.0, 1.5, 10.5) @(12.0, 2.5, 11.5) 20 14) -rot $f3Rot -inflate (-0.008)))
[void]$els.Add((Make-Elem "femur3_knob_l" @(6.0, 1.5, 10.0) @(7.0,  2.5, 12.0) (BoxFaces @(6.0, 1.5, 10.0) @(7.0,  2.5, 12.0) 52 4) -rot $f3Rot -inflate (-0.008)))
[void]$els.Add((Make-Elem "femur3_knob_r" @(12.0, 1.5, 10.0) @(13.0, 2.5, 12.0) (BoxFaces @(12.0, 1.5, 10.0) @(13.0, 2.5, 12.0) 52 4) -rot $f3Rot -inflate (-0.008)))

# === 6. CURVED RIB FRAGMENTS (grounded multi-segment arcs on east/right & west!) ===
# Rib 1 (east side curving gently upward)
$r1Rot = [ordered]@{ angle = -22.5; axis = "y"; origin = @(11.0, 1.0, 4.5) }
[void]$els.Add((Make-Elem "rib1_base" @(9.5, 0.5, 4.0) @(13.5, 1.0, 4.5) (BoxFaces @(9.5, 0.5, 4.0) @(13.5, 1.0, 4.5) 52 8) -rot $r1Rot))
[void]$els.Add((Make-Elem "rib1_tip"  @(13.0, 0.5, 4.5) @(14.0, 1.0, 5.0) (BoxFaces @(13.0, 0.5, 4.5) @(14.0, 1.0, 5.0) 52 10) -rot $r1Rot -inflate (-0.008)))

# Rib 2 (east side parallel arc, tilted gently up)
$r2Rot = [ordered]@{ angle = -45; axis = "y"; origin = @(11.5, 1.0, 6.5) }
[void]$els.Add((Make-Elem "rib2_base" @(9.5, 0.5, 6.0) @(14.0, 1.0, 6.5) (BoxFaces @(9.5, 0.5, 6.0) @(14.0, 1.0, 6.5) 54 10) -rot $r2Rot))
[void]$els.Add((Make-Elem "rib2_arch" @(10.5, 1.0, 6.0) @(13.0, 1.5, 6.5) (BoxFaces @(10.5, 1.0, 6.0) @(13.0, 1.5, 6.5) 20 16) -rot $r2Rot -inflate (-0.008)))

# Rib 3 (west side curved fragment clear of skull jaw)
$r3Rot = [ordered]@{ angle = 45; axis = "y"; origin = @(2.5, 1.0, 8.0) }
[void]$els.Add((Make-Elem "rib3_base" @(1.5, 0.5, 7.5) @(4.5, 1.0, 8.0) (BoxFaces @(1.5, 0.5, 7.5) @(4.5, 1.0, 8.0) 52 12) -rot $r3Rot))

# Rib 4 (front center loose rib curving slightly up)
$r4Rot = [ordered]@{ angle = 22.5; axis = "x"; origin = @(10.0, 1.0, 12.5) }
[void]$els.Add((Make-Elem "rib4_curve" @(8.5, 0.5, 12.5) @(12.5, 1.0, 13.0) (BoxFaces @(8.5, 0.5, 12.5) @(12.5, 1.0, 13.0) 20 18) -rot $r4Rot))

# === 7. VERTEBRAE CLUSTER (3 chunky bone discs along center ash hump!) ===
[void]$els.Add((Make-Elem "vertebra_1" @(8.5, 1.0, 6.5) @(9.5, 2.0, 7.5) (BoxFaces @(8.5, 1.0, 6.5) @(9.5, 2.0, 7.5) 0 60)))
[void]$els.Add((Make-Elem "vertebra_2" @(10.0, 1.0, 7.0) @(11.0, 1.5, 8.0) (BoxFaces @(10.0, 1.0, 7.0) @(11.0, 1.5, 8.0) 2 62) -rot ([ordered]@{ angle = 22.5; axis = "y"; origin = @(10.5, 1.25, 7.5) })))
[void]$els.Add((Make-Elem "vertebra_3" @(9.5, 1.0, 8.0) @(10.5, 2.0, 9.0) (BoxFaces @(9.5, 1.0, 8.0) @(10.5, 2.0, 9.0) 4 60) -rot ([ordered]@{ angle = -22.5; axis = "y"; origin = @(10.0, 1.5, 8.5) })))

# Tiny scattered bone shards on mound edge
[void]$els.Add((Make-Elem "shard_1" @(3.5, 0.5, 12.5) @(5.0, 1.0, 13.0) (BoxFaces @(3.5, 0.5, 12.5) @(5.0, 1.0, 13.0) 22 10) -rot ([ordered]@{ angle = 22.5; axis = "y"; origin = @(4.25, 0.75, 12.75) })))
[void]$els.Add((Make-Elem "shard_2" @(12.0, 0.5, 3.0) @(13.5, 1.0, 3.5) (BoxFaces @(12.0, 0.5, 3.0) @(13.5, 1.0, 3.5) 54 14)))

$model = [ordered]@{
    format_version = "26.3"
    credit = "TOMYEN Jappa 3D Overhaul"
    textures = [ordered]@{
        "0" = "tomyen:block/bone_pile_atlas"
        "particle" = "tomyen:block/bone_pile_atlas"
    }
    elements = @($els)
    display = [ordered]@{
        gui                  = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 2, 0);   scale = @(0.625, 0.625, 0.625) }
        ground               = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 3, 0);   scale = @(0.25, 0.25, 0.25) }
        fixed                = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 0, 0);   scale = @(0.5, 0.5, 0.5) }
        thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0);  translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
        firstperson_righthand= [ordered]@{ rotation = @(0, 45, 0);   translation = @(0, 0, 0);   scale = @(0.4, 0.4, 0.4) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0);  translation = @(0, 0, 0);   scale = @(0.4, 0.4, 0.4) }
    }
}

Audit-Model $model "bone_pile"
$outJson = Join-Path $ModOutDir "bone_pile.json"
[System.IO.File]::WriteAllText($outJson, ($model | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
Write-Host "Wrote $outJson" -ForegroundColor Cyan
