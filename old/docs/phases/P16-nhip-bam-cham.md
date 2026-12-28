Status: TODO
Needs: P14
Touches: core/model/src/main/kotlin/tech/idct/clipra/core/model/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/media/**, ml/vision/**, feature/audio/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/beat/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/track/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/follow/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/SpeedPanel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/EditorPanel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/tools/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorViewModel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorPanelActions.kt, feature/editor/src/main/res/**, core/engine/src/androidTest/**, docs/third-party.md, NOTICE
Model: Opus 5.6 · medium — three features across model, native code and GL, in one session to save quota
Chain: no
Deploy: no
Read: docs/spec/product.md, reference/absentmotion-6.1.0/tracking/MotionTrack.kt, reference/absentmotion-6.1.0/tracking/tracker.h, reference/absentmotion-6.1.0/slowmo/interpolation.h

# P16 · Theo nhịp, bám theo, chậm mượt

## Goal
Three tools people open CapCut and Alight Motion for: cuts that land on the music, a title that sticks to something moving, slow motion that isn't choppy. Each is one obvious button.

## Fixed
- In this order, each finished, pushed and usable alone. When quota runs short, stop after a whole one and write PARTIAL.
- The author of AbsentMotion lets the user take its features, not its interface. Screens are ours, from what `docs/DESIGN.md` and the existing panels have. Its `NOTICE` rule holds: one credit line in the licence screen (P14 adds it), adapted files listed in `docs/third-party.md`.
- **1 · Theo nhịp.** The beat finder, the marks and snapping to them exist already, hidden as a switch in the sound screen. Add on a chosen sound: "Cắt theo nhịp" with every 1, 2, 4 or 8 beats. Each clip of the main track ends on the next such beat, without changing the order; a clip with too little left stays as long as it can be, and the next one catches the beat again. One undo step. No steady beat found: say so and change nothing.
- **2 · Bám theo.** On a title, shape or photo: "Bám theo", then a point to put on the video below, with a loupe under the finger; optionally a second point for size and turning. Tracks both ways from the playhead over the time the layer is shown, and writes ordinary, editable position (scale, rotation) keyframes, thinned so that they can still be edited by hand. Progress that can be stopped keeps what was found. When it loses the point it stops there and says when. The tracker is `reference/.../tracking` (C++ without other libraries, its own small model); frames come from the proxy at about 640 pixels. Clip speed, trim, crop and the video's own keyframes count.
- **3 · Chậm mượt.** A switch in Tốc độ, for clips slower than normal. In-between frames from optical flow on the GPU, made into a file beforehand as `ReversedVideos` does: the preview plays as before until it is ready, then takes it by itself. Port the shaders of `interpolation.cpp` (Skia, with `between.h`) to our GLES passes; no Skia, no RIFE. Up to four times as many frames, long side 1080 at most. Where the flow is not to be trusted, or at a hard cut, take the nearer frame, never a smear.
- One file per tool plus one line in its registry; `EditorViewModel` gets no logic, only the call. Words in both languages, plain ones.
- None of this may cost the preview a frame: work runs in the background, gives way while playing, and leaves P14's counts at 0.
- Building in the cloud and through Actions: as P14's phase and `AGENTS.md` say.

## Done when
- [ ] beats: tests with made-up beats for each choice, too short clips, speed, sound that starts late, undo; a sound without a beat changes nothing
- [ ] tracking: on a made-up video of a moving, growing, turning pattern the error stays under 1 % of the picture's width; a trimmed clip at double speed too; stopping midway keeps the found part
- [ ] slow motion: on a made-up video of a moving shape the in-between frames are nearer to the true ones than a repeat and than a blend; a hard cut makes no mixed frame; length and sound are unchanged; export uses the file
- [ ] each tool by touches in a UI test, and one sheet of the three screens in `docs/ref/p16-tools.png`, looked at by the critic once
- [ ] projects from before open; the P14 count tests still pass
- [ ] Actions is green, `version.txt` raised, `docs/WHATSNEW.md` written, the last commit says `[apk]`, notes name what only a real phone can show

## Not now
- following a face or a whole object, AI slow motion, effects moved by the beat, reading AbsentMotion's effects

## Log
