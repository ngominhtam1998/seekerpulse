package com.seekerpulse.hardware

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.nfc.NdefMessage
import android.nfc.NdefRecord
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable
import android.os.Build

enum class NfcHardwareState(val label: String) {
    READY("NFC Ready — Tap Tag"),
    DISABLED("NFC Disabled in System Settings"),
    UNAVAILABLE("NFC Unavailable on Device — QR & MWA Active"),
}

/**
 * Native Android NFC foreground dispatch helper for reading and writing
 * standard NDEF Solana Pay URIs (`solana:<recipient>?amount=...`).
 * Gracefully degrades on emulators or hardware without NFC.
 */
object NfcSolanaPayHelper {

    private val URI_PREFIXES = arrayOf(
        "", "http://www.", "https://www.", "http://", "https://", "tel:", "mailto:",
        "ftp://anonymous:anonymous@", "ftp://ftp.", "ftps://", "sftp://", "smb://",
        "nfs://", "ftp://", "dav://", "news:", "telnet://", "imap:", "rtsp://", "urn:",
        "pop:", "sip:", "sips:", "tftp:", "btspp://", "btl2cap://", "btgoep://",
        "tcpobex://", "irdaobex://", "file://", "urn:epc:id:", "urn:epc:tag:",
        "urn:epc:pat:", "urn:epc:raw:", "urn:epc:", "urn:nfc:",
    )

    fun detectState(context: Context): NfcHardwareState {
        val adapter = NfcAdapter.getDefaultAdapter(context) ?: return NfcHardwareState.UNAVAILABLE
        return if (adapter.isEnabled) NfcHardwareState.READY else NfcHardwareState.DISABLED
    }

    fun enableForegroundDispatch(activity: Activity) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        if (!adapter.isEnabled) return
        val intent = Intent(activity, activity.javaClass).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pending = PendingIntent.getActivity(activity, 0, intent, flags)
        runCatching {
            adapter.enableForegroundDispatch(activity, pending, null, null)
        }
    }

    fun disableForegroundDispatch(activity: Activity) {
        val adapter = NfcAdapter.getDefaultAdapter(activity) ?: return
        runCatching { adapter.disableForegroundDispatch(activity) }
    }

    fun extractSolanaUriFromIntent(intent: Intent?): String? {
        if (intent == null) return null
        val action = intent.action
        if (action == Intent.ACTION_VIEW) {
            return intent.dataString
        }
        if (action != NfcAdapter.ACTION_NDEF_DISCOVERED &&
            action != NfcAdapter.ACTION_TAG_DISCOVERED &&
            action != NfcAdapter.ACTION_TECH_DISCOVERED
        ) {
            return null
        }

        val rawMessages: Array<out Any>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES, NdefMessage::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableArrayExtra(NfcAdapter.EXTRA_NDEF_MESSAGES)
        }
        if (rawMessages.isNullOrEmpty()) return null

        for (item in rawMessages) {
            val msg = item as? NdefMessage ?: continue
            for (record in msg.records) {
                val decoded = decodeNdefRecord(record)
                if (!decoded.isNullOrBlank()) return decoded
            }
        }
        return null
    }

    fun writeSolanaUriToTag(intent: Intent?, solanaPayUri: String): Result<String> {
        if (intent == null) return Result.failure(IllegalArgumentException("No NFC tag intent"))
        val tag: Tag = (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }) ?: return Result.failure(IllegalStateException("No writable NFC tag detected"))

        val record = NdefRecord.createUri(solanaPayUri)
        val message = NdefMessage(arrayOf(record))

        return runCatching {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()
                try {
                    check(ndef.isWritable) { "NFC tag is read-only" }
                    val size = message.toByteArray().size
                    check(ndef.maxSize >= size) { "NFC tag capacity (${ndef.maxSize}B) too small for $size B" }
                    ndef.writeNdefMessage(message)
                } finally {
                    runCatching { ndef.close() }
                }
                "Wrote Solana Pay URI (${message.toByteArray().size}B) to NFC tag!"
            } else {
                val formatable = NdefFormatable.get(tag)
                    ?: throw IllegalStateException("Tag does not support NDEF")
                formatable.connect()
                try {
                    formatable.format(message)
                } finally {
                    runCatching { formatable.close() }
                }
                "Formatted & wrote Solana Pay URI to NFC tag!"
            }
        }
    }

    private fun decodeNdefRecord(record: NdefRecord): String? {
        return when (record.tnf) {
            NdefRecord.TNF_WELL_KNOWN -> {
                if (record.type.contentEquals(NdefRecord.RTD_URI) && record.payload.isNotEmpty()) {
                    val prefixCode = record.payload[0].toInt() and 0xFF
                    val prefix = URI_PREFIXES.getOrElse(prefixCode) { "" }
                    val body = String(record.payload, 1, record.payload.size - 1, Charsets.UTF_8)
                    prefix + body
                } else if (record.type.contentEquals(NdefRecord.RTD_TEXT) && record.payload.isNotEmpty()) {
                    val langLen = record.payload[0].toInt() and 0x3F
                    if (1 + langLen < record.payload.size) {
                        String(record.payload, 1 + langLen, record.payload.size - 1 - langLen, Charsets.UTF_8)
                    } else null
                } else null
            }
            NdefRecord.TNF_ABSOLUTE_URI -> String(record.payload, Charsets.UTF_8)
            else -> null
        }
    }
}
