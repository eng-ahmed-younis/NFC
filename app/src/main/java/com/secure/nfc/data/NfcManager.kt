package com.secure.nfc.data

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.nfc.NdefMessage
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.nfc.tech.Ndef
import android.nfc.tech.NdefFormatable

/**
 * Singleton wrapper around the Android NfcAdapter.
 *
 * WHY SINGLETON?
 * NfcAdapter.getDefaultAdapter() is an expensive system call and there is
 * only ever one NFC radio per device. A single shared instance avoids
 * redundant adapter lookups and keeps foreground-dispatch state consistent
 * across all callers.
 *
 * Thread safety: the INSTANCE write is guarded by double-checked locking
 * with @Volatile to ensure visibility across threads.
 */
class NfcManager(context: Context) {

    companion object {
        @Volatile // guarantees write is visible to all threads immediately
        private var INSTANCE: NfcManager? = null

        /**
         * Returns the existing instance or creates one atomically.
         * `synchronized(this)` prevents two threads from both seeing null
         * and creating duplicate instances.
         */
        fun getInstance(context: Context): NfcManager =
            INSTANCE ?: synchronized(this) {
                // Second null-check inside the lock to handle the race
                INSTANCE ?: NfcManager(context.applicationContext)  // applicationContext avoids Activity leak
                    .also { INSTANCE = it }
            }
    }

    // Null if the device has no NFC hardware — checked before every operation
    private val adapter: NfcAdapter? = NfcAdapter.getDefaultAdapter(context)

    /** True if the device has NFC hardware. */
    val isSupported: Boolean get() = adapter != null

    /** True if NFC hardware exists AND the user has it switched on. */
    val isEnabled: Boolean get() = adapter?.isEnabled == true

    /**
     * Registers foreground dispatch so this Activity gets NFC intents
     * before any background app or the system NFC handler.
     * Must be called from onResume() — not onCreate() — because
     * the activity must be in the foreground to receive tags.
     *
     * @param activity      The currently visible activity
     * @param pendingIntent Delivered back to the activity when a tag is detected
     */
    fun enableForeground(activity: Activity, pendingIntent: PendingIntent) {
        adapter?.enableForegroundDispatch(activity, pendingIntent, null, null)
    }

    /**
     * De-registers foreground dispatch.
     * Must be paired with every enableForeground() call — omitting this
     * in onPause() causes a window token leak and crashes on subsequent taps.
     */
    fun disableForeground(activity: Activity) {
        adapter?.disableForegroundDispatch(activity)
    }

    /**
     * Writes an NdefMessage to a Tag using whichever tech it supports.
     *
     * Two-path logic:
     *   - Ndef.get(tag) != null  → tag is already NDEF-formatted, write directly
     *   - NdefFormatable != null  → blank tag, format it first then write
     *   - Neither                 → tag is incompatible, return failure
     *
     * Returns a Kotlin Result so the caller decides how to handle errors
     * without try/catch pollution at the call site.
     */
    fun writeToTag(tag: Tag, message: NdefMessage): Result<Unit> {
        return try {
            val ndef = Ndef.get(tag)
            if (ndef != null) {
                ndef.connect()                                           // open I/O channel to tag
                check(ndef.isWritable) { "Tag is read-only" }
                check(ndef.maxSize >= message.toByteArray().size) { "Tag capacity too small" }
                ndef.writeNdefMessage(message)
                ndef.close()                                             // always release the I/O channel
            } else {
                // Tag exists but has no NDEF structure — format it first
                val formatable = NdefFormatable.get(tag)
                    ?: error("Tag is not NDEF-formatable")
                formatable.connect()
                formatable.format(message)   // format + write in one atomic operation
                formatable.close()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            // Catch TagLostException, FormatException, IOException, etc.
            Result.failure(e)
        }
    }
}