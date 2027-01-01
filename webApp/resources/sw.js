/* NewNana Web Service Worker。构建脚本会注入 BUILD_ID 与预缓存清单。 */
const BUILD_ID = '__NEWNANA_BUILD__';
const PRECACHE = __NEWNANA_PRECACHE__;
const CACHE_PREFIX = 'newnana-';
const CACHE_NAME = CACHE_PREFIX + BUILD_ID;
const FONT_CACHE_NAME = 'newnana-fonts-v1';
const PRECACHE_CONCURRENCY = 2;
const NAVIGATION_TIMEOUT_MS = 4000;
const SCOPE = self.registration.scope;
const INDEX_URL = new URL('index.html', SCOPE).href;
const ASSETS_PREFIX = new URL('assets/', SCOPE).pathname;
const RESOURCES_PREFIX = new URL('composeResources/', SCOPE).pathname;
const FONT_FALLBACK_PREFIX = new URL('font-fallback/', SCOPE).pathname;
const MISANS_ORIGIN = 'https://i02.appmifile.com';
const MISANS_PATH_PREFIX = '/i18n/fonts/MiSans/';

function absolute(path) {
    return new URL(path, SCOPE).href;
}

async function precacheSequential(cache, paths) {
    let cursor = 0;
    async function worker() {
        while (cursor < paths.length) {
            const path = paths[cursor++];
            const url = absolute(path);
            try {
                if (await cache.match(url)) continue;
                const response = await fetch(url, { cache: 'default' });
                if (response && response.ok) await cache.put(url, response);
            } catch (error) {
                // 部分预缓存失败不影响在线运行，后续请求按需补齐。
            }
        }
    }
    const workers = [];
    const count = Math.min(PRECACHE_CONCURRENCY, paths.length);
    for (let i = 0; i < count; i++) workers.push(worker());
    await Promise.all(workers);
}

self.addEventListener('install', event => {
    event.waitUntil((async () => {
        const cache = await caches.open(CACHE_NAME);
        await precacheSequential(cache, PRECACHE);
        await self.skipWaiting();
    })());
});

self.addEventListener('activate', event => {
    event.waitUntil((async () => {
        const keys = await caches.keys();
        await Promise.all(
            keys
                .filter(key => key.indexOf(CACHE_PREFIX) === 0 && key !== CACHE_NAME && key !== FONT_CACHE_NAME)
                .map(key => caches.delete(key)),
        );
        await self.clients.claim();
    })());
});

async function networkFirstNavigation(request) {
    const cache = await caches.open(CACHE_NAME);
    const cached = await cache.match(INDEX_URL);
    const controller = cached && typeof AbortController === 'function' ? new AbortController() : null;
    const timer = controller ? setTimeout(() => controller.abort(), NAVIGATION_TIMEOUT_MS) : null;
    try {
        const response = await fetch(request, controller ? { signal: controller.signal } : undefined);
        if (response && response.ok) await cache.put(INDEX_URL, response.clone());
        return response;
    } catch (error) {
        if (cached) return cached;
        throw error;
    } finally {
        if (timer !== null) clearTimeout(timer);
    }
}

async function cacheFirst(request, cacheName) {
    const cache = await caches.open(cacheName);
    const cached = await cache.match(request);
    if (cached) return cached;
    const response = await fetch(request);
    if (response && response.ok) await cache.put(request, response.clone());
    return response;
}

async function staleWhileRevalidate(request, cacheName) {
    const cache = await caches.open(cacheName);
    const cached = await cache.match(request);
    const network = fetch(request)
        .then(async response => {
            if (response && response.ok) await cache.put(request, response.clone());
            return response;
        })
        .catch(() => null);
    if (cached) return cached;
    const response = await network;
    if (response) return response;
    throw new Error('offline');
}

self.addEventListener('fetch', event => {
    const request = event.request;
    if (request.method !== 'GET') return;
    const url = new URL(request.url);

    // MiSans 官方 CDN 支持 CORS：把分片与样式缓存在跨版本持久字体库中，弱网与复访免回源。
    if (url.origin === MISANS_ORIGIN && url.pathname.indexOf(MISANS_PATH_PREFIX) === 0) {
        if (/\.woff2?$/i.test(url.pathname)) {
            event.respondWith(cacheFirst(request, FONT_CACHE_NAME));
            return;
        }
        if (/\.css$/i.test(url.pathname)) {
            event.respondWith(staleWhileRevalidate(request, FONT_CACHE_NAME));
            return;
        }
        return;
    }

    if (url.origin !== self.location.origin) return;

    if (request.mode === 'navigate') {
        event.respondWith(networkFirstNavigation(request));
        return;
    }
    if (url.pathname.indexOf(ASSETS_PREFIX) === 0) {
        event.respondWith(cacheFirst(request, CACHE_NAME));
        return;
    }
    if (url.pathname.indexOf(FONT_FALLBACK_PREFIX) === 0 && /\.woff2$/i.test(url.pathname)) {
        event.respondWith(cacheFirst(request, FONT_CACHE_NAME));
        return;
    }
    // 字体子集已纳入 BUILD_ID 摘要，走 cacheFirst 避免弱网/流量下重复后台校验；音频交给浏览器 HTTP 缓存。
    if (url.pathname.indexOf(RESOURCES_PREFIX) === 0 && /\.(ttf|woff2?)$/i.test(url.pathname)) {
        event.respondWith(cacheFirst(request, CACHE_NAME));
    }
});
