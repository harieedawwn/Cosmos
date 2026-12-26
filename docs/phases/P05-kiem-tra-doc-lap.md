Status: TODO
Needs: P02, P03, P04
Touches: app/**, core/**, feature/**, ml/**, benchmark/**, docs/**
Model: Opus 5.6 · low — fresh eyes that find and prove bugs; run in a new session
Chain: no
Deploy: no
Read: docs/spec/product.md, docs/spec/smoothness.md

# P05 · Kiểm tra độc lập

## Goal
Someone who did not build it proves the first version can be trusted with a real video.

## Fixed
Report only gaps against the specs, missing edge cases, crashes, data loss and missed numbers, each with the command output that proves it. Skip style. Then fix them.

## Done when
- [ ] a scripted run on the phone: import 5 clips, split, reorder, speed, text with keyframes, music, transition, filter, export 1080p and 4K, with no crash or ANR in logcat
- [ ] the app is killed at 10 random moments during editing and twice during export: the project opens each time with everything but the last gesture
- [ ] full storage, a deleted source file, a call during export and rotation each end in a state the user can continue from
- [ ] every row of Targets is measured again and the table says met or missed
- [ ] a signed-for-testing APK path and a short Vietnamese test list for the user are in the Log

## Not now
- new features

## Log
