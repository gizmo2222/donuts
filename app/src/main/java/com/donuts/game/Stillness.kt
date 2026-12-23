package com.donuts.game

import kotlin.math.min

/**
 * Tells a screen when it may stop drawing (B43). Every touch and every animation that is under way stirs it;
 * [restAfterMs] after the last of those the screen is at rest and draws nothing until it is stirred again, so
 * a tablet left on the sofa stops spending battery. The idle loops run on a clock of their own ([idle]) that
 * slows to a stop over [EASE_MS] before that and gets going again over [WAKE_MS] after it, so they come to
 * rest softly and go on from where they stopped.
 */
class Stillness(private val restAfterMs: Long = REST_AFTER_MS) {
    private var stirMs = NEVER
    private var wakeMs = NEVER      // when the loops last had to get going again, and how lively they still were
    private var wakeFrom = 1f
    private var frameMs = NEVER     // the last frame, how fast the idle clock ran then, and how far it is behind
    private var pace = 1f
    private var lagMs = 0L

    fun stir(now: Long) {
        if (settling(now) < 1f) { wakeFrom = liveliness(now); wakeMs = now }
        stirMs = now
    }

    fun atRest(now: Long): Boolean = stirMs != NEVER && now - stirMs >= restAfterMs

    /** A frame is being drawn: moves the idle clock on, the slower the closer the screen is to rest. */
    fun frame(now: Long) {
        if (frameMs != NEVER) lagMs += ((now - frameMs) * (1f - pace)).toLong()
        frameMs = now
        pace = liveliness(now)
    }

    /** [now] on the clock of the idle loops: the real time, less what they stood still. */
    fun idle(now: Long): Long = now - lagMs

    /** How fast the idle loops run: 1 normally, down to 0 as the screen comes to rest. */
    fun liveliness(now: Long): Float {
        val waking = if (wakeMs == NEVER) 1f else wakeFrom + (1f - wakeFrom) * smooth((now - wakeMs).toFloat() / WAKE_MS)
        return min(settling(now), waking)
    }

    private fun settling(now: Long): Float =
        if (stirMs == NEVER) 1f else smooth((restAfterMs - (now - stirMs)).toFloat() / EASE_MS)

    private fun smooth(x: Float): Float {
        val t = x.coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    companion object {
        /** Long enough for a hint (at least one full turn of the trace) and for a child who is thinking. */
        const val REST_AFTER_MS = 30_000L
        const val EASE_MS = 1_500L
        const val WAKE_MS = 300L
        private const val NEVER = Long.MIN_VALUE
    }
}
