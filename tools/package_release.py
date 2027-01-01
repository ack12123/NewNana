#!/usr/bin/env python3
"""打包 Android Release APK：补充许可文件、zipalign 并可选签名。

Kotlin Toolchain 生成的 release APK 未签名，也不保证包含项目许可文件。
本脚本在签名前把 LICENSE / NOTICE / THIRD_PARTY_NOTICES.md / licenses/
放入 APK 的 assets/licenses/ 并执行 zipalign。

用法：
    python tools/package_release.py
    python tools/package_release.py --check deliverables/NewNana-release-unsigned.apk
    python tools/package_release.py --keystore my.jks --key-alias release
"""
from __future__ import annotations

import argparse
import os
import re
import shutil
import subprocess
import sys
import tempfile
import zipfile
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[1]
DEFAULT_INPUT = (
    PROJECT_ROOT
    / "build/tasks/_androidApp_buildAndroidRelease/gradle-project-release-unsigned.apk"
)
DEFAULT_OUTPUT = PROJECT_ROOT / "deliverables/NewNana-release-unsigned.apk"
DEFAULT_SIGNED_OUTPUT = PROJECT_ROOT / "deliverables/NewNana-release.apk"
LICENSE_PREFIX = "assets/licenses/"
SIGNATURE_SUFFIXES = (".RSA", ".SF", ".DSA", ".EC")


def license_entries() -> list[tuple[Path, str]]:
    entries = [
        (PROJECT_ROOT / "LICENSE", "assets/licenses/LICENSE"),
        (PROJECT_ROOT / "NOTICE", "assets/licenses/NOTICE"),
        (PROJECT_ROOT / "THIRD_PARTY_NOTICES.md", "assets/licenses/THIRD_PARTY_NOTICES.md"),
    ]
    licenses_dir = PROJECT_ROOT / "licenses"
    if licenses_dir.is_dir():
        for path in sorted(p for p in licenses_dir.iterdir() if p.is_file()):
            entries.append((path, f"assets/licenses/{path.name}"))
    missing = [str(src) for src, _ in entries if not src.is_file()]
    if missing:
        raise SystemExit(f"缺少许可文件：{missing}")
    return entries


def entry_name(info: zipfile.ZipInfo) -> str:
    """还原 ZIP 条目中的中文文件名。

    Kotlin Toolchain 产出的 APK 把中文路径按 UTF-8 字节写入 ZIP，但没有设置 EFS
    标志位；Python zipfile 会按 CP437 解码成乱码。重打包前还原成正确的 Unicode 名称。
    """
    if info.flag_bits & 0x800:
        return info.filename
    try:
        return info.filename.encode("cp437").decode("utf-8")
    except (UnicodeEncodeError, UnicodeDecodeError):
        return info.filename


def apk_entries(path: Path) -> dict[str, zipfile.ZipInfo]:
    with zipfile.ZipFile(path) as zf:
        return {entry_name(info): info for info in zf.infolist()}


def ensure_unsigned(path: Path) -> None:
    entries = apk_entries(path)
    signatures = [
        name
        for name in entries
        if name.startswith("META-INF/") and name.upper().endswith(SIGNATURE_SUFFIXES)
    ]
    if signatures:
        raise SystemExit(f"输入 APK 已签名，无法安全补充许可后再签名：{signatures[:3]}")


def verify_apk(path: Path, require_no_signature: bool = False) -> None:
    if not path.is_file():
        raise SystemExit(f"APK 不存在：{path}")
    entries = apk_entries(path)
    names = set(entries)
    if require_no_signature:
        ensure_unsigned(path)
    required = [dst for _, dst in license_entries()]
    missing = [dst for dst in required if dst not in names]
    if missing:
        raise SystemExit(f"APK 缺少许可文件：{missing}")
    bundled_audio = [
        name for name in names
        if name.startswith("assets/composeResources/") and "/files/audio/" in name
    ]
    if bundled_audio:
        raise SystemExit(
            f"APK 不应打包内置音频（发布包请使用远程 AUDIO_BASE_URL 或不含音频的构建）：{len(bundled_audio)} 个条目，"
            f"例如 {bundled_audio[0]!r}"
        )
    print(
        f"APK 校验通过：{path.name}（{path.stat().st_size:,} 字节，{len(names)} 个条目，"
        f"含 {len(required)} 个许可条目）"
    )


def add_licenses(src: Path, dst: Path) -> int:
    licenses = license_entries()
    with zipfile.ZipFile(src) as zin, zipfile.ZipFile(dst, "w") as zout:
        for info in zin.infolist():
            # 丢弃旧的许可目录，统一写入当前项目的许可与声明。
            name = entry_name(info)
            if name.startswith(LICENSE_PREFIX):
                continue
            data = zin.read(info)
            out_info = zipfile.ZipInfo(name, date_time=info.date_time)
            out_info.compress_type = info.compress_type
            out_info.external_attr = info.external_attr
            out_info.internal_attr = info.internal_attr
            out_info.create_system = info.create_system
            out_info.comment = info.comment
            zout.writestr(out_info, data)

        for src_file, dst_name in licenses:
            info = zipfile.ZipInfo(dst_name, date_time=(2026, 1, 1, 0, 0, 0))
            info.compress_type = zipfile.ZIP_DEFLATED
            info.external_attr = 0o644 << 16
            zout.writestr(info, src_file.read_bytes())
    return len(licenses)


