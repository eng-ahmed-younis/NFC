package com.secure.nfc.presentation

import android.app.PendingIntent
import android.content.Intent
import android.nfc.NfcAdapter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.secure.nfc.data.NfcManager
import com.secure.nfc.presentation.ui.theme.NFCTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Single-activity host. Responsible for:
 *   1. Owning the ViewModel lifecycle
 *   2. Managing NFC foreground dispatch (enable/disable with activity lifecycle)
 *   3. Routing NFC intents to the ViewModel
 *   4. Setting the Compose content
 *
 * The Activity deliberately contains NO business logic — it's just a
 * lifecycle bridge between Android OS and the ViewModel.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    /**
     * Lazy delegation ensures the ViewModel is only created when first accessed.
     */
    private val viewModel: NfcViewModel by viewModels()

    private val nfcManager: NfcManager by lazy {
        NfcManager.getInstance(this)
    }

    // PendingIntent used for Foreground Dispatch — flags differ by API level
    private val pendingIntent: PendingIntent by lazy {
        val intent = Intent(this, javaClass)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val flags = PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        PendingIntent.getActivity(this, 0, intent, flags)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle cold-start case: app was launched by tapping a tag (not from the launcher)
        if (intent?.action != null) {
            viewModel.onNfcIntent(intent)
        }

        setContent {
            NFCTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    NfcScreen(viewModel)
                }
            }
        }
    }

    /**
     * Enable foreground dispatch in onResume so our Activity intercepts NFC tags
     * before the system NFC dispatcher or any background app.
     * Must NOT be called from onCreate — the window must be in the foreground first.
     */
    override fun onResume() {
        super.onResume()
        nfcManager.enableForeground(this, pendingIntent)
    }

    /**
     * Disable foreground dispatch immediately when we lose focus.
     * Forgetting this causes a leaked window token crash the next time
     * the activity tries to receive an NFC intent.
     */
    override fun onPause() {
        super.onPause()
        nfcManager.disableForeground(this)
    }

    /**
     * Called when a tag is tapped while the activity is already running
     * (because we used FLAG_ACTIVITY_SINGLE_TOP).
     * Forwards the intent to the ViewModel — the Activity's only job here.
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.onNfcIntent(intent)
    }
}
