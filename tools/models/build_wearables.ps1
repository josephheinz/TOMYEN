# ==============================================================================
# TOMYEN 3D Wearable Item Model Builder (Mojang Jappa / Create-Mod Tier)
# Builds 9 sculpted 3D item models + 6 crisp 128x128 atlases (strict 2.000 px/voxel):
#   1. neuralink_worn
#   2. neuralink_mk2_worn
#   3. armor_plate_level_1
#   4. armor_plate_level_2
#   5. armor_plate_level_3
#   6. plate_carrier
#   7. plate_carrier_plated_level_1
#   8. plate_carrier_plated_level_2
#   9. plate_carrier_plated_level_3
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$MODEL_DIR = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\item"
$TEX_DIR   = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"
New-Item -ItemType Directory -Force -Path $MODEL_DIR | Out-Null
New-Item -ItemType Directory -Force -Path $TEX_DIR   | Out-Null

# ------------------------------------------------------------------------------
# Local shelf packer for collision-free exact 2.000 px/voxel UV rects (128x128)
# ------------------------------------------------------------------------------
function New-Packer {
    param([int]$W = 128, [int]$H = 128, [int]$StartX = 0, [int]$StartY = 0)
    return @{
        bmp = (New-Atlas $W $H)
        W = $W; H = $H
        cx = $StartX; cy = $StartY; rowH = 0
        minX = $StartX
    }
}

function Pack-Rect($pk, [int]$rw, [int]$rh) {
    if ($rw -le 0) { $rw = 1 }
    if ($rh -le 0) { $rh = 1 }
    if (($pk.cx + $rw) -gt $pk.W) {
        $pk.cx = $pk.minX
        $pk.cy += $pk.rowH
        $pk.rowH = 0
    }
    if (($pk.cy + $rh) -gt $pk.H) {
        throw "Atlas overflow! Need ${rw}x${rh} at ($($pk.cx), $($pk.cy)) on $($pk.W)x$($pk.H)"
    }
    $x = $pk.cx; $y = $pk.cy
    $pk.cx += $rw
    if ($rh -gt $pk.rowH) { $pk.rowH = $rh }
    return @($x, $y, $rw, $rh)
}

function Round05([double]$v) { return [Math]::Round($v * 2.0) / 2.0 }

