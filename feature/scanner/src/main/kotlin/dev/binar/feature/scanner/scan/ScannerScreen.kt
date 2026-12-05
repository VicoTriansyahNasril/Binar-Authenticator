package dev.binar.feature.scanner.scan

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.binar.core.designsystem.component.BinarButton
import dev.binar.core.designsystem.component.BinarIconButton
import dev.binar.core.designsystem.component.ButtonVariant
import dev.binar.core.designsystem.component.Callout
import dev.binar.core.designsystem.component.CalloutTone
import dev.binar.core.designsystem.component.Caption
import dev.binar.core.designsystem.component.Overline
import dev.binar.core.designsystem.component.StatePage
import dev.binar.core.designsystem.icon.BinarIcons
import dev.binar.core.designsystem.theme.Binar
import dev.binar.core.designsystem.theme.BinarShapes
import dev.binar.core.designsystem.theme.BinarType
import dev.binar.feature.scanner.R
import dev.binar.feature.scanner.formatAnnotated

private enum class CameraPermission { Unknown, Granted, Denied, PermanentlyDenied }

/** The camera page is dark in both themes. */
private val ScannerPage = Color(0xFF151A26)
private val ScannerHint = Color(0xFFC9CED9)
private val ScanLine = Color(0xFF3D6BFF)

@Composable
internal fun ScannerRoute(
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    onAccountAdded: (String) -> Unit,
    viewModel: ScannerViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(viewModel, lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            viewModel.effects.collect { effect ->
                when (effect) {
                    is ScannerEffect.AccountAdded -> {
                        view.performHapticFeedback(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                                HapticFeedbackConstants.CONFIRM
                            } else {
                                HapticFeedbackConstants.VIRTUAL_KEY
                            },
                        )
                        onAccountAdded(effect.label)
                    }
                }
            }
        }
    }

    ScannerScreen(
        state = state,
        onBack = onBack,
        onManualEntry = onManualEntry,
        onQrDetected = viewModel::onQrDetected,
    )
}

@Composable
private fun ScannerScreen(
    state: ScannerUiState,
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    onQrDetected: (String) -> Unit,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val hasCamera = remember { context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY) }
    var permission by rememberSaveable { mutableStateOf(currentPermission(context)) }
    var cameraFailed by rememberSaveable { mutableStateOf(false) }
    // Bumped by "Try again" to tear down and rebuild the camera pipeline.
    var cameraAttempt by rememberSaveable { mutableIntStateOf(0) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permission = when {
            granted -> CameraPermission.Granted
            activity?.shouldShowRationale() == true -> CameraPermission.Denied
            else -> CameraPermission.PermanentlyDenied
        }
    }

    LaunchedEffect(Unit) {
        if (hasCamera && permission == CameraPermission.Unknown) launcher.launch(Manifest.permission.CAMERA)
    }
    // The user may grant the permission from system settings and come back.
    LifecycleResumeEffect(Unit) {
        if (currentPermission(context) == CameraPermission.Granted) permission = CameraPermission.Granted
        onPauseOrDispose { }
    }

    val back = stringResource(R.string.scan_back)
    when {
        !hasCamera -> StatePage(
            icon = BinarIcons.CameraOff,
            title = stringResource(R.string.scan_no_camera_title),
            body = stringResource(R.string.scan_no_camera_body),
            onBack = onBack,
            backLabel = back,
        ) {
            BinarButton(stringResource(R.string.scan_manual), onManualEntry, Modifier.fillMaxWidth())
        }
        cameraFailed -> StatePage(
            icon = BinarIcons.CameraOff,
            title = stringResource(R.string.scan_camera_failed_title),
            body = stringResource(R.string.scan_camera_failed_body),
            onBack = onBack,
            backLabel = back,
        ) {
            BinarButton(
                stringResource(R.string.scan_retry),
                onClick = {
                    cameraFailed = false
                    cameraAttempt++
                },
                modifier = Modifier.fillMaxWidth(),
            )
            ManualEntryActions(onManualEntry)
        }
        permission == CameraPermission.Granted -> CameraPage(
            state = state,
            cameraAttempt = cameraAttempt,
            onBack = onBack,
            onManualEntry = onManualEntry,
            onQrDetected = onQrDetected,
            onCameraError = { cameraFailed = true },
        )
        permission == CameraPermission.PermanentlyDenied -> StatePage(
            icon = BinarIcons.CameraOff,
            title = stringResource(R.string.scan_denied_title),
            body = stringResource(R.string.scan_camera_purpose),
            onBack = onBack,
            backLabel = back,
            extra = { PermissionSteps() },
        ) {
            BinarButton(stringResource(R.string.scan_denied_open_settings), { context.openAppSettings() }, Modifier.fillMaxWidth())
            ManualEntryActions(onManualEntry)
        }
        else -> StatePage(
            icon = BinarIcons.Scan,
            title = stringResource(R.string.scan_permission_title),
            body = stringResource(R.string.scan_camera_purpose),
            onBack = onBack,
            backLabel = back,
        ) {
            BinarButton(
                stringResource(R.string.scan_permission_grant),
                { launcher.launch(Manifest.permission.CAMERA) },
                Modifier.fillMaxWidth(),
            )
            ManualEntryActions(onManualEntry)
        }
    }
}

