package com.donuts.game

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.view.MotionEvent
import androidx.core.view.ViewCompat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
class GameLayoutTest {
    private val eps = 0.01f

    private val surfaces = listOf(
        "phone" to (1080 to 2400),
        "small phone" to (720 to 1280),
        "tablet" to (1600 to 2560),
        "landscape" to (2400 to 1080)
    )
    private val grids = listOf(6, 8)

    private fun inside(outer: RectF, r: RectF, tol: Float = eps) =
        r.left >= outer.left - tol && r.top >= outer.top - tol &&
            r.right <= outer.right + tol && r.bottom <= outer.bottom + tol

    private fun surfaceRect(v: GameView) = RectF(0f, 0f, v.surfaceW.toFloat(), v.surfaceH.toFloat())
    private fun boardRect(v: GameView): RectF {
        val side = v.cellSize * v.board.cols
        return RectF(v.boardLeft, v.boardTop, v.boardLeft + side, v.boardTop + side)
    }
    private fun overlap(a: RectF, b: RectF) =
        a.left < b.right - eps && b.left < a.right - eps && a.top < b.bottom - eps && b.top < a.bottom - eps

    private fun forAll(block: (String, GameView) -> Unit) {
        for ((name, wh) in surfaces) for (g in grids) {
            block("$name ${wh.first}x${wh.second} grid $g", TestViews.gameView(wh.first, wh.second, g))
        }
    }

    /** Run [block] on each settings page in turn, then go back to Steven's page. */
    private fun pages(v: GameView, block: (Int) -> Unit) {
        for (page in SETTINGS_KID..SETTINGS_GROWN) { v.showSettingsPage(page); block(page) }
        v.showSettingsPage(SETTINGS_KID)
    }

    private fun assertNoOverlap(label: String, rects: List<Pair<String, RectF>>) {
        for (i in rects.indices) for (j in i + 1 until rects.size) {
            assertTrue("$label: ${rects[i].first} overlaps ${rects[j].first}", !overlap(rects[i].second, rects[j].second))
        }
    }

    @Test fun boardIsSquareCelledAndInsideTheSurface() = forAll { n, v ->
        assertTrue("$n: cellSize", v.cellSize > 0f)
        assertEquals("$n: board is square", v.board.rows, v.board.cols)
        assertTrue("$n: board inside surface", inside(surfaceRect(v), boardRect(v)))
    }

    @Test fun partyMeterSitsBetweenTheButtonsInsideTheSurface() = forAll { n, v ->
        val m = v.partyMeterRect
        assertTrue("$n: meter shown", !m.isEmpty)
        assertTrue("$n: meter inside surface", inside(surfaceRect(v), m))
        assertTrue("$n: right of the star", m.left > v.stickersBtnRect.right)
        assertTrue("$n: left of the gear", m.right < v.settingsBtnRect.left)
        assertTrue("$n: above or beside the board", if (v.sideColumn) m.right < v.boardLeft else m.bottom <= v.boardTop)
    }

    @Test fun theBoardAndWhatStandsBesideItAreCentredHorizontally() = forAll { n, v ->
        val b = boardRect(v)
        assertEquals("$n: a column only on the wide screen", v.surfaceW > v.surfaceH, v.sideColumn)
        val left = if (v.sideColumn) v.counterRect.left else b.left
        assertEquals("$n: centred", v.surfaceW / 2f, (left + b.right) / 2f, 1f)
    }

    @Test fun boardDoesNotOverlapHudButtonsOrCounter() = forAll { n, v ->
        val b = boardRect(v)
        assertTrue("$n: stickers button clear", !overlap(b, v.stickersBtnRect))
        assertTrue("$n: gear button clear", !overlap(b, v.settingsBtnRect))
        assertTrue("$n: counter has height", v.counterRect.height() > 0f)
        assertTrue("$n: counter clear", !overlap(b, v.counterRect))
        assertTrue("$n: strip inside surface", inside(surfaceRect(v), v.boxStrip.rect))
        assertTrue("$n: strip clear", !overlap(b, v.boxStrip.rect))
        // Top to bottom: buttons, counter, box, with the board after the buttons or beside all three
        assertTrue("$n: counter under the buttons", v.counterRect.top >= v.stickersBtnRect.bottom)
        assertTrue("$n: strip under the counter", v.boxStrip.rect.top >= v.counterRect.bottom - eps)
        if (v.sideColumn) {
            for (r in listOf(v.settingsBtnRect, v.counterRect, v.chipSlot, v.boxStrip.rect)) assertTrue("$n: left of the board", r.right <= b.left)
            assertTrue("$n: the chip has its own place", v.chipSlot.height() >= 40f * v.u - eps && v.chipSlot.bottom < v.counterRect.top)
            assertEquals("$n: buttons level with the board's top", b.top, v.stickersBtnRect.top, eps)
            assertEquals("$n: box level with the board's foot", b.bottom, v.boxStrip.rect.bottom, eps)
        } else {
            assertTrue("$n: stickers btn above board", v.stickersBtnRect.bottom <= b.top + eps)
            assertEquals("$n: counter under the board", b.bottom + 6f * v.u, v.counterRect.top, eps)
        }
    }

