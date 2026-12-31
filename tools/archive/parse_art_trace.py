#!/usr/bin/env python3
"""解析 ART V1 streaming method trace（10 字节记录：u16 tid + u32 method/action + u32 cpu_diff）。

用途：统计每个线程的调用次数、每个方法的“进入”次数、以及线程 CPU 时间，
用来定位空闲时到底是什么在逐帧空转。
"""
import sys
import time
from collections import Counter, defaultdict

PATH = sys.argv[1]
LIMIT_MB = int(sys.argv[2]) if len(sys.argv) > 2 else 200

data = open(PATH, 'rb').read(LIMIT_MB * 1024 * 1024)
print(f'read {len(data)/1e6:.1f} MB of {PATH}')

# header: magic(4) version(2) headerLen(2) startTime(8) recordSize(2) pad -> 32
REC = data[16] | data[17] << 8
print(f'version=0x{(data[4] | data[5] << 8):04x} headerLen={data[6] | data[7] << 8} recordSize={REC}')
assert REC == 10, REC

o = 32
n = len(data)
methods = {}           # index -> line
threads = {}           # encoding -> name
enters = Counter()     # method index -> enter count
exits = Counter()
per_thread = Counter() # encoding -> record count
cpu_us = Counter()     # encoding -> thread cpu us
first_ts = data[8:16]
records = 0
desync = None

while True:
    if o + 2 > n:
        break
    tid = data[o] | data[o + 1] << 8
    if tid:
        if o + REC > n:
            break
        mv = data[o + 2] | data[o + 3] << 8 | data[o + 4] << 16 | data[o + 5] << 24
        ts = data[o + 6] | data[o + 7] << 8 | data[o + 8] << 16 | data[o + 9] << 24
        idx = mv >> 2
        if (mv & 3) == 0:
            enters[idx] += 1
        else:
            exits[idx] += 1
        per_thread[tid] += 1
        cpu_us[tid] += ts
        records += 1
        o += REC
    else:
        if o + 3 > n:
            break
        op = data[o + 2]
        if op == 1:
            if o + 5 > n:
                break
            ln = data[o + 3] | data[o + 4] << 8
            line = data[o + 5:o + 5 + ln].decode('utf-8', 'replace')
            if '\t' in line:
                hexid, rest = line.split('\t', 1)
                try:
                    methods[int(hexid, 16) >> 2] = rest.strip()
                except ValueError:
                    pass
            o += 5 + ln
        elif op == 2:
            if o + 7 > n:
                break
            enc = data[o + 3] | data[o + 4] << 8
            ln = data[o + 5] | data[o + 6] << 8
            threads[enc] = data[o + 7:o + 7 + ln].decode('utf-8', 'replace')
            o += 7 + ln
        else:
            desync = f'unknown op {op} at {o}'
            break

print(f'records={records:,} methods={len(methods)} threads={len(threads)} parsed={o/1e6:.1f}MB desync={desync}')

print('\n== 线程分布（记录数 / CPU 时间） ==')
for enc, cnt in per_thread.most_common(12):
    print(f'{threads.get(enc, f"#{enc}"):32s} {cnt:>10,}  {cpu_us[enc]/1000.0:9.1f} ms')

print('\n== 方法进入次数 Top 40 ==')
for idx, cnt in enters.most_common(40):
    print(f'{cnt:>9,}  {methods.get(idx, f"<{idx}>")[:120]}')

print('\n== 未解析到名字的记录数 ==')
missing = sum(c for i, c in enters.items() if i not in methods)
print(missing)
