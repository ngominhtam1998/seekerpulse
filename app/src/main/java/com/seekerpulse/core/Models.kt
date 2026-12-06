package com.seekerpulse.core

import java.util.Locale
import kotlin.math.abs

enum class RugRiskLevel(val label: String) {
    SAFE("SAFE"),
    CAUTION("CAUTION"),
    HIGH_RISK("HIGH RISK"),
}

data class RugRiskSignal(
    val label: String,
    val detail: String,
    val deltaPoints: Int,
    val isWarning: Boolean,
)

data class RugRiskReport(
    val score: Int,
    val level: RugRiskLevel,
    val summary: String,
    val signals: List<RugRiskSignal>,
)

data class TokenRpcAudit(
    val mintAuthorityActive: Boolean?,
    val freezeAuthorityActive: Boolean?,
    val supplyUi: Double?,
    val decimals: Int?,
    val isToken2022: Boolean,
    val rpcSource: String,
)

data class TrendingPool(
    val poolAddress: String,
    val pairName: String,
    val baseMint: String,
    val baseSymbol: String,
    val baseName: String,
    val dexId: String,
    val priceUsd: Double,
    val change1hPct: Double,
    val change24hPct: Double,
    val liquidityUsd: Double,
    val volume24hUsd: Double,
    val buys24h: Int,
    val sells24h: Int,
    val buyers24h: Int,
    val sellers24h: Int,
    val fdvUsd: Double?,
    val poolCreatedAtIso: String?,
    val riskReport: RugRiskReport,
)

data class TokenBrief(
    val mint: String,
    val name: String,
    val symbol: String,
    val decimals: Int,
    val priceUsd: Double,
    val fdvUsd: Double?,
    val marketCapUsd: Double?,
    val totalReserveUsd: Double,
    val volume24hUsd: Double,
    val change24hPct: Double,
    val buys24h: Int,
    val sells24h: Int,
    val topPoolAddress: String?,
    val topPoolName: String?,
    val topPoolCreatedAtIso: String?,
    val dexId: String?,
    val rpcAudit: TokenRpcAudit?,
    val riskReport: RugRiskReport,
)

enum class FiatCurrency(val code: String, val symbol: String, val apiKey: String) {
    USD("USD", "$", "usd"),
    VND("VND", "₫", "vnd"),
    EUR("EUR", "€", "eur"),
    JPY("JPY", "¥", "jpy"),
}

enum class SettlementAsset(
    val symbol: String,
    val displayName: String,
    val coinGeckoId: String,
    val splMint: String?,
    val decimals: Int,
) {
    SOL("SOL", "Solana", "solana", null, 9),
    USDC("USDC", "USD Coin", "usd-coin", "EPjFWdd5AufqSSqeM2qN1xzybapC8G4wEGGkZwyTDt1v", 6),
    BONK("BONK", "Bonk", "bonk", "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", 5),
    JUP("JUP", "Jupiter", "jupiter-exchange-solana", "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN", 6),
}

data class FiatPriceQuote(
    val coinGeckoId: String,
    val prices: Map<FiatCurrency, Double>,
    val change24hPct: Double,
)

enum class AlertCondition(val label: String) {
    PRICE_ABOVE("Price Above ($)"),
    PRICE_BELOW("Price Below ($)"),
    LIQUIDITY_BELOW("Liquidity Below ($)"),
}

data class PriceAlertRule(
    val id: String,
    val mint: String,
    val symbol: String,
    val condition: AlertCondition,
    val threshold: Double,
    val enabled: Boolean = true,
    val lastTriggeredEpochMs: Long = 0L,
)

data class AlertEvaluation(
    val rule: PriceAlertRule,
    val currentPriceUsd: Double,
    val currentLiquidityUsd: Double,
    val triggered: Boolean,
    val headline: String,
    val body: String,
)

data class SolanaPayRequest(
    val recipient: String,
    val amount: Double? = null,
    val splTokenMint: String? = null,
    val label: String? = null,
    val message: String? = null,
    val memo: String? = null,
    val rawUri: String,
)

sealed interface ScannedTarget {
    data class TokenMint(val mint: String, val sourceHint: String) : ScannedTarget
    data class PaymentRequest(val request: SolanaPayRequest) : ScannedTarget
    data class Invalid(val raw: String, val reason: String) : ScannedTarget
}

