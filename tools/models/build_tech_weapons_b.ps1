# ==============================================================================
# Build script for TOMYEN Backlog #3: Tech Weapons Part B (4) + 4 Utility Gadgets
# Generates 11 sculpted 3D models & 128x128 Mojang Jappa texture atlases:
#   Items:  apothecary_injector, platform_foam_gun, siphon_beam, turret_briefcase,
#           cave_flare_launcher, pocket_vault_relay
#   Blocks: deployed_turret, foam_platform, sticky_flare, portable_field_stove,
#           boss_trophy_stand
# Strict 2.000 px/voxel (0 mixels, 0 stretch), valid angles {-45,-22.5,0,22.5,45},
# 0 Audit-Model violations, UTF-8 without BOM.
# ==============================================================================
$ErrorActionPreference = "Stop"

$RootDir = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
. (Join-Path $RootDir "tools\jappa_3d_helpers.ps1")

$ItemTexDir  = Join-Path $RootDir "src\main\resources\assets\tomyen\textures\item"
$BlockTexDir = Join-Path $RootDir "src\main\resources\assets\tomyen\textures\block"
$ItemModDir  = Join-Path $RootDir "src\main\resources\assets\tomyen\models\item"
$BlockModDir = Join-Path $RootDir "src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $ItemTexDir, $BlockTexDir, $ItemModDir, $BlockModDir | Out-Null

function Save-Atlas($bmp, [string]$path) {
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Save-Model($model, [string]$outPath, [string]$label) {
    Audit-Model $model $label 2.0 128 128
    $json = $model | ConvertTo-Json -Depth 12
    [System.IO.File]::WriteAllText($outPath, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outPath ($($model.elements.Count) elements)" -ForegroundColor Cyan
}

function BoxFaces([double[]]$from, [double[]]$to, [int]$sx, [int]$sy, [int]$tx = -1, [int]$ty = -1, [int]$nx = -1, [int]$ny = -1, [int]$ux = -1, [int]$uy = -1) {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    if ($tx -lt 0) { $tx = $sx; $ty = $sy }
    if ($nx -lt 0) { $nx = $sx; $ny = $sy }
    if ($ux -lt 0) { $ux = $tx; $uy = $ty }
    $uvN  = Make-UV $nx $ny $dx $dy
    $uvS  = Make-UV $sx $sy $dx $dy
    $uvEW = Make-UV $sx $sy $dz $dy
    $uvU  = Make-UV $tx $ty $dx $dz
    $uvD  = Make-UV $ux $uy $dx $dz
    return [ordered]@{
        north = FaceObj $uvN
        south = FaceObj $uvS
        east  = FaceObj $uvEW
        west  = FaceObj $uvEW
        up    = FaceObj $uvU
        down  = FaceObj $uvD
    }
}

# Per-face UV mapper guaranteeing exact 2.000 px/voxel density on 128x128 atlas
function Make-Faces {
    param(
        [double[]]$from, [double[]]$to,
        [int[]]$base,
        [int[]]$north = $null, [int[]]$south = $null,
        [int[]]$east  = $null, [int[]]$west  = $null,
        [int[]]$up    = $null, [int[]]$down  = $null
    )
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    $n = if ($north) { $north } else { $base }
    $s = if ($south) { $south } else { $base }
    $e = if ($east)  { $east  } else { $base }
    $w = if ($west)  { $west  } else { $base }
    $u = if ($up)    { $up    } else { $base }
    $d = if ($down)  { $down  } else { $base }
    return [ordered]@{
        north = FaceObj (Make-UV $n[0] $n[1] $dx $dy)
        south = FaceObj (Make-UV $s[0] $s[1] $dx $dy)
        east  = FaceObj (Make-UV $e[0] $e[1] $dz $dy)
        west  = FaceObj (Make-UV $w[0] $w[1] $dz $dy)
        up    = FaceObj (Make-UV $u[0] $u[1] $dx $dz)
        down  = FaceObj (Make-UV $d[0] $d[1] $dx $dz)
    }
}

# Paint painterly glass liquid tube/vial with meniscus, soft bubbles, and glass glint
function Paint-GlassLiquid {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$liqPal, [string[]]$glassPal, [int]$liquidRows = -1, [int]$seed = 7)
    $lCols = @($liqPal | ForEach-Object { HexColor $_ })
    $gCols = @($glassPal | ForEach-Object { HexColor $_ })
    if ($liquidRows -lt 0) { $liquidRows = $rh }
    $topRow = $rh - $liquidRows
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $isEdge = ($i -eq 0 -or $i -eq ($rw - 1))
            if ($j -lt $topRow) {
                # Empty tinted glass headspace
                $val = 2.2 + (0.5 - ($i / [double][Math]::Max(1, $rw - 1))) * 0.8
                if ($i -eq 1) { $val += 1.2 }
                $c = $gCols[[int][Math]::Round((ClampVal $val 0 4))]
            } else {
                # Glowing liquid interior with subtle radial/vertical gradient + soft glass rim
                $v = ($j - $topRow) / [double][Math]::Max(1, $liquidRows - 1)
                $u = $i / [double][Math]::Max(1, $rw - 1)
                $val = 2.7 - $v * 1.15 - [Math]::Abs($u - 0.35) * 1.1 + ((SmoothHash $i $j $seed) - 0.5) * 0.45
                if ($j -eq $topRow) { $val += 0.9 } # bright meniscus
                if ($isEdge) { $val -= 0.7 }
                $c = $lCols[[int][Math]::Round((ClampVal $val 0 4))]
                if ($i -eq 1 -and $j -gt $topRow -and $j -lt ($rh - 1) -and (($j % 3) -ne 0)) {
                    $c = $lCols[4] # crisp specular glass streak
                }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

# Paint a fluted dark gunmetal revolver cylinder loaded with visible golden brass shells
function Paint-FlareCylinder {
    param($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$steelPal, [string[]]$brassPal)
    $sC = @($steelPal | ForEach-Object { HexColor $_ })
    $bC = @($brassPal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $inBand = ($j -eq 1 -or $j -eq 2 -or $j -eq 4 -or $j -eq 5)
            $inShell = ($i -ge 1 -and $i -le ($rw - 2))
            if ($inBand -and $inShell) {
                $idx = if ($j -eq 1 -or $j -eq 4) { 3 } else { 2 }
                if ($i -eq ($rw - 2)) { $idx = 4 } # brass rim highlight
                Set-Px $bmp ($rx + $i) ($ry + $j) $bC[$idx]
            } else {
                $idx = if ($j -eq 0 -or $j -eq ($rh - 1)) { 1 } elseif ($j -eq 3) { 0 } else { 2 }
                Set-Px $bmp ($rx + $i) ($ry + $j) $sC[$idx]
            }
        }
    }
}

# Standard rifle/cannon display transforms (barrel pointing North -Z)
function RifleDisplay([double]$guiScale = 0.56, [double]$fpScale = 0.62, [double]$tpScale = 0.68) {
    return [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 1.5, -1.5); scale = @($tpScale, $tpScale, $tpScale) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 1.5, -1.5); scale = @($tpScale, $tpScale, $tpScale) }
        firstperson_righthand = [ordered]@{ rotation = @(0, -8, 0); translation = @(0.5, 3.5, -0.5); scale = @($fpScale, $fpScale, $fpScale) }
        firstperson_lefthand  = [ordered]@{ rotation = @(0, -8, 0); translation = @(0.5, 3.5, -0.5); scale = @($fpScale, $fpScale, $fpScale) }
        gui                   = [ordered]@{ rotation = @(24, -45, 0); translation = @(0.5, 0.5, 0); scale = @($guiScale, $guiScale, $guiScale) }
        ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.42, 0.42, 0.42) }
        fixed                 = [ordered]@{ rotation = @(0, -90, 0); translation = @(0, 0.5, 0); scale = @(0.65, 0.65, 0.65) }
    }
}

# Compact handheld gadget/pistol display transforms
function GadgetDisplay([double]$guiScale = 0.82, [double]$fpScale = 0.72, [double]$tpScale = 0.68) {
    return [ordered]@{
        thirdperson_righthand = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 1.5, -0.5); scale = @($tpScale, $tpScale, $tpScale) }
        thirdperson_lefthand  = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 1.5, -0.5); scale = @($tpScale, $tpScale, $tpScale) }
        firstperson_righthand = [ordered]@{ rotation = @(0, -12, 0); translation = @(1.0, 3.5, 0.5); scale = @($fpScale, $fpScale, $fpScale) }
        firstperson_lefthand  = [ordered]@{ rotation = @(0, -12, 0); translation = @(1.0, 3.5, 0.5); scale = @($fpScale, $fpScale, $fpScale) }
        gui                   = [ordered]@{ rotation = @(28, -42, 0); translation = @(0, 0.5, 0); scale = @($guiScale, $guiScale, $guiScale) }
        ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.48, 0.48, 0.48) }
        fixed                 = [ordered]@{ rotation = @(0, -90, 0); translation = @(0, 0, 0); scale = @(0.75, 0.75, 0.75) }
    }
}

