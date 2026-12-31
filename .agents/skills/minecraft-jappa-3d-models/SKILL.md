---
name: minecraft-jappa-3d-models
description: >-
  Repeatable, Helium-subagent-ready workflow for remodeling and retexturing Minecraft 3D item and
  block models using Nano Banana 3-view concept art turnarounds, sculpted 22.5/45-degree voxel
  geometry, strict 2.000 px/voxel (0 mixels, 0 stretch) 128x128 Mojang Jappa texture atlases,
  automated UV/angle auditing, and standalone isometric preview verification.
---

# Minecraft Jappa 3D Model & Texture Remake Skill

An explicit, self-contained workflow for upgrading blocky/programmer-art Minecraft 3D items and blocks into **Mojang Jappa / Create-mod-tier 3D models** with **0 mixels, 0 stretched pixels, sculpted angles, and painterly textures**.

## Non-Negotiable Quality & Technical Rules

1. **Concept Art First (Nano Banana Turnaround):**
   - Before writing geometry, invoke `image-generator` to generate a **3-view Minecraft 3D model concept turnaround** (3/4 hero view, front orthographic, side profile) on a dark slate `#1e222a` background in authentic Mojang Jappa / Create-mod pixel-art 3D style (NOT realistic CGI).
   - Save the concept image as PNG under `docs/art-overhaul/concepts/models/<id>.png`.
2. **Strict `2.000 px/voxel` Zero-Mixel UV Standard (`128×128` Atlas):**
   - Every element's `from`→`to` dimensions MUST be exact multiples of **`0.5` voxels** (`0.5, 1.0, 1.5, 2.0, ...`), because at `2.000 px/voxel` (`128×128` PNG where `16 UV units = 128 px`, so `1 UV unit = 8 px`), **`0.5` voxel = `1` exact atlas pixel**!
   - Every face UV MUST have pixel dimensions `uwPx == faceWidth * 2` and `uhPx == faceHeight * 2` (or swapped if `"rotation": 90` / `270`).
   - Run `Audit-Model` (from `tools/jappa_3d_helpers.ps1`). **0 violations is mandatory** — never accept stretched UVs or mixels.
3. **Sculpted Geometry & Valid Minecraft Rotations:**
   - Do NOT stack plain axis-aligned bricks! Use intentional `±22.5°` and `±45°` rotations (chamfered corners, angled braces/gussets, tapered noses/visored profiles, octagonal cylinders built from 4× rotated slabs, angled handles/fins).
   - Allowed `rotation.angle` values ONLY: `-45, -22.5, 0, 22.5, 45`.
   - **CRITICAL Rotation Handedness in Minecraft Java Block Format (model facing North `-Z`, camera at `-Z` looking `+Z`):**
     - `axis: "x"`, **`+angle`** tilts TOP (`+Y`) **BACKWARD (`+Z`)** and back (`+Z`) **DOWN (`-Y`)**.
     - `axis: "x"`, **`-angle`** tilts TOP (`+Y`) **FORWARD (`-Z`)** and back (`+Z`) **UP (`+Y`)** (use `-22.5` for swept-up back fins!).
     - `axis: "y"`, **`+angle`** on Left wing (`x < 8`, `Δx < 0`) wraps **BACKWARD (`+Z`)**; **`-angle`** on Right wing (`x > 8`, `Δx > 0`) wraps **BACKWARD (`+Z`)**.
   - Prevent z-fighting on overlapping rotated cubes using tiny negative inflate (`-inflate (-0.008)` in `Make-Elem`).
4. **Authentic Mojang Jappa Texturing (Zero Harsh Black Borders, Zero Static Noise):**
   - Dot-source `C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1` and use `Paint-JappaPlate`, `Paint-Screen`, `Paint-GlowCore`, `Paint-Vents`, plus hand-placed pixel details (rivets, seams, dial needles, vents, lenses, notches).
   - Use **5-tone hue-shifted palettes** (cool indigo-slate shadows, airy steel highlights, warm copper/brass accents).
   - Use **soft 1-step edge bevels** + **subtle baked Ambient Occlusion (`-aoBottom $true` / `-aoTop $true`)** at real contact joints — NEVER wrap every cube face in a harsh solid black border!
