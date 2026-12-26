Status: TODO
Needs: P02, P03, P04
Touches: feature/editor/**, feature/effects/**, core/model/**, core/designsystem/**
Model: Opus 5.6 · medium — the second mode: new timeline, curves and their link to Edit
Chain: no
Deploy: no
Read: docs/spec/product.md#Two modes, one project, docs/DESIGN.md, docs/adr/0002-single-project-model.md, reference/absentmotion-4.4.1/easing.cpp

# P05 · Chế độ Cosmos Effect

## Goal
Tapping Effect turns the same project violet and shows it as layers with keyframes. Someone who knows Alight Motion makes a title fly in with a nice curve in under a minute, returns to Edit and sees it there.

## Fixed
- `product.md#Two modes, one project` is the contract. One document; a schema change comes with a migration and a test that old projects open.
- Layer rows: name on the left, bar and keyframes on the right, reorder by holding the name, hide and lock. Drawn the same way as the Edit timeline and as smooth.
- Motion panel: two-axis pad, Vị trí, Xoay, Cỡ, exact numbers, curve with two handles, four named shapes (Mượt, Nảy, Lao tới, Êm). Curves apply between two keyframes; the curve maths is pure Kotlin with tests.
- Shapes: rectangle, rounded rectangle, circle, line, with fill and stroke. Mask and Blend use what the base has.
- Colour panel as in the reference image: Tự động, five visible adjustments that scroll on, Filter, HSL, Curves, with the pad.
- Effects are a registry: thumbnail, name, search, adjustable values that can be keyframed. Fill it with what the base has.

## Done when
- [ ] test: build a keyframed title in Effect, switch to Edit and back five times, the document is identical and the exported frames match the preview
- [ ] `scripts/phone/smoke.sh` covers mode switching (under 200 ms) and playback with three animated layers, inside the targets on the OPPO A38
- [ ] Roborazzi images of Effect, motion and colour beside the references in `docs/ref/p05-sheet.png`, criticised once by the `critic` agent
- [ ] `scripts/check.sh` passes

## Not now
- parenting, cameras, nested compositions, porting the AbsentMotion effects, templates

## Log
