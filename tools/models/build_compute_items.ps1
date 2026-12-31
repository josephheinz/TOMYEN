# ==============================================================================
# Build Script: 7 Sculpted 3D Compute & Exotic Item Models (Mojang Jappa Style)
#   1. cpu_node            (models/item/cpu_node.json)
#   2. ram_module          (models/item/ram_module.json)
#   3. silicon_wafer       (models/item/silicon_wafer.json)
#   4. singularity_silicon (models/item/singularity_silicon.json)
#   5. safety_chip         (models/item/safety_chip.json)
#   6. frontier_core       (models/item/frontier_core.json)
#   7. magic_smoke         (models/item/magic_smoke.json)
#
# Strict 2.000 px/voxel (128x128 atlas per item) - 0 mixels, 0 stretch, 0 errors
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$rootDir = "C:\Users\unima\github\TOMYEN"
$texDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\textures\item"
$modDir  = Join-Path $rootDir "src\main\resources\assets\tomyen\models\item"
New-Item -ItemType Directory -Force -Path $texDir | Out-Null
New-Item -ItemType Directory -Force -Path $modDir | Out-Null

# ==============================================================================
# Shared Shelf Packer + Exact UV Helpers
# ==============================================================================
function New-Packer([int]$W = 128, [int]$H = 128) {
    return @{ W = $W; H = $H; X = 1; Y = 1; RowH = 0; Cache = @{} }
}

function Pack-Rect($pk, [int]$rw, [int]$rh, [string]$key = "") {
    if ($key -and $pk.Cache.ContainsKey($key)) {
        return $pk.Cache[$key]
    }
    if ($pk.X + $rw + 1 -gt $pk.W) {
        $pk.X = 1
        $pk.Y += $pk.RowH + 1
        $pk.RowH = 0
    }
    if ($pk.Y + $rh + 1 -gt $pk.H) {
        throw "Atlas overflow packing ${rw}x${rh} (key='$key') at y=$($pk.Y)!"
    }
    $r = @{ x = $pk.X; y = $pk.Y; w = $rw; h = $rh; isNew = $true }
    $pk.X += $rw + 1
    if ($rh -gt $pk.RowH) { $pk.RowH = $rh }
    if ($key) { $pk.Cache[$key] = @{ x = $r.x; y = $r.y; w = $r.w; h = $r.h; isNew = $false } }
    return $r
}

function Save-Utf8NoBom([string]$path, [string]$content) {
    $enc = New-Object System.Text.UTF8Encoding($false)
    [System.IO.File]::WriteAllText($path, $content, $enc)
}

