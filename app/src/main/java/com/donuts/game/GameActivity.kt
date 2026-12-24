package com.donuts.game

import android.os.Bundle
import android.os.SystemClock
import androidx.activity.OnBackPressedCallback
import androidx.activity.ComponentActivity

class GameActivity : ComponentActivity() {

    private lateinit var gameView: GameView
    private val awake by lazy { ScreenAwake(window) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val prefs = Prefs(this)
        val board = GameBoard.forGrid(prefs.gridSize)
        gameView  = GameView(this, board, prefs)

        // A restart (rotation, window resize, dark mode, or the system reclaiming the app)
        // carries on with the same board and is still the same visit.
        if (savedInstanceState == null) {
            prefs.sessionCount = prefs.sessionCount + 1   // one "play" per visit to the game screen
            gameView.restoreFromPrefs()
        } else {
            gameView.restoreState(savedInstanceState)
        }

        gameView.onPlayed = awake::poke
        setContentView(gameView)

        // Back closes an open panel first; only a second Back leaves the game
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                gameView.used()
                if (!gameView.onBackPressed()) {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        gameView.saveState(outState)
    }

    // The voice cheers' speech engine lives while the game is on screen: made here, let go in onStop
    override fun onStart() {
        super.onStart()
        gameView.voice = VoiceEngine(this)
        gameView.wakeWindDown(SystemClock.elapsedRealtime())
    }

    override fun onStop() {
        (gameView.voice as? VoiceEngine)?.release()
        gameView.voice = null
        gameView.windDownAwayMs = SystemClock.elapsedRealtime()      // the rest reminder counts a long break as one
        super.onStop()
    }

    // The screen stays on while someone plays and may go to sleep a few minutes after the last touch (B43)
    override fun onResume() {
        super.onResume()
        awake.poke()
        gameView.refreshMotion()
    }

    override fun onPause() {
        super.onPause()
        awake.stop()
        gameView.saveToPrefs()
    }
}
