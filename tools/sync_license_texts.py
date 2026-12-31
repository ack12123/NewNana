#!/usr/bin/env python3
"""从 licenses/ 生成应用内嵌的许可全文常量。

仓库根目录的 licenses/*.txt 是许可全文的单一事实来源；为让 Android 与 Web
在离线时也能查看完整许可，这里把正文同步为 shared 源码中的只读常量。
修改 licenses/ 下的文件后运行本脚本，check_hygiene.py 会校验两者一致。
"""
from __future__ import annotations

from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE_DIR = ROOT / "licenses"
TARGET_DIR = ROOT / "shared/src/feature/settings/license"
TARGETS = (
    ("Apache-2.0.txt", "Apache2LicenseText.kt", "APACHE_2_LICENSE_TEXT"),
    ("MIT-MaterialKolor.txt", "MitLicenseText.kt", "MIT_LICENSE_TEXT"),
    ("BSD-3-Clause-Skia.txt", "Bsd3LicenseText.kt", "BSD_3_LICENSE_TEXT"),
    ("OFL-1.1.txt", "Ofl11LicenseText.kt", "OFL_1_1_LICENSE_TEXT"),
)
TEMPLATE = """package com.tutupai.newnana.feature.settings.license

// 由 tools/sync_license_texts.py 从 licenses/{source} 生成，请勿手改。
internal const val {constant} = \"\"\"
{text}\"\"\"
"""


def render(source: Path, constant: str) -> str:
    text = source.read_text(encoding="utf-8").replace("\r\n", "\n")
    for forbidden in ('"""', "$"):
        if forbidden in text:
            raise SystemExit(f"{source.name}: 含有需要转义的 Kotlin 原始字符串片段 {forbidden!r}")
    if not text.endswith("\n"):
        text += "\n"
    return TEMPLATE.format(source=source.name, constant=constant, text=text)


def main() -> None:
    TARGET_DIR.mkdir(parents=True, exist_ok=True)
    for src_name, dst_name, constant in TARGETS:
        source = SOURCE_DIR / src_name
        target = TARGET_DIR / dst_name
        content = render(source, constant)
        with target.open("w", encoding="utf-8", newline="\n") as handle:
            handle.write(content)
        print(f"synced {target.relative_to(ROOT)} <- licenses/{src_name}")


if __name__ == "__main__":
    main()