function Save-Model($model, [string]$id, $bmp, [string]$atlasName) {
    Audit-Model $model $id
    $bmp.Save((Join-Path $texDir $atlasName), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    $json = $model | ConvertTo-Json -Depth 12
    Save-Utf8NoBom (Join-Path $modDir "$id.json") $json
}

# Build a cube with strict 0.5-voxel-aligned dimensions and auto-packed exact Jappa UVs
function Add-JappaCube {
    param(
        $pk, $bmp,
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [string[]]$pal,
        [string]$matKey = "",
        $rot = $null,
        [int]$light = 0,
        [double]$inflate = 0.0,
        [int]$seed = 1,
        [bool]$rivets = $false,
        [bool]$panelSeam = $false,
        [bool]$diagSheen = $true,
        [bool]$softBevel = $true,
        [bool]$aoBottom = $false,
        [bool]$aoTop = $false,
        [bool]$glowCore = $false,
        [string[]]$upPal = $null,
        [string[]]$downPal = $null,
        [hashtable]$customPainters = @{}
    )
    $dx = [Math]::Round(($to[0] - $from[0]) * 2.0) / 2.0
    $dy = [Math]::Round(($to[1] - $from[1]) * 2.0) / 2.0
    $dz = [Math]::Round(($to[2] - $from[2]) * 2.0) / 2.0
    if ($dx -le 0 -or $dy -le 0 -or $dz -le 0) {
        throw "Invalid zero/neg dimension on $name : ${dx}x${dy}x${dz}"
    }
    $faces = [ordered]@{}
    $dims = @{
        north = @([int]($dx * 2), [int]($dy * 2))
        south = @([int]($dx * 2), [int]($dy * 2))
        east  = @([int]($dz * 2), [int]($dy * 2))
        west  = @([int]($dz * 2), [int]($dy * 2))
        up    = @([int]($dx * 2), [int]($dz * 2))
        down  = @([int]($dx * 2), [int]($dz * 2))
    }
    foreach ($dir in @("north","south","east","west","up","down")) {
        $pw = $dims[$dir][0]
        $ph = $dims[$dir][1]
        $hasCustom = $customPainters.ContainsKey($dir)
        $fPal = $pal
        if ($dir -eq "up" -and $upPal) { $fPal = $upPal }
        if ($dir -eq "down" -and $downPal) { $fPal = $downPal }
        $cacheKey = ""
        if (-not $hasCustom -and $matKey) {
            $faceGrp = if ($dir -eq "up" -and $upPal) { "up" } elseif ($dir -eq "down" -and $downPal) { "down" } else { "side" }
            $cacheKey = "${matKey}_${faceGrp}_${pw}x${ph}"
        }
        $rc = Pack-Rect $pk $pw $ph $cacheKey
        if ($rc.isNew) {
            if ($hasCustom) {
                & $customPainters[$dir] $bmp $rc.x $rc.y $pw $ph
            } elseif ($glowCore) {
                Paint-GlowCore $bmp $rc.x $rc.y $pw $ph $fPal
            } else {
                Paint-JappaPlate $bmp $rc.x $rc.y $pw $ph $fPal -seed ($seed + $dir.Length) -rivets ($rivets -and $pw -ge 4 -and $ph -ge 4) -panelSeam ($panelSeam -and $pw -ge 8 -and $ph -ge 4) -aoBottom $aoBottom -aoTop $aoTop -diagSheen $diagSheen -softBevel $softBevel
            }
        }
        $faces[$dir] = FaceObj (Make-UV $rc.x $rc.y $pw $ph $pk.W $pk.H) 0 "#0"
    }
    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

# Custom pixel painters helpers
function Fill-RectPx($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, $col) {
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

function RotSpec([double]$x, [double]$y, [double]$z, [string]$axis, [double]$angle) {
    return [ordered]@{ origin = @($x, $y, $z); axis = $axis; angle = $angle }
}

# Common refined palettes (Mojang Jappa 5-tone hue-shifted ramps)
$PAL_SUBSTRATE  = @("#171c24", "#242c38", "#354052", "#4a576e", "#63728c")
$PAL_PCB_TEAL   = @("#102b24", "#184236", "#235c4b", "#337d66", "#50a386")
$PAL_NICKEL     = @("#566070", "#768294", "#98a6b8", "#bcc9d9", "#e1ebf5")
$PAL_TITANIUM   = @("#3f4959", "#5c697d", "#7e8ea6", "#a8b8cf", "#dce7f5")
$PAL_GOLD       = @("#5e3f12", "#8f621d", "#c28c2e", "#e8bd54", "#fff09e")
$PAL_BRASS      = @("#543b14", "#805c21", "#ad8332", "#d6ab4d", "#f5d77d")
$PAL_COPPER     = @("#572a1c", "#82402b", "#ad5c40", "#d4805b", "#f0ac84")
$PAL_COBALT_ALU = @("#142547", "#1e3a6e", "#2d5699", "#4678c4", "#7baee8")
$PAL_CYAN_LED   = @("#0d5263", "#18889c", "#2bc9db", "#7af5ff", "#e0ffff")
$PAL_CERAMIC    = @("#1f232b", "#2f3542", "#424a5c", "#59647a", "#78859e")
$PAL_BONE_CER   = @("#6e6858", "#918a77", "#b5ae9a", "#d6cfb9", "#f0ead6")
$PAL_EMERALD    = @("#104a26", "#1a753c", "#2ead59", "#60e086", "#c4ffd6")
$PAL_SILICON    = @("#141933", "#1f2b54", "#2e447d", "#486ba8", "#7aaee0")
$PAL_OBSID_VIO  = @("#130c21", "#21163b", "#35235c", "#53388a", "#7d58bd")
$PAL_SING_CORE  = @("#2c1259", "#612ba8", "#a154f5", "#70e8ff", "#f2ffff")
$PAL_CORK       = @("#5e3c20", "#825632", "#a67346", "#c99665", "#e6be91")
$PAL_SMOKE_MAIN = @("#221242", "#4a2485", "#8a42d6", "#38c7d4", "#a8ffff")
$PAL_SMOKE_SOOT = @("#181629", "#292542", "#3e3761", "#5b5185", "#857cb0")
$PAL_SOOT_GLOW  = @("#1a1033", "#362066", "#5e38a8", "#2d9db8", "#7ef2f5")

# ==============================================================================
# 1. CPU NODE (cpu_node)
# ==============================================================================
Write-Host "Building cpu_node..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas 128 128; $els = New-Object System.Collections.ArrayList

# LGA underside contact pin grid painter (9x9 px)
$paintLgaDown = {
    param($b, $rx, $ry, $rw, $rh)
    $dk = HexColor "#2c2414"; $g1 = HexColor "#b8872b"; $g2 = HexColor "#edc558"; $g3 = HexColor "#fff09e"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $border = ($i -eq 0 -or $j -eq 0 -or $i -eq ($rw - 1) -or $j -eq ($rh - 1))
            if ($border) { Set-Px $b ($rx+$i) ($ry+$j) $g1 }
            elseif ((($i + $j) % 2) -eq 0) { Set-Px $b ($rx+$i) ($ry+$j) $(if (($i+$j) % 4 -eq 0) { $g3 } else { $g2 }) }
            else { Set-Px $b ($rx+$i) ($ry+$j) $dk }
        }
    }
}

# Laser-etched server CPU PCB top with copper bus traces & corner gold marks (22x22 px)
$paintCpuPcbTop = {
    param($b, $rx, $ry, $rw, $rh)
    Paint-JappaPlate $b $rx $ry $rw $rh $PAL_PCB_TEAL -seed 17 -diagSheen $false -softBevel $true
    $tr = HexColor "#3b9174"; $tr2 = HexColor "#54b090"; $gd = HexColor "#d4a644"; $gH = HexColor "#f5d77d"; $dk = HexColor "#0c241d"
    # Radial bus traces around IHS perimeter
    for ($k = 2; $k -lt ($rw - 2); $k++) {
        if ($k % 2 -eq 0) {
            Set-Px $b ($rx+$k) ($ry+1) $tr; Set-Px $b ($rx+$k) ($ry+2) $tr2
            Set-Px $b ($rx+$k) ($ry+$rh-2) $tr; Set-Px $b ($rx+$k) ($ry+$rh-3) $tr2
            Set-Px $b ($rx+1) ($ry+$k) $tr; Set-Px $b ($rx+2) ($ry+$k) $tr2
            Set-Px $b ($rx+$rw-2) ($ry+$k) $tr; Set-Px $b ($rx+$rw-3) ($ry+$k) $tr2
        }
    }
    # Pin-1 gold corner triangle
    Set-Px $b ($rx+1) ($ry+1) $gH; Set-Px $b ($rx+2) ($ry+1) $gd; Set-Px $b ($rx+1) ($ry+2) $gd
    # Test pad dots on corners
    foreach ($pt in @(@(($rw-2), 1), @(1, ($rh-2)), @(($rw-2), ($rh-2)))) {
        Set-Px $b ($rx+$pt[0]) ($ry+$pt[1]) $gd
    }
    # Shadow bed under IHS
    for ($j = 4; $j -lt ($rh-4); $j++) {
        for ($i = 4; $i -lt ($rw-4); $i++) {
            Set-Px $b ($rx+$i) ($ry+$j) $dk
        }
    }
}

# Brushed-nickel IHS laser-etched top cap (12x14 px)
$paintIhsTop = {
    param($b, $rx, $ry, $rw, $rh)
    Paint-JappaPlate $b $rx $ry $rw $rh $PAL_NICKEL -seed 23 -diagSheen $true -softBevel $true
    $et = HexColor "#404a59"; $etL = HexColor "#5c697d"; $cy = HexColor "#3ac9d9"; $cyH = HexColor "#a8f7ff"; $gd = HexColor "#e8bd54"
    # Inner etched die outline
    for ($i = 2; $i -lt ($rw - 2); $i++) {
        Set-Px $b ($rx+$i) ($ry+2) $etL; Set-Px $b ($rx+$i) ($ry+$rh-3) $etL
    }
    for ($j = 2; $j -lt ($rh - 2); $j++) {
        Set-Px $b ($rx+2) ($ry+$j) $etL; Set-Px $b ($rx+$rw-3) ($ry+$j) $etL
    }
    # Central laser-etched TOMYEN neural core glyph (diamond + cyan node)
    $cx = [int]($rw / 2); $cy0 = [int]($rh / 2)
    Set-Px $b ($rx+$cx-1) ($ry+$cy0-2) $et; Set-Px $b ($rx+$cx) ($ry+$cy0-2) $et
    Set-Px $b ($rx+$cx-1) ($ry+$cy0+1) $et; Set-Px $b ($rx+$cx) ($ry+$cy0+1) $et
    Set-Px $b ($rx+$cx-2) ($ry+$cy0-1) $et; Set-Px $b ($rx+$cx-2) ($ry+$cy0) $et
    Set-Px $b ($rx+$cx+1) ($ry+$cy0-1) $et; Set-Px $b ($rx+$cx+1) ($ry+$cy0) $et
    Set-Px $b ($rx+$cx-1) ($ry+$cy0-1) $cy; Set-Px $b ($rx+$cx) ($ry+$cy0-1) $cyH
    Set-Px $b ($rx+$cx-1) ($ry+$cy0) $cy;   Set-Px $b ($rx+$cx) ($ry+$cy0) $cy
    # Micro serial laser marks top & bottom
    for ($k = 3; $k -lt ($rw-3); $k += 2) {
        Set-Px $b ($rx+$k) ($ry+4) $et
        Set-Px $b ($rx+$k) ($ry+$rh-5) $et
    }
    # Pin-1 etched corner triangle
    Set-Px $b ($rx+1) ($ry+1) $gd
}

# 4x LGA Gold Contact Pad Quadrants (4.5x0.5x4.5 each -> 9x9 underside)
foreach ($q in @(
    @("lga_nw", @(3.0, 5.5, 3.0), @(7.5, 6.0, 7.5)),
    @("lga_ne", @(8.5, 5.5, 3.0), @(13.0, 6.0, 7.5)),
    @("lga_sw", @(3.0, 5.5, 8.5), @(7.5, 6.0, 13.0)),
    @("lga_se", @(8.5, 5.5, 8.5), @(13.0, 6.0, 13.0))
)) {
    [void]$els.Add((Add-JappaCube $pk $bmp $q[0] $q[1] $q[2] $PAL_GOLD -matKey "cpu_lga" -seed 41 -customPainters @{ down = $paintLgaDown }))
}
# Central gold ground ring cross bridge
[void]$els.Add((Add-JappaCube $pk $bmp "lga_center_cap" @(6.5, 5.5, 6.5) @(9.5, 6.0, 9.5) $PAL_BRASS -matKey "cpu_lga_mid" -seed 44))

# Dark fiberglass substrate carrier base (12x1x12)
[void]$els.Add((Add-JappaCube $pk $bmp "substrate_base" @(2.0, 6.0, 2.0) @(14.0, 7.0, 14.0) $PAL_SUBSTRATE -matKey "cpu_sub" -seed 5 -aoTop $true))

# Green-teal fiberglass PCB layer (11x0.5x11)
[void]$els.Add((Add-JappaCube $pk $bmp "pcb_layer" @(2.5, 7.0, 2.5) @(13.5, 7.5, 13.5) $PAL_PCB_TEAL -matKey "cpu_pcb" -seed 11 -customPainters @{ up = $paintCpuPcbTop }))

# Pin-1 diagonal gold marker triangle at NW corner (45 deg!)
[void]$els.Add((Add-JappaCube $pk $bmp "pin1_marker" @(2.5, 7.5, 2.5) @(3.5, 8.0, 3.5) $PAL_GOLD -matKey "cpu_pin1" -rot (RotSpec 3.0 7.75 3.0 "y" 45) -inflate (-0.008) -seed 7))

# Stepped brushed-nickel IHS lower flange (8x1x8)
[void]$els.Add((Add-JappaCube $pk $bmp "ihs_flange" @(4.0, 7.5, 4.0) @(12.0, 8.5, 12.0) $PAL_TITANIUM -matKey "cpu_ihs_fl" -rivets $true -seed 19 -aoBottom $true))

# Left & Right retention mounting ears/wings + angled spring latches (+-22.5 deg)
[void]$els.Add((Add-JappaCube $pk $bmp "ihs_wing_w" @(3.0, 7.5, 6.0) @(4.0, 8.0, 10.0) $PAL_TITANIUM -matKey "cpu_wing" -seed 25))
[void]$els.Add((Add-JappaCube $pk $bmp "ihs_wing_e" @(12.0, 7.5, 6.0) @(13.0, 8.0, 10.0) $PAL_TITANIUM -matKey "cpu_wing" -seed 25))
[void]$els.Add((Add-JappaCube $pk $bmp "wing_latch_w" @(3.0, 8.0, 6.5) @(4.0, 8.5, 9.5) $PAL_NICKEL -matKey "cpu_latch" -rot (RotSpec 4.0 8.0 8.0 "z" (-22.5)) -inflate (-0.008) -seed 28))
[void]$els.Add((Add-JappaCube $pk $bmp "wing_latch_e" @(12.0, 8.0, 6.5) @(13.0, 8.5, 9.5) $PAL_NICKEL -matKey "cpu_latch" -rot (RotSpec 12.0 8.0 8.0 "z" 22.5) -inflate (-0.008) -seed 28))

# Stepped IHS cap core (octagonal chamfered feel using 2 cross slabs + 4x 45-deg corner bevels!)
[void]$els.Add((Add-JappaCube $pk $bmp "ihs_cap_main" @(5.0, 8.5, 4.5) @(11.0, 9.5, 11.5) $PAL_NICKEL -matKey "cpu_ihs_cap" -seed 31 -customPainters @{ up = $paintIhsTop }))
[void]$els.Add((Add-JappaCube $pk $bmp "ihs_cap_cross" @(4.5, 8.5, 5.0) @(11.5, 9.5, 11.0) $PAL_NICKEL -matKey "cpu_ihs_side" -inflate (-0.01) -seed 32))
foreach ($c in @(
    @("ihs_chm_nw", @(4.5, 8.5, 4.5), @(5.5, 9.5, 5.5), @(5.0, 9.0, 5.0)),
    @("ihs_chm_ne", @(10.5, 8.5, 4.5), @(11.5, 9.5, 5.5), @(11.0, 9.0, 5.0)),
    @("ihs_chm_sw", @(4.5, 8.5, 10.5), @(5.5, 9.5, 11.5), @(5.0, 9.0, 11.0)),
    @("ihs_chm_se", @(10.5, 8.5, 10.5), @(11.5, 9.5, 11.5), @(11.0, 9.0, 11.0))
)) {
    [void]$els.Add((Add-JappaCube $pk $bmp $c[0] $c[1] $c[2] $PAL_TITANIUM -matKey "cpu_chm" -rot (RotSpec $c[3][0] $c[3][1] $c[3][2] "y" 45) -inflate (-0.012) -seed 36))
}

# Tiny laser-etched cyan core micro-LED node slightly proud atop the IHS
[void]$els.Add((Add-JappaCube $pk $bmp "ihs_core_mark" @(7.5, 9.0, 7.5) @(8.5, 9.5, 8.5) $PAL_CYAN_LED -matKey "cpu_mark" -rot (RotSpec 8.0 9.25 8.0 "y" 45) -light 8 -glowCore $true -inflate (0.04)))

# 8x SMD Gold Capacitors around North, South, East, West PCB margins
foreach ($smd in @(
    @("smd_n1", @(5.0, 7.5, 3.0), @(6.5, 8.0, 3.5)),
    @("smd_n2", @(9.5, 7.5, 3.0), @(11.0, 8.0, 3.5)),
    @("smd_s1", @(5.0, 7.5, 12.5), @(6.5, 8.0, 13.0)),
    @("smd_s2", @(9.5, 7.5, 12.5), @(11.0, 8.0, 13.0)),
    @("smd_w1", @(3.0, 7.5, 4.5), @(3.5, 8.0, 5.5)),
    @("smd_w2", @(3.0, 7.5, 10.5), @(3.5, 8.0, 11.5)),
    @("smd_e1", @(12.5, 7.5, 4.5), @(13.0, 8.0, 5.5)),
    @("smd_e2", @(12.5, 7.5, 10.5), @(13.0, 8.0, 11.5))
)) {
    [void]$els.Add((Add-JappaCube $pk $bmp $smd[0] $smd[1] $smd[2] $PAL_GOLD -matKey "cpu_smd" -seed 51))
}

$cpuModel = [ordered]@{
    format_version = "26.3"
    textures = [ordered]@{ "0" = "tomyen:item/cpu_node_atlas"; particle = "tomyen:item/cpu_node_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(48, 225, 0); translation = @(0, 0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(90, 0, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(35, 45, 0); translation = @(0, 2, 1); scale = @(0.55, 0.55, 0.55) }
        firstperson_righthand = [ordered]@{ rotation = @(20, 45, 0); translation = @(1, 2.5, 0); scale = @(0.6, 0.6, 0.6) }
        firstperson_lefthand = [ordered]@{ rotation = @(20, 45, 0); translation = @(1, 2.5, 0); scale = @(0.6, 0.6, 0.6) }
    }
}
Save-Model $cpuModel "cpu_node" $bmp "cpu_node_atlas.png"


# ==============================================================================
# 2. RAM MODULE (ram_module)
# ==============================================================================
Write-Host "Building ram_module..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas 128 128; $els = New-Object System.Collections.ArrayList

# Gold edge connector contact fingers painter (N/S vertical golden stripes)
$paintGoldFingers = {
    param($b, $rx, $ry, $rw, $rh)
    $gD = HexColor "#634312"; $gM = HexColor "#c9952c"; $gH = HexColor "#f5d77d"; $pcb = HexColor "#1b2430"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if (($i % 2) -eq 0) {
                Set-Px $b ($rx+$i) ($ry+$j) $(if ($j -eq 0) { $gH } elseif ($j -eq ($rh-1)) { $gD } else { $gM })
            } else {
                Set-Px $b ($rx+$i) ($ry+$j) $pcb
            }
        }
    }
}

