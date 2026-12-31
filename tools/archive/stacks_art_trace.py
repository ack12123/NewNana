#!/usr/bin/env python3
"""抓取热点方法的调用栈：谁在反复 detach 节点 / 重算语义。"""
import sys
import mmap
from collections import Counter

PATH = sys.argv[1]
SKIP_MB = int(sys.argv[2]) if len(sys.argv) > 2 else 600

TARGETS = {
    'LayoutNode\tdetach': 'detach',
    'deactivateCurrentGroup': 'deactivateGroup',
    'findSemanticsModifierNodeToGetBounds': 'semanticsBounds',
    'propertiesDeleted': 'propsDeleted',
    'removeCurrentGroup': 'removeGroup',
}

f = open(PATH, 'rb')
size = f.seek(0, 2)
mm = mmap.mmap(f.fileno(), 0, access=mmap.ACCESS_READ)
d = memoryview(mm)

methods, threads = {}, {}
stacks = {}
hits = {v: Counter() for v in TARGETS.values()}
target_idx = {}
counts = Counter()
o, n = 32, size
records = 0
skip = SKIP_MB * 1024 * 1024

while o + 2 <= n:
    tid = d[o] | d[o + 1] << 8
    if tid:
        if o + 10 > n:
            break
        mv = d[o + 2] | d[o + 3] << 8 | d[o + 4] << 16 | d[o + 5] << 24
        idx = mv >> 2
        if (mv & 3) == 0:
            st = stacks.get(tid)
            if st is None:
                st = stacks[tid] = []
            tag = target_idx.get(idx)
            if tag and o > skip:
                counts[tag] += 1
                if len(st) > 2:
                    path = tuple(' | '.join(methods.get(x, f'<{x}>').split(chr(9))[0:2]) for x in reversed(st[-16:]))
                    hits[tag][path] += 1
            st.append(idx)
        else:
            st = stacks.get(tid)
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
                for k, v in TARGETS.items():
                    if k in rest:
                        target_idx[mid] = v
            o += 5 + ln
        elif op == 2:
            enc = d[o + 3] | d[o + 4] << 8
            ln = d[o + 5] | d[o + 6] << 8
            threads[enc] = bytes(d[o + 7:o + 7 + ln]).decode('utf-8', 'replace')
            o += 7 + ln
        else:
            print('desync', op, o)
            break

print(f'records={records:,}')
for tag, cnt in counts.items():
    print(f'\n===== {tag}  触发 {cnt:,} 次，Top 调用栈 =====')
    for path, c in hits[tag].most_common(4):
        print(f'  [{c:,} 次]')
        for i, frame in enumerate(path):
            print('   ' * 0 + '  ' * (i + 1) + '← ' + frame[:100])
