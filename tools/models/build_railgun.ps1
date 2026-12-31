# ==============================================================================
# Build Script: Railgun & Railgun Rails (Mojang Jappa 256x256 Atlas Overhaul)
# Upgrades textures/item/railgun.png (256x256) to crisp high-contrast:
#   - Cool Titanium-Slate chamfered electromagnetic rails & beveled receiver
#   - Bright Burnished Copper busbar strips (3D side busbars on railgun & railgun_rails!)
#   - Glowing Incandescent Cyan plasma capacitor coils & status dots
#   - Crisp tactical glass scope & machined dial turrets
# Preserves EXACT display transforms, sights, grip points, and glow_0..2 overlays!
# NEVER touches laser_rifle* or ray_gun*!
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir   = "C:\Users\unima\github\TOMYEN"
$beforeDir = Join-Path $rootDir "docs\art-overhaul\before\models\item"
$texDir    = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir    = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"

function Save-Utf8NoBom([string]$path, [string]$content) {
    $enc = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $content, $enc)
}

function UV256([int]$px, [int]$py, [int]$pw, [int]$ph) {
    $s = 16.0 / 256.0
    return @(
        [Math]::Round($px * $s, 5),
        [Math]::Round($py * $s, 5),
        [Math]::Round(($px + $pw) * $s, 5),
        [Math]::Round(($py + $ph) * $s, 5)
    )
}

# ==============================================================================
# Palettes (High-Contrast Mojang Jappa Titanium-Slate + Copper + Cyan Plasma)
# ==============================================================================
$PAL_TITAN     = @("#2c3442", "#435066", "#5e6e87", "#8396b3", "#b8cae0") # Titanium-slate rails & receiver
$PAL_TITAN_HI  = @("#465369", "#657691", "#889bb8", "#b2c4de", "#dde8f7") # Bright titanium top & bevel highlight
$PAL_CHARCOAL  = @("#181c24", "#262c38", "#373f4f", "#4c576b", "#67758c") # Thumbhole stock & loop
$PAL_OBSIDIAN  = @("#0f1218", "#1a1f29", "#272e3b", "#3a4454", "#525e73") # Scope & gunmetal housings
$PAL_COPPER    = @("#5c2818", "#8f3f24", "#c45f36", "#e88a56", "#ffbe8c") # Bright burnished copper busbars!
$PAL_CYAN_OFF  = @("#0c2f3b", "#145366", "#1e7e94", "#32adc4", "#7ee6f5") # Uncharged plasma coil recess
$PAL_CYAN_G1   = @("#12576b", "#1a88a3", "#27bdd9", "#64e8fc", "#c4faff") # Level 1 cyan glow
$PAL_CYAN_G2   = @("#1a7f99", "#28b8d6", "#52e4ff", "#a6f6ff", "#e8feff") # Level 2 neon cyan plasma
$PAL_CYAN_G3   = @("#38b8d4", "#6eeeff", "#b5fbff", "#e6ffff", "#ffffff") # Level 3 incandescent white-hot plasma

function Paint-Tile($bmp, [int]$u, [int]$v, [string[]]$pal, [int]$seed = 1, [bool]$rivets = $false, [bool]$seam = $false, [bool]$diag = $true) {
    Paint-JappaPlate $bmp ($u * 16) ($v * 16) 16 16 $pal -seed $seed -rivets $rivets -panelSeam $seam -diagSheen $diag -softBevel $true
}

