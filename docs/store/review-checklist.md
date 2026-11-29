# Gaia — PICO review checklist (PXRC)

PICO's functionality review runs the PICO XR Check (PXRC) on every uploaded version. This file maps each PXRC row that applies to Gaia to the requirement that covers it.
- **Source:** `developer.picoxr.com/document/distribute/app-review-overview/`, read on 2026-11-02 in the built-in browser. The page is a JavaScript app, so plain fetches see only its navigation.
- **√ rows:** a √ row is a must. A "+" row is recommended.

**Status values:**
- **Built in:** the design covers it, and a check or test shows it.
- **Emulator:** checked on the emulator, with the evidence named.
- **Headset:** a human step on the PICO Space Pro.
- **n/a:** Gaia has no such feature.

## Package
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| Package-R1001 | Installs without crashes or freezes; one app icon; an English (or system-language) app name | One launcher activity; app name "Gaia" | Emulator (`phase-8/01_release.txt`); Headset for a store install |
| Package-R1002 | 64-bit only | `arm64-v8a` only | Built in (`release_checks.txt`) |

Other PICO checks, from the upload and signing pages and the knowledge base:
- no banned package prefix;
- the same signing key for every update;
- no `android:sharedUserId`;
- no `pico.spatial.use_experimental_api` flag.

All four are built in (`release_checks.txt`), except the key, which is yours (TECH-10).

## Sound
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| Sound-R2001–R2003 | Default volume 50%; volume keys and settings work; Bluetooth headphones | Gaia plays no audio (AUD-01); UI clicks are the system's | n/a |

