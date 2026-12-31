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

# Custom Jappa palettes matching Concept Panels 4, 5, 6
$P_ORANGE_SAFE = @("#7a2d10", "#ad4414", "#db5d1a", "#f2812e", "#ffab57")
$P_AMBER_GOLD  = @("#75420c", "#a86114", "#d9891e", "#f5b53d", "#ffe382")
$P_FOAM_CREAM  = @("#a66e21", "#cf9132", "#ebb54d", "#ffd878", "#fff3bd")
$P_TONIC_GREEN = @("#145929", "#1e873a", "#30bf4f", "#66e877", "#c4ffbe")
$P_GLASS_TINT  = @("#557d7d", "#74a6a6", "#99cccc", "#c2ebeb", "#e8ffff")
$P_CHARCOAL    = @("#171a20", "#242933", "#353c4a", "#4a5366", "#647085")
$P_DEEPSLATE   = @("#23252b", "#333740", "#464b57", "#5c6373", "#788091")
$P_RED_EYE     = @("#5c0e14", "#991720", "#d9252e", "#ff524d", "#ffbfb8")
$P_FIRE_COAL   = @("#5e170a", "#9e2b0d", "#db4d14", "#f78420", "#ffe066")
$P_CORK        = @("#66472c", "#8a6340", "#ad8056", "#cc9e72", "#e6bc93")