function Paint-HazardStripe($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $blk = HexColor "#1e2128"; $blkH = HexColor "#313640"
    $yel = HexColor "#e3a522"; $yelH = HexColor "#ffd15c"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $band = (($i + $j) % 6) -lt 3
            $col = if ($band) { if ($j -eq 0) { $yelH } else { $yel } } else { if ($j -eq 0) { $blkH } else { $blk } }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

# Custom Jappa palettes matching Approved Concept Panels 4 & 5 + 16x16 GUI Sprites
$P_ORANGE_SAFE = @("#822909", "#b83f0e", "#e85c17", "#ff822b", "#ffb35c")
$P_YELLOW_SAFE = @("#8f570d", "#c48016", "#edb021", "#ffd242", "#ffec8a")
$P_AMBER_GOLD  = @("#75420c", "#a86114", "#d9891e", "#f5b53d", "#ffe382")
$P_FOAM_CREAM  = @("#d4aa52", "#ebd07a", "#fae7a2", "#fff5cc", "#fffdf0")
$P_FOAM_LIQ    = @("#8c4a0e", "#c77118", "#f29f24", "#ffc94d", "#fff1ad")
$P_TONIC_GREEN = @("#0f5926", "#1b8f3a", "#34cc52", "#73f57d", "#caffc7")
$P_GLASS_TINT  = @("#557d7d", "#74a6a6", "#99cccc", "#c2ebeb", "#e8ffff")
$P_CHARCOAL    = @("#181c24", "#262c38", "#373f4f", "#4c576b", "#67748c")
$P_DEEPSLATE   = @("#23252b", "#333740", "#464b57", "#5c6373", "#788091")
$P_RED_EYE     = @("#5c0b12", "#9e141e", "#e6222c", "#ff5e57", "#ffcdc7")
$P_FIRE_COAL   = @("#5e170a", "#9e2b0d", "#db4d14", "#f78420", "#ffe066")
$P_CORK        = @("#66472c", "#8a6340", "#ad8056", "#cc9e72", "#e6bc93")
$P_BRASS_RICH  = @("#5e4014", "#8f651f", "#c29132", "#e6ba4c", "#ffdf78")
$P_WALNUT      = @("#362011", "#54331a", "#754926", "#96633a", "#b88254")
$P_MINT_SCREEN = @("#104d45", "#1a8573", "#2ec9a5", "#75f5d1", "#d4fff0")

# ==============================================================================
# 1. APOTHECARY INJECTOR (Hero Remodel — Brass & Oak Syringe-Injector Carbine)
#    Matches apothecary_injector_gui.png (corked plump green flask, rear brass
#    T-plunger, glowing emerald barrel chamber, angled wood grip, needle tip)
#    + Concept Panel 4 (clockwork gears, pressure gauge, oak/brass craftsmanship)
# ==============================================================================
function Build-ApothecaryInjector {
    $bmp = New-Atlas 128 128
    # (0,0) Rich walnut/oak wood grain 40x24
    Paint-JappaPlate  $bmp 0  0  40 24 $P_WALNUT        -seed 11 -woodGrain $true -diagSheen $false -aoBottom $true
    # (42,0) Deep dark oak grip 28x20
    Paint-JappaPlate  $bmp 42 0  28 20 $PAL_DARK_WOOD   -seed 13 -woodGrain $true -diagSheen $false
    # (72,0) Burnished golden brass 36x24
    Paint-JappaPlate  $bmp 72 0  36 24 $P_BRASS_RICH    -seed 17 -diagSheen $true
    # (0,26) Gleaming surgical steel barrel & needle 40x20
    Paint-JappaPlate  $bmp 0  26 40 20 $PAL_STEEL_BRIGHT -seed 19 -diagSheen $true
    # (42,26) Dark forged iron fittings 32x20
    Paint-JappaPlate  $bmp 42 26 32 20 $PAL_IRON_DARK   -seed 23 -diagSheen $false
    # (76,26) Plump alchemical flask tonic liquid (8x8 exact) — vibrant full emerald glow w/ glass glint & meniscus!
    Paint-GlassLiquid $bmp 76 26 8  8  $P_TONIC_GREEN $P_GLASS_TINT -liquidRows 7 -seed 29
    Set-Px $bmp 77 27 (HexColor "#e8ffff"); Set-Px $bmp 77 28 (HexColor "#caffc7"); Set-Px $bmp 77 29 (HexColor "#caffc7")
    Set-Px $bmp 80 28 (HexColor "#caffc7"); Set-Px $bmp 81 30 (HexColor "#73f57d")
    # (90,26) Horizontal glowing tonic sight-chamber tube (24x12)
    Paint-GlassLiquid $bmp 90 26 24 12 $P_TONIC_GREEN $P_GLASS_TINT -liquidRows 12 -seed 31
    Set-Px $bmp 94 29 (HexColor "#caffc7"); Set-Px $bmp 95 29 (HexColor "#caffc7")
    Set-Px $bmp 102 31 (HexColor "#caffc7"); Set-Px $bmp 108 28 (HexColor "#caffc7")
    # (0,48) Clear tinted glass vial neck & lip 20x16
    Paint-JappaPlate  $bmp 0  48 20 16 $P_GLASS_TINT    -seed 37 -diagSheen $true
    # (22,48) Tapered cork stopper 16x16
    Paint-JappaPlate  $bmp 22 48 16 16 $P_CORK          -seed 41 -woodGrain $true -diagSheen $false
    # (40,48) Brass pressure gauge dial face (4x4 px = 2x2 vox!)
    Paint-JappaPlate  $bmp 40 48 4  4  $PAL_BONE        -seed 43 -diagSheen $false -softBevel $false
    Set-Px $bmp 40 48 (HexColor "#8f651f"); Set-Px $bmp 43 48 (HexColor "#8f651f")
    Set-Px $bmp 40 51 (HexColor "#8f651f"); Set-Px $bmp 43 51 (HexColor "#8f651f")
    Set-Px $bmp 41 50 (HexColor "#23272e"); Set-Px $bmp 42 49 (HexColor "#e6222c")
    # (48,48) Brass clockwork gear face (4x4 px = 2x2 vox)
    Paint-JappaPlate  $bmp 48 48 4  4  $P_BRASS_RICH    -seed 47 -diagSheen $true -softBevel $true
    Set-Px $bmp 49 49 (HexColor "#5e4014"); Set-Px $bmp 50 50 (HexColor "#5e4014")
    # (58,48) Glowing capillary feed line (16x8)
    Paint-GlowCore    $bmp 58 48 16 8  $P_TONIC_GREEN

    Save-Atlas $bmp (Join-Path $ItemTexDir "apothecary_injector_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # --- Rear Brass Syringe Plunger T-Handle (+Z rear — sleek iconic sprite feature!) ---
    [void]$els.Add((Make-Elem "breech_cap"     @(6.75, 6.25, 13.5) @(9.25, 9.25, 15.0) (Make-Faces @(6.75, 6.25, 13.5) @(9.25, 9.25, 15.0) @(72,0))))
    [void]$els.Add((Make-Elem "plunger_rod"    @(7.5,  7.25, 15.0) @(8.5,  8.25, 18.0) (Make-Faces @(7.5,  7.25, 15.0) @(8.5,  8.25, 18.0) @(0,26))))
    [void]$els.Add((Make-Elem "plunger_ring"   @(7.25, 7.0,  17.0) @(8.75, 8.5,  18.0) (Make-Faces @(7.25, 7.0,  17.0) @(8.75, 8.5,  18.0) @(72,0))))
    [void]$els.Add((Make-Elem "plunger_tbar"   @(6.0,  7.0,  18.0) @(10.0, 8.5,  19.0) (Make-Faces @(6.0,  7.0,  18.0) @(10.0, 8.5,  19.0) @(72,0))))
    [void]$els.Add((Make-Elem "plunger_tvert"  @(7.25, 6.0,  18.0) @(8.75, 9.5,  19.0) (Make-Faces @(7.25, 6.0,  18.0) @(8.75, 9.5,  19.0) @(72,0)) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "plunger_knob"   @(7.5,  7.25, 19.0) @(8.5,  8.25, 19.5) (Make-Faces @(7.5,  7.25, 19.0) @(8.5,  8.25, 19.5) @(72,0))))

    # --- Angled Walnut Pistol Grip & Brass Lever-Loop Trigger Guard (exact shared pivot!) ---
    $gRot = [ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 6.5, 12.75) }
    [void]$els.Add((Make-Elem "grip_neck"      @(7.0,  5.5,  12.0) @(9.0,  7.0,  14.5) (Make-Faces @(7.0,  5.5,  12.0) @(9.0,  7.0,  14.5) @(0,0))))
    [void]$els.Add((Make-Elem "grip_wood"      @(7.0,  2.0,  11.5) @(9.0,  6.5,  14.0) (Make-Faces @(7.0,  2.0,  11.5) @(9.0,  6.5,  14.0) @(42,0)) -rot $gRot))
    [void]$els.Add((Make-Elem "grip_pommel"    @(6.75, 1.0,  11.25) @(9.25, 2.0, 14.25) (Make-Faces @(6.75, 1.0, 11.25) @(9.25, 2.0, 14.25) @(72,0)) -rot $gRot))
    [void]$els.Add((Make-Elem "guard_bot"      @(7.5,  3.5,  8.5)  @(8.5,  4.0,  12.0) (Make-Faces @(7.5,  3.5,  8.5)  @(8.5,  4.0,  12.0) @(72,0))))
    [void]$els.Add((Make-Elem "guard_front"    @(7.5,  4.0,  8.0)  @(8.5,  6.5,  9.0)  (Make-Faces @(7.5,  4.0,  8.0)  @(8.5,  6.5,  9.0)  @(72,0)) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 4.0, 8.5) }) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "trigger"        @(7.75, 4.5,  10.25) @(8.25, 6.0, 10.75) (Make-Faces @(7.75, 4.5, 10.25) @(8.25, 6.0, 10.75) @(42,26)) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 6.0, 10.5) })))
    [void]$els.Add((Make-Elem "hammer"         @(7.5,  9.0,  13.25) @(8.5,  11.0, 14.25) (Make-Faces @(7.5, 9.0, 13.25) @(8.5, 11.0, 14.25) @(72,0)) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 9.0, 13.75) })))

    # --- Sculpted Walnut & Brass Receiver with Glowing Emerald Sight Chamber ---
    [void]$els.Add((Make-Elem "receiver_wood"  @(6.75, 6.0,  4.5)  @(9.25, 7.5,  13.5) (Make-Faces @(6.75, 6.0,  4.5)  @(9.25, 7.5,  13.5) @(0,0))))
    [void]$els.Add((Make-Elem "chamber_glow"   @(7.0,  7.5,  4.5)  @(9.0,  9.5,  12.5) (Make-Faces @(7.0,  7.5,  4.5)  @(9.0,  9.5,  12.5) @(90,26)) -light 14))
    [void]$els.Add((Make-Elem "chamber_rail_l" @(6.75, 7.5,  5.0)  @(7.25, 8.0,  12.5) (Make-Faces @(6.75, 7.5,  5.0)  @(7.25, 8.0,  12.5) @(72,0))))
    [void]$els.Add((Make-Elem "chamber_rail_r" @(8.75, 7.5,  5.0)  @(9.25, 8.0,  12.5) (Make-Faces @(8.75, 7.5,  5.0)  @(9.25, 8.0,  12.5) @(72,0))))
    [void]$els.Add((Make-Elem "chamber_rib_t"  @(7.5,  9.25, 5.0)  @(8.5,  9.75, 9.5)  (Make-Faces @(7.5,  9.25, 5.0)  @(8.5,  9.75, 9.5)  @(72,0))))
    [void]$els.Add((Make-Elem "collar_rear"    @(6.5,  5.75, 12.0) @(9.5,  9.75, 13.5) (Make-Faces @(6.5,  5.75, 12.0) @(9.5,  9.75, 13.5) @(72,0))))
    [void]$els.Add((Make-Elem "collar_mid"     @(6.5,  5.75, 4.5)  @(9.5,  9.75, 5.5)  (Make-Faces @(6.5,  5.75, 4.5)  @(9.5,  9.75, 5.5)  @(72,0))))
    [void]$els.Add((Make-Elem "under_pump"     @(7.25, 5.0,  5.5)  @(8.75, 6.0,  8.5)  (Make-Faces @(7.25, 5.0,  5.5)  @(8.75, 6.0,  8.5)  @(42,26))))

    # Compact flush brass clockwork gears on receiver flanks (no giant floating diamonds!)
    [void]$els.Add((Make-Elem "gear_l0"        @(6.0,  6.75, 10.5) @(6.5,  8.75, 12.5) (Make-Faces @(6.0,  6.75, 10.5) @(6.5,  8.75, 12.5) @(48,48))))
    [void]$els.Add((Make-Elem "gear_l45"       @(6.0,  6.75, 10.5) @(6.5,  8.75, 12.5) (Make-Faces @(6.0,  6.75, 10.5) @(6.5,  8.75, 12.5) @(48,48)) -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(6.25, 7.75, 11.5) }) -inflate (-0.01)))
    [void]$els.Add((Make-Elem "gear_r0"        @(9.5,  6.75, 10.5) @(10.0, 8.75, 12.5) (Make-Faces @(9.5,  6.75, 10.5) @(10.0, 8.75, 12.5) @(48,48))))
    [void]$els.Add((Make-Elem "gear_r45"       @(9.5,  6.75, 10.5) @(10.0, 8.75, 12.5) (Make-Faces @(9.5,  6.75, 10.5) @(10.0, 8.75, 12.5) @(48,48)) -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(9.75, 7.75, 11.5) }) -inflate (-0.01)))

    # --- Iconic Plump Corked Alchemical Tonic Potion Flask (tilted +22.5 deg back!) ---
    $vPivot = @(8.0, 9.25, 10.5)
    $vRot   = [ordered]@{ angle = 22.5; axis = "x"; origin = $vPivot }
    [void]$els.Add((Make-Elem "vial_cup"       @(6.75, 8.75, 9.25) @(9.25, 9.75, 11.75) (Make-Faces @(6.75, 8.75, 9.25) @(9.25, 9.75, 11.75) @(72,0)) -rot $vRot))
    [void]$els.Add((Make-Elem "vial_base"      @(6.75, 9.75, 9.25) @(9.25, 10.25, 11.75) (Make-Faces @(6.75, 9.75, 9.25) @(9.25, 10.25, 11.75) @(76,26)) -rot $vRot -light 14))
    [void]$els.Add((Make-Elem "vial_bulb"      @(6.25, 10.25, 8.75) @(9.75, 12.75, 12.25) (Make-Faces @(6.25, 10.25, 8.75) @(9.75, 12.75, 12.25) @(76,26)) -rot $vRot -light 14))
    [void]$els.Add((Make-Elem "vial_shoulder"  @(6.75, 12.75, 9.25) @(9.25, 13.25, 11.75) (Make-Faces @(6.75, 12.75, 9.25) @(9.25, 13.25, 11.75) @(0,48)) -rot $vRot))
    [void]$els.Add((Make-Elem "vial_neck"      @(7.25, 13.25, 9.75) @(8.75, 14.25, 11.25) (Make-Faces @(7.25, 13.25, 9.75) @(8.75, 14.25, 11.25) @(0,48)) -rot $vRot))
    [void]$els.Add((Make-Elem "vial_lip"       @(7.0,  14.25, 9.5)  @(9.0,  14.75, 11.5)  (Make-Faces @(7.0,  14.25, 9.5)  @(9.0,  14.75, 11.5)  @(0,48)) -rot $vRot))
    [void]$els.Add((Make-Elem "vial_cork"      @(7.25, 14.75, 9.75) @(8.75, 15.75, 11.25) (Make-Faces @(7.25, 14.75, 9.75) @(8.75, 15.75, 11.25) @(22,48)) -rot $vRot))

    # --- Compact Brass Pressure Gauge Dial (nestled cleanly on forward collar) ---
    [void]$els.Add((Make-Elem "gauge_stem"     @(7.5,  9.75, 4.75) @(8.5,  10.25, 5.25) (Make-Faces @(7.5,  9.75, 4.75) @(8.5,  10.25, 5.25) @(72,0))))
    [void]$els.Add((Make-Elem "gauge_body"     @(7.0,  10.25, 4.5) @(9.0,  12.25, 5.5)  (Make-Faces @(7.0,  10.25, 4.5) @(9.0,  12.25, 5.5)  @(72,0) -north @(40,48) -south @(40,48))))

    # --- Sculpted Walnut Forend, Brass-Ringed Barrel & Gleaming Syringe Needle (-Z) ---
    [void]$els.Add((Make-Elem "forend_wood"    @(7.0,  6.25, -2.5) @(9.0,  7.75, 4.5)   (Make-Faces @(7.0,  6.25, -2.5) @(9.0,  7.75, 4.5)   @(0,0))))
    [void]$els.Add((Make-Elem "barrel_steel"   @(7.25, 7.75, -5.0) @(8.75, 9.25, 4.5)   (Make-Faces @(7.25, 7.75, -5.0) @(8.75, 9.25, 4.5)   @(0,26))))
    [void]$els.Add((Make-Elem "capillary_tube" @(7.75, 9.25, -2.0) @(8.25, 9.75, 4.5)   (Make-Faces @(7.75, 9.25, -2.0) @(8.25, 9.75, 4.5)   @(58,48)) -light 12))
    [void]$els.Add((Make-Elem "barrel_ring1"   @(6.75, 6.0,  1.0)  @(9.25, 9.5,  2.0)   (Make-Faces @(6.75, 6.0,  1.0)  @(9.25, 9.5,  2.0)   @(72,0))))
    [void]$els.Add((Make-Elem "barrel_ring2"   @(6.75, 6.0,  -3.0) @(9.25, 9.5,  -2.0)  (Make-Faces @(6.75, 6.0,  -3.0) @(9.25, 9.5,  -2.0)  @(72,0))))
    [void]$els.Add((Make-Elem "needle_hub"     @(7.25, 7.5,  -6.0) @(8.75, 9.0,  -5.0)  (Make-Faces @(7.25, 7.5,  -6.0) @(8.75, 9.0,  -5.0)  @(72,0))))
    [void]$els.Add((Make-Elem "needle_ferrule" @(7.5,  7.75, -7.5) @(8.5,  8.75, -6.0)  (Make-Faces @(7.5,  7.75, -7.5) @(8.5,  8.75, -6.0)  @(0,26))))
    [void]$els.Add((Make-Elem "needle_tip"     @(7.75, 8.0,  -11.5) @(8.25, 8.5, -7.5)  (Make-Faces @(7.75, 8.0,  -11.5) @(8.25, 8.5, -7.5)  @(0,26))))

    $model = [ordered]@{
        credit       = "tomyen apothecary_injector - Hero Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/apothecary_injector_atlas"; particle = "tomyen:item/apothecary_injector_atlas" }
        display      = (RifleDisplay 0.52 0.60 0.66)
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "apothecary_injector.json") "apothecary_injector"
}

