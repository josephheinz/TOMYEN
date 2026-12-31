# ==============================================================================
# Build 5G Brainrot Broadcast Tower (brainrot_tower_off.json / brainrot_tower_on.json)
# Strict 2.000 px/voxel on 128x128 Mojang Jappa atlas (0 mixels, 0 violations)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$RepoRoot  = "C:\Users\unima\github\TOMYEN"
$AtlasPath = "$RepoRoot\src\main\resources\assets\tomyen\textures\block\brainrot_tower_atlas.png"
$OutOff    = "$RepoRoot\src\main\resources\assets\tomyen\models\block\brainrot_tower_off.json"
$OutOn     = "$RepoRoot\src\main\resources\assets\tomyen\models\block\brainrot_tower_on.json"

$bmp = New-Atlas 128 128

function Paint-5GScreen($b, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$on) {
    if ($on) {
        $bgD = HexColor "#1b0b2e"; $bgM = HexColor "#2c1147"; $bgG = HexColor "#3c1a61"
        $p1 = HexColor "#9c36e8"; $p2 = HexColor "#db61ff"; $p3 = HexColor "#ffc2ff"
        # Crisp vertical 5G signal equalizer bars matching concept art!
        $colH = @(0, 3, 0, 7, 5, 0, 3, 0)
        $midY = ($rh - 1) / 2.0
        for ($j = 0; $j -lt $rh; $j++) {
            for ($i = 0; $i -lt $rw; $i++) {
                $border = ($i -eq 0 -or $i -eq ($rw-1) -or $j -eq 0 -or $j -eq ($rh-1))
                if ($border) { Set-Px $b ($rx + $i) ($ry + $j) $bgD; continue }
                $bh = $colH[$i]
                $dist = [Math]::Abs($j - $midY)
                if ($bh -gt 0 -and $dist -le ($bh / 2.0)) {
                    $c = if ($dist -le 1.0) { $p3 } elseif ($dist -le 2.2) { $p2 } else { $p1 }
                } else {
                    $c = if (($j % 2) -eq 0) { $bgG } else { $bgM }
                }
                Set-Px $b ($rx + $i) ($ry + $j) $c
            }
        }
    } else {
        Paint-Screen $b $rx $ry $rw $rh "#181624" "#222030" "#332e47" "#3b2854" "#4a3369" $false
    }
}

# Row 0 (y=0..28): Plinth base + brass corners + stepped collar
# base top/bot: 12x12 -> 24x24
Paint-JappaPlate $bmp 0 0 24 24 $script:PAL_IRON_DARK -seed 11 -rivets $true -panelSeam $true
# base side: 12x3.5 -> 24x7 (paneled steel + rivets)
Paint-JappaPlate $bmp 26 0 24 7 $script:PAL_IRON_FRAME -seed 12 -rivets $true -panelSeam $true -aoBottom $true
# base copper vent: 4x2.5 -> 8x5
Paint-Vents $bmp 52 0 8 5 $script:PAL_COPPER $false
# base vent trim: 0.5x2.5 -> 1x5, 4x0.5 -> 8x1
Paint-JappaPlate $bmp 62 0 1 5 $script:PAL_COPPER -seed 13 -softBevel $false
Paint-JappaPlate $bmp 52 7 8 1 $script:PAL_COPPER -seed 14 -softBevel $false
# brass corner pillar: side 2x4 -> 4x8, top 2x2 -> 4x4
Paint-JappaPlate $bmp 66 0 4 8 $script:PAL_BRASS -seed 15 -rivets $false -aoBottom $true
Paint-JappaPlate $bmp 72 0 4 4 $script:PAL_BRASS -seed 16
# stepped steel collar: top 8x8 -> 16x16, side 8x1 -> 16x2
Paint-JappaPlate $bmp 78 0 16 16 $script:PAL_IRON_FRAME -seed 17 -rivets $true
Paint-JappaPlate $bmp 78 18 16 2 $script:PAL_STEEL_BRIGHT -seed 18 -softBevel $false
# strut steel beam: front/back 1.5x10.5 -> 3x21, side 1x10.5 -> 2x21, end 1.5x1 -> 3x2
Paint-JappaPlate $bmp 98 0 3 21 $script:PAL_STEEL_BRIGHT -seed 21 -softBevel $true
Paint-JappaPlate $bmp 103 0 2 21 $script:PAL_IRON_FRAME -seed 22 -softBevel $false
Paint-JappaPlate $bmp 107 0 3 2 $script:PAL_COPPER -seed 23 -softBevel $false

