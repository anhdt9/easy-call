package com.easycall

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID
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
import android.graphics.Shader.TileMode.CLAMP
import android.graphics.Typeface
import android.net.Uri
import android.text.TextPaint
import android.text.TextUtils
import android.util.Log
import android.widget.RemoteViews
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withTranslation
import com.easycall.data.ContactItem
import com.easycall.data.ContactItem.Person
import com.easycall.data.initialsOf
import com.easycall.data.phoneKey
import com.easycall.ui.avatarColors
import com.easycall.ui.readPhoto
import androidx.compose.ui.graphics.Color as ComposeColor

/** Draws every [FamilyWidget] and remembers whom each of them is for. */
class FamilyPhotos(private val context: Context) {
    private val prefs = context.getSharedPreferences("family", Context.MODE_PRIVATE)
    private val manager: AppWidgetManager? = AppWidgetManager.getInstance(context)
    private val widgets get() = manager?.getAppWidgetIds(ComponentName(context, FamilyWidget::class.java)) ?: IntArray(0)

    /** What each widget shows by now. */
    private val drawn = HashMap<Int, Tile>()

    @Volatile
    private var waiting: Waiting? = null

    private class Waiting(val person: Person, val widgetsBefore: IntArray)

    /** [person] is null when nobody has been picked. */
    private data class Tile(val person: Shown?, val mayReadContacts: Boolean, val width: Int, val height: Int)

    private data class Shown(
        val name: String,
        val number: String,
        val initials: String? = initialsOf(name),
        val colorSeed: Int = name.hashCode(),
        val photoUri: String? = null,
    )

    fun put(person: Person, widget: Int) {
        waiting = null
        prefs.edit().putString(widget.toString(), "${person.number}\n${person.title}").apply()
    }

    /** For the widget that the home screen is about to make. */
    fun putIntoNext(person: Person) {
        waiting = Waiting(person, widgets)
    }

    fun forget(widgets: IntArray) = prefs.edit().apply { for (widget in widgets) remove(widget.toString()) }.apply()

    /** Brings all of them up to date. [contacts] is null while the app may not read them. */
    fun draw(contacts: List<ContactItem>?) {
        for (widget in widgets) {
            try {
                draw(widget, contacts)
            } catch (trouble: Exception) {
                Log.w("EasyCall", "Could not draw a widget", trouble) // No reason for the whole app to end.
            }
        }
    }

