# ==============================================================================
# Build script for TOMYEN block family: mortar_and_pestle
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# Carved speckled granite/basalt octagonal apothecary mortar + herb paste + angled pestle.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa palettes
$P_GRANITE     = @("#3b3e45", "#565a63", "#737882", "#949aa6", "#b8bfd0")
$P_GRANITE_RIM = @("#444852", "#616673", "#808694", "#a3aab8", "#c7cedb")
$P_BASALT      = @("#23252b", "#343740", "#494d59", "#606675", "#7a8194")
$P_PASTE       = @("#214a29", "#34703c", "#4d9950", "#73c268", "#a8e68c")
$P_HERB_LEAF   = @("#1f4d28", "#2f7036", "#469447", "#69bd60", "#99e084")
$P_OAK         = @("#452b17", "#664224", "#8a5c34", "#ad7949", "#cf9a65")
$P_BRASS       = @("#543a12", "#825c1f", "#b58631", "#d9ae4e", "#f5d77d")

$atlas = New-Atlas 128 128

# Speckled granite painter (authentic soft Mojang Jappa carved stone — NO harsh black/white noise!)
function Paint-SpeckledStone($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 1, [bool]$aoBottom = $false, [bool]$groove = $false) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $pal -seed $seed -aoBottom $aoBottom -diagSheen $false -softBevel $true
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $h = Hash2D $i $j ($seed + 41)
            if ($h -gt 0.91) { Set-Px $bmp ($rx + $i) ($ry + $j) $cols[3] }
            elseif ($h -lt 0.08) { Set-Px $bmp ($rx + $i) ($ry + $j) $cols[1] }
        }
    }
    if ($groove -and $rh -ge 4) {
        $gy = [int]($rh / 2)
        for ($i = 0; $i -lt $rw; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $gy) $cols[0]
            if ($gy + 1 -lt $rh) { Set-Px $bmp ($rx + $i) ($ry + $gy + 1) $cols[3] }
        }
    }
}

# Crushed herb paste painter with organic swirl & tiny flower petal / garlic flecks
function Paint-HerbPaste($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 55) {
    $cols = @($P_PASTE | ForEach-Object { HexColor $_ })
    $petalGold = HexColor "#f2d679"
    $petalCream = HexColor "#e8e4c8"
    $cx = ($rw - 1) / 2.0; $cy = ($rh - 1) / 2.0
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $dx = $i - $cx; $dy = $j - $cy
            $dist = [Math]::Sqrt($dx*$dx + $dy*$dy)
            $ang = [Math]::Atan2($dy, $dx)
            $swirl = [Math]::Sin($dist * 0.85 + $ang * 2.0) * 0.8
            $val = 2.2 + $swirl + ((SmoothHash $i $j $seed) - 0.5) * 1.4
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            $c = $cols[$idx]
            $fh = Hash2D $i $j ($seed + 111)
            if ($fh -gt 0.94) { $c = $petalCream }
            elseif ($fh -gt 0.90) { $c = $petalGold }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

# Pestle head painter: speckled basalt dipped in green herb paste on bottom rows
function Paint-PestleHead($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 77) {
    Paint-SpeckledStone $bmp $rx $ry $rw $rh $P_BASALT $seed $false $false
    $gCols = @($P_PASTE | ForEach-Object { HexColor $_ })
    for ($j = ($rh - 2); $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ($j -eq ($rh - 1) -or (Hash2D $i $j ($seed + 23)) -gt 0.35) {
                $gi = if ($j -eq ($rh - 1)) { 2 } else { 3 }
                Set-Px $bmp ($rx + $i) ($ry + $j) $gCols[$gi]
            }
        }
    }
}