# ==============================================================================
# 1. APOTHECARY INJECTOR (Item — Brass-and-Oak Pressurized Tonic Dart Rifle)
# ==============================================================================
function Build-ApothecaryInjector {
    $bmp = New-Atlas 128 128
    # (0,0) Oak wood 40x24
    Paint-JappaPlate $bmp 0  0  40 24 $PAL_OAK_WOOD  -seed 11 -woodGrain $true -diagSheen $false
    # (42,0) Dark oak grip/accent 28x20
    Paint-JappaPlate $bmp 42 0  28 20 $PAL_DARK_WOOD -seed 13 -woodGrain $true -diagSheen $false
    # (72,0) Polished brass 32x24
    Paint-JappaPlate $bmp 72 0  32 24 $PAL_BRASS     -seed 17 -diagSheen $true
    # (0,26) Steel barrel/needle 40x20
    Paint-JappaPlate $bmp 0  26 40 20 $PAL_STEEL_BRIGHT -seed 19 -diagSheen $true
    # (42,26) Dark iron frame 32x20
    Paint-JappaPlate $bmp 42 26 32 20 $PAL_IRON_DARK -seed 23 -diagSheen $false
    # (76,26) Glowing emerald tonic liquid 28x20
    Paint-GlowCore   $bmp 76 26 28 20 $P_TONIC_GREEN
    # (0,48) Glass vial shell 24x20
    Paint-JappaPlate $bmp 0  48 24 20 $P_GLASS_TINT  -seed 29 -diagSheen $true
    # (26,48) Cork stopper 16x16
    Paint-JappaPlate $bmp 26 48 16 16 $P_CORK        -seed 31 -woodGrain $true -diagSheen $false
    # (44,48) Pressure gauge dial face 8x8
    Paint-JappaPlate $bmp 44 48 8  8  $PAL_BONE      -seed 37 -diagSheen $false
    Set-Px $bmp 47 51 (HexColor "#23272e"); Set-Px $bmp 48 50 (HexColor "#cf524e"); Set-Px $bmp 49 49 (HexColor "#cf524e")
    # (54,48) Brass gear face 10x10
    Paint-JappaPlate $bmp 54 48 10 10 $PAL_BRASS     -seed 41 -diagSheen $true
    Set-Px $bmp 58 52 (HexColor "#3b2818"); Set-Px $bmp 59 52 (HexColor "#3b2818")
    Set-Px $bmp 58 53 (HexColor "#3b2818"); Set-Px $bmp 59 53 (HexColor "#3b2818")

    Save-Atlas $bmp (Join-Path $ItemTexDir "apothecary_injector_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Oak buttstock & buttplate (+Z rear)
    [void]$els.Add((Make-Elem "butt_plate"   @(7.0, 4.5, 22.0) @(9.0, 8.5, 23.0) (BoxFaces @(7.0, 4.5, 22.0) @(9.0, 8.5, 23.0) 72 0)))
    [void]$els.Add((Make-Elem "stock_rear"   @(7.0, 5.0, 17.0) @(9.0, 8.0, 22.0) (BoxFaces @(7.0, 5.0, 17.0) @(9.0, 8.0, 22.0) 0 0)))
    [void]$els.Add((Make-Elem "stock_comb"   @(7.0, 7.0, 15.0) @(9.0, 8.5, 18.0) (BoxFaces @(7.0, 7.0, 15.0) @(9.0, 8.5, 18.0) 0 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 7.5, 16.5) }) -inflate (-0.01)))
    [void]$els.Add((Make-Elem "stock_wrist"  @(7.25, 5.5, 13.5) @(8.75, 7.5, 17.5) (BoxFaces @(7.25, 5.5, 13.5) @(8.75, 7.5, 17.5) 42 0) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 6.5, 15.5) })))
    # Brass stock inlay bands
    [void]$els.Add((Make-Elem "stock_band"   @(6.75, 5.0, 20.0) @(9.25, 8.0, 20.5) (BoxFaces @(6.75, 5.0, 20.0) @(9.25, 8.0, 20.5) 72 0)))
    # Lever-action brass trigger loop
    [void]$els.Add((Make-Elem "lever_back"   @(7.5, 3.5, 14.5) @(8.5, 6.0, 15.5) (BoxFaces @(7.5, 3.5, 14.5) @(8.5, 6.0, 15.5) 72 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 4.75, 15.0) })))
    [void]$els.Add((Make-Elem "lever_bot"    @(7.5, 3.5, 11.5) @(8.5, 4.5, 15.0) (BoxFaces @(7.5, 3.5, 11.5) @(8.5, 4.5, 15.0) 72 0)))
    [void]$els.Add((Make-Elem "lever_front"  @(7.5, 4.5, 11.5) @(8.5, 6.5, 12.5) (BoxFaces @(7.5, 4.5, 11.5) @(8.5, 6.5, 12.5) 72 0)))
    [void]$els.Add((Make-Elem "trigger"      @(7.75, 4.5, 13.0) @(8.25, 6.0, 13.5) (BoxFaces @(7.75, 4.5, 13.0) @(8.25, 6.0, 13.5) 42 26)))

    # Main receiver body (oak lower + brass frame + glowing green chamber)
    [void]$els.Add((Make-Elem "receiver_oak" @(7.0, 6.0, 6.5)  @(9.0, 8.0, 14.0) (BoxFaces @(7.0, 6.0, 6.5)  @(9.0, 8.0, 14.0) 0 0)))
    [void]$els.Add((Make-Elem "chamber_glow" @(7.25, 7.5, 8.0) @(8.75, 9.0, 12.5) (BoxFaces @(7.25, 7.5, 8.0) @(8.75, 9.0, 12.5) 76 26) -light 12))
    [void]$els.Add((Make-Elem "brass_collar1" @(6.75, 6.0, 12.5) @(9.25, 9.0, 13.5) (BoxFaces @(6.75, 6.0, 12.5) @(9.25, 9.0, 13.5) 72 0)))
    [void]$els.Add((Make-Elem "brass_collar2" @(6.75, 6.0, 7.0)  @(9.25, 9.0, 8.0)  (BoxFaces @(6.75, 6.0, 7.0)  @(9.25, 9.0, 8.0)  72 0)))
    [void]$els.Add((Make-Elem "under_mag"    @(7.25, 4.5, 8.5)  @(8.75, 6.0, 11.0) (BoxFaces @(7.25, 4.5, 8.5)  @(8.75, 6.0, 11.0) 42 26)))

    # Clockwork brass gears on both flanks of receiver
    [void]$els.Add((Make-Elem "gear_l"       @(6.25, 6.5, 11.5) @(6.75, 9.0, 14.0) (BoxFaces @(6.25, 6.5, 11.5) @(6.75, 9.0, 14.0) 54 48) -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(6.5, 7.75, 12.75) })))
    [void]$els.Add((Make-Elem "gear_r"       @(9.25, 6.5, 11.5) @(9.75, 9.0, 14.0) (BoxFaces @(9.25, 6.5, 11.5) @(9.75, 9.0, 14.0) 54 48) -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(9.5, 7.75, 12.75) })))
    # Hammer spur
    [void]$els.Add((Make-Elem "hammer"       @(7.5, 8.5, 13.5) @(8.5, 10.5, 14.5) (BoxFaces @(7.5, 8.5, 13.5) @(8.5, 10.5, 14.5) 72 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 8.5, 14.0) })))

    # Slanted top-mounted corked glowing emerald Tonic Vial! (-22.5 deg x tilts top forward/backward; +22.5 tilts top +Z back)
    [void]$els.Add((Make-Elem "vial_collar"  @(7.0, 8.5, 10.0) @(9.0, 9.5, 12.0) (BoxFaces @(7.0, 8.5, 10.0) @(9.0, 9.5, 12.0) 72 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 9.0, 11.0) })))
    [void]$els.Add((Make-Elem "vial_tonic"   @(7.25, 9.5, 10.25) @(8.75, 12.5, 11.75) (BoxFaces @(7.25, 9.5, 10.25) @(8.75, 12.5, 11.75) 76 26) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 9.0, 11.0) }) -light 14))
    [void]$els.Add((Make-Elem "vial_glass_rim" @(7.0, 12.5, 10.0) @(9.0, 13.0, 12.0) (BoxFaces @(7.0, 12.5, 10.0) @(9.0, 13.0, 12.0) 0 48) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 9.0, 11.0) })))
    [void]$els.Add((Make-Elem "vial_cork"    @(7.25, 13.0, 10.25) @(8.75, 14.0, 11.75) (BoxFaces @(7.25, 13.0, 10.25) @(8.75, 14.0, 11.75) 26 48) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 9.0, 11.0) })))

    # Brass pressure gauge dial ahead of vial
    [void]$els.Add((Make-Elem "gauge_stem"   @(7.5, 9.0, 7.0)  @(8.5, 10.5, 8.0)  (BoxFaces @(7.5, 9.0, 7.0)  @(8.5, 10.5, 8.0)  72 0)))
    [void]$els.Add((Make-Elem "gauge_dial"   @(7.0, 10.5, 6.5) @(9.0, 11.5, 8.5)  (BoxFaces @(7.0, 10.5, 6.5) @(9.0, 11.5, 8.5)  72 0 44 48)))

    # Forend, twin steel barrel rails, brass rings & sharp injector needle tip (-Z front)
    [void]$els.Add((Make-Elem "forend_wood"  @(7.0, 6.0, -2.0) @(9.0, 7.5, 7.0)   (BoxFaces @(7.0, 6.0, -2.0) @(9.0, 7.5, 7.0)   0 0)))
    [void]$els.Add((Make-Elem "barrel_steel" @(7.25, 7.5, -4.5) @(8.75, 9.0, 7.0) (BoxFaces @(7.25, 7.5, -4.5) @(8.75, 9.0, 7.0) 0 26)))
    [void]$els.Add((Make-Elem "barrel_ring1" @(6.75, 6.0, 2.0) @(9.25, 9.0, 3.0)  (BoxFaces @(6.75, 6.0, 2.0) @(9.25, 9.0, 3.0)  72 0)))
    [void]$els.Add((Make-Elem "barrel_ring2" @(6.75, 6.0, -2.5) @(9.25, 9.5, -1.5) (BoxFaces @(6.75, 6.0, -2.5) @(9.25, 9.5, -1.5) 72 0)))
    [void]$els.Add((Make-Elem "needle_hub"   @(7.5, 7.75, -6.0) @(8.5, 8.75, -4.5) (BoxFaces @(7.5, 7.75, -6.0) @(8.5, 8.75, -4.5) 72 0)))
    [void]$els.Add((Make-Elem "needle_tip"   @(7.75, 8.0, -10.5) @(8.25, 8.5, -6.0) (BoxFaces @(7.75, 8.0, -10.5) @(8.25, 8.5, -6.0) 0 26)))

    $model = [ordered]@{
        credit       = "tomyen apothecary_injector - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/apothecary_injector_atlas"; particle = "tomyen:item/apothecary_injector_atlas" }
        display      = (RifleDisplay 0.50 0.58 0.64)
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "apothecary_injector.json") "apothecary_injector"
}

