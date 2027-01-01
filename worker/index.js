// NewNana Web 的 Cloudflare Worker：静态资源由 Workers Static Assets 托管，
// 仅 /font-fallback/* 进入 Worker 脚本，把 Compose 按需加载的 Noto 回退字体
// 从 fonts.gstatic.com 同源代理回来，浏览器不直接请求 Google 域名。

const MAX_PATH_LENGTH = 256;
const IMMUTABLE_CACHE_SECONDS = 365 * 24 * 60 * 60;
const CACHE_CONTROL = `public, max-age=${IMMUTABLE_CACHE_SECONDS}, immutable`;
const FALLBACK_PATH = /^[A-Za-z0-9][A-Za-z0-9/_.-]*\.woff2$/;
const FALLBACK_PREFIX = "/font-fallback/";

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

async function handleFontFallback(request, path, ctx) {
    if (request.method !== "GET") {
        return new Response("Method Not Allowed", {
            status: 405,
            headers: { Allow: "GET" },
        });
    }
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
        // 本地 wrangler dev 等环境可能没有 Cache API，跳过缓存直接回源。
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
        ctx.waitUntil(cache.put(cacheKey, response.clone()).catch(() => {}));
    } catch (_) {
        // 边缘缓存不可用时仍返回字体响应。
    }
    return response;
}

export default {
    async fetch(request, env, ctx) {
        const url = new URL(request.url);
        if (url.pathname.startsWith(FALLBACK_PREFIX)) {
            return handleFontFallback(request, url.pathname.slice(FALLBACK_PREFIX.length), ctx);
        }
        return env.ASSETS.fetch(request);
    },
};
