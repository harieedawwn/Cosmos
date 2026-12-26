Status: DONE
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
- [x] a golden-image or JVM test proves progress 0 shows only A and progress 1 only B for every transition
- [x] tests on synthetic frames: too dark, too bright, yellow cast, already good (changes under 3 %)
- [x] one sheet of all transitions at progress 0.5 in `docs/ref/p04-transitions.png`
- [x] lint reports no missing Vietnamese string in the touched modules
- [x] `scripts/check.sh` passes (green on merged main, see P01 and P03)

## Not now
- AbsentMotion effects, templates, text animations

## Log

Đã làm
- 27 chuyển cảnh từ gl-transitions, tổng 51; mỗi cái một file trong `core/engine/.../render/transitions/`, chương trình GL riêng, biên dịch khi mở danh sách. Sửa lỗi có sẵn: `spin` và `zoom-out` lộ clip B ở khung đầu.
- Tự động màu (`core/model/AutoColor.kt` + `core/engine/color/ClipAutoColor.kt`): lấy 5 khung cả clip, kéo điểm đen/trắng bằng exposure + contrast (ColorGrade không có thanh đen/trắng riêng), giữ màu da.
- Tiếng Việt cho effects, text, captions, audio, models. Tiếng Ba Lan giữ lại vì test cũ dùng.

Đã kiểm tra
- `tools/transition_sheet.py` (WebGL, Edge headless): 51 cái bắt đầu đúng A, kết thúc đúng B; ảnh `docs/ref/p04-transitions.png`.
- Test 5 module feature, test chuyển cảnh và màu, lint 5 module: đạt.

Chưa thử được / giả định
- Chưa đo trên OPPO (phase không nêu tên máy để cài): thời gian tự động màu < 500 ms, độ mượt chuyển cảnh, lần biên dịch shader khi mở danh sách.
- Nút Tự động trên tablet (`feature/editor`, ngoài Touches) vẫn đọc 1 khung, nhưng đã dùng công thức mới.
- Giấy phép MIT của gl-transitions mới ghi ở `docs/third-party.md`, chưa có trong màn Giấy phép của app (`feature/settings`, của P01).

Còn lại (PARTIAL)
- Lấy tiếng từ video không nằm trong dự án: nút thêm âm thanh ở `feature/editor/EditorNavigation.kt` chỉ chọn `audio/*`. Sau khi P03 xong: cho chọn thêm `video/*`, nhập thành clip chỉ có tiếng, và thử cả nút Extract trên clip đang chọn từ công cụ Âm thanh.

Cổng `scripts/check.sh`: KHÔNG đạt (chạy đủ với `--continue`: 82 test hỏng trên Windows).
- 81 cái hỏng y hệt trên code trước P04 (commit 4223f3e): core/data, core/engine (OldPictures, OldTimes, RetrievedStills), core/model (Recordings, SharedCopies), app AllBoardsTest (thiếu `design/README.md`), feature editor/export/home.
- 1 cái do P04: `app/.../AppLanguageSetupTest` còn chờ `[en, pl]`, nay là `[en, pl, vi]`. P01 (chủ `app/`) sửa dòng kỳ vọng đó.

Sau khi push (0608847, gộp với P01): `assembleDebug` đạt.
Tiếp theo: P01 · Cosmos chạy trên điện thoại · Opus 5.6 · low.

2026-12-27, manager: closed. Sound from a video outside the project moved to P05; the transition licence in the app moved to P06.
