Status: DONE
Needs: P07
Touches: core/engine/src/main/kotlin/tech/idct/clipra/core/engine/preview/**, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/media/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/track/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/timeline/**, core/engine/src/test/**
Model: Opus 5.6 · medium — decoders and per-frame work, without the phone to lean on
Chain: no
Deploy: no
Read: docs/spec/smoothness.md, docs/notes/P02.md, docs/perf/p02.md

# P12 · Tua mượt, phần 2 (không cần điện thoại)

## Goal
The code for what P02 measured as missing is ready, so that one session with the phone can measure it, keep what helps and be done.

## Fixed
- Worst first: the timeline drops frames while scrubbing (53 % late, 8 to 13 ms of main thread per frame) · 9.9 new pictures a second with 3 layers · 226 ms to the exact frame with 3 layers · a project opens in 931 ms.
- Timeline: nothing recomposes while the finger moves, no allocation per frame, waveforms and filmstrips drawn from ready pictures. Prove it with counts and allocations in JVM tests; the numbers are not milliseconds of a phone, so claim none.
- Stage (a) of scrubbing: the nearest filmstrip picture at once, replaced by the real frame.
- Opening: the layers' decoders start when the project is tapped, beside the first composition.
- Each change is its own commit behind its own switch in `PreviewTuning`, off by default. `scripts/phone/p02.sh` measures them on and off in one run when the phone is back.
- The phone is off limits. P10 owns the compositor and keyframes, P11 the shaders and tools.

## Done when
- [x] tests: a thumbnail never covers a newer real frame; warmed decoders are let go when the project isn't opened; counts before and after for a timeline drag
- [x] switches, script and an exact phone list in `docs/notes/P12.md`
- [x] `scripts/check.sh` passes

## Not now
- turning anything on by default without a phone number

## Log
- 2026-12-27: four switches in `PreviewTuning`, all off: Sheets, Clock, Strips, Warm; one commit each.
- JVM counts per frame of a timeline drag: 124 to 3 drawing commands, 696 to 128 bytes; the clock composes 0 times instead of 6.
- Tests: `ScrubQueueTest`, `StripStoreTest`, `WarmDecodersTest`, `TimelineCostTest` (also compares the pixels), `PhoneTimelineTest`.
- Played on the emulator with all off and all on: no crash or GL error, warmed decoders are taken over. No speed is claimed.
- `scripts/phone/p02.sh --switches` measures each on and off; its script was only tried on made-up numbers. The phone list is in `docs/notes/P12.md`.
- `scripts/check.sh` passed at the end; before that it once ran out of time and once failed `EditorMissingMediaTest` on a busy PC (passes alone).
- Not solved: `EditorViewModel.seek` still copies state for each move (P10's file).
