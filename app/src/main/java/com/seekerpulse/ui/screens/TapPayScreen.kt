package com.seekerpulse.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.seekerpulse.SeekerPulseUiState
import com.seekerpulse.core.FiatCurrency
import com.seekerpulse.core.Formatters
import com.seekerpulse.core.SettlementAsset
import com.seekerpulse.hardware.NfcHardwareState
import com.seekerpulse.hardware.QrTools
import com.seekerpulse.ui.components.CoinGeckoAttributionFooter
import com.seekerpulse.ui.components.MetricColumn
import com.seekerpulse.ui.components.SeekerIcons
import com.seekerpulse.ui.theme.ObsidianBorder
import com.seekerpulse.ui.theme.ObsidianCard
import com.seekerpulse.ui.theme.ObsidianCardElevated
import com.seekerpulse.ui.theme.ObsidianSurface
import com.seekerpulse.ui.theme.RiskCaution
import com.seekerpulse.ui.theme.RiskHigh
import com.seekerpulse.ui.theme.SolanaEmerald
import com.seekerpulse.ui.theme.SolanaEmeraldDim
import com.seekerpulse.ui.theme.SolanaViolet
import com.seekerpulse.ui.theme.SolanaVioletDim
import com.seekerpulse.ui.theme.TextMuted
import com.seekerpulse.ui.theme.TextPrimary
import com.seekerpulse.ui.theme.TextSecondary
import com.solanamobile.seekerconnect.WalletAvailability
import com.solanamobile.seekerconnect.compose.SeekerConnectButton
import java.util.Locale

