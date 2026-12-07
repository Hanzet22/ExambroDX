package org.exambrodx

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.FrameLayout
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@androidx.annotation.OptIn(markerClass = [ExperimentalGetImage::class])
class QrScannerActivity : ComponentActivity() {
    private lateinit var cameraExecutor: ExecutorService
    private lateinit var barcodeScanner: BarcodeScanner
    private lateinit var previewView: PreviewView
    private var imageAnalysis: ImageAnalysis? = null
    private val resultDelivered = AtomicBoolean(false)
    private val scannerLifecycleLock = Any()
    private var pendingFrames = 0
    private var scannerCloseRequested = false
    private var scannerClosed = false

    private fun closeScannerWhenIdleLocked() {
        if (scannerCloseRequested && pendingFrames == 0 && !scannerClosed &&
            ::barcodeScanner.isInitialized
        ) {
            scannerClosed = true
            barcodeScanner.close()
        }
    }

    private fun finishFrame(proxy: androidx.camera.core.ImageProxy, frameClosed: AtomicBoolean) {
        if (!frameClosed.compareAndSet(false, true)) return
        try {
            proxy.close()
        } finally {
            synchronized(scannerLifecycleLock) {
                pendingFrames--
                closeScannerWhenIdleLocked()
            }
        }
    }

    private val requestCameraPermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera() else {
            setResult(Activity.RESULT_CANCELED)
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        barcodeScanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        val instructions = TextView(this).apply {
            text = "Align a QR code inside the camera view. Tap here to cancel."
            setTextColor(Color.WHITE)
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(24, 20, 24, 20)
            setBackgroundColor(0xCC000000.toInt())
            setOnClickListener {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }
        setContentView(FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(previewView, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            ))
            addView(instructions, FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ))
        })

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) startCamera() else requestCameraPermission.launch(Manifest.permission.CAMERA)
    }

    private fun startCamera() {
        if (isFinishing || isDestroyed) return
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            runCatching {
                val provider = providerFuture.get()
                if (isFinishing || isDestroyed) return@runCatching
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                imageAnalysis = analysis
                analysis.setAnalyzer(cameraExecutor) { proxy ->
                    val accepted = synchronized(scannerLifecycleLock) {
                        if (scannerCloseRequested || resultDelivered.get()) {
                            false
                        } else {
                            pendingFrames++
                            true
                        }
                    }
                    if (!accepted) {
                        proxy.close()
                        return@setAnalyzer
                    }

                    val frameClosed = AtomicBoolean(false)
                    val mediaImage = proxy.image
                    if (mediaImage == null) {
                        finishFrame(proxy, frameClosed)
                        return@setAnalyzer
                    }

                    try {
                        var scannedValue: String? = null
                        val mainExecutor = ContextCompat.getMainExecutor(this)
                        barcodeScanner.process(
                            InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                        )
                            .addOnSuccessListener(mainExecutor) { barcodes ->
                                scannedValue = barcodes.firstNotNullOfOrNull {
                                    it.rawValue?.takeIf(String::isNotBlank)
                                }
                            }
                            .addOnCompleteListener(mainExecutor) {
                                finishFrame(proxy, frameClosed)
                                val value = scannedValue
                                if (value != null && resultDelivered.compareAndSet(false, true) &&
                                    !isFinishing && !isDestroyed
                                ) {
                                    setResult(
                                        Activity.RESULT_OK,
                                        Intent().putExtra(EXTRA_QR_VALUE, value)
                                    )
                                    finish()
                                }
                            }
                    } catch (_: Exception) {
                        finishFrame(proxy, frameClosed)
                    }
                }
                provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            }.onFailure {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onDestroy() {
        // Detach frame delivery before releasing the scanner and camera executor.
        imageAnalysis?.clearAnalyzer()
        imageAnalysis = null
        // CameraX is bound to this Activity lifecycle and will release the use cases
        // automatically. Keep ML Kit alive until any in-flight frame task completes.
        synchronized(scannerLifecycleLock) {
            scannerCloseRequested = true
            closeScannerWhenIdleLocked()
        }
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_QR_VALUE = "org.exambrodx.extra.QR_VALUE"
    }
}
