package com.epicstudios.epicclient

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Pictures from the internet: a small memory cache, a folder Android may empty, and never more than four downloads at once. */
object EpicImages {
    private val memory = object : LruCache<String, Bitmap>(12 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }
    private val downloads = Semaphore(4)

    fun cached(url: String, size: Int): Bitmap? = memory.get("$url $size")

    /** @param size the longest side that is needed, in pixels */
    suspend fun load(context: Context, url: String, size: Int): Bitmap? = cached(url, size) ?: withContext(Dispatchers.IO) {
        runCatching {
            val file = File(context.cacheDir, "pictures/" + UUID.nameUUIDFromBytes(url.toByteArray()))
            if (!file.isFile) downloads.withPermit { EpicNet.picture(url, file) }
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.path, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= size) sample *= 2
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
                ?.also { memory.put("$url $size", it) } ?: run { file.delete(); null }
        }.getOrNull()
    }
}

@Composable
internal fun EpicPicture(url: String?, size: Int, modifier: Modifier = Modifier, scale: ContentScale = ContentScale.Crop, empty: @Composable () -> Unit = {}) {
    val context = LocalContext.current
    val bitmap by produceState(url?.let { EpicImages.cached(it, size) }, url) {
        value = url?.takeIf { it.isNotEmpty() }?.let { EpicImages.load(context, it, size) }
    }
    val picture = bitmap
    if (picture != null) Image(picture.asImageBitmap(), null, modifier, contentScale = scale) else empty()
}
