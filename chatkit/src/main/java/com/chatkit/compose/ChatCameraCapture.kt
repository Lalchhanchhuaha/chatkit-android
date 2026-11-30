package com.chatkit.compose

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.graphics.Rect as AndroidRect
import android.util.Log
import android.util.Rational
import android.view.GestureDetector
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.core.ViewPort
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import java.util.concurrent.TimeUnit
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Full-screen chat camera: live capture with CameraX, then inline review with caption/send.
 * Submission is delivered only after the dialog dismisses.
 */
@Composable
internal fun ChatCameraCaptureDialog(
    theme: ChatTheme,
    showsVideoAttachments: Boolean,
    sessionKey: Int,
    onDismiss: () -> Unit,
    onCaptured: (CapturedMedia) -> Unit,
) {
    val context = LocalContext.current
    val application = context.applicationContext as Application
    val viewModel: ChatCameraViewModel = viewModel(
        key = "chat-camera-$sessionKey",
        factory = ChatCameraViewModel.Factory(application, showsVideoAttachments),
    )
    var dialogVisible by remember(sessionKey) { mutableStateOf(true) }
    var pendingSubmit by remember(sessionKey) { mutableStateOf<CapturedMedia?>(null) }
    val submitted = remember(sessionKey) { AtomicBoolean(false) }

    if (dialogVisible) {
        Dialog(
            onDismissRequest = {
                viewModel.cancelAndCleanup()
                dialogVisible = false
                onDismiss()
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
            ),
        ) {
            ChatCameraDestination(
                theme = theme,
                showsVideoAttachments = showsVideoAttachments,
                viewModel = viewModel,
                onClose = {
                    viewModel.cancelAndCleanup()
                    dialogVisible = false
                    onDismiss()
                },
                onSubmitCapture = { capture ->
                    if (!submitted.compareAndSet(false, true)) return@ChatCameraDestination
                    pendingSubmit = capture
                    dialogVisible = false
                },
            )
        }
    }

    // Deliver after the dialog is gone so teardown cannot re-enter the capture callback.
    LaunchedEffect(sessionKey, dialogVisible, pendingSubmit) {
        val capture = pendingSubmit ?: return@LaunchedEffect
        if (dialogVisible) return@LaunchedEffect
        onCaptured(capture)
        pendingSubmit = null
        onDismiss()
    }
}

@Composable
private fun ChatCameraDestination(
    theme: ChatTheme,
    showsVideoAttachments: Boolean,
    viewModel: ChatCameraViewModel,
    onClose: () -> Unit,
    onSubmitCapture: (CapturedMedia) -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = context as? Activity
    val dialogWindow = (view.parent as? DialogWindowProvider)?.window

    DisposableEffect(dialogWindow) {
        val previousMode = dialogWindow?.attributes?.softInputMode
        // Edge-to-edge dialog still needs adjustResize so IME insets are dispatched.
        dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val controller = dialogWindow?.let { WindowInsetsControllerCompat(it, view) }
        val previousAppearance = controller?.isAppearanceLightStatusBars
        if (dialogWindow != null) {
            WindowCompat.setDecorFitsSystemWindows(dialogWindow, false)
            controller?.isAppearanceLightStatusBars = false
            controller?.isAppearanceLightNavigationBars = false
        }
        onDispose {
            if (previousMode != null) {
                dialogWindow.setSoftInputMode(previousMode)
            }
            if (previousAppearance != null) {
                controller.isAppearanceLightStatusBars = previousAppearance
                controller.isAppearanceLightNavigationBars = previousAppearance
            }
        }
    }

    // Keep activity bars consistent when the dialog is shown.
    DisposableEffect(Unit) {
        val window = activity?.window
        val controller = window?.let { WindowInsetsControllerCompat(it, view) }
        val previousAppearance = controller?.isAppearanceLightStatusBars
        WindowCompat.setDecorFitsSystemWindows(window ?: return@DisposableEffect onDispose {}, false)
        controller?.isAppearanceLightStatusBars = false
        controller?.isAppearanceLightNavigationBars = false
        onDispose {
            if (previousAppearance != null) {
                controller.isAppearanceLightStatusBars = previousAppearance
                controller.isAppearanceLightNavigationBars = previousAppearance
            }
        }
    }

    BackHandler {
        when (viewModel.cameraState) {
            is ChatCameraState.Reviewing, ChatCameraState.ExportingTrim -> viewModel.retake()
            else -> onClose()
        }
    }

    val cameraPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.onPermissionGranted()
        } else {
            val permanently = activity?.let {
                !it.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
            } == true
            viewModel.onPermissionDenied(permanently)
        }
    }

    LaunchedEffect(Unit) {
        when {
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED -> viewModel.onPermissionGranted()
            else -> cameraPermission.launch(Manifest.permission.CAMERA)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when (val state = viewModel.cameraState) {
            ChatCameraState.RequestingPermission -> {
                if (viewModel.permissionDeniedPermanently) {
                    CameraAccessNeededDialog(
                        onSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", context.packageName, null),
                            )
                            context.startActivity(intent)
                            onClose()
                        },
                        onCancel = onClose,
                    )
                } else {
                    // The system permission sheet supplies its own progress. Keep
                    // the camera destination visually stable instead of flashing a
                    // circular loader behind it.
                    CameraPermissionBackground(onClose = onClose)
                }
            }
            ChatCameraState.Live -> {
                LiveCameraScreen(
                    theme = theme,
                    showsVideoAttachments = showsVideoAttachments,
                    viewModel = viewModel,
                    onClose = onClose,
                )
            }
            is ChatCameraState.Reviewing -> {
                ReviewScreen(
                    theme = theme,
                    capture = state.capture,
                    viewModel = viewModel,
                    onRetake = { viewModel.retake() },
                    onSend = {
                        viewModel.submit(onSubmitCapture)
                    },
                )
            }
            ChatCameraState.ExportingTrim -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = theme.accentColor)
                        Spacer(Modifier.height(12.dp))
                        Text("Preparing video…", color = Color.White)
                    }
                }
            }
        }

        if (viewModel.cameraUnavailable) {
            CameraUnavailableDialog(onCancel = onClose)
        }
    }
}

@Composable
private fun CameraPermissionBackground(onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        CameraChromeButton(
            contentDescription = "Close",
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(start = 18.dp, top = 14.dp),
        ) {
            Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
        }
    }
}

private data class CameraBindingConfig(
    val lensFacingFront: Boolean,
    val captureMode: CaptureMode,
)

private const val CAMERA_LOG_TAG = "ChatKitCamera"

// iOS CameraCapturePicker focus chrome: focusColor / focusLockColor (systemYellow).
private val FocusYellow = Color(0xFFFFDA03)
private val FocusLockYellow = Color(0xFFFFCC00)

