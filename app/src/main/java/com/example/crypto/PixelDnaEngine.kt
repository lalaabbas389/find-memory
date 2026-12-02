package com.example.crypto

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.CaptureRecord
import java.security.MessageDigest
import java.security.SecureRandom
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

data class PixelDnaExtraction(
    val isValidSignature: Boolean,
    val tokenInt: Int?,
    val extractedVerificationId: String?,
    val signalIntegrity: Float, // 0f..1f vote consensus strength
    val bitConsensusCount: Int  // out of 64
)

enum class AuthenticityVerdict {
    AUTHENTIC_LIVE_CAPTURE,
    TAMPERED_PARTIALLY_EDITED,
    UNVERIFIED_NO_SIGNATURE
}

data class ForensicReport(
    val verdict: AuthenticityVerdict,
    val confidencePercent: Int,
    val matchedRecord: CaptureRecord?,
    val pixelDnaExtraction: PixelDnaExtraction,
    val uploadedSha256Hex: String,
    val uploadedPHashHex: String,
    val pHashHammingDistance: Int?,
    val compressionSurvivalStatus: String,
    val deviceIntegrityStatus: String,
    val tamperedBlockMask: List<Boolean>, // 16x16 = 256 blocks
    val tamperedBlockCount: Int,
    val analyzedWidth: Int,
    val analyzedHeight: Int
)

object PixelDnaEngine {

    private const val WATERMARK_GRID = 32
    private const val TOTAL_WM_BLOCKS = WATERMARK_GRID * WATERMARK_GRID // 1024
    private const val PAYLOAD_BITS = 64
    private const val REDUNDANCY = TOTAL_WM_BLOCKS / PAYLOAD_BITS // 16
    private const val MAGIC_HEADER = 0x564C // "VL"
    private const val DIPOLE_TARGET_DELTA = 7.5f
    private const val MAX_PIXEL_SHIFT = 22.0f

    const val XRAY_GRID_DIM = 16
    const val XRAY_TOTAL_BLOCKS = XRAY_GRID_DIM * XRAY_GRID_DIM // 256

    private val secureRandom = SecureRandom()

    private val blockPermutation: IntArray by lazy {
        val arr = IntArray(TOTAL_WM_BLOCKS) { it }
        val rng = Random(0x564552494C454E53L) // "VERILENS"
        for (i in arr.lastIndex downTo 1) {
            val j = rng.nextInt(i + 1)
            val tmp = arr[i]
            arr[i] = arr[j]
            arr[j] = tmp
        }
        arr
    }

    private val dctCos32: Array<DoubleArray> by lazy {
        Array(32) { u ->
            DoubleArray(32) { x ->
                cos((2.0 * x + 1.0) * u * PI / 64.0)
            }
        }
    }

    fun generateVerificationTokenAndId(): Pair<Int, String> {
        val token = secureRandom.nextInt()
        return token to formatVerificationId(token)
    }

    fun formatVerificationId(token: Int): String {
        val upper = (token ushr 16) and 0xFFFF
        val lower = token and 0xFFFF
        val digits = 1000 + (upper % 9000)
        val alphabet = "0123456789ABCDEFGHJKMNPQRSTUVWXYZ"
        val c1 = alphabet[(lower ushr 10) % alphabet.length]
        val c2 = alphabet[(lower ushr 5) % alphabet.length]
        val c3 = alphabet[lower % alphabet.length]
        return "VL-$digits-$c1$c2$c3"
    }

