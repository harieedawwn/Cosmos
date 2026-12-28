# Cosmos

Android video editor for people who edit on a phone. Goal, in this order: **never lags, never loses work, obvious at first touch, beautiful.** One project, two sides: **Edit** (cutting, like CapCut) and **Effect** (motion with keyframes, like Alight Motion). No account, no watermark, everything on the device.

The app is `studio/`: the engine, project model and editor logic of AbsentMotion 6.1.0 (Apache-2.0), with Cosmos's own interface on top. The engine is the part the user loves for its smoothness. **The interface is ours and must not look like AbsentMotion or Alight Motion.** `old/` is the previous app: read it for ideas (petal menu, precision pad, main track), never build or change it.

## Where things are
- `docs/DESIGN.md` + `docs/ref/`: taste, material, layout, motion, words. **Read before any change someone can see.**
- `docs/spec/product.md`: what each side does, what stays, what goes.
- `docs/phases/`: the work. `docs/EXECUTOR.md`: how to do one phase. `docs/notes/P##.md`: your notes.
- `studio/shared/cpp`: engine (C++, Skia). `studio/shared/kotlin/app/absentmotion/`: `engine media audio model editor export library effects ai` are logic, `ui` is interface. `studio/android`: Android parts. The package name `app.absentmotion` stays; the app id is `app.cosmos.studio`.
- Colours come only from `ui/theme/Am.kt`, movement only from `ui/theme/Motion.kt`, words only from `studio/shared/res/values` and `values-vi`.

## Commands (run in `studio/`; on Windows `gradlew.bat`)
- Compile: `./gradlew :app:compileFossDebugKotlin`. Kotlin warnings are errors.
- Tests: `./gradlew :app:testFossDebugUnitTest --tests "app.absentmotion.<Class>"`; all of them once at the end.
- APK: only GitHub builds it (Skia does not build on Windows). Put `[apk]` in the commit message, or press Run workflow on "Studio". Runs: https://github.com/harieedawwn/cosmos/actions. With `gh` logged in: `gh run list`, `gh run view <id> --log-failed`.
- Every push to `main` that touches `studio/` is compiled and tested there. Leave `main` green.

## Hard rules
- **Do not change** `studio/shared/cpp`, `engine/`, `media/`, `audio/`, `model/`, `editor/`, `export/` unless the phase names the file. New behaviour goes in a new file that calls them. If the interface seems to need an engine change, look first for the call the existing screen already uses.
- Interface work never runs per frame on the main thread: read the playhead inside a draw or layout block, no allocation while something moves, pictures are decoded elsewhere.
- Old saved projects always open. A new saved field is optional and has a default.
- Licences: Apache-2.0, MIT, BSD, ISC, Zlib, OFL; LGPL only as its own `.so`, as now. No GPL. Never delete `LICENSE`, `NOTICE`, `THIRD_PARTY_NOTICES.md` or the "Based on AbsentMotion" line in the About screen.
- No secrets, keystores or APKs in git. Push plain git to `main`; no branches, no force-push; `git pull --rebase` first.
- The user has no cable to the phone. He installs the APK himself. Never ask him to test, measure or fill in a report; ask at most for a look.
- Every APK he gets has a new `versionName` and `versionCode` in `studio/version.properties` and Vietnamese lines in `docs/WHATSNEW.md`.
- One idea per file, about 300 lines. When you touch a longer file, move your part out first, unchanged, in its own commit.
- Say only what you checked. "Should work" is not done.
- Talk to the user in Vietnamese, short, tables for comparisons.

If the user's whole message is `chạy`, `tiếp` or `run`, follow `docs/EXECUTOR.md`.