    @Test fun chromeKeepsTheMarginFromTheTopAndBottomEdges() = forAll { n, v ->
        val margin = 12f * v.u
        assertTrue("$n: stickers btn keeps top margin", v.stickersBtnRect.top >= v.insetT + margin - 0.5f)
        assertTrue("$n: strip keeps bottom margin", v.boxStrip.rect.bottom <= v.surfaceH - v.insetB - margin + 0.5f)
    }

    @Test fun hudButtonsAreInsideAndBigEnough() = forAll { n, v ->
        val minPx = 48f * v.uiScale.density
        for ((name, r) in listOf("stickers" to v.stickersBtnRect, "settings" to v.settingsBtnRect)) {
            assertTrue("$n: $name inside", inside(surfaceRect(v), r))
            assertTrue("$n: $name width ${r.width()}", r.width() >= minPx)
            assertTrue("$n: $name height ${r.height()}", r.height() >= minPx)
        }
        assertTrue("$n: buttons apart", !overlap(v.stickersBtnRect, v.settingsBtnRect))
        assertTrue("$n: star left of gear", v.stickersBtnRect.right <= v.settingsBtnRect.left)
    }

    @Test fun settingsPanelButtonsFitAndDoNotOverlap() = forAll { n, v ->
        pages(v) { page ->
            assertTrue("$n p$page: panel inside", inside(surfaceRect(v), v.panelRect))
            val all = when (page) {
                SETTINGS_KID -> listOf(
                    "sound0" to v.soundRects[0], "sound1" to v.soundRects[1],
                    "voice0" to v.voiceRects[0], "voice1" to v.voiceRects[1],
                    "buzz0" to v.buzzRects[0], "buzz1" to v.buzzRects[1],
                    "hint0" to v.hintRects[0], "hint1" to v.hintRects[1],
                    "grown" to v.settingsGrownRect
                ) + (0..2).map { "icon$it" to v.settingsIconRects[it] } + listOf("icon6" to v.settingsIconRects[ICON_VOICE])
                SETTINGS_GATE -> v.gateKeyRects.mapIndexed { d, r -> "key$d" to r } + listOf("answer" to v.gateAnswerRect)
                else -> listOf(
                    "grid0" to v.gridRects[0], "grid1" to v.gridRects[1],
                    "reset" to v.settingsResetRect, "stickers" to v.settingsStickersRect,
                    "icon3" to v.settingsIconRects[ICON_GRID], "tally" to v.settingsTallyRect,
                    "motion0" to v.motionRects[0], "motion1" to v.motionRects[1],
                    "icon4" to v.settingsIconRects[ICON_MOTION]
                )
            } + listOf("close" to v.settingsCloseRect)
            for ((name, r) in all) {
                assertTrue("$n p$page: $name inside panel", inside(v.panelRect, r))
                assertTrue("$n p$page: $name has size", r.width() > 0f && r.height() > 0f)
            }
            assertNoOverlap("$n p$page", all)
        }
    }

    @Test fun theGateKeypadIsThreeAcrossWithZeroUnderEight() = forAll { n, v ->
        v.showSettingsPage(SETTINGS_GATE)
        val keys = v.gateKeyRects
        for (d in 1..9) assertEquals("$n: key$d row", keys[1 + (d - 1) / 3 * 3].top, keys[d].top, eps)
        assertEquals("$n: 0 under 8", keys[8].centerX(), keys[0].centerX(), eps)
        assertTrue("$n: 0 below 7", keys[0].top > keys[7].bottom)
        assertTrue("$n: answer above the keys", v.gateAnswerRect.bottom < keys[1].top)
        assertEquals("$n: keypad centred", v.panelRect.centerX(), keys[5].centerX(), 1f)
        v.showSettingsPage(SETTINGS_KID)
    }

