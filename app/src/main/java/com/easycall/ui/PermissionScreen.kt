package com.easycall.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.easycall.data.Face

/** Shown once, before Android asks its questions: what they are for. [onAllow] lets it begin. */
@Composable
fun PermissionScreen(onAllow: () -> Unit) {
    val questions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) 4 else 3 // The last one is about notifications.
    Column(
        Modifier.fillMaxSize().background(Colors.Background).safeDrawingPadding().padding(horizontal = Sizes.Edge),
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
            BasicText(
                "Để hiện danh bạ, cuộc gọi gần đây và gọi được ngay, điện thoại sẽ hỏi $questions lần. Mỗi lần hãy bấm “Cho phép”.",
                style = Texts.Body,
            )
        }
        WideButton("Tiếp tục", onClick = onAllow)
        Spacer(Modifier.height(18.dp))
    }
}

/** Three of the drawn figures, side by side. */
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
            .drawBehind {
                for ((figure, aside) in figures) {
                    drawImage(figure, Offset(center.x + aside - figure.width / 2, size.height - figure.height))
                }
            }
    )
}
