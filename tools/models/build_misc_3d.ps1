# ==============================================================================
# TOMYEN 3D Model Builder: Miscellaneous 3D Items & Ground Props (POLISHED v2)
#   1. soul_vacuum_0..4         (models/item/soul_vacuum_*.json + soul_vacuum_atlas.png)
#   2. pg7_napalm_rocket        (models/item/pg7_napalm_rocket.json + pg7_napalm_rocket_atlas.png)
#      pg7_napalm_rocket_flight (models/item/pg7_napalm_rocket_flight.json)
#      rpg7_warhead_pg7_napalm  (models/item/rpg7_warhead_pg7_napalm.json)
#   3. banana_peel              (models/block/banana_peel.json + banana_peel_atlas.png)
#   4. burning_gel              (models/block/burning_gel.json + burning_gel_atlas.png)
# Strict 2.000 px/voxel (128x128 atlases, 0.5-voxel dims, 0 audit violations)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$root    = "C:\Users\unima\github\TOMYEN"
$texItem = "$root\src\main\resources\assets\tomyen\textures\item"
$texBlk  = "$root\src\main\resources\assets\tomyen\textures\block"
$modItem = "$root\src\main\resources\assets\tomyen\models\item"
$modBlk  = "$root\src\main\resources\assets\tomyen\models\block"
$befItem = "$root\docs\art-overhaul\before\models\item"
New-Item -ItemType Directory -Force -Path $texItem, $texBlk, $modItem, $modBlk | Out-Null

function Save-ModelJson($obj, [string]$path) {
    $json = $obj | ConvertTo-Json -Depth 12
    [System.IO.File]::WriteAllText($path, $json, (New-Object System.Text.UTF8Encoding($false)))
}

function BoxFaces([double[]]$from, [double[]]$to, [int]$ox, [int]$oy, [string]$tex = "#0") {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    return [ordered]@{
        north = FaceObj (Make-UV $ox $oy $dx $dy) 0 $tex
        south = FaceObj (Make-UV $ox $oy $dx $dy) 0 $tex
        east  = FaceObj (Make-UV $ox $oy $dz $dy) 0 $tex
        west  = FaceObj (Make-UV $ox $oy $dz $dy) 0 $tex
        up    = FaceObj (Make-UV $ox $oy $dx $dz) 0 $tex
        down  = FaceObj (Make-UV $ox $oy $dx $dz) 0 $tex
    }
}

function Make-Box([string]$name, [double[]]$from, [double[]]$to, [int]$ox, [int]$oy, $rot = $null, [int]$light = 0, [double]$inflate = 0.0, [bool]$shade = $true) {
    $faces = BoxFaces $from $to $ox $oy
    $el = Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
    if (-not $shade) { $el["shade"] = $false }
    return $el
}

# Octagonal cylinder along Z with clean non-z-fighting end-cap layering!
# Pass $capInset (e.g. 0.0, -0.01, -0.02) if two octagons abut along Z to guarantee zero cap z-fighting.
function Add-OctagonZ {
    param(
        $list, [string]$prefix, [double]$cx, [double]$cy, [double]$z0, [double]$z1,
        [double]$d, [int]$ox, [int]$oy, [int]$light = 0, [bool]$shade = $true, [double]$baseInflate = 0.0
    )
    $s = [Math]::Max(0.5, [Math]::Round(($d * 0.41421356) * 2.0) / 2.0)
    $hd = $d / 2.0
    $hs = $s / 2.0
    $fH = @(($cx - $hd), ($cy - $hs), $z0); $tH = @(($cx + $hd), ($cy + $hs), $z1)
    [void]$list.Add((Make-Box "${prefix}_h" $fH $tH $ox $oy $null $light $baseInflate $shade))
    $fV = @(($cx - $hs), ($cy - $hd), $z0); $tV = @(($cx + $hs), ($cy + $hd), $z1)
    [void]$list.Add((Make-Box "${prefix}_v" $fV $tV $ox $oy $null $light ($baseInflate - 0.008) $shade))
    $rotP = @{ angle = 45; axis = "z"; origin = @($cx, $cy, (($z0 + $z1) / 2.0)) }
    [void]$list.Add((Make-Box "${prefix}_d1" $fH $tH $ox $oy $rotP $light ($baseInflate - 0.016) $shade))
    $rotM = @{ angle = -45; axis = "z"; origin = @($cx, $cy, (($z0 + $z1) / 2.0)) }
    [void]$list.Add((Make-Box "${prefix}_d2" $fH $tH $ox $oy $rotM $light ($baseInflate - 0.024) $shade))
}

function Get-BeforeDisplay([string]$path) {
    $raw = Get-Content $path -Raw | ConvertFrom-Json
    return $raw.display
}

