# Design

Reference images: `docs/ref/ui-screens-1-4.png` (editor, home, petal menu, motion), `docs/ref/ui-screen-5.png` (export), `docs/ref/logo.png`. They set look and layout; phase files say what works.

**Idea:** a porcelain room around a dark workbench. Home and export are warm and light. The editor is neutral dark so footage keeps its colours. The flower gives the accent and the one signature shape, the petal menu.

| Token | Value | Use |
|---|---|---|
| porcelain | `#FDF8F3` | home, export ground |
| ink | `#251A21` | text on porcelain |
| ink-soft | `#75646D` | secondary text on porcelain |
| indigo | `#2B1463` | main button on light screens, chosen option |
| rose | `#F0457F` (text on it `#1C0410`) | Export, the chosen petal, the curve. Nowhere else |
| pollen | `#FFD98A` | keyframes, petal heart |
| bench | `#131214` / raised `#1E1B1F` / control `#2A272B` | editor surfaces, neutral, no tint over the preview |
| bench text | `#F6F3F4` / soft `#B9B2B6` | |
| text clip / sound | `#D9B8FF` / `#143A37` with `#5FD0C2` | timeline kinds |

- Type: Be Vietnam Pro 400/500/600/700. 22 screen title, 18 section, 15 to 17 action, 12 to 13 label. Tabular numbers for time.
- Spacing 4, 8, 12, 16, 20, 28, 32. Radius: 28 hero, 18 button, 16 card, 9 clip.
- Targets at least 44 dp, main tools in the bottom third.
- Motion: 180 to 240 ms, ease-out, starts from the finger. Petals open from the heart with a 15 ms stagger. A light haptic on snap, split and petal change. Nothing moves on its own.
- Petal order, clockwise from the top: Tách, Tốc độ, Âm lượng, Tách nền, Xóa, Chuyển động. The heart shows the clip's length. Near an edge the menu shifts to stay whole.
- Never: glow, glass inside the app, gradients on controls, hint text, badges, locked items in lists.
