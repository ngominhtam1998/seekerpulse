package com.seekerpulse.data

import android.content.Context
import android.content.SharedPreferences
import com.seekerpulse.core.AlertCondition
import com.seekerpulse.core.PriceAlertRule
import com.seekerpulse.core.WidgetSnapshot
import com.seekerpulse.core.WidgetTokenSnapshot
import org.json.JSONArray
import org.json.JSONObject

class AppPrefsStore(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getProxyBaseUrl(): String =
        prefs.getString(KEY_PROXY_URL, "").orEmpty().trim().trimEnd('/')

    fun setProxyBaseUrl(url: String) {
        prefs.edit().putString(KEY_PROXY_URL, url.trim().trimEnd('/')).apply()
    }

    fun loadAlerts(): List<PriceAlertRule> {
        val raw = prefs.getString(KEY_ALERTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = mutableListOf<PriceAlertRule>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val condition = runCatching {
                    AlertCondition.valueOf(obj.optString("condition", AlertCondition.PRICE_ABOVE.name))
                }.getOrDefault(AlertCondition.PRICE_ABOVE)
                list.add(
                    PriceAlertRule(
                        id = obj.optString("id"),
                        mint = obj.optString("mint"),
                        symbol = obj.optString("symbol"),
                        condition = condition,
                        threshold = obj.optDouble("threshold", 0.0),
                        enabled = obj.optBoolean("enabled", true),
                        lastTriggeredEpochMs = obj.optLong("lastTriggeredEpochMs", 0L),
                    ),
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveAlerts(alerts: List<PriceAlertRule>) {
        val arr = JSONArray()
        for (rule in alerts) {
            arr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("mint", rule.mint)
                    put("symbol", rule.symbol)
                    put("condition", rule.condition.name)
                    put("threshold", rule.threshold)
                    put("enabled", rule.enabled)
                    put("lastTriggeredEpochMs", rule.lastTriggeredEpochMs)
                },
            )
        }
        prefs.edit().putString(KEY_ALERTS, arr.toString()).apply()
    }

    fun loadLastAlertCheckSummary(): String =
        prefs.getString(KEY_LAST_ALERT_SUMMARY, "Background monitor active (every 15m via WorkManager)").orEmpty()

    fun saveLastAlertCheckSummary(summary: String) {
        prefs.edit().putString(KEY_LAST_ALERT_SUMMARY, summary).apply()
    }

    fun saveWidgetSnapshot(snapshot: WidgetSnapshot) {
        val tokensArr = JSONArray()
        for (token in snapshot.tokens.take(3)) {
            tokensArr.put(
                JSONObject().apply {
                    put("symbol", token.symbol)
                    put("mint", token.mint)
                    put("priceText", token.priceText)
                    put("changeText", token.changeText)
                    put("isPositive", token.isPositive)
                    put("riskLabel", token.riskLabel)
                },
            )
        }
        val root = JSONObject().apply {
            put("walletLabel", snapshot.walletLabel)
            put("updatedAtText", snapshot.updatedAtText)
            put("tokens", tokensArr)
        }
        prefs.edit().putString(KEY_WIDGET_SNAPSHOT, root.toString()).apply()
    }

    fun loadWidgetSnapshot(): WidgetSnapshot {
        val raw = prefs.getString(KEY_WIDGET_SNAPSHOT, null)
            ?: return defaultWidgetSnapshot()
        return try {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("tokens") ?: JSONArray()
            val tokens = mutableListOf<WidgetTokenSnapshot>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                tokens.add(
                    WidgetTokenSnapshot(
                        symbol = obj.optString("symbol", "TOKEN"),
                        mint = obj.optString("mint", ""),
                        priceText = obj.optString("priceText", "—"),
                        changeText = obj.optString("changeText", "—"),
                        isPositive = obj.optBoolean("isPositive", true),
                        riskLabel = obj.optString("riskLabel", "SAFE"),
                    ),
                )
            }
            WidgetSnapshot(
                walletLabel = root.optString("walletLabel", "Connect Wallet"),
                tokens = if (tokens.isEmpty()) defaultWidgetSnapshot().tokens else tokens,
                updatedAtText = root.optString("updatedAtText", "Tap to sync"),
            )
        } catch (_: Exception) {
            defaultWidgetSnapshot()
        }
    }

    private fun defaultWidgetSnapshot(): WidgetSnapshot = WidgetSnapshot(
        walletLabel = "Connect Wallet",
        tokens = listOf(
            WidgetTokenSnapshot("BONK", "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263", "—", "Live", true, "SAFE"),
            WidgetTokenSnapshot("JUP", "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN", "—", "Live", true, "SAFE"),
            WidgetTokenSnapshot("WIF", "EKpQGSJtjMFqKZ9KQanSqYXRcF8fBopzLHYxdM65zcjm", "—", "Live", true, "SAFE"),
        ),
        updatedAtText = "Open app to sync",
    )

    companion object {
        private const val PREFS_NAME = "seekerpulse_prefs"
        private const val KEY_PROXY_URL = "proxy_base_url"
        private const val KEY_ALERTS = "price_alerts_v1"
        private const val KEY_LAST_ALERT_SUMMARY = "last_alert_summary"
        private const val KEY_WIDGET_SNAPSHOT = "widget_snapshot_v1"
    }
}
