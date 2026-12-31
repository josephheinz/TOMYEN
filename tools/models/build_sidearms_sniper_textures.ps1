# ==============================================================================
# TOMYEN 256x256 Mojang Jappa Gun Atlas Builder (Classic Pistols, SMGs & Sniper)
# Upgrades glock, m1911, mac10, mp5, revolver_357, awp from muddy 64x64
# to crisp 256x256 hand-crafted Mojang Jappa / Create-mod atlases while
# preserving 100% UV compatibility across all 246 models, animations & mounts.
#
# Each 4x4 UV unit tile (was 16x16 px) is now a 64x64 px canvas.
# Run:
#   powershell -ExecutionPolicy Bypass -File "C:\Users\unima\github\TOMYEN\tools\models\build_sidearms_sniper_textures.ps1"
# ==============================================================================

$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing
$outDir = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures\item"

$cs = @"
using System;
using System.Drawing;
using System.Drawing.Imaging;
using System.Runtime.InteropServices;

public class JappaGunAtlas {
    public readonly int W = 256;
    public readonly int H = 256;
    public readonly int[] Buf;

    public JappaGunAtlas() {
        Buf = new int[W * H];
    }

    public static int Hex(string h) {
        if (h.StartsWith("#")) h = h.Substring(1);
        int r = Convert.ToInt32(h.Substring(0, 2), 16);
        int g = Convert.ToInt32(h.Substring(2, 2), 16);
        int b = Convert.ToInt32(h.Substring(4, 2), 16);
        return unchecked((int)0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static int Rgb(int r, int g, int b) {
        r = Math.Max(0, Math.Min(255, r));
        g = Math.Max(0, Math.Min(255, g));
        b = Math.Max(0, Math.Min(255, b));
        return unchecked((int)0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static int Lerp(int c0, int c1, double t) {
        t = Math.Max(0.0, Math.Min(1.0, t));
        int r = (int)Math.Round(((c0 >> 16) & 255) * (1 - t) + ((c1 >> 16) & 255) * t);
        int g = (int)Math.Round(((c0 >> 8) & 255) * (1 - t) + ((c1 >> 8) & 255) * t);
        int b = (int)Math.Round((c0 & 255) * (1 - t) + (c1 & 255) * t);
        return Rgb(r, g, b);
    }

    public static int[] Pal(string c0, string c1, string c2, string c3, string c4) {
        return new int[] { Hex(c0), Hex(c1), Hex(c2), Hex(c3), Hex(c4) };
    }

    public static int SamplePal(int[] pal, double v) {
        v = Math.Max(0.0, Math.Min(4.0, v));
        int i = (int)Math.Floor(v);
        if (i >= 4) return pal[4];
        double f = v - i;
        // Snap lightly toward crisp Jappa tonal steps while allowing subtle transitions
        return Lerp(pal[i], pal[i + 1], f < 0.3 ? 0.0 : (f > 0.7 ? 1.0 : 0.5));
    }

    public static double Hash(int x, int y, int s) {
        int n = (x * 374761393 + y * 668265263 + s * 1442695041) & 0x7FFFFFFF;
        n = (n ^ (n >> 13)) * 1274126177;
        n = n ^ (n >> 16);
        return (n & 0xFFFF) / 65535.0;
    }

    public static double Smooth(int x, int y, int s) {
        double c = Hash(x, y, s);
        double l = Hash(x - 1, y, s);
        double r = Hash(x + 1, y, s);
        double u = Hash(x, y - 1, s);
        double d = Hash(x, y + 1, s);
        return c * 0.42 + (l + r + u + d) * 0.145;
    }

    public void Set(int x, int y, int argb) {
        if (x >= 0 && y >= 0 && x < W && y < H) Buf[y * W + x] = argb;
    }

    public void FillRect(int x, int y, int w, int h, int argb) {
        for (int j = y; j < y + h; j++)
            for (int i = x; i < x + w; i++)
                Set(i, j, argb);
    }

    public void FillCircle(double cx, double cy, double r, int argb) {
        int x0 = (int)Math.Floor(cx - r - 1), x1 = (int)Math.Ceiling(cx + r + 1);
        int y0 = (int)Math.Floor(cy - r - 1), y1 = (int)Math.Ceiling(cy + r + 1);
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) {
                double dx = x + 0.5 - cx, dy = y + 0.5 - cy;
                if (dx * dx + dy * dy <= r * r) Set(x, y, argb);
            }
    }

    public void FillRing(double cx, double cy, double rIn, double rOut, int argb) {
        int x0 = (int)Math.Floor(cx - rOut - 1), x1 = (int)Math.Ceiling(cx + rOut + 1);
        int y0 = (int)Math.Floor(cy - rOut - 1), y1 = (int)Math.Ceiling(cy + rOut + 1);
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) {
                double dx = x + 0.5 - cx, dy = y + 0.5 - cy;
                double d2 = dx * dx + dy * dy;
                if (d2 >= rIn * rIn && d2 <= rOut * rOut) Set(x, y, argb);
            }
    }

    public void FillOval(double cx, double cy, double rx, double ry, int argb) {
        int x0 = (int)Math.Floor(cx - rx - 1), x1 = (int)Math.Ceiling(cx + rx + 1);
        int y0 = (int)Math.Floor(cy - ry - 1), y1 = (int)Math.Ceiling(cy + ry + 1);
        for (int y = y0; y <= y1; y++)
            for (int x = x0; x <= x1; x++) {
                double nx = (x + 0.5 - cx) / rx, ny = (y + 0.5 - cy) / ry;
                if (nx * nx + ny * ny <= 1.0) Set(x, y, argb);
            }
    }

    public void FillRoundRect(int x, int y, int w, int h, int rad, int argb) {
        for (int j = y; j < y + h; j++) {
            for (int i = x; i < x + w; i++) {
                double dx = 0, dy = 0;
                if (i < x + rad) dx = (x + rad) - i - 0.5;
                else if (i >= x + w - rad) dx = i + 0.5 - (x + w - rad);
                if (j < y + rad) dy = (y + rad) - j - 0.5;
                else if (j >= y + h - rad) dy = j + 0.5 - (y + h - rad);
                if (dx * dx + dy * dy <= rad * rad + 0.25) Set(i, j, argb);
            }
        }
    }

    // Painterly 64x64 brushed metal tile with soft Jappa bevels, crisp horizontal grain, optional diagonal sheen
    public void BrushedMetal(int tx, int ty, int[] pal, int seed, bool horiz = true, bool diagSheen = true, int bevelPx = 2, double contrast = 1.0) {
        int ox = tx * 64, oy = ty * 64;
        for (int j = 0; j < 64; j++) {
            for (int i = 0; i < 64; i++) {
                double u = i / 63.0, v = j / 63.0;
                double val = 2.1 + (0.5 - v) * 0.55 * contrast + (0.5 - u) * 0.18 * contrast;
                // Cohesive 2px/4px brushed strokes (zero static noise!)
                if (horiz) {
                    double s1 = Smooth(i / 8, j / 2, seed);
                    double s2 = Smooth(i / 4, j, seed + 17);
                    val += (s1 - 0.5) * 0.72 * contrast + (s2 - 0.5) * 0.28 * contrast;
                } else {
                    double s1 = Smooth(i / 2, j / 8, seed);
                    double s2 = Smooth(i, j / 4, seed + 17);
                    val += (s1 - 0.5) * 0.72 * contrast + (s2 - 0.5) * 0.28 * contrast;
                }
                if (diagSheen) {
                    val += Math.Sin((i + j * 1.15) * 0.13 + seed * 0.8) * 0.44 * contrast;
                }
                if (bevelPx > 0) {
                    if (j < bevelPx || i < bevelPx) val += (j == 0 || i == 0) ? 0.36 : 0.16;
                    if (j >= 64 - bevelPx || i >= 64 - bevelPx) val -= (j == 63 || i == 63) ? 0.40 : 0.18;
                }
                Set(ox + i, oy + j, SamplePal(pal, val));
            }
        }
    }

    // Painterly matte polymer tile (organic randomized micro-stipple - ZERO checkerboard!)
    public void MattePolymer(int tx, int ty, int[] pal, int seed, bool stipple = false, int bevelPx = 1) {
        int ox = tx * 64, oy = ty * 64;
        for (int j = 0; j < 64; j++) {
            for (int i = 0; i < 64; i++) {
                double u = i / 63.0, v = j / 63.0;
                double val = 2.05 + (0.5 - v) * 0.38 + (0.5 - u) * 0.18;
                double blob = Smooth(i / 4, j / 4, seed);
                val += (blob - 0.5) * 0.52;
                if (stipple) {
                    // Organic non-grid molded RTF micro-pebble stippling (ZERO checkerboard!)
                    double n1 = Hash(i / 2, j / 2, seed + 55);
                    double n2 = Hash((i + 1) / 2, (j + 1) / 2, seed + 99);
                    double p = n1 * 0.65 + n2 * 0.35;
                    if (p < 0.28) val -= 0.78;
                    else if (p < 0.42) val -= 0.35;
                    else if (p > 0.78) val += 0.42;
                } else {
                    double micro = Smooth(i / 2, j / 2, seed + 33);
                    val += (micro - 0.5) * 0.22;
                }
                if (bevelPx > 0) {
                    if (j < bevelPx || i < bevelPx) val += (j == 0 || i == 0) ? 0.30 : 0.14;
                    if (j >= 64 - bevelPx || i >= 64 - bevelPx) val -= (j == 63 || i == 63) ? 0.34 : 0.16;
                }
                Set(ox + i, oy + j, SamplePal(pal, val));
            }
        }
    }

    // Painterly checkered hardwood grip panel (walnut / rosewood) with diamond checkering + beveled border
    public void CheckeredWoodGrip(int tx, int ty, int[] pal, int seed, int pitch = 6, int border = 6) {
        int ox = tx * 64, oy = ty * 64;
        for (int j = 0; j < 64; j++) {
            for (int i = 0; i < 64; i++) {
                double u = i / 63.0, v = j / 63.0;
                // Natural vertical wood grain
                double warp = Math.Sin(j * 0.14 + Smooth(i / 4, j / 4, seed) * 2.0) * 1.4;
                double grain = Smooth((int)((i + warp) / 2.0), j / 8, seed + 9);
                double val = 2.05 + (0.5 - v) * 0.35 + (0.5 - u) * 0.25 + (grain - 0.5) * 1.15;

                bool inCheck = (i >= border && i < 64 - border && j >= border && j < 64 - border);
                if (inCheck) {
                    // Classic sharp diamond checkering (diagonal crossed grooves)
                    int d1 = (i + j) % pitch;
                    int d2 = (i - j + 256) % pitch;
                    bool g1 = (d1 == 0);
                    bool g2 = (d2 == 0);
                    bool hi1 = (d1 == 1);
                    bool hi2 = (d2 == 1);
                    if (g1 && g2) val -= 1.45;
                    else if (g1 || g2) val -= 0.95;
                    else if (hi1 && hi2) val += 0.72;
                    else if (hi1 || hi2) val += 0.28;
                } else {
                    // Smooth border bevel
                    if (i == border - 1 || j == border - 1 || i == 64 - border || j == 64 - border)
                        val -= 0.85;
                    if (i < 2 || j < 2) val += 0.58;
                    if (i >= 62 || j >= 62) val -= 0.75;
                }
                Set(ox + i, oy + j, SamplePal(pal, val));
            }
        }
    }

    public void DrawBrassScrew(int cx, int cy, int r, int[] brassPal) {
        FillCircle(cx, cy, r + 1.0, Hex("#1d140a"));
        for (int dy = -r; dy <= r; dy++) {
            for (int dx = -r; dx <= r; dx++) {
                double d = Math.Sqrt(dx * dx + dy * dy);
                if (d <= r) {
                    double v = 2.4 - (dx + dy) / (double)Math.Max(1, r) * 1.15;
                    Set(cx + dx, cy + dy, SamplePal(brassPal, v));
                }
            }
        }
        // Diagonal screw slot
        for (int k = -r + 1; k <= r - 1; k++) {
            Set(cx + k, cy + k, brassPal[0]);
            if (Math.Abs(k) < r - 1) Set(cx + k + 1, cy + k, brassPal[1]);
        }
    }

    public void DrawBrassOvalScrew(int cx, int cy, double rx, double ry, int[] brassPal, bool slot = true) {
        for (int dy = -(int)Math.Ceiling(ry + 1); dy <= (int)Math.Ceiling(ry + 1); dy++) {
            for (int dx = -(int)Math.Ceiling(rx + 1); dx <= (int)Math.Ceiling(rx + 1); dx++) {
                double nd = (dx * dx) / (rx * rx) + (dy * dy) / (ry * ry);
                if (nd <= 1.0) {
                    double v = 2.6 - (dx / rx + dy / ry) * 0.85;
                    Set(cx + dx, cy + dy, SamplePal(brassPal, v));
                } else if (nd <= 1.45) {
                    Set(cx + dx, cy + dy, Lerp(brassPal[0], Hex("#2b190d"), 0.5));
                }
            }
        }
        if (slot) {
            int sw = Math.Max(2, (int)Math.Round(rx * 0.72));
            for (int k = -sw; k <= sw; k++) Set(cx + k, cy, brassPal[0]);
        }
    }

    public void DrawTritiumSightTile(int tx, int ty, int[] housingPal, int seed) {
        MattePolymer(tx, ty, housingPal, seed, false, 1);
        int ox = tx * 64, oy = ty * 64;
        // Subtle recessed steel bezel around center sight dot
        FillCircle(ox + 32, oy + 32, 13.5, housingPal[0]);
        FillCircle(ox + 32, oy + 32, 11.5, Hex("#2c383d"));
        // Soft phosphor mint-cyan outer halo
        FillCircle(ox + 32, oy + 32, 9.5, Hex("#9adbc4"));
        // Crisp glowing white tritium dot
        FillCircle(ox + 32, oy + 32, 7.5, Hex("#ebfff7"));
        FillCircle(ox + 31, oy + 31, 4.5, Hex("#ffffff"));
    }

    public void DrawMuzzleTile(int tx, int ty, int[] slidePal, int[] crownPal, int boreRad, int ringOut, int seed, bool underPlug = false) {
        BrushedMetal(tx, ty, slidePal, seed, true, false, 1, 0.85);
        int ox = tx * 64, oy = ty * 64;

        int cy = underPlug ? oy + 24 : oy + 32;
        // Chamfered barrel crown / bushing ring
        FillCircle(ox + 32, cy, ringOut + 2, slidePal[0]);
        FillRing(ox + 32, cy, boreRad + 2, ringOut + 1, crownPal[2]);
        // Top-left specular arc on crown
        for (int y = cy - ringOut - 1; y <= cy + ringOut + 1; y++) {
            for (int x = ox + 32 - ringOut - 1; x <= ox + 32 + ringOut + 1; x++) {
                double dx = x + 0.5 - (ox + 32), dy = y + 0.5 - cy;
                double d = Math.Sqrt(dx * dx + dy * dy);
                if (d >= boreRad + 2 && d <= ringOut + 1) {
                    if (dx + dy < -2) Set(x, y, crownPal[4]);
                    else if (dx + dy > 3) Set(x, y, crownPal[1]);
                    else Set(x, y, crownPal[3]);
                }
            }
        }
        // Dark rifled recessed bore
        FillCircle(ox + 32, cy, boreRad + 2, crownPal[0]);
        FillCircle(ox + 32, cy, boreRad, Hex("#0b0d12"));
        FillCircle(ox + 32, cy, Math.Max(2, boreRad - 4), Hex("#040508"));

        if (underPlug) {
            // 1911 recoil spring plug below bore
            FillCircle(ox + 32, oy + 49, 8.0, slidePal[0]);
            FillCircle(ox + 32, oy + 49, 6.5, crownPal[2]);
            FillCircle(ox + 31, oy + 48, 4.0, crownPal[3]);
            for (int k = -3; k <= 3; k += 2) {
                Set(ox + 32 + k, oy + 49, crownPal[1]);
                Set(ox + 32, oy + 49 + k, crownPal[1]);
            }
        }
    }

    public void DrawRibbedSerrations(int tx, int ty, int[] pal, int count, int startX, int endX, int y0, int y1, int seed, bool vertical = true) {
        BrushedMetal(tx, ty, pal, seed, true, true, 2, 1.0);
        int ox = tx * 64, oy = ty * 64;
        double span = (endX - startX);
        double step = span / count;
        for (int k = 0; k < count; k++) {
            int pos = startX + (int)Math.Round(k * step);
            int gw = Math.Max(2, (int)Math.Round(step * 0.42));
            if (vertical) {
                FillRect(ox + pos, oy + y0, gw, y1 - y0, pal[0]);
                FillRect(ox + pos + 1, oy + y0, 1, y1 - y0, pal[1]);
                FillRect(ox + pos + gw, oy + y0, 1, y1 - y0, pal[4]);
                if (pos + gw + 1 < endX) FillRect(ox + pos + gw + 1, oy + y0, 1, y1 - y0, pal[3]);
            } else {
                FillRect(ox + y0, oy + pos, y1 - y0, gw, pal[0]);
                FillRect(ox + y0, oy + pos + 1, y1 - y0, 1, pal[1]);
                FillRect(ox + y0, oy + pos + gw, y1 - y0, 1, pal[4]);
            }
        }
    }

    public void Save(string path) {
        var bmp = new Bitmap(W, H, PixelFormat.Format32bppArgb);
        var bd = bmp.LockBits(new Rectangle(0, 0, W, H), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
        Marshal.Copy(Buf, 0, bd.Scan0, Buf.Length);
        bmp.UnlockBits(bd);
        bmp.Save(path, ImageFormat.Png);
        bmp.Dispose();
    }
}
"@

if (-not ("JappaGunAtlas" -as [type])) {
    Add-Type -TypeDefinition $cs -ReferencedAssemblies System.Drawing
}

function Hex([string]$h) { [JappaGunAtlas]::Hex($h) }
function Pal([string]$a,[string]$b,[string]$c,[string]$d,[string]$e) { [JappaGunAtlas]::Pal($a,$b,$c,$d,$e) }

# Shared Jappa Palettes (hue-shifted cool slate shadows -> airy bright highlights)
$PAL_TITANIUM  = Pal "#2a303a" "#3e4756" "#556175" "#728096" "#98a8bf"  # Glock Nitron/titanium slide
$PAL_STEEL     = Pal "#545d6b" "#768291" "#9ba7b8" "#c2cddb" "#e6eef7"  # Brushed stainless steel
$PAL_BLUED     = Pal "#1c2433" "#2a364d" "#3c4c69" "#55698c" "#778db3"  # Classic blued steel
$PAL_HK_BLUE   = Pal "#222b3a" "#313e54" "#445570" "#5c7091" "#7c92b5"  # Iconic H&K stamped blued steel
$PAL_PARKER    = Pal "#232933" "#323a47" "#455061" "#5c6a7d" "#7a8aa1"  # MAC-10 parkerized stamped steel
$PAL_POLYMER   = Pal "#1e222a" "#292f39" "#363e4a" "#47505f" "#5c6678"  # Clean matte charcoal polymer
$PAL_SLATE_POL = Pal "#1c2129" "#272d38" "#343c4a" "#444e5e" "#586375"  # MP5 tropical forend matte-slate
$PAL_GUNMETAL  = Pal "#1f242c" "#2f3642" "#434c5c" "#5b677a" "#7a889e"  # Heavy gunmetal steel
$PAL_NICKEL    = Pal "#6e7785" "#929cab" "#b6c0cf" "#d8e0eb" "#f2f6fa"  # .357 brushed nickel-silver
$PAL_WALNUT    = Pal "#2e190d" "#4a2915" "#6b3d20" "#8f552e" "#b57647"  # M1911 warm walnut
$PAL_ROSEWOOD  = Pal "#30120e" "#4f1e18" "#732c22" "#994032" "#c25d48"  # .357 rich rosewood
$PAL_BRASS     = Pal "#5e3e12" "#916420" "#c48f33" "#e8be54" "#fff0a6"  # Warm brass screws/rims/medallion
$PAL_AWP_OLIVE = Pal "#29331f" "#3c4a2d" "#51633d" "#698050" "#879e6b"  # Iconic AWP Arctic Warfare OD green
$PAL_SCOPE     = Pal "#181e26" "#232b36" "#323d4d" "#465469" "#62738c"  # Matte-slate scope tube

# ==============================================================================
# 1. GLOCK (256x256)
# ==============================================================================
$g = New-Object JappaGunAtlas
# (0,0) Slide top/front/bottom - Matte Titanium/Nitron steel
$g.BrushedMetal(0, 0, $PAL_TITANIUM, 11, $true, $true, 1, 0.95)

# (1,0) Slide rear east/west - Crisp machined rear serrations
$g.DrawRibbedSerrations(1, 0, $PAL_TITANIUM, 7, 8, 56, 6, 58, 12, $true)
# Subtle Glock engraved top rail chamfer above serrations
$g.FillRect(64 + 4, 3, 56, 2, $PAL_TITANIUM[3])

# (2,0) Frame polymer (dust_cover, frame_rear, trigger, guard, beavertail)
$g.MattePolymer(2, 0, $PAL_POLYMER, 13, $false, 1)

# (3,0) Grip - CLEAN fine organic matte stippled polymer (ZERO checkerboard!)
$g.MattePolymer(3, 0, $PAL_POLYMER, 14, $true, 1)

# (0,1) Front & Rear Sights - Glowing white 3-dot tritium!
$g.DrawTritiumSightTile(0, 1, $PAL_TITANIUM, 15)

# (1,1) Slide front north - Muzzle crown with stainless barrel hood ring & dark bore
$g.DrawMuzzleTile(1, 1, $PAL_TITANIUM, $PAL_STEEL, 11, 17, 16, $false)

# (2,1) Dust cover underside - Clean Picatinny accessory rail slots
$g.MattePolymer(2, 1, $PAL_POLYMER, 17, $false, 2)
for ($k = 0; $k -lt 4; $k++) {
    $ry = 64 + 10 + $k * 12
    $g.FillRect(128 + 6, $ry, 52, 5, $PAL_POLYMER[0])
    $g.FillRect(128 + 6, $ry + 5, 52, 2, $PAL_POLYMER[3])
}

# (3,1) Magazine baseplate
$g.MattePolymer(3, 1, $PAL_POLYMER, 18, $false, 3)
$g.FillRoundRect(192 + 10, 64 + 12, 44, 40, 4, $PAL_POLYMER[1])
$g.FillCircle(192 + 32, 64 + 32, 6, $PAL_POLYMER[0])
$g.FillCircle(192 + 32, 64 + 32, 4, $PAL_POLYMER[3])

# (0,2) Ejection port - Bright brushed stainless barrel hood inside dark recessed port!
$g.FillRect(0, 128, 64, 64, $PAL_TITANIUM[0])
$g.FillRect(4, 132, 56, 56, (Hex "#0e1218"))
$g.BrushedMetal(0, 2, $PAL_STEEL, 19, $true, $true, 0, 1.1)
# Re-carve crisp dark recessed ejection port frame around the gleaming barrel hood
$g.FillRect(0, 128, 64, 6, $PAL_TITANIUM[0])
$g.FillRect(0, 186, 64, 6, $PAL_TITANIUM[0])
$g.FillRect(0, 128, 8, 64, (Hex "#12161e"))
$g.FillRect(56, 128, 8, 64, (Hex "#12161e"))
$g.FillRect(8, 134, 48, 2, $PAL_STEEL[4])
$g.FillRect(8, 184, 48, 2, $PAL_STEEL[0])
# Chamber witness line
$g.FillRect(22, 136, 2, 48, $PAL_STEEL[1])
$g.FillRect(24, 136, 2, 48, $PAL_STEEL[4])

# (1,2) Drum magazine rim sides (ribbed polymer)
$g.DrawRibbedSerrations(1, 2, $PAL_POLYMER, 8, 4, 60, 4, 60, 20, $true)

# (2,2) Drum magazine radial face
$g.MattePolymer(2, 2, $PAL_POLYMER, 21, $false, 2)
$g.FillRing(128 + 32, 128 + 32, 20, 27, $PAL_POLYMER[3])
$g.FillRing(128 + 32, 128 + 32, 17, 20, $PAL_POLYMER[0])
$g.FillCircle(128 + 32, 128 + 32, 13, $PAL_POLYMER[1])
$g.FillRing(128 + 32, 128 + 32, 10, 12, $PAL_TITANIUM[3])

# (3,2) Drum magazine hub cap
$g.MattePolymer(3, 2, $PAL_TITANIUM, 22, $false, 2)
$g.FillCircle(192 + 32, 128 + 32, 16, $PAL_TITANIUM[0])
$g.FillCircle(192 + 32, 128 + 32, 12, $PAL_STEEL[2])
$g.FillCircle(192 + 32, 128 + 32, 5, $PAL_TITANIUM[0])

$g.Save("$outDir\glock.png")
Write-Host "Saved glock.png (256x256)" -ForegroundColor Green

# ==============================================================================
# 2. M1911 (256x256)
# ==============================================================================
$m = New-Object JappaGunAtlas
# (0,0) Classic two-tone gleaming brushed stainless steel slide!
$m.BrushedMetal(0, 0, $PAL_STEEL, 31, $true, $true, 1, 0.95)
# Soft subtle blued-steel bevel edge accent
$m.FillRect(0, 0, 64, 3, $PAL_BLUED[3])
$m.FillRect(0, 3, 64, 2, $PAL_STEEL[4])
$m.FillRect(0, 61, 64, 3, $PAL_BLUED[2])

# (1,0) Slide rear east/west - Crisp fine vertical Colt 1911 serrations
$m.DrawRibbedSerrations(1, 0, $PAL_STEEL, 9, 6, 58, 8, 56, 32, $true)
$m.FillRect(64, 0, 64, 3, $PAL_BLUED[3])
$m.FillRect(64, 61, 64, 3, $PAL_BLUED[2])

# (2,0) Classic cool blued-steel frame, trigger, hammer, beavertail safety, slide stop
$m.BrushedMetal(2, 0, $PAL_BLUED, 33, $true, $true, 1, 0.95)

# (3,0) Warm checkered walnut grip panels with aspect-compensated round brass screws!
$m.CheckeredWoodGrip(3, 0, $PAL_WALNUT, 34, 7, 0)
$m.DrawBrassOvalScrew(192 + 32, 13, 6.0, 2.6, $PAL_BRASS, $true)
$m.DrawBrassOvalScrew(192 + 32, 51, 6.0, 2.6, $PAL_BRASS, $true)

# (0,1) Muzzle face with barrel bushing + recoil spring plug!
$m.DrawMuzzleTile(0, 1, $PAL_STEEL, $PAL_NICKEL, 11, 17, 35, $true)

# (1,1) Ejection port - Dark recessed window with gleaming stainless barrel hood!
$m.FillRect(64, 64, 64, 64, $PAL_BLUED[0])
for ($j = 8; $j -lt 56; $j++) {
    for ($i = 8; $i -lt 56; $i++) {
        $v = 2.6 + [Math]::Sin(($i + $j) * 0.14) * 0.9 + ([JappaGunAtlas]::Smooth([int]($i/6), [int]($j/2), 36) - 0.5) * 0.7
        if ($j -lt 12) { $v += 0.6 }
        if ($j -gt 51) { $v -= 0.9 }
        $m.Set(64 + $i, 64 + $j, [JappaGunAtlas]::SamplePal($PAL_STEEL, $v))
    }
}
# Brass casing hint right inside chamber corner
$m.FillRect(64 + 8, 64 + 14, 7, 36, $PAL_BRASS[2])
$m.FillRect(64 + 9, 64 + 14, 2, 36, $PAL_BRASS[4])
$m.FillRect(64 + 4, 64 + 4, 56, 4, (Hex "#0e1218"))
$m.FillRect(64 + 4, 64 + 56, 56, 4, (Hex "#0e1218"))

# (2,1) Front & Rear Sights - Classic steel sights with crisp white dot!
$m.DrawTritiumSightTile(2, 1, $PAL_BLUED, 37)

# (3,1) Magazine baseplate
$m.BrushedMetal(3, 1, $PAL_BLUED, 38, $true, $false, 3, 0.9)
$m.FillCircle(192 + 32, 64 + 32, 5, $PAL_STEEL[2])
$m.FillCircle(192 + 32, 64 + 32, 3, $PAL_BLUED[0])

$m.Save("$outDir\m1911.png")
Write-Host "Saved m1911.png (256x256)" -ForegroundColor Green

# ==============================================================================
# 3. MAC-10 (256x256)
# ==============================================================================
$mc = New-Object JappaGunAtlas
# (0,0) Parkerized stamped-steel gunmetal (lower_frame, sights, butt, sling loop)
$mc.BrushedMetal(0, 0, $PAL_PARKER, 41, $true, $true, 1, 0.92)

# (1,0) Upper receiver - Parkerized steel with clean stamped horizontal sheet fold bevel
$mc.BrushedMetal(1, 0, $PAL_PARKER, 42, $true, $true, 1, 0.95)
$mc.FillRect(64, 15, 64, 1, $PAL_PARKER[1])
$mc.FillRect(64, 16, 64, 2, $PAL_PARKER[3])
$mc.FillRect(64, 48, 64, 1, $PAL_PARKER[1])
$mc.FillRect(64, 49, 64, 1, $PAL_PARKER[3])

# (2,0) Barrel thread muzzle face
$mc.DrawMuzzleTile(2, 0, $PAL_PARKER, $PAL_STEEL, 14, 22, 43, $false)

# (3,0) Threaded muzzle sides - Crisp machined coarse barrel threads!
$mc.BrushedMetal(3, 0, $PAL_STEEL, 44, $true, $false, 0, 0.85)
for ($y = 0; $y -lt 64; $y += 8) {
    $mc.FillRect(192, $y, 64, 2, $PAL_GUNMETAL[1])
    $mc.FillRect(192, $y + 2, 64, 2, $PAL_STEEL[4])
    $mc.FillRect(192, $y + 4, 64, 2, $PAL_STEEL[2])
    $mc.FillRect(192, $y + 6, 64, 2, $PAL_GUNMETAL[2])
}

# (0,1) Ribbed matte-charcoal molded polymer grip (NO ugly checkerboard!)
$mc.MattePolymer(0, 1, $PAL_POLYMER, 45, $false, 1)
for ($y = 4; $y -lt 62; $y += 8) {
    $mc.FillRect(2, 64 + $y, 60, 2, $PAL_POLYMER[0])
    $mc.FillRect(2, 64 + $y + 2, 60, 2, $PAL_POLYMER[3])
    $mc.FillRect(2, 64 + $y + 4, 60, 2, $PAL_POLYMER[2])
}

# (1,1) Brushed steel wire stock, cocking knob & trigger!
$mc.BrushedMetal(1, 1, $PAL_STEEL, 46, $true, $true, 2, 1.1)

# (2,1) Magazine baseplate
$mc.BrushedMetal(2, 1, $PAL_PARKER, 47, $true, $false, 3, 0.95)
$mc.FillRect(128 + 14, 64 + 28, 36, 8, $PAL_PARKER[0])
$mc.FillRect(128 + 16, 64 + 30, 32, 4, $PAL_PARKER[3])

$mc.Save("$outDir\mac10.png")
Write-Host "Saved mac10.png (256x256)" -ForegroundColor Green

# ==============================================================================
# 4. MP5 (256x256)
# ==============================================================================
$mp = New-Object JappaGunAtlas
# (0,0) Iconic H&K cool blued-steel stamped small parts (lifted cleanly out of muddy black!)
$mp.BrushedMetal(0, 0, $PAL_HK_BLUE, 51, $true, $true, 1, 0.95)

# (1,0) H&K stamped blued-steel receiver & cocking tube
$mp.BrushedMetal(1, 0, $PAL_HK_BLUE, 52, $true, $true, 1, 0.98)
# Iconic H&K receiver flute crease
$mp.FillRect(64, 23, 64, 2, $PAL_HK_BLUE[1])
$mp.FillRect(64, 25, 64, 2, $PAL_HK_BLUE[4])
$mp.FillRect(64, 44, 64, 2, $PAL_HK_BLUE[1])
$mp.FillRect(64, 46, 64, 1, $PAL_HK_BLUE[3])

# (2,0) Contoured matte-slate tropical polymer forend!
$mp.MattePolymer(2, 0, $PAL_SLATE_POL, 53, $false, 1)
# Soft horizontal handguard grip contour groove
$mp.FillRect(128 + 2, 20, 60, 2, $PAL_SLATE_POL[1])
$mp.FillRect(128 + 2, 22, 60, 2, $PAL_SLATE_POL[3])
$mp.FillRect(128 + 2, 44, 60, 2, $PAL_SLATE_POL[1])
$mp.FillRect(128 + 2, 46, 60, 2, $PAL_SLATE_POL[3])

# (3,0) Pistol grip & trigger housing - clean organic fine-stippled matte-slate polymer!
$mp.MattePolymer(3, 0, $PAL_SLATE_POL, 54, $true, 1)

# (0,1) Barrel stub north - Muzzle crown + bore
$mp.DrawMuzzleTile(0, 1, $PAL_HK_BLUE, $PAL_STEEL, 12, 19, 55, $false)

# (1,1) Tri-lug barrel adapter
$mp.BrushedMetal(1, 1, $PAL_HK_BLUE, 56, $false, $true, 2, 1.05)
foreach ($lx in @(8, 28, 48)) {
    $mp.FillRect(64 + $lx, 64 + 6, 8, 52, $PAL_STEEL[3])
    $mp.FillRect(64 + $lx, 64 + 6, 2, 52, $PAL_STEEL[4])
    $mp.FillRect(64 + $lx + 8, 64 + 6, 3, 52, $PAL_HK_BLUE[0])
}

# (2,1) Bright brushed steel (stock rails, selector, trigger, sight post, rear drum)
$mp.BrushedMetal(2, 1, $PAL_STEEL, 57, $true, $true, 2, 1.1)

# (3,1) Curved blued-steel MP5 magazine with smooth stamped stiffening ribs!
$mp.BrushedMetal(3, 1, $PAL_HK_BLUE, 58, $false, $false, 1, 0.95)
foreach ($rx in @(14, 31, 48)) {
    $mp.FillRect(192 + $rx, 64, 3, 64, $PAL_HK_BLUE[1])
    $mp.FillRect(192 + $rx + 3, 64, 3, 64, $PAL_HK_BLUE[4])
    $mp.FillRect(192 + $rx + 6, 64, 2, 64, $PAL_HK_BLUE[2])
}

# (0,2) Ejection slot - Dark recessed slot with gleaming brushed-steel bolt carrier!
$mp.FillRect(0, 128, 64, 64, (Hex "#0e1218"))
for ($j = 16; $j -lt 48; $j++) {
    for ($i = 4; $i -lt 60; $i++) {
        $v = 2.5 + ([JappaGunAtlas]::Smooth([int]($i/6), [int]($j/2), 59) - 0.5) * 0.8 + [Math]::Sin($i * 0.16) * 0.6
        if ($j -lt 19) { $v += 0.6 }
        if ($j -gt 44) { $v -= 0.9 }
        $mp.Set($i, 128 + $j, [JappaGunAtlas]::SamplePal($PAL_STEEL, $v))
    }
}
$mp.FillRect(0, 128, 64, 14, $PAL_HK_BLUE[0])
$mp.FillRect(0, 178, 64, 14, $PAL_HK_BLUE[0])

# (1,2) Rubberized ribbed buttpad
$mp.DrawRibbedSerrations(1, 2, $PAL_POLYMER, 7, 6, 58, 4, 60, 60, $false)

$mp.Save("$outDir\mp5.png")
Write-Host "Saved mp5.png (256x256)" -ForegroundColor Green

# ==============================================================================
# 5. REVOLVER .357 (256x256)
# ==============================================================================
$rv = New-Object JappaGunAtlas
# (0,0) Gleaming brushed nickel-silver frame, top strap, underlug, ejector rod
$rv.BrushedMetal(0, 0, $PAL_NICKEL, 61, $true, $true, 1, 0.92)

# (1,0) Barrel sides with crisp ventilated rib slots!
$rv.BrushedMetal(1, 0, $PAL_NICKEL, 62, $true, $true, 1, 0.95)
# Clean recessed ventilated rib cutouts along the upper barrel rib
for ($k = 0; $k -lt 4; $k++) {
    $vx = 64 + 6 + $k * 14
    $rv.FillRoundRect($vx, 7, 8, 10, 2, $PAL_GUNMETAL[1])
    $rv.FillRect($vx + 1, 8, 6, 7, (Hex "#1a2029"))
    $rv.FillRect($vx, 17, 8, 1, $PAL_NICKEL[4])
}
$rv.FillRect(64, 34, 64, 1, $PAL_NICKEL[2])
$rv.FillRect(64, 35, 64, 1, $PAL_NICKEL[4])

# (2,0) Fluted cylinder sides!
$rv.BrushedMetal(2, 0, $PAL_NICKEL, 63, $false, $true, 1, 0.92)
for ($k = 0; $k -lt 3; $k++) {
    $fx = 128 + 6 + $k * 20
    $rv.FillRect($fx, 5, 2, 54, $PAL_NICKEL[4])
    $rv.FillRect($fx + 2, 5, 2, 54, $PAL_NICKEL[2])
    $rv.FillRect($fx + 4, 5, 6, 54, $PAL_GUNMETAL[3])
    $rv.FillRect($fx + 5, 7, 4, 50, $PAL_GUNMETAL[2])
    $rv.FillRect($fx + 10, 5, 2, 54, $PAL_NICKEL[2])
    $rv.FillRect($fx + 12, 5, 2, 54, $PAL_NICKEL[4])
}

# (3,0) Cylinder north/south faces - Aspect-compensated ROUND brass-rimmed chambers!
$rv.BrushedMetal(3, 0, $PAL_NICKEL, 64, $true, $false, 1, 0.9)
$chambers = @(@(19, 19), @(45, 19), @(19, 45), @(45, 45))
foreach ($ch in $chambers) {
    $cx = 192 + [int]$ch[0]; $cy = [int]$ch[1]
    # Aspect ratio 1.15x3.2 -> rx=9.5, ry=3.6 reads as crisp ROUND .357 cartridge rims!
    $rv.FillOval($cx, $cy, 10.2, 4.2, $PAL_NICKEL[0])
    $rv.FillOval($cx, $cy, 9.2, 3.6, $PAL_BRASS[2])
    $rv.FillOval($cx - 0.8, $cy - 0.3, 8.2, 3.1, $PAL_BRASS[3])
    $rv.FillOval($cx - 2.0, $cy - 0.8, 3.0, 1.3, $PAL_BRASS[4])
    # Dark chamber bore / primer pocket
    $rv.FillOval($cx, $cy, 5.4, 2.2, $PAL_GUNMETAL[0])
    $rv.FillOval($cx, $cy, 4.0, 1.6, (Hex "#0a0c10"))
}
# Center crane arbor pin (aspect-compensated)
$rv.FillOval(192 + 32, 32, 5.2, 2.2, $PAL_NICKEL[0])
$rv.FillOval(192 + 32, 32, 3.8, 1.6, $PAL_STEEL[3])

# (0,1) Barrel north muzzle face with recessed bore & underlug rod tip
$rv.DrawMuzzleTile(0, 1, $PAL_NICKEL, $PAL_STEEL, 12, 19, 65, $true)

# (1,1) Rich checkered reddish rosewood grips with aspect-compensated round brass medallion!
$rv.CheckeredWoodGrip(1, 1, $PAL_ROSEWOOD, 66, 7, 0)
$rv.DrawBrassOvalScrew(64 + 32, 64 + 17, 7.0, 2.8, $PAL_BRASS, $false)

# (2,1) Contrasting blued/gunmetal hammer, rear sight & trigger!
$rv.BrushedMetal(2, 1, $PAL_GUNMETAL, 67, $true, $true, 2, 1.1)

# (3,1) Front sight with iconic bright red-orange ramp insert!
$rv.BrushedMetal(3, 1, $PAL_NICKEL, 68, $true, $false, 2, 1.0)
$rv.FillRect(192 + 16, 64 + 12, 32, 30, (Hex "#8a1b16"))
$rv.FillRect(192 + 18, 64 + 14, 28, 26, (Hex "#d9362b"))
$rv.FillRect(192 + 20, 64 + 16, 20, 10, (Hex "#f56042"))
$rv.FillRect(192 + 21, 64 + 17, 10, 4, (Hex "#ff9a7d"))

$rv.Save("$outDir\revolver_357.png")
Write-Host "Saved revolver_357.png (256x256)" -ForegroundColor Green

# ==============================================================================
# 6. AWP (256x256)
# ==============================================================================
$aw = New-Object JappaGunAtlas
# (0,0) Iconic matte olive-drab Arctic Warfare polymer chassis!
$aw.MattePolymer(0, 0, $PAL_AWP_OLIVE, 71, $false, 1)

# (1,0) Olive-drab pistol grip with CLEAN organic fine stipple (ZERO checkerboard!)
$aw.MattePolymer(1, 0, $PAL_AWP_OLIVE, 72, $true, 1)

# (2,0) Heavy matte gunmetal steel (receiver, scope rings, buttpad, monopod, trigger, bolt knob)
$aw.BrushedMetal(2, 0, $PAL_GUNMETAL, 73, $true, $true, 1, 0.95)

# (3,0) Heavy fluted gunmetal free-floating barrel (smooth machined flutes, zero zebra banding!)
$aw.BrushedMetal(3, 0, $PAL_GUNMETAL, 74, $true, $true, 0, 0.95)
for ($k = 0; $k -lt 4; $k++) {
    $fy = 4 + $k * 15
    $aw.FillRect(192, $fy, 64, 2, $PAL_STEEL[2])
    $aw.FillRect(192, $fy + 2, 64, 4, $PAL_GUNMETAL[1])
    $aw.FillRect(192, $fy + 6, 64, 2, $PAL_GUNMETAL[4])
}

# (0,1) Muzzle brake north face - Deep precision bore & chamfered gunmetal crown
$aw.DrawMuzzleTile(0, 1, $PAL_GUNMETAL, $PAL_STEEL, 12, 20, 75, $false)

# (1,1) Muzzle brake sides - 3 razor-sharp machined baffle port slots!
$aw.BrushedMetal(1, 1, $PAL_GUNMETAL, 76, $true, $false, 2, 1.05)
foreach ($bx in @(10, 27, 44)) {
    $aw.FillRoundRect(64 + $bx, 64 + 10, 10, 44, 2, (Hex "#0a0d12"))
    $aw.FillRect(64 + $bx + 10, 64 + 10, 2, 44, $PAL_STEEL[3])
    $aw.FillRect(64 + $bx - 1, 64 + 10, 1, 44, $PAL_GUNMETAL[0])
}

# (2,1) Matte-slate anodized scope tube with crisp cylindrical highlight band!
$aw.BrushedMetal(2, 1, $PAL_SCOPE, 77, $true, $true, 2, 1.05)
$aw.FillRect(128, 64 + 10, 64, 6, $PAL_SCOPE[4])
$aw.FillRect(128, 64 + 16, 64, 4, $PAL_SCOPE[3])
$aw.FillRect(128, 64 + 48, 64, 8, $PAL_SCOPE[0])

# (3,1) Glossy sapphire-blue multicoated scope lens!!
$aw.MattePolymer(3, 1, $PAL_SCOPE, 78, $false, 2)
# Deep anodized matte-black bezel housing
$aw.FillRoundRect(192 + 6, 64 + 6, 52, 52, 8, (Hex "#0f131a"))
$aw.FillCircle(192 + 32, 64 + 32, 22, (Hex "#1a2230"))
$aw.FillCircle(192 + 32, 64 + 32, 20, (Hex "#0b1a36"))
# Multicoated sapphire-blue lens gradient
for ($dy = -19; $dy -le 19; $dy++) {
    for ($dx = -19; $dx -le 19; $dx++) {
        $d2 = $dx * $dx + $dy * $dy
        if ($d2 -le 19 * 19) {
            $cx = 192 + 32 + $dx; $cy = 64 + 32 + $dy
            $d = [Math]::Sqrt($d2) / 19.0
            $diag = ($dx + $dy) / 26.0
            $col = Hex "#123266"
            if ($d -gt 0.85) { $col = Hex "#0c2042" }
            elseif ($diag -lt -0.35) { $col = Hex "#3d8ee0" }
            elseif ($diag -lt 0.05) { $col = Hex "#2464b0" }
            elseif ($diag -gt 0.45) { $col = Hex "#193f78" }
            # Razor-sharp glossy specular reflection slash!
            $slash = ($dx + $dy + 9)
            if ($slash -ge -2 -and $slash -le 2 -and $dx -lt 8 -and $dy -lt 8) { $col = Hex "#9ad6ff" }
            if ($slash -ge -1 -and $slash -le 0 -and $dx -lt 3 -and $dy -lt 3) { $col = Hex "#e3f5ff" }
            # Tiny secondary lower-right lens glint
            $dist2 = ($dx - 8)*($dx - 8) + ($dy - 9)*($dy - 9)
            if ($dist2 -le 9) { $col = Hex "#5ab0f5" }
            $aw.Set($cx, $cy, $col)
        }
    }
}

# (0,2) Scope elevation & windage turrets with crisp white dial ticks!
$aw.DrawRibbedSerrations(0, 2, $PAL_SCOPE, 8, 4, 60, 4, 42, 79, $true)
# Crisp white MIL-dot calibration tick bar along lower bezel
$aw.FillRect(4, 174, 56, 12, $PAL_SCOPE[0])
for ($tx = 8; $tx -le 56; $tx += 6) {
    $th = if (($tx - 8) % 12 -eq 0) { 8 } else { 5 }
    $aw.FillRect($tx, 175, 2, $th, (Hex "#e4ebf5"))
}

# (1,2) Gleaming brushed-steel bolt handle!
$aw.BrushedMetal(1, 2, $PAL_STEEL, 80, $true, $true, 2, 1.15)

# (2,2) Heavy matte gunmetal box magazine with crisp horizontal stiffening ribs!
$aw.BrushedMetal(2, 2, $PAL_GUNMETAL, 81, $true, $true, 2, 1.0)
foreach ($my in @(16, 32, 48)) {
    $aw.FillRect(128 + 6, 128 + $my, 52, 3, $PAL_GUNMETAL[0])
    $aw.FillRect(128 + 6, 128 + $my + 3, 52, 2, $PAL_GUNMETAL[4])
}

$aw.Save("$outDir\awp.png")
Write-Host "Saved awp.png (256x256)" -ForegroundColor Green
Write-Host "ALL 6 CLASSIC GUN ATLASES GENERATED SUCCESSFULLY!" -ForegroundColor Cyan
