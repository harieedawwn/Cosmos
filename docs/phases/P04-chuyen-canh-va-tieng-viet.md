Status: CLAIMED 2026-12-26T14:18Z
Needs: none
Touches: core/engine/src/main/kotlin/tech/idct/clipra/core/engine/color/**, core/model/src/main/kotlin/tech/idct/clipra/core/model/Transitions.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/Shaders.kt, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/LayerCompositor.kt, feature/effects/**, feature/text/**, feature/captions/**, feature/audio/**, feature/models/**
Model: Sonnet 5.6 · medium — porting shaders one by one against a fixed pattern, plus translation; tests and golden images prove it
Chain: no
Deploy: no
Read: reference/README.md, core/engine/src/main/kotlin/tech/idct/clipra/core/engine/render/Shaders.kt

# P04 · Chuyển cảnh, màu tự động, tiếng Việt

## Goal
The transition list grows from 24 to about 50 that people would really use, one tap on Tự động makes a dull clip look right without looking filtered, and text, captions, sound, effects and models screens speak Vietnamese.

## Fixed
- P01 runs at the same time and owns `app/`, `monetization/`, export and settings. Work and test per module (`./gradlew :feature:...:testDebugUnitTest`). If `scripts/check.sh` fails only in P01's folders, don't fix it there: pull again later, or push with your own modules green and say so in the Log.
- The PC has 15.3 GB of RAM and other sessions build too: use `--max-workers=2` and stop your Gradle daemon when done.
- Port from `reference/gl-transitions/transitions`. Choose clean, modern ones (directional wipes, zooms, blurs, light, liquid, film); skip novelty and anything needing extra textures. Prefer cheap shaders: at most 8 texture reads per pixel.
- Keep author and licence lines in the source and in `docs/third-party.md`. `GL_ES 2` compatible, aspect ratio correct, first frame equals clip A, last frame equals clip B.
- Preview and export use the same shader. Each compiles when the list opens, not when it is first played.
- Auto colour: pure Kotlin that reads a few small frames spread over the clip and returns ordinary adjustment values (exposure, contrast, black and white point, temperature, saturation) the user can still edit. Gentle limits, one result per clip so it never flickers, skin tones protected. Runs off the main thread in under 500 ms on the OPPO A38.
- Extracting sound from a video already exists in the base: prove it works from the Âm thanh tool and from a video that is not in the project.
- Vietnamese in `values-vi` for the touched modules, words from `docs/spec/product.md#Words`; English stays; Polish can go.

## Done when
- [ ] a golden-image or JVM test proves progress 0 shows only A and progress 1 only B for every transition
- [ ] tests on synthetic frames: too dark, too bright, yellow cast, already good (changes under 3 %)
- [ ] one sheet of all transitions at progress 0.5 in `docs/ref/p04-transitions.png`
- [ ] lint reports no missing Vietnamese string in the touched modules
- [ ] `scripts/check.sh` passes

## Not now
- AbsentMotion effects, templates, text animations

## Log
