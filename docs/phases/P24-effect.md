Status: CLAIMED 2026-12-29T11:10Z
Needs: P23
Touches: studio/shared/kotlin/app/absentmotion/ui/**, studio/shared/res/**
Model: Antigravity · Gemini Neon · high — many panels, one form
Chain: no
Deploy: yes
Read: docs/DESIGN.md, docs/spec/product.md

# P24 · Bên Effect: chuyển động

## Goal
Alight Motion's power with a tenth of its noise: a title moves, grows and fades with three keyframes, set in under a minute.

## Fixed
- Every panel in one form: words as tabs, the diamond at the right, the value, the pad or ruler, the check. Build that form once (`ui/cosmos/ValuePanel.kt`), then move panels into it one by one: position, turn, size, opacity; shape; mask; blend; border and shadow; text; speed.
- **Pad: only the dot. No trail, no grid, no cross lines.** It returns to the middle when let go. It feels light: the value follows in the same frame.
- Curves: four shapes as in the mock, and a tap on the chosen one opens its handles in the same place.
- From the first keyframe of a value on, changing it elsewhere adds the next one; the value shown is always the one at the playhead. Previous and next keyframe are one tap away.
- Effects: the list of the product page. An added effect opens with its two or three most telling values; the rest behind "Thêm". Still pictures only.
- Bám theo, chậm mượt, ổn định hình, tách nền: their existing logic (`editor/TrackActions`, `ai/ClipSmooth`, `editor/Stabilize`, background removal) behind one button each at the clip, with progress and Hủy.

## Done when
- [ ] pictures of every panel on two sheets; the same thing is in the same place on all of them; passes 2 and 3 written down
- [ ] tests by touches: two keyframes with different values for position, size and opacity, and the scene's value at start, middle and end
- [ ] `git grep` finds no panel that still uses the old frame (`panels/PanelParts.kt` is gone or only holds logic)
- [ ] the APK is on GitHub

## Not now
- new effects

## Log
