# Tripo → Blender → Gaia

This is how a Tripo model replaces an item's generated model. sergio-nnz agreed to the exception on 2026-11-03; the rule is in CLAUDE.md, "Asset pipeline: Tripo → Blender → Gaia". Each asset gets its own `feature/technomancer/<id>` branch and PR (CLAUDE.md, "Working together").

## 1. Write the prompt
Start from:
- the item's row in `app/src/main/assets/catalog/catalog.json`: `name`, `desc`, `footprintW`, `footprintD`, `heightM`, `swatch`;
- its current model, in `app/src/main/assets/thumbs/<id>.png`;
- Gaia's look, in `docs/ui/01_…04_` and `docs/ui/mockups/`: low-poly, chunky, flat colors.

**Prompt template:**

> A `<item>` for a home garden: `<main parts, materials and colors>`. About `<W>` m wide, `<D>` m deep and `<H>` m tall. Stylized low-poly, simple chunky readable shapes, clean flat matte colors, no fine detail. A single object, upright and centered, its front facing the viewer, standing directly on the ground with nothing under it. No base, pedestal, ground plane or background objects. No people or animals. No text, logos, labels or brand marks.

**Negative prompt,** where Tripo offers one:

> text, logo, watermark, label, brand, base, pedestal, platform, ground, terrain, grass patch, multiple objects, people, animals, photorealistic, high detail, noisy texture

**Example,** for `tomato` (0.6 × 0.6 × 1.1 m, swatch `#e2543a`):

> A staked tomato plant for a home garden: a bushy green plant tied to a single wooden stake, with a few clusters of round red tomatoes. About 0.6 m wide, 0.6 m deep and 1.1 m tall. Stylized low-poly, …

**Rules:**
- Use the catalog's real sizes.
- Never name a brand or product. Assets carry no other brand's name, icon or image (CLAUDE.md).
- Describe one object. Fences, paths and other runs are built from segments, so prompt one segment.

## 2. Generate it in Tripo
Setting names vary between Tripo versions.
- **Mode:** Text to 3D. When text misses the look, use Image to 3D with a reference picture.
- **Mesh:** triangles, as GLB. Quad output comes back as FBX, so don't use it.
- **Smart Low Poly:** on, with a face limit of 2,000–3,000. Tripo accepts 500–20,000 there, and Gaia's limit is 3,000 (PERF-07). It suits simple subjects best. If it fails, generate a standard mesh and decimate it in Blender.
- **Texture:** on, because its colors are used to pick palette colors. PBR off.
- **Candidates:** make a few and pick the one that reads best from 2–5 m away.

**Record each asset** in `design/source/models/<id>/tripo.md` (it's tracked):
- the prompt and the negative prompt;
- the mode and settings, and the Tripo version;
- the date, and which candidate was picked.

**Keep the downloaded GLB outside the repo,** because the repo has no Git LFS. On the Windows machine it goes in `D:\Freelance\PICO_XR_SpatialApps\08_Gaia\Assets\<id>\<id>_tripo.glb`, with the `.blend` beside it.

## 3. Finish it in Blender
Start Blender with Gaia's bridge (CLAUDE.md, "Asset pipeline"). The `blender` MCP then drives it on port 9878.
- **Import and apply.** Import the GLB and apply its transforms.
- **Size and pivot.**
  - Gaia's models are in meters, with Y up.
  - The pivot is at the bottom center: the lowest point is at y = 0, centered on x and z. `app/src/main/assets/models/meta.json` shows each model's bounds.
  - Scale the model to the catalog's `footprintW` × `footprintD` × `heightM`.
  - Match the facing of the model it replaces: compare the bounds and the thumbnail.
- **Triangles.** Decimate to at most 3,000 triangles while keeping the silhouette.
- **Colors.**
  - Gaia's models carry no textures of their own. Each vertex's UV points into the shared `palette.png`, and glass parts, such as greenhouse panes, use the glass submesh.
  - Sample the Tripo texture down to one color per part, and snap it to the nearest palette swatch.
  - A color the palette doesn't have is a palette change, which affects every model, so ask first.

## 4. Bring it into the repo
**The override mechanism isn't built yet.** The first Tripo asset's branch adds it to `tools/` and updates this section and CLAUDE.md. The plan:
- export the finished mesh to `tools/models/overrides/<id>.<format>`;
- `gen_models.py` uses it in place of the factory, and still writes the `.gmesh`, the `meta.json` entry and the thumbnail.

**Then:**
1. Run `gen_models.py --self-test`, `tools/check_catalog.py`, the unit tests (`testDebugUnitTest :core:test`) and `:app:lintDebug`.
2. On Windows, a regeneration rewrites some untouched models with tiny differences in their normals. Commit only the changed model's files and `git restore` the rest (CLAUDE.md, "TechnomancerDev's Windows machine").
3. On the emulator, check the thumbnail, the 3D preview and the garden (docs/maintenance.md, "Adding a catalog item", step 4).
4. Record it in docs/PROGRESS.md, and open the PR as CLAUDE.md describes.
