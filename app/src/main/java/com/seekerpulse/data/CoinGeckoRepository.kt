package com.seekerpulse.data

import com.seekerpulse.core.CoinGeckoParser
import com.seekerpulse.core.FiatPriceQuote
import com.seekerpulse.core.TokenBrief
import com.seekerpulse.core.TokenRpcAudit
import com.seekerpulse.core.TrendingPool
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * CoinGecko & GeckoTerminal on-chain HTTP repository.
 * Contains ZERO API keys: defaults to CoinGecko / GeckoTerminal public endpoints and
 * optionally routes through a user-hosted Cloudflare Worker proxy (`proxyBaseUrl`)
 * that injects Pro keys server-side.
 */
class CoinGeckoRepository {

    @Volatile
    private var cachedTrending: Pair<Long, List<TrendingPool>>? = null

    @Volatile
    private var cachedFiat: Pair<Long, Map<String, FiatPriceQuote>>? = null

    suspend fun fetchTrendingPools(
        proxyBaseUrl: String = "",
        forceRefresh: Boolean = false,
    ): List<TrendingPool> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = cachedTrending
        if (!forceRefresh && cached != null && (now - cached.first) < CACHE_TTL_MS) {
            return@withContext cached.second
        }
        val base = cleanBase(proxyBaseUrl)
        val url = if (base.isEmpty()) {
            "$GECKOTERMINAL_PUBLIC_BASE/networks/solana/trending_pools?page=1&include=base_token,quote_token,dex"
        } else {
            "$base/geckoterminal/networks/solana/trending_pools?page=1&include=base_token,quote_token,dex"
        }
        val body = httpGet(url)
        val pools = CoinGeckoParser.parseTrendingPools(body, nowEpochMs = now)
        cachedTrending = now to pools
        pools
    }

    suspend fun fetchTokenBrief(
        mint: String,
        rpcAudit: TokenRpcAudit? = null,
        proxyBaseUrl: String = "",
    ): TokenBrief = withContext(Dispatchers.IO) {
        val cleanMint = mint.trim()
        val base = cleanBase(proxyBaseUrl)
        val url = if (base.isEmpty()) {
            "$GECKOTERMINAL_PUBLIC_BASE/networks/solana/tokens/$cleanMint?include=top_pools"
        } else {
            "$base/geckoterminal/networks/solana/tokens/$cleanMint?include=top_pools"
        }
        val body = httpGet(url)
        CoinGeckoParser.parseTokenBrief(body, mintFallback = cleanMint, rpcAudit = rpcAudit)
    }

    suspend fun fetchFiatPrices(
        proxyBaseUrl: String = "",
        forceRefresh: Boolean = false,
    ): Map<String, FiatPriceQuote> = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val cached = cachedFiat
        if (!forceRefresh && cached != null && (now - cached.first) < CACHE_TTL_MS) {
            return@withContext cached.second
        }
        val ids = "solana,usd-coin,bonk,jupiter-exchange-solana"
        val currencies = "usd,vnd,eur,jpy"
        val base = cleanBase(proxyBaseUrl)
        val url = if (base.isEmpty()) {
            "$COINGECKO_PUBLIC_BASE/simple/price?ids=$ids&vs_currencies=$currencies&include_24hr_change=true"
        } else {
            "$base/coingecko/simple/price?ids=$ids&vs_currencies=$currencies&include_24hr_change=true"
        }
        val body = httpGet(url)
        val quotes = CoinGeckoParser.parseSimplePrices(body)
        cachedFiat = now to quotes
        quotes
    }

    private fun cleanBase(proxyBaseUrl: String): String {
        val trimmed = proxyBaseUrl.trim().trimEnd('/')
        return if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) trimmed else ""
    }

    private fun httpGet(urlString: String): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "SeekerPulse-Android/1.0")
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("HTTP $code from CoinGecko API${if (code == 429) " (rate limited — retry shortly or configure proxy)" else ""}")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val GECKOTERMINAL_PUBLIC_BASE = "https://api.geckoterminal.com/api/v2"
        private const val COINGECKO_PUBLIC_BASE = "https://api.coingecko.com/api/v3"
        private const val CACHE_TTL_MS = 20_000L
        private const val TIMEOUT_MS = 10_000
    }
}
