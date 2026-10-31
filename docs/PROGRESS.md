# Gaia — Progress

PRD: docs/PRD.md (v1.2, saved unchanged on 2026-10-30; same SHA-256 as the supplied file, `8b41674a…f28c`). Evidence: docs/evidence/phase-N/. UI references: docs/ui/ (see docs/ui/README.md).

| Phase | Status |
| --- | --- |
| 0 — Environment & scaffold | Done on the emulator (2026-10-30). The human device steps are still open |
| 1 — Spatial shell & mixed-reality probes | Done on the emulator (2026-10-31). The human device steps, the perf gate and the stop rule are still open |
| 2 — Core vertical slice: life-size items in your garden | Not started |
| 3 — Saved plans & site alignment | Not started |
| 4 — Map the property in place | Not started |
| 5 — Life-size models, sun & shadows | Not started |
| 6 — Indoor companion: 3D preview, shopping, snapshots, export & import | Not started |
| 7 — Polish, performance, comfort, outdoor safety & accessibility | Not started |
| 8 — Store readiness | Not started |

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
Steps marked [outdoor] need the yard, in shade; the rest work in a clear room. Phase 0's device items above are open too.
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
