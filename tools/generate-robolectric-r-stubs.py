#!/usr/bin/env python3
"""生成 Robolectric 测试所需的 library R 桩类。

背景：Amper 不为 AAR 依赖生成 library R 类（AGP 会为每个 library 生成 R.jar 加入
app classpath），而 library 字节码（如 PoolingContainer.<clinit>、lifecycle 的
view_tree_* tag）会引用自身命名空间的 R.<type>.*，在 Robolectric 沙箱 classloader
里直接 ClassNotFound。

方法：
1. 遍历 Amper m2 cache 里所有 .aar；
2. 从 R.txt 解析 (type, name) 条目（值在 AAR 里是 0x0 占位）；
3. 从 classes.jar 的 class 字节码常量池扫 R$<type> 引用反查该 aar 的 R 包名
   （绕开 AAR 内二进制 AXML manifest 的解析）；
4. 为每个 (package, type) 生成 Kotlin R 桩类，常量值从 0x7f000001 起全局递增，
   保证 view tag key 类 id 跨库唯一；
5. 对 Resources 实际解析的条目显式别名到已有框架资源。别名仍消耗原占位计数，
   避免其余桩 ID 因新增别名而改变。

输出：shared/test@android/<package path>/R.kt（Kotlin object 嵌套生成 R$<type>.class）。
依赖集合变化后需重跑本脚本。
项目不使用 Compose Material / Material3，扫描时显式排除对应包，避免缓存里的无关 AAR
重新生成 material3 的 R 桩。
"""

import argparse
import io
import os
import re
import sys
import zipfile
from pathlib import Path

PROJECT_ROOT = Path(__file__).resolve().parents[1]


def default_cache() -> Path:
    candidates = []
    local_app_data = os.environ.get("LOCALAPPDATA")
    if local_app_data:
        candidates.append(Path(local_app_data) / "JetBrains/Kotlin/.m2.cache")
    home = Path.home()
    candidates.extend([
        home / ".local/share/JetBrains/Kotlin/.m2.cache",
        home / ".cache/JetBrains/Kotlin/.m2.cache",
        home / ".m2/repository",
    ])
    for candidate in candidates:
        if candidate.is_dir():
            return candidate
    return candidates[0]


CACHE = default_cache()
OUT = PROJECT_ROOT / "shared/test@android"
HEADER = (
    "// 自动生成（tools/generate-robolectric-r-stubs.py）——请勿手改；依赖变化后重跑脚本。\n"
    "// Amper 不为 AAR 依赖生成 library R 类（AGP 会），Robolectric 沙箱加载 library\n"
    "// 字节码里的 R.<type>.* 引用会 ClassNotFound。view tag 等仅比较 ID 的条目\n"
    "// 从 0x7f000001 全局递增；需要 Resources 解析的条目显式别名到框架资源。\n"
)

# Amper JVM 测试没有打包 AAR 资源 APK，合成的 0x7f ID 无法通过 Resources.getString。
# 原生 Popup 只需中性的窗口标题；此别名不作为 Compose 本地化或标题语义的验证证据。
FRAMEWORK_RESOURCE_ALIASES = {
    ("androidx.compose.ui", "string", "default_popup_window_title"): (
        "android.R.string.untitled",
        "原生 Popup 的中性窗口标题：未打包 Compose 字符串，使用可解析的框架资源。",
    ),
}

# 常量池 UTF8 中的 R 类引用（CONSTANT_Class 用斜杠裸名，无 L/; 包装）
R_REF = re.compile(rb"([A-Za-z][A-Za-z0-9_]*(?:/[A-Za-z0-9_]+)+)/R\$([a-z]+)")
EXCLUDED_R_PACKAGES = ("androidx.compose.material3", "androidx.compose.material")
R_TXT_LINE = re.compile(r"^int\s+(\w+)\s+(\w+)\s+0x[0-9a-fA-F]+$")
R_TXT_STYLEABLE_ARRAY = re.compile(r"^int\[\]\s+styleable\s+(\w+)\s+\{\s*(.*?)\s*\}$")
R_TXT_STYLEABLE_INDEX = re.compile(r"^int\s+styleable\s+(\w+)\s+(\d+)$")

value_counter = 0x7F000001


def next_value() -> int:
    global value_counter
    v = value_counter
    value_counter += 1
    return v


def scan_r_packages(classes_jar_bytes: bytes) -> set:
    """从 class 文件常量池扫 R$<type> 引用，返回 package 集合。"""
    pkgs = set()
    with zipfile.ZipFile(io.BytesIO(classes_jar_bytes)) as inner:
        for n in inner.namelist():
            if not n.endswith(".class"):
                continue
            for m in R_REF.finditer(inner.read(n)):
                pkg = m.group(1).decode()
                if pkg:
                    pkgs.add(pkg)
    return pkgs


def is_excluded_r_package(pkg: str) -> bool:
    dotted = pkg.replace("/", ".")
    return any(dotted == prefix or dotted.startswith(prefix + ".") for prefix in EXCLUDED_R_PACKAGES)


def is_excluded_aar(aar: Path) -> bool:
    parts = aar.relative_to(CACHE).parts[:-1]
    return any(
        part == "material3" or part.startswith(("material3-", "material3."))
        or part == "material" or part.startswith(("material-", "material."))
        for part in parts
    )