# Anodized cobalt RAM armor plate with diagonal brushed chevron vents (28x10 px)
$paintRamArmor = {
    param($b, $rx, $ry, $rw, $rh)
    Paint-JappaPlate $b $rx $ry $rw $rh $PAL_COBALT_ALU -seed 13 -diagSheen $true -softBevel $true -aoBottom $true
    $dk = HexColor "#0e1a33"; $hi = HexColor "#8fc4f7"; $cy = HexColor "#3be0ed"; $ti = HexColor "#96a8bd"
    # Diagonal cooling slot accents left & right
    for ($s = 0; $s -lt 3; $s++) {
        $bx = 3 + $s * 2
        for ($j = 2; $j -lt ($rh - 2); $j++) {
            $ox = $bx + [int]($j / 2)
            $ox2 = $rw - 1 - $ox
            Set-Px $b ($rx + $ox) ($ry + $j) $dk
            if ($ox + 1 -lt $rw) { Set-Px $b ($rx + $ox + 1) ($ry + $j) $hi }
            Set-Px $b ($rx + $ox2) ($ry + $j) $dk
            if ($ox2 - 1 -ge 0) { Set-Px $b ($rx + $ox2 - 1) ($ry + $j) $hi }
        }
    }
    # Center silver nameplate badge with sleek cyan telemetry strip
    $mid = [int]($rw / 2)
    Fill-RectPx $b ($rx + $mid - 4) ($ry + 3) 8 4 (HexColor "#253142")
    Fill-RectPx $b ($rx + $mid - 3) ($ry + 4) 6 2 $ti
    Fill-RectPx $b ($rx + $mid - 2) ($ry + 4) 4 1 $cy
    # Top edge bright bevel line
    for ($i = 1; $i -lt ($rw - 1); $i++) { Set-Px $b ($rx+$i) ($ry+0) $hi }
}

# Glowing cyan RGB/telemetry diffuser painter
$paintRgbBar = {
    param($b, $rx, $ry, $rw, $rh)
    $cols = @($PAL_CYAN_LED | ForEach-Object { HexColor $_ })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $pulse = [Math]::Sin($i * 0.65) * 0.5 + 0.5
            $v = 2.6 + $pulse * 1.4
            if ($j -eq 0 -or $j -eq ($rh - 1)) { $v -= 0.7 }
            $idx = [int][Math]::Round((ClampVal $v 1 4))
            Set-Px $b ($rx+$i) ($ry+$j) $cols[$idx]
        }
    }
}

# Dark slate PCB core (14x5.5x1, slightly inset so zero z-fighting with heatspreader flanks!)
[void]$els.Add((Add-JappaCube $pk $bmp "dimm_pcb" @(1.0, 5.0, 7.5) @(15.0, 10.5, 8.5) $PAL_SUBSTRATE -matKey "ram_pcb" -inflate (-0.016) -seed 3))

# Gold edge connector fingers with authentic off-center DDR notch (gap x=8.5..9.5)
[void]$els.Add((Add-JappaCube $pk $bmp "pins_left" @(1.5, 4.0, 7.5) @(8.5, 5.0, 8.5) $PAL_GOLD -matKey "ram_pins_l" -inflate (-0.008) -customPainters @{ north = $paintGoldFingers; south = $paintGoldFingers }))
[void]$els.Add((Add-JappaCube $pk $bmp "pins_right" @(9.5, 4.0, 7.5) @(14.5, 5.0, 8.5) $PAL_GOLD -matKey "ram_pins_r" -inflate (-0.008) -customPainters @{ north = $paintGoldFingers; south = $paintGoldFingers }))

# Twin beveled anodized-cobalt heatspreader main shell (14x5x2)
[void]$els.Add((Add-JappaCube $pk $bmp "heatspreader_body" @(1.0, 6.0, 7.0) @(15.0, 11.0, 9.0) $PAL_COBALT_ALU -matKey "ram_hs" -seed 15 -customPainters @{ north = $paintRamArmor; south = $paintRamArmor }))

# Brushed titanium end-cap armor brackets flanking the light bar (L & R)
[void]$els.Add((Add-JappaCube $pk $bmp "cap_left" @(1.0, 11.0, 6.5) @(3.0, 12.0, 9.5) $PAL_TITANIUM -matKey "ram_cap" -rivets $true -seed 21))
[void]$els.Add((Add-JappaCube $pk $bmp "cap_right" @(13.0, 11.0, 6.5) @(15.0, 12.0, 9.5) $PAL_TITANIUM -matKey "ram_cap" -rivets $true -seed 21))

# Angled beveled side cheek fins (+-22.5 deg Z-tilt chevrons neatly tucked inside heatspreader!)
foreach ($fin in @(
    @("fin_l1", @(2.5, 6.5, 6.5), @(3.5, 10.0, 7.0), @(3.0, 8.25, 6.75), -22.5),
    @("fin_l2", @(4.5, 6.5, 6.5), @(5.5, 10.0, 7.0), @(5.0, 8.25, 6.75), -22.5),
    @("fin_r1", @(10.5, 6.5, 6.5), @(11.5, 10.0, 7.0), @(11.0, 8.25, 6.75), 22.5),
    @("fin_r2", @(12.5, 6.5, 6.5), @(13.5, 10.0, 7.0), @(13.0, 8.25, 6.75), 22.5),
    @("fin_bl1", @(2.5, 6.5, 9.0), @(3.5, 10.0, 9.5), @(3.0, 8.25, 9.25), -22.5),
    @("fin_bl2", @(4.5, 6.5, 9.0), @(5.5, 10.0, 9.5), @(5.0, 8.25, 9.25), -22.5),
    @("fin_br1", @(10.5, 6.5, 9.0), @(11.5, 10.0, 9.5), @(11.0, 8.25, 9.25), 22.5),
    @("fin_br2", @(12.5, 6.5, 9.0), @(13.5, 10.0, 9.5), @(13.0, 8.25, 9.25), 22.5)
)) {
    [void]$els.Add((Add-JappaCube $pk $bmp $fin[0] $fin[1] $fin[2] $PAL_NICKEL -matKey "ram_fin" -rot (RotSpec $fin[3][0] $fin[3][1] $fin[3][2] "z" $fin[4]) -inflate (-0.008) -seed 29))
}

# Raised center titanium crest bridges framing the telemetry bar
[void]$els.Add((Add-JappaCube $pk $bmp "bridge_l" @(6.0, 11.0, 6.5) @(6.5, 12.5, 9.5) $PAL_TITANIUM -matKey "ram_br" -inflate (-0.008) -seed 33))
[void]$els.Add((Add-JappaCube $pk $bmp "bridge_r" @(9.5, 11.0, 6.5) @(10.0, 12.5, 9.5) $PAL_TITANIUM -matKey "ram_br" -inflate (-0.008) -seed 33))

# Glowing cyan RGB/telemetry top light bar (light_emission: 10)
[void]$els.Add((Add-JappaCube $pk $bmp "rgb_diffuser" @(3.0, 11.0, 7.0) @(13.0, 12.0, 9.0) $PAL_CYAN_LED -matKey "ram_rgb" -light 10 -inflate (-0.012) -customPainters @{ north = $paintRgbBar; south = $paintRgbBar; up = $paintRgbBar }))

# Top bevel center crest fins tilted slightly (+-22.5 deg) at shoulders for sharp high-tech silhouette
[void]$els.Add((Add-JappaCube $pk $bmp "crest_w" @(1.5, 11.5, 7.0) @(3.0, 12.5, 9.0) $PAL_COBALT_ALU -matKey "ram_crest" -rot (RotSpec 3.0 12.0 8.0 "z" 22.5) -inflate (-0.008) -seed 37))
[void]$els.Add((Add-JappaCube $pk $bmp "crest_e" @(13.0, 11.5, 7.0) @(14.5, 12.5, 9.0) $PAL_COBALT_ALU -matKey "ram_crest" -rot (RotSpec 13.0 12.0 8.0 "z" (-22.5)) -inflate (-0.008) -seed 37))

