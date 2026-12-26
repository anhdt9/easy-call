package com.easycall

import com.easycall.data.LetterIndex
import com.easycall.data.StoredNumber
import com.easycall.data.buildContactBook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LetterIndexTest {
    private fun index(vararg names: String, favorite: String? = null) = LetterIndex(
        buildContactBook(names.mapIndexed { i, name -> StoredNumber(i + 1L, name, "090000000$i", starred = name == favorite) }) { it }.items
    )

    private val index = index("An", "Anh", "Ánh", "Bà", "Đào", favorite = "Bà") // ★ Bà, A An Anh Ánh, Đ Đào

    @Test
    fun `every letter once, the favorites first`() {
        assertEquals(listOf(null, "A", "Đ"), index.sections.map { it.letter })
        assertEquals(listOf(0, 2, 6), index.sections.map { it.start })
        assertEquals(8, index.sections.sumOf { it.rows })
    }

    @Test
    fun `a letter leads to its heading, and what is behind the point to the people under it`() {
        assertEquals(2f, index.rowAt(1f), 0f)
        assertEquals(4f, index.rowAt(1.5f), 0f)
        assertEquals(8f, index.rowAt(3f), 0f)
        assertEquals(8f, index.rowAt(99f), 0f)
        assertEquals(0f, index.rowAt(-1f), 0f)
    }

    @Test
    fun `there and back`() {
        for (step in 0..79) assertEquals(step / 10f, index.rowAt(index.positionOf(step / 10f)), 0.001f)
    }

    @Test
    fun `only where there are many people`() {
        assertFalse(index.isUseful)
        assertFalse(index().isUseful)
        assertTrue(index(*Array(30) { "${'A' + it % 5}$it" }).isUseful)
    }
}
