# ==============================================================================
# Build script for TOMYEN block family: garlic_braid
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# Strictly legal Minecraft angles (-22.5, 0, 22.5). Mounts on SOUTH wall (z=16) facing NORTH (-Z).
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa cozy herb-shed palettes
$P_GARLIC_CREAM = @("#998880", "#c2b3a8", "#e0d4c8", "#f2eadc", "#fcf8f0")
$P_GARLIC_BLUSH = @("#826973", "#a88d96", "#c9b0b5", "#e0cfd0", "#f2e6e4")
$P_STRAW        = @("#6e5220", "#967330", "#bd9546", "#dbba67", "#f2da8d")
$P_ROOTS        = @("#45331d", "#634b2c", "#82663f", "#a38356", "#c4a474")
$P_TWINE        = @("#5c4a35", "#806b4f", "#a68f6d", "#c7b28f", "#e3d3b4")
$P_IRON         = @("#1f2229", "#303540", "#454c59", "#5d6678", "#7b8599")

$atlas = New-Atlas 128 128

# Custom papery garlic bulb painter: warm cream belly with vertical clove ribs + soft dusty lavender blush!
function Paint-GarlicBulb($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 1, [bool]$lavenderTop = $false) {
    $cCream = @($P_GARLIC_CREAM | ForEach-Object { HexColor $_ })
    $cBlush = @($P_GARLIC_BLUSH | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
        for ($i = 0; $i -lt $rw; $i++) {
            # Vertical clove rib wave (every 2-3 px)
            $rib = [Math]::Sin(($i * 1.65) + $seed * 0.4)
            $tone = 2.45 + $rib * 0.95 + (0.45 - $v) * 0.75 + ((SmoothHash $i $j $seed) - 0.5) * 0.55
            if ($j -eq ($rh - 1)) { $tone -= 0.7 }
            $idx = [int][Math]::Round((ClampVal $tone 0 4))
            # Soft dusty lavender blush stripes along clove seams & upper crown
            $blushAmt = if ($lavenderTop) { (1.0 - $v) * 0.7 } else { 0.0 }
            $isBlush = ($rib -lt -0.45) -or ($blushAmt -gt 0.38 -and (Hash2D $i $j ($seed + 29)) -gt 0.35)
            Set-Px $bmp ($rx + $i) ($ry + $j) $(if ($isBlush) { $cBlush[$idx] } else { $cCream[$idx] })
        }
    }
}

