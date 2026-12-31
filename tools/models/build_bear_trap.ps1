# ==============================================================================
# Build script for TOMYEN block family: bear_trap (bear_trap_open, bear_trap_closed)
# Concept: docs/art-overhaul/concepts/models/bear_trap.jpg
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa hue-shifted palettes
$P_RUST_IRON   = @("#241e1d", "#3a2c26", "#543b2e", "#6e4d3a", "#8a664f")
$P_FORGED_IRON = @("#22252b", "#333842", "#484f5c", "#626b7a", "#828da1")
$P_STEEL_TOOTH = @("#58616e", "#7d8899", "#a4b0c2", "#cbd5e3", "#edf3fa")
$P_LEAF_COPPER = @("#4f2818", "#783c23", "#a35634", "#c9764d", "#e39b74")
$P_PAN_IRON    = @("#2b292e", "#423e42", "#5c5557", "#786e6e", "#998e8c")
$P_RUST_STREAK = @("#3d251d", "#522f22", "#693b28", "#82492d", "#9c5c39")

function Paint-RustyIron($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 10) {
    $iron = @($P_FORGED_IRON | ForEach-Object { HexColor $_ })
    $rust = @($P_RUST_STREAK | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $u = if ($rw -gt 1) { $i / [double]($rw - 1) } else { 0.5 }
            $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
            $val = 2.0 + (0.5 - $v) * 0.5 + (0.5 - $u) * 0.25 + ((SmoothHash $i $j $seed) - 0.5) * 1.05
            if ($i -eq 0 -or $j -eq 0) { $val += 0.55 }
            if ($i -eq ($rw - 1) -or $j -eq ($rh - 1)) { $val -= 0.7 }
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            $rn = (SmoothHash ([int]($i / 3)) ([int]($j / 2)) ($seed + 41)) * 0.72 + (SmoothHash $i $j ($seed + 73)) * 0.28
            if ($rn -gt 0.67) {
                $rIdx = [int][Math]::Round((ClampVal (($rn - 0.67) * 12.0 + 1.0) 0 4))
                Set-Px $bmp ($rx + $i) ($ry + $j) $rust[$rIdx]
            } else {
                Set-Px $bmp ($rx + $i) ($ry + $j) $iron[$idx]
            }
        }
    }
}

