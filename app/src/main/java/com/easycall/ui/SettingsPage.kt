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
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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

/** Everything that can be set, on this one page. What is on has a mark, what leads elsewhere an arrow. */
@Composable
fun SettingsPage(visible: Boolean, settings: Settings, blocker: Blocker, actions: HomeActions, onClose: () -> Unit) =
    Page(visible, "Cài đặt", onClose) {
        SettingsCard { LookSettings(settings) }
        BlockingSettings(settings, blocker, actions)
        CallSettings(settings, actions)
        Spacer(Modifier.height(CardGap))
        SettingsCard { MoreSettings(actions) }
    }

@Composable
private fun MoreSettings(actions: HomeActions) {
    LinkRow("Thêm ảnh ra màn hình chính", onClick = actions::addWidget)
    if (!actions.mayNotify) {
        LinkRow("Số cuộc gọi nhỡ trên biểu tượng", "Đang tắt. Bấm để cho phép thông báo.", isAlert = true, onClick = actions::allowNotifying)
    }
    if (actions.isNoticeShown) {
        LinkRow("Ẩn thông báo chạy nền", "Gạt nút trên cùng sang tắt", onClick = actions::hideNotice)
    }
}

@Composable
private fun LookSettings(settings: Settings) {
    val count by settings.recentCount.collectAsState()
    val shownCount by settings.shownCount.collectAsState()
    val letters by settings.letters.collectAsState()
    val theme by settings.theme.collectAsState()
    CountRow("Cuộc gọi gần đây", count, max = Settings.MAX_RECENT, onChange = settings::setRecentCount)
    CountRow("Hiện sẵn", minOf(shownCount, count), max = count, onChange = settings::setShownCount)

    /** Written as large as it makes the letters. */
    @Composable
    fun RowScope.Size(name: String, size: Letters) {
        val fontSize = with(LocalDensity.current) { (18.dp * size.scale).toSp() }
        Choice(name, letters == size, fontSize) { settings.setLetters(size) }
    }
    ChoiceRow("Chữ") {
        Size("Vừa", Letters.Medium)
        Size("To", Letters.Large)
        Size("Rất to", Letters.VeryLarge)
    }
    ChoiceRow("Nền") {
        Choice("Sáng", theme == Theme.Light) { settings.setTheme(Theme.Light) }
        Choice("Tối", theme == Theme.Dark) { settings.setTheme(Theme.Dark) }
        Choice("Theo máy", theme == Theme.LikePhone) { settings.setTheme(Theme.LikePhone) }
    }
}

/** Several names side by side, of which one is chosen. */
@Composable
fun Choices(modifier: Modifier, content: @Composable RowScope.() -> Unit) = Row(
    modifier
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
            .padding(horizontal = 2.dp, vertical = 10.dp)
            .wrapContentHeight(),
        style = Texts.Choice.copy(color = if (chosen) Color.White else Colors.Text, fontSize = fontSize),
    )
}

/** What happens when somebody calls, or is called. */
@Composable
private fun CallSettings(settings: Settings, actions: HomeActions) {
    val ringsLoudly by settings.ringsLoudly.collectAsState()
    val saysName by settings.saysName.collectAsState()
    val speakerOn by settings.speakerOn.collectAsState()
    val answersOnSpeaker by settings.answersOnSpeaker.collectAsState()
    GroupHeading("Khi người quen gọi", above = CardGap)
    SettingsCard {
        TwoChecks({ Check("Reo to", ringsLoudly, it, settings::setRingsLoudly) }, { Check("Đọc tên", saysName, it, settings::setSaysName) })
        val missing = actions.missingRingPermissions
        if (missing.isEmpty()) {
            if (saysName && !hasVoice()) LinkRow("Chưa đọc được tên", "Máy chưa có giọng tiếng Việt. Bấm để chọn.", isAlert = true, onClick = actions::chooseVoice)
        } else if (ringsLoudly || saysName) {
            val needs = missing.joinToString(", ") {
                when (it) {
                    READ_CONTACTS -> "danh bạ"
                    READ_CALL_LOG -> "nhật ký cuộc gọi"
                    else -> "trạng thái điện thoại"
                }
            }
            LinkRow("Chưa nhận ra ai đang gọi", "Bấm để cho phép xem $needs.", isAlert = true, onClick = actions::allowLoudRing)
        }
    }
    GroupHeading("Bật loa ngoài", above = CardGap)
    SettingsCard {
        TwoChecks(
            { Check("Gọi đi", speakerOn, it, settings::setSpeakerOn) },
            // Nobody could do anything about it on the phone, so without the permission there is nothing to see.
            { if (actions.mayAnswerOnSpeaker) Check("Gọi đến", answersOnSpeaker, it, settings::setAnswersOnSpeaker) else Spacer(it) },
        )
    }
}

/** Whether the phone can say a name. Looks for a voice each time the page comes up, also back from choosing one. */
@Composable
private fun hasVoice(): Boolean {
    val context = LocalContext.current
    var found by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    LifecycleResumeEffect(Unit) {
        val look = scope.launch { found = Voice.open(context)?.also(Voice::close) != null }
        onPauseOrDispose { look.cancel() }
    }
    return found
}