    @Test fun stickersPanelTilesAndButtonsFitAndDoNotOverlap() = forAll { n, v ->
        assertTrue("$n: panel inside", inside(surfaceRect(v), v.stickerPanelRect))
        val all = v.stickerRects.mapIndexed { i, r -> "tile$i" to r } +
            listOf("box" to v.donutBoxRect, "close" to v.stickersCloseRect,
                "stickersTab" to v.stickersTabRect, "friendsTab" to v.friendsTabRect)
        for ((name, r) in all) assertTrue("$n: $name inside panel", inside(v.stickerPanelRect, r))
        assertNoOverlap(n, all)
        for ((name, r) in listOf("stickersTab" to v.stickersTabRect, "friendsTab" to v.friendsTabRect)) {
            assertTrue("$n: $name height ${r.height()}", r.height() >= 48f * v.u - eps)
            assertTrue("$n: $name width ${r.width()}", r.width() >= 48f * v.u)
        }
        val side = v.stickerRects[0].width()
        for (r in v.stickerRects) {
            assertEquals("$n: tiles square", r.width(), r.height(), eps)
            assertEquals("$n: tiles equal", side, r.width(), eps)
        }
    }

    /**
     * Sizes in dp under a 24 dp status bar, with the 48 dp of three-button navigation where a size ends in "+48".
     * Four columns only where they make the tiles larger than three do, six on a wide panel.
     */
    @Test fun theStickerColumnsGiveTheLargestTiles() {
        val columns = mapOf("411x914+48" to 3, "360x640+0" to 3, "360x640+48" to 4, "320x480+0" to 4,
            "673x841+0" to 4, "841x673+0" to 6, "800x1280+0" to 3, "1280x800+0" to 6)
        assertEquals(columns, columns.mapValues { (size, _) ->
            val (w, h, foot) = size.split("x", "+").map { it.toInt() }
            val v = TestViews.gameView(w, h, 6)
            v.insetT = 24
            v.insetB = foot
            v.computeLayout()
            v.stickerRects.count { it.top == v.stickerRects[0].top }
        })
    }

    /** The gallery's larger sizes at their real densities: only the two tablets grow the box and the stats. */
    @Test fun theDonutBoxAndStatsGrowOnlyOnTablets() {
        data class Case(val w: Int, val h: Int, val q: String, val roomy: Boolean, val beside: Boolean)
        val cases = listOf(
            Case(1080, 2400, "w411dp-h914dp-port-420dpi", false, false),
            Case(2400, 1080, "w914dp-h411dp-land-420dpi", false, false),
            Case(720, 1280, "w360dp-h640dp-port-xhdpi", false, false),
            Case(1080, 2340, "w360dp-h780dp-port-xxhdpi", false, false),
            Case(1600, 2560, "w800dp-h1280dp-port-xhdpi", true, false),
            Case(2560, 1600, "w1280dp-h800dp-land-xhdpi", true, true))
        for ((w, h, q, roomy, beside) in cases) for (g in grids) {
            RuntimeEnvironment.setQualifiers(q)
            val v = TestViews.gameView(w, h, g); val n = "${w}x$h grid $g"
            assertEquals("$n: beside", beside, v.statsBeside)
            assertEquals("$n: box height", (if (roomy) 88f else 64f) * v.u, v.donutBoxRect.height(), eps)
            assertEquals("$n: stats size", (if (beside) 26f else if (roomy) 24f else 18f) * v.u, v.statsSize, eps)
            assertTrue("$n: stats inside", inside(v.stickerPanelRect, v.statsRect))
            assertTrue("$n: stats clear of the box", !overlap(v.statsRect, v.donutBoxRect))
            assertTrue("$n: stats clear of close", !overlap(v.statsRect, v.stickersCloseRect))
            for (r in v.stickerRects) assertTrue("$n: stats clear of tiles", !overlap(v.statsRect, r))
            if (beside) {
                assertEquals("$n: same row", v.donutBoxRect.top, v.statsRect.top, eps)
                assertTrue("$n: stats right of the box", v.statsRect.left >= v.donutBoxRect.right)
            }
        }
    }