# ==============================================================================
# 2. PLATFORM FOAM GUN (Hero Remodel — Safety-Yellow & Charcoal Foam Sprayer)
#    Matches platform_foam_gun_gui.png (vivid safety-yellow body & guard loop,
#    sleek charcoal barrel, angled glowing golden-amber foam canister bottle,
#    bright creamy-white foam puff & drip) + Concept Panel 4 (hazard rail, top bar)
# ==============================================================================
function Build-PlatformFoamGun {
    $bmp = New-Atlas 128 128
    # (0,0) Matte industrial charcoal 40x24
    Paint-JappaPlate  $bmp 0  0  40 24 $P_CHARCOAL     -seed 51 -diagSheen $false -aoBottom $true
    # (42,0) Vivid industrial safety yellow 36x24
    Paint-JappaPlate  $bmp 42 0  36 24 $P_YELLOW_SAFE  -seed 53 -diagSheen $true
    # (80,0) Brushed gunmetal steel nozzle & rails 28x24
    Paint-JappaPlate  $bmp 80 0  28 24 $PAL_IRON_FRAME -seed 57 -diagSheen $true
    # (0,26) Crisp black/yellow hazard stripe strip 28x10
    Paint-HazardStripe $bmp 0 26 28 10
    # (30,26) Fluffy warm cream-vanilla foam puff 24x20
    Paint-GlowCore    $bmp 30 26 24 20 $P_FOAM_CREAM
    # Add soft bubbly foam highlights
    foreach ($pt in @(@(36,31),@(37,31),@(42,33),@(44,37),@(39,40))) {
        Set-Px $bmp $pt[0] $pt[1] (HexColor "#fff9db")
    }
    # (56,26) Recessed dark vents on yellow housing 16x12
    Paint-Vents       $bmp 56 26 16 12 $P_CHARCOAL     -horizontal $false
    # (74,26) Glowing translucent golden-amber foam canister glass (8x7 px exact!) — 2px bright glass top + 5px golden amber foam!
    Paint-GlassLiquid $bmp 74 26 8  7  $P_FOAM_LIQ $P_GLASS_TINT -liquidRows 5 -seed 59
    Set-Px $bmp 75 27 (HexColor "#ffffff"); Set-Px $bmp 76 27 (HexColor "#e8ffff")
    Set-Px $bmp 75 28 (HexColor "#fff5cc"); Set-Px $bmp 75 29 (HexColor "#fff5cc")
    # (92,26) Deep dark barrel bore 12x12
    Paint-JappaPlate  $bmp 92 26 12 12 @("#0d1015","#141820","#1c212b","#262c38","#323a4a") -seed 61 -diagSheen $false

    Save-Atlas $bmp (Join-Path $ItemTexDir "platform_foam_gun_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # --- Rear Safety-Yellow Molded Housing, Louver Vents & Guarded Pistol Grip ---
    [void]$els.Add((Make-Elem "rear_housing"   @(6.0,  7.0,  9.5)  @(10.0, 11.0, 15.0) (Make-Faces @(6.0,  7.0,  9.5)  @(10.0, 11.0, 15.0) @(42,0))))
    [void]$els.Add((Make-Elem "rear_crown"     @(6.5,  11.0, 10.0) @(9.5,  11.5, 14.5) (Make-Faces @(6.5,  11.0, 10.0) @(9.5,  11.5, 14.5) @(42,0))))
    [void]$els.Add((Make-Elem "rear_cap"       @(6.25, 7.25, 15.0) @(9.75, 10.75, 16.5) (Make-Faces @(6.25, 7.25, 15.0) @(9.75, 10.75, 16.5) @(0,0))))
    [void]$els.Add((Make-Elem "vent_l"         @(5.5,  7.75, 10.5) @(6.0,  10.25, 14.0) (Make-Faces @(5.5,  7.75, 10.5) @(6.0,  10.25, 14.0) @(56,26))))
    [void]$els.Add((Make-Elem "vent_r"         @(10.0, 7.75, 10.5) @(10.5, 10.25, 14.0) (Make-Faces @(10.0, 7.75, 10.5) @(10.5, 10.25, 14.0) @(56,26))))

    # Ergonomic angled charcoal grip + bright yellow backstrap & knuckle guard loop (shared pivot!)
    $fgRot = [ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 7.0, 12.5) }
    [void]$els.Add((Make-Elem "grip_core"      @(7.0,  2.5,  11.5) @(9.0,  7.0,  13.5) (Make-Faces @(7.0,  2.5,  11.5) @(9.0,  7.0,  13.5) @(0,0)) -rot $fgRot))
    [void]$els.Add((Make-Elem "grip_backstrap" @(7.25, 2.5,  13.5) @(8.75, 7.0,  14.0) (Make-Faces @(7.25, 2.5,  13.5) @(8.75, 7.0,  14.0) @(42,0)) -rot $fgRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "grip_heel"      @(6.75, 1.5,  11.25) @(9.25, 2.5, 14.25) (Make-Faces @(6.75, 1.5, 11.25) @(9.25, 2.5, 14.25) @(42,0)) -rot $fgRot))
    [void]$els.Add((Make-Elem "guard_bot"      @(7.25, 2.5,  9.5)  @(8.75, 3.0,  12.5) (Make-Faces @(7.25, 2.5,  9.5)  @(8.75, 3.0,  12.5) @(42,0))))
    [void]$els.Add((Make-Elem "guard_front"    @(7.25, 3.0,  9.0)  @(8.75, 7.0,  10.0) (Make-Faces @(7.25, 3.0,  9.0)  @(8.75, 7.0,  10.0) @(42,0)) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 3.0, 9.5) }) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "trigger"        @(7.75, 5.0,  10.5) @(8.25, 6.5,  11.0) (Make-Faces @(7.75, 5.0,  10.5) @(8.25, 6.5,  11.0) @(80,0))))

    # --- Sculpted Beveled Charcoal Sprayer Barrel & Carry Rail ---
    [void]$els.Add((Make-Elem "barrel_core"    @(6.25, 7.5,  -2.5) @(9.75, 10.5, 9.5)  (Make-Faces @(6.25, 7.5,  -2.5) @(9.75, 10.5, 9.5)  @(0,0))))
    [void]$els.Add((Make-Elem "barrel_top"     @(6.75, 10.5, -2.0) @(9.25, 11.0, 9.5)  (Make-Faces @(6.75, 10.5, -2.0) @(9.25, 11.0, 9.5)  @(0,0))))
    [void]$els.Add((Make-Elem "barrel_bot"     @(6.75, 7.0,  -1.5) @(9.25, 7.5,  9.5)  (Make-Faces @(6.75, 7.0,  -1.5) @(9.25, 7.5,  9.5)  @(0,0))))

    # Bold safety-yellow structural clamp rings + top carry handle rail
    [void]$els.Add((Make-Elem "clamp_rear"     @(5.75, 7.0,  8.5)  @(10.25, 11.5, 9.5) (Make-Faces @(5.75, 7.0, 8.5) @(10.25, 11.5, 9.5) @(42,0))))
    [void]$els.Add((Make-Elem "clamp_mid"      @(5.75, 7.0,  3.5)  @(10.25, 11.5, 4.5) (Make-Faces @(5.75, 7.0, 3.5) @(10.25, 11.5, 4.5) @(42,0))))
    [void]$els.Add((Make-Elem "clamp_front"    @(5.75, 7.0,  -1.5) @(10.25, 11.5, -0.5) (Make-Faces @(5.75, 7.0, -1.5) @(10.25, 11.5, -0.5) @(42,0))))
    [void]$els.Add((Make-Elem "rail_post_r"    @(7.25, 11.5, 8.5)  @(8.75, 12.5, 9.5)  (Make-Faces @(7.25, 11.5, 8.5) @(8.75, 12.5, 9.5) @(80,0))))
    [void]$els.Add((Make-Elem "rail_post_f"    @(7.25, 11.5, 3.5)  @(8.75, 12.5, 4.5)  (Make-Faces @(7.25, 11.5, 3.5) @(8.75, 12.5, 4.5) @(80,0))))
    [void]$els.Add((Make-Elem "carry_handle"   @(7.0,  12.5, 3.0)  @(9.0,  13.0, 10.0) (Make-Faces @(7.0,  12.5, 3.0) @(9.0,  13.0, 10.0) @(0,0))))

    # Hazard stripe under-rail + compact forward foregrip (gives golden canister crisp breathing room!)
    [void]$els.Add((Make-Elem "hazard_rail"    @(6.5,  6.0,  -2.0) @(9.5,  7.0,  3.5)  (Make-Faces @(6.5,  6.0,  -2.0) @(9.5,  7.0,  3.5)  @(0,26))))
    [void]$els.Add((Make-Elem "foregrip"       @(7.25, 3.0,  -1.5) @(8.75, 6.0,  0.0)  (Make-Faces @(7.25, 3.0,  -1.5) @(8.75, 6.0,  0.0)  @(0,0))))
    [void]$els.Add((Make-Elem "foregrip_cap"   @(7.0,  2.5,  -1.75) @(9.0, 3.0,  0.25) (Make-Faces @(7.0,  2.5,  -1.75) @(9.0, 3.0,  0.25) @(42,0))))

    # --- Iconic Underslung Angled Golden-Amber Glass Foam Canister Tank ---
    $tPivot = @(8.0, 6.75, 6.0)
    $tRot   = [ordered]@{ angle = 22.5; axis = "x"; origin = $tPivot }
    [void]$els.Add((Make-Elem "tank_manifold"  @(6.5,  5.75, 4.5)  @(9.5,  6.75, 7.5)  (Make-Faces @(6.5,  5.75, 4.5)  @(9.5,  6.75, 7.5)  @(0,0)) -rot $tRot))
    [void]$els.Add((Make-Elem "tank_glass"     @(6.0,  2.25, 4.0)  @(10.0, 5.75, 8.0)  (Make-Faces @(6.0,  2.25, 4.0)  @(10.0, 5.75, 8.0)  @(74,26)) -rot $tRot -light 11))
    [void]$els.Add((Make-Elem "tank_cap_bot"   @(6.25, 1.25, 4.25) @(9.75, 2.25, 7.75) (Make-Faces @(6.25, 1.25, 4.25) @(9.75, 2.25, 7.75) @(0,0)) -rot $tRot))
    [void]$els.Add((Make-Elem "tank_strap_l"   @(5.75, 1.75, 5.5)  @(6.25, 6.25, 6.5)  (Make-Faces @(5.75, 1.75, 5.5)  @(6.25, 6.25, 6.5)  @(42,0)) -rot $tRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "tank_strap_r"   @(9.75, 1.75, 5.5)  @(10.25, 6.25, 6.5) (Make-Faces @(9.75, 1.75, 5.5)  @(10.25, 6.25, 6.5) @(42,0)) -rot $tRot -inflate (-0.008)))

    # --- Sculpted Tapered Steel Nozzle + Fluffy Cream-Vanilla Foam Puff & Drip (-Z) ---
    [void]$els.Add((Make-Elem "nozzle_top"     @(6.0,  10.25, -5.0) @(10.0, 11.25, -1.5) (Make-Faces @(6.0, 10.25, -5.0) @(10.0, 11.25, -1.5) @(80,0))))
    [void]$els.Add((Make-Elem "nozzle_bot"     @(6.0,  6.75,  -5.0) @(10.0, 7.75,  -1.5) (Make-Faces @(6.0, 6.75,  -5.0) @(10.0, 7.75,  -1.5) @(80,0))))
    [void]$els.Add((Make-Elem "nozzle_l"       @(6.0,  7.75,  -5.0) @(7.0,  10.25, -1.5) (Make-Faces @(6.0, 7.75,  -5.0) @(7.0,  10.25, -1.5) @(80,0))))
    [void]$els.Add((Make-Elem "nozzle_r"       @(9.0,  7.75,  -5.0) @(10.0, 10.25, -1.5) (Make-Faces @(9.0, 7.75,  -5.0) @(10.0, 10.25, -1.5) @(80,0))))
    [void]$els.Add((Make-Elem "nozzle_bore"    @(7.0,  7.75,  -4.0) @(9.0,  10.25, -2.5) (Make-Faces @(7.0, 7.75,  -4.0) @(9.0,  10.25, -2.5) @(92,26))))
    # Fluffy bright cream-vanilla foam puff & hanging globule
    [void]$els.Add((Make-Elem "foam_core"      @(6.75, 7.75,  -7.0) @(9.25, 10.25, -4.0) (Make-Faces @(6.75, 7.75, -7.0) @(9.25, 10.25, -4.0) @(30,26)) -light 12))
    [void]$els.Add((Make-Elem "foam_puff_top"  @(7.25, 9.25,  -7.5) @(9.25, 11.25, -5.0) (Make-Faces @(7.25, 9.25, -7.5) @(9.25, 11.25, -5.0) @(30,26)) -light 12 -inflate (-0.01)))
    [void]$els.Add((Make-Elem "foam_puff_l"    @(6.25, 8.25,  -6.5) @(7.25, 10.25, -4.5) (Make-Faces @(6.25, 8.25, -6.5) @(7.25, 10.25, -4.5) @(30,26)) -light 12))
    [void]$els.Add((Make-Elem "foam_drip"      @(7.25, 5.75,  -7.5) @(8.75, 8.25,  -6.0) (Make-Faces @(7.25, 5.75, -7.5) @(8.75, 8.25,  -6.0) @(30,26)) -light 12 -inflate (-0.01)))
    [void]$els.Add((Make-Elem "foam_drop"      @(7.5,  4.25,  -7.25) @(8.5, 5.25,  -6.25) (Make-Faces @(7.5, 4.25, -7.25) @(8.5, 5.25, -6.25) @(30,26)) -light 12))

    $model = [ordered]@{
        credit       = "tomyen platform_foam_gun - Hero Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/platform_foam_gun_atlas"; particle = "tomyen:item/platform_foam_gun_atlas" }
        display      = (RifleDisplay 0.52 0.58 0.65)
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "platform_foam_gun.json") "platform_foam_gun"
}

