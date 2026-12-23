package com.donuts.game

import android.view.MotionEvent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The game screen stops drawing when it is left alone, never in the middle of something (B43). */
@RunWith(RobolectricTestRunner::class)
class RestTest {
    private val restMs = Stillness.REST_AFTER_MS

    /** Draws a frame every [step] ms for [ms]; far fewer than on a device, to keep the tests quick. */
    private fun watch(v: GameView, ms: Long, step: Long = 250L) {
        val c = TestViews.canvas(v)
        repeat((ms / step).toInt()) { TestViews.advance(step); shadowOf(c).resetCanvasHistory(); v.draw(c) }
    }

    private fun atRest(v: GameView) = v.stillness.atRest(TestViews.now())

    @Test fun aBoardLeftAloneComesToRestAndAFingerWakesIt() {
        val v = TestViews.quietView()
        v.prefs.hintDelayMs = 0L      // a hint would start the wait again (see below)
        v.stir()
        watch(v, restMs - 1000)
        assertFalse(atRest(v))
        watch(v, 2000)
        assertTrue(atRest(v))
        val stopped = v.stillness.idle(TestViews.now())
        TestViews.advance(60_000); v.stillness.frame(TestViews.now())
        assertEquals("the idle loops stand still", stopped, v.stillness.idle(TestViews.now()))
        TestViews.touchRaw(v, MotionEvent.ACTION_DOWN, 1f, 1f)
        assertFalse(atRest(v))
        watch(v, 1000)
        val going = v.stillness.idle(TestViews.now())
        watch(v, 1000)
        assertEquals("and run on at full speed", going + 1000, v.stillness.idle(TestViews.now()))
    }

    @Test fun nothingRestsWhileAMoveIsPlayingOut() {
        val v = TestViews.quietView()
        v.stir()
        TestViews.advance(restMs - 100)
        TestViews.playHintChain(v)
        assertTrue(v.underWay())
        watch(v, 400)
        assertFalse("the pop and the fall keep the frames coming", atRest(v))
        watch(v, 20_000)
        assertFalse(v.underWay())
        watch(v, restMs)
        assertTrue(atRest(v))
    }

    @Test fun aHintGetsItsFullTimeBeforeTheScreenRests() {
        val v = TestViews.quietView()
        v.prefs.hintDelayMs = 5000L
        v.stir()
        v.lastActionMs = TestViews.now()
        watch(v, 8000)
        assertTrue("the hint is showing", v.hintCells.isNotEmpty())
        watch(v, restMs - 3500)
        assertFalse("the wait started again with the hint", atRest(v))
        watch(v, 5000)
        assertTrue(atRest(v))
    }

    @Test fun theLessonNeverComesToRest() {
        val v = TestViews.quietView(tutorialSeen = false)
        v.stir()
        watch(v, 2 * restMs)
        assertTrue(v.tutorialActive)
        assertFalse(atRest(v))
    }

    @Test fun anOpenPanelRestsOnceItHasSlidIn() {
        val v = TestViews.quietView()
        v.stir()
        v.settingsOpen = true
        watch(v, 100, 50L)
        assertTrue("sliding in", v.underWay())
        watch(v, 1000, 50L)
        assertFalse(v.underWay())
        watch(v, restMs)
        assertTrue(atRest(v))
    }

    @Test fun talkBackMovingAroundCountsAsSomeoneBeingThere() {
        val v = TestViews.quietView()
        var played = 0
        v.onPlayed = { played++ }
        v.stir()
        TestViews.advance(restMs)
        assertTrue(atRest(v))
        val id = v.accessNodes().first().id
        assertTrue(v.access.performAction(id, android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null))
        assertFalse(atRest(v))
        assertEquals(1, played)
    }

    @Test fun theCounterAndTheMeterRunAsFastAtAnyFrameRate() {
        fun after(step: Long): Pair<Int, Float> {
            val v = TestViews.quietView()
            v.board.donutsCleared[DonutType.values()[0]] = 60
            v.party = PartyState(meter = PartyMeter.FILL / 2)
            val c = TestViews.canvas(v)
            TestViews.frame(v, c)
            TestViews.frames(v, c, (480 / step).toInt(), step)
            return v.displayedCount to v.partyShownFill
        }
        val (at60, fill60) = after(16L)
        val (at120, fill120) = after(8L)
        assertTrue("$at60 at 60 Hz, $at120 at 120 Hz", kotlin.math.abs(at60 - at120) <= 2)
        assertEquals(fill60, fill120, 0.02f)
    }
}
