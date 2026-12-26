Status: TODO
Needs: none
Touches: app/**, monetization/**, feature/export/**, feature/settings/**, settings.gradle.kts, gradle.properties, build-logic/**
Model: Opus 5.6 · low — build and wiring work across modules, every step checked by the compiler or the phone
Chain: no
Deploy: no
Read: docs/base/clipra-guide.md#Build, docs/spec/smoothness.md#Targets

# P01 · Cosmos chạy trên điện thoại

## Goal
The imported base builds on this Windows PC and opens on the user's phone as "Cosmos" with the new icon, with no ads, no purchase screen and nothing locked. Then we know where it already stutters.

## Fixed
- App id `app.cosmos.editor`; Kotlin packages stay.
- Ads, consent, billing and Pro are gone from code, dependencies, manifest, settings and export. Export is always clean and free. Then no Google key is needed for any build type.
- Icon files are in place already (`mipmap-*/ic_launcher*`). Every visible "Clipra" becomes "Cosmos"; the licences screen keeps crediting Clipra.
- Nothing was built since the import, so start by building before changing anything. Files removed at import: `design/`, `app/src/main/play/`, `scripts/plan`, `.github`. Drop code and tests that only served those.
- RAM: if this PC has 16 GB or less, cap Gradle (heap, workers) in the user-level `gradle.properties`, not in the repo.

## Done when
- [ ] `./gradlew assembleDebug testDebugUnitTest :core:model:test` passes
- [ ] `grep -rniE "admob|ads\.mobile|billingclient|ump" --include=*.kts --include=*.kt --include=*.xml --include=*.toml .` finds nothing outside `docs/` and `reference/`
- [ ] the `benchmark` build is installed on the phone and a screenshot of its home screen is in `docs/perf/p01-home.png`
- [ ] `docs/perf/<phone>-<date>.md` holds the phone's model, chip, RAM, Android version and measured numbers for each row of Targets that the existing benchmarks can produce, marked "before"
- [ ] a 3-clip project is exported on the phone and `ffprobe` or `MediaExtractor` reads the file to its end

## Not now
- new look, new features, speed fixes

## Log
