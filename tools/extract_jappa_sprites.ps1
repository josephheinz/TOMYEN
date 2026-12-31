param(
    [Parameter(Mandatory=$true)][string]$SheetPath,
    [Parameter(Mandatory=$true)][string]$OutDir,
    [Parameter(Mandatory=$true)][string[]]$Names,
    [int]$Cols = 4,
    [int]$Rows = 4,
    [int]$MaxColors = 10,
    [int]$MergeThresholdSq = 1400,
    [string]$CompareAgainst = "",
    [string]$ComparisonOut = "",
    [string]$VanillaJar = ""
)

Add-Type -AssemblyName System.Drawing
Add-Type -AssemblyName System.IO.Compression.FileSystem

$code = @"
using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;

public static class JappaSpriteExtractor {
    static bool IsMagenta(Color c) {
        int r = c.R, g = c.G, b = c.B;
        // Strict neon chroma-key #FF00FF only — protects interior violet, lavender, plum, rose, and coral pixels!
        if (r > 190 && b > 190 && g < 90 && Math.Abs(r - b) < 55) return true;
        if (r > 165 && b > 165 && g < 65 && (r + b) - 2 * g > 240 && Math.Abs(r - b) < 45) return true;
        return false;
    }

    static Color Despill(Color c) {
        int r = c.R, g = c.G, b = c.B;
        int minRB = Math.Min(r, b);
        if (minRB > g + 16 && Math.Abs(r - b) < 55) {
            int drop = (int)((minRB - g) * 0.80);
            r = Math.Max(0, r - drop);
            b = Math.Max(0, b - drop);
        }
        return Color.FromArgb(255, r, g, b);
    }

    static int DistSq(Color a, Color b) {
        int dr = a.R - b.R, dg = a.G - b.G, db = a.B - b.B;
        return 2 * dr * dr + 4 * dg * dg + 3 * db * db;
    }

    static int Lum(Color c) {
        return (299 * c.R + 587 * c.G + 114 * c.B) / 1000;
    }

