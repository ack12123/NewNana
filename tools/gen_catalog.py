#!/usr/bin/env python3
"""Generate shared/src/data/AudioCatalog.kt from the external audio library.

Audio is not stored in the repository. The default library path is the sibling
directory ../NewNana-audio; set NEWNANA_AUDIO_DIR to override it.
"""
import os
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[1]
BASE = Path(
    os.environ.get(
        "NEWNANA_AUDIO_DIR",
        PROJECT_ROOT.parent / "NewNana-audio",
    )
)
OUT = PROJECT_ROOT / "shared/src/data/AudioCatalog.kt"
AUDIO_EXTS = (".mp3", ".wav", ".m4a", ".aac", ".ogg", ".flac")
NANA_DIR = "娜娜"

if not BASE.is_dir():
    raise SystemExit(
        f"音频目录不存在：{BASE}\n"
        "请把内置音频放在仓库外（默认 ../NewNana-audio），或通过 NEWNANA_AUDIO_DIR 指定。"
    )


def esc(s: str) -> str:
    return s.replace("\\", "\\\\").replace('"', '\\"').replace("$", "\\$")


def tracks(rel: str):
    d = os.path.join(BASE, rel)
    res = []
    if os.path.isdir(d):
        for fn in sorted(os.listdir(d)):
            if fn.lower().endswith(AUDIO_EXTS):
                name = os.path.splitext(fn)[0]
                path = rel.replace("\\", "/") + "/" + fn
                res.append((name, path))
    return res


def letter_dirs():
    """娜娜以外的一级目录都是独立人物曲库，目录名即曲库标题。"""
    return sorted(
        d for d in os.listdir(BASE) if os.path.isdir(os.path.join(BASE, d)) and d != NANA_DIR
    )


nana_map = [
    ("lose", "失去了力气", "娜娜/失去了力气和手段"),
    ("recover", "恢复了力气", "娜娜/恢复了力气和手段"),
    ("ai", "AI娜娜", "娜娜/AI处理娜娜"),
    ("chant", "吟唱", "娜娜/来自娜娜的吟唱"),
    ("king", "王者语音", "娜娜/王者全英雄"),
    ("beta", "贝塔系列", "娜娜/贝塔系列音乐"),
]


def emit_list(var_name, items, indent="    "):
    lines = [f"{indent}val {var_name}: List<Track> = listOf("]
    for name, path in items:
        lines.append(f'{indent}    Track("{esc(name)}", "{esc(path)}"),')
    lines.append(f"{indent})")
    return lines


out = []
out.append("package com.tutupai.newnana.data")
out.append("")
out.append("// 由外部音频目录（默认 ../NewNana-audio）自动生成的静态音频清单（分类 + 曲目）。改音频后重跑 tools/gen_catalog.py。")
out.append("object AudioCatalog {")
for var, title, rel in nana_map:
    out += emit_list(var, tracks(rel))
    out.append("")
out.append("    val nanaCategories: List<Category> = listOf(")
for var, title, rel in nana_map:
    out.append(f'        Category("{var}", "{title}", {var}),')
out.append("    )")
out.append("")
out.append("    /** 娜娜以外的一级目录曲库：键为音频根目录下的目录名（即曲库标题）。 */")
out.append("    val letterTracks: Map<String, List<Track>> = mapOf(")
for d in letter_dirs():
    out.append(f'        "{esc(d)}" to listOf(')
    for name, path in tracks(d):
        out.append(f'            Track("{esc(name)}", "{esc(path)}"),')
    out.append("        ),")
out.append("    )")
out.append("")
out.append("    fun tracksOf(folder: String): List<Track> = letterTracks[folder].orEmpty()")
out.append("}")

os.makedirs(os.path.dirname(OUT), exist_ok=True)
with open(OUT, "w", encoding="utf-8", newline="\n") as f:
    f.write("\n".join(out) + "\n")

for var, title, rel in nana_map:
    print(var, len(tracks(rel)))
for d in letter_dirs():
    print(d, len(tracks(d)))
print("written:", OUT)