function Paint-RailSide($bmp, [int]$u, [int]$v, [bool]$lowerRail) {
    $rx = $u * 16; $ry = $v * 16
    Paint-JappaPlate $bmp $rx $ry 16 16 $PAL_TITAN -seed $(if ($lowerRail) { 21 } else { 11 }) -softBevel $true -diagSheen $true
    $ti = @($PAL_TITAN | ForEach-Object { HexColor $_ })
    $cp = @($PAL_COPPER | ForEach-Object { HexColor $_ })
    $cy = @($PAL_CYAN_G1 | ForEach-Object { HexColor $_ })
    # Subtle copper busbar accent trim along the inner gap-facing edge!
    $busRow = if ($lowerRail) { 1 } else { 14 }
    $rimRow = if ($lowerRail) { 2 } else { 13 }
    for ($i = 0; $i -lt 16; $i++) {
        Set-Px $bmp ($rx + $i) ($ry + $busRow) $(if ($i -eq 0 -or $i -eq 15) { $cp[1] } elseif ($i % 4 -eq 2) { $cp[4] } else { $cp[3] })
        Set-Px $bmp ($rx + $i) ($ry + $rimRow) $ti[0]
    }
    # Crisp corner rivets
    Set-Px $bmp ($rx + 2) ($ry + $(if ($lowerRail) { 12 } else { 3 })) $ti[0]
    Set-Px $bmp ($rx + 13) ($ry + $(if ($lowerRail) { 12 } else { 3 })) $ti[0]
    # Subtle cyan energy glow reflection pip near gap edge
    Set-Px $bmp ($rx + 7) ($ry + $(if ($lowerRail) { 0 } else { 15 })) $cy[2]
    Set-Px $bmp ($rx + 8) ($ry + $(if ($lowerRail) { 0 } else { 15 })) $cy[3]
}

function Paint-CoilPad($bmp, [int]$u, [int]$v, [string[]]$pal) {
    $rx = $u * 16; $ry = $v * 16
    $c = @($pal | ForEach-Object { HexColor $_ })
    $ob = @($PAL_OBSIDIAN | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt 16; $j++) {
        for ($i = 0; $i -lt 16; $i++) {
            if ($i -le 1 -or $i -ge 14) { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($i -eq 1 -or $i -eq 14) { $ob[3] } else { $ob[0] }); continue }
            if ($i -eq 2 -or $i -eq 13) { Set-Px $bmp ($rx+$i) ($ry+$j) $ob[0]; continue }
            $rib = ($j % 4 -eq 0)
            $center = [Math]::Abs($i - 7.5)
            $idx = if ($rib) { 1 } elseif ($center -lt 2.0) { 4 } elseif ($center -lt 3.5) { 3 } else { 2 }
            Set-Px $bmp ($rx+$i) ($ry+$j) $c[$idx]
        }
    }
}

function Paint-PadSide($bmp, [int]$u, [int]$v, [bool]$upGap) {
    $rx = $u * 16; $ry = $v * 16
    $ob = @($PAL_OBSIDIAN | ForEach-Object { HexColor $_ })
    $cp = @($PAL_COPPER | ForEach-Object { HexColor $_ })
    $cy = @($PAL_CYAN_G1 | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt 16; $j++) {
        for ($i = 0; $i -lt 16; $i++) {
            $dGap = if ($upGap) { $j } else { 15 - $j }
            if ($dGap -le 2) { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($i % 3 -eq 1) { $cy[3] } else { $cy[1] }) }
            elseif ($dGap -ge 6 -and $dGap -le 10) { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($dGap -eq 6) { $cp[4] } elseif ($dGap -eq 10) { $cp[1] } else { $cp[3] }) }
            else { Set-Px $bmp ($rx+$i) ($ry+$j) $(if ($j -eq 0 -or $j -eq 15) { $ob[0] } else { $ob[2] }) }
        }
    }
}

function Paint-GlowStrip($bmp, [int]$u, [int]$v, [string[]]$pal, [bool]$horizCenter) {
    $rx = $u * 16; $ry = $v * 16
    $c = @($pal | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt 16; $j++) {
        for ($i = 0; $i -lt 16; $i++) {
            $d = if ($horizCenter) { [Math]::Abs($j - 7.5) / 7.5 } else { [Math]::Abs($i - 7.5) / 7.5 }
            $rib = if ($horizCenter) { ($i % 4 -eq 0) } else { ($j % 4 -eq 0) }
            $val = 4.2 - $d * 2.8 - $(if ($rib) { 0.8 } else { 0 })
            Set-Px $bmp ($rx+$i) ($ry+$j) $c[[int][Math]::Round((ClampVal $val 0 4))]
        }
    }
}

# ==============================================================================
# Build 256x256 railgun.png
# ==============================================================================
$bmp = New-Atlas 256 256

