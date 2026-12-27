# Handoff

**State (2026-12-27, late):** P01, P03 to P08 done. P02 measured on the phone: 24.3 fps right after import, exact frame 93 ms, playback 29.4 fps, export 58.6 s; still missing: smooth timeline while scrubbing, 3 layers, opening. The user reports: keyframes don't work; effects, transitions and templates are ugly and must go; version numbers must rise. Running next: P10 (`cosmos-a`), P11 (`cosmos-b`), P12 (`cosmos-c`). Then an APK file for the user, then P02's rest and P09 when the phone is free.

- **The user keeps the phone for now.** No session may touch it until he says so.
- **User:** Vietnamese, wants one clear action at a time, does not want to test or report. Wants speed over saving quota. PC Windows, 15.3 GB RAM. Phone OPPO A38 (CPH2579, Helio G85, Android 15), three-button navigation, asks for a tap on each USB install.
- **Locked:** six-petal dark cosmos logo (glass frame only on the launcher icon); home says Cosmos Video and Cosmos Effect; two modes in one project; silk; petal menu; precision pad; everything on `main`; no 3D.
- **Likes:** silk, simple with one rich accent, compact professional controls, light smooth motion, natural words. **Dislikes:** oversized UI, screens that shrink on leaving, forced Vietnamese translations, complicated logos, lag, waiting.
- **Lessons of round 1:** each phase took 1.5 to 2.3 hours. The full gate (564 s) ran after every change of `main`; now `scripts/check.sh` tests changed modules only. One `gradlew --stop` killed the other sessions' builds (the manager's own phase text caused it); now denied. About 85 base tests failed on Windows and three sessions met them at once; fixed. P01 waited for the user to tap Install.
- **Lessons of round 2:** the shrinking screen was Navigation's default back gesture (scale to 0.7), fixed in one file. Work without the phone is possible if every change has its own switch. Phases took 0.8 to 4.5 hours by commit times.
- **Answered:** Chỉnh tab stays; 540p proxies fine if they measure better, with a quality setting; export time only after the first export; no shared element; Polish goes.
- **Wants:** freedom to customise, handy layout, builders may add their own ideas, two copies of the app on the phone (one to play with, one for tests).
- **Manager:** read `docs/notes/*.md` first; answer every `HỎI`, turn `KẸT` into a rule or a fix.
- **After P09:** read `docs/INBOX.md` and the notes, then more 2D effects ported to GLSL, text animations, parenting, templates.
