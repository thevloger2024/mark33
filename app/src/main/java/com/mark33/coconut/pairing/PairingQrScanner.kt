package com.mark33.coconut.pairing

import android.graphics.ImageFormat
import android.os.SystemClock
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@Composable
internal fun PairingQrScannerDialog(
    onQrDecoded: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val analyzerExecutor = remember { Executors.newSingleThreadExecutor() }
    val delivered = remember { AtomicBoolean(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scan Coconut / Windows QR") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Align the pairing QR inside the camera view. A successful scan validates " +
                        "the advertised public-key fingerprint only; it does not pair or connect devices.",
                    style = MaterialTheme.typography.bodySmall
                )
                AndroidView(
                    factory = { previewView },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                )
                cameraError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close scanner") }
        }
    )

    DisposableEffect(lifecycleOwner, previewView, analyzerExecutor) {
        val appContext = context.applicationContext
        val providerFuture = ProcessCameraProvider.getInstance(appContext)
        var cameraProvider: ProcessCameraProvider? = null
        var disposed = false
        val lifecycleLock = Any()
        val mainExecutor = ContextCompat.getMainExecutor(appContext)
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(
            analyzerExecutor,
            PairingQrImageAnalyzer { value ->
                if (delivered.compareAndSet(false, true)) {
                    mainExecutor.execute { onQrDecoded(value) }
                }
            }
        )
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }

        val listener = Runnable {
            try {
                val provider = providerFuture.get()
                synchronized(lifecycleLock) {
                    if (disposed) return@synchronized
                    cameraProvider = provider
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                }
            } catch (exception: Exception) {
                cameraError = "Camera could not start (" + exception.javaClass.simpleName + "). Close and retry."
                analysis.clearAnalyzer()
            }
        }
        providerFuture.addListener(listener, mainExecutor)

        onDispose {
            val providerToUnbind = synchronized(lifecycleLock) {
                disposed = true
                cameraProvider.also { cameraProvider = null }
            }
            analysis.clearAnalyzer()
            providerToUnbind?.unbind(preview, analysis)
            analyzerExecutor.shutdownNow()
        }
    }
}

private class PairingQrImageAnalyzer(
    private val onDecoded: (String) -> Unit
) : ImageAnalysis.Analyzer {
    private val reader = MultiFormatReader().apply {
        setHints(
            mapOf(
                DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE),
                DecodeHintType.TRY_HARDER to true
            )
        )
    }
    private var lastAttemptAt = 0L

    override fun analyze(image: ImageProxy) {
        try {
            if (image.format != ImageFormat.YUV_420_888) return
            val now = SystemClock.elapsedRealtime()
            if (now - lastAttemptAt < MIN_SCAN_INTERVAL_MS) return
            lastAttemptAt = now

            val plane = image.planes.firstOrNull() ?: return
            val crop = image.cropRect
            val width = crop.width()
            val height = crop.height()
            if (width <= 0 || height <= 0 || width.toLong() * height > MAX_SCAN_PIXELS) return

            val buffer = plane.buffer.duplicate()
            val rowStride = plane.rowStride
            val pixelStride = plane.pixelStride
            val basePosition = buffer.position()
            val luminance = ByteArray(width * height)
            for (row in 0 until height) {
                val rowOffset = basePosition + (crop.top + row) * rowStride + crop.left * pixelStride
                val destinationOffset = row * width
                for (column in 0 until width) {
                    luminance[destinationOffset + column] =
                        buffer.get(rowOffset + column * pixelStride)
                }
            }

            val source = PlanarYUVLuminanceSource(
                luminance,
                width,
                height,
                0,
                0,
                width,
                height,
                false
            )
            val decoded = try {
                reader.decodeWithState(BinaryBitmap(HybridBinarizer(source))).text
            } catch (_: NotFoundException) {
                null
            } finally {
                reader.reset()
            }
            if (!decoded.isNullOrBlank() && decoded.length <= MAX_DECODED_CHARS) {
                onDecoded(decoded)
            }
        } catch (_: IndexOutOfBoundsException) {
            // Some camera providers may expose a buffer shorter than the crop metadata.
            // Ignore that frame; the next ImageProxy will be evaluated independently.
        } catch (_: IllegalArgumentException) {
            // Reject malformed camera frames without crashing the scanner.
        } finally {
            image.close()
        }
    }

    private companion object {
        const val MIN_SCAN_INTERVAL_MS = 180L
        const val MAX_SCAN_PIXELS = 8_000_000L
        const val MAX_DECODED_CHARS = 16_384
    }
}
