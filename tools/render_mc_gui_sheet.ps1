$ErrorActionPreference = "Stop"
Add-Type -AssemblyName System.Drawing

$art = "C:\Users\unima\.gemini\antigravity\brain\6a6ca313-3848-4b7d-8860-57a129ce9028"
$modelRoot = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\item"
$texRoot = "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures"

$cs = @"
using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;

public class McExactGuiRenderer {
    public struct Vec3 {
        public double X, Y, Z;
        public Vec3(double x, double y, double z) { X = x; Y = y; Z = z; }
        public static Vec3 operator +(Vec3 a, Vec3 b) { return new Vec3(a.X+b.X, a.Y+b.Y, a.Z+b.Z); }
        public static Vec3 operator -(Vec3 a, Vec3 b) { return new Vec3(a.X-b.X, a.Y-b.Y, a.Z-b.Z); }
        public static Vec3 operator *(Vec3 a, double s) { return new Vec3(a.X*s, a.Y*s, a.Z*s); }
        public static double Dot(Vec3 a, Vec3 b) { return a.X*b.X + a.Y*b.Y + a.Z*b.Z; }
        public static Vec3 Cross(Vec3 a, Vec3 b) { return new Vec3(a.Y*b.Z - a.Z*b.Y, a.Z*b.X - a.X*b.Z, a.X*b.Y - a.Y*b.X); }
        public Vec3 Norm() {
            double l = Math.Sqrt(X*X + Y*Y + Z*Z);
            return l > 1e-9 ? new Vec3(X/l, Y/l, Z/l) : new Vec3(0, 1, 0);
        }
    }

    public class Quad {
        public Vec3[] V = new Vec3[4];
        public double[] U = new double[4];
        public double[] VT = new double[4];
        public Bitmap Tex;
        public bool Emissive;
    }

    public static Vec3 RotX(Vec3 v, double deg) {
        double r = deg * Math.PI / 180.0, c = Math.Cos(r), s = Math.Sin(r);
        return new Vec3(v.X, v.Y*c - v.Z*s, v.Y*s + v.Z*c);
    }
    public static Vec3 RotY(Vec3 v, double deg) {
        double r = deg * Math.PI / 180.0, c = Math.Cos(r), s = Math.Sin(r);
        return new Vec3(v.X*c + v.Z*s, v.Y, -v.X*s + v.Z*c);
    }
    public static Vec3 RotZ(Vec3 v, double deg) {
        double r = deg * Math.PI / 180.0, c = Math.Cos(r), s = Math.Sin(r);
        return new Vec3(v.X*c - v.Y*s, v.X*s + v.Y*c, v.Z);
    }

    public static Vec3 RotElemAxis(Vec3 p, Vec3 orig, string axis, double deg) {
        if (Math.Abs(deg) < 1e-6) return p;
        Vec3 q = p - orig;
        if (axis == "x") q = RotX(q, deg);
        else if (axis == "y") q = RotY(q, deg);
        else if (axis == "z") q = RotZ(q, deg);
        return q + orig;
    }
    public static Vec3 RotElemEuler(Vec3 p, Vec3 orig, double rx, double ry, double rz) {
        Vec3 q = p - orig;
        q = RotX(q, rx); q = RotY(q, ry); q = RotZ(q, rz);
        return q + orig;
    }