/**
 * iOS CameraCapturePicker parity: focus box, EV sun track, and AE/AF lock state
 * for the live viewfinder. EV is clamped to ±2 EV like `exposureDragBiasLimit`.
 */
private class FocusExposureState {
    var visible by mutableStateOf(false)
    var locked by mutableStateOf(false)
    var adjusting by mutableStateOf(false)
    var hideToken by mutableIntStateOf(0)
    var pointX by mutableFloatStateOf(0f)
    var pointY by mutableFloatStateOf(0f)
    var exposureSupported by mutableStateOf(false)
    var ev by mutableFloatStateOf(0f)
    var minEv by mutableFloatStateOf(0f)
    var maxEv by mutableFloatStateOf(0f)
    var evPerStep by mutableFloatStateOf(1f)
    var minIndex = 0
    var maxIndex = 0
    var index = 0

    fun show(x: Float, y: Float) {
        pointX = x
        pointY = y
        visible = true
        hideToken++
    }

    fun resetFor(info: CameraInfo) {
        visible = false
        locked = false
        adjusting = false
        ev = 0f
        index = 0
        val exposure = info.exposureState
        val stepRational = exposure.exposureCompensationStep
        val step = stepRational.numerator.toFloat() / stepRational.denominator.toFloat()
        if (!exposure.isExposureCompensationSupported || step <= 0f) {
            exposureSupported = false
            return
        }
        val range = exposure.exposureCompensationRange
        val limit = floor(2f / step).toInt()
        minIndex = maxOf(range.lower, -limit)
        maxIndex = minOf(range.upper, limit)
        evPerStep = step
        minEv = minIndex * step
        maxEv = maxIndex * step
        exposureSupported = maxIndex > minIndex
    }
}

private fun Camera.applyExposure(state: FocusExposureState) {
    val target = (state.ev / state.evPerStep).roundToInt().coerceIn(state.minIndex, state.maxIndex)
    if (target == state.index) return
    state.index = target
    runCatching { cameraControl.setExposureCompensationIndex(target) }
}

@Composable
private fun FocusExposureChrome(state: FocusExposureState) {
    val density = LocalDensity.current
    AnimatedVisibility(
        visible = state.visible,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(animationSpec = tween(180)),
        exit = fadeOut(animationSpec = tween(280)),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val tint = if (state.locked) FocusLockYellow else FocusYellow
            val x = with(density) { state.pointX.toDp() }
            val y = with(density) { state.pointY.toDp() }
            val boxSize = 72.dp
            val half = boxSize / 2
            Box(
                Modifier
                    .offset(x - half, y - half)
                    .size(boxSize)
                    .border(1.5.dp, tint),
            ) {
                if (state.locked) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Focus and exposure locked",
                        tint = tint,
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 4.dp, bottom = 4.dp)
                            .size(12.dp),
                    )
                }
            }
            if (state.exposureSupported) {
                val trackHeight = 120.dp
                val trackWidth = 1.5.dp
                val sunSide = 22.dp
                val gap = 10.dp
                // Track sits right of the box, flipping left near the trailing edge (iOS).
                val placeOnRight = x < maxWidth - 56.dp
                val trackX = if (placeOnRight) {
                    x + half + gap + trackWidth / 2
                } else {
                    x - half - gap - trackWidth / 2
                }
                val span = (state.maxEv - state.minEv).coerceAtLeast(0.0001f)
                val normalized = ((state.ev - state.minEv) / span).coerceIn(0f, 1f)
                val trackBottom = y + trackHeight / 2
                val sunCenterY = trackBottom - trackHeight * normalized
                Box(
                    Modifier
                        .offset(trackX - trackWidth / 2, y - trackHeight / 2)
                        .size(trackWidth, trackHeight)
                        .background(tint.copy(alpha = 0.85f)),
                )
                Canvas(
                    Modifier
                        .offset(trackX - sunSide / 2, sunCenterY - sunSide / 2)
                        .size(sunSide),
                ) {
                    drawSunGlyph(tint)
                }
            }
        }
    }
}

