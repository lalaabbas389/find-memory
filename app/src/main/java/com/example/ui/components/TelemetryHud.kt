package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.GpsNotFixed
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.sensors.HandStabilityState
import com.example.sensors.TelemetryState
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.EmeraldPass
import com.example.ui.theme.GlassDark
import com.example.ui.theme.GlassDarkBorder
import com.example.ui.theme.GlassDarkStrong
import com.example.ui.theme.InkOnDark
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.MonoValueStyle
import com.example.ui.theme.SlateMutedDark
import java.util.Locale

@Composable
fun LiveSensorTopPill(
    telemetry: TelemetryState,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onRequestLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val haptics = LocalHapticFeedback.current
    val pulseTransition = rememberInfiniteTransition(label = "liveDotPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Minimal iOS-style centered pill: ONLY green live dot + "LIVE SENSOR"
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(GlassDark)
                .border(0.6.dp, GlassDarkBorder, CircleShape)
                .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onToggleExpand()
                }
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("live_sensor_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(EmeraldPass)
            )
            Text(
                text = "LIVE SENSOR",
                style = MonoMicroStyle.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.1.sp
                ),
                color = InkOnDark
            )
            Icon(
                imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                contentDescription = if (expanded) "Collapse sensor details" else "Expand sensor details",
                tint = InkOnDark.copy(alpha = 0.72f),
                modifier = Modifier.size(15.dp)
            )
        }

        // Expandable Frosted Glass Telemetry Popover (hidden by default for pure viewfinder)
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(
                animationSpec = spring(dampingRatio = 0.8f, stiffness = 420f)
            ),
            exit = fadeOut(tween(140)) + shrinkVertically(
                animationSpec = tween(160)
            )
        ) {
            ExpandedTelemetryPopover(
                telemetry = telemetry,
                onRequestLocation = onRequestLocation,
                modifier = Modifier.widthIn(max = 360.dp)
            )
        }
    }
}

@Composable
private fun ExpandedTelemetryPopover(
    telemetry: TelemetryState,
    onRequestLocation: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gpsLocked = telemetry.latitude != null && telemetry.longitude != null
    val gpsTint by animateColorAsState(
        targetValue = if (gpsLocked) EmeraldPass else AmberWarn,
        label = "gpsTint"
    )
    val gyroTint by animateColorAsState(
        targetValue = when (telemetry.handStability) {
            HandStabilityState.HUMAN_HAND_VERIFIED -> EmeraldPass
            HandStabilityState.HIGH_MOTION -> AmberWarn
            HandStabilityState.STATIC_CALIBRATING -> SlateMutedDark
        },
        label = "gyroTint"
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GlassDarkStrong)
            .border(0.6.dp, GlassDarkBorder, RoundedCornerShape(18.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Cryptographic Clock
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = "Cryptographic Clock",
                    tint = EmeraldPass,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = telemetry.utcTimeFormatted,
                    style = MonoValueStyle.copy(fontWeight = FontWeight.SemiBold),
                    color = InkOnDark
                )
            }
            Text(
                text = telemetry.localTimeFormatted,
                style = MonoMicroStyle,
                color = SlateMutedDark
            )
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

        // GPS & Altitude Lock
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !telemetry.hasLocationPermission) { onRequestLocation() }
                .padding(vertical = 2.dp)
                .testTag("gps_telemetry_pill"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (gpsLocked) Icons.Rounded.GpsFixed else Icons.Rounded.GpsNotFixed,
                contentDescription = "GPS Lock",
                tint = gpsTint,
                modifier = Modifier.size(15.dp)
            )
            val coordsText = if (gpsLocked) {
                val lat = String.format(Locale.US, "%.5f", telemetry.latitude)
                val lon = String.format(Locale.US, "%.5f", telemetry.longitude)
                val alt = telemetry.altitudeMeters?.let {
                    String.format(Locale.US, " • ALT %.0fm", it)
                } ?: ""
                "$lat, $lon$alt"
            } else if (!telemetry.hasLocationPermission) {
                "GPS DENIED • TAP TO ENABLE"
            } else {
                telemetry.locationStatus
            }
            Text(
                text = coordsText,
                style = MonoMicroStyle,
                color = if (gpsLocked) InkOnDark else SlateMutedDark,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        HorizontalDivider(color = Color.White.copy(alpha = 0.08f), thickness = 0.5.dp)

        // Micro-Motion Hand Stability Meter + Waveform
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("gyro_stability_meter"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sensors,
                    contentDescription = "Gyroscope micro-motion",
                    tint = gyroTint,
                    modifier = Modifier.size(15.dp)
                )
                Column {
                    Text(
                        text = telemetry.gyroStatusLabel,
                        style = MonoMicroStyle.copy(fontWeight = FontWeight.SemiBold),
                        color = gyroTint
                    )
                    Text(
                        text = String.format(
                            Locale.US,
                            "%.4f rad/s • %s",
                            telemetry.gyroRmsRadSec,
                            if (telemetry.hasHardwareGyro) "GYRO" else "ACCEL"
                        ),
                        style = MonoMicroStyle,
                        color = SlateMutedDark
                    )
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Canvas(
                modifier = Modifier
                    .width(64.dp)
                    .height(20.dp)
            ) {
                val samples = telemetry.gyroWaveform
                if (samples.isEmpty()) return@Canvas
                val w = size.width
                val h = size.height
                val stepX = if (samples.size > 1) w / (samples.size - 1) else w
                val path = Path()
                samples.forEachIndexed { idx, value ->
                    val x = idx * stepX
                    val normalized = (value * 4.5f).coerceIn(0f, 1f)
                    val y = h * (0.85f - normalized * 0.72f)
                    if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = gyroTint,
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
    }
}