# Paint a vertical flame gradient filling the exact target crop box ($rw x $rh) bottom=white-hot -> top=fiery orange!
function Paint-FlameTile($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 57) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $cx = ($rw - 1) / 2.0
    for ($j = 0; $j -lt $rh; $j++) {
        # In Minecraft UV, y=0 is TOP of face, y=rh-1 is BOTTOM of face!
        $v = $j / [double][Math]::Max(1, $rh - 1)
        for ($i = 0; $i -lt $rw; $i++) {
            $u = if ($cx -gt 0) { [Math]::Abs(($i - $cx) / $cx) } else { 0.0 }
            $heat = 0.9 + $v * 3.1 + (1.0 - $u) * 1.1 + ((SmoothHash $i $j $seed) - 0.5) * 0.7
            $idx = [int][Math]::Round((ClampVal $heat 0 ($cols.Count - 1)))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

# ==============================================================================
# 1. SOUL VACUUM (soul_vacuum_0 .. soul_vacuum_4)
# ==============================================================================
Write-Host "Building soul_vacuum_0..4 ..." -ForegroundColor Cyan

$svAtlas = New-Atlas 128 128
$PAL_SV_IRON  = @("#1f232b", "#2d3440", "#404959", "#586378", "#758299")
$PAL_SV_FRAME = @("#2c323d", "#414a59", "#5a667a", "#78869c", "#98a7bd")
$PAL_SV_BRASS = @("#543b15", "#805d21", "#b08432", "#d9ad4e", "#f5d478")
$PAL_SV_COPP  = @("#592a1c", "#823f2b", "#ad5a3d", "#d47d57", "#eda47b")
$PAL_SV_GRIP  = @("#241911", "#382618", "#523824", "#6e4d32", "#8c6644")
$PAL_SV_SOUL  = @("#0b4c59", "#158494", "#2bc9cf", "#7bf7ef", "#deffff")
$PAL_SV_EMPTY = @("#0c141c", "#14212e", "#1c2d3d", "#263c4f", "#38556b")

# (0,0, 48x32) Forged dark iron housing (rivets + seam)
Paint-JappaPlate $svAtlas 0 0 48 32 $PAL_SV_IRON -seed 11 -rivets $true -panelSeam $true -aoBottom $true -aoTop $true -softBevel $true
# (48,0, 32x32) Aged tarnished brass with subtle verdigris
Paint-JappaPlate $svAtlas 48 0 32 32 $PAL_SV_BRASS -seed 22 -verdigris $true -diagSheen $true -softBevel $true
# (80,0, 48x24) Clean bright brass (bell rim, gauge bezel, collars, cage)
Paint-JappaPlate $svAtlas 80 0 48 24 $PAL_SV_BRASS -seed 33 -verdigris $false -diagSheen $true -softBevel $true
# (80,24, 48x24) Forged slate iron barrel & frame ribs
Paint-JappaPlate $svAtlas 80 24 48 24 $PAL_SV_FRAME -seed 44 -rivets $false -diagSheen $true -softBevel $true
# (0,32, 32x16) Dark oiled leather/wood grip wrap with horizontal grip ribs
Paint-JappaPlate $svAtlas 0 32 32 16 $PAL_SV_GRIP -seed 55 -woodGrain $true -softBevel $true
for ($y = 34; $y -lt 48; $y += 3) {
    for ($x = 0; $x -lt 32; $x++) { Set-Px $svAtlas $x $y (HexColor $PAL_SV_GRIP[0]) }
}
# (32,32, 6x6) Analog Pressure Gauge Dial (exact 3x3 voxel crop!)
$gCream = HexColor "#ede4c8"; $gCreamS = HexColor "#c9bea0"; $gRed = HexColor "#d63b36"; $gDark = HexColor "#1c2026"
$dialPx = @(
    "111111",
    "122341",
    "125231",
    "122521",
    "122221",
    "111111"
)
for ($j = 0; $j -lt 6; $j++) {
    for ($i = 0; $i -lt 6; $i++) {
        $ch = $dialPx[$j][$i]
        $col = switch ($ch) {
            '1' { HexColor $PAL_SV_BRASS[1] }
            '2' { $gCream }
            '3' { $gRed }
            '4' { $gCreamS }
            '5' { $gDark }
        }
        Set-Px $svAtlas (32 + $i) (32 + $j) $col
    }
}
# (48,32, 32x16) Side cooling louver vents
Paint-Vents $svAtlas 48 32 32 16 $PAL_SV_IRON -horizontal $true
# (0,48, 32x16) Copper induction coil winding (ribbed vertical bands)
Paint-JappaPlate $svAtlas 0 48 32 16 $PAL_SV_COPP -seed 77 -diagSheen $true -softBevel $true
for ($x = 0; $x -lt 32; $x += 2) {
    for ($y = 48; $y -lt 64; $y++) {
        $c = if ($x % 4 -eq 0) { HexColor $PAL_SV_COPP[0] } else { HexColor $PAL_SV_COPP[3] }
        Set-Px $svAtlas $x $y $c
    }
}
# (32,48, 32x24) Empty dark glass canister void with subtle diagonal glint
Paint-Screen $svAtlas 32 48 32 24 -bgDark "#0b141c" -bgMid "#12212e" -sheen "#1e3a4d" -glowMid "#15303f" -glowHi "#20475c" -scanlines $false
# (64,48, 32x24) Swirling glowing cyan-teal soul plasma!
Paint-GlowCore $svAtlas 64 48 32 24 $PAL_SV_SOUL
for ($j = 0; $j -lt 24; $j++) {
    for ($i = 0; $i -lt 32; $i++) {
        $wave = [Math]::Sin(($i * 0.45) + ($j * 0.55)) * 0.5 + [Math]::Cos(($j * 0.65) - ($i * 0.2)) * 0.5
        if ($wave -gt 0.45) { Set-Px $svAtlas (64 + $i) (48 + $j) (HexColor $PAL_SV_SOUL[4]) }
        elseif ($wave -gt 0.15) { Set-Px $svAtlas (64 + $i) (48 + $j) (HexColor $PAL_SV_SOUL[3]) }
        elseif ($wave -lt -0.55) { Set-Px $svAtlas (64 + $i) (48 + $j) (HexColor $PAL_SV_SOUL[1]) }
    }
}
# (0,64, 8x8) Crisp centered 8x8 rear radial turbine intake fan grille!
$tBg = HexColor $PAL_SV_IRON[0]; $tSp = HexColor $PAL_SV_FRAME[2]; $tHi = HexColor $PAL_SV_FRAME[3]; $tHub = HexColor $PAL_SV_BRASS[3]
for ($j = 0; $j -lt 8; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        $col = $tBg
        if ($i -eq 0 -or $i -eq 7 -or $j -eq 0 -or $j -eq 7) { $col = HexColor $PAL_SV_IRON[2] }
        elseif (($i -eq 3 -or $i -eq 4) -and ($j -eq 3 -or $j -eq 4)) { $col = $tHub }
        elseif ($i -eq $j -or ($i + $j) -eq 7) { $col = $tHi }
        elseif ($i -eq 3 -or $j -eq 4) { $col = $tSp }
        Set-Px $svAtlas $i (64 + $j) $col
    }
}
# (16,64, 6x6) Glowing cyan suction vortex throat (exact 3x3 voxel crop!)
for ($j = 0; $j -lt 6; $j++) {
    for ($i = 0; $i -lt 6; $i++) {
        $d = [Math]::Sqrt(($i - 2.5)*($i - 2.5) + ($j - 2.5)*($j - 2.5))
        $idx = [int][Math]::Round((ClampVal (4.5 - $d * 1.45) 0 4))
        Set-Px $svAtlas (16 + $i) (64 + $j) (HexColor $PAL_SV_SOUL[$idx])
    }
}
# (32,72, 6x6) Dormant empty suction throat
for ($j = 0; $j -lt 6; $j++) {
    for ($i = 0; $i -lt 6; $i++) {
        $d = [Math]::Sqrt(($i - 2.5)*($i - 2.5) + ($j - 2.5)*($j - 2.5))
        $idx = [int][Math]::Round((ClampVal (3.2 - $d * 1.2) 0 3))
        Set-Px $svAtlas (32 + $i) (72 + $j) (HexColor $PAL_SV_EMPTY[$idx])
    }
}
# (64,72, 8x8) Pilot indicator amber glow
Paint-GlowCore $svAtlas 64 72 8 8 $PAL_AMBER_GLOW
# (80,72, 8x8) Centered etched cyan arcane rune plate for left flank (exact 4x4 voxel crop!)
Paint-JappaPlate $svAtlas 80 72 8 8 $PAL_SV_IRON -seed 105 -softBevel $true
$svRune = @(
    "00011000",
    "00122100",
    "01200210",
    "12033021",
    "12033021",
    "01200210",
    "00122100",
    "00011000"
)
for ($j = 0; $j -lt 8; $j++) {
    for ($i = 0; $i -lt 8; $i++) {
        $ch = $svRune[$j][$i]
        if ($ch -eq '0') { continue }
        $col = switch ($ch) { '1' { HexColor $PAL_SV_BRASS[2] } '2' { HexColor $PAL_SV_SOUL[2] } '3' { HexColor $PAL_SV_SOUL[4] } }
        Set-Px $svAtlas (80 + $i) (72 + $j) $col
    }
}

$svAtlas.Save("$texItem\soul_vacuum_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$svAtlas.Dispose()

$svDisplay = Get-BeforeDisplay "$befItem\soul_vacuum_4.json"

foreach ($lvl in 0..4) {
    $elems = New-Object System.Collections.ArrayList

    # --- Main Dark Iron Receiver Chassis (z=3.5..13.5, y=5.0..10.0, x=5.5..10.5) ---
    [void]$elems.Add((Make-Box "body_core" @(5.5, 5.0, 3.5) @(10.5, 10.0, 13.5) 0 0))
    # Side cooling louver vents (shifted to rear half z=7.5..12.0 so rune & gauge sit cleanly ahead!)
    [void]$elems.Add((Make-Box "vent_l" @(5.0, 6.0, 7.5) @(5.5, 8.5, 12.0) 48 32))
    [void]$elems.Add((Make-Box "vent_r" @(10.5, 6.0, 7.5) @(11.0, 8.5, 12.0) 48 32))
    # Forged dark slate chamfered shoulder rails (rot z=+/-45) for sleek iron-forward steampunk contrast
    $rTopL = @{ angle = 45; axis = "z"; origin = @(5.5, 9.5, 8.5) }
    $rTopR = @{ angle = -45; axis = "z"; origin = @(10.5, 9.5, 8.5) }
    [void]$elems.Add((Make-Box "chamfer_tl" @(5.0, 9.0, 3.5) @(6.0, 10.0, 13.5) 80 24 $rTopL 0 (-0.008)))
    [void]$elems.Add((Make-Box "chamfer_tr" @(10.0, 9.0, 3.5) @(11.0, 10.0, 13.5) 80 24 $rTopR 0 (-0.008)))
    $rBotL = @{ angle = -45; axis = "z"; origin = @(5.5, 5.5, 8.5) }
    $rBotR = @{ angle = 45; axis = "z"; origin = @(10.5, 5.5, 8.5) }
    [void]$elems.Add((Make-Box "chamfer_bl" @(5.0, 5.0, 4.0) @(6.0, 6.0, 13.0) 0 0 $rBotL 0 (-0.008)))
    [void]$elems.Add((Make-Box "chamfer_br" @(10.0, 5.0, 4.0) @(11.0, 6.0, 13.0) 0 0 $rBotR 0 (-0.008)))
    # Dark iron front bulkhead face with slim brass rim trim
    [void]$elems.Add((Make-Box "collar_front" @(5.5, 5.0, 3.0) @(10.5, 10.0, 3.5) 80 24))
    [void]$elems.Add((Make-Box "collar_front_trim_t" @(5.5, 9.5, 2.5) @(10.5, 10.0, 3.0) 80 0))
    [void]$elems.Add((Make-Box "collar_front_trim_b" @(5.5, 5.0, 2.5) @(10.5, 5.5, 3.0) 80 0))
    # Rear brass collar ring
    [void]$elems.Add((Make-Box "collar_rear" @(5.5, 5.0, 13.0) @(10.5, 10.0, 13.5) 48 0 $null 0 0.01))
    # Top forged iron saddle mounting plate for soul canister
    [void]$elems.Add((Make-Box "canister_saddle" @(5.5, 10.0, 4.0) @(10.5, 10.5, 12.5) 80 24))

    # --- Analog Pressure Gauge (right flank z=4.0..7.0, y=6.0..9.0, flush on chassis!) ---
    [void]$elems.Add((Make-Box "gauge_rim_r" @(10.5, 6.0, 4.0) @(11.0, 9.0, 7.0) 80 0))
    $dialFaces = [ordered]@{
        east  = FaceObj (Make-UV 32 32 6 6)
        north = FaceObj (Make-UV 80 0 1 6)
        south = FaceObj (Make-UV 80 0 1 6)
        up    = FaceObj (Make-UV 80 0 1 6)
        down  = FaceObj (Make-UV 80 0 1 6)
    }
    [void]$elems.Add((Make-Elem "gauge_dial_r" @(11.0, 6.0, 4.0) @(11.5, 9.0, 7.0) $dialFaces $null 0 $null 0.0))

    # --- Left-side Occult Arcane Rune Plate (flush at x=5.0..5.5, centered!) ---
    $runeFaces = [ordered]@{
        west  = FaceObj (Make-UV 80 72 8 8)
        north = FaceObj (Make-UV 80 0 1 8)
        south = FaceObj (Make-UV 80 0 1 8)
        up    = FaceObj (Make-UV 80 0 1 8)
        down  = FaceObj (Make-UV 80 0 1 8)
    }
    $runeLight = if ($lvl -ge 1) { 4 + $lvl * 2 } else { 0 }
    [void]$elems.Add((Make-Elem "rune_plate_l" @(5.0, 5.5, 3.5) @(5.5, 9.5, 7.5) $runeFaces $null $runeLight))

    # --- Rear Vacuum Turbine Drum (octagon centered at 8, 7.5, z=13.5..17.5) ---
    Add-OctagonZ $elems "turbine" 8.0 7.5 13.5 16.5 5.5 0 0
    Add-OctagonZ $elems "turbine_rim" 8.0 7.5 16.5 17.0 4.5 80 0 $null $true (-0.004)
    $capFaces = [ordered]@{
        south = FaceObj (Make-UV 0 64 8 8)
        north = FaceObj (Make-UV 80 24 8 8)
        east  = FaceObj (Make-UV 80 24 1 8)
        west  = FaceObj (Make-UV 80 24 1 8)
        up    = FaceObj (Make-UV 80 24 8 1)
        down  = FaceObj (Make-UV 80 24 8 1)
    }
    [void]$elems.Add((Make-Elem "turbine_grille" @(6.0, 5.5, 17.0) @(10.0, 9.5, 17.5) $capFaces))
    # Rear copper siphon tubes connecting turbine cleanly into canister rear end-cap
    [void]$elems.Add((Make-Box "siphon_r_vert" @(9.5, 8.0, 12.5) @(10.5, 12.5, 13.5) 0 48))
    [void]$elems.Add((Make-Box "siphon_l_vert" @(5.5, 8.0, 12.5) @(6.5, 12.5, 13.5) 0 48))
    [void]$elems.Add((Make-Box "siphon_r_top"  @(9.0, 11.5, 11.5) @(10.5, 12.5, 13.0) 80 0))
    [void]$elems.Add((Make-Box "siphon_l_top"  @(5.5, 11.5, 11.5) @(7.0, 12.5, 13.0) 80 0))
    # Pilot status lamp on rear deck
    $lampLight = if ($lvl -ge 3) { 12 } elseif ($lvl -ge 1) { 7 } else { 0 }
    [void]$elems.Add((Make-Box "pilot_lamp_base" @(7.0, 10.0, 13.5) @(9.0, 10.5, 15.0) 80 0))
    [void]$elems.Add((Make-Box "pilot_lamp" @(7.5, 10.5, 13.5) @(8.5, 11.5, 14.5) $(if ($lvl -ge 1) { 64 } else { 32 }) $(if ($lvl -ge 1) { 72 } else { 48 }) $null $lampLight))

    # --- Ergonomic -22.5° Swept Grip & Trigger Guard ---
    $gripRot = @{ angle = -22.5; axis = "x"; origin = @(8.0, 5.0, 11.0) }
    [void]$elems.Add((Make-Box "grip_core" @(6.5, 0.0, 9.5) @(9.5, 5.0, 12.0) 0 32 $gripRot))
    [void]$elems.Add((Make-Box "grip_pommel" @(6.0, -0.5, 9.5) @(10.0, 0.5, 12.5) 80 0 $gripRot 0 (-0.008)))
    [void]$elems.Add((Make-Box "grip_collar" @(6.0, 4.5, 9.0) @(10.0, 5.5, 12.5) 48 0 $null 0 (-0.008)))
    [void]$elems.Add((Make-Box "trig_guard_b" @(7.5, 3.0, 6.5) @(8.5, 3.5, 10.0) 80 0))
    [void]$elems.Add((Make-Box "trig_guard_f" @(7.5, 3.5, 6.5) @(8.5, 5.0, 7.0) 80 0))
    [void]$elems.Add((Make-Box "trigger" @(7.5, 3.5, 8.5) @(8.5, 5.0, 9.0) 48 0))

    # --- Caged Glass Soul Canister (top z=4.0..12.5, center x=8.0, y=12.5) ---
    Add-OctagonZ $elems "can_cap_f" 8.0 12.5 4.0 5.0 5.0 48 0
    Add-OctagonZ $elems "can_cap_b" 8.0 12.5 11.5 12.5 5.0 48 0
    [void]$elems.Add((Make-Box "can_valve_f" @(7.5, 15.0, 4.0) @(8.5, 15.5, 5.0) 80 0))
    [void]$elems.Add((Make-Box "can_valve_b" @(7.5, 15.0, 11.5) @(8.5, 15.5, 12.5) 80 0))
    [void]$elems.Add((Make-Box "can_rail_top" @(7.5, 15.0, 4.5) @(8.5, 15.5, 12.0) 80 24))
    [void]$elems.Add((Make-Box "cage_tl" @(5.5, 14.0, 5.0) @(6.0, 14.5, 11.5) 80 0))
    [void]$elems.Add((Make-Box "cage_tr" @(10.0, 14.0, 5.0) @(10.5, 14.5, 11.5) 80 0))
    [void]$elems.Add((Make-Box "cage_bl" @(5.5, 10.5, 5.0) @(6.0, 11.0, 11.5) 80 0))
    [void]$elems.Add((Make-Box "cage_br" @(10.0, 10.5, 5.0) @(10.5, 11.0, 11.5) 80 0))
    [void]$elems.Add((Make-Box "cage_band_t" @(6.0, 14.0, 8.0) @(10.0, 14.5, 8.5) 80 0))
    [void]$elems.Add((Make-Box "cage_band_b" @(6.0, 10.5, 8.0) @(10.0, 11.0, 8.5) 80 0))
    [void]$elems.Add((Make-Box "cage_band_l" @(5.5, 11.0, 8.0) @(6.0, 14.0, 8.5) 80 0))
    [void]$elems.Add((Make-Box "cage_band_r" @(10.0, 11.0, 8.0) @(10.5, 14.0, 8.5) 80 0))

    # --- Canister Interior: Rising Glowing Cyan Soul Energy (0% -> 25% -> 50% -> 75% -> 100%) ---
    if ($lvl -eq 0) {
        [void]$elems.Add((Make-Box "can_empty" @(6.0, 11.0, 5.0) @(10.0, 14.0, 11.5) 32 48 $null 0))
    } else {
        $fillTop = switch ($lvl) { 1 { 12.0 } 2 { 12.5 } 3 { 13.5 } 4 { 14.0 } }
        $soulLight = switch ($lvl) { 1 { 10 } 2 { 12 } 3 { 13 } 4 { 14 } }
        [void]$elems.Add((Make-Box "can_soul_fill" @(6.0, 11.0, 5.0) @(10.0, $fillTop, 11.5) 64 48 $null $soulLight 0.0 $false))
        if ($fillTop -lt 14.0) {
            [void]$elems.Add((Make-Box "can_empty_top" @(6.0, $fillTop, 5.0) @(10.0, 14.0, 11.5) 32 48 $null 0))
        }
        if ($lvl -eq 4) {
            [void]$elems.Add((Make-Box "can_overcharge_l" @(5.5, 11.5, 5.5) @(6.0, 13.5, 11.0) 64 48 $null 14 (-0.01) $false))
            [void]$elems.Add((Make-Box "can_overcharge_r" @(10.0, 11.5, 5.5) @(10.5, 13.5, 11.0) 64 48 $null 14 (-0.01) $false))
        }
    }

    # --- Octagonal Barrel, Copper Coils & Slimmer Feed Conduit ---
    Add-OctagonZ $elems "barrel" 8.0 7.5 -9.5 3.0 2.5 80 24
    Add-OctagonZ $elems "coil_1" 8.0 7.5 1.0 2.5 3.5 0 48
    Add-OctagonZ $elems "coil_2" 8.0 7.5 -2.5 -1.0 3.5 0 48
    Add-OctagonZ $elems "coil_3" 8.0 7.5 -6.0 -4.5 3.5 0 48
    $braceRot = @{ angle = 22.5; axis = "x"; origin = @(8.0, 5.5, 3.0) }
    [void]$elems.Add((Make-Box "barrel_brace" @(7.5, 5.0, -3.5) @(8.5, 6.0, 3.5) 48 0 $braceRot 0 (-0.008)))
    # Slim brass conduit neatly linking front cap down into barrel top without blocking octagon
    [void]$elems.Add((Make-Box "conduit_pipe" @(7.5, 8.5, 2.5) @(8.5, 11.0, 4.0) 48 0))
    $stripOx = if ($lvl -ge 1) { 64 } else { 32 }
    $stripLight = if ($lvl -ge 1) { 6 + $lvl * 2 } else { 0 }
    [void]$elems.Add((Make-Box "barrel_glow_strip" @(7.5, 8.5, -8.5) @(8.5, 9.0, 1.5) $stripOx 48 $null $stripLight 0.0 ($lvl -eq 0)))

    # --- Flared +/-22.5° Brass Suction Bell Nozzle (clean trumpet funnel, no floating blocks!) ---
    Add-OctagonZ $elems "nozzle_neck" 8.0 7.5 -10.5 -9.5 3.5 80 0
    $nTopRot = @{ angle = 22.5; axis = "x"; origin = @(8.0, 9.0, -10.0) }
    [void]$elems.Add((Make-Box "bell_top" @(5.5, 8.5, -14.0) @(10.5, 9.5, -10.0) 80 0 $nTopRot 0 (-0.008)))
    $nBotRot = @{ angle = -22.5; axis = "x"; origin = @(8.0, 6.0, -10.0) }
    [void]$elems.Add((Make-Box "bell_bot" @(5.5, 5.5, -14.0) @(10.5, 6.5, -10.0) 80 0 $nBotRot 0 (-0.008)))
    $nLeftRot = @{ angle = 22.5; axis = "y"; origin = @(6.5, 7.5, -10.0) }
    [void]$elems.Add((Make-Box "bell_left" @(6.0, 5.0, -14.0) @(7.0, 10.0, -10.0) 48 0 $nLeftRot 0 (-0.012)))
    $nRightRot = @{ angle = -22.5; axis = "y"; origin = @(9.5, 7.5, -10.0) }
    [void]$elems.Add((Make-Box "bell_right" @(9.0, 5.0, -14.0) @(10.0, 10.0, -10.0) 48 0 $nRightRot 0 (-0.012)))

    # Glowing Suction Vortex Throat inside the bell
    $vortOx = if ($lvl -ge 1) { 16 } else { 32 }
    $vortOy = if ($lvl -ge 1) { 64 } else { 72 }
    $vortLight = switch ($lvl) { 0 { 0 } 1 { 6 } 2 { 9 } 3 { 12 } 4 { 14 } }
    $vortFaces = [ordered]@{
        north = FaceObj (Make-UV $vortOx $vortOy 6 6)
        south = FaceObj (Make-UV $vortOx $vortOy 6 6)
        east  = FaceObj (Make-UV $vortOx $vortOy 1 6)
        west  = FaceObj (Make-UV $vortOx $vortOy 1 6)
        up    = FaceObj (Make-UV $vortOx $vortOy 6 1)
        down  = FaceObj (Make-UV $vortOx $vortOy 6 1)
    }
    [void]$elems.Add((Make-Elem "nozzle_vortex" @(6.5, 6.0, -12.0) @(9.5, 9.0, -11.5) $vortFaces $null $vortLight))

    $model = [ordered]@{
        credit       = "tomyen soul_vacuum_$lvl - Jappa 3D remodel"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/soul_vacuum_atlas"; particle = "tomyen:item/soul_vacuum_atlas" }
        display      = $svDisplay
        elements     = $elems
    }
    Audit-Model $model "soul_vacuum_$lvl"
    Save-ModelJson $model "$modItem\soul_vacuum_$lvl.json"
}

# ==============================================================================
# 2. PG-7 NAPALM ROCKET, FLIGHT & WARHEAD (ZERO Z-FIGHTING + BLAZING PLUME!)
# ==============================================================================
Write-Host "Building pg7_napalm_rocket / _flight / rpg7_warhead_pg7_napalm ..." -ForegroundColor Cyan

$rkAtlas = New-Atlas 128 128
$PAL_RK_OLIVE = @("#3b3a27", "#545236", "#706d47", "#918c5d", "#b5ae7a")
$PAL_RK_FLAME = @("#d94e14", "#f5851d", "#ffba33", "#ffe46b", "#ffffcc")

# (0,0, 48x32) Crimson incendiary warhead casing
Paint-JappaPlate $rkAtlas 0 0 48 32 $PAL_CRIMSON -seed 12 -rivets $true -diagSheen $true -softBevel $true
# (48,0, 32x16) Clean crisp hazard caution stripes (warm amber-yellow + charcoal diagonal)
$cWarnY = HexColor "#f5bf28"; $cWarnY2 = HexColor "#d99d1c"; $cWarnD = HexColor "#23252b"
for ($j = 0; $j -lt 16; $j++) {
    for ($i = 0; $i -lt 32; $i++) {
        $m = ($i + $j) % 4
        $col = if ($m -lt 2) { if (($i + $j) % 8 -lt 4) { $cWarnY } else { $cWarnY2 } } else { $cWarnD }
        Set-Px $rkAtlas (48 + $i) $j $col
    }
}
# (80,0, 32x16) Brushed brass igniter fuse nose & collar rings
Paint-JappaPlate $rkAtlas 80 0 32 16 $PAL_BRASS -seed 24 -diagSheen $true -softBevel $true
# (0,32, 32x24) Dark forged steel motor & tail nozzle
Paint-JappaPlate $rkAtlas 0 32 32 24 $PAL_IRON_DARK -seed 36 -rivets $false -diagSheen $true -softBevel $true
# (32,32, 32x16) Military olive-tan booster tube
Paint-JappaPlate $rkAtlas 32 32 32 16 $PAL_RK_OLIVE -seed 48 -panelSeam $true -diagSheen $true -softBevel $true
# (64,32, 16x16) Bright glowing orange-amber napalm fuel sight glass (no dark corners!)
for ($j = 0; $j -lt 16; $j++) {
    for ($i = 0; $i -lt 16; $i++) {
        $c = if ((($i + $j) % 5) -eq 0) { HexColor "#fff5b8" }
             elseif (($i -eq 0) -or ($j -eq 0)) { HexColor "#d9781c" }
             elseif ((($i + $j) % 3) -eq 0) { HexColor "#ffbd38" }
             else { HexColor "#f29422" }
        Set-Px $rkAtlas (64 + $i) (32 + $j) $c
    }
}
# (88,32, 16x16) Blazing rocket exhaust flame plume (bright white-gold core -> vivid orange!)
Paint-FlameTile $rkAtlas 88 32 16 16 $PAL_RK_FLAME 77
# (0,56, 32x16) Stabilizer tail fin steel plates with crimson warning edge
Paint-JappaPlate $rkAtlas 0 56 32 16 $PAL_IRON_FRAME -seed 60 -rivets $false -diagSheen $true -softBevel $true
for ($j = 0; $j -lt 16; $j++) {
    Set-Px $rkAtlas 0 (56 + $j) (HexColor $PAL_CRIMSON[2])
    Set-Px $rkAtlas 1 (56 + $j) (HexColor $PAL_CRIMSON[3])
}

$rkAtlas.Save("$texItem\pg7_napalm_rocket_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$rkAtlas.Dispose()

$rkDisplay = Get-BeforeDisplay "$befItem\pg7_napalm_rocket.json"

function Build-NapalmElements([bool]$includeBooster, [bool]$includeFlame) {
    $elems = New-Object System.Collections.ArrayList
    $cy = 9.0

    # Brass igniter fuse nose (strictly disjoint Z segments = ZERO z-fighting!)
    [void]$elems.Add((Make-Box "fuse_tip"    @(7.5, ($cy - 0.5), -16.0) @(8.5, ($cy + 0.5), -15.0) 80 0))
    Add-OctagonZ $elems "fuse_collar" 8.0 $cy -15.0 -14.0 2.0 80 0 $null $true 0.0

    # Tapered front crimson warhead shoulder (z=-14.0..-12.5)
    Add-OctagonZ $elems "cone_front" 8.0 $cy -14.0 -12.5 3.0 0 0 $null $true 0.0

    # Disjoint front brass clamping ring (z=-12.5..-12.0)
    Add-OctagonZ $elems "clamp_f" 8.0 $cy -12.5 -12.0 4.5 80 0 $null $true 0.0

    # Main Octagonal Pressurized Napalm Bulb (z=-12.0..-8.5, diameter 4.0)
    Add-OctagonZ $elems "warhead_bulb" 8.0 $cy -12.0 -8.5 4.0 0 0 $null $true 0.0
    # Crisp caution stripe belt proudly circling belly (z=-11.5..-10.5)
    Add-OctagonZ $elems "caution_band" 8.0 $cy -11.5 -10.5 4.5 48 0 $null $true 0.0
    # Glowing orange-amber glass fuel sight strips tucked cleanly behind caution band (z=-10.0..-8.5, light_emission: 10!)
    [void]$elems.Add((Make-Box "sight_top" @(7.5, ($cy + 2.0), -10.0) @(8.5, ($cy + 2.5), -8.5) 64 32 $null 10 0.0 $false))
    [void]$elems.Add((Make-Box "sight_bot" @(7.5, ($cy - 2.5), -10.0) @(8.5, ($cy - 2.0), -8.5) 64 32 $null 10 0.0 $false))
    [void]$elems.Add((Make-Box "sight_l"   @(5.5, ($cy - 0.5), -10.0) @(6.0, ($cy + 0.5), -8.5) 64 32 $null 10 0.0 $false))
    [void]$elems.Add((Make-Box "sight_r"   @(10.0, ($cy - 0.5), -10.0) @(10.5, ($cy + 0.5), -8.5) 64 32 $null 10 0.0 $false))

    # Disjoint rear brass clamping ring (z=-8.5..-8.0)
    Add-OctagonZ $elems "clamp_b" 8.0 $cy -8.5 -8.0 4.5 80 0 $null $true 0.0

    # Rear warhead taper & brass coupling (z=-8.0..-6.0)
    Add-OctagonZ $elems "cone_rear" 8.0 $cy -8.0 -6.5 2.5 0 32 $null $true 0.0
    Add-OctagonZ $elems "neck_brass" 8.0 $cy -6.5 -6.0 2.0 80 0 $null $true 0.0

    # Sustainer motor tube (z=-6.0..-2.0) — exact end match for rpg7_warhead_pg7_napalm!
    Add-OctagonZ $elems "sustainer" 8.0 $cy -6.0 -2.0 1.5 0 32 $null $true 0.0

    if ($includeBooster) {
        Add-OctagonZ $elems "booster_tube" 8.0 $cy -2.0 8.0 1.5 32 32 $null $true 0.0
        Add-OctagonZ $elems "booster_ring_f" 8.0 $cy -1.0 -0.5 2.0 80 0 $null $true 0.0
        Add-OctagonZ $elems "booster_ring_m" 8.0 $cy 4.0 4.5 2.0 80 0 $null $true 0.0
        Add-OctagonZ $elems "tail_nozzle" 8.0 $cy 8.0 10.0 1.5 0 32 $null $true 0.0
        Add-OctagonZ $elems "tail_lip" 8.0 $cy 10.0 10.5 2.0 80 0 $null $true 0.0

        # 4 Cruciform Stabilizing Tail Fins at +/-45° (crisp 0.5-voxel blades!)
        $finRot = @{ angle = 45; axis = "z"; origin = @(8.0, $cy, 9.5) }
        [void]$elems.Add((Make-Box "fins_h" @(5.0, ($cy - 0.25), 8.0) @(11.0, ($cy + 0.25), 11.0) 0 56 $finRot 0 (-0.008)))
        [void]$elems.Add((Make-Box "fins_v" @(7.75, ($cy - 3.0), 8.0) @(8.25, ($cy + 3.0), 11.0) 0 56 $finRot 0 (-0.016)))
    }

    if ($includeFlame) {
        # Blazing rocket exhaust flame plume (bright white-gold core -> orange flare, light_emission: 15!)
        [void]$elems.Add((Make-Box "exhaust_core" @(7.5, ($cy - 0.5), 10.5) @(8.5, ($cy + 0.5), 13.5) 88 32 $null 15 0.0 $false))
        $flRotP = @{ angle = 45; axis = "z"; origin = @(8.0, $cy, 13.0) }
        [void]$elems.Add((Make-Box "exhaust_plume_h" @(7.0, ($cy - 0.25), 10.5) @(9.0, ($cy + 0.25), 16.0) 88 32 $flRotP 15 (-0.008) $false))
        [void]$elems.Add((Make-Box "exhaust_plume_v" @(7.75, ($cy - 1.0), 10.5) @(8.25, ($cy + 1.0), 16.0) 88 32 $flRotP 15 (-0.016) $false))
        [void]$elems.Add((Make-Box "exhaust_tip" @(7.75, ($cy - 0.25), 16.0) @(8.25, ($cy + 0.25), 18.0) 88 32 $null 15 0.0 $false))
    }

    return $elems
}

$rkModel = [ordered]@{
    credit       = "tomyen pg7_napalm_rocket - Jappa 3D remodel"
    texture_size = @(128, 128)
    textures     = [ordered]@{ "0" = "tomyen:item/pg7_napalm_rocket_atlas"; particle = "tomyen:item/pg7_napalm_rocket_atlas" }
    display      = $rkDisplay
    elements     = (Build-NapalmElements $true $false)
}
Audit-Model $rkModel "pg7_napalm_rocket"
Save-ModelJson $rkModel "$modItem\pg7_napalm_rocket.json"

$rkfModel = [ordered]@{
    credit       = "tomyen pg7_napalm_rocket_flight - Jappa 3D remodel"
    texture_size = @(128, 128)
    parent       = "tomyen:item/pg7_napalm_rocket"
    textures     = [ordered]@{ "0" = "tomyen:item/pg7_napalm_rocket_atlas"; particle = "tomyen:item/pg7_napalm_rocket_atlas" }
    elements     = (Build-NapalmElements $true $true)
}
Audit-Model $rkfModel "pg7_napalm_rocket_flight"
Save-ModelJson $rkfModel "$modItem\pg7_napalm_rocket_flight.json"

$rkwModel = [ordered]@{
    credit       = "tomyen rpg7_warhead_pg7_napalm - Jappa 3D remodel"
    texture_size = @(128, 128)
    parent       = "tomyen:item/rpg7"
    textures     = [ordered]@{ "0" = "tomyen:item/pg7_napalm_rocket_atlas"; particle = "tomyen:item/pg7_napalm_rocket_atlas" }
    elements     = (Build-NapalmElements $false $false)
}
Audit-Model $rkwModel "rpg7_warhead_pg7_napalm"
Save-ModelJson $rkwModel "$modItem\rpg7_warhead_pg7_napalm.json"

# ==============================================================================
# 3. BANANA PEEL (BRIGHT YELLOW OUTER RIM + SOFT CREAMY FLESH!)
# ==============================================================================
Write-Host "Building banana_peel ..." -ForegroundColor Cyan

$bpAtlas = New-Atlas 128 128
$PAL_BP_YELLOW = @("#b58914", "#dbaf1f", "#f7d936", "#ffee66", "#fff9b5")
$PAL_BP_FLESH  = @("#d6ca9e", "#e6dcba", "#f2ebd2", "#faf6e6", "#fffef5")
$PAL_BP_STEM   = @("#241910", "#382616", "#52381f", "#6e4c2a", "#8c653a")
$PAL_BP_BRUISE = @("#2e1e11", "#54361c", "#855828", "#c49425", "#f0cf35")

# (0,0, 48x32) Vibrant bright banana yellow outer peel with subtle brown ripe freckles
Paint-JappaPlate $bpAtlas 0 0 48 32 $PAL_BP_YELLOW -seed 17 -diagSheen $true -softBevel $true
for ($j = 1; $j -lt 31; $j++) {
    for ($i = 1; $i -lt 47; $i++) {
        $sp = Hash2D $i $j 303
        if ($sp -gt 0.968) { Set-Px $bpAtlas $i $j (HexColor $PAL_BP_STEM[2]) }
        elseif ($sp -gt 0.950) { Set-Px $bpAtlas $i $j (HexColor $PAL_BP_YELLOW[0]) }
    }
}
# (48,0, 48x32) Clean soft creamy inner flesh framed by bright banana yellow side rim!
Paint-JappaPlate $bpAtlas 48 0 48 32 $PAL_BP_FLESH -seed 29 -diagSheen $false -softBevel $false
for ($j = 0; $j -lt 32; $j++) {
    for ($i = 0; $i -lt 48; $i++) {
        if ($i -eq 0 -or $i -eq 47 -or $j -eq 0 -or $j -eq 31) {
            Set-Px $bpAtlas (48 + $i) $j (HexColor $PAL_BP_YELLOW[2])
        }
    }
}
# (96,0, 32x16) Dark fibrous banana stem
Paint-JappaPlate $bpAtlas 96 0 32 16 $PAL_BP_STEM -seed 37 -woodGrain $true -softBevel $true
# (96,16, 32x16) Ripe bruised brown peel tip transition
Paint-JappaPlate $bpAtlas 96 16 32 16 $PAL_BP_BRUISE -seed 43 -diagSheen $false -softBevel $true

# Dedicated petal top faces (6x6 arch/flat framed in vibrant yellow on BOTH sides so banana reads INSTANTLY yellow!)
function Paint-PetalTop([int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$isTip = $false, [string]$dir = "ns") {
    $y1 = HexColor $PAL_BP_YELLOW[2]; $y2 = HexColor $PAL_BP_YELLOW[3]; $br = HexColor $PAL_BP_BRUISE[1]
    $f1 = HexColor $PAL_BP_FLESH[2]; $f2 = HexColor $PAL_BP_FLESH[3]
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $edge = if ($dir -eq "ns") { ($i -eq 0 -or $i -eq ($rw - 1)) } else { ($j -eq 0 -or $j -eq ($rh - 1)) }
            if ($edge) { Set-Px $bpAtlas ($rx + $i) ($ry + $j) $(if (($i + $j) % 2 -eq 0) { $y1 } else { $y2 }) }
            else { Set-Px $bpAtlas ($rx + $i) ($ry + $j) $(if (($i + $j) % 3 -eq 0) { $f2 } else { $f1 }) }
        }
    }
    if ($isTip) {
        if ($dir -eq "ns") { for ($i = 0; $i -lt $rw; $i++) { Set-Px $bpAtlas ($rx + $i) $ry $br } }
        else { for ($j = 0; $j -lt $rh; $j++) { Set-Px $bpAtlas $rx ($ry + $j) $br } }
    }
}
Paint-PetalTop 48 32 6 7 $false "ns"
Paint-PetalTop 56 32 6 5 $false "ns"
Paint-PetalTop 64 32 7 6 $false "ew"
Paint-PetalTop 72 32 5 6 $false "ew"

$bpAtlas.Save("$texBlk\banana_peel_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$bpAtlas.Dispose()

function PeelSegFaces([double[]]$from, [double[]]$to, [int]$outerOx=0, [int]$outerOy=0, [int]$topOx=48, [int]$topOy=0) {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    return [ordered]@{
        up    = FaceObj (Make-UV $topOx $topOy $dx $dz)
        down  = FaceObj (Make-UV $outerOx $outerOy $dx $dz)
        north = FaceObj (Make-UV $outerOx $outerOy $dx $dy)
        south = FaceObj (Make-UV $outerOx $outerOy $dx $dy)
        east  = FaceObj (Make-UV $outerOx $outerOy $dz $dy)
        west  = FaceObj (Make-UV $outerOx $outerOy $dz $dy)
    }
}

$bpElems = New-Object System.Collections.ArrayList

# Central bright-yellow crown resting solidly on floor
[void]$bpElems.Add((Make-Box "base_pad" @(6.5, 0.0, 6.5) @(9.5, 0.5, 9.5) 0 0))
[void]$bpElems.Add((Make-Box "crown_hub" @(7.0, 0.5, 7.0) @(9.0, 2.0, 9.0) 0 0))
[void]$bpElems.Add((Make-Box "crown_collar" @(7.5, 2.0, 7.5) @(8.5, 2.5, 8.5) 96 16))
# Playful cocked dark brown banana stem tip
$stemRot = @{ angle = 22.5; axis = "z"; origin = @(8.0, 2.5, 8.0) }
[void]$bpElems.Add((Make-Elem "stem_lower" @(7.5, 2.5, 7.5) @(8.5, 4.0, 8.5) (BoxFaces @(7.5,2.5,7.5) @(8.5,4.0,8.5) 96 0) $stemRot))
$stemTipRot = @{ angle = 45; axis = "z"; origin = @(7.5, 3.8, 8.0) }
[void]$bpElems.Add((Make-Elem "stem_tip" @(7.0, 3.5, 7.5) @(8.0, 4.5, 8.5) (BoxFaces @(7.0,3.5,7.5) @(8.0,4.5,8.5) 96 0) $stemTipRot 0 $null (-0.008)))

# 4 Outward-curling sculpted peel petals — vibrant banana yellow rim framing soft cream flesh!
$nArch = @{ angle = -22.5; axis = "x"; origin = @(8.0, 1.5, 7.0) }
[void]$bpElems.Add((Make-Elem "petal_n_arch" @(6.5, 1.0, 4.0) @(9.5, 1.5, 7.5) (PeelSegFaces @(6.5,1.0,4.0) @(9.5,1.5,7.5) 0 0 48 32) $nArch 0 $null (-0.008)))
[void]$bpElems.Add((Make-Elem "petal_n_flat" @(6.5, 0.0, 2.0) @(9.5, 0.5, 4.5) (PeelSegFaces @(6.5,0.0,2.0) @(9.5,0.5,4.5) 0 0 56 32)))
$nTip = @{ angle = 22.5; axis = "x"; origin = @(8.0, 0.25, 2.0) }
[void]$bpElems.Add((Make-Elem "petal_n_tip"  @(7.0, 0.0, 0.5) @(9.0, 0.5, 2.0) (PeelSegFaces @(7.0,0.0,0.5) @(9.0,0.5,2.0) 96 16 96 16) $nTip 0 $null (-0.008)))

$sArch = @{ angle = 22.5; axis = "x"; origin = @(8.0, 1.5, 9.0) }
[void]$bpElems.Add((Make-Elem "petal_s_arch" @(6.5, 1.0, 8.5) @(9.5, 1.5, 12.0) (PeelSegFaces @(6.5,1.0,8.5) @(9.5,1.5,12.0) 0 0 48 32) $sArch 0 $null (-0.008)))
[void]$bpElems.Add((Make-Elem "petal_s_flat" @(6.5, 0.0, 11.5) @(9.5, 0.5, 14.0) (PeelSegFaces @(6.5,0.0,11.5) @(9.5,0.5,14.0) 0 0 56 32)))
$sTip = @{ angle = -22.5; axis = "x"; origin = @(8.0, 0.25, 14.0) }
[void]$bpElems.Add((Make-Elem "petal_s_tip"  @(7.0, 0.0, 14.0) @(9.0, 0.5, 15.5) (PeelSegFaces @(7.0,0.0,14.0) @(9.0,0.5,15.5) 96 16 96 16) $sTip 0 $null (-0.008)))

$eArch = @{ angle = -22.5; axis = "z"; origin = @(9.0, 1.5, 8.0) }
[void]$bpElems.Add((Make-Elem "petal_e_arch" @(8.5, 1.0, 6.5) @(12.0, 1.5, 9.5) (PeelSegFaces @(8.5,1.0,6.5) @(12.0,1.5,9.5) 0 0 64 32) $eArch 0 $null (-0.012)))
[void]$bpElems.Add((Make-Elem "petal_e_flat" @(11.5, 0.0, 6.5) @(14.0, 0.5, 9.5) (PeelSegFaces @(11.5,0.0,6.5) @(14.0,0.5,9.5) 0 0 72 32)))
$eTip = @{ angle = 22.5; axis = "z"; origin = @(14.0, 0.25, 8.0) }
[void]$bpElems.Add((Make-Elem "petal_e_tip"  @(14.0, 0.0, 7.0) @(15.5, 0.5, 9.0) (PeelSegFaces @(14.0,0.0,7.0) @(15.5,0.5,9.0) 96 16 96 16) $eTip 0 $null (-0.008)))

$wArch = @{ angle = 22.5; axis = "z"; origin = @(7.0, 1.5, 8.0) }
[void]$bpElems.Add((Make-Elem "petal_w_arch" @(4.0, 1.0, 6.5) @(7.5, 1.5, 9.5) (PeelSegFaces @(4.0,1.0,6.5) @(7.5,1.5,9.5) 0 0 64 32) $wArch 0 $null (-0.012)))
[void]$bpElems.Add((Make-Elem "petal_w_flat" @(2.0, 0.0, 6.5) @(4.5, 0.5, 9.5) (PeelSegFaces @(2.0,0.0,6.5) @(4.5,0.5,9.5) 0 0 72 32)))
$wTip = @{ angle = -22.5; axis = "z"; origin = @(2.0, 0.25, 8.0) }
[void]$bpElems.Add((Make-Elem "petal_w_tip"  @(0.5, 0.0, 7.0) @(2.0, 0.5, 9.0) (PeelSegFaces @(0.5,0.0,7.0) @(2.0,0.5,9.0) 96 16 96 16) $wTip 0 $null (-0.008)))

# Subtle bottom outer-yellow collar skirt wedges uniting crown base
[void]$bpElems.Add((Make-Box "crown_skirt_ne" @(8.5, 0.0, 5.5) @(10.5, 0.5, 7.5) 0 0 @{ angle = 45; axis = "y"; origin = @(8.0, 0.25, 8.0) } 0 (-0.012)))
[void]$bpElems.Add((Make-Box "crown_skirt_sw" @(5.5, 0.0, 8.5) @(7.5, 0.5, 10.5) 0 0 @{ angle = 45; axis = "y"; origin = @(8.0, 0.25, 8.0) } 0 (-0.016)))

$bpModel = [ordered]@{
    credit       = "tomyen banana_peel - Jappa 3D remodel"
    texture_size = @(128, 128)
    textures     = [ordered]@{ "0" = "tomyen:block/banana_peel_atlas"; particle = "tomyen:block/banana_peel_atlas" }
    elements     = $bpElems
}
Audit-Model $bpModel "banana_peel"
Save-ModelJson $bpModel "$modBlk\banana_peel.json"

# ==============================================================================
# 4. BURNING GEL (BLAZING INCANDESCENT FLAMES + SMOOTH AMBER NAPALM PUDDLE!)
# ==============================================================================
Write-Host "Building burning_gel ..." -ForegroundColor Cyan

$bgAtlas = New-Atlas 128 128
$PAL_BG_TAR   = @("#290e06", "#571b08", "#96330b", "#d46013", "#f79d25")
$PAL_BG_GEL   = @("#9c3309", "#d45e11", "#f28e1d", "#ffbf38", "#ffec8c")
$PAL_BG_FLAME = @("#e65610", "#ff8c1a", "#ffc233", "#ffe670", "#ffffd6")

# (0,0, 48x32) Viscous dark charred napalm crust with glowing orange molten veins
Paint-JappaPlate $bgAtlas 0 0 48 32 $PAL_BG_TAR -seed 19 -diagSheen $false -softBevel $true
for ($j = 0; $j -lt 32; $j++) {
    for ($i = 0; $i -lt 48; $i++) {
        $v = SmoothHash ([int]($i / 2)) ([int]($j / 2)) 91
        if ($v -gt 0.67) { Set-Px $bgAtlas $i $j (HexColor $PAL_BG_GEL[3]) }
        elseif ($v -gt 0.60) { Set-Px $bgAtlas $i $j (HexColor $PAL_BG_GEL[2]) }
    }
}
# (48,0, 32x32) Smooth bubbly glowing molten orange-amber napalm pool (NO dark corner squares!)
for ($j = 0; $j -lt 32; $j++) {
    for ($i = 0; $i -lt 32; $i++) {
        $b = SmoothHash ([int]($i / 2)) ([int]($j / 2)) 131
        $idx = [int][Math]::Round((ClampVal (1.8 + $b * 2.1) 0 3))
        Set-Px $bgAtlas (48 + $i) $j (HexColor $PAL_BG_GEL[$idx])
    }
}
# (96,0, 6x12) Tight blazing incandescent flame core tile (white-gold bottom -> vibrant yellow-orange top!)
Paint-FlameTile $bgAtlas 96 0 6 12 $PAL_BG_FLAME 57
# (0,32, 6x10) Tight vivid orange-amber mid flame tongue tile!
Paint-FlameTile $bgAtlas 0 32 6 10 @("#c7390a", "#ed6813", "#ff9d24", "#ffd24d") 83
# (32,32, 16x16) Glossy bubbling amber blister gel tile (even rich molten glow)
Paint-JappaPlate $bgAtlas 32 32 16 16 $PAL_BG_GEL -seed 141 -softBevel $true -diagSheen $false

$bgAtlas.Save("$texBlk\burning_gel_atlas.png", [System.Drawing.Imaging.ImageFormat]::Png)
$bgAtlas.Dispose()

$bgElems = New-Object System.Collections.ArrayList

# Organic overlapping puddle base lobes (y=0..0.5, +/-45° and 0°)
[void]$bgElems.Add((Make-Box "puddle_core"  @(3.0, 0.0, 3.0) @(13.0, 0.5, 13.0) 0 0 $null 10 0.0 $false))
[void]$bgElems.Add((Make-Box "puddle_diag1" @(3.5, 0.0, 3.5) @(12.5, 0.5, 12.5) 0 0 @{ angle = 45; axis = "y"; origin = @(8.0, 0.25, 8.0) } 10 (-0.008) $false))
[void]$bgElems.Add((Make-Box "puddle_lobe_n" @(4.5, 0.0, 1.5) @(11.0, 0.5, 5.0) 0 0 $null 10 (-0.008) $false))
[void]$bgElems.Add((Make-Box "puddle_lobe_e" @(11.0, 0.0, 4.5) @(14.5, 0.5, 11.5) 0 0 $null 10 (-0.012) $false))
[void]$bgElems.Add((Make-Box "puddle_lobe_s" @(5.0, 0.0, 11.5) @(10.5, 0.5, 14.5) 0 0 $null 10 (-0.012) $false))
[void]$bgElems.Add((Make-Box "puddle_lobe_w" @(1.5, 0.0, 5.5) @(4.5, 0.5, 11.0) 0 0 $null 10 (-0.012) $false))

# Rich molten amber satellite droplets (no harsh black/yellow checkerboard!)
[void]$bgElems.Add((Make-Box "splat_1" @(1.0, 0.0, 2.0) @(2.5, 0.5, 3.5) 48 0 $null 12 0.0 $false))
[void]$bgElems.Add((Make-Box "splat_2" @(13.5, 0.0, 1.5) @(15.0, 0.5, 3.0) 48 0 @{ angle = 45; axis = "y"; origin = @(14.25, 0.25, 2.25) } 12 0.0 $false))
[void]$bgElems.Add((Make-Box "splat_3" @(13.0, 0.0, 13.0) @(15.0, 0.5, 14.5) 48 0 $null 12 0.0 $false))
[void]$bgElems.Add((Make-Box "splat_4" @(1.5, 0.0, 13.0) @(3.0, 0.5, 15.0) 48 0 @{ angle = -45; axis = "y"; origin = @(2.25, 0.25, 14.0) } 12 0.0 $false))

# Raised molten amber-orange gel mounds (y=0.5..2.0)
[void]$bgElems.Add((Make-Box "gel_pool_mid" @(4.5, 0.5, 4.5) @(11.5, 1.0, 11.5) 48 0 $null 13 0.0 $false))
[void]$bgElems.Add((Make-Box "gel_pool_d"   @(5.0, 0.5, 5.0) @(11.0, 1.0, 11.0) 48 0 @{ angle = 45; axis = "y"; origin = @(8.0, 0.75, 8.0) } 13 (-0.008) $false))
[void]$bgElems.Add((Make-Box "gel_blob_1"   @(5.5, 1.0, 6.0) @(9.5, 1.5, 10.0) 32 32 $null 14 0.0 $false))
[void]$bgElems.Add((Make-Box "gel_blob_2"   @(8.5, 1.0, 5.0) @(10.5, 1.5, 7.0) 32 32 @{ angle = 45; axis = "y"; origin = @(9.5, 1.25, 6.0) } 14 (-0.008) $false))
[void]$bgElems.Add((Make-Box "gel_blob_3"   @(5.0, 0.5, 10.5) @(7.5, 1.0, 12.5) 32 32 $null 13 0.0 $false))
[void]$bgElems.Add((Make-Box "gel_bubble_hi" @(6.5, 1.5, 7.0) @(8.5, 2.0, 9.0) 96 0 $null 15 0.0 $false))

# Blazing sculpted 3D incandescent flame tongues (tightly matched flame tile UV!)
[void]$bgElems.Add((Make-Box "flame_core_a" @(7.0, 1.5, 7.5) @(8.5, 6.5, 8.5) 96 0 @{ angle = 22.5; axis = "y"; origin = @(7.75, 4.0, 8.0) } 15 0.0 $false))
[void]$bgElems.Add((Make-Box "flame_core_b" @(7.5, 1.5, 7.0) @(8.5, 5.0, 9.0) 96 0 @{ angle = -22.5; axis = "y"; origin = @(8.0, 3.25, 8.0) } 15 (-0.008) $false))
[void]$bgElems.Add((Make-Box "flame_core_tip" @(7.5, 6.0, 7.5) @(8.0, 8.0, 8.0) 96 0 @{ angle = 22.5; axis = "x"; origin = @(7.75, 6.0, 7.75) } 15 0.0 $false))
[void]$bgElems.Add((Make-Box "flame_n" @(6.0, 1.0, 4.5) @(7.5, 4.5, 5.5) 0 32 @{ angle = 22.5; axis = "x"; origin = @(6.75, 1.0, 5.0) } 15 0.0 $false))
[void]$bgElems.Add((Make-Box "flame_s" @(8.5, 1.0, 10.0) @(10.0, 4.0, 11.0) 0 32 @{ angle = -22.5; axis = "x"; origin = @(9.25, 1.0, 10.5) } 15 0.0 $false))
[void]$bgElems.Add((Make-Box "flame_e" @(10.5, 1.0, 6.0) @(11.5, 5.0, 7.5) 0 32 @{ angle = -22.5; axis = "z"; origin = @(11.0, 1.0, 6.75) } 15 0.0 $false))
[void]$bgElems.Add((Make-Box "flame_w" @(4.5, 1.0, 8.5) @(5.5, 4.0, 10.0) 0 32 @{ angle = 22.5; axis = "z"; origin = @(5.0, 1.0, 9.25) } 15 0.0 $false))
[void]$bgElems.Add((Make-Box "flame_sw" @(4.0, 0.5, 11.5) @(5.0, 3.0, 12.5) 0 32 @{ angle = 45; axis = "y"; origin = @(4.5, 1.75, 12.0) } 15 0.0 $false))
[void]$bgElems.Add((Make-Box "flame_ne" @(10.0, 0.5, 3.5) @(11.0, 2.5, 4.5) 0 32 @{ angle = -45; axis = "y"; origin = @(10.5, 1.5, 4.0) } 15 0.0 $false))
[void]$bgElems.Add((Make-Box "ember_1"  @(6.5, 5.5, 9.0) @(7.0, 6.0, 9.5) 96 0 $null 15 0.0 $false))
[void]$bgElems.Add((Make-Box "ember_2"  @(9.5, 4.5, 6.0) @(10.0, 5.0, 6.5) 96 0 $null 15 0.0 $false))

$bgModel = [ordered]@{
    credit           = "tomyen burning_gel - Jappa 3D remodel"
    ambientocclusion = $false
    texture_size     = @(128, 128)
    textures         = [ordered]@{ "0" = "tomyen:block/burning_gel_atlas"; particle = "tomyen:block/burning_gel_atlas" }
    elements         = $bgElems
}
Audit-Model $bgModel "burning_gel"
Save-ModelJson $bgModel "$modBlk\burning_gel.json"

Write-Host "ALL 10 POLISHED v2 MODEL JSONS BUILT & AUDITED WITH 0 VIOLATIONS!" -ForegroundColor Green
