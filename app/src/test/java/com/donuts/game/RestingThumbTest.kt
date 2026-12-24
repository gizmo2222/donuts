package com.donuts.game

import android.view.MotionEvent
import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A child holds the phone with a thumb on the glass: who plays then (B44), drags that start beside the board or on
 * a button (B48, B49), a tap that rolls (B58), and a chain that turns into the system's Back swipe (B47).
 */
@RunWith(RobolectricTestRunner::class)
class RestingThumbTest : GameInputTestBase() {
    private val DOWN2 = MotionEvent.ACTION_POINTER_DOWN
    private val UP2 = MotionEvent.ACTION_POINTER_UP
    private val CANCEL = MotionEvent.ACTION_CANCEL

    /** Finger [id] on a cell. */
    private fun on(v: GameView, id: Int, row: Int, col: Int): Triple<Int, Float, Float> {
        val (x, y) = TestViews.cellCenter(v, row, col)
        return Triple(id, x, y)
    }

    /** The thumb (finger 0) in the margin beside row 3. */
    private fun thumb(v: GameView) = Triple(0, v.boardLeft / 2f, v.boardTop + 3.5f * v.cellSize)

    private fun chain(v: GameView) = v.dragChain.toList()

    @Test
    fun aThumbBesideTheBoardGivesWayToTheFingerThatPlays() {
        val v = planted()
        val t = thumb(v)
        send(v, pointers(DOWN, 0, t))
        assertTrue(chain(v).isEmpty())
        send(v, pointers(DOWN2, 1, t, on(v, 1, 0, 0)))
        send(v, pointers(MOVE, 0, t, on(v, 1, 0, 1)))
        send(v, pointers(MOVE, 0, t, on(v, 1, 0, 2)))
        assertEquals(listOf(0 to 0, 0 to 1, 0 to 2), chain(v))
        send(v, pointers(UP2, 1, t, on(v, 1, 0, 2)))
        assertEquals(AnimPhase.POPPING, v.animPhase)
        runUntilIdle(v)

        // The thumb is still there; the finger plays again, and again
        send(v, pointers(DOWN2, 1, t, on(v, 1, 5, 5)))
        assertEquals(listOf(5 to 5), chain(v))
        assertEquals(1, v.chainPointer.activeId)
    }

    @Test
    fun aThumbOnADonutGivesWayToADragAtOnce() {
        val v = planted()
        val t = on(v, 0, 5, 5)
        send(v, pointers(DOWN, 0, t))
        send(v, pointers(DOWN2, 1, t, on(v, 1, 0, 0)))
        assertEquals("two quick taps: the first one counts", listOf(5 to 5), chain(v))
        send(v, pointers(MOVE, 0, t, on(v, 1, 0, 1)))
        assertEquals(listOf(0 to 0, 0 to 1), chain(v))
        send(v, pointers(MOVE, 0, t, on(v, 1, 0, 2)))
        send(v, pointers(UP2, 1, t, on(v, 1, 0, 2)))
        assertEquals(AnimPhase.POPPING, v.animPhase)
    }

    @Test
    fun aThumbThatRestsOnADonutGivesWayToATapToo() {
        val v = planted()
        v.board.markBubble(2, 2)
        val t = on(v, 0, 5, 5)
        send(v, pointers(DOWN, 0, t))
        TestViews.advance(ChainPointer.REST_MS)
        send(v, pointers(DOWN2, 1, t, on(v, 1, 2, 2)))
        assertEquals(listOf(2 to 2), chain(v))
        send(v, pointers(UP2, 1, t, on(v, 1, 2, 2)))
        assertEquals("the bubble pops", AnimPhase.POPPING, v.animPhase)
    }

    @Test
    fun aRunningChainIsNeverTaken() {
        val v = planted()
        drag(v, 0 to 0, 0 to 1, release = false)
        val f = on(v, 0, 0, 1)
        TestViews.advance(5_000L)
        send(v, pointers(DOWN2, 1, f, on(v, 1, 5, 5)))
        send(v, pointers(MOVE, 0, f, on(v, 1, 5, 4)))
        send(v, pointers(MOVE, 0, f, on(v, 1, 5, 3)))
        assertEquals(listOf(0 to 0, 0 to 1), chain(v))
        send(v, pointers(UP2, 1, f, on(v, 1, 5, 3)))
        send(v, pointers(MOVE, 0, on(v, 0, 0, 2)))
        assertEquals(listOf(0 to 0, 0 to 1, 0 to 2), chain(v))
    }

