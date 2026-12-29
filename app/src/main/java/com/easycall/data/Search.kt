package com.easycall.data

import com.easycall.data.ContactItem.Person
import java.text.Normalizer

/**
 * Finds somebody by what is typed: a name, with or without its accents and spaces, or part of a number. Not for the
 * main thread: with thousands of [items] it takes longer than a frame, and most of all the first time.
 */
class PeopleSearch(private val items: List<ContactItem>) {
    private class Entry(val person: Person, val name: String) {
        val plain = withoutAccents(name)
        val words = plain.split(noLetterOrDigit).filter { it.isNotEmpty() }
        val joined = words.joinToString("")
        val key = phoneKey(person.number)
    }

    private val people by lazy { items.filterIsInstance<Person>() }
    private val entries by lazy { people.map { Entry(it, Normalizer.normalize(it.title, Normalizer.Form.NFC).lowercase()) } }

    /** Does beforehand what the first search would have to wait for. */
    fun prepare() {
        entries
    }

    /** The best matches first, and otherwise in the order of the contacts. Everybody when nothing is typed. */
    fun find(typed: String): List<Person> {
        val exact = Normalizer.normalize(typed.trim(), Normalizer.Form.NFC).lowercase()
        val plain = withoutAccents(exact)
        val words = plain.split(noLetterOrDigit).filter { it.isNotEmpty() }
        if (words.isEmpty()) return people
        val joined = words.joinToString("")
        val digits = typed.filter { it in '0'..'9' }
        val isNumber = typed.none(Char::isLetter)

        fun rank(entry: Entry): Int? = when {
            exact != plain && exact in entry.name -> 0 // Whoever types accents means them.
            words.all { word -> entry.words.any { it.startsWith(word) } } -> 1
            isNumber && beginsWith(entry.person.number, typed) -> 2
            isNumber && digits in entry.key -> 3
            joined in entry.joined -> 4
            else -> null
        }
        return entries.mapNotNull { entry -> rank(entry)?.let { it to entry.person } }.sortedBy { it.first }.map { it.second }
    }
}

private val noLetterOrDigit = Regex("[^\\p{L}\\p{N}]+")
private val accents = Regex("\\p{Mn}+")

/** `Ánh Đào` → `anh dao`. */
fun withoutAccents(text: String): String =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(accents, "").lowercase().replace('đ', 'd')
