package com.easycall.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.easycall.Part
import com.easycall.data.ContactItem
import com.easycall.data.ContactItem.Person
import com.easycall.data.PeopleSearch
import com.easycall.data.Place
import com.easycall.data.placeOf
import com.easycall.value

/** Everybody in the contacts, and as soon as something is typed only those whom it fits. Here they can be changed too. */
@Composable
fun SearchPage(
    visible: Boolean,
    contacts: Part<List<ContactItem>>,
    onCall: (Person) -> Unit,
    onEdit: (Person) -> Unit,
    onAdd: (typed: String) -> Unit,
    onAllow: () -> Unit,
    onClose: () -> Unit,
) = PageFrame(visible, "Tìm và sửa", onClose) {
    val glyphs = LocalGlyphs.current
    val focus = LocalFocusManager.current
    val field = remember { FocusRequester() }
    val list = rememberLazyListState()
    val input = rememberTextFieldState()
    val typed = input.text.toString()
    val items = contacts.value.orEmpty()
    val search = remember(items) { PeopleSearch(items.filterIsInstance<Person>()) }
    val found = remember(search, typed) { search.find(typed) }

    LaunchedEffect(Unit) { field.requestFocus() }
    LaunchedEffect(typed) { list.scrollToItem(0) }
    // Whoever looks through the list needs its room more than the keyboard.
    LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) focus.clearFocus() }

    Column(Modifier.padding(start = Sizes.Margin, end = Sizes.Margin, bottom = 12.dp)) {
        Field(
            input, "Tìm trong danh bạ", "Gõ tên hoặc số",
            Modifier.focusRequester(field),
            keyboard = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            icon = glyphs.search,
            onKeyboardAction = { focus.clearFocus() },
        ) { if (typed.isNotEmpty()) IconButton("Xoá chữ đã gõ", glyphs.remove) { input.clearText(); field.requestFocus() } }
    }
    @Composable
    fun PersonRow(person: Person, place: Place) = PersonRow(person, Modifier.groupRow(place, Sizes.NameStart)) {
        IconButton("Sửa ${person.title}", glyphs.pencil) { onEdit(person) }
        CallButton("Gọi ${person.title}") { onCall(person) }
    }
    LazyColumn(Modifier.fillMaxSize().fadeEdges({ list.above }, { list.below }), list, PaddingValues(bottom = 28.dp)) {
        when {
            items.isEmpty() -> item { NoContacts(contacts, onAllow) }
            typed.isBlank() -> items(items, key = { it.key }, contentType = { it is ContactItem.Heading }) { item ->
                when (item) {
                    is ContactItem.Heading -> GroupHeading(item, belowTitle = item == items[0])
                    is Person -> PersonRow(item, item.place)
                }
            }
            found.isEmpty() -> item { Notice("Không tìm thấy ai", "Thêm vào danh bạ") { onAdd(typed) } }
            else -> itemsIndexed(found, key = { _, it -> it.id }) { i, person -> PersonRow(person, placeOf(i, found.size)) }
        }
    }
}
