#!/usr/bin/env python3
"""Fingerprint and finalize the built NewNana Web payload for static hosting.

Run after `./kotlin build -m webApp -v release` (or debug):
    python tools/finalize_web_dist.py

The script is intentionally standard-library-only and deterministic:
- moves the large entry assets into /assets/ with content hashes and rewrites imports;
- injects WebAssembly/module preload links into index.html;
- copies _headers, manifest, icons, LICENSE/NOTICE/THIRD_PARTY_NOTICES.md and licenses/
  into the dist so every static deployment carries the notices;
- writes the service worker precache list (hashed assets + Web font, never remote audio);
- prunes audio files that Amper may bundle from a local `shared/composeResources/files/audio`
  checkout (the directory is gitignored, but local builds copy it into the dist).

Built-in audio is loaded at runtime from Cloudflare R2, so the static payload carries no
audio files; caching/range behavior is controlled by the bucket and HTTP headers instead of
the service worker.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import shutil
import sys
from pathlib import Path

CORE_FILES = [
    "styles.css",
    "import-map-loader.js",
    "webApp.mjs",
    "webApp.wasm",
    "webApp.import-object.mjs",
    "webApp.js-builtins.mjs",
    "skiko.mjs",
    "skiko.wasm",
]
STATIC_FILES = [
    "_headers",
    "manifest.webmanifest",
    "apple-touch-icon.png",
    "icon-192.png",
    "icon-512.png",
]
LICENSE_FILES = ["LICENSE", "NOTICE", "THIRD_PARTY_NOTICES.md"]
FONT_PATH = "composeResources/com.tutupai.newnana.web.resources/font/noto_sans_sc_vf.woff2"
BUNDLED_AUDIO_DIR = "composeResources/com.tutupai.newnana.resources/files/audio"
AUDIO_SUFFIXES = {".mp3", ".wav", ".flac", ".aac", ".m4a", ".ogg"}
PRELOAD_START = "    <!-- newnana:asset-preloads -->"
PRELOAD_END = "    <!-- /newnana:asset-preloads -->"


def prune_bundled_audio(root: Path) -> int:
    """Drop audio copied from a local shared composeResources checkout before static deploy."""
    removed = 0
    audio_dir = root / BUNDLED_AUDIO_DIR
    if audio_dir.is_dir():
        removed = sum(1 for path in audio_dir.rglob("*") if path.is_file())
        shutil.rmtree(audio_dir)
        files_dir = audio_dir.parent
        if files_dir.is_dir() and not any(files_dir.iterdir()):
            files_dir.rmdir()
    leftovers = [
        str(path.relative_to(root))
        for path in root.rglob("*")
        if path.is_file() and path.suffix.lower() in AUDIO_SUFFIXES
    ]
    if leftovers:
        raise SystemExit(f"Web dist still contains audio files: {leftovers[:5]}")
    return removed


def strip_wasm_name_section(data: bytes) -> bytes:
    """Drop the custom "name" section (debug symbol names) from a wasm binary.

    Kotlin/Wasm release output keeps a ~6 MB name section in webApp.wasm (~46% of the
    raw payload, ~33% of the gzip payload). Browsers do not need it to run; removing it
    cuts download size and streaming-compile time. Unknown/malformed sections are kept.
    """
    if data[:8] != b"\x00asm\x01\x00\x00\x00":
        return data

    def skip_leb(index: int) -> tuple[int, int]:
        value = 0
        shift = 0
        while True:
            byte = data[index]
            index += 1
            value |= (byte & 0x7F) << shift
            shift += 7
            if not byte & 0x80:
                return value, index

    out = bytearray(data[:8])
    i = 8
    end = len(data)
    while i < end:
        start = i
        section_id = data[i]
        i += 1
        size, body_start = skip_leb(i)
        body_end = body_start + size
        if body_end > end:
            return data
        if section_id == 0:
            name_size, name_start = skip_leb(body_start)
            if data[name_start:name_start + name_size] == b"name":
                i = body_end
                continue
        out += data[start:body_end]
        i = body_end
    return bytes(out)


def sha256(path: Path) -> str:
    h = hashlib.sha256()
    with path.open("rb") as f:
        for chunk in iter(lambda: f.read(1024 * 1024), b""):
            h.update(chunk)
    return h.hexdigest()


def hashed_name(name: str, digest: str) -> str:
    p = Path(name)
    return f"{p.stem}.{digest[:10]}{p.suffix}"


def rewrite_reference(content: str, old: str, new: str) -> str:
    # Generated modules use both './name' and bare "name" (e.g. new URL("skiko.wasm", ...)).
    updated = content
    for old_ref, new_ref in ((f"./{old}", f"./{new}"), (old, new)):
        updated = updated.replace(f"'{old_ref}'", f"'{new_ref}'").replace(
            f'"{old_ref}"', f'"{new_ref}"'
        )
    return updated


def find_existing_assets(root: Path) -> dict[str, str] | None:
    """Return name->relative path when the dist was already finalized (idempotent rerun)."""
    assets = root / "assets"
    if not assets.is_dir():
        return None
    found: dict[str, str] = {}
    for path in sorted(assets.iterdir()):
        if not path.is_file():
            continue
        m = re.fullmatch(r"(.+)\.[0-9a-f]{10}(\.[A-Za-z0-9]+)", path.name)
        if not m:
            continue
        original = f"{m.group(1)}{m.group(2)}"
        if original in CORE_FILES:
            found[original] = f"assets/{path.name}"
    if len(found) != len(CORE_FILES):
        missing = [n for n in CORE_FILES if n not in found]
        raise SystemExit(f"partially finalized dist under {assets}; missing hashed assets: {missing}")
    return found


def fingerprint_assets(root: Path) -> dict[str, str]:
    existing = find_existing_assets(root)
    if existing:
        return existing

    missing = [name for name in CORE_FILES if not (root / name).is_file()]
    if missing:
        raise SystemExit(
            f"dist {root} is missing core files {missing}. Run `./kotlin build -m webApp -v release` first."
        )

    processed: dict[str, bytes] = {}
    for name in CORE_FILES:
        if name.endswith(".wasm"):
            raw = (root / name).read_bytes()
            stripped = strip_wasm_name_section(raw)
            if len(stripped) < len(raw):
                processed[name] = stripped
                print(f"  stripped name section: {name} {len(raw):,} -> {len(stripped):,} bytes")
    digests = {}
    for name in CORE_FILES:
        data = processed[name] if name in processed else (root / name).read_bytes()
        digests[name] = hashlib.sha256(data).hexdigest()
    new_names = {name: hashed_name(name, digests[name]) for name in CORE_FILES}
    assets = root / "assets"
    assets.mkdir(parents=True, exist_ok=True)

    for name in CORE_FILES:
        target = assets / new_names[name]
        if name in processed:
            target.write_bytes(processed[name])
        elif name == "webApp.mjs":
            content = (root / name).read_text(encoding="utf-8")
            content = rewrite_reference(content, "webApp.import-object.mjs", new_names["webApp.import-object.mjs"])
            content = rewrite_reference(content, "webApp.wasm", new_names["webApp.wasm"])
            target.write_text(content, encoding="utf-8", newline="\n")
        elif name == "webApp.import-object.mjs":
            content = (root / name).read_text(encoding="utf-8")
            # Only rewrite the ES import specifiers. The Wasm import object below keeps the
            # original module key './skiko.mjs' because that name is compiled into webApp.wasm.
            content = content.replace(
                "from './skiko.mjs'", f"from './{new_names['skiko.mjs']}'"
            )
            content = content.replace(
                "from './webApp.js-builtins.mjs'",
                f"from './{new_names['webApp.js-builtins.mjs']}'",
            )
            target.write_text(content, encoding="utf-8", newline="\n")
        elif name == "skiko.mjs":
            content = (root / name).read_text(encoding="utf-8")
            content = rewrite_reference(content, "skiko.wasm", new_names["skiko.wasm"])
            target.write_text(content, encoding="utf-8", newline="\n")
        else:
            shutil.copy2(root / name, target)

    for name in CORE_FILES:
        (root / name).unlink()

    return {name: f"assets/{new_names[name]}" for name in CORE_FILES}


def finalize_index(root: Path, mapping: dict[str, str]) -> None:
    index_path = root / "index.html"
    html = index_path.read_text(encoding="utf-8")
    if "{{kotlin.scripts}}" in html:
        raise SystemExit("index.html still contains {{kotlin.scripts}}; did the Kotlin build run?")

    html = html.replace('href="styles.css"', f'href="{mapping["styles.css"]}"')
    html = html.replace('src="import-map-loader.js"', f'src="{mapping["import-map-loader.js"]}"')
    html = html.replace('src="webApp.mjs"', f'src="{mapping["webApp.mjs"]}"')

    block = "\n".join(
        [
            PRELOAD_START,
            f'    <link rel="preload" href="{mapping["webApp.wasm"]}" as="fetch" crossorigin fetchpriority="high">',
            f'    <link rel="preload" href="{mapping["skiko.wasm"]}" as="fetch" crossorigin fetchpriority="high">',
            f'    <link rel="modulepreload" href="{mapping["webApp.mjs"]}" crossorigin>',
            f'    <link rel="modulepreload" href="{mapping["skiko.mjs"]}" crossorigin>',
            f'    <link rel="modulepreload" href="{mapping["webApp.import-object.mjs"]}" crossorigin>',
            f'    <link rel="modulepreload" href="{mapping["webApp.js-builtins.mjs"]}" crossorigin>',
            f'    <link rel="preload" href="{mapping["import-map-loader.js"]}" as="script">',
            PRELOAD_END,
            "",
        ]
    )
    # Re-finalizing an existing dist must replace rather than duplicate the preload block.
    pattern = re.compile(
        r"[ \t]*<!-- newnana:asset-preloads -->.*?<!-- /newnana:asset-preloads -->\n?",
        re.DOTALL,
    )
    html = pattern.sub("", html)
    anchor = "    <link type=\"text/css\" rel=\"stylesheet\""
    if anchor not in html:
        raise SystemExit("index.html has no stylesheet link to anchor preload injection")
    html = html.replace(anchor, block + anchor, 1)
    index_path.write_text(html, encoding="utf-8", newline="\n")


def copy_static_resources(root: Path, resources: Path) -> None:
    for name in STATIC_FILES:
        src = resources / name
        if not src.is_file():
            raise SystemExit(f"missing Web resource file: {src}")
        shutil.copy2(src, root / name)


def copy_license_files(root: Path, repo: Path) -> int:
    """Copy the project license, notices and third-party license texts into the dist."""
    for name in LICENSE_FILES:
        src = repo / name
        if not src.is_file():
            raise SystemExit(f"missing license file: {src}")
        shutil.copy2(src, root / name)
    src_dir = repo / "licenses"
    dst_dir = root / "licenses"
    if not src_dir.is_dir():
        raise SystemExit(f"missing licenses directory: {src_dir}")
    if dst_dir.exists():
        shutil.rmtree(dst_dir)
    shutil.copytree(src_dir, dst_dir)
    return sum(1 for path in dst_dir.iterdir() if path.is_file())


def render_service_worker(root: Path, resources: Path, mapping: dict[str, str]) -> None:
    precache = ["index.html"] + sorted(mapping.values())
    if (root / FONT_PATH).is_file():
        precache.append(FONT_PATH)
    precache += ["manifest.webmanifest", "apple-touch-icon.png", "icon-192.png", "icon-512.png"]

    digest_source = []
    for rel in sorted(mapping.values()):
        digest_source.append(f"{rel}:{sha256(root / rel)}")
    if (root / FONT_PATH).is_file():
        digest_source.append(f"{FONT_PATH}:{sha256(root / FONT_PATH)}")
    build_id = hashlib.sha256("\n".join(digest_source).encode("utf-8")).hexdigest()[:12]

    template = (resources / "sw.js").read_text(encoding="utf-8")
    rendered = template.replace("__NENANA_BUILD__", build_id).replace(
        "__NENANA_PRECACHE__", json.dumps(precache, ensure_ascii=False)
    )
    (root / "sw.js").write_text(rendered, encoding="utf-8", newline="\n")


def main() -> int:
    repo = Path(__file__).resolve().parents[1]
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument(
        "--dist",
        type=Path,
        default=repo / "build/tasks/_webApp_buildWasmJsAppWasmJsRelease",
        help="built Web release directory",
    )
    parser.add_argument(
        "--resources",
        type=Path,
        default=repo / "webApp/resources",
        help="static Web resources directory",
    )
    args = parser.parse_args()
    root = args.dist.resolve()
    resources = args.resources.resolve()
    if not (root / "index.html").is_file():
        raise SystemExit(f"{root} does not contain index.html; build webApp first")

    mapping = fingerprint_assets(root)
    finalize_index(root, mapping)
    copy_static_resources(root, resources)
    copied_licenses = copy_license_files(root, repo)
    render_service_worker(root, resources, mapping)
    pruned_audio = prune_bundled_audio(root)
    print(f"Finalized {root}")
    print(f"  assets: {len(mapping)} fingerprinted files under assets/")
    print(f"  licenses: {copied_licenses} files under licenses/ plus {', '.join(LICENSE_FILES)}")
    if pruned_audio:
        print(f"  pruned local audio: {pruned_audio} files under {BUNDLED_AUDIO_DIR}")
    print("  files: " + ", ".join(sorted(mapping.values())))
    return 0


if __name__ == "__main__":
    sys.exit(main())