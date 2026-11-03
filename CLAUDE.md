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
| kotlinx-serialization-json | 1.8.1 with serialization plugin 2.1.20 (Phase 2), in `:core` only, as `implementation`. 1.8.1 builds on Kotlin 2.1.20's stdlib; 1.9.0 moves to 2.2 |
| Emulator image | AVD `Pico_Emulator_6_1`, bundle 6.1.0 (arm64-v8a, API 36), in ~/.pico/avd. The adb id is `emulator-5554`. Other PICO projects on this Mac share it |
| Spatial Editor | 6.1.7 |
| Headset | PICO Space Pro, PICO OS 6. OS build and display refresh rate: <recorded by the human> |
| Controllers for testing | <recorded by the human> |
| Headset power and carrying while walking | <recorded by the human> |
| Python | 3.14.6 (Homebrew, PEP 668-managed) as `python3` |
| Pillow | 13.0.0 in `tools/.venv`, git-ignored (the human's choice in Phase 5; `pip install --user` fails on this Python). Only `tools/gen_models.py` uses it. On a fresh clone: `python3 -m venv tools/.venv`, then `tools/.venv/bin/pip install -r tools/requirements.txt` |

**Window size unit: dp.** The generated manifest sets `pico.spatial.windowcontainer.defaultsize.unit` to `dp`; the only other value is `meters`. At runtime the template's 1080x640 window logs `size(2160, 1280, 1280)` at density 320, so 2 px per dp.

**Indoor probe answers (Phase 6, 2026-11-02, emulator only).**
- `PICKER_AVAILABLE` false: the system picker opens (`OPEN_DOCUMENT` → `com.android.documentsui/.picker.PickActivity`), but choosing a file needs a person, so it stays false until the human picks one in DBG `probe_picker` (OQ-03's fallback). DBG `picker fake` shows Import plan and Import boundary without it.
- `EXPORT_MODE` `MEDIASTORE`: `probe_export mode=mediastore ok=true`, with PNGs in `/sdcard/Pictures/Gaia/` and JSON in `/sdcard/Documents/Gaia/`. No permission is needed.
- `KEY_EVENTS` true: `input keyevent` and `input keycombination` reach PlannerWindow (`probe_key` for Esc, Delete, Backspace, R, the arrows and Ctrl+Z). A keyboard paired with the headset confirms.

## Mixed-reality probe answers (Phase 1, 2026-10-31)
**Emulator-only so far.** No headset was connected (R-12), so these come from the emulator (bundle 6.1.0), the knowledge base and the 6.1.9 jars. `PlatformConfig` (`GardenConfig` for `DRAG_MODE`) keeps the PRD's default wherever only the headset can answer. Three values differ, on evidence: `TAP_SPACE`, `FLIP_V` and `WINDOW_DP_PER_M`. Evidence is in docs/evidence/phase-1/. The last column is what the human device steps in docs/PROGRESS.md still have to settle.

**Phase 2 applied this table with no value changes,** because the human chose to stay on the emulator for now. Phase 2 is the first code to read `FADE_MODE`, `LIGHT_MODE`, `ITEM_HOVER` and `BUY_FROM_STAGE`, so both sides of each are built and the headset can flip them with a config change. A temporary flip of each on the Stage (`UNLIT_BAKED`, `ITEM_HOVER` true, `FADE_MODE` `OPACITY`, `BUY_FROM_STAGE` `DIRECT`) didn't crash.

**Phase 3 kept the same values,** including `ANCHORS_AVAILABLE = false` and `ANCHOR_TRANSFORM_LIVE = false`, so outside DBG `anchors real` a real build pinches the markers each visit until the headset's anchor probe says otherwise. On the emulator the real store creates, reloads after a force-stop and relaunch, and puts the plan back at the same transform (docs/evidence/phase-3/10_real_anchors.txt). A temporary flip of `ANCHOR_TRANSFORM_LIVE` gives `align_refreshed` (12_refresh.txt).

**Phase 4 kept the same values too.** It adds no new probe answer, but it leans on `TAP_SPACE` more than any phase before it: walked corners, moved corners, tape ends and pins all come from ground pinches, and no real pinch has run yet.

**Phase 5 kept the same values as well,** including `LIGHT_MODE = LIT_SHADOWS` and `GROUND_MODE = FLAT`. It's the first phase to show textured, lit models, so `FLIP_V`, `WINDING_CCW` and `LIGHT_MODE` carry more weight: the models' colors and faces look right on the emulator, and only the headset can judge them in daylight. `GROUND_MODE = FLAT` starts no plane tracking and hides the Detect ground row; DBG `ground_mode planes|fake` turns them on.

**Phase 6 kept these values and added two.** `PREVIEW_MODE` stays `MAP_2D`, so a release build shows the 2D map; both main areas are built, and DBG `preview_mode spatial|map|off` picks one on the emulator. A SpatialView doesn't clip its 3D content to its bounds, so the 3D preview now shows the diorama through a portal the main area's size (`PREVIEW_CLIP = PORTAL`, new), behind the window's surface, where the window doesn't clip it and `PREVIEW_DEPTH_M` no longer applies. The portal world's shadow map darkened a rectangle of the diorama, so the preview's light casts no shadows through it (`PORTAL_SHADOWS = false`, new; contact shadows stay). DBG `preview_clip none` brings back the unclipped diorama in front of the surface within `PREVIEW_DEPTH_M`.

**Phase 8 kept the same values, and added none.** It ran before Phase 7, at the human's choice.
- It changes no config value. The store copy follows what these values ship:
  - the 2D map (`PREVIEW_MODE = MAP_2D`);
  - markers pinched each visit (`ANCHORS_AVAILABLE` false);
  - no Import (`PICKER_AVAILABLE` false).
- When the headset flips one, update `docs/store/listing.md` and the capture plan.
- The release manifest has no permissions, no experimental-API flag and no backup. Rerun `tools/release_checks.sh` after any phase that touches the build.

**After Phase 8 (2026-11-03): `PREVIEW_MODE` is `SPATIAL_VIEW`, at the human's choice,** ahead of the headset's preview probe. Debug and release builds open on the 3D preview; DBG `preview_mode map` still shows the 2D map. If the headset shows pinches and drags don't reach the diorama through its portal (R-16), set `MAP_2D` back and restore the map wording in `docs/store/listing.md` and the capture plan.

| Answer | Config now | Known so far | The headset settles |
| --- | --- | --- | --- |
| `YAW_SIGN` | +1 | `frame_probe` advanced 155.01° in about 5 s; the fixed camera can't confirm the direction | Spin direction |
| `UPPER_LIMB_MODE` | `Visible` | Documented values: `Default`, `Visible`, `Hidden` | Real hands show over virtual content |
| `MINIMIZE_OK` | false | `window_minimized ok=true`, `window_restored ok=true when=before_close`. The API doc says minimize and restore work only while a Stage is open, so restore runs just before closing, and again after a close if it's still needed | What happens to PlannerWindow and other apps' windows |
| Stage origin and forward | n/a | Documented: the origin is at the soles of the user's feet (`spatial-sdk_environmental-awareness-(mixed-reality)_spatial-anchor.md`). Emulator at open: head (0, 1.65, −0.26), facing −Z, heading 270 (`probe_origin`, `dump_state`) | Origin under the feet; −Z at open |
| HMD pose space | n/a | Not Stage space until converted. As `spatial-sdk_tracking_hmd-tracking.md` shows, `ProviderHmdPoseSource` converts with the root's `convertPositionFrom(pose.position, null)` and `convertRotationFrom`. The first sample after `start()` is all zeros and counts as no data | — |
| Recenter event | n/a | None documented, so `RecenterDetector` is the only path. `hmd_jump` → `recenter_detected dpos=1.00 dyaw=30.00` | Whether a real recenter fires it |
| `TAP_SPACE` | `VIEW_LOCAL` | The API reference says `SpatialTapValue.position` is px in view-local space. `GardenGestures` converts it with `content.convertPosition(p, ViewCoordinateSpace.Local, content.localSpatialCoordinateSpace)`. Only the synthetic path has run (err 0.000 on all 8 discs), never a real pinch | Ground pinch probe; the stop rule (R-02) rests on it |
| `DRAG_MODE` | `AS_REPORTED` | No real drag has run | Drag probe |
| Ground-pinch error by distance and input | n/a | No real pinch has run | Ground pinch probe [outdoor] |
| `DOCK_DP_PER_M` | 1600 | This now means the dock's layout units per meter. `PhysicalLengthConverter`'s rule gives 1250 dp/m here, so the 0.64 m panel holds 800 dp; `GardenDock` scales its density so UI-15's 1024 × 640 layout still fills it (`probe_dock dp_per_m=1250 rule_dp_per_m=1250 panel_dp=800`). `W_DP` and `H_DP` stay 1024 and 640 | The 0.10 m bars match; the text stays readable |
| `PREVIEW_MODE` | `SPATIAL_VIEW` (the human's choice, 2026-11-03; `MAP_2D` until then) | `probe_preview rendered=true attach=true`; `tap` and `drag` stay false until a real pinch | It stays only if it renders and takes pinches; otherwise back to `MAP_2D` |
| `WINDOW_DP_PER_M` | 1250 | The same rule as the dock, so the probe's Compose bar is 125 dp | The 0.10 m bars match |
| `PREVIEW_DEPTH_M` | 0.20 | A flat capture can't show clipping. Only `PREVIEW_CLIP = NONE` uses it (Phase 6) | The human's answer from the side |
| `PREVIEW_CLIP` | `PORTAL` | Phase 6: through a `PortalComponent` plane the diorama keeps to the main area at every zoom and isn't clipped behind the window's surface. `NONE` puts it in front of the surface, where a zoom spills over the Inspector and out of the window | That it renders the same, and pinches reach items through it |
| `PORTAL_SHADOWS` | false | Phase 6: with cast shadows on, the portal world's shadow map darkened a rectangle of the diorama | Whether the headset draws them right |
| `PREVIEW_ATTACH` | `QUADS` | The attachment label composes and shows on the emulator | Whether to use attachments |
| `PREVIEW_BG` | `OPAQUE` | The knowledge base doesn't say a SpatialView shows what's behind it. On the emulator the gradient shows around the cube | Whether the gradient shows |
| `ANCHORS_AVAILABLE` | false | Create (31–54 ms), load (34 ms) and remove (14–24 ms) work; read-back `dpos` and `dyaw` are 0. Needs Full Space and no permission; the calls run on Main. Outside Full Space a remove fails, so a deleted plan's anchors wait in `index.json` for the next visit (Phase 3) | Anchor probe |
| `ANCHOR_PERSIST` | `NONE` | `RESTART` on the emulator: load works after a force-stop and relaunch. Reboot untested | Reopen, restart, reboot, 20 m walk, with a tape |
| `ANCHOR_TRANSFORM_LIVE` | false | `op=live dpos=0.00` over 5 s, but nothing can drift on the emulator | Same steps |
| `GROUND_MODE` | `FLAT` | Simulated room: 57 planes, 1 FLOOR reporting y 0.40, 14.30 m². It says nothing about grass. `probe_mesh state=INITIALIZED` | Plane probe [outdoor] |
| `TRACKING_STATE_AVAILABLE` | false | No tracking state is documented for the head pose (`probe_tracking documented=false`) | — |
| Tracking range and drift | n/a | The emulator's head doesn't move | 15, 30 and 45 m walk [outdoor] |
| `LIGHT_MODE` | `LIT_SHADOWS` | The cube renders with the probe light on, but the fixed camera cuts it off, so a cast shadow can't be judged | Shaded faces; shadow on the plate |
| `FLIP_V` | true | The runtime samples `uv0` from a bottom-left origin, which the knowledge base doesn't document. With false, the probe labels drew upside down and the palette's rows swapped; with true, the cube shows top blue, front red, right green as laid out. GlobeHop recorded the same | Swatches on the expected faces |
| `WINDING_CCW` | true | Outside faces render | Same step |
| `ITEM_HOVER` | false | `probe_hover ok=true`; no real pointer has hovered it | Subtle and pleasant? |
| `FADE_MODE` | `OUTLINES` | `probe_opacity ok=true`; the cube renders at 50% (08_opacity.png) | See-through over passthrough |
| `BUY_FROM_STAGE` | `LEAVE` | `probe_browser_stage outcome=coexists`; the browser window draws over the dock (08_browser_stage.png) | `DIRECT` only if the browser is usable there |
| `STAGE_FADE` | false | No Stage transition is documented. `OpacityControllerComponent` affects a node and all its children (`spatial-sdk_rendering_opacity-control.md`), so SP-08 allows a fade on GardenRoot | Decide with `FADE_MODE` |
| Required permissions | none | The knowledge base lists none for anchors, planes, HMD or hands (`probe_permission required=false`, four times) | A provider reporting `WITHOUT_PERMISSION` |
| Intent flags | none | The knowledge base documents none. The link opens with no extra flags from the Stage and from PlannerWindow (08_browser_window.png) | Same step |
| Mesh threading | n/a | `MeshResource.createWithMeshModel` (26–37 ms) and `TextureResource.create` (17–33 ms) run off Main. Materials, entities and components stay on Main (10–13 ms) | — |
| Outdoor go/no-go | n/a | Needs the yard | 15 minutes in shade; OQ-01 |

**Memory baseline:** TOTAL PSS 135,079 KB (emulator, debug build, 10 s after `garden_ready`, probe content off; docs/evidence/phase-1/meminfo_baseline.txt). The headset's number goes here too.

**Lifecycle on the emulator:**
- **HOME.** `pico-cli shell "input keyevent KEYCODE_HOME"` opens the launcher over the window, and launching an app dismisses it. It logs no `lifecycle` line: the resumed activity becomes `com.picoxr.systemui` with the window in front and stays Gaia's `SpatialStubActivity` with the garden open. So background and foreground are human steps.
- **Minimized window closed during the Stage.** Nothing on the emulator can reach it, so that's a human step too.
- **Process death.** Relaunch is clean, with one window. The system restores nothing.

## Emulator support (knowledge base 6.1 and Gaia's Phase 1 runs)
No knowledge base page confirms Mixed Stages, world anchors, plane tracking or HMD tracking on the emulator. None of them is on the unsupported list in `spatial-toolkit_pico-emulator_understand-the-differences-between-the-pico-emulator-and-the-actual-device.md` (the differences doc). The "Gaia" notes are this project's own runs on bundle 6.1.0 on this Mac, not knowledge base facts. If a probe fails here, D-33 and R-11 apply: the headless garden host and fakes drive the same code, and acceptance is on the headset.

| Capability | What's known |
| --- | --- |
| Stages in the Mixed style | Not on the unsupported list. Gaia: opens in 139–329 ms in `FULL_SPACE`, with the simulated room behind it. `FrameSystem` follows the emulator's rendered rate (see Frame rate under Commands): about 600 ticks per 10 s at `FPS=60/60`, about 1 Hz at `FPS=2/60`. Phase 1 measured about 24 Hz |
| Passthrough | No real camera feed. The emulator has no physical passthrough cameras (`spatial-ml_troubleshooting.md`), and the differences doc lists Video Seethrough as unsupported for the Unity and Unreal SDKs; its Spatial SDK list doesn't mention it. Gaia: virtual content draws over the simulated room |
| World anchors | Not on the unsupported list; they need Full Space (`spatial-sdk_environmental-awareness-(mixed-reality)_spatial-anchor.md`). Gaia: create, load and remove work, and an anchor survives a force-stop and relaunch |
| Plane tracking | Not on the unsupported list; it needs Full Space (`spatial-sdk_environmental-awareness-(mixed-reality)_plane-detection.md`). Gaia: the simulated room delivers 57 planes, 1 of them FLOOR |
| HMD tracking | Not on the unsupported list; it needs Full Space (`spatial-sdk_tracking_hmd-tracking.md`). Gaia: `hmd_tracking start=SUCCESS support=SUPPORTED`, and the head stays fixed at (0, 1.65, −0.26) |
| Spatial gestures | Supported. Eye-hand or controller simulation with the mouse; in eye-hand mode the hand can't move along z, so move the camera instead. Settings → Labs → Hand Tracking uses the Mac's camera and supports every Spatial SDK gesture (`spatial-toolkit_pico-emulator_hand-tracking.md`). Poke isn't supported. Gaia: Phase 1 ran only the synthetic paths, not a real pinch or drag |
| Browser | Resolves. `https://www.amazon.com.mx` → `com.picoxr.browser/com.google.android.apps.chrome.IntentDispatcher` (checked 2026-10-30). Gaia: the link opens from the Stage and from PlannerWindow, and the page loads |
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
  - `platform/GaiaApp.kt` is the Application. It emits `app_started`, builds `AppContainer`, installs the debug hooks, then calls `launch(::mainApp)`.
  - `platform/LaunchActivity.kt` (`SpatialLaunchActivity`) is the launcher.
  - `platform/MainApp.kt` holds `mainApp`: `DefaultWindowContainer` with `PlannerWindow`, and `Stage(id = "garden", immersion = Immersion.Default)` with `GardenStage`. Both sit in `LocalAppContainer` and `PicoTheme`.
  - `domain/StageGardenHost.kt` opens the Stage in the Mixed style through `Context.openStage`, so no Composable is needed.
- **Launcher window meta-data:**
  - id `planner`
  - style `1` (Planar)
  - `1280x800` dp
  - resizetype `2` (ContentSize); `windowConstraints` with min = max in `MainApp.kt` pins the size
  - resizerestriction `0`
  - worldscaletype `1` (Dynamic)
  - captionbar `0`
  - materialbackground `1`
- **Template sample asset:** `app/src/main/assets/box.usdz` was unused, and Phase 8 removed it from the APK.
- **Modules:** `:app` (Android) and `:core` (pure Kotlin JVM through `org.jetbrains.kotlin.jvm` at the pinned Kotlin version, with JUnit from the version catalog).
- **Files `pico-cli setup` manages aren't tracked:** `.pico/`, `.pico-env.json`, `.claude/settings*.json`, `.claude/skills/` and `.claude/hooks/`. On a fresh clone, run setup first (docs/PROGRESS.md, Part A, has the command).

## UI and SDK notes (Phase 1)
**PicoTheme type roles (UI-25), in `ui/theme/GaiaType.kt`:**

| PRD role | Mockup size (dp) | PicoTheme role |
| --- | --- | --- |
| headline | 24–30 | `headlineLarge` |
| title | 17–22 | `titleLarge` |
| body | 15–18 | `bodyLarge` |
| label | 12–13 (caps, 800 weight) | `labelMedium` |
| caption | 11–14 | `bodySmall` |

**SDK facts the docs don't make obvious (6.1.9):**
- `Context.openStage(id, StageStyle.Mixed, null, UpperLimbRenderMode.Visible)`, `closeStage()`, `minimizeWindowContainer(id, tag)` and `restoreWindowContainer(id, tag)` all work from app scope.
- `Vector3` and `Quat` are immutable, so `frame_probe` steps through 360 preallocated quaternions. `Entity.transform` updates in place.
- The runtime keeps one System per scene, so `FrameDriver.tick` works from absolute time and dedupes by it.
- `LocalSnackbarHostState.current.show` with a plain message paints dark text. On a dark plate, use the composable `message` overload. A `LaunchedEffect` keyed on a flag must clear the flag after `show` returns, or the key change cancels the snack.
- `AlertDialog` has no width parameter: use `modifier = Modifier.width(...)` and `cornerRadius`. The first dialog in a process takes a few seconds on the emulator, so wait 5 s before capturing it.
- Buttons are square unless given a shape: `GaiaButtons.pill` is `CircleShape`.
- Custom clickables go size → `clip(shape)` → `spatialHoverEffect()` → `clickable` → `background` → `padding`.

**SDK facts from Phase 2 (6.1.9):**
- Resources are reference-counted by their users (`spatial-sdk_resource-management_overview.md`). An entity's `ModelComponent` releases its mesh and materials when it's destroyed or they're replaced. So a cached mesh, shape, physics material or material that outlives an entity must call `toGlobal()` and be `close()`d later. Using a released one throws "You can't set mesh for ModelComponent with a closed MeshResource". `close()` only removes that persistence.
- `OpacityControllerComponent.opacity` is a mutable var, so pulses and fades don't allocate.
- `ShapeResource.offsetByTranslation(Vector3)` puts a collider off its entity's origin, so an item's root can hold the collider while its model child is disabled.
- `SpatialDragValue.dragAmount` is the per-event delta in px.

**SDK facts from Phase 3 (6.1.9):**
- `WorldTrackingManager` works only in Full Space. On the emulator `removeAnchor` outside a Stage reports failure, and the same call in the next Stage succeeds.
- `loadAnchor()` with no UUIDs loads all of the app's anchors. A batch of UUIDs fails as a whole with −7 if any is missing (Conjure's finding), so `WorldAnchorStore` loads all and filters, and asks again until the deadline.
- `WorldAnchor.transform` is in the platform's space, so positions go through the content root with `convertPositionTo` and `convertPositionFrom`, like head poses. The local +X axis is `transform.quaternion.rotateVector(Vector3(1f, 0f, 0f))`.
- A collider is removed with `components.remove(CollisionComponent::class.java)` and comes back with a new `CollisionComponent` around the same `toGlobal()` shape and physics material.
- `Option` holds its own label and selected state, so it's the row, not something inside a `ListItem`: with no content it draws as a wide empty bar. `SegmentItem` takes `Modifier.weight(1f)` from `SegmentControl`'s RowScope.
- A `Button` at 131 dp has no room for "Leave garden" after its own padding, so that one is a custom pill.

**SDK facts from Phase 4 (6.1.9):**
- `Entity.enabled = false` is documented only as "not rendered" and left in queries, so anything pinchable that hides also loses its `CollisionComponent`.
- `ButtonChip(label, onClick, modifier, leadingIcon, colors = ChipsDefaults.chipColors(contentColor, backgroundColor), chipSize = ChipsDefaults.chipSize(height))`: its size parameter is `chipSize`, not `size`, and with no `colors` it's a solid white chip.
- `MeshResource.createWithMeshModel` seems to wait for a frame. At 2–3/60 one mesh took 200–975 ms, four made one after another took 1–3 s, and four made in parallel took the same as one (median about 600 ms). At 60/60 one takes a median of 17 ms and four in parallel 35 ms. So `MappingOverlays` makes a build's layers in parallel. The knowledge base doesn't say whether that's allowed; Gaia's assemblers already overlap on `Dispatchers.Default`.
- `BringIntoViewRequester` works inside a `verticalScroll` pane, which is how the warnings chip reaches the warnings.

**SDK facts from Phase 6 (6.1.9):**
- A window's SpatialView spans the window's depth (640 dp, 0.512 m at 1250 dp/m): its origin is at the view's center, half that depth in front of the window's surface (the surface's center reads z −0.256). Content behind the surface is clipped, and nothing clips 3D content to the view's 2D bounds, so it can cover the window's other panes and leave the window.
- Portals clip it. `PortalWorldComponent` on an entity makes its tree a world seen only through a plane carrying `PortalMaterial` and `PortalComponent(target, enable, doubleSide, allowClipping, allowEntityCrossing)`. The docs' `MeshResource.createPanel` is `createPlane(width, height, cornerRadius)` in 6.1.9, an XY plane. The window doesn't clip a portal world behind its surface. `allowClipping = false` masks the world to the portal's outline without cutting it where it comes in front of the plane. The portal's own background is black unless the experimental constructor sets it, so Gaia puts an unlit sky plane in the world. 3D content in front of the surface covers 2D content, so Compose overlays above a portal take `Modifier.offset(z = …)` (`com.pico.spatial.ui.foundation.layout`).
- `PicoTheme.colorScheme` has no `accent` role in 6.1.9, although the knowledge base shows one. Its roles are alert, dividerLine, error, fillLight, fillPrimary, fillSecondary, fillTertiary, interaction, labelPrimary, labelPrimaryLight, labelQuaternary, labelSecondary, labelTertiary, lightenHover, lightenPressed and passable.
- `activity-compose` is a runtime-only dependency of the SDK, so `rememberLauncherForActivityResult` doesn't compile. `SystemDocumentPicker` registers `OpenDocument` on the current `ComponentActivity`'s `activityResultRegistry` instead.
- A window's `onKeyEvent` gets what a focused text field or button didn't use; `onPreviewKeyEvent` sees every key first. Clickables take focus only in keyboard mode, so `input keyevent KEYCODE_TAB` walks focus through the panes and scrolls a pane to the focused control.
- `Button` takes `contentPadding`.
- Phase 4's frame wait bites anything made one mesh at a time: the preview's ~116 label quads, made in a loop, cost about 1.9 s at 60/60. Make meshes in parallel, share one per distinct content, and keep them while it doesn't change.

**SDK facts from Phase 5 (6.1.9):**
- `MeshModel` holds one triangle list with no submeshes, and `ModelComponent`'s material array binds to mesh parts a `MeshModel` doesn't make. So `:core` splits a `.gmesh` per material, and a type's glass is its own mesh on a child entity.
- `ModelComponent.mesh` is a var. `components.set` with a second `ModelComponent` logs "already exists", so swap `current.mesh` or recreate the child.
- `PhysicallyBasedMaterial` has `setBaseColorTexture`, `setRoughness`, `setMetallic` and `setOpacity`; `UnlitMaterial` has `setBaseColorTexture`. See-through needs `BlendingMode.TRANSPARENT`.
- `DirectionalLightComponent(color, intensity, castsShadowEnabled)` shines along the entity's local −Z, and `castsShadowEnabled` is a mutable var.
- `TextureResource.create(bitmap)` works off Main.
- `PlaneAnchor`: `vertices` are relative to the anchor, so ground points go through `transform.position` and `transform.rotation.toQuat()`, then `root.convertPositionFrom(world, null)`. The docs don't say which local axes `boundingBoxSize` uses, so outlines come from the vertices' hull.
- `Slider(value, onValueChange, onValueChangeFinished, valueRange, sliderSpec)` is in `com.pico.spatial.ui.design`, and has no steps parameter: the session snaps to `SLIDER_STEP_MIN`.
- `KeyboardType.Decimal` has no minus sign on the system keyboard, so latitude and longitude use `KeyboardType.Text` and `GeoPoint.parse`.
- Kotlin's `combine` takes at most 5 typed flows, so `GardenViewModel` nests a second one.

**SDK facts from Phase 8 (6.1.9):**
- `com.pico.spatial.ui:design:6.1.9`'s own manifest adds `<meta-data android:name="pico.spatial.use_experimental_api" android:value="1">`, so every app on the template carries it.
  - PICO's store review rejects any app with that flag (`spatial-sdk_notes-for-using-experimental-apis.md`).
  - Gaia's main manifest removes it with `tools:node="remove"`, in both builds.
  - Gaia uses no `@ExperimentalSpatialApi` API. In 6.1.9 those are an audio stream timestamp, two `setTexture` overloads, and the 7-argument `PortalComponent` with `panelColor` and `backgroundMode`.
  - An A/B smoke pass on the emulator found no difference without the flag: the same EVT lines, and identical garden shots (`docs/evidence/phase-8/02_ab.md`). The headset confirms.
  - Check the merged manifest again after every SDK change.
- The template puts `androidx.compose.ui:ui-tooling` in `implementation` scope, which shipped Compose's exported `PreviewActivity` in release builds. Gaia uses none of it, so it's `debugImplementation` now.
- The only permission in the merged manifest was androidx.core's signature-level `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, for `ContextCompat.registerReceiver` below API 33. minSdk is 35, so the main manifest removes it, and the APK declares no permissions at all, not even `INTERNET`.
- The knowledge base documents no ProGuard or R8 keep rules for the SDK, so minify stays off.
- PICO OS 6 launcher icons are layered:
  - the `icon.3d.list` and `icon.sdf.list` meta-data;
  - `drawable/icon_3d_layer_*` and `icon_3d_sdf_*`;
  - the flat `mipmap-xxxhdpi/ic_spatial_launcher.png`.

  App Identity Configurator (Android Studio → PICO → Tools) writes them from a background and one or two foreground layers. The SDF files' format isn't documented, so don't hand-make them.

**PICO Store facts.** Read on 2026-11-02 at developer.picoxr.com/document/distribute/ (`upload-a-build`, `sign-your-app`, `app-information-review`, `edit-app-information`, `app-review-overview`). The docs are a JavaScript app, so WebFetch sees only the navigation: read them in the built-in browser with `get_page_text`. The rules are summarized in docs/store/.
- **The package:**
  - an APK of at most 3 GB, 64-bit only;
  - some package prefixes are banned (`com.test.`, `com.vr.`, `com.xr.` and others);
  - each upload's versionCode must be higher than every earlier one's;
  - every build carries the developer's own key, the same key every time, and PICO adds a platform signature;
  - the store checks the manifest for `android:sharedUserId`.
- **The listing:**
  - a name of at most 30 characters, which must be unique;
  - console art of at most 2 MB per image:
    - a 1:1 icon at least 380 px wide;
    - Cover Art 16:9 and 1:1, each at least 978 px wide;
    - 4–7 detail images, 16:9, at least 1680 px wide;
  - up to 3 MP4 videos, 16:9 at 1080p or 1440p, at most 100 MB each;
  - no text, logo or watermark on the images, and no other brand's name, icon or image in any asset;
  - a privacy-policy URL that names where data is stored and the publisher;
  - an IARC rating.
- **PXRC review:**
  - 72 FPS for interactive apps;
  - 45 minutes with no crash and no heat or battery warning (PERF-10 says 25);
  - a launch screen within 5 s;
  - no Google Play services;
  - data survives a reboot;
  - the app's language matches the system language.
- **The console's lists:**
  - the region list has no Mexico;
  - the docs' device list doesn't show the PICO Space Pro yet.

## Commands
Run every command from the repo root. pico-cli 0.6.1 takes the space form (`group cmd`) in `--help`; each command below was checked with `--help`.

**Gradle.** Prefix each Gradle command with `JAVA_HOME="$HOME/.pico/primer-cli/jdk/jdk-21.0.12.1+1/Contents/Home"`.
- Build: `./gradlew :app:assembleDebug`
- Unit tests: `./gradlew testDebugUnitTest :core:test`. Before a release, also run `testReleaseUnitTest`.
- Lint: `./gradlew :app:lintDebug`
- Release (Phase 8): `./gradlew :app:assembleRelease` makes `app/build/outputs/apk/release/app-release.apk`.
  - It's signed from `GAIA_KEYSTORE_PATH`, `GAIA_KEYSTORE_PASSWORD`, `GAIA_KEY_ALIAS` and `GAIA_KEY_PASSWORD` (TECH-10).
  - Without all four, the build warns and signs with the debug key. It then installs over the debug build, since both use the debug key. A release build isn't debuggable, so `run-as` fails on it.

**Environment check.** `pico-cli doctor --agent-tool claude-code --platform spatial --format json`. pico-cli 0.6.1 has no `--project` flag, so run it from the repo root. Knowledge: `pico-cli knowledge doctor --format json`.

**Design check.** `bash .claude/skills/spatial-ui-design-style/scripts/verify-design-style.sh app/src --design-color accent=#B9E27F --design-color primaryFill=#F4F6F1 --design-color onPrimaryFill=#17201A --design-color appMark=#5F9A3C --design-color gardenCardFill=#296FB04A --design-color checklistAmber=#FFD36B --design-color snackFill=#E00C0E0C --design-color noticeFill=#D10C0E0C --design-color mapDisc=#1F2A20 --design-color tile=#ECE6D8 --design-color switchOn=#6FB04A --design-color alignedDot=#6FD08C --design-color alignedText=#C9F2D5 --design-color staleDot=#F1C33D --design-color marker=#2EC4D6 --design-color onMarker=#0C0E0C --design-color selection=#FFCE54 --design-color deleteFill=#2EE2543A --design-color deleteIcon=#FFB3A3 --design-color mapFootprintEdge=#59000000 --design-color anchorsSaved=#9BE0A9 --design-color bannerAmber=#F5C84C --design-color bannerText=#FFE7A6 --design-color paneDangerFill=#24FF9B85 --design-color measure=#3D8BFD --design-color mapBoundaryFill=#298CC154 --design-color invalid=#E2543A --design-color pinWater=#3F86B0 --design-color pinTree=#4D8531 --design-color pinUtility=#E07F34 --design-color pinGate=#B98A58 --design-color previewBase=#C4DC9B --design-color previewBackdropTop=#A9D8EE --design-color previewBackdropMiddle=#CFE9E6 --design-color previewBackdropBottom=#F5EAD2 --design-color previewBar=#9E141815 --design-color previewHint=#99141815 --design-color labelPlate=#8C000000 --design-color planMapBoundaryFill=#408CC154 --design-color edging=#A9764A`. Add new fixed colors to the list. Rule R10 rejects `Modifier.border`; R5 wants `// design-style: fixed-figma-color` on each color literal.

**Tools.**
- Models (Phase 5): `tools/.venv/bin/python3 tools/gen_models.py --catalog app/src/main/assets/catalog/catalog.json --out app/src/main/assets` · `tools/.venv/bin/python3 tools/gen_models.py --self-test`. The output is deterministic, so a re-run with no factory change leaves git clean.
- Reference check: `shasum -a 256 docs/ui/web-planner/farm.js` → `26849de01dd09383b0c00b620b9efd8d53ee847e52ebfa1e93274577b1b3eca4`
- Release checks (Phase 8): `bash tools/release_checks.sh app/build/outputs/apk/release/app-release.apk > docs/evidence/phase-8/release_checks.txt`.
  - It checks the package, the manifest, the dex classes, the signature, the source greps, the placeholders and the catalog.
  - It exits 1 on a FAIL. NOTE lines are for a person.
- Catalog against PRD §6.3: `python3 -I tools/check_catalog.py`, Python's stdlib only.
- Placeholder icon (Phase 8): `tools/.venv/bin/python3 tools/gen_icon.py --out design/icon` · `--self-test`.
- Maintenance (prices, links, new items, SDK bumps, release keys): docs/maintenance.md.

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
  - Events only: `pico-cli log -t Gaia -n 0`. `-t` filters on the Mac over a bounded window and warns that older lines may be dropped; `--filter "Gaia:I *:S"` filters on the device.
  - Crashes: `pico-cli log -b crash -n 0`. The buffer covers every app, so filter for `com.uaybalam.gaia`.
  - `-C` clears the buffers being read (the default ones unless `-b` says otherwise), so run an error scan before it. A plain `-C` leaves the events buffer (`-b events`, with `am_crash` and `am_anr`) alone.
  - With a Stage open the system's MR services log about 30,000 lines a minute, so the main buffer reaches back only about 4 minutes. A section that waits longer loses its first EVT lines, and a scan of it after a run sees only the end. The system buffer reaches back about a day. For a whole run, capture while it runs: `pico-cli log -f --filter "StrictMode:V AndroidRuntime:E Gaia:I *:S" > <file>`.
  - Match an EVT field as a whole word. `garden_ready ms=181 tris=13470 items=20` ends in `ms=20` inside `items=`, so a greedy `.*ms=(\d+)` reads 20.
  - This emulator sets `log.tag=I` (`ro.build.type=user`), so debug-level lines never reach the log, and StrictMode's thread policy reports disk access at debug level. For a real check: `pico-cli shell "setprop log.tag.StrictMode D"`, capture across a pass, then `pico-cli shell "setprop log.tag.StrictMode ''"`. It lasts until a reboot and shows any app's StrictMode lines. Expect 10 `DiskReadViolation`s at each launch, from the SDK loading its native library in `launch(::mainApp)`, because StrictMode logs at most 10 per Looper message. Anything else with a Gaia frame is a bug.
- **Frame rate.** `pico-cli log -t PxrMetric -n 5` shows `FPS=x/60`. Check it before trusting a timing or a capture.
  - It reads 60/60 with the Mac unlocked and the emulator's window showing. It read 2–3/60 with the window covered and with the Mac locked, whether the display was on or off. It fell about 80 s after the lock, not at the lock.
  - It follows whether the window is covered, not which app is in front: it held about 65/60 at times with Discord or Claude in front, and fell within seconds under Chrome. A lone high reading shows up about once a minute while it's covered, so a script should want two in a row. Scripts should wait for the rate and leave out samples taken around a low one. Cap each wait at a few minutes and count what's left out: Phase 5's first timing run waited up to 15 minutes at a time and took 2.5 hours when the window stayed covered.
  - `osascript -e 'tell application "System Events" to set frontmost of (first process whose unix id is <pid>) to true'` raises the window, even though computer use can't target the process. It goes over whatever the human is doing and only lasts until they switch apps, so ask first.
  - The Mac locks at its display-sleep timeout (10 minutes here), and the app's keep-awake holds only system sleep. `caffeinate -d -t <seconds>` holds the display for a long run; it can't help once the Mac is locked.
  - At 2–3/60 the logic still works, but the frame loop ticks at about 1 Hz, the dock takes seconds to update, and the system can raise an "isn't responding" prompt with no Gaia frames in its stack.
  - So scripted captures wait for the EVT line, then settle: 3 s at 60/60, 12–20 s at 2/60.
- Crash watch: `pico-cli app watch-crash com.uaybalam.gaia --monitor-timeout <seconds>`. Add `--start --activity .platform.LaunchActivity` to launch first.
- Screenshot: `pico-cli capture screenshot -o docs/evidence/phase-N/<name>.png`. On the emulator it captures the fixed camera's view, 2160×2158, including any other app's windows. `--spatial --size <WIDTHxHEIGHT>` is for the headset: the emulator's `screencap` rejects `--spatial`. Add `--replace` to overwrite a file. To get the dock in front of the fixed camera: DBG `hmd fake`, `hmd_eye 1.95`, then `hmd_jump "0 -0.3 315"` before the garden opens, or `hmd_pose "0 -0.3 315"` once it's open (a jump in the garden reads as a recenter), then wait about 2.5 s at 60/60. To get a plan in front of the fixed camera: DBG `realign`, then walk within 2 m of each new marker spot with `hmd_pose` and `ground_tap` it, keeping the markers' distance. Turning the fake head around (`hmd_pose "0 -0.26 90"`) takes the dock out of view.
- Recording: `pico-cli capture record -o docs/evidence/phase-N/<name>.mp4 -t <seconds>`
- Profiler: `pico-cli perf doctor` · `pico-cli perf session|trace|live|daemon` (options from `--help`). Its dependencies aren't installed; `pico-cli perf doctor install --all` installs them (ask the human first).
- Shell: `pico-cli shell "<command>"`. Never use `input tap` for spatial containers. `pico-cli adb:shell` is a hidden alias that also works. Avoid `pico-cli device:shell`: it dropped the arguments to `getprop` and listed every property. To wait between commands in a script, use `pico-cli shell "sleep <seconds>"`: Claude Code's shell blocks a foreground `sleep`. `pico-cli shell` gives up after 30 s ("ADB command timed out after 29.991s"), so a longer wait needs several shorter sleeps.
- Debug input (debug builds, from Phase 1): `pico-cli shell "am broadcast -a com.uaybalam.gaia.DEBUG -p com.uaybalam.gaia --es cmd <cmd> --es arg '<value>'"`. docs/PRD.md writes this as "DBG <cmd> [arg]".
  - Beyond §5.7: `probe_content on|off` (off by default; while it's on, gestures go to the probes, and the dock's debug Probes tool has the same switch), `hmd_eye <m>` (the fake head's height), `link_opener fail` (FakeLinkOpener refuses, which shows the failure dialog), `link_dialog copy|close`, `dock_tool add|select|site|probes`, and `residual try|use` a phase early.
  - From Phase 3: `anchors real` turns the real store on whatever `ANCHORS_AVAILABLE` says, `anchor_mode hold` finds nothing until the deadline, `anchor_shift "dx dz"` moves the fake anchors without moving the head, `break_now` fires the break reminder, `pane plans|settings|summary` shows a pane, and `align_cancel`, `pinch_instead` and `fade_walking on|off` press their controls.
  - From Phase 4: `fixture_plan mockup` a phase early (a debug asset, a copy of `core/src/test/resources/plan/mockup_homestead.json`), `pane plot`, `warnings_chip`, `edge_select i`, `corner_feet`, `measure_feet`, `pin_select n` and `walk_cancel_tap`, which is the real Cancel with its two taps (`walk_cancel` is §5.7's, with none). `dock_tool` goes through the rail's rules now, so `dock_tool add` ends a tool's mode, and it's ignored while walking.
  - From Phase 5: §5.7's rows, plus `models miss <id>` (acts as if that model had failed to load; `models real` brings them all back), `detect_ground on|off` (the Site panel's switch) and `dock_tool sun`. `sun_tz <zone>|off` overrides the zone for everything the sun does, and it persists like every `DebugSettings` value. Outside the garden DBG `deselect` is ignored (`intent_ignored reason=not_aligned`), so an item selected in the window stays selected into the garden.
  - **Timing `plan_visible` while the models are still building.** Closing the garden releases its meshes, so each visit rebuilds them, and a visit aligned 1 s after `garden_ready` finds them built. To align during the build, send `align_identity` from a loop on the device that waits for `stage_opened`: `T=$(date '+%m-%d %H:%M:%S.000')`, broadcast `garden_open`, poll `logcat -d -T "$T" -s Gaia:I | grep -q stage_opened` every 0.05 s, then broadcast. A wait run from the Mac polls only about once a second. DBG `align_identity` sent before `stage_opened` is lost, because opening resets the alignment.
  - **`hmd_jump` is a recenter now.** Inside the garden it fires `recenter_detected` and `Rebase`, which restarts the marker steps or marks the alignment stale. Between pinches, walk with `hmd_pose` and wait for `fake_pose_reached`. `recenter` needs frames under 50 ms apart, so it can't fire at 2–3/60.
  - `DebugSettings` persists, so run `pm clear com.uaybalam.gaia` before a scripted pass. That also clears saved plans and Settings, and the region and units go back to the device locale's (DBG `region MX`, `units metric`).
  - From Phase 6: §5.7's rows, plus `preview_mode spatial|map|off`, `preview_depth <m>|off` (0 = no limit), `preview_clip portal|none|off`, `probe_keys on|off`, `perf_map on|off` (logs `map_drawn ms shapes`) and `snap_delete n`. `import_file` and `import_plan_file` need `picker fake` first (else `intent_ignored reason=picker_not_fake`), and `debug_cmd` redacts their file names like `location` (PRIV-02). `select n` focuses the 3D preview like a Summary row. `pane add|shopping|plot|plans|settings` opens a pane the way its header button does, `pane summary` is a back button, and `pane item` shows the selected item's pane.
  - From Phase 8: `probes_tool on|off` shows or hides the dock rail's debug Probes button, for store captures from a debug build. The garden reads it when it opens, and it persists like every `DebugSettings` value.
  - Saved plans: `pico-cli shell "run-as com.uaybalam.gaia cat files/plans/index.json"`, and `files/plans/<id>/plan.json`, `thumb.png` and `snapshots/<snapId>.json`. `run-as` can't write to /sdcard, so a binary comes out as `pico-cli shell "run-as com.uaybalam.gaia base64 files/plans/<id>/thumb.png" | tr -d '\r' | base64 -d > <file>`.
  - Import fixtures (Phase 6): `pico-cli files push core/src/test/resources/import/<file> /sdcard/Android/data/com.uaybalam.gaia/files/debug/<file>`, and the same for `core/src/test/resources/plan/plan_v1.json`. `pm clear` empties that folder, so push them again after it.
  - Exports: `pico-cli files pull /sdcard/Pictures/Gaia/<name>.png <local>` and `/sdcard/Documents/Gaia/<name>.json`.
  - Keys reach PlannerWindow with `pico-cli shell "input keyevent KEYCODE_R"` and `input keycombination KEYCODE_CTRL_LEFT KEYCODE_Z`. These are key events, not taps, so the `input tap` rule doesn't apply.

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

## Working together (added 2026-11-03)
Everything above this section is sergio-nnz's and stays as he wrote it. This section and the ones after it were added through PRs, with his OK, so the team shares one CLAUDE.md. Where they differ from a rule above, they say so.
- **Who.**
  - sergio-nnz works on a Mac. He built phases 0–8, owns `main`, and reviews and merges PRs.
  - TechnomancerDev works on Windows and makes the 3D assets.
  - "The human" above means whoever is driving the session.
- **TechnomancerDev's branches.**
  - Each feature or asset gets its own `feature/technomancer/<topic>` branch, cut from the latest `origin/main` with `--no-track`, and a PR into `main`.
  - Sessions on the Windows machine never commit to or push `main`, never touch `feature/sergio/*` or `phase-*` branches, never force-push, and never merge their own PRs.
- **Leave sergio-nnz's setup alone.** Don't change:
  - the plugin-context block at the top of this file, `PICO-*.AGENTS.md`, `.mcp.json` or `.gitignore`;
  - the toolchain or SDK versions;
  - the code and tools he maintains;

  unless a PR both agreed on says so. Add context in sections of its own instead of rewriting existing lines.
- **Independent setups, one repo.** Each person's setup lives in sections and files of its own here, so either of them can rebuild their workspace from a fresh clone and keep working alone. TechnomancerDev's is "TechnomancerDev's sessions", "TechnomancerDev's Windows machine", `tools/workspace/` and `tools/blender/`. None of it is read by the app, the build or sergio-nnz's setup.
- **The old setup branch.** These sections replace the local branch `feature/technomancer/windows-setup` (a notes file). That branch is never pushed, merged or cherry-picked.
- **No Claude attribution:** no `Co-Authored-By` trailer in commits, and no "Generated with Claude Code" line in PRs.

### Pull requests from `feature/technomancer` branches
Open one only when TechnomancerDev says so.
1. **Prepare.** Commit everything. Merge the latest `origin/main` in with a merge commit, keeping both sides' docs/PROGRESS.md sections, and rerun the checks.
2. **Push.** `git push -u origin feature/technomancer/<topic>`
3. **Create.** `gh pr create --repo UayBalam-Studios/pico-gaia-spatial --base main --head feature/technomancer/<topic> --title "<title>" --body-file <file> --assignee TechnomancerDev --reviewer sergio-nnz`
   - Not a draft, and no labels. sergio-nnz merges it.

**Title:** `<Feature>: <what the user gets, in plain words>`, in sentence case, with no type prefix and no closing period.

**Body**, in this order:
1. **Opening, with no heading.** What it is and what you see in the app.
2. **`## Changes`.** Bullets led by a bold category: **Assets**, **Catalog**, **`:core`**, **`:app`**, **Tools**, **Docs**.
3. **Optional sections about the feature.**
4. **`## Checks`.**
   - The Gradle tasks, with test counts and lint errors.
   - The tool checks.
   - What ran on the emulator, and what didn't.
   - "**Not run on a headset yet.**" when true.
   - `Evidence: docs/evidence/<topic>/`.
5. **`## Known issues`** and/or **`## Notes`.**
6. **Last line:** ``Details are in `docs/PROGRESS.md`, "<section>".``

**Commits.**
- Headline: `<Feature>: <what changed>`.
- Body: plain sentences or `- ` bullets.
- End with a `<Feature>: checks, evidence and docs` commit.

**Docs.** Each feature gets:
- a docs/PROGRESS.md section under "After Phase 8", covering the request, the decisions with dates and who made them, what was built, the checks and the findings;
- evidence in `docs/evidence/<topic>/`.

### TechnomancerDev's sessions (Claude desktop app)
- **Folders.** `D:\Freelance\PICO_XR_SpatialApps\08_Gaia\Repo\` holds:
  - `pico-gaia-spatial`, the main clone, kept on an up-to-date `main`;
  - one worktree per feature or asset, `pico-gaia-<slug>`.
- **Outside git, in `08_Gaia\`.** `tools/workspace/setup_workspace.ps1` writes these (see "Restoring the workspace"):
  - `CLAUDE.md`, which only imports this file;
  - `.mcp.json`: the PICO servers, started from the main clone so they read its spatial setup, and `blender` on port 9878;
  - `.claude\skills`, a junction to the main clone's PICO skills.
- **Where sessions start.** In `08_Gaia` (the PICOXR-Gaia preset), so they get those servers and skills. They then work in their own worktree.
- **One session per asset.** When TechnomancerDev asks for a new asset, a Gaia session starts a dedicated session for it instead of building it in place:
  1. Pick a lowercase-hyphen slug, and check that no branch or folder uses it.
  2. From the main clone: `git fetch origin --prune`, then `git worktree add --no-track -b feature/technomancer/<slug> ../pico-gaia-<slug> origin/main`.
  3. Call `start_session` (`user_asked`, `fresh`, cwd `08_Gaia`) with title `<Asset name> asset` and name `asset-<slug>`. The brief gives the request in TechnomancerDev's words, the worktree's path, and "Follow CLAUDE.md".
  4. File it under the **PICOXR-Gaia** sidebar group and share its link.
- **The emulator.** Don't start or stop the shared emulator (`PICO_6.1`) unless TechnomancerDev says so.

### Restoring the workspace
If the Windows workspace is lost, it comes back from GitHub alone. Nothing here changes sergio-nnz's files or setup.
1. **Clone.** `git clone https://github.com/UayBalam-Studios/pico-gaia-spatial.git D:\Freelance\PICO_XR_SpatialApps\08_Gaia\Repo\pico-gaia-spatial`
2. **Run the script.** `powershell -ExecutionPolicy Bypass -File D:\Freelance\PICO_XR_SpatialApps\08_Gaia\Repo\pico-gaia-spatial\tools\workspace\setup_workspace.ps1 -PicoSetup -PythonVenv`
   - It writes the workspace's `CLAUDE.md` and `.mcp.json` and links `.claude\skills`.
   - `-PicoSetup` runs the project-local PICO setup. It writes only ignored files; it restores the tracked files that come back with only LF line endings, and leaves alone any that changed for real.
   - `-PythonVenv` makes `tools\.venv` with Pillow.
   - `-BlenderPort`, `-BlenderPath` and `-Workspace` override the defaults.
3. **Reopen in the desktop app.**
   - Start a session in `08_Gaia` and approve its MCP servers.
   - Recreate the **PICOXR-Gaia** sidebar group and the PICOXR-Gaia preset (folder `08_Gaia`). The app keeps those, not the repo.
4. **Branches.** Feature branches come back from `origin` (`git worktree add ../pico-gaia-<slug> feature/technomancer/<slug>`). Work that was never pushed is lost.

## Asset pipeline: Tripo → Blender → Gaia (added 2026-11-03)
- **An exception to the Rules.** The Rules say "Item models come only from `tools/gen_models.py`". sergio-nnz agreed on 2026-11-03 that an item's generated model may be overridden by one made in Tripo and finished in Blender.
- **What stays the same:**
  - at most 3,000 triangles (PERF-07);
  - the `.gmesh` format: positions, normals, UVs into the shared `palette.png`, and opaque and glass submeshes;
  - `meta.json` (bounds, height, hull), the thumbnails and the catalog's sizes;
  - `farm.js` stays read-only.
- **The steps.** Details and the prompt template are in docs/assets/tripo-pipeline.md.
  1. Write the Tripo prompt from the catalog row, and save it as `design/source/models/<id>/tripo.md`.
  2. TechnomancerDev generates the model in Tripo and downloads the GLB. The raw download stays outside the repo (the repo has no Git LFS), in `08_Gaia\Assets\<id>\` on the Windows machine.
  3. In Blender:
     - scale it to the catalog's size;
     - put the pivot at the bottom center;
     - decimate it to at most 3,000 triangles;
     - snap its colors to the palette.
  4. Export it into the repo as the override, regenerate and check. Commit only the files of the models that changed.
- **The override isn't built yet.** The first Tripo asset's branch adds it to `tools/` and documents it here. `gen_models.py` will read an override for an id in place of the factory, and still write the `.gmesh`, the `meta.json` entry and the thumbnail, so the output stays deterministic.
- **Blender on the Windows machine.**
  - Blender 5.2 with the Blender Lab MCP extension v1.0.3.
  - Gaia's bridge runs on port **9878**. Neon Marimba and the Roblox project use the default 9876, and Adventio uses 9877.
  - Start it from the main clone with `& "C:\Program Files\Blender Foundation\Blender 5.2\blender.exe" --python tools\blender\blender_bridge.py -- --port 9878`. `tools/blender/blender_bridge.py` takes the port and leaves the extension's saved preferences alone.
  - `08_Gaia\.mcp.json` registers the `blender` MCP with `BLENDER_MCP_PORT=9878`. Its uvx is pinned to `--python 3.14`, because without the pin uvx picks a broken Python in the Claude app's private AppData.

## TechnomancerDev's Windows machine (added 2026-11-03)
The Stack table and the commands above describe sergio-nnz's Mac. These are the Windows equivalents, checked on 2026-11-03.

| Item | This machine |
| --- | --- |
| Shells | PowerShell 5.1 (primary) and Git Bash |
| PICO CLI | 0.6.1, global npm at `%APPDATA%\npm\pico-cli`. The desktop app's Terminal panel can't see `%APPDATA%\npm`, so run pico-cli from Claude's shell tools |
| PICO home | `%LOCALAPPDATA%\PICO\sdk` (6.1: `agent-vault\spatial` and `\unity`, `editor`, `emulator`, `templates`) |
| PICO setup | Project-local in the main clone: `pico-cli setup --agent-tool claude-code --platform spatial --region us --scope local --project "<repo>" --yes`, with plugins pico-spatial-agentic-tools 0.6.1 and pico-general-agentic-tools 0.1.1 (20 skills). It writes only ignored files. The global `%USERPROFILE%\.pico\.pico-env.json` stays **unity** for the Unity projects, so run pico-cli from the repo root |
| Knowledge tool | graphify 0.5.9 (`uv tool` `graphify-vault`, on uv's Python 3.11.13 in `%APPDATA%\uv\python`). On 2026-11-03, setup's upgrade to 0.6.x failed and left that Python without its `Lib` folder; `uv python install 3.11.13 --reinstall` repaired it. Don't rerun setup or `doctor --fix` without TechnomancerDev's OK: other PICO projects on this machine share the tool |
| JDK for Gradle | `C:\Program Files\Java\jdk-21` (Temurin 21.0.12.1+1, the same build as the Mac's). `JAVA_HOME` is set to it |
| Android SDK | `%LOCALAPPDATA%\Android\Sdk` (platforms 35 and 37.0, build-tools 35.0.0, 36.0.0 and 37.0.0). There's no local.properties; the commands below set `ANDROID_HOME` |
| Emulator | AVD **`PICO_6.1`**, bundle 6.1.0 (android-36), in `%USERPROFILE%\.pico\avd`, GPU `angle_indirect`. Shared with other projects |
| Python | `python3.11` = `C:\Users\m_riq\.local\bin\python3.11.exe` (3.11.16); `C:\Python314\python.exe` (3.14.7). `python3` in Git Bash is the Windows Store stub |
| Pillow | 13.0.0 in `tools\.venv` (Python 3.11.16), git-ignored |
| Spatial Editor | 6.1.9 at `%LOCALAPPDATA%\PICO\sdk\6.1\editor` |

**Commands** (PowerShell, from the repo root):
- **Gradle environment:** `$env:JAVA_HOME='C:\Program Files\Java\jdk-21'; $env:ANDROID_HOME="$env:LOCALAPPDATA\Android\Sdk"`
- **Build:** `.\gradlew.bat :app:assembleDebug`
- **Unit tests:** `.\gradlew.bat testDebugUnitTest :core:test --continue`. `--continue` lets `:core:test` still run when an `:app` test fails.
- **Doctor:** `pico-cli doctor --agent-tool claude-code --platform spatial --format json`. It reports PARTIAL with only `perf.doctor` warning, as on the Mac.
- **Emulator:** `pico-cli emulator start --avd PICO_6.1 --format json -y`. The other emulator and app commands above work unchanged.
- **Models:** `tools\.venv\Scripts\python.exe tools\gen_models.py --catalog app/src/main/assets/catalog/catalog.json --out app/src/main/assets`, and `--self-test`.
- **`farm.js` hash:** `git show HEAD:docs/ui/web-planner/farm.js | sha256sum` in Git Bash. The file on disk hashes differently only because `core.autocrlf=true` checks it out with CRLF.

**Results on 2026-11-03** (main at 1a4a78e):
- **`:app:assembleDebug`:** passes, 37.3 MB.
- **`:core:test`:** 589 of 589 pass.
- **`:app:testDebugUnitTest`:** 17 of 20 pass. The 3 `FilePlanStoreTest` failures happen only on Windows.
  - `FilePlanStore.quarantine` returns `file.relativeTo(root()).path`, which has `\` on Windows where the tests expect `/`.
  - Android uses `/`, so the device is unaffected.
  - `invariantSeparatorsPath` would make it portable. It's left alone because it's sergio-nnz's code.
- **`gen_models.py --self-test`:** 20 models, 0 problems.
- **A regeneration on Windows isn't byte-identical to the Mac's.** It rewrites 9 `.gmesh` files and `meta.json`.
  - Only the normals differ, by at most 9e-16: Windows' and macOS's `sin` and `cos` round differently.
  - The fence's shadow hull drops one point that sits exactly on a straight edge.
  - Positions, UVs, indices and bounds are identical.
  - So in an asset PR, commit only the files of the models you changed, and `git restore` the rest.

**Mac-only notes above, and their Windows side:**
- **`sips`** (cropping evidence): crop with Pillow from `tools\.venv` instead.
- **`caffeinate` and `osascript`:** no equivalent here. The emulator's frame-rate notes (covered window, locked screen) are Mac findings, not checked on Windows.
- **`tools/release_checks.sh`:** it runs in Git Bash, but it calls `python3` (the Store stub here) and `$TOOLS/apksigner` (`apksigner.bat` on Windows), and checkouts get CRLF line endings. It hasn't run here yet; expect it to need a tweak or a PATH shim.
- **`tools/.venv/bin/python3`** becomes `tools\.venv\Scripts\python.exe`.