# Create a cube whose every enabled face automatically allocates its own exact 2px/vox painted rect
function Add-SculptBox {
    param(
        $pk,
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [string[]]$pal,
        [string]$tex = "#0",
        $rot = $null,
        [int]$light = 0,
        [double]$inflate = 0.0,
        [int]$seed = 1,
        [bool]$rivets = $false,
        [bool]$panelSeam = $false,
        [bool]$aoBottom = $false,
        [bool]$aoTop = $false,
        [bool]$softBevel = $true,
        [bool]$diagSheen = $true,
        [string[]]$skipFaces = @(),
        [hashtable]$faceOverrides = @{},
        [string]$mode = "plate"  # plate | vents | glow | screen | fabric | leather
    )
    $dx = Round05 ($to[0] - $from[0])
    $dy = Round05 ($to[1] - $from[1])
    $dz = Round05 ($to[2] - $from[2])
    if ($dx -le 0 -or $dy -le 0 -or $dz -le 0) {
        throw "Invalid box dims for ${name}: ${dx}x${dy}x${dz}"
    }
    $faces = [ordered]@{}
    foreach ($dir in @("north","south","east","west","up","down")) {
        if ($skipFaces -contains $dir) { continue }
        $fw = 0; $fh = 0
        switch ($dir) {
            "north" { $fw = $dx; $fh = $dy }
            "south" { $fw = $dx; $fh = $dy }
            "east"  { $fw = $dz; $fh = $dy }
            "west"  { $fw = $dz; $fh = $dy }
            "up"    { $fw = $dx; $fh = $dz }
            "down"  { $fw = $dx; $fh = $dz }
        }
        $pw = [int][Math]::Round($fw * 2.0)
        $ph = [int][Math]::Round($fh * 2.0)
        if ($faceOverrides.ContainsKey($dir)) {
            $ov = $faceOverrides[$dir]
            $faces[$dir] = FaceObj $ov.uv $ov.rot $ov.tex
            continue
        }
        $rect = Pack-Rect $pk $pw $ph
        $rx = $rect[0]; $ry = $rect[1]
        $sd = $seed + ($rx * 3 + $ry * 7) % 19
        switch ($mode) {
            "vents"  { Paint-Vents    $pk.bmp $rx $ry $pw $ph $pal $true }
            "glow"   { Paint-GlowCore $pk.bmp $rx $ry $pw $ph $pal }
            "screen" { Paint-Screen   $pk.bmp $rx $ry $pw $ph -scanlines ($ph -ge 4) }
            "fabric" { Paint-Fabric   $pk.bmp $rx $ry $pw $ph $pal -seed $sd -aoBottom $aoBottom -aoTop $aoTop }
            default  {
                Paint-JappaPlate $pk.bmp $rx $ry $pw $ph $pal -seed $sd -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop -diagSheen $diagSheen -softBevel $softBevel
            }
        }
        $faces[$dir] = FaceObj (Make-UV $rx $ry $pw $ph $pk.W $pk.H) 0 $tex
    }
    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

# Painterly Jappa cordura/kevlar tactical fabric with subtle ripstop weave (NO harsh borders / noise)
function Paint-Fabric {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 1, [bool]$aoBottom = $false, [bool]$aoTop = $false)
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
            $val = 2.0 + (0.5 - $v) * 0.5
            # Subtle woven ripstop crosshatch
            if (($i % 4 -eq 0) -or ($j % 4 -eq 0)) { $val -= 0.25 }
            if ((($i + $j) % 2) -eq 0) { $val += 0.14 } else { $val -= 0.12 }
            $val += ((SmoothHash $i $j $seed) - 0.5) * 0.55
            if ($rw -ge 3 -and $rh -ge 3) {
                if ($i -eq 0 -or $j -eq 0) { $val += 0.45 }
                if ($i -eq ($rw - 1) -or $j -eq ($rh - 1)) { $val -= 0.55 }
            }
            if ($aoBottom -and $j -ge ($rh - 2)) { $val -= if ($j -eq ($rh - 1)) { 0.85 } else { 0.4 } }
            if ($aoTop -and $j -le 1) { $val -= if ($j -eq 0) { 0.75 } else { 0.35 } }
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

function Paint-StampBitmap($bmp, [int]$ox, [int]$oy, [string[]]$rows, [hashtable]$cmap) {
    for ($r = 0; $r -lt $rows.Count; $r++) {
        $line = $rows[$r]
        for ($c = 0; $c -lt $line.Length; $c++) {
            $ch = [string]$line[$c]
            if ($cmap.ContainsKey($ch)) {
                Set-Px $bmp ($ox + $c) ($oy + $r) $cmap[$ch]
            }
        }
    }
}

function Save-ModelJson($model, [string]$path) {
    $json = $model | ConvertTo-Json -Depth 16
    [System.IO.File]::WriteAllText($path, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $path" -ForegroundColor Cyan
}

function Save-Atlas($bmp, [string]$path) {
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "Saved $path" -ForegroundColor DarkCyan
}

function Make-Rot([double[]]$origin, [string]$axis, [double]$angle) {
    return [ordered]@{ origin = $origin; axis = $axis; angle = $angle }
}

# Custom Palettes tailored for TOMYEN wearables (rich hue-shifted 5-tone Jappa ramps)
$PAL_TITANIUM_DARK = @("#1a1f29", "#2a3140", "#3d475c", "#566480", "#7787a6")
$PAL_TITANIUM_SLATE= @("#232b38", "#344052", "#4a5970", "#687a96", "#8ea1bd")
$PAL_GUNMETAL      = @("#1e2329", "#2f3640", "#454e5c", "#616c7d", "#8491a3")
$PAL_RUBBER_BLACK  = @("#121417", "#1c2026", "#272d36", "#353c47", "#464f5c")
$PAL_OBSIDIAN_CER  = @("#14121f", "#221e33", "#332c4a", "#494066", "#665a8a")
$PAL_CERAMIC_SLATE = @("#28303d", "#3c4759", "#55647a", "#7486a1", "#9ab0cc")
$PAL_GOLD_TRIM     = @("#5c3d10", "#8c6018", "#bd8a26", "#e6b845", "#fff09e")
$PAL_COPPER_WOUND  = @("#4d2216", "#7a3824", "#ab5235", "#d4764e", "#f2a479")
$PAL_CYAN_HOLO     = @("#105b66", "#1d99a6", "#3ed9db", "#96fff6", "#e6ffff")
$PAL_AMBER_BADGE   = @("#5c2a0b", "#964814", "#cc701f", "#f2a538", "#ffe896")
$PAL_RANGER_GREEN  = @("#20291b", "#313e29", "#46573a", "#60754f", "#7d9668")
$PAL_RANGER_DARK   = @("#161c12", "#222b1c", "#323f29", "#445438", "#586b4a")
$PAL_COYOTE_TAN    = @("#4a3824", "#6e5538", "#94754e", "#bd996a", "#dec092")
$PAL_CRIMSON_TAB   = @("#4f181c", "#78262a", "#a3383a", "#cc5550", "#e87e73")

# ==============================================================================
# 1. NEURALINK WORN (models/item/neuralink_worn.json)
#    Head box in display.head scale 1.6 is x:[4..12], y:[4..12], z:[4..12]
#    Front of face = -Z, Back of head = +Z
# ==============================================================================
Write-Host "`n=== Building neuralink_worn ===" -ForegroundColor Yellow
$pk1 = New-Packer 128 128
$els1 = New-Object System.Collections.ArrayList

# Occipital rear band (wrapping cleanly around z=12.0..12.5, x=4.5..11.5)
[void]$els1.Add((Add-SculptBox $pk1 "back_band" @(4.5, 6.5, 12.0) @(11.5, 7.5, 12.5) $PAL_TITANIUM_SLATE -seed 2 -panelSeam $true))
# Sculpted center occipital neural hub
[void]$els1.Add((Add-SculptBox $pk1 "occipital_hub" @(6.5, 6.0, 12.5) @(9.5, 8.0, 13.5) $PAL_TITANIUM_DARK -seed 3 -rivets $true))
# Top & bottom chamfered spines on occipital hub
[void]$els1.Add((Add-SculptBox $pk1 "occipital_top_bevel" @(7.0, 8.0, 12.0) @(9.0, 8.5, 13.0) $PAL_TITANIUM_SLATE -rot (Make-Rot @(8.0, 8.0, 12.5) "x" 22.5) -inflate (-0.008) -seed 4))
[void]$els1.Add((Add-SculptBox $pk1 "occipital_bot_bevel" @(7.0, 5.5, 12.0) @(9.0, 6.0, 13.0) $PAL_TITANIUM_SLATE -rot (Make-Rot @(8.0, 6.0, 12.5) "x" -22.5) -inflate (-0.008) -seed 5))
# Vent grille on occipital hub + glowing cyan status strip
[void]$els1.Add((Add-SculptBox $pk1 "occipital_vents" @(7.0, 6.5, 13.5) @(9.0, 7.0, 14.0) $PAL_GUNMETAL -mode "vents" -seed 6))
[void]$els1.Add((Add-SculptBox $pk1 "back_led" @(7.0, 7.0, 13.5) @(9.0, 7.5, 14.0) $PAL_CYAN_GLOW -mode "glow" -light 12 -seed 7))
# Small copper ground studs flanking rear hub
[void]$els1.Add((Add-SculptBox $pk1 "rear_copper_l" @(5.5, 6.5, 12.5) @(6.5, 7.5, 13.0) $PAL_COPPER_WOUND -seed 8))
[void]$els1.Add((Add-SculptBox $pk1 "rear_copper_r" @(9.5, 6.5, 12.5) @(10.5, 7.5, 13.0) $PAL_COPPER_WOUND -seed 9))

# Smooth angled corner sweeps curving around rear corners of head (left x=4, right x=12, z=12)
[void]$els1.Add((Add-SculptBox $pk1 "rear_corner_l" @(3.5, 6.5, 10.5) @(4.0, 7.5, 12.5) $PAL_TITANIUM_SLATE -rot (Make-Rot @(4.0, 7.0, 10.5) "y" 45) -inflate (-0.008) -seed 10))
[void]$els1.Add((Add-SculptBox $pk1 "rear_corner_r" @(12.0, 6.5, 10.5) @(12.5, 7.5, 12.5) $PAL_TITANIUM_SLATE -rot (Make-Rot @(12.0, 7.0, 10.5) "y" -45) -inflate (-0.008) -seed 11))

# --- LEFT STABILIZER EAR ARCH (x=3.0..4.0) ---
[void]$els1.Add((Add-SculptBox $pk1 "left_arm_rear" @(3.5, 6.5, 9.5) @(4.0, 7.5, 11.0) $PAL_TITANIUM_SLATE -seed 12))
[void]$els1.Add((Add-SculptBox $pk1 "left_arch_top" @(3.5, 8.0, 7.5) @(4.0, 8.5, 9.5) $PAL_TITANIUM_DARK -seed 13))
[void]$els1.Add((Add-SculptBox $pk1 "left_arch_back" @(3.5, 7.5, 9.5) @(4.0, 8.0, 10.5) $PAL_TITANIUM_DARK -rot (Make-Rot @(3.75, 8.0, 9.5) "x" -22.5) -inflate (-0.008) -seed 14))
[void]$els1.Add((Add-SculptBox $pk1 "left_pod" @(3.0, 6.0, 7.5) @(4.0, 8.0, 9.5) $PAL_TITANIUM_DARK -rivets $true -seed 15))
[void]$els1.Add((Add-SculptBox $pk1 "left_copper_disc" @(2.5, 6.5, 8.0) @(3.0, 7.5, 9.0) $PAL_COPPER_WOUND -seed 16))
[void]$els1.Add((Add-SculptBox $pk1 "left_copper_oct" @(2.5, 6.5, 8.0) @(3.0, 7.5, 9.0) $PAL_COPPER_WOUND -rot (Make-Rot @(2.75, 7.0, 8.5) "x" 45) -inflate (-0.008) -seed 17))
[void]$els1.Add((Add-SculptBox $pk1 "left_led" @(2.5, 6.75, 7.5) @(3.0, 7.25, 8.0) $PAL_CYAN_GLOW -mode "glow" -light 12 -seed 18))

# --- RIGHT HERO TEMPLE NEURAL INTERFACE (x=12.0..14.0) ---
[void]$els1.Add((Add-SculptBox $pk1 "right_arm_rear" @(12.0, 6.5, 10.0) @(12.5, 7.5, 11.0) $PAL_TITANIUM_SLATE -seed 19))
# Contoured slate-titanium curved ear arch sweeping smoothly over the right ear (+-22.5)
[void]$els1.Add((Add-SculptBox $pk1 "right_arch_rear" @(12.0, 7.5, 9.5) @(12.5, 8.0, 11.0) $PAL_TITANIUM_DARK -rot (Make-Rot @(12.25, 8.0, 9.5) "x" -22.5) -inflate (-0.008) -seed 20))
[void]$els1.Add((Add-SculptBox $pk1 "right_arch_top" @(12.0, 8.0, 7.5) @(12.5, 8.5, 9.5) $PAL_TITANIUM_SLATE -seed 21))
[void]$els1.Add((Add-SculptBox $pk1 "right_arch_front" @(12.0, 7.5, 6.5) @(12.5, 8.0, 7.5) $PAL_TITANIUM_DARK -rot (Make-Rot @(12.25, 8.0, 7.5) "x" 22.5) -inflate (-0.008) -seed 22))
# Main temple housing pod (clean x=12.0..13.0, z=7.0..10.0 — zero face sharing with right_arm_rear!)
[void]$els1.Add((Add-SculptBox $pk1 "right_pod" @(12.0, 6.0, 7.0) @(13.0, 8.0, 10.0) $PAL_TITANIUM_SLATE -rivets $true -panelSeam $true -seed 23))
[void]$els1.Add((Add-SculptBox $pk1 "right_pod_cap_top" @(12.5, 8.0, 7.5) @(13.0, 8.5, 9.5) $PAL_TITANIUM_DARK -seed 24))
[void]$els1.Add((Add-SculptBox $pk1 "right_pod_cap_bot" @(12.5, 5.5, 7.5) @(13.0, 6.0, 9.5) $PAL_TITANIUM_DARK -seed 25))
# Recessed copper temple contact disc (clean compact octagonal pair!)
[void]$els1.Add((Add-SculptBox $pk1 "right_copper_base" @(13.0, 6.25, 7.75) @(13.5, 7.75, 9.25) $PAL_COPPER_WOUND -seed 26))
[void]$els1.Add((Add-SculptBox $pk1 "right_copper_oct" @(13.0, 6.5, 8.0) @(13.5, 7.5, 9.0) $PAL_COPPER_WOUND -rot (Make-Rot @(13.25, 7.0, 8.5) "x" 45) -inflate (-0.008) -seed 27))
# Inner temple contact pad against skull (x=12.0)
[void]$els1.Add((Add-SculptBox $pk1 "right_temple_pad" @(12.0, 6.5, 6.0) @(12.5, 7.5, 7.0) $PAL_RUBBER_BLACK -seed 28))
# Glowing cyan neural status LED (light_emission: 12) + front sensor bar
[void]$els1.Add((Add-SculptBox $pk1 "right_led_center" @(13.5, 6.75, 8.25) @(14.0, 7.25, 8.75) $PAL_CYAN_GLOW -mode "glow" -light 12 -seed 29))
[void]$els1.Add((Add-SculptBox $pk1 "right_led_strip" @(12.5, 7.0, 6.5) @(13.0, 7.5, 7.0) $PAL_CYAN_GLOW -mode "glow" -light 12 -seed 30))
# Slim curved mic / sensor boom sweeping continuously down and forward to cheek (ZERO gap!)
[void]$els1.Add((Add-SculptBox $pk1 "boom_mount" @(12.5, 5.5, 6.5) @(13.0, 6.5, 7.5) $PAL_GUNMETAL -seed 31))
[void]$els1.Add((Add-SculptBox $pk1 "boom_arm_rear" @(12.5, 5.5, 4.0) @(13.0, 6.0, 6.5) $PAL_TITANIUM_DARK -rot (Make-Rot @(12.75, 5.75, 6.5) "x" -22.5) -inflate (-0.008) -seed 32))
[void]$els1.Add((Add-SculptBox $pk1 "boom_elbow" @(12.5, 4.5, 3.5) @(13.0, 5.5, 4.5) $PAL_GUNMETAL -seed 33))
[void]$els1.Add((Add-SculptBox $pk1 "boom_arm_front" @(11.0, 4.5, 3.0) @(13.0, 5.0, 3.5) $PAL_TITANIUM_SLATE -rot (Make-Rot @(12.75, 4.75, 3.25) "y" -22.5) -inflate (-0.008) -seed 34))
[void]$els1.Add((Add-SculptBox $pk1 "boom_mic_tip" @(10.5, 4.5, 2.5) @(11.5, 5.0, 3.0) $PAL_RUBBER_BLACK -seed 35))
[void]$els1.Add((Add-SculptBox $pk1 "boom_mic_led" @(10.0, 4.5, 2.5) @(10.5, 5.0, 3.0) $PAL_CYAN_GLOW -mode "glow" -light 12 -seed 36))
# Tiny sculpted antenna fin on rear-right pod
[void]$els1.Add((Add-SculptBox $pk1 "right_fin" @(12.5, 8.0, 9.5) @(13.0, 9.5, 10.0) $PAL_TITANIUM_SLATE -rot (Make-Rot @(12.75, 8.0, 9.75) "x" 22.5) -inflate (-0.008) -seed 37))
[void]$els1.Add((Add-SculptBox $pk1 "right_fin_tip" @(12.5, 9.0, 10.0) @(13.0, 9.5, 10.5) $PAL_COPPER_WOUND -seed 38))

$model1 = [ordered]@{
    credit = "TOMYEN Jappa 3D Remake - neuralink_worn"
    textures = [ordered]@{
        "0" = "tomyen:item/neuralink_worn_atlas"
        particle = "tomyen:item/neuralink_worn_atlas"
    }
    elements = @($els1)
    display = [ordered]@{
        head = [ordered]@{
            rotation = @(0, 0, 0)
            translation = @(0, 0, 0)
            scale = @(1.6, 1.6, 1.6)
        }
    }
}
Audit-Model $model1 "neuralink_worn"
Save-Atlas $pk1.bmp "$TEX_DIR\neuralink_worn_atlas.png"
Save-ModelJson $model1 "$MODEL_DIR\neuralink_worn.json"

# ==============================================================================
# 2. NEURALINK MK2 WORN (models/item/neuralink_mk2_worn.json)
#    Brushed dark-titanium & gold cranial halo, dual glowing cyan-gold
#    holographic eye monocle lens (light_emission: 14), twin copper rear coils!
# ==============================================================================
Write-Host "`n=== Building neuralink_mk2_worn ===" -ForegroundColor Yellow
$pk2 = New-Packer 128 128

# Reserve dedicated high-detail holographic monocle lens region (16x12 px? Wait: outer lens is 3x2 voxels = 6x4 px)
# Let's paint dedicated crisp cyan-gold reticle textures for the dual monocle lenses!
$holoOuterRect = @(0, 0, 6, 4)   # 3.0 x 2.0 voxels
$holoInnerRect = @(8, 0, 4, 2)   # 2.0 x 1.0 voxels
$pk2.cx = 0; $pk2.cy = 6; $pk2.rowH = 0

Paint-Screen $pk2.bmp 0 0 5 4 -bgDark "#0e3842" -bgMid "#1a6875" -sheen "#3bd9dc" -glowMid "#7df5ed" -glowHi "#e6ffff" -scanlines $false
Paint-StampBitmap $pk2.bmp 0 0 @(
    "GCCCG",
    "CWW.C",
    "C.GHC",
    "GCCCG"
) @{
    "G" = HexColor "#e6b845"
    "C" = HexColor "#4de6e6"
    "W" = HexColor "#e6ffff"
    "H" = HexColor "#96fff6"
}
Paint-StampBitmap $pk2.bmp 8 0 @(
    "GWWG",
    "CGGC"
) @{
    "G" = HexColor "#fff09e"
    "W" = HexColor "#e6ffff"
    "C" = HexColor "#4de6e6"
}

$els2 = New-Object System.Collections.ArrayList

# --- BROW HALO BAND (sweeping smoothly around forehead y=8.5..9.5, z=3.0..4.0) ---
[void]$els2.Add((Add-SculptBox $pk2 "brow_center" @(5.5, 8.5, 3.0) @(10.5, 9.5, 4.0) $PAL_TITANIUM_DARK -panelSeam $true -seed 1))
[void]$els2.Add((Add-SculptBox $pk2 "brow_gold_crest" @(6.5, 9.0, 2.5) @(9.5, 9.5, 3.0) $PAL_GOLD_TRIM -seed 2))
[void]$els2.Add((Add-SculptBox $pk2 "brow_crown_ridge" @(7.0, 9.5, 3.0) @(9.0, 10.0, 3.5) $PAL_TITANIUM_SLATE -rot (Make-Rot @(8.0, 9.5, 3.25) "x" 22.5) -inflate (-0.008) -seed 3))
# Center glowing cyan-gold forehead diamond node
[void]$els2.Add((Add-SculptBox $pk2 "brow_node" @(7.5, 8.5, 2.5) @(8.5, 9.0, 3.0) $PAL_CYAN_HOLO -mode "glow" -light 14 -seed 4))
# Gold brow trim flanks
[void]$els2.Add((Add-SculptBox $pk2 "brow_wing_l" @(3.5, 8.5, 3.5) @(5.5, 9.5, 4.0) $PAL_TITANIUM_DARK -rot (Make-Rot @(5.5, 9.0, 3.75) "y" 22.5) -inflate (-0.008) -seed 5))
[void]$els2.Add((Add-SculptBox $pk2 "brow_wing_r" @(10.5, 8.5, 3.5) @(12.5, 9.5, 4.0) $PAL_TITANIUM_DARK -rot (Make-Rot @(10.5, 9.0, 3.75) "y" -22.5) -inflate (-0.008) -seed 6))
[void]$els2.Add((Add-SculptBox $pk2 "brow_gold_l" @(4.0, 9.0, 3.0) @(5.5, 9.5, 3.5) $PAL_GOLD_TRIM -rot (Make-Rot @(5.5, 9.25, 3.5) "y" 22.5) -inflate (-0.008) -seed 7))
[void]$els2.Add((Add-SculptBox $pk2 "brow_gold_r" @(10.5, 9.0, 3.0) @(12.0, 9.5, 3.5) $PAL_GOLD_TRIM -rot (Make-Rot @(10.5, 9.25, 3.5) "y" -22.5) -inflate (-0.008) -seed 8))
# Angled corner transition sweeps (45 deg) tucking cleanly into temple rails
[void]$els2.Add((Add-SculptBox $pk2 "front_corner_l" @(3.5, 8.0, 4.0) @(4.0, 8.5, 5.5) $PAL_TITANIUM_DARK -rot (Make-Rot @(3.75, 8.25, 4.75) "y" -45) -inflate (-0.008) -seed 9))
[void]$els2.Add((Add-SculptBox $pk2 "front_corner_r" @(12.0, 8.0, 4.0) @(12.5, 8.5, 5.5) $PAL_TITANIUM_DARK -rot (Make-Rot @(12.25, 8.25, 4.75) "y" 45) -inflate (-0.008) -seed 10))

# --- SIDE TEMPLE ARMS & GOLD RAILS (separated cleanly vertically — ZERO z-fighting!) ---
[void]$els2.Add((Add-SculptBox $pk2 "temple_arm_l" @(3.5, 7.5, 5.0) @(4.0, 8.0, 11.5) $PAL_TITANIUM_DARK -seed 11))
[void]$els2.Add((Add-SculptBox $pk2 "temple_rail_l" @(3.0, 8.0, 5.5) @(4.0, 8.5, 11.0) $PAL_GOLD_TRIM -seed 12))
[void]$els2.Add((Add-SculptBox $pk2 "temple_arm_r" @(12.0, 7.5, 5.0) @(12.5, 8.0, 11.5) $PAL_TITANIUM_DARK -seed 13))
[void]$els2.Add((Add-SculptBox $pk2 "temple_rail_r" @(12.0, 8.0, 5.5) @(13.0, 8.5, 11.0) $PAL_GOLD_TRIM -seed 14))

# Side ear pods with octagonal gold contact discs
[void]$els2.Add((Add-SculptBox $pk2 "pod_l" @(3.0, 6.5, 7.5) @(3.5, 8.5, 10.0) $PAL_TITANIUM_SLATE -rivets $true -seed 15))
[void]$els2.Add((Add-SculptBox $pk2 "disc_l" @(2.5, 6.75, 8.0) @(3.0, 8.25, 9.5) $PAL_GOLD_TRIM -seed 16))
[void]$els2.Add((Add-SculptBox $pk2 "disc_l_oct" @(2.5, 6.75, 8.0) @(3.0, 8.25, 9.5) $PAL_GOLD_TRIM -rot (Make-Rot @(2.75, 7.5, 8.75) "x" 45) -inflate (-0.008) -seed 17))
[void]$els2.Add((Add-SculptBox $pk2 "pod_l_led" @(2.0, 7.25, 8.5) @(2.5, 7.75, 9.0) $PAL_CYAN_HOLO -mode "glow" -light 14 -seed 18))

[void]$els2.Add((Add-SculptBox $pk2 "pod_r" @(12.5, 6.5, 7.5) @(13.0, 8.5, 10.0) $PAL_TITANIUM_SLATE -rivets $true -seed 19))
[void]$els2.Add((Add-SculptBox $pk2 "disc_r" @(13.0, 6.75, 8.0) @(13.5, 8.25, 9.5) $PAL_GOLD_TRIM -seed 20))
[void]$els2.Add((Add-SculptBox $pk2 "disc_r_oct" @(13.0, 6.75, 8.0) @(13.5, 8.25, 9.5) $PAL_GOLD_TRIM -rot (Make-Rot @(13.25, 7.5, 8.75) "x" 45) -inflate (-0.008) -seed 21))
[void]$els2.Add((Add-SculptBox $pk2 "pod_r_led" @(13.5, 7.25, 8.5) @(14.0, 7.75, 9.0) $PAL_CYAN_HOLO -mode "glow" -light 14 -seed 22))
# Right forward holo-emitter barrel aimed at the monocle
[void]$els2.Add((Add-SculptBox $pk2 "emitter_arm" @(12.5, 7.0, 5.0) @(13.0, 7.5, 7.5) $PAL_TITANIUM_DARK -seed 23))
[void]$els2.Add((Add-SculptBox $pk2 "emitter_tip" @(12.0, 7.0, 4.5) @(13.0, 7.5, 5.0) $PAL_CYAN_HOLO -mode "glow" -light 14 -seed 24))

# --- DUAL GLOWING CYAN-GOLD HOLOGRAPHIC EYE MONOCLE LENS (light_emission: 14) ---
# Articulated gold mounting bracket dropping from right brow (zero overlapping faces!)
[void]$els2.Add((Add-SculptBox $pk2 "monocle_hinge" @(10.5, 8.0, 3.0) @(11.5, 8.5, 3.5) $PAL_GOLD_TRIM -seed 25))
[void]$els2.Add((Add-SculptBox $pk2 "monocle_frame_top" @(8.5, 8.0, 2.5) @(11.5, 8.5, 3.0) $PAL_GOLD_TRIM -seed 26))
[void]$els2.Add((Add-SculptBox $pk2 "monocle_frame_r" @(11.0, 6.0, 2.5) @(11.5, 8.0, 3.0) $PAL_TITANIUM_DARK -seed 27))
# Outer holographic monocle lens (2.5x2 voxels = 5x4 px, clean beside monocle_frame_r!)
$outerUV = Make-UV 0 0 5 4
[void]$els2.Add((Add-SculptBox $pk2 "monocle_lens_outer" @(8.5, 6.0, 2.5) @(11.0, 8.0, 3.0) $PAL_CYAN_HOLO -mode "glow" -light 14 -faceOverrides @{
    north = @{ uv = $outerUV; rot = 0; tex = "#0" }
    south = @{ uv = $outerUV; rot = 0; tex = "#0" }
} -seed 28))
# Inner floating secondary holographic sub-lens (angled -22.5 Y slightly outward for dual-layer sci-fi look!)
$innerUV = Make-UV 8 0 4 2
[void]$els2.Add((Add-SculptBox $pk2 "monocle_lens_inner" @(9.0, 6.5, 2.0) @(11.0, 7.5, 2.5) $PAL_CYAN_HOLO -mode "glow" -light 14 -rot (Make-Rot @(10.0, 7.0, 2.25) "x" -22.5) -inflate (-0.008) -faceOverrides @{
    north = @{ uv = $innerUV; rot = 0; tex = "#0" }
    south = @{ uv = $innerUV; rot = 0; tex = "#0" }
} -seed 29))

# --- REAR OCCIPITAL ARCH & TWIN COPPER NEURAL COILS ---
[void]$els2.Add((Add-SculptBox $pk2 "rear_corner_l" @(3.5, 7.5, 10.5) @(4.0, 8.5, 12.5) $PAL_TITANIUM_DARK -rot (Make-Rot @(4.0, 8.0, 10.5) "y" 45) -inflate (-0.008) -seed 30))
[void]$els2.Add((Add-SculptBox $pk2 "rear_corner_r" @(12.0, 7.5, 10.5) @(12.5, 8.5, 12.5) $PAL_TITANIUM_DARK -rot (Make-Rot @(12.0, 8.0, 10.5) "y" -45) -inflate (-0.008) -seed 31))
[void]$els2.Add((Add-SculptBox $pk2 "rear_band" @(4.5, 7.5, 12.0) @(11.5, 8.5, 12.5) $PAL_TITANIUM_DARK -panelSeam $true -seed 32))
[void]$els2.Add((Add-SculptBox $pk2 "rear_spine" @(6.5, 6.5, 12.5) @(9.5, 9.0, 13.0) $PAL_TITANIUM_SLATE -rivets $true -seed 33))
[void]$els2.Add((Add-SculptBox $pk2 "rear_gold_chevron" @(7.0, 8.5, 13.0) @(9.0, 9.0, 13.5) $PAL_GOLD_TRIM -seed 34))
[void]$els2.Add((Add-SculptBox $pk2 "rear_vents" @(7.0, 7.0, 13.0) @(9.0, 8.0, 13.5) $PAL_GUNMETAL -mode "vents" -seed 35))
[void]$els2.Add((Add-SculptBox $pk2 "rear_core_led" @(7.5, 7.5, 13.5) @(8.5, 8.0, 14.0) $PAL_CYAN_HOLO -mode "glow" -light 14 -seed 36))

# Twin Copper Rear Neural Coils (left x=5..6, right x=10..11)
foreach ($side in @(@("l", 5.0, 1), @("r", 10.0, -1))) {
    $sn = $side[0]; $cx0 = [double]$side[1]; $sgn = [int]$side[2]
    # Top/bottom dark-titanium & gold spool end-caps
    [void]$els2.Add((Add-SculptBox $pk2 "coil_${sn}_botcap" @($cx0, 6.0, 12.5) @(($cx0+1.5), 6.5, 14.0) $PAL_GOLD_TRIM -seed 40))
    [void]$els2.Add((Add-SculptBox $pk2 "coil_${sn}_topcap" @($cx0, 9.0, 12.5) @(($cx0+1.5), 9.5, 14.0) $PAL_GOLD_TRIM -seed 41))
    # Stacked wound copper induction rings with glowing cyan filament core between them!
    [void]$els2.Add((Add-SculptBox $pk2 "coil_${sn}_wind1" @($cx0, 6.5, 12.5) @(($cx0+1.5), 7.0, 14.0) $PAL_COPPER_WOUND -seed 42))
    [void]$els2.Add((Add-SculptBox $pk2 "coil_${sn}_glow1" @(($cx0+0.25), 7.0, 12.75) @(($cx0+1.25), 7.5, 13.75) $PAL_CYAN_HOLO -mode "glow" -light 14 -seed 43))
    [void]$els2.Add((Add-SculptBox $pk2 "coil_${sn}_wind2" @($cx0, 7.5, 12.5) @(($cx0+1.5), 8.0, 14.0) $PAL_COPPER_WOUND -seed 44))
    [void]$els2.Add((Add-SculptBox $pk2 "coil_${sn}_glow2" @(($cx0+0.25), 8.0, 12.75) @(($cx0+1.25), 8.5, 13.75) $PAL_CYAN_HOLO -mode "glow" -light 14 -seed 45))
    [void]$els2.Add((Add-SculptBox $pk2 "coil_${sn}_wind3" @($cx0, 8.5, 12.5) @(($cx0+1.5), 9.0, 14.0) $PAL_COPPER_WOUND -seed 46))
    # Angled upper conduit fin sweeping upward (+22.5 X backward!)
    [void]$els2.Add((Add-SculptBox $pk2 "coil_${sn}_fin" @(($cx0+0.5), 9.5, 13.0) @(($cx0+1.0), 11.0, 13.5) $PAL_COPPER_WOUND -rot (Make-Rot @(($cx0+0.75), 9.5, 13.25) "x" 22.5) -inflate (-0.008) -seed 47))
}

$model2 = [ordered]@{
    credit = "TOMYEN Jappa 3D Remake - neuralink_mk2_worn"
    textures = [ordered]@{
        "0" = "tomyen:item/neuralink_mk2_worn_atlas"
        particle = "tomyen:item/neuralink_mk2_worn_atlas"
    }
    elements = @($els2)
    display = [ordered]@{
        head = [ordered]@{
            rotation = @(0, 0, 0)
            translation = @(0, 0, 0)
            scale = @(1.6, 1.6, 1.6)
        }
    }
}
Audit-Model $model2 "neuralink_mk2_worn"
Save-Atlas $pk2.bmp "$TEX_DIR\neuralink_mk2_worn_atlas.png"
Save-ModelJson $model2 "$MODEL_DIR\neuralink_mk2_worn.json"

# ==============================================================================
# 3, 4, 5. ARMOR PLATES (Level 1, 2, 3)
#   True SAPI Shooter's-Cut angled steel / ceramic / obsidian trauma plates
#   with +-45 deg top shoulder chamfers and crisp stamped I / II / III badges!
# ==============================================================================
function Get-PlateDisplay {
    return [ordered]@{
        gui = [ordered]@{ rotation = @(15, -25, 0); translation = @(0, 0, 0); scale = @(0.9, 0.9, 0.9) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(1, 1, 1) }
        thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 1.5); scale = @(0.55, 0.55, 0.55) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 1.5); scale = @(0.55, 0.55, 0.55) }
        firstperson_righthand = [ordered]@{ rotation = @(0, -25, 0); translation = @(1, 3, 0); scale = @(0.6, 0.6, 0.6) }
        firstperson_lefthand  = [ordered]@{ rotation = @(0, -25, 0); translation = @(1, 3, 0); scale = @(0.6, 0.6, 0.6) }
    }
}

