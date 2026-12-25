package com.easycall.data

import android.content.ContentProviderOperation
import android.content.ContentResolver
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.provider.ContactsContract.Data
import android.provider.ContactsContract.DisplayNameSources
import android.provider.ContactsContract.RawContacts
import java.text.CollationKey
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

/** One phone number from the phone's contacts; [name] is null when the contact has none. */
data class StoredNumber(
    val id: Long,
    val name: String?,
    val number: String,
    val starred: Boolean = false,
    val photoUri: String? = null,
)

/** One line of the contacts card. */
sealed interface ContactItem {
    val key: Any

    data class Heading(val text: String, val isFavorites: Boolean = false) : ContactItem {
        override val key get() = text
    }

    data class Person(
        val id: Long,
        /** The name, or the number when there is no name. */
        val title: String,
        /** The number, or null when [title] already shows it. */
        val subtitle: String?,
        val number: String,
        val initials: String?,
        val colorSeed: Int,
        val photoUri: String?,
        val place: Place,
    ) : ContactItem {
        override val key get() = id

        /** Null when the contact has none. */
        val name get() = title.takeIf { subtitle != null }
    }
}

/** Where a row sits in its rounded group. */
enum class Place { Only, First, Middle, Last }

/** Everybody in the contacts: the lines of the card, and who has which number. */
data class ContactBook(val items: List<ContactItem>) {
    private val people = items.filterIsInstance<ContactItem.Person>()
    private val byNumber = HashMap<String, ContactItem.Person>(people.size * 2).apply {
        for (person in people) putIfAbsent(phoneKey(person.number), person)
    }

    fun personWith(number: String): ContactItem.Person? = byNumber[phoneKey(number)]
    fun nameOf(number: String): String? = personWith(number)?.name
    operator fun contains(number: String): Boolean = personWith(number) != null

    /** The person counts, so somebody with a new number is found by the name. */
    fun find(kept: Kept): ContactItem.Person? {
        val sameName = people.filter { it.title == kept.name }
        return sameName.find { phoneKey(it.number) == phoneKey(kept.number) } ?: sameName.firstOrNull() ?: personWith(kept.number)
    }
}

/** What the app keeps of a person, to find them in the contacts again. */
data class Kept(val name: String, val number: String) {
    constructor(person: ContactItem.Person) : this(person.title, person.number)

    /** For somebody who is not in the contacts any more, or not yet after the phone was switched on. */
    fun asPerson(): ContactItem.Person =
        StoredNumber(id = 0, realName(name, number), number).toPerson(Place.Only, ::displayNumber)

    override fun toString() = "$number\n$name"

    companion object {
        fun from(text: String): Kept = text.split('\n', limit = 2).let { (number, name) -> Kept(name, number) }
    }
}

fun readContacts(resolver: ContentResolver): List<StoredNumber> {
    val columns = arrayOf(
        Phone._ID,
        Phone.DISPLAY_NAME_PRIMARY,
        Phone.DISPLAY_NAME_SOURCE,
        Phone.NUMBER,
        Phone.STARRED,
        Phone.PHOTO_URI,
    )
    // A person's default number comes first; the sort by name below keeps that order.
    val order = "${Phone.IS_SUPER_PRIMARY} DESC, ${Phone._ID}"
    return resolver.query(Phone.CONTENT_URI, columns, null, null, order)?.use { cursor ->
        buildList(cursor.count) {
            while (cursor.moveToNext()) {
                val number = cursor.getString(3)
                if (number.isNullOrBlank()) continue
                // Android fills in the number itself as the "name" of a nameless contact.
                val hasName = cursor.getInt(2) >= DisplayNameSources.ORGANIZATION
                add(
                    StoredNumber(
                        id = cursor.getLong(0),
                        name = if (hasName) cursor.getString(1)?.let { realName(it, number) } else null,
                        number = number,
                        starred = cursor.getInt(4) != 0,
                        photoUri = cursor.getString(5),
                    )
                )
            }
        }
    }.orEmpty()
}

/** Null when [name] is empty or only repeats the [number], as it does after [saveContact]. */
fun realName(name: String, number: String): String? =
    name.trim().takeUnless { it.isEmpty() || (it.none(Char::isLetter) && phoneKey(it) == phoneKey(number)) }

/**
 * Adds a contact whose name is the number itself, unless there is one already. No account is named,
 * so that it goes where the phone puts new contacts.
 */
