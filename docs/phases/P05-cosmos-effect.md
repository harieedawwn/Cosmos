Status: CLAIMED 2026-12-26T17:09Z
Needs: P03, P04
Touches: feature/editor/**, feature/effects/**, core/model/**, core/designsystem/src/main/kotlin/tech/idct/clipra/core/designsystem/component/**, core/designsystem/src/main/kotlin/tech/idct/clipra/core/designsystem/theme/**, core/designsystem/src/main/kotlin/tech/idct/clipra/core/designsystem/pad/**, core/designsystem/src/main/kotlin/tech/idct/clipra/core/designsystem/petal/**, core/designsystem/src/main/kotlin/tech/idct/clipra/core/designsystem/feel/**, core/designsystem/src/main/kotlin/tech/idct/clipra/core/designsystem/icon/**
Model: Opus 5.6 · medium — the second mode: new timeline, curves and their link to Edit
Chain: no
Deploy: no
Read: docs/spec/product.md#Two modes, one project, docs/DESIGN.md, docs/adr/0002-project-format.md, reference/absentmotion-4.4.1/easing.cpp

# P05 · Cosmos Effect, và Edit gọn hơn

## Goal
Tapping Effect turns the same project violet and shows it as layers with keyframes. Someone who knows Alight Motion makes a title fly in with a nice curve in under a minute, returns to Edit and sees it there. Both modes feel like a compact professional tool.

## Fixed
- First, as its own push within the first half hour: `EditorRoute` gets `mode` ("edit" by default, or "effect") so P06 can open Effect from home.
- `product.md#Two modes, one project` is the contract. One document; a schema change comes with a migration and a test that old projects open.
- Sizes from `DESIGN.md` ("Compact") for header, transport, tray, tracks, pad and petals in both modes.
- Layer rows: name on the left, bar and keyframes on the right, reorder by holding the name, hide and lock. Drawn in the draw phase like the Edit timeline, sharing its code.
- Motion panel: two-axis pad, Vị trí, Xoay, Cỡ, exact numbers, curve with two handles, four named shapes (Mượt, Nảy, Lao tới, Êm). Curves apply between two keyframes; the maths is pure Kotlin with tests.
- Shapes: rectangle, rounded rectangle, circle, line, with fill and stroke. Mask and Blend use what the base has. Everything is 2D: no 3D, no cameras.
- Colour panel as in the reference image: Tự động, five visible adjustments that scroll on, Filter, HSL, Curves, with the pad.
- Effects are a registry: thumbnail, name, search, adjustable values that can be keyframed. Fill it with what the base has.
- Âm thanh: sound can also be taken from a video that is not in the project (pick `video/*`, import as a sound-only clip).
- Engine and phone belong to P02. Write `THỬ TRÊN MÁY` lines for what needs the phone.

## Done when
- [ ] test: build a keyframed title in Effect, switch to Edit and back five times, the document is identical; the values the compositor receives are the same for preview and export
- [ ] tests: curve maths, old project migration, sound taken from an outside video
- [ ] a composition-count test shows neither timeline recomposes while dragged, and switching modes keeps selection, playhead, zoom and undo
- [ ] Roborazzi images of Edit, Effect, motion and colour beside the references in `docs/ref/p05-sheet.png` at 360 and 430 dp wide, font 1.0 and 1.3, criticised once by the `critic` agent
- [ ] `scripts/check.sh` passes and `docs/notes/P05.md` is filled in

## Not now
- parenting, nested compositions, porting the AbsentMotion effects, templates

## Log