    @Test
    fun aThumbThatDriftedDoesNotStealTheNextTap() {
        val v = planted()
        send(v, pointers(DOWN, 0, thumb(v)))
        send(v, pointers(DOWN2, 1, thumb(v), on(v, 1, 0, 0)))
        send(v, pointers(MOVE, 0, thumb(v), on(v, 1, 0, 1)))
        val drifted = on(v, 0, 3, 0)                    // onto the board while the other finger plays
        send(v, pointers(MOVE, 0, drifted, on(v, 1, 0, 1)))
        assertEquals(listOf(0 to 0, 0 to 1), chain(v))
        send(v, pointers(UP2, 1, drifted, on(v, 1, 0, 1)))
        send(v, pointers(MOVE, 0, drifted))
        assertTrue(chain(v).isEmpty())
        send(v, pointers(DOWN2, 1, drifted, on(v, 1, 5, 5)))
        send(v, pointers(MOVE, 0, drifted, on(v, 1, 5, 5)))
        assertEquals(listOf(5 to 5), chain(v))
        assertEquals(1, v.chainPointer.activeId)
    }

    @Test
    fun aDragThatStartsBesideTheBoardPlaysFromTheFirstDonutItReaches() {
        val v = planted()
        TestViews.touch(v, DOWN, v.boardLeft / 2f, v.boardTop + v.cellSize / 2f)
        assertTrue(chain(v).isEmpty())
        at(v, MOVE, 0, 0); at(v, MOVE, 0, 1); at(v, MOVE, 0, 2)
        assertEquals(listOf(0 to 0, 0 to 1, 0 to 2), chain(v))
        at(v, UP, 0, 2)
        assertEquals(AnimPhase.POPPING, v.animPhase)
    }

    @Test
    fun aDragThatStartsBesideTheBoardWhileItDropsPlaysOnceThePiecesLand() {
        val v = planted()
        drag(v, 0 to 0, 0 to 1, 0 to 2)
        assertEquals(AnimPhase.POPPING, v.animPhase)
        TestViews.touch(v, DOWN, v.boardLeft / 2f, v.boardTop + 4.5f * v.cellSize)
        at(v, MOVE, 4, 0)
        assertTrue(v.fingerHeld)
        runUntilIdle(v)
        assertEquals(4 to 0, v.dragChain.firstOrNull())
    }

    @Test
    fun aTapThatRollsOverTheEdgeOfItsDonutIsStillATap() {
        val v = planted()
        v.board.markBubble(2, 2)
        val (x, y) = TestViews.cellCenter(v, 2, 2)
        val edge = x + v.cellSize / 2f - 1f
        TestViews.touch(v, DOWN, edge, y)
        TestViews.touch(v, MOVE, edge + v.touchSlop - 0.5f, y)
        assertEquals(listOf(2 to 2), chain(v))
        TestViews.touch(v, UP, edge + v.touchSlop - 0.5f, y)
        assertEquals("the bubble pops", AnimPhase.POPPING, v.animPhase)
    }

    @Test
    fun slidingOffTheStarOrTheGearLetsGoAndMayPlay() {
        for (gear in listOf(false, true)) {
            val v = planted()
            val r = if (gear) v.settingsBtnRect else v.stickersBtnRect
            TestViews.touch(v, DOWN, r.centerX(), r.centerY())
            at(v, MOVE, 0, 0); at(v, MOVE, 0, 1)
            assertEquals(listOf(0 to 0, 0 to 1), chain(v))
            TestViews.touch(v, MOVE, r.centerX(), r.centerY())
            TestViews.touch(v, UP, r.centerX(), r.centerY())
            assertFalse("the finger left the button before", v.stickersOpen || v.settingsOpen)
        }
    }

    @Test
    fun aThumbOnTheStarDoesNotKeepTheBoardShut() {
        val v = planted()
        val star = Triple(0, v.stickersBtnRect.centerX(), v.stickersBtnRect.centerY())
        send(v, pointers(DOWN, 0, star))
        TestViews.advance(ChainPointer.REST_MS)
        send(v, pointers(DOWN2, 1, star, on(v, 1, 0, 0)))
        assertEquals(listOf(0 to 0), chain(v))
        send(v, pointers(UP2, 0, star, on(v, 1, 0, 0)))
        assertFalse(v.stickersOpen)
        assertEquals(listOf(0 to 0), chain(v))
    }

    @Test
    fun aTapOnTheGearWorksWithAThumbOnTheGlass() {
        val v = planted()
        val gear = Triple(1, v.settingsBtnRect.centerX(), v.settingsBtnRect.centerY())
        send(v, pointers(DOWN, 0, thumb(v)))
        send(v, pointers(DOWN2, 1, thumb(v), gear))
        send(v, pointers(UP2, 1, thumb(v), gear))
        assertTrue(v.settingsOpen)
    }

