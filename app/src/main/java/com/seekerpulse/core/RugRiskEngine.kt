package com.seekerpulse.core

import java.time.Instant
import java.util.Locale

/**
 * Deterministic on-chain rug-risk & pool health scoring engine (0..100, higher = safer).
 * Combines CoinGecko/GeckoTerminal DEX liquidity, age, wash-volume ratio, buy/sell imbalance,
 * and live Solana RPC Mint/Freeze authority flags.
 */
object RugRiskEngine {

    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 86_400_000L

    fun evaluate(
        liquidityUsd: Double,
        volume24hUsd: Double,
        change24hPct: Double,
        buys24h: Int,
        sells24h: Int,
        poolCreatedAtIso: String?,
        rpcAudit: TokenRpcAudit? = null,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): RugRiskReport {
        var score = 90
        val signals = mutableListOf<RugRiskSignal>()

        // 1. Liquidity depth
        when {
            liquidityUsd < 5_000.0 -> {
                score -= 38
                signals.add(
                    RugRiskSignal(
                        label = "Critical Thin Liquidity",
                        detail = "Pool reserve ${Formatters.formatCompactUsd(liquidityUsd)} (<$5K) — severe slippage & rug exposure",
                        deltaPoints = -38,
                        isWarning = true,
                    ),
                )
            }
            liquidityUsd < 25_000.0 -> {
                score -= 24
                signals.add(
                    RugRiskSignal(
                        label = "Low Liquidity",
                        detail = "Pool reserve ${Formatters.formatCompactUsd(liquidityUsd)} (<$25K) — high price impact",
                        deltaPoints = -24,
                        isWarning = true,
                    ),
                )
            }
            liquidityUsd < 100_000.0 -> {
                score -= 10
                signals.add(
                    RugRiskSignal(
                        label = "Moderate Liquidity",
                        detail = "Pool reserve ${Formatters.formatCompactUsd(liquidityUsd)} — use limit/small clips",
                        deltaPoints = -10,
                        isWarning = false,
                    ),
                )
            }
            liquidityUsd >= 500_000.0 -> {
                score += 5
                signals.add(
                    RugRiskSignal(
                        label = "Deep Liquidity",
                        detail = "Reserve ${Formatters.formatCompactUsd(liquidityUsd)} supports clean mobile execution",
                        deltaPoints = +5,
                        isWarning = false,
                    ),
                )
            }
            else -> {
                signals.add(
                    RugRiskSignal(
                        label = "Healthy Liquidity",
                        detail = "Reserve ${Formatters.formatCompactUsd(liquidityUsd)} across active Solana DEX pool",
                        deltaPoints = 0,
                        isWarning = false,
                    ),
                )
            }
        }

        // 2. Pool age
        val ageMs = parseAgeMs(poolCreatedAtIso, nowEpochMs)
        if (ageMs != null) {
            when {
                ageMs < DAY_MS -> {
                    val hours = (ageMs / HOUR_MS).coerceAtLeast(1L)
                    score -= 20
                    signals.add(
                        RugRiskSignal(
                            label = "Brand-New Pool (${hours}h old)",
                            detail = "Pool launched <24h ago — elevated early-launch volatility",
                            deltaPoints = -20,
                            isWarning = true,
                        ),
                    )
                }
                ageMs < 7 * DAY_MS -> {
                    val days = (ageMs / DAY_MS).coerceAtLeast(1L)
                    score -= 10
                    signals.add(
                        RugRiskSignal(
                            label = "Young Pool (${days}d old)",
                            detail = "Pool is under 7 days old — monitor LP retention",
                            deltaPoints = -10,
                            isWarning = true,
                        ),
                    )
                }
                ageMs >= 90 * DAY_MS -> {
                    val days = ageMs / DAY_MS
                    score += 5
                    signals.add(
                        RugRiskSignal(
                            label = "Seasoned Pool (${days}d old)",
                            detail = "Battle-tested pool age reduces instant-rug probability",
                            deltaPoints = +5,
                            isWarning = false,
                        ),
                    )
                }
            }
        }

        // 3. Volume / Liquidity wash ratio
        if (liquidityUsd > 0.0 && volume24hUsd > 0.0) {
            val volLiqRatio = volume24hUsd / liquidityUsd
            when {
                volLiqRatio > 25.0 -> {
                    score -= 18
                    signals.add(
                        RugRiskSignal(
                            label = "Extreme Wash/Churn Ratio",
                            detail = String.format(Locale.US, "24h Vol/Liq is %.1fx (>25x) — potential bot churn", volLiqRatio),
                            deltaPoints = -18,
                            isWarning = true,
                        ),
                    )
                }
                volLiqRatio > 12.0 -> {
                    score -= 9
                    signals.add(
                        RugRiskSignal(
                            label = "Elevated Vol/Liq Turnover",
                            detail = String.format(Locale.US, "24h Vol/Liq is %.1fx — high speculative turnover", volLiqRatio),
                            deltaPoints = -9,
                            isWarning = true,
                        ),
                    )
                }
            }
        }

        // 4. Buy / Sell transaction pressure & honeypot check
        val totalTx = buys24h + sells24h
        if (totalTx >= 20) {
            val buyRatio = buys24h.toDouble() / totalTx.toDouble()
            when {
                buyRatio >= 0.92 -> {
                    score -= 20
                    signals.add(
                        RugRiskSignal(
                            label = "Honeypot Warning (${(buyRatio * 100).toInt()}% Buys)",
                            detail = "$buys24h buys vs $sells24h sells — verify sells are not blocked",
                            deltaPoints = -20,
                            isWarning = true,
                        ),
                    )
                }
                buyRatio <= 0.28 -> {
                    score -= 16
                    signals.add(
                        RugRiskSignal(
                            label = "Heavy Sell Pressure (${(buyRatio * 100).toInt()}% Buys)",
                            detail = "$sells24h sells vs $buys24h buys in 24h — active distribution",
                            deltaPoints = -16,
                            isWarning = true,
                        ),
                    )
                }
                else -> {
                    signals.add(
                        RugRiskSignal(
                            label = "Balanced Order Flow",
                            detail = "${(buyRatio * 100).toInt()}% buys ($buys24h) / ${(100 - (buyRatio * 100).toInt())}% sells ($sells24h)",
                            deltaPoints = 0,
                            isWarning = false,
                        ),
                    )
                }
            }
        }

        // 5. 24h price drawdown
        if (change24hPct <= -45.0) {
            score -= 14
            signals.add(
                RugRiskSignal(
                    label = "Severe 24h Drawdown",
                    detail = "Down ${Formatters.formatPercent(change24hPct)} in 24h — cascading sell risk",
                    deltaPoints = -14,
                    isWarning = true,
                ),
            )
        }

        // 6. Live Solana RPC Mint & Freeze Authorities
        if (rpcAudit != null) {
            when (rpcAudit.mintAuthorityActive) {
                true -> {
                    score -= 18
                    signals.add(
                        RugRiskSignal(
                            label = "Mint Authority ACTIVE",
                            detail = "Creator can mint unlimited supply on-chain (${rpcAudit.rpcSource})",
                            deltaPoints = -18,
                            isWarning = true,
                        ),
                    )
                }
                false -> {
                    score += 4
                    signals.add(
                        RugRiskSignal(
                            label = "Mint Authority Revoked",
                            detail = "Fixed supply verified directly via ${rpcAudit.rpcSource}",
                            deltaPoints = +4,
                            isWarning = false,
                        ),
                    )
                }
                null -> Unit
            }

            when (rpcAudit.freezeAuthorityActive) {
                true -> {
                    score -= 22
                    signals.add(
                        RugRiskSignal(
                            label = "Freeze Authority ACTIVE",
                            detail = "Authority can freeze holder token accounts on-chain",
                            deltaPoints = -22,
                            isWarning = true,
                        ),
                    )
                }
                false -> {
                    score += 3
                    signals.add(
                        RugRiskSignal(
                            label = "Freeze Authority Revoked",
                            detail = "Transfers cannot be frozen by deployer",
                            deltaPoints = +3,
                            isWarning = false,
                        ),
                    )
                }
                null -> Unit
            }
        }

        val clamped = score.coerceIn(0, 100)
        val level = when {
            clamped >= 75 -> RugRiskLevel.SAFE
            clamped >= 45 -> RugRiskLevel.CAUTION
            else -> RugRiskLevel.HIGH_RISK
        }

        val warnings = signals.count { it.isWarning }
        val summary = when (level) {
            RugRiskLevel.SAFE -> "Solid liquidity & flow profile ($clamped/100) with $warnings minor warning(s)."
            RugRiskLevel.CAUTION -> "Mixed long-tail signals ($clamped/100) — $warnings risk flag(s) detected; verify before sizing."
            RugRiskLevel.HIGH_RISK -> "High rug/slippage risk ($clamped/100) — $warnings critical flag(s) triggered. Proceed with extreme caution."
        }

        return RugRiskReport(
            score = clamped,
            level = level,
            summary = summary,
            signals = signals,
        )
    }

    private fun parseAgeMs(iso: String?, nowEpochMs: Long): Long? {
        if (iso.isNullOrBlank()) return null
        return try {
            val createdMs = Instant.parse(iso.trim()).toEpochMilli()
            (nowEpochMs - createdMs).coerceAtLeast(0L)
        } catch (_: Exception) {
            null
        }
    }
}
