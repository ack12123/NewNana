#!/usr/bin/env python3
"""校验并修复 Amper 依赖缓存中因下载截断而校验失败的制品。

背景：Amper（Kotlin Toolchain）在下载 Maven 制品后会用仓库发布的 `.sha512` 校验文件。
当链路在传输中途断开（大文件尤其容易发生）时，磁盘上会留下一个长度不足的
文件，校验和与期望值不符，构建直接失败；重试会得到另一段截断数据，因此同一
制品每次报出的“实际值”都不同。本工具按坐标重新取回**完整**字节，校验通过后
才写入缓存，不会用跳过校验的方式掩盖问题。

用法：
    python tools/repair_dependencies.py                 # 只体检
    python tools/repair_dependencies.py --repair        # 体检 + 修复
    python tools/repair_dependencies.py --repair --only org/robolectric/nativeruntime-dist-compat

退出码：0 全部一致；1 存在缺失或不一致且未被修复。
"""

from __future__ import annotations

import argparse
import hashlib
import os
import pathlib
import sys
import tempfile
import time
import urllib.request

DEFAULT_MIRRORS = [
    # 顺序即优先级：国内镜像通常比直连 Maven Central 稳定得多。
    "https://maven.aliyun.com/repository/public/",
    "https://repo1.maven.org/maven2/",
    "https://maven.aliyun.com/repository/google/",
    "https://dl.google.com/dl/android/maven2/",
]

CHUNK = 1 << 20


def default_cache_dir() -> pathlib.Path:
    override = os.environ.get("AMPER_M2_CACHE")
    if override:
        return pathlib.Path(override)
    if os.name == "nt":
        local = os.environ.get("LOCALAPPDATA")
        if local:
            return pathlib.Path(local) / "JetBrains" / "Kotlin" / ".m2.cache"
    return pathlib.Path.home() / ".m2.cache"


def sha512_of(path: pathlib.Path) -> str:
    digest = hashlib.sha512()
    with path.open("rb") as stream:
        for block in iter(lambda: stream.read(CHUNK), b""):
            digest.update(block)
    return digest.hexdigest()


def read_expected(checksum_file: pathlib.Path) -> str:
    return checksum_file.read_text(encoding="utf-8").strip().split()[0].lower()


def collect(cache: pathlib.Path) -> tuple[list[tuple[pathlib.Path, str]], int]:
    """返回 (损坏或缺失的条目, 校验通过的条目数)。"""
    broken: list[tuple[pathlib.Path, str]] = []
    healthy = 0
    for checksum_file in cache.rglob("*.sha512"):
        artifact = checksum_file.with_suffix("")
        expected = read_expected(checksum_file)
        if artifact.is_file() and artifact.stat().st_size > 0 and sha512_of(artifact) == expected:
            healthy += 1
        else:
            broken.append((artifact, expected))
    return broken, healthy


def download(url: str, expected: str, destination: pathlib.Path, attempts: int = 4) -> bool:
    """流式下载并在校验通过后原子落盘；截断的数据一律丢弃重试。"""
    for attempt in range(1, attempts + 1):
        handle, temp_name = tempfile.mkstemp(dir=str(destination.parent), suffix=".part")
        os.close(handle)
        temp = pathlib.Path(temp_name)
        try:
            digest = hashlib.sha512()
            with urllib.request.urlopen(url, timeout=60) as response, temp.open("wb") as out:
                while True:
                    block = response.read(CHUNK)
                    if not block:
                        break
                    digest.update(block)
                    out.write(block)
            if digest.hexdigest() == expected:
                temp.replace(destination)
                return True
            print(f"      第 {attempt} 次：校验不匹配，丢弃 {temp.stat().st_size} 字节", flush=True)
        except Exception as error:  # 网络错误与超时同样按重试处理
            print(f"      第 {attempt} 次：{type(error).__name__}: {error}", flush=True)
        finally:
            temp.unlink(missing_ok=True)
        time.sleep(1.5 * attempt)
    return False


def repair(cache: pathlib.Path, artifact: pathlib.Path, expected: str, mirrors: list[str]) -> bool:
    relative = artifact.relative_to(cache).as_posix()
    artifact.parent.mkdir(parents=True, exist_ok=True)
    for mirror in mirrors:
        url = mirror.rstrip("/") + "/" + relative
        print(f"    <- {url}", flush=True)
        if download(url, expected, artifact):
            return True
    return False


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--cache-dir", type=pathlib.Path, default=default_cache_dir(),
                        help="Amper 依赖缓存目录，默认取自 LOCALAPPDATA 或 ~")
    parser.add_argument("--repair", action="store_true", help="对缺失/不一致的制品重新下载")
    parser.add_argument("--only", help="只处理相对路径包含该子串的条目")
    parser.add_argument("--mirror", action="append", default=[],
                        help="追加镜像前缀，可重复；默认镜像仍会尝试")
    args = parser.parse_args()

    cache: pathlib.Path = args.cache_dir
    if not cache.is_dir():
        print(f"缓存目录不存在：{cache}")
        return 1

    broken, healthy = collect(cache)
    if args.only:
        broken = [entry for entry in broken if args.only in entry[0].relative_to(cache).as_posix()]

    print(f"缓存：{cache}")
    print(f"一致：{healthy}    待处理：{len(broken)}")
    if not broken:
        return 0

    for artifact, expected in broken:
        print(f"  ! {artifact.relative_to(cache).as_posix()}")
        if args.repair:
            mirrors = args.mirror + DEFAULT_MIRRORS
            print("  已修复" if repair(cache, artifact, expected, mirrors) else "  修复失败")

    if not args.repair:
        print("\n加 --repair 可重新下载上述条目。")
        return 1

    remaining, _ = collect(cache)
    if args.only:
        remaining = [entry for entry in remaining if args.only in entry[0].relative_to(cache).as_posix()]
    if remaining:
        print(f"仍有 {len(remaining)} 项不一致：")
        for artifact, _ in remaining:
            print(f"  ! {artifact.relative_to(cache).as_posix()}")
        return 1
    print("缓存已全部校验通过。")
    return 0


if __name__ == "__main__":
    sys.exit(main())