    @Test
    fun aPanelButtonWorksWithAThumbOnTheGlass() {
        val v = planted()
        send(v, pointers(DOWN, 0, thumb(v)))
        v.settingsOpen = true
        slidePanels(v)
        val done = Triple(1, v.settingsCloseRect.centerX(), v.settingsCloseRect.centerY())
        send(v, pointers(DOWN2, 1, thumb(v), done))
        send(v, pointers(UP2, 1, thumb(v), done))
        assertFalse(v.settingsOpen)
    }

    @Test
    fun theCardClosesUnderASecondFinger() {
        val v = planted()
        send(v, pointers(DOWN, 0, thumb(v)))
        TestViews.advance(1_000L)
        v.showSomeoneMs = TestViews.now()
        send(v, pointers(DOWN2, 1, thumb(v), on(v, 1, 2, 2)))
        assertTrue("not before the guard", v.showSomeoneMs >= 0)
        send(v, pointers(UP2, 1, thumb(v), on(v, 1, 2, 2)))
        TestViews.advance(SHOW_CARD_GUARD_MS)
        send(v, pointers(DOWN2, 1, thumb(v), on(v, 1, 2, 2)))
        assertEquals(-1L, v.showSomeoneMs)
        assertTrue("that tap was for the card", chain(v).isEmpty())
    }

    @Test
    fun aPressThatRollsOverTheRimOfTheStarOrTheGearStillOpensIt() {
        for (gear in listOf(false, true)) {
            val v = planted()
            val r = if (gear) v.settingsBtnRect else v.stickersBtnRect
            val x = r.centerX(); var rim = r.centerY()
            while (v.hudHit(x, rim + 1f) != 0) rim += 1f
            val out = rim + v.touchSlop - 0.5f
            TestViews.touch(v, DOWN, x, rim)
            TestViews.touch(v, MOVE, x, out)
            TestViews.touch(v, UP, x, out)
            assertTrue(if (gear) v.settingsOpen else v.stickersOpen)
        }
    }

    @Test
    fun aFingerThatIsFarAlongStartsItsChainWhereItIs() {
        val v = planted()
        val t = on(v, 0, 5, 5)
        send(v, pointers(DOWN, 0, t))
        val slid = Triple(0, t.second - v.touchSlop - 2f, t.third)
        send(v, pointers(MOVE, 0, slid))
        send(v, pointers(DOWN2, 1, slid, on(v, 1, 3, 0)))
        send(v, pointers(MOVE, 0, slid, on(v, 1, 2, 0)))
        send(v, pointers(MOVE, 0, slid, on(v, 1, 1, 0)))
        assertEquals("the thumb still counts", listOf(5 to 5), chain(v))
        TestViews.advance(400)
        send(v, pointers(MOVE, 0, slid, on(v, 1, 0, 0)))
        assertEquals(listOf(0 to 0), chain(v))
        send(v, pointers(MOVE, 0, slid, on(v, 1, 0, 1)))
        send(v, pointers(MOVE, 0, slid, on(v, 1, 0, 2)))
        assertEquals(listOf(0 to 0, 0 to 1, 0 to 2), chain(v))
    }

    @Test
    fun aPalmLiftedAtTheScreenEdgeIsNoBackSwipe() {
        val v = planted()
        val palm = Triple(0, v.boardLeft + 1f, v.boardTop + 0.5f * v.cellSize)
        assertTrue("near enough to the edge to look like one", palm.second < 48f)
        send(v, pointers(DOWN, 0, palm))
        send(v, pointers(DOWN2, 1, palm, on(v, 1, 3, 3)))
        send(v, pointers(UP2, 0, palm, on(v, 1, 3, 3), flags = MotionEvent.FLAG_CANCELED))
        assertFalse("Back leaves at once", v.onBackPressed())
    }

    @Test
    fun aCardNeverTakesTheChainOutOfTheHand() {
        val v = planted()
        val c = TestViews.canvas(v)
        at(v, DOWN, 0, 0); at(v, MOVE, 0, 1)
        v.showSomeonePending = SHOW_BOX
        TestViews.frames(v, c, 3)
        assertEquals(-1L, v.showSomeoneMs)
        assertEquals(2, v.dragChain.size)
        at(v, UP, 0, 1)
        TestViews.frames(v, c, 60)
        assertTrue("it comes after the lift", v.showSomeoneMs >= 0)
    }