$ramModel = [ordered]@{
    format_version = "26.3"
    textures = [ordered]@{ "0" = "tomyen:item/ram_module_atlas"; particle = "tomyen:item/ram_module_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(22, 145, 0); translation = @(0, 0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.6, 0.6, 0.6) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
        firstperson_lefthand = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
    }
}
Save-Model $ramModel "ram_module" $bmp "ram_module_atlas.png"


# ==============================================================================
# 3. SILICON WAFER (silicon_wafer)
# ==============================================================================
Write-Host "Building silicon_wafer..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas 128 128; $els = New-Object System.Collections.ArrayList

# Mirror-iridescent dark-indigo silicon face (seamless across 0/45 deg octagonal merge — NO harsh square frame!)
$paintWaferFace = {
    param($b, $rx, $ry, $rw, $rh)
    $bg0 = HexColor "#0e1326"; $bg1 = HexColor "#18244a"; $bg2 = HexColor "#263c73"
    $cy1 = HexColor "#2ea8b5"; $cy2 = HexColor "#7ff0eb"; $mg = HexColor "#6e4db5"; $mgH = HexColor "#b48ef0"
    $scr = HexColor "#0c1124"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            # Etched die grid lines every 4 px
            $gx = $i % 4; $gy = $j % 4
            if ($gx -eq 3 -or $gy -eq 3) {
                Set-Px $b ($rx+$i) ($ry+$j) $scr; continue
            }
            # Smooth diagonal iridescent thin-film rainbow sheen
            $band = ($i + $j) / [double]($rw + $rh)
            if ($band -gt 0.25 -and $band -lt 0.39) {
                Set-Px $b ($rx+$i) ($ry+$j) $(if ($gx -eq 1 -and $gy -eq 1) { $cy2 } else { $cy1 })
            } elseif ($band -gt 0.49 -and $band -lt 0.63) {
                Set-Px $b ($rx+$i) ($ry+$j) $(if ($gx -eq 1 -and $gy -eq 1) { $mgH } else { $mg })
            } elseif ($band -gt 0.72 -and $band -lt 0.84) {
                Set-Px $b ($rx+$i) ($ry+$j) $cy1
            } else {
                Set-Px $b ($rx+$i) ($ry+$j) $(if ($gx -eq 0 -or $gy -eq 0) { $bg2 } elseif ((($i+$j) % 5) -eq 0) { $bg0 } else { $bg1 })
            }
        }
    }
}

# Raised micro-chip die face painter (subtle dark-mirror silicon die with soft cyan sheen)
$paintDieFace = {
    param($b, $rx, $ry, $rw, $rh)
    $dD = HexColor "#111b3b"; $dM = HexColor "#1e3766"; $dH = HexColor "#387ea8"; $dG = HexColor "#8ceaf5"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            if ($i -eq 0 -and $j -eq 0) { Set-Px $b ($rx+$i) ($ry+$j) $dG }
            elseif ($i -eq 0 -or $j -eq 0) { Set-Px $b ($rx+$i) ($ry+$j) $dH }
            elseif ($i -eq ($rw-1) -or $j -eq ($rh-1)) { Set-Px $b ($rx+$i) ($ry+$j) $dD }
            else { Set-Px $b ($rx+$i) ($ry+$j) $dM }
        }
    }
}

# Outer octagonal mirror-iridescent disc (9x9x1 sq + 45-deg rot45 with -inflate to eliminate z-fighting)
[void]$els.Add((Add-JappaCube $pk $bmp "wafer_disc_sq" @(3.5, 3.5, 7.5) @(12.5, 12.5, 8.5) $PAL_SILICON -matKey "waf_rim" -customPainters @{ north = $paintWaferFace; south = $paintWaferFace }))
[void]$els.Add((Add-JappaCube $pk $bmp "wafer_disc_rot" @(3.5, 3.5, 7.5) @(12.5, 12.5, 8.5) $PAL_SILICON -matKey "waf_rim" -rot (RotSpec 8.0 8.0 8.0 "z" 45) -inflate (-0.015) -customPainters @{ north = $paintWaferFace; south = $paintWaferFace }))

# Inner brushed silver bevel ring accent on front & back? Actually 3x3 gleaming raised micro-chip dies (1.5x1.5x0.5 protruding on both faces!)
foreach ($iy in @(0,1,2)) {
    foreach ($ix in @(0,1,2)) {
        $x0 = 4.5 + $ix * 2.5
        $y0 = 4.5 + $iy * 2.5
        # Front raised die (z: 7.0..7.5)
        [void]$els.Add((Add-JappaCube $pk $bmp "die_f_${ix}${iy}" @($x0, $y0, 7.0) @(($x0+2.0), ($y0+2.0), 7.5) $PAL_SILICON -matKey "waf_die" -customPainters @{ north = $paintDieFace; south = $paintDieFace }))
        # Back raised die (z: 8.5..9.0)
        [void]$els.Add((Add-JappaCube $pk $bmp "die_b_${ix}${iy}" @($x0, $y0, 8.5) @(($x0+2.0), ($y0+2.0), 9.0) $PAL_SILICON -matKey "waf_die" -customPainters @{ north = $paintDieFace; south = $paintDieFace }))
    }
}

# Gold SEMI wafer orientation flat notch bar at bottom edge
[void]$els.Add((Add-JappaCube $pk $bmp "wafer_flat_gold" @(5.5, 1.5, 7.5) @(10.5, 2.5, 8.5) $PAL_GOLD -matKey "waf_gold" -inflate (-0.008) -seed 71))

$waferModel = [ordered]@{
    format_version = "26.3"
    textures = [ordered]@{ "0" = "tomyen:item/silicon_wafer_atlas"; particle = "tomyen:item/silicon_wafer_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(18, 155, 0); translation = @(0, 0, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.55, 0.55, 0.55) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
        firstperson_lefthand = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
    }
}
Save-Model $waferModel "silicon_wafer" $bmp "silicon_wafer_atlas.png"


# ==============================================================================
# 4. SINGULARITY SILICON (singularity_silicon)
# ==============================================================================
Write-Host "Building singularity_silicon..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas 128 128; $els = New-Object System.Collections.ArrayList

# Obsidian-violet wafer with concentric gold trace rings & glowing cyan nodes (seamless octagon merge!)
$paintSingFace = {
    param($b, $rx, $ry, $rw, $rh)
    $o0 = HexColor "#0f091c"; $o1 = HexColor "#1b1233"; $o2 = HexColor "#2e1f57"
    $gD = HexColor "#996a1f"; $gM = HexColor "#e0ad42"; $gH = HexColor "#fff0a6"
    $cy = HexColor "#5ce6ff"; $vi = HexColor "#9e54f5"
    $cx = ($rw - 1) / 2.0; $cy0 = ($rh - 1) / 2.0
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $d = [Math]::Sqrt(($i-$cx)*($i-$cx) + ($j-$cy0)*($j-$cy0))
            if ([Math]::Abs($d - 7.2) -lt 0.65) {
                Set-Px $b ($rx+$i) ($ry+$j) $(if ($i -lt $cx -and $j -lt $cy0) { $gH } else { $gM })
            } elseif ([Math]::Abs($d - 4.8) -lt 0.55) {
                Set-Px $b ($rx+$i) ($ry+$j) $(if (($i -eq [int]$cx -or $j -eq [int]$cy0)) { $cy } else { $gD })
            } elseif ($d -lt 3.0) {
                Set-Px $b ($rx+$i) ($ry+$j) $(if ($d -lt 1.6) { $cy } else { $vi })
            } else {
                # Subtle radial gold trace spokes
                $spoke = ([Math]::Abs($i - $cx) -lt 0.6 -or [Math]::Abs($j - $cy0) -lt 0.6)
                if ($spoke -and $d -gt 3.0 -and $d -lt 7.2) {
                    Set-Px $b ($rx+$i) ($ry+$j) $gM
                } else {
                    Set-Px $b ($rx+$i) ($ry+$j) $(if ((($i+$j) % 4) -eq 0) { $o2 } elseif ($d -gt 7.6) { $o0 } else { $o1 })
                }
            }
        }
    }
}

# Outer octagonal obsidian-violet disc
[void]$els.Add((Add-JappaCube $pk $bmp "sing_disc_sq" @(3.5, 3.5, 7.5) @(12.5, 12.5, 8.5) $PAL_OBSID_VIO -matKey "sing_rim" -customPainters @{ north = $paintSingFace; south = $paintSingFace }))
[void]$els.Add((Add-JappaCube $pk $bmp "sing_disc_rot" @(3.5, 3.5, 7.5) @(12.5, 12.5, 8.5) $PAL_OBSID_VIO -matKey "sing_rim" -rot (RotSpec 8.0 8.0 8.0 "z" 45) -inflate (-0.015) -customPainters @{ north = $paintSingFace; south = $paintSingFace }))

# Gold octagonal containment ring segments on front & back flanking the singularity
foreach ($zSide in @(
    @("f", 7.0, 7.5),
    @("b", 8.5, 9.0)
)) {
    $tag = $zSide[0]; $z0 = $zSide[1]; $z1 = $zSide[2]
    [void]$els.Add((Add-JappaCube $pk $bmp "ring_${tag}_n" @(6.5, 10.5, $z0) @(9.5, 11.0, $z1) $PAL_GOLD -matKey "sing_gold_h" -seed 12))
    [void]$els.Add((Add-JappaCube $pk $bmp "ring_${tag}_s" @(6.5, 5.0, $z0)  @(9.5, 5.5, $z1)  $PAL_GOLD -matKey "sing_gold_h" -seed 12))
    [void]$els.Add((Add-JappaCube $pk $bmp "ring_${tag}_w" @(5.0, 6.5, $z0)  @(5.5, 9.5, $z1)  $PAL_GOLD -matKey "sing_gold_v" -seed 12))
    [void]$els.Add((Add-JappaCube $pk $bmp "ring_${tag}_e" @(10.5, 6.5, $z0) @(11.0, 9.5, $z1) $PAL_GOLD -matKey "sing_gold_v" -seed 12))
    [void]$els.Add((Add-JappaCube $pk $bmp "ring_${tag}_nw" @(6.5, 10.5, $z0) @(9.5, 11.0, $z1) $PAL_GOLD -matKey "sing_gold_h" -rot (RotSpec 8.0 8.0 (($z0+$z1)/2) "z" -45) -inflate (-0.008) -seed 14))
    [void]$els.Add((Add-JappaCube $pk $bmp "ring_${tag}_ne" @(6.5, 10.5, $z0) @(9.5, 11.0, $z1) $PAL_GOLD -matKey "sing_gold_h" -rot (RotSpec 8.0 8.0 (($z0+$z1)/2) "z" 45)  -inflate (-0.008) -seed 14))
    [void]$els.Add((Add-JappaCube $pk $bmp "ring_${tag}_sw" @(6.5, 5.0, $z0)  @(9.5, 5.5, $z1)  $PAL_GOLD -matKey "sing_gold_h" -rot (RotSpec 8.0 8.0 (($z0+$z1)/2) "z" 45)  -inflate (-0.008) -seed 14))
    [void]$els.Add((Add-JappaCube $pk $bmp "ring_${tag}_se" @(6.5, 5.0, $z0)  @(9.5, 5.5, $z1)  $PAL_GOLD -matKey "sing_gold_h" -rot (RotSpec 8.0 8.0 (($z0+$z1)/2) "z" -45) -inflate (-0.008) -seed 14))
}

