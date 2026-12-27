package com.easycall.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.easycall.Part
import com.easycall.data.ContactItem
import com.easycall.data.LetterIndex
import com.easycall.value

/**
 * Those called [often], then the favorites, then everybody else by letter. Only the rows on screen exist. The
 * list begins behind the calls, [behind] pixels above its first title. A title stays in sight at the top for as
 * long as something below it does. Once that is the title of the contacts, the [LetterBar] comes. A number only
 * stands below a name that somebody else has, too.
 */
@Composable
fun ContactsCard(
    often: List<ContactItem.Person>,
    contacts: Part<List<ContactItem>>,
    list: LazyListState,
    behind: () -> Int,
    modifier: Modifier,
    onAllow: () -> Unit,
    onSearch: () -> Unit,
    onAdd: () -> Unit,
    onCall: (ContactItem.Person) -> Unit,
) {
    val items = contacts.value.orEmpty()
    val index = remember(items) { LetterIndex(items) }
    val namesakes = remember(items) { namesakesIn(items) }
    val titleAt = if (often.isEmpty()) 1 else 2
    var titleHeight by remember { mutableIntStateOf(0) }
    val isAmongContacts by remember(list, titleAt) { derivedStateOf { list.firstVisibleItemIndex >= titleAt } }
    val hasBar = index.isUseful && isAmongContacts
    val room = if (index.isUseful) LetterBarWidth else Sizes.Margin
    val free = with(LocalDensity.current) { (room - Sizes.Margin).toPx() }
    val barShown = animateFloatAsState(if (hasBar) 1f else 0f, tween(200))
    val wider = remember(free) { { free * (1 - barShown.value) } }
    Box(modifier) {
        LazyColumn(
            Modifier
                .fillMaxSize()
                .fadeEdges(below = { list.below }),
            state = list,
            contentPadding = PaddingValues(bottom = 80.dp), // The last one can be scrolled clear of the keypad button.
        ) {
            // Never without any height, or the list would not count it as its start.
            item(key = "behind") { Layout { _, _ -> layout(0, maxOf(1, behind())) {} } }
            if (often.isNotEmpty()) item(key = "often") { OftenCard(often, onCall) }
            stickyHeader(key = "title") {
                val glyphs = LocalGlyphs.current
                Title(Modifier.onSizeChanged { titleHeight = it.height }) {
                    HeaderButton("Tìm và sửa trong danh bạ", glyphs.search, Color.White, onClick = onSearch)
                    HeaderButton("Thêm người mới", glyphs.addPerson, Color.White, onClick = onAdd)
                }
            }
            if (items.isEmpty()) item(key = "empty") { NoContacts(contacts, onAllow) }
            items(items, key = { it.key }, contentType = { it is ContactItem.Heading }) { item ->
                when (item) {
                    is ContactItem.Heading -> GroupHeading(item.text, belowTitle = item == items[0])
                    is ContactItem.Person -> PersonRow(item, Modifier.row(end = room), withNumber = item.title.lowercase() in namesakes) {
                        Box(Modifier.graphicsLayer { translationX = wider() }) { CallButton("Gọi ${item.title}") { onCall(item) } }
                    }
                }
            }
        }
        // While it fades out there may be nobody left, but it needs its letters until it is gone.
        val shownIndex = lastOf(index.takeIf { it.isUseful })
        AnimatedVisibility(hasBar && shownIndex != null, Modifier.align(Alignment.TopEnd), enter = fadeIn(), exit = fadeOut()) {
            if (shownIndex == null) return@AnimatedVisibility
            val top = with(LocalDensity.current) { titleHeight.toDp() }
            LetterBar(shownIndex, list, first = titleAt + 1, covered = titleHeight, Modifier.padding(top = top, bottom = 10.dp))
        }
    }
}

/** Says why there is nobody. */
@Composable
fun NoContacts(contacts: Part<List<ContactItem>>, onAllow: () -> Unit) = when (contacts) {
    Part.Loading -> Notice("Đang mở…")
    Part.NotAllowed -> Notice("Easy Call chưa được xem danh bạ.", "Cho phép", onAllow)
    Part.Failed -> Notice("Chưa đọc được danh bạ. Đang thử lại…")
    is Part.Ready -> Notice("Danh bạ chưa có ai")
}

/** Stays in sight above the contacts, in the same blue as the title of those called most. */
@Composable
private fun Title(modifier: Modifier, buttons: @Composable () -> Unit) {
    Row(
        modifier
            .fillMaxWidth()
            .background(Colors.Background)
            .pointerInput(Unit) {} // Keeps taps from reaching the rows that have gone underneath,
            .semantics(mergeDescendants = true) { heading() } // and those from being read out.
            .padding(horizontal = Sizes.Margin, vertical = 8.dp)
            .background(Colors.Accent, RoundedCornerShape(Sizes.Corner))
            .padding(start = Sizes.Edge - Sizes.Margin, end = HeaderEnd - Sizes.Margin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText("Danh bạ", Modifier.weight(1f), style = Texts.Section.copy(color = Color.White))
        buttons()
    }
}

/** The names that more than one of them has. */
private fun namesakesIn(items: List<ContactItem>): Set<String> =
    items.filterIsInstance<ContactItem.Person>().groupingBy { it.title.lowercase() }.eachCount().filterValues { it > 1 }.keys

@Composable
fun PersonRow(person: ContactItem.Person, modifier: Modifier, withNumber: Boolean = true, buttons: @Composable () -> Unit = {}) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Avatar(person.portrait, Modifier.padding(start = Sizes.Edge - Sizes.Margin, end = Sizes.AvatarGap))
        Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
            BasicText(person.title, style = Texts.Name, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (withNumber && person.subtitle != null) BasicText(person.subtitle, style = Texts.Detail)
        }
        buttons()
    }
}