# ==============================================================================
# 3. SIPHON BEAM (Hero Remodel — Swirling Cyan Soul-Vacuum & Brass Coil Cannon)
#    Matches siphon_beam_gui.png (glowing ribbed cyan energy tube, rear cyan
#    feed tank, golden brass coils, copper under-rail, walnut grips, dark flared
#    emitter bell) + Concept Panel 4 (framed glass soul reservoir, watertight bell)
# ==============================================================================
function Build-SiphonBeam {
    $bmp = New-Atlas 128 128
    # (0,0) Deep void-iron chassis 36x24
    Paint-JappaPlate $bmp 0  0  36 24 $PAL_IRON_DARK   -seed 61 -diagSheen $false -aoBottom $true
    # (38,0) Brushed gunmetal steel emitter bell & cage 32x24
    Paint-JappaPlate $bmp 38 0  32 24 $PAL_IRON_FRAME  -seed 63 -diagSheen $true
    # (72,0) Burnished gilded brass accelerator coils 32x24
    Paint-JappaPlate $bmp 72 0  32 24 $P_BRASS_RICH    -seed 67 -diagSheen $true
    # (0,26) Swirling cyan soul reservoir glass panel (12x10 px exact!)
    Paint-GlowCore   $bmp 0  26 12 10 @("#0c4652", "#147585", "#24b5bf", "#61ebe6", "#b8ffff")
    $gEdge = HexColor "#125763"; $gGlint = HexColor "#e0ffff"; $gWisp = HexColor "#ffffff"
    for ($i = 0; $i -lt 12; $i++) { Set-Px $bmp $i 26 $gEdge; Set-Px $bmp $i 35 $gEdge }
    for ($j = 0; $j -lt 10; $j++) { Set-Px $bmp 0 (26+$j) $gEdge; Set-Px $bmp 11 (26+$j) $gEdge }
    # Crisp painterly swirling soul crescent inside glass chamber
    foreach ($pt in @(@(4,28),@(5,28),@(6,28),@(7,29),@(8,30),@(8,31),@(7,32),@(5,33),@(4,32))) {
        Set-Px $bmp $pt[0] $pt[1] $gGlint
    }
    Set-Px $bmp 5 30 $gWisp; Set-Px $bmp 6 30 $gWisp; Set-Px $bmp 6 31 $gWisp
    Set-Px $bmp 2 28 $gGlint; Set-Px $bmp 2 29 $gGlint
    # (16,26) Glowing cyan plasma barrel core (24x12) with subtle plasma energy veins
    Paint-GlowCore   $bmp 16 26 24 12 $PAL_CYAN_GLOW
    for ($i = 18; $i -lt 38; $i += 4) {
        Set-Px $bmp $i 30 $gGlint; Set-Px $bmp ($i+1) 31 $gGlint
    }
    # (42,26) Rich dark walnut wood grips 20x16
    Paint-JappaPlate $bmp 42 26 20 16 $P_WALNUT        -seed 71 -woodGrain $true -diagSheen $false
    # (64,26) Warm burnished copper under-barrel heat rail 28x16
    Paint-JappaPlate $bmp 64 26 28 16 $PAL_COPPER      -seed 73 -diagSheen $true -aoBottom $true
    # (94,26) Deep dark vacuum bore interior 14x14
    Paint-JappaPlate $bmp 94 26 14 14 @("#0c0f14","#141921","#1d2430","#283140","#364254") -seed 79 -diagSheen $false
    # (0,42) Bright cyan emitter focus lens 8x8
    Paint-GlowCore   $bmp 0  42 8  8  $PAL_CYAN_GLOW

    Save-Atlas $bmp (Join-Path $ItemTexDir "siphon_beam_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # --- Rear Collector Cap, Brass Collar & Glowing Cyan Siphon Feed Tank (+Z) ---
    [void]$els.Add((Make-Elem "rear_cap"       @(5.75, 6.25, 14.5) @(10.25, 10.75, 16.5) (Make-Faces @(5.75, 6.25, 14.5) @(10.25, 10.75, 16.5) @(0,0))))
    [void]$els.Add((Make-Elem "rear_cap_top"   @(6.5,  10.75, 14.5) @(9.5,  11.25, 16.0) (Make-Faces @(6.5,  10.75, 14.5) @(9.5,  11.25, 16.0) @(0,0))))
    [void]$els.Add((Make-Elem "rear_cap_bot"   @(6.5,  5.75, 14.5) @(9.5,  6.25, 16.0) (Make-Faces @(6.5,  5.75, 14.5) @(9.5,  6.25, 16.0) @(0,0))))
    [void]$els.Add((Make-Elem "rear_brass"     @(5.5,  6.0,  13.5) @(10.5, 11.0, 14.5) (Make-Faces @(5.5,  6.0,  13.5) @(10.5, 11.0, 14.5) @(72,0))))
    # Glowing cyan rear siphon loop/cell (iconic from siphon_beam_gui.png!)
    [void]$els.Add((Make-Elem "rear_cell"      @(6.75, 7.5,  16.5) @(9.25, 10.0, 18.0) (Make-Faces @(6.75, 7.5,  16.5) @(9.25, 10.0, 18.0) @(16,26)) -light 14))
    [void]$els.Add((Make-Elem "rear_cell_cap"  @(6.5,  7.25, 18.0) @(9.5,  10.25, 18.5) (Make-Faces @(6.5, 7.25, 18.0) @(9.5, 10.25, 18.5) @(38,0))))

    # --- Framed Swirling-Teal Soul Reservoir Chamber (z=6.5..13.5) ---
    [void]$els.Add((Make-Elem "chassis_low"    @(5.75, 5.5,  6.5)  @(10.25, 7.0,  13.5) (Make-Faces @(5.75, 5.5,  6.5)  @(10.25, 7.0,  13.5) @(0,0))))
    [void]$els.Add((Make-Elem "chassis_plate_l" @(5.25, 5.75, 8.5) @(5.75, 6.75, 12.0) (Make-Faces @(5.25, 5.75, 8.5)  @(5.75, 6.75, 12.0) @(72,0))))
    [void]$els.Add((Make-Elem "chassis_plate_r" @(10.25, 5.75, 8.5) @(10.75, 6.75, 12.0) (Make-Faces @(10.25, 5.75, 8.5) @(10.75, 6.75, 12.0) @(72,0))))
    [void]$els.Add((Make-Elem "soul_tank"      @(5.5,  7.0,  7.0)  @(10.5, 12.0, 13.0) (Make-Faces @(5.5,  7.0,  7.0)  @(10.5, 12.0, 13.0) @(0,26)) -light 14))
    # Machined steel cage rails framing all 4 corners of the glass tank!
    [void]$els.Add((Make-Elem "cage_tl"        @(5.25, 11.75, 6.5) @(5.75, 12.25, 13.5) (Make-Faces @(5.25, 11.75, 6.5) @(5.75, 12.25, 13.5) @(38,0))))
    [void]$els.Add((Make-Elem "cage_tr"        @(10.25, 11.75, 6.5) @(10.75, 12.25, 13.5) (Make-Faces @(10.25, 11.75, 6.5) @(10.75, 12.25, 13.5) @(38,0))))
    [void]$els.Add((Make-Elem "cage_bl"        @(5.25, 6.75, 6.5)  @(5.75, 7.25, 13.5) (Make-Faces @(5.25, 6.75, 6.5)  @(5.75, 7.25, 13.5) @(38,0))))
    [void]$els.Add((Make-Elem "cage_br"        @(10.25, 6.75, 6.5) @(10.75, 7.25, 13.5) (Make-Faces @(10.25, 6.75, 6.5) @(10.75, 7.25, 13.5) @(38,0))))
    [void]$els.Add((Make-Elem "tank_bulk_f"    @(5.25, 6.0,  5.5)  @(10.75, 12.0, 6.5) (Make-Faces @(5.25, 6.0,  5.5)  @(10.75, 12.0, 6.5) @(38,0))))

    # --- Sculpted Walnut Rear Grip & Brass-Collared Foregrip (exact shared pivot!) ---
    $sbRot = [ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 5.5, 11.5) }
    [void]$els.Add((Make-Elem "rear_grip"      @(7.0,  2.0,  10.5) @(9.0,  6.0,  12.5) (Make-Faces @(7.0,  2.0,  10.5) @(9.0,  6.0,  12.5) @(42,26)) -rot $sbRot))
    [void]$els.Add((Make-Elem "rear_grip_cap"  @(6.75, 1.0,  10.25) @(9.25, 2.0, 12.75) (Make-Faces @(6.75, 1.0, 10.25) @(9.25, 2.0, 12.75) @(72,0)) -rot $sbRot))
    [void]$els.Add((Make-Elem "tguard"         @(7.5,  3.75, 7.5)  @(8.5,  4.25, 10.5) (Make-Faces @(7.5,  3.75, 7.5)  @(8.5,  4.25, 10.5) @(0,0))))
    [void]$els.Add((Make-Elem "foregrip_hub"   @(6.75, 4.75, 1.5)  @(9.25, 5.75, 3.5)  (Make-Faces @(6.75, 4.75, 1.5)  @(9.25, 5.75, 3.5)  @(72,0))))
    [void]$els.Add((Make-Elem "foregrip_wood"  @(7.25, 1.75, 1.75) @(8.75, 4.75, 3.25) (Make-Faces @(7.25, 1.75, 1.75) @(8.75, 4.75, 3.25) @(42,26))))
    [void]$els.Add((Make-Elem "foregrip_cap"   @(7.0,  1.25, 1.5)  @(9.0,  1.75, 3.5)  (Make-Faces @(7.0,  1.25, 1.5)  @(9.0,  1.75, 3.5)  @(72,0))))

    # --- Glowing Cyan Accelerator Conduit + 4 Sleek Beveled Brass Coils + Copper Under-Rail ---
    [void]$els.Add((Make-Elem "beam_core"      @(6.5,  7.25, -2.5) @(9.5,  10.25, 5.5) (Make-Faces @(6.5,  7.25, -2.5) @(9.5,  10.25, 5.5) @(16,26)) -light 14))
    [void]$els.Add((Make-Elem "copper_rail"    @(6.75, 5.75, -2.0) @(9.25, 7.25, 5.5)  (Make-Faces @(6.75, 5.75, -2.0) @(9.25, 7.25, 5.5)  @(64,26))))
    [void]$els.Add((Make-Elem "top_conduit"    @(7.5,  10.25, -2.0) @(8.5, 10.75, 5.5) (Make-Faces @(7.5,  10.25, -2.0) @(8.5, 10.75, 5.5) @(38,0))))
    # 4 Sleek 0.5-vox-thick brass accelerator coils revealing generous glowing cyan plasma core between rings!
    foreach ($rz in @(4.0, 2.0, 0.0, -2.0)) {
        [void]$els.Add((Make-Elem "coil_m_$rz" @(6.0,  6.75, $rz) @(10.0, 10.75, ($rz + 0.5)) (Make-Faces @(6.0, 6.75, $rz) @(10.0, 10.75, ($rz + 0.5)) @(72,0))))
        [void]$els.Add((Make-Elem "coil_t_$rz" @(6.75, 10.75, $rz) @(9.25, 11.25, ($rz + 0.5)) (Make-Faces @(6.75, 10.75, $rz) @(9.25, 11.25, ($rz + 0.5)) @(72,0))))
        [void]$els.Add((Make-Elem "coil_l_$rz" @(5.5,  7.5,  $rz) @(6.0,  10.0,  ($rz + 0.5)) (Make-Faces @(5.5,  7.5,  $rz) @(6.0,  10.0,  ($rz + 0.5)) @(72,0))))
        [void]$els.Add((Make-Elem "coil_r_$rz" @(10.0, 7.5,  $rz) @(10.5, 10.0,  ($rz + 0.5)) (Make-Faces @(10.0, 7.5,  $rz) @(10.5, 10.0,  ($rz + 0.5)) @(72,0))))
    }

    # --- Watertight Sculpted Flared Vacuum Bell Emitter (-Z front, ZERO corner gaps!) ---
    [void]$els.Add((Make-Elem "bell_collar"    @(5.75, 6.5,  -3.5) @(10.25, 11.0, -2.5) (Make-Faces @(5.75, 6.5,  -3.5) @(10.25, 11.0, -2.5) @(0,0))))
    [void]$els.Add((Make-Elem "bell_mid_top"   @(5.25, 10.75, -5.0) @(10.75, 11.75, -3.5) (Make-Faces @(5.25, 10.75, -5.0) @(10.75, 11.75, -3.5) @(38,0))))
    [void]$els.Add((Make-Elem "bell_mid_bot"   @(5.25, 5.75,  -5.0) @(10.75, 6.75,  -3.5) (Make-Faces @(5.25, 5.75,  -5.0) @(10.75, 6.75,  -3.5) @(38,0))))
    [void]$els.Add((Make-Elem "bell_mid_l"     @(5.25, 6.75,  -5.0) @(6.25,  10.75, -3.5) (Make-Faces @(5.25, 6.75,  -5.0) @(6.25,  10.75, -3.5) @(38,0))))
    [void]$els.Add((Make-Elem "bell_mid_r"     @(9.75, 6.75,  -5.0) @(10.75, 10.75, -3.5) (Make-Faces @(9.75, 6.75,  -5.0) @(10.75, 10.75, -3.5) @(38,0))))
    # Flared outer machined steel bell lip (watertight stepped octagon!)
    [void]$els.Add((Make-Elem "bell_lip_top"   @(5.5,  11.5,  -6.5) @(10.5, 12.5, -5.0) (Make-Faces @(5.5,  11.5,  -6.5) @(10.5, 12.5, -5.0) @(38,0))))
    [void]$els.Add((Make-Elem "bell_lip_bot"   @(5.5,  5.0,   -6.5) @(10.5, 6.0,  -5.0) (Make-Faces @(5.5,  5.0,   -6.5) @(10.5, 6.0,  -5.0) @(38,0))))
    [void]$els.Add((Make-Elem "bell_lip_l"     @(4.5,  6.0,   -6.5) @(5.5,  11.5, -5.0) (Make-Faces @(4.5,  6.0,   -6.5) @(5.5,  11.5, -5.0) @(38,0))))
    [void]$els.Add((Make-Elem "bell_lip_r"     @(10.5, 6.0,   -6.5) @(11.5, 11.5, -5.0) (Make-Faces @(10.5, 6.0,   -6.5) @(11.5, 11.5, -5.0) @(38,0))))
    # Corner gussets sealing the flare transitions cleanly
    [void]$els.Add((Make-Elem "bell_c_tl"      @(5.0,  11.0,  -6.5) @(6.0,  12.0, -5.0) (Make-Faces @(5.0,  11.0,  -6.5) @(6.0,  12.0, -5.0) @(0,0)) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "bell_c_tr"      @(10.0, 11.0,  -6.5) @(11.0, 12.0, -5.0) (Make-Faces @(10.0, 11.0,  -6.5) @(11.0, 12.0, -5.0) @(0,0)) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "bell_c_bl"      @(5.0,  5.5,   -6.5) @(6.0,  6.5,  -5.0) (Make-Faces @(5.0,  5.5,   -6.5) @(6.0,  6.5,  -5.0) @(0,0)) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "bell_c_br"      @(10.0, 5.5,   -6.5) @(11.0, 6.5,  -5.0) (Make-Faces @(10.0, 5.5,   -6.5) @(11.0, 6.5,  -5.0) @(0,0)) -inflate (-0.008)))
    # Deep recessed vacuum cavity + glowing cyan focus emitter lens inside bell
    [void]$els.Add((Make-Elem "bell_cavity"    @(6.25, 6.75,  -4.5) @(9.75, 10.75, -3.5) (Make-Faces @(6.25, 6.75, -4.5) @(9.75, 10.75, -3.5) @(94,26))))
    [void]$els.Add((Make-Elem "bell_lens"      @(7.0,  7.75,  -5.0) @(9.0,  9.75,  -4.5) (Make-Faces @(7.0,  7.75, -5.0) @(9.0,  9.75,  -4.5) @(0,42)) -light 15))

    $model = [ordered]@{
        credit       = "tomyen siphon_beam - Hero Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/siphon_beam_atlas"; particle = "tomyen:item/siphon_beam_atlas" }
        display      = (RifleDisplay 0.50 0.56 0.62)
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "siphon_beam.json") "siphon_beam"
}

