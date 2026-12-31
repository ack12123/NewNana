#!/usr/bin/env python3
"""按段统计方法进入次数（不依赖时间戳），定位是否存在空转热点。"""
import sys
import mmap
from collections import Counter

PATH = sys.argv[1]
SEG_MB = int(sys.argv[2]) if len(sys.argv) > 2 else 120

KEYS = [
    'doFrame', 'performTraversals', 'nSyncAndDrawFrame', 'dispatchDraw',
    'runRecomposeAndApplyChanges', 'nativePollOnce', 'Recomposer',
    'findSemanticsModifierNodeToGetBounds', 'propertiesDeleted',
    'LayoutNode  detach', 'rectInParent',
]

f = open(PATH, 'rb')
size = f.seek(0, 2)
mm = mmap.mmap(f.fileno(), 0, access=mmap.ACCESS_READ)
d = memoryview(mm)

methods, threads = {}, {}
enters = Counter()
thread_recs = Counter()
key_hits = Counter()
seg_start, seg_index, o, n = 32, 0, 32, size
records = 0


def report(upto, idx, records):
    print(f'\n===== 段 {idx}  offset={upto/1e6:.0f}MB  records={records:,} =====', flush=True)
    print('线程记录数: ' + ', '.join(f'{threads.get(t, t)}={c:,}' for t, c in thread_recs.most_common(4)), flush=True)
    print('-- 关键方法进入次数 --', flush=True)
    for k in KEYS:
        hit = [(methods.get(m, ''), c) for m, c in key_hits.items() if k in methods.get(m, '')]
        total = sum(c for _, c in hit)
        if total:
            names = '; '.join(f'{nm.splitlines()[0][:60]}={c:,}' for nm, c in hit[:3])
            print(f'  {k:38s} {total:>9,}   {names}', flush=True)
    print('-- 进入次数 Top 18 --', flush=True)
    for m, c in enters.most_common(18):
        print(f'  {c:>9,}  {methods.get(m, f"<{m}>")[:100]}', flush=True)


while o + 2 <= n:
    tid = d[o] | d[o + 1] << 8
    if tid:
        if o + 10 > n:
            break
        mv = d[o + 2] | d[o + 3] << 8 | d[o + 4] << 16 | d[o + 5] << 24
        idx = mv >> 2
        if (mv & 3) == 0:
            enters[idx] += 1
            nm = methods.get(idx)
            if nm is not None:
                for k in KEYS:
                    if k in nm:
                        key_hits[idx] += 1
                        break
        thread_recs[tid] += 1
        records += 1
        o += 10
    else:
        op = d[o + 2]
        if op == 1:
            ln = d[o + 3] | d[o + 4] << 8
            line = bytes(d[o + 5:o + 5 + ln]).decode('utf-8', 'replace')
            if '\t' in line:
                hid, rest = line.split('\t', 1)
                try:
                    methods[int(hid, 16) >> 2] = rest.strip()
                except ValueError:
                    pass
            o += 5 + ln
        elif op == 2:
            enc = d[o + 3] | d[o + 4] << 8
            ln = d[o + 5] | d[o + 6] << 8
            threads[enc] = bytes(d[o + 7:o + 7 + ln]).decode('utf-8', 'replace')
            o += 7 + ln
        else:
            print('desync', op, o, flush=True)
            break

    if o - seg_start >= SEG_MB * 1024 * 1024:
        report(o, seg_index, records)
        seg_index += 1
        seg_start = o
        enters.clear(); thread_recs.clear(); key_hits.clear()

report(o, seg_index, records)
print(f'\ndone {records:,} records, offset={o/1e6:.1f}MB', flush=True)
