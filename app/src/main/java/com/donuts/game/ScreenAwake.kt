package com.donuts.game

import android.os.Handler
import android.os.Looper
import android.view.Window
import android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON

/**
 * Keeps the screen on while someone is playing, and lets it go to sleep by itself [STAY_MS] after the last
 * touch (B43): long enough to think about a move, short enough that a game put down does not drain the battery.
 */
internal class ScreenAwake(private val window: Window) {
    private val handler = Handler(Looper.getMainLooper())
    private val letSleep = Runnable { window.clearFlags(FLAG_KEEP_SCREEN_ON) }

    /** Someone is here: keep the screen on, and start the wait again. */
    fun poke() {
        // Setting a flag lays the window out again, so only when it is not already set
        if (window.attributes.flags and FLAG_KEEP_SCREEN_ON == 0) window.addFlags(FLAG_KEEP_SCREEN_ON)
        handler.removeCallbacks(letSleep)
        handler.postDelayed(letSleep, STAY_MS)
    }

    /** The screen is no longer in front: drop the wait and the flag. */
    fun stop() {
        handler.removeCallbacks(letSleep)
        window.clearFlags(FLAG_KEEP_SCREEN_ON)
    }

    companion object { const val STAY_MS = 3 * 60_000L }
}
