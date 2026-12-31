# ==============================================================================
# Build script for TOMYEN block family: old_headstone (lean0, lean1, lean2)
# Matches concept turnaround old_headstone.jpg with valid Minecraft rotations:
#   lean0 = upright (0 deg)
#   lean1 = backward lean (+22.5 deg around X)
#   lean2 = sideways lean (-22.5 deg around Z)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone cool weathered slate, ash soil, and soul moss palettes
$P_STONE  = @("#383c45", "#4c515e", "#636a78", "#7e8696", "#9ca4b5")
$P_TRIM   = @("#444954", "#59606e", "#71798a", "#8e96a8", "#adb5c7")
$P_SOIL   = @("#2e241f", "#45362e", "#5e4a3f", "#785f51", "#947767")
$P_MOSS   = @("#1f4240", "#2c5e59", "#3d7d73", "#529e8f", "#73bfaa")
$P_PEBBLE = @("#3d3f45", "#54575f", "#6e727d", "#898d99", "#a6abB8")

function Overlay-Moss {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 11, [string]$edge = "bottom")
    $mCols = @($P_MOSS | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $n = SmoothHash $i $j $seed
            $n2 = Hash2D ([int]($i/2)) ([int]($j/2)) ($seed + 7)
            $t = switch ($edge) {
                "bottom" { ($j / [double][Math]::Max(1, $rh - 1)) }
                "top"    { 1.0 - ($j / [double][Math]::Max(1, $rh - 1)) }
                "corner" { (($rw - 1 - $i) / [double][Math]::Max(1, $rw - 1)) * 0.5 + (1.0 - $j / [double][Math]::Max(1, $rh - 1)) * 0.5 }
                default  { 0.5 }
            }
            $score = $t * 0.90 + $n * 0.45 + $n2 * 0.30
            if ($score -gt 0.98) {
                $mi = [int][Math]::Round((ClampVal (($score - 0.96) * 7.5) 0 4))
                Set-Px $bmp ($rx + $i) ($ry + $j) $mCols[$mi]
            }
        }
    }
}

$bmp = New-Atlas 128 128

# [0..15,  0..19] : Front main slab face (16x20 px = 8x10 vox)
Paint-JappaPlate $bmp 0 0 16 20 $P_STONE -seed 14 -softBevel $true -aoBottom $true
# Engraved subtle recessed cross silhouette + diagonal crack line matching concept art
$cCrD = HexColor "#3b404a"; $cCrH = HexColor "#8d95a6"; $cInD = HexColor "#4d5261"
# Delicate eroded inner bevel (soft 1-step shade, NO harsh black box!)
for ($i = 3; $i -le 12; $i++) { Set-Px $bmp $i 2 $cInD }
for ($j = 2; $j -le 16; $j++) { Set-Px $bmp 2 $j $cInD; Set-Px $bmp 13 $j $cCrH }
# Diagonal crack from bottom-left (1,14) across center to right (15,7)
for ($s = 0; $s -lt 15; $s++) {
    $cx = 1 + $s
    $cy = 14 - [int][Math]::Floor($s * 0.48)
    Set-Px $bmp $cx $cy $cCrD
    if (($cy + 1) -lt 20) { Set-Px $bmp $cx ($cy + 1) $cCrH }
}
Overlay-Moss $bmp 0 0 16 20 -seed 31 -edge "bottom"
# Extra moss tuft near upper-right edge
Set-Px $bmp 12 2 (HexColor $P_MOSS[2]); Set-Px $bmp 13 2 (HexColor $P_MOSS[1]); Set-Px $bmp 13 3 (HexColor $P_MOSS[3])
Set-Px $bmp 11 3 (HexColor $P_MOSS[2]); Set-Px $bmp 12 3 (HexColor $P_MOSS[4])

# [20..47, 0..23] : General weathered stone (back, sides, shoulders, crown)
Paint-JappaPlate $bmp 20 0 28 24 $P_STONE -seed 25 -softBevel $true -aoBottom $true
Overlay-Moss $bmp 20 0 28 24 -seed 39 -edge "bottom"

# [52..75, 0..19] : Carved trim stone (cross relief, chipped cap)
Paint-JappaPlate $bmp 52 0 24 20 $P_TRIM -seed 42 -softBevel $true

# [0..31,  28..55]: Crumbling ash-brown earth mound
Paint-JappaPlate $bmp 0 28 32 28 $P_SOIL -seed 60 -softBevel $true -diagSheen $false
# Mix tiny ash-moss specks on top of soil mound
Overlay-Moss $bmp 0 28 32 28 -seed 72 -edge "top"

