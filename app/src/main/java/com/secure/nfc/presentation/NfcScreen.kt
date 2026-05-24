package com.secure.nfc.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.secure.nfc.domain.model.NfcResult
import com.secure.nfc.domain.model.NfcUiState
import com.secure.nfc.domain.model.ScanStatus

/**
 * Root composable for the NFC screen.
 * Follows the unidirectional data flow pattern:
 *   ViewModel emits state → Composable renders it → user action → ViewModel.fun()
 *
 * @param viewModel Provided by the Activity; composable only reads/calls, never owns VM
 */
@Composable
fun NfcScreen(viewModel: NfcViewModel) {
    // collectAsStateWithLifecycle() pauses collection when app is backgrounded
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    // LaunchedEffect(Unit) runs once per composition entry and survives recompositions.
    // It collects the SharedFlow of one-shot events (write success/failure).
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is NfcEvent.WriteSuccess ->
                    snackbarHostState.showSnackbar("✅ Written successfully!")
                is NfcEvent.WriteFailure ->
                    snackbarHostState.showSnackbar("❌ ${event.reason}")
            }
        }
    }

    NfcScreenContent(
        uiState = uiState,
        snackbarHostState = snackbarHostState,
        onActivate = { text -> viewModel.setWriteMode(enabled = true, payload = text) },
        onCancel = { viewModel.setWriteMode(enabled = false) }
    )
}

@Composable
fun NfcScreenContent(
    uiState: NfcUiState,
    snackbarHostState: SnackbarHostState,
    onActivate: (String) -> Unit,
    onCancel: () -> Unit
) {
    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Status banner reacts to every ScanStatus change
            StatusBanner(uiState.status)

            // Write panel: text input + activate/cancel buttons
            WritePanel(
                isWriteMode = uiState.isWriteMode,
                onActivate  = onActivate,
                onCancel    = onCancel
            )

            // Only render the list after at least one tag has been scanned
            AnimatedVisibility(uiState.results.isNotEmpty()) {
                ResultsList(uiState.results)
            }
        }
    }
}

/**
 * Displays a colour-coded banner reflecting the current scan lifecycle phase.
 * Destructuring the `when` result into a (color, text) pair keeps the
 * rendering logic compact and co-located with the mapping logic.
 */
@Composable
private fun StatusBanner(status: ScanStatus) {
    val (color, text) = when (status) {
        is ScanStatus.Idle    -> MaterialTheme.colorScheme.surfaceVariant to "Ready — tap a tag"
        is ScanStatus.Scanning -> MaterialTheme.colorScheme.primaryContainer to "Reading tag…"
        is ScanStatus.Writing  -> MaterialTheme.colorScheme.secondaryContainer to "Writing to tag…"
        is ScanStatus.Success  -> Color(0xFF4CAF50).copy(alpha = .2f) to "Success!"
        is ScanStatus.Failure  -> MaterialTheme.colorScheme.errorContainer to "Error: ${status.reason}"
    }

    Surface(
        color  = color,
        shape  = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(text, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * Panel for entering write-mode.
 * Local state (`text`) is owned here — it's purely UI state, not business state,
 * so keeping it in the composable avoids polluting the ViewModel.
 *
 * @param isWriteMode True when the ViewModel is armed and waiting for a tag tap
 * @param onActivate  Callback with the payload string when user confirms
 * @param onCancel    Callback to disarm write mode
 */
@Composable
private fun WritePanel(
    isWriteMode: Boolean,
    onActivate: (String) -> Unit,
    onCancel: () -> Unit
) {
    var text by remember { mutableStateOf("") }   // survives recompositions within this scope

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value         = text,
            onValueChange = { text = it },
            label         = { Text("Text to write") },
            modifier      = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick  = { onActivate(text) },
                // Disable while already in write mode, or if the field is blank
                enabled  = text.isNotBlank() && !isWriteMode,
                modifier = Modifier.weight(1f)
            ) {
                // Label changes to prompt the user to tap once write mode is armed
                Text(if (isWriteMode) "Tap tag to write…" else "Write to Tag")
            }

            // Cancel button only appears while write mode is active
            if (isWriteMode) {
                OutlinedButton(onClick = onCancel) { Text("Cancel") }
            }
        }
    }
}

/**
 * Scrollable list of NfcResult cards.
 * Uses LazyColumn so only visible items are composed — important when a tag
 * contains many records (e.g. a multi-record business card tag).
 */
@Composable
private fun ResultsList(results: List<NfcResult>) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(results) { result ->
            ResultCard(result)
        }
    }
}

/**
 * Renders a single NfcResult as a Material Card.
 * Uses destructuring to map each sealed subtype to a (icon, title, body) triple,
 * keeping the layout code generic while the mapping stays readable.
 */
@Composable
private fun ResultCard(result: NfcResult) {
    val (icon, title, body) = when (result) {
        is NfcResult.TextRecord -> Triple("📝", "Text [${result.language}]", result.text)
        is NfcResult.UriRecord  -> Triple("🔗", "URI",                      result.uri)
        is NfcResult.MimeRecord -> Triple("📦", "MIME: ${result.mimeType}", String(result.payload))
        is NfcResult.RawTag     -> Triple("🏷️", "Tag ID: ${result.id}",    result.techs.joinToString())
        is NfcResult.Error      -> Triple("⚠️", "Error",                   result.message)
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("$icon $title", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Preview(showBackground = true)
@Composable
fun NfcScreenPreview() {
    MaterialTheme {
        NfcScreenContent(
            uiState = NfcUiState(
                status = ScanStatus.Idle,
                results = listOf(
                    NfcResult.TextRecord("Hello NFC", "en"),
                    NfcResult.UriRecord("https://example.com")
                )
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onActivate = {},
            onCancel = {}
        )
    }
}

@Preview(showBackground = true, name = "Write Mode")
@Composable
fun NfcScreenWriteModePreview() {
    MaterialTheme {
        NfcScreenContent(
            uiState = NfcUiState(
                status = ScanStatus.Writing,
                isWriteMode = true,
                results = emptyList()
            ),
            snackbarHostState = remember { SnackbarHostState() },
            onActivate = {},
            onCancel = {}
        )
    }
}
