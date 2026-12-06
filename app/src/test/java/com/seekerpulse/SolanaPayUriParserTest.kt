package com.seekerpulse

import com.seekerpulse.core.ScannedTarget
import com.seekerpulse.core.SolanaPayUriParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SolanaPayUriParserTest {

    private val bonkMint = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    private val jupMint = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"
    private val recipient = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"

    @Test
    fun parsesRawSolanaBase58Mint() {
        val result = SolanaPayUriParser.parse("  $bonkMint  ")
        assertTrue(result is ScannedTarget.TokenMint)
        assertEquals(bonkMint, (result as ScannedTarget.TokenMint).mint)
    }

    @Test
    fun parsesFullSolanaPayUriWithSplTokenAndMemo() {
        val uri = "solana:$recipient?amount=2.5&spl-token=$bonkMint&label=Seeker%20Cafe&message=Coffee%20Order&memo=order-42"
        val result = SolanaPayUriParser.parse(uri)
        assertTrue(result is ScannedTarget.PaymentRequest)
        val req = (result as ScannedTarget.PaymentRequest).request
        assertEquals(recipient, req.recipient)
        assertEquals(2.5, req.amount!!, 1e-9)
        assertEquals(bonkMint, req.splTokenMint)
        assertEquals("Seeker Cafe", req.label)
        assertEquals("Coffee Order", req.message)
        assertEquals("order-42", req.memo)
    }

    @Test
    fun parsesExplorerAndGeckoTerminalUrls() {
        val solscan = SolanaPayUriParser.parse("https://solscan.io/token/$jupMint")
        assertTrue(solscan is ScannedTarget.TokenMint)
        assertEquals(jupMint, (solscan as ScannedTarget.TokenMint).mint)

        val gecko = SolanaPayUriParser.parse("https://www.geckoterminal.com/solana/tokens/$bonkMint")
        assertTrue(gecko is ScannedTarget.TokenMint)
        assertEquals(bonkMint, (gecko as ScannedTarget.TokenMint).mint)
    }

    @Test
    fun rejectsMalformedAddressesAndInvalidSplToken() {
        assertTrue(SolanaPayUriParser.parse("") is ScannedTarget.Invalid)
        assertTrue(SolanaPayUriParser.parse("not-a-solana-address") is ScannedTarget.Invalid)
        assertTrue(SolanaPayUriParser.parse("https://example.com/no-mint-here") is ScannedTarget.Invalid)
        assertTrue(SolanaPayUriParser.parse("solana:$recipient?spl-token=badmint") is ScannedTarget.Invalid)
    }

    @Test
    fun buildsAndRoundTripsSolanaPayUri() {
        val built = SolanaPayUriParser.buildSolanaPayUri(
            recipient = recipient,
            amount = 0.125,
            splTokenMint = null,
            label = "SeekerPulse POS",
            message = "10 USD via CoinGecko",
            memo = "receipt-99",
        )
        assertTrue(built.startsWith("solana:$recipient?"))
        val parsed = SolanaPayUriParser.parse(built) as ScannedTarget.PaymentRequest
        assertEquals(recipient, parsed.request.recipient)
        assertEquals(0.125, parsed.request.amount!!, 1e-9)
        assertNull(parsed.request.splTokenMint)
        assertEquals("SeekerPulse POS", parsed.request.label)
        assertEquals("receipt-99", parsed.request.memo)
    }

    @Test
    fun buildsMinimalRecipientOnlyUri() {
        val built = SolanaPayUriParser.buildSolanaPayUri(recipient = recipient)
        assertEquals("solana:$recipient", built)
    }
}