# ==============================================================================
# 4A. TURRET BRIEFCASE CLOSED (Hero Remodel — Tactical Gunmetal Spy Briefcase)
#     Matches turret_briefcase_gui.png (gunmetal clamshell case, horizontal lid
#     seam, vertical dark straps, twin MID-SEAM brass clasps, top brass catches,
#     iconic GLOWING CRIMSON SENSOR EYE on upper-right, sleek dark corners)
# ==============================================================================
function Build-TurretBriefcase {
    $bmp = New-Atlas 128 128
    # (0,0) Brushed gunmetal armored shell 32x24
    Paint-JappaPlate $bmp 0  0  32 24 $PAL_IRON_FRAME -seed 81 -panelSeam $false -diagSheen $true
    # (34,0) Deep charcoal reinforcement straps, gasket & corner guards 32x24
    Paint-JappaPlate $bmp 34 0  32 24 $P_CHARCOAL     -seed 83 -diagSheen $false
    # (68,0) Darker recessed gunmetal face panel 24x20
    Paint-JappaPlate $bmp 68 0  24 20 $PAL_IRON_DARK  -seed 89 -diagSheen $true -aoBottom $true
    # (94,0) Burnished gilded brass clasp locks & hinges 20x16
    Paint-JappaPlate $bmp 94 0  20 16 $P_BRASS_RICH   -seed 97 -diagSheen $true
    # (94,18) Dedicated hinged brass clasp buckle face (3x4 px exact!) w/ subtle parting groove
    Paint-JappaPlate $bmp 94 18 3  4  $P_BRASS_RICH   -seed 99 -diagSheen $false -softBevel $true
    Set-Px $bmp 94 20 (HexColor "#5e4014"); Set-Px $bmp 95 20 (HexColor "#5e4014"); Set-Px $bmp 96 20 (HexColor "#5e4014")
    Set-Px $bmp 95 19 (HexColor "#ffdf78")
    # (0,26) Blazing crimson sentry optical eye (2x2 px exact!) — luminous ruby glass w/ top-left specular glint!
    Set-Px $bmp 0 26 (HexColor "#ff9e99")
    Set-Px $bmp 1 26 (HexColor "#ff4038")
    Set-Px $bmp 0 27 (HexColor "#e6222c")
    Set-Px $bmp 1 27 (HexColor "#9e141e")
    # (10,26) Recessed cooling vents for briefcase flanks 12x12
    Paint-Vents      $bmp 10 26 12 12 $P_CHARCOAL     -horizontal $true

    Save-Atlas $bmp (Join-Path $ItemTexDir "turret_briefcase_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # --- Two-Half Beveled Clamshell Briefcase Shell (horizontal seam at y=6.5..7.0) ---
    [void]$els.Add((Make-Elem "shell_lower"    @(2.0,  2.0,  6.0)  @(14.0, 6.5,  10.0) (Make-Faces @(2.0,  2.0,  6.0)  @(14.0, 6.5,  10.0) @(0,0))))
    [void]$els.Add((Make-Elem "seam_gasket"    @(2.25, 6.5,  6.25) @(13.75, 7.0, 9.75) (Make-Faces @(2.25, 6.5,  6.25) @(13.75, 7.0, 9.75) @(34,0))))
    [void]$els.Add((Make-Elem "shell_upper"    @(2.0,  7.0,  6.0)  @(14.0, 11.0, 10.0) (Make-Faces @(2.0,  7.0,  6.0)  @(14.0, 11.0, 10.0) @(0,0))))
    # Machined beveled top & bottom crown plates
    [void]$els.Add((Make-Elem "crown_top"      @(3.0,  11.0, 6.5)  @(13.0, 11.5, 9.5)  (Make-Faces @(3.0,  11.0, 6.5)  @(13.0, 11.5, 9.5)  @(0,0))))
    [void]$els.Add((Make-Elem "crown_bot"      @(3.0,  1.5,  6.5)  @(13.0, 2.0,  9.5)  (Make-Faces @(3.0,  1.5,  6.5)  @(13.0, 2.0,  9.5)  @(34,0))))
    # Recessed center tactical armor plates (front -Z & back +Z)
    [void]$els.Add((Make-Elem "panel_front_lo" @(5.0,  2.75, 5.75) @(11.0, 6.25, 6.25) (Make-Faces @(5.0,  2.75, 5.75) @(11.0, 6.25, 6.25) @(68,0))))
    [void]$els.Add((Make-Elem "panel_back_lo"  @(5.0,  2.75, 9.75) @(11.0, 6.25, 10.25) (Make-Faces @(5.0, 2.75, 9.75) @(11.0, 6.25, 10.25) @(68,0))))
    # Side cooling vent louvers (-X and +X flanks)
    [void]$els.Add((Make-Elem "side_vent_w"    @(1.75, 4.5,  7.0)  @(2.25, 8.5,  9.0)  (Make-Faces @(1.75, 4.5,  7.0)  @(2.25, 8.5,  9.0)  @(10,26))))
    [void]$els.Add((Make-Elem "side_vent_e"    @(13.75, 4.5, 7.0)  @(14.25, 8.5, 9.0)  (Make-Faces @(13.75, 4.5, 7.0)  @(14.25, 8.5, 9.0)  @(10,26))))

    # --- Vertical Dark-Charcoal Structural Straps & Sleek Corner Bumpers ---
    [void]$els.Add((Make-Elem "strap_l"        @(3.5,  1.75, 5.75) @(5.0,  11.25, 10.25) (Make-Faces @(3.5, 1.75, 5.75) @(5.0, 11.25, 10.25) @(34,0))))
    [void]$els.Add((Make-Elem "strap_r"        @(11.0, 1.75, 5.75) @(12.5, 11.25, 10.25) (Make-Faces @(11.0, 1.75, 5.75) @(12.5, 11.25, 10.25) @(34,0))))
    foreach ($cx in @(1.5, 13.0)) {
        foreach ($cy in @(1.5, 9.75)) {
            [void]$els.Add((Make-Elem "bumper_${cx}_${cy}" @($cx, $cy, 5.75) @(($cx + 1.5), ($cy + 1.5), 10.25) (Make-Faces @($cx, $cy, 5.75) @(($cx + 1.5), ($cy + 1.5), 10.25) @(34,0))))
        }
    }
    # Rubber base feet
    [void]$els.Add((Make-Elem "foot_l"         @(3.5,  1.25, 6.75) @(5.0,  1.75, 9.25) (Make-Faces @(3.5,  1.25, 6.75) @(5.0,  1.75, 9.25) @(34,0))))
    [void]$els.Add((Make-Elem "foot_r"         @(11.0, 1.25, 6.75) @(12.5, 1.75, 9.25) (Make-Faces @(11.0, 1.25, 6.75) @(12.5, 1.75, 9.25) @(34,0))))

    # --- Iconic Twin Mid-Seam Gilded Brass Clasps + Top Brass Lock Catches ---
    [void]$els.Add((Make-Elem "clasp_fl"       @(3.5,  5.75, 5.25) @(5.0,  7.75, 5.75) (Make-Faces @(3.5,  5.75, 5.25) @(5.0,  7.75, 5.75) @(94,0) -north @(94,18))))
    [void]$els.Add((Make-Elem "clasp_fr"       @(11.0, 5.75, 5.25) @(12.5, 7.75, 5.75) (Make-Faces @(11.0, 5.75, 5.25) @(12.5, 7.75, 5.75) @(94,0) -north @(94,18))))
    [void]$els.Add((Make-Elem "clasp_bl"       @(3.5,  5.75, 10.25) @(5.0, 7.75, 10.75) (Make-Faces @(3.5, 5.75, 10.25) @(5.0, 7.75, 10.75) @(94,0) -south @(94,18))))
    [void]$els.Add((Make-Elem "clasp_br"       @(11.0, 5.75, 10.25) @(12.5, 7.75, 10.75) (Make-Faces @(11.0, 5.75, 10.25) @(12.5, 7.75, 10.75) @(94,0) -south @(94,18))))
    [void]$els.Add((Make-Elem "top_catch_l"    @(3.5,  11.25, 7.0) @(5.0,  11.75, 9.0) (Make-Faces @(3.5,  11.25, 7.0) @(5.0,  11.75, 9.0) @(94,0))))
    [void]$els.Add((Make-Elem "top_catch_r"    @(11.0, 11.25, 7.0) @(12.5, 11.75, 9.0) (Make-Faces @(11.0, 11.25, 7.0) @(12.5, 11.75, 9.0) @(94,0))))

    # --- Iconic Glowing Crimson Optical Sentry Eye (Upper-Right Front Face!) ---
    # Looking at -Z front face, x < 8 is viewer's RIGHT — matches turret_briefcase_gui.png!
    [void]$els.Add((Make-Elem "eye_bezel"      @(5.5,  7.75, 5.5)  @(7.5,  9.75, 6.0)  (Make-Faces @(5.5,  7.75, 5.5)  @(7.5,  9.75, 6.0)  @(34,0))))
    [void]$els.Add((Make-Elem "red_eye_lens"   @(6.0,  8.25, 5.25) @(7.0,  9.25, 5.75) (Make-Faces @(6.0,  8.25, 5.25) @(7.0,  9.25, 5.75) @(0,26)) -light 15))
    # Subtle rear status slit on back face
    [void]$els.Add((Make-Elem "rear_badge"     @(6.5,  8.25, 9.75) @(9.5,  9.25, 10.25) (Make-Faces @(6.5, 8.25, 9.75) @(9.5,  9.25, 10.25) @(68,0))))

    # --- Sculpted Contoured Top Carrying Handle ---
    [void]$els.Add((Make-Elem "handle_l"       @(5.75, 11.5, 7.5)  @(6.75, 13.0, 8.5)  (Make-Faces @(5.75, 11.5, 7.5)  @(6.75, 13.0, 8.5)  @(34,0))))
    [void]$els.Add((Make-Elem "handle_r"       @(9.25, 11.5, 7.5)  @(10.25, 13.0, 8.5) (Make-Faces @(9.25, 11.5, 7.5)  @(10.25, 13.0, 8.5) @(34,0))))
    [void]$els.Add((Make-Elem "handle_bar"     @(5.5,  13.0, 7.25) @(10.5, 14.0, 8.75) (Make-Faces @(5.5,  13.0, 7.25) @(10.5, 14.0, 8.75) @(34,0))))
    [void]$els.Add((Make-Elem "handle_grip"    @(6.75, 12.75, 7.0) @(9.25, 14.25, 9.0) (Make-Faces @(6.75, 12.75, 7.0) @(9.25, 14.25, 9.0) @(68,0))))

    $model = [ordered]@{
        credit       = "tomyen turret_briefcase - Hero Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/turret_briefcase_atlas"; particle = "tomyen:item/turret_briefcase_atlas" }
        display      = [ordered]@{
            thirdperson_righthand = [ordered]@{ rotation = @(0, 90, 0); translation = @(0, -2.5, 0.5); scale = @(0.62, 0.62, 0.62) }
            thirdperson_lefthand  = [ordered]@{ rotation = @(0, 90, 0); translation = @(0, -2.5, 0.5); scale = @(0.62, 0.62, 0.62) }
            firstperson_righthand = [ordered]@{ rotation = @(0, 75, 0); translation = @(1.5, 1.5, 0); scale = @(0.60, 0.60, 0.60) }
            firstperson_lefthand  = [ordered]@{ rotation = @(0, 75, 0); translation = @(1.5, 1.5, 0); scale = @(0.60, 0.60, 0.60) }
            gui                   = [ordered]@{ rotation = @(26, 36, 0); translation = @(0, 0.5, 0); scale = @(0.88, 0.88, 0.88) }
            ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.0, 0); scale = @(0.48, 0.48, 0.48) }
            fixed                 = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.82, 0.82, 0.82) }
        }
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "turret_briefcase.json") "turret_briefcase"
}

# ==============================================================================
# 4B. DEPLOYED TURRET (Block — Unfolded Tripod Twin-Barrel Sentry w/ Red Eye)
# ==============================================================================
function Build-DeployedTurret {
    $bmp = New-Atlas 128 128
    # (0,0) Gunmetal armor plating 32x24
    Paint-JappaPlate $bmp 0  0  32 24 $PAL_IRON_FRAME -seed 101 -panelSeam $true -diagSheen $true
    # (34,0) Dark iron barrels & legs 32x24
    Paint-JappaPlate $bmp 34 0  32 24 $PAL_IRON_DARK  -seed 103 -diagSheen $false
    # (68,0) Gilded brass swivel & trim 24x20
    Paint-JappaPlate $bmp 68 0  24 20 $PAL_BRASS      -seed 107 -diagSheen $true
    # (94,0) Glowing crimson optical sensor lens 16x16
    Paint-GlowCore   $bmp 94 0  16 16 $P_RED_EYE
    # (0,26) Steel vents & muzzle rim 24x16
    Paint-Vents      $bmp 0  26 24 16 $PAL_IRON_FRAME -horizontal $true

    Save-Atlas $bmp (Join-Path $BlockTexDir "deployed_turret_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # 4 Articulated Tripod/Quad Legs + Rubber Foot Pads (splayed at 45 deg!)
    $legSpecs = @(
        @{ n = "leg_nw"; x = 5.0; z = 5.0; ax = "x"; ang = -22.5; fx = 3.5; fz = 3.5 },
        @{ n = "leg_ne"; x = 10.0; z = 5.0; ax = "x"; ang = -22.5; fx = 11.0; fz = 3.5 },
        @{ n = "leg_sw"; x = 5.0; z = 10.0; ax = "x"; ang = 22.5; fx = 3.5; fz = 11.0 },
        @{ n = "leg_se"; x = 10.0; z = 10.0; ax = "x"; ang = 22.5; fx = 11.0; fz = 11.0 }
    )
    # Four splayed diagonal legs built cleanly from upper/lower struts
    [void]$els.Add((Make-Elem "foot_nw" @(2.0, 0.0, 2.0)  @(4.5, 1.0, 4.5)  (BoxFaces @(2.0, 0.0, 2.0)  @(4.5, 1.0, 4.5)  34 0)))
    [void]$els.Add((Make-Elem "foot_ne" @(11.5, 0.0, 2.0) @(14.0, 1.0, 4.5) (BoxFaces @(11.5, 0.0, 2.0) @(14.0, 1.0, 4.5) 34 0)))
    [void]$els.Add((Make-Elem "foot_sw" @(2.0, 0.0, 11.5) @(4.5, 1.0, 14.0) (BoxFaces @(2.0, 0.0, 11.5) @(4.5, 1.0, 14.0) 34 0)))
    [void]$els.Add((Make-Elem "foot_se" @(11.5, 0.0, 11.5) @(14.0, 1.0, 14.0) (BoxFaces @(11.5, 0.0, 11.5) @(14.0, 1.0, 14.0) 34 0)))

    [void]$els.Add((Make-Elem "strut_nw" @(3.5, 1.0, 3.5) @(5.0, 5.5, 5.0)  (BoxFaces @(3.5, 1.0, 3.5) @(5.0, 5.5, 5.0)  0 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(4.25, 1.0, 4.25) })))
    [void]$els.Add((Make-Elem "strut_ne" @(11.0, 1.0, 3.5) @(12.5, 5.5, 5.0) (BoxFaces @(11.0, 1.0, 3.5) @(12.5, 5.5, 5.0) 0 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(11.75, 1.0, 4.25) })))
    [void]$els.Add((Make-Elem "strut_sw" @(3.5, 1.0, 11.0) @(5.0, 5.5, 12.5) (BoxFaces @(3.5, 1.0, 11.0) @(5.0, 5.5, 12.5) 0 0) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(4.25, 1.0, 11.75) })))
    [void]$els.Add((Make-Elem "strut_se" @(11.0, 1.0, 11.0) @(12.5, 5.5, 12.5) (BoxFaces @(11.0, 1.0, 11.0) @(12.5, 5.5, 12.5) 0 0) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(11.75, 1.0, 11.75) })))

    # Unfolded Briefcase Base Tray + Brass Swivel Pedestal
    [void]$els.Add((Make-Elem "base_tray"     @(3.5, 4.0, 4.5)  @(12.5, 6.0, 11.5) (BoxFaces @(3.5, 4.0, 4.5)  @(12.5, 6.0, 11.5) 0 0)))
    [void]$els.Add((Make-Elem "brass_swivel"  @(5.5, 6.0, 5.5)  @(10.5, 7.5, 10.5) (BoxFaces @(5.5, 6.0, 5.5)  @(10.5, 7.5, 10.5) 68 0)))
    [void]$els.Add((Make-Elem "swivel_neck"   @(6.5, 7.5, 6.5)  @(9.5, 9.0, 9.5)   (BoxFaces @(6.5, 7.5, 6.5)  @(9.5, 9.0, 9.5)   34 0)))

    # Open Hinged Briefcase Lid Flap angled behind turret (+Z)
    [void]$els.Add((Make-Elem "open_lid"      @(3.5, 6.0, 11.0) @(12.5, 13.5, 12.5) (BoxFaces @(3.5, 6.0, 11.0) @(12.5, 13.5, 12.5) 0 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 6.0, 11.5) })))
    [void]$els.Add((Make-Elem "lid_clasp_l"   @(4.5, 12.5, 10.75) @(6.0, 13.5, 12.75) (BoxFaces @(4.5, 12.5, 10.75) @(6.0, 13.5, 12.75) 68 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 6.0, 11.5) })))
    [void]$els.Add((Make-Elem "lid_clasp_r"   @(10.0, 12.5, 10.75) @(11.5, 13.5, 12.75) (BoxFaces @(10.0, 12.5, 10.75) @(11.5, 13.5, 12.75) 68 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 6.0, 11.5) })))

    # Armored Turret Head + Brass Trim + Glowing Crimson Optical Eye (-Z front!)
    [void]$els.Add((Make-Elem "head_core"     @(5.0, 9.0, 5.0)  @(11.0, 14.0, 10.5) (BoxFaces @(5.0, 9.0, 5.0)  @(11.0, 14.0, 10.5) 0 0)))
    [void]$els.Add((Make-Elem "head_brass_t"  @(5.5, 14.0, 5.5) @(10.5, 14.5, 10.0) (BoxFaces @(5.5, 14.0, 5.5) @(10.5, 14.5, 10.0) 68 0)))
    [void]$els.Add((Make-Elem "eye_bezel"     @(6.5, 10.0, 4.5) @(9.5, 13.0, 5.0)   (BoxFaces @(6.5, 10.0, 4.5) @(9.5, 13.0, 5.0)   68 0)))
    [void]$els.Add((Make-Elem "red_eye"       @(7.0, 10.5, 4.0) @(9.0, 12.5, 4.5)   (BoxFaces @(7.0, 10.5, 4.0) @(9.0, 12.5, 4.5)   94 0) -light 15))

    # Twin Side Weapon Pods + Twin Dark-Iron Barrels (-Z)
    [void]$els.Add((Make-Elem "pod_l"         @(3.0, 9.5, 5.5)  @(5.0, 13.0, 9.5)   (BoxFaces @(3.0, 9.5, 5.5)  @(5.0, 13.0, 9.5)   0 26)))
    [void]$els.Add((Make-Elem "pod_r"         @(11.0, 9.5, 5.5) @(13.0, 13.0, 9.5)  (BoxFaces @(11.0, 9.5, 5.5) @(13.0, 13.0, 9.5)  0 26)))
    [void]$els.Add((Make-Elem "barrel_l1"     @(3.5, 11.5, 0.5) @(4.5, 12.5, 5.5)   (BoxFaces @(3.5, 11.5, 0.5) @(4.5, 12.5, 5.5)   34 0)))
    [void]$els.Add((Make-Elem "barrel_l2"     @(3.5, 10.0, 0.5) @(4.5, 11.0, 5.5)   (BoxFaces @(3.5, 10.0, 0.5) @(4.5, 11.0, 5.5)   34 0)))
    [void]$els.Add((Make-Elem "barrel_r1"     @(11.5, 11.5, 0.5) @(12.5, 12.5, 5.5) (BoxFaces @(11.5, 11.5, 0.5) @(12.5, 12.5, 5.5) 34 0)))
    [void]$els.Add((Make-Elem "barrel_r2"     @(11.5, 10.0, 0.5) @(12.5, 11.0, 5.5) (BoxFaces @(11.5, 10.0, 0.5) @(12.5, 11.0, 5.5) 34 0)))

    $model = [ordered]@{
        parent       = "minecraft:block/block"
        credit       = "tomyen deployed_turret - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:block/deployed_turret_atlas"; particle = "tomyen:block/deployed_turret_atlas" }
        elements     = $els
    }
    Save-Model $model (Join-Path $BlockModDir "deployed_turret.json") "deployed_turret"
}