# ==============================================================================
# 2. PLATFORM FOAM GUN (Item — Amber & Tar Drum Foam Sprayer)
# ==============================================================================
function Build-PlatformFoamGun {
    $bmp = New-Atlas 128 128
    # (0,0) Charcoal/tar gunmetal 40x24
    Paint-JappaPlate $bmp 0  0  40 24 $P_CHARCOAL   -seed 51 -diagSheen $false
    # (42,0) Safety amber-orange frame ribs 36x24
    Paint-JappaPlate $bmp 42 0  36 24 $P_AMBER_GOLD -seed 53 -diagSheen $true
    # (80,0) Industrial dark iron nozzle 28x24
    Paint-JappaPlate $bmp 80 0  28 24 $PAL_IRON_FRAME -seed 57 -diagSheen $true
    # (0,26) Hazard stripe strip 28x10
    Paint-HazardStripe $bmp 0 26 28 10
    # (30,26) Glowing warm cream-amber foam glob 24x20
    Paint-GlowCore   $bmp 30 26 24 20 $P_FOAM_CREAM
    # (56,26) Side vents 20x14
    Paint-Vents      $bmp 56 26 20 14 $P_CHARCOAL -horizontal $false

    Save-Atlas $bmp (Join-Path $ItemTexDir "platform_foam_gun_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Rear skeletal amber/charcoal stock
    [void]$els.Add((Make-Elem "stock_pad"     @(6.5, 6.0, 17.5) @(9.5, 11.0, 19.0) (BoxFaces @(6.5, 6.0, 17.5) @(9.5, 11.0, 19.0) 0 0)))
    [void]$els.Add((Make-Elem "stock_top"     @(6.75, 9.5, 13.5) @(9.25, 11.0, 18.0) (BoxFaces @(6.75, 9.5, 13.5) @(9.25, 11.0, 18.0) 42 0)))
    [void]$els.Add((Make-Elem "stock_strut"   @(7.0, 6.5, 14.5) @(9.0, 8.0, 18.0) (BoxFaces @(7.0, 6.5, 14.5) @(9.0, 8.0, 18.0) 42 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 7.25, 16.5) })))

    # Pistol grip & trigger guard
    [void]$els.Add((Make-Elem "grip"          @(7.0, 3.0, 11.5) @(9.0, 7.5, 13.5) (BoxFaces @(7.0, 3.0, 11.5) @(9.0, 7.5, 13.5) 0 0) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 7.0, 12.5) })))
    [void]$els.Add((Make-Elem "grip_base"     @(6.75, 2.5, 12.5) @(9.25, 3.5, 15.0) (BoxFaces @(6.75, 2.5, 12.5) @(9.25, 3.5, 15.0) 42 0)))

    # Main heavy cylindrical-chamfered receiver & barrel housing
    [void]$els.Add((Make-Elem "body_main"     @(6.0, 7.0, 0.0)  @(10.0, 11.0, 14.5) (BoxFaces @(6.0, 7.0, 0.0)  @(10.0, 11.0, 14.5) 0 0)))
    [void]$els.Add((Make-Elem "body_vent_l"   @(5.5, 7.5, 10.0) @(6.0, 10.5, 13.5) (BoxFaces @(5.5, 7.5, 10.0) @(6.0, 10.5, 13.5) 56 26)))
    [void]$els.Add((Make-Elem "body_vent_r"   @(10.0, 7.5, 10.0) @(10.5, 10.5, 13.5) (BoxFaces @(10.0, 7.5, 10.0) @(10.5, 10.5, 13.5) 56 26)))

    # Heavy amber structural clamp rings + top carry handle
    [void]$els.Add((Make-Elem "amber_ring_r"  @(5.5, 6.5, 9.0)  @(10.5, 11.5, 10.5) (BoxFaces @(5.5, 6.5, 9.0)  @(10.5, 11.5, 10.5) 42 0)))
    [void]$els.Add((Make-Elem "amber_ring_f"  @(5.5, 6.5, 4.5)  @(10.5, 11.5, 6.0)  (BoxFaces @(5.5, 6.5, 4.5)  @(10.5, 11.5, 6.0)  42 0)))
    [void]$els.Add((Make-Elem "amber_ring_m"  @(5.5, 6.5, -0.5) @(10.5, 11.5, 1.0)  (BoxFaces @(5.5, 6.5, -0.5) @(10.5, 11.5, 1.0)  42 0)))
    [void]$els.Add((Make-Elem "carry_bar"     @(7.0, 11.5, 5.0) @(9.0, 12.5, 10.0)  (BoxFaces @(7.0, 11.5, 5.0) @(9.0, 12.5, 10.0)  0 0)))
    [void]$els.Add((Make-Elem "amber_rail_l"  @(5.5, 7.0, 5.5)  @(6.5, 8.5, 9.5)    (BoxFaces @(5.5, 7.0, 5.5)  @(6.5, 8.5, 9.5)    42 0)))
    [void]$els.Add((Make-Elem "amber_rail_r"  @(9.5, 7.0, 5.5)  @(10.5, 8.5, 9.5)   (BoxFaces @(9.5, 7.0, 5.5)  @(10.5, 8.5, 9.5)   42 0)))

    # Underslung Tar/Rubber Drum Magazine (octagonal via 0° + 45° slabs on X axis!)
    [void]$els.Add((Make-Elem "drum_core"     @(5.5, 1.5, 5.0)  @(10.5, 6.5, 10.0) (BoxFaces @(5.5, 1.5, 5.0)  @(10.5, 6.5, 10.0) 0 0)))
    [void]$els.Add((Make-Elem "drum_diag"     @(5.5, 1.5, 5.0)  @(10.5, 6.5, 10.0) (BoxFaces @(5.5, 1.5, 5.0)  @(10.5, 6.5, 10.0) 0 0) -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(8, 4.0, 7.5) }) -inflate (-0.015)))
    [void]$els.Add((Make-Elem "drum_band"     @(7.25, 1.25, 4.75) @(8.75, 6.75, 10.25) (BoxFaces @(7.25, 1.25, 4.75) @(8.75, 6.75, 10.25) 42 0)))
    [void]$els.Add((Make-Elem "drum_band45"   @(7.25, 1.25, 4.75) @(8.75, 6.75, 10.25) (BoxFaces @(7.25, 1.25, 4.75) @(8.75, 6.75, 10.25) 42 0) -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(8, 4.0, 7.5) }) -inflate (-0.02)))

    # Hazard stripe under-rail & vertical foregrip
    [void]$els.Add((Make-Elem "hazard_rail"   @(6.5, 6.0, 0.0)  @(9.5, 7.0, 5.0)   (BoxFaces @(6.5, 6.0, 0.0)  @(9.5, 7.0, 5.0)   0 26)))
    [void]$els.Add((Make-Elem "foregrip"      @(7.25, 2.5, 0.5) @(8.75, 6.0, 2.0)  (BoxFaces @(7.25, 2.5, 0.5) @(8.75, 6.0, 2.0)  0 0)))
    [void]$els.Add((Make-Elem "foregrip_trim" @(7.0, 2.0, 0.25) @(9.0, 3.0, 2.25)  (BoxFaces @(7.0, 2.0, 0.25) @(9.0, 3.0, 2.25)  42 0)))

    # Flared dark-iron foam nozzle + glowing amber-cream foam oozing out!
    [void]$els.Add((Make-Elem "nozzle_top"    @(5.5, 10.5, -4.5) @(10.5, 11.5, -0.5) (BoxFaces @(5.5, 10.5, -4.5) @(10.5, 11.5, -0.5) 80 0)))
    [void]$els.Add((Make-Elem "nozzle_bot"    @(5.5, 6.5, -4.5)  @(10.5, 7.5, -0.5)  (BoxFaces @(5.5, 6.5, -4.5)  @(10.5, 7.5, -0.5)  80 0)))
    [void]$els.Add((Make-Elem "nozzle_l"      @(5.5, 7.5, -4.5)  @(6.5, 10.5, -0.5)  (BoxFaces @(5.5, 7.5, -4.5)  @(6.5, 10.5, -0.5)  80 0)))
    [void]$els.Add((Make-Elem "nozzle_r"      @(9.5, 7.5, -4.5)  @(10.5, 10.5, -0.5) (BoxFaces @(9.5, 7.5, -4.5)  @(10.5, 10.5, -0.5) 80 0)))
    [void]$els.Add((Make-Elem "foam_ooze1"    @(6.75, 7.75, -6.5) @(9.25, 10.0, -3.5) (BoxFaces @(6.75, 7.75, -6.5) @(9.25, 10.0, -3.5) 30 26) -light 12))
    [void]$els.Add((Make-Elem "foam_drip"     @(7.25, 5.5, -6.5)  @(8.75, 8.0, -5.0)  (BoxFaces @(7.25, 5.5, -6.5)  @(8.75, 8.0, -5.0)  30 26) -light 12))

    $model = [ordered]@{
        credit       = "tomyen platform_foam_gun - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/platform_foam_gun_atlas"; particle = "tomyen:item/platform_foam_gun_atlas" }
        display      = (RifleDisplay 0.52 0.58 0.65)
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "platform_foam_gun.json") "platform_foam_gun"
}

