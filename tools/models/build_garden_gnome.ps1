# ==============================================================================
# Build script for TOMYEN block: garden_gnome
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# Note: preserve exact display transforms from before/models/block/garden_gnome.json.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone hue-shifted Mojang Jappa ceramic & garden palettes
$P_HAT_RED    = @("#5c181e", "#8a252b", "#ba3838", "#de5b4e", "#f59684")
$P_TUNIC_BLUE = @("#1b2e52", "#28467a", "#3a64a6", "#5889cc", "#8ab6ed")
$P_BEARD      = @("#8c92a1", "#b0b6c4", "#cfd4de", "#e6e9f0", "#f7f9fc")
$P_SKIN       = @("#9e6b58", "#c28c74", "#deb096", "#f0cab2", "#fae1cf")
$P_NOSE       = @("#8a3936", "#b8544b", "#d97366", "#ed988a", "#fabcb0")
$P_LEATHER    = @("#2b1c12", "#452e1e", "#63432c", "#825a3c", "#a37552")
$P_TROUSER    = @("#2e3138", "#444954", "#5c6370", "#78808f", "#98a1b0")
$P_CUFF       = @("#827d70", "#a6a090", "#c7c0ae", "#e0dac8", "#f2ede0")
$P_STONE_BASE = @("#383d42", "#50565c", "#6b7278", "#888f96", "#a8afb5")
$P_MOSS       = @("#283d1c", "#3d5e27", "#568036", "#73a148", "#97c464")
$P_BRASS      = @("#664412", "#996b1f", "#c99632", "#e8c058", "#fae08c")

