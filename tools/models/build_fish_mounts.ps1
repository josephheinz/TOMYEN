# ==============================================================================
# Build script for TOMYEN Fish Mounts (all 4 families, 13 block model JSONs):
#   1. oak_fish_mount         (models/block/oak_fish_mount.json)
#   2. spruce_fish_mount      (models/block/spruce_fish_mount.json)
#   3. dark_oak_fish_mount    (models/block/dark_oak_fish_mount.json)
#   4. giant_fish_mount       (models/block/giant_fish_mount_c{0..4}_r{0..1}.json)
#
# Preserves exact wall flushness (z = 16.0 cullface south), VoxelShapes,
# display transforms, and BlockEntityRenderer mounting/engraving planes:
#   - FishMountRenderer:      FIELD_Z = 13.5, FISH_Y = 9.5, PLATE_Z = 13.5, PLATE_Y = 4.5
#   - GiantFishMountRenderer: FIELD_FRONT = 13.0, FISH_Y = 18.5, PLATE_Z = 13.0, PLATE_Y = 6.0
#
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# ==============================================================================
# Shared Jappa Wood & Brass Painters
# ==============================================================================
function Paint-WoodBoard {
    param(
        $bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh,
        [string[]]$pal, [int]$seed = 10, [int]$plankH = 8,
        [bool]$groove = $false, [int]$grooveInset = 2,
        [bool]$rimLight = $true,
        [double]$seamStrength = 0.25
    )
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $u = if ($rw -gt 1) { $i / [double]($rw - 1) } else { 0.5 }
            $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
            $pIdx = [int][Math]::Floor($j / [double]$plankH)
            $gLong = SmoothHash ([int]($i / 4)) ($j + $pIdx * 7) ($seed + $pIdx * 3)
            $gFine = SmoothHash ([int]($i / 2)) $j ($seed + 41)
            $val = 2.15 + (0.5 - $v) * 0.52 + (0.5 - $u) * 0.14 + ($gLong - 0.5) * 0.95 + ($gFine - 0.5) * 0.32
            # Subtle plank seam bands
            if ($seamStrength -gt 0 -and $plankH -ge 4 -and (($j % $plankH) -eq ($plankH - 1))) { $val -= $seamStrength }
            elseif ($seamStrength -gt 0 -and $plankH -ge 4 -and (($j % $plankH) -eq 0)) { $val += ($seamStrength * 0.5) }
            # Soft directional rim bevel
            if ($rimLight -and $rw -ge 4 -and $rh -ge 4) {
                if ($j -eq 0 -or $i -eq 0) { $val += 0.68 }
                elseif ($j -eq ($rh - 1) -or $i -eq ($rw - 1)) { $val -= 0.72 }
            }
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
    if ($groove -and $rw -gt ($grooveInset * 2 + 2) -and $rh -gt ($grooveInset * 2 + 2)) {
        $gL = $grooveInset; $gR = $rw - 1 - $grooveInset
        $gT = $grooveInset; $gB = $rh - 1 - $grooveInset
        for ($i = $gL; $i -le $gR; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $gT) $cols[0]
            Set-Px $bmp ($rx + $i) ($ry + $gB) $cols[1]
            if ($i -gt $gL -and $i -lt $gR) {
                Set-Px $bmp ($rx + $i) ($ry + $gT + 1) $cols[2]
                Set-Px $bmp ($rx + $i) ($ry + $gB - 1) $cols[3]
            }
        }
        for ($j = $gT; $j -le $gB; $j++) {
            Set-Px $bmp ($rx + $gL) ($ry + $j) $cols[0]
            Set-Px $bmp ($rx + $gR) ($ry + $j) $cols[1]
            if ($j -gt $gT -and $j -lt $gB) {
                Set-Px $bmp ($rx + $gL + 1) ($ry + $j) $cols[2]
                Set-Px $bmp ($rx + $gR - 1) ($ry + $j) $cols[3]
            }
        }
    }
}

function Paint-WoodGrainStrip {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [bool]$vertical = $false, [int]$seed = 77)
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $g = if ($vertical) { SmoothHash $i ([int]($j / 3)) $seed } else { SmoothHash ([int]($i / 3)) $j $seed }
            $edge = if ($vertical) {
                if ($i -eq 0) { 0.55 } elseif ($i -eq ($rw - 1)) { -0.55 } else { 0.0 }
            } else {
                if ($j -eq 0) { 0.55 } elseif ($j -eq ($rh - 1)) { -0.55 } else { 0.0 }
            }
            $val = 2.0 + ($g - 0.5) * 0.85 + $edge
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

function Paint-BrassPlate {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 91)
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
            # Smooth satin horizontal sheen (keeps engraved text ultra-readable!)
            $shimmer = [Math]::Sin(($i * 0.16) + ($j * 0.25) + $seed * 0.1) * 0.18
            $val = 3.05 + (0.35 - $v) * 0.72 + $shimmer
            if ($j -eq 0) { $val = 3.9 }
            elseif ($j -eq ($rh - 1)) { $val = 1.65 }
            elseif ($i -eq 0) { $val += 0.45 }
            elseif ($i -eq ($rw - 1)) { $val -= 0.55 }
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $val 1 4))]
        }
    }
    # Crisp corner rivets kept far from the center text zone
    Set-Px $bmp ($rx + 1) ($ry + 1) $cols[0]
    Set-Px $bmp ($rx + $rw - 2) ($ry + 1) $cols[0]
    Set-Px $bmp ($rx + 1) ($ry + $rh - 2) $cols[0]
    Set-Px $bmp ($rx + $rw - 2) ($ry + $rh - 2) $cols[0]
    if ($rw -ge 16 -and $rh -ge 6) {
        Set-Px $bmp ($rx + 2) ($ry + 1) $cols[4]
        Set-Px $bmp ($rx + $rw - 3) ($ry + 1) $cols[4]
    }
}

# Reversed-U helper for exact horizontal symmetry without stretching
function Make-UV-FlipX([int]$px, [int]$py, [int]$pw, [int]$ph, [int]$atlasW = 128, [int]$atlasH = 128) {
    $sx = 16.0 / $atlasW; $sy = 16.0 / $atlasH
    return @(
        [Math]::Round(($px + $pw) * $sx, 5),
        [Math]::Round($py * $sy, 5),
        [Math]::Round($px * $sx, 5),
        [Math]::Round(($py + $ph) * $sy, 5)
    )
}

# Reversed-V helper for rotated 90deg horizontal symmetry
function Make-UV-FlipY([int]$px, [int]$py, [int]$pw, [int]$ph, [int]$atlasW = 128, [int]$atlasH = 128) {
    $sx = 16.0 / $atlasW; $sy = 16.0 / $atlasH
    return @(
        [Math]::Round($px * $sx, 5),
        [Math]::Round(($py + $ph) * $sy, 5),
        [Math]::Round(($px + $pw) * $sx, 5),
        [Math]::Round($py * $sy, 5)
    )
}

function RotObj([double[]]$origin, [string]$axis, [double]$angle) {
    return [ordered]@{ origin = $origin; axis = $axis; angle = $angle }
}

function Write-JsonUtf8([string]$path, $obj) {
    $json = $obj | ConvertTo-Json -Depth 12
    [System.IO.File]::WriteAllText($path, $json, (New-Object System.Text.UTF8Encoding($false)))
}

