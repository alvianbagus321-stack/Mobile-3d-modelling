package com.example.importer

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

object ImportTextureDecoder {
    private val KTX2_MAGIC = byteArrayOf(
        0xAB.toByte(), 0x4B, 0x54, 0x58, 0x20, 0x32, 0x30, 0xBB.toByte(), 0x0D, 0x0A, 0x1A, 0x0A
    )
    private val PNG_MAGIC = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    )

    fun decodeAndOptimize(
        id: String,
        name: String,
        bytes: ByteArray,
        mimeHint: String? = null,
        maxDimension: Int = 2048,
        preferLossless: Boolean = false,
        issues: MutableList<ImportIssue>
    ): ImportedTexture? {
        if (bytes.isEmpty()) {
            issues.add(ImportIssue(ImportSeverity.WARNING, "TEXTURE_EMPTY", "Tekstur '$name' kosong; dilewati."))
            return null
        }

        // Detect KTX2 (KHR_texture_basisu) and handle gracefully without crashing
        if (isKtx2(bytes) || mimeHint?.equals("image/ktx2", ignoreCase = true) == true ||
            name.endsWith(".ktx2", ignoreCase = true)
        ) {
            issues.add(
                ImportIssue(
                    ImportSeverity.WARNING,
                    "KTX2_UNSUPPORTED_FALLBACK",
                    "Tekstur KTX2/BasisU ('$name') tidak didekode native offline; fallback warna PBR digunakan."
                )
            )
            return null
        }

        val detectedMime = detectImageMime(bytes, mimeHint, name)
        if (detectedMime == null) {
            issues.add(
                ImportIssue(
                    ImportSeverity.WARNING,
                    "TEXTURE_UNSUPPORTED_FORMAT",
                    "Format tekstur '$name' tidak didukung; dilewati dengan aman."
                )
            )
            return null
        }

        // Try Android BitmapFactory decode + automatic downscale > maxDimension to prevent mobile OOM
        val androidResult = tryDecodeWithAndroidBitmap(
            id = id,
            name = name,
            bytes = bytes,
            detectedMime = detectedMime,
            maxDimension = maxDimension.coerceIn(256, 4096),
            preferLossless = preferLossless,
            issues = issues
        )
        if (androidResult != null) return androidResult

        // Fallback path (e.g. pure JVM unit tests or valid raw PNG/JPEG/WebP passthrough)
        val (w, h) = probeHeaderDimensions(bytes, detectedMime)
        val base64 = encodeBase64(bytes)
        return ImportedTexture(
            id = id,
            name = name,
            mimeType = detectedMime,
            dataUri = "data:$detectedMime;base64,$base64",
            width = w,
            height = h,
            downscaled = false
        )
    }

    private fun tryDecodeWithAndroidBitmap(
        id: String,
        name: String,
        bytes: ByteArray,
        detectedMime: String,
        maxDimension: Int,
        preferLossless: Boolean,
        issues: MutableList<ImportIssue>
    ): ImportedTexture? {
        var bitmap: Bitmap? = null
        var scaledBitmap: Bitmap? = null
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
            val srcW = boundsOpts.outWidth
            val srcH = boundsOpts.outHeight
            if (srcW <= 0 || srcH <= 0) {
                return null
            }

            val needsDownscale = srcW > maxDimension || srcH > maxDimension
            // Fast path: if already <= maxDimension and already web-ready PNG/JPEG/WebP, avoid re-encoding overhead
            if (!needsDownscale && (detectedMime == "image/png" || detectedMime == "image/jpeg" || detectedMime == "image/webp")) {
                return ImportedTexture(
                    id = id,
                    name = name,
                    mimeType = detectedMime,
                    dataUri = "data:$detectedMime;base64,${encodeBase64(bytes)}",
                    width = srcW,
                    height = srcH,
                    downscaled = false
                )
            }

            var inSampleSize = 1
            while ((srcW / inSampleSize) > maxDimension * 2 || (srcH / inSampleSize) > maxDimension * 2) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null

            val finalBitmap: Bitmap = if (bitmap.width > maxDimension || bitmap.height > maxDimension) {
                val scale = maxDimension.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
                val targetW = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val targetH = (bitmap.height * scale).toInt().coerceAtLeast(1)
                scaledBitmap = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
                scaledBitmap
            } else {
                bitmap
            }

            val outStream = ByteArrayOutputStream()
            val hasAlpha = finalBitmap.hasAlpha()
            val outMime: String
            if (preferLossless || hasAlpha) {
                finalBitmap.compress(Bitmap.CompressFormat.PNG, 100, outStream)
                outMime = "image/png"
            } else {
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 88, outStream)
                outMime = "image/jpeg"
            }
            val encodedBytes = outStream.toByteArray()

            if (needsDownscale) {
                issues.add(
                    ImportIssue(
                        ImportSeverity.INFO,
                        "TEXTURE_DOWNSCALED",
                        "Tekstur '$name' diubah ukurannya dari ${srcW}x${srcH} ke ${finalBitmap.width}x${finalBitmap.height} untuk mencegah OOM."
                    )
                )
            }

            ImportedTexture(
                id = id,
                name = name,
                mimeType = outMime,
                dataUri = "data:$outMime;base64,${encodeBase64(encodedBytes)}",
                width = finalBitmap.width,
                height = finalBitmap.height,
                downscaled = needsDownscale
            )
        } catch (_: Throwable) {
            null
        } finally {
            if (scaledBitmap != null && scaledBitmap !== bitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
            if (bitmap != null && !bitmap.isRecycled) {
                bitmap.recycle()
            }
        }
    }

    fun isKtx2(bytes: ByteArray): Boolean {
        if (bytes.size < KTX2_MAGIC.size) return false
        for (i in KTX2_MAGIC.indices) {
            if (bytes[i] != KTX2_MAGIC[i]) return false
        }
        return true
    }

    fun detectImageMime(bytes: ByteArray, mimeHint: String?, name: String): String? {
        if (bytes.size >= 8 && PNG_MAGIC.indices.all { bytes[it] == PNG_MAGIC[it] }) {
            return "image/png"
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return "image/jpeg"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        if (bytes.size >= 2 && bytes[0] == 'B'.code.toByte() && bytes[1] == 'M'.code.toByte()) {
            return "image/bmp"
        }
        val cleanHint = mimeHint?.lowercase(Locale.US)?.trim()
        if (cleanHint in setOf("image/png", "image/jpeg", "image/jpg", "image/webp", "image/bmp")) {
            return if (cleanHint == "image/jpg") "image/jpeg" else cleanHint
        }
        return when (name.substringAfterLast('.', "").lowercase(Locale.US)) {
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "bmp" -> "image/bmp"
            else -> null
        }
    }

    private fun probeHeaderDimensions(bytes: ByteArray, mime: String): Pair<Int, Int> {
        return when (mime) {
            "image/png" -> {
                if (bytes.size >= 24) {
                    val bb = ByteBuffer.wrap(bytes, 16, 8).order(ByteOrder.BIG_ENDIAN)
                    bb.int.coerceAtLeast(1) to bb.int.coerceAtLeast(1)
                } else 0 to 0
            }
            "image/webp" -> {
                if (bytes.size >= 30 &&
                    bytes[12] == 'V'.code.toByte() && bytes[13] == 'P'.code.toByte() &&
                    bytes[14] == '8'.code.toByte() && bytes[15] == 'X'.code.toByte()
                ) {
                    val w = 1 + ((bytes[24].toInt() and 0xFF) or
                        ((bytes[25].toInt() and 0xFF) shl 8) or
                        ((bytes[26].toInt() and 0xFF) shl 16))
                    val h = 1 + ((bytes[27].toInt() and 0xFF) or
                        ((bytes[28].toInt() and 0xFF) shl 8) or
                        ((bytes[29].toInt() and 0xFF) shl 16))
                    w to h
                } else 0 to 0
            }
            else -> 0 to 0
        }
    }

    private fun encodeBase64(bytes: ByteArray): String {
        return try {
            Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Throwable) {
            java.util.Base64.getEncoder().encodeToString(bytes)
        }
    }
}
