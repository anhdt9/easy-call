package com.easycall.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

// Where something is typed, and the questions before something is lost.

/** One line to type in. [hint] stands there while it is empty, [end] behind it. */
@Composable
fun Field(
    text: TextFieldState,
    label: String,
    hint: String,
    modifier: Modifier = Modifier,
    color: Color = Colors.Card,
    keyboard: KeyboardOptions = KeyboardOptions.Default,
    filter: InputTransformation? = null,
    icon: ImageBitmap? = null,
    onKeyboardAction: KeyboardActionHandler? = null,
    end: @Composable () -> Unit = {},
) = BasicTextField(
    text,
    modifier.fillMaxWidth().semantics { contentDescription = label },
    inputTransformation = filter,
    textStyle = Texts.Setting,
    keyboardOptions = keyboard,
    onKeyboardAction = onKeyboardAction,
    lineLimits = TextFieldLineLimits.SingleLine,
    cursorBrush = SolidColor(Colors.Text),
    decorator = { field ->
        Row(
            Modifier
                .heightIn(min = 54.dp)
                .background(color, RoundedCornerShape(18.dp))
                .padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Spacer(Modifier.padding(end = 10.dp).size(24.dp).drawBehind { drawIcon(icon, Colors.Hint) })
            Box(Modifier.weight(1f)) {
                if (text.text.isEmpty()) BasicText(hint, style = Texts.Setting.copy(color = Colors.Hint), maxLines = 1)
                field()
            }
            end()
        }
    },
)

/** An icon without anything behind it, for within a card or a field. */
@Composable
fun IconButton(label: String, icon: ImageBitmap, color: Color = Colors.Dim, onClick: () -> Unit) = Spacer(
    Modifier
        .size(48.dp)
        .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = label }
        .drawBehind { drawIcon(icon, color) }
)

/** Quiet, unless it [isMain], which is what the page is for. */
@Composable
fun SmallButton(text: String, isMain: Boolean = true, onClick: () -> Unit) = Box(
    Modifier
        .heightIn(min = 46.dp)
        .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
        .then(if (isMain) Modifier.blend(Colors.Accent, corner = 15.dp) else Modifier.background(Colors.Card, RoundedCornerShape(15.dp)))
        .padding(horizontal = 18.dp),
    Alignment.Center,
) { BasicText(text, style = Texts.Button.copy(color = if (isMain) Color.White else Colors.Text, fontSize = Texts.Setting.fontSize)) }

/** Asked before something is lost. Going back answers nothing. */
class Question(
    val title: String,
    val detail: String?,
    val yes: String,
    val no: String,
    /** Whether [yes] is what cannot be undone. */
    val isAlert: Boolean,
    val onNo: () -> Unit = {},
    val onYes: () -> Unit,
)

/** The two answers are far apart in color, and as wide as the screen. */
@Composable
fun QuestionSheet(question: Question?, onClose: () -> Unit) {
    val shown = lastOf(question)
    val focus = LocalFocusManager.current
    LaunchedEffect(question) { if (question != null) focus.clearFocus() } // The keyboard would cover the answers.
    BackHandler(enabled = question != null, onBack = onClose)
    AnimatedVisibility(question != null, enter = fadeIn(), exit = fadeOut()) {
        Box(
            Modifier
                .fillMaxSize()
                .semantics { paneTitle = shown?.title.orEmpty() } // As large as the screen, so that nothing below is read out.
                .background(Colors.Shade)
                .pointerInput(Unit) { detectTapGestures { onClose() } },
            Alignment.BottomCenter,
        ) {
            if (shown != null) Column(
                Modifier
                    .animateEnterExit(enter = slideInVertically { it / 3 }, exit = slideOutVertically { it / 3 })
                    .systemBarsPadding()
                    .padding(Sizes.Margin)
                    .fillMaxWidth()
                    .background(Colors.Sheet, RoundedCornerShape(Sizes.CardCorner))
                    .pointerInput(Unit) { detectTapGestures {} } // Beside the buttons is not an answer.
                    .padding(20.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                BasicText(shown.title, style = Texts.Section)
                if (shown.detail != null) BasicText(shown.detail, style = Texts.Body.copy(color = Colors.Dim))
                WideButton(shown.yes, if (shown.isAlert) Colors.NewestMissed else Colors.Accent) { onClose(); shown.onYes() }
                PlainButton(shown.no) { onClose(); shown.onNo() }
            }
        }
    }
}

/** Full width as well, but quiet. */
@Composable
fun PlainButton(text: String, icon: ImageBitmap? = null, surface: Color = Colors.Inset, ink: Color = Colors.Text, onClick: () -> Unit) = Row(
    Modifier
        .fillMaxWidth()
        .clickable(interactionSource = null, indication = Springy, role = Role.Button, onClick = onClick)
        .background(surface, RoundedCornerShape(22.dp))
        .padding(horizontal = 16.dp, vertical = 16.dp),
    Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    Alignment.CenterVertically,
) {
    if (icon != null) Spacer(Modifier.size(26.dp).drawBehind { drawIcon(icon, ink) })
    BasicText(text, style = Texts.Button.copy(color = ink))
}
