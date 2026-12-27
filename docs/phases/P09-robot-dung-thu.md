Status: TODO
Needs: P02, P10, P11, P12
Touches: app/**, core/**, feature/**, ml/**, benchmark/**, scripts/**, docs/**
Model: Opus 5.6 · low — fresh eyes that find and prove bugs on the phone; a new session, not the builder's
Chain: no
Deploy: no
Read: docs/spec/product.md, docs/spec/smoothness.md, docs/INBOX.md

# P09 · Robot dùng thử như người thật

## Goal
Someone who did not build it proves on the OPPO that a real video can be made from start to end, and fixes what breaks.

## Fixed
- Drives `Cosmos Test` only, when `scripts/phone/free.sh` says the phone is free. Own test videos, never the user's.
- Report only gaps against the specs, crashes, data loss, missed numbers and awkward steps, each with the output or picture that proves it. Then fix them, worst first.
- First `scripts/feedback/pull.sh`: the user's own notes come before anything the robot finds.

## Done when
- [ ] a scripted run by real touches, a screenshot after each step on one sheet: new project, 5 clips, split, reorder, speed, layer, title with keyframes in Effect, back to Edit, music, sound from a video, Mờ dần, auto colour, arrange the tools, export 1080p and 4K; no crash or freeze in the log
- [ ] every `THỬ TRÊN MÁY` line in `docs/notes/` answered
- [ ] 10 minutes of random touches in the editor without a crash
- [ ] the app is killed at 10 random moments and twice during export: the project opens with everything but the last gesture
- [ ] full storage, a deleted source file, rotation and half screen each end in a state the user can continue from
- [ ] every row of Targets is measured again; missed ones have a cause and a next step
- [ ] `scripts/check.sh --full` passes; the user's `Cosmos` is updated once

## Not now
- new features

## Log
