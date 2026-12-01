package dev.totp.feature.scanner.scan

import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException

/**
 * Camera preview + on-device QR detection (bundled ML Kit model: no network, no Play
 * services download). Only QR format is enabled, which keeps per-frame cost low.
 * Frames are analysed with KEEP_ONLY_LATEST backpressure, so slow devices drop frames
 * instead of queueing them.
 */
@Composable
internal fun QrCameraPreview(
    onQrDetected: (String) -> Unit,
    onCameraError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnQr by rememberUpdatedState(onQrDetected)
    val currentOnError by rememberUpdatedState(onCameraError)
    val controller = remember { LifecycleCameraController(context) }

    DisposableEffect(lifecycleOwner, controller) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build(),
        )
        controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        controller.imageAnalysisBackpressureStrategy = ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST
        controller.setImageAnalysisAnalyzer(
            mainExecutor,
            MlKitAnalyzer(listOf(scanner), ImageAnalysis.COORDINATE_SYSTEM_ORIGINAL, mainExecutor) { result ->
                result.getValue(scanner)
                    ?.firstNotNullOfOrNull { it.rawValue }
                    ?.let { currentOnQr(it) }
            },
        )
        controller.initializationFuture.addListener(
            {
                try {
                    controller.initializationFuture.get()
                } catch (_: ExecutionException) {
                    // Wraps CameraUnavailableException / InitializationException.
                    currentOnError()
                } catch (_: CancellationException) {
                    // Screen left before the camera finished opening: nothing to report.
                } catch (_: InterruptedException) {
                    Thread.currentThread().interrupt()
                }
            },
            mainExecutor,
        )
        try {
            controller.bindToLifecycle(lifecycleOwner)
        } catch (_: IllegalStateException) {
            currentOnError()
        }

        onDispose {
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            scanner.close()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).apply {
                scaleType = PreviewView.ScaleType.FILL_CENTER
                this.controller = controller
            }
        },
    )
}
