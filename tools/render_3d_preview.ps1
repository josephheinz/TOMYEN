param(
    [Parameter(Mandatory=$true)][string]$ModelJson,
    [Parameter(Mandatory=$true)][string]$TextureRoot,
    [Parameter(Mandatory=$true)][string]$OutPng,
    [int]$Size = 512,
    [double]$YawDeg = 38.0,
    [double]$PitchDeg = 26.0
)

Add-Type -AssemblyName System.Drawing

$cs = @"
using System;
using System.Collections.Generic;
using System.Drawing;
using System.Drawing.Imaging;

public class McIsoRenderer {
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
        public double Shade;
        public bool Emissive;
    }

    public static Vec3 RotAxis(Vec3 p, Vec3 orig, string axis, double deg) {
        if (Math.Abs(deg) < 1e-6) return p;
        double rad = deg * Math.PI / 180.0;
        double c = Math.Cos(rad), s = Math.Sin(rad);
        double x = p.X - orig.X, y = p.Y - orig.Y, z = p.Z - orig.Z;
        double rx = x, ry = y, rz = z;
        if (axis == "x") { ry = y*c - z*s; rz = y*s + z*c; }
        else if (axis == "y") { rx = x*c + z*s; rz = -x*s + z*c; }
        else if (axis == "z") { rx = x*c - y*s; ry = x*s + y*c; }
        return new Vec3(rx + orig.X, ry + orig.Y, rz + orig.Z);
    }

    public static Vec3 RotEuler(Vec3 p, Vec3 orig, double rxDeg, double ryDeg, double rzDeg) {
        Vec3 q = RotAxis(p, orig, "x", rxDeg);
        q = RotAxis(q, orig, "y", ryDeg);
        return RotAxis(q, orig, "z", rzDeg);
    }

    public static void Render(List<Quad> quads, int size, double yawDeg, double pitchDeg, string outPath) {
        // Compute world bounding sphere
        double minX=1e9, minY=1e9, minZ=1e9, maxX=-1e9, maxY=-1e9, maxZ=-1e9;
        foreach (var q in quads) {
            for (int i = 0; i < 4; i++) {
                var v = q.V[i];
                if (v.X < minX) minX = v.X; if (v.X > maxX) maxX = v.X;
                if (v.Y < minY) minY = v.Y; if (v.Y > maxY) maxY = v.Y;
                if (v.Z < minZ) minZ = v.Z; if (v.Z > maxZ) maxZ = v.Z;
            }
        }
        if (quads.Count == 0) { minX=0; minY=0; minZ=0; maxX=16; maxY=16; maxZ=16; }
        Vec3 center = new Vec3((minX+maxX)*0.5, (minY+maxY)*0.5, (minZ+maxZ)*0.5);

        double yaw = yawDeg * Math.PI / 180.0;
        double pitch = pitchDeg * Math.PI / 180.0;
        // Camera looks from (+sin(yaw)*cos(pitch), +sin(pitch), -cos(yaw)*cos(pitch)) toward center (front=-Z visible!)
        Vec3 camDir = new Vec3(Math.Sin(yaw)*Math.Cos(pitch), Math.Sin(pitch), -Math.Cos(yaw)*Math.Cos(pitch)).Norm();
        Vec3 worldUp = new Vec3(0, 1, 0);
        Vec3 camRight = Vec3.Cross(worldUp, camDir).Norm();
        Vec3 camUp = Vec3.Cross(camDir, camRight).Norm();
        Vec3 lightDir = new Vec3(0.45, 0.82, -0.55).Norm();

        // Project all vertices to find tight orthographic framing
        double pMinX=1e9, pMaxX=-1e9, pMinY=1e9, pMaxY=-1e9;
        foreach (var q in quads) {
            for (int i = 0; i < 4; i++) {
                Vec3 rel = q.V[i] - center;
                double px = Vec3.Dot(rel, camRight);
                double py = Vec3.Dot(rel, camUp);
                if (px < pMinX) pMinX = px; if (px > pMaxX) pMaxX = px;
                if (py < pMinY) pMinY = py; if (py > pMaxY) pMaxY = py;
            }
        }
        double span = Math.Max(Math.Max(pMaxX - pMinX, pMaxY - pMinY), 2.0);
        double scale = (size * 0.80) / span;
        double midX = (pMinX + pMaxX) * 0.5;
        double midY = (pMinY + pMaxY) * 0.5;

        double[] zbuf = new double[size * size];
        for (int i = 0; i < zbuf.Length; i++) zbuf[i] = -1e18;
        int[] cbuf = new int[size * size];
        int bgCol = unchecked((int)0xFF1E222A);
        for (int i = 0; i < cbuf.Length; i++) cbuf[i] = bgCol;

        // Pre-cache texture pixel arrays
        var texCache = new Dictionary<Bitmap, int[]>();
        var texW = new Dictionary<Bitmap, int>();
        var texH = new Dictionary<Bitmap, int>();

        foreach (var q in quads) {
            if (q.Tex != null && !texCache.ContainsKey(q.Tex)) {
                int w = q.Tex.Width, h = q.Tex.Height;
                int[] arr = new int[w * h];
                for (int ty = 0; ty < h; ty++)
                    for (int tx = 0; tx < w; tx++)
                        arr[ty * w + tx] = q.Tex.GetPixel(tx, ty).ToArgb();
                texCache[q.Tex] = arr; texW[q.Tex] = w; texH[q.Tex] = h;
            }
            Vec3 n = Vec3.Cross(q.V[1] - q.V[0], q.V[2] - q.V[0]).Norm();
            double ndl = Math.Abs(Vec3.Dot(n, lightDir));
            double shade = q.Emissive ? 1.0 : (0.58 + 0.42 * ndl);

            double[] sx = new double[4], sy = new double[4], sz = new double[4];
            for (int i = 0; i < 4; i++) {
                Vec3 rel = q.V[i] - center;
                sx[i] = size * 0.5 + (Vec3.Dot(rel, camRight) - midX) * scale;
                sy[i] = size * 0.5 - (Vec3.Dot(rel, camUp) - midY) * scale;
                sz[i] = Vec3.Dot(rel, camDir);
            }
            // Rasterize 2 triangles: (0,1,2) and (0,2,3)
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
                            int tx = Math.Max(0, Math.Min(tw - 1, (int)Math.Floor(uu * tw / 16.0)));
                            int ty = Math.Max(0, Math.Min(th - 1, (int)Math.Floor(vv * th / 16.0)));
                            argb = tArr[ty * tw + tx];
                            int a = (argb >> 24) & 0xFF;
                            if (a < 128) continue;
                        }
                        int r = Math.Min(255, (int)(((argb >> 16) & 0xFF) * shade));
                        int g = Math.Min(255, (int)(((argb >> 8) & 0xFF) * shade));
                        int b = Math.Min(255, (int)((argb & 0xFF) * shade));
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
        bmp.Save(outPath, ImageFormat.Png);
        bmp.Dispose();
    }
}
"@

