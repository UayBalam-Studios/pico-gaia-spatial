# Languages on the emulator (2026-11-29)

AVD `PICO_6.1` (bundle 6.1.0, API 36, system language en-US), debug build of `mauricio/languages`, mockup plan (DBG `fixture_plan mockup`). These are checks, not store captures. The marker, pin and plan names in English are the fixture's own.

| Check | Result |
| --- | --- |
| DBG `language es` with Settings open | `settings_changed key=language value=es`, one `wm_relaunch_resume_activity`, `language_shown tag=es` 0.7 s later, `catalog_text lang=es items=21`; Settings still open, Español marked (01, 02) |
| `language zh` | `language_shown tag=zh-Hans`, `catalog_text lang=zh items=21` |
| Reinstall and cold start in Chinese | `catalog_loaded`, `catalog_text lang=zh`, then `plan_loaded` and the window: no English first |
| `language zh` in the garden | `intent_ignored reason=garden_open`; the app's locales stay `[es]` |
| Garden volume on, `language es` | Both activities relaunch, no `volume_closed`, `garden_volume` still true in `gaia_prefs` (08) |
| The app's locale list set from outside (`cmd locale set-app-locales`) | `fr-FR,es-MX` → es; `es-AR` → es; `zh-CN`, `zh-Hans-SG` → zh-Hans; `zh-TW`, `fr-FR`, `en-GB` → en; none → the system's |
| The system's own per-app language screen | `APP_LOCALE_SETTINGS` resolves to `com.android.settings/.localepicker.AppLocalePickerActivity` (not opened) |
| A pin made in Spanish | "Llave de agua", and still that in Chinese (04) |
| Plan sheet exported in Chinese | 2026年11月29日, 北, item names and prices (07) |
| Every window pane, both languages | Nothing cut off, no missing glyph (01, 02) |
| Window tour, 18 cards, both languages | Every card and button fits (03; 17 of the 18 cards are in each sheet) |
| Dock panels, set-up card, quick menu, picker, garden menu, notice, 3D labels, both languages | Fit; the Chinese 3D labels and 北 on the mini-map draw (04, 05) |
| Garden tour, 17 cards, Spanish | Every card fits (06, before the fix below) |
| Crashes, ANRs, `language_failed`, `catalog_text_failed` | 0 |

Found and fixed here:
- Chinese clearances ran an item's number into the length: "距高架种植床 2 0.55 m" is now "距高架种植床 2：0.55 m".
- The Chinese "Go to your garden" tour card said to go outside wearing the headset; it now says to take it outside, as the English does.
- The Spanish "Controles en el jardín" card hid its last word below the fold; shorter now, and it fits.

Not covered: real pinches and controllers, the garden tour in Chinese, the corner-alignment steps, a change of the headset's own language, and anything only the headset shows.
