package com.easycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.dp

/** Shown until every permission is granted; [onAllow] asks Android for them. */
@Composable
fun PermissionScreen(onAllow: () -> Unit) {
    val glyph = LocalGlyphs.current.call
    Column(
        Modifier
            .fillMaxSize()
            .background(Colors.Background)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp, Alignment.CenterVertically),
    ) {
        Spacer(
            Modifier.size(72.dp).drawBehind {
                drawCircle(Colors.Call)
                drawCentered(glyph)
            }
        )
        BasicText("Cho phép ứng dụng hoạt động", style = Texts.Title)
        BasicText("Điện thoại sẽ hỏi 3 lần. Mỗi lần hãy bấm “Cho phép” để ứng dụng:", style = Texts.Body)
        BasicText("•  Hiện danh bạ\n•  Hiện các cuộc gọi gần đây\n•  Gọi ngay khi bấm nút xanh", style = Texts.Body)
        WideButton("Tiếp tục", onAllow)
    }
}
