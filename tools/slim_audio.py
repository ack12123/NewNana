#!/usr/bin/env python3
"""精简外部音频目录（默认 ../NewNana-audio）下的内置 MP3。

默认只做扫描和体积预估（不改任何文件）：
    python tools/slim_audio.py
确认后执行（需要 ffmpeg，含 libmp3lame；可放到 PATH 或用 --ffmpeg 指定）：
    python tools/slim_audio.py --apply --ffmpeg "<ffmpeg.exe 路径>"

规则（可按项目现状用参数调整）：
- 文件名/路径/扩展名大小写保持不变，AudioCatalog.kt 的 path 列表不受影响；
- 语音类统一单声道 44.1 kHz、默认 32 kbps；
- 文件夹名包含「吟唱 / 贝塔 / AI处理娜娜」的按音乐类处理，默认 64 kbps；
- 原文件平均码率已经不高于目标码率的直接跳过，不重复二压；
- --apply 先全部转码到暂存目录并解码校验，全部通过后把原文件打包到备份 zip，再原地替换。

注意：替换音频后需同步更新 README.md 与 docs/ASSETS.md 里的体积描述；
若 CI 或其它脚本校验音频哈希/数量，请一并更新。
"""
from __future__ import annotations

import argparse
import collections
import os
import shutil
import subprocess
import sys
import zipfile
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_AUDIO_ROOT = Path(
    os.environ.get("NEWNANA_AUDIO_DIR", PROJECT_ROOT.parent / "NewNana-audio")
)
AUDIO_EXTS = (".mp3", ".wav", ".flac", ".aac", ".m4a", ".ogg")

BITRATES = {
    (1, 1): [0, 32, 64, 96, 128, 160, 192, 224, 256, 288, 320, 352, 384, 416, 448],
    (1, 2): [0, 32, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320, 384],
    (1, 3): [0, 32, 40, 48, 56, 64, 80, 96, 112, 128, 160, 192, 224, 256, 320],
    (2, 1): [0, 32, 48, 56, 64, 80, 96, 112, 128, 144, 160, 176, 192, 224, 256],
    (2, 2): [0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160],
    (2, 3): [0, 8, 16, 24, 32, 40, 48, 56, 64, 80, 96, 112, 128, 144, 160],
}
SAMPLE_RATES = {3: [44100, 48000, 32000], 2: [22050, 24000, 16000], 0: [11025, 12000, 8000]}


def _frame_header(data: bytes, p: int):
    n = len(data)
    if p + 4 > n:
        return None
    b0, b1, b2, b3 = data[p], data[p + 1], data[p + 2], data[p + 3]
    if b0 != 0xFF or (b1 & 0xE0) != 0xE0:
        return None
    ver = (b1 >> 3) & 3
    layer = (b1 >> 1) & 3
    if ver == 1 or layer == 0:
        return None
    br_i = (b2 >> 4) & 0xF
    sr_i = (b2 >> 2) & 3
    if br_i in (0, 15) or sr_i == 3:
        return None
    vkey = 1 if ver == 3 else 2
    lkey = 3 if layer == 1 else (2 if layer == 2 else 1)
    kbps = BITRATES[(vkey, lkey)][br_i]
    sr = SAMPLE_RATES[ver][sr_i]
    pad = (b2 >> 1) & 1
    mono = ((b3 >> 6) & 3) == 3
    flen = ((144 if vkey == 1 else 72) * kbps * 1000) // sr + pad
    if flen < 24 or p + flen > n:
        return None
    spf = 1152 if (vkey == 1 or layer != 3) else 576
    return dict(kbps=kbps, sr=sr, flen=flen, spf=spf, mono=mono)