# ==============================================================================
# PART 1: SMALL FISH MOUNTS (oak_fish_mount, spruce_fish_mount, dark_oak_fish_mount)
# ==============================================================================
function Paint-SmallPlaqueAtlas {
    param(
        [string]$outPath,
        [string[]]$woodPal,
        [string[]]$framePal,
        [string[]]$fieldPal,
        [string[]]$brassPal,
        [string[]]$bronzePal,
        [bool]$verdigris = $false,
        [int]$seedBase = 10
    )
    $bmp = New-Atlas 128 128

    # (0, 0) 32x28: Backboard face (16x14 voxels)
    Paint-WoodBoard $bmp 0 0 32 28 $woodPal -seed ($seedBase + 1) -plankH 8 -groove $false -rimLight $true -seamStrength 0.22

    # (34, 0) 30x26: Raised Bevel Frame (15x13 voxels) with deep routed groove
    Paint-WoodBoard $bmp 34 0 30 26 $framePal -seed ($seedBase + 5) -plankH 9 -groove $true -grooveInset 2 -rimLight $true -seamStrength 0.16

    # (66, 0) 24x16: Raised Trophy Field (12x8 voxels) — smooth warm showcase wood
    Paint-WoodBoard $bmp 66 0 24 16 $fieldPal -seed ($seedBase + 9) -plankH 8 -groove $false -rimLight $true -seamStrength 0.14

    # (92, 0) 16x6: Brass Engraved Nameplate (8x3 voxels) — crisp satin brass w/ corner screws
    Paint-BrassPlate $bmp 92 0 16 6 $brassPal -seed ($seedBase + 15)

    # (92, 8) 32x12: Carved diagonal miter chamfer wood (soft bevel matched to frame tone)
    Paint-WoodGrainStrip $bmp 92 8 32 12 $woodPal -vertical $false -seed ($seedBase + 21)
    $wc = @($woodPal | ForEach-Object { HexColor $_ })
    for ($i = 92; $i -lt 124; $i++) { Set-Px $bmp $i 8 $wc[3]; Set-Px $bmp $i 19 $wc[0] }

    # (0, 32) 32x4: Horizontal wood edge grain (top/bottom edges)
    Paint-WoodGrainStrip $bmp 0 32 32 4 $woodPal -vertical $false -seed ($seedBase + 27)
    # (34, 32) 4x32: Vertical wood end grain (east/west edges)
    Paint-WoodGrainStrip $bmp 34 32 4 32 $woodPal -vertical $true -seed ($seedBase + 31)

    # (42, 32) 16x16: Polished/tarnished brass hardware (studs, hooks, top tab)
    Paint-JappaPlate $bmp 42 32 16 16 $brassPal -seed ($seedBase + 37) -softBevel $true -diagSheen $true -verdigris $verdigris

    # (60, 32) 12x12: Dark bronze / aged collar trim
    Paint-JappaPlate $bmp 60 32 12 12 $bronzePal -seed ($seedBase + 43) -softBevel $true -diagSheen $true -verdigris $verdigris

    # (76, 32) 12x8: Top brass wall-hanger crest medallion (clean bright brass rim + subtle embossed jewel center)
    Paint-JappaPlate $bmp 76 32 12 8 $brassPal -seed ($seedBase + 49) -softBevel $true -diagSheen $true
    $bc = @($brassPal | ForEach-Object { HexColor $_ })
    $brc = @($bronzePal | ForEach-Object { HexColor $_ })
    # Clean horizontal crest band (lower row)
    for ($i = 77; $i -le 82; $i++) { Set-Px $bmp $i 32 $bc[4] }
    Set-Px $bmp 79 33 $brc[1]; Set-Px $bmp 80 33 $brc[1]
    # Clean embossed brass ring (front face of hanger_ring uses (78, 36) 4x2 — solid bright brass rim!)
    Set-Px $bmp 78 36 $bc[3]; Set-Px $bmp 79 36 $bc[4]; Set-Px $bmp 80 36 $bc[4]; Set-Px $bmp 81 36 $bc[3]
    Set-Px $bmp 78 37 $bc[2]; Set-Px $bmp 79 37 $brc[0]; Set-Px $bmp 80 37 $brc[0]; Set-Px $bmp 81 37 $bc[2]

    # (0, 48) 32x28: Subtle darkened backboard planks (south cullface)
    Paint-WoodBoard $bmp 0 48 32 28 $woodPal -seed ($seedBase + 57) -plankH 7 -groove $false -rimLight $false -seamStrength 0.25
    for ($j = 50; $j -lt 74; $j++) {
        Set-Px $bmp 14 $j $wc[1]; Set-Px $bmp 15 $j $wc[0]; Set-Px $bmp 16 $j $wc[0]; Set-Px $bmp 17 $j $wc[1]
    }

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Build-SmallPlaqueModel {
    param([string]$id, [string]$particleWood)

    $els = New-Object System.Collections.ArrayList

    function BoardFaces([double]$x0, [double]$y0, [double]$x1, [double]$y1, [double]$z0, [double]$z1, [bool]$hasSouth=$true, [bool]$hasUp=$true, [bool]$hasDown=$true, [bool]$hasE=$true, [bool]$hasW=$true) {
        $w = [int][Math]::Round(($x1 - $x0) * 2)
        $h = [int][Math]::Round(($y1 - $y0) * 2)
        $d = [int][Math]::Round(($z1 - $z0) * 2)
        $nx = [int][Math]::Round((16 - $x1) * 2)
        $ny = [int][Math]::Round((15 - $y1) * 2)
        $f = [ordered]@{}
        $f["north"] = FaceObj (Make-UV $nx $ny $w $h)
        if ($hasSouth) {
            $sx = [int][Math]::Round($x0 * 2)
            $f["south"] = [ordered]@{ uv = (Make-UV $sx (48 + $ny) $w $h); texture = "#0"; cullface = "south" }
        }
        if ($hasE) { $f["east"] = FaceObj (Make-UV 34 (32 + $ny) $d $h) }
        if ($hasW) { $f["west"] = FaceObj (Make-UV 34 (32 + $ny) $d $h) }
        if ($hasUp)   { $f["up"]   = FaceObj (Make-UV ([int][Math]::Round($x0 * 2)) 32 $w $d) }
        if ($hasDown) { $f["down"] = FaceObj (Make-UV ([int][Math]::Round($x0 * 2)) 32 $w $d) }
        return $f
    }

    function FrameFaces([double]$x0, [double]$y0, [double]$x1, [double]$y1, [double]$z0, [double]$z1, [bool]$hasUp=$true, [bool]$hasDown=$true, [bool]$hasE=$true, [bool]$hasW=$true) {
        $w = [int][Math]::Round(($x1 - $x0) * 2)
        $h = [int][Math]::Round(($y1 - $y0) * 2)
        $d = [int][Math]::Round(($z1 - $z0) * 2)
        $nx = 34 + [int][Math]::Round((15 - $x1) * 2)
        $ny = [int][Math]::Round((14 - $y1) * 2)
        $f = [ordered]@{ north = FaceObj (Make-UV $nx $ny $w $h) }
        if ($hasE) { $f["east"] = FaceObj (Make-UV 35 (32 + $ny) $d $h) }
        if ($hasW) { $f["west"] = FaceObj (Make-UV 35 (32 + $ny) $d $h) }
        if ($hasUp)   { $f["up"]   = FaceObj (Make-UV ([int][Math]::Round($x0 * 2)) 33 $w $d) }
        if ($hasDown) { $f["down"] = FaceObj (Make-UV ([int][Math]::Round($x0 * 2)) 33 $w $d) }
        return $f
    }

    function MiterFaces([double]$wVox, [double]$hVox, [double]$dVox, [bool]$hasSouth=$false) {
        $w = [int][Math]::Round($wVox * 2)
        $h = [int][Math]::Round($hVox * 2)
        $d = [int][Math]::Round($dVox * 2)
        $f = [ordered]@{
            north = FaceObj (Make-UV 92 8 $w $h)
            east  = FaceObj (Make-UV 34 34 $d $h)
            west  = FaceObj (Make-UV 34 34 $d $h)
            up    = FaceObj (Make-UV 92 8 $w $d)
            down  = FaceObj (Make-UV 92 12 $w $d)
        }
        if ($hasSouth) { $f["south"] = [ordered]@{ uv = (Make-UV 92 10 $w $h); texture = "#0"; cullface = "south" } }
        return $f
    }

    function BrassFaces([double]$wVox, [double]$hVox, [double]$dVox, [int]$ox=42, [int]$oy=32) {
        $w = [int][Math]::Round($wVox * 2)
        $h = [int][Math]::Round($hVox * 2)
        $d = [int][Math]::Round($dVox * 2)
        return [ordered]@{
            north = FaceObj (Make-UV $ox $oy $w $h)
            south = FaceObj (Make-UV $ox $oy $w $h)
            east  = FaceObj (Make-UV $ox $oy $d $h)
            west  = FaceObj (Make-UV $ox $oy $d $h)
            up    = FaceObj (Make-UV $ox $oy $w $d)
            down  = FaceObj (Make-UV $ox $oy $w $d)
        }
    }

    # --- 1. Backboard Octagonal Shield (z: 14.5 .. 16.0, flush with wall at z=16!) ---
    [void]$els.Add((Make-Elem "board_mid" @(0, 4, 14.5) @(16, 12, 16.0) (BoardFaces 0 4 16 12 14.5 16.0)))
    [void]$els.Add((Make-Elem "board_top" @(3, 12, 14.5) @(13, 15, 16.0) (BoardFaces 3 12 13 15 14.5 16.0 $true $true $false $true $true)))
    [void]$els.Add((Make-Elem "board_bot" @(3, 1, 14.5) @(13, 4, 16.0) (BoardFaces 3 1 13 4 14.5 16.0 $true $false $true $true $true)))

    # 4 rotated +-45° chamfer planks forming true octagonal beveled oval corners!
    [void]$els.Add((Make-Elem "board_chamfer_tr" @(-0.5, 11.5, 14.5) @(3.5, 13.5, 16.0) (MiterFaces 4.0 2.0 1.5 $true) (RotObj @(1.5, 13.5, 15.25) "z" 45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "board_chamfer_tl" @(12.5, 11.5, 14.5) @(16.5, 13.5, 16.0) (MiterFaces 4.0 2.0 1.5 $true) (RotObj @(14.5, 13.5, 15.25) "z" -45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "board_chamfer_br" @(-0.5, 2.5, 14.5) @(3.5, 4.5, 16.0) (MiterFaces 4.0 2.0 1.5 $true) (RotObj @(1.5, 2.5, 15.25) "z" -45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "board_chamfer_bl" @(12.5, 2.5, 14.5) @(16.5, 4.5, 16.0) (MiterFaces 4.0 2.0 1.5 $true) (RotObj @(14.5, 2.5, 15.25) "z" 45) 0 $null (-0.008)))

    # --- 2. Raised Molded Bevel Frame (z: 14.0 .. 14.5) ---
    [void]$els.Add((Make-Elem "bevel_mid" @(1, 4.5, 14.0) @(15, 11.5, 14.5) (FrameFaces 1 4.5 15 11.5 14.0 14.5)))
    [void]$els.Add((Make-Elem "bevel_top" @(3.5, 11.5, 14.0) @(12.5, 14.0, 14.5) (FrameFaces 3.5 11.5 12.5 14.0 14.0 14.5 $true $false $true $true)))
    [void]$els.Add((Make-Elem "bevel_bot" @(3.5, 2.0, 14.0) @(12.5, 4.5, 14.5) (FrameFaces 3.5 2.0 12.5 4.5 14.0 14.5 $false $true $true $true)))

    # 4 rotated +-45° inner bevel corner moldings tucked cleanly flush inside the bevel octagon!
    [void]$els.Add((Make-Elem "bevel_chamfer_tr" @(1.0, 10.5, 14.0) @(4.0, 12.0, 14.5) (MiterFaces 3.0 1.5 0.5 $false) (RotObj @(2.5, 12.0, 14.25) "z" 45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "bevel_chamfer_tl" @(12.0, 10.5, 14.0) @(15.0, 12.0, 14.5) (MiterFaces 3.0 1.5 0.5 $false) (RotObj @(13.5, 12.0, 14.25) "z" -45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "bevel_chamfer_br" @(1.0, 4.0, 14.0) @(4.0, 5.5, 14.5) (MiterFaces 3.0 1.5 0.5 $false) (RotObj @(2.5, 4.0, 14.25) "z" -45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "bevel_chamfer_bl" @(12.0, 4.0, 14.0) @(15.0, 5.5, 14.5) (MiterFaces 3.0 1.5 0.5 $false) (RotObj @(13.5, 4.0, 14.25) "z" 45) 0 $null (-0.008)))

    # --- 3. Raised Trophy Showcase Field (FRONT FACE STRICTLY z = 13.5 for FishMountRenderer!) ---
    function FieldFaces([double]$x0, [double]$y0, [double]$x1, [double]$y1, [bool]$hasUp=$true, [bool]$hasDown=$true, [bool]$hasE=$true, [bool]$hasW=$true) {
        $w = [int][Math]::Round(($x1 - $x0) * 2)
        $h = [int][Math]::Round(($y1 - $y0) * 2)
        $nx = 66 + [int][Math]::Round((14 - $x1) * 2)
        $ny = [int][Math]::Round((13 - $y1) * 2)
        $f = [ordered]@{ north = FaceObj (Make-UV $nx $ny $w $h) }
        if ($hasE) { $f["east"] = FaceObj (Make-UV 35 (34 + $ny) 1 $h) }
        if ($hasW) { $f["west"] = FaceObj (Make-UV 35 (34 + $ny) 1 $h) }
        if ($hasUp)   { $f["up"]   = FaceObj (Make-UV ([int][Math]::Round($x0 * 2)) 33 $w 1) }
        if ($hasDown) { $f["down"] = FaceObj (Make-UV ([int][Math]::Round($x0 * 2)) 33 $w 1) }
        return $f
    }
    [void]$els.Add((Make-Elem "field_mid" @(3.0, 7.0, 13.5) @(13.0, 12.0, 14.0) (FieldFaces 3.0 7.0 13.0 12.0)))
    [void]$els.Add((Make-Elem "field_top" @(4.0, 12.0, 13.5) @(12.0, 12.5, 14.0) (FieldFaces 4.0 12.0 12.0 12.5 $true $false $true $true)))
    [void]$els.Add((Make-Elem "field_bot" @(4.0, 6.5, 13.5) @(12.0, 7.0, 14.0) (FieldFaces 4.0 6.5 12.0 7.0 $false $true $true $true)))
    [void]$els.Add((Make-Elem "field_wing_l" @(13.0, 7.5, 13.5) @(13.5, 11.5, 14.0) (FieldFaces 13.0 7.5 13.5 11.5 $true $true $true $false)))
    [void]$els.Add((Make-Elem "field_wing_r" @(2.5, 7.5, 13.5) @(3.0, 11.5, 14.0) (FieldFaces 2.5 7.5 3.0 11.5 $true $true $false $true)))

    # --- 4. Brass Nameplate (FRONT FACE STRICTLY z = 13.5, PLATE_Y = 4.5 for engraving!) ---
    [void]$els.Add((Make-Elem "plate" @(4.0, 3.0, 13.5) @(12.0, 6.0, 14.0) ([ordered]@{
        north = FaceObj (Make-UV 92 0 16 6)
        east  = FaceObj (Make-UV 42 32 1 6)
        west  = FaceObj (Make-UV 42 32 1 6)
        up    = FaceObj (Make-UV 42 32 16 1)
        down  = FaceObj (Make-UV 42 32 16 1)
    })))
    # Sculpted dark-bronze ornate side brackets flanking the brass nameplate
    [void]$els.Add((Make-Elem "plate_bracket_l" @(12.0, 3.5, 13.5) @(12.5, 5.5, 14.0) (BrassFaces 0.5 2.0 0.5 60 32)))
    [void]$els.Add((Make-Elem "plate_bracket_r" @(3.5, 3.5, 13.5) @(4.0, 5.5, 14.0) (BrassFaces 0.5 2.0 0.5 60 32)))

    # --- 5. Brass Corner Rosette Studs (4x rotated diamond studs on the outer corners!) ---
    [void]$els.Add((Make-Elem "stud_tr" @(2.0, 12.0, 13.5) @(3.0, 13.0, 14.0) (BrassFaces 1.0 1.0 0.5 44 34) (RotObj @(2.5, 12.5, 13.75) "z" 45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "stud_tl" @(13.0, 12.0, 13.5) @(14.0, 13.0, 14.0) (BrassFaces 1.0 1.0 0.5 44 34) (RotObj @(13.5, 12.5, 13.75) "z" 45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "stud_br" @(2.0, 3.0, 13.5) @(3.0, 4.0, 14.0) (BrassFaces 1.0 1.0 0.5 44 34) (RotObj @(2.5, 3.5, 13.75) "z" 45) 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "stud_bl" @(13.0, 3.0, 13.5) @(14.0, 4.0, 14.0) (BrassFaces 1.0 1.0 0.5 44 34) (RotObj @(13.5, 3.5, 13.75) "z" 45) 0 $null (-0.008)))

    # --- 6. Top Brass Wall-Hanger Crest Tab (clean solid bright brass top!) ---
    [void]$els.Add((Make-Elem "hanger_crest" @(6.0, 13.5, 13.5) @(10.0, 14.5, 14.0) ([ordered]@{
        north = FaceObj (Make-UV 76 32 8 2)
        east  = FaceObj (Make-UV 44 32 1 2)
        west  = FaceObj (Make-UV 44 32 1 2)
        up    = FaceObj (Make-UV 44 32 8 1)
        down  = FaceObj (Make-UV 60 32 8 1)
    })))
    [void]$els.Add((Make-Elem "hanger_ring" @(7.0, 14.0, 14.0) @(9.0, 15.0, 14.5) ([ordered]@{
        north = FaceObj (Make-UV 78 36 4 2)
        east  = FaceObj (Make-UV 44 32 1 2)
        west  = FaceObj (Make-UV 44 32 1 2)
        up    = FaceObj (Make-UV 44 32 4 1)
        down  = FaceObj (Make-UV 60 32 4 1)
    })))

    # --- 7. Twin Brass Peg Hooks / Support Cradles along bottom edge of field ---
    [void]$els.Add((Make-Elem "peg_base_l" @(10.5, 6.5, 13.5) @(11.5, 7.0, 14.0) (BrassFaces 1.0 0.5 0.5 60 32) $null 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "peg_tip_l"  @(10.5, 6.5, 13.0) @(11.5, 7.0, 13.5) (BrassFaces 1.0 0.5 0.5 46 34)))
    [void]$els.Add((Make-Elem "peg_base_r" @(4.5, 6.5, 13.5) @(5.5, 7.0, 14.0) (BrassFaces 1.0 0.5 0.5 60 32) $null 0 $null (-0.008)))
    [void]$els.Add((Make-Elem "peg_tip_r"  @(4.5, 6.5, 13.0) @(5.5, 7.0, 13.5) (BrassFaces 1.0 0.5 0.5 46 34)))

    $model = [ordered]@{
        parent = "minecraft:block/block"
        textures = [ordered]@{
            particle = "minecraft:block/$particleWood"
            "0"      = "tomyen:block/${id}_atlas"
        }
        display = [ordered]@{
            gui = [ordered]@{
                rotation    = @(10, 160, 0)
                translation = @(0, 0, 0)
                scale       = @(0.8, 0.8, 0.8)
            }
            fixed = [ordered]@{
                rotation    = @(0, 180, 0)
                translation = @(0, 0, -6)
                scale       = @(0.7, 0.7, 0.7)
            }
            ground = [ordered]@{
                rotation    = @(0, 0, 0)
                translation = @(0, 3, 0)
                scale       = @(0.4, 0.4, 0.4)
            }
        }
        elements = @($els)
    }

    Audit-Model $model $id
    Write-JsonUtf8 (Join-Path $ModOutDir "$id.json") $model
}

# Build Oak Fish Mount (warm golden oak + polished brass)
Paint-SmallPlaqueAtlas -outPath (Join-Path $TexOutDir "oak_fish_mount_atlas.png") `
    -woodPal   @("#4a3018", "#6b4826", "#8d6338", "#b0824f", "#d1a56f") `
    -framePal  @("#59391c", "#7a522b", "#9e6e3e", "#c28f57", "#e0b37a") `
    -fieldPal  @("#634222", "#875d34", "#ab7c4b", "#cc9c68", "#e6bd8a") `
    -brassPal  @("#5e3e12", "#8f631e", "#c28f2f", "#e8be4f", "#fae182") `
    -bronzePal @("#3b280e", "#593e18", "#7a5724", "#9c7335", "#bf944b") `
    -verdigris $false -seedBase 10
Build-SmallPlaqueModel -id "oak_fish_mount" -particleWood "oak_planks"

# Build Spruce Fish Mount (rich warm caramel-chestnut spruce + tarnished antique brass)
Paint-SmallPlaqueAtlas -outPath (Join-Path $TexOutDir "spruce_fish_mount_atlas.png") `
    -woodPal   @("#332012", "#4c311c", "#6b4629", "#8a5e39", "#ab7a4e") `
    -framePal  @("#3d2614", "#5c3b21", "#7d5330", "#9e6d43", "#bf8b5c") `
    -fieldPal  @("#4a2f19", "#694526", "#8a5e38", "#ab7a4e", "#c99869") `
    -brassPal  @("#4a3818", "#705727", "#997b38", "#bf9f4d", "#dec46f") `
    -bronzePal @("#2e2614", "#473c21", "#635530", "#827241", "#a39158") `
    -verdigris $true -seedBase 30
Build-SmallPlaqueModel -id "spruce_fish_mount" -particleWood "spruce_planks"

# Build Dark Oak Fish Mount (deep espresso-mahogany dark oak + gilded gold-brass)
Paint-SmallPlaqueAtlas -outPath (Join-Path $TexOutDir "dark_oak_fish_mount_atlas.png") `
    -woodPal   @("#1e130c", "#2e1d12", "#422a1b", "#593a26", "#734d34") `
    -framePal  @("#26170e", "#3b2416", "#543421", "#70472e", "#8f5e3e") `
    -fieldPal  @("#2e1c11", "#472c1c", "#633f28", "#805537", "#9e6d49") `
    -brassPal  @("#69410d", "#9c6717", "#cf9427", "#f2c444", "#ffe885") `
    -bronzePal @("#3d260b", "#5e3c14", "#82561f", "#a8742f", "#cf9744") `
    -verdigris $false -seedBase 50
Build-SmallPlaqueModel -id "dark_oak_fish_mount" -particleWood "dark_oak_planks"

# ==============================================================================
# PART 2: GIANT FISH MOUNT (5x2 multiblock, all 10 tiles c{0..4}_r{0..1}.json)
# Exact master coords: x in [-32..48] (80 wide), y in [1..31] (30 tall), z in [13..16]
#   col c covers x = 16*(2-c) .. 16*(3-c)  (c=0 viewer LEFT, c=4 viewer RIGHT)
#   row r covers y = 16*r .. 16*r+16
# Atlas (128x128) strictly 2.000 px/voxel using exact horizontal symmetry!
# Center column c2 is SPLIT into two 8-voxel halves ([8..16] and [0..8]) so EVERY
# UV stays strictly inside its own atlas region with ZERO center seam or bleed!
# ==============================================================================
$G_WOOD   = @("#1f130c", "#301e13", "#452c1c", "#5e3d27", "#7a5236")
$G_FRAME  = @("#29180e", "#402616", "#5c3922", "#784c2f", "#996541")
$G_FIELD  = @("#331f13", "#4d301e", "#69432b", "#87593b", "#a8734e")
$G_BRASS  = @("#663f0d", "#996517", "#cc9126", "#f0c243", "#ffe682")
$G_BRONZE = @("#3b250b", "#5c3b13", "#80541e", "#a6712e", "#cc9443")

$gbmp = New-Atlas 128 128

# Board half (80x60)
Paint-WoodBoard $gbmp 0 0 80 60 $G_WOOD -seed 101 -plankH 10 -groove $false -rimLight $false -seamStrength 0.2
$gw = @($G_WOOD | ForEach-Object { HexColor $_ })
for ($i = 0; $i -lt 80; $i++) {
    Set-Px $gbmp $i 0 $gw[4]; Set-Px $gbmp $i 1 $gw[3]
    Set-Px $gbmp $i 58 $gw[1]; Set-Px $gbmp $i 59 $gw[0]
}
for ($j = 0; $j -lt 60; $j++) {
    Set-Px $gbmp 0 $j $gw[4]; Set-Px $gbmp 1 $j $gw[3]
}

# Bevel half (76x52) with routed shadow groove around outer/top/bottom edges
Paint-WoodBoard $gbmp 0 60 76 52 $G_FRAME -seed 107 -plankH 9 -groove $false -rimLight $false -seamStrength 0.16
$gf = @($G_FRAME | ForEach-Object { HexColor $_ })
for ($i = 0; $i -lt 76; $i++) {
    Set-Px $gbmp $i 60 $gf[4]; Set-Px $gbmp $i 61 $gf[3]
    Set-Px $gbmp $i 110 $gf[1]; Set-Px $gbmp $i 111 $gf[0]
    if ($i -ge 3) {
        Set-Px $gbmp $i 63 $gf[0]; Set-Px $gbmp $i 64 $gf[2]
        Set-Px $gbmp $i 107 $gf[3]; Set-Px $gbmp $i 108 $gf[0]
    }
}
for ($j = 60; $j -lt 112; $j++) {
    Set-Px $gbmp 0 $j $gf[4]; Set-Px $gbmp 1 $j $gf[3]
    if ($j -ge 63 -and $j -le 108) {
        Set-Px $gbmp 3 $j $gf[0]; Set-Px $gbmp 4 $j $gf[2]
    }
}

# Field half (34x68, stored sideways! u=80..113 is Y 27->10, v=0..67 is X 8->42)
$gfl = @($G_FIELD | ForEach-Object { HexColor $_ })
for ($v = 0; $v -lt 68; $v++) {
    for ($u = 0; $u -lt 34; $u++) {
        $gLong = SmoothHash ([int]($v / 4)) $u 113
        $gFine = SmoothHash ([int]($v / 2)) $u 127
        $val = 2.15 + (0.5 - ($u / 33.0)) * 0.58 + ($gLong - 0.5) * 0.92 + ($gFine - 0.5) * 0.3
        if (($u % 8) -eq 7) { $val -= 0.18 }
        elseif (($u % 8) -eq 0) { $val += 0.12 }
        if ($u -eq 0 -or $v -eq 67) { $val += 0.65 }
        elseif ($u -eq 33) { $val -= 0.7 }
        Set-Px $gbmp (80 + $u) $v $gfl[[int][Math]::Round((ClampVal $val 0 4))]
    }
}

# Brass plate (32x8)
Paint-BrassPlate $gbmp 0 112 32 8 $G_BRASS -seed 131

# Miter chamfer wood (44x10)
Paint-WoodGrainStrip $gbmp 34 112 44 8 $G_WOOD -vertical $false -seed 137
for ($i = 34; $i -lt 78; $i++) { Set-Px $gbmp $i 112 $gw[3]; Set-Px $gbmp $i 119 $gw[0] }

# Gilded brass hardware (32x16)
Paint-JappaPlate $gbmp 80 68 32 16 $G_BRASS -seed 141 -softBevel $true -diagSheen $true
$gbr = @($G_BRASS | ForEach-Object { HexColor $_ })
$gbz = @($G_BRONZE | ForEach-Object { HexColor $_ })
foreach ($rx in @(82, 89, 96, 103, 109)) { Set-Px $gbmp $rx 71 $gbz[0]; Set-Px $gbmp $rx 80 $gbz[0] }

# Brass crest finial medallion (24x12)
Paint-JappaPlate $gbmp 80 86 24 12 $G_BRASS -seed 149 -softBevel $true -diagSheen $true
for ($i = 88; $i -le 95; $i++) { Set-Px $gbmp $i 89 $gbz[0]; Set-Px $gbmp $i 94 $gbz[0] }
Set-Px $gbmp 88 90 $gbz[0]; Set-Px $gbmp 95 90 $gbz[0]
Set-Px $gbmp 91 91 $gbr[4]; Set-Px $gbmp 92 91 $gbr[4]; Set-Px $gbmp 91 92 $gbr[4]; Set-Px $gbmp 92 92 $gbr[4]

# Deep bronze collar (32x16)
Paint-JappaPlate $gbmp 80 100 32 16 $G_BRONZE -seed 157 -softBevel $true -diagSheen $true

# Edge wood grain strips
Paint-WoodGrainStrip $gbmp 116 0 4 60 $G_WOOD -vertical $true -seed 163
Paint-WoodGrainStrip $gbmp 122 0 2 60 $G_FRAME -vertical $true -seed 167
Paint-WoodGrainStrip $gbmp 0 120 80 4 $G_WOOD -vertical $false -seed 173
Paint-WoodGrainStrip $gbmp 0 125 80 2 $G_FRAME -vertical $false -seed 179

$gbmp.Save((Join-Path $TexOutDir "giant_fish_mount_atlas.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$gbmp.Dispose()

# Exact mirrored UVs strictly bounded inside each half-region!
function GiantBoardUV([double]$px0, [double]$px1, [double]$py0, [double]$py1, [bool]$isSouth=$false) {
    $w = [int][Math]::Round(($px1 - $px0) * 2)
    $h = [int][Math]::Round(($py1 - $py0) * 2)
    $vy = [int][Math]::Round((31 - $py1) * 2)
    if ($isSouth) {
        if ($px0 -ge 8) {
            $ax = [int][Math]::Round((48 - $px1) * 2)
            return Make-UV-FlipX $ax $vy $w $h
        } else {
            $ax = [int][Math]::Round(($px0 - (-32)) * 2)
            return Make-UV $ax $vy $w $h
        }
    }
    if ($px0 -ge 8) {
        $ax = [int][Math]::Round((48 - $px1) * 2)
        return Make-UV $ax $vy $w $h
    } else {
        $ax = [int][Math]::Round(($px0 - (-32)) * 2)
        return Make-UV-FlipX $ax $vy $w $h
    }
}

function GiantBevelUV([double]$px0, [double]$px1, [double]$py0, [double]$py1) {
    $w = [int][Math]::Round(($px1 - $px0) * 2)
    $h = [int][Math]::Round(($py1 - $py0) * 2)
    $vy = 60 + [int][Math]::Round((29 - $py1) * 2)
    if ($px0 -ge 8) {
        $ax = [int][Math]::Round((46 - $px1) * 2)
        return Make-UV $ax $vy $w $h
    } else {
        $ax = [int][Math]::Round(($px0 - (-30)) * 2)
        return Make-UV-FlipX $ax $vy $w $h
    }
}

function GiantFieldFace([double]$px0, [double]$px1, [double]$py0, [double]$py1) {
    $uw = [int][Math]::Round(($py1 - $py0) * 2)
    $vh = [int][Math]::Round(($px1 - $px0) * 2)
    $u = 80 + [int][Math]::Round((27 - $py1) * 2)
    if ($px0 -ge 8) {
        $v = [int][Math]::Round(($px0 - 8) * 2)
        return FaceObj (Make-UV $u $v $uw $vh) 90 "#0"
    } else {
        $v = [int][Math]::Round((8 - $px1) * 2)
        return FaceObj (Make-UV-FlipY $u $v $uw $vh) 90 "#0"
    }
}

function TileOffset([int]$col, [int]$row) {
    return @((16 * (2 - $col)), (16 * $row))
}

function Add-GiantSlab {
    param(
        $list, [string]$name, [int]$col, [int]$row,
        [double]$px0, [double]$px1, [double]$py0, [double]$py1, [double]$z0, [double]$z1,
        [string]$layer,
        [bool]$fE=$false, [bool]$fW=$false, [bool]$fU=$false, [bool]$fD=$false
    )
    $off = TileOffset $col $row
    $lx0 = $px0 - $off[0]; $lx1 = $px1 - $off[0]
    $ly0 = $py0 - $off[1]; $ly1 = $py1 - $off[1]
    $w = [int][Math]::Round(($px1 - $px0) * 2)
    $h = [int][Math]::Round(($py1 - $py0) * 2)
    $d = [int][Math]::Round(($z1 - $z0) * 2)
    $faces = [ordered]@{}

    if ($layer -eq "board") {
        $faces["north"] = FaceObj (GiantBoardUV $px0 $px1 $py0 $py1 $false)
        $faces["south"] = [ordered]@{ uv = (GiantBoardUV $px0 $px1 $py0 $py1 $true); texture = "#0"; cullface = "south" }
        $vy = [int][Math]::Round((31 - $py1) * 2)
        if ($fE) { $faces["east"] = FaceObj (Make-UV 116 $vy $d $h) }
        if ($fW) { $faces["west"] = FaceObj (Make-UV 116 $vy $d $h) }
        $hx = [int][Math]::Round([Math]::Abs(($px0 - 8)) * 2) % 48
        if ($fU) { $faces["up"]   = FaceObj (Make-UV $hx 120 $w $d) }
        if ($fD) { $faces["down"] = FaceObj (Make-UV $hx 120 $w $d) }
    } elseif ($layer -eq "bevel") {
        $faces["north"] = FaceObj (GiantBevelUV $px0 $px1 $py0 $py1)
        $vy = [int][Math]::Round((29 - $py1) * 2)
        if ($fE) { $faces["east"] = FaceObj (Make-UV 122 $vy $d $h) }
        if ($fW) { $faces["west"] = FaceObj (Make-UV 122 $vy $d $h) }
        $hx = [int][Math]::Round([Math]::Abs(($px0 - 8)) * 2) % 48
        if ($fU) { $faces["up"]   = FaceObj (Make-UV $hx 125 $w $d) }
        if ($fD) { $faces["down"] = FaceObj (Make-UV $hx 125 $w $d) }
    } elseif ($layer -eq "field") {
        $faces["north"] = GiantFieldFace $px0 $px1 $py0 $py1
        $vy = [int][Math]::Round((27 - $py1) * 2)
        if ($fE) { $faces["east"] = FaceObj (Make-UV 122 $vy $d $h) }
        if ($fW) { $faces["west"] = FaceObj (Make-UV 122 $vy $d $h) }
        $hx = [int][Math]::Round([Math]::Abs(($px0 - 8)) * 2) % 48
        if ($fU) { $faces["up"]   = FaceObj (Make-UV $hx 125 $w $d) }
        if ($fD) { $faces["down"] = FaceObj (Make-UV $hx 125 $w $d) }
    }
    [void]$list.Add((Make-Elem $name @($lx0, $ly0, $z0) @($lx1, $ly1, $z1) $faces))
}

function Add-GiantMiter {
    param(
        $list, [string]$name,
        [double[]]$from, [double[]]$to, [double[]]$origin, [double]$angle,
        [bool]$isBrass=$false, [bool]$hasSouth=$false, [int]$bx=80, [int]$by=68
    )
    $w = [int][Math]::Round(($to[0] - $from[0]) * 2)
    $h = [int][Math]::Round(($to[1] - $from[1]) * 2)
    $d = [int][Math]::Round(($to[2] - $from[2]) * 2)
    $uvx = if ($isBrass) { $bx } else { 34 }
    $uvy = if ($isBrass) { $by } else { 112 }
    $f = [ordered]@{
        north = FaceObj (Make-UV $uvx $uvy $w $h)
        east  = FaceObj (Make-UV $uvx $uvy $d $h)
        west  = FaceObj (Make-UV $uvx $uvy $d $h)
        up    = FaceObj (Make-UV $uvx $uvy $w $d)
        down  = FaceObj (Make-UV $uvx $uvy $w $d)
    }
    if ($hasSouth) { $f["south"] = [ordered]@{ uv = (Make-UV $uvx $uvy $w $h); texture = "#0"; cullface = "south" } }
    [void]$list.Add((Make-Elem $name $from $to $f (RotObj $origin "z" $angle) 0 $null (-0.008)))
}

function Add-GiantBrass {
    param($list, [string]$name, [double[]]$from, [double[]]$to, [int]$ox=80, [int]$oy=68)
    $w = [int][Math]::Round(($to[0] - $from[0]) * 2)
    $h = [int][Math]::Round(($to[1] - $from[1]) * 2)
    $d = [int][Math]::Round(($to[2] - $from[2]) * 2)
    $f = [ordered]@{
        north = FaceObj (Make-UV $ox $oy $w $h)
        east  = FaceObj (Make-UV $ox $oy $d $h)
        west  = FaceObj (Make-UV $ox $oy $d $h)
        up    = FaceObj (Make-UV $ox $oy $w $d)
        down  = FaceObj (Make-UV $ox $oy $w $d)
    }
    [void]$list.Add((Make-Elem $name $from $to $f))
}

for ($row = 0; $row -le 1; $row++) {
    for ($col = 0; $col -le 4; $col++) {
        $els = New-Object System.Collections.ArrayList
        $off = TileOffset $col $row
        $bx0 = $off[0]; $bx1 = $off[0] + 16
        $by0 = if ($row -eq 0) { 1 } else { 16 }
        $by1 = if ($row -eq 0) { 16 } else { 31 }
        $bvy0 = if ($row -eq 0) { 3 } else { 16 }
        $bvy1 = if ($row -eq 0) { 16 } else { 29 }
        $fvy0 = if ($row -eq 0) { 10 } else { 16 }
        $fvy1 = if ($row -eq 0) { 16 } else { 27 }

        # --- Columns c1 & c3: solid full-width horizontal sections ---
        if ($col -eq 1 -or $col -eq 3) {
            Add-GiantSlab $els "board" $col $row $bx0 $bx1 $by0 $by1 14.0 16.0 "board" $false $false ($row -eq 1) ($row -eq 0)
            Add-GiantSlab $els "bevel" $col $row $bx0 $bx1 $bvy0 $bvy1 13.5 14.0 "bevel" $false $false ($row -eq 1) ($row -eq 0)
            Add-GiantSlab $els "field" $col $row $bx0 $bx1 $fvy0 $fvy1 13.0 13.5 "field" $false $false ($row -eq 1) ($row -eq 0)

            if ($row -eq 0) {
                Add-GiantBrass $els "brass_rail_bot" @(2.0, 4.5, 13.0) @(14.0, 5.5, 13.5) 80 68
                Add-GiantBrass $els "brass_cap_l" @(14.0, 4.0, 13.0) @(15.0, 6.0, 13.5) 80 100
                Add-GiantBrass $els "brass_cap_r" @(1.0, 4.0, 13.0) @(2.0, 6.0, 13.5) 80 100
            } else {
                Add-GiantBrass $els "brass_rail_top" @(2.0, 11.5, 13.0) @(14.0, 12.5, 13.5) 80 68
                Add-GiantBrass $els "brass_stud_a" @(14.0, 11.5, 13.0) @(15.0, 12.5, 13.5) 80 100
                Add-GiantBrass $els "brass_stud_b" @(1.0, 11.5, 13.0) @(2.0, 12.5, 13.5) 80 100
            }
        }

        # --- Center Column c2: SPLIT EXACTLY AT x=8 so BOTH halves mirror with ZERO bleed! ---
        if ($col -eq 2) {
            Add-GiantSlab $els "board_l" 2 $row 8 16 $by0 $by1 14.0 16.0 "board" $false $false ($row -eq 1) ($row -eq 0)
            Add-GiantSlab $els "board_r" 2 $row 0  8 $by0 $by1 14.0 16.0 "board" $false $false ($row -eq 1) ($row -eq 0)
            Add-GiantSlab $els "bevel_l" 2 $row 8 16 $bvy0 $bvy1 13.5 14.0 "bevel" $false $false ($row -eq 1) ($row -eq 0)
            Add-GiantSlab $els "bevel_r" 2 $row 0  8 $bvy0 $bvy1 13.5 14.0 "bevel" $false $false ($row -eq 1) ($row -eq 0)
            Add-GiantSlab $els "field_l" 2 $row 8 16 $fvy0 $fvy1 13.0 13.5 "field" $false $false ($row -eq 1) ($row -eq 0)
            Add-GiantSlab $els "field_r" 2 $row 0  8 $fvy0 $fvy1 13.0 13.5 "field" $false $false ($row -eq 1) ($row -eq 0)
        }

        # --- Left Outer Column (c0: local x=16 is outer LEFT edge!) ---
        if ($col -eq 0) {
            if ($row -eq 0) {
                # Bottom-Left Grand Chamfered Corner (SOLID inner triangle filler -> 0 holes!)
                Add-GiantSlab $els "board_inner" 0 0 32 40 1 16 14.0 16.0 "board" $false $false $false $true
                Add-GiantSlab $els "board_outer" 0 0 40 48 9 16 14.0 16.0 "board" $true $false $false $false
                Add-GiantSlab $els "board_fill"  0 0 40 44 5 9  14.0 16.0 "board" $false $false $false $false
                Add-GiantMiter $els "board_chamfer" @(6.5, 5.0, 14.0) @(17.5, 8.5, 16.0) @(12.0, 5.0, 15.0) 45 $false $true
                # Bevel step (solid filler behind miter!)
                Add-GiantSlab $els "bevel_inner" 0 0 32 38 3 16 13.5 14.0 "bevel" $false $false $false $true
                Add-GiantSlab $els "bevel_outer" 0 0 38 46 10 16 13.5 14.0 "bevel" $true $false $false $false
                Add-GiantSlab $els "bevel_fill"  0 0 38 42 6 10 13.5 14.0 "bevel" $false $false $false $false
                Add-GiantMiter $els "bevel_chamfer" @(5.0, 6.5, 13.5) @(15.0, 9.5, 14.0) @(10.0, 6.5, 13.75) 45 $false $false
                # Field (EXACT z = 13.0)
                Add-GiantSlab $els "field_inner" 0 0 32 40 10 16 13.0 13.5 "field" $false $false $false $true
                Add-GiantSlab $els "field_tip"   0 0 40 42 12 16 13.0 13.5 "field" $true $false $false $true
                # Ornate Gilded Brass Corner Bracket & Rivet Studs!
                Add-GiantMiter $els "brass_bracket_bl" @(7.0, 5.5, 13.0) @(14.5, 6.5, 13.5) @(10.75, 5.5, 13.25) 45 $true $false 80 68
                Add-GiantBrass $els "brass_corner_pin" @(12.5, 8.0, 13.0) @(13.5, 9.0, 13.5) 80 100
                Add-GiantBrass $els "brass_edge_pin"   @(6.5, 3.0, 13.0) @(7.5, 4.0, 13.5) 80 100
            } else {
                # Top-Left Grand Chamfered Corner (SOLID inner triangle filler -> 0 holes!)
                Add-GiantSlab $els "board_inner" 0 1 32 40 16 31 14.0 16.0 "board" $false $false $true $false
                Add-GiantSlab $els "board_outer" 0 1 40 48 16 23 14.0 16.0 "board" $true $false $false $false
                Add-GiantSlab $els "board_fill"  0 1 40 44 23 27 14.0 16.0 "board" $false $false $false $false
                Add-GiantMiter $els "board_chamfer" @(6.5, 7.5, 14.0) @(17.5, 11.0, 16.0) @(12.0, 11.0, 15.0) -45 $false $true
                # Bevel step
                Add-GiantSlab $els "bevel_inner" 0 1 32 38 16 29 13.5 14.0 "bevel" $false $false $true $false
                Add-GiantSlab $els "bevel_outer" 0 1 38 46 16 22 13.5 14.0 "bevel" $true $false $false $false
                Add-GiantSlab $els "bevel_fill"  0 1 38 42 22 26 13.5 14.0 "bevel" $false $false $false $false
                Add-GiantMiter $els "bevel_chamfer" @(5.0, 6.5, 13.5) @(15.0, 9.5, 14.0) @(10.0, 9.5, 13.75) -45 $false $false
                # Field (EXACT z = 13.0)
                Add-GiantSlab $els "field_inner" 0 1 32 40 16 27 13.0 13.5 "field" $false $false $true $false
                Add-GiantSlab $els "field_tip"   0 1 40 42 16 25 13.0 13.5 "field" $true $false $true $false
                # Ornate Gilded Brass Corner Bracket & Rivet Studs!
                Add-GiantMiter $els "brass_bracket_tl" @(7.0, 9.5, 13.0) @(14.5, 10.5, 13.5) @(10.75, 10.5, 13.25) -45 $true $false 80 68
                Add-GiantBrass $els "brass_corner_pin" @(12.5, 7.0, 13.0) @(13.5, 8.0, 13.5) 80 100
                Add-GiantBrass $els "brass_edge_pin"   @(6.5, 12.0, 13.0) @(7.5, 13.0, 13.5) 80 100
            }
        }

        # --- Right Outer Column (c4: local x=0 is outer RIGHT edge!) ---
        if ($col -eq 4) {
            if ($row -eq 0) {
                # Bottom-Right Grand Chamfered Corner (SOLID inner triangle filler -> 0 holes!)
                Add-GiantSlab $els "board_inner" 4 0 -24 -16 1 16 14.0 16.0 "board" $false $false $false $true
                Add-GiantSlab $els "board_outer" 4 0 -32 -24 9 16 14.0 16.0 "board" $false $true $false $false
                Add-GiantSlab $els "board_fill"  4 0 -28 -24 5 9  14.0 16.0 "board" $false $false $false $false
                Add-GiantMiter $els "board_chamfer" @(-1.5, 5.0, 14.0) @(9.5, 8.5, 16.0) @(4.0, 5.0, 15.0) -45 $false $true
                # Bevel step
                Add-GiantSlab $els "bevel_inner" 4 0 -22 -16 3 16 13.5 14.0 "bevel" $false $false $false $true
                Add-GiantSlab $els "bevel_outer" 4 0 -30 -22 10 16 13.5 14.0 "bevel" $false $true $false $false
                Add-GiantSlab $els "bevel_fill"  4 0 -26 -22 6 10 13.5 14.0 "bevel" $false $false $false $false
                Add-GiantMiter $els "bevel_chamfer" @(1.0, 6.5, 13.5) @(11.0, 9.5, 14.0) @(6.0, 6.5, 13.75) -45 $false $false
                # Field (EXACT z = 13.0)
                Add-GiantSlab $els "field_inner" 4 0 -24 -16 10 16 13.0 13.5 "field" $false $false $false $true
                Add-GiantSlab $els "field_tip"   4 0 -26 -24 12 16 13.0 13.5 "field" $false $true $false $true
                # Ornate Gilded Brass Corner Bracket & Rivet Studs!
                Add-GiantMiter $els "brass_bracket_br" @(1.5, 5.5, 13.0) @(9.0, 6.5, 13.5) @(5.25, 5.5, 13.25) -45 $true $false 80 68
                Add-GiantBrass $els "brass_corner_pin" @(2.5, 8.0, 13.0) @(3.5, 9.0, 13.5) 80 100
                Add-GiantBrass $els "brass_edge_pin"   @(8.5, 3.0, 13.0) @(9.5, 4.0, 13.5) 80 100
            } else {
                # Top-Right Grand Chamfered Corner (SOLID inner triangle filler -> 0 holes!)
                Add-GiantSlab $els "board_inner" 4 1 -24 -16 16 31 14.0 16.0 "board" $false $false $true $false
                Add-GiantSlab $els "board_outer" 4 1 -32 -24 16 23 14.0 16.0 "board" $false $true $false $false
                Add-GiantSlab $els "board_fill"  4 1 -28 -24 23 27 14.0 16.0 "board" $false $false $false $false
                Add-GiantMiter $els "board_chamfer" @(-1.5, 7.5, 14.0) @(9.5, 11.0, 16.0) @(4.0, 11.0, 15.0) 45 $false $true
                # Bevel step
                Add-GiantSlab $els "bevel_inner" 4 1 -22 -16 16 29 13.5 14.0 "bevel" $false $false $true $false
                Add-GiantSlab $els "bevel_outer" 4 1 -30 -22 16 22 13.5 14.0 "bevel" $false $true $false $false
                Add-GiantSlab $els "bevel_fill"  4 1 -26 -22 22 26 13.5 14.0 "bevel" $false $false $false $false
                Add-GiantMiter $els "bevel_chamfer" @(1.0, 6.5, 13.5) @(11.0, 9.5, 14.0) @(6.0, 9.5, 13.75) 45 $false $false
                # Field (EXACT z = 13.0)
                Add-GiantSlab $els "field_inner" 4 1 -24 -16 16 27 13.0 13.5 "field" $false $false $true $false
                Add-GiantSlab $els "field_tip"   4 1 -26 -24 16 25 13.0 13.5 "field" $false $true $true $false
                # Ornate Gilded Brass Corner Bracket & Rivet Studs!
                Add-GiantMiter $els "brass_bracket_tr" @(1.5, 9.5, 13.0) @(9.0, 10.5, 13.5) @(5.25, 10.5, 13.25) 45 $true $false 80 68
                Add-GiantBrass $els "brass_corner_pin" @(2.5, 7.0, 13.0) @(3.5, 8.0, 13.5) 80 100
                Add-GiantBrass $els "brass_edge_pin"   @(8.5, 12.0, 13.0) @(9.5, 13.0, 13.5) 80 100
            }
        }

        # --- Master Tile (c2, r0): Polished Brass Engraved Nameplate (EXACT PLATE_Z = 13.0, PLATE_Y = 6.0!) ---
        if ($col -eq 2 -and $row -eq 0) {
            [void]$els.Add((Make-Elem "plate" @(0.0, 4.0, 13.0) @(16.0, 8.0, 13.5) ([ordered]@{
                north = FaceObj (Make-UV 0 112 32 8)
                east  = FaceObj (Make-UV 80 68 1 8)
                west  = FaceObj (Make-UV 80 68 1 8)
                up    = FaceObj (Make-UV 80 68 32 1)
                down  = FaceObj (Make-UV 80 68 32 1)
            })))
            Add-GiantBrass $els "plate_foot_l" @(13.0, 3.0, 13.0) @(15.0, 4.0, 13.5) 80 100
            Add-GiantBrass $els "plate_foot_r" @(1.0, 3.0, 13.0) @(3.0, 4.0, 13.5) 80 100
            Add-GiantBrass $els "plate_lip_mid" @(5.0, 3.5, 13.0) @(11.0, 4.0, 13.5) 80 68
        }

        # --- Top Center Tile (c2, r1): Ornate Gilded Brass Crown Crest Finial! ---
        if ($col -eq 2 -and $row -eq 1) {
            [void]$els.Add((Make-Elem "crest_plaque" @(3.0, 11.5, 13.0) @(13.0, 14.0, 13.5) ([ordered]@{
                north = FaceObj (Make-UV 82 87 20 5)
                east  = FaceObj (Make-UV 80 100 1 5)
                west  = FaceObj (Make-UV 80 100 1 5)
                up    = FaceObj (Make-UV 80 68 20 1)
                down  = FaceObj (Make-UV 80 100 20 1)
            })))
            Add-GiantBrass $els "crest_tab" @(6.0, 13.5, 13.5) @(10.0, 15.0, 14.0) 84 86
            Add-GiantBrass $els "crest_wing_l" @(13.0, 12.0, 13.0) @(14.5, 13.5, 13.5) 80 100
            Add-GiantBrass $els "crest_wing_r" @(1.5, 12.0, 13.0) @(3.0, 13.5, 13.5) 80 100
        }

        $tileName = "giant_fish_mount_c${col}_r${row}"
        $model = [ordered]@{
            parent = "minecraft:block/block"
            textures = [ordered]@{
                particle = "minecraft:block/dark_oak_planks"
                "0"      = "tomyen:block/giant_fish_mount_atlas"
            }
            elements = @($els)
        }
        Audit-Model $model $tileName
        Write-JsonUtf8 (Join-Path $ModOutDir "$tileName.json") $model
    }
}

Write-Host "ALL 13 FISH MOUNT MODELS BUILT & AUDITED WITH 0 VIOLATIONS!" -ForegroundColor Green