    // Extremum-preserving Jappa palette quantizer: pins brightest highlight & darkest outline
    // so Mojang-grade luminance contrast is preserved while JPEG static is completely removed.
    static void QuantizeJappa(Bitmap bmp, int maxColors, int mergeThresholdSq) {
        var pixels = new List<Color>();
        for (int y = 0; y < 16; y++)
            for (int x = 0; x < 16; x++) {
                Color c = bmp.GetPixel(x, y);
                if (c.A > 0) pixels.Add(c);
            }
        if (pixels.Count == 0) return;

        Color brightest = pixels[0], darkest = pixels[0];
        foreach (var c in pixels) {
            if (Lum(c) > Lum(brightest)) brightest = c;
            if (Lum(c) < Lum(darkest)) darkest = c;
        }
        var palette = new List<Color>();
        palette.Add(darkest);
        if (DistSq(brightest, darkest) >= mergeThresholdSq) palette.Add(brightest);
        int pinnedCount = palette.Count;

        var buckets = new Dictionary<int, List<Color>>();
        foreach (var c in pixels) {
            int key = ((c.R / 16) << 10) | ((c.G / 16) << 5) | (c.B / 16);
            if (!buckets.ContainsKey(key)) buckets[key] = new List<Color>();
            buckets[key].Add(c);
        }
        var bucketList = new List<KeyValuePair<int, List<Color>>>(buckets);
        bucketList.Sort((a, b) => b.Value.Count.CompareTo(a.Value.Count));

        foreach (var kv in bucketList) {
            int sr = 0, sg = 0, sb = 0;
            foreach (var c in kv.Value) { sr += c.R; sg += c.G; sb += c.B; }
            Color avg = Color.FromArgb(255, sr / kv.Value.Count, sg / kv.Value.Count, sb / kv.Value.Count);
            bool tooClose = false;
            foreach (var p in palette) {
                if (DistSq(avg, p) < mergeThresholdSq) { tooClose = true; break; }
            }
            if (!tooClose) {
                palette.Add(avg);
                if (palette.Count >= maxColors) break;
            }
        }
        foreach (var c in pixels) {
            int minD = int.MaxValue;
            foreach (var p in palette) minD = Math.Min(minD, DistSq(c, p));
            if (minD > mergeThresholdSq * 4 && palette.Count < maxColors + 2) {
                palette.Add(c);
            }
        }

        for (int iter = 0; iter < 4; iter++) {
            int k = palette.Count;
            int[] sr = new int[k], sg = new int[k], sb = new int[k], cnt = new int[k];
            foreach (var c in pixels) {
                int best = 0, bestD = int.MaxValue;
                for (int i = 0; i < k; i++) {
                    int d = DistSq(c, palette[i]);
                    if (d < bestD) { bestD = d; best = i; }
                }
                sr[best] += c.R; sg[best] += c.G; sb[best] += c.B; cnt[best]++;
            }
            for (int i = pinnedCount; i < k; i++) {
                if (cnt[i] > 0) palette[i] = Color.FromArgb(255, sr[i] / cnt[i], sg[i] / cnt[i], sb[i] / cnt[i]);
            }
        }

        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                Color c = bmp.GetPixel(x, y);
                if (c.A == 0) continue;
                int best = 0, bestD = int.MaxValue;
                for (int i = 0; i < palette.Count; i++) {
                    int d = DistSq(c, palette[i]);
                    if (d < bestD) { bestD = d; best = i; }
                }
                bmp.SetPixel(x, y, palette[best]);
            }
        }
    }

    public static Bitmap Extract16(Bitmap src, int rx, int ry, int rw, int rh, int maxColors, int mergeThresholdSq) {
        bool[,] bg = new bool[rw, rh];
        var q = new Queue<int>();
        Action<int, int> trySeed = (x, y) => {
            if (x < 0 || y < 0 || x >= rw || y >= rh || bg[x, y]) return;
            if (IsMagenta(src.GetPixel(rx + x, ry + y))) {
                bg[x, y] = true;
                q.Enqueue(y * rw + x);
            }
        };
        for (int x = 0; x < rw; x++) { trySeed(x, 0); trySeed(x, rh - 1); }
        for (int y = 0; y < rh; y++) { trySeed(0, y); trySeed(rw - 1, y); }
        int[] dx = {1, -1, 0, 0};
        int[] dy = {0, 0, 1, -1};
        while (q.Count > 0) {
            int v = q.Dequeue();
            int x = v % rw, y = v / rw;
            for (int d = 0; d < 4; d++) {
                int nx = x + dx[d], ny = y + dy[d];
                if (nx < 0 || ny < 0 || nx >= rw || ny >= rh || bg[nx, ny]) continue;
                if (IsMagenta(src.GetPixel(rx + nx, ry + ny))) {
                    bg[nx, ny] = true;
                    q.Enqueue(ny * rw + nx);
                }
            }
        }
        // Only key out enclosed holes that are unmistakable neon chroma-key #FF00FF (e.g. ring/handle cutouts)
        for (int y = 0; y < rh; y++)
            for (int x = 0; x < rw; x++) {
                if (bg[x, y]) continue;
                Color ic = src.GetPixel(rx + x, ry + y);
                if (ic.R > 215 && ic.B > 215 && ic.G < 60 && Math.Abs(ic.R - ic.B) < 35) bg[x, y] = true;
            }

        for (int pass = 0; pass < 2; pass++) {
            bool[,] bg2 = (bool[,])bg.Clone();
            for (int y = 1; y < rh - 1; y++) {
                for (int x = 1; x < rw - 1; x++) {
                    if (bg[x, y]) continue;
                    if (bg[x-1,y] || bg[x+1,y] || bg[x,y-1] || bg[x,y+1]) {
                        Color c = src.GetPixel(rx + x, ry + y);
                        if (c.R > 145 && c.B > 145 && c.G < 95 && (c.R + c.B) - 2 * c.G > 145 && Math.Abs(c.R - c.B) < 45)
                            bg2[x, y] = true;
                    }
                }
            }
            bg = bg2;
        }

        int minX = rw, minY = rh, maxX = -1, maxY = -1;
        for (int y = 0; y < rh; y++)
            for (int x = 0; x < rw; x++)
                if (!bg[x, y]) {
                    if (x < minX) minX = x; if (x > maxX) maxX = x;
                    if (y < minY) minY = y; if (y > maxY) maxY = y;
                }

        var dst = new Bitmap(16, 16, PixelFormat.Format32bppArgb);
        if (maxX < minX || maxY < minY) return dst;

        int fw = maxX - minX + 1, fh = maxY - minY + 1;
        int maxDim = Math.Max(fw, fh);
        int outW = Math.Max(1, (int)Math.Round((double)fw / maxDim * 16));
        int outH = Math.Max(1, (int)Math.Round((double)fh / maxDim * 16));
        int offX = (16 - outW) / 2, offY = (16 - outH) / 2;

        for (int py = 0; py < outH; py++) {
            for (int px = 0; px < outW; px++) {
                double sx0 = minX + (px + 0.30) * fw / outW, sx1 = minX + (px + 0.70) * fw / outW;
                double sy0 = minY + (py + 0.30) * fh / outH, sy1 = minY + (py + 0.70) * fh / outH;
                int ix0 = Math.Max(minX, (int)Math.Floor(sx0)), ix1 = Math.Min(maxX, (int)Math.Ceiling(sx1));
                int iy0 = Math.Max(minY, (int)Math.Floor(sy0)), iy1 = Math.Min(maxY, (int)Math.Ceiling(sy1));

                int total = 0, fg = 0;
                var rs = new List<int>(); var gs = new List<int>(); var bs = new List<int>();
                for (int y = iy0; y <= iy1; y++) {
                    for (int x = ix0; x <= ix1; x++) {
                        total++;
                        if (!bg[x, y]) {
                            Color c = src.GetPixel(rx + x, ry + y);
                            if (c.R > 195 && c.B > 195 && c.G < 75 && Math.Abs(c.R - c.B) < 45) continue;
                            fg++; rs.Add(c.R); gs.Add(c.G); bs.Add(c.B);
                        }
                    }
                }
                if (total > 0 && fg * 100 >= total * 45 && rs.Count > 0) {
                    rs.Sort(); gs.Sort(); bs.Sort();
                    int mid = rs.Count / 2;
                    dst.SetPixel(offX + px, offY + py, Color.FromArgb(255, rs[mid], gs[mid], bs[mid]));
                }
            }
        }

        var clean = (Bitmap)dst.Clone();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                Color c = dst.GetPixel(x, y);
                if (c.A == 0) continue;
                bool edge = (x == 0 || y == 0 || x == 15 || y == 15)
                    || dst.GetPixel(x-1,y).A == 0 || dst.GetPixel(x+1,y).A == 0
                    || dst.GetPixel(x,y-1).A == 0 || dst.GetPixel(x,y+1).A == 0;
                if (edge) clean.SetPixel(x, y, Despill(c));
            }
        }
        dst.Dispose();

        QuantizeJappa(clean, maxColors, mergeThresholdSq);
        return clean;
    }
}
"@
Add-Type -TypeDefinition $code -ReferencedAssemblies System.Drawing

