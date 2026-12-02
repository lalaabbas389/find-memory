package com.example.data

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.example.crypto.ForensicReport
import com.example.crypto.PixelDnaEngine
import com.example.sensors.TelemetryState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

class CaptureRepository(
    private val context: Context,
    private val dao: CaptureDao
) {
    val allRecords: Flow<List<CaptureRecord>> = dao.observeAllRecords()

    private val vaultDir: File by lazy {
        File(context.filesDir, "vault").apply { mkdirs() }
    }

    private val sharedDir: File by lazy {
        File(context.cacheDir, "shared").apply { mkdirs() }
    }

    suspend fun sealAndPersistCapture(
        rawBitmap: Bitmap,
        telemetry: TelemetryState
    ): CaptureRecord = withContext(Dispatchers.Default) {
        val (token, verificationId) = PixelDnaEngine.generateVerificationTokenAndId()
        val sealedBitmap = PixelDnaEngine.embedPixelDna(rawBitmap, token, maxDim = 1600)

        val baos = ByteArrayOutputStream()
        sealedBitmap.compress(Bitmap.CompressFormat.JPEG, 92, baos)
        val sealedBytes = baos.toByteArray()

        val sha256Hex = PixelDnaEngine.computeSha256Hex(sealedBytes)
        val pHashBits = PixelDnaEngine.computePHash(sealedBitmap)
        val pHashHex = PixelDnaEngine.formatPHashHex(pHashBits)
        val blockSigHex = PixelDnaEngine.computeBlockSignatureHex(sealedBitmap)

        val fullFile = File(vaultDir, "${verificationId}.jpg")
        FileOutputStream(fullFile).use { it.write(sealedBytes) }

        val thumbBitmap = PixelDnaEngine.scaleDownIfNeeded(sealedBitmap, 420)
        val thumbFile = File(vaultDir, "${verificationId}_thumb.jpg")
        FileOutputStream(thumbFile).use { out ->
            thumbBitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        }

        val record = CaptureRecord(
            verificationId = verificationId,
            tokenInt = token,
            capturedAtUtcIso = telemetry.utcIsoTimestamp.ifBlank {
                java.text.SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", java.util.Locale.US).apply {
                    timeZone = java.util.TimeZone.getTimeZone("UTC")
                }.format(java.util.Date())
            },
            capturedAtEpochMs = telemetry.epochMs.takeIf { it > 0L } ?: System.currentTimeMillis(),
            localTimeFormatted = telemetry.localTimeFormatted,
            sha256Hex = sha256Hex,
            pHashHex = pHashHex,
            pHashBits = pHashBits,
            blockSignatureHex = blockSigHex,
            latitude = telemetry.latitude,
            longitude = telemetry.longitude,
            altitudeMeters = telemetry.altitudeMeters,
            locationStatus = telemetry.locationStatus,
            gyroRmsRadSec = telemetry.gyroRmsRadSec,
            gyroStatus = telemetry.gyroStatusLabel,
            deviceModel = "${Build.MANUFACTURER.uppercase()} ${Build.MODEL}",
            widthPx = sealedBitmap.width,
            heightPx = sealedBitmap.height,
            sealedImagePath = fullFile.absolutePath,
            thumbnailPath = thumbFile.absolutePath
        )

        dao.insertRecord(record)
        record
    }

    suspend fun analyzeExternalUri(uri: Uri): Pair<Bitmap, ForensicReport> =
        withContext(Dispatchers.IO) {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw IllegalStateException("Unable to read selected image")
            val decoded = decodeOrientedBitmap(rawBytes)
                ?: throw IllegalStateException("Unsupported or corrupted image format")
            val records = dao.getAllRecordsSnapshot()
            val report = PixelDnaEngine.analyzeImageForensics(decoded, rawBytes, records)
            decoded to report
        }

    suspend fun analyzeVaultRecord(record: CaptureRecord): Pair<Bitmap, ForensicReport> =
        withContext(Dispatchers.IO) {
            val file = File(record.sealedImagePath)
            val bytes = file.readBytes()
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                ?: throw IllegalStateException("Unable to decode vaulted capture")
            val records = dao.getAllRecordsSnapshot()
            val report = PixelDnaEngine.analyzeImageForensics(bitmap, bytes, records)
            bitmap to report
        }

    /**
     * Exports a WhatsApp-safe (max 1280px, Q=76 JPEG) copy into Pictures/VeriLens via MediaStore
     * with zero storage permissions needed on Android 10+.
     */
    suspend fun saveWhatsAppSafeToGallery(record: CaptureRecord): String =
        withContext(Dispatchers.IO) {
            val srcBitmap = BitmapFactory.decodeFile(record.sealedImagePath)
                ?: throw IllegalStateException("Sealed capture file missing")
            val resized = PixelDnaEngine.scaleDownIfNeeded(srcBitmap, 1280)
            val outBytes = ByteArrayOutputStream().use { baos ->
                resized.compress(Bitmap.CompressFormat.JPEG, 76, baos)
                baos.toByteArray()
            }

            val fileName = "${record.verificationId}_VeriLens_WA.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/VeriLens"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IllegalStateException("MediaStore insert failed")

            resolver.openOutputStream(uri)?.use { out ->
                out.write(outBytes)
            } ?: throw IllegalStateException("Unable to write to gallery")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            fileName
        }

    fun buildShareProofCertificateIntent(record: CaptureRecord): Intent {
        val file = File(record.sealedImagePath)
        val shareCopy = File(sharedDir, "${record.verificationId}_proof.jpg")
        if (file.exists()) {
            file.copyTo(shareCopy, overwrite = true)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareCopy
        )

        val locText = if (record.latitude != null && record.longitude != null) {
            val alt = record.altitudeMeters?.let { " | ALT ${"%.1f".format(it)}m" } ?: ""
            "${"%.5f".format(record.latitude)}, ${"%.5f".format(record.longitude)}$alt"
        } else {
            record.locationStatus
        }

        val certText = buildString {
            appendLine("VERILENS PROOF CERTIFICATE")
            appendLine("ID: ${record.verificationId}")
            appendLine("UTC: ${record.capturedAtUtcIso}")
            appendLine("SHA-256: ${record.sha256Hex}")
            appendLine("pHash-64: ${record.pHashHex}")
            appendLine("Device: ${record.deviceModel}")
            appendLine("Hand Sensor: ${record.gyroStatus} (${"%.4f".format(record.gyroRmsRadSec)} rad/s)")
            appendLine("Location: $locText")
            append("Pixel DNA: Spatial-Frequency Luminance Embedded")
        }

        return Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "VeriLens Proof Certificate • ${record.verificationId}")
            putExtra(Intent.EXTRA_TEXT, certText)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    suspend fun deleteRecord(record: CaptureRecord) = withContext(Dispatchers.IO) {
        File(record.sealedImagePath).delete()
        File(record.thumbnailPath).delete()
        dao.deleteByVerificationId(record.verificationId)
    }

    private fun decodeOrientedBitmap(bytes: ByteArray): Bitmap? {
        val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts) ?: return null
        val orientation = try {
            ExifInterface(bytes.inputStream()).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } catch (_: Exception) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return raw
        }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    }
}
