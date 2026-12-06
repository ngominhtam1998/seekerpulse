package com.seekerpulse.alerts

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.seekerpulse.core.AlertEvaluator
import com.seekerpulse.core.Formatters
import com.seekerpulse.core.WidgetTokenSnapshot
import com.seekerpulse.data.AppPrefsStore
import com.seekerpulse.data.CoinGeckoRepository
import com.seekerpulse.widget.SeekerPulseWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

class PriceAlertWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = AppPrefsStore(applicationContext)
        val repo = CoinGeckoRepository()
        val proxyUrl = prefs.getProxyBaseUrl()
        val ignoreCooldown = inputData.getBoolean(KEY_IGNORE_COOLDOWN, false)
        val alerts = prefs.loadAlerts()
        val nowMs = System.currentTimeMillis()
        val timeText = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(nowMs))

        var triggeredCount = 0
        var evaluatedCount = 0
        val updatedAlerts = alerts.toMutableList()

        // Group enabled alerts by mint to avoid duplicate CoinGecko calls
        val enabledMints = alerts.filter { it.enabled }.map { it.mint }.distinct()
        for (mint in enabledMints) {
            val brief = runCatching {
                repo.fetchTokenBrief(mint = mint, rpcAudit = null, proxyBaseUrl = proxyUrl)
            }.getOrNull() ?: continue

            for (idx in updatedAlerts.indices) {
                val rule = updatedAlerts[idx]
                if (!rule.enabled || rule.mint != mint) continue
                evaluatedCount++
                val eval = AlertEvaluator.evaluate(
                    rule = rule,
                    currentPriceUsd = brief.priceUsd,
                    currentLiquidityUsd = brief.totalReserveUsd,
                    nowEpochMs = nowMs,
                    ignoreCooldown = ignoreCooldown,
                )
                if (eval.triggered) {
                    triggeredCount++
                    AlertNotificationHelper.showTokenAlertNotification(
                        context = applicationContext,
                        notificationId = rule.id.hashCode(),
                        mint = rule.mint,
                        title = eval.headline,
                        body = eval.body,
                    )
                    updatedAlerts[idx] = rule.copy(lastTriggeredEpochMs = nowMs)
                }
            }
        }

        prefs.saveAlerts(updatedAlerts)

        // Also refresh the Home-Screen Widget snapshot with live CoinGecko trending data
        runCatching {
            val pools = repo.fetchTrendingPools(proxyBaseUrl = proxyUrl, forceRefresh = true)
            if (pools.isNotEmpty()) {
                val existing = prefs.loadWidgetSnapshot()
                val top3 = pools.take(3).map { pool ->
                    WidgetTokenSnapshot(
                        symbol = pool.baseSymbol,
                        mint = pool.baseMint,
                        priceText = Formatters.formatUsdPrice(pool.priceUsd),
                        changeText = Formatters.formatPercent(pool.change24hPct),
                        isPositive = pool.change24hPct >= 0.0,
                        riskLabel = pool.riskReport.level.label,
                    )
                }
                prefs.saveWidgetSnapshot(
                    existing.copy(
                        tokens = top3,
                        updatedAtText = "Synced $timeText",
                    ),
                )
                SeekerPulseWidgetProvider.refreshAll(applicationContext)
            }
        }

        val summary = when {
            enabledMints.isEmpty() -> "Checked at $timeText · No active alerts configured (widget refreshed)"
            triggeredCount > 0 -> "Checked $evaluatedCount rule(s) at $timeText · Fired $triggeredCount system alert(s)!"
            else -> "Checked $evaluatedCount rule(s) at $timeText · All within thresholds"
        }
        prefs.saveLastAlertCheckSummary(summary)
        return Result.success()
    }

    companion object {
        private const val PERIODIC_WORK_NAME = "seekerpulse_periodic_alerts"
        private const val KEY_IGNORE_COOLDOWN = "ignore_cooldown"

        fun schedulePeriodic(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<PriceAlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
                PERIODIC_WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun runImmediateCheck(context: Context) {
            val data = Data.Builder()
                .putBoolean(KEY_IGNORE_COOLDOWN, true)
                .build()
            val request = OneTimeWorkRequestBuilder<PriceAlertWorker>()
                .setInputData(data)
                .build()
            WorkManager.getInstance(context.applicationContext).enqueue(request)
        }
    }
}
