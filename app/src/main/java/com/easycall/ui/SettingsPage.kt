package com.easycall.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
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
import com.easycall.data.alreadyIn
import com.easycall.data.coverageOf

/** Whether the app can block calls at the moment. */
enum class Blocker {
    Works,

    /** The user has not picked this app for it. */
    NotChosen,

    /** It may not look into the contacts or the calls, and so lets everybody through who might be known. */
    Blind,

    /** This phone does not leave it to any app. */
    Impossible,
}

/** Everything that can be set, on a page over the home screen. */
@Composable
fun SettingsPage(visible: Boolean, settings: Settings, blocker: Blocker, actions: HomeActions, onClose: () -> Unit) {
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
            val scroll = rememberScrollState()
            Column(
                Modifier
                    .fadeEdges({ scroll.value }, { scroll.maxValue - scroll.value })
                    .verticalScroll(scroll)
                    .padding(bottom = 28.dp)
            ) {
                RecentCallsSettings(settings)
                ThemeSetting(settings)
                WidgetSetting(actions::addWidget)
                BlockingSettings(settings, blocker, actions)
                RunningSetting(settings, actions::setStaysReady)
            }
        }
    }
}

@Composable
private fun RecentCallsSettings(settings: Settings) {
    val glyphs = LocalGlyphs.current
    val count by settings.recentCount.collectAsState()
    val shownCount by settings.shownCount.collectAsState()
    val showBlocked by settings.showBlocked.collectAsState()
    val showBlockedStarts by settings.showBlockedStarts.collectAsState()
    val starts by settings.blockedStarts.collectAsState()
    Card {
        CountRow(Sign(glyphs.clock, vivid[2]), "Số cuộc\u00A0gọi gần\u00A0đây", count, max = Settings.MAX_RECENT, onChange = settings::setRecentCount)
        CountRow(
            Sign(glyphs.rows, vivid[1]), "Hiện sẵn", minOf(shownCount, count), max = count, "Vuốt lên để xem thêm",
            hasLine = true, onChange = settings::setShownCount,
        )
        SwitchRow(
            Sign(glyphs.ban, vivid[0]), "Hiện cuộc\u00A0gọi bị\u00A0chặn", showBlocked, "Bấm “Lưu” ở số\u00A0đó để gỡ\u00A0chặn",
            hasLine = true, onChange = settings::setShowBlocked,
        )
        if (showBlocked) Within {
            SwitchRow(
                null, "Bao gồm các đầu số bị chặn", showBlockedStarts,
                if (starts.isEmpty()) "Xem mục “Số bắt đầu bằng”" else "Số bắt đầu bằng ${starts.joinToString(", ")}",
                onChange = settings::setShowBlockedStarts,
            )
        }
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
            .padding(7.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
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
    Column(
        Modifier
            .weight(1f)
            .fillMaxHeight()
            .selectable(chosen, interactionSource = null, indication = Springy, role = Role.RadioButton) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onChoose()
            }
            .then(if (chosen) Modifier.blend(Colors.Accent, corner = 23.dp) else Modifier)
            .padding(horizontal = 6.dp, vertical = 11.dp),
        Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.size(24.dp).drawBehind { drawIcon(icon, color) })
        BasicText(name, style = Texts.Choice.copy(color = color))
    }
}

@Composable
private fun WidgetSetting(onAdd: () -> Unit) {
    GroupHeading("Màn hình chính")
    Card {
        SettingRow(Sign(LocalGlyphs.current.picture, vivid[5]), "Ảnh người thân", detail = "Chạm vào là gọi ngay") {
            SmallButton("Thêm", onAdd)
        }
    }
}

