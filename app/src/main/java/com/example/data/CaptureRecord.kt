package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "capture_records")
data class CaptureRecord(
    @PrimaryKey
    val verificationId: String,
    val tokenInt: Int,
    val capturedAtUtcIso: String,
    val capturedAtEpochMs: Long,
    val localTimeFormatted: String,
    val sha256Hex: String,
    val pHashHex: String,
    val pHashBits: Long,
    val blockSignatureHex: String,
    val latitude: Double?,
    val longitude: Double?,
    val altitudeMeters: Double?,
    val locationStatus: String,
    val gyroRmsRadSec: Float,
    val gyroStatus: String,
    val deviceModel: String,
    val widthPx: Int,
    val heightPx: Int,
    val sealedImagePath: String,
    val thumbnailPath: String
)
