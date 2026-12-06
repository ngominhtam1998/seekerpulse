package com.seekerpulse

import android.app.Application
import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewModelScope
import com.funkatronics.encoders.Base58
import com.seekerpulse.alerts.AlertNotificationHelper
import com.seekerpulse.alerts.PriceAlertWorker
import com.seekerpulse.core.AlertCondition
import com.seekerpulse.core.FiatCurrency
import com.seekerpulse.core.FiatPriceQuote
import com.seekerpulse.core.Formatters
import com.seekerpulse.core.PriceAlertRule
import com.seekerpulse.core.RugRiskLevel
import com.seekerpulse.core.SampleTokens
import com.seekerpulse.core.ScannedTarget
import com.seekerpulse.core.SettlementAsset
import com.seekerpulse.core.SolanaPayRequest
import com.seekerpulse.core.SolanaPayUriParser
import com.seekerpulse.core.SolanaTxBuilder
import com.seekerpulse.core.TokenBrief
import com.seekerpulse.core.TrendingPool
import com.seekerpulse.core.WalletOnChainProfile
import com.seekerpulse.core.WidgetSnapshot
import com.seekerpulse.core.WidgetTokenSnapshot
import com.seekerpulse.data.AppPrefsStore
import com.seekerpulse.data.CoinGeckoRepository
import com.seekerpulse.data.SolanaRpcRepository
import com.seekerpulse.hardware.NfcHardwareState
import com.seekerpulse.hardware.NfcSolanaPayHelper
import com.seekerpulse.widget.SeekerPulseWidgetProvider
import com.solanamobile.seekerconnect.DappIdentity
import com.solanamobile.seekerconnect.SeekerConnect
import com.solanamobile.seekerconnect.SeekerConnectConfig
import com.solanamobile.seekerconnect.SeekerConnectException
import com.solanamobile.seekerconnect.SeekerSignAndSendOptions
import com.solanamobile.seekerconnect.WalletAvailability
import com.solanamobile.seekerconnect.android.MwaSeekerLink
import com.solanamobile.seekerconnect.android.SharedPreferencesAuthorizationCache
import com.solanamobile.seekerconnect.compose.SeekerConnectDialogState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class AppTab(val label: String) {
    PULSE("Pulse"),
    SCAN("Scan"),
    ALERTS("Alerts"),
    TAP_PAY("Tap & Pay"),
}

