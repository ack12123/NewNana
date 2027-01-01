// NewNana Web 的 Cloudflare Worker：静态资源由 Workers Static Assets 托管，
// 仅 /font-fallback/* 进入 Worker 脚本，把 Compose 按需加载的 Noto 回退字体
// 从 fonts.gstatic.com 同源代理回来，浏览器不直接请求 Google 域名。

const MAX_PATH_LENGTH = 256;
const IMMUTABLE_CACHE_SECONDS = 365 * 24 * 60 * 60;
const CACHE_CONTROL = `public, max-age=${IMMUTABLE_CACHE_SECONDS}, immutable`;
const NEGATIVE_CACHE_SECONDS = 300;
const NEGATIVE_CACHE_CONTROL = `public, max-age=${NEGATIVE_CACHE_SECONDS}`;
const UPSTREAM_TIMEOUT_MS = 8000;
const FALLBACK_PATH = /^[A-Za-z0-9][A-Za-z0-9/_.-]*\.woff2$/;
const FALLBACK_PREFIX = "/font-fallback/";
const UPSTREAM_RESPONSE_HEADERS = ["Content-Length", "ETag", "Last-Modified"];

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

function withBodyForMethod(response, method) {
    if (method !== "HEAD") return response;
    if (response.body) {
        response.body.cancel().catch(() => {});
    }
    return new Response(null, {
        status: response.status,
        statusText: response.statusText,
        headers: response.headers,
    });
}

function notFoundResponse() {
    return new Response("Not Found", {
        status: 404,
        headers: {
            "Content-Type": "text/plain; charset=utf-8",
            "Cache-Control": NEGATIVE_CACHE_CONTROL,
        },
    });
}

function badGatewayResponse() {
    return new Response("Bad Gateway", {
        status: 502,
        headers: {
            "Content-Type": "text/plain; charset=utf-8",
            "Cache-Control": "no-store",
        },
    });
}

function cacheResponse(ctx, cache, cacheKey, response) {
    try {
        ctx.waitUntil(cache.put(cacheKey, response.clone()).catch(() => {}));
    } catch (_) {
        // 边缘缓存不可用时仍返回字体响应。
    }
}

function buildFontHeaders(upstream) {
    const headers = new Headers({
        "Content-Type": "font/woff2",
        "Cache-Control": CACHE_CONTROL,
    });
    for (const name of UPSTREAM_RESPONSE_HEADERS) {
        const value = upstream.headers.get(name);
        if (value) headers.set(name, value);
    }
    return headers;
}

async function handleFontFallback(request, path, ctx) {
    const method = request.method;
    if (method !== "GET" && method !== "HEAD") {
        return new Response("Method Not Allowed", {
            status: 405,
            headers: { Allow: "GET, HEAD" },
        });
    }
    if (!isValidFallbackPath(path)) {
        return withBodyForMethod(notFoundResponse(), method);
    }

    const upstreamUrl = `https://fonts.gstatic.com/s/${path}`;
    const cache = caches.default;
    const cacheKey = new Request(upstreamUrl, { method: "GET" });

    try {
        const cached = await cache.match(cacheKey);
        if (cached) return withBodyForMethod(cached, method);
    } catch (_) {
        // 本地 wrangler dev 等环境可能没有 Cache API，跳过缓存直接回源。
    }

    let upstream;
    try {
        upstream = await fetch(upstreamUrl, {
            cf: { cacheEverything: true, cacheTtl: IMMUTABLE_CACHE_SECONDS },
            signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
        });
    } catch (_) {
        return withBodyForMethod(badGatewayResponse(), method);
    }
    if (upstream.status === 404 || upstream.status === 410) {
        const response = notFoundResponse();
        cacheResponse(ctx, cache, cacheKey, response);
        return withBodyForMethod(response, method);
    }
    if (!upstream.ok) {
        return withBodyForMethod(badGatewayResponse(), method);
    }

    const headers = buildFontHeaders(upstream);
    const response = new Response(upstream.body, { status: 200, headers });
    cacheResponse(ctx, cache, cacheKey, response);
    return withBodyForMethod(response, method);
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
