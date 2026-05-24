package com.secure.nfc.domain.usecase

import android.content.Intent
import android.nfc.Tag
import com.secure.nfc.domain.model.NfcResult
import com.secure.nfc.domain.repo.NfcRepository

/**
 * Use Case: parse a raw NFC intent into a list of NfcResult objects.
 *
 * WHY A USE CASE CLASS?
 * Single Responsibility — each use case encapsulates exactly one business action.
 * The `operator fun invoke` convention lets callers write `parseUseCase(intent)`
 * instead of `parseUseCase.execute(intent)`, reading naturally at the call site.
 */
class ParseNfcIntentUseCase(private val repository: NfcRepository) {
    operator fun invoke(intent: Intent): List<NfcResult> =
        repository.parseIntent(intent)
}


// domain/usecase/WriteNfcTextUseCase.kt

/**
 * Use Case: write a string to an NFC tag.
 * Isolating this here means future changes (e.g. logging every write,
 * validating text length) happen in one place without touching the ViewModel.
 */
class WriteNfcTextUseCase(private val repository: NfcRepository) {
    operator fun invoke(tag: Tag, text: String): Result<Unit> =
        repository.writeText(tag, text)
}