data class SeekerPulseUiState(
    val activeTab: AppTab = AppTab.PULSE,
    // Wallet & Seeker Connect
    val walletAddress: String? = null,
    val walletAvailability: WalletAvailability = WalletAvailability.NONE,
    val walletProfile: WalletOnChainProfile? = null,
    val walletBusy: Boolean = false,
    val walletStatusMessage: String? = null,
    val lastSignature: String? = null,
    val lastTxSignature: String? = null,
    // Tab 1: Pulse
    val trendingPools: List<TrendingPool> = emptyList(),
    val isLoadingPulse: Boolean = false,
    val pulseError: String? = null,
    val riskFilter: RugRiskLevel? = null,
    // Tab 2: Scan
    val scanInput: String = "",
    val isScanningToken: Boolean = false,
    val scanError: String? = null,
    val scannedBrief: TokenBrief? = null,
    val scannedPayment: SolanaPayRequest? = null,
    val lastScanAttestationSig: String? = null,
    // Tab 3: Alerts
    val alerts: List<PriceAlertRule> = emptyList(),
    val draftAlertMint: String = SampleTokens.presets.first().mint,
    val draftAlertSymbol: String = SampleTokens.presets.first().symbol,
    val draftAlertCondition: AlertCondition = AlertCondition.PRICE_ABOVE,
    val draftAlertThreshold: String = "0.000002",
    val lastAlertCheckSummary: String = "",
    val isRunningAlertCheck: Boolean = false,
    // Tab 4: Tap & Pay
    val fiatPrices: Map<String, FiatPriceQuote> = emptyMap(),
    val isLoadingFiat: Boolean = false,
    val fiatError: String? = null,
    val selectedFiat: FiatCurrency = FiatCurrency.USD,
    val selectedAsset: SettlementAsset = SettlementAsset.SOL,
    val fiatAmountInput: String = "10",
    val checkoutMemo: String = "SeekerPulse Mobile Checkout",
    val nfcState: NfcHardwareState = NfcHardwareState.UNAVAILABLE,
    val nfcWriteArmed: Boolean = false,
    val nfcStatusBanner: String? = null,
    // Settings & global banner
    val proxyBaseUrl: String = "",
    val showSettingsDialog: Boolean = false,
    val bannerNotice: String? = null,
) {
    val filteredPools: List<TrendingPool>
        get() = if (riskFilter == null) trendingPools else trendingPools.filter { it.riskReport.level == riskFilter }

    fun computedCheckoutCryptoAmount(): Double? {
        val fiatAmount = fiatAmountInput.toDoubleOrNull() ?: return null
        if (fiatAmount <= 0.0 || !fiatAmount.isFinite()) return null
        val quote = fiatPrices[selectedAsset.coinGeckoId] ?: return null
        val unitPriceInFiat = quote.prices[selectedFiat] ?: return null
        if (unitPriceInFiat <= 0.0) return null
        return fiatAmount / unitPriceInFiat
    }

    fun buildCheckoutSolanaPayUri(): String? {
        val recipient = walletAddress ?: DEMO_MERCHANT_DEVNET_RECIPIENT
        val amount = computedCheckoutCryptoAmount()
        return runCatching {
            SolanaPayUriParser.buildSolanaPayUri(
                recipient = recipient,
                amount = amount,
                splTokenMint = selectedAsset.splMint,
                label = "SeekerPulse Checkout",
                message = "${Formatters.formatFiat(fiatAmountInput.toDoubleOrNull() ?: 0.0, selectedFiat)} via CoinGecko API",
                memo = checkoutMemo.ifBlank { "SeekerPulse" },
            )
        }.getOrNull()
    }

    companion object {
        // Fallback demo merchant public key when wallet is not yet connected so QR preview is always scannable
        const val DEMO_MERCHANT_DEVNET_RECIPIENT = "11111111111111111111111111111111"
    }
}

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val dialogs = SeekerConnectDialogState()

    private val prefs = AppPrefsStore(application)
    private val coinGecko = CoinGeckoRepository()
    private val solanaRpc = SolanaRpcRepository()

    private val seekerConnect = SeekerConnect(
        SeekerConnectConfig(
            identity = DappIdentity(
                name = "SeekerPulse",
                uri = "https://ngominhtam1998.github.io/seekerpulse",
                icon = "favicon.ico",
            ),
            chain = "solana:devnet",
        ),
        MwaSeekerLink(application),
        SharedPreferencesAuthorizationCache(application),
        dialogs,
    )

    private val _uiState = MutableStateFlow(
        SeekerPulseUiState(
            walletAvailability = seekerConnect.walletAvailability(),
            alerts = prefs.loadAlerts(),
            lastAlertCheckSummary = prefs.loadLastAlertCheckSummary(),
            proxyBaseUrl = prefs.getProxyBaseUrl(),
            nfcState = NfcSolanaPayHelper.detectState(application),
        ),
    )
    val uiState: StateFlow<SeekerPulseUiState> = _uiState.asStateFlow()

    init {
        AlertNotificationHelper.ensureChannel(application)
        PriceAlertWorker.schedulePeriodic(application)

        seekerConnect.authorization
            .onEach { auth ->
                val addr = auth?.accounts?.firstOrNull()?.address
                _uiState.update {
                    it.copy(
                        walletAddress = addr,
                        walletAvailability = seekerConnect.walletAvailability(),
                        walletProfile = if (addr == null) null else it.walletProfile,
                    )
                }
                if (addr != null) {
                    refreshWalletProfile(addr)
                } else {
                    syncWidgetSnapshot()
                }
            }
            .launchIn(viewModelScope)

        viewModelScope.launch { seekerConnect.restore() }
        refreshPulse(forceRefresh = false)
        refreshFiatPrices(forceRefresh = false)
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab, bannerNotice = null) }
        if (tab == AppTab.TAP_PAY && _uiState.value.fiatPrices.isEmpty()) {
            refreshFiatPrices(forceRefresh = false)
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(bannerNotice = null) }
    }

    fun setRiskFilter(level: RugRiskLevel?) {
        _uiState.update { it.copy(riskFilter = level) }
    }

    fun setSettingsDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = visible) }
    }

    fun saveProxyBaseUrl(url: String) {
        prefs.setProxyBaseUrl(url)
        val clean = prefs.getProxyBaseUrl()
        _uiState.update {
            it.copy(
                proxyBaseUrl = clean,
                showSettingsDialog = false,
                bannerNotice = if (clean.isBlank()) "Switched to public CoinGecko API" else "Proxy saved: $clean",
            )
        }
        refreshPulse(forceRefresh = true)
        refreshFiatPrices(forceRefresh = true)
    }

    fun refreshNfcState() {
        val state = NfcSolanaPayHelper.detectState(getApplication())
        _uiState.update { it.copy(nfcState = state) }
    }

    fun toggleNfcWriteArmed() {
        _uiState.update { current ->
            val armed = !current.nfcWriteArmed
            current.copy(
                nfcWriteArmed = armed,
                nfcStatusBanner = if (armed) {
                    "Hold a writable NTAG213/215 NFC sticker against the back of your phone to write this Solana Pay checkout URI."
                } else {
                    null
                },
            )
        }
    }

    fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        // 1. Deep-link from Android Price Alert Notification or Home-Screen Widget
        val openMint = intent.getStringExtra(AlertNotificationHelper.EXTRA_OPEN_MINT)
        if (!openMint.isNullOrBlank()) {
            intent.removeExtra(AlertNotificationHelper.EXTRA_OPEN_MINT)
            inspectTokenInScanTab(openMint)
            return
        }

        // 2. NFC Write mode armed on Tap & Pay tab
        if (_uiState.value.activeTab == AppTab.TAP_PAY && _uiState.value.nfcWriteArmed) {
            val uri = _uiState.value.buildCheckoutSolanaPayUri()
            if (!uri.isNullOrBlank()) {
                val writeResult = NfcSolanaPayHelper.writeSolanaUriToTag(intent, uri)
                _uiState.update {
                    it.copy(
                        nfcWriteArmed = false,
                        nfcStatusBanner = writeResult.fold(
                            onSuccess = { msg -> msg },
                            onFailure = { err -> "NFC write failed: ${err.message}" },
                        ),
                    )
                }
                return
            }
        }

        // 3. Incoming NFC NDEF or VIEW solana: URI
        val incomingUri = NfcSolanaPayHelper.extractSolanaUriFromIntent(intent)
        if (!incomingUri.isNullOrBlank()) {
            _uiState.update {
                it.copy(
                    activeTab = AppTab.SCAN,
                    scanInput = incomingUri,
                    bannerNotice = "Received Solana Pay URI via NFC / Deep Link",
                )
            }
            analyzeScanInput(incomingUri)
        }
    }

    // -------------------------------------------------------------------------
    // Tab 1: Pulse & Home-Screen Widget
    // -------------------------------------------------------------------------

    fun refreshPulse(forceRefresh: Boolean = true) = viewModelScope.launch {
        _uiState.update { it.copy(isLoadingPulse = true, pulseError = null) }
        runCatching {
            coinGecko.fetchTrendingPools(
                proxyBaseUrl = _uiState.value.proxyBaseUrl,
                forceRefresh = forceRefresh,
            )
        }.onSuccess { pools ->
            _uiState.update {
                it.copy(
                    trendingPools = pools,
                    isLoadingPulse = false,
                    pulseError = null,
                )
            }
            syncWidgetSnapshot(poolsOverride = pools)
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isLoadingPulse = false,
                    pulseError = err.message ?: "Unable to fetch CoinGecko trending pools",
                )
            }
        }
    }

    fun requestPinHomeWidget() {
        syncWidgetSnapshot()
        val ok = SeekerPulseWidgetProvider.requestPin(getApplication())
        _uiState.update {
            it.copy(
                bannerNotice = if (ok) {
                    "Widget pin dialog requested — approve on your launcher to add SeekerPulse Radar!"
                } else {
                    "Launcher does not support direct widget pinning — long-press your home screen -> Widgets -> SeekerPulse Radar."
                },
            )
        }
    }

    private fun syncWidgetSnapshot(
        poolsOverride: List<TrendingPool>? = null,
        profileOverride: WalletOnChainProfile? = null,
    ) {
        val state = _uiState.value
        val pools = poolsOverride ?: state.trendingPools
        val profile = profileOverride ?: state.walletProfile
        val walletLabel = when {
            profile != null -> String.format(Locale.US, "%.3f SOL · Devnet", profile.solBalance)
            state.walletAddress != null -> Formatters.shortenAddress(state.walletAddress)
            else -> "Connect Wallet"
        }
        val tokens = if (pools.isNotEmpty()) {
            pools.take(3).map { pool ->
                WidgetTokenSnapshot(
                    symbol = pool.baseSymbol,
                    mint = pool.baseMint,
                    priceText = Formatters.formatUsdPrice(pool.priceUsd),
                    changeText = Formatters.formatPercent(pool.change24hPct),
                    isPositive = pool.change24hPct >= 0.0,
                    riskLabel = pool.riskReport.level.label,
                )
            }
        } else {
            prefs.loadWidgetSnapshot().tokens
        }
        val timeText = SimpleDateFormat("HH:mm", Locale.US).format(Date())
        prefs.saveWidgetSnapshot(
            WidgetSnapshot(
                walletLabel = walletLabel,
                tokens = tokens,
                updatedAtText = "Updated $timeText",
            ),
        )
        SeekerPulseWidgetProvider.refreshAll(getApplication())
    }

    // -------------------------------------------------------------------------
    // Tab 2: Scan Before You Buy (CameraX + QR + Live RPC Audit + MWA Sign)
    // -------------------------------------------------------------------------

    fun updateScanInput(value: String) {
        _uiState.update { it.copy(scanInput = value, scanError = null) }
    }

    fun inspectTokenInScanTab(mint: String) {
        _uiState.update {
            it.copy(
                activeTab = AppTab.SCAN,
                scanInput = mint,
                scannedPayment = null,
                scanError = null,
                lastScanAttestationSig = null,
            )
        }
        analyzeScanInput(mint)
    }

    fun analyzeScanInput(rawOverride: String? = null) = viewModelScope.launch {
        val raw = (rawOverride ?: _uiState.value.scanInput).trim()
        if (raw.isEmpty()) {
            _uiState.update { it.copy(scanError = "Scan a QR code or enter a Solana mint / solana: URI") }
            return@launch
        }

        when (val target = SolanaPayUriParser.parse(raw)) {
            is ScannedTarget.Invalid -> {
                _uiState.update {
                    it.copy(
                        scanInput = raw,
                        scanError = target.reason,
                        scannedBrief = null,
                        scannedPayment = null,
                    )
                }
            }
            is ScannedTarget.PaymentRequest -> {
                val req = target.request
                _uiState.update {
                    it.copy(
                        scanInput = raw,
                        scannedPayment = req,
                        scanError = null,
                        lastScanAttestationSig = null,
                    )
                }
                // If the payment URI references an SPL token mint, automatically fetch its risk brief too!
                if (!req.splTokenMint.isNullOrBlank()) {
                    loadTokenBriefInternal(req.splTokenMint)
                } else {
                    _uiState.update { it.copy(scannedBrief = null) }
                }
            }
            is ScannedTarget.TokenMint -> {
                _uiState.update {
                    it.copy(
                        scanInput = target.mint,
                        scannedPayment = null,
                        scanError = null,
                        lastScanAttestationSig = null,
                    )
                }
                loadTokenBriefInternal(target.mint)
            }
        }
    }

    private suspend fun loadTokenBriefInternal(mint: String) {
        _uiState.update { it.copy(isScanningToken = true, scanError = null) }
        val rpcAudit = runCatching { solanaRpc.fetchTokenMintAudit(mint) }.getOrNull()
        runCatching {
            coinGecko.fetchTokenBrief(
                mint = mint,
                rpcAudit = rpcAudit,
                proxyBaseUrl = _uiState.value.proxyBaseUrl,
            )
        }.onSuccess { brief ->
            _uiState.update {
                it.copy(
                    isScanningToken = false,
                    scannedBrief = brief,
                    scanError = null,
                )
            }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isScanningToken = false,
                    scanError = err.message ?: "CoinGecko / GeckoTerminal lookup failed for mint $mint",
                )
            }
        }
    }

    fun prefillAlertFromToken(mint: String, symbol: String, currentPriceUsd: Double) {
        val suggested = if (currentPriceUsd > 0.0) {
            String.format(Locale.US, "%.8f", currentPriceUsd * 1.05).trimEnd('0').trimEnd('.')
        } else {
            "0.01"
        }
        _uiState.update {
            it.copy(
                activeTab = AppTab.ALERTS,
                draftAlertMint = mint,
                draftAlertSymbol = symbol,
                draftAlertCondition = AlertCondition.PRICE_ABOVE,
                draftAlertThreshold = suggested,
            )
        }
    }

    // -------------------------------------------------------------------------
    // Tab 3: Background Alerts (WorkManager + Android System Notifications)
    // -------------------------------------------------------------------------

    fun updateDraftAlert(
        mint: String = _uiState.value.draftAlertMint,
        symbol: String = _uiState.value.draftAlertSymbol,
        condition: AlertCondition = _uiState.value.draftAlertCondition,
        threshold: String = _uiState.value.draftAlertThreshold,
    ) {
        _uiState.update {
            it.copy(
                draftAlertMint = mint,
                draftAlertSymbol = symbol,
                draftAlertCondition = condition,
                draftAlertThreshold = threshold,
            )
        }
    }

    fun saveDraftAlert() {
        val state = _uiState.value
        val mint = state.draftAlertMint.trim()
        val symbol = state.draftAlertSymbol.trim().ifBlank { Formatters.shortenAddress(mint) }
        val threshold = state.draftAlertThreshold.trim().toDoubleOrNull()
        if (!SolanaTxBuilder.isValidSolanaAddress(mint)) {
            _uiState.update { it.copy(bannerNotice = "Enter a valid Solana Base58 token mint address") }
            return
        }
        if (threshold == null || threshold <= 0.0 || !threshold.isFinite()) {
            _uiState.update { it.copy(bannerNotice = "Enter a positive numeric threshold in USD") }
            return
        }
        val newRule = PriceAlertRule(
            id = UUID.randomUUID().toString(),
            mint = mint,
            symbol = symbol,
            condition = state.draftAlertCondition,
            threshold = threshold,
            enabled = true,
        )
        val updated = listOf(newRule) + state.alerts
        prefs.saveAlerts(updated)
        PriceAlertWorker.schedulePeriodic(getApplication())
        _uiState.update {
            it.copy(
                alerts = updated,
                bannerNotice = "Saved ${newRule.symbol} alert · WorkManager background monitor active",
            )
        }
    }

    fun addInstantTestAlertAndRun() {
        val bonk = SampleTokens.presets.first()
        val rule = PriceAlertRule(
            id = UUID.randomUUID().toString(),
            mint = bonk.mint,
            symbol = bonk.symbol,
            condition = AlertCondition.PRICE_ABOVE,
            threshold = 0.00000001, // Guaranteed live trigger against real CoinGecko BONK price
            enabled = true,
        )
        val updated = listOf(rule) + _uiState.value.alerts
        prefs.saveAlerts(updated)
        _uiState.update {
            it.copy(
                alerts = updated,
                bannerNotice = "Added live BONK threshold test rule — running WorkManager check now…",
            )
        }
        runAlertCheckNow()
    }

    fun toggleAlertEnabled(id: String) {
        val updated = _uiState.value.alerts.map {
            if (it.id == id) it.copy(enabled = !it.enabled) else it
        }
        prefs.saveAlerts(updated)
        _uiState.update { it.copy(alerts = updated) }
    }

    fun deleteAlert(id: String) {
        val updated = _uiState.value.alerts.filterNot { it.id == id }
        prefs.saveAlerts(updated)
        _uiState.update { it.copy(alerts = updated) }
    }

    fun runAlertCheckNow() = viewModelScope.launch {
        _uiState.update { it.copy(isRunningAlertCheck = true) }
        PriceAlertWorker.runImmediateCheck(getApplication())
        // Poll SharedPreferences briefly for worker completion feedback without blocking main thread
        val previous = prefs.loadLastAlertCheckSummary()
        repeat(10) {
            delay(800L)
            val latest = prefs.loadLastAlertCheckSummary()
            if (latest != previous || it == 9) {
                _uiState.update { st ->
                    st.copy(
                        isRunningAlertCheck = false,
                        alerts = prefs.loadAlerts(),
                        lastAlertCheckSummary = latest,
                    )
                }
                return@launch
            }
        }
    }

    // -------------------------------------------------------------------------
    // Tab 4: Tap & Pay Multi-Fiat Checkout + Seeker Connect / MWA Signing
    // -------------------------------------------------------------------------

    fun refreshFiatPrices(forceRefresh: Boolean = true) = viewModelScope.launch {
        _uiState.update { it.copy(isLoadingFiat = true, fiatError = null) }
        runCatching {
            coinGecko.fetchFiatPrices(
                proxyBaseUrl = _uiState.value.proxyBaseUrl,
                forceRefresh = forceRefresh,
            )
        }.onSuccess { map ->
            _uiState.update { it.copy(fiatPrices = map, isLoadingFiat = false, fiatError = null) }
        }.onFailure { err ->
            _uiState.update {
                it.copy(
                    isLoadingFiat = false,
                    fiatError = err.message ?: "Unable to fetch CoinGecko fiat rates",
                )
            }
        }
    }

    fun selectFiatCurrency(currency: FiatCurrency) {
        val suggested = when (currency) {
            FiatCurrency.USD -> "10"
            FiatCurrency.EUR -> "10"
            FiatCurrency.VND -> "250000"
            FiatCurrency.JPY -> "1500"
        }
        _uiState.update { it.copy(selectedFiat = currency, fiatAmountInput = suggested) }
    }

    fun selectSettlementAsset(asset: SettlementAsset) {
        _uiState.update { it.copy(selectedAsset = asset) }
    }

    fun updateFiatAmount(value: String) {
        _uiState.update { it.copy(fiatAmountInput = value) }
    }

    fun updateCheckoutMemo(value: String) {
        _uiState.update { it.copy(checkoutMemo = value) }
    }

    fun refreshWalletProfile(addressOverride: String? = null) = viewModelScope.launch {
        val addr = addressOverride ?: _uiState.value.walletAddress ?: return@launch
        runCatching { solanaRpc.fetchWalletProfile(addr) }
            .onSuccess { profile ->
                _uiState.update { it.copy(walletProfile = profile) }
                syncWidgetSnapshot(profileOverride = profile)
            }
    }

    fun connectWallet(host: ComponentActivity) = host.lifecycleScope.launch {
        runWalletOp {
            seekerConnect.connect(host)
            "Connected via Seeker Connect (solana:devnet)"
        }
    }

    fun disconnectWallet() = viewModelScope.launch {
        runWalletOp {
            seekerConnect.disconnect()
            _uiState.update {
                it.copy(
                    walletProfile = null,
                    lastSignature = null,
                    lastTxSignature = null,
                    lastScanAttestationSig = null,
                )
            }
            "Wallet disconnected"
        }
    }

    fun signRiskAttestation(host: ComponentActivity, brief: TokenBrief) = host.lifecycleScope.launch {
        runWalletOp {
            val address = _uiState.value.walletAddress ?: run {
                val auth = seekerConnect.connect(host)
                auth.accounts.first().address
            }
            val payload = buildString {
                append("SeekerPulse Pre-Buy Risk Attestation\n")
                append("Token: ${brief.symbol} (${brief.mint})\n")
                append("Risk Score: ${brief.riskReport.score}/100 (${brief.riskReport.level.label})\n")
                append("Price: ${Formatters.formatUsdPrice(brief.priceUsd)} | Liq: ${Formatters.formatCompactUsd(brief.totalReserveUsd)}\n")
                append("Source: CoinGecko API + Solana RPC\n")
                append("Timestamp: ${System.currentTimeMillis()}")
            }
            val sigBytes = seekerConnect.signMessages(
                host,
                listOf(address),
                listOf(payload.encodeToByteArray()),
            ).single()
            val sigBase58 = Base58.encodeToString(sigBytes)
            _uiState.update { it.copy(lastScanAttestationSig = sigBase58, lastSignature = sigBase58) }
            "Signed Risk Attestation (${Formatters.shortenAddress(sigBase58, 6, 6)})"
        }
    }

    fun signPaymentReceipt(host: ComponentActivity) = host.lifecycleScope.launch {
        runWalletOp {
            val address = _uiState.value.walletAddress ?: run {
                val auth = seekerConnect.connect(host)
                auth.accounts.first().address
            }
            val state = _uiState.value
            val cryptoAmount = state.computedCheckoutCryptoAmount() ?: 0.0
            val message = buildString {
                append("SeekerPulse Tap & Pay Receipt\n")
                append("Merchant/Wallet: $address\n")
                append("Fiat: ${state.fiatAmountInput} ${state.selectedFiat.code}\n")
                append("Settlement: ${Formatters.formatTokenAmount(cryptoAmount, state.selectedAsset.symbol)}\n")
                append("Memo: ${state.checkoutMemo}\n")
                append("Rates: CoinGecko API\n")
                append("TS: ${System.currentTimeMillis()}")
            }
            val sigBytes = seekerConnect.signMessages(
                host,
                listOf(address),
                listOf(message.encodeToByteArray()),
            ).single()
            val sigBase58 = Base58.encodeToString(sigBytes)
            _uiState.update { it.copy(lastSignature = sigBase58) }
            "Signed Payment Receipt: ${Formatters.shortenAddress(sigBase58, 6, 6)}"
        }
    }

    fun sendDevnetDemoTransaction(
        host: ComponentActivity,
        recipientOverride: String? = null,
        lamports: Long = 1_000_000L, // 0.001 SOL safely on Devnet
        memoOverride: String? = null,
    ) = host.lifecycleScope.launch {
        runWalletOp {
            val address = _uiState.value.walletAddress ?: run {
                val auth = seekerConnect.connect(host)
                auth.accounts.first().address
            }
            val recipient = recipientOverride?.takeIf { SolanaTxBuilder.isValidSolanaAddress(it) } ?: address
            val memo = memoOverride?.takeIf { it.isNotBlank() }
                ?: "SeekerPulse:${_uiState.value.checkoutMemo.take(48)}"

            val recentBlockhash = solanaRpc.fetchDevnetLatestBlockhash()
            val unsignedTx = SolanaTxBuilder.buildSystemTransferTx(
                fromAddress = address,
                toAddress = recipient,
                lamports = lamports,
                recentBlockhash = recentBlockhash,
                memo = memo,
            )

            val supportsSignAndSend =
                seekerConnect.authorization.value?.capabilities?.supportsSignAndSendTransactions != false

            val txSignature = if (supportsSignAndSend) {
                try {
                    val sigBytes = seekerConnect.signAndSendTransactions(
                        host,
                        listOf(unsignedTx),
                        SeekerSignAndSendOptions(commitment = "confirmed"),
                    ).single()
                    Base58.encodeToString(sigBytes)
                } catch (e: SeekerConnectException) {
                    if (e.code != SeekerConnectException.Code.WALLET_ERROR) throw e
                    val signedTx = seekerConnect.signTransactions(host, listOf(unsignedTx)).single()
                    solanaRpc.sendDevnetSignedTransaction(signedTx)
                }
            } else {
                val signedTx = seekerConnect.signTransactions(host, listOf(unsignedTx)).single()
                solanaRpc.sendDevnetSignedTransaction(signedTx)
            }

            _uiState.update { it.copy(lastTxSignature = txSignature) }
            refreshWalletProfile(address)
            "Devnet Tx Submitted: ${Formatters.shortenAddress(txSignature, 8, 8)}"
        }
    }

    private suspend fun runWalletOp(block: suspend () -> String) {
        _uiState.update { it.copy(walletBusy = true, walletStatusMessage = null) }
        try {
            val resultMessage = block()
            _uiState.update {
                it.copy(
                    walletBusy = false,
                    walletStatusMessage = resultMessage,
                    bannerNotice = resultMessage,
                )
            }
        } catch (e: SeekerConnectException) {
            val err = "Wallet error: ${e.code} ${e.message.orEmpty()}".trim()
            _uiState.update {
                it.copy(
                    walletBusy = false,
                    walletStatusMessage = err,
                    bannerNotice = err,
                )
            }
        } catch (e: Exception) {
            val err = e.message ?: "Wallet operation failed"
            _uiState.update {
                it.copy(
                    walletBusy = false,
                    walletStatusMessage = err,
                    bannerNotice = err,
                )
            }
        }
    }
}
