package com.donuts.game

import android.os.Bundle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Saves that come in the middle of a move (B36). Drawing and saving share the main thread, so a save can only
 * fall between two frames; whichever two they are, it must write a whole, settled board and bank each donut once.
 */
@RunWith(RobolectricTestRunner::class)
class SaveRaceTest {

    @Test fun aSaveWithAChainMidPopIsWholeAndBanked() {
        val v = TestViews.quietView()
        TestViews.playHintChain(v)
        val out = Bundle()
        v.saveState(out)
        assertNotNull(out.getIntArray("board.cells"))
        assertEquals(TestViews.total(v), out.getInt("board.sessionSaved"))
    }

    @Test fun savingToPrefsMidPopBanksTheDonuts() {
        val v = TestViews.quietView()
        TestViews.playHintChain(v)
        v.saveToPrefs()
        assertNotNull(SavedBoard.decode(v.prefs.savedBoard))
        assertEquals(TestViews.total(v), v.prefs.lifetimeDonuts)
    }

    @Test fun savesBetweenAnyTwoFramesAreAlwaysWholeSettledBoards() {
        val v = TestViews.quietView()
        val c = TestViews.canvas(v)
        var lastSaved = 0
        repeat(40) { round ->
            // Popping, falling, a cascade or settled: each round saves a little later into the move
            if (!v.board.hasValidMoves()) v.board.shuffle()
            TestViews.playHintChain(v)
            TestViews.frames(v, c, round % 20, stepMs = 50L)
            val out = Bundle()
            v.saveState(out)
            val saved = out.getInt("board.sessionSaved")
            assertTrue("the banked count never goes back", saved >= lastSaved)
            lastSaved = saved
            val fresh = TestViews.quietView(seed = 2)
            assertTrue("every save restores", fresh.restoreState(out))
            assertTrue("no half-cleared board is saved", fresh.board.findMatches().isEmpty())
            assertEquals(saved, fresh.board.totalCleared)
        }
        assertTrue(lastSaved >= 40 * 3)
        assertEquals("every donut is banked once", lastSaved, v.prefs.lifetimeDonuts)
    }
}
