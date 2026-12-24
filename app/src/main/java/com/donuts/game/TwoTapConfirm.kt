package com.donuts.game

/** Time for the second tap: short, so that a stray one is soon forgotten. */
internal const val CONFIRM_MS = 1500L

/** With an accessibility service on, the question is heard and the button found again first (B53). */
internal const val CONFIRM_HEARD_MS = 15_000L

/** Two taps inside [windowMs] confirm; a stray single tap just arms and then times out. */
class TwoTapConfirm(private val windowMs: Long) {
    private var armedAt = -1L
    private var stayMs = windowMs

    /** True on the second tap inside the window (then disarms); otherwise arms for [forMs] and returns false. */
    fun tap(now: Long, forMs: Long = windowMs): Boolean {
        if (isArmed(now)) { armedAt = -1L; return true }
        armedAt = now; stayMs = forMs
        return false
    }

    fun isArmed(now: Long): Boolean = armedAt >= 0 && (now - armedAt) < stayMs

    /** 1 at the first tap, falling to 0 when the window closes; 0 when not armed. */
    fun progress(now: Long): Float =
        if (!isArmed(now)) 0f else (1f - (now - armedAt).toFloat() / stayMs).coerceIn(0f, 1f)

    fun cancel() { armedAt = -1L }
}