    @Test fun eachSettingsPictureSitsLeftOfItsChoicesInTheSameRow() = forAll { n, v ->
        // In page order: Steven's page has Sound, Voice, Buzz, Hints; the grown-ups page Size, then Motion
        val rows = listOf(ICON_SOUND to v.soundRects, ICON_VOICE to v.voiceRects, ICON_BUZZ to v.buzzRects,
            ICON_HINTS to v.hintRects, ICON_GRID to v.gridRects, ICON_MOTION to v.motionRects)
        for ((ri, row) in rows.withIndex()) {
            val (i, choices) = row
            v.showSettingsPage(if (i == ICON_GRID || i == ICON_MOTION) SETTINGS_GROWN else SETTINGS_KID)
            val k = v.u * v.settingsSc
            val icon = v.settingsIconRects[i]
            assertEquals("$n: icon$i width", 88f * k, icon.width(), eps)
            assertEquals("$n: icon$i height", 76f * k, icon.height(), eps)
            assertEquals("$n: icon$i left", v.panelRect.left + 16f * k, icon.left, eps)
            for ((j, b) in choices.withIndex()) {
                assertTrue("$n: row$i choice$j right of picture", b.left >= icon.right)
                assertEquals("$n: row$i choice$j height", 60f * k, b.height(), eps)
                assertEquals("$n: row$i choice$j centred on the picture", icon.centerY(), b.centerY(), eps)
            }
            if (ri in 1..3 || i == ICON_MOTION) assertEquals("$n: row gap", 12f * k, icon.top - v.settingsIconRects[rows[ri - 1].first].bottom, eps)
        }
        v.showSettingsPage(SETTINGS_KID)
    }

    @Test fun panelsAreCentredHorizontally() = forAll { n, v ->
        assertEquals("$n: settings", v.surfaceW / 2f, v.panelRect.centerX(), 1f)
        assertEquals("$n: stickers", v.surfaceW / 2f, v.stickerPanelRect.centerX(), 1f)
    }

    @Test fun buttonRowsAndStripHaveTheDesignedSizesAndGaps() = forAll { n, v ->
        val b = boardRect(v)
        val s = v.boxStrip.rect
        assertEquals("$n: strip left", if (v.sideColumn) v.stickersBtnRect.left else b.left, s.left, eps)
        assertEquals("$n: strip right", if (v.sideColumn) v.settingsBtnRect.right else b.right, s.right, eps)
        if (!v.sideColumn) assertEquals("$n: strip top", v.counterRect.bottom, s.top, eps)
        assertTrue("$n: strip height ${s.height()}", s.height() >= 64f * v.u - eps)

        v.showSettingsPage(SETTINGS_GROWN)
        val k = v.u * v.settingsSc
        val pad = 16f * k
        val p = v.panelRect
        val reset = v.settingsResetRect; val stk = v.settingsStickersRect; val close = v.settingsCloseRect
        assertEquals("$n: reset left", p.left + pad, reset.left, eps)
        assertEquals("$n: reset height", 56f * k, reset.height(), eps)
        assertEquals("$n: reset width = stickers width", reset.width(), stk.width(), eps)
        assertEquals("$n: gap between", pad, stk.left - reset.right, eps)
        assertEquals("$n: stickers right", p.right - pad, stk.right, eps)
        assertEquals("$n: close height", 56f * k, close.height(), eps)
        assertEquals("$n: close left", p.left + pad, close.left, eps)
        assertEquals("$n: close right", p.right - pad, close.right, eps)
        assertEquals("$n: close bottom", p.bottom - 24f * k - pad, close.bottom, eps)
        v.showSettingsPage(SETTINGS_KID)
        val kk = v.u * v.settingsSc
        assertEquals("$n: grown-ups height", 56f * kk, v.settingsGrownRect.height(), eps)
        assertEquals("$n: grown-ups full width", v.panelRect.width() - 32f * kk, v.settingsGrownRect.width(), eps)
        v.showSettingsPage(SETTINGS_GATE)
        assertEquals("$n: gate back bottom", v.panelRect.bottom - 16f * v.u * v.settingsSc, v.settingsCloseRect.bottom, eps)
        v.showSettingsPage(SETTINGS_KID)

        val sp = v.stickerPanelRect; val sc = v.stickersCloseRect
        assertEquals("$n: sticker close height", 56f * v.u, sc.height(), eps)
        assertEquals("$n: sticker close bottom", sp.bottom - 10f * v.u, sc.bottom, eps)
        assertEquals("$n: sticker close left", sp.left + 10f * v.u, sc.left, eps)
        assertEquals("$n: sticker close right", sp.right - 10f * v.u, sc.right, eps)
    }

