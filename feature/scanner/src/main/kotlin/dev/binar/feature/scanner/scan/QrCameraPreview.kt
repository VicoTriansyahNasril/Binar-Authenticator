package dev.binar.feature.scanner.scan

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.TorchState
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException

/**
 * Flashlight of the bound camera. [isAvailable] stays false until a camera with a flash
 * unit is open; [isOn] mirrors CameraX's torch state (the system turns the torch off
 * when the camera closes, e.g. when the app goes to the background).
 */
@Stable
internal class CameraTorch {
    var isAvailable by mutableStateOf(false)
        private set
    var isOn by mutableStateOf(false)
        private set

    private var controller: CameraController? = null

    fun toggle() {
        controller?.enableTorch(!isOn)
    }

    internal fun attach(controller: CameraController) {
        this.controller = controller
        refresh()
    }

    internal fun refresh() {
        val camera = controller ?: return
        isAvailable = camera.cameraInfo?.hasFlashUnit() == true
        isOn = isAvailable && camera.torchState.value == TorchState.ON
    }

    internal fun detach() {
        controller = null
        isAvailable = false
        isOn = false
    }
}

@Composable
internal fun rememberCameraTorch(): CameraTorch = remember { CameraTorch() }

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
    torch: CameraTorch,
    modifier: Modifier = Modifier,
    background: Color = Color.Black,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnQr by rememberUpdatedState(onQrDetected)
    val currentOnError by rememberUpdatedState(onCameraError)
    val controller = remember { LifecycleCameraController(context) }

    DisposableEffect(lifecycleOwner, controller, torch) {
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

        torch.attach(controller)
        // Emits when a camera is bound (switching the source) and on every torch change.
        val torchObserver = Observer<Int> { torch.refresh() }
        controller.torchState.observe(lifecycleOwner, torchObserver)

        controller.initializationFuture.addListener(
            {
                try {
                    controller.initializationFuture.get()
                    // The controller binds the camera in its own listener; check once it has run.
                    mainExecutor.execute { torch.refresh() }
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
            controller.torchState.removeObserver(torchObserver)
            torch.detach()
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            scanner.close()
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            PreviewView(ctx).apply {
                setBackgroundColor(background.toArgb())
                scaleType = PreviewView.ScaleType.FILL_CENTER
                this.controller = controller
            }
        },
    )
}
