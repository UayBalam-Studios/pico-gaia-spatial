# Gaia — PICO Store listing (draft)

A draft for the PICO Developer Console (PRD Phase 8, D-01, D-05, D-18, D-37). Gaia is free and uses no PICO platform services. Phase 8 prepares the listing and doesn't publish it.

**The copy describes the build that would ship today.** PICO requires listing text that matches the app (`developer.picoxr.com/document/distribute/app-information-review/`), and three headset probes still decide features:
- The planner window shows a **3D preview** of the plan (`PREVIEW_MODE = SPATIAL_VIEW`), by the human's choice on 2026-11-03, ahead of the headset's preview probe. If the headset shows pinches don't reach it, `PREVIEW_MODE` goes back to `MAP_2D`; then use the map wording below instead.
- The two site markers are **pinched on each visit**. "Saved as world anchors" belongs in the copy only after the headset's anchor probe sets `ANCHORS_AVAILABLE`.
- **Importing boundary or plan files stays hidden** (`PICKER_AVAILABLE` false), so the copy doesn't mention it.

## Name and short description
- **Name:** Gaia (4 of PICO's 30 characters).
  - The name must be unique on the store, and "Gaia GPS" is an outdoor-mapping app. Run the store-name and trademark check before submitting (OQ-07).
  - Fallback: "Gaia Homestead" (14 characters).
- **Tagline (D-01):** Map your land. Plan your homestead.
- **One-sentence introduction** (66 of 80 characters): Plan beds, coops and trees at life size, right on your own ground.

## Long description
Gaia lets you plan a homestead on the land itself. Put on your headset in your yard and place life-size raised beds, a chicken coop, fruit trees, a greenhouse, fence panels and water tanks on the real ground where they would go, next to your real fence, house and trees.

Walk around them to judge the fit, and let Gaia add the numbers: sizes, clearances and distances. Walk your property line to map it, measure with a virtual tape, and mark the water spigot, the trees and the gate. Set your location and see where every item's shadow falls at any date and hour.

Two site markers put your plan back in the same place on every visit. Indoors, the planner window shows the whole plan in 3D: turn, tilt and zoom it, and edit it there. The shopping list, snapshots and exports to a PNG plan sheet or a plan file are beside it.

Every item has an estimated price and a link to Amazon search results for it.

Buy links open Amazon search results in your browser. Gaia isn't affiliated with Amazon.
Prices shown are estimates for planning.

## Feature bullets
- 20 homestead items at life size: beds, a greenhouse, a coop, a shed, fruit trees, berries, tanks, a solar panel, fence panels and more.
- Map your property by walking its line, or type its sides.
- A virtual tape, clearances between items, and pins for landmarks.
- Sun and shadows for your location, at any date and hour.
- Two site markers bring the plan back to the same spot each visit.
- A 3D preview of the whole plan indoors: turn, tilt and zoom it.
- A shopping list with estimated totals, snapshots, and PNG and plan-file exports.
- With `PREVIEW_MODE` back at `MAP_2D`, the long description's 3D sentence and the first bullet above become "Indoors, the planner window shows the whole plan as a map." and "An indoor plan map".

The item limit (200 placed items, `MAX_ITEMS`) is pending Phase 7's performance numbers. Don't quote it until then.

## Outdoor guidance
**When OQ-01 is a go** (the PRD's Phase 8 wording):
> Use Garden mode in the shade, on cloudy days or near dusk. Direct sunlight can permanently damage your headset's screens. Watch your surroundings: virtual items can hide real obstacles.

**When OQ-01 is a no-go** (OQ-01's fallback): Garden mode ships for covered and shaded spaces and large indoor rooms:
> Use Garden mode in covered and shaded spaces, such as a porch, a pergola, under shade cloth or in a greenhouse, or in a large, clear indoor room. Never use your headset in direct sunlight: it can permanently damage the screens. Watch your surroundings: virtual items can hide real obstacles.

Session length: the break reminder comes every 20 minutes. Advice on shorter sessions waits for Phase 7's 25-minute heat and battery run (PERF-10, R-13); PICO's own review runs 45 minutes.

## Developer Console fields (proposed)
| Field | Proposal | Notes |
| --- | --- | --- |
| Application type | Mobile App | The upload page's choices are Mobile App, Web App and OpenXR App. Gaia is an Android app built on the PICO Spatial SDK. To confirm in the console |
| App type | App | Not a game |
| Genres (up to 3) | Utility Tools, 3D-Design | Optional third: Education |
| Play mode | Single-player | |
| Controllers | 6-DOF Controllers, Gaze | Hands pinch through eye-hand input. Not Keyboard & Mouse: Gaia isn't usable with a mouse (2026-11-24), and a paired keyboard only types and runs shortcuts in the planner window (`KEY_EVENTS` was checked on the emulator only) |
| Play area | Room Scale, Standing | Garden mode is used walking; the planner window also works seated |
| In-app languages | English, Spanish, Chinese (Simplified) | OQ-10 (2026-11-29). The app follows the system's language, or Settings → Language. PXRC-Functionalities-R9007 wants the app's language to match the system's; other languages get English. The listing copy here is English only |
| In-app purchase | None | |
| Price | Free | D-37 |
| Character Support | Mixed Reality, Hand Tracking | |
| Regions | US and UK; others are your choice | The buy links serve Amazon.com, Amazon.co.uk and Amazon México. The console's region list has no Mexico (OQ-08); users anywhere can pick MX in Settings |
| App Hardening | Off | Once on it can't be turned off, and it hasn't been tried with the PICO Spatial SDK. R8 is off for the same reason |
| Support equipment | PICO Space Pro | The docs list only the PICO 4 and Neo3 families, with a minSdk ≤ 34 rule for PICO 4 Ultra; Gaia's minSdk is 35. To confirm in the console |
| Developer and publisher | Uay Balam Studios | |
| Website, Terms of Service | To confirm | |
| Privacy policy URL | Where `privacy.md` is hosted | The policy names the publisher and where data is stored |
| Content rating | IARC questionnaire | Answer it truthfully: no user-to-user interaction, no purchases inside the app, outbound links to a shopping site in the browser |

## Assets
See `assets-checklist.md` and `capture-plan.md`.
