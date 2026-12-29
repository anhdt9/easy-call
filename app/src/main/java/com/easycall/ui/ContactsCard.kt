package com.easycall.ui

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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.easycall.Part
import com.easycall.data.ContactItem
import com.easycall.data.LetterIndex
import com.easycall.value

/**
 * Those called [often], then the favorites, then everybody else by letter. Only the rows on screen exist. The
 * list begins behind the calls, [behind] pixels above its first title. A title stays in sight at the top for as
 * long as something below it does. The [LetterBar] hangs from the title of the contacts and goes where that goes,
 * so that nothing in the rows ever has to make way for it. A number only stands below a name that somebody else
 * has, too.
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
    val titleAt = if (often.isEmpty()) 1 else 2
    var titleHeight by remember { mutableIntStateOf(0) }
    var height by remember { mutableIntStateOf(0) }
    val room = if (index.isUseful) LetterBarWidth + 6.dp else Sizes.Margin
    Box(modifier.onSizeChanged { height = it.height }) {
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
                Box {
                    Title(Modifier.onSizeChanged { titleHeight = it.height }) {
                        HeaderButton("Tìm và sửa trong danh bạ", glyphs.search, Color.White, onClick = onSearch)
                        HeaderButton("Thêm người mới", glyphs.addPerson, Color.White, onClick = onAdd)
                    }
                    if (index.isUseful) {
                        val below = Modifier.align(Alignment.TopEnd).hanging(titleHeight, maxOf(0, height - titleHeight))
                        LetterBar(index, list, title = titleAt, covered = titleHeight, below.padding(bottom = 10.dp))
                    }
                }
            }
            if (items.isEmpty()) item(key = "empty") { NoContacts(contacts, onAllow) }
            itemsIndexed(items, key = { _, item -> item.key }, contentType = { _, item -> item is ContactItem.Heading }) { i, item ->
                when (item) {
                    is ContactItem.Heading -> GroupHeading(item.text, belowTitle = i == 0)
                    is ContactItem.Person -> PersonRow(item, Modifier.row(end = room).inCard(items, i), withNumber = item.sharesName) {
                        CallButton("Gọi ${item.title}") { onCall(item) }
                    }
                }
            }
        }
    }
}

/** So [far] below the top of what it is in, and so [high], without that getting any higher. */
private fun Modifier.hanging(far: Int, high: Int) = layout { content, limits ->
    val placeable = content.measure(Constraints(maxWidth = limits.maxWidth, minHeight = high, maxHeight = high))
    layout(placeable.width, 0) { placeable.place(0, far) }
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

/** For the person at [i], in the card of everybody below the same heading. */
fun Modifier.inCard(items: List<ContactItem>, i: Int, ground: Color = Colors.Card) =
    inCard(first = items.getOrNull(i - 1) !is ContactItem.Person, last = items.getOrNull(i + 1) !is ContactItem.Person, ground)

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
