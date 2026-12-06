package com.seekerpulse.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seekerpulse.core.RugRiskLevel
import com.seekerpulse.ui.theme.ObsidianBorder
import com.seekerpulse.ui.theme.ObsidianCard
import com.seekerpulse.ui.theme.ObsidianSurface
import com.seekerpulse.ui.theme.RiskCaution
import com.seekerpulse.ui.theme.RiskCautionBg
import com.seekerpulse.ui.theme.RiskHigh
import com.seekerpulse.ui.theme.RiskHighBg
import com.seekerpulse.ui.theme.RiskSafe
import com.seekerpulse.ui.theme.RiskSafeBg
import com.seekerpulse.ui.theme.SolanaEmerald
import com.seekerpulse.ui.theme.TextMuted
import com.seekerpulse.ui.theme.TextPrimary
import com.seekerpulse.ui.theme.TextSecondary

@Composable
fun RiskBadge(
    level: RugRiskLevel,
    score: Int,
    modifier: Modifier = Modifier,
) {
    val (fg, bg) = when (level) {
        RugRiskLevel.SAFE -> RiskSafe to RiskSafeBg
        RugRiskLevel.CAUTION -> RiskCaution to RiskCautionBg
        RugRiskLevel.HIGH_RISK -> RiskHigh to RiskHighBg
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
    ) {
        Text(
            text = "${level.label} · $score",
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun MetricColumn(
    label: String,
    value: String,
    valueColor: Color = TextPrimary,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = valueColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun CoinGeckoAttributionFooter(
    proxyBaseUrl: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ObsidianSurface,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SolanaEmerald),
                )
                Column {
                    Text(
                        text = "Data powered by CoinGecko API",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary,
                    )
                    Text(
                        text = if (proxyBaseUrl.isBlank()) {
                            "Public CoinGecko / GeckoTerminal feed · Zero API keys in APK"
                        } else {
                            "Custom Proxy: $proxyBaseUrl"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun ProxySettingsDialog(
    currentProxyUrl: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit,
) {
    var draft by remember(currentProxyUrl) { mutableStateOf(currentProxyUrl) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianCard,
        title = {
            Text(
                text = "CoinGecko Proxy Settings",
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "SeekerPulse never embeds API keys in the APK. Leave blank to use public CoinGecko / GeckoTerminal endpoints, or point to your deployed Cloudflare Worker proxy from proxy/worker.js.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("Optional Proxy Base URL") },
                    placeholder = { Text("https://seekerpulse-proxy.yourname.workers.dev") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(draft.trim()) }) {
                Text("Save", color = SolanaEmerald, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                if (draft.isNotBlank()) {
                    TextButton(onClick = { onSave("") }) {
                        Text("Reset Public", color = TextSecondary)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        },
    )
}
