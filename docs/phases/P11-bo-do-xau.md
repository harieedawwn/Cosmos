Status: CLAIMED 2026-12-27T04:11Z
Needs: P08
Touches: feature/effects/**, feature/text/**, feature/home/**, app/**, core/model/src/main/kotlin/tech/idct/clipra/core/model/Transitions.kt, core/model/src/main/kotlin/tech/idct/clipra/core/model/Filters.kt, core/model/src/main/kotlin/tech/idct/clipra/core/model/TextTemplates.kt, core/model/src/main/kotlin/tech/idct/clipra/core/model/Animations.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/Shaders.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/transitions/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/EffectsPanel.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/EffectKinds.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/EffectPictures.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/tools/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/find/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/arrange/**, scripts/release/**
Model: Opus 5.6 · low — removal across modules that the compiler and tests check
Chain: no
Deploy: no
Read: docs/spec/product.md#No ready-made looks

# P11 · Bỏ đồ xấu, bản mới có số mới

## Goal
The user finds the effects, transitions and templates ugly and wants them gone. The app gets smaller, plainer and has nothing in it that looks cheap.

## Fixed
- Remove from screens, search, arrangement, strings, tests and code: every transition but Mờ dần and Qua màn đen, the effect list with its tool and panel, all text templates. Text keeps font, size, colour, outline, shadow, background and its simple fade in and out; other ready-made text animations go too.
- Colour keeps Tự động, adjustments, HSL, Curves and LUT import. Ready-made filters go as well unless the only thing they are is a named LUT the user imported.
- Projects made before still open: removed transitions become Mờ dần, removed effects and templates are dropped, text keeps its words and place. One test.
- Unused shaders, thumbnails and licence lines go. `reference/gl-transitions` and `reference/absentmotion-4.4.1/effects` go too.
- An arrangement the user saved must not leave holes where tools were.
- The Edit bar's sixth tool becomes Chuyển cảnh with the two plain ones and their length; or a better idea, said in the notes.
- `scripts/release/apk.sh`: raises `version.txt` by 0.0.1 if this number was already handed over, builds the `daily` APK, copies it to `C:/dev/apk/Cosmos-<version>.apk` and prints what is new from `docs/WHATSNEW.md`. No phone needed: the user installs the file himself.
- The version is seen without digging: small, under the word Cosmos in the home menu, and in Settings.
- From the notes: a video this phone has no decoder for says so ("Máy này không đọc được video HEVC 10-bit"), apart from a broken file. Fix the two tests that fail now and then on Windows (`ExportScreenRestoreTest`, `FeedbackStoreTest`): find the cause, no longer waits as a cure.
- P10 owns the keyframe files and `ColorPanel.kt`; P12 owns the timeline. Ask in the notes.

## Done when
- [ ] `git grep` finds no removed kind outside the migration and its test; APK size before and after in the Log
- [ ] an old project with a removed transition, effect and template opens and exports
- [ ] both flaky tests pass 10 times in a row
- [ ] `scripts/release/apk.sh` makes a file whose name, manifest and settings show the same number
- [ ] `scripts/check.sh` passes, `docs/notes/P11.md` is filled in

## Not now
- new effects of any kind

## Log
