package org.exambrodx.ci

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Debug-build-only crash trigger for the Android Emulator integration test.
 *
 * This receiver is merged only from src/debug/AndroidManifest.xml and is not
 * present in release APKs. It crashes the app's main process deterministically,
 * unlike shell "am crash", which may target a WebView sandbox process.
 */
class CrashTestReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != ACTION_CRASH) return
        throw IllegalStateException("EXAMBRODX_CI_INTENTIONAL_CRASH")
    }

    companion object {
        const val ACTION_CRASH = "org.exambrodx.action.CI_CRASH"
    }
}