    @Test
    fun aLiftTheSystemCallsAPalmPlaysNothing() {
        val v = planted()
        val t = thumb(v)
        send(v, pointers(DOWN, 0, t))
        send(v, pointers(DOWN2, 1, t, on(v, 1, 0, 0)))
        send(v, pointers(MOVE, 0, t, on(v, 1, 0, 1)))
        send(v, pointers(MOVE, 0, t, on(v, 1, 0, 2)))
        assertEquals(3, v.dragChain.size)
        send(v, pointers(UP2, 1, t, on(v, 1, 0, 2), flags = MotionEvent.FLAG_CANCELED))
        assertTrue(chain(v).isEmpty())
        assertEquals(AnimPhase.IDLE, v.animPhase)
        assertTrue("not even the refused wobble", v.wobbleCells.isEmpty())
    }

    @Test
    fun playStartsUnderAnyFinger() {
        var plays = 0
        val home = MainView(TestViews.app()) { plays++ }
        home.measure(View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(2400, View.MeasureSpec.EXACTLY))
        home.layout(0, 0, 1080, 2400)
        fun send(e: MotionEvent) { try { home.onTouchEvent(e) } finally { e.recycle() } }
        val corner = Triple(0, 4f, 2_000f)
        val play = Triple(1, home.playRect.centerX(), home.playRect.centerY())
        send(pointers(DOWN, 0, corner))
        send(pointers(DOWN2, 1, corner, play))
        send(pointers(UP2, 0, corner, play))
        assertEquals("the thumb lifted, not the finger on Play", 0, plays)
        send(pointers(UP, 0, play))
        assertEquals(1, plays)

        send(pointers(DOWN, 0, corner))
        send(pointers(DOWN2, 1, corner, play))
        send(pointers(UP2, 1, corner, play, flags = MotionEvent.FLAG_CANCELED))
        assertEquals("a palm is no tap", 1, plays)
    }

    /** The system takes over a drag that began at [x], [y] and turned into its Back swipe. */
    private fun swipeTakenOver(v: GameView, x: Float, y: Float) {
        TestViews.touch(v, DOWN, x, y)
        TestViews.touch(v, MOVE, x + v.cellSize, y)
        TestViews.touch(v, CANCEL, x + v.cellSize, y)
        TestViews.advance(200)
    }

    @Test
    fun aChainThatTurnsIntoTheBackSwipeKeepsTheGameOnceAndASecondSwipeLeaves() {
        for (right in listOf(false, true)) {
            val v = planted()
            val x = if (right) v.surfaceW - 3f else 3f
            val y = v.boardTop + v.cellSize / 2f
            swipeTakenOver(v, x, y)
            assertTrue(chain(v).isEmpty())
            assertTrue("dropped", v.onBackPressed())
            swipeTakenOver(v, x, y)
            assertFalse("meant", v.onBackPressed())
        }
    }

    /** A drag from [x], [y] into the board that is over at once; Back may come [thenMs] behind it. */
    private fun flick(v: GameView, x: Float, y: Float, thenMs: Long = 100) {
        val inward = if (x < v.surfaceW / 2f) v.cellSize else -v.cellSize
        TestViews.touch(v, DOWN, x, y)
        TestViews.touch(v, MOVE, x + inward, y)
        TestViews.touch(v, UP, x + inward, y)
        TestViews.advance(thenMs)
    }

    @Test
    fun aFlickTooQuickForTheSystemToTakeOverKeepsTheGameOnceToo() {
        for (right in listOf(false, true)) {
            val v = planted()
            val x = if (right) v.surfaceW - 3f else 3f
            val y = v.boardTop + v.cellSize / 2f
            flick(v, x, y)
            assertTrue("dropped", v.onBackPressed())
            flick(v, x, y)
            assertFalse("meant", v.onBackPressed())
        }
    }

    @Test
    fun anOrdinaryLiftDoesNotHoldBackUp() {
        val v = planted()
        val y = v.boardTop + v.cellSize / 2f
        flick(v, 3f, y, thenMs = 1_500)
        assertFalse("long after the drag", v.onBackPressed())
        TestViews.touch(v, DOWN, 3f, y)
        TestViews.touch(v, UP, 4f, y)
        assertFalse("after a tap", v.onBackPressed())
        val (x, mid) = TestViews.cellCenter(v, 3, 3)
        flick(v, x, mid)
        assertFalse("after a drag in the middle of the board", v.onBackPressed())
    }

    @Test
    fun backLeavesAtOnceWhenNoChainWasInvolved() {
        val v = planted()
        assertFalse("the Back button", v.onBackPressed())
        swipeTakenOver(v, 3f, v.boardTop + v.cellSize * 6f + 40f)
        assertFalse("a swipe below the board", v.onBackPressed())
        val (x, y) = TestViews.cellCenter(v, 3, 3)
        swipeTakenOver(v, x, y)
        assertFalse("a touch cancelled in the middle of the board", v.onBackPressed())
        assertNotEquals("the game is still there", 0, v.board.rows)
    }
}