@Composable
private fun BlockingSettings(settings: Settings, blocker: Blocker, actions: HomeActions) {
    val glyphs = LocalGlyphs.current
    val rules by settings.blockRules.collectAsState()
    val starts by settings.blockedStarts.collectAsState()
    val secondCallRings by settings.secondCallRings.collectAsState()

    @Composable
    fun RuleRow(rule: BlockRule, sign: Sign, title: String, detail: String? = null, hasLine: Boolean = true) =
        SwitchRow(sign, title, rule in rules, detail, hasLine) { settings.setBlockRule(rule, it) }

    GroupHeading("Chặn cuộc gọi đến")
    if (rules.isNotEmpty()) NotBlockingYet(blocker, actions::allowBlocking)
    Card {
        RuleRow(BlockRule.Strangers, Sign(glyphs.stranger, vivid[7]), "Số lạ", "Không có trong danh bạ", hasLine = false)
        if (BlockRule.Strangers in rules) Within {
            SwitchRow(
                null, "Gọi 2 lần thì đổ chuông", secondCallRings, "Gọi lại trong vòng ${StrangerCalls.MINUTES} phút",
                onChange = settings::setSecondCallRings,
            )
        }
        RuleRow(BlockRule.Starts, Sign(glyphs.hash, vivid[5]), "Số bắt đầu bằng")
        if (BlockRule.Starts in rules) Within { StartsEditor(starts, settings::setBlockedStarts) }
        RuleRow(BlockRule.Foreign, Sign(glyphs.globe, vivid[4]), "Số nước ngoài", "Mã quốc gia khác +84")
        RuleRow(BlockRule.Hidden, Sign(glyphs.hidden, neutral), "Số ẩn, không xác định", "Unknown, Private")
        SettingRow(
            Sign(glyphs.phone, neutral), "Danh sách chặn của máy",
            Modifier.drawBehind { drawTopLine(start = 14.dp) }, "Số ẩn vẫn gọi được thì chặn thêm ở đây",
        ) { SmallButton("Mở", actions::openBlockedNumbers) }
    }
    BasicText(
        "Không bao giờ chặn số có trong danh bạ và số bạn đã gọi trong $CALL_BACK_DAYS ngày qua.\n" +
            "Sau khi máy này gọi 113, 114, 115 thì ngừng chặn 2 ngày, để họ gọi lại được.",
        Modifier.padding(horizontal = Sizes.Margin + 14.dp, vertical = 12.dp),
        style = Texts.Detail,
    )
}

/** The switches do nothing, or not all they say, before the user has allowed it. */
@Composable
private fun NotBlockingYet(blocker: Blocker, onAllow: () -> Unit) {
    val (title, detail, button) = when (blocker) {
        Blocker.Works -> return
        Blocker.NotChosen ->
            Triple("Chưa chặn được cuộc gọi nào", "Điện thoại cần bạn chọn Easy Call làm ứng dụng chặn cuộc gọi.", "Bật chặn cuộc gọi")
        Blocker.Blind ->
            Triple("Chưa chặn được số lạ", "Easy Call cần xem danh bạ và các cuộc gọi, để không chặn nhầm người quen.", "Cho phép")
        Blocker.Impossible -> Triple("Máy này không cho chặn cuộc gọi", "Các công tắc dưới đây không có tác dụng.", null)
    }
    Column(
        Modifier
            .padding(start = Sizes.Margin, end = Sizes.Margin, bottom = 8.dp)
            .fillMaxWidth()
            .background(Colors.Card, RoundedCornerShape(Sizes.CardCorner))
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BasicText(title, style = Texts.Name.copy(color = Colors.Alert))
        BasicText(detail, style = Texts.Detail)
        if (button != null) WideButton(button, onAllow)
    }
}

/** The beginnings to block, each with a cross to remove it, and a field to add one. */
@Composable
private fun StartsEditor(starts: List<String>, onChange: (List<String>) -> Unit) {
    val input = rememberTextFieldState()
    val focus = LocalFocusManager.current
    val typed = input.text.toString()
    // Says what a few digits mean before they block half of the country.
    val coverage = coverageOf(typed)
    val whole = remember { BringIntoViewRequester() }
    LaunchedEffect(coverage) { if (coverage != null) whole.bringIntoView() } // Out from behind the keyboard.
    fun add() {
        if (typed.any { it.isDigit() } && typed !in starts) onChange(starts + typed)
        input.clearText()
        focus.clearFocus()
    }
    Column(
        Modifier.bringIntoViewRequester(whole).padding(12.dp),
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
                            .heightIn(min = 50.dp)
                            .background(Colors.Card, RoundedCornerShape(17.dp))
                            .padding(horizontal = 15.dp),
                        Alignment.CenterStart,
                    ) {
                        if (input.text.isEmpty()) BasicText("Ví dụ: 024", style = Texts.Name.copy(color = Colors.Hint))
                        field()
                    }
                },
            )
            SmallButton("Thêm", ::add)
        }
        if (coverage != null) {
            val text = if (alreadyIn(starts, typed)) "Đã chặn rồi, không cần thêm" else "Sẽ chặn: ${coverage.replaceFirstChar(Char::lowercase)}"
            BasicText(text, Modifier.padding(horizontal = 4.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = Texts.Detail)
        }
    }
}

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
        Modifier.background(Colors.Card, RoundedCornerShape(17.dp)).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(start, style = Texts.Name)
        Spacer(
            Modifier
                .size(48.dp)
                .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = "Bỏ $start" }
                .drawBehind { drawIcon(cross, Colors.Dim) }
        )
    }
}

