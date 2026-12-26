"""Turns smoke.tsv and device.tsv into the table of docs/perf. Run by scripts/phone/smoke.sh.

    python scripts/phone/report.py SMOKE.tsv DEVICE.tsv NOTE yes|no
"""

import datetime
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


def read(path):
    lines = Path(path).read_text(encoding='utf-8').splitlines()
    return dict(line.split('\t', 1) for line in lines if '\t' in line)


def rows(m):
    """What, target, measured, whether it holds (None: nothing to judge)."""
    def num(key):
        try:
            return float(m[key])
        except (KeyError, ValueError):
            return float('nan')

    interval = 1000 / num('display_hz')
    return [
        ('Finger moves: the preview follows', 'a picture in the next frame',
         f"1 layer: {m.get('scrub_1layer_pictures_per_s')} pictures/s, longest wait "
         f"{m.get('scrub_1layer_longest_gap_ms')} ms; 3 layers: "
         f"{m.get('scrub_3layers_pictures_per_s')} pictures/s, "
         f"{m.get('scrub_3layers_longest_gap_ms')} ms",
         num('scrub_1layer_longest_gap_ms') <= 2 * interval
         and num('scrub_3layers_longest_gap_ms') <= 2 * interval),
        ('Finger stops: exact frame, 1 layer', '100 ms',
         f"{m.get('stop_1layer_ms')} ms (worst {m.get('stop_1layer_worst_ms')})",
         num('stop_1layer_ms') <= 100),
        ('Finger stops: exact frame, 3 layers', '150 ms',
         f"{m.get('stop_3layers_ms')} ms (worst {m.get('stop_3layers_worst_ms')})",
         num('stop_3layers_ms') <= 150),
        ('Timeline drag, fling, pinch', f'P95 under {interval:.1f} ms, no gap over 50 ms',
         f"P95 {m.get('timeline_p95_ms')} ms, {m.get('timeline_slow_percent')} % slow, "
         f"longest gap {m.get('timeline_longest_gap_ms')} ms",
         num('timeline_p95_ms') <= interval and num('timeline_longest_gap_ms') <= 50),
        ('**First 10 s after import**, proxies not ready (one run)', 'at least 24 fps',
         f"{m.get('first10s_fps')} fps, longest freeze {m.get('first10s_longest_gap_ms')} ms",
         num('first10s_fps') >= 24),
        ('Tap play: first new picture (sound not measured)', '150 ms',
         f"{m.get('tap_play_ms')} ms", num('tap_play_ms') <= 150),
        ('Playback 1080p30, 3 layers, 2 effects (sound not measured)', 'at least 29 fps',
         f"{m.get('playback_3layers_fps')} fps (lowest {m.get('playback_3layers_lowest_fps')}), "
         f"longest freeze {m.get('playback_3layers_longest_gap_ms')} ms",
         num('playback_3layers_fps') >= 29),
        ('Split, delete, undo: tap to drawn frame', f'next frame (2 × {interval:.1f} ms)',
         f"{m.get('edit_ms')} ms (worst {m.get('edit_worst_ms')})",
         num('edit_ms') <= 2 * interval),
        ('Open a project: first picture', '500 ms', f"{m.get('open_ms')} ms",
         num('open_ms') <= 500),
        ('Memory while editing', 'under 400 MB PSS',
         f"{m.get('memory_mb')} MB (while proxies are made: {m.get('first10s_memory_mb')})",
         max(num('memory_mb'), num('first10s_memory_mb')) < 400),
        ('Export 42 s of 1080p30, 3 layers', 'under 60 s, plays to its end',
         f"{m.get('export_s')} s, {m.get('export_size')}; last picture at "
         f"{m.get('export_last_picture_s')} of {m.get('export_expected_s')} s; "
         f"decoded whole on the PC: {m.get('export_decoded', 'not checked')}",
         num('export_s') < 60
         and num('export_last_picture_s') > num('export_expected_s') - 0.2
         and m.get('export_decoded', 'yes') == 'yes'),
        ('Proxies of 3 × 43 s of video ready', '(no target)',
         f"{m.get('proxies_s')} s after the import began ({m.get('proxies_made')} of 3 made); "
         f"import {m.get('import_ms')} ms", None),
    ]


def main():
    smoke, device, note, write = sys.argv[1:]
    sys.stdout.reconfigure(encoding='utf-8')
    m, d = read(smoke), read(device)
    today = datetime.date.today().isoformat()
    marks = {True: 'yes', False: '**no**', None: ''}
    build = 'debug (don\'t judge by it)' if d.get('debuggable') == 'yes' else 'benchmark'
    out = [
        f"# {d['ro.product.brand']} {d['ro.product.model']}, {today}" + (f' ({note})' if note else ''),
        '',
        f"{d['ro.soc.model']} chip, {int(d['ram_kb']) / 1024 / 1024:.1f} GB RAM, Android "
        f"{d['ro.build.version.release']}, screen {d['size']} at {m.get('display_hz')} Hz. "
        f"Build {build}, commit {d['commit']}. Battery after the run {d['battery']}.",
        '',
        'One run of `scripts/phone/smoke.sh`; each number is the median of 5 unless it says so.',
        '',
        '| What | Target | Measured | Holds |',
        '|---|---|---|---|',
    ]
    out += [f'| {a} | {b} | {c} | {marks[ok]} |' for a, b, c, ok in rows(m)]
    text = '\n'.join(out) + '\n'
    print(text)
    print('run:', m.get('end'))
    if m.get('end') != 'ok':
        sys.exit(1)
    if write == 'yes':
        name = re.sub(r'[^a-z0-9]+', '-', f"{d['ro.product.brand']} {d['ro.product.model']}".lower())
        path = ROOT / 'docs/perf' / f'{name}-{today}.md'
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding='utf-8', newline='\n')
        print('written:', path.relative_to(ROOT).as_posix())


if __name__ == '__main__':
    main()
