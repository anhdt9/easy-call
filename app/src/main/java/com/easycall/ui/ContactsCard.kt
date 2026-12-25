package com.easycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.easycall.data.ContactItem

/**
 * Second card: those called [often], then the favorites, then everybody else by letter. Only the rows on
 * screen exist. The list begins behind the calls, [behind] pixels above its first title. A title stays in
 * sight at the top for as long as something below it does.
 */
@Composable
fun ContactsCard(
    often: List<ContactItem.Person>,
    items: List<ContactItem>,
    list: LazyListState,
    behind: () -> Int,
    modifier: Modifier,
    onCall: (ContactItem.Person) -> Unit,
) {
    LazyColumn(
        modifier
            .fillMaxSize()
            .fadeEdges(bottom = { if (list.canScrollForward) 1f else 0f }),
        state = list,
        contentPadding = PaddingValues(bottom = 96.dp), // The last one can be scrolled clear of the keypad button.
    ) {
        // Never without any height, or the list would not count it as its start.
        item(key = "behind") { Layout { _, _ -> layout(0, maxOf(1, behind())) {} } }
        if (often.isNotEmpty()) {
            stickyHeader(key = "often title") { Title("Hay gọi") }
            item(key = "often") { OftenCard(often, onCall) }
        }
        stickyHeader(key = "title") { Title("Danh bạ", detail = "${items.count { it is ContactItem.Person }} số") }
        if (items.isEmpty()) item { EmptyNote("Danh bạ chưa có ai") }
        items(items, key = { it.key }, contentType = { it is ContactItem.Heading }) { item ->
            when (item) {
                is ContactItem.Heading -> GroupHeading(item)
                is ContactItem.Person -> PersonRow(item, Modifier.groupRow(item.place, lineStart = 76.dp)) {
                    CallButton("Gọi ${item.title}") { onCall(item) }
                }
            }
        }
    }
}

@Composable
private fun Title(text: String, detail: String? = null) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Colors.Background)
            .pointerInput(Unit) {} // Keeps taps from reaching the rows that have gone underneath,
            .semantics(mergeDescendants = true) { heading() } // and those from being read out.
            .padding(start = 26.dp, end = 26.dp, top = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(text, Modifier.weight(1f), style = Texts.Title)
        if (detail != null) BasicText(detail, style = Texts.Detail)
    }
}

@Composable
fun GroupHeading(heading: ContactItem.Heading) =
    GroupHeading(heading.text, icon = if (heading.isFavorites) LocalGlyphs.current.star else null)

@Composable
fun PersonRow(person: ContactItem.Person, modifier: Modifier, button: @Composable () -> Unit = {}) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Avatar(person, LocalGlyphs.current.face, Modifier.padding(horizontal = 14.dp))
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            BasicText(person.title, style = Texts.Name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (person.subtitle != null) BasicText(person.subtitle, style = Texts.Detail)
        }
        button()
    }
}

/** The photo of [person], or else the initials. */
@Composable
fun Avatar(person: ContactItem.Person, face: Face, modifier: Modifier) {
    val photo = photoOf(person.photoUri, face.size)
    val color = avatarBrushes[person.colorSeed.mod(avatarBrushes.size)]
    val circle = modifier
        .size(face.size)
        .clearAndSetSemantics {}
        .drawWithContent {
            val picture = photo?.value
            if (picture != null) {
                drawCentered(picture)
            } else {
                drawCircle(color)
                if (person.initials == null) drawCentered(face.nameless)
                drawContent()
            }
        }
    if (person.initials == null) {
        Spacer(circle)
    } else {
        BasicText(person.initials, circle.wrapContentSize(), style = face.initials, maxLines = 1)
    }
}

@Composable
private fun photoOf(uri: String?, size: Dp): State<ImageBitmap?>? {
    if (uri == null) return null
    val photos = LocalPhotos.current
    val pixels = with(LocalDensity.current) { size.roundToPx() }
    return produceState(photos.cached(uri, pixels), uri, pixels) { if (value == null) value = photos.load(uri, pixels) }
}

private val avatarBrushes = avatarColors.map { (from, to) -> Brush.linearGradient(listOf(from, to)) }
