# ==============================================================================
# Build script for TOMYEN block family: crow_nest (crow_nest, crow_nest_loot)
# Strict 2.000 px/voxel (128x128 atlas), 0 mixels, 0 stretch, 0 audit violations.
# Strictly legal single-axis angles (-45, -22.5, 0, 22.5, 45). Preserves exact display transforms.
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$TexOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\block"
$ModOutDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\block"
New-Item -ItemType Directory -Force -Path $TexOutDir | Out-Null
New-Item -ItemType Directory -Force -Path $ModOutDir | Out-Null

# 5-tone Mojang Jappa natural & treasure palettes
$P_TWIG_DARK  = @("#24170f", "#382417", "#523622", "#6e4b31", "#8c6343")
$P_TWIG_WARM  = @("#362213", "#52341e", "#734b2c", "#96653d", "#b88254")
$P_TWIG_BIRCH = @("#473f36", "#665b4f", "#877a6a", "#ab9d8a", "#cfc2ae")
$P_LINING     = @("#453d22", "#635a30", "#857a42", "#a89b56", "#ccbe72")
$P_FEATHER    = @("#0d101c", "#182038", "#273559", "#3c5280", "#6180b0")
$P_GOLD       = @("#7a4f0a", "#b07614", "#de9f22", "#f5cb49", "#fff09e")
$P_SILVER     = @("#4f5766", "#737d8f", "#9aa5b8", "#c4cfe0", "#edf3fa")
$P_EMERALD    = @("#0c4524", "#17703b", "#29a657", "#5ae083", "#b8ffd0")
$P_RUBY       = @("#5c121e", "#8f1e30", "#c43347", "#e85f6e", "#ffadb3")

$atlas = New-Atlas 128 128

# Custom woven twig wall painter: horizontal criss-crossing bark strands + soft warm crevices
function Paint-WovenTwigs($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [string[]]$pal, [int]$seed = 1, [bool]$aoBottom = $false) {
    $cols = @($pal | ForEach-Object { HexColor $_ })
    $gap  = HexColor "#2c1b10"
    for ($j = 0; $j -lt $rh; $j++) {
        $rowOff = ($j % 2) * 3
        for ($i = 0; $i -lt $rw; $i++) {
            $cellX = ($i + $rowOff) % 6
            if ($j % 2 -eq 1 -and $cellX -eq 0) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $gap
            } else {
                $h = Hash2D ([int](($i + $rowOff) / 3)) $j $seed
                $tone = 1.6 + $h * 1.9 + $(if ($j % 2 -eq 0) { 0.45 } else { -0.45 })
                if ($aoBottom -and $j -eq ($rh - 1)) { $tone -= 0.9 }
                $idx = [int][Math]::Round((ClampVal $tone 0 4))
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
            }
        }
    }
}

# Custom nest straw/moss bedding painter
function Paint-NestLining($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [int]$seed = 20) {
    $cols = @($P_LINING | ForEach-Object { HexColor $_ })
    $mossD = HexColor "#394d29"; $mossL = HexColor "#58733b"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $w = [Math]::Sin(($i * 1.1) - ($j * 0.9) + $seed)
            $tone = 2.0 + $w * 1.1 + ((SmoothHash $i $j $seed) - 0.5) * 1.0
            $idx = [int][Math]::Round((ClampVal $tone 0 4))
            $c = $cols[$idx]
            $mh = SmoothHash ([int]($i / 2)) ([int]($j / 2)) ($seed + 51)
            if ($mh -gt 0.72) { $c = if ($mh -gt 0.78) { $mossL } else { $mossD } }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
}

# Custom glossy iridescent crow feather painter (with crisp pale quill stripe down center!)
function Paint-Feather($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $cols = @($P_FEATHER | ForEach-Object { HexColor $_ })
    $quill = HexColor "#9fb2cc"
    $midY = [int]($rh / 2)
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ($j -eq $midY -and $i -lt ($rw - 1)) {
                Set-Px $bmp ($rx + $i) ($ry + $j) $quill
            } else {
                $sheen = [Math]::Sin(($i + $j) * 0.75) * 1.2 + 2.0
                $idx = [int][Math]::Round((ClampVal $sheen 0 4))
                Set-Px $bmp ($rx + $i) ($ry + $j) $cols[$idx]
            }
        }
    }
}

