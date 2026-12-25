package com.easycall.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.easycall.data.ContactItem.Person
import com.easycall.data.DetailRow
import com.easycall.data.Photo
import com.easycall.data.Portrait
import com.easycall.data.StoredPerson
import com.easycall.data.TypedNumber
import com.easycall.data.displayNumber
import com.easycall.data.displayTyped
import com.easycall.data.portraitOf

/** What has been typed about [person] so far, or about somebody new when that is null. */
@Stable
class Editing(val person: StoredPerson?, name: String, number: String = "") {
    class Number(val stored: List<DetailRow>?, text: String) {
        val text = TextFieldState(text)
    }

    val name = TextFieldState(name)
    val numbers = mutableStateListOf<Number>().apply {
        if (person == null) add(Number(null, displayTyped(number))) else person.numbers.mapTo(this) { Number(it, displayNumber(it.first().text)) }
        if (isEmpty()) add(Number(null, ""))
    }

    /** A picture that has been chosen just now. */
    var photo by mutableStateOf<Uri?>(null)
    var lacksNumber by mutableStateOf(false)
    var isBusy = false
    private val before = typed

    val typedNumbers: List<TypedNumber> get() = numbers.map { TypedNumber(it.stored, it.text.text.toString()) }
    private val typed get() = name.text.toString().trim() to typedNumbers.filter { it.text.isNotBlank() }
    val isChanged: Boolean get() = typed != before || photo != null
}

/** The page for changing somebody, or for adding them. */
@Composable
fun PersonEditor(
    editing: Editing?,
    ownerOf: (String) -> Person?,
    onPhoto: () -> Unit,
    onSave: () -> Unit,
    onRemove: () -> Unit,
    onClose: () -> Unit,
) {
    val shown = lastOf(editing)
    Page(
        editing != null, if (shown?.person == null) "Thêm người mới" else "Sửa liên lạc", onClose,
        bottom = { Column(Modifier.padding(horizontal = Sizes.Margin, vertical = 10.dp)) { WideButton("Lưu", onClick = onSave) } },
    ) {
        if (shown != null) key(shown) {
            Picture(shown, onPhoto)
            NameField(shown)
            NumberFields(shown, ownerOf)
            if (shown.person != null) Column(Modifier.padding(start = Sizes.Margin, end = Sizes.Margin, top = 26.dp)) {
                PlainButton("Xoá khỏi danh bạ", LocalGlyphs.current.trash, Colors.Card, Colors.Alert, onRemove)
            }
        }
    }
}

@Composable
private fun Picture(editing: Editing, onPhoto: () -> Unit) {
    val name = editing.name.text.toString()
    val photo = editing.photo?.let { Photo(it.toString(), version = 0) } ?: editing.person?.photo
    val portrait = if (name.isBlank()) Portrait(photo) else portraitOf(name, photo)
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
        Avatar(portrait, size = 88.dp)
        SmallButton(if (photo == null) "Chọn ảnh" else "Đổi ảnh", isMain = false, onPhoto)
    }
}

@Composable
private fun NameField(editing: Editing) {
    val focus = remember { FocusRequester() }
    GroupHeading("Tên")
    Field(
        editing.name, "Tên", "Ví dụ: Con gái Lan",
        Modifier.padding(horizontal = Sizes.Margin).focusRequester(focus),
        keyboard = KeyboardOptions(KeyboardCapitalization.Words, imeAction = ImeAction.Next),
    )
    // Whoever is changed may only need another number or picture.
    LaunchedEffect(Unit) { if (editing.person == null) focus.requestFocus() }
}

@Composable
private fun NumberFields(editing: Editing, ownerOf: (String) -> Person?) {
    val glyphs = LocalGlyphs.current
    GroupHeading("Số điện thoại")
    Column(Modifier.padding(horizontal = Sizes.Margin), Arrangement.spacedBy(8.dp)) {
        for (number in editing.numbers) key(number) {
            val typed = number.text.text.toString()
            Field(
                number.text, "Số điện thoại", "Ví dụ: 0912 345 678",
                keyboard = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                filter = NumbersOnly,
            ) {
                if (editing.numbers.size > 1) IconButton("Bỏ số $typed", glyphs.remove) { editing.numbers -= number }
            }
            val owner = if (typed.count(Char::isDigit) < 3) null else ownerOf(typed)
            if (owner != null && owner.contact !in editing.person?.contacts.orEmpty()) Remark("Số này đã có trong danh bạ: ${owner.title}")
        }
        if (editing.lacksNumber && editing.typedNumbers.none { it.text.any(Char::isDigit) }) Remark("Cần có số điện thoại", isAlert = true)
        if (editing.numbers.none { it.text.text.isBlank() }) {
            PlainButton("Thêm số khác", glyphs.add, Colors.Card) { editing.numbers += Editing.Number(null, "") }
        }
    }
}

@Composable
private fun Remark(text: String, isAlert: Boolean = false) = BasicText(
    text,
    Modifier.padding(horizontal = 8.dp).semantics { liveRegion = LiveRegionMode.Polite },
    style = if (isAlert) Texts.Detail.copy(color = Colors.Alert) else Texts.Detail,
)

/** Keeps what belongs to a phone number, whatever is typed or pasted. */
private object NumbersOnly : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        val typed = asCharSequence()
        val kept = typed.filter { it in '0'..'9' || it in "+*# " }.take(30)
        if (kept.length != typed.length) replace(0, length, kept)
    }
}
