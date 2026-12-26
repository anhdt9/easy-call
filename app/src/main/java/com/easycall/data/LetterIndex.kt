package com.easycall.data

/**
 * The letters of the contacts, for moving through them quickly. A position is the number of a letter and, behind
 * the point, how far it is through the people under it: 2.5 is in the middle of the third one.
 */
class LetterIndex(items: List<ContactItem>) {
    /** [letter] is null for the favorites. It begins at the row [start] with its heading, and has so many [rows] with that. */
    class Section(val letter: String?, val start: Int, val rows: Int)

    val rows = items.size
    val sections: List<Section> = run {
        val starts = items.indices.filter { items[it] is ContactItem.Heading }
        starts.mapIndexed { i, start ->
            val heading = items[start] as ContactItem.Heading
            Section(heading.text.takeUnless { heading.isFavorites }, start, (starts.getOrNull(i + 1) ?: items.size) - start)
        }
    }

    fun sectionAt(position: Float): Int = position.toInt().coerceIn(0, sections.lastIndex)

    /** The row at that [position], and behind the point how much of it has gone by. */
    fun rowAt(position: Float): Float {
        val i = sectionAt(position)
        return sections[i].start + (position - i).coerceIn(0f, 1f) * sections[i].rows
    }

    fun positionOf(row: Float): Float {
        val i = sections.indexOfLast { it.start <= row }.coerceAtLeast(0)
        return i + ((row - sections[i].start) / sections[i].rows).coerceIn(0f, 1f)
    }

    fun isHeading(row: Int): Boolean = sections.any { it.start == row }

    /** With only a few people a swipe is just as quick. */
    val isUseful: Boolean get() = rows > 24 && sections.size > 2
}
