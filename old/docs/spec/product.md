# What makes an editor good, and what Cosmos does

## What the good ones got right
- **CapCut:** first cut within minutes. Preview on top, timeline in the thumb zone, one row of tools that changes with what is selected. The main track closes its own gaps. Ready-made captions, transitions and text styles save the boring work.
- **Alight Motion:** every value can be keyframed, easing is a curve you can touch, layers have parents, masks and blend modes.

## Where they lose people
- Crashes and lag are the most common complaint about CapCut in 2026, ahead of the paywall, then failed exports. Work gets lost with the crash.
- Paid elements can be used freely and only block the user at export.
- Alight Motion is dense: small targets, a long effect list that opens slowly, preview that stutters so people export just to watch.

## Cosmos principles
1. **The finger never waits.** Something correct appears within one frame of every touch; the exact picture follows. Quality drops before speed does.
2. **Nothing is ever lost.** Every edit is on disk within 1 s. Killing the app at any moment loses at most the last gesture.
3. **Few tools, then depth.** The bar shows six tools. More lives one hold away (petal menu) or one tap away. No screen shows a control that does nothing for the current selection.
4. **Petal menu is the signature.** Hold a clip: six petals open under the thumb. Slide to one and let go. Tapping works too. The order never changes, so the hand learns it.
5. **One value, two depths.** A slider sets a value. The diamond above it turns the same value into keyframes and says which value it keys: what the open panel changes, or everything the clip has while none is open. From the first keyframe on, a change anywhere else adds the next one; the keyframes before and after are one tap away, and what a control shows is the value at the playhead. Curves start from four named shapes, handles are optional.
6. **Honest export.** Real size and time before starting. Nothing blocks at the end. No watermark, no account.
7. **No tutorial.** The app opens on the projects, with no welcome screen. If a screen needs a hint, the screen is wrong.

## Two modes, one project
Like Premiere and After Effects inside one app. A switch at the top, **Edit | Effect**, always in the same place.

| | Cosmos (Edit) | Cosmos Effect |
|---|---|---|
| For | cutting, sound, text, colour, export | motion: layers, keyframes, curves, shapes, masks, blend |
| Colour | orange | violet blue |
| Timeline | one main track that closes its gaps, other tracks above it, sound below | one row per layer: name on the left, bar with its keyframes on the right |
| Tools | Cắt, Âm thanh, Chữ, Layer, Màu, Chuyển cảnh | Chuyển động, Shape, Mask, Blend, Màu |

- Both read and write the **same project document**. Nothing is converted, copied or rendered when switching. Selection, playhead, zoom and undo history stay.
- Edit shows keyframes as small diamonds on the clip; tapping one opens it in Effect. "Mở Effect" in the petal menu does the same for a clip.
- What Effect adds must look right in Edit and in the export without opening Effect again.
- Switching takes under 200 ms and never stops playback of what is already decoded.

## Precision pad
A surface for changing values finely, used for every number: colour, position, scale, rotation, volume, speed. The finger works on the pad, so it never covers what is being changed.
- Relative, like a mouse: the value moves by finger movement x gain, never jumps to the finger.
- Gain follows finger speed with a smooth curve. Starting numbers: 0.15 under 40 dp/s, 1.0 at 400 dp/s, 2.5 from 1200 dp/s, eased between them and smoothed over 50 ms. They live in one tuning file.
- One axis for a slider value, two for position. Snaps lightly at 0, centre and whole steps with a haptic tick; the snap lets go after 6 dp.
- Double tap resets. A tap on the number opens the keyboard. One drag is one undo step.

## Yours to arrange
Good defaults, nothing locked. A beginner never needs the settings; someone who edits daily makes the app theirs.
- Change things **where they are**: hold the tool bar to arrange it, hold a petal in the arrange view to swap it, drag the line between preview and timeline. The settings screen lists the same choices for those who look there.
- Everything applies at once with undo or "Đặt lại". No restart, no save button.
- A setting earns its place if two sensible people would choose differently. Otherwise pick the better way and offer no setting.
- An arrangement survives updates: tools are stored by id, unknown ids are ignored, new tools appear at the end.

## Words
Vietnamese, short, the words editors really use. Keep English where Vietnamese sounds forced: Edit, Effect, Layer, Keyframe, Mask, Blend, Shape, Filter, Curves, HSL. Never a literal translation such as "Lớp phủ chuyển sắc".

## No ready-made looks
The user saw the first set of effects, transitions and text templates and threw them out: they looked cheap. Cosmos gives good tools, not decoration.
- Kept: a plain cut, Mờ dần and Qua màn đen between clips; own keyframes, curves, shapes, mask, blend; own colour, HSL, curves and imported LUTs.
- Gone: decorative transitions, the effect list, text templates. Nothing of the kind comes back unless the user picks it from real examples first.

## First version
Import several clips as main track or layers · trim, split, reorder, delete · extract sound from a video · text · music · speed · volume · one-tap auto colour, adjustments, HSL, curves and LUT · two plain transitions · keyframes with curves · mask and blend · background removal · 1080p and 4K export · Vietnamese and English.
Next after the lag is gone (P16): cuts on the beat, following a point, smooth slow motion.
Later: templates, community, cloud, iPhone. Not planned: 3D layers, cameras and 3D effects.
