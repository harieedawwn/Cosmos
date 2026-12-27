# Files Cosmos opens

CPH2579, commit 438ce32 + key frames. Each file of `scripts/phone/compat.sh` was imported, played 2 s, dragged through and exported (3 s).

| File | Result | Played, fps | Moments while dragging | Export reads to, s |
|---|---|---|---|---|
| 1-vfr.mp4 | ok | 29.0 | 2 | 3.0 |
| 2-60fps.mp4 | ok | 28.5 | 2 | 3.0 |
| 3-hevc10-hlg.mp4 | refused at import | No decoder here for 10-bit video/hevc |  |  |
| 4-rotated.mp4 | ok | 27.5 | 2 | 3.0 |
| 5-no-sound.mp4 | ok | 28.5 | 2 | 3.0 |
| 6-odd-size.mp4 | ok | 28.5 | 2 | 3.0 |
| 7-photo-48mp.jpg | ok | 28.0 | 17 | 3.0 |
| 8-one-hour.mp4 | ok | 28.5 | 3 | 3.0 |
