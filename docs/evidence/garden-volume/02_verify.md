# Garden volume — verification on the emulator (2026-11-03, bundle 6.1.0)

After an emulator restart (the human's choice, to clear the probe's stale dialog), with the emulator window uncovered: 59–66/60 FPS.
Debug build, the user's plan kept; the §6.8 mockup plan was added for the pass (DBG `fixture_plan mockup`) and deleted after it, and the
user's plan was opened again. The events are in `02_verify_events.txt` and `03_ab_events.txt`.

## The pass: 40 checks, 0 failed
| Step | What was checked | Evidence |
| --- | --- | --- |
| Switch off | No `volume_opened`; today's 1280 × 800 window | `20_off_window.png` |
| Switch on (DBG `garden_volume on`, the call the Settings row makes) | `settings_changed key=garden_volume value=true`; `volume_placement side=left planner=true containers=1`; `volume_opened ms=723`; `preview_built ms=2060 tris=13000 models=33 ph=0` in the volume; `volume_viewpoint side=front yaw=0.00`; PlannerWindow resized | `21b_on_settings_pane.png` |
| Switch off | `volume_closed reason=setting`; the window wide again | `22_off_wide_again.png` |
| On again, the volume in front of the window (DBG `volume_side system`, so the fixed camera sees it) | `volume_opened`; the slab with a lawn top and soil sides, the plot, fence, items and labels, and the toolbar with the compass under its front edge | `23_volume_front.png` |
| Turn right, north, reset | `view_changed mode=volume azimuth=97.00`; `azimuth=180.04 viewer=0.00` (north ahead); `azimuth=52.00` | `24_volume_turned.png`, `25_volume_north.png` |
| The four sides (DBG `volume_viewpoint`) | `volume_viewpoint side=right yaw=90.00`, `back 180`, `left 270`, `front 0`; the toolbar moves to that side and the labels turn to it | `26_viewpoint_right.png`, `26_viewpoint_back.png` |
| A pinch on an item | `view_tap … target=item uid=i_m01 source=volume`; `item_selected uid=i_m01`; the window's Item pane; no `view_changed mode=preview` (no zoom focus) | `27_item_selected.png` |
| A drag on the selected item, then Undo | `item_moved uid=i_m01 x=9.33 z=8.37 how=drag`; `undo action=move_item`; `dump_state` shows it back at (9.30, 9.15) | — |
| A drag on empty ground | `view_changed mode=volume azimuth=22.00` (52 − 0.10 m × 300°/m) | — |
| A pinch on the ground | `item_deselected` | — |
| Placing | `item_armed type=bed`, then a pinch on the ground: `item_placed … type=bed x=20.09 z=13.11 … source=map`; its label on the slab, its Item pane in the window | `28_placed.png` |
| The garden | `stage_opened`; `volume_minimized ok=true`; `volume_restored ok=true` before the close; `stage_closed`; no `volume_closed` | `29_garden.png` |
| Relaunch with the switch on | `volume_opened` after the launch | — |
| The volume closed without Gaia asking (DBG `probe_volume close`, as its own close button would) | `volume_closed reason=user`; `settings_changed key=garden_volume value=false`; the window wide again with its 3D preview | `32_user_closed.png` |
| Cleanup | The user's plan open again; the mockup plan deleted | — |
| Errors | No crash line, no `am_anr` or `am_crash` | — |
| StrictMode (`log.tag.StrictMode D` for the pass) | 20 violations with a Gaia frame: all `DiskReadViolation` at `GaiaApp.onCreate(GaiaApp.kt:17)`, 10 per launch × 2 launches, the SDK's native library load in `launch(::mainApp)`. Nothing else | `02_verify_events.txt` |

## Found and fixed after the pass
- **The volume closed and reopened on every switch-on.** The events show `volume_opened`, then `volume_closed reason=planner` about 1.2 s later, then `volume_opened` again. Narrowing the window relaunches its Activity, a configuration change (`wm_relaunch_resume_activity`: onStop, onDestroy, onCreate). That disposes and rebuilds PlannerWindow's composition, which the host took as the window closing. PlannerWindow's `onGone` now ignores a dispose while its Activity `isChangingConfigurations()`. The rerun is below.
- **The narrow header's plot chip was cut at half the row** ("51 ft 4 in × 7…"): it shared the leftover width with the spacer. It now takes all of it and ends in "…" only past that (`35_narrow_header_chip.png`: "51 ft 4 in × 71 ft 2 in · 3,655 ft² · Wal…" in imperial; the mockup's metric text fits).

## The rerun after the fix: 20 checks, 0 failed
Logs only, 64/60 FPS at the start (`04_open_once_events.txt`).

| Step | Result |
| --- | --- |
| On | `volume_opened ms=518`, once; nothing closed it, while PlannerWindow relaunched for the resize |
| Off | `volume_closed reason=setting`; it stays closed |
| On again | `volume_opened ms=1016`, once |
| The garden | `volume_minimized ok=true`, `volume_restored ok=true`, no `volume_closed` |
| Relaunch with the switch on | `volume_opened ms=918`, once |
| The user's close | `volume_closed reason=user`, the switch off, and it stays closed |
| Errors | No crash line, no `am_anr` or `am_crash` |

## Switch off, A/B against main
main's build (1a4a78e) then this branch's, the same plan and Settings, at 59–62/60: **0 of 4,661,280 pixels differ**
(`33_ab_main_off.png`, `34_ab_branch_off.png`). The same EVT lines: `view_changed mode=preview azimuth=142.00 elevation=33.00
zoom=0 tx=3.50 tz=-2.63` and `preview_built … tris=5760 models=5 ph=0` in both (16 and 96 ms).
