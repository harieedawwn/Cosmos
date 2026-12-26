# Handoff

**State (2026-12-27):** P01, P03, P04 done. The app runs on the user's phone with the new home, Edit mode, petal menu and pad. Measured: export, tap to play and memory are inside the targets; scrubbing, the first seconds after import, opening a project and the timeline are far outside (`docs/perf/`). Running next, side by side: P02 (`cosmos-a`, owns the phone), P05 (`cosmos-b`), P06 (`cosmos-c`).

- **User:** Vietnamese, wants one clear action at a time, does not want to test or report. Wants speed over saving quota. PC Windows, 15.3 GB RAM. Phone OPPO A38 (CPH2579, Helio G85, Android 15), three-button navigation, asks for a tap on each USB install.
- **Locked:** six-petal dark cosmos logo (glass frame only on the launcher icon); home says Cosmos Video and Cosmos Effect; two modes in one project; silk; petal menu; precision pad; everything on `main`; no 3D.
- **Likes:** silk, simple with one rich accent, compact professional controls, light smooth motion, natural words. **Dislikes:** oversized UI, screens that shrink on leaving, forced Vietnamese translations, complicated logos, lag, waiting.
- **Lessons of round 1:** each phase took 1.5 to 2.3 hours. The full gate (564 s) ran after every change of `main`; now `scripts/check.sh` tests changed modules only. One `gradlew --stop` killed the other sessions' builds (the manager's own phase text caused it); now denied. About 85 base tests failed on Windows and three sessions met them at once; fixed. P01 waited for the user to tap Install.
- **Manager:** read `docs/notes/*.md` first; answer every `HỎI`, turn `KẸT` into a rule or a fix.
- **After this round:** the independent check phase (fresh session, scripted run on the phone, app killed at random moments, full storage, missing files, all targets again). Then more 2D effects ported to GLSL, text animations, parenting, templates.
