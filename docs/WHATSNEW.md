# Có gì mới

## 0.2.6
- Đồng bộ toàn bộ chuyển động theo đúng bảng lụa (`Motion.kt`): bỏ phóng to khi mở màn, bỏ đổi màu theme cũ, giữ tôn trọng tùy chọn tắt ảnh động của máy.
- Thêm màn khởi động nền kem kèm hoa Cosmos; chuyển nền cửa sổ sang tối khi mở khung dựng để hết nháy trắng; tách tương phản thanh trạng thái và thanh điều hướng cho cả cử chỉ lẫn 3 nút.
- Gom đủ 7 trạng thái (chưa có quyền xem video, thiếu video, tệp không đọc được, đầy bộ nhớ, lưu lỗi, chưa có tiếng, dự án hỏng) về một kiểu tối giản: 1 biểu tượng, 1 câu ngắn, 1 nút giúp ích; hiện lại dự án hỏng trên trang chủ để khôi phục.
- Rà soát toàn bộ chữ Việt/Anh (bù 13 chuỗi thiếu bên Việt, xóa 29 chuỗi/số nhiều không dùng, tránh trùng nghĩa) và tinh chỉnh bố cục cỡ chữ lớn `1.3`, màn nhỏ `320dp`, xoay ngang (hết cắt `"Chuyển"`, `"Gaussian Blur"`, hết đè kim cương lên tên layer).

## 0.2.5
- Toàn bộ panel bên Edit và Effect gom về một khuôn `ValuePanel` duy nhất (tab chữ, `< ◇ >` keyframe bên phải, vùng chỉnh cố định và dấu tích luôn nằm cùng một chỗ).
- `Chuyển động` có `Vị trí`, `Xoay`, `Cỡ`, `Mờ` với pad đen mờ 60% chỉ còn đúng 1 chấm trắng (kéo nhạy theo tốc độ ngón, thả tay tự về giữa), thanh keyframe `#D7DCFF` phía trên khay lụa tím và dải 4 đường cong (chạm lại đường cong đang chọn để kéo tay cầm Bézier ngay tại chỗ).
- Đưa `Shape`, `Mask`, `Blend`, `Đường nét / Viền / Bóng`, `Chữ` và `Effect` vào cùng khuôn mới; danh sách `Effect` mở sẵn 40 hiệu ứng hay dùng trong 6 nhóm (ảnh tĩnh), tìm kiếm toàn bộ hiệu ứng, hiệu ứng vừa thêm mở 2–3 thông số chính và ẩn phần còn lại sau `"Thêm"`.
- Sửa lỗi vạch tím dưới tiêu đề `Edit / Effect` bị kẹt ở `Edit`, thêm thanh tiến độ và nút `Hủy` ngay trên clip cho `Bám theo` và `Ổn định hình`.

## 0.2.4
- Bên Edit có main track tự đóng khe hở (`MainTrack`): chèn, xóa, cắt biên trái/phải và kéo đổi chỗ đều dồn các clip sau và mang theo chữ/lớp phía trên, mỗi thao tác đúng một bước Hoàn tác.
- Kéo giữ clip trên main track để đổi chỗ (clip sau tự trượt nhường chỗ), hoặc chạm giữ thả ra để mở hoa 6 cánh cố định: Tách · Tốc độ · Tách tiếng · Tách nền · Xóa · Mở Effect.
- Hàng công cụ phụ mới cho `Cắt`, `Tiếng`, `Chữ`, `Chuyển` (`Mờ dần`, `Qua màn đen` trước, còn lại trong `Thêm`) và bảng `Màu`, `Âm lượng`, `Tốc độ` theo mẫu tối giản với thước vạch chậm mịn – nhanh thô (chạm số để gõ, chạm đúp để đặt lại).
- Thêm `Cắt nhịp` (mỗi 1, 2, 4 hoặc 8 nhịp theo nhạc đang có) và xếp nhiều video chọn cùng lúc nối tiếp đúng thứ tự chạm.

## 0.2.3
- Mở dự án vào thẳng khung dựng phim Cosmos: tiêu đề Edit / Effect có vạch trượt màu cam / tím và nút Xuất trắng; thanh thời gian mới gọn (giờ bên trái, nút Phát ở giữa, Hoàn tác / Làm lại bên phải).
- Timeline phẳng bỏ kẻ sọc, bỏ cột mắt và nút + tròn góc dưới phải; bên Edit hiện main track cao 50dp, chữ #FFD9B0 và thanh âm teal #12312F; bên Effect chạm vào tên layer để ẩn/hiện, khóa hoặc đổi thứ tự.
- Khay lụa thật ở đáy (lật chéo 48° kèm bóng mềm khi chuyển Edit / Effect, giữ nguyên khung xem, playhead, zoom, lựa chọn và lịch sử Hoàn tác); mọi panel mở ra ngay bằng cách nâng khay lụa lên.

## 0.2.2
- Trang chủ lụa hai mặt mới: chạm vùng cam để chọn video vào thẳng bên Edit, chạm vùng tím để mở nhanh khung chọn 4 tỉ lệ vào bên Effect; nhấn giữ dự án để đổi tên, nhân bản, xuất tệp hoặc xóa.
- Màn Cài đặt gọn còn đúng 6 hàng (Ngôn ngữ, Khung xem, Rung, Sao lưu, Bộ nhớ tạm, Về Cosmos) với nửa dưới để trống; giữ nguyên dòng ghi nhận AbsentMotion và giấy phép mã nguồn mở.
- Màn Lưu video mới theo đúng 3 trạng thái: chọn 1080p/4K/Tự chọn (kích thước và thời gian ước tính thật), thanh tiến độ mảnh kèm thời gian còn lại khi đang lưu, và nút Xem / Gửi khi xong.

## 0.2.1
- Gọn nền cho Cosmos: bỏ trình cập nhật, cộng đồng, gửi thiết bị, Live Link, hướng dẫn, màn hình mở đầu, trợ giúp, đổi giao diện/ảnh nền, tải video, công cụ viết tay, bố cục máy tính, máy ảnh, bản compat, và các màn hình vẽ/xương/rối/sprite/vật lý/mô hình 3D.
- Dự án đã lưu từ 0.2.0 vẫn mở bình thường.
- Thêm bộ chụp màn hình trên JVM để soi giao diện trước khi đổi thiết kế ở các bước sau.

## 0.2.0
- Lõi mới, lấy từ AbsentMotion: phát, tua và sửa chạy trên máy vẽ của app đó.
- Tên, logo, màu và phông của Cosmos. Chỉ còn tiếng Việt và tiếng Anh.
- Cài cạnh bản cũ, chưa có giao diện mới. Dự án cũ ở lại app cũ.
