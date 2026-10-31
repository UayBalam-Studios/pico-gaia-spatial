<!-- pico-cli:plugin-context:pico-spatial-agentic-tools:start -->
@./PICO-SPATIAL-AGENTIC-TOOLS.AGENTS.md
<!-- pico-cli:plugin-context:pico-spatial-agentic-tools:end -->

<!-- pico-cli:plugin-context:pico-general-agentic-tools:start -->
@./PICO-GENERAL-AGENTIC-TOOLS.AGENTS.md
<!-- pico-cli:plugin-context:pico-general-agentic-tools:end -->

# Gaia

Project: Gaia. A homestead planner for PICO OS 6 that you use in your own yard: through passthrough, place life-size beds, coops, trees, fences and tanks on the real ground, map the property line by walking it, measure, see the items' sun shadows, and open an Amazon search link to buy each one. Two site markers (world anchors when available) put the plan back in place on every visit; PlannerWindow is the indoor companion, with a 3D preview of the plan (or a 2D map) from Phase 6. Full spec: docs/PRD.md. Progress: docs/PROGRESS.md. Evidence: docs/evidence/. UI references: docs/ui/ (start with docs/ui/README.md).

Log tag: Gaia

## Stack (recorded in Phase 0, 2026-10-30)
| Item | Version |
| --- | --- |
| PICO CLI | 0.6.1, public npm `@picoxr/pico-cli`, installed globally under /opt/homebrew |
| PICO Spatial SDK | BOM `com.pico.spatial:bom` 6.1.9 (planar template 6.1). This is the version the PRD was researched against |
| PICO development knowledge | 6.1 (agent-vault 6.1.2 in ~/Library/PICO/sdk/6.1/agent-vault), project-local setup, region `us`. Served by the `pico-dev-knowledge` MCP (`query_graph`, `graph_stats`, `switch_workspace`); the docs, API reference, samples and experience notes are plain files under `spatial/` there |
| PICO plugins | pico-spatial-agentic-tools 0.6.1 and pico-general-agentic-tools 0.1.1 (local scope) |
| Kotlin / AGP / Gradle wrapper | 2.1.20 / 8.13.2 / 8.13 (from the template) |
| compileSdk / minSdk / targetSdk | 35 / 35 / 35 |
| ABI filters | arm64-v8a |
| JVM target | 11 (`:app` and `:core`) |
| JDK for Gradle | primer-cli's JDK 21.0.12 at `~/.pico/primer-cli/jdk/jdk-21.0.12.1+1/Contents/Home`. This Mac has no system Java and shells don't set JAVA_HOME, so each Gradle command sets it |
| Android SDK | `~/Library/Android/sdk` (platform 35, build-tools 35.0.0 and 37.0.0). `pico-cli project create` wrote it to local.properties |
| Jetpack Compose + PICO Spatial UI | From the spatial BOM: `com.pico.spatial.ui:platform`, `foundation` and `design`, plus `com.pico.spatial.core:core`, `com.pico.spatial.sense:sense` and `com.pico.spatial.tracking:tracking` |
| JUnit | 4.13.2 (template); `:core` uses the same |
| Emulator image | AVD `Pico_Emulator_6_1`, bundle 6.1.0 (arm64-v8a, API 36), in ~/.pico/avd. The adb id is `emulator-5554`. Other PICO projects on this Mac share it |
| Spatial Editor | 6.1.7 |
| Headset | PICO Space Pro, PICO OS 6. OS build and display refresh rate: <recorded by the human> |
| Controllers for testing | <recorded by the human> |
| Headset power and carrying while walking | <recorded by the human> |
| Python | 3.14.6 (Homebrew, PEP 668-managed) as `python3` |
| Pillow | Not installed. Deferred to Phase 5, the only phase that needs it; `pip install --user` fails on this Python, so Phase 5 asks the human to choose `brew install pillow` or a git-ignored venv |

**Window size unit: dp.** The generated manifest sets `pico.spatial.windowcontainer.defaultsize.unit` to `dp`; the only other value is `meters`. At runtime the template's 1080x640 window logs `size(2160, 1280, 1280)` at density 320, so 2 px per dp.

