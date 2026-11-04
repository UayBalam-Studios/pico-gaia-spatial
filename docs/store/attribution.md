# Gaia — Attribution

For the store listing and the About screen (PRD Phase 8, UI-08).

## Credits
- Item models adapted from Uay Balam Studios' Backyard Farm Planner prototype.
- No third-party data:
  - prices are Gaia's own estimates (`catalog.json`);
  - search terms are Gaia's own;
  - the sun's position and the shadows are computed on the headset.
- Amazon is a trademark of Amazon.com, Inc. or its affiliates.

## Imported item models
None yet: every item model is still procedural, adapted from the prototype above.

When the catalog editor imports a model (docs/maintenance.md), its credit, license and source URL go in `design/models/sources.json`, and `tools/check_catalog.py` flags any that are missing. Before a release that ships imported models:
- list each one here, with its item, credit, license and source;
- update the About text's models line (`about_models` in `strings.xml`), which credits the prototype for every model;
- check that each license allows use in a commercial app, and add any attribution the license asks for to the listing.

## Libraries in the app
| Library | License |
| --- | --- |
| PICO Spatial SDK (`com.pico.spatial`, BOM 6.1.9) | PICO's SDK terms |
| AndroidX and Jetpack Compose | Apache License 2.0 |
| Kotlin standard library and kotlinx.serialization | Apache License 2.0 |

To confirm: whether the Apache 2.0 notices need an in-app "Open-source licenses" screen, or whether this file and the listing's website are enough for the PICO Store.
