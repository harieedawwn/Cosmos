Status: DONE
Needs: P05
Touches: feature/editor/**, feature/settings/**, core/data/**, core/designsystem/**
Model: Opus 5.6 · medium — layout and interaction decisions across the editor, with room for own ideas
Chain: no
Deploy: no
Read: docs/spec/product.md, docs/DESIGN.md, docs/notes/P05.md, docs/notes/P06.md

# P07 · Dựng tiện tay, chỉnh theo ý mình

## Goal
Editing takes fewer taps, nothing gets in the way, and the app can be arranged to one's own habits without ever feeling like a settings maze.

## Fixed
- **Arrange in place:** hold the tool bar and it becomes arrangeable (drag to order, drag out to hide, a drawer holds the rest), separately for Edit, Effect and a selected clip. The six petals of each mode can be swapped the same way.
- **Preview and timeline share the height** through a line that can be dragged, with a light snap at the default; double tap returns there. Remembered separately for upright and sideways.
- **Tìm lệnh:** one search over every tool, effect, transition and filter, Vietnamese without accents works ("tach nen"). Picking a result does it on the current selection or says what to select.
- **Quick hands:** hold the preview to see the picture without colour and effects; double tap a clip opens the panel last used for that kind; two-finger tap undoes, three-finger tap redoes; copy look from one clip to others.
- **Settings, "Cosmos của tôi", short groups:** track height (thin, normal, large) · pad speed · snapping · haptics · side of the + button · gestures on or off · how long a photo lasts · default transition or none · default ratio and frame rate, or ask · open projects in Edit, Effect or the last one · preview quality (Tự động, Nét, Nhẹ; `PreviewTuning.quality` from P02) · accent colours per mode from a small set that fits the silk · reset all. Export defaults stay where they are.
- Preferences live in one typed store in `core/data` with defaults in one place; the editor reads them without a frame of the wrong layout.
- Fix from the notes: at 320 dp with font 1.3 "Xuất" is cut; sideways and in half screen the tools hide the tracks (sideways: preview left, timeline and tools right); shapes change size live while dragging; "Tự động" never wraps; a hint of more at the edge of the colour tabs.
- **Room for you:** add up to three ideas of your own that remove steps or annoyance in everyday editing. Small, finished, each switchable if someone may dislike it. Name them under `HỎI`.
- Answers to earlier questions: the extra "Chỉnh" tab stays; the preview never moves by itself, only by the user's line.
- The phone belongs to P02. Write `THỬ TRÊN MÁY` lines.

## Done when
- [x] tests: an arrangement survives a restart, unknown and new tool ids, and reset; hidden tools are still found by search; search finds without accents; every setting changes what it says at once
- [x] tests: the gestures don't fire while pinching or dragging the timeline; one undo step each
- [x] a composition-count test shows neither timeline recomposes while dragged
- [x] `docs/ref/p07-sheet.png`: editor in both modes, arranging, search, settings, at 320 and 360 dp with font 1.3, 430 dp, sideways, half screen, tablet; criticised once by the `critic` agent
- [x] `scripts/check.sh` passes, `docs/notes/P07.md` is filled in

## Not now
- templates, new effects, parenting, cloud

## Log
- Kho `core/data/mine`, màn chính chờ đọc xong mới vẽ. Cài đặt "Cosmos của tôi" nằm trong Cài đặt.
- Khung editor mới (`frame/`): dọc và ngang dùng chung một layout, vạch kéo không recompose timeline (test đếm).
- Sắp xếp (`arrange/`), Tìm lệnh (`find/`), cử chỉ nhanh (`mine/`): có test. Ba ý thêm ghi ở HỎI trong ghi chú.
- Hình đổi cỡ trực tiếp qua `LiveShapes`: chỉ mới biên dịch, chưa có test vẽ, cần xem trên máy.
- Critic một lượt, sửa 8 điểm; ảnh `docs/ref/p07-sheet.png`. `scripts/check.sh` qua sau khi ghép P02 và P08.
- Chưa thử gì trên điện thoại; xem các dòng THỬ TRÊN MÁY.