New-Item -ItemType Directory -Path $OutDir -Force | Out-Null
$sheet = [System.Drawing.Bitmap]::FromFile($SheetPath)
$cw = [int]($sheet.Width / $Cols)
$ch = [int]($sheet.Height / $Rows)
$count = [Math]::Min($Names.Count, $Cols * $Rows)

for ($i = 0; $i -lt $count; $i++) {
    $col = $i % $Cols
    $row = [int][Math]::Floor($i / $Cols)
    $bmp16 = [JappaSpriteExtractor]::Extract16($sheet, $col * $cw, $row * $ch, $cw, $ch, $MaxColors, $MergeThresholdSq)
    $bmp16.Save((Join-Path $OutDir ($Names[$i] + ".png")), [System.Drawing.Imaging.ImageFormat]::Png)
    $bmp16.Dispose()
}
$sheet.Dispose()
Write-Host "Extracted $count Jappa 16x16 PNGs into $OutDir"

if ($ComparisonOut -ne "") {
    $scale = 5; $cell = 16 * $scale; $pad = 12; $pairGap = 6; $labelH = 18
    $hasBefore = ($CompareAgainst -ne "" -and (Test-Path $CompareAgainst))
    $pairW = if ($hasBefore) { $cell * 2 + $pairGap } else { $cell }
    $w = $Cols * ($pairW + $pad * 2) + $pad
    $h = 34 + $Rows * ($cell + $labelH + $pad) + $pad
    $comp = New-Object System.Drawing.Bitmap($w, $h)
    $g = [System.Drawing.Graphics]::FromImage($comp)
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $g.PixelOffsetMode = [System.Drawing.Drawing2D.PixelOffsetMode]::Half
    $g.Clear([System.Drawing.Color]::FromArgb(26, 28, 34))
    $slotBrush = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(52, 56, 66))
    $titleFont = New-Object System.Drawing.Font("Consolas", 11, [System.Drawing.FontStyle]::Bold)
    $font = New-Object System.Drawing.Font("Consolas", 8)
    $header = if ($hasBefore) { "JAPPA 16x16 SPRITE PASS — BEFORE (LEFT) vs AFTER (RIGHT) @ 5x" } else { "JAPPA 16x16 EXTRACTED SPRITES @ 5x" }
    $g.DrawString($header, $titleFont, [System.Drawing.Brushes]::White, 16, 8)
    for ($i = 0; $i -lt $count; $i++) {
        $c = $i % $Cols; $r = [int][Math]::Floor($i / $Cols)
        $x = $pad + $c * ($pairW + $pad * 2); $y = 34 + $r * ($cell + $labelH + $pad)
        if ($hasBefore) {
            $g.FillRectangle($slotBrush, $x, $y, $cell, $cell)
            $oldP = Join-Path $CompareAgainst ($Names[$i] + ".png")
            if (Test-Path $oldP) {
                $oldImg = [System.Drawing.Image]::FromFile($oldP)
                $g.DrawImage($oldImg, $x, $y, $cell, $cell)
                $oldImg.Dispose()
            }
            $ax = $x + $cell + $pairGap
        } else {
            $ax = $x
        }
        $g.FillRectangle($slotBrush, $ax, $y, $cell, $cell)
        $newImg = [System.Drawing.Image]::FromFile((Join-Path $OutDir ($Names[$i] + ".png")))
        $g.DrawImage($newImg, $ax, $y, $cell, $cell)
        $newImg.Dispose()
        $g.DrawString($Names[$i], $font, [System.Drawing.Brushes]::LightGray, $x, $y + $cell + 2)
    }
    $comp.Save($ComparisonOut, [System.Drawing.Imaging.ImageFormat]::Png)
    $g.Dispose(); $comp.Dispose()
    Write-Host "Saved comparison contact sheet: $ComparisonOut"
}
