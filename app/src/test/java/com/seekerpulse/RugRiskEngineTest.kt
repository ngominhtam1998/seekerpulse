package com.seekerpulse

import com.seekerpulse.core.RugRiskEngine
import com.seekerpulse.core.RugRiskLevel
import com.seekerpulse.core.TokenRpcAudit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RugRiskEngineTest {

    private val fixedNowMs = Instant.parse("2026-12-06T12:00:00Z").toEpochMilli()

    @Test
    fun seasonedDeepLiquidityRevokedAuthoritiesScoresSafe() {
        val report = RugRiskEngine.evaluate(
            liquidityUsd = 1_250_000.0,
            volume24hUsd = 650_000.0,
            change24hPct = 4.2,
            buys24h = 1200,
            sells24h = 1100,
            poolCreatedAtIso = "2026-05-01T00:00:00Z",
            rpcAudit = TokenRpcAudit(
                mintAuthorityActive = false,
                freezeAuthorityActive = false,
                supplyUi = 1_000_000_000.0,
                decimals = 6,
                isToken2022 = false,
                rpcSource = "Solana Mainnet RPC",
            ),
            nowEpochMs = fixedNowMs,
        )
        assertEquals(RugRiskLevel.SAFE, report.level)
        assertTrue("Expected score >= 90, got ${report.score}", report.score >= 90)
        assertTrue(report.score <= 100)
    }

    @Test
    fun thinNewWashChurnPoolScoresHighRisk() {
        val report = RugRiskEngine.evaluate(
            liquidityUsd = 2_400.0,
            volume24hUsd = 95_000.0, // >25x wash ratio
            change24hPct = -62.0,
            buys24h = 40,
            sells24h = 180, // heavy dump
            poolCreatedAtIso = "2026-12-06T09:00:00Z", // 3h old
            rpcAudit = null,
            nowEpochMs = fixedNowMs,
        )
        assertEquals(RugRiskLevel.HIGH_RISK, report.level)
        assertTrue("Expected score <= 25, got ${report.score}", report.score <= 25)
        assertTrue(report.score >= 0)
    }

    @Test
    fun detectsHoneypotBuyOnlyImbalance() {
        val report = RugRiskEngine.evaluate(
            liquidityUsd = 80_000.0,
            volume24hUsd = 120_000.0,
            change24hPct = 18.0,
            buys24h = 195,
            sells24h = 5, // 97.5% buys
            poolCreatedAtIso = "2026-12-04T00:00:00Z",
            rpcAudit = null,
            nowEpochMs = fixedNowMs,
        )
        assertTrue(report.signals.any { it.label.contains("Honeypot", ignoreCase = true) && it.isWarning })
        assertEquals(RugRiskLevel.CAUTION, report.level)
    }

    @Test
    fun penalizesActiveMintAndFreezeAuthorities() {
        val revoked = RugRiskEngine.evaluate(
            liquidityUsd = 150_000.0,
            volume24hUsd = 90_000.0,
            change24hPct = 1.0,
            buys24h = 200,
            sells24h = 180,
            poolCreatedAtIso = "2026-10-01T00:00:00Z",
            rpcAudit = TokenRpcAudit(false, false, 1e9, 6, false, "RPC"),
            nowEpochMs = fixedNowMs,
        )
        val active = RugRiskEngine.evaluate(
            liquidityUsd = 150_000.0,
            volume24hUsd = 90_000.0,
            change24hPct = 1.0,
            buys24h = 200,
            sells24h = 180,
            poolCreatedAtIso = "2026-10-01T00:00:00Z",
            rpcAudit = TokenRpcAudit(true, true, 1e9, 6, false, "RPC"),
            nowEpochMs = fixedNowMs,
        )
        assertTrue(active.score <= revoked.score - 40)
        assertTrue(active.signals.any { it.label.contains("Mint Authority ACTIVE") })
        assertTrue(active.signals.any { it.label.contains("Freeze Authority ACTIVE") })
    }

    @Test
    fun scoreAlwaysClampedWithinZeroToHundred() {
        val worst = RugRiskEngine.evaluate(
            liquidityUsd = 500.0,
            volume24hUsd = 100_000.0,
            change24hPct = -95.0,
            buys24h = 100,
            sells24h = 1,
            poolCreatedAtIso = "2026-12-06T11:30:00Z",
            rpcAudit = TokenRpcAudit(true, true, 1e9, 6, true, "RPC"),
            nowEpochMs = fixedNowMs,
        )
        assertEquals(0, worst.score)
        assertEquals(RugRiskLevel.HIGH_RISK, worst.level)
    }
}
