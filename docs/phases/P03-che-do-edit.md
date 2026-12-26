Status: CLAIMED 2026-12-26T14:18Z
Needs: none
Touches: core/designsystem/**, core/fonts/**, feature/home/**, feature/editor/**
Model: Opus 5.6 · medium — first-time look, touch feel, two new controls
Chain: no
Deploy: no
Read: docs/DESIGN.md, docs/spec/product.md, docs/spec/smoothness.md#Rules

# P03 · Giao diện Cosmos (Edit), menu cánh hoa, bảng vuốt

## Goal
Home and the Edit mode look and work like the images in `docs/ref/`. A beginner cuts, adds text and music without asking; someone experienced finds layers, extract sound and exact numbers. Give it real polish: silk, press states, haptics, the way the petals open.

## Fixed
- P01 runs at the same time and owns `app/`, `monetization/`, export and settings. Work and test per module (`./gradlew :feature:...:testDebugUnitTest`). If `scripts/check.sh` fails only in P01's folders, don't fix it there: pull again later, or push with your own modules green and say so in the Log.
- The PC has 15.3 GB of RAM and other sessions build too: use `--max-workers=2` and stop your Gradle daemon when done.
- Tokens, silk, petal order and bans from `docs/DESIGN.md`; words from `product.md#Words`.
- Theme takes the mode as a parameter (orange or violet) so P05 only switches it. The Edit | Effect switch is built here; Effect opens the existing layers screen until P05.
- `PrecisionPad` (one and two axes) in `core/designsystem`, exactly as in `product.md#Precision pad`, gain numbers in one tuning file, with a debug screen of sliders to tune it on the phone. Volume and speed use it at once.
- Petal menu: hold 250 ms, slide and release runs the command, a tap on a petal also works, tapping outside closes. TalkBack gets a normal list.
- Adding video asks nothing: from the + it joins the main track, from Layer it lands above at the playhead.
- Every existing editor function stays reachable. The engine's public API is read only here; another session may be changing its inside.
- The timeline is one custom-drawn surface: state read in the draw phase, no allocation per frame while dragging.
- Check with Roborazzi or LDPlayer. The phone belongs to P02 while that runs.

## Done when
- [ ] Roborazzi images of home, Edit, clip selected, petal menu (centre, left edge, right edge) and a pad panel sit beside the references in `docs/ref/p03-sheet.png` at 360, 390 and 430 dp wide, font scale 1.3 without clipping
- [ ] tests: hold then slide runs the right command for all six petals and every petal stays on screen at the edges; the pad moves 10 dp of slow drag by about 1.5 units and never jumps on touch; one drag is one undo step
- [ ] a composition-count test shows no recomposition of the timeline while it is dragged
- [ ] the `critic` agent compared the sheet with the references and its findings are fixed or answered in the Log

## Not now
- the Effect timeline and motion panel (P05), templates, tablet redesign (it must still open)

## Log
