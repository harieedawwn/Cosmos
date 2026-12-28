# Taste

Pictures: `docs/ref/ui-3-lua-hai-mat.png` (home, Edit, colour, Effect, saving, settings) is **the** reference; its exact sizes are in `docs/ref/mock/mock.html` (360 x 800 dp, 1 px = 1 dp). `ui-1` and `ui-2` are older: only the petal menu and the timeline's logic still count.

## The idea: one silk, two sides
A project is one piece of silk. Its face is orange: Edit. Its lining is violet: Effect. On the home screen one corner is turned over and shows the lining. In the editor the tray at the bottom is the same silk in the dark, and going from Edit to Effect turns the cloth over. Nothing else in the app is decorated.

The user rejected an earlier version as "xấu, low effort": a wavy vector edge between two blurry pictures with very large words on top. Remember why it failed: a shape stuck on for effect, a fake material, and size used in place of order.

## How to think
1. **Material, not decoration.** One real material, rendered with real light, in few places. If a surface isn't silk, it is a flat colour: no gradient, no glow, no glass, no pattern.
2. **The video is the brightest thing.** In the editor the chrome is dark, neutral and quiet, so footage keeps its colours. At arm's length you see the picture, then the playhead, then the tools.
3. **Order comes from space and weight, not from boxes.** Group by distance. Say what is chosen by weight and brightness. A box, line or fill needs a reason a user would notice.
4. **Small and sure.** Expensive things don't shout. Titles are 21, not 34. A step too small looks precise; a step too big looks like a template.
5. **One thing leads.** One accent-coloured element at a time: the value line, the mark under the mode. If two things shine, one of them is wrong.
6. **Emptiness is finished.** Leave the lower half of Settings empty. Never fill space with a card, a tip or an illustration.
7. **Directly touchable.** What you want to change you touch: the clip, the title on the picture, the number. Tools appear for what is chosen and go when it isn't.
8. **The hand decides the layout.** What is used most sits in the lower 45 %. Nothing jumps: the preview keeps its place when a panel opens, the check is always at the same spot, the tool order never changes.

## Numbers
| | |
|---|---|
| Grid | 4 dp. Side margin 22 on light screens and in panels, 16 in the header. Gaps 8, 12, 22, 34 |
| Type | Be Vietnam Pro only. 21/600 title, 16/500 row, 15/600 section and mode, 14/500 tab, 13/500 caption, 12/400 detail, 11/400 tool. Value 30/500. Tracking -0.35 at 21, else 0. Digits tabular. Line height at least 1.35 for running Vietnamese |
| Header | 34 high at 34 from the top. Modes are words with a 2 dp line under the chosen one. Xuất: 30 high, white pill |
| Preview | square corners, no frame, no shadow |
| Transport | time left, play in the middle (no circle), undo and redo right |
| Timeline | main track 50 high, title and layer bars 26, sound 26, radius 7, 2 between clips. Chosen: 2 dp white outline. Playhead 1.5 dp white |
| Tray | silk picture, radius 24 on top, 110 high; panels 300 to 312 and same material, so a panel is the tray grown taller |
| Pad | 158 high, radius 18, black at 60 %. **Only the dot. No trail, no grid, no cross** |
| Touch | at least 44 x 44, even where the drawing is 22 |
| Icons | 22 dp, 1.6 stroke, round ends, one family, no fill except play |

| Colour | |
|---|---|
| ground Edit / Effect | `#121113` / `#0E0E15` |
| text, second, off | `#F4F1F2`, `#A3968F` (Edit) `#9C9BBB` (Effect), 35 % |
| accent | `#FF8A2B` / `#7F8BFF`. For lines and small marks, never a large fill |
| light screens | ground `#FDF8F3`, ink `#251A21`, soft `#75646D`, link and check `#C2500B`. The main button is ink, not orange |
| bars | title `#FFD9B0` (Edit) `#D7DCFF` (Effect), sound `#12312F` with `#5FD0C2` |
| keyframe | 10 dp white diamond, dark edge |

Files: `silk_home.webp` (with alpha, lies on the ground colour, width of the screen), `tray_edit.webp`, `tray_effect.webp`. To render others: `docs/ref/mock/two.py`, then `post.py` (needs `pip install bpy`). Never replace them with a gradient, a blurred picture or a vector wave.

## Movement
Silk has weight: it starts quickly and settles slowly, and never bounces. Curve (0.2, 0, 0, 1). All of it in `ui/theme/Motion.kt`.

| What | How |
|---|---|
| Edit to Effect | the tray's new side is drawn in along a diagonal of 48 degrees from the lower right, with a soft 12 dp shadow at the edge, 260 ms; the line under the words slides, 200 ms. The preview and the timeline don't move |
| Tray to panel | the same surface grows upward, 220 ms; its content fades in during the last 120. Back: 160 ms |
| New screen | fades in over 200 ms and rises 12 dp. Back: fades out over 160. **No screen ever scales** |
| Home, press on a side of the silk | the picture darkens by 6 % where it is touched, 80 ms; then the next screen |
| Chosen clip, tab, row | weight and colour, 120 ms |
| Numbers | change at once, never roll |
| Petals | open from the clip, 15 ms apart, 180 ms |

Everything can be interrupted by a touch and respects "remove animations". Haptics: a light tick on snap, split, petal change and at zero on the ruler.

## Words
Vietnamese as editors speak, short. English where Vietnamese sounds forced: Edit, Effect, Layer, Keyframe, Mask, Blend, Shape, HSL, Curves. Titles are nouns, buttons are verbs. **No subtitle under a title, no explaining sentence, no tip, no welcome.** The home screen says Cosmos, Cosmos Video, Cosmos Effect, Dự án, and nothing else.

## What makes it look cheap
Check your picture against each line.
- a wave, blob or other shape that means nothing · gradients, glow, glass, coloured shadows
- three or more text sizes close to each other · titles over 24 · bold everywhere
- everything in cards; cards in cards; a line between all rows
- pills for everything; a filled accent button beside another filled thing
- icons of different stroke or style; an icon in a coloured square; emoji
- words touching the edge of the silk, or lying half on it and half off it
- small labels under titles; badges such as "Mới", "AI", "Pro"
- spacing that is nearly the same but not quite (15, 17, 18): use the grid
- grey text on brown or violet that can't be read: at least 4.5 to 1
- a placeholder, an empty frame, a control that does nothing
- a screen that would fit any other editor after changing the logo
- anything that still looks like AbsentMotion: striped bars, the round plus button at the lower right, the eye column at the left edge, the bottom tab bar
