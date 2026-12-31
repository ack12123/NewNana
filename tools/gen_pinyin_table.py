"""生成汉字 → 无声调拼音的静态数据表（shared/src/data/PinyinData.kt）。

为什么不用第三方拼音库：
- 项目是 KMP（android + wasmJs），主流拼音库（pinyin4j / TinyPinyin）都是 JVM-only；
- 拼音表是**静态数据**，完全可以构建期生成，运行期零依赖、两端同一份行为。

数据范围：GB2312 一二级字全量（6763 字）+ 音频清单里出现的所有非 ASCII 字符
（防止生僻字漏网）。多音字取 pypinyin 的默认读音（最常用读音），足以支撑
「首字母分组」与「拼音模糊匹配」。

用法：python tools/gen_pinyin_table.py
依赖：pypinyin（pip install pypinyin）
"""

import os
import re

from pypinyin import Style, pinyin

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
CATALOG = os.path.join(BASE, "shared", "src", "data", "AudioCatalog.kt")
OUT = os.path.join(BASE, "shared", "src", "data", "PinyinData.kt")

# GB2312 一二级汉字区间（区位 16-87 区）
GB2312_RANGES = ((0xB0, 0xD7, 0xA1, 0xFE), (0xD8, 0xF7, 0xA1, 0xFE))

# 每行打包的 token 数，控制单行长度，便于 diff 与 review
TOKENS_PER_LINE = 8


def gb2312_chars():
    out = []
    for lo_h, hi_h, lo_l, hi_l in GB2312_RANGES:
        for hi in range(lo_h, hi_h + 1):
            for lo in range(lo_l, hi_l + 1):
                try:
                    ch = bytes((hi, lo)).decode("gb2312")
                except UnicodeDecodeError:
                    continue
                out.append(ch)
    return out


def catalog_chars():
    with open(CATALOG, encoding="utf-8") as f:
        text = f.read()
    return [c for c in text if ord(c) > 0x7F]


def pinyin_of(ch: str):
    try:
        res = pinyin(ch, style=Style.NORMAL, heteronym=False, errors="ignore")
    except Exception:
        return None
    if not res or not res[0]:
        return None
    # pypinyin 对单字返回 [[拼音], ...]；兼容直接返回 [拼音] 的版本
    first = res[0]
    if isinstance(first, (list, tuple)):
        first = first[0] if first else ""
    py = re.sub(r"[^a-z]", "", str(first).lower())
    if not py or not py[0].isalpha():
        return None
    return py


def main():
    chars = list(dict.fromkeys(gb2312_chars() + catalog_chars()))
    groups = {}
    for ch in chars:
        py = pinyin_of(ch)
        if not py:
            continue
        groups.setdefault(py[0].upper(), []).append((ch, py))

    letters = sorted(groups)
    total = sum(len(v) for v in groups.values())

    lines = [
        "package com.tutupai.newnana.data",
        "",
        "// 由 tools/gen_pinyin_table.py 生成，勿手改。改数据源后重跑脚本。",
        "// 覆盖 GB2312 一二级汉字 %d 个；多音字取最常用读音。" % total,
        "internal object PinyinData {",
        "",
        "    /**",
        "     * 字母 → 该首字母下的「汉字 + 无声调全拼」token 串（token 之间以空格分隔）。",
        "     * 用字符串而非 Map 字面量，是为了把源码体积压到 ~1/3 并避免 JVM 方法体 64KB 上限。",
        "     */",
        "    private val RAW: Array<Pair<Char, String>> = arrayOf(",
    ]

    for letter in letters:
        tokens = ["%s%s" % (ch, py) for ch, py in groups[letter]]
        chunks = [" ".join(tokens[i:i + TOKENS_PER_LINE]) for i in range(0, len(tokens), TOKENS_PER_LINE)]
        head = "        '%s' to \"%s\" " % (letter, chunks[0] + (" " if len(chunks) > 1 else ""))
        if len(chunks) == 1:
            lines.append(head.rstrip() + ",")
            continue
        lines.append(head + "+")
        for i, chunk in enumerate(chunks[1:], start=1):
            tail = "        \"%s\"" % (chunk + (" " if i < len(chunks) - 1 else ""))
            lines.append(tail + (" +" if i < len(chunks) - 1 else ","))

    lines += [
        "    )",
        "",
        "    /** 汉字 → 无声调全拼。懒解析：不做拼音匹配的页面不付解析代价。 */",
        "    private val table: Map<Char, String> by lazy {",
        "        val map = HashMap<Char, String>(%d)" % (total * 2),
        "        // 旧式生成的续行字符串不保证字与拼音间有空格，这里直接按“汉字 + 小写字母”扫描，",
        "        // 避免首次使用时编译正则表达式。",
        "        for ((_, chunk) in RAW) {",
        "            var index = 0",
        "            while (index < chunk.length) {",
        "                val ch = chunk[index]",
        "                if (ch in '\\u4E00'..'\\u9FFF') {",
        "                    var end = index + 1",
        "                    while (end < chunk.length && chunk[end] in 'a'..'z') end++",
        "                    if (end > index + 1) map[ch] = chunk.substring(index + 1, end)",
        "                    index = end",
        "                } else {",
        "                    index++",
        "                }",
        "            }",
        "        }",
        "        map",
        "    }",
        "",
        "    /** 取单个汉字的无声调拼音；非汉字或表外字符返回 null。 */",
        "    fun pinyinOf(ch: Char): String? = table[ch]",
        "}",
        "",
    ]

    with open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(lines))

    size = os.path.getsize(OUT)
    print("wrote %s (%d chars / %d bytes, letters=%d)" % (OUT, total, size, len(letters)))
    for letter in letters:
        print("  %s: %d" % (letter, len(groups[letter])))


if __name__ == "__main__":
    main()
