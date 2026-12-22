package com.donuts.game

import android.speech.tts.TextToSpeech
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The voice cheers in the game (B5): the Voice toggle, the lines each moment says, and a phone with no voice. */
@RunWith(RobolectricTestRunner::class)
class VoiceCheersTest : GameInputTestBase() {

    private class Recorder(override var state: VoiceState = VoiceState.READY) : Speaker {
        val said = mutableListOf<String>()
        override fun speak(line: String) { said += line }
    }

    private fun voiced(state: VoiceState = VoiceState.READY): Pair<GameView, Recorder> {
        val v = TestViews.quietView()
        v.prefs.soundEnabled = true                                   // quietView mutes; the voice needs Sound on
        val r = Recorder(state)
        v.voice = r
        return v to r
    }

    private fun plantRow(v: GameView, n: Int) {
        val r = v.board.rows - 1
        for (c in 0 until n) v.board.grid[r][c] = GameCell(DonutType.values()[0], r, c)
    }

    /** Ends a drop at [now]: a planted row of three makes it a cascade pass. */
    private fun land(v: GameView, now: Long) {
        v.animPhase = AnimPhase.DROPPING; v.animStartMs = now - v.DROP_MS
        v.advanceAnimation(now)
    }

    // ---- the toggle ----

    @Test fun voiceIsOnByDefaultLikeSound() {
        val v = TestViews.gameView()
        assertTrue(v.prefs.voiceEnabled)
        assertTrue(v.prefs.soundEnabled)
    }

    @Test fun theVoiceRowSitsUnderSoundAndItsButtonsSetThePref() {
        val v = planted()
        openSettings(v)
        assertTrue(v.voiceRects[0].top > v.soundRects[0].bottom && v.voiceRects[0].bottom < v.buzzRects[0].top)
        tap(v, v.voiceRects[1]); assertFalse(v.prefs.voiceEnabled)
        assertTrue(v.prefs.soundEnabled)                               // Voice off leaves the other sounds alone
        tap(v, v.voiceRects[0]); assertTrue(v.prefs.voiceEnabled)
        val labels = v.accessNodes().map { it.label }
        assertTrue(labels.contains("Voice on")); assertTrue(labels.contains("Voice off"))
    }

    @Test fun withNoOfflineVoiceTheRowSaysWhyAndHasNothingToPress() {
        for (state in listOf(VoiceState.NO_ENGINE, VoiceState.NO_OFFLINE_VOICE)) {
            val v = planted()
            v.voice = Recorder(state)
            openSettings(v)
            assertEquals(-1, v.settingsHit(v.voiceRects[0].centerX(), v.voiceRects[0].centerY()))
            assertEquals(-1, v.settingsHit(v.voiceRects[1].centerX(), v.voiceRects[1].centerY()))
            tap(v, v.voiceRects[1]); assertTrue(v.prefs.voiceEnabled)   // the saved choice is kept for a phone that gets a voice
            val labels = v.accessNodes().map { it.label }
            assertTrue(labels.contains("Voice: ${VoiceLines.why(state)}"))
            assertFalse(labels.contains("Voice on"))
            TestViews.frames(v, TestViews.canvas(v), 2)              // draws the reason without throwing
        }
    }

    // ---- what each moment says ----

    @Test fun eachCascadePassSaysItsComboWord() {
        val (v, r) = voiced()
        plantRow(v, 3)
        val now = TestViews.now()
        land(v, now)
        assertEquals(1, v.cascadeCount)
        assertEquals(listOf("Again!"), r.said)
        assertEquals(v.floatLabels.single().text, r.said.single())     // the word on screen is the word said
        v.cascadeCount = 1; plantRow(v, 3)
        land(v, now + 700L)
        assertEquals(listOf("Again!", "Wow!"), r.said)
    }

    @Test fun aBoardWithNoMovesSaysShuffleTime() {
        val dead = listOf("SCBVMA", "BVMASC", "MASCBV", "SCBVMA", "BVMASC", "MASCBV")
        val v = planted(dead)
        val r = Recorder(); v.voice = r
        assertFalse(v.board.hasValidMoves())
        land(v, TestViews.now())
        assertTrue(v.noMovesWarningMs >= 0)
        assertEquals(listOf(VoiceLines.SHUFFLE), r.said)
    }

    @Test fun theShowSomeoneCardSaysStevenYouDidItButTheRestCardDoesNot() {
        val (v, r) = voiced()
        val now = TestViews.now()
        v.showSomeonePending = SHOW_BOX
        v.advanceShowSomeone(now)
        assertEquals(listOf(VoiceLines.DID_IT), r.said)
        v.closeShowSomeone(now + 10)
        v.showSomeonePending = SHOW_REST
        v.advanceShowSomeone(now + 20)
        assertEquals(listOf(VoiceLines.DID_IT), r.said)
    }

    @Test fun soundOffOrVoiceOffOrNoReadyVoiceKeepsItSilent() {
        for (case in 0..3) {
            val (v, r) = voiced(if (case == 2) VoiceState.STARTING else if (case == 3) VoiceState.NO_OFFLINE_VOICE else VoiceState.READY)
            if (case == 0) v.prefs.soundEnabled = false
            if (case == 1) v.prefs.voiceEnabled = false
            plantRow(v, 3)
            land(v, TestViews.now())
            assertEquals("case $case", 1, v.cascadeCount)
            assertTrue("case $case", r.said.isEmpty())
        }
    }

    @Test fun noVoiceAtAllIsSilentAndDoesNotThrow() {
        val v = TestViews.quietView()
        v.prefs.soundEnabled = true
        v.voice = null
        plantRow(v, 3)
        land(v, TestViews.now())
        assertEquals(VoiceState.STARTING, v.voiceState)
        assertEquals(1, v.cascadeCount)
    }

    // ---- the engine on a phone without a voice ----

    private fun settle(e: VoiceEngine): VoiceState {
        // Generous: the first TextToSpeech load on the voice thread can take seconds in a busy full-suite JVM.
        val end = System.currentTimeMillis() + 30_000L
        while (e.state == VoiceState.STARTING && System.currentTimeMillis() < end) Thread.sleep(5)
        return e.state
    }

    @Test fun anEngineThatCannotStartLeavesTheVoiceQuietAndNothingThrows() {
        val e = VoiceEngine(TestViews.app()) { _, _ -> throw IllegalStateException("no speech engine") }
        assertEquals(VoiceState.NO_ENGINE, settle(e))
        e.speak("Again!")
        e.release()
        e.speak("Wow!")                                               // after release: still nothing, still no throw
    }

    @Test fun anEngineThatFailsToInitialiseReportsNoEngine() {
        val e = VoiceEngine(TestViews.app()) { c, l -> TextToSpeech(c, l).also { l.onInit(TextToSpeech.ERROR) } }
        assertEquals(VoiceState.NO_ENGINE, settle(e))
        e.release()
    }
}
