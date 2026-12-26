Status: CLAIMED 2026-12-26T14:17Z
Needs: none
Touches: app/**, monetization/**, feature/export/**, feature/settings/**, settings.gradle.kts, gradle.properties, build-logic/**, benchmark/**, scripts/phone/**
Model: Opus 5.6 · low — build and wiring work across modules, every step checked by the compiler or the phone
Chain: no
Deploy: no
Read: docs/base/clipra-guide.md#Build, docs/spec/smoothness.md#Targets

# P01 · Cosmos chạy trên điện thoại

## Goal
The imported base builds on this Windows PC and opens on the user's phone as "Cosmos" with the new icon, with no ads, no purchase screen and nothing locked. A script then tests it on the phone by itself, so the user never has to test or fill in a report.

## Fixed
- App id `app.cosmos.editor`; Kotlin packages stay.
- Ads, consent, billing and Pro are gone from code, dependencies, manifest, settings and export. Export is always clean and free. Then no Google key is needed for any build type.
- Icon files are in place already (`mipmap-*/ic_launcher*`). Every visible "Clipra" becomes "Cosmos"; the licences screen keeps crediting Clipra.
- The unmodified base built and ran on this PC and phone (clone in `C:\\dev\\clipra`, JDK 17, platform 37.0, NDK 28.2.13676358, CMake 3.22.1, Build Tools 36.0.0). This repo itself was never built since the import, so build before changing anything. Files removed at import: `design/`, `app/src/main/play/`, `scripts/plan`, `.github`. Drop code and tests that only served those.
- The PC has 15.3 GB of RAM: cap Gradle (heap, workers) in the user-level `gradle.properties`, not in the repo.
- `scripts/phone/smoke.sh` makes its own test videos (`ffmpeg` if present, else `adb shell screenrecord` or the app's test fixtures), pushes them, opens a debug-only test entry that builds a 3-clip project, then scrubs, plays and exports without touching the screen, and prints a table. Never use the user's own videos.
- The first 10 s after import are measured separately from the time when proxies are ready.

## Done when
- [ ] `./gradlew assembleDebug testDebugUnitTest :core:model:test` passes
- [ ] `grep -rniE "admob|ads\.mobile|billingclient|ump" --include=*.kts --include=*.kt --include=*.xml --include=*.toml .` finds nothing outside `docs/` and `reference/`
- [ ] the `benchmark` build is installed on the phone and a screenshot of its home screen is in `docs/perf/p01-home.png`
- [ ] `docs/perf/<phone>-<date>.md` holds the phone's model, chip, RAM, Android version and measured numbers for each row of Targets that can be measured, marked "before", made by one run of `scripts/phone/smoke.sh`
- [ ] the script exports the 3-clip project and reads the file to its end
- [ ] the Log says in plain Vietnamese, in five lines at most, what is smooth, what is not and why

## Not now
- new look, new features, speed fixes

## Log