function Build-ArmorPlate {
    param(
        [int]$level,
        [string]$id,
        [string[]]$bodyPal,
        [string[]]$trimPal,
        [string[]]$accentPal,
        [double]$thickness,     # 1.0, 1.5, 2.0
        [bool]$addRibs = $false,
        [bool]$addSeal = $false,
        [bool]$addStrikeBevel = $false
    )
    Write-Host "`n=== Building $id ===" -ForegroundColor Yellow
    $pk = New-Packer 128 128
    # Reserve (0,0)-(20,16) for main lower front/back painted face (10x7.5 -> 20x15 px)
    $pk.cx = 0; $pk.cy = 18; $pk.rowH = 0

    $z0 = 8.0 - ($thickness / 2.0)
    $z1 = 8.0 + ($thickness / 2.0)

    # Paint bespoke 20x15 hero front/back face (clean Jappa plate + rivets + Roman numeral badge!)
    Paint-JappaPlate $pk.bmp 0 0 20 15 $bodyPal -seed ($level * 17 + 5) -panelSeam $false -rivets $false -softBevel $true
    $cTrimD = HexColor $trimPal[0]; $cTrimM = HexColor $trimPal[2]; $cTrimH = HexColor $trimPal[3]
    $cAccD  = HexColor $accentPal[0]; $cAccM = HexColor $accentPal[2]; $cAccH = HexColor $accentPal[4]
    $cDark  = HexColor $bodyPal[0]; $cHi = HexColor $bodyPal[4]
    # Subtle inner armor panel bevel border (soft 1-step, NOT black!)
    for ($i = 1; $i -lt 19; $i++) {
        Set-Px $pk.bmp $i 1 $cHi
        Set-Px $pk.bmp $i 13 $cDark
    }
    for ($j = 1; $j -lt 14; $j++) {
        Set-Px $pk.bmp 1 $j $cHi
        Set-Px $pk.bmp 18 $j $cDark
    }
    if ($level -eq 1) {
        # Horizontal pressed steel structural ribs
        foreach ($ry in @(3, 11)) {
            for ($i = 2; $i -lt 18; $i++) { Set-Px $pk.bmp $i $ry $cDark; Set-Px $pk.bmp $i ($ry+1) $cHi }
        }
        # Stamped "I" badge (centered at x=10, y=7)
        Paint-StampBitmap $pk.bmp 7 4 @(
            "######",
            "..HH..",
            "..MM..",
            "..MM..",
            "..MM..",
            "..MM..",
            "######"
        ) @{ "#" = $cAccH; "H" = $cAccH; "M" = $cAccM }
    } elseif ($level -eq 2) {
        # Subtle chevron stress-relief panel lines + corner brass/gold rivets
        foreach ($pt in @(@(2,2),@(17,2),@(2,12),@(17,12),@(2,7),@(17,7))) {
            Set-Px $pk.bmp $pt[0] $pt[1] $cAccM
            Set-Px $pk.bmp ($pt[0]) ($pt[1]+1) $cAccD
        }
        # Subtle slate horizontal channels
        for ($i = 3; $i -lt 17; $i++) {
            Set-Px $pk.bmp $i 3 $cDark
            Set-Px $pk.bmp $i 11 $cDark
        }
        # Crisp "II" stencil badge
        Paint-StampBitmap $pk.bmp 6 4 @(
            "########",
            ".HH..HH.",
            ".MM..MM.",
            ".MM..MM.",
            ".MM..MM.",
            ".MM..MM.",
            "########"
        ) @{ "#" = $cAccH; "H" = $cAccH; "M" = $cAccM }
    } else {
        # Level 3: obsidian-ceramic diagonal hex reinforcement lines + amber/gold "III" mark
        for ($k = 0; $k -lt 5; $k++) {
            Set-Px $pk.bmp (2+$k) (6-$k) $cTrimH
            Set-Px $pk.bmp (17-$k) (6-$k) $cTrimH
            Set-Px $pk.bmp (2+$k) (8+$k) $cTrimD
            Set-Px $pk.bmp (17-$k) (8+$k) $cTrimD
        }
        # Cyan shock-dispersal seal line below badge
        for ($i = 5; $i -lt 15; $i++) {
            Set-Px $pk.bmp $i 12 (HexColor "#1d99a6")
            if ($i -ge 7 -and $i -le 12) { Set-Px $pk.bmp $i 12 (HexColor "#7df5ed") }
        }
        # Crisp amber/gold "III" mark
        Paint-StampBitmap $pk.bmp 5 4 @(
            "##########",
            ".HH.HH.HH.",
            ".MM.MM.MM.",
            ".MM.MM.MM.",
            ".MM.MM.MM.",
            ".MM.MM.MM.",
            "##########"
        ) @{ "#" = $cAccH; "H" = $cAccH; "M" = $cAccM }
    }
    $heroFaceUV = Make-UV 0 0 20 15

    # Paint dedicated 10x4 top shoulder crest region for peeking plate in carrier too!
    Paint-JappaPlate $pk.bmp 22 0 10 4 $bodyPal -seed ($level * 23) -softBevel $true
    if ($level -eq 3) {
        for ($i = 25; $i -lt 29; $i++) { Set-Px $pk.bmp $i 2 (HexColor "#7df5ed") }
    } elseif ($level -eq 2) {
        Set-Px $pk.bmp 23 1 $cAccH; Set-Px $pk.bmp 30 1 $cAccH
    }
    $topFaceUV = Make-UV 22 0 10 4

    $els = New-Object System.Collections.ArrayList

    # Core lower torso ballistic slab (10 x 7.5 voxels)
    [void]$els.Add((Add-SculptBox $pk "body_lower" @(3.0, 2.5, $z0) @(13.0, 10.0, $z1) $bodyPal -faceOverrides @{
        north = @{ uv = $heroFaceUV; rot = 0; tex = "#0" }
        south = @{ uv = $heroFaceUV; rot = 0; tex = "#0" }
    } -seed ($level * 10 + 1)))

    # Tapered upper torso filler core (no holes behind +-45 deg shooter's cuts!)
    [void]$els.Add((Add-SculptBox $pk "body_upper_mid" @(4.0, 10.0, $z0) @(12.0, 12.0, $z1) $bodyPal -seed ($level * 10 + 2)))
    [void]$els.Add((Add-SculptBox $pk "body_upper_top" @(5.5, 12.0, $z0) @(10.5, 13.5, $z1) $bodyPal -faceOverrides @{
        north = @{ uv = (Make-UV 22 0 10 3); rot = 0; tex = "#0" }
        south = @{ uv = (Make-UV 22 0 10 3); rot = 0; tex = "#0" }
    } -seed ($level * 10 + 3)))

    # Anti-spall / Titanium perimeter edge trim (bottom + left/right sides + top crown)
    $sideBotY = if ($addStrikeBevel) { 4.0 } else { 2.5 }
    $sideH    = 10.0 - $sideBotY
    [void]$els.Add((Add-SculptBox $pk "trim_bot" @(3.0, 2.0, $z0) @(13.0, 2.5, $z1) $trimPal -seed ($level * 10 + 4)))
    [void]$els.Add((Add-SculptBox $pk "trim_left" @(2.5, $sideBotY, $z0) @(3.0, 10.0, $z1) $trimPal -seed ($level * 10 + 5)))
    [void]$els.Add((Add-SculptBox $pk "trim_right" @(13.0, $sideBotY, $z0) @(13.5, 10.0, $z1) $trimPal -seed ($level * 10 + 6)))
    [void]$els.Add((Add-SculptBox $pk "trim_top" @(5.5, 13.5, $z0) @(10.5, 14.0, $z1) $trimPal -seed ($level * 10 + 7)))

    # TRUE +-45 deg Shooter's-Cut Angled Shoulders meeting flat crown cleanly!
    [void]$els.Add((Add-SculptBox $pk "chamfer_left" @(2.5, 9.5, $z0) @(3.5, 15.0, $z1) $trimPal -rot (Make-Rot @(3.0, 10.0, 8.0) "z" -45) -inflate (-0.008) -seed ($level * 10 + 8)))
    [void]$els.Add((Add-SculptBox $pk "chamfer_right" @(12.5, 9.5, $z0) @(13.5, 15.0, $z1) $trimPal -rot (Make-Rot @(13.0, 10.0, 8.0) "z" 45) -inflate (-0.008) -seed ($level * 10 + 9)))

    # Subtle curved multi-hit upper lip angled backward
    [void]$els.Add((Add-SculptBox $pk "top_lip_front" @(6.0, 13.5, ($z0-0.5)) @(10.0, 14.0, $z0) $trimPal -rot (Make-Rot @(8.0, 13.5, $z0) "x" 22.5) -inflate (-0.008) -seed ($level * 10 + 10)))

    if ($addRibs) {
        # Level II: raised slate-titanium flank reinforcement ribs + gold corner rivets
        [void]$els.Add((Add-SculptBox $pk "rib_l_n" @(3.5, 3.5, ($z0-0.5)) @(4.5, 9.0, $z0) $trimPal -rivets $true -seed 51))
        [void]$els.Add((Add-SculptBox $pk "rib_r_n" @(11.5, 3.5, ($z0-0.5)) @(12.5, 9.0, $z0) $trimPal -rivets $true -seed 52))
        [void]$els.Add((Add-SculptBox $pk "rib_l_s" @(3.5, 3.5, $z1) @(4.5, 9.0, ($z1+0.5)) $trimPal -rivets $true -seed 53))
        [void]$els.Add((Add-SculptBox $pk "rib_r_s" @(11.5, 3.5, $z1) @(12.5, 9.0, ($z1+0.5)) $trimPal -rivets $true -seed 54))
        [void]$els.Add((Add-SculptBox $pk "rivet_top_l" @(5.0, 11.0, ($z0-0.5)) @(5.5, 11.5, $z0) $accentPal -seed 55))
        [void]$els.Add((Add-SculptBox $pk "rivet_top_r" @(10.5, 11.0, ($z0-0.5)) @(11.0, 11.5, $z0) $accentPal -seed 56))
        [void]$els.Add((Add-SculptBox $pk "rivet_top_l_s" @(5.0, 11.0, $z1) @(5.5, 11.5, ($z1+0.5)) $accentPal -seed 57))
        [void]$els.Add((Add-SculptBox $pk "rivet_top_r_s" @(10.5, 11.0, $z1) @(11.0, 11.5, ($z1+0.5)) $accentPal -seed 58))
    }

    if ($addStrikeBevel) {
        # Level III: heavy raised titanium diagonal reinforcement gussets + lower trauma bumper (ZERO z-fighting!)
        [void]$els.Add((Add-SculptBox $pk "strike_bump_bot_n" @(3.5, 2.5, ($z0-0.5)) @(12.5, 3.5, $z0) $trimPal -seed 61))
        [void]$els.Add((Add-SculptBox $pk "strike_bump_bot_s" @(3.5, 2.5, $z1) @(12.5, 3.5, ($z1+0.5)) $trimPal -seed 62))
        # Diagonal upper chest reinforcement ridges (+-45 deg Z)
        [void]$els.Add((Add-SculptBox $pk "diag_l_n" @(4.0, 9.0, ($z0-0.5)) @(5.0, 12.0, $z0) $trimPal -rot (Make-Rot @(4.5, 9.0, ($z0-0.25)) "z" -45) -inflate (-0.008) -seed 63))
        [void]$els.Add((Add-SculptBox $pk "diag_r_n" @(11.0, 9.0, ($z0-0.5)) @(12.0, 12.0, $z0) $trimPal -rot (Make-Rot @(11.5, 9.0, ($z0-0.25)) "z" 45) -inflate (-0.008) -seed 64))
        [void]$els.Add((Add-SculptBox $pk "diag_l_s" @(4.0, 9.0, $z1) @(5.0, 12.0, ($z1+0.5)) $trimPal -rot (Make-Rot @(4.5, 9.0, ($z1+0.25)) "z" -45) -inflate (-0.008) -seed 65))
        [void]$els.Add((Add-SculptBox $pk "diag_r_s" @(11.0, 9.0, $z1) @(12.0, 12.0, ($z1+0.5)) $trimPal -rot (Make-Rot @(11.5, 9.0, ($z1+0.25)) "z" 45) -inflate (-0.008) -seed 66))
        # Amber/gold corner clamp brackets + raised top crown latch (cleanly separated from trim_top!)
        [void]$els.Add((Add-SculptBox $pk "clamp_bl" @(2.5, 2.5, ($z0-0.5)) @(3.5, 4.0, ($z1+0.5)) $accentPal -seed 67))
        [void]$els.Add((Add-SculptBox $pk "clamp_br" @(12.5, 2.5, ($z0-0.5)) @(13.5, 4.0, ($z1+0.5)) $accentPal -seed 68))
        [void]$els.Add((Add-SculptBox $pk "clamp_top" @(7.0, 14.0, ($z0-0.5)) @(9.0, 14.5, ($z1+0.5)) $accentPal -seed 69))
    }

    if ($addSeal) {
        # Subtle glowing cyan shock-dispersal seal nested cleanly ABOVE lower bumper (zero overlap!)
        [void]$els.Add((Add-SculptBox $pk "shock_seal_n" @(6.5, 3.5, ($z0-0.5)) @(9.5, 4.0, $z0) $PAL_CYAN_HOLO -mode "glow" -light 10 -seed 70))
        [void]$els.Add((Add-SculptBox $pk "shock_seal_s" @(6.5, 3.5, $z1) @(9.5, 4.0, ($z1+0.5)) $PAL_CYAN_HOLO -mode "glow" -light 10 -seed 71))
        [void]$els.Add((Add-SculptBox $pk "shock_pip_top" @(7.5, 11.5, ($z0-0.5)) @(8.5, 12.0, ($z1+0.5)) $PAL_CYAN_HOLO -mode "glow" -light 10 -seed 72))
    }

    $model = [ordered]@{
        credit = "TOMYEN Jappa 3D Remake - $id"
        textures = [ordered]@{
            "0" = "tomyen:item/${id}_atlas"
            particle = "tomyen:item/${id}_atlas"
        }
        elements = @($els)
        display = Get-PlateDisplay
    }
    Audit-Model $model $id
    Save-Atlas $pk.bmp "$TEX_DIR\${id}_atlas.png"
    Save-ModelJson $model "$MODEL_DIR\$id.json"
}

