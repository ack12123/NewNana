/* NewNana Web Service Worker。构建收尾脚本会把当前构建标识与带哈希的预缓存清单
   注入下方两处占位符。 */
const BUILD_ID = '__NENANA_BUILD__';
const PRECACHE = __NENANA_PRECACHE__;
const CACHE_PREFIX = 'newnana-';
const CACHE_NAME = CACHE_PREFIX + BUILD_ID;
const SCOPE = self.registration.scope;
const INDEX_URL = new URL('index.html', SCOPE).href;
const ASSETS_PREFIX = new URL('assets/', SCOPE).pathname;
const RESOURCES_PREFIX = new URL('composeResources/', SCOPE).pathname;

function absolute(path) {
    return new URL(path, SCOPE).href;
}

self.addEventListener('install', event => {
    event.waitUntil((async () => {
        const cache = await caches.open(CACHE_NAME);
        await Promise.all(PRECACHE.map(async path => {
            const url = absolute(path);
            try {
                const response = await fetch(url);
                if (response && response.ok) await cache.put(url, response);
            } catch (error) {
                // 部分预缓存失败不影响在线运行，后续请求会按需补齐缓存。
            }
        }));
        await self.skipWaiting();
    })());
});

self.addEventListener('activate', event => {
    event.waitUntil((async () => {
        const keys = await caches.keys();
        await Promise.all(
            keys
                .filter(key => key.indexOf(CACHE_PREFIX) === 0 && key !== CACHE_NAME)
                .map(key => caches.delete(key)),
        );
        await self.clients.claim();
    })());
});

async function networkFirstNavigation(request) {
    const cache = await caches.open(CACHE_NAME);
    try {
        const response = await fetch(request);
        if (response && response.ok) await cache.put(INDEX_URL, response.clone());
        return response;
    } catch (error) {
        const cached = await cache.match(INDEX_URL);
        if (cached) return cached;
        throw error;
    }
}

async function cacheFirst(request) {
    const cache = await caches.open(CACHE_NAME);
    const cached = await cache.match(request);
    if (cached) return cached;
    const response = await fetch(request);
    if (response && response.ok) await cache.put(request, response.clone());
    return response;
}

async function staleWhileRevalidate(request) {
    const cache = await caches.open(CACHE_NAME);
    const cached = await cache.match(request);
    const network = fetch(request)
        .then(async response => {
            if (response && response.ok) await cache.put(request, response.clone());
            return response;
        })
        .catch(() => null);
    if (cached) {
        return cached;
    }
    const response = await network;
    if (response) return response;
    throw new Error('offline');
}

self.addEventListener('fetch', event => {
    const request = event.request;
    if (request.method !== 'GET') return;
    const url = new URL(request.url);
    if (url.origin !== self.location.origin) return;

    if (request.mode === 'navigate') {
        event.respondWith(networkFirstNavigation(request));
        return;
    }
    if (url.pathname.indexOf(ASSETS_PREFIX) === 0) {
        event.respondWith(cacheFirst(request));
        return;
    }
    // 字体子集体积小且稳定；音频留给浏览器 HTTP 缓存，避免 Range 请求和大文件配额被接管。
    if (url.pathname.indexOf(RESOURCES_PREFIX) === 0 && /\.(ttf|woff2?)$/i.test(url.pathname)) {
        event.respondWith(staleWhileRevalidate(request));
    }
});