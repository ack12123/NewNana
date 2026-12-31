// Compose Web 按需加载 Noto 回退字体的同源代理：
// Compose 会把 fontFallbackUrl 与 "notosanssc/v40/....woff2" 这类路径拼接，
// 然后到 fonts.gstatic.com/s/ 拉取；改由本站代理可避免部分网络无法稳定直连 Google Fonts。

const MAX_PATH_LENGTH = 256;
const IMMUTABLE_CACHE_SECONDS = 365 * 24 * 60 * 60;
const CACHE_CONTROL = `public, max-age=${IMMUTABLE_CACHE_SECONDS}, immutable`;
const FALLBACK_PATH = /^[A-Za-z0-9][A-Za-z0-9/_.-]*\.woff2$/;

function isValidFallbackPath(path) {
    return (
        typeof path === "string" &&
        path.length > 0 &&
        path.length <= MAX_PATH_LENGTH &&
        FALLBACK_PATH.test(path) &&
        !path.includes("..") &&
        !path.includes("//")
    );
}

export async function onRequest(context) {
    const request = context.request;
    if (request.method !== "GET") {
        return new Response("Method Not Allowed", {
            status: 405,
            headers: { Allow: "GET" },
        });
    }

    const rawPath = context.params.path;
    const path = Array.isArray(rawPath) ? rawPath.join("/") : String(rawPath || "");
    if (!isValidFallbackPath(path)) {
        return new Response("Not Found", { status: 404 });
    }

    const upstreamUrl = `https://fonts.gstatic.com/s/${path}`;
    const cache = caches.default;
    const cacheKey = new Request(upstreamUrl, { method: "GET" });

    try {
        const cached = await cache.match(cacheKey);
        if (cached) return cached;
    } catch (_) {
        // 预览部署可能没有 Cache API，跳过缓存直接回源。
    }

    let upstream;
    try {
        upstream = await fetch(upstreamUrl, {
            cf: { cacheEverything: true, cacheTtl: IMMUTABLE_CACHE_SECONDS },
        });
    } catch (_) {
        return new Response("Bad Gateway", { status: 502 });
    }
    if (!upstream.ok) {
        return new Response("Not Found", { status: 404 });
    }

    const headers = new Headers(upstream.headers);
    headers.set("Content-Type", "font/woff2");
    headers.set("Cache-Control", CACHE_CONTROL);
    headers.delete("Set-Cookie");
    const response = new Response(upstream.body, { status: 200, headers });

    try {
        context.waitUntil(cache.put(cacheKey, response.clone()).catch(() => {}));
    } catch (_) {
        // 边缘缓存不可用时仍返回字体响应。
    }
    return response;
}
