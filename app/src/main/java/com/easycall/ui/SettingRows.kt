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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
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
import androidx.compose.ui.unit.dp

// What the pages with the settings are made of. Every row has its words on the left and one control on the right.

/** From the edge of a card to the words or the picture in it. */
val SETTING_START = 18.dp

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
            .padding(bottom = 28.dp),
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

@Composable
fun Card(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier
        .padding(horizontal = Sizes.Margin)
        .fillMaxWidth()
        .clip(RoundedCornerShape(Sizes.CardCorner)) // For the row that is held down.
        .background(Colors.Card),
    content = content,
)

/** The picture in front of a setting. */
@Composable
fun IconTile(icon: ImageBitmap) = Spacer(
    Modifier
        .size(40.dp)
        .background(Colors.Quiet, RoundedCornerShape(40.dp * CORNER))
        .drawBehind { drawIcon(icon, Colors.OnQuiet) }
)

/** Leads to another page. All of it can be touched. */
@Composable
fun LinkRow(
    icon: ImageBitmap?,
    title: String,
    detail: String,
    hasLine: Boolean = true,
    isAlert: Boolean = false,
    onClick: () -> Unit,
) {
    val touches = remember { MutableInteractionSource() }
    val pressed by touches.collectIsPressedAsState()
    val arrow = LocalGlyphs.current.next
    SettingRow(
        icon, title, detail, hasLine, isAlert = isAlert,
        modifier = Modifier
            .clickable(touches, indication = null, role = Role.Button, onClick = onClick)
            .background(if (pressed) Colors.InsetHeld else Color.Transparent),
    ) { Spacer(Modifier.size(24.dp).drawBehind { drawIcon(arrow, Colors.Hint) }) }
}

/** A number of calls, from 1 to [max], between two signs to change it. */
@Composable
fun CountRow(
    icon: ImageBitmap,
    title: String,
    count: Int,
    max: Int,
    detail: String? = null,
    hasLine: Boolean = true,
    onChange: (Int) -> Unit,
) = SettingRow(icon, title, detail, hasLine) {
    Row(
        Modifier.background(Colors.Inset, RoundedCornerShape(18.dp)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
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

@Composable
fun SwitchRow(
    icon: ImageBitmap?,
    title: String,
    on: Boolean,
    detail: String? = null,
    hasLine: Boolean = true,
    onChange: (Boolean) -> Unit,
) = SettingRow(icon, title, detail, hasLine, modifier = Modifier.toggles(on, onChange = onChange)) { Switch(on) }

/** Belongs to the switch above it, and is there only while that one is on. */
@Composable
fun SubSwitchRow(title: String, on: Boolean, detail: String? = null, onChange: (Boolean) -> Unit) = SettingRow(
    null, title, detail, hasLine = false,
    modifier = Modifier
        .toggles(on, onChange = onChange)
        .drawBehind {
            val x = SETTING_START.toPx() + 1.5.dp.toPx()
            val end = 12.dp.toPx()
            drawLine(Colors.Accent.bright, Offset(x, end), Offset(x, size.height - end), 3.dp.toPx(), StrokeCap.Round)
        }
        .padding(start = 16.dp),
) { Switch(on) }

@Composable
fun Modifier.toggles(on: Boolean, role: Role = Role.Switch, onChange: (Boolean) -> Unit): Modifier {
    val view = LocalView.current
    return toggleable(on, interactionSource = null, indication = null, role = role) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
        onChange(it)
    }
}

@Composable
private fun Switch(on: Boolean) {
    val place = animateFloatAsState(if (on) 1f else 0f, spring(dampingRatio = 0.65f, stiffness = 700f))
    Spacer(
        Modifier.size(54.dp, 32.dp).drawBehind {
            val radius = size.height / 2
            val part = place.value.coerceIn(0f, 1f)
            drawRoundRect(lerp(Colors.SwitchOff, Colors.Accent.deep, part), cornerRadius = CornerRadius(radius))
            val x = radius + (size.width - 2 * radius) * place.value
            drawCircle(Color.White, radius - 4.dp.toPx(), Offset(x.coerceIn(radius - 2.dp.toPx(), size.width - radius + 2.dp.toPx()), radius))
        }
    )
}

/** [icon] is left out where the letters are so large that they need its room. The line above begins where the words do. */
@Composable
private fun SettingRow(
    icon: ImageBitmap?,
    title: String,
    detail: String?,
    hasLine: Boolean,
    modifier: Modifier = Modifier,
    isAlert: Boolean = false,
    control: @Composable () -> Unit,
) {
    val hasIcon = icon != null && LocalDensity.current.fontScale < 1.4f
    Row(
        Modifier
            .drawBehind { if (hasLine) drawTopLine(if (hasIcon) SETTING_START + 54.dp else SETTING_START, SETTING_START) }
            .then(modifier)
            .fillMaxWidth()
            .heightIn(min = 68.dp)
            .padding(horizontal = SETTING_START, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (hasIcon) {
            IconTile(icon)
            Spacer(Modifier.size(14.dp))
        }
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            BasicText(title, style = Texts.Setting)
            if (detail != null) {
                BasicText(detail, style = if (isAlert) Texts.SettingDetail.copy(color = Colors.Alert) else Texts.SettingDetail)
            }
        }
        control()
    }
}
