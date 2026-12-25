package com.easycall.data

import java.text.Normalizer

/** What a picture shows of somebody: the [photo], or else a [face] that goes with the name, or else the [initials]. */
data class Portrait(
    val photo: Photo? = null,
    val face: Face? = null,
    /** Null when there is no letter to show. */
    val initials: String? = null,
    /** Which of the app's [COLORS], by any number. The same name has the same everywhere. */
    val color: Int = 0,
)

/** How many colors there are for people. */
const val COLORS = 8

/** A new picture may come under the [uri] of the old one, but then with another [version]. */
data class Photo(val uri: String, val version: Long)

fun portraitOf(name: String, photo: Photo? = null): Portrait {
    val face = faceFor(name)
    return Portrait(photo, face, initialsOf(name), color = face?.ordinal ?: name.hashCode())
}

/** The faces that have been drawn, named after the first one who gets it. Their order decides about their colors. */
enum class Face { Mother, Father, Daughter, Son, Doctor, Aunt, Uncle, Wife, Grandmother, Grandfather, Boy }

/**
 * The face for somebody who is called by what they are to the family: `Mẹ`, `Con gái Lan`. Null when the name
 * does not say it for sure, as with `Bác`, `Em` or `Cháu`, who may be a woman or a man.
 */
fun faceFor(name: String): Face? {
    val words = Normalizer.normalize(name, Normalizer.Form.NFC).lowercase().split(noLetters).filter { it.isNotEmpty() }
    return faces[words.take(2).joinToString(" ")] ?: faces[words.firstOrNull()]
}

private val noLetters = Regex("[^\\p{L}]+")

/** Without accents only where nothing else can be meant. `Ba` for instance is a father, `Ba noi` a grandmother. */
private val faces: Map<String, Face> = mapOf(
    Face.Mother to "mẹ, má, mạ",
    Face.Father to "bố, ba, cha, tía",
    Face.Daughter to "con gái, con gai, con dâu, con dau, cháu gái, chau gai, cháu dâu, chau dau",
    Face.Son to "con trai, con rể, con re, anh trai, anh rể, anh re, em trai, em rể, em re, cháu rể, chau re",
    Face.Doctor to "bác sĩ, bác sỹ, bac si, bac sy, bs",
    Face.Aunt to "cô, dì, thím, mợ",
    Face.Uncle to "chú, cậu, dượng, chồng, ông xã, ong xa",
    Face.Wife to "vợ, bà xã, ba xa, chị gái, chi gai, chị dâu, chi dau, em gái, em gai, em dâu, em dau",
    Face.Grandmother to "bà, ba noi, ba ngoai",
    Face.Grandfather to "ông, ong noi, ong ngoai",
    Face.Boy to "cháu trai, chau trai",
).flatMap { (face, names) -> names.split(", ").map { it to face } }.toMap()

private val spaces = Regex("\\s+")

/**
 * `Bố Tuấn` → `BT`, `A Chở Đồ Quê` → `AQ`, `Father` → `F`, `Hoa (Điện lực)` → `H`. Null when there is no
 * letter to show.
 */
fun initialsOf(name: String): String? {
    val letters = name.substringBefore('(').ifBlank { name }.split(spaces).mapNotNull { word -> word.firstOrNull(Char::isLetterOrDigit) }
    return when (letters.size) {
        0 -> null
        1 -> letters[0].uppercase()
        else -> letters.first().uppercase() + letters.last().uppercase()
    }
}
