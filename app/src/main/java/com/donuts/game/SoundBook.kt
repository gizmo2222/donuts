package com.donuts.game

import com.donuts.game.SoundLevels.Level
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Every sound of the game as a short tune, and how a tune becomes samples and a WAV file (pure, unit tested).
 * [SoundEngine] makes each one once and plays it from memory. How loud a note is comes from its named [Level], and
 * [SoundLevels] caps every sample at [SoundLevels.LOUDNESS_CAP].
 */
object SoundBook {

    /** One note: [from] Hz, sliding to [to] Hz when they differ, for [seconds], then [gapMs] of silence. */
    class Note(val from: Float, val to: Float, val seconds: Float, val level: Level, val gapMs: Int = 0)

    /** A chirp when the chain is cleared and the donuts pop. */
    const val POP = "pop"
    /** A bright rising "plip" when a bubble donut is tapped and pops. */
    const val BUBBLE = "bubble"
    /** A gentle falling "boop" when a chain is let go too short. Friendly, never a buzzer. */
    const val BOOP = "boop"
    /** A soft thud when new donuts drop and land. */
    const val LAND = "land"
    /** A downward whoosh when the board shuffles. */
    const val SHUFFLE = "shuffle"
    /** A rare giggle on a lone tap instead of the boop: three quick bouncy "hee"s. */
    const val GIGGLE = "giggle"
    /** A quick rising do-mi-sol-do when a picture prompt is finished. */
    const val PROMPT = "prompt"

    /** The blip climbs with the chain for this many donuts and then stays on its top note, 2000 Hz. */
    const val BLIP_STEPS = 30

    /** The blip for a donut joining a chain that is now [chainLength] long. */
    fun blip(chainLength: Int): String = "blip${chainLength.coerceIn(1, BLIP_STEPS)}"

    /**
     * The happy arpeggio on a milestone, with a twist per confetti style ([twist] is its ordinal): 0 climbs C-E-G,
     * 1 climbs and whoops up, 2 tumbles down and hops back up. [golden] adds a high sparkly trill.
     */
    fun milestone(twist: Int, golden: Boolean): String =
        "milestone${Math.floorMod(twist, MILESTONE_TUNES.size)}${if (golden) "golden" else ""}"

    /** The jingle of donut friend [idx] (0..11), for when he is met and when his tile is tapped. */
    fun friend(idx: Int): String = "friend${Math.floorMod(idx, FRIEND_TUNES.size)}"

    /** Every sound by name, the ones a first drag needs at the front. */
    val tunes: Map<String, List<Note>> = buildMap {
        for (n in 1..BLIP_STEPS) put(blip(n), listOf(held(350f + n * 55f, 0.07f, Level.BLIP)))
        put(POP, listOf(Note(520f, 1300f, 0.13f, Level.POP)))
        put(LAND, listOf(held(90f, 0.08f, Level.LAND)))
        put(BOOP, listOf(Note(440f, 300f, 0.12f, Level.BOOP)))
        put(BUBBLE, listOf(Note(300f, 1100f, 0.15f, Level.BUBBLE)))
        put(SHUFFLE, listOf(Note(900f, 280f, 0.28f, Level.SHUFFLE)))
        put(GIGGLE, List(3) { Note(700f + it * 60f, 980f + it * 60f, 0.07f, Level.GIGGLE, gapMs = 75) })
        put(PROMPT, listOf(784f, 988f, 1175f, 1568f).map { held(it, 0.09f, Level.PROMPT, gapMs = 55) })
        for (t in MILESTONE_TUNES.indices) {
            val tune = notes(MILESTONE_TUNES[t], Level.MILESTONE, Level.MILESTONE_SLIDE, gapMs = 120)
            val trill = List(4) { held(if (it % 2 == 0) 1047f else 1319f, 0.06f, Level.SPARKLE, gapMs = 70) }   // C6, E6
            put(milestone(t, golden = false), tune)
            put(milestone(t, golden = true), tune + trill)
        }
        for (f in FRIEND_TUNES.indices) put(friend(f), notes(FRIEND_TUNES[f], Level.FRIEND, Level.FRIEND_SLIDE, gapMs = 70))
    }

    private fun held(freq: Float, seconds: Float, level: Level, gapMs: Int = 0) = Note(freq, freq, seconds, level, gapMs)

