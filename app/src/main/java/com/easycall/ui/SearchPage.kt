package com.easycall.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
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
import com.easycall.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Those whom [typed] fits. The page shows them until the next ones have been found. */
private class Found(val typed: String, val people: List<Person>)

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
    val items = contacts.value.orEmpty()
    val search = remember(items) { PeopleSearch(items) }
    var found by remember { mutableStateOf(Found("", emptyList())) }

    LaunchedEffect(Unit) { field.requestFocus() }
    LaunchedEffect(search) {
        withContext(Dispatchers.Default) { search.prepare() }
        // Whatever is typed while a search is running is looked for right after it.
        snapshotFlow { input.text.toString() }.collect { typed ->
            found = withContext(Dispatchers.Default) { Found(typed, search.find(typed)) }
        }
    }
    LaunchedEffect(found.typed) { list.scrollToItem(0) }
    // Whoever looks through the list needs its room more than the keyboard.
    LaunchedEffect(list.isScrollInProgress) { if (list.isScrollInProgress) focus.clearFocus() }

    Column(Modifier.padding(start = Sizes.Edge, end = Sizes.Edge, bottom = 12.dp)) {
        Field(
            input, "Tìm trong danh bạ", "Gõ tên hoặc số",
            Modifier.focusRequester(field),
            keyboard = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            icon = glyphs.search,
            onKeyboardAction = { focus.clearFocus() },
        ) { if (input.text.isNotEmpty()) IconButton("Xoá chữ đã gõ", glyphs.remove) { input.clearText(); field.requestFocus() } }
    }
    @Composable
    fun PersonRow(person: Person, among: List<ContactItem>, i: Int) = PersonRow(person, Modifier.row().inCard(among, i)) {
        IconButton("Sửa ${person.title}", glyphs.pencil) { onEdit(person) }
        CallButton("Gọi ${person.title}") { onCall(person) }
    }
    LazyColumn(Modifier.fillMaxSize().fadeEdges({ list.above }, { list.below }), list, PaddingValues(bottom = 28.dp)) {
        when {
            items.isEmpty() -> item { NoContacts(contacts, onAllow) }
            found.typed.isBlank() -> itemsIndexed(items, key = { _, item -> item.key }, contentType = { _, item -> item is ContactItem.Heading }) { i, item ->
                when (item) {
                    is ContactItem.Heading -> GroupHeading(item.text, belowTitle = i == 0)
                    is Person -> PersonRow(item, items, i)
                }
            }
            found.people.isEmpty() -> item { Notice("Không tìm thấy ai", "Thêm vào danh bạ") { onAdd(input.text.toString()) } }
            else -> itemsIndexed(found.people, key = { _, person -> person.id }) { i, person -> PersonRow(person, found.people, i) }
        }
    }
}
