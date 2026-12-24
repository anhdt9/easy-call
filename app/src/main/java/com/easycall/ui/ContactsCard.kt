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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.easycall.data.ContactItem

/**
 * Second card: favorites, then everybody else by letter. Only the rows on screen exist. The list begins
 * behind the calls, [behind] pixels above its title, which stays in sight when it gets to the top.
 */
@Composable
fun ContactsCard(
    items: List<ContactItem>,
    list: LazyListState,
    behind: () -> Int,
    modifier: Modifier,
    onCall: (ContactItem.Person) -> Unit,
) {
    val star = LocalGlyphs.current.star
    LazyColumn(
        modifier
            .fillMaxSize()
            .fadeEdges(bottom = { if (list.canScrollForward) 1f else 0f }),
        state = list,
        contentPadding = PaddingValues(bottom = 96.dp), // The last one can be scrolled clear of the keypad button.
    ) {
        // Never without any height, or the list would not count it as its start.
        item(key = "behind") { Layout { _, _ -> layout(0, maxOf(1, behind())) {} } }
        stickyHeader(key = "title") { Title(count = items.count { it is ContactItem.Person }) }
        if (items.isEmpty()) item { EmptyNote("Danh bạ chưa có ai") }
        items(items, key = { it.key }, contentType = { it is ContactItem.Heading }) { item ->
            when (item) {
                is ContactItem.Heading -> GroupHeading(item.text, icon = if (item.isFavorites) star else null)
                is ContactItem.Person -> PersonRow(item, onCall)
            }
        }
    }
}

@Composable
private fun Title(count: Int) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Colors.Background)
            .pointerInput(Unit) {} // Keeps taps from reaching the rows that have gone underneath,
            .semantics(mergeDescendants = true) { heading() } // and those from being read out.
            .padding(start = 26.dp, end = 26.dp, top = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText("Danh bạ", Modifier.weight(1f), style = Texts.Title)
        BasicText("$count số", style = Texts.Detail)
    }
}

@Composable
private fun PersonRow(person: ContactItem.Person, onCall: (ContactItem.Person) -> Unit) {
    Row(Modifier.groupRow(person.place, lineStart = 76.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(person)
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            BasicText(person.title, style = Texts.Name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (person.subtitle != null) BasicText(person.subtitle, style = Texts.Detail)
        }
        CallButton("Gọi ${person.title}") { onCall(person) }
    }
}

@Composable
private fun Avatar(person: ContactItem.Person) {
    val glyphs = LocalGlyphs.current
    val photo = photoOf(person.photoUri)
    val color = avatarColors[person.colorSeed.mod(avatarColors.size)]
    val circle = Modifier
        .padding(horizontal = 14.dp)
        .size(Glyphs.AvatarSize)
        .clearAndSetSemantics {}
        .drawWithContent {
            val picture = photo?.value
            if (picture != null) {
                drawCentered(picture)
            } else {
                drawCircle(color)
                if (person.initials == null) drawCentered(glyphs.person)
                drawContent()
            }
        }
    if (person.initials == null) {
        Spacer(circle)
    } else {
        BasicText(person.initials, circle.wrapContentSize(), style = glyphs.initials, maxLines = 1)
    }
}

@Composable
private fun photoOf(uri: String?): State<ImageBitmap?>? {
    if (uri == null) return null
    val photos = LocalPhotos.current
    return produceState(photos.cached(uri), uri) { if (value == null) value = photos.load(uri) }
}

/** Samsung's pastel pairs, a little deeper so that white initials stand out. */
private val avatarColors: List<Brush> = listOf(
    0xFF8CC46F to 0xFF78B06C,
    0xFF6DBBE8 to 0xFF5AA7DC,
    0xFFE08C7A to 0xFFD9806F,
    0xFF8099E2 to 0xFF6F8ADB,
    0xFFD8829B to 0xFFB968B4,
    0xFFE084AB to 0xFFD2749E,
    0xFFE0A95C to 0xFFD2963F,
).map { (from, to) -> Brush.linearGradient(listOf(Color(from), Color(to))) }