@Composable
fun TapPayScreen(
    state: SeekerPulseUiState,
    onConnectWallet: () -> Unit,
    onDisconnectWallet: () -> Unit,
    onRefreshWallet: () -> Unit,
    onSignReceipt: () -> Unit,
    onSendDevnetTx: () -> Unit,
    onRefreshFiat: () -> Unit,
    onSelectFiat: (FiatCurrency) -> Unit,
    onSelectAsset: (SettlementAsset) -> Unit,
    onFiatAmountChange: (String) -> Unit,
    onMemoChange: (String) -> Unit,
    onToggleNfcWriteArm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val checkoutUri = state.buildCheckoutSolanaPayUri()
    val cryptoAmount = state.computedCheckoutCryptoAmount()
    val unitRate = state.fiatPrices[state.selectedAsset.coinGeckoId]?.prices?.get(state.selectedFiat)

    val qrImageBitmap = remember(checkoutUri) {
        checkoutUri?.let { QrTools.generateQrBitmap(it, 520)?.asImageBitmap() }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Tap & Pay · Seeker Wallet",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
        )

        // 1. Seeker Connect / MWA Wallet Command Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianCard,
            border = BorderStroke(
                1.dp,
                if (state.walletAddress != null) SolanaEmerald.copy(alpha = 0.55f) else ObsidianBorder,
            ),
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
                    Column {
                        Text(
                            text = "Solana Mobile Wallet",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                        val availText = when (state.walletAvailability) {
                            WalletAvailability.CERTIFIED -> "Seeker Certified Device Wallet"
                            WalletAvailability.OTHER -> "Mobile Wallet Adapter Ready"
                            WalletAvailability.NONE -> "No MWA Wallet Installed Yet"
                        }
                        Text(
                            text = "$availText · solana:devnet",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                        )
                    }
                    if (state.walletAddress != null) {
                        OutlinedButton(
                            onClick = onRefreshWallet,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                        ) {
                            Icon(SeekerIcons.Refresh, contentDescription = "Refresh wallet", tint = SolanaEmerald, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                if (state.walletAddress == null) {
                    SeekerConnectButton(
                        onClick = onConnectWallet,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !state.walletBusy,
                        darkTheme = true,
                    )
                    Text(
                        text = "Connect via Seeker Connect (MWA) to load live Devnet SOL balance, verify Seeker Genesis / SKR holdings, sign receipts, and broadcast Devnet transactions.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted,
                    )
                } else {
                    val profile = state.walletProfile
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianSurface,
                        border = BorderStroke(1.dp, ObsidianBorder),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = Formatters.shortenAddress(state.walletAddress, 8, 8),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    color = SolanaEmerald,
                                )
                                // Seeker Genesis Token / SKR badge
                                val genesisBadge = when {
                                    profile?.hasSeekerGenesisToken == true && profile.hasSkrToken -> "SGT + SKR HOLDER"
                                    profile?.hasSeekerGenesisToken == true -> "SEEKER GENESIS"
                                    profile?.hasSkrToken == true -> "SKR HOLDER"
                                    state.walletAvailability == WalletAvailability.CERTIFIED -> "SEEKER CERTIFIED"
                                    else -> "DEVNET MWA"
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = SolanaVioletDim,
                                    border = BorderStroke(1.dp, SolanaViolet),
                                ) {
                                    Text(
                                        text = genesisBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextPrimary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth()) {
                                MetricColumn(
                                    label = "DEVNET SOL",
                                    value = profile?.let { String.format(Locale.US, "%.4f SOL", it.solBalance) } ?: "Syncing…",
                                    valueColor = SolanaEmerald,
                                    modifier = Modifier.weight(1f),
                                )
                                MetricColumn(
                                    label = "SPL / T22 ACCOUNTS",
                                    value = profile?.splTokenCount?.toString() ?: "—",
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onSignReceipt,
                            enabled = !state.walletBusy,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolanaViolet,
                                contentColor = TextPrimary,
                            ),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Sign Receipt", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onSendDevnetTx,
                            enabled = !state.walletBusy,
                            modifier = Modifier.weight(1.2f),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SolanaEmerald,
                                contentColor = ObsidianSurface,
                            ),
                            shape = RoundedCornerShape(10.dp),
                        ) {
                            Text("Send 0.001 SOL Tx", fontWeight = FontWeight.Bold)
                        }
                    }

                    OutlinedButton(
                        onClick = onDisconnectWallet,
                        enabled = !state.walletBusy,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, ObsidianBorder),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text("Disconnect Wallet", color = TextSecondary)
                    }
                }

                if (!state.lastSignature.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = ObsidianCardElevated) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Last MWA Message Signature", style = MaterialTheme.typography.labelSmall, color = SolanaEmerald)
                            Text(
                                text = state.lastSignature,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                if (!state.lastTxSignature.isNullOrBlank()) {
                    Surface(shape = RoundedCornerShape(10.dp), color = SolanaEmeraldDim) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Last Devnet Transaction Signature", style = MaterialTheme.typography.labelSmall, color = SolanaEmerald)
                            Text(
                                text = state.lastTxSignature,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 2. Multi-Fiat Checkout + NFC NDEF Tap & Pay Card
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Multi-Fiat Solana Pay POS",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                    )
                    OutlinedButton(
                        onClick = onRefreshFiat,
                        enabled = !state.isLoadingFiat,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        border = BorderStroke(1.dp, ObsidianBorder),
                    ) {
                        Text("Rates", style = MaterialTheme.typography.labelSmall, color = SolanaEmerald)
                    }
                }

                // Hardware NFC Status Pill
                val nfcColor = when (state.nfcState) {
                    NfcHardwareState.READY -> SolanaEmerald
                    NfcHardwareState.DISABLED -> RiskCaution
                    NfcHardwareState.UNAVAILABLE -> TextSecondary
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, nfcColor.copy(alpha = 0.45f)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = state.nfcState.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = nfcColor,
                            modifier = Modifier.weight(1f),
                        )
                        if (state.nfcState == NfcHardwareState.READY) {
                            Button(
                                onClick = onToggleNfcWriteArm,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (state.nfcWriteArmed) RiskCaution else SolanaViolet,
                                    contentColor = if (state.nfcWriteArmed) ObsidianSurface else TextPrimary,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = if (state.nfcWriteArmed) "Armed — Tap Tag" else "Write NFC Tag",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                state.nfcStatusBanner?.let { banner ->
                    Text(
                        text = banner,
                        style = MaterialTheme.typography.bodySmall,
                        color = SolanaEmerald,
                    )
                }

                // Fiat Currency Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (fiat in FiatCurrency.entries) {
                        FilterChip(
                            selected = state.selectedFiat == fiat,
                            onClick = { onSelectFiat(fiat) },
                            label = { Text("${fiat.symbol} ${fiat.code}") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SolanaVioletDim,
                                selectedLabelColor = TextPrimary,
                                containerColor = ObsidianSurface,
                                labelColor = TextSecondary,
                            ),
                        )
                    }
                }

                // Settlement Asset Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (asset in SettlementAsset.entries) {
                        FilterChip(
                            selected = state.selectedAsset == asset,
                            onClick = { onSelectAsset(asset) },
                            label = { Text(asset.symbol) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SolanaEmeraldDim,
                                selectedLabelColor = SolanaEmerald,
                                containerColor = ObsidianSurface,
                                labelColor = TextSecondary,
                            ),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = state.fiatAmountInput,
                        onValueChange = onFiatAmountChange,
                        label = { Text("Amount (${state.selectedFiat.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = state.checkoutMemo,
                        onValueChange = onMemoChange,
                        label = { Text("Receipt Memo") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f),
                    )
                }

                // Live Conversion Readout
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianCardElevated,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = if (cryptoAmount != null) {
                                Formatters.formatTokenAmount(cryptoAmount, state.selectedAsset.symbol)
                            } else if (state.isLoadingFiat) {
                                "Fetching CoinGecko live conversion…"
                            } else {
                                "Enter amount above"
                            },
                            style = MaterialTheme.typography.headlineSmall,
                            fontFamily = FontFamily.Monospace,
                            color = SolanaEmerald,
                        )
                        val rateText = if (unitRate != null) {
                            "1 ${state.selectedAsset.symbol} = ${Formatters.formatFiat(unitRate, state.selectedFiat)} (CoinGecko Live)"
                        } else {
                            state.fiatError ?: "Waiting for live CoinGecko rates…"
                        }
                        Text(
                            text = rateText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (state.fiatError != null) RiskHigh else TextSecondary,
                        )
                    }
                }

                // Scannable ZXing Solana Pay QR Card
                if (qrImageBitmap != null && checkoutUri != null) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = Color.White,
                            border = BorderStroke(2.dp, SolanaEmerald),
                        ) {
                            Image(
                                bitmap = qrImageBitmap,
                                contentDescription = "Solana Pay QR Code",
                                modifier = Modifier
                                    .size(210.dp)
                                    .padding(10.dp),
                            )
                        }
                    }

                    Text(
                        text = checkoutUri,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    OutlinedButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Solana Pay URI", checkoutUri))
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, ObsidianBorder),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Icon(SeekerIcons.Copy, contentDescription = null, tint = SolanaEmerald, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Solana Pay URI", color = TextPrimary)
                    }
                }
            }
        }

        CoinGeckoAttributionFooter(proxyBaseUrl = state.proxyBaseUrl)
        Spacer(Modifier.height(8.dp))
    }
}