    private fun draw(widget: Int, contacts: List<ContactItem>?) {
        val options = manager!!.getAppWidgetOptions(widget)
        val tile = Tile(
            contacts?.let { personOf(widget, it) },
            contacts != null,
            // Upright, a widget has the smallest of its widths and the largest of its heights.
            options.getInt(OPTION_APPWIDGET_MIN_WIDTH).takeIf { it > 0 } ?: 80,
            options.getInt(OPTION_APPWIDGET_MAX_HEIGHT).takeIf { it > 0 } ?: 90,
        )
        if (drawn[widget] == tile) return
        val name = when {
            tile.person != null -> tile.person.name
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

    /** As the contacts have it now, which may be a new name, number or photo. */
    private fun personOf(widget: Int, contacts: List<ContactItem>): Shown? {
        waiting?.let { if (widget !in it.widgetsBefore) put(it.person, widget) }
        val (number, name) = prefs.getString(widget.toString(), null)?.split('\n', limit = 2) ?: return null
        val person = findPerson(contacts, name, number) ?: return Shown(name, number) // No contact any more.
        if (person.title != name || person.number != number) put(person, widget)
        return Shown(person.title, person.number, person.initials, person.colorSeed, person.photoUri)
    }

    /** Like the icon of an app: a round photo with the [name] below, as large as the widget allows. */
    private fun picture(tile: Tile, name: String): Bitmap {
        val dp = context.resources.displayMetrics.density
        val label = labelFor(name, tile.width, tile.height) { bold.measureText(it) }
        val icon = label.iconSize(tile.width, tile.height)
        val picture = Bitmap.createBitmap((tile.width * dp).toInt(), (tile.height * dp).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(picture)

        canvas.translate(0f, label.iconTop(icon, tile.height) * dp)
        canvas.withTranslation((tile.width - icon) / 2 * dp) { drawIcon(tile.person, (icon * dp).toInt()) }

        val letters = Paint(bold).apply {
            flags = Paint.ANTI_ALIAS_FLAG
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

    /** The photo, or the initials as in the app, with the green sign for calling at the edge. */
    private fun Canvas.drawIcon(person: Shown?, size: Int) {
        val center = size / 2f
        val radius = size * 30f / 64
        val photo = person?.photoUri?.let { uri ->
            context.contentResolver.readPhoto(uri, (2 * radius).toInt()) {
                it.allocator = ImageDecoder.ALLOCATOR_SOFTWARE // The only kind that this canvas can draw.
            }
        }
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        if (photo != null) {
            withTranslation(center - radius, center - radius) {
                fill.shader = BitmapShader(photo, CLAMP, CLAMP)
                drawCircle(radius, radius, radius, fill)
            }
        } else if (person?.initials != null) {
            val (from, to) = avatarColors[person.colorSeed.mod(avatarColors.size)]
            fun darker(color: ComposeColor) = lerp(ComposeColor.Black, color, 0.8f).toArgb() // White stands out more.
            fill.shader = LinearGradient(0f, 0f, size.toFloat(), size.toFloat(), darker(from), darker(to), CLAMP)
            drawCircle(center, center, radius, fill)
            val letters = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                textSize = radius * 0.86f
            }
            drawText(person.initials, center, center - (letters.ascent() + letters.descent()) / 2, letters)
        } else {
            return drawIcon(R.drawable.widget_someone, 0, size)
        }
        drawIcon(R.drawable.widget_call, size * 42 / 64, size)
    }

    private fun Canvas.drawIcon(id: Int, from: Int, to: Int) = context.getDrawable(id)!!.run {
        setBounds(from, from, to, to)
        draw(this@drawIcon)
    }

    private companion object {
        val bold = Paint().apply {
            typeface = Typeface.DEFAULT_BOLD
            textSize = 1f
            isLinearText = true // Or widths would be rounded to whole pixels.
        }
    }
}

/** Who had this [name] and [number] when picked. The person counts, so a new number is found by the name. */
fun findPerson(contacts: List<ContactItem>, name: String, number: String): Person? {
    val people = contacts.filterIsInstance<Person>()
    val key = phoneKey(number)
    return people.find { it.title == name && phoneKey(it.number) == key }
        ?: people.find { it.title == name }
        ?: people.find { phoneKey(it.number) == key }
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

/** The height of a line, for letters of size 1. */
private const val LINE = 1.18f
private const val SMALLEST_LABEL = 12f

/**
 * Writes [name] below the icon of a widget: on one line, or on two if the letters can be larger then without
 * making the icon smaller. Only for what is too long otherwise the icon has to give way. [widthOf] tells how
 * wide a text is in letters of size 1.
 */
fun labelFor(name: String, width: Int, height: Int, widthOf: (String) -> Float): Label {
    val largest = (height * 0.15f).coerceIn(15f, 30f)
    val textWidth = width - 4
    fun label(lines: List<String>, room: Float): Label {
        val size = minOf(room, largest, textWidth / lines.maxOf(widthOf))
        return Label(lines, size.coerceAtLeast(SMALLEST_LABEL), largest)
    }
    val oneLine = label(listOf(name), room = largest)
    val words = name.split(' ')
    val halves = (1 until words.size).map { listOf(words.take(it), words.drop(it)).map { half -> half.joinToString(" ") } }
    val shortest = halves.minOfOrNull { half -> half.maxOf(widthOf) } ?: return oneLine
    val longest = textWidth / SMALLEST_LABEL
    val best = if (shortest <= longest) {
        // Rather "Con gái / Lan" than "Con / gái Lan", which is hardly any shorter.
        halves.last { half -> half.maxOf(widthOf) <= minOf(shortest * 1.1f, longest) }
    } else {
        halves.lastOrNull { (start, _) -> widthOf(start) <= longest } ?: halves[0] // The end will be missing.
    }
    // Half of what a name on one line leaves free is above the icon, the other half below that line.
    val belowIcon = (height - width + LINE * largest) / 2 - 1
    val twoLines = label(best, room = belowIcon / (2 * LINE))
    return if (widthOf(name) <= longest && oneLine.size >= twoLines.size) oneLine else twoLines
}
