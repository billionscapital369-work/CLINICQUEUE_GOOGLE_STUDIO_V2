package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object ImageEncodingHelper {

    suspend fun encodeImageUriToDataUrl(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 512,
        maxDataUrlChars: Int = 350_000,
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: throw IllegalStateException("Unable to read selected image.")

            val srcWidth = bounds.outWidth
            val srcHeight = bounds.outHeight
            require(srcWidth > 0 && srcHeight > 0) { "Selected file is not a valid image." }

            var sampleSize = 1
            while (max(srcWidth / sampleSize, srcHeight / sampleSize) > maxDimensionPx * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            var bitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: throw IllegalStateException("Unable to decode selected image.")

            try {
                val maxSide = max(bitmap.width, bitmap.height)
                if (maxSide > maxDimensionPx) {
                    val scale = maxDimensionPx.toFloat() / maxSide.toFloat()
                    val scaledW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
                    val scaledH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
                    val scaled = Bitmap.createScaledBitmap(bitmap, scaledW, scaledH, true)
                    if (scaled !== bitmap) {
                        bitmap.recycle()
                        bitmap = scaled
                    }
                }

                val baos = ByteArrayOutputStream()
                var encoded = ""
                for (quality in listOf(82, 72, 60, 48)) {
                    baos.reset()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, quality, baos)
                    val candidate = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                    if (candidate.length <= maxDataUrlChars) {
                        encoded = candidate
                        break
                    }
                }
                if (encoded.isEmpty()) {
                    // Final shrink step for unusually dense images
                    val halfW = (bitmap.width / 2).coerceAtLeast(64)
                    val halfH = (bitmap.height / 2).coerceAtLeast(64)
                    val smaller = Bitmap.createScaledBitmap(bitmap, halfW, halfH, true)
                    if (smaller !== bitmap) {
                        bitmap.recycle()
                        bitmap = smaller
                    }
                    baos.reset()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 55, baos)
                    encoded = "data:image/jpeg;base64," + Base64.encodeToString(baos.toByteArray(), Base64.NO_WRAP)
                }
                require(encoded.length <= maxDataUrlChars) {
                    "Selected image is too large even after compression. Choose a simpler image."
                }
                encoded
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    fun decodeBase64ImageBitmap(dataUrl: String): Bitmap? {
        if (dataUrl.isBlank()) return null
        val marker = ";base64,"
        val idx = dataUrl.indexOf(marker)
        if (!dataUrl.startsWith("data:image/") || idx <= 0) return null
        return runCatching {
            val base64Part = dataUrl.substring(idx + marker.length)
            val bytes = Base64.decode(base64Part, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
}
