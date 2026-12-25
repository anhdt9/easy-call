package com.easycall

import com.easycall.data.ContactItem.Heading
import com.easycall.data.ContactItem.Person
import com.easycall.data.Kept
import com.easycall.data.Place
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import com.easycall.data.initialsOf
import com.easycall.data.realName
import com.easycall.data.sectionOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContactBookTest {
    private var nextId = 1L

    private fun contact(name: String?, number: String, starred: Boolean = false, photo: String? = null) =
        StoredNumber(nextId++, name, number, starred, photo)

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
        assertNull(nameless.initials)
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
            contact("Mẹ", "0912345678", photo = "content://photo"),
        ).items
        assertEquals(Heading("Yêu thích", isFavorites = true), people[0])
        assertEquals(2, people.size)
        assertEquals("content://photo", (people[1] as Person).photoUri)
    }

    @Test
    fun `rows know their place in the group`() {
        val places = book(contact("An", "1"), contact("Ba", "2"), contact("Bi", "3"), contact("Bo", "4"))
            .items.filterIsInstance<Person>().map { it.place }
        assertEquals(listOf(Place.Only, Place.First, Place.Middle, Place.Last), places)
    }

    @Test
    fun `keys are unique even when many rows share a name`() {
        val items = book(*Array(50) { contact("An", "09000000$it", starred = it % 2 == 0) }).items
        assertEquals(items.size, items.map { it.key }.toSet().size)
    }

    @Test
    fun `a caller is named however the call log spells the number`() {
        val book = book(contact("Mẹ", "0912 345 678"))
        assertEquals("Mẹ", book.nameOf("+84912345678"))
        assertNull(book.nameOf("0912345679"))
    }

    private fun numberOf(name: String, number: String, vararg stored: StoredNumber) = book(*stored).find(Kept(name, number))?.number

    @Test
    fun `the number that was kept stays, also of somebody with two`() {
        assertEquals("0902", numberOf("Mẹ", "0902", contact("Mẹ", "0901"), contact("Mẹ", "0902"), contact("Lan", "0903")))
        assertEquals("+84912345678", numberOf("Mẹ", "0912 345 678", contact("Mẹ", "0901"), contact("Mẹ", "+84912345678")))
    }

    @Test
    fun `a new number is found by the name, a new name by the number`() {
        assertEquals("0909", numberOf("Mẹ", "0901", contact("Lan", "0902"), contact("Mẹ", "0909")))
        assertEquals("Mẹ yêu", book(contact("Lan", "0902"), contact("Mẹ yêu", "0901")).find(Kept("Mẹ", "0901"))?.title)
        // Her old number went to somebody else.
        assertEquals("0909", numberOf("Mẹ", "0901", contact("Quán cơm", "0901"), contact("Mẹ", "0909")))
    }

    @Test
    fun `somebody who is gone is not mixed up with others`() {
        assertNull(numberOf("Mẹ", "0901", contact("Lan", "0902")))
        assertNull(numberOf("Mẹ", "0901"))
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
    fun `an empty phone gives an empty list`() = assertTrue(book().items.isEmpty())

    @Test
    fun initials() {
        assertEquals("BT", initialsOf("Bố Tuấn"))
        assertEquals("AQ", initialsOf("A Chở Đồ Quê"))
        assertEquals("F", initialsOf("Father"))
        assertEquals("ĐZ", initialsOf("đào  (zalo)"))
        assertNull(initialsOf("❤️"))
    }

    @Test
    fun sections() {
        assertEquals("A", sectionOf("Ẩn"))
        assertEquals("O", sectionOf("ơi"))
        assertEquals("Đ", sectionOf("đào"))
        assertEquals("#", sectionOf("(Lan)"))
        assertEquals("#", sectionOf(null))
    }
}
