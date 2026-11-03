# Gaia — Store capture plan

The screenshots and the trailer for the PICO Store listing (PRD Phase 8 task 5, PRIV-05). They're made on the PICO Space Pro, in your own yard. Specs and slots are in `assets-checklist.md`.

## Ground rules
- **Where and when:**
  - In your own yard, in the shade, on an overcast day or near dusk (D-05). Direct sunlight can damage the headset's screens.
  - Clear trip hazards before walking with the headset on.
- **Framing (PRIV-05):** frame out neighbors, faces, house numbers, car plates and anything else that identifies the place or a person.
- **What the images show:**
  - only what the store build does. Today that's the 3D preview (`PREVIEW_MODE = SPATIAL_VIEW`) and markers pinched each visit;
  - no text, logo or watermark added over the images;
  - no other brand's name or art. Shot 2's buy row reads "Amazon US ↗": crop it out, or wait for PICO's answer (OQ-05).
- **Where the raw captures go:** keep them outside the repo, for example in `~/Gaia-store-captures/`. They show your yard, and the repo is on GitHub. Only the approved finals go to the console.
- **Size:** each final image must be at most 2 MB. Convert large PNGs to JPEG (JPEG is recommended).

## Setup on the headset
1. **Install a debug build.** DBG needs it. The debug build differs from the release only in its debug hooks.
   - The release's manifest changes (no experimental flag, no permissions, backup off) are in both builds.
   - The planner window has no debug-only UI.
2. **Hide the dock's debug button and set the listing's region and units:**
   - `DBG probes_tool off`;
   - `DBG region US` and `DBG units imperial`, for the English US listing. For a UK listing, use `region UK` and `units metric`.
   - `DBG show_labels on`.
   - Don't use `hmd fake` on the headset: the real head pose is the point.
3. **The plan:** open your real plan, with its walked boundary, fence panels along one edge, several beds, the greenhouse, the coop, trees and a pin or two. Its location must be set so the sun tool has a sun.
4. **Into the garden:** Go to garden, finish the checklist, and align with your two markers.

In every command below, `DBG <cmd> [arg]` means `pico-cli shell "am broadcast -a com.uaybalam.gaia.DEBUG -p com.uaybalam.gaia --es cmd <cmd> --es arg '<arg>'"`, as in CLAUDE.md.

## The shots
**The capture command** for each shot:

```bash
pico-cli capture screenshot --spatial --size 2560x1440 -o ~/Gaia-store-captures/<n>_<name>.png
```

2560 × 1440 is 16:9 and above the 1680 px minimum. Look at the framing named for each shot, hold still, then capture.

| # | Shot (PRD) | Slot | Stage it with | Frame |
| --- | --- | --- | --- | --- |
| 1 | A life-size raised bed being placed | Detail 1; Cover Art-01 (16:9) and Cover Art-02 (1:1) crops | `DBG dock_tool add`, then `DBG arm bed` (the log shows `mode_changed from=IDLE to=ARMED`) | Look at open ground 2–3 m ahead, so the bed's ghost sits next to the real fence or a real bed, with the dock at the lower left. Afterwards, pinch to place it or `DBG disarm` |
| 2 | The dock with the Item card and its buy row | Detail 2 | `DBG disarm`, then `DBG select <n>`, where n is a bed's 1-based number (`item_selected`) | The dock in the lower half and the selected bed behind it. The buy row is under BUY THIS ITEM: frame it so it can be cropped out (OQ-05) |
| 3 | A walked boundary with side lengths and fence panels | Detail 3 | `DBG deselect`, then `DBG dock_tool boundary`. If no edge has fence panels yet: `DBG fence_edge <i>` (1-based edge) | Look along a fenced edge, with the side-length labels and the corner flags in view |
| 4 | Sun shadows at 17:00 | Detail 4 | `DBG dock_tool sun`, `DBG sun_mode chosen`, `DBG sun_date 2026-06-21` (or a date that suits your yard), `DBG sun_time 17:00` and `DBG sun_shadows on`. The log shows `sun_updated mode=CHOSEN … minute=1020` | Tall items (the greenhouse, a tree, the coop) with their long shadows on the real ground, and the Sun panel's time in the dock |
| 5 | The mini-map | Detail 5 | `DBG dock_tool site` | The dock, with the mini-map and "You're … from marker A", and part of the plan behind it |
| 6 | PlannerWindow's 3D preview | Detail 6 | Leave the garden. The store build shows the 3D preview (`PREVIEW_MODE = SPATIAL_VIEW`); if `preview_mode` was overridden, `DBG preview_mode off` brings it back. Capture the 2D map instead only if `PREVIEW_MODE` goes back to `MAP_2D` | The whole planner window, straight on, indoors or in the shade |
| 7 | The shopping list | Detail 7 | `DBG pane shopping` | The planner window, with the list and its estimated total |

**Then:**
- **Check each file:** 16:9, at least 1680 px wide, and at most 2 MB after conversion.
- **Undo the setup:** `DBG probes_tool on`.

## The trailer (Video 1)
**Record it:**

```bash
pico-cli capture record -t 60 -o ~/Gaia-store-captures/trailer.mp4
```

Recordings run up to 60 s; PICO allows up to 3 videos.

**Suggested sequence, with real gestures and no DBG while recording:**
1. Walk up to the plan in the yard.
2. Place a raised bed with a pinch.
3. Pinch it to show its card.
4. Open the Sun tool and drag the time slider, so the shadows move.
5. Leave the garden.
6. Show the planner window's map and the shopping list.

**Check:** PICO wants MP4, 16:9 at 1080p or 1440p, at most 100 MB.
- `capture record` has no size option, and the headset's recording size is to be confirmed.
- If it isn't 16:9 at 1080p or 1440p, crop and scale it in a video editor.
- Its first frame, or a chosen one, is the poster.

## Dry run on the emulator (2026-11-02)
- **What ran:** each sequence above, with the mockup plan, region US and imperial units.
  - The shots are `docs/evidence/phase-8/03_capture_*.png`, and their events are in `03_capture.txt`.
  - The emulator's fixed camera can't frame the plan the way a person can, so these show the dock and window states, not store art.
- **Every step reached its event:**
  - `shopping_opened types=15`;
  - `align_done` and `plan_visible`;
  - `mode_changed from=IDLE to=ARMED`;
  - `item_selected uid=i_m01 type=bed`;
  - `sun_updated mode=CHOSEN az=289.3 el=17.0 minute=1020`;
  - `stage_closed`.
- **`probes_tool`:** `03_capture_probes_off.png` and `03_capture_probes_on.png` are taken with the fake head raised so the dock's whole rail shows. With `probes_tool off` the rail ends at Site; with it on, the Probes button sits below Site.
- **Shot 6** was taken with the 3D preview, which has been the default since 2026-11-03.
