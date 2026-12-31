# ==============================================================================
# Build script for TOMYEN block family: star_forge (star_forge, star_forge_lit)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa hue-shifted palettes
$P_OBS     = @("#181524", "#272338", "#3b3552", "#524a70", "#6e648f")
$P_SLATE   = @("#202233", "#31354d", "#474c6b", "#62698c", "#828ab0")
$P_BRASS   = @("#5c3d14", "#8a6020", "#ba8b32", "#e0b34c", "#fae08c")
$P_RUNE_ON = @("#125a70", "#1e96b0", "#3dd9eb", "#94faff", "#e6ffff")
$P_RUNE_OF = @("#162333", "#1e3247", "#2a4561", "#3a5c7d", "#4f789c")

function Paint-ObsidianRuneTop($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$lit, [int]$seed = 10) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_OBS -seed $seed -softBevel $true -diagSheen $false
    $rPal = if ($lit) { $P_RUNE_ON } else { $P_RUNE_OF }
    $runeMid = HexColor $rPal[2]
    $runeHi  = HexColor $rPal[3]
    $cx = [int]($rw / 2)
    $cy = [int]($rh / 2)
    # Crossed rune conduits connecting center crucible to cardinal edges & corners
    for ($i = 0; $i -lt $rw; $i++) {
        Set-Px $bmp ($rx + $i) ($ry + $cy) $(if ($i % 3 -eq 0) { $runeHi } else { $runeMid })
        Set-Px $bmp ($rx + $i) ($ry + $cy - 1) $runeMid
    }
    for ($j = 0; $j -lt $rh; $j++) {
        Set-Px $bmp ($rx + $cx) ($ry + $j) $(if ($j % 3 -eq 0) { $runeHi } else { $runeMid })
        Set-Px $bmp ($rx + $cx - 1) ($ry + $j) $runeMid
    }
    # Diagonal rune lines toward corner pillars
    $n = [Math]::Min($rw, $rh)
    for ($k = 1; $k -lt ($n - 1); $k++) {
        $col = if ($k % 4 -eq 0) { $runeHi } else { $runeMid }
        Set-Px $bmp ($rx + $k) ($ry + $k) $col
        Set-Px $bmp ($rx + $rw - 1 - $k) ($ry + $k) $col
    }
}

function Paint-RuneSide($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$lit, [int]$seed = 20) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_OBS -seed $seed -softBevel $true -diagSheen $false
    $rPal = if ($lit) { $P_RUNE_ON } else { $P_RUNE_OF }
    $runeMid = HexColor $rPal[2]
    $runeHi  = HexColor $rPal[3]
    $mid = [int]($rw / 2)
    for ($j = 0; $j -lt $rh; $j++) {
        Set-Px $bmp ($rx + $mid) ($ry + $j) $(if ($j -eq 0) { $runeHi } else { $runeMid })
    }
    # Flanking tiny rune drips
    if ($rw -ge 20) {
        foreach ($dx in @(-6, 6)) {
            $xx = $rx + $mid + $dx
            for ($j = 0; $j -lt $rh; $j++) {
                Set-Px $bmp $xx ($ry + $j) $runeMid
            }
        }
    }
}

function Paint-PillarShaft($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$lit, [int]$seed = 30) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_SLATE -seed $seed -softBevel $true -aoBottom $true -aoTop $true
    $rPal = if ($lit) { $P_RUNE_ON } else { $P_RUNE_OF }
    $runeMid = HexColor $rPal[2]
    $runeHi  = HexColor $rPal[3]
    $brD = HexColor $P_BRASS[0]
    $brM = HexColor $P_BRASS[2]
    # Center glowing carved pillar channel (subtle!)
    $cx = [int]($rw / 2)
    for ($j = 2; $j -lt ($rh - 2); $j++) {
        if (($j % 4) -ne 0) {
            Set-Px $bmp ($rx + $cx) ($ry + $j) $(if ($j % 3 -eq 0) { $runeHi } else { $runeMid })
        }
    }
    # Thin brass collar bands
    foreach ($by in @(3, ($rh - 4))) {
        if ($by -gt 0 -and $by -lt ($rh - 1)) {
            for ($i = 0; $i -lt $rw; $i++) {
                Set-Px $bmp ($rx + $i) ($ry + $by) $(if ($i -eq 0 -or $i -eq $rw - 1) { $brD } else { $brM })
            }
        }
    }
}

