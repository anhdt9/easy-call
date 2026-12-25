package com.easycall.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.easycall.data.BlockRule
import com.easycall.data.CALL_BACK_DAYS
import com.easycall.data.Settings
import com.easycall.data.StrangerCalls
import com.easycall.data.Theme

/**
 * Everything that can be set, on a page over the home screen. [canBlock] is false while the user has
 * not picked this app as the one that blocks calls; [onAllowBlocking] asks for that. [onAddWidget] puts
 * somebody on the phone's home screen.
 */
@Composable
fun SettingsPage(
    visible: Boolean,
    settings: Settings,
    canBlock: Boolean,
    onAllowBlocking: () -> Unit,
    onAddWidget: () -> Unit,
    onClose: () -> Unit,
) {
    BackHandler(enabled = visible, onBack = onClose)
    AnimatedVisibility(
        visible,
        enter = fadeIn() + slideInHorizontally { it / 4 },
        exit = fadeOut() + slideOutHorizontally { it / 4 },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .semantics { paneTitle = "Cài đặt" }
                .background(Colors.Background)
                .pointerInput(Unit) {} // Keeps taps from reaching the home screen underneath.
                .systemBarsPadding()
                .imePadding()
        ) {
            PageHeader("Cài đặt", onClose)
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 28.dp)) {
                RecentCallsSettings(settings)
                ThemeSetting(settings)
                WidgetSetting(onAddWidget)
                BlockingSettings(settings, canBlock, onAllowBlocking)
            }
        }
    }
}

@Composable
private fun RecentCallsSettings(settings: Settings) {
    val count by settings.recentCount.collectAsState()
    val shownCount by settings.shownCount.collectAsState()
    val showBlocked by settings.showBlocked.collectAsState()
    Card {
        CountRow("Số cuộc gọi gần đây", count, max = Settings.MAX_RECENT, onChange = settings::setRecentCount)
        CountRow(
            "Số cuộc hiện sẵn", minOf(shownCount, count), max = count, "Vuốt lên để xem thêm",
            hasLine = true, onChange = settings::setShownCount,
        )
        SwitchRow(
            "Hiện cuộc gọi bị chặn", showBlocked, "Bấm “Lưu” ở số đó để gỡ chặn",
            hasLine = true, onChange = settings::setShowBlocked,
        )
    }
}

@Composable
private fun ThemeSetting(settings: Settings) {
    val theme by settings.theme.collectAsState()
    GroupHeading("Giao diện")
    Row(
        Modifier
            .padding(horizontal = Sizes.CardMargin)
            .fillMaxWidth()
            .height(IntrinsicSize.Min) // All as high as the one whose name needs two lines.
            .background(Colors.Card, RoundedCornerShape(Sizes.CardCorner))
            .padding(ChoiceMargin)
            .selectableGroup(),
    ) {
        Choice("Sáng", theme == Theme.Light) { settings.setTheme(Theme.Light) }
        Choice("Tối", theme == Theme.Dark) { settings.setTheme(Theme.Dark) }
        Choice("Theo máy", theme == Theme.LikePhone) { settings.setTheme(Theme.LikePhone) }
    }
}

/** One of several names side by side, of which one is chosen. */
@Composable
private fun RowScope.Choice(name: String, chosen: Boolean, onChoose: () -> Unit) {
    val view = LocalView.current
    BasicText(
        name,
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .heightIn(min = 54.dp)
            .selectable(chosen, interactionSource = null, indication = null, role = Role.RadioButton) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onChoose()
            }
            .background(if (chosen) Colors.SwitchOn else Color.Transparent, RoundedCornerShape(Sizes.CardCorner - ChoiceMargin))
            .wrapContentSize()
            .padding(horizontal = 6.dp, vertical = 8.dp),
        style = if (chosen) Texts.ChosenName else Texts.ChoiceName,
    )
}

private val ChoiceMargin = 6.dp

@Composable
private fun WidgetSetting(onAdd: () -> Unit) {
    GroupHeading("Màn hình chính")
    Card {
        SettingRow("Ảnh người thân", detail = "Đặt ngoài màn hình chính, chạm vào là gọi ngay") { AddButton(onAdd) }
    }
}

