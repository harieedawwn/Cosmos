# Reference code

Pinned copies to read and adapt. Not part of the build. Checked on 2026-12-26.

| Folder | Source, version | Licence | Use it for |
|---|---|---|---|
| `trimo/` | github.com/nexckycort/trimo `f610ac0` | MIT | proxies with dense key frames, seek pacing, reverse, how to measure |
| `clearcut/` | github.com/SysAdminDoc/ClearCut `997fdaa` | MIT | decoder leases, thermal and preview policies, beat detection |
| `absentmotion-4.4.1/` | github.com/Comett1225/AbsentMotion `v4.4.1` | Apache-2.0 | easing, preview cache. easing and preview cache only |
| `absentmotion-6.1.0/` | the same, `6.1.0`, from the zip the user gave on 2026-12-28 | Apache-2.0 (its README: 5.5 and later) | a preview that edits don't rebuild: engine thread, decoders that live on, sound mixer and clock; point tracker (`tracking/`, with its model) and in-between frames (`slowmo/`). **Versions 5.0 to 5.4.6 are GPL-3.0, and FFamp is partly LGPL: never copy from those.** Anything adapted keeps `NOTICE`, and the app's licence screen shows its credit line |

The app itself started from github.com/ideaconnect/clipra `487ce18`, Apache-2.0, without its brand graphics, store listing and planning files.
