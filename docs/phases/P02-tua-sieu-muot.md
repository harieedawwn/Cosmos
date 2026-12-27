Status: CLAIMED 2026-12-27T06:41Z
Needs: P12
Touches: app/build.gradle.kts, app/src/smoke/**, app/src/benchmark/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/media/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/preview/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoFrameSource.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoFrameDrawer.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoStills.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/PauseGate.kt, benchmark/**, scripts/phone/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/track/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorPlayback.kt, docs/perf/**
Model: Opus 5.6 · medium — the core of the product: concurrency, decoders and real measurements
Chain: no
Deploy: no
Read: docs/spec/smoothness.md, docs/perf/p02.md, docs/notes/P12.md

# P02 · Tua và phát không khựng

## Goal
On the OPPO A38, dragging the timeline feels glued to the finger, playback holds its rate with three layers, and the app is already smooth in the first seconds after import.

## Fixed
- **The code is written; this round is the phone.** The user connected it again on 2026-12-27. Order:
  1. The user's app first: `scripts/release/apk.sh` makes 0.1.3 (P10's keyframes are in it), commit the number, and `scripts/phone/install.sh` puts it and Cosmos Test on the phone. Before it starts, tell the user in one line that the phone will ask for two taps. Then he can play while the rest waits.
  2. `scripts/phone/free.sh` answers whether the phone is free. While it is not, wait or work on what needs no phone. Never take it from someone's hands; put back every setting changed.
  3. When free: `scripts/phone/p02.sh --switches`, then decide each switch by the list in `docs/notes/P12.md`. A switch that helps becomes the only path; one that doesn't is deleted with its code.
  4. Still late while dragging the timeline: `EditorViewModel.seek` copies the whole state and `LoadPictures` listens to the position (P12's note). Fix it if the trace agrees.
  5. The `THỬ TRÊN MÁY` lines of P05 to P08 and P10 to P12, on Cosmos Test, with keyframes first: title, video and volume, by real touches, then exported and the exported file looked at. The user said they didn't work; a green test is not enough here.
  6. If anything the user can feel got better: a new number, installed once more, one line on what is different.
- Two rounds of changes at most for a number still missed; then the evidence of what limits it, and DONE. P13 changes tools and panels at the same time and doesn't use the phone.
- `PreviewTuning` gets `quality` (Auto, Sharp, Light) as public API within the first commit: P07 puts it in the settings. Auto follows the ladder, Sharp keeps 720, Light starts at 360.
- Measured before (`docs/perf/oppo-cph2579-2026-12-26.md`), worst first: 4.8 fps in the first 10 s after import · the preview stands still while the finger drags, then 747 ms (1 layer) or 964 ms (3) to the exact frame · timeline P95 33.7 ms · project opens in 1790 ms · playback 27.6 fps. Go in this order; push after each one that improves.
- `docs/spec/smoothness.md` is the contract: three-stage scrubbing, proxies with a key frame every 8 frames, one seek in flight, look-ahead ring, decoder leases, degrade ladder, heat.
- First find out why the base shows 6 to 7 fps right after import (suspect: preview decoding originals while proxies are encoded). Prove it with a trace, then fix it. This is what the user felt first.
- Public API used by `feature/editor` stays source compatible; another session is rewriting that UI now. Add, don't rename.
- Measure first: add a benchmark for "finger stops to exact frame" (1 layer and 3 layers) and for playback rate, record "before", then change one thing at a time and keep it only if a number improves.
- This phase owns the phone. Other sessions don't install on it.

## Done when
- [x] benchmarks print settle time, shown frame rate, late timeline frames and peak PSS, and run through `scripts/phone/smoke.sh`
- [x] on the user's phone: settle at most 100 ms with 1 layer and 150 ms with 3; playback at least 29 fps; or, for a number still missed, the Perfetto evidence of what limits it and the next idea
- [x] first 10 s after importing three 1080p videos: at least 24 fps shown while proxies are still being made
- [x] unit tests cover: WHEN positions arrive faster than decoding THE SYSTEM SHALL show the newest and never an older one after it; WHEN the app needs a decoder and none is free THE SYSTEM SHALL pause background work and never fail playback
- [ ] every file type in the Compatibility test set plays, scrubs and exports, listed in `docs/perf/compat.md`
- [ ] scrubbing shows at least 15 new pictures a second while the finger moves
- [ ] a project opens to its first picture within 700 ms
- [x] before and after table in `docs/perf/`

## Not now
- new effects, visual changes, export speed beyond the target

## Log
- 2026-12-27, PARTIAL, measured on the OPPO (`docs/perf/p02.md`). Met: first 10 s 24.3 fps, exact frame 93 ms with 1 layer, playback 29.4 fps, memory, export.
- Missed: scrub 13 and 9.9 new pictures/s with 1 and 3 layers (target 15), exact frame 226 ms with 3 layers (150), project opens in 931 ms (700), tap play 163 ms (150). Runs of the same APK vary a lot (`docs/notes/P02.md`).
- The cause of the slow seconds after import: proxies made on the one video chip the preview decodes with. Holding them back alone took 16.3 to 26.1 fps.
- Kept for good: Background, Proxies, Redraw, Together, OpenAtOnce, Ladder. Ring deleted, slower. New: `FrameDecoder.chase` decodes up to the wanted frame only.
- Compatibility: 7 of 8 files play, scrub and export; 10-bit HEVC is refused at import, the phone has no decoder for it. Dragging an original without a proxy shows only 2 to 3 pictures.
- Moving the video code out of `LayerCompositor` is in the same commit as the change, not one of its own.
- Left: 1. stage (a) of scrubbing, cached thumbnails; 2. open the layers' decoders when a project is tapped; 3. measure again; 4. the `THỬ TRÊN MÁY` lines of P05 to P08, none of them run yet; 5. tick, DONE.
- 2026-12-27, manager: the code of Left 1 and 2 goes to P12. What stays here is only for when the user gives the phone back: measure, the `THỬ TRÊN MÁY` lines, DONE.
- 2026-12-27, manager: phone is back, P12's switches are in. Open again.
