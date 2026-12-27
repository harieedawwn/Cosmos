# Map

| Folder | What it is for |
|---|---|
| `app/` | entry point, navigation, icon |
| `app/…/feedback/` | Góp ý: notes from shaking the phone, crashes and freezes; `FEEDBACK` leaves it out of a release |
| `core/model/` | the project document, edit commands, undo; pure Kotlin, tested on the JVM |
| `core/engine/` | decoding, compositor, preview, proxies, export; `render/transitions/` the two fades between clips, `color/` auto colour |
| `core/audio/` | mixing, waveforms, sound effects |
| `core/data/` | saving projects, settings; `mine/` how the user has the app (Cosmos của tôi), its defaults and its keys |
| `core/testing/` | helpers for unit tests only: file links and full folders on Windows, the windows a screen must fit (`Device`), cut words (`TextFits`) |
| `core/designsystem/`, `core/fonts/` | theme and shared controls |
| `core/designsystem/…/feel/` | every number for touch and motion (`Feel.kt`), haptics, press states |
| `core/designsystem/…/motion/` | how one screen gives way to another; the only place that says so |
| `core/designsystem/…/pad/`, `…/petal/` | the precision pad; the flower menu |
| `feature/*` | one folder per screen group |
| `feature/editor/…/track/` | the phone's timeline: main track rules, what is drawn, gestures |
| `feature/editor/…/tools/`, `…/panel/` | lists of tools, groups and petals; the pad panels under them |
| `feature/editor/…/frame/` | how preview, line and timeline share the screen |
| `feature/editor/…/arrange/`, `…/find/` | putting the tools in one's own order; Tìm lệnh |
| `feature/editor/…/keys/` | the keyframe row: the diamond and the ways to the keyframes beside it |
| `feature/editor/…/mine/` | quick hands: finger taps, copying a look, the last panel, jumping between cuts |
| `ml/*` | on-device captions, cutout, translation |
| `scripts/emulator/` | the Android emulator for proving behaviour without the phone: start it, touch the app by its words |
| `benchmark/`, `scripts/` | measurements, checks, setup; `scripts/release/apk.sh` makes the APK with the next number; `scripts/feedback/pull.sh` brings testers' notes to `docs/INBOX.md` |
| `reference/` | other people's code to learn from, never compiled |
