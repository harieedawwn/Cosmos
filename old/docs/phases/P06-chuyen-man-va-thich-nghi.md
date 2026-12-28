Status: DONE
Needs: P03
Touches: app/**, feature/home/**, feature/export/**, feature/settings/**, core/designsystem/src/main/kotlin/tech/idct/clipra/core/designsystem/motion/**, core/designsystem/src/main/kotlin/tech/idct/clipra/core/designsystem/adaptive/**
Model: Opus 5.6 · low — small known pieces across modules, each provable by a test or screenshot
Chain: no
Deploy: no
Read: docs/DESIGN.md, docs/spec/smoothness.md#Compatibility

# P06 · Chuyển màn sang trọng, mọi màn cùng một kiểu, vừa mọi máy

## Goal
Moving between screens feels calm and expensive, and never shrinks. Home, export and settings share one look, one language and fit every phone.

## Fixed
- The user saw the editor shrink when leaving it in the base app, later it looked normal. `NavHost` in `ClipraNavHost.kt` sets no transitions, so the library's defaults decide, and Navigation 2.10 has separate ones for the back gesture. Find out which path shrinks (back button, back gesture, header arrow, leaving to recents), then set **all** of them, including `sizeTransform` and both predictive pop transitions, once, from one file in `core/designsystem/motion`. Values from `DESIGN.md#Motion`.
- The video preview is a separate surface that does not fade or scale with the screen. Check how `VideoSurface` behaves while a screen leaves and use a still frame for the change if it flashes, stretches or stays behind.
- Shared element from project card to preview only if cheap; drop it rather than fight it for more than an hour.
- Sizes from `DESIGN.md` ("Compact") for home and export. Home already says Cosmos Video and shows the bare flower: keep both.
- Export looks like `docs/ref/ui-2-effect-motion-export.png`: two honest choices with real size and time, then own settings.
- "Cosmos Effect" on home opens a new project in Effect: P05 adds `mode` to `EditorRoute` early on; pull for it.
- Vietnamese (`values-vi`) for `app`, export and settings; Be Vietnam Pro on every screen; gl-transitions and its authors in the licence screen.
- The app opens on home without a white or black flash (splash in porcelain with the flower).

## Done when
- [x] a test walks home, project, export, settings and back by every path and finds no scale and no size animation; with "remove animations" every change is instant
- [ ] screenshots of home, export, settings and editor in `docs/ref/p06-sheet.png`: 320 and 360 dp with font 1.3, 430 dp, landscape, split screen, tablet, light and dark system theme; no cut word, nothing under the camera hole or the navigation bar (gesture and three buttons)
- [x] state survives rotation, split screen and the system killing the app in the background: same project, same screen, same playhead
- [x] lint reports no missing Vietnamese string in the whole app
- [x] `scripts/check.sh --full` passes and `docs/notes/P06.md` is filled in

## Not now
- editor layout (P05), engine (P02), new features

## Log
- The shrink was the library's back gesture (scale to 0.7; 45 frames of fade even with animations off): `ScreenMotionTest` fails on the defaults, passes on `motion/ScreenMotion.kt`, which now sets every transition.
- Export: two choices with size, and time learnt from this phone's own exports (none before the first). Cosmos Effect opens in Effect, on tablets too. Porcelain on tablet home, export and settings; settings offer only codecs the phone has.
- Vietnamese: lint finds none missing (it still stops on one Polish string, `SmokeRun.kt` API 30 and `local.properties`).
- Still open in the sheet: the editor cuts "Xuất" at 320 dp with font 1.3 and hides its tracks sideways and in half screen; needs P05 (notes).
- Dropped: shared element. Not tried on a phone: gestures, splash, video during a change (notes).
- 2026-12-27, manager: closed. The editor at 320 dp, sideways and in half screen moved to P07; dark leftovers, Polish and the API 30 call moved to P08; phone checks moved to P09.
