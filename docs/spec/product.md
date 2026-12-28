# What Cosmos is

## One project, two sides
| | Edit | Effect |
|---|---|---|
| For | cutting, sound, text, colour, saving | motion: layers, keyframes, curves, shapes, masks, blend, effects |
| Timeline | one main track that closes its own gaps, bars above it, sound below | one row per layer, keyframes on it |
| Tools | Cắt, Tiếng, Chữ, Lớp, Màu, Chuyển | Chuyển động, Shape, Mask, Blend, Effect |

Both show the same scene and the same undo history. Switching keeps selection, playhead and zoom, takes under 200 ms and never stops playback.

**Main track:** the lowest video track of the scene's track mode (`model/TimelineTracks`). In Edit, deleting, trimming or moving a clip closes the gap there; titles and layers above that start within a clip travel with it. Stored as an optional field, so scenes without it still open. In Effect every layer is free.

## Tools
- **Cắt:** Tách, Xóa, Tốc độ, Tách tiếng, Đảo ngược, Đứng hình, Thay, Cắt khung. Holding a clip opens six petals: Tách, Tốc độ, Tách tiếng, Tách nền, Xóa, Mở Effect. The order never changes.
- **Tiếng:** nhạc, thu giọng, âm lượng, cắt theo nhịp, lọc ồn, tách giọng và nhạc. **Chữ:** chữ, phụ đề tự động. **Màu:** Tự động, Chỉnh, HSL, Curves, LUT. **Chuyển:** Mờ dần and Qua màn đen first, others behind "Thêm".
- **Effect:** the engine's effects stay. The list opens on about 40 good ones in six groups (Làm mờ, Ánh sáng, Màu, Méo, Lặp, Rung); the rest is found by search. No previews that move by themselves.
- Bám theo, chậm mượt, ổn định hình, tách nền: where the clip's tools are, not on a separate page.
- **A value, everywhere the same:** the pad or ruler moves it relative to the finger, slow finger is fine, fast finger is coarse. A tap on the number opens the keyboard, a double tap resets it, the diamond keys it, and from the first keyframe on a change elsewhere adds the next one.

## What goes
Community, templates made by others, the updater, sending to devices, Live Link, tutorials and tours, first-run pages, help pages, themes and theme maker, home picture, video downloader, user tools and their scripts, desktop layouts, frame counters, languages other than Vietnamese and English, brushes and drawing, 3D models, bones, puppets, sprites, physics, imports from other programs (their readers may stay in the code when removing them costs more than it saves, but no screen offers them).

## What stays, quietly
Crash recovery, version history, recently deleted, backup, preview copies for heavy videos, the export check, project import and export as a file.

## Settings
Ngôn ngữ · Khung xem · Rung · Sao lưu · Bộ nhớ tạm · Về Cosmos. Six rows. Anything else is decided for the user.

## Later
Translating captions between Vietnamese and English (P26, only if light). Not planned: accounts, cloud, a store.