    // EXACT Minecraft 26.3 ItemTransform.apply(false, pose) in GUI orthographic space (slot = [-8, +8] in X and Y!)
    public static Bitmap RenderMcGui(List<Quad> quads, int size, double rx, double ry, double rz, double tx, double ty, double tz, double scX, double scY, double scZ) {
        double[] zbuf = new double[size * size];
        for (int i = 0; i < zbuf.Length; i++) zbuf[i] = -1e18;
        int[] cbuf = new int[size * size];

        Vec3 camDir = new Vec3(0, 0, 1);
        Vec3 keyLight  = new Vec3(-0.40, 0.45, 0.80).Norm();
        Vec3 fillLight = new Vec3(0.45, -0.25, 0.70).Norm();

        var texCache = new Dictionary<Bitmap, int[]>();
        var texW = new Dictionary<Bitmap, int>();
        var texH = new Dictionary<Bitmap, int>();

        foreach (var q in quads) {
            if (q.Tex != null && !texCache.ContainsKey(q.Tex)) {
                int w = q.Tex.Width, h = q.Tex.Height;
                int[] arr = new int[w * h];
                for (int tyi = 0; tyi < h; tyi++)
                    for (int txi = 0; txi < w; txi++)
                        arr[tyi * w + txi] = q.Tex.GetPixel(txi, tyi).ToArgb();
                texCache[q.Tex] = arr; texW[q.Tex] = w; texH[q.Tex] = h;
            }
            Vec3[] tv = new Vec3[4];
            for (int i = 0; i < 4; i++) {
                // 1) translate(-8, -8, -8)  2) scale(sc)  3) rotateXYZ = Rx(rx)*Ry(ry)*Rz(rz)  4) translate(tx, ty, tz)
                Vec3 v = q.V[i] - new Vec3(8, 8, 8);
                v = new Vec3(v.X * scX, v.Y * scY, v.Z * scZ);
                v = RotZ(v, rz);
                v = RotY(v, ry);
                v = RotX(v, rx);
                tv[i] = v + new Vec3(tx, ty, tz);
            }

            Vec3 n = Vec3.Cross(tv[1] - tv[0], tv[2] - tv[0]).Norm();
            if (Vec3.Dot(n, camDir) < 0) n = n * -1.0;
            double ndKey  = Math.Max(0.0, Vec3.Dot(n, keyLight));
            double ndFill = Math.Max(0.0, Vec3.Dot(n, fillLight));
            double shade = q.Emissive ? 1.04 : (0.68 + 0.28 * ndKey + 0.10 * ndFill);

            double[] sx = new double[4], sy = new double[4], sz = new double[4];
            for (int i = 0; i < 4; i++) {
                // Map [-8, +8] -> [0, size]
                sx[i] = (tv[i].X + 8.0) * (size / 16.0);
                sy[i] = (8.0 - tv[i].Y) * (size / 16.0);
                sz[i] = tv[i].Z;
            }

            int[,] tris = new int[,] { {0,1,2}, {0,2,3} };
            int[] tArr = q.Tex != null ? texCache[q.Tex] : null;
            int tw = q.Tex != null ? texW[q.Tex] : 1;
            int th = q.Tex != null ? texH[q.Tex] : 1;

            for (int t = 0; t < 2; t++) {
                int i0 = tris[t,0], i1 = tris[t,1], i2 = tris[t,2];
                double x0=sx[i0], y0=sy[i0], z0=sz[i0], u0=q.U[i0], v0=q.VT[i0];
                double x1=sx[i1], y1=sy[i1], z1=sz[i1], u1=q.U[i1], v1=q.VT[i1];
                double x2=sx[i2], y2=sy[i2], z2=sz[i2], u2=q.U[i2], v2=q.VT[i2];

                double area = (x1 - x0)*(y2 - y0) - (x2 - x0)*(y1 - y0);
                if (Math.Abs(area) < 1e-6) continue;
                double invA = 1.0 / area;

                int minPx = Math.Max(0, (int)Math.Floor(Math.Min(x0, Math.Min(x1, x2))));
                int maxPx = Math.Min(size - 1, (int)Math.Ceiling(Math.Max(x0, Math.Max(x1, x2))));
                int minPy = Math.Max(0, (int)Math.Floor(Math.Min(y0, Math.Min(y1, y2))));
                int maxPy = Math.Min(size - 1, (int)Math.Ceiling(Math.Max(y0, Math.Max(y1, y2))));

                for (int py = minPy; py <= maxPy; py++) {
                    double cy = py + 0.5;
                    for (int px = minPx; px <= maxPx; px++) {
                        double cx = px + 0.5;
                        double w0 = ((x1 - cx)*(y2 - cy) - (x2 - cx)*(y1 - cy)) * invA;
                        double w1 = ((x2 - cx)*(y0 - cy) - (x0 - cx)*(y2 - cy)) * invA;
                        double w2 = 1.0 - w0 - w1;
                        if (w0 < -1e-4 || w1 < -1e-4 || w2 < -1e-4) continue;
                        double z = w0*z0 + w1*z1 + w2*z2;
                        int idx = py * size + px;
                        if (z <= zbuf[idx]) continue;

                        int argb = unchecked((int)0xFF8899AA);
                        if (tArr != null) {
                            double uu = w0*u0 + w1*u1 + w2*u2;
                            double vv = w0*v0 + w1*v1 + w2*v2;
                            int txi = Math.Max(0, Math.Min(tw - 1, (int)Math.Floor(uu * tw / 16.0)));
                            int tyi = Math.Max(0, Math.Min(th - 1, (int)Math.Floor(vv * th / 16.0)));
                            argb = tArr[tyi * tw + txi];
                            if (((argb >> 24) & 0xFF) < 128) continue;
                        }
                        int r = Math.Min(255, Math.Max(0, (int)Math.Round(((argb >> 16) & 0xFF) * shade)));
                        int g = Math.Min(255, Math.Max(0, (int)Math.Round(((argb >> 8) & 0xFF) * shade)));
                        int b = Math.Min(255, Math.Max(0, (int)Math.Round((argb & 0xFF) * shade)));
                        zbuf[idx] = z;
                        cbuf[idx] = (255 << 24) | (r << 16) | (g << 8) | b;
                    }
                }
            }
        }
        var bmp = new Bitmap(size, size, PixelFormat.Format32bppArgb);
        var bd = bmp.LockBits(new Rectangle(0, 0, size, size), ImageLockMode.WriteOnly, PixelFormat.Format32bppArgb);
        System.Runtime.InteropServices.Marshal.Copy(cbuf, 0, bd.Scan0, cbuf.Length);
        bmp.UnlockBits(bd);
        return bmp;
    }
}
"@
Add-Type -TypeDefinition $cs -ReferencedAssemblies System.Drawing

