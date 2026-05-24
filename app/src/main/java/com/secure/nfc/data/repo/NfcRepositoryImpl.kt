package com.secure.nfc.data.repo

import android.content.Intent
import android.nfc.Tag
import com.secure.nfc.data.NfcManager
import com.secure.nfc.data.factory.NdefRecordFactory
import com.secure.nfc.data.handler.api.NfcTagHandler
import com.secure.nfc.domain.model.NfcResult
import com.secure.nfc.domain.repo.NfcRepository


// data/NfcRepositoryImpl.kt

/**
 * Concrete Repository implementation.
 * Combines the Strategy list (handlers) with the NfcManager (hardware access)
 * to fulfil the domain contract.
 *
 * @param nfcManager The singleton hardware wrapper
 * @param handlers   Ordered list of Strategy objects; first match wins
 */
class NfcRepositoryImpl(
    private val nfcManager: NfcManager,
    private val handlers: List<NfcTagHandler>
) : NfcRepository {

    /**
     * Iterates the handler list and delegates to the first one that claims
     * the intent. This is the Strategy dispatcher — the repository itself
     * knows nothing about parsing logic, only about ordering handlers.
     */
    override fun parseIntent(intent: Intent): List<NfcResult> {
        val handler = handlers.firstOrNull { it.canHandle(intent) }
            ?: return listOf(NfcResult.Error("No handler for action: ${intent.action}"))
        return handler.handle(intent)
    }

    /**
     * Uses the Factory to build the message, then delegates writing to NfcManager.
     * The repository is the only place that knows about NdefRecordFactory —
     * callers above only say "write this text".
     */
    override fun writeText(tag: Tag, text: String): Result<Unit> {
        val record = NdefRecordFactory.createText(text)
        val message = NdefRecordFactory.createMessage(record)
        return nfcManager.writeToTag(tag, message)
    }

    override fun writeUri(tag: Tag, uri: String): Result<Unit> {
        val record = NdefRecordFactory.createUri(uri)
        val message = NdefRecordFactory.createMessage(record)
        return nfcManager.writeToTag(tag, message)
    }
}