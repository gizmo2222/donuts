package com.donuts.game

import com.donuts.game.Stillness.Companion.EASE_MS
import com.donuts.game.Stillness.Companion.REST_AFTER_MS
import com.donuts.game.Stillness.Companion.WAKE_MS
import org.junit.Assert.*
import org.junit.Test

/** When a screen may stop drawing, and how its idle loops wind down and up around that (B43). */
class StillnessTest {
    private val s = Stillness()
    private val t0 = 5_000L

    @Test fun aScreenNeverStirredIsLivelyAndNotAtRest() {
        for (now in listOf(0L, t0, 10_000_000L)) { assertFalse(s.atRest(now)); assertEquals(1f, s.liveliness(now), 0f) }
    }

    @Test fun itComesToRestOnlyAfterTheWholeWait() {
        s.stir(t0)
        assertFalse(s.atRest(t0 + REST_AFTER_MS - 1))
        assertTrue(s.atRest(t0 + REST_AFTER_MS))
    }

    @Test fun everyStirStartsTheWaitAgain() {
        s.stir(t0); s.stir(t0 + 20_000)
        assertFalse(s.atRest(t0 + REST_AFTER_MS))
        assertTrue(s.atRest(t0 + 20_000 + REST_AFTER_MS))
    }

    @Test fun theLoopsEaseOutJustBeforeItRests() {
        s.stir(t0)
        assertEquals(1f, s.liveliness(t0 + REST_AFTER_MS - EASE_MS), 0f)
        var last = 1f
        for (ms in 0..EASE_MS step 16) {
            val l = s.liveliness(t0 + REST_AFTER_MS - EASE_MS + ms)
            assertTrue("never livelier while easing out", l <= last)
            assertTrue("no jump", last - l < 0.05f)
            last = l
        }
        assertEquals(0f, s.liveliness(t0 + REST_AFTER_MS), 0f)
    }

    @Test fun aStirAfterRestSwingsThemBackUpInsteadOfJumping() {
        s.stir(t0)
        val back = t0 + REST_AFTER_MS + 60_000
        s.stir(back)
        assertFalse(s.atRest(back))
        assertEquals(0f, s.liveliness(back), 0f)
        assertEquals(0.5f, s.liveliness(back + WAKE_MS / 2), 0.01f)
        assertEquals(1f, s.liveliness(back + WAKE_MS), 0f)
    }

    @Test fun aStirWhileEasingOutGoesOnFromWhereTheLoopsAre() {
        s.stir(t0)
        val mid = t0 + REST_AFTER_MS - EASE_MS / 2
        val before = s.liveliness(mid)
        s.stir(mid)
        assertEquals(before, s.liveliness(mid), 0.001f)
        s.stir(mid + 16)     // the next frame of an animation stirs again: the swing up carries on
        assertTrue(s.liveliness(mid + 32) > before)
        assertEquals(1f, s.liveliness(mid + WAKE_MS), 0f)
    }

    /** Draws a frame every 16 ms from [from] for [ms]; the idle clock may slow down, never jump or go back. */
    private fun draw(from: Long, ms: Long): Long {
        var now = from
        while (now < from + ms) {
            val before = s.idle(now)
            now += 16; s.frame(now)
            assertTrue("at most the 16 ms that passed", s.idle(now) - before in 0L..17L)
        }
        return now
    }

    @Test fun theIdleClockIsTheRealClockWhileTheScreenIsInUse() {
        s.frame(t0); s.stir(t0)
        val end = draw(t0, 20_000)
        assertEquals(end, s.idle(end))
    }

    @Test fun theIdleClockStopsSoftlyAtRestAndGoesOnFromThere() {
        s.frame(t0); s.stir(t0)
        val end = draw(t0, REST_AFTER_MS)
        val stopped = s.idle(end)
        assertTrue("it slowed down on the way", stopped < end - EASE_MS / 3)
        val back = end + 3_600_000       // nothing is drawn for an hour
        s.stir(back); s.frame(back)
        assertEquals("it did not move meanwhile", stopped.toDouble(), s.idle(back).toDouble(), 20.0)
        val later = draw(back, 1_000)
        assertTrue(s.idle(later) - stopped in 700L..1_020L)
    }
}
