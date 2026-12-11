package org.exambrodx

import android.util.Log
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine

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
        flutterApi?.nativeReady(ExamBridgeSnapshot.read().toPigeonSnapshot()) { result ->
            result.onFailure { error ->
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
        allowedHostCount = allowedHostCount.toLong(),
        policyEngine = policyEngine,
        originHost = originHost
    )

    companion object {
        private const val TAG = "ExambroDXBridge"
        private const val PROTOCOL_VERSION = 2L
    }
}
