package com.easycall.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.easycall.data.BlockRule
import com.easycall.data.Settings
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

/** Which calls are turned away, and what is still seen of them. */
@Composable
fun BlockingSettings(settings: Settings, blocker: Blocker, actions: HomeActions) {
    val rules by settings.blockRules.collectAsState()
    val starts by settings.blockedStarts.collectAsState()
    val secondCallRings by settings.secondCallRings.collectAsState()
    val showBlocked by settings.showBlocked.collectAsState()
    val showBlockedStarts by settings.showBlockedStarts.collectAsState()

    var adding by remember { mutableStateOf(false) }

    @Composable
    fun Rule(rule: BlockRule, title: String, modifier: Modifier) = Check(title, rule in rules, modifier) { settings.setBlockRule(rule, it) }

    GroupHeading("Chặn cuộc gọi, trừ người quen", above = CardGap)
    SettingsCard {
        if (rules.isNotEmpty()) NotBlockingYet(blocker, actions::allowBlocking)
        TwoChecks({ Rule(BlockRule.Strangers, "Số lạ", it) }, { Rule(BlockRule.Foreign, "Số nước ngoài", it) })
        TwoChecks({ Rule(BlockRule.Hidden, "Số ẩn", it) }, { place ->
            Row(place, verticalAlignment = Alignment.CenterVertically) {
                Rule(BlockRule.Starts, "Đầu số", Modifier.weight(1f))
                if (BlockRule.Starts in rules && !adding) IconButton("Thêm đầu số", LocalGlyphs.current.add) { adding = true }
            }
        })
        if (BlockRule.Starts in rules && (adding || starts.isNotEmpty())) {
            StartsEditor(starts, adding, onChange = settings::setBlockedStarts, onDone = { adding = false })
        }
        if (BlockRule.Strangers in rules) CheckRow("Số lạ gọi lại ngay thì reo", secondCallRings, onChange = settings::setSecondCallRings)
        CheckRow("Hiện cuộc gọi bị chặn", showBlocked, onChange = settings::setShowBlocked)
        if (showBlocked && BlockRule.Starts in rules && starts.isNotEmpty()) {
            CheckRow("Cả các đầu số bị chặn", showBlockedStarts, Modifier.padding(start = 37.dp), settings::setShowBlockedStarts)
        }
        LinkRow("Danh sách chặn của máy", onClick = actions::openBlockedNumbers)
    }
}

/** The marks do nothing, or not all they say, before the user has allowed it. */
@Composable
private fun NotBlockingYet(blocker: Blocker, onAllow: () -> Unit) {
    val title = titleOf(blocker) ?: return
    if (blocker == Blocker.Impossible) {
        BasicText(title, Modifier.padding(horizontal = CardInside, vertical = 6.dp), style = Texts.SettingDetail.copy(color = Colors.Alert))
    } else {
        val how = if (blocker == Blocker.Blind) "Bấm để cho phép xem danh bạ và các cuộc gọi." else "Bấm để chọn Easy Call làm ứng dụng chặn."
        LinkRow(title, how, isAlert = true, onClick = onAllow)
    }
}

/** The beginnings to block, each with a cross to remove it, and while [adding] a field for one more. */
@Composable
private fun StartsEditor(starts: List<String>, adding: Boolean, onChange: (List<String>) -> Unit, onDone: () -> Unit) {
    val field = remember { FocusRequester() }
    LaunchedEffect(adding) { if (adding) field.requestFocus() }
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
        onDone()
    }
    Column(
        Modifier.bringIntoViewRequester(whole).padding(start = CardInside, end = CardInside, top = 2.dp, bottom = 8.dp),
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
        if (adding) Field(
            input, "Các số đầu cần chặn", "Ví dụ 024",
            Modifier.focusRequester(field),
            keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
            filter = DigitsOnly,
            onKeyboardAction = { add() },
        ) { if (typed.isNotEmpty()) SmallButton("Thêm", onClick = ::add) }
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
        IconButton("Bỏ $start", cross, onClick = onRemove)
    }
}
