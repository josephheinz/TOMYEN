# ==============================================================================
# Build script for TOMYEN block family: bathtub (bathtub_head, bathtub_foot)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# Seam: bathtub_head z=16.0 meets bathtub_foot z=0.0 with NO internal cap faces.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone hue-shifted Mojang Jappa vintage enamel & brass palettes
$P_PORC_EXT  = @("#9aa3b0", "#bcc4cf", "#d9dfe6", "#edf1f5", "#fafcff")
$P_PORC_INT  = @("#8597a8", "#a6b6c4", "#c5d3de", "#dfe9f0", "#f2f7fa")
$P_PORC_RIM  = @("#a4adb8", "#c8d0d9", "#e2e7ed", "#f2f5f7", "#ffffff")
$P_BRASS     = @("#5c3e12", "#8a611e", "#b88930", "#deb44e", "#f5d87e")
$P_BRONZE    = @("#2e2214", "#4a3721", "#6e5332", "#8f6d43", "#b08a59")
$P_DUCK_YEL  = @("#b87c0f", "#deb018", "#f2cc2c", "#ffe052", "#fff199")
$P_DUCK_ORG  = @("#9e3c0e", "#cc5614", "#ed7824", "#ff9c42", "#ffbf78")
$P_HOT_RED   = @("#6e1418", "#a62328", "#d93a3e", "#f26666", "#ffa8a8")
$P_COLD_BLUE = @("#14336e", "#2352a6", "#3878d9", "#66a3f2", "#a8d1ff")
$P_DARK_PIPE = @("#1f2329", "#303640", "#454e5c", "#5e6878", "#7d8899")

function Paint-Porcelain($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 1, [bool]$aoBottom = $false, [bool]$aoTop = $false) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
            $val = 2.95 - $v * 0.95 + ((SmoothHash ([int]($i / 2)) ([int]($j / 2)) $seed) - 0.5) * 0.55
            if ($aoBottom -and $j -ge ($rh - 3)) { $val -= ($j - ($rh - 4)) * 0.48 }
            if ($aoTop -and $j -le 2) { $val -= (3 - $j) * 0.32 }
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

