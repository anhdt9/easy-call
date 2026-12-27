package com.easycall.ui

import android.Manifest.permission.READ_CALL_LOG
import android.Manifest.permission.READ_CONTACTS
import android.view.HapticFeedbackConstants
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.easycall.Voice
import com.easycall.data.Letters
import com.easycall.data.Settings
import com.easycall.data.Theme
import kotlinx.coroutines.launch

/** What can be set, short enough for one screen. All about blocking is on a page of its own. */
@Composable
fun SettingsPage(visible: Boolean, settings: Settings, blocker: Blocker, actions: HomeActions, onClose: () -> Unit) {
    var blockingOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(visible) { if (!visible) blockingOpen = false }
    Page(visible, "Cài đặt", onClose) {
        RecentCallsSettings(settings)
        LettersSetting(settings)
        ThemeSetting(settings)
        Spacer(Modifier.height(18.dp))
        BlockingSummary(settings, blocker) { blockingOpen = true }
        OtherSettings(settings, actions)
    }
    BlockingPage(visible && blockingOpen, settings, blocker, actions, onClose = { blockingOpen = false })
}

@Composable
private fun RecentCallsSettings(settings: Settings) {
    val count by settings.recentCount.collectAsState()
    val shownCount by settings.shownCount.collectAsState()
    GroupHeading("Cuộc gọi gần đây", belowTitle = true)
    CountRow("Số cuộc gọi", count, max = Settings.MAX_RECENT, onChange = settings::setRecentCount)
    CountRow("Hiện sẵn", minOf(shownCount, count), max = count, onChange = settings::setShownCount)
}

@Composable
private fun BlockingSummary(settings: Settings, blocker: Blocker, onOpen: () -> Unit) {
    val rules by settings.blockRules.collectAsState()
    val starts by settings.blockedStarts.collectAsState()
    val trouble = if (rules.isEmpty()) null else titleOf(blocker)
    LinkRow("Chặn cuộc gọi", trouble ?: inWords(rules, starts), isAlert = trouble != null, onClick = onOpen)
}

/** Every choice is written as large as it makes the letters. */
@Composable
private fun LettersSetting(settings: Settings) {
    val letters by settings.letters.collectAsState()

    @Composable
    fun RowScope.Option(name: String, size: Letters) {
        val fontSize = with(LocalDensity.current) { (18.dp * size.scale).toSp() }
        Choice(name, letters == size, fontSize) { settings.setLetters(size) }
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
    val theme by settings.theme.collectAsState()
    GroupHeading("Giao diện")
    Choices {
        Choice("Sáng", theme == Theme.Light) { settings.setTheme(Theme.Light) }
        Choice("Tối", theme == Theme.Dark) { settings.setTheme(Theme.Dark) }
        Choice("Theo máy", theme == Theme.LikePhone) { settings.setTheme(Theme.LikePhone) }
    }
}

/** Several names side by side, of which one is chosen. */
@Composable
fun Choices(content: @Composable RowScope.() -> Unit) = Row(
    Modifier
        .padding(horizontal = Sizes.Edge, vertical = 4.dp)
        .fillMaxWidth()
        .height(IntrinsicSize.Min) // All as high as the one whose name needs two lines.
        .background(Colors.Inset, RoundedCornerShape(20.dp))
        .padding(4.dp)
        .selectableGroup(),
    content = content,
)

@Composable
fun RowScope.Choice(
    name: String,
    chosen: Boolean,
    fontSize: TextUnit = Texts.Choice.fontSize,
    onChoose: () -> Unit,
) {
    val view = LocalView.current
    BasicText(
        name,
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(chosen, interactionSource = null, indication = Springy, role = Role.RadioButton) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onChoose()
            }
            .then(if (chosen) Modifier.background(Colors.Accent, RoundedCornerShape(16.dp)) else Modifier)
            .padding(horizontal = 4.dp, vertical = 12.dp)
            .wrapContentHeight(),
        style = Texts.Choice.copy(color = if (chosen) Color.White else Colors.Text, fontSize = fontSize),
    )
}

@Composable
private fun OtherSettings(settings: Settings, actions: HomeActions) {
    val ringsLoudly by settings.ringsLoudly.collectAsState()
    val missing = actions.missingRingPermissions
    val title = "Người quen gọi là reo to"
    if (missing.isEmpty()) {
        SwitchRow(title, ringsLoudly, "Kể cả khi máy tắt chuông", settings::setRingsLoudly)
        NameSetting(settings, actions::chooseVoice)
    } else {
        val needs = missing.joinToString(", ") {
            when (it) {
                READ_CONTACTS -> "danh bạ"
                READ_CALL_LOG -> "nhật ký cuộc gọi"
                else -> "trạng thái điện thoại"
            }
        }
        val status = if (ringsLoudly) "Chưa thể reo to" else "Đang tắt"
        LinkRow(title, "$status. Bấm để cho phép xem $needs.", isAlert = ringsLoudly, onClick = actions::allowLoudRing)
    }
    val speakerOn by settings.speakerOn.collectAsState()
    SwitchRow("Gọi đi bật loa ngoài", speakerOn, onChange = settings::setSpeakerOn)
    // Nobody could do anything about it on the phone, so without the permission there is nothing to see.
    if (actions.mayAnswerOnSpeaker) {
        val answersOnSpeaker by settings.answersOnSpeaker.collectAsState()
        SwitchRow("Gọi đến bật loa ngoài", answersOnSpeaker, onChange = settings::setAnswersOnSpeaker)
    }
    if (!actions.mayNotify) {
        LinkRow("Số cuộc gọi nhỡ trên biểu tượng", "Đang tắt. Bấm để cho phép thông báo.", isAlert = true, onClick = actions::allowNotifying)
    }
    LinkRow("Thêm ảnh người thân ra màn hình chính", onClick = actions::addWidget)
    if (actions.isNoticeShown) {
        LinkRow("Ẩn thông báo chạy nền", "Ở trang “Luôn sẵn sàng”, gạt nút trên cùng sang tắt", onClick = actions::hideNotice)
    }
}

/** Whether the phone says who is calling. Looks for a voice each time the page comes up, also back from [onChoose]. */
@Composable
private fun NameSetting(settings: Settings, onChoose: () -> Unit) {
    val on by settings.saysName.collectAsState()
    val context = LocalContext.current
    var hasVoice by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        val look = scope.launch { hasVoice = Voice.open(context)?.also(Voice::close) != null }
        onPauseOrDispose { look.cancel() }
    }
    if (hasVoice || !on) {
        SwitchRow("Đọc tên người gọi", on, onChange = settings::setSaysName)
    } else {
        LinkRow("Đọc tên người gọi", "Máy chưa có giọng tiếng Việt. Bấm để chọn.", isAlert = true, onClick = onChoose)
    }
}
