package com.easycall.data

/**
 * The number on the keypad. [couldBePlus] is true while the finger is still on the 0 that began it: the plus
 * is only good for something at the very front of a number.
 */
data class Typed(val number: String = "", private val couldBePlus: Boolean = false) {
    /** A touch on [key], one of `0`–`9`, `*` and `#`. */
    fun press(key: Char): Typed = when {
        number.length >= LONGEST -> copy(couldBePlus = false)
        else -> Typed(number + key, couldBePlus = key == '0' && number.isEmpty())
    }

    /** The finger stays on the 0. */
    fun hold(): Typed = if (couldBePlus) Typed("+") else this

    fun dropLast(): Typed = Typed(number.dropLast(1))

    private companion object {
        const val LONGEST = 30
    }
}
