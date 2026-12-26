"""Writes docs/perf/p02.md and docs/perf/compat.md from the runs of scripts/phone/p02.sh."""

import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

# Row, its key in smoke.tsv, its target; True where more is better.
ROWS = [
    ('First 10 s after import, fps', 'first10s_fps', 24, True),
    ('First 10 s, longest freeze ms', 'first10s_longest_gap_ms', None, False),
    ('Scrub 1 layer, new pictures/s', 'scrub_1layer_pictures_per_s', 15, True),
    ('Scrub 3 layers, new pictures/s', 'scrub_3layers_pictures_per_s', 15, True),
    ('Exact frame after the finger stops, 1 layer, ms', 'stop_1layer_ms', 100, False),
    ('Exact frame after the finger stops, 3 layers, ms', 'stop_3layers_ms', 150, False),
    ('Project opens to its first picture, ms', 'open_ms', 700, False),
    ('Playback 3 layers, fps', 'playback_3layers_fps', 29, True),
    ('Playback 3 layers, longest freeze ms', 'playback_3layers_longest_gap_ms', None, False),
    ('Tap play, ms', 'tap_play_ms', 150, False),
    ('Timeline frames P95, ms', 'timeline_p95_ms', 16.7, False),
    ('Timeline frames late, %', 'timeline_slow_percent', None, False),
    ('Peak memory, MB PSS', 'memory_mb', 400, False),
    ('Proxies of 3 x 43 s ready, s', 'proxies_s', None, False),
    ('Export 42 s, s', 'export_s', 60, False),
]
# Step, the step it is compared with, the switch it adds.
STEPS = [
    ('background', 'before', 'Background'),
    ('proxies', 'before', 'Proxies'),
    ('redraw', 'proxies', 'Redraw'),
    ('together', 'redraw', 'Together'),
    ('ring', 'redraw', 'Ring'),
    ('openatonce', 'proxies', 'OpenAtOnce'),
    ('ladder', 'proxies', 'Ladder'),
]


def read(path):
    if not path.exists():
        return {}
    lines = path.read_text(encoding='utf-8').splitlines()
    return dict(line.split('\t', 1) for line in lines if '\t' in line)


def number(run, key):
    try:
        value = float(run[key])
        return None if value != value else value
    except (KeyError, ValueError):
        return None


def shown(value):
    return '' if value is None else f'{value:g}'


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    runs = Path(sys.argv[1])
    of = {p.stem: read(p) for p in runs.glob('*.tsv')}
    before, after, device = of.get('before', {}), of.get('after', {}), of.get('device', {})
    out = [
        '# P02: before and after', '',
        f"{device.get('ro.product.brand', '?')} {device.get('ro.product.model', '?')}, commit "
        f"{device.get('commit', '?')}. Made by `scripts/phone/p02.sh`; medians of 5 except the import. "
        'Before: every switch of `PreviewTuning` off. After: all on.', '',
        '| What | Target | Before | After | Holds |', '|---|---|---|---|---|',
    ]
    for name, key, target, more in ROWS:
        a, b = number(before, key), number(after, key)
        holds = ''
        if target is not None and b is not None:
            holds = 'yes' if (b >= target if more else b <= target) else '**no**'
        goal = '' if target is None else f"{'at least' if more else 'at most'} {target:g}"
        out.append(f'| {name} | {goal} | {shown(a)} | {shown(b)} | {holds} |')
    out += ['', f"Proxies before: {before.get('proxies_kind', '?')}; after: {after.get('proxies_kind', '?')}.",
            '', '## Each switch', '',
            'The same phone with the switch added to the run it is compared with.', '',
            '| Switch | What | Without | With | Better |', '|---|---|---|---|---|']
    for step, against, switch in STEPS:
        for name, key, _, more in ROWS:
            a, b = number(of.get(against, {}), key), number(of.get(step, {}), key)
            if a is None or b is None:
                continue
            better = 'same' if abs(b - a) <= 0.05 * abs(a) else ('yes' if (b > a) == more else '**no**')
            out.append(f'| {switch} | {name} | {shown(a)} | {shown(b)} | {better} |')
    failed = [f"{k}: {v.get('end', 'no end')}" for k, v in of.items() if k != 'device' and v.get('end') != 'ok']
    if failed:
        out += ['', 'Runs that did not finish: ' + '; '.join(failed) + '.']
    for name in sorted(runs.glob('*-trace.md')):
        out += ['', f'## Trace: {name.stem[:-6]}', '', name.read_text(encoding='utf-8').strip()]
    write('p02.md', out)

    compat = of.get('compat', {})
    files = [(k[7:], v.split('\t')) for k, v in compat.items() if k.startswith('compat:')]
    if files:
        out = ['# Files Cosmos opens', '',
               f"{device.get('ro.product.model', '?')}, commit {device.get('commit', '?')}. Each file of "
               '`scripts/phone/compat.sh` was imported, played 2 s, dragged through and exported (3 s).', '',
               '| File | Result | Played, fps | Moments while dragging | Export reads to, s |', '|---|---|---|---|---|']
        out += ['| ' + ' | '.join([name] + (v + [''] * 4)[:4]) + ' |' for name, v in files]
        write('compat.md', out)


def write(name, lines):
    path = ROOT / 'docs/perf' / name
    path.write_text('\n'.join(lines) + '\n', encoding='utf-8', newline='\n')
    print('\n'.join(lines))
    print('\nwritten:', path.relative_to(ROOT).as_posix())


if __name__ == '__main__':
    main()
