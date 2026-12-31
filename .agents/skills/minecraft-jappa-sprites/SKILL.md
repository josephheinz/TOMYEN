---
name: minecraft-jappa-sprites
description: >-
  Repeatable framework for generating authentic, Mojang Jappa-style 16x16 Minecraft item sprites
  using Nano Banana (image-generator) benchmarked against real vanilla 26.3 textures, then cleanly
  extracting, despilling, and extremum-preserving palette-quantizing them into transparent 16x16 PNGs.
  Use when creating new 2D Minecraft item textures or overhauling programmer-art item sprites.
---

# Minecraft Jappa-Style 16×16 Sprite Pipeline

A repeatable, battle-tested workflow for producing crisp **16×16 Mojang Jappa-style** item sprites that sit seamlessly next to vanilla Minecraft `iron_ingot`, `raw_copper`, `coal`, `bucket`, and `slime_ball` — avoiding both JPEG static/noise AND flat low-contrast cartoon blocks.

## Golden Rules (Measured Directly from Official Vanilla 26.3 Textures)

1. **8–10 unique colors per material** (`iron_ingot` = 8, `gold_ingot` = 8, `raw_iron` = 8, `bucket` = 8, `netherite_ingot` = 10, `slime_ball` = 9). Never flatten to 4–5 washed-out tones, and never leave 30+ noisy JPEG pixels.
2. **High luminance contrast (170–202 / 255):** Every metallic/glossy/mineral sprite must reach from **bright near-white specular highlights** on the top-left bevel ridge all the way down to **deep hue-shifted shadows** on the bottom-right underside.
3. **Value-shaded 1px outlines:** Lighter outline on the lit top-left edge, darkest tinted outline on the shadowed bottom-right edge — NEVER a uniform flat black border.
4. **Never overwrite 3D model UV atlases:** Before replacing any item texture in `assets/<modid>/textures/item/`, verify its model JSON (`assets/<modid>/models/item/<name>.json`) uses `"parent": "minecraft:item/generated"` or `"minecraft:item/handheld"`.
5. **Distinguishable silhouettes & hues:** Ingots, ores, and canisters must read differently from vanilla Iron/Gold/Copper at a glance (e.g. gunmetal blue Steel, ribbed/stepped frosty Aluminium, warm champagne Duralumin, recessed X-indent Jerrycans).

## Step-by-Step Procedure

### 1. Group Items into 3×3 (9 items) or 4×4 (16 items) Batches
- Use **4×4** for standard icons and **3×3** when items have intricate silhouettes (rings, chains, embossed canisters, coiled mats).
- Keep matching families on the **same sheet** (e.g., all 4 fuel canisters together, all 3 ingots together) so lighting angle and scale stay 100% consistent.

### 2. Generate the `#FF00FF` Chroma-Key Sheet via `image-generator`
Always instruct `image-generator` to inspect the bundled vanilla reference strip (`assets/vanilla_ref_strip.png` next to this `SKILL.md`) first, then generate on a **pure flat `#FF00FF` bright magenta background** with ZERO text, ZERO borders, ZERO slot frames, ZERO grid lines, and ZERO floor shadows.

Prompt template:
```text
First inspect the style reference image at <path-to-skill>/assets/vanilla_ref_strip.png
(real official Mojang Minecraft 26.3 16x16 item textures).

Match that EXACT Mojang Jappa 16x16 pixel-art rendering craft:
- Rich 8-to-10-color high-contrast value ramps per icon (NOT flat 4-color cartoon blocks,
  and NOT staticy random noise!).
- Punchy bright near-white specular highlights along top-left bevels, curved cylinders, and
  glossy surfaces (like vanilla bucket, iron_ingot, raw_iron, slime_ball).
- Deep hue-shifted shadows on bottom-right undersides and crevices.
- Value-shaded 1px outlines (lighter on top-left edge, darkest on bottom-right edge).

Generate a STRICT <Cols>x<Rows> grid sprite sheet on a completely flat, solid bright magenta
(#FF00FF) background with ZERO borders, ZERO boxes, ZERO text, ZERO grid lines, and ZERO shadows:

Row 1:
1. <Item Name> — <silhouette, material contrast, specular highlight, distinct from vanilla>
...
```

### 3. Extract Clean 16×16 Transparent PNGs with `extract_jappa_sprites.ps1`
Run the bundled extractor script (`scripts/extract_jappa_sprites.ps1`). It automatically performs:
- Flood-fill + enclosed-hole `#FF00FF` chroma-key removal
- 2-pass JPEG magenta fringe erosion + edge despill
- Aspect-preserving center-core macro-pixel sampling onto exact `16×16`
- **Extremum-preserving Jappa palette quantization** (pins brightest highlight & darkest shadow so contrast is NEVER flattened, while capping at 10 crisp shades to eliminate all JPEG noise!)
- Automatic **5× zoomed Before-vs-After contact sheet** generation

Example command (PowerShell 5.1):
```powershell
& "<path-to-skill>\scripts\extract_jappa_sprites.ps1" `
  -SheetPath "<generated_sheet.jpg>" `
  -OutDir "<staging_dir>" `
  -Names @("item_1","item_2",...,"item_16") `
  -Cols 4 -Rows 4 `
  -CompareAgainst "<mod_repo>\src\main\resources\assets\<modid>\textures\item" `
  -ComparisonOut "<comparison_preview.png>"
```

### 4. Visually Inspect Before Copying Into the Repo
- Always view `<comparison_preview.png>` with `read_file` at high resolution.
- Check every sprite for: clean silhouette, crisp specular pop, zero magenta residue, clear visual distinction from vanilla items, and preserved charm/detail.
- Re-run a targeted 3×3 refinement sheet for any individual sprite that misses the mark, then copy the approved PNGs from `<staging_dir>` into `src/main/resources/assets/<modid>/textures/item/`.
