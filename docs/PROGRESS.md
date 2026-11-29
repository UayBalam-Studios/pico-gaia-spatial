# Gaia — Progress

PRD: docs/PRD.md (v1.2, saved unchanged on 2026-10-30; same SHA-256 as the supplied file, `8b41674a…f28c`). Evidence: docs/evidence/phase-N/. UI references: docs/ui/ (see docs/ui/README.md).

| Phase | Status |
| --- | --- |
| 0 — Environment & scaffold | Done on the emulator (2026-10-30). The human device steps are still open |
| 1 — Spatial shell & mixed-reality probes | Done on the emulator (2026-10-31). The human device steps, the perf gate and the stop rule are still open |
| 2 — Core vertical slice: life-size items in your garden | Done on the emulator (2026-10-31). The human device steps and the perf gate are still open, and no real pinch or drag has run yet |
| 3 — Saved plans & site alignment | Done on the emulator (2026-10-31). The human device steps and the perf gate are still open, and no real pinch or drag has run yet |
| 4 — Map the property in place | Done on the emulator (2026-11-01). The human device steps and the perf gate are still open, and no real pinch or drag has run yet |
| 5 — Life-size models, sun & shadows | Done on the emulator (2026-11-02). The human device steps and the perf gate are still open, and no real pinch or drag has run yet |
| 6 — Indoor companion: 3D preview, shopping, snapshots, export & import | Done on the emulator (2026-11-02). The human device steps and the perf gate are still open, and no real pinch or drag has run yet |
| 7 — Polish, performance, comfort, outdoor safety & accessibility | Not started |
| 8 — Store readiness | Done on the emulator (2026-11-02), ahead of Phase 7 at the human's choice. Still open: the Developer Console, the release key, the store captures, applying the icon, and the headset steps |

## Phase 0 — Environment & scaffold

### Part A (2026-10-30)

#### Done
- **First session (PRD §0).**
  - Saved docs/PRD.md unchanged and created this file.
  - Ran doctor first, with no `--fix`. It reported PARTIAL. The setup-owned checks didn't pass: `plugin.doctor` warned `PLUGIN_NOT_INSTALLED` ("claude-code is not recorded in this setup environment") and `project.context.doctor` was skipped. So this session did Part A first.
- **A1, versions.** Node v26.5.0, npm 11.17.0, Git 2.50.1 and Python 3.14.6 (Homebrew). Node meets 0.6.x's 20+ requirement; Python meets ≥ 3.9.
- **A2, Pillow.** Not installed. The human deferred it to Phase 5 by approving the Phase 0 plan (2026-10-30). Homebrew's Python has the PEP 668 `EXTERNALLY-MANAGED` marker, so the PRD's `python3 -m pip install --user "Pillow>=10"` won't work here. In Phase 5, ask the human to choose `brew install pillow` or a git-ignored venv (WorldHop uses `tools/.venv`).
- **A3, reference bundle.** Complete. Copied from the PRD bundle (`~/Documents/Claude/Projects/PicoSpatialSDK/Gaia/docs/ui/`) into docs/ui/ without `.DS_Store`; `diff -r` finds no differences.
  - The four files docs/ui/01–04 are present.
  - docs/ui/web-planner/farm.js has the required SHA-256, `26849de0…3eca4`.
  - The 20 mockup exports are in docs/ui/mockups/ with §6.6's names.
  - The canvas's 20 pages and `canvas.json` are in docs/ui/mockups/source/ (see Deviations). docs/ui/README.md records the canvas link and version, and maps each export to its page.
- **A4, PICO CLI.** 0.6.1, the global npm package under /opt/homebrew. `pico-cli update --check` reports it's current, so nothing was installed.
- **A5–A6, setup.** The human approved the parameters and the exact command with the Phase 0 plan: project = the repo root, scope local, platform spatial, agent tool claude-code, region us.
  - Command: `pico-cli setup --agent-tool claude-code --platform spatial --region us --scope local --project "<absolute repo path>" --yes`. It exited 0.
  - Plugins for Claude Code: pico-spatial-agentic-tools 0.6.1 and pico-general-agentic-tools 0.1.1.
  - PICO development knowledge: agent-vault 6.1.2 was already in ~/Library/PICO/sdk/6.1/agent-vault, so setup skipped it.
  - Outside the repo, setup upgraded the shared `graphify` tool from 0.6.0 to 0.6.1, with six of its Python dependencies (~/.local/share/uv/tools/graphify-vault). Other PICO projects on this Mac use the same tool.
  - Files it wrote in the repo:
    - CLAUDE.md, with only the plugin-context block.
    - PICO-SPATIAL-AGENTIC-TOOLS.AGENTS.md and PICO-GENERAL-AGENTIC-TOOLS.AGENTS.md.
    - .mcp.json, with the MCP servers `pico-dev-knowledge` and `pico-spatial-editor`, both started through `npx -y @picoxr/pico-cli`.
    - .pico-env.json and an empty .pico/.
    - .claude/settings.json (hooks), .claude/hooks/ and .claude/skills/ (20 skills). Under .claude/ that's 625 files, 4.6 MB.
  - The hooks in .claude/settings.json run the plugin's node scripts:
    - `capture-context.mjs` before Bash and the Spatial Editor workflow tools.
    - `ingest.mjs` after Skill, Read and PICO MCP calls, after failed PICO MCP calls, and on prompt expansion.
- **A7, doctor.** `pico-cli doctor --agent-tool claude-code --platform spatial --format json` reports PARTIAL ("usable, with non-blocking warnings"); see the table below. The setup-owned checks now pass. `pico-cli knowledge doctor --format json` reports SUCCESS, with the Graphify server ready. No `--fix` was run.
- **A8, progress.** This file. The PRD says to stop here until the human restarts Claude Code. The human chose to continue in the same session (see Part B).

#### Doctor after setup
| Check | Result |
| --- | --- |
| node.version | pass: v26.5.0 (20+ required) |
| cli.version | pass: 0.6.1 is up to date |
| npm.version | pass: 11.17.0 |
| perf.doctor | warn: the performance tool's dependencies need attention (`pico-cli perf doctor install --all`). Only needed for `pico-cli perf` captures; Phase 0 has no perf gate |
| emulator.doctor | pass: PICO Emulator 6.1.0 |
| setup.doctor | pass |
| common.pico.home | pass: ~/Library/PICO/sdk |
| common.android.sdk | pass: platform 35 and its sources |
| knowledge.doctor | pass: SDK knowledge 6.1 |
| primer.doctor | pass |
| editor.doctor | pass: Spatial Editor 6.1.7 |
| plugin.doctor | pass: pico-spatial-agentic-tools 0.6.1 configured |
| project.context.doctor | pass |

Doctor's overview showed the SDK as `no-project` until Part B added the scaffold.

#### Deviations
- **Doctor command.** The PRD's doctor command has `--project "$(pwd)"`. pico-cli 0.6.1 rejects it ("Unknown option `--project`"), so doctor runs from the repo root without it.
- **Setup command.** 0.6.1 requires `--region` when setup runs non-interactively, and the PRD's command doesn't have it. This repo uses `us`, the saved region and the one WorldHop and Adventio use.
- **Canvas pages (an addition).** The human linked the mockups canvas with the PRD, so its pages are in docs/ui/mockups/source/ for exact sizes, colors and copy. They're text only and don't render on their own. The exports stay the images §6.6 names, and the PRD's numbers still win (D-50).

### Part B (2026-10-30)
This ran in the same Claude Code session as Part A, because the human asked for that instead of the PRD's restart.

#### Done
- **B0, references.** The four files docs/ui/01–04 are present, and `farm.js` still has the required SHA-256. The session has no PICO MCP tools or PICO skills (see Known issues). The server itself works: `pico-cli knowledge server` answered over stdio (graphify 1.30.0, with `query_graph`). The knowledge base facts recorded here come from that server and from reading agent-vault 6.1.2 and `.claude/skills/` directly.
- **B1, scaffold.** `pico-cli project create --template planar --name Gaia --package com.uaybalam.gaia --sdk-type spatial --dir ../gaia-scaffold` exited 0. No name collided with the repo root. The contents moved in without touching docs/, CLAUDE.md or the setup files, and the sibling folder is gone. CLAUDE.md records the options and the command.
- **B2, stack.** Recorded in CLAUDE.md. **The BOM doesn't differ from 6.1.9:** the template installed 6.1.9. Kotlin 2.1.20, AGP 8.13.2, Gradle 8.13, SDK 35/35/35, arm64-v8a. versionName changed from the template's "1.0" to "1.0.0" (§5.2); versionCode was already 1.
- **B3, emulator.** `pico-cli emulator doctor --format json` reports SUCCESS. AVD `Pico_Emulator_6_1`, bundle 6.1.0, which matches SDK 6.1, so nothing was installed or created.
  - Browser: resolves to `com.picoxr.browser/com.google.android.apps.chrome.IntentDispatcher`.
  - Document picker: resolves to `com.android.documentsui/.picker.PickActivity`.
  - Support for Mixed Stages, passthrough, anchors, planes, HMD tracking and gestures: CLAUDE.md's "Emulator support" table. The knowledge base confirms only gestures; the others aren't on its unsupported list, and passthrough has no real camera feed. Phase 1's probes decide.
- **B4, window unit.** dp, from the generated manifest. At runtime the 1080x640 window logs `size(2160, 1280, 1280)` at density 320.
- **B5, CLAUDE.md.** Appendix A merged below the plugin block, which is unchanged. Commands were checked with `--help` and run where this phase uses them.
- **B6, `:core`.** Kotlin JVM on the pinned plugin, JVM target 11 like `:app`, JUnit from the catalog. `:app` depends on it. `CoreInfo.kt` holds `CORE_VERSION = 1`.
- **B7, logging.** `EvtFormat` in `:core` and `GaiaLog` (tag `Gaia`) in `:app`. `SpatialApplication.onCreate` emits `app_started`.
- **B8, `.gitignore`.** The PRD's list merged with the template's, plus the additions under Deviations. Git now sees 98 files, none under .claude/.
- **B9, build and launch.** See Verification.

