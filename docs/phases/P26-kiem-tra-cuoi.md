Status: TODO
Needs: P25
Touches: studio/**, docs/notes/**
Model: Antigravity · Gemini Neon · high — fresh eyes, in a new conversation
Chain: no
Deploy: yes
Read: docs/spec/product.md, docs/DESIGN.md, AGENTS.md

# P26 · Kiểm tra cuối

## Goal
A stranger's look at the finished app: find what is wrong, prove it, fix it.

## Fixed
- You did not build this. Report only lost work, crashes, wrong results, lag by design (work per frame on the main thread), things that can't be reached, and breaches of `docs/DESIGN.md`. Each with a failing test or a picture. Then fix them, worst first.
- By script, without a phone: 500 random edits on both sides with undo and redo to the start; the app killed after each of 50 edits loses at most the last one; a project with 60 clips, 20 titles and 5 sounds opens and scrolls without work on the main thread beyond drawing.
- Last, only if the download stays under 60 MB and it takes less than half a day: translating captions between Vietnamese and English, from `old/ml/translate`, with just those two models. Otherwise write in the notes why not.
- List in the notes what in `old/` is still read by anything. The user decides when that folder goes.

## Done when
- [ ] the list of findings with proof, each fixed or with a reason
- [ ] the three scripts pass on GitHub
- [ ] README says in ten Vietnamese lines what Cosmos is, how to install it and what it is based on
- [ ] the APK is on GitHub

## Not now
- new features

## Log
