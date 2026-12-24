package com.donuts.game

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StrayBackTest {
    private val same = StrayBack.SAME_SWIPE_MS
    private val again = StrayBack.AGAIN_MS
    private val flick = StrayBack.FLICK_MS

    @Test fun backAloneLeaves() = assertFalse(StrayBack().drops(1_000L))

    @Test fun theBackOfACancelledDragIsDroppedOnce() {
        val s = StrayBack()
        s.cancelled(1_000L)
        assertTrue(s.drops(1_300L))
        assertFalse("the next Back is meant", s.drops(1_400L))
    }

    @Test fun aSecondSwipeRightAwayAlwaysLeaves() {
        val s = StrayBack()
        s.cancelled(1_000L)
        assertTrue(s.drops(1_300L))
        s.cancelled(2_000L)
        assertFalse(s.drops(1_300L + again))
    }

    @Test fun muchLaterADragIsForgivenAgain() {
        val s = StrayBack()
        s.cancelled(1_000L)
        assertTrue(s.drops(1_300L))
        s.cancelled(60_000L)
        assertTrue(s.drops(60_200L))
    }

    @Test fun aCancelledTouchLongAgoHasNothingToDoWithThisBack() {
        val s = StrayBack()
        s.cancelled(0L)
        assertTrue("a slow swipe", s.drops(same))
        val t = StrayBack()
        t.cancelled(0L)
        assertFalse(t.drops(same + 1))
    }

    @Test fun theBackBehindAQuickFlickIsDroppedOnce() {
        val s = StrayBack()
        s.lifted(1_000L)
        assertTrue(s.drops(1_000L + flick))
        s.lifted(3_000L)
        assertFalse("the second flick is meant", s.drops(3_100L))
    }

    @Test fun anOrdinaryLiftIsSoonForgotten() {
        val s = StrayBack()
        s.lifted(1_000L)
        assertFalse(s.drops(1_001L + flick))
        s.cancelled(10_000L)
        s.lifted(10_500L)
        assertFalse("the later touch counts", s.drops(10_501L + flick))
    }

    @Test fun itWorksRightAfterThePhoneStarted() {
        val s = StrayBack()
        s.cancelled(0L)
        assertTrue(s.drops(0L))
        assertFalse(s.drops(0L))
    }
}
