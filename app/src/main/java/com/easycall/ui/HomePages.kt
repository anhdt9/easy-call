package com.easycall.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.easycall.HomeData
import com.easycall.Part
import com.easycall.data.ContactItem
import com.easycall.data.ContactItem.Person
import com.easycall.data.RecentCall
import com.easycall.phoneCaller
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Which page lies over the lists: all calls, the search, and above both somebody who is being changed. */
@Stable
class Pages(
    private val data: HomeData,
    private val actions: HomeActions,
    private val scope: CoroutineScope,
    private val context: Context,
) {
    var history by mutableStateOf(false)
    var search by mutableStateOf(false)
    var editing by mutableStateOf<Editing?>(null)
        private set
    var question by mutableStateOf<Question?>(null)

    /** All but somebody who is being changed: choosing a picture may take a while. */
    fun closeLists() {
        history = false
        search = false
        if (editing == null) question = null
    }

    fun add(name: String = "", number: String = "") =
        actions.whenMayWrite(null, number) { editing = Editing(null, name, number) }

    fun change(person: Person) = actions.whenMayWrite(person, person.number) {
        scope.launch {
            val stored = data.read(person)
            when {
                stored == null -> say("Chưa mở được liên lạc này")
                stored.isOnSim -> actions.openPhonePage(person, person.number)
                else -> editing = Editing(stored, stored.name.orEmpty())
            }
        }
    }

    fun save() {
        val now = editing ?: return
        val numbers = now.typedNumbers.filter { it.text.any(Char::isDigit) }
        now.lacksNumber = numbers.isEmpty()
        if (now.lacksNumber || now.isBusy) return
        now.finish("Đã lưu", "Chưa lưu được, bạn thử lại nhé") { data.save(now.person, now.name.text.toString(), numbers, now.photo) }
    }

    fun askToRemove() {
        val now = editing ?: return
        val person = now.person ?: return
        val who = person.name ?: now.numbers.first().text.text.toString()
        val detail = if (person.numbers.size > 1) "Cả ${person.numbers.size} số của người này sẽ mất." else "Số của người này sẽ mất khỏi danh bạ."
        question = Question("Xoá $who?", detail, yes = "Xoá", no = "Không xoá", isAlert = true) {
            if (!now.isBusy) now.finish("Đã xoá $who", "Chưa xoá được, bạn thử lại nhé") { data.remove(person) }
        }
    }

    /** Leaves the page, but does not lose what has been typed. */
    fun leaveEditing() {
        val now = editing ?: return
        if (!now.isChanged) {
            editing = null
            return
        }
        question = Question("Lưu lại chứ?", "Bạn đã sửa nhưng chưa lưu.", yes = "Lưu", no = "Không lưu", isAlert = false, onNo = { editing = null }) { save() }
    }

    /** The calls that are being removed. They leave the page at once, not only when the phone is done with it. */
    var removed by mutableStateOf(emptySet<Long>())
        private set
    private var lastRemoval = 0L

    /** Without a question. The next call moves up under the finger, so the second tap of two must not count. */
    fun remove(call: RecentCall) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRemoval < 500) return
        lastRemoval = now
        remove(setOf(call.id))
    }

    fun askToRemove(calls: Set<Long>) {
        question = Question("Xoá ${calls.size} cuộc gọi?", "Xoá rồi thì không lấy lại được.", yes = "Xoá", no = "Không xoá", isAlert = true) { remove(calls) }
    }

    private fun remove(calls: Set<Long>) = actions.whenMayRemoveCalls {
        removed += calls
        scope.launch {
            if (data.removeCalls(calls)) return@launch
            removed -= calls
            say("Chưa xoá được, bạn thử lại nhé")
        }
    }

    private fun Editing.finish(done: String, failed: String, work: suspend () -> Boolean) {
        isBusy = true
        scope.launch {
            val worked = work()
            isBusy = false
            say(if (worked) done else failed)
            if (worked && editing === this@finish) editing = null
        }
    }

    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

@Composable
fun rememberPages(data: HomeData, actions: HomeActions): Pages {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    return remember(data, actions) { Pages(data, actions, scope, context) }
}

@Composable
fun HomePages(pages: Pages, data: HomeData, contacts: Part<List<ContactItem>>, actions: HomeActions) {
    val caller = LocalContext.current.phoneCaller
    val pictures = rememberLauncherForActivityResult(PickVisualMedia()) { if (it != null) pages.editing?.photo = it }
    HistoryPage(
        pages.history, data, pages.removed,
        onCall = { call -> call.number?.let { caller.call(it, call.account) } },
        onSave = { call -> pages.add(number = call.number.orEmpty()) },
        onRemove = { pages.remove(it) },
        onRemoveAll = pages::askToRemove,
        onAllow = actions::allowCallLog,
        onClose = { pages.history = false },
    )
    SearchPage(
        pages.search, contacts,
        onCall = { caller.call(it.number, account = null) },
        onEdit = pages::change,
        onAdd = { typed -> if (typed.any(Char::isLetter)) pages.add(name = typed.trim()) else pages.add(number = typed.trim()) },
        onAllow = actions::allowContacts,
        onClose = { pages.search = false },
    )
    PersonEditor(
        pages.editing, data::personWith,
        onPhoto = { if (!pictures.choose()) pages.say("Máy này không mở được kho ảnh") },
        onSave = pages::save,
        onRemove = { pages.askToRemove() },
        onClose = pages::leaveEditing,
    )
    QuestionSheet(pages.question) { pages.question = null }
}

private fun ManagedActivityResultLauncher<PickVisualMediaRequest, Uri?>.choose(): Boolean = try {
    launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
    true
} catch (_: ActivityNotFoundException) {
    false
}
