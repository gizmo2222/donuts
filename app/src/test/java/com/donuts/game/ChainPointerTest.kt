package com.donuts.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChainPointerTest {
    @Test fun secondFingerIsIgnored() {
        val p = ChainPointer()
        p.onDown(3)
        assertEquals(3, p.activeId)
        assertFalse(p.onPointerUp(7))
        assertEquals(3, p.activeId)
    }

    @Test fun liftingTheActiveFingerReleasesEvenWhenItIsNotIndexZero() {
        val p = ChainPointer()
        p.onDown(0)
        assertTrue(p.onPointerUp(0))
        assertEquals(ChainPointer.NONE, p.activeId)
        assertFalse(p.onPointerUp(1))
    }

    @Test fun resetClears() {
        val p = ChainPointer()
        p.onDown(2); p.reset()
        assertEquals(ChainPointer.NONE, p.activeId)
        assertFalse(p.onPointerUp(2))
    }

    private val slop = 8f
    private val rest = ChainPointer.REST_MS

    @Test fun aTapThatWobblesIsNotADragUntilItPassesTheSlop() {
        val p = ChainPointer()
        p.onDown(0, 100f, 100f, 0L)
        p.onMove(108f, 100f, 10L, slop)
        assertFalse(p.dragging)
        p.onMove(108.1f, 100f, 20L, slop)
        assertTrue(p.dragging)
        p.onMove(100f, 100f, 30L, slop)
        assertTrue("coming back is still a drag", p.dragging)
        p.onDown(0, 100f, 100f, 40L)
        assertFalse("a new touch starts over", p.dragging)
    }

    @Test fun aFingerWithNothingGivesWayAndARunningChainNever() {
        val p = ChainPointer()
        assertTrue("nobody plays", p.yields(cells = 2, drags = false, now = 0L))
        p.onDown(0, 100f, 100f, 0L)
        assertTrue(p.yields(cells = 0, drags = false, now = 1L))
        assertFalse(p.yields(cells = 2, drags = true, now = 60_000L))
    }

    @Test fun oneCellIsGivenUpAfterARestOrToADrag() {
        val p = ChainPointer()
        p.onDown(0, 100f, 100f, 0L)
        assertFalse(p.yields(cells = 1, drags = false, now = rest - 1))
        assertTrue(p.yields(cells = 1, drags = false, now = rest))
        assertTrue("it has not moved and the other finger drags", p.yields(cells = 1, drags = true, now = 1L))
        p.onMove(120f, 100f, 200L, slop)
        assertFalse("both drag: the first one stays", p.yields(cells = 1, drags = true, now = 201L))
        assertFalse("moving starts the rest again", p.yields(cells = 1, drags = false, now = 200L + rest - 1))
        assertTrue(p.yields(cells = 1, drags = false, now = 200L + rest))
    }

    @Test fun aWaitingFingerIsKnownByWhereItRestedOnceItMoves() {
        val p = ChainPointer()
        p.onDown(0, 0f, 0f, 0L)
        assertEquals(null, p.waits(1, 50f, 50f, slop))
        assertEquals(null, p.waits(1, 58f, 50f, slop))
        assertEquals(50f to 50f, p.waits(1, 59f, 50f, slop))
        p.onPointerUp(1)
        assertEquals("a new finger with the same number", null, p.waits(1, 90f, 50f, slop))
    }

    @Test fun howFarAThumbDriftedBeforeATouchDoesNotCount() {
        val p = ChainPointer()
        p.onDown(1, 0f, 0f, 0L)
        p.waits(0, 50f, 50f, slop)
        p.onDown(2, 0f, 0f, 500L)
        assertEquals(null, p.waits(0, 90f, 50f, slop))
        p.waits(0, 90f, 50f, slop)
        p.reset()
        assertEquals(null, p.waits(0, 200f, 50f, slop))
    }
}