function Paint-BearTrapAtlas([string]$outPath) {
    $bmp = New-Atlas 128 128

    # Region 1 (0,0 32x32): Weathered rusty forged iron jaws & frame
    Paint-RustyIron $bmp 0 0 32 32 -seed 11

    # Region 2 (32,0 24x24): Heavy cast-iron hinge lugs with rivets
    Paint-JappaPlate $bmp 32 0 24 24 $P_FORGED_IRON -seed 22 -rivets $true -softBevel $true
    # Hinge pin bolt circle detail at (36, 4)
    for ($dy = 0; $dy -lt 4; $dy++) {
        for ($dx = 0; $dx -lt 4; $dx++) {
            $edge = ($dx -eq 0 -or $dx -eq 3 -or $dy -eq 0 -or $dy -eq 3)
            Set-Px $bmp (32 + $dx) (0 + $dy) (HexColor $(if ($edge) { $P_FORGED_IRON[0] } else { $P_STEEL_TOOTH[2] }))
        }
    }

    # Region 3 (56,0 16x16): Gleaming brushed-steel serrated jaw teeth
    Paint-JappaPlate $bmp 56 0 16 16 $P_STEEL_TOOTH -seed 33 -diagSheen $true -softBevel $true

    # Region 4 (72,0 24x16): Weathered copper-bronze leaf tension springs
    Paint-JappaPlate $bmp 72 0 24 16 $P_LEAF_COPPER -seed 44 -softBevel $true

    # Region 5 (0,32 16x16): Central riveted pressure pan (with crosshair grooves & rivets)
    Paint-JappaPlate $bmp 0 32 16 16 $P_PAN_IRON -seed 55 -softBevel $true
    # Subtle rust patches on pressure pan
    for ($j = 2; $j -lt 14; $j++) {
        for ($i = 2; $i -lt 14; $i++) {
            $rn = SmoothHash $i $j 88
            if ($rn -gt 0.68) { Set-Px $bmp $i (32 + $j) (HexColor $P_RUST_IRON[2]) }
        }
    }
    # Recessed trigger bolt in center
    Set-Px $bmp 7 39 (HexColor $P_STEEL_TOOTH[1])
    Set-Px $bmp 8 39 (HexColor $P_FORGED_IRON[1])
    Set-Px $bmp 7 40 (HexColor $P_FORGED_IRON[1])
    Set-Px $bmp 8 40 (HexColor $P_STEEL_TOOTH[2])

    # Region 6 (16,32 16x16): Forged dark chain & anchor stake iron
    Paint-JappaPlate $bmp 16 32 16 16 $P_FORGED_IRON -seed 66 -softBevel $true

    # Region 7 (32,32 16x16): Hinge pin cap with bright steel center (for 3x3 -> 6x6 side faces)
    Paint-JappaPlate $bmp 32 32 8 8 $P_FORGED_IRON -seed 77 -softBevel $true
    Set-Px $bmp 34 34 (HexColor $P_STEEL_TOOTH[2])
    Set-Px $bmp 35 34 (HexColor $P_STEEL_TOOTH[3])
    Set-Px $bmp 34 35 (HexColor $P_STEEL_TOOTH[1])
    Set-Px $bmp 35 35 (HexColor $P_STEEL_TOOTH[2])

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Build-BearTrapModel([bool]$open, [string]$outJson) {
    $elems = New-Object System.Collections.ArrayList

    function Add-Box {
        param(
            [string]$name,
            [double[]]$from,
            [double[]]$to,
            [int]$ox, [int]$oy,
            $rot = $null,
            [double]$inflate = 0.0,
            [int]$oxUp = -1, [int]$oyUp = -1,
            [int]$oxSide = -1, [int]$oySide = -1
        )
        $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
        $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
        $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
        $uOx = if ($oxUp -ge 0) { $oxUp } else { $ox }
        $uOy = if ($oyUp -ge 0) { $oyUp } else { $oy }
        $sOx = if ($oxSide -ge 0) { $oxSide } else { $ox }
        $sOy = if ($oySide -ge 0) { $oySide } else { $oy }

        $faces = [ordered]@{
            north = FaceObj (Make-UV $ox  $oy  $dx $dy)
            south = FaceObj (Make-UV $ox  $oy  $dx $dy)
            east  = FaceObj (Make-UV $sOx $sOy $dz $dy)
            west  = FaceObj (Make-UV $sOx $sOy $dz $dy)
            up    = FaceObj (Make-UV $uOx $uOy $dx $dz)
            down  = FaceObj (Make-UV $ox  $oy  $dx $dz)
        }
        [void]$elems.Add((Make-Elem $name $from $to $faces -rot $rot -inflate $inflate))
    }

    # --- 1. Base Cross Trigger Frame & Central Riveted Pressure Pan ---
    Add-Box "frame_ew" @(3, 0, 7) @(13, 0.5, 9) 0 0
    Add-Box "frame_ns" @(7.5, 0, 2.5) @(8.5, 0.5, 13.5) 0 0 -inflate (-0.008)

    # Central octagonal pressure pan (square + 45 deg rotated square)
    $panY = if ($open) { 1.0 } else { 0.5 }
    Add-Box "pan_stem" @(7.5, 0.5, 7.5) @(8.5, ($panY + 0.5), 8.5) 32 0 -inflate (-0.008)
    Add-Box "pan_a" @(5.5, $panY, 5.5) @(10.5, ($panY + 0.5), 10.5) 0 32 -oxUp 0 -oyUp 32 -inflate (-0.008)
    Add-Box "pan_b" @(5.5, $panY, 5.5) @(10.5, ($panY + 0.5), 10.5) 0 32 -oxUp 0 -oyUp 32 -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(8, ($panY + 0.25), 8) }) -inflate (-0.016)

    # --- 2. Heavy Cast-Iron Hinge Lugs (West & East at z=6.5..9.5) ---
    Add-Box "lug_w" @(2, 0, 6.5)  @(4, 2.5, 9.5)  32 0 -oxSide 32 -oySide 32
    Add-Box "lug_e" @(12, 0, 6.5) @(14, 2.5, 9.5) 32 0 -oxSide 32 -oySide 32
    # Steel hinge bolt caps protruding subtly from lugs
    Add-Box "pin_w" @(1.5, 0.5, 7.5) @(2, 2, 8.5)   56 0 -inflate (-0.008)
    Add-Box "pin_e" @(14, 0.5, 7.5)  @(14.5, 2, 8.5) 56 0 -inflate (-0.008)

    # --- 3. Twin Angled Copper/Bronze Leaf Tension Springs (fanning cleanly OUTWARD!) ---
    # West V-shaped leaf spring blades extending cleanly West from lug_w (x=2.0) to x=-0.5
    Add-Box "spr_w1" @(-0.5, 0.5, 6.5) @(2, 1, 7) 72 0 -rot ([ordered]@{ angle = -22.5; axis = "y"; origin = @(2, 0.75, 7) }) -inflate (-0.008)
    Add-Box "spr_w2" @(-0.5, 0.5, 9)   @(2, 1, 9.5) 72 0 -rot ([ordered]@{ angle = 22.5;  axis = "y"; origin = @(2, 0.75, 9) }) -inflate (-0.008)
    # East V-shaped leaf spring blades extending cleanly East from lug_e (x=14.0) to x=16.5
    Add-Box "spr_e1" @(14, 0.5, 6.5) @(16.5, 1, 7) 72 0 -rot ([ordered]@{ angle = 22.5;  axis = "y"; origin = @(14, 0.75, 7) }) -inflate (-0.008)
    Add-Box "spr_e2" @(14, 0.5, 9)   @(16.5, 1, 9.5) 72 0 -rot ([ordered]@{ angle = -22.5; axis = "y"; origin = @(14, 0.75, 9) }) -inflate (-0.008)

    # --- 4. Anchor Stake & Forged Chain (SE side) ---
    Add-Box "stake_shaft" @(13.5, 0, 13.5) @(14.5, 3, 14.5) 16 32
    Add-Box "stake_cap"   @(13, 3, 13)     @(15, 3.5, 15)   32 0 -inflate (-0.008)
    # Chain links angling from East hinge lug (13, 1, 9.5) to anchor stake (14, 1.5, 13.5)
    Add-Box "chain_1" @(13, 0.5, 9.5)  @(13.5, 1.5, 11)   16 32 -rot ([ordered]@{ angle = 22.5; axis = "y"; origin = @(13.25, 1, 9.5) }) -inflate (-0.008)
    Add-Box "chain_2" @(13.5, 1, 10.5) @(14, 2, 12.5)     16 32 -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(13.75, 1.5, 11.5) }) -inflate (-0.008)
    Add-Box "chain_3" @(13.5, 1.5, 12) @(14.5, 2, 13.5)   16 32 -inflate (-0.008)

    if ($open) {
        # --- 5A. OPEN STATE: Octagonal Flat Rusty Jaws with Gleaming Serrated Steel Teeth ---
        # North Jaw (z < 8)
        Add-Box "njaw_mid" @(5.5, 0, 2) @(10.5, 1.5, 3.5) 0 0
        $rotNW = [ordered]@{ angle = 45;  axis = "y"; origin = @(5.5, 0.75, 2.75) }
        $rotNE = [ordered]@{ angle = -45; axis = "y"; origin = @(10.5, 0.75, 2.75) }
        Add-Box "njaw_nw"  @(0.5, 0, 2) @(5.5, 1.5, 3.5)  0 0 -rot $rotNW -inflate (-0.008)
        Add-Box "njaw_ne"  @(10.5, 0, 2) @(15.5, 1.5, 3.5) 0 0 -rot $rotNE -inflate (-0.008)

        # North serrated teeth (front bar)
        Add-Box "nt_1" @(6, 1.5, 2.5) @(7, 3, 3) 56 0
        Add-Box "nt_2" @(7.5, 1.5, 2.5) @(8.5, 3, 3) 56 0
        Add-Box "nt_3" @(9, 1.5, 2.5) @(10, 3, 3) 56 0
        # Teeth tips (narrower sharp point)
        Add-Box "nt_1p" @(6, 3, 2.5) @(6.5, 3.5, 3) 56 0
        Add-Box "nt_2p" @(7.5, 3, 2.5) @(8, 3.5, 3) 56 0
        Add-Box "nt_3p" @(9.5, 3, 2.5) @(10, 3.5, 3) 56 0
        # North diagonal jaw teeth (riding along NW and NE bars!)
        Add-Box "nt_nw1" @(2, 1.5, 2.5) @(3, 2.5, 3)   56 0 -rot $rotNW -inflate (-0.008)
        Add-Box "nt_nw2" @(4, 1.5, 2.5) @(5, 3, 3)     56 0 -rot $rotNW -inflate (-0.008)
        Add-Box "nt_ne1" @(11, 1.5, 2.5) @(12, 3, 3)   56 0 -rot $rotNE -inflate (-0.008)
        Add-Box "nt_ne2" @(13, 1.5, 2.5) @(14, 2.5, 3) 56 0 -rot $rotNE -inflate (-0.008)

        # South Jaw (z > 8)
        Add-Box "sjaw_mid" @(5.5, 0, 12.5) @(10.5, 1.5, 14) 0 0
        $rotSW = [ordered]@{ angle = -45; axis = "y"; origin = @(5.5, 0.75, 13.25) }
        $rotSE = [ordered]@{ angle = 45;  axis = "y"; origin = @(10.5, 0.75, 13.25) }
        Add-Box "sjaw_sw"  @(0.5, 0, 12.5) @(5.5, 1.5, 14)  0 0 -rot $rotSW -inflate (-0.008)
        Add-Box "sjaw_se"  @(10.5, 0, 12.5) @(15.5, 1.5, 14) 0 0 -rot $rotSE -inflate (-0.008)

        # South serrated teeth (front bar)
        Add-Box "st_1" @(6, 1.5, 13) @(7, 3, 13.5) 56 0
        Add-Box "st_2" @(7.5, 1.5, 13) @(8.5, 3, 13.5) 56 0
        Add-Box "st_3" @(9, 1.5, 13) @(10, 3, 13.5) 56 0
        Add-Box "st_1p" @(6.5, 3, 13) @(7, 3.5, 13.5) 56 0
        Add-Box "st_2p" @(8, 3, 13) @(8.5, 3.5, 13.5) 56 0
        Add-Box "st_3p" @(9, 3, 13) @(9.5, 3.5, 13.5) 56 0
        # South diagonal jaw teeth (riding along SW and SE bars!)
        Add-Box "st_sw1" @(2, 1.5, 13) @(3, 2.5, 13.5)   56 0 -rot $rotSW -inflate (-0.008)
        Add-Box "st_sw2" @(4, 1.5, 13) @(5, 3, 13.5)     56 0 -rot $rotSW -inflate (-0.008)
        Add-Box "st_se1" @(11, 1.5, 13) @(12, 3, 13.5)   56 0 -rot $rotSE -inflate (-0.008)
        Add-Box "st_se2" @(13, 1.5, 13) @(14, 2.5, 13.5) 56 0 -rot $rotSE -inflate (-0.008)
    } else {
        # --- 5B. CLOSED STATE: Jaws Snapped Shut Upward at +-45 deg around X Hinge Axis! ---
        # Remember: axis="x", +45 lifts North (-Z) UP toward (+Y); -45 lifts South (+Z) UP toward (+Y)!
        $rotN = [ordered]@{ angle = 45;  axis = "x"; origin = @(8, 1.25, 8) }
        $rotS = [ordered]@{ angle = -45; axis = "x"; origin = @(8, 1.25, 8) }

        # North snapped jaw arch (steps inward toward top crest!)
        Add-Box "nc_l_arm" @(2.5, 0.5, 5.5)  @(4, 2, 8)     0 0 -rot $rotN -inflate (-0.008)
        Add-Box "nc_r_arm" @(12, 0.5, 5.5)   @(13.5, 2, 8)  0 0 -rot $rotN -inflate (-0.008)
        Add-Box "nc_l_mid" @(3, 0.5, 3.5)    @(5.5, 2, 5.5) 0 0 -rot $rotN -inflate (-0.008)
        Add-Box "nc_r_mid" @(10.5, 0.5, 3.5) @(13, 2, 5.5)  0 0 -rot $rotN -inflate (-0.008)
        Add-Box "nc_crest" @(4.5, 0.5, 2)    @(11.5, 2, 3.5) 0 0 -rot $rotN -inflate (-0.008)
        # North teeth pointing inward/upward along closed jaw crest
        Add-Box "nct_1" @(5, 2, 2.5)   @(6, 3.5, 3)   56 0 -rot $rotN -inflate (-0.008)
        Add-Box "nct_2" @(7, 2, 2.5)   @(8, 3.5, 3)   56 0 -rot $rotN -inflate (-0.008)
        Add-Box "nct_3" @(9, 2, 2.5)   @(10, 3.5, 3)  56 0 -rot $rotN -inflate (-0.008)
        Add-Box "nct_4" @(10.5, 2, 2.5) @(11, 3, 3)   56 0 -rot $rotN -inflate (-0.008)

        # South snapped jaw arch
        Add-Box "sc_l_arm" @(2.5, 0.5, 8)    @(4, 2, 10.5)   0 0 -rot $rotS -inflate (-0.008)
        Add-Box "sc_r_arm" @(12, 0.5, 8)     @(13.5, 2, 10.5) 0 0 -rot $rotS -inflate (-0.008)
        Add-Box "sc_l_mid" @(3, 0.5, 10.5)   @(5.5, 2, 12.5)  0 0 -rot $rotS -inflate (-0.008)
        Add-Box "sc_r_mid" @(10.5, 0.5, 10.5) @(13, 2, 12.5)  0 0 -rot $rotS -inflate (-0.008)
        Add-Box "sc_crest" @(4.5, 0.5, 12.5) @(11.5, 2, 14)   0 0 -rot $rotS -inflate (-0.008)
        # South teeth interlocking offset from North teeth!
        Add-Box "sct_1" @(6, 2, 13)    @(7, 3.5, 13.5)   56 0 -rot $rotS -inflate (-0.008)
        Add-Box "sct_2" @(8, 2, 13)    @(9, 3.5, 13.5)   56 0 -rot $rotS -inflate (-0.008)
        Add-Box "sct_3" @(10, 2, 13)   @(11, 3.5, 13.5)  56 0 -rot $rotS -inflate (-0.008)
        Add-Box "sct_4" @(5, 2, 13)    @(5.5, 3, 13.5)   56 0 -rot $rotS -inflate (-0.008)
    }

    $display = [ordered]@{
        gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 2, 0); scale = @(0.7, 0.7, 0.7) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 3, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(90, 0, 0); translation = @(0, 0, -4); scale = @(0.75, 0.75, 0.75) }
        thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 2.5, 0); scale = @(0.45, 0.45, 0.45) }
        firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, 3, 0); scale = @(0.45, 0.45, 0.45) }
        firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, 3, 0); scale = @(0.45, 0.45, 0.45) }
    }

    $model = [ordered]@{
        parent = "minecraft:block/block"
        ambientocclusion = $false
        textures = [ordered]@{
            "0" = "tomyen:block/bear_trap_atlas"
            particle = "tomyen:block/bear_trap_atlas"
        }
        display = $display
        elements = $elems.ToArray()
    }

    $label = if ($open) { "bear_trap_open" } else { "bear_trap_closed" }
    Audit-Model $model $label
    $json = $model | ConvertTo-Json -Depth 10
    [System.IO.File]::WriteAllText($outJson, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outJson ($($elems.Count) cubes)"
}

Paint-BearTrapAtlas (Join-Path $TexOutDir "bear_trap_atlas.png")
Build-BearTrapModel $true  (Join-Path $ModOutDir "bear_trap_open.json")
Build-BearTrapModel $false (Join-Path $ModOutDir "bear_trap_closed.json")
