package com.easycall.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/** Which look the app takes. [key] is the name it is stored under. */
enum class Theme(val key: String) {
    Light("light"),
    Dark("dark"),

    /** Whichever the phone has at the moment. */
    LikePhone("phone"),
}

/** How large the letters are. [scale] is what Android would call them; the phone's own size counts only if it is above 1. */
enum class Letters(val key: String, val scale: Float) {
    Medium("medium", 0.85f),
    Large("large", 1f),
    VeryLarge("very_large", 1.2f),
}

/** The only file that goes into a backup, see res/xml: whom the app shows and who has called stays on the phone. */
private const val FILE = "settings"

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    private val notBackedUp = context.noBackupFilesDir

    private val _theme = MutableStateFlow(
        prefs.getString(THEME, null).let { key -> Theme.entries.find { it.key == key } } ?: Theme.LikePhone
    )

    val theme: StateFlow<Theme> = _theme.asStateFlow()

    fun setTheme(theme: Theme) {
        _theme.value = theme
        prefs.edit().putString(THEME, theme.key).apply()
    }

    private val _letters = MutableStateFlow(
        prefs.getString(LETTERS, null).let { key -> Letters.entries.find { it.key == key } } ?: Letters.Large
    )

    val letters: StateFlow<Letters> = _letters.asStateFlow()

    fun setLetters(letters: Letters) {
        _letters.value = letters
        prefs.edit().putString(LETTERS, letters.key).apply()
    }

    private val _recentCount = MutableStateFlow(prefs.getInt(RECENT_COUNT, 5))

    /** How many calls the first card lists. */
    val recentCount: StateFlow<Int> = _recentCount.asStateFlow()

    fun setRecentCount(count: Int) {
        _recentCount.value = count.coerceIn(1, MAX_RECENT)
        prefs.edit().putInt(RECENT_COUNT, _recentCount.value).apply()
    }

    private val _shownCount = MutableStateFlow(
        when {
            SHOWN_COUNT in prefs -> prefs.getInt(SHOWN_COUNT, 0)
            // Up to version 1.3 there was a divider to drag instead, and the height it left to the calls was kept.
            SPLIT_HEIGHT in prefs -> callsWithin(prefs.getFloat(SPLIT_HEIGHT, 0f))
            else -> 4
        }
    )

    /** How many of them show without scrolling. */
    val shownCount: StateFlow<Int> = _shownCount.asStateFlow()

    fun setShownCount(count: Int) {
        _shownCount.value = count.coerceIn(1, MAX_RECENT)
        prefs.edit().putInt(SHOWN_COUNT, _shownCount.value).apply()
    }

    private val _showBlocked = MutableStateFlow(prefs.getBoolean(SHOW_BLOCKED, false))

    /** Whether the first card lists the blocked calls too. */
    val showBlocked: StateFlow<Boolean> = _showBlocked.asStateFlow()

    fun setShowBlocked(show: Boolean) {
        _showBlocked.value = show
        prefs.edit().putBoolean(SHOW_BLOCKED, show).apply()
    }

    private val _showBlockedStarts = MutableStateFlow(prefs.getBoolean(SHOW_BLOCKED_STARTS, false))

    /** Whether [showBlocked] means those as well whose number begins with one of the [blockedStarts]. */
    val showBlockedStarts: StateFlow<Boolean> = _showBlockedStarts.asStateFlow()

    fun setShowBlockedStarts(show: Boolean) {
        _showBlockedStarts.value = show
        prefs.edit().putBoolean(SHOW_BLOCKED_STARTS, show).apply()
    }

    private val _blockRules = MutableStateFlow(BlockRule.entries.filter { prefs.getBoolean(it.key, true) }.toSet())

    /** Which incoming calls to turn away: every kind, until the user says otherwise. */
    val blockRules: StateFlow<Set<BlockRule>> = _blockRules.asStateFlow()

    fun setBlockRule(rule: BlockRule, on: Boolean) {
        _blockRules.value = if (on) _blockRules.value + rule else _blockRules.value - rule
        prefs.edit().putBoolean(rule.key, on).apply()
    }

    private val _blockedStarts =
        MutableStateFlow(prefs.getString(BLOCKED_STARTS, null)?.split(' ')?.filter { it.isNotEmpty() }.orEmpty())

    /** What [BlockRule.Starts] looks for. */
    val blockedStarts: StateFlow<List<String>> = _blockedStarts.asStateFlow()

    fun setBlockedStarts(starts: List<String>) {
        _blockedStarts.value = starts
        prefs.edit().putString(BLOCKED_STARTS, starts.joinToString(" ")).apply()
    }

    private val _secondCallRings = MutableStateFlow(prefs.getBoolean(SECOND_CALL_RINGS, true))

    /** Whether [BlockRule.Strangers] lets those through who call again at once: see [StrangerCalls]. */
    val secondCallRings: StateFlow<Boolean> = _secondCallRings.asStateFlow()

    fun setSecondCallRings(ring: Boolean) {
        _secondCallRings.value = ring
        prefs.edit().putBoolean(SECOND_CALL_RINGS, ring).apply()
    }

    private val _ringsLoudly = MutableStateFlow(prefs.getBoolean(RINGS_LOUDLY, true))

    /** Whether the phone rings as loud as it can for everybody in the contacts, even if it has been muted. */
    val ringsLoudly: StateFlow<Boolean> = _ringsLoudly.asStateFlow()

    fun setRingsLoudly(on: Boolean) {
        _ringsLoudly.value = on
        prefs.edit().putBoolean(RINGS_LOUDLY, on).apply()
    }

    private val _saysName = MutableStateFlow(prefs.getBoolean(SAYS_NAME, true))

    /** Whether the phone says who is calling, for everybody in the contacts. */
    val saysName: StateFlow<Boolean> = _saysName.asStateFlow()

    fun setSaysName(on: Boolean) {
        _saysName.value = on
        prefs.edit().putBoolean(SAYS_NAME, on).apply()
    }

    private val _speakerOn = MutableStateFlow(prefs.getBoolean(SPEAKER_ON, true))

    /** Whether calls made with this app begin with the loudspeaker. */
    val speakerOn: StateFlow<Boolean> = _speakerOn.asStateFlow()

    fun setSpeakerOn(on: Boolean) {
        _speakerOn.value = on
        prefs.edit().putBoolean(SPEAKER_ON, on).apply()
    }

    private val _answersOnSpeaker = MutableStateFlow(prefs.getBoolean(ANSWERS_ON_SPEAKER, true))

    /** The same for calls that come in, see AnswerService. */
    val answersOnSpeaker: StateFlow<Boolean> = _answersOnSpeaker.asStateFlow()

    fun setAnswersOnSpeaker(on: Boolean) {
        _answersOnSpeaker.value = on
        prefs.edit().putBoolean(ANSWERS_ON_SPEAKER, on).apply()
    }

    /**
     * True only the first time it is asked about [question]. Kept out of the preferences, because a
     * backup restores those: a new phone has to ask again.
     */
    fun isFirstTime(question: String): Boolean = File(notBackedUp, question).createNewFile()

    /** Whether [isFirstTime] has been asked about it. */
    fun wasAsked(question: String): Boolean = File(notBackedUp, question).exists()

    companion object {
        const val MAX_RECENT = 30
        private const val THEME = "theme"
        private const val LETTERS = "letters"
        private const val RECENT_COUNT = "recent_count"
        private const val SHOWN_COUNT = "shown_count"
        private const val SPLIT_HEIGHT = "split_height"
        private const val SHOW_BLOCKED = "show_blocked"
        private const val SHOW_BLOCKED_STARTS = "show_blocked_starts"
        private const val BLOCKED_STARTS = "blocked_starts"
        private const val SECOND_CALL_RINGS = "second_call_rings"
        private const val RINGS_LOUDLY = "rings_loudly"
        private const val SAYS_NAME = "says_name"
        private const val SPEAKER_ON = "speaker_on"
        private const val ANSWERS_ON_SPEAKER = "answers_on_speaker"

        /** The size for somebody who has chosen [letters] on a phone whose own size is [phone]. Never less than there, if that is large. */
        fun fontScale(letters: Letters, phone: Float): Float =
            (letters.scale * phone.coerceAtLeast(1f)).coerceAtMost(phone.coerceAtLeast(LARGEST))

        /** What Android itself offers at most, and what every page has been made for. */
        private const val LARGEST = 2f

        /** How many calls, below the name of their day, fit into a card that is [height] dp tall. */
        fun callsWithin(height: Float): Int = ((height - 41) / 76).toInt().coerceIn(1, MAX_RECENT)
    }
}