@Composable
private fun BlockingSettings(settings: Settings, canBlock: Boolean, onAllowBlocking: () -> Unit) {
    val rules by settings.blockRules.collectAsState()
    val starts by settings.blockedStarts.collectAsState()
    val secondCallRings by settings.secondCallRings.collectAsState()

    @Composable
    fun RuleRow(rule: BlockRule, title: String, detail: String? = null, hasLine: Boolean = true) =
        SwitchRow(title, rule in rules, detail, hasLine) { settings.setBlockRule(rule, it) }

    GroupHeading("Chặn cuộc gọi đến")
    if (!canBlock && rules.isNotEmpty()) NotBlockingYet(onAllowBlocking)
    Card {
        RuleRow(BlockRule.Strangers, "Số không có trong danh bạ", hasLine = false)
        if (BlockRule.Strangers in rules) SwitchRow(
            "Gọi 2 lần thì đổ chuông", secondCallRings, "Số lạ gọi lại trong vòng ${StrangerCalls.MINUTES} phút",
            onChange = settings::setSecondCallRings,
        )
        RuleRow(BlockRule.Starts, "Số bắt đầu bằng")
        if (BlockRule.Starts in rules) StartsEditor(starts, settings::setBlockedStarts)
        RuleRow(BlockRule.Foreign, "Số nước ngoài", "Mã quốc gia khác +84")
        RuleRow(BlockRule.Hidden, "Số ẩn, không xác định", "Unknown, Private")
    }
    BasicText(
        "Không bao giờ chặn số có trong danh bạ và số bạn đã gọi trong $CALL_BACK_DAYS ngày qua.\n" +
            "Sau khi gọi 113, 114, 115, máy ngừng chặn 2 ngày để họ gọi lại được.",
        Modifier.padding(horizontal = Sizes.CardMargin + Sizes.RowInset, vertical = 12.dp),
        style = Texts.Detail,
    )
}

/** The switches do nothing before the user has allowed it, so say so. */
@Composable
private fun NotBlockingYet(onAllow: () -> Unit) {
    Column(
        Modifier
            .padding(start = Sizes.CardMargin, end = Sizes.CardMargin, bottom = 10.dp)
            .fillMaxWidth()
            .background(Colors.Panel, RoundedCornerShape(Sizes.CardCorner))
            .padding(Sizes.RowInset),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText("Chưa chặn được cuộc gọi nào", style = Texts.Name.copy(color = Colors.Alert))
        BasicText("Điện thoại cần bạn chọn Easy Call làm ứng dụng chặn cuộc gọi.", style = Texts.Detail)
        WideButton("Bật chặn cuộc gọi", onAllow)
    }
}

/** The beginnings to block, each with a cross to remove it, and a field to add one. */
@Composable
private fun StartsEditor(starts: List<String>, onChange: (List<String>) -> Unit) {
    val input = rememberTextFieldState()
    val focus = LocalFocusManager.current
    fun add() {
        val start = input.text.toString()
        if (start.any { it.isDigit() } && start !in starts) onChange(starts + start)
        input.clearText()
        focus.clearFocus()
    }
    Column(
        Modifier.padding(start = Sizes.RowInset, end = Sizes.RowInset, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (starts.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (start in starts) key(start) { StartChip(start) { onChange(starts - start) } }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                input,
                Modifier.weight(1f).semantics { contentDescription = "Các số đầu cần chặn" },
                inputTransformation = DigitsOnly,
                textStyle = Texts.Name,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                onKeyboardAction = { add() },
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(Colors.Text),
                decorator = { field ->
                    Box(
                        Modifier
                            .heightIn(min = 54.dp)
                            .background(Colors.Field, RoundedCornerShape(18.dp))
                            .padding(horizontal = 16.dp),
                        Alignment.CenterStart,
                    ) {
                        if (input.text.isEmpty()) BasicText("Ví dụ: 024", style = Texts.Name.copy(color = Colors.Arrow))
                        field()
                    }
                },
            )
            AddButton(::add)
        }
    }
}

