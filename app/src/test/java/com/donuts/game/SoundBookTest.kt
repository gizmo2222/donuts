package com.donuts.game

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** The game's sounds as tunes: which there are, how long and loud they come out, and the WAV around them. */
class SoundBookTest {
    private val rate = 8000

    @Test fun everySoundIsHeardAndStaysUnderTheCap() {
        val cap = SoundLevels.LOUDNESS_CAP * Short.MAX_VALUE
        for ((name, tune) in SoundBook.tunes) {
            val peak = SoundBook.render(tune, rate).maxOf { abs(it.toInt()) }
            assertTrue("$name peaks at $peak", peak > 0.2f * Short.MAX_VALUE && peak <= cap)
        }
    }

    @Test fun aTuneLastsAsLongAsItsNotesAndTheGapsBetweenThem() {
        for ((name, tune) in SoundBook.tunes) {
            val seconds = tune.sumOf { it.seconds.toDouble() } + tune.dropLast(1).sumOf { it.gapMs } / 1000.0
            assertEquals(name, seconds * rate, SoundBook.render(tune, rate).size.toDouble(), 2.0 * tune.size)
        }
    }

    @Test fun theGapsAreSilent() {
        val giggle = SoundBook.tunes.getValue(SoundBook.GIGGLE)
        val note = (rate * giggle[0].seconds).toInt()
        val gap = rate * giggle[0].gapMs / 1000
        val samples = SoundBook.render(giggle, rate)
        assertTrue(samples.copyOfRange(note, note + gap).all { it.toInt() == 0 })
        assertTrue(samples.copyOfRange(note + gap, note + gap + 40).any { it.toInt() != 0 })
    }

    @Test fun theBlipClimbsWithTheChainAndStopsAtItsTopNote() {
        val pitch = (1..64).map { SoundBook.tunes.getValue(SoundBook.blip(it)).single().from }
        assertTrue(pitch.take(SoundBook.BLIP_STEPS).zipWithNext().all { (a, b) -> b > a })
        assertTrue(pitch.drop(SoundBook.BLIP_STEPS - 1).all { it == 2000f })
        assertEquals(SoundBook.blip(1), SoundBook.blip(0))
    }

    @Test fun everyFriendAndEveryMilestoneHasATuneOfItsOwn() {
        assertEquals(FriendRules.FRIEND_COUNT, (0 until FriendRules.FRIEND_COUNT).map(SoundBook::friend).toSet().size)
        for (i in -13..25) assertTrue(SoundBook.friend(i) in SoundBook.tunes)
        for (i in -4..7) for (golden in listOf(false, true)) assertTrue(SoundBook.milestone(i, golden) in SoundBook.tunes)
        val plain = SoundBook.tunes.getValue(SoundBook.milestone(0, golden = false))
        assertEquals(plain.size + 4, SoundBook.tunes.getValue(SoundBook.milestone(0, golden = true)).size)
    }

    @Test fun theWavSaysWhatIsInIt() {
        val samples = shortArrayOf(1, -2, 300, Short.MIN_VALUE)
        val b = ByteBuffer.wrap(SoundBook.wav(samples, 48_000)).order(ByteOrder.LITTLE_ENDIAN)
        fun text(at: Int) = String(b.array(), at, 4)
        assertEquals(listOf("RIFF", "WAVE", "fmt ", "data"), listOf(0, 8, 12, 36).map(::text))
        assertEquals("size of the rest of the file", b.capacity() - 8, b.getInt(4))
        assertEquals("plain samples, one channel", listOf(1, 1), listOf(20, 22).map { b.getShort(it).toInt() })
        assertEquals("samples and bytes a second", listOf(48_000, 96_000), listOf(24, 28).map(b::getInt))
        assertEquals("bytes and bits a sample", listOf(2, 16), listOf(32, 34).map { b.getShort(it).toInt() })
        assertEquals(samples.size * 2, b.getInt(40))
        assertEquals(samples.toList(), samples.indices.map { b.getShort(SoundBook.WAV_HEADER + it * 2) })
    }
}