private fun DrawScope.drawSunGlyph(color: Color) {
    val center = Offset(size.width / 2f, size.height / 2f)
    val side = size.minDimension
    drawCircle(color = color, radius = side * 0.2f, center = center)
    for (i in 0 until 8) {
        val angle = Math.toRadians(i * 45.0)
        val dx = cos(angle).toFloat()
        val dy = sin(angle).toFloat()
        drawLine(
            color = color,
            start = Offset(center.x + dx * side * 0.32f, center.y + dy * side * 0.32f),
            end = Offset(center.x + dx * side * 0.46f, center.y + dy * side * 0.46f),
            strokeWidth = side * 0.08f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
private fun LiveCameraScreen(
    theme: ChatTheme,
    showsVideoAttachments: Boolean,
    viewModel: ChatCameraViewModel,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember { ContextCompat.getMainExecutor(context) }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val scope = rememberCoroutineScope()

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var videoCapture by remember { mutableStateOf<VideoCapture<Recorder>?>(null) }
    var activeRecording by remember { mutableStateOf<Recording?>(null) }
    var rebinding by remember { mutableStateOf(false) }
    var captureInFlight by remember { mutableStateOf(false) }
    var torchSupported by remember { mutableStateOf(false) }
    var minZoom by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(1f) }
    var currentZoom by remember { mutableFloatStateOf(1f) }
    var hasUltraWide by remember { mutableStateOf(false) }
    var boundConfig by remember { mutableStateOf<CameraBindingConfig?>(null) }
    // True while photo + video share one bound session. Cleared if the device refuses that combination.
    var dualCaptureSupported by remember { mutableStateOf(true) }
    val focusState = remember { FocusExposureState() }

    val audioPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { /* silent video allowed when denied */ }

    fun bindCamera(
        provider: ProcessCameraProvider,
        preview: PreviewView,
        config: CameraBindingConfig,
    ) {
        rebinding = true
        val previousConfig = boundConfig
        try {
            val selector = if (config.lensFacingFront) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            if (!provider.hasCamera(selector)) {
                if (previousConfig == null) {
                    viewModel.markCameraUnavailable()
                } else if (config.lensFacingFront != previousConfig.lensFacingFront) {
                    // Keep the still-running lens and put UI state back in sync.
                    viewModel.toggleLensFacing()
                }
                return
            }

            activeRecording?.stop()
            activeRecording = null
            viewModel.updateRecording(false)
            provider.unbindAll()

            val photoMode = config.captureMode == CaptureMode.PHOTO
            // iOS keeps the same 4:3 sensor crop for both modes. Switching the
            // preview to 16:9 for video changes the field of view and makes the
            // mode toggle visibly jump.
            val sensorAspect = AspectRatio.RATIO_4_3
            val rotation = preview.display?.rotation
                ?: android.view.Surface.ROTATION_0
            val aspectStrategy = AspectRatioStrategy(
                sensorAspect,
                AspectRatioStrategy.FALLBACK_RULE_AUTO,
            )
            // Preview stays moderate; stills use the highest 4:3 frame so chat
            // photos match native Camera quality (review still opens on save).
            val previewResolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(aspectStrategy)
                .build()
            val photoResolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(aspectStrategy)
                .setResolutionStrategy(ResolutionStrategy.HIGHEST_AVAILABLE_STRATEGY)
                .build()
            val previewUseCase = Preview.Builder()
                .setResolutionSelector(previewResolutionSelector)
                .setTargetRotation(rotation)
                .build()
                .also { it.surfaceProvider = preview.surfaceProvider }

            val groupBuilder = UseCaseGroup.Builder()
                .addUseCase(previewUseCase)
                // Do not depend on PreviewView.viewPort being ready during the first
                // bind. An explicit portrait 3:4 viewport keeps preview and capture
                // geometry identical from the first frame.
                .setViewPort(
                    ViewPort.Builder(Rational(3, 4), rotation)
                        .setScaleType(ViewPort.FILL_CENTER)
                        .build(),
                )

            fun addCaptureUseCases(builder: UseCaseGroup.Builder, withPhoto: Boolean, withVideo: Boolean) {
                imageCapture = null
                videoCapture = null
                if (withPhoto) {
                    val image = ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                        .setResolutionSelector(photoResolutionSelector)
                        .setTargetRotation(rotation)
                        .build()
                    imageCapture = image
                    builder.addUseCase(image)
                }
                if (withVideo) {
                    // Prefer UHD → FHD → HD so devices that support higher
                    // resolutions capture above the previous HD-only cap.
                    val recorder = Recorder.Builder()
                        .setQualitySelector(
                            QualitySelector.fromOrderedList(
                                listOf(Quality.UHD, Quality.FHD, Quality.HD),
                                FallbackStrategy.lowerQualityOrHigherThan(Quality.HD),
                            ),
                        )
                        .build()
                    val video = VideoCapture.Builder(recorder)
                        .setTargetRotation(rotation)
                        .build()
                    videoCapture = video
                    builder.addUseCase(video)
                }
            }

            // Photo and video outputs share one session, as on iOS (both stay attached),
            // so switching modes does not tear the session down and blank the preview.
            val dualBindRequested = showsVideoAttachments && dualCaptureSupported
            addCaptureUseCases(
                builder = groupBuilder,
                withPhoto = photoMode,
                withVideo = showsVideoAttachments && (!photoMode || dualBindRequested),
            )
            val bound = try {
                provider.bindToLifecycle(lifecycleOwner, selector, groupBuilder.build())
            } catch (e: IllegalArgumentException) {
                if (!dualBindRequested) throw e
                // This device cannot stream preview + photo + video together. Bind per mode
                // (the previous behavior) and remember that for the rest of this session.
                Log.w(CAMERA_LOG_TAG, "Photo+Video shared bind unsupported; using per-mode binding", e)
                dualCaptureSupported = false
                provider.unbindAll()
                val modeIsPhoto = viewModel.captureMode == CaptureMode.PHOTO
                val fallbackBuilder = UseCaseGroup.Builder()
                    .addUseCase(previewUseCase)
                    .setViewPort(
                        ViewPort.Builder(Rational(3, 4), rotation)
                            .setScaleType(ViewPort.FILL_CENTER)
                            .build(),
                    )
                addCaptureUseCases(
                    builder = fallbackBuilder,
                    withPhoto = modeIsPhoto,
                    withVideo = showsVideoAttachments && !modeIsPhoto,
                )
                provider.bindToLifecycle(lifecycleOwner, selector, fallbackBuilder.build())
            }
            boundConfig = if (dualCaptureSupported) {
                config
            } else {
                config.copy(captureMode = viewModel.captureMode)
            }
            viewModel.markCameraAvailable()
            camera = bound
            focusState.resetFor(bound.cameraInfo)
            // Let CameraX own AF/AE. Camera2 CaptureRequest overrides for continuous
            // AF blocked tap-to-focus and underexposed the preview on several OEMs.
            runCatching { bound.cameraControl.cancelFocusAndMetering() }
            torchSupported = bound.cameraInfo.hasFlashUnit()
            if (!torchSupported) {
                viewModel.disableFlash()
                runCatching { bound.cameraControl.enableTorch(false) }
            }
            val zoomState = bound.cameraInfo.zoomState.value
            minZoom = zoomState?.minZoomRatio ?: 1f
            maxZoom = (zoomState?.maxZoomRatio ?: 1f).coerceAtMost(8f)
            currentZoom = zoomState?.zoomRatio ?: 1f
            hasUltraWide = minZoom <= 0.6f
            // Prefer normal 1x when available.
            if (!config.lensFacingFront && abs(currentZoom - 1f) > 0.05f && minZoom <= 1f && maxZoom >= 1f) {
                runCatching { bound.cameraControl.setZoomRatio(1f) }
                currentZoom = 1f
            }
            if (viewModel.flashEnabled && torchSupported && config.captureMode == CaptureMode.PHOTO) {
                // Photo flash is applied per capture; torch used for video.
            }
        } catch (e: Exception) {
            // Without this log, a failed Photo/Video switch silently reverts to the old mode.
            Log.e(
                CAMERA_LOG_TAG,
                "Camera bind failed (mode=${config.captureMode}, front=${config.lensFacingFront})",
                e,
            )
            camera = null
            imageCapture = null
            videoCapture = null
            boundConfig = null
            if (previousConfig == null) {
                viewModel.markCameraUnavailable()
            } else {
                // Revert the requested state. The keyed effect will perform one
                // clean recovery bind using the last known-good configuration.
                if (viewModel.lensFacingFront != previousConfig.lensFacingFront) {
                    viewModel.toggleLensFacing()
                }
                if (viewModel.captureMode != previousConfig.captureMode) {
                    viewModel.updateCaptureMode(previousConfig.captureMode)
                }
            }
        } finally {
            rebinding = false
        }
    }

    // Resolve ProcessCameraProvider once per live-camera lifetime. Re-fetching it
    // for every lens/mode switch adds latency and creates avoidable bind races.
    LaunchedEffect(Unit) {
        cameraProvider = runCatching {
            withContext(Dispatchers.IO) {
                ProcessCameraProvider.getInstance(context).get()
            }
        }.getOrElse {
            viewModel.markCameraUnavailable()
            null
        }
    }

    LaunchedEffect(
        previewView,
        cameraProvider,
        viewModel.lensFacingFront,
        viewModel.captureMode,
        showsVideoAttachments,
    ) {
        val preview = previewView ?: return@LaunchedEffect
        val provider = cameraProvider ?: return@LaunchedEffect
        // With photo + video bound together, a Photo/Video switch never rebinds (iOS-like, no blank frame).
        val requestedConfig = CameraBindingConfig(
            lensFacingFront = viewModel.lensFacingFront,
            captureMode = if (showsVideoAttachments && dualCaptureSupported) {
                CaptureMode.PHOTO
            } else {
                viewModel.captureMode
            },
        )
        if (requestedConfig == boundConfig) {
            rebinding = false
            return@LaunchedEffect
        }
        // Wait for AndroidView layout without posting a callback that could outlive this screen.
        withFrameNanos { }
        if (isActive) bindCamera(provider, preview, requestedConfig)
    }

    DisposableEffect(Unit) {
        onDispose {
            activeRecording?.stop()
            activeRecording = null
            runCatching { cameraProvider?.unbindAll() }
            cameraProvider = null
            cameraExecutor.shutdown()
        }
    }

    // iOS hides focus chrome ~2.2s after the last interaction, but keeps it while locked or adjusting EV.
    LaunchedEffect(focusState.hideToken, focusState.visible, focusState.locked, focusState.adjusting) {
        if (focusState.visible && !focusState.locked && !focusState.adjusting) {
            delay(2_200)
            focusState.visible = false
        }
    }

    // iOS uses one WhatsApp-style 3:4 portrait viewfinder in both modes.
    val viewfinderAspectRatio = 3f / 4f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 18.dp, end = 18.dp, top = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CameraChromeButton(
                contentDescription = "Close",
                onClick = {
                    activeRecording?.stop()
                    onClose()
                },
            ) {
                Icon(Icons.Default.Close, contentDescription = null, tint = Color.White)
            }
            Spacer(Modifier.weight(1f))
            CameraChromeButton(
                contentDescription = if (torchSupported) {
                    if (viewModel.flashEnabled) "Flash on" else "Flash off"
                } else {
                    "Flash unavailable"
                },
                enabled = torchSupported,
                onClick = {
                    viewModel.toggleFlash()
                    val cam = camera
                    if (viewModel.isRecording && cam != null && cam.cameraInfo.hasFlashUnit()) {
                        runCatching {
                            cam.cameraControl.enableTorch(viewModel.flashEnabled)
                        }
                    }
                },
            ) {
                Icon(
                    painter = painterResource(
                        if (viewModel.flashEnabled) R.drawable.flash_on else R.drawable.flash_off,
                    ),
                    contentDescription = null,
                    tint = if (viewModel.flashEnabled) Color(0xFFFFD60A) else Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 64.dp)
                .aspectRatio(viewfinderAspectRatio)
                .clip(RoundedCornerShape(28.dp)),
            contentAlignment = Alignment.Center,
        ) {
            AndroidView(
                factory = { ctx ->
                    PreviewView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT,
                        )
                        // Container is 3:4 in both modes; FILL + shared ViewPort makes
                        // the JPEG/MP4 match the visible viewfinder.
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                        // TextureView respects the rounded iOS-style viewfinder mask.
                        implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                        val scaleDetector = ScaleGestureDetector(
                            ctx,
                            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                                override fun onScale(detector: ScaleGestureDetector): Boolean {
                                    val cam = camera ?: return false
                                    val next = (currentZoom * detector.scaleFactor)
                                        .coerceIn(minZoom, maxZoom)
                                    runCatching { cam.cameraControl.setZoomRatio(next) }
                                    currentZoom = next
                                    return true
                                }
                            },
                        )
                        val preview = this
                        val exposureTravelPx = 320f * ctx.resources.displayMetrics.density

                        fun meter(cam: Camera, x: Float, y: Float, lock: Boolean) {
                            val point = preview.meteringPointFactory.createPoint(x, y)
                            val builder = FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE,
                            )
                            if (lock) {
                                // Long press: hold AF/AE at this point until the next tap (iOS AE/AF lock).
                                builder.disableAutoCancel()
                            } else {
                                // Tap: focus and meter, then return to continuous tracking after a dwell.
                                builder.setAutoCancelDuration(3, TimeUnit.SECONDS)
                            }
                            runCatching {
                                cam.cameraControl.cancelFocusAndMetering()
                                cam.cameraControl.startFocusAndMetering(builder.build())
                            }
                        }

                        // iOS cameraTapped: a tap unlocks, focuses, and resets EV to 0.
                        fun tapFocus(cam: Camera, x: Float, y: Float) {
                            meter(cam, x, y, lock = false)
                            focusState.locked = false
                            focusState.ev = 0f
                            cam.applyExposure(focusState)
                            focusState.show(x, y)
                        }

                        val gestureDetector = GestureDetector(
                            ctx,
                            object : GestureDetector.SimpleOnGestureListener() {
                                override fun onDown(e: MotionEvent): Boolean = true

                                override fun onSingleTapUp(e: MotionEvent): Boolean {
                                    val cam = camera ?: return false
                                    tapFocus(cam, e.x, e.y)
                                    return true
                                }

                                // iOS cameraFocusLongPressed (0.45s): lock AF/AE and keep the chrome up.
                                override fun onLongPress(e: MotionEvent) {
                                    val cam = camera ?: return
                                    meter(cam, e.x, e.y, lock = true)
                                    focusState.locked = true
                                    preview.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                                    focusState.show(e.x, e.y)
                                }

                                // iOS exposurePanned: vertical drag adjusts EV; finger up = brighter.
                                override fun onScroll(
                                    e1: MotionEvent?,
                                    e2: MotionEvent,
                                    distanceX: Float,
                                    distanceY: Float,
                                ): Boolean {
                                    val cam = camera ?: return false
                                    if (!focusState.exposureSupported) return false
                                    if (abs(distanceY) < abs(distanceX)) return false
                                    // Dragging on a blank viewfinder focuses at the touch first, then adjusts EV.
                                    if (!focusState.visible && e1 != null) tapFocus(cam, e1.x, e1.y)
                                    focusState.adjusting = true
                                    val span = focusState.maxEv - focusState.minEv
                                    // ~320dp of finger travel sweeps the full (±2 EV) span.
                                    val delta = distanceY / exposureTravelPx * span
                                    focusState.ev = (focusState.ev + delta)
                                        .coerceIn(focusState.minEv, focusState.maxEv)
                                    cam.applyExposure(focusState)
                                    return true
                                }
                            },
                        )

                        setOnTouchListener { v, event ->
                            scaleDetector.onTouchEvent(event)
                            // Pinch zoom owns the gesture; drop any pending tap, long press, or drag.
                            if (scaleDetector.isInProgress) return@setOnTouchListener true
                            gestureDetector.onTouchEvent(event)
                            if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
                                focusState.adjusting = false
                                focusState.hideToken++
                            }
                            if (event.action == MotionEvent.ACTION_UP) v.performClick()
                            true
                        }
                        previewView = this
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .semantics { contentDescription = "Camera viewfinder" },
            )
            FocusExposureChrome(state = focusState)
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 174.dp)
                .height(44.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (hasUltraWide && !viewModel.lensFacingFront) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    LensChip(
                        label = "0.5",
                        selected = currentZoom <= 0.7f,
                        onClick = {
                            camera?.let {
                                runCatching { it.cameraControl.setZoomRatio(minZoom.coerceAtMost(0.5f)) }
                                currentZoom = minZoom.coerceAtMost(0.5f)
                            }
                        },
                    )
                    LensChip(
                        label = "1×",
                        selected = currentZoom in 0.85f..1.25f,
                        onClick = {
                            camera?.let {
                                runCatching { it.cameraControl.setZoomRatio(1f) }
                                currentZoom = 1f
                            }
                        },
                    )
                }
            }
        }

        if (showsVideoAttachments) {
            CameraModeSegmentedControl(
                selectedMode = viewModel.captureMode,
                enabled = !viewModel.isRecording && !rebinding,
                onSelectPhoto = {
                    if (viewModel.captureMode != CaptureMode.PHOTO) {
                        rebinding = true
                        viewModel.updateCaptureMode(CaptureMode.PHOTO)
                    }
                },
                onSelectVideo = {
                    if (ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        audioPermission.launch(Manifest.permission.RECORD_AUDIO)
                    }
                    if (viewModel.captureMode != CaptureMode.VIDEO) {
                        rebinding = true
                        viewModel.updateCaptureMode(CaptureMode.VIDEO)
                    }
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 8.dp),
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 74.dp),
            contentAlignment = Alignment.Center,
        ) {
            ShutterButton(
                isVideoMode = viewModel.captureMode == CaptureMode.VIDEO,
                isRecording = viewModel.isRecording,
                onClick = {
                    if (rebinding || captureInFlight) return@ShutterButton
                    when (viewModel.captureMode) {
                        CaptureMode.PHOTO -> {
                            val capture = imageCapture ?: return@ShutterButton
                            captureInFlight = true
                            val (id, file) = ChatCameraFiles.photoFile(context.cacheDir)
                            val options = ImageCapture.OutputFileOptions.Builder(file).build()
                            if (viewModel.flashEnabled && torchSupported) {
                                capture.flashMode = ImageCapture.FLASH_MODE_ON
                            } else {
                                capture.flashMode = ImageCapture.FLASH_MODE_OFF
                            }
                            capture.takePicture(
                                options,
                                cameraExecutor,
                                object : ImageCapture.OnImageSavedCallback {
                                    override fun onImageSaved(
                                        outputFileResults: ImageCapture.OutputFileResults,
                                    ) {
                                        // Open review immediately; 3:4 normalize continues in
                                        // the background so the captured still appears ASAP.
                                        scope.launch(Dispatchers.Main) {
                                            viewModel.onPhotoCaptured(id, file)
                                            runCatching { cameraProvider?.unbindAll() }
                                        }
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        ChatCameraFiles.deleteQuietly(file)
                                        scope.launch(Dispatchers.Main) {
                                            captureInFlight = false
                                        }
                                    }
                                },
                            )
                        }
                        CaptureMode.VIDEO -> {
                            val recording = activeRecording
                            if (recording != null) {
                                recording.stop()
                                return@ShutterButton
                            }
                            val capture = videoCapture ?: return@ShutterButton
                            val rotation = previewView?.display?.rotation
                                ?: android.view.Surface.ROTATION_0
                            capture.targetRotation = rotation
                            val (id, file) = ChatCameraFiles.videoFile(context.cacheDir)
                            val pending = AtomicBoolean(true)
                            var builder = capture.output
                                .prepareRecording(context, FileOutputOptions.Builder(file).build())
                            if (ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO,
                                ) == PackageManager.PERMISSION_GRANTED
                            ) {
                                builder = builder.withAudioEnabled()
                            }
                            activeRecording = builder.start(mainExecutor) { event ->
                                when (event) {
                                    is VideoRecordEvent.Start -> {
                                        viewModel.updateRecording(true)
                                        val cam = camera
                                        if (viewModel.flashEnabled &&
                                            cam != null &&
                                            cam.cameraInfo.hasFlashUnit()
                                        ) {
                                            runCatching { cam.cameraControl.enableTorch(true) }
                                        }
                                    }
                                    is VideoRecordEvent.Finalize -> {
                                        viewModel.updateRecording(false)
                                        activeRecording = null
                                        runCatching { camera?.cameraControl?.enableTorch(false) }
                                        if (event.hasError()) {
                                            ChatCameraFiles.deleteQuietly(file)
                                        } else if (pending.compareAndSet(true, false)) {
                                            captureInFlight = true
                                            viewModel.onVideoCaptured(id, file)
                                            runCatching { cameraProvider?.unbindAll() }
                                        }
                                    }
                                    else -> Unit
                                }
                            }
                        }
                    }
                },
            )
            CameraChromeButton(
                contentDescription = if (viewModel.lensFacingFront) {
                    "Switch to rear camera"
                } else {
                    "Switch to front camera"
                },
                enabled = !rebinding && !viewModel.isRecording,
                onClick = {
                    // Lock synchronously; waiting for the rebind effect leaves a
                    // frame where rapid double taps can queue contradictory binds.
                    if (!rebinding) {
                        rebinding = true
                        viewModel.toggleLensFacing()
                    }
                },
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 28.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.switch_camera),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(24.dp),
                )
            }
        }

        if (viewModel.isRecording) {
            Text(
                text = "REC",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 18.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.Red)
                    .padding(horizontal = 10.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun ReviewScreen(
    theme: ChatTheme,
    capture: CapturedMedia,
    viewModel: ChatCameraViewModel,
    onRetake: () -> Unit,
    onSend: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val sendEnabled = !viewModel.submitInFlight
    var isCropping by remember(capture.id) { mutableStateOf(false) }
    var cropRevision by remember(capture.id) { mutableIntStateOf(0) }
    val photoBitmap by produceState<android.graphics.Bitmap?>(
        null,
        capture.localFile,
        cropRevision,
        viewModel.reviewMediaRevision,
    ) {
        value = if (capture.mediaType == MediaType.Photo) {
            withContext(Dispatchers.IO) {
                // Keep decode modest so the first review frame lands quickly.
                decodeBitmapRespectingExif(
                    context,
                    capture.localFile.toUri(),
                    maxSide = 2048,
                )
            }
        } else {
            null
        }
    }

    if (isCropping && photoBitmap != null) {
        BackHandler { isCropping = false }
        PhotoCropEditor(
            source = photoBitmap!!,
            destination = capture.localFile,
            accentColor = theme.accentColor,
            onCancel = { isCropping = false },
            onSaved = {
                cropRevision += 1
                isCropping = false
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            // Lift the caption/send row above the keyboard without double-counting nav bars.
            .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
            .pointerInput(Unit) {
                detectTapGestures {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                }
            },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = 6.dp,
                    end = 12.dp,
                    top = 2.dp,
                    bottom = if (capture.mediaType == MediaType.Video) 0.dp else 4.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onRetake)
                    .semantics { contentDescription = "Retake" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            if (capture.mediaType == MediaType.Photo) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .clickable(enabled = photoBitmap != null) { isCropping = true }
                        .semantics { contentDescription = "Crop photo" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Crop,
                        contentDescription = null,
                        tint = if (photoBitmap != null) Color.White else Color.White.copy(alpha = 0.35f),
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 8.dp),
            // Keep video review pinned to the top so the trimmer sits higher.
            contentAlignment = if (capture.mediaType == MediaType.Video) {
                Alignment.TopCenter
            } else {
                Alignment.Center
            },
        ) {
            when (capture.mediaType) {
                MediaType.Photo -> {
                    photoBitmap?.let {
                        Image(
                            bitmap = it.asImageBitmap(),
                            contentDescription = "Captured photo",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Fit,
                        )
                    }
                }
                MediaType.Video -> {
                    VideoReviewPlayer(
                        file = capture.localFile,
                        trimRange = viewModel.trimRange,
                        totalSeconds = capture.durationSeconds ?: 0.0,
                        onTrimChanged = { start, end ->
                            viewModel.updateTrim(start, end, capture.durationSeconds ?: 0.0)
                        },
                        placeTrimAtTop = true,
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF2C2C2E))
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                BasicTextField(
                    value = viewModel.caption,
                    onValueChange = viewModel::updateCaption,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(theme.accentColor),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    decorationBox = { inner ->
                        if (viewModel.caption.isEmpty()) {
                            Text("Write a message…", color = Color.White.copy(alpha = 0.55f))
                        }
                        inner()
                    },
                )
            }
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (sendEnabled) theme.accentColor else theme.accentColor.copy(alpha = 0.45f))
                    .semantics {
                        role = Role.Button
                        contentDescription = "Send"
                    }
                    .clickable(enabled = sendEnabled, onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = null,
                    tint = theme.accentContentColor,
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun VideoReviewPlayer(
    file: java.io.File,
    trimRange: VideoTrimRange,
    totalSeconds: Double,
    onTrimChanged: (Double, Double) -> Unit,
    placeTrimAtTop: Boolean = false,
) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            prepare()
            playWhenReady = false
            repeatMode = Player.REPEAT_MODE_OFF
        }
    }
    var isPlaying by remember { mutableStateOf(false) }
    var playheadSeconds by remember { mutableFloatStateOf(trimRange.startSeconds.toFloat()) }
    var isScrubbing by remember { mutableStateOf(false) }

    DisposableEffect(file) {
        onDispose { player.release() }
    }

    // Keep a single prepared media item; seek instead of reloading on every trim tweak.
    fun seekToSeconds(seconds: Double, pause: Boolean = true) {
        val ms = (seconds * 1000.0).toLong().coerceAtLeast(0L)
        player.seekTo(ms)
        playheadSeconds = seconds.toFloat()
        if (pause) {
            player.pause()
            isPlaying = false
        }
    }

    LaunchedEffect(trimRange.startSeconds) {
        if (!isScrubbing && !isPlaying) {
            seekToSeconds(trimRange.startSeconds)
        }
    }

    LaunchedEffect(isPlaying, trimRange.endSeconds, trimRange.startSeconds) {
        if (!isPlaying) return@LaunchedEffect
        while (isActive && isPlaying) {
            val posSec = player.currentPosition / 1000.0
            playheadSeconds = posSec.toFloat()
            if (posSec >= trimRange.endSeconds - 0.04) {
                player.pause()
                seekToSeconds(trimRange.startSeconds)
                isPlaying = false
                break
            }
            delay(32)
        }
    }

    val frames by produceState(emptyList(), file.absolutePath) {
        value = withContext(Dispatchers.IO) {
            VideoTrimExporter.filmstripFrames(file, frameCount = 18)
        }
    }

    Column(
        modifier = if (placeTrimAtTop) {
            Modifier.fillMaxWidth()
        } else {
            Modifier.fillMaxSize()
        },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Compact trimmer directly under the close row (not a full-bleed bar).
        if (placeTrimAtTop && totalSeconds > 0.0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .padding(top = 0.dp, bottom = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = formatDuration(playheadSeconds.toDouble()),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.42f), RoundedCornerShape(50))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                )
                VideoTrimBar(
                    frames = frames,
                    totalSeconds = totalSeconds,
                    range = trimRange,
                    playheadSeconds = playheadSeconds.toDouble(),
                    onTrimChanged = onTrimChanged,
                    onScrub = { seconds, dragging ->
                        isScrubbing = dragging
                        seekToSeconds(seconds, pause = true)
                    },
                    barHeight = 32.dp,
                    handleWidth = 12.dp,
                    cornerRadius = 8.dp,
                    trimModifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                )
            }
        }

        Box(
            modifier = if (placeTrimAtTop) {
                Modifier.fillMaxWidth()
            } else {
                Modifier.weight(1f).fillMaxWidth()
            },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(3f / 4f),
            ) {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                            this.player = player
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                        }
                    },
                    update = { view ->
                        view.player = player
                        view.resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.45f))
                        .semantics {
                            role = Role.Button
                            contentDescription = if (isPlaying) "Pause video" else "Play video"
                        }
                        .clickable {
                            if (player.isPlaying) {
                                player.pause()
                                isPlaying = false
                            } else {
                                val startMs = (trimRange.startSeconds * 1000).toLong()
                                if (player.currentPosition < startMs ||
                                    player.currentPosition >= (trimRange.endSeconds * 1000).toLong() - 40
                                ) {
                                    player.seekTo(startMs)
                                }
                                player.play()
                                isPlaying = true
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(40.dp),
                    )
                }
            }
        }

        if (!placeTrimAtTop && totalSeconds > 0.0) {
            Text(
                text = "${formatDuration(playheadSeconds.toDouble())} / ${formatDuration(trimRange.durationSeconds)}",
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
            )

            VideoTrimBar(
                frames = frames,
                totalSeconds = totalSeconds,
                range = trimRange,
                playheadSeconds = playheadSeconds.toDouble(),
                onTrimChanged = onTrimChanged,
                onScrub = { seconds, dragging ->
                    isScrubbing = dragging
                    seekToSeconds(seconds, pause = true)
                },
                trimModifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 40.dp, vertical = 10.dp),
            )
        }
    }
}

