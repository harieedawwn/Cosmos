Status: PARTIAL
Needs: P01
Touches: app/build.gradle.kts, app/src/smoke/**, app/src/benchmark/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/media/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/preview/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoFrameSource.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoFrameDrawer.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoStills.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/PauseGate.kt, benchmark/**, scripts/phone/**
Model: Opus 5.6 · medium — the core of the product: concurrency, decoders and real measurements
Chain: no
Deploy: no
Read: docs/spec/smoothness.md, docs/adr/0001-media-engine.md, reference/trimo/, reference/clearcut/CodecInstanceBudget.kt, reference/absentmotion-4.4.1/PreviewCache.kt

# P02 · Tua và phát không khựng

## Goal
On the OPPO A38, dragging the timeline feels glued to the finger, playback holds its rate with three layers, and the app is already smooth in the first seconds after import.

## Fixed
- **The code is written and off; this round is about the phone.** Order:
  1. Two apps side by side: `Cosmos` (`app.cosmos.editor`, speed of the benchmark build, no test entry) for the user to play with, and `Cosmos Test` (`app.cosmos.editor.test`, its own name, a grey icon) that scripts drive. Tests never touch the user's app or projects. Build both, install both in one go, and tell the user at once: "Cosmos để cậu bấm thử, Cosmos Test là của mình".
  2. The user holds the phone at first. `scripts/phone/free.sh` answers whether it is free: connected, unlocked, `Cosmos` not in front and no touch for 3 minutes. While it is not free, work on what needs no phone; check again between pieces. Never take the phone from someone's hands, never change its settings without putting them back.
  3. When free: `scripts/phone/p02.sh` against `Cosmos Test`, then the steps in the Log. It continues where it stopped if the user takes the phone again.
  4. After the good switches are on: update the user's `Cosmos` once, and say what should feel different.
- `PreviewTuning` gets `quality` (Auto, Sharp, Light) as public API within the first commit: P07 puts it in the settings. Auto follows the ladder, Sharp keeps 720, Light starts at 360.
- Measured before (`docs/perf/oppo-cph2579-2026-12-26.md`), worst first: 4.8 fps in the first 10 s after import · the preview stands still while the finger drags, then 747 ms (1 layer) or 964 ms (3) to the exact frame · timeline P95 33.7 ms · project opens in 1790 ms · playback 27.6 fps. Go in this order; push after each one that improves.
- Two other sessions change the UI meanwhile (P05 owns `feature/editor`, P06 owns `app` and home). Timeline drawing cost: measure and write it to P05's side as `CẦN P05` with the trace, unless the cause is in the engine.
- `./gradlew installBenchmark` needs a tap from the user each time: collect several changes per install. At the end run the `THỬ TRÊN MÁY` lines from the other notes files.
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
