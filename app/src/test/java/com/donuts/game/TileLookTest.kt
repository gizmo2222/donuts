package com.donuts.game

import org.junit.Assert.*
import org.junit.Test

/** Where picture and name go on a sticker, friend or topping tile ([TileLook]). Plain JUnit. */
class TileLookTest {

    @Test fun aTileWithRoomLooksAsItWasDrawn() {
        for (side in listOf(82f, 96f, 140f)) {
            val look = TileLook(side, 1f)
            assertTrue("$side", look.named)
            assertFalse("$side", look.twoLines)
            assertEquals("$side", 1f, look.artScale, 0f)
            assertEquals("$side", 0f, look.artUp, 0f)
            assertEquals("$side", side * 0.15f, look.textSize, 0.31f)
        }
    }

    @Test fun aSmallTileKeepsItsNameReadableAndItsPictureClearOfTwoLines() {
        for (side in 46..81) {
            val look = TileLook(side.toFloat(), 1f)
            assertTrue("$side", look.twoLines)
            assertTrue("$side: ${look.textSize}", look.textSize >= LABEL_MIN_DP)
            assertTrue("$side: picture ${look.artScale}", look.artScale in 0.6f..1f)
            val middle = side * 0.42f - look.artUp                     // tiles draw their picture 0.08 above the middle
            val half = side * 0.3f * look.artScale
            assertTrue("$side: over the top", middle - half >= 0f)
            assertTrue("$side: into the name", middle + half <= side - look.textSize * 2.1f)
        }
    }

    @Test fun theTiniestTilesShowALargerPictureAlone() {
        for (side in 20..45) {
            val look = TileLook(side.toFloat(), 1f)
            assertFalse("$side", look.named)
            assertFalse("$side", look.twoLines)
            assertTrue("$side: picture ${look.artScale}", look.artScale > 1f)
            val middle = side * 0.42f - look.artUp
            val half = side * 0.3f * look.artScale
            assertEquals("$side: off the middle", side / 2f, middle, side * 0.02f)
            assertTrue("$side: outside the tile", middle - half >= 0f && middle + half <= side)
        }
    }

    @Test fun theLookFollowsTheScreensDensity() {
        val one = TileLook(60f, 1f); val three = TileLook(180f, 3f)
        assertEquals(one.textSize * 3f, three.textSize, 0.01f)
        assertEquals(one.artScale, three.artScale, 0.001f)
        assertEquals(one.artUp * 3f, three.artUp, 0.01f)
    }
}
