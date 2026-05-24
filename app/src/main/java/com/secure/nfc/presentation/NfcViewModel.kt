package com.secure.nfc.presentation

import android.content.Intent
import android.nfc.NfcAdapter
import android.nfc.Tag
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import com.secure.nfc.domain.model.NfcResult
import com.secure.nfc.domain.model.NfcUiState
import com.secure.nfc.domain.model.ScanStatus
import com.secure.nfc.domain.usecase.ParseNfcIntentUseCase
import com.secure.nfc.domain.usecase.WriteNfcTextUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject


/**
 * ViewModel for the NFC screen.
 *
 * Patterns:
 *   MVVM    — exposes immutable StateFlow; the UI only reads, never writes state directly
 *   Observer — Compose `collectAsStateWithLifecycle()` subscribes to uiState
 *   State   — NfcUiState is the single source of truth; updated via `_uiState.update {}`
 *
 * Two streams:
 *   uiState  → persistent state (screen contents, current status)
 *   events   → ephemeral one-shot notifications (snackbars, navigation)
 *              SharedFlow with no replay so events aren't re-delivered on recomposition
 */
@HiltViewModel
class NfcViewModel @Inject constructor(
    private val parseUseCase: ParseNfcIntentUseCase,
    private val writeUseCase: WriteNfcTextUseCase
) : ViewModel() {

    // Mutable backing property — private so only this class can emit new states
    private val _uiState = MutableStateFlow(NfcUiState())

    /** Public read-only view of the state that Compose subscribes to. */
    val uiState: StateFlow<NfcUiState> = _uiState.asStateFlow()

    // SharedFlow for one-shot UI events; replay=0 means late subscribers miss past events
    private val _events = MutableSharedFlow<NfcEvent>()
    val events: SharedFlow<NfcEvent> = _events.asSharedFlow()

    /**
     * Entry point called by the Activity whenever a new NFC intent arrives.
     * Routes to write or read path depending on current mode.
     */
    fun onNfcIntent(intent: Intent) {
        val tag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG, Tag::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(NfcAdapter.EXTRA_TAG)
        }

        // isWriteMode flag was set when user tapped "Write to Tag" button
        if (_uiState.value.isWriteMode && tag != null) {
            handleWrite(tag)
        } else {
            handleRead(intent)
        }
    }

    /**
     * Parses NDEF records from the intent on an IO thread,
     * then updates state on the collector's thread (StateFlow is thread-safe).
     */
    private fun handleRead(intent: Intent) {
        // Show "Reading…" immediately before the IO work starts
        _uiState.update { it.copy(status = ScanStatus.Scanning) }

        viewModelScope.launch(Dispatchers.IO) {      // NFC I/O must NOT block the main thread
            val results = parseUseCase(intent)
            val hasError = results.any { it is NfcResult.Error }

            _uiState.update {
                it.copy(
                    status = if (hasError) ScanStatus.Failure("Parse error") else ScanStatus.Success,
                    results = results
                )
            }
        }
    }

    /**
     * Writes the pending payload to the physical tag.
     * Uses `result.fold` to handle success/failure declaratively
     * instead of a try/catch in the ViewModel.
     */
    private fun handleWrite(tag: Tag) {
        val text = _uiState.value.writePayload
        if (text.isBlank()) return   // guard: never write an empty string

        _uiState.update { it.copy(status = ScanStatus.Writing) }

        viewModelScope.launch(Dispatchers.IO) {
            val result = writeUseCase(tag, text)

            result.fold(
                onSuccess = {
                    // Exit write mode and report success
                    _uiState.update { it.copy(status = ScanStatus.Success, isWriteMode = false) }
                    _events.emit(NfcEvent.WriteSuccess)       // triggers snackbar in UI
                },
                onFailure = { e ->
                    _uiState.update { s ->
                        s.copy(status = ScanStatus.Failure(e.message ?: "Write failed"))
                    }
                    _events.emit(NfcEvent.WriteFailure(e.message ?: "Unknown error"))
                }
            )
        }
    }

    /**
     * Called when the user taps "Write to Tag".
     * Arms write mode and stores the payload — the next tag tap will trigger a write.
     * @param payload The text to write; defaults to "" when disabling write mode
     */
    fun setWriteMode(enabled: Boolean, payload: String = "") {
        _uiState.update { it.copy(isWriteMode = enabled, writePayload = payload) }
    }

    /** Resets the screen back to the initial empty state. */
    fun reset() {
        _uiState.update { NfcUiState() }
    }
}

/**
 * One-shot events emitted by the ViewModel to the UI.
 * Kept separate from NfcUiState because these are fire-and-forget:
 * a snackbar should not reappear if the user rotates the screen.
 */
sealed class NfcEvent {
    object WriteSuccess : NfcEvent()
    data class WriteFailure(val reason: String) : NfcEvent()
}