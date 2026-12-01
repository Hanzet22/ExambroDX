package org.exambrodx

import android.util.Log
import androidx.lifecycle.lifecycleScope
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import kotlinx.coroutines.launch

class FlutterToolsActivity : FlutterActivity() {
    private var flutterApi: ExambroFlutterApi? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)

        ExambroHostApi.setUp(
            flutterEngine.dartExecutor.binaryMessenger,
            object : ExambroHostApi {
                override fun getExamSnapshot(): ExamSnapshot =
                    ExamBridgeSnapshot.read().toPigeonSnapshot()
            }
        )

        flutterApi = ExambroFlutterApi(flutterEngine.dartExecutor.binaryMessenger)
    }

    override fun onPostResume() {
        super.onPostResume()
        val api = flutterApi ?: return
        val snapshot = ExamBridgeSnapshot.read().toPigeonSnapshot()
        lifecycleScope.launch {
            try {
                api.nativeReady(snapshot)
            } catch (error: Exception) {
                Log.w(TAG, "Unable to deliver the native snapshot to Flutter.", error)
            }
        }
    }

    override fun cleanUpFlutterEngine(flutterEngine: FlutterEngine) {
        ExambroHostApi.setUp(flutterEngine.dartExecutor.binaryMessenger, null)
        flutterApi = null
        super.cleanUpFlutterEngine(flutterEngine)
    }

    private fun ExamBridgeState.toPigeonSnapshot() = ExamSnapshot(
        protocolVersion = PROTOCOL_VERSION,
        status = status,
        currentUrl = currentUrl,
        allowedHostCount = allowedHostCount.toLong()
    )

    companion object {
        private const val TAG = "ExambroDXBridge"
        private const val PROTOCOL_VERSION = 1L
    }
}
