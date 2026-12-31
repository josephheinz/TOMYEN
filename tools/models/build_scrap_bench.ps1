# ==============================================================================
# Build script for TOMYEN block family: scrap_bench
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa hue-shifted palettes
$P_OAK      = @("#3d2715", "#5c3d22", "#7d5632", "#a17347", "#c49460")
$P_OAK_DARK = @("#2b1b0f", "#452c18", "#614025", "#805736", "#a1734b")
$P_STEEL    = @("#333842", "#4b5261", "#667082", "#8490a6", "#a6b2c7")
$P_ANVIL    = @("#23262e", "#353a45", "#4c5361", "#677082", "#8791a3")
$P_VISE     = @("#1f3042", "#2f4963", "#42668a", "#5c85ad", "#82a8cc")
$P_COPPER   = @("#5e2c1c", "#8c442b", "#ba613f", "#de855d", "#f5ac82")
$P_BRASS    = @("#5e4214", "#8c6622", "#ba8e34", "#deb54e", "#fae08c")
$P_RUST     = @("#3d241d", "#5c362a", "#7d4a3a", "#9e634e", "#bf8067")
$P_CRIMSON  = @("#4d171c", "#782329", "#a63438", "#cf524e", "#eb8273")

function Paint-PlankTop($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 11) {
    $cols = @($P_OAK | ForEach-Object { HexColor $_ })
    $seam = HexColor "#362213"
    $scar = HexColor "#472f1c"
    for ($j = 0; $j -lt $rh; $j++) {
        $plankRow = [int][Math]::Floor($j / 6)
        $ly = $j % 6
        for ($i = 0; $i -lt $rw; $i++) {
            if ($ly -eq 5) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $seam
            } else {
                $grain = (SmoothHash ([int]($i / 3)) $j ($seed + $plankRow * 7)) - 0.5
                $tone = 2.0 + (Hash2D 0 $plankRow $seed - 0.5) * 0.9 + $grain * 1.4
                if ($ly -eq 0) { $tone += 0.4 }
                if ($ly -eq 4) { $tone -= 0.4 }
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $tone 0 4))]
            }
        }
    }
    # Subtle workshop scuff/saw marks in center
    if ($rw -ge 20 -and $rh -ge 20) {
        for ($k = 0; $k -lt 4; $k++) {
            Set-Px $bmp ($rx + 10 + $k) ($ry + 11 + [int]($k / 2)) $scar
            Set-Px $bmp ($rx + 16 + $k) ($ry + 16) $scar
        }
    }
}

function Paint-RivetedSteel($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 21, [bool]$rustEdges = $false) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_STEEL -seed $seed -softBevel $true -diagSheen $false
    $rust = HexColor "#874a35"
    if ($rustEdges -and $rw -ge 6 -and $rh -ge 4) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ((Hash2D $i 0 ($seed + 5)) -gt 0.86) { Set-Px $bmp ($rx + $i) ($ry + $rh - 1) $rust }
        }
    }
}

function Paint-PegboardFront($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_STEEL -seed 31 -softBevel $true -diagSheen $false
    $hole = HexColor "#22262e"
    $hi   = HexColor "#9ca8bd"
    for ($j = 2; $j -lt ($rh - 1); $j += 2) {
        for ($i = 2; $i -lt ($rw - 2); $i += 3) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $hole
        }
    }
    # Subtle metallic highlight along upper rim
    for ($i = 1; $i -lt ($rw - 1); $i++) { Set-Px $bmp ($rx + $i) ($ry + 1) $hi }
}

function Paint-CopperGusset($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 41) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_COPPER -seed $seed -rivets $true -verdigris $true -softBevel $true -diagSheen $false
}

