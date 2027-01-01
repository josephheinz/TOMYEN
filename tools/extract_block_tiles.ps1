param(
    [Parameter(Mandatory=$true)][string]$SheetPath,
    [Parameter(Mandatory=$true)][string]$OutDir,
    [Parameter(Mandatory=$true)][string[]]$Names,
    [int]$Cols = 4,
    [int]$Rows = 3,
    [string]$CompareAgainst = "",
    [string]$ComparisonOut = "",
    [int]$MaxColors = 10
)

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing
New-Item -ItemType Directory -Force -Path $OutDir | Out-Null

$cs = @"
using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;

public class JappaBlockTileExtractor {
    static bool IsMagenta(Color c) {
        return (c.R > 165 && c.B > 165 && c.G < 115 && (c.R - c.G) > 65 && (c.B - c.G) > 65);
    }

    public static Bitmap ExtractTile16(Bitmap sheet, int cx0, int cy0, int cx1, int cy1, int maxColors) {
        // Find tight non-magenta square bounding box inside this cell
        int minX = cx1, maxX = cx0, minY = cy1, maxY = cy0;
        for (int y = cy0; y < cy1; y++) {
            for (int x = cx0; x < cx1; x++) {
                Color c = sheet.GetPixel(x, y);
                if (!IsMagenta(c)) {
                    if (x < minX) minX = x; if (x > maxX) maxX = x;
                    if (y < minY) minY = y; if (y > maxY) maxY = y;
                }
            }
        }
        if (maxX <= minX + 4 || maxY <= minY + 4) {
            minX = cx0; maxX = cx1 - 1; minY = cy0; maxY = cy1 - 1;
        }
        // Inset by 2% on each side to skip any JPEG magenta fringe along tile edge!
        int insetX = Math.Max(2, (int)Math.Round((maxX - minX) * 0.025));
        int insetY = Math.Max(2, (int)Math.Round((maxY - minY) * 0.025));
        int x0 = minX + insetX, x1 = maxX - insetX;
        int y0 = minY + insetY, y1 = maxY - insetY;
        double bw = Math.Max(1.0, (x1 - x0 + 1));
        double bh = Math.Max(1.0, (y1 - y0 + 1));

        // Center-core macro-pixel sampling onto exact 16x16 (opaque block tile!)
        int[,] rArr = new int[16, 16];
        int[,] gArr = new int[16, 16];
        int[,] bArr = new int[16, 16];
        var samples = new List<double[]>();

        for (int ty = 0; ty < 16; ty++) {
            for (int tx = 0; tx < 16; tx++) {
                double sx0 = x0 + (tx + 0.25) * bw / 16.0;
                double sx1 = x0 + (tx + 0.75) * bw / 16.0;
                double sy0 = y0 + (ty + 0.25) * bh / 16.0;
                double sy1 = y0 + (ty + 0.75) * bh / 16.0;
                int ix0 = Math.Max(x0, (int)Math.Floor(sx0));
                int ix1 = Math.Min(x1, (int)Math.Ceiling(sx1));
                int iy0 = Math.Max(y0, (int)Math.Floor(sy0));
                int iy1 = Math.Min(y1, (int)Math.Ceiling(sy1));

                double sr = 0, sg = 0, sb = 0; int cnt = 0;
                for (int py = iy0; py <= iy1; py++) {
                    for (int px = ix0; px <= ix1; px++) {
                        Color c = sheet.GetPixel(px, py);
                        if (IsMagenta(c)) continue;
                        sr += c.R; sg += c.G; sb += c.B; cnt++;
                    }
                }
                if (cnt == 0) {
                    Color c = sheet.GetPixel((ix0 + ix1)/2, (iy0 + iy1)/2);
                    sr = c.R; sg = c.G; sb = c.B; cnt = 1;
                }
                int r = Math.Max(0, Math.Min(255, (int)Math.Round(sr / cnt)));
                int g = Math.Max(0, Math.Min(255, (int)Math.Round(sg / cnt)));
                int b = Math.Max(0, Math.Min(255, (int)Math.Round(sb / cnt)));
                rArr[tx, ty] = r; gArr[tx, ty] = g; bArr[tx, ty] = b;
                samples.Add(new double[] { r, g, b });
            }
        }

        // Extremum-preserving k-means palette quantization (keeps tile crisp & calm Mojang Jappa!)
        int k = Math.Min(maxColors, samples.Count);
        var centroids = new List<double[]>();
        // Seed darkest & brightest
        double minL = 1e9, maxL = -1e9;
        double[] cDark = samples[0], cBright = samples[0];
        foreach (var s in samples) {
            double l = 0.299*s[0] + 0.587*s[1] + 0.114*s[2];
            if (l < minL) { minL = l; cDark = s; }
            if (l > maxL) { maxL = l; cBright = s; }
        }
        centroids.Add(new double[]{ cDark[0], cDark[1], cDark[2] });
        centroids.Add(new double[]{ cBright[0], cBright[1], cBright[2] });
        while (centroids.Count < k) {
            double bestD = -1; double[] bestS = samples[0];
            foreach (var s in samples) {
                double md = 1e18;
                foreach (var c in centroids) {
                    double d = (s[0]-c[0])*(s[0]-c[0]) + (s[1]-c[1])*(s[1]-c[1]) + (s[2]-c[2])*(s[2]-c[2]);
                    if (d < md) md = d;
                }
                if (md > bestD) { bestD = md; bestS = s; }
            }
            centroids.Add(new double[]{ bestS[0], bestS[1], bestS[2] });
        }
        for (int it = 0; it < 12; it++) {
            double[,] sum = new double[k, 3]; int[] cnt = new int[k];
            foreach (var s in samples) {
                int bi = 0; double bd = 1e18;
                for (int i = 0; i < k; i++) {
                    double d = (s[0]-centroids[i][0])*(s[0]-centroids[i][0]) + (s[1]-centroids[i][1])*(s[1]-centroids[i][1]) + (s[2]-centroids[i][2])*(s[2]-centroids[i][2]);
                    if (d < bd) { bd = d; bi = i; }
                }
                sum[bi,0]+=s[0]; sum[bi,1]+=s[1]; sum[bi,2]+=s[2]; cnt[bi]++;
            }
            // Pin 0 (darkest) & 1 (brightest), update rest
            for (int i = 2; i < k; i++) {
                if (cnt[i] > 0) {
                    centroids[i][0] = sum[i,0]/cnt[i];
                    centroids[i][1] = sum[i,1]/cnt[i];
                    centroids[i][2] = sum[i,2]/cnt[i];
                }
            }
        }

        var dst = new Bitmap(16, 16, PixelFormat.Format32bppArgb);
        for (int ty = 0; ty < 16; ty++) {
            for (int tx = 0; tx < 16; tx++) {
                int r = rArr[tx, ty], g = gArr[tx, ty], b = bArr[tx, ty];
                int bi = 0; double bd = 1e18;
                for (int i = 0; i < k; i++) {
                    double d = (r-centroids[i][0])*(r-centroids[i][0]) + (g-centroids[i][1])*(g-centroids[i][1]) + (b-centroids[i][2])*(b-centroids[i][2]);
                    if (d < bd) { bd = d; bi = i; }
                }
                int fr = Math.Max(0, Math.Min(255, (int)Math.Round(centroids[bi][0])));
                int fg = Math.Max(0, Math.Min(255, (int)Math.Round(centroids[bi][1])));
                int fb = Math.Max(0, Math.Min(255, (int)Math.Round(centroids[bi][2])));
                dst.SetPixel(tx, ty, Color.FromArgb(255, fr, fg, fb));
            }
        }
        return dst;
    }
}
"@
if (-not ("JappaBlockTileExtractor" -as [type])) {
    Add-Type -TypeDefinition $cs -ReferencedAssemblies System.Drawing
}