# ==============================================================================
# 5. CAVE FLARE LAUNCHER (Hero Remodel — Safety-Orange & Steel Heavy Flare Pistol)
#    Matches cave_flare_launcher_gui.png (bold flared safety-orange barrel w/
#    blazing amber bore glow, dark charcoal grip w/ orange backstrap/pommel,
#    revolving steel/brass cylinder, top sight spine & spurred hammer)
#    + Concept Panel 5 (open glowing side thermal window, ribbed under-lug)
# ==============================================================================
function Build-CaveFlareLauncher {
    $bmp = New-Atlas 128 128
    # (0,0) High-vis safety orange molded shroud 36x24
    Paint-JappaPlate  $bmp 0  0  36 24 $P_ORANGE_SAFE  -seed 111 -diagSheen $true
    # (38,0) Tactical gunmetal steel rail, hammer & inner bore 32x24
    Paint-JappaPlate  $bmp 38 0  32 24 $PAL_IRON_FRAME -seed 113 -diagSheen $true
    # (72,0) Deep charcoal ergonomic grip & frame recess 28x20
    Paint-JappaPlate  $bmp 72 0  28 20 $P_CHARCOAL     -seed 117 -diagSheen $false
    # (0,26) Blazing incandescent amber-white flare chamber & bore glow (6x6 px exact!)
    Paint-GlowCore    $bmp 0  26 6  6  $PAL_AMBER_GLOW
    # (10,26) Fluted steel revolving cylinder loaded with golden brass shells (8x8 px)
    Paint-FlareCylinder $bmp 10 26 8 8 $PAL_IRON_DARK $P_BRASS_RICH
    # (22,26) Polished brass cylinder shell faces & accents 20x16
    Paint-JappaPlate  $bmp 22 26 20 16 $P_BRASS_RICH   -seed 121 -diagSheen $true
    # (44,26) Ribbed safety-orange under-barrel heat rail (16x6 px)
    Paint-JappaPlate  $bmp 44 26 16 6  $P_ORANGE_SAFE  -seed 123 -diagSheen $false
    for ($i = 46; $i -lt 58; $i += 3) {
        Set-Px $bmp $i 27 (HexColor "#822909"); Set-Px $bmp $i 28 (HexColor "#822909")
        Set-Px $bmp $i 29 (HexColor "#822909"); Set-Px $bmp $i 30 (HexColor "#822909")
    }
    # (64,26) Safety-orange shroud side plate with clean diagonal caution stripes (9x8 px exact!)
    Paint-JappaPlate  $bmp 64 26 9  8  $P_ORANGE_SAFE  -seed 127 -diagSheen $true
    for ($hj = 0; $hj -lt 4; $hj++) {
        for ($hi = 0; $hi -lt 5; $hi++) {
            $col = if ((($hi + $hj) % 3) -eq 0) { HexColor "#1e2128" } else { HexColor "#f5b53d" }
            Set-Px $bmp (66 + $hi) (28 + $hj) $col
        }
    }

    Save-Atlas $bmp (Join-Path $ItemTexDir "cave_flare_launcher_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # --- Ergonomic Charcoal Grip w/ High-Vis Safety-Orange Backstrap & Pommel (shared pivot!) ---
    $flRot = [ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 7.0, 11.75) }
    [void]$els.Add((Make-Elem "grip_core"      @(6.75, 2.0,  10.5) @(9.25, 7.5,  13.0) (Make-Faces @(6.75, 2.0, 10.5) @(9.25, 7.5, 13.0) @(72,0)) -rot $flRot))
    [void]$els.Add((Make-Elem "grip_backstrap" @(7.0,  2.0,  12.75) @(9.0, 7.5,  13.75) (Make-Faces @(7.0, 2.0, 12.75) @(9.0, 7.5, 13.75) @(0,0)) -rot $flRot -inflate (-0.008)))
    [void]$els.Add((Make-Elem "grip_pommel"    @(6.5,  1.0,  10.25) @(9.5, 2.0,  13.75) (Make-Faces @(6.5, 1.0, 10.25) @(9.5, 2.0, 13.75) @(0,0)) -rot $flRot))
    # Curved gunmetal trigger guard & trigger
    [void]$els.Add((Make-Elem "tguard_bot"     @(7.25, 4.5,  7.5)  @(8.75, 5.0,  11.0) (Make-Faces @(7.25, 4.5,  7.5) @(8.75, 5.0, 11.0) @(38,0))))
    [void]$els.Add((Make-Elem "tguard_front"   @(7.25, 5.0,  7.0)  @(8.75, 7.0,  8.0)  (Make-Faces @(7.25, 5.0,  7.0) @(8.75, 7.0, 8.0) @(38,0)) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 5.0, 7.5) }) -inflate (-0.008)))
    [void]$els.Add((Make-Elem "trigger"        @(7.75, 5.25, 9.25) @(8.25, 6.75, 9.75) (Make-Faces @(7.75, 5.25, 9.25) @(8.25, 6.75, 9.75) @(72,0)) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 6.75, 9.5) })))

    # --- Safety-Orange Breech Frame, Top Sight Spine & Spurred Steel Hammer ---
    [void]$els.Add((Make-Elem "frame_rear"     @(6.25, 6.75, 10.0) @(9.75, 11.25, 13.0) (Make-Faces @(6.25, 6.75, 10.0) @(9.75, 11.25, 13.0) @(0,0))))
    [void]$els.Add((Make-Elem "frame_low"      @(6.5,  6.25, 6.5)  @(9.5,  7.25, 10.5) (Make-Faces @(6.5,  6.25, 6.5)  @(9.5,  7.25, 10.5) @(38,0))))
    [void]$els.Add((Make-Elem "sight_spine"    @(6.75, 11.25, 0.5) @(9.25, 12.25, 12.5) (Make-Faces @(6.75, 11.25, 0.5) @(9.25, 12.25, 12.5) @(38,0))))
    [void]$els.Add((Make-Elem "rear_sight_l"   @(6.75, 12.25, 11.5) @(7.25, 12.75, 12.5) (Make-Faces @(6.75, 12.25, 11.5) @(7.25, 12.75, 12.5) @(38,0))))
    [void]$els.Add((Make-Elem "rear_sight_r"   @(8.75, 12.25, 11.5) @(9.25, 12.75, 12.5) (Make-Faces @(8.75, 12.25, 11.5) @(9.25, 12.75, 12.5) @(38,0))))
    [void]$els.Add((Make-Elem "front_sight"    @(7.5,  12.25, 0.0) @(8.5,  13.25, 1.0)  (Make-Faces @(7.5,  12.25, 0.0) @(8.5,  13.25, 1.0)  @(0,0))))
    [void]$els.Add((Make-Elem "hammer"         @(7.5,  10.5, 12.0) @(8.5,  13.0, 13.0) (Make-Faces @(7.5,  10.5, 12.0) @(8.5,  13.0, 13.0) @(38,0)) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 10.5, 12.5) })))

    # --- Sculpted Revolving Flare Cylinder with Inset Brass Flare Shells (z=6.5..10.0) ---
    [void]$els.Add((Make-Elem "cyl_drum"       @(6.25, 7.25, 6.5)  @(9.75, 10.75, 10.0) (Make-Faces @(6.25, 7.25, 6.5) @(9.75, 10.75, 10.0) @(10,26) -up @(38,0) -down @(38,0))))
    # Brass flare shells peeking cleanly along the upper & lower flutes on both sides!
    [void]$els.Add((Make-Elem "shell_ul"       @(5.75, 9.25, 7.0)  @(6.25, 10.25, 9.5) (Make-Faces @(5.75, 9.25, 7.0)  @(6.25, 10.25, 9.5) @(22,26))))
    [void]$els.Add((Make-Elem "shell_ll"       @(5.75, 7.75, 7.0)  @(6.25, 8.75,  9.5) (Make-Faces @(5.75, 7.75, 7.0)  @(6.25, 8.75,  9.5) @(22,26))))
    [void]$els.Add((Make-Elem "shell_ur"       @(9.75, 9.25, 7.0)  @(10.25, 10.25, 9.5) (Make-Faces @(9.75, 9.25, 7.0) @(10.25, 10.25, 9.5) @(22,26))))
    [void]$els.Add((Make-Elem "shell_lr"       @(9.75, 7.75, 7.0)  @(10.25, 8.75,  9.5) (Make-Faces @(9.75, 7.75, 7.0) @(10.25, 8.75,  9.5) @(22,26))))

    # --- Open Glowing Amber Thermal Chamber + Bold Safety-Orange Barrel Shroud ---
    [void]$els.Add((Make-Elem "chamber_glow"   @(6.5,  7.5,  3.5)  @(9.5,  10.5, 6.5)  (Make-Faces @(6.5,  7.5,  3.5)  @(9.5,  10.5, 6.5)  @(0,26)) -light 15))
    [void]$els.Add((Make-Elem "shroud_top"     @(6.25, 10.25, 3.5) @(9.75, 11.25, 6.5) (Make-Faces @(6.25, 10.25, 3.5) @(9.75, 11.25, 6.5) @(0,0))))
    [void]$els.Add((Make-Elem "shroud_bot"     @(6.25, 6.75, 3.5)  @(9.75, 7.75, 6.5)  (Make-Faces @(6.25, 6.75, 3.5)  @(9.75, 7.75, 6.5)  @(0,0))))
    [void]$els.Add((Make-Elem "barrel_shroud"  @(6.0,  7.0,  -1.0) @(10.0, 11.0, 3.5)  (Make-Faces @(6.0,  7.0,  -1.0) @(10.0, 11.0, 3.5)  @(0,0) -east @(64,26) -west @(64,26))))
    [void]$els.Add((Make-Elem "under_lug"      @(6.75, 5.5,  -0.5) @(9.25, 7.0,  6.5)  (Make-Faces @(6.75, 5.5,  -0.5) @(9.25, 7.0,  6.5)  @(44,26))))

    # --- Iconic Flared Wide-Bore Safety-Orange & Steel Muzzle w/ Blazing Bore Glow (-Z)! ---
    [void]$els.Add((Make-Elem "muzzle_top"     @(5.75, 10.75, -3.0) @(10.25, 11.75, -1.0) (Make-Faces @(5.75, 10.75, -3.0) @(10.25, 11.75, -1.0) @(0,0) -north @(38,0))))
    [void]$els.Add((Make-Elem "muzzle_bot"     @(5.75, 6.25,  -3.0) @(10.25, 7.25,  -1.0) (Make-Faces @(5.75, 6.25,  -3.0) @(10.25, 7.25,  -1.0) @(0,0) -north @(38,0))))
    [void]$els.Add((Make-Elem "muzzle_l"       @(5.75, 7.25,  -3.0) @(6.75,  10.75, -1.0) (Make-Faces @(5.75, 7.25,  -3.0) @(6.75,  10.75, -1.0) @(0,0) -north @(38,0))))
    [void]$els.Add((Make-Elem "muzzle_r"       @(9.25, 7.25,  -3.0) @(10.25, 10.75, -1.0) (Make-Faces @(9.25, 7.25,  -3.0) @(10.25, 10.75, -1.0) @(0,0) -north @(38,0))))
    # Blazing incandescent amber-white flare loaded right inside the deep muzzle bore!
    [void]$els.Add((Make-Elem "muzzle_glow"    @(6.75, 7.5,   -2.0) @(9.25,  10.5,  -1.0) (Make-Faces @(6.75, 7.5,   -2.0) @(9.25,  10.5,  -1.0) @(0,26)) -light 15))

    $model = [ordered]@{
        credit       = "tomyen cave_flare_launcher - Hero Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/cave_flare_launcher_atlas"; particle = "tomyen:item/cave_flare_launcher_atlas" }
        display      = (GadgetDisplay 0.80 0.72 0.68)
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "cave_flare_launcher.json") "cave_flare_launcher"
}

# ==============================================================================
# 5B. STICKY FLARE (Block — Glowing Amber Signal Flare Attached to Surface)
# ==============================================================================
function Build-StickyFlare {
    $bmp = New-Atlas 128 128
    # (0,0) Safety orange flare tube 24x20
    Paint-JappaPlate $bmp 0  0  24 20 $P_ORANGE_SAFE  -seed 131 -diagSheen $true
    # (26,0) Brass collar & adhesive base 24x20
    Paint-JappaPlate $bmp 26 0  24 20 $PAL_BRASS      -seed 133 -diagSheen $true
    # (52,0) Blazing amber-white chemical tip (exact 6x6 px bright core!)
    Paint-GlowCore   $bmp 52 0  6  6  $PAL_AMBER_GLOW
    # (74,0) Dark tar sticky pad 20x20
    Paint-JappaPlate $bmp 74 0  20 20 $P_CHARCOAL     -seed 137 -diagSheen $false

    Save-Atlas $bmp (Join-Path $BlockTexDir "sticky_flare_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Sticky base pad resting on y=0 (blockstate rotates for wall/ceiling/floor!)
    [void]$els.Add((Make-Elem "sticky_pad"    @(5.5, 0.0, 5.5)  @(10.5, 1.0, 10.5) (BoxFaces @(5.5, 0.0, 5.5)  @(10.5, 1.0, 10.5) 74 0)))
    [void]$els.Add((Make-Elem "brass_base"    @(6.5, 1.0, 6.5)  @(9.5, 2.0, 9.5)   (BoxFaces @(6.5, 1.0, 6.5)  @(9.5, 2.0, 9.5)   26 0)))
    [void]$els.Add((Make-Elem "flare_tube"    @(6.75, 2.0, 6.75) @(9.25, 5.5, 9.25) (BoxFaces @(6.75, 2.0, 6.75) @(9.25, 5.5, 9.25) 0 0)))
    [void]$els.Add((Make-Elem "flare_tube45"  @(6.75, 2.0, 6.75) @(9.25, 5.5, 9.25) (BoxFaces @(6.75, 2.0, 6.75) @(9.25, 5.5, 9.25) 0 0) -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(8, 3.75, 8) }) -inflate (-0.015)))
    [void]$els.Add((Make-Elem "brass_collar"  @(6.5, 5.5, 6.5)  @(9.5, 6.5, 9.5)   (BoxFaces @(6.5, 5.5, 6.5)  @(9.5, 6.5, 9.5)   26 0)))
    [void]$els.Add((Make-Elem "glow_flame"    @(6.5, 6.5, 6.5)  @(9.5, 9.5, 9.5)   (BoxFaces @(6.5, 6.5, 6.5)  @(9.5, 9.5, 9.5)   52 0) -light 15))
    [void]$els.Add((Make-Elem "glow_flame45"  @(6.5, 6.5, 6.5)  @(9.5, 9.5, 9.5)   (BoxFaces @(6.5, 6.5, 6.5)  @(9.5, 9.5, 9.5)   52 0) -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(8, 8.0, 8) }) -inflate (-0.015) -light 15))

    $model = [ordered]@{
        parent       = "minecraft:block/block"
        credit       = "tomyen sticky_flare - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:block/sticky_flare_atlas"; particle = "tomyen:block/sticky_flare_atlas" }
        elements     = $els
    }
    Save-Model $model (Join-Path $BlockModDir "sticky_flare.json") "sticky_flare"
}

