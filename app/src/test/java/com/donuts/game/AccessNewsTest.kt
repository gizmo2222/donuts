package com.donuts.game

import org.junit.Assert.*
import org.junit.Test

/** News for TalkBack is kept until the donuts stand still, and screen words become words to hear (B53). */
class AccessNewsTest {

    @Test
    fun aLineWaitsForTheDonutsToStandStillAndIsSaidOnce() {
        val n = AccessNews()
        n.add("Popped.", 1000)
        assertNull(n.take(1500, still = false))
        assertEquals("Popped.", n.take(1600, still = true))
        assertNull(n.take(1700, still = true))
    }

    @Test
    fun linesThatArriveTogetherAreSaidAsOneAndALongCascadeDoesNotHoldThemForever() {
        val n = AccessNews()
        n.add("Popped.", 1000)
        n.add("Two more.", 2500)
        assertNull(n.take(1000 + AccessNews.HOLD_MS - 1, still = false))
        assertEquals("Popped. Two more.", n.take(1000 + AccessNews.HOLD_MS, still = false))
    }

    @Test
    fun theWaitStartsAnewWithTheFirstLineAfterATake() {
        val n = AccessNews()
        n.add("One.", 0); n.take(0, still = true)
        n.add("Two.", 5000)
        assertNull(n.take(5000 + AccessNews.HOLD_MS - 1, still = false))
    }

    @Test
    fun blankAndRepeatedLinesAddNothing() {
        val n = AccessNews()
        n.add("  ", 0)
        assertNull(n.take(9000, still = true))
        n.add("Shuffle time!", 0); n.add("Shuffle time! ", 10)
        assertEquals("Shuffle time!", n.take(20, still = true))
    }

    @Test
    fun screenWordsBecomeWordsToHear() {
        assertEquals("Ring!", AccessWords.plain("RING!"))
        assertEquals("Super chain!", AccessWords.plain("SUPER\nCHAIN! \u2605"))
        assertEquals("Bessie is here!", AccessWords.plain("Bessie is here!"))
        assertEquals("Only one. It takes three the same.", AccessWords.tooShort(1))
        assertEquals("Only two. It takes three the same.", AccessWords.tooShort(2))
    }
}
