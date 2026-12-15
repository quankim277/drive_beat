package com.drivebeat.player.data.source

import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Cover art embedded in local files. Small enough a job not to need an image library. */
class ArtworkLoader(private val context: Context) {
    private val dispatcher = Dispatchers.IO.limitedParallelism(2)

    private val cache = object : LruCache<String, ImageBitmap>(CACHE_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap) = value.width * value.height * 4
    }
    private val withoutArt = LruCache<String, Boolean>(2_000)

    fun cached(uri: String, sizePx: Int): ImageBitmap? = cache[key(uri, sizePx)]

    suspend fun load(uri: String, sizePx: Int): ImageBitmap? {
        cached(uri, sizePx)?.let { return it }
        if (withoutArt[uri] == true) return null
        return withContext(dispatcher) {
            val bitmap = runCatching { decode(uri, sizePx) }.getOrNull()
            if (bitmap != null) cache.put(key(uri, sizePx), bitmap) else withoutArt.put(uri, true)
            bitmap
        }
    }

    private fun decode(uri: String, sizePx: Int): ImageBitmap? {
        val retriever = MediaMetadataRetriever()
        val bytes = try {
            retriever.setDataSource(context, Uri.parse(uri))
            retriever.embeddedPicture
        } finally {
            retriever.release()
        } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= sizePx) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
    }

    private fun key(uri: String, sizePx: Int) = "$uri@$sizePx"

    private companion object {
        const val CACHE_BYTES = 16 * 1024 * 1024
    }
}
