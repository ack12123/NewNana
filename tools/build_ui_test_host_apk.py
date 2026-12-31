#!/usr/bin/env python3
"""Rebuild the tiny Robolectric UI-test host APK fixture.

Robolectric 4.18 parses `android_resource_apk` through Android's PackageParser and
ignores a standalone AndroidManifest.xml when resolving ComponentActivity. Gradle
projects get this APK from AGP's `includeAndroidResources` pipeline; the Kotlin
Toolchain does not generate one for a KMP library's Android local tests. This
script produces the minimal binary-manifest APK from the same `test-manifest.xml`
declared in `shared/testResources@android/`.

Only rerun when `shared/testResources@android/test-manifest.xml` changes:
    python tools/build_ui_test_host_apk.py
"""
from __future__ import annotations

import hashlib
import os
import shutil
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = ROOT / 'shared' / 'testResources@android' / 'test-manifest.xml'
OUTPUT = ROOT / 'shared' / 'testResources@android' / 'ui-test-host.apk'


def sdk_roots() -> list[Path]:
    candidates = [
        os.environ.get('ANDROID_HOME'),
        os.environ.get('ANDROID_SDK_ROOT'),
        str(Path.home() / 'Android' / 'Sdk'),
        str(Path.home() / 'Library' / 'Android' / 'sdk'),
    ]
    local_app_data = os.environ.get('LOCALAPPDATA')
    if local_app_data:
        candidates.append(str(Path(local_app_data) / 'Android' / 'Sdk'))
    roots: list[Path] = []
    for value in candidates:
        if value and Path(value).is_dir() and Path(value) not in roots:
            roots.append(Path(value))
    return roots


def find_aapt2() -> Path:
    for root in sdk_roots():
        build_tools = root / 'build-tools'
        if not build_tools.is_dir():
            continue
        for version in sorted(build_tools.iterdir(), reverse=True):
            for name in ('aapt2.exe', 'aapt2'):
                tool = version / name
                if tool.is_file():
                    return tool
    found = shutil.which('aapt2')
    if found:
        return Path(found)
    raise SystemExit('aapt2 not found. Set ANDROID_HOME or install Android build-tools.')


def find_android_jar() -> Path:
    for root in sdk_roots():
        platforms = root / 'platforms'
        if not platforms.is_dir():
            continue
        for version in sorted(platforms.iterdir(), reverse=True):
            jar = version / 'android.jar'
            if jar.is_file():
                return jar
    raise SystemExit('android.jar not found under Android SDK platforms/.')


def main() -> int:
    if not MANIFEST.is_file():
        print(f'Missing manifest: {MANIFEST}', file=sys.stderr)
        return 2
    aapt2 = find_aapt2()
    android_jar = find_android_jar()
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    command = [
        str(aapt2), 'link',
        '-o', str(OUTPUT),
        '--manifest', str(MANIFEST),
        '-I', str(android_jar),
        '--min-sdk-version', '24',
        '--target-sdk-version', '37',
    ]
    subprocess.run(command, check=True)
    data = OUTPUT.read_bytes()
    digest = hashlib.sha256(data).hexdigest()
    print(f'{OUTPUT.relative_to(ROOT)}  {len(data)} bytes  sha256={digest}')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())