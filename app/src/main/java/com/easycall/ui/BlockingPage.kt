package com.easycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.easycall.data.BlockRule
import com.easycall.data.CALL_BACK_DAYS
import com.easycall.data.Settings
import com.easycall.data.StrangerCalls
import com.easycall.data.alreadyIn
import com.easycall.data.coverageOf
import kotlinx.coroutines.flow.collectLatest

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

/** What keeps the rules from working, or null. */
fun titleOf(blocker: Blocker): String? = when (blocker) {
    Blocker.Works -> null
    Blocker.NotChosen -> "Chưa chặn được cuộc gọi nào"
    Blocker.Blind -> "Chưa chặn được số lạ"
    Blocker.Impossible -> "Máy này không cho chặn cuộc gọi"
}

/** Whom the [rules] turn away, for the one line that leads to them. */
fun inWords(rules: Set<BlockRule>, starts: List<String>): String {
    val names = listOfNotNull(
        "số lạ".takeIf { BlockRule.Strangers in rules },
        "nước ngoài".takeIf { BlockRule.Foreign in rules },
        "số ẩn".takeIf { BlockRule.Hidden in rules },
        "${starts.size} đầu số".takeIf { BlockRule.Starts in rules && starts.isNotEmpty() },
    )
    return if (names.isEmpty()) "Đang tắt" else names.joinToString(", ").replaceFirstChar(Char::uppercase)
}

/** Which calls are turned away, and what is still seen of them. */
@Composable
fun BlockingPage(visible: Boolean, settings: Settings, blocker: Blocker, actions: HomeActions, onClose: () -> Unit) =
    Page(visible, "Chặn cuộc gọi", onClose) {
        val rules by settings.blockRules.collectAsState()
        val starts by settings.blockedStarts.collectAsState()
        if (rules.isNotEmpty()) NotBlockingYet(blocker, actions::allowBlocking)
        Kinds(settings, rules)
        Starts(settings, rules, starts)
        InTheList(settings)
        GroupHeading("Thêm")
        Card {
            LinkRow(
                null, "Danh sách chặn của máy", "Nếu số ẩn vẫn gọi được, chặn thêm ở đây",
                hasLine = false, onClick = actions::openBlockedNumbers,
            )
        }
        BasicText(
            "Không bao giờ chặn người trong danh bạ và số bạn đã gọi trong $CALL_BACK_DAYS ngày qua. " +
                "Sau khi gọi 113, 114, 115, máy ngừng chặn 2\u00A0ngày.",
            Modifier.padding(horizontal = Sizes.Margin + 8.dp, vertical = 14.dp),
            style = Texts.Detail,
        )
    }

@Composable
private fun Kinds(settings: Settings, rules: Set<BlockRule>) {
    val secondCallRings by settings.secondCallRings.collectAsState()

    @Composable
    fun RuleRow(rule: BlockRule, title: String, detail: String, hasLine: Boolean = true) =
        SwitchRow(null, title, rule in rules, detail, hasLine) { settings.setBlockRule(rule, it) }

    GroupHeading("Loại số", belowTitle = true)
    Card {
        RuleRow(BlockRule.Strangers, "Số lạ", "Không có trong danh bạ", hasLine = false)
        if (BlockRule.Strangers in rules) {
            SubSwitchRow(
                "Gọi 2 lần thì đổ chuông", secondCallRings, "Gọi lại trong vòng ${StrangerCalls.MINUTES} phút",
                onChange = settings::setSecondCallRings,
            )
        }
        RuleRow(BlockRule.Foreign, "Số nước ngoài", "Mã quốc gia khác +84")
        RuleRow(BlockRule.Hidden, "Số ẩn, không xác định", "Unknown, Private")
    }
}

@Composable
private fun Starts(settings: Settings, rules: Set<BlockRule>, starts: List<String>) {
    GroupHeading("Đầu số")
    Card {
        val on = BlockRule.Starts in rules
        SwitchRow(null, "Số bắt đầu bằng", on, hasLine = false) { settings.setBlockRule(BlockRule.Starts, it) }
        if (on) StartsEditor(starts, settings::setBlockedStarts)
    }
}

@Composable
private fun InTheList(settings: Settings) {
    val showBlocked by settings.showBlocked.collectAsState()
    val showBlockedStarts by settings.showBlockedStarts.collectAsState()
    GroupHeading("Trong lịch sử cuộc gọi")
    Card {
        SwitchRow(
            null, "Hiện cuộc gọi bị chặn", showBlocked, "Bấm “Lưu” ở số\u00A0đó để gỡ\u00A0chặn",
            hasLine = false, onChange = settings::setShowBlocked,
        )
        if (showBlocked) {
            SubSwitchRow("Bao gồm các đầu số bị chặn", showBlockedStarts, onChange = settings::setShowBlockedStarts)
        }
    }
}

/** The switches do nothing, or not all they say, before the user has allowed it. */
@Composable
private fun NotBlockingYet(blocker: Blocker, onAllow: () -> Unit) {
    val title = titleOf(blocker) ?: return
    val (detail, button) = when (blocker) {
        Blocker.Blind -> "Easy Call cần xem danh bạ và các cuộc gọi, để không chặn nhầm người quen." to "Cho phép"
        Blocker.Impossible -> "Các công tắc dưới đây không có tác dụng." to null
        else -> "Điện thoại cần bạn chọn Easy Call làm ứng dụng chặn cuộc gọi." to "Bật chặn cuộc gọi"
    }
    Column(
        Modifier
            .padding(start = Sizes.Margin, end = Sizes.Margin, bottom = 14.dp)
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
    val keyboard = WindowInsets.ime
    val density = LocalDensity.current
    LaunchedEffect(keyboard, density) {
        // Out from behind the keyboard, also when that grows later on.
        snapshotFlow { input.text.toString() to keyboard.getBottom(density) }.collectLatest { (typed, height) ->
            withFrameNanos {} // Until what is said about the digits has its place.
            if (typed.isNotEmpty() && height > 0) whole.bringIntoView()
        }
    }
    fun add() {
        if (typed.any { it.isDigit() } && typed !in starts) onChange(starts + typed)
        input.clearText()
        focus.clearFocus()
    }
    Column(
        Modifier.bringIntoViewRequester(whole).padding(start = SETTING_START, end = SETTING_START, bottom = 16.dp),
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
        BasicTextField(
            input,
            Modifier.fillMaxWidth().semantics { contentDescription = "Các số đầu cần chặn" },
            inputTransformation = DigitsOnly,
            textStyle = Texts.Setting,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
            onKeyboardAction = { add() },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(Colors.Text),
            decorator = { field ->
                Row(
                    Modifier
                        .heightIn(min = 54.dp)
                        .background(Colors.Inset, RoundedCornerShape(18.dp))
                        .padding(start = 16.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f)) {
                        if (typed.isEmpty()) BasicText("Thêm đầu số, ví dụ 024", style = Texts.Setting.copy(color = Colors.Hint))
                        field()
                    }
                    if (typed.isNotEmpty()) SmallButton("Thêm", ::add)
                }
            },
        )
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
        Modifier.background(Colors.Inset, RoundedCornerShape(18.dp)).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicText(start, style = Texts.Setting)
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
private fun SmallButton(text: String, onClick: () -> Unit) = Box(
    Modifier
        .heightIn(min = 46.dp)
        .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
        .blend(Colors.Accent, corner = 15.dp)
        .padding(horizontal = 18.dp),
    Alignment.Center,
) { BasicText(text, style = Texts.Button.copy(fontSize = Texts.Setting.fontSize)) }
