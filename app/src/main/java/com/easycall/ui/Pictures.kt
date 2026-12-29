package com.easycall.ui

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.easycall.R
import com.easycall.data.Face
import com.easycall.data.Photo
import com.easycall.data.Portrait
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A [photo] in the size in which it is shown, in pixels, with its corners cut off round. */
data class PhotoCut(val photo: Photo, val width: Int, val height: Int, val corner: Int)

/** The icons and the pictures of people. Each is made once for every size, and then only has to be put on the screen. */
class Pictures(private val context: Context) {
    private var glyphs: Glyphs? = null
    private val cache = object : LruCache<Any, ImageBitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: Any, value: ImageBitmap) = 4 * value.width * value.height
    }
    private val readers = Dispatchers.IO.limitedParallelism(2)

    /** For a screen of that [density], and letters of that size. It hardly ever changes, so only the last ones are kept. */
    @Synchronized
    fun glyphs(density: Density): Glyphs =
        glyphs?.takeIf { it.fit(density) } ?: Glyphs(density).also { glyphs = it }

    /** Somebody drawn, [size] pixels wide and high, with nothing behind. */
    @Synchronized // Android keeps parts of a drawing in one place for all who draw it.
    fun face(face: Face, size: Int): ImageBitmap = made(face to size) {
        paint(size, size) { drawFace(face, 0f, 0f, size.toFloat()) }
    }

    /** A square with round corners for somebody without a photo. Initials are not in it, only what goes behind them. */
    @Synchronized
    fun avatar(portrait: Portrait, size: Int, colors: Palette = Colors, ground: Color = colors.Quiet): ImageBitmap {
        val face = portrait.face
        val isUnknown = face == null && portrait.initials == null
        return made(listOf(face, isUnknown, ground, size)) {
            paint(size, size, corner = size * CORNER) {
                drawColor(ground.toArgb())
                if (face != null) {
                    drawFace(face, left = -0.03f * size, top = -0.04f * size, size = 1.06f * size)
                } else if (isUnknown) {
                    val someone = context.getDrawable(R.drawable.someone)!!.mutate()
                    someone.setTint(colors.OnQuiet.toArgb())
                    val inset = size / 5
                    someone.setBounds(inset, inset, size - inset, size - inset)
                    someone.draw(this)
                }
            }
        }
    }

    private fun Canvas.drawFace(face: Face, left: Float, top: Float, size: Float) {
        val drawing = context.getDrawable(face.drawing)!!
        drawing.setBounds(left.toInt(), top.toInt(), (left + size).toInt(), (top + size).toInt())
        drawing.draw(this)
    }

    private fun made(key: Any, make: () -> ImageBitmap): ImageBitmap = cache[key] ?: make().also { cache.put(key, it) }

    fun cached(cut: PhotoCut): ImageBitmap? = cache[cut]

    /** Null when the photo is gone or unreadable. */
    suspend fun load(cut: PhotoCut): ImageBitmap? = withContext(readers) {
        cached(cut) ?: context.contentResolver.readPhoto(cut.photo.uri, cut.width, cut.height) { decoder ->
            decoder.setPostProcessor { canvas ->
                canvas.cutCorners(cut.width, cut.height, cut.corner.toFloat())
                PixelFormat.TRANSLUCENT
            }
        }?.asImageBitmap()?.also { cache.put(cut, it) }
    }

    /** Has the letters and the icons ready before anybody looks, which would otherwise be left to the main thread. */
    suspend fun prepare() {
        glyphs(Density(context))
        createFontFamilyResolver(context).preload(Jakarta)
    }

    /** The same with the pictures of these people for the home screen. */
    fun prepare(portraits: List<Portrait>) = with(Density(context)) {
        for (portrait in portraits.distinct()) {
            avatar(portrait, Sizes.Avatar.roundToPx())
            avatar(portrait, TileFace.roundToPx())
        }
    }
}

private val Face.drawing: Int
    get() = when (this) {
        Face.Mother -> R.drawable.face_mother
        Face.Father -> R.drawable.face_father
        Face.Daughter -> R.drawable.face_daughter
        Face.Son -> R.drawable.face_son
        Face.Doctor -> R.drawable.face_doctor
        Face.Aunt -> R.drawable.face_aunt
        Face.Uncle -> R.drawable.face_uncle
        Face.Wife -> R.drawable.face_wife
        Face.Grandmother -> R.drawable.face_grandmother
        Face.Grandfather -> R.drawable.face_grandfather
        Face.Boy -> R.drawable.face_boy
    }