# --- Atlas Regions (128x128 px = 2 px/voxel) ---
# Stone bowl walls (groove band across the middle!)
Paint-SpeckledStone $atlas 0  0  14 8  $P_GRANITE     11 $true  $true    # Outer wall sides (L<=7.0, H=3.0..4.0)
Paint-SpeckledStone $atlas 16 0  14 14 $P_GRANITE_RIM 13 $false $false   # Rim top / bottom caps
Paint-SpeckledStone $atlas 32 0  14 4  $P_GRANITE_RIM 17 $false $false   # Rim lip outer side (H=1.0..1.5)
Paint-SpeckledStone $atlas 48 0  18 4  $P_BASALT      19 $true  $false   # Foot ring side
Paint-SpeckledStone $atlas 68 0  16 16 $P_BASALT      23 $false $false   # Foot / inner floor cap
Paint-SpeckledStone $atlas 86 0  14 6  $P_BASALT      29 $true  $false   # Lower belly wall
# Subtle herb stain on front pouring notch
Paint-JappaPlate    $atlas 102 0 10 4  $P_GRANITE_RIM 31 -diagSheen $false -softBevel $true
Set-Px $atlas 106 1 (HexColor "#4d9950"); Set-Px $atlas 107 1 (HexColor "#73c268")

# Paste & herb sprig
Paint-HerbPaste     $atlas 0  20 16 16 41                                # Hollow basin paste top
Paint-JappaPlate    $atlas 18 20 16 6  $P_PASTE       43 -diagSheen $false
Paint-JappaPlate    $atlas 36 20 10 10 $P_HERB_LEAF   47 -diagSheen $false # Herb sprigs

# Pestle materials
Paint-PestleHead    $atlas 48 20 8  8  53                                # Pestle basalt head (herb-dipped bottom)
Paint-HerbPaste     $atlas 58 20 8  8  59                                # Pestle bottom face covered in paste
Paint-SpeckledStone $atlas 68 20 8  8  $P_BASALT      61 $false $false   # Pestle neck stone
Paint-JappaPlate    $atlas 78 20 10 4  $P_BRASS       67 -diagSheen $true # Brass ferrule collar
Paint-JappaPlate    $atlas 90 20 8  12 $P_OAK         71 -woodGrain $true -diagSheen $false # Turned oak handle
Paint-JappaPlate    $atlas 100 20 10 10 $P_OAK        73 -woodGrain $true -diagSheen $false # Pommel wood cap
Paint-JappaPlate    $atlas 112 20 8  8  $P_BRASS      79 -diagSheen $true # Brass pommel stud

$atlasPath = Join-Path $TexOutDir "mortar_and_pestle_atlas.png"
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

function Add-OctSolid($list, [string]$prefix, [double]$y0, [double]$y1, [double]$W, [double]$S, [int]$sx, [int]$sy, [int]$tx, [int]$ty) {
    $hW = $W / 2.0; $hS = $S / 2.0
    $yMid = ($y0 + $y1) / 2.0
    $fA = @((8 - $hS), $y0, (8 - $hW)); $tA = @((8 + $hS), $y1, (8 + $hW))
    $fB = @((8 - $hW), $y0, (8 - $hS)); $tB = @((8 + $hW), $y1, (8 + $hS))
    [void]$list.Add((Make-Elem "${prefix}_0a" $fA $tA (BoxFaces $fA $tA $sx $sy $tx $ty)))
    [void]$list.Add((Make-Elem "${prefix}_0b" $fB $tB (BoxFaces $fB $tB $sx $sy $tx $ty) -inflate (-0.012)))
    $rot45 = [ordered]@{ angle = 45; axis = "y"; origin = @(8, $yMid, 8) }
    [void]$list.Add((Make-Elem "${prefix}_45a" $fA $tA (BoxFaces $fA $tA $sx $sy $tx $ty) -rot $rot45 -inflate (-0.024)))
    [void]$list.Add((Make-Elem "${prefix}_45b" $fB $tB (BoxFaces $fB $tB $sx $sy $tx $ty) -rot $rot45 -inflate (-0.036)))
}