Build-ArmorPlate -level 1 -id "armor_plate_level_1" -bodyPal $PAL_GUNMETAL      -trimPal $PAL_RUBBER_BLACK -accentPal $PAL_STEEL_BRIGHT -thickness 1.0
Build-ArmorPlate -level 2 -id "armor_plate_level_2" -bodyPal $PAL_CERAMIC_SLATE -trimPal $PAL_TITANIUM_SLATE -accentPal $PAL_GOLD_TRIM -thickness 1.5 -addRibs $true
Build-ArmorPlate -level 3 -id "armor_plate_level_3" -bodyPal $PAL_OBSIDIAN_CER  -trimPal $PAL_TITANIUM_SLATE -accentPal $PAL_AMBER_BADGE -thickness 2.0 -addStrikeBevel $true -addSeal $true

# ==============================================================================
# 6, 7, 8, 9. PLATE CARRIER (+ plated level 1 / 2 / 3 variants)
#   Front faces +Z (South) matching original display.gui / fixed orientation!
#   Back (with tactical drag handle) faces -Z (North).
# ==============================================================================
Write-Host "`n=== Building plate_carrier family ===" -ForegroundColor Yellow
$pkC = New-Packer 128 128

# Reserve dedicated high-detail front velcro/MOLLE/pouch face regions
# Front admin velcro patch: 6.0 x 2.0 voxels = 12 x 4 px at (0,0)
Paint-Fabric $pkC.bmp 0 0 12 4 $PAL_COYOTE_TAN -seed 77
for ($i = 0; $i -lt 12; $i++) {
    Set-Px $pkC.bmp $i 0 (HexColor "#4a3824")
    Set-Px $pkC.bmp $i 3 (HexColor "#4a3824")
}
# Tiny US-flag / unit patch accent on left of velcro strip
Set-Px $pkC.bmp 2 1 (HexColor "#a3383a"); Set-Px $pkC.bmp 3 1 (HexColor "#365f9e")
Set-Px $pkC.bmp 2 2 (HexColor "#dec092"); Set-Px $pkC.bmp 3 2 (HexColor "#a3383a")
# Subtle dark loop stitching dots on right
Set-Px $pkC.bmp 8 1 (HexColor "#6e5538"); Set-Px $pkC.bmp 10 2 (HexColor "#6e5538")
$velcroUV = Make-UV 0 0 12 4

