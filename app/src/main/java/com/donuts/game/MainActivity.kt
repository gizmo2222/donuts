package com.donuts.game

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity

class MainActivity : ComponentActivity() {

    // Set on the first PLAY tap so a second quick tap cannot open a second game; cleared when we come back
    private var launching = false
    private var main: MainView? = null
    private val awake by lazy { ScreenAwake(window) }

    override fun onResume() {
        super.onResume()
        launching = false
        awake.poke()
        main?.refreshShop()          // the game just banked its donuts (GameActivity.onPause): show any new piece
    }

    override fun onPause() {
        super.onPause()
        awake.stop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = MainView(this) {
            if (!launching) {
                launching = true
                startActivity(Intent(this, GameActivity::class.java))
            }
        }
        view.onPlayed = awake::poke
        main = view
        setContentView(view)
    }
}
