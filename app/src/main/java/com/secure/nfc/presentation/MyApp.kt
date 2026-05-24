package com.secure.nfc.presentation

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Custom Application class.
 * Declared in AndroidManifest.xml under <application android:name=".presentation.MyApp">.
 * This class is the global entry point for the process and is used to initialize
 * global state or dependency injection frameworks.
 */
@HiltAndroidApp
class MyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Initialize global resources here if needed
    }
}