    @Test fun panelsAreCentredVertically() = forAll { n, v ->
        pages(v) { page -> assertEquals("$n: settings p$page", v.surfaceH / 2f, v.panelRect.centerY(), 1f) }
        assertEquals("$n: stickers", v.surfaceH / 2f, v.stickerPanelRect.centerY(), 1f)
    }
    @Test @Config(qualifiers = "xxhdpi")
    fun realDensityPhoneStaysInsideAndKeepsTouchTargets() {
        for (g in grids) {
            val v = TestViews.gameView(1080, 2400, g)
            assertEquals(3f, v.uiScale.density, 0.01f)
            assertTrue(inside(surfaceRect(v), boardRect(v)))
            assertTrue(v.stickersBtnRect.width() >= 48f * 3f)
            assertTrue(inside(surfaceRect(v), v.panelRect))
            assertTrue(inside(surfaceRect(v), v.stickerPanelRect))
            assertTrue(inside(v.stickerPanelRect, v.stickersTabRect) && inside(v.stickerPanelRect, v.friendsTabRect))
            assertTrue(v.stickersTabRect.height() >= 48f * 3f - eps && v.friendsTabRect.height() >= 48f * 3f - eps)
            pages(v) { page -> assertEquals("page $page", 1f, v.settingsSc, 0f) }
        }
    }

    @Test @Config(qualifiers = "xxhdpi")
    fun shortLandscapeShrinksTheSettingsPanelToFit() {
        val v = TestViews.gameView(2400, 1080, 6)
        assertTrue("scaled down: ${v.settingsSc}", v.settingsSc < 1f)
        assertTrue(inside(surfaceRect(v), v.panelRect))
        assertTrue(inside(v.panelRect, v.settingsCloseRect))
        assertTrue(inside(v.panelRect, v.settingsGrownRect))
        for (r in v.settingsIconRects.take(3)) assertTrue(inside(v.panelRect, r))
        pages(v) { page -> assertTrue("page $page inside", inside(surfaceRect(v), v.panelRect)) }
        v.showSettingsPage(SETTINGS_GROWN)
        assertTrue(inside(v.panelRect, v.gridRects[1]))
        assertTrue(inside(v.panelRect, v.motionRects[1]))
        v.showSettingsPage(SETTINGS_KID)
        // The rows are taller than the old 56dp buttons yet the panel is shorter, so even
        // shrunk to fit, a choice is still a real touch target (old layout: about 28dp)
        val choiceDp = v.soundRects[0].height() / v.uiScale.density
        assertTrue("choice height ${choiceDp}dp", choiceDp >= 30f)
        assertTrue(inside(surfaceRect(v), v.stickerPanelRect))
        assertTrue(inside(v.stickerPanelRect, v.stickersTabRect) && inside(v.stickerPanelRect, v.friendsTabRect))
        assertTrue(v.stickersTabRect.height() >= 48f * 3f - eps)
        assertTrue(inside(surfaceRect(v), boardRect(v)))
    }

    @Test fun insetsKeepEverythingInTheSafeArea() {
        val v = TestViews.gameView(1080, 2400, 6)
        v.insetL = 60; v.insetR = 40; v.insetT = 120; v.insetB = 90
        v.computeLayout()
        val safe = RectF(60f, 120f, 1080f - 40f, 2400f - 90f)
        assertTrue(inside(safe, boardRect(v)))
        assertTrue(inside(safe, v.stickersBtnRect))
        assertTrue(inside(safe, v.settingsBtnRect))
        assertTrue(inside(safe, v.boxStrip.rect))
        assertTrue(inside(safe, v.panelRect))
        assertTrue(inside(safe, v.stickerPanelRect))
        assertEquals((safe.left + safe.right) / 2f, boardRect(v).centerX(), 1f)
    }

