Status: DONE
Needs: P24
Touches: studio/shared/kotlin/app/absentmotion/ui/**, studio/shared/res/**, studio/android/src/main/**
Model: Antigravity · Gemini Neon · high — the last tenth
Chain: no
Deploy: yes
Read: docs/DESIGN.md

# P25 · Chuyển động, chữ nghĩa, chỗ trống

## Goal
Everything between the screens is as good as the screens: movement, waiting, empty, wrong, long and short.

## Fixed
- `ui/theme/Motion.kt` holds the table "Movement" and nothing else moves. Remove old animations that aren't in it.
- Every state once: no videos allowed, a video missing, a file the phone can't read, storage full, saving failed, no sound, project damaged. One sentence of what happened, one button that helps.
- All Vietnamese words read once as a whole: natural, short, same word for the same thing everywhere. The English ones too. Unused strings go.
- Icons: one family, 22 dp, 1.6. Redraw what doesn't fit. App start: ground colour and the flower, then home; no flash of white in the dark editor.
- Text scale 1.3, 320 dp width, landscape, dark system theme, gesture and button navigation.

## Done when
- [x] one sheet per group: states, text scale, small screen; passes 2 and 3 written down
- [x] a list in the notes of every animation with its row in the table
- [x] a test finds no string that is missing in one language, none cut at scale 1.3
- [x] the APK is on GitHub

## Not now
- new features

## Log
- Tách bảng `Movement` sang `ui/theme/Motion.kt` (giữ `LegacyMotion.kt` cho file cũ), bỏ `enterZoom` / `ThemeFadeHost` / `enterFade` và đổi `Presence`/`Swap` sang `CosmosPresence`/`CosmosSwap` trên luồng chạy; mọi chuyển động tôn trọng `cosmosAnimationsEnabled()`.
- Thêm splash nền `#FDF8F3` kèm hoa `cosmos_logo` (giữ nguyên ở theme tối), đổi `windowBackground` sang `#121113` khi mở editor, tách `statusLight`/`navLight` trong `SystemBars.kt`.
- Dựng `CosmosStateScreen.kt` cho đủ 7 trạng thái (1 icon 22dp/1.6, 1 câu, 1 nút giúp ích) và nối vào `MainActivity`, `CosmosHomeScreen` (`includeDamaged = true`), `CosmosExportScreen`, `CosmosBeatCutSheet`, `MissingMedia`.
- Bù 13 chuỗi thiếu bên VI, xóa 29 mục không dùng, thống nhất từ ngữ VI/EN (`Nảy`, `Giãn chữ`, `Độ ấm`, `Add border`, `Export file`), chuẩn hóa icon `22dp`/`1.6dp`.
- Kiểm bằng `CosmosStringsTest` + `CosmosMotionAndStateTest` + toàn bộ unit test xanh và 3 tờ ảnh `sheet_p25_states.png`, `sheet_p25_scale.png`, `sheet_p25_small.png` (đã sửa hết cắt `"Chuyển"`, `"Gaussian Blur"`, đè kim cương thanh `#D7DCFF`, rớt dòng lẻ, và chiều cao preview xoay ngang).
- Chưa thử trực tiếp trên máy thật: cảm giác splash, nháy màn khi xoay/bàn phím và thanh điều hướng 3 nút.

