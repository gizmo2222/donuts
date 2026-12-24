package com.donuts.game

import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** The board played with TalkBack: double-taps on single donuts (B54) and what the game tells about them (B53). */
@RunWith(RobolectricTestRunner::class)
class BoardAccessTest : GameInputTestBase() {

    private val said = mutableListOf<String>()

    private fun talkBackOn() {
        val am = shadowOf(TestViews.app().getSystemService(AccessibilityManager::class.java))
        am.setEnabled(true); am.setTouchExplorationEnabled(true)
    }

    /** A planted board with TalkBack on; every line for it lands in [said]. */
    private fun listening(rows: List<String> = layout): GameView {
        talkBackOn()
        return planted(rows).also { v -> v.accessVoice = { said += it } }
    }

    private fun press(v: GameView, r: Int, c: Int): Boolean =
        v.access.performAction(ACCESS_CELL + r * v.board.cols + c, AccessibilityNodeInfo.ACTION_CLICK, null)

    private fun tick(v: GameView) { TestViews.advance(ACCESS_TICK_MS); v.tickAccess(TestViews.now()) }

    /** What is told once the board stands still again. */
    private fun newsAfter(v: GameView): String { said.clear(); runUntilIdle(v); tick(v); return said.joinToString(" ") }

    @Test
    fun everyDonutIsANodeThatNamesItsKindRowAndColumn() {
        val v = planted()
        v.board.grid[0][1] = GameCell(DonutType.STRAWBERRY, 0, 1, isBubble = true)
        v.board.grid[0][2] = GameCell(DonutType.CARAMEL, 0, 2, isGolden = true)
        val cells = v.accessNodes().filter { it.id >= ACCESS_CELL }
        assertEquals(36, cells.size)
        assertEquals("Strawberry, row 1, column 1", cells[0].label)
        assertEquals("Strawberry in a bubble, row 1, column 2", cells[1].label)
        assertEquals("Golden donut, goes with any kind, row 1, column 3", cells[2].label)
        assertEquals("Vanilla, row 6, column 6", cells[35].label)
        assertTrue(cells.all { it.clickable })
        val (x, y) = TestViews.cellCenter(v, 2, 3)
        assertEquals(listOf(cells[15]), cells.filter { it.bounds.contains(x, y) })
    }

    @Test
    fun threeDonutsAndTheLastOneAgainPop() {
        val v = listening()
        assertTrue(press(v, 0, 0))
        assertEquals("Chain started: strawberry. Next: right.", said.last())
        press(v, 0, 1)
        assertEquals("2 in the chain. Next: right.", said.last())
        press(v, 0, 2)
        assertEquals("3 in the chain. Double-tap it again to pop. No matching neighbour.", said.last())
        assertEquals(listOf(Pair(0, 0), Pair(0, 1), Pair(0, 2)), v.dragChain.toList())
        assertTrue(v.accessNodes().first { it.id == ACCESS_CELL + 1 }.selected)
        press(v, 0, 2)
        assertEquals(AnimPhase.POPPING, v.animPhase)
        assertTrue(v.dragChain.isEmpty())
        val news = newsAfter(v)
        assertTrue(news, news.startsWith("3 strawberry donuts popped."))
    }

    @Test
    fun aDonutOfAnotherKindOrTooFarAwayIsRefusedInWords() {
        val v = listening()
        press(v, 0, 0); press(v, 0, 1)
        press(v, 1, 1)
        assertEquals("That is blueberry, the chain is strawberry.", said.last())
        press(v, 3, 3)
        assertEquals("Too far from the last donut, row 1, column 2.", said.last())
        assertEquals(listOf(Pair(0, 0), Pair(0, 1)), v.dragChain.toList())
    }

    @Test
    fun aSecondStartFarFromTheFirstMovesTheStart() {
        val v = listening()
        press(v, 0, 0); press(v, 4, 4)
        assertTrue(said.last(), said.last().startsWith("Chain started: blueberry."))
        assertEquals(listOf(Pair(4, 4)), v.dragChain.toList())
    }

    @Test
    fun theDonutBeforeTheLastTakesTheLastOneBack() {
        val v = listening()
        press(v, 0, 0); press(v, 0, 1); press(v, 0, 2); press(v, 0, 1)
        assertEquals("One taken back, 2 in the chain.", said.last())
        assertEquals(listOf(Pair(0, 0), Pair(0, 1)), v.dragChain.toList())
    }

    @Test
    fun aClosedRingSaysSoAndAnyOfItsDonutsPopsIt() {
        val v = listening(listOf("SSSCBV", "SSSMAC", "MAMBVC", "VCAVMB", "BMCABA", "AVBMCV"))
        press(v, 0, 0); press(v, 0, 1); press(v, 0, 2); press(v, 1, 2); press(v, 1, 1); press(v, 1, 0)
        press(v, 0, 0)
        assertEquals("Ring closed, 6 donuts. Double-tap it again to pop.", said.last())
        assertTrue(v.chainLooped)
        press(v, 3, 3)
        assertEquals("The ring is closed. Double-tap a donut in it to pop.", said.last())
        press(v, 1, 1)
        assertEquals(AnimPhase.POPPING, v.animPhase)
    }

    @Test
    fun aLoneBubblePopsOnItsSecondDoubleTap() {
        val v = listening()
        v.board.grid[2][2] = GameCell(DonutType.MATCHA, 2, 2, isBubble = true)
        press(v, 2, 2)
        assertTrue(said.last(), said.last().startsWith("Chain started: matcha. Double-tap it again to pop the bubble."))
        press(v, 2, 2)
        assertEquals(AnimPhase.POPPING, v.animPhase)
        val news = newsAfter(v)
        assertTrue(news, news.startsWith("Bubble popped, 9 donuts."))
    }

