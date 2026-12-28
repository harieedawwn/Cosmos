# Smoothness: targets and engine rules

Test on what people edit: many short clips cut from camera files, not a few long layers. A number that looks good while the user says it lags means the test is wrong.

Numbers count only from a real phone, `benchmark` build, median of 5 runs, written to `docs/perf/<phone>-<date>.md`. The judge is the user's OPPO A38 (CPH2579): Helio G85, Mali-G52 MC2, 720 x 1612 at up to 90 Hz, Android 15. If it is smooth there it is smooth nearly everywhere.

Why the base ran at 6 to 16 fps right after importing: the preview decoded originals on the phone's one video chip while proxies were made on it. With that work held back while playing, the same ten seconds ran at 24 to 26 fps (`docs/perf/p02-switches.md`). Where each target stands: `docs/perf/p02.md`.

## Targets

| What | Target | Known starting point |
|---|---|---|
| Finger moves on the timeline | something for that time on screen in the next frame | Clipra: exact seeks only |
| Finger stops | exact frame within 100 ms, 1 layer; 150 ms, 3 layers | Trimo on a Galaxy A06: 337 / 734 ms |
| Timeline drag, fling, pinch | P95 frame inside the display interval, no gap over 50 ms | Clipra on a Galaxy S9: 5 to 11 % slow frames |
| **First 10 s after import**, proxies not ready | at least 24 fps shown | base: 6 to 7 fps |
| Tap play | picture and sound start within 150 ms | |
| Playback 1080p30, 3 video layers, 2 effects | at least 29 fps shown, sound never breaks | Clipra on a Galaxy S9: 30 fps |
| Any edit, paused or playing | **the changed picture in the preview** within 100 ms, worst 200 | P14: nothing is built for it; ms from the phone's "Số đo" |
| Playing over a cut | no gap over 70 ms | P14: no decoder opens on it; ms from the phone's "Số đo" |
| Open a project | usable within 500 ms | |
| Memory while editing | under 400 MB PSS | Clipra peaked at 466 MB in engine tests |
| 42 s of 1080p30, 3 layers, export | under 60 s, and the file plays to its end | Clipra on a Galaxy S9: 52 to 61 s |

## Rules
1. **One compositor.** Media3 runs a single blank sequence for clock, codecs and sound; `LayerCompositor` draws every layer. Never switch to Media3's multi-input video graph: it does not support seeking.
2. **Scrubbing has two stages:** a frame near the finger while it moves fast (`PreviewTuning.FAST_US` ahead of the last picture), then the exact one once it slows or stops, decoded on from there. `ScrubQueue` decides, and never shows an older picture after a newer one. The filmstrip's thumbnail as a first stage was measured and removed: 10.9 pictures a second with three layers against 9.9, and half as many real ones.
3. **Proxies are built for seeking:** H.264, short side 540 where the screen is 720 wide or RAM is under 6 GB, otherwise 720, a key frame every 8 frames, no B-frames. Edit on the proxy, export from the original. The original is usable until its proxy is ready, and **touching or playing always wins over proxy making**: the job pauses at once and resumes after 2 s of quiet. Make the part around the playhead first.
4. **At most one seek in flight.** New positions overwrite the waiting one. Start from a 120 ms floor and shorten it only if measurements allow.
5. **An edit builds nothing.** The compositor reads its timeline from `LiveTimeline` as it starts a picture, so the newest edit is in the next one, and shaders, textures and decoders stay. Only what `CompositionPlan` compares (sounds, length, size, rate) takes a new composition: after 1 s of quiet, or on Play, and with the same compositor, which Media3 then keeps. The proof is counted, not timed (`PreviewMeter`, `PreviewEditsTest`).
6. **No decoder opens on a cut.** A decoder belongs to a file and a place in it (`DecoderPool`): what goes on in the same file keeps it, a parked one is taken over, and a clip that starts within a second has its own opened and at its first frame by then (`ComingUp`), as far as the chip bears (`decodersAtOnce`), clips on screen first. While playing, a late clip shows the newest frame it has, or the picture before the cut, and never holds the others up. The numbers over the preview (Cosmos của tôi, "Số đo") say how that goes on a phone.
7. **Decode what is asked for and no more.** The layers share one video chip, so a paused layer decodes up to the wanted frame and stops (`FrameDecoder.chase`); between H.264 key frames it jumps without a flush, which costs 10 to 25 ms, more than the frame. A ring of kept frames was measured: slower in every row and more memory, removed.
8. **Decoders are a budget.** Playback owns them. Thumbnails, waveforms and proxies take leases and run one at a time, paused while the user scrubs or plays.
9. **Degrade in this order:** preview resolution 720, 540, 360, then effect sample counts, then shown frame rate. Never sound, never the timeline. Climb back one step after 3 s without a late frame. Export ignores this ladder.
10. **Heat:** listen to thermal headroom; go down one step before the system throttles, and tell the user only when an export will take noticeably longer.
11. **UI thread does layout and drawing only.** The timeline is one custom-drawn surface: state is read in the draw phase, no per-clip composables while dragging, no allocation per frame. Thumbnails come from a cache at the exact strip size. Its clips are recorded sheets one view wide that only move while scrubbing (one is recorded per frame at most; a zoom or a drag of a clip draws directly), and the time is drawn from ready digits. The main thread takes 3.6 ms a frame then (P95 7 ms); what is still late waits for the GPU, which the preview shares. A tapped project's first decoders open beside its screen and are let go of after `WARM_MS`.
12. **Shaders compile before they are needed** (when the effect list opens), and are cached.
13. **Every edit is an immutable command**; autosave writes to a temporary file and renames it.

14. **Silk is a picture, not a shader.** Backgrounds are small static bitmaps drawn once; nothing decorative animates while video plays or the timeline moves.

## Compatibility
- Android 10 and later, arm64; x86_64 in debug. Native code supports 16 KB pages.
- Codecs: ask `MediaCodecList`, never assume. Hardware first, platform software decoder as fallback, clear message if neither can read the file. 10-bit video is refused at import when no decoder lists it: the OPPO A38 has none, not even in software (`TenBitVideo`).
- Sources to keep in the test set: variable frame rate phone video, 60 fps, HEVC 10-bit HDR (tone-mapped to SDR), rotated, no sound, odd sizes, a 1 h file, photos over 40 MP.
- Failed codec, full storage, app killed in the middle of an export: each ends in a state the user can continue from.
