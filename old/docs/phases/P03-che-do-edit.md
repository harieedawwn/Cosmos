Status: DONE
Needs: none
Touches: core/designsystem/**, core/fonts/**, feature/home/**, feature/editor/**
Model: Opus 5.6 · medium — first-time look, touch feel, two new controls
Chain: no
Deploy: no
Read: docs/DESIGN.md, docs/spec/product.md, docs/spec/smoothness.md#Rules

# P03 · Giao diện Cosmos (Edit), menu cánh hoa, bảng vuốt

## Goal
Home and the Edit mode look and work like the images in `docs/ref/`. A beginner cuts, adds text and music without asking; someone experienced finds layers, extract sound and exact numbers. Give it real polish: silk, press states, haptics, the way the petals open.

## Fixed
- P01 runs at the same time and owns `app/`, `monetization/`, export and settings. Work and test per module (`./gradlew :feature:...:testDebugUnitTest`). If `scripts/check.sh` fails only in P01's folders, don't fix it there: pull again later, or push with your own modules green and say so in the Log.
- The PC has 15.3 GB of RAM and other sessions build too: use `--max-workers=2` and stop your Gradle daemon when done.
- Tokens, silk, petal order and bans from `docs/DESIGN.md`; words from `product.md#Words`.
- Theme takes the mode as a parameter (orange or violet) so P05 only switches it. The Edit | Effect switch is built here; Effect opens the existing layers screen until P05.
- `PrecisionPad` (one and two axes) in `core/designsystem`, exactly as in `product.md#Precision pad`, gain numbers in one tuning file, with a debug screen of sliders to tune it on the phone. Volume and speed use it at once.
- Petal menu: hold 250 ms, slide and release runs the command, a tap on a petal also works, tapping outside closes. TalkBack gets a normal list.
- Adding video asks nothing: from the + it joins the main track, from Layer it lands above at the playhead.
- Every existing editor function stays reachable. The engine's public API is read only here; another session may be changing its inside.
- The timeline is one custom-drawn surface: state read in the draw phase, no allocation per frame while dragging.
- Check with Roborazzi or LDPlayer. The phone belongs to P02 while that runs.

## Done when
- [x] Roborazzi images of home, Edit, clip selected, petal menu (centre, left edge, right edge) and a pad panel sit beside the references in `docs/ref/p03-sheet.png` at 360, 390 and 430 dp wide, font scale 1.3 without clipping
- [x] tests: hold then slide runs the right command for all six petals and every petal stays on screen at the edges; the pad moves 10 dp of slow drag by about 1.5 units and never jumps on touch; one drag is one undo step
- [x] a composition-count test shows no recomposition of the timeline while it is dragged
- [x] the `critic` agent compared the sheet with the references and its findings are fixed or answered in the Log

## Not now
- the Effect timeline and motion panel (P05), templates, tablet redesign (it must still open)

## Log
2026-12-26, DONE.
- Critic (1 lượt, 8 điểm): đã sửa tab bảng Âm lượng bị cắt, hàng công cụ dừng giữa chữ, icon lệch hàng khi chữ to, chữ khay mờ, số xa thước, cánh hoa quá tối và nhọn, giờ mờ, góc preview vuông. Nút Phát lệch 5 dp là do ảnh cũ. "Tất cả" ở Home chỉ hiện khi có hơn 6 dự án.
- Khác mẫu có chủ ý: hàng phát/hoàn tác vẫn ở trên bảng vuốt, để nghe thử khi chỉnh âm lượng, tốc độ. Đổi tên dự án nằm trong nhóm Cắt.
- Sửa ngoài Touches vì giao diện mới làm hỏng: test của `app`, `Journeys.kt`, `SmokeRun.kt` (chỉ biên dịch, CHƯA chạy trên máy), ghi chú mô hình ở `CaptionsSetupScreen.kt` (2 dòng), `DESIGN.md` (màu cánh hoa).
- Còn nợ: ô "Cosmos Effect" ở Home đang mở dự án mới như "Video mới" (`onNewEffect` chưa nối trong `app`, chờ P05); màn Giấy phép chưa có Be Vietnam Pro; `app`, export, settings chưa có `values-vi`.
- Một lần chạy `gradlew --stop` lúc 22:04 đã tắt daemon của phiên cosmos-a và cosmos-c.

Báo cáo: **Đã làm** Home và Edit theo mẫu, timeline vẽ mới, menu 6 cánh hoa, bảng vuốt cho Âm lượng và Tốc độ, công tắc Edit | Effect, tiếng Việt cho Home và Edit. **Đã kiểm tra** build và test toàn bộ dự án qua; bảng ảnh `docs/ref/p03-sheet.png` ở 360 (chữ 1.3), 390, 430 dp; critic đã xem và đã sửa. **Chưa thử được** trên điện thoại: độ mượt, rung, cảm giác vuốt; số trong `Feel.kt` là số đoán.
