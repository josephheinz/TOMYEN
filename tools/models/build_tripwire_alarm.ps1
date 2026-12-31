# ==============================================================================
# Build script for TOMYEN block family: tripwire_alarm (tripwire_alarm, tripwire_alarm_ringing)
# Note: image-generator hit HTTP 429 quota on tripwire_alarm concept; built directly
# to Mojang Jappa / Create-mod quality matching TripwireAlarmBlock.java (3..13, 0..13).
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa hue-shifted palettes
$P_CAST_IRON   = @("#1f2229", "#2e333d", "#424957", "#5a6375", "#768196")
$P_STEEL_BOX   = @("#2c313b", "#404754", "#576173", "#727d91", "#929eb5")
$P_BRASS_BELL  = @("#614012", "#8f621e", "#c28f30", "#e6ba4c", "#ffe28a")
$P_BRONZE_RIM  = @("#452b0d", "#664115", "#8a5c22", "#b07c33", "#cfa04d")
$P_COPPER      = @("#57291c", "#823f2a", "#ad5a3d", "#d17c56", "#eba37a")
$P_OAK_BASE    = @("#3d2715", "#593b21", "#7a5330", "#9c6e44", "#bd8f60")
$P_BEACON_ON   = @("#7a1010", "#c42018", "#f54922", "#ff9d47", "#fff0a8")
$P_BEACON_OFF  = @("#2e1114", "#471a1d", "#632629", "#823739", "#a34f50")

