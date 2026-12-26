Status: PARTIAL
Needs: P01
Touches: core/engine/src/main/kotlin/tech/idct/clipra/core/engine/media/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/preview/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoFrameSource.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoFrameDrawer.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/VideoStills.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/PauseGate.kt, benchmark/**, scripts/phone/**
Model: Opus 5.6 · medium — the core of the product: concurrency, decoders and real measurements
Chain: no
Deploy: no
Read: docs/spec/smoothness.md, docs/adr/0001-media-engine.md, reference/trimo/, reference/clearcut/CodecInstanceBudget.kt, reference/absentmotion-4.4.1/PreviewCache.kt

# P02 · Tua và phát không khựng

## Goal
On the OPPO A38, dragging the timeline feels glued to the finger, playback holds its rate with three layers, and the app is already smooth in the first seconds after import.

## Fixed
- Measured before (`docs/perf/oppo-cph2579-2026-12-26.md`), worst first: 4.8 fps in the first 10 s after import · the preview stands still while the finger drags, then 747 ms (1 layer) or 964 ms (3) to the exact frame · timeline P95 33.7 ms · project opens in 1790 ms · playback 27.6 fps. Go in this order; push after each one that improves.
- Two other sessions change the UI meanwhile (P05 owns `feature/editor`, P06 owns `app` and home). Timeline drawing cost: measure and write it to P05's side as `CẦN P05` with the trace, unless the cause is in the engine.
- `./gradlew installBenchmark` needs a tap from the user each time: collect several changes per install. At the end run the `THỬ TRÊN MÁY` lines from the other notes files.
- `docs/spec/smoothness.md` is the contract: three-stage scrubbing, proxies with a key frame every 8 frames, one seek in flight, look-ahead ring, decoder leases, degrade ladder, heat.
- First find out why the base shows 6 to 7 fps right after import (suspect: preview decoding originals while proxies are encoded). Prove it with a trace, then fix it. This is what the user felt first.
- Public API used by `feature/editor` stays source compatible; another session is rewriting that UI now. Add, don't rename.
- Measure first: add a benchmark for "finger stops to exact frame" (1 layer and 3 layers) and for playback rate, record "before", then change one thing at a time and keep it only if a number improves.
- This phase owns the phone. Other sessions don't install on it.

## Done when
- [ ] benchmarks print settle time, shown frame rate, late timeline frames and peak PSS, and run through `scripts/phone/smoke.sh`
- [ ] on the user's phone: settle at most 100 ms with 1 layer and 150 ms with 3; playback at least 29 fps; or, for a number still missed, the Perfetto evidence of what limits it and the next idea
- [ ] first 10 s after importing three 1080p videos: at least 24 fps shown while proxies are still being made
- [x] unit tests cover: WHEN positions arrive faster than decoding THE SYSTEM SHALL show the newest and never an older one after it; WHEN the app needs a decoder and none is free THE SYSTEM SHALL pause background work and never fail playback
- [ ] every file type in the Compatibility test set plays, scrubs and exports, listed in `docs/perf/compat.md`
- [ ] scrubbing shows at least 15 new pictures a second while the finger moves
- [ ] a project opens to its first picture within 700 ms
- [ ] before and after table in `docs/perf/`

## Not now
- new effects, visual changes, export speed beyond the target

## Log
- 2026-12-27, PARTIAL: the phone was away. Nothing was measured or run on a device; no speed gain is claimed.
- One commit per change, each behind a switch in `PreviewTuning.kt`, all off by default: Background, Proxies, Redraw, Together, Ring, OpenAtOnce, Ladder. GL code (Redraw, Ring) is compiled, never drawn on a device.
- The cause of the slow seconds after import is still a suspicion; `before-import-trace` is there to prove it.
- Left, in order: 1. plug in and unlock the OPPO; 2. if `app/build/outputs/apk/benchmark/app-benchmark.apk` is missing, `./gradlew --max-workers=2 :app:assembleBenchmark`; 3. `scripts/phone/p02.sh`, tap Install once (a rerun continues); 4. read `docs/perf/p02.md`, `docs/perf/compat.md` and `app/build/smoke/p02/*-trace.md`; 5. turn on by default what improves a number and draws right, delete the other switches with their code; 6. run the `THỬ TRÊN MÁY` lines of the other notes; 7. tick, DONE.
