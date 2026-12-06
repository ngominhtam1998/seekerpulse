package com.seekerpulse.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.seekerpulse.SeekerPulseUiState
import com.seekerpulse.core.Formatters
import com.seekerpulse.core.SampleTokens
import com.seekerpulse.core.SolanaPayRequest
import com.seekerpulse.core.TokenBrief
import com.seekerpulse.hardware.QrTools
import com.seekerpulse.ui.components.CoinGeckoAttributionFooter
import com.seekerpulse.ui.components.MetricColumn
import com.seekerpulse.ui.components.RiskBadge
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
import java.util.concurrent.Executors

@Composable
fun ScanScreen(
    state: SeekerPulseUiState,
    onInputChanged: (String) -> Unit,
    onAnalyze: (String?) -> Unit,
    onCreateAlert: (TokenBrief) -> Unit,
    onSignAttestation: (TokenBrief) -> Unit,
    onPayScannedRequest: (SolanaPayRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var cameraActive by remember { mutableStateOf(false) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        if (granted) cameraActive = true
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "Scan Before You Buy",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
        )
        Text(
            text = "Point your camera at any Solana token QR, Solana Pay checkout tag, or paste a mint address for instant CoinGecko liquidity + live Solana RPC Mint/Freeze authority audit.",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
        )

        // CameraX + ZXing QR Scanner Card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianCard,
            border = BorderStroke(1.dp, if (cameraActive) SolanaEmerald else ObsidianBorder),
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = SeekerIcons.Scan,
                            contentDescription = null,
                            tint = SolanaEmerald,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (cameraActive) "CameraX Live QR Decoder Active" else "Native CameraX QR Scanner",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                        )
                    }
                    Button(
                        onClick = {
                            if (cameraActive) {
                                cameraActive = false
                            } else if (hasCameraPermission) {
                                cameraActive = true
                            } else {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (cameraActive) ObsidianCardElevated else SolanaEmerald,
                            contentColor = if (cameraActive) TextPrimary else ObsidianSurface,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(if (cameraActive) "Stop" else "Open Camera", fontWeight = FontWeight.Bold)
                    }
                }

                if (cameraActive && hasCameraPermission) {
                    CameraQrPreviewBox(
                        onQrDecoded = { decoded ->
                            cameraActive = false
                            onInputChanged(decoded)
                            onAnalyze(decoded)
                        },
                    )
                }
            }
        }

        // Quick-Scan Sample Mints (for instant one-tap testing on phone or emulator)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Quick-Audit Popular Solana Mints",
                style = MaterialTheme.typography.labelLarge,
                color = TextSecondary,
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
                            onInputChanged(preset.mint)
                            onAnalyze(preset.mint)
                        },
                        label = { Text(preset.symbol) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = ObsidianCard,
                            labelColor = SolanaEmerald,
                        ),
                        border = BorderStroke(1.dp, ObsidianBorder),
                    )
                }
            }
        }

        // Manual Mint / Solana Pay URI Input
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.scanInput,
                onValueChange = onInputChanged,
                label = { Text("Mint address, solana: URI, or explorer URL") },
                singleLine = true,
                modifier = Modifier.weight(1f),
            )
            Button(
                onClick = { onAnalyze(null) },
                enabled = !state.isScanningToken,
                colors = ButtonDefaults.buttonColors(
                    containerColor = SolanaViolet,
                    contentColor = TextPrimary,
                ),
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
            ) {
                Text("Audit", fontWeight = FontWeight.Bold)
            }
        }

        if (state.isScanningToken) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, ObsidianBorder),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(
                        color = SolanaEmerald,
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = "Auditing CoinGecko liquidity + Solana RPC Mint/Freeze authorities…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                    )
                }
            }
        }

        if (state.scanError != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianCard,
                border = BorderStroke(1.dp, RiskHigh.copy(alpha = 0.5f)),
            ) {
                Text(
                    text = state.scanError,
                    color = RiskHigh,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        // Scanned Solana Pay Request Card (from QR / NFC / URI)
        state.scannedPayment?.let { req ->
            SolanaPayScannedCard(
                request = req,
                busy = state.walletBusy,
                onPayDevnet = { onPayScannedRequest(req) },
            )
        }

        // Full Pre-Buy Risk Brief Card
        state.scannedBrief?.let { brief ->
            TokenRiskBriefCard(
                brief = brief,
                attestationSig = state.lastScanAttestationSig,
                walletBusy = state.walletBusy,
                onCopyMint = {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("Solana Mint", brief.mint))
                },
                onCreateAlert = { onCreateAlert(brief) },
                onSignAttestation = { onSignAttestation(brief) },
            )
        }

        CoinGeckoAttributionFooter(proxyBaseUrl = state.proxyBaseUrl)
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun CameraQrPreviewBox(
    onQrDecoded: (String) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(lifecycleOwner, previewView) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var providerRef: ProcessCameraProvider? = null
        var lastDecodedText = ""
        var lastDecodedAtMs = 0L

        cameraProviderFuture.addListener(
            {
                runCatching {
                    val cameraProvider = cameraProviderFuture.get()
                    providerRef = cameraProvider
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    analysis.setAnalyzer(analyzerExecutor) { imageProxy ->
                        try {
                            val plane = imageProxy.planes.firstOrNull()
                            if (plane != null) {
                                val buffer = plane.buffer
                                val bytes = ByteArray(buffer.remaining())
                                buffer.get(bytes)
                                val decoded = QrTools.decodeQrFromYuv(
                                    yPlane = bytes,
                                    width = imageProxy.width,
                                    height = imageProxy.height,
                                    rowStride = plane.rowStride,
                                )
                                if (!decoded.isNullOrBlank()) {
                                    val now = System.currentTimeMillis()
                                    if (decoded != lastDecodedText || (now - lastDecodedAtMs) > 2_500L) {
                                        lastDecodedText = decoded
                                        lastDecodedAtMs = now
                                        ContextCompat.getMainExecutor(context).execute {
                                            onQrDecoded(decoded)
                                        }
                                    }
                                }
                            }
                        } finally {
                            imageProxy.close()
                        }
                    }

                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                }
            },
            ContextCompat.getMainExecutor(context),
        )

        onDispose {
            runCatching { providerRef?.unbindAll() }
            analyzerExecutor.shutdown()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianSurface),
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ObsidianSurface.copy(alpha = 0.78f),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(10.dp),
        ) {
            Text(
                text = "Align Solana mint QR or Solana Pay code inside frame",
                style = MaterialTheme.typography.bodySmall,
                color = SolanaEmerald,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}

@Composable
private fun SolanaPayScannedCard(
    request: SolanaPayRequest,
    busy: Boolean,
    onPayDevnet: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, SolanaViolet),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Solana Pay Request Detected",
                style = MaterialTheme.typography.titleMedium,
                color = SolanaEmerald,
            )
            Text(
                text = "Recipient: ${Formatters.shortenAddress(request.recipient, 8, 8)}",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = TextPrimary,
            )
            request.amount?.let {
                Text(
                    text = "Amount: $it ${if (request.splTokenMint == null) "SOL" else "SPL Token"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                )
            }
            request.label?.let {
                Text(text = "Label: $it", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            request.memo?.let {
                Text(text = "Memo: $it", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
            }
            Button(
                onClick = onPayDevnet,
                enabled = !busy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SolanaEmerald,
                    contentColor = ObsidianSurface,
                ),
            ) {
                Text("Pay Demo Tx on Devnet (Seeker Connect)", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun TokenRiskBriefCard(
    brief: TokenBrief,
    attestationSig: String?,
    walletBusy: Boolean,
    onCopyMint: () -> Unit,
    onCreateAlert: () -> Unit,
    onSignAttestation: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianCard,
        border = BorderStroke(1.dp, ObsidianBorder),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${brief.symbol} · ${brief.name}",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = Formatters.shortenAddress(brief.mint, 8, 8),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                        )
                        OutlinedButton(
                            onClick = onCopyMint,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            border = BorderStroke(1.dp, ObsidianBorder),
                        ) {
                            Icon(SeekerIcons.Copy, contentDescription = "Copy mint", tint = TextSecondary, modifier = Modifier.size(12.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                        }
                    }
                }
                RiskBadge(level = brief.riskReport.level, score = brief.riskReport.score)
            }

            // Executive risk summary
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = ObsidianCardElevated,
            ) {
                Text(
                    text = brief.riskReport.summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextPrimary,
                    modifier = Modifier.padding(10.dp),
                )
            }

            // Key Market Metrics
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricColumn("PRICE USD", Formatters.formatUsdPrice(brief.priceUsd), modifier = Modifier.weight(1f))
                MetricColumn(
                    "24H CHANGE",
                    Formatters.formatPercent(brief.change24hPct),
                    valueColor = if (brief.change24hPct >= 0.0) SolanaEmerald else RiskHigh,
                    modifier = Modifier.weight(1f),
                )
                MetricColumn("LIQUIDITY", Formatters.formatCompactUsd(brief.totalReserveUsd), modifier = Modifier.weight(1f))
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                MetricColumn("24H VOL", Formatters.formatCompactUsd(brief.volume24hUsd), modifier = Modifier.weight(1f))
                MetricColumn("FDV", brief.fdvUsd?.let(Formatters::formatCompactUsd) ?: "—", modifier = Modifier.weight(1f))
                MetricColumn("TOP DEX", brief.dexId?.uppercase() ?: "SOLANA", modifier = Modifier.weight(1f))
            }

            // Live Solana RPC Authority Strip
            brief.rpcAudit?.let { audit ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianSurface,
                    border = BorderStroke(1.dp, ObsidianBorder),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "On-Chain Authority Audit (${audit.rpcSource})",
                            style = MaterialTheme.typography.labelLarge,
                            color = SolanaEmerald,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            MetricColumn(
                                label = "MINT AUTH",
                                value = when (audit.mintAuthorityActive) {
                                    true -> "ACTIVE (!)"
                                    false -> "REVOKED"
                                    null -> "UNKNOWN"
                                },
                                valueColor = if (audit.mintAuthorityActive == true) RiskHigh else SolanaEmerald,
                                modifier = Modifier.weight(1f),
                            )
                            MetricColumn(
                                label = "FREEZE AUTH",
                                value = when (audit.freezeAuthorityActive) {
                                    true -> "ACTIVE (!)"
                                    false -> "REVOKED"
                                    null -> "UNKNOWN"
                                },
                                valueColor = if (audit.freezeAuthorityActive == true) RiskHigh else SolanaEmerald,
                                modifier = Modifier.weight(1f),
                            )
                            MetricColumn(
                                label = "PROGRAM",
                                value = if (audit.isToken2022) "Token-2022" else "SPL Token",
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Risk Signal Breakdown
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Pre-Buy Risk Signals",
                    style = MaterialTheme.typography.labelLarge,
                    color = TextSecondary,
                )
                for (signal in brief.riskReport.signals) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 5.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (signal.isWarning) RiskCaution else SolanaEmerald),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = signal.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (signal.isWarning) RiskCaution else TextPrimary,
                            )
                            Text(
                                text = signal.detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                            )
                        }
                    }
                }
            }

            // Action Buttons: Alert + Sign Risk Attestation via Seeker Connect
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onCreateAlert,
                    modifier = Modifier.weight(1f),
                    border = BorderStroke(1.dp, ObsidianBorder),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Set Alert", color = TextPrimary)
                }
                Button(
                    onClick = onSignAttestation,
                    enabled = !walletBusy,
                    modifier = Modifier.weight(1.3f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SolanaEmerald,
                        contentColor = ObsidianSurface,
                    ),
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text("Sign Attestation", fontWeight = FontWeight.Bold)
                }
            }

            if (!attestationSig.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = SolanaEmeraldDim,
                    border = BorderStroke(1.dp, SolanaEmerald.copy(alpha = 0.5f)),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "Ed25519 Risk Attestation Signed via Seeker Connect",
                            style = MaterialTheme.typography.labelLarge,
                            color = SolanaEmerald,
                        )
                        Text(
                            text = attestationSig,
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
}
