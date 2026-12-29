package com.easycall.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import com.easycall.data.without

/**
 * Every call the phone remembers, but for those just [removed]. Removing takes a touch on the bin above first: only
 * then the green signs turn into bins as well, and rows can be chosen to go together.
 */
@Composable
fun HistoryPage(
    visible: Boolean,
    data: HomeData,
    removed: Set<Long>,
    onCall: (RecentCall) -> Unit,
    onSave: (RecentCall) -> Unit,
    onRemove: (RecentCall) -> Unit,
    onRemoveAll: (Set<Long>) -> Unit,
    onAllow: () -> Unit,
    onClose: () -> Unit,
) {
    var removing by remember(visible) { mutableStateOf(false) }
    val glyphs = LocalGlyphs.current
    PageFrame(
        visible, if (removing) "Xoá cuộc gọi" else "Tất cả cuộc gọi",
        onClose = { if (removing) removing = false else onClose() },
        end = {
            if (removing) HeaderButton("Xong", glyphs.check) { removing = false }
            else HeaderButton("Xoá cuộc gọi", glyphs.trash) { removing = true }
        },
    ) {
        var onlyMissed by remember { mutableStateOf(false) }
        val history by remember(data) { data.history() }.collectAsState(Part.Loading)
        val list = rememberLazyListState()
        LaunchedEffect(onlyMissed) { list.scrollToItem(0) }
        Choices(Modifier.padding(start = Sizes.Edge, end = Sizes.Edge, top = 4.dp, bottom = 10.dp)) {
            Choice("Tất cả", !onlyMissed) { onlyMissed = false }
            Choice("Gọi nhỡ", onlyMissed) { onlyMissed = true }
        }
        val calls = history
        if (calls is Part.Ready) {
            val days = remember(calls, onlyMissed, removed) { (if (onlyMissed) calls.value.missed else calls.value.all).without(removed) }
            var marked by remember(onlyMissed, removing) { mutableStateOf(emptySet<Long>()) }
            val shown = remember(days) { days.flatMapTo(HashSet()) { day -> day.calls.map { it.id } } }
            val chosen = marked intersect shown
            LazyColumn(Modifier.weight(1f).fillMaxWidth().fadeEdges({ list.above }, { list.below }), list, PaddingValues(top = 4.dp, bottom = 28.dp)) {
                if (days.isEmpty()) item { Notice(if (onlyMissed) "Không có cuộc gọi nhỡ nào" else "Chưa có cuộc gọi nào") }
                for (day in days) {
                    item(key = day.label, contentType = "day") { Box(Modifier.animateItem()) { GroupHeading(day.label, belowTitle = day == days.first()) } }
                    items(day.calls, key = { it.id }, contentType = { "call" }) { call ->
                        CallRow(
                            call, call.detail, call.brief, onCall = { onCall(call) }, onSave = { onSave(call) },
                            isFirst = call == day.calls.first(), isLast = call == day.calls.last(), modifier = Modifier.animateItem(),
                            saving = if (call.isStranger && !removing) Saving.Possible else call.saving?.takeIf { it == Saving.Done },
                            removal = if (!removing) null else {
                                Removal(call.id in chosen, { if (it) marked += call.id else marked -= call.id }) { onRemove(call) }
                            },
                        )
                    }
                }
            }
            if (removing && shown.isNotEmpty()) RemovalBar(chosen.size, shown.size, { marked = if (it) shown else emptySet() }) { onRemoveAll(chosen) }
        } else {
            CallsMissing(calls, onAllow)
        }
    }
}

/** Below the calls: marks all of them or none, and removes those that are marked. */
@Composable
private fun RemovalBar(chosen: Int, all: Int, onChooseAll: (Boolean) -> Unit, onRemove: () -> Unit) = Row(
    Modifier.padding(horizontal = Sizes.Edge, vertical = 10.dp),
    Arrangement.spacedBy(8.dp),
) {
    Box(Modifier.weight(1f)) {
        PlainButton(if (chosen < all) "Chọn tất cả" else "Bỏ chọn") { onChooseAll(chosen < all) }
    }
    if (chosen > 0) Box(Modifier.weight(1f)) { WideButton("Xoá $chosen cuộc", Colors.Remove, onRemove) }
}
