package com.secure.nfc.domain.repo

import android.content.Intent
import android.nfc.Tag
import com.secure.nfc.domain.model.NfcResult

// domain/NfcRepository.kt

/**
 * Repository interface — the boundary between the domain layer and data sources.
 *
 * WHY AN INTERFACE HERE?
 * Dependency Inversion Principle: the ViewModel depends on this abstraction,
 * not on NfcManager or Android APIs directly. This makes the ViewModel
 * unit-testable with a FakeNfcRepository that doesn't touch hardware.
 */
interface NfcRepository {
    /** Parses an incoming NFC intent into structured results. */
    fun parseIntent(intent: Intent): List<NfcResult>

    /** Writes a plain-text NDEF record to the given tag. */
    fun writeText(tag: Tag, text: String): Result<Unit>

    /** Writes a URI NDEF record to the given tag. */
    fun writeUri(tag: Tag, uri: String): Result<Unit>
}