Mixed-reality probe answers (YAW_SIGN, UPPER_LIMB_MODE, MINIMIZE_OK, Stage origin and forward, HMD pose space, recenter event, TAP_SPACE, DRAG_MODE, ground-pinch error by distance and input, DOCK_DP_PER_M, PREVIEW_MODE, WINDOW_DP_PER_M, PREVIEW_DEPTH_M, PREVIEW_ATTACH, PREVIEW_BG, ANCHORS_AVAILABLE, ANCHOR_PERSIST, ANCHOR_TRANSFORM_LIVE, GROUND_MODE, TRACKING_STATE_AVAILABLE, tracking range and drift, LIGHT_MODE, FLIP_V, WINDING_CCW, ITEM_HOVER, FADE_MODE, BUY_FROM_STAGE, STAGE_FADE, required permissions, intent flags, mesh threading, the outdoor go/no-go): <recorded in Phase 1>. Indoor probe answers (PICKER_AVAILABLE, EXPORT_MODE, KEY_EVENTS): <recorded in Phase 6>.

## Emulator support (knowledge base 6.1; Phase 1's probes confirm at runtime)
No knowledge base page confirms Mixed Stages, world anchors, plane tracking or HMD tracking on the emulator. None of them is on the unsupported list in `spatial-toolkit_pico-emulator_understand-the-differences-between-the-pico-emulator-and-the-actual-device.md` (the differences doc). The "pico-conjure" notes are that project's runtime records on the same bundle, on a Windows host, not knowledge base facts or Gaia results. If a probe fails here, D-33 and R-11 apply: the headless garden host and fakes drive the same code, and acceptance is on the headset.

| Capability | What's known |
| --- | --- |
| Stages in the Mixed style | Not on the unsupported list. pico-conjure: a Mixed Stage opens with the emulator's simulated room behind it |
| Passthrough | No real camera feed. The emulator has no physical passthrough cameras (`spatial-ml_troubleshooting.md`), and the differences doc lists Video Seethrough as unsupported for the Unity and Unreal SDKs; its Spatial SDK list doesn't mention it |
| World anchors | Not on the unsupported list; they need Full Space (`spatial-sdk_environmental-awareness-(mixed-reality)_spatial-anchor.md`). pico-conjure: create, load and remove work, and anchors survive an app restart |
| Plane tracking | Not on the unsupported list; it needs Full Space (`spatial-sdk_environmental-awareness-(mixed-reality)_plane-detection.md`). pico-conjure: the simulated room delivers about 57 planes |
| HMD tracking | Not on the unsupported list; it needs Full Space (`spatial-sdk_tracking_hmd-tracking.md`). pico-conjure: tracking starts, and the head stays fixed at y 1.65 m |
| Spatial gestures | Supported. Eye-hand or controller simulation with the mouse; in eye-hand mode the hand can't move along z, so move the camera instead. Settings → Labs → Hand Tracking uses the Mac's camera and supports every Spatial SDK gesture (`spatial-toolkit_pico-emulator_hand-tracking.md`). Poke isn't supported |
| Browser | Resolves. `https://www.amazon.com.mx` → `com.picoxr.browser/com.google.android.apps.chrome.IntentDispatcher` (checked 2026-10-30) |
| Document picker | Resolves. `OPEN_DOCUMENT` with `*/*` → `com.android.documentsui/.picker.PickActivity` (checked 2026-10-30) |
| Not supported | Body and object tracking, SpatialML (other pages say basic support, with no camera, depth or microphone input), 8K and HEVC video, high-definition UI rendering, foveated rendering. Lower resolution and a smaller FOV than the headset |

## Scaffold
- **`pico-cli project create` options (0.6.1).**
  - Required: `--name`, `--package` and `--template`. Spatial templates are `planar`, `volumetric` and `stage`; Unity templates are `PICOSpatial`, `OpenXR` and `PICOXR`.
  - Optional:
    - `--dir`: defaults to the current directory.
    - `--sdk-type`: `spatial` or `unity`; defaults to the platform in `.pico-env.json`.
    - `--sdk`: overrides the SDK version.
    - `--force`: overwrites an existing Gradle project.
