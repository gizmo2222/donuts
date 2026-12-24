package com.donuts.game

/**
 * What TalkBack should be told about the game, kept until the donuts stand still so one sentence does not cut
 * off another (B53). Lines that arrive together are said as one. Plain Kotlin, so it is unit tested.
 */
internal class AccessNews {
    private val lines = ArrayList<String>()
    private var sinceMs = 0L

    /** Keep [line] for the next [take]; a blank one, or the last kept one again, adds nothing. */
    fun add(line: String, now: Long) {
        val l = line.trim()
        if (l.isEmpty() || l == lines.lastOrNull()) return
        if (lines.isEmpty()) sinceMs = now
        lines += l
    }

    /** All kept lines as one, once the board is [still] or after [HOLD_MS]; null when there is nothing to say yet. */
    fun take(now: Long, still: Boolean): String? {
        if (lines.isEmpty() || (!still && now - sinceMs < HOLD_MS)) return null
        return lines.joinToString(" ").also { lines.clear() }
    }

    companion object { const val HOLD_MS = 2000L }
}

/** Words on screen turned into words to hear. */
internal object AccessWords {
    /** "RING!" becomes "Ring!", two lines become one, stars go: a screen reader may spell capitals letter by letter. */
    fun plain(label: String): String {
        val s = label.replace("\u2605", " ").replace(Regex("\\s+"), " ").trim()
        return if (s.none { it.isLowerCase() }) s.lowercase().replaceFirstChar { it.uppercase() } else s
    }

    /** Why a short chain did not pop. */
    fun tooShort(n: Int): String = (if (n == 1) "Only one." else "Only two.") + " It takes three the same."
}