## Performance
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| Performance-R3001 | Interactive apps hold 72 FPS | PERF-04: the native refresh rate, with no dropped frames | Headset (Phase 7's perf captures) |
| Performance-R3002 | 45 minutes at full power with no low-battery or overheating warning | PERF-10 runs **25** minutes | Headset. Phase 7 should run 45 minutes to cover this row |
| Performance-R3003 | 45 minutes nonstop with no crash, stall, flicker or freeze | No crash or ANR in any emulator pass so far | Headset (Phase 7) |
| Performance-R3004 | A screen within 5 s of launch; usable within 10 s | PERF-01: an interactive planner window within 2.0 s. Release on the emulator: `launch_window_shown` 752 ms at 2–3 FPS | Emulator (`phase-8/01_release.txt`, `05_cold_start.txt`); Headset |

## System
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| System-R4001 | State comes back after Home and after the screen sleeps | Autosave after every change (PERF-09); background and foreground handling (SP-11) | Headset (the emulator can't drive Home or background) |
| System-R4002 | Downloads continue with the headset off | No downloads | n/a |
| System-R4003 | Screen capture and recording work and don't block the app | — | Headset (the store captures test it) |
| System-R4004 (+) | Casting | — | Headset (optional) |
| System-R4005 | Fast see-through by double-tapping the headset | The garden is passthrough already (a Mixed Stage) | Headset |
| System-R4006 | Recenter by long-pressing Home | `RecenterDetector` and `Rebase` (FR-30) restart marker steps or mark alignment stale | Headset (the emulator fakes recenters with DBG `hmd_jump`) |

## Security
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| Security-R5001 | Minimal Android permissions | None at all (PRIV-01) | Built in (`release_checks.txt`) |
| Security-R5002 | targetSdkVersion at least 23 | 35 | Built in |

## Play zone
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| Playzone-R6001 | Works within the play zone; UI about 1 m away; a clear sign when the user leaves the zone | The dock floats beside the user (SP-09). Garden mode is walked over a yard, so how the system's play area behaves in a Mixed Stage matters (OQ-02) | Headset |
| Playzone-R6002 | Works after leaving and re-entering the zone, or after setting a new one | Rebase handling (FR-30) | Headset |

## Input
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| Input-R7001 | The controller or headset menu button opens the app menu | Gaia's controls are on the dock (Leave garden is always there) and in the planner window | Headset: check what PICO OS 6 does with the menu button in a Stage. To confirm |
| Input-R7002 | The virtual controller matches the real one | The system draws the controllers; Gaia draws none | Headset |
| Input-R7003 | Controllers can aim, choose and control (move, rotate, zoom) | Every garden action works with a controller (R-04) | Headset (Phase 7's controller-only pass) |
| Input-R7004 | The app shows the recommended gestures | The first-time tours, the Controls guide and the step prompts (the outdoor checklist was removed on 2026-11-24) | Headset. To confirm whether PICO wants a gesture hint |
| Input-R7005, R7006 | The scene follows the head; no random zooming or large frame drops | — | Headset |

## Hand tracking
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| HT-H1001 | Hand tracking is detected; smooth switching between controllers and hands, with prompts | Pinch is the default input. The notice "Use a controller to point and select." appears if hands aren't available | Headset (Phase 7) |
| HT-H1002 | Stable virtual hands; the Home and recenter gestures work | The system draws the hands (`UPPER_LIMB_MODE = Visible`) | Headset |
| HT-H1003 | Special gestures look right | Gaia uses only pinch and drag | Headset |
| HT-H1004, H1005 | Hands work in the minimum play zone, and again after the menu or sleep | — | Headset |

## Mixed reality
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| MR-M1001 | MR features used correctly, keeping users safe in the real world | The break and exit reminders (the outdoor checklist was removed on 2026-11-24), fades near the user and while walking, nothing in the sky (D-05, FR-33) | Built in; Headset (Phase 7's outdoor audit) |
| MR-M1002 | Anchors only when needed, created and found again correctly; ideally, guide the user to walk around when creating them | Two site markers only, named `gaia:<planId>:A\|B`. Until the anchor probe passes, the markers are pinched each visit (`ANCHORS_AVAILABLE` false) | Headset (the anchor probe) |
| MR-M1003, M1004, M1005 | Cloud anchors, mesh scanning, scene capture | Not used | n/a |
| MR-M1006 | MR keeps working after a pause | Rebase and alignment checks on return (FR-30) | Headset |
| MR-M2001 | Passthrough throughout; no long-lasting virtual screen blocking the view; no intense actions such as running | A Mixed Stage throughout; the planner window minimizes in the garden; walking only | Built in; Headset |
| MR-M2002 | Beyond 1 m of movement, the scene goes translucent, and comes back when the user stops | Gaia fades items near the user and while walking (FR-33, `FADE_MODE = OUTLINES`) | Built in; Headset (judge it outdoors) |
| MR-M2003 | Avoid full-screen VR | No VR scenes | Built in |

## App functionality
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| Functionalities-R9001 | No crashes; guidance for complex functions | The step prompts for markers, ground and walking. No crash or ANR in any emulator pass (`99_errors.txt` in each phase) | Emulator; Headset |
| Functionalities-R9002 | No dependence on Google Play services | None | Built in (`release_checks.txt`) |
| Functionalities-R9003 | Content no less than on other platforms | PICO only (the web planner is a prototype, not a released app) | n/a |
| Functionalities-R9004 | Accounts work | No accounts (PRIV-04) | n/a |
| Functionalities-R9005 | Data and settings survive a reboot | Plans are files in Gaia's storage (DATA-03, DATA-06), and settings are its preferences (DATA-05). Anchors depend on `ANCHOR_PERSIST`, and reboots are untested | Headset (reboot) |
| Functionalities-R9006 | Device diagrams match the hardware | Gaia draws no device diagrams | n/a |
| Functionalities-R9007 | The app's default language matches the system's, or a language picker appears on first run | English, Spanish and Simplified Chinese, following the system's language, with a picker in Settings (2026-11-29); any other system language gets English | Headset, in each language. To confirm with PICO: is English accepted for regions with other system languages? |
| Functionalities-R9008 | No broken or overflowing text; no white or black edges or deformation | — | Phase 7 (mockup review and accessibility audit); Headset |
| Functionalities-R9009, R9010 (+) | Visual comfort; sharp UI, text and models | — | Phase 7 (comfort audit); Headset |
| Functionalities-R9011 | Leaderboards | None | n/a |
| Functionalities-R9012 | The system keyboard works for text input | Plan names, pins, typed lengths and the location use the system keyboard | Emulator (Phases 3–5); Headset |

## Online, purchases and avatars
| PXRC | What PICO checks | Gaia | Status |
| --- | --- | --- | --- |
| Online-R10001–R10003 | Friends, multiplayer, voice chat | None | n/a |
| Purchase-P2001 | Unlocking content must use PICO's in-app purchase, never licence keys, links or codes | Nothing to unlock: Gaia is free. Buy links are for physical garden goods, not app content | n/a. PICO's view on outbound shopping links is still asked under OQ-05 |
| Avatar-A1001–A1007 | Avatars | None | n/a |