data class WalletTokenHolding(
    val mint: String,
    val uiAmount: Double,
    val decimals: Int,
    val isToken2022: Boolean,
)

data class WalletOnChainProfile(
    val address: String,
    val clusterLabel: String,
    val solBalance: Double,
    val splTokenCount: Int,
    val hasSeekerGenesisToken: Boolean,
    val hasSkrToken: Boolean,
    val tokenPreview: List<WalletTokenHolding>,
    val lastUpdatedMs: Long,
)

data class WidgetTokenSnapshot(
    val symbol: String,
    val mint: String,
    val priceText: String,
    val changeText: String,
    val isPositive: Boolean,
    val riskLabel: String,
)

data class WidgetSnapshot(
    val walletLabel: String,
    val tokens: List<WidgetTokenSnapshot>,
    val updatedAtText: String,
)

data class SampleTokenPreset(
    val symbol: String,
    val name: String,
    val mint: String,
)

object SampleTokens {
    val presets: List<SampleTokenPreset> = listOf(
        SampleTokenPreset("BONK", "Bonk", "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"),
        SampleTokenPreset("JUP", "Jupiter", "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"),
        SampleTokenPreset("WIF", "dogwifhat", "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm"),
        SampleTokenPreset("JTO", "Jito", "jtojtomepa8beP8AuQc6eXt5FriJwfFMwQx2v2f9mCL"),
        SampleTokenPreset("PYTH", "Pyth Network", "HZ1JovNiVvGrGNiiYvEozEVgZ58xaU3RKwX8eACQBCt3"),
    )
}

object Formatters {
    fun formatUsdPrice(price: Double): String {
        if (price.isNaN() || price.isInfinite() || price <= 0.0) return "$0.00"
        return when {
            price >= 1_000.0 -> String.format(Locale.US, "$%,.2f", price)
            price >= 1.0 -> String.format(Locale.US, "$%.4f", price)
            price >= 0.01 -> String.format(Locale.US, "$%.5f", price)
            price >= 0.0001 -> String.format(Locale.US, "$%.6f", price)
            else -> String.format(Locale.US, "$%.8f", price)
        }
    }

    fun formatCompactUsd(amount: Double): String {
        if (amount.isNaN() || amount.isInfinite()) return "$0"
        val a = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            a >= 1_000_000_000.0 -> String.format(Locale.US, "%s$%.2fB", sign, a / 1_000_000_000.0)
            a >= 1_000_000.0 -> String.format(Locale.US, "%s$%.2fM", sign, a / 1_000_000.0)
            a >= 1_000.0 -> String.format(Locale.US, "%s$%.1fK", sign, a / 1_000.0)
            else -> String.format(Locale.US, "%s$%.0f", sign, a)
        }
    }

    fun formatPercent(pct: Double): String {
        if (pct.isNaN() || pct.isInfinite()) return "0.0%"
        val prefix = if (pct >= 0.0) "+" else ""
        return String.format(Locale.US, "%s%.1f%%", prefix, pct)
    }

    fun formatFiat(amount: Double, currency: FiatCurrency): String {
        if (amount.isNaN() || amount.isInfinite()) return "${currency.symbol}0"
        return when (currency) {
            FiatCurrency.VND, FiatCurrency.JPY -> String.format(Locale.US, "%s%,.0f", currency.symbol, amount)
            FiatCurrency.USD, FiatCurrency.EUR -> String.format(Locale.US, "%s%,.2f", currency.symbol, amount)
        }
    }

    fun formatTokenAmount(amount: Double, symbol: String): String {
        if (amount.isNaN() || amount.isInfinite()) return "0 $symbol"
        val formatted = when {
            amount >= 1000.0 -> String.format(Locale.US, "%,.2f", amount)
            amount >= 1.0 -> String.format(Locale.US, "%.4f", amount)
            else -> String.format(Locale.US, "%.6f", amount)
        }
        return "$formatted $symbol"
    }

    fun shortenAddress(address: String, head: Int = 4, tail: Int = 4): String {
        if (address.length <= head + tail + 2) return address
        return "${address.take(head)}…${address.takeLast(tail)}"
    }
}