# MOLLE panel 8.0 x 4.0 voxels = 16 x 8 px at (14,0)
Paint-Fabric $pkC.bmp 14 0 16 8 $PAL_RANGER_GREEN -seed 88
$cLoop = HexColor "#60754f"; $cChan = HexColor "#161c12"; $cBar = HexColor "#20291b"
foreach ($my in @(1, 4, 6)) {
    for ($i = 0; $i -lt 16; $i++) {
        Set-Px $pkC.bmp (14+$i) $my $cLoop
        if (($my + 1) -lt 8) { Set-Px $pkC.bmp (14+$i) ($my+1) $cChan }
        if ($i % 4 -eq 0) { Set-Px $pkC.bmp (14+$i) $my $cBar }
    }
}
$molleUV = Make-UV 14 0 16 8

# Triple mag pouch front face: 8.0 x 3.5 voxels = 16 x 7 px at (32,0)
Paint-Fabric $pkC.bmp 32 0 16 7 $PAL_RANGER_DARK -seed 99
foreach ($px in @(32, 37, 42)) {
    Paint-Fabric $pkC.bmp $px 0 5 7 $PAL_RANGER_GREEN -seed ($px)
    # Coyote retention bungee tab centered on each mag pouch
    Set-Px $pkC.bmp ($px+2) 0 (HexColor "#bd996a")
    Set-Px $pkC.bmp ($px+2) 1 (HexColor "#94754e")
    Set-Px $pkC.bmp ($px+2) 2 (HexColor "#dec092")
    # Vertical seam shadow
    for ($j = 0; $j -lt 7; $j++) { Set-Px $pkC.bmp ($px+4) $j (HexColor "#161c12") }
}
$magUV = Make-UV 32 0 16 7