def probe_mp3(path: Path):
    """返回 (duration_sec, avg_kbps, mono)；仅解析帧头，不依赖 ffprobe。"""
    data = path.read_bytes()
    n = len(data)
    pos = 0
    if data[:3] == b"ID3" and n >= 10:
        size = (data[6] << 21) | (data[7] << 14) | (data[8] << 7) | data[9]
        pos = 10 + size + (10 if data[5] & 0x10 else 0)
    p = pos
    while p < n and _frame_header(data, p) is None:
        p += 1
    if p >= n:
        return None
    first = _frame_header(data, p)
    end = n - 128 if data[-128:-125] == b"TAG" else n
    cur = p
    frames = 0
    bits = 0
    samples = 0
    while cur + 4 <= end:
        h = _frame_header(data, cur)
        if h is None:
            nxt = data.find(b"\xff", cur + 1)
            if nxt == -1:
                break
            cur = nxt
            continue
        if cur + h["flen"] > end:
            break
        frames += 1
        bits += h["flen"] * 8
        samples += h["spf"]
        cur += h["flen"]
    if not frames:
        return None
    dur = samples / first["sr"]
    return dur, (bits / dur / 1000) if dur else 0.0, first["mono"]


def find_ffmpeg(explicit: str | None) -> str:
    if explicit:
        if Path(explicit).is_file():
            return explicit
        raise SystemExit(f"找不到 ffmpeg：{explicit}")
    found = shutil.which("ffmpeg")
    if not found:
        raise SystemExit("找不到 ffmpeg：请先安装（如 winget install Gyan.FFmpeg）或加 --ffmpeg 指定路径")
    return found


