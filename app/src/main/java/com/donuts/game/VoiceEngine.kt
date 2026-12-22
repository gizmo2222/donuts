package com.donuts.game

import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.RejectedExecutionException

/**
 * The phone's own offline speech voice, for the voice cheers (backlog B5). GameActivity makes one in
 * onStart and releases it in onStop. Every TextToSpeech call runs on one background thread, so the game
 * loop only posts a line and never waits. With no engine, or no installed offline English voice, the
 * [state] says why and [speak] does nothing: no prompt to install one, no network voice, no crash.
 */
class VoiceEngine(
    context: Context,
    private val make: (Context, TextToSpeech.OnInitListener) -> TextToSpeech = { c, l -> TextToSpeech(c, l) },
) : Speaker {

    @Volatile override var state = VoiceState.STARTING
        private set

    private val app = context.applicationContext
    private val worker: ExecutorService = Executors.newSingleThreadExecutor { r ->
        Thread(r, "voice").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }
    }
    private var tts: TextToSpeech? = null          // touched only on the worker thread
    private val params = Bundle().apply { putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, VoiceLines.VOLUME) }

    init {
        post {
            tts = try {
                make(app) { status -> post { setUp(status) } }
            } catch (e: Exception) { null }
            if (tts == null) state = VoiceState.NO_ENGINE
        }
    }

    /** Queues [line] after anything still being said; returns at once. */
    override fun speak(line: String) {
        if (state != VoiceState.READY) return
        post {
            try { tts?.speak(line, TextToSpeech.QUEUE_ADD, params, "cheer") } catch (e: Exception) { }
        }
    }

    /** Stops any speech and lets the engine go; the thread ends once that is done. */
    fun release() {
        if (state == VoiceState.READY) state = VoiceState.STARTING
        post { shutDown() }
        worker.shutdown()
    }

    private fun post(job: () -> Unit) {
        try { worker.execute(job) } catch (e: RejectedExecutionException) { }  // released: nothing more to do
    }

    // Runs on the worker once the engine answers: pick an installed offline English voice, or go quiet.
    private fun setUp(status: Int) {
        val t = tts ?: return
        if (status != TextToSpeech.SUCCESS) { state = VoiceState.NO_ENGINE; shutDown(); return }
        try {
            val voices = t.voices?.toList().orEmpty()
            val options = voices.map {
                VoiceLines.VoiceOption(
                    language = it.locale.language,
                    country = it.locale.country,
                    needsNetwork = it.isNetworkConnectionRequired,
                    installed = TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty(),
                    quality = it.quality,
                )
            }
            val device = Locale.getDefault()
            val i = VoiceLines.pickVoice(options, device.language, device.country)
            if (i < 0 || t.setVoice(voices[i]) != TextToSpeech.SUCCESS) {
                state = VoiceState.NO_OFFLINE_VOICE; shutDown(); return
            }
            t.setAudioAttributes(AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build())
            t.setSpeechRate(VoiceLines.RATE)
            t.setPitch(VoiceLines.PITCH)
            state = VoiceState.READY
        } catch (e: Exception) {
            state = VoiceState.NO_ENGINE; shutDown()
        }
    }

    private fun shutDown() {
        val t = tts ?: return
        tts = null
        try { t.stop(); t.shutdown() } catch (e: Exception) { }
    }
}
