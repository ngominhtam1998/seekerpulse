package com.seekerpulse

import com.seekerpulse.core.SolanaTxBuilder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class SolanaTxBuilderTest {

    private val fromAddr = "Ho5vmods3ZvjAegHJ8mZTnDa1zbp2Rw4HDNy8Ni2bjfU"
    private val toAddr = "DezXAZ8z7PnrnRJjz3wXBoRgixCa6xjnB7YaB1pPB263"
    private val blockhash = "JUPyiwrYJFskUPiHa7hkeR8VUtAeFoSYbKedZNsDvCN"

    @Test
    fun base58RoundTripsIncludingLeadingZeroBytes() {
        val systemBytes = SolanaTxBuilder.decodeBase58(SolanaTxBuilder.SYSTEM_PROGRAM_ID)
        assertEquals(32, systemBytes.size)
        assertTrue(systemBytes.all { it == 0.toByte() })
        assertEquals(SolanaTxBuilder.SYSTEM_PROGRAM_ID, SolanaTxBuilder.encodeBase58(systemBytes))

        val decoded = SolanaTxBuilder.decodeBase58(fromAddr)
        assertEquals(32, decoded.size)
        assertEquals(fromAddr, SolanaTxBuilder.encodeBase58(decoded))
    }

    @Test
    fun validatesSolanaAddressesAccurately() {
        assertTrue(SolanaTxBuilder.isValidSolanaAddress(fromAddr))
        assertTrue(SolanaTxBuilder.isValidSolanaAddress(SolanaTxBuilder.SYSTEM_PROGRAM_ID))
        assertFalse(SolanaTxBuilder.isValidSolanaAddress("0OIl_invalid_chars"))
        assertFalse(SolanaTxBuilder.isValidSolanaAddress("short"))
    }

    @Test
    fun encodesCompactU16PerSolanaSpec() {
        assertArrayEquals(byteArrayOf(0x00), SolanaTxBuilder.encodeCompactU16(0))
        assertArrayEquals(byteArrayOf(0x7F), SolanaTxBuilder.encodeCompactU16(127))
        assertArrayEquals(byteArrayOf(0x80.toByte(), 0x01), SolanaTxBuilder.encodeCompactU16(128))
        assertArrayEquals(byteArrayOf(0x80.toByte(), 0x80.toByte(), 0x01), SolanaTxBuilder.encodeCompactU16(16384))
    }

    @Test
    fun buildsValidTwoAccountSystemTransferWireTransaction() {
        val lamports = 1_000_000L
        val tx = SolanaTxBuilder.buildSystemTransferTx(
            fromAddress = fromAddr,
            toAddress = toAddr,
            lamports = lamports,
            recentBlockhash = blockhash,
            memo = null,
        )
        // Byte 0 = 1 signature slot, bytes 1..64 = 64 zero bytes
        assertEquals(1, tx[0].toInt())
        for (i in 1..64) {
            assertEquals("Signature byte $i must be zero", 0, tx[i].toInt())
        }
        // Message header starts at offset 65: [1 req sig, 0 ro signed, 1 ro unsigned]
        assertEquals(1, tx[65].toInt())
        assertEquals(0, tx[66].toInt())
        assertEquals(1, tx[67].toInt())
        // Account count = 3 (from, to, systemProgram)
        assertEquals(3, tx[68].toInt())

        // Verify SystemProgram transfer opcode (2) + lamports LE at end of tx
        val dataStart = tx.size - 12
        val buf = ByteBuffer.wrap(tx, dataStart, 12).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals(2, buf.int)
        assertEquals(lamports, buf.long)
    }

    @Test
    fun deduplicatesAccountKeysOnSelfTransferWithMemo() {
        val memo = "SeekerPulse:Test"
        val tx = SolanaTxBuilder.buildSystemTransferTx(
            fromAddress = fromAddr,
            toAddress = fromAddr,
            lamports = 500_000L,
            recentBlockhash = blockhash,
            memo = memo,
        )
        // Header: 1 signer, 0 ro signed, 2 ro unsigned (SystemProgram + MemoProgram)
        assertEquals(1, tx[65].toInt())
        assertEquals(0, tx[66].toInt())
        assertEquals(2, tx[67].toInt())
        // Account count = 3 (feePayer/self, SystemProgram, MemoProgram)
        assertEquals(3, tx[68].toInt())
        // Memo UTF-8 bytes appear at the tail of the serialized wire tx
        val tail = String(tx.copyOfRange(tx.size - memo.length, tx.size), Charsets.UTF_8)
        assertEquals(memo, tail)
    }
}