    /** The audit's smallest phone (320x569 dp, status bar and three navigation buttons): the board keeps its cells. */
    @Test @Config(qualifiers = "w320dp-h569dp-port-xhdpi")
    fun theSmallestPhoneKeepsItsTouchTargets() {
        val v = TestViews.gameView(640, 1138, 6)
        v.insetT = 48; v.insetB = 96
        v.computeLayout()
        val dp = v.resources.displayMetrics.density
        assertEquals("the qualifier sets the density", 2f, dp, 0.01f)
        assertTrue("cells ${v.cellSize / dp} dp", v.cellSize >= 44f * dp)
        for (r in listOf(v.stickersBtnRect, v.settingsBtnRect, v.donutBoxRect)) {
            assertTrue("$r", r.width() >= TOUCH_DP * dp - 0.5f && r.height() >= TOUCH_DP * dp - 0.5f)
        }
        for (r in listOf(v.stickersBtnRect, v.settingsBtnRect, v.donutBoxRect, v.counterRect, boardRect(v))) {
            assertTrue("$r", r.left >= 0f && r.right <= v.surfaceW)
            assertTrue("$r", r.top >= v.insetT && r.bottom <= v.surfaceH - v.insetB)
        }
    }

    @Test fun zeroSizeLeavesTheLayoutUntouched() {
        for ((w, h) in listOf(0 to 2400, 1080 to 0, 0 to 0)) {
            val v = TestViews.gameView()
            val before = snapshot(v)
            val uBefore = v.u
            v.surfaceW = w; v.surfaceH = h
            v.computeLayout()
            assertEquals("$w x $h", before, snapshot(v))
            assertEquals(uBefore, v.u, 0f)
        }
    }

    @Test fun computeLayoutIsIdempotent() = forAll { n, v ->
        val first = snapshot(v)
        v.computeLayout()
        assertEquals(n, first, snapshot(v))
        v.computeLayout()
        assertEquals(n, first, snapshot(v))
    }

    @Test fun biggerSurfaceGivesBiggerBoard() {
        val small = TestViews.gameView(720, 1280)
        val big = TestViews.gameView(1600, 2560)
        assertTrue(big.cellSize > small.cellSize)
        assertTrue(big.u >= small.u)   // at mdpi both are already at the 1.5x cap
    }

    @Test fun eightByEightCellsAreSmallerThanSixBySix() {
        val six = TestViews.gameView(1080, 2400, 6)
        val eight = TestViews.gameView(1080, 2400, 8)
        assertEquals(boardRect(six).width(), boardRect(eight).width(), 0.5f)
        assertTrue(eight.cellSize < six.cellSize)
    }

    @Test @Config(sdk = [29])
    fun backSwipeIsExcludedBesideTheBoardOnApi29() = checkExclusion(expected = true)

    @Test @Config(sdk = [34])
    fun backSwipeIsExcludedBesideTheBoardOnApi34() = checkExclusion(expected = true)

    @Test @Config(sdk = [28])
    fun backSwipeIsNotExcludedBelowApi29() = checkExclusion(expected = false)

    @Test @Config(sdk = [29])
    fun onATabletTheStripsAreStillOnly200DpTall() = checkExclusion(expected = true, w = 1600, h = 2560)

    @Test @Config(sdk = [34])
    fun theBackSwipeStripsFollowTheFingerAndStayBesideTheBoard() {
        val v = TestViews.gameView(1080, 2400, 6)
        val boardBottom = v.boardTop + v.cellSize * v.board.rows
        val tall = ViewCompat.getSystemGestureExclusionRects(v)[0].height()
        for (row in listOf(0, 3, 5)) {
            val y = v.boardTop + (row + 0.5f) * v.cellSize
            TestViews.touch(v, MotionEvent.ACTION_DOWN, 4f, y)
            for (r in ViewCompat.getSystemGestureExclusionRects(v)) {
                assertTrue("row $row is covered by $r", y >= r.top && y <= r.bottom)
                assertTrue("$r stays beside the board", r.top >= v.boardTop - 1f && r.bottom <= boardBottom + 1f)
                assertEquals("the system honours only 200 dp a side", tall, r.height())
            }
            TestViews.touch(v, MotionEvent.ACTION_UP, 4f, y)
        }
    }

    @Test @Config(sdk = [34])
    fun theBareStripBesideTheBoardStaysTheSystems() {
        val v = TestViews.gameView(1080, 2400, 6)
        val y = v.boardTop + 2.5f * v.cellSize
        TestViews.touch(v, MotionEvent.ACTION_DOWN, 4f, y)
        val rects = ViewCompat.getSystemGestureExclusionRects(v)
        val b = boardRect(v)
        assertFalse("a second swipe from there leaves", rects.any { it.contains(4, y.toInt()) })
        assertTrue("a chain can start on the outer donuts", rects.any { it.contains(b.left.toInt() + 4, y.toInt()) })
        assertTrue(rects.any { it.contains(b.right.toInt() - 4, y.toInt()) })
        TestViews.touch(v, MotionEvent.ACTION_UP, 4f, y)
    }

