#!/usr/bin/env python3
"""Repository hygiene gate for NewNana (standard library only).

Covers hidden configuration files, ignored local-only directories, workflow sanity,
secret patterns, license/font provenance, external audio layout/catalog presence, docs counts,
Python syntax, leftover TODO/FIXME markers, and Kotlin unused imports.

Run from anywhere: python tools/check_hygiene.py
"""
from __future__ import annotations

import ast
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
ROBOLECTRIC_HOST = "shared/testResources@android/ui-test-host.apk"
REQUIRED_TRACKED = (
    ".editorconfig", ".gitignore", ".gitattributes",
    ".github/workflows/lint.yml", ".github/workflows/test.yml", ".github/workflows/deploy-web.yml",
    "LICENSE", "NOTICE", "THIRD_PARTY_NOTICES.md", "docs/COMPLIANCE.md",
    "licenses/Apache-2.0.txt", "licenses/BSD-3-Clause-Skia.txt",
    "licenses/MIT-MaterialKolor.txt", "licenses/OFL-1.1.txt",
    "webApp/resources/fonts/PROVENANCE.md", ROBOLECTRIC_HOST,
)
FORBIDDEN_DIR_PARTS = {
    ".idea", ".vscode", ".codex", ".agents", ".claude", ".kotlin", ".gradle", ".amper", ".smoke-venv",
    ".local-research", "deliverables", "reports", "build", "__pycache__", "KernelSU", ".workbuddy", ".workbuddy-ai", ".history",
    ".wrangler",
}
FORBIDDEN_BASENAMES = {".DS_Store", "Thumbs.db", "local.properties"}
FORBIDDEN_SUFFIXES = {
    ".jks", ".keystore", ".p12", ".pfx", ".pem", ".key", ".log", ".hprof",
    ".trace", ".iml", ".pyc", ".pyo", ".class", ".dex",
}
ALLOWED_LOCAL_HIDDEN = {
    ".git", ".github", ".editorconfig", ".gitattributes", ".gitignore", ".idea", ".codex", ".agents",
    ".claude", ".kotlin", ".gradle", ".amper", ".smoke-venv", ".local-research", ".vscode",
    ".workbuddy", ".workbuddy-ai", ".history", ".wrangler",
}
REQUIRED_GITIGNORE = {
    "build/", ".kotlin/", ".gradle/", "__pycache__/", "*.apk",
    f"!{ROBOLECTRIC_HOST}", ".idea/", ".codex/", ".agents/", ".claude/",
    ".smoke-venv/", ".local-research/", "deliverables/", ".env", "*.jks", "*.keystore",
    "shared/composeResources/files/audio/", ".wrangler/",
}
# 未跟踪条目里属于生成物/缓存的目录段、文件名与后缀。
GENERATED_DIR_PARTS = {
    "__pycache__", ".pytest_cache", ".mypy_cache", ".ruff_cache", ".venv", "node_modules", "captures", "reports",
}
GENERATED_BASENAMES = {".DS_Store", "Thumbs.db"}
GENERATED_SUFFIXES = {".pyc", ".pyo", ".class", ".dex", ".hprof", ".trace", ".log", ".iml", ".aar", ".jar"}
ALLOWED_GENERATED = {ROBOLECTRIC_HOST}
REQUIRED_TOOL_SCRIPTS = (
    "verify_all.py", "check_hygiene.py", "web_smoke_test.py", "serve_web.py",
    "finalize_web_dist.py", "build_ui_test_host_apk.py", "generate-robolectric-r-stubs.py",
    "gen_catalog.py", "gen_pinyin_table.py",
)
WORKFLOW_SECRETS = {"CLOUDFLARE_API_TOKEN", "CLOUDFLARE_ACCOUNT_ID"}
TEXT_SUFFIXES = {
    ".kt", ".kts", ".py", ".ps1", ".sh", ".md", ".txt", ".yml", ".yaml", ".json",
    ".toml", ".xml", ".html", ".css", ".js", ".mjs", ".properties", ".gitignore",
    ".gitattributes", ".editorconfig",
}
TEXT_NAMES = {"LICENSE", "NOTICE"}
SECRET_PATTERNS = (
    re.compile(r"-----BEGIN (?:[A-Z ]+ )?PRIVATE KEY-----"),
    re.compile(r"\bghp_[A-Za-z0-9]{30,}"), re.compile(r"\bgithub_pat_[A-Za-z0-9_]{20,}"),
    re.compile(r"\bsk-[A-Za-z0-9_-]{20,}"), re.compile(r"\bAKIA[0-9A-Z]{16}\b"),
    re.compile(r"\bxox[baprs]-[A-Za-z0-9-]{10,}"), re.compile(r"\bAIza[0-9A-Za-z_-]{35}\b"),
)
KOTLIN_OPERATOR_NAMES = {
    "getValue", "setValue", "provideDelegate", "plus", "minus", "times", "div", "rem", "rangeTo", "rangeUntil",
    "contains", "get", "set", "invoke", "iterator", "hasNext", "next", "compareTo", "equals", "hashCode",
    "toString", "plusAssign", "minusAssign", "timesAssign", "divAssign", "remAssign", "inc", "dec",
    "unaryMinus", "unaryPlus", "not", "component1", "component2", "component3", "component4", "component5",
    "component6", "component7", "component8", "component9",
}
IMPORT_RE = re.compile(r"^import\s+([A-Za-z0-9_.`]+)(?:\s+as\s+([A-Za-z0-9_`]+))?\s*$")
TODO_RE = re.compile(r"\b(?:TODO|FIXME|XXX|HACK)\b")


