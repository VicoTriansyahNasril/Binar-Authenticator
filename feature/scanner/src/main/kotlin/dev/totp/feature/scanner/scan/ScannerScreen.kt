package dev.totp.feature.scanner.scan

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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.NoPhotography
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.totp.core.designsystem.component.IconBadge
import dev.totp.core.designsystem.component.MessagePanel
import dev.totp.feature.scanner.R

private enum class CameraPermission { Unknown, Granted, Denied, PermanentlyDenied }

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

    val cameraLive = hasCamera && !cameraFailed && permission == CameraPermission.Granted
    if (cameraLive) {
        LightSystemBarIcons()
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            key(cameraAttempt) {
                QrCameraPreview(
                    onQrDetected = onQrDetected,
                    onCameraError = { cameraFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Viewfinder(Modifier.fillMaxSize())
            CameraTopBar(onBack, Modifier.align(Alignment.TopStart))
            StatusPanel(state, onManualEntry, Modifier.align(Alignment.BottomCenter))
        }
    } else {
        PanelScaffold(onBack = onBack) {
            when {
                !hasCamera -> CenteredPanel(
                    icon = Icons.Outlined.NoPhotography,
                    title = stringResource(R.string.scan_no_camera_title),
                    body = stringResource(R.string.scan_no_camera_body),
                    primaryLabel = stringResource(R.string.scan_manual),
                    onPrimary = onManualEntry,
                )
                cameraFailed -> CenteredPanel(
                    icon = Icons.Outlined.NoPhotography,
                    title = stringResource(R.string.scan_camera_failed_title),
                    body = stringResource(R.string.scan_camera_failed_body),
                    primaryLabel = stringResource(R.string.scan_retry),
                    onPrimary = {
                        cameraFailed = false
                        cameraAttempt++
                    },
                    secondaryLabel = stringResource(R.string.scan_manual),
                    onSecondary = onManualEntry,
                )
                permission == CameraPermission.PermanentlyDenied -> CenteredPanel(
                    icon = Icons.Outlined.PhotoCamera,
                    title = stringResource(R.string.scan_permission_denied_title),
                    body = stringResource(R.string.scan_permission_denied_body),
                    primaryLabel = stringResource(R.string.scan_permission_open_settings),
                    onPrimary = { context.openAppSettings() },
                    secondaryLabel = stringResource(R.string.scan_manual),
                    onSecondary = onManualEntry,
                )
                else -> CenteredPanel(
                    icon = Icons.Outlined.PhotoCamera,
                    title = stringResource(R.string.scan_permission_title),
                    body = stringResource(R.string.scan_permission_body),
                    primaryLabel = stringResource(R.string.scan_permission_grant),
                    onPrimary = { launcher.launch(Manifest.permission.CAMERA) },
                    secondaryLabel = stringResource(R.string.scan_manual),
                    onSecondary = onManualEntry,
                )
            }
        }
    }
}

/** Over the dark camera feed the status-bar icons must be light, whatever the app theme. */
@Composable
private fun LightSystemBarIcons() {
    val activity = LocalActivity.current ?: return
    val view = LocalView.current
    DisposableEffect(activity, view) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        val previous = controller.isAppearanceLightStatusBars
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = previous }
    }
}

@Composable
private fun CameraTopBar(onBack: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onBack,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = Color.Black.copy(alpha = 0.35f),
                contentColor = Color.White,
            ),
        ) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.scan_back))
        }
        Spacer(Modifier.width(8.dp))
        Text(stringResource(R.string.scan_title), style = MaterialTheme.typography.titleMedium, color = Color.White)
    }
}

@Composable
private fun StatusPanel(state: ScannerUiState, onManualEntry: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            Modifier.navigationBarsPadding().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AnimatedContent(
                targetState = state,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                contentKey = { s -> s.isSaving to s.error },
                label = "status",
            ) { s ->
                when {
                    s.isSaving -> Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(R.string.scan_saving), style = MaterialTheme.typography.titleSmall)
                    }
                    s.error != null -> MessagePanel(
                        title = stringResource(s.error.title),
                        body = stringResource(s.error.body),
                    )
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(
                            Icons.Outlined.QrCodeScanner,
                            size = 44.dp,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(stringResource(R.string.scan_hint_title), style = MaterialTheme.typography.titleSmall)
                            Text(
                                stringResource(R.string.scan_hint_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            FilledTonalButton(onClick = onManualEntry, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.scan_manual))
            }
        }
    }
}

/** Dims everything except a centred square and marks it with rounded corner brackets. */
@Composable
private fun Viewfinder(modifier: Modifier) {
    Canvas(modifier.graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
        // Leave room for the bottom panel: centre the window in the upper ~70%.
        val side = minOf(size.width * 0.70f, size.height * 0.42f)
        val center = Offset(size.width / 2, size.height * 0.40f)
        val topLeft = Offset(center.x - side / 2, center.y - side / 2)
        val radius = 28.dp.toPx()
        drawRect(Color.Black.copy(alpha = 0.55f))
        drawRoundRect(Color.Transparent, topLeft, Size(side, side), CornerRadius(radius), blendMode = BlendMode.Clear)

        val arm = side * 0.16f
        val stroke = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
        val l = topLeft.x
        val t = topLeft.y
        val r = l + side
        val b = t + side
        listOf(
            Path().apply { moveTo(l, t + arm); lineTo(l, t + radius); quadraticTo(l, t, l + radius, t); lineTo(l + arm, t) },
            Path().apply { moveTo(r - arm, t); lineTo(r - radius, t); quadraticTo(r, t, r, t + radius); lineTo(r, t + arm) },
            Path().apply { moveTo(r, b - arm); lineTo(r, b - radius); quadraticTo(r, b, r - radius, b); lineTo(r - arm, b) },
            Path().apply { moveTo(l + arm, b); lineTo(l + radius, b); quadraticTo(l, b, l, b - radius); lineTo(l, b - arm) },
        ).forEach { drawPath(it, Color.White, style = stroke) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PanelScaffold(onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.scan_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.scan_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
private fun CenteredPanel(
    icon: ImageVector,
    title: String,
    body: String,
    primaryLabel: String,
    onPrimary: () -> Unit,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
) {
    Column(
        Modifier.widthIn(max = 420.dp).padding(horizontal = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.size(96.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(40.dp))
        }
        Spacer(Modifier.height(24.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(
            body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(28.dp))
        Button(onClick = onPrimary, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(primaryLabel) }
        if (secondaryLabel != null && onSecondary != null) {
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = onSecondary, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                Icon(Icons.Outlined.Keyboard, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text(secondaryLabel)
            }
        }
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
