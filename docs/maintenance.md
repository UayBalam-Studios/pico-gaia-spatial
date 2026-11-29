# Gaia — Maintenance

How to keep Gaia's catalog, buy links, models and release builds right between versions. Commands run from the repo root; Gradle commands need the `JAVA_HOME` prefix from CLAUDE.md.

## The catalog editor
A local web page for the catalog and its 3D models: names, notes, descriptions, groups, kinds, sizes, scale, swatches, prices, buy-link terms, and each item's model, either the built-in procedural one or a GLB with its own textures.

- **Start it** on the Mac, from the repo root:

  ```bash
  tools/.venv/bin/python3 tools/catalog_editor.py --open
  ```

  - It serves http://127.0.0.1:8770/ to this computer only (`--port` picks another port).
  - Nothing it does reaches the network, and nothing of it ships in the APK.
  - Ctrl+C stops it. The draft stays in `tools/out/editor/` (git-ignored) for next time.
- **Edit.** Changes save to the draft as you type; nothing in the repo changes until Publish.
  - Details: every catalog field, with the app's FR-01 checks shown under each one.
  - Model: built-in, or drop a `.glb` (or a `.gltf` with its data embedded).
    - FBX, USDZ, Draco and meshopt files go through Blender first: File → Export → glTF 2.0 (.glb), with compression off.
    - Set the scale (or **Fit to catalog height**), turn the model so its front faces +Z, pick the atlas size, and say what each material draws as: solid, Gaia's glass, see-through, or hidden.
    - Then **Use the model's size** fits the catalog's footprint and height to the model, or adjust them by hand.
    - Fill in the credit and license.
  - The 3D view draws exactly what the app will: the built `.gmesh` and atlases inside the catalog box, next to a 1.75 m person.
  - Checks: every problem, the differences from PRD §6.3, and the numbers.
    - Triangles, draw calls, texture memory and APK bytes are information only: there's no cap, by the human's choice.
    - The 3D preview still shows boxes past 250,000 triangles in a plan, and the garden still uses boxes past 25 m.
- **Publish.**
  - It validates everything, rebuilds the changed models through `gen_models.py`, and checks every model. If anything fails, nothing is written.
  - Then it writes the GLBs to `design/models/`, `design/models/sources.json`, `catalog.json`, and the app's models, atlases, thumbnails and `meta.json`.
  - Review the result with `git diff`, and commit it like any change.
- **Record a content pass** when the published catalog differs from PRD §6.3.
  - The editor offers it after Publish, or it's on the Checks tab.
  - It appends a line with the catalog's SHA-256 under "Content passes" in docs/PROGRESS.md, which `tools/check_catalog.py` and the release checks accept.
  - Any later edit changes the SHA-256, so record again after the last content change before a release.
- **Then build and check:**
  - `./gradlew :app:assembleDebug testDebugUnitTest :core:test`;
  - install, and look at each new model in the garden and the 3D preview (DBG `arm <id>`, then a ground pinch, or the Add pane);
  - watch the log for `model_failed` and `model_texture_ready`.
- **Saved plans refer to items by id.**
  - Removing an item hides its items in users' saved plans (they come back if the id returns), and plans imported from a file drop them.
  - Ids can't be renamed.
  - The fence panel (`fencepanel`) can't be removed or change kind, because "Fence this edge" uses it and its width is the panel length (FR-19). The gate (`fence`) must stay kind FENCE too, so a gate among panels doesn't warn.
