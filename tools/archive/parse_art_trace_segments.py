#!/usr/bin/env python3
"""ART V1 streaming method trace 分析（修正版）。

记录：u16 thread + u32 (method<<2|action) + u32 线程累计 CPU 时间(us)。
self-time = 该记录与同线程上一条记录的时间差，记到「当时栈顶方法」。
用于定位空闲时谁在烧 CPU。
"""
import sys
import mmap
import time
from collections import Counter

PATH = sys.argv[1]
SEG_MB = int(sys.argv[2]) if len(sys.argv) > 2 else 100

f = open(PATH, 'rb')
size = f.seek(0, 2)
mm = mmap.mmap(f.fileno(), 0, access=mmap.ACCESS_READ)
d = memoryview(mm)
print(f'total {size/1e6:.1f} MB', flush=True)

REC = 10
methods = {}
threads = {}
stacks = {}
last_ts = {}
self_us = Counter()
enters = Counter()
thread_us = Counter()
thread_recs = Counter()
main_cpu = 0

seg_start = 32
seg_index = 0
o = 32
n = size
t0 = time.time()
records = 0


def seg_report(upto, seg_index, records):
    print(f'\n===== 段 {seg_index}（偏移 {upto/1e6:.0f} MB，累计 {records:,} 条）=====', flush=True)
    print('-- 线程 CPU --', flush=True)
    for tid, us in thread_us.most_common(8):
        print(f'  {threads.get(tid, f"#{tid}"):34s} {us/1000:9.1f} ms  rec={thread_recs[tid]:,}', flush=True)
    print('-- self-time Top 25 --', flush=True)
    for idx, us in self_us.most_common(25):
        print(f'  {us/1000:9.1f} ms  enter={enters[idx]:>9,}  {methods.get(idx, f"<{idx}>")[:110]}', flush=True)


while o + 2 <= n:
    tid = d[o] | d[o + 1] << 8
    if tid:
        if o + REC > n:
            break
        mv = d[o + 2] | d[o + 3] << 8 | d[o + 4] << 16 | d[o + 5] << 24
        ts = d[o + 6] | d[o + 7] << 8 | d[o + 8] << 16 | d[o + 9] << 24
        idx = mv >> 2
        act = mv & 3
        st = stacks.get(tid)
        if st is None:
            st = stacks[tid] = []
        prev = last_ts.get(tid)
        delta = ts - prev if prev is not None else 0
        if delta < 0 or delta > 2_000_000:   # 回绕或异常跳变，丢弃
            delta = 0
        last_ts[tid] = ts
        if delta:
            self_us[st[-1] if st else -1] += delta
        thread_us[tid] += delta
        thread_recs[tid] += 1
        if act == 0:
            enters[idx] += 1
            st.append(idx)
        else:
            if st and st[-1] == idx:
                st.pop()
            elif st:
                for j in range(len(st) - 1, -1, -1):
                    if st[j] == idx:
                        del st[j:]
                        break
        records += 1
        o += REC
    else:
        if o + 3 > n:
            break
        op = d[o + 2]
        if op == 1:
            ln = d[o + 3] | d[o + 4] << 8
            line = bytes(d[o + 5:o + 5 + ln]).decode('utf-8', 'replace')
            if '\t' in line:
                hexid, rest = line.split('\t', 1)
                try:
                    methods[int(hexid, 16) >> 2] = rest.strip()
                except ValueError:
                    pass
            o += 5 + ln
        elif op == 2:
            enc = d[o + 3] | d[o + 4] << 8
            ln = d[o + 5] | d[o + 6] << 8
            threads[enc] = bytes(d[o + 7:o + 7 + ln]).decode('utf-8', 'replace')
            o += 7 + ln
        else:
            print(f'desync op={op} at {o}', flush=True)
            break

    if o - seg_start >= SEG_MB * 1024 * 1024:
        seg_report(o, seg_index, records)
        seg_index += 1
        seg_start = o
        self_us.clear()
        enters.clear()
        thread_us.clear()
        thread_recs.clear()

seg_report(o, seg_index, records)
print(f'\n解析结束 offset={o/1e6:.1f}MB records={records:,} 用时 {time.time()-t0:.0f}s', flush=True)