function Paint-AlarmAtlas([bool]$ringing, [string]$outPath) {
    $bmp = New-Atlas 128 128

    # Region 1 (0,0 32x32): Cast-iron post, bracket, clapper & mounting frame
    Paint-JappaPlate $bmp 0 0 32 32 $P_CAST_IRON -seed 11 -rivets $true -softBevel $true

    # Region 2 (32,0 32x32): Weathered dark oak plinth base with subtle wood grain
    Paint-JappaPlate $bmp 32 0 32 32 $P_OAK_BASE -seed 22 -woodGrain $true -softBevel $true -diagSheen $false

    # Region 3 (64,0 32x32): Silky warm golden brass bell body (clean horizontal lathe sheen, NO polka dots!)
    Paint-JappaPlate $bmp 64 0 32 32 $P_BRASS_BELL -seed 33 -verdigris $false -softBevel $false -diagSheen $true
    # Crisp horizontal cast-bronze lathe rings for authentic bell craftsmanship
    for ($i = 0; $i -lt 32; $i++) {
        Set-Px $bmp (64 + $i) 3 (HexColor $P_BRONZE_RIM[1])
        Set-Px $bmp (64 + $i) 4 (HexColor $P_BRASS_BELL[4])
        Set-Px $bmp (64 + $i) 10 (HexColor $P_BRONZE_RIM[2])
        Set-Px $bmp (64 + $i) 11 (HexColor $P_BRASS_BELL[4])
    }

    # Region 4 (96,0 32x16): Heavy cast-bronze bell lip & trim
    Paint-JappaPlate $bmp 96 0 32 16 $P_BRONZE_RIM -seed 44 -softBevel $true

    # Region 5 (96,16 32x16): Riveted steel junction box housing
    Paint-JappaPlate $bmp 96 16 32 16 $P_STEEL_BOX -seed 55 -rivets $true -panelSeam $true -softBevel $true

    # Region 6 (0,32 16x16): Coiled copper spring & wire conduit
    Paint-JappaPlate $bmp 0 32 16 16 $P_COPPER -seed 66 -softBevel $true
    for ($j = 1; $j -lt 15; $j += 3) {
        for ($i = 0; $i -lt 16; $i++) {
            Set-Px $bmp $i (32 + $j) (HexColor $P_COPPER[0])
            Set-Px $bmp $i (32 + $j + 1) (HexColor $P_COPPER[4])
        }
    }

    # Region 7 (16,32 16x16): Warning beacon glass dome (dim ruby vs blazing red-amber!)
    $bPal = if ($ringing) { $P_BEACON_ON } else { $P_BEACON_OFF }
    Paint-GlowCore $bmp 16 32 16 16 $bPal
    if ($ringing) {
        Set-Px $bmp 23 39 (HexColor "#ffffff")
        Set-Px $bmp 24 39 (HexColor "#fff6c2")
    }

    # Region 8 (32,32 16x4): Front diagnostic meter strip on electronics box
    Paint-JappaPlate $bmp 32 32 16 4 $P_CAST_IRON -seed 77 -softBevel $false
    # Recessed gauge bar
    for ($i = 2; $i -le 13; $i++) {
        $col = if ($ringing) {
            if ($i -le 9) { "#f54922" } else { "#ffba42" }
        } else {
            if ($i -le 3) { "#2d6e45" } else { "#1a242b" }
        }
        Set-Px $bmp (32 + $i) 33 (HexColor $col)
        Set-Px $bmp (32 + $i) 34 (HexColor $col)
    }

    # Region 9 (48,32 16x16): Hollow shadowed bell underside (for lip down face)
    $dkCols = @($P_BRONZE_RIM | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt 16; $j++) {
        for ($i = 0; $i -lt 16; $i++) {
            $cx = 7.5; $cy = 7.5
            $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy))
            $c = if ($d -lt 4.5) { HexColor "#1c130a" } elseif ($d -lt 6.2) { $dkCols[0] } else { $dkCols[2] }
            Set-Px $bmp (48 + $i) (32 + $j) $c
        }
    }

    # Region 10 (64,32 16x16): Brass bolts / collar fill
    Paint-JappaPlate $bmp 64 32 16 16 $P_BRASS_BELL -seed 88 -softBevel $true

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Build-AlarmModel([bool]$ringing, [string]$texName, [string]$outJson) {
    $elems = New-Object System.Collections.ArrayList
    $beaconLight = if ($ringing) { 15 } else { 0 }

    function Add-Box {
        param(
            [string]$name,
            [double[]]$from,
            [double[]]$to,
            [int]$ox, [int]$oy,
            $rot = $null,
            [int]$light = 0,
            [double]$inflate = 0.0,
            [int]$oxUp = -1, [int]$oyUp = -1,
            [int]$oxDown = -1, [int]$oyDown = -1,
            [int]$oxN = -1, [int]$oyN = -1
        )
        $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
        $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
        $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
        $uOx = if ($oxUp -ge 0) { $oxUp } else { $ox }
        $uOy = if ($oyUp -ge 0) { $oyUp } else { $oy }
        $dOx = if ($oxDown -ge 0) { $oxDown } else { $ox }
        $dOy = if ($oyDown -ge 0) { $oyDown } else { $oy }
        $nOx = if ($oxN -ge 0) { $oxN } else { $ox }
        $nOy = if ($oyN -ge 0) { $oyN } else { $oy }

        $faces = [ordered]@{
            north = FaceObj (Make-UV $nOx $nOy $dx $dy)
            south = FaceObj (Make-UV $ox  $oy  $dx $dy)
            east  = FaceObj (Make-UV $ox  $oy  $dz $dy)
            west  = FaceObj (Make-UV $ox  $oy  $dz $dy)
            up    = FaceObj (Make-UV $uOx $uOy $dx $dz)
            down  = FaceObj (Make-UV $dOx $dOy $dx $dz)
        }
        [void]$elems.Add((Make-Elem $name $from $to $faces -rot $rot -light $light -inflate $inflate))
    }

    # --- 1. Cast-Iron & Weathered Oak Base Plate (x/z = 3..13, y=0..1.5) ---
    Add-Box "base_iron_skirt" @(3, 0, 3)     @(13, 0.5, 13)   0 0
    Add-Box "base_oak_deck"   @(3.5, 0.5, 3.5) @(12.5, 1.5, 12.5) 32 0
    # 4 corner cast-iron anchor brackets + brass bolts
    Add-Box "corner_nw" @(3, 0.5, 3)     @(4.5, 1.5, 4.5)   0 0 -inflate (-0.008)
    Add-Box "corner_ne" @(11.5, 0.5, 3)  @(13, 1.5, 4.5)    0 0 -inflate (-0.008)
    Add-Box "corner_sw" @(3, 0.5, 11.5)  @(4.5, 1.5, 13)    0 0 -inflate (-0.008)
    Add-Box "corner_se" @(11.5, 0.5, 11.5) @(13, 1.5, 13)   0 0 -inflate (-0.008)
    Add-Box "bolt_nw" @(3.5, 1.5, 3.5)   @(4, 2, 4)         64 32
    Add-Box "bolt_ne" @(12, 1.5, 3.5)    @(12.5, 2, 4)      64 32
    Add-Box "bolt_sw" @(3.5, 1.5, 12)    @(4, 2, 12.5)      64 32
    Add-Box "bolt_se" @(12, 1.5, 12)     @(12.5, 2, 12.5)   64 32

    # --- 2. Rugged Cast-Iron Support Post & Bracket Arm (rear +Z side) ---
    Add-Box "post_flange" @(6.5, 1.5, 10.5) @(9.5, 2.5, 13)  0 0
    Add-Box "post_shaft"  @(7, 2.5, 11)     @(9, 12, 12.5)   0 0
    # Brass collar bands around the post (clear of arm_beam!)
    Add-Box "post_band_lo" @(6.5, 5.5, 10.5) @(9.5, 6, 13)   64 32 -inflate (-0.008)
    Add-Box "post_band_hi" @(6.5, 10, 10.5)  @(9.5, 10.5, 13) 64 32 -inflate (-0.008)
    # 45-deg cast-iron gusset brace under overhanging arm
    Add-Box "gusset_brace" @(7.5, 8.5, 10) @(8.5, 11.5, 11) 0 0 -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(8, 11, 11) }) -inflate (-0.008)
    # Horizontal overhanging bracket arm & finial
    Add-Box "arm_beam"    @(7, 11.5, 6.5) @(9, 12.5, 12.5)  0 0
    Add-Box "arm_finial"  @(7, 12.5, 10.5) @(9, 13, 12.5)   64 32 -inflate (-0.008)
    Add-Box "arm_cap_n"   @(6.5, 11, 6.5) @(9.5, 12, 9)     0 0 -inflate (-0.008)
    Add-Box "hanger_collar" @(7, 10.5, 7) @(9, 11, 9)       64 32 -inflate (-0.008)

    # --- 3. TRUE Smooth Octagonal Flared Brass Alarm Bell (4 crossed slender slabs per tier!) ---
    function Add-OctTier([string]$tag, [double]$y0, [double]$y1, [double]$halfW, [double]$halfD, [int]$ox, [int]$oy, [int]$oxDown = -1, [int]$oyDown = -1) {
        $dOff = if ($oxDown -ge 0) { $oxDown } else { $ox }
        $dOyy = if ($oyDown -ge 0) { $oyDown } else { $oy }
        $ym = ($y0 + $y1) / 2.0
        Add-Box "${tag}_0"   @((8 - $halfW), $y0, (8 - $halfD)) @((8 + $halfW), $y1, (8 + $halfD)) $ox $oy -oxDown $dOff -oyDown $dOyy -inflate (-0.006)
        Add-Box "${tag}_90"  @((8 - $halfD), $y0, (8 - $halfW)) @((8 + $halfD), $y1, (8 + $halfW)) $ox $oy -oxDown $dOff -oyDown $dOyy -inflate (-0.012)
        Add-Box "${tag}_p45" @((8 - $halfW), $y0, (8 - $halfD)) @((8 + $halfW), $y1, (8 + $halfD)) $ox $oy -oxDown $dOff -oyDown $dOyy -rot ([ordered]@{ angle = 45;  axis = "y"; origin = @(8, $ym, 8) }) -inflate (-0.018)
        Add-Box "${tag}_n45" @((8 - $halfW), $y0, (8 - $halfD)) @((8 + $halfW), $y1, (8 + $halfD)) $ox $oy -oxDown $dOff -oyDown $dOyy -rot ([ordered]@{ angle = -45; axis = "y"; origin = @(8, $ym, 8) }) -inflate (-0.024)
    }
    Add-Box "bell_bail" @(7.5, 10, 7.5) @(8.5, 10.5, 8.5) 0 0
    # Tier 1: Crown cap (D=2.5, W=1.0 -> clean rounded dome)
    Add-OctTier "bell_cap" 9.5 10.5 0.5 1.0 64 0
    # Tier 2: Shoulder (D=4.0, W=1.5)
    Add-OctTier "bell_sh"  8.5 9.5  0.75 2.0 64 0
    # Tier 3: Waist body (D=5.0, W=2.0, tall golden body!)
    Add-OctTier "bell_wa"  6.5 8.5  1.0 2.5 64 0
    # Tier 4: Flared cast-bronze lip rim (D=6.0, W=2.5) with hollow shadowed underside
    Add-OctTier "bell_lip" 5.5 6.5  1.25 3.0 96 0 -oxDown 48 -oyDown 32

    # --- 4. Hanging Clapper & Mechanical Striker Hammer ---
    $clapRot = if ($ringing) { [ordered]@{ angle = 22.5; axis = "z"; origin = @(8, 6.5, 8) } } else { $null }
    Add-Box "clapper_rod"  @(7.5, 4.5, 7.5) @(8.5, 6, 8.5)   0 0 -rot $clapRot -inflate (-0.008)
    Add-Box "clapper_ball" @(7, 3.5, 7)     @(9, 4.5, 9)     0 0 -rot $clapRot -inflate (-0.008)

    # Side striker hammer arm mounted on West side of deck (swings in to hit bell when ringing!)
    Add-Box "striker_mount" @(3.5, 1.5, 7.5) @(5, 2.5, 8.5) 0 0
    $stkRot = if ($ringing) { [ordered]@{ angle = -22.5; axis = "z"; origin = @(4.25, 2.5, 8) } } else { [ordered]@{ angle = 22.5; axis = "z"; origin = @(4.25, 2.5, 8) } }
    Add-Box "striker_arm"  @(4, 2.5, 7.5) @(4.5, 6.5, 8.5)  0 0 -rot $stkRot -inflate (-0.008)
    Add-Box "striker_head" @(3.5, 6, 7.5) @(5, 7, 8.5)      64 32 -rot $stkRot -inflate (-0.008)

    # --- 5. Front Scrap-Electronics Junction Box, Copper Spring & Red Warning Beacon ---
    Add-Box "jbox_body" @(4, 1.5, 3.5) @(12, 3.5, 6.5) 96 16
    # Front diagnostic meter strip (flush inset panel face on North -Z)
    Add-Box "jbox_meter" @(5, 2, 3) @(11, 3, 3.5) 96 16 -oxN 32 -oyN 32
    # Copper wire conduit leading along deck from jbox to post
    Add-Box "wire_conduit" @(6, 1.5, 6.5) @(6.5, 2, 11) 0 32
    Add-Box "wire_elbow"   @(6, 1.5, 10.5) @(7.5, 2, 11) 0 32 -inflate (-0.008)

    # Brass toggle switch lever on front-left side
    $swRot = if ($ringing) { [ordered]@{ angle = 22.5; axis = "x"; origin = @(4.5, 2.5, 3.5) } } else { [ordered]@{ angle = -22.5; axis = "x"; origin = @(4.5, 2.5, 3.5) } }
    Add-Box "switch_lever" @(4, 2.5, 3) @(4.5, 3.5, 3.5) 64 32 -rot $swRot -inflate (-0.008)

    # Coiled copper spring on top-right of electronics box (clear of bell lip!)
    Add-Box "spring_base" @(10, 3.5, 3.5) @(11.5, 4, 5)    0 0
    Add-Box "spring_c1"   @(10, 4, 3.5)   @(11.5, 4.5, 5)  0 32 -inflate (-0.008)
    Add-Box "spring_c2"   @(10, 4.5, 3.5) @(11.5, 5, 5)    0 32 -rot ([ordered]@{ angle = 22.5; axis = "y"; origin = @(10.75, 4.75, 4.25) }) -inflate (-0.008)
    Add-Box "spring_cap"  @(10, 5, 3.5)   @(11.5, 5.5, 5)  64 32 -inflate (-0.008)

    # Caged glowing red warning beacon lamp on top-left of electronics box
    Add-Box "beacon_socket" @(4.5, 3.5, 3.5) @(7.5, 4, 6.5) 64 32 -inflate (-0.008)
    Add-Box "beacon_core"   @(5, 4, 4)       @(7, 5.5, 6)   16 32 -light $beaconLight
    Add-Box "beacon_cap"    @(4.5, 5.5, 3.5) @(7.5, 6, 6.5) 0 0 -inflate (-0.008)
    Add-Box "beacon_finial" @(5.5, 6, 4.5)   @(6.5, 6.5, 5.5) 64 32
    # 4 slender brass cage corner bars protecting the beacon glass
    Add-Box "cage_nw" @(4.5, 4, 3.5) @(5, 5.5, 4)   64 32 -inflate (-0.008)
    Add-Box "cage_ne" @(7, 4, 3.5)   @(7.5, 5.5, 4) 64 32 -inflate (-0.008)
    Add-Box "cage_sw" @(4.5, 4, 6)   @(5, 5.5, 6.5) 64 32 -inflate (-0.008)
    Add-Box "cage_se" @(7, 4, 6)     @(7.5, 5.5, 6.5) 64 32 -inflate (-0.008)

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 0, 0); scale = @(0.625, 0.625, 0.625) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.4, 0.4, 0.4) }
        fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 0, 0); scale = @(0.5, 0.5, 0.5) }
        thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.45, 0.45, 0.45) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 2, 0); scale = @(0.45, 0.45, 0.45) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 2, 0); scale = @(0.45, 0.45, 0.45) }
    }

    $model = [ordered]@{
        parent = "minecraft:block/block"
        ambientocclusion = $false
        textures = [ordered]@{
            "0" = "tomyen:block/$texName"
            particle = "tomyen:block/$texName"
        }
        display = $display
        elements = $elems.ToArray()
    }

    $label = if ($ringing) { "tripwire_alarm_ringing" } else { "tripwire_alarm" }
    Audit-Model $model $label
    $json = $model | ConvertTo-Json -Depth 10
    [System.IO.File]::WriteAllText($outJson, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outJson ($($elems.Count) cubes)"
}

Paint-AlarmAtlas $false (Join-Path $TexOutDir "tripwire_alarm_atlas.png")
Paint-AlarmAtlas $true  (Join-Path $TexOutDir "tripwire_alarm_ringing_atlas.png")

Build-AlarmModel $false "tripwire_alarm_atlas"         (Join-Path $ModOutDir "tripwire_alarm.json")
Build-AlarmModel $true  "tripwire_alarm_ringing_atlas" (Join-Path $ModOutDir "tripwire_alarm_ringing.json")
