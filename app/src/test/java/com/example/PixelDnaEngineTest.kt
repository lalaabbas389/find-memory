package com.example

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.example.crypto.AuthenticityVerdict
import com.example.crypto.PixelDnaEngine
import com.example.data.CaptureRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.ByteArrayOutputStream
import kotlin.math.sin

@RunWith(RobolectricTestRunner::class)
class PixelDnaEngineTest {

    private fun createSyntheticPhoto(width: Int = 640, height: Int = 480): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val r = (128 + 80 * sin(x * 0.015) * sin(y * 0.01)).toInt().coerceIn(0, 255)
                val g = (110 + 70 * sin(x * 0.01 + 1.0)).toInt().coerceIn(0, 255)
                val b = (140 + 60 * sin(y * 0.018 + 2.0)).toInt().coerceIn(0, 255)
                pixels[y * width + x] = Color.rgb(r, g, b)
            }
        }
        bmp.setPixels(pixels, 0, width, 0, 0, width, height)
        return bmp
    }

    @Test
    fun pixelDna_survivesWhatsAppCompressionAndResizing() {
        val original = createSyntheticPhoto(960, 720)
        val (token, verificationId) = PixelDnaEngine.generateVerificationTokenAndId()
        val sealed = PixelDnaEngine.embedPixelDna(original, token)

        val sealedBaos = ByteArrayOutputStream()
        sealed.compress(Bitmap.CompressFormat.JPEG, 92, sealedBaos)
        val sealedBytes = sealedBaos.toByteArray()

        val record = CaptureRecord(
            verificationId = verificationId,
            tokenInt = token,
            capturedAtUtcIso = "2026-11-30T16:00:00.000Z",
            capturedAtEpochMs = 1796054400000L,
            localTimeFormatted = "08:00:00 PST",
            sha256Hex = PixelDnaEngine.computeSha256Hex(sealedBytes),
            pHashHex = PixelDnaEngine.formatPHashHex(PixelDnaEngine.computePHash(sealed)),
            pHashBits = PixelDnaEngine.computePHash(sealed),
            blockSignatureHex = PixelDnaEngine.computeBlockSignatureHex(sealed),
            latitude = 37.7749,
            longitude = -122.4194,
            altitudeMeters = 12.0,
            locationStatus = "GPS LOCKED",
            gyroRmsRadSec = 0.042f,
            gyroStatus = "HUMAN HAND VERIFIED",
            deviceModel = "PIXEL 9 PRO",
            widthPx = sealed.width,
            heightPx = sealed.height,
            sealedImagePath = "/tmp/test.jpg",
            thumbnailPath = "/tmp/test_thumb.jpg"
        )

        // Simulate WhatsApp downscale (640x480) + JPEG Q=72 compression
        val waResized = Bitmap.createScaledBitmap(sealed, 640, 480, true)
        val waBaos = ByteArrayOutputStream()
        waResized.compress(Bitmap.CompressFormat.JPEG, 72, waBaos)
        val waBytes = waBaos.toByteArray()
        val waDecoded = BitmapFactory.decodeByteArray(waBytes, 0, waBytes.size)

        val report = PixelDnaEngine.analyzeImageForensics(waDecoded, waBytes, listOf(record))
        assertEquals(AuthenticityVerdict.AUTHENTIC_LIVE_CAPTURE, report.verdict)
        assertTrue("Expected Pixel DNA or pHash match", report.confidencePercent >= 85)
        assertTrue("Expected minimal tampered blocks on clean recompression", report.tamperedBlockCount <= 4)
    }

    @Test
    fun tamperXRay_detectsLocalizedRegionEditing() {
        val original = createSyntheticPhoto(640, 480)
        val (token, verificationId) = PixelDnaEngine.generateVerificationTokenAndId()
        val sealed = PixelDnaEngine.embedPixelDna(original, token)

        val record = CaptureRecord(
            verificationId = verificationId,
            tokenInt = token,
            capturedAtUtcIso = "2026-11-30T16:00:00.000Z",
            capturedAtEpochMs = 1796054400000L,
            localTimeFormatted = "08:00:00 PST",
            sha256Hex = "00",
            pHashHex = PixelDnaEngine.formatPHashHex(PixelDnaEngine.computePHash(sealed)),
            pHashBits = PixelDnaEngine.computePHash(sealed),
            blockSignatureHex = PixelDnaEngine.computeBlockSignatureHex(sealed),
            latitude = null,
            longitude = null,
            altitudeMeters = null,
            locationStatus = "GPS DENIED",
            gyroRmsRadSec = 0.03f,
            gyroStatus = "HUMAN HAND VERIFIED",
            deviceModel = "TEST",
            widthPx = sealed.width,
            heightPx = sealed.height,
            sealedImagePath = "/tmp/test2.jpg",
            thumbnailPath = "/tmp/test2_thumb.jpg"
        )

        // Paint a large bright block over center-right region (simulating object removal / edit)
        val edited = sealed.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(edited)
        val paint = Paint().apply { color = Color.WHITE }
        canvas.drawRect(220f, 120f, 540f, 380f, paint)

        val baos = ByteArrayOutputStream()
        edited.compress(Bitmap.CompressFormat.JPEG, 85, baos)
        val bytes = baos.toByteArray()
        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)

        val report = PixelDnaEngine.analyzeImageForensics(decoded, bytes, listOf(record))
        assertEquals(AuthenticityVerdict.TAMPERED_PARTIALLY_EDITED, report.verdict)
        assertTrue("Expected >8 tampered blocks detected", report.tamperedBlockCount > 8)
    }

    @Test
    fun unverifiedImage_hasNoSignature() {
        val unverified = createSyntheticPhoto(512, 512)
        val baos = ByteArrayOutputStream()
        unverified.compress(Bitmap.CompressFormat.JPEG, 90, baos)
        val bytes = baos.toByteArray()

        val report = PixelDnaEngine.analyzeImageForensics(unverified, bytes, emptyList())
        assertEquals(AuthenticityVerdict.UNVERIFIED_NO_SIGNATURE, report.verdict)
    }
}
