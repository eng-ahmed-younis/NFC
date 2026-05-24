package com.secure.nfc.domain.model

// model/NfcResult.kt

/**
 * Sealed class representing every possible outcome of an NFC tag read.
 * Using a sealed class gives us exhaustive `when` checks at compile time —
 * the compiler forces us to handle every case, preventing silent bugs.
 */
sealed class NfcResult {

    /**
     * An RTD_TEXT NDEF record — the most common plain-text tag format.
     * @param language ISO 639-1 language code embedded in the record (e.g. "en", "fr")
     * @param text     The decoded string payload
     */
    data class TextRecord(val language: String, val text: String) : NfcResult()

    /**
     * An RTD_URI NDEF record — encodes a URL, tel:, mailto:, etc.
     * @param uri The fully-qualified URI string (e.g. "https://example.com")
     */
    data class UriRecord(val uri: String) : NfcResult()

    /**
     * A TNF_MIME_MEDIA record — arbitrary binary payload with a declared MIME type.
     * Useful for custom app-to-tag protocols (e.g. "application/vnd.myapp").
     */
    data class MimeRecord(val mimeType: String, val payload: ByteArray) : NfcResult()

    /**
     * Fallback for tags that carry no NDEF data at all.
     * We still extract the hardware tag ID and supported tech stacks
     * so the UI can show something meaningful.
     */
    data class RawTag(val id: String, val techs: List<String>) : NfcResult()

    /**
     * Wraps any parsing or I/O failure so it flows through the same
     * pipeline as successful results — no exception leakage into the UI.
     */
    data class Error(val message: String) : NfcResult()
}


// model/NfcUiState.kt

/**
 * Single source of truth for the NFC screen.
 * Immutable data class — Compose re-renders only when a new copy is emitted,
 * which avoids spurious recompositions.
 */
data class NfcUiState(
    val status: ScanStatus = ScanStatus.Idle,       // current lifecycle phase
    val results: List<NfcResult> = emptyList(),      // parsed records from last scan
    val writePayload: String = "",                   // text the user wants to write
    val isWriteMode: Boolean = false,                // true → next tag tap triggers a write
    val errorMessage: String? = null                 // non-null shows an inline error banner
)

