package com.easycall.data

import android.content.ContentResolver
import android.content.Context
import android.provider.CallLog.Calls
import com.easycall.data.ContactItem.Person
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** A call that this phone made, or that was answered on it. */
class Talk(val number: String, val at: Long)

/** All of them that are still in the phone's call log. */
fun readTalks(resolver: ContentResolver): List<Talk> {
    val madeOrAnswered = "${Calls.TYPE} IN (${Calls.OUTGOING_TYPE}, ${Calls.INCOMING_TYPE})"
    return resolver.query(Calls.CONTENT_URI, arrayOf(Calls.NUMBER, Calls.DATE), madeOrAnswered, null, null)?.use { cursor ->
        buildList(cursor.count) {
            while (cursor.moveToNext()) {
                val number = cursor.getString(0)
                if (!number.isNullOrBlank()) add(Talk(number, at = cursor.getLong(1)))
            }
        }
    }.orEmpty()
}

/**
 * The contacts this phone talks with, the most frequent first. The calls of the last three months count;
 * older ones only decide between people who have as many. A contact with several numbers is one person here,
 * with the number used most. Two contacts are two people, even if they have the same name.
 */
fun mostCalled(talks: List<Talk>, contacts: ContactBook, now: Long): List<Person> {
    class Score(val person: Person, val lately: Int, val ever: Int, val last: Long)

    val most = compareByDescending<Score> { it.lately }.thenByDescending { it.ever }.thenByDescending { it.last }
    val numbers = talks.groupBy { contacts.personWith(it.number) }.mapNotNull { (person, calls) ->
        person?.let { Score(it, calls.count { call -> now - call.at < THREE_MONTHS }, calls.size, calls.maxOf(Talk::at)) }
    }
    return numbers.sortedWith(most)
        .groupBy { it.person.identity }.values
        .map { same -> Score(same[0].person, same.sumOf { it.lately }, same.sumOf { it.ever }, same.maxOf { it.last }) }
        .sortedWith(most)
        .map { it.person }
}

private const val THREE_MONTHS = 90 * 24 * 60 * 60 * 1000L

/**
 * Gives everybody a color that nobody else here has, for as long as there are enough: the one they would have
 * anyway if it is still free, or else the next one. Those with a drawn face come first, so a mother is always orange.
 */
fun List<Person>.inOwnColors(): List<Person> {
    val taken = HashSet<Int>()
    val colors = sortedBy { it.portrait.face == null }.associateWith { person ->
        if (taken.size == COLORS) taken.clear()
        (0 until COLORS).map { (person.portrait.color.mod(COLORS) + it) % COLORS }.first(taken::add)
    }
    return map { it.copy(portrait = it.portrait.copy(color = colors.getValue(it))) }
}

/**
 * Who is shown as called most, and at which place. People learn where somebody is and touch there without
 * reading, so everybody is counted anew only after a week. Until then nobody moves.
 */
class OftenCalled(context: Context) {
    private val prefs = context.getSharedPreferences("often", Context.MODE_PRIVATE)
    private val _order = MutableStateFlow(if (SINCE in prefs) stored() else null)

    /** Those with a place, then those who come next. Null before the first count. */
    val order: StateFlow<List<Kept>?> = _order.asStateFlow()
    val isCounted: Boolean get() = _order.value != null

    /** To be told when the calls or the contacts have changed, and when a new day begins. Asks for the [talks] only if they matter. */
    fun update(contacts: ContactBook, talks: () -> List<Talk>) {
        val before = _order.value
        val today = LocalDate.now().toEpochDay()
        val countAnew = before == null || (isWeekOver(prefs.getLong(SINCE, 0), today) && !someMayBeMissing())
        fun ranking() = mostCalled(talks(), contacts, System.currentTimeMillis())
        val after = when {
            countAnew -> ranking().take(REMEMBERED).map(::Kept)
            inPlaces(before, contacts).size == PLACES -> asOfNow(before, contacts) // No place is free for anybody else.
            else -> withNewcomers(before, ranking(), contacts)
        }
        if (countAnew || after != before) {
            val since = if (countAnew) today else prefs.getLong(SINCE, today)
            prefs.edit().clear().putLong(SINCE, since)
                .apply { after.forEachIndexed { i, person -> putString("$i", person.toString()) } }
                .apply()
            _order.value = after
        }
    }

    /** Whom to show for that [order]. */
    fun inPlaces(order: List<Kept>, contacts: ContactBook): List<Person> = inPlaces(order, contacts, someMayBeMissing())

    private fun stored() = buildList {
        while (true) add(Kept.from(prefs.getString("$size", null) ?: break))
    }

    companion object {
        const val PLACES = 8

        /** Enough to fill the places of those who leave the contacts within a week. */
        private const val REMEMBERED = 40
        private const val SINCE = "since"

        /** Both are days. Also true when the clock was wrong on one of them. */
        fun isWeekOver(since: Long, today: Long): Boolean = today !in since..<since + 7

        /** Everybody as the contacts have them now, which may be a new name or number. */
        private fun asOfNow(order: List<Kept>, contacts: ContactBook) = order.map { kept -> contacts.find(kept)?.let(::Kept) ?: kept }

        /** Somebody talked with since the count comes last, and is seen only if a place is still free. */
        fun withNewcomers(order: List<Kept>, ranking: List<Person>, contacts: ContactBook): List<Kept> {
            val counted = order.mapNotNullTo(HashSet()) { contacts.find(it)?.identity }
            return asOfNow(order, contacts) + ranking.filter { it.identity !in counted }.map(::Kept)
        }

        /**
         * Everybody stays at their place. Only for somebody who is no contact any more one of those steps in
         * who come after the last place, unless [someMayBeMissing].
         */
        fun inPlaces(order: List<Kept>, contacts: ContactBook, someMayBeMissing: Boolean): List<Person> {
            val shown = HashSet<String>() // Two contacts that have been joined are one person, at the first place.
            val people = order.map { kept ->
                val person = contacts.find(kept) ?: if (someMayBeMissing) kept.asPerson() else null
                person?.takeIf { shown.add(it.identity) }
            }
            val next = people.drop(PLACES).filterNotNull().iterator()
            return people.take(PLACES).mapNotNull { it ?: if (next.hasNext()) next.next() else null }
        }
    }
}