# ==============================================================================
# 2B. FOAM PLATFORM (Block — Glowing Warm Amber-Gold Bouncy Foam Cushion)
# ==============================================================================
function Build-FoamPlatform {
    $bmp = New-Atlas 128 128
    # (0,0) Bubbly warm amber-cream foam top 32x32
    Paint-JappaPlate $bmp 0  0  32 32 $P_FOAM_CREAM -seed 141 -diagSheen $false -softBevel $true
    # Paint organic Jappa foam bubbles on top & sides!
    $cLo = HexColor "#a66e21"; $cMid = HexColor "#cf9132"; $cHi = HexColor "#fff3bd"
    foreach ($b in @(@(5,6),@(14,5),@(24,7),@(9,15),@(20,16),@(26,22),@(6,24),@(15,25))) {
        $bx = $b[0]; $by = $b[1]
        Set-Px $bmp $bx $by $cHi; Set-Px $bmp ($bx+1) $by $cHi
        Set-Px $bmp $bx ($by+1) $cHi; Set-Px $bmp ($bx+2) ($by+1) $cMid
        Set-Px $bmp ($bx+1) ($by+2) $cLo; Set-Px $bmp ($bx+2) ($by+2) $cLo
    }
    # (34,0) Deeper amber foam sides 32x32
    Paint-JappaPlate $bmp 34 0  32 32 $P_AMBER_GOLD -seed 143 -aoBottom $true -diagSheen $false
    foreach ($b in @(@(4,8),@(12,12),@(22,6),@(26,18),@(8,22),@(18,20))) {
        $bx = 34 + $b[0]; $by = $b[1]
        Set-Px $bmp $bx $by $cHi; Set-Px $bmp ($bx+1) ($by+1) $cLo
    }
    # (68,0) Glowing inner core 24x24
    Paint-GlowCore $bmp 68 0 24 24 $P_FOAM_CREAM

    Save-Atlas $bmp (Join-Path $BlockTexDir "foam_platform_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Sculpted puffy foam block: full 16x14x16 main cushion with beveled crown & puffy side puffs
    [void]$els.Add((Make-Elem "foam_core"     @(0.5, 1.0, 0.5)  @(15.5, 15.0, 15.5) (BoxFaces @(0.5, 1.0, 0.5)  @(15.5, 15.0, 15.5) 34 0 0 0) -light 7))
    [void]$els.Add((Make-Elem "foam_top"      @(1.5, 15.0, 1.5) @(14.5, 16.0, 14.5) (BoxFaces @(1.5, 15.0, 1.5) @(14.5, 16.0, 14.5) 0 0 0 0) -light 8))
    [void]$els.Add((Make-Elem "foam_bot"      @(1.5, 0.0, 1.5)  @(14.5, 1.0, 14.5)  (BoxFaces @(1.5, 0.0, 1.5)  @(14.5, 1.0, 14.5)  34 0 34 0) -light 6))
    # Organic foam puffs bulging slightly on the 4 flanks
    [void]$els.Add((Make-Elem "puff_n"        @(3.0, 3.0, 0.0)  @(13.0, 13.0, 0.5)  (BoxFaces @(3.0, 3.0, 0.0)  @(13.0, 13.0, 0.5)  34 0)))
    [void]$els.Add((Make-Elem "puff_s"        @(3.0, 3.0, 15.5) @(13.0, 13.0, 16.0) (BoxFaces @(3.0, 3.0, 15.5) @(13.0, 13.0, 16.0) 34 0)))
    [void]$els.Add((Make-Elem "puff_w"        @(0.0, 3.0, 3.0)  @(0.5, 13.0, 13.0)  (BoxFaces @(0.0, 3.0, 3.0)  @(0.5, 13.0, 13.0)  34 0)))
    [void]$els.Add((Make-Elem "puff_e"        @(15.5, 3.0, 3.0) @(16.0, 13.0, 13.0) (BoxFaces @(15.5, 3.0, 3.0) @(16.0, 13.0, 13.0) 34 0)))

    $model = [ordered]@{
        parent       = "minecraft:block/block"
        credit       = "tomyen foam_platform - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:block/foam_platform_atlas"; particle = "tomyen:block/foam_platform_atlas" }
        elements     = $els
    }
    Save-Model $model (Join-Path $BlockModDir "foam_platform.json") "foam_platform"
}

# ==============================================================================
# 6. PORTABLE FIELD STOVE (Block — Folding Iron Grill + Glowing Embers + Copper Kettle)
# ==============================================================================
function Build-PortableFieldStove {
    $bmp = New-Atlas 128 128
    # (0,0) Forged cast-iron frame & grill 32x24
    Paint-JappaPlate $bmp 0  0  32 24 $PAL_IRON_DARK  -seed 151 -diagSheen $false
    # (34,0) Hammered copper kettle 28x24
    Paint-JappaPlate $bmp 34 0  28 24 $PAL_COPPER     -seed 153 -verdigris $true -diagSheen $true
    # (64,0) Glowing ember firebed 24x24
    Paint-GlowCore   $bmp 64 0  24 24 $P_FIRE_COAL
    # (90,0) Oak handle grip 18x14
    Paint-JappaPlate $bmp 90 0  18 14 $PAL_OAK_WOOD   -seed 157 -woodGrain $true -diagSheen $false
    # (90,16) Steel bail arch 20x16
    Paint-JappaPlate $bmp 90 16 20 16 $PAL_STEEL_BRIGHT -seed 163 -diagSheen $true
    # (0,26) Brass kettle knob 14x14
    Paint-JappaPlate $bmp 0  26 14 14 $PAL_BRASS      -seed 167 -diagSheen $true

    Save-Atlas $bmp (Join-Path $BlockTexDir "portable_field_stove_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # 4 Splayed Folding Iron Stove Legs
    [void]$els.Add((Make-Elem "leg_nw"        @(2.0, 0.0, 2.0)  @(3.5, 6.0, 3.5)   (BoxFaces @(2.0, 0.0, 2.0)  @(3.5, 6.0, 3.5)   0 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(2.75, 5.5, 2.75) })))
    [void]$els.Add((Make-Elem "leg_ne"        @(12.5, 0.0, 2.0) @(14.0, 6.0, 3.5)  (BoxFaces @(12.5, 0.0, 2.0) @(14.0, 6.0, 3.5)  0 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(13.25, 5.5, 2.75) })))
    [void]$els.Add((Make-Elem "leg_sw"        @(2.0, 0.0, 12.5) @(3.5, 6.0, 14.0)  (BoxFaces @(2.0, 0.0, 12.5) @(3.5, 6.0, 14.0)  0 0) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(2.75, 5.5, 13.25) })))
    [void]$els.Add((Make-Elem "leg_se"        @(12.5, 0.0, 12.5) @(14.0, 6.0, 14.0) (BoxFaces @(12.5, 0.0, 12.5) @(14.0, 6.0, 14.0) 0 0) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(13.25, 5.5, 13.25) })))

    # Iron Stove Frame Rim (y=5..6.5) + Crisscross Grill Bars
    [void]$els.Add((Make-Elem "rim_n"         @(1.5, 5.5, 1.5)  @(14.5, 6.5, 2.5)  (BoxFaces @(1.5, 5.5, 1.5)  @(14.5, 6.5, 2.5)  0 0)))
    [void]$els.Add((Make-Elem "rim_s"         @(1.5, 5.5, 13.5) @(14.5, 6.5, 14.5) (BoxFaces @(1.5, 5.5, 13.5) @(14.5, 6.5, 14.5) 0 0)))
    [void]$els.Add((Make-Elem "rim_w"         @(1.5, 5.5, 2.5)  @(2.5, 6.5, 13.5)  (BoxFaces @(1.5, 5.5, 2.5)  @(2.5, 6.5, 13.5)  0 0)))
    [void]$els.Add((Make-Elem "rim_e"         @(13.5, 5.5, 2.5) @(14.5, 6.5, 13.5) (BoxFaces @(13.5, 5.5, 2.5) @(14.5, 6.5, 13.5) 0 0)))
    foreach ($gx in @(4.5, 7.5, 10.5)) {
        [void]$els.Add((Make-Elem "grate_x_$gx" @($gx, 5.5, 2.5) @(($gx + 1.0), 6.0, 13.5) (BoxFaces @($gx, 5.5, 2.5) @(($gx + 1.0), 6.0, 13.5) 0 0)))
    }
    foreach ($gz in @(4.5, 7.5, 10.5)) {
        [void]$els.Add((Make-Elem "grate_z_$gz" @(2.5, 5.5, $gz) @(13.5, 6.0, ($gz + 1.0)) (BoxFaces @(2.5, 5.5, $gz) @(13.5, 6.0, ($gz + 1.0)) 0 0) -inflate (-0.01)))
    }

    # Slung Fire Pan & Glowing Embers underneath the grate (y=2..5)
    [void]$els.Add((Make-Elem "fire_tray"     @(3.5, 2.0, 3.5)  @(12.5, 3.5, 12.5) (BoxFaces @(3.5, 2.0, 3.5)  @(12.5, 3.5, 12.5) 0 0)))
    [void]$els.Add((Make-Elem "embers_bed"    @(4.0, 3.5, 4.0)  @(12.0, 5.0, 12.0) (BoxFaces @(4.0, 3.5, 4.0)  @(12.0, 5.0, 12.0) 64 0) -light 15))
    [void]$els.Add((Make-Elem "ember_flame1"  @(6.0, 4.5, 6.0)  @(10.0, 6.0, 10.0) (BoxFaces @(6.0, 4.5, 6.0)  @(10.0, 6.0, 10.0) 64 0) -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(8, 5.25, 8) }) -light 15))

    # Hammered Copper Field Kettle sitting on the grate (y=6..12)
    [void]$els.Add((Make-Elem "kettle_base"   @(5.0, 6.5, 5.0)  @(11.0, 7.5, 11.0) (BoxFaces @(5.0, 6.5, 5.0)  @(11.0, 7.5, 11.0) 0 0)))
    [void]$els.Add((Make-Elem "kettle_body"   @(4.5, 7.5, 4.5)  @(11.5, 11.5, 11.5) (BoxFaces @(4.5, 7.5, 4.5)  @(11.5, 11.5, 11.5) 34 0)))
    [void]$els.Add((Make-Elem "kettle_lid"    @(5.5, 11.5, 5.5) @(10.5, 12.5, 10.5) (BoxFaces @(5.5, 11.5, 5.5) @(10.5, 12.5, 10.5) 34 0)))
    [void]$els.Add((Make-Elem "kettle_knob"   @(7.25, 12.5, 7.25) @(8.75, 13.5, 8.75) (BoxFaces @(7.25, 12.5, 7.25) @(8.75, 13.5, 8.75) 0 26)))
    # Angled Copper Spout facing NORTH (-Z)
    [void]$els.Add((Make-Elem "kettle_spout"  @(7.0, 8.5, 2.0)  @(9.0, 10.0, 5.0)  (BoxFaces @(7.0, 8.5, 2.0)  @(9.0, 10.0, 5.0)  34 0) -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(8, 9.25, 4.5) })))
    # Arched Steel Bail Handle + Carved Oak Top Grip
    [void]$els.Add((Make-Elem "bail_l"        @(4.0, 10.5, 7.5) @(5.0, 14.5, 8.5)  (BoxFaces @(4.0, 10.5, 7.5) @(5.0, 14.5, 8.5)  90 16) -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(4.5, 10.5, 8) })))
    [void]$els.Add((Make-Elem "bail_r"        @(11.0, 10.5, 7.5) @(12.0, 14.5, 8.5) (BoxFaces @(11.0, 10.5, 7.5) @(12.0, 14.5, 8.5) 90 16) -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(11.5, 10.5, 8) })))
    [void]$els.Add((Make-Elem "bail_grip"     @(5.5, 14.0, 7.25) @(10.5, 15.5, 8.75) (BoxFaces @(5.5, 14.0, 7.25) @(10.5, 15.5, 8.75) 90 0)))

    $model = [ordered]@{
        parent       = "minecraft:block/block"
        credit       = "tomyen portable_field_stove - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:block/portable_field_stove_atlas"; particle = "tomyen:block/portable_field_stove_atlas" }
        elements     = $els
    }
    Save-Model $model (Join-Path $BlockModDir "portable_field_stove.json") "portable_field_stove"
}

