# Generates 10 Mojang Jappa 16x16 item sprites + 2 64x32 worn armor sheets for Moon Cheese Gear
# and renders upscaled contact sheets to the conversation scratch folder for visual audit.
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$repoRoot = (Resolve-Path (Join-Path $PSScriptRoot "..\..")).Path
$itemOutDir = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\item"
$humanoidOutDir = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\entity\equipment\humanoid"
$leggingsOutDir = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\entity\equipment\humanoid_leggings"
$scratchDir = "C:\Users\unima\.gemini\antigravity\brain\6a6ca313-3848-4b7d-8860-57a129ce9028\scratch"

New-Item -ItemType Directory -Force -Path $itemOutDir, $humanoidOutDir, $leggingsOutDir, $scratchDir | Out-Null

function HexColor([string]$hex) {
    $h = $hex.TrimStart('#')
    if ($h.Length -eq 6) {
        return [System.Drawing.Color]::FromArgb(255, [Convert]::ToInt32($h.Substring(0,2),16), [Convert]::ToInt32($h.Substring(2,2),16), [Convert]::ToInt32($h.Substring(4,2),16))
    } elseif ($h.Length -eq 8) {
        return [System.Drawing.Color]::FromArgb([Convert]::ToInt32($h.Substring(0,2),16), [Convert]::ToInt32($h.Substring(2,2),16), [Convert]::ToInt32($h.Substring(4,2),16), [Convert]::ToInt32($h.Substring(6,2),16))
    }
    throw "Invalid hex: $hex"
}

# Shared Mojang Jappa Moon Cheese + Toasted Crust + Steel Grater Palette
# Derived from moon_cheese_block.png, moon_cheese_wedge.png, and approved concept art.
$PAL = New-Object 'System.Collections.Generic.Dictionary[char, System.Drawing.Color]'
$PAL[[char]'.'] = [System.Drawing.Color]::FromArgb(0, 0, 0, 0) # transparent

# Cheese body (bright buttery specular -> rich lunar cheddar -> warm shade)
$PAL[[char]'W'] = HexColor "#FFF7B2" # brightest cream-gold specular highlight
$PAL[[char]'L'] = HexColor "#FFE66B" # light buttery yellow highlight
$PAL[[char]'Y'] = HexColor "#F6C936" # primary Moon Cheese golden yellow
$PAL[[char]'G'] = HexColor "#E2A61E" # mid-shaded rich cheddar gold
$PAL[[char]'A'] = HexColor "#C68115" # warm amber cheese shadow

# Cheese crater pits (Swiss holes - warm dark amber, NOT black)
$PAL[[char]'H'] = HexColor "#9C5512" # crater inner shadow
$PAL[[char]'K'] = HexColor "#73390B" # deep crater pit core

# Toasted crust & outlines (crusted moon cheese trim / armor border)
$PAL[[char]'T'] = HexColor "#B86B1A" # warm toasted golden-brown trim
$PAL[[char]'B'] = HexColor "#8C4710" # medium crust outline
$PAL[[char]'D'] = HexColor "#5E2B08" # dark toasted crust shadow outline

# Wooden / toasted tool handles (vanilla-style Jappa wood)
$PAL[[char]'w'] = HexColor "#8A6032" # handle highlight
$PAL[[char]'m'] = HexColor "#6B451F" # handle midtone
$PAL[[char]'d'] = HexColor "#492D12" # handle dark outline/shade

# Brushed steel & perforations for Lunar Cheese Grater
$PAL[[char]'S'] = HexColor "#EEF3F7" # bright steel specular edge
$PAL[[char]'s'] = HexColor "#CBD5DE" # light brushed steel body
$PAL[[char]'c'] = HexColor "#9AA7B4" # mid steel plate
$PAL[[char]'g'] = HexColor "#697684" # dark steel bevel/shadow
$PAL[[char]'p'] = HexColor "#353E48" # sharp grater perforation hole / dark rim
$PAL[[char]'n'] = HexColor "#1F262E" # deepest grater slot / steel outline

