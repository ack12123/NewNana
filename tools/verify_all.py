#!/usr/bin/env python3
"""One-command verification pipeline for NewNana.

Runs the same gates as local release checks and CI, failing fast with stage timings:
  1. hygiene  — `tools/check_hygiene.py` (hidden configs, ignore rules, workflows, secrets,
                licenses, catalog, unused imports, test layout, untracked leftovers, baselines)
  2. shared   — `kotlin test -m shared`: layered JVM unit tests (pure logic / state / adapters)
                + Robolectric Compose component tests, no device required
  3. web      — `kotlin build -m webApp -v release` + `tools/finalize_web_dist.py`
  4. smoke    — start `tools/serve_web.py` on an ephemeral loopback port and run
                `tools/web_smoke_test.py`: startup/font states, plus the home → settings →
                library core interaction regression, semantic-text baseline compare and
                flow screenshots under `build/smoke-snapshots/`
  5. android  — `kotlin build -m androidApp -p android` (debug APK compile/package)

Examples:
    python tools/verify_all.py
    python tools/verify_all.py --skip android
    python tools/verify_all.py --skip shared --skip web --skip android   # smoke existing dist only
    python tools/verify_all.py --record-web-baseline   # regenerate committed web smoke baseline

Windows automatically uses Edge for Playwright's Chromium channel when installed and
`--channel` is not specified. CI on Linux uses Playwright's bundled Chromium.
"""
from __future__ import annotations

import argparse
import os
import socket
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
WEB_DIST = ROOT / 'build' / 'tasks' / '_webApp_buildWasmJsAppWasmJsRelease'


def kotlin_command() -> list[str]:
    if os.name == 'nt':
        tool = ROOT / 'kotlin.bat'
        return ['cmd', '/c', str(tool)]
    tool = ROOT / 'kotlin'
    return [str(tool)]


def run_command(label: str, command: list[str], *, env: dict[str, str] | None = None) -> float:
    print(f'\n==> {label}\n    $ {" ".join(command)}', flush=True)
    started = time.perf_counter()
    completed = subprocess.run(command, cwd=ROOT, env=env)
    elapsed = time.perf_counter() - started
    if completed.returncode != 0:
        raise RuntimeError(f'{label} failed with exit code {completed.returncode} ({elapsed:.1f}s)')
    print(f'<== {label} ok ({elapsed:.1f}s)', flush=True)
    return elapsed


def free_loopback_port() -> int:
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as sock:
        sock.bind(('127.0.0.1', 0))
        return sock.getsockname()[1]


def wait_for_http(url: str, proc: subprocess.Popen, timeout: float = 30.0) -> None:
    deadline = time.monotonic() + timeout
    last_error: Exception | None = None
    while time.monotonic() < deadline:
        if proc.poll() is not None:
            raise RuntimeError(f'web preview server exited early ({proc.returncode})')
        try:
            with urllib.request.urlopen(url, timeout=2.0) as response:
                if response.status == 200:
                    return
        except (urllib.error.URLError, TimeoutError, OSError) as exc:
            last_error = exc
        time.sleep(0.25)
    raise RuntimeError(f'web preview server did not become ready at {url}: {last_error}')


def detect_channel(requested: str | None) -> str | None:
    if requested == 'auto':
        if os.name == 'nt':
            edge_paths = [
                Path(os.environ.get('PROGRAMFILES(X86)', r'C:\Program Files (x86)')) /
                'Microsoft' / 'Edge' / 'Application' / 'msedge.exe',
                Path(os.environ.get('PROGRAMFILES', r'C:\Program Files')) /
                'Microsoft' / 'Edge' / 'Application' / 'msedge.exe',
            ]
            if any(path.is_file() for path in edge_paths):
                return 'msedge'
        return None
    if requested:
        return requested
    return None


def run_web_stage() -> float:
    env = dict(os.environ, PYTHONUNBUFFERED='1')
    total = 0.0
    total += run_command('web: release build', kotlin_command() + ['build', '-m', 'webApp', '-v', 'release'], env=env)
    total += run_command('web: finalize dist', [sys.executable, 'tools/finalize_web_dist.py'], env=env)
    return total