# ==============================================================================
# 7. POCKET VAULT RELAY (Hero Remodel — Upright Slate & Brass Vault Communicator)
#    Matches pocket_vault_relay_gui.png (upright slate body, gilded brass corner
#    guards, prominent luminous mint-emerald screen, silver rotary dial + twin
#    gold studs, top-right brass & cyan antenna) + Concept Panel 5 (tactile
#    keypad LEDs + top-left holo-emitter projecting crisp floating emerald cube!)
# ==============================================================================
function Build-PocketVaultRelay {
    $bmp = New-Atlas 128 128
    # (0,0) Rugged deep-slate armored chassis 32x24
    Paint-JappaPlate $bmp 0  0  32 24 $PAL_SLATE_ARMOR  -seed 171 -diagSheen $false -aoBottom $true
    # (34,0) Ornate gilded-brass corner guards & rails 32x24
    Paint-JappaPlate $bmp 34 0  32 24 $P_BRASS_RICH     -seed 173 -diagSheen $true
    # (68,0) Bright luminous mint-emerald display screen (12x7 px = 6.0x3.5 vox!)
    Paint-GlowCore   $bmp 68 0  12 7  $P_MINT_SCREEN
    $sRim = HexColor "#104d45"; $sGlint = HexColor "#e6fff8"
    for ($i = 0; $i -lt 12; $i++) { Set-Px $bmp (68+$i) 0 $sRim; Set-Px $bmp (68+$i) 6 $sRim }
    for ($j = 0; $j -lt 7; $j++)  { Set-Px $bmp 68 $j $sRim; Set-Px $bmp 79 $j $sRim }
    # Crisp diagonal glass reflection + subtle vault signal bars
    Set-Px $bmp 70 1 $sGlint; Set-Px $bmp 71 1 $sGlint; Set-Px $bmp 70 2 $sGlint
    Set-Px $bmp 76 4 $sGlint; Set-Px $bmp 77 3 $sGlint; Set-Px $bmp 77 4 $sGlint
    # (84,0) Recessed lower control deck with tactile keypad & status LEDs (14x8 px = 7.0x4.0 vox!)
    Paint-JappaPlate $bmp 84 0  14 8  $P_CHARCOAL       -seed 177 -diagSheen $false
    $kBtn = HexColor "#6e7f9e"; $kGrn = HexColor "#45e67a"; $kRed = HexColor "#ff524d"
    Set-Px $bmp 86 1 $kGrn; Set-Px $bmp 88 1 $kRed
    foreach ($kx in @(86, 88, 92, 94)) { Set-Px $bmp $kx 5 $kBtn; Set-Px $bmp $kx 6 $kBtn }
    # (100,0) Brushed bright silver central rotary dial (4x4 px = 2.0x2.0 vox)
    Paint-JappaPlate $bmp 100 0 4  4  $PAL_STEEL_BRIGHT -seed 179 -diagSheen $true
    # (0,26) Luminous bright cyan antenna crystal & holo projection lens (8x8 px — bright sparkly cyan!)
    Paint-JappaPlate $bmp 0  26 8  8  @("#1d99a8", "#2ec9d4", "#5ef0f0", "#a6ffff", "#e6ffff") -seed 183 -diagSheen $true -softBevel $false
    # (14,26) Crisp glowing emerald holo-vault wireframe cube (4x4 px exact — rich luminous emerald w/ subtle bright rim!)
    $eRimHi = HexColor "#b8ffd0"; $eRimLo = HexColor "#38ba64"; $eIn = HexColor "#1e8544"; $eCore = HexColor "#6ef596"
    for ($j = 0; $j -lt 4; $j++) {
        for ($i = 0; $i -lt 4; $i++) {
            $c = $eIn
            if ($i -eq 0 -or $j -eq 0) { $c = $eRimHi }
            elseif ($i -eq 3 -or $j -eq 3) { $c = $eRimLo }
            elseif ($i -eq 1 -and $j -eq 1) { $c = $eCore }
            Set-Px $bmp (14+$i) (26+$j) $c
        }
    }
    # (24,26) Gunmetal screen bezel, emitter dish & rear louvers 24x20
    Paint-JappaPlate $bmp 24 26 24 20 $PAL_IRON_FRAME   -seed 181 -diagSheen $true
    # (50,26) Rear battery vent panel 16x16
    Paint-Vents      $bmp 50 26 16 16 $PAL_SLATE_ARMOR  -horizontal $true

    Save-Atlas $bmp (Join-Path $ItemTexDir "pocket_vault_relay_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # --- Upright Rugged Deep-Slate Communicator Chassis (facing North -Z!) ---
    [void]$els.Add((Make-Elem "body_core"      @(4.0,  2.0,  6.5)  @(12.0, 12.0, 9.5)  (Make-Faces @(4.0,  2.0,  6.5)  @(12.0, 12.0, 9.5)  @(0,0))))
    [void]$els.Add((Make-Elem "grip_rib_l"     @(3.5,  3.5,  7.0)  @(4.0,  10.0, 9.0)  (Make-Faces @(3.5,  3.5,  7.0)  @(4.0,  10.0, 9.0)  @(24,26))))
    [void]$els.Add((Make-Elem "grip_rib_r"     @(12.0, 3.5,  7.0)  @(12.5, 10.0, 9.0)  (Make-Faces @(12.0, 3.5,  7.0)  @(12.5, 10.0, 9.0)  @(24,26))))
    # Clean rear battery cover & cooling vent panel (+Z back)
    [void]$els.Add((Make-Elem "rear_vent"      @(5.0,  3.5,  9.5)  @(11.0, 10.5, 10.0) (Make-Faces @(5.0,  3.5,  9.5)  @(11.0, 10.5, 10.0) @(50,26))))

    # --- Iconic Ornate Gilded-Brass Corner Bumpers & Frame Accents ---
    [void]$els.Add((Make-Elem "brass_tl"       @(3.5,  10.5, 6.25) @(5.5,  12.5, 9.75) (Make-Faces @(3.5,  10.5, 6.25) @(5.5,  12.5, 9.75) @(34,0))))
    [void]$els.Add((Make-Elem "brass_tr"       @(10.5, 10.5, 6.25) @(12.5, 12.5, 9.75) (Make-Faces @(10.5, 10.5, 6.25) @(12.5, 12.5, 9.75) @(34,0))))
    [void]$els.Add((Make-Elem "brass_bl"       @(3.5,  1.5,  6.25) @(5.5,  3.5,  9.75) (Make-Faces @(3.5,  1.5,  6.25) @(5.5,  3.5,  9.75) @(34,0))))
    [void]$els.Add((Make-Elem "brass_br"       @(10.5, 1.5,  6.25) @(12.5, 3.5,  9.75) (Make-Faces @(10.5, 1.5,  6.25) @(12.5, 3.5,  9.75) @(34,0))))
    [void]$els.Add((Make-Elem "brass_top_bar"  @(5.5,  12.0,  7.0) @(10.5, 12.5, 9.0)  (Make-Faces @(5.5,  12.0,  7.0) @(10.5, 12.5, 9.0)  @(24,26))))
    [void]$els.Add((Make-Elem "brass_bot_lip"  @(6.0,  1.25, 6.25) @(10.0, 2.25, 9.75) (Make-Faces @(6.0,  1.25, 6.25) @(10.0, 2.25, 9.75) @(34,0))))

    # --- Prominent Glowing Mint-Emerald Display Screen (-Z upper front, 100% unobstructed!) ---
    [void]$els.Add((Make-Elem "screen_bezel"   @(4.5,  7.0,  6.0)  @(11.5, 11.5, 6.5)  (Make-Faces @(4.5,  7.0,  6.0)  @(11.5, 11.5, 6.5)  @(24,26))))
    [void]$els.Add((Make-Elem "lcd_screen"     @(5.0,  7.5,  5.75) @(11.0, 11.0, 6.25) (Make-Faces @(5.0,  7.5,  5.75) @(11.0, 11.0, 6.25) @(68,0)) -light 14))

    # --- Sculpted Lower Tactical Control Deck w/ Central Silver Dial & Gold Studs ---
    [void]$els.Add((Make-Elem "control_deck"   @(4.5,  2.5,  6.0)  @(11.5, 6.5,  6.5)  (Make-Faces @(4.5,  2.5,  6.0)  @(11.5, 6.5,  6.5)  @(84,0))))
    [void]$els.Add((Make-Elem "center_dial"    @(7.0,  3.75, 5.5)  @(9.0,  5.75, 6.0)  (Make-Faces @(7.0,  3.75, 5.5)  @(9.0,  5.75, 6.0)  @(100,0))))
    [void]$els.Add((Make-Elem "stud_l"         @(5.25, 4.75, 5.5)  @(6.25, 5.75, 6.0)  (Make-Faces @(5.25, 4.75, 5.5)  @(6.25, 5.75, 6.0)  @(34,0))))
    [void]$els.Add((Make-Elem "stud_r"         @(9.75, 4.75, 5.5)  @(10.75, 5.75, 6.0) (Make-Faces @(9.75, 4.75, 5.5)  @(10.75, 5.75, 6.0) @(34,0))))

    # --- Top-Right Gilded Brass & Glowing Cyan Beacon Antenna (x < 8 = viewer's RIGHT!) ---
    [void]$els.Add((Make-Elem "ant_mount"      @(4.25, 12.5, 7.25) @(5.75, 13.5, 8.75) (Make-Faces @(4.25, 12.5, 7.25) @(5.75, 13.5, 8.75) @(24,26))))
    [void]$els.Add((Make-Elem "ant_rod"        @(4.75, 13.5, 7.75) @(5.25, 15.5, 8.25) (Make-Faces @(4.75, 13.5, 7.75) @(5.25, 15.5, 8.25) @(34,0))))
    [void]$els.Add((Make-Elem "ant_crystal"    @(4.5,  15.5, 7.5)  @(5.5,  17.0, 8.5)  (Make-Faces @(4.5,  15.5, 7.5)  @(5.5,  17.0, 8.5)  @(0,26)) -light 14))

    # --- Top-Left Holo-Emitter Dish & Floating Emerald Wireframe Vault Cube (x > 8 = viewer's LEFT!) ---
    [void]$els.Add((Make-Elem "holo_dish"      @(9.5,  12.5, 6.75) @(12.0, 13.0, 9.25) (Make-Faces @(9.5,  12.5, 6.75) @(12.0, 13.0, 9.25) @(24,26))))
    [void]$els.Add((Make-Elem "holo_lens"      @(10.0, 13.0, 7.25) @(11.5, 13.5, 8.75) (Make-Faces @(10.0, 13.0, 7.25) @(11.5, 13.5, 8.75) @(0,26)) -light 14))
    [void]$els.Add((Make-Elem "holo_cube"      @(9.75, 14.5, 7.0)  @(11.75, 16.5, 9.0) (Make-Faces @(9.75, 14.5, 7.0)  @(11.75, 16.5, 9.0) @(14,26)) -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(10.75, 15.5, 8.0) }) -light 15))
    [void]$els.Add((Make-Elem "holo_core"      @(10.25, 15.0, 7.5) @(11.25, 16.0, 8.5) (Make-Faces @(10.25, 15.0, 7.5) @(11.25, 16.0, 8.5) @(0,26)) -light 15))

    $model = [ordered]@{
        credit       = "tomyen pocket_vault_relay - Hero Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/pocket_vault_relay_atlas"; particle = "tomyen:item/pocket_vault_relay_atlas" }
        display      = [ordered]@{
            thirdperson_righthand = [ordered]@{ rotation = @(12, 165, 0); translation = @(0, 2.0, 1.0); scale = @(0.58, 0.58, 0.58) }
            thirdperson_lefthand  = [ordered]@{ rotation = @(12, 165, 0); translation = @(0, 2.0, 1.0); scale = @(0.58, 0.58, 0.58) }
            firstperson_righthand = [ordered]@{ rotation = @(-10, 158, 0); translation = @(1.5, 2.5, 0.5); scale = @(0.62, 0.62, 0.62) }
            firstperson_lefthand  = [ordered]@{ rotation = @(-10, 158, 0); translation = @(1.5, 2.5, 0.5); scale = @(0.62, 0.62, 0.62) }
            gui                   = [ordered]@{ rotation = @(24, -36, 0); translation = @(0, -0.5, 0); scale = @(0.86, 0.86, 0.86) }
            ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.0, 0); scale = @(0.48, 0.48, 0.48) }
            fixed                 = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.82, 0.82, 0.82) }
        }
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "pocket_vault_relay.json") "pocket_vault_relay"
}

# ==============================================================================
# 8. BOSS TROPHY STAND (Block — Sculpted Deepslate, Oak & Gilded Brass Pedestal)
# ==============================================================================
function Build-BossTrophyStand {
    $bmp = New-Atlas 128 128
    # (0,0) Chiseled deepslate plinth 32x32
    Paint-JappaPlate $bmp 0  0  32 32 $P_DEEPSLATE   -seed 191 -aoBottom $true -diagSheen $false
    # (34,0) Recessed beveled oak wood core 28x24
    Paint-JappaPlate $bmp 34 0  28 24 $PAL_OAK_WOOD  -seed 193 -woodGrain $true -aoBottom $true -aoTop $true -diagSheen $false
    # (64,0) Gilded ornate brass brackets & cradle 28x28
    Paint-JappaPlate $bmp 64 0  28 28 $PAL_BRASS     -seed 197 -diagSheen $true
    # (94,0) Chiseled cornice frieze strip (24x8 px = 12x4 voxels!)
    Paint-JappaPlate $bmp 94 0  24 8  $P_DEEPSLATE   -seed 199 -diagSheen $false
    $fDark = HexColor "#1b1d24"; $fHi = HexColor "#788091"
    for ($i = 2; $i -lt 22; $i += 4) {
        Set-Px $bmp (94+$i) 2 $fDark; Set-Px $bmp (94+$i+1) 2 $fDark
        Set-Px $bmp (94+$i) 3 $fDark; Set-Px $bmp (94+$i+2) 4 $fDark
        Set-Px $bmp (94+$i+1) 5 $fHi; Set-Px $bmp (94+$i+2) 5 $fHi
    }
    # (0,34) Crimson velvet cushion pad on top cradle 20x20
    Paint-JappaPlate $bmp 0  34 20 20 $PAL_CRIMSON   -seed 203 -diagSheen $false

    Save-Atlas $bmp (Join-Path $BlockTexDir "boss_trophy_stand_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Stepped Deepslate Base Plinth (y=0..2.5)
    [void]$els.Add((Make-Elem "plinth_low"    @(1.0, 0.0, 1.0)  @(15.0, 1.5, 15.0) (BoxFaces @(1.0, 0.0, 1.0)  @(15.0, 1.5, 15.0) 0 0)))
    [void]$els.Add((Make-Elem "plinth_mid"    @(2.0, 1.5, 2.0)  @(14.0, 3.0, 14.0) (BoxFaces @(2.0, 1.5, 2.0)  @(14.0, 3.0, 14.0) 0 0)))

    # Central Oak Wood Core Column (y=3..9.5)
    [void]$els.Add((Make-Elem "oak_core"      @(3.0, 3.0, 3.0)  @(13.0, 9.5, 13.0) (BoxFaces @(3.0, 3.0, 3.0)  @(13.0, 9.5, 13.0) 34 0)))

    # 4 Ornate Gilded Brass Corner Pillars + Foot/Crown Brackets (protruding 0.5 vox past plinth_mid to eliminate z-fighting!)
    foreach ($cx in @(1.5, 12.5)) {
        foreach ($cz in @(1.5, 12.5)) {
            [void]$els.Add((Make-Elem "foot_b_${cx}_${cz}" @($cx, 1.0, $cz) @(($cx + 2.0), 3.0, ($cz + 2.0)) (BoxFaces @($cx, 1.0, $cz) @(($cx + 2.0), 3.0, ($cz + 2.0)) 64 0)))
            [void]$els.Add((Make-Elem "pillar_${cx}_${cz}" @(($cx + 0.5), 3.0, ($cz + 0.5)) @(($cx + 1.5), 9.5, ($cz + 1.5)) (BoxFaces @(($cx + 0.5), 3.0, ($cz + 0.5)) @(($cx + 1.5), 9.5, ($cz + 1.5)) 64 0)))
            [void]$els.Add((Make-Elem "crown_b_${cx}_${cz}" @($cx, 9.5, $cz) @(($cx + 2.0), 12.5, ($cz + 2.0)) (BoxFaces @($cx, 9.5, $cz) @(($cx + 2.0), 12.5, ($cz + 2.0)) 64 0)))
        }
    }

    # Chiseled Deepslate Cornice Frieze (y=9.5..12.0) + Top Display Table & Crimson Cushion
    [void]$els.Add((Make-Elem "cornice"       @(2.0, 9.5, 2.0)  @(14.0, 12.0, 14.0) (BoxFaces @(2.0, 9.5, 2.0)  @(14.0, 12.0, 14.0) 94 0 0 0) -inflate (-0.01)))
    [void]$els.Add((Make-Elem "brass_cradle"  @(3.5, 12.0, 3.5) @(12.5, 12.5, 12.5) (BoxFaces @(3.5, 12.0, 3.5) @(12.5, 12.5, 12.5) 64 0)))
    [void]$els.Add((Make-Elem "velvet_pad"    @(4.5, 12.5, 4.5) @(11.5, 13.0, 11.5) (BoxFaces @(4.5, 12.5, 4.5) @(11.5, 13.0, 11.5) 0 34)))

    $model = [ordered]@{
        parent       = "minecraft:block/block"
        credit       = "tomyen boss_trophy_stand - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:block/boss_trophy_stand_atlas"; particle = "tomyen:block/boss_trophy_stand_atlas" }
        elements     = $els
    }
    Save-Model $model (Join-Path $BlockModDir "boss_trophy_stand.json") "boss_trophy_stand"
}

Build-ApothecaryInjector
Build-PlatformFoamGun
Build-SiphonBeam
Build-TurretBriefcase
Build-DeployedTurret
Build-CaveFlareLauncher
Build-StickyFlare
Build-FoamPlatform
Build-PortableFieldStove
Build-PocketVaultRelay
Build-BossTrophyStand

Write-Host "ALL 11 Tech Weapons Part B & Utility Gadget 3D models built with 0 violations!" -ForegroundColor Green
