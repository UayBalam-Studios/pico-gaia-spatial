# 02_preview.png beside mockup 14 (14_planner_summary_3d_preview.png)

The same plan (§6.8's mockup plan through DBG `fixture_plan mockup`), the default view (α 52, ε 33, zoom 0), the Summary pane. The 3D preview shows through its portal (`PREVIEW_CLIP = PORTAL`). 02_preview_unclipped.png and 02_preview_unclipped_nolimit.png show the same view without the portal, at `PREVIEW_DEPTH_M` 0.20 and with no depth limit.

## The same
- Header: the plan name button, the plot chip "15.65 × 21.70 m · 340 m² · Walked", Undo and Redo, the divider, then Add items, Shopping list, Plans and Settings, and "Go to garden".
- Main area: the toolbar's three groups (Zoom in, Zoom out | Turn left, Turn right | Reset view) at the top left, the compass at the top right with its arrow pointing down and to the left (−113°), and the hint at the bottom center.
- The diorama: the soil bed with wooden edging and tilled rows, the fence along the back, every item's model at scale, the markers "A · Gate" and "B · House corner", the pins "Water spigot" and "Tree", and the side lengths 15.65 m and 21.70 m.
- Summary: the compact Garden card ("Plan it where it grows", "Markers: Gate · House corner, 15.16 m apart", the last visit, a full-width "Go to garden"), "Your homestead" with "33 items", the BOUNDARY, MARKERS and PINS tiles, and the type rows with their counts and subtotals.
- Footer: "ESTIMATED COST $29,825 MXN" and "33 items".

## Different
- **The window's glass is light** on the emulator (PicoTheme's light scheme, in its bright simulated room); the mockup draws dark glass. The text follows the theme. Known since Phase 2; the headset decides.
- **The diorama is smaller.** It sits behind the window's surface and the fixed camera sees it in perspective, so it fills about three quarters of the width the fit gives it; the mockup is flat. Without the portal at 0.20 m (02_preview_unclipped.png) it's smaller still, as Phase 1's depth limit predicted.
- **No sky at the default view.** The lawn reaches past the main area's top edge, while the mockup shows a pale sky band above a horizon.
- **The last visit reads 08:40, not 09:40.** UI-03 shows it in the device's time zone, which differs from the one the mockup was drawn in.
- **The app mark** is Phase 1's `PH_` square with "G" until Phase 8's mark.
- **Labels are smaller** than the mockup's at this size, since the diorama is.
