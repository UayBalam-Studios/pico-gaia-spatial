# Gaia — Store assets checklist

**Sources**, as recorded on 2026-11-02:
- PICO's developer docs, read in the built-in browser (the pages are a JavaScript app):
  - `developer.picoxr.com/document/distribute/app-information-review/`
  - `.../edit-app-information/`
  - `.../upload-a-build/`
  - `.../sign-your-app/`
- Knowledge base 6.1: `spatial-design_foundation_icon_app-icon-and-layered-design.md` and `spatial-toolkit_pico-spatial-plugin_configure-spatial-layered-icons-for-spatial-apps-using-app-identity-configurator.md`.

## 1. The layered app icon (in the APK, and for the console)
PICO OS 6 shows a layered icon on its spatial desktop: a background and one or two foreground layers, lifted along Z on hover. The system adds the highlights and shadows.

| Layer | Required | Size | File | Rules |
| --- | --- | --- | --- | --- |
| `icon_bg.png`, the background | Yes | 1024 × 1024 px | PNG, ≤ 4 MB; Display P3 recommended, sRGB accepted | Content inside the inscribed circle. **No transparent or semi-transparent pixels inside the circle.** Avoid pure or deep black |
| `icon_fg2.png`, the main content | Yes | 1024 × 1024 px | PNG, ≤ 4 MB | Inside the inscribed circle. Not fully transparent. **Clear, sharp edges:** no semi-transparent transitions, shadows, reflections or highlights |
| `icon_fg3.png`, a third layer | No | 1024 × 1024 px | PNG, ≤ 4 MB | As the second layer |

- **The icon (2026-11-20), for approval:** `design/icon/icon_bg.png`, `icon_fg2.png` and `icon_fg3.png`, from `tools/gen_icon.py`, whose `--self-test` checks the rules above. It replaces Phase 8's placeholder (a sprout over a plot outline).
  - **Background:** a dawn sky, the sun with its glow, two clouds and two birds.
  - **Second layer:** a small green world ("Gaia" is the Earth). On its rim stand pines, an apple tree, a fence, a red barn, a water tank and sunflowers. Its face has raised beds, a path, contour crop rows, a pond and a forest.
  - **Third layer:** two broad veined leaves cradling the world, and a seedling in the accent `#B9E27F`.
  - Foreground pixels are fully opaque or fully transparent and stay within 440 px of the center. Nothing has a shadow or highlight effect.
  - Previews, including launcher sizes and a stand-in for the hover lift: `docs/evidence/app-icon/`.
- **Into the APK:**
  - Since 2026-11-21 the APK's launcher icon is the flat `icon_store.png`, written by `tools/gen_icon.py --launcher app/src/main/res` to `mipmap-xxxhdpi/ic_spatial_launcher.png`. It has no layered icon (`drawable/icon_3d_*` and the `icon.3d.list` / `icon.sdf.list` meta-data), so it doesn't depend on the headset's icon service, which needs a network. `tools/release_checks.sh` notes which icon it has.
  - App Identity Configurator (Android Studio → PICO → Tools → App Identity Configurator → Manual) could add the layers and their SDF files later.
- **For the console:** the docs say PICO takes layered icons in two ways, uploaded by hand or split from a 1:1 icon by AI ("quality not guaranteed"). Upload them by hand.
- **The rest:**
  - No badges or banners over the top of the icon.
  - No elements that imply a ranking, or that invite a tap.
  - No other brand's art.

## 2. Console listing assets (Submission → Metadata → Assets)
| Asset | Required | Number | Proportion and size | File |
| --- | --- | --- | --- | --- |
| Icon | Yes | 1 | 1:1, at least 380 px wide | JPG, JPEG or PNG (JPEG recommended), ≤ 2 MB |
| Cover Art-01 | Yes | 1 | 16:9, at least 978 px wide | JPG/PNG, ≤ 2 MB |
| Cover Art-02 | Yes | 1 | 1:1, at least 978 px wide | JPG/PNG, ≤ 2 MB |
| Detail images | Yes | 4–7 | 16:9, at least 1680 px wide | JPG/PNG, ≤ 2 MB each |
| Videos (with poster) | Yes | Up to 3 | 16:9, 1080p or 1440p | MP4, ≤ 100 MB each |

- **Icon:** `design/icon/icon_store.png`, 1024 × 1024 PNG, about 125 KB. It's the three layers composited, from their antialiased versions, so its edges are smooth.
- **Screenshots:** the review guidelines ask for **at least four different screenshots**, uploaded at the right orientation.

**Which capture fills which slot** (shots from `capture-plan.md`):

| Slot | Shot |
| --- | --- |
| Detail images 1–7 | the PRD's 7 shots, in order: a raised bed being placed, the Item card and its buy row, the walked boundary with side lengths and fence panels, sun shadows at 17:00, the mini-map, the planner window's main area, the shopping list |
| Cover Art-01 (16:9) | a crop of shot 1 (the bed being placed) or shot 4 (the shadows) |
| Cover Art-02 (1:1) | a square crop of shot 1 |
| Video | the 30–60 s trailer |

## 3. What the review checks in the art and the text
- **No text, logo or watermark over the images,** except for holidays or festivals.
- **No other brand's name, icon or image in any asset.** The Item card's buy row reads "Amazon US ↗", or the region's store. Either frame shot 2 so that row can be cropped out, or ask PICO first (OQ-05).
- **No names, icons or images of other headset brands.**
- **Match the app.**
  - Screenshots and text must show what the build does. Today that's the 3D preview (`PREVIEW_MODE = SPATIAL_VIEW`, the default since 2026-11-03) and markers pinched each visit (`ANCHORS_AVAILABLE` false).
  - Images must not be misleading or over-processed.
  - Main elements go in the upper center.
- **Languages:** the assets and the introduction come in each region's language, or at least English.
- **The name:** at most 30 characters, unique, and not generic or trademarked (OQ-07).
- **The text fields:**
  - a one-sentence introduction, plus what's new in each version;
  - app type, genres, play mode, controllers, play area, in-app languages and in-app purchase, all matching the app.

  Proposals are in `listing.md`.
- **The privacy policy:** a public URL in English; the policy states the data's storage location and the publisher (`privacy.md`).
- **The content rating:** the IARC questionnaire, answered truthfully.

## 4. The package (Submission → Release Channel → Upload New Build)
- **The file:** an APK, at most 3 GB. Gaia's release APK is 26.7 MB, within PERF-11's 60 MB.
- **64-bit only:** Gaia ships `arm64-v8a`.
- **The package name:** the same for every build, and not one of the banned prefixes (`com.test.`, `com.vr.`, `com.xr.`, `com.unity.` and others). `com.uaybalam.gaia` is fine.
- **The version code:** each new build's must be higher than every earlier upload's.
- **The signing key:**
  - your own key, the same for every update (TECH-10, `docs/maintenance.md`);
  - PICO adds a platform signature after the upload;
  - the store checks the manifest for `android:sharedUserId` (Gaia has none).
- **Character Support:** Mixed Reality and Hand Tracking.
- **App Hardening:** off.
- **Support equipment:** the docs list only the PICO 4 and Neo3 families, with a rule that minSdk must be ≤ 34 if only PICO 4 Ultra is chosen. Confirm in the console that PICO Space Pro is offered and that minSdk 35 is accepted.
