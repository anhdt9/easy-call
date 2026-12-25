package com.easycall

import com.easycall.data.ContactBook
import com.easycall.data.Kept
import com.easycall.data.OftenCalled
import com.easycall.data.StoredNumber
import com.easycall.data.Talk
import com.easycall.data.buildContactBook
import com.easycall.data.mostCalled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OftenCalledTest {
    private val now = 1_800_000_000_000L
    private val day = 24 * 60 * 60 * 1000L

    private val mother = "Mẹ" to "0900000001"
    private val father = "Bố" to "0900000002"
    private val lan = "Lan" to "0900000003"

    private fun contacts(vararg people: Pair<String?, String>): ContactBook =
        buildContactBook(people.mapIndexed { i, (name, number) -> StoredNumber(i + 1L, name, number) }) { it }

    /** Calls to that number, each a day apart, the newest that many [daysAgo]. */
    private fun calls(number: String, times: Int, daysAgo: Int = 1) = List(times) { Talk(number, now - (daysAgo + it) * day) }

    private fun ranking(contacts: ContactBook, vararg calls: List<Talk>) = mostCalled(calls.asList().flatten().shuffled(), contacts, now)

    private fun names(contacts: ContactBook, vararg calls: List<Talk>) = ranking(contacts, *calls).map { it.title }

    private fun order(vararg people: Pair<String, String>) = people.map { (name, number) -> Kept(name, number) }

    /** Ten people called `1` to `10`, in that order. */
    private val ten = Array(10) { "Người ${it + 1}" to "09000000${10 + it}" }

    private fun shown(order: List<Kept>, contacts: ContactBook, someMayBeMissing: Boolean = false) =
        OftenCalled.inPlaces(order, contacts, someMayBeMissing).map { it.title.removePrefix("Người ") }

    @Test
    fun `who has more calls comes first, however the number is spelled`() {
        val calls = arrayOf(calls("0900000001", 2), calls("+84900000001", 2), calls("0900 000 002", 3), calls("0900000003", 5))
        assertEquals(listOf("Lan", "Mẹ", "Bố"), names(contacts(mother, father, lan), *calls))
    }

    @Test
    fun `strangers do not count, a contact without a name does`() {
        val contacts = contacts(mother, null to "0900000009")
        assertEquals(listOf("0900000009", "Mẹ"), names(contacts, calls("0911222333", 9), calls("0900000009", 2), calls("0900000001", 1)))
    }

    @Test
    fun `somebody with two numbers is one person, with the one used most`() {
        val contacts = contacts(mother, "mẹ" to "0900000011", father)
        val people = ranking(contacts, calls("0900000001", 2), calls("0900000011", 3), calls("0900000002", 4))
        assertEquals(listOf("0900000011", "0900000002"), people.map { it.number })
    }

    @Test
    fun `what is long ago only decides between equals`() {
        val contacts = contacts(mother, father, lan, "Hoa" to "0900000004")
        val calls = arrayOf(
            calls("0900000001", 50, daysAgo = 91), calls("0900000002", 2),
            calls("0900000003", 2), calls("0900000003", 1, daysAgo = 200), calls("0900000004", 9, daysAgo = 91),
        )
        assertEquals(listOf("Lan", "Bố", "Mẹ", "Hoa"), names(contacts, *calls))
    }

    @Test
    fun `with as many calls the latest one decides`() {
        val calls = arrayOf(calls("0900000001", 2, daysAgo = 5), calls("0900000002", 2, daysAgo = 1), calls("0900000003", 2, daysAgo = 9))
        assertEquals(listOf("Bố", "Mẹ", "Lan"), names(contacts(mother, father, lan), *calls))
    }

    @Test
    fun `a week lasts seven days, unless the clock was wrong`() {
        for (today in 100L..106L) assertFalse("$today", OftenCalled.isWeekOver(since = 100, today))
        for (today in listOf(107L, 200L, 99L, 0L)) assertTrue("$today", OftenCalled.isWeekOver(since = 100, today))
    }

    @Test
    fun `eight are shown`() {
        assertEquals((1..8).map { "$it" }, shown(order(*ten), contacts(*ten)))
        assertEquals(listOf("1", "2", "3"), shown(order(*ten).take(3), contacts(*ten)))
        assertEquals(emptyList<String>(), shown(emptyList(), contacts(*ten)))
    }

    @Test
    fun `the next one gets the place of somebody who is gone, and only as long as that`() {
        val without3 = contacts(*ten.filter { it.first != "Người 3" }.toTypedArray())
        assertEquals(listOf("1", "2", "9", "4", "5", "6", "7", "8"), shown(order(*ten), without3))
        val without3And9 = contacts(*ten.filter { it.first != "Người 3" && it.first != "Người 9" }.toTypedArray())
        assertEquals(listOf("1", "2", "10", "4", "5", "6", "7", "8"), shown(order(*ten), without3And9))
        assertEquals(listOf("1", "2", "4"), shown(order(*ten).take(4), without3))
        assertEquals((1..8).map { "$it" }, shown(order(*ten), contacts(*ten)))
    }

    @Test
    fun `right after the phone was switched on nobody is taken for gone`() {
        val people = OftenCalled.inPlaces(order(mother, lan), contacts(lan), someMayBeMissing = true)
        assertEquals(listOf("Mẹ", "Lan"), people.map { it.title })
        assertEquals(listOf("0900000001", "0900 000 001", "M"), people[0].run { listOf(number, subtitle, initials) })
    }

    @Test
    fun `a new name or number keeps its place`() {
        val changed = contacts("Mẹ yêu" to "0900000001", "Bố" to "0900000022", lan)
        assertEquals(listOf("Mẹ yêu", "Bố", "Lan"), shown(order(mother, father, lan), changed))
    }

    @Test
    fun `newcomers come last, and nobody twice`() {
        val contacts = contacts("Mẹ yêu" to "0900000001", father, lan, "bố" to "0900000022")
        val ranking = ranking(contacts, calls("0900000003", 9), calls("0900000022", 8), calls("0900000001", 7))
        val order = OftenCalled.withNewcomers(order(father, mother), ranking, contacts)
        assertEquals(order(father, mother, lan), order)
        assertEquals(order, OftenCalled.withNewcomers(order, ranking, contacts))
    }

    @Test
    fun `what is kept of a person can be read again`() {
        for (person in order(mother, "Lan\nHàng xóm" to "+84 900 000 003", "" to "113")) assertEquals(person, Kept.from(person.toString()))
    }
}