def git(*args: str) -> subprocess.CompletedProcess[bytes]:
    return subprocess.run(["git", *args], cwd=ROOT, capture_output=True)


def tracked_files() -> list[str]:
    result = git("ls-files", "-z")
    if result.returncode != 0:
        raise SystemExit(f"git ls-files failed: {result.stderr.decode('utf-8', 'replace').strip()}")
    entries = [p.decode("utf-8") for p in result.stdout.split(b"\0") if p]
    # 已删除但尚未暂存的跟踪文件不应再被后续检查当作可读文件。
    return sorted(path for path in entries if (ROOT / path).is_file())


def untracked_files() -> list[str]:
    """git status 中 `??` 开头的未跟踪文件（忽略项不会出现在 porcelain 里）。"""
    result = git("status", "--porcelain", "-uall", "-z")
    if result.returncode != 0:
        raise SystemExit(f"git status failed: {result.stderr.decode('utf-8', 'replace').strip()}")
    out = []
    for entry in (p.decode("utf-8") for p in result.stdout.split(b"\0") if p):
        if entry.startswith("?? "):
            path = entry[3:]
            if " -> " in path:
                path = path.split(" -> ", 1)[1]
            out.append(path)
    return sorted(out)


def check_required_tracked(tracked: list[str]) -> list[str]:
    missing = [p for p in REQUIRED_TRACKED if p not in tracked or not (ROOT / p).is_file()]
    bad_sizes = [p for p in REQUIRED_TRACKED if (ROOT / p).is_file() and (ROOT / p).stat().st_size == 0]
    return [f"required file missing or untracked: {p}" for p in missing] + [
        f"required file is empty: {p}" for p in bad_sizes
    ]


def check_forbidden_tracked(tracked: list[str]) -> list[str]:
    problems = []
    for path in tracked:
        parts = path.split("/")
        name = parts[-1]
        if any(part in FORBIDDEN_DIR_PARTS for part in parts[:-1]) or parts[0] in FORBIDDEN_DIR_PARTS:
            problems.append(f"local-only directory is tracked: {path}")
        if name in FORBIDDEN_BASENAMES or name == ".env" or name.startswith(".env."):
            problems.append(f"local/secret file is tracked: {path}")
        if Path(name).suffix.lower() in FORBIDDEN_SUFFIXES:
            problems.append(f"generated/secret suffix is tracked: {path}")
        if name.endswith(".apk") and path != ROBOLECTRIC_HOST:
            problems.append(f"APK other than the Robolectric test host is tracked: {path}")
    return problems


