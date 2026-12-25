package com.easycall

import com.easycall.data.COLORS
import com.easycall.data.ContactItem.Person
import com.easycall.data.Face
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import com.easycall.data.faceFor
import com.easycall.data.inOwnColors
import com.easycall.data.initialsOf
import com.easycall.data.portraitOf
import com.easycall.ui.endingsOf
import java.text.Normalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PortraitTest {
    private fun faces(vararg names: String) = names.map(::faceFor)

    @Test
    fun `who is called by what they are to the family gets that face`() {
        assertEquals(List(5) { Face.Mother }, faces("Mẹ", "mẹ yêu", "MẸ 2", "❤️ Mẹ", "Má"))
        assertEquals(List(4) { Face.Father }, faces("Bố", "Bố Tuấn", "Ba", "Cha"))
        assertEquals(List(3) { Face.Daughter }, faces("Con gái Lan", "Con gai Lan", "Cháu gái"))
        assertEquals(List(3) { Face.Son }, faces("Con trai", "Em trai Tú", "Anh rể"))
        assertEquals(listOf(Face.Doctor, Face.Doctor), faces("Bác sĩ Hùng", "BS. Hùng"))
        assertEquals(listOf(Face.Aunt, Face.Uncle, Face.Uncle, Face.Wife), faces("Cô Hoa", "Chú Tư", "Ông xã", "Bà xã"))
        assertEquals(listOf(Face.Grandmother, Face.Grandmother, Face.Grandfather), faces("Bà nội", "Ba Ngoai", "Ông Tư"))
    }

    @Test
    fun `where a name does not say it for sure there is no face`() {
        for (name in listOf("Bác Tư", "Em Lan", "Cháu Bin", "Con Minh", "Anh Thư", "Lan", "Me", "Chu Văn An", "Bo", "Father", "0912", "", "❤️")) {
            assertNull(name, faceFor(name))
        }
    }

    @Test
    fun `accents may be written as letters of their own`() {
        val apart = Normalizer.normalize("Mẹ", Normalizer.Form.NFD)
        assertEquals(3, apart.length)
        assertEquals(Face.Mother, faceFor(apart))
    }

    @Test
    fun initials() {
        assertEquals("BT", initialsOf("Bố Tuấn"))
        assertEquals("AQ", initialsOf("A Chở Đồ Quê"))
        assertEquals("F", initialsOf("Father"))
        assertEquals("ĐZ", initialsOf("đào  zalo"))
        assertEquals("NT", initialsOf("Nguyễn Thị Phương Thảo (Công ty Điện lực)"))
        assertEquals("L", initialsOf("(Lan)"))
        assertNull(initialsOf("❤️"))
    }

    @Test
    fun `the same name always has the same color`() {
        assertEquals(portraitOf("Lan"), portraitOf("Lan"))
        assertEquals(portraitOf("Mẹ").color, portraitOf("Mẹ yêu").color)
    }

    private fun people(vararg names: String) = buildContactBook(
        names.mapIndexed { i, name -> StoredNumber(i + 1L, name, "090000000$i", contact = "contact $i") },
    ) { it }

    private fun colorsOf(people: List<Person>) = people.associate { it.title to it.portrait.color.mod(COLORS) }

    @Test
    fun `of those called most nobody has the color of somebody else, and a mother always the same`() {
        for (names in listOf(listOf("Mẹ", "Bố", "Lan", "Hoa", "Minh", "Tuấn", "Tuyết", "Hùng"), List(8) { "Mẹ $it" }, List(8) { "A$it" })) {
            val book = people(*names.toTypedArray())
            val colors = colorsOf(names.reversed().map { name -> book.items.first { (it as? Person)?.title == name } as Person }.inOwnColors())
            assertEquals("$names", 8, colors.values.toSet().size)
            if ("Mẹ" in names) assertEquals(listOf(0, 1), listOf(colors["Mẹ"], colors["Bố"]))
        }
        assertEquals("more than there are colors", 10, people(*Array(10) { "B$it" }).items.filterIsInstance<Person>().inOwnColors().size)
    }

    @Test
    fun `everybody has one color in all lists`() {
        val book = people("Mẹ", "Mẹ chồng", "Lan", "Hoa")
        val often = book.items.filterIsInstance<Person>().filter { it.title != "Hoa" }.inOwnColors()
        val all = colorsOf(book.inColorsOf(often).items.filterIsInstance<Person>())
        assertEquals(colorsOf(often), all - "Hoa")
        assertEquals("Hoa".hashCode().mod(COLORS), all["Hoa"])
        assertEquals(book, book.inColorsOf(emptyList()))
    }

    @Test
    fun `two people of one name are told apart by their numbers`() {
        val people = buildContactBook(
            listOf("Lan" to "0900 000 001", "Mẹ" to "0900000003", "lan" to "0900000002").mapIndexed { i, (name, number) ->
                StoredNumber(i + 1L, name, number, contact = "contact $i")
            },
        ) { it }.items.filterIsInstance<Person>()
        assertEquals(mapOf("Lan" to "001", "lan" to "002", "Mẹ" to null), people.map { it.title }.zip(endingsOf(people)).toMap())
    }
}