    private fun computeCrc16(magic: Int, token: Int): Int {
        var crc = 0xFFFF
        val bytes = byteArrayOf(
            ((magic ushr 8) and 0xFF).toByte(),
            (magic and 0xFF).toByte(),
            ((token ushr 24) and 0xFF).toByte(),
            ((token ushr 16) and 0xFF).toByte(),
            ((token ushr 8) and 0xFF).toByte(),
            (token and 0xFF).toByte()
        )
        for (b in bytes) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            for (i in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) {
                    (crc shl 1) xor 0x1021
                } else {
                    crc shl 1
                }
                crc = crc and 0xFFFF
            }
        }
        return crc
    }

    private fun buildPayloadBits(token: Int): IntArray {
        val crc = computeCrc16(MAGIC_HEADER, token)
        val payload = (MAGIC_HEADER.toLong() shl 48) or
            ((token.toLong() and 0xFFFFFFFFL) shl 16) or
            (crc.toLong() and 0xFFFFL)
        return IntArray(PAYLOAD_BITS) { bitIdx ->
            ((payload ushr (63 - bitIdx)) and 1L).toInt()
        }
    }

    /**
     * Embeds the invisible Pixel DNA spatial-frequency dipole watermark into the luminance channel.
     * Returns a newly allocated ARGB_8888 Bitmap capped at maxDim=1600px for crisp quality and fast processing.
     */
    fun embedPixelDna(source: Bitmap, tokenInt: Int, maxDim: Int = 1600): Bitmap {
        val working = scaleDownIfNeeded(source, maxDim).copy(Bitmap.Config.ARGB_8888, true)
        val w = working.width
        val h = working.height
        val pixels = IntArray(w * h)
        working.getPixels(pixels, 0, w, 0, 0, w, h)

        val bits = buildPayloadBits(tokenInt)

        for (slot in 0 until TOTAL_WM_BLOCKS) {
            val bitIdx = slot % PAYLOAD_BITS
            val targetBit = bits[bitIdx]
            val blockIdx = blockPermutation[slot]
            val bx = blockIdx % WATERMARK_GRID
            val by = blockIdx / WATERMARK_GRID

            val x0 = (bx * w) / WATERMARK_GRID
            val x1 = ((bx + 1) * w) / WATERMARK_GRID
            val y0 = (by * h) / WATERMARK_GRID
            val y1 = ((by + 1) * h) / WATERMARK_GRID
            val xMid = (x0 + x1) / 2
            if (xMid <= x0 || x1 <= xMid || y1 <= y0) continue

            var sumA = 0.0
            var countA = 0
            var sumB = 0.0
            var countB = 0

            for (y in y0 until y1) {
                val rowOffset = y * w
                for (x in x0 until xMid) {
                    val c = pixels[rowOffset + x]
                    val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
                    sumA += lum
                    countA++
                }
                for (x in xMid until x1) {
                    val c = pixels[rowOffset + x]
                    val lum = 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
                    sumB += lum
                    countB++
                }
            }

            if (countA == 0 || countB == 0) continue
            val meanA = (sumA / countA).toFloat()
            val meanB = (sumB / countB).toFloat()
            val currentDiff = meanA - meanB
            val targetDiff = if (targetBit == 1) DIPOLE_TARGET_DELTA else -DIPOLE_TARGET_DELTA

            val needsAdjust = if (targetBit == 1) currentDiff < targetDiff else currentDiff > targetDiff
            if (!needsAdjust) continue

            val halfShift = ((targetDiff - currentDiff) * 0.5f)
                .coerceIn(-MAX_PIXEL_SHIFT, MAX_PIXEL_SHIFT)
            val shiftA = halfShift.roundToInt()
            val shiftB = (-halfShift).roundToInt()

            if (shiftA == 0 && shiftB == 0) continue

            for (y in y0 until y1) {
                val rowOffset = y * w
                for (x in x0 until xMid) {
                    val idx = rowOffset + x
                    val c = pixels[idx]
                    val r = (Color.red(c) + shiftA).coerceIn(0, 255)
                    val g = (Color.green(c) + shiftA).coerceIn(0, 255)
                    val b = (Color.blue(c) + shiftA).coerceIn(0, 255)
                    pixels[idx] = Color.argb(255, r, g, b)
                }
                for (x in xMid until x1) {
                    val idx = rowOffset + x
                    val c = pixels[idx]
                    val r = (Color.red(c) + shiftB).coerceIn(0, 255)
                    val g = (Color.green(c) + shiftB).coerceIn(0, 255)
                    val b = (Color.blue(c) + shiftB).coerceIn(0, 255)
                    pixels[idx] = Color.argb(255, r, g, b)
                }
            }
        }

        working.setPixels(pixels, 0, w, 0, 0, w, h)
        return working
    }

    /**
     * Extracts the invisible Pixel DNA payload from any image (including JPEG-compressed and resized copies).
     */
    fun extractPixelDna(bitmap: Bitmap): PixelDnaExtraction {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 64 || h < 64) {
            return PixelDnaExtraction(false, null, null, 0f, 0)
        }
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val onesVotes = IntArray(PAYLOAD_BITS)
        val weightedScores = DoubleArray(PAYLOAD_BITS)

        for (slot in 0 until TOTAL_WM_BLOCKS) {
            val bitIdx = slot % PAYLOAD_BITS
            val blockIdx = blockPermutation[slot]
            val bx = blockIdx % WATERMARK_GRID
            val by = blockIdx / WATERMARK_GRID

            val x0 = (bx * w) / WATERMARK_GRID
            val x1 = ((bx + 1) * w) / WATERMARK_GRID
            val y0 = (by * h) / WATERMARK_GRID
            val y1 = ((by + 1) * h) / WATERMARK_GRID
            val xMid = (x0 + x1) / 2
            if (xMid <= x0 || x1 <= xMid || y1 <= y0) continue

            var sumA = 0.0
            var countA = 0
            var sumB = 0.0
            var countB = 0

            for (y in y0 until y1) {
                val rowOffset = y * w
                for (x in x0 until xMid) {
                    val c = pixels[rowOffset + x]
                    sumA += 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
                    countA++
                }
                for (x in xMid until x1) {
                    val c = pixels[rowOffset + x]
                    sumB += 0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
                    countB++
                }
            }

            if (countA > 0 && countB > 0) {
                val diff = (sumA / countA) - (sumB / countB)
                if (diff >= 0.0) onesVotes[bitIdx]++
                weightedScores[bitIdx] += diff.coerceIn(-12.0, 12.0)
            }
        }

        var decodedPayload = 0L
        var totalConsensus = 0f
        var strongBits = 0

        for (bitIdx in 0 until PAYLOAD_BITS) {
            val votesForOne = onesVotes[bitIdx]
            val votesForZero = REDUNDANCY - votesForOne
            val bit = if (votesForOne > votesForZero) {
                1
            } else if (votesForZero > votesForOne) {
                0
            } else {
                if (weightedScores[bitIdx] >= 0.0) 1 else 0
            }
            decodedPayload = (decodedPayload shl 1) or bit.toLong()
            val agreement = maxOf(votesForOne, votesForZero).toFloat() / REDUNDANCY.toFloat()
            totalConsensus += agreement
            if (agreement >= 0.625f) strongBits++
        }

        val magic = ((decodedPayload ushr 48) and 0xFFFFL).toInt()
        val token = ((decodedPayload ushr 16) and 0xFFFFFFFFL).toInt()
        val crc = (decodedPayload and 0xFFFFL).toInt()
        val expectedCrc = computeCrc16(magic, token)
        val isValid = (magic == MAGIC_HEADER) && (crc == expectedCrc)
        val signalIntegrity = (totalConsensus / PAYLOAD_BITS.toFloat()).coerceIn(0f, 1f)

        return PixelDnaExtraction(
            isValidSignature = isValid,
            tokenInt = if (isValid) token else null,
            extractedVerificationId = if (isValid) formatVerificationId(token) else null,
            signalIntegrity = signalIntegrity,
            bitConsensusCount = strongBits
        )
    }

    /**
     * Computes a 64-bit Perceptual Hash (pHash) via 32x32 2D DCT.
     */
    fun computePHash(bitmap: Bitmap): Long {
        val scaled = Bitmap.createScaledBitmap(bitmap, 32, 32, true)
        val pixels = IntArray(32 * 32)
        scaled.getPixels(pixels, 0, 32, 0, 0, 32, 32)

        val luma = Array(32) { y ->
            DoubleArray(32) { x ->
                val c = pixels[y * 32 + x]
                0.299 * Color.red(c) + 0.587 * Color.green(c) + 0.114 * Color.blue(c)
            }
        }

        // 1D DCT on rows (only first 9 frequencies needed for 1..8 AC band)
        val temp = Array(32) { DoubleArray(9) }
        for (y in 0 until 32) {
            for (u in 0 until 9) {
                var sum = 0.0
                val row = luma[y]
                val cosRow = dctCos32[u]
                for (x in 0 until 32) {
                    sum += row[x] * cosRow[x]
                }
                val alpha = if (u == 0) sqrt(1.0 / 32.0) else sqrt(2.0 / 32.0)
                temp[y][u] = alpha * sum
            }
        }

        // 1D DCT on columns for u, v in 1..8 (64 AC coefficients)
        val dctValues = DoubleArray(64)
        var idx = 0
        for (v in 1..8) {
            val cosCol = dctCos32[v]
            val alphaV = sqrt(2.0 / 32.0)
            for (u in 1..8) {
                var sum = 0.0
                for (y in 0 until 32) {
                    sum += temp[y][u] * cosCol[y]
                }
                dctValues[idx++] = alphaV * sum
            }
        }

        val sorted = dctValues.sortedArray()
        val median = (sorted[31] + sorted[32]) / 2.0

        var hash = 0L
        for (i in 0 until 64) {
            if (dctValues[i] > median) {
                hash = hash or (1L shl i)
            }
        }
        return hash
    }

    fun formatPHashHex(pHash: Long): String = pHash.toULong().toString(16).uppercase().padStart(16, '0')

    fun hammingDistance(hashA: Long, hashB: Long): Int = java.lang.Long.bitCount(hashA xor hashB)

    /**
     * Computes a compact 16x16 standardized luminance + chroma signature (512 bytes -> 1024 hex chars)
     * for localized Tamper & Edit X-Ray mapping.
     */
    fun computeBlockSignatureHex(bitmap: Bitmap): String {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val lumaMeans = DoubleArray(XRAY_TOTAL_BLOCKS)
        val chromaMeans = DoubleArray(XRAY_TOTAL_BLOCKS)

        for (gy in 0 until XRAY_GRID_DIM) {
            val y0 = (gy * h) / XRAY_GRID_DIM
            val y1 = ((gy + 1) * h) / XRAY_GRID_DIM
            for (gx in 0 until XRAY_GRID_DIM) {
                val x0 = (gx * w) / XRAY_GRID_DIM
                val x1 = ((gx + 1) * w) / XRAY_GRID_DIM
                var sumY = 0.0
                var sumC = 0.0
                var count = 0
                for (y in y0 until y1) {
                    val rowOffset = y * w
                    for (x in x0 until x1) {
                        val c = pixels[rowOffset + x]
                        val r = Color.red(c)
                        val g = Color.green(c)
                        val b = Color.blue(c)
                        sumY += 0.299 * r + 0.587 * g + 0.114 * b
                        sumC += (r - b).toDouble()
                        count++
                    }
                }
                val cellIdx = gy * XRAY_GRID_DIM + gx
                lumaMeans[cellIdx] = if (count > 0) sumY / count else 0.0
                chromaMeans[cellIdx] = if (count > 0) sumC / count else 0.0
            }
        }

        val yNorm = standardizeToSignedBytes(lumaMeans)
        val cNorm = standardizeToSignedBytes(chromaMeans)
        val combined = ByteArray(XRAY_TOTAL_BLOCKS * 2)
        System.arraycopy(yNorm, 0, combined, 0, XRAY_TOTAL_BLOCKS)
        System.arraycopy(cNorm, 0, combined, XRAY_TOTAL_BLOCKS, XRAY_TOTAL_BLOCKS)
        return combined.joinToString("") { "%02x".format(it) }
    }

    private fun standardizeToSignedBytes(values: DoubleArray): ByteArray {
        val mean = values.average()
        var variance = 0.0
        for (v in values) {
            val d = v - mean
            variance += d * d
        }
        val std = sqrt(variance / values.size).coerceAtLeast(1.0)
        return ByteArray(values.size) { i ->
            val z = ((values[i] - mean) / std).coerceIn(-3.0, 3.0)
            ((z / 3.0) * 127.0).roundToInt().coerceIn(-127, 127).toByte()
        }
    }

    private fun decodeHexBytes(hex: String): ByteArray {
        if (hex.length < XRAY_TOTAL_BLOCKS * 4) return ByteArray(0)
        return ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    /**
     * Multi-layer forensic verification combining Pixel DNA watermark extraction,
     * 64-bit pHash perceptual ledger matching, and 16x16 Tamper X-Ray Map generation.
     */
    fun analyzeImageForensics(
        uploadedBitmap: Bitmap,
        uploadedBytes: ByteArray,
        savedRecords: List<CaptureRecord>
    ): ForensicReport {
        val working = scaleDownIfNeeded(uploadedBitmap, 1600)
        val sha256 = computeSha256Hex(uploadedBytes)
        val uploadedPHash = computePHash(working)
        val uploadedPHashHex = formatPHashHex(uploadedPHash)
        val dna = extractPixelDna(working)

        // 1. Match record via Pixel DNA token first, then lowest pHash Hamming distance
        var matchedRecord: CaptureRecord? = dna.tokenInt?.let { token ->
            savedRecords.firstOrNull { it.tokenInt == token }
        }
        var bestDistance: Int? = matchedRecord?.let { hammingDistance(uploadedPHash, it.pHashBits) }

        if (matchedRecord == null && savedRecords.isNotEmpty()) {
            var minDist = Int.MAX_VALUE
            var candidate: CaptureRecord? = null
            for (rec in savedRecords) {
                val d = hammingDistance(uploadedPHash, rec.pHashBits)
                if (d < minDist) {
                    minDist = d
                    candidate = rec
                }
            }
            if (candidate != null && minDist <= 16) {
                matchedRecord = candidate
                bestDistance = minDist
            }
        }

        // 2. Compute 16x16 Tamper X-Ray block difference if matched
        var tamperedMask = List(XRAY_TOTAL_BLOCKS) { false }
        var tamperedCount = 0

        if (matchedRecord != null) {
            val origBytes = decodeHexBytes(matchedRecord.blockSignatureHex)
            val currBytes = decodeHexBytes(computeBlockSignatureHex(working))
            if (origBytes.size == XRAY_TOTAL_BLOCKS * 2 && currBytes.size == XRAY_TOTAL_BLOCKS * 2) {
                val blockErrors = DoubleArray(XRAY_TOTAL_BLOCKS)
                for (i in 0 until XRAY_TOTAL_BLOCKS) {
                    val yDiff = abs(origBytes[i].toInt() - currBytes[i].toInt()) / 127.0 * 3.0
                    val cDiff = abs(
                        origBytes[XRAY_TOTAL_BLOCKS + i].toInt() -
                            currBytes[XRAY_TOTAL_BLOCKS + i].toInt()
                    ) / 127.0 * 3.0
                    blockErrors[i] = 0.72 * yDiff + 0.28 * cDiff
                }
                // Robust baseline: subtract median minor recompression noise
                val sortedErr = blockErrors.sortedArray()
                val medianNoise = sortedErr[XRAY_TOTAL_BLOCKS / 2].coerceAtMost(0.28)
                val mask = MutableList(XRAY_TOTAL_BLOCKS) { false }
                for (i in 0 until XRAY_TOTAL_BLOCKS) {
                    val residual = blockErrors[i] - medianNoise
                    if (residual > 0.42) {
                        mask[i] = true
                        tamperedCount++
                    }
                }
                tamperedMask = mask
            }
        }

        // 3. Classify verdict & compute confidence
        val exactShaMatch = matchedRecord?.sha256Hex == sha256
        val dist = bestDistance ?: 64

        val verdict: AuthenticityVerdict
        val confidence: Int
        val compressionStatus: String

        when {
            matchedRecord != null && tamperedCount > 8 -> {
                verdict = AuthenticityVerdict.TAMPERED_PARTIALLY_EDITED
                val intactRatio = 1f - (tamperedCount.toFloat() / XRAY_TOTAL_BLOCKS.toFloat())
                confidence = (42 + (intactRatio * 40f)).roundToInt().coerceIn(35, 84)
                compressionStatus = if (dna.isValidSignature) {
                    "PIXEL DNA INTACT • LOCALIZED REGION TAMPERING"
                } else {
                    "PHASH MATCHED • PIXEL DNA DISRUPTED BY EDITS"
                }
            }
            matchedRecord != null && (dna.isValidSignature || dist <= 10) -> {
                verdict = AuthenticityVerdict.AUTHENTIC_LIVE_CAPTURE
                confidence = when {
                    exactShaMatch -> 100
                    dna.isValidSignature && dist <= 4 -> 98
                    dna.isValidSignature -> (92 + (dna.signalIntegrity * 6f)).roundToInt().coerceIn(90, 98)
                    else -> (94 - dist).coerceIn(82, 95)
                }
                compressionStatus = when {
                    exactShaMatch -> "BIT-EXACT ORIGINAL SEAL"
                    dna.isValidSignature -> "SURVIVED JPEG / RESIZE (PIXEL DNA LOCKED)"
                    else -> "SURVIVED RECOMPRESSION (PHASH Δ=$dist)"
                }
            }
            dna.isValidSignature -> {
                // Valid Pixel DNA extracted even without local Vault record!
                verdict = AuthenticityVerdict.AUTHENTIC_LIVE_CAPTURE
                confidence = (86 + (dna.signalIntegrity * 10f)).roundToInt().coerceIn(85, 96)
                compressionStatus = "PIXEL DNA DECODED FROM PIXELS (EXTERNAL LEDGER)"
            }
            else -> {
                verdict = AuthenticityVerdict.UNVERIFIED_NO_SIGNATURE
                confidence = (18 - (dna.signalIntegrity * 10f)).roundToInt().coerceIn(4, 24)
                compressionStatus = "NO PIXEL DNA WATERMARK DETECTED"
            }
        }

        val deviceIntegrity = when {
            matchedRecord != null -> "${matchedRecord.deviceModel} • ${matchedRecord.gyroStatus}"
            dna.isValidSignature -> "HARDWARE CAMERA DNA PRESENT"
            else -> "NO ATTESTED DEVICE TELEMETRY"
        }

        return ForensicReport(
            verdict = verdict,
            confidencePercent = confidence,
            matchedRecord = matchedRecord,
            pixelDnaExtraction = dna,
            uploadedSha256Hex = sha256,
            uploadedPHashHex = uploadedPHashHex,
            pHashHammingDistance = bestDistance,
            compressionSurvivalStatus = compressionStatus,
            deviceIntegrityStatus = deviceIntegrity,
            tamperedBlockMask = tamperedMask,
            tamperedBlockCount = tamperedCount,
            analyzedWidth = working.width,
            analyzedHeight = working.height
        )
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        val largest = maxOf(w, h)
        if (largest <= maxDim) return bitmap
        val scale = maxDim.toFloat() / largest.toFloat()
        val newW = (w * scale).roundToInt().coerceAtLeast(64)
        val newH = (h * scale).roundToInt().coerceAtLeast(64)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }
}
