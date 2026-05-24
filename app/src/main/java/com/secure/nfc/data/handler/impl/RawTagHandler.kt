package com.secure.nfc.data.handler.impl

import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import com.secure.nfc.data.handler.api.NfcTagHandler
import com.secure.nfc.domain.model.NfcResult

/**
 * Concrete Strategy: fallback handler for tags with no NDEF data.
 * Extracts the hardware tag ID and the list of supported NFC tech classes
 * (MifareClassic, IsoDep, NfcA, etc.) so the UI can display basic info.
 */
class RawTagHandler : NfcTagHandler {

    /**
     * TAG_DISCOVERED fires last in Android's intent dispatch order,
     * meaning this handler only runs if no NDEF or tech handler claimed the tag first.
     */
    override fun canHandle(intent: Intent) =
        intent.action == NfcAdapter.ACTION_TAG_DISCOVERED

    /**
     * Reads the raw Tag object from the intent extras.
     * tag.id   → manufacturer-assigned UID (4–7 bytes, hardware-level)
     * techList → fully-qualified class names of supported NFC protocols
     */
    override fun handle(intent: Intent): List<NfcResult> {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        } ?: return listOf(NfcResult.Error("No tag found"))

        // Convert byte array ID to readable hex string (e.g. "A3F2C1")
        val id = tag.id.joinToString("") { "%02X".format(it) }

        // Strip the package prefix so "android.nfc.tech.MifareClassic" → "MifareClassic"
        val techs = tag.techList.map { it.substringAfterLast('.') }

        return listOf(NfcResult.RawTag(id, techs))
    }
}