package com.donuts.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.provider.Settings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Calm motion: things appear, stay where they are and fade. Nothing travels, spins or falls but the donuts themselves. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CalmTest {

    private val t0 = 10_000L

    private fun calmView() = TestViews.gameView().also { it.reducedMotion = true }

    private fun shot(v: GameView, draw: (Canvas) -> Unit): Bitmap =
        Bitmap.createBitmap(v.surfaceW, v.surfaceH, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }

    /** The box round everything drawn, or null for an empty picture. Faint edge pixels are left out. */
    private fun inked(b: Bitmap, atLeast: Int = 24): Rect? {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        val r = Rect(b.width, b.height, -1, -1)
        for (i in px.indices) if (Color.alpha(px[i]) >= atLeast) {
            val x = i % b.width; val y = i / b.width
            if (x < r.left) r.left = x
            if (x > r.right) r.right = x
            if (y < r.top) r.top = y
            if (y > r.bottom) r.bottom = y
        }
        return if (r.right < 0) null else r
    }

    private fun strongest(b: Bitmap): Int {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        return px.maxOf { Color.alpha(it) }
    }

    private fun assertStaysPut(what: String, first: Bitmap, later: Bitmap) {
        val a = inked(first); val b = inked(later)
        assertNotNull("$what is not drawn", a)
        assertNotNull("$what is gone too early", b)
        for ((p, q) in listOf(a!!.left to b!!.left, a.top to b.top, a.right to b.right, a.bottom to b.bottom))
            assertTrue("$what moved: $a then $b", kotlin.math.abs(p - q) <= 1)
        assertTrue("$what does not fade", strongest(later) < strongest(first))
    }

    // -- words and power-ups ----------------------------------------------

    private fun words(v: GameView, at: Long) = shot(v) {
        v.floatLabels.clear()
        v.floatLabels.add(FloatLabel("Yum!", v.boardLeft + 3f * v.cellSize, v.boardTop + 3f * v.cellSize, Color.RED, t0))
        v.drawFloatLabels(it, at)
    }

    @Test fun aWordStaysWhereItAppears() {
        val v = calmView()
        assertStaysPut("the word", words(v, t0 + v.FLOAT_MS / 2), words(v, t0 + v.FLOAT_MS * 9 / 10))
    }

    @Test fun withFullMotionTheWordStillRises() {
        val v = calmView().also { it.reducedMotion = false }
        val a = inked(words(v, t0 + v.FLOAT_MS / 4))!!; val b = inked(words(v, t0 + v.FLOAT_MS * 3 / 4))!!
        assertTrue("$a then $b", b.top < a.top - v.cellSize * 0.5f)
    }

    private fun powerUp(v: GameView, kind: PowerUp, sinceLead: Long) = shot(v) {
        v.animPhase = AnimPhase.POPPING
        v.animStartMs = t0
        v.powerFx = PowerUpFx(kind, 3, 3, Color.rgb(230, 90, 120), 900L)
        v.drawPowerUpFx(it, t0 + PopTiming.leadMs(kind) + sinceLead)
    }

    @Test fun everyPowerUpStandsStillAndFades() {
        val v = calmView()
        for (kind in PowerUp.values()) if (kind != PowerUp.NONE)
            assertStaysPut(kind.name, powerUp(v, kind, 0L), powerUp(v, kind, PopTiming.STEP_MS * 3L))
    }

    @Test fun aRowBlastMarksTheWholeRowAtOnce() {
        val v = calmView()
        val r = inked(powerUp(v, PowerUp.ROW_BLAST, 0L))!!
        assertTrue("$r", r.left < v.boardLeft + v.cellSize * 0.2f)
        assertTrue("$r", r.right > v.boardLeft + (v.board.cols - 0.2f) * v.cellSize)
        assertTrue("$r is taller than its row", r.height() < v.cellSize)
    }

    @Test fun withFullMotionThePowerUpsStillTravel() {
        val v = calmView().also { it.reducedMotion = false }
        for (kind in PowerUp.values()) if (kind != PowerUp.NONE) {
            val a = inked(powerUp(v, kind, PopTiming.STEP_MS * 1L)); val b = inked(powerUp(v, kind, PopTiming.STEP_MS * 3L))
            assertFalse("$kind stands still", a == b)
        }
    }

    // -- the loops that never stop -------------------------------------------

    private fun sameTwice(v: GameView, draw: (Canvas, Long) -> Unit): Boolean {
        val a = shot(v) { draw(it, t0) }; val b = shot(v) { draw(it, t0 + 700L) }
        return a.sameAs(b)
    }

    @Test fun theGoldenRingStandsStill() {
        val v = calmView()
        val ring = { c: Canvas, now: Long -> v.drawGoldenOverlay(c, 200f, 200f, 40f, now) }
        assertTrue(sameTwice(v, ring))
        v.reducedMotion = false
        assertFalse("with full motion it turns", sameTwice(v, ring))
    }

    @Test fun theBowOnAGiftStandsStill() {
        val v = calmView()
        val gift = { c: Canvas, now: Long -> v.drawStickerGift(c, 0, android.graphics.RectF(50f, 50f, 250f, 250f), now) }
        assertTrue(sameTwice(v, gift))
        v.reducedMotion = false
        assertFalse("with full motion it bobs", sameTwice(v, gift))
    }

    // -- confetti -----------------------------------------------------------

    @Test fun confettiLiesStillAllOverTheBoardAndFades() {
        for (style in ConfettiStyle.values()) {
            val v = calmView()
            v.spawnParticles(CelebrationMix.CLASSIC.copy(style = style))
            assertEquals(24, v.particles.size)
            val cells = v.particles.map {
                ((it.x - v.boardLeft) / (v.board.cols * v.cellSize / 6)).toInt() to ((it.y - v.boardTop) / (v.board.rows * v.cellSize / 4)).toInt()
            }
            assertEquals("not spread over the board", 24, cells.toSet().size)
            assertTrue(cells.all { it.first in 0..5 && it.second in 0..3 })
            val before = v.particles.map { listOf(it.x, it.y, it.rot) }
            v.celebrateMs = t0; v.physicsMs = t0
            for (step in 1..10) shot(v) { v.drawCelebration(it, t0 + step * 50L) }
            assertEquals(before, v.particles.map { listOf(it.x, it.y, it.rot) })
        }
    }

    // -- panels ---------------------------------------------------------------

    @Test fun panelsFadeInWhereTheyStand() {
        val v = calmView()
        v.settingsAnim = 0.4f; v.stickersAnim = 0.4f
        assertEquals(0f, v.settingsSlideY(), 0f)
        assertEquals(0f, v.stickersSlideY(), 0f)
        v.reducedMotion = false
        assertTrue(v.settingsSlideY() > 1f)
        assertTrue(v.stickersSlideY() > 1f)
    }

    @Test fun aHalfOpenCalmPanelIsSeeThrough() {
        val v = calmView()
        fun panel(anim: Float) = shot(v) { it.drawColor(Color.BLUE); v.settingsAnim = anim; v.drawSettings(it, t0) }
        val x = v.panelRect.centerX().toInt(); val y = (v.panelRect.bottom - 6f * v.u).toInt()
        val whole = panel(1f).getPixel(x, y); val part = panel(0.12f).getPixel(x, y)
        assertTrue("open ${Integer.toHexString(whole)}, opening ${Integer.toHexString(part)}", Color.red(part) < Color.red(whole) - 20)
        assertTrue("nothing drawn yet", Color.red(part) > 20)
    }

    // -- the phone's own switch --------------------------------------------------

    @Test fun removeAnimationsSetWhileAwayCountsAtOnce() {
        val c = Robolectric.buildActivity(GameActivity::class.java).create().start().resume()
        val v = c.get().window.decorView.findViewById<android.view.ViewGroup>(android.R.id.content).getChildAt(0) as GameView
        assertFalse(v.reducedMotion)
        c.pause()
        Settings.Global.putFloat(c.get().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        c.resume()
        assertTrue(v.reducedMotion)
        c.pause()
        Settings.Global.putFloat(c.get().contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
        c.resume()
        assertFalse(v.reducedMotion)
        c.pause().stop().destroy()
    }
}