    @Test
    fun oneOrTwoDonutsAreTooFew() {
        val v = listening()
        press(v, 0, 0); press(v, 0, 0)
        assertEquals(AnimPhase.IDLE, v.animPhase)
        assertEquals("Only one. It takes three the same.", newsAfter(v))
        press(v, 0, 0); press(v, 0, 1); press(v, 0, 1)
        assertEquals("Only two. It takes three the same.", newsAfter(v))
        assertTrue(v.dragChain.isEmpty())
    }

    @Test
    fun aPressWhileTheDonutsMoveIsRefusedInWords() {
        val v = listening()
        v.animPhase = AnimPhase.DROPPING
        press(v, 0, 0)
        assertEquals(listOf("Wait, the donuts are moving."), said)
        assertTrue(v.dragChain.isEmpty())
    }

    @Test
    fun aPanelLetsAStandingChainGo() {
        for (button in listOf(ACCESS_SETTINGS, ACCESS_STICKERS)) {
            val v = listening()
            press(v, 0, 0); press(v, 0, 1)
            v.access.performAction(button, AccessibilityNodeInfo.ACTION_CLICK, null)
            assertTrue(v.settingsOpen || v.stickersOpen)
            assertTrue(v.dragChain.isEmpty())
        }
    }

    @Test
    fun aFingerStillPlaysAfterADoubleTap() {
        val v = listening()
        press(v, 4, 4)
        drag(v, 0 to 0, 0 to 1, 0 to 2)
        assertEquals(AnimPhase.POPPING, v.animPhase)
    }

    @Test
    fun newsWaitsForTheDonutsAndIsNotKeptWithoutAService() {
        val v = planted().also { it.accessVoice = { l -> said += l } }
        v.tell("Nobody listens.", TestViews.now())
        talkBackOn()
        tick(v)
        assertTrue(said.toString(), said.isEmpty())
        v.animPhase = AnimPhase.POPPING
        v.tell("Popped.", TestViews.now())
        tick(v)
        assertTrue(said.isEmpty())
        v.animPhase = AnimPhase.IDLE
        tick(v)
        assertEquals(listOf("Popped."), said)
    }

    @Test
    fun theVoiceCheersAreSilentWhileTalkBackSpeaks() {
        val spoken = mutableListOf<String>()
        val v = TestViews.quietView()
        v.prefs.soundEnabled = true
        v.voice = object : Speaker {
            override var state = VoiceState.READY
            override fun speak(line: String) { spoken += line }
        }
        v.say("Hooray!", TestViews.now())
        assertEquals(listOf("Hooray!"), spoken)
        talkBackOn()
        TestViews.advance(60_000)
        v.say("Yummy!", TestViews.now())
        assertEquals(1, spoken.size)
    }

    @Test
    fun aPressBesideTheDonutsTellsTheStandingChainAndKeepsIt() {
        val v = listening()
        TestViews.frames(v, TestViews.canvas(v), 1)      // the counter and the goal get their places when they are drawn
        val beside = setOf(ACCESS_COUNTER, ACCESS_PROMPT, ACCESS_BOARD)
        fun nodes() = v.accessNodes().filter { it.id in beside }
        assertTrue("nothing to press without a chain", nodes().none { it.clickable })
        press(v, 0, 0); press(v, 0, 1)
        assertTrue(nodes().map { it.id }.containsAll(listOf(ACCESS_COUNTER, ACCESS_BOARD)))
        for (n in nodes()) {
            said.clear()
            assertTrue(v.access.performAction(n.id, AccessibilityNodeInfo.ACTION_CLICK, null))
            assertEquals(listOf("Your chain: 2 donuts, strawberry, the last in row 1, column 2. Next: right."), said)
            assertEquals(listOf(Pair(0, 0), Pair(0, 1)), v.dragChain.toList())
            assertEquals("no button", "android.view.View", v.access.createAccessibilityNodeInfo(n.id)!!.className)
        }
        press(v, 0, 2)
        v.access.performAction(ACCESS_COUNTER, AccessibilityNodeInfo.ACTION_CLICK, null)
        assertTrue(said.last(), said.last().contains("Double-tap the last one to pop."))
        press(v, 0, 2)
        assertEquals("and it still pops", AnimPhase.POPPING, v.animPhase)
    }

    @Test
    fun noHintIsPickedBehindAnOpenPanel() {
        val v = listening()
        v.settingsOpen = true
        v.lastActionMs = TestViews.now() - v.prefs.hintDelayMs
        v.updateHint(TestViews.now())
        assertTrue(v.hintCells.isEmpty())
        v.settingsOpen = false
        v.updateHint(TestViews.now())
        assertTrue(v.hintCells.isNotEmpty())
    }

    @Test
    fun aHintThatStoodBeforeTalkBackCameOnIsTold() {
        val v = planted().also { v -> v.accessVoice = { said += it } }
        v.hintCells = listOf(Pair(0, 0), Pair(0, 1), Pair(0, 2))
        tick(v)
        assertTrue(said.isEmpty())
        talkBackOn()
        tick(v); tick(v)
        assertTrue(said.toString(), said.any { it.startsWith("Hint: strawberry") })
    }

    @Test
    fun aHintIsToldInWords() {
        val v = listening()
        v.hintCells = listOf(Pair(0, 0), Pair(0, 1), Pair(0, 2))
        assertEquals("Hint: strawberry, row 1 column 1, row 1 column 2, row 1 column 3.", v.hintWords())
        v.hintCells = emptyList()
        assertNull(v.hintWords())
    }
}