# Row 0 (Titanium-Slate Rails, Receiver, Charcoal Stock)
Paint-RailSide $bmp 0 0 $false      # w_side (upper rail)
Paint-RailSide $bmp 1 0 $true       # w_side_lo (lower rail)
Paint-Tile $bmp 2 0 $PAL_TITAN -seed 12 -rivets $true -seam $true # w_body (receiver)
Paint-Tile $bmp 3 0 $PAL_TITAN_HI -seed 13 -diag $true            # w_top
Paint-Tile $bmp 4 0 $PAL_TITAN -seed 14 -diag $false              # w_end
Paint-Tile $bmp 5 0 $PAL_CHARCOAL -seed 15 -diag $false           # w_in (dark recessed gap wall)
Paint-Tile $bmp 6 0 $PAL_TITAN_HI -seed 16 -diag $true            # w_edge (crisp chamfer bevel)
Paint-Tile $bmp 7 0 $PAL_TITAN_HI -seed 17 -diag $true            # w_flat
Paint-Tile $bmp 8 0 $PAL_TITAN -seed 18 -rivets $true             # tip_side
Paint-Tile $bmp 9 0 $PAL_TITAN_HI -seed 19 -diag $true            # tip_top
Paint-Tile $bmp 10 0 $PAL_OBSIDIAN -seed 20 -diag $false          # seam
Paint-Tile $bmp 11 0 $PAL_CHARCOAL -seed 21 -rivets $true         # c_side (stock / thumbhole loop)
Paint-Tile $bmp 12 0 $PAL_CHARCOAL -seed 22 -diag $true           # c_top
Paint-Tile $bmp 13 0 $PAL_CHARCOAL -seed 23 -diag $false          # c_flat
Paint-Tile $bmp 14 0 $PAL_TITAN -seed 24 -diag $true              # c_edge (clean bevel highlight!)
Paint-Tile $bmp 15 0 $PAL_OBSIDIAN -seed 25 -diag $false          # c_end

# Row 1 (Scope, Rubber, Pads, Glass, Dials)
Paint-Tile $bmp 0 1 $PAL_OBSIDIAN -seed 30 -rivets $true          # k_side
Paint-Tile $bmp 1 1 $PAL_OBSIDIAN -seed 31 -diag $true            # k_top
Paint-Tile $bmp 2 1 $PAL_OBSIDIAN -seed 32 -diag $false           # k_flat
Paint-Tile $bmp 3 1 $PAL_TITAN -seed 33 -diag $false              # k_edge
# Ribbed rubber butt pad (4,1) & flat (5,1)
$ob = @($PAL_OBSIDIAN | ForEach-Object { HexColor $_ })
for ($j=0;$j -lt 16;$j++) { for ($i=0;$i -lt 16;$i++) {
    Set-Px $bmp (4*16+$i) (16+$j) $(if ($j % 3 -eq 0) { $ob[0] } elseif ($j % 3 -eq 1) { $ob[2] } else { $ob[1] })
    Set-Px $bmp (5*16+$i) (16+$j) $(if (($i + $j) % 2 -eq 0) { $ob[1] } else { $ob[0] })
}}
Paint-Tile $bmp 6 1 $PAL_TITAN_HI -seed 36 -diag $false           # lining (thumbhole inner trim)
# Fillet (7,1)
$th = @($PAL_TITAN_HI | ForEach-Object { HexColor $_ }); $ch = @($PAL_CHARCOAL | ForEach-Object { HexColor $_ })
for ($j=0;$j -lt 16;$j++) { for ($i=0;$i -lt 16;$i++) {
    $d = [Math]::Min([Math]::Min($i, 15-$i), [Math]::Min($j, 15-$j))
    Set-Px $bmp (7*16+$i) (16+$j) $(if ($d -lt 4) { $th[3] } else { $ch[2] })
}}
Paint-CoilPad $bmp 8 1 $PAL_CYAN_G1                               # pad_face (visible glowing coils even at idle!)
Paint-PadSide $bmp 9 1 $false                                     # pad_side (copper busbar + cyan rim!)
Paint-PadSide $bmp 10 1 $true                                     # pad_side_up
# Glass lens (11,1)
Paint-Screen $bmp (11*16) 16 16 16 -bgDark "#0b1a24" -bgMid "#123447" -sheen "#378ca3" -glowMid "#4be0f5" -glowHi "#c4fbff" -scanlines $false
# Diagonal bright cyan glint on lens
for ($k=0;$k -lt 10;$k++) { Set-Px $bmp (11*16+3+$k) (16+12-$k) (HexColor "#b8f8ff") }
# Turret cap (12,1) & knob cap (13,1)
$cp = @($PAL_COPPER | ForEach-Object { HexColor $_ })
for ($j=0;$j -lt 16;$j++) { for ($i=0;$i -lt 16;$i++) {
    $dx = $i - 7.5; $dy = $j - 7.5; $r = [Math]::Sqrt($dx*$dx + $dy*$dy)
    if ($r -gt 7.8) { Set-Px $bmp (12*16+$i) (16+$j) ([System.Drawing.Color]::Transparent) }
    elseif ($r -gt 6.5) { Set-Px $bmp (12*16+$i) (16+$j) $ob[0] }
    elseif ($r -gt 5.4) { Set-Px $bmp (12*16+$i) (16+$j) $cp[3] } # copper dial bezel!
    elseif ([Math]::Abs(($dx + $dy)) -lt 1.2 -and [Math]::Abs($dx - $dy) -lt 6.0) { Set-Px $bmp (12*16+$i) (16+$j) $ob[0] }
    else { Set-Px $bmp (12*16+$i) (16+$j) $ch[2] }

    if ($r -gt 7.8) { Set-Px $bmp (13*16+$i) (16+$j) ([System.Drawing.Color]::Transparent) }
    elseif ($r -gt 6.5) { Set-Px $bmp (13*16+$i) (16+$j) $ob[0] }
    elseif ($r -gt 4.8) { Set-Px $bmp (13*16+$i) (16+$j) $ch[3] }
    elseif ($r -lt 2.2) { Set-Px $bmp (13*16+$i) (16+$j) (HexColor "#52e4ff") }
    else { Set-Px $bmp (13*16+$i) (16+$j) $ob[1] }
}}
Paint-GlowCore $bmp (14*16) 16 16 16 $PAL_CYAN_OFF                # dot_off
Paint-GlowCore $bmp (15*16) 16 16 16 $PAL_CYAN_G3                 # dot_on

