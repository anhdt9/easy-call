package com.easycall

import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FamilyPhotosTest {
    private var nextId = 1L

    private fun contacts(vararg people: Pair<String, String>) =
        buildContactBook(people.map { (name, number) -> StoredNumber(nextId++, name, number) }) { it }.items

    private fun numberOf(name: String, number: String, vararg people: Pair<String, String>) =
        findPerson(contacts(*people), name, number)?.number

    @Test
    fun `the number that was picked stays, also of somebody with two`() {
        assertEquals("0902", numberOf("Mẹ", "0902", "Mẹ" to "0901", "Mẹ" to "0902", "Lan" to "0903"))
        assertEquals("+84912345678", numberOf("Mẹ", "0912 345 678", "Mẹ" to "0901", "Mẹ" to "+84912345678"))
    }

    @Test
    fun `a new number is found by the name, a new name by the number`() {
        assertEquals("0909", numberOf("Mẹ", "0901", "Lan" to "0902", "Mẹ" to "0909"))
        assertEquals("Mẹ yêu", findPerson(contacts("Lan" to "0902", "Mẹ yêu" to "0901"), "Mẹ", "0901")?.title)
        assertEquals("0909", numberOf("Mẹ", "0901", "Quán cơm" to "0901", "Mẹ" to "0909")) // Her old number went to somebody else.
    }

    @Test
    fun `somebody who is gone is not mixed up with others`() {
        assertNull(findPerson(contacts("Lan" to "0902"), "Mẹ", "0901"))
        assertNull(findPerson(emptyList(), "Mẹ", "0901"))
    }

    /** Letters that are all half as wide as high; the usual size is that of one place on a Pixel's home screen. */
    private fun label(name: String, width: Int = 70, height: Int = 88) =
        labelFor(name, width, height) { it.length * 0.5f }

    @Test
    fun `a name is as large as its one line allows`() {
        assertEquals(15f, label("Mẹ").size, 0f)
        assertEquals(12f, label("Con gái Lan").size, 0f) // 66 / (11 × 0.5)
        assertEquals(28.5f, label("Con gái Lan", width = 174, height = 190).size, 0.1f)
    }

    @Test
    fun `a long name takes two lines, cut where they are the shortest`() {
        assertEquals(listOf("Nguyễn", "Phương Thảo"), label("Nguyễn Phương Thảo").lines)
        assertEquals(listOf("Bác sĩ Hùng", "Tim mạch"), label("Bác sĩ Hùng Tim mạch").lines)
        assertEquals(listOf("Con trai", "Minh"), label("Con trai Minh").lines)
        assertEquals(listOf("Nguyễn", "Khánh Hoàng"), label("Nguyễn Khánh Hoàng").lines)
        assertEquals(12f, label("Bác Hai Tư Năm").size, 0f) // Could be larger, but the icon needs the room.
    }

    @Test
    fun `what does not even fit on two lines loses its end`() {
        val name = "Nguyễn Thị Phương Thảo (Công ty Điện lực)"
        assertEquals(listOf("Nguyễn Thị", "Phương Thảo (Công ty Điện lực)"), label(name).lines)
    }

    @Test
    fun `where there is room below the icon, two lines may be larger than one`() {
        assertEquals(listOf("Con gái Lan"), label("Con gái Lan").lines)
        val tall = label("Con gái Lan", height = 130)
        assertEquals(listOf("Con gái", "Lan"), tall.lines)
        assertEquals(17.2f, tall.size, 0.1f)
        assertEquals(listOf("Mẹ"), label("Mẹ", height = 130).lines)
        assertEquals(listOf("Cô Ba"), label("Cô Ba", height = 130).lines)
    }

    @Test
    fun `what cannot be split gets the smallest letters`() {
        assertEquals(listOf("0912345678901234"), label("0912345678901234").lines)
        assertEquals(12f, label("0912345678901234").size, 0f)
    }

    @Test
    fun `icons in a row are level and as large, whatever is written below`() {
        for ((width, height) in listOf(57 to 105, 70 to 108, 77 to 120, 80 to 130, 70 to 130)) {
            val places = listOf("Mẹ", "Con gái Lan", "Bác sĩ Hùng", "Nguyễn Phương Thảo").map {
                val label = label(it, width, height)
                val icon = label.iconSize(width, height)
                icon to label.iconTop(icon, height)
            }
            for ((icon, top) in places) {
                assertEquals("$width × $height", width.toFloat(), icon, 0f)
                assertEquals("$width × $height", places[0].second, top, 1f)
            }
        }
    }

    @Test
    fun `nothing gets cut off, however small the widget is`() {
        for (width in 40..200 step 7) for (height in 60..220 step 9) for (name in listOf("Mẹ", "Nguyễn Phương Thảo")) {
            val label = label(name, width, height)
            val icon = label.iconSize(width, height)
            val top = label.iconTop(icon, height)
            val bottom = top + icon + label.lines.size * label.lineHeight
            assertTrue("$name in $width × $height: $top to $bottom", icon > 0 && top >= 0 && bottom <= height)
        }
    }
}