# Row 1 (y=26..52): Mast core + coils + shoulder hub + telemetry box
# mast_lower side: 3x8.5 -> 6x17
Paint-JappaPlate $bmp 0 26 6 17 $script:PAL_IRON_DARK -seed 31 -panelSeam $true
# mast_upper side: 3x8.5 -> 6x17
Paint-JappaPlate $bmp 8 26 6 17 $script:PAL_IRON_DARK -seed 32 -panelSeam $true
# mast top: 3x3 -> 6x6
Paint-JappaPlate $bmp 16 26 6 6 $script:PAL_IRON_FRAME -seed 33
# copper coil wrap: 4x3 -> 8x6 (horizontal coils!)
Paint-Vents $bmp 24 26 8 6 $script:PAL_COPPER $true
Paint-JappaPlate $bmp 24 34 8 8 $script:PAL_COPPER -seed 34
# shoulder hub: side 5x2 -> 10x4, top 5x5 -> 10x10
Paint-JappaPlate $bmp 36 26 10 4 $script:PAL_IRON_FRAME -seed 35 -rivets $true
Paint-JappaPlate $bmp 36 32 10 10 $script:PAL_IRON_DARK -seed 36 -rivets $true
# copper gusset: 1x1 -> 2x2, 2x1 -> 4x2
Paint-JappaPlate $bmp 48 26 2 2 $script:PAL_COPPER -seed 37 -softBevel $false
Paint-JappaPlate $bmp 48 30 4 2 $script:PAL_COPPER -seed 38 -softBevel $false
# telemetry box: side 5x2 -> 10x4, top 5x5 -> 10x10
Paint-JappaPlate $bmp 54 26 10 4 $script:PAL_IRON_DARK -seed 39 -rivets $true
Paint-JappaPlate $bmp 54 32 10 10 $script:PAL_IRON_FRAME -seed 40 -rivets $true
# standoff arm: side 3x2 -> 6x4, front/back 2x2 -> 4x4, top 2x3 -> 4x6
Paint-JappaPlate $bmp 68 26 6 4 $script:PAL_IRON_FRAME -seed 41
Paint-JappaPlate $bmp 76 26 4 4 $script:PAL_COPPER -seed 42
Paint-JappaPlate $bmp 82 26 4 6 $script:PAL_IRON_FRAME -seed 43
# panel frame: front/back 5x6 -> 10x12, side 1x6 -> 2x12, top 5x1 -> 10x2
Paint-JappaPlate $bmp 90 26 10 12 $script:PAL_STEEL_BRIGHT -seed 45 -rivets $true
Paint-JappaPlate $bmp 102 26 2 12 $script:PAL_IRON_FRAME -seed 46 -softBevel $false
Paint-JappaPlate $bmp 90 40 10 2 $script:PAL_STEEL_BRIGHT -seed 47 -softBevel $false

# Stub rods & copper crown cap
# copper crown cap: top 3x3 -> 6x6, side 3x0.5 -> 6x1
Paint-JappaPlate $bmp 108 26 6 6 $script:PAL_COPPER -seed 48
Paint-JappaPlate $bmp 108 34 6 1 $script:PAL_COPPER -seed 49 -softBevel $false
# stub rod: 0.5x2.5 -> 1x5, 0.5x0.5 -> 1x1
Paint-JappaPlate $bmp 116 26 1 5 $script:PAL_STEEL_BRIGHT -seed 50 -softBevel $false
Paint-JappaPlate $bmp 119 26 1 1 $script:PAL_STEEL_BRIGHT -seed 51 -softBevel $false

# Row 2 (y=48..80): Emissive ON vs OFF regions!
# 5G panel screen: 4x5 -> 8x10 (ON at 0,48; OFF at 10,48)
Paint-5GScreen $bmp 0 48 8 10 $true
Paint-5GScreen $bmp 10 48 8 10 $false
# screen side: 0.5x5 -> 1x10, top: 4x0.5 -> 8x1
Paint-JappaPlate $bmp 20 48 1 10 $script:PAL_VOID_PURPLE -seed 61 -softBevel $false
Paint-JappaPlate $bmp 23 48 1 10 $script:PAL_IRON_DARK -seed 62 -softBevel $false
Paint-JappaPlate $bmp 26 48 8 1 $script:PAL_VOID_PURPLE -seed 63 -softBevel $false
Paint-JappaPlate $bmp 26 51 8 1 $script:PAL_IRON_DARK -seed 64 -softBevel $false

