# Gaia — Progress

PRD: docs/PRD.md (v1.2, saved unchanged on 2026-10-30; same SHA-256 as the supplied file, `8b41674a…f28c`). Evidence: docs/evidence/phase-N/. UI references: docs/ui/ (see docs/ui/README.md).

| Phase | Status |
| --- | --- |
| 0 — Environment & scaffold | Done on the emulator (2026-10-30). The human device steps are still open |
| 1 — Spatial shell & mixed-reality probes | Not started |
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
- **Template leftovers stay until Phase 1 (§5.2).** The `SpatialApplication` name, the window id `YourPlanarWindowContainer`, the 1080x640 size, `HomePage` and `box.usdz`.
- **Nothing is pushed.** `origin` (UayBalam-Studios/pico-gaia-spatial) is empty.

#### Human device checklist (PICO Space Pro; open, can wait for hardware per R-12)
- [ ] Record the headset's PICO OS build and display refresh rate in CLAUDE.md.
- [ ] Record whether controllers are available for testing.
- [ ] Record how the headset is powered and carried while you walk (battery, cable, compute pack).
- [ ] Install the debug APK with `pico-cli app install app/build/outputs/apk/debug/app-debug.apk --replace`, launch it with `pico-cli app launch com.uaybalam.gaia --activity .platform.LaunchActivity`, and check that the template window appears.

#### Next
In a session that has the PICO MCP tools, say "Continue with the next phase in docs/PRD.md" to run Phase 1.
