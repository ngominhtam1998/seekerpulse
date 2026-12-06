# SeekerPulse

> **Live 2:16 Demo Video (Android 15 Emulator + Solana Mobile Fake Wallet):** https://youtu.be/KFpyOjzvplw

**Phone-only native Android & Solana Seeker radar, QR pre-buy risk scanner, background WorkManager alerts, and NFC Tap & Pay POS â€” powered by CoinGecko API & Solana Mobile Seeker Connect.**

> **Data powered by CoinGecko API** (CoinGecko Simple Price API + GeckoTerminal Solana On-Chain DEX API). Zero API keys are embedded anywhere in the APK or repository.

[![Installable APK v1.0.0](https://img.shields.io/badge/Download%20APK-v1.0.0%20(3.39%20MB)-14F195?style=for-the-badge)](https://github.com/ngominhtam1998/seekerpulse/releases/download/v1.0.0/SeekerPulse-v1.0.0.apk)
[![Live Landing & Asset Links](https://img.shields.io/badge/GitHub%20Pages-Live%20Site-101624?style=for-the-badge)](https://ngominhtam1998.github.io/seekerpulse/)
[![Solana Mobile](https://img.shields.io/badge/Solana%20Mobile-Seeker%20Connect%200.2.0-9945FF?style=for-the-badge)](https://docs.solanamobile.com/)
[![Kotlin Compose](https://img.shields.io/badge/Kotlin-2.4.10%20%7C%20Jetpack%20Compose-0B101B?style=for-the-badge)](https://developer.android.com/compose)

- **Installable Signed Release APK (`3.39 MB`, V2-signed, Zero API Keys):** [Download `SeekerPulse-v1.0.0.apk`](https://github.com/ngominhtam1998/seekerpulse/releases/download/v1.0.0/SeekerPulse-v1.0.0.apk)
- **Verified Web Identity & Android Digital Asset Links:** [https://ngominhtam1998.github.io/seekerpulse/](https://ngominhtam1998.github.io/seekerpulse/) (`/.well-known/assetlinks.json`)
- **Full 1080p Demo Video:** Attached to [Release `v1.0.0`](https://github.com/ngominhtam1998/seekerpulse/releases/tag/v1.0.0) (`seekerpulse_demo_1080p.mp4`)

---

## Verified Live Android 15 Screenshots

Captured directly from the signed `SeekerPulse-v1.0.0.apk` running on Android 15 with live CoinGecko API feeds, live Solana Mainnet RPC authority checks, native WorkManager push notifications, and Solana Mobile Fake Wallet Devnet MWA signing:

| 1. Pulse Long-Tail Radar & Widget Pin | 2. Pre-Buy Risk Audit (Mainnet RPC) | 3. Live Android 15 WorkManager Push | 4. Seeker Connect MWA Signature & POS |
| :---: | :---: | :---: | :---: |
| ![Pulse Radar](media/screen_01_pulse.png) | ![Scan BONK](media/screen_02_scan.png) | ![WorkManager Alert](media/screen_03b_alert_fired.png) | ![MWA Signed Receipt](media/screen_05_signed.png) |
| 14 live CoinGecko pools (`CLAUDIA SAFE 90`, `ZEREBRO SAFE 100`) + 1-tap launcher widget pin | `BONK SAFE 100`, live Solana Mainnet RPC `MINT AUTH REVOKED` & `FREEZE AUTH REVOKED` | Authentic Android 15 heads-up notification fired by `PriceAlertWorker` on live CoinGecko data | Connected `sVRyXdZmâ€¦BDUzLEGN` Devnet MWA + live Base58 Ed25519 signature `DZUxFe...1Zmfoh` |

Additional verified captures in [`media/`](media/): [`screen_04b_fakewallet_0.png`](media/screen_04b_fakewallet_0.png) (Solana Mobile Fake Wallet MWA authorization) and [`screen_06_tappay_qr.png`](media/screen_06_tappay_qr.png) (live multi-fiat CoinGecko Solana Pay QR `0.170853 SOL`).

---

## Why This Only Makes Sense on a Phone

SeekerPulse is built from the ground up around **4 native Android hardware and OS surfaces** that a web dashboard cannot replicate:

1. **Android Home-Screen AppWidget (`Pulse` Tab)** â€” Live Solana long-tail trending pools from CoinGecko/GeckoTerminal with deterministic `0â€“100` Rug-Risk scores (`SAFE` / `CAUTION` / `HIGH RISK`) and 1-tap `AppWidgetManager.requestPinAppWidget(...)` pinning that displays your connected wallet SOL balance and top 3 watched long-tail tokens directly on your launcher.
2. **Native CameraX + ZXing QR Pre-Buy Risk Scanner (`Scan` Tab)** â€” Point your phone camera at any Solana token mint QR, explorer link, or `solana:` Solana Pay QR to instantly pull CoinGecko pool liquidity/wash-volume metrics alongside a live **Solana Mainnet RPC `getAccountInfo(jsonParsed)` audit** of **Mint Authority**, **Freeze Authority**, and **Token-2022** status, then sign an Ed25519 **Pre-Buy Risk Attestation** via Seeker Connect.
3. **Android `WorkManager` Background Monitors + System Push Notifications (`Alerts` Tab)** â€” Configure persistent Price-Above, Price-Below, or Liquidity-Drop alerts on any Solana token mint. A real `PeriodicWorkRequest` (`PriceAlertWorker`) polls live CoinGecko/GeckoTerminal prices in the background (with an instant `OneTimeWorkRequest` **"Run Alert Check Now"** + **"1-Tap Live Test Alert"** for immediate verification) and fires native Android system notifications with deep links straight back into the token's risk brief.
4. **NFC NDEF Tap & Pay POS + Multi-Fiat QR Checkout (`Tap & Pay` Tab)** â€” Enter any local fiat amount (`USD`, `VND`, `EUR`, `JPY`), choose a settlement asset (`SOL`, `USDC`, `BONK`, `JUP`) converted at live CoinGecko rates, render a crisp scannable `solana:...` QR code, read/write physical NTAG213/215 NFC tags via Android `NfcAdapter` foreground dispatch (gracefully degrading on devices/emulators without NFC), and sign receipts or broadcast **Devnet SOL + SPL Memo v2** transactions through Seeker Connect / MWA.

---

## How CoinGecko API is Used

SeekerPulse integrates live CoinGecko market & on-chain data across all four mobile workflows with prominent **"Data powered by CoinGecko API"** attribution on every data screen and home-screen widget:

| Feature | CoinGecko / GeckoTerminal Endpoint | Purpose |
|---|---|---|
| **Pulse Long-Tail Radar & Home Widget** | `GET /api/v2/networks/solana/trending_pools?page=1&include=base_token,quote_token,dex` | Live Solana DEX trending pools, USD prices, 1h/24h changes, reserves, 24h volume, and 24h buy/sell order flow feeding `RugRiskEngine` and `SeekerPulseWidgetProvider`. |
| **Scan Pre-Buy Risk Brief & Alert Worker** | `GET /api/v2/networks/solana/tokens/{mint}?include=top_pools` | On-demand token analytics, FDV, total pool reserve depth, top DEX pool age, and 24h buy/sell breakdown merged with live Solana RPC authority checks. |
| **Tap & Pay Multi-Fiat POS** | `GET /api/v3/simple/price?ids=solana,usd-coin,bonk,jupiter-exchange-solana&vs_currencies=usd,vnd,eur,jpy&include_24hr_change=true` | Real-time fiat-to-crypto checkout conversion across `USD`, `VND`, `EUR`, and `JPY` into standard `solana:` Solana Pay URIs. |

### Zero API Keys in APK + Optional Cloudflare Worker Proxy

- **Zero secrets in client code:** No CoinGecko API keys exist in Kotlin source, `build.gradle.kts`, `strings.xml`, or the compiled APK.
- **Public default:** Out of the box, the app connects directly to CoinGecko and GeckoTerminal public endpoints with a 20-second in-memory rate-limit cache.
- **Bring-your-own Pro proxy (`proxy/worker.js`):** Deploy the included Cloudflare Worker proxy with `wrangler secret put COINGECKO_PRO_API_KEY` (server-side only), then open **Settings (gear icon)** inside SeekerPulse to paste your Worker URL (`https://<your-worker>.workers.dev`). See [`.env.example`](.env.example) and [`proxy/worker.js`](proxy/worker.js).

---

## How Solana Mobile is Used

- **Seeker Connect `0.2.0` (`com.solanamobile:seeker-connect` + `seeker-connect-compose`)** backed by **Mobile Wallet Adapter (`MwaSeekerLink`)** and persistent `SharedPreferencesAuthorizationCache` configured for `solana:devnet` with verified `DappIdentity("SeekerPulse", "https://ngominhtam1998.github.io/seekerpulse", "favicon.ico")`.
- **Official Branded Wallet UI:** Uses `SeekerConnectButton` and `SeekerConnectDialogs` plus live `walletAvailability()` detection (`CERTIFIED` Seeker Seed Vault wallet vs standard MWA wallet).
- **Real Cryptographic Message Signing (`signMessages`):** Signs timestamped **Pre-Buy Risk Attestations** (Tab 2) and **Multi-Fiat Payment Receipts** (Tab 4), displaying the returned Base58 Ed25519 signatures.
- **Real Wire-Format Solana Transaction Signing & Broadcast (`signAndSendTransactions` / `signTransactions`):** `SolanaTxBuilder` constructs authentic Solana legacy wire-format transactions containing a `SystemProgram::Transfer` instruction + optional `SPL Memo v2` (`MemoSq4gqABAXKb96qnH8TysNcWxMyWCqXgDLGmfcHr`) instruction using a live Devnet `getLatestBlockhash` from `https://api.devnet.solana.com`.
- **Seeker Genesis Token (SGT) & SKR Holder Detection:** Queries live SPL and Token-2022 (`TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb`) holdings for the connected wallet to surface Seeker Genesis / SKR holder status badges alongside Devnet SOL balances.
- **Solana dApp Store Ready:** Includes [`dapp-store/config.yaml`](dapp-store/config.yaml) and [`docs/.well-known/assetlinks.json`](docs/.well-known/assetlinks.json).

---

## What Was Built From 1 Dec Onwards

Everything in this repository was architected and implemented from scratch on **6 December 2026** following initial scaffold creation via `npx solana-mobile@latest create seekerpulse`:

- **Core Pure-Kotlin Engine (`com.seekerpulse.core`):** `Models.kt`, `SolanaPayUriParser.kt`, `RugRiskEngine.kt`, `AlertEvaluator.kt`, `SolanaTxBuilder.kt` (Base58 + compact-u16 + legacy SystemProgram/Memo serializer), and zero-reflection `CoinGeckoParser.kt`.
- **Android Hardware & OS Integrations:**
  - `SeekerPulseWidgetProvider` + `widget_seeker_pulse.xml` + 1-tap `requestPinAppWidget`
  - `CameraX` (`1.7.0`) + pure `ZXing` (`3.5.4`) YUV luminance QR decoder (`QrTools.kt`, zero Play Services required)
  - `WorkManager` (`2.12.0`) `PriceAlertWorker` + `AlertNotificationHelper` deep-link push notifications
  - `NfcSolanaPayHelper` foreground NDEF URI reader & writable NTAG213/215 Solana Pay tag writer
- **Data & RPC Layer:** `CoinGeckoRepository.kt`, `SolanaRpcRepository.kt` (Devnet wallet/tx + Mainnet read-only Mint/Freeze authority & SGT/SKR inspection), and `AppPrefsStore.kt`.
- **Obsidian Seeker UI:** 4-tab Jetpack Compose Material 3 experience (`PulseScreen`, `ScanScreen`, `AlertsScreen`, `TapPayScreen`, bespoke `SeekerIcons`, `MainViewModel`, `MainActivity`).
- **Automated Tests & Infrastructure:** 26 pure-JVM JUnit 4 unit tests across 5 test suites, Cloudflare Worker proxy (`proxy/worker.js`), Solana dApp Store manifest (`dapp-store/config.yaml`), and GitHub Pages landing + Asset Links (`docs/`).

---

## Setup & Build Instructions

### Prerequisites
- JDK 17+ (JDK 21 supported)
- Android SDK (API 37 platform + Build-Tools)
- Optional: Android Emulator or Solana Seeker device with an MWA-compatible wallet (e.g., Seed Vault Wallet, Phantom, Solflare, or Solana Mobile FakeWallet for Devnet testing)

### 1. Clone & Configure Optional Proxy
```bash
git clone https://github.com/ngominhtam1998/seekerpulse.git
cd seekerpulse
cp .env.example .env # Optional â€” only needed if deploying proxy/worker.js
```

### 2. Run Pure-JVM Unit Tests
```bash
./gradlew testDebugUnitTest
```

### 3. Build Debug / Release APK
```bash
./gradlew assembleDebug
./gradlew assembleRelease
```
Release APK output: `app/build/outputs/apk/release/app-release.apk` (R8 minified & resource shrunk with full ProGuard keep rules in `app/proguard-rules.pro`).

### 4. Deploy Optional Zero-Key Cloudflare Worker Proxy
```bash
cd proxy
npx wrangler secret put COINGECKO_PRO_API_KEY
npx wrangler deploy
```
Then open **SeekerPulse â†’ Settings (gear icon)** and enter your deployed Worker URL.

---

## Project Structure

```text
seekerpulse/
â”œâ”€â”€ app/src/main/java/com/seekerpulse/
â”‚   â”œâ”€â”€ core/          # Pure-Kotlin models, RugRiskEngine, SolanaPayUriParser, SolanaTxBuilder, AlertEvaluator, CoinGeckoParser
â”‚   â”œâ”€â”€ data/          # CoinGeckoRepository, SolanaRpcRepository, AppPrefsStore
â”‚   â”œâ”€â”€ alerts/        # PriceAlertWorker (WorkManager), AlertNotificationHelper
â”‚   â”œâ”€â”€ hardware/      # QrTools (ZXing encode + CameraX YUV decode), NfcSolanaPayHelper
â”‚   â”œâ”€â”€ widget/        # SeekerPulseWidgetProvider (AppWidgetProvider + pin helper)
â”‚   â”œâ”€â”€ ui/            # Seeker Obsidian theme, bespoke SeekerIcons, Pulse/Scan/Alerts/TapPay Compose screens
â”‚   â”œâ”€â”€ MainViewModel.kt
â”‚   â””â”€â”€ MainActivity.kt
â”œâ”€â”€ app/src/test/java/com/seekerpulse/  # 5 JUnit 4 test suites (26 unit tests)
â”œâ”€â”€ proxy/             # Cloudflare Worker zero-key CoinGecko proxy (worker.js + wrangler.toml)
â”œâ”€â”€ dapp-store/        # Solana dApp Store manifest template (config.yaml)
â”œâ”€â”€ docs/              # Digital Asset Links (.well-known/assetlinks.json) + landing page (index.html)
â””â”€â”€ .env.example       # Safe placeholder environment template
```

---

## Attribution & License

- **Market & On-Chain DEX Data:** Data powered by [CoinGecko API](https://www.coingecko.com/en/api) & [GeckoTerminal](https://www.geckoterminal.com/).
- **License:** [MIT](LICENSE)