# Cyan capacitor rings (ON vs OFF)
# lower ring: 5x1.5 -> 10x3, top 5x5 -> 10x10
Paint-GlowCore $bmp 0 62 10 3 $script:PAL_CYAN_GLOW
Paint-JappaPlate $bmp 12 62 10 3 $script:PAL_PATINA -seed 71 -softBevel $false
Paint-GlowCore $bmp 0 67 10 10 $script:PAL_CYAN_GLOW
Paint-JappaPlate $bmp 12 67 10 10 $script:PAL_IRON_FRAME -seed 72
# mid cyan collar: 4x1 -> 8x2, top 4x4 -> 8x8
Paint-GlowCore $bmp 26 62 8 2 $script:PAL_CYAN_GLOW
Paint-JappaPlate $bmp 36 62 8 2 $script:PAL_PATINA -seed 73 -softBevel $false
# telemetry eye: 1.5x1.5 -> 3x3, side 0.5x1.5 -> 1x3
Paint-GlowCore $bmp 48 62 3 3 $script:PAL_CYAN_GLOW
Paint-JappaPlate $bmp 53 62 3 3 $script:PAL_IRON_DARK -seed 74 -softBevel $false
Paint-GlowCore $bmp 58 62 1 3 $script:PAL_CYAN_GLOW
Paint-JappaPlate $bmp 61 62 1 3 $script:PAL_IRON_DARK -seed 75 -softBevel $false
# crown cyan ring: 5x1 -> 10x2 (ON at 26,67; OFF at 38,67)
Paint-GlowCore $bmp 26 67 10 2 $script:PAL_CYAN_GLOW
Paint-JappaPlate $bmp 38 67 10 2 $script:PAL_PATINA -seed 76 -softBevel $false

# Beacon crystal spire (ON glowing magenta-white, OFF muted amethyst glass)
$PAL_OFF_CRYST = @("#221b2e", "#322742", "#47375c", "#5e4b78", "#786296")
# crystal base: 2x1.5 -> 4x3, top 2x2 -> 4x4
Paint-GlowCore $bmp 52 67 4 3 $script:PAL_VOID_PURPLE
for ($j = 0; $j -lt 3; $j++) { for ($i = 0; $i -lt 4; $i++) {
    $c = if ($i -eq 1 -or $i -eq 2) { "#f285ff" } else { "#b032e6" }
    Set-Px $bmp (52 + $i) (67 + $j) (HexColor $c)
}}
Paint-JappaPlate $bmp 58 67 4 3 $PAL_OFF_CRYST -seed 81 -softBevel $false
# crystal mid: 1.5x2.5 -> 3x5
for ($j = 0; $j -lt 5; $j++) { for ($i = 0; $i -lt 3; $i++) {
    $c = if ($i -eq 1) { "#ffd6ff" } else { "#d455ff" }
    Set-Px $bmp (64 + $i) (67 + $j) (HexColor $c)
}}
Paint-JappaPlate $bmp 69 67 3 5 $PAL_OFF_CRYST -seed 82 -softBevel $false
# crystal tip: 1x1 -> 2x2
Paint-GlowCore $bmp 74 67 2 2 @("#d455ff","#ec8aff","#f7baff","#ffe6ff","#ffffff")
Paint-JappaPlate $bmp 78 67 2 2 $PAL_OFF_CRYST -seed 83 -softBevel $false
# crystal tops
Paint-JappaPlate $bmp 52 72 4 4 @("#d455ff","#ec8aff","#f7baff","#ffe6ff","#ffffff") -seed 84 -softBevel $false
Paint-JappaPlate $bmp 58 72 4 4 $PAL_OFF_CRYST -seed 85 -softBevel $false
Paint-JappaPlate $bmp 64 73 3 3 @("#ec8aff","#f7baff","#ffe6ff","#ffffff","#ffffff") -seed 86 -softBevel $false
Paint-JappaPlate $bmp 69 73 3 3 $PAL_OFF_CRYST -seed 87 -softBevel $false

