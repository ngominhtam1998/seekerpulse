package com.seekerpulse

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seekerpulse.core.Formatters
import com.seekerpulse.hardware.NfcSolanaPayHelper
import com.seekerpulse.ui.components.ProxySettingsDialog
import com.seekerpulse.ui.components.SeekerIcons
import com.seekerpulse.ui.screens.AlertsScreen
import com.seekerpulse.ui.screens.PulseScreen
import com.seekerpulse.ui.screens.ScanScreen
import com.seekerpulse.ui.screens.TapPayScreen
import com.seekerpulse.ui.theme.ObsidianBg
import com.seekerpulse.ui.theme.ObsidianBorder
import com.seekerpulse.ui.theme.ObsidianCard
import com.seekerpulse.ui.theme.ObsidianSurface
import com.seekerpulse.ui.theme.SeekerpulseTheme
import com.seekerpulse.ui.theme.SolanaEmerald
import com.seekerpulse.ui.theme.SolanaEmeraldDim
import com.seekerpulse.ui.theme.SolanaViolet
import com.seekerpulse.ui.theme.SolanaVioletDim
import com.seekerpulse.ui.theme.TextMuted
import com.seekerpulse.ui.theme.TextPrimary
import com.seekerpulse.ui.theme.TextSecondary
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogs

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by lazy {
        ViewModelProvider(this)[MainViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        viewModel.handleIncomingIntent(intent)

        setContent {
            SeekerpulseTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                SeekerPulseApp(
                    state = state,
                    onSelectTab = viewModel::selectTab,
                    onOpenSettings = { viewModel.setSettingsDialogVisible(true) },
                    onDismissBanner = viewModel::clearBanner,
                    onSaveProxy = viewModel::saveProxyBaseUrl,
                    onDismissSettings = { viewModel.setSettingsDialogVisible(false) },
                    onRefreshPulse = { viewModel.refreshPulse(forceRefresh = true) },
                    onFilterChange = viewModel::setRiskFilter,
                    onPinWidget = viewModel::requestPinHomeWidget,
                    onInspectMint = viewModel::inspectTokenInScanTab,
                    onPrefillAlert = viewModel::prefillAlertFromToken,
                    onScanInputChange = viewModel::updateScanInput,
                    onAnalyzeScan = viewModel::analyzeScanInput,
                    onSignAttestation = { brief -> viewModel.signRiskAttestation(this, brief) },
                    onPayScannedRequest = { req ->
                        val lamports = req.amount?.let { (it * 1_000_000_000.0).toLong().coerceIn(1_000L, 5_000_000L) }
                            ?: 1_000_000L
                        viewModel.sendDevnetDemoTransaction(
                            host = this,
                            recipientOverride = req.recipient,
                            lamports = lamports,
                            memoOverride = req.memo ?: req.label ?: "SeekerPulse Solana Pay",
                        )
                    },
                    onUpdateDraftAlert = viewModel::updateDraftAlert,
                    onSaveAlert = viewModel::saveDraftAlert,
                    onToggleAlert = viewModel::toggleAlertEnabled,
                    onDeleteAlert = viewModel::deleteAlert,
                    onRunAlertCheckNow = viewModel::runAlertCheckNow,
                    onAddInstantTestAlert = viewModel::addInstantTestAlertAndRun,
                    onConnectWallet = { viewModel.connectWallet(this) },
                    onDisconnectWallet = viewModel::disconnectWallet,
                    onRefreshWallet = { viewModel.refreshWalletProfile() },
                    onSignReceipt = { viewModel.signPaymentReceipt(this) },
                    onSendDevnetTx = { viewModel.sendDevnetDemoTransaction(this) },
                    onRefreshFiat = { viewModel.refreshFiatPrices(forceRefresh = true) },
                    onSelectFiat = viewModel::selectFiatCurrency,
                    onSelectAsset = viewModel::selectSettlementAsset,
                    onFiatAmountChange = viewModel::updateFiatAmount,
                    onMemoChange = viewModel::updateCheckoutMemo,
                    onToggleNfcWriteArm = viewModel::toggleNfcWriteArmed,
                )
                SeekerConnectDialogs(state = viewModel.dialogs, darkTheme = true)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshNfcState()
        NfcSolanaPayHelper.enableForegroundDispatch(this)
    }

    override fun onPause() {
        NfcSolanaPayHelper.disableForegroundDispatch(this)
        super.onPause()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleIncomingIntent(intent)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SeekerPulseApp(
    state: SeekerPulseUiState,
    onSelectTab: (AppTab) -> Unit,
    onOpenSettings: () -> Unit,
    onDismissBanner: () -> Unit,
    onSaveProxy: (String) -> Unit,
    onDismissSettings: () -> Unit,
    onRefreshPulse: () -> Unit,
    onFilterChange: (com.seekerpulse.core.RugRiskLevel?) -> Unit,
    onPinWidget: () -> Unit,
    onInspectMint: (String) -> Unit,
    onPrefillAlert: (String, String, Double) -> Unit,
    onScanInputChange: (String) -> Unit,
    onAnalyzeScan: (String?) -> Unit,
    onSignAttestation: (com.seekerpulse.core.TokenBrief) -> Unit,
    onPayScannedRequest: (com.seekerpulse.core.SolanaPayRequest) -> Unit,
    onUpdateDraftAlert: (String, String, com.seekerpulse.core.AlertCondition, String) -> Unit,
    onSaveAlert: () -> Unit,
    onToggleAlert: (String) -> Unit,
    onDeleteAlert: (String) -> Unit,
    onRunAlertCheckNow: () -> Unit,
    onAddInstantTestAlert: () -> Unit,
    onConnectWallet: () -> Unit,
    onDisconnectWallet: () -> Unit,
    onRefreshWallet: () -> Unit,
    onSignReceipt: () -> Unit,
    onSendDevnetTx: () -> Unit,
    onRefreshFiat: () -> Unit,
    onSelectFiat: (com.seekerpulse.core.FiatCurrency) -> Unit,
    onSelectAsset: (com.seekerpulse.core.SettlementAsset) -> Unit,
    onFiatAmountChange: (String) -> Unit,
    onMemoChange: (String) -> Unit,
    onToggleNfcWriteArm: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBg,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = ObsidianSurface,
                    titleContentColor = TextPrimary,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(SolanaEmerald),
                        )
                        Text(
                            text = "SeekerPulse",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                },
                actions = {
                    // Wallet status pill (tapping connects or opens Tap & Pay wallet tab)
                    Surface(
                        modifier = Modifier.clickable {
                            if (state.walletAddress == null) onConnectWallet() else onSelectTab(AppTab.TAP_PAY)
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (state.walletAddress != null) SolanaEmeraldDim else SolanaVioletDim,
                        border = BorderStroke(
                            1.dp,
                            if (state.walletAddress != null) SolanaEmerald else SolanaViolet,
                        ),
                    ) {
                        Text(
                            text = state.walletAddress?.let { Formatters.shortenAddress(it, 4, 4) } ?: "Connect",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (state.walletAddress != null) SolanaEmerald else TextPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            imageVector = SeekerIcons.Settings,
                            contentDescription = "Proxy settings",
                            tint = TextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = ObsidianSurface,
                tonalElevation = 0.dp,
            ) {
                val tabs = listOf(
                    AppTab.PULSE to SeekerIcons.Pulse,
                    AppTab.SCAN to SeekerIcons.Scan,
                    AppTab.ALERTS to SeekerIcons.Alerts,
                    AppTab.TAP_PAY to SeekerIcons.TapPay,
                )
                for ((tab, icon) in tabs) {
                    val selected = state.activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { onSelectTab(tab) },
                        icon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp),
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = SolanaEmerald,
                            selectedTextColor = SolanaEmerald,
                            indicatorColor = SolanaEmeraldDim,
                            unselectedIconColor = TextMuted,
                            unselectedTextColor = TextMuted,
                        ),
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            state.bannerNotice?.let { notice ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clickable(onClick = onDismissBanner),
                    shape = RoundedCornerShape(10.dp),
                    color = ObsidianCard,
                    border = BorderStroke(1.dp, SolanaEmerald.copy(alpha = 0.5f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = notice,
                            style = MaterialTheme.typography.bodySmall,
                            color = SolanaEmerald,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "Dismiss",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextMuted,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            when (state.activeTab) {
                AppTab.PULSE -> PulseScreen(
                    state = state,
                    onRefresh = onRefreshPulse,
                    onFilterChange = onFilterChange,
                    onPinWidget = onPinWidget,
                    onInspectPool = { pool -> onInspectMint(pool.baseMint) },
                    onCreateAlertFromPool = { pool ->
                        onPrefillAlert(pool.baseMint, pool.baseSymbol, pool.priceUsd)
                    },
                )
                AppTab.SCAN -> ScanScreen(
                    state = state,
                    onInputChanged = onScanInputChange,
                    onAnalyze = onAnalyzeScan,
                    onCreateAlert = { brief -> onPrefillAlert(brief.mint, brief.symbol, brief.priceUsd) },
                    onSignAttestation = onSignAttestation,
                    onPayScannedRequest = onPayScannedRequest,
                )
                AppTab.ALERTS -> AlertsScreen(
                    state = state,
                    onUpdateDraft = onUpdateDraftAlert,
                    onSaveAlert = onSaveAlert,
                    onToggleAlert = onToggleAlert,
                    onDeleteAlert = onDeleteAlert,
                    onRunCheckNow = onRunAlertCheckNow,
                    onAddInstantTestAlertAndRun = onAddInstantTestAlert,
                    onInspectMint = onInspectMint,
                )
                AppTab.TAP_PAY -> TapPayScreen(
                    state = state,
                    onConnectWallet = onConnectWallet,
                    onDisconnectWallet = onDisconnectWallet,
                    onRefreshWallet = onRefreshWallet,
                    onSignReceipt = onSignReceipt,
                    onSendDevnetTx = onSendDevnetTx,
                    onRefreshFiat = onRefreshFiat,
                    onSelectFiat = onSelectFiat,
                    onSelectAsset = onSelectAsset,
                    onFiatAmountChange = onFiatAmountChange,
                    onMemoChange = onMemoChange,
                    onToggleNfcWriteArm = onToggleNfcWriteArm,
                )
            }
        }
    }

    if (state.showSettingsDialog) {
        ProxySettingsDialog(
            currentProxyUrl = state.proxyBaseUrl,
            onDismiss = onDismissSettings,
            onSave = onSaveProxy,
        )
    }
}
