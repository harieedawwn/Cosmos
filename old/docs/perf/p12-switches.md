# P12: each switch of PreviewTuning

OPPO CPH2579, commit b1444dc. Made by `scripts/phone/p02.sh --switches`; medians of 5. Off is measured at the start and at the end; better means better than both by over 5 %.

| Switch | What | Off | Off again | On | Better |
|---|---|---|---|---|---|
| Sheets | Project opens to its first picture, ms | 967.4 | 965.5 | 1533.9 | **worse** |
| Sheets | Timeline frames P95, ms | 24.8 | 21.9 | 23.4 | same |
| Sheets | Timeline frames late, % | 54.2 | 42.8 | 37.5 | yes |
| Sheets | Peak memory, MB PSS | 188 | 176.9 | 0 | yes |
| Sheets | Proxies of 3 x 43 s ready, s | 48.6 | 37.7 | 37.9 | same |
| Sheets | Timeline, longest gap ms | 82.9 | 546.8 | 961.3 | **worse** |
| Clock | Project opens to its first picture, ms | 967.4 | 965.5 | 783.6 | yes |
| Clock | Timeline frames P95, ms | 24.8 | 21.9 | 20.7 | same |
| Clock | Timeline frames late, % | 54.2 | 42.8 | 31.3 | yes |
| Clock | Peak memory, MB PSS | 188 | 176.9 | 0 | yes |
| Clock | Proxies of 3 x 43 s ready, s | 48.6 | 37.7 | 1.2 | yes |
| Clock | Timeline, longest gap ms | 82.9 | 546.8 | 961.4 | **worse** |
| Strips | Scrub 1 layer, new pictures/s | 10.8 | 18.9 | 17.9 | same |
| Strips | Scrub 3 layers, new pictures/s | 8.9 | 9.9 | 10.9 | yes |
| Strips | Exact frame after the finger stops, 1 layer, ms | 124 | 109.5 | 75.5 | yes |
| Strips | Exact frame after the finger stops, 3 layers, ms | 143.3 | 164.7 | 128.9 | yes |
| Strips | Project opens to its first picture, ms | 967.4 | 965.5 | 983.8 | same |
| Strips | Peak memory, MB PSS | 188 | 176.9 | 183 | same |
| Strips | Proxies of 3 x 43 s ready, s | 48.6 | 37.7 | 1 | yes |
| Strips | Scrub 1 layer, pictures/s without filmstrip ones | 10.8 | 18.9 | 9.8 | **worse** |
| Strips | Scrub 3 layers, pictures/s without filmstrip ones | 8.9 | 9.9 | 4.9 | **worse** |
| Strips | Scrub 1 layer, longest freeze ms | 243 | 162 | 197.7 | same |
| Strips | Scrub 3 layers, longest freeze ms | 231.1 | 216.8 | 251.8 | **worse** |
| Strips | Finger stops, 1 layer, exact and no key frame, ms | 145.9 | 109.5 | 75.5 | yes |
| Strips | Finger stops, 3 layers, exact and no key frame, ms | 175.7 | 164.7 | 128.9 | yes |
| Warm | Project opens to its first picture, ms | 967.4 | 965.5 | 651 | yes |
| Warm | Peak memory, MB PSS | 188 | 176.9 | 0 | yes |
| Warm | Proxies of 3 x 43 s ready, s | 48.6 | 37.7 | 0.9 | yes |
| all four | First 10 s after import, fps | 25.2 |  | 25.3 | same |
| all four | First 10 s, longest freeze ms | 216.8 |  | 283.3 | **worse** |
| all four | Scrub 1 layer, new pictures/s | 10.8 | 18.9 | 14.8 | same |
| all four | Scrub 3 layers, new pictures/s | 8.9 | 9.9 | 10 | same |
| all four | Exact frame after the finger stops, 1 layer, ms | 124 | 109.5 | 113.3 | same |
| all four | Exact frame after the finger stops, 3 layers, ms | 143.3 | 164.7 | 213.3 | **worse** |
| all four | Project opens to its first picture, ms | 967.4 | 965.5 | 674.5 | yes |
| all four | Playback 3 layers, fps | 29 |  | 29.4 | same |
| all four | Playback 3 layers, longest freeze ms | 111.1 |  | 74.4 | yes |
| all four | Tap play, ms | 141.9 |  | 139.8 | same |
| all four | Timeline frames P95, ms | 24.8 | 21.9 | 21.4 | same |
| all four | Timeline frames late, % | 54.2 | 42.8 | 22.2 | yes |
| all four | Peak memory, MB PSS | 188 | 176.9 | 200.9 | **worse** |
| all four | Proxies of 3 x 43 s ready, s | 48.6 | 37.7 | 47.1 | same |
| all four | Export 42 s, s | 56.2 |  | 56.2 | same |
| all four | Scrub 1 layer, pictures/s without filmstrip ones | 10.8 | 18.9 | 5.9 | **worse** |
| all four | Scrub 3 layers, pictures/s without filmstrip ones | 8.9 | 9.9 | 5 | **worse** |
| all four | Scrub 1 layer, longest freeze ms | 243 | 162 | 215 | same |
| all four | Scrub 3 layers, longest freeze ms | 231.1 | 216.8 | 217.6 | same |
| all four | Finger stops, 1 layer, exact and no key frame, ms | 145.9 | 109.5 | 113.3 | same |
| all four | Finger stops, 3 layers, exact and no key frame, ms | 175.7 | 164.7 | 213.9 | **worse** |
| all four | Timeline, longest gap ms | 82.9 | 546.8 | 82.9 | same |

