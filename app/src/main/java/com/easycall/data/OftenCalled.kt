package com.easycall.data

import android.content.ContentResolver
import android.content.Context
import android.os.SystemClock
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
 * older ones only decide between people who have as many. Somebody with several numbers is one person here,
 * with the number used most.
 */
fun mostCalled(talks: List<Talk>, contacts: ContactBook, now: Long): List<Person> {
    class Score(val person: Person, val lately: Int, val ever: Int, val last: Long)

    val most = compareByDescending<Score> { it.lately }.thenByDescending { it.ever }.thenByDescending { it.last }
    val numbers = talks.groupBy { contacts.personWith(it.number) }.mapNotNull { (person, calls) ->
        person?.let { Score(it, calls.count { call -> now - call.at < THREE_MONTHS }, calls.size, calls.maxOf(Talk::at)) }
    }
    return numbers.sortedWith(most)
        .groupBy { it.person.title.lowercase() }.values
        .map { same -> Score(same[0].person, same.sumOf { it.lately }, same.sumOf { it.ever }, same.maxOf { it.last }) }
        .sortedWith(most)
        .map { it.person }
}

private const val THREE_MONTHS = 90 * 24 * 60 * 60 * 1000L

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

    /** To be told when the calls or the contacts have changed, and when a new day begins. */
    fun update(talks: List<Talk>, contacts: ContactBook) {
        val before = _order.value
        val today = LocalDate.now().toEpochDay()
        val countAnew = before == null || (isWeekOver(prefs.getLong(SINCE, 0), today) && !someMayBeMissing())
        val ranking = mostCalled(talks, contacts, System.currentTimeMillis())
        val after = if (countAnew) ranking.map(::Kept) else withNewcomers(before, ranking, contacts)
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

    /** The contacts on a SIM come later than the others after the phone was switched on. */
    private fun someMayBeMissing() = SystemClock.elapsedRealtime() < 10 * 60_000

    private fun stored() = buildList {
        while (true) add(Kept.from(prefs.getString("$size", null) ?: break))
    }

    companion object {
        const val PLACES = 8
        private const val SINCE = "since"

        /** Both are days. Also true when the clock was wrong on one of them. */
        fun isWeekOver(since: Long, today: Long): Boolean = today !in since..<since + 7

        /** Somebody talked with since the count comes last, and is seen only if a place is still free. */
        fun withNewcomers(order: List<Kept>, ranking: List<Person>, contacts: ContactBook): List<Kept> {
            val counted = order.mapNotNull(contacts::find)
            return order + ranking.filter { new -> counted.none { it.title.equals(new.title, ignoreCase = true) } }.map(::Kept)
        }

        /**
         * Everybody stays at their place. Only for somebody who is no contact any more one of those steps in
         * who come after the last place, unless [someMayBeMissing].
         */
        fun inPlaces(order: List<Kept>, contacts: ContactBook, someMayBeMissing: Boolean): List<Person> {
            val people = order.map { contacts.find(it) ?: if (someMayBeMissing) it.asPerson() else null }
            val next = people.drop(PLACES).filterNotNull().iterator()
            return people.take(PLACES).mapNotNull { it ?: if (next.hasNext()) next.next() else null }
        }
    }
}
