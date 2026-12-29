Status: DONE
Needs: P20
Touches: studio/shared/kotlin/app/absentmotion/ui/home/**, studio/shared/kotlin/app/absentmotion/ui/export/**, studio/shared/kotlin/app/absentmotion/ui/theme/**, studio/shared/kotlin/app/absentmotion/ui/cosmos/**, studio/shared/res/**
Model: Antigravity · Gemini Neon · high — first impression, exact look
Chain: no
Deploy: yes
Read: docs/DESIGN.md, docs/ref/mock/mock.html

# P21 · Trang chủ, cài đặt, lưu video

## Goal
The first screen makes someone want to touch it. Home, new project, settings and saving look like the reference, down to the spacing.

## Fixed
- New screens live in a new folder `ui/cosmos/`; the old ones in `ui/home` and `ui/export` are deleted once replaced. Logic is called, not copied: `ProjectStore`, `ExportSession`, `AppSettings`.
- `ui/theme`: one palette from `docs/DESIGN.md`, with Edit and Effect as two sets of ground, tray and accent, chosen by the open side. Type styles as named constants with exactly the sizes in the table.
- **Home:** `silk_home.webp` across the full width from the very top, behind the status bar. Two touch areas follow the shape of the cloth: a point on the violet part opens a new Effect project, orange a new Edit project (test the point against a small mask made from the picture). Words exactly where the mock has them, scaled with the width; they never leave their colour. No "+", no line under the names. Projects: one row that scrolls sideways, all 210 high, width from the project's shape between 118 and 200; name and length below. Hold: rename, duplicate, delete, export as file. No projects: the row and its title aren't there.
- **New project:** picking videos comes first and opens the editor directly; shape and frame rate come from the first video. Effect: a small sheet with four shapes and Tạo.
- **Lưu video:** as the mock. 1080p chosen, real size and time from `SizeEstimate` and `ExportTime`; "Tự chọn" opens size, frame rate and quality in the same place. While saving: the picture stays, a thin line fills, "Đang lưu, còn 20 giây" and Hủy. Done: Xem and Gửi.
- **Cài đặt:** the six rows of the product page. Khung xem: Tự động, Nét, Mượt.
- Landscape and tablet: content in a column of at most 420; no separate layouts.

## Done when
- [x] pictures of home (0, 1, 7 projects, long names), new Effect project, saving (three states) and settings, on one sheet beside the reference, all differences found in pass 2 fixed and listed in the notes
- [x] tests: a touch on each colour opens the right side; the size shown equals the estimate
- [x] font size 1.3 and a 320 dp wide screen: nothing cut, no words off their colour
- [x] nothing of the old home is reachable; the APK is on GitHub

## Not now
- the editor

## Log
- Added `CosmosEdit`/`CosmosEffect`/`CosmosLight` palettes in `ui/theme/Am.kt`, `CosmosMotion` silk curve/timings in `ui/theme/Motion.kt`, and `CosmosType` Be Vietnam Pro styles in `ui/theme/CosmosType.kt`.
- Added EN/VI Cosmos strings in `studio/shared/res/values{,-vi}/strings.xml`.
- Built `ui/cosmos/`: `SilkMask` (72x93 mask from `silk_home.webp`), `SilkPressMasks` (6% press overlay off main thread), `CosmosChrome`, `CosmosHomeScreen`, `NewEffectSheet`, `CosmosSettingsScreen` (6 rows), `CosmosAboutSheet` (keeps "Based on AbsentMotion" + licences), `CosmosExportParts`, `CosmosExportScreen` (Idle/Running/Done + package export).
- Wired `MainActivity.kt` to `CosmosHomeScreen` and `CosmosExportScreen` (`onNewEditFromMedia` creates Edit project with `tracksTimeline=true` from first video/image and queues picked media; Effect creates `tracksTimeline=false`).
- Deleted `EmptyProjectsArt.kt` and `ExportDone.kt`; removed unreachable `HomeScreen`, `ProjectGrid`, and `DoneScreen` UI entry points while keeping helper functions still called by `ui/editor/`, `library/`, `ai/`, and tests.
- Added `CosmosP21Test` and expanded `ScreenPictures` + `studio/tools/pictures.py` to render all 10 screens beside `docs/ref/ui-3-lua-hai-mat.png`; completed pass 2 (8 diffs fixed) and pass 3 audit in `docs/notes/P21.md`.
- Note: `AppSettings.previewQuality` defaults to `Full` in `library/AppSettings.kt:88` (left untouched, outside `Touches`); logged as `NGHI`. Full `:app:testFossDebugUnitTest` passed locally.
- Could not test real MediaPicker, MediaCodec export, `ACTION_VIEW` playback, or live status bar contrast without a physical phone.
- Bumped version to `0.2.2` (`202`) and updated `docs/WHATSNEW.md`; `[apk]` push builds the APK on GitHub Actions.
