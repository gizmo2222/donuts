package com.donuts.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** Signs that say "no" have to be seen: at least 3:1 against what is round them (WCAG 1.4.11). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ContrastTest : GameInputTestBase() {

    private fun light(c: Int): Double {
        fun part(v: Int): Double { val s = v / 255.0; return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4) }
        return 0.2126 * part(Color.red(c)) + 0.7152 * part(Color.green(c)) + 0.0722 * part(Color.blue(c))
    }

    private fun contrast(a: Int, b: Int): Double {
        val x = light(a); val y = light(b)
        return (maxOf(x, y) + 0.05) / (minOf(x, y) + 0.05)
    }

    private fun whole(v: GameView): Bitmap =
        Bitmap.createBitmap(v.surfaceW, v.surfaceH, Bitmap.Config.ARGB_8888).also { v.drawFrame(Canvas(it)) }

    @Test fun theCalmRefusedRingShowsOnTheBoardAndOnEveryDonut() {
        val v = TestViews.gameView()
        v.reducedMotion = true
        val grounds = DonutType.values().map { it.glazeColor } + Color.rgb(255, 224, 178) + Color.WHITE
        for (ground in grounds) {
            val b = Bitmap.createBitmap(v.surfaceW, v.surfaceH, Bitmap.Config.ARGB_8888)
            b.eraseColor(ground or (0xFF shl 24))
            v.shakeCell = 1 to 2; v.shakeMs = 1000L
            v.drawRefusedCue(Canvas(b), 1000L)
            val cx = v.boardLeft + 2.5f * v.cellSize; val y = (v.boardTop + 1.5f * v.cellSize).toInt()
            // Across the ring, from the donut's middle outwards: its colours, light and dark, side by side
            val across = (0..20).map { b.getPixel((cx + v.cellSize * (0.36f + it * 0.01f)).toInt(), y) }
            val best = across.maxOf { p -> across.maxOf { q -> contrast(p, q) } }
            assertTrue("only %.2f:1 on %06x".format(best, ground and 0xFFFFFF), best >= 3.0)
        }
    }

    @Test fun theTickStandsOutOnItsBadgeAndTheBadgeOnItsRim() {
        val v = TestViews.gameView()
        val b = Bitmap.createBitmap(200, 200, Bitmap.Config.ARGB_8888).also { it.eraseColor(Color.WHITE) }
        v.drawCheckBadge(Canvas(b), 100f, 100f, 60f)
        val disc = b.getPixel(100, 50); val rim = b.getPixel(100, 34)   // above the tick, and in the ring round the disc
        assertTrue("no white tick", (70..130).any { x -> (70..130).any { y -> b.getPixel(x, y) == Color.WHITE } })
        assertTrue("tick %.2f:1".format(contrast(Color.WHITE, disc)), contrast(Color.WHITE, disc) >= 3.0)
        assertTrue("rim %.2f:1".format(contrast(disc, rim)), contrast(disc, rim) >= 3.0)
    }

    private fun gate(): GameView {
        val v = planted()
        openSettings(v)
        tap(v, v.settingsGrownRect.centerX(), v.settingsGrownRect.centerY())
        runUntilIdle(v)
        return v
    }

    private fun digit(v: GameView, d: Int) = tap(v, v.gateKeyRects[d].centerX(), v.gateKeyRects[d].centerY())

    @Test fun aWrongAnswerLeavesARedCrossUntilTheNextDigit() {
        for (calm in listOf(false, true)) {
            val v = gate()
            v.reducedMotion = calm
            val a = v.gateAnswerRect; val k = v.u * v.settingsSc
            fun red(b: Bitmap) = b.getPixel((a.right + 36f * k - 13f * k).toInt(), a.centerY().toInt()).let { Color.red(it) - Color.green(it) > 100 && Color.red(it) > 120 }
            assertEquals("a cross before any answer", false, red(whole(v)))
            while (v.gateWrongMs < 0) digit(v, 9)      // 99 is never the answer
            TestViews.advance(2_000L)
            val b = whole(v)
            assertTrue("no cross two seconds later, calm=$calm", red(b))
            val edge = b.getPixel(a.centerX().toInt(), (a.top - 2.5f * k).toInt())
            val cream = b.getPixel(a.centerX().toInt(), (a.top - 12f * k).toInt())
            assertTrue("the edge is only %.2f:1".format(contrast(edge, cream)), contrast(edge, cream) >= 4.5)
            digit(v, 1)
            assertEquals("the cross stays after a new digit", false, red(whole(v)))
        }
    }
}
