# Gaia UI references

docs/PRD.md §6.6 is the index: it lists every file here, what it shows, the requirements it supports and the phases that use it. Open the matching image before building or changing a window state, pane, dock panel, garden overlay or model. Where the pixels and the PRD's numbers disagree, the numbers win (D-50).

## Where each set came from
Saved on 2026-10-30.

| Path | What it is | Source |
| --- | --- | --- |
| `01_web_planner_empty.png` … `04_web_planner_full_catalog.png` | Screenshots of the web planner | PRD bundle (`~/Documents/Claude/Projects/PicoSpatialSDK/Gaia/docs/ui/`) |
| `web-planner/farm.js` | The web planner's three.js source. A read-only reference; SHA-256 `26849de01dd09383b0c00b620b9efd8d53ee847e52ebfa1e93274577b1b3eca4` | PRD bundle |
| `mockups/01_garden_plan_life_size.jpg` … `mockups/20_planner_settings_pane.png` | The 20 exported boards, with the names §6.6 uses | PRD bundle, exported from the canvas below |
| `mockups/source/` | The canvas's 20 `.dc.html` pages and `canvas.json` | The canvas below |

## The mockups canvas
"Gaia Spatial Mockups": https://claude.ai/artifact/YEXHZAWX3ycCAHDXnwguGL, version `1793398229-f109`, published 2026-10-30 15:10. The exports were written the same minute, so they match this version by timestamp. They weren't compared pixel by pixel.

## How to use `mockups/source/`
The pages hold the exact sizes, colors and copy behind the exports. Use them when an image leaves a value unclear.
- `Dock.dc.html` holds every dock panel and `Planner.dc.html` every PlannerWindow state. The other pages mount one scene from them, except `Scene-Walking.dc.html`, which has no dock. `Dialog-Checklist.dc.html` draws the checklist itself, over the window.
- They're text only. Their `/_blob/…` images stay in the canvas and `./support.js` comes from the canvas's runtime, so they don't render on their own. The exports are the images to look at.
- They're drawn in Nunito Sans at 1 px = 1 dp; PicoTheme's font and roles replace it (D-50).

| Export | Page |
| --- | --- |
| `01_garden_plan_life_size.jpg` | `Main.dc.html` |
| `02_garden_site_markers.jpg` | `Scene-Markers.dc.html` |
| `03_garden_placing_bed.jpg` | `Scene-Placing.dc.html` |
| `04_garden_item_selected.jpg` | `Scene-Selected.dc.html` |
| `05_garden_walk_boundary.jpg` | `Scene-Boundary.dc.html` |
| `06_garden_fence_pins_tape.jpg` | `Scene-Fence.dc.html` |
| `07_garden_sun_shadows.jpg` | `Scene-Sun.dc.html` |
| `08_garden_walking_fade.jpg` | `Scene-Walking.dc.html` |
| `09_dock_item_panel.png` | `Dock.dc.html` |
| `10_dock_select.png` | `Dock-Select.dc.html` |
| `11_dock_site_break_reminder.png` | `Dock-Site.dc.html` |
| `12_dock_measure.png` | `Dock-Measure.dc.html` |
| `13_dock_pins.png` | `Dock-Pins.dc.html` |
| `14_planner_summary_3d_preview.png` | `Planner.dc.html` |
| `15_planner_back_from_garden.png` | `Window-Launch.dc.html` |
| `16_planner_outdoor_checklist.png` | `Dialog-Checklist.dc.html` |
| `17_planner_item_pane.png` | `Pane-Item.dc.html` |
| `18_planner_shopping_list.png` | `Pane-Shopping.dc.html` |
| `19_planner_plans_pane.png` | `Pane-Plans.dc.html` |
| `20_planner_settings_pane.png` | `Pane-Settings.dc.html` |