# Incandescent violet-cyan singularity core octahedron (light_emission: 14)
$PAL_SING_CORE_BRIGHT = @("#5828a8", "#8f4ef2", "#6be8ff", "#c7fcff", "#ffffff")
[void]$els.Add((Add-JappaCube $pk $bmp "sing_core_z" @(6.5, 6.5, 6.5) @(9.5, 9.5, 9.5) $PAL_SING_CORE_BRIGHT -matKey "sing_cz" -rot (RotSpec 8.0 8.0 8.0 "z" 45) -light 14 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "sing_core_x" @(6.5, 6.5, 6.5) @(9.5, 9.5, 9.5) $PAL_SING_CORE_BRIGHT -matKey "sing_cx" -rot (RotSpec 8.0 8.0 8.0 "x" 45) -light 14 -glowCore $true -inflate (-0.012)))
[void]$els.Add((Add-JappaCube $pk $bmp "sing_core_y" @(6.5, 6.5, 6.5) @(9.5, 9.5, 9.5) $PAL_CYAN_LED         -matKey "sing_cy" -rot (RotSpec 8.0 8.0 8.0 "y" 45) -light 14 -glowCore $true -inflate (-0.02)))

# 4x Floating angled quantum crystal facets (+-45 deg, light_emission: 12) orbiting wafer diagonals
foreach ($sh in @(
    @("shard_nw", @(2.5, 12.0, 7.5), @(3.5, 14.0, 8.5), @(3.0, 13.0, 8.0), "z", 45),
    @("shard_ne", @(12.5, 12.0, 7.5), @(13.5, 14.0, 8.5), @(13.0, 13.0, 8.0), "z", -45),
    @("shard_sw", @(2.5, 2.0, 7.5), @(3.5, 4.0, 8.5), @(3.0, 3.0, 8.0), "z", -45),
    @("shard_se", @(12.5, 2.0, 7.5), @(13.5, 4.0, 8.5), @(13.0, 3.0, 8.0), "z", 45)
)) {
    [void]$els.Add((Add-JappaCube $pk $bmp $sh[0] $sh[1] $sh[2] $PAL_CYAN_LED -matKey "sing_shard" -rot (RotSpec $sh[3][0] $sh[3][1] $sh[3][2] $sh[4] $sh[5]) -light 12 -glowCore $true -inflate (-0.008)))
}

# Gold SEMI notch bar glowing violet-edged accent
[void]$els.Add((Add-JappaCube $pk $bmp "wafer_flat_gold" @(5.5, 1.5, 7.5) @(10.5, 2.5, 8.5) $PAL_GOLD -matKey "sing_flat" -inflate (-0.008) -seed 77))

$singModel = [ordered]@{
    format_version = "26.3"
    textures = [ordered]@{ "0" = "tomyen:item/singularity_silicon_atlas"; particle = "tomyen:item/singularity_silicon_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(18, 155, 0); translation = @(0, 0, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.55, 0.55, 0.55) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
        firstperson_lefthand = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
    }
}
Save-Model $singModel "singularity_silicon" $bmp "singularity_silicon_atlas.png"


# ==============================================================================
# 5. SAFETY CHIP (safety_chip)
# ==============================================================================
Write-Host "Building safety_chip..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas 128 128; $els = New-Object System.Collections.ArrayList

# Caution amber/black hazard stripe painter
$paintHazard = {
    param($b, $rx, $ry, $rw, $rh)
    $blk = HexColor "#1b1a1c"; $amb = HexColor "#d98d1a"; $yel = HexColor "#f5c445"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $s = (($i + $j) % 4)
            if ($s -lt 2) { Set-Px $b ($rx+$i) ($ry+$j) $(if ($s -eq 0) { $yel } else { $amb }) }
            else { Set-Px $b ($rx+$i) ($ry+$j) $blk }
        }
    }
}

# Emerald safety-lock shield/padlock panel (10x10 px)
$paintSafetyWell = {
    param($b, $rx, $ry, $rw, $rh)
    Paint-GlowCore $b $rx $ry $rw $rh $PAL_EMERALD
    $dk = HexColor "#0c361c"; $hi = HexColor "#d8ffe6"
    # Tiny crisp shield outline inside well
    for ($i = 2; $i -le ($rw-3); $i++) { Set-Px $b ($rx+$i) ($ry+2) $hi }
    Set-Px $b ($rx+2) ($ry+3) $hi; Set-Px $b ($rx+$rw-3) ($ry+3) $hi
    Set-Px $b ($rx+2) ($ry+4) $hi; Set-Px $b ($rx+$rw-3) ($ry+4) $hi
    Set-Px $b ($rx+3) ($ry+5) $hi; Set-Px $b ($rx+$rw-4) ($ry+5) $hi
    Set-Px $b ($rx+4) ($ry+6) $hi; Set-Px $b ($rx+$rw-5) ($ry+6) $hi
    # Subtle inner border bevel
    for ($i = 0; $i -lt $rw; $i++) { Set-Px $b ($rx+$i) ($ry+0) $dk; Set-Px $b ($rx+$i) ($ry+$rh-1) $dk }
    for ($j = 0; $j -lt $rh; $j++) { Set-Px $b ($rx+0) ($ry+$j) $dk; Set-Px $b ($rx+$rw-1) ($ry+$j) $dk }
}

# Armored ceramic QFP body (8x2x8) with warm bone underside heat-slug
[void]$els.Add((Add-JappaCube $pk $bmp "ic_body" @(4.0, 6.0, 4.0) @(12.0, 8.0, 12.0) $PAL_CERAMIC -matKey "saf_body" -downPal $PAL_BONE_CER -rivets $true -seed 9))

# Caution amber/black hazard seal waist bands on all 4 sides
[void]$els.Add((Add-JappaCube $pk $bmp "hazard_n" @(4.0, 6.5, 3.5) @(12.0, 7.0, 4.0) $PAL_CERAMIC -matKey "saf_haz" -customPainters @{ north = $paintHazard; south = $paintHazard; east = $paintHazard; west = $paintHazard }))
[void]$els.Add((Add-JappaCube $pk $bmp "hazard_s" @(4.0, 6.5, 12.0) @(12.0, 7.0, 12.5) $PAL_CERAMIC -matKey "saf_haz" -customPainters @{ north = $paintHazard; south = $paintHazard; east = $paintHazard; west = $paintHazard }))
[void]$els.Add((Add-JappaCube $pk $bmp "hazard_w" @(3.5, 6.5, 4.0) @(4.0, 7.0, 12.0) $PAL_CERAMIC -matKey "saf_haz" -customPainters @{ north = $paintHazard; south = $paintHazard; east = $paintHazard; west = $paintHazard }))
[void]$els.Add((Add-JappaCube $pk $bmp "hazard_e" @(12.0, 6.5, 4.0) @(12.5, 7.0, 12.0) $PAL_CERAMIC -matKey "saf_haz" -customPainters @{ north = $paintHazard; south = $paintHazard; east = $paintHazard; west = $paintHazard }))

# 4x Brass corner lock bumpers (rotated 45 deg for chamfered armor silhouette!)
foreach ($bc in @(
    @("bump_nw", @(3.5, 6.0, 3.5), @(4.5, 8.5, 4.5), @(4.0, 7.25, 4.0)),
    @("bump_ne", @(11.5, 6.0, 3.5), @(12.5, 8.5, 4.5), @(12.0, 7.25, 4.0)),
    @("bump_sw", @(3.5, 6.0, 11.5), @(4.5, 8.5, 12.5), @(4.0, 7.25, 12.0)),
    @("bump_se", @(11.5, 6.0, 11.5), @(12.5, 8.5, 12.5), @(12.0, 7.25, 12.0))
)) {
    [void]$els.Add((Add-JappaCube $pk $bmp $bc[0] $bc[1] $bc[2] $PAL_BRASS -matKey "saf_bump" -rot (RotSpec $bc[3][0] $bc[3][1] $bc[3][2] "y" 45) -inflate (-0.008) -seed 18))
}

# Raised armored brass bezel frame surrounding the glowing emerald core
[void]$els.Add((Add-JappaCube $pk $bmp "bezel_n" @(4.5, 8.0, 4.5) @(11.5, 8.5, 5.5) $PAL_BRASS -matKey "saf_bz_ns" -seed 22))
[void]$els.Add((Add-JappaCube $pk $bmp "bezel_s" @(4.5, 8.0, 10.5) @(11.5, 8.5, 11.5) $PAL_BRASS -matKey "saf_bz_ns" -seed 22))
[void]$els.Add((Add-JappaCube $pk $bmp "bezel_w" @(4.5, 8.0, 5.5) @(5.5, 8.5, 10.5) $PAL_BRASS -matKey "saf_bz_ew" -seed 24))
[void]$els.Add((Add-JappaCube $pk $bmp "bezel_e" @(10.5, 8.0, 5.5) @(11.5, 8.5, 10.5) $PAL_BRASS -matKey "saf_bz_ew" -seed 24))

