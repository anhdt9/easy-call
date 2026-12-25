package com.easycall.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.easycall.HomeData
import com.easycall.Part
import com.easycall.data.RecentCall
import com.easycall.data.Saving
import com.easycall.data.placeOf

/**
 * Every call the phone remembers. Removing one takes a touch on the bin above first: only then the green buttons
 * turn into bins as well.
 */
@Composable
fun HistoryPage(
    visible: Boolean,
    data: HomeData,
    onCall: (RecentCall) -> Unit,
    onSave: (RecentCall) -> Unit,
    onRemove: (RecentCall) -> Unit,
    onAllow: () -> Unit,
    onClose: () -> Unit,
) {
    var removing by remember(visible) { mutableStateOf(false) }
    val glyphs = LocalGlyphs.current
    PageFrame(
        visible, if (removing) "Xoá cuộc gọi" else "Tất cả cuộc gọi",
        onClose = { if (removing) removing = false else onClose() },
        end = {
            if (removing) RoundButton("Xong", glyphs.check) { removing = false }
            else RoundButton("Xoá cuộc gọi", glyphs.trash) { removing = true }
        },
    ) {
        var onlyMissed by remember { mutableStateOf(false) }
        val history by remember(data) { data.history() }.collectAsState(Part.Loading)
        val list = rememberLazyListState()
        LaunchedEffect(onlyMissed) { list.scrollToItem(0) }
        Column(Modifier.padding(bottom = 6.dp)) {
            Choices {
                Choice("Tất cả", null, !onlyMissed) { onlyMissed = false }
                Choice("Gọi nhỡ", null, onlyMissed) { onlyMissed = true }
            }
        }
        val calls = history
        if (calls is Part.Ready) {
            val days = if (onlyMissed) calls.value.missed else calls.value.all
            LazyColumn(Modifier.fillMaxSize().fadeEdges({ list.above }, { list.below }), list, PaddingValues(top = 4.dp, bottom = 28.dp)) {
                if (days.isEmpty()) item { Notice(if (onlyMissed) "Không có cuộc gọi nhỡ nào" else "Chưa có cuộc gọi nào") }
                for (day in days) {
                    item(key = day.label, contentType = "day") { GroupHeading(day.label) }
                    itemsIndexed(day.calls, key = { _, it -> it.id }, contentType = { _, _ -> "call" }) { i, call ->
                        CallRow(
                            call, placeOf(i, day.calls.size), onCall = { onCall(call) }, onSave = { onSave(call) },
                            saving = if (call.isStranger && !removing) Saving.Possible else call.saving?.takeIf { it == Saving.Done },
                            onRemove = if (removing) ({ onRemove(call) }) else null,
                        )
                    }
                }
            }
        } else {
            CallsMissing(calls, onAllow)
        }
    }
}
