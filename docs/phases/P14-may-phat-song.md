Status: DONE
Needs: P02, P13
Touches: core/engine/src/main/kotlin/tech/idct/clipra/core/engine/preview/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/media/DecoderTraffic.kt, core/engine/src/test/**, core/engine/src/androidTest/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorPlayback.kt, feature/settings/**, docs/adr/**, docs/spec/smoothness.md
Model: Opus 5.6 · medium — threads and decoders at the heart of the app, but the causes and the shape are given
Chain: no
Deploy: no
Read: docs/spec/smoothness.md, reference/absentmotion-6.1.0/media/VideoLibrary.kt, reference/absentmotion-6.1.0/engine/EngineThread.kt

# P14 · Sửa là thấy, qua chỗ cắt không khựng

## Goal
The user says watching is very laggy and edits come late. After this an edit shows in the next frame, and playing goes over cuts as if they weren't there. One session, in the cloud, no phone, little quota left: the largest gain for the least change.

## Fixed
- Causes the manager read in the code; check them first:
  1. **Every edit rebuilds the player.** `EditorPlayback` waits 150 ms, then `PreviewPlayer.setProject` calls `setComposition`, `seekTo`, `prepare`: a new `LayerCompositorProgram`, its shaders compiled again, every decoder closed and opened (about 60 ms each).
  2. **Every cut opens a decoder on the frame that needs it.** `releaseInactive` closes the clip that ended, `sourceOf` opens the next inside the draw. Decoders belong to a clip id, so two halves of one split file change decoders too.
  3. No test had cuts, and `edit_ms` ended at the first UI frame, not at the picture.
- **Media3 stays the player, the clock and the sound.** No player or mixer of our own in this phase: too much to prove without a phone. In this order, pushed one by one:
  1. *Swap.* The compositor reads its `RenderTimeline` from a holder. An edit puts the new one there between two frames, the newest wins, and the paused picture is redrawn (`experimentalRedrawLastFrame`, as scrubbing does). Shaders, targets, textures and decoders stay. No 150 ms.
  2. *Rebuild only for sound.* `setComposition` runs only when what `CompositionFactory` makes would differ (sounds, their times, length, frame rate, size): after a second of quiet, or at once on play. The picture stays up meanwhile. Moving, colour, text, keyframes, layers without sound never rebuild. Keep the GL state and decoders over a rebuild if Media3 lets the context live; if not, say so in the Log.
  3. *Cuts.* A decoder belongs to a file and a place in it: what follows on in the same file keeps it, a new clip of the same file may take a parked one. Clips that start within a second are opened and brought to their first frame beforehand. At most what the phone's chip bears (`VideoDecoders`), playing first.
  4. *Late.* While playing, a late clip shows its newest decoded frame and goes on; it never holds the others up.
- Prove it with **counts, which are the same on any machine**: compositions built, shaders compiled, decoders opened inside a draw. Milliseconds from an emulator say nothing.
- *The phone tells by itself.* No cable any more. A switch "Số đo" in Settings, off by default, shows two lines over the preview: frames a second, last edit to picture, worst gap at a cut, decoders opened late, proxies ready or not. A screenshot from the user is then a measurement.
- Adapted code keeps `NOTICE`, a line in `docs/third-party.md` and one credit line in the licence screen.
- **Working in the cloud:** the VM may not reach `dl.google.com`. If it does, install the command line tools, platform and build tools under `~/android-sdk` first, set `ANDROID_HOME` and build there (`:core:engine:testDebugUnitTest` first, the whole app once). If not, write carefully, push, and let GitHub Actions compile and test (`.github/workflows/android.yml`; read runs with `gh api repos/harieedawwn/cosmos/actions/runs` and the job's log). Device tests: `[emulator tech.idct…TheTest]` in the commit message. While a run goes, prepare the next piece; don't poll more than every few minutes. `main` may be red between your own pushes, never at the end.

## Done when
- [x] tests: a colour, move, text or keyframe edit builds 0 compositions, compiles 0 shaders, opens 0 decoders; a split opens 0; two edits between two frames draw only the newer; a sound edit rebuilds once, after quiet or on play
- [x] test on the emulator: 14 clips cut from three files play to the end with 0 decoders opened inside a draw, and the picture at each cut is the right one
- [x] scrubbing, looping, undo during playback, leaving and coming back, and export behave as before; the compositor's golden tests are unchanged
- [x] a decoder that dies is replaced and the others go on
- [x] "Số đo" shows real numbers; its words are in both languages
- [x] `ExportScreenRestoreTest`: `moveThePlayhead` leaves the clock at 0:00.0 on Linux, both times it ran (two tests; everything else passes there). Cause found and fixed
- [x] Actions is green, `version.txt` is raised, `docs/WHATSNEW.md` has the lines, and the last commit says `[apk]`

## Not now
- our own player and sound clock: only if "Số đo" shows on the phone that Media3 is what is still slow
- new features, effects, looks

## Log
- An edit swaps the compositor's timeline (`LiveTimeline`); a composition is built only when `CompositionPlan` differs, after 1 s of quiet or on Play. Media3 1.11.1 lets the GL context live over `setComposition`, so one `LayerCompositor` keeps shaders and decoders; not over another preview size or frame rate.
- Decoders belong to files (`DecoderPool`, `Reel`), are opened a second ahead (`ComingUp`), and a late clip never blocks while playing. ADR 0011.
- Proven on the Actions emulator: `PreviewEditsTest`, `PreviewCutsTest` and all of `render` (goldens, sound). Counts only; no milliseconds from a phone yet.
- Not run on the emulator: the `export` and `budget` packages; the export's path was covered by the `render` tests that export. "Số đo" was tested with made-up readings and its counting on its own, not looked at in the running app.
- `ExportScreenRestoreTest`: the test read the time before it was told (300 ms after the playhead stands); it waits now.
- 0.1.5 had a black frame when a decoder died on a cut, found by the emulator; 0.1.6 is the one to install.