def parse_r_txt(text: str):
    entries = []
    styleable_arrays = {}
    styleable_indices = {}
    for line in text.splitlines():
        s = line.strip()
        m = R_TXT_LINE.match(s)
        if m:
            entries.append((m.group(1), m.group(2)))
            continue
        m_arr = R_TXT_STYLEABLE_ARRAY.match(s)
        if m_arr:
            raw_items = [x.strip() for x in m_arr.group(2).split(",") if x.strip()]
            styleable_arrays[m_arr.group(1)] = raw_items
            continue
        m_idx = R_TXT_STYLEABLE_INDEX.match(s)
        if m_idx:
            styleable_indices[m_idx.group(1)] = int(m_idx.group(2))
    return entries, styleable_arrays, styleable_indices


def pick_package(candidates, aar_path):
    """多个候选 R 包时，按 aar 的 maven 坐标选最匹配的。"""
    parts = aar_path.relative_to(CACHE).parts
    if len(parts) < 3:
        return None
    artifact = parts[-3]
    group = ".".join(parts[:-3])
    art_core = artifact.split("-")[0]  # ui-android -> ui, core-ktx -> core
    best, best_score = None, -1
    for pkg in candidates:
        pd = pkg.replace("/", ".")
        if pd == group:
            score = 100
        elif pd.startswith(group + "."):
            tail = pd[len(group) + 1:]
            score = 80 if tail.split(".")[0] == art_core else 40
        else:
            score = 0
        if score > best_score:
            best, best_score = pkg, score
    return best if best_score > 0 else None


def main():
    global CACHE, OUT
    parser = argparse.ArgumentParser(description="Generate Robolectric library R stubs for Amper AAR dependencies.")
    parser.add_argument(
        "--cache",
        type=Path,
        default=default_cache(),
        help="Kotlin Toolchain m2 cache directory (default: auto-detected).",
    )
    parser.add_argument(
        "--out",
        type=Path,
        default=PROJECT_ROOT / "shared/test@android",
        help="Output directory for generated R.kt files (default: <project>/shared/test@android).",
    )
    args = parser.parse_args()
    CACHE = args.cache.expanduser().resolve()
    OUT = args.out.expanduser().resolve()
    if not CACHE.is_dir():
        print(f"cache directory not found: {CACHE} (pass --cache)", file=sys.stderr)
        return 2

    aars = sorted(CACHE.rglob("*.aar"))
    print(f"scanning {len(aars)} aars in {CACHE}")
    generated = {}  # package -> {type: [names]}
    styleables = {}  # package -> {"arrays": {name: [items]}, "indices": {name: int}}
    for aar in aars:
        if is_excluded_aar(aar):
            continue
        try:
            with zipfile.ZipFile(aar) as z:
                names = z.namelist()
                if "R.txt" not in names:
                    continue
                r_txt = z.read("R.txt").decode("utf-8", "replace")
                jar_name = next((n for n in names if n == "classes.jar"), None)
                if jar_name is None:
                    continue
                jar_bytes = z.read(jar_name)
        except (zipfile.BadZipFile, OSError) as e:
            print(f"  skip {aar.name}: {e}")
            continue
        entries, st_arrays, st_indices = parse_r_txt(r_txt)
        if not entries and not st_arrays and not st_indices:
            continue
        pkgs = {pkg for pkg in scan_r_packages(jar_bytes) if not is_excluded_r_package(pkg)}
        if not pkgs:
            continue
        # 一个 aar 通常只引用自身 package 的 R；多个候选时按 maven 坐标打分归属。
        if len(pkgs) > 1:
            pkg = pick_package(pkgs, aar)
            if pkg is None:
                print(f"  ambiguous {aar.name}: refs={sorted(pkgs)} entries={len(entries)}")
                continue
            print(f"  picked {pkg} for {aar.name} (refs={sorted(pkgs)})")
        else:
            pkg = pkgs.pop()
        types = generated.setdefault(pkg, {})
        for typ, name in entries:
            types.setdefault(typ, [])
            if name not in types[typ]:
                types[typ].append(name)
        if st_arrays or st_indices:
            pkg_st = styleables.setdefault(pkg, {"arrays": {}, "indices": {}})
            pkg_st["arrays"].update(st_arrays)
            pkg_st["indices"].update(st_indices)

    files = 0
    classes = 0
    for pkg in sorted(set(generated.keys()) | set(styleables.keys())):
        types = generated.get(pkg, {})
        pkg_st = styleables.get(pkg)
        pkg_dotted = pkg.replace("/", ".")
        lines = [HEADER, f"package {pkg_dotted}\n", "class R {"]
        for typ, names in sorted(types.items()):
            lines.append(f"    object {typ} {{")
            for name in sorted(names):
                # 即使使用框架别名，也保留原合成 ID 的槽位，避免后续常量重新编号。
                value = next_value()
                alias = FRAMEWORK_RESOURCE_ALIASES.get((pkg_dotted, typ, name))
                if alias is None:
                    expression = f"0x{value:08x}"
                else:
                    expression, comment = alias
                    lines.append(f"        // {comment}")
                lines.append(f"        const val {name} = {expression}")
                classes += 1
            lines.append("    }")
        if pkg_st and (pkg_st["arrays"] or pkg_st["indices"]):
            lines.append("    object styleable {")
            for name, items in sorted(pkg_st["arrays"].items()):
                joined = ", ".join(items)
                lines.append(f"        @JvmField val {name}: IntArray = intArrayOf({joined})")
                classes += 1
            for name, idx in sorted(pkg_st["indices"].items()):
                lines.append(f"        const val {name} = {idx}")
                classes += 1
            lines.append("    }")
        lines.append("}")
        out_path = OUT / Path(pkg.replace(".", "/")) / "R.kt"
        out_path.parent.mkdir(parents=True, exist_ok=True)
        out_path.write_text("\n".join(lines) + "\n", encoding="utf-8", newline="\n")
        files += 1
    print(f"generated {files} R.kt files, {classes} constants")


if __name__ == "__main__":
    sys.exit(main())
