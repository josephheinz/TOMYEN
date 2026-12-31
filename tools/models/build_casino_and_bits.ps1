# ==============================================================================
# TOMYEN Jappa 3D Model Builder: Casino Tables, Auto-Smelt Drill,
# Homing Guidance Module, and 4 Escalating Drill Bits
# Strict 2.000 px/voxel (128x128 atlases, 0.5-voxel dims, 0 violations)
# ==============================================================================
$ErrorActionPreference = "Stop"
. "C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1"

$ModelDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\item"
$TexDir   = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"
$BeforeDir= "C:\Users\unima\github\TOMYEN\docs\art-overhaul\before\models\item"
if (-not (Test-Path $ModelDir)) { New-Item -ItemType Directory -Force -Path $ModelDir | Out-Null }
if (-not (Test-Path $TexDir))   { New-Item -ItemType Directory -Force -Path $TexDir | Out-Null }

# ------------------------------------------------------------------------------
# Custom Jappa Material Palettes
# ------------------------------------------------------------------------------
$PAL_MAHOGANY   = @("#2b110d", "#4a1e16", "#6e2e22", "#944232", "#b85c47")
$PAL_WALNUT     = @("#1d130f", "#2f1f18", "#462f25", "#614335", "#7d5b49")
$PAL_LEATHER    = @("#161215", "#241e22", "#362d33", "#4c4048", "#665660")
$PAL_FELT       = @("#0b3d26", "#125c39", "#1b7a4c", "#2a9962", "#47b87d")
$PAL_IVORY      = @("#8a8376", "#ada697", "#d1cab8", "#eae3d2", "#fcf8eb")
$PAL_CHARCOAL   = @("#14161a", "#22252b", "#333840", "#494f59", "#636a75")
$PAL_CHIP_BLUE  = @("#172d57", "#234685", "#3163b3", "#4c84d6", "#7caaf0")
$PAL_MOLTEN     = @("#8a2308", "#cc440c", "#f57818", "#ffbb33", "#fff5a8")
$PAL_CAUTION    = @("#7a5c0c", "#b58a14", "#e3b324", "#f5d14c", "#fff099")
$PAL_CARBIDE    = @("#1a1c21", "#282c33", "#393f4a", "#4e5563", "#697282")
$PAL_TIN_GOLD   = @("#6b4c10", "#9c731d", "#cfa030", "#f0c854", "#ffe896")
$PAL_BLUE_STEEL = @("#333d4d", "#4b5970", "#687a96", "#8ea1bd", "#bdcce0")
$PAL_OBSIDIAN   = @("#0f1024", "#1b1d3d", "#2a2e5c", "#404682", "#5e65ad")
$PAL_STAR_CYAN  = @("#0e4d66", "#18829e", "#2ec2d6", "#7bf0f5", "#e0ffff")

# ------------------------------------------------------------------------------
# Zero-Overlap Shelf Atlas Packer (128x128)
# ------------------------------------------------------------------------------
function New-Packer([int]$w = 128, [int]$h = 128) {
    return @{ bmp = (New-Atlas $w $h); x = 0; y = 0; rowH = 0; w = $w; h = $h; cache = @{} }
}

function Alloc-Rect($pk, [int]$rw, [int]$rh) {
    if ($rw -lt 1) { $rw = 1 }
    if ($rh -lt 1) { $rh = 1 }
    if (($pk.x + $rw) -gt $pk.w) {
        $pk.x = 0
        $pk.y += $pk.rowH
        $pk.rowH = 0
    }
    if (($pk.y + $rh) -gt $pk.h) {
        throw "Atlas overflow! Needed ${rw}x${rh} at ($($pk.x), $($pk.y)) in $($pk.w)x$($pk.h)"
    }
    $rx = $pk.x
    $ry = $pk.y
    $pk.x += $rw
    if ($rh -gt $pk.rowH) { $pk.rowH = $rh }
    return @{ x = $rx; y = $ry; w = $rw; h = $rh }
}

function Get-PlateUV($pk, [string]$matKey, [int]$pw, [int]$ph, [string[]]$pal,
    [int]$seed = 1, [bool]$woodGrain = $false, [bool]$rivets = $false,
    [bool]$panelSeam = $false, [bool]$aoBottom = $false, [bool]$aoTop = $false,
    [bool]$diagSheen = $true, [bool]$softBevel = $true) {
    $k = "${matKey}_${pw}x${ph}"
    if ($pk.cache.ContainsKey($k)) { return $pk.cache[$k] }
    $r = Alloc-Rect $pk $pw $ph
    Paint-JappaPlate $pk.bmp $r.x $r.y $pw $ph $pal -seed $seed -woodGrain $woodGrain `
        -rivets $rivets -panelSeam $panelSeam -aoBottom $aoBottom -aoTop $aoTop `
        -diagSheen $diagSheen -softBevel $softBevel
    $uv = Make-UV $r.x $r.y $pw $ph $pk.w $pk.h
    $pk.cache[$k] = $uv
    return $uv
}

function Box-El {
    param(
        $pk,
        [string]$name,
        [double[]]$from,
        [double[]]$to,
        [string]$matKey,
        [string[]]$pal,
        [int]$seed = 1,
        [bool]$woodGrain = $false,
        [bool]$rivets = $false,
        [bool]$panelSeam = $false,
        [bool]$aoBottom = $false,
        [bool]$aoTop = $false,
        [bool]$diagSheen = $true,
        [bool]$softBevel = $true,
        $rot = $null,
        [int]$light = 0,
        [double]$inflate = 0.0,
        [hashtable]$overrideUV = @{}
    )
    $dx = [Math]::Round(($to[0] - $from[0]) * 2.0) / 2.0
    $dy = [Math]::Round(($to[1] - $from[1]) * 2.0) / 2.0
    $dz = [Math]::Round(($to[2] - $from[2]) * 2.0) / 2.0
    $wx = [int][Math]::Round($dx * 2)
    $wy = [int][Math]::Round($dy * 2)
    $wz = [int][Math]::Round($dz * 2)
    $dims = @{
        north = @($wx, $wy); south = @($wx, $wy)
        east  = @($wz, $wy); west  = @($wz, $wy)
        up    = @($wx, $wz); down  = @($wx, $wz)
    }
    $faces = [ordered]@{}
    foreach ($d in @("north","south","east","west","up","down")) {
        if ($overrideUV.ContainsKey($d)) {
            $faces[$d] = FaceObj $overrideUV[$d] 0 "#0"
        } else {
            $sz = $dims[$d]
            if ($sz[0] -le 0 -or $sz[1] -le 0) { continue }
            $uv = Get-PlateUV $pk $matKey $sz[0] $sz[1] $pal -seed ($seed + $d.Length) `
                -woodGrain $woodGrain -rivets $rivets -panelSeam $panelSeam `
                -aoBottom $aoBottom -aoTop $aoTop -diagSheen $diagSheen -softBevel $softBevel
            $faces[$d] = FaceObj $uv 0 "#0"
        }
    }
    return Make-Elem -name $name -from $from -to $to -faces $faces -rot $rot -light $light -inflate $inflate
}

function Load-Display([string]$id) {
    $m = Get-Content (Join-Path $BeforeDir "$id.json") -Raw | ConvertFrom-Json
    return $m.display
}

function Save-ModelAndAtlas([string]$id, $pk, $elements, $display) {
    $texPath = Join-Path $TexDir "${id}_atlas.png"
    $pk.bmp.Save($texPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $pk.bmp.Dispose()

    $model = [ordered]@{
        credit = "TOMYEN Jappa 3D Overhaul - $id"
        texture_size = @(128, 128)
        textures = [ordered]@{
            "0" = "tomyen:item/${id}_atlas"
            "particle" = "tomyen:item/${id}_atlas"
        }
        elements = $elements
        display = $display
    }
    Audit-Model $model $id
    $json = $model | ConvertTo-Json -Depth 12
    $outPath = Join-Path $ModelDir "$id.json"
    [System.IO.File]::WriteAllText($outPath, $json, (New-Object System.Text.UTF8Encoding($false)))
    Write-Host "  Saved $outPath ($($elements.Count) cubes, atlas ${id}_atlas.png)" -ForegroundColor Cyan
}

function Paint-CautionRect($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh) {
    $cBlk = HexColor "#22252b"; $cBlk2 = HexColor "#31363f"
    $cYel = HexColor "#e3b324"; $cYelHi = HexColor "#f7d65c"; $cYelDk = HexColor "#b58a14"
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $band = (($i + $j) % 4)
            if ($band -lt 2) {
                $col = if ($j -eq 0) { $cYelHi } elseif ($j -eq $rh - 1) { $cYelDk } else { $cYel }
            } else {
                $col = if ($j -eq 0) { $cBlk2 } else { $cBlk }
            }
            Set-Px $bmp ($rx + $i) ($ry + $j) $col
        }
    }
}

