# Gaia — Maintenance

How to keep Gaia's catalog, buy links, models and release builds right between versions. Commands run from the repo root; Gradle commands need the `JAVA_HOME` prefix from CLAUDE.md.

## Prices and search terms, per region
- **Where they live:** `app/src/main/assets/catalog/catalog.json`.
  - Prices are whole units in `price.MXN`, `price.USD` and `price.GBP`.
  - Each buy link has `label` (the US search term), `termEs` (Mexico) and, optionally, `termEnGb` (the UK; without it the UK uses `label`).
- **They're estimates.** The app always labels them "Est." and never calls them Amazon prices (D-19, OQ-06).
- **After any edit:**
  - Run `python3 -I tools/check_catalog.py`. It compares the file with PRD §6.3 and prints every difference.
  - A deliberate content pass changes the numbers on purpose. Record it in docs/PROGRESS.md: the release checks accept the catalog when it matches §6.3 or a recorded content pass.
  - Then run `./gradlew :core:test`. `CatalogCodecTest` checks the item count and order.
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
1. **The catalog row:** add it to `catalog.json` in its group's place, with every field the others have. Containers also carry `insetM` and `surfaceY`.
2. **The model:**
   - Write its factory in `tools/models/homestead_factories.py` (new items) or `tools/models/web_factories.py` (ports of `docs/ui/web-planner/farm.js`, which stays read-only), and add it to that file's `FACTORIES`.
   - Run `tools/.venv/bin/python3 tools/gen_models.py --catalog app/src/main/assets/catalog/catalog.json --out app/src/main/assets`, then `--self-test`.
   - Each model stays at or under 3,000 triangles (PERF-07).
3. **Records and tests:**
   - add the row to PRD §6.3, or record it in docs/PROGRESS.md;
   - update `CatalogCodecTest`'s count;
   - run the unit tests and `tools/check_catalog.py`.
4. **On the emulator:** check the new model's thumbnail, the 3D preview and the garden.

## Regenerating models and fixtures
- **Models:** `gen_models.py` is deterministic. A re-run with no factory change leaves git clean, so a diff after a re-run means a factory or the catalog changed.
- **Test fixtures:**
  - The plan fixtures in `core/src/test/resources/plan/` and the import files in `core/src/test/resources/import/` are written by hand from PRD §6.8.
  - `app/src/debug/assets/fixtures/mockup_homestead.json` must stay a byte-for-byte copy of `core/src/test/resources/plan/mockup_homestead.json`.
  - After a plan-format change, update the fixtures, the debug copy and `docs/schema/gaia-plan-v1.schema.json` together.
- **The placeholder icon:**
  - `tools/.venv/bin/python3 tools/gen_icon.py --out design/icon`, and `--self-test`.
  - The studio's art replaces it. App Identity Configurator (Android Studio → PICO → Tools) writes the layers, the SDF files and the flat icon into `app/src/main/res`.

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

## Replacing a generated model with a Tripo model (added 2026-11-03)
sergio-nnz agreed on 2026-11-03 that an item's model may come from Tripo, finished in Blender, in place of its factory.
- **Where it's written down.** The rule is in CLAUDE.md, "Asset pipeline: Tripo → Blender → Gaia". The steps, the prompt template and the Blender settings are in docs/assets/tripo-pipeline.md.
- **What stays the same.** The override still goes through `gen_models.py`, so the triangle limit, the palette, `meta.json` and the thumbnails work as for any other model. Steps 3 and 4 of "Adding a catalog item" apply unchanged.
