package com.donuts.game

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.SystemClock
import android.view.MotionEvent
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowLegacyCanvas
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration
import kotlin.random.Random

/**
 * Shared set-up for the Robolectric tests (annotate the class with @RunWith(RobolectricTestRunner::class)).
 * Robolectric gives each test a fresh Application, so prefs start empty. Time only moves when [advance] is called.
 */
internal object TestViews {
    fun app(): Application = RuntimeEnvironment.getApplication()

    /** Lets the screen report [v] pixels per inch (Robolectric's own are the density's). Call it before [gameView]. */
    fun xdpi(v: Float) { app().resources.displayMetrics.xdpi = v }

    /** A laid-out GameView with a seeded board. The tutorial is marked seen unless [tutorialSeen] is false. */
    fun gameView(
        w: Int = 1080, h: Int = 2400, grid: Int = 6, seed: Int = 1, tutorialSeen: Boolean = true
    ): GameView {
        val prefs = Prefs(app())
        prefs.gridSize = grid
        prefs.tutorialSeen = tutorialSeen
        val v = GameView(app(), GameBoard(grid, grid, Random(seed)), prefs)
        v.fxRandom = Random(seed)          // confetti, looks and giggles repeat run to run
        v.promptRandom = Random(seed)      // and so do the picture prompts
        v.today = { java.time.LocalDate.of(2026, 11, 25) }   // between seasons, so no seasonal look turns up
        v.surfaceW = w; v.surfaceH = h
        v.computeLayout()
        return v
    }

    /** A Random whose every `nextInt(until)` is [n] (capped below until), for forcing a rare surprise on or off. */
    fun fixedRandom(n: Int): Random = object : Random() {
        override fun nextBits(bitCount: Int) = 0
        override fun nextInt(until: Int) = n.coerceIn(0, until - 1)
    }

    fun canvas(v: GameView): Canvas =
        Canvas(Bitmap.createBitmap(v.surfaceW, v.surfaceH, Bitmap.Config.ARGB_8888))

    fun now(): Long = SystemClock.elapsedRealtime()

    fun advance(ms: Long) { ShadowSystemClock.advanceBy(Duration.ofMillis(ms)) }

    /**
     * Draws one frame. Robolectric's legacy canvas keeps a text description of every draw call and copies all of
     * it for each sprite, so a long run gets slower with every frame unless that history is cleared first. The
     * native canvas (tests with GraphicsMode NATIVE) keeps no history and refuses the call.
     */
    fun frame(v: GameView, c: Canvas) {
        (shadowOf(c) as? ShadowLegacyCanvas)?.resetCanvasHistory()
        v.drawFrame(c)
    }

    /** Moves the clock [stepMs] and draws a frame, [count] times. */
    fun frames(v: GameView, c: Canvas, count: Int, stepMs: Long = 16L) {
        repeat(count) { advance(stepMs); frame(v, c) }
    }

    /** Lets a lifted chain's [LiftGrace] wait run out, so it is released as if no finger came back. */
    fun settleLift(v: GameView) { if (v.liftMs >= 0) { advance(v.liftGraceMs); v.advanceLift(now()) } }

    /** Screen point at the centre of a board cell. */
    fun cellCenter(v: GameView, row: Int, col: Int): Pair<Float, Float> =
        (v.boardLeft + (col + 0.5f) * v.cellSize) to (v.boardTop + (row + 0.5f) * v.cellSize)

    /**
     * Sends one single-finger MotionEvent (ACTION_DOWN, ACTION_MOVE, ACTION_UP ...) to the view; a chain
     * lifted by it is released at once, as if its [LiftGrace] wait ran out. [touchRaw] keeps the wait.
     */
    fun touch(v: GameView, action: Int, x: Float, y: Float): Boolean =
        touchRaw(v, action, x, y).also { settleLift(v) }

    /** Like [touch], but a lifted chain keeps waiting for its finger. */
    fun touchRaw(v: GameView, action: Int, x: Float, y: Float): Boolean {
        val t = now()
        val e = MotionEvent.obtain(t, t, action, x, y, 0)
        try { return v.onTouchEvent(e) } finally { e.recycle() }
    }

    // Shared by the GameAnimation tests
    fun quietView(seed: Int = 1, tutorialSeen: Boolean = true): GameView {
        val v = TestViews.gameView(seed = seed, tutorialSeen = tutorialSeen)
        v.prefs.soundEnabled = false
        v.prefs.hapticEnabled = false
        return v
    }

    fun total(v: GameView) = v.board.donutsCleared.values.sum()

    /** Drags the first hint trio (in whatever order is a legal path) and releases it. */
    fun playHintChain(v: GameView) {
        val hint = v.board.findHint()
        org.junit.Assert.assertEquals(3, hint.size)
        val orders = listOf(
            listOf(0, 1, 2), listOf(0, 2, 1), listOf(1, 0, 2),
            listOf(1, 2, 0), listOf(2, 0, 1), listOf(2, 1, 0)
        )
        val path = orders.map { o -> o.map { hint[it] } }.first { v.board.peekChainClear(it) != null }
        v.dragChain.clear(); v.dragChain.addAll(path)
        v.handleUp()
    }
}
