package com.seekerpulse.data

import android.util.Base64
import com.seekerpulse.core.CoinGeckoParser
import com.seekerpulse.core.SolanaTxBuilder
import com.seekerpulse.core.TokenRpcAudit
import com.seekerpulse.core.WalletOnChainProfile
import com.seekerpulse.core.WalletTokenHolding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Direct Solana JSON-RPC 2.0 client.
 * - Uses Devnet for connected wallet balances, blockhashes, and safe transaction broadcasting.
 * - Uses Mainnet read-only `getAccountInfo(jsonParsed)` to verify live Mint/Freeze authorities
 *   on CoinGecko-indexed Solana tokens and check Seeker Genesis Token / SKR holdings.
 */
class SolanaRpcRepository {

    suspend fun fetchWalletProfile(address: String): WalletOnChainProfile = withContext(Dispatchers.IO) {
        val solBalance = runCatching {
            val resp = rpcPost(
                DEVNET_RPC,
                method = "getBalance",
                params = JSONArray().put(address),
            )
            CoinGeckoParser.parseSolanaRpcBalanceSol(resp)
        }.getOrDefault(0.0)

        val devnetSpl = fetchTokenHoldings(DEVNET_RPC, address, SolanaTxBuilder.TOKEN_PROGRAM_ID, isToken2022 = false)
        val devnetT22 = fetchTokenHoldings(DEVNET_RPC, address, SolanaTxBuilder.TOKEN_2022_PROGRAM_ID, isToken2022 = true)

        // Read-only Mainnet Token-2022 / SPL check so real Seeker Genesis / SKR holders are recognized
        val mainnetT22 = runCatching {
            fetchTokenHoldings(MAINNET_RPC, address, SolanaTxBuilder.TOKEN_2022_PROGRAM_ID, isToken2022 = true)
        }.getOrDefault(emptyList())
        val mainnetSpl = runCatching {
            fetchTokenHoldings(MAINNET_RPC, address, SolanaTxBuilder.TOKEN_PROGRAM_ID, isToken2022 = false)
        }.getOrDefault(emptyList())

        val allHoldings = devnetSpl + devnetT22
        val allForGenesisCheck = allHoldings + mainnetSpl + mainnetT22

        val hasSkr = allForGenesisCheck.any { it.mint == SKR_MINT_MAINNET && it.uiAmount > 0.0 }
        // Seeker Genesis Token (SGT) is a non-fungible Token-2022 mint (decimals=0, amount=1)
        val hasSgt = allForGenesisCheck.any {
            it.mint == SEEKER_GENESIS_GROUP_MINT ||
                (it.isToken2022 && it.decimals == 0 && it.uiAmount >= 1.0 && mainnetT22.contains(it))
        }

        WalletOnChainProfile(
            address = address,
            clusterLabel = "Solana Devnet",
            solBalance = solBalance,
            splTokenCount = allHoldings.size,
            hasSeekerGenesisToken = hasSgt,
            hasSkrToken = hasSkr,
            tokenPreview = allHoldings.take(5),
            lastUpdatedMs = System.currentTimeMillis(),
        )
    }

    suspend fun fetchTokenMintAudit(mint: String): TokenRpcAudit? = withContext(Dispatchers.IO) {
        val mainnet = queryMintAudit(MAINNET_RPC, mint, "Solana Mainnet RPC")
        if (mainnet != null) return@withContext mainnet
        queryMintAudit(DEVNET_RPC, mint, "Solana Devnet RPC")
    }

    suspend fun fetchDevnetLatestBlockhash(): String = withContext(Dispatchers.IO) {
        val resp = rpcPost(
            DEVNET_RPC,
            method = "getLatestBlockhash",
            params = JSONArray().put(JSONObject().put("commitment", "confirmed")),
        )
        CoinGeckoParser.parseSolanaRpcLatestBlockhash(resp)
            ?: throw IOException("Failed to fetch recent Devnet blockhash from Solana RPC")
    }

    suspend fun sendDevnetSignedTransaction(signedTxBytes: ByteArray): String = withContext(Dispatchers.IO) {
        val encoded = Base64.encodeToString(signedTxBytes, Base64.NO_WRAP)
        val resp = rpcPost(
            DEVNET_RPC,
            method = "sendTransaction",
            params = JSONArray()
                .put(encoded)
                .put(
                    JSONObject()
                        .put("encoding", "base64")
                        .put("skipPreflight", false)
                        .put("preflightCommitment", "confirmed"),
                ),
        )
        val root = JSONObject(resp)
        val err = root.optJSONObject("error")
        if (err != null) {
            throw IOException(err.optString("message", "Solana RPC rejected transaction"))
        }
        root.optString("result").takeIf { it.isNotBlank() }
            ?: throw IOException("Solana RPC did not return a transaction signature")
    }

    private fun queryMintAudit(rpcUrl: String, mint: String, label: String): TokenRpcAudit? {
        return runCatching {
            val resp = rpcPost(
                rpcUrl,
                method = "getAccountInfo",
                params = JSONArray()
                    .put(mint)
                    .put(JSONObject().put("encoding", "jsonParsed")),
            )
            CoinGeckoParser.parseSolanaRpcMintAudit(resp, label)
        }.getOrNull()
    }

    private fun fetchTokenHoldings(
        rpcUrl: String,
        owner: String,
        programId: String,
        isToken2022: Boolean,
    ): List<WalletTokenHolding> {
        return runCatching {
            val resp = rpcPost(
                rpcUrl,
                method = "getTokenAccountsByOwner",
                params = JSONArray()
                    .put(owner)
                    .put(JSONObject().put("programId", programId))
                    .put(JSONObject().put("encoding", "jsonParsed")),
            )
            CoinGeckoParser.parseSolanaRpcTokenAccounts(resp, isToken2022 = isToken2022)
        }.getOrDefault(emptyList())
    }

    private fun rpcPost(rpcUrl: String, method: String, params: JSONArray): String {
        val payload = JSONObject()
            .put("jsonrpc", "2.0")
            .put("id", 1)
            .put("method", method)
            .put("params", params)
            .toString()

        val conn = (URL(rpcUrl).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = TIMEOUT_MS
            readTimeout = TIMEOUT_MS
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("User-Agent", "SeekerPulse-Android/1.0")
        }
        try {
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IOException("Solana RPC HTTP $code: $body")
            }
            return body
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        const val DEVNET_RPC = "https://api.devnet.solana.com"
        const val MAINNET_RPC = "https://api.mainnet-beta.solana.com"
        const val SKR_MINT_MAINNET = "SKRbvo6Gf7GondiT3BbTfuRDPqLWei4j2Qy2NPGZhW3"
        const val SEEKER_GENESIS_GROUP_MINT = "GT22s89nU4iWFkNXj1Bw6uYhJJWDRPpShHt4Bk8f99Te"
        private const val TIMEOUT_MS = 10_000
    }
}
