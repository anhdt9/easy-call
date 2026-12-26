package com.easycall.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.easycall.data.Face

/** Shown once, before Android asks its questions: what they are for. [onAllow] lets it begin. */
@Composable
fun PermissionScreen(onAllow: () -> Unit) {
    val glyphs = LocalGlyphs.current
    val questions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 4 else 3 // The last one is about notifications.
    Column(
        Modifier.fillMaxSize().background(Colors.Background).safeDrawingPadding().padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        // Where there is little room these scroll. The button is always in sight.
        val scroll = rememberScrollState()
        Column(
            Modifier
                .weight(1f, fill = false)
                .fadeEdges({ scroll.value }, { scroll.maxValue - scroll.value })
                .verticalScroll(scroll)
                .padding(vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Family()
            BasicText("Gọi người thân\nchỉ một chạm", style = Texts.Title)
            Column(
                Modifier.fillMaxWidth().background(Colors.Card, RoundedCornerShape(Sizes.CardCorner)).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Reason(glyphs.people, "Hiện danh bạ")
                Reason(glyphs.clock, "Hiện các cuộc gọi gần đây")
                Reason(glyphs.call, "Gọi ngay khi bấm nút xanh")
                Reason(glyphs.bell, "Báo khi có cuộc gọi nhỡ")
            }
            BasicText("Điện thoại sẽ hỏi $questions lần. Mỗi lần hãy bấm “Cho phép”.", style = Texts.Body)
        }
        WideButton("Tiếp tục", onClick = onAllow)
        Spacer(Modifier.height(18.dp))
    }
}

/** Three of the drawn figures, side by side on a card in color. */
@Composable
private fun Family() {
    val pictures = LocalPictures.current
    val density = LocalDensity.current
    val figures = remember(density) {
        with(density) {
            listOf(
                pictures.face(Face.Grandfather, 118.dp.roundToPx()) to (-92).dp.toPx(),
                pictures.face(Face.Grandmother, 118.dp.roundToPx()) to 92.dp.toPx(),
                pictures.face(Face.Daughter, 142.dp.roundToPx()) to 0f, // In front of the other two.
            )
        }
    }
    Spacer(
        Modifier
            .fillMaxWidth()
            .height(164.dp)
            .clip(RoundedCornerShape(Sizes.CardCorner))
            .blend(Colors.Newest, corner = Sizes.CardCorner)
            .drawBehind {
                drawCircle(Color.White.copy(alpha = 0.16f), 110.dp.toPx(), Offset(size.width / 2, size.height - 10.dp.toPx()))
                for ((figure, aside) in figures) {
                    drawImage(figure, Offset(center.x + aside - figure.width / 2, size.height - figure.height))
                }
            }
    )
}

@Composable
private fun Reason(icon: ImageBitmap, text: String) =
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        IconTile(icon)
        BasicText(text, style = Texts.Name)
    }