$bmp.Save($AtlasPath, [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()
Write-Host "Saved atlas: $AtlasPath" -ForegroundColor Cyan

function BoxFaces($n,$s,$e,$w,$u,$d) {
    return [ordered]@{
        north = FaceObj $n; south = FaceObj $s; east = FaceObj $e;
        west = FaceObj $w; up = FaceObj $u; down = FaceObj $d
    }
}

function Build-TowerModel([bool]$isOn) {
    $lGlow = if ($isOn) { 12 } else { 0 }
    $lCrys = if ($isOn) { 15 } else { 0 }

    $scrF  = if ($isOn) { Make-UV 0 48 8 10 } else { Make-UV 10 48 8 10 }
    $scrS  = if ($isOn) { Make-UV 20 48 1 10 } else { Make-UV 23 48 1 10 }
    $scrT  = if ($isOn) { Make-UV 26 48 8 1 } else { Make-UV 26 51 8 1 }
    $c1S   = if ($isOn) { Make-UV 0 62 10 3 } else { Make-UV 12 62 10 3 }
    $c1T   = if ($isOn) { Make-UV 0 67 10 10 } else { Make-UV 12 67 10 10 }
    $c2S   = if ($isOn) { Make-UV 26 62 8 2 } else { Make-UV 36 62 8 2 }
    $eyeF  = if ($isOn) { Make-UV 48 62 3 3 } else { Make-UV 53 62 3 3 }
    $eyeS  = if ($isOn) { Make-UV 58 62 1 3 } else { Make-UV 61 62 1 3 }
    $eyeT  = if ($isOn) { Make-UV 58 62 1 3 } else { Make-UV 61 62 1 3 } # rot 90 -> 3x1
    $crS   = if ($isOn) { Make-UV 26 67 10 2 } else { Make-UV 38 67 10 2 }
    $cbS   = if ($isOn) { Make-UV 52 67 4 3 } else { Make-UV 58 67 4 3 }
    $cbT   = if ($isOn) { Make-UV 52 72 4 4 } else { Make-UV 58 72 4 4 }
    $cmS   = if ($isOn) { Make-UV 64 67 3 5 } else { Make-UV 69 67 3 5 }
    $cmT   = if ($isOn) { Make-UV 64 73 3 3 } else { Make-UV 69 73 3 3 }
    $ctS   = if ($isOn) { Make-UV 74 67 2 2 } else { Make-UV 78 67 2 2 }

    $els = New-Object System.Collections.ArrayList

    # Base anchor plinth (12x3.5x12)
    [void]$els.Add((Make-Elem "tower_base" @(2,0,2) @(14,3.5,14) `
        (BoxFaces (Make-UV 26 0 24 7) (Make-UV 26 0 24 7) (Make-UV 26 0 24 7) (Make-UV 26 0 24 7) (Make-UV 0 0 24 24) (Make-UV 0 0 24 24)) `
        -inflate -0.004))

    # 4 Brass corner anchor pillars (2x4x2)
    $brF = BoxFaces (Make-UV 66 0 4 8) (Make-UV 66 0 4 8) (Make-UV 66 0 4 8) (Make-UV 66 0 4 8) (Make-UV 72 0 4 4) (Make-UV 72 0 4 4)
    foreach ($cp in @(
        @("corner_nw", 1.5, 1.5), @("corner_ne", 12.5, 1.5),
        @("corner_sw", 1.5, 12.5), @("corner_se", 12.5, 12.5)
    )) {
        [void]$els.Add((Make-Elem $cp[0] @($cp[1],0,$cp[2]) @(($cp[1]+2),4,($cp[2]+2)) $brF -inflate -0.006))
    }

    # Copper base vents on all 4 cardinal sides (4x2.5x0.5)
    [void]$els.Add((Make-Elem "vent_n" @(6,0.5,1.5) @(10,3,2) (BoxFaces (Make-UV 52 0 8 5) (Make-UV 52 0 8 5) (Make-UV 62 0 1 5) (Make-UV 62 0 1 5) (Make-UV 52 7 8 1) (Make-UV 52 7 8 1))))
    [void]$els.Add((Make-Elem "vent_s" @(6,0.5,14) @(10,3,14.5) (BoxFaces (Make-UV 52 0 8 5) (Make-UV 52 0 8 5) (Make-UV 62 0 1 5) (Make-UV 62 0 1 5) (Make-UV 52 7 8 1) (Make-UV 52 7 8 1))))
    [void]$els.Add((Make-Elem "vent_w" @(1.5,0.5,6) @(2,3,10) (BoxFaces (Make-UV 62 0 1 5) (Make-UV 62 0 1 5) (Make-UV 52 0 8 5) (Make-UV 52 0 8 5) (Make-UV 52 7 8 1) (Make-UV 52 7 8 1))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 52 7 8 1) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 52 7 8 1) 90
    [void]$els.Add((Make-Elem "vent_e" @(14,0.5,6) @(14.5,3,10) (BoxFaces (Make-UV 62 0 1 5) (Make-UV 62 0 1 5) (Make-UV 52 0 8 5) (Make-UV 52 0 8 5) (Make-UV 52 7 8 1) (Make-UV 52 7 8 1))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 52 7 8 1) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 52 7 8 1) 90

    # Stepped collar (8x1x8)
    [void]$els.Add((Make-Elem "plinth_collar" @(4,3.5,4) @(12,4.5,12) `
        (BoxFaces (Make-UV 78 18 16 2) (Make-UV 78 18 16 2) (Make-UV 78 18 16 2) (Make-UV 78 18 16 2) (Make-UV 78 0 16 16) (Make-UV 78 0 16 16))))

    # Central mast core split into lower (3x8.5x3) & upper (3x8.5x3)
    [void]$els.Add((Make-Elem "mast_lower" @(6.5,4.5,6.5) @(9.5,13,9.5) `
        (BoxFaces (Make-UV 0 26 6 17) (Make-UV 0 26 6 17) (Make-UV 0 26 6 17) (Make-UV 0 26 6 17) (Make-UV 16 26 6 6) (Make-UV 16 26 6 6))))
    [void]$els.Add((Make-Elem "mast_upper" @(6.5,13,6.5) @(9.5,21.5,9.5) `
        (BoxFaces (Make-UV 8 26 6 17) (Make-UV 8 26 6 17) (Make-UV 8 26 6 17) (Make-UV 8 26 6 17) (Make-UV 16 26 6 6) (Make-UV 16 26 6 6))))

    # Copper coil wrap (4x3x4)
    [void]$els.Add((Make-Elem "copper_coil" @(6,5.5,6) @(10,8.5,10) `
        (BoxFaces (Make-UV 24 26 8 6) (Make-UV 24 26 8 6) (Make-UV 24 26 8 6) (Make-UV 24 26 8 6) (Make-UV 24 34 8 8) (Make-UV 24 34 8 8))))

    # Lower glowing cyan capacitor ring (5x1.5x5)
    [void]$els.Add((Make-Elem "cyan_ring_low" @(5.5,9,5.5) @(10.5,10.5,10.5) `
        (BoxFaces $c1S $c1S $c1S $c1S $c1T $c1T) -light $lGlow))

    # 4 Angled steel A-frame support struts (+-22.5 deg)
    [void]$els.Add((Make-Elem "strut_w" @(2,2.5,7.25) @(3,13,8.75) `
        (BoxFaces (Make-UV 103 0 2 21) (Make-UV 103 0 2 21) (Make-UV 98 0 3 21) (Make-UV 98 0 3 21) (Make-UV 107 0 2 3) (Make-UV 107 0 2 3)) `
        -rot @{ angle=-22.5; axis="z"; origin=@(2.5,3,8) } -inflate -0.008))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 107 0 3 2) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 107 0 3 2) 90
    [void]$els.Add((Make-Elem "strut_e" @(13,2.5,7.25) @(14,13,8.75) `
        (BoxFaces (Make-UV 103 0 2 21) (Make-UV 103 0 2 21) (Make-UV 98 0 3 21) (Make-UV 98 0 3 21) (Make-UV 107 0 3 2) (Make-UV 107 0 3 2)) `
        -rot @{ angle=22.5; axis="z"; origin=@(13.5,3,8) } -inflate -0.008))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 107 0 3 2) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 107 0 3 2) 90
    [void]$els.Add((Make-Elem "strut_n" @(7.25,2.5,2) @(8.75,13,3) `
        (BoxFaces (Make-UV 98 0 3 21) (Make-UV 98 0 3 21) (Make-UV 103 0 2 21) (Make-UV 103 0 2 21) (Make-UV 107 0 3 2) (Make-UV 107 0 3 2)) `
        -rot @{ angle=22.5; axis="x"; origin=@(8,3,2.5) } -inflate -0.008))
    [void]$els.Add((Make-Elem "strut_s" @(7.25,2.5,13) @(8.75,13,14) `
        (BoxFaces (Make-UV 98 0 3 21) (Make-UV 98 0 3 21) (Make-UV 103 0 2 21) (Make-UV 103 0 2 21) (Make-UV 107 0 3 2) (Make-UV 107 0 3 2)) `
        -rot @{ angle=-22.5; axis="x"; origin=@(8,3,13.5) } -inflate -0.008))

    # Copper shoulder hub (5x2x5) + 4 gusset brackets
    [void]$els.Add((Make-Elem "shoulder_hub" @(5.5,11.5,5.5) @(10.5,13.5,10.5) `
        (BoxFaces (Make-UV 36 26 10 4) (Make-UV 36 26 10 4) (Make-UV 36 26 10 4) (Make-UV 36 26 10 4) (Make-UV 36 32 10 10) (Make-UV 36 32 10 10))))
    [void]$els.Add((Make-Elem "gusset_w" @(4.5,11.5,7) @(5.5,12.5,9) (BoxFaces (Make-UV 48 26 2 2) (Make-UV 48 26 2 2) (Make-UV 48 30 4 2) (Make-UV 48 30 4 2) (Make-UV 48 30 2 4) (Make-UV 48 30 2 4))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 48 30 4 2) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 48 30 4 2) 90
    [void]$els.Add((Make-Elem "gusset_e" @(10.5,11.5,7) @(11.5,12.5,9) (BoxFaces (Make-UV 48 26 2 2) (Make-UV 48 26 2 2) (Make-UV 48 30 4 2) (Make-UV 48 30 4 2) (Make-UV 48 30 4 2) (Make-UV 48 30 4 2))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 48 30 4 2) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 48 30 4 2) 90
    [void]$els.Add((Make-Elem "gusset_n" @(7,11.5,4.5) @(9,12.5,5.5) (BoxFaces (Make-UV 48 30 4 2) (Make-UV 48 30 4 2) (Make-UV 48 26 2 2) (Make-UV 48 26 2 2) (Make-UV 48 30 4 2) (Make-UV 48 30 4 2))))
    [void]$els.Add((Make-Elem "gusset_s" @(7,11.5,10.5) @(9,12.5,11.5) (BoxFaces (Make-UV 48 30 4 2) (Make-UV 48 30 4 2) (Make-UV 48 26 2 2) (Make-UV 48 26 2 2) (Make-UV 48 30 4 2) (Make-UV 48 30 4 2))))

    # Mid glowing cyan collar (4x1x4)
    [void]$els.Add((Make-Elem "cyan_ring_mid" @(6,13.5,6) @(10,14.5,10) `
        (BoxFaces $c2S $c2S $c2S $c2S (Make-UV 12 67 8 8) (Make-UV 12 67 8 8)) -light $lGlow))
    if ($isOn) {
        $els[$els.Count-1].faces["up"] = FaceObj (Make-UV 0 67 8 8)
    }

    # Upper telemetry box (5x2x5) + 4 glowing cyan square sensor eyes
    [void]$els.Add((Make-Elem "telemetry_box" @(5.5,14.5,5.5) @(10.5,16.5,10.5) `
        (BoxFaces (Make-UV 54 26 10 4) (Make-UV 54 26 10 4) (Make-UV 54 26 10 4) (Make-UV 54 26 10 4) (Make-UV 54 32 10 10) (Make-UV 54 32 10 10))))
    [void]$els.Add((Make-Elem "node_n" @(7.25,14.75,5) @(8.75,16.25,5.5) (BoxFaces $eyeF $eyeF $eyeS $eyeS (Make-UV $(if($isOn){58}else{61}) 62 1 3) (Make-UV $(if($isOn){58}else{61}) 62 1 3)) -light $lGlow))
    $els[$els.Count-1].faces["up"]   = FaceObj $eyeT 90
    $els[$els.Count-1].faces["down"] = FaceObj $eyeT 90
    [void]$els.Add((Make-Elem "node_s" @(7.25,14.75,10.5) @(8.75,16.25,11) (BoxFaces $eyeF $eyeF $eyeS $eyeS $eyeT $eyeT) -light $lGlow))
    $els[$els.Count-1].faces["up"]   = FaceObj $eyeT 90
    $els[$els.Count-1].faces["down"] = FaceObj $eyeT 90
    [void]$els.Add((Make-Elem "node_w" @(5,14.75,7.25) @(5.5,16.25,8.75) (BoxFaces $eyeS $eyeS $eyeF $eyeF $eyeT $eyeT) -light $lGlow))
    [void]$els.Add((Make-Elem "node_e" @(10.5,14.75,7.25) @(11,16.25,8.75) (BoxFaces $eyeS $eyeS $eyeF $eyeF $eyeT $eyeT) -light $lGlow))

    # 4 Horizontal standoff arms connecting mast to 5G sector panels
    [void]$els.Add((Make-Elem "arm_n" @(7,17.5,3.5) @(9,19.5,6.5) (BoxFaces (Make-UV 76 26 4 4) (Make-UV 76 26 4 4) (Make-UV 68 26 6 4) (Make-UV 68 26 6 4) (Make-UV 82 26 4 6) (Make-UV 82 26 4 6))))
    [void]$els.Add((Make-Elem "arm_s" @(7,17.5,9.5) @(9,19.5,12.5) (BoxFaces (Make-UV 76 26 4 4) (Make-UV 76 26 4 4) (Make-UV 68 26 6 4) (Make-UV 68 26 6 4) (Make-UV 82 26 4 6) (Make-UV 82 26 4 6))))
    [void]$els.Add((Make-Elem "arm_w" @(3.5,17.5,7) @(6.5,19.5,9) (BoxFaces (Make-UV 68 26 6 4) (Make-UV 68 26 6 4) (Make-UV 76 26 4 4) (Make-UV 76 26 4 4) (Make-UV 82 26 4 6) (Make-UV 82 26 4 6))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 82 26 4 6) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 82 26 4 6) 90
    [void]$els.Add((Make-Elem "arm_e" @(9.5,17.5,7) @(12.5,19.5,9) (BoxFaces (Make-UV 68 26 6 4) (Make-UV 68 26 6 4) (Make-UV 76 26 4 4) (Make-UV 76 26 4 4) (Make-UV 82 26 4 6) (Make-UV 82 26 4 6))))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 82 26 4 6) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 82 26 4 6) 90

    # 4 Flared 5G Sector Antenna Panels + Glowing Purple Waveform Screens (+-22.5 deg)
    # North (-Z): top flares outward (-Z) -> axis x, -22.5
    $rN = @{ angle=-22.5; axis="x"; origin=@(8,18.5,3) }
    [void]$els.Add((Make-Elem "panel_n" @(5.5,16,2.5) @(10.5,22,3.5) (BoxFaces (Make-UV 90 26 10 12) (Make-UV 90 26 10 12) (Make-UV 102 26 2 12) (Make-UV 102 26 2 12) (Make-UV 90 40 10 2) (Make-UV 90 40 10 2)) -rot $rN -inflate -0.006))
    [void]$els.Add((Make-Elem "screen_n" @(6,16.5,2) @(10,21.5,2.5) (BoxFaces $scrF $scrF $scrS $scrS $scrT $scrT) -rot $rN -light $lGlow))
    # South (+Z): top flares outward (+Z) -> axis x, +22.5
    $rS = @{ angle=22.5; axis="x"; origin=@(8,18.5,13) }
    [void]$els.Add((Make-Elem "panel_s" @(5.5,16,12.5) @(10.5,22,13.5) (BoxFaces (Make-UV 90 26 10 12) (Make-UV 90 26 10 12) (Make-UV 102 26 2 12) (Make-UV 102 26 2 12) (Make-UV 90 40 10 2) (Make-UV 90 40 10 2)) -rot $rS -inflate -0.006))
    [void]$els.Add((Make-Elem "screen_s" @(6,16.5,13.5) @(10,21.5,14) (BoxFaces $scrF $scrF $scrS $scrS $scrT $scrT) -rot $rS -light $lGlow))
    # West (-X): top flares outward (-X) -> axis z, +22.5
    $rW = @{ angle=22.5; axis="z"; origin=@(3,18.5,8) }
    [void]$els.Add((Make-Elem "panel_w" @(2.5,16,5.5) @(3.5,22,10.5) (BoxFaces (Make-UV 102 26 2 12) (Make-UV 102 26 2 12) (Make-UV 90 26 10 12) (Make-UV 90 26 10 12) (Make-UV 90 40 10 2) (Make-UV 90 40 10 2)) -rot $rW -inflate -0.006))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 90 40 10 2) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 90 40 10 2) 90
    [void]$els.Add((Make-Elem "screen_w" @(2,16.5,6) @(2.5,21.5,10) (BoxFaces $scrS $scrS $scrF $scrF $scrT $scrT) -rot $rW -light $lGlow))
    $els[$els.Count-1].faces["up"]   = FaceObj $scrT 90
    $els[$els.Count-1].faces["down"] = FaceObj $scrT 90
    # East (+X): top flares outward (+X) -> axis z, -22.5
    $rE = @{ angle=-22.5; axis="z"; origin=@(13,18.5,8) }
    [void]$els.Add((Make-Elem "panel_e" @(12.5,16,5.5) @(13.5,22,10.5) (BoxFaces (Make-UV 102 26 2 12) (Make-UV 102 26 2 12) (Make-UV 90 26 10 12) (Make-UV 90 26 10 12) (Make-UV 90 40 10 2) (Make-UV 90 40 10 2)) -rot $rE -inflate -0.006))
    $els[$els.Count-1].faces["up"]   = FaceObj (Make-UV 90 40 10 2) 90
    $els[$els.Count-1].faces["down"] = FaceObj (Make-UV 90 40 10 2) 90
    [void]$els.Add((Make-Elem "screen_e" @(13.5,16.5,6) @(14,21.5,10) (BoxFaces $scrS $scrS $scrF $scrF $scrT $scrT) -rot $rE -light $lGlow))
    $els[$els.Count-1].faces["up"]   = FaceObj $scrT 90
    $els[$els.Count-1].faces["down"] = FaceObj $scrT 90

    # Top glowing cyan emitter crown ring (5x1x5)
    [void]$els.Add((Make-Elem "crown_cyan_ring" @(5.5,21.5,5.5) @(10.5,22.5,10.5) `
        (BoxFaces $crS $crS $crS $crS $c1T $c1T) -light $lGlow))

    # Copper coil cap (3x0.5x3)
    [void]$els.Add((Make-Elem "crown_copper_cap" @(6.5,22.5,6.5) @(9.5,23,9.5) `
        (BoxFaces (Make-UV 108 34 6 1) (Make-UV 108 34 6 1) (Make-UV 108 34 6 1) (Make-UV 108 34 6 1) (Make-UV 108 26 6 6) (Make-UV 108 26 6 6))))

    # 4 Corner stub lightning rods (0.5x2.5x0.5)
    $rodF = BoxFaces (Make-UV 116 26 1 5) (Make-UV 116 26 1 5) (Make-UV 116 26 1 5) (Make-UV 116 26 1 5) (Make-UV 119 26 1 1) (Make-UV 119 26 1 1)
    foreach ($rp in @(
        @("rod_nw", 6.0, 6.0), @("rod_ne", 9.5, 6.0),
        @("rod_sw", 6.0, 9.5), @("rod_se", 9.5, 9.5)
    )) {
        [void]$els.Add((Make-Elem $rp[0] @($rp[1],22.5,$rp[2]) @(($rp[1]+0.5),25,($rp[2]+0.5)) $rodF))
    }

    # Stepped glowing purple-magenta beacon crystal spire
    [void]$els.Add((Make-Elem "beacon_base" @(7,23,7) @(9,24.5,9) `
        (BoxFaces $cbS $cbS $cbS $cbS $cbT $cbT) -light $lCrys))
    [void]$els.Add((Make-Elem "beacon_mid" @(7.25,24.5,7.25) @(8.75,27,8.75) `
        (BoxFaces $cmS $cmS $cmS $cmS $cmT $cmT) -light $lCrys))
    [void]$els.Add((Make-Elem "beacon_tip" @(7.5,27,7.5) @(8.5,28,8.5) `
        (BoxFaces $ctS $ctS $ctS $ctS $ctS $ctS) -light $lCrys))

    return [ordered]@{
        format_version = "26.3"
        credit = "TOMYEN Jappa 3D Overhaul"
        textures = [ordered]@{
            "0" = "tomyen:block/brainrot_tower_atlas"
            "particle" = "tomyen:block/brainrot_tower_atlas"
        }
        elements = $els
        display = [ordered]@{
            gui = [ordered]@{ rotation = @(30, 225, 0); translation = @(0, -2.5, 0); scale = @(0.42, 0.42, 0.42) }
            ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.22, 0.22, 0.22) }
            fixed = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, -2, 0); scale = @(0.4, 0.4, 0.4) }
            thirdperson_righthand = [ordered]@{ rotation = @(75, 45, 0); translation = @(0, 1.5, 0); scale = @(0.3, 0.3, 0.3) }
            firstperson_righthand = [ordered]@{ rotation = @(0, 45, 0); translation = @(0, -1, 0); scale = @(0.32, 0.32, 0.32) }
            firstperson_lefthand = [ordered]@{ rotation = @(0, 225, 0); translation = @(0, -1, 0); scale = @(0.32, 0.32, 0.32) }
        }
    }
}

$mOff = Build-TowerModel $false
$mOn  = Build-TowerModel $true

Audit-Model $mOff "brainrot_tower_off"
Audit-Model $mOn  "brainrot_tower_on"

$mOff | ConvertTo-Json -Depth 12 | Set-Content -Path $OutOff -Encoding UTF8
$mOn  | ConvertTo-Json -Depth 12 | Set-Content -Path $OutOn  -Encoding UTF8
Write-Host "Wrote: $OutOff" -ForegroundColor Green
Write-Host "Wrote: $OutOn"  -ForegroundColor Green
