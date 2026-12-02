package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageFormat
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.GridOff
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.CaptureRecord
import com.example.sensors.TelemetryState
import com.example.ui.CaptureUiState
import com.example.ui.components.LiveSensorTopPill
import com.example.ui.theme.CharcoalVoid
import com.example.ui.theme.CrimsonFail
import com.example.ui.theme.EditorialCanvas
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.EmeraldPass
import com.example.ui.theme.GlassDark
import com.example.ui.theme.GlassDarkBorder
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.MonoLargeStyle
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.MonoValueStyle
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SlateGray
import com.example.ui.theme.SlateMutedDark
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(
    telemetry: TelemetryState,
    captureState: CaptureUiState,
    isWideScreen: Boolean,
    onFrameCaptured: (Bitmap) -> Unit,
    onCaptureFailed: (String) -> Unit,
    onToggleFlash: () -> Unit,
    onToggleGrid: () -> Unit,
    onDismissSealedSheet: () -> Unit,
    onDownloadWhatsAppSafe: (CaptureRecord) -> Unit,
    onShareProof: (CaptureRecord) -> Unit,
    onInspectInScanner: (CaptureRecord) -> Unit,
    onLocationPermissionGranted: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()

    var telemetryExpanded by remember { mutableStateOf(false) }
    val shutterBlinkAlpha = remember { Animatable(0f) }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        onLocationPermissionGranted()
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (!fineGranted && !coarseGranted) {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACCESS_FINE_LOCATION
                )
            )
        }
    }

    var cameraBindError by remember { mutableStateOf<String?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    val captureExecutor = remember { Executors.newSingleThreadExecutor() }

    DisposableEffect(Unit) {
        onDispose { captureExecutor.shutdown() }
    }

    LaunchedEffect(captureState.flashEnabled, imageCapture) {
        imageCapture?.flashMode = if (captureState.flashEnabled) {
            ImageCapture.FLASH_MODE_ON
        } else {
            ImageCapture.FLASH_MODE_OFF
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasCameraPermission && cameraBindError == null) {
            val previewView = remember {
                PreviewView(context).apply {
                    scaleType = PreviewView.ScaleType.FILL_CENTER
                    implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                }
            }

            DisposableEffect(lifecycleOwner) {
                val providerFuture = ProcessCameraProvider.getInstance(context)
                val listener = Runnable {
                    try {
                        val cameraProvider = providerFuture.get()
                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val capture = ImageCapture.Builder()
                            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                            .setFlashMode(
                                if (captureState.flashEnabled) {
                                    ImageCapture.FLASH_MODE_ON
                                } else {
                                    ImageCapture.FLASH_MODE_OFF
                                }
                            )
                            .build()
                        imageCapture = capture
                        cameraProvider.unbindAll()
                        cameraProvider.bindToLifecycle(
                            lifecycleOwner,
                            CameraSelector.DEFAULT_BACK_CAMERA,
                            preview,
                            capture
                        )
                        cameraBindError = null
                    } catch (e: Exception) {
                        cameraBindError = e.message ?: "Rear camera unavailable on this device"
                    }
                }
                providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))
                onDispose {
                    try {
                        providerFuture.get().unbindAll()
                    } catch (_: Exception) {
                    }
                }
            }

            // 100% Full-Bleed Viewfinder
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize()
            )

            // Ultra-fine Leica Rule-of-Thirds hairlines (optional toggle)
            if (captureState.showGrid) {
                ViewfinderHairlineGrid(modifier = Modifier.fillMaxSize())
            }
        } else {
            CameraPermissionGate(
                errorMessage = cameraBindError,
                onRequestPermission = {
                    cameraBindError = null
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                },
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp)
            )
        }

        // Optical Shutter Vignette Blink Overlay
        if (shutterBlinkAlpha.value > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = shutterBlinkAlpha.value * 0.72f),
                                Color.Black.copy(alpha = shutterBlinkAlpha.value)
                            )
                        )
                    )
            )
        }

        // Minimal Top Status Pill ("LIVE SENSOR" — tap to expand telemetry)
        LiveSensorTopPill(
            telemetry = telemetry,
            expanded = telemetryExpanded,
            onToggleExpand = { telemetryExpanded = !telemetryExpanded },
            onRequestLocation = {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION
                    )
                )
            },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 12.dp)
        )

        // Minimalist Floating Shutter Controls (hovers cleanly above floating bottom nav pill)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = if (isWideScreen) 28.dp else 94.dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            captureState.errorMessage?.let { err ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(GlassDark)
                        .border(0.6.dp, CrimsonFail.copy(alpha = 0.6f), CircleShape)
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = err,
                        style = MonoMicroStyle,
                        color = CrimsonFail
                    )
                }
            }

            Row(
                modifier = Modifier
                    .widthIn(max = 360.dp)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Frosted Glass Flash Button
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleFlash()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(GlassDark)
                        .border(0.6.dp, GlassDarkBorder, CircleShape)
                        .testTag("flash_toggle_button")
                ) {
                    Icon(
                        imageVector = if (captureState.flashEnabled) {
                            Icons.Rounded.FlashOn
                        } else {
                            Icons.Rounded.FlashOff
                        },
                        contentDescription = if (captureState.flashEnabled) "Flash on" else "Flash off",
                        tint = if (captureState.flashEnabled) EmeraldPass else InkOnDark,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Authentic Mechanical Shutter Button
                MechanicalShutterButton(
                    isSealing = captureState.isSealing,
                    enabled = hasCameraPermission && cameraBindError == null && imageCapture != null,
                    onClick = {
                        val cap = imageCapture ?: return@MechanicalShutterButton
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        coroutineScope.launch {
                            shutterBlinkAlpha.snapTo(0.88f)
                            shutterBlinkAlpha.animateTo(0f, tween(durationMillis = 190))
                        }
                        cap.takePicture(
                            captureExecutor,
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val bmp = imageProxyToOrientedBitmap(image)
                                    image.close()
                                    if (bmp != null) {
                                        onFrameCaptured(bmp)
                                    } else {
                                        onCaptureFailed("Unable to decode camera frame")
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    onCaptureFailed(exception.message ?: "Camera capture error")
                                }
                            }
                        )
                    }
                )

                // Frosted Glass Grid Button
                IconButton(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onToggleGrid()
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(GlassDark)
                        .border(0.6.dp, GlassDarkBorder, CircleShape)
                        .testTag("grid_toggle_button")
                ) {
                    Icon(
                        imageVector = if (captureState.showGrid) {
                            Icons.Rounded.GridOn
                        } else {
                            Icons.Rounded.GridOff
                        },
                        contentDescription = "Toggle viewfinder grid",
                        tint = if (captureState.showGrid) InkOnDark else SlateMutedDark,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Subtle Frosted Sealing Indicator Pill
        AnimatedVisibility(
            visible = captureState.isSealing,
            enter = fadeIn(tween(140)),
            exit = fadeOut(tween(140)),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(GlassDark)
                    .border(0.6.dp, GlassDarkBorder, CircleShape)
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    color = EmeraldPass,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Sealing Pixel DNA…",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkOnDark
                )
            }
        }
    }

    // Editorial iOS 18 / Stripe Style "Capture Sealed" ModalBottomSheet
    captureState.sealedRecord?.let { record ->
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = onDismissSealedSheet,
            sheetState = sheetState,
            containerColor = PureSurface,
            contentColor = InkPrimary
        ) {
            CaptureSealedSheetContent(
                record = record,
                onDownloadWhatsAppSafe = { onDownloadWhatsAppSafe(record) },
                onShareProof = { onShareProof(record) },
                onInspectInScanner = {
                    onDismissSealedSheet()
                    onInspectInScanner(record)
                },
                onClose = onDismissSealedSheet
            )
        }
    }
}

