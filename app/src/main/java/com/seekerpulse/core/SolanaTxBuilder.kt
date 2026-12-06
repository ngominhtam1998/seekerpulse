package com.seekerpulse.core

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin Solana Base58 codec and legacy wire-format transaction serializer.
 * Builds unsigned transactions with empty 64-byte signature slots ready for
 * Solana Mobile Wallet Adapter / Seeker Connect `signAndSendTransactions` or `signTransactions`.
 */
object SolanaTxBuilder {
    const val SYSTEM_PROGRAM_ID = "11111111111111111111111111111111"
    const val MEMO_PROGRAM_ID = "MemoSq4gqABAXKb96qnH8TysNcWxMyWCqXgDLGmfcHr"
    const val TOKEN_PROGRAM_ID = "TokenkegQfeZyiNwAJbNbGKPFXCWuBvf9Ss623VQ5DA"
    const val TOKEN_2022_PROGRAM_ID = "TokenzQdBNbLqP5VEhdkAS6EPFLC1PHnBqCXEpPxuEb"

    private const val ALPHABET = "123456789ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz"
    private val INDEXES = IntArray(128) { -1 }.apply {
        ALPHABET.forEachIndexed { i, c -> this[c.code] = i }
    }

    fun isValidSolanaAddress(value: String): Boolean {
        val trimmed = value.trim()
        if (trimmed.length !in 32..44) return false
        return try {
            decodeBase58(trimmed).size == 32
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun decodeBase58(input: String): ByteArray {
        if (input.isEmpty()) return ByteArray(0)
        val input58 = ByteArray(input.length)
        for (i in input.indices) {
            val c = input[i]
            val digit = if (c.code < 128) INDEXES[c.code] else -1
            if (digit < 0) {
                throw IllegalArgumentException("Invalid Base58 character '$c' at index $i")
            }
            input58[i] = digit.toByte()
        }
        var zeros = 0
        while (zeros < input58.size && input58[zeros].toInt() == 0) {
            zeros++
        }
        val decoded = ByteArray(input.length)
        var outputStart = decoded.size
        var inputStart = zeros
        while (inputStart < input58.size) {
            var remainder = 0
            for (i in inputStart until input58.size) {
                val digit = input58[i].toInt() and 0xFF
                val temp = remainder * 58 + digit
                input58[i] = (temp / 256).toByte()
                remainder = temp % 256
            }
            decoded[--outputStart] = remainder.toByte()
            if (input58[inputStart].toInt() == 0) {
                inputStart++
            }
        }
        while (outputStart < decoded.size && decoded[outputStart].toInt() == 0) {
            outputStart++
        }
        return decoded.copyOfRange(outputStart - zeros, decoded.size)
    }

    fun encodeBase58(input: ByteArray): String {
        if (input.isEmpty()) return ""
        val copy = input.copyOf()
        var zeros = 0
        while (zeros < copy.size && copy[zeros].toInt() == 0) {
            zeros++
        }
        val encoded = CharArray(copy.size * 2)
        var outputStart = encoded.size
        var inputStart = zeros
        while (inputStart < copy.size) {
            var remainder = 0
            for (i in inputStart until copy.size) {
                val digit = copy[i].toInt() and 0xFF
                val temp = remainder * 256 + digit
                copy[i] = (temp / 58).toByte()
                remainder = temp % 58
            }
            encoded[--outputStart] = ALPHABET[remainder]
            if (copy[inputStart].toInt() == 0) {
                inputStart++
            }
        }
        while (outputStart < encoded.size && encoded[outputStart] == ALPHABET[0]) {
            outputStart++
        }
        repeat(zeros) {
            encoded[--outputStart] = ALPHABET[0]
        }
        return String(encoded, outputStart, encoded.size - outputStart)
    }

    fun encodeCompactU16(value: Int): ByteArray {
        require(value in 0..0xFFFF) { "compact-u16 out of range: $value" }
        val out = ByteArrayOutputStream(3)
        var remaining = value
        while (true) {
            var elem = remaining and 0x7F
            remaining = remaining ushr 7
            if (remaining == 0) {
                out.write(elem)
                break
            } else {
                elem = elem or 0x80
                out.write(elem)
            }
        }
        return out.toByteArray()
    }

    /**
     * Builds a Solana legacy wire-format transaction containing a SystemProgram::Transfer
     * instruction and an optional SPL Memo v2 instruction.
     */
    fun buildSystemTransferTx(
        fromAddress: String,
        toAddress: String,
        lamports: Long,
        recentBlockhash: String,
        memo: String? = null,
    ): ByteArray {
        require(lamports >= 0L) { "lamports must be non-negative" }
        val fromKey = decodeBase58(fromAddress).also {
            require(it.size == 32) { "fromAddress must decode to 32 bytes" }
        }
        val toKey = decodeBase58(toAddress).also {
            require(it.size == 32) { "toAddress must decode to 32 bytes" }
        }
        val blockhashBytes = decodeBase58(recentBlockhash).also {
            require(it.size == 32) { "recentBlockhash must decode to 32 bytes" }
        }
        val systemKey = decodeBase58(SYSTEM_PROGRAM_ID)
        val memoBytes = memo?.trim()?.takeIf { it.isNotEmpty() }?.encodeToByteArray()
        val memoProgramKey = if (memoBytes != null) decodeBase58(MEMO_PROGRAM_ID) else null

        val sameAccount = fromKey.contentEquals(toKey)

        // Account keys ordered by Solana legacy spec:
        // [0] feePayer (signer, writable)
        // [1] recipient (non-signer, writable) -- omitted if self-transfer
        // [...] readonly unsigned programs (SystemProgram, optional MemoProgram)
        val accountKeys = mutableListOf<ByteArray>()
        accountKeys.add(fromKey)
        val toIndex = if (sameAccount) {
            0
        } else {
            accountKeys.add(toKey)
            1
        }
        val systemProgramIndex = accountKeys.size
        accountKeys.add(systemKey)
        val memoProgramIndex = if (memoProgramKey != null) {
            val idx = accountKeys.size
            accountKeys.add(memoProgramKey)
            idx
        } else {
            -1
        }

        val numRequiredSignatures = 1
        val numReadonlySignedAccounts = 0
        val numReadonlyUnsignedAccounts = if (memoProgramKey != null) 2 else 1

        val message = ByteArrayOutputStream()
        // Message header
        message.write(numRequiredSignatures)
        message.write(numReadonlySignedAccounts)
        message.write(numReadonlyUnsignedAccounts)

        // Account keys
        message.write(encodeCompactU16(accountKeys.size))
        for (key in accountKeys) {
            message.write(key)
        }

        // Recent blockhash
        message.write(blockhashBytes)

        // Compiled instructions
        val instructionCount = if (memoBytes != null) 2 else 1
        message.write(encodeCompactU16(instructionCount))

        // Instruction 1: SystemProgram::Transfer (u32 LE opcode=2 + u64 LE lamports)
        val transferData = ByteBuffer.allocate(12)
            .order(ByteOrder.LITTLE_ENDIAN)
            .putInt(2)
            .putLong(lamports)
            .array()
        message.write(systemProgramIndex)
        message.write(encodeCompactU16(2))
        message.write(0) // from
        message.write(toIndex) // to
        message.write(encodeCompactU16(transferData.size))
        message.write(transferData)

        // Instruction 2 (optional): SPL Memo v2
        if (memoBytes != null && memoProgramIndex >= 0) {
            message.write(memoProgramIndex)
            message.write(encodeCompactU16(1))
            message.write(0) // signer references fee payer
            message.write(encodeCompactU16(memoBytes.size))
            message.write(memoBytes)
        }

        // Wire transaction: compact-u16(1) + 64-byte empty signature slot + serialized message
        val tx = ByteArrayOutputStream()
        tx.write(encodeCompactU16(1))
        tx.write(ByteArray(64))
        tx.write(message.toByteArray())
        return tx.toByteArray()
    }
}
