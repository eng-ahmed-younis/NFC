package com.secure.nfc.data.handler.api

import android.content.Intent
import com.secure.nfc.domain.model.NfcResult

/**
 * Strategy interface for handling NFC intents.
 *
 * WHY STRATEGY?
 * Android delivers NFC events via three different intent actions
 * 1- NDEF_DISCOVERED,
 * 2- TECH_DISCOVERED,
 * 3- TAG_DISCOVERED
 * each requiring
 * different parsing logic. Instead of a sprawling if/else chain in one
 * class, each handler is self-contained and independently testable.
 * Adding support for a new tag format = new class, zero changes elsewhere.
 */
interface NfcTagHandler {

    /**
     * Returns true if this handler knows how to process the given intent.
     * The dispatcher calls this on each handler in order and picks the first match.
     */
    fun canHandle(intent: Intent): Boolean

    /**
     * Parses the intent and returns a list of results.
     * Returns a list (not a single item) because one NDEF message can
     * contain multiple records of different types.
     */
    fun handle(intent: Intent): List<NfcResult>
}



/**
 * أندرويد يرسل أحداث NFC من خلال ثلاثة Intent actions:
 * ACTION_NDEF_DISCOVERED و ACTION_TECH_DISCOVERED و ACTION_TAG_DISCOVERED.
 *
 * ACTION_NDEF_DISCOVERED يُستخدم عندما توجد بيانات NDEF قابلة للقراءة.
 * ACTION_TECH_DISCOVERED يُستخدم عندما يطابق الـ tag تقنيات NFC المعرّفة مسبقًا.
 * ACTION_TAG_DISCOVERED هو fallback عندما لا يحدث تطابق مع NDEF أو TECH.
 */