$pkC.cx = 0; $pkC.cy = 10; $pkC.rowH = 0

$elsC = New-Object System.Collections.ArrayList

# --- FRONT TORSO PANEL (facing +Z South!) ---
[void]$elsC.Add((Add-SculptBox $pkC "front_panel_main" @(3.0, 1.5, 10.0) @(13.0, 10.5, 11.0) $PAL_RANGER_GREEN -mode "fabric" -aoBottom $true -seed 1))
[void]$elsC.Add((Add-SculptBox $pkC "front_panel_upper" @(3.5, 10.5, 10.0) @(12.5, 11.5, 11.0) $PAL_RANGER_GREEN -mode "fabric" -seed 2))
# Angled lower chest trim bevel
[void]$elsC.Add((Add-SculptBox $pkC "front_bot_hem" @(3.5, 1.0, 10.0) @(12.5, 1.5, 11.0) $PAL_RANGER_DARK -mode "fabric" -seed 3))
# Trauma pocket collar lip (front +Z) framing the plate slot (narrowed cleanly between shoulder clasps!)
[void]$elsC.Add((Add-SculptBox $pkC "front_pocket_lip" @(5.0, 10.0, 11.0) @(11.0, 11.0, 11.5) $PAL_RANGER_DARK -mode "fabric" -seed 4))
# Upper velcro admin pouch (front +Z)
[void]$elsC.Add((Add-SculptBox $pkC "admin_pouch" @(4.5, 7.0, 11.0) @(11.5, 10.0, 11.5) $PAL_RANGER_GREEN -mode "fabric" -seed 5))
[void]$elsC.Add((Add-SculptBox $pkC "admin_velcro" @(5.0, 7.5, 11.5) @(11.0, 9.5, 12.0) $PAL_COYOTE_TAN -mode "fabric" -faceOverrides @{
    south = @{ uv = $velcroUV; rot = 0; tex = "#0" }
} -seed 6))
# Lower triple mag kangaroo pouch on front (+Z)
[void]$elsC.Add((Add-SculptBox $pkC "mag_pouch_triple" @(4.0, 2.0, 11.0) @(12.0, 5.5, 12.0) $PAL_RANGER_GREEN -mode "fabric" -aoBottom $true -faceOverrides @{
    south = @{ uv = $magUV; rot = 0; tex = "#0" }
} -seed 7))
# MOLLE webbing divider band between admin pouch & mag pouch
[void]$elsC.Add((Add-SculptBox $pkC "front_molle_row" @(4.0, 5.5, 11.0) @(12.0, 7.0, 11.5) $PAL_RANGER_DARK -mode "fabric" -seed 8))