private enum class TrimDragMode { Start, End, Scrub }

@Composable
private fun VideoTrimBar(
    frames: List<android.graphics.Bitmap>,
    totalSeconds: Double,
    range: VideoTrimRange,
    playheadSeconds: Double,
    onTrimChanged: (Double, Double) -> Unit,
    onScrub: (seconds: Double, dragging: Boolean) -> Unit,
    trimModifier: Modifier = Modifier,
    barHeight: Dp = 48.dp,
    handleWidth: Dp = 16.dp,
    cornerRadius: Dp = 10.dp,
) {
    val density = LocalDensity.current
    val handleVisualWidth = handleWidth
    val handleVisualWidthPx = with(density) { handleVisualWidth.toPx() }
    val hitSlopPx = with(density) { 24.dp.toPx() }
    val railThickness = 2.dp
    val playheadWidth = 3.dp
    val playheadWidthPx = with(density) { playheadWidth.toPx() }
    val latestRange by rememberUpdatedState(range)
    val latestOnTrimChanged by rememberUpdatedState(onTrimChanged)
    val latestOnScrub by rememberUpdatedState(onScrub)
    val gestureExclusionVerticalPadPx = with(density) { 12.dp.roundToPx() }
    val rootView = LocalView.current

    BoxWithConstraints(
        modifier = trimModifier
            .height(barHeight)
            .systemGestureExclusionBand(extraVerticalPx = gestureExclusionVerticalPadPx),
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val safeTotal = totalSeconds.coerceAtLeast(0.001)
        val startFraction = (range.startSeconds / safeTotal).toFloat().coerceIn(0f, 1f)
        val endFraction = (range.endSeconds / safeTotal).toFloat().coerceIn(0f, 1f)
        val playFraction = (playheadSeconds / safeTotal).toFloat().coerceIn(0f, 1f)
        val startX = startFraction * widthPx
        val endX = endFraction * widthPx
        val selectionWidth = (endX - startX).coerceAtLeast(0f)

        // Filmstrip — clip only thumbnails so bracket handles are not cropped.
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius)),
        ) {
            if (frames.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF2C2C2E)),
                )
            } else {
                for (frame in frames) {
                    Image(
                        bitmap = frame.asImageBitmap(),
                        contentDescription = null,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }

        // Dim unselected regions (WhatsApp style)
        if (startFraction > 0f) {
            Box(
                Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(startFraction)
                    .background(Color.Black.copy(alpha = 0.55f)),
            )
        }
        if (endFraction < 1f) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(1f - endFraction)
                    .background(Color.Black.copy(alpha = 0.55f)),
            )
        }

        // Selected region top/bottom rails (between inner handle edges).
        if (selectionWidth > 0f) {
            Box(
                Modifier
                    .offset { IntOffset(startX.roundToInt(), 0) }
                    .width(with(density) { selectionWidth.toDp() })
                    .fillMaxHeight(),
            ) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(railThickness)
                        .background(Color.White),
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(railThickness)
                        .background(Color.White),
                )
            }
        }

        // White drag handles — trim in/out on the inner vertical edges only.
        // Start bracket — inner-right vertical edge marks trim in-point.
        TrimDragHandle(
            leading = true,
            width = handleVisualWidth,
            modifier = Modifier
                .zIndex(1f)
                .offset {
                    IntOffset(
                        x = (startX - handleVisualWidthPx).roundToInt(),
                        y = 0,
                    )
                }
                .fillMaxHeight()
                .semantics { contentDescription = "Trim start" },
        )
        // End bracket — inner-left vertical edge marks trim out-point.
        TrimDragHandle(
            leading = false,
            width = handleVisualWidth,
            modifier = Modifier
                .zIndex(1f)
                .offset {
                    IntOffset(
                        x = endX.roundToInt(),
                        y = 0,
                    )
                }
                .fillMaxHeight()
                .semantics { contentDescription = "Trim end" },
        )

        // Playhead — above handles visually; touches pass through to the gesture layer.
        Box(
            Modifier
                .zIndex(2f)
                .offset {
                    IntOffset(
                        x = (playFraction * widthPx - playheadWidthPx / 2f).roundToInt(),
                        y = 0,
                    )
                }
                .width(playheadWidth)
                .fillMaxHeight()
                .background(Color(0xFFBF5AF2), RoundedCornerShape(50)),
        )

        // Unified gesture layer — must sit above visuals so handle drags are not blocked.
        Box(
            Modifier
                .zIndex(10f)
                // Handles extend beyond the filmstrip at 0% and 100%. Extend the gesture
                // surface too, otherwise touching the visible bracket misses the detector.
                .offset(x = -handleVisualWidth)
                .requiredWidth(maxWidth + handleVisualWidth * 2)
                .fillMaxHeight()
                .pointerInput(safeTotal, handleVisualWidthPx, hitSlopPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val gestureWidth = size.width.toFloat().coerceAtLeast(1f)
                        val handlePx = handleVisualWidthPx
                        val w = (gestureWidth - handlePx * 2f).coerceAtLeast(1f)
                        fun positionInBar(positionX: Float): Float = positionX - handlePx
                        fun xToSeconds(x: Float): Double =
                            ((x / w).coerceIn(0f, 1f) * safeTotal)

                        val rangeAtDown = latestRange
                        val startX = (rangeAtDown.startSeconds / safeTotal).toFloat() * w
                        val endX = (rangeAtDown.endSeconds / safeTotal).toFloat() * w
                        val x = positionInBar(down.position.x)
                        val hitsStart = x in (startX - handlePx)..(startX + hitSlopPx)
                        val hitsEnd = x in (endX - hitSlopPx)..(endX + handlePx)
                        val mode = when {
                            hitsStart && hitsEnd -> if (abs(x - startX) <= abs(x - endX)) {
                                TrimDragMode.Start
                            } else {
                                TrimDragMode.End
                            }
                            hitsStart -> TrimDragMode.Start
                            hitsEnd -> TrimDragMode.End
                            x in startX..endX -> TrimDragMode.Scrub
                            else -> null
                        } ?: return@awaitEachGesture

                        down.consume()
                        (rootView.parent as? ViewGroup)?.requestDisallowInterceptTouchEvent(true)

                        var localStart = rangeAtDown.startSeconds
                        var localEnd = rangeAtDown.endSeconds
                        var scrubSeconds = xToSeconds(x).coerceIn(localStart, localEnd)
                        // Keep the inner handle edge under the finger while dragging.
                        val trimAnchorOffsetX = when (mode) {
                            TrimDragMode.Start -> x - startX
                            TrimDragMode.End -> x - endX
                            TrimDragMode.Scrub -> 0f
                        }

                        latestOnScrub(
                            when (mode) {
                                TrimDragMode.Start -> localStart
                                TrimDragMode.End -> localEnd
                                TrimDragMode.Scrub -> scrubSeconds
                            },
                            true,
                        )

                        try {
                            drag(down.id) { change ->
                                change.consume()
                                val currentX = positionInBar(change.position.x)
                                when (mode) {
                                    TrimDragMode.Start -> {
                                        val updated = moveTrimStart(
                                            VideoTrimRange(localStart, localEnd),
                                            xToSeconds(currentX - trimAnchorOffsetX),
                                            safeTotal,
                                        )
                                        localStart = updated.startSeconds
                                        localEnd = updated.endSeconds
                                        latestOnTrimChanged(localStart, localEnd)
                                        latestOnScrub(localStart, true)
                                    }
                                    TrimDragMode.End -> {
                                        val updated = moveTrimEnd(
                                            VideoTrimRange(localStart, localEnd),
                                            xToSeconds(currentX - trimAnchorOffsetX),
                                            safeTotal,
                                        )
                                        localStart = updated.startSeconds
                                        localEnd = updated.endSeconds
                                        latestOnTrimChanged(localStart, localEnd)
                                        latestOnScrub(localEnd, true)
                                    }
                                    TrimDragMode.Scrub -> {
                                        scrubSeconds = xToSeconds(currentX).coerceIn(localStart, localEnd)
                                        latestOnScrub(scrubSeconds, true)
                                    }
                                }
                            }
                        } finally {
                            (rootView.parent as? ViewGroup)?.requestDisallowInterceptTouchEvent(false)
                        }
                        latestOnScrub(
                            when (mode) {
                                TrimDragMode.Start -> localStart
                                TrimDragMode.End -> localEnd
                                TrimDragMode.Scrub -> scrubSeconds
                            },
                            false,
                        )
                    }
                },
        )
    }
}