def check_local_hidden_entries(tracked: list[str]) -> list[str]:
    problems = []
    for entry in sorted(ROOT.iterdir(), key=lambda p: p.name):
        if entry.name.startswith(".") and entry.name not in ALLOWED_LOCAL_HIDDEN:
            problems.append(f"unexpected hidden entry at repo root: {entry.name}")
    for name in (
        ".idea", ".codex", ".agents", ".claude", ".kotlin", ".gradle", ".smoke-venv", ".local-research", ".wrangler",
    ):
        if not (ROOT / name).exists():
            continue
        if git("check-ignore", "-q", "--", name).returncode != 0:
            problems.append(f"local hidden directory is not ignored: {name}/")
        if any(p == name or p.startswith(name + "/") for p in tracked):
            problems.append(f"local hidden directory has tracked files: {name}/")
    return problems


def check_config_files(tracked: list[str]) -> list[str]:
    problems = []
    lines = {line.strip() for line in (ROOT / ".gitignore").read_text(encoding="utf-8").splitlines()}
    problems += [f".gitignore missing rule: {rule}" for rule in sorted(REQUIRED_GITIGNORE - lines)]
    editor = (ROOT / ".editorconfig").read_text(encoding="utf-8")
    for needle in ("root = true", "ktlint_code_style = ktlint_official", "end_of_line = lf"):
        if needle not in editor:
            problems.append(f".editorconfig missing {needle!r}")
    attrs = (ROOT / ".gitattributes").read_text(encoding="utf-8")
    for needle in ("* text=auto", "*.mp3 binary", "*.woff2 binary"):
        if needle not in attrs:
            problems.append(f".gitattributes missing {needle!r}")
    return problems


def check_workflows(tracked: list[str]) -> list[str]:
    problems = []
    for path in [p for p in tracked if p.startswith(".github/workflows/") and p.endswith(".yml")]:
        text = (ROOT / path).read_text(encoding="utf-8")
        if "\t" in text:
            problems.append(f"{path}: contains tab characters")
        for key in ("name:", "on:", "jobs:", "permissions:"):
            if not re.search(rf"^{re.escape(key)}", text, re.M):
                problems.append(f"{path}: missing top-level {key}")
        if "write-all" in text or "pull_request_target" in text:
            problems.append(f"{path}: uses write-all or pull_request_target")
        for ref in re.findall(r"uses:\s*([^\s#]+)@([^\s#]+)", text):
            if ref[1] in {"main", "master"} or not (re.fullmatch(r"v\d+", ref[1]) or re.fullmatch(r"[0-9a-f]{40}", ref[1])):
                problems.append(f"{path}: action not pinned to a major version/SHA: {ref[0]}@{ref[1]}")
        for secret in re.findall(r"\$\{\{\s*secrets\.([A-Za-z0-9_]+)", text):
            if secret not in WORKFLOW_SECRETS:
                problems.append(f"{path}: unexpected secret reference: {secret}")
    return problems


def check_secrets_and_markers(tracked: list[str]) -> list[str]:
    problems = []
    for path in tracked:
        full = ROOT / path
        if full.suffix.lower() not in TEXT_SUFFIXES and full.name not in TEXT_NAMES:
            continue
        if full.stat().st_size > 1_500_000:
            continue
        text = full.read_text(encoding="utf-8", errors="replace")
        for pattern in SECRET_PATTERNS:
            if pattern.search(text):
                problems.append(f"{path}: matches secret pattern {pattern.pattern}")
        if path != "tools/check_hygiene.py" and full.suffix.lower() in {".kt", ".kts", ".py", ".ps1", ".sh"}:
            for match in TODO_RE.finditer(text):
                line = text.count("\n", 0, match.start()) + 1
                problems.append(f"{path}:{line}: leftover {match.group(0)} marker")
    return problems


