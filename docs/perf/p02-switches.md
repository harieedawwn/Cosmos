# P02: what each change did on its own

OPPO CPH2579, 2026-12-27, commit 5adea2c. Each change was a switch, measured alone against the run before it, medians of 5 except the import. Rows that a run did not measure under the same conditions are left out.

| Switch | What | Without | With | Better |
|---|---|---|---|---|
| Background | First 10 s after import, fps | 16.3 | 26.1 | yes |
| Background | First 10 s, longest freeze ms | 315.2 | 183.1 | yes |
| Proxies | First 10 s after import, fps | 16.3 | 17.6 | yes |
| Proxies | First 10 s, longest freeze ms | 315.2 | 348 | **no** |
| Proxies | Scrub 1 layer, new pictures/s | 0 | 0 | same |
| Proxies | Scrub 3 layers, new pictures/s | 0 | 0 | same |
| Proxies | Project opens to its first picture, ms | 1744.1 | 1761.4 | same |
| Proxies | Playback 3 layers, fps | 29.6 | 29.6 | same |
| Proxies | Playback 3 layers, longest freeze ms | 68.3 | 65.3 | same |
| Redraw | Scrub 1 layer, new pictures/s | 0 | 5.9 | yes |
| Redraw | Scrub 3 layers, new pictures/s | 0 | 2 | yes |
| Together | Scrub 1 layer, new pictures/s | 5.9 | 6.9 | yes |
| Together | Scrub 3 layers, new pictures/s | 2 | 2 | same |
| Together | Exact frame after the finger stops, 1 layer, ms | 209.4 | 159.5 | yes |
| Together | Exact frame after the finger stops, 3 layers, ms | 689 | 292 | yes |
| Ring | Scrub 1 layer, new pictures/s | 5.9 | 6 | same |
| Ring | Scrub 3 layers, new pictures/s | 2 | 1 | **no** |
| Ring | Exact frame after the finger stops, 1 layer, ms | 209.4 | 258.6 | **no** |
| Ring | Exact frame after the finger stops, 3 layers, ms | 689 | 838.6 | **no** |
| OpenAtOnce | Project opens to its first picture, ms | 1761.4 | 1546.7 | yes |
| Ladder | Playback 3 layers, fps | 29.6 | 29.8 | same |
| Ladder | Playback 3 layers, longest freeze ms | 65.3 | 66.8 | same |

Kept: Background, Proxies (the shorter decodes that Redraw and Together build on), Redraw, Together, OpenAtOnce, and Ladder, which changes nothing while the phone keeps up and is what the Auto quality follows. Removed: Ring, slower in every row.
