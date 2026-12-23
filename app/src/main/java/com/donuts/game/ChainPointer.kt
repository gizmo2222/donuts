package com.donuts.game

import kotlin.math.hypot

/**
 * Remembers which finger plays, so a second finger cannot hijack a chain, and when a finger that only rests on
 * the glass (a thumb holding the phone) gives way to one that plays. Pure.
 */
class ChainPointer {
    var activeId: Int = NONE
        private set

    /** The playing finger has moved farther than a tap's wobble since it landed. */
    var dragging = false
        private set

    /** Where the playing finger landed; still readable after it lifts. */
    var landX = 0f
        private set
    var landY = 0f
        private set

    private var restX = 0f      // where the playing finger is still, and since when
    private var restY = 0f
    private var restMs = 0L
    private val waiting = HashMap<Int, Pair<Float, Float>>()   // the other fingers: where each one rests

    /** A finger takes over the play. The others start afresh: how far they had drifted before no longer counts. */
    fun onDown(id: Int, x: Float = 0f, y: Float = 0f, now: Long = 0L) {
        activeId = id
        dragging = false
        landX = x; landY = y
        restX = x; restY = y; restMs = now
        waiting.clear()
    }

    /** The playing finger is now at ([x], [y]); [slop] is how far a tap may wobble. */
    fun onMove(x: Float, y: Float, now: Long, slop: Float) {
        if (hypot(x - landX, y - landY) > slop) dragging = true
        if (hypot(x - restX, y - restY) > slop) { restX = x; restY = y; restMs = now }
    }

    /**
     * True when another finger may take over from the playing one, which holds [cells] cells of a chain (1 also for
     * a button, 0 for nothing). A chain of two or more is never taken. A single cell is, once its finger has rested
     * on it for [REST_MS], or when the other finger [drags] and this one has not.
     */
    fun yields(cells: Int, drags: Boolean, now: Long): Boolean = when {
        activeId == NONE || cells == 0 -> true
        cells >= 2 -> false
        else -> now - restMs >= REST_MS || (drags && !dragging)
    }

    /** A finger that does not play is at ([x], [y]): where it rested if it has now moved past [slop], else null. */
    fun waits(id: Int, x: Float, y: Float, slop: Float): Pair<Float, Float>? {
        val from = waiting.getOrPut(id) { Pair(x, y) }
        return if (hypot(x - from.first, y - from.second) > slop) from else null
    }

    /** True when the finger that lifted was the one that plays. */
    fun onPointerUp(id: Int): Boolean {
        waiting.remove(id)
        if (activeId == NONE || id != activeId) return false
        reset()
        return true
    }

    fun reset() { activeId = NONE; waiting.clear() }

    companion object {
        const val NONE = -1
        /** A finger this long in one place is resting, not tapping. */
        const val REST_MS = 300L
    }
}
