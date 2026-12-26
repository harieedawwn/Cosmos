# Map

| Folder | What it is for |
|---|---|
| `app/` | entry point, navigation, icon |
| `core/model/` | the project document, edit commands, undo; pure Kotlin, tested on the JVM |
| `core/engine/` | decoding, compositor, preview, proxies, export; `render/transitions/` one file per transition, `color/` auto colour |
| `core/audio/` | mixing, waveforms, sound effects |
| `core/data/` | saving projects, settings |
| `core/testing/` | helpers for unit tests only: file links and full folders on Windows |
| `core/designsystem/`, `core/fonts/` | theme and shared controls |
| `feature/*` | one folder per screen group |
| `ml/*` | on-device captions, cutout, translation |
| `benchmark/`, `scripts/` | measurements, checks, setup |
| `reference/` | other people's code to learn from, never compiled |
