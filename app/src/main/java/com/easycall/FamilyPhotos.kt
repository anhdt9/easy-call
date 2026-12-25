package com.easycall

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
import android.appwidget.AppWidgetManager.INVALID_APPWIDGET_ID
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT
import android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader.TileMode.CLAMP
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import com.easycall.data.ContactBook
import com.easycall.data.ContactItem.Person
import com.easycall.data.Kept
import com.easycall.data.Portrait
import com.easycall.data.someMayBeMissing
import com.easycall.ui.CORNER
import com.easycall.ui.LINE
import com.easycall.ui.fitName
import com.easycall.ui.readPhoto
import com.easycall.ui.vivid
import com.easycall.ui.widthsIn

/** Draws every [FamilyWidget] and remembers whom each of them is for. */
class FamilyPhotos(private val context: Context) {
    private val prefs = context.getSharedPreferences("family", Context.MODE_PRIVATE)
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
    private val widgets get() = manager?.getAppWidgetIds(ComponentName(context, FamilyWidget::class.java)) ?: IntArray(0)

    /** What each widget shows by now. */
    private val drawn = HashMap<Int, Tile>()

    /** [person] is null when nobody has been picked, or, if it [isUnclear], when somebody has to be picked again. */
    private data class Tile(
        val person: Shown?,
        val isUnclear: Boolean,
        val mayReadContacts: Boolean,
        val width: Int,
        val height: Int,
    )

    private data class Shown(val name: String, val number: String, val portrait: Portrait)

    fun put(person: Person, widget: Int) = put(Kept(person), widget)

    private fun put(kept: Kept, widget: Int) = prefs.edit().putString(widget.toString(), kept.toString()).apply()

    private fun whoIsOn(widget: Int): Kept? = prefs.getString(widget.toString(), null)?.let(Kept::from)

    fun forget(widgets: IntArray) = prefs.edit().apply { for (widget in widgets) remove(widget.toString()) }.apply()

    /**
     * Asks the phone's home screen for a new widget with [person] on it. False when it does not take one that
     * way. Its answer, see [onPlaced], brings along whom it is for: the user may say no, or ask for two at once.
     */
    fun askFor(person: Person): Boolean {
        if (manager?.isRequestPinAppWidgetSupported != true) return false
        val provider = ComponentName(context, FamilyWidget::class.java)
        val answer = Intent(FamilyWidget.ACTION_PLACED).setComponent(provider)
            .putExtra(WHO, Kept(person).toString())
            .putExtra(ASKED_AT, SystemClock.elapsedRealtime())
            .putExtra(WIDGETS_BEFORE, widgets)
        // Android writes the number of the widget into it, which it may only do if the intent is mutable.
        val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val question = SystemClock.elapsedRealtime().toInt() // Each one gets an answer of its own.
        val callback = PendingIntent.getBroadcast(context, question, answer, PendingIntent.FLAG_ONE_SHOT or mutable)
        return manager.requestPinAppWidget(provider, null, callback)
    }

    /** The [answer] to [askFor]. Leaves the widget without a person when there is any doubt: then it asks for one itself. */
    fun onPlaced(answer: Intent) {
        val who = answer.getStringExtra(WHO) ?: return
        val waited = SystemClock.elapsedRealtime() - answer.getLongExtra(ASKED_AT, 0)
        if (waited !in 0..LONGEST_ANSWER_MS) return
        val named = answer.getIntExtra(EXTRA_APPWIDGET_ID, INVALID_APPWIDGET_ID)
        val before = answer.getIntArrayExtra(WIDGETS_BEFORE) ?: IntArray(0)
        val fresh = widgets.filter { it !in before && whoIsOn(it) == null }
        val widget = fresh.find { it == named } ?: fresh.singleOrNull().takeIf { named == INVALID_APPWIDGET_ID } ?: return
        put(Kept.from(who), widget)
    }

    /** Brings all of them up to date. [contacts] is null while the app may not read them. */
    fun draw(contacts: ContactBook?) {
        for (widget in widgets) {
            try {
                draw(widget, contacts)
            } catch (trouble: Exception) {
                Log.w("EasyCall", "Could not draw a widget", trouble) // No reason for the whole app to end.
            }
        }
    }