# --- BACK TORSO PANEL (facing -Z North!) ---
[void]$elsC.Add((Add-SculptBox $pkC "back_panel_main" @(3.0, 1.5, 5.0) @(13.0, 10.5, 6.0) $PAL_RANGER_GREEN -mode "fabric" -aoBottom $true -seed 9))
[void]$elsC.Add((Add-SculptBox $pkC "back_panel_upper" @(3.5, 10.5, 5.0) @(12.5, 11.5, 6.0) $PAL_RANGER_GREEN -mode "fabric" -seed 10))
[void]$elsC.Add((Add-SculptBox $pkC "back_bot_hem" @(3.5, 1.0, 5.0) @(12.5, 1.5, 6.0) $PAL_RANGER_DARK -mode "fabric" -seed 11))
# Back MOLLE webbing plate (8x4 voxels raised)
[void]$elsC.Add((Add-SculptBox $pkC "back_molle_panel" @(4.0, 4.5, 4.5) @(12.0, 8.5, 5.0) $PAL_RANGER_GREEN -mode "fabric" -faceOverrides @{
    north = @{ uv = $molleUV; rot = 0; tex = "#0" }
} -seed 12))
# Lower back utility dump pouch
[void]$elsC.Add((Add-SculptBox $pkC "back_utility_pouch" @(4.5, 2.0, 4.0) @(11.5, 4.0, 5.0) $PAL_RANGER_DARK -mode "fabric" -aoBottom $true -seed 13))
# Back tactical drag handle with crimson bar-tack anchors!
[void]$elsC.Add((Add-SculptBox $pkC "drag_handle_bar" @(6.5, 10.5, 4.0) @(9.5, 11.0, 4.5) $PAL_COYOTE_TAN -mode "fabric" -seed 14))
[void]$elsC.Add((Add-SculptBox $pkC "drag_anchor_l" @(6.0, 10.0, 4.5) @(7.0, 11.5, 5.0) $PAL_CRIMSON_TAB -mode "fabric" -seed 15))
[void]$elsC.Add((Add-SculptBox $pkC "drag_anchor_r" @(9.0, 10.0, 4.5) @(10.0, 11.5, 5.0) $PAL_CRIMSON_TAB -mode "fabric" -seed 16))

# --- SCULPTED PADDED SHOULDER STRAPS (+-22.5 deg arched!) ---
foreach ($sh in @(@("l", 3.5), @("r", 10.0))) {
    $sn = $sh[0]; $sx = [double]$sh[1]
    # Front rising sloped strap (pivot at front panel top z=10.5, y=11.5 -> tilts TOP BACK toward +Z? NO, front needs to go UP and toward CENTER z=8! So -Z!)
    # Check: axis x, +angle tilts TOP (+Y) toward +Z. -angle tilts TOP (+Y) toward -Z!
    [void]$elsC.Add((Add-SculptBox $pkC "strap_${sn}_front" @($sx, 11.0, 9.5) @(($sx+2.5), 13.0, 10.5) $PAL_RANGER_GREEN -mode "fabric" -rot (Make-Rot @(($sx+1.25), 11.0, 10.0) "x" -22.5) -inflate (-0.008) -seed 20))
    # Top horizontal padded shoulder yoke
    [void]$elsC.Add((Add-SculptBox $pkC "strap_${sn}_top" @($sx, 12.5, 6.5) @(($sx+2.5), 13.5, 9.5) $PAL_RANGER_DARK -mode "fabric" -seed 21))
    # Coyote quick-release buckle pad on front shoulder
    [void]$elsC.Add((Add-SculptBox $pkC "strap_${sn}_pad" @(($sx+0.5), 13.0, 7.0) @(($sx+2.0), 14.0, 9.0) $PAL_COYOTE_TAN -mode "fabric" -seed 22))
    # Quick-release metal clasp on front shoulder strap (flanking trauma pocket — ZERO overlap!)
    $bx = if ($sn -eq "l") { 3.5 } else { 11.0 }
    [void]$elsC.Add((Add-SculptBox $pkC "strap_${sn}_buckle" @($bx, 10.5, 11.0) @(($bx+1.5), 11.5, 11.5) $PAL_GUNMETAL -seed 23))
    # Back sloping strap (pivot at back panel top z=6.0, y=11.0 -> tilts TOP toward +Z center!)
    [void]$elsC.Add((Add-SculptBox $pkC "strap_${sn}_back" @($sx, 11.0, 5.5) @(($sx+2.5), 13.0, 6.5) $PAL_RANGER_GREEN -mode "fabric" -rot (Make-Rot @(($sx+1.25), 11.0, 6.0) "x" 22.5) -inflate (-0.008) -seed 24))
}

