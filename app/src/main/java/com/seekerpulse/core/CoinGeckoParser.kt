package com.seekerpulse.core

import org.json.JSONArray
import org.json.JSONObject

/**
 * Zero-reflection org.json parsers matching live CoinGecko, GeckoTerminal, and Solana JSON-RPC schemas.
 */
object CoinGeckoParser {

    fun parseTrendingPools(json: String, nowEpochMs: Long = System.currentTimeMillis()): List<TrendingPool> {
        val root = JSONObject(json)
        val data = root.optJSONArray("data") ?: return emptyList()
        val includedTokens = mutableMapOf<String, JSONObject>()
        val included = root.optJSONArray("included")
        if (included != null) {
            for (i in 0 until included.length()) {
                val item = included.optJSONObject(i) ?: continue
                if (item.optString("type") == "token") {
                    includedTokens[item.optString("id")] = item.optJSONObject("attributes") ?: JSONObject()
                }
            }
        }

        val result = mutableListOf<TrendingPool>()
        for (i in 0 until data.length()) {
            val pool = data.optJSONObject(i) ?: continue
            val attrs = pool.optJSONObject("attributes") ?: continue
            val rels = pool.optJSONObject("relationships")

            val baseTokenId = rels?.optJSONObject("base_token")?.optJSONObject("data")?.optString("id").orEmpty()
            val dexId = rels?.optJSONObject("dex")?.optJSONObject("data")?.optString("id").orEmpty().ifBlank { "solana-dex" }
            val tokenAttrs = includedTokens[baseTokenId]

            val pairName = attrs.optString("name", "UNKNOWN / SOL")
            val baseMint = tokenAttrs?.optString("address").orEmpty()
                .ifBlank { baseTokenId.removePrefix("solana_") }
            val fallbackSymbol = pairName.substringBefore("/").trim().ifBlank { "TOKEN" }
            val baseSymbol = tokenAttrs?.optString("symbol").orEmpty().ifBlank { fallbackSymbol }
            val baseName = tokenAttrs?.optString("name").orEmpty().ifBlank { baseSymbol }

            val priceUsd = attrs.optDoubleFlex("base_token_price_usd")
            val priceChange = attrs.optJSONObject("price_change_percentage")
            val change1h = priceChange.optDoubleFlex("h1")
            val change24h = priceChange.optDoubleFlex("h24")
            val liquidityUsd = attrs.optDoubleFlex("reserve_in_usd")
            val volume24h = attrs.optJSONObject("volume_usd").optDoubleFlex("h24")
            val fdvUsd = attrs.optNullableDoubleFlex("fdv_usd")
            val tx24h = attrs.optJSONObject("transactions")?.optJSONObject("h24")
            val buys24h = tx24h?.optInt("buys", 0) ?: 0
            val sells24h = tx24h?.optInt("sells", 0) ?: 0
            val buyers24h = tx24h?.optInt("buyers", 0) ?: 0
            val sellers24h = tx24h?.optInt("sellers", 0) ?: 0
            val createdAt = attrs.optString("pool_created_at").takeIf { it.isNotBlank() && it != "null" }

            val risk = RugRiskEngine.evaluate(
                liquidityUsd = liquidityUsd,
                volume24hUsd = volume24h,
                change24hPct = change24h,
                buys24h = buys24h,
                sells24h = sells24h,
                poolCreatedAtIso = createdAt,
                rpcAudit = null,
                nowEpochMs = nowEpochMs,
            )

            result.add(
                TrendingPool(
                    poolAddress = attrs.optString("address", pool.optString("id").removePrefix("solana_")),
                    pairName = pairName,
                    baseMint = baseMint,
                    baseSymbol = baseSymbol,
                    baseName = baseName,
                    dexId = dexId,
                    priceUsd = priceUsd,
                    change1hPct = change1h,
                    change24hPct = change24h,
                    liquidityUsd = liquidityUsd,
                    volume24hUsd = volume24h,
                    buys24h = buys24h,
                    sells24h = sells24h,
                    buyers24h = buyers24h,
                    sellers24h = sellers24h,
                    fdvUsd = fdvUsd,
                    poolCreatedAtIso = createdAt,
                    riskReport = risk,
                ),
            )
        }
        return result
    }