- **How this project was created.** `pico-cli project create --template planar --name Gaia --package com.uaybalam.gaia --sdk-type spatial --dir ../gaia-scaffold` (template 6.1, SDK 6.1.9). Its contents were moved into the repo root and the sibling folder removed.
- **Entry chain:**
  - `platform/SpatialApplication.kt` is the Application. It emits `app_started`, then calls `launch(::mainApp)`. Phase 1 renames it `GaiaApp` (§5.2).
  - `platform/LaunchActivity.kt` (`SpatialLaunchActivity`) is the launcher.
  - `Main.kt` holds `mainApp`: `DefaultWindowContainer` with `PicoTheme { HomePage() }`. `content/HomePage.kt` is the template's empty page.
- **Launcher window meta-data (the template's, until Phase 1):**
  - id `YourPlanarWindowContainer`
  - style `1` (Planar)
  - `1080x640` dp
  - resizetype `1` (ContentMinSize)
  - resizerestriction `0`
  - worldscaletype `1` (Dynamic)
  - captionbar `0`
  - materialbackground `1`
- **Template sample asset:** `app/src/main/assets/box.usdz` (unused).
- **Modules:** `:app` (Android) and `:core` (pure Kotlin JVM through `org.jetbrains.kotlin.jvm` at the pinned Kotlin version, with JUnit from the version catalog).
- **Files `pico-cli setup` manages aren't tracked:** `.pico/`, `.pico-env.json`, `.claude/settings*.json`, `.claude/skills/` and `.claude/hooks/`. On a fresh clone, run setup first (docs/PROGRESS.md, Part A, has the command).

## Commands
Run every command from the repo root. pico-cli 0.6.1 takes the space form (`group cmd`) in `--help`; each command below was checked with `--help`.

**Gradle.** Prefix each Gradle command with `JAVA_HOME="$HOME/.pico/primer-cli/jdk/jdk-21.0.12.1+1/Contents/Home"`.
- Build: `./gradlew :app:assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest :core:test`
- Lint: `./gradlew :app:lintDebug`

**Environment check.** `pico-cli doctor --agent-tool claude-code --platform spatial --format json`. pico-cli 0.6.1 has no `--project` flag, so run it from the repo root. Knowledge: `pico-cli knowledge doctor --format json`.

**Tools.**
- Models (Phase 5): `python3 tools/gen_models.py --catalog app/src/main/assets/catalog/catalog.json --out app/src/main/assets` · `python3 tools/gen_models.py --self-test`
- Reference check: `shasum -a 256 docs/ui/web-planner/farm.js` → `26849de01dd09383b0c00b620b9efd8d53ee847e52ebfa1e93274577b1b3eca4`

**Emulator.** Other projects share it, and their windows may be open on it. Don't stop the emulator or another project's app unless the human asks.
- Health: `pico-cli emulator doctor --format json` · `pico-cli emulator status --format json`
- Start: `pico-cli emulator start --avd Pico_Emulator_6_1 --format json -y`. It waits for boot.
- Stop: `pico-cli emulator stop`

**App on the emulator or device.** Pass `-d <device>` to pick one; `pico-cli shell` and `pico-cli log` take `--device <id>`.
- Install: `pico-cli app install app/build/outputs/apk/debug/app-debug.apk --replace`
- Launch: `pico-cli app launch com.uaybalam.gaia --activity .platform.LaunchActivity`
- Stop: `pico-cli app stop com.uaybalam.gaia`
- **Logs.**
  - App log: `pico-cli app logcat -p com.uaybalam.gaia -n 0`. Add `-l E` for errors and `-C` to clear the buffer first. `-p` filters by the running app's PID.
  - Events only: `pico-cli log -t Gaia -n 0`.
  - Crashes: `pico-cli log -b crash -n 0`. The buffer covers every app, so filter for `com.uaybalam.gaia`.
- Crash watch: `pico-cli app watch-crash com.uaybalam.gaia --monitor-timeout <seconds>`. Add `--start --activity .platform.LaunchActivity` to launch first.
- Screenshot: `pico-cli capture screenshot -o docs/evidence/phase-N/<name>.png`. On the emulator it captures the fixed camera's view, 2160×2158, including any other app's windows. `--spatial --size <WIDTHxHEIGHT>` is for the headset: the emulator's `screencap` rejects `--spatial`.
- Recording: `pico-cli capture record -o docs/evidence/phase-N/<name>.mp4 -t <seconds>`
- Profiler: `pico-cli perf doctor` · `pico-cli perf session|trace|live|daemon` (options from `--help`). Its dependencies aren't installed; `pico-cli perf doctor install --all` installs them (ask the human first).
- Shell: `pico-cli shell "<command>"`. Never use `input tap` for spatial containers. `pico-cli adb:shell` is a hidden alias that also works. Avoid `pico-cli device:shell`: it dropped the arguments to `getprop` and listed every property.
- Debug input (debug builds, from Phase 1): `pico-cli shell "am broadcast -a com.uaybalam.gaia.DEBUG -p com.uaybalam.gaia --es cmd <cmd> --es arg '<value>'"`. docs/PRD.md writes this as "DBG <cmd> [arg]".

## Rules
- Work one phase at a time. Stop at the end of each phase and wait for the human.
- The PICO Spatial SDK is pre-1.0. Confirm every SDK API in the PICO knowledge base for the pinned version before using it. Stop and report if it's missing. Never use APIs from Meta's Spatial SDK, Android XR (Jetpack XR), or visionOS.
- Don't add dependencies, change toolchain or SDK versions, or add permissions unless the current phase says to.
- Domain logic lives in pure Kotlin with JVM unit tests. ViewModels expose StateFlow. Composables stay as stateless as possible.
- Use Spatial UI components and PicoTheme tokens before writing custom composables. No color or size literals outside the theme and config files.
- Asset loading, I/O, and ML run off the main thread. SDK calls that must run on the main thread stay there.
- Every tunable number lives in a config object.
- Every acceptance-relevant state change logs "Gaia EVT <event_name> key=value" through the Log wrapper.
- Never hand-edit PICO Spatial Editor scene files unless the PICO docs mark the format as text-editable.
- Placeholder assets use the PH_ prefix.
- Secrets go in local.properties or environment variables, never in source.
- Project-specific:
  - All plan math is in plan meters (doubles) in `:core`; units are display-only. Stage-space values (ground hits, HMD samples, anchor poses, planes) cross into `:core` once, through `AlignMath` (TECH-12).
  - The garden is a Mixed Stage opened only by "Go to garden" after the outdoor checklist. Leave garden is always on the dock. Nothing is head-locked except notices of ≤ 6 s, and nothing is drawn in the sky.
  - Garden editing waits until the plan is aligned and has both site markers. Anchors are named `gaia:<planId>:A|B`; exports never contain anchor ids.
  - No network code, no WebView for Amazon pages, no GPS, no location permission, no camera access. Buy links are Amazon search URLs from `AmazonLinkBuilder`, opened through `LinkOpener` (from the garden, after leaving it unless `BUY_FROM_STAGE = DIRECT`); `ASSOCIATE_TAG` stays empty unless docs/PROGRESS.md records Amazon's written approval.
  - Prices are estimates from `catalog.json`, always labeled "Est.", never called Amazon prices.
  - EVT lines never contain latitude or longitude (`debug_cmd` redacts `location` arguments); exports strip the location unless "Include location" is on.
  - Indices in EVT lines (`i`, `j`, `edge`, `index`) are 0-based like `:core`; DBG corner, edge, link, pin and snapshot numbers are 1-based, and the UI letters corners A, B, C ….
  - Item models come only from `tools/gen_models.py`; `docs/ui/web-planner/farm.js` is a read-only reference.
  - Before building or changing a screen, pane, dock panel or garden overlay, open its mockup in docs/ui/mockups/ (§6.6); the PRD's numbers win over the pixels, and DBG `fixture_plan mockup` loads the mockups' plan for side-by-side screenshots.
  - Positions, sizes and rotations shown to the user are in the site frame (FR-42); stored coordinates stay in the plan frame.
  - Emulator checks drive the real gesture and intent paths through DBG; the headless garden host and every fake live in the debug source set only.

Definition of done: the app builds, unit tests pass, it installs and launches on the emulator without a crash or ANR, the evidence is saved, docs/PROGRESS.md is updated, and the human checklist is printed.
