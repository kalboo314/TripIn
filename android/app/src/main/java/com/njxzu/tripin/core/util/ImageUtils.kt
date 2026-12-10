package com.njxzu.tripin.core.util

import android.content.Context
import androidx.core.graphics.scale
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max

object ImageUtils {
    /** Decodes [uri] (EXIF-rotated), downscaled so the longest side is at most [maxDimension] px. */
    suspend fun load(context: Context, uri: Uri, maxDimension: Int = 1600): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val longest = max(info.size.width, info.size.height)
                if (longest > maxDimension) {
                    val scale = maxDimension.toFloat() / longest
                    decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
                }
            }
        }.getOrNull()
    }

    /** Downscales so the longest side is at most [maxDimension] px. */
    fun resized(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension || longest == 0) return bitmap
        val scale = maxDimension.toFloat() / longest
        return bitmap.scale((bitmap.width * scale).toInt(), (bitmap.height * scale).toInt())
    }

    /** Resized + JPEG-compressed bytes that fit under [maxBytes] (best effort). */
    fun jpegUnder(bitmap: Bitmap, maxBytes: Int, maxDimension: Int = 1080): ByteArray {
        val image = resized(bitmap, maxDimension)
        var quality = 70
        var data = compress(image, quality)
        while (data.size > maxBytes && quality > 20) {
            quality -= 10
            data = compress(image, quality)
        }
        return data
    }

    private fun compress(bitmap: Bitmap, quality: Int): ByteArray =
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()

    fun toBase64(bytes: ByteArray): String = Base64.encodeToString(bytes, Base64.NO_WRAP)

    // Decode base64 once per diary entry, cached so scrolling doesn't re-decode.
    private val cache = LruCache<String, Bitmap>(24)

    fun decodeBase64(id: String, base64: String): Bitmap? {
        cache.get(id)?.let { return it }
        return runCatching {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()?.also { cache.put(id, it) }
    }
}
