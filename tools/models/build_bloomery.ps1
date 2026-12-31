# ==============================================================================
# Build script for TOMYEN block family: bloomery (bloomery, bloomery_lit)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa hue-shifted palettes
$P_COBBLE  = @("#2b2e36", "#424652", "#5c616e", "#7a808f", "#9ca2b0")
$P_BRICK   = @("#54241e", "#783529", "#9e4936", "#bf6249", "#d98266")
$P_MORTAR  = "#635a54"
$P_CLAY    = @("#5c3224", "#824934", "#a86246", "#c9805d", "#e3a17b")
$P_SOOT    = @("#1f1b1a", "#302724", "#47352e", "#634638", "#825842")
$P_IRON    = @("#21242b", "#323742", "#474e5c", "#60697a", "#7e889c")
$P_OAK     = @("#452c18", "#664324", "#8a5e35", "#ad7c4a", "#cf9d66")
$P_LEATHER = @("#3d2215", "#5c3520", "#7d4a2d", "#9e633f", "#bf8056")
$P_LAVA    = @("#a8240a", "#de4c12", "#f5821d", "#ffc642", "#fff6b0")
$P_ASH     = @("#1a191c", "#29272c", "#3a383f", "#4f4d57", "#696673")

function Paint-Cobble($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 10) {
    $cols = @($P_COBBLE | ForEach-Object { HexColor $_ })
    $gap  = HexColor "#313540"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $row = [int][Math]::Floor($j / 3)
            $off = ($row % 2) * 3
            $bx  = [int][Math]::Floor(($i + $off) / 5)
            $localX = ($i + $off) % 5
            $localY = $j % 3
            if ($localY -eq 2 -or $localX -eq 4) {
                $c = $gap
            } else {
                $h = Hash2D $bx $row $seed
                $baseTone = 1.65 + $h * 1.55
                if ($localY -eq 0 -or $localX -eq 0) { $baseTone += 0.5 }
                $n = (SmoothHash $i $j ($seed + 5)) - 0.5
                $idx = [int][Math]::Round((ClampVal ($baseTone + $n * 0.7) 0 4))
                $c = $cols[$idx]
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

function Paint-Bricks($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 20, [bool]$warmGlowBottom = $false) {
    $cols = @($P_BRICK | ForEach-Object { HexColor $_ })
    $mort = HexColor $P_MORTAR
    $mortD = HexColor "#47403b"
    $glowCol = HexColor "#e07136"
    for ($j = 0; $j -lt $rh; $j++) {
        $row = [int][Math]::Floor($j / 3)
        $ly  = $j % 3
        $off = ($row % 2) * 3
        for ($i = 0; $i -lt $rw; $i++) {
            $bx = [int][Math]::Floor(($i + $off) / 6)
            $lx = ($i + $off) % 6
            if ($ly -eq 2 -or $lx -eq 5) {
                $c = if ($j -eq $rh - 1) { $mortD } else { $mort }
            } else {
                $h = Hash2D $bx $row $seed
                $t = 1.7 + $h * 1.6
                if ($ly -eq 0) { $t += 0.55 }
                if ($lx -eq 0) { $t += 0.25 }
                if ($lx -eq 4) { $t -= 0.45 }
                if ($j -eq $rh - 1) { $t -= 0.5 }
                $t += ((SmoothHash $i $j ($seed + 13)) - 0.5) * 0.7
                $idx = [int][Math]::Round((ClampVal $t 0 4))
                $c = $cols[$idx]
                if ($warmGlowBottom -and $j -ge ($rh - 2) -and $i -ge 1 -and $i -le ($rw - 2)) {
                    $c = if ((($i + $j) % 3) -eq 0) { $glowCol } else { $cols[4] }
                }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

function Paint-ClaySoot($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$sootTop = $true, [bool]$warmRim = $false, [int]$seed = 30) {
    $clay = @($P_CLAY | ForEach-Object { HexColor $_ })
    $soot = @($P_SOOT | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
        for ($i = 0; $i -lt $rw; $i++) {
            $u = if ($rw -gt 1) { $i / [double]($rw - 1) } else { 0.5 }
            $n = (SmoothHash $i $j $seed) - 0.5
            $val = 2.1 + (0.5 - $v) * 0.45 + (0.5 - $u) * 0.2 + $n * 1.15
            if ($i -eq 0 -or $j -eq 0) { $val += 0.45 }
            if ($i -eq ($rw - 1) -or $j -eq ($rh - 1)) { $val -= 0.65 }
            if ($sootTop -and $j -le 2) {
                $st = ClampVal (1.2 + $j * 0.8 + $n * 1.1) 0 4
                $c = $soot[[int][Math]::Round($st)]
            } else {
                $idx = [int][Math]::Round((ClampVal $val 0 4))
                $c = $clay[$idx]
            }
            if ($warmRim -and $j -eq 0 -and $i -ge 2 -and $i -le ($rw - 3)) {
                $c = HexColor "#cf6e34"
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

function Paint-IronBand($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 40) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_IRON -seed $seed -softBevel $true -diagSheen $false
    $rvHi = HexColor "#8e99ad"
    $rvDk = HexColor "#1b1e24"
    if ($rh -ge 2 -and $rw -ge 4) {
        $step = if ($rw -ge 10) { 4 } else { 3 }
        for ($i = 1; $i -lt ($rw - 1); $i += $step) {
            Set-Px $bmp ($rx + $i) $ry $rvHi
            Set-Px $bmp ($rx + $i) ($ry + 1) $rvDk
        }
    }
}

function Paint-Molten($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$lit, [int]$seed = 80) {
    if (-not $lit) {
        Paint-JappaPlate $bmp $rx $ry $rw $rh $P_ASH -seed $seed -softBevel $false -diagSheen $false
        $em = HexColor "#3b221a"
        for ($j = 1; $j -lt ($rh - 1); $j += 2) {
            for ($i = 1; $i -lt ($rw - 1); $i += 3) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $em
            }
        }
        return
    }
    $cols = @($P_LAVA | ForEach-Object { HexColor $_ })
    $cx = ($rw - 1) / 2.0
    $cy = ($rh - 1) / 2.0
    $maxD = [Math]::Max(1.0, [Math]::Sqrt($cx*$cx + $cy*$cy))
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $d = [Math]::Sqrt(($i - $cx)*($i - $cx)*0.85 + ($j - $cy)*($j - $cy)) / $maxD
            $swirl = [Math]::Sin($i * 0.7 + $j * 0.5) * 0.35 + ((SmoothHash $i $j $seed) - 0.5) * 1.1
            $val = 4.1 - $d * 2.9 + $swirl
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
        }
    }
}

function Paint-HearthFire($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$lit) {
    if (-not $lit) {
        Paint-Molten $bmp $rx $ry $rw $rh $false 88
        return
    }
    $cols = @($P_LAVA | ForEach-Object { HexColor $_ })
    $darkBack = HexColor "#3d120a"
    for ($j = 0; $j -lt $rh; $j++) {
        # Hotter at bottom/center, darker ember vault at top
        $v = $j / [double][Math]::Max(1, ($rh - 1)) # 0=top, 1=bottom
        for ($i = 0; $i -lt $rw; $i++) {
            $u = ($i - ($rw - 1)/2.0) / [Math]::Max(1.0, ($rw - 1)/2.0)
            $t = $v * 4.2 - $u*$u * 1.7 + ((SmoothHash $i $j 99) - 0.5) * 1.2
            if ($t -lt -0.2) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $darkBack
            } else {
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $t 0 4))]
            }
        }
    }
}

function Paint-BloomeryAtlas([bool]$lit, [string]$outPath) {
    $bmp = New-Atlas 128 128

    # Row 0 (y=0..34): Cobblestone base top/bottom & side strips
    Paint-Cobble $bmp 0 0 32 32 11         # [0,0, 32x32] plinth_top (16x16)
    Paint-Cobble $bmp 34 0 32 4 12         # [34,0, 32x4] plinth_side (16x2)
    Paint-Cobble $bmp 34 6 30 28 13        # [34,6, 30x28] plinth_step_top (15x14)
    Paint-Cobble $bmp 68 0 30 4 14         # [68,0, 30x4] plinth_step_side (15x2)
    Paint-Cobble $bmp 68 6 24 24 15        # [68,6, 24x24] unused reserve/cobble patch
    Paint-Cobble $bmp 100 0 20 20 16       # [100,0, 20x20] brick/stone spout curbs etc.

    # Row 1 (y=36..56): Bricks (hearth walls, piers, back, lintel, arch)
    Paint-Bricks $bmp 0 36 20 12 21 $lit   # [0,36, 20x12] hearth side 10x6
    Paint-Bricks $bmp 22 36 20 12 22 $lit  # [22,36, 20x12] hearth back 10x6
    Paint-Bricks $bmp 44 36 12 12 23 $false # [44,36, 12x12] hearth pier 6x6
    Paint-Bricks $bmp 58 36 20 6 24 $false  # [58,36, 20x6] hearth top/lintel 10x3
    Paint-Bricks $bmp 80 36 16 10 25 $lit   # [80,36, 16x10] arch bricks / voussoirs
    Paint-Bricks $bmp 98 36 20 20 26 $false # [98,36, 20x20] hearth flat caps 10x10

    # Row 2 (y=58..78): Clay / Terracotta shaft & soot crown
    Paint-ClaySoot $bmp 0 58 18 10 $false $false 31   # [0,58, 18x10] lower clay waist 9x5
    Paint-ClaySoot $bmp 20 58 16 10 $false $false 32  # [20,58, 16x10] upper clay shaft 8x5
    Paint-ClaySoot $bmp 38 58 18 6 $true $lit 33      # [38,58, 18x6] flared soot crown 9x3
    Paint-ClaySoot $bmp 58 58 18 18 $false $false 34  # [58,58, 18x18] clay top/slopes 9x9
    Paint-ClaySoot $bmp 78 58 16 16 $true $lit 35     # [78,58, 16x16] crown top / soot rim 8x8
    Paint-ClaySoot $bmp 96 58 20 8 $false $false 36   # [96,58, 20x8] tapered clay cheek panels

    # Row 3 (y=80..98): Iron bands, flange, tuyere pipe, oak paddles, leather bellows
    Paint-IronBand $bmp 0 80 24 4 41                  # [0,80, 24x4] iron band 12x2
    Paint-IronBand $bmp 26 80 24 8 42                 # [26,80, 24x8] iron collar / flange
    Paint-JappaPlate $bmp 52 80 12 12 $P_IRON -seed 43 -rivets $true # [52,80, 12x12] flange / pipe
    Paint-JappaPlate $bmp 66 80 16 12 $P_OAK -seed 51 -woodGrain $true -softBevel $true # [66,80, 16x12] bellows oak boards
    Paint-JappaPlate $bmp 84 80 16 12 $P_LEATHER -seed 61 -softBevel $true -diagSheen $false # [84,80, 16x12] leather pleats
    # Draw smooth painterly accordion pleat ridges onto leather bellows patch [84,80, 16x12]
    $ldk = HexColor "#472718"
    $lmd = HexColor "#6e4026"
    $lhi = HexColor "#995f3c"
    for ($i = 0; $i -lt 16; $i++) {
        for ($j = 0; $j -lt 12; $j++) {
            $pcol = switch ($i % 3) { 0 { $ldk } 1 { $lhi } default { $lmd } }
            Set-Px $bmp (84 + $i) (80 + $j) $pcol
        }
    }
    Paint-JappaPlate $bmp 102 80 16 12 $P_COBBLE -seed 49 -softBevel $true # [102,80, 16x12] stone curb / spout sides

    # Row 4 (y=100..120): Molten core, hearth fire, pouring slag, glowing chimney throat
    Paint-HearthFire $bmp 0 100 12 12 $lit            # [0,100, 12x12] hearth fire 6x6
    Paint-Molten $bmp 14 100 16 16 $lit 82            # [14,100, 16x16] chimney throat / slag pool 8x8
    Paint-Molten $bmp 32 100 12 12 $lit 83            # [32,100, 12x12] spout slag 6x6
    Paint-JappaPlate $bmp 46 100 12 12 $P_IRON -seed 44 -rivets $false -aoBottom $true # [46,100, 12x12] iron spout tray
    Paint-JappaPlate $bmp 60 100 12 12 $P_BRICK -seed 28 -softBevel $true # [60,100, 12x12] arch bricks dark

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Build-BloomeryModel([bool]$lit, [string]$texName, [string]$outJson) {
    $elems = New-Object System.Collections.ArrayList
    $glowLight = if ($lit) { 15 } else { 0 }

    # Helper to make a box with uniform texture region sampling from [px,py] (exact 2px/vox!)
    function Add-Box($name, [double[]]$f, [double[]]$t, [int]$px, [int]$py, $rot = $null, [int]$light = 0, [double]$inflate = 0.0) {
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
        [void]$elems.Add((Make-Elem -name $name -from $f -to $t -faces $faces -rot $rot -light $light -inflate $inflate))
    }

    # --- 1. Stepped Cobblestone Plinth Base (y = 0..3) ---
    [void]$elems.Add((Make-Elem "plinth_base" @(0,0,0) @(16,1.5,16) ([ordered]@{
        north = FaceObj (Make-UV 34 0 32 3)
        south = FaceObj (Make-UV 34 0 32 3)
        east  = FaceObj (Make-UV 34 0 32 3)
        west  = FaceObj (Make-UV 34 0 32 3)
        up    = FaceObj (Make-UV 0 0 32 32)
        down  = FaceObj (Make-UV 0 0 32 32)
    })))
    # Upper stepped cobble terrace under hearth & bellows (leaves notch for pouring spout!)
    [void]$elems.Add((Make-Elem "plinth_step_main" @(0.5,1.5,2) @(15.5,3,13.5) ([ordered]@{
        north = FaceObj (Make-UV 68 0 30 3)
        south = FaceObj (Make-UV 68 0 30 3)
        east  = FaceObj (Make-UV 68 0 23 3)
        west  = FaceObj (Make-UV 68 0 23 3)
        up    = FaceObj (Make-UV 34 6 30 23)
        down  = FaceObj (Make-UV 34 6 30 23)
    })))
    # Front stone wings framing the slag trough
    Add-Box "plinth_wing_w" @(0.5,1.5,0.5) @(3.5,3,2) 68 0
    Add-Box "plinth_wing_e" @(8.5,1.5,0.5) @(15.5,3,2) 68 0
    # Trough side stone curbs & floor lip
    Add-Box "spout_curb_w" @(3.5,1.5,0.5) @(4.5,3,2) 102 80
    Add-Box "spout_curb_e" @(7.5,1.5,0.5) @(8.5,3,2) 102 80
    Add-Box "spout_tray_floor" @(4.5,1.5,0.5) @(7.5,2,2) 46 100
    # Front iron slag drip lip
    Add-Box "spout_lip_edge" @(4,1,0) @(8,1.5,0.5) 46 100

    # --- 2. Fired-Brick Hearth Chamber (x=1..11, y=3..8.5, z=2..12) ---
    # Left (west) & Right (east) brick piers
    [void]$elems.Add((Make-Elem "hearth_w" @(1,3,2) @(4,8.5,12) ([ordered]@{
        north = FaceObj (Make-UV 44 36 6 11)
        south = FaceObj (Make-UV 44 36 6 11)
        east  = FaceObj (Make-UV 0 36 20 11)
        west  = FaceObj (Make-UV 0 36 20 11)
        up    = FaceObj (Make-UV 98 36 6 20)
        down  = FaceObj (Make-UV 98 36 6 20)
    })))
    [void]$elems.Add((Make-Elem "hearth_e" @(8,3,2) @(11,8.5,12) ([ordered]@{
        north = FaceObj (Make-UV 44 36 6 11)
        south = FaceObj (Make-UV 44 36 6 11)
        east  = FaceObj (Make-UV 0 36 20 11)
        west  = FaceObj (Make-UV 0 36 20 11)
        up    = FaceObj (Make-UV 98 36 6 20)
        down  = FaceObj (Make-UV 98 36 6 20)
    })))
    # Back wall & upper lintel bridge
    [void]$elems.Add((Make-Elem "hearth_back" @(4,3,6.5) @(8,8.5,12) ([ordered]@{
        north = FaceObj (Make-UV 22 36 8 11)
        south = FaceObj (Make-UV 22 36 8 11)
        up    = FaceObj (Make-UV 98 36 8 11)
        down  = FaceObj (Make-UV 98 36 8 11)
    })))
    [void]$elems.Add((Make-Elem "hearth_lintel" @(4,6.5,2) @(8,8.5,6.5) ([ordered]@{
        north = FaceObj (Make-UV 58 36 8 4)
        south = FaceObj (Make-UV 58 36 8 4)
        up    = FaceObj (Make-UV 98 36 8 9)
        down  = FaceObj (Make-UV 58 36 8 9)
    })))

    # --- 3. Sculpted Brick Hearth Arch (clean stepped Roman arch + keystone!) ---
    Add-Box "arch_jamb_w" @(3,3,1.5) @(4,6.5,2) 80 36
    Add-Box "arch_jamb_e" @(8,3,1.5) @(9,6.5,2) 80 36
    Add-Box "arch_spandrel_w" @(3.5,5.5,1.5) @(4.5,7,2) 80 36
    Add-Box "arch_spandrel_e" @(7.5,5.5,1.5) @(8.5,7,2) 80 36
    Add-Box "arch_haunch_w" @(4,6.5,1.5) @(5,7.5,2) 80 36
    Add-Box "arch_haunch_e" @(7,6.5,1.5) @(8,7.5,2) 80 36
    Add-Box "arch_keystone" @(5,6.5,1) @(7,8,2) 80 36

    # --- 4. Glowing Hearth Core & Pouring Molten Slag ---
    [void]$elems.Add((Make-Elem "hearth_fire" @(4,2.5,4.5) @(8,6.5,5.5) ([ordered]@{
        north = FaceObj (Make-UV 0 100 8 8)
    }) -light $glowLight))
    [void]$elems.Add((Make-Elem "slag_pool" @(4.5,2,1.5) @(7.5,2.5,4.5) ([ordered]@{
        north = FaceObj (Make-UV 32 100 6 1)
        up    = FaceObj (Make-UV 32 100 6 6)
    }) -light $glowLight))
    # Continuous pouring lava cascade over the front trough & lip!
    [void]$elems.Add((Make-Elem "slag_channel" @(4.5,2,0.5) @(7.5,2.5,1.5) ([ordered]@{
        north = FaceObj (Make-UV 32 100 6 1)
        east  = FaceObj (Make-UV 32 100 2 1)
        west  = FaceObj (Make-UV 32 100 2 1)
        up    = FaceObj (Make-UV 32 100 6 2)
    }) -light $glowLight))
    [void]$elems.Add((Make-Elem "slag_lip_pour" @(5,1.5,0) @(7,2.5,0.5) ([ordered]@{
        north = FaceObj (Make-UV 32 100 4 2)
        east  = FaceObj (Make-UV 32 100 1 2)
        west  = FaceObj (Make-UV 32 100 1 2)
        up    = FaceObj (Make-UV 32 100 4 1)
    }) -light $glowLight))
    [void]$elems.Add((Make-Elem "slag_drop" @(5,1,-0.5) @(7,2,0) ([ordered]@{
        north = FaceObj (Make-UV 32 100 4 2)
        east  = FaceObj (Make-UV 32 100 1 2)
        west  = FaceObj (Make-UV 32 100 1 2)
        up    = FaceObj (Make-UV 32 100 4 1)
        down  = FaceObj (Make-UV 32 100 4 1)
    }) -light $glowLight))

    # --- 5. Lower Riveted Iron Strap Band around Brick Hearth (y=8..9) ---
    Add-Box "iron_band_lo_n" @(0.5,8,1.5) @(11.5,9,2) 0 80
    Add-Box "iron_band_lo_s" @(0.5,8,12) @(11.5,9,12.5) 0 80
    Add-Box "iron_band_lo_w" @(0.5,8,2) @(1,9,12) 0 80
    Add-Box "iron_band_lo_e" @(11,8,2) @(11.5,9,12) 0 80

    # --- 6. Tapered Terracotta / Clay Chimney Shaft (y=8.5..14.5) ---
    # Lower clay waist (8x3.5x8)
    [void]$elems.Add((Make-Elem "clay_waist" @(2,8.5,3) @(10,12,11) ([ordered]@{
        north = FaceObj (Make-UV 0 58 16 7)
        south = FaceObj (Make-UV 0 58 16 7)
        east  = FaceObj (Make-UV 0 58 16 7)
        west  = FaceObj (Make-UV 0 58 16 7)
        up    = FaceObj (Make-UV 58 58 16 16)
    })))
    # Sloped clay buttress cheeks leaning inward on all 4 sides (22.5° taper, trimmed inside corners!)
    Add-Box "clay_slope_n" @(2.5,8.5,2.5) @(9.5,12,3.5) 96 58 -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(6, 8.5, 3) }) -inflate (-0.008)
    Add-Box "clay_slope_s" @(2.5,8.5,10.5) @(9.5,12,11.5) 96 58 -rot ([ordered]@{ angle = -22.5; axis = "x"; origin = @(6, 8.5, 11) }) -inflate (-0.008)
    Add-Box "clay_slope_w" @(1.5,8.5,3.5) @(2.5,12,10.5) 96 58 -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(2, 8.5, 7) }) -inflate (-0.008)
    Add-Box "clay_slope_e" @(9.5,8.5,3.5) @(10.5,12,10.5) 96 58 -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(10, 8.5, 7) }) -inflate (-0.008)

    # Upper tapered clay chimney neck (7x2x7)
    [void]$elems.Add((Make-Elem "clay_neck" @(2.5,12,3.5) @(9.5,14,10.5) ([ordered]@{
        north = FaceObj (Make-UV 20 58 14 4)
        south = FaceObj (Make-UV 20 58 14 4)
        east  = FaceObj (Make-UV 20 58 14 4)
        west  = FaceObj (Make-UV 20 58 14 4)
        up    = FaceObj (Make-UV 58 58 14 14)
    })))
    # Middle iron band around waist/neck junction (y=11.5..12.5)
    Add-Box "iron_band_mid_n" @(2,11.5,2.5) @(10,12.5,3.5) 0 80
    Add-Box "iron_band_mid_s" @(2,11.5,10.5) @(10,12.5,11.5) 0 80
    Add-Box "iron_band_mid_w" @(1.5,11.5,3) @(2.5,12.5,11) 0 80
    Add-Box "iron_band_mid_e" @(9.5,11.5,3) @(10.5,12.5,11) 0 80

    # --- 7. Stepped Soot-Darkened Chimney Crown (y=14.5..16) ---
    Add-Box "crown_n" @(2,14.5,3) @(10,16,4) 38 58
    Add-Box "crown_s" @(2,14.5,10) @(10,16,11) 38 58
    Add-Box "crown_w" @(2,14.5,4) @(3,16,10) 38 58
    Add-Box "crown_e" @(9,14.5,4) @(10,16,10) 38 58
    # Upper crown collar iron strip
    Add-Box "iron_band_hi_n" @(2,14,3) @(10,14.5,3.5) 0 80
    Add-Box "iron_band_hi_s" @(2,14,10.5) @(10,14.5,11) 0 80
    Add-Box "iron_band_hi_w" @(2,14,3.5) @(2.5,14.5,10.5) 0 80
    Add-Box "iron_band_hi_e" @(9.5,14,3.5) @(10,14.5,10.5) 0 80
    # Chimney throat glowing ember floor
    [void]$elems.Add((Make-Elem "chimney_ember" @(3,14.5,4) @(9,15,10) ([ordered]@{
        up = FaceObj (Make-UV 14 100 12 12)
    }) -light $glowLight))

    # --- 8. East-Side Iron Tuyere Pipe & Angled Leather-and-Oak Bellows (+X side!) ---
    # Bolted iron flange plate on brick wall
    Add-Box "tuyere_flange" @(11,4.5,5) @(11.5,7.5,9) 52 80
    # Square iron nozzle pipe + collar
    Add-Box "tuyere_pipe" @(11.5,5,6) @(13,6.5,7.5) 52 80
    Add-Box "tuyere_collar" @(12.5,4.5,5.5) @(13.5,7,8.5) 26 80 -inflate (-0.008)
    # Angled upper oak bellows paddle board (fans up outward!)
    Add-Box "bellows_oak_top" @(13,6.5,5) @(16,7,9) 66 80 -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(13, 6.5, 7) }) -inflate (-0.008)
    # Angled lower oak bellows paddle board (fans down outward!)
    Add-Box "bellows_oak_bot" @(13,5,5) @(16,5.5,9) 66 80 -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(13, 5.5, 7) }) -inflate (-0.008)
    # Pleated leather bellows accordion core wedges
    Add-Box "bellows_leather_1" @(13,5.5,5.5) @(15.5,6.5,8.5) 84 80
    Add-Box "bellows_leather_2" @(14,5,5.5) @(15.5,7,8.5) 84 80 -inflate (-0.008)
    # Oak bellows handle grip on top paddle
    Add-Box "bellows_handle_top" @(15,7,6.5) @(16,7.5,7.5) 66 80 -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(13, 6.5, 7) }) -inflate (-0.008)
    # Small timber trestle support under the bellows elbow
    Add-Box "bellows_support" @(12,3,6) @(13.5,5,8) 66 80

    $model = [ordered]@{
        parent = "minecraft:block/block"
        textures = [ordered]@{
            particle = "minecraft:block/bricks"
            "0"      = "tomyen:block/$texName"
        }
        elements = $elems.ToArray()
    }

    $label = if ($lit) { "bloomery_lit" } else { "bloomery" }
    Audit-Model $model $label
    $json = $model | ConvertTo-Json -Depth 10
    [System.IO.File]::WriteAllText($outJson, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outJson ($($elems.Count) cubes)"
}

Paint-BloomeryAtlas $false (Join-Path $TexOutDir "bloomery_atlas.png")
Paint-BloomeryAtlas $true  (Join-Path $TexOutDir "bloomery_lit_atlas.png")

Build-BloomeryModel $false "bloomery_atlas"     (Join-Path $ModOutDir "bloomery.json")
Build-BloomeryModel $true  "bloomery_lit_atlas" (Join-Path $ModOutDir "bloomery_lit.json")
