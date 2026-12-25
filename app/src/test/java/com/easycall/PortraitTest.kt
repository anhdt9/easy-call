package com.easycall

import com.easycall.data.ContactItem.Person
import com.easycall.data.Face
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import com.easycall.data.faceFor
import com.easycall.data.initialsOf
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
    fun `two people of one name are told apart by their numbers`() {
        val people = buildContactBook(
            listOf("Lan" to "0900 000 001", "Mẹ" to "0900000003", "lan" to "0900000002").mapIndexed { i, (name, number) ->
                StoredNumber(i + 1L, name, number, contact = "contact $i")
            },
        ) { it }.items.filterIsInstance<Person>()
        assertEquals(mapOf("Lan" to "001", "lan" to "002", "Mẹ" to null), people.map { it.title }.zip(endingsOf(people)).toMap())
    }
}
