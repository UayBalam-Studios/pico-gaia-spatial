# Garden volume — the container probe (2026-11-03, emulator bundle 6.1.0)

The Garden volume's probe (`app/src/debug/.../probes/VolumeProbe.kt`, DBG `probe_volume`) ran before any of the volume's
real content was built. The emulator ran at 2/60 FPS for most of it (its window was covered), 64/60 at the end. The events are
in `01_probe_events.txt`.

| Question | Answer on the emulator |
| --- | --- |
| Does it open from the app's context? | Yes. `openWindowContainer("garden_volume", "garden", null)` from LaunchActivity's context returns in 38–50 ms. The volume composes in its own `SpatialStubActivity`, a new task each time it opens. All of Gaia's containers share the main thread |
| Reuse | A second open with the same tag shows no second volume (`volume_shown` once) |
| Content space | The volume's SpatialView fills it: origin at the volume's center, x ±0.40, y ±0.25, z ±0.40 m for 0.80 × 0.50 × 0.80 m. View-local z 0 is the back face (−0.40) and z = the depth in px is the front face (+0.40). 1250 dp per meter inside the volume too; Compose measures 2000 × 1250 px (1000 × 625 dp) |
| Clipping | Yes. The knowledge base says a volume clips what crosses its bounds, at a rendering cost (`avoid-leaving-objects-partially-outside-volumetric-windowcontainer-bounds.md`). In `07_probe_top.png` the red cube across the right bound shows only a sliver and the blue cube past it doesn't show. So everything the volume shows stays inside it |
| Viewpoint | `front`, value 0, from the fixed camera. In 6.1.9 `ViewPoint` has only `value` (0–3); the knowledge base's sample reads an `orientation.degree` that the jar doesn't have |
| The garden | An open volume stays in the foreground when the Stage opens (`lifecycle container=garden_volume` doesn't change), so Gaia minimizes it. With the Stage open `minimizeWindowContainer("garden_volume", "garden")` returns true (the volume goes to the background) and `restoreWindowContainer` returns true (back to the foreground) |
| Resizing PlannerWindow | Changing `Modifier.windowConstraints` alone resizes it under ContentSize: 1280 → 640 → 1280 dp (`08_probe_narrow.png`, `09_probe_wide.png`), as the knowledge base's video FAQ says. Each change gives PlannerWindow a background and foreground (`lifecycle container=planner`), which flushes autosave |
| Placement | `ContainerProxy.id` is `planner`, and `containers` held 1. Left, the mockup's side, is outside the fixed camera's view (`01_probe_open.png`). Top shows above the window (`07_probe_top.png`); SYSTEM (`Placement.none()`) puts it in front of the window, and the window doesn't draw behind it (`11_probe_system.png`) |

**An ANR, from the probe itself.** At 15:23:42 Android reported "Input dispatching timed out … LaunchActivity … Waited 5000ms for
FocusEvent(hasFocus=false)". The main thread's stack was in `MeshResource.createWithMeshModel` from `ProbeShapes.mesh`: the
first version of the probe made its five meshes on Main, and at 2/60 each creation waits for a frame (Phase 4). Because the
containers share Main, that held up the planner's focus change as the volume opened. The probe now makes them off Main in
parallel, and the reruns logged no ANR. The volume's real content goes through `PreviewAssembler`, which already does.

The system's "Gaia isn't responding" dialog outlived the process: it ignores Back, Enter and `CLOSE_SYSTEM_DIALOGS`, so it shows
in the later probe shots. An emulator restart, at the human's choice, cleared it before the verification pass (`02_verify.md`).
