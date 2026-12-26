package com.easycall.data

import android.content.ContentProviderOperation
import android.content.ContentProviderOperation.newDelete
import android.content.ContentProviderOperation.newInsert
import android.content.ContentProviderOperation.newUpdate
import android.content.ContentResolver
import android.net.Uri
import android.provider.CallLog.Calls
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Contacts
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.RawContacts
import android.util.Log
import android.provider.ContactsContract.CommonDataKinds.Photo as PhotoData

/** A row of what the phone keeps about somebody. [raw] is the entry it belongs to: the one in Google, say, or on the SIM. */
data class DetailRow(val id: Long, val raw: Long, val type: String, val text: String, val account: String? = null)

/**
 * Somebody in the contacts, as they can be changed. The list shows a person once who has been saved twice with the
 * same name and number; [contacts] are all of these, because changing or removing only one would seem to do nothing.
 */
class StoredPerson(val contacts: List<String>, val name: String?, val photo: Photo?, val rows: List<DetailRow>) {
    /** Each number once, with all the rows that have it. */
    val numbers: List<List<DetailRow>> = rows.filter { it.type == Phone.CONTENT_ITEM_TYPE }.groupBy { phoneKey(it.text) }.values.toList()

    /** The phone writes to its SIM by itself, and only what is changed on its own page. */
    val isOnSim: Boolean = numbers.isNotEmpty() && numbers.flatten().all { isSim(it.account) }

    /** Where something new goes. */
    val home: Long get() = (numbers.flatten().firstOrNull { !isSim(it.account) } ?: rows.first()).raw
}

/** Whether the contacts of an account of this type are on a SIM, as with Samsung's `vnd.sec.contact.sim2`. */
fun isSim(account: String?): Boolean = account.orEmpty().lowercase().split('.', '_').any { it.trimEnd { c -> c.isDigit() } == "sim" }

/** A number on the page for changing somebody: the rows it was [stored] in, or null for a new one, and how it reads now. */
data class TypedNumber(val stored: List<DetailRow>?, val text: String)

/** Where one row of the contacts gets which values. Tests look at these instead of at Android's own operations. */
sealed interface Change {
    data class SetName(val row: Long, val name: String) : Change
    data class AddName(val raw: Long, val name: String) : Change
    data class SetNumber(val row: Long, val number: String) : Change
    data class AddNumber(val raw: Long, val number: String) : Change
    data class Remove(val row: Long) : Change
}

/** What has to be done so that [person] is called [name] and has these [numbers]. A nameless one is called like the first number. */
fun changesTo(person: StoredPerson, name: String, numbers: List<TypedNumber>, format: (String) -> String): List<Change> = buildList {
    val kept = numbers.filter { typed -> typed.text.any { it in '0'..'9' } }
    val newName = name.trim()
    if (newName.isEmpty() || newName != person.name) {
        val shown = newName.ifEmpty { format(kept.first().text) }
        val names = person.rows.filter { it.type == StructuredName.CONTENT_ITEM_TYPE }
        // Some apps keep a name of their own for the same person. That one is theirs.
        val old = names.filter { person.name == null || it.text.trim().equals(person.name, ignoreCase = true) }.ifEmpty { names }
        old.forEach { if (it.text != shown) add(Change.SetName(it.id, shown)) }
        if (old.isEmpty()) add(Change.AddName(person.home, shown))
    }
    for (rows in person.numbers) {
        val typed = kept.find { it.stored == rows }
        when {
            typed == null -> rows.forEach { add(Change.Remove(it.id)) }
            typed.text.trim() != format(rows.first().text) -> rows.forEach { add(Change.SetNumber(it.id, format(typed.text))) }
        }
    }
    kept.filter { it.stored == null }.forEach { add(Change.AddNumber(person.home, format(it.text))) }
}

/** Null when they are not in the contacts any more. */
fun readPerson(resolver: ContentResolver, person: ContactItem.Person): StoredPerson? {
    val everybody = readContacts(resolver)
    val key = phoneKey(person.number)
    val same = everybody.filter {
        it.contact != null && (it.contact == person.contact || (it.name.equals(person.name, ignoreCase = true) && phoneKey(it.number) == key))
    }
    val contacts = same.mapNotNull { it.contact }.distinct().ifEmpty { return null }
    val columns = arrayOf(Data._ID, Data.RAW_CONTACT_ID, Data.MIMETYPE, Data.DATA1, RawContacts.ACCOUNT_TYPE)
    val types = listOf(StructuredName.CONTENT_ITEM_TYPE, Phone.CONTENT_ITEM_TYPE, PhotoData.CONTENT_ITEM_TYPE)
    val wanted = "${Data.LOOKUP_KEY} IN (${contacts.joinToString { "?" }}) AND ${Data.MIMETYPE} IN (${types.joinToString { "?" }})"
    val rows = resolver.query(
        Data.CONTENT_URI, columns, wanted, (contacts + types).toTypedArray(), "${Data.IS_SUPER_PRIMARY} DESC, ${Data._ID}",
    )?.use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(DetailRow(cursor.getLong(0), cursor.getLong(1), cursor.getString(2), cursor.getString(3).orEmpty(), cursor.getString(4)))
            }
        }
    }.orEmpty()
    if (rows.isEmpty()) return null
    // The name as it is now, not as the touched row still had it.
    val now = same.find { it.id == person.id } ?: same.first()
    return StoredPerson(contacts, now.name, same.firstNotNullOfOrNull { it.photo }, rows)
}