@Composable
private fun TrimDragHandle(
    leading: Boolean,
    width: Dp,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .width(width)
            .background(
                Color.White,
                RoundedCornerShape(
                    topStart = if (leading) 6.dp else 0.dp,
                    bottomStart = if (leading) 6.dp else 0.dp,
                    topEnd = if (leading) 0.dp else 6.dp,
                    bottomEnd = if (leading) 0.dp else 6.dp,
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (leading) Icons.Default.ChevronLeft else Icons.Default.ChevronRight,
            contentDescription = null,
            tint = Color(0xFF3C3C43),
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun ShutterButton(
    isVideoMode: Boolean,
    isRecording: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .semantics {
                role = Role.Button
                contentDescription = "Shutter"
            }
            .clickable(onClick = onClick)
            .border(4.dp, Color.White, CircleShape)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(if (isRecording) 28.dp else 56.dp)
                .clip(if (isRecording) RoundedCornerShape(6.dp) else CircleShape)
                .background(
                    when {
                        isRecording -> Color.Red
                        isVideoMode -> Color.Red
                        else -> Color.White
                    },
                ),
        )
    }
}

@Composable
private fun CameraChromeButton(
    contentDescription: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(48.dp)
            .alpha(if (enabled) 1f else 0.35f)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.35f))
            .semantics {
                role = Role.Button
                this.contentDescription = contentDescription
            }
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