- **Tests.**
  - The logic tests compute with a frozen copy of §6.3's catalog (`core/src/test/resources/catalog/catalog_6_3.json`), so a content pass doesn't break them.
  - The asset tests (`CatalogCodecTest`'s shipped-catalog test, `ModelMetaTest`, `GmeshCodecTest`, `OverlayLimitsTest`) check that whatever ships agrees with itself.
  - The tools' own tests: `tools/.venv/bin/python3 -m unittest discover -s tools/tests -t tools`.
- **Credits.**
  - An imported model's credit, license and source URL live in `design/models/sources.json`; `check_catalog.py` notes any that are missing.
  - Before a release with imported models, list them in `docs/store/attribution.md`. The About text names no model source (since 1.1.5).
- **Big files.** GitHub refuses files over 100 MB and warns over 50 MB, so the editor caps uploads at 95 MB. Shrink textures in Blender if needed: the atlas is at most 2048 px anyway.

## Prices and search terms, per region
- **Where they live:** `app/src/main/assets/catalog/catalog.json`. Edit them in the catalog editor, which keeps the file's layout.
  - Prices are whole units in `price.MXN`, `price.USD` and `price.GBP`. The editor's D-19 button derives USD and GBP from MXN.
  - Each buy link has `label` (the US search term), `termEs` (Mexico) and, optionally, `termEnGb` (the UK; without it the UK uses `label`).
- **They're estimates.** The app always labels them "Est." and never calls them Amazon prices (D-19, OQ-06).
- **After any edit:**
  - Run `python3 -I tools/check_catalog.py`. It compares the file with PRD §6.3 and prints every difference.
  - A deliberate content pass changes the numbers on purpose. Record it with the catalog editor: the release checks accept the catalog when it matches §6.3 or a content pass that records its SHA-256.
  - Then run `./gradlew :core:test`.
- **Adding a region:**
  - a `Region` row with its Amazon domain, currency and search-term column;
  - a blank `LinkConfig.ASSOCIATE_TAG` entry (`LinkConfigTest` fails without one);
  - its prices in every catalog row;
  - its store-name string (`store_name_*`).

## Before each release: spot-check the buy links
- **Every region, every type.** In each region (Settings, or DBG `region MX|US|UK` in a debug build), open each type's buy links from PlannerWindow's Item pane, or with DBG `select <n>` then `link <i>`.
- **What to confirm:**
  - each search page loads and shows relevant results;
  - the URL has no `tag=`.
- **Record** the date and any term you changed in docs/PROGRESS.md.
- **Associate tags stay blank** unless docs/PROGRESS.md records Amazon's written approval (D-18, OQ-04).

## Adding a catalog item
1. **In the catalog editor:** **+ Add item**, with a permanent id (3–16 lowercase letters). Upload its GLB in the Model tab, fill in every field, and Publish.
2. **A procedural model instead** (rare now):
   - Write its factory in `tools/models/homestead_factories.py` and add it to `FACTORIES`. `docs/ui/web-planner/farm.js` stays read-only.
   - Give it a `{"source": "factory", "seed": …}` entry in `design/models/sources.json`. Any unused seed works, and it never changes afterwards.
   - Run `tools/.venv/bin/python3 tools/gen_models.py`, then `--self-test`.
3. **Its words in the other languages:** add the item to `app/src/main/assets/catalog/text_es.json` and `text_zh.json`: `name`, `note`, `desc`, and one entry in `links` per buy link. The editor doesn't write these. Without them the app shows English there, `check_catalog.py` prints a NOTE, and `CatalogTextTest` fails. Reword them too when an item's English changes: nothing notices that.
4. **Records:** record the content pass (the editor does it), and run the unit tests and `tools/check_catalog.py`.
5. **On the emulator:** check the new model's thumbnail, the 3D preview and the garden.

## Languages
English (`res/values`), Spanish as spoken in Mexico (`res/values-es`) and Simplified Chinese (`res/values-zh`), since 2026-11-29.
- **A new or changed string** goes in all three `strings.xml` files, with the same placeholders. `StringTablesTest` and lint (`MissingTranslation`) fail without it. A string that's the same everywhere is `translatable="false"` in `values` only.
- **Plurals:** Spanish has `one`, `many` and `other`; Chinese has `other` only.
- **Spanish runs longer.** Where a string sits in a fixed width (the rail's 72 dp, the 88 dp action cells, chips, half-row buttons), keep it near the English's length and look at it on a device.
- **The terms** to keep the same: garden = jardín / 庭院, dock = tablero / 控制台, plan = plan / 方案, item = elemento / 物品, boundary = límite / 边界, corner = esquina / 角点, marker = marcador / 基准点, pin = pin / 图钉, plot = terreno / 地块, anchor = ancla / 锚点, pinch = pellizcar / 捏合, controller = control / 手柄, headset = visor / 头显.
- **A name a string quotes** ("Colocar aquí", "场地") must match that button's own string.
- **Another language** takes: a `values-<xx>/strings.xml` with its `language_tag`; a row in `AppLanguage`, its label in `SettingsPane.languageLabel` and its name in `values/strings.xml`; a `text_<xx>.json`; a row in `res/xml/locales_config.xml`; and the language in `localeFilters` (`app/build.gradle.kts`). `StringTablesTest` and `CatalogTextTest` list the languages they check.

## Regenerating models and fixtures
- **Models:**
  - `gen_models.py` is deterministic, and it writes only files whose content changed. So a re-run with no change to a factory, a GLB, `sources.json` or a `modelScale` leaves git clean, and a diff after a re-run means one of them changed.
  - Factory seeds are pinned in `sources.json`, so reordering the catalog changes no model.
  - `--only <ids>` rebuilds just those items.
  - The import probe (`tools/models/probe_glb.py`) checks the importer and the app's textured materials end to end on the emulator: point an item at it in a scratch branch, publish, build, and look.
- **Test fixtures:**
  - The plan fixtures in `core/src/test/resources/plan/` and the import files in `core/src/test/resources/import/` are written by hand from PRD §6.8.
  - `app/src/debug/assets/fixtures/mockup_homestead.json` must stay a byte-for-byte copy of `core/src/test/resources/plan/mockup_homestead.json`.
  - After a plan-format change, update the fixtures, the debug copy and `docs/schema/gaia-plan-v1.schema.json` together.
- **The app icon:**
  - `tools/.venv/bin/python3 tools/gen_icon.py --out design/icon --launcher app/src/main/res --previews docs/evidence/app-icon`, and `--self-test --launcher app/src/main/res`. Every shape, color and position is a constant at the top of the script, and the output is byte-identical on a rerun.
  - `--launcher` writes the flat icon (`icon_store.png`) as the APK's launcher icon, `app/src/main/res/mipmap-xxxhdpi/ic_spatial_launcher.png`. The APK has no layered icon, so it doesn't depend on the headset's icon service, which needs a network. Rerun it after any change to the icon. App Identity Configurator (Android Studio → PICO → Tools → Manual) could add a layered icon later; it writes the SDF files too.
  - Upload the same three layers to the console by hand, and `icon_store.png` as the store icon.

## When the PICO Spatial SDK version changes
- **Probes:**
  - rerun the Phase 1 probes (the table in CLAUDE.md) on the emulator, then on the headset;
  - update each answer that changes in `PlatformConfig` and CLAUDE.md.
- **Release notes:** read the knowledge base's release notes for renamed or removed APIs, and confirm every API Gaia uses for the new version.
- **Release checks:** `bash tools/release_checks.sh` on a fresh release build. In particular, check that:
  - the merged manifest still has no `pico.spatial.use_experimental_api`. `com.pico.spatial.ui:design` 6.1.9 adds it, and Gaia's main manifest removes it, because PICO's store review rejects apps that have it;
  - no new permission arrived with the SDK's libraries.
- **Pass:** a full emulator pass, then the headset checklist in docs/PROGRESS.md.

## Release builds
- **The release key.**
  - Make it once, and keep it safe and backed up: PICO requires every update to be signed with the same key.

    ```bash
    "$JAVA_HOME/bin/keytool" -genkeypair -v -keystore ~/keys/gaia-release.jks -alias gaia -keyalg RSA -keysize 4096 -validity 10000
    ```

  - Keystores (`*.jks`, `*.keystore`) are git-ignored, and passwords never go in the repo.
- **Signing (TECH-10):** set `GAIA_KEYSTORE_PATH`, `GAIA_KEYSTORE_PASSWORD`, `GAIA_KEY_ALIAS` and `GAIA_KEY_PASSWORD` in the shell that runs Gradle. Without all four, `assembleRelease` warns and signs with the debug key, which is fine for the emulator and never for the store.
- **Build:** `./gradlew :app:assembleRelease` makes `app/build/outputs/apk/release/app-release.apk`.
- **Check:** `bash tools/release_checks.sh app/build/outputs/apk/release/app-release.apk`. For a store build it must end with "Result: 0 failed" and print no debug-key NOTE.
- **Version:**
  - Raise `versionCode`, and `versionName` when users should see a new number, in `app/build.gradle.kts` before every upload.
  - PICO wants each build's code higher than every earlier upload's, with the same package name and the same signature.
- **Upload:**
  - an APK of at most 3 GB, 64-bit only (Gaia ships `arm64-v8a`);
  - leave App Hardening off, because it can't be turned off once it's on;
  - Character Support: Mixed Reality and Hand Tracking.
- **Installing over a debug build.** A device with a debug build can't take a release-key build over it, because the signatures differ. `pico-cli app uninstall com.uaybalam.gaia` removes the debug build first, and **deletes its saved plans**: export any plan worth keeping first.
