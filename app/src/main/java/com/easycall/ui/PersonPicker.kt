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
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.easycall.data.ContactItem

/** Everybody in the contacts, the favorites first. A touch anywhere on a row picks that person. */
@Composable
fun PersonPicker(contacts: List<ContactItem>, onPick: (ContactItem.Person) -> Unit, onClose: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Colors.Background).systemBarsPadding()) {
        PageHeader("Chọn người thân", onClose)
        LazyColumn(contentPadding = PaddingValues(bottom = 28.dp)) {
            if (contacts.isEmpty()) item { EmptyNote("Danh bạ chưa có ai") }
            items(contacts, key = { it.key }, contentType = { it is ContactItem.Heading }) { item ->
                when (item) {
                    is ContactItem.Heading -> GroupHeading(item)
                    is ContactItem.Person -> {
                        val touches = remember { MutableInteractionSource() }
                        val pressed by touches.collectIsPressedAsState()
                        PersonRow(
                            item,
                            Modifier
                                .groupRow(item.place, lineStart = 76.dp, if (pressed) Colors.Line else Colors.Card)
                                .clickable(touches, indication = null, role = Role.Button) { onPick(item) },
                        )
                    }
                }
            }
        }
    }
}