## Trace: all-trace

23.2 s traced

| Section | Times | Median ms | Longest ms | Sum ms |
|---|---|---|---|---|
| cosmos:chase | 195 | 21.6 | 108.7 | 4523 |
| cosmos:draw | 319 | 1.6 | 210.9 | 5652 |
| cosmos:open | 5 | 63.7 | 140.0 | 385 |
| cosmos:setComposition | 1 | 78.8 | 78.8 | 79 |
| load:ProgressiveMediaPeriod$ExtractingLoadable | 16 | 1267.8 | 10652.3 | 36301 |
| monitorAppliedThread | 3 | 27.6 | 19824.2 | 19876 |
| monitorActiveThread | 3 | 2.3 | 19846.8 | 19850 |
| waitForever | 2871 | 1.0 | 24.5 | 15355 |
| OE_thread | 880 | 8.8 | 17.1 | 7708 |
| PF | 880 | 7.4 | 10.4 | 6049 |
| Drawing  0.00  0.00 720.00 1612.00 | 808 | 6.0 | 26.4 | 5072 |
| bindApplication | 4 | 640.7 | 2351.4 | 3513 |
| handle_dec_start_msg | 1005 | 3.1 | 22.4 | 3383 |
| traversal | 852 | 2.9 | 200.6 | 3160 |

## Trace: off-trace

23.6 s traced

| Section | Times | Median ms | Longest ms | Sum ms |
|---|---|---|---|---|
| cosmos:chase | 183 | 24.4 | 105.4 | 4922 |
| cosmos:draw | 183 | 31.8 | 282.3 | 7436 |
| cosmos:open | 7 | 60.9 | 76.0 | 419 |
| cosmos:setComposition | 1 | 58.7 | 58.7 | 59 |
| load:ProgressiveMediaPeriod$ExtractingLoadable | 14 | 1082.7 | 10548.1 | 38068 |
| monitorAppliedThread | 3 | 28.2 | 19787.7 | 19841 |
| monitorActiveThread | 2 | 19814.1 | 19814.1 | 19815 |
| waitForever | 2737 | 0.8 | 36.0 | 15150 |
| OE_thread | 885 | 8.9 | 28.9 | 8080 |
| PF | 885 | 7.3 | 15.6 | 6296 |
| Drawing  0.00  0.00 720.00 1612.00 | 812 | 6.7 | 24.4 | 5673 |
| traversal | 855 | 3.7 | 213.0 | 3698 |
| draw-VRI[SmokeActivity] | 746 | 3.6 | 35.5 | 2989 |
| handle_dec_start_msg | 643 | 4.4 | 27.4 | 2827 |
