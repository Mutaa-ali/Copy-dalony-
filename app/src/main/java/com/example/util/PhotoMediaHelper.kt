package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

object PhotoMediaHelper {
    private const val MAX_DIMENSION_PX = 720
    private const val MAX_ENCODED_CHARS = 140_000

    suspend fun encodePickerUriToBase64(context: Context, uri: Uri): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val bitmap = decodeScaledBitmap(context, uri)
                    ?: throw IllegalStateException("Could not decode selected photo.")
                try {
                    compressBitmapToBase64(bitmap)
                } finally {
                    bitmap.recycle()
                }
            }
        }

    fun decodeBase64ToBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? =
        decodeBase64ToBitmap(base64)?.asImageBitmap()

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val width = info.size.width
                val height = info.size.height
                val largest = max(width, height)
                if (largest > MAX_DIMENSION_PX) {
                    val scale = MAX_DIMENSION_PX.toFloat() / largest.toFloat()
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
                decoder.isMutableRequired = false
            }
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        var sampleSize = 1
        while (
            boundsOpts.outWidth / sampleSize > MAX_DIMENSION_PX ||
            boundsOpts.outHeight / sampleSize > MAX_DIMENSION_PX
        ) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        return context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }

    private fun compressBitmapToBase64(source: Bitmap): String {
        var current = source
        var resized: Bitmap? = null
        try {
            for (scaleStep in listOf(1.0f, 0.75f, 0.55f)) {
                val target = if (scaleStep < 1.0f) {
                    resized?.recycle()
                    val scaled = Bitmap.createScaledBitmap(
                        current,
                        (current.width * scaleStep).roundToInt().coerceAtLeast(1),
                        (current.height * scaleStep).roundToInt().coerceAtLeast(1),
                        true
                    )
                    resized = scaled
                    scaled
                } else {
                    current
                }

                for (quality in listOf(78, 62, 48, 35)) {
                    val out = ByteArrayOutputStream()
                    target.compress(Bitmap.CompressFormat.JPEG, quality, out)
                    val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                    if (encoded.length <= MAX_ENCODED_CHARS) {
                        return encoded
                    }
                }
            }
            throw IllegalArgumentException("Selected photo is too large; choose another photo.")
        } finally {
            resized?.recycle()
        }
    }
}
