package com.donuts.game

/**
 * Voice cheers (backlog B5): which line the phone's offline speech voice reads aloud, when it may speak,
 * which installed voice to use, and what the settings row says when there is none. Pure, no Android
 * types, unit tested in VoiceLinesTest. [VoiceEngine] does the speaking; the lines are the words already
 * on screen, so the voice never says anything the screen does not show.
 */
object VoiceLines {
    /** Said as the "Shuffle time!" warning appears over a board with no moves. */
    const val SHUFFLE = "Shuffle time!"

    /** Said as the Show someone card comes up (a big sticker, a new friend, a full box). */
    const val DID_IT = "Steven, you did it!"

    /** The combo word for cascade pass [pass]: the same word that floats over the board. */
    fun combo(pass: Int): String = cascadeWord(pass)

    /** Every line the voice can say: the combo words, then the shuffle and the did-it lines. */
    val ALL: List<String> = (1..10).map(::combo).distinct() + SHUFFLE + DID_IT

    /** The line for a Show someone card of [kind], or null: the rest reminder comes in quietly. */
    fun showSomeone(kind: Int): String? = if (kind == SHOW_REST || kind == SHOW_NONE) null else DID_IT

    /** The voice speaks only when its own toggle and Sound are both on and an offline voice is ready. */
    fun speaks(voiceOn: Boolean, soundOn: Boolean, state: VoiceState): Boolean =
        voiceOn && soundOn && state == VoiceState.READY

    /** Why the Voice row has no choices, or null when it has them. */
    fun why(state: VoiceState): String? = when (state) {
        VoiceState.NO_ENGINE        -> "No voice on this phone"
        VoiceState.NO_OFFLINE_VOICE -> "No offline voice here"
        else                        -> null
    }

    /** Speech volume, linear 0..1: held at the same cap as every other sound. */
    const val VOLUME = SoundLevels.LOUDNESS_CAP

    /** A touch slower and brighter than the voice's default, for a young listener. */
    const val RATE  = 0.9f
    const val PITCH = 1.15f

    /** A combo word that comes sooner than this after the last line is dropped, so words never pile up. */
    const val MIN_GAP_MS = 600L

    /** An installed voice as the engine reports it, reduced to what [pickVoice] needs. */
    data class VoiceOption(
        val language: String,
        val country: String,
        val needsNetwork: Boolean,
        val installed: Boolean,
        val quality: Int,
    )

    /**
     * The index of the voice to use, or -1 when there is no offline English voice. Only voices that are
     * installed and need no network qualify (the lines are English). The phone's own country comes first
     * when its language is English, then US, then GB, then any; the higher quality wins a tie.
     */
    fun pickVoice(options: List<VoiceOption>, deviceLanguage: String, deviceCountry: String): Int {
        fun english(lang: String) = lang.equals("en", true) || lang.equals("eng", true)
        val home = if (english(deviceLanguage)) deviceCountry.uppercase() else ""
        fun rank(o: VoiceOption): Int = when (o.country.uppercase()) {
            ""   -> 1
            home -> 4
            "US", "USA" -> 3
            "GB", "GBR" -> 2
            else -> 1
        }
        var best = -1
        for ((i, o) in options.withIndex()) {
            if (o.needsNetwork || !o.installed || !english(o.language)) continue
            if (best < 0) { best = i; continue }
            val b = options[best]
            if (rank(o) > rank(b) || (rank(o) == rank(b) && o.quality > b.quality)) best = i
        }
        return best
    }
}

/** Where the offline speech voice stands: starting up, ready, or missing (and why). */
enum class VoiceState { STARTING, READY, NO_ENGINE, NO_OFFLINE_VOICE }

/** Lets each combo word through only after a gap since the last line; the shuffle and did-it lines always pass. */
class CheerGate(private val minGapMs: Long = VoiceLines.MIN_GAP_MS) {
    private var lastMs = Long.MIN_VALUE

    /** True when [line] may be said at [now]; if it may, the gap starts again from [now]. */
    fun pass(now: Long, line: String): Boolean {
        val always = line == VoiceLines.SHUFFLE || line == VoiceLines.DID_IT
        if (!always && lastMs != Long.MIN_VALUE && now - lastMs < minGapMs) return false
        lastMs = now
        return true
    }
}

/** What GameView speaks through: [VoiceEngine] on a phone, a recorder in tests. */
interface Speaker {
    val state: VoiceState
    fun speak(line: String)
}