    private fun draw(widget: Int, contacts: ContactBook?) {
        val options = manager!!.getAppWidgetOptions(widget)
        val kept = whoIsOn(widget)
        // Right after the phone was switched on some contacts are still missing. Nobody has to be picked again for that.
        val isUnclear = kept != null && contacts?.isUnclear(kept) == true && !someMayBeMissing()
        val tile = Tile(
            kept?.takeUnless { isUnclear }?.let { shown(widget, it, contacts) },
            isUnclear,
            contacts != null,
            // Upright, a widget has the smallest of its widths and the largest of its heights.
            options.getInt(OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 80,
            options.getInt(OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 90,
        )
        if (drawn[widget] == tile) return
        val name = when {
            tile.person != null -> tile.person.name
            tile.isUnclear -> "Chọn lại"
            tile.mayReadContacts -> "Chọn người"
            else -> "Mở Easy Call"
        }
        val page = when {
            tile.person != null ->
                Intent(context, CallActivity::class.java).setData(Uri.fromParts("tel", tile.person.number, null))
            tile.mayReadContacts -> Intent(context, PickPersonActivity::class.java).putExtra(EXTRA_APPWIDGET_ID, widget)
            else -> Intent(context, MainActivity::class.java)
        }
        val views = RemoteViews(context.packageName, R.layout.widget_person)
        views.setImageViewBitmap(android.R.id.background, picture(tile, name))
        views.setContentDescription(android.R.id.background, if (tile.person != null) "Gọi $name" else name)
        views.setOnClickPendingIntent(
            android.R.id.background,
            PendingIntent.getActivity(
                context, widget, page.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            ),
        )
        manager.updateAppWidget(widget, views)
        drawn[widget] = tile
    }

    /** As the contacts have it now, which may be a new name, number or photo, or else as it was. */
    private fun shown(widget: Int, kept: Kept, contacts: ContactBook?): Shown {
        val found = contacts?.find(kept)
        if (found != null && Kept(found) != kept) put(found, widget)
        val person = found ?: kept.asPerson()
        return Shown(person.title, person.number, person.portrait)
    }

    /** Like the icon of an app: a picture with the [name] below, as large as the widget allows. */
    private fun picture(tile: Tile, name: String): Bitmap {
        val dp = context.resources.displayMetrics.density
        val label = labelFor(name, tile.width, tile.height, widthsIn(Typeface.DEFAULT_BOLD))
        val icon = label.iconSize(tile.width, tile.height)
        val picture = Bitmap.createBitmap((tile.width * dp).toInt(), (tile.height * dp).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)

        canvas.translate(0f, label.iconTop(icon, tile.height) * dp)
        canvas.withTranslation((tile.width - icon) / 2 * dp) { drawIcon(tile.person?.portrait, (icon * dp).toInt()) }

        val letters = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.DEFAULT_BOLD
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = label.size * dp
            setShadowLayer(label.size * 0.14f * dp, 0f, 0f, Color.BLACK)
        }
        val lineHeight = label.lineHeight * dp
        val baseline = icon * dp + (lineHeight - letters.ascent() - letters.descent()) / 2
        label.lines.forEachIndexed { i, line ->
            val text = TextUtils.ellipsize(line, TextPaint(letters), tile.width * dp, TextUtils.TruncateAt.END).toString()
            // Several shadows on top of each other make the name readable on any wallpaper.
            repeat(3) { canvas.drawText(text, picture.width / 2f, baseline + i * lineHeight, letters) }
        }
        return picture
    }

    /** The photo, the drawn face or the initials on a tile as in the app, with the sign for calling in the corner. */
    private fun Canvas.drawIcon(portrait: Portrait?, size: Int) {
        if (portrait == null || portrait == Portrait()) return drawIcon(R.drawable.widget_someone, 0, size)
        val side = size.toFloat()
        val corner = side * CORNER
        val photo = portrait.photo?.uri?.let { uri ->
            context.contentResolver.readPhoto(uri, size, size) {
                it.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // The only kind that this canvas can draw.
            }
        }
        val blend = vivid[portrait.color.mod(vivid.size)]
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (photo != null) {
                BitmapShader(photo, CLAMP, CLAMP)
            } else {
                LinearGradient(side * 0.1f, 0f, side * 0.9f, side, blend.bright.toArgb(), blend.deep.toArgb(), CLAMP)
            }
        }
        drawRoundRect(0f, 0f, side, side, corner, corner, fill)
        if (photo == null && portrait.face != null) {
            withClip(Path().apply { addRoundRect(0f, 0f, side, side, corner, corner, Path.Direction.CW) }) {
                drawCircle(side * 0.42f, side * 0.86f, side * 0.5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x29FFFFFF })
                drawBitmap(context.pictures.face(portrait.face, size).asAndroidBitmap(), -side * 0.05f, side * 0.03f, null)
            }
        } else if (photo == null && portrait.initials != null) {
            val letters = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
                textSize = side * 0.38f
            }
            // A little up and to the left, out of the way of the sign.
            drawText(portrait.initials, side * 0.46f, side * 0.45f - (letters.ascent() + letters.descent()) / 2, letters)
        }
        drawIcon(R.drawable.widget_call, size * 38 / 64, size * 61 / 64)
    }

    private fun Canvas.drawIcon(id: Int, from: Int, to: Int) = context.getDrawable(id)!!.run {
        setBounds(from, from, to, to)
        draw(this@drawIcon)
    }

    private companion object {
        const val WHO = "who"
        const val ASKED_AT = "asked_at"
        const val WIDGETS_BEFORE = "widgets_before"

        /** Nobody looks longer than that at the question of the home screen. */
        const val LONGEST_ANSWER_MS = 10 * 60_000L
    }
}

/** A name below an icon, on one or two [lines] in letters of [size]; [largest] is the most that others get. */
class Label(val lines: List<String>, val size: Float, private val largest: Float) {
    /** On a single line the same for all sizes, so that the icons in a row are all as large. */
    val lineHeight = LINE * if (lines.size == 1) largest else size
    private val height = lines.size * lineHeight + 2

    fun iconSize(width: Int, height: Int): Float = minOf(width.toFloat(), height - this.height - 2)

    /** As above a name on one line, so that the icons in a row are level. */
    fun iconTop(icon: Float, height: Int): Float =
        ((height - icon - LINE * largest - 2) / 2).coerceIn(0f, height - icon - this.height)
}

/**
 * Writes [name] below the icon of a widget. The letters may be as large as they can be without making the
 * icon smaller; only for what is too long otherwise the icon has to give way. [widthOf] is as for [fitName].
 */
fun labelFor(name: String, width: Int, height: Int, widthOf: (String) -> Float): Label {
    val largest = (height * 0.15f).coerceIn(15f, 30f)
    // Half of what a name on one line leaves free is above the icon, the other half below that line.
    val belowIcon = (height - width + LINE * largest) / 2 - 1
    val (lines, size) = fitName(name, width - 4f, one = largest, two = minOf(largest, belowIcon / (2 * LINE)), widthOf)
    return Label(lines, size, largest)
}
