#!/usr/bin/env python3
"""把 Noto Sans SC（SIL OFL 1.1）可变字体子集化为 Web 端发布用 WOFF2 字体。

覆盖范围：ASCII、常用中文标点、GB2312 一级常用汉字（3755 个）、界面/曲库 Kotlin 字符串字面量中的非 ASCII 字符，
以及外部音频目录（默认 ../NewNana-audio）文件名中的字符。刻意不扫描 `PinyinData.kt`（拼音查表数据不是渲染文本），
也不把完整字库塞进首包；搜索框里的生僻字与 emoji 交给 Compose Web 的按需字体回退。

需要本机安装 fonttools 和 brotli（`python -m pip install fonttools brotli`）。上游原字体
取自 Google Fonts 仓库的 `ofl/notosanssc/NotoSansSC[wght].ttf`（OFL-1.1 允许子集化等修改，
但不得单独出售字体且须保留版权与许可）；下载后通过 `--source` 传入。脚本会覆盖
`webApp/composeResources/font/noto_sans_sc_vf.woff2`。
"""

from __future__ import annotations

import argparse
import os
import subprocess
import sys
import tempfile
from pathlib import Path

from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parents[1]
TARGET = ROOT / "webApp" / "composeResources" / "font" / "noto_sans_sc_vf.woff2"
SOURCE_DIRS = ("shared/src", "shared/src@wasmJs", "webApp/src")
SKIP_SOURCE_FILES = {"PinyinData.kt"}
AUDIO_DIR = Path(os.environ.get("NEWNANA_AUDIO_DIR", ROOT.parent / "NewNana-audio"))
CJK_PUNCTUATION = set(
    "，。！？：；、“”‘’（）【】《》〈〉「」『』…—·～￥％＋－＝／＼｜＠＃＆＊＾＿｛｝［］"
)


def _hex_value(ch: str) -> int | None:
    if "0" <= ch <= "9":
        return ord(ch) - ord("0")
    if "a" <= ch <= "f":
        return ord(ch) - ord("a") + 10
    if "A" <= ch <= "F":
        return ord(ch) - ord("A") + 10
    return None


def _collect_escaped(text: str, index: int) -> tuple[str | None, int]:
    """Decode one Kotlin escape starting after the backslash; return (char, next index)."""
    if index >= len(text):
        return None, index
    escaped = text[index]
    if escaped == "u" and index + 5 <= len(text):
        digits = text[index + 1 : index + 5]
        values = [_hex_value(ch) for ch in digits]
        if all(value is not None for value in values):
            code = 0
            for value in values:
                code = (code << 4) | value
            return chr(code), index + 5
    if escaped in "nrtbf":
        return None, index + 1
    return escaped, index + 1


def collect_string_literal_characters(text: str) -> set[str]:
    """Collect non-ASCII characters inside Kotlin string/char literals, ignoring comments."""
    chars: set[str] = set()
    i = 0
    length = len(text)
    while i < length:
        if text.startswith("//", i):
            i += 2
            while i < length and text[i] not in "\r\n":
                i += 1
            continue
        if text.startswith("/*", i):
            i += 2
            depth = 1
            while i < length and depth > 0:
                if text.startswith("/*", i):
                    depth += 1
                    i += 2
                elif text.startswith("*/", i):
                    depth -= 1
                    i += 2
                else:
                    i += 1
            continue
        if text.startswith('"""', i):
            i += 3
            while i < length and not text.startswith('"""', i):
                ch = text[i]
                if ord(ch) >= 0x80:
                    chars.add(ch)
                i += 1
            i += 3
            continue
        if text[i] == '"':
            i += 1
            while i < length and text[i] != '"':
                if text[i] == "\\":
                    ch, i = _collect_escaped(text, i + 1)
                    if ch is not None and ord(ch) >= 0x80:
                        chars.add(ch)
                    continue
                ch = text[i]
                if ord(ch) >= 0x80:
                    chars.add(ch)
                i += 1
            i += 1
            continue
        if text[i] == "'":
            i += 1
            if i < length and text[i] == "\\":
                ch, i = _collect_escaped(text, i + 1)
                if ch is not None and ord(ch) >= 0x80:
                    chars.add(ch)
            elif i < length:
                ch = text[i]
                if ord(ch) >= 0x80:
                    chars.add(ch)
                i += 1
            while i < length and text[i] != "'":
                i += 1
            i += 1
            continue
        i += 1
    return chars


