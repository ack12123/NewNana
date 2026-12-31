#!/usr/bin/env python3
"""底栏切换 / 静置 / 内存 的实测脚本（真机 A/B 用）。

用法:
    python tools/archive/measure_perf.py --serial 94803d97 --label fixed --repeat 3

输出:
    - 静置 3 秒的帧数（应接近 0：无动画空转）
    - 切换窗口逐帧耗时（p50 / p90 / 最差 / >50ms 帧数）
    - 应用 PSS / Java 堆 / Graphics

坐标: 通过 uiautomator dump 自动找底栏四个 tab 的文字节点中心。
"""
import argparse
import re
import subprocess
import sys
import time

PKG = "com.tutupai.newnana"
TAB_LABELS = ["娜娜", "开心姐", "三梦", "设置"]

# gfxinfo framestats 列名 → 用表头动态定位（不同 Android 版本列数不同，实测 25 列）
COL_INTENDED = "IntendedVsync"
COL_COMPLETED = "FrameCompleted"
COL_INTERVAL = "FrameInterval"


def sh(cmd, check=False):
    # 不用 shell=True 的原生重定向（cmd.exe 不认 /dev/null），统一由 Python 吞掉输出。
    return subprocess.run(
        cmd, shell=True, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
        text=True, encoding="utf-8", errors="replace",
    )


def adb(serial, *args):
    return sh(f'adb -s {serial} {" ".join(args)}')


def find_tabs(serial):
    """返回 {label: (x, y)}，取自 uiautomator dump 的文字节点。"""
    adb(serial, "shell", "uiautomator dump /sdcard/_nn_ui.xml")
    r = adb(serial, "shell", "cat /sdcard/_nn_ui.xml")
    xml = r.stdout
    found = {}
    for m in re.finditer(r"<node[^>]*>", xml):
        node = m.group(0)
        tm = re.search(r'text="([^"]*)"', node)
        bm = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
        if not tm or not bm:
            continue
        text = tm.group(1).strip()
        if text not in TAB_LABELS:
            continue
        x1, y1, x2, y2 = (int(g) for g in bm.groups())
        cx, cy = (x1 + x2) // 2, (y1 + y2) // 2
        # 同名文字可能出现在页面正文里，取最靠下（底栏）的那个
        if text not in found or cy > found[text][1]:
            found[text] = (cx, cy)
    return found


def reset_gfx(serial):
    adb(serial, "shell", "dumpsys gfxinfo", PKG, "reset")


def read_frames(serial):
    """解析 framestats，返回 (帧耗时 ms 列表, 刷新间隔 ms)。"""
    r = adb(serial, "shell", "dumpsys gfxinfo", PKG, "framestats")
    out = r.stdout
    frames = []
    interval_ms = 16.7
    header = None
    for line in out.splitlines():
        line = line.strip()
        if line.startswith("Flags,") or line.startswith("Flags,"):
            header = [c.strip() for c in line.split(",") if c.strip()]
            continue
        if line.startswith("---") or not line:
            header = header if "---PROFILEDATA---" not in line else None
            continue
        parts = line.split(",")
        if header is None or len(parts) < len(header):
            continue
        try:
            vals = [int(p) for p in parts[: len(header)]]
        except ValueError:
            continue
        row = dict(zip(header, vals))
        vsync = row.get(COL_INTENDED, 0)
        done = row.get(COL_COMPLETED, 0)
        if done <= vsync:
            continue
        frames.append((done - vsync) / 1_000_000.0)
        if COL_INTERVAL in row:
            interval_ms = row[COL_INTERVAL] / 1_000_000.0
    return frames, interval_ms


def percentile(sorted_vals, p):
    if not sorted_vals:
        return None
    k = (len(sorted_vals) - 1) * p
    lo = int(k)
    hi = min(lo + 1, len(sorted_vals) - 1)
    return sorted_vals[lo] + (sorted_vals[hi] - sorted_vals[lo]) * (k - lo)


def stats(name, frames, interval_ms=16.7):
    if not frames:
        print(f"  {name}: 无数据")
        return
    s = sorted(frames)
    # 掉帧阈值按设备实际刷新间隔（120Hz ≈ 8.33ms）
    over1 = sum(1 for f in s if f > interval_ms)
    over2 = sum(1 for f in s if f > 2 * interval_ms)
    over50 = sum(1 for f in s if f > 50)
    print(
        f"  {name}: 帧数={len(s)}  p50={percentile(s, .5):.1f}ms  "
        f"p90={percentile(s, .9):.1f}ms  最差={s[-1]:.1f}ms  "
        f">1帧({interval_ms:.1f}ms)={over1}  >2帧={over2}  >50ms={over50}"
    )


def meminfo(serial):
    r = adb(serial, "shell", "dumpsys meminfo", PKG)
    out = r.stdout
    res = {}
    m = re.search(r"TOTAL\s+(\d+)", out)
    if m:
        res["PSS_KB"] = int(m.group(1))
    m = re.search(r"Java Heap:\s+(\d+)", out)
    if m:
        res["JavaHeap_KB"] = int(m.group(1))
    m = re.search(r"Graphics:\s+(\d+)", out)
    if m:
        res["Graphics_KB"] = int(m.group(1))
    return res


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial", required=True)
    ap.add_argument("--label", default="run")
    ap.add_argument("--repeat", type=int, default=3)
    args = ap.parse_args()

    serial = args.serial
    pid = adb(serial, "shell", "pidof", PKG).stdout.strip()
    if not pid:
        print("应用未运行，先启动")
        sys.exit(1)

    tabs = find_tabs(serial)
    missing = [t for t in TAB_LABELS if t not in tabs]
    if missing:
        print(f"未找到底栏节点: {missing}（当前页面可能不是主界面）")
        print("已找到:", tabs)
        sys.exit(1)
    print(f"[{args.label}] pid={pid}  底栏坐标: {tabs}")

    # 1) 静置：不应有任何帧产出
    time.sleep(3)
    reset_gfx(serial)
    time.sleep(3)
    idle, interval = read_frames(serial)
    print(f"[{args.label}] 刷新间隔≈{interval:.2f}ms（1000/{interval:.2f}≈{1000 / interval:.0f}Hz）")
    print(f"[{args.label}] 静置 3 秒")
    stats("idle", idle, interval)

    # 2) 切换：依次点 4 个 tab，循环若干轮
    print(f"[{args.label}] 切换测量（{args.repeat} 轮 × 4 次）")
    all_frames = []
    for rnd in range(args.repeat):
        reset_gfx(serial)
        for label in TAB_LABELS:
            x, y = tabs[label]
            adb(serial, "shell", f"input tap {x} {y}")
            time.sleep(1.0)
        fr, _ = read_frames(serial)
        stats(f"第{rnd + 1}轮", fr, interval)
        all_frames += fr
    print(f"[{args.label}] 切换汇总")
    stats("switch", all_frames, interval)

    # 3) 内存
    m = meminfo(serial)
    print(
        f"[{args.label}] 内存: PSS={m.get('PSS_KB', 0) / 1024:.1f}MB  "
        f"JavaHeap={m.get('JavaHeap_KB', 0) / 1024:.1f}MB  "
        f"Graphics={m.get('Graphics_KB', 0) / 1024:.1f}MB"
    )


if __name__ == "__main__":
    main()
