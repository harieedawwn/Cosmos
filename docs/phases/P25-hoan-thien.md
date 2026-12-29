Status: CLAIMED 2026-12-29T12:12Z
Needs: P24
Touches: studio/shared/kotlin/app/absentmotion/ui/**, studio/shared/res/**, studio/android/src/main/**
Model: Antigravity · Gemini Neon · high — the last tenth
Chain: no
Deploy: yes
Read: docs/DESIGN.md

# P25 · Chuyển động, chữ nghĩa, chỗ trống

## Goal
Everything between the screens is as good as the screens: movement, waiting, empty, wrong, long and short.

## Fixed
- `ui/theme/Motion.kt` holds the table "Movement" and nothing else moves. Remove old animations that aren't in it.
- Every state once: no videos allowed, a video missing, a file the phone can't read, storage full, saving failed, no sound, project damaged. One sentence of what happened, one button that helps.
- All Vietnamese words read once as a whole: natural, short, same word for the same thing everywhere. The English ones too. Unused strings go.
- Icons: one family, 22 dp, 1.6. Redraw what doesn't fit. App start: ground colour and the flower, then home; no flash of white in the dark editor.
- Text scale 1.3, 320 dp width, landscape, dark system theme, gesture and button navigation.

## Done when
- [ ] one sheet per group: states, text scale, small screen; passes 2 and 3 written down
- [ ] a list in the notes of every animation with its row in the table
- [ ] a test finds no string that is missing in one language, none cut at scale 1.3
- [ ] the APK is on GitHub

## Not now
- new features

## Log
