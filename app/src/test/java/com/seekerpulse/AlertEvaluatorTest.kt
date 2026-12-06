package com.seekerpulse

import com.seekerpulse.core.AlertCondition
import com.seekerpulse.core.AlertEvaluator
import com.seekerpulse.core.PriceAlertRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertEvaluatorTest {

    private val baseRule = PriceAlertRule(
        id = "rule-1",
        mint = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263",
        symbol = "BONK",
        condition = AlertCondition.PRICE_ABOVE,
        threshold = 0.00002,
        enabled = true,
        lastTriggeredEpochMs = 0L,
    )

    @Test
    fun triggersPriceAboveWhenCrossed() {
        val hit = AlertEvaluator.evaluate(baseRule, currentPriceUsd = 0.000025, currentLiquidityUsd = 500_000.0, nowEpochMs = 1_000_000L)
        assertTrue(hit.triggered)
        assertTrue(hit.headline.contains("BONK"))

        val miss = AlertEvaluator.evaluate(baseRule, currentPriceUsd = 0.000015, currentLiquidityUsd = 500_000.0, nowEpochMs = 1_000_000L)
        assertFalse(miss.triggered)
    }

    @Test
    fun triggersPriceBelowWhenDropped() {
        val rule = baseRule.copy(condition = AlertCondition.PRICE_BELOW, threshold = 0.00001)
        assertTrue(AlertEvaluator.evaluate(rule, 0.000009, 500_000.0, nowEpochMs = 1_000_000L).triggered)
        assertFalse(AlertEvaluator.evaluate(rule, 0.000012, 500_000.0, nowEpochMs = 1_000_000L).triggered)
    }

    @Test
    fun triggersLiquidityDropBelowThreshold() {
        val rule = baseRule.copy(condition = AlertCondition.LIQUIDITY_BELOW, threshold = 50_000.0)
        val hit = AlertEvaluator.evaluate(rule, currentPriceUsd = 0.00001, currentLiquidityUsd = 32_000.0, nowEpochMs = 1_000_000L)
        assertTrue(hit.triggered)
        assertTrue(hit.headline.contains("liquidity", ignoreCase = true))
    }

    @Test
    fun suppressesDuplicateTriggerWithinCooldownUnlessIgnored() {
        val recentRule = baseRule.copy(lastTriggeredEpochMs = 1_000_000L)
        val suppressed = AlertEvaluator.evaluate(
            rule = recentRule,
            currentPriceUsd = 0.00003,
            currentLiquidityUsd = 500_000.0,
            nowEpochMs = 1_000_000L + 60_000L, // 1 min later < 15 min cooldown
            ignoreCooldown = false,
        )
        assertFalse(suppressed.triggered)

        val forced = AlertEvaluator.evaluate(
            rule = recentRule,
            currentPriceUsd = 0.00003,
            currentLiquidityUsd = 500_000.0,
            nowEpochMs = 1_000_000L + 60_000L,
            ignoreCooldown = true,
        )
        assertTrue(forced.triggered)

        val afterCooldown = AlertEvaluator.evaluate(
            rule = recentRule,
            currentPriceUsd = 0.00003,
            currentLiquidityUsd = 500_000.0,
            nowEpochMs = 1_000_000L + AlertEvaluator.DEFAULT_COOLDOWN_MS + 1L,
            ignoreCooldown = false,
        )
        assertTrue(afterCooldown.triggered)
    }

    @Test
    fun disabledRuleNeverTriggers() {
        val paused = baseRule.copy(enabled = false)
        assertFalse(AlertEvaluator.evaluate(paused, 1.0, 0.0, ignoreCooldown = true).triggered)
    }
}