# Glowing emerald safety-lock indicator well + faceted crystal jewel (light_emission: 10)
$PAL_EMERALD_GEM = @("#1f8f47", "#38c96b", "#70f096", "#b8ffd0", "#ebfff2")
[void]$els.Add((Add-JappaCube $pk $bmp "safety_well" @(5.5, 8.0, 5.5) @(10.5, 8.5, 10.5) $PAL_EMERALD -matKey "saf_well" -light 10 -customPainters @{ up = $paintSafetyWell }))
[void]$els.Add((Add-JappaCube $pk $bmp "safety_gem_sq" @(6.5, 8.5, 6.5) @(9.5, 9.0, 9.5) $PAL_EMERALD_GEM -matKey "saf_gem" -light 10 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "safety_gem_rot" @(6.5, 8.5, 6.5) @(9.5, 9.0, 9.5) $PAL_EMERALD_GEM -matKey "saf_gem" -rot (RotSpec 8.0 8.75 8.0 "y" 45) -light 10 -glowCore $true -inflate (-0.012)))

# Gold Gull-Wing Pins on ALL 4 sides (3 sculpted bent pins per side = 12 complete pins!)
foreach ($pos in @(5.0, 7.5, 10.0)) {
    # West (-X)
    [void]$els.Add((Add-JappaCube $pk $bmp "pin_w_leg_$pos" @(3.0, 5.0, $pos) @(3.5, 7.0, ($pos+1.0)) $PAL_GOLD -matKey "saf_pin_leg" -rot (RotSpec 3.5 6.75 ($pos+0.5) "z" (-22.5)) -inflate (-0.008)))
    [void]$els.Add((Add-JappaCube $pk $bmp "pin_w_ft_$pos" @(2.0, 5.0, $pos) @(3.0, 5.5, ($pos+1.0)) $PAL_GOLD -matKey "saf_pin_ft"))
    # East (+X)
    [void]$els.Add((Add-JappaCube $pk $bmp "pin_e_leg_$pos" @(12.5, 5.0, $pos) @(13.0, 7.0, ($pos+1.0)) $PAL_GOLD -matKey "saf_pin_leg" -rot (RotSpec 12.5 6.75 ($pos+0.5) "z" 22.5) -inflate (-0.008)))
    [void]$els.Add((Add-JappaCube $pk $bmp "pin_e_ft_$pos" @(13.0, 5.0, $pos) @(14.0, 5.5, ($pos+1.0)) $PAL_GOLD -matKey "saf_pin_ft"))
    # North (-Z)
    [void]$els.Add((Add-JappaCube $pk $bmp "pin_n_leg_$pos" @($pos, 5.0, 3.0) @(($pos+1.0), 7.0, 3.5) $PAL_GOLD -matKey "saf_pin_leg_z" -rot (RotSpec ($pos+0.5) 6.75 3.5 "x" 22.5) -inflate (-0.008)))
    [void]$els.Add((Add-JappaCube $pk $bmp "pin_n_ft_$pos" @($pos, 5.0, 2.0) @(($pos+1.0), 5.5, 3.0) $PAL_GOLD -matKey "saf_pin_ft_z"))
    # South (+Z)
    [void]$els.Add((Add-JappaCube $pk $bmp "pin_s_leg_$pos" @($pos, 5.0, 12.5) @(($pos+1.0), 7.0, 13.0) $PAL_GOLD -matKey "saf_pin_leg_z" -rot (RotSpec ($pos+0.5) 6.75 12.5 "x" (-22.5)) -inflate (-0.008)))
    [void]$els.Add((Add-JappaCube $pk $bmp "pin_s_ft_$pos" @($pos, 5.0, 13.0) @(($pos+1.0), 5.5, 14.0) $PAL_GOLD -matKey "saf_pin_ft_z"))
}