#### Permissions in the merged manifest (§5.2)
Only `com.uaybalam.gaia.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (signature level), which androidx.core's manifest adds. The template's own manifest declares none. It stays in debug; Phase 8 decides for release.

#### Verification (emulator-5554)
| Check | Result | Evidence |
| --- | --- | --- |
| `:app:assembleDebug` | Pass; the APK is 32.8 MB | — |
| `testDebugUnitTest :core:test` | 7 of 7 pass: `CoreSmokeTest.coreVersionIsOne`, the PRD's four `EvtFormatTest` cases, `EvtFormatTest.zeroHasNoSign` and the template's `ExampleUnitTest` | — |
| `:app:lintDebug` | Pass: 0 errors, 32 warnings. All are on template files and version reminders; none is on code this phase added | — |
| `pico-cli doctor` | PARTIAL, as in Part A: only `perf.doctor` warns. Its overview now shows the SDK as found, 6.1.9 | — |
| Install and launch | Pass. `Gaia: EVT app_started` at 17:19:58; the system logged the window displayed 4.8 s after the start | docs/evidence/phase-0/logcat.txt |
| Screenshot | Pass. The template's empty window, on system glass (not black). Cropped; see Deviations | docs/evidence/phase-0/launch.png |
| No FATAL or ANR | Pass. None for the package in the main or crash logs, and a 20 s `app watch-crash` was clean. The process stayed alive until I stopped it. The 55 error-level lines are SDK and runtime start-up messages (`SPC-…`, `BoostFramework`, `MESA`), with no stack trace from app code | docs/evidence/phase-0/errors.txt |

#### Deviations
- **Same session.** Part B ran in Part A's session, at the human's request. See Known issues for how the MCP activation was checked afterward.
- **Files outside the phase's list.** `gradle/libs.versions.toml` and the root `build.gradle.kts` gained the Kotlin JVM plugin, which `:core` needs.
- **`.gitignore` additions.** `.kotlin/`, the files setup manages (`.pico/`, `.pico-env.json`, `.claude/settings.json`, `.claude/settings.local.json`, `.claude/skills/`, `.claude/hooks/`) and `!docs/evidence/**`, because the template ignores `*.log`. `.mcp.json`, CLAUDE.md and the `PICO-*.AGENTS.md` files stay tracked.
- **`EvtFormat` beyond the PRD's tests.** From WorldHop, without its `LatLonValue`: empty strings and strings with quotes are quoted, enums render as their names, and a value that rounds to zero has no sign. `zeroHasNoSign` is an added test.
- **Command forms.** Appendix A's `group:cmd` forms became the space forms `--help` shows, and `pico-cli adb:shell` became `pico-cli shell`. `pico-cli capture screenshot --spatial` fails on the emulator (`screencap: unrecognized option`), so `launch.png` is a flat capture.
- **`launch.png` is cropped.** GlobeHop's windows were open on the shared emulator behind Gaia's, showing the human's saved trips. Those don't belong in this repo, so the image is cropped to Gaia's window with `sips`. The uncropped capture isn't kept.

#### Known issues
- **MCP activation: resolved the same day.** Part B's session had no PICO skills or MCP tools, because its process started before setup wrote `.mcp.json`. After the human reopened Claude, the resumed conversation has the 20 PICO skills and both servers connected:
  - `pico-dev-knowledge` has 3 tools. `graph_stats` reports 7,549 nodes, and `query_graph` answered from the 6.1 docs and API reference.
  - `pico-spatial-editor` has 76 tools. `get_editor_status` reports `idle`: the server answers, but the Editor itself hasn't been started.
  - Doctor's SDK line (6.1.9) and knowledge line (6.1) agree.
  - Terminal `claude` still lists the servers as "Pending approval", so its first run in this repo will ask.
- **perf.doctor still warns.** Ask the human before running `pico-cli perf doctor install --all`.
- **The emulator is shared.** GlobeHop was running on it and was left alone. I stopped Gaia after the captures so its window doesn't cover GlobeHop's. In later phases, a flat capture shows whatever is in front of the camera, so check for other projects' windows first.
- **Instrumented tests.** The template's `ExampleInstrumentedTest` wasn't run; the PRD doesn't ask for it.
- **Template leftovers: resolved in Phase 1.** `GaiaApp`, the window id `planner`, the 1280x800 size and PlannerWindow replace `SpatialApplication`, `YourPlanarWindowContainer`, 1080x640 and `HomePage`. `box.usdz` stays: it's unused, and no phase lists it for removal.

#### Human device checklist (PICO Space Pro; open, can wait for hardware per R-12)
- [ ] Record the headset's PICO OS build and display refresh rate in CLAUDE.md.
- [ ] Record whether controllers are available for testing.
- [ ] Record how the headset is powered and carried while you walk (battery, cable, compute pack).
- [ ] Install the debug APK with `pico-cli app install app/build/outputs/apk/debug/app-debug.apk --replace`, launch it with `pico-cli app launch com.uaybalam.gaia --activity .platform.LaunchActivity`, and check that PlannerWindow appears.

## Phase 1 — Spatial shell & mixed-reality probes
Done on the emulator, 2026-10-30 and 31. No headset was connected, so R-12's fallback applies: the human device steps, the perf gate and the stop rule (R-01, R-02) stay open, and most probe answers wait for the headset. CLAUDE.md has the answers so far, labeled emulator-only.

### Done
- **Shell and PlannerWindow (tasks 1, 3).** `GaiaApp` and `MainApp` replace the template's entry points and declare PlannerWindow and the Stage `garden`. The manifest has the id `planner` and a fixed `1280x800`. The window has its header, Garden card, Summary placeholder and footer, the outdoor checklist (once per process run) and the exit reminder.
- **`:core` (task 2).** The nine config objects, `geom/`, `garden/`, `mesh/`, `safety/SafetySchedule` and `ids/Clock`, with the PRD's eight test classes and their reference values.
- **Session, host and head pose (task 4).** `GardenSession`, `StageGardenHost`, `HeadlessGardenHost`, `ProviderHmdPoseSource`, `FakeHmdPoseSource`, and `FrameDriver` with `MotionState` and `RecenterDetector`.
- **Garden scene (task 5).** `GardenAssembler` builds SP-03's tree, the 8 × 8 m grid (68 triangles) and the ground check. `GardenGestures` forwards raw tap and drag values to a `GestureSink`.
- **Dock and notices (task 6).** UI-15's frame with static content, `DockPlacer`, the notice panel and a debug Probes panel.
- **Probes (tasks 7–11, 13).** All of them ran on the emulator's Stage host, and none failed. CLAUDE.md records each answer.
- **Debug and lifecycle (task 12).** `DebugCommandReceiver`, `DebugSettings`, the Phase 1 DBG commands, StrictMode and the `lifecycle` events. Release builds get a no-op `DebugHooksImpl`.

### Verification (emulator-5554)
Evidence is in docs/evidence/phase-1/.

| Check | Result | Evidence |
| --- | --- | --- |
| `:app:assembleDebug`, `:app:assembleRelease` | Pass; 33.6 MB debug, 26.8 MB unsigned release | — |
| `testDebugUnitTest :core:test` | 69 of 69 pass | — |
| `:app:lintDebug` | Pass: 0 errors, 32 warnings. All are on template files and version reminders, except `ExportedReceiver` on the debug-only receiver, which `am broadcast` needs | — |
| Design-style verifier | PASS: 0 errors, 0 warnings | — |
| Launch | `launch_window_shown` in 380–1675 ms; the slowest was the first launch after `pm clear`. Garden card visible | 01_launch.txt, 01_planner.png |
| Go to garden | `checklist_shown`, `checklist_accepted`, `garden_open_requested source=debug`, `stage_opened style=mixed ms=219`, `window_minimized ok=true`, `garden_ready ms=1116 tris=68 items=0` | 02_open.txt, 02_checklist.png, 02_stage.png |
| Head pose and origin | `hmd_tracking start=SUCCESS support=SUPPORTED`; head (0, 1.65, −0.26), forward −Z | 02_origin_provider.txt |
| Headless host | Not needed, since the Stage opens. Smoke test: `garden_ready tris=0`, `window_minimized ok=false`, ground and tap commands work | 02_headless.txt |
| Ground check | Three `ground up` → `ground_set y=0.06 source=check`, and `dump_state` shows it | 03_ground.txt |
| Dock follow | `dock_moved reason=follow` 1.08 s after `fake_pose_reached`, none while moving or pinned; `reason=unpin`; `notice key=dock_unpinned`; `reason=far` 1.07 s after arrival | 04_dock.txt |
| Recenter | `recenter_detected dpos=1.00 dyaw=30.00` | 05_recenter.txt |
| Tap path | 8 `probe_tap` lines, err=0.000 on each (synthetic) | 06_tap_path.txt |
| Frame probe | `probe_yaw` went from 0 to 155.01° (the check allows 150° ± 15°) | 07_frame.txt |
| Probes | Stage, HMD, anchor, plane, mesh, tracking, light, blend, opacity, hover, dock, permission and browser probes all report; no failures | 08_probes.txt, 08_anchor_restart.txt, 08_dock.png, 08_light_blend.png, 08_opacity.png, 08_browser_stage.png, 08_browser_window.txt, 08_browser_window.png |
| Preview probe | `rendered=true attach=true tap=false drag=false bg=OPAQUE dp_per_m=1250.00`. `tap` and `drag` stay false until a real pinch | 08_preview_probe.txt, 08_preview_probe.png |
| Close | `window_restored ok=true when=before_close`, `stage_closed reason=debug`, and the exit reminder shows | 09_close.txt, 09_exit_snack.png |
| Background and foreground | The keyevent logs no `lifecycle` change, so this moved to the human steps | 10_lifecycle.txt |
| Process death | Killed through the shell, then `app_started` and `launch_window_shown elapsed_ms=380`; one window, nothing restored, no crash | 11_process_death.txt |
| No FATAL or ANR | One full pass on the final build: no FATAL, ANR or StrictMode lines, nothing in the crash buffer, 0 dropbox entries, and no Gaia frames in the error log | 99_errors.txt |
| Memory baseline | TOTAL PSS 135,079 KB | meminfo_baseline.txt |

**Emulator timing, recorded only** (the gate is on the headset): `stage_opened` 139–329 ms, `garden_ready` 201–1309 ms. `perf_frame` p95 0.35–0.87 ms, max up to 7.7 ms, at about 24 ticks per second. PERF's FrameDriver target is ≤ 0.5 ms p95 on the headset, so that's one to watch. Dropped frames can't be judged here.

### Permissions in the merged manifest (§5.2)
Unchanged: only `com.uaybalam.gaia.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (androidx.core), in debug and release. `PermissionGate` asks for nothing, because the knowledge base lists no runtime permission for anchors, planes, HMD or hands. Phase 8 decides on the release manifest.

### Deviations
- **`TAP_SPACE` starts at `VIEW_LOCAL`, not `STAGE`.** The API reference says tap positions are px in view-local space, so `GardenGestures` converts them. No real pinch has tested that yet.
- **`FLIP_V` and `WINDOW_DP_PER_M` also differ from the PRD's starting values,** on emulator evidence (see CLAUDE.md).
- **Restore order.** The PRD restores PlannerWindow after `closeStage()`, but the API doc says restore works only while a Stage is open. Leave garden restores just before closing, and any close tries again afterward if needed.
- **Dock density override.** The PRD says to adjust `W_DP` and `H_DP` when dp per meter differs from 1600, which would break UI-15's column widths. `GardenDock` scales its density instead, so the 0.64 m panel and the 1024 × 640 layout both hold. Phase 2's "resulting W_DP and H_DP" step has nothing to change unless the text turns out unreadable on the headset.
- **UI differences from the mockups and UI text:**
  - UI-03's and UI-15's 1 dp borders are dropped: the design-style verifier's rule R10 rejects `Modifier.border`.
  - "ESTIMATED COST" uses `labelSecondary`, because the first color was unreadable on the emulator's light glass.
  - No mockup shows the full-size Garden card (14–16 show the compact one beside Phase 6's preview), so it's built from UI-03's text in the compact card's look.
  - The plot chip and the plans button stay hidden until their phases.
  - The checklist's icon sits left of its title, where `AlertDialog` puts it, not as in mockup 16.
  - The ground grid hides after "Looks right".
- **Files beyond the PRD's list.**
  - `:core`: `GroundModel` with `GroundModelTest`, `Angles` and `MeshWriter`.
  - `:app`: `ActivityTracker`, `ContainerIds`, `ecs/Transforms`, `ui/theme/{GaiaType,GaiaButtons}`, `ui/common/ContainerLifecycle` and `res/drawable/ic_gaia_*` (the mockups' inline SVGs). The manifest also gains `<queries>`, so `resolveActivity` can see browsers on target SDK 35.
  - Debug: `StageProbe` (§5.3 and §5.7 name it), `FrameProbe` and `ProbeShapes`.
- **Log lines beyond §5.7.**
  - Extra DBG: `probe_content on|off`.
  - Extra EVT lines: `hmd_tracking`, `garden_disposed`, `probe_browser_open`, `probe_mesh_thread`, `probe_preview_tap`, `probe_preview_drag`.
  - Extra keys: `window_restored when`, `probe_tap hit_y raw_x raw_y raw_z`, `perf_frame ticks`, `probe_planes all`, `probe_dock rule_dp_per_m panel_dp config`, `probe_stage space host`, among others on the probe lines.
  - `probe_stage` has no `ms`, because the probe doesn't open the Stage. `stage_opened ms` gives that number.
- **`frame_probe`.** The SDK's `Quat` is immutable, so the PRD's "preallocated quaternion" became a table of 360.
- **Checks moved to the human steps.** HOME has no effect on `lifecycle`, as the PRD allows for. Closing the minimized window during the Stage (task 12) can't be done on the emulator.
- **Dock timing against the PRD's check.** `reason=follow` comes about 1.08 s after arrival, not "about 0.8 s": `MotionState` first has to see the speed fall over `WALK_WINDOW_MS`. `notice key=dock_unpinned` comes at the 5 m crossing, before arrival, as FR-31 words it; `reason=far` waits for the still rule.
- **Evidence from more than one build.** `02_origin_provider`, `08_browser_window`, `08_preview_probe`, `10_lifecycle` and `99_errors` come from the final build. The earlier files predate only the exit reminder's fixes, the removal of unused config, `WINDOW_DP_PER_M`, lint cleanups and a debug-only guard in `PlatformProbes`.
- **`08_browser_window.png` is cropped.** Amazon's header showed a delivery area with a postal code. The session is signed out, so that's Amazon's guess or default, but a postal code doesn't belong in this repo. The image keeps only the "planta de tomate" results, cropped with `sips`, and the uncropped capture isn't kept. `08_browser_stage.png` shows the URL.

### Known issues
- **`WindowLeaked` at every Stage close.** Two `android.view.WindowLeaked` stacks from the SDK's `SpatialStubActivity`, with no Gaia frames. It isn't a crash and leaves no dropbox entry. pico-conjure logs the same.
- **`AttachmentPanelComponent already exists`.** Two `SpatialPack_SceneInspector` error lines at each Stage open, from the SDK, with no visible effect.
- **Real gestures are unverified.** Pinches and drags ran only on synthetic paths, so `TAP_SPACE` and `DRAG_MODE` are unproven until the headset.
- **Low contrast on light glass.** The accent "$0 MXN" is hard to read on the emulator's light glass, in its bright simulated room. The headset's readability step decides whether it needs changing.
- **Emulator state.** I started the emulator for this phase and left it running with Gaia stopped. My last HOME check left the launcher showing, and launching any app dismisses it. The emulator's browser keeps the probes' Amazon tabs. No other project's app ran during this phase, so no capture needed cropping.
- **Still from Phase 0.** `perf.doctor` warns, and Pillow waits for Phase 5.

### Still open on the headset
- **Perf gate.** `launch_window_shown elapsed_ms` ≤ 2000; `stage_opened ms` ≤ 2000; no dropped frames with `frame_probe on` and during dock glides.
- **Stop rule (R-01, R-02).** If the Mixed Stage can't show passthrough with virtual content, or ground pinches can't be mapped to the right Stage ground point within 0.20 m at 3 m by any documented conversion, stop and report.

### Human device checklist (PICO Space Pro; open, can wait for hardware per R-12)
Steps marked [outdoor] need the yard, in shade; the rest work in a clear room. Phase 0's device items above are open too. Since Phase 2 the probes sit behind the dock's debug Probes tool: press "Discs and cube on" first. Since 2026-11-21 that tool is hidden until DBG `probes_tool on`. They default to off, and while they're on, gestures go to the probes instead of the plan.
- [ ] PlannerWindow is readable at its default distance; "Go to garden" is easy to hit.
- [ ] "Go to garden" shows the checklist; "I'm ready" opens the garden with passthrough. Record what happens to PlannerWindow and to other apps' windows.
- [ ] Record where the Stage origin is (under your feet?) and which way Stage −Z points (DBG `dump_state` shows the pose).
- [ ] Ground check: the grid sits on the floor indoors and on the grass [outdoor]; record the offset you needed in each place.
- [ ] Ground pinch probe [outdoor]: stand at the start point facing the discs; pinch the center of each of the 8 discs, first with hands, then with a controller. Claude Code reads `probe_tap` and records the error per distance and input in PROGRESS.md.
- [ ] Drag probe: drag the cube 3 m away with about 30 cm of hand movement to the right; record how far it moved and whether that felt right (→ `DRAG_MODE`).
- [ ] Dock: it sits to your front left and is readable; while you pinch the ground straight ahead and walk 5 m, it stays out of your path and doesn't move until you stop, then glides after you; turn around and it follows; Pin dock stops it; the 0.10 m reference bars match (→ `DOCK_DP_PER_M`).
- [ ] Preview probe (DBG `probe_preview on`, in a room): the cube, plate and label show inside PlannerWindow's main area with real depth; pinch the cube and drag the plate (→ tap, drag); the two 0.10 m bars match (→ `WINDOW_DP_PER_M`); look at the tilted plate from the side and record how much of its depth shows unclipped in front of and behind the window (0.05, 0.10, 0.15 or 0.20 m, or 0 = no limit → `PREVIEW_DEPTH_M`); is the gradient visible around the cube (→ `PREVIEW_BG`)? Record each answer with DBG `probe_result`; `PREVIEW_MODE` is SPATIAL_VIEW only if the content renders and takes pinches.
- [ ] Spin direction: with `frame_probe on`, the cube turns counterclockwise seen from above (otherwise record `YAW_SIGN` −1).
- [ ] Anchor probe: create it, then (a) leave and reopen the garden, (b) restart the app, (c) restart the headset, (d) walk 20 m away and back [outdoor]. Each time, does the pole sit on the same real spot? Measure the offset with a tape (cm) → `ANCHOR_PERSIST`.
- [ ] Plane probe [outdoor]: stand on grass for 60 s and look around, then on a patio; record what `probe_planes` reports (→ `GROUND_MODE`).
- [ ] Tracking range [outdoor]: walk 15 m, 30 m and 45 m from the start point and back. Record any system boundary prompt, passthrough change or tracking loss, and how far disc 1 of the pinch probe is off when you come back (drift, cm).
- [ ] Input in daylight [outdoor]: rate hand tracking, eye-gaze pinch and controller tracking from 1 to 5 in shade, overcast and brighter light; record which you'd use outdoors.
- [ ] Light probe: are the cube's faces shaded, and does it cast a shadow on the plate (LIT_SHADOWS / LIT / UNLIT_BAKED)? Are the four swatches on the expected faces (else FLIP_V)? Do you see outside faces (else WINDING_CCW = false)?
- [ ] Blend and opacity: the 35% black quad looks like a shadow on the real ground; the label plate is see-through around the text; the 50% cube looks see-through (→ `FADE_MODE`). Hover highlight subtle and pleasant? (→ `ITEM_HOVER`.)
- [ ] Hands: your real hands show over virtual content (record the `upperLimbRenderMode` used). Put the cube behind a real chair or tree: record whether the real object hides it (expected: no).
- [ ] Browser from the garden: run DBG `probe_browser_stage` and record what happened (→ `BUY_FROM_STAGE`).
- [ ] Readability [outdoor]: the dock's text and a 0.07 m label 3 m away are readable in shade; record any washed-out passthrough or virtual content.
- [ ] Outdoor go/no-go [outdoor]: after 15 minutes in shade, record heat, comfort and any display artifacts; with the product owner, record the outdoor decision for OQ-01 in PROGRESS.md.
- [ ] Leave garden restores PlannerWindow with the exit reminder. Take the headset off and on in the garden, and recenter in the garden: record what happens and whether `recenter_detected` fires.
- [ ] With Claude Code, record the memory baseline in CLAUDE.md.

Moved here from the emulator checks:
- [ ] Background and foreground: send the window, then the garden, to the background and bring each back; check for `lifecycle … state=background|foreground`.
- [ ] With the garden open, close the minimized PlannerWindow if the system offers a way, and record what happens.

### Next
Say "Continue with the next phase in docs/PRD.md" to run Phase 2. Its first task applies CLAUDE.md's answers and asks you about any still open, which today means most of them. Without the headset, Phase 2 builds on the defaults, and if the headset later hits the stop rule, that work may need redoing.

## Phase 2 — Core vertical slice: life-size items in your garden
Done on the emulator, 2026-10-31. The human chose to stay on the emulator for now, so R-12's fallback applies again: the human device steps, the perf gate and Phase 1's stop rule (R-01, R-02) stay open. No real pinch or drag has run yet, on the emulator or the headset (see Still open). If the headset later hits the stop rule, the garden's gesture and entity work may need redoing; most of `:core` and PlannerWindow would survive.

### Done
- **Probe answers (task 1).** `PlatformConfig` and `GardenConfig` keep their values, as CLAUDE.md records. `W_DP` and `H_DP` don't change, because of Phase 1's dock density override.
- **Catalog (task 2).** `kotlinx-serialization-json` 1.8.1 and plugin 2.1.20, in `:core` only. `catalog.json` holds §6.3's 20 items, `catalog/*` validates them, and `AssetCatalogRepository` loads them off Main.
- **Values (task 3).** `money/`, `units/`, `links/`, `ids/IdGen`, the new config objects and the snap values in `GridConfig`.
- **Plan and editing (task 4).** `geom/{Obb,Polygon}`, `plan/*` (item and site actions), `editor/*`, `garden/{PlaceMath,AlignmentFlow,AlignState,FadePlanner}`, `map/MapLayout` and `mesh/LabelQuadBuilder`. All 18 of the PRD's test classes are in, with its reference values.
- **Sessions (task 5).** `PlanSession` and `SessionCoordinator` hold the in-memory plan. `GardenSession` runs the alignment flow, routes ground and item pinches per SP-06, and supplies the user's plan position and heading.
- **Garden entities (task 6).** `ItemAssembler` (`PH_` boxes with their colliders), `ShadowAssembler`, `OverlayAssembler` (markers, ring, outlines), `GuideAssembler`, `LabelAtlas` and `LabelAssembler`. Pulses, label yaw and fades per `FADE_MODE` run on the frame loop.
- **Dock (task 7).** `AddPanel`, `ItemPanel`, `SelectPanel`, `SitePanel`, the full `AlignStepPanel`, the live top bar, the rail, and `MiniMap` at 5 Hz.
- **PlannerWindow (task 8).** Header Undo and Redo, `GardenCard` status lines, `SummaryPane`, `ItemPane`, `Footer` and `BrowserFailureDialog`. A selection stays in step with the garden.
- **Links (task 9).** The Item pane's buy rows with `LinkThrottle` and Copy link, the dock's two-tap row, and both the LEAVE and DIRECT flows.
- **Debug (task 10).** §5.7's Phase 2 rows in `DebugPlanCommands`, `FakeLinkOpener`, and `dump_state`'s new keys.

### Verification (emulator-5554)
Evidence is in docs/evidence/phase-2/. Every check drives the session through DBG, so none of them proves a real pinch, drag or button press.

| Check | Result | Evidence |
| --- | --- | --- |
| `:app:assembleDebug`, `:app:assembleRelease` | Pass; 35.4 MB debug, 27.7 MB unsigned release | — |
| `testDebugUnitTest :core:test` | 202 of 202 pass, from clean: 201 in `:core`, 1 in `:app` | — |
| `:app:lintDebug` | Pass: 0 errors, 34 warnings. All are on template files and version reminders (the two new ones are for the serialization pair), except `ExportedReceiver` on the debug-only receiver | — |
| Design-style verifier | PASS: 0 errors, 0 warnings, with 11 new color tokens | — |
| Load | `catalog_loaded count=20 ms=13`, `launch_window_shown elapsed_ms=522` | 01_load.txt |
| Alignment start | `align_done source=START psi=0.00 tx=0.00 tz=0.00 residual=0.00`, `align_step step=PINCH_A purpose=NEW_MARKERS` | 02_align.txt |
| New markers | `notice key=markers_close`, `walk_closer`, `markers_short`; after both labels, `markers_set dist=6.00` and the rebase `align_done source=START psi=0.00 tx=0.00 tz=-1.00 residual=0.00` | 03_markers.txt |
| Place by pinch | `item_placed … type=bed x=2.00 z=-2.00 yaw=30.00 source=pinch dist=3.61`, `item_selected`, `cost_total region=MX amount=1100 count=1` | 04_place.txt |
| Place here | `item_placed … type=tomato x=0.00 z=-0.25 yaw=0.00 source=here dist=-` | 05_here.txt |
| Past 12 m | `placement_blocked type=corn reason=too_far`, `notice key=too_far`, `item_disarmed reason=cancel` | 06_blocked.txt |
| Edit | `x=3.00 z=-4.00 how=tap`, `x=3.25 how=drag` (`AS_REPORTED`), `x=3.50 how=nudge`, `yaw=120.00`, `dy=0.02`, `item_duplicated`, `item_deleted`, `undo action=delete_item`, `redo action=delete_item` | 07_edit.txt |
| Link | `link_captured url=https://www.amazon.com.mx/s?k=cama+de+cultivo+elevada`, `amazon_link_opened type=bed idx=1 region=MX ok=true handler=fake` | 08_link.txt |
| Leave and return | `stage_closed reason=debug`, `align_started from=markers`, `align_done source=MARKERS psi=0.00 tx=0.00 tz=-1.00 residual=0.00`. Both `state` lines have the same `items_xz` | 09_return.txt |
| Buy from the garden | `buy_leave_garden type=bed idx=1`, `stage_closed reason=buy`, then `link_captured` and `amazon_link_opened` | 10_buy_garden.txt |
| Fades | `items_faded count=2 reason=walking` while moving, then `count=1` and `count=0` after arrival and the hold | 11_fades.txt |
| Region | `cost_total region=US amount=62 count=2`, then back to `region=MX amount=1145 count=2` | 12_region.txt |
| Browser failure and real link | `link_opener fail`: `ok=false handler=- reason=no_handler`, the dialog, `link_copied`. `link_opener real`: `ok=true handler=com.picoxr.browser` | 13_real_link.txt, 13_dialog.png |
| PlannerWindow | Summary rows, then the Item pane with size, position, price and both buy rows | 14_planner.png, 14_planner_item.png |
| Dock and garden captures | Each shows the state it's named for, and they match mockups 02, 03, 09, 10 and 11 in layout and text. The ring and label show in dock_item.png, the contact shadows in dock_select.png. Most ran at 2–3/60, which slows them but doesn't change what's drawn | dock_ground, dock_pinch, dock_markers, dock_add, dock_armed, dock_item, dock_select, dock_site, dock_probes and garden_items (.png) |
| Both sides of each config | A temporary flip of `LIGHT_MODE` `UNLIT_BAKED`, `ITEM_HOVER` true, `FADE_MODE` `OPACITY` and `BUY_FROM_STAGE` `DIRECT`, each on the Stage: no crash, and the fade looked right at 50%. Restored; `PlatformConfig.kt` has no diff | — |
| No FATAL or ANR | Both passes on the final build: nothing naming Gaia in the crash buffer, and no Gaia frames in the error log. No FATAL, ANR or StrictMode lines from 12:13 on, when a script cleared the main buffer. The events buffer and dropbox cover the whole emulator boot and hold only the two entries under Known issues, both before these passes | 99_errors.txt |

**Emulator timing, recorded only** (the gate is on the headset). The emulator's frame rate moves these a lot, so each column names its rate (see Known issues).

| Number | At about 60 Hz, final build | At 2–3/60, final build |
| --- | --- | --- |
| `catalog_loaded ms` | 13 | 45 |
| `launch_window_shown elapsed_ms` | 522 | 1554 |
| `stage_opened ms` | 31–97 | 318 |
| `garden_ready ms` | 112–291 | 1440 |
| `item_entity_ready ms`, first use of a type | 1–68 over the first 15 placements | 28–764 over the last 5 |
| `perf_frame` | p95 147–610 µs, max up to 6.2 ms, about 600 ticks per 10 s | About 10 ticks per 10 s, so its p95 isn't meaningful |

The Mac locked partway through that run, so the final build has no 60 Hz reading with all 20 items in place (15_perf.txt says where the rate fell). An earlier pass had the window in front throughout, on the build before the last label-color change: `item_entity_ready` p95 20 ms over all 20 types (1–20 ms), `perf_frame` p95 127–196 µs, max up to 4.5 ms, about 600 ticks per 10 s. That file was overwritten, so those numbers stand only here. Dropped frames can't be judged on the emulator.

### Permissions in the merged manifest (§5.2)
Unchanged: only `com.uaybalam.gaia.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (androidx.core). Serialization is the only new dependency.

### Deviations
- **Gesture routing.** SP-06 implies `GardenViewModel` routes gestures, but the headless host has no composition, so `GardenSession` implements `GestureSink`, as task 5 words it.
- **Probes moved behind a rail tool.** `probe_content` now defaults to off. A debug-only Probes tool turns the discs and cube on and sends gestures to them, because they'd otherwise take the ground pinches and cover the real panels. Phase 1's checklist has a line about it.
- **Light.** The SunLight comes on with the garden in the fixed direction, with shadows per `LIGHT_MODE`, and `LightProbe` no longer turns it off, so the `PH_` boxes aren't dark. The real sun's direction stays in Phase 5.
- **Recenter still only logs.** `Rebase` comes with its phase.
- **Evidence.**
  - `13_dialog.png` uses DBG `link_opener fail`, because a browser resolves on this emulator, so `real` can't show the dialog.
  - `14_planner.png`, `14_planner_item.png` and `13_dialog.png` are cropped to Gaia's window with `sips`, because the browser's Amazon page was behind it. The uncropped captures aren't kept.
  - Added beyond the PRD's list: `14_planner_item.png`, `15_perf.txt`, and the dock and garden captures.
- **UI differences from the mockups and UI text:**
  - The armed card's 3 dp ring is drawn on its canvas, and the swatch ring as two circles, because rule R10 rejects `Modifier.border`. Unlike Phase 1's decorative borders, the armed ring is how you see what's armed, so it stays.
  - Caps labels use `labelSecondary` instead of `#b4beb0`, which was nearly invisible on the emulator's light glass.
  - The string `new_markers_second` ("Now walk to the second spot and pinch the ground right at it.") is new; UI-18 has no text for that step.
  - Marker labels take 1–32 characters, borrowed from FR-23.
- **Behavior the PRD leaves open:**
  - Back steps through the alignment: Pinch A → ground check, Pinch B → Pinch A, label B → label A, label A → Pinch B.
  - Leaving the Add tool cancels an arming, so a later pinch can't place something by surprise.
  - Pressing Move again cancels the move.
  - Pinching a marker shows its label (SP-06) for 6 s; the PRD gives no duration.
  - The dock's buy row opens the item's first link.
- **Labels.** The atlas keeps strings it has already drawn while they fit, so selecting a type seen before needs no new texture. The live marker distance rounds to 0.1 m and updates at 2 Hz, so the atlas isn't redrawn constantly.
- **Files beyond the PRD's list.**
  - Build: `gradle/libs.versions.toml` and the root `build.gradle.kts`.
  - `:core`: `garden/{UserPose,LabelPlacement}`, `geom/Bounds`, `geo/GeoPoint`, `log/Evt`, `config/ShadowConfig`, and `TestFixtures`, `PolygonTest`, `LabelPlacementTest` and `LabelQuadBuilderTest`. `Clock` gained `epochMs()`, for `updatedAtMs` and "Last visit".
  - `:app`: `domain/LinkCoordinator`, `ui/common/SwatchTile`, `dock/SelectPanel`, and the mockups' `ic_gaia_*` icons, with additions to `config/{UiConfig,VisualConfig}`, `ecs/MaterialSet`, `log/GaiaLog`, `platform/SystemClock` and `ui/theme/GaiaButtons`.
  - Debug: `DebugPlanCommands`, with changes to `DebugHooks`, `FakeHmdPoseSource`, `DragProbe` and `LightProbe`.
- **On the PRD's list but unchanged.** `PlatformConfig.kt`, `ExternalLinkOpener.kt`, `FrameDriver.kt` and `DebugCommandReceiver.kt` needed no changes: the answers stayed, the opener already did FR-13, the assemblers add their own tickers, and `DebugPlanCommands` takes the new commands.
- **Log lines beyond §5.7.**
  - Extra DBG: `hmd_eye`, `link_opener fail`, `link_dialog copy|close`, `dock_tool add|select|site|probes`, and `residual try|use` a phase early.
  - Values the PRD doesn't spell out: `item_placed dist` is `-` for `source=here`, and `amazon_link_opened handler` is `-` when the open fails.

### Known issues
- **The emulator's frame rate follows whether macOS is drawing its window.** `PxrMetric` read `FPS=60/60` with the Mac unlocked and the window in front, and 2–3/60 with the window behind others or the Mac locked. At that rate the logic checks still pass, but the frame loop ticks at about 1 Hz and the dock lags by seconds. The Mac's idle lock (12:11:02) hit during the final run: the rate held for about 80 s, then fell, and the first captures from that run showed stale panels and were retaken. The exact trigger at 12:12:24 isn't known. CLAUDE.md has the working rules. Phase 1's "about 24 ticks per second" was one reading of this.
- **Earlier ANR and crash, outside the final runs.** The system logged one ANR at 11:32:44, on a Phase 1 comparison build while the emulator was running slowly: `Input dispatching timed out`, with the main thread in a binder call and no Gaia frames. Its prompt stayed up until the human clicked Wait. A crash at 11:14:30 came from Gaia: a closed `MeshResource`, fixed with `toGlobal()` on every cached resource.
- **Low contrast on light glass.** The accent cost and price, and now the aligned chip's text, are hard to read on the emulator's light glass, in its bright simulated room. The mockups' glass is dark. The headset's readability step decides whether they need changing.
- **A locale outside Mexico shows USD and Amazon.com until Phase 3.** DBG `region MX` overrides it in memory.
- **Emulator state.** Left running with Gaia stopped. The emulator's browser keeps the Amazon tabs from the real-link checks, which I couldn't close. No other project's app was on screen.
- **Still from Phase 1.** `WindowLeaked` at every Stage close and `AttachmentPanelComponent already exists` at each open, both from the SDK with no Gaia frames.
- **Still from Phase 0.** `perf.doctor` warns, and Pillow waits for Phase 5.

### Still open on the emulator
**A pass with real mouse gestures.** The plan was to drive this with computer use, but it can't target the emulator, a bare `qemu-system-aarch64` process, so it hasn't run. In eye-hand mode, with DBG `hmd fake` standing in for walking:
- [ ] PlannerWindow's Go to garden and the checklist; the ground check and marker steps.
- [ ] Arm a card, pinch the ground, pinch an item to select it, drag it; Move, nudge, rotate, duplicate, delete, undo.
- [ ] A Summary row, the Item pane, and a buy row with the fake opener.

Comparing `item_placed` with where the pinch landed gives the first real readings for `TAP_SPACE` and `DRAG_MODE`, emulator-only.

### Still open on the headset
- **Perf gate.** `catalog_loaded ms` ≤ 300; `item_entity_ready ms` ≤ 100 p95 over 20 placements; no dropped frames while dragging an item or walking among 20 items (`pico-cli perf`).
- **Phase 1's checklist, perf gate and stop rule (R-01, R-02).** All still open, and the stop rule still decides whether the gesture and entity work holds.

### Human device checklist (PICO Space Pro, debug build; open, can wait for hardware per R-12)
Steps marked [outdoor] need the yard, in shade.
- [ ] New plan: ground check, then two markers with labels; the cyan poles stand where you pinched.
- [ ] Arm the raised bed and pinch the floor or ground 2–5 m away: a life-size bed appears where you pinched (within one grid step), facing you, with a soft shadow. Walk around it: it stays put.
- [ ] Place here puts it in front of you with about 1 m between your feet and its near edge; Keep placing adds one per pinch; a pinch more than 12 m away shows the notice [outdoor].
- [ ] Move by Move-then-pinch and by drag; the nudge arrows go the way you face; rotate, raise and lower, duplicate (a fence goes end to end), delete, undo, redo.
- [ ] The Item card shows the right size and price; the cost updates; the mini-map shows the items around you and turns with you.
- [ ] Buy from the dock: two taps leave the garden and open Amazon México search results. Buying from the Item pane opens them directly.
- [ ] Leave the garden and come back: pinch your two markers and the items reappear where they were.
- [ ] Walk toward a placed shed: it fades before you reach it; while you walk, nearby items fade, and they return once you stop.
- [ ] [outdoor] Place 10 items around your yard and walk among them for 5 minutes: they stay locked to the ground; record any drift.
- [ ] The dock never blocks what you're placing and follows when you walk away.

### Next
Say "Continue with the next phase in docs/PRD.md" to run Phase 3 (saved plans and site alignment). Without the headset it again builds on the defaults, and it would add to what the stop rule could undo.

## Phase 3 — Saved plans & site alignment
Done on the emulator, 2026-10-31. The human stayed on the emulator, so R-12's fallback applies again: the human device steps, the perf gate, Phase 1's stop rule (R-01, R-02) and Phase 2's real-mouse pass stay open. How anchors behave outdoors is the biggest unknown left. Saving, plans and Settings would survive a stop-rule failure; the anchor and re-alignment work may not.

### Done
- **Codecs and naming (task 1).** `PlanCodec`, `IndexCodec`, `PlanNaming`, `SaveConfig`, the five plan fixtures and `docs/schema/gaia-plan-v1.schema.json`.
- **Stores and autosave (task 2).** `FilePlanStore` with atomic writes and corrupt-file renames, and `AutoSaver` with its 800 ms debounce and flushes. `PlanLibrary` restores the plan at launch, off Main.
- **Anchors (task 3).** `AnchorNaming`, `AnchorStore`, `WorldAnchorStore`, `FakeAnchorStore` with FR-07's four modes, and `SiteAnchors`, which runs creates and removals in order.
- **Alignment (task 4).** `AlignmentFlow` gains LOADING_ANCHORS, ANCHOR_ONE, "Pinch my markers instead", Re-align with markers, Change markers, Cancel, Rebase in every state, and the refresh. `GardenSession` runs the flow's anchor requests and rebases on `recenter_detected` and on resume. In alignment steps the item and marker colliders are off, and in steps started from ALIGNED the plan shows per `FADE_MODE`.
- **Dock (task 5).** The full `SitePanel`, the Finding step, Cancel, and the banner row for the break reminder and a kept residual. The status line and pole labels were already in from Phase 2.
- **PlannerWindow (task 6).** The header's name button, Plans and Settings, `PlansPane`, `SettingsPane`, `PrefsSettingsStore`, and the "Couldn't save" snackbar. Label size, dock follow, fades, reduce motion and snap all read Settings now.
- **Safety (task 7).** The checklist's day and mode persist, and the break reminder shows its notice and banner.
- **Plan lifecycle (task 8).** New, Rename, Duplicate (new ids, no anchor ids), Delete (with its anchors) and Open, with names from strings.xml.
- **Tests and debug (tasks 9, 10).** `GardenScenarioTest`'s three visits, §5.7's Phase 3 rows and `state`'s new keys.

### Verification (emulator-5554)
Evidence is in docs/evidence/phase-3/, all on the final build at about 60 FPS, except the two captures and the file marked as a temporary build. Every check drives the session through DBG, so none of them proves a real pinch, drag or button press.

| Check | Result | Evidence |
| --- | --- | --- |
| `:app:assembleDebug`, `:app:assembleRelease` | Pass; 35.8 MB debug, 28.1 MB unsigned release | — |
| `testDebugUnitTest :core:test` | 280 of 280 pass, from clean: 266 in `:core`, 14 in `:app` | — |
| `:app:lintDebug` | Pass: 0 errors, 35 warnings. All are on template files and version reminders, except `ExportedReceiver` on the debug-only receiver and `PluralsCandidate` on `break_reminder`, which is always 15 minutes or more | — |
| Design-style verifier | PASS: 0 errors, 0 warnings, with 4 new color tokens | — |
| Plan schema | `plan_v1`, `plan_noboundary` and `plan_unknown_field` validate, and `plan_v2` is refused, under JSON Schema 2020-12 (`jsonschema` 4.26 in a throwaway venv outside the project) | — |
| Anchors after a restart | Markers → `anchor_created` for A and B; a bed and a tomato → `plan_saved`; `kill_now` and relaunch → `plan_loaded … items=2`; `anchors_load_started count=2`, `anchors_loaded count=2`, `align_done source=ANCHORS psi=0.00 tx=0.00 tz=-1.00 residual=0.00`. Both `state` lines have the same `items_xz` | 01_anchors.txt |
| One anchor | `anchor_mode one` → `align_done source=ANCHOR_ONE`, then `anchor_created marker=B ok=true` | 02_one.txt |
| Anchors fail | `anchors_load_failed`, `align_step step=GROUND_CHECK`; the §6.8 visit 2 spots → `align_done source=MARKERS psi=30.00 tx=1.50 tz=1.13 residual=0.00`, then `anchor_removed` × 2 and `anchor_created` × 2 | 03_markers.txt |
| Residual | B 0.5 m long → `align_residual_high residual=0.50`; `residual try` → PINCH_A; the right pinches → `residual=0.00` | 04_residual.txt |
| Rebase | Anchors: `recenter_detected dpos=1.00 dyaw=30.00`, `anchors_load_started`, `align_done source=ANCHORS psi=60.00 tx=5.13 tz=-0.95`, which matches the head's move by hand. Markers: `align_stale reason=recenter`, and `state` shows `stale=true` | 05_rebase.txt |
| Resume | `lifecycle container=garden state=background`, `state=foreground`, then `align_stale reason=resume` from markers, and the anchors reloading from anchors | 06_resume.txt |
| Plans | With the garden open: `stage_closed reason=plan`, `plan_created`; `plan_opened`; `plan_deleted` with `anchor_removed` × 2 | 07_plans.txt |
| Settings | `settings_changed` for every setting and back; the Item pane in feet and inches | 08_settings.txt, 08_imperial.png |
| Corrupt file | Through `run-as`: `plan_corrupt file=plans/<id>/plan.json`, renamed `plan.json.corrupt-<epochMs>`, and `plan_loaded` of the next valid plan, with no crash | 09_corrupt.txt |
| Real anchor store (added) | DBG `anchors real`, the SDK's own calls: `anchor_created ok=true` × 2; reopen → `anchors_loaded count=2 ms=529`; kill and relaunch → `ms=501`, `align_done source=ANCHORS psi=0.00 tx=0.00 tz=-1.00`. Deleting outside Full Space → `anchor_removed ok=false` × 2 and both ids in `orphanAnchors`; the next garden open → `ok=true` × 2 and the list empty | 10_real_anchors.txt |
| Live refresh (added) | A temporary build with `ANCHOR_TRANSFORM_LIVE = true`: `anchor_shift "0.03 0"` → `align_refreshed dpos=0.03`. Restored; `PlatformConfig.kt` has no diff | 12_refresh.txt |
| Screens | Match mockups 11, 19 and 20 in layout and text, without what later phases add: the Plans pane, Settings (upper, and lower from the temporary build), the Site panel, Re-align with its Cancel and the items as outlines, the residual step and banner, the Finding step, the break banner and the stale chip | 19_plans.png, 20_settings.png, 20_settings_lower.png, dock_site.png, dock_realign.png, dock_residual.png, dock_residual_banner.png, dock_finding.png, dock_banner.png, dock_stale.png |
| No FATAL or ANR | Nothing naming Gaia in the crash buffer, the main log or the events buffer since this emulator boot, no StrictMode lines, and no Gaia frames in the error log. Dropbox's two entries are from Phase 2's session this morning | 99_errors.txt |

**Emulator timing, recorded only** (the gate is on the headset), at 60/60 with 20 items: `plan_saved` 3–5 ms, `plan_loaded` 60 ms, `plan_visible` 175 ms, `catalog_loaded` 13 ms, `launch_window_shown` 529 ms, `stage_opened` 44–51 ms. Anchors to `align_done` take about 0.5 s on the real store here (11_perf.txt, 10_real_anchors.txt).

### Permissions in the merged manifest (§5.2)
Unchanged: only `com.uaybalam.gaia.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (androidx.core), in debug and release. Phase 1 found no required permission, so `SystemPermissionGate` asks for nothing and no `permission_result` lines appear.

### Deviations
- **Removing anchors waits for Full Space.** The SDK refuses anchor calls outside a Stage (confirmed: `ok=false`), and FR-35 closes the Stage before a delete, so a deleted plan's anchors go in an `orphanAnchors` list in `index.json`, and the next garden open removes them. The fake store removes at once, which is what 07_plans.txt shows.
- **`index.json` has two additions.** `orphanAnchors`, and `firstType` per plan for the Plans pane's tile until Phase 6's thumbnails. Readers ignore unknown fields, and the schema covers only the plan file.
- **`DBG anchors real` turns the real store on** whatever `ANCHORS_AVAILABLE` says, so the emulator and headset can try it without a rebuild. A normal build still follows the config, which stays false.
- **`AnchorStore`'s shape.** `create` returns `AnchorCreate` rather than `Result`, and `load` returns `AnchorLoad` with a reason rather than a bare map, so `anchors_load_failed` and `anchor_created` can say why. The update subscription keeps held anchors current on UPDATED and LOADED; a load asks again until its deadline rather than relying on events.
- **Colliders are off in every alignment step,** as SP-06's table says, not only in steps started from ALIGNED as FR-06 words it.
- **Behavior the PRD leaves open:**
  - "Dock follows me" off means no automatic glides, but past 5 m the dock still comes back, so Leave garden stays in reach (D-27).
  - Duplicate opens the copy, like New, and clears "Last visit".
  - Back on the first pinch of a step started from ALIGNED is Cancel.
  - The break banner stays until you leave the garden. A residual kept with Use anyway keeps its banner until the next fresh alignment.
  - A units change resets the grid step to that system's default, because the choices differ.
  - Settings win over a plan file's units and region when it opens, without changing `updatedAt`.
  - `plan_loaded` also fires on Open, and `cost_total` when a plan opens.
- **UI differences from the mockups and UI text:**
  - The banner's 1 dp border is dropped (rule R10), and it has 8 dp gaps, so content is 464 dp tall with it rather than 480. With four tools on the rail nothing needs more until Phase 5.
  - The banner's Leave garden is a custom pill: a `Button` has no room for the words at 131 dp.
  - Store rows are `Option` alone, not `ListItem` + `Option`: an `Option` holds its own label.
  - `plan_meta` is a plural, so one item doesn't read "1 items".
- **Evidence.** The PRD's check 07 expects "Plan 2", but check 01 already made one, so that `plan_new` makes "Plan 3". The name isn't logged; `PlanNamingTest` covers it, and 19_plans.png shows "Plan 2" from a first `plan_new`. `12_refresh.txt` and `20_settings_lower.png` come from a temporary build, because nothing else can scroll the pane or turn the refresh on.
- **The 70 × 70 m scenario** in §6.8 waits for Phase 4's corners.
- **Files beyond the PRD's list.**
  - `:core`: `settings/AppSettings`, `garden/AnchorError`, and a `Units.gridStep` helper.
  - `:app`: `domain/{PlanLibrary,SiteAnchors,SettingsSession}`, `inspector/PaneParts`, the `ic_gaia_{plans,settings,chevron_down}` icons, and `FilePlanStoreTest`.
- **On the PRD's list but unchanged.** `SystemPermissionGate.kt` and the manifest (no permission required), `SafetySchedule.kt` (it already takes the stored day), `FrameDriver.kt` and `DebugCommandReceiver.kt`. The checklist and break tests are in `SafetyScheduleTest`.
- **Log lines beyond §5.7.**
  - Extra DBG: `anchor_mode hold`, `anchor_shift`, `break_now`, `pane`, `align_cancel`, `pinch_instead` and `fade_walking`.
  - Extra EVT line: `plan_save_failed id reason`.

### Known issues
- **Anchors far from the user may not load.** The knowledge base says to keep anchors within 3 m of the user, with retrieval reaching 5 m at most. FR-07 creates both while you stand at B, so A can be up to 60 m away. ANCHOR_ONE and the marker pinches cover a lost anchor. If A rarely loads on the headset, creating each anchor at its own marker would be a small change.
- **Low contrast on light glass, more of it.** Besides the accent cost and aligned chip, the green "Anchors saved" line, the banner's text, the "Check alignment" chip and the Plans pane's Delete are hard to read on the emulator's bright glass. The mockups' glass is dark, so the headset's readability step decides.
- **`hmd_jump` reads as a recenter now,** which is correct, and restarts the marker steps or marks the alignment stale. Scripts have to walk with `hmd_pose` between pinches. CLAUDE.md has the note.
- **`recenter` needs frames under 50 ms apart,** so it can't fire at 2–3/60 on the emulator. The runs here held 60/60, with the display kept awake by `caffeinate`.
- **Emulator state.** Started for this phase and left running, with Gaia stopped and installed at the final build. No other project's app was on screen, and the browser wasn't open, so no capture needed cropping.
- **Still from earlier phases.** `WindowLeaked` at every Stage close, `AttachmentPanelComponent already exists` at each open, `perf.doctor` warns, and Pillow waits for Phase 5.

### Still open on the emulator
Phase 2's pass with real mouse gestures. Its steps are in that phase's section, and it would also be the first real test of Re-align's pinches.

### Still open on the headset
- **Perf gate.** `plan_saved ms` ≤ 50 with 20 items; `plan_loaded ms` ≤ 100; anchors → `align_done` within 8 s; `plan_visible ms` ≤ 500; no frame drops during autosave.
- **Phase 1's and Phase 2's checklists, perf gates and the stop rule (R-01, R-02).** All still open.

### Human device checklist (PICO Space Pro; open, can wait for hardware per R-12)
Steps marked [outdoor] need the yard, in shade. Anchors stay off in a normal build until Phase 1's anchor probe flips `ANCHORS_AVAILABLE`, so run DBG `anchors real` first to test them.
- [ ] [outdoor] Set markers on two real landmarks and place 5 items; leave the garden, restart the app and go back: the items are where you left them. Tape one bed corner against a real reference: within 0.15 m (record cm and whether anchors or markers aligned it).
- [ ] Restart the headset and go back: record which source aligned and the offset.
- [ ] [outdoor] Come back on another day or in different light: record whether the anchors load and the offset.
- [ ] Duplicate the plan (its markers have no anchors) and open it in the garden: pinch the two markers and the plan appears in place; pinch one marker 0.5 m off on purpose and the residual warning appears.
- [ ] Recenter in the garden: an anchor alignment fixes itself; a marker alignment shows "Check alignment", and Re-align works.
- [ ] Take the headset off for 30 s and put it back on: the plan is still in place, or the chip asks you to check.
- [ ] Settings: imperial units everywhere; a 15-minute break reminder; the checklist once a day versus every visit.

Added to the PRD's steps:
- [ ] [outdoor] Far anchors: set markers 15 m or more apart, then come back and open the garden standing at A, then at B. Record which anchors load from where (`anchor_loaded`, `anchors_loaded`), and how long they take.

### Next
Say "Continue with the next phase in docs/PRD.md" to run Phase 4 (map the property in place). Without the headset it again builds on the defaults, and it would add to what the stop rule could undo.

## Phase 4 — Map the property in place
Done on the emulator, 2026-10-31, with the checks that need 60/60 on 2026-11-01. The human stayed on the emulator, so R-12's fallback applies again: the human device steps, the perf gate, Phase 1's stop rule (R-01, R-02) and the pass with real gestures stay open. **This phase leans on real pinches more than any before it, and none has run anywhere.** Walked corners, moved corners, tape ends and pins all come from a ground pinch. If pinches turn out inaccurate, "at my feet" and typed lengths are the fallback; the geometry, rules and Plot pane would survive either way.

### Done
- **Geometry and site frame (task 1).** `PolygonOps`, `Dist`, `SiteFrame` and the four configs. ψ0 reaches snap, placing, drag, nudge, duplicate, the ground grid and every size or position the user reads. `Obb` caches its axes, so rules don't recompute trig on every read. `mockup_homestead.json` is a test resource, and all of §6.8's numbers hold in `MockupPlanTest`.
- **Boundary and plan actions (tasks 1, 2).** `BoundaryEditor`, `BoundaryWalk`, `FenceEdge`, `SquareToEdge`, `Measure`, and the reducer's boundary, fence, measurement and pin actions, with their refusals.
- **Editor modes (task 2).** WALKING with its pause while the alignment is stale, MEASURING, PINNING, MOVING_CORNER, the corner, edge and pin selections, and the rest of SP-06's table.
- **Alignment (task 3).** CORNERS (a first visit with a boundary, and Re-align by two corners) and FIT, with the corner list and the side offer. §6.8's 70 × 70 m scenario, which Phase 3 had to leave out, is in `GardenScenarioTest`.
- **Overlays (task 4).** `MappingOverlays` and `FlagAtlas`: the ribbon, lettered flags, "+" posts, the walk line and its live side, tapes with ticks, clearance lines, pins and warning outlines, each layer one merged mesh built off Main. Edge labels, clearance numbers and "Overlaps" go through `LabelAssembler`. Colliders are pooled plain entities that follow the mode (SP-06, SP-12).
- **Dock (task 5).** `BoundaryPanel`, `MeasurePanel`, `PinPanel`, the rail's three new tools, the corner list and side offer in `AlignStepPanel`, Re-align by two corners in `SitePanel`, status, clearances and Square to edge in `ItemPanel`, and the mini-map's boundary, pins, walk line and highlighted corners.
- **PlannerWindow (task 6).** The plot chip, `PlotPane`, Summary's boundary fact and warnings, the Item pane's status, clearances and site-frame position, and the footer's warnings chip.
- **Rules (task 7).** `PlacementRules`, `ItemStatus`, `Clearances` and `domain/PlanRules` on `Dispatchers.Default`. A plant in a bed sits on the soil even when a warning outranks IN_CONTAINER.
- **Debug (task 8).** §5.7's Phase 4 rows, including `seed_plan`, `realign corners` and `state`'s new keys.

### Verification (emulator-5554)
Evidence is in docs/evidence/phase-4/, all on the final build. The main run was at 2–4/60 because the Mac stayed locked, so it checks the logic only. On 2026-11-01 the recenter mid-walk and the timings ran at about 60/60, and so did a second full pass. Every check drives the session through DBG, so none of them proves a real pinch, drag or button press.

| Check | Result | Evidence |
| --- | --- | --- |
| `:app:assembleDebug`, `:app:assembleRelease` | Pass; 35.9 MB debug, 28.5 MB unsigned release | — |
| `testDebugUnitTest :core:test` | 450 of 450 pass, from clean: 436 in `:core`, 14 in `:app`. That includes `PlacementRulesTest`'s 200 items in under 50 ms on the JVM | — |
| `:app:lintDebug` | Pass: 0 errors, 36 warnings. All are on template files and version reminders, except `ExportedReceiver` on the debug-only receiver and `PluralsCandidate` on `break_reminder` and `tap_again_discard`, which are always above one | — |
| Design-style verifier | PASS: 0 errors, 0 warnings, with 7 new color tokens | — |
| Walk the line | Four `ground_tap`s and a fifth near the first corner → `boundary_walk_finished vertices=4 area=80.00 perimeter=36.00`, `plot_changed shape=POLYGON vertices=4 area=80.00 perimeter=36.00 source=WALKED` | 01_walk.txt |
| A typed side | `edge_len "2 9"` → `area=85.00 perimeter=37.05 source=EDITED`; `undo` → `area=80.00` | 02_edges.txt |
| Fence an edge | `fence_edge edge=0 panels=6 length=10.00`, `cost_total region=MX amount=3600 count=6` | 03_fence.txt |
| Place by two corners | `plot_rect "15 10"` → `align_started from=corners`; the pinches → `corners_matched i=0 j=1 residual=-0.38`; `side_offer update` → `side_updated edge=0 from=15.00 to=14.62`, `area=146.20 perimeter=49.24 source=EDITED`, `align_done source=CORNERS psi=0.00 tx=7.31 tz=5.00 residual=0.00`, `markers_set dist=14.62` | 04_corners.txt |
| Fit | `boundary_fitted psi=0.00 residual=0.00`; the two `state` lines show the vertices moved by +1.00 in x (`-1:0,11:0,…` → `0:0,12:0,…`) and the same `items_xz` | 05_fit.txt |
| Measure | `measure_added index=0 length=12.81` | 06_measure.txt |
| Pins | `pin_added … kind=WATER`, `pin_renamed` | 07_pins.txt |
| Rules | `rules_evaluated items=4 warnings=2 outside=0`, `state` with IN_CONTAINER; `clearance_shown … n=2 min=1.40`; `outside=1`; `item_rotated … yaw=0.00` | 08_rules.txt |
| PlannerWindow | The Plot pane's sides, and the Summary pane brought to its warnings by the chip's path (DBG `warnings_chip`) | 09_plot.png, 09_planner.png |
| Walk behavior (added) | Undo corner; Cancel needs a second tap at 2+ corners; a crossing walk → `plot_edit_rejected op=set_boundary reason=BOUNDARY_SELF_INTERSECTS`, `notice key=boundary_cross`, still WALKING with its corners | 10_walk_behavior.txt |
| Alignment lost mid-walk (added) | DBG `pause_resume` → `align_stale reason=resume`; the next pinch → `boundary_corner_ignored reason=stale`, corners kept; Re-align with markers → `align_done`, and corner 3 is added | 10_walk_pause.txt |
| Recenter mid-walk (added) | At 60/60, DBG `recenter` → `recenter_detected dpos=1.00 dyaw=30.00`, `align_stale reason=recenter`; the next pinch → `boundary_corner_ignored reason=stale`, still WALKING; Re-align with markers → `align_done source=MARKERS psi=0.00 tx=0.00 tz=0.00 residual=0.00`; the next pinch → `boundary_corner_added n=3`, so the two corners were kept | 10_walk_recenter.txt |
| Full pass at 60/60 (added) | `main` through `stage` again with no timeouts. Apart from ids and timings, every line that records a state change matches the main run, except that one `state` line in `12_mockup` reads `faded=9` where the main run's reads `faded=12`. That count depends on the moment: the frame loop evaluates fades more often at 60/60, so `items_faded … reason=walking` logs 27 times in these files against the main run's 11 | pass-60fps/ |
| StrictMode (added) | With debug lines turned on for the tag and a live capture across that pass: 30 `DiskReadViolation`s, 10 per launch, all from the SDK loading its native library in `launch(::mainApp)`, up to 209 ms. None from Gaia's own code or other processes, no leaked closables, and no `AndroidRuntime` lines among 1,090 lines on Gaia's tag. Known issues has why earlier scans missed this | 99_capture.txt |
| Corner tools (added) | `corner_select`, `corner_insert` (+ post), `corner_delete`; a far move → `notice key=walk_closer`; a crossing move → `plot_edit_rejected op=move_vertex reason=BOUNDARY_SELF_INTERSECTS`; a tape snapping to corners → `measure_added index=0 length=14.14`; `realign corners` and Cancel | 11_tools.txt |
| Mockup plan (added) | `fixture_plan mockup` → `rules_evaluated items=33 warnings=0 outside=0`; the first bed → `clearance_shown uid=i_m01 n=3 min=0.70`; a kill and relaunch keeps the boundary, 2 tapes and 2 pins | 12_mockup.txt |
| Screens | Match mockups 05, 06, 09, 12, 13, 14 and 17 in layout and text, without what later phases add. The Plot pane, corner list and side offer have no mockup, so they follow UI-06 and UI-18 | dock_walk.png, dock_edges.png, dock_item.png, dock_measure.png, dock_pins.png, dock_corner.png, dock_corner_step.png, dock_side_offer.png, dock_site.png, 14_summary.png, 17_item_pane.png |
| Garden overlays | From the fixed camera: the ribbon, flags, "+" post, edge and clearance labels, tape, pins and warning outlines, and a walk with its live side | stage_overlays.png, stage_walk.png |
| No FATAL or ANR | Nothing naming Gaia in the crash buffer (empty), the events buffer (from 14:42 on 2026-10-31) or the system buffer's ANR lines (from 20:41 that day), all of which go back past the final build's first run at 21:42. No Gaia frames in the last process's error log. Dropbox's two entries are from Phase 2's session on 2026-10-31 | 99_errors.txt |

**Emulator timing, recorded only** (the gate is on the headset; 13_perf.txt): at about 60/60 on 2026-11-01. A sample counted only when every frame rate reading within 2 s of it was 45/60 or more, and none had to be left out.
- `overlays_built` with `seed_plan "50 64 50 20"`: a typed side (4 layers) has median 35 ms, p95 46, max 50; a selected corner (1 layer) has median 17 ms, p95 24, max 85. Both are under the 100 ms p95 the headset has to meet, though this doesn't stand in for it. The first build of every layer took 176 ms, once.
- `rules_evaluated`: median 1 ms, p95 2 at 50 items; median 3 ms, p95 3 at 200 items with 64 corners, against the headset's 20 ms.
- A walk on a small plan (0 items, up to 3 corners) held 60–61 FPS, with `FrmLate` summing to 15 over 58 s. That isn't the gate's plan, so its "no dropped frames" is still unmeasured.
- **At 2/60, with the Mac locked (2026-10-31):** a typed side had median 609 ms, p95 978; a selected corner had median 623 ms, p95 987; the first build took 2,911 ms. Creating a mesh seems to wait for a frame, and the frame loop ran at about 1 Hz. Four layers took as long as one once they were made in parallel; made in turn, they took 1–3 s. Rules had median 5 ms at 50 items and 10 ms at 200; before the box tests, median 58 ms, p95 74.
- With the mockup plan's 33 items, at 2–4/60: `plan_saved` 13 ms, `plan_loaded` 39 ms, `launch_window_shown` 797 ms, `garden_ready` 3,351 ms (frame-bound).

### Permissions in the merged manifest (§5.2)
Unchanged: only `com.uaybalam.gaia.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (androidx.core), in debug and release.

### Deviations
- **Dead pinches.** SP-06 says flags, posts, pins and marker poles ignore a pinch in most modes. A pinch at a marker standing on a real corner while walking, or closing the loop on the first corner's flag, would do nothing. So where the table says Ignored, those colliders are off and the pinch reaches the ground: markers and pins answer only in IDLE and MEASURING, flags in IDLE, MEASURING and MOVING_CORNER, posts only in IDLE. Walked corners' flags have no collider, and the old boundary hides during "Walk it again".
- **Hiding anything pinchable also removes its collider,** because `enabled = false` is documented only as not rendering.
- **`MappingOverlays`, not a bigger `OverlayAssembler`,** which keeps the markers and the selection. `FlagAtlas` is one letter atlas with yellow and orange rows, and each layer is one merged mesh: a texture or mesh per flag would have been 64 of each. A build's layers are created in parallel, because each creation waits for a frame. The knowledge base doesn't say whether that's allowed.
- **The rail while walking** only switches between Boundary and Site, and the others dim, so FR-17's Re-align stays in reach without ending the walk. Leaving the garden discards a walk without the second tap.
- **Labels from pure code.** `AlignmentFlow.reduce` takes a `cornerLabel` function, like Phase 3's `PlanNames`, so strings stay in res. `PinKind.defaultLabel` is in `:core`, because `PinsTest` needs it, with the same text as the chips.
- **A fitted RECT stays rotated.** Update side uses `SetEdgeLength` on a rotated RECT, because `SetRect` would un-rotate it.
- **Corners under 3 m apart** go on to PINCH_A(NEW_MARKERS), like over 60 m: on a tiny plot `SetMarkers` would refuse edge 0's corners and leave no way to edit.
- **Corner residuals have their own words.** F6 says "Your markers … than last time", which is false for corners on a first visit, so there are two extra strings, and `clear_overlaps_boundary` for F13's overlap with a boundary.
- **Status line.** UI-17 shows it only with a warning, but D-39 and the human step read "In Raised garden bed", so it also shows for in-container items, without warning styling.
- **The site frame's reach.** `Nudge`, `Dragging.candidate`, `Duplicator`, the grid and DBG `place` take ψ0 as well as `Snap` and `PlaceMath`, so copies land on the site grid. There's no `GridPlanner` class: the grid is an entity in `GardenAssembler` with yaw ψ + ψ0. FR-11's references have ψ0 = 0 and don't change.
- **Undo logs the plot.** Undo restores content without the reducer, so the coordinator logs `plot_changed` and `site_frame` on undo and redo when the plot changed. Check 02 expects it.
- **The live length** refreshes its line at `LIVE_HZ` 10 and its label at 2 Hz, because each new string redraws the label atlas.
- **PRD wording.** FR-04 says `corner_selected n`, §5.7 says `i`: it's a 0-based `i`, per CLAUDE.md's rule. `boundary_corner_added edge` is the index of the side just finished, which the PRD doesn't define. `overlays_built` also has `layers`.
- **Names in lines.** FR-22 writes "Raised garden bed 2" and "Chicken coop"; FR-20 writes plain names. Clearance lines number a type only when the plan has more than one, and warnings keep plain names.
- **Event order.** `side_updated`, `align_done`, `plot_changed`, `markers_set`, where the PRD's check lists `plot_changed` before `align_done`. All four are there.
- **Early and late.** `fixture_plan mockup` is Phase 6's row, but comparing screens needs it now, so it's a debug asset and command a phase early. `Hull` is on FR-15's list, but Phase 5's task list creates it, so it waits.
- **UI differences from the mockups and UI text:**
  - The measure rows' highlight is local to `MeasurePanel`, because nothing else depends on it, so no DBG path reaches it and no capture shows it.
  - Notices `boundary_few` and `boundary_many` and the string `walk_paused` are extra: their rejections have no F13 text, and FR-17's pause needs words.
  - The dock tool goes back to Add on each visit.
  - The header's name button is capped at 240 dp with an ellipsis, so a 40-character name can't push "Go to garden" off the window now that the chip sits beside it.
  - §6.8 says mockup 04's status line reads "11.6 m". Its position is 11.65 m from marker B, which shows as 11.7 m.
- **Files beyond the PRD's list.**
  - `:core`: `plan/{Corners,PlotEvents}`, `editor/Measure`, `mesh/BoundaryMeshBuilder`.
  - `:app`: `ecs/{MappingOverlays,FlagAtlas}`, `domain/PlanRules`, `dock/DockParts`, `ui/common/PlanText` (the plan's `ItemText`), the `ic_gaia_{measure,boundary,plot,feet,fence,square_edge}` icons.
- **On the PRD's list but unchanged.** `MapLayout.kt`, `PlanSession.kt`, `FrameDriver.kt` and `DebugCommandReceiver.kt`, `Rejection.kt` (it already had these values) and `OverlayAssembler.kt` (see above).
- **Log lines and DBG beyond §5.7.** Extra DBG: `fixture_plan`, `pane plot`, `warnings_chip`, `edge_select`, `corner_feet`, `measure_feet`, `pin_select`, `walk_cancel_tap`.
- **`BOUNDARY_SNAP_M` only reaches a test.** FR-16 names it for typed moves, but no screen types a corner's position in this phase: typed lengths use `SetEdgeLength`.
- **Small changes to earlier work.** The ground grid swaps its mesh in place, which ends the `ModelComponent already exists` line that has logged since Phase 2. `Polygon.contains` and `rectInside` skip edges nowhere near the point or footprint, which took `rules_evaluated` at 200 items and 64 corners from 58 to 11 ms here, with the same results.

### Known issues
- **Real pinches are the biggest unknown.** See the top of this section. Pinch-at-a-distance error on real ground, and how far a corner lands from its stake, are what the first device steps measure.
- **Mesh creation in parallel isn't documented.** No crash in this phase's runs, and Gaia's assemblers already overlap on `Dispatchers.Default`, but the headset is the real test. If it misbehaves, one line goes back to creating them in turn.
- **`overlays_built` swaps on Main** after the off-Main work. The swap itself is small, but PERF's 4 ms per frame hasn't been measured.
- **Low contrast on light glass,** as in Phase 3: the amber corner card and the warnings chip are hard to read on the emulator's bright glass, and the mockups' glass is dark. The headset's readability step decides.
- **Checks that need 60/60 need the emulator's window showing the whole time.** `recenter` can't fire at 2–3/60, because it needs frames under 50 ms apart, and timings mostly measure the frame loop down there. The rate follows whether the window is covered, not which app is in front, so these two checks had to wait for it. CLAUDE.md has the details.
- **StrictMode's disk checks were blind until this pass, in every phase.** This emulator sets `log.tag=I` (`ro.build.type=user`), so debug-level lines never reach the log, and StrictMode's thread policy reports disk access at debug level. So "no StrictMode lines" in Phases 1–3's rows says nothing about disk access on Main. 99_capture.txt is the first real check, and it covers only what that pass goes through, which isn't everything from Phases 1–3 and doesn't include `recenter` or `perf`. The headset's build may set the same level, so a check there needs the same `setprop`.
- **The main log buffer reaches back only about 4 minutes with a Stage open.** The system's MR services log about 30,000 lines a minute (`MRService`, `PxrSenseClient`, `PxrCompositor`), against about 47 on Gaia's tag. A section that waits longer loses its first EVT lines, and a scan after a run sees only its end.
- **The Plot pane is reachable while the garden is open behind it,** so its edits drop a selected corner or side that stops existing. Nothing tests that with real gestures.
- **Emulator state.** Left running, with Gaia stopped and installed at the final build, and `log.tag.StrictMode` cleared again. No other project's app was on screen, and the browser wasn't open, so no capture needed cropping.
- **Still from earlier phases.** `WindowLeaked` at every Stage close, `AttachmentPanelComponent already exists` at each open, `perf.doctor` warns, and Pillow waits for Phase 5.

### Still open on the emulator
- **The pass with real mouse gestures,** from Phase 2, now also covers the rail's three tools, the Boundary, Measure and Pins panels, and the Plot pane's fields. Computer use can't target the emulator's bare `qemu-system-aarch64` process, so it's a human step. Nothing in this phase has pressed a real button.

### Still open on the headset
- **Perf gate.** `overlays_built ms` ≤ 100 p95 with a 64-corner boundary, 20 measurements, 50 pins and 50 items, built with DBG `seed_plan "50 64 50 20"` (200 items in Phase 7); `rules_evaluated ms` ≤ 20 at 200 items (Phase 7 confirms with `seed_plan`); no dropped frames while the walk's live segment updates.
- **Phase 1's, 2's and 3's checklists and perf gates, and the stop rule (R-01, R-02).** All still open.

### Human device checklist (PICO Space Pro; open, can wait for hardware per R-12)
Steps marked [outdoor] need the yard, in shade.
- [ ] [outdoor] Walk your real property line (or a 20 × 20 m area marked with four stakes), corner by corner: the ribbon follows the real line; each corner flag is within 0.20 m of its stake (record per corner).
- [ ] Type a side length you measured with a tape: the corner moves along that side.
- [ ] Fence one edge: the panels line it just inside the boundary, stopping short of the corners; the count and cost make sense.
- [ ] Square to edge: a bed placed at an angle near a fence side turns parallel to it.
- [ ] Indoors, type your plot's size in the Plot pane; in the garden, "Place your plot" by pinching two real corners: it lands on them, and the side offer shows the length you measured.
- [ ] Measure a distance you taped first: the tape reads within 0.10 m up to 10 m.
- [ ] Select a bed near the fence line: the clearance lines and numbers match reality within 0.10 m.
- [ ] Drop pins at the water spigot and a tree; they show on the mini-map.
- [ ] A tomato pinched into a raised bed sits on its soil and reads "In Raised garden bed"; crowded tomatoes say "Too close"; a bed across the boundary says "Outside the boundary".
- [ ] Controller only: walking the boundary, moving corners, measuring and pins all work.

### Next
Say "Continue with the next phase in docs/PRD.md" to run Phase 5 (life-size models, sun and shadows). It needs Pillow first: `brew install pillow` or a git-ignored venv, your choice. Without the headset it again builds on the defaults, and it would add to what the stop rule could undo.

## Phase 5 — Life-size models, sun & shadows
Done on the emulator, 2026-11-01, with the timings at 60/60 on 2026-11-02. The human stayed on the emulator, so R-12's fallback applies again: the human device steps, the perf gate, Phase 1's stop rule (R-01, R-02) and the pass with real gestures stay open. **Only the headset can show how the models look in daylight, and whether their lit sides and shadows line up with the real sun.** The emulator has no real sun or camera feed, so here that's checked by numbers, by plain boxes under a known sun, and by an independent calculation of where the shadows fall.

### Done
- **Models tool (task 1).** `tools/gen_models.py` and `tools/models/*`: every `farm.js` factory ported part for part, the six new models, the seeded generator, flat shading, both palettes, hulls and thumbnails. Pillow is in the git-ignored `tools/.venv`, as the human chose. The output is deterministic, and `--self-test` reads all 20 back with 0 problems.
- **Assets and loading (tasks 2, 3).** `GmeshCodec` with the per-material split, `AssetModelRepository` behind `ModelSource`, and the palette and glass materials per `LIGHT_MODE` in `MaterialSet`.
- **Models in the garden (task 4).** `ItemAssembler` shows the model, its glass, its `PH_` box or its outline. Colliders come from `meta.json`'s bounds, and an item past the render radius loses its collider. A missing model falls back to its box. `LodPlanner` runs at 2 Hz.
- **Thumbnails (task 5).** `ThumbnailRepository` decodes them once on IO, and `ThumbnailTile` shows them in the Add and Item panels and the Item pane. The swatch stays as the fallback, and in the Plans pane until Phase 6.
- **Sun math (task 6).** `SolarPosition`, `SunDirection`, `SunClock`, `SunReadout`, `Hull`, `ShadowMath`, `SunConfig`, `ShadowConfig`, and `SetLocation` and `SetNorth` in the reducer, with undo.
- **Sun in the garden (task 7).** `SunSession`, `SunLightAssembler`, sun shadows in `ShadowAssembler`, `SunPanel`, the rail's Sun tool, the mini-map's "N", and the Plot pane's location, north and D-42 rows.
- **Ground planes (task 8).** `GroundSource`, `FlatGroundSource`, `PlaneGroundSource`, `GroundSession`, `FakeGroundSource` and the Site panel's Detect ground row, all behind `GROUND_MODE`, which stays `FLAT`.
- **Limits and debug (tasks 9, 10).** `OverlayLimitsTest`, §5.7's Phase 5 rows and `state`'s new keys.

### Models tool report
```
id           tris  height catalog  width  depth  fp W  fp D  over  hull subs
tomato        900   1.066    1.10   0.58   0.57  0.60  0.60  0.94    35    1
lettuce       188   0.102    0.15   0.29   0.30  0.30  0.30  0.99    42    1
grape        2028   1.461    1.45   1.24   1.21  1.80  1.00  0.64    42    1
corn          348   1.841    1.85   1.05   1.04  1.00  1.00  1.01    44    1
pumpkin      1564   0.408    0.40   1.07   1.10  1.50  1.50  0.73    58    1
herbspiral    708   0.550    0.55   1.28   1.28  1.50  1.50  0.85    43    1
fruittree    1096   2.766    2.85   2.28   2.00  3.00  3.00  0.36    43    1
berry        1628   1.129    1.20   0.96   0.92  1.00  1.00  0.93    40    1
compost       344   0.620    0.65   0.82   0.82  0.90  0.90  0.91    32    1
coop          332   1.436    1.45   1.28   1.52  1.30  1.60  0.95    27    1
bed           258   0.420    0.42   1.88   1.08  1.90  1.10  0.99    24    1
greenhouse    280   1.685    1.70   1.62   1.92  1.70  2.00  0.96    18    2
shed          176   1.787    1.80   1.70   2.60  1.80  1.60  0.91    27    2
barrel       1136   0.960    0.96   0.86   0.92  0.90  1.00  0.95    41    1
beehive       144   1.170    1.17   0.72   0.85  0.75  0.90  0.96    20    1
fence         228   0.930    0.95   1.90   0.11  1.90  0.20  1.00    22    1
tank         1828   1.450    1.45   1.20   1.27  1.20  1.20  1.06    39    1
solar          72   1.059    1.10   2.04   1.05  2.00  1.20  1.02    20    1
path           48   0.060    0.05   1.00   0.60  1.00  0.60  1.00    15    1
hutch          96   1.020    1.00   1.32   0.84  1.20  0.70  1.07    15    1
total: 20 models, 13402 triangles, 1651950 bytes
```
Every height is within 0.084 m of the catalog's, no non-plant overhangs too far below 0.5 m, and the palette has 45 colors against a limit of 64. Assets take 1.4 MB for the models and 300 KB for the thumbnails.

**Port quirks, kept on purpose (R-14).** Say if you want any changed:
- The shed's gables are 3-sided cones turned 90°, so they reach 0.65 m past the front and back at roof height. That makes its bounds, and so its collider, 1.70 × 2.60 m against a 1.60 m deep footprint, and a pinch just in front of the shed would hit it.
- The coop's ramp plank tilts the opposite way from its rungs.
- The coop's hidden cone in `farm.js` is skipped, since it can't be seen.
- The tomatoes are mostly inside the foliage.

### Verification (emulator-5554)
Evidence is in docs/evidence/phase-5/, all on the final build. The main run was at 2–4/60 because the emulator's window was covered, so it checks the logic. Every check drives the session through DBG, so none of them proves a real pinch, drag or button press.

| Check | Result | Evidence |
| --- | --- | --- |
| `:app:assembleDebug`, `:app:assembleRelease` | Pass; 37.7 MB debug, 29.2 MB unsigned release | — |
| `testDebugUnitTest :core:test` | 512 of 512 pass: 498 in `:core`, 14 in `:app` | — |
| `:app:lintDebug` | Pass: 0 errors, 36 warnings, the same kinds as Phase 4 | — |
| Design-style verifier | PASS: 0 errors, 0 warnings, no new color tokens | — |
| Models tool and reference | `gen_models.py --self-test`: 20 models read, 0 problems. `farm.js`'s SHA-256 is unchanged | — |
| Load | `models_loaded count=20 tris=13402 ms=103` | 01_models.txt |
| All 20 models | 20 `item_placed … source=debug`. They're textured, lit and correctly colored, so `FLIP_V` and `WINDING_CCW` hold, and the greenhouse glass is see-through. `models ph` shows the boxes | 02_all_models.txt, 02_all_models.png, 02_ph.png |
| Light modes | `light_mode mode=lit_shadows`, `lit` and `unlit_baked`, with `state`'s `light_on` true, true and false, then back to `lit_shadows` | 03_light.txt, 03_light_*.png |
| Sun | `north_set deg=0.0 source=TYPED`; `sun_updated mode=CHOSEN az=68.6 el=79.7 minute=720`, `light_dir source=sun`; `shadows_built items=20`; at 05:00 `sun_updated … az=58.5 el=-13.6 minute=300`, `light_dir source=fixed`, and `state` reads `light_on=true sun_el=-13.56 shadows=false` (see Deviations); `sun_updated mode=NOW`. A low sun at 18:00 is added | 04_sun.txt, 04_sun_noon.png, 04_sun_evening.png, 04_sun_below.png |
| Which sides are lit (added) | Plain boxes at yaw 0 with north up the plan. At 18:00, with the sun on the −X side, faces toward −X are bright and faces toward +X are dark. At 07:00, with the sun on the +X side, it's the reverse. Faces toward the camera (+Z) are dark in both, since the sun is a little toward −Z | 04_light_evening_ph.png, 04_light_morning_ph.png |
| North | `north_set deg=270.0 source=FACED`, then `north_set deg=0.0 source=TYPED` | 05_north.txt |
| Distance | `lod_state near=0 ph=20 hidden=0` at z 30, `near=0 ph=0 hidden=20` at z 60, `near=20 ph=0 hidden=0` back at −8 | 06_lod.txt |
| Floor planes | `ground_mode fake` and `fake_floor` → `ground_planes count=1`; `items_dy` shows 0.12 on the fruit tree only; Detect ground off → `ground_planes count=0` and no autoDy; on again → 1; `ground_mode flat` → no autoDy. The row shows only under a plane source | 07_planes.txt, 07_detect_ground.png |
| Item states (added) | `fade on` → `items_faded count=20 reason=manual`: outlines only, and the greenhouse glass goes too. `models miss greenhouse` → `model_missing type=greenhouse` and its box. `models real` brings it back | 08_item_states.txt, 08_faded.png, 08_missing.png, 08_back.png |
| Real plane tracking (added, recorded only) | `ground_mode planes` on the simulated room → `ground_planes count=1`, the room's FLOOR at y 0.40, so items within 3 m get autoDy 0.40 (see Known issues) | 09_real_planes.txt |
| Plan data (added) | Undo and redo step through `north_set` and `location_set`. After a kill and relaunch `plan.json` keeps the location and north. Neither coordinate appears on any Gaia log line in the buffer (PRIV-02) | 10_plan_data.txt |
| Plot pane | Location, north and the D-42 note: it shows under `sun_tz Asia/Tokyo` and not under America/Mexico_City, for a plot at −100° | 11_plot_pane_note.png, 11_plot_pane.png |
| Thumbnails | The Add panel, Item panel and Item pane match mockups 01, 09 and 17 in layout and pictures | 12_dock_add.png, 12_dock_item.png, 12_item_pane.png |
| Mockup plan and Sun panel | `fixture_plan mockup` with `sun_tz America/Mexico_City` → `sun_updated mode=CHOSEN az=289.3 el=17.0 minute=1080`, and the readout "Sun 71° west of north, 17° up". The panel matches mockup 07, apart from the light glass (see Known issues). Without a location or north it shows F9's text, the primary button and the fields. `garden_ready` reads `tris=12374 items=33` | 13_screens.txt, 13_sun_panel.png, 13_sun_needs.png |
| Shadows against the math (added) | The mockup plan moved in front of the fixed camera by re-aligning its markers. The red outlines are a separate calculation in Python, from FR-27's direction, `meta.json`'s hulls and the plan, with the camera fitted to two known ground points. They lie on the dark shapes the app drew at 18:00 and 07:00, including the long ones reaching toward the camera at 07:00 | 13_sun_shadows.png, 13_sun_morning.png, 13_shadow_overlay_evening.png, 13_shadow_overlay_morning.png, 13_light_*_ph.png |
| StrictMode (added) | With debug lines on for the tag and a live capture across the pass: 30 `DiskReadViolation`s, 10 per launch over 3 launches, all from `GaiaApp.onCreate` → the SDK loading its native library, up to 109 ms. None from loading models or thumbnails, and no `AndroidRuntime` lines among 765 lines on Gaia's tag | 99_capture.txt |
| No FATAL or ANR | Nothing naming Gaia in the crash buffer (empty), the events buffer (from 14:42 on 2026-10-31) or the system buffer's ANR lines (from 21:23 that day), all of which go back past the final build's first run. Checked again after the timing runs on 2026-11-02, with the same result. No Gaia frames in the last process's error log. Dropbox's two entries are from Phase 2's session on 2026-10-31 | 99_errors.txt |

**Emulator timing, recorded only** (the gate is on the headset; 14_perf.txt). Taken at about 60/60. A sample counts only when every frame rate reading within 2 s of it is 45/60 or more. The first run's launches came while the window was covered, and my script misread its `garden_ready` lines, so those parts were re-run. The file keeps both runs and says which lines replace which.
- `models_loaded ms` at launch: median 107, max 112 over 6 cold starts (gate ≤ 500). `launch_window_shown elapsed_ms`: median 595, max 638.
- `item_entity_ready ms` for the 20 models placed one by one, each made on first use: median 24, p95 45, max 49.
- `plan_visible ms` with the 20 models. Each visit rebuilds its meshes, since closing the garden releases them. Aligned 1 s after `garden_ready`, once they're built: median 5, max 7 over 6 visits. Aligned as soon as `stage_opened` logged, while they were still being built: median 70, max 98 over 5 visits (gate ≤ 500). `garden_ready ms`: median 173 and 205.
- `shadows_built ms` with 50 items while `sun_time` stepped 15 minutes at a time: median 14, p95 21, max 25 over 42 steps about 3 s apart; median 20, p95 51, max 58 over 34 steps about 1.7 s apart.
- Late frames (`PxrMetric`'s `FrmLate`, per second): 43 over 126 s of steps in the first run. A baseline with the same scene had 117 over 43 s with nothing changing (30 of them in the 2 s after the 50 shadows were built), then 62 over 59 s of steps, all but one in the first 27 s. So the emulator drops frames with this scene whether or not the slider moves, and only the headset can settle "no dropped frames".

### Permissions in the merged manifest (§5.2)
Unchanged: only `com.uaybalam.gaia.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (androidx.core), in debug and release.

### Deviations
- **Glass is its own mesh and child entity.** DATA-02 and FR-29 assume submeshes, but `MeshModel` holds one triangle list. `.gmesh` keeps its submeshes as specified and `:core` splits them per material, so the greenhouse and the shed each cost one more draw call.
- **FR-28 over check 04's "the light off".** Below the horizon `state` reads `light_on=true` and the light uses `FIXED_DIR`, as FR-28 says, because Phase 2 found boxes go dark without a light. There are no sun shadows, as the check says.
- **Slider 04:00–23:00.** F9 says 05:00–21:00; UI-21, D-42 and `SunConfig` agree on this.
- **`GROUND_MODE` stays `FLAT`.** Task 8 applies "only if it can be PLANES", and only the plane probe can settle that. A normal build starts no plane tracking and hides the Detect ground row. Its setting lasts the session and isn't saved.
- **Floors are hulls of their vertices, in plan meters,** because the docs don't say which local axes `boundingBoxSize` uses.
- **Undo logs more.** `plot_changed` is now only for boundary changes; undo and redo also log `north_set` and `location_set`, so a `transform`'s `north_set` now comes from `PlotEvents`.
- **`LIGHT_MODE` is a session value** that starts from the constant, so DBG `light_mode` can change it on live entities.
- **A shadow uses the model's hull even while distance shows its box,** so a switch between the two rebuilds nothing. `PH_` corners are only for `models ph` or a missing model. Only an item hiding or coming back rebuilds the shadows. Contact shadows stay on for items hidden by distance, since FR-28 says always on.
- **`SunSession` is its own class,** since `GardenSession` is already over 950 lines.
- **The rail scrolls in debug builds,** where Probes makes 8 buttons in 536 dp. Probes is last, on its own icon, because Sun takes the sun icon. Release builds have 7.
- **Thumbnails use a depth buffer,** in pure Python with Pillow only writing the file. §6.4 and D-40's painter's algorithm drew the solar panel half gray, hid the path's stones and dashed the barrel's hoops. They also use ambient 0.5 and diffuse 0.7, and they're made from geometry before `modelScale`, so lettuce fills its frame as it does on the web.
- **`ShadowMathTest`'s yaw-90 reference** is read as "under a sun turned with it", since the shadow of a turned item under the same sun isn't the same shape turned.
- **Apply in the location rows.** UI-06 lists the fields and Clear. Apply follows the pane's other fields, and the fields use the full keyboard because the numeric pad has no minus sign.
- **`garden_ready tris` counts what the items draw once built,** because it fires before the first mesh does. It's what they'd draw at that distance, not what's on screen yet.
- **`sun_updated` also fires when the Sun shadows switch changes,** because it follows the plan's sun settings. The values in the line don't change.
- **The "N" mark** follows mockup 09: a white tick on the rim with the letter on a small dark disc. UI-15 only says an "N" tick.
- **The D-42 note** is worked out when the Plot pane draws, so a change of time zone shows the next time the pane opens.
- **Files beyond the PRD's list.** `:core`: `plan/North`, `sun/{SunClock,SunReadout}`, and `GeoPoint.parse`. `:app`: `domain/{SunSession,GroundSession}`, `data/thumbs/ThumbnailRepository`, `ui/common/{ThumbnailTile,LocationFields}`, the `ic_gaia_{compass,chevron_left,chevron_right,probe}` icons, and `debug/DebugSunCommands`. `tools/requirements.txt`.
- **On the PRD's list but unchanged.** `Quat.kt` (`lookRotation` already handles the vertical case), `FrameDriver.kt` (its tickers are enough), `DebugCommandReceiver.kt` (it already redacts `location`), `PlanSession.kt`, and `MeshFactory.kt` (the materials went to `MaterialSet` and the split to `:core`).
- **DBG beyond §5.7.** `models miss <id>`, `detect_ground on|off` and `dock_tool sun`. `models real` also clears any misses.

### Known issues
- **Daylight is the big unknown.** `LIGHT_MODE`, the glass, and how the 35% shadows read on real grass are all untested. The sun's direction is right against the math, but a wrong north or a drifting alignment would turn the shadows with it.
- **A semantic FLOOR counts at any height (FR-08).** The simulated room's FLOOR reads y 0.40, so `ground_mode planes` lifts items within 3 m by 0.40 m there. A real yard's floor plane reading off like that would float items too. `GROUND_MODE` stays `FLAT` until the headset's plane probe says otherwise.
- **The shed's collider** is wider than its footprint (see the quirks).
- **Low contrast on light glass,** as in Phases 3 and 4: the Est. chips, the "Aligned" chip and "Now" are hard to read on the emulator's bright glass, and the mockups' glass is dark. The headset's readability step decides.
- **`shadows_built` waits for a frame.** At 2/60 it takes about 1 s when the mesh is new. Creating a mesh seems to wait for a frame, as in Phase 4, so numbers at that rate mostly measure the frame loop. At 60/60 its median is 14–20 ms.
- **The emulator drops frames with 50 items and shadows,** whether or not the slider moves (see the timing). `pico-cli perf` on the headset has to settle the gate.
- **Nothing has typed into the new fields.** Latitude, longitude and north go through the same actions DBG uses, but the fields, their Apply and Clear buttons, the slider and the date buttons are only covered by the pass with real gestures.
- **Emulator state.** Left running, with Gaia installed at the final build, and `log.tag.StrictMode` cleared again. The scripted runs' debug settings are back to normal (DBG `hmd provider`, no `sun_tz`); their test plans stay in Gaia's saved plans until `pm clear com.uaybalam.gaia`. No other project's app was on screen, and the browser wasn't open, so no capture needed cropping.
- **Still from earlier phases.** `WindowLeaked` at every Stage close, `AttachmentPanelComponent already exists` at each open, and `perf.doctor` warns. Pillow is no longer waiting.

### Still open on the emulator
- **The pass with real mouse gestures,** from Phase 2, now also covers the Sun panel's controls, the Plot pane's new fields and the Detect ground row. Computer use can't target the emulator's bare `qemu-system-aarch64` process, so it's a human step. Nothing in this phase has pressed a real button.

### Still open on the headset
- **Perf gate.** On the headset: `models_loaded ms` ≤ 500; `plan_visible ms` ≤ 500 with the 20 models; no dropped frames while moving the sun slider with 50 items and shadows on; PERF-07 with the 20 models.
- **Phase 1's to 4's checklists and perf gates, and the stop rule (R-01, R-02).** All still open.

### Human device checklist (PICO Space Pro; open, can wait for hardware per R-12)
Steps marked [outdoor] need the yard, in shade.
- [ ] Each model matches its card thumbnail and the web planner's look (docs/ui/02–04); record any port quirk you want changed (R-14).
- [ ] [outdoor] Life size feels right: a raised bed comes up to about your knee, corn stalks to about your height, a shed is taller than you, and the fruit tree's canopy is over your head.
- [ ] Shading looks natural next to real objects for the recorded `LIGHT_MODE`; the greenhouse glass is see-through.
- [ ] [outdoor] Set your location and face north (with a phone compass): in Now mode, the lit sides of the models face the real sun, and their shadows point the same way as real shadows nearby (compare with a fence post's).
- [ ] [outdoor] Move the time slider from morning to evening: the shadows swing from pointing west in the morning to pointing east in the evening; below the horizon they disappear.
- [ ] Where floor planes are detected, items on raised spots sit on the ground; elsewhere Raise and Lower fix them.
- [ ] Walk 30 m away: distant items turn into simple boxes, then disappear past 60 m, without flickering between states.

### Next
Phase 6 is next (see below).

## Phase 6 — Indoor companion: 3D preview, shopping, snapshots, export & import
Done on the emulator, 2026-11-02. The human stayed on the emulator, so R-12's fallback applies again: the human device steps, the perf gate, Phase 1's stop rule (R-01, R-02) and the pass with real gestures stay open. **Only the headset can show whether pinches and drags reach the diorama through its portal, and how the preview reads at arm's length.** On the emulator every gesture went through DBG, which runs the same hit math the real pinch path uses.

### Done
- **Probes and config (task 1).** `PlatformConfig` gains `PICKER_AVAILABLE` (false: choosing a file needs a person), `EXPORT_MODE` (`MEDIASTORE`) and `KEY_EVENTS` (true), with the picker, export and key probes. `IndoorDisplay` lets DBG `preview_mode`, `preview_depth` and `preview_clip` override the main area.
- **Core math (tasks 2, 3, 5–9).** The view fields in the plan file and schema; `preview/{PreviewCamera,PreviewFit,PreviewHit,PreviewSceneBuilder,ThumbLayout}`, `PolygonMeshBuilder`; `map/{MapLayout PLAN,MapScene,ScaleBar}`; `FreeSpot`, `ShoppingList`, `SnapshotCodec`; `PlanSheetLayout`, `Slug`, `ExportFields`; `importing/*`, `geo/{GeoProjection,Simplify}`, `PlanImport` and `ReplaceBoundary`. All 23 of the PRD's unit tests.
- **Main area (task 3).** The 2D map (`PlanMapView`, UI-11b) and the 3D preview (`PlanPreview`, `PreviewAssembler`, UI-11), sharing `IndoorView`: the saved view, turn, tilt, zoom, north and reset, focus on a selection from the preview or a Summary row, taps through each area's hit path, and drags that turn, pan or move the selected item. Through a portal the diorama stays inside the main area at every zoom (see Deviations).
- **Editing indoors (task 4).** The Add pane (UI-10) with arming and "+" through `FreeSpot`; placing on the soil or the map; the Item pane's EDIT section with the view-relative nudge pad; §5.5's keyboard shortcuts; the compact Garden card atop Summary; the header's Add items and Shopping list buttons, which show the pane on screen as selected (`InspectorPanes`).
- **Shopping (task 5).** `ShoppingPane` (UI-09) and `shopping_opened`.
- **Snapshots (task 6).** `SnapshotLibrary` and `snapshots/<snapId>.json`, the Plans pane's Save snapshot and rows, Restore as one undo step that keeps the site, and Delete.
- **Export (task 7).** `PlanExport`, `PlanSheetRenderer`, `MediaStoreExporter`, `AppExternalExporter` and the debug `FakeExporter`; the Plans pane's Export and "Include location"; `gaia-<slug>-<yyyyMMdd-HHmm>` names.
- **Imports (tasks 8, 9).** `SystemDocumentPicker` and the debug `FakeDocumentPicker`; `PlanImports` (Plans pane → Import plan) and `BoundaryImport` (Plot pane → Import boundary, the preview and its card in either main area, apply as one undo step, the F13 messages).
- **Thumbnails (task 10).** `PlanThumbnails` and `PlanThumbRenderer`: `thumb.png` after a save, at most once per 10 s with a trailing one, in the Plans pane's tiles.
- **Debug (task 12).** §5.7's Phase 6 rows (task 11, the fixture, came in Phase 4).

### Verification (emulator-5554)
Evidence is in docs/evidence/phase-6/. The scripted pass ran at 1–6/60 because the emulator's window was covered, so it checks the logic; the timings ran at 60/60 with the window uncovered. The pass ran on the build just before the label fix (see the timing), which changes only how label quads are made: 14_labels_final_build.png shows the final build drawing check 04's view the same. Every gesture went through DBG, so none of these proves a real pinch, drag or button press.

| Check | Result | Evidence |
| --- | --- | --- |
| `:app:assembleDebug`, `:app:assembleRelease` | Pass; 38.6 MB debug, 29.7 MB unsigned release | — |
| `testDebugUnitTest :core:test` | 607 of 607 pass: 587 in `:core`, 20 in `:app` | — |
| `:app:lintDebug` | Pass: 0 errors, 36 warnings, the same kinds as Phase 5 | — |
| Design-style verifier | PASS: 0 errors, 0 warnings, with Phase 6's nine fixed colors added to the list | — |
| Models tool and reference | `gen_models.py --self-test`: 20 models read, 0 problems; `farm.js`'s SHA-256 unchanged; the assets unchanged | — |
| Probes | `probe_export mode=mediastore ok=true` with content URIs for both files; `probe_key` for Esc, Delete, Backspace, R, ↑, ← and Ctrl+Z; `probe_picker_open`, then Back with nobody to pick → `probe_picker ok=false reason=cancelled` (the picker showed only the system's empty Recent list) | 01_probes.txt, 01_picker.png |
| 02, the mockup plan | `plan_created`, `plan_opened`, `preview_built … tris=13036 models=33 ph=0`, `view_changed mode=preview azimuth=52.00 elevation=33.00 zoom=0`; without the portal at 0.20 m and at no limit; on the map `view_changed mode=map azimuth=29.66 elevation=90.00` | 02_preview.txt, 02_preview.png, 02_preview_unclipped*.png, 02_map.png, 02_compare.md |
| 03, the view | Preview: `azimuth=97.00`, `zoom=2`, `elevation=78.00`, `azimuth=180.04`, then reset to 52/33/0. Map: `intent_ignored reason=map_view` for a turn, zoom 1, a pan (`tx=7.95 tz=7.61`), north up (`azimuth=209.70`) and back, Fit | 03_view.txt, 03_north.png, 03_map_north_up.png |
| 04, selecting | `view_tap x=9.30 z=9.15 target=item uid=i_m01`, `item_selected uid=i_m01 type=bed`, `view_changed … zoom=2`; the Item pane reads "Position 3.55 m, 12.55 m · 0°", the clearances 0.70, 1.10 and 4.85 m and two buy links. The same tap on the map | 04_item.txt, 04_item.png, 04_item_map.png, 04_compare.md |
| 05, placing | In both main areas: `item_armed type=tomato`, `view_tap "10 10"` → `item_placed … source=map`, `place_center bed` → `item_placed … source=center`, two undos → `cost_total … count=33` | 05_place_spatial.txt, 05_place_map.txt, 05_add_armed_*.png |
| 06, panes | `shopping_opened types=15 total=29825`; the Shopping, Plans, Settings, Add and Summary panes beside mockups 18, 19, 20 and 14 | 06_panes.txt, 06_*.png |
| Snapshots | `snapshot_saved`, `item_moved uid=i_m01 … how=nudge`, `snapshot_restored`; `state` shows every item back where it was and the markers unchanged; a second snapshot with the default name; the Plans pane shows both | 04_snapshots.txt, 04_snapshots.png |
| Export | Fake writer: two `export_done`, the JSON with `location=null anchor_ids=0`, then `location=set` with "Include location". MediaStore: `export_done kind=png uri=content://media/…` and `kind=json`; the pulled files are `gaia-my-homestead-20261102-1257.png` and `.json`, the JSON has `"location":null` and no anchor id, and the sheet shows no coordinates | 05_export.txt, 05_sheet.png, 05_export.json, 05_export_snack.png |
| Plan import | `picker fake`, `import_plan_file plan_v1.json` → `plan_created`, `plan_opened`, `plan_imported id=p_a9f5ec568359 items=1 dropped=0` ("My homestead (imported)") | 06_plan_import.txt, 06_plan_import.png |
| Boundary import | On the imported plan: `boundary_parsed format=KML points=4 area=599.97`, the cyan preview and its card in both main areas; `import_apply` → `plot_changed … source=IMPORTED`, `site_frame psi0=14.99`, `location_set state=set`, `north_set deg=0.0 source=IMPORTED`, `boundary_applied`; `undo` → the walked boundary, the location cleared; GeoJSON, GPX and CSV → the same 4 points and 599.97 m² | 07_import.txt, 07_preview.png, 07_preview_map.png, 07_applied.png |
| Import errors | `SELF_INTERSECTS`, `NO_POLYGON`, `TOO_LARGE`, each with its F13 message | 08_import_errors.txt, 08_import_error.png |
| 09, fitting an imported boundary | A walked plan with markers A (0, 0) and B (6, 0) takes parcel.kml; in the garden `fit_boundary`, corners 1 and 2 pinched at (0, 0) and (−7.76, 28.98) → `boundary_fitted psi=90.00 residual=0.00`, `north_set deg=270.0 source=IMPORTED` | 09_fit_imported.txt |
| Keyboard (added) | Through `input keyevent`: ↑ → `item_moved … how=nudge`, R and Shift+R → `item_rotated` 345.34 and 330.34, Ctrl+D → `item_duplicated`, Delete → `item_deleted`, Ctrl+Z and Ctrl+Shift+Z → `undo` and `redo`, Esc → `item_deselected reason=cancel` | 10_keys.txt |
| Thumbnails (added) | `thumb_saved` right after a save; the next save's waits until 10 s after it; `thumb.png` is 256 × 256 (FR-43's default view); the Plans pane shows it in a plan's tile | 11_thumbs.txt, 11_thumb.png, 11_plans_thumbs.png |
| Light (added) | `models ph`: the PH boxes show lit and shaded faces in the preview | 12_light.txt, 12_light_ph.png |
| Privacy (PRIV-02, added) | Over the whole pass's 676 EVT lines: no coordinates and no imported file names; `debug_cmd` now redacts `import_file` and `import_plan_file` like `location` | 13_privacy.txt |
| StrictMode (added) | With debug lines on for the tag and a live capture across the pass: 10 `DiskReadViolation`s, all from `GaiaApp.onCreate` loading the SDK's native library, and no `AndroidRuntime` lines. The capture holds only Gaia's lines | 98_capture.txt |
| No FATAL or ANR | Nothing naming Gaia in the crash buffer, the events buffer (from 2026-10-31) or the system buffer's ANR lines, after the pass and again after the timing runs | 99_errors.txt |

**Emulator timing, recorded only** (the gate is on the headset; 14_perf.txt). Taken at about 60/60; a sample counts only when every frame rate reading within 2 s of it is 45/60 or more.
- `preview_built ms`: with the mockup plan, median 19, p95 31, max 68 over 15 rebuilds. With 200 items, a 64-corner boundary, 50 pins and 20 tapes, median 63, p95 77, max 116 over 15, at 142,088 triangles (gate ≤ 100 ms p95, ≤ 250k triangles). **The first run, on the build before, gave 184 and 1961 ms:** the labels' quads were made one after another, and each mesh waits for a frame. The preview now makes one quad per distinct text, in parallel, and keeps them while the texts don't change.
- `map_drawn ms` (the map's drawing on Main) with 200 items and 50 pins: median 3, p95 4, max 6 (gate ≤ 8).
- `export_done kind=png ms` with the mockup plan: median 86, p95 94 over 8 (gate ≤ 1.5 s).
- `plan_saved ms`: median 6–7, max 9 (gate ≤ 50).

### Permissions in the merged manifest (§5.2)
Unchanged: only `com.uaybalam.gaia.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` (androidx.core), in debug and release. The picker, MediaStore and Canvas need none.

### Deviations
- **The 3D preview shows through a portal (`PREVIEW_CLIP = PORTAL`, new).** FR-43 puts PreviewRoot in front of the window within `PREVIEW_DEPTH_M`. A SpatialView doesn't clip its 3D content to its bounds, so on the emulator any zoom spilled the diorama over the Inspector and out of the window. Knowledge base 6.1 documents portals, also inside a window's SpatialView. Through one the size of the main area, with its 32 dp corners, the diorama sits behind the window's surface and stays inside the main area at every zoom, as in mockups 14 and 17. The window doesn't clip it there, so `PREVIEW_DEPTH_M` no longer applies and the fit is set by width and height alone. The changes that come with it:
  - The lawn reaches a horizon (3 × the fit box's diagonal, against UI-11's 0.6).
  - The backdrop is a plain sky plane (`#cfe9e6`, the gradient's middle) inside the portal, since the portal's own background is black.
  - The toolbar, compass, hint and import card float 8 dp above the portal, which would otherwise hide them.
  - The light casts no shadows through the portal (`PORTAL_SHADOWS = false`): its shadow map darkened a rectangle of the diorama. Contact shadows stay.
  - The portal masks the diorama to its outline without cutting it at its plane (`allowClipping = false`), so a zoom's near side isn't sliced off.
  - `PREVIEW_CLIP = NONE` keeps FR-43's placement, with two changes made before the portal: the lawn's far edge sits on the measured window surface instead of FR-43's (0, −36 dp, 0) root, and the lawn is capped to the main area's width.
- **The diorama looks about a quarter smaller than mockup 14,** because it sits behind the surface and is seen in perspective. The fit assumes the window's plane; no viewing distance is assumed.
- **Focus only for D-48's selections.** A pinch on an item in the preview and a Summary row focus the preview; placing (including "+") and duplicating don't. So "+" keeps searching around the same target, as FR-40's reference sequence needs.
- **The import preview isn't an editor mode.** FR-04 lists IMPORT_PREVIEW; `BoundaryImport` holds the candidate instead, and the main area keeps working under it.
- **A pinch on an item while placing or moving** means the ground under it (SP-06) placed the indoor way, facing the site frame with `source=map`, not the garden's way.
- **Panes.** The Item pane covers Add and Shopping while an item is selected, and the header shows the pane actually on screen as selected. Its back button returns to Summary; its close button only deselects, so the Add or Shopping pane under it comes back. Leaving the Add pane disarms (`item_disarmed reason=mode`).
- **The Add card's price uses the app's accent.** UI-10 says PicoTheme's accent, but 6.1.9's color scheme has no accent role.
- **Snapshots.** Delete is two taps, like Restore (SP-13); UI-07 doesn't say. A snapshot still named for its time shows only its count under the name, as mockup 19's second row does. `snapshot_meta` became a plurals resource.
- **Export.** One Export button writes both files. Its message is "Saved to Pictures/Gaia · Documents/Gaia". An app-external export's `export_done uri` is its folder's URI, without the file name (PRIV-02). `export_failed` has its own message, "Couldn't export this plan."
- **Imports.** The card's facts are "KML · 4 points · 600 m²" (`import_facts`, plurals); FR-37 doesn't spell them out. The Plot pane shows "Imported from parcel.kml" among the facts. A plan file that doesn't read says "Couldn't read this file."
- **`location_set` only when the location changes,** as in Phase 5. The parcel's origin equals the mockup plan's location, so check 07 runs on the imported plan, which has none.
- **Check 09's walked plan** is re-created with Phase 4's corners (0, 0) to (10, 8), so its center is (5, 4), not the PRD's (6, 4). The check reads only the fit's turn and residual and north, which don't depend on it.
- **The full Garden card is gone,** with its tips and the four strings only it used: from Phase 6 the main area is the preview or the map (UI-03).
- **Thumbnails** are drawn after a save, with a last one 10 s later if saves came faster, so the newest content always gets one; `thumb_saved id ms bytes` is a new EVT line. A plan gets its first at its first autosave. They're decoded at half size for the 64 dp tiles.
- **New strings and EVT lines.** Store names for the shopping note, `export_failed`, `imported_from`, `import_facts`, `sheet_footer`; EVT `thumb_saved`, `preview_clip` (debug), `preview_surface` (records the window's surface).
- **Files beyond the PRD's list.** `:core`: `plan/{PlanImport,ExportFields}`, `sheet/Slug`, `preview/DioramaSeat`. `:app`: `domain/{IndoorView,IndoorDisplay,InspectorPanes,SnapshotLibrary,PlanExport,PlanImports,BoundaryImport}`, `data/plans/{PlanThumbnails,PlanThumbRenderer}`, `ui/windows/planner/{MainArea,MainToolbar,ImportCard,WindowKeys}`, the `ic_gaia_{zoom_in,zoom_out,fit,cart,add_items,snapshot,export}` icons, and `debug/DebugIndoorCommands`. `EditorConfig` gains the rotation steps the dock and the window share.
- **DBG beyond §5.7.** `preview_mode`, `preview_depth`, `preview_clip`, `probe_keys`, `perf_map` and `snap_delete`.

### Known issues
- **Pinches through the portal are untested.** Every tap and drag here went through DBG, which uses the same hit math as the real path. Whether the SDK's gestures reach entities in a portal world inside a window is for the pass with real gestures and the headset.
- **Low contrast on light glass,** as in earlier phases: the Add cards' small accent prices and the Est. chips are hard to read on the emulator's bright glass. The mockups' glass is dark; the headset's readability step decides.
- **Rebuilds wait for frames.** In the covered-window pass (1–6/60, the build before the label fix) a preview rebuild took 5–8 s, because each mesh creation waits for a frame (Phase 4). On the final build at 60/60 it's under 0.1 s (see the timing).
- **The map's toolbar covers the plan's top-left corner at zoom 0.** FR-32's fit uses the whole main area, while the 3D preview's leaves the toolbar's band free. Kept, since `MapLayoutPlanTest` checks FR-32's fit of 34.00 dp/m.
- **Nothing has typed or pressed for real.** The new panes' buttons, switches and fields go through the same actions DBG uses; the keyboard went through `input keyevent`.
- **Emulator state.** Left running, with Gaia installed at the final build and `log.tag.StrictMode` cleared again. The debug settings are back to normal (`preview_mode`, `preview_clip` and `preview_depth` off, `picker real`, `exporter real`, `hmd provider`). The pass's test plans and exports stay until `pm clear com.uaybalam.gaia` (exports in `/sdcard/Pictures/Gaia` and `/sdcard/Documents/Gaia`). No other project's app was on screen, so no capture needed cropping.

### Still open on the emulator
- **The picker probe.** Run DBG `probe_picker`, choose any file, and `probe_picker ok=true` sets `PICKER_AVAILABLE`. Until then Import shows only with DBG `picker fake`.
- **The pass with real mouse gestures,** from Phase 2, now also covers the preview's pinch, drag and buttons, the map's pointer input, and the new panes.

### Still open on the headset
- **Perf gate.** A preview rebuild ≤ 100 ms p95 off Main with 200 items (`preview_built ms`), ≤ 250k triangles, no dropped frames while turning, tilting or zooming; with MAP_2D a map redraw ≤ 8 ms with 200 items and 50 pins; `plan_saved ms` ≤ 50; PNG export ≤ 1.5 s.
- **`PREVIEW_MODE`, `PREVIEW_CLIP` and `PORTAL_SHADOWS`.** `SPATIAL_VIEW` only if the portal preview renders and takes pinches; otherwise the 2D map stays.
- **Phase 1's to 5's checklists and perf gates, and the stop rule (R-01, R-02).** All still open.

### Human device checklist (PICO Space Pro; open, can wait for hardware per R-12)
- [ ] With `fixture_plan mockup` (SPATIAL_VIEW): the preview reads like mockup 14 — soil bed, edging and rows, items at scale, labels readable; turning, tilting and zooming are smooth; record any part of the diorama clipped by the window.
- [ ] With your own plan, the preview matches the garden: boundary, items, pins and markers in the right places; the compass points to real north.
- [ ] Place and move items in the preview, then go to the garden: they stand where the preview put them.
- [ ] Pinch an item: the view focuses on it and the Item pane reads like mockup 17; the EDIT section's arrows move it the way they point as you look at the preview.
- [ ] The shopping list's total matches the footer, and its links open the right searches.
- [ ] Save a snapshot, change the plan in the garden, and restore it indoors.
- [ ] Export, then find the PNG and JSON where the probe said; the PNG sheet is legible and shows no coordinates.
- [ ] [outdoor] Import a real boundary file (from Google Earth, a GPS app or a county GIS site) through the picker if one exists, and fit it to two real corners in the garden; record how far its other corners land from the real ones and how you got the file onto the headset (OQ-03).
- [ ] With a paired keyboard (if `KEY_EVENTS`): the arrows nudge, R rotates, Ctrl+Z undoes.

### Next
Say "Continue with the next phase in docs/PRD.md" to run Phase 7 (polish, performance, comfort, outdoor safety and accessibility). Much of its performance and comfort work needs the headset.

## Phase 8 — Store readiness
Done on the emulator, 2026-11-02.
- **Ahead of Phase 7.** It ran before Phase 7 at the human's choice, although the PRD has it depend on Phase 7. So after Phase 7, rerun `tools/release_checks.sh` and the release check on the emulator. Phase 7's numbers also decide the listing's item limit and its session advice.
- **What R-12's fallback leaves open:** the Developer Console, the release key, the captures in the yard, applying the icon with App Identity Configurator, and the headset's cold-start gate.
- **The main finding is a store blocker,** now removed: PICO's own design library put the experimental-API flag in every Gaia build.

### Done
- **The store blocker.**
  - `com.pico.spatial.ui:design:6.1.9`'s manifest adds `pico.spatial.use_experimental_api = 1` to every app that uses it.
  - Knowledge base 6.1 says the PICO Store's review rejects any app with that flag (`spatial-sdk_notes-for-using-experimental-apis.md`).
  - Gaia calls no experimental API, so the main manifest removes the flag with `tools:node="remove"`, in both builds (the human's choice).
  - An A/B smoke pass found no difference without it (`02_ab.md`).
- **The release manifest (task 4, PRIV-01, PRIV-03).**
  - androidx.core's `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` is removed: it serves `ContextCompat.registerReceiver` below API 33, minSdk is 35, and Gaia registers no receivers. The APK now declares no permissions at all, so with no `INTERNET`, nothing in it can reach the network.
  - `allowBackup="false"`, and `data_extraction_rules.xml` excludes every domain from cloud backup and from device transfer (the human's choice). Plans leave the headset only through Export.
  - `androidx.compose.ui:ui-tooling` moves to `debugImplementation`. The template's `implementation` scope shipped Compose's exported `PreviewActivity` in the release, and the release checks found it.
  - The template's unused `assets/box.usdz` (217 KB) is gone.
- **The release build (tasks 1–3).**
  - **R8 stays off:** neither the template nor knowledge base 6.1 documents keep rules for the PICO Spatial SDK.
  - **Signing (TECH-10):** `signingConfigs.release` reads `GAIA_KEYSTORE_PATH`, `GAIA_KEYSTORE_PASSWORD`, `GAIA_KEY_ALIAS` and `GAIA_KEY_PASSWORD`. Without all four, the release falls back to the debug key, and Gradle warns, naming the missing variables but never their values. **The store artifact must be rebuilt with the real key.**
  - **The package:** PICO takes an **APK** of at most **3 GB**, 64-bit only (developer.picoxr.com, `upload-a-build`, read 2026-11-02; knowledge base 6.1 has no publishing pages). Gaia's release APK is **26.7 MB**, so PERF-11's 60 MB is the limit that applies.
- **The release checks (task 4):** `tools/release_checks.sh <apk>` and `tools/check_catalog.py` write `release_checks.txt`: package, manifest, dex classes, signature, the PRD's source greps, placeholders and the catalog against §6.3.
- **`LinkConfigTest`:** every region has a tag entry, every tag is blank, and no built link carries `tag=`.
- **The store docs (task 5)** in `docs/store/`, using PICO's rules from the Developer Platform docs:
  - `listing.md`: name, the 66-character introduction, description, bullets, the Amazon lines, both outdoor wordings, and proposed console fields;
  - `privacy.md`: PRIV-02–05, matching the About text, and naming the storage location and the publisher, as PICO requires;
  - `attribution.md`;
  - `assets-checklist.md`: the layered-icon spec and the console's asset specs;
  - `capture-plan.md`: each shot's DBG sequence, dry-run on the emulator;
  - `review-checklist.md`: PICO's PXRC review rows mapped to Gaia.
- **The icon (task 6).**
  - `tools/gen_icon.py` writes `design/icon/PH_icon_bg.png`, `PH_icon_fg2.png` and `PH_icon_store.png`, for approval: a sprout over a plot outline in the accent on dark green, made to PICO OS 6's layered-icon rules.
  - `--self-test` checks those rules and that a rerun matches byte for byte.
  - The human applies the layers with App Identity Configurator, which also makes the SDF files.
- **`docs/maintenance.md` (task 7)**, and the **OQ decisions (task 8)** below.
- **Debug:** DBG `probes_tool on|off` hides the dock's Probes button for store captures.

### Verification (emulator-5554)
Evidence is in docs/evidence/phase-8/. The smoke passes and the dry run ran at 1–3/60 (the window was covered); the cold starts ran at 62–68/60 with the window uncovered.

| Check | Result | Evidence |
| --- | --- | --- |
| Builds | `assembleDebug`; `assembleRelease`, which warns without the TECH-10 variables and still signs and installs | — |
| Unit tests | 589 `:core` (2 new in `LinkConfigTest`), 20 app on debug, 20 app on release (`testReleaseUnitTest`); no failures | — |
| Lint | 0 errors, 36 warnings, the same count as Phase 6 | — |
| Design check | PASS, 0 errors, 0 warnings | — |
| `gen_models.py --self-test` | 20 models, 0 problems; `farm.js` hash unchanged | — |
| `gen_icon.py --self-test` | 0 problems; a rerun is byte-identical | `04_icon_layers.png`, `04_icon_circle.png` |
| Release checks | **0 failed**. Two notes: the debug-key signature, and the placeholders (header app mark, the template's launcher icon, `design/icon/PH_*`, store art not captured) | `release_checks.txt` |
| Catalog vs §6.3 | 20 items, 0 differences; the checker catches seeded differences | `release_checks.txt` |
| A/B without the experimental flag | The same EVT names and counts, with matching triangle, model, byte and alignment values. Garden shots are pixel-identical; window shots differ only by the window opening 25 px lower. No exception and no "experimental" line from any process | `00_baseline_*`, `02_ab_*`, `02_ab.md` |
| Release on the emulator | Installs over the debug build. `catalog_loaded ms=3`, `launch_window_shown elapsed_ms=752` (at 2/60). DBG `dump_state` reaches nothing: no `debug_cmd` and no `state`. No StrictMode lines; not debuggable; no `ALLOW_BACKUP` flag. The window shows the 2D map, with no debug UI | `01_release.txt`, `01_release.png`, `06_backup.txt` |
| Release cold starts (recorded only; the gate is on the headset) | 5 runs at 60/60: `am start -W` 230–324 ms (median 275), `launch_window_shown` 195–274 ms (median 231), against PERF-01's 2.0 s | `05_cold_start.txt` |
| Capture dry run | All 7 shots staged, each step reaching its EVT line | `03_capture_*`, `03_capture.txt` |
| `probes_tool` | Off: the rail ends at Site. On: the Probes button sits below it | `03_capture_probes_{off,on}.png` |
| Errors | No crash or ANR from Gaia in the crash, events or main buffer | `99_errors.txt` |

### Permissions in the merged manifest (§5.2)
None, in debug and in release. Phase 8 removed androidx.core's `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`, the only one since Phase 0. There's no recorded exception: the knowledge base lists no runtime permission for anchors, planes, HMD or hands (Phase 1).

### OQ decisions (task 8)
| OQ | Decision or status | Who closes it |
| --- | --- | --- |
| OQ-01 Outdoor use | **Open.** It needs Phase 1's outdoor go/no-go on the headset. `listing.md` carries D-05's wording and OQ-01's covered-space wording, ready for either answer | The human, with the product owner |
| OQ-02 Tracking at yard scale | **Open.** It needs the 15, 30 and 45 m walks. Re-align with markers stays one tap | The human (headset) |
| OQ-03 Boundary files | **Fallback in effect.** `PICKER_AVAILABLE` stays false, so Import stays hidden until someone picks a file in the picker probe on the headset. Walking or typing the boundary works | The human (headset) |
| OQ-04 Amazon Associates | **Decided:** plain search links, every `ASSOCIATE_TAG` blank (`LinkConfigTest`). Change it only with Amazon's written approval recorded here | — |
| OQ-05 PICO Store policy | **Open.** Ask PICO three things: whether outbound shopping links are allowed; whether Amazon may be named in the listing text and seen in screenshots (the console bars other brands' names in assets, so shot 2's buy row is framed to crop); and its view on outdoor use. `LINKS_ENABLED = false` is the fallback | The human |
| OQ-06 Prices | **As §6.3:** `check_catalog.py` reports no differences. A content pass before release is still recommended, recorded here if it changes numbers | The human |
| OQ-07 Name | **Open.** It needs the store-name and trademark check. PICO wants a unique name of at most 30 characters; the fallback is "Gaia Homestead". The applicationId stays | The human |
| OQ-08 Regions | **MX, US and UK stay.** The console's region list has the US and UK but not Mexico, so the MX buy links serve users who pick MX in Settings | The human picks the console regions |
| OQ-09 Web planner and sharing | **Later.** Not in v1.2 | — |
| OQ-10 Spanish UI | **English only;** the console declares English. PXRC-Functionalities-R9007 (the app's language should match the system's) is a review risk to raise with PICO | The human |
| OQ-11 Later features | Unchanged | — |

### Deviations
- **Phase 8 before Phase 7,** as the human chose. Phase 7's fixes land after these checks: rerun `tools/release_checks.sh` and the release check at Phase 7's end.
- **Files beyond the PRD's list:**
  - `app/src/main/AndroidManifest.xml` and `res/xml/data_extraction_rules.xml`: the flag, the permission and backup;
  - the ui-tooling scope in `app/build.gradle.kts`;
  - deleting `assets/box.usdz`;
  - `ExternalLinkOpener`'s comment, reworded so the PRD's `WebView` grep finds nothing;
  - `tools/{release_checks.sh,check_catalog.py,gen_icon.py}`, `design/icon/` and `docs/store/review-checklist.md`;
  - DBG `probes_tool`, in `DebugSettings` and `DebugHooksImpl`.
- **The icon isn't in `mipmap-*`.** PICO OS 6's launcher uses layered icons plus SDF files, which App Identity Configurator writes from the PH_ layers. The SDF format isn't documented, so no hand-made icon files went into `res`. The header's in-app mark stays the PH_ square (UI-02) until the studio's art.
- **`proguard-rules.pro` is unchanged,** since R8 stays off.
- **PICO's store specs come from its online developer docs.** Knowledge base 6.1 has no publishing pages except the experimental-API note and the layered-icon guide. The docs are a JavaScript app, so they were read in the built-in browser.
- **PERF-10 runs 25 minutes, but PICO's review runs 45** (PXRC-Performance-R3002 and R3003). Phase 7's thermal and battery run should last 45 minutes.

### Known issues
- **Signed with the debug key** until the human's keystore exists (see `docs/maintenance.md`). A device with the debug build needs it uninstalled before the release-key build can go on, which deletes its plans.
- **The launcher icon is still PICO's template sample** until the configurator step.
- **Removing the design library's flag is untested on the headset.** If a Spatial UI component misbehaves there, report it to PICO: their library adds the flag, and their store rejects it.
- **The console's device list** in PICO's docs shows only the PICO 4 and Neo3 families, with a minSdk ≤ 34 rule for PICO 4 Ultra. Gaia's minSdk is 35, from the template.
- **The release's garden wasn't opened on the emulator.** A release build takes no DBG, and `input tap` is off limits. Opening it is part of the human's signed F1–F12 run.
- **Debug builds clip the dock's Probes button** below the rail's last tool (debug only).
- **Emulator state.** Running, with the debug build reinstalled and its data cleared (`pm clear`), so the debug settings are back to their defaults. No other project's app was on screen in any capture.

### Still open on the headset and with the human
- The perf gate: a release cold start ≤ 2.0 s on the headset, and the package within PERF-11 (26.7 MB now).
- Phases 1–6's checklists and perf gates, and the stop rule (R-01, R-02).
- Phase 7, all of it.

### Human checklist (open)
- [ ] Create the app in the PICO Developer Console and record its App ID in CLAUDE.md.
- [ ] Make the release key (`docs/maintenance.md`), set the four `GAIA_*` variables, rebuild, and run `tools/release_checks.sh`: no debug-key note this time. Then uninstall the debug build (exporting any plan worth keeping first), install the signed build, and run F1–F12 end to end, including a garden visit.
- [ ] Approve the custom icon from 2026-11-20 (below), or replace it. Since 2026-11-21 the APK's launcher icon is its flat composite, written by `tools/gen_icon.py --launcher app/src/main/res`, with no layered icon (below). The console still takes the three layers by hand.
- [ ] Review `docs/store/listing.md`, `privacy.md`, `attribution.md` and the outdoor and Amazon lines. Run the store-name and trademark check for "Gaia" (OQ-07).
- [ ] Ask PICO: outbound shopping links and naming Amazon (OQ-05); apps meant for outdoor use (OQ-01); ~~an English-only app in other-language regions (PXRC-R9007)~~ (English, Spanish and Simplified Chinese since 2026-11-29; still ask about other languages' regions); and whether the design library's experimental-API flag needs anything beyond removing it.
- [ ] Host `docs/store/privacy.md` at a public URL and fill in its contact line.
- [ ] Answer the IARC content-rating questionnaire in the console.
- [ ] In the console, confirm that PICO Space Pro is a supported device and that minSdk 35 is accepted. Set Character Support (Mixed Reality, Hand Tracking) and leave App Hardening off.
- [ ] Make the screenshots and the trailer per `docs/store/capture-plan.md`, in the shade, framed per PRIV-05.

### Next
Phase 7 (polish, performance, comfort, outdoor safety and accessibility) is the one phase left. Most of its perf and comfort work needs the headset. Its end should rerun `tools/release_checks.sh` and the release check, and its thermal and battery run should last 45 minutes for PICO's review.

## After Phase 8
### 2026-11-03: the 3D preview is the default
- **The change.** At the human's choice, `PlatformConfig.PREVIEW_MODE` is now `SPATIAL_VIEW`, so debug and release builds open PlannerWindow on the 3D preview. Phase 6 had kept `MAP_2D` until the headset's preview probe.
  - **The risk:** R-16 still holds. Only the headset can show whether pinches and drags reach the diorama through its portal inside the window.
  - **The fallback:** if they don't, set `MAP_2D` back and restore the map wording in `docs/store/listing.md` and `capture-plan.md`.
  - DBG `preview_mode map` still shows the 2D map on the emulator.
- **Records updated:** `docs/store/listing.md`, `capture-plan.md` and `assets-checklist.md` now describe the 3D preview, and CLAUDE.md's probe table says `SPATIAL_VIEW`.

### 2026-11-03: the Garden volume, behind a Settings switch
The mockup "PlannerWindow + Garden volume · the 3D preview as its own volume (proposal)", as an option. Not a PRD phase; Phase 7 is still next. Done on the emulator; the headset settles how it feels.
- **The human's answers:**
  - **The switch:** in Settings, saved and off by default, plus a DBG command.
  - **Closing:** closing the volume turns the mode off.
  - **Zoom:** none in the volume; walk closer instead.
- **Off, nothing changes:** an A/B against main's build is pixel-identical.

#### Done
- **The probe** (`docs/evidence/garden-volume/01_probe.md`): a volume opens from the app's context; its content space is the box around its center; it clips what crosses its bounds; it minimizes and restores with the garden open; `windowConstraints` alone resizes PlannerWindow. Recorded in CLAUDE.md.
- **The switch.** `AppSettings.gardenVolume`, saved by `PrefsSettingsStore` as `garden_volume`. Settings → INDOORS → "Garden in its own volume", with a caption. DBG `garden_volume on|off`. `settings_changed key=garden_volume`.
- **The host.** `:core`'s `VolumeRules` (pure, 14 tests) decides; `domain/GardenVolumeHost` opens, closes, minimizes and restores the volume (id `garden_volume`, tag `garden`) through the Context-based API.
  - It opens while the switch is on and PlannerWindow is up, at launch too, and closes when either goes. PlannerWindow's resize relaunch doesn't count as it going (`isChangingConfigurations`).
  - The garden: `StageGardenHost` minimizes it with PlannerWindow, and restores it before the Stage closes. If minimizing fails, it closes it and opens it again after.
  - A close Gaia didn't ask for turns the switch off, and the window widens.
  - Its EVT lines: `volume_placement side planner containers`, `volume_opened ms`, `volume_closed reason=setting|planner|garden|user|failed`, `volume_minimized ok`, `volume_restored ok`.
- **The volume.** `WindowContainer("garden_volume", Form.Volumetric)`: 0.80 × 0.50 × 0.80 m (`VolumeConfig`), pinned by `windowConstraints`, level with the floor (Gravity), base panel on hover, no glass, `WorldScale.Fixed`, to PlannerWindow's left (`VOLUME_SIDE`).
  - **Its content.** `ui/volume/GardenVolume` uses the window preview's `PreviewAssembler` with no portal, through an input builder the two now share (`ecs/PreviewInputs.kt`). Cast shadows are on, since there's no portal.
  - **The slab.** `PreviewSceneBuilder` takes a `PreviewGround`. `Lawn` is the window's disc and stays the default; `Slab` is the fit box plus a margin, with a lawn top and soil sides.
  - **`core/preview/VolumeLayout`** (16 tests):
    - the scale fits the slab's diagonal to the floor and the tallest item under the top band, so every turn stays inside the volume;
    - a level transform at elevation 0;
    - the viewer's side: the compass, the toolbar's pose, the labels' facing;
    - a drag in volume meters as a plan delta.
  - **The toolbar.** An attachment with Turn left, Turn right | Reset and the compass, which a pinch turns north ahead. It sits inside the volume on the viewer's side. The labels face that side too, through `PreviewAssembler.faceLabels`; the window's labels are unchanged.
  - **Pinches** (`domain/VolumeView`):
    - on an item, it's selected and the window shows its Item pane;
    - on the ground, it places the armed item or deselects;
    - a drag on the selected item moves it, as one undo step;
    - any other drag turns the plan.

    The azimuth is the plan's saved one, shared with the window's preview. Its EVT lines: `view_changed mode=volume azimuth viewer`, `view_tap … source=volume`, `volume_viewpoint side yaw`.
  - **`IndoorView` while the switch is on:** no zoom focus on a selection, and the nudge pad's ↑ is the volume viewer's forward.
- **The narrow PlannerWindow.** 640 × 800 dp:
  - `CompactHeader`: `Header`'s parts in two rows;
  - the Inspector at full width (528 dp tall);
  - the footer;
  - the boundary import's card at the body's bottom; its ribbon shows on the slab.

  `MainApp`'s constraints follow `IndoorDisplay.inVolume`.
- **Debug:**
  - `volume_tap`, `volume_drag`, `volume_move`, `volume_turn`, `volume_reset`, `volume_north`, `volume_viewpoint`;
  - `volume_side`;
  - the probe, `probe_volume`.

#### Verification (emulator-5554)
Evidence is in docs/evidence/garden-volume/.

| Check | Result | Evidence |
| --- | --- | --- |
| Builds | `assembleDebug`, `assembleRelease` | — |
| Unit tests | 619 `:core` (30 new: 14 `VolumeRulesTest`, 16 `VolumeLayoutTest`), 20 app; no failures. The window's preview tests pass unchanged | — |
| Lint | 0 errors, 36 warnings, the same as Phase 8 | — |
| Design check | PASS, 0 errors, 0 warnings | — |
| `gen_models.py --self-test` | 20 models, 0 problems; `farm.js` hash unchanged | — |
| Release checks | 0 failed; no permission and no experimental-API flag | `release_checks.txt` |
| The probe | See its table | `01_probe.md`, `01_probe_events.txt` |
| Switch off, A/B against main | **0 of 4,661,280 pixels differ**; the same EVT lines | `33_ab_main_off.png`, `34_ab_branch_off.png`, `03_ab_events.txt` |
| The pass | 40 checks, 0 failed: on, off, on again; turn, north, reset, the four sides; select, move and undo, turn by drag, deselect, place; the garden round trip; relaunch; the user's close | `02_verify.md`, `20`–`32_*.png`, `02_verify_events.txt` |
| Found after it, fixed | The volume closed and reopened on each switch-on (the window's resize relaunch); the narrow header's plot chip was cut at half the row | `02_verify.md`, `35_narrow_header_chip.png` |
| Rerun after the fix | 20 checks, 0 failed: each switch-on opens the volume once and nothing closes it; off, the garden round trip, relaunch and the user's close as before | `02_verify.md`, `04_open_once_events.txt` |
| StrictMode | 20 lines with a Gaia frame, all the SDK's 10 `DiskReadViolation`s per launch at `GaiaApp.kt:17` | `02_verify_events.txt` |
| Errors | No crash or ANR from Gaia after the probe's own (below) | `02_verify.md` |

#### Deviations
- **Not a PRD phase.** It goes under "After Phase 8", like the 3D default. The store docs stay as they are while the switch defaults off.
- **The probe's first version caused an ANR.** At 2/60 it made five meshes on Main, which the containers share. It was fixed, and the stale system dialog it left needed an emulator restart (the human's choice).
- **Two values guess until the headset answers:**
  - `VIEWPOINT_YAW_SIGN`: `ViewPoint` in 6.1.9 has only its value, and the emulator only reports Front;
  - `VOLUME_SIDE` LEFT, which the fixed camera can't see, so the volume's shots use `volume_side system`.
- **Every switch relaunches PlannerWindow's Activity** (a configuration change): its dialogs and scroll positions start over.
- **The Settings row wasn't pinched** on the emulator (no `input tap` on spatial containers); DBG `garden_volume` calls the same `setGardenVolume`.
- **The probe stays in debug builds:** `VolumeProbe` and `probe_volume`, as Phase 1's probes do.

#### Known issues
- **Pinches and drags in the volume ran through DBG only,** like every gesture so far. How a real drag reports travel there, and `DRAG_Y_TO_DEPTH`, need the headset.
- **The volume's labels use the window's dp sizes, tilted 30°** (`LABEL_SCALE`, `LABEL_TILT_DEG`). On the emulator they're small; the headset judges them.
- **In imperial units the narrow header's plot chip can end in "…"**, as it does for the mockup plan's 51 ft 4 in × 71 ft 2 in.
- **Emulator state.** Running after the restart, with the debug build installed; the user's plan open; the switch off; no other project's app on screen in any capture.

#### Human device checklist (PICO Space Pro)
- [ ] In Settings → INDOORS, turn on "Garden in its own volume": the window narrows and the volume opens on its left. Judge its size (0.80 × 0.50 × 0.80 m) and its height.
- [ ] Walk around the volume: the toolbar and the labels face you from each side (`VIEWPOINT_YAW_SIGN`). Judge the labels' size and lean (`LABEL_SCALE`, `LABEL_TILT_DEG`).
- [ ] Pinch an item: it's selected and the window shows its Item pane. Pinch the ground: the armed item is placed, or the selection goes.
- [ ] Drag the selected item: it follows your hand (`DRAG_Y_TO_DEPTH`), and Undo takes it back in one step. Drag elsewhere: the plan turns.
- [ ] Check the cast shadows in the volume: no dark rectangle (Phase 6's portal artifact).
- [ ] Go to garden and back: the volume leaves with the window and returns with it.
- [ ] Close the volume with its own button: the switch goes off and the window widens.
- [ ] Close the window: the volume closes too, and the next launch opens both.

### 2026-11-04: the catalog editor and textured models
On branch `claude/dazzling-lovelace-1a54bg`, at the human's request: "an internal content editor as a local web page so we can replace the catalog of 3D assets", with the scale and the assets' other details settable. Done in a cloud session with no Android SDK, emulator or PICO knowledge base. So the `:app` changes are type-checked only, and the emulator and headset steps are the human's (checklist below).

- **The human's decisions (2026-11-04):**
  - The replacement assets are GLBs with their own textures, not low-poly. So the app now draws a model with its own texture atlases; the palette stays for the procedural models.
  - Files are GLB or glTF 2.0 only; other formats go through Blender.
  - The editor manages the whole catalog: edit, add, remove and reorder items.
  - Triangle counts are information only: no cap and no simplifier. PERF-07's 3,000 triangles per model is no longer enforced, by the tools or the tests.
  - The original GLBs are committed under `design/models/<id>.glb`.
- **What it adds:**
  - **The catalog editor** (`tools/catalog_editor.py`, `tools/catalog_editor_web/`): a local web page on 127.0.0.1 (docs/maintenance.md, "The catalog editor").
    - Item list, details form, model settings, a WebGL2 view of the built model inside the catalog box, checks, Publish, and "Record a content pass".
    - The draft lives in the git-ignored `tools/out/editor/`.
    - Python's stdlib, the existing Pillow, and hand-written JavaScript: no new dependency.
  - **GLB import in `gen_models.py`** (`tools/models/gltf.py`, `atlas.py`, `imported.py`), driven by `design/models/sources.json`. That file records each item's source: a factory with its pinned seed, or a GLB with its scale, rotation, atlas size, materials and credits.
    - Each imported part's materials are packed into one atlas, so an item still draws with at most three parts: opaque, Gaia's glass, and see-through.
    - Repeating textures are drawn into the atlas, so UVs stay in [0, 1] whatever the SDK's sampler does.
    - Thumbnails are rendered with their textures.
  - **The models tool**: it now builds into a temporary stage, checks every model, self-tests the whole result, and only then syncs into the assets, writing only files whose content changed. Before, it wrote first.
    - A full rebuild of today's 20 models changes nothing but `meta.json`'s version (1 → 2).
  - **The app**: `meta.json` v2 may name a model's `texture` and `alphaTexture` (and `roughness`, `metallic`), and `.gmesh` slot 2 holds see-through triangles.
    - `MaterialSet` makes a textured material per atlas with the same SDK calls as the palette.
    - Meshes parse and atlases decode when a type is first shown, not at start.
    - A model whose mesh or atlas fails logs `model_failed` and shows its `PH_` box, where a bad mesh build used to be able to crash.
    - A thumbnail that doesn't decode is skipped (`thumbnail_failed`) instead of crashing the app.
    - New EVT fields and lines: `models_loaded textured`, `model_texture_ready type texture px ms`, `model_failed type reason`, `thumbnail_failed name`.
  - **Content passes**: `tools/check_catalog.py` now does what this file and docs/maintenance.md always said, accepting a catalog whose SHA-256 a content pass records (the "Content passes" section below). `tools/release_checks.sh` reports it, and forwards NOTE lines about imported models' credits.
  - **Tests**:
    - `TestFixtures.catalog` is now a frozen copy of §6.3's catalog (`core/src/test/resources/catalog/catalog_6_3.json`), so the logic tests keep their numbers through content passes. `TestFixtures.liveCatalog` is the shipped one, for the asset tests.
    - FR-01 cases in `core/src/test/resources/catalog/fr01_cases.json` run in both `CatalogCodecTest` and the editor's Python checks.
    - A new stdlib `unittest` suite in `tools/tests/`.
- **Deviations from the PRD** (the PRD stays unchanged):
  - **D-16:** the shared palette is now for the procedural models only. Imported models carry their own atlases (`models/<id>.tex.jpg|png`, `<id>.alpha.png`).
  - **DATA-02:** `meta.json` is version 2, with the optional `texture`, `alphaTexture`, `roughness` and `metallic`. `.gmesh` keeps its layout and adds material 2 (see-through).
  - **§6.4:** models still come only from `gen_models.py`, now from factories or GLBs. Triangles are reported, not checked. The stage, check, self-test, sync order replaces writing in place.
  - **TECH-11:** the seeds are pinned in `sources.json` (still 1337 + Phase 5's index), so reordering never changes a model.
  - **PERF-07:** no per-model triangle cap, by the human's choice. The preview's 250,000-triangle budget and the garden's 25 m box distance still apply at runtime.
  - **FR-29:** a third model part, mesh and atlas loading on first use, and the `PH_` fallback on failure.
  - **D-40:** imported thumbnails are rendered with their textures.
  - **DATA-08 ("no network code"):** applies to the app. The editor is a development tool on 127.0.0.1 that never ships in the APK, and the release checks' source greps still cover `app/src/main` and `core/src/main`.
- **Files beyond the plan's list:** `tools/models/glb_builder.py`, a GLB writer for the tests and the probe.

#### Verification (cloud session, no emulator)
| Check | Result | Evidence |
| --- | --- | --- |
| Tools' tests (Python 3.13, Pillow 12.3) | 74 pass | `python3 -m unittest discover -s tools/tests -t tools` |
| Rebuild every model | 0 files changed but `meta.json`'s version (berry, bed and shed differ by ~1e-15 in normals here, within the sync tolerance) | `tools/gen_models.py`, `--self-test` 0 problems |
| `check_catalog.py` | 20 items, 0 differences | |
| `:core` unit tests | 597 pass, through a scratch Gradle build of `:core` alone with the same versions: the full build needs AGP from dl.google.com, which this session couldn't reach | |
| `:app` | The changed files compile against stubs of the Android, Compose and PICO classes they use. **Not built for real** | |
| Import probe, full and `--dense` (140,000 triangles, 32-bit indices) | Builds, atlases and thumbnail right; 3 s for the dense one | `tools/models/probe_glb.py` |
| Editor, end to end in headless Chromium | Import the probe as the shed, fit its size, publish, record a content pass; `check_catalog.py` accepts it and the self-test passes | docs/evidence/content-editor/ |

#### Known risks and their fallbacks (need the emulator or the headset)
- **Texture alpha** in a `TRANSPARENT` PBR material isn't confirmed. If see-through parts draw solid, set their materials to Solid, Glass or Hidden in the editor.
- **Sorting of see-through foliage** may show artifacts. Fallback: Solid; transparent texels are filled with nearby color, so cut-outs still look leafy.
- **Face culling:** double-sided materials get reversed copies of their faces. If the SDK doesn't cull, they z-fight; untick "Both sides".
- **Memory** against PERF-08's +20%:
  - each 1024² atlas is about 5 MB of texture memory, in the garden and the preview each;
  - its Bitmap is kept alongside (`KEEP_TEXTURE_BITMAPS`, a probe answer).
  - Fallbacks: a smaller atlas per model, then `KEEP_TEXTURE_BITMAPS = false` once the headset shows textures survive a recycle.
- **Frame rate** with heavy models (PERF-04; PXRC wants 72 FPS): the editor shows each model's numbers. Fallbacks: simplify in Blender, or shorten the LOD distance.
- **`UNLIT_BAKED`** draws imported models unshaded. It's only a fallback mode.

#### Human checklist (open)
- [ ] On the Mac: `./gradlew :app:assembleDebug testDebugUnitTest :core:test` and `:app:lintDebug`. This session couldn't build `:app`.
- [ ] Run `tools/.venv/bin/python3 -m unittest discover -s tools/tests -t tools` with the venv's Pillow.
- [ ] Open the editor (`tools/.venv/bin/python3 tools/catalog_editor.py --open`) and look around without publishing.
- [ ] Emulator probe of the textured path:
  1. On a scratch branch, write `tools/models/probe_glb.py --out tools/out/probe.glb`.
  2. Import it as one item in the editor and publish.
  3. Build and install, then place it in the garden and in the 3D preview.
  4. Check the EVT lines: `models_loaded … textured=1`, `model_texture_ready`, no `model_failed`. Expect FRONT on +Z and UP on top, the 3 × 3 checker, the window's alpha gradient, the leaf cut-out from both sides, and the pane as Gaia's glass.
  5. `dumpsys meminfo` against the 135 MB baseline. Then drop the branch.
- [ ] Headset: the same probe in daylight, for texture alpha, culling, colors, memory and FPS.
- [ ] Before shipping imported models: their credits in `docs/store/attribution.md` and the About text, then a content pass recorded for the final catalog.

### 2026-11-20: the first-time tours
The human asked for a first-time user experience that walks through everything the app does, step by step, and shows the controls. Not a PRD phase; Phase 7 is still next. PRD v1.2.1 records it (F1 step 2 and Appendix B). Done on the emulator; the headset settles how it feels.

#### Done
- **Two tours.** `:core`'s `core/tour` holds them, pure, with 25 tests (`TourReducerTest`, `CalloutPlacementTest`):
  - `Tours.WINDOW`, 17 steps (16 apply at a time): welcome; the controls guide; the plan name; the plot chip; Undo and Redo; Add items; the 3D preview and its toolbar (or, with the Garden volume on, a card about the volume); Summary; editing an item; Shopping list; Plans; Settings; the footer; Go to garden; done.
  - `Tours.GARDEN`, 17 steps: welcome; the garden's controls; the dock and Pin dock; Leave garden; the alignment chip; Undo and Redo; the mini-map; setting up the site (only while the plan isn't aligned); Add, Select, Measure, Boundary, Pins, Sun and Site on the rail; safety; done.
  - `TourReducer`: Next, Back, Skip, a step's own signal, and a recheck when the conditions change. Steps whose conditions don't hold are passed over and not counted ("STEP 7 OF 16").
  - `CalloutPlacement`: the card goes on its target's preferred side (below the header's and top bar's buttons, above the footer, beside the Inspector, the main area, the rail and the mini-map), else any side with room, else the middle.
- **On screen** (`ui/tour/`): a scrim with a lit, ringed cut-out around the step's control, and a dark card beside it. The card has:
  - "STEP n OF m" and Skip tour;
  - the title and the words;
  - HOW TO DO IT: one line per way of acting, each with its icon (look and pinch; pinch and drag; a controller's ray and trigger; the step's keyboard shortcuts; buttons that work from where you stand);
  - TRY IT for steps that wait for the user: the step moves on by itself when the user opens that pane, picks that tool, or the plan aligns;
  - Back and Next ("Not now" and "Start the tour" on the first card, Done on the last).

  The scrim takes no input, so everything under it, the lit control included, still works. The controls steps show the full guide: hands, controller and keyboard in the window; hands, controller and walking in the garden.
- **When they run.** `domain/TourSession`:
  - the window tour starts by itself about 0.9 s after the window first shows (`TourConfig.AUTO_START_DELAY_MS`), once Settings are read, until it's finished or skipped;
  - the garden's starts when the dock is first placed on a visit, until it's finished or skipped. Leaving the garden halfway ends it without marking it done, so it starts again next visit;
  - opening the garden ends the window tour and counts it as seen;
  - `AppSettings.tourWindowDone` and `tourGardenDone`, saved as `tour_window_done` and `tour_garden_done`.
- **Taking them again.** Settings → HELP: Take the tour, Controls (a dialog with both guides) and the switch "Garden tour on my next visit". The dock's Site panel gets a Garden tour button.
- **EVT lines:** `tour_started tour auto`, `tour_step tour step n of how=start|next|back|done|auto`, `tour_ended tour how=finished|skipped|replaced step`, `controls_shown`.
- **DBG `tour`:** `window|garden|next|back|skip|reset|done|controls|state` (CLAUDE.md).
- **Targets.** `Modifier.tourTarget` tags the header's and the compact header's controls, the main area, the 3D view's toolbar, the Inspector, the footer, and the dock's chip, Undo and Redo, Pin dock, Leave garden, rail buttons, content and mini-map. A step whose control isn't on screen shows its card in the middle.
- **Garden events for the tour:** `GardenSession.toolChosen` (a rail pick or DBG `dock_tool`, not a tool a selection or the end of set-up opens) and `dockShown`.
- **New icons:** `ic_gaia_hand`, `ic_gaia_controller`, `ic_gaia_keyboard`, `ic_gaia_help`.

#### Verification (emulator-5554, Windows PC)
Evidence is in docs/evidence/tour/. The emulator's window was covered for most of the pass, so it rendered at 2–3/60 and each step waited 15–25 s before its capture; a few captures were torn frames and were taken again.

| Check | Result | Evidence |
| --- | --- | --- |
| Builds | `assembleDebug` | — |
| Unit tests | 652 `:core`, 0 failed (25 new: 14 `TourReducerTest`, 11 `CalloutPlacementTest`). 25 app, 5 new (`TourTextsTest`), all pass; the 3 `FilePlanStoreTest` failures expect `/` and get Windows' `\` (pre-existing, Windows only) | — |
| Lint | 0 errors, 36 warnings, the same as before; none in the changed files | — |
| First launch | `tour_started tour=window auto=true` about 0.9 s after `launch_window_shown` | `00_first_launch_welcome.png`, `01_w_welcome.png` |
| The window tour | All 16 steps through DBG `tour next`, each card beside its control, then `tour_ended how=finished` and `window_done=true` | `01`–`16_w_*.png`, `01_window_tour_events.txt` |
| The garden tour | Started by itself when the dock appeared (`auto=true`, 17 steps); `align_identity` finished set-up and moved on by itself (`how=done`, now 16 steps); `dock_tool add` and `dock_tool select` finished their "try it" steps (`how=done`); `how=finished`, `garden_done=true`; leaving the garden after it changed nothing | `20`–`34_*.png`, `02_garden_tour_events.txt` |
| Controls | The window's guide (hands, controller, keyboard), the garden's (hands, controller, walking), and Settings → Help → Controls | `02_w_controls.png`, `21_g_controls.png`, `17_controls_dialog.png` |
| Found and fixed on the emulator | (1) The overlay lifted with `offset(z)` the window's size hid all the window's content behind it: only the card floats now. (2) PicoTheme's text is dark on the emulator's light glass, so the card's text was dark on dark: it uses its own light text. (3) Moving the dock's `backgroundMaterial` to a child made it a layer over the tour's overlay: it's back on the dock's root. (4) AlertDialog keeps to about 620 dp, so the Controls dialog's titles broke mid-word: icons sit above titles, and the dialog is 680 dp | the captures above |
| Errors | One ANR, "failed to complete startup", on the freshly booted emulator at 2/60, 8 s before the tour started (the system's settings app had one at boot too); none after. No crash | — |

#### Deviations
- **Not a PRD phase.** It goes under "After Phase 8". PRD v1.2.1 changes F1 step 2, which said nothing opens by itself.
- **Scripted passes:** after `pm clear`, send DBG `tour done` first, or the window tour covers the captures (CLAUDE.md).
- **The design check wasn't run:** this Windows checkout has no `.claude/skills/` (`pico-cli setup` hasn't run here). The new colors are in `VisualConfig` with the `design-style` comment; add `tourScrim=#8C080A08` and `tourCard=#F5161C17` to the check's list when it next runs.
- **`CatalogCodecTest`'s test name had quote marks,** which Windows can't put in a class file's name, so `:core`'s tests didn't compile on this PC. It's renamed, with the same test.
- **The card's text and fill are fixed colors,** not PicoTheme's roles, because the card has to read on the scrim whatever the theme's glass is.
- **Pinches on the cards, and on the lit controls under the scrim, ran through DBG only,** as every gesture so far.

#### Known issues
- **The main area isn't dimmed** while another step shows: the 3D preview is a portal in front of the window's surface, and the scrim stays on the surface.
- **A dock card can scroll:** "Set up your site" is long for the 320 dp card, so its "try it" line sits under the fold until scrolled.
- **The garden tour starts again on the next visit** if the user leaves the garden halfway through it.

#### Human device checklist (PICO Space Pro)
- [ ] First launch: the welcome card appears; Start the tour walks every step, and each lit control can be pinched through the scrim (Plot chip, Add items, Shopping list, Plans, Settings move the tour on by themselves).
- [ ] The card floats above the 3D preview and reads well; the lifted card and the scrim don't stop pinches on the window.
- [ ] Settings → HELP: Take the tour, Controls, and the garden switch.
- [ ] In the garden, the tour starts when the dock appears; setting up the site moves it on; each rail tool's "try it" works with a real pinch, and the card never blocks Leave garden.
- [ ] Judge the words outdoors: legible on the dock in daylight, and the controls guide matches what hands and controllers really do on the headset.

### 2026-11-20: headset feedback
A tester's notes from the headset (PICO B3110, OS build 6.2.0): the headset's cable to its battery makes walking 3 m between site markers awkward, and four bugs. Not a PRD phase; PRD v1.2.2 records it. Built and unit-tested on the Windows PC and installed on the headset (`PB321XPGL6110024G`), not the emulator, at the human's request.

#### Done
- **Markers and corners set with the controller's ray, from where the user stands.** In every alignment step (new markers, re-align with markers, Place your plot, re-align by corners, Fit boundary) a ray tap reaches `AlignConfig.RAY_PINCH_MAX_M = 12.0` m; a hand pinch still needs the user within `PINCH_MAX_M = 2.0` m.
  - `AlignEvent.Pinch` carries a `PinchInput` (HAND or RAY). A ray tap too far away gets the new notice "Too far — aim at a spot closer to you." (`AIM_CLOSER`); a far hand pinch gets "Walk closer, or aim at the spot with a controller."
  - `GardenGestures` maps `SpatialTapValue.interactionKind` through `PlatformConfig.RAY_KINDS` (`RayBasedPinch`, which the knowledge base calls "Tap with ray", and `Pointer`). The SDK doesn't say which controller tapped, so the right one works, and so does the left.
  - `align_pinch input=ray|hand kind=<InteractionKind> dist` logs every alignment pinch, so the headset shows what a real trigger reports.
  - The steps' words: "Point your controller at the spot on the ground and pull the trigger — no need to walk there. With your hands, stand by it and pinch." under each step, "Now the second spot: aim at it and pull the trigger.", "Find marker A (Gate), aim at it and pull the trigger.", "Aim at the real spot of corner A and pull the trigger.", and the garden tour's and Controls guide's lines.
  - DBG `ground_ray "x z"` is `ground_tap` as a ray.
- **"Go to garden" after an interrupted set-up.** Home only stops the Stage (ON_PAUSE, ON_STOP; the knowledge base's Stage lifecycle page): its content stays composed, so `stageOpen` stayed true and the button returned silently until the process died. The headset's own log from the tester's run shows it: `lifecycle container=garden state=background` at 15:45:58 and no `stage_closed` after. Now the button, pressed while the Stage is stopped, closes it (`stage_reopen from=background`, `stage_closed reason=reopen`) and opens a new visit; if the close doesn't come back within 3 s it opens the garden again, which brings the stopped Stage forward (`stage_reopen_failed reason=close_timeout`). Pressed while the Stage is in front, it logs `intent_ignored reason=stage_open`. DBG `background` reproduces Home.
- **The keyboard goes away.** No text field dropped its focus on Done or Apply, so PICO OS 6's keyboard panel stayed up. `ui/common/DismissKeyboard.kt` hides it and clears focus, from Done and from Apply (or Clear) in the Plot pane's Width, Depth and North, the location fields, the dock's length field, the "Other" marker label, the pin rename and the plan name.
- **The notice plate's text is white** (`VisualConfig.noticeText`). It used PicoTheme's `labelPrimary`, which follows the system's light glass and came out dark on the plate's fixed dark fill: the "tooltip" during set-up ("Markers farther apart are more accurate.", "Walk closer…").
- **The dock stays reachable behind items.** A controller's ray stops at the first collider, so an item between the user and the dock took the pinches meant for its buttons. `:core`'s `DockOcclusion` finds the items whose box (footprint grown by `DockConfig.BLOCK_PAD_M = 0.10`, base to top) crosses a sight line from the eye, or from `HAND_DROP_M = 0.50` below it, to the dock's center or a corner. `GardenSession` evaluates it with the fades (5 Hz) and those items lose their colliders until they're out of the way (`dock_blockers count`).

- **Found on the headset: a controller can't pinch the ground at all.** With the first build installed, the tester's trigger presses on the ground never reached Gaia. The headset's input log shows why: each press hit the ground collider (`SelectEvent3D` at (0.03, 0.00, −1.99) m, 2 m ahead), but between press and release the hand moved the ray a few centimeters, past the tap slop at that distance, so the system reported a `DragEvent3D` and `TapEvent3D {INVALID}`. Gaia ignores drags on empty ground. Presses on the nearby dock stay taps, and the emulator's mouse never wobbles, which is why this never showed before. Now `GardenGestures.onPointer` reads the garden's raw pointer events (`detectSpatialPointerEvent`): a ray press and release within `GardenConfig.RAY_TAP_MAX_MS = 700` with the controller turned at most `RAY_TAP_MAX_TURN_DEG = 6`, pressed on the ground, is a ground tap at the press (`:core`'s `RayTap`, `ray_press tap ms turn on_ground`). The tap path leaves ray taps on the ground to it. Every ground tap gains from it: markers, corners, placing and moving items, the tape and pins.
- **The guide line runs only between the markers.** It used to run from A to the user's feet during the second marker step, with its live length; the tester asked for it only from A to B, once B is placed. `GuideAssembler` no longer follows the head (it's off the frame tickers), and `OverlayConfig.GUIDE_REFRESH_HZ` is gone.
- **No more fading.** With `FADE_MODE = OUTLINES` a near item's model was switched off, so on the headset items vanished as the tester came close. A gradual opacity fade (1 from 1.5 m down to 30% at the item, eased over 400 ms) was tried next and removed at the tester's request: it felt slow and cost frame time. The log showed why it cost so much: the walking fade switched on and off about once a second with small head movements (`items_faded count=19 reason=walking` alternating with `count=4 reason=near`), and each change rebuilt every item's look. `FADE_MODE` is now `NONE` (`FadeMode.NONE`, new): `GardenSession` skips the fade evaluation (the dock blockers still run at its 5 Hz), nothing is ever faded, and the dock's Fade items and Settings' Fade items while I walk are hidden (`PlatformConfig.FADES_ON`). The garden tour no longer mentions fading. The 3D preview's lawn used to follow `FADE_MODE`; it keeps its solid rim (`PlatformConfig.PREVIEW_SOLID_LAWN`).
- **Clear all takes the pins too, and is easy to find.** It cleared only the items, so water spigots, power outlets and trees stayed. `PlanReducer`'s clear now empties the pins as well (one undo step, `items_cleared count pins`); the site markers, the boundary and the tapes stay. The button reads "Clear all items and pins" ("Tap again to clear everything" when armed), is a solid red pill (`GaiaButtons.danger()`, `VisualConfig.dangerFill` = the `invalid` red, white text) with the trash icon, and sits right under the Summary title instead of below every row and warning. It shows whenever the plan has items or pins; before, a plan with only pins never showed it. This departs from mockups 14–16, at the tester's request.
- **The Probes tool is hidden.** The tester asked for it to be gone from what users see. Release builds never had it (`hasProbes = false`); debug builds showed it by default. Now `DebugSettings.probesTool` defaults to off, so the dock's rail has its 7 tools in every build, and DBG `probes_tool on` brings Probes back for the headset probes still open.
- **"Here, at my feet" is gone from the marker and corner steps,** at the tester's request: the step leads with a card, "Point your controller at the spot on the ground and pull the trigger. No need to walk there." with the controller icon, and "With your hands: stand beside it and pinch the ground." below. `AlignEvent.Here` stays for DBG `here`. The garden tour's set-up card shows the trigger first and no longer the "from where you stand" line.

#### Verification
| Check | Result | Evidence |
| --- | --- | --- |
| Builds | `assembleDebug` | — |
| Unit tests | 668 `:core`, 0 failed (16 new: 4 in `AlignmentFlowStartTest` for the ray's reach, 6 in `DockOcclusionTest`, 5 in `RayTapTest`, 1 in `PlanReducerTest` for Clear all taking the pins). 25 app, the same 3 `FilePlanStoreTest` failures as before (Windows paths) | — |
| Headset install and launch | Each build checked by MD5 against the local APK; launches with no crash or ANR (crash buffer and `am_crash`/`am_anr` empty for Gaia) | `docs/evidence/headset-feedback/run_log.txt` |
| Markers with the controller, on the headset | **Works** (the tester, wearing it). Both new markers set by trigger from where they stood: `align_pinch input=ray kind=RayBasedPinch`, taps 99–245 ms with the controller turning 0.07–4.09°; one 733 ms, 10.2° press was a drag and didn't count. Spots under 3 m apart got the (now white) `markers_close` notice | `02_ray_markers.txt` |
| The first ray build | The ray never made a tap on the ground: `SelectEvent3D` on the ground collider, then `DragEvent3D` and `TapEvent3D {INVALID}` (above) | the headset's logcat, 16:28 |
| No fade, on the headset | **Confirmed** by the tester (2026-11-21): models stay in full as they walk up to them, and the garden runs smoothly | — |
| Unworn | The headset falls asleep within seconds and Gaia's process is frozen, so DBG broadcasts aren't handled; checks need a person wearing it | — |
| Lint, design check | Not run this time | — |

#### Human device checklist (PICO B3110)
- [x] New plan, Go to garden, Looks right: aim the controller at a spot and pull the trigger: flag A appears there, without walking. Same for B (`kind=RayBasedPinch`).
- [ ] After the line fix: no line from A to you while B is to come; the A–B line and its length appear once B is placed.
- [ ] Spots 5–10 m away, and placing items, the tape and pins with the trigger.
- [x] Walk up to and around items: they always show in full, and the garden runs as smoothly as before the fade (the tester, 2026-11-21).
- [x] The dock's rail has no Probes button (the tester, 2026-11-21).
- [x] Summary pane: the red Clear all items and pins sits under the title; two taps clear items and pins (spigot, outlet, tree), and Undo brings them back (the tester, 2026-11-21).
- [ ] A hand pinch on the ground 3 m away still says "Walk closer, or aim at the spot with a controller." (white on the dark plate).
- [ ] Aim at a spot more than 12 m away: "Too far — aim at a spot closer to you."
- [ ] Next visit (no anchors): aim at marker A and B from one spot. Judge the accuracy: does the residual check ("Your markers are … farther apart") come up more often than with hand pinches?
- [ ] Mid set-up, press Home, then reopen Gaia from the launcher and press Go to garden: the garden opens again at the ground check (`stage_reopen`, `stage_closed reason=reopen`, `stage_opened`).
- [ ] Plot pane: type Width, Depth, latitude and longitude; Done on the keyboard and Apply both close the keyboard.
- [ ] Place a tall item (shed, tree) between you and the dock: the dock's buttons still work with the controller's ray (`dock_blockers count=1`).

### 2026-11-21: the tours, brought up to date
The human asked for the first-time tours to match the app after the headset feedback. Not a PRD phase.

**Superseded in part** by "controller-only" below: the cards no longer show pinch lines, and Gaia ignores hands.

#### Done
- **The garden is controller-first.** The trigger now works on the ground everywhere, so it leads every garden card's HOW TO DO IT (`Tours.GARDEN`): Add, Measure and Boundary show the trigger, a pinch and their from-where-you-stand button; Select shows the trigger and the two drags; Pins, Sun, Site, the dock, Leave garden and Undo show the trigger, then a pinch. Site loses its from-where-you-stand line, as setting up the site did.
- **The words.** Add, Select, Measure, Pins and Site say to point at the ground or the item and pull the trigger; Boundary says to point at the ground beside you (its corners still need the user within 2 m); the garden's controls card says the controller places, measures and sets the markers from where you stand, with hands working up close; the controls guide's controller note says the ray reaches the ground up to 12 m away. The window's Summary card mentions the red button that clears every item and pin, and Undo.
- **Already current from the headset feedback:** setting up the site (aim the controller, no walking, no "Here, at my feet"), Select (no Fade items), Stay safe (no fading), the Walking guide.
- **Test:** `ToursTest` holds every garden card with controls to the trigger first, and setting up the site and Site to no from-where-you-stand line.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 670 `:core`, 0 failed (2 new, `ToursTest`). 25 app (`TourTextsTest` passes), the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Headset | Installed (MD5 matches); DBG `tour reset` and `tour window` started the window tour (`tour_started tour=window`, 16 steps). The cards themselves wait for the tester |

#### Human device checklist
- [ ] The window tour's Summary card mentions the red Clear all.
- [ ] The garden tour: the controller line comes first on each tool's card, and the words match what the trigger does.

### 2026-11-21: controller-only, with buttons for editing
The tester asked for Gaia to work with the PICO controllers alone: every feature reachable from them, editing on combinations of A, B, X, Y and the triggers, no keyboard, no hands or pinch, and no "life-size beds". Not a PRD phase.

**Superseded in part** by "standard spatial input for every action" (2026-11-23): hands work again and the words lead with them; the buttons, the ray's drag, Back and the 12 m reach stay. The checklist line "Hands do nothing…" no longer applies.

#### Done
- **Controller-only.** Hand gestures are ignored in the garden, the window's 3D preview and the Garden volume (`PlatformConfig.HAND_KINDS`: `GazePinch`, `DirectPinch`, `Poke`); only a controller's ray counts (`RAY_KINDS`). On the headset, hand pinches arrived only with the controllers set down, and never felt reliable. The alignment flow has one reach, the ray's 12 m (`AlignConfig.RAY_PINCH_MAX_M`): `PinchInput`, the 2 m hand gate (`PINCH_MAX_M`) and its "Walk closer" notice are gone. The boundary walk keeps its own 2 m (`BoundaryWalkConfig`), since walking the line is the point. DBG `ground_tap` is a ray's tap now (`ground_ray` is its alias).
- **The right controller aims; the left one modifies.** The left trigger is a modifier, so a ray press it makes in the garden is no selection (`PadSource.leftTriggerLast()`, `intent_ignored reason=left_trigger`).
- **Buttons in the garden** (`:core` `ControllerMap`, `ControllerConfig`; `data/controller/ProviderPadSource` over `ControllerTrackingProvider`, which works only in Full Space, so the garden; the window keeps the trigger and its ray):

  | Button | Alone | Left trigger held | Left grip held |
  | --- | --- | --- | --- |
  | A | Move (or Place here with an item armed) | Duplicate | Raise |
  | B | Let go / cancel the tool (Back in the site set-up) | Delete | Lower |
  | X | Turn 15° left | Undo | Turn 90° |
  | Y | Turn 15° right | Redo | Bring here |
  | Right stick | Nudge in that direction | | |

  Buttons act once per press; the trigger wins when both modifiers are held. The stick acts past 0.6 and lets go below 0.3, repeating after 450 ms, then every 220 ms. Undo and redo work anytime in the garden; the rest need a selected item. `pad_command cmd`, `pad_tracking start support`, DBG `pad <cmd>`. `PlatformConfig.STICK_UP_SIGN = 1` (the docs say the stick's direction can vary by device), `TRIGGER_DOWN = 0.6`.
- **Ray presses.** A ray press on an item selects it at once when no tool is active (`GestureSink.onItemPress`). A dragged item follows freely (`EditorMode.Dragging.live()`) and lands on the grid when let go. A quick trigger press counts up to a 10° turn (`RAY_TAP_MAX_TURN_DEG`; a 99 ms press turned the controller 7.6°, a real drag ran 733 ms and 10.2°).
- **Words.** No hands, pinch or keyboard anywhere a user reads: the Controls guide has the controller and its buttons (and Walking in the garden), the tour cards show only controller lines, every hint says to aim and pull the trigger or to select, and the welcome card says "life-size plants" instead of beds. `ControlKind.PINCH`, `PINCH_DRAG` and `KEYS`, and the hand and keyboard icons, are gone; Settings → Help → Controls shows the controller icon. PlannerWindow's key handling stays, unadvertised.
- **Tours.** Every card shows the controller first. The words don't say "with a controller" (it's the only input): the cards say "Point the ray and pull the trigger", and the Controls guide's cards are Point and select, Buttons and Walking. The garden tour gains "Buttons" after Select (18 cards), and Select's card has a buttons line (`ControlKind.BUTTONS`). `ToursTest` holds both tours to the controller first and the garden to teaching the buttons.

- **B and Y closed the garden.** No crash: PICO OS 6 sends B and Y to the app as `KEYCODE_BACK` (the window's `ViewRootImpl` logged it right after the press), and an activity finishes on Back, so the Stage closed (`wm_finish_activity … app-request`, `stage_closed reason=system`). `ui/common/ConsumeBack` registers an `OnBackPressedCallback` on the hosting activity (activity-compose's `BackHandler` isn't on the compile classpath): the garden and the Garden volume ignore Back, and PlannerWindow's Back closes an open pane and never the window (`back_pressed where`).
- **A dragged item follows the ray's end.** A ray's drag deltas lagged behind the dot on the ground. Each drag event's controller pose (`SpatialDragValue.inputDevicePose`, in Stage meters, pointing along local −Z, as the headset's log showed) now gives the ray, and `RayTap.groundFromRay` its ground point; the item keeps the offset it had from that point when the drag began, so the grabbed spot stays under the dot (`drag_ray follow`). A pose that doesn't look hand-held (more than `GardenConfig.RAY_ORIGIN_MAX_M = 3` m up, a ray dropping less than `RAY_MIN_DROP = 0.02` per meter, or landing past 12 m) falls back to the deltas.
- **Tour cards say "point and pull" once.** The controls cards teach it; every other card shows at most one how-to line of its own (`ToursTest`): dragging on the 3D preview and the volume (one line, one icon), the buttons on Select, and what works from where you stand on Add, Measure and Boundary. `ControlKind.TRIGGER` is gone, and the garden cards' words say "aim at" without repeating the trigger.
- **The garden's controls card fits without scrolling:** a one-line body, two guide cards instead of three (the Walking card is gone from the garden guide), and short lines ("A: move · B: let go · X, Y: turn", "Left trigger + A, B, X, Y: duplicate, delete, undo, redo", …).

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 682 `:core`, 0 failed (`ControllerMapTest` 9, `ToursTest` 3, `RayTapTest` 8; the hand tests are gone). 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Headset | Installed (MD5 matches), launched, window tour restarted. The buttons and the new cards wait for the tester |

#### Human device checklist
- [ ] Select an item with the right trigger; A moves it, X and Y turn it, the right stick nudges it (if pushing up nudges it back, set `STICK_UP_SIGN = -1`).
- [ ] Hold the left trigger: A duplicates, B deletes, X undoes, Y redoes. Hold the left grip: A raises, B lowers, X turns 90°, Y brings it to you. Holding the left trigger never selects or places anything with the left ray.
- [ ] Hands do nothing in the garden, the 3D preview or the volume.
- [ ] B and Y never close the garden; Back in the window only closes an open pane.
- [ ] Drag an item with the ray: it follows the dot on the ground.
- [ ] The garden tour's second card (Controls in the garden) fits without scrolling, and no card repeats "Point the ray and pull the trigger".
- [ ] The tours and the Controls guide show only the controller, with no keyboard and no beds, and the garden tour's Buttons card matches the buttons.

### 2026-11-21: tester's round 4 (version 1.1.5)
Four requests from the tester. Not a PRD phase.

#### Done
- **The window tour's Add card** said "press + to put it at the nearest free spot", which read like a controller button. It now says the + button on a card adds the item at the nearest free spot (`tour_w_add_body`).
- **About** no longer says "Item models adapted from the Backyard Farm Planner prototype." (`about_models` is gone; UI-08 and PRIV-05 follow it). `docs/store/attribution.md`, `docs/maintenance.md` and `tools/check_catalog.py`'s NOTE line no longer point at it.
- **Version 1.1.5** (`versionName`; `versionCode` stays 1, since no build has gone to the store yet).
- **The dock's tool rail never scrolls.** With the banner showing (the break reminder, or a marker-distance warning, which the headset's ray-set markers raise often), the seven 61 dp buttons and their gaps needed 475 dp of the rail's 464, so it scrolled. The buttons now share the rail's height (`weight(1f, fill = false)`), each at most 64 dp (61 with the banner): about 59 dp each with the banner, and 51 with Probes too.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 682 `:core`, 0 failed. 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Catalog check | `check_catalog.py` passes; the NOTE line reads "check docs/store/attribution.md" |
| Headset | Installed (MD5 matches), reports `versionName=1.1.5`, launched with no crash |

#### Human device checklist
- [ ] Settings → About reads "Gaia 1.1.5" and has no Backyard Farm Planner line.
- [ ] The window tour's Add card talks about the + button on a card.
- [ ] In the garden, all the rail's tools show without scrolling, with and without the banner (a marker-distance warning or the break reminder).

### 2026-11-20: the app icon
The human asked for a custom icon, inspired by the app's theme and homesteading and heavily nature-oriented. It replaces Phase 8's placeholder (a sprout over a plot outline). Not a PRD phase. Made on the Windows PC; nothing was installed or run on the emulator or the headset, at the human's request.

#### Done
- **The design: a small green world at sunrise** ("Gaia" is the Earth), using all three layers PICO OS 6 allows, so the launcher's hover lift separates sky, world and leaves.
  - `icon_bg.png`: a dawn sky from blue to warm gold, the sun (`#FFD36B`) with a soft glow, two clouds and two birds. Opaque everywhere.
  - `icon_fg2.png`: an orthographic globe seen from 20° above. On its rim stand pines, an apple tree, a fence, a red barn, a water tank and sunflowers. Its face has a meadow plateau with three raised beds and a path, contour crop rows behind a hedge, a pond, and a forest below the equator. The rim objects are drawn first and the globe over their feet, so they stand behind its curve.
  - `icon_fg3.png`: two broad leaves with midribs and veins, cradling the world from below, and a seedling between them in the accent `#B9E27F`.
  - Colors come from Gaia's palette where one fits: meadow `#6FB04A`, app mark `#5F9A3C`, edging `#A9764A`, water `#3F86B0`, gate wood `#B98A58`, apples `#E2543A`.
- **`tools/gen_icon.py` rewritten.**
  - It draws at 4× and box-filters down with premultiplied alpha. Then the foreground layers are hardened: each pixel is fully opaque or fully transparent, keeping the antialiased colors inside.
  - It writes `design/icon/icon_bg.png`, `icon_fg2.png`, `icon_fg3.png` and `icon_store.png`, and with `--previews` four evidence images. The console icon is composited from the antialiased layers, so its edges are smooth.
  - `--self-test` checks:
    - sizes and file sizes;
    - an opaque background, not near black;
    - both foreground layers: no semi-transparent pixel, everything within the 440 px safe circle, and a minimum coverage;
    - that the console icon matches the hard layers' composite except along edges (at most 2% of pixels);
    - that a rerun is byte-identical.
- **`design/icon/PH_icon_*.png` deleted.** The new files drop the PH_ prefix, because they're the app's own art (still for approval).
- **Docs:** CLAUDE.md (Tools), `docs/maintenance.md`, `docs/store/assets-checklist.md`, and `tools/release_checks.sh`'s note for a replaced launcher icon.

#### Verification
| Check | Result | Evidence |
| --- | --- | --- |
| `gen_icon.py --self-test` | 0 problems. Foreground pixels: 264,886 (fg2) and 50,110 (fg3). Darkest background channel: 108. A rerun is byte-identical | `docs/evidence/app-icon/self_test.txt` |
| Safe circle | Farthest opaque pixel: 419 px from the center (fg2) and 423 px (fg3), within 440 | — |
| Looks | The layers side by side, the console icon in its circle, the icon at 256, 128 and 64 px on a dark backdrop, and a stand-in for the hover lift. At 64 px the world, the barn, the tree and the leaves still read | `01_icon_layers.png`, `02_icon_circle.png`, `03_icon_sizes.png`, `04_icon_hover.png` |
| Build, tests, emulator | **Not run:** no app code or resource changed. The APK still carries the template's launcher icon until the configurator step | — |

#### Not done
- **The icon isn't in the APK.** As in Phase 8, the SDF files' format isn't documented, so App Identity Configurator has to write `drawable/icon_3d_*`, the SDF files and `mipmap-xxxhdpi/ic_spatial_launcher.png` (human checklist in Phase 8). Superseded on 2026-11-21 (next section).
- **The header's in-app mark (UI-02)** is still Phase 8's PH_ square.

### 2026-11-21: the launcher icon is a PNG in the APK
The human installed main (7c97220) on the headset and saw no Gaia icon. Not a PRD phase. Made on the Windows PC.

#### What was wrong
- **The APK still had PICO's template icon.** Its blue and purple panels were in `mipmap-xxxhdpi/ic_spatial_launcher.png`, and the template's two layers and SDF files were in `drawable/icon_3d_*`, untouched since Phase 0. The 2026-11-20 icon was only in `design/icon/`, waiting for App Identity Configurator.
- **The headset's icon service gives up offline.** At install PICO OS starts `com.picovr.iconservice`'s `IconGenerateService` for the package. It waited 10 s for a "Tea" device id, then logged `icon_generate_failed {"stage":"device_id","reason":"StageException:Tea device id is unavailable after timeout"}`. The headset had Wi-Fi on but no network (`Active default network: none`). That device id is presumably server-issued; this is inferred from the log, not documented. The human doesn't want the icon to depend on the Internet.

#### Done
- **`tools/gen_icon.py --launcher <res>`** also writes the flat icon as `<res>/mipmap-xxxhdpi/ic_spatial_launcher.png`, byte for byte the same as `design/icon/icon_store.png`. With `--self-test`, the same flag checks the two match. The manifest's `android:icon` and `android:roundIcon` already point at it.
- **No layered icon.** The `icon.3d.list` and `icon.sdf.list` meta-data, `values/drawables_3d.xml` and `drawable/icon_3d_layer_0/1` and `icon_3d_sdf_0/1` are gone. They showed the template's art, and the SDF files can't be made here (their format isn't documented). The launcher's hover lift is lost until App Identity Configurator writes a layered icon, if that's ever wanted.
- **`tools/release_checks.sh`** notes whether the launcher icon is `icon_store.png`.
- **Docs:** CLAUDE.md (Tools, Phase 8's icon fact, Headset facts), `docs/maintenance.md`, and this file's human checklist.
- **Left as they were:** the template's unused adaptive icon (`mipmap-anydpi/ic_launcher*.xml` and `drawable/ic_launcher_foreground.png`). The manifest never names it.

#### Verification
| Check | Result | Evidence |
| --- | --- | --- |
| `gen_icon.py --self-test --launcher app/src/main/res` | 0 problems; the launcher icon is the flat icon. `design/icon/` reran byte-identical on Windows | `docs/evidence/launcher-icon/01_self_test.txt` |
| The APK | `application: icon='res/mipmap-xxxhdpi-v4/ic_spatial_launcher.png'`, with the same SHA-256 as `icon_store.png`. No `icon.3d.list` or `icon.sdf.list`, and no `icon_3d_*` | `03_apk.txt` |
| Headset install (B3110, offline) | Installed over the earlier build. The launcher logs `No icon.3d.list resource in meta-data`, then `getRedirectedIcon [2131558402]` (0x7f0d0002, `@mipmap/ic_spatial_launcher`) and `LaunchpadIcon, sdf is null`. The icon service still logs `icon_generate_failed ... stage=device_id`, but the launcher no longer needs it | `02_headset_install_log.txt` |
| Unit tests (Windows) | `:core` 682/682. `:app` 21/24: three `FilePlanStoreTest` cases expect `plans/p_a/plan.json` and get `plans\p_a\plan.json`. That's Windows' path separator, and fails on main too; it doesn't involve the icon | — |
| Looking at the launcher | **Not done:** the headset was asleep, so no one has seen the icon in the launcher yet | — |

#### Human checklist
- [ ] On the headset, offline, find Gaia in the launcher: it shows the small green world at sunrise, not the template's blue and purple panels.

### 2026-11-23: standard spatial input for every action
The client's comment: apps built on the Spatial SDK already take controllers, and Spatial Input works with gaze and pinch, controllers or a mouse, so controller input shouldn't come first; every action in Gaia must work with standard spatial input. The human asked for it with the earlier headset issues in mind (the cable to the battery that makes walking awkward, presses that arrived as drags, hand pinches that never felt reliable, items that vanished up close), and for hand gestures to feel as natural as possible. Not a PRD phase; PRD v1.2.3 records it. **Supersedes** "controller-only" (2026-11-21): hands work again, and the controller's buttons stay as shortcuts.

**Superseded in part** by "slower pinch drags" (2026-11-24): gaze and pinch no longer scales its drag by distance, and a hand's tap is judged by time alone.

#### Done
- **Hands work everywhere again.** The garden, the window's 3D preview and the Garden volume no longer drop `GazePinch`, `DirectPinch` or `Poke`. `PlatformConfig.inputOf` sorts each `InteractionKind` into `:core`'s `PressInput`: RAY (`RayBasedPinch`, `Pointer`, `Unknown`), GAZE (`GazePinch`) or DIRECT (`DirectPinch`, `Poke`, `DIRECT_KINDS`). The kind only picks the tap and drag rules below; nothing is ignored.
- **Every press is judged by Gaia, for every input and target.** The headset showed the system's tap often never comes: a trigger press on the ground a few meters away arrived as a drag, and a pinch wobbles as it closes and opens. `GardenGestures.onPointer` now keeps each press per pointer (two hands can press at once; `:core` `PressTracker`), on the ground, an item, a flag, a post, a pin or a marker, and its release is a tap at the spot it pressed when `GroundPress` says so: a ray within 700 ms and 10° of turn, as before; a hand within `HAND_TAP_MAX_MS = 1000` and `HAND_TAP_MAX_TRAVEL_M = 0.08` of travel, whatever the wrist did (a gaze pinch's spot is where the user looked). Every release logs `press input kind on tap ms turn travel` (it replaces `ray_press`).
- **One tap per press.** The system's tap still counts when it comes, for every input (it used to be skipped for rays on the ground). `TapDedupe` drops a second report of the same target within `TAP_DEDUPE_MS = 400` (and, on the ground, `TAP_DEDUPE_M = 0.30`), in either order (`tap_merged via on`). A system tap on "the ground" must land on it (`RayTap.groundPoint`), so a tap on a panel or the sky never drops a marker. A press that dragged an item is no tap on it (`intent_ignored reason=dragged`).
- **Selecting on press, for every input.** A press on an item selects it at once with no tool active (`GestureSink.onItemPress(uid, input)`), so a look and a pinch selects before the fingers part.
- **Hand drags that feel held.** In the garden (`GardenSession.onDrag`): a ray still follows its end on the ground. A hand's drag moves the item only past `HAND_DRAG_SLOP_M = 0.02` of hand travel (`DragSlop`), so a pinch's wobble only selects; gaze and pinch scales the hand's movement by the item's distance (`HAND_DRAG_MODE = HAND_SCALED`: distance / 0.6 m, 1–8×) so a far item keeps up; a direct pinch moves it with the hand (`DIRECT_DRAG_MODE = AS_REPORTED`). A hand's drag lands where the item was `HAND_RELEASE_REWIND_MS = 80` before the release (`ReleaseRewind`), which drops the jump of the pinch opening (`drag_rewind dist`). `drag_input input follow gain` logs each drag (it replaces `drag_ray follow`). The 3D preview and the volume take the same dead zone for hands. No real hand drag has run, so `hand_drag reported` (DBG) tries the unscaled gain.
- **The 12 m reach holds for every input.** The cable issue stands, so a look and a pinch sets markers and corners from where the user stands, like the ray (`AlignConfig.RAY_PINCH_MAX_M`; `align_pinch input kind dist`). The boundary walk keeps its 2 m.
- **Hover feedback for gaze** (`ITEM_HOVER = true`): items, flags, posts and pins light up where the user looks or points, since gaze and pinch has no ray to show what a pinch will land on. The ground has no hover.
- **A stale left trigger never blocks a hand.** The left trigger, as a modifier, used to count from its last press forever, so a hand's ray (`RayBasedPinch`) after the controllers were set down could read as it (`intent_ignored reason=left_trigger`). It now counts only while held or within `LEFT_TRIGGER_GRACE_MS = 500` of its release, and only for RAY input.
- **The words.** Every hint says to tap (look and pinch, pull the trigger or click), not to aim and pull the trigger: Add, Select, Measure, Pins, the boundary walk, the marker and corner steps, the residual and "too far" notices, and the 3D preview's hint. The aim card leads with the hand icon ("Look at the spot on the ground and pinch. No need to walk there.") over "With a controller, point at it and pull the trigger." The Controls guide shows Hands first, then Controller or mouse (the window) or Controller (the garden), and Settings → Help → Controls adds the controller's buttons under the garden's cards (`ControlsGuide(withButtons)`); the garden tour's controls card keeps two cards, so it still fits without scrolling. The tours: `ControlKind.DRAG` ("Pinch and move your hand to drag, or hold the trigger and move", hand icon) replaces `TRIGGER_DRAG` on the preview, the volume and Select, `BUTTONS` is gone, and the Buttons card is "Controller shortcuts". Each card still shows at most one line of its own (the tester's ask). The hand icon is back (`ic_gaia_hand`); the keyboard stays unadvertised.
- **DBG** (debug builds): `press "<ray|gaze|direct> x z ms move"` (a judged press), `drag_hand "n dx dz"` and `drag_direct "n dx dz"` (a streamed hand drag), `hand_drag scaled|reported`.
- **Tests:** `GroundPressTest` (10: the rules per input, per-pointer tracking, dedupe, the dead zone, the rewind); `ToursTest` holds the tours to the controls card second, DRAG on the preview and Select, and the shortcuts after Select.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 694 `:core`, 0 failed (`GroundPressTest` 10 new; `ToursTest` 5, rewritten; up to date on main, which doesn't touch `:core`). 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths); `TourTextsTest` passes |
| Lint | `lintDebug`: 0 errors, 36 warnings; none from this change (the two in `strings.xml` are older plural hints) |
| Design check | Not run: `.claude/skills/` isn't installed on this PC (`pico-cli setup` hasn't run here) |
| Emulator | Not used, at the human's request |
| Headset install and launch | Rebuilt on the latest main (`d37f956`, the launcher icon) at the human's request, since the first install came from the older branch and lacked the new icon. Installed on `PB321XPGL6110024G` (MD5 `2e3bd1a6…` matches, `versionName=1.1.5`); the launcher PNG is `icon_store.png`, with no layered icon. Online, the system's icon service built the launcher's layers (`IconService-Sync … success=true`). Launched with no crash or ANR and the window's usual EVT lines through `preview_built`. Unworn, so no gesture ran. `docs/evidence/standard-input/install_log.txt` |

#### Human device checklist (PICO B3110)
- [ ] With the controllers set down, look at the ground 3–8 m away and pinch in a new plan's marker steps: the flag lands where you looked (`align_pinch input=gaze`, `press input=gaze … tap=true`). Judge the accuracy at 3, 6 and 10 m.
- [ ] Pinch slowly, or let the hand drift as the fingers open: it still taps (`press … ms travel`). If good pinches log `tap=false`, note their `ms` and `travel`.
- [ ] Look at an item and pinch: it's selected before the fingers part, and it lights up as you look at it (hover subtle and pleasant?).
- [ ] Pinch an item and move the hand: nothing moves until the hand has moved about 2 cm; a far item keeps up without racing ahead (`drag_input input=gaze gain`); on release it stays where it was, without a jump. If far items race, try DBG `hand_drag reported`.
- [ ] Place, measure, pin and walk the boundary with hands only; Place here, Corner at my feet, and every Select-panel action (turn, raise, lower, nudge, duplicate, delete, bring here) and Undo and Redo on the dock.
- [ ] The 3D preview and the Garden volume: a look and a pinch selects, and pinch-and-drag turns the view and moves the selected item.
- [ ] Pick the controllers back up: the trigger and the buttons work as before (`press input=ray`, `pad_command`), and after holding the left trigger, a hand's ray (controllers down) still taps.
- [ ] The tours and Settings → Help → Controls show hands first; the garden tour's controls card fits without scrolling.

### 2026-11-24: slower pinch drags
The tester's feedback on the headset: "The pinch input works as expected on the UI, however once the user places one object on the grid, the movement is too quickly and extreme." The human asked for it to be slower with the pinch input specifically. Not a PRD phase; PRD v1.2.4 records it. Built on `mauricio/standard_input`, on main `d37f956`.

#### What the headset's log showed (`docs/evidence/standard-input/02_pinch_drag_headset.txt`)
- The drag: a corn placed 3.1 m away was dragged with gaze and pinch at `drag_input input=gaze gain=5.17`, from (2.50, 0.00) to (3.50, 0.75) over 6.6 s. v1.2.3 scaled a gaze drag by the item's distance (distance / 0.6 m, up to 8×), so each centimeter of the hand moved it about 5 cm. The system's own drag amount didn't need it.
- A second fault of the same change: every gaze pinch on the ground logged `press … tap=false` with 94–98° of turn and 0.41–0.56 m of travel between press and release 89–111 ms apart, which no hand does. The 8 cm travel rule refused every one; the markers and the corn came only from the system's own tap.

#### Done
- **Pinch drags move as the system reports** (`GardenConfig.HAND_DRAG_MODE = AS_REPORTED`, `HAND_DRAG_SCALE = 1.0`): about a fifth of the speed at 3 m, and the same at any distance. The 2 cm dead zone and the 80 ms release rewind stay. A ray's drag (it follows its end on the ground) and a direct pinch (1:1) are unchanged. `:core` `PlaceMath.inputGain` picks the gain per input.
- **DBG `hand_drag scaled|reported|<scale>`**, not persisted: `0.5` is half as fast again, `scaled` brings back the distance scaling. `hand_drag_mode mode scale` logs it.
- **A hand's tap is judged by its time alone** (`HAND_TAP_MAX_MS = 1000`); `HAND_TAP_MAX_TRAVEL_M` is gone. The `press` line still logs `turn` and `travel`.
- **Tests:** `PlaceMathTest` (2 new: a pinch drags at gain 1 at 3.1 and 12 m, 0.5 with a scale, 5.17 when scaled; a ray and a direct pinch keep theirs); `GroundPressTest`'s hand rule uses the headset's own presses.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 696 `:core`, 0 failed. 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Emulator | Not used, at the human's request |
| Headset install and launch | Installed on `PB321XPGL6110024G` (MD5 `0f669ad8…` matches); launched with no crash or ANR, through `preview_built` with the plan's corn. No drag has run on this build yet. `docs/evidence/standard-input/03_install_slow_pinch.txt` |

#### Human device checklist (PICO B3110)
- [ ] Place an item, then look at it, pinch and move the hand: it moves slowly and steadily, without jumps, near and far (`drag_input input=gaze gain=1.00`).
- [ ] If it's now too slow or still too fast, try DBG `hand_drag 0.5` or `hand_drag 1.5` and say which feels right.
- [ ] Gaze pinches on the ground log `press … tap=true`, and each places one marker or item (a second report of the same press logs `tap_merged`).
- [ ] With a controller, a drag still follows the ray's end.

### 2026-11-24: pinch in the first-time tours
The human asked for the onboarding (the first-time tours) to support the pinch input, after the slower pinch drags felt much better on the headset. Not a PRD phase; PRD v1.2.5 records it. The standard-input work before it is committed (`4ceda7e`).

**Superseded in part** by "the controller's tips back in the tours" (2026-11-24): the welcome and practice cards show the controller's line too, and the try lines name both.

#### What was missing for a pinch user
- The very first card (Welcome, with Start the tour and Not now) never said how to press a button; the controls card came second.
- Nothing let a first-time user try a pinch, or a pinch and drag, before the tour pointed at real controls.
- The "try it" lines said a neutral "Select Plans.", which doesn't say what to do with the hands.

#### Done
- **The welcome cards say how to press, with a pinch** (both tours): one HOW TO DO IT line, "Look at a button and pinch your thumb and index finger to press it", with the hand icon (`ControlKind.PINCH`).
- **Two practice cards** in the window tour, right after the controls card (whose body now ends "The next two cards let you try it."):
  - "Try a pinch" (`w_pinch`): a 112 dp disc with the sprout, which lights up where the user looks (`spatialHoverEffect`); tapping it moves the tour on.
  - "Pinch and drag" (`w_drag`): a SpatialUI `Slider`; letting it go at least 90% along moves the tour on (`TourConfig.PRACTICE_DRAG_DONE`).
  - Both take any tap or drag: a pinch, a trigger or a click. Each card's Next still skips ahead.
  - `:core` `TourPractice` (TAP, DRAG) with `TourSignal.PRACTICE_TAP` and `PRACTICE_DRAG`; `TourOverlay(onPractice)` → `TourSession.practice` logs `tour_practice done`. DBG `tour practice_tap|practice_drag`.
- **"Try it" lines lead with the pinch:** "Look at the plan's name and pinch.", "Look at Add on the dock and pinch.", and so on for every window and garden try line. The set-up step's line is unchanged.
- The window tour has 18 cards (17 with the Garden volume); the garden's stays at 18. Each card still shows at most one how-to line (the tester's rule).
- **Tests:** `ToursTest` (3 new: the welcome cards' pinch line, the practice cards after the controls card, each practice waiting for its own signal); `TourReducerTest` (1 new: a practice card moves on only with its own practice; the counts move to 18 and 17).

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 700 `:core`, 0 failed. 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths); `TourTextsTest` passes |
| Lint | `lintDebug`: 0 errors, 31 warnings, none from this change (its one hint, `mutableFloatStateOf`, is fixed) |
| Emulator | Not used, at the human's request |
| Headset | Installed (MD5 `f5255731…` matches), launched with no crash or ANR. DBG walk: `tour_step step=w_pinch n=3 of=18`; a drag practice on the pinch card is ignored; the tap moves to `w_drag n=4`, the drag to `w_plan n=5`; skipped after, and both tours stay done. Nobody has pinched the cards yet. `docs/evidence/pinch-onboarding/01_headset_tour.txt` |

#### Human device checklist (PICO B3110)
- [ ] Settings → Help → Take the tour: the welcome card's line says to look at a button and pinch.
- [ ] "Try a pinch": the sprout lights up when you look at it; a pinch on it moves to the next card.
- [ ] "Pinch and drag": pinch the slider's knob and move it to the right end; letting go there moves on. Short of the end, it stays.
- [ ] The try lines say to look and pinch, and pinching the control they name moves the tour on.
- [ ] With a controller, both practice cards also work with the trigger.

### 2026-11-24: the controller's tips back in the tours
The human: "Now you have removed the controller tips on the onboarding." The pinch change (`bc5325b`) had given the welcome cards a pinch-only line and turned every "try it" line into "Look at X and pinch.", so outside the controls cards a controller user was told only to pinch. Not a PRD phase; PRD v1.2.6 records it.

#### Done
- **The hand's line and the controller's, side by side,** on every card that teaches an action, the hand's first (`ControlKind.TRIGGER` and `TRIGGER_DRAG` are back, with the controller icon):
  - the welcome cards (both tours) and "Try a pinch": "Look at a button and pinch…" and "With a controller, point at it and pull the trigger";
  - "Pinch and drag", the 3D preview (or the volume) and the garden's Select: "Pinch, hold and move your hand to drag" and "With a controller, hold the trigger and move it".
- **A card shows at most one line per input** (the tester's rule, now per input). The practice cards' bodies no longer repeat the trigger, since its line is right there.
- **Every "try it" line names both:** "Look at Plans and pinch, or point at it and pull the trigger.", and the slider's "Pinch the slider's knob, or hold the trigger on it, and move it all the way to the right."
- **Tests:** `ToursTest` holds every hand tip to its controller tip right after it, and at most one line per input (9 tests).

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 701 `:core`, 0 failed. 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths); `TourTextsTest` passes, so every line has words and an icon |
| Emulator | Not used, at the human's request |
| Headset | Installed (MD5 `b4f0e359…` matches), launched with no crash or ANR; the window tour started by itself, since both tours were not done there. A DBG walk reached `w_pinch n=3 of=18` and moved on with each practice. Its skip marked the window tour done, so DBG `tour reset` and `tour window` put both flags back to not done and the tour back on its welcome card. `docs/evidence/pinch-onboarding/02_controller_tips_headset.txt` |

#### Human device checklist (PICO B3110)
- [ ] The welcome card shows two HOW TO DO IT lines: the hand's, then the controller's.
- [ ] "Try a pinch" and "Pinch and drag" each show a hand line and a controller line, and the trigger works on both.
- [ ] Every "try it" line says to pinch, or to point and pull the trigger.
- [ ] The garden tour's welcome and Select cards show both lines, and nothing needs scrolling on the dock that didn't before.

### 2026-11-24: no mouse
The human: "Can you please remove all mouse references. The app is not usable with a mouse." Not a PRD phase; PRD v1.2.7 records it.

#### Done
- **The app's text names hands and a controller only:**
  - The Controls guide's second card is "Controller" (it was "Controller or mouse"). Its lines are "Point at a button and pull the trigger to press it." and "Hold the trigger and move the controller to drag."
  - The window tour's controls card: "Use your hands or a controller — whichever you like. To tap, look and pinch, or point and pull the trigger."
  - "Try a pinch" no longer says a mouse click does the same.
  - Settings → Help: "Controls lists how to tap and drag with your hands or a controller."
- **Code comments** no longer call `Pointer` a mouse's or list a mouse among the inputs (`PlatformConfig`, `PadSource`, `GardenSession`, `GardenGestures`, `ControlsGuide`, `TourOverlay`, `:core` `AlignmentFlow`, `GroundPress`, `Tour`, `Tours`). `Pointer` still follows the ray's rules, unadvertised.
- **Docs:** PRD §5.5's input map has a Keyboard column instead of Keyboard/mouse, with its click and mouse-drag cells removed. `docs/store/listing.md` no longer proposes Keyboard & Mouse in the console's Controllers field.
- **Kept**, since they aren't about using Gaia with a mouse: D-44's note on the web prototype's ghost that followed the mouse, CLAUDE.md's note on the emulator's mouse simulation, the earlier phases' emulator "real mouse gestures" passes, and the client's quoted comment above (2026-11-23).

#### Verification
| Check | Result |
| --- | --- |
| No mouse in the app | `grep -i mouse` finds nothing in `app/src` or `core/src`, Kotlin or XML |
| Builds | `assembleDebug`; the APK's `resources.arsc` holds no "mouse" |
| Unit tests | 701 `:core`, 0 failed (up to date: only comments changed there). 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Emulator | Not used, at the human's request |
| Headset | Installed (MD5 `c250971e…` matches), launched with no crash or ANR; the window tour started by itself, and a read-only `tour state` shows both tours still not done. `docs/evidence/pinch-onboarding/03_no_mouse_headset.txt` |

#### Human device checklist (PICO B3110)
- [ ] Settings → Help → Controls, and the window tour's second card, show Hands and Controller, with no mouse.
- [ ] "Try a pinch" and Settings → Help's caption don't mention a mouse or a click.

### 2026-11-24: the floor under the head
The human: "There is one slight issue when detecting the floor, preventing the user from interacting with the UI once they go into the garden." Not a PRD phase; PRD v1.2.8 records it.

#### What the headset showed (`docs/evidence/floor-check/01_dock_blocked_headset.txt`)
- Two garden visits opened at the ground check with the garden tour's welcome card on the dock. Nothing on the dock answered: no tour step, no Raise, Lower or Looks right. Every press, the controller's trigger (`press input=ray kind=RayBasedPinch on=ground tap=true`) and the finger's poke (`input=direct kind=Poke on=ground`), landed on the floor plane, and the flow ignored it (`intent_ignored reason=not_aligned`).
- DBG `dump_state` afterwards: `head_y=-0.22 ground_y=0.00`. Gaia takes the Stage's origin as the floor, and the knowledge base puts it at the user's feet, but this visit had it at about head height. The invisible floor collider sat above the dock (0.45 m below the eyes), so every ray and every fingertip hit it first. The 03:20 visit, with the origin at the feet, had a working dock.
- The ground check couldn't have fixed it either: it moved the floor only ±0.5 m from the origin.
- The tour wasn't the cause. It only shows itself at the start of a visit, which is when this happens.

#### Done
- **The floor goes under the head** when the visit's first head pose isn't a plausible height above it: less than `GroundConfig.MIN_EYE_M = 1.0` m or more than `MAX_EYE_M = 2.4` m. It moves `ASSUMED_EYE_M = 1.60` m below the head, in any step, before the dock is placed (`:core` `GroundModel.fromHead`, `AlignEvent.HeadHeight`, `ground_set y source=head eye`). A plan aligned by anchors keeps the anchors' floor. A recenter or a resume checks again.
- **The ground check counts from that floor:** Raise and Lower move ±0.5 m from `AlignState.groundBase` (the system's floor, or the one under the head), not from the origin.
- Standing (1.4–1.8 m), sitting (about 1.15 m) and tall users keep the system's floor.
- **Tests:** `AlignmentFlowFloorTest` (6: the headset's −0.22 m gives a floor at −1.82 m, plausible heights keep the floor, a head far above moves it up, the ground check around the new floor, a new visit keeps it, anchors keep theirs); `GroundModelTest` (2 new).

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 709 `:core`, 0 failed (8 new). 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Emulator | Not used, at the human's request |
| Headset | Installed (MD5 `3e6bfc0b…` matches), launched with no crash or ANR. Nobody has opened the garden on this build yet, so the fix itself is unchecked there |

#### Human device checklist (PICO B3110)
- [ ] Go to garden: the dock's buttons and the tour card answer the trigger and a pinch from the first card.
- [ ] If the origin is off again, the log shows `ground_set source=head`, and the grid lies on the real ground, or within the ground check's ±0.5 m of it.
- [ ] Standing normally, with the origin at the feet, no `ground_set source=head` line, and everything as before.

### 2026-11-24: no outdoor checklist, and a dock that drags
The human: "Remove the warning about the direct light or "going outside" that appears when you're about to enter the garden", make the dock "an independent one that can be dragged like any other Spatial UI", "keep the placement on the user like it is, just smoothen the calculation of where it's placed", and "implement an operation that just makes it face the player". Not a PRD phase; PRD v1.2.9 records it.

#### Done
- **No outdoor checklist.** "Go to garden" goes to permissions and the Stage (`GardenSession.goToGarden` is `openGarden`). Gone with it: `OutdoorChecklistDialog`, the Settings row (OUTDOORS keeps the break reminder), `AppSettings.checklistMode` and `checklistLastDay`, `SafetySchedule`'s checklist rule, DBG `checklist` and `checklist_mode`, and the dialog's strings and sizes. `PrefsSettingsStore` removes the two old keys on its next write. The window tour's Settings and garden cards no longer mention it.
- **The dock drags by a bar** under it, a light pill like a system window's, by any standard input (`GardenAssembler.dockBar`, `TapTarget.DockBar`, `:core` `DockDrag`):
  - a controller's ray carries it on the ray, keeping the offset it took hold with;
  - a hand moves it 1:1 past the 2 cm dead zone, and the release lands where it was 80 ms before;
  - it stays 0.35–3.0 m from the head, turns to face it while carried, and stays put afterwards, pinned (`dock_drag input by`, then `dock_moved reason=drag`). Pin dock unpins it, and it glides back.
- **Smoother placement, same spot:**
  - the head it follows is smoothed over 150 ms, so a bob or a glance doesn't move it;
  - a glide keeps aiming at where the user is now, not where they were when it started;
  - it moves as a critically damped spring (8 rad/s), solved exactly per frame, so it eases in and out and settles in about a second at 90 Hz or 2 Hz. Until now it was a 400 ms smoothstep to a fixed target.
  - Without a head pose a running glide finishes toward the target it has (`DockFollow.hold`); before, it re-aimed at the dock itself.
- **Face me** on the dock's top bar, before Pin dock: the dock turns where it is to face the user, pinned or not (`DockFollow.faceHead`, `dock_moved reason=face`). The plan name gives way with an ellipsis so the bar fits.
- The garden tour's dock card mentions the bar, Face me and Pin dock.
- DBG `dock_drag "<ray|gaze|direct> dx dy dz"`, `dock_face`; `dump_state` logs `dock_at` and `dock_yaw`.
- **Tests:** `DockFollowTest` 22 (8 new: the spring's ease and settle, re-aiming, the same end at 2 Hz, a glance, Face me with and without Reduce motion, a drag within reach that pins, unpinning a dragged dock, no head pose); `DockDragTest` 7 (new: the ray carries it, a ray that misses or has no pose, a hand's dead zone and its release); `SafetyScheduleTest` 5 (the checklist's 5 removed).

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 719 `:core`, 0 failed. 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Lint | `lintDebug`: no new warnings |
| Design check | Not run: the skill's script isn't on this Windows machine (pico-cli setup manages it) |
| Emulator | Not used, at the human's request |
| Headset | Installed (MD5 `3481de0c…` matches), launched with no crash or ANR (`docs/evidence/dock-drag/01_headset_launch.txt`). Nobody has opened the garden on this build yet, so the bar, its drags and Face me are unchecked there |

#### Human device checklist (PICO B3110)
- [ ] Go to garden opens the garden straight away, with no checklist dialog.
- [ ] A light bar shows under the dock and lights up when you look or point at it.
- [ ] Drag the bar with the controller's trigger: the dock rides on the ray, faces you while it moves, and stays where you let go, with Pin dock lit. The log shows `dock_drag input=ray by=ray`.
- [ ] The same with a gaze and pinch, and with a direct pinch: it moves with your hand, doesn't jump when you open the pinch, and stays.
- [ ] Press Pin dock: it glides back to your front-left.
- [ ] Walk off and stop, and turn around: the dock eases into place without jerks or overshoot, and a glance or a small step doesn't move it.
- [ ] Walk past a dragged dock and turn away from it, then press Face me: it turns toward you where it is.
- [ ] With Reduce motion on, Face me and the follow jump instead of gliding.

### 2026-11-25: two-hand twist and a long-pinch quick menu
The human asked which hand gestures the headset offers beyond what Gaia uses, then: "Yes, add both" (a two-hand twist to turn an item, and a long pinch for a quick menu). Not a PRD phase; PRD v1.2.10 records it.

#### What the headset offers (knowledge base 6.1 and the 6.1.9 jar)
- Standard gestures, for every input: tap, drag, long press and double tap (`detectTapGestures` with an entity target), and with two hands rotate, scale and transform (move, turn and scale at once).
- `HandTrackingProvider`, in Full Space only: 26 joints a hand, pinch strength and an aim ray. Any other pose would be Gaia's own detector. Looking at a palm and pinching is the system's Home gesture.
- Left out: double pinch (it fights `TapDedupe`, which one pinch reported twice made necessary), two-hand scale on items (they're life-size), vertical drags for height (too easy by accident) and custom poses (not standard input, and only in the garden).

#### Done
- **Two-hand twist:** pinching an item with both hands and turning them turns it live (`detectSpatialRotateGesture` kept to the vertical axis, `TwistMath`, `EditorMode.Twisting`). It lands on 15° steps of the site frame with snap on, as one undo step (`SetItemYaw`, `item_twisted`). Under 2° it was only a grab. If the second hand joins a one-hand drag, the move so far stands. The hands' presses end in no tap (`PressTracker.consumeAll`). The rotate detector sits innermost in GardenStage, so one-hand drags work as before. `TWIST_YAW_SIGN = +1` waits for the headset.
- **Long-pinch quick menu:** a press held 700 ms on an item, by any input, selects it and opens a small panel between the user and the item, right of the line to it, within reach (`GardenGestures.tick`, `PressTracker.takeLongPress`, `QuickMenuPlacement`, `QuickMenuPanel`, `QuickMenuPlacer`):
  - Buttons: Turn 90°, Raise and Lower (these keep it open), Bring here, Duplicate, Delete and Close, the dock's cells and icons.
  - A press that already moved the item isn't a long press: a hand past its 2 cm dead zone, a ray past 10 cm. A smaller ray move is put back.
  - The release is no tap, and the system's own tap after it is merged. A tap anywhere but its item, a tool, a move or a drag puts it away. Hidden, it waits 100 m below the ground so it can't take a pinch.
- The Controls guide's garden cards and the garden tour's Select card mention both gestures.
- DBG `twist "n deg"`, `long_press "n [input] [ms]"`, `quick_menu <button>`.
- **Tests:** `TwistTest` 9 (live yaw, 15° steps with and without snap and in a turned site frame, a grab, snapping back, cancel, the alignment and Armed, taps while twisting); `GroundPressTest` 4 new (a long press offered once and not a tap, one not taken still taps, accepted targets oldest first, a twist takes every press); `QuickMenuPlacementTest` 4; `TwistMathTest` 3.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 739 `:core`, 0 failed (20 new). 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Lint | `lintDebug`: no new warnings |
| Design check | Not run: the skill's script isn't on this Windows machine |
| Emulator | Not used, at the human's request |
| Headset | Installed (MD5 `477fa036…` matches), launched with no crash or ANR (`docs/evidence/hand-gestures/01_headset_launch.txt`). Nobody has opened the garden on this build, so neither gesture has run on a real hand yet |

#### Human device checklist (PICO B3110)
- [ ] Pinch an item with both hands and twist: it turns with your hands and settles on a 15° step when you let go. The log shows `twist_start` and `twist_end deg`.
- [x] Twist clockwise, seen from above: the item turns clockwise. It turned the other way, so `TWIST_YAW_SIGN` is −1 (2026-11-26, below).
- [ ] Pinch an item with one hand and drag it: it still moves as before. Add the second hand mid-drag and twist: the move stays, and it turns.
- [ ] Hold a pinch on an item for under a second, without moving: the quick menu opens beside it, between you and the item. Releasing selects nothing else.
- [ ] Each menu button works; Turn 90°, Raise and Lower keep it open, the others close it. A pinch on the ground closes it.
- [ ] Hold the trigger on an item: the same menu. A quick pinch or trigger on an item still just selects it.
- [ ] Two controllers' triggers on an item, twisted: whether it turns.

### 2026-11-26: the twist turns the other way
The human, after trying the two-hand twist on the headset: "When it's rotating, it should be on the opposite direction than what it has set up right now. The same should be true for the opposite interaction." Not a PRD phase; PRD v1.2.11 records it.

#### Done
- `PlatformConfig.TWIST_YAW_SIGN` is −1 (it was +1), so both ways of twisting turn the item the way the hands go. Nothing else reads it: DBG `twist "n deg"` sends degrees after the sign, as before.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 739 `:core`, 0 failed. 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Emulator | Not used, at the human's request |
| Headset | Installed (MD5 `25fb2aa6…` matches), launched with no crash or ANR |

#### Human device checklist (PICO B3110)
- [ ] Twist an item clockwise with both hands, seen from above: it turns clockwise. Counterclockwise turns it counterclockwise.

### 2026-11-27: garden feedback from the headset
The human relayed eight points from a headset session: the dock shouldn't follow the user; setting the markers is confusing and users get lost, so redirect them; a remove button and a way to pick one of several overlapping items, "a small window ... to select a specific item in a radius"; a way to hide the garden and bring it back without recalculating the grid; the grid runs past the markers, which should bound it; tomato plants 25% smaller; buildings 50% larger; and no Try again or Use anyway on the dock while setting the markers. Not a PRD phase; PRD v1.2.12 records it.

#### Done
- **The dock stays put.** "Dock follows me" is off by default, under a new preference key (`dock_follow_v2`), so every headset starts with it off; the old key goes on the next settings write. Without it the dock stays where it opened or was dragged, with no distance rule bringing it back (`DockFollow.update(follow)`). **Bring here** calls it: the top bar's new button (in Pin dock's place, which returns with the follow switch), the right stick pressed in, or a long pinch on empty ground while aligned and idle (`DockFollow.bringHere`, `dock_moved reason=call`, `ground_long_press input`). Face me and the drag bar are unchanged.
- **A step card for setting up the site.** The set-up's steps move from the dock to a card in front of the user (`StepCardFollow`, `StepCardPlacer`, `StepCardPanel`): 0.85 m ahead and 0.10 m above the eyes, so the ground up to 12 m stays clear for tapping, and it comes back in front once it has been more than 55° off the heading, or nearer than 0.35 m or farther than 2.5 m, for 1.5 s. A numbered progress row names every step (`SetupSteps`: Ground, First spot, Second spot, Names; or Ground, Marker A, Marker B; or Ground, Corner 1, Corner 2), so the old "STEP n OF 3" labels are gone. The dock's content area says the steps are on the card, with "Show the steps here". On a first visit the card waited for the garden tour's set-up card; since 2026-11-28 the tour waits for the set-up instead (below). The second spot's text now says to pick one 3 m from the first.
- **Finding a saved marker B:** a ring on the ground around the A just tapped, as far out as B was saved, and the card says how far that is (`GuideAssembler`, `marker_b_ring`). The same for a second corner.
- **No Try again or Use anyway.** RESIDUAL_CHECK is gone from `AlignmentFlow`. Taps up to `RESIDUAL_RETRY_M = 1.0` off the saved markers (or non-adjacent corners) are used, with a notice and the dock's banner; farther off, the steps start again at the first marker with a notice saying why (`markers_off`, `markers_retry`, `corners_off`, `corners_retry`; `align_residual_high action=used|retry`). The side offer for adjacent corners stays.
- **The item picker.** A tap that selects an item, or lands on the ground within 0.40 m of items, opens a small panel beside the spot listing the items within 0.75 m of it, nearest first, the smallest first among those the spot is inside, and the hit item always (`ItemPick`, `PickConfig`, `ItemPickerPanel`, `ItemPickerPlacer`). Each row selects its item, and has **Move** (it moves to the next tap on the ground, with a "Now tap the ground where it goes." notice) and **Remove** (one undo step; the rest stay listed). It closes on another tap, a drag, a tool, the quick menu or Hide plan.
- **Hide plan.** An eye on the top bar, or the left stick pressed in, turns PlanRoot (items, overlays, labels, shadows, the bounds outline) and the placing grid off and back on, with their colliders, rebuilding nothing. While hidden, taps on the plan and controller edits do nothing but show "Plan hidden…"; the set-up's taps on the real ground still count, and the ground check's grid stays (`plan_hidden on`).
- **The grid keeps to the garden's bounds** (`GardenBoundsRule`, `OverlayMeshBuilder.clippedGrid`): the boundary when there is one; otherwise the square the markers span, along A→B, as long as they're apart and as deep, with A and B in the middle of two opposite sides, outlined in cyan dashes (`garden_bounds source=markers`). The placing grid is built once for the bounds, on the same snap lines, instead of a 4 m patch rebuilt around the user every metre. With no boundary and no markers it's the old grid.
- **Sizes** (content pass below): tomato plant ×0.75 (0.56 × 0.41 × 0.83 m), chicken coop, garden shed and small greenhouse ×1.5 (2.55 × 2.85 × 2.18, 2.63 × 3.08 × 2.70 and 2.85 × 3.75 × 2.60 m), in `catalog.json` and the GLB scale in `design/models/sources.json`, rebuilt with `gen_models.py --only` (self-test 21 models, 0 problems). The rabbit hutch was left alone: its model includes a rabbit, which would grow too. Items already placed take the new sizes, so they may now overlap.
  - **A trap found on the way:** every shipped atlas is 1024 px, but `sources.json` says `textureSize: 2048` for every item, and the GLBs' images are 2048 px, so a rebuild makes 2048 px atlases (4× the texture memory, and the APK 5.6 MB larger for these four alone). These four now say 1024, which rebuilds them as shipped. Their atlases also came out re-encoded (same layout, JPEG differences of at most 44 levels, files about 50% larger), so the shipped `.tex.jpg` files were kept byte for byte; only the meshes, `meta.json` and the thumbnails changed. The other 17 still say 2048: a full `gen_models.py` run, or the catalog editor's Publish, would double their atlases.
- The tours, the Controls guide and the controller shortcuts card mention Bring here, Hide plan, the stick presses and the picker.
- DBG `dock_call`, `hide_plan [on|off]`, `pick "<select|move|remove> n"` and `pick close`, `step_card`; `residual` is gone. `dump_state` adds `dock_follows`, `plan_hidden`, `picker`, `step_card`.
- **Tests:** `AlignmentFlowTest`, `AlignmentFlowStartTest` and `CornerMatchTest` rewritten for the residual (used with a notice, retried past 1 m, Cancel still returns); `DockFollowTest` 5 new (no follow, a far pinned dock stays, Bring here glides once and stays, jumps with Reduce motion, leaves a drag alone); `ControllerMapTest` 3 new; `GardenBoundsTest` 4; `GridSegmentsTest` 6; `ItemPickTest` 4; `StepCardFollowTest` 6; `SetupStepsTest` 5.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug`, copied to `apk/gaia-garden_feedback-20261127-debug.apk` (git-ignored) |
| Unit tests | 776 `:core`, 0 failed. 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Lint | `lintDebug`: no new warnings (two strings the residual check used were removed) |
| Models | `gen_models.py --only tomato,coop,shed,greenhouse` at their shipped 1024 px: heights within 0.01 m of the catalog, the shipped atlases kept, `--self-test` 21 models, 0 problems; the "normal map is ignored" warnings are the ones noted in the earlier content passes |
| Catalog | `check_catalog.py` accepts it through the content pass below |
| Design check | Not run: the skill's script isn't on this Windows machine |
| Emulator | Not used, at the human's request |
| Headset | Installed with `install -r`, keeping the tester's data (MD5 `30809d98…` matches), and launched with no crash or ANR: the window opened and the 3D preview built the tester's 7-item plan (`docs/evidence/garden-feedback/01_headset_launch.txt`). Nobody has opened the garden on this build yet, so none of the changes has run on a real hand or controller |

#### Human device checklist (PICO B3110)
- [ ] Go to garden, then walk 5 m away and turn around: the dock stays where it was.
- [ ] Press Bring the dock here (top bar), press the right stick in, and hold a pinch on empty ground for about a second: each time the dock glides to your front-left and stays.
- [ ] Settings → "Dock follows me" on: it follows as before, with Pin dock back on the top bar.
- [ ] A first visit: after the tour's set-up card, the step card stands in front of you, a little above eye level, with the numbered steps; turn away for 2 s and it comes back in front. "Show the steps here" on the dock brings it too.
- [ ] The step card never covers the ground you tap, close or 12 m away.
- [ ] Returning: tap marker A, and a ring around it shows how far B is.
- [ ] Tap B about 0.5 m off: the plan aligns with a notice. Tap B 2 m off: back to marker A with a notice, and no buttons to choose.
- [ ] Tap an item: the picker opens beside it with its row. Tap where two items overlap: both are listed; select, Move and Remove each work, and Undo brings a removed one back.
- [ ] Tap the ground right next to a lettuce: the picker lists it.
- [ ] Hide plan (eye, or the left stick pressed in): everything Gaia drew goes, the dock stays; a tap shows "Plan hidden…"; show it again and it's back exactly where it was.
- [ ] Place an item: the grid stays inside the cyan dashed square between the markers (or inside the boundary) and doesn't move as you walk.
- [ ] Tomato plants look smaller, and the coop, shed and greenhouse larger, next to you.

### 2026-11-28: the set-up card stays, and a brighter Remove
The human, after the headset: on entering the garden for the first time, "Set up your site" showed, then disappeared for a moment, and a popup appeared on the dock ("My homestead"); and the item picker's Delete should be a brighter red. Not a PRD phase; PRD v1.2.13 records it.

#### Done
- **The garden tour waits for the set-up.** It started by itself 0.9 s after the dock appeared, and the step card hid while the tour was before its set-up card, so the card vanished and the tour's first card came up on the dock. Now the tour starts by itself only once the plan can be edited (`TourSession.autoStart` waits for `NOT_ALIGNED` to clear), and the step card shows for the whole set-up (`Tours.stepCardAllowed` and its test are gone). The tour's set-up card no longer applies on that first run, since the plan is aligned by then. Started by hand, the tour runs as before.
- **Remove in the item picker** is solid red (`#e2543a`) with a white icon, like Clear all items (`GaiaButtons.dangerIconSolid`), instead of the dock's 18% tint. The dock's and the quick menu's Delete keep the tint.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 775 `:core`, 0 failed (the step card's tour test removed). 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Emulator | Not used, at the human's request |
| Headset | See the PR |

#### Human device checklist (PICO B3110)
- [ ] With the garden tour not yet seen (Settings → Help → "Garden tour on my next visit"), go to the garden: the step card stays in front of you through every step, with nothing popping up on the dock.
- [ ] Once the markers are set, the garden tour starts on the dock.
- [ ] Tap an item: the picker's Remove is a clearly red button.

### 2026-11-28: a garden menu to leave or close Gaia
The human: "When the user is in the garden, there should be an easier way to leave and close the app. Can you add a popup that is triggered somehow? It's just annoying having to use the left UI to Leave the garden and then closing the app." Not a PRD phase; PRD v1.2.14 records it.

#### Done
- **The garden menu.** Hold a pinch, or the controller's trigger, on empty ground for 1.2 s, anywhere in the garden, in any step or tool: a menu opens in front of you, 0.65 m ahead and a little below the eyes (`GardenMenuPlacement`, `GardenMenuConfig`, `GardenMenuPanel`, `GardenMenuPlacer`). 1.2 s is longer than any tap (0.7 s for a ray, 1 s for a hand), so it never takes a press that would have been a tap, set-up included (`GardenConfig.GROUND_MENU_MS`). A tap anywhere else, or Close, puts it away.
- **Its buttons:** Leave garden (as on the dock), **Close Gaia**, Bring the dock here, and Hide plan (Show plan while hidden).
- **Close Gaia** leaves the garden as Leave garden does, with the plan saved, then closes the Garden volume and PlannerWindow with `closeWindowContainer(id, tag)` (6.1.9 API reference; the Context form the Garden volume already used), so the headset is back at its home (`GardenHost.closeApp`, `stage_closed reason=close_app`, `app_closed volume planner`). PlannerWindow comes back for a moment first, since the Stage closes the documented way, restoring it; the exit reminder isn't shown then.
- A long pinch on empty ground opened the dock since 2026-11-27; it opens the menu now, which has Bring the dock here. The right stick pressed in still brings the dock.
- The garden tour's Leave garden card, the dock card and the Controls guide mention the menu.
- DBG `garden_menu [open]` and `garden_menu leave|close_app|bring_dock|hide_plan|close`; `dump_state` adds `garden_menu`.
- **Tests:** `GardenMenuTest` 3 (where it opens, facing the head; the hold is longer than any tap).

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 778 `:core`, 0 failed (3 new). 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Emulator | Not used, at the human's request |
| Headset | Not installed (the human asked only for the push) |

#### Human device checklist (PICO B3110)
- [ ] In the garden, hold a pinch on empty ground for a second: the menu opens in front of you. Do the same with the controller's trigger.
- [ ] A quick pinch or trigger on the ground still does what it did (sets a marker, places an item, deselects).
- [ ] Leave garden: back to the planner window, as from the dock.
- [ ] Close Gaia: the garden closes, the planner window flashes up and closes, and you're back in the headset's home. Open Gaia again: your plan and its latest change are there.
- [ ] Bring the dock here and Hide plan work from the menu; a tap elsewhere closes it.

### 2026-11-29: Fence this edge lays panels
Found by reading the code while preparing the submission form, not on the headset: "Fence this edge" lined a boundary with gates while its button counted panels. Not a PRD phase; PRD v1.2.15 records it.

#### Done
- **Cause.** The 2026-11-18 content pass made `fence` the Fence Gate (1.25 m) and has the panel as `fencepanel` (1.85 m), but `FenceConfig.TYPE_ID` was still `fence`. `PlanReducer` laid gates, and `BoundaryPanel`'s button counted and priced gates as panels.
- **The edge lays `fencepanel`** (`FenceConfig.TYPE_ID`): a 10 m edge takes 6 panels, not 8 gates.
- **`fencepanel` is kind FENCE**, not STRUCTURE. Only two rules depend on FENCE: FENCE–FENCE pairs never warn (`PlacementRules`), and duplicates go end to end, unsnapped (`Duplicator`). As a STRUCTURE, every panel of a fenced edge would have warned about its neighbor. Nothing else in the app reads FENCE or the `fence` id: clearances, the 3D preview, the mini-map, the 2D map and the shopping list use the item's own footprint, price and links, and the Item pane says STRUCTURE for both.
- **Prices and links** (content pass below, the human's choice): the panel is $600 MXN, $33 and £24, §6.3's price for the panel, where 0 left it out of every estimate. The gate keeps the same price. The fence panel search terms move from the gate to the panel ("valla" is gone), and the gate searches "Garden gates" / "puerta de jardín".
- **Saved plans** keep their `fence` items as gates. A gate that "Fence this edge" laid can't be told from one somebody placed, so nothing is converted: delete them, then fence the edge again. A gate among panels doesn't warn. DBG `fixture_plan mockup` still has its 12 `fence` items, so it shows gates where the mockups show panels.
- **The catalog editor** guards `fencepanel` now (`catalog_io.FENCE_ID`): it can't be deleted or change kind. The gate can, so docs/maintenance.md says to keep it FENCE.
- **The planner tour's Plans card** no longer says "or import a plan" (the human's choice): Import is hidden while `PICKER_AVAILABLE` is false. If it comes back, so does that text (`tour_w_plans_body`).
- **Tests:** `ShippedFenceTest` 6 (with the shipped catalog: panels and not gates, inside the boundary, no warnings around a whole fenced boundary, a saved gate stays, a duplicate goes end to end), `FenceEdgeTest` 1 (a catalog without the panel fences nothing), `CatalogCodecTest` 1 (every shipped item has a price in every region). `TestFixtures.fencingCatalog` is §6.3's frozen catalog with its panel under the id the edge uses, so FR-19's numbers hold; the frozen file is unchanged. Undoing either the id or the kind fails them.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug` |
| Unit tests | 786 `:core`, 0 failed (8 new). 24 app, the same 3 `FilePlanStoreTest` failures (Windows paths) |
| Tools' tests | 74 run, the same 10 failures as on the commit before (b22f408), none new; not looked into here, several expect the procedural models that imported ones replaced |
| Catalog | `check_catalog.py` accepts the LF file through the content pass below; the editor's checks find no problems; $600 MXN gives $33 and £24 by D-19 |
| Design check | Not run: `verify-design-style.sh` isn't on this Windows machine. No UI code changed, only one string |
| Emulator | Not used, at the human's request |
| Headset | Not installed |

#### Human device checklist (PICO B3110)
- [ ] With a boundary, pick a side in the Boundary panel: the button reads "Fence this edge (n panels · Est. …)" with a cost that isn't 0: n × $600 MXN, $33 or £24.
- [ ] Press it: picket panels, not gates, line the side just inside the boundary, as many as the button said, with no gaps. One Undo takes them all away.
- [ ] Look along the fence: the panels overlap evenly, and where posts and pickets cross nothing flickers.
- [ ] Fence the next side too: the corner looks right, and no overlap warning shows on the dock or in the planner.
- [ ] Duplicate a panel: the copy lands end to end. Place a gate among the panels: no warning.
- [ ] Planner window: the Summary and the shopping list show Fence Panel with its count and cost, and the 3D preview and mini-map show the fence. A plan past 250,000 triangles shows its later items as boxes in the preview, as before: a panel is 8,000 (the gate is 10,000), so 31 panels alone fill it.
- [ ] Open the buy links of Fence Panel and Fence Gate in each region: panels for one, garden gates for the other.
- [ ] Open a plan fenced before this build: its gates are still gates.
- [ ] Settings → Help → the window tour: the Plans card ends at "to share."

### 2026-11-29: Spanish and Chinese
The human: "Please add support for Chinese and Spanish for this app." Not a PRD phase; PRD v1.2.16 records it (D-34, OQ-10).

#### Done
- **Three languages:** English, Spanish as spoken in Mexico (`values-es`, which serves every Spanish locale) and Simplified Chinese (`values-zh`; Traditional Chinese locales get English). All 497 translatable strings and plurals, tours and guides included, with the same placeholders.
- **The app follows the system's language.** Settings opens with **Language**: System, English, Español, 简体中文. It's Android's per-app language (`LocaleManager`, `SystemLanguageStore`, `LanguageSession`), so the system keeps it and its own per-app setting shows the same choice. No permission, no dependency. The pane hides the row where the platform has no `LocaleManager`.
- **A change relaunches the windows' activities.** PlannerWindow already told a relaunch from a close; the Garden volume does now too, or a language change would have turned its switch off. In the garden the choice is refused (`intent_ignored reason=garden_open`).
- **The catalog** shows in the app's language: `text_es.json` and `text_zh.json` hold every item's name, note, description and buy-link labels, put over `catalog.json` by `CatalogText`. `catalog.json` is untouched: its link labels are also the US and UK Amazon searches, so `CatalogLink.shown` is the label and the searches stay.
- **Pins and markers** are named in the app's language when they're made, and keep that name (it's plan data), as plans and snapshots do.
- **Dates** (`Dates`) follow the language of the words around them: "Oct 24, 09:12", "24 oct, 09:12", "10月24日 09:12". They were fixed to US English in three places. Lengths, areas and prices keep their formats. North's letter is 北 in Chinese, on the compass, the mini-map and the plan sheet.
- **Region and units** default from the device's country (`LocaleManager.systemLocales`), since an app language of plain "es" has no country.
- **`localeFilters`** keeps only the app's languages in the APK, so a library's French doesn't win over the app's Spanish on a headset set to French, then Spanish.
- `check_catalog.py` prints a NOTE for an item with missing words, and for words of an item that's gone. docs/maintenance.md says what a new string or item needs.
- DBG `language system|en|es|zh`.
- **Version 1.2.1, code 2** (`versionName` and `versionCode`, at the human's request). Every build until now had code 1, and the store wants each upload's code higher than the last.
- **Text widths.** Before the emulator run, 171 places with a fixed width (buttons, the rail, chips, tiles, cards, labels) were measured against the room they have: the SDK's own button padding (16 dp) and type sizes, with Arial and Microsoft YaHei standing in for PICO's font. Two Spanish strings and one item name were shortened; nothing is left over its room. The emulator then showed the same.
- **Tests:** `StringTablesTest` 5 (same keys and placeholders, plural forms, the tables match the language lists), `CatalogTextTest` 5 (the words, what's missing stays English, the Amazon searches don't change, every shipped item has words in every language), `AppLanguageTest` 3, `EditorReducerTest` 1 (a pin's name), `test_check_catalog.py` 1.

#### Verification
| Check | Result |
| --- | --- |
| Builds | `assembleDebug`. The APK has `es`, `es-r419` (libraries') and `zh`, both text files and `localeConfig`, and still no permissions |
| Lint | `lintDebug`: 0 errors, and no missing or extra translation or plural |
| Unit tests | 795 `:core`, 0 failed (9 new). 29 app, the same 3 `FilePlanStoreTest` failures (Windows paths; 5 new) |
| Tools' tests | 75 run, the same 10 failures as before, none new |
| Design check | Not run: `verify-design-style.sh` isn't on this Windows machine. No new color, size or border |
| Emulator | Run at the human's request: switching, the relaunch, a cold start, the Garden volume, locale lists, every window pane, the window tour, the dock, the set-up card, the pop-ups, the 3D labels and the plan sheet, in both languages. 0 crashes or ANRs. Three wording and fit problems found and fixed. docs/evidence/languages/00_emulator.md says what wasn't covered |
| Headset | Not installed |
| Wording | Written by Claude. No native speaker has read the Spanish or the Chinese, the About text (PRIV-05) included |

#### Human device checklist (PICO B3110)
- [ ] Settings → Language → Español: the window comes back in Spanish with Settings still open, the plan unchanged. Then 简体中文, English, and System. Logs: `settings_changed key=language`, `language_shown`, `catalog_text`.
- [ ] Close and reopen Gaia: it opens in the language you chose. Set System and change the headset's own language to Spanish, then Chinese: Gaia follows.
- [ ] With "Garden in its own volume" on, change the language: the volume and the window both come back, and the switch is still on.
- [ ] Read each pane in Spanish and in Chinese: nothing is cut off, and no English is left except Gaia, Amazon's names and the plan's own names.
- [ ] The Add and Shopping panes: item names in the language. Open a buy link in each language: the search is the same as in English for that store.
- [ ] In the garden, in Spanish: the rail, the Item panel's buttons, the step card's progress row, the chips for markers and pins, notices and the 3D labels all fit. Again in Chinese: no empty boxes in the labels or on the mini-map.
- [ ] Place a pin in Spanish: it's called "Llave de agua". Switch to English: it keeps that name.
- [ ] Take both tours in each language: the cards scroll where they need to, and every button fits.
- [ ] Export a plan sheet in Chinese: the characters draw, the date reads 2026年…, and north is 北.
- [ ] Settings → About reads "Gaia 1.2.1".
- [ ] A Spanish and a Chinese speaker read it through, the About text most of all.

## Content passes
Catalog content passes, written by the catalog editor. `tools/check_catalog.py` accepts a `catalog.json` whose SHA-256 one of these lines records (docs/maintenance.md).
- **Content pass 2026-11-08:** `catalog.json` SHA-256 `fadbe53017080aacd1febb8c48cb6a5d68fa1a8e030e5272846daea9f39ea9b9`. Added improved 3D assets using the pipeline: ChatGPT -> 2D Tripo -> 3D Blender -> Polish de textura y 3D *Verificar qué está generando los warning logs respecto a los mapas de normales. 40 differences from §6.3: ids or order differ: PRD ['tomato', 'lettuce', 'grape', 'corn', 'pumpkin', 'herbspiral', 'fruittree', 'berry', 'compost', 'coop', 'bed', 'greenhouse', 'shed', 'barrel', 'beehive', 'fence', 'tank', 'solar', 'path', 'hutch'] vs catalog ['tomato', 'lettuce', 'grape', 'corn', 'pumpkin', 'herbspiral', 'fruittree', 'berry', 'compost', 'coop', 'bed', 'greenhouse', 'shed', 'barrel', 'beehive', 'fencepanel', 'fence', 'tank', 'solar', 'path', 'hutch']; tomato.footprintW: PRD 0.6, catalog 0.75; tomato.footprintD: PRD 0.6, catalog 0.55; lettuce.footprintW: PRD 0.3, catalog 0.25; lettuce.footprintD: PRD 0.3, catalog 0.25; lettuce.modelScale: PRD 0.45, catalog 1.0; grape.footprintW: PRD 1.8, catalog 1.65; grape.footprintD: PRD 1.0, catalog 1.2; corn.footprintD: PRD 1.0, catalog 0.6; pumpkin.footprintW: PRD 1.5, catalog 1.1; pumpkin.footprintD: PRD 1.5, catalog 0.9; herbspiral.footprintW: PRD 1.5, catalog 1.05; herbspiral.footprintD: PRD 1.5, catalog 1.0; fruittree.footprintW: PRD 3.0, catalog 3.15; fruittree.footprintD: PRD 3.0, catalog 2.45; berry.footprintW: PRD 1.0, catalog 1.2; berry.footprintD: PRD 1.0, catalog 1.05; compost.footprintW: PRD 0.9, catalog 0.95; compost.footprintD: PRD 0.9, catalog 0.95; coop.footprintW: PRD 1.3, catalog 1.7; coop.footprintD: PRD 1.6, catalog 1.9; greenhouse.footprintW: PRD 1.7, catalog 1.9; greenhouse.footprintD: PRD 2.0, catalog 2.5; greenhouse.heightM: PRD 1.7, catalog 1.73; shed.footprintW: PRD 1.8, catalog 1.75; shed.footprintD: PRD 1.6, catalog 2.05; barrel.footprintW: PRD 0.9, catalog 0.65; barrel.footprintD: PRD 1.0, catalog 0.75; beehive.footprintW: PRD 0.75, catalog 0.8; beehive.footprintD: PRD 0.9, catalog 1.0; fence.footprintW: PRD 1.9, catalog 1.25; fence.footprintD: PRD 0.2, catalog 0.25; tank.footprintW: PRD 1.2, catalog 1.15; tank.footprintD: PRD 1.2, catalog 1.35; solar.footprintW: PRD 2.0, catalog 1.45; solar.footprintD: PRD 1.2, catalog 1.1; path.footprintW: PRD 1.0, catalog 0.35; path.footprintD: PRD 0.6, catalog 0.8; hutch.footprintW: PRD 1.2, catalog 1.4; hutch.footprintD: PRD 0.7, catalog 1.2. imported models: tomato, lettuce, grape, corn, pumpkin, herbspiral, fruittree, berry, compost, coop, bed, greenhouse, shed, barrel, beehive, fencepanel, fence, tank, solar, path, hutch.
- **Content pass 2026-11-18:** `catalog.json` SHA-256 `4e244ad6a8b64d32ea579c07767de363e4d014a2b1dfae3dd30a6ec1ceb2c943`. Optimized most of the GLBs with a decreased poly count. Made minor changes to the mesh and texturing to enhance the visual quality. 64 differences from §6.3: ids or order differ: PRD ['tomato', 'lettuce', 'grape', 'corn', 'pumpkin', 'herbspiral', 'fruittree', 'berry', 'compost', 'coop', 'bed', 'greenhouse', 'shed', 'barrel', 'beehive', 'fence', 'tank', 'solar', 'path', 'hutch'] vs catalog ['tomato', 'lettuce', 'grape', 'corn', 'pumpkin', 'herbspiral', 'fruittree', 'berry', 'compost', 'coop', 'bed', 'greenhouse', 'shed', 'barrel', 'beehive', 'fencepanel', 'fence', 'tank', 'solar', 'path', 'hutch']; tomato.name: PRD 'Tomato plant', catalog 'Tomato Plant'; tomato.footprintW: PRD 0.6, catalog 0.75; tomato.footprintD: PRD 0.6, catalog 0.55; lettuce.footprintW: PRD 0.3, catalog 0.25; lettuce.footprintD: PRD 0.3, catalog 0.25; lettuce.modelScale: PRD 0.45, catalog 1.0; grape.name: PRD 'Grape vine', catalog 'Grape Vine'; grape.footprintW: PRD 1.8, catalog 1.65; grape.footprintD: PRD 1.0, catalog 1.15; corn.name: PRD 'Corn stalks', catalog 'Corn Stalks'; corn.footprintD: PRD 1.0, catalog 0.6; pumpkin.name: PRD 'Pumpkin patch', catalog 'Pumpkin Patch'; pumpkin.footprintW: PRD 1.5, catalog 1.1; pumpkin.footprintD: PRD 1.5, catalog 0.9; herbspiral.name: PRD 'Herb spiral', catalog 'Herb Spiral'; herbspiral.footprintW: PRD 1.5, catalog 1.05; herbspiral.footprintD: PRD 1.5, catalog 1.0; herbspiral.heightM: PRD 0.55, catalog 0.54; fruittree.name: PRD 'Fruit tree (dwarf)', catalog 'Fruit Tree'; fruittree.footprintW: PRD 3.0, catalog 3.15; fruittree.footprintD: PRD 3.0, catalog 2.45; fruittree.desc: PRD 'A dwarf apple, peach or citrus tree — fruit within reach and summer shade.', catalog 'A dwarf apple, peach or citrus tree: fruit within reach and summer shade.'; berry.name: PRD 'Berry bushes', catalog 'Berry Bushes'; berry.footprintW: PRD 1.0, catalog 1.2; berry.footprintD: PRD 1.0, catalog 1.05; compost.name: PRD 'Compost box', catalog 'Compost Box'; compost.footprintW: PRD 0.9, catalog 0.95; compost.footprintD: PRD 0.9, catalog 0.95; coop.name: PRD 'Chicken coop', catalog 'Chicken Coop'; coop.footprintW: PRD 1.3, catalog 1.7; coop.footprintD: PRD 1.6, catalog 1.9; bed.name: PRD 'Raised garden bed', catalog 'Raised Garden Bed'; bed.footprintW: PRD 1.9, catalog 2.05; bed.footprintD: PRD 1.1, catalog 1.05; greenhouse.name: PRD 'Small greenhouse', catalog 'Small Greenhouse'; greenhouse.footprintW: PRD 1.7, catalog 1.9; greenhouse.footprintD: PRD 2.0, catalog 2.5; greenhouse.heightM: PRD 1.7, catalog 1.73; shed.name: PRD 'Garden shed', catalog 'Garden Shed'; shed.footprintW: PRD 1.8, catalog 1.75; shed.footprintD: PRD 1.6, catalog 2.05; barrel.name: PRD 'Rain barrel', catalog 'Rain Barrel'; barrel.footprintW: PRD 0.9, catalog 0.65; barrel.footprintD: PRD 1.0, catalog 0.75; beehive.footprintW: PRD 0.75, catalog 0.8; beehive.footprintD: PRD 0.9, catalog 1.0; fence.name: PRD 'Fence panel / gate', catalog 'Fence Gate'; fence.note: PRD 'Keeps critters out', catalog 'Access point'; fence.footprintW: PRD 1.9, catalog 1.25; fence.swatch: PRD '#8c6338', catalog '#cf7617'; tank.name: PRD 'Water tank (1,100 L)', catalog 'Water Tank (1,100 L)'; tank.footprintW: PRD 1.2, catalog 1.15; tank.footprintD: PRD 1.2, catalog 1.35; solar.name: PRD 'Solar panel', catalog 'Solar Panel'; solar.footprintW: PRD 2.0, catalog 1.45; solar.footprintD: PRD 1.2, catalog 1.1; path.name: PRD 'Path stones', catalog 'Path Stones'; path.footprintW: PRD 1.0, catalog 0.35; path.footprintD: PRD 0.6, catalog 0.8; hutch.name: PRD 'Rabbit hutch', catalog 'Rabbit Hutch'; hutch.footprintW: PRD 1.2, catalog 1.4; hutch.footprintD: PRD 0.7, catalog 1.2; hutch.desc: PRD 'A raised hutch for a pair of rabbits — and manure for the compost.', catalog 'A raised hutch for a pair of rabbits, and manure for the compost.'. imported models: tomato, lettuce, grape, corn, pumpkin, herbspiral, fruittree, berry, compost, coop, bed, greenhouse, shed, barrel, beehive, fencepanel, fence, tank, solar, path, hutch.
- **Content pass 2026-11-27:** `catalog.json` SHA-256 `59d0ea777a33f21a4ff25a3b2e48b32259190ba763a82275e7c0151d9687c6e4`. Headset feedback: the tomato plant 25% smaller (0.56 × 0.41 × 0.83 m), and the chicken coop, garden shed and small greenhouse 50% larger (2.55 × 2.85 × 2.18, 2.63 × 3.08 × 2.70 and 2.85 × 3.75 × 2.60 m), their GLB scales in `design/models/sources.json` to match. Otherwise as the 2026-11-18 pass; `tools/check_catalog.py` lists the differences from §6.3.
- **Content pass 2026-11-29:** `catalog.json` SHA-256 `ec71e0474f419d1d6aba908c39da407f2c1b5afe8f4f206f947fa9003ee1279b`. Fence Panel (`fencepanel`): kind FENCE (was STRUCTURE), $600 MXN, $33 and £24 (was 0), and the search terms "Fence panels" / "panel de cerca de madera" and "Garden fencing" / "cerca de jardín", which the gate had (was "fence" / "valla"). Fence Gate (`fence`): "Garden gates" / "puerta de jardín". Otherwise as the 2026-11-27 pass; `tools/check_catalog.py` lists the differences from §6.3. The SHA-256 is of the file as git stores it (LF); a Windows checkout with CRLF has another.