# ==============================================================================
# 3. SIPHON BEAM (Item — Soul Vacuum Upgrade Cannon w/ Swirling Teal Tank)
# ==============================================================================
function Build-SiphonBeam {
    $bmp = New-Atlas 128 128
    # (0,0) Dark iron heavy chassis 36x24
    Paint-JappaPlate $bmp 0  0  36 24 $PAL_IRON_DARK -seed 61 -diagSheen $false
    # (38,0) Bright steel funnel & trim 32x24
    Paint-JappaPlate $bmp 38 0  32 24 $PAL_IRON_FRAME -seed 63 -diagSheen $true
    # (72,0) Gilded brass coils 32x24
    Paint-JappaPlate $bmp 72 0  32 24 $PAL_BRASS     -seed 67 -diagSheen $true
    # (0,26) Swirling cyan soul reservoir panel 28x24
    Paint-GlowCore   $bmp 0  26 28 24 $PAL_CYAN_GLOW
    # Paint crisp glass tank border & swirling soul wisp highlights
    $gRim = HexColor "#c2ebeb"; $gCore = HexColor "#ffffff"
    for ($i = 0; $i -lt 28; $i++) { Set-Px $bmp $i 26 $gRim; Set-Px $bmp $i 49 $gRim }
    for ($j = 0; $j -lt 24; $j++) { Set-Px $bmp 0 (26+$j) $gRim; Set-Px $bmp 27 (26+$j) $gRim }
    foreach ($pt in @(@(10,35),@(11,34),@(12,34),@(13,35),@(14,37),@(13,39),@(11,40),@(9,39),@(15,35),@(16,36))) {
        Set-Px $bmp $pt[0] $pt[1] $gCore
    }
    # (30,26) Dark oak handles 20x16
    Paint-JappaPlate $bmp 30 26 20 16 $PAL_DARK_WOOD -seed 71 -woodGrain $true -diagSheen $false
    # (52,26) Glowing cyan barrel core 28x16
    Paint-GlowCore   $bmp 52 26 28 16 $PAL_CYAN_GLOW

    Save-Atlas $bmp (Join-Path $ItemTexDir "siphon_beam_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Rear dark-iron cylindrical cap & brass collar (+Z)
    [void]$els.Add((Make-Elem "rear_cap"      @(5.5, 6.0, 15.0) @(10.5, 11.0, 17.5) (BoxFaces @(5.5, 6.0, 15.0) @(10.5, 11.0, 17.5) 0 0)))
    [void]$els.Add((Make-Elem "rear_cap45"    @(5.5, 6.0, 15.0) @(10.5, 11.0, 17.5) (BoxFaces @(5.5, 6.0, 15.0) @(10.5, 11.0, 17.5) 0 0) -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(8, 8.5, 16.25) }) -inflate (-0.015)))
    [void]$els.Add((Make-Elem "rear_brass"    @(5.25, 5.75, 14.0) @(10.75, 11.25, 15.0) (BoxFaces @(5.25, 5.75, 14.0) @(10.75, 11.25, 15.0) 72 0)))

    # Main lower chassis + Prominent Glowing Teal Glass Soul Reservoir Cube!
    [void]$els.Add((Make-Elem "chassis_low"   @(5.5, 5.5, 6.5)  @(10.5, 7.0, 14.5) (BoxFaces @(5.5, 5.5, 6.5)  @(10.5, 7.0, 14.5) 0 0)))
    [void]$els.Add((Make-Elem "soul_tank"     @(5.0, 7.0, 7.0)  @(11.0, 12.5, 14.0) (BoxFaces @(5.0, 7.0, 7.0)  @(11.0, 12.5, 14.0) 0 26) -light 14))
    [void]$els.Add((Make-Elem "tank_brace_f"  @(5.25, 6.0, 6.0) @(10.75, 11.5, 7.0) (BoxFaces @(5.25, 6.0, 6.0) @(10.75, 11.5, 7.0) 38 0)))

    # Angled rear grip & vertical brass-trimmed foregrip
    [void]$els.Add((Make-Elem "rear_grip"     @(7.0, 2.0, 10.5) @(9.0, 6.0, 12.5) (BoxFaces @(7.0, 2.0, 10.5) @(9.0, 6.0, 12.5) 30 26) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 5.5, 11.5) })))
    [void]$els.Add((Make-Elem "foregrip_hub"  @(7.0, 4.5, 2.0)  @(9.0, 6.0, 4.0)  (BoxFaces @(7.0, 4.5, 2.0)  @(9.0, 6.0, 4.0)  72 0)))
    [void]$els.Add((Make-Elem "foregrip_rod"  @(7.25, 1.5, 2.25) @(8.75, 4.5, 3.75) (BoxFaces @(7.25, 1.5, 2.25) @(8.75, 4.5, 3.75) 30 26)))
    [void]$els.Add((Make-Elem "foregrip_cap"  @(7.0, 1.0, 2.0)  @(9.0, 1.5, 4.0)  (BoxFaces @(7.0, 1.0, 2.0)  @(9.0, 1.5, 4.0)  72 0)))

    # Glowing cyan conduit barrel wrapped with 4 brass acceleration rings
    [void]$els.Add((Make-Elem "beam_core"     @(6.5, 7.0, -1.5) @(9.5, 10.0, 6.0) (BoxFaces @(6.5, 7.0, -1.5) @(9.5, 10.0, 6.0) 52 26) -light 13))
    foreach ($rz in @(4.5, 2.5, 0.5, -1.5)) {
        [void]$els.Add((Make-Elem "coil_$rz"  @(5.75, 6.25, $rz) @(10.25, 10.75, ($rz + 1.0)) (BoxFaces @(5.75, 6.25, $rz) @(10.25, 10.75, ($rz + 1.0)) 72 0)))
        [void]$els.Add((Make-Elem "coil45_$rz" @(5.75, 6.25, $rz) @(10.25, 10.75, ($rz + 1.0)) (BoxFaces @(5.75, 6.25, $rz) @(10.25, 10.75, ($rz + 1.0)) 72 0) -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(8, 8.5, ($rz + 0.5)) }) -inflate (-0.015)))
    }

    # Flared dark-iron bell-mouth emitter funnel (-Z front)
    [void]$els.Add((Make-Elem "bell_neck"     @(6.0, 6.5, -3.5) @(10.0, 10.5, -1.5) (BoxFaces @(6.0, 6.5, -3.5) @(10.0, 10.5, -1.5) 0 0)))
    [void]$els.Add((Make-Elem "bell_top"      @(5.0, 10.5, -6.5) @(11.0, 11.5, -3.0) (BoxFaces @(5.0, 10.5, -6.5) @(11.0, 11.5, -3.0) 38 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 10.5, -3.0) })))
    [void]$els.Add((Make-Elem "bell_bot"      @(5.0, 5.5, -6.5)  @(11.0, 6.5, -3.0)  (BoxFaces @(5.0, 5.5, -6.5)  @(11.0, 6.5, -3.0)  38 0) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 6.5, -3.0) })))
    [void]$els.Add((Make-Elem "bell_l"        @(4.5, 6.0, -6.5)  @(5.5, 11.0, -3.0)  (BoxFaces @(4.5, 6.0, -6.5)  @(5.5, 11.0, -3.0)  38 0) -rot ([ordered]@{ angle = 22.5; axis = "y"; origin = @(5.5, 8.5, -3.0) })))
    [void]$els.Add((Make-Elem "bell_r"        @(10.5, 6.0, -6.5) @(11.5, 11.0, -3.0) (BoxFaces @(10.5, 6.0, -6.5) @(11.5, 11.0, -3.0) 38 0) -rot ([ordered]@{ angle = -22.5; axis = "y"; origin = @(10.5, 8.5, -3.0) })))

    $model = [ordered]@{
        credit       = "tomyen siphon_beam - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/siphon_beam_atlas"; particle = "tomyen:item/siphon_beam_atlas" }
        display      = (RifleDisplay 0.50 0.56 0.62)
        elements     = $els
    }
    Save-Model $model (Join-Path $ItemModDir "siphon_beam.json") "siphon_beam"
}

