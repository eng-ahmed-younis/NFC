package com.secure.nfc.domain.model

/**
 * Represents the finite states the NFC workflow can be in.
 * Modelled as a sealed class so the UI `when` block must cover every state.
 *
 * State machine:
 *   Idle → Scanning → Success
 *                  ↘ Failure
 *   Idle → Writing → Success
 *                  ↘ Failure
 */
sealed class ScanStatus {
    /** Nothing is happening; waiting for the user to tap a tag. */
    object Idle : ScanStatus()

    /** A tag has been detected and records are being parsed. */
    object Scanning : ScanStatus()

    /** The read or write operation completed without errors. */
    object Success : ScanStatus()

    /** The app is currently writing NDEF data to a tag. */
    object Writing : ScanStatus()

    /** Something went wrong — carries a human-readable reason. */
    data class Failure(val reason: String) : ScanStatus()
}