    fun parseTokenBrief(
        json: String,
        mintFallback: String,
        rpcAudit: TokenRpcAudit? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TokenBrief {
        val root = JSONObject(json)
        val data = root.optJSONObject("data")
            ?: throw IllegalArgumentException("Missing 'data' object in GeckoTerminal token response")
        val attrs = data.optJSONObject("attributes") ?: JSONObject()

        val included = root.optJSONArray("included")
        var topPoolObj: JSONObject? = null
        if (included != null) {
            for (i in 0 until included.length()) {
                val item = included.optJSONObject(i) ?: continue
                if (item.optString("type") == "pool") {
                    topPoolObj = item
                    break
                }
            }
        }

        val topPoolAttrs = topPoolObj?.optJSONObject("attributes")
        val topPoolRels = topPoolObj?.optJSONObject("relationships")

        val mint = attrs.optString("address").ifBlank { mintFallback }
        val symbol = attrs.optString("symbol").ifBlank { Formatters.shortenAddress(mint) }
        val name = attrs.optString("name").ifBlank { symbol }
        val decimals = attrs.optInt("decimals", rpcAudit?.decimals ?: 6)
        val priceUsd = attrs.optDoubleFlex("price_usd").let { p ->
            if (p > 0.0) p else topPoolAttrs.optDoubleFlex("base_token_price_usd")
        }
        val totalReserve = attrs.optDoubleFlex("total_reserve_in_usd").let { r ->
            if (r > 0.0) r else topPoolAttrs.optDoubleFlex("reserve_in_usd")
        }
        val volume24h = attrs.optJSONObject("volume_usd").optDoubleFlex("h24").let { v ->
            if (v > 0.0) v else topPoolAttrs?.optJSONObject("volume_usd").optDoubleFlex("h24")
        }
        val change24h = topPoolAttrs?.optJSONObject("price_change_percentage").optDoubleFlex("h24")
        val tx24h = topPoolAttrs?.optJSONObject("transactions")?.optJSONObject("h24")
        val buys24h = tx24h?.optInt("buys", 0) ?: 0
        val sells24h = tx24h?.optInt("sells", 0) ?: 0
        val topPoolCreatedAt = topPoolAttrs?.optString("pool_created_at")?.takeIf { it.isNotBlank() && it != "null" }
        val topPoolAddress = topPoolAttrs?.optString("address")?.takeIf { it.isNotBlank() }
        val topPoolName = topPoolAttrs?.optString("name")?.takeIf { it.isNotBlank() }
        val dexId = topPoolRels?.optJSONObject("dex")?.optJSONObject("data")?.optString("id")?.takeIf { it.isNotBlank() }

        val risk = RugRiskEngine.evaluate(
            liquidityUsd = totalReserve,
            volume24hUsd = volume24h,
            change24hPct = change24h,
            buys24h = buys24h,
            sells24h = sells24h,
            poolCreatedAtIso = topPoolCreatedAt,
            rpcAudit = rpcAudit,
            nowEpochMs = nowEpochMs,
        )

        return TokenBrief(
            mint = mint,
            name = name,
            symbol = symbol,
            decimals = decimals,
            priceUsd = priceUsd,
            fdvUsd = attrs.optNullableDoubleFlex("fdv_usd"),
            marketCapUsd = attrs.optNullableDoubleFlex("market_cap_usd"),
            totalReserveUsd = totalReserve,
            volume24hUsd = volume24h,
            change24hPct = change24h,
            buys24h = buys24h,
            sells24h = sells24h,
            topPoolAddress = topPoolAddress,
            topPoolName = topPoolName,
            topPoolCreatedAtIso = topPoolCreatedAt,
            dexId = dexId,
            rpcAudit = rpcAudit,
            riskReport = risk,
        )
    }

    fun parseSimplePrices(json: String): Map<String, FiatPriceQuote> {
        val root = JSONObject(json)
        val result = mutableMapOf<String, FiatPriceQuote>()
        val keys = root.keys()
        while (keys.hasNext()) {
            val coinId = keys.next()
            val entry = root.optJSONObject(coinId) ?: continue
            val priceMap = mutableMapOf<FiatCurrency, Double>()
            for (currency in FiatCurrency.entries) {
                val value = entry.optDoubleFlex(currency.apiKey)
                if (value > 0.0) {
                    priceMap[currency] = value
                }
            }
            val change24h = entry.optDoubleFlex("usd_24h_change")
            if (priceMap.isNotEmpty()) {
                result[coinId] = FiatPriceQuote(
                    coinGeckoId = coinId,
                    prices = priceMap,
                    change24hPct = change24h,
                )
            }
        }
        return result
    }

    fun parseSolanaRpcBalanceSol(json: String): Double {
        val root = JSONObject(json)
        val lamports = root.optJSONObject("result")?.optLong("value", 0L) ?: 0L
        return lamports.toDouble() / 1_000_000_000.0
    }

    fun parseSolanaRpcLatestBlockhash(json: String): String? {
        val root = JSONObject(json)
        val hash = root.optJSONObject("result")
            ?.optJSONObject("value")
            ?.optString("blockhash")
            .orEmpty()
        return hash.takeIf { SolanaTxBuilder.isValidSolanaAddress(it) }
    }

    fun parseSolanaRpcMintAudit(json: String, rpcSource: String): TokenRpcAudit? {
        val root = JSONObject(json)
        val value = root.optJSONObject("result")?.optJSONObject("value") ?: return null
        val owner = value.optString("owner")
        val isToken2022 = owner == SolanaTxBuilder.TOKEN_2022_PROGRAM_ID
        val parsed = value.optJSONObject("data")?.optJSONObject("parsed") ?: return null
        if (parsed.optString("type") != "mint") return null
        val info = parsed.optJSONObject("info") ?: return null

        val mintAuth = info.optString("mintAuthority")
        val freezeAuth = info.optString("freezeAuthority")
        val hasMintAuth = !info.isNull("mintAuthority") && mintAuth.isNotBlank() && mintAuth != "null"
        val hasFreezeAuth = !info.isNull("freezeAuthority") && freezeAuth.isNotBlank() && freezeAuth != "null"
        val decimals = info.optInt("decimals", 0)
        val rawSupply = info.optString("supply").toDoubleOrNull()
        val uiSupply = if (rawSupply != null) rawSupply / Math.pow(10.0, decimals.toDouble()) else null

        return TokenRpcAudit(
            mintAuthorityActive = hasMintAuth,
            freezeAuthorityActive = hasFreezeAuth,
            supplyUi = uiSupply,
            decimals = decimals,
            isToken2022 = isToken2022,
            rpcSource = rpcSource,
        )
    }

    fun parseSolanaRpcTokenAccounts(json: String, isToken2022: Boolean): List<WalletTokenHolding> {
        val root = JSONObject(json)
        val arr: JSONArray = root.optJSONObject("result")?.optJSONArray("value") ?: return emptyList()
        val holdings = mutableListOf<WalletTokenHolding>()
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val info = item.optJSONObject("account")
                ?.optJSONObject("data")
                ?.optJSONObject("parsed")
                ?.optJSONObject("info") ?: continue
            val mint = info.optString("mint")
            val tokenAmount = info.optJSONObject("tokenAmount") ?: continue
            val uiAmount = tokenAmount.optDoubleFlex("uiAmount")
            val decimals = tokenAmount.optInt("decimals", 0)
            if (mint.isNotBlank() && uiAmount > 0.0) {
                holdings.add(
                    WalletTokenHolding(
                        mint = mint,
                        uiAmount = uiAmount,
                        decimals = decimals,
                        isToken2022 = isToken2022,
                    ),
                )
            }
        }
        return holdings
    }

    private fun JSONObject?.optDoubleFlex(key: String): Double {
        if (this == null || !has(key) || isNull(key)) return 0.0
        val raw = opt(key) ?: return 0.0
        return when (raw) {
            is Number -> raw.toDouble().takeIf { it.isFinite() } ?: 0.0
            is String -> raw.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
            else -> 0.0
        }
    }

    private fun JSONObject?.optNullableDoubleFlex(key: String): Double? {
        if (this == null || !has(key) || isNull(key)) return null
        val raw = opt(key) ?: return null
        return when (raw) {
            is Number -> raw.toDouble().takeIf { it.isFinite() }
            is String -> raw.toDoubleOrNull()?.takeIf { it.isFinite() }
            else -> null
        }
    }
}
