package org.exambrodx

import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class FlutterToolsActivity : FlutterActivity() {
    private var hybridChannel: MethodChannel? = null

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        hybridChannel = MethodChannel(
            flutterEngine.dartExecutor.binaryMessenger,
            CHANNEL_NAME
        ).also { channel ->
            channel.setMethodCallHandler { call, result ->
                when (call.method) {
                    "getExamSnapshot" -> result.success(ExamBridgeSnapshot.read())
                    else -> result.notImplemented()
                }
            }
        }
    }

    override fun onPostResume() {
        super.onPostResume()
        hybridChannel?.invokeMethod("nativeReady", ExamBridgeSnapshot.read())
    }

    companion object {
        private const val CHANNEL_NAME = "org.exambrodx/hybrid"
    }
}