@Composable
private fun ViewfinderHairlineGrid(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val lineColor = Color.White.copy(alpha = 0.16f)
        drawLine(lineColor, Offset(w / 3f, 0f), Offset(w / 3f, h), strokeWidth = 0.6.dp.toPx())
        drawLine(lineColor, Offset(2f * w / 3f, 0f), Offset(2f * w / 3f, h), strokeWidth = 0.6.dp.toPx())
        drawLine(lineColor, Offset(0f, h / 3f), Offset(w, h / 3f), strokeWidth = 0.6.dp.toPx())
        drawLine(lineColor, Offset(0f, 2f * h / 3f), Offset(w, 2f * h / 3f), strokeWidth = 0.6.dp.toPx())
    }
}

@Composable
private fun MechanicalShutterButton(
    isSealing: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val innerScale by animateFloatAsState(
        targetValue = if (pressed) 0.85f else 1f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = 620f),
        label = "mechanicalShutterScale"
    )
    val outerScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 500f),
        label = "outerRingScale"
    )

    Box(
        modifier = Modifier
            .size(78.dp)
            .scale(outerScale)
            .clip(CircleShape)
            .border(
                width = 2.5.dp,
                color = if (enabled) Color.White else Color.White.copy(alpha = 0.35f),
                shape = CircleShape
            )
            .clickable(
                enabled = enabled && !isSealing,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(5.dp)
            .testTag("capture_shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .scale(innerScale)
                .clip(CircleShape)
                .background(if (enabled) Color.White else Color.White.copy(alpha = 0.4f))
        )
    }
}