# --- Atlas Regions (128x128 px = 2 px/voxel) ---
# Woven twig walls & floor
Paint-WovenTwigs $atlas 0  0  24 8  $P_TWIG_DARK  11 $true    # Lower twig wall & rim sides (L<=12.0, H<=4.0)
Paint-WovenTwigs $atlas 26 0  24 24 $P_TWIG_DARK  13 $false   # Floor / top caps (12x12 max)
Paint-WovenTwigs $atlas 52 0  24 8  $P_TWIG_WARM  17 $false   # Upper staggered woven rim
Paint-WovenTwigs $atlas 78 0  20 20 $P_TWIG_WARM  23 $false   # Rim caps

# Loose protruding organic sticks (3 distinct bark shades!)
Paint-JappaPlate $atlas 0  26 24 4  $P_TWIG_DARK  29 -woodGrain $true -diagSheen $false
Paint-JappaPlate $atlas 26 26 24 4  $P_TWIG_WARM  31 -woodGrain $true -diagSheen $false
Paint-JappaPlate $atlas 52 26 24 4  $P_TWIG_BIRCH 37 -woodGrain $true -diagSheen $false

# Dried straw & moss lining
Paint-NestLining $atlas 0  34 22 22 41
Paint-NestLining $atlas 24 34 22 6  43

# Iridescent crow feathers
Paint-Feather    $atlas 48 34 12 6

# Stolen shiny loot textures!
Paint-JappaPlate $atlas 62 34 12 10 $P_GOLD    53 -diagSheen $true -softBevel $true   # Gold ingot & coins
Paint-JappaPlate $atlas 76 34 10 10 $P_SILVER  59 -diagSheen $true -softBevel $true   # Silver bar
Paint-GlowCore   $atlas 88 34 8  8  $P_EMERALD                                        # Faceted emerald crystal
Paint-JappaPlate $atlas 98 34 8  8  $P_RUBY    61 -diagSheen $true -softBevel $true   # Ruby bead

# Dedicated shiny gold ring face (3x3 px = 1.5x1.5 voxels!) with dark straw center hole!
Paint-JappaPlate $atlas 108 34 3 3 $P_GOLD 67 -diagSheen $false -softBevel $false
Set-Px $atlas 109 35 (HexColor "#453d22")