function Paint-BeardFur($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 31) {
    $cols = @($P_BEARD | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
            $strand = [Math]::Sin($i * 2.1 + (SmoothHash $i ([int]($j / 2)) $seed) * 1.6) * 0.75
            $val = 2.65 - $v * 0.9 + $strand + ((SmoothHash $i $j ($seed + 5)) - 0.5) * 0.7
            if ($j -eq 0) { $val += 0.35 }
            if ($j -eq ($rh - 1)) { $val -= 0.45 }
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

function Paint-MossyStone($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 41) {
    $stone = @($P_STONE_BASE | ForEach-Object { HexColor $_ })
    $moss  = @($P_MOSS | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $v = if ($rh -gt 1) { $j / [double]($rh - 1) } else { 0.5 }
            $val = 2.15 + (0.5 - $v) * 0.6 + ((SmoothHash ([int]($i / 2)) $j $seed) - 0.5) * 1.4
            # Soft stone brick joint every ~7px
            if (($j % 7 -eq 6) -or ((($i + ([int]($j / 7)) * 4) % 9) -eq 8)) { $val -= 0.9 }
            if ($j -eq 0 -or $i -eq 0) { $val += 0.4 }
            if ($j -eq ($rh - 1)) { $val -= 0.7 }
            $idx = [int][Math]::Round((ClampVal $val 0 4))
            $c = $stone[$idx]
            # Clumped garden moss creeping along edges/patches
            $mn = (SmoothHash ([int]($i / 2)) ([int]($j / 2)) ($seed + 77)) * 0.7 + (SmoothHash $i $j ($seed + 19)) * 0.3
            if ($mn -gt 0.61 -or ($j -le 1 -and $mn -gt 0.52)) {
                $mIdx = [int][Math]::Round((ClampVal (($mn - 0.48) * 9.0 + (0.5 - $v) * 0.8) 0 4))
                $c = $moss[$mIdx]
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

function Paint-GardenGnomeAtlas([string]$outPath) {
    $bmp = New-Atlas 128 128

    # (0,0 48x32): Glossy crimson ceramic hat glaze (smooth conical glaze, NO boxy bevel frame!)
    Paint-JappaPlate $bmp 0 0 48 32 $P_HAT_RED -seed 11 -diagSheen $true -softBevel $false -aoBottom $true
    # Subtle soft horizontal glaze bands for sculpted conical highlight
    for ($i = 0; $i -lt 48; $i++) {
        $sheenBand = [Math]::Sin($i * 0.45)
        if ($sheenBand -gt 0.55) {
            Set-Px $bmp $i 1 (HexColor $P_HAT_RED[4])
            Set-Px $bmp $i 2 (HexColor $P_HAT_RED[3])
        }
    }

    # (48,0 40x32): Cobalt blue ceramic tunic glaze with subtle vertical fold cues (no boxy frame!)
    Paint-JappaPlate $bmp 48 0 40 32 $P_TUNIC_BLUE -seed 22 -diagSheen $true -softBevel $false
    for ($j = 1; $j -lt 31; $j++) {
        Set-Px $bmp 53 $j (HexColor $P_TUNIC_BLUE[1])
        Set-Px $bmp 60 $j (HexColor $P_TUNIC_BLUE[3])
        Set-Px $bmp 67 $j (HexColor $P_TUNIC_BLUE[1])
    }

    # (88,0 40x32): Sculpted bushy white beard & mustache fur
    Paint-BeardFur $bmp 88 0 40 32 -seed 31

    # (0,32 32x24): Mossy weathered cobblestone pedestal
    Paint-MossyStone $bmp 0 32 32 24 -seed 41

    # (32,32 24x16): Lush garden moss tufts
    Paint-JappaPlate $bmp 32 32 24 16 $P_MOSS -seed 51 -diagSheen $false -softBevel $true

    # (56,32 24x24): Peach glazed ceramic skin (head sides, ears, hands)
    Paint-JappaPlate $bmp 56 32 24 24 $P_SKIN -seed 61 -diagSheen $true -softBevel $true

    # (80,32 16x16): Rosy coral-red button nose glaze with crisp highlight
    Paint-JappaPlate $bmp 80 32 16 16 $P_NOSE -seed 71 -diagSheen $true -softBevel $true
    Set-Px $bmp 81 33 (HexColor $P_NOSE[4])
    Set-Px $bmp 82 33 (HexColor $P_NOSE[4])

    # (96,32 32x24): Saddle-brown leather (belt & sturdy boots)
    Paint-JappaPlate $bmp 96 32 32 24 $P_LEATHER -seed 81 -diagSheen $false -softBevel $true -aoBottom $true

    # (0,56 24x16): Slate-brown corduroy trousers
    Paint-JappaPlate $bmp 0 56 24 16 $P_TROUSER -seed 91 -diagSheen $false -softBevel $true

    # (24,56 16x16): Brushed brass metal (buckle sides)
    Paint-JappaPlate $bmp 24 56 16 16 $P_BRASS -seed 101 -diagSheen $true -softBevel $true

    # (40,56 16x16): Cream linen sleeve cuffs
    Paint-JappaPlate $bmp 40 56 16 16 $P_CUFF -seed 111 -diagSheen $false -softBevel $true

    # (56,56 6x5): Dedicated front face tile (3.0 x 2.5 voxels = 6 x 5 px)
    Paint-JappaPlate $bmp 56 56 6 5 $P_SKIN -seed 63 -diagSheen $false -softBevel $false
    # Subtle hat-brim shadow on top row
    for ($i = 0; $i -lt 6; $i++) { Set-Px $bmp (56 + $i) 56 (HexColor $P_SKIN[1]) }
    # White brow tufts at y=57, clear twinkling eyes at y=58..59? Put eyes crisp at y=58 with white sparkle + rosy cheeks!
    Set-Px $bmp 57 57 (HexColor $P_BEARD[3]); Set-Px $bmp 60 57 (HexColor $P_BEARD[3])
    Set-Px $bmp 57 58 (HexColor "#161b29"); Set-Px $bmp 60 58 (HexColor "#161b29")
    Set-Px $bmp 57 59 (HexColor "#161b29"); Set-Px $bmp 60 59 (HexColor "#161b29")
    # Rosy ceramic cheeks flanking eyes
    Set-Px $bmp 56 59 (HexColor $P_NOSE[3]); Set-Px $bmp 61 59 (HexColor $P_NOSE[3])
    # Soft warm nose bridge highlight
    Set-Px $bmp 58 58 (HexColor $P_SKIN[4]); Set-Px $bmp 59 58 (HexColor $P_SKIN[3])

    # (64,56 4x4): Dedicated brass belt buckle front tile (2.0 x 2.0? No, 1.5 x 1.5 = 3x3 px)
    Set-Px $bmp 64 56 (HexColor $P_BRASS[4]); Set-Px $bmp 65 56 (HexColor $P_BRASS[3]); Set-Px $bmp 66 56 (HexColor $P_BRASS[2])
    Set-Px $bmp 64 57 (HexColor $P_BRASS[3]); Set-Px $bmp 65 57 (HexColor $P_LEATHER[0]); Set-Px $bmp 66 57 (HexColor $P_BRASS[1])
    Set-Px $bmp 64 58 (HexColor $P_BRASS[2]); Set-Px $bmp 65 58 (HexColor $P_BRASS[1]); Set-Px $bmp 66 58 (HexColor $P_BRASS[0])

    # (72,56 32x16): Crimson hat brim with soft lower AO & glaze rim
    Paint-JappaPlate $bmp 72 56 32 16 $P_HAT_RED -seed 15 -diagSheen $true -aoBottom $true -softBevel $false
    # Soft bright specular band along brim top edge
    for ($i = 0; $i -lt 32; $i++) { Set-Px $bmp (72 + $i) 56 (HexColor $P_HAT_RED[3]) }

    # (0,72 32x20): Tunic hem / flared skirt with darker bottom AO trim
    Paint-JappaPlate $bmp 0 72 32 20 $P_TUNIC_BLUE -seed 25 -diagSheen $true -aoBottom $true -softBevel $false
    # Subtle cream/gold embroidered hem stripe near bottom
    for ($i = 0; $i -lt 32; $i++) {
        $hc = if ($i % 2 -eq 0) { HexColor $P_CUFF[2] } else { HexColor $P_TUNIC_BLUE[4] }
        Set-Px $bmp $i 80 $hc
    }

    # (32,72 16x16): Tiny garden toadstool cap / pebble accent (warm terracotta-red ceramic dot)
    Paint-JappaPlate $bmp 32 72 16 16 $P_HAT_RED -seed 125 -softBevel $true
    Set-Px $bmp 34 74 (HexColor "#f5efe1")
    Set-Px $bmp 39 76 (HexColor "#f5efe1")
    Set-Px $bmp 35 78 (HexColor "#f5efe1")

    # (48,72 24x16): Dark boot leather with sole shadow at bottom
    Paint-JappaPlate $bmp 48 72 24 16 $P_LEATHER -seed 85 -aoBottom $true -softBevel $true
    for ($i = 0; $i -lt 24; $i++) { Set-Px $bmp (48 + $i) 75 (HexColor $P_LEATHER[0]) }

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

$elems = New-Object System.Collections.ArrayList

function Add-GnomeBox {
    param(
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [int]$ox, [int]$oy,
        $rot = $null,
        [double]$inflate = 0.0,
        [int]$oxNorth = -1, [int]$oyNorth = -1,
        [int]$oxUp = -1, [int]$oyUp = -1
    )
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    $nOx = if ($oxNorth -ge 0) { $oxNorth } else { $ox }
    $nOy = if ($oyNorth -ge 0) { $oyNorth } else { $oy }
    $uOx = if ($oxUp -ge 0) { $oxUp } else { $ox }
    $uOy = if ($oyUp -ge 0) { $oyUp } else { $oy }

    $faces = [ordered]@{
        north = FaceObj (Make-UV $nOx $nOy $dx $dy)
        south = FaceObj (Make-UV $ox  $oy  $dx $dy)
        east  = FaceObj (Make-UV $ox  $oy  $dz $dy)
        west  = FaceObj (Make-UV $ox  $oy  $dz $dy)
        up    = FaceObj (Make-UV $uOx $uOy $dx $dz)
        down  = FaceObj (Make-UV $ox  $oy  $dx $dz)
    }
    [void]$elems.Add((Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -inflate $inflate))
}

# 1. MOSSY COBBLESTONE PEDESTAL BASE (y = 0 .. 1.5) — clean beveled octagon (no corner spikes!)
Add-GnomeBox "base_slab_main"  @(4.5, 0.0, 5.5) @(11.5, 1.0, 10.5)  0 32
Add-GnomeBox "base_slab_cross" @(5.5, 0.0, 4.5) @(10.5, 1.0, 11.5)  0 32 -inflate (-0.004)
Add-GnomeBox "base_bevel_nw"   @(5.0, 0.0, 5.0) @(7.0,  1.0, 7.0)   0 32 -rot @{ origin = @(6.0, 0.5, 6.0); axis = "y"; angle = 45 } -inflate (-0.012)
Add-GnomeBox "base_bevel_ne"   @(9.0, 0.0, 5.0) @(11.0, 1.0, 7.0)   0 32 -rot @{ origin = @(10.0, 0.5, 6.0); axis = "y"; angle = 45 } -inflate (-0.012)
Add-GnomeBox "base_bevel_sw"   @(5.0, 0.0, 9.0) @(7.0,  1.0, 11.0)  0 32 -rot @{ origin = @(6.0, 0.5, 10.0); axis = "y"; angle = 45 } -inflate (-0.012)
Add-GnomeBox "base_bevel_se"   @(9.0, 0.0, 9.0) @(11.0, 1.0, 11.0)  0 32 -rot @{ origin = @(10.0, 0.5, 10.0); axis = "y"; angle = 45 } -inflate (-0.012)
Add-GnomeBox "base_cap_main"   @(5.0, 1.0, 5.5) @(11.0, 1.5, 10.5)  0 32
Add-GnomeBox "base_cap_cross"  @(5.5, 1.0, 5.0) @(10.5, 1.5, 11.0)  0 32 -inflate (-0.004)
# Sculpted moss tufts & tiny garden toadstool accent
Add-GnomeBox "moss_tuft_fl"    @(4.75,1.0, 5.25) @(6.25, 1.5, 6.75) 32 32 -rot @{ origin = @(5.5, 1.25, 6.0); axis = "y"; angle = 22.5 } -inflate (-0.008)
Add-GnomeBox "moss_tuft_br"    @(9.75,1.0, 9.25) @(11.25,1.5,10.75) 32 32 -rot @{ origin = @(10.5, 1.25, 10.0); axis = "y"; angle = -22.5 } -inflate (-0.008)
Add-GnomeBox "shroom_stem"     @(10.0,1.0, 5.5) @(10.5, 2.0, 6.0)  40 56
Add-GnomeBox "shroom_cap"      @(9.5, 2.0, 5.0) @(11.0, 2.5, 6.5)  32 72 -inflate (-0.006)

# 2. STURDY LEATHER BOOTS & TROUSERS (y = 1.5 .. 3.5)
Add-GnomeBox "boot_r"          @(8.25,1.5, 6.75) @(9.75, 2.5, 9.25) 48 72
Add-GnomeBox "boot_r_toe"      @(8.25,1.5, 5.75) @(9.75, 2.5, 7.25) 96 32 -rot @{ origin = @(9.0, 2.0, 7.0); axis = "x"; angle = 22.5 } -inflate (-0.008)
Add-GnomeBox "trouser_r"       @(8.25,2.5, 7.25) @(9.75, 3.5, 8.75)  0 56
Add-GnomeBox "boot_l"          @(6.25,1.5, 6.75) @(7.75, 2.5, 9.25) 48 72
Add-GnomeBox "boot_l_toe"      @(6.25,1.5, 5.75) @(7.75, 2.5, 7.25) 96 32 -rot @{ origin = @(7.0, 2.0, 7.0); axis = "x"; angle = 22.5 } -inflate (-0.008)
Add-GnomeBox "trouser_l"       @(6.25,2.5, 7.25) @(7.75, 3.5, 8.75)  0 56

# 3. COBALT-BLUE TUNIC, FLARED HEM, LEATHER BELT & BRASS BUCKLE (y = 3.5 .. 7.5)
Add-GnomeBox "tunic_hem"       @(5.5, 3.5, 6.0) @(10.5, 4.5, 10.0)  0 72
Add-GnomeBox "tunic_belt"      @(5.5, 4.5, 6.0) @(10.5, 5.5, 10.0) 96 32 -inflate (-0.004)
Add-GnomeBox "belt_buckle"     @(7.25,4.25,5.5) @(8.75, 5.75,6.0)  24 56 -oxNorth 64 -oyNorth 56
Add-GnomeBox "tunic_body"      @(6.0, 5.5, 6.5) @(10.0, 7.5, 9.5)  48  0
# Tucked ceramic arms with angled sleeves, cream cuffs, and rosy hands
Add-GnomeBox "arm_r_sleeve"    @(9.5, 5.5, 7.0) @(11.0, 7.5, 9.0)  48  0 -rot @{ origin = @(10.0, 7.25, 8.0); axis = "z"; angle = 22.5 } -inflate (-0.008)
Add-GnomeBox "arm_r_cuff"      @(10.0,4.5, 7.0) @(11.5, 5.5, 9.0)  40 56 -rot @{ origin = @(10.0, 7.25, 8.0); axis = "z"; angle = 22.5 } -inflate (-0.006)
Add-GnomeBox "arm_r_hand"      @(10.0,4.0, 7.0) @(11.0, 5.0, 8.5)  56 32 -rot @{ origin = @(10.0, 7.25, 8.0); axis = "z"; angle = 22.5 } -inflate (-0.01)

Add-GnomeBox "arm_l_sleeve"    @(5.0, 5.5, 7.0) @(6.5,  7.5, 9.0)  48  0 -rot @{ origin = @(6.0, 7.25, 8.0); axis = "z"; angle = -22.5 } -inflate (-0.008)
Add-GnomeBox "arm_l_cuff"      @(4.5, 4.5, 7.0) @(6.0,  5.5, 9.0)  40 56 -rot @{ origin = @(6.0, 7.25, 8.0); axis = "z"; angle = -22.5 } -inflate (-0.006)
Add-GnomeBox "arm_l_hand"      @(5.0, 4.0, 7.0) @(6.0,  5.0, 8.5)  56 32 -rot @{ origin = @(6.0, 7.25, 8.0); axis = "z"; angle = -22.5 } -inflate (-0.01)

# 4. HEAD, EARS, ROSY NOSE, BUSHY BEARD & MUSTACHE (y = 7.0 .. 10.0)
Add-GnomeBox "head_main"       @(6.5, 7.5, 6.5) @(9.5, 10.0, 9.5)  56 32 -oxNorth 56 -oyNorth 56
Add-GnomeBox "ear_r"           @(9.5, 8.0, 7.5) @(10.0, 9.0, 8.5)  56 32
Add-GnomeBox "ear_l"           @(6.0, 8.0, 7.5) @(6.5,  9.0, 8.5)  56 32
Add-GnomeBox "nose_bulb"       @(7.25,7.5, 5.5) @(8.75, 8.5, 6.5)  80 32
Add-GnomeBox "brow_bar"        @(6.5, 9.5, 6.0) @(9.5, 10.0, 6.5)  88  0
# Lush multi-layer bushy white beard & full back hair collar
Add-GnomeBox "beard_back_hair" @(6.0, 7.0, 9.0) @(10.0,10.0,10.0)  88  0 -inflate (-0.004)
Add-GnomeBox "beard_upper"     @(6.0, 6.5, 6.0) @(10.0, 8.0, 7.5)  88  0 -inflate (-0.006)
Add-GnomeBox "beard_chest"     @(6.5, 5.5, 5.5) @(9.5,  7.0, 7.0)  88  0 -rot @{ origin = @(8.0, 7.0, 6.25); axis = "x"; angle = -22.5 } -inflate (-0.008)
Add-GnomeBox "beard_tip"       @(7.0, 4.5, 5.5) @(9.0,  6.0, 6.5)  88  0 -rot @{ origin = @(8.0, 6.0, 6.0); axis = "x"; angle = -22.5 } -inflate (-0.01)
Add-GnomeBox "mustache_r"      @(8.0, 7.0, 5.5) @(10.0, 8.0, 6.5)  88  0 -rot @{ origin = @(8.0, 7.75, 6.0); axis = "z"; angle = -22.5 } -inflate (-0.008)
Add-GnomeBox "mustache_l"      @(6.0, 7.0, 5.5) @(8.0,  8.0, 6.5)  88  0 -rot @{ origin = @(8.0, 7.75, 6.0); axis = "z"; angle = 22.5 } -inflate (-0.008)

# 5. TALL STEPPED POINTED CRIMSON CONICAL CAP (playful backward tilt!) (y = 9.5 .. 15.5)
Add-GnomeBox "hat_brim"        @(5.5, 9.5, 5.5) @(10.5,10.5,10.5)  72 56
Add-GnomeBox "hat_tier_1"      @(6.0,10.5, 6.0) @(10.0,12.0,10.0)   2  2
Add-GnomeBox "hat_tier_2"      @(6.5,11.5, 6.5) @(9.5, 13.5, 9.5)   6  2 -rot @{ origin = @(8.0, 11.75, 8.0); axis = "x"; angle = 22.5 } -inflate (-0.008)
Add-GnomeBox "hat_tier_3"      @(7.0,13.0, 7.0) @(9.0, 14.5, 9.0)  12  4 -rot @{ origin = @(8.0, 13.0, 8.5); axis = "x"; angle = 22.5 } -inflate (-0.01)
Add-GnomeBox "hat_tip"         @(7.5,14.0, 7.5) @(8.5, 15.5, 8.5)  16  2 -rot @{ origin = @(8.0, 14.25, 8.75); axis = "x"; angle = 45 } -inflate (-0.012)

$atlasPath = Join-Path $TexOutDir "garden_gnome_atlas.png"
Paint-GardenGnomeAtlas $atlasPath

# Preserve exact existing display transforms from before model
$beforeJson = Get-Content "C:\Users\unima\github\TOMYEN\docs\art-overhaul\before\models\block\garden_gnome.json" -Raw | ConvertFrom-Json

$model = [ordered]@{
    parent = "minecraft:block/block"
    ambientocclusion = $false
    textures = [ordered]@{
        "0"      = "tomyen:block/garden_gnome_atlas"
        particle = "tomyen:block/garden_gnome_atlas"
    }
    display = $beforeJson.display
    elements = @($elems)
}

Audit-Model $model "garden_gnome"

$outJsonPath = Join-Path $ModOutDir "garden_gnome.json"
$jsonText = $model | ConvertTo-Json -Depth 16
[System.IO.File]::WriteAllText($outJsonPath, $jsonText, (New-Object System.Text.UTF8Encoding($false)))
Write-Host "Wrote $outJsonPath ($($elems.Count) elements) and $atlasPath" -ForegroundColor Cyan