5. **Preserve In-Game Compatibility (Blockstates, Renderers & Display Transforms):**
   - Always inspect the existing `.json` (and any matching `*Renderer.java` / `blockstates/<id>.json`) BEFORE editing!
   - Keep existing `display` transforms (or gently refine them) and keep exact `BlockEntityRenderer` clearance heights (e.g., anvil bed height, open stamping/display bay, rotating shaft anchor).
   - For multi-state blocks (`_off` / `_on` / `_lit` / `_alert` / `_glitch` / `_open` / `_closed`), generate **ALL state variant JSONs** sharing the exact same upgraded geometry while swapping emissive/lit texture regions (`light_emission: 12..15` on active screens/cores/flames) or moving hinged parts (`_open` vs `_closed`)!
   - Never break existing multi-part animated gunsmith mount points verified by `tools/check_gunsmith_attachments.py`.

## Step-by-Step Procedure (Helium Subagent Playbook)

### Step 1 — Inspect Existing Model & Constraints
1. Read `docs/art-overhaul/before/models/<type>/<id>.json` (and all sibling state variants in `catalog.json`).
2. Check `src/main/resources/assets/tomyen/blockstates/<id>.json` (for blocks) and grep `src/client/java` for `<id>` to check for any `BlockEntityRenderer` height/clearance requirements.
3. Render the existing **Before** model preview if not already rendered:
   ```powershell
   powershell -ExecutionPolicy Bypass -File "C:\Users\unima\github\TOMYEN\tools\render_3d_preview.ps1" `
     -ModelJson "C:\Users\unima\github\TOMYEN\docs\art-overhaul\before\models\<type>\<primary>.json" `
     -TextureRoot "C:\Users\unima\github\TOMYEN\docs\art-overhaul\before\textures" `
     -OutPng "C:\Users\unima\github\TOMYEN\docs\art-overhaul\renders\before\<id>.png" `
     -Size 512 -YawDeg 38 -PitchDeg 26
   ```

### Step 2 — Generate Concept Art Turnaround via `image-generator`
Invoke `image-generator` with a clear prompt requesting a **3-view Minecraft 3D model turnaround** (Isometric 3/4 hero view, Front view, Side profile) on `#1e222a` dark slate in **Mojang Jappa / Create-mod pixel-art 3D style**, explicitly stating any functional clearance (open bay, mount face, wearable fit).
Copy/convert the returned `.jpg` to PNG at:
`C:\Users\unima\github\TOMYEN\docs\art-overhaul\concepts\models\<id>.png`
Then inspect it with `read_file`!

### Step 3 — Write Builder Script & Paint `128×128` Atlas (`2.000 px/voxel`)
Write a standalone PowerShell script in `C:\Users\unima\github\TOMYEN\tools\models\build_<id>.ps1` that:
1. Dot-sources `C:\Users\unima\github\TOMYEN\tools\jappa_3d_helpers.ps1`.
2. Creates a `128×128` atlas (`New-Atlas 128 128`) and paints every material region with `Paint-JappaPlate` / `Paint-Screen` / `Paint-Vents` / `Paint-GlowCore` + bespoke pixel details matching the concept art.
3. Saves the atlas to `src/main/resources/assets/tomyen/textures/<type>/<id>_atlas.png` (and `<id>_on_atlas.png` if lit/active states need distinct glowing panels, or pack both off/on strips in the same `128×128` atlas!).
4. Constructs all `0.5`-voxel-aligned sculpted elements via `Make-Elem` + `Make-UV`.
5. Calls `Audit-Model $model "<id>"` (**MUST pass with 0 violations!**).
6. Writes the updated model JSON(s) to `src/main/resources/assets/tomyen/models/<type>/<file>.json`.

### Step 4 — Render & Visually Inspect Before Accepting
Render the **After** model from **two angles** (Hero 3/4 at `YawDeg 38, PitchDeg 26` and Side/Back at `YawDeg -45, PitchDeg 22`):
```powershell
powershell -ExecutionPolicy Bypass -File "C:\Users\unima\github\TOMYEN\tools\render_3d_preview.ps1" `
  -ModelJson "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\models\<type>\<primary>.json" `
  -TextureRoot "C:\Users\unima\github\TOMYEN\src\main\resources\assets\tomyen\textures" `
  -OutPng "C:\Users\unima\github\TOMYEN\docs\art-overhaul\renders\after\<id>.png" `
  -Size 512 -YawDeg 38 -PitchDeg 26
```
Inspect BOTH `docs/art-overhaul/concepts/models/<id>.png` and `docs/art-overhaul/renders/after/<id>.png` with `read_file`!
Check for:
- Flipped rotation angles (wings flaring outward instead of wrapping back, inverted slopes)
- Floating parts or unintended gaps between connected cubes
- Clipping or z-fighting
- Strong faithful silhouette & crisp Mojang Jappa texture readability

Fix any issues immediately and re-render until it matches the concept art cleanly!
