package com.easycall.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Contact photos, scaled and cut to a circle off the main thread, ready to draw like an icon. */
class Photos(private val resolver: ContentResolver, private val size: Int) {
    private val cache = LruCache<String, ImageBitmap>(200)
    private val worker = Dispatchers.IO.limitedParallelism(2)

    fun cached(uri: String): ImageBitmap? = cache[uri]

    suspend fun load(uri: String): ImageBitmap? = withContext(worker) {
        cache[uri] ?: decode(uri)?.also { cache.put(uri, it) }
    }

    private fun decode(uri: String): ImageBitmap? = resolver.readPhoto(uri, size) { decoder ->
        decoder.setPostProcessor { canvas ->
            val outside = Path().apply {
                fillType = Path.FillType.INVERSE_EVEN_ODD
                addCircle(size / 2f, size / 2f, size / 2f, Path.Direction.CW)
            }
            val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.TRANSPARENT
                xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
            }
            canvas.drawPath(outside, eraser)
            PixelFormat.TRANSLUCENT
        }
    }?.asImageBitmap()
}

/** A contact's photo as a square of [size] pixels, its middle. Null when it is gone or unreadable. */
fun ContentResolver.readPhoto(uri: String, size: Int, prepare: (ImageDecoder) -> Unit): Bitmap? = try {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(this, Uri.parse(uri))) { decoder, info, _ ->
        val scale = max(size / info.size.width.toFloat(), size / info.size.height.toFloat())
        val width = max(size, (info.size.width * scale).toInt())
        val height = max(size, (info.size.height * scale).toInt())
        decoder.setTargetSize(width, height)
        val left = (width - size) / 2
        val top = (height - size) / 2
        decoder.crop = Rect(left, top, left + size, top + size)
        prepare(decoder)
    }
} catch (_: IOException) {
    null
}

val LocalPhotos = staticCompositionLocalOf<Photos> { error("No photos") }

@Composable
fun rememberPhotos(): Photos {
    val resolver = LocalContext.current.contentResolver
    val size = with(LocalDensity.current) { Glyphs.AvatarSize.roundToPx() }
    return remember(resolver, size) { Photos(resolver, size) }
}
