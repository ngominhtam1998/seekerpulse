/**
 * SeekerPulse Cloudflare Worker Proxy for CoinGecko & GeckoTerminal APIs.
 *
 * Security model:
 * - Zero API keys are ever shipped in the Android APK or committed to Git.
 * - Injects `x-cg-pro-api-key` or `x-cg-demo-api-key` strictly server-side from
 *   Cloudflare Worker Secrets (`wrangler secret put COINGECKO_API_KEY`).
 * - Applies short 15s edge caching to protect rate limits across mobile clients.
 *
 * Supported routes:
 *   GET /coingecko/<path>?<query>      -> https://pro-api.coingecko.com/api/v3/<path> (or api.coingecko.com)
 *   GET /geckoterminal/<path>?<query>  -> https://pro-api.coingecko.com/api/v3/onchain/<path> (or api.geckoterminal.com/api/v2/<path>)
 *   GET /health                        -> { "ok": true, "mode": "pro" | "demo" | "public" }
 */
export default {
  async fetch(request, env) {
    if (request.method === "OPTIONS") {
      return new Response(null, { status: 204, headers: corsHeaders() });
    }
    if (request.method !== "GET") {
      return jsonResponse({ error: "Only GET requests are supported" }, 405);
    }

    const url = new URL(request.url);
    const path = url.pathname;

    if (path === "/health") {
      const mode = env.COINGECKO_PRO_API_KEY
        ? "pro"
        : env.COINGECKO_DEMO_API_KEY
          ? "demo"
          : "public";
      return jsonResponse({ ok: true, service: "seekerpulse-proxy", mode }, 200);
    }

    let upstreamUrl = null;
    const upstreamHeaders = new Headers({
      Accept: "application/json",
      "User-Agent": "SeekerPulse-Proxy/1.0",
    });

    if (path.startsWith("/coingecko/")) {
      const rest = path.slice("/coingecko/".length);
      if (env.COINGECKO_PRO_API_KEY) {
        upstreamUrl = `https://pro-api.coingecko.com/api/v3/${rest}${url.search}`;
        upstreamHeaders.set("x-cg-pro-api-key", env.COINGECKO_PRO_API_KEY);
      } else {
        upstreamUrl = `https://api.coingecko.com/api/v3/${rest}${url.search}`;
        if (env.COINGECKO_DEMO_API_KEY) {
          upstreamHeaders.set("x-cg-demo-api-key", env.COINGECKO_DEMO_API_KEY);
        }
      }
    } else if (path.startsWith("/geckoterminal/")) {
      const rest = path.slice("/geckoterminal/".length);
      if (env.COINGECKO_PRO_API_KEY) {
        upstreamUrl = `https://pro-api.coingecko.com/api/v3/onchain/${rest}${url.search}`;
        upstreamHeaders.set("x-cg-pro-api-key", env.COINGECKO_PRO_API_KEY);
      } else {
        upstreamUrl = `https://api.geckoterminal.com/api/v2/${rest}${url.search}`;
      }
    } else {
      return jsonResponse({ error: "Unknown route. Use /coingecko/*, /geckoterminal/*, or /health" }, 404);
    }

    const upstreamResp = await fetch(upstreamUrl, {
      method: "GET",
      headers: upstreamHeaders,
      cf: { cacheTtl: 15, cacheEverything: true },
    });

    const headers = new Headers(corsHeaders());
    headers.set("Content-Type", upstreamResp.headers.get("Content-Type") || "application/json");
    headers.set("Cache-Control", "public, max-age=15");
    headers.set("X-Attribution", "Data powered by CoinGecko API");

    return new Response(upstreamResp.body, {
      status: upstreamResp.status,
      headers,
    });
  },
};

function corsHeaders() {
  return {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Methods": "GET, OPTIONS",
    "Access-Control-Allow-Headers": "Content-Type, Accept",
  };
}

function jsonResponse(obj, status) {
  return new Response(JSON.stringify(obj), {
    status,
    headers: { ...corsHeaders(), "Content-Type": "application/json" },
  });
}
