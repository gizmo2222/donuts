package com.donuts.game

/**
 * A drag that starts at the edge of the screen can turn into the system's Back swipe, which would drop a child out
 * of the game in the middle of a chain. The system cancels the touch when it takes the swipe over, and calls Back
 * when the finger lifts. So a Back right after a cancelled touch beside the board is dropped, once: a second swipe
 * always leaves. Pure; times are elapsedRealtime.
 */
class StrayBack {
    private var cancelledMs = NEVER
    private var droppedMs = NEVER

    /** The system took over a touch that began at the screen edge beside the board. */
    fun cancelled(now: Long) { cancelledMs = now }

    /** True when the Back that arrives now belongs to that touch and should do nothing. */
    fun drops(now: Long): Boolean {
        val stray = cancelledMs != NEVER && now - cancelledMs <= SAME_SWIPE_MS
        val again = droppedMs != NEVER && now - droppedMs <= AGAIN_MS
        cancelledMs = NEVER
        droppedMs = if (stray && !again) now else NEVER
        return stray && !again
    }

    companion object {
        private const val NEVER = -1L
        /** Back comes only when the finger lifts, so a slow swipe may take this long. */
        const val SAME_SWIPE_MS = 5_000L
        /** A second swipe within this time of a dropped one is meant. */
        const val AGAIN_MS = 4_000L
    }
}