@Composable
private fun AddButton(onClick: () -> Unit) = Box(
    Modifier
        .heightIn(min = 54.dp)
        .clip(RoundedCornerShape(18.dp))
        .clickable(role = Role.Button, onClick = onClick)
        .background(Colors.Call)
        .padding(horizontal = 20.dp),
    Alignment.Center,
) { BasicText("Thêm", style = Texts.Button) }

/** Keeps digits, and a plus in front, whatever is typed or pasted. */
private object DigitsOnly : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = asCharSequence()
        val kept = typed.filterIndexed { i, c -> c in '0'..'9' || (c == '+' && i == 0) }.take(15)
        if (kept.length != typed.length) replace(0, length, kept)
    }
}

@Composable
private fun StartChip(start: String, onRemove: () -> Unit) {
    val cross = LocalGlyphs.current.remove
    Row(
        Modifier.background(Colors.Line, RoundedCornerShape(24.dp)).padding(start = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(start, style = Texts.Name)
        Spacer(
            Modifier
                .size(48.dp)
                .clickable(interactionSource = null, indication = PressGlow(20.dp), role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = "Bỏ $start" }
                .drawBehind { drawCentered(cross) }
        )
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .padding(horizontal = Sizes.CardMargin)
        .fillMaxWidth()
        .background(Colors.Card, RoundedCornerShape(Sizes.CardCorner)),
    content = content,
)

/** A number of calls, from 1 to [max], with a button on either side to change it. */
@Composable
private fun CountRow(
    title: String,
    count: Int,
    max: Int,
    detail: String? = null,
    hasLine: Boolean = false,
    onChange: (Int) -> Unit,
) = SettingRow(title, Modifier.drawBehind { if (hasLine) drawTopLine(start = Sizes.RowInset) }, detail) {
    StepButton("$title: bớt một", plus = false, enabled = count > 1) { onChange(count - 1) }
    BasicText(
        count.toString(),
        Modifier.widthIn(min = 44.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = Texts.Count,
    )
    StepButton("$title: thêm một", plus = true, enabled = count < max) { onChange(count + 1) }
}

@Composable
private fun SwitchRow(
    title: String,
    on: Boolean,
    detail: String? = null,
    hasLine: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    val view = LocalView.current
    val place = animateFloatAsState(if (on) 1f else 0f)
    SettingRow(
        title,
        Modifier
            .toggleable(on, interactionSource = null, indication = null, role = Role.Switch) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onChange(it)
            }
            .drawBehind { if (hasLine) drawTopLine(start = Sizes.RowInset) },
        detail,
    ) {
        Spacer(
            Modifier.size(56.dp, 32.dp).drawBehind {
                val radius = size.height / 2
                drawRoundRect(lerp(Colors.SwitchOff, Colors.SwitchOn, place.value), cornerRadius = CornerRadius(radius))
                val x = radius + (size.width - 2 * radius) * place.value
                drawCircle(Color.White, radius - 4.dp.toPx(), Offset(x, radius))
            }
        )
    }
}

@Composable
private fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    control: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = Sizes.RowHeight).padding(horizontal = Sizes.RowInset, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            BasicText(title, style = Texts.Name)
            if (detail != null) BasicText(detail, style = Texts.Detail)
        }
        control()
    }
}

@Composable
private fun StepButton(label: String, plus: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Spacer(
        Modifier
            .size(56.dp)
            .clickable(
                interactionSource = null,
                indication = PressGlow(24.dp),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = label }
            .drawBehind {
                val alpha = if (enabled) 1f else 0.35f
                val arm = 9.dp.toPx()
                val width = 3.dp.toPx()
                drawCircle(Colors.Line, 24.dp.toPx(), alpha = alpha)
                drawLine(
                    Colors.Text, center - Offset(arm, 0f), center + Offset(arm, 0f), width, StrokeCap.Round,
                    alpha = alpha,
                )
                if (plus) drawLine(
                    Colors.Text, center - Offset(0f, arm), center + Offset(0f, arm), width, StrokeCap.Round,
                    alpha = alpha,
                )
            }
    )
}
