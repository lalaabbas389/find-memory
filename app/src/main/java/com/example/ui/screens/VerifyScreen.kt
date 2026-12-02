package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.crypto.PixelDnaEngine
import com.example.data.CaptureRecord
import com.example.ui.VerifyUiState
import com.example.ui.components.ForensicReportCard
import com.example.ui.theme.CrimsonFail
import com.example.ui.theme.CrimsonInk
import com.example.ui.theme.EditorialCanvas
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.MonoValueStyle
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SegmentedTrack
import com.example.ui.theme.SlateGray
import com.example.ui.theme.SubtleSurface

@Composable
fun VerifyScreen(
    verifyState: VerifyUiState,
    showXRayOverlay: Boolean,
    latestVaultRecord: CaptureRecord?,
    isWideScreen: Boolean,
    onPickImageUri: (Uri) -> Unit,
    onInspectLatestVault: (CaptureRecord) -> Unit,
    onToggleXRayOverlay: (Boolean) -> Unit,
    onResetVerify: () -> Unit,
    modifier: Modifier = Modifier
) {
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { onPickImageUri(it) }
    }

    val launchPicker = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EditorialCanvas)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 18.dp, bottom = if (isWideScreen) 28.dp else 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = if (isWideScreen) 1040.dp else 560.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Apple Health / Stripe Editorial Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Verify",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp
                        ),
                        color = InkPrimary
                    )
                    Text(
                        text = "Pixel DNA & tamper forensics",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateGray
                    )
                }

                if (verifyState is VerifyUiState.Result) {
                    OutlinedButton(
                        onClick = launchPicker,
                        shape = CircleShape,
                        border = BorderStroke(0.75.dp, HairlineDivider),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = PureSurface,
                            contentColor = InkPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .testTag("verify_another_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "New Scan",
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
                        )
                    }
                }
            }

            HorizontalDivider(color = HairlineDivider, thickness = 0.75.dp)

            when (verifyState) {
                is VerifyUiState.Idle -> {
                    VerifyUploadDropzone(
                        latestVaultRecord = latestVaultRecord,
                        onSelectPhoto = launchPicker,
                        onInspectLatestVault = onInspectLatestVault
                    )
                }

                is VerifyUiState.Scanning -> {
                    VerifySkeletonLoader()
                }

                is VerifyUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = PureSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(0.75.dp, HairlineDivider, RoundedCornerShape(22.dp))
                    ) {
                        Column(
                            modifier = Modifier.padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Text(
                                text = verifyState.message,
                                style = MaterialTheme.typography.bodyLarge,
                                color = CrimsonInk,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onResetVerify,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = InkPrimary,
                                    contentColor = PureSurface
                                ),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Try Another Photo")
                            }
                        }
                    }
                }

                is VerifyUiState.Result -> {
                    if (isWideScreen) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(20.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            EditorialXRayCard(
                                bitmap = verifyState.bitmap,
                                sourceLabel = verifyState.sourceLabel,
                                tamperedMask = verifyState.report.tamperedBlockMask,
                                tamperedCount = verifyState.report.tamperedBlockCount,
                                hasBaseline = verifyState.report.matchedRecord != null,
                                showXRayOverlay = showXRayOverlay,
                                onToggleXRayOverlay = onToggleXRayOverlay,
                                modifier = Modifier.weight(1f)
                            )
                            ForensicReportCard(
                                report = verifyState.report,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    } else {
                        EditorialXRayCard(
                            bitmap = verifyState.bitmap,
                            sourceLabel = verifyState.sourceLabel,
                            tamperedMask = verifyState.report.tamperedBlockMask,
                            tamperedCount = verifyState.report.tamperedBlockCount,
                            hasBaseline = verifyState.report.matchedRecord != null,
                            showXRayOverlay = showXRayOverlay,
                            onToggleXRayOverlay = onToggleXRayOverlay
                        )
                        ForensicReportCard(report = verifyState.report)
                    }
                }
            }
        }
    }
}

@Composable
private fun VerifyUploadDropzone(
    latestVaultRecord: CaptureRecord?,
    onSelectPhoto: () -> Unit,
    onInspectLatestVault: (CaptureRecord) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = PureSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, HairlineDivider, RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(SubtleSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.DocumentScanner,
                    contentDescription = "Forensic Scanner",
                    tint = EmeraldInk,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Inspect Any Photo",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.3).sp
                    ),
                    color = InkPrimary,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "Choose a forwarded WhatsApp image, edited photo, or external media to extract Pixel DNA, verify pHash similarity, and map tampered regions.",
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                    color = SlateGray,
                    textAlign = TextAlign.Center
                )
            }

            Button(
                onClick = onSelectPhoto,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkPrimary,
                    contentColor = PureSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("pick_image_verify_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Select Photo from Library",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (latestVaultRecord != null) {
                OutlinedButton(
                    onClick = { onInspectLatestVault(latestVaultRecord) },
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(0.75.dp, HairlineDivider),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = EditorialCanvas,
                        contentColor = InkPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("inspect_latest_vault_button")
                ) {
                    Text(
                        text = "Inspect Latest (${latestVaultRecord.verificationId})",
                        style = MonoValueStyle.copy(fontWeight = FontWeight.Medium),
                        color = InkPrimary
                    )
                }
            }
        }
    }
}

