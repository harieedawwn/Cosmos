"""Says where the time went in a text trace of scripts/phone/smoke.sh --trace.

    python scripts/phone/trace.py TRACE.txt [PACKAGE]

Two tables: the app's named sections (how often, how long), and the threads of the whole phone that
ran most. With a wide gap between a section's running time and its length it was waiting.
"""

import re
import sys
from collections import defaultdict

LINE = re.compile(r'^\s*(.+?)-(\d+)\s+(?:\(\s*(\d+|-+)\)\s+)?\[(\d+)\]\s+\S+\s+([\d.]+): (\w+): (.*)$')
SWITCH = re.compile(r'prev_comm=(.*?) prev_pid=(\d+) .*?next_comm=(.*?) next_pid=(\d+)')


def median(values):
    return sorted(values)[len(values) // 2]


def main():
    path = sys.argv[1]
    sys.stdout.reconfigure(encoding='utf-8')
    open_sections = defaultdict(list)
    lengths = defaultdict(list)
    ran = defaultdict(float)
    on_cpu = {}
    first = last = None
    with open(path, encoding='utf-8', errors='replace') as lines:
        for line in lines:
            m = LINE.match(line)
            if not m:
                continue
            comm, tid, _, cpu, at, event, rest = m.groups()
            at = float(at)
            first = at if first is None else first
            last = at
            if event == 'sched_switch':
                s = SWITCH.search(rest)
                if not s:
                    continue
                if cpu in on_cpu:
                    name, since = on_cpu[cpu]
                    ran[name] += at - since
                on_cpu[cpu] = (f'{s.group(3)}-{s.group(4)}', at)
            elif event == 'tracing_mark_write':
                if rest.startswith('B|'):
                    open_sections[tid].append((rest.split('|', 2)[2], at))
                elif rest.startswith('E') and open_sections[tid]:
                    name, since = open_sections[tid].pop()
                    lengths[name].append((at - since) * 1000)
    if first is None:
        sys.exit('no events in ' + path)
    print(f'{last - first:.1f} s traced\n')
    print('| Section | Times | Median ms | Longest ms | Sum ms |\n|---|---|---|---|---|')
    ours = {k: v for k, v in lengths.items() if k.startswith('cosmos:')}
    others = sorted((kv for kv in lengths.items() if kv[0] not in ours), key=lambda kv: -sum(kv[1]))[:20]
    for name, v in sorted(ours.items()) + others:
        print(f'| {name[:60]} | {len(v)} | {median(v):.1f} | {max(v):.1f} | {sum(v):.0f} |')
    print('\n| Thread | Ran ms | Share of one core |\n|---|---|---|')
    busy = [(k, v) for k, v in ran.items() if not k.startswith('swapper')]
    for name, v in sorted(busy, key=lambda kv: -kv[1])[:25]:
        print(f'| {name} | {v * 1000:.0f} | {100 * v / (last - first):.0f} % |')


if __name__ == '__main__':
    main()