private fun paint(width: Int, height: Int, corner: Float = 0f, draw: Canvas.() -> Unit): ImageBitmap {
    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.draw()
    if (corner > 0) canvas.cutCorners(width, height, corner)
    bitmap.prepareToDraw()
    return bitmap.asImageBitmap()
}

/** Erases what lies outside of a rectangle with round corners. */
private fun Canvas.cutCorners(width: Int, height: Int, corner: Float) {
    val outside = Path().apply {
        fillType = Path.FillType.INVERSE_EVEN_ODD
        addRoundRect(0f, 0f, width.toFloat(), height.toFloat(), corner, corner, Path.Direction.CW)
    }
    val eraser = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.TRANSPARENT
        xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC)
    }
    drawPath(outside, eraser)
}

/** The middle of a contact's photo, that many pixels wide and high. Null when it is gone or unreadable. */
fun ContentResolver.readPhoto(uri: String, width: Int, height: Int, prepare: (ImageDecoder) -> Unit): Bitmap? = try {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(this, Uri.parse(uri))) { decoder, info, _ ->
        val scale = max(width / info.size.width.toFloat(), height / info.size.height.toFloat())
        val wide = max(width, (info.size.width * scale).toInt())
        val high = max(height, (info.size.height * scale).toInt())
        decoder.setTargetSize(wide, high)
        val left = (wide - width) / 2
        val top = (high - height) / 3 // Faces are rather in the upper part.
        decoder.crop = Rect(left, top, left + width, top + height)
        prepare(decoder)
    }
} catch (_: IOException) {
    null
} catch (_: SecurityException) {
    null // The contacts may not be read any more.
}

/** A picture as it goes into the contacts: square, and no larger than Android keeps it. Null when it is unreadable. */
fun ContentResolver.readJpeg(uri: Uri): ByteArray? =
    readPhoto(uri.toString(), CONTACT_PHOTO, CONTACT_PHOTO) { it.allocator = ImageDecoder.ALLOCATOR_SOFTWARE }?.let { bitmap ->
        ByteArrayOutputStream().also { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }.toByteArray()
    }

private const val CONTACT_PHOTO = 720

val LocalPictures = staticCompositionLocalOf<Pictures> { error("No pictures") }

/** The photo as soon as it has been read, and only this one: a row soon stands for somebody else. */
@Composable
fun photoOf(photo: Photo?, width: Int, height: Int, corner: Int): State<ImageBitmap?>? {
    if (photo == null) return null
    val pictures = LocalPictures.current
    val cut = PhotoCut(photo, width, height, corner)
    val picture = remember(cut) { mutableStateOf(pictures.cached(cut)) }
    LaunchedEffect(cut) { if (picture.value == null) picture.value = pictures.load(cut) }
    return picture
}

/** Somebody in a row. Read out is only the name next to it. */
@Composable
fun Avatar(portrait: Portrait, modifier: Modifier = Modifier, size: Dp = Sizes.Avatar, ground: Color = Colors.Quiet) {
    val density = LocalDensity.current
    val pixels = with(density) { size.roundToPx() }
    val pictures = LocalPictures.current
    val photo = photoOf(portrait.photo, pixels, pixels, corner = (pixels * CORNER).toInt())
    val colors = Colors
    val plain = remember(portrait, pixels, colors, ground) { pictures.avatar(portrait, pixels, colors, ground) }
    val square = modifier
        .size(size)
        .clearAndSetSemantics {}
        .drawWithContent {
            val picture = photo?.value
            drawCentered(picture ?: plain)
            if (picture == null) drawContent()
        }
    if (portrait.face == null && portrait.initials != null) {
        // Sized for the square, not for the reader: two letters always have to fit in it.
        val letters = Texts.Initials.copy(fontSize = with(density) { (size * 0.38f).toSp() })
        BasicText(portrait.initials, square.wrapContentSize(), style = letters, maxLines = 1, softWrap = false)
    } else {
        Spacer(square)
    }
}