# [36..67, 28..55]: Soil sides (darker earthy edge)
Paint-JappaPlate $bmp 36 28 32 28 $P_SOIL -seed 65 -softBevel $true -aoBottom $true -diagSheen $false

# [72..103, 28..55]: Lush soul moss patches
Paint-JappaPlate $bmp 72 28 32 28 $P_MOSS -seed 81 -softBevel $true -diagSheen $false

# [0..15,  60..75]: Grey scattered pebbles
Paint-JappaPlate $bmp 0 60 16 16 $P_PEBBLE -seed 99 -softBevel $true

$atlasPath = Join-Path $TexOutDir "old_headstone_atlas.png"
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

function Build-HeadstoneVariant([int]$leanIdx) {
    $els = New-Object System.Collections.ArrayList

    # Shared rigid-body rotation anchored at the buried bottom edge (y=1.0) so
    # ZERO corners ever poke underneath the earthen mound below y=0!
    $rot = switch ($leanIdx) {
        1 { [ordered]@{ angle = 22.5;  axis = "x"; origin = @(8.0, 1.0, 9.5) } }
        2 { [ordered]@{ angle = -22.5; axis = "z"; origin = @(10.0, 1.0, 8.0) } }
        default { $null }
    }

    # === 1. CRUMBLING ASH-EARTH MOUND (always grounded flat!) ===
    [void]$els.Add((Make-Elem "mound_base" @(2.0, 0.0, 5.0) @(14.0, 1.0, 11.5) ([ordered]@{
        north = FaceObj (Make-UV 36 28 24 2)
        south = FaceObj (Make-UV 36 30 24 2)
        east  = FaceObj (Make-UV 36 32 13 2)
        west  = FaceObj (Make-UV 36 34 13 2)
        up    = FaceObj (Make-UV 0 28 24 13)
        down  = FaceObj (Make-UV 36 36 24 13)
    })))
    [void]$els.Add((Make-Elem "mound_top" @(3.0, 1.0, 6.0) @(13.0, 1.5, 10.5) ([ordered]@{
        north = FaceObj (Make-UV 36 40 20 1)
        south = FaceObj (Make-UV 36 41 20 1)
        east  = FaceObj (Make-UV 36 42 9 1)
        west  = FaceObj (Make-UV 36 43 9 1)
        up    = FaceObj (Make-UV 2 30 20 9)
        down  = FaceObj (Make-UV 36 44 20 9)
    })))
    # Scattered small pebbles & moss tufts on earth mound
    [void]$els.Add((Make-Elem "pebble_w" @(2.5, 1.0, 5.5) @(3.5, 1.5, 6.5) (BoxFaces @(2.5, 1.0, 5.5) @(3.5, 1.5, 6.5) 0 60)))
    [void]$els.Add((Make-Elem "pebble_e" @(12.5, 1.0, 9.5) @(13.5, 1.5, 10.5) (BoxFaces @(12.5, 1.0, 9.5) @(13.5, 1.5, 10.5) 4 62)))
    [void]$els.Add((Make-Elem "mound_moss_front" @(8.0, 1.0, 5.0) @(12.0, 1.5, 6.5) (BoxFaces @(8.0, 1.0, 5.0) @(12.0, 1.5, 6.5) 72 28) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "mound_moss_side"  @(2.0, 1.0, 7.5) @(4.0, 1.5, 10.5) (BoxFaces @(2.0, 1.0, 7.5) @(4.0, 1.5, 10.5) 74 30) -inflate (-0.008)))

    if ($leanIdx -eq 2) {
        # Frost-heaved graveyard turf & moss solidly cradling the lifted base edge (0 air gap, 0 floor poke!)
        [void]$els.Add((Make-Elem "turf_heave_1" @(3.5, 1.0, 6.0) @(10.0, 2.0, 10.5) (BoxFaces @(3.5, 1.0, 6.0) @(10.0, 2.0, 10.5) 36 28) -inflate (-0.008)))
        [void]$els.Add((Make-Elem "turf_heave_2" @(4.0, 2.0, 6.5) @(8.0,  3.0, 10.0) (BoxFaces @(4.0, 2.0, 6.5) @(8.0,  3.0, 10.0) 0 28) -inflate (-0.008)))
        [void]$els.Add((Make-Elem "turf_moss_1"  @(4.0, 3.0, 6.5) @(7.0,  3.5, 9.5)  (BoxFaces @(4.0, 3.0, 6.5) @(7.0,  3.5, 9.5)  72 30) -inflate (-0.008)))
    }

    # === 2. WEATHERED SLAB BODY (anchored at y=1.0 inside mound y=0..1.5 -> zero floor poke!) ===
    [void]$els.Add((Make-Elem "slab_main" @(4.0, 1.0, 7.0) @(12.0, 10.5, 9.5) ([ordered]@{
        north = FaceObj (Make-UV 0 0 16 19)
        south = FaceObj (Make-UV 20 0 16 19)
        east  = FaceObj (Make-UV 36 0 5 19)
        west  = FaceObj (Make-UV 41 0 5 19)
        up    = FaceObj (Make-UV 20 19 16 5)
        down  = FaceObj (Make-UV 20 19 16 5)
    }) -rot $rot))

    # Chamfered weathered shoulders + asymmetrical chipped crown!
    [void]$els.Add((Make-Elem "shoulder_w" @(4.5, 10.5, 7.0) @(11.0, 11.5, 9.5) (BoxFaces @(4.5, 10.5, 7.0) @(11.0, 11.5, 9.5) 20 0) -rot $rot))
    # Chipped upper-right bevel step
    [void]$els.Add((Make-Elem "arch_top"   @(5.5, 11.5, 7.0) @(10.0, 12.5, 9.5) (BoxFaces @(5.5, 11.5, 7.0) @(10.0, 12.5, 9.5) 22 0) -rot $rot))
    [void]$els.Add((Make-Elem "crown_cap"  @(6.5, 12.5, 7.0) @(9.0, 13.0, 9.5)  (BoxFaces @(6.5, 12.5, 7.0) @(9.0, 13.0, 9.5) 52 0) -rot $rot))
    # Angled side bezel ribs giving thick ancient tablet silhouette
    [void]$els.Add((Make-Elem "edge_trim_w" @(3.5, 1.0, 7.0) @(4.0, 10.0, 9.0) (BoxFaces @(3.5, 1.0, 7.0) @(4.0, 10.0, 9.0) 52 0) -rot $rot))
    [void]$els.Add((Make-Elem "edge_trim_e" @(12.0, 1.0, 7.0) @(12.5, 9.0, 9.0) (BoxFaces @(12.0, 1.0, 7.0) @(12.5, 9.0, 9.0) 52 0) -rot $rot))

    # === 3. ERODED CARVED CROSS RELIEF (front north face z=6.5..7.0) ===
    [void]$els.Add((Make-Elem "cross_vert" @(7.5, 4.0, 6.5) @(8.5, 9.5, 7.0) (BoxFaces @(7.5, 4.0, 6.5) @(8.5, 9.5, 7.0) 52 0) -rot $rot))
    [void]$els.Add((Make-Elem "cross_arms" @(6.0, 7.0, 6.5) @(10.0, 8.0, 7.0) (BoxFaces @(6.0, 7.0, 6.5) @(10.0, 8.0, 7.0) 52 0) -rot $rot -inflate (-0.008)))

    # === 4. LICHEN & SOUL MOSS TUFTS ATTACHED TO SLAB ===
    [void]$els.Add((Make-Elem "moss_foot_front" @(4.5, 1.5, 6.5) @(6.5, 2.5, 7.0) (BoxFaces @(4.5, 1.5, 6.5) @(6.5, 2.5, 7.0) 72 28) -rot $rot))
    [void]$els.Add((Make-Elem "moss_foot_right" @(9.5, 1.5, 6.5) @(11.0, 2.0, 7.0) (BoxFaces @(9.5, 1.5, 6.5) @(11.0, 2.0, 7.0) 74 30) -rot $rot))
    [void]$els.Add((Make-Elem "moss_shoulder_w" @(4.5, 11.5, 7.0) @(6.0, 12.0, 9.5) (BoxFaces @(4.5, 11.5, 7.0) @(6.0, 12.0, 9.5) 76 32) -rot $rot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "moss_chip_e"     @(11.0, 10.0, 7.0) @(12.0, 11.0, 9.0) (BoxFaces @(11.0, 10.0, 7.0) @(12.0, 11.0, 9.0) 78 34) -rot $rot -inflate (-0.008)))

    $model = [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/old_headstone_atlas"
            "particle" = "tomyen:block/old_headstone_atlas"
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
    Audit-Model $model "old_headstone_lean$leanIdx"
    $outJson = Join-Path $ModOutDir "old_headstone_lean$leanIdx.json"
    [System.IO.File]::WriteAllText($outJson, ($model | ConvertTo-Json -Depth 12), [System.Text.UTF8Encoding]::new($false))
    Write-Host "Wrote $outJson" -ForegroundColor Cyan
}

Build-HeadstoneVariant 0
Build-HeadstoneVariant 1
Build-HeadstoneVariant 2
