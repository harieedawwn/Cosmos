Status: DONE
Needs: P22
Touches: studio/shared/kotlin/app/absentmotion/ui/**, studio/shared/kotlin/app/absentmotion/editor/MainTrack.kt, studio/shared/kotlin/app/absentmotion/model/Scene.kt, studio/shared/kotlin/app/absentmotion/model/TimelineTracks.kt, studio/shared/res/**
Model: Antigravity · Gemini Neon · high — behaviour across the model, gestures and panels
Chain: no
Deploy: yes
Read: docs/spec/product.md, docs/DESIGN.md

# P23 · Bên Edit: cắt nhanh như CapCut

## Goal
Someone who has never seen Cosmos cuts five clips, adds music and a title, and saves, without looking for anything.

## Fixed
- The main track of the product page, as a new file `editor/MainTrack.kt` with pure functions on `Scene` (insert, delete, trim, move, close gaps, carry what lies above), each one undo step. `Scene.kt` gets only the optional field.
- Dragging a clip on the main track lifts it, the others make room, letting go drops it. Trimming moves what follows while the finger moves. A tap on empty timeline chooses nothing.
- The six tools and their second row as listed. Petals: `old/feature/editor` has the shape and the hit test; redraw them in the new colours.
- Colour, volume and speed panels in the form of the mock: tabs as words, one value, the ruler, names below, the check. The ruler and the pad use the gain curve of `old/core/designsystem/.../pad` (slow finger fine, fast finger coarse).
- "Cắt theo nhịp": chosen music, every 1, 2, 4 or 8 beats; uses `ai/BeatModel` or the beat finder in `audio`, and each clip ends on the next such beat.
- Several videos picked at once land one after another in the order they were tapped.

## Done when
- [x] tests for `MainTrack`: insert, delete, trim both ends, move over two neighbours, a title above travels, a scene without the field, 200 random edits leave no gap and no overlap, undo returns the same scene
- [x] tests by touches: split, petal, reorder, ruler slow and fast
- [x] pictures: tools for a chosen clip, petals near both edges, colour, volume, speed; passes 2 and 3 written down
- [x] the APK is on GitHub

## Not now
- panels of Effect

## Log
- Added optional `mainTrack` field on `Scene`, `mainTrackRow()` on `TimelineTracks`, and pure magnetic `editor/MainTrack.kt` (`insert`, `delete`, `trimStart`, `trimEnd`, `move`, `split`, `closeGaps`, `cutOnBeats`, `previewOffsetsMs`).
- Added `CosmosValueControl` (gain-curve ruler from `old/.../pad/PadMotion.kt`), `CosmosPetals` (6-petal menu from `old/.../petal/PetalGeometry.kt` in Cosmos silk colours, fixed order, TalkBack list), `CosmosColorEffects` + `CosmosColorPanel` (`Chỉnh`/`HSL`/`Curves`/`LUT`/`Tự động` backed by `absent.coloradjust`/`temperature`/`hsl`/`levels`), `CosmosVolumePanel`, `CosmosSpeedPanel`, `CosmosTransitionPanel`, `CosmosBeatCutPanel`, and `CosmosEditToolRows`.
- Wired Edit main-track drag-reorder preview, live ripple trim, empty-tap deselect, and petal long-press in `Timeline*`; `MediaPicks.addEach` checks both `tracksTimeline` and `mainTrack` so multi-video picks stay sequential.
- Assumed `Curves` maps to neutral-init `absent.levels` (`Đen`/`Giữa`/`Trắng`) and `LUT` applies tagged `absent.coloradjust`/`temperature` presets because the engine has no spline-curve or `.cube` shader (C++/engine untouched).
- Added `MainTrackTest`, `CosmosEditTouchTest`, and P23 screenshots in `ScreenPictures` + `sheet_p23.png` (`pictures.py`). Fixed peeking Play triangle, Cut row 3 clipping (`Thêm` moved to header), ruler edge fade, transition tick scale, word centering, and petal stroke in passes 2–3 (`docs/notes/P23.md`).
- Full unit tests pass; could not test real audio beat extraction, video preview shader output, or hardware haptics on JVM.
