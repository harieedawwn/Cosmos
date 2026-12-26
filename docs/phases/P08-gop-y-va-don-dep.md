Status: CLAIMED 2026-12-26T21:51Z
Needs: P06
Touches: app/src/main/**, app/src/test/**, feature/home/**, feature/models/**, feature/export/**, feature/captions/**, feature/text/**, feature/audio/**, feature/effects/**, scripts/feedback/**
Model: Opus 5.6 · low — one small new tool and known leftovers, each with a test
Chain: no
Deploy: no
Read: docs/notes/P06.md, docs/DESIGN.md, docs/spec/product.md#Words

# P08 · Góp ý ngay trong app, dọn các màn còn lệch

## Goal
When something feels wrong, the user says so inside the app in five seconds and an AI finds everything needed to fix it. Every screen looks like it belongs to Cosmos.

## Fixed
- **Góp ý** (in the user's test builds, one flag to leave it out of a store release): shake the phone, or hold the Cosmos logo on home. It keeps a screenshot, lets the user circle something and type or dictate a line with the keyboard's own microphone, then saves. Nothing is sent anywhere.
- Each note is a folder in the app's external files directory: screenshot with the drawing, the words, screen and mode, selection, playhead, phone state, the last 200 log lines of our own app, a copy of the project document without media. Crashes and freezes of the last run are saved the same way without asking.
- `scripts/feedback/pull.sh` fetches new notes over USB, needs no install, and adds one line for each to `docs/INBOX.md` with the words and where it is. Pictures stay out of git (`app/build/feedback/`), since they may show the user's own videos.
- Leftovers: AI models and first-run screens in porcelain; one back arrow everywhere; one colour for a chosen option; tablet home without the double AI card; Polish removed everywhere (tests, language list and strings), Vietnamese and English stay.
- Opening a project, importing, a missing file, an empty list, no space left: each has a calm state with one clear action. No dead ends, no raw error text.
- `SmokeRun.kt` and `app/build.gradle.kts` belong to P02 this round: write `CẦN P02: activity.display needs API 30` there.
- P07 owns `feature/editor` and `feature/settings`. The shake must not fire while a finger is down or the video plays.

## Done when
- [ ] tests: a note holds all parts and survives a restart; a crash produces one on the next start; the flag removes every trace of the tool
- [ ] `scripts/feedback/pull.sh` proven against a folder made by a test, twice in a row without doubles
- [ ] `docs/ref/p08-sheet.png` with the changed screens at 360 dp font 1.3, 430 dp and tablet
- [ ] no `values-pl` left, lint reports no missing Vietnamese string
- [ ] `scripts/check.sh` passes, `docs/notes/P08.md` is filled in

## Not now
- sending anything over the network, accounts

## Log
