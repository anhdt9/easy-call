package com.easycall.ui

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
import androidx.compose.ui.unit.dp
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
            Sign(glyphs.clock, vivid[2]), "Số cuộc gọi", count, max = Settings.MAX_RECENT,
            hasLine = false, onChange = settings::setRecentCount,
        )
        CountRow(
            Sign(glyphs.rows, vivid[1]), "Hiện sẵn", minOf(shownCount, count), max = count,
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
            Sign(LocalGlyphs.current.ban, vivid[0]), "Số bị chặn", trouble ?: inWords(rules, starts),
            hasLine = false, isAlert = trouble != null, onClick = onOpen,
        )
    }
}

@Composable
private fun ThemeSetting(settings: Settings) {
    val glyphs = LocalGlyphs.current
    val theme by settings.theme.collectAsState()
    GroupHeading("Giao diện")
    Row(
        Modifier
            .padding(horizontal = Sizes.Margin)
            .fillMaxWidth()
            .height(IntrinsicSize.Min) // All as high as the one whose name needs two lines.
            .background(Colors.Card, RoundedCornerShape(Sizes.CardCorner))
            .padding(6.dp)
            .selectableGroup(),
    ) {
        Choice("Sáng", glyphs.sun, theme == Theme.Light) { settings.setTheme(Theme.Light) }
        Choice("Tối", glyphs.moon, theme == Theme.Dark) { settings.setTheme(Theme.Dark) }
        Choice("Theo máy", glyphs.phone, theme == Theme.LikePhone) { settings.setTheme(Theme.LikePhone) }
    }
}

/** One of several names side by side, of which one is chosen. */
@Composable
private fun RowScope.Choice(name: String, icon: ImageBitmap, chosen: Boolean, onChoose: () -> Unit) {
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
        if (LocalDensity.current.fontScale < 1.15f) Spacer(Modifier.size(22.dp).drawBehind { drawIcon(icon, color) })
        BasicText(name, style = Texts.Choice.copy(color = color))
    }
}

@Composable
private fun OtherSettings(settings: Settings, actions: HomeActions) {
    val glyphs = LocalGlyphs.current
    val staysReady by settings.staysReady.collectAsState()
    GroupHeading("Khác")
    Card {
        LinkRow(
            Sign(glyphs.picture, vivid[5]), "Ảnh người thân", "Đưa ra màn hình chính, chạm là gọi",
            hasLine = false, onClick = actions::addWidget,
        )
        SwitchRow(
            Sign(glyphs.bolt, vivid[6]), "Luôn sẵn sàng", staysReady,
            if (staysReady) "Mở lên là có ngay" else "Mở lên sẽ chậm hơn, vẫn chặn cuộc gọi",
            onChange = actions::setStaysReady,
        )
    }
}
