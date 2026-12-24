package com.donuts.game

import android.view.MotionEvent
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import java.io.File

/** The sound engine against a stand-in for the phone's sound pool, and a smoke test of the haptics. */
@RunWith(RobolectricTestRunner::class)
class EnginesTest {

    // ---- SoundEngine ----

    /** An engine with every sound made and handed to its pool. */
    private fun loaded(): SoundEngine = SoundEngine(TestViews.app()).apply { start(); loader!!.join() }

    /** Threads that nobody named, as one started for a single sound would be. */
    private fun looseThreads(): Set<Thread> = Thread.getAllStackTraces().keys.filter { it.name.startsWith("Thread-") }.toSet()

    private fun soundFiles(): List<File> = File(TestViews.app().cacheDir, "sounds").walk().filter { it.isFile }.toList()

    @Test
    fun everyPlayCallStartsItsOwnSoundFromMemory() {
        val s = loaded()
        val pool = shadowOf(s.pool)
        fun plays(name: String, call: () -> Unit) {
            pool.clearPlayed()
            call()
            for (f in soundFiles()) assertEquals("${f.name} for $name", if (f.name == "$name.wav") 1 else 0, pool.getPathPlaybacks(f.path).size)
        }
        val threads = looseThreads()
        plays("blip1") { s.playConnectBlip(0) }
        plays("blip3") { s.playConnectBlip(3) }
        plays("blip30") { s.playConnectBlip(100) }
        plays("pop") { s.playPopClear() }
        plays("bubble") { s.playBubble() }
        plays("boop") { s.playBoop() }
        plays("land") { s.playDropLand() }
        plays("shuffle") { s.playShuffle() }
        plays("giggle") { s.playGiggle() }
        plays("prompt") { s.playPromptDone() }
        plays("milestone0") { s.playMilestone() }
        plays("milestone1golden") { s.playMilestone(1, golden = true) }
        plays("friend0") { s.playFriend(FriendRules.FRIEND_COUNT) }
        assertEquals("no thread per sound", threads, looseThreads())
        assertEquals("every sound has a file, and nothing half made is left", SoundBook.tunes.keys.map { "$it.wav" }.toSet(),
            soundFiles().map { it.name }.toSet())
        s.stop()
    }

    @Test
    fun aSoundIsSkippedBeforeTheStartAndAfterTheStop() {
        val s = SoundEngine(TestViews.app())
        s.playPopClear()
        assertNull(s.pool)
        s.start(); s.start(); s.loader!!.join()
        val pool = shadowOf(s.pool)
        s.stop(); s.stop()
        s.playPopClear()
        assertNull(s.pool)
        assertFalse(soundFiles().any { pool.wasPathPlayed(it.path) })
        s.start(); s.loader!!.join()
        s.playPopClear()
        assertTrue("it comes back", soundFiles().any { shadowOf(s.pool).wasPathPlayed(it.path) })
        s.stop()
    }

    @Test
    fun theSoundsAreMadeOnceForEachInstall() {
        val app = TestViews.app()
        loaded().stop()
        val first = soundFiles()
        first.forEach { it.setLastModified(1_000_000L) }
        loaded().stop()
        assertTrue("kept as they are", soundFiles().all { it.lastModified() == 1_000_000L })
        shadowOf(app.packageManager).getInternalMutablePackageInfo(app.packageName).lastUpdateTime = 5L
        loaded().stop()
        assertEquals(SoundBook.tunes.size, soundFiles().size)
        assertFalse("an update makes them again", first.any { it.exists() })
    }

    @Test
    fun oneSoundThatCannotBeWrittenLeavesTheOthersPlaying() {
        loaded().stop()
        val files = soundFiles()
        val lost = files.first { it.name == "blip1.wav" }
        files.forEach { it.delete() }
        val inTheWay = File(lost.parentFile, "blip1.part").apply { mkdir() }
        File(inTheWay, "full").writeText("x")
        try {
            loaded().stop()
            assertEquals((files.map { it.name } - lost.name).toSet(),
                soundFiles().map { it.name }.filter { it.endsWith(".wav") }.toSet())
        } finally {
            inTheWay.deleteRecursively()
        }
    }

    @Test
    fun playingWithSoundAndHapticsOffAndOnWorks() {
        for (enabled in listOf(false, true)) {
            val v = TestViews.gameView()
            v.prefs.soundEnabled = enabled
            v.prefs.hapticEnabled = enabled
            val c = TestViews.canvas(v)
            val (x, y) = TestViews.cellCenter(v, 0, 0)
            TestViews.touch(v, MotionEvent.ACTION_DOWN, x, y)
            TestViews.touch(v, MotionEvent.ACTION_UP, x, y)
            TestViews.frames(v, c, 30)
            assertEquals(enabled, v.prefs.soundEnabled)
        }
    }

    // ---- HapticEngine ----

    @Test
    fun hapticMethodsDoNotThrow() {
        val h = HapticEngine(TestViews.app())
        h.tick(); h.pop(); h.milestone(); h.shuffle()
    }
}