# Row 2 (Knurl, Reactor Window, Glow Levels 1..3)
for ($j=0;$j -lt 16;$j++) { for ($i=0;$i -lt 16;$i++) {
    Set-Px $bmp $i (32+$j) $(if ($i % 2 -eq 0) { $ch[3] } else { $ob[0] })
}}
Paint-Screen $bmp 16 32 16 16 -bgDark "#0a1c26" -bgMid "#103040" -sheen "#287691" -glowMid "#2cd2ed" -glowHi "#a6f8ff" -scanlines $true
Paint-CoilPad   $bmp 2  2 $PAL_CYAN_G1; Paint-GlowStrip $bmp 3  2 $PAL_CYAN_G1 $true; Paint-GlowStrip $bmp 4  2 $PAL_CYAN_G1 $true; Paint-GlowStrip $bmp 5  2 $PAL_CYAN_G1 $true
Paint-CoilPad   $bmp 6  2 $PAL_CYAN_G2; Paint-GlowStrip $bmp 7  2 $PAL_CYAN_G2 $true; Paint-GlowStrip $bmp 8  2 $PAL_CYAN_G2 $true; Paint-GlowStrip $bmp 9  2 $PAL_CYAN_G2 $true
Paint-CoilPad   $bmp 10 2 $PAL_CYAN_G3; Paint-GlowStrip $bmp 11 2 $PAL_CYAN_G3 $true; Paint-GlowStrip $bmp 12 2 $PAL_CYAN_G3 $true; Paint-GlowStrip $bmp 13 2 $PAL_CYAN_G3 $true