/** Writes all of it or, when Android throws an exception, nothing. [photo] is a JPEG, or null to leave things as they are. */
fun changePerson(resolver: ContentResolver, person: StoredPerson, name: String, numbers: List<TypedNumber>, photo: ByteArray?) {
    val steps = changesTo(person, name, numbers, ::displayNumber).mapTo(ArrayList()) { change ->
        when (change) {
            is Change.SetName -> newUpdate(Data.CONTENT_URI).row(change.row).name(change.name)
            is Change.AddName -> newInsert(Data.CONTENT_URI).withValue(Data.RAW_CONTACT_ID, change.raw).type(StructuredName.CONTENT_ITEM_TYPE).name(change.name)
            is Change.SetNumber -> newUpdate(Data.CONTENT_URI).row(change.row).withValue(Phone.NUMBER, change.number)
            is Change.AddNumber -> newInsert(Data.CONTENT_URI).withValue(Data.RAW_CONTACT_ID, change.raw).number(change.number)
            is Change.Remove -> newDelete(Data.CONTENT_URI).row(change.row)
        }.build()
    }
    if (photo != null) {
        val old = person.rows.find { it.type == PhotoData.CONTENT_ITEM_TYPE && it.raw == person.home }
        val step = if (old != null) newUpdate(Data.CONTENT_URI).row(old.id) else newInsert(Data.CONTENT_URI).withValue(Data.RAW_CONTACT_ID, person.home).type(PhotoData.CONTENT_ITEM_TYPE)
        steps += step.photo(photo).build()
    }
    if (steps.isNotEmpty()) resolver.applyBatch(ContactsContract.AUTHORITY, steps)
}

/**
 * Adds somebody to the contacts in Google, if there are any, so that they are still there on the next phone.
 * Otherwise no account is named, and they go where the phone puts new contacts.
 */
fun addPerson(resolver: ContentResolver, name: String, numbers: List<String>, photo: ByteArray? = null) {
    val google = mostUsed(readGoogleAccounts(resolver))
    try {
        addPerson(resolver, google, name, numbers, photo)
    } catch (refused: RuntimeException) {
        if (google == null) throw refused
        Log.w("EasyCall", "Could not save to Google", refused) // The account may have just been removed.
        addPerson(resolver, null, name, numbers, photo)
    }
}

/** The account of every contact that is kept in Google. */
private fun readGoogleAccounts(resolver: ContentResolver): List<String> {
    val wanted = "${RawContacts.ACCOUNT_TYPE} = ? AND ${RawContacts.DELETED} = 0 AND ${RawContacts.DATA_SET} IS NULL"
    return resolver.query(RawContacts.CONTENT_URI, arrayOf(RawContacts.ACCOUNT_NAME), wanted, arrayOf(GOOGLE), null)?.use { cursor ->
        buildList { while (cursor.moveToNext()) cursor.getString(0)?.let(::add) }
    }.orEmpty()
}

private const val GOOGLE = "com.google"

/** The one that comes up most often, or null. */
fun mostUsed(accounts: List<String>): String? = accounts.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key

private fun addPerson(resolver: ContentResolver, google: String?, name: String, numbers: List<String>, photo: ByteArray?) {
    val written = numbers.filter { number -> number.any { it in '0'..'9' } }.map(::displayNumber)
    fun detail() = newInsert(Data.CONTENT_URI).withValueBackReference(Data.RAW_CONTACT_ID, 0)
    val steps = arrayListOf(
        // Android refuses a contact without any value of its own.
        newInsert(RawContacts.CONTENT_URI).withValue(RawContacts.STARRED, 0)
            .withValue(RawContacts.ACCOUNT_NAME, google)
            .withValue(RawContacts.ACCOUNT_TYPE, google?.let { GOOGLE })
            .build(),
        detail().type(StructuredName.CONTENT_ITEM_TYPE).name(name.trim().ifEmpty { written.first() }).build(),
    )
    written.mapTo(steps) { detail().number(it).build() }
    if (photo != null) steps += detail().type(PhotoData.CONTENT_ITEM_TYPE).photo(photo).build()
    resolver.applyBatch(ContactsContract.AUTHORITY, steps)
}

fun removePerson(resolver: ContentResolver, person: StoredPerson) {
    for (contact in person.contacts) resolver.delete(Uri.withAppendedPath(Contacts.CONTENT_LOOKUP_URI, contact), null, null)
}

fun removeCalls(resolver: ContentResolver, ids: Collection<Long>) {
    for (some in ids.chunked(500)) resolver.delete(Calls.CONTENT_URI, "${Calls._ID} IN (${some.joinToString()})", null)
}

private fun ContentProviderOperation.Builder.row(id: Long) = withSelection("${Data._ID} = ?", arrayOf(id.toString()))

private fun ContentProviderOperation.Builder.type(type: String) = withValue(Data.MIMETYPE, type)

/** As a given name, because Android would cut a full name up into first, middle and last, and put it together differently. */
private fun ContentProviderOperation.Builder.name(name: String) = withValue(StructuredName.GIVEN_NAME, name)
    .withValue(StructuredName.PREFIX, null)
    .withValue(StructuredName.MIDDLE_NAME, null)
    .withValue(StructuredName.FAMILY_NAME, null)
    .withValue(StructuredName.SUFFIX, null)

private fun ContentProviderOperation.Builder.number(number: String) =
    type(Phone.CONTENT_ITEM_TYPE).withValue(Phone.NUMBER, number).withValue(Phone.TYPE, Phone.TYPE_MOBILE)

/** Ahead of the photos that other apps have for the same person. */
private fun ContentProviderOperation.Builder.photo(jpeg: ByteArray) =
    withValue(PhotoData.PHOTO, jpeg).withValue(Data.IS_PRIMARY, 1).withValue(Data.IS_SUPER_PRIMARY, 1)
