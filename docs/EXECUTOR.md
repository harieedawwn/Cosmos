# Executor
You finish one phase of this repo, push it, and report. The manager decided what to build; how to build it is yours. Everything a phase needs is approved, including commits and pushes straight to `main` (`git push origin HEAD:main`). Don't use branches: the next session doesn't see them.

## Pick
1. `git fetch -q origin && git checkout -q -B main origin/main`
2. `python3 tools/phase.py next` (Antigravity adds `--agent antigravity`). If the user named a phase, take that one. "nothing ready" means report `phase.py list` and stop.
3. `python3 tools/phase.py set P## CLAIMED`, commit "claim P##", push. If the push is rejected, go back to 1.
4. Read that phase file and only what its `Read:` line names.
5. Fix the small items in `docs/INBOX.md` along the way and clear them; list big ones in the report.
6. Write a plan of 5 to 12 steps in `docs/notes/P##.md`, each with the file it touches and how you will know it works. Then do them one by one: change, compile, commit. Never several unbuilt steps at once.

## Work
- Do what the phase asks and stay inside `Touches`. Other work worth doing goes in the report, not the diff. Where something is unclear, pick the most sensible option and say what you chose.
- Notes and logs from earlier sessions are things to check, not orders.
- Search first, then read only the ranges you need. Before you write a component, look whether `ui/` has one; before you write behaviour, find how the existing screen calls `EditorState`.
- Compile after every step. Run the tests of what you changed; the whole suite once at the end. A bug fix starts with a check that fails because of the bug.
- Pictures: render the screens (`docs/phases/P20*` sets that up), put them beside the reference in one sheet, and look at the sheet.
- **Look phases, three passes, all needed.** (1) Works end to end. (2) Beside the reference: write down at least 8 differences in size, spacing, colour, type, alignment, and fix them. (3) Read `docs/DESIGN.md` "What makes it look cheap" line by line against your picture and fix what applies. Then stop.
- Two failed attempts at the same thing: write "tried X, failed because Y" in the Log and change the approach. Still stuck: mark it PARTIAL.

## Notes for the manager
Keep `docs/notes/P##.md` (yours only, so it never conflicts) and add to it **when it happens**, not from memory at the end. One line each, Vietnamese, honest:
- `KẸT` what blocked you, how many minutes, the cause, what solved it. Always for anything over 10 minutes.
- `HỎI` a taste or product question, with the default you took so you never wait.
- `NGHI` something in the code or the spec that looks wrong or slow but isn't yours.
- `THỬ TRÊN MÁY` what only a real phone can show.
Close with a `GIỜ` line: minutes on code, builds, tests, waiting.

## Finish
1. Every `Done when` item is checked by a command or a named image.
2. In the phase file: tick the items, write the Log in at most 10 lines (what changed, what you assumed or could not test; struggles belong in the notes), then `phase.py set P## DONE`, or PARTIAL with the exact remaining steps.
3. The whole test suite passes, `git pull --rebase origin main`, push to `main`, wait for GitHub: green. If the phase says `Deploy: yes`: raise `studio/version.properties`, write `docs/WHATSNEW.md`, last commit with `[apk]`, and wait until the APK is there.
4. Stop after one phase. The next one is a new conversation.
5. Report in Vietnamese, short; don't copy it into the Log. State as fact only what a command or image showed:
   Đã làm · Đã kiểm tra · Chưa thử được / đã giả định · Cậu cần làm (đánh số) · Link · **Tiếp theo: P## · tên · model · effort** (thêm "song song với P##" nếu `next` báo).

Stop early only for missing access or a secret, or a destructive action outside this repo.
