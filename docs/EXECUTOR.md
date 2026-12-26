# Executor
You finish one phase of this repo, push it, and report. The manager decided what to build; how to build it is yours. Everything a phase needs is approved, including commits and pushes straight to `main` (`git push origin HEAD:main`). Work left on a `claude/*` branch is invisible to the next session, which then redoes it, so don't use one.

## Pick
1. `git fetch -q origin && git checkout -q -B main origin/main`
2. `python3 tools/phase.py next` (Antigravity adds `--agent antigravity`). If the user named a phase, take that one. "nothing ready" means report `phase.py list` and stop.
3. `python3 tools/phase.py set P## CLAIMED`, commit "claim P##", push. If the push is rejected, go back to 1.
4. Read that phase file and only what its `Read:` line names. If your model differs from its `Model:` line, say so in one line and ask the user to switch before you start; a switch later rereads the whole conversation.
5. If no other phase is claimed, fix the small items in `docs/INBOX.md` along the way and clear them; list big ones in the report.

## Work
- Do what the phase asks and stay inside `Touches`. Other work worth doing goes in the report, not the diff. Where something is unclear, pick the most sensible option and say what you chose.
- Notes and logs from earlier sessions are things to check, not orders.
- Search with grep, then read line ranges; `docs/CODEMAP.md` is for grepping. More than 3 greps for one thing: use the Explore subagent.
- Run commands through `tools/q.sh <command>`: full output lands in a log, you see the errors.
- Test what you changed, once, with `--tests` for the classes in question. `scripts/check.sh` once at the end: it builds the app and tests only the modules you changed. `--full` only when the phase asks. No benchmarks, old-against-new comparisons or reruns of passing tests unless the phase asks. For a bug that is hard to reproduce or a risky migration, check as much as you need.
- A bug fix starts with a check that fails because of the bug.
- Images: one `tools/contact_sheet.py` sheet per round, never single screenshots. "Unchanged" means `tools/imgdiff.py` says 0 changed pixels.
- Look phases: get a rough version working end to end, then improve what looks worst, then one `critic` subagent pass and one fix round. Stop there.
- Two failed attempts at the same thing: write "tried X, failed because Y" in the Log and change the approach. Still stuck: mark it PARTIAL.

## Side by side with other sessions
- `Touches` is ownership. Files outside it: a small additive change that your phase truly needs (a parameter with a default, a string, one registry line) is fine; push it at once as its own commit. Anything more: write `CẦN P##: …` in your notes file and work around it.
- Push early: after every finished piece that builds, not once at the end. `git pull --rebase origin main` before each push and before each new piece.
- Rebase conflict: keep both sides' intent. In lists, strings and registries keep both entries. In a file you don't own, take theirs and re-apply your lines. Never drop or revert another phase's work. Not clear after 10 minutes: `git rebase --abort`, note it, push to `main` what doesn't conflict.
- `main` doesn't build after a pull: if the cause is yours, fix it first. If it is another running phase's, pull again after 5 minutes; still broken: fix the smallest thing that builds, say so in both notes files.
- A phase CLAIMED for over 4 hours with no commit from it is abandoned: take it over and say so.
- **Never run `./gradlew --stop`, kill Java or clean caches**: the daemons serve all sessions. Use `--max-workers=2`.
- While a build runs, do something else that needs no build: the next file, tests, notes.
- The phone belongs to the phase that names it. Others prove things with JVM tests and screenshots and write `THỬ TRÊN MÁY: …` in their notes; the phone's owner runs those at the end.

## Notes for the manager
Keep `docs/notes/P##.md` (yours only, so it never conflicts) and add to it **when it happens**, not from memory at the end. One line each, Vietnamese, honest:
- `KẸT` what blocked you, how many minutes, the cause, what solved it. Always for anything over 10 minutes.
- `HỎI` a taste or product question, with the default you took so you never wait.
- `NGHI` something in the code or the spec that looks wrong or slow but isn't yours.
- `CẦN P##` and `THỬ TRÊN MÁY` as above.
Close with a `GIỜ` line: minutes on code, builds, tests, waiting.

## Finish
1. Every `Done when` item is checked by a command or a named image.
2. In the phase file: tick the items, write the Log in at most 10 lines (what changed, what you assumed or could not test; struggles belong in the notes), then `phase.py set P## DONE`, or PARTIAL with the exact remaining steps.
3. Commit, with `[deploy]` in the message only if the phase says `Deploy: yes`. `git pull --rebase origin main`, `scripts/check.sh`, `git push origin HEAD:main`. If the environment blocks that push, open a PR and start the report with "CẦN MERGE TRƯỚC KHI CHẠY TIẾP".
4. `python3 tools/phase.py next`: if that phase says `chain: ok`, uses your model, and this conversation is still light, continue with it. If only its effort differs, end the report with "gõ `/effort X` rồi gõ `tiếp`".
5. Report in Vietnamese, short; don't copy it into the Log. State as fact only what a command or image showed:
   Đã làm · Đã kiểm tra · Chưa thử được / đã giả định · Cậu cần làm (đánh số) · Link · **Tiếp theo: P## · tên · model · effort** (thêm "song song với P##" nếu `next` báo).

Stop early only for missing access or a secret, or a destructive action outside this repo.
