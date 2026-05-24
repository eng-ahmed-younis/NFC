package com.secure.nfc.data.factory

import android.net.Uri
import android.nfc.NdefMessage
import android.nfc.NdefRecord

/**
 * Factory object for constructing [NdefRecords] and [NdefMessages].
 *
 * WHY FACTORY?
 * Building NDEF records requires precise binary encoding (status bytes,
 * length prefixes, charset flags). Centralising that logic here means:
 * 1. No duplicated byte-manipulation spread across the codebase.
 * 2. A single place to fix encoding bugs.
 * 3. Call sites read as intent, not implementation:
 *       NdefRecordFactory.createText("Hello")   ← clear
 *       vs. manual ByteArray manipulation        ← fragile
 */
object NdefRecordFactory {

    /**
     * Creates a Well-Known Text (RTD_TEXT) NdefRecord.
     *
     * Payload structure:
     *   [statusByte][languageBytes][textBytes]
     *
     * @param text     The string to embed in the tag
     * @param language ISO 639-1 code (default "en"); written into the payload header
     */
    fun createText(text: String, language: String = "en"): NdefRecord {
        val langBytes = language.toByteArray(Charsets.US_ASCII)
        val textBytes = text.toByteArray(Charsets.UTF_8)

        // Allocate exact size: 1 (status) + language length + text length
        val payload = ByteArray(1 + langBytes.size + textBytes.size).also { buf ->
            buf[0] = langBytes.size.toByte()  // status byte: bit 7 = 0 (UTF-8), bits 5-0 = lang len
            System.arraycopy(langBytes, 0, buf, 1, langBytes.size)
            System.arraycopy(textBytes, 0, buf, 1 + langBytes.size, textBytes.size)
        }

        return NdefRecord(
            NdefRecord.TNF_WELL_KNOWN,  // type name format
            NdefRecord.RTD_TEXT,         // record type descriptor
            ByteArray(0),                // record ID (unused here)
            payload
        )
    }

    /**
     * Creates a Well-Known URI (RTD_URI) NdefRecord.
     * The Android SDK automatically compresses common URI prefixes
     * (http://, https://, tel:, etc.) into a single prefix byte.
     */
    fun createUri(uri: String): NdefRecord =
        NdefRecord.createUri(Uri.parse(uri))

    /**
     * Creates a MIME media record for embedding arbitrary binary data.
     * Useful when your app needs a custom payload the reader app can identify.
     * @param mimeType e.g. "application/vnd.myapp.data"
     */
    fun createMime(mimeType: String, payload: ByteArray): NdefRecord =
        NdefRecord.createMime(mimeType, payload)

    /**
     * Wraps one or more NdefRecords into a single NdefMessage.
     * Vararg lets callers pass records naturally:
     *   createMessage(textRecord, uriRecord)
     */
    fun createMessage(vararg records: NdefRecord): NdefMessage =
        NdefMessage(records)
}