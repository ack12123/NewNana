#!/usr/bin/env python3
"""Regression tests for tools/finalize_web_dist.py (standard library only)."""
from __future__ import annotations

import hashlib
import re
import sys
import tempfile
import unittest
from pathlib import Path

TOOLS_DIR = Path(__file__).resolve().parent
REPO_ROOT = TOOLS_DIR.parent
sys.path.insert(0, str(TOOLS_DIR))

import finalize_web_dist as finalizer  # noqa: E402


def write_built_dist(
    root: Path,
    *,
    skiko_wasm: bytes = b"skiko-wasm-v1",
    webapp_wasm: bytes = b"webapp-wasm-v1",
) -> None:
    """Create a minimal unfinalized Web dist that matches Kotlin/Wasm output shape."""
    files = {
        "styles.css": b":root { color-scheme: light dark; }\n",
        "import-map-loader.js": b"export const loadImportMap = () => {};\n",
        "webApp.mjs": (
            b"import { imports } from './webApp.import-object.mjs';\n"
            b"const wasmUrl = new URL('webApp.wasm', import.meta.url);\n"
        ),
        "webApp.wasm": webapp_wasm,
        "webApp.import-object.mjs": (
            b"import * as skiko from './skiko.mjs';\n"
            b"import * as builtins from './webApp.js-builtins.mjs';\n"
            b"export const imports = { './skiko.mjs': skiko, builtins };\n"
        ),
        "webApp.js-builtins.mjs": b"export const builtins = {};\n",
        "skiko.mjs": b"const wasmUrl = new URL('skiko.wasm', import.meta.url);\n",
        "skiko.wasm": skiko_wasm,
    }
    for name in finalizer.CORE_FILES:
        (root / name).write_bytes(files[name])

    template = (REPO_ROOT / "webApp/resources/index.html").read_text(encoding="utf-8")
    index = template.replace("{{kotlin.scripts}}", '<script type="module" src="webApp.mjs"></script>')
    (root / "index.html").write_text(index, encoding="utf-8", newline="\n")


def link_tags(html: str) -> list[dict[str, str]]:
    tags = []
    for raw in re.findall(r"<link\b[^>]*>", html):
        attrs = dict(re.findall(r'([A-Za-z-]+)="([^"]*)"', raw))
        tags.append(attrs)
    return tags


class FingerprintRegressionTest(unittest.TestCase):
    def test_js_asset_hashes_match_rewritten_content(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            write_built_dist(root)
            mapping = finalizer.fingerprint_assets(root)

            for name in (
                "skiko.mjs",
                "webApp.import-object.mjs",
                "webApp.mjs",
                "webApp.js-builtins.mjs",
                "import-map-loader.js",
            ):
                asset = root / mapping[name]
                digest = hashlib.sha256(asset.read_bytes()).hexdigest()
                with self.subTest(asset=name):
                    self.assertEqual(asset.name, finalizer.hashed_name(name, digest))

            skiko_text = (root / mapping["skiko.mjs"]).read_text(encoding="utf-8")
            self.assertIn(f"'{Path(mapping['skiko.wasm']).name}'", skiko_text)
            self.assertNotIn("'skiko.wasm'", skiko_text)

            import_object = (root / mapping["webApp.import-object.mjs"]).read_text(encoding="utf-8")
            self.assertIn(f"from './{Path(mapping['skiko.mjs']).name}'", import_object)
            self.assertIn(f"from './{Path(mapping['webApp.js-builtins.mjs']).name}'", import_object)
            # The Wasm import object keeps its compiled module key instead of the hashed name.
            self.assertIn("'./skiko.mjs': skiko", import_object)

            webapp = (root / mapping["webApp.mjs"]).read_text(encoding="utf-8")
            self.assertIn(f"from './{Path(mapping['webApp.import-object.mjs']).name}'", webapp)
            self.assertIn(f"'{Path(mapping['webApp.wasm']).name}'", webapp)


    def test_dependency_change_propagates_through_rewritten_js_hashes(self) -> None:
        with tempfile.TemporaryDirectory() as first, tempfile.TemporaryDirectory() as second:
            root_a, root_b = Path(first), Path(second)
            write_built_dist(root_a, skiko_wasm=b"skiko-wasm-a")
            write_built_dist(root_b, skiko_wasm=b"skiko-wasm-b")
            mapping_a = finalizer.fingerprint_assets(root_a)
            mapping_b = finalizer.fingerprint_assets(root_b)

            for name in ("skiko.wasm", "skiko.mjs", "webApp.import-object.mjs", "webApp.mjs"):
                with self.subTest(asset=name):
                    self.assertNotEqual(mapping_a[name], mapping_b[name])
            self.assertEqual(mapping_a["webApp.wasm"], mapping_b["webApp.wasm"])


class IndexPreloadRegressionTest(unittest.TestCase):
    def test_no_duplicate_font_stylesheet_or_wasm_preload(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            write_built_dist(root)
            mapping = finalizer.fingerprint_assets(root)

            # Re-finalizing must replace the injected block instead of duplicating links.
            finalizer.finalize_index(root, mapping)
            finalizer.finalize_index(root, mapping)
            html = (root / "index.html").read_text(encoding="utf-8")
            tags = link_tags(html)

            stylesheets = [tag for tag in tags if "stylesheet" in tag.get("rel", "").split()]
            self.assertEqual(len(stylesheets), 1)
            self.assertEqual(stylesheets[0].get("href"), mapping["styles.css"])
            self.assertNotIn("https://i02.appmifile.com/i18n/fonts/MiSans", html)

            self.assertNotIn(Path(mapping["webApp.wasm"]).name, html)
            self.assertNotIn(Path(mapping["skiko.wasm"]).name, html)
            self.assertFalse(any(tag.get("as") == "fetch" for tag in tags))

            preload_tags = [
                (tag.get("rel"), tag.get("href"))
                for tag in tags
                if tag.get("rel") in {"stylesheet", "preload", "modulepreload"}
            ]
            self.assertEqual(len(preload_tags), len(set(preload_tags)))
            self.assertEqual(html.count(finalizer.PRELOAD_START), 1)
            self.assertEqual(html.count(finalizer.PRELOAD_END), 1)


if __name__ == "__main__":
    unittest.main()
