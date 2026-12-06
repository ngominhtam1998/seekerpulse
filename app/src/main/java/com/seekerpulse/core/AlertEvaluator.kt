package com.seekerpulse.core

/**
 * Pure deterministic alert evaluator with cooldown deduplication.
 */
object AlertEvaluator {
    const val DEFAULT_COOLDOWN_MS: Long = 15 * 60 * 1000L // 15 minutes

    fun evaluate(
        rule: PriceAlertRule,
        currentPriceUsd: Double,
        currentLiquidityUsd: Double,
        nowEpochMs: Long = System.currentTimeMillis(),
        cooldownMs: Long = DEFAULT_COOLDOWN_MS,
        ignoreCooldown: Boolean = false,
    ): AlertEvaluation {
        if (!rule.enabled) {
            return AlertEvaluation(
                rule = rule,
                currentPriceUsd = currentPriceUsd,
                currentLiquidityUsd = currentLiquidityUsd,
                triggered = false,
                headline = "${rule.symbol} alert paused",
                body = "Alert rule is disabled.",
            )
        }

        val withinCooldown = !ignoreCooldown &&
            rule.lastTriggeredEpochMs > 0L &&
            (nowEpochMs - rule.lastTriggeredEpochMs) < cooldownMs

        val conditionMet = when (rule.condition) {
            AlertCondition.PRICE_ABOVE -> currentPriceUsd >= rule.threshold && currentPriceUsd > 0.0
            AlertCondition.PRICE_BELOW -> currentPriceUsd <= rule.threshold && currentPriceUsd > 0.0
            AlertCondition.LIQUIDITY_BELOW -> currentLiquidityUsd <= rule.threshold && currentLiquidityUsd >= 0.0
        }

        val triggered = conditionMet && !withinCooldown
        val headline = when (rule.condition) {
            AlertCondition.PRICE_ABOVE -> "${rule.symbol} crossed above ${Formatters.formatUsdPrice(rule.threshold)}"
            AlertCondition.PRICE_BELOW -> "${rule.symbol} dropped below ${Formatters.formatUsdPrice(rule.threshold)}"
            AlertCondition.LIQUIDITY_BELOW -> "${rule.symbol} liquidity fell under ${Formatters.formatCompactUsd(rule.threshold)}"
        }
        val body = "Live CoinGecko price ${Formatters.formatUsdPrice(currentPriceUsd)} · Liquidity ${Formatters.formatCompactUsd(currentLiquidityUsd)}. Tap to inspect & sign."

        return AlertEvaluation(
            rule = rule,
            currentPriceUsd = currentPriceUsd,
            currentLiquidityUsd = currentLiquidityUsd,
            triggered = triggered,
            headline = headline,
            body = body,
        )
    }
}