function Paint-DieFace($bmp, [int]$rx, [int]$ry, [int]$sz, [string]$bgHex, [string]$bgHiHex, [string]$bgDkHex, [string]$pipHex, [int]$pips) {
    $bg = HexColor $bgHex; $hi = HexColor $bgHiHex; $dk = HexColor $bgDkHex; $p = HexColor $pipHex
    for ($j = 0; $j -lt $sz; $j++) {
        for ($i = 0; $i -lt $sz; $i++) {
            $c = $bg
            if ($i -eq 0 -or $j -eq 0) { $c = $hi }
            elseif ($i -eq $sz - 1 -or $j -eq $sz - 1) { $c = $dk }
            Set-Px $bmp ($rx + $i) ($ry + $j) $c
        }
    }
    if ($sz -eq 3) {
        if ($pips -eq 1) { Set-Px $bmp ($rx+1) ($ry+1) $p }
        elseif ($pips -eq 2) { Set-Px $bmp $rx $ry $p; Set-Px $bmp ($rx+2) ($ry+2) $p }
        elseif ($pips -eq 3) { Set-Px $bmp $rx $ry $p; Set-Px $bmp ($rx+1) ($ry+1) $p; Set-Px $bmp ($rx+2) ($ry+2) $p }
        elseif ($pips -eq 4) { Set-Px $bmp $rx $ry $p; Set-Px $bmp ($rx+2) $ry $p; Set-Px $bmp $rx ($ry+2) $p; Set-Px $bmp ($rx+2) ($ry+2) $p }
        elseif ($pips -eq 5) { Set-Px $bmp ($rx+0) ($ry+0) $p; Set-Px $bmp ($rx+2) ($ry+0) $p; Set-Px $bmp ($rx+1) ($ry+1) $p; Set-Px $bmp ($rx+0) ($ry+2) $p; Set-Px $bmp ($rx+2) ($ry+2) $p }
    } elseif ($sz -ge 4) {
        $lo = 1; $hiP = $sz - 2; $mid = [int]($sz / 2)
        if ($pips -eq 1 -or $pips -eq 3 -or $pips -eq 5) { Set-Px $bmp ($rx+$mid) ($ry+$mid) $p }
        if ($pips -ge 2) { Set-Px $bmp ($rx+$lo) ($ry+$lo) $p; Set-Px $bmp ($rx+$hiP) ($ry+$hiP) $p }
        if ($pips -ge 4) { Set-Px $bmp ($rx+$hiP) ($ry+$lo) $p; Set-Px $bmp ($rx+$lo) ($ry+$hiP) $p }
    }
}

function Paint-PlayingCard($bmp, [int]$rx, [int]$ry, [int]$rw, [int]$rh, [bool]$isRed = $true, [bool]$faceDown = $false) {
    if ($faceDown) {
        $rim = HexColor "#ebe4d1"; $rd = HexColor "#8f2228"; $rm = HexColor "#b83236"; $g = HexColor "#e6c35c"
        for ($j = 0; $j -lt $rh; $j++) {
            for ($i = 0; $i -lt $rw; $i++) {
                if ($i -eq 0 -or $j -eq 0 -or $i -eq $rw-1 -or $j -eq $rh-1) { Set-Px $bmp ($rx+$i) ($ry+$j) $rim }
                elseif ((($i + $j) % 2) -eq 0) { Set-Px $bmp ($rx+$i) ($ry+$j) $rd }
                else { Set-Px $bmp ($rx+$i) ($ry+$j) $rm }
            }
        }
        Set-Px $bmp ($rx + [int]($rw/2)) ($ry + [int]($rh/2)) $g
        return
    }
    $iv = HexColor "#f7f3e8"; $ivD = HexColor "#d4ccb8"; $pip = HexColor $(if ($isRed) { "#c42b33" } else { "#20242b" })
    for ($j = 0; $j -lt $rh; $j++) {
        for ($i = 0; $i -lt $rw; $i++) {
            $c = if ($i -eq $rw - 1 -or $j -eq $rh - 1) { $ivD } else { $iv }
            Set-Px $bmp ($rx+$i) ($ry+$j) $c
        }
    }
    # Corner pips + center suit diamond/spade
    Set-Px $bmp ($rx+1) ($ry+1) $pip
    Set-Px $bmp ($rx+$rw-2) ($ry+$rh-2) $pip
    $cx = [int]($rw / 2); $cy = [int]($rh / 2)
    Set-Px $bmp ($rx+$cx) ($ry+$cy) $pip
    if ($rw -ge 5 -and $rh -ge 5) {
        Set-Px $bmp ($rx+$cx-1) ($ry+$cy) $pip
        Set-Px $bmp ($rx+$cx+1) ($ry+$cy) $pip
        Set-Px $bmp ($rx+$cx) ($ry+$cy-1) $pip
        Set-Px $bmp ($rx+$cx) ($ry+$cy+1) $pip
    }
}