$loadedTex = @{}
function Load-Quads([string[]]$rels) {
    $quads = New-Object 'System.Collections.Generic.List[McExactGuiRenderer+Quad]'
    foreach ($rel in $rels) {
        $jp = Join-Path $modelRoot (($rel -replace '/', '\') + ".json")
        if (-not (Test-Path $jp)) { continue }
        $model = Get-Content $jp -Raw | ConvertFrom-Json
        $texMap = @{}
        if ($model.textures) {
            foreach ($p in $model.textures.PSObject.Properties) { $texMap[$p.Name] = [string]$p.Value }
        }
        foreach ($el in $model.elements) {
            $x0 = [double]$el.from[0]; $y0 = [double]$el.from[1]; $z0 = [double]$el.from[2]
            $x1 = [double]$el.to[0];   $y1 = [double]$el.to[1];   $z1 = [double]$el.to[2]
            $hasRot = ($null -ne $el.rotation)
            $isEuler = ($hasRot -and $null -eq $el.rotation.axis)
            $ang = if ($hasRot -and -not $isEuler) { [double]$el.rotation.angle } else { 0.0 }
            $axis = if ($hasRot -and -not $isEuler) { [string]$el.rotation.axis } else { "y" }
            $rxDeg = if ($isEuler -and $null -ne $el.rotation.x) { [double]$el.rotation.x } else { 0.0 }
            $ryDeg = if ($isEuler -and $null -ne $el.rotation.y) { [double]$el.rotation.y } else { 0.0 }
            $rzDeg = if ($isEuler -and $null -ne $el.rotation.z) { [double]$el.rotation.z } else { 0.0 }
            $orig = if ($hasRot) { New-Object McExactGuiRenderer+Vec3 ([double]$el.rotation.origin[0], [double]$el.rotation.origin[1], [double]$el.rotation.origin[2]) } else { New-Object McExactGuiRenderer+Vec3 (0,0,0) }
            $emissive = ($null -ne $el.light_emission -and [int]$el.light_emission -ge 8)
            if (-not $el.faces) { continue }
            foreach ($fp in $el.faces.PSObject.Properties) {
                $dir = $fp.Name; $f = $fp.Value
                $uv = if ($f.uv) { @([double]$f.uv[0], [double]$f.uv[1], [double]$f.uv[2], [double]$f.uv[3]) } else { @(0.0, 0.0, 16.0, 16.0) }
                $u0=$uv[0]; $v0=$uv[1]; $u1=$uv[2]; $v1=$uv[3]
                $verts = switch ($dir) {
                    "north" { @( (New-Object McExactGuiRenderer+Vec3 ($x1,$y1,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x0,$y1,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x0,$y0,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y0,$z0)) ) }
                    "south" { @( (New-Object McExactGuiRenderer+Vec3 ($x0,$y1,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y1,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y0,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x0,$y0,$z1)) ) }
                    "west"  { @( (New-Object McExactGuiRenderer+Vec3 ($x0,$y1,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x0,$y1,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x0,$y0,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x0,$y0,$z0)) ) }
                    "east"  { @( (New-Object McExactGuiRenderer+Vec3 ($x1,$y1,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y1,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y0,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y0,$z1)) ) }
                    "up"    { @( (New-Object McExactGuiRenderer+Vec3 ($x0,$y1,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y1,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y1,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x0,$y1,$z1)) ) }
                    "down"  { @( (New-Object McExactGuiRenderer+Vec3 ($x0,$y0,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y0,$z1)), (New-Object McExactGuiRenderer+Vec3 ($x1,$y0,$z0)), (New-Object McExactGuiRenderer+Vec3 ($x0,$y0,$z0)) ) }
                }
                if (-not $verts) { continue }
                $q = New-Object McExactGuiRenderer+Quad
                for ($i = 0; $i -lt 4; $i++) {
                    if ($isEuler) { $q.V[$i] = [McExactGuiRenderer]::RotElemEuler($verts[$i], $orig, $rxDeg, $ryDeg, $rzDeg) }
                    elseif ($hasRot) { $q.V[$i] = [McExactGuiRenderer]::RotElemAxis($verts[$i], $orig, $axis, $ang) }
                    else { $q.V[$i] = $verts[$i] }
                }
                $us = @($u0, $u1, $u1, $u0); $vs = @($v0, $v0, $v1, $v1)
                $rotSteps = if ($f.rotation) { ([int]$f.rotation / 90) % 4 } else { 0 }
                for ($i = 0; $i -lt 4; $i++) {
                    $si = ($i + 4 - $rotSteps) % 4
                    $q.U[$i] = $us[$si]; $q.VT[$i] = $vs[$si]
                }
                $cur = [string]$f.texture; $guard = 0
                while ($cur -and $cur.StartsWith("#") -and $guard -lt 6) {
                    $k = $cur.Substring(1)
                    if ($texMap.ContainsKey($k)) { $cur = $texMap[$k] } else { break }
                    $guard++
                }
                if ($cur) {
                    if (-not $loadedTex.ContainsKey($cur)) {
                        $r2 = $cur -replace '^tomyen:', '' -replace '^minecraft:', ''
                        $p2 = Join-Path $texRoot (($r2 -replace '/', '\') + ".png")
                        $loadedTex[$cur] = if (Test-Path $p2) { [System.Drawing.Bitmap]::FromFile($p2) } else { $null }
                    }
                    $q.Tex = $loadedTex[$cur]
                }
                $q.Emissive = $emissive
                $quads.Add($q)
            }
        }
    }
    return $quads
}

$idleComposites = @{
    "grave_auger"            = @("grave_auger","grave_auger_spin_0")
    "hand_drill"             = @("hand_drill","hand_drill_spin_0")
    "hand_crank_drill"       = @("hand_crank_drill","hand_crank_drill_spin_0")
    "steel_drill"            = @("steel_drill","steel_drill_spin_0")
    "tungsten_carbide_drill" = @("tungsten_carbide_drill","tungsten_carbide_drill_spin_0")
    "star_drill"             = @("star_drill","star_drill_spin_0")
    "minigun"                = @("minigun","minigun_barrels_0")
    "trombone"               = @("trombone","trombone_slide_4")
    "soul_vacuum"            = @("soul_vacuum_0")
    "hogfire_gun_mount"      = @("hogfire_gun_mount_icon")
    "barbel_lash"            = @("barbel_lash")
    "dual_mode_hook_shooter" = @("dual_mode_hook_shooter_grapple")
    "switch_glaive"          = @("switch_glaive_glaive")
}

$all95 = @(
    'akm','anchor_cannon','antler_pike','apothecary_injector','auto_smelt_drill','awp','backwards_bow',
    'barbel_lash','bass_cannon','blunderbuss','cave_flare_launcher','chum_cannon','coin_toss_pistol',
    'compute_drone','cryo_foam_cannon','data_linker','deepfake_mask','drone_controller',
    'dual_mode_hook_shooter','feather_duster','fish_fish_fish','fish_gun','flamethrower',
    'flamethrower_wand','flare_gun','galil','glacier_pike','glock','gnome_lance','gpu_blade',
    'grave_auger','grave_harvester_scythe','gravity_well_flail','hand_crank_drill','hand_drill',
    'harpoon_gun','harpoon_hookshot','hexed_rod','hogfire_gun_mount','holy_ray','junk_repeater',
    'laser_rifle','leaf_blower','leaf_vacuum','lever_action','leviathan_blade','m1911','m249','m4',
    'mac10','magnet_blade','minigun','moonblade','mp5','nail_gun','orbital_scanner','pipe_pistol',
    'pipe_rifle','piston_pilebunker','platform_foam_gun','pocket_vault_relay','pogo_lance',
    'pufferblade','railgun','ray_gun','remington_870','revolver_357','rpg7','sawed_off',
    'seven_handled_sword','shrimp_pistol','siphon_beam','slag_breaker_maul','slide_hammer',
    'slingshot','smart_homing_bow','smart_lock_swarm_pod','snub_revolver','soul_gale','soul_vacuum',
    'spas12','star_cleaver','star_drill','steel_drill','switch_glaive','swordfish_sword',
    'tectonic_saw_axe','tesla_arc_welder','thermal_saw_disc','tpu_blade','trombone',
    'tungsten_carbide_drill','turret_briefcase','tuskaxe','whiskerline_rod'
)

$cols = 10
$rows = [int][Math]::Ceiling($all95.Count / $cols)
$cellW = 112
$cellH = 112
$slotSz = 80
$W = 24 + $cols * $cellW + 24
$H = 64 + $rows * $cellH + 20

$canvas = New-Object System.Drawing.Bitmap($W, $H, [System.Drawing.Imaging.PixelFormat]::Format32bppArgb)
$g = [System.Drawing.Graphics]::FromImage($canvas)
$g.Clear([System.Drawing.Color]::FromArgb(24, 27, 34))
$g.TextRenderingHint = [System.Drawing.Text.TextRenderingHint]::ClearTypeGridFit

$fTitle = New-Object System.Drawing.Font("Segoe UI", 15, [System.Drawing.FontStyle]::Bold)
$fLbl   = New-Object System.Drawing.Font("Segoe UI", 7.5, [System.Drawing.FontStyle]::Bold)
$brWhite = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::White)
$brDark  = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(55,55,55))
$brLight = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(255,255,255))
$brSlot  = New-Object System.Drawing.SolidBrush([System.Drawing.Color]::FromArgb(139,139,139))

$g.DrawString("All 95 Framed 3D GUI Items — Exact Minecraft 26.3 ItemTransform Simulation", $fTitle, $brWhite, 24, 18)

for ($i = 0; $i -lt $all95.Count; $i++) {
    $name = $all95[$i]
    [string[]]$rels = if ($idleComposites.ContainsKey($name)) { $idleComposites[$name] } else { ,$name }
    $primJson = Get-Content (Join-Path $modelRoot ($rels[0] + ".json")) -Raw | ConvertFrom-Json
    $gui = $primJson.display.gui
    $rx = [double]$gui.rotation[0]; $ry = [double]$gui.rotation[1]; $rz = [double]$gui.rotation[2]
    $tx = [double]$gui.translation[0]; $ty = [double]$gui.translation[1]; $tz = [double]$gui.translation[2]
    $scX = [double]$gui.scale[0]; $scY = [double]$gui.scale[1]; $scZ = [double]$gui.scale[2]

    $quads = Load-Quads $rels
    $bmp = [McExactGuiRenderer]::RenderMcGui($quads, 72, $rx, $ry, $rz, $tx, $ty, $tz, $scX, $scY, $scZ)

    $col = $i % $cols
    $row = [int][Math]::Floor($i / $cols)
    $x = 24 + $col * $cellW + 16
    $y = 64 + $row * $cellH

    # MC Slot
    $g.FillRectangle($brDark,  $x, $y, $slotSz, $slotSz)
    $g.FillRectangle($brLight, ($x+4), ($y+4), ($slotSz-4), ($slotSz-4))
    $g.FillRectangle($brSlot,  ($x+4), ($y+4), ($slotSz-8), ($slotSz-8))
    $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::NearestNeighbor
    $g.DrawImage($bmp, (New-Object System.Drawing.Rectangle(($x+4), ($y+4), 72, 72)))
    $bmp.Dispose()

    $shortName = if ($name.Length -gt 16) { $name.Substring(0, 15) + ".." } else { $name }
    $g.DrawString($shortName, $fLbl, $brWhite, ($x - 6), ($y + $slotSz + 4))
}

$out = "$art\verify_all95_framed_3d.png"
$canvas.Save($out, [System.Drawing.Imaging.ImageFormat]::Png)
$g.Dispose(); $canvas.Dispose()
foreach ($b in $loadedTex.Values) { if ($b) { $b.Dispose() } }
Write-Host "Saved $out ($W x $H)"