# Custom herringbone golden straw braid painter
function Paint-StrawBraid($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 10) {
    $cols = @($P_STRAW | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $diag = [Math]::Sin((($i + $j) * 1.45) + $seed)
            $tone = 2.25 + $diag * 1.05 + ((SmoothHash $i $j $seed) - 0.5) * 0.6
            if ($i -eq 0 -or $j -eq 0) { $tone += 0.4 }
            if ($i -eq $rw - 1 -or $j -eq $rh - 1) { $tone -= 0.55 }
            $idx = [int][Math]::Round((ClampVal $tone 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# Custom garlic root tuft painter (bristly vertical root hairs!)
function Paint-Roots($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 33) {
    $cols = @($P_ROOTS | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $h = Hash2D $i $j $seed
            $idx = [int][Math]::Round((ClampVal (1.2 + ($i % 2) * 1.4 + $h * 1.1) 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# --- Atlas Regions (128x128 px = 2 px/voxel) ---
# Garlic papery skin variants (for subtle organic variety between bulbs!)
Paint-GarlicBulb $atlas 0  0  8 6  11 $false   # Belly variant A (cream w/ lavender crease)
Paint-GarlicBulb $atlas 10 0  8 6  17 $true    # Belly variant B (stronger lavender blush)
Paint-GarlicBulb $atlas 20 0  8 8  23 $false   # Bulb top/down cap A
Paint-GarlicBulb $atlas 30 0  8 8  29 $true    # Bulb top/down cap B
Paint-GarlicBulb $atlas 40 0  6 4  31 $true    # Shoulder sides (2x1 voxel = 4x2 px)
Paint-GarlicBulb $atlas 48 0  6 6  37 $true    # Shoulder top cap

# Golden woven straw plait & stalks
Paint-StrawBraid $atlas 0  12 8 8  41          # Plait face A
Paint-StrawBraid $atlas 10 12 8 8  43          # Plait face B
Paint-StrawBraid $atlas 20 12 6 8  47          # Garlic dried stalks / tassel wisps

# Dried roots tuft
Paint-Roots      $atlas 28 12 6 6  53

# Hemp twine ties & hanging loop
Paint-JappaPlate $atlas 36 12 8 8  $P_TWINE 59 -woodGrain $true -diagSheen $false

# Forged iron nail & head
Paint-JappaPlate $atlas 46 12 8 8  $P_IRON  61 -rivets $false -diagSheen $false
Paint-JappaPlate $atlas 56 12 6 6  $P_IRON  67 -softBevel $true -diagSheen $true

$atlasPath = Join-Path $TexOutDir "garlic_braid_atlas.png"
$atlas.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()
Write-Host "Saved $atlasPath"

function BoxFaces([double[]]$from, [double[]]$to, [int]$sx, [int]$sy, [int]$tx, [int]$ty, [int]$ux = -1, [int]$uy = -1) {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    if ($ux -lt 0) { $ux = $tx; $uy = $ty }
    $sideNS = Make-UV $sx $sy $dx $dy
    $sideEW = Make-UV $sx $sy $dz $dy
    $cap    = Make-UV $tx $ty $dx $dz
    $capD   = Make-UV $ux $uy $dx $dz
    return [ordered]@{
        north = FaceObj $sideNS
        south = FaceObj $sideNS
        east  = FaceObj $sideEW
        west  = FaceObj $sideEW
        up    = FaceObj $cap
        down  = FaceObj $capD
    }
}

$els = New-Object System.Collections.ArrayList

# 1. Forged iron wall nail driven into SOUTH wall (z=16.0)
$nF = @(7.5, 14.0, 14.0); $nT = @(8.5, 15.0, 16.0)
[void]$els.Add((Make-Elem "nail_shank" $nF $nT (BoxFaces $nF $nT 46 12 46 12)))
$nhF = @(7.25, 13.75, 13.5); $nhT = @(8.75, 15.25, 14.0)
[void]$els.Add((Make-Elem "nail_head" $nhF $nhT (BoxFaces $nhF $nhT 56 12 46 12)))

# 2. Hemp twine hanging loop & cinched knot collar
$lpF = @(7.5, 12.0, 14.25); $lpT = @(8.5, 14.0, 15.25)
[void]$els.Add((Make-Elem "twine_loop" $lpF $lpT (BoxFaces $lpF $lpT 36 12 36 12)))
$kcF = @(7.0, 11.25, 13.75); $kcT = @(9.0, 12.25, 15.25)
[void]$els.Add((Make-Elem "twine_collar" $kcF $kcT (BoxFaces $kcF $kcT 36 12 36 12)))

# 3. Woven golden-straw herringbone plait (alternating +22.5 / -22.5 deg z!)
for ($i = 0; $i -lt 6; $i++) {
    $yTop = 11.5 - ($i * 1.5)
    $yBot = $yTop - 2.0
    $z0 = if ($i % 2 -eq 0) { 13.75 } else { 14.0 }
    $z1 = $z0 + 1.5
    $ang = if ($i % 2 -eq 0) { 22.5 } else { -22.5 }
    $sx = if ($i % 2 -eq 0) { 0 } else { 10 }
    $pF = @(7.0, $yBot, $z0); $pT = @(9.0, $yTop, $z1)
    $rot = [ordered]@{ angle = $ang; axis = "z"; origin = @(8.0, (($yBot + $yTop) / 2.0), (($z0 + $z1) / 2.0)) }
    [void]$els.Add((Make-Elem "plait_$i" $pF $pT (BoxFaces $pF $pT $sx 12 0 12) -rot $rot -inflate (-0.006 * ($i % 2))))
}

# Bottom straw tassel wisps flaring out behind tail bulb
$twL_F = @(7.0, 0.25, 14.0); $twL_T = @(8.0, 2.25, 15.0)
[void]$els.Add((Make-Elem "tassel_left" $twL_F $twL_T (BoxFaces $twL_F $twL_T 20 12 20 12) -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(7.5, 2.25, 14.5) })))
$twR_F = @(8.0, 0.25, 14.0); $twR_T = @(9.0, 2.25, 15.0)
[void]$els.Add((Make-Elem "tassel_right" $twR_F $twR_T (BoxFaces $twR_F $twR_T 20 12 20 12) -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(8.5, 2.25, 14.5) })))

# Helper: Build a plump, cross-rounded clove-ribbed garlic bulb (6 clean parts, strict 0.5-voxel dims!)
function Add-GarlicBulb([string]$name, [double]$cx, [double]$cy, [double]$cz, [double]$angZ, [bool]$blushVariant) {
    $rot = if ($angZ -ne 0) { [ordered]@{ angle = $angZ; axis = "z"; origin = @($cx, ($cy + 1.0), $cz) } } else { $null }
    $bsx = if ($blushVariant) { 10 } else { 0 }
    $btx = if ($blushVariant) { 30 } else { 20 }

    # 1. Dried fibrous root tuft
    $rF = @(($cx - 0.75), ($cy - 1.25), ($cz - 0.75)); $rT = @(($cx + 0.75), ($cy - 0.75), ($cz + 0.75))
    [void]$els.Add((Make-Elem "${name}_roots" $rF $rT (BoxFaces $rF $rT 28 12 28 12) -rot $rot))

    # 2. Plump cross-rounded ribbed belly (two overlapping perpendicular slabs: 3.0x1.5x2.0 + 2.0x1.5x3.0)
    $baF = @(($cx - 1.5), ($cy - 0.75), ($cz - 1.0)); $baT = @(($cx + 1.5), ($cy + 0.75), ($cz + 1.0))
    [void]$els.Add((Make-Elem "${name}_belly_a" $baF $baT (BoxFaces $baF $baT $bsx 0 $btx 0) -rot $rot))
    $bbF = @(($cx - 1.0), ($cy - 0.75), ($cz - 1.5)); $bbT = @(($cx + 1.0), ($cy + 0.75), ($cz + 1.5))
    [void]$els.Add((Make-Elem "${name}_belly_b" $bbF $bbT (BoxFaces $bbF $bbT $bsx 0 $btx 0) -rot $rot -inflate (-0.014)))

    # 3. Tapered lavender-blushed shoulder
    $sF = @(($cx - 1.0), ($cy + 0.75), ($cz - 1.0)); $sT = @(($cx + 1.0), ($cy + 1.75), ($cz + 1.0))
    [void]$els.Add((Make-Elem "${name}_shoulder" $sF $sT (BoxFaces $sF $sT 40 0 48 0) -rot $rot))

    # 4. Twine tie wrap collar cinching bulb neck
    $tF = @(($cx - 0.75), ($cy + 1.75), ($cz - 0.75)); $tT = @(($cx + 0.75), ($cy + 2.25), ($cz + 0.75))
    [void]$els.Add((Make-Elem "${name}_tie" $tF $tT (BoxFaces $tF $tT 36 12 36 12) -rot $rot))

    # 5. Dried twisted straw stalk tucked neatly inside the central braid
    $kF = @(($cx - 0.5), ($cy + 2.25), ($cz - 0.5)); $kT = @(($cx + 0.5), ($cy + 3.75), ($cz + 0.5))
    [void]$els.Add((Make-Elem "${name}_stalk" $kF $kT (BoxFaces $kF $kT 20 12 20 12) -rot $rot))
}

# 4. Cluster of 7 plump papery garlic bulbs (side pairs + lush bottom tail!)
# axis z: -22.5 tilts TOP (+Y) toward +X (right into braid); +22.5 tilts TOP (+Y) toward -X (left into braid)!
Add-GarlicBulb "bulb_top_l"  5.75 8.75 13.5  -22.5 $false
Add-GarlicBulb "bulb_top_r" 10.25 8.50 13.25  22.5 $true
Add-GarlicBulb "bulb_mid_l"  6.00 6.25 13.00 -22.5 $true
Add-GarlicBulb "bulb_mid_r" 10.00 6.00 13.50  22.5 $false
Add-GarlicBulb "bulb_low_l"  5.75 3.75 13.25 -22.5 $false
Add-GarlicBulb "bulb_low_r" 10.25 3.50 13.00  22.5 $true
Add-GarlicBulb "bulb_tail"   8.00 1.25 13.25   0.0 $false

$model = [ordered]@{
    parent   = "minecraft:block/block"
    textures = [ordered]@{
        "0"      = "tomyen:block/garlic_braid_atlas"
        particle = "tomyen:block/garlic_braid_atlas"
    }
    elements = $els
}

Audit-Model $model "garlic_braid" 2.0 128 128
$outPath = Join-Path $ModOutDir "garlic_braid.json"
[System.IO.File]::WriteAllText($outPath, ($model | ConvertTo-Json -Depth 12), (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote $outPath ($($model.elements.Count) elements)"
