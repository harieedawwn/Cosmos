Status: TODO
Needs: P02, P13
Touches: core/engine/src/main/kotlin/tech/idct/clipra/core/engine/preview/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/media/DecoderTraffic.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/media/ProjectMediaResolver.kt, core/engine/src/test/**, core/engine/src/androidTest/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorPlayback.kt, app/src/smoke/**, scripts/phone/**, scripts/release/**, docs/perf/**, docs/adr/**, docs/spec/smoothness.md
Model: Opus 5.6 · high — the heart of the app, a third attempt at "it lags", threads and decoders
Chain: no
Deploy: no
Read: docs/spec/smoothness.md, docs/notes/P02.md, reference/absentmotion-6.1.0/engine/EngineThread.kt, reference/absentmotion-6.1.0/media/VideoLibrary.kt, reference/absentmotion-6.1.0/media/VideoDecoder.kt

# P14 · Máy phát sống

## Goal
The user says watching is very laggy and edits come late, while our table says 29 fps. Give the editor a preview that lives as long as the editor does: an edit changes what the next frame draws, and nothing is torn down.

## Fixed
- What the manager read in the code; check it, then use it:
  1. **Every edit rebuilds the player.** `EditorPlayback` waits 150 ms, then `PreviewPlayer.setProject` calls `setComposition`, `seekTo`, `prepare`. That makes a new `LayerCompositorProgram`, compiles its shaders again and closes every decoder; each reopens in about 60 ms.
  2. **Every cut opens a decoder on the frame that needs it.** `releaseInactive` closes the clip that ended, `sourceOf` opens the next one inside the draw. Decoders belong to a clip id, so even the two halves of one split file change decoders.
  3. **Our tests could not see either.** All smoke projects are three uncut 43 s layers; `edit_ms` ends at the first UI frame after the tap, not at the picture in the preview.
- **Measure first**, on what people edit: a project of 14 clips of 1 to 4 s cut from three files, a title, a photo, music; files like a phone camera makes (1080p30 and 1080p60, H.264 and HEVC 8-bit, about 17 Mbit/s, a key frame a second), before and after their proxies exist. New rows: edit to changed picture (split, delete, undo, trim, move, colour, while paused and while playing), longest gap at a cut, play right after an edit, dragging across cuts. Record "before" with 0.1.4.
- **Then build it** behind the public API of `PreviewPlayer`:
  - one GL thread with its own EGL surface for the life of the editor. The drawing part of `LayerCompositorProgram` becomes a plain class used by it, by export and by stills: still one compositor. Media3 keeps export.
  - a new project is a new `RenderTimeline` handed over between two frames; the newest wins. Shaders, targets, textures and decoders stay. No waiting for edits to settle.
  - decoders belong to a file and a place in it, not to a clip: what follows on in the same file goes on with the same one. Clips that start within a second are opened and brought to their first frame beforehand; a few stay parked. The budget of the phone's video chip holds, playing comes first.
  - playing late: show the newest decoded frame and go on, never stand still. The reference's `wayTo`, `lateAt` and lead time do this.
  - the clock is behind a small interface: system time at first; P15's sound once it is on `main`, which this phase then wires in. `CompositionPlayer` and `CanvasClips` leave the preview at the end.
- Adapt, don't transplant: no FFamp, no Skia, no scene XML. Adapted files keep the author line; add `docs/third-party.md`, `NOTICE` and the credit line in the app's licence screen.
- An old and a new path side by side only while building. When the new one wins, the old one goes, in this phase.
- The phone is yours: `scripts/phone/free.sh` first, Cosmos Test only. Push after each part that works. Hand over one numbered APK at the end.

## Done when
- [ ] on the OPPO, median of 5: an edit shows in the preview within 100 ms, worst 200, paused and playing; playing goes on through an edit
- [ ] 14 clips play without a gap over 70 ms at any cut, at least 28 fps, also in the first ten seconds after import
- [ ] a drag across cuts shows at least 15 new pictures a second; the older rows of `docs/perf/p02.md` are not worse by over 5 %
- [ ] tests: WHEN two edits arrive between frames THE SYSTEM SHALL draw only the newest; a split keeps the decoder; decoders are let go on leaving; the surface can go and come back; a decoder that dies is replaced without the player stopping
- [ ] the compositor's golden tests pass unchanged on the phone; one exported file equals the one before by `tools/imgdiff.py` on three frames
- [ ] 10 minutes of playing, editing and dragging by script: no crash, no black picture, memory under 400 MB
- [ ] an ADR in place of 0001's preview part, `docs/perf/p14.md`, notes, and the user's `Cosmos` updated once with what feels different
- [ ] a number still missed has the trace that shows why

## Not now
- new effects, UI changes, sound itself (P15)

## Log
