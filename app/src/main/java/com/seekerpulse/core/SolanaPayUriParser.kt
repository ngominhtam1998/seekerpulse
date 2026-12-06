package com.seekerpulse.core

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Pure-Kotlin parser and builder for Solana Pay URIs, raw Base58 mints,
 * and common Solana block-explorer / analytics URLs.
 */
object SolanaPayUriParser {

    private val explorerPathRegex = Regex(
        pattern = "(?:token|tokens|address|account|coin|solana)/([1-9A-HJ-NP-Za-km-z]{32,44})",
        option = RegexOption.IGNORE_CASE,
    )

    fun parse(rawInput: String): ScannedTarget {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return ScannedTarget.Invalid(rawInput, "Empty QR or input")
        }

        if (trimmed.startsWith("solana:", ignoreCase = true)) {
            return parseSolanaPayUri(trimmed)
        }

        if (SolanaTxBuilder.isValidSolanaAddress(trimmed)) {
            return ScannedTarget.TokenMint(trimmed, "Raw Solana Base58 Mint")
        }

        if (trimmed.startsWith("http://", ignoreCase = true) || trimmed.startsWith("https://", ignoreCase = true)) {
            val match = explorerPathRegex.findAll(trimmed)
                .map { it.groupValues[1] }
                .firstOrNull { SolanaTxBuilder.isValidSolanaAddress(it) }
            if (match != null) {
                return ScannedTarget.TokenMint(match, "Explorer / DEX Link")
            }
            return ScannedTarget.Invalid(trimmed, "URL does not contain a valid Solana mint address")
        }

        return ScannedTarget.Invalid(trimmed, "Not a valid Solana mint address or Solana Pay URI")
    }

    private fun parseSolanaPayUri(uri: String): ScannedTarget {
        val body = uri.substringAfter(":", "")
        if (body.isEmpty()) {
            return ScannedTarget.Invalid(uri, "Missing Solana Pay recipient")
        }

        val qIdx = body.indexOf('?')
        val recipient = (if (qIdx >= 0) body.substring(0, qIdx) else body).trim()
        if (!SolanaTxBuilder.isValidSolanaAddress(recipient)) {
            return ScannedTarget.Invalid(uri, "Invalid recipient Base58 address")
        }

        val params = mutableMapOf<String, String>()
        if (qIdx >= 0 && qIdx + 1 < body.length) {
            val query = body.substring(qIdx + 1)
            for (pair in query.split('&')) {
                if (pair.isEmpty()) continue
                val eq = pair.indexOf('=')
                val key = decodeComponent(if (eq >= 0) pair.substring(0, eq) else pair).lowercase()
                val value = if (eq >= 0) decodeComponent(pair.substring(eq + 1)) else ""
                if (key.isNotEmpty() && value.isNotEmpty()) {
                    params[key] = value
                }
            }
        }

        val amount = params["amount"]?.toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
        val splToken = params["spl-token"]?.takeIf { SolanaTxBuilder.isValidSolanaAddress(it) }
        if (params.containsKey("spl-token") && splToken == null) {
            return ScannedTarget.Invalid(uri, "Invalid spl-token mint address in Solana Pay URI")
        }

        val request = SolanaPayRequest(
            recipient = recipient,
            amount = amount,
            splTokenMint = splToken,
            label = params["label"],
            message = params["message"],
            memo = params["memo"],
            rawUri = uri,
        )
        return ScannedTarget.PaymentRequest(request)
    }

    fun buildSolanaPayUri(
        recipient: String,
        amount: Double? = null,
        splTokenMint: String? = null,
        label: String? = null,
        message: String? = null,
        memo: String? = null,
    ): String {
        require(SolanaTxBuilder.isValidSolanaAddress(recipient)) { "Invalid recipient address" }
        val queryParts = mutableListOf<String>()
        if (amount != null && amount > 0.0 && amount.isFinite()) {
            val formatted = String.format(java.util.Locale.US, "%.9f", amount)
                .trimEnd('0')
                .trimEnd('.')
            queryParts.add("amount=$formatted")
        }
        if (!splTokenMint.isNullOrBlank()) {
            require(SolanaTxBuilder.isValidSolanaAddress(splTokenMint)) { "Invalid SPL mint" }
            queryParts.add("spl-token=${encodeComponent(splTokenMint.trim())}")
        }
        if (!label.isNullOrBlank()) {
            queryParts.add("label=${encodeComponent(label.trim())}")
        }
        if (!message.isNullOrBlank()) {
            queryParts.add("message=${encodeComponent(message.trim())}")
        }
        if (!memo.isNullOrBlank()) {
            queryParts.add("memo=${encodeComponent(memo.trim())}")
        }
        return if (queryParts.isEmpty()) {
            "solana:${recipient.trim()}"
        } else {
            "solana:${recipient.trim()}?${queryParts.joinToString("&")}"
        }
    }

    private fun encodeComponent(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")

    private fun decodeComponent(value: String): String =
        try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }
}