def check_licenses(tracked: list[str]) -> list[str]:
    problems = []
    license_text = (ROOT / "THIRD_PARTY_NOTICES.md").read_text(encoding="utf-8")
    for name in ("Apache-2.0.txt", "BSD-3-Clause-Skia.txt", "MIT-MaterialKolor.txt", "OFL-1.1.txt"):
        if (ROOT / "licenses" / name).stat().st_size < 500:
            problems.append(f"licenses/{name}: suspiciously small license text")
        if f"licenses/{name}" not in license_text:
            problems.append(f"THIRD_PARTY_NOTICES.md does not link licenses/{name}")
    embedded = {
        "Apache-2.0.txt": "Apache2LicenseText.kt",
        "BSD-3-Clause-Skia.txt": "Bsd3LicenseText.kt",
        "MIT-MaterialKolor.txt": "MitLicenseText.kt",
        "OFL-1.1.txt": "Ofl11LicenseText.kt",
    }
    license_dir = ROOT / "shared/src/feature/settings/license"
    for name, kotlin_name in embedded.items():
        source = (ROOT / "licenses" / name).read_text(encoding="utf-8").replace("\r\n", "\n").strip("\n")
        target = license_dir / kotlin_name
        if not target.is_file():
            problems.append(f"missing embedded license text: shared/src/feature/settings/license/{kotlin_name}")
            continue
        generated = target.read_text(encoding="utf-8").replace("\r\n", "\n")
        parts = generated.split('"""')
        if len(parts) != 3 or parts[1].strip("\n") != source:
            problems.append(
                f"shared/src/feature/settings/license/{kotlin_name} is out of sync with licenses/{name}; "
                "run tools/sync_license_texts.py",
            )
    fonts = [p for p in tracked if p.startswith("webApp/composeResources/font/")]
    if not fonts:
        problems.append("no bundled Web font found under webApp/composeResources/font/")
    provenance = (ROOT / "webApp/resources/fonts/PROVENANCE.md").read_text(encoding="utf-8")
    for font in fonts:
        if Path(font).suffix != ".woff2":
            problems.append(f"unexpected file in bundled font dir: {font}")
        if Path(font).name not in provenance:
            problems.append(f"PROVENANCE.md does not document bundled font: {Path(font).name}")
    return problems


def check_audio_catalog(tracked: list[str]) -> list[str]:
    problems = []
    bundled = [p for p in tracked if p.startswith("shared/composeResources/")]
    for path in bundled:
        problems.append(f"built-in audio must stay outside the repo: {path}")
    catalog = (ROOT / "shared/src/data/AudioCatalog.kt").read_text(encoding="utf-8")
    if not re.search(r"^\s*Track\(", catalog, re.M):
        problems.append("AudioCatalog.kt has no tracks")
    return problems


def check_docs_counts(tracked: list[str]) -> list[str]:
    problems = []
    pattern = re.compile(r"\d+\s*(?:首|个音频)")
    for path in tracked:
        if not path.endswith(".md"):
            continue
        for match in pattern.finditer((ROOT / path).read_text(encoding="utf-8")):
            problems.append(f"{path}: hardcoded audio count {match.group(0)!r}; point to AudioCatalog/audio dir")
    return problems


def check_python_sources(tracked: list[str]) -> list[str]:
    problems = []
    files = sorted(set(tracked + untracked_files()))
    for path in [p for p in files if p.endswith(".py")]:
        try:
            ast.parse((ROOT / path).read_text(encoding="utf-8"), filename=path)
        except SyntaxError as exc:
            problems.append(f"{path}:{exc.lineno}: {exc.msg}")
    return problems


def check_unused_imports(tracked: list[str]) -> list[str]:
    problems = []
    skip = {"shared/src/data/AudioCatalog.kt", "shared/src/data/PinyinData.kt"}
    files = sorted(set(tracked + untracked_files()))
    for path in files:
        if not path.endswith(".kt") or path in skip or path.endswith("/R.kt"):
            continue
        lines = (ROOT / path).read_text(encoding="utf-8").splitlines()
        imports = []
        for number, line in enumerate(lines, 1):
            match = IMPORT_RE.match(line.strip())
            if match:
                target = match.group(1)
                if target.endswith(".*"):
                    continue
                name = (match.group(2) or target.rsplit(".", 1)[-1]).strip("`")
                if name not in KOTLIN_OPERATOR_NAMES:
                    imports.append((number, name))
        if not imports:
            continue
        body = "\n".join(line for line in lines if not IMPORT_RE.match(line.strip()))
        for number, name in imports:
            if not re.search(rf"(?<![A-Za-z0-9_]){re.escape(name)}(?![A-Za-z0-9_])", body):
                problems.append(f"{path}:{number}: unused import {name}")
    return problems


def _is_test_fixture(name: str) -> bool:
    # 测试夹具、Fake 替身与 Robolectric Shadow：不是断言用例，但属于测试源集。
    return (
        name == "R.kt"
        or name.endswith("Fixtures.kt")
        or name.endswith("Shadow.kt")
        or name.startswith("Fake")
    )


