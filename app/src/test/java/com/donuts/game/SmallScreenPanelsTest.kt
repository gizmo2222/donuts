package com.donuts.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/**
 * The settings pages and the sticker panel on the smallest phones and a Galaxy S24, also with the phone's larger text:
 * every button a finger's width, every word at least 12 dp, inside its button and clear of the other words.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SmallScreenPanelsTest : GameInputTestBase() {

    private class Word(val text: String, val sizeDp: Float, val box: RectF) {
        override fun toString() = "'$text' ${"%.1f".format(sizeDp)} dp at $box"
    }

    /** Notes every word drawn on it: how big, and where it lands on the screen. */
    private class WordCanvas(bmp: Bitmap, private val dp: Float) : Canvas(bmp) {
        val words = ArrayList<Word>()
        @Suppress("DEPRECATION")
        override fun drawText(text: String, x: Float, y: Float, paint: Paint) {
            val w = paint.measureText(text)
            val left = when (paint.textAlign) { Paint.Align.CENTER -> x - w / 2f; Paint.Align.RIGHT -> x - w; else -> x }
            val box = RectF(left, y - paint.textSize * 0.7f, left + w, y)     // capitals are 0.7 of the size high
            matrix.mapRect(box)
            words += Word(text, matrix.mapRadius(paint.textSize) / dp, box)
            super.drawText(text, x, y, paint)
        }
        override fun drawText(text: String, start: Int, end: Int, x: Float, y: Float, paint: Paint) =
            drawText(text.substring(start, end), x, y, paint)
    }

    private class Phone(val name: String, val w: Int, val h: Int, val insetT: Int, val insetB: Int, val xdpi: Float)

    // Each with its status bar and navigation buttons, and the pixels per inch it reports. The last is a Galaxy S24,
    // the only one of them with 8x8 on offer.
    private val phones = listOf(
        Phone("w320dp-h569dp-port-xhdpi", 640, 1138, 48, 96, 320f),
        Phone("w360dp-h640dp-port-xhdpi", 720, 1280, 48, 96, 294f),
        Phone("w360dp-h780dp-port-xxhdpi", 1080, 2340, 103, 144, 415.64f),
    )

    /** Runs [check] on each small phone at the usual text size, at the largest the page follows and at Android's largest. */
    private fun onSmallPhones(check: (GameView, String) -> Unit) {
        for (phone in phones) for (font in listOf(1f, 1.3f, 2f)) {
            RuntimeEnvironment.setQualifiers(phone.name)
            RuntimeEnvironment.setFontScale(font)
            TestViews.xdpi(phone.xdpi)
            TestViews.app().getSharedPreferences("donuts", 0).edit().clear().commit()
            val p = Prefs(TestViews.app())
            p.stickersAnnounced = 0xFFF
            p.friendsMet = FriendRules.FRIEND_COUNT
            p.toppingsEarned = ToppingRules.EARNABLE
            val v = TestViews.gameView(phone.w, phone.h, 6)
            v.insetT = phone.insetT; v.insetB = phone.insetB
            v.computeLayout()
            check(v, "${phone.name} font $font")
        }
    }

    /** What the open panel shows: the words drawn from its [title] on, outlines left out. */
    private fun panelWords(v: GameView, title: String): List<Word> {
        val c = WordCanvas(Bitmap.createBitmap(v.surfaceW, v.surfaceH, Bitmap.Config.ARGB_8888), v.resources.displayMetrics.density)
        v.drawFrame(c)
        val from = c.words.indexOfFirst { it.text == title }
        assertTrue("$title is drawn", from >= 0)
        val seen = ArrayList<Word>()
        for (w in c.words.drop(from)) if (w.text != "\u2713" && seen.none { it.text == w.text && it.box == w.box }) seen += w
        return seen
    }

    private fun checkPanel(v: GameView, panel: RectF, title: String, at: String) {
        val dp = v.resources.displayMetrics.density
        assertTrue("$at: $panel", panel.left >= 0f && panel.right <= v.surfaceW && panel.top >= v.insetT && panel.bottom <= v.surfaceH - v.insetB)
        val nodes = v.accessNodes()
        for (n in nodes) if (n.clickable) {
            assertTrue("$at: ${n.label} ${n.bounds.width() / dp} x ${n.bounds.height() / dp} dp",
                n.bounds.width() >= TOUCH_DP * dp - 0.5f && n.bounds.height() >= TOUCH_DP * dp - 0.5f)
            assertTrue("$at: ${n.label} leaves the panel", panel.contains(n.bounds))
            for (o in nodes) if (o !== n && o.clickable) assertFalse("$at: ${n.label} on ${o.label}", RectF.intersects(n.bounds, o.bounds))
        }
        val words = panelWords(v, title)
        for (w in words) {
            assertTrue("$at: $w", w.sizeDp >= LABEL_MIN_DP - 0.05f)
            assertTrue("$at: $w leaves $panel", w.box.left >= panel.left && w.box.right <= panel.right && w.box.bottom <= panel.bottom)
            for (n in nodes) if (n.clickable && n.bounds.contains(w.box.centerX(), w.box.centerY()))
                assertTrue("$at: $w leaves ${n.bounds}", n.bounds.contains(w.box))
            for (o in words) if (o !== w) assertFalse("$at: $w on $o", RectF.intersects(w.box, o.box))
        }
    }

    @Test fun stevensSettingsPageFitsASmallPhone() = onSmallPhones { v, at ->
        openSettings(v)
        checkPanel(v, v.panelRect, "Settings", at)
    }

    @Test fun theGateFitsASmallPhone() = onSmallPhones { v, at ->
        openSettings(v)
        tap(v, v.settingsGrownRect)
        slidePanels(v)      // past the page's pop, which starts a little smaller
        checkPanel(v, v.panelRect, "Grown-ups only", at)
    }

    @Test fun theGrownUpsPageFitsASmallPhone() = onSmallPhones { v, at ->
        repeat(1200) { v.playTally.record(3 + it % 6) }
        openGrownUps(v)
        assertEquals("$at: 8x8", v.surfaceW == 1080, v.canPickGrid(1))
        slidePanels(v)
        checkPanel(v, v.panelRect, "Grown-ups", at)
    }

    @Test fun anArmedButtonsWordsStandClearOfItsDrainingBar() = onSmallPhones { v, at ->
        openGrownUps(v)
        slidePanels(v)
        for (r in listOf(v.settingsResetRect, v.settingsStickersRect)) {
            tap(v, r)      // one tap only arms it
            val bar = r.bottom - 8f * v.u * v.settingsSc
            val words = panelWords(v, "Grown-ups").filter { r.contains(it.box.centerX(), it.box.centerY()) }
            assertTrue("$at: $words", words.any { it.text.endsWith("?") })
            // 0.2 of the text size hangs below the line ("New game?"): that is 0.28 of a capital's height
            for (w in words) assertTrue("$at: $w reaches the bar at $bar", w.box.bottom + w.box.height() * 0.28f <= bar)
        }
    }

    @Test fun theStickerPagesFitASmallPhone() = onSmallPhones { v, at ->
        openStickers(v)
        for (page in 0..2) {
            v.stickersPage = page
            v.computeLayout()
            TestViews.frames(v, TestViews.canvas(v), 2)
            val title = panelTitle(v)
            checkPanel(v, v.stickerPanelRect, title, "$at page $page")
        }
    }

    /** The first word drawn in the sticker panel's title row. */
    private fun panelTitle(v: GameView): String {
        val c = WordCanvas(Bitmap.createBitmap(v.surfaceW, v.surfaceH, Bitmap.Config.ARGB_8888), 1f)
        v.drawFrame(c)
        return c.words.last { it.box.centerY() < v.stickerPanelRect.top + 60f * v.u && it.box.centerY() > v.stickerPanelRect.top }.text
    }

    @Test fun aLabelIsCutAtTheSpaceNearestItsMiddle() {
        assertEquals("Captain".length, middleSpace("Captain Glaze"))
        assertEquals("Reset".length, middleSpace("Reset progress"))
        assertEquals("one two".length, middleSpace("one two three"))
        assertEquals(-1, middleSpace("Snowflakes"))
    }
}