$safetyModel = [ordered]@{
    format_version = "26.3"
    textures = [ordered]@{ "0" = "tomyen:item/safety_chip_atlas"; particle = "tomyen:item/safety_chip_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(26, 145, 0); translation = @(0, 0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2.5, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(15, 90, 0); translation = @(0, 1.5, 1); scale = @(0.6, 0.6, 0.6) }
        firstperson_righthand = [ordered]@{ rotation = @(10, 115, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
        firstperson_lefthand = [ordered]@{ rotation = @(10, -65, 0); translation = @(1, 2, 0); scale = @(0.65, 0.65, 0.65) }
    }
}
Save-Model $safetyModel "safety_chip" $bmp "safety_chip_atlas.png"


# ==============================================================================
# 6. FRONTIER CORE (frontier_core)
# ==============================================================================
Write-Host "Building frontier_core..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas 128 128; $els = New-Object System.Collections.ArrayList

# Radiant white-cyan neural matrix sphere painter (10x10 px)
$paintNeuralCore = {
    param($b, $rx, $ry, $rw, $rh)
    Paint-GlowCore $b $rx $ry $rw $rh @("#29a3bf", "#54d9ed", "#9cf7ff", "#d9ffff", "#ffffff")
    $nd = HexColor "#ffffff"; $ln = HexColor "#c2fcff"
    $cx = [int]($rw / 2); $cy = [int]($rh / 2)
    # Subtle bright white-cyan neural filaments & star core
    for ($k = 1; $k -lt ($rw - 1); $k++) {
        Set-Px $b ($rx+$k) ($ry+$cy) $ln; Set-Px $b ($rx+$cx) ($ry+$k) $ln
    }
    Set-Px $b ($rx+$cx) ($ry+$cy) $nd
    Set-Px $b ($rx+$cx-1) ($ry+$cy) $nd
    Set-Px $b ($rx+$cx) ($ry+$cy-1) $nd
    Set-Px $b ($rx+$cx-1) ($ry+$cy-1) $nd
}

# Radiant white-cyan neural matrix geodesic core (4 interlocking 45-deg cubes -> sphere!) (light_emission: 15)
[void]$els.Add((Add-JappaCube $pk $bmp "core_base" @(5.5, 5.5, 5.5) @(10.5, 10.5, 10.5) $PAL_CYAN_LED -matKey "fc_core5" -light 15 -customPainters @{ north=$paintNeuralCore; south=$paintNeuralCore; east=$paintNeuralCore; west=$paintNeuralCore; up=$paintNeuralCore; down=$paintNeuralCore }))
[void]$els.Add((Add-JappaCube $pk $bmp "core_ry" @(6.0, 6.0, 6.0) @(10.0, 10.0, 10.0) $PAL_CYAN_LED -matKey "fc_core4" -rot (RotSpec 8.0 8.0 8.0 "y" 45) -light 15 -glowCore $true -inflate (-0.008)))
[void]$els.Add((Add-JappaCube $pk $bmp "core_rx" @(6.0, 6.0, 6.0) @(10.0, 10.0, 10.0) $PAL_CYAN_LED -matKey "fc_core4" -rot (RotSpec 8.0 8.0 8.0 "x" 45) -light 15 -glowCore $true -inflate (-0.016)))
[void]$els.Add((Add-JappaCube $pk $bmp "core_rz" @(6.0, 6.0, 6.0) @(10.0, 10.0, 10.0) $PAL_CYAN_LED -matKey "fc_core4" -rot (RotSpec 8.0 8.0 8.0 "z" 45) -light 15 -glowCore $true -inflate (-0.024)))

# INNER GOLD GIMBAL RING (XY vertical plane, radius=4.5, width=1.0, thickness=1.0)
[void]$els.Add((Add-JappaCube $pk $bmp "g_in_t"  @(6.0, 12.0, 7.5) @(10.0, 13.0, 8.5) $PAL_GOLD -matKey "fc_gold_h" -seed 11))
[void]$els.Add((Add-JappaCube $pk $bmp "g_in_b"  @(6.0, 3.0, 7.5)  @(10.0, 4.0, 8.5)  $PAL_GOLD -matKey "fc_gold_h" -seed 11))
[void]$els.Add((Add-JappaCube $pk $bmp "g_in_l"  @(3.0, 6.0, 7.5)  @(4.0, 10.0, 8.5)  $PAL_GOLD -matKey "fc_gold_v" -seed 12))
[void]$els.Add((Add-JappaCube $pk $bmp "g_in_r"  @(12.0, 6.0, 7.5) @(13.0, 10.0, 8.5) $PAL_GOLD -matKey "fc_gold_v" -seed 12))
[void]$els.Add((Add-JappaCube $pk $bmp "g_in_tr" @(6.0, 12.0, 7.5) @(10.0, 13.0, 8.5) $PAL_GOLD -matKey "fc_gold_h" -rot (RotSpec 8.0 8.0 8.0 "z" 45)  -inflate (-0.008) -seed 13))
[void]$els.Add((Add-JappaCube $pk $bmp "g_in_tl" @(6.0, 12.0, 7.5) @(10.0, 13.0, 8.5) $PAL_GOLD -matKey "fc_gold_h" -rot (RotSpec 8.0 8.0 8.0 "z" -45) -inflate (-0.008) -seed 13))
[void]$els.Add((Add-JappaCube $pk $bmp "g_in_br" @(6.0, 3.0, 7.5)  @(10.0, 4.0, 8.5)  $PAL_GOLD -matKey "fc_gold_h" -rot (RotSpec 8.0 8.0 8.0 "z" -45) -inflate (-0.008) -seed 13))
[void]$els.Add((Add-JappaCube $pk $bmp "g_in_bl" @(6.0, 3.0, 7.5)  @(10.0, 4.0, 8.5)  $PAL_GOLD -matKey "fc_gold_h" -rot (RotSpec 8.0 8.0 8.0 "z" 45)  -inflate (-0.008) -seed 13))

# MIDDLE BRUSHED-TITANIUM GIMBAL RING (YZ front-back vertical plane, radius=5.0)
[void]$els.Add((Add-JappaCube $pk $bmp "g_md_t"  @(7.5, 12.5, 5.5) @(8.5, 13.5, 10.5) $PAL_TITANIUM -matKey "fc_ti_z" -seed 21))
[void]$els.Add((Add-JappaCube $pk $bmp "g_md_b"  @(7.5, 2.5, 5.5)  @(8.5, 3.5, 10.5)  $PAL_TITANIUM -matKey "fc_ti_z" -seed 21))
[void]$els.Add((Add-JappaCube $pk $bmp "g_md_f"  @(7.5, 5.5, 2.5)  @(8.5, 10.5, 3.5)  $PAL_TITANIUM -matKey "fc_ti_y" -seed 22))
[void]$els.Add((Add-JappaCube $pk $bmp "g_md_k"  @(7.5, 5.5, 12.5) @(8.5, 10.5, 13.5) $PAL_TITANIUM -matKey "fc_ti_y" -seed 22))
[void]$els.Add((Add-JappaCube $pk $bmp "g_md_tf" @(7.5, 12.5, 5.5) @(8.5, 13.5, 10.5) $PAL_TITANIUM -matKey "fc_ti_z" -rot (RotSpec 8.0 8.0 8.0 "x" -45) -inflate (-0.008) -seed 23))
[void]$els.Add((Add-JappaCube $pk $bmp "g_md_tk" @(7.5, 12.5, 5.5) @(8.5, 13.5, 10.5) $PAL_TITANIUM -matKey "fc_ti_z" -rot (RotSpec 8.0 8.0 8.0 "x" 45)  -inflate (-0.008) -seed 23))
[void]$els.Add((Add-JappaCube $pk $bmp "g_md_bf" @(7.5, 2.5, 5.5)  @(8.5, 3.5, 10.5)  $PAL_TITANIUM -matKey "fc_ti_z" -rot (RotSpec 8.0 8.0 8.0 "x" 45)  -inflate (-0.008) -seed 23))
[void]$els.Add((Add-JappaCube $pk $bmp "g_md_bk" @(7.5, 2.5, 5.5)  @(8.5, 3.5, 10.5)  $PAL_TITANIUM -matKey "fc_ti_z" -rot (RotSpec 8.0 8.0 8.0 "x" -45) -inflate (-0.008) -seed 23))

# OUTER EQUATORIAL TITANIUM-GOLD GIMBAL RING (XZ horizontal plane, radius=6.0)
[void]$els.Add((Add-JappaCube $pk $bmp "g_ou_n"  @(5.5, 7.5, 1.5)  @(10.5, 8.5, 2.5)  $PAL_TITANIUM -matKey "fc_ti_x" -seed 31))
[void]$els.Add((Add-JappaCube $pk $bmp "g_ou_s"  @(5.5, 7.5, 13.5) @(10.5, 8.5, 14.5) $PAL_TITANIUM -matKey "fc_ti_x" -seed 31))
[void]$els.Add((Add-JappaCube $pk $bmp "g_ou_w"  @(1.5, 7.5, 5.5)  @(2.5, 8.5, 10.5)  $PAL_TITANIUM -matKey "fc_ti_z" -seed 32))
[void]$els.Add((Add-JappaCube $pk $bmp "g_ou_e"  @(13.5, 7.5, 5.5) @(14.5, 8.5, 10.5) $PAL_TITANIUM -matKey "fc_ti_z" -seed 32))
[void]$els.Add((Add-JappaCube $pk $bmp "g_ou_nw" @(5.5, 7.5, 1.5)  @(10.5, 8.5, 2.5)  $PAL_GOLD -matKey "fc_gd_x" -rot (RotSpec 8.0 8.0 8.0 "y" 45)  -inflate (-0.008) -seed 33))
[void]$els.Add((Add-JappaCube $pk $bmp "g_ou_ne" @(5.5, 7.5, 1.5)  @(10.5, 8.5, 2.5)  $PAL_GOLD -matKey "fc_gd_x" -rot (RotSpec 8.0 8.0 8.0 "y" -45) -inflate (-0.008) -seed 33))
[void]$els.Add((Add-JappaCube $pk $bmp "g_ou_sw" @(5.5, 7.5, 13.5) @(10.5, 8.5, 14.5) $PAL_GOLD -matKey "fc_gd_x" -rot (RotSpec 8.0 8.0 8.0 "y" -45) -inflate (-0.008) -seed 33))
[void]$els.Add((Add-JappaCube $pk $bmp "g_ou_se" @(5.5, 7.5, 13.5) @(10.5, 8.5, 14.5) $PAL_GOLD -matKey "fc_gd_x" -rot (RotSpec 8.0 8.0 8.0 "y" 45)  -inflate (-0.008) -seed 33))

# 6x Axial Pivot Trunnion Caps + Cyan Sensor Nodes anchoring the interlocking gimbals cleanly
foreach ($cap in @(
    @("cap_top", @(7.0, 12.0, 7.0), @(9.0, 14.0, 9.0)),
    @("cap_bot", @(7.0, 2.0, 7.0),  @(9.0, 4.0, 9.0)),
    @("cap_w",   @(2.0, 7.0, 7.0),  @(4.0, 9.0, 9.0)),
    @("cap_e",   @(12.0, 7.0, 7.0), @(14.0, 9.0, 9.0)),
    @("cap_n",   @(7.0, 7.0, 1.0),  @(9.0, 9.0, 3.0)),
    @("cap_s",   @(7.0, 7.0, 13.0), @(9.0, 9.0, 15.0))
)) {
    [void]$els.Add((Add-JappaCube $pk $bmp $cap[0] $cap[1] $cap[2] $PAL_SUBSTRATE -matKey "fc_cap" -seed 41))
}
# Glowing cyan telemetry gems on the 6 cardinal axis caps (light_emission: 14 — proud of outer rings, zero z-fighting!)
[void]$els.Add((Add-JappaCube $pk $bmp "node_top" @(7.5, 14.0, 7.5) @(8.5, 14.5, 8.5) $PAL_CYAN_LED -matKey "fc_node" -light 14 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "node_bot" @(7.5, 1.5, 7.5)  @(8.5, 2.0, 8.5)  $PAL_CYAN_LED -matKey "fc_node" -light 14 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "node_w"   @(1.0, 7.5, 7.5)  @(1.5, 8.5, 8.5)  $PAL_CYAN_LED -matKey "fc_node" -light 14 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "node_e"   @(14.5, 7.5, 7.5) @(15.0, 8.5, 8.5) $PAL_CYAN_LED -matKey "fc_node" -light 14 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "node_n"   @(7.5, 7.5, 0.5)  @(8.5, 8.5, 1.0)  $PAL_CYAN_LED -matKey "fc_node" -light 14 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "node_s"   @(7.5, 7.5, 15.0) @(8.5, 8.5, 15.5) $PAL_CYAN_LED -matKey "fc_node" -light 14 -glowCore $true))

$fcModel = [ordered]@{
    format_version = "26.3"
    textures = [ordered]@{ "0" = "tomyen:item/frontier_core_atlas"; particle = "tomyen:item/frontier_core_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(26, 225, 0); translation = @(0, 0, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.55, 0.55, 0.55) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, 0, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(20, 45, 0); translation = @(0, 2, 1); scale = @(0.55, 0.55, 0.55) }
        firstperson_righthand = [ordered]@{ rotation = @(15, 45, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
        firstperson_lefthand = [ordered]@{ rotation = @(15, -45, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
    }
}
Save-Model $fcModel "frontier_core" $bmp "frontier_core_atlas.png"


# ==============================================================================
# 7. MAGIC SMOKE (magic_smoke)
# ==============================================================================
Write-Host "Building magic_smoke..." -ForegroundColor Cyan
$pk = New-Packer; $bmp = New-Atlas 128 128; $els = New-Object System.Collections.ArrayList

# Open-windowed apothecary glass wall painter (crisp cyan-white rim + diagonal reflections, alpha=0 clear center!)
$paintGlassWall = {
    param($b, $rx, $ry, $rw, $rh)
    $gR = HexColor "#63a3ba" 255
    $gH = HexColor "#b8ebff" 255
    $gW = HexColor "#edfcff" 255
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $rim = ($i -eq 0 -or $j -eq 0 -or $i -eq ($rw-1) -or $j -eq ($rh-1))
            $glint1 = (($i + $j) -eq 3 -or ($i + $j) -eq 4) -and ($i -ge 1 -and $i -le 4 -and $j -ge 1 -and $j -le 4)
            $glint2 = (($i + $j) -eq ($rw + $rh - 5)) -and ($i -ge ($rw-4) -and $j -ge ($rh-4))
            if ($rim) {
                $col = if ($i -eq 0 -or $j -eq 0) { $gH } else { $gR }
                Set-Px $b ($rx+$i) ($ry+$j) $col
            } elseif ($glint1) {
                Set-Px $b ($rx+$i) ($ry+$j) $(if (($i + $j) -eq 3) { $gW } else { $gH })
            } elseif ($glint2) {
                Set-Px $b ($rx+$i) ($ry+$j) $gH
            }
            # Else leave fully transparent (alpha=0) so swirling magic smoke inside is vivid & unobstructed!
        }
    }
}

# Swirling cyan-violet magic electronics smoke cloud painter
$paintSmokeCloud = {
    param($b, $rx, $ry, $rw, $rh)
    $c0 = HexColor "#2a1452"; $c1 = HexColor "#5d2ca8"; $c2 = HexColor "#9c4de8"; $c3 = HexColor "#35c7d4"; $c4 = HexColor "#b0ffff"
    $cx = ($rw - 1) / 2.0; $cy = ($rh - 1) / 2.0
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $ang = [Math]::Atan2($j - $cy, $i - $cx)
            $d = [Math]::Sqrt(($i-$cx)*($i-$cx) + ($j-$cy)*($j-$cy)) / [Math]::Max(1.0, $cx)
            $swirl = [Math]::Sin($d * 5.0 + $ang * 2.0) * 0.5 + 0.5
            $col = if ($swirl -gt 0.80) { $c4 } elseif ($swirl -gt 0.58) { $c3 } elseif ($swirl -gt 0.36) { $c2 } elseif ($swirl -gt 0.16) { $c1 } else { $c0 }
            Set-Px $b ($rx+$i) ($ry+$j) $col
        }
    }
}

# Miniature pressure gauge dial painter (6x6 px crisp rounded ivory dial + red needle + brass rim!)
$paintGaugeDial = {
    param($b, $rx, $ry, $rw, $rh)
    $brD = HexColor "#634314"; $brM = HexColor "#c29436"; $brH = HexColor "#f2d277"
    $iv = HexColor "#f5f0dc"; $ivS = HexColor "#d4ccb4"; $rd = HexColor "#cf3232"; $dk = HexColor "#1f1c18"; $gl = HexColor "#ffffff"
    Fill-RectPx $b $rx $ry $rw $rh $brM
    Set-Px $b $rx $ry $brH; Set-Px $b ($rx+$rw-1) ($ry+$rh-1) $brD
    Set-Px $b ($rx+$rw-1) $ry $brD; Set-Px $b $rx ($ry+$rh-1) $brD
    if ($rw -ge 6 -and $rh -ge 6) {
        Fill-RectPx $b ($rx+1) ($ry+1) 4 4 $iv
        Set-Px $b ($rx+1) ($ry+4) $ivS; Set-Px $b ($rx+4) ($ry+4) $ivS
        Set-Px $b ($rx+1) ($ry+1) $gl
        Set-Px $b ($rx+2) ($ry+2) $rd; Set-Px $b ($rx+1) ($ry+2) $rd
        Set-Px $b ($rx+3) ($ry+3) $dk
    }
}

# Octagonal brass apothecary pedestal base (6x1x6 sq + rot45 chamfer!)
[void]$els.Add((Add-JappaCube $pk $bmp "base_sq" @(5.0, 1.5, 5.0) @(11.0, 2.5, 11.0) $PAL_BRASS -matKey "ms_base" -rivets $true -seed 5))
[void]$els.Add((Add-JappaCube $pk $bmp "base_rot" @(5.0, 1.5, 5.0) @(11.0, 2.5, 11.0) $PAL_BRASS -matKey "ms_base" -rot (RotSpec 8.0 2.0 8.0 "y" 45) -inflate (-0.012) -seed 7))
# Copper foot trim ring
[void]$els.Add((Add-JappaCube $pk $bmp "base_rim" @(4.5, 2.5, 4.5) @(11.5, 3.0, 11.5) $PAL_COPPER -matKey "ms_base_rim" -seed 9))

# 4x Slender brass cage corner struts
foreach ($st in @(
    @("strut_nw", @(4.0, 2.5, 4.0), @(5.0, 9.5, 5.0)),
    @("strut_ne", @(11.0, 2.5, 4.0), @(12.0, 9.5, 5.0)),
    @("strut_sw", @(4.0, 2.5, 11.0), @(5.0, 9.5, 12.0)),
    @("strut_se", @(11.0, 2.5, 11.0), @(12.0, 9.5, 12.0))
)) {
    [void]$els.Add((Add-JappaCube $pk $bmp $st[0] $st[1] $st[2] $PAL_BRASS -matKey "ms_strut" -seed 15))
}

# 4x Clear-windowed beveled apothecary glass panes (N, S, W, E)
# Note: Use single glass plane helper so only outer/inner faces paint, thin sides transparent/rim!
$emptyGlassSide = { param($b, $rx, $ry, $rw, $rh) Fill-RectPx $b $rx $ry $rw $rh (HexColor "#96d4eb" 255) }
[void]$els.Add((Add-JappaCube $pk $bmp "glass_n" @(5.0, 3.0, 4.5) @(11.0, 9.5, 5.0) $PAL_CYAN_LED -matKey "ms_gl" -customPainters @{ north=$paintGlassWall; south=$paintGlassWall; east=$emptyGlassSide; west=$emptyGlassSide; up=$emptyGlassSide; down=$emptyGlassSide }))
[void]$els.Add((Add-JappaCube $pk $bmp "glass_s" @(5.0, 3.0, 11.0) @(11.0, 9.5, 11.5) $PAL_CYAN_LED -matKey "ms_gl" -customPainters @{ north=$paintGlassWall; south=$paintGlassWall; east=$emptyGlassSide; west=$emptyGlassSide; up=$emptyGlassSide; down=$emptyGlassSide }))
[void]$els.Add((Add-JappaCube $pk $bmp "glass_w" @(4.5, 3.0, 5.0) @(5.0, 9.5, 11.0) $PAL_CYAN_LED -matKey "ms_gl" -customPainters @{ north=$emptyGlassSide; south=$emptyGlassSide; east=$paintGlassWall; west=$paintGlassWall; up=$emptyGlassSide; down=$emptyGlassSide }))
[void]$els.Add((Add-JappaCube $pk $bmp "glass_e" @(11.0, 3.0, 5.0) @(11.5, 9.5, 11.0) $PAL_CYAN_LED -matKey "ms_gl" -customPainters @{ north=$emptyGlassSide; south=$emptyGlassSide; east=$paintGlassWall; west=$paintGlassWall; up=$emptyGlassSide; down=$emptyGlassSide }))

# Mid brass hoop reinforcing bars (clean soft beveled collar, no harsh black dots)
[void]$els.Add((Add-JappaCube $pk $bmp "collar_lo" @(4.5, 9.5, 4.5) @(11.5, 10.5, 11.5) $PAL_BRASS -matKey "ms_col_lo" -seed 21))
[void]$els.Add((Add-JappaCube $pk $bmp "collar_hi" @(5.5, 10.5, 5.5) @(10.5, 11.0, 10.5) $PAL_COPPER -matKey "ms_col_hi" -seed 23))

# Apothecary bottle neck + flared copper lip ring
[void]$els.Add((Add-JappaCube $pk $bmp "neck" @(6.0, 11.0, 6.0) @(10.0, 12.0, 10.0) $PAL_BRASS -matKey "ms_neck" -seed 25))
[void]$els.Add((Add-JappaCube $pk $bmp "lip" @(5.5, 12.0, 5.5) @(10.5, 12.5, 10.5) $PAL_COPPER -matKey "ms_lip" -seed 27))

# Cork stopper + Vintage Copper Valve Cap + angled T-handle!
[void]$els.Add((Add-JappaCube $pk $bmp "cork_stopper" @(6.5, 12.5, 6.5) @(9.5, 13.5, 9.5) $PAL_CORK -matKey "ms_cork" -diagSheen $false -seed 31))
[void]$els.Add((Add-JappaCube $pk $bmp "valve_cap" @(6.5, 13.5, 6.5) @(9.5, 14.0, 9.5) $PAL_COPPER -matKey "ms_vcap" -seed 33))
[void]$els.Add((Add-JappaCube $pk $bmp "valve_stem" @(7.5, 14.0, 7.5) @(8.5, 14.5, 8.5) $PAL_BRASS -matKey "ms_vstem" -seed 35))
[void]$els.Add((Add-JappaCube $pk $bmp "valve_handle" @(6.0, 14.5, 7.5) @(10.0, 15.0, 8.5) $PAL_COPPER -matKey "ms_vhand" -rot (RotSpec 8.0 14.75 8.0 "y" 22.5) -seed 37))

# Miniature brass front pressure gauge dial (3x3x0.5 -> 6x6 px ivory face + red needle!)
[void]$els.Add((Add-JappaCube $pk $bmp "pressure_gauge" @(6.5, 8.5, 4.0) @(9.5, 11.5, 4.5) $PAL_BRASS -matKey "ms_gauge" -customPainters @{ north=$paintGaugeDial }))

# Hanging parchment charm tag on East (+X) side tilted slightly outward
[void]$els.Add((Add-JappaCube $pk $bmp "tag_string" @(11.5, 8.5, 7.5) @(12.0, 10.0, 8.5) $PAL_BRASS -matKey "ms_tstr" -seed 41))
[void]$els.Add((Add-JappaCube $pk $bmp "tag_card" @(12.0, 7.0, 7.0) @(12.5, 9.0, 9.0) $PAL_BONE_CER -matKey "ms_tcard" -rot (RotSpec 12.0 9.0 8.0 "z" 22.5) -inflate (-0.008) -seed 43))

# Swirling glowing cyan-violet "magic electronics smoke" clouds INSIDE the glass jar (light_emission: 12)!
[void]$els.Add((Add-JappaCube $pk $bmp "smoke_low"  @(5.5, 3.0, 5.5) @(9.5, 5.5, 9.5) $PAL_SMOKE_MAIN -matKey "ms_sm1" -rot (RotSpec 7.5 4.25 7.5 "y" 45) -light 12 -customPainters @{ north=$paintSmokeCloud; south=$paintSmokeCloud; east=$paintSmokeCloud; west=$paintSmokeCloud; up=$paintSmokeCloud; down=$paintSmokeCloud }))
[void]$els.Add((Add-JappaCube $pk $bmp "smoke_soot" @(7.0, 4.0, 6.0) @(10.0, 6.5, 9.0) $PAL_SOOT_GLOW -matKey "ms_sm2" -rot (RotSpec 8.5 5.25 7.5 "y" -22.5) -light 8 -glowCore $true))
[void]$els.Add((Add-JappaCube $pk $bmp "smoke_mid"  @(5.5, 5.5, 6.5) @(9.0, 8.5, 10.0) $PAL_CYAN_LED -matKey "ms_sm3" -rot (RotSpec 7.25 7.0 8.25 "y" 22.5) -light 12 -customPainters @{ north=$paintSmokeCloud; south=$paintSmokeCloud; east=$paintSmokeCloud; west=$paintSmokeCloud; up=$paintSmokeCloud; down=$paintSmokeCloud }))
[void]$els.Add((Add-JappaCube $pk $bmp "smoke_top"  @(6.5, 7.0, 5.5) @(9.5, 9.0, 8.5) $PAL_SMOKE_MAIN -matKey "ms_sm4" -rot (RotSpec 8.0 8.0 7.0 "y" -45) -light 12 -glowCore $true))

$smokeModel = [ordered]@{
    format_version = "26.3"
    textures = [ordered]@{ "0" = "tomyen:item/magic_smoke_atlas"; particle = "tomyen:item/magic_smoke_atlas" }
    elements = $els
    display = [ordered]@{
        gui = [ordered]@{ rotation = @(24, 145, 0); translation = @(0, -0.5, 0); scale = @(0.95, 0.95, 0.95) }
        ground = [ordered]@{ rotation = @(0, 0, 0); translation = @(0, 2, 0); scale = @(0.5, 0.5, 0.5) }
        fixed = [ordered]@{ rotation = @(0, 180, 0); translation = @(0, -0.5, 0); scale = @(0.85, 0.85, 0.85) }
        thirdperson_righthand = [ordered]@{ rotation = @(10, 45, 0); translation = @(0, 1.5, 1); scale = @(0.55, 0.55, 0.55) }
        firstperson_righthand = [ordered]@{ rotation = @(5, 45, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
        firstperson_lefthand = [ordered]@{ rotation = @(5, 45, 0); translation = @(1, 2, 0); scale = @(0.6, 0.6, 0.6) }
    }
}
Save-Model $smokeModel "magic_smoke" $bmp "magic_smoke_atlas.png"

Write-Host "`nALL 7 COMPUTE & EXOTIC ITEM MODELS BUILT & AUDITED WITH 0 VIOLATIONS!" -ForegroundColor Green
