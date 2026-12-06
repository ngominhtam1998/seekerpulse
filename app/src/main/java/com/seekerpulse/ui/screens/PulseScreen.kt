package com.seekerpulse.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seekerpulse.SeekerPulseUiState
import com.seekerpulse.core.Formatters
import com.seekerpulse.core.RugRiskLevel
import com.seekerpulse.core.TrendingPool
import com.seekerpulse.ui.components.CoinGeckoAttributionFooter
import com.seekerpulse.ui.components.MetricColumn
import com.seekerpulse.ui.components.RiskBadge
import com.seekerpulse.ui.components.SeekerIcons
import com.seekerpulse.ui.theme.ObsidianBorder
import com.seekerpulse.ui.theme.ObsidianCard
import com.seekerpulse.ui.theme.ObsidianCardElevated
import com.seekerpulse.ui.theme.ObsidianSurface
import com.seekerpulse.ui.theme.RiskHigh
import com.seekerpulse.ui.theme.SolanaEmerald
import com.seekerpulse.ui.theme.SolanaEmeraldDim
import com.seekerpulse.ui.theme.SolanaViolet
import com.seekerpulse.ui.theme.SolanaVioletDim
import com.seekerpulse.ui.theme.TextMuted
import com.seekerpulse.ui.theme.TextPrimary
import com.seekerpulse.ui.theme.TextSecondary

@Composable
fun PulseScreen(
    state: SeekerPulseUiState,
    onRefresh: () -> Unit,
    onFilterChange: (RugRiskLevel?) -> Unit,
    onPinWidget: () -> Unit,
    onInspectPool: (TrendingPool) -> Unit,
    onCreateAlertFromPool: (TrendingPool) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Hero Home-Screen Widget Pin Banner
        item(key = "widget_banner") {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, SolanaEmerald.copy(alpha = 0.35f)),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SolanaEmeraldDim,
                        modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = SeekerIcons.PinWidget,
                                contentDescription = null,
                                tint = SolanaEmerald,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Home-Screen Radar Widget",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        Text(
                            text = "Pin live top 3 Solana long-tail pools & wallet SOL balance directly onto your Android launcher.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    Button(
                        onClick = onPinWidget,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolanaEmerald,
                            contentColor = ObsidianSurface,
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Pin", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Section Header + Refresh + Filter Chips
        item(key = "header_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "Solana Long-Tail Radar",
                            style = MaterialTheme.typography.headlineSmall,
                            color = TextPrimary,
                        )
                        Text(
                            text = "${state.filteredPools.size} live DEX pools with deterministic rug-risk scores",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !state.isLoadingPulse,
                        border = BorderStroke(1.dp, ObsidianBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = SeekerIcons.Refresh,
                            contentDescription = "Refresh",
                            tint = SolanaEmerald,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Sync", color = TextPrimary)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RiskFilterChip("All", selected = state.riskFilter == null) { onFilterChange(null) }
                    RiskFilterChip("Safe (75+)", selected = state.riskFilter == RugRiskLevel.SAFE) {
                        onFilterChange(RugRiskLevel.SAFE)
                    }
                    RiskFilterChip("Caution", selected = state.riskFilter == RugRiskLevel.CAUTION) {
                        onFilterChange(RugRiskLevel.CAUTION)
                    }
                    RiskFilterChip("High Risk", selected = state.riskFilter == RugRiskLevel.HIGH_RISK) {
                        onFilterChange(RugRiskLevel.HIGH_RISK)
                    }
                }
            }
        }

        if (state.isLoadingPulse && state.trendingPools.isEmpty()) {
            item(key = "loading") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        CircularProgressIndicator(color = SolanaEmerald)
                        Text(
                            text = "Fetching live Solana pools from CoinGecko API…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                    }
                }
            }
        }

        if (state.pulseError != null) {
            item(key = "error") {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, RiskHigh.copy(alpha = 0.5f)),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Feed Sync Issue",
                            style = MaterialTheme.typography.titleMedium,
                            color = RiskHigh,
                        )
                        Text(
                            text = state.pulseError,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                        OutlinedButton(onClick = onRefresh) {
                            Text("Retry CoinGecko Sync")
                        }
                    }
                }
            }
        }

        items(state.filteredPools, key = { it.poolAddress }) { pool ->
            TrendingPoolCard(
                pool = pool,
                onInspect = { onInspectPool(pool) },
                onCreateAlert = { onCreateAlertFromPool(pool) },
            )
        }

        item(key = "attribution_footer") {
            Spacer(Modifier.height(4.dp))
            CoinGeckoAttributionFooter(proxyBaseUrl = state.proxyBaseUrl)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun RiskFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = SolanaVioletDim,
            selectedLabelColor = TextPrimary,
            containerColor = ObsidianCard,
            labelColor = TextSecondary,
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            borderColor = ObsidianBorder,
            selectedBorderColor = SolanaViolet,
        ),
    )
}

@Composable
private fun TrendingPoolCard(
    pool: TrendingPool,
    onInspect: () -> Unit,
    onCreateAlert: () -> Unit,
) {
    val isUp = pool.change24hPct >= 0.0
    val changeColor = if (isUp) SolanaEmerald else RiskHigh
    val totalTx = pool.buys24h + pool.sells24h
    val buyShare = if (totalTx > 0) "${(pool.buys24h * 100 / totalTx)}% B" else "—"

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onInspect),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Top Row: Symbol + DEX + Risk Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = pool.baseSymbol,
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ObsidianCardElevated,
                        ) {
                            Text(
                                text = pool.dexId.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = "${pool.pairName} · ${Formatters.shortenAddress(pool.baseMint)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(8.dp))
                RiskBadge(level = pool.riskReport.level, score = pool.riskReport.score)
            }

            // Price Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = Formatters.formatUsdPrice(pool.priceUsd),
                    style = MaterialTheme.typography.headlineSmall,
                    fontFamily = FontFamily.Monospace,
                    color = TextPrimary,
                )
                Text(
                    text = "24h ${Formatters.formatPercent(pool.change24hPct)}",
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = FontFamily.Monospace,
                    color = changeColor,
                )
            }

            // 3-Column Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MetricColumn(
                    label = "LIQUIDITY",
                    value = Formatters.formatCompactUsd(pool.liquidityUsd),
                    modifier = Modifier.weight(1f),
                )
                MetricColumn(
                    label = "24H VOL",
                    value = Formatters.formatCompactUsd(pool.volume24hUsd),
                    modifier = Modifier.weight(1f),
                )
                MetricColumn(
                    label = "TX FLOW",
                    value = "$buyShare (${pool.buys24h}/${pool.sells24h})",
                    modifier = Modifier.weight(1.2f),
                )
            }

            // Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onInspect,
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolanaVioletDim,
                        contentColor = TextPrimary,
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    Icon(SeekerIcons.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pre-Buy Audit", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onCreateAlert,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    Icon(SeekerIcons.Alerts, contentDescription = null, tint = SolanaEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Set Alert", color = TextPrimary, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
