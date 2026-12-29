Status: CLAIMED 2026-12-29T04:55Z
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
- [ ] pictures of home (0, 1, 7 projects, long names), new Effect project, saving (three states) and settings, on one sheet beside the reference, all differences found in pass 2 fixed and listed in the notes
- [ ] tests: a touch on each colour opens the right side; the size shown equals the estimate
- [ ] font size 1.3 and a 320 dp wide screen: nothing cut, no words off their colour
- [ ] nothing of the old home is reachable; the APK is on GitHub

## Not now
- the editor

## Log
