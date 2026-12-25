package com.easycall

import com.easycall.data.Change
import com.easycall.data.DetailRow
import com.easycall.data.StoredPerson
import com.easycall.data.TypedNumber
import com.easycall.data.changesTo
import com.easycall.data.isSim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditingTest {
    private val nameType = "vnd.android.cursor.item/name"
    private val phoneType = "vnd.android.cursor.item/phone_v2"

    private fun name(id: Long, text: String, raw: Long = 1) = DetailRow(id, raw, nameType, text)
    private fun phone(id: Long, text: String, raw: Long = 1, account: String? = null) = DetailRow(id, raw, phoneType, text, account)
    private fun person(name: String?, vararg rows: DetailRow) = StoredPerson(listOf("key"), name, null, rows.toList())
    private fun StoredPerson.typed() = numbers.map { TypedNumber(it, it.first().text) }
    private fun changes(person: StoredPerson, name: String, numbers: List<TypedNumber> = person.typed()) = changesTo(person, name, numbers) { it.trim() }

    private val lan = person("Lan", name(1, "Lan"), phone(2, "0911"), phone(3, "0922"))

    @Test
    fun `nothing changed, nothing written`() = assertEquals(emptyList<Change>(), changes(lan, " Lan "))

    @Test
    fun `a new name goes wherever the old one was`() {
        val twice = person("Lan", name(1, "Lan"), phone(2, "0911"), name(3, "lan", raw = 2), phone(4, "+84911", raw = 2), name(5, "Zalo Lan", raw = 3))
        assertEquals(listOf(Change.SetName(1, "Con gái Lan"), Change.SetName(3, "Con gái Lan")), changes(twice, "Con gái Lan"))
    }

    @Test
    fun `somebody without a name gets one`() {
        val asNumber = person(null, name(1, "0911"), phone(2, "0911"))
        assertEquals(listOf(Change.SetName(1, "Mẹ")), changes(asNumber, "Mẹ"))
        assertEquals(listOf(Change.AddName(1, "Mẹ")), changes(person(null, phone(2, "0911")), "Mẹ"))
    }

    @Test
    fun `without a name they are called like the number, also like a new one`() {
        assertEquals(listOf(Change.SetName(1, "0911")), changes(lan, ""))
        val asNumber = person(null, name(1, "0911"), phone(2, "0911"))
        assertEquals(emptyList<Change>(), changes(asNumber, ""))
        val changed = listOf(TypedNumber(asNumber.numbers[0], "0933"))
        assertEquals(listOf(Change.SetName(1, "0933"), Change.SetNumber(2, "0933")), changes(asNumber, "", changed))
    }

    @Test
    fun `numbers are changed, removed and added`() {
        val (first, second) = lan.numbers
        assertEquals(listOf(Change.SetNumber(2, "0933")), changes(lan, "Lan", listOf(TypedNumber(first, "0933"), TypedNumber(second, "0922"))))
        assertEquals(listOf(Change.Remove(2)), changes(lan, "Lan", listOf(TypedNumber(second, "0922"))))
        assertEquals(listOf(Change.Remove(2)), changes(lan, "Lan", listOf(TypedNumber(first, " "), TypedNumber(second, "0922"))))
        assertEquals(listOf(Change.AddNumber(1, "0944")), changes(lan, "Lan", lan.typed() + TypedNumber(null, "0944") + TypedNumber(null, "")))
    }

    @Test
    fun `the same number in two places is one, and changes in both`() {
        val twice = person("Lan", name(1, "Lan"), phone(2, "0911000111"), phone(3, "+84911000111", raw = 2))
        assertEquals(1, twice.numbers.size)
        val changed = listOf(TypedNumber(twice.numbers[0], "0933"))
        assertEquals(listOf(Change.SetNumber(2, "0933"), Change.SetNumber(3, "0933")), changes(twice, "Lan", changed))
    }

    @Test
    fun `who is only on the SIM`() {
        assertTrue(isSim("vnd.sec.contact.sim2"))
        assertTrue(isSim("com.android.contacts.sim"))
        assertFalse(isSim("com.google"))
        assertFalse(isSim("com.simple.contacts"))
        assertFalse(isSim(null))
        assertTrue(person("Lan", phone(1, "0911", account = "vnd.sec.contact.sim")).isOnSim)
        val both = person("Lan", phone(1, "0911", account = "vnd.sec.contact.sim"), phone(2, "0911", raw = 2, account = "com.google"))
        assertFalse(both.isOnSim)
        assertEquals(2, both.home)
    }
}