# Hollow octagonal ring (8 wall segments: 4 cardinal + 4 rotated 45 deg y)
function Add-OctWall($list, [string]$prefix, [double]$y0, [double]$y1, [double]$rOut, [double]$thick, [double]$segLen, [int]$sx, [int]$sy, [int]$tx, [int]$ty, [bool]$notchNorth = $false) {
    $hL = $segLen / 2.0
    $yMid = ($y0 + $y1) / 2.0
    # Cardinal North (-Z)
    if ($notchNorth) {
        # Split north lip into 2 flanking halves + tiny lowered pouring spout lip!
        $leftW = [Math]::Round(($segLen - 1.0) / 2.0 * 2) / 2.0
        $nlF = @((8 - $hL), $y0, (8 - $rOut)); $nlT = @((8 - $hL + $leftW), $y1, (8 - $rOut + $thick))
        $nrF = @((8 + $hL - $leftW), $y0, (8 - $rOut)); $nrT = @((8 + $hL), $y1, (8 - $rOut + $thick))
        $nmF = @((8 - 0.5), $y0, (8 - $rOut - 0.5)); $nmT = @((8 + 0.5), ($y1 - 0.5), (8 - $rOut + $thick))
        [void]$list.Add((Make-Elem "${prefix}_nl" $nlF $nlT (BoxFaces $nlF $nlT $sx $sy $tx $ty)))
        [void]$list.Add((Make-Elem "${prefix}_nr" $nrF $nrT (BoxFaces $nrF $nrT $sx $sy $tx $ty)))
        [void]$list.Add((Make-Elem "${prefix}_spout" $nmF $nmT (BoxFaces $nmF $nmT 102 0 102 0) -inflate (-0.008)))
    } else {
        $nF = @((8 - $hL), $y0, (8 - $rOut)); $nT = @((8 + $hL), $y1, (8 - $rOut + $thick))
        [void]$list.Add((Make-Elem "${prefix}_n" $nF $nT (BoxFaces $nF $nT $sx $sy $tx $ty)))
    }
    $sF = @((8 - $hL), $y0, (8 + $rOut - $thick)); $sT = @((8 + $hL), $y1, (8 + $rOut))
    $wF = @((8 - $rOut), $y0, (8 - $hL)); $wT = @((8 - $rOut + $thick), $y1, (8 + $hL))
    $eF = @((8 + $rOut - $thick), $y0, (8 - $hL)); $eT = @((8 + $rOut), $y1, (8 + $hL))
    [void]$list.Add((Make-Elem "${prefix}_s" $sF $sT (BoxFaces $sF $sT $sx $sy $tx $ty)))
    [void]$list.Add((Make-Elem "${prefix}_w" $wF $wT (BoxFaces $wF $wT $sx $sy $tx $ty)))
    [void]$list.Add((Make-Elem "${prefix}_e" $eF $eT (BoxFaces $eF $eT $sx $sy $tx $ty)))

    # 45 deg diagonal walls (negative inflate stops any top/bottom z-fighting!)
    $rot45 = [ordered]@{ angle = 45; axis = "y"; origin = @(8, $yMid, 8) }
    $dnF = @((8 - $hL), $y0, (8 - $rOut)); $dnT = @((8 + $hL), $y1, (8 - $rOut + $thick))
    [void]$list.Add((Make-Elem "${prefix}_ne" $dnF $dnT (BoxFaces $dnF $dnT $sx $sy $tx $ty) -rot $rot45 -inflate (-0.02)))
    [void]$list.Add((Make-Elem "${prefix}_sw" $sF  $sT  (BoxFaces $sF  $sT  $sx $sy $tx $ty) -rot $rot45 -inflate (-0.02)))
    [void]$list.Add((Make-Elem "${prefix}_nw" $wF  $wT  (BoxFaces $wF  $wT  $sx $sy $tx $ty) -rot $rot45 -inflate (-0.02)))
    [void]$list.Add((Make-Elem "${prefix}_se" $eF  $eT  (BoxFaces $eF  $eT  $sx $sy $tx $ty) -rot $rot45 -inflate (-0.02)))
}

$els = New-Object System.Collections.ArrayList

# 1. Stepped dark basalt octagonal foot ring (y=0..1.0)
Add-OctSolid $els "foot" 0.0 1.0 7.0 3.0 48 0 68 0

# 2. Inner solid basin belly floor (y=1.0..2.0)
Add-OctSolid $els "belly_floor" 1.0 2.0 8.0 3.5 86 0 68 0

# 3. Main thick carved speckled-granite octagonal bowl walls (y=2.0..5.0) — crisp flush octagon!
Add-OctWall $els "wall" 2.0 5.0 4.5 2.0 4.0 0 0 16 0 $false

