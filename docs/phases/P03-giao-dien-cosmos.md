Status: TODO
Needs: P01
Touches: core/designsystem/**, core/fonts/**, feature/home/**, feature/editor/**
Model: Opus 5.6 · medium — first-time look, touch feel and a new interaction
Chain: no
Deploy: no
Read: docs/DESIGN.md, docs/spec/product.md#Cosmos principles, docs/spec/smoothness.md#Rules

# P03 · Giao diện Cosmos và menu cánh hoa

## Goal
Home, editor and the motion panel look and work like the images in `docs/ref/`. A person who never edited a video cuts, adds text and music without asking anyone. Give this real polish: spacing, press states, haptics, the way the petals open.

## Fixed
- Tokens, petal order and bans from `docs/DESIGN.md`. Vietnamese strings (`values-vi`) and English for these modules; Polish can go.
- Bottom bar: Cắt, Chữ, Nhạc, Màu, Hiệu ứng. With a clip selected the bar shows that clip's own tools.
- Petal menu: hold 250 ms on a clip, petals open under the thumb, slide and release runs the command, a tap on a petal also works, tapping outside closes it. Reachable with TalkBack as a normal list.
- Every existing editor function stays reachable. The engine's public API is read only here; another session is changing its inside.
- The timeline is one custom-drawn surface: state read in the draw phase, no allocation per frame while dragging.
- Use the emulator, LDPlayer or Roborazzi screenshots. The phone belongs to P02 while that runs.

## Done when
- [ ] Roborazzi images of home, editor, clip selected, petal menu (centre, left edge, right edge) and motion panel sit beside the references in one sheet, `docs/ref/p03-sheet.png`, at 360, 390 and 430 dp wide, light and dark system theme, font scale 1.3 without clipping
- [ ] tests: hold then slide runs the right command for all six petals; edge positions keep every petal on screen; tools shown match the selection
- [ ] a composition-count test shows no recomposition of the timeline while it is dragged
- [ ] the `critic` agent compared the sheet with the references and its findings are fixed or answered in the Log

## Not now
- templates, tablet redesign (it must still open), new effects

## Log
