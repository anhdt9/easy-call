package com.easycall

import com.easycall.data.PeopleSearch
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {
    private val people = listOf(
        "Mẹ" to "0912345678", "Con gái Lan" to "+84987654321", "Lan" to "0900000014", "Đào" to "0900000017",
        "Bác sĩ Hùng" to "0900000005", "Mê" to "0900000020", "Phan Lan Anh" to "0900000021", "115 Cấp cứu" to "115", null to "0933222111",
    )
    private val search = PeopleSearch(
        buildContactBook(people.mapIndexed { i, (name, number) -> StoredNumber(i.toLong(), name, number) }) { it }.items,
    )

    private fun find(typed: String) = search.find(typed).map { it.title }

    @Test
    fun `everybody when nothing is typed`() {
        assertEquals(people.size, find("").size)
        assertEquals(people.size, find("  ").size)
    }

    @Test
    fun `accents and capitals may be left out`() {
        assertEquals(listOf("Đào"), find("dao"))
        assertEquals(listOf("Bác sĩ Hùng"), find("bac si hu"))
        assertEquals(listOf("Bác sĩ Hùng"), find("HUNG"))
        assertEquals(setOf("Mẹ", "Mê"), find("me").toSet())
    }

    @Test
    fun `whoever types accents means them`() {
        assertEquals("Mẹ", find("mẹ").first())
        assertEquals("Mê", find("mê").first())
        assertEquals("Mẹ", find("me\u0323").first()) // Written as two characters, as some keyboards do.
    }

    @Test
    fun `spaces may be left out, and words may come in any order`() {
        assertEquals(listOf("Con gái Lan"), find("congai"))
        assertEquals(listOf("Con gái Lan"), find("lan con"))
        assertEquals(setOf("Con gái Lan", "Lan", "Phan Lan Anh"), find("lan").toSet())
    }

    @Test
    fun `numbers are found however they are written`() {
        assertEquals(listOf("Con gái Lan"), find("0987 65"))
        assertEquals(listOf("Con gái Lan"), find("+84987"))
        assertEquals(listOf("Con gái Lan"), find("4321"))
        assertEquals(listOf("115 Cấp cứu"), find("115"))
        assertEquals(listOf("0933222111"), find("0933"))
    }

    @Test
    fun `as many as a phone can have`() {
        val many = buildContactBook(List(25_000) { StoredNumber(it.toLong(), "Người ${it % 5_000}", "09%08d".format(it)) }) { it }
        val search = PeopleSearch(many.items)
        search.prepare()
        assertEquals(25_000, search.find("").size)
        assertEquals(5, search.find("nguoi 4999").size)
        assertEquals(listOf(24_999L), search.find("0900024999").map { it.id })
    }

    @Test
    fun `nobody`() = assertEquals(emptyList<String>(), find("xyz"))
}