function Paint-ScrapBenchAtlas([string]$outPath) {
    $bmp = New-Atlas 128 128

    # Row 0 (y=0..34): Tabletop oak plank core + steel rim bars + copper corner gussets
    Paint-PlankTop $bmp 0 0 32 32 11                        # [0,0, 32x32] oak tabletop top/bottom (16x16)
    Paint-RivetedSteel $bmp 34 0 32 6 21 $true              # [34,0, 32x6] steel perimeter rim (16x3)
    Paint-CopperGusset $bmp 68 0 12 12 41                   # [68,0, 12x12] copper corner gussets (6x6)
    Paint-JappaPlate $bmp 82 0 18 18 $P_OAK_DARK -seed 12 -woodGrain $true -softBevel $true # [82,0, 18x18] dark oak legs/rails/braces
    Paint-JappaPlate $bmp 102 0 24 24 $P_OAK -seed 13 -woodGrain $true -softBevel $true     # [102,0, 24x24] oak shelf slats & crate sides

    # Row 1 (y=36..58): Timber leg shaft (4x21), iron corner feet, drawer front, apron rails
    Paint-JappaPlate $bmp 0 36 8 22 $P_OAK_DARK -seed 14 -woodGrain $true -aoTop $true -aoBottom $true # [0,36, 8x22] leg (2x10.5 -> 4x21)
    Paint-RivetedSteel $bmp 10 36 12 12 22 $true            # [10,36, 12x12] iron leg boot brackets
    Paint-RivetedSteel $bmp 24 36 28 8 23 $false            # [24,36, 28x8] side apron & crate iron frame
    Paint-JappaPlate $bmp 54 36 20 8 $P_OAK -seed 15 -woodGrain $true -softBevel $true # [54,36, 20x8] drawer face (9x2 -> 18x4)
    Paint-JappaPlate $bmp 76 36 12 12 $P_BRASS -seed 45 -softBevel $true # [76,36, 12x12] brass drawer handle & gears
    Paint-PegboardFront $bmp 90 36 32 10                    # [90,36, 32x10] rear pegboard backstop (16x4 -> 32x8)

    # Row 2 (y=60..80): Shelf slats, crate interior, cast-iron bench vise, anvil, tools
    Paint-JappaPlate $bmp 0 60 28 6 $P_OAK -seed 16 -woodGrain $true -softBevel $true # [0,60, 28x6] shelf slats (13x2 -> 26x4)
    Paint-JappaPlate $bmp 30 60 18 14 $P_OAK_DARK -seed 17 -woodGrain $true -aoBottom $true # [30,60, 18x14] salvage crate wood (8x3.5 -> 16x7)
    Paint-JappaPlate $bmp 50 60 16 12 $P_VISE -seed 51 -softBevel $true -rivets $true # [50,60, 16x12] blue-grey cast-iron vise
    Paint-JappaPlate $bmp 68 60 14 14 $P_ANVIL -seed 52 -softBevel $true -diagSheen $true # [68,60, 14x14] dark steel anvil & vise jaws
    Paint-JappaPlate $bmp 84 60 14 10 $P_RUST -seed 53 -softBevel $true # [84,60, 14x10] rusty scrap & wrench
    Paint-JappaPlate $bmp 100 60 12 12 $P_CRIMSON -seed 54 -softBevel $true # [100,60, 12x12] pliers grip / red tool accent

    # Row 3 (y=82..100): Steel shiny tools, brass gear, copper scrap plate
    Paint-JappaPlate $bmp 0 82 14 14 $P_STEEL -seed 61 -softBevel $true -diagSheen $true # [0,82, 14x14] steel scrap tray, screw & tool heads
    Paint-JappaPlate $bmp 16 82 10 10 $P_BRASS -seed 62 -softBevel $true # [16,82, 10x10] brass gear inside crate & screwdriver handle
    Paint-JappaPlate $bmp 28 82 10 10 $P_COPPER -seed 63 -softBevel $true # [28,82, 10x10] copper scrap plate inside crate

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Build-ScrapBenchModel([string]$outJson) {
    $elems = New-Object System.Collections.ArrayList

    function Add-Box($name, [double[]]$f, [double[]]$t, [int]$px, [int]$py, $rot = $null, [double]$inflate = 0.0) {
        $dx = [int][Math]::Round(($t[0] - $f[0]) * 2)
        $dy = [int][Math]::Round(($t[1] - $f[1]) * 2)
        $dz = [int][Math]::Round(($t[2] - $f[2]) * 2)
        $faces = [ordered]@{
            north = FaceObj (Make-UV $px $py $dx $dy)
            south = FaceObj (Make-UV $px $py $dx $dy)
            east  = FaceObj (Make-UV $px $py $dz $dy)
            west  = FaceObj (Make-UV $px $py $dz $dy)
            up    = FaceObj (Make-UV $px $py $dx $dz)
            down  = FaceObj (Make-UV $px $py $dx $dz)
        }
        [void]$elems.Add((Make-Elem -name $name -from $f -to $t -faces $faces -rot $rot -inflate $inflate))
    }

    # --- 1. Heavy Dark Oak Timber Legs + Iron Corner Boot Brackets (y = 0..10.5) ---
    $legs = @(
        @{ id="nw"; x=1;  z=1  },
        @{ id="ne"; x=13; z=1  },
        @{ id="sw"; x=1;  z=13 },
        @{ id="se"; x=13; z=13 }
    )
    foreach ($l in $legs) {
        $lx = $l.x; $lz = $l.z; $id = $l.id
        Add-Box "leg_$id" @($lx,0,$lz) @(($lx+2),10.5,($lz+2)) 0 36
        # Rusted iron boot bracket wrapping bottom of each leg
        Add-Box "boot_$id" @(($lx-0.5),0,($lz-0.5)) @(($lx+2.5),2,($lz+2.5)) 10 36 -inflate (-0.008)
        # Iron top collar bracket where leg joins apron
        Add-Box "leg_top_$id" @(($lx-0.5),9,($lz-0.5)) @(($lx+2.5),10.5,($lz+2.5)) 10 36 -inflate (-0.008)
    }

    # --- 2. Lower Slatted Wooden Storage Shelf + Diagonal Oak Side Braces ---
    Add-Box "shelf_rail_w" @(1.5,2,3)   @(2.5,3,13)   82 0
    Add-Box "shelf_rail_e" @(13.5,2,3)  @(14.5,3,13)  82 0
    # 4 slatted oak planks spanning left-to-right!
    Add-Box "slat_1" @(2,2.5,2.5)  @(14,3.5,4.5)  0 60
    Add-Box "slat_2" @(2,2.5,5.5)  @(14,3.5,7.5)  0 60
    Add-Box "slat_3" @(2,2.5,8.5)  @(14,3.5,10.5) 0 60
    Add-Box "slat_4" @(2,2.5,11.5) @(14,3.5,13.5) 0 60
    # Diagonal oak cross-braces on East (+X) and West (-X) frames (45°!)
    Add-Box "brace_e" @(13.5,5.5,3.5) @(14.5,6.5,12.5) 82 0 -rot ([ordered]@{ angle = -45; axis = "x"; origin = @(14, 6, 8) }) -inflate (-0.008)
    Add-Box "brace_w" @(1.5,5.5,3.5)  @(2.5,6.5,12.5)  82 0 -rot ([ordered]@{ angle = -45; axis = "x"; origin = @(2, 6, 8) })  -inflate (-0.008)

    # --- 3. Riveted Salvage Crate with Brass Gears & Copper/Iron Scraps ---
    Add-Box "crate_body"   @(5,3.5,3.5) @(12.5,6.5,10)  30 60
    Add-Box "crate_rim_n"  @(4.5,6,3)   @(13,7,4)       24 36
    Add-Box "crate_rim_s"  @(4.5,6,9.5) @(13,7,10.5)    24 36
    Add-Box "crate_rim_w"  @(4.5,6,4)   @(5.5,7,9.5)    24 36
    Add-Box "crate_rim_e"  @(12,6,4)    @(13,7,9.5)     24 36
    # Scraps peeking out of the crate!
    Add-Box "scrap_gear"   @(6,6.5,5)   @(9,8.5,6)      16 82 -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(7.5, 6.5, 5.5) }) -inflate (-0.008)
    Add-Box "scrap_copper" @(9.5,6.5,5) @(11.5,8.5,6)   28 82 -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(10.5, 6.5, 5.5) }) -inflate (-0.008)
    Add-Box "scrap_iron"   @(7.5,6.5,7) @(10.5,8,8.5)   0 82  -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(9, 6.5, 7.75) }) -inflate (-0.008)

    # --- 4. Apron Rails & Front Iron-Trimmed Drawer with Brass Pull ---
    Add-Box "apron_w" @(1.5,8.5,3)  @(2.5,10.5,13) 24 36
    Add-Box "apron_e" @(13.5,8.5,3) @(14.5,10.5,13) 24 36
    Add-Box "apron_s" @(3,8.5,13.5) @(13,10.5,14.5) 24 36
    Add-Box "drawer_box"   @(3.5,8.5,2) @(12.5,10.5,8) 54 36
    Add-Box "drawer_frame_t" @(3.5,10,1.5) @(12.5,10.5,2) 24 36
    Add-Box "drawer_frame_b" @(3.5,8.5,1.5)  @(12.5,9,2)   24 36
    Add-Box "drawer_frame_l" @(3.5,9,1.5)    @(4,10,2)     24 36
    Add-Box "drawer_frame_r" @(12,9,1.5)     @(12.5,10,2)  24 36
    Add-Box "drawer_pull"    @(6.5,9.25,0.5) @(9.5,9.75,1.5) 76 36
    Add-Box "drawer_peg_l"   @(6.5,9.25,1.5) @(7,9.75,2)   76 36
    Add-Box "drawer_peg_r"   @(9,9.25,1.5)   @(9.5,9.75,2) 76 36

    # --- 5. Thick Bolted Steel-Plated Tabletop + Scarred Oak Core + Copper Gussets ---
    [void]$elems.Add((Make-Elem "table_oak_core" @(1.5,10.5,1.5) @(14.5,12.5,14.5) ([ordered]@{
        up   = FaceObj (Make-UV 0 0 26 26)
        down = FaceObj (Make-UV 0 0 26 26)
    })))
    # Bolted steel perimeter rim strips (y = 10.5..12.5, flush mitered between copper corners!)
    Add-Box "rim_n" @(2.5,10.5,0)    @(13.5,12.5,1.5)  34 0
    Add-Box "rim_s" @(2.5,10.5,14.5) @(13.5,12.5,16)   34 0
    Add-Box "rim_w" @(0,10.5,2.5)    @(1.5,12.5,13.5)  34 0
    Add-Box "rim_e" @(14.5,10.5,2.5) @(16,12.5,13.5)   34 0
    # Four warm oxidized-copper corner gusset caps (flush 10.5..12.5!)
    Add-Box "gusset_nw" @(0,10.5,0)       @(2.5,12.5,2.5)  68 0
    Add-Box "gusset_ne" @(13.5,10.5,0)    @(16,12.5,2.5)   68 0
    Add-Box "gusset_sw" @(0,10.5,13.5)    @(2.5,12.5,16)   68 0
    Add-Box "gusset_se" @(13.5,10.5,13.5) @(16,12.5,16)    68 0

    # --- 6. Bolted Rear Pegboard / Backstop Lip + Hanging Tools + Scrap Tray ---
    [void]$elems.Add((Make-Elem "pegboard_panel" @(1.5,12.5,14.5) @(14.5,15.5,15.5) ([ordered]@{
        north = FaceObj (Make-UV 90 36 26 6)
        south = FaceObj (Make-UV 90 36 26 6)
        east  = FaceObj (Make-UV 34 0 2 6)
        west  = FaceObj (Make-UV 34 0 2 6)
        up    = FaceObj (Make-UV 34 0 26 2)
    })))
    # Top steel cap bar & copper corner blocks flanking pegboard
    Add-Box "peg_cap_top" @(1.5,15.5,14) @(14.5,16,16) 34 0
    Add-Box "peg_post_w"  @(0,12.5,14)   @(1.5,16,16)  68 0
    Add-Box "peg_post_e"  @(14.5,12.5,14) @(16,16,16)  68 0
    # Hanging red-handled pliers & yellow screwdriver on pegboard front!
    Add-Box "pliers_grip" @(9.5,13.5,14) @(11,14.5,14.5) 100 60
    Add-Box "pliers_jaw"  @(9.5,14.5,14) @(11,15.5,14.5) 0 82
    Add-Box "driver_grip" @(7,14,14)     @(8,15.5,14.5)  16 82
    Add-Box "driver_shaft" @(7,13,14)    @(7.5,14,14.5)  0 82
    # Small bolted iron scrap tray on back-left (west) pegboard
    Add-Box "tray_base" @(2,12.5,12.5) @(6,13.5,14.5) 0 82
    Add-Box "tray_lip"  @(2,13.5,12)   @(6,14,12.5)   0 82
    Add-Box "tray_bolt1" @(2.5,13.5,13) @(3.5,14,14)  28 82
    Add-Box "tray_bolt2" @(4,13.5,13)   @(5.5,14,14)  16 82

    # --- 7. Chunky Blue-Grey Cast-Iron Bench Vise (front-west corner -X, -Z!) ---
    Add-Box "vise_base"   @(1.5,12.5,1)    @(5.5,13.5,4.5)  50 60
    Add-Box "vise_body"   @(2,13.5,0.5)    @(5,15,4)        50 60
    Add-Box "vise_jaw_b"  @(2,15,3)        @(5,16,4)        68 60
    Add-Box "vise_jaw_f"  @(2,15,0)        @(5,16,1)        68 60
    Add-Box "vise_screw"  @(3,14,-1)       @(4,15,0.5)      0 82
    # Hanging vise T-handle lever! (cleanly clear of front steel rim!)
    Add-Box "vise_lever"  @(3,11.5,-1)     @(3.5,14.5,-0.5) 0 82
    Add-Box "vise_knob_t" @(2.75,14.5,-1.25) @(3.75,15.0,-0.25) 68 60 -inflate (-0.008)
    Add-Box "vise_knob_b" @(2.75,11.0,-1.25) @(3.75,11.5,-0.25) 68 60 -inflate (-0.008)

    # --- 8. Small Steel Anvil Block + Hammer + Angled Wrenches on Tabletop ---
    # Mini forged anvil on back-east corner (clearly visible in hero view!)
    Add-Box "anvil_foot"  @(9.5,12.5,8)  @(13.5,13.5,11) 68 60
    Add-Box "anvil_waist" @(10.5,13.5,8.5) @(12.5,14.5,10.5) 68 60
    Add-Box "anvil_top"   @(9,14.5,8)    @(14,15.5,11)  68 60
    # Resting forged hammer on oak tabletop center
    Add-Box "hammer_handle" @(6,12.5,4.5) @(9.5,13,5)   82 0 -rot ([ordered]@{ angle = 22.5; axis = "y"; origin = @(7.5, 12.75, 4.75) }) -inflate (-0.008)
    Add-Box "hammer_head"   @(5.5,12.5,4) @(6.5,13.5,5.5) 68 60 -rot ([ordered]@{ angle = 22.5; axis = "y"; origin = @(7.5, 12.75, 4.75) }) -inflate (-0.008)
    # Angled iron wrench near east side
    Add-Box "wrench_bar"  @(9,12.5,3)    @(13,13,3.5)   0 82 -rot ([ordered]@{ angle = -22.5; axis = "y"; origin = @(11, 12.75, 3.25) }) -inflate (-0.008)
    Add-Box "wrench_jaw"  @(12.5,12.5,2.5) @(13.5,13,4) 0 82 -rot ([ordered]@{ angle = -22.5; axis = "y"; origin = @(11, 12.75, 3.25) }) -inflate (-0.008)

    # Preserve exact original display transforms from before/models/block/scrap_bench.json!
    $display = [ordered]@{
        gui = [ordered]@{
            rotation    = @(30, 225, 0)
            translation = @(0, -2, 0)
            scale       = @(0.55, 0.55, 0.55)
        }
        ground = [ordered]@{
            rotation    = @(0, 0, 0)
            translation = @(0, 3, 0)
            scale       = @(0.25, 0.25, 0.25)
        }
        fixed = [ordered]@{
            rotation    = @(0, 0, 0)
            translation = @(0, -2, 0)
            scale       = @(0.45, 0.45, 0.45)
        }
        thirdperson_righthand = [ordered]@{
            rotation    = @(75, 45, 0)
            translation = @(0, 1.5, 0)
            scale       = @(0.3, 0.3, 0.3)
        }
        firstperson_righthand = [ordered]@{
            rotation    = @(0, 45, 0)
            translation = @(0, 0, 0)
            scale       = @(0.35, 0.35, 0.35)
        }
        firstperson_lefthand = [ordered]@{
            rotation    = @(0, 225, 0)
            translation = @(0, 0, 0)
            scale       = @(0.35, 0.35, 0.35)
        }
    }

    $model = [ordered]@{
        parent           = "minecraft:block/block"
        ambientocclusion = $false
        textures         = [ordered]@{
            particle = "minecraft:block/oak_planks"
            "0"      = "tomyen:block/scrap_bench_atlas"
        }
        display          = $display
        elements         = $elems.ToArray()
    }

    Audit-Model $model "scrap_bench"
    $json = $model | ConvertTo-Json -Depth 10
    [System.IO.File]::WriteAllText($outJson, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outJson ($($elems.Count) cubes)"
}

Paint-ScrapBenchAtlas (Join-Path $TexOutDir "scrap_bench_atlas.png")
Build-ScrapBenchModel (Join-Path $ModOutDir "scrap_bench.json")
