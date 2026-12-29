Status: DONE
Needs: none
Touches: studio/**, .github/**
Model: Antigravity · Gemini Neon · high — large removal that the compiler and tests check
Chain: no
Deploy: yes
Read: docs/spec/product.md#What goes

# P20 · Nền sạch

## Goal
The new base contains only what Cosmos is, its tests are green, and an agent on Windows can see a screen without a phone.

## Fixed
- First make GitHub green. The 13 failing tests all come from removed languages and the new version number: tests that used Hindi, Arabic, German, French or British English now use Vietnamese, or go when they only tested a removed language. `EffectPackTest.theNewCategory...` compares the release number: Cosmos counts from 0.2.0, so drop the "new" category.
- Remove, one feature per commit, in this order: updater and its permissions, community, device send, Live Link, tutorial and tours, onboarding pages, help pages (`shared/assets/help`), themes and home picture, video downloader and user tools (`tools/custom`, quickjs, `PyEngine`), desktop layouts (`ui/adaptive/Desk*`, `ui/editor/desk`, `desk`), camera screen, compat flavours. Then the screens of drawing, bones, puppets, sprites, physics and 3D models; leave their model and engine code so that scenes still load.
- After each: compile, tests, and strings and assets nobody uses are gone too. When removing something breaks more than it is worth, hide its entry and write it in the notes.
- Names people can see say Cosmos; the About screen keeps its "Based on AbsentMotion" line. File types and formats keep their names, or saved work stops opening.
- **Screens as pictures, on the JVM:** add Robolectric and Roborazzi and a test `ScreenPictures` that renders composables at 360 x 800 dp, 2x, with the app's fonts and made-up data, into `studio/build/pictures/`; `studio/tools/pictures.py` puts them in one sheet beside `docs/ref/ui-3-lua-hai-mat.png`. Screens that need the engine take a still picture instead of the preview. Start with the home screen as it is.

## Done when
- [x] the check job on GitHub is green, and `:app:testFossDebugUnitTest` passes on the PC
- [x] `git grep -i` finds no screen, string or permission of a removed feature; the size of the APK before and after is in the Log
- [x] a sheet with the home screen exists and was looked at
- [x] a scene saved by 0.2.0 opens in a test; the APK is on GitHub

## Not now
- the new look: P21 and later

## Log
- Fixed the 13 failing language/version tests and dropped the `"new"` effect category.
- Removed 13 features one commit each (updater, community, device send, Live Link, tutorials/tours, onboarding, help pages, themes/home picture, downloader/user tools/quickjs/PyEngine, desktop layouts, camera screen, compat flavours, and drawing/bones/puppet/sprite/physics/3D model screens) and pruned unused strings/assets after each.
- Kept model/engine code for legacy layers and added `Scene020CompatTest` verifying a 0.2.0 scene opens and round-trips cleanly.
- Finished visible Cosmos naming (keeping the `"Based on AbsentMotion"` line in About and file format extensions).
- Added Robolectric + Roborazzi `ScreenPictures` (`360x800dp` @ 2x -> `studio/build/pictures/home.png`) and `studio/tools/pictures.py` (`sheet.png` beside `docs/ref/ui-3-lua-hai-mat.png`), inspected `sheet.png`.
- APK size before (`0.2.0`, run `52288829927`): `102,910,846` bytes (`98.14 MB`); after (`0.2.1`, run `52420875174`): `94,674,094` bytes (`90.29 MB`), saving `8,236,752` bytes (`7.86 MB`).
- GitHub Actions `Studio` run `52420875174`: `check` (6m29s) and `apk` (10m46s) both green; `Cosmos-0.2.1` uploaded. Not tested on a physical phone.