if (-not ("McIsoRenderer" -as [type])) {
    Add-Type -TypeDefinition $cs -ReferencedAssemblies System.Drawing
}

$model = Get-Content $ModelJson -Raw | ConvertFrom-Json
$texMap = @{}
if ($model.textures) {
    foreach ($p in $model.textures.PSObject.Properties) {
        $texMap[$p.Name] = [string]$p.Value
    }
}

$loadedBitmaps = @{}
function Resolve-Tex([string]$ref) {
    $cur = $ref
    $guard = 0
    while ($cur -and $cur.StartsWith("#") -and $guard -lt 6) {
        $k = $cur.Substring(1)
        if ($texMap.ContainsKey($k)) { $cur = $texMap[$k] } else { break }
        $guard++
    }
    if (-not $cur) { return $null }
    if ($loadedBitmaps.ContainsKey($cur)) { return $loadedBitmaps[$cur] }
    $rel = $cur -replace '^tomyen:', '' -replace '^minecraft:', ''
    $p = Join-Path $TextureRoot (($rel -replace '/', '\') + ".png")
    if (Test-Path $p) {
        $bmp = [System.Drawing.Bitmap]::FromFile($p)
        $loadedBitmaps[$cur] = $bmp
        return $bmp
    }
    $loadedBitmaps[$cur] = $null
    return $null
}

$quads = New-Object 'System.Collections.Generic.List[McIsoRenderer+Quad]'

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
    $orig = if ($hasRot) { New-Object McIsoRenderer+Vec3 ([double]$el.rotation.origin[0], [double]$el.rotation.origin[1], [double]$el.rotation.origin[2]) } else { New-Object McIsoRenderer+Vec3 (0,0,0) }
    $emissive = ($null -ne $el.light_emission -and [int]$el.light_emission -ge 8)

    if (-not $el.faces) { continue }
    foreach ($fp in $el.faces.PSObject.Properties) {
        $dir = $fp.Name
        $f = $fp.Value
        $uv = if ($f.uv) { @([double]$f.uv[0], [double]$f.uv[1], [double]$f.uv[2], [double]$f.uv[3]) } else { @(0.0, 0.0, 16.0, 16.0) }
        $u0 = $uv[0]; $v0 = $uv[1]; $u1 = $uv[2]; $v1 = $uv[3]
        $verts = $null
        switch ($dir) {
            "north" { $verts = @( (New-Object McIsoRenderer+Vec3 ($x1,$y1,$z0)), (New-Object McIsoRenderer+Vec3 ($x0,$y1,$z0)), (New-Object McIsoRenderer+Vec3 ($x0,$y0,$z0)), (New-Object McIsoRenderer+Vec3 ($x1,$y0,$z0)) ) }
            "south" { $verts = @( (New-Object McIsoRenderer+Vec3 ($x0,$y1,$z1)), (New-Object McIsoRenderer+Vec3 ($x1,$y1,$z1)), (New-Object McIsoRenderer+Vec3 ($x1,$y0,$z1)), (New-Object McIsoRenderer+Vec3 ($x0,$y0,$z1)) ) }
            "west"  { $verts = @( (New-Object McIsoRenderer+Vec3 ($x0,$y1,$z0)), (New-Object McIsoRenderer+Vec3 ($x0,$y1,$z1)), (New-Object McIsoRenderer+Vec3 ($x0,$y0,$z1)), (New-Object McIsoRenderer+Vec3 ($x0,$y0,$z0)) ) }
            "east"  { $verts = @( (New-Object McIsoRenderer+Vec3 ($x1,$y1,$z1)), (New-Object McIsoRenderer+Vec3 ($x1,$y1,$z0)), (New-Object McIsoRenderer+Vec3 ($x1,$y0,$z0)), (New-Object McIsoRenderer+Vec3 ($x1,$y0,$z1)) ) }
            "up"    { $verts = @( (New-Object McIsoRenderer+Vec3 ($x0,$y1,$z0)), (New-Object McIsoRenderer+Vec3 ($x1,$y1,$z0)), (New-Object McIsoRenderer+Vec3 ($x1,$y1,$z1)), (New-Object McIsoRenderer+Vec3 ($x0,$y1,$z1)) ) }
            "down"  { $verts = @( (New-Object McIsoRenderer+Vec3 ($x0,$y0,$z1)), (New-Object McIsoRenderer+Vec3 ($x1,$y0,$z1)), (New-Object McIsoRenderer+Vec3 ($x1,$y0,$z0)), (New-Object McIsoRenderer+Vec3 ($x0,$y0,$z0)) ) }
        }
        if (-not $verts) { continue }
        $q = New-Object McIsoRenderer+Quad
        for ($i = 0; $i -lt 4; $i++) {
            if ($isEuler) { $q.V[$i] = [McIsoRenderer]::RotEuler($verts[$i], $orig, $rxDeg, $ryDeg, $rzDeg) }
            elseif ($hasRot) { $q.V[$i] = [McIsoRenderer]::RotAxis($verts[$i], $orig, $axis, $ang) }
            else { $q.V[$i] = $verts[$i] }
        }
        $us = @($u0, $u1, $u1, $u0)
        $vs = @($v0, $v0, $v1, $v1)
        $rotSteps = if ($f.rotation) { ([int]$f.rotation / 90) % 4 } else { 0 }
        for ($i = 0; $i -lt 4; $i++) {
            $si = ($i + 4 - $rotSteps) % 4
            $q.U[$i] = $us[$si]
            $q.VT[$i] = $vs[$si]
        }
        $q.Tex = Resolve-Tex ([string]$f.texture)
        $q.Emissive = $emissive
        $quads.Add($q)
    }
}

$outParent = Split-Path -Parent $OutPng
if ($outParent -and -not (Test-Path $outParent)) { New-Item -ItemType Directory -Force -Path $outParent | Out-Null }
[McIsoRenderer]::Render($quads, $Size, $YawDeg, $PitchDeg, $OutPng)
foreach ($b in $loadedBitmaps.Values) { if ($b) { $b.Dispose() } }
Write-Host "Rendered $OutPng ($($quads.Count) faces)"
