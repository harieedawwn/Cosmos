# Design

Reference images: `docs/ref/ui-1-home-edit-petal-color.png`, `docs/ref/ui-2-effect-motion-export.png`, `docs/ref/logo.png`, silk in `docs/ref/silk/`. They set look and layout; phase files say what works. Where a picture and this text differ, the text wins (home says Cosmos Video, and inside the app the logo is the bare flower: the glass frame belongs to the launcher icon only).

**Freedom:** the pictures are a starting point, not a cage. If a different arrangement saves the user steps or reads better, build that, and say why in the notes. Colours, silk, type, logo and compact sizes stay.

**Idea:** silk and a dark bench. Two folds of silk, one orange, one violet blue, are the two modes. They appear on home and, very dark, behind the tools. The area around the video stays neutral so footage keeps its colours. The flower gives the petal menu. Simple surfaces, one rich material.

| Token | Edit | Effect |
|---|---|---|
| accent / text on it | `#FF8A2B` / `#2A0F00` | `#7F8BFF` / `#0B0A2A` |
| tray silk, base colour | `tray_orange`, `#1D1512` | `tray_violet`, `#151428` |
| control on tray | `#2C221D` | `#25244A` |
| petal at rest | `#3B2A22` | same |
| bench, timeline ground | `#131214`, `#1A181B` | `#0F0F17`, `#171722` |

| Shared token | Value | Use |
|---|---|---|
| porcelain / ink / soft ink | `#FDF8F3` / `#251A21` / `#75646D` | home, export |
| link on porcelain | `#9A3C00` | |
| chosen option | `#3A1B0A` on porcelain, the mode's accent on the bench | `ClipraColors.chosen`: every segment, chip, card and switch |
| bench text / soft | `#F6F3F4` / `#B9B2B6` | |
| text clip | `#FFD9B0` in Edit, `#D7DCFF` in Effect | |
| sound | `#143A37` with `#5FD0C2` | |
| keyframe | white diamond, 13 dp, dark edge | |

- Type: Be Vietnam Pro 400/500/600/700. 34 pad value, 22 screen title, 18 section, 15 to 17 action, 12 to 13 label. Tabular numbers.
- Spacing 4, 8, 12, 16, 20, 28. Radius: 28 silk panel, 26 tray, 20 pad, 16 card, 9 clip.
- **Compact, like a professional tool.** What is drawn is small, what can be touched stays at least 44 dp (the hit area reaches past the drawing). Header 48, mode switch 30 high, Xuất 34 high, play 40, tool icon 21 with an 11 label, tray row 58, main track 52, other tracks 30, pad at most 150 high, home panels 148 and 84. Space won goes to the preview and the timeline.
- Follow the system's font size up to 1.3; layout reflows instead of cutting words.
- Mode switch: colours in the settings may be swapped, orange and violet blue are the default. The accent slides across the switch and the tray silk crossfades, 200 ms. The preview does not move.
- Petals clockwise from the top: Tách, Tốc độ, Tách tiếng, Tách nền, Xóa, Mở Effect (violet). The heart shows the clip's length. Near an edge the menu shifts to stay whole. They open from the heart with a 15 ms stagger.
- Icons: one stroke family, 24 dp, 1.8 stroke, each drawing the thing it does. The app logo is final.
- **Motion: light, quick, expensive.** It explains where something came from and is over before anyone waits.
  - Screens: forward, the new one fades in over 200 ms while rising 12 dp; back, the old one fades out over 160 ms and the one below is simply there. Emphasised ease-out (0.2, 0, 0, 1). **Nothing that holds a screen ever scales**, and size never animates between screens.
  - Project card to editor: the card's picture becomes the preview's first frame (shared element) if it holds 60 fps on the OPPO A38, else the plain fade. The video surface never fades or moves itself: a still of the current frame stands in until the screen rests.
  - Panels rise 10 % with a fade, 180 ms. Lists don't animate row by row. Pressed controls go to 0.94 and spring back. Numbers change without rolling.
  - Back by gesture follows the finger with the same fade, no shrinking. Leaving to recents or home: nothing of our own.
  - Everything respects the system's "remove animations". A new touch always interrupts an animation.
- Haptics: light tick on snap, split, petal change, pad detent.
- Never: glow, glass inside the app, plain gradients, hint text, badges, locked items, animated backgrounds, 3D effects.
