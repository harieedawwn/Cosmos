Status: DONE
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
- [x] `./gradlew assembleDebug testDebugUnitTest :core:model:test` passes
- [x] `grep -rniE "admob|ads\.mobile|billingclient|ump" --include=*.kts --include=*.kt --include=*.xml --include=*.toml .` finds nothing outside `docs/` and `reference/`
- [x] the `benchmark` build is installed on the phone and a screenshot of its home screen is in `docs/perf/p01-home.png`
- [x] `docs/perf/<phone>-<date>.md` holds the phone's model, chip, RAM, Android version and measured numbers for each row of Targets that can be measured, marked "before", made by one run of `scripts/phone/smoke.sh`
- [x] the script exports the 3-clip project and reads the file to its end
- [x] the Log says in plain Vietnamese, in five lines at most, what is smooth, what is not and why

## Not now
- new look, new features, speed fixes

## Log
2026-12-26, PARTIAL.
- Đã gỡ quảng cáo, xin phép quảng cáo, thanh toán, Pro và màn About của IDCT; app tên Cosmos, xuất video luôn sạch. File xuất nằm trong thư mục `Cosmos`, file dự án là `.cosmos.json`. Màn giấy phép ghi công Clipra.
- Bản gốc chưa sửa: APK build được nhưng khoảng 85 test lỗi trên Windows (link `file://` có ổ đĩa, thư mục chỉ đọc, symlink) và 1 test cần `design/`. Sửa ở phía test bằng `core/testing`. Vài test về symlink tự bỏ qua trên Windows vì Java dưới 24 không theo symlink ở đó.
- `scripts/check.sh` qua (564 s). Câu grep nguyên văn còn trúng chữ thường (`jump`, `mediump`, `Bumped`, quyền `DUMP`); tìm `ump` như một từ riêng thì không còn gì.
- Spotless bỏ qua `reference/`. `gradlew --stop` ở một phiên tắt daemon của mọi phiên khác.
- Chưa làm được: cài lên OPPO (hai lần chờ, không có ai bấm Cài đặt). `scripts/phone/smoke.sh` đã biên dịch nhưng CHƯA chạy lần nào trên điện thoại.
- Còn lại: 1) `./gradlew installBenchmark`, bấm Cài đặt trên điện thoại; 2) chụp màn chính vào `docs/perf/p01-home.png`; 3) `scripts/phone/smoke.sh --note before`, sửa script nếu lỗi; 4) ghi vào Log năm dòng về chỗ nào mượt, chỗ nào không và vì sao; 5) đánh dấu ba mục còn lại, đặt DONE.

Báo cáo: **Đã làm** gỡ quảng cáo/Pro, đổi tên Cosmos, sửa test cho Windows, viết script thử điện thoại. **Đã kiểm tra** `check.sh` qua, APK benchmark build được, tên "Cosmos", không còn quyền quảng cáo hay thanh toán. **Chưa thử được** mọi thứ trên điện thoại: chưa cài, chưa có ảnh, chưa có số đo. **Cậu cần làm** 1) mở khóa OPPO; 2) nhắn "tiếp"; 3) bấm Cài đặt khi máy hỏi. **Tiếp theo** P01 (phần còn lại) · Opus 5.6 · low; P03 và P04 đang chạy ở phiên khác.

2026-12-26, DONE (phần điện thoại). Số đo: `docs/perf/oppo-cph2579-2026-12-26.md`.
1. Mượt: bấm phát là có hình sau 139 ms, bộ nhớ 214 MB, xuất 42 s video hết 58,9 s và file đọc được tới cuối.
2. Gần mượt: phát 3 lớp có hiệu ứng đạt 27,6 hình/giây (cần 29).
3. Không mượt: kéo timeline thì hình đứng yên tới khi dừng tay, rồi chờ thêm 0,75 đến 1 giây. Có lẽ vì app chỉ tua đúng khung và bỏ lệnh cũ mỗi khi tay nhích.
4. Tệ nhất: 10 giây đầu sau khi nhập chỉ 4,8 hình/giây; có lẽ vì vừa giải mã video gốc vừa làm proxy (proxy xong sau 43 s).
5. Mở dự án mất 1,8 s, khung hình timeline P95 33,7 ms. Các nguyên nhân trên là phỏng đoán, P02 phải chứng minh.

Lưu ý: cài lỗi trước đó vì APK build với `-Pandroid.injected.build.abi` bị đánh dấu testOnly, phải `adb install -t`. Lần đo đầu trùng lúc app tải model và app chưa được biên dịch; `smoke.sh` giờ biên dịch app theo baseline profile trước khi đo, bảng là của lần hai (hai lần gần như nhau). Màn hình chạy 60 Hz lúc đo, không phải 90. Phần trăm khung chậm tính cả thời gian chờ trong hàng đợi vẽ nên cao hơn cảm nhận. Âm thanh chưa đo.

Báo cáo: **Đã làm** cài Cosmos lên OPPO, chụp màn chính, đo độ mượt, sửa kỳ vọng ngôn ngữ [en, pl, vi] theo P04. **Đã kiểm tra** `check.sh` qua trên code đã gộp P04; `smoke.sh` chạy trọn hai lần. **Chưa thử được** âm thanh khi phát; bản trên điện thoại là bản trước khi gộp P04. **Cậu cần làm** không có gì. **Tiếp theo: P02 · Tua và phát không khựng · Opus 5.6 · medium** (song song với P04).
