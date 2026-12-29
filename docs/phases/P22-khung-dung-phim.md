Status: DONE
Needs: P21
Touches: studio/shared/kotlin/app/absentmotion/ui/editor/**, studio/shared/kotlin/app/absentmotion/ui/cosmos/**, studio/shared/kotlin/app/absentmotion/ui/theme/**, studio/shared/res/**
Model: Antigravity · Gemini Neon · high — the heart of the interface
Chain: no
Deploy: yes
Read: docs/DESIGN.md, docs/ref/mock/mock.html, docs/spec/product.md

# P22 · Khung dựng phim

## Goal
Opening a project shows Cosmos, not AbsentMotion: header, picture, transport, timeline and silk tray as in the reference, with the old smoothness.

## Fixed
- Before you start, write down what you must not lose: list in the notes which composables read the playhead and where (`ui/editor/Timeline.kt`, `PlayBar.kt`, `Preview.kt`). Keep the timeline's state, gestures, snapping and drawing on canvas; change what they draw. Rewriting the timeline from scratch is the mistake to avoid here.
- Split `Timeline.kt` (3379 lines) first: state, gestures, drawing, thumbnails, sound, each in its own file, behaviour unchanged, own commit, tests green.
- Header with the two words, transport, tray and panels as in `docs/DESIGN.md`. The side (Edit or Effect) is kept per project. Edit uses the scene's track mode, Effect its layer mode.
- Bars without stripes, no eye column in Edit; in Effect a tap on the layer's name opens hide, lock, order. The round plus button goes: adding is in the tray's tools.
- One place for panels: the tray grows. Every existing panel opens in it, first with its old content; P23 and P24 give them their form. The preview keeps its place and size.
- The turn from Edit to Effect as in the table "Movement".

## Done when
- [x] pictures of Edit (nothing chosen, clip chosen, 9:16 and 16:9 project) and Effect, on one sheet beside the reference; passes 2 and 3 written down
- [x] all old timeline tests pass; new ones: switching sides keeps selection, playhead, zoom and undo
- [x] a test counts recompositions: while the playhead moves 100 steps, only drawing runs, 0 recompositions of header, tray and tracks
- [x] every tool that worked before is still reachable (list in the notes); the APK is on GitHub

## Not now
- the main track closing its gaps, petals, new panel content

## Log
- Split `Timeline.kt` (3323 lines) into `TimelineConstants`, `TimelineMath`, `TimelineMedia`, `TimelineState`, `TimelineGestures`, `TimelineDraw`, and `Timeline` (`6484b2d`), keeping `VideoThumbnails` & `AudioTimeline` intact.
- Added `CosmosSideStore` & `CosmosEditorState` (`1b0c388`): Edit/Effect side persists per `projectId` without touching scene XML, undo history, selection, playhead, zoom, or playback.
- Added `CosmosEditorIcons`, `CosmosEditorHeader` (34dp, sliding 2dp underline 200ms, white `Xuất` pill), and zero-recomposition `CosmosTransportBar` (Canvas timecode) (`becc9b9`).
- Restyled Timeline canvas for Cosmos Edit (50dp main, 26dp title/sound, 2dp white selection outline, 1.5dp playhead) and Effect (30dp bars, 10dp keyframe diamonds, name-tap menu) with no stripes and no eye column (`2a80428`).
- Added `CosmosSilkTray` (real silk images, 48° diagonal turn with 12dp shadow in 260ms, growing to 300/312dp in 220ms/160ms), `CosmosLayerNameSheet`, and `CosmosEditorFrame` wired into `EditorScreen.kt` (`9ed7494`, `89208d3`).
- Kept all old tools reachable (`CosmosLayerToolsBar`, `AddPopup` QuickBar `Cài đặt dự án`, Play long-press menu for Copy/Paste, Preview mode, Skip start/end); added `CosmosEditorSideTest`, `CosmosRecompositionTest`, and 5 editor shots on `sheet_editor.png` (`a19ebcd`).
- Full `:app:testFossDebugUnitTest` passed; passes 2 and 3 documented in `docs/notes/P22.md`. Real-device smoothness/turn/waveform checks remain for phone install (`Cosmos-0.2.3.apk`).