$sheet = [System.Drawing.Bitmap]::FromFile($SheetPath)
$cw = $sheet.Width / [double]$Cols
$ch = $sheet.Height / [double]$Rows

$extracted = @()
for ($i = 0; $i -lt $Names.Count; $i++) {
    $col = $i % $Cols
    $row = [int][Math]::Floor($i / $Cols)
    $x0 = [int][Math]::Floor($col * $cw)
    $x1 = [int][Math]::Floor(($col + 1) * $cw)
    $y0 = [int][Math]::Floor($row * $ch)
    $y1 = [int][Math]::Floor(($row + 1) * $ch)
    $tile = [JappaBlockTileExtractor]::ExtractTile16($sheet, $x0, $y0, $x1, $y1, $MaxColors)
    $outFile = Join-Path $OutDir ($Names[$i] + ".png")
    $tile.Save($outFile, [System.Drawing.Imaging.ImageFormat]::Png)
    $extracted += @{ Name=$Names[$i]; Path=$outFile; Bmp=$tile }
}
$sheet.Dispose()

if ($ComparisonOut) {
    $cellW = 196; $cellH = 112; $gCols = 4
    $gRows = [int][Math]::Ceiling($extracted.Count / $gCols)
    $W = 20 + $gCols * $cellW + 20
    $H = 44 + $gRows * $cellH + 16
    $cmp = New-Object System.Drawing.Bitmap($W, $H, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
    $g = [System.Drawing.Graphics]::FromImage($cmp)
    $g.Clear([System.Drawing.Color]::FromArgb(24,27,34))
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
    $fT = New-Object System.Drawing.Font("Segoe UI", 12, [System.Drawing.FontStyle]::Bold)
    $fL = New-Object System.Drawing.Font("Segoe UI", 8, [System.Drawing.FontStyle]::Bold)
    $brW = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
    $g.DrawString("Block Tile Upgrade: Before (Left) vs After (Right)", $fT, $brW, 20, 12)
    for ($i = 0; $i -lt $extracted.Count; $i++) {
        $e = $extracted[$i]
        $col = $i % $gCols; $row = [int][Math]::Floor($i / $gCols)
        $x = 20 + $col * $cellW; $y = 44 + $row * $cellH
        if ($CompareAgainst) {
            $oldP = Join-Path $CompareAgainst ($e.Name + ".png")
            if (Test-Path $oldP) {
                $ob = [System.Drawing.Bitmap]::FromFile($oldP)
                $g.DrawImage($ob, (New-Object System.Drawing.Rectangle($x, $y, 80, 80)))
                $ob.Dispose()
            }
        }
        $g.DrawImage($e.Bmp, (New-Object System.Drawing.Rectangle(($x + 88), $y, 80, 80)))
        $g.DrawString($e.Name, $fL, $brW, $x, ($y + 84))
    }
    $cmp.Save($ComparisonOut, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $cmp.Dispose()
    Write-Host "Saved comparison $ComparisonOut"
}
foreach ($e in $extracted) { $e.Bmp.Dispose() }
Write-Host "Extracted $($extracted.Count) 16x16 block tiles into $OutDir"
