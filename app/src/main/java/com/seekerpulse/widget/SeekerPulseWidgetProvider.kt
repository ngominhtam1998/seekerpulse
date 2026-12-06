package com.seekerpulse.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.seekerpulse.MainActivity
import com.seekerpulse.R
import com.seekerpulse.alerts.AlertNotificationHelper
import com.seekerpulse.data.AppPrefsStore

/**
 * Native Android Home-Screen AppWidget showing connected wallet SOL balance and
 * top 3 live Solana long-tail tokens sourced from CoinGecko / GeckoTerminal.
 */
class SeekerPulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (widgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, widgetId)
        }
    }

    companion object {
        private val COLOR_POSITIVE = Color.parseColor("#14F195")
        private val COLOR_NEGATIVE = Color.parseColor("#FF5C6C")

        fun refreshAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, SeekerPulseWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return
            for (id in ids) {
                updateWidget(context, manager, id)
            }
        }

        fun requestPin(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, SeekerPulseWidgetProvider::class.java)
            return manager.requestPinAppWidget(provider, null, null)
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
        ) {
            val snapshot = AppPrefsStore(context).loadWidgetSnapshot()
            val views = RemoteViews(context.packageName, R.layout.widget_seeker_pulse)

            views.setTextViewText(R.id.widget_wallet_balance, snapshot.walletLabel)
            views.setTextViewText(
                R.id.widget_footer,
                "CoinGecko API · ${snapshot.updatedAtText}",
            )

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val rootPending = PendingIntent.getActivity(
                context,
                100,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, rootPending)

            val rowSlots = listOf(
                Triple(R.id.widget_token_1_name, R.id.widget_token_1_price, R.id.widget_token_1_change) to R.id.widget_row_1,
                Triple(R.id.widget_token_2_name, R.id.widget_token_2_price, R.id.widget_token_2_change) to R.id.widget_row_2,
                Triple(R.id.widget_token_3_name, R.id.widget_token_3_price, R.id.widget_token_3_change) to R.id.widget_row_3,
            )

            rowSlots.forEachIndexed { index, (ids, rowContainerId) ->
                val token = snapshot.tokens.getOrNull(index)
                if (token != null) {
                    views.setTextViewText(ids.first, "${token.symbol} · ${token.riskLabel}")
                    views.setTextViewText(ids.second, token.priceText)
                    views.setTextViewText(ids.third, token.changeText)
                    views.setTextColor(ids.third, if (token.isPositive) COLOR_POSITIVE else COLOR_NEGATIVE)

                    if (token.mint.isNotBlank()) {
                        val tokenIntent = Intent(context, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(AlertNotificationHelper.EXTRA_OPEN_MINT, token.mint)
                        }
                        val tokenPending = PendingIntent.getActivity(
                            context,
                            200 + index,
                            tokenIntent,
                            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                        )
                        views.setOnClickPendingIntent(rowContainerId, tokenPending)
                    }
                }
            }

            manager.updateAppWidget(widgetId, views)
        }
    }
}