$atlasPath = Join-Path $TexOutDir "crow_nest_atlas.png"
$atlas.Save($atlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$atlas.Dispose()
Write-Host "Saved $atlasPath"

function BoxFaces([double[]]$from, [double[]]$to, [int]$sx, [int]$sy, [int]$tx, [int]$ty, [int]$ux = -1, [int]$uy = -1) {
    $dx = [int][Math]::Round(($to[0] - $from[0]) * 2.0)
    $dy = [int][Math]::Round(($to[1] - $from[1]) * 2.0)
    $dz = [int][Math]::Round(($to[2] - $from[2]) * 2.0)
    if ($ux -lt 0) { $ux = $tx; $uy = $ty }
    $sideNS = Make-UV $sx $sy $dx $dy
    $sideEW = Make-UV $sx $sy $dz $dy
    $cap    = Make-UV $tx $ty $dx $dz
    $capD   = Make-UV $ux $uy $dx $dz
    return [ordered]@{
        north = FaceObj $sideNS
        south = FaceObj $sideNS
        east  = FaceObj $sideEW
        west  = FaceObj $sideEW
        up    = FaceObj $cap
        down  = FaceObj $capD
    }
}

function Add-OctSolid($list, [string]$prefix, [double]$y0, [double]$y1, [double]$W, [double]$S, [int]$sx, [int]$sy, [int]$tx, [int]$ty) {
    $hW = $W / 2.0; $hS = $S / 2.0
    $yMid = ($y0 + $y1) / 2.0
    $fA = @((8 - $hS), $y0, (8 - $hW)); $tA = @((8 + $hS), $y1, (8 + $hW))
    $fB = @((8 - $hW), $y0, (8 - $hS)); $tB = @((8 + $hW), $y1, (8 + $hS))
    [void]$list.Add((Make-Elem "${prefix}_0a" $fA $tA (BoxFaces $fA $tA $sx $sy $tx $ty)))
    [void]$list.Add((Make-Elem "${prefix}_0b" $fB $tB (BoxFaces $fB $tB $sx $sy $tx $ty) -inflate (-0.012)))
    $rot45 = [ordered]@{ angle = 45; axis = "y"; origin = @(8, $yMid, 8) }
    [void]$list.Add((Make-Elem "${prefix}_45a" $fA $tA (BoxFaces $fA $tA $sx $sy $tx $ty) -rot $rot45 -inflate (-0.024)))
    [void]$list.Add((Make-Elem "${prefix}_45b" $fB $tB (BoxFaces $fB $tB $sx $sy $tx $ty) -rot $rot45 -inflate (-0.036)))
}

function Add-OctWall($list, [string]$prefix, [double]$y0, [double]$y1, [double]$rOut, [double]$thick, [double]$segLen, [int]$sx, [int]$sy, [int]$tx, [int]$ty, [double]$baseAng = 0.0, [double]$inf = 0.0) {
    $hL = $segLen / 2.0
    $yMid = ($y0 + $y1) / 2.0
    $nF = @((8 - $hL), $y0, (8 - $rOut)); $nT = @((8 + $hL), $y1, (8 - $rOut + $thick))
    $sF = @((8 - $hL), $y0, (8 + $rOut - $thick)); $sT = @((8 + $hL), $y1, (8 + $rOut))
    $wF = @((8 - $rOut), $y0, (8 - $hL)); $wT = @((8 - $rOut + $thick), $y1, (8 + $hL))
    $eF = @((8 + $rOut - $thick), $y0, (8 - $hL)); $eT = @((8 + $rOut), $y1, (8 + $hL))
    $r0 = if ($baseAng -ne 0) { [ordered]@{ angle = $baseAng; axis = "y"; origin = @(8, $yMid, 8) } } else { $null }
    $r45 = [ordered]@{ angle = ($baseAng + 45.0 - $(if ($baseAng + 45.0 -gt 45.0) { 90.0 } else { 0.0 })); axis = "y"; origin = @(8, $yMid, 8) }

    [void]$list.Add((Make-Elem "${prefix}_n" $nF $nT (BoxFaces $nF $nT $sx $sy $tx $ty) -rot $r0 -inflate (-$inf)))
    [void]$list.Add((Make-Elem "${prefix}_s" $sF $sT (BoxFaces $sF $sT $sx $sy $tx $ty) -rot $r0 -inflate (-$inf)))
    [void]$list.Add((Make-Elem "${prefix}_w" $wF $wT (BoxFaces $wF $wT $sx $sy $tx $ty) -rot $r0 -inflate (-$inf)))
    [void]$list.Add((Make-Elem "${prefix}_e" $eF $eT (BoxFaces $eF $eT $sx $sy $tx $ty) -rot $r0 -inflate (-$inf)))

    $dInf = $inf + 0.022
    [void]$list.Add((Make-Elem "${prefix}_ne" $nF $nT (BoxFaces $nF $nT $sx $sy $tx $ty) -rot $r45 -inflate (-$dInf)))
    [void]$list.Add((Make-Elem "${prefix}_sw" $sF $sT (BoxFaces $sF $sT $sx $sy $tx $ty) -rot $r45 -inflate (-$dInf)))
    [void]$list.Add((Make-Elem "${prefix}_nw" $wF $wT (BoxFaces $wF $wT $sx $sy $tx $ty) -rot $r45 -inflate (-$dInf)))
    [void]$list.Add((Make-Elem "${prefix}_se" $eF $eT (BoxFaces $eF $eT $sx $sy $tx $ty) -rot $r45 -inflate (-$dInf)))
}

function Build-NestElements([bool]$withLoot) {
    $els = New-Object System.Collections.ArrayList

    # 1. Woven dark-bark octagonal floor pad (y=0..1.0)
    Add-OctSolid $els "floor" 0.0 1.0 10.0 4.0 0 0 26 0

    # 2. Cozy dried grass & moss octagonal lining (y=1.0..1.5)
    Add-OctSolid $els "lining" 1.0 1.5 9.0 4.0 24 34 0 34

    # 3. Thick woven lower octagonal twig bowl wall (y=0.5..2.5)
    Add-OctWall $els "wall_low" 0.5 2.5 6.0 2.0 5.5 0 0 26 0 0.0 0.0

    # 4. Staggered flared upper twig rim rotated +22.5 deg y (organically woven!)
    Add-OctWall $els "rim_up" 2.0 3.5 6.5 1.5 5.5 52 0 78 0 22.5 0.01

    # 5. Slender overlapping protruding twigs framing the OUTER rim (leaving bowl & loot clear!)
    $twigs = @(
        @{ n="twig_0"; f=@(1.0, 2.5, 2.5);   t=@(9.0, 3.0, 3.0);   a=22.5;  ax="y"; o=@(5.0, 2.75, 2.75);  sx=26 },
        @{ n="twig_1"; f=@(6.5, 2.75, 1.5);  t=@(14.5, 3.25, 2.5); a=-22.5; ax="y"; o=@(10.5, 3.0, 2.0);   sx=52 },
        @{ n="twig_2"; f=@(1.5, 3.0, 12.5);  t=@(8.5, 3.5, 13.5);  a=-22.5; ax="y"; o=@(5.0, 3.25, 13.0);  sx=0  },
        @{ n="twig_3"; f=@(6.5, 2.5, 13.5);  t=@(14.5, 3.0, 14.0); a=22.5;  ax="y"; o=@(10.5, 2.75, 13.75);sx=26 },
        @{ n="twig_4"; f=@(1.0, 1.75, 3.5);  t=@(2.0, 2.25, 11.5); a=-22.5; ax="y"; o=@(1.5, 2.0, 7.5);    sx=52 },
        @{ n="twig_5"; f=@(13.5, 2.0, 4.0);  t=@(14.5, 2.5, 12.0); a=22.5;  ax="y"; o=@(14.0, 2.25, 8.0);  sx=0  },
        @{ n="twig_6"; f=@(1.5, 3.25, 5.5);  t=@(3.5, 3.75, 6.0);  a=-45;   ax="y"; o=@(2.5, 3.5, 5.75);   sx=52 },
        @{ n="twig_7"; f=@(12.0, 3.25, 9.5); t=@(15.0, 3.75, 10.0);a=45;    ax="y"; o=@(13.5, 3.5, 9.75);  sx=52 },
        @{ n="twig_8"; f=@(3.0, 2.0, 1.0);   t=@(9.0, 2.5, 1.5);   a=45;    ax="y"; o=@(6.0, 2.25, 1.25);  sx=0  },
        @{ n="twig_9"; f=@(7.0, 1.75, 14.0); t=@(13.0, 2.25, 14.5);a=-45;   ax="y"; o=@(10.0, 2.0, 14.25); sx=26 }
    )
    foreach ($tw in $twigs) {
        $rot = [ordered]@{ angle = $tw.a; axis = $tw.ax; origin = $tw.o }
        [void]$els.Add((Make-Elem $tw.n $tw.f $tw.t (BoxFaces $tw.f $tw.t $tw.sx 26 $tw.sx 26) -rot $rot))
    }

    # 6. Two glossy iridescent blue-black crow feathers resting cleanly on top of the rim!
    $fe1F = @(2.0, 3.75, 6.5); $fe1T = @(7.0, 4.25, 8.0)
    [void]$els.Add((Make-Elem "feather_a" $fe1F $fe1T (BoxFaces $fe1F $fe1T 48 34 48 34) -rot ([ordered]@{ angle = 22.5; axis = "z"; origin = @(4.5, 3.75, 7.25) })))
    $fe2F = @(9.5, 3.75, 8.5); $fe2T = @(14.0, 4.25, 10.0)
    [void]$els.Add((Make-Elem "feather_b" $fe2F $fe2T (BoxFaces $fe2F $fe2T 48 34 48 34) -rot ([ordered]@{ angle = -22.5; axis = "z"; origin = @(11.75, 3.75, 9.25) })))

    if ($withLoot) {
        # Gleaming beveled gold ingot angled inside the bowl
        $giF = @(5.0, 1.5, 5.5); $giT = @(8.5, 2.5, 7.5)
        $giRot = [ordered]@{ angle = 22.5; axis = "y"; origin = @(6.75, 2.0, 6.5) }
        [void]$els.Add((Make-Elem "gold_ingot" $giF $giT (BoxFaces $giF $giT 62 34 62 34) -rot $giRot))
        $gicF = @(5.5, 2.5, 6.0); $gicT = @(8.0, 3.0, 7.0)
        [void]$els.Add((Make-Elem "gold_ingot_top" $gicF $gicT (BoxFaces $gicF $gicT 62 34 62 34) -rot $giRot))

        # Brushed silver bar overlapping beside it
        $sbF = @(7.5, 1.5, 8.5); $sbT = @(10.5, 2.5, 10.0)
        [void]$els.Add((Make-Elem "silver_bar" $sbF $sbT (BoxFaces $sbF $sbT 76 34 76 34) -rot ([ordered]@{ angle = -22.5; axis = "y"; origin = @(9.0, 2.0, 9.25) })))

        # Faceted glowing emerald gem crystal (subtle light_emission=4 glint!)
        $emRot = [ordered]@{ angle = 45; axis = "y"; origin = @(8.5, 2.5, 7.5) }
        $emF = @(7.5, 1.5, 6.5); $emT = @(9.5, 3.0, 8.5)
        [void]$els.Add((Make-Elem "emerald_base" $emF $emT (BoxFaces $emF $emT 88 34 88 34) -rot $emRot -light 4))
        $emcF = @(8.0, 3.0, 7.0); $emcT = @(9.0, 4.0, 8.0)
        [void]$els.Add((Make-Elem "emerald_crown" $emcF $emcT (BoxFaces $emcF $emcT 88 34 88 34) -rot $emRot -light 4))

        # Shiny gold ring propped up against the rim lining
        $rnF = @(9.5, 1.5, 5.5); $rnT = @(11.0, 3.0, 6.0)
        $rnFaces = BoxFaces $rnF $rnT 62 34 62 34
        $rnFaces.north = FaceObj (Make-UV 108 34 3 3)
        $rnFaces.south = FaceObj (Make-UV 108 34 3 3)
        [void]$els.Add((Make-Elem "gold_ring" $rnF $rnT $rnFaces -rot ([ordered]@{ angle = 22.5; axis = "x"; origin = @(10.25, 1.5, 5.75) })))

        # Three glinting gold coins + tiny crimson ruby bead
        $c1F = @(5.0, 1.5, 8.5); $c1T = @(6.5, 2.0, 10.0)
        [void]$els.Add((Make-Elem "coin_a" $c1F $c1T (BoxFaces $c1F $c1T 62 34 62 34)))
        $c2F = @(6.0, 1.5, 9.5); $c2T = @(7.5, 2.0, 11.0)
        [void]$els.Add((Make-Elem "coin_b" $c2F $c2T (BoxFaces $c2F $c2T 62 34 62 34)))
        $c3F = @(5.5, 2.0, 9.0); $c3T = @(7.0, 2.5, 10.5)
        [void]$els.Add((Make-Elem "coin_c" $c3F $c3T (BoxFaces $c3F $c3T 62 34 62 34)))

        $rbF = @(9.5, 1.5, 7.0); $rbT = @(10.5, 2.5, 8.0)
        [void]$els.Add((Make-Elem "ruby_bead" $rbF $rbT (BoxFaces $rbF $rbT 98 34 98 34) -light 2))
    }

    return $els
}

# Preserve exact existing display transforms from before/models/block/crow_nest.json!
$displayTransforms = [ordered]@{
    gui                  = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, 2, 0);   scale = @(0.8, 0.8, 0.8) }
    ground               = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 3, 0);   scale = @(0.4, 0.4, 0.4) }
    fixed                = [ordered]@{ rotation = @(0, 0, 0);    translation = @(0, 0, 0);   scale = @(0.6, 0.6, 0.6) }
    thirdperson_righthand= [ordered]@{ rotation = @(75, 45, 0);  translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
    thirdperson_lefthand = [ordered]@{ rotation = @(75, 45, 0);  translation = @(0, 2.5, 0); scale = @(0.375, 0.375, 0.375) }
    firstperson_righthand= [ordered]@{ rotation = @(0, 45, 0);   translation = @(0, 2, 0);   scale = @(0.4, 0.4, 0.4) }
    firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0);  translation = @(0, 2, 0);   scale = @(0.4, 0.4, 0.4) }
}

function Write-NestModel([string]$name, [bool]$withLoot) {
    $model = [ordered]@{
        parent           = "minecraft:block/block"
        ambientocclusion = $false
        textures         = [ordered]@{
            "0"      = "tomyen:block/crow_nest_atlas"
            particle = "tomyen:block/crow_nest_atlas"
        }
        elements         = (Build-NestElements $withLoot)
        display          = $displayTransforms
    }
    Audit-Model $model $name 2.0 128 128
    $outPath = Join-Path $ModOutDir "$name.json"
    [System.IO.File]::WriteAllText($outPath, ($model | ConvertTo-Json -Depth 12), (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "Wrote $outPath ($($model.elements.Count) elements)"
}

Write-NestModel "crow_nest" $false
Write-NestModel "crow_nest_loot" $true
