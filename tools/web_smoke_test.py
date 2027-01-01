"""Real-browser smoke and key-interaction regression for the built NewNana Web payload.

Kotlin Toolchain 0.15 does not support Wasm/JS test targets yet, so this script runs
Playwright against the finalized static `dist` served by `tools/serve_web.py`.
It verifies Chromium/WebKit startup, Web font loading (MiSans official CDN subsets with the
bundled Noto Sans SC fallback), absence of blocking errors, and that the accessibility DOM
contains the app's Chinese UI text.
It also covers the two HTML startup-shell states that unit tests cannot render:
font-loading delay (overlay stays visible without tofu) and font failure (retry UI,
then recovery after reloading).

Core interaction regression (default on): after the app is ready it drives the
bottom bar and person cards through the Compose a11y overlay: 首页 → 设置 → 首页 →
娜娜音频库, asserting the expected page texts on each state and capturing screenshots
plus a deterministic semantic-text snapshot. The snapshot can be compared against a
committed baseline under `tools/smoke-baselines/`; `--record-baseline` regenerates it.

Setup (once):
    python -m pip install playwright
    python -m playwright install chromium webkit   # CI / normal local use
    # Local Windows without Playwright browsers: add `--channel msedge` for Chromium.

Run:
    python tools/web_smoke_test.py --url http://127.0.0.1:8081/
    python tools/web_smoke_test.py --url http://127.0.0.1:8081/ --channel msedge --browsers chromium
    python tools/web_smoke_test.py --url http://127.0.0.1:8081/ --record-baseline
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]

REQUIRED_TEXT = ('首页',)
# 各流程状态下必须出现在语义树里的文案（导航 / 搜索停靠栏 / 人物库）。
HOME_REQUIRED_TEXTS = ('首页', '娜娜', '开心姐', '三梦', '直播间')
SETTINGS_REQUIRED_TEXTS = ('外观', '主题设置', '模糊匹配', '关于', '致谢')
LIBRARY_REQUIRED_TEXTS = ('俄罗斯娜娜', '搜索音频')
HOME_NAV_LABEL = '首页'
SETTINGS_NAV_LABEL = '设置'
NANA_CARD_SELECTOR = '#person-card-nana'
NOTO_WOFF2_NAME = 'noto_sans_sc_vf.woff2'
MISANS_HOST = 'appmifile.com'
# 任意字体分片：MiSans 官方 CDN 子集与随包 Noto 回退子集都以 .woff2 结尾（MiSans 带查询串）。
FONT_ROUTE = re.compile(r'\.woff2(?:\?|$)')

# 在页面脚本执行前包装 fetch/XHR，把字体请求人为延后 1.8s，并用 rAF 采样启动遮罩状态。
# 这样可证明等待字体期间 HTML 启动页一直可见（无缺字画布），字体到达后仍能正常就绪。
DELAY_FONT_INIT_SCRIPT = r"""
(() => {
  if (window.__newnanaStartupProbeInstalled) return;
  window.__newnanaStartupProbeInstalled = true;
  window.__newnanaStartupSnapshots = [];
  const delayMs = 1800;

  const matchFont = (url) => /\.woff2(?:\?|$)/i.test(String(url || ''));

  const originalFetch = window.fetch;
  if (typeof originalFetch === 'function') {
    window.fetch = function (input, init) {
      const url = typeof input === 'string' ? input : (input && input.url) || '';
      if (matchFont(url)) {
        return new Promise((resolve, reject) => {
          setTimeout(() => {
            Promise.resolve(originalFetch.call(this, input, init)).then(resolve, reject);
          }, delayMs);
        });
      }
      return originalFetch.apply(this, arguments);
    };
  }

  const originalOpen = XMLHttpRequest.prototype.open;
  const originalSend = XMLHttpRequest.prototype.send;
  XMLHttpRequest.prototype.open = function (method, url) {
    this.__newnanaFontUrl = url;
    return originalOpen.apply(this, arguments);
  };
  XMLHttpRequest.prototype.send = function () {
    if (matchFont(this.__newnanaFontUrl)) {
      const args = arguments;
      const xhr = this;
      setTimeout(() => originalSend.apply(xhr, args), delayMs);
      return;
    }
    return originalSend.apply(this, arguments);
  };

  const sample = () => {
    const startup = document.getElementById('startup');
    const retry = document.getElementById('startup-retry');
    const message = document.getElementById('startup-message');
    const ready = document.body ? document.body.classList.contains('app-ready') : false;
    window.__newnanaStartupSnapshots.push({
      at: Math.round(performance.now()),
      present: !!startup && startup.isConnected,
      visible: !!startup && getComputedStyle(startup).display !== 'none',
      error: !!startup && startup.classList.contains('is-error'),
      retryHidden: retry ? retry.hidden : true,
      text: message ? (message.textContent || '') : '',
      ready,
    });
    if (!ready && window.__newnanaStartupSnapshots.length < 600) {
      requestAnimationFrame(sample);
    }
  };
  requestAnimationFrame(sample);
})();
"""


def _clean_error(text: str) -> str:
    return re.sub(r'\s+', ' ', text).strip()


def _is_optional_external_font(url: str) -> bool:
    """MiSans 官方 CDN 字体是可失败的增强资源：失败时应用回退随包 Noto 子集或跳过该分片。"""
    return MISANS_HOST in (url or '').lower()


def _ignorable_console_error(message, text: str) -> bool:
    # WebKit reports unsupported Chrome-only viewport hints as console errors.
    if 'ResizeObserver' in text or 'interactive-widget' in text:
        return True
    location = getattr(message, 'location', None)
    url = location.get('url', '') if isinstance(location, dict) else ''
    if 'Failed to load resource' not in text:
        return False
    if _is_optional_external_font(url):
        return True
    # WebKit 对跨域字体下载中途断连（如 MiSans CDN）只在文档上记一条无 URL 的资源加载失败；
    # 非 4xx 的纯网络级错误属于外部资源波动，自有资源失败仍由 failed_requests 判失败。
    return 'status of' not in text


def _launch_browser(playwright, browser_name: str, args):
    launcher = getattr(playwright, browser_name)
    launch_kwargs = {'headless': True}
    if browser_name == 'chromium' and args.channel:
        launch_kwargs['channel'] = args.channel
    return launcher.launch(**launch_kwargs)


def _new_context(browser, args, *, block_service_workers: bool = False):
    kwargs = {
        'viewport': {'width': 1100, 'height': 800},
        'device_scale_factor': 1,
        'locale': 'zh-CN',
        'color_scheme': 'light',
    }
    if block_service_workers:
        kwargs['service_workers'] = 'block'
    return browser.new_context(**kwargs)


CANVAS_READY_JS = """() => document.body.classList.contains('app-ready')
    && (() => {
        const findCanvas = (root) => {
            const direct = root.querySelector && root.querySelector('canvas');
            if (direct) return direct;
            for (const el of root.querySelectorAll('*')) {
                if (el.shadowRoot) {
                    const nested = findCanvas(el.shadowRoot);
                    if (nested) return nested;
                }
            }
            return null;
        };
        const canvas = findCanvas(document);
        return !!canvas && canvas.width > 0 && canvas.height > 0;
    })()"""

# 找到 Compose 语义根（可能位于 document 或某层 shadowRoot 内）。
# labels 只收集独立的 aria-label（稳定的可操作名称，用于基线对比）；
# joined 拼接全部可读文案（仅用于按关键词断言语义内容）。
SEMANTIC_SNAPSHOT_JS = r"""() => {
    const findRoot = (root) => {
        const el = root.getElementById ? root.getElementById('cmp_a11y_root') : null;
        if (el) return el;
        for (const child of root.querySelectorAll('*')) {
            if (child.shadowRoot) {
                const nested = findRoot(child.shadowRoot);
                if (nested) return nested;
            }
        }
        return null;
    };
    const root = findRoot(document);
    if (!root) return null;
    const labels = [];
    const texts = [];
    const walk = (el) => {
        const label = el.getAttribute('aria-label') || '';
        const text = (el.textContent || '').replace(/\s+/g, ' ').trim();
        if (label) labels.push(label);
        if (text) texts.push(text);
        for (const child of el.children) walk(child);
    };
    walk(root);
    return { labels: labels.filter(Boolean), joined: [...labels, ...texts].join(' ') };
}"""

# 取语义树内某个节点（aria-label 或 #id）的视口中心坐标；被画布遮挡时 Playwright 普通点击会被拦截，
# 因此交互流程统一按坐标把指针事件派发到画布上，由 Compose 自行做坐标命中。
# Pager 兄弟页节点也在语义树中，优先选择当前位于视口内的可见节点，避免点到离屏页的元素。
NODE_BOX_JS = r"""(selector) => {
    const findRoot = (root) => {
        const el = root.getElementById ? root.getElementById('cmp_a11y_root') : null;
        if (el) return el;
        for (const child of root.querySelectorAll('*')) {
            if (child.shadowRoot) {
                const nested = findRoot(child.shadowRoot);
                if (nested) return nested;
            }
        }
        return null;
    };
    const root = findRoot(document);
    if (!root) return null;
    const matches = selector.startsWith('#')
        ? Array.from(root.querySelectorAll(selector))
        : Array.from(root.querySelectorAll(`[aria-label="${selector}"]`));
    const vw = window.innerWidth;
    const vh = window.innerHeight;
    const visible = matches.find((el) => {
        const r = el.getBoundingClientRect();
        return r.width > 0 && r.height > 0 && r.x >= 0 && r.y >= 0 && r.x < vw && r.y < vh;
    });
    const el = visible || matches[0];
    if (!el) return null;
    const r = el.getBoundingClientRect();
    if (r.width <= 0 || r.height <= 0) return null;
    return { x: r.x + r.width / 2, y: r.y + r.height / 2 };
}"""


def run_browser(playwright, browser_name: str, args) -> list[str]:
    browser = _launch_browser(playwright, browser_name, args)
    context = _new_context(browser, args)
    page = context.new_page()
    failures: list[str] = []
    console_errors: list[str] = []
    page_errors: list[str] = []
    failed_requests: list[str] = []
    font_responses: list[tuple[str, int]] = []
    fallback_responses: list[tuple[str, int]] = []
    other_font_requests: list[str] = []
    direct_gstatic_requests: list[str] = []

    def on_console(message):
        if message.type == 'error':
            text = _clean_error(message.text)
            if not _ignorable_console_error(message, text):
                console_errors.append(text)

    def on_page_error(error):
        text = _clean_error(str(error))
        if 'ResizeObserver' not in text:
            page_errors.append(text)

    def on_request_failed(request):
        if _is_optional_external_font(request.url):
            return
        failure = request.failure or ''
        if 'net::ERR_ABORTED' not in failure:
            failed_requests.append(f'{request.url} ({failure})')

    def on_request(request):
        low = request.url.lower()
        if 'fonts.gstatic.com' in low:
            direct_gstatic_requests.append(request.url)

    def on_response(response):
        url = response.url
        low = url.lower()
        if '.woff2' in low:
            font_responses.append((url, response.status))
        elif low.endswith(('.ttf', '.otf')):
            other_font_requests.append(url)
        if '/font-fallback/' in low:
            fallback_responses.append((url, response.status))

    page.on('console', on_console)
    page.on('pageerror', on_page_error)
    page.on('requestfailed', on_request_failed)
    page.on('request', on_request)
    page.on('response', on_response)

    try:
        page.goto(args.url, wait_until='domcontentloaded', timeout=args.timeout_ms)
        page.wait_for_function(CANVAS_READY_JS, timeout=args.timeout_ms)
        page.wait_for_timeout(600)
        state = page.evaluate(
            """(required) => {
                const findCanvas = (root) => {
                    const direct = root.querySelector && root.querySelector('canvas');
                    if (direct) return direct;
                    for (const el of root.querySelectorAll('*')) {
                        if (el.shadowRoot) {
                            const nested = findCanvas(el.shadowRoot);
                            if (nested) return nested;
                        }
                    }
                    return null;
                };
                const canvas = findCanvas(document);
                const canvasRoot = canvas ? canvas.getRootNode() : null;
                const semantics = canvasRoot && canvasRoot.querySelector
                    ? canvasRoot.querySelector('#cmp_a11y_root')
                    : null;
                const text = semantics
                    ? (semantics.textContent || '')
                    : (canvasRoot ? (canvasRoot.textContent || '') : (document.body.innerText || ''));
                const startup = document.querySelector('.startup');
                const retry = document.getElementById('startup-retry');
                return {
                    appReady: document.body.classList.contains('app-ready'),
                    hasCanvas: !!canvas && canvas.width > 0 && canvas.height > 0,
                    startupVisible: startup ? getComputedStyle(startup).display !== 'none' : false,
                    retryHidden: retry ? retry.hidden : true,
                    text: text,
                    requiredPresent: required.every((item) => text.includes(item)),
                    semanticTextLength: text.replace(/\\s+/g, '').length,
                };
            }""",
            list(REQUIRED_TEXT),
        )
    except Exception as exc:  # Playwright timeouts / browser launch failures
        failures.append(f'startup failed: {exc}')
        state = None
    finally:
        screenshot_bytes = 0
        try:
            screenshot_bytes = len(page.screenshot(full_page=False, timeout=5000))
        except Exception:
            pass
        context.close()
        browser.close()

    if page_errors:
        failures.append(f'page errors: {page_errors[:5]}')
    if console_errors:
        failures.append(f'console errors: {console_errors[:5]}')
    if failed_requests:
        failures.append(f'failed requests: {failed_requests[:5]}')
    if not font_responses:
        failures.append('no Web font (WOFF2) request was observed')
    elif not any(status == 200 for _, status in font_responses):
        failures.append(f'no Web font (WOFF2) returned 200: {font_responses}')
    if other_font_requests:
        failures.append(f'legacy TTF/OTF font requests should not happen: {other_font_requests[:5]}')
    if direct_gstatic_requests:
        failures.append(f'direct Google Fonts requests bypass the same-origin proxy: {direct_gstatic_requests[:5]}')
    if fallback_responses and not all(status == 200 for _, status in fallback_responses):
        bad = [(url, status) for url, status in fallback_responses if status != 200]
        failures.append(f'same-origin fallback font request failed: {bad[:5]}')
    if state is None:
        failures.append('page state was not captured')
    else:
        if not state['appReady'] or not state['hasCanvas']:
            failures.append(f'app not ready: {state}')
        if state['startupVisible']:
            failures.append('startup overlay is still visible after app-ready')
        if not state['retryHidden']:
            failures.append('startup retry button is not hidden')
        if not state['requiredPresent']:
            failures.append(
                f'UI text {REQUIRED_TEXT!r} not found in accessibility DOM '
                f'(text length {state["semanticTextLength"]})'
            )
        if screenshot_bytes < 5_000:
            failures.append(f'screenshot looks empty ({screenshot_bytes} bytes)')

    if failures:
        raise RuntimeError('; '.join(failures))
    channel_note = f' ({args.channel})' if browser_name == 'chromium' and args.channel else ''
    used_misans = any(MISANS_HOST in url.lower() for url, status in font_responses if status == 200)
    font_source = 'MiSans CDN' if used_misans else f'{NOTO_WOFF2_NAME} fallback'
    print(
        f'[ok] {browser_name}{channel_note}: '
        f'app-ready, canvas, web font 200 ({font_source}), Chinese UI text, no console/page errors'
    )
    return failures


def check_delayed_font_startup(playwright, browser_name: str, args) -> None:
    """字体延迟时启动页持续可见；字体最终到达后应用正常就绪。"""
    browser = _launch_browser(playwright, browser_name, args)
    context = _new_context(browser, args)
    context.add_init_script(DELAY_FONT_INIT_SCRIPT)
    page = context.new_page()
    failures: list[str] = []
    snapshots = []
    try:
        page.goto(args.url, wait_until='domcontentloaded', timeout=args.timeout_ms)
        page.wait_for_function(CANVAS_READY_JS, timeout=args.timeout_ms + 5000)
        page.wait_for_timeout(200)
        snapshots = page.evaluate('() => window.__newnanaStartupSnapshots || []')
    except Exception as exc:
        failures.append(f'delayed-font startup failed: {exc}')
    finally:
        context.close()
        browser.close()

    loading = [
        s for s in snapshots
        if s.get('present') and s.get('visible') and not s.get('error')
        and not s.get('ready') and s.get('retryHidden')
    ]
    if not loading:
        failures.append('startup overlay was never observed while the Web font request was delayed')
    elif not any('正在载入' in s.get('text', '') for s in loading):
        failures.append('loading overlay did not keep the expected Chinese loading message')
    if failures:
        raise RuntimeError('; '.join(failures))


def check_font_failure_recovery(playwright, browser_name: str, args) -> None:
    """字体加载失败时停在可重试错误页，不露出缺字画布；恢复网络后重载可进入应用。"""
    browser = _launch_browser(playwright, browser_name, args)
    # HTTPS 站点注册的 Service Worker 会从预缓存返回随包 Noto 子集、绕过 page.route，
    # 这里禁用 SW 以真实模拟“所有字体来源都失败”。
    context = _new_context(browser, args, block_service_workers=True)
    page = context.new_page()
    failures: list[str] = []
    error_state = None
    try:
        # MiSans 与回退 Noto 都用 .woff2：全部拦截后主字体与回退字体都加载失败，才进入错误启动页。
        page.route(FONT_ROUTE, lambda route: route.abort())
        page.goto(args.url, wait_until='domcontentloaded', timeout=args.timeout_ms)
        page.wait_for_function(
            """() => {
                const startup = document.querySelector('.startup.is-error');
                const retry = document.getElementById('startup-retry');
                return !!startup
                    && getComputedStyle(startup).display !== 'none'
                    && !!retry && !retry.hidden;
            }""",
            timeout=args.timeout_ms,
        )
        error_state = page.evaluate(
            """() => {
                const startup = document.querySelector('.startup');
                const retry = document.getElementById('startup-retry');
                const message = document.getElementById('startup-message');
                return {
                    appReady: document.body.classList.contains('app-ready'),
                    error: !!startup && startup.classList.contains('is-error'),
                    visible: !!startup && getComputedStyle(startup).display !== 'none',
                    retryVisible: !!retry && !retry.hidden,
                    text: message ? (message.textContent || '') : '',
                };
            }"""
        )
        # 恢复网络后点击重试（location.reload），应不再停在错误页并正常就绪。
        page.unroute(FONT_ROUTE)
        with page.expect_navigation(wait_until='domcontentloaded', timeout=args.timeout_ms):
            page.click('#startup-retry')
        page.wait_for_function(CANVAS_READY_JS, timeout=args.timeout_ms)
        page.wait_for_timeout(200)
        recovered = page.evaluate(
            """() => {
                const startup = document.querySelector('.startup');
                return document.body.classList.contains('app-ready')
                    && (!startup || getComputedStyle(startup).display === 'none');
            }"""
        )
    except Exception as exc:
        failures.append(f'font-failure recovery failed: {exc}')
        recovered = False
    finally:
        context.close()
        browser.close()

    if error_state is None:
        failures.append('font failure did not show the startup error state')
    else:
        if error_state['appReady']:
            failures.append('app-ready should not be set when every Web font source fails to load')
        if not error_state['error'] or not error_state['visible'] or not error_state['retryVisible']:
            failures.append(f'font failure UI is incomplete: {error_state}')
        if '字体' not in error_state['text'] and '启动' not in error_state['text']:
            failures.append(f'font failure message is not user actionable: {error_state["text"]!r}')
    if not recovered:
        failures.append('clicking retry after restoring the font did not recover the app')
    if failures:
        raise RuntimeError('; '.join(failures))


def _collect_snapshot(page):
    return page.evaluate(SEMANTIC_SNAPSHOT_JS) or {'labels': [], 'joined': ''}


def _tap_semantic_node(page, selector: str) -> None:
    box = _wait_for_visible_node(page, selector)
    page.mouse.click(box['x'], box['y'])


def _wait_for_visible_node(page, selector: str, timeout_ms: int = 1500) -> dict:
    """等待 Pager 动画结束、目标节点进入视口；返回可见节点坐标。"""
    waited = 0
    interval = 100
    box = None
    while waited < timeout_ms:
        box = page.evaluate(NODE_BOX_JS, selector)
        if box and box['x'] >= 0 and box['y'] >= 0:
            return box
        page.wait_for_timeout(interval)
        waited += interval
    if not box:
        raise RuntimeError(f'semantic node not visible or zero-size: {selector}')
    return box


def _assert_required_texts(state: str, joined: str, required: tuple[str, ...], failures: list[str]) -> None:
    for text in required:
        if text not in joined:
            failures.append(f'{state}: required text {text!r} missing from semantic tree')


def _wait_for_required_texts(page, state: str, required: tuple[str, ...], failures: list[str]) -> dict:
    """轮询语义树，直到必需文案全部出现（或超时）；返回当前快照。"""
    deadline = 10_000
    interval = 150
    waited = 0
    snapshot = {'labels': [], 'joined': ''}
    while waited < deadline:
        snapshot = _collect_snapshot(page)
        if all(text in snapshot['joined'] for text in required):
            return snapshot
        page.wait_for_timeout(interval)
        waited += interval
    _assert_required_texts(state, snapshot['joined'], required, failures)
    return snapshot


def _save_flow_screenshot(page, directory: Path, state: str) -> None:
    directory.mkdir(parents=True, exist_ok=True)
    data = page.screenshot(full_page=False, timeout=5000)
    (directory / f'{state}.png').write_bytes(data)
    if len(data) < 5_000:
        raise RuntimeError(f'screenshot {state} looks empty ({len(data)} bytes)')


def _handle_snapshot_baseline(browser_name: str, snapshots: dict[str, list[str]], args) -> list[str]:
    """对比 committed 语义快照基线；无基线时跳过。--record-baseline 写入基线。"""
    problems: list[str] = []
    baseline_file = args.baseline_dir / f'{browser_name}.json'
    if args.record_baseline:
        args.baseline_dir.mkdir(parents=True, exist_ok=True)
        baseline_file.write_text(
            json.dumps({'browser': browser_name, 'states': snapshots}, ensure_ascii=False, indent=2),
            encoding='utf-8',
        )
        return problems
    if not baseline_file.is_file():
        return problems
    baseline = json.loads(baseline_file.read_text(encoding='utf-8'))
    base_states = baseline.get('states', {})
    for state, labels in snapshots.items():
        base = set(base_states.get(state, []))
        current = set(labels)
        missing = sorted(base - current)
        extra = sorted(current - base)
        if missing:
            problems.append(f'{state}: baseline labels missing {missing[:5]}')
        if extra:
            # 新增文案不算回归失败，仅记录便于人工确认（新功能应同步更新基线）。
            print(f'    note: {state} has extra semantic labels: {extra[:5]}')
    return problems


def check_core_interactions(playwright, browser_name: str, args) -> None:
    """关键交互回归：首页 → 设置 → 首页 → 娜娜音频库，逐态断言语义文案并留存截图。"""
    browser = _launch_browser(playwright, browser_name, args)
    context = _new_context(browser, args)
    page = context.new_page()
    failures: list[str] = []
    console_errors: list[str] = []
    page_errors: list[str] = []
    failed_requests: list[str] = []
    snapshots: dict[str, list[str]] = {}

    def on_console(message):
        if message.type == 'error':
            text = _clean_error(message.text)
            if not _ignorable_console_error(message, text):
                console_errors.append(text)

    def on_page_error(error):
        text = _clean_error(str(error))
        if 'ResizeObserver' not in text:
            page_errors.append(text)

    def on_request_failed(request):
        if _is_optional_external_font(request.url):
            return
        failure = request.failure or ''
        if 'net::ERR_ABORTED' not in failure:
            failed_requests.append(f'{request.url} ({failure})')

    page.on('console', on_console)
    page.on('pageerror', on_page_error)
    page.on('requestfailed', on_request_failed)

    screenshot_dir = args.snapshot_dir / browser_name
    try:
        page.goto(args.url, wait_until='domcontentloaded', timeout=args.timeout_ms)
        page.wait_for_function(CANVAS_READY_JS, timeout=args.timeout_ms)
        page.wait_for_timeout(600)

        home = _wait_for_required_texts(page, 'home', HOME_REQUIRED_TEXTS, failures)
        snapshots['home'] = home['labels']
        if not failures:
            _save_flow_screenshot(page, screenshot_dir, 'home')

        _tap_semantic_node(page, SETTINGS_NAV_LABEL)
        settings = _wait_for_required_texts(page, 'settings', SETTINGS_REQUIRED_TEXTS, failures)
        snapshots['settings'] = settings['labels']
        if not failures:
            _save_flow_screenshot(page, screenshot_dir, 'settings')

        _tap_semantic_node(page, HOME_NAV_LABEL)
        home_back = _wait_for_required_texts(page, 'home', HOME_REQUIRED_TEXTS, failures)

        _tap_semantic_node(page, NANA_CARD_SELECTOR)
        library = _wait_for_required_texts(page, 'library', LIBRARY_REQUIRED_TEXTS, failures)
        snapshots['library'] = library['labels']
        if not failures:
            _save_flow_screenshot(page, screenshot_dir, 'library')
    except Exception as exc:
        failures.append(f'core interaction flow failed: {exc}')
    finally:
        context.close()
        browser.close()

    if page_errors:
        failures.append(f'page errors: {page_errors[:5]}')
    if console_errors:
        failures.append(f'console errors: {console_errors[:5]}')
    if failed_requests:
        failures.append(f'failed requests: {failed_requests[:5]}')
    if not failures:
        failures.extend(_handle_snapshot_baseline(browser_name, snapshots, args))

    if failures:
        raise RuntimeError('; '.join(failures))
    print(f'[ok] {browser_name}: core interaction flow (home → settings → home → library)')


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('--url', default='http://127.0.0.1:8081/',
                        help='Base URL of the finalized Web build (default: %(default)s)')
    parser.add_argument('--browsers', default='chromium,webkit',
                        help='Comma-separated Playwright browsers (default: %(default)s)')
    parser.add_argument('--channel', default=None,
                        help='Optional Chromium channel, e.g. msedge or chrome (local verification)')
    parser.add_argument('--timeout-ms', type=int, default=45000,
                        help='Startup timeout per browser (default: %(default)s)')
    parser.add_argument('--skip-startup-states', action='store_true',
                        help='Skip delayed-font and font-failure startup checks')
    parser.add_argument('--skip-interactions', action='store_true',
                        help='Skip the home → settings → library core interaction regression')
    parser.add_argument('--baseline-dir', type=Path, default=ROOT / 'tools' / 'smoke-baselines',
                        help='Directory of committed semantic-text baselines (default: %(default)s)')
    parser.add_argument('--snapshot-dir', type=Path, default=ROOT / 'build' / 'smoke-snapshots',
                        help='Directory for flow screenshots and captured snapshots (default: %(default)s)')
    parser.add_argument('--record-baseline', action='store_true',
                        help='Write the current semantic-text snapshot as the committed baseline')
    args = parser.parse_args()

    base = args.url.rstrip('/') + '/'
    browsers = [name.strip().lower() for name in args.browsers.split(',') if name.strip()]
    if not browsers:
        parser.error('At least one browser is required.')
    unknown = [name for name in browsers if name not in ('chromium', 'webkit', 'firefox')]
    if unknown:
        parser.error(f'Unsupported browser(s): {", ".join(unknown)}')

    try:
        from playwright.sync_api import sync_playwright
    except ImportError:
        print('Playwright is not installed. Run: python -m pip install playwright\n'
              'Then: python -m playwright install chromium webkit', file=sys.stderr)
        return 2

    failed = False
    with sync_playwright() as playwright:
        for browser_name in browsers:
            run_args = argparse.Namespace(
                url=base,
                channel=args.channel,
                timeout_ms=args.timeout_ms,
                baseline_dir=args.baseline_dir,
                snapshot_dir=args.snapshot_dir,
                record_baseline=args.record_baseline,
            )
            checks = [('startup', lambda: run_browser(playwright, browser_name, run_args))]
            if not args.skip_startup_states:
                checks.extend([
                    ('delayed-font', lambda: check_delayed_font_startup(playwright, browser_name, run_args)),
                    ('font-failure', lambda: check_font_failure_recovery(playwright, browser_name, run_args)),
                ])
            if not args.skip_interactions:
                checks.append(('core-interactions', lambda: check_core_interactions(playwright, browser_name, run_args)))
            for label, check in checks:
                try:
                    check()
                    if label != 'startup' and label != 'core-interactions':
                        print(f'[ok] {browser_name}: {label} startup state')
                except Exception as exc:
                    failed = True
                    print(f'[fail] {browser_name} ({label}): {exc}', file=sys.stderr)
    return 1 if failed else 0


if __name__ == '__main__':
    raise SystemExit(main())