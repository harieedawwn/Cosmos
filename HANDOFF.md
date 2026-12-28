# Handoff

**State (2026-12-28, evening):** the app now stands on the engine and logic of AbsentMotion 6.1.0 in `studio/` (0.2.0, app id `app.cosmos.studio`, installs beside the old app). It compiles; 13 tests fail because of removed languages (P20 fixes them). The interface is still the old one with Cosmos's name, type and colours. The look is written down in `docs/DESIGN.md`. Work: P20 to P26, one after another, by Gemini Neon in Antigravity on the user's PC. The previous app is in `old/`, last version 0.1.6.

- **User:** Vietnamese, short answers, tables, one clear action at a time. Edits for real, wants CapCut's ease and Alight Motion's keyframes. Smoothness first. Doesn't test or report; reacts to what he sees, and is right about it.
- **Likes:** AbsentMotion's playback; the silk; compact professional screens; light, smooth movement; nothing locked.
- **Dislikes:** AI-made effects and templates, waves and other stuck-on shapes, words under titles, trails on the pad, frame counters, shrinking screens, oversize things, 3D decoration, waiting, testing.
- **AbsentMotion:** its author wrote that the user can take all of it. The user doesn't want its interface. `NOTICE` asks for one credit line; it stands in the About screen and stays until the author says it may go.
- **Signing:** the secret `COSMOS_KEYSTORE` holds the debug key of the user's PC. Without it every APK has another key and doesn't install over the last one.
- **Old projects** of `app.cosmos.editor` don't open in the new app; both can stay installed.
- **Claude Code hooks** in `.claude/settings.json` call `scripts/check.sh`, which moved to `old/`; they find nothing and let a session end unchecked. GitHub checks every push instead. The user decides whether they get a new script.
- **Mistakes to avoid:** tests that didn't contain what the user does (cuts, short clips) said "smooth" while he saw lag; rebuilding the player at each edit; polishing an interface before the target was agreed.