# Row 3: under_side (128x16), grille (16x16), selector (32x16)
Paint-Vents $bmp 0 48 128 16 $PAL_TITAN -horizontal $true
for ($i=2;$i -lt 126;$i++) {
    # Bright copper top busbar & incandescent cyan cooling vents inside lower shroud!
    Set-Px $bmp $i 49 $cp[3]; Set-Px $bmp $i 50 $cp[2]
    if (($i % 8 -in @(2,3,4,5)) -and $i -gt 4 -and $i -lt 122) {
        Set-Px $bmp $i 55 (HexColor "#4be4ff"); Set-Px $bmp $i 56 (HexColor "#1e99b5")
    }
}
Paint-Vents $bmp 128 48 16 16 $PAL_OBSIDIAN -horizontal $true
# Selector plate (32x16 at 144,48)
for ($j=0;$j -lt 16;$j++) { for ($i=0;$i -lt 32;$i++) {
    $inSlot = ($i -ge 2 -and $i -le 13 -and $j -ge 4 -and $j -le 11)
    if ($inSlot) {
        if ($i -eq 2 -or $i -eq 13 -or $j -eq 4 -or $j -eq 11) { Set-Px $bmp (144+$i) (48+$j) $ob[0] }
        elseif ($i -in @(4,5) -and $j -in @(7,8)) { Set-Px $bmp (144+$i) (48+$j) $cp[3] }
        else { Set-Px $bmp (144+$i) (48+$j) $th[2] }
    } elseif ($i -ge 20 -and $i -le 26 -and ($j -eq 4 -or $j -eq 11)) {
        Set-Px $bmp (144+$i) (48+$j) $(if ($j -eq 4) { HexColor "#6eeeff" } else { $ch[3] })
    }
}}

# Row 4: plasma arcs (arc_2 at 0..127,64..79; arc_3 at 128..255,64..79)
$rnd = New-Object System.Random 4242
foreach ($lvl in @(0, 1)) {
    $bx = $lvl * 128
    $coreCol = HexColor "#ffffff"
    $midCol  = HexColor $(if ($lvl -eq 0) { "#5ceeff" } else { "#a8faff" })
    $haloCol = HexColor $(if ($lvl -eq 0) { "#1ea8cc" } else { "#3bd9f5" })
    # Vertical plasma jumps between pads
    foreach ($px in @(14, 34, 58, 76, 98, 114)) {
        $cx = $px
        for ($j = 0; $j -lt 16; $j++) {
            $cx = [Math]::Max(2, [Math]::Min(125, $cx + $rnd.Next(-1, 2)))
            Set-Px $bmp ($bx + $cx) (64 + $j) $coreCol
            if ($cx -gt 0) { Set-Px $bmp ($bx + $cx - 1) (64 + $j) $midCol }
            if ($cx -lt 127) { Set-Px $bmp ($bx + $cx + 1) (64 + $j) $midCol }
            if ($lvl -eq 1) {
                if ($cx -gt 1) { Set-Px $bmp ($bx + $cx - 2) (64 + $j) $haloCol }
                if ($cx -lt 126) { Set-Px $bmp ($bx + $cx + 2) (64 + $j) $haloCol }
            }
        }
    }
    if ($lvl -eq 1) {
        # Full-length incandescent plasma bolt running down the acceleration gap!
        $cy = 72
        for ($i = 0; $i -lt 128; $i++) {
            $cy = [Math]::Max(66, [Math]::Min(78, $cy + $rnd.Next(-1, 2)))
            Set-Px $bmp ($bx + $i) $cy $coreCol
            Set-Px $bmp ($bx + $i) ($cy - 1) $midCol
            Set-Px $bmp ($bx + $i) ($cy + 1) $midCol
            Set-Px $bmp ($bx + $i) ($cy - 2) $haloCol
            Set-Px $bmp ($bx + $i) ($cy + 2) $haloCol
        }
    }
}

# Row 5 (y=96..111): Dedicated bright burnished copper busbar tile for 3D side busbars!
Paint-JappaPlate $bmp 0 96 64 16 $PAL_COPPER -seed 77 -softBevel $true -diagSheen $true
# Add crisp copper busbar clamp bands every 12 pixels
$cpD = HexColor "#2c3442"; $cpH = HexColor "#ffbe8c"
for ($i = 0; $i -lt 64; $i++) {
    if ($i % 12 -in @(0, 1)) {
        for ($j = 0; $j -lt 16; $j++) { Set-Px $bmp $i (96+$j) $cpD }
    } elseif ($i % 12 -eq 2) {
        for ($j = 1; $j -lt 15; $j++) { Set-Px $bmp $i (96+$j) $cpH }
    }
}
# Glowing cyan capacitor strip for 3D gap coils (64..95, 96..111)
Paint-CoilPad $bmp 4 6 $PAL_CYAN_G2
Paint-CoilPad $bmp 5 6 $PAL_CYAN_G3