@Composable
private fun CameraPermissionGate(
    errorMessage: String?,
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .widthIn(max = 360.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(GlassDark)
            .border(0.6.dp, GlassDarkBorder, RoundedCornerShape(24.dp))
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.1f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = "Rear Camera",
                tint = EmeraldPass,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = stringResource(R.string.camera_permission_title),
            style = MaterialTheme.typography.titleLarge,
            color = InkOnDark,
            textAlign = TextAlign.Center
        )
        Text(
            text = errorMessage ?: stringResource(R.string.camera_permission_desc),
            style = MaterialTheme.typography.bodyMedium,
            color = SlateMutedDark,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onRequestPermission,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = CharcoalVoid
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("grant_camera_button")
        ) {
            Text(
                text = stringResource(R.string.grant_camera_access),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun CaptureSealedSheetContent(
    record: CaptureRecord,
    onDownloadWhatsAppSafe: () -> Unit,
    onShareProof: () -> Unit,
    onInspectInScanner: () -> Unit,
    onClose: () -> Unit
) {
    val thumbBitmap = remember(record.thumbnailPath) {
        val file = File(record.thumbnailPath)
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 28.dp)
            .testTag("capture_sealed_sheet"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(EmeraldContainerLight)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Capture Sealed",
                    tint = EmeraldInk,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "Capture Sealed",
                    style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                    color = EmeraldInk
                )
            }

            Text(
                text = record.verificationId,
                style = MonoLargeStyle,
                color = InkPrimary
            )
        }

        // Clean Editorial Preview Card
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(EditorialCanvas)
                .border(0.75.dp, HairlineDivider, RoundedCornerShape(16.dp))
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (thumbBitmap != null) {
                Image(
                    bitmap = thumbBitmap.asImageBitmap(),
                    contentDescription = "Sealed capture preview",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = record.capturedAtUtcIso,
                    style = MonoMicroStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary
                )
                Text(
                    text = "pHash ${record.pHashHex}",
                    style = MonoMicroStyle,
                    color = SlateGray
                )
                Text(
                    text = "SHA-256 ${record.sha256Hex.take(18)}…",
                    style = MonoMicroStyle,
                    color = SlateGray
                )
                Text(
                    text = String.format(
                        Locale.US,
                        "%s · %.4f rad/s",
                        record.gyroStatus,
                        record.gyroRmsRadSec
                    ),
                    style = MonoMicroStyle,
                    color = EmeraldInk
                )
            }
        }

        HorizontalDivider(color = HairlineDivider, thickness = 0.75.dp)

        Button(
            onClick = onDownloadWhatsAppSafe,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = InkPrimary,
                contentColor = PureSurface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("download_whatsapp_safe_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.download_whatsapp_safe),
                style = MaterialTheme.typography.labelLarge
            )
        }

        OutlinedButton(
            onClick = onShareProof,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(0.75.dp, HairlineDivider),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("share_proof_certificate_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Share,
                contentDescription = null,
                tint = InkPrimary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.share_proof_certificate),
                style = MaterialTheme.typography.labelLarge,
                color = InkPrimary
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onInspectInScanner) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = EmeraldInk,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Inspect in Verify", color = InkPrimary)
            }
            TextButton(onClick = onClose) {
                Text("Done", color = SlateGray)
            }
        }
    }
}

private fun imageProxyToOrientedBitmap(image: ImageProxy): Bitmap? {
    val rawBitmap = if (image.format == ImageFormat.JPEG) {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } else {
        image.toBitmap()
    } ?: return null

    val rotation = image.imageInfo.rotationDegrees
    if (rotation == 0) return rawBitmap
    val matrix = Matrix().apply { postRotate(rotation.toFloat()) }
    return Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
}