def run_smoke_stage(args, env: dict[str, str]) -> float:
    if not (WEB_DIST / 'index.html').is_file():
        raise RuntimeError(
            f'missing Web dist at {WEB_DIST}; run without --skip web first')
    port = args.port or free_loopback_port()
    server_cmd = [
        sys.executable, '-u', 'tools/serve_web.py',
        '--directory', str(WEB_DIST),
        '--bind', '127.0.0.1',
        '--port', str(port),
    ]
    url = f'http://127.0.0.1:{port}/'
    log_dir = ROOT / 'build'
    log_dir.mkdir(parents=True, exist_ok=True)
    server_log_path = log_dir / 'verify_serve_web.log'
    print(f'\n==> smoke: start preview server\n    $ {" ".join(server_cmd)}\n    server log: {server_log_path}', flush=True)
    server_log = server_log_path.open('wb')
    server = subprocess.Popen(
        server_cmd,
        cwd=ROOT,
        env=env,
        stdout=subprocess.DEVNULL,
        stderr=server_log,
    )
    started = time.perf_counter()
    try:
        wait_for_http(url + 'index.html', server)
        smoke_cmd = [
            sys.executable, '-u', 'tools/web_smoke_test.py',
            '--url', url,
            '--browsers', args.browsers,
            '--timeout-ms', str(args.timeout_ms),
        ]
        channel = detect_channel(args.channel)
        if channel:
            smoke_cmd.extend(['--channel', channel])
        if args.skip_startup_states:
            smoke_cmd.append('--skip-startup-states')
        if args.skip_interactions:
            smoke_cmd.append('--skip-interactions')
        if args.record_web_baseline:
            smoke_cmd.append('--record-baseline')
        run_command('smoke: Playwright browsers', smoke_cmd, env=env)
    finally:
        if server.poll() is None:
            server.terminate()
            try:
                server.wait(timeout=5)
            except subprocess.TimeoutExpired:
                server.kill()
                server.wait(timeout=5)
        server_log.close()
    return time.perf_counter() - started


def parse_args(argv: list[str]) -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--skip', action='append', choices=['hygiene', 'shared', 'web', 'android'],
                        default=[], help='Skip a build/test/hygiene stage (repeatable)')
    parser.add_argument('--skip-smoke', action='store_true',
                        help='Build/finalize Web but skip the Playwright smoke stage')
    parser.add_argument('--browsers', default='chromium,webkit',
                        help='Playwright browsers for smoke (default: %(default)s)')
    parser.add_argument('--channel', default='auto',
                        help="Chromium channel: 'auto' (Edge on Windows), 'msedge', 'chrome', or '' (bundled)")
    parser.add_argument('--port', type=int, default=0,
                        help='Preview server port for smoke (default: ephemeral free port)')
    parser.add_argument('--timeout-ms', type=int, default=45000,
                        help='Per-browser smoke timeout (default: %(default)s)')
    parser.add_argument('--skip-startup-states', action='store_true',
                        help='Skip delayed-font and font-failure startup smoke checks')
    parser.add_argument('--skip-interactions', action='store_true',
                        help='Skip the home → settings → library core interaction regression')
    parser.add_argument('--record-web-baseline', action='store_true',
                        help='Regenerate the committed web smoke semantic baseline')
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(sys.argv[1:] if argv is None else argv)
    if not (ROOT / ('kotlin.bat' if os.name == 'nt' else 'kotlin')).is_file():
        print(f'Cannot find Kotlin Toolchain wrapper under {ROOT}', file=sys.stderr)
        return 2
    env = dict(os.environ, PYTHONUNBUFFERED='1')
    timings: list[tuple[str, float]] = []
    try:
        if 'hygiene' not in args.skip:
            timings.append(('repository hygiene', run_command(
                'repository hygiene', [sys.executable, 'tools/check_hygiene.py'], env=env)))
        if 'shared' not in args.skip:
            timings.append(('shared tests', run_command('shared tests', kotlin_command() + ['test', '-m', 'shared'], env=env)))
        if 'web' not in args.skip:
            timings.append(('web build + finalize', run_web_stage()))
        if 'smoke' not in args.skip and not args.skip_smoke:
            timings.append(('web smoke', run_smoke_stage(args, env)))
        if 'android' not in args.skip:
            timings.append(('android build', run_command(
                'android build', kotlin_command() + ['build', '-m', 'androidApp', '-p', 'android'], env=env)))
    except RuntimeError as exc:
        print(f'\n[FAIL] {exc}', file=sys.stderr)
        if timings:
            print('Completed before failure:', file=sys.stderr)
            for name, elapsed in timings:
                print(f'  - {name}: {elapsed:.1f}s', file=sys.stderr)
        return 1

    print('\nAll selected verification stages passed:')
    for name, elapsed in timings:
        print(f'  [ok] {name}: {elapsed:.1f}s')
    return 0


if __name__ == '__main__':
    raise SystemExit(main())