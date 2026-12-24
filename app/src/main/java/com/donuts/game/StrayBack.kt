package com.donuts.game

/**
 * A drag that starts at the edge of the screen can turn into the system's Back swipe, which would drop a child out
 * of the game in the middle of a chain. The system cancels the touch when it takes the swipe over, and calls Back
 * when the finger lifts. A quick flick is over before the system has decided: the game sees an ordinary lift, with
 * Back right behind it. So a Back that follows either of them is dropped, once: a second swipe always leaves. Pure;
 * times are elapsedRealtime.
 */
class StrayBack {
    private var untilMs = NEVER
    private var droppedMs = NEVER

    /** The system took over a touch that began at the screen edge beside the board. */
    fun cancelled(now: Long) { untilMs = now + SAME_SWIPE_MS }

    /** A drag that began there ended with an ordinary lift. */
    fun lifted(now: Long) { untilMs = now + FLICK_MS }

    /** True when the Back that arrives now belongs to that touch and should do nothing. */
    fun drops(now: Long): Boolean {
        val stray = now <= untilMs
        val again = droppedMs != NEVER && now - droppedMs <= AGAIN_MS
        untilMs = NEVER
        droppedMs = if (stray && !again) now else NEVER
        return stray && !again
    }

    companion object {
        private const val NEVER = -1L
        /** Back comes only when the finger lifts, so a slow swipe may take this long. */
        const val SAME_SWIPE_MS = 5_000L
        /** After a flick it comes almost at once; this leaves room for a slow phone. */
        const val FLICK_MS = 1_000L
        /** A second swipe within this time of a dropped one is meant. */
        const val AGAIN_MS = 4_000L
    }
}
