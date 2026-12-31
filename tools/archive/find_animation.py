#!/usr/bin/env python3
"""找出一帧一动画的源头：进入 Compose 动画相关方法时，打印外层调用栈。"""
import sys
import mmap
from collections import Counter

PATH = sys.argv[1]
SKIP_MB = int(sys.argv[2]) if len(sys.argv) > 2 else 0

TARGET_FILES = [
    'readObserverOf$lambda$0',
    'observeReads',
    'sendApplyNotifications',
]

f = open(PATH, 'rb')
size = f.seek(0, 2)
mm = mmap.mmap(f.fileno(), 0, access=mmap.ACCESS_READ)
d = memoryview(mm)
print(f'total {size/1e6:.1f} MB', flush=True)

methods, threads = {}, {}
stacks = {}
hits = {t: Counter() for t in TARGET_FILES}
counts = Counter()
target_idx = {}
o, n = 32, size
records = 0
skip = SKIP_MB * 1024 * 1024


def short(idx):
    return methods.get(idx, f'<{idx}>').split('\t')[0]


while o + 2 <= n:
    tid = d[o] | d[o + 1] << 8
    if tid:
        if o + 10 > n:
            break
        mv = d[o + 2] | d[o + 3] << 8 | d[o + 4] << 16 | d[o + 5] << 24
        idx = mv >> 2
        st = stacks.get(tid)
        if st is None:
            st = stacks[tid] = []
        if (mv & 3) == 0:
            tag = target_idx.get(idx)
            if tag and o > skip:
                counts[tag] += 1
                if not any(target_idx.get(x) for x in st[-3:]):
                    path = tuple(short(x) for x in reversed(st[-18:]))
                    hits[tag][path] += 1
            st.append(idx)
        else:
            if st:
                if st[-1] == idx:
                    st.pop()
                else:
                    for j in range(len(st) - 1, -1, -1):
                        if st[j] == idx:
                            del st[j:]
                            break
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
                    mid = int(hid, 16) >> 2
                except ValueError:
                    o += 5 + ln
                    continue
                methods[mid] = rest.strip()
                for t in TARGET_FILES:
                    if t in rest:
                        target_idx[mid] = t
                        break
            o += 5 + ln
        elif op == 2:
            enc = d[o + 3] | d[o + 4] << 8
            ln = d[o + 5] | d[o + 6] << 8
            threads[enc] = bytes(d[o + 7:o + 7 + ln]).decode('utf-8', 'replace')
            o += 7 + ln
        else:
            print('desync', op, o)
            break

print(f'records={records:,}', flush=True)
for tag, cnt in counts.most_common():
    print(f'\n===== {tag}  {cnt:,} 次 =====', flush=True)
    for path, c in hits[tag].most_common(5):
        print(f'  [{c:,} 次]', flush=True)
        for i, fr in enumerate(path):
            print('   ' + '  ' * i + '← ' + fr[:96], flush=True)
