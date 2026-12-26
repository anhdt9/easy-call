package com.easycall.ui

import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.easycall.data.Letters
import com.easycall.data.Settings
import com.easycall.data.Theme

/** What can be set, short enough for one screen. All about blocking is on a page of its own. */
@Composable
fun SettingsPage(visible: Boolean, settings: Settings, blocker: Blocker, actions: HomeActions, onClose: () -> Unit) {
    var blockingOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(visible) { if (!visible) blockingOpen = false }
    Page(visible, "Cài đặt", onClose) {
        RecentCallsSettings(settings)
        BlockingSummary(settings, blocker) { blockingOpen = true }
        LettersSetting(settings)
        ThemeSetting(settings)
        OtherSettings(settings, actions)
    }
    BlockingPage(visible && blockingOpen, settings, blocker, actions, onClose = { blockingOpen = false })
}

@Composable
private fun RecentCallsSettings(settings: Settings) {
    val glyphs = LocalGlyphs.current
    val count by settings.recentCount.collectAsState()
    val shownCount by settings.shownCount.collectAsState()
    GroupHeading("Cuộc gọi gần đây", belowTitle = true)
    Card {
        CountRow(
            glyphs.clock, "Số cuộc gọi", count, max = Settings.MAX_RECENT,
            hasLine = false, onChange = settings::setRecentCount,
        )
        CountRow(
            glyphs.rows, "Hiện sẵn", minOf(shownCount, count), max = count,
            "Vuốt để xem thêm", onChange = settings::setShownCount,
        )
    }
}

@Composable
private fun BlockingSummary(settings: Settings, blocker: Blocker, onOpen: () -> Unit) {
    val rules by settings.blockRules.collectAsState()
    val starts by settings.blockedStarts.collectAsState()
    val trouble = if (rules.isEmpty()) null else titleOf(blocker)
    GroupHeading("Chặn cuộc gọi")
    Card {
        LinkRow(
            LocalGlyphs.current.ban, "Số bị chặn", trouble ?: inWords(rules, starts),
            hasLine = false, isAlert = trouble != null, onClick = onOpen,
        )
    }
}

/** Every choice is written as large as it makes the letters. */
@Composable
private fun LettersSetting(settings: Settings) {
    val letters by settings.letters.collectAsState()

    @Composable
    fun RowScope.Option(name: String, size: Letters) {
        val fontSize = with(LocalDensity.current) { (18.dp * size.scale).toSp() }
        Choice(name, null, letters == size, fontSize) { settings.setLetters(size) }
    }
    GroupHeading("Cỡ chữ")
    Choices {
        Option("Vừa", Letters.Medium)
        Option("To", Letters.Large)
        Option("Rất to", Letters.VeryLarge)
    }
}

@Composable
private fun ThemeSetting(settings: Settings) {
    val glyphs = LocalGlyphs.current
    val theme by settings.theme.collectAsState()
    GroupHeading("Giao diện")
    Choices {
        Choice("Sáng", glyphs.sun, theme == Theme.Light) { settings.setTheme(Theme.Light) }
        Choice("Tối", glyphs.moon, theme == Theme.Dark) { settings.setTheme(Theme.Dark) }
        Choice("Theo máy", glyphs.phone, theme == Theme.LikePhone) { settings.setTheme(Theme.LikePhone) }
    }
}

/** Several names side by side, of which one is chosen. */
@Composable
fun Choices(content: @Composable RowScope.() -> Unit) = Row(
    Modifier
        .padding(horizontal = Sizes.Margin)
        .fillMaxWidth()
        .height(IntrinsicSize.Min) // All as high as the one whose name needs two lines.
        .background(Colors.Card, RoundedCornerShape(Sizes.CardCorner))
        .padding(6.dp)
        .selectableGroup(),
    content = content,
)

@Composable
fun RowScope.Choice(
    name: String,
    icon: ImageBitmap?,
    chosen: Boolean,
    fontSize: TextUnit = Texts.Choice.fontSize,
    onChoose: () -> Unit,
) {
    val view = LocalView.current
    val color = if (chosen) Color.White else Colors.Text
    Row(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(chosen, interactionSource = null, indication = Springy, role = Role.RadioButton) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onChoose()
            }
            .then(if (chosen) Modifier.blend(Colors.Accent, corner = 24.dp) else Modifier)
            .padding(horizontal = 4.dp, vertical = 14.dp),
        Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
        Alignment.CenterVertically,
    ) {
        // Large letters need the room for themselves.
        if (icon != null && LocalDensity.current.fontScale < 1.15f) Spacer(Modifier.size(22.dp).drawBehind { drawIcon(icon, color) })
        BasicText(name, style = Texts.Choice.copy(color = color, fontSize = fontSize))
    }
}

@Composable
private fun OtherSettings(settings: Settings, actions: HomeActions) {
    val glyphs = LocalGlyphs.current
    val ringsLoudly by settings.ringsLoudly.collectAsState()
    val missing = actions.missingRingPermissions
    val title = "Người quen gọi là reo to"
    GroupHeading("Khác")
    Card {
        if (missing.isEmpty()) {
            SwitchRow(
                glyphs.bell, title, ringsLoudly, "Số trong danh bạ, kể cả khi máy tắt chuông",
                hasLine = false, onChange = settings::setRingsLoudly,
            )
        } else {
            val needs = missing.joinToString(", ") {
                when (it) {
                    READ_CONTACTS -> "danh bạ"
                    READ_CALL_LOG -> "nhật ký cuộc gọi"
                    else -> "trạng thái điện thoại"
                }
            }
            val status = if (ringsLoudly) "Chưa thể reo to" else "Đang tắt"
            LinkRow(
                glyphs.bell, title, "$status. Bấm để cho phép xem $needs.",
                hasLine = false, isAlert = ringsLoudly, onClick = actions::allowLoudRing,
            )
        }
        if (!actions.mayNotify) {
            LinkRow(
                glyphs.phone, "Số cuộc gọi nhỡ trên biểu tượng", "Đang tắt. Bấm để cho phép thông báo.",
                isAlert = true, onClick = actions::allowNotifying,
            )
        }
        if (actions.isNoticeShown) {
            LinkRow(
                glyphs.rows, "Ẩn thông báo chạy nền", "Mở trang “Luôn sẵn sàng”, gạt nút trên cùng sang tắt. App vẫn luôn chạy.",
                onClick = actions::hideNotice,
            )
        }
        LinkRow(
            glyphs.picture, "Ảnh người thân", "Đưa ra màn hình chính, chạm là gọi",
            onClick = actions::addWidget,
        )
    }
}
