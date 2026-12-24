package com.donuts.game

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Plays the sounds of [SoundBook]; the app ships no audio files. [start] makes each sound once, at the phone's own
 * sample rate and off the main thread, and hands it to a [SoundPool]. From then on a play call only starts a sound
 * that is already in memory: no thread and no audio track to build, and nothing for the phone to resample. A sound
 * that is not ready yet is skipped, and so is every sound before [start] and after [stop].
 */
class SoundEngine(private val context: Context, private val names: Collection<String> = SoundBook.tunes.keys) {

    /** One [SoundPool] with the ids of the sounds it holds. */
    private class Bank(val pool: SoundPool) {
        val ids = ConcurrentHashMap<String, Int>()
        private var open = true

        /** Hands [file] to the pool; false once the pool is gone, and never at the same time as [close]. */
        @Synchronized fun load(name: String, file: File): Boolean {
            if (open) ids[name] = pool.load(file.path, 1)
            return open
        }

        @Synchronized fun close() { open = false; pool.release() }
    }

    private var bank: Bank? = null

    internal val pool: SoundPool? get() = bank?.pool       // for tests
    internal var loader: Thread? = null                    // for tests: the thread that makes and loads the sounds
        private set

    fun start() {
        if (bank != null) return
        val sounds = Bank(SoundPool.Builder().setMaxStreams(MAX_AT_ONCE).setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build())
        bank = sounds
        loader = Thread({ fill(sounds) }, "sounds").apply { start() }
    }

    /** Lets go of the sounds. Their files stay, so the next [start] only has to load them. */
    fun stop() {
        bank?.close()
        bank = null
    }

    fun playConnectBlip(chainLength: Int) = play(SoundBook.blip(chainLength))
    fun playPopClear() = play(SoundBook.POP)
    fun playBubble() = play(SoundBook.BUBBLE)
    fun playBoop() = play(SoundBook.BOOP)
    fun playDropLand() = play(SoundBook.LAND)
    fun playMilestone(twist: Int = 0, golden: Boolean = false) = play(SoundBook.milestone(twist, golden))
    fun playGiggle() = play(SoundBook.GIGGLE)
    fun playFriend(idx: Int) = play(SoundBook.friend(idx))
    fun playPromptDone() = play(SoundBook.PROMPT)
    fun playShuffle() = play(SoundBook.SHUFFLE)

    private fun play(name: String) {
        val sounds = bank ?: return
        val id = sounds.ids[name] ?: return
        sounds.pool.play(id, 1f, 1f, 1, 0, 1f)             // the pool itself skips a sound it is still loading
    }

    private fun fill(sounds: Bank) {
        val rate = sampleRate()
        val dir = folder(rate)
        for (name in names) {
            val file = File(dir, "$name.wav")
            if (!file.exists()) {
                // Under another name until it is whole, so a cut-off file is never played
                val part = File(dir, "$name.part")
                try {
                    part.writeBytes(SoundBook.wav(SoundBook.render(SoundBook.tunes.getValue(name), rate), rate))
                    part.renameTo(file)
                } catch (_: java.io.IOException) {
                    part.delete()      // no room on the phone: without this sound, but with the ones that still fit
                    continue
                }
            }
            if (!sounds.load(name, file)) return
        }
    }

    /** What the phone mixes at, so it need not resample. SoundPool takes no more than [MAX_RATE] on older phones. */
    private fun sampleRate(): Int {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val own = audio.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: MAX_RATE
        return own.coerceIn(8000, MAX_RATE)
    }

    /** This install's sounds at [rate]. An update of the app may bring other tunes, so it starts with a new folder. */
    private fun folder(rate: Int): File {
        val all = File(context.cacheDir, "sounds")
        val installed = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
        val dir = File(all, "$installed-$rate")
        if (!dir.isDirectory) { all.deleteRecursively(); dir.mkdirs() }
        return dir
    }

    private companion object {
        const val MAX_AT_ONCE = 8
        const val MAX_RATE = 48_000
    }
}