def main():
    ap = argparse.ArgumentParser(description="精简内置音频（默认只预估，不修改文件）")
    ap.add_argument("--audio-root", type=Path, default=DEFAULT_AUDIO_ROOT, help="音频根目录（默认 ../NewNana-audio 或 NEWNANA_AUDIO_DIR）")
    ap.add_argument("--ffmpeg", help="ffmpeg 可执行文件路径（缺失时尝试 PATH 中的 ffmpeg）")
    ap.add_argument("--speech-kbps", type=int, default=32, help="语音类目标码率 kbps（默认 32，单声道 44.1kHz）")
    ap.add_argument("--music-kbps", type=int, default=64, help="音乐类目标码率 kbps（默认 64，单声道 44.1kHz）")
    ap.add_argument("--music-folders", default="吟唱,贝塔,AI处理娜娜", help="路径包含这些关键词的按音乐类处理，逗号分隔")
    ap.add_argument("--staging", type=Path, default=PROJECT_ROOT / "build/audio-slim", help="转码暂存目录（默认 build/audio-slim）")
    ap.add_argument("--backup", type=Path, default=PROJECT_ROOT / ".local-research/audio-original-backup.zip", help="--apply 时原文件备份 zip（必须不存在）")
    ap.add_argument("--apply", action="store_true", help="执行转码并原地替换（默认仅预估）")
    args = ap.parse_args()

    root: Path = args.audio_root.resolve()
    if not root.is_dir():
        raise SystemExit(f"音频目录不存在：{root}")
    keywords = [k.strip().strip("/\\") for k in args.music_folders.split(",") if k.strip()]

    items = []
    skipped_ext = collections.Counter()
    unparsed = []
    for dp, _dn, fns in os.walk(root):
        for fn in sorted(fns):
            full = Path(dp) / fn
            if full.suffix.lower() not in AUDIO_EXTS:
                if fn.lower() != "readme.md":
                    skipped_ext[full.suffix] += 1
                continue
            if full.suffix.lower() != ".mp3":
                unparsed.append((full, "非 MP3，本脚本只处理 MP3"))
                continue
            info = probe_mp3(full)
            if info is None:
                unparsed.append((full, "MP3 帧解析失败"))
                continue
            dur, kbps, mono = info
            rel = full.relative_to(root).as_posix()
            is_music = any(k in rel for k in keywords)
            target = args.music_kbps if is_music else args.speech_kbps
            items.append(dict(path=full, rel=rel, size=full.stat().st_size, dur=dur, kbps=kbps, mono=mono,
                              music=is_music, target=target))

    total_before = sum(i["size"] for i in items)
    plan, keep = [], []
    for i in items:
        if i["kbps"] <= i["target"] + 1:
            # 已不高于目标码率（含低码率 mono 源）：保持原文件，避免无意义二压
            i["reason"] = f"原 {i['kbps']:.0f}k <= 目标 {i['target']}k"
            keep.append(i)
        else:
            # 按目标码率估算：码率*时长 + 约 1.2KB 标签/帧开销
            est = i["dur"] * i["target"] * 1000 / 8 + 1200
            i["est"] = min(est, i["size"])
            plan.append(i)
    total_after = sum(i["size"] for i in keep) + sum(i["est"] for i in plan)
    print(f"音频目录: {root}")
    print(f"MP3: {len(items)} 首, {total_before/1048576:.2f} MB; 待转码 {len(plan)} 首, 跳过 {len(keep)} 首")
    for k, v in skipped_ext.items():
        print(f"  忽略非音频扩展名 {k!r}: {v} 个")
    for full, why in unparsed:
        print(f"  跳过 {full.relative_to(root)}: {why}")
    print(f"预计体积: {total_before/1048576:.2f} MB -> {total_after/1048576:.2f} MB "
          f"(节省 {100*(1-total_after/total_before):.1f}%)")
    if keep:
        print("跳过的文件:")
        for i in keep:
            print(f"  - {i['rel']} ({i['kbps']:.0f}k, {i['size']/1024:.0f} KB) {i['reason']}")
    if not args.apply:
        print("当前为预估模式，未修改任何文件。加 --apply 开始执行。")
        return

    ffmpeg = find_ffmpeg(args.ffmpeg)
    staging: Path = args.staging.resolve()
    if staging.exists():
        raise SystemExit(f"暂存目录已存在，请先移走或删除：{staging}")
    staging.mkdir(parents=True)
    print(f"开始转码 {len(plan)} 首 -> {staging}")
    done = []
    try:
        for idx, i in enumerate(plan, 1):
            out = staging / f"{idx:04d}.mp3"
            cmd = [ffmpeg, "-hide_banner", "-loglevel", "error", "-y", "-i", str(i["path"]),
                   "-map_metadata", "-1", "-vn", "-ac", "1", "-ar", "44100",
                   "-c:a", "libmp3lame", "-b:a", f"{i['target']}k", "-f", "mp3", str(out)]
            r = subprocess.run(cmd, capture_output=True, text=True)
            if r.returncode != 0 or not out.is_file():
                raise SystemExit(f"转码失败: {i['rel']}\n{r.stderr}")
            chk = subprocess.run([ffmpeg, "-v", "error", "-i", str(out), "-f", "null", "-"], capture_output=True, text=True)
            if chk.returncode != 0 or chk.stderr.strip():
                raise SystemExit(f"解码校验失败: {i['rel']}\n{chk.stderr}")
            i["new_path"] = out
            i["new_size"] = out.stat().st_size
            done.append(i)
            if idx % 50 == 0 or idx == len(plan):
                print(f"  进度 {idx}/{len(plan)}")

        backup: Path = args.backup.resolve()
        if backup.exists():
            raise SystemExit(f"备份文件已存在，拒绝覆盖：{backup}")
        backup.parent.mkdir(parents=True, exist_ok=True)
        with zipfile.ZipFile(backup, "x", compression=zipfile.ZIP_STORED) as zf:
            for i in done:
                zf.write(i["path"], i["rel"])
        print(f"原文件已备份: {backup} ({backup.stat().st_size/1048576:.2f} MB)")

        before = sum(i["size"] for i in done)
        for i in done:
            os.replace(i["new_path"], i["path"])
        after = sum(i["new_size"] for i in done)
        shutil.rmtree(staging, ignore_errors=True)
        print(f"替换完成: {len(done)} 首, {before/1048576:.2f} MB -> {after/1048576:.2f} MB")
        print("下一步: 重新构建并同步更新 README.md / docs/ASSETS.md 中的音频数量与体积说明。")
    except BaseException:
        print("中断：音频目录尚未被修改。", file=sys.stderr)
        raise


if __name__ == "__main__":
    main()