def find_sdk_tool(name: str) -> Path:
    candidates = []
    for env_name in ("ANDROID_HOME", "ANDROID_SDK_ROOT"):
        value = os.environ.get(env_name)
        if value:
            candidates.append(Path(value))
    local_app_data = os.environ.get("LOCALAPPDATA")
    if local_app_data:
        candidates.append(Path(local_app_data) / "Android/Sdk")
    candidates.append(Path.home() / "Android/Sdk")
    candidates.extend([Path(r"C:\Android\Sdk"), Path(r"D:\Android\Sdk")])

    tool_names = [f"{name}.exe", name, f"{name}.bat"]
    matches: list[tuple[tuple[int, ...], Path]] = []
    for sdk in candidates:
        build_tools = sdk / "build-tools"
        if not build_tools.is_dir():
            continue
        for version_dir in build_tools.iterdir():
            if not version_dir.is_dir():
                continue
            for tool_name in tool_names:
                tool = version_dir / tool_name
                if tool.is_file():
                    nums = tuple(int(x) for x in re.findall(r"\d+", version_dir.name))
                    matches.append((nums, tool))
                    break
    if not matches:
        raise SystemExit(f"未在 Android SDK 中找到 {name}；请设置 ANDROID_HOME 或手动执行 zipalign/apksigner")
    matches.sort(key=lambda item: item[0], reverse=True)
    return matches[0][1]


def run(command: list[str]) -> None:
    print("+", " ".join(str(c) for c in command))
    result = subprocess.run(command, text=True, capture_output=True)
    if result.stdout.strip():
        print(result.stdout.strip())
    if result.returncode != 0:
        if result.stderr.strip():
            print(result.stderr.strip(), file=sys.stderr)
        raise SystemExit(result.returncode)


def sign_apk(aligned_apk: Path, signed_apk: Path, keystore: Path, key_alias: str) -> None:
    if not keystore.is_file():
        raise SystemExit(f"keystore 不存在：{keystore}")
    apksigner = find_sdk_tool("apksigner")
    command = [
        str(apksigner),
        "sign",
        "--ks",
        str(keystore),
        "--ks-key-alias",
        key_alias,
    ]
    if os.environ.get("NEWNANA_KS_PASS"):
        command += ["--ks-pass", "env:NEWNANA_KS_PASS"]
    if os.environ.get("NEWNANA_KEY_PASS"):
        command += ["--key-pass", "env:NEWNANA_KEY_PASS"]
    command += ["--out", str(signed_apk), str(aligned_apk)]
    run(command)


def package(args: argparse.Namespace) -> None:
    src = args.input.resolve()
    if not src.is_file():
        raise SystemExit(f"输入 APK 不存在：{src}（先运行 .\\kotlin.bat build -m androidApp -v release）")
    ensure_unsigned(src)

    output = args.output.resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix=".package_release_", dir=output.parent) as tmp_dir:
        tmp = Path(tmp_dir)
        licensed = tmp / "licensed.apk"
        added = add_licenses(src, licensed)
        print(f"已写入 {added} 个许可条目")

        final_unsigned = output
        if args.no_zipalign:
            shutil.move(str(licensed), str(final_unsigned))
        else:
            zipalign = find_sdk_tool("zipalign")
            aligned = tmp / "aligned.apk"
            run([str(zipalign), "-f", "-p", "4", str(licensed), str(aligned)])
            shutil.move(str(aligned), str(final_unsigned))
        verify_apk(final_unsigned, require_no_signature=True)
        print(f"未签名输出：{final_unsigned}")

        if args.keystore:
            signed_output = (args.signed_output or DEFAULT_SIGNED_OUTPUT).resolve()
            if not args.key_alias:
                raise SystemExit("使用 --keystore 时必须同时提供 --key-alias")
            sign_apk(final_unsigned, signed_output, args.keystore.resolve(), args.key_alias)
            verify_apk(signed_output)
            apksigner = find_sdk_tool("apksigner")
            run([str(apksigner), "verify", "--verbose", str(signed_output)])
            print(f"已签名输出：{signed_output}")


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--input", type=Path, default=DEFAULT_INPUT, help="Kotlin Toolchain 生成的未签名 Release APK")
    parser.add_argument("--output", type=Path, default=DEFAULT_OUTPUT, help="处理后的未签名 APK 输出路径")
    parser.add_argument("--sign-output", dest="signed_output", type=Path, default=None, help="签名后的 APK 输出路径")
    parser.add_argument("--keystore", type=Path, default=None, help="签名 keystore（推荐放在本地且不要提交 Git）")
    parser.add_argument("--key-alias", default=None, help="keystore 中的 key alias")
    parser.add_argument("--no-zipalign", action="store_true", help="跳过 zipalign（不推荐）")
    parser.add_argument("--check", type=Path, default=None, help="只检查一个 APK 是否包含全部许可文件")
    args = parser.parse_args()
    if args.check:
        verify_apk(args.check.resolve())
        return 0
    package(args)
    return 0


if __name__ == "__main__":
    sys.exit(main())