/** Outline "Masukkan kunci manual" + the reassurance caption under the state-page actions. */
@Composable
private fun ColumnScope.ManualEntryActions(onManualEntry: () -> Unit) {
    BinarButton(
        stringResource(R.string.scan_manual),
        onManualEntry,
        Modifier.fillMaxWidth(),
        variant = ButtonVariant.Outline,
    )
    Caption(stringResource(R.string.scan_without_camera), Modifier.padding(top = 4.dp))
}

/** The numbered "how to allow the camera" list on the permission-denied page. */
@Composable
private fun PermissionSteps() {
    val c = Binar.colors
    val emphasis = SpanStyle(fontWeight = FontWeight.Medium, color = c.textPrimary)
    val steps = listOf(
        AnnotatedString(stringResource(R.string.scan_denied_step_1)),
        formatAnnotated(stringResource(R.string.scan_denied_step_2), stringResource(R.string.scan_denied_step_2_target), emphasis),
        formatAnnotated(stringResource(R.string.scan_denied_step_3), stringResource(R.string.scan_denied_step_3_target), emphasis),
    )
    val style = BinarType.Body14.copy(lineHeight = (14 * 1.7).sp)
    Column(Modifier.padding(top = 4.dp)) {
        steps.forEachIndexed { index, step ->
            Row {
                Text(
                    "${index + 1}.",
                    style = style,
                    color = c.textSecondary,
                    textAlign = TextAlign.End,
                    modifier = Modifier.width(20.dp).padding(end = 5.dp),
                )
                Text(step, style = style, color = c.textSecondary)
            }
        }
    }
}

@Composable
private fun CameraPage(
    state: ScannerUiState,
    cameraAttempt: Int,
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    onQrDetected: (String) -> Unit,
    onCameraError: () -> Unit,
) {
    LightStatusBarIcons()
    val torch = rememberCameraTorch()
    Column(Modifier.fillMaxSize().background(ScannerPage)) {
        CameraHeader(torch, onBack)
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds(),
        ) {
            key(cameraAttempt) {
                QrCameraPreview(
                    onQrDetected = onQrDetected,
                    onCameraError = onCameraError,
                    torch = torch,
                    background = ScannerPage,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Column(
                Modifier.fillMaxSize().padding(bottom = 40.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Viewfinder()
                Text(
                    stringResource(R.string.scan_hint),
                    style = BinarType.Body14,
                    color = ScannerHint,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 260.dp),
                )
            }
        }
        StatusPanel(state, onManualEntry)
    }
}

@Composable
private fun CameraHeader(torch: CameraTorch, onBack: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 8.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BinarIconButton(BinarIcons.Back, stringResource(R.string.scan_back), onBack, tint = Color.White)
        Text(
            stringResource(R.string.scan_title),
            style = BinarType.Title17,
            color = Color.White,
            maxLines = 1,
            modifier = Modifier.weight(1f).semantics { heading() },
        )
        if (torch.isAvailable) {
            BinarIconButton(
                icon = BinarIcons.Flashlight,
                contentDescription = stringResource(if (torch.isOn) R.string.scan_torch_off else R.string.scan_torch_on),
                onClick = torch::toggle,
                tint = if (torch.isOn) ScannerPage else Color.White,
                background = if (torch.isOn) Color.White else Color.Transparent,
            )
        }
    }
}

/** Bottom sheet: scan error (if any), what is supported, and the manual-entry escape hatch. */
@Composable
private fun StatusPanel(state: ScannerUiState, onManualEntry: () -> Unit) {
    val c = Binar.colors
    Column(
        Modifier
            .fillMaxWidth()
            .clip(BinarShapes.ContentSheet)
            .background(c.sheet)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 28.dp)
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        val error = state.error
        when {
            state.isSaving -> Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), color = c.accent, trackColor = c.hairline, strokeWidth = 2.dp)
                Text(stringResource(R.string.scan_saving), style = BinarType.Label14, color = c.textPrimary)
            }
            error != null -> Callout(
                text = stringResource(error.body),
                title = stringResource(error.title),
                tone = CalloutTone.Danger,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Assertive },
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Overline(stringResource(R.string.scan_supported_label))
            Text(stringResource(R.string.scan_supported_body), style = BinarType.Body13, color = c.textMuted)
        }
        BinarButton(
            stringResource(R.string.scan_manual_long),
            onManualEntry,
            Modifier.fillMaxWidth(),
            variant = ButtonVariant.Outline,
        )
    }
}

/**
 * 240dp window: four 36dp corner brackets (3dp, 16dp outer radius) and a scan line that
 * sweeps top to bottom. The camera outside the window is dimmed towards the page colour.
 */
@Composable
private fun Viewfinder() {
    val context = LocalContext.current
    val animate = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    }
    val travel = if (animate) {
        rememberInfiniteTransition(label = "scan").animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(durationMillis = 1_800, easing = CubicBezierEasing(0.45f, 0f, 0.55f, 1f)),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "scanLine",
        )
    } else {
        null
    }

    Box(
        Modifier
            .size(240.dp)
            .drawBehind {
                // Everything but the window, so the dimming spans the whole camera area.
                val dim = Path().apply {
                    fillType = PathFillType.EvenOdd
                    addRect(Rect(-size.width * 10, -size.height * 10, size.width * 11, size.height * 11))
                    addRoundRect(RoundRect(Rect(Offset.Zero, size), CornerRadius(16.dp.toPx())))
                }
                drawPath(dim, ScannerPage.copy(alpha = 0.55f))
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 3.dp.toPx()
            val half = stroke / 2
            val arm = 36.dp.toPx()
            val r = 16.dp.toPx() - half
            val corner = Path().apply {
                moveTo(half, arm)
                lineTo(half, half + r)
                arcTo(Rect(half, half, half + 2 * r, half + 2 * r), 180f, 90f, false)
                lineTo(arm, half)
            }
            val center = Offset(size.width / 2, size.height / 2)
            for ((sx, sy) in listOf(1f to 1f, -1f to 1f, 1f to -1f, -1f to -1f)) {
                scale(sx, sy, pivot = center) { drawPath(corner, Color.White, style = Stroke(stroke)) }
            }
        }
        Box(
            Modifier
                .padding(start = 14.dp, end = 14.dp, top = 2.dp)
                .fillMaxWidth()
                .height(2.dp)
                .graphicsLayer {
                    translationY = (travel?.value ?: 0f) * 236.dp.toPx()
                    alpha = 0.9f
                }
                .background(ScanLine, RoundedCornerShape(2.dp)),
        )
    }
}

/** Over the dark camera page the status-bar icons must be light, whatever the app theme. */
@Composable
private fun LightStatusBarIcons() {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    DisposableEffect(activity, view) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val previous = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = previous }
    }
}

private fun currentPermission(context: Context): CameraPermission =
    if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
        CameraPermission.Granted
    } else {
        CameraPermission.Unknown
    }

private fun Activity.shouldShowRationale(): Boolean =
    shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)

private fun Context.openAppSettings() {
    startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
}