# --- SIDE CUMMERBUNDS & QUICK-RELEASE BUCKLES ---
foreach ($cb in @(@("l", 2.5, 2.0), @("r", 13.0, 13.5))) {
    $sn = $cb[0]; $cx0 = [double]$cb[1]; $bx0 = [double]$cb[2]
    [void]$elsC.Add((Add-SculptBox $pkC "cummerbund_${sn}" @($cx0, 2.0, 5.5) @(($cx0+0.5), 6.5, 10.5) $PAL_RANGER_GREEN -mode "fabric" -aoBottom $true -seed 30))
    # Raised horizontal cummerbund webbing straps
    [void]$elsC.Add((Add-SculptBox $pkC "cummer_strap1_${sn}" @($bx0, 2.5, 6.0) @(($bx0+0.5), 3.5, 10.0) $PAL_RANGER_DARK -mode "fabric" -seed 31))
    [void]$elsC.Add((Add-SculptBox $pkC "cummer_strap2_${sn}" @($bx0, 5.0, 6.0) @(($bx0+0.5), 6.0, 10.0) $PAL_RANGER_DARK -mode "fabric" -seed 32))
    # Gunmetal quick-release side buckle centered on cummerbund
    [void]$elsC.Add((Add-SculptBox $pkC "side_buckle_${sn}" @($bx0, 3.5, 7.0) @(($bx0+0.5), 5.0, 9.0) $PAL_GUNMETAL -rivets $true -seed 33))
    # Side elastic tension cord
    [void]$elsC.Add((Add-SculptBox $pkC "cummer_cord_${sn}" @($cx0, 7.0, 6.0) @(($cx0+0.5), 7.5, 10.0) $PAL_COYOTE_TAN -mode "fabric" -seed 34))
}

# Inner soft armor collar lining so the vest looks thick & hollow inside
[void]$elsC.Add((Add-SculptBox $pkC "inner_collar_l" @(3.5, 10.5, 6.0) @(4.0, 11.5, 10.0) $PAL_RANGER_DARK -mode "fabric" -seed 35))
[void]$elsC.Add((Add-SculptBox $pkC "inner_collar_r" @(12.0, 10.5, 6.0) @(12.5, 11.5, 10.0) $PAL_RANGER_DARK -mode "fabric" -seed 36))

# Save shared carrier atlas
Save-Atlas $pkC.bmp "$TEX_DIR\plate_carrier_atlas.png"

function Get-CarrierDisplay {
    return [ordered]@{
        gui = [ordered]@{ rotation = @(20, -30, 0); translation = @(0, 0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(1, 1, 1) }
        thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.4, 0.4, 0.4) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.4, 0.4, 0.4) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 2, 0); scale = @(0.45, 0.45, 0.45) }
        firstperson_lefthand  = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 2, 0); scale = @(0.45, 0.45, 0.45) }
    }
}

# 6. Empty Plate Carrier
$modelCarrierEmpty = [ordered]@{
    credit = "TOMYEN Jappa 3D Remake - plate_carrier"
    textures = [ordered]@{
        "0" = "tomyen:item/plate_carrier_atlas"
        particle = "tomyen:item/plate_carrier_atlas"
    }
    elements = @($elsC)
    display = Get-CarrierDisplay
}
Audit-Model $modelCarrierEmpty "plate_carrier"
Save-ModelJson $modelCarrierEmpty "$MODEL_DIR\plate_carrier.json"

# 7, 8, 9. Plated Carriers (visibly peeking sculpted shooter's-cut Level I/II/III plate!)
# Uses #1 = armor_plate_level_X_atlas at its dedicated 10x4 topFaceUV (22, 0, 10, 4) -> exact 2.000 px/voxel!
foreach ($lvl in @(1, 2, 3)) {
    $cid = "plate_carrier_plated_level_$lvl"
    $elsP = New-Object System.Collections.ArrayList
    foreach ($e in $elsC) { [void]$elsP.Add($e) }

    # Main peeking plate crown rising out of front trauma pocket (y=11.0..13.0, z=10.5..11.5)
    $topUV    = Make-UV 22 0 10 4     # 5.0 x 2.0 voxels exact!
    $trimUV   = Make-UV 22 0 10 1     # 5.0 x 0.5 voxels exact!
    $sideUV   = Make-UV 22 0 2 4      # 1.0 x 2.0 voxels exact!
    $chamfUV  = Make-UV 22 0 4 2      # 2.0 x 1.0 voxels exact!
    $chamfEnd = Make-UV 22 0 2 2      # 1.0 x 1.0 voxels exact!
    $faceFull = [ordered]@{
        north = FaceObj $topUV 0 "#1"
        south = FaceObj $topUV 0 "#1"
        east  = FaceObj $sideUV 0 "#1"
        west  = FaceObj $sideUV 0 "#1"
        up    = FaceObj $trimUV 0 "#1"
        down  = FaceObj $trimUV 0 "#1"
    }
    # Slightly thicker for Level 3 so tier upgrades are visually unmistakable in silhouette!
    $pz0 = if ($lvl -eq 3) { 10.0 } else { 10.5 }
    $pz1 = 11.5
    $pThick = $pz1 - $pz0
    $pSideUV = Make-UV 22 0 ([int]($pThick * 2)) 4
    $pTopUV  = Make-UV 22 0 10 ([int]($pThick * 2))
    $chamfEnd = Make-UV 22 0 ([int]($pThick * 2)) 2
    $faceFull.east = FaceObj $pSideUV 0 "#1"
    $faceFull.west = FaceObj $pSideUV 0 "#1"
    $faceFull.up   = FaceObj $pTopUV 0 "#1"
    $faceFull.down = FaceObj $pTopUV 0 "#1"

    [void]$elsP.Add((Make-Elem -name "plate_peek_core" -from @(5.5, 11.0, $pz0) -to @(10.5, 13.0, $pz1) -faces $faceFull))

    # Shooter's-cut angled shoulders peeking beside the core (tucked cleanly behind clasps at z=10.0..11.0!)
    $cfz0 = 10.0; $cfz1 = 11.0
    $cfFaces = [ordered]@{
        north = FaceObj $chamfUV 0 "#1"
        south = FaceObj $chamfUV 0 "#1"
        east  = FaceObj (Make-UV 22 0 2 2) 0 "#1"
        west  = FaceObj (Make-UV 22 0 2 2) 0 "#1"
        up    = FaceObj (Make-UV 22 0 4 2) 0 "#1"
        down  = FaceObj (Make-UV 22 0 4 2) 0 "#1"
    }
    [void]$elsP.Add((Make-Elem -name "plate_peek_chamf_l" -from @(4.5, 11.0, $cfz0) -to @(6.5, 12.0, $cfz1) -faces $cfFaces -rot (Make-Rot @(5.0, 11.5, 10.5) "z" 45) -inflate (-0.008)))
    [void]$elsP.Add((Make-Elem -name "plate_peek_chamf_r" -from @(9.5, 11.0, $cfz0) -to @(11.5, 12.0, $cfz1) -faces $cfFaces -rot (Make-Rot @(11.0, 11.5, 10.5) "z" -45) -inflate (-0.008)))

    if ($lvl -eq 3) {
        # Subtle glowing cyan shock-dispersal pip visible above the front trauma pocket on Level 3!
        $glowUV = Make-UV 25 2 4 1  # cyan strip painted at (25,2)-(29,3) on Level 3 atlas!
        $glowFaces = [ordered]@{
            north = FaceObj $glowUV 0 "#1"
            south = FaceObj $glowUV 0 "#1"
            east  = FaceObj (Make-UV 25 2 1 1) 0 "#1"
            west  = FaceObj (Make-UV 25 2 1 1) 0 "#1"
            up    = FaceObj $glowUV 0 "#1"
            down  = FaceObj $glowUV 0 "#1"
        }
        [void]$elsP.Add((Make-Elem -name "plate_peek_l3_seal" -from @(7.0, 12.0, ($pz1)) -to @(9.0, 12.5, ($pz1+0.5)) -faces $glowFaces -light 10))
    }

    $modelPlated = [ordered]@{
        credit = "TOMYEN Jappa 3D Remake - $cid"
        textures = [ordered]@{
            "0" = "tomyen:item/plate_carrier_atlas"
            "1" = "tomyen:item/armor_plate_level_${lvl}_atlas"
            particle = "tomyen:item/plate_carrier_atlas"
        }
        elements = @($elsP)
        display = Get-CarrierDisplay
    }
    Audit-Model $modelPlated $cid
    Save-ModelJson $modelPlated "$MODEL_DIR\$cid.json"
}

Write-Host "`nALL 9 WEARABLE 3D MODELS BUILT & AUDITED WITH 0 VIOLATIONS!" -ForegroundColor Green