# 4. Overhanging beveled octagonal rim lip with carved NORTH pouring notch (y=5.0..6.0)
Add-OctWall $els "rim" 5.0 6.0 5.0 2.0 4.5 32 0 16 0 $true

# 5. Vibrant freshly ground herbal paste filling the hollow basin (y=2.0..4.0)
Add-OctSolid $els "herb_paste" 2.0 4.0 6.5 3.0 18 20 0 20

# Tiny mound of crushed green herbs + angled fresh sprigs poking out of paste
$hmF = @(5.5, 4.0, 5.5); $hmT = @(8.0, 4.5, 8.0)
[void]$els.Add((Make-Elem "herb_mound" $hmF $hmT (BoxFaces $hmF $hmT 36 20 0 20)))
$hs1F = @(5.5, 4.0, 6.5); $hs1T = @(6.5, 6.0, 7.0)
[void]$els.Add((Make-Elem "herb_sprig_a" $hs1F $hs1T (BoxFaces $hs1F $hs1T 36 20 36 20) -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(6.0, 4.0, 6.75) })))
$hs2F = @(6.0, 4.0, 7.5); $hs2T = @(7.0, 5.5, 8.0)
[void]$els.Add((Make-Elem "herb_sprig_b" $hs2F $hs2T (BoxFaces $hs2F $hs2T 36 20 36 20) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(6.5, 4.0, 7.75) })))

# 6. Sculpted angled grinding pestle leaning gracefully across the east rim (-22.5 deg z!)
$pRot = [ordered]@{ angle = -22.5; axis = "z"; origin = @(8.0, 2.5, 8.0) }
# Chunky rounded basalt grinding head (herb-dipped bottom!)
$phF = @(6.75, 2.5, 6.75); $phT = @(9.25, 4.5, 9.25)
[void]$els.Add((Make-Elem "pestle_head" $phF $phT (BoxFaces $phF $phT 48 20 68 20 58 20) -rot $pRot))
# Tapered stone neck
$pnF = @(7.0, 4.5, 7.0); $pnT = @(9.0, 5.5, 9.0)
[void]$els.Add((Make-Elem "pestle_neck" $pnF $pnT (BoxFaces $pnF $pnT 68 20 68 20) -rot $pRot))
# Brass ferrule collar ring
$pfF = @(7.0, 5.5, 7.0); $pfT = @(9.0, 6.0, 9.0)
[void]$els.Add((Make-Elem "pestle_ferrule" $pfF $pfT (BoxFaces $pfF $pfT 78 20 112 20) -rot $pRot))
# Turned warm-oak wood handle
$phnF = @(7.25, 6.0, 7.25); $phnT = @(8.75, 10.0, 8.75)
[void]$els.Add((Make-Elem "pestle_handle" $phnF $phnT (BoxFaces $phnF $phnT 90 20 100 20) -rot $pRot))
# Turned wood pommel + brass end cap
$ppF = @(7.0, 10.0, 7.0); $ppT = @(9.0, 11.0, 9.0)
[void]$els.Add((Make-Elem "pestle_pommel" $ppF $ppT (BoxFaces $ppF $ppT 100 20 100 20) -rot $pRot))
$pcF = @(7.5, 11.0, 7.5); $pcT = @(8.5, 11.5, 8.5)
[void]$els.Add((Make-Elem "pestle_cap" $pcF $pcT (BoxFaces $pcF $pcT 112 20 112 20) -rot $pRot))

$model = [ordered]@{
    parent   = "minecraft:block/block"
    textures = [ordered]@{
        "0"      = "tomyen:block/mortar_and_pestle_atlas"
        particle = "tomyen:block/mortar_and_pestle_atlas"
    }
    elements = $els
}

Audit-Model $model "mortar_and_pestle" 2.0 128 128
$outPath = Join-Path $ModOutDir "mortar_and_pestle.json"
[System.IO.File]::WriteAllText($outPath, ($model | ConvertTo-Json -Depth 12), (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote $outPath ($($model.elements.Count) elements)"