# ==============================================================================
# 1. BLACKJACK TABLE
# ==============================================================================
function Build-BlackjackTable {
    $pk = New-Packer
    $el = New-Object System.Collections.ArrayList

    # Turned pedestal base (central fluted column + cross feet + brass ferrules, zero overlap!)
    [void]$el.Add((Box-El $pk "foot_w"  @(3.0, 0.0, 7.0) @(8.0, 1.0, 9.0) "walnut" $PAL_WALNUT -seed 2 -woodGrain $true -aoBottom $true))
    [void]$el.Add((Box-El $pk "foot_e"  @(8.0, 0.0, 7.0) @(13.0, 1.0, 9.0) "walnut" $PAL_WALNUT -seed 3 -woodGrain $true -aoBottom $true))
    [void]$el.Add((Box-El $pk "foot_n"  @(7.0, 0.0, 4.5) @(9.0, 1.0, 7.0) "walnut" $PAL_WALNUT -seed 4 -woodGrain $true -aoBottom $true))
    [void]$el.Add((Box-El $pk "foot_s"  @(7.0, 0.0, 9.0) @(9.0, 1.0, 11.5) "walnut" $PAL_WALNUT -seed 4 -woodGrain $true -aoBottom $true))
    [void]$el.Add((Box-El $pk "ferrule_w" @(2.0, 0.0, 7.0) @(3.0, 1.0, 9.0) "brass" $PAL_BRASS -seed 5))
    [void]$el.Add((Box-El $pk "ferrule_e" @(13.0, 0.0, 7.0) @(14.0, 1.0, 9.0) "brass" $PAL_BRASS -seed 6))
    [void]$el.Add((Box-El $pk "ferrule_n" @(7.0, 0.0, 3.5) @(9.0, 1.0, 4.5) "brass" $PAL_BRASS -seed 7))
    [void]$el.Add((Box-El $pk "ferrule_s" @(7.0, 0.0, 11.5) @(9.0, 1.0, 12.5) "brass" $PAL_BRASS -seed 8))
    [void]$el.Add((Box-El $pk "ped_base" @(5.5, 1.0, 5.5) @(10.5, 2.0, 10.5) "walnut" $PAL_WALNUT -seed 9 -woodGrain $true))
    [void]$el.Add((Box-El $pk "ped_base_diag" @(6.0, 1.0, 6.0) @(10.0, 2.0, 10.0) "walnut" $PAL_WALNUT -seed 10 -woodGrain $true -rot @{origin=@(8,1.5,8);axis="y";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "ped_col"  @(6.5, 2.0, 6.5) @(9.5, 7.0, 9.5) "mahog" $PAL_MAHOGANY -seed 11 -woodGrain $true))
    [void]$el.Add((Box-El $pk "ped_col_diag" @(6.5, 2.0, 6.5) @(9.5, 7.0, 9.5) "mahog" $PAL_MAHOGANY -seed 12 -woodGrain $true -rot @{origin=@(8,4.5,8);axis="y";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "ped_brass_mid" @(6.0, 4.0, 6.0) @(10.0, 4.5, 10.0) "brass" $PAL_BRASS -seed 13))
    [void]$el.Add((Box-El $pk "ped_brass_mid_d" @(6.0, 4.0, 6.0) @(10.0, 4.5, 10.0) "brass" $PAL_BRASS -seed 13 -rot @{origin=@(8,4.25,8);axis="y";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "ped_brass_top" @(6.0, 6.5, 6.0) @(10.0, 7.0, 10.0) "brass" $PAL_BRASS -seed 14))
    [void]$el.Add((Box-El $pk "ped_brass_top_d" @(6.0, 6.5, 6.0) @(10.0, 7.0, 10.0) "brass" $PAL_BRASS -seed 14 -rot @{origin=@(8,6.75,8);axis="y";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "ped_cap"  @(4.5, 7.0, 5.0) @(11.5, 8.0, 11.0) "walnut" $PAL_WALNUT -seed 15 -woodGrain $true))
    [void]$el.Add((Box-El $pk "brace_w" @(4.0, 6.0, 7.0) @(6.5, 7.0, 9.0) "walnut" $PAL_WALNUT -seed 16 -woodGrain $true -rot @{origin=@(6.5,6.5,8);axis="z";angle=-22.5} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "brace_e" @(9.5, 6.0, 7.0) @(12.0, 7.0, 9.0) "walnut" $PAL_WALNUT -seed 17 -woodGrain $true -rot @{origin=@(9.5,6.5,8);axis="z";angle=22.5} -inflate (-0.008)))

    # Main mahogany table apron (beveled crescent corners toward +Z player side!)
    [void]$el.Add((Box-El $pk "apron_core" @(1.5, 8.0, 3.0) @(14.5, 10.0, 11.5) "mahog" $PAL_MAHOGANY -seed 20 -woodGrain $true))
    [void]$el.Add((Box-El $pk "apron_front" @(3.5, 8.0, 11.5) @(12.5, 10.0, 13.0) "mahog" $PAL_MAHOGANY -seed 21 -woodGrain $true))
    [void]$el.Add((Box-El $pk "brass_belt_back" @(1.0, 8.5, 2.5) @(15.0, 9.0, 3.0) "brass" $PAL_BRASS -seed 22))
    [void]$el.Add((Box-El $pk "brass_belt_w" @(1.0, 8.5, 3.0) @(1.5, 9.0, 11.5) "brass" $PAL_BRASS -seed 23))
    [void]$el.Add((Box-El $pk "brass_belt_e" @(14.5, 8.5, 3.0) @(15.0, 9.0, 11.5) "brass" $PAL_BRASS -seed 24))
    [void]$el.Add((Box-El $pk "brass_belt_f" @(3.5, 8.5, 13.0) @(12.5, 9.0, 13.5) "brass" $PAL_BRASS -seed 25))

    # Hand-painted plush emerald baize blackjack felt (12x8.5 voxels -> 24x17 px!)
    $fr = Alloc-Rect $pk 24 17
    Paint-JappaPlate $pk.bmp $fr.x $fr.y 24 17 $PAL_FELT -seed 30 -diagSheen $false -softBevel $true
    $cWhite = HexColor "#ebe4d1"; $cGold = HexColor "#e6c35c"; $cFeltDk = HexColor "#0b3d26"
    # Curved dealer arc across top-middle of felt
    for ($i = 2; $i -lt 22; $i++) {
        $dx = ($i - 11.5) / 10.0
        $ay = [int][Math]::Round(5.5 + (1.0 - $dx*$dx) * 3.0)
        Set-Px $pk.bmp ($fr.x + $i) ($fr.y + $ay) $cGold
        if ($i % 2 -eq 0 -and $ay -gt 3) { Set-Px $pk.bmp ($fr.x + $i) ($fr.y + $ay - 2) $cWhite }
    }
    # 3 crisp player betting boxes (left, center, right along z near player)
    foreach ($bx in @(4, 10, 16)) {
        for ($u = 0; $u -lt 4; $u++) {
            for ($v = 0; $v -lt 4; $v++) {
                $edge = ($u -eq 0 -or $u -eq 3 -or $v -eq 0 -or $v -eq 3)
                if ($edge) { Set-Px $pk.bmp ($fr.x + $bx + $u) ($fr.y + 11 + $v) $cWhite }
                else { Set-Px $pk.bmp ($fr.x + $bx + $u) ($fr.y + 11 + $v) $cFeltDk }
            }
        }
        Set-Px $pk.bmp ($fr.x + $bx + 1) ($fr.y + 12) $cGold
        Set-Px $pk.bmp ($fr.x + $bx + 2) ($fr.y + 13) $cGold
    }
    $feltTopUV = Make-UV $fr.x $fr.y 24 17
    [void]$el.Add((Box-El $pk "felt_deck" @(2.0, 10.0, 3.5) @(14.0, 10.5, 12.0) "felt" $PAL_FELT -seed 31 -diagSheen $false -overrideUV @{ up = $feltTopUV }))

    # Dealer straight mahogany back rail + brass inner lip
    [void]$el.Add((Box-El $pk "rail_dealer" @(1.0, 10.0, 2.5) @(15.0, 11.5, 3.5) "mahog" $PAL_MAHOGANY -seed 33 -woodGrain $true))
    [void]$el.Add((Box-El $pk "rail_dealer_brass" @(1.5, 11.5, 2.5) @(14.5, 12.0, 3.0) "brass" $PAL_BRASS -seed 34))

    # Padded dark-leather crescent armrest wrapping sides & player front (clean 0/±45 joints!)
    [void]$el.Add((Box-El $pk "arm_w" @(0.5, 10.0, 3.5) @(2.0, 11.5, 10.0) "leather" $PAL_LEATHER -seed 40))
    [void]$el.Add((Box-El $pk "arm_e" @(14.0, 10.0, 3.5) @(15.5, 11.5, 10.0) "leather" $PAL_LEATHER -seed 41))
    [void]$el.Add((Box-El $pk "arm_sw" @(1.0, 10.0, 9.5) @(2.5, 11.5, 12.5) "leather" $PAL_LEATHER -seed 42 -rot @{origin=@(1.75,10.75,9.5);axis="y";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "arm_se" @(13.5, 10.0, 9.5) @(15.0, 11.5, 12.5) "leather" $PAL_LEATHER -seed 43 -rot @{origin=@(14.25,10.75,9.5);axis="y";angle=-45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "arm_f" @(3.5, 10.0, 12.0) @(12.5, 11.5, 13.5) "leather" $PAL_LEATHER -seed 44))

    # Brass dealer chip rack with 4 crisp chip rows painted inside (4x1.5 voxels -> 8x3 px top)
    $cr = Alloc-Rect $pk 8 3
    $cBr = HexColor "#b58b36"; $cBrHi = HexColor "#f2d479"
    $chipCols = @((HexColor "#cf524e"), (HexColor "#4c84d6"), (HexColor "#fcf8eb"), (HexColor "#333840"))
    for ($j = 0; $j -lt 3; $j++) {
        for ($i = 0; $i -lt 8; $i++) {
            $c = if ($j -eq 0 -or $j -eq 2) { $cBr } else { $chipCols[[int][Math]::Floor($i / 2.0)] }
            if ($j -eq 0 -and $i % 2 -eq 0) { $c = $cBrHi }
            Set-Px $pk.bmp ($cr.x + $i) ($cr.y + $j) $c
        }
    }
    [void]$el.Add((Box-El $pk "chip_rack" @(6.0, 10.5, 3.5) @(10.0, 11.5, 5.0) "brass" $PAL_BRASS -seed 50 -overrideUV @{ up = (Make-UV $cr.x $cr.y 8 3) }))

    # Mahogany dealing shoe on dealer left (+X, -Z) with angled front face & peeking cards
    [void]$el.Add((Box-El $pk "shoe_body" @(11.0, 10.5, 4.0) @(13.0, 12.0, 6.5) "mahog" $PAL_MAHOGANY -seed 52 -woodGrain $true -rot @{origin=@(12,10.5,5.25);axis="y";angle=22.5}))
    [void]$el.Add((Box-El $pk "shoe_cards" @(11.0, 11.0, 4.5) @(12.5, 11.5, 6.0) "ivory" $PAL_IVORY -seed 53 -rot @{origin=@(12,10.5,5.25);axis="y";angle=22.5} -inflate (-0.008)))

    # Discard tray on dealer right (-X, -Z)
    [void]$el.Add((Box-El $pk "discard_tray" @(3.0, 10.5, 4.0) @(4.5, 11.5, 5.5) "charcoal" $PAL_CHARCOAL -seed 54))

    # Dealt miniature playing cards (2.0x0.5x2.5 -> 4x5 px!)
    $cd1 = Alloc-Rect $pk 4 5; Paint-PlayingCard $pk.bmp $cd1.x $cd1.y 4 5 $true $false
    $cd2 = Alloc-Rect $pk 4 5; Paint-PlayingCard $pk.bmp $cd2.x $cd2.y 4 5 $false $false
    $cd3 = Alloc-Rect $pk 4 5; Paint-PlayingCard $pk.bmp $cd3.x $cd3.y 4 5 $true $true
    [void]$el.Add((Box-El $pk "card_d1" @(5.5, 10.5, 6.0) @(7.5, 11.0, 8.5) "ivory" $PAL_IVORY -seed 60 -overrideUV @{ up = (Make-UV $cd1.x $cd1.y 4 5) }))
    [void]$el.Add((Box-El $pk "card_d2" @(8.0, 10.5, 6.0) @(10.0, 11.0, 8.5) "ivory" $PAL_IVORY -seed 61 -rot @{origin=@(9,10.75,7.25);axis="y";angle=22.5} -overrideUV @{ up = (Make-UV $cd3.x $cd3.y 4 5) }))
    [void]$el.Add((Box-El $pk "card_p1" @(7.0, 10.5, 9.0) @(9.0, 11.0, 11.5) "ivory" $PAL_IVORY -seed 62 -rot @{origin=@(8,10.75,10.25);axis="y";angle=-22.5} -overrideUV @{ up = (Make-UV $cd2.x $cd2.y 4 5) }))

    # Chip stacks in player betting boxes
    [void]$el.Add((Box-El $pk "chips_red"  @(4.5, 10.5, 9.5) @(5.5, 11.5, 10.5) "crimson" $PAL_CRIMSON -seed 64))
    [void]$el.Add((Box-El $pk "chips_blue" @(10.5, 10.5, 9.5) @(11.5, 12.0, 10.5) "chip_b" $PAL_CHIP_BLUE -seed 65))
    [void]$el.Add((Box-El $pk "chips_gold" @(4.5, 11.5, 9.5) @(5.5, 12.0, 10.5) "brass" $PAL_BRASS -seed 66))

    Save-ModelAndAtlas "blackjack_table" $pk $el (Load-Display "blackjack_table")
}

# ==============================================================================
# 2. CRAPS TABLE
# ==============================================================================
function Build-CrapsTable {
    $pk = New-Packer
    $el = New-Object System.Collections.ArrayList

    # 4 turned mahogany legs with brass foot ferrules + H-stretcher
    $legPos = @(@(1.5, 3.0), @(13.0, 3.0), @(1.5, 11.5), @(13.0, 11.5))
    $li = 0
    foreach ($lp in $legPos) {
        $x = $lp[0]; $z = $lp[1]
        [void]$el.Add((Box-El $pk "leg_foot_$li" @($x, 0.0, $z) @(($x+1.5), 1.0, ($z+1.5)) "brass" $PAL_BRASS -seed (2+$li)))
        [void]$el.Add((Box-El $pk "leg_shaft_$li" @($x, 1.0, $z) @(($x+1.5), 7.5, ($z+1.5)) "walnut" $PAL_WALNUT -seed (10+$li) -woodGrain $true))
        [void]$el.Add((Box-El $pk "leg_ring_$li" @(($x-0.0), 4.0, ($z-0.0)) @(($x+1.5), 4.5, ($z+1.5)) "brass" $PAL_BRASS -seed (16+$li) -inflate 0.05))
        $li++
    }
    [void]$el.Add((Box-El $pk "str_w" @(1.5, 2.0, 4.5) @(3.0, 3.0, 11.5) "mahog" $PAL_MAHOGANY -seed 20 -woodGrain $true))
    [void]$el.Add((Box-El $pk "str_e" @(13.0, 2.0, 4.5) @(14.5, 3.0, 11.5) "mahog" $PAL_MAHOGANY -seed 21 -woodGrain $true))
    [void]$el.Add((Box-El $pk "str_mid" @(3.0, 2.0, 7.5) @(13.0, 3.0, 8.5) "mahog" $PAL_MAHOGANY -seed 22 -woodGrain $true))
    [void]$el.Add((Box-El $pk "str_brass" @(7.0, 2.0, 7.0) @(9.0, 3.0, 9.0) "brass" $PAL_BRASS -seed 23 -inflate (-0.008)))

    # Deep mahogany tub base + brass trim band
    [void]$el.Add((Box-El $pk "tub_base" @(0.5, 7.5, 2.5) @(15.5, 10.0, 13.5) "mahog" $PAL_MAHOGANY -seed 25 -woodGrain $true -aoBottom $true))
    [void]$el.Add((Box-El $pk "brass_band_n" @(0.5, 8.0, 2.0) @(15.5, 8.5, 2.5) "brass" $PAL_BRASS -seed 26))
    [void]$el.Add((Box-El $pk "brass_band_s" @(0.5, 8.0, 13.5) @(15.5, 8.5, 14.0) "brass" $PAL_BRASS -seed 27))
    [void]$el.Add((Box-El $pk "brass_band_w" @(0.0, 8.0, 2.5) @(0.5, 8.5, 13.5) "brass" $PAL_BRASS -seed 28))
    [void]$el.Add((Box-El $pk "brass_band_e" @(15.5, 8.0, 2.5) @(16.0, 8.5, 13.5) "brass" $PAL_BRASS -seed 29))

    # Hand-painted emerald baize craps playing layout (13x9 voxels -> 26x18 px!)
    $fr = Alloc-Rect $pk 26 18
    Paint-JappaPlate $pk.bmp $fr.x $fr.y 26 18 $PAL_FELT -seed 30 -diagSheen $false -softBevel $true
    $cW = HexColor "#f0ebd8"; $cG = HexColor "#e6c35c"; $cR = HexColor "#cf524e"; $cDk = HexColor "#0b3d26"
    # Outer Pass Line white border
    for ($i = 1; $i -lt 25; $i++) {
        Set-Px $pk.bmp ($fr.x+$i) ($fr.y+1) $cW
        Set-Px $pk.bmp ($fr.x+$i) ($fr.y+16) $cW
    }
    for ($j = 1; $j -lt 17; $j++) {
        Set-Px $pk.bmp ($fr.x+1) ($fr.y+$j) $cW
        Set-Px $pk.bmp ($fr.x+24) ($fr.y+$j) $cW
    }
    # Place bet boxes (4,5,6,8,9,10) across upper strip
    foreach ($bx in @(4, 7, 10, 13, 16, 19)) {
        Set-Px $pk.bmp ($fr.x+$bx) ($fr.y+3) $cG
        Set-Px $pk.bmp ($fr.x+$bx+1) ($fr.y+3) $cG
        Set-Px $pk.bmp ($fr.x+$bx) ($fr.y+4) $cDk
        Set-Px $pk.bmp ($fr.x+$bx+1) ($fr.y+4) $cDk
        Set-Px $pk.bmp ($fr.x+$bx) ($fr.y+5) $cW
        Set-Px $pk.bmp ($fr.x+$bx+1) ($fr.y+5) $cW
    }
    # Red "FIELD" box bottom-left + prop box right
    for ($i = 4; $i -le 13; $i++) {
        Set-Px $pk.bmp ($fr.x+$i) ($fr.y+10) $cG
        Set-Px $pk.bmp ($fr.x+$i) ($fr.y+13) $cG
    }
    for ($i = 16; $i -le 21; $i++) {
        Set-Px $pk.bmp ($fr.x+$i) ($fr.y+9) $cR
        Set-Px $pk.bmp ($fr.x+$i) ($fr.y+13) $cR
    }
    # Center divider line
    for ($j = 3; $j -le 14; $j++) { Set-Px $pk.bmp ($fr.x+14) ($fr.y+$j) $cW }
    [void]$el.Add((Box-El $pk "felt_deck" @(1.5, 10.0, 3.5) @(14.5, 10.5, 12.5) "felt" $PAL_FELT -seed 31 -diagSheen $false -overrideUV @{ up = (Make-UV $fr.x $fr.y 26 18) }))

    # Tall walled mahogany surround + recessed chip rail groove painted on top
    $rr = Alloc-Rect $pk 30 2
    Paint-JappaPlate $pk.bmp $rr.x $rr.y 30 2 $PAL_MAHOGANY -seed 33 -woodGrain $true
    for ($i = 3; $i -lt 27; $i++) {
        Set-Px $pk.bmp ($rr.x+$i) ($rr.y+0) (HexColor "#2b110d")
        if ($i % 5 -eq 0) { Set-Px $pk.bmp ($rr.x+$i) ($rr.y+0) (HexColor "#cf524e") }
        if ($i % 7 -eq 2) { Set-Px $pk.bmp ($rr.x+$i) ($rr.y+0) (HexColor "#4c84d6") }
    }
    $railTopUV = Make-UV $rr.x $rr.y 30 2
    [void]$el.Add((Box-El $pk "wall_n" @(0.5, 10.0, 2.5) @(15.5, 13.0, 3.5) "mahog" $PAL_MAHOGANY -seed 34 -woodGrain $true -overrideUV @{ up = $railTopUV }))
    [void]$el.Add((Box-El $pk "wall_s" @(0.5, 10.0, 12.5) @(15.5, 13.0, 13.5) "mahog" $PAL_MAHOGANY -seed 35 -woodGrain $true -overrideUV @{ up = $railTopUV }))
    [void]$el.Add((Box-El $pk "wall_w" @(0.5, 10.0, 3.5) @(1.5, 13.0, 12.5) "mahog" $PAL_MAHOGANY -seed 36 -woodGrain $true))
    [void]$el.Add((Box-El $pk "wall_e" @(14.5, 10.0, 3.5) @(15.5, 13.0, 12.5) "mahog" $PAL_MAHOGANY -seed 37 -woodGrain $true))

    # Padded top leather rail bumpers wrapping all 4 walls + brass outer handrail trim
    [void]$el.Add((Box-El $pk "bump_n" @(0.5, 13.0, 2.5) @(15.5, 13.5, 3.5) "leather" $PAL_LEATHER -seed 38))
    [void]$el.Add((Box-El $pk "bump_s" @(0.5, 13.0, 12.5) @(15.5, 13.5, 13.5) "leather" $PAL_LEATHER -seed 39))
    [void]$el.Add((Box-El $pk "bump_w" @(0.5, 13.0, 3.5) @(1.5, 13.5, 12.5) "leather" $PAL_LEATHER -seed 38))
    [void]$el.Add((Box-El $pk "bump_e" @(14.5, 13.0, 3.5) @(15.5, 13.5, 12.5) "leather" $PAL_LEATHER -seed 39))
    [void]$el.Add((Box-El $pk "rail_brass_n" @(0.0, 12.0, 2.0) @(16.0, 12.5, 2.5) "brass" $PAL_BRASS -seed 40))
    [void]$el.Add((Box-El $pk "rail_brass_s" @(0.0, 12.0, 13.5) @(16.0, 12.5, 14.0) "brass" $PAL_BRASS -seed 41))
    [void]$el.Add((Box-El $pk "rail_brass_w" @(0.0, 12.0, 2.5) @(0.5, 12.5, 13.5) "brass" $PAL_BRASS -seed 42))
    [void]$el.Add((Box-El $pk "rail_brass_e" @(15.5, 12.0, 2.5) @(16.0, 12.5, 13.5) "brass" $PAL_BRASS -seed 43))

    # Twin miniature casino dice (1.5x1.5x1.5 -> 3x3 px faces!) — 1 red, 1 ivory white
    $dr5 = Alloc-Rect $pk 3 3; Paint-DieFace $pk.bmp $dr5.x $dr5.y 3 "#b5282f" "#db4c48" "#6e171b" "#fff9ed" 5
    $dr3 = Alloc-Rect $pk 3 3; Paint-DieFace $pk.bmp $dr3.x $dr3.y 3 "#b5282f" "#db4c48" "#6e171b" "#fff9ed" 3
    $dr1 = Alloc-Rect $pk 3 3; Paint-DieFace $pk.bmp $dr1.x $dr1.y 3 "#b5282f" "#db4c48" "#6e171b" "#fff9ed" 1
    $dw4 = Alloc-Rect $pk 3 3; Paint-DieFace $pk.bmp $dw4.x $dw4.y 3 "#f0ebd8" "#fffdf7" "#bfb7a3" "#b5282f" 4
    $dw2 = Alloc-Rect $pk 3 3; Paint-DieFace $pk.bmp $dw2.x $dw2.y 3 "#f0ebd8" "#fffdf7" "#bfb7a3" "#22252b" 2
    [void]$el.Add((Box-El $pk "die_red" @(8.5, 10.5, 6.0) @(10.0, 12.0, 7.5) "crimson" $PAL_CRIMSON -seed 50 -rot @{origin=@(9.25,11.25,6.75);axis="y";angle=22.5} `
        -overrideUV @{ up = (Make-UV $dr5.x $dr5.y 3 3); north = (Make-UV $dr3.x $dr3.y 3 3); east = (Make-UV $dr1.x $dr1.y 3 3); south = (Make-UV $dr3.x $dr3.y 3 3); west = (Make-UV $dr1.x $dr1.y 3 3) }))
    [void]$el.Add((Box-El $pk "die_white" @(11.0, 10.5, 8.0) @(12.5, 12.0, 9.5) "ivory" $PAL_IVORY -seed 51 -rot @{origin=@(11.75,11.25,8.75);axis="y";angle=-22.5} `
        -overrideUV @{ up = (Make-UV $dw4.x $dw4.y 3 3); north = (Make-UV $dw2.x $dw2.y 3 3); east = (Make-UV $dw2.x $dw2.y 3 3); south = (Make-UV $dw4.x $dw4.y 3 3); west = (Make-UV $dw2.x $dw2.y 3 3) }))

    # Dealer ON/OFF puck + mini brass stickman rake
    [void]$el.Add((Box-El $pk "puck" @(3.5, 10.5, 4.5) @(5.0, 11.0, 6.0) "ivory" $PAL_IVORY -seed 52))
    [void]$el.Add((Box-El $pk "puck_rim" @(3.5, 11.0, 4.5) @(5.0, 11.5, 6.0) "charcoal" $PAL_CHARCOAL -seed 53 -rot @{origin=@(4.25,11.25,5.25);axis="y";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "stick" @(5.0, 10.5, 10.5) @(11.0, 11.0, 11.0) "brass" $PAL_BRASS -seed 54 -rot @{origin=@(8.0,10.75,10.75);axis="y";angle=-22.5}))

    Save-ModelAndAtlas "craps_table" $pk $el (Load-Display "craps_table")
}

# ==============================================================================
# 3. ROULETTE TABLE
# ==============================================================================
function Build-RouletteTable {
    $pk = New-Packer
    $el = New-Object System.Collections.ArrayList

    # Twin ornate pedestal trestles + arched feet + brass crossbeam
    foreach ($side in @(@("w", 3.5), @("e", 11.0))) {
        $sn = $side[0]; $sx = $side[1]
        [void]$el.Add((Box-El $pk "ped_foot_$sn" @($sx, 0.0, 4.0) @(($sx+1.5), 1.0, 12.0) "walnut" $PAL_WALNUT -seed 2 -woodGrain $true))
        [void]$el.Add((Box-El $pk "ped_ferr_n_$sn" @($sx, 0.0, 3.5) @(($sx+1.5), 1.0, 4.5) "brass" $PAL_BRASS -seed 3 -inflate (-0.008)))
        [void]$el.Add((Box-El $pk "ped_ferr_s_$sn" @($sx, 0.0, 11.5) @(($sx+1.5), 1.0, 12.5) "brass" $PAL_BRASS -seed 4 -inflate (-0.008)))
        [void]$el.Add((Box-El $pk "ped_col_$sn" @(($sx), 1.0, 6.5) @(($sx+1.5), 7.5, 9.5) "mahog" $PAL_MAHOGANY -seed 5 -woodGrain $true))
        [void]$el.Add((Box-El $pk "ped_ring_$sn" @(($sx), 4.0, 6.5) @(($sx+1.5), 4.5, 9.5) "brass" $PAL_BRASS -seed 6 -inflate 0.05))
    }
    [void]$el.Add((Box-El $pk "crossbeam" @(5.0, 2.0, 7.0) @(11.0, 3.0, 9.0) "walnut" $PAL_WALNUT -seed 8 -woodGrain $true))
    [void]$el.Add((Box-El $pk "cross_brass" @(7.5, 2.0, 7.0) @(8.5, 3.0, 9.0) "brass" $PAL_BRASS -seed 9 -inflate 0.04))

    # Mahogany frame + brass lower trim band
    [void]$el.Add((Box-El $pk "frame_base" @(0.5, 7.5, 2.5) @(15.5, 10.0, 13.5) "mahog" $PAL_MAHOGANY -seed 12 -woodGrain $true -aoBottom $true))
    [void]$el.Add((Box-El $pk "brass_n" @(0.5, 8.0, 2.0) @(15.5, 8.5, 2.5) "brass" $PAL_BRASS -seed 13))
    [void]$el.Add((Box-El $pk "brass_s" @(0.5, 8.0, 13.5) @(15.5, 8.5, 14.0) "brass" $PAL_BRASS -seed 14))
    [void]$el.Add((Box-El $pk "brass_w" @(0.0, 8.0, 2.5) @(0.5, 8.5, 13.5) "brass" $PAL_BRASS -seed 15))
    [void]$el.Add((Box-El $pk "brass_e" @(15.5, 8.0, 2.5) @(16.0, 8.5, 13.5) "brass" $PAL_BRASS -seed 16))

    # Hand-painted emerald felt betting grid (13x9 voxels -> 26x18 px!)
    $fr = Alloc-Rect $pk 26 18
    Paint-JappaPlate $pk.bmp $fr.x $fr.y 26 18 $PAL_FELT -seed 20 -diagSheen $false -softBevel $true
    $cR = HexColor "#c42b33"; $cB = HexColor "#20242b"; $cG = HexColor "#218f4b"; $cGold = HexColor "#e6c35c"; $cW = HexColor "#f0ebd8"
    # Right side (x=12..24) = roulette betting grid!
    for ($row = 0; $row -lt 3; $row++) {
        for ($col = 0; $col -lt 5; $col++) {
            $isRed = (($row + $col) % 2 -eq 0)
            $cc = if ($isRed) { $cR } else { $cB }
            $px0 = $fr.x + 13 + $col * 2; $py0 = $fr.y + 4 + $row * 3
            Set-Px $pk.bmp $px0 $py0 $cc; Set-Px $pk.bmp ($px0+1) $py0 $cc
            Set-Px $pk.bmp $px0 ($py0+1) $cc; Set-Px $pk.bmp ($px0+1) ($py0+1) $cc
            Set-Px $pk.bmp $px0 ($py0+2) $cGold; Set-Px $pk.bmp ($px0+1) ($py0+2) $cGold
        }
    }
    # Green 0 cell at x=12
    for ($j = 4; $j -le 12; $j++) { Set-Px $pk.bmp ($fr.x+12) ($fr.y+$j) $cG }
    # Outer Red/Black/Even/Odd boxes bottom row
    for ($i = 13; $i -lt 23; $i++) {
        $cc = if ($i -lt 18) { $cR } else { $cB }
        Set-Px $pk.bmp ($fr.x+$i) ($fr.y+14) $cc
        Set-Px $pk.bmp ($fr.x+$i) ($fr.y+15) $cW
    }
    [void]$el.Add((Box-El $pk "felt_deck" @(1.5, 10.0, 3.5) @(14.5, 10.5, 12.5) "felt" $PAL_FELT -seed 21 -diagSheen $false -overrideUV @{ up = (Make-UV $fr.x $fr.y 26 18) }))

    # Outer mahogany + brass trim rim rails
    [void]$el.Add((Box-El $pk "rail_n" @(0.5, 10.0, 2.5) @(15.5, 11.5, 3.5) "mahog" $PAL_MAHOGANY -seed 22 -woodGrain $true))
    [void]$el.Add((Box-El $pk "rail_s" @(0.5, 10.0, 12.5) @(15.5, 11.5, 13.5) "mahog" $PAL_MAHOGANY -seed 23 -woodGrain $true))
    [void]$el.Add((Box-El $pk "rail_w" @(0.5, 10.0, 3.5) @(1.5, 11.5, 12.5) "mahog" $PAL_MAHOGANY -seed 24 -woodGrain $true))
    [void]$el.Add((Box-El $pk "rail_e" @(14.5, 10.0, 3.5) @(15.5, 11.5, 12.5) "mahog" $PAL_MAHOGANY -seed 25 -woodGrain $true))
    [void]$el.Add((Box-El $pk "rail_lip_n" @(1.0, 11.5, 2.5) @(15.0, 12.0, 3.0) "brass" $PAL_BRASS -seed 26))
    [void]$el.Add((Box-El $pk "rail_lip_s" @(1.0, 11.5, 13.0) @(15.0, 12.0, 13.5) "brass" $PAL_BRASS -seed 27))
    [void]$el.Add((Box-El $pk "rail_lip_w" @(0.5, 11.5, 3.0) @(1.0, 12.0, 13.0) "brass" $PAL_BRASS -seed 28))
    [void]$el.Add((Box-El $pk "rail_lip_e" @(15.0, 11.5, 3.0) @(15.5, 12.0, 13.0) "brass" $PAL_BRASS -seed 29))

    # Sculpted octagonal sunken mahogany-and-brass roulette wheel (0/45 deg!) centered at (4.5, 8.0)
    $wr = Alloc-Rect $pk 8 8
    $cPocketR = HexColor "#cf3838"; $cPocketB = HexColor "#1b1e24"; $cPocketG = HexColor "#218f4b"; $cBr = HexColor "#d9b152"
    for ($j = 0; $j -lt 8; $j++) {
        for ($i = 0; $i -lt 8; $i++) {
            $dx = $i - 3.5; $dy = $j - 3.5
            $dist = [Math]::Sqrt($dx*$dx + $dy*$dy)
            if ($dist -lt 1.3) { Set-Px $pk.bmp ($wr.x+$i) ($wr.y+$j) $cBr }
            elseif ($dist -lt 3.7) {
                $ang = [Math]::Atan2($dy, $dx)
                $seg = [int][Math]::Floor(($ang + [Math]::PI) / ([Math]::PI / 6.0))
                if ($seg -eq 0) { Set-Px $pk.bmp ($wr.x+$i) ($wr.y+$j) $cPocketG }
                elseif ($seg % 2 -eq 0) { Set-Px $pk.bmp ($wr.x+$i) ($wr.y+$j) $cPocketR }
                else { Set-Px $pk.bmp ($wr.x+$i) ($wr.y+$j) $cPocketB }
            } else { Set-Px $pk.bmp ($wr.x+$i) ($wr.y+$j) (HexColor "#876324") }
        }
    }
    $wheelUV = Make-UV $wr.x $wr.y 8 8
    [void]$el.Add((Box-El $pk "wheel_bowl_0"  @(2.0, 10.5, 5.5) @(7.0, 12.0, 10.5) "mahog" $PAL_MAHOGANY -seed 30 -woodGrain $true))
    [void]$el.Add((Box-El $pk "wheel_bowl_45" @(2.0, 10.5, 5.5) @(7.0, 12.0, 10.5) "mahog" $PAL_MAHOGANY -seed 31 -woodGrain $true -rot @{origin=@(4.5,11.25,8.0);axis="y";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "wheel_rim_0"   @(2.5, 11.5, 6.0) @(6.5, 12.0, 10.0) "brass" $PAL_BRASS -seed 32))
    [void]$el.Add((Box-El $pk "wheel_rim_45"  @(2.5, 11.5, 6.0) @(6.5, 12.0, 10.0) "brass" $PAL_BRASS -seed 33 -rot @{origin=@(4.5,11.75,8.0);axis="y";angle=45} -inflate (-0.008)))
    # Crisp single un-rotated pocket disc sitting cleanly inside the octagonal brass rim
    [void]$el.Add((Box-El $pk "wheel_disc"    @(2.5, 12.0, 6.0) @(6.5, 12.5, 10.0) "brass" $PAL_BRASS -seed 33 -overrideUV @{ up = $wheelUV }))
    # Slim golden spinning turret cross-arms + finial
    [void]$el.Add((Box-El $pk "turret_post"  @(4.25, 12.5, 7.75) @(4.75, 14.0, 8.25) "brass" $PAL_BRASS -seed 34))
    [void]$el.Add((Box-El $pk "turret_arm_a" @(3.25, 13.0, 7.75) @(5.75, 13.5, 8.25) "brass" $PAL_BRASS -seed 35 -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "turret_arm_b" @(4.25, 13.0, 6.75) @(4.75, 13.5, 9.25) "brass" $PAL_BRASS -seed 36 -inflate (-0.008)))
    # Ivory ball + betting marker dolly & mini chip stacks
    [void]$el.Add((Box-El $pk "ball" @(2.5, 12.5, 7.5) @(3.0, 13.0, 8.0) "ivory" $PAL_IVORY -seed 38))
    [void]$el.Add((Box-El $pk "dolly" @(10.5, 10.5, 6.5) @(11.0, 11.5, 7.0) "brass" $PAL_BRASS -seed 39))
    [void]$el.Add((Box-El $pk "chip_r" @(12.0, 10.5, 9.0) @(13.0, 11.5, 10.0) "crimson" $PAL_CRIMSON -seed 40))
    [void]$el.Add((Box-El $pk "chip_b" @(9.0, 10.5, 10.0) @(10.0, 11.5, 11.0) "chip_b" $PAL_CHIP_BLUE -seed 41))

    Save-ModelAndAtlas "roulette_table" $pk $el (Load-Display "roulette_table")
}

# ==============================================================================
# 4. AUTO-SMELT DRILL (Heavy industrial thermal-boring drill, facing -Z)
# ==============================================================================
function Build-AutoSmeltDrill {
    $pk = New-Packer
    $el = New-Object System.Collections.ArrayList

    # Ergonomic -22.5° rear grip + trigger + heavy thermal battery pack
    [void]$el.Add((Box-El $pk "grip" @(6.5, 2.0, 11.0) @(9.5, 6.5, 13.5) "iron_d" $PAL_IRON_DARK -seed 2 -rivets $true -rot @{origin=@(8.0,6.5,12.25);axis="x";angle=-22.5}))
    [void]$el.Add((Box-El $pk "trigger" @(7.5, 5.0, 10.0) @(8.5, 6.5, 11.0) "molten" $PAL_MOLTEN -seed 3 -light 14))
    [void]$el.Add((Box-El $pk "battery" @(6.0, 0.5, 10.5) @(10.0, 2.0, 15.0) "iron_d" $PAL_IRON_DARK -seed 4 -rivets $true))
    [void]$el.Add((Box-El $pk "bat_glow_l" @(5.5, 1.0, 11.5) @(6.0, 1.5, 14.0) "molten" $PAL_MOLTEN -seed 5 -light 14))
    [void]$el.Add((Box-El $pk "bat_glow_r" @(10.0, 1.0, 11.5) @(10.5, 1.5, 14.0) "molten" $PAL_MOLTEN -seed 6 -light 14))
    [void]$el.Add((Box-El $pk "bat_brass" @(6.5, 0.5, 15.0) @(9.5, 1.5, 15.5) "brass" $PAL_BRASS -seed 7))

    # Heavy chamfered motor housing with vents & thermal core glow strips
    $vr = Alloc-Rect $pk 10 6; Paint-Vents $pk.bmp $vr.x $vr.y 10 6 $PAL_IRON_FRAME -horizontal $true
    $ventUV = Make-UV $vr.x $vr.y 10 6
    [void]$el.Add((Box-El $pk "motor_core" @(5.5, 6.5, 7.0) @(10.5, 11.5, 14.0) "iron_f" $PAL_IRON_FRAME -seed 10 -rivets $true -panelSeam $true))
    [void]$el.Add((Box-El $pk "motor_chamf_t" @(6.5, 11.5, 7.5) @(9.5, 12.0, 13.5) "iron_d" $PAL_IRON_DARK -seed 11))
    [void]$el.Add((Box-El $pk "motor_vent_l" @(5.0, 7.5, 8.0) @(5.5, 10.5, 13.0) "iron_f" $PAL_IRON_FRAME -seed 12 -overrideUV @{ west = $ventUV }))
    [void]$el.Add((Box-El $pk "motor_vent_r" @(10.5, 7.5, 8.0) @(11.0, 10.5, 13.0) "iron_f" $PAL_IRON_FRAME -seed 13 -overrideUV @{ east = $ventUV }))
    [void]$el.Add((Box-El $pk "glow_side_l" @(4.5, 8.5, 9.0) @(5.0, 9.5, 12.0) "molten" $PAL_MOLTEN -seed 14 -light 14))
    [void]$el.Add((Box-El $pk "glow_side_r" @(11.0, 8.5, 9.0) @(11.5, 9.5, 12.0) "molten" $PAL_MOLTEN -seed 15 -light 14))
    [void]$el.Add((Box-El $pk "rear_cap" @(6.0, 7.0, 14.0) @(10.0, 11.0, 14.5) "copper" $PAL_COPPER -seed 16 -rivets $true))

    # Top heavy D-loop handle with inward-angled front/rear struts
    [void]$el.Add((Box-El $pk "handle_bar" @(7.0, 13.0, 8.0) @(9.0, 14.0, 13.0) "iron_d" $PAL_IRON_DARK -seed 18))
    [void]$el.Add((Box-El $pk "handle_f" @(7.0, 11.5, 7.5) @(9.0, 13.5, 8.5) "iron_f" $PAL_IRON_FRAME -seed 19 -rot @{origin=@(8,11.5,8);axis="x";angle=22.5} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "handle_b" @(7.0, 11.5, 12.5) @(9.0, 13.5, 13.5) "iron_f" $PAL_IRON_FRAME -seed 20 -rot @{origin=@(8,11.5,13);axis="x";angle=-22.5} -inflate (-0.008)))

    # Caution-striped chuck collar
    $cr = Alloc-Rect $pk 12 2; Paint-CautionRect $pk.bmp $cr.x $cr.y 12 2
    $cs = Alloc-Rect $pk 2 12; Paint-CautionRect $pk.bmp $cs.x $cs.y 2 12
    $cf = Alloc-Rect $pk 12 12; Paint-CautionRect $pk.bmp $cf.x $cf.y 12 12
    [void]$el.Add((Box-El $pk "chuck" @(5.0, 6.0, 6.0) @(11.0, 12.0, 7.0) "iron_d" $PAL_IRON_DARK -seed 22 `
        -overrideUV @{ up = (Make-UV $cr.x $cr.y 12 2); down = (Make-UV $cr.x $cr.y 12 2); east = (Make-UV $cs.x $cs.y 2 12); west = (Make-UV $cs.x $cs.y 2 12); north = (Make-UV $cf.x $cf.y 12 12) }))

    # Copper heat-shield shroud (octagonal double-ring + glowing inner heating coils!)
    [void]$el.Add((Box-El $pk "shroud_0"  @(5.0, 6.0, 4.0) @(11.0, 12.0, 6.0) "copper" $PAL_COPPER -seed 24 -rivets $true))
    [void]$el.Add((Box-El $pk "shroud_45" @(5.5, 6.5, 4.0) @(10.5, 11.5, 6.0) "copper" $PAL_COPPER -seed 25 -rot @{origin=@(8,9,5);axis="z";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "coil_ring_1" @(5.5, 6.5, 3.5) @(10.5, 11.5, 4.0) "molten" $PAL_MOLTEN -seed 26 -light 14 -rot @{origin=@(8,9,3.75);axis="z";angle=45}))
    [void]$el.Add((Box-El $pk "coil_core_1" @(6.0, 7.0, 3.0) @(10.0, 11.0, 3.5) "molten" $PAL_MOLTEN -seed 27 -light 14))

    # Stepped helical tungsten-steel auger cone + glowing molten cutting flights!
    [void]$el.Add((Box-El $pk "auger_1a" @(5.5, 6.5, 1.5) @(10.5, 11.5, 3.0) "carbide" $PAL_CARBIDE -seed 30))
    [void]$el.Add((Box-El $pk "auger_1b" @(5.5, 6.5, 1.5) @(10.5, 11.5, 3.0) "copper" $PAL_COPPER -seed 31 -rot @{origin=@(8,9,2.25);axis="z";angle=45} -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "auger_coil_2" @(6.0, 7.0, 1.0) @(10.0, 11.0, 1.5) "molten" $PAL_MOLTEN -seed 32 -light 14))

    [void]$el.Add((Box-El $pk "auger_2a" @(6.0, 7.0, -0.5) @(10.0, 11.0, 1.0) "carbide" $PAL_CARBIDE -seed 33 -rot @{origin=@(8,9,0.25);axis="z";angle=22.5}))
    [void]$el.Add((Box-El $pk "auger_2b" @(6.0, 7.0, -0.5) @(10.0, 11.0, 1.0) "molten" $PAL_MOLTEN -seed 34 -light 14 -rot @{origin=@(8,9,0.25);axis="z";angle=-22.5} -inflate (-0.008)))

    [void]$el.Add((Box-El $pk "auger_3a" @(6.5, 7.5, -2.0) @(9.5, 10.5, -0.5) "carbide" $PAL_CARBIDE -seed 35 -rot @{origin=@(8,9,-1.25);axis="z";angle=45}))
    [void]$el.Add((Box-El $pk "auger_3b" @(7.0, 8.0, -2.5) @(9.0, 10.0, -1.0) "molten" $PAL_MOLTEN -seed 36 -light 14 -inflate (-0.008)))
    [void]$el.Add((Box-El $pk "auger_tip" @(7.5, 8.5, -3.5) @(8.5, 9.5, -2.0) "molten" $PAL_MOLTEN -seed 37 -light 14 -rot @{origin=@(8,9,-2.75);axis="z";angle=45}))

    Save-ModelAndAtlas "auto_smelt_drill" $pk $el (Load-Display "auto_smelt_drill")
}

# ==============================================================================
# 5. HOMING GUIDANCE MODULE (Precision optical seeker head, RPG rail mount)
# ==============================================================================
function Build-HomingGuidanceModule {
    $pk = New-Packer
    $el = New-Object System.Collections.ArrayList

    # Rail mount clamp (X=7..9, Y=10.5..11.0, Z=7.5..12.5) + brass cross-bolts
    [void]$el.Add((Box-El $pk "mount_base" @(7.0, 10.5, 7.5) @(9.0, 11.0, 12.5) "iron_d" $PAL_IRON_DARK -seed 2))
    [void]$el.Add((Box-El $pk "clamp_bolt_f" @(6.5, 10.5, 8.5) @(7.0, 11.0, 9.0) "brass" $PAL_BRASS -seed 3))
    [void]$el.Add((Box-El $pk "clamp_bolt_b" @(6.5, 10.5, 11.0) @(7.0, 11.0, 11.5) "brass" $PAL_BRASS -seed 4))

    # Main chamfered gunmetal housing
    [void]$el.Add((Box-El $pk "body_main" @(6.5, 11.0, 7.5) @(9.5, 13.0, 12.5) "iron_f" $PAL_IRON_FRAME -seed 10 -rivets $true -panelSeam $true))
    [void]$el.Add((Box-El $pk "body_top_cowl" @(7.0, 13.0, 7.5) @(9.0, 13.5, 12.0) "iron_d" $PAL_IRON_DARK -seed 11 -rivets $true))
    [void]$el.Add((Box-El $pk "side_fin_l" @(6.0, 11.5, 8.5) @(6.5, 12.5, 11.5) "brass" $PAL_BRASS -seed 12))
    [void]$el.Add((Box-El $pk "side_fin_r" @(9.5, 11.5, 8.5) @(10.0, 12.5, 11.5) "brass" $PAL_BRASS -seed 13))

    # Tactical swept-back blade antenna (angled -22.5°? No: +22.5° around X tilts top +Y backward +Z!)
    [void]$el.Add((Box-El $pk "ant_base" @(7.0, 13.5, 11.0) @(7.5, 14.0, 12.0) "brass" $PAL_BRASS -seed 14))
    [void]$el.Add((Box-El $pk "ant_blade" @(7.0, 14.0, 11.5) @(7.5, 15.5, 12.0) "iron_d" $PAL_IRON_DARK -seed 15 -rot @{origin=@(7.25,14.0,11.75);axis="x";angle=22.5}))

    # Copper radiator fin rings around seeker neck
    [void]$el.Add((Box-El $pk "neck_cu_0"  @(6.5, 11.0, 6.5) @(9.5, 13.0, 7.5) "copper" $PAL_COPPER -seed 18))
    [void]$el.Add((Box-El $pk "neck_cu_45" @(7.0, 11.0, 6.5) @(9.0, 13.0, 7.5) "copper" $PAL_COPPER -seed 19 -rot @{origin=@(8,12,7.0);axis="z";angle=45} -inflate (-0.008)))

    # Brass collar ring + beveled gunmetal nose shroud
    [void]$el.Add((Box-El $pk "collar_br_0"  @(6.5, 11.0, 6.0) @(9.5, 13.0, 6.5) "brass" $PAL_BRASS -seed 20))
    [void]$el.Add((Box-El $pk "collar_br_45" @(7.0, 11.0, 6.0) @(9.0, 13.0, 6.5) "brass" $PAL_BRASS -seed 21 -rot @{origin=@(8,12,6.25);axis="z";angle=45} -inflate (-0.008)))

    # Sleek recessed targeting sensor eye inside beveled nose bezel (2.0x2.0 -> 4x4 px, crisp crosshair iris!)
    $er = Alloc-Rect $pk 4 4
    $cEdge = HexColor "#12202b"; $cCy = HexColor "#2ec2d6"; $cAm = HexColor "#ffbb33"; $cWh = HexColor "#e6ffff"
    for ($j = 0; $j -lt 4; $j++) {
        for ($i = 0; $i -lt 4; $i++) {
            $corner = (($i -eq 0 -or $i -eq 3) -and ($j -eq 0 -or $j -eq 3))
            if ($corner) { Set-Px $pk.bmp ($er.x+$i) ($er.y+$j) $cEdge }
            elseif ($i -ge 1 -and $i -le 2 -and $j -ge 1 -and $j -le 2) { Set-Px $pk.bmp ($er.x+$i) ($er.y+$j) $cAm }
            else { Set-Px $pk.bmp ($er.x+$i) ($er.y+$j) $cCy }
        }
    }
    Set-Px $pk.bmp ($er.x+1) ($er.y+1) $cWh
    [void]$el.Add((Box-El $pk "sensor_bezel" @(6.5, 11.0, 5.5) @(9.5, 13.0, 6.0) "iron_d" $PAL_IRON_DARK -seed 23))
    [void]$el.Add((Box-El $pk "sensor_eye" @(7.0, 11.0, 5.0) @(9.0, 13.0, 5.5) "cyan_g" $PAL_STAR_CYAN -seed 24 -light 12 -overrideUV @{ north = (Make-UV $er.x $er.y 4 4) }))

    # Rear status LED + 4 protruding gold data pins!
    [void]$el.Add((Box-El $pk "rear_led" @(7.5, 12.5, 12.5) @(8.5, 13.0, 13.0) "cyan_g" $PAL_STAR_CYAN -seed 28 -light 12))
    [void]$el.Add((Box-El $pk "pin_tl" @(7.0, 12.0, 12.5) @(7.5, 12.5, 13.0) "gold" $PAL_TIN_GOLD -seed 29))
    [void]$el.Add((Box-El $pk "pin_tr" @(8.5, 12.0, 12.5) @(9.0, 12.5, 13.0) "gold" $PAL_TIN_GOLD -seed 30))
    [void]$el.Add((Box-El $pk "pin_bl" @(7.0, 11.0, 12.5) @(7.5, 11.5, 13.0) "gold" $PAL_TIN_GOLD -seed 31))
    [void]$el.Add((Box-El $pk "pin_br" @(8.5, 11.0, 12.5) @(9.0, 11.5, 13.0) "gold" $PAL_TIN_GOLD -seed 32))

    # Side telemetry LED strips perched cleanly atop side brass fins (zero overlap!)
    [void]$el.Add((Box-El $pk "led_l" @(6.0, 12.5, 8.5) @(6.5, 13.0, 9.5) "cyan_g" $PAL_STAR_CYAN -seed 33 -light 12))
    [void]$el.Add((Box-El $pk "led_r" @(9.5, 12.5, 8.5) @(10.0, 13.0, 9.5) "molten" $PAL_MOLTEN -seed 34 -light 12))

    Save-ModelAndAtlas "homing_guidance_module" $pk $el (Load-Display "homing_guidance_module")
}

# ==============================================================================
# 6-9. ESCALATING HELICAL MINING AUGER DRILL BITS (iron, steel, carbide, star)
# ==============================================================================
function Build-DrillBit {
    param(
        [string]$id,
        [string]$bodyKey, [string[]]$bodyPal,
        [string]$edgeKey, [string[]]$edgePal,
        [string]$collarKey, [string[]]$collarPal,
        [string]$shankKey, [string[]]$shankPal,
        [int]$edgeLight = 0,
        [bool]$extraTeeth = $false,
        [bool]$starSpecks = $false,
        [double]$baseW = 5.0
    )
    $pk = New-Packer
    $el = New-Object System.Collections.ArrayList

    # 1. Rear mounting hex shank (ends cleanly at Z=-1.5 matching original mount!)
    [void]$el.Add((Box-El $pk "shank_0"  @(6.5, 6.5, -4.0) @(9.5, 9.5, -1.5) $shankKey $shankPal -seed 2))
    [void]$el.Add((Box-El $pk "shank_45" @(6.5, 6.5, -4.0) @(9.5, 9.5, -1.5) $shankKey $shankPal -seed 3 -rot @{origin=@(8,8,-2.75);axis="z";angle=45} -inflate (-0.008)))

    # 2. Flanged lock collar shoulder (width = baseW + 1.0)
    $ch = ($baseW + 1.0) / 2.0
    [void]$el.Add((Box-El $pk "collar_0"  @((8-$ch), (8-$ch), -5.0) @((8+$ch), (8+$ch), -4.0) $collarKey $collarPal -seed 4 -rivets $true))
    [void]$el.Add((Box-El $pk "collar_45" @((8-$ch), (8-$ch), -5.0) @((8+$ch), (8+$ch), -4.0) $collarKey $collarPal -seed 5 -rot @{origin=@(8,8,-4.5);axis="z";angle=45} -inflate (-0.008)))
    if ($edgeLight -gt 0) {
        [void]$el.Add((Box-El $pk "collar_glow" @(5.0, 5.0, -5.5) @(11.0, 11.0, -5.0) $edgeKey $edgePal -seed 6 -light $edgeLight -rot @{origin=@(8,8,-5.25);axis="z";angle=45} -inflate (-0.008)))
    }

    # 3. 4 Escalating Tapered Helical Auger Tiers (0° + 45° octagonal core + spiraling flights!)
    $tierAngles = @(0, 22.5, 45, -22.5)
    $tierZs = @(@(-7.5, -5.0), @(-10.0, -7.5), @(-12.5, -10.0), @(-14.5, -12.5))
    $tierWs = @($baseW, ($baseW - 1.0), ($baseW - 2.0), ($baseW - 3.0))

    for ($t = 0; $t -lt 4; $t++) {
        $z0 = $tierZs[$t][0]; $z1 = $tierZs[$t][1]; $zm = ($z0 + $z1) * 0.5
        $tw = [Math]::Max(2.0, $tierWs[$t]); $h = $tw * 0.5
        $ang = $tierAngles[$t]
        $coreAng = if ($t % 2 -eq 0) { 0 } else { 22.5 }

        [void]$el.Add((Box-El $pk "t${t}_core_a" @((8-$h), (8-$h), $z0) @((8+$h), (8+$h), $z1) $bodyKey $bodyPal -seed (10+$t*3) `
            -rot @{origin=@(8,8,$zm);axis="z";angle=$coreAng}))
        [void]$el.Add((Box-El $pk "t${t}_core_b" @((8-$h), (8-$h), $z0) @((8+$h), (8+$h), $z1) $bodyKey $bodyPal -seed (11+$t*3) `
            -rot @{origin=@(8,8,$zm);axis="z";angle=($coreAng+22.5)} -inflate (-0.008)))

        # Paired helical spiral cutting flights protruding outward (flush with each tier!)
        $fw = $h + 1.0
        [void]$el.Add((Box-El $pk "t${t}_flight_a" @((8+$h-0.5), 7.5, $z0) @((8+$fw), 8.5, $z1) $edgeKey $edgePal -seed (30+$t*2) `
            -light $edgeLight -rot @{origin=@(8,8,$zm);axis="z";angle=$ang} -inflate (-0.008)))
        [void]$el.Add((Box-El $pk "t${t}_flight_b" @((8-$fw), 7.5, $z0) @((8-$h+0.5), 8.5, $z1) $edgeKey $edgePal -seed (31+$t*2) `
            -light $edgeLight -rot @{origin=@(8,8,$zm);axis="z";angle=$ang} -inflate (-0.008)))

        # Carbide / Star extra breaker teeth perpendicular to flights on first 3 tiers
        if ($extraTeeth -and $t -lt 3) {
            [void]$el.Add((Box-El $pk "t${t}_tooth_u" @(7.5, (8+$h-0.5), $z0) @(8.5, (8+$fw), ($z1-0.5)) $edgeKey $edgePal -seed (50+$t*2) `
                -light $edgeLight -rot @{origin=@(8,8,$zm);axis="z";angle=$ang} -inflate (-0.008)))
            [void]$el.Add((Box-El $pk "t${t}_tooth_d" @(7.5, (8-$fw), $z0) @(8.5, (8-$h+0.5), ($z1-0.5)) $edgeKey $edgePal -seed (51+$t*2) `
                -light $edgeLight -rot @{origin=@(8,8,$zm);axis="z";angle=$ang} -inflate (-0.008)))
        }
    }

    # 4. Sharp Chisel Boring Crown Tip (Z=-16.0..-14.5)
    [void]$el.Add((Box-El $pk "tip_base" @(7.0, 7.0, -15.0) @(9.0, 9.0, -14.0) $edgeKey $edgePal -seed 70 -light $edgeLight -rot @{origin=@(8,8,-14.5);axis="z";angle=45}))
    [void]$el.Add((Box-El $pk "tip_point" @(7.5, 7.5, -16.0) @(8.5, 8.5, -15.0) $edgeKey $edgePal -seed 71 -light $edgeLight))

    if ($starSpecks) {
        # Sprinkle tiny sparkling starlight pixels across dark obsidian atlas regions
        $sp1 = HexColor "#a6faff"; $sp2 = HexColor "#ffffff"
        for ($k = 0; $k -lt 45; $k++) {
            $sx = [int]((Hash2D $k 11 99) * 120)
            $sy = [int]((Hash2D $k 23 99) * 60)
            $pxCol = $pk.bmp.GetPixel($sx, $sy)
            if ($pxCol.A -gt 200 -and $pxCol.R -lt 70 -and $pxCol.B -gt 35) {
                Set-Px $pk.bmp $sx $sy $(if ($k % 3 -eq 0) { $sp2 } else { $sp1 })
            }
        }
    }

    Save-ModelAndAtlas $id $pk $el (Load-Display $id)
}

# ==============================================================================
# RUN ALL 9 BUILDERS
# ==============================================================================
Write-Host "Building 9 TOMYEN Jappa 3D Item Models..." -ForegroundColor Yellow
Build-BlackjackTable
Build-CrapsTable
Build-RouletteTable
Build-AutoSmeltDrill
Build-HomingGuidanceModule
Build-DrillBit -id "iron_drill_bit"    -bodyKey "steel"    -bodyPal $PAL_STEEL_BRIGHT -edgeKey "iron_f"   -edgePal $PAL_IRON_FRAME -collarKey "iron_d"  -collarPal $PAL_IRON_DARK -shankKey "iron_d" -shankPal $PAL_IRON_DARK -baseW 5.0
Build-DrillBit -id "steel_drill_bit"   -bodyKey "bsteel"   -bodyPal $PAL_BLUE_STEEL   -edgeKey "steel"    -edgePal $PAL_STEEL_BRIGHT -collarKey "iron_d" -collarPal $PAL_IRON_DARK -shankKey "iron_d" -shankPal $PAL_IRON_DARK -baseW 5.0
Build-DrillBit -id "carbide_drill_bit" -bodyKey "carbide"  -bodyPal $PAL_CARBIDE      -edgeKey "tin_gold" -edgePal $PAL_TIN_GOLD   -collarKey "brass"   -collarPal $PAL_BRASS     -shankKey "iron_d" -shankPal $PAL_IRON_DARK -extraTeeth $true -baseW 6.0
Build-DrillBit -id "star_drill_bit"    -bodyKey "obsidian" -bodyPal $PAL_OBSIDIAN     -edgeKey "star_c"   -edgePal $PAL_STAR_CYAN  -collarKey "bsteel"  -collarPal $PAL_BLUE_STEEL -shankKey "obsidian" -shankPal $PAL_OBSIDIAN -edgeLight 12 -extraTeeth $true -starSpecks $true -baseW 6.0
Write-Host "ALL 9 MODELS BUILT & AUDITED!" -ForegroundColor Green
