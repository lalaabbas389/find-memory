package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.CaptureRecord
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
import com.example.ui.theme.SubtleSurface
import java.io.File
import java.util.Locale

@Composable
fun VaultScreen(
    records: List<CaptureRecord>,
    isWideScreen: Boolean,
    onInspectRecord: (CaptureRecord) -> Unit,
    onDownloadWhatsAppSafe: (CaptureRecord) -> Unit,
    onShareProof: (CaptureRecord) -> Unit,
    onDeleteRecord: (CaptureRecord) -> Unit,
    onGoToCapture: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<CaptureRecord?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(EditorialCanvas)
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (isWideScreen) 1040.dp else 560.dp)
                .fillMaxSize()
        ) {
            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Vault",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp
                        ),
                        color = InkPrimary
                    )
                    Text(
                        text = "Cryptographic capture ledger",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateGray
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(PureSurface)
                        .border(0.75.dp, HairlineDivider, CircleShape)
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "${records.size} sealed",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = InkPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = HairlineDivider, thickness = 0.75.dp)

            val bottomInsetPadding = if (isWideScreen) 28.dp else 96.dp

            if (records.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(bottom = bottomInsetPadding),
                    contentAlignment = Alignment.Center
                ) {
                    VaultEmptyState(onGoToCapture = onGoToCapture)
                }
            } else if (isWideScreen) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    contentPadding = PaddingValues(top = 18.dp, bottom = bottomInsetPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(records, key = { it.verificationId }) { record ->
                        VaultRecordCard(
                            record = record,
                            onInspect = { onInspectRecord(record) },
                            onDownload = { onDownloadWhatsAppSafe(record) },
                            onShare = { onShareProof(record) },
                            onRequestDelete = { pendingDelete = record }
                        )
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(top = 18.dp, bottom = bottomInsetPadding),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(records, key = { it.verificationId }) { record ->
                        VaultRecordCard(
                            record = record,
                            onInspect = { onInspectRecord(record) },
                            onDownload = { onDownloadWhatsAppSafe(record) },
                            onShare = { onShareProof(record) },
                            onRequestDelete = { pendingDelete = record }
                        )
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = PureSurface,
            titleContentColor = InkPrimary,
            textContentColor = SlateGray,
            title = { Text("Remove Sealed Capture?") },
            text = {
                Text(
                    "Removing ${target.verificationId} from the Vault will erase its baseline pHash and 16×16 X-Ray signature."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRecord(target)
                        pendingDelete = null
                    }
                ) {
                    Text("Remove", color = CrimsonInk)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel", color = InkPrimary)
                }
            }
        )
    }
}

@Composable
private fun VaultRecordCard(
    record: CaptureRecord,
    onInspect: () -> Unit,
    onDownload: () -> Unit,
    onShare: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = PureSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(0.75.dp, HairlineDivider, RoundedCornerShape(20.dp))
            .testTag("vault_record_card_${record.verificationId}")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AsyncImage(
                    model = File(record.thumbnailPath),
                    contentDescription = "Sealed capture ${record.verificationId}",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(SubtleSurface)
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = record.verificationId,
                                style = MonoValueStyle.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(EmeraldContainerLight)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "Sealed",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = EmeraldInk
                                )
                            }
                        }
                        IconButton(
                            onClick = onRequestDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete record",
                                tint = SlateGray,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Text(
                        text = record.capturedAtUtcIso,
                        style = MonoMicroStyle,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val locSummary = if (record.latitude != null && record.longitude != null) {
                        String.format(Locale.US, "%.4f, %.4f", record.latitude, record.longitude)
                    } else {
                        record.locationStatus
                    }
                    Text(
                        text = "pHash ${record.pHashHex.take(10)}… · $locSummary",
                        style = MonoMicroStyle,
                        color = SlateGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            HorizontalDivider(color = HairlineDivider, thickness = 0.5.dp)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onInspect,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = InkPrimary,
                        contentColor = PureSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("vault_inspect_button_${record.verificationId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Inspect",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp)
                    )
                }

                OutlinedButton(
                    onClick = onDownload,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, HairlineDivider),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("vault_download_button_${record.verificationId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Save WhatsApp-safe JPEG",
                        tint = InkPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }

                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.75.dp, HairlineDivider),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("vault_share_button_${record.verificationId}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Share Proof Certificate",
                        tint = InkPrimary,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun VaultEmptyState(onGoToCapture: () -> Unit) {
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(SubtleSurface),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Inventory2,
                    contentDescription = "Empty Evidence Vault",
                    tint = SlateGray,
                    modifier = Modifier.size(26.dp)
                )
            }
            Text(
                text = "No Sealed Evidence",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.3).sp
                ),
                color = InkPrimary
            )
            Text(
                text = "Photos taken in Camera mode are watermarked with Pixel DNA, hashed with SHA-256 and 64-bit pHash, and stored here for inspection.",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                color = SlateGray,
                textAlign = TextAlign.Center
            )
            Button(
                onClick = onGoToCapture,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = InkPrimary,
                    contentColor = PureSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open Camera")
            }
        }
    }
}
