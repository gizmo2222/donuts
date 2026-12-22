package com.donuts.game

import com.donuts.game.VoiceLines.VoiceOption
import org.junit.Assert.*
import org.junit.Test

/** The voice cheers' pure rules (B5): which line, when the voice may speak, and which installed voice. */
class VoiceLinesTest {

    @Test fun theVoiceSaysExactlyTheLinesTheBacklogRowLists() {
        assertEquals(listOf("Again!", "Wow!", "Hooray!", "Yippee!", "Amazing!", "Shuffle time!", "Steven, you did it!"),
            VoiceLines.ALL)
    }

    @Test fun theComboWordIsTheFloatWordForThatCascadePass() {
        for (pass in 0..8) assertEquals(cascadeWord(pass), VoiceLines.combo(pass))
        assertEquals("Again!", VoiceLines.combo(1))
        assertEquals("Amazing!", VoiceLines.combo(5))
        assertEquals("Amazing!", VoiceLines.combo(9))
    }

    @Test fun showSomeoneCardsSayDidItButTheRestCardStaysQuiet() {
        assertEquals(VoiceLines.DID_IT, VoiceLines.showSomeone(SHOW_BOX))
        assertEquals(VoiceLines.DID_IT, VoiceLines.showSomeone(0))
        assertEquals(VoiceLines.DID_IT, VoiceLines.showSomeone(11))
        assertNull(VoiceLines.showSomeone(SHOW_REST))
        assertNull(VoiceLines.showSomeone(SHOW_NONE))
    }

    @Test fun itSpeaksOnlyWithVoiceAndSoundOnAndAReadyVoice() {
        for (voice in listOf(false, true)) for (sound in listOf(false, true)) for (state in VoiceState.values())
            assertEquals("voice=$voice sound=$sound $state",
                voice && sound && state == VoiceState.READY, VoiceLines.speaks(voice, sound, state))
    }

    @Test fun theRowSaysWhyOnlyWhenThePhoneHasNoOfflineVoice() {
        assertNull(VoiceLines.why(VoiceState.READY))
        assertNull(VoiceLines.why(VoiceState.STARTING))
        assertEquals("No voice on this phone", VoiceLines.why(VoiceState.NO_ENGINE))
        assertEquals("No offline voice here", VoiceLines.why(VoiceState.NO_OFFLINE_VOICE))
    }

    @Test fun theVoiceIsHeldAtTheSameLoudnessCapAsEverySound() {
        assertEquals(SoundLevels.LOUDNESS_CAP, VoiceLines.VOLUME, 0f)
        assertTrue(VoiceLines.RATE in 0.5f..1.5f && VoiceLines.PITCH in 0.5f..1.5f)
    }

    // ---- which installed voice ----

    private fun opt(lang: String, country: String, network: Boolean = false, installed: Boolean = true, quality: Int = 300) =
        VoiceOption(lang, country, network, installed, quality)

    @Test fun networkVoicesUninstalledVoicesAndOtherLanguagesAreNeverPicked() {
        val only = listOf(opt("en", "US", network = true), opt("en", "GB", installed = false), opt("fr", "FR"), opt("de", "DE"))
        assertEquals(-1, VoiceLines.pickVoice(only, "en", "US"))
        assertEquals(-1, VoiceLines.pickVoice(emptyList(), "en", "US"))
        assertEquals(4, VoiceLines.pickVoice(only + opt("en", "IN"), "fr", "FR"))
    }

    @Test fun thePhonesOwnEnglishComesFirstThenUsThenGb() {
        val voices = listOf(opt("en", "IN"), opt("en", "GB"), opt("en", "US"), opt("en", "AU"))
        assertEquals(3, VoiceLines.pickVoice(voices, "en", "AU"))
        assertEquals(2, VoiceLines.pickVoice(voices, "en", "CA"))
        assertEquals(2, VoiceLines.pickVoice(voices, "de", "AU"))      // a German phone: US English, not the AU voice
        assertEquals(1, VoiceLines.pickVoice(voices.take(2), "fr", "FR"))
        assertEquals(1, VoiceLines.pickVoice(listOf(opt("eng", "IN"), opt("eng", "USA")), "eng", "IND"))   // three-letter codes
    }

    @Test fun theBetterQualityVoiceWinsATie() {
        val voices = listOf(opt("en", "US", quality = 300), opt("en", "US", quality = 400), opt("en", "US", network = true, quality = 500))
        assertEquals(1, VoiceLines.pickVoice(voices, "en", "US"))
    }

    // ---- the gap between lines ----

    @Test fun aComboWordTooSoonAfterTheLastLineIsDropped() {
        val g = CheerGate(600L)
        assertTrue(g.pass(1_000L, "Again!"))
        assertFalse(g.pass(1_599L, "Wow!"))
        assertTrue(g.pass(1_600L, "Wow!"))
        assertFalse(g.pass(1_700L, "Hooray!"))
    }

    @Test fun theShuffleAndDidItLinesAlwaysPassAndRestartTheGap() {
        val g = CheerGate(600L)
        assertTrue(g.pass(1_000L, "Again!"))
        assertTrue(g.pass(1_010L, VoiceLines.DID_IT))
        assertTrue(g.pass(1_020L, VoiceLines.SHUFFLE))
        assertFalse(g.pass(1_500L, "Wow!"))
        assertTrue(g.pass(1_620L, "Wow!"))
    }

    @Test fun cascadePassesAreFarEnoughApartForEveryWord() {
        val v = VoiceLines.MIN_GAP_MS
        assertTrue("a cascade pass every pop plus drop (660 ms) must not be dropped", v <= 280L + 380L)
    }
}