# ==============================================================================
# 4A. TURRET BRIEFCASE CLOSED (Item — Gunmetal Spy Briefcase w/ Brass Clasps)
# ==============================================================================
function Build-TurretBriefcase {
    $bmp = New-Atlas 128 128
    # (0,0) Brushed gunmetal case body 32x24
    Paint-JappaPlate $bmp 0  0  32 24 $PAL_IRON_FRAME -seed 81 -panelSeam $true -diagSheen $true
    # (34,0) Dark iron reinforcement straps & trim 32x24
    Paint-JappaPlate $bmp 34 0  32 24 $PAL_IRON_DARK  -seed 83 -diagSheen $false
    # (68,0) Bright steel corner guards 24x20
    Paint-JappaPlate $bmp 68 0  24 20 $PAL_STEEL_BRIGHT -seed 89 -diagSheen $true
    # (94,0) Gilded brass latches 20x16
    Paint-JappaPlate $bmp 94 0  20 16 $PAL_BRASS      -seed 97 -diagSheen $true

    Save-Atlas $bmp (Join-Path $ItemTexDir "turret_briefcase_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Main gunmetal briefcase shell (centered at x=8, y=7, z=8; thin along Z, wide along X)
    [void]$els.Add((Make-Elem "case_body"     @(2.0, 2.0, 6.0)  @(14.0, 11.0, 10.0) (BoxFaces @(2.0, 2.0, 6.0)  @(14.0, 11.0, 10.0) 0 0)))
    # Vertical dark-iron structural straps
    [void]$els.Add((Make-Elem "strap_l"       @(4.0, 1.75, 5.75) @(5.5, 11.25, 10.25) (BoxFaces @(4.0, 1.75, 5.75) @(5.5, 11.25, 10.25) 34 0)))
    [void]$els.Add((Make-Elem "strap_r"       @(10.5, 1.75, 5.75) @(12.0, 11.25, 10.25) (BoxFaces @(10.5, 1.75, 5.75) @(12.0, 11.25, 10.25) 34 0)))
    # Brass clasp locks on top & front of straps
    [void]$els.Add((Make-Elem "latch_l"       @(4.25, 8.5, 5.5)  @(5.25, 10.0, 10.5) (BoxFaces @(4.25, 8.5, 5.5)  @(5.25, 10.0, 10.5) 94 0)))
    [void]$els.Add((Make-Elem "latch_r"       @(10.75, 8.5, 5.5) @(11.75, 10.0, 10.5) (BoxFaces @(10.75, 8.5, 5.5) @(11.75, 10.0, 10.5) 94 0)))
    [void]$els.Add((Make-Elem "top_clasp_l"   @(4.0, 11.0, 7.0)  @(5.5, 11.75, 9.0)  (BoxFaces @(4.0, 11.0, 7.0)  @(5.5, 11.75, 9.0)  94 0)))
    [void]$els.Add((Make-Elem "top_clasp_r"   @(10.5, 11.0, 7.0) @(12.0, 11.75, 9.0) (BoxFaces @(10.5, 11.0, 7.0) @(12.0, 11.75, 9.0) 94 0)))
    # Steel corner bumper brackets
    foreach ($cx in @(1.75, 12.75)) {
        foreach ($cy in @(1.75, 9.75)) {
            [void]$els.Add((Make-Elem "corner_${cx}_${cy}" @($cx, $cy, 5.75) @(($cx + 1.5), ($cy + 1.5), 10.25) (BoxFaces @($cx, $cy, 5.75) @(($cx + 1.5), ($cy + 1.5), 10.25) 68 0)))
        }
    }
    # Top carrying handle
    [void]$els.Add((Make-Elem "handle_l"      @(6.0, 11.0, 7.5) @(7.0, 12.5, 8.5)  (BoxFaces @(6.0, 11.0, 7.5) @(7.0, 12.5, 8.5)  34 0)))
    [void]$els.Add((Make-Elem "handle_r"      @(9.0, 11.0, 7.5) @(10.0, 12.5, 8.5) (BoxFaces @(9.0, 11.0, 7.5) @(10.0, 12.5, 8.5) 34 0)))
    [void]$els.Add((Make-Elem "handle_top"    @(6.0, 12.5, 7.25) @(10.0, 13.5, 8.75) (BoxFaces @(6.0, 12.5, 7.25) @(10.0, 13.5, 8.75) 34 0)))

    $model = [ordered]@{
        credit       = "tomyen turret_briefcase - Jappa 3D model"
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
# 5. CAVE FLARE LAUNCHER (Item — Chunky Safety-Orange Flare Pistol)
# ==============================================================================
function Build-CaveFlareLauncher {
    $bmp = New-Atlas 128 128
    # (0,0) Safety orange molded housing 36x24
    Paint-JappaPlate $bmp 0  0  36 24 $P_ORANGE_SAFE -seed 111 -diagSheen $true
    # (38,0) Gunmetal barrel & frame 32x24
    Paint-JappaPlate $bmp 38 0  32 24 $PAL_IRON_FRAME -seed 113 -diagSheen $true
    # (72,0) Dark charcoal under-shroud 28x20
    Paint-JappaPlate $bmp 72 0  28 20 $P_CHARCOAL    -seed 117 -diagSheen $false
    # (0,26) Glowing amber flare chamber (exact 7x6 px bright incandescent core!)
    Paint-GlowCore   $bmp 0  26 8  8  $PAL_AMBER_GLOW
    # (26,26) Brass shell cylinder 24x20
    Paint-JappaPlate $bmp 26 26 24 20 $PAL_BRASS     -seed 121 -diagSheen $true
    # (52,26) Dark oak ergonomic grip 24x20
    Paint-JappaPlate $bmp 52 26 24 20 $PAL_DARK_WOOD -seed 127 -woodGrain $true -diagSheen $false
    # (78,26) Hazard badge 12x12
    Paint-HazardStripe $bmp 78 26 12 12

    Save-Atlas $bmp (Join-Path $ItemTexDir "cave_flare_launcher_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Ergonomic angled dark oak grip + orange pommel cap
    [void]$els.Add((Make-Elem "grip_wood"     @(6.75, 2.0, 10.5) @(9.25, 7.5, 13.5) (BoxFaces @(6.75, 2.0, 10.5) @(9.25, 7.5, 13.5) 52 26) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(8, 7.0, 12.0) })))
    [void]$els.Add((Make-Elem "grip_pommel"   @(6.5, 1.5, 11.5)  @(9.5, 2.5, 14.5)  (BoxFaces @(6.5, 1.5, 11.5)  @(9.5, 2.5, 14.5)  0 0)))
    # Trigger guard & hammer
    [void]$els.Add((Make-Elem "tguard_bot"    @(7.25, 4.5, 7.5)  @(8.75, 5.5, 11.0) (BoxFaces @(7.25, 4.5, 7.5)  @(8.75, 5.5, 11.0) 38 0)))
    [void]$els.Add((Make-Elem "tguard_front"  @(7.25, 5.5, 7.5)  @(8.75, 7.0, 8.5)  (BoxFaces @(7.25, 5.5, 7.5)  @(8.75, 7.0, 8.5)  38 0)))
    [void]$els.Add((Make-Elem "hammer"        @(7.5, 10.0, 12.0) @(8.5, 12.5, 13.5) (BoxFaces @(7.5, 10.0, 12.0) @(8.5, 12.5, 13.5) 38 0) -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(8, 10.0, 12.5) })))

    # Rear safety-orange frame + revolving brass drum cylinder
    [void]$els.Add((Make-Elem "frame_rear"    @(6.0, 7.0, 10.5) @(10.0, 11.5, 13.0) (BoxFaces @(6.0, 7.0, 10.5) @(10.0, 11.5, 13.0) 0 0)))
    [void]$els.Add((Make-Elem "frame_top"     @(6.5, 11.0, 2.5) @(9.5, 12.0, 12.5)  (BoxFaces @(6.5, 11.0, 2.5) @(9.5, 12.0, 12.5)  38 0)))
    [void]$els.Add((Make-Elem "front_sight"   @(7.5, 12.0, 2.5) @(8.5, 13.0, 3.5)   (BoxFaces @(7.5, 12.0, 2.5) @(8.5, 13.0, 3.5)   0 0)))
    [void]$els.Add((Make-Elem "cyl_core"      @(5.75, 7.0, 7.5) @(10.25, 11.0, 10.5) (BoxFaces @(5.75, 7.0, 7.5) @(10.25, 11.0, 10.5) 26 26)))
    [void]$els.Add((Make-Elem "cyl_45"        @(5.75, 7.0, 7.5) @(10.25, 11.0, 10.5) (BoxFaces @(5.75, 7.0, 7.5) @(10.25, 11.0, 10.5) 26 26) -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(8, 9.0, 9.0) }) -inflate (-0.015)))

    # Glowing amber flare chamber + safety-orange shroud & under-lug
    [void]$els.Add((Make-Elem "flare_glow"    @(6.25, 7.5, 4.5) @(9.75, 10.5, 7.5)  (BoxFaces @(6.25, 7.5, 4.5) @(9.75, 10.5, 7.5)  0 26) -light 15))
    [void]$els.Add((Make-Elem "shroud_front"  @(5.75, 6.5, 2.0) @(10.25, 11.5, 4.5) (BoxFaces @(5.75, 6.5, 2.0) @(10.25, 11.5, 4.5) 0 0)))
    [void]$els.Add((Make-Elem "hazard_l"      @(5.5, 7.5, 2.5)  @(5.75, 9.5, 4.0)   (BoxFaces @(5.5, 7.5, 2.5)  @(5.75, 9.5, 4.0)   78 26)))
    [void]$els.Add((Make-Elem "hazard_r"      @(10.25, 7.5, 2.5) @(10.5, 9.5, 4.0)  (BoxFaces @(10.25, 7.5, 2.5) @(10.5, 9.5, 4.0)  78 26)))
    [void]$els.Add((Make-Elem "under_lug"     @(6.5, 5.5, 2.0)  @(9.5, 7.0, 7.5)    (BoxFaces @(6.5, 5.5, 2.0)  @(9.5, 7.0, 7.5)    0 0)))

    # Chunky flared octagonal gunmetal barrel muzzle (-Z)
    [void]$els.Add((Make-Elem "muzzle_top"    @(6.0, 10.5, 0.0) @(10.0, 11.5, 2.5)  (BoxFaces @(6.0, 10.5, 0.0) @(10.0, 11.5, 2.5)  38 0)))
    [void]$els.Add((Make-Elem "muzzle_bot"    @(6.0, 6.5, 0.0)  @(10.0, 7.5, 2.5)   (BoxFaces @(6.0, 6.5, 0.0)  @(10.0, 7.5, 2.5)   38 0)))
    [void]$els.Add((Make-Elem "muzzle_l"      @(6.0, 7.5, 0.0)  @(7.0, 10.5, 2.5)   (BoxFaces @(6.0, 7.5, 0.0)  @(7.0, 10.5, 2.5)   38 0)))
    [void]$els.Add((Make-Elem "muzzle_r"      @(9.0, 7.5, 0.0)  @(10.0, 10.5, 2.5)  (BoxFaces @(9.0, 7.5, 0.0)  @(10.0, 10.5, 2.5)  38 0)))

    $model = [ordered]@{
        credit       = "tomyen cave_flare_launcher - Jappa 3D model"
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
# 7. POCKET VAULT RELAY (Item — Slate & Brass Transceiver w/ Floating Emerald Holo)
# ==============================================================================
function Build-PocketVaultRelay {
    $bmp = New-Atlas 128 128
    # (0,0) Rugged slate casing 32x24
    Paint-JappaPlate $bmp 0  0  32 24 $PAL_SLATE_ARMOR -seed 171 -diagSheen $false
    # (34,0) Gilded brass bumper frame 32x24
    Paint-JappaPlate $bmp 34 0  32 24 $PAL_BRASS       -seed 173 -diagSheen $true
    # (68,0) Recessed dark-teal LCD screen 16x12
    Paint-Screen     $bmp 68 0  16 12 -bgDark "#0f1f24" -bgMid "#1a3b42" -sheen "#2c6169" -glowMid "#36d9a8" -glowHi "#a3ffe3" -scanlines $true
    # (86,0) Tactile keypad face (12x10 px = 6.0x5.0 voxels!)
    Paint-JappaPlate $bmp 86 0  12 10 $PAL_IRON_DARK   -seed 177 -diagSheen $false
    $kBtn = HexColor "#8192b0"; $kGrn = HexColor "#45e67a"; $kRed = HexColor "#f24444"
    for ($ky = 2; $ky -le 8; $ky += 2) {
        for ($kx = 2; $kx -le 9; $kx += 2) { Set-Px $bmp (86 + $kx) $ky $kBtn }
    }
    Set-Px $bmp 94 1 $kGrn; Set-Px $bmp 96 1 $kRed
    # (0,26) Glowing cyan antenna tip 16x16
    Paint-GlowCore   $bmp 0  26 16 16 $PAL_CYAN_GLOW
    # (18,26) Glowing emerald hologram cube (exact 6x6 px with crisp wireframe rim!)
    Paint-GlowCore   $bmp 18 26 6  6  $PAL_EMERALD_GLOW
    $eHi = HexColor "#d4ffe0"
    for ($i = 0; $i -lt 6; $i++) {
        Set-Px $bmp (18 + $i) 26 $eHi; Set-Px $bmp (18 + $i) 31 $eHi
        Set-Px $bmp 18 (26 + $i) $eHi; Set-Px $bmp 23 (26 + $i) $eHi
    }
    # (40,26) Dark iron holo emitter dish 20x20
    Paint-JappaPlate $bmp 40 26 20 20 $PAL_IRON_FRAME -seed 181 -diagSheen $true

    Save-Atlas $bmp (Join-Path $ItemTexDir "pocket_vault_relay_atlas.png")

    $els = New-Object System.Collections.ArrayList
    # Main rugged handheld slate transceiver body (tilted gently or flat handheld tablet)
    [void]$els.Add((Make-Elem "body_slate"    @(4.5, 4.0, 4.5)  @(11.5, 6.5, 13.5) (BoxFaces @(4.5, 4.0, 4.5)  @(11.5, 6.5, 13.5) 0 0)))
    # Brass protective rails on left/right/bottom
    [void]$els.Add((Make-Elem "brass_rail_l"  @(4.0, 4.5, 5.0)  @(4.5, 7.0, 12.5)  (BoxFaces @(4.0, 4.5, 5.0)  @(4.5, 7.0, 12.5)  34 0)))
    [void]$els.Add((Make-Elem "brass_rail_r"  @(11.5, 4.5, 5.0) @(12.0, 7.0, 12.5) (BoxFaces @(11.5, 4.5, 5.0) @(12.0, 7.0, 12.5) 34 0)))
    [void]$els.Add((Make-Elem "brass_top"     @(4.5, 6.0, 4.0)  @(11.5, 7.0, 5.0)  (BoxFaces @(4.5, 6.0, 4.0)  @(11.5, 7.0, 5.0)  34 0)))
    [void]$els.Add((Make-Elem "brass_bot"     @(4.5, 4.0, 13.0) @(11.5, 6.5, 14.0) (BoxFaces @(4.5, 4.0, 13.0) @(11.5, 6.5, 14.0) 34 0)))

    # Recessed LCD Screen & Tactile Keypad Panel on top face
    [void]$els.Add((Make-Elem "lcd_screen"    @(5.5, 6.5, 5.5)  @(10.5, 7.0, 8.0)  (BoxFaces @(5.5, 6.5, 5.5)  @(10.5, 7.0, 8.0)  0 0 68 0) -light 10))
    [void]$els.Add((Make-Elem "keypad"        @(5.0, 6.5, 8.5)  @(11.0, 7.0, 13.5) (BoxFaces @(5.0, 6.5, 8.5)  @(11.0, 7.0, 13.5) 0 0 86 0)))

    # Glowing Cyan Antenna on top-left corner (-Z, -X)
    [void]$els.Add((Make-Elem "ant_base"      @(4.5, 6.0, 2.5)  @(6.0, 7.5, 4.5)   (BoxFaces @(4.5, 6.0, 2.5)  @(6.0, 7.5, 4.5)   40 26)))
    [void]$els.Add((Make-Elem "ant_glow"      @(4.75, 7.0, 1.5) @(5.75, 10.5, 2.5) (BoxFaces @(4.75, 7.0, 1.5) @(5.75, 10.5, 2.5) 0 26) -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(5.25, 7.0, 2.0) }) -light 14))

    # Hologram Emitter Dish on top-right corner (-Z, +X) + Floating Emerald Hologram Cube!
    [void]$els.Add((Make-Elem "holo_dish"     @(8.5, 6.0, 1.5)  @(12.5, 7.0, 4.5)  (BoxFaces @(8.5, 6.0, 1.5)  @(12.5, 7.0, 4.5)  40 26)))
    [void]$els.Add((Make-Elem "holo_lens"     @(9.5, 7.0, 2.0)  @(11.5, 7.5, 4.0)  (BoxFaces @(9.5, 7.0, 2.0)  @(11.5, 7.5, 4.0)  0 26) -light 14))
    [void]$els.Add((Make-Elem "holo_cube"     @(9.0, 8.5, 1.5)  @(12.0, 11.5, 4.5) (BoxFaces @(9.0, 8.5, 1.5)  @(12.0, 11.5, 4.5) 18 26) -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(10.5, 10.0, 3.0) }) -light 15))
    [void]$els.Add((Make-Elem "holo_inner"    @(9.75, 9.25, 2.25) @(11.25, 10.75, 3.75) (BoxFaces @(9.75, 9.25, 2.25) @(11.25, 10.75, 3.75) 0 26) -light 15))

    $model = [ordered]@{
        credit       = "tomyen pocket_vault_relay - Jappa 3D model"
        texture_size = @(128, 128)
        textures     = [ordered]@{ "0" = "tomyen:item/pocket_vault_relay_atlas"; particle = "tomyen:item/pocket_vault_relay_atlas" }
        display      = [ordered]@{
            thirdperson_righthand = [ordered]@{ rotation = @(45, 0, 0); translation = @(0, 2.0, 0); scale = @(0.65, 0.65, 0.65) }
            thirdperson_lefthand  = [ordered]@{ rotation = @(45, 0, 0); translation = @(0, 2.0, 0); scale = @(0.65, 0.65, 0.65) }
            firstperson_righthand = [ordered]@{ rotation = @(35, -18, 0); translation = @(1.5, 3.0, 0.5); scale = @(0.68, 0.68, 0.68) }
            firstperson_lefthand  = [ordered]@{ rotation = @(35, -18, 0); translation = @(1.5, 3.0, 0.5); scale = @(0.68, 0.68, 0.68) }
            gui                   = [ordered]@{ rotation = @(36, 40, 0); translation = @(0, 1.0, 0); scale = @(0.92, 0.92, 0.92) }
            ground                = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.0, 0); scale = @(0.50, 0.50, 0.50) }
            fixed                 = [ordered]@{ rotation = @(90, 0, 0); translation = @(0, 0, -1.0); scale = @(0.85, 0.85, 0.85) }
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
