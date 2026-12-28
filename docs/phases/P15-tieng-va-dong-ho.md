Status: TODO
Needs: P02, P13
Touches: core/engine/src/main/kotlin/tech/idct/clipra/core/engine/sound/**, core/engine/src/test/kotlin/tech/idct/clipra/core/engine/sound/**, docs/third-party.md, NOTICE
Model: Opus 5.6 · medium — real-time audio and a clock, provable with tests on the JVM
Chain: no
Deploy: no
Read: docs/phases/P14-may-phat-song.md, reference/absentmotion-6.1.0/audio/AudioEngine.kt, reference/absentmotion-6.1.0/audio/LayerStream.kt

# P15 · Tiếng và đồng hồ cho máy phát sống

## Goal
The preview P14 builds gets its own sound: it starts at once, goes on through an edit, and tells the picture what time it is.

## Fixed
- P14 replaces Media3's `CompositionPlayer` in the preview because every edit rebuilt it. This is the sound half, in a new package `sound`, used by nothing else until P14 wires it in.
- What it offers: `setTimeline(RenderTimeline)` at any time, playing or not · `play(fromUs)`, `pause()`, `release()` · `positionUs()`, smooth, never backwards, from what the speaker really plays · volume for all. The first commit is this interface with a silent implementation, so P14 can build on it at once.
- Adapt the reference: `LayerStream` (decoded ahead per clip), `Resampler`, `PitchVocoder`, `LiveMix` and `AudioClock`, with their tests. `MediaExtractor` and `MediaCodec` only, no FFamp. Keep the author line, `NOTICE` and `docs/third-party.md`.
- It must sound like the export: the same volume and its keyframes, fades, normalising, ducking, speed and ramps with pitch kept, reversed and cleaned sounds. `CompositionFactory.audioSequence` and `ClipGain` say what counts; share their code instead of writing it twice.
- Two pieces of one file that follow on after a split play without a click or a gap.
- Headphones pulled out, a call, another app's music: it stops as it should. A sound that can't be read is silent, and the clock runs on.
- P14 owns the phone, `preview/**` and `render/**`. Use JVM tests and the emulator; ask in the notes.

## Done when
- [ ] tests with made-up sounds: samples across a split equal the unsplit sound; volume keyframes, fades and ducking equal `ClipGain`; an edit while playing leaves no gap; the clock never goes back and stays within 20 ms over 10 minutes
- [ ] mixing 6 sounds allocates nothing per block
- [ ] on the emulator: starts within 150 ms from ready, plays a cut project to its end
- [ ] `scripts/check.sh` passes, `docs/notes/P15.md` is filled in with how P14 uses it

## Not now
- new sound effects, the export's sound path, UI

## Log