    /** A tune from its table of (start Hz, end Hz, seconds): held notes play at [hold], sliding ones at [slide]. */
    private fun notes(table: FloatArray, hold: Level, slide: Level, gapMs: Int): List<Note> =
        table.toList().chunked(3) { (from, to, seconds) -> Note(from, to, seconds, if (from == to) hold else slide, gapMs) }

    /** The samples of [tune] at [rate] a second: its notes in turn, with their gaps between them. */
    fun render(tune: List<Note>, rate: Int): ShortArray {
        val parts = tune.flatMap { n ->
            val sound = if (n.from == n.to) SoundLevels.tone(n.from, n.seconds, n.level.volume, rate)
                        else SoundLevels.sweep(n.from, n.to, n.seconds, n.level.volume, rate)
            listOf(sound, ShortArray(if (n === tune.last()) 0 else rate * n.gapMs / 1000))
        }
        val out = ShortArray(parts.sumOf { it.size })
        var at = 0
        for (p in parts) { p.copyInto(out, at); at += p.size }
        return out
    }

    /** [samples] as a WAV file: 16 bits, one channel, [rate] samples a second. */
    fun wav(samples: ShortArray, rate: Int): ByteArray {
        val bytes = samples.size * 2
        val b = ByteBuffer.allocate(WAV_HEADER + bytes).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(WAV_HEADER - 8 + bytes).put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()).putInt(16).putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
        b.put("data".toByteArray()).putInt(bytes)
        b.asShortBuffer().put(samples)
        return b.array()
    }

    const val WAV_HEADER = 44
}

// Milestone tunes by confetti style, as (start Hz, end Hz, seconds) per note
private val MILESTONE_TUNES: Array<FloatArray> = arrayOf(
    floatArrayOf(523f, 523f, 0.09f, 659f, 659f, 0.09f, 784f, 784f, 0.14f),                         // cannons: C-E-G
    floatArrayOf(523f, 523f, 0.08f, 659f, 659f, 0.08f, 784f, 1175f, 0.16f),                        // fountain: whoop up
    floatArrayOf(784f, 784f, 0.08f, 659f, 659f, 0.08f, 523f, 523f, 0.08f, 1047f, 1047f, 0.14f))    // rain: down, hop up

private val FRIEND_TUNES: Array<FloatArray> = arrayOf(
    floatArrayOf(1047f, 1047f, 0.06f, 1319f, 1319f, 0.06f, 1568f, 1568f, 0.10f),                     // Sprinkle: sparkly up
    floatArrayOf(420f, 620f, 0.09f, 620f, 420f, 0.09f, 784f, 784f, 0.12f),                           // Jelly: a wobble
    floatArrayOf(300f, 700f, 0.10f, 350f, 800f, 0.08f, 880f, 880f, 0.10f),                           // Bouncy: boing boing
    floatArrayOf(900f, 520f, 0.10f, 520f, 1040f, 0.14f),                                             // Swirl: down and round
    floatArrayOf(392f, 392f, 0.08f, 392f, 392f, 0.08f, 523f, 523f, 0.16f),                           // Choco: ta-ta-daa
    floatArrayOf(220f, 900f, 0.08f, 784f, 784f, 0.07f, 1047f, 1047f, 0.12f),                         // Kicky: a kick, then goal
    floatArrayOf(659f, 659f, 0.07f, 784f, 784f, 0.07f, 659f, 659f, 0.07f, 1047f, 1047f, 0.12f),      // Berry: a skip
    floatArrayOf(520f, 260f, 0.09f, 460f, 230f, 0.09f, 300f, 720f, 0.10f),                           // Gloop: blub blub bloop
    floatArrayOf(300f, 1600f, 0.18f, 1319f, 1319f, 0.08f),                                           // Zoomy: zoom
    floatArrayOf(523f, 523f, 0.05f, 523f, 523f, 0.05f, 400f, 820f, 0.14f),                           // Puff: puff puff whoosh
    floatArrayOf(1200f, 1200f, 0.04f, 1500f, 1500f, 0.04f, 1350f, 1350f, 0.04f, 1760f, 1760f, 0.06f), // Fizz: bubbles
    floatArrayOf(392f, 392f, 0.08f, 523f, 523f, 0.08f, 659f, 659f, 0.08f, 784f, 784f, 0.18f)         // Captain Glaze: fanfare
)