@Composable
private fun LensChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        text = label,
        color = if (selected) Color.Yellow else Color.White,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        modifier = Modifier
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.4f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
    )
}

/**
 * iOS CameraCapturePicker `UISegmentedControl(items: ["Photo", "Video"])` parity:
 * 220×34dp segmented track with a sliding white selection pill.
 */
@Composable
private fun CameraModeSegmentedControl(
    selectedMode: CaptureMode,
    enabled: Boolean,
    onSelectPhoto: () -> Unit,
    onSelectVideo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackWidth = 220.dp
    val trackHeight = 34.dp
    val inset = 2.dp
    val segmentWidth = (trackWidth - inset * 2) / 2
    val thumbOffset by animateDpAsState(
        targetValue = if (selectedMode == CaptureMode.VIDEO) segmentWidth else 0.dp,
        animationSpec = tween(durationMillis = 180),
        label = "cameraModeThumb",
    )

    Box(
        modifier = modifier
            .width(trackWidth)
            .height(trackHeight)
            .clip(RoundedCornerShape(9.dp))
            .background(Color.Black.copy(alpha = 0.55f))
            .border(0.5.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(9.dp))
            .padding(inset)
            .alpha(if (enabled) 1f else 0.5f),
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(RoundedCornerShape(7.dp))
                .background(Color.White),
        )
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(enabled = enabled, onClick = onSelectPhoto),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Photo",
                    color = if (selectedMode == CaptureMode.PHOTO) {
                        Color.Black
                    } else {
                        Color.White.copy(alpha = 0.85f)
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(7.dp))
                    .clickable(enabled = enabled, onClick = onSelectVideo),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Video",
                    color = if (selectedMode == CaptureMode.VIDEO) {
                        Color.Black
                    } else {
                        Color.White.copy(alpha = 0.85f)
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                )
            }
        }
    }
}

