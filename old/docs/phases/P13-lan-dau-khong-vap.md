Status: DONE
Needs: P10, P11
Touches: feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/keys/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/layers/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/panel/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/tools/**, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorBench.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorPanelActions.kt, feature/editor/src/main/kotlin/tech/idct/clipra/feature/editor/EditorViewModel.kt, feature/editor/src/test/**, feature/editor/src/main/res/**, feature/effects/**, feature/text/**
Model: Opus 5.6 · low — small known things in the editor that touch tests prove
Chain: no
Deploy: no
Read: docs/spec/product.md#Two modes, one project, docs/notes/P10.md, docs/notes/P11.md

# P13 · Lần đầu dùng không vấp

## Goal
The small stumbles the last two phases wrote down are gone, so a first try with a title, a shape or a colour goes through without a wrong turn.

## Fixed
- A title, shape or photo that was just added is chosen, in both modes, so its keyframe button and petals are there at once.
- The full Colour screen of Edit has the same keyframe button as the panel in Effect.
- A light touch on the preview doesn't move the clip: a drag starts after the system's touch slop, without a jump when it does.
- A title that has an in or out fade follows the finger while it is dragged, as any other clip does.
- Text outline and shadow have a colour to choose, from the same colour control the fill uses.
- `EditorMissingMediaTest.theEditorLooksAgainWhenAsked` fails now and then on a busy PC: find the cause.
- `app/build.gradle.kts`: commit what `spotlessApply` makes of it, once, so nobody has to undo it again.
- P02 has the phone, the timeline (`track/**`), `EditorPlayback.kt` and `EditorViewModel.seek`. Leave those. Use the emulator when a picture is needed.

## Done when
- [x] a test by touches for each of the first five
- [x] the flaky test passes 10 times in a row, with its cause in the notes
- [x] a line per change the user can feel in `docs/WHATSNEW.md`, under the newest number without a date
- [x] `scripts/check.sh` passes, `docs/notes/P13.md` is filled in

## Not now
- the ready-made clip motions (zoom, slide, shake): the user decides
- tablet, new tools

## Log
- Năm chỗ vấp đã hết, mỗi chỗ có test chạm: `FirstTryTest`, `ColorKeyframesByTouchTest`, `TransformTouchTest`, `KeyframesByTouchTest.aTitleThatFadesInFollowsTheFinger`, `TextScreenTest.outlineAndShadowHaveAColour`.
- Test chập chờn: Windows từ chối xóa file đang mở. Sửa bằng `deleteOnceFree()`, qua 60 lượt liền khi máy bận.
- `app/build.gradle.kts` đã sạch từ P11, không có gì để commit.
- `scripts/check.sh` đạt. Đã thử thêm hình, chữ, viền màu và kéo trên máy ảo.