function Save-SpriteFromGrid([string]$name, [string[]]$rows) {
    if ($rows.Count -ne 16) { throw "$name must have 16 rows, got $($rows.Count)" }
    $bmp = [System.Drawing.Bitmap]::new(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    for ($y = 0; $y -lt 16; $y++) {
        $r = $rows[$y]
        if ($r.Length -ne 16) { throw "$name row $y must have length 16, got $($r.Length)" }
        for ($x = 0; $x -lt 16; $x++) {
            $ch = [char]$r[$x]
            if (-not $PAL.ContainsKey($ch)) { throw "$name unknown palette char '$ch' at ($x,$y)" }
            $bmp.SetPixel($x, $y, $PAL[$ch])
        }
    }
    $path = Join-Path $itemOutDir "$name.png"
    $bmp.Save($path, [System.Drawing.Imaging.ImageFormat]::Png)
    return $bmp
}

function Audit-Sprite([string]$name, [System.Drawing.Bitmap]$bmp) {
    if ($bmp.Width -ne 16 -or $bmp.Height -ne 16) { throw "Audit FAIL ($name): size $($bmp.Width)x$($bmp.Height)" }
    $ext = New-Object 'bool[,]' 16, 16
    $q = New-Object 'System.Collections.Generic.Queue[System.Drawing.Point]'
    for ($i = 0; $i -lt 16; $i++) {
        foreach ($pt in @([System.Drawing.Point]::new($i,0), [System.Drawing.Point]::new($i,15), [System.Drawing.Point]::new(0,$i), [System.Drawing.Point]::new(15,$i))) {
            if ($bmp.GetPixel($pt.X, $pt.Y).A -eq 0 -and -not $ext[$pt.X, $pt.Y]) {
                $ext[$pt.X, $pt.Y] = $true
                $q.Enqueue($pt)
            }
        }
    }
    $dirs = @(@(1,0),@(-1,0),@(0,1),@(0,-1))
    while ($q.Count -gt 0) {
        $p = $q.Dequeue()
        foreach ($d in $dirs) {
            $nx = $p.X + $d[0]; $ny = $p.Y + $d[1]
            if ($nx -ge 0 -and $nx -lt 16 -and $ny -ge 0 -and $ny -lt 16) {
                if (-not $ext[$nx, $ny] -and $bmp.GetPixel($nx, $ny).A -eq 0) {
                    $ext[$nx, $ny] = $true
                    $q.Enqueue([System.Drawing.Point]::new($nx, $ny))
                }
            }
        }
    }
    $holes = 0; $magenta = 0; $opaque = 0
    for ($y = 0; $y -lt 16; $y++) {
        for ($x = 0; $x -lt 16; $x++) {
            $c = $bmp.GetPixel($x, $y)
            if ($c.A -eq 0) {
                if (-not $ext[$x, $y]) { $holes++ }
            } else {
                $opaque++
                if ($c.R -gt 200 -and $c.B -gt 200 -and $c.G -lt 80) { $magenta++ }
            }
        }
    }
    Write-Host ("AUDIT {0,-22}: 16x16 | opaque={1,3} | interior_holes={2} | magenta={3}" -f $name, $opaque, $holes, $magenta)
    if ($holes -gt 0 -or $magenta -gt 0) { throw "Audit FAILED for $name!" }
}

# ==============================================================================================
# 10 ITEM SPRITES (16x16 Mojang Jappa)
# ==============================================================================================
$sprites = [ordered]@{}

# 1. Moon Cheese Helmet (chunky rounded Swiss-cheese helmet with nose-guard, warm crust border & craters)
$sprites["moon_cheese_helmet"] = @(
    "................"
    "................"
    "....BBBBBBBB...."
    "...BTLWWLLYYB..."
    "..BTLWLLYYHYGB.."
    "..BTLYYGYKLYAB.."
    "..BTYHYGYYGGAB.."
    "..BTYLYGGAAADB.."
    "..BTGGDBBDGGDB.."
    "..BTGDD..DDGDB.."
    "..BTGD....DGDB.."
    "..BBDD....DDBB.."
    "................"
    "................"
    "................"
    "................"
)

# 2. Moon Cheese Chestplate (broad shoulder pauldrons, curved golden Swiss-cheese cuirass, crust hem)
$sprites["moon_cheese_chestplate"] = @(
    "................"
    "................"
    "..BBBB....BBBB.."
    ".BTLWBB..BBYLTB."
    ".BTLWLYBBLYYGTB."
    ".BTLYHYWWLYYGTB."
    ".BTTGYLYYGYHATB."
    "..BBTYGYHGYTBB.."
    "...BTYGGKGYAB..."
    "...BTYGYLYGAB..."
    "...BTGYGGAAAB..."
    "...BTGGHGGADB..."
    "...BTTAAAADDB..."
    "....BBBBBBBB...."
    "................"
    "................"
)

# 3. Moon Cheese Leggings (toasted crust belt, golden cheese greaves with knee craters & trim)
$sprites["moon_cheese_leggings"] = @(
    "................"
    "................"
    "...BBBBBBBBBB..."
    "..BTTTWWWWTTTB.."
    "..BTLLYYHYYGAB.."
    "..BTLYGYYKGGAB.."
    "..BTYGHBBGYADB.."
    "..BTGGD..DGADB.."
    "..BTYGD..DGYDB.."
    "..BTKAD..DAGDB.."
    "..BTYAD..DAADB.."
    "..BTGAD..DGADB.."
    "..BTADD..DDADB.."
    "..BDDD....DDDB.."
    "................"
    "................"
)

# 4. Moon Cheese Boots (vanilla outward-facing twin cheese boots with cuffs, craters & crust soles)
$sprites["moon_cheese_boots"] = @(
    "................"
    "................"
    "................"
    "................"
    "...BBBB..BBBB..."
    "..BTWWB..BWWGB.."
    "..BTLYB..BLYGB.."
    "..BTYHB..BHYGB.."
    "..BTYGB..BGYAB.."
    "..BTGYB..BGAAB.."
    ".BBTLYB..BGYABB."
    "BTLYYGB..BGYGADB"
    "BTTGGAB..BGAADDB"
    "BDDDDDB..BDDDDDB"
    "................"
    "................"
)

# 5. Moon Cheese Sword (crisp vanilla-proportioned Swiss-cheese blade, balanced toasted-crust guard & pommel)
$sprites["moon_cheese_sword"] = @(
    ".............BBB"
    "............BWWB"
    "...........BWLWB"
    "..........BWLYGB"
    ".........BWYHGB."
    "........BWLYAB.."
    "..BB...BWKGYB..."
    "..BTB.BWLYAB...."
    "...BTBWYYAB....."
    "....BTTGAB......"
    "...BmwBTB......."
    "..BmwB.BTB......"
    ".BmwB...BB......"
    ".BTGB..........."
    ".BGYB..........."
    ".BBB............"
)

# 6. Moon Cheese Pickaxe (curved golden Swiss-cheese pick head with craters, diagonal wood handle)
$sprites["moon_cheese_pickaxe"] = @(
    "................"
    ".....BBBBBBB...."
    "....BTLWWLLYBB.."
    "...BTTLYYHYLYGB."
    "....BBBTGYKLYYGB"
    "........BBGYGYGB"
    ".........BmdBGYB"
    "........BmwB.BGB"
    ".......BmwB..BAB"
    "......BmwB...BBB"
    ".....BmwB......."
    "....BmwB........"
    "...BmwB........."
    "..BmwB.........."
    "..BddB.........."
    "................"
)

# 7. Moon Cheese Axe (authentic vanilla Minecraft hooked-beard axe silhouette in golden Swiss cheese)
$sprites["moon_cheese_axe"] = @(
    "................"
    "......BBBBBB...."
    ".....BTLWWLYB..."
    "....BTLWYYHLYB.."
    "....BTLYGYKGYB.."
    "....BTTGYGGABB.."
    ".....BBTGYBmwB.."
    "........BBmwB..."
    "........BmwB...."
    ".......BmwB....."
    "......BmwB......"
    ".....BmwB......."
    "....BmwB........"
    "...BmwB........."
    "..BddB.........."
    "................"
)

# 8. Moon Cheese Shovel (rounded golden Swiss-cheese spade scoop with craters, wood shaft + loop grip)
$sprites["moon_cheese_shovel"] = @(
    "................"
    "..........BBBBB."
    ".........BTLWWWB"
    "........BTLWLYWB"
    ".......BTLWYYHYB"
    ".......BTLYGYKGB"
    ".......BTGGYGGAB"
    "........BTGGADB."
    ".......BmwBBBB.."
    "......BmwB......"
    ".....BmwB......."
    "....BmwB........"
    "...BmwB........."
    "..BmwB.........."
    ".BTGB..........."
    ".BBB............"
)

# 9. Moon Cheese Hoe (curved golden Swiss-cheese scythe blade with crater, diagonal wood handle)
$sprites["moon_cheese_hoe"] = @(
    "................"
    ".....BBBBBBB...."
    "....BTLWWLLYBB.."
    "...BTTLYYHYLYGB."
    "....BBBTTTGYGYGB"
    "..........BmdBGB"
    ".........BmwB.BB"
    "........BmwB...."
    ".......BmwB....."
    "......BmwB......"
    ".....BmwB......."
    "....BmwB........"
    "...BmwB........."
    "..BmwB.........."
    "..BddB.........."
    "................"
)

# 10. Lunar Cheese Grater (crisp rectangular brushed-steel paddle grater, staggered grating dots, gold crust caps & ring pommel)
$sprites["lunar_cheese_grater"] = @(
    "................"
    "..........BBB..."
    ".........BTWWB.."
    "........BnSssTB."
    ".......BnSpscsTB"
    "......BnSsspssnB"
    ".....BnSpscspsn."
    "....BnSsspscggn."
    "....BnSpscsggn.."
    "...BTLnScsggn..."
    "...BTTGBgggg...."
    "...BmwBBnBB....."
    "..BmwB.........."
    ".BscB..........."
    ".BgpB..........."
    "..BB............"
)

$itemBmps = [ordered]@{}
foreach ($kv in $sprites.GetEnumerator()) {
    $bmp = Save-SpriteFromGrid $kv.Key $kv.Value
    Audit-Sprite $kv.Key $bmp
    $itemBmps[$kv.Key] = $bmp
}

# ==============================================================================================
# RENDER UPSCALED ITEM CONTACT SHEET (for visual inspection via read_file)
# ==============================================================================================
$scale = 12
$cellW = 16 * $scale + 36
$cellH = 16 * $scale + 44
$cols = 5
$rowsCount = 2
$sheetW = $cols * $cellW + 24
$sheetH = $rowsCount * $cellH + 40
$sheet = [System.Drawing.Bitmap]::new($sheetW, $sheetH, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [System.Drawing.Graphics]::FromImage($sheet)
$g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$g.Clear((HexColor "#19202B"))

$titleFont = [System.Drawing.Font]::new("Consolas", 13, [System.Drawing.FontStyle]::Bold)
$labelFont = [System.Drawing.Font]::new("Consolas", 9, [System.Drawing.FontStyle]::Regular)
$titleBrush = [System.Drawing.SolidBrush]::new((HexColor "#FFE66B"))
$labelBrush = [System.Drawing.SolidBrush]::new((HexColor "#DCE4EE"))
$cardBrush = [System.Drawing.SolidBrush]::new((HexColor "#222B38"))
$borderPen = [System.Drawing.Pen]::new((HexColor "#3A4658"), 1)

$g.DrawString("MOON CHEESE GEAR - 16x16 SPRITE AUDIT SHEET (12x NEAREST)", $titleFont, $titleBrush, 16, 10)

$idx = 0
foreach ($kv in $itemBmps.GetEnumerator()) {
    $c = $idx % $cols
    $r = [Math]::Floor($idx / $cols)
    $x0 = 12 + $c * $cellW
    $y0 = 36 + $r * $cellH
    $g.FillRectangle($cardBrush, $x0 + 4, $y0 + 4, $cellW - 8, $cellH - 8)
    $g.DrawRectangle($borderPen, $x0 + 4, $y0 + 4, $cellW - 8, $cellH - 8)
    $g.DrawImage($kv.Value, $x0 + 18, $y0 + 12, 16 * $scale, 16 * $scale)
    $g.DrawString($kv.Key, $labelFont, $labelBrush, $x0 + 12, $y0 + 16 * $scale + 16)
    $idx++
}
$sheetPath = Join-Path $scratchDir "moon_cheese_gear_sheet.png"
$sheet.Save($sheetPath, [System.Drawing.Imaging.ImageFormat]::Png)
$g.Dispose(); $sheet.Dispose()
foreach ($b in $itemBmps.Values) { $b.Dispose() }
Write-Host "Saved sprite contact sheet: $sheetPath"

# ==============================================================================================
# WORN ARMOR TEXTURES (64x32 Mojang Jappa - exact bloom_steel.png UV layout)
# ==============================================================================================
$C_SPEC = HexColor "#FFF5A8"
$C_LITE = HexColor "#FFE566"
$C_BASE = HexColor "#F5C632"
$C_MID  = HexColor "#E0A41C"
$C_SHAD = HexColor "#C47F14"
$C_TRIM = HexColor "#A85E13"
$C_EDGE = HexColor "#7A3C0B"
$C_DARK = HexColor "#542606"
$C_HOLE = HexColor "#944D0F"
$C_PIT  = HexColor "#6B3309"

function Paint-ArmorSheet([string]$templatePath, [string]$outPath, [scriptblock]$detailPainter) {
    $tpl = [System.Drawing.Bitmap]::new($templatePath)
    $out = [System.Drawing.Bitmap]::new(64, 32, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)

    # Pass 1: Build clean Mojang Jappa golden cheese shading across all non-transparent UV islands
    # with automatic toasted-crust 1px border on edges of each UV region (calm, zero random noise).
    for ($y = 0; $y -lt 32; $y++) {
        for ($x = 0; $x -lt 64; $x++) {
            $tc = $tpl.GetPixel($x, $y)
            if ($tc.A -le 10) { continue }

            # Check if on UV island boundary (neighbor transparent or sheet edge)
            $isBorder = $false
            foreach ($d in @(@(1,0),@(-1,0),@(0,1),@(0,-1))) {
                $nx = $x + $d[0]; $ny = $y + $d[1]
                if ($nx -lt 0 -or $nx -ge 64 -or $ny -lt 0 -or $ny -ge 32) {
                    $isBorder = $true; break
                }
                if ($tpl.GetPixel($nx, $ny).A -le 10) {
                    $isBorder = $true; break
                }
            }

            if ($isBorder) {
                # Upper/left edges get warm toasted-crust trim; bottom/right edges get deeper crust shadow
                $topOpen = ($y -eq 0) -or ($tpl.GetPixel($x, $y - 1).A -le 10)
                $leftOpen = ($x -eq 0) -or ($tpl.GetPixel($x - 1, $y).A -le 10)
                if ($topOpen -or $leftOpen) {
                    $out.SetPixel($x, $y, $C_TRIM)
                } else {
                    $out.SetPixel($x, $y, $C_EDGE)
                }
            } else {
                # Calm Mojang Jappa base fill (no noisy static)
                $out.SetPixel($x, $y, $C_BASE)
            }
        }
    }

    # Helper to stamp a clean 2x2 or 1x1 Swiss-cheese crater with bright bottom-right rim highlight
    $stampCrater = {
        param([int]$cx, [int]$cy, [int]$size)
        $coords = New-Object 'System.Collections.Generic.List[object[]]'
        if ($size -eq 2) {
            $coords.Add(@($cx, $cy, $C_PIT))
            $coords.Add(@(($cx + 1), $cy, $C_HOLE))
            $coords.Add(@($cx, ($cy + 1), $C_HOLE))
            $coords.Add(@(($cx + 1), ($cy + 1), $C_SHAD))
            $coords.Add(@(($cx + 2), ($cy + 1), $C_LITE))
            $coords.Add(@(($cx + 1), ($cy + 2), $C_LITE))
        } else {
            $coords.Add(@($cx, $cy, $C_HOLE))
            $coords.Add(@(($cx + 1), $cy, $C_LITE))
            $coords.Add(@($cx, ($cy + 1), $C_LITE))
        }
        foreach ($pt in $coords) {
            $px = [int]$pt[0]; $py = [int]$pt[1]
            if ($px -ge 0 -and $px -lt 64 -and $py -ge 0 -and $py -lt 32 -and $tpl.GetPixel($px, $py).A -gt 10) {
                $out.SetPixel($px, $py, $pt[2])
            }
        }
    }

    $setPx = {
        param([int]$px, [int]$py, [System.Drawing.Color]$col)
        if ($px -ge 0 -and $px -lt 64 -and $py -ge 0 -and $py -lt 32 -and $tpl.GetPixel($px, $py).A -gt 10) {
            $out.SetPixel($px, $py, $col)
        }
    }

    & $detailPainter $out $tpl $stampCrater $setPx

    $out.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $tpl.Dispose()
    return $out
}

$bloomHumanoid = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\entity\equipment\humanoid\bloom_steel.png"
$bloomLeggings = Join-Path $repoRoot "src\main\resources\assets\tomyen\textures\entity\equipment\humanoid_leggings\bloom_steel.png"
$cheeseHumanoidPath = Join-Path $humanoidOutDir "moon_cheese.png"
$cheeseLeggingsPath = Join-Path $leggingsOutDir "moon_cheese.png"

# Paint Humanoid Layer 1 (Helmet, Chestplate, Shoulder Pauldrons, Boots)
$humanoidBmp = Paint-ArmorSheet $bloomHumanoid $cheeseHumanoidPath {
    param($out, $tpl, $crater, $px)

    # --- HELMET TOP (x=8..15, y=0..7): bright golden cheese crown with 2 signature craters ---
    for ($y = 1; $y -le 6; $y++) {
        for ($x = 9; $x -le 14; $x++) {
            & $px $x $y $(if ($y -le 2 -or $x -le 10) { $C_LITE } else { $C_BASE })
        }
    }
    & $px 9 1 $C_SPEC; & $px 10 1 $C_SPEC
    & $crater 10 2 2
    & $crater 13 5 1

    # --- HELMET FRONT/SIDES/BACK (x=0..31, y=8..14) ---
    # Bright top brow bevel along y=9
    for ($x = 1; $x -le 30; $x++) { & $px $x 9 $C_LITE }
    # Helmet right side (x=0..7)
    & $crater 2 10 1
    & $crater 5 10 1
    # Helmet front brow (x=8..15) + nose guard (x=11..12, y=11..12)
    & $crater 9 9 1
    & $crater 13 9 1
    & $px 11 11 $C_TRIM; & $px 12 11 $C_TRIM
    & $px 11 12 $C_EDGE; & $px 12 12 $C_EDGE
    # Helmet left side (x=16..23)
    & $crater 18 10 1
    & $crater 21 10 1
    # Helmet back (x=24..31)
    & $crater 26 10 2
    & $crater 29 11 1

    # --- CHESTPLATE (x=16..39, y=20..30) ---
    # Front chestplate (x=20..27, y=20..30): bright upper chest, sculpted craters, crust belt hem
    for ($y = 21; $y -le 28; $y++) {
        for ($x = 20; $x -le 27; $x++) {
            $col = if ($y -le 23) { $C_LITE } elseif ($y -le 26) { $C_BASE } else { $C_MID }
            & $px $x $y $col
        }
    }
    # Specular sheen across collarbone
    & $px 21 21 $C_SPEC; & $px 22 21 $C_SPEC; & $px 25 21 $C_SPEC; & $px 26 21 $C_SPEC
    # Signature front Swiss-cheese craters
    & $crater 21 23 2
    & $crater 25 22 1
    & $crater 24 26 2
    # Warm toasted-crust chest hem / waist trim
    for ($x = 20; $x -le 27; $x++) { & $px $x 28 $C_TRIM }
    for ($x = 21; $x -le 26; $x++) { & $px $x 29 $C_EDGE }
    for ($x = 22; $x -le 25; $x++) { & $px $x 30 $C_DARK }

    # Back chestplate (x=32..39, y=20..30)
    for ($y = 21; $y -le 27; $y++) {
        for ($x = 32; $x -le 39; $x++) {
            & $px $x $y $(if ($y -le 23) { $C_BASE } else { $C_MID })
        }
    }
    & $crater 33 22 2
    & $crater 37 25 1
    for ($x = 32; $x -le 39; $x++) { & $px $x 28 $C_TRIM; & $px $x 29 $C_EDGE }

    # Side ribs (x=16..19 and x=28..31) smooth vertical Jappa shading
    for ($y = 21; $y -le 27; $y++) {
        $col = if ($y -le 22) { $C_LITE } elseif ($y -le 25) { $C_BASE } else { $C_MID }
        for ($x = 17; $x -le 19; $x++) { & $px $x $y $col }
        for ($x = 28; $x -le 31; $x++) { & $px $x $y $col }
    }
    for ($x = 16; $x -le 19; $x++) { & $px $x 28 $C_EDGE }
    for ($x = 28; $x -le 31; $x++) { & $px $x 28 $C_EDGE }
    & $crater 17 23 1
    & $crater 29 24 1

    # --- SHOULDER PAULDRONS (x=40..55, y=20..24 + top x=44..47, y=16..19) ---
    for ($y = 17; $y -le 18; $y++) {
        for ($x = 45; $x -le 46; $x++) { & $px $x $y $C_SPEC }
    }
    for ($y = 21; $y -le 23; $y++) {
        for ($x = 41; $x -le 54; $x++) {
            & $px $x $y $(if ($y -eq 21) { $C_LITE } elseif ($y -eq 22) { $C_BASE } else { $C_MID })
        }
    }
    & $crater 42 21 1
    & $crater 46 22 1
    & $crater 50 21 1
    & $crater 53 22 1
    # Crust trim along bottom lip of shoulder pauldrons
    for ($x = 40; $x -le 55; $x++) { & $px $x 24 $C_EDGE }

    # --- BOOTS (x=0..15, y=26..31 + sole x=8..11, y=16..19) ---
    # Boot cuff highlight at y=26..27
    for ($x = 0; $x -le 15; $x++) {
        & $px $x 26 $C_TRIM
        & $px $x 27 $C_LITE
        & $px $x 28 $C_BASE
        & $px $x 29 $C_MID
        & $px $x 30 $C_TRIM
        & $px $x 31 $C_EDGE
    }
    # Boot front highlight + subtle craters
    & $px 5 27 $C_SPEC; & $px 6 27 $C_SPEC
    & $crater 1 28 1
    & $crater 5 28 1
    & $crater 10 28 1
    & $crater 13 28 1
    # Boot sole (x=8..11, y=16..19) toasted crust
    for ($y = 16; $y -le 19; $y++) {
        for ($x = 8; $x -le 11; $x++) { & $px $x $y $C_EDGE }
    }
    & $px 9 17 $C_TRIM; & $px 10 17 $C_TRIM; & $px 9 18 $C_TRIM; & $px 10 18 $C_TRIM
}

# Paint Humanoid Leggings Layer 2 (Waist belt + Greaves + Knee pads)
$leggingsBmp = Paint-ArmorSheet $bloomLeggings $cheeseLeggingsPath {
    param($out, $tpl, $crater, $px)

    # --- WAIST BELT / HIP PLATE (x=16..39, y=27..31) ---
    for ($x = 16; $x -le 39; $x++) {
        & $px $x 27 $C_TRIM
        & $px $x 28 $C_BASE
        & $px $x 29 $C_MID
        & $px $x 30 $C_TRIM
        & $px $x 31 $C_EDGE
    }
    # Golden crust belt buckle on front center (x=23..24, y=27..29)
    & $px 23 27 $C_SPEC; & $px 24 27 $C_SPEC
    & $px 23 28 $C_LITE; & $px 24 28 $C_LITE
    & $px 23 29 $C_TRIM; & $px 24 29 $C_TRIM
    & $crater 20 28 1
    & $crater 34 28 1

    # --- LEG GREAVES (x=0..15, y=20..28) ---
    for ($y = 20; $y -le 28; $y++) {
        for ($x = 0; $x -le 15; $x++) {
            $col = if ($y -le 21) { $C_LITE } elseif ($y -le 25) { $C_BASE } elseif ($y -le 27) { $C_MID } else { $C_TRIM }
            & $px $x $y $col
        }
    }
    # Knee pad plates on front face (x=4..7, y=24..26) matching concept art!
    & $px 4 24 $C_TRIM; & $px 5 24 $C_SPEC; & $px 6 24 $C_LITE; & $px 7 24 $C_TRIM
    & $px 4 25 $C_TRIM; & $px 5 25 $C_LITE; & $px 6 25 $C_BASE; & $px 7 25 $C_TRIM
    & $px 4 26 $C_EDGE; & $px 5 26 $C_TRIM; & $px 6 26 $C_TRIM; & $px 7 26 $C_EDGE
    # Cheese craters on thighs & sides
    & $crater 1 22 1
    & $crater 5 21 1
    & $crater 9 23 1
    & $crater 13 21 1
    & $crater 12 25 1
    # Bottom cuff trim
    for ($x = 0; $x -le 15; $x++) { & $px $x 28 $C_EDGE }
}

# Render upscaled Armor Preview Sheet (8x scale)
$aScale = 8
$aSheet = [System.Drawing.Bitmap]::new(64 * $aScale + 32, 64 * $aScale + 88, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$ag = [System.Drawing.Graphics]::FromImage($aSheet)
$ag.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
$ag.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
$ag.Clear((HexColor "#19202B"))
$af = [System.Drawing.Font]::new("Consolas", 12, [System.Drawing.FontStyle]::Bold)
$ab = [System.Drawing.SolidBrush]::new((HexColor "#FFE66B"))
$ag.DrawString("HUMANOID LAYER 1 (helmet / chestplate / boots) - 64x32 @ 8x", $af, $ab, 16, 10)
$ag.DrawImage($humanoidBmp, 16, 36, 64 * $aScale, 32 * $aScale)
$ag.DrawString("HUMANOID LEGGINGS LAYER 2 (waist / greaves) - 64x32 @ 8x", $af, $ab, 16, 32 * $aScale + 48)
$ag.DrawImage($leggingsBmp, 16, 32 * $aScale + 74, 64 * $aScale, 32 * $aScale)
$armorSheetPath = Join-Path $scratchDir "moon_cheese_armor_sheet.png"
$aSheet.Save($armorSheetPath, [System.Drawing.Imaging.ImageFormat]::Png)
$ag.Dispose(); $aSheet.Dispose()
$humanoidBmp.Dispose(); $leggingsBmp.Dispose()
Write-Host "Saved armor contact sheet: $armorSheetPath"
