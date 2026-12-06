package com.seekerpulse.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.seekerpulse.SeekerPulseUiState
import com.seekerpulse.alerts.AlertNotificationHelper
import com.seekerpulse.core.AlertCondition
import com.seekerpulse.core.Formatters
import com.seekerpulse.core.PriceAlertRule
import com.seekerpulse.core.SampleTokens
import com.seekerpulse.ui.components.CoinGeckoAttributionFooter
import com.seekerpulse.ui.components.SeekerIcons
import com.seekerpulse.ui.theme.ObsidianBorder
import com.seekerpulse.ui.theme.ObsidianCard
import com.seekerpulse.ui.theme.ObsidianSurface
import com.seekerpulse.ui.theme.RiskCaution
import com.seekerpulse.ui.theme.RiskHigh
import com.seekerpulse.ui.theme.SolanaEmerald
import com.seekerpulse.ui.theme.SolanaViolet
import com.seekerpulse.ui.theme.SolanaVioletDim
import com.seekerpulse.ui.theme.TextMuted
import com.seekerpulse.ui.theme.TextPrimary
import com.seekerpulse.ui.theme.TextSecondary

@Composable
fun AlertsScreen(
    state: SeekerPulseUiState,
    onUpdateDraft: (mint: String, symbol: String, condition: AlertCondition, threshold: String) -> Unit,
    onSaveAlert: () -> Unit,
    onToggleAlert: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onRunCheckNow: () -> Unit,
    onAddInstantTestAlertAndRun: () -> Unit,
    onInspectMint: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var notifGranted by remember {
        mutableStateOf(AlertNotificationHelper.hasNotificationPermission(context))
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifGranted = granted
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Background Token Alerts",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
        )
        Text(
            text = "Native Android WorkManager polls CoinGecko prices & pool liquidity in the background and fires system push notifications with 1-tap deep links.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )

        // WorkManager + Notification Permission Status Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, SolanaEmerald.copy(alpha = 0.35f)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Android WorkManager Engine",
                        style = MaterialTheme.typography.titleMedium,
                        color = SolanaEmerald,
                    )
                    Text(
                        text = if (notifGranted) "Push Ready" else "Permission Needed",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (notifGranted) SolanaEmerald else RiskCaution,
                    )
                }
                Text(
                    text = state.lastAlertCheckSummary,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                )

                if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    OutlinedButton(
                        onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, RiskCaution),
                    ) {
                        Text("Enable Android System Notifications", color = RiskCaution)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onRunCheckNow,
                        enabled = !state.isRunningAlertCheck,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolanaEmerald,
                            contentColor = ObsidianSurface,
                        ),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        if (state.isRunningAlertCheck) {
                            CircularProgressIndicator(
                                color = ObsidianSurface,
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                            )
                            Spacer(Modifier.width(8.dp))
                        }
                        Text("Run Alert Check Now", fontWeight = FontWeight.Bold)
                    }
                }
                OutlinedButton(
                    onClick = {
                        if (!notifGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                        onAddInstantTestAlertAndRun()
                    },
                    enabled = !state.isRunningAlertCheck,
                    modifier = Modifier.fillMaxWidth(),
                    border = BorderStroke(1.dp, SolanaViolet),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("1-Tap Live Test Alert (BONK > $0.00000001)", color = TextPrimary)
                }
            }
        }

        // Create New Alert Form
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, ObsidianBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Create Persistent Alert",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (preset in SampleTokens.presets) {
                        AssistChip(
                            onClick = {
                                onUpdateDraft(
                                    preset.mint,
                                    preset.symbol,
                                    state.draftAlertCondition,
                                    state.draftAlertThreshold,
                                )
                            },
                            label = { Text(preset.symbol) },
                            colors = AssistChipDefaults.assistChipColors(
                                containerColor = ObsidianSurface,
                                labelColor = SolanaEmerald,
                            ),
                            border = BorderStroke(1.dp, ObsidianBorder),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = state.draftAlertSymbol,
                        onValueChange = {
                            onUpdateDraft(state.draftAlertMint, it, state.draftAlertCondition, state.draftAlertThreshold)
                        },
                        label = { Text("Symbol") },
                        singleLine = true,
                        modifier = Modifier.weight(0.9f),
                    )
                    OutlinedTextField(
                        value = state.draftAlertThreshold,
                        onValueChange = {
                            onUpdateDraft(state.draftAlertMint, state.draftAlertSymbol, state.draftAlertCondition, it)
                        },
                        label = { Text("Threshold (USD)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1.3f),
                    )
                }

                OutlinedTextField(
                    value = state.draftAlertMint,
                    onValueChange = {
                        onUpdateDraft(it, state.draftAlertSymbol, state.draftAlertCondition, state.draftAlertThreshold)
                    },
                    label = { Text("Solana Token Mint Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (cond in AlertCondition.entries) {
                        FilterChip(
                            selected = state.draftAlertCondition == cond,
                            onClick = {
                                onUpdateDraft(state.draftAlertMint, state.draftAlertSymbol, cond, state.draftAlertThreshold)
                            },
                            label = { Text(cond.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SolanaVioletDim,
                                selectedLabelColor = TextPrimary,
                                containerColor = ObsidianSurface,
                                labelColor = TextSecondary,
                            ),
                        )
                    }
                }

                Button(
                    onClick = onSaveAlert,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolanaViolet,
                        contentColor = TextPrimary,
                    ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Save Background Alert", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Alerts List
        Text(
            text = "Saved Alerts (${state.alerts.size})",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
        )

        if (state.alerts.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, ObsidianBorder),
            ) {
                Text(
                    text = "No alerts saved yet. Add one above or tap '1-Tap Live Test Alert' to verify live WorkManager notifications.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(14.dp),
                )
            }
        } else {
            for (rule in state.alerts) {
                AlertRuleRow(
                    rule = rule,
                    onToggle = { onToggleAlert(rule.id) },
                    onDelete = { onDeleteAlert(rule.id) },
                    onInspect = { onInspectMint(rule.mint) },
                )
            }
        }

        CoinGeckoAttributionFooter(proxyBaseUrl = state.proxyBaseUrl)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun AlertRuleRow(
    rule: PriceAlertRule,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onInspect: () -> Unit,
) {
    val thresholdText = when (rule.condition) {
        AlertCondition.LIQUIDITY_BELOW -> Formatters.formatCompactUsd(rule.threshold)
        else -> Formatters.formatUsdPrice(rule.threshold)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect),
        shape = RoundedCornerShape(14.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, if (rule.enabled) ObsidianBorder else ObsidianBorder.copy(alpha = 0.4f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${rule.symbol} · ${rule.condition.label}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )
                Text(
                    text = "Target: $thresholdText · ${Formatters.shortenAddress(rule.mint)}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace,
                    color = SolanaEmerald,
                )
                if (rule.lastTriggeredEpochMs > 0L) {
                    Text(
                        text = "Last fired: triggered on live CoinGecko data",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                }
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = ObsidianSurface,
                    checkedTrackColor = SolanaEmerald,
                ),
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = SeekerIcons.Delete,
                    contentDescription = "Delete alert",
                    tint = RiskHigh,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