@Composable
private fun RunningSetting(settings: Settings, onChange: (Boolean) -> Unit) {
    val staysReady by settings.staysReady.collectAsState()
    GroupHeading("Chạy ngầm")
    Card {
        SwitchRow(
            Sign(LocalGlyphs.current.bolt, vivid[6]), "Luôn sẵn sàng", staysReady,
            if (staysReady) "Mở lên là có ngay danh bạ và cuộc gọi" else "Mở lên sẽ chậm hơn. Chặn cuộc gọi vẫn chạy",
            onChange = onChange,
        )
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .padding(horizontal = Sizes.Margin)
        .fillMaxWidth()
        .background(Colors.Card, RoundedCornerShape(Sizes.CardCorner)),
    content = content,
)

/** Something that belongs to the row above it. */
@Composable
private fun Within(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
        .fillMaxWidth()
        .background(Colors.Inset, RoundedCornerShape(21.dp)),
    content = content,
)

/** The picture in front of a setting. */
private class Sign(val icon: ImageBitmap, val blend: Blend)

@Composable
fun IconTile(icon: ImageBitmap, blend: Blend) = Spacer(
    Modifier
        .size(40.dp)
        .blend(blend, corner = 40.dp * CORNER)
        .drawBehind { drawIcon(icon, Color.White) }
)

/** A number of calls, from 1 to [max], with a button on either side to change it. */
@Composable
private fun CountRow(
    sign: Sign,
    title: String,
    count: Int,
    max: Int,
    detail: String? = null,
    hasLine: Boolean = false,
    onChange: (Int) -> Unit,
) = SettingRow(sign, title, Modifier.drawBehind { if (hasLine) drawTopLine(start = 14.dp) }, detail) {
    StepButton("$title: bớt một", plus = false, enabled = count > 1) { onChange(count - 1) }
    BasicText(
        count.toString(),
        Modifier.widthIn(min = 38.dp).semantics { liveRegion = LiveRegionMode.Polite },
        style = Texts.Count,
    )
    StepButton("$title: thêm một", plus = true, enabled = count < max) { onChange(count + 1) }
}

@Composable
private fun SwitchRow(
    sign: Sign?,
    title: String,
    on: Boolean,
    detail: String? = null,
    hasLine: Boolean = false,
    onChange: (Boolean) -> Unit,
) {
    val view = LocalView.current
    val place = animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.65f, stiffness = 700f))
    SettingRow(
        sign,
        title,
        Modifier
            .toggleable(on, interactionSource = null, indication = null, role = Role.Switch) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                onChange(it)
            }
            .drawBehind { if (hasLine) drawTopLine(start = 14.dp) },
        detail,
    ) {
        Spacer(
            Modifier.size(56.dp, 33.dp).drawBehind {
                val radius = size.height / 2
                val part = place.value.coerceIn(0f, 1f)
                drawRoundRect(lerp(Colors.SwitchOff, Colors.Accent.deep, part), cornerRadius = CornerRadius(radius))
                val x = radius + (size.width - 2 * radius) * place.value
                drawCircle(Color.White, radius - 4.dp.toPx(), Offset(x.coerceIn(radius - 2.dp.toPx(), size.width - radius + 2.dp.toPx()), radius))
            }
        )
    }
}

/** [sign] is left out for what is [Within] another row, and where the letters are so large that they need its room. */
@Composable
private fun SettingRow(
    sign: Sign?,
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    control: @Composable () -> Unit,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 70.dp).padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (sign != null && LocalDensity.current.fontScale < 1.4f) {
            Box(Modifier.padding(end = 12.dp)) { IconTile(sign.icon, sign.blend) }
        }
        Column(Modifier.weight(1f).padding(end = 10.dp)) {
            BasicText(title, style = Texts.Setting)
            if (detail != null) BasicText(detail, style = Texts.SettingDetail)
        }
        control()
    }
}

@Composable
private fun SmallButton(text: String, onClick: () -> Unit) = Box(
    Modifier
        .heightIn(min = 50.dp)
        .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
        .blend(Colors.Accent, corner = 17.dp)
        .padding(horizontal = 18.dp),
    Alignment.Center,
) { BasicText(text, style = Texts.Button.copy(fontSize = Texts.Setting.fontSize)) }

@Composable
private fun StepButton(label: String, plus: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Spacer(
        Modifier
            .size(50.dp)
            .clickable(interactionSource = null, indication = Springy, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label }
            .drawBehind {
                val alpha = if (enabled) 1f else 0.35f
                val arm = 8.dp.toPx()
                val width = 3.dp.toPx()
                val inset = 2.dp.toPx()
                drawRoundRect(
                    Colors.Inset, Offset(inset, inset), size.copy(size.width - 2 * inset, size.height - 2 * inset),
                    CornerRadius(size.width * CORNER), alpha = alpha,
                )
                drawLine(Colors.Text, center - Offset(arm, 0f), center + Offset(arm, 0f), width, StrokeCap.Round, alpha = alpha)
                if (plus) drawLine(Colors.Text, center - Offset(0f, arm), center + Offset(0f, arm), width, StrokeCap.Round, alpha = alpha)
            }
    )
}