    @Test @Config(sdk = [34])
    fun aBoardAwayFromTheScreenEdgeLeavesTheBackSwipeAlone() {
        val v = TestViews.gameView(2400, 1080, 6)
        assertTrue(v.sideColumn)
        assertTrue("the board ends well inside the screen", v.surfaceW - boardRect(v).right > 48f)
        assertTrue(ViewCompat.getSystemGestureExclusionRects(v).isEmpty())
    }

    /** A chain's word stays on the board; only the prompt's "YAY!" stands in the column beside it. */
    @Test fun aWordOnTheBoardStaysOutOfTheColumnBesideIt() {
        val v = TestViews.gameView(1280, 800, 6)
        assertTrue(v.sideColumn)
        val at = ArrayList<Float>()
        val c = object : Canvas(Bitmap.createBitmap(1280, 800, Bitmap.Config.ARGB_8888)) {
            override fun translate(dx: Float, dy: Float) { at += dx; super.translate(dx, dy) }
        }
        val wide = "m".repeat(200)      // these tests' canvas counts a letter as one pixel
        v.floatLabels.clear()
        v.floatLabels += FloatLabel(wide, v.boardLeft + v.cellSize / 2f, v.boardTop + v.cellSize, Color.RED, 1_000L)
        v.floatLabels += FloatLabel("YAY!", v.counterRect.centerX(), v.counterRect.top, Color.RED, 1_000L)
        v.drawFloatLabels(c, 1_100L)
        assertEquals(2, at.size)
        assertTrue("the word is wide enough to need moving", v.textOutlinePaint.measureText(wide) > v.cellSize)
        assertTrue("it reaches into the column", at[0] - v.textOutlinePaint.measureText(wide) / 2f >= v.boardLeft)
        assertEquals("it stays in the column", v.counterRect.centerX(), at[1], eps)
        assertTrue(at[1] < v.boardLeft)
    }

    private fun checkExclusion(expected: Boolean, w: Int = 1080, h: Int = 2400) {
        val v = TestViews.gameView(w, h, 6)
        val rects = ViewCompat.getSystemGestureExclusionRects(v)
        if (!expected) { assertTrue(rects.isEmpty()); return }
        assertEquals(2, rects.size)
        val (left, right) = rects.sortedBy { it.left }
        val near = Math.round(48f * v.resources.displayMetrics.density)
        assertEquals("from the board's own edge on", Math.round(boardRect(v).left), left.left)
        assertEquals(Math.round(boardRect(v).right), right.right)
        assertTrue("the bare strip stays the system's", left.left > 0 && right.right < v.surfaceW)
        assertEquals(near, left.right)
        assertEquals(v.surfaceW - near, right.left)
        for (r in rects) {
            assertTrue(r.top >= v.boardTop.toInt() - 1)
            assertTrue(r.bottom <= (v.boardTop + v.cellSize * v.board.cols).toInt() + 1)
            assertTrue(r.height() > 0)
        }
        assertEquals(left.top, right.top)
        assertEquals(left.bottom, right.bottom)
        val density = v.resources.displayMetrics.density
        assertTrue("tall strip capped at 200 real dp", left.height() <= (200f * density).toInt() + 1)
        // vertically centred on the board
        val mid = (left.top + left.bottom) / 2f
        assertTrue(abs(mid - (v.boardTop + v.cellSize * v.board.cols / 2f)) < 2f)
    }

    private fun snapshot(v: GameView): List<Any> {
        val rects = mutableListOf<RectF>()
        rects += listOf(v.stickersBtnRect, v.settingsBtnRect, v.panelRect, v.stickerPanelRect,
            v.settingsCloseRect, v.settingsResetRect, v.settingsStickersRect, v.stickersCloseRect,
            v.donutBoxRect, v.boxStrip.rect, v.counterRect, v.chipSlot, v.settingsGrownRect, v.gateAnswerRect)
        rects += v.settingsPageRects + v.settingsPageClose + v.gateKeyRects
        rects += v.soundRects + v.voiceRects + v.buzzRects + v.hintRects + v.gridRects + v.motionRects + v.stickerRects
        return listOf(v.cellSize, v.boardLeft, v.boardTop, v.u, v.settingsSc) +
            rects.map { it.toShortString() }
    }
}
