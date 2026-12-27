Status: CLAIMED 2026-12-27T04:11Z
Needs: P07
Touches: core/model/src/main/kotlin/tech/idct/clipra/core/model/Keyframes.kt, core/model/src/main/kotlin/tech/idct/clipra/core/model/Clip.kt, core/model/src/main/kotlin/tech/idct/clipra/core/model/ProjectJson.kt, core/model/src/main/kotlin/tech/idct/clipra/core/model/edit/KeyframeCommands.kt, core/model/src/main/kotlin/tech/idct/clipra/core/model/edit/ClipCommands.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/LiveEdits.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/ClipValues.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/RenderTimeline.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/ProjectRender.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/LayerCompositor.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorHeader.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorHost.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorHostCallbacks.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorPlayback.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorRoute.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorViewModel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/MotionPanel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/ColorPanel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/VolumePanel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/BlendPanel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/CurveEditor.kt, scripts/emulator/**
Model: Opus 5.6 · medium — a reported bug nobody has reproduced, across model, engine and panels
Chain: no
Deploy: no
Read: docs/spec/product.md#Two modes, one project

# P10 · Keyframe chạy thật

## Goal
The user tried keyframes on the phone and says they don't work. Find out what fails, prove it, and make keyframes so plain that a first try succeeds: put one, go on, change something, play, it moves.

## Fixed
- **Reproduce first, by real touches**, in Edit and in Effect, on a video, a photo, a title and a shape. All earlier proof was unit tests on the document. The phone is off limits: use an Android emulator (`emulator` and one API 35 x86_64 image from the SDK manager, 2 GB RAM, `scripts/emulator/start.sh`; LDPlayer is Android 9 and too old). If virtualisation is off on this PC, say so within 20 minutes and use Robolectric touches plus the compositor's drawn values.
- What the manager saw in the code, to check and not to trust:
  1. The diamond in the transport row stays visible while Colour, Volume or another panel is open, but always keys position and opacity (`KeyframeTarget.Transform`). Colour (`ColorGrade`) and volume have no keyframes at all. Changing colour between two diamonds then changes the whole clip.
  2. A live value from the pad or the handles is dropped only when the project changes. A gesture that ends where it began commits nothing, so `LiveEdits` keeps the clip frozen and playback shows no movement.
  3. Changing something without a first keyframe silently changes the whole clip.
- Behaviour wanted: the diamond keys what the open panel changes, and says which ("Vị trí", "Màu"). Position, scale, rotation, opacity, colour adjustments, volume and mask can be keyed. After the first keyframe of a property, changing it anywhere else adds the next one by itself. Previous and next keyframe are one tap away. The value at the playhead is always the one shown.
- P11 removes effects and transitions at the same time and owns their files; P12 owns `track/**`, `preview/**` and `media/**`. Ask for small things in the notes.

## Done when
- [ ] the Log names the cause, with the test that failed before and passes now
- [ ] a test by touches for each keyed property: two keyframes, different values, and the values the compositor draws at start, middle and end; the same for export
- [ ] tests: a gesture that changes nothing leaves nothing frozen; trim, split, speed and copy keep keyframes in place; old projects open
- [ ] an emulator recording as six stills of a title that moves, grows and fades, in `docs/ref/p10-keyframes.png`
- [ ] `scripts/check.sh` passes, `docs/notes/P10.md` is filled in

## Not now
- effects, parenting, speed measurements

## Log