def collect_gb2312_level1() -> set[str]:
    """GB2312 一级常用汉字（3755 字），覆盖搜索框里的日常中文输入。"""
    chars: set[str] = set()
    for high in range(0xB0, 0xD8):
        for low in range(0xA1, 0xFF):
            try:
                chars.add(bytes((high, low)).decode("gb2312"))
            except UnicodeDecodeError:
                continue
    return chars


def collect_characters() -> set[str]:
    chars = {chr(code) for code in range(0x20, 0x7F)}
    chars.update(CJK_PUNCTUATION)
    chars.update(collect_gb2312_level1())
    for source_dir in SOURCE_DIRS:
        root = ROOT / source_dir
        if not root.exists():
            continue
        for path in root.rglob("*.kt"):
            if path.name in SKIP_SOURCE_FILES:
                continue
            chars.update(collect_string_literal_characters(path.read_text(encoding="utf-8")))
    if AUDIO_DIR.exists():
        for path in AUDIO_DIR.rglob("*"):
            if path.is_file():
                chars.update(ch for ch in path.stem if ord(ch) >= 0x80)
    return chars


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", required=True, type=Path, help="Noto Sans SC[wght].ttf 路径（Google Fonts ofl/notosanssc）")
    parser.add_argument("--output", type=Path, default=TARGET, help="输出 WOFF2 字体路径")
    args = parser.parse_args()
    source = args.source.resolve()
    output = args.output.resolve()
    if not source.is_file():
        parser.error(f"找不到上游字体：{source}")
    output.parent.mkdir(parents=True, exist_ok=True)

    chars = collect_characters()
    original_cmap = set(TTFont(source, lazy=True).getBestCmap())
    with tempfile.TemporaryDirectory() as temp_dir:
        text_file = Path(temp_dir) / "chars.txt"
        text_file.write_text("".join(sorted(chars)), encoding="utf-8")
        command = [
            sys.executable,
            "-m",
            "fontTools.subset",
            str(source),
            f"--text-file={text_file}",
            f"--output-file={output}",
            "--flavor=woff2",
            "--layout-features=*",
            "--name-IDs=*",
            "--name-languages=*",
            "--notdef-outline",
            "--recommended-glyphs",
        ]
        subprocess.run(command, check=True)

    subset = TTFont(output, lazy=True)
    subset_cmap = set(subset.getBestCmap())
    missing = sorted(ch for ch in chars if ord(ch) in original_cmap and ord(ch) not in subset_cmap)
    if missing:
        print(f"子集缺少原字体已覆盖字符：{''.join(missing[:40])}", file=sys.stderr)
        return 1
    if "fvar" not in subset:
        print("子集丢失了可变字体 fvar 表（需要保留 wght 轴）", file=sys.stderr)
        return 1
    # OFL 保留字体名是 'Source'；修改版（子集）对外呈现的字体家族名不得包含它。
    family_name = subset["name"].getDebugName(1) or ""
    if "Source" in family_name:
        print(f"子集字体家族名使用了保留字体名 Source：{family_name}", file=sys.stderr)
        return 1
    print(
        f"字符集 {len(chars)} 个（原字体覆盖 {sum(ord(ch) in original_cmap for ch in chars)} 个），"
        f"子集 {output.stat().st_size:,} 字节，wght 轴保留"
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())