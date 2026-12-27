"""Writes docs/perf/p02.md and compat.md, or p12-switches.md, from the runs of scripts/phone/p02.sh."""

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

# Rows only the switches need, besides those above.
SWITCH_ROWS = ROWS + [
    ('Scrub 1 layer, pictures/s without filmstrip ones', 'scrub_1layer_real_pictures_per_s', None, True),
    ('Scrub 3 layers, pictures/s without filmstrip ones', 'scrub_3layers_real_pictures_per_s', None, True),
    ('Scrub 1 layer, longest freeze ms', 'scrub_1layer_longest_gap_ms', None, False),
    ('Scrub 3 layers, longest freeze ms', 'scrub_3layers_longest_gap_ms', None, False),
    ('Finger stops, 1 layer, exact and no key frame, ms', 'stop_1layer_exact_ms', None, False),
    ('Finger stops, 3 layers, exact and no key frame, ms', 'stop_3layers_exact_ms', None, False),
    ('Timeline, longest gap ms', 'timeline_longest_gap_ms', None, False),
]
SWITCHES = [('sheets', 'Sheets'), ('clock', 'Clock'), ('strips', 'Strips'), ('warm', 'Warm'), ('all', 'all four')]


def sections(path):
    # The longest sections only: the thread list names the other apps on the person's phone.
    text = path.read_text(encoding='utf-8').split('| Thread |')[0].strip()
    head, _, rows = text.partition('|---|')
    kept = ('|---|' + rows).split('\n')[:15]
    return head + '\n'.join(kept)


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


def verdict(offs, on, more):
    """Better or worse only beyond both runs without the switch, and by more than 5 %."""
    low, high, margin = min(offs), max(offs), 0.05 * abs(max(offs))
    if low - margin <= on <= high + margin:
        return 'same'
    return 'yes' if (on > high) == more else '**worse**'


def unfinished(of):
    failed = [f"{k}: {v.get('end', 'no end')}" for k, v in of.items() if k != 'device' and v.get('end') != 'ok']
    return ['', 'Runs that did not finish: ' + '; '.join(failed) + '.'] if failed else []


def switches(runs, of):
    device = of.get('device', {})
    out = ['# P12: each switch of PreviewTuning', '',
           f"{device.get('ro.product.brand', '?')} {device.get('ro.product.model', '?')}, commit "
           f"{device.get('commit', '?')}. Made by `scripts/phone/p02.sh --switches`; medians of 5. "
           'Off is measured at the start and at the end; better means better than both by over 5 %.', '',
           '| Switch | What | Off | Off again | On | Better |', '|---|---|---|---|---|---|']
    for step, switch in SWITCHES:
        for name, key, _, more in SWITCH_ROWS:
            offs = [number(of.get(run, {}), key) for run in ('off', 'off-again')]
            on = number(of.get(step, {}), key)
            known = [v for v in offs if v is not None]
            if on is None or not known:
                continue
            cells = [switch, name, *map(shown, offs), shown(on), verdict(known, on, more)]
            out.append('| ' + ' | '.join(cells) + ' |')
    out += unfinished(of)
    for name in sorted(runs.glob('*-trace.md')):
        out += ['', f'## Trace: {name.stem[:-6]}', '', sections(name)]
    write('p12-switches.md', out)


def main():
    sys.stdout.reconfigure(encoding='utf-8')
    runs = Path(sys.argv[1])
    of = {p.stem: read(p) for p in runs.glob('*.tsv')}
    if '--switches' in sys.argv:
        return switches(runs, of)
    before, after, device = of.get('before', {}), of.get('after', {}), of.get('device', {})
    out = [
        '# P02: before and after', '',
        f"{device.get('ro.product.brand', '?')} {device.get('ro.product.model', '?')}, commit "
        f"{device.get('commit', '?')}. Made by `scripts/phone/p02.sh`; medians of 5 except the import. "
        'Before: 2026-12-27 without the changes of P02. After: with all that were kept.', '',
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
            '', 'Each change on its own: `p02-switches.md`.']
    out += unfinished(of)
    for name in sorted(runs.glob('*-trace.md')):
        out += ['', f'## Trace: {name.stem[:-6]}', '', sections(name)]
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
