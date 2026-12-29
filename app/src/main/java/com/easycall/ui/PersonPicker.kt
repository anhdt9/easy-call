package com.easycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.easycall.Part
import com.easycall.data.ContactItem
import com.easycall.value

/** Everybody in the contacts, the favorites first. A touch anywhere on a row picks that person. */
@Composable
fun PersonPicker(
    contacts: Part<List<ContactItem>>,
    onAllow: () -> Unit,
    onPick: (ContactItem.Person) -> Unit,
    onClose: () -> Unit,
) {
    val items = contacts.value.orEmpty()
    Column(Modifier.fillMaxSize().background(Colors.Background).systemBarsPadding()) {
        PageHeader("Chọn người thân", onClose)
        val list = rememberLazyListState()
        LazyColumn(Modifier.fadeEdges({ list.above }, { list.below }), list, PaddingValues(bottom = 28.dp)) {
            if (items.isEmpty()) item { NoContacts(contacts, onAllow) }
            itemsIndexed(items, key = { _, item -> item.key }, contentType = { _, item -> item is ContactItem.Heading }) { i, item ->
                when (item) {
                    is ContactItem.Heading -> GroupHeading(item.text, belowTitle = i == 0)
                    is ContactItem.Person -> {
                        val touches = remember { MutableInteractionSource() }
                        val pressed by touches.collectIsPressedAsState()
                        PersonRow(
                            item,
                            Modifier
                                .row()
                                .inCard(items, i, if (pressed) Colors.Inset else Colors.Card)
                                .clickable(touches, indication = null, role = Role.Button) { onPick(item) },
                        )
                    }
                }
            }
        }
    }
}
