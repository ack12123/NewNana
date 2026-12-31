#!/usr/bin/env python3
"""残留问题复现脚本：切换 tab 后立刻点页面内容，看点击是否生效。

流程（每轮）：
    1) 回「娜娜」tab
    2) 点「设置」tab          ← 触发切换
    3) 等待 delay 毫秒
    4) 点「主题设置」这一行     ← 页面内容点击
    5) 1.5s 后 dump 界面，检查是否出现了主题页独有文案「Monet 取色」

同时抓 logcat 里 InputDispatcher 的丢事件记录。

用法:
    python tools/archive/measure_click.py --serial emulator-5554 --delays 0,100,300,600 --repeat 5
"""
import argparse
import re
import subprocess
import time

PKG = "com.tutupai.newnana"
HOME_TAB = "娜娜"
SETTINGS_TAB = "设置"
ROW_TEXT = "主题设置"
MARKER = "Monet 取色"  # 只在主题页出现
SETTINGS_MARKER = "导入本地音频"  # 只在设置页出现


def sh(cmd):
    return subprocess.run(
        cmd, shell=True, stdout=subprocess.PIPE, stderr=subprocess.DEVNULL,
        text=True, encoding="utf-8", errors="replace",
    )


def adb(serial, *args):
    return sh(f'adb -s {serial} {" ".join(args)}')


def dump(serial):
    adb(serial, "shell", "uiautomator dump /sdcard/_nn_click.xml")
    return adb(serial, "shell", "cat /sdcard/_nn_click.xml").stdout


def find_text(xml, text, bottom=False):
    """返回 text 节点中心坐标；bottom=True 时取最靠下的同名节点。"""
    best = None
    for m in re.finditer(r"<node[^>]*>", xml):
        node = m.group(0)
        tm = re.search(r'text="([^"]*)"', node)
        bm = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', node)
        if not tm or not bm or tm.group(1).strip() != text:
            continue
        x1, y1, x2, y2 = (int(g) for g in bm.groups())
        cy = (y1 + y2) // 2
        if best is None or (bottom and cy > best[1]):
            best = ((x1 + x2) // 2, cy)
    return best


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--serial", required=True)
    ap.add_argument("--delays", default="0,100,300,600")
    ap.add_argument("--repeat", type=int, default=5)
    args = ap.parse_args()
    serial = args.serial
    delays = [int(d) for d in args.delays.split(",")]

    # 冷启动一次，确保停留在主界面（根路由上按返回会直接退出应用，不能用 BACK 复位）
    adb(serial, "shell", "am start -n", f"{PKG}/.MainActivity")
    time.sleep(5)
    home = st = None
    for _ in range(6):
        xml = dump(serial)
        home = find_text(xml, HOME_TAB, bottom=True)
        st = find_text(xml, SETTINGS_TAB, bottom=True)
        if home and st:
            break
        time.sleep(1)
    # 「主题设置」这一行只在设置页存在；注意主题页顶栏标题也叫「主题设置」，
    # 必须同时校验设置页独有文案，否则会取到顶栏坐标。
    row = None
    for _ in range(6):
        adb(serial, "shell", f"input tap {st[0]} {st[1]}")
        time.sleep(2.0)
        xml = dump(serial)
        if SETTINGS_MARKER not in xml:
            continue  # 还没落到设置页
        row = find_text(xml, ROW_TEXT, bottom=True)
        if row:
            break
    if not (home and st and row):
        print("坐标获取失败", home, st, row)
        return
    print(f"tab 坐标 home={home} settings={st} 行坐标 {ROW_TEXT}={row}")

    adb(serial, "logcat", "-c")
    total = {d: [0, 0] for d in delays}  # delay -> [成功, 总次数]
    for rnd in range(args.repeat):
        for d in delays:
            adb(serial, "shell", f"input tap {home[0]} {home[1]}")
            time.sleep(1.2)
            adb(serial, "shell", f"input tap {st[0]} {st[1]}")
            if d:
                time.sleep(d / 1000.0)
            adb(serial, "shell", f"input tap {row[0]} {row[1]}")
            time.sleep(1.5)
            xml = dump(serial)
            ok = MARKER in xml
            total[d][0] += int(ok)
            total[d][1] += 1
            # 回到设置页（若已进主题页则按返回）
            if ok:
                adb(serial, "shell", "input keyevent KEYCODE_BACK")
                time.sleep(0.8)
        print(f"  第{rnd + 1}轮完成")

    print(f"\n[{serial}] 切换后点击成功率（点击「{ROW_TEXT}」→ 主题页出现「{MARKER}」）")
    for d in delays:
        ok, n = total[d]
        print(f"  切换后延迟 {d:>4}ms 点击: {ok}/{n} 成功")

    lg = adb(serial, "logcat", "-d", "-s", "InputDispatcher:V")
    drops = [
        ln for ln in lg.stdout.splitlines()
        if "dropping" in ln.lower() or "inconsistent" in ln.lower()
    ]
    print(f"\nlogcat 中 InputDispatcher 丢弃事件条数: {len(drops)}")
    for ln in drops[:10]:
        print("   ", ln.strip()[:200])


if __name__ == "__main__":
    main()