def check_test_layout(files: list[str]) -> list[str]:
    problems = []
    for path in files:
        if not path.endswith(".kt"):
            continue
        name = path.rsplit("/", 1)[-1]
        if path.startswith("shared/test@android/"):
            if not path.endswith("Test.kt") and not _is_test_fixture(name):
                problems.append(f"test Kotlin file must end with Test.kt: {path}")
        elif path.startswith("shared/src/") and path.endswith("Test.kt"):
            problems.append(f"test file must live under shared/test@android: {path}")
    return problems


def check_required_tools() -> list[str]:
    return [f"tools/{name} missing" for name in REQUIRED_TOOL_SCRIPTS if not (ROOT / "tools" / name).is_file()]


def check_smoke_baselines() -> list[str]:
    problems = []
    baseline_dir = ROOT / "tools" / "smoke-baselines"
    if not baseline_dir.exists():
        return problems
    for file in baseline_dir.glob("*.json"):
        try:
            data = json.loads(file.read_text(encoding="utf-8"))
            if not isinstance(data.get("states"), dict):
                problems.append(f"{file.name}: baseline missing states map")
        except json.JSONDecodeError as exc:
            problems.append(f"{file.name}: invalid JSON ({exc})")
    return problems


def check_untracked_leftovers() -> tuple[list[str], list[str]]:
    """分类未跟踪条目：生成物/缓存直接判失败；源码/配置列为警告（提交前需入库）。"""
    problems: list[str] = []
    warnings: list[str] = []
    for path in untracked_files():
        norm = path.replace("\\", "/")
        if norm in ALLOWED_GENERATED:
            continue
        parts = norm.split("/")
        name = parts[-1]
        is_generated = (
            any(part in GENERATED_DIR_PARTS for part in parts)
            or name in GENERATED_BASENAMES
            or Path(name).suffix.lower() in GENERATED_SUFFIXES
        )
        if is_generated:
            problems.append(f"untracked generated leftover: {path}")
        else:
            warnings.append(f"untracked source/config file (commit before merge): {path}")
    return problems, warnings


CHECKS = (
    ("required hidden/config/license files tracked", check_required_tracked),
    ("no local-only or secret files tracked", check_forbidden_tracked),
    ("hidden entries and ignore rules", lambda tracked: check_local_hidden_entries(tracked) + check_config_files(tracked)),
    ("GitHub workflows", check_workflows),
    ("secret scan and TODO/FIXME markers", check_secrets_and_markers),
    ("license and font provenance", check_licenses),
    ("audio stays external and catalog is populated", check_audio_catalog),
    ("documentation has no hardcoded audio counts", check_docs_counts),
    ("Python syntax", check_python_sources),
    ("Kotlin unused imports", check_unused_imports),
)


EXTRA_FILE_CHECKS = (
    ("test layout, tool scripts and smoke baselines", lambda files: check_test_layout(files) + check_required_tools() + check_smoke_baselines()),
)


def main() -> int:
    import argparse

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--strict-untracked", action="store_true",
                        help="Treat untracked source/config files as failures (default: warning only)")
    args = parser.parse_args()

    tracked = tracked_files()
    files = sorted(set(tracked + untracked_files()))
    failed = 0
    for label, check in CHECKS:
        problems = check(tracked)
        if problems:
            failed += 1
            print(f"[FAIL] {label}")
            for problem in problems:
                print(f"  - {problem}")
        else:
            print(f"[ok] {label}")
    for label, check in EXTRA_FILE_CHECKS:
        problems = check(files)
        if problems:
            failed += 1
            print(f"[FAIL] {label}")
            for problem in problems:
                print(f"  - {problem}")
        else:
            print(f"[ok] {label}")

    leftover_problems, leftover_warnings = check_untracked_leftovers()
    if args.strict_untracked:
        leftover_problems.extend(leftover_warnings)
    if leftover_problems:
        failed += 1
        print("[FAIL] untracked generated leftovers")
        for problem in leftover_problems:
            print(f"  - {problem}")
    elif leftover_warnings:
        print(f"[warn] {len(leftover_warnings)} untracked source/config file(s) (not blocking)")
        for warning in leftover_warnings:
            print(f"  - {warning}")

    if failed:
        print(f"\nHygiene check failed: {failed} group(s) with issues")
        return 1
    print(f"\nHygiene check passed ({len(tracked)} tracked files, {len(files)} source files)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
