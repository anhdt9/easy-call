package com.easycall

import com.easycall.data.ContactBook
import com.easycall.data.ContactItem.Heading
import com.easycall.data.ContactItem.Person
import com.easycall.data.Kept
import com.easycall.data.Photo
import com.easycall.data.Portrait
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import com.easycall.data.realName
import com.easycall.data.sectionOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactBookTest {
    private var nextId = 1L

    private fun contact(name: String?, number: String, starred: Boolean = false, photo: Photo? = null, of: String? = null) =
        StoredNumber(nextId++, name, number, starred, photo, of)

    private fun book(vararg stored: StoredNumber) = buildContactBook(stored.toList()) { it }

    private fun lines(vararg stored: StoredNumber) = book(*stored).items.map {
        when (it) {
            is Heading -> "[${it.text}]"
            is Person -> it.title
        }
    }

    @Test
    fun `favorites come first and are not repeated below`() {
        assertEquals(
            listOf("[Yêu thích]", "Bố", "Mẹ", "[A]", "An", "[L]", "Lan"),
            lines(contact("Mẹ", "01", starred = true), contact("Lan", "02"), contact("Bố", "03", starred = true), contact("An", "04")),
        )
    }

    @Test
    fun `no favorites, no favorites heading`() {
        assertEquals(listOf("[A]", "An"), lines(contact("An", "01")))
    }

    @Test
    fun `vietnamese letters are filed where people look for them`() {
        assertEquals(
            listOf("[A]", "An", "Ánh", "Ân", "[D]", "Dung", "[Đ]", "Đạt", "[E]", "Em", "[#]", "115 Cấp cứu"),
            lines(
                contact("115 Cấp cứu", "115"), contact("Em", "01"), contact("Đạt", "02"), contact("Dung", "03"),
                contact("Ân", "04"), contact("Ánh", "05"), contact("An", "06"),
            ),
        )
    }

    @Test
    fun `a contact without a name shows its number, last`() {
        val items = book(contact(null, "0912345678"), contact("Yến", "01")).items
        val nameless = items.last() as Person
        assertEquals("0912345678", nameless.title)
        assertNull(nameless.subtitle)
        assertEquals(Portrait(), nameless.portrait)
        assertEquals(Heading("#"), items[items.size - 2])
    }

    @Test
    fun `each number of a person gets its own row, the default one first`() {
        val items = book(contact("An", "0900000002"), contact("An", "0900000001")).items
        assertEquals(listOf("0900000002", "0900000001"), items.filterIsInstance<Person>().map { it.number })
    }

    @Test
    fun `the same person saved twice is one row that keeps the star and the photo`() {
        val people = book(
            contact("Mẹ", "0912 345 678"),
            contact("mẹ", "+84912345678", starred = true),
            contact("Mẹ", "0912345678", photo = Photo("content://photo", version = 7)),
        ).items
        assertEquals(Heading("Yêu thích", isFavorites = true), people[0])
        assertEquals(2, people.size)
        assertEquals(Photo("content://photo", version = 7), (people[1] as Person).portrait.photo)
    }

    @Test
    fun `keys are unique even when many rows share a name`() {
        val items = book(*Array(50) { contact("An", "09000000$it", starred = it % 2 == 0) }).items
        assertEquals(items.size, items.map { it.key }.toSet().size)
    }

    @Test
    fun `a caller is named however the call log spells the number`() {
        val book = book(contact("Mẹ", "0912 345 678"))
        assertEquals("Mẹ", book.personWith("+84912345678")?.name)
        assertNull(book.personWith("0912345679"))
    }

    /** The number that a touch calls for the one who was [kept], or why it calls nobody. */
    private fun ContactBook.called(kept: Kept) = find(kept)?.number ?: if (isUnclear(kept)) "unclear" else "gone"

    private val lanA = Kept("Lan", "0901", row = 11, contact = "A")

    private fun stored(row: Long, of: String, name: String, number: String) = StoredNumber(row, name, number, contact = of)

    @Test
    fun `of two people with one name only the chosen one is called`() {
        val a = stored(11, "A", "Lan", "0901")
        val b = stored(12, "B", "Lan", "0902")
        assertEquals("0901", book(b, a).called(lanA))
        assertEquals("a new number", "0909", book(b, a.copy(number = "0909")).called(lanA))
        assertEquals("a new name", "0901", book(b, a.copy(name = "Lan Q7")).called(lanA))
        assertEquals("deleted", "unclear", book(b).called(lanA))
        assertEquals("even if B has that name alone", "unclear", book(b.copy(name = "LAN")).called(lanA))
        assertEquals("gone", book(b.copy(name = "Lan B")).called(lanA))
    }

    @Test
    fun `both have the same number, as on a phone at home`() {
        val book = book(stored(12, "B", "Lan", "0901"), stored(11, "A", "Mẹ", "0901"))
        assertEquals("Mẹ", book.find(lanA)?.title)
        assertEquals("Lan", book.find(lanA.copy(contact = "B"))?.title)
    }

    @Test
    fun `of somebody with several numbers the chosen one is called, also after it was changed`() {
        val home = stored(10, "A", "Lan", "0801")
        val mobile = stored(11, "A", "Lan", "0901")
        assertEquals("0901", book(home, mobile).called(lanA))
        assertEquals("0909", book(home, mobile.copy(number = "0909")).called(lanA))
        assertEquals("another one is left", "0801", book(home).called(lanA))
        assertEquals("which of the two?", "unclear", book(home, mobile.copy(id = 13, number = "0808")).called(lanA))
    }

    @Test
    fun `after a sync has changed all keys the number still tells who it is`() {
        val synced = stored(31, "A2", "Lan", "+84912345678")
        assertEquals("+84912345678", book(stored(32, "B2", "Lan", "0902"), synced).called(lanA.copy(number = "0912 345 678")))
        assertEquals("Lan Q7", book(synced.copy(name = "Lan Q7")).find(lanA.copy(number = "0912345678"))?.title)
    }

    @Test
    fun `whom an older version kept is found by the number, never by the name alone`() {
        fun old(name: String, number: String) = Kept.from("$number\n$name")
        val book = book(contact("Mẹ", "0901"), contact("Mẹ", "+84912345678"), contact("Lan", "0903"))
        assertEquals("+84912345678", book.called(old("Mẹ", "0912 345 678")))
        assertEquals("Mẹ", book.find(old("Mẹ yêu", "0901"))?.title)
        assertEquals("unclear", book.called(old("Lan", "0909")))
        assertEquals("gone", book.called(old("Hoa", "0909")))
        assertEquals("gone", book().called(old("Mẹ", "0901")))
    }

    @Test
    fun `two people of one name have an identity each, all numbers of one have the same`() {
        val people = book(stored(1, "A", "Lan", "0901"), stored(2, "A", "Lan", "0902"), stored(3, "B", "Lan", "0903"))
            .items.filterIsInstance<Person>().associate { it.number to it.identity }
        assertEquals(mapOf("0901" to "A", "0902" to "A", "0903" to "B"), people)
    }

    @Test
    fun `a name that only repeats the number is no name`() {
        assertNull(realName("0276 8995 477", "0276 8995 477"))
        assertNull(realName("0912345678", "+84 912 345 678"))
        assertNull(realName("  ", "0912345678"))
        assertEquals("Anh 0912345678", realName(" Anh 0912345678 ", "0912345678"))
        assertEquals("113", realName("113", "0912345678"))
        assertEquals("❤️", realName("❤️", "0912345678"))
    }

    @Test
    fun `whoever shares a name is known by it, also with two numbers of their own`() {
        val book = book(contact("Lan", "01"), contact("LAN", "02"), contact("Mẹ", "03"), contact("Bố", "04"), contact("Bố", "05"), contact(null, "06"), contact(null, "07"))
        assertEquals(listOf("01", "02", "04", "05"), book.items.filterIsInstance<Person>().filter { it.sharesName }.map { it.number }.sorted())
        assertEquals("the same person twice", 0, book(contact("Lan", "0912345678"), contact("Lan", "+84912345678")).items.count { it is Person && it.sharesName })
    }

    @Test
    fun `names without a letter come after the others, numbers without a name last`() =
        assertEquals(listOf("[A]", "An", "[Đ]", "Đào", "[#]", "115 Cấp cứu", "0901"), lines(contact(null, "0901"), contact("115 Cấp cứu", "115"), contact("Đào", "02"), contact("An", "03")))

    @Test
    fun `an empty phone gives an empty list`() = assertTrue(book().items.isEmpty())

    @Test
    fun sections() {
        assertEquals("A", sectionOf("Ẩn"))
        assertEquals("O", sectionOf("ơi"))
        assertEquals("Đ", sectionOf("đào"))
        assertEquals("#", sectionOf("(Lan)"))
        assertEquals("#", sectionOf(null))
    }
}