function Paint-BrassRing($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 40) {
    Paint-JappaPlate $bmp $rx $ry $rw $rh $P_BRASS -seed $seed -softBevel $true -diagSheen $false
    $tick = HexColor $P_BRASS[1]
    $hi   = HexColor $P_BRASS[4]
    # Subtle engraved astrolabe degree markings
    for ($i = 2; $i -lt ($rw - 1); $i += 3) {
        if ($rh -ge 2) {
            Set-Px $bmp ($rx + $i) $ry $hi
            if ($rh -ge 3) { Set-Px $bmp ($rx + $i) ($ry + 1) $tick }
        }
    }
}

function Paint-Crystal($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$lit) {
    $pal = if ($lit) { $P_RUNE_ON } else { $P_RUNE_OF }
    $cols = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        $v = 1.0 - ($j / [double][Math]::Max(1, ($rh - 1))) # 1=top, 0=bottom
        for ($i = 0; $i -lt $rw; $i++) {
            $u = [Math]::Abs(($i - ($rw - 1)/2.0) / [Math]::Max(1.0, ($rw - 1)/2.0))
            $val = 1.6 + $v * 2.6 - $u * 0.9 + ((SmoothHash $i $j 66) - 0.5) * 0.45
            if ($lit -and $j -le 2) { $val = [Math]::Max($val, 3.6) }
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

function Paint-StarPool($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$lit) {
    if (-not $lit) {
        Paint-GlowCore $bmp $rx $ry $rw $rh $P_RUNE_OF
        return
    }
    $cols = @($P_RUNE_ON | ForEach-Object { HexColor $_ })
    $cx = ($rw - 1) / 2.0
    $cy = ($rh - 1) / 2.0
    $maxD = [Math]::Max(1.0, [Math]::Sqrt($cx*$cx + $cy*$cy))
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $d = [Math]::Sqrt(($i - $cx)*($i - $cx) + ($j - $cy)*($j - $cy)) / $maxD
            $swirl = [Math]::Sin([Math]::Atan2($j - $cy, $i - $cx) * 4.0 + $d * 5.0) * 0.35
            $val = 4.4 - $d * 3.1 + $swirl + ((SmoothHash $i $j 77) - 0.5) * 0.5
            Set-Px $bmp ($rx + $i) ($ry + $j) $cols[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

function Paint-StarForgeAtlas([bool]$lit, [string]$outPath) {
    $bmp = New-Atlas 128 128

    # Row 0 (y=0..34): Obsidian plinth & terrace
    Paint-ObsidianRuneTop $bmp 0 0 32 32 $lit 11         # [0,0, 32x32] plinth base top (16x16)
    Paint-RuneSide $bmp 34 0 32 4 $lit 12               # [34,0, 32x4] plinth base side (16x2)
    Paint-ObsidianRuneTop $bmp 34 6 26 26 $lit 13       # [34,6, 26x26] upper terrace top (13x13)
    Paint-RuneSide $bmp 62 0 26 4 $lit 14               # [62,0, 26x4] upper terrace side (13x2)
    Paint-JappaPlate $bmp 62 6 24 24 $P_OBS -seed 15 -rivets $true # [62,6, 24x24] underside/generic obsidian
    Paint-JappaPlate $bmp 90 0 20 20 $P_SLATE -seed 16 -rivets $true # [90,0, 20x20] crucible outer wall

    # Row 1 (y=36..58): Pillars & caps & crystal spires
    Paint-PillarShaft $bmp 0 36 8 20 $lit 31            # [0,36, 8x20] pillar shaft (2x8.5 -> 4x17!)
    Paint-JappaPlate $bmp 10 36 12 12 $P_OBS -seed 32 -softBevel $true # [10,36, 12x12] pillar foot (3x1.5)
    Paint-JappaPlate $bmp 24 36 12 12 $P_BRASS -seed 33 -rivets $true  # [24,36, 12x12] brass cap (3x3)
    Paint-Crystal $bmp 38 36 12 12 $lit # [38,36, 12x12] crystal spire & tips
    Paint-JappaPlate $bmp 52 36 18 18 $P_SLATE -seed 34 -softBevel $true -aoBottom $true # [52,36, 18x18] crucible belly / bowl
    Paint-JappaPlate $bmp 72 36 20 8 $P_SLATE -seed 35 -rivets $true -aoTop $true # [72,36, 20x8] crucible rim walls

    # Row 2 (y=60..80): Brass astrolabe gimbal rings & trim
    Paint-BrassRing $bmp 0 60 24 4 41                   # [0,60, 24x4] long straight brass bars
    Paint-BrassRing $bmp 26 60 20 4 42                  # [26,60, 20x4] diagonal brass chords
    Paint-JappaPlate $bmp 48 60 14 14 $P_BRASS -seed 43 -softBevel $true # [48,60, 14x14] brass clamps/prongs
    Paint-StarPool $bmp 64 60 16 16 $lit                # [64,60, 16x16] swirling starlight crucible pool (8x8)
    Paint-JappaPlate $bmp 82 60 18 12 $P_OBS -seed 44 -rivets $true -aoBottom $true # [82,60, 18x12] pedestal collar

    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
}

function Build-StarForgeModel([bool]$lit, [string]$texName, [string]$outJson) {
    $elems = New-Object System.Collections.ArrayList
    $glowLight = if ($lit) { 15 } else { 0 }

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

    # --- 1. Stepped Obsidian & Rune Pedestal Plinth (y = 0..3) ---
    [void]$elems.Add((Make-Elem "plinth_base" @(0,0,0) @(16,1.5,16) ([ordered]@{
        north = FaceObj (Make-UV 34 0 32 3)
        south = FaceObj (Make-UV 34 0 32 3)
        east  = FaceObj (Make-UV 34 0 32 3)
        west  = FaceObj (Make-UV 34 0 32 3)
        up    = FaceObj (Make-UV 0 0 32 32)
        down  = FaceObj (Make-UV 0 0 32 32)
    })))
    [void]$elems.Add((Make-Elem "plinth_terrace" @(1.5,1.5,1.5) @(14.5,3,14.5) ([ordered]@{
        north = FaceObj (Make-UV 62 0 26 3)
        south = FaceObj (Make-UV 62 0 26 3)
        east  = FaceObj (Make-UV 62 0 26 3)
        west  = FaceObj (Make-UV 62 0 26 3)
        up    = FaceObj (Make-UV 34 6 26 26)
        down  = FaceObj (Make-UV 34 6 26 26)
    })))

    # --- 2. Four Heavy Corner Pillars + Brass Caps + 45°-Rotated Crystal Spires ---
    $corners = @(
        @{ id="nw"; x=0.0; z=0.0 },
        @{ id="ne"; x=13.0; z=0.0 },
        @{ id="sw"; x=0.0; z=13.0 },
        @{ id="se"; x=13.0; z=13.0 }
    )
    foreach ($c in $corners) {
        $cx = $c.x; $cz = $c.z; $id = $c.id
        $ox = $cx + 1.5; $oz = $cz + 1.5
        # Obsidian stepped foot
        Add-Box "foot_$id" @($cx,1.5,$cz) @(($cx+3),2.5,($cz+3)) 10 36
        # Carved slate/obsidian pillar shaft (2x8.5x2)
        Add-Box "pillar_$id" @(($cx+0.5),2.5,($cz+0.5)) @(($cx+2.5),11,($cz+2.5)) 0 36
        # Ornate burnished brass capital collar + 4 outer corner crown prongs
        Add-Box "cap_$id" @($cx,11,$cz) @(($cx+3),12,($cz+3)) 24 36
        Add-Box "prong_a_$id" @($cx,12,$cz)         @(($cx+0.5),13,($cz+0.5)) 48 60
        Add-Box "prong_b_$id" @(($cx+2.5),12,$cz)   @(($cx+3),13,($cz+0.5))   48 60
        Add-Box "prong_c_$id" @($cx,12,($cz+2.5))   @(($cx+0.5),13,($cz+3))   48 60
        Add-Box "prong_d_$id" @(($cx+2.5),12,($cz+2.5)) @(($cx+3),13,($cz+3)) 48 60
        # Rotated 45° glowing cyan crystal spire & tip
        Add-Box "spire_$id" @(($cx+0.75),12,($cz+0.75)) @(($cx+2.25),14.5,($cz+2.25)) 38 36 -rot ([ordered]@{ angle = 45; axis = "y"; origin = @($ox, 12, $oz) }) -light $glowLight -inflate (-0.008)
        Add-Box "tip_$id"   @(($cx+1.0),14.5,($cz+1.0)) @(($cx+2.0),16.0,($cz+2.0))   38 36 -rot ([ordered]@{ angle = 45; axis = "y"; origin = @($ox, 12, $oz) }) -light $glowLight -inflate (-0.008)
    }

    # --- 3. Deep Octagonal Forged Crucible Basin (centered at 8, 8, 8) ---
    Add-Box "crucible_pedestal" @(5.5,3,5.5) @(10.5,4.5,10.5) 82 60
    Add-Box "crucible_belly"    @(4.5,4.5,4.5) @(11.5,6.5,11.5) 52 36
    # Crucible outer octagonal walls (axis + 45° chamfered corners!)
    Add-Box "crucible_core" @(4.5,6.5,4.5) @(11.5,9.5,11.5) 52 36
    Add-Box "crucible_core_rot" @(4.5,6.5,4.5) @(11.5,9.5,11.5) 52 36 -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(8, 8, 8) }) -inflate (-0.008)
    # Upper rim lip framing the glowing starlight pool
    Add-Box "rim_n" @(4.5,9.5,3.5) @(11.5,11,4.5) 72 36
    Add-Box "rim_s" @(4.5,9.5,11.5) @(11.5,11,12.5) 72 36
    Add-Box "rim_w" @(3.5,9.5,4.5) @(4.5,11,11.5) 72 36
    Add-Box "rim_e" @(11.5,9.5,4.5) @(12.5,11,11.5) 72 36
    # Small brass crucible brackets at cardinal faces
    Add-Box "bracket_n" @(7.5,8.5,3) @(8.5,11,4) 48 60
    Add-Box "bracket_s" @(7.5,8.5,12) @(8.5,11,13) 48 60
    Add-Box "bracket_w" @(3,8.5,7.5) @(4,11,8.5) 48 60
    Add-Box "bracket_e" @(12,8.5,7.5) @(13,11,8.5) 48 60
    # Swirling Luminous Starlight Molten Pool!
    [void]$elems.Add((Make-Elem "starlight_pool" @(4.5,9.5,4.5) @(11.5,10.5,11.5) ([ordered]@{
        up = FaceObj (Make-UV 64 60 14 14)
    }) -light $glowLight))

    # --- 4. Horizontal Equatorial Brass Astrolabe Ring (y=7..8, seamless octagon!) ---
    Add-Box "eq_n" @(5.5,7,2.5) @(10.5,8,3.5) 0 60
    Add-Box "eq_s" @(5.5,7,12.5) @(10.5,8,13.5) 0 60
    Add-Box "eq_w" @(2.5,7,5.5) @(3.5,8,10.5) 0 60
    Add-Box "eq_e" @(12.5,7,5.5) @(13.5,8,10.5) 0 60
    Add-Box "eq_ne" @(9.0,7,4.0) @(14.0,8,5.0) 26 60 -rot ([ordered]@{ angle = -45; axis = "y"; origin = @(11.5, 7.5, 4.5) }) -inflate (-0.008)
    Add-Box "eq_nw" @(2.0,7,4.0) @(7.0,8,5.0) 26 60 -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(4.5, 7.5, 4.5) }) -inflate (-0.008)
    Add-Box "eq_se" @(9.0,7,11.0) @(14.0,8,12.0) 26 60 -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(11.5, 7.5, 11.5) }) -inflate (-0.008)
    Add-Box "eq_sw" @(2.0,7,11.0) @(7.0,8,12.0) 26 60 -rot ([ordered]@{ angle = -45; axis = "y"; origin = @(4.5, 7.5, 11.5) }) -inflate (-0.008)

    # --- 5. Vertical Intersecting Brass Astrolabe Gimbal Arches (XY & YZ, seamless!) ---
    # Arch 1 (XY plane, centered at 8, 8.5, 8; radius 5.0 -> top y=14, sides x=2.5..13.5)
    Add-Box "arc1_top" @(5.5,13.5,7.5) @(10.5,14.5,8.5) 0 60
    Add-Box "arc1_w"   @(2.5,6.0,7.5)  @(3.5,11.0,8.5)  0 60
    Add-Box "arc1_e"   @(12.5,6.0,7.5) @(13.5,11.0,8.5) 0 60
    Add-Box "arc1_ne"  @(9.0,11.75,7.5) @(14.0,12.75,8.5) 26 60 -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(11.5, 12.25, 8.0) }) -inflate (-0.008)
    Add-Box "arc1_nw"  @(2.0,11.75,7.5) @(7.0,12.75,8.5)  26 60 -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(4.5, 12.25, 8.0) }) -inflate (-0.008)
    Add-Box "arc1_se"  @(9.0,4.25,7.5)  @(14.0,5.25,8.5)  26 60 -rot ([ordered]@{ angle = 45; axis = "z"; origin = @(11.5, 4.75, 8.0) }) -inflate (-0.008)
    Add-Box "arc1_sw"  @(2.0,4.25,7.5)  @(7.0,5.25,8.5)   26 60 -rot ([ordered]@{ angle = -45; axis = "z"; origin = @(4.5, 4.75, 8.0) }) -inflate (-0.008)

    # Arch 2 (YZ plane, centered at 8, 8.5, 8; radius 5.0 -> top y=14, sides z=2.5..13.5)
    Add-Box "arc2_top" @(7.5,13.5,5.5) @(8.5,14.5,10.5) 0 60
    Add-Box "arc2_n"   @(7.5,6.0,2.5)  @(8.5,11.0,3.5)  0 60
    Add-Box "arc2_s"   @(7.5,6.0,12.5) @(8.5,11.0,13.5) 0 60
    Add-Box "arc2_un"  @(7.5,11.75,2.0) @(8.5,12.75,7.0)  26 60 -rot ([ordered]@{ angle = -45; axis = "x"; origin = @(8.0, 12.25, 4.5) }) -inflate (-0.008)
    Add-Box "arc2_us"  @(7.5,11.75,9.0) @(8.5,12.75,14.0) 26 60 -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(8.0, 12.25, 11.5) }) -inflate (-0.008)
    Add-Box "arc2_dn"  @(7.5,4.25,2.0)  @(8.5,5.25,7.0)   26 60 -rot ([ordered]@{ angle = 45; axis = "x"; origin = @(8.0, 4.75, 4.5) }) -inflate (-0.008)
    Add-Box "arc2_ds"  @(7.5,4.25,9.0)  @(8.5,5.25,14.0)  26 60 -rot ([ordered]@{ angle = -45; axis = "x"; origin = @(8.0, 4.75, 11.5) }) -inflate (-0.008)

    # Central Apex Starlight Keystone Jewel where both astrolabe rings intersect!
    Add-Box "apex_clasp" @(7,13.5,7) @(9,15,9) 48 60
    Add-Box "apex_gem"   @(7.5,14.5,7.5) @(8.5,15.5,8.5) 38 36 -rot ([ordered]@{ angle = 45; axis = "y"; origin = @(8, 15, 8) }) -light $glowLight -inflate (-0.008)

    # Subtle lower struts tying the vertical arches onto the obsidian terrace
    Add-Box "arc1_bot_strut" @(5.5,3,7.5) @(10.5,4,8.5) 0 60
    Add-Box "arc2_bot_strut" @(7.5,3,5.5) @(8.5,4,10.5) 0 60

    $model = [ordered]@{
        parent = "minecraft:block/block"
        textures = [ordered]@{
            particle = "tomyen:block/polished_meteorite_stone"
            "0"      = "tomyen:block/$texName"
        }
        elements = $elems.ToArray()
    }

    $label = if ($lit) { "star_forge_lit" } else { "star_forge" }
    Audit-Model $model $label
    $json = $model | ConvertTo-Json -Depth 10
    [System.IO.File]::WriteAllText($outJson, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outJson ($($elems.Count) cubes)"
}

Paint-StarForgeAtlas $false (Join-Path $TexOutDir "star_forge_atlas.png")
Paint-StarForgeAtlas $true  (Join-Path $TexOutDir "star_forge_lit_atlas.png")

Build-StarForgeModel $false "star_forge_atlas"     (Join-Path $ModOutDir "star_forge.json")
Build-StarForgeModel $true  "star_forge_lit_atlas" (Join-Path $ModOutDir "star_forge_lit.json")