fun saveContact(resolver: ContentResolver, number: String) {
    val sameNumber = "${Phone.NUMBER} = ?"
    val exists = resolver.query(Phone.CONTENT_URI, arrayOf(Phone._ID), sameNumber, arrayOf(number), null)
        ?.use { it.moveToFirst() }
    if (exists == true) return

    fun detail(type: String) = ContentProviderOperation.newInsert(Data.CONTENT_URI)
        .withValueBackReference(Data.RAW_CONTACT_ID, 0)
        .withValue(Data.MIMETYPE, type)
    val steps = arrayListOf(
        // Android refuses a contact without any value of its own.
        ContentProviderOperation.newInsert(RawContacts.CONTENT_URI).withValue(RawContacts.STARRED, 0).build(),
        // As a given name, because a full name would be cut up into first, middle and last.
        detail(StructuredName.CONTENT_ITEM_TYPE).withValue(StructuredName.GIVEN_NAME, number).build(),
        detail(Phone.CONTENT_ITEM_TYPE).withValue(Phone.NUMBER, number).withValue(Phone.TYPE, Phone.TYPE_MOBILE).build(),
    )
    resolver.applyBatch(ContactsContract.AUTHORITY, steps)
}

/** Favorites first, then everybody else under a letter, with duplicates merged. */
fun buildContactBook(stored: List<StoredNumber>, format: (String) -> String): ContactBook {
    // The same person is often saved twice, on the SIM and in Google, or as 09… and +849….
    val unique = LinkedHashMap<Pair<String?, String>, StoredNumber>()
    for (entry in stored) {
        unique.merge(entry.name?.lowercase() to phoneKey(entry.number), entry) { a, b ->
            a.copy(starred = a.starred || b.starred, photoUri = a.photoUri ?: b.photoUri)
        }
    }

    val collator = Collator.getInstance(Locale.forLanguageTag("vi"))
    val sorted = unique.values
        .map { Sortable(it, sectionOf(it.name), collator.getCollationKey(it.name ?: it.number)) }
        .sorted()
    val (favorites, others) = sorted.partition { it.entry.starred }

    val items = ArrayList<ContactItem>(sorted.size + 30)
    fun addGroup(heading: ContactItem.Heading, group: List<Sortable>) {
        items += heading
        group.forEachIndexed { i, it -> items += it.entry.toPerson(placeOf(i, group.size), format) }
    }
    if (favorites.isNotEmpty()) {
        addGroup(ContactItem.Heading("Yêu thích", isFavorites = true), favorites)
    }
    for ((section, group) in others.groupBy { it.section }) {
        addGroup(ContactItem.Heading(section), group)
    }
    return ContactBook(items)
}

private data class Sortable(
    val entry: StoredNumber,
    val section: String,
    val key: CollationKey,
) : Comparable<Sortable> {
    override fun compareTo(other: Sortable): Int =
        compareValuesBy(this, other, { it.section == OTHER_SECTION }, { it.entry.name == null }, { it.key })
}

private fun StoredNumber.toPerson(place: Place, format: (String) -> String): ContactItem.Person {
    val shown = format(number)
    return ContactItem.Person(
        id = id,
        title = name ?: shown,
        subtitle = if (name == null) null else shown,
        number = number,
        initials = name?.let(::initialsOf),
        colorSeed = (name ?: number).hashCode(),
        photoUri = photoUri,
        place = place,
    )
}

fun placeOf(index: Int, size: Int): Place = when {
    size == 1 -> Place.Only
    index == 0 -> Place.First
    index == size - 1 -> Place.Last
    else -> Place.Middle
}

private const val OTHER_SECTION = "#"
private val spaces = Regex("\\s+")

/** `Bố Tuấn` → `BT`, `A Chở Đồ Quê` → `AQ`, `Father` → `F`. Null when there is no letter to show. */
fun initialsOf(name: String): String? {
    val letters = name.split(spaces).mapNotNull { word -> word.firstOrNull(Char::isLetterOrDigit) }
    return when (letters.size) {
        0 -> null
        1 -> letters[0].uppercase()
        else -> letters.first().uppercase() + letters.last().uppercase()
    }
}

/** The letter a name is filed under: accents are dropped (`Ánh` → `A`) but `Đ` stays its own letter. */
fun sectionOf(name: String?): String {
    val first = name?.firstOrNull() ?: return OTHER_SECTION
    if (first == 'đ' || first == 'Đ') return "Đ"
    val base = Normalizer.normalize(first.toString(), Normalizer.Form.NFD)[0].uppercaseChar()
    return if (base in 'A'..'Z') base.toString() else OTHER_SECTION
}