@Composable
private fun VerifySkeletonLoader() {
    val infiniteTransition = rememberInfiniteTransition(label = "skeletonShimmer")
    val shimmerAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmerAlpha"
    )
    val shimmerColor = SegmentedTrack.copy(alpha = shimmerAlpha)

    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        // Skeleton Image Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = PureSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.75.dp, HairlineDivider, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp)
                        .clip(CircleShape)
                        .background(shimmerColor)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(shimmerColor)
                )
            }
        }

        // Skeleton Report Card
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = PureSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(0.75.dp, HairlineDivider, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(
                        modifier = Modifier
                            .width(170.dp)
                            .height(24.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shimmerColor)
                    )
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shimmerColor)
                    )
                }
                HorizontalDivider(color = HairlineDivider, thickness = 0.75.dp)
                repeat(4) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(
                            modifier = Modifier
                                .width(110.dp)
                                .height(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerColor)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(0.78f)
                                .height(16.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(shimmerColor)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditorialXRayCard(
    bitmap: Bitmap,
    sourceLabel: String,
    tamperedMask: List<Boolean>,
    tamperedCount: Int,
    hasBaseline: Boolean,
    showXRayOverlay: Boolean,
    onToggleXRayOverlay: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
    val aspect = (bitmap.width.toFloat() / bitmap.height.toFloat().coerceAtLeast(1f))
        .coerceIn(0.68f, 1.75f)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = PureSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(0.75.dp, HairlineDivider, RoundedCornerShape(22.dp))
            .testTag("xray_preview_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sleek iOS Segmented Control Pill ("Original" | "Edit X-Ray")
            IosSegmentedToggle(
                showXRayOverlay = showXRayOverlay,
                onSelect = onToggleXRayOverlay
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(14.dp))
                    .background(SubtleSurface)
            ) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = "Inspected media preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )

                if (showXRayOverlay && hasBaseline) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cols = PixelDnaEngine.XRAY_GRID_DIM
                        val rows = PixelDnaEngine.XRAY_GRID_DIM
                        val cellW = size.width / cols
                        val cellH = size.height / rows

                        for (gy in 0 until rows) {
                            for (gx in 0 until cols) {
                                val idx = gy * cols + gx
                                val isTampered = tamperedMask.getOrNull(idx) == true
                                val left = gx * cellW
                                val top = gy * cellH
                                if (isTampered) {
                                    drawRect(
                                        color = CrimsonFail.copy(alpha = 0.44f),
                                        topLeft = Offset(left, top),
                                        size = Size(cellW, cellH)
                                    )
                                    drawRect(
                                        color = CrimsonFail.copy(alpha = 0.85f),
                                        topLeft = Offset(left, top),
                                        size = Size(cellW, cellH),
                                        style = Stroke(width = 1.dp.toPx())
                                    )
                                    drawLine(
                                        color = Color.White.copy(alpha = 0.35f),
                                        start = Offset(left, top + cellH),
                                        end = Offset(left + cellW, top),
                                        strokeWidth = 0.75.dp.toPx()
                                    )
                                } else {
                                    drawRect(
                                        color = Color.Black.copy(alpha = 0.05f),
                                        topLeft = Offset(left, top),
                                        size = Size(cellW, cellH),
                                        style = Stroke(width = 0.4.dp.toPx())
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !hasBaseline -> SlateGray
                                    tamperedCount > 8 -> CrimsonInk
                                    else -> EmeraldInk
                                }
                            )
                    )
                    Text(
                        text = when {
                            !hasBaseline -> "No baseline record for pixel diff"
                            tamperedCount == 0 -> "All 256 lattice blocks clean"
                            else -> "$tamperedCount/256 altered blocks highlighted"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                        color = SlateGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Text(
                    text = sourceLabel,
                    style = MonoMicroStyle,
                    color = SlateGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun IosSegmentedToggle(
    showXRayOverlay: Boolean,
    onSelect: (Boolean) -> Unit
) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(SegmentedTrack)
            .padding(3.dp)
            .testTag("xray_overlay_switch"),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        val origBg by animateColorAsState(
            targetValue = if (!showXRayOverlay) PureSurface else Color.Transparent,
            animationSpec = tween(180),
            label = "origBg"
        )
        val xrayBg by animateColorAsState(
            targetValue = if (showXRayOverlay) PureSurface else Color.Transparent,
            animationSpec = tween(180),
            label = "xrayBg"
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .then(
                    if (!showXRayOverlay) {
                        Modifier.shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(origBg)
                .clickable {
                    if (showXRayOverlay) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(false)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Original",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = if (!showXRayOverlay) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (!showXRayOverlay) InkPrimary else SlateGray
            )
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .height(36.dp)
                .then(
                    if (showXRayOverlay) {
                        Modifier.shadow(2.dp, CircleShape, ambientColor = Color.Black.copy(alpha = 0.08f))
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(xrayBg)
                .clickable {
                    if (!showXRayOverlay) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(true)
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Edit X-Ray",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontSize = 13.sp,
                    fontWeight = if (showXRayOverlay) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (showXRayOverlay) InkPrimary else SlateGray
            )
        }
    }
}