@Composable
private fun CameraAccessNeededDialog(onSettings: () -> Unit, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Camera Access Needed") },
        text = { Text("Allow camera access in Settings to take photos and videos.") },
        confirmButton = { TextButton(onClick = onSettings) { Text("Settings") } },
        dismissButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

@Composable
private fun CameraUnavailableDialog(onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Camera Unavailable") },
        text = { Text("The camera is unavailable on this device right now.") },
        confirmButton = { TextButton(onClick = onCancel) { Text("Cancel") } },
    )
}

private fun formatDuration(seconds: Double): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val m = total / 60
    val s = total % 60
    return "%d:%02d".format(m, s)
}

/**
 * Reserves a full-width horizontal band (trim bar row) from the system back-swipe
 * gesture so handle drags near the screen edge are not interpreted as navigation.
 */
private fun Modifier.systemGestureExclusionBand(
    extraVerticalPx: Int = 0,
): Modifier = composed {
    val view = LocalView.current
    DisposableEffect(view) {
        onDispose {
            ViewCompat.setSystemGestureExclusionRects(view, emptyList())
        }
    }
    Modifier.onGloballyPositioned { coordinates ->
        if (!coordinates.isAttached) return@onGloballyPositioned
        val viewLocation = IntArray(2)
        view.getLocationInWindow(viewLocation)
        val bounds = coordinates.boundsInWindow()
        val top = (bounds.top - viewLocation[1] - extraVerticalPx).toFloat().coerceAtLeast(0f)
        val bottom = (bounds.bottom - viewLocation[1] + extraVerticalPx).toFloat()
            .coerceAtMost(view.height.toFloat())
        ViewCompat.setSystemGestureExclusionRects(
            view,
            listOf(
                AndroidRect(
                    0,
                    top.toInt(),
                    view.width,
                    bottom.toInt(),
                ),
            ),
        )
    }
}