function Paint-BathtubAtlas([string]$outPath) {
    $bmp = New-Atlas 128 128

    # (0,0 48x32): Exterior pearl-cream enameled porcelain (subtle top sheen, soft bottom AO)
    Paint-Porcelain $bmp 0 0 48 32 $P_PORC_EXT -seed 11 -aoBottom $true
    # (48,0 48x32): Interior cool sky-tinted porcelain (soft depth AO)
    Paint-Porcelain $bmp 48 0 48 32 $P_PORC_INT -seed 22 -aoBottom $true -aoTop $true
    # (96,0 32x32): Rolled porcelain rim glaze (crisp pearl highlight)
    Paint-Porcelain $bmp 96 0 32 32 $P_PORC_RIM -seed 33
    for ($i = 0; $i -lt 32; $i++) {
        Set-Px $bmp (96 + $i) 0 (HexColor $P_PORC_RIM[4])
        Set-Px $bmp (96 + $i) 1 (HexColor $P_PORC_RIM[4])
        Set-Px $bmp (96 + $i) 2 (HexColor $P_PORC_RIM[3])
    }

    # (0,32 32x24): Brushed antique brass (faucet, claw legs, mounting flanges)
    Paint-JappaPlate $bmp 0 32 32 24 $P_BRASS -seed 44 -diagSheen $true -softBevel $false
    # (32,32 24x24): Dark bronze talon claws
    Paint-JappaPlate $bmp 32 32 24 24 $P_BRONZE -seed 55 -diagSheen $true -softBevel $false -aoBottom $true

    # (56,32 16x16): Rubber duck bright yellow vinyl
    Paint-JappaPlate $bmp 56 32 16 16 $P_DUCK_YEL -seed 66 -diagSheen $true -softBevel $false
    # (72,32 16x16): Duck orange beak vinyl
    Paint-JappaPlate $bmp 72 32 16 16 $P_DUCK_ORG -seed 77 -diagSheen $true -softBevel $false
    # (88,32 16x16): Hot valve red ceramic cap
    Paint-JappaPlate $bmp 88 32 16 16 $P_HOT_RED -seed 88 -diagSheen $true -softBevel $true
    # (104,32 16x16): Cold valve blue ceramic cap
    Paint-JappaPlate $bmp 104 32 16 16 $P_COLD_BLUE -seed 99 -diagSheen $true -softBevel $true

    # (0,56 6x6): Dedicated brass drain grate tile (3x3 voxel -> 6x6 px)
    $bD = HexColor $P_BRASS[0]; $bM = HexColor $P_BRASS[2]; $bH = HexColor $P_BRASS[4]
    $hole = HexColor "#1e242c"; $porc = HexColor $P_PORC_INT[1]
    for ($j = 0; $j -lt 6; $j++) {
        for ($i = 0; $i -lt 6; $i++) {
            $edgeCorner = (($i -eq 0 -or $i -eq 5) -and ($j -eq 0 -or $j -eq 5))
            $rim = ($i -eq 0 -or $i -eq 5 -or $j -eq 0 -or $j -eq 5)
            if ($edgeCorner) { Set-Px $bmp $i (56 + $j) $porc }
            elseif ($rim) { Set-Px $bmp $i (56 + $j) $(if ($i + $j -lt 5) { $bH } else { $bD }) }
            else {
                $slot = (($i -eq 2 -or $i -eq 3) -and ($j -eq 1 -or $j -eq 4)) -or (($j -eq 2 -or $j -eq 3) -and ($i -eq 1 -or $i -eq 4)) -or (($i -eq 2 -or $i -eq 3) -and ($j -eq 2 -or $j -eq 3))
                Set-Px $bmp $i (56 + $j) $(if ($slot) { $hole } else { $bM })
            }
        }
    }

    # (16,56 4x4): Dedicated brass overflow plate (2x2 voxel -> 4x4 px)
    Set-Px $bmp 16 56 $bH; Set-Px $bmp 17 56 $bH; Set-Px $bmp 18 56 $bM; Set-Px $bmp 19 56 $bD
    Set-Px $bmp 16 57 $bM; Set-Px $bmp 17 57 $hole; Set-Px $bmp 18 57 $hole; Set-Px $bmp 19 57 $bD
    Set-Px $bmp 16 58 $bM; Set-Px $bmp 17 58 $hole; Set-Px $bmp 18 58 $hole; Set-Px $bmp 19 58 $bD
    Set-Px $bmp 16 59 $bD; Set-Px $bmp 17 59 $bD; Set-Px $bmp 18 59 $bD; Set-Px $bmp 19 59 $bD

    # (24,56 3x3): Duck head side tile with cute eye & white sparkle (1.5x1.5 voxel -> 3x3 px)
    Paint-JappaPlate $bmp 24 56 3 3 $P_DUCK_YEL -seed 67 -diagSheen $false -softBevel $false
    Set-Px $bmp 25 57 (HexColor "#1a1e26")
    Set-Px $bmp 24 56 (HexColor $P_DUCK_YEL[4])
    # Mirror for opposite side (28,56 3x3)
    Paint-JappaPlate $bmp 28 56 3 3 $P_DUCK_YEL -seed 68 -diagSheen $false -softBevel $false
    Set-Px $bmp 29 57 (HexColor "#1a1e26")
    Set-Px $bmp 30 56 (HexColor $P_DUCK_YEL[4])

    # (40,56 32x16): Lower porcelain belly shading (darker cast-iron underside AO)
    Paint-Porcelain $bmp 40 56 32 16 $P_PORC_EXT -seed 15 -aoBottom $true
    # (72,56 16x16): Dark pipe / aerator bore
    Paint-JappaPlate $bmp 72 56 16 16 $P_DARK_PIPE -seed 72 -softBevel $false

    # (88,56 32x16): Decorative cast-iron brass pinstripe collar band (for rim trim rivets!)
    Paint-JappaPlate $bmp 88 56 32 16 $P_PORC_EXT -seed 18 -softBevel $false
    for ($i = 0; $i -lt 32; $i++) {
        Set-Px $bmp (88 + $i) 56 (HexColor $P_BRASS[2])
        Set-Px $bmp (88 + $i) 57 (HexColor $P_PORC_EXT[1])
    }

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Add-TubBox {
    param(
        $list,
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [int]$ox, [int]$oy,
        $rot = $null,
        [double]$inflate = 0.0,
        [string[]]$omit = @(),
        [int]$oxUp = -1, [int]$oyUp = -1,
        [int]$oxNorth = -1, [int]$oyNorth = -1,
        [int]$oxSouth = -1, [int]$oySouth = -1,
        [int]$oxEast = -1, [int]$oyEast = -1,
        [int]$oxWest = -1, [int]$oyWest = -1,
        [int]$oxDown = -1, [int]$oyDown = -1
    )
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    $faces = [ordered]@{}
    if ($omit -notcontains "north") { $faces["north"] = FaceObj (Make-UV $(if ($oxNorth -ge 0) { $oxNorth } else { $ox }) $(if ($oyNorth -ge 0) { $oyNorth } else { $oy }) $dx $dy) }
    if ($omit -notcontains "south") { $faces["south"] = FaceObj (Make-UV $(if ($oxSouth -ge 0) { $oxSouth } else { $ox }) $(if ($oySouth -ge 0) { $oySouth } else { $oy }) $dx $dy) }
    if ($omit -notcontains "east")  { $faces["east"]  = FaceObj (Make-UV $(if ($oxEast  -ge 0) { $oxEast  } else { $ox }) $(if ($oyEast  -ge 0) { $oyEast  } else { $oy }) $dz $dy) }
    if ($omit -notcontains "west")  { $faces["west"]  = FaceObj (Make-UV $(if ($oxWest  -ge 0) { $oxWest  } else { $ox }) $(if ($oyWest  -ge 0) { $oyWest  } else { $oy }) $dz $dy) }
    if ($omit -notcontains "up")    { $faces["up"]    = FaceObj (Make-UV $(if ($oxUp    -ge 0) { $oxUp    } else { $ox }) $(if ($oyUp    -ge 0) { $oyUp    } else { $oy }) $dx $dz) }
    if ($omit -notcontains "down")  { $faces["down"]  = FaceObj (Make-UV $(if ($oxDown  -ge 0) { $oxDown  } else { $ox }) $(if ($oyDown  -ge 0) { $oyDown  } else { $oy }) $dx $dz) }
    [void]$list.Add((Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -inflate $inflate))
}

function Add-ClawFoot($list, [string]$prefix, [double]$cx, [double]$cz, [double]$dirX, [double]$dirZ) {
    # Sculpted vintage brass ball-and-claw foot
    $tiltZ = if ($dirX -lt 0) { -22.5 } else { 22.5 }
    # Gleaming brass ball gripped cleanly on floor (y=0..1.5)
    Add-TubBox $list "${prefix}_ball"  @(($cx - 0.75), 0.0, ($cz - 0.75)) @(($cx + 0.75), 1.5, ($cz + 0.75)) 0 32
    # Three sculpted bronze claw toes splayed diagonally gripping the ball (no blocky flat plate!)
    Add-TubBox $list "${prefix}_claw_x"  @(($cx + $dirX * 0.5 - 0.5), 0.0, ($cz - 0.5)) @(($cx + $dirX * 0.5 + 0.5), 1.0, ($cz + 0.5)) 32 32 -rot @{ origin = @($cx, 0.75, $cz); axis = "z"; angle = $(if ($dirX -lt 0) { 22.5 } else { -22.5 }) } -inflate (-0.008)
    Add-TubBox $list "${prefix}_claw_z"  @(($cx - 0.5), 0.0, ($cz + $dirZ * 0.5 - 0.5)) @(($cx + 0.5), 1.0, ($cz + $dirZ * 0.5 + 0.5)) 32 32 -rot @{ origin = @($cx, 0.75, $cz); axis = "x"; angle = $(if ($dirZ -lt 0) { -22.5 } else { 22.5 }) } -inflate (-0.008)
    Add-TubBox $list "${prefix}_claw_d"  @(($cx + $dirX * 0.25 - 0.5), 0.0, ($cz + $dirZ * 0.25 - 0.5)) @(($cx + $dirX * 0.25 + 0.5), 0.5, ($cz + $dirZ * 0.25 + 0.5)) 32 32 -rot @{ origin = @($cx, 0.25, $cz); axis = "y"; angle = 45 } -inflate (-0.01)
    # Ornate curved brass ankle & tapered cabriole leg rising smoothly under the porcelain hull
    Add-TubBox $list "${prefix}_ankle"  @(($cx - 0.5), 1.25, ($cz - 0.5)) @(($cx + 0.5), 2.75, ($cz + 0.5)) 0 32 -inflate (-0.004)
    Add-TubBox $list "${prefix}_leg"    @(($cx - 0.75), 2.25, ($cz - 0.75)) @(($cx + 0.75), 4.75, ($cz + 0.75)) 0 32 -rot @{ origin = @($cx, 2.5, $cz); axis = "z"; angle = $tiltZ } -inflate (-0.008)
    # Decorative mounting collar tucked right beneath lower tub curve
    Add-TubBox $list "${prefix}_flange" @(($cx - $dirX * 0.5 - 1.0), 3.75, ($cz - 1.0)) @(($cx - $dirX * 0.5 + 1.0), 5.25, ($cz + 1.0)) 0 32 -inflate (-0.006)
}

# ==============================================================================
# 1. BATHTUB_HEAD (faucet end at -Z, open seam at z=16.0 matching foot z=0.0)
# ==============================================================================
$head = New-Object System.Collections.ArrayList

# Bottom belly floor (y=4.0..5.5), flush to z=16.0, no south cap!
Add-TubBox $head "floor_main"  @(2.5, 4.0, 3.5) @(13.5, 5.5, 16.0) 40 56 -omit @("south") -oxUp 48 -oyUp 0
Add-TubBox $head "floor_curve" @(3.5, 4.0, 2.0) @(12.5, 5.5, 3.5)  40 56 -omit @("south") -oxUp 48 -oyUp 0
Add-TubBox $head "floor_end"   @(4.5, 4.0, 1.0) @(11.5, 5.5, 2.0)  40 56 -omit @("south") -oxUp 48 -oyUp 0

# Sculpted 45-degree chamfered lower cast-iron belly chines (tucked cleanly inside side walls!)
Add-TubBox $head "chine_w" @(1.25, 4.25, 3.5) @(2.75, 6.25, 16.0)  0  0 -omit @("south") -rot @{ origin = @(2.5, 4.75, 9.75); axis = "z"; angle = -45 } -inflate (-0.01)
Add-TubBox $head "chine_e" @(13.25,4.25, 3.5) @(14.75,6.25, 16.0)  0  0 -omit @("south") -rot @{ origin = @(13.5, 4.75, 9.75); axis = "z"; angle = 45 } -inflate (-0.01)

# Side walls (y=5.5..13.5) — outer cream porcelain, inner sky-blue enamel!
Add-TubBox $head "wall_w" @(0.5, 5.5, 3.5) @(2.0,  13.5, 16.0) 0 0 -omit @("south") -oxEast 48 -oyEast 0
Add-TubBox $head "wall_e" @(14.0,5.5, 3.5) @(15.5, 13.5, 16.0) 0 0 -omit @("south") -oxWest 48 -oyWest 0

# Smooth 45-degree curved HEAD end walls (-Z) — clean mathematical octagon-oval corners!
Add-TubBox $head "head_lower_fill" @(2.0, 5.0, 2.0) @(14.0, 6.5, 4.0) 0 0 -oxUp 48 -oyUp 0 -inflate (-0.012)
Add-TubBox $head "head_wall_mid"   @(3.5, 5.0, 0.5) @(12.5, 13.5, 2.0) 0 0 -oxSouth 48 -oySouth 0
Add-TubBox $head "head_wall_nw"    @(0.25, 5.5, 1.5) @(4.75, 13.5, 3.0) 0 0 -oxSouth 48 -oySouth 0 -rot @{ origin = @(2.5, 9.5, 2.5); axis = "y"; angle = 45 } -inflate (-0.008)
Add-TubBox $head "head_wall_ne"    @(11.25,5.5, 1.5) @(15.75,13.5, 3.0) 0 0 -oxSouth 48 -oySouth 0 -rot @{ origin = @(13.5, 9.5, 2.5); axis = "y"; angle = -45 } -inflate (-0.008)

# Subtle cast-iron brass-beaded trim band below the rim (y=12.5..13.5)
Add-TubBox $head "trim_w" @(0.5, 12.5, 3.5) @(1.0,  13.5, 16.0) 88 56 -omit @("south","east","up","down") -inflate 0.004
Add-TubBox $head "trim_e" @(15.0,12.5, 3.5) @(15.5, 13.5, 16.0) 88 56 -omit @("south","west","up","down") -inflate 0.004

# Thick rolled porcelain top rim (y=13.5..15.0) — flush to z=16.0, no south cap!
Add-TubBox $head "rim_w"        @(0.0, 13.5, 3.5) @(2.5,  15.0, 16.0) 96 0 -omit @("south")
Add-TubBox $head "rim_e"        @(13.5,13.5, 3.5) @(16.0, 15.0, 16.0) 96 0 -omit @("south")
Add-TubBox $head "rim_head_mid" @(3.5, 13.5, 0.0) @(12.5, 15.0, 2.5)  96 0
Add-TubBox $head "rim_nw"       @(0.0, 13.5, 1.25) @(5.0,  15.0, 3.25) 96 0 -rot @{ origin = @(2.5, 14.25, 2.5); axis = "y"; angle = 45 } -inflate (-0.008)
Add-TubBox $head "rim_ne"       @(11.0,13.5, 1.25) @(16.0, 15.0, 3.25) 96 0 -rot @{ origin = @(13.5, 14.25, 2.5); axis = "y"; angle = -45 } -inflate (-0.008)

# Ornate brass gooseneck faucet & hot/cold cross-handle valves on head rim
Add-TubBox $head "faucet_plate"  @(5.0, 15.0, 0.5) @(11.0, 15.5, 2.0)  0 32
Add-TubBox $head "faucet_riser"  @(7.5, 15.5, 1.0) @(8.5,  18.5, 2.0)  0 32
Add-TubBox $head "faucet_arch_1" @(7.5, 18.0, 1.0) @(8.5,  19.0, 3.5)  0 32 -inflate (-0.006)
Add-TubBox $head "faucet_arch_2" @(7.5, 17.5, 3.0) @(8.5,  19.0, 4.0)  0 32 -inflate (-0.004)
Add-TubBox $head "faucet_spout"  @(7.5, 16.5, 3.5) @(8.5,  18.0, 4.5)  0 32 -oxDown 72 -oyDown 56 -inflate (-0.008)
# Hot valve (west / left)
Add-TubBox $head "hot_stem"      @(5.5, 15.5, 1.0) @(6.5,  17.0, 2.0)  0 32
Add-TubBox $head "hot_handle_x"  @(5.0, 16.5, 1.0) @(7.0,  17.0, 2.0)  0 32 -inflate (-0.004)
Add-TubBox $head "hot_handle_z"  @(5.5, 16.5, 0.5) @(6.5,  17.0, 2.5)  0 32 -inflate (-0.006)
Add-TubBox $head "hot_cap"       @(5.5, 17.0, 1.0) @(6.5,  17.5, 2.0)  88 32
# Cold valve (east / right)
Add-TubBox $head "cold_stem"     @(9.5, 15.5, 1.0) @(10.5, 17.0, 2.0)  0 32
Add-TubBox $head "cold_handle_x" @(9.0, 16.5, 1.0) @(11.0, 17.0, 2.0)  0 32 -inflate (-0.004)
Add-TubBox $head "cold_handle_z" @(9.5, 16.5, 0.5) @(10.5, 17.0, 2.5)  0 32 -inflate (-0.006)
Add-TubBox $head "cold_cap"      @(9.5, 17.0, 1.0) @(10.5, 17.5, 2.0)  104 32

# Cute chunky yellow rubber duck perched on the east/head corner rim!
Add-TubBox $head "duck_body"     @(13.0, 15.0, 3.0) @(15.0, 16.5, 5.5)  56 32 -rot @{ origin = @(14.0, 15.75, 4.25); axis = "y"; angle = -22.5 }
Add-TubBox $head "duck_wing_w"   @(12.5, 15.5, 3.5) @(13.0, 16.5, 5.0)  56 32 -rot @{ origin = @(14.0, 15.75, 4.25); axis = "y"; angle = -22.5 } -inflate (-0.006)
Add-TubBox $head "duck_wing_e"   @(15.0, 15.5, 3.5) @(15.5, 16.5, 5.0)  56 32 -rot @{ origin = @(14.0, 15.75, 4.25); axis = "y"; angle = -22.5 } -inflate (-0.006)
Add-TubBox $head "duck_tail"     @(13.5, 16.0, 2.5) @(14.5, 17.0, 3.5)  56 32 -rot @{ origin = @(14.0, 16.0, 3.25); axis = "x"; angle = -22.5 } -inflate (-0.008)
Add-TubBox $head "duck_head"     @(13.25,16.5, 4.0) @(14.75,18.0, 5.5)  56 32 -oxWest 24 -oyWest 56 -oxEast 28 -oyEast 56 -rot @{ origin = @(14.0, 15.75, 4.25); axis = "y"; angle = -22.5 }
Add-TubBox $head "duck_beak"     @(13.5, 16.5, 5.5) @(14.5, 17.0, 6.5)  72 32 -rot @{ origin = @(14.0, 15.75, 4.25); axis = "y"; angle = -22.5 } -inflate (-0.004)

# Two front ornate brass claw feet
Add-ClawFoot $head "foot_hw" 2.5  4.5 -1 -1
Add-ClawFoot $head "foot_he" 13.5 4.5  1 -1

# ==============================================================================
# 2. BATHTUB_FOOT (reclining foot end at +Z, open seam at z=0.0 matching head z=16.0)
# ==============================================================================
$foot = New-Object System.Collections.ArrayList

# Bottom belly floor (y=4.0..5.5), flush to z=0.0, no north cap!
Add-TubBox $foot "floor_main"  @(2.5, 4.0, 0.0)  @(13.5, 5.5, 12.5) 40 56 -omit @("north") -oxUp 48 -oyUp 0
Add-TubBox $foot "floor_curve" @(3.5, 4.0, 12.5) @(12.5, 5.5, 14.0) 40 56 -omit @("north") -oxUp 48 -oyUp 0
Add-TubBox $foot "floor_end"   @(4.5, 4.0, 14.0) @(11.5, 5.5, 15.0) 40 56 -omit @("north") -oxUp 48 -oyUp 0

# Sculpted 45-degree chamfered lower cast-iron belly chines (exact match to _head!)
Add-TubBox $foot "chine_w" @(1.25, 4.25, 0.0) @(2.75, 6.25, 12.5)  0 0 -omit @("north") -rot @{ origin = @(2.5, 4.75, 6.25); axis = "z"; angle = -45 } -inflate (-0.01)
Add-TubBox $foot "chine_e" @(13.25,4.25, 0.0) @(14.75,6.25, 12.5)  0 0 -omit @("north") -rot @{ origin = @(13.5, 4.75, 6.25); axis = "z"; angle = 45 } -inflate (-0.01)

# Side walls (y=5.5..13.5) — outer cream porcelain, inner sky-blue enamel!
Add-TubBox $foot "wall_w" @(0.5, 5.5, 0.0) @(2.0,  13.5, 12.5) 0 0 -omit @("north") -oxEast 48 -oyEast 0
Add-TubBox $foot "wall_e" @(14.0,5.5, 0.0) @(15.5, 13.5, 12.5) 0 0 -omit @("north") -oxWest 48 -oyWest 0

# Smooth 45-degree curved FOOT end walls (+Z) matching _head symmetrically!
Add-TubBox $foot "foot_lower_fill" @(2.0, 5.0, 12.0) @(14.0, 6.5, 14.0) 0 0 -oxUp 48 -oyUp 0 -inflate (-0.012)
Add-TubBox $foot "foot_wall_mid"   @(3.5, 5.0, 14.0) @(12.5, 13.5, 15.5) 0 0 -oxNorth 48 -oyNorth 0
Add-TubBox $foot "foot_wall_sw"    @(0.25, 5.5, 13.0) @(4.75, 13.5, 14.5) 0 0 -oxNorth 48 -oyNorth 0 -rot @{ origin = @(2.5, 9.5, 13.5); axis = "y"; angle = -45 } -inflate (-0.008)
Add-TubBox $foot "foot_wall_se"    @(11.25,5.5, 13.0) @(15.75,13.5, 14.5) 0 0 -oxNorth 48 -oyNorth 0 -rot @{ origin = @(13.5, 9.5, 13.5); axis = "y"; angle = 45 } -inflate (-0.008)

# Subtle cast-iron brass-beaded trim band below the rim (matching _head exactly!)
Add-TubBox $foot "trim_w" @(0.5, 12.5, 0.0) @(1.0,  13.5, 12.5) 88 56 -omit @("north","east","up","down") -inflate 0.004
Add-TubBox $foot "trim_e" @(15.0,12.5, 0.0) @(15.5, 13.5, 12.5) 88 56 -omit @("north","west","up","down") -inflate 0.004

# Thick rolled porcelain top rim (y=13.5..15.0) — flush to z=0.0, no north cap!
Add-TubBox $foot "rim_w"        @(0.0, 13.5, 0.0)  @(2.5,  15.0, 12.5) 96 0 -omit @("north")
Add-TubBox $foot "rim_e"        @(13.5,13.5, 0.0)  @(16.0, 15.0, 12.5) 96 0 -omit @("north")
Add-TubBox $foot "rim_foot_mid" @(3.5, 13.5, 13.5) @(12.5, 15.0, 16.0) 96 0
Add-TubBox $foot "rim_sw"       @(0.0, 13.5, 12.75) @(5.0,  15.0, 14.75) 96 0 -rot @{ origin = @(2.5, 14.25, 13.5); axis = "y"; angle = -45 } -inflate (-0.008)
Add-TubBox $foot "rim_se"       @(11.0,13.5, 12.75) @(16.0, 15.0, 14.75) 96 0 -rot @{ origin = @(13.5, 14.25, 13.5); axis = "y"; angle = 45 } -inflate (-0.008)

# Ornate brass drain grate clearly visible on basin floor ahead of backrest!
Add-TubBox $foot "drain_grate"   @(6.5, 5.5, 3.5)  @(9.5, 6.0, 6.5)  0 32 -oxUp 0 -oyUp 56 -inflate (-0.004)

# Gentle sloped porcelain reclining backrest cleanly INSIDE _foot (+22.5° tilts bottom FORWARD -Z!)
Add-TubBox $foot "backrest_slope" @(3.5, 5.5, 12.0) @(12.5, 13.5, 14.0) 48 0 -rot @{ origin = @(8.0, 13.5, 14.0); axis = "x"; angle = 22.5 } -inflate (-0.014)

# Two rear ornate brass claw feet
Add-ClawFoot $foot "foot_fw" 2.5  11.5 -1  1
Add-ClawFoot $foot "foot_fe" 13.5 11.5  1  1

$atlasPath = Join-Path $TexOutDir "bathtub_atlas.png"
Paint-BathtubAtlas $atlasPath

$headModel = [ordered]@{
    parent = "minecraft:block/block"
    ambientocclusion = $false
    textures = [ordered]@{
        "0"      = "tomyen:block/bathtub_atlas"
        particle = "tomyen:block/bathtub_atlas"
    }
    elements = @($head)
}
$footModel = [ordered]@{
    parent = "minecraft:block/block"
    ambientocclusion = $false
    textures = [ordered]@{
        "0"      = "tomyen:block/bathtub_atlas"
        particle = "tomyen:block/bathtub_atlas"
    }
    elements = @($foot)
}

Audit-Model $headModel "bathtub_head"
Audit-Model $footModel "bathtub_foot"

$headPath = Join-Path $ModOutDir "bathtub_head.json"
$footPath = Join-Path $ModOutDir "bathtub_foot.json"
[System.IO.File]::WriteAllText($headPath, ($headModel | ConvertTo-Json -Depth 16), (New-Object System.Text.UTF8Encoding($false)))
[System.IO.File]::WriteAllText($footPath, ($footModel | ConvertTo-Json -Depth 16), (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote $headPath ($($head.Count) elements), $footPath ($($foot.Count) elements), and $atlasPath" -ForegroundColor Cyan
