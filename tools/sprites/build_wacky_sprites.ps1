# ==============================================================================
# Build crisp 16x16 Jappa-style item sprites for Microwave & Fax Machine:
#   - cursed_fish.png (matching Panel 3 Top-Right: warped neon purple & lime-green
#     three-eyed microwaved fish with charred fins & toxic steam pixels)
#   - fax_number_slip.png (retro thermal paper fax number slip)
# ==============================================================================
$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$RootDir = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
$ItemTexDir = Join-Path $RootDir "src\main\resources\assets\tomyen\textures\item"
New-Item -ItemType Directory -Force -Path $ItemTexDir | Out-Null

function HexCol([string]$hex, [int]$a = 255) {
    $h = $hex.TrimStart('#')
    return [System.Drawing.Color]::FromArgb($a,
        [Convert]::ToInt32($h.Substring(0,2), 16),
        [Convert]::ToInt32($h.Substring(2,2), 16),
        [Convert]::ToInt32($h.Substring(4,2), 16))
}

function Save-SpriteFromGrid([string[]]$grid, [hashtable]$pal, [string]$outPath) {
    $bmp = New-Object System.Drawing.Bitmap(16, 16, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    for ($y = 0; $y -lt 16; $y++) {
        $row = $grid[$y]
        for ($x = 0; $x -lt 16; $x++) {
            $ch = [string]$row[$x]
            if ($ch -eq '.' -or -not $pal.ContainsKey($ch)) {
                $bmp.SetPixel($x, $y, [System.Drawing.Color]::FromArgb(0, 0, 0, 0))
            } else {
                $bmp.SetPixel($x, $y, $pal[$ch])
            }
        }
    }
    $bmp.Save($outPath, [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp.Dispose()
    Write-Host "Wrote 16x16 sprite: $outPath" -ForegroundColor Cyan
}

# 1. CURSED FISH (16x16) — matching Panel 3 Top-Right!
# Diagonal silhouette (head bottom-left, tail top-right), neon purple scales,
# radioactive lime-green belly, 3 glowing magenta/white eyes, charred amber fins,
# and rising toxic green/purple steam pixels at top-left!
$cursedPal = @{
    'k' = HexCol "#1d0c29"       # deep purple-black outline
    'd' = HexCol "#4f1c73"       # dark mutated purple
    'p' = HexCol "#8c2dc9"       # vibrant neon purple
    'm' = HexCol "#c95eff"       # bright magenta-purple highlight
    'w' = HexCol "#ffffff"       # glowing eye center highlight
    'e' = HexCol "#f299ff"       # glowing eye iris
    '1' = HexCol "#296b1f"       # dark toxic green
    'g' = HexCol "#5cd629"       # neon lime green
    'l' = HexCol "#b5ff47"       # bright radioactive lime belly
    'c' = HexCol "#301911"       # charred fin outline
    'f' = HexCol "#69381d"       # charred amber-brown fin
    'a' = HexCol "#9c5c2e"       # warm toasted fin highlight
    's' = HexCol "#7aff52" 145   # translucent toxic lime steam
    'v' = HexCol "#b85cff" 135   # translucent purple fume
}

$cursedGrid = @(
    "....s.......c...",
    "...v.......cac..",
    "..s.......cfac..",
    "...v..ccf.cfkc..",
    "..s..cfaaccpk...",
    "....ckpppmkpkc..",
    "...kppdpmpkpfc..",
    "..kpdwewppmffk..",
    ".kpmdpdpeppkcc..",
    "kpdmppewdpgk....",
    "kewpmmpeglpk....",
    "kpplgpmglgk.....",
    ".k11lggl1kcf....",
    "..kggll1kcfac...",
    "...kk11kkcck....",
    "................"
)

Save-SpriteFromGrid $cursedGrid $cursedPal (Join-Path $ItemTexDir "cursed_fish.png")

# 2. FAX NUMBER SLIP (16x16) — crisp retro thermal fax slip with green 555 header & text lines!
$slipPal = @{
    'k' = HexCol "#3e3c36"       # warm dark paper outline
    's' = HexCol "#9e9a8e"       # paper shadow / fold
    'p' = HexCol "#d6d2c5"       # warm cream thermal paper
    'w' = HexCol "#f5f3eb"       # bright paper highlight
    '1' = HexCol "#2c7a3b"       # dark fax green header
    'g' = HexCol "#59c462"       # bright fax green strip
    't' = HexCol "#525763"       # printed dark text
    'm' = HexCol "#858a96"       # printed light text
}

$slipGrid = @(
    "................",
    "....kkkkkkkkk...",
    "...kwwwwwwwwsk..",
    "...kwggggggwsk..",
    "...kw11gg11wpk..",
    "...kwwwwwwwwpk..",
    "...kwttwtttwpk..",
    "...kwwwwwwwwpk..",
    "...kwmmwmmmwpk..",
    "...kwttttttwpk..",
    "...kwwwwwwwwpk..",
    "...kwmmmwmmwpk..",
    "...kwpppppwwpk..",
    "..kwpsssssswpk..",
    "..kkkkkkkkkkk...",
    "................"
)

Save-SpriteFromGrid $slipGrid $slipPal (Join-Path $ItemTexDir "fax_number_slip.png")
Write-Host "ALL WACKY SPRITES GENERATED!" -ForegroundColor Green
