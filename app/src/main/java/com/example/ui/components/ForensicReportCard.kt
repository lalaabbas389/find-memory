package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.crypto.AuthenticityVerdict
import com.example.crypto.ForensicReport
import com.example.ui.theme.AmberContainerLight
import com.example.ui.theme.AmberInk
import com.example.ui.theme.CrimsonContainerLight
import com.example.ui.theme.CrimsonInk
import com.example.ui.theme.EditorialCanvas
import com.example.ui.theme.EmeraldContainerLight
import com.example.ui.theme.EmeraldInk
import com.example.ui.theme.HairlineDivider
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.MonoMicroStyle
import com.example.ui.theme.MonoValueStyle
import com.example.ui.theme.PureSurface
import com.example.ui.theme.SlateGray
import java.util.Locale

@Composable
fun ForensicReportCard(
    report: ForensicReport,
    modifier: Modifier = Modifier
) {
    val (statusTitle, statusAccent, statusBg, statusIcon) = when (report.verdict) {
        AuthenticityVerdict.AUTHENTIC_LIVE_CAPTURE -> VerdictStyle(
            "Authentic Live Capture",
            EmeraldInk,
            EmeraldContainerLight,
            Icons.Rounded.VerifiedUser
        )
        AuthenticityVerdict.TAMPERED_PARTIALLY_EDITED -> VerdictStyle(
            "Tampered / Partially Edited",
            AmberInk,
            AmberContainerLight,
            Icons.Rounded.WarningAmber
        )
        AuthenticityVerdict.UNVERIFIED_NO_SIGNATURE -> VerdictStyle(
            "Unverified / No Signature",
            CrimsonInk,
            CrimsonContainerLight,
            Icons.Rounded.GppBad
        )
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("forensic_report_card"),
        shape = RoundedCornerShape(22.dp),
        color = PureSurface,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .border(0.75.dp, HairlineDivider, RoundedCornerShape(22.dp))
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Editorial Header: Status Pill + Confidence Score
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Forensic Authenticity Report",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = (-0.2).sp
                        ),
                        color = InkPrimary
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(statusBg)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = statusTitle,
                            tint = statusAccent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = statusTitle,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            ),
                            color = statusAccent
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Confidence",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateGray
                    )
                    Text(
                        text = "${report.confidencePercent}%",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = statusAccent
                    )
                }
            }

            HorizontalDivider(color = HairlineDivider, thickness = 0.75.dp)

            // Clean Stripe / Apple Health style key-value ledger rows
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                EditorialMetricRow(
                    label = "Ledger Verification ID",
                    value = report.matchedRecord?.verificationId
                        ?: report.pixelDnaExtraction.extractedVerificationId
                        ?: "Unregistered",
                    isMono = true,
                    valueColor = if (report.matchedRecord != null || report.pixelDnaExtraction.isValidSignature) {
                        InkPrimary
                    } else {
                        CrimsonInk
                    }
                )
                HorizontalDivider(color = HairlineDivider, thickness = 0.5.dp)

                EditorialMetricRow(
                    label = "Compression Survival",
                    value = report.compressionSurvivalStatus,
                    isMono = false
                )
                HorizontalDivider(color = HairlineDivider, thickness = 0.5.dp)

                EditorialMetricRow(
                    label = "Pixel DNA Signal",
                    value = if (report.pixelDnaExtraction.isValidSignature) {
                        "Intact • ${report.pixelDnaExtraction.bitConsensusCount}/64 bits (${(report.pixelDnaExtraction.signalIntegrity * 100).toInt()}%)"
                    } else {
                        "Not detected (${report.pixelDnaExtraction.bitConsensusCount}/64 consensus)"
                    },
                    isMono = true
                )
                HorizontalDivider(color = HairlineDivider, thickness = 0.5.dp)

                EditorialMetricRow(
                    label = "Perceptual Hash (64-bit)",
                    value = report.pHashHammingDistance?.let {
                        "Δ $it bits • ${report.uploadedPHashHex}"
                    } ?: "No match • ${report.uploadedPHashHex}",
                    isMono = true
                )
                HorizontalDivider(color = HairlineDivider, thickness = 0.5.dp)

                EditorialMetricRow(
                    label = "Tamper X-Ray Lattice",
                    value = if (report.matchedRecord != null) {
                        "${report.tamperedBlockCount} of 256 blocks altered (${String.format(Locale.US, "%.1f", report.tamperedBlockCount / 256f * 100f)}%)"
                    } else {
                        "No baseline record for block comparison"
                    },
                    isMono = false,
                    valueColor = if (report.tamperedBlockCount > 8) CrimsonInk else InkPrimary
                )
                HorizontalDivider(color = HairlineDivider, thickness = 0.5.dp)

                EditorialMetricRow(
                    label = "Capture Timestamp (UTC)",
                    value = report.matchedRecord?.capturedAtUtcIso ?: "Unattested",
                    isMono = true
                )
                HorizontalDivider(color = HairlineDivider, thickness = 0.5.dp)

                EditorialMetricRow(
                    label = "Device Integrity",
                    value = report.deviceIntegrityStatus,
                    isMono = false
                )

                report.matchedRecord?.let { rec ->
                    if (rec.latitude != null && rec.longitude != null) {
                        HorizontalDivider(color = HairlineDivider, thickness = 0.5.dp)
                        val alt = rec.altitudeMeters?.let { String.format(Locale.US, " · %.0fm", it) } ?: ""
                        EditorialMetricRow(
                            label = "GPS Telemetry",
                            value = String.format(
                                Locale.US,
                                "%.5f, %.5f%s",
                                rec.latitude,
                                rec.longitude,
                                alt
                            ),
                            isMono = true
                        )
                    }
                }
            }

            // Subtle SHA-256 Digest Footer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(EditorialCanvas)
                    .border(0.75.dp, HairlineDivider, RoundedCornerShape(14.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "SHA-256 Digest · ${report.analyzedWidth}×${report.analyzedHeight}",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = SlateGray
                )
                Text(
                    text = report.uploadedSha256Hex,
                    style = MonoMicroStyle,
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EditorialMetricRow(
    label: String,
    value: String,
    isMono: Boolean,
    valueColor: Color = InkPrimary
) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
            color = SlateGray
        )
        Text(
            text = value,
            style = if (isMono) {
                MonoValueStyle.copy(fontWeight = FontWeight.Medium)
            } else {
                MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            },
            color = valueColor
        )
    }
}

private data class VerdictStyle(
    val title: String,
    val accent: Color,
    val bg: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)