$bmp.Save((Join-Path $texDir "railgun.png"), [System.Drawing.Imaging.ImageFormat]::Png)
$bmp.Dispose()

# ==============================================================================
# Add sculpted 3D Burnished Copper Busbar Strips to railgun.json & railgun_rails.json!
# Preserves 100% of existing elements, glow alignments, sights & display transforms!
# ==============================================================================
function Add-CopperBusbars([string]$fileName) {
    $m = Get-Content (Join-Path $beforeDir $fileName) -Raw | ConvertFrom-Json
    $m.credit = "tomyen $($fileName -replace '\.json$','') - Mojang Jappa 256x256 overhaul (build_railgun.ps1)"
    $list = New-Object System.Collections.ArrayList
    foreach ($el in $m.elements) { [void]$list.Add($el) }
    $uvBus  = UV256 0 96 64 16
    $uvEnd  = UV256 0 96 8 8
    $uvCoil = UV256 64 96 16 16
    $bars = @(
        # Upper rail flanking copper busbars (left/right outer faces)
        @{ n = "copper_bus_ul"; f = @(6.55, 9.85, -12.0); t = @(6.8, 10.45, 0.9); uv = $uvBus },
        @{ n = "copper_bus_ur"; f = @(9.2,  9.85, -12.0); t = @(9.45, 10.45, 0.9); uv = $uvBus },
        # Lower rail flanking copper busbars
        @{ n = "copper_bus_ll"; f = @(6.55, 7.55, -12.0); t = @(6.8, 8.15, 0.9); uv = $uvBus },
        @{ n = "copper_bus_lr"; f = @(9.2,  7.55, -12.0); t = @(9.45, 8.15, 0.9); uv = $uvBus },
        # Glowing plasma capacitor bridge coils recessed at the rear of the gap
        @{ n = "cap_coil_1"; f = @(7.2, 8.5, -1.2); t = @(8.8, 9.5, -0.5); uv = $uvCoil; glow = 12 },
        @{ n = "cap_coil_2"; f = @(7.2, 8.5, -2.5); t = @(8.8, 9.5, -1.8); uv = $uvCoil; glow = 12 },
        @{ n = "cap_coil_3"; f = @(7.2, 8.5, -3.8); t = @(8.8, 9.5, -3.1); uv = $uvCoil; glow = 12 }
    )
    if ($fileName -eq "railgun.json") {
        # Sleek copper busbar bridge plates on receiver flanks
        $bars += @(
            @{ n = "copper_rcv_l"; f = @(6.3, 9.3, 1.2); t = @(6.5, 10.1, 2.5); uv = $uvBus },
            @{ n = "copper_rcv_r"; f = @(9.5, 9.3, 1.2); t = @(9.7, 10.1, 2.5); uv = $uvBus }
        )
    }
    foreach ($b in $bars) {
        $el = [ordered]@{
            name  = $b.n
            from  = $b.f
            to    = $b.t
            faces = [ordered]@{
                north = [ordered]@{ uv = $uvEnd; texture = "#railgun" }
                south = [ordered]@{ uv = $uvEnd; texture = "#railgun" }
                east  = [ordered]@{ uv = $b.uv;  texture = "#railgun" }
                west  = [ordered]@{ uv = $b.uv;  texture = "#railgun" }
                up    = [ordered]@{ uv = $b.uv;  texture = "#railgun" }
                down  = [ordered]@{ uv = $b.uv;  texture = "#railgun" }
            }
        }
        if ($b.glow) { $el["light_emission"] = $b.glow }
        [void]$list.Add([PSCustomObject]$el)
    }
    $m.elements = $list
    Save-Utf8NoBom (Join-Path $modDir $fileName) ($m | ConvertTo-Json -Depth 14)
    Write-Host "Updated $fileName ($($m.elements.Count) elements)" -ForegroundColor Green
}

Add-CopperBusbars "railgun.json"
Add-CopperBusbars "railgun_rails.json"
Write-Host "Successfully upgraded railgun.png (256x256), railgun.json, and railgun_rails.json!" -ForegroundColor Cyan
