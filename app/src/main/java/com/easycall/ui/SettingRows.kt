package com.easycall.ui

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// What the pages with the settings are made of. Every row has its words on the left and one control on the right.

/** A page that can be scrolled, with [bottom] always in sight below. */
@Composable
fun Page(
    visible: Boolean,
    title: String,
    onClose: () -> Unit,
    bottom: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) = PageFrame(visible, title, onClose) {
    val scroll = rememberScrollState()
    Column(
        Modifier
            .weight(1f)
            .fadeEdges({ scroll.value }, { scroll.maxValue - scroll.value })
            .verticalScroll(scroll)
            .padding(bottom = 10.dp),
        content = content,
    )
    bottom()
}

/** What slides in over the screen below it. [end] is on the right of the title. */
@Composable
fun PageFrame(
    visible: Boolean,
    title: String,
    onClose: () -> Unit,
    end: @Composable () -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = visible, onBack = onClose)
    val focus = LocalFocusManager.current
    // Otherwise the keyboard would go on writing into a field of the page below.
    LaunchedEffect(visible) { focus.clearFocus() }
    AnimatedVisibility(
        visible,
        enter = fadeIn() + slideInHorizontally { it / 4 },
        exit = fadeOut() + slideOutHorizontally { it / 4 },
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .semantics { paneTitle = title }
                .background(Colors.Background)
                .pointerInput(Unit) {} // Keeps taps from reaching the screen underneath.
                .systemBarsPadding()
                .imePadding()
        ) {
            PageHeader(title, onClose, end)
            content()
        }
    }
}

/** From the edge of a card to what is in it. */
val CardInside = 18.dp

/** Between two cards. */
val CardGap = 10.dp

/** What belongs together, on a ground of its own. */
@Composable
fun SettingsCard(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .padding(horizontal = Sizes.Margin)
        .fillMaxWidth()
        .clip(RoundedCornerShape(Sizes.Corner))
        .background(Colors.Card)
        .padding(vertical = 1.dp),
    content = content,
)

/** Leads to another page. All of it can be touched. */
@Composable
fun LinkRow(
    title: String,
    detail: String? = null,
    isAlert: Boolean = false,
    onClick: () -> Unit,
) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val arrow = LocalGlyphs.current.next
    SettingRow(
        title, detail, isAlert = isAlert,
        modifier = Modifier
            .clickable(touches, indication = null, role = Role.Button, onClick = onClick)
            .background(if (pressed) Colors.InsetHeld else Color.Transparent),
    ) { Spacer(Modifier.size(24.dp).drawBehind { drawIcon(arrow, Colors.Hint) }) }
}

/** A number of calls, from 1 to [max], between two signs to change it. */
@Composable
fun CountRow(
    title: String,
    count: Int,
    max: Int,
    onChange: (Int) -> Unit,
) = SettingRow(title) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton("$title: bớt một", plus = false, enabled = count > 1) { onChange(count - 1) }
        BasicText(
            count.toString(),
            Modifier.widthIn(min = 30.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = Texts.Count,
        )
        StepButton("$title: thêm một", plus = true, enabled = count < max) { onChange(count + 1) }
    }
}

@Composable
private fun StepButton(label: String, plus: Boolean, enabled: Boolean, onClick: () -> Unit) = Spacer(
    Modifier
        .size(48.dp)
        .clickable(interactionSource = null, indication = Springy, enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }
        .drawBehind {
            val alpha = if (enabled) 1f else 0.3f
            val arm = 7.dp.toPx()
            val width = 2.6.dp.toPx()
            drawLine(Colors.Text, center - Offset(arm, 0f), center + Offset(arm, 0f), width, StrokeCap.Round, alpha = alpha)
            if (plus) drawLine(Colors.Text, center - Offset(0f, arm), center + Offset(0f, arm), width, StrokeCap.Round, alpha = alpha)
        }
)

/** Something that is on or off. All of it can be touched. */
@Composable
fun Check(title: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) = Row(
    modifier.toggles(on, Role.Checkbox, onChange).heightIn(min = 48.dp).padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Mark(on, Modifier.padding(end = 11.dp).size(26.dp), radius = 13.dp)
    BasicText(title, style = Texts.Setting)
}

/** The same on a row of its own. */
@Composable
fun CheckRow(title: String, on: Boolean, modifier: Modifier = Modifier, onChange: (Boolean) -> Unit) =
    Check(title, on, modifier.fillMaxWidth().padding(horizontal = CardInside), onChange)

/** Two of them side by side, or below each other if the letters are too large for that. */
@Composable
fun TwoChecks(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    val room = Modifier.fillMaxWidth().padding(horizontal = CardInside)
    if (lettersAcross() < 270) {
        Column(room) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(room, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            first(Modifier.weight(0.86f))
            second(Modifier.weight(1f))
        }
    }
}

/** What the choices are about, in front of them, or above if the letters are too large for that. */
@Composable
fun ChoiceRow(title: String, content: @Composable RowScope.() -> Unit) {
    if (lettersAcross() < 280) {
        Column(Modifier.padding(horizontal = CardInside, vertical = 4.dp), Arrangement.spacedBy(6.dp)) {
            BasicText(title, style = Texts.Setting)
            Choices(Modifier, content)
        }
    } else {
        Row(Modifier.padding(horizontal = CardInside, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BasicText(title, Modifier.width(with(LocalDensity.current) { 52.sp.toDp() }), style = Texts.Setting)
            Choices(Modifier.weight(1f), content)
        }
    }
}

/** How wide the screen is, measured in letters: the larger these are, the less. */
@Composable
fun lettersAcross(): Float {
    val density = LocalDensity.current
    return LocalWindowInfo.current.containerSize.width / density.density / density.fontScale
}

@Composable
fun Modifier.toggles(on: Boolean, role: Role, onChange: (Boolean) -> Unit): Modifier {
    val view = LocalView.current
    return toggleable(on, interactionSource = null, indication = null, role = role) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onChange(it)
    }
}

@Composable
private fun SettingRow(
    title: String,
    detail: String? = null,
    modifier: Modifier = Modifier,
    isAlert: Boolean = false,
    control: @Composable () -> Unit,
) {
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .padding(horizontal = CardInside, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            BasicText(title, style = Texts.Setting)
            if (detail != null) {
                BasicText(detail, style = if (isAlert) Texts.SettingDetail.copy(color = Colors.Alert) else Texts.SettingDetail)
            }
        }
        control()
    }
}
