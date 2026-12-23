package com.donuts.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The board and its chrome on real screen sizes, in dp (density 1, so a pixel is a dp). No Android types. */
class ScreenPlanTest {
    private fun unit(w: Float, h: Float) = (minOf(w, h) / 400f).coerceIn(1f, 1.5f)
    private fun plan(w: Float, h: Float, top: Float = 0f, bottom: Float = 0f) =
        ScreenPlan(0f, top, w, h - top - bottom, unit(w, h))

    @Test fun aPhoneHeldUprightKeepsTheUsualOrder() {
        val p = plan(412f, 915f)
        assertFalse(p.beside)
        assertEquals("the board takes the whole width but the margins", 412f - 24f * 1.03f, p.boardPx, 0.01f)
        assertTrue(p.buttonTop + p.buttonPx < p.boardTop)
        assertTrue(p.boardTop + p.boardPx < p.counterTop)
        assertEquals(p.counterBottom, p.boxTop, 0.01f)
    }

    /** The audit's smallest phone, with the status bar and the three navigation buttons taken off. */
    @Test fun onASmallPhoneTheCounterAndTheBoxShrinkBeforeTheBoard() {
        val p = plan(320f, 569f, top = 24f, bottom = 48f)
        assertFalse(p.beside)
        assertTrue("a donut is ${p.boardPx / 6f} dp", p.boardPx / 6f >= 44f)
        assertEquals("the board lost nothing beyond what the chrome could give", 497f - 24f - (56f + 10f + 88f + 64f) + 32f, p.boardPx, 0.01f)
        assertEquals(88f - 16f - ScreenPlan.UNDER_BOARD, p.counterBottom - p.counterTop, 0.01f)
        assertEquals(64f - 16f, p.boxBottom - p.boxTop, 0.01f)
        assertEquals("the buttons stay big enough to touch", 56f, p.buttonPx, 0.01f)
    }

    @Test fun aPhoneWithRoomGivesNothingUp() {
        val p = plan(360f, 640f)
        assertEquals(336f, p.boardPx, 0.01f)
        assertEquals(56f, p.boardPx / 6f, 0.01f)
        assertTrue(p.counterBottom - p.counterTop >= 88f - ScreenPlan.UNDER_BOARD)
        assertTrue(p.boxBottom - p.boxTop >= 64f)
    }

    /** Android 16 no longer honours the portrait lock on big screens, and split screen can be any shape. */
    @Test fun aWideScreenPutsTheChromeBesideTheBoard() {
        for ((w, h, cell) in listOf(Triple(915f, 412f, 64f), Triple(1280f, 800f, 127f), Triple(841f, 673f, 79f))) {
            val p = plan(w, h); val u = unit(w, h); val n = "${w}x$h"
            assertTrue(n, p.beside)
            assertTrue("$n: a donut is ${p.boardPx / 6f}", p.boardPx / 6f >= cell)
            assertTrue("$n: room for the column", p.chromeRight - p.chromeLeft >= ScreenPlan.COLUMN_MIN * u - 0.01f)
            assertEquals("$n: a clear gap", p.boardLeft - ScreenPlan.COLUMN_GAP * u, p.chromeRight, 0.01f)
            assertEquals("$n: centred", w / 2f, (p.chromeLeft + p.boardLeft + p.boardPx) / 2f, 0.01f)
            assertEquals("$n: buttons at the board's top", p.boardTop, p.buttonTop, 0.01f)
            assertEquals("$n: box at the board's foot", p.boardTop + p.boardPx, p.boxBottom, 0.01f)
            // Down the column: buttons, picture prompt, counter, box, none touching the next
            val stops = listOf(p.buttonTop, p.buttonTop + p.buttonPx, p.chipTop, p.chipBottom, p.counterTop, p.counterBottom, p.boxTop, p.boxBottom)
            assertEquals("$n: $stops", stops.sorted(), stops)
            assertTrue("$n: the counter's gaps match", p.chipTop - p.buttonTop - p.buttonPx >= ScreenPlan.GAP * u - 0.01f && p.boxTop - p.counterBottom >= ScreenPlan.GAP * u - 0.01f)
        }
    }

    @Test fun aSquareOrTallScreenIsNotWorthAColumn() {
        for ((w, h) in listOf(600f to 600f, 673f to 841f, 800f to 1280f, 412f to 400f, 320f to 569f))
            assertFalse("${w}x$h", plan(w, h).beside)
    }

    @Test fun everythingStaysInsideTheSafeAreaOnAnyShape() {
        for (w in 200..1400 step 40) for (h in 200..1400 step 40) {
            val u = unit(w.toFloat(), h.toFloat()); val n = "${w}x$h"
            val p = ScreenPlan(30f, 50f, w.toFloat(), h.toFloat(), u)
            assertTrue("$n: board ${p.boardPx}", p.boardPx >= 0f)
            if (p.boardPx <= 0f) continue
            assertTrue("$n: left", p.chromeLeft >= 30f - 0.01f && p.boardLeft >= 30f - 0.01f)
            assertTrue("$n: right", p.boardLeft + p.boardPx <= 30f + w + 0.01f && p.chromeRight <= 30f + w + 0.01f)
            assertTrue("$n: top", p.boardTop >= 50f - 0.01f && p.buttonTop >= 50f - 0.01f)
            assertTrue("$n: bottom ${p.boxBottom}", p.boxBottom <= 50f + h + 0.01f && p.boardTop + p.boardPx <= 50f + h + 0.01f)
            assertTrue("$n: heights", p.counterBottom >= p.counterTop && p.boxBottom >= p.boxTop && p.chipBottom >= p.chipTop)
        }
    }
}
