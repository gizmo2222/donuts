package com.donuts.game

import android.graphics.*
import androidx.core.view.ViewCompat
import kotlin.math.*

// Where everything sits: board, HUD and the two panels.
// Part of GameView: these are extension functions on it, split out of GameView.kt.

/** The least a finger needs, in dp: what Android asks of a touch target. */
internal const val TOUCH_DP = 48f

/**
 * The least a donut needs on the glass, in mm, where it is under [TOUCH_DP]: what 48 dp comes to on a Pixel 8a. Many
 * phones draw a dp bigger than the 1/160 inch it stands for, so the 42 dp donuts of a Galaxy S24 are 7.7 mm wide. On a
 * 5-inch phone 42 dp is 7.3 mm, and that stays too small.
 */
internal const val TOUCH_MM = 7.4f

internal fun GameView.computeLayout() {
    val w = surfaceW.toFloat(); val h = surfaceH.toFloat()
    if (w == 0f || h == 0f) return
    uiScale.update(surfaceW, surfaceH)
    u = uiScale.u

    // Safe area: never lay content under the status bar, gesture bar, or a cutout.
    val safeL = insetL.toFloat();    val safeT = insetT.toFloat()
    val safeW = w - insetL - insetR; val safeH = h - insetT - insetB
    val plan = ScreenPlan(safeL, safeT, safeW, safeH, u)
    sideColumn = plan.beside
    cellSize   = plan.boardPx / board.cols
    boardLeft  = plan.boardLeft
    boardTop   = plan.boardTop
    counterRect.set(plan.chromeLeft, plan.counterTop, plan.chromeRight, plan.counterBottom)
    chipSlot.set(plan.chromeLeft, plan.chipTop, plan.chromeRight, plan.chipBottom)
    boxStrip.rect.set(plan.chromeLeft, plan.boxTop, plan.chromeRight, plan.boxBottom)

    // HUD: stickers at the left end of the button row, settings at its right end
    val btnH = plan.buttonPx; val btnY = plan.buttonTop
    stickersBtnRect = RectF(plan.chromeLeft, btnY, plan.chromeLeft + btnH, btnY + btnH)
    settingsBtnRect = RectF(plan.chromeRight - btnH, btnY, plan.chromeRight, btnY + btnH)
    // The party meter: a chunky pill centred between the two buttons
    val meterGap = 14f * u; val meterH = btnH * 0.5f
    val meterW = min(240f * u, settingsBtnRect.left - stickersBtnRect.right - meterGap * 2f)
    val meterCx = (plan.chromeLeft + plan.chromeRight) / 2f; val meterCy = btnY + btnH / 2f
    if (meterW > meterH * 2f) partyMeterRect.set(meterCx - meterW / 2f, meterCy - meterH / 2f, meterCx + meterW / 2f, meterCy + meterH / 2f)
    else partyMeterRect.setEmpty()

    // A size whose donuts would be smaller than a finger is not offered here; the biggest donuts always are
    for (i in gridOptions.indices)
        gridOffered[i] = i == 0 || LayoutMath.fingerWide(plan.boardPx / gridOptions[i], uiScale.density, uiScale.xdpi)

    excludeBackSwipe(plan.boardPx)
    layoutSettingsPanel(safeL, safeT, safeW, safeH)
    layoutStickersPanel(safeL, safeT, safeW, safeH)
    buildSprites()
}

/**
 * Settings panel, in design-dp. A page too tall for the screen first gives up its air, then part of the
 * phone's larger text (SettingsSizes). Only when that is not enough, on a phone lying on its side, is the
 * whole page shrunk by one factor.
 */
internal fun GameView.layoutSettingsPanel(safeL: Float, safeT: Float, safeW: Float, safeH: Float) {
    val pw     = min(safeW - 24f * u, 480f * u)
    val availH = safeH - 24f * u
    val font   = resources.configuration.fontScale.coerceIn(1f, SettingsSizes.FONT_MAX)
    settingsColumns = SettingsColumns(pw / u)
    for (page in SETTINGS_KID..SETTINGS_GROWN) {
        val sizes = SettingsSizes.fit(page, availH / u, font)
        val h = sizes.height(page) * u
        settingsPageSizes[page] = sizes
        settingsSc = if (h > availH + 1f) availH / h else 1f
        settingsPageSc[page] = settingsSc
        placeSettings(page, pw, h * settingsSc, safeL, safeT, safeW, safeH)
    }
    showSettingsPage(settingsPage)
}

/** Make [page] the shown settings page: the panel, its fit factor and its bottom button follow it. */
internal fun GameView.showSettingsPage(page: Int) {
    settingsPage      = page
    panelRect         = settingsPageRects[page]
    settingsSc        = settingsPageSc[page]
    settingsCloseRect = settingsPageClose[page]
}

/** Lay out one settings page, [ph] tall, with its sizes at the current [GameView.settingsSc]. */
internal fun GameView.placeSettings(page: Int, pw: Float, ph: Float, safeL: Float, safeT: Float, safeW: Float, safeH: Float) {
    val k = u * settingsSc
    val s = settingsPageSizes[page]; val c = settingsColumns
    val pad  = s.pad * k; val padX = c.pad * k
    val rowH = s.row * k; val step = rowH + s.rowGap * k
    val wideH = s.wide * k
    val pl = safeL + (safeW - pw) / 2f
    val pt = safeT + (safeH - ph) / 2f
    val first = pt + s.title * k     // the top of the page's first row
    settingsPageRects[page].set(pl, pt, pl + pw, pt + ph)

    // One row: the picture over its word, then its choices
    fun row(i: Int, top: Float, rects: Array<RectF>) {
        val x0 = pl + padX + c.icon * k
        settingsIconRects[i].set(pl + padX, top, x0, top + rowH)
        val gap = c.gap * k
        val bw = (pl + pw - padX - x0 - gap * rects.size) / rects.size
        val bTop = top + (rowH - s.choice * k) / 2f
        for (j in rects.indices) {
            val x = x0 + gap + j * (bw + gap)
            rects[j].set(x, bTop, x + bw, bTop + s.choice * k)
        }
    }
    val verBelow = if (page == SETTINGS_GATE) 0f else s.version * k
    settingsPageClose[page].set(pl + padX, pt + ph - verBelow - s.close * k - pad, pl + pw - padX, pt + ph - verBelow - pad)
    when (page) {
        SETTINGS_KID -> {
            row(ICON_SOUND, first, soundRects)
            row(ICON_VOICE, first + step, voiceRects)
            row(ICON_BUZZ, first + step * 2f, buzzRects)
            row(ICON_HINTS, first + step * 3f, hintRects)
            val gTop = first + step * 3f + rowH + s.gap * k
            settingsGrownRect = RectF(pl + padX, gTop, pl + pw - padX, gTop + wideH)
        }
        SETTINGS_GATE -> {
            val aw = 150f * k; val aTop = first + s.question * k; val aBottom = aTop + s.answer * k
            gateAnswerRect = RectF(pl + (pw - aw) / 2f, aTop, pl + (pw + aw) / 2f, aBottom)
            val keyH = s.key * k; val gapY = s.keyGap * k; val gapX = 14f * k
            val kw = min(104f * k, (pw - padX * 2f - gapX * 2f) / 3f)
            val x0 = pl + (pw - kw * 3f - gapX * 2f) / 2f
            for (d in 0..9) {
                val r = if (d == 0) 3 else (d - 1) / 3
                val col = if (d == 0) 1 else (d - 1) % 3
                val x = x0 + col * (kw + gapX); val y = aBottom + gapY * 2f + r * (keyH + gapY)
                gateKeyRects[d].set(x, y, x + kw, y + keyH)
            }
        }
        else -> {
            row(ICON_GRID, first, gridRects)
            row(ICON_MOTION, first + step, motionRects)
            row(ICON_REST, first + step * 2f, restRects)
            val rTop = first + step * 2f + rowH + s.gap * k
            val rw = (pw - padX * 3f) / 2f
            settingsResetRect    = RectF(pl + padX, rTop, pl + padX + rw, rTop + wideH)
            settingsStickersRect = RectF(pl + padX * 2f + rw, rTop, pl + pw - padX, rTop + wideH)
            val tTop = rTop + wideH + s.promise * k
            settingsTallyRect = RectF(pl + padX, tTop, pl + pw - padX, tTop + s.tally * k - pad)
        }
    }
}

/** Tiles bigger than this (dp) mean a tablet: the donut box and the stats grow too. */
internal const val ROOMY_TILE = 115f

/**
 * Sticker panel: 4 rows of 3 tiles, or 2 rows of 6 on wide short screens (landscape tablets) when that
 * gives bigger tiles, or 3 rows of 4 where those are the biggest (the smallest phones, an open foldable).
 * Tiles are sized by whichever of width or height is tighter.
 */
internal fun GameView.layoutStickersPanel(safeL: Float, safeT: Float, safeW: Float, safeH: Float) {
    val spPad    = 10f * u
    val spTitleH = 56f * u
    val spCloseH = 56f * u
    val minGut   = 14f * u
    fun availFor(boxH: Float, statsH: Float) = safeH - 24f * u - (spTitleH + boxH + statsH + spCloseH + spPad * 5f)
    fun sideFor(cols: Int, maxW: Float, availH: Float) =
        min(LayoutMath.fitSide(maxW - spPad * 2f, cols, minGut), LayoutMath.fitSide(availH, 12 / cols, minGut))
    val maxW3 = min(safeW - 24f * u, 560f * u)
    val maxW6 = min(safeW - 24f * u, 960f * u)
    val phoneAvail = availFor(64f * u, 28f * u)
    // As many columns as give the largest tiles; three when it makes no difference
    val three = sideFor(3, maxW3, phoneAvail)
    val four  = sideFor(4, maxW3, phoneAvail)
    val wide  = sideFor(6, maxW6, phoneAvail) > max(three, four)
    val cols  = if (wide) 6 else if (four > three) 4 else 3
    val rows  = 12 / cols
    val maxW  = if (wide) maxW6 else maxW3
    val minW  = min(320f * u, maxW)   // still fits the donut box row, the stats line and Close
    // A phone's tiles come out at about 110dp at most. Past ROOMY_TILE (a tablet) the donut box and the
    // stats grow to match the tiles; on a wide panel they share one row, the stats as two lines.
    val roomy = sideFor(cols, maxW, phoneAvail) > ROOMY_TILE * u
    statsBeside = roomy && wide
    val spBoxH   = (if (roomy) 88f else 64f) * u      // the donut box: the goal that never runs out
    val spStatsH = (if (statsBeside) 0f else if (roomy) 36f else 28f) * u
    statsSize    = (if (statsBeside) 26f else if (roomy) 24f else 18f) * u
    val fixedH   = spTitleH + spBoxH + spStatsH + spCloseH + spPad * 5f
    val side  = sideFor(cols, maxW, availFor(spBoxH, spStatsH))
    tileLook = TileLook(side, uiScale.density)
    val gut   = LayoutMath.gutter(side, minGut)
    val gridW = side * cols + gut * (cols - 1)
    // Hugs the grid when height limits the tiles; never narrower than minW
    val spW  = (gridW + spPad * 2f).coerceIn(minW, maxW)
    val spH  = fixedH + side * rows + gut * (rows - 1)
    val spL  = safeL + (safeW - spW) / 2f
    val spT  = safeT + (safeH - spH) / 2f
    stickerPanelRect = RectF(spL, spT, spL + spW, spT + spH)
    val gridX0 = spL + (spW - gridW) / 2f
    val row1Y  = spT + spTitleH
    for (i in 0 until 12) {
        val col = i % cols; val row = i / cols
        val sx = gridX0 + col * (side + gut)
        val sy = row1Y + row * (side + gut)
        stickerRects[i].set(sx, sy, sx + side, sy + side)
    }
    val boxTop = stickerRects[11].bottom + spPad * 2f
    val inL = spL + spPad
    val inR = spL + spW - spPad
    if (statsBeside) {
        val mid = (inL + inR) / 2f
        donutBoxRect.set(inL, boxTop, mid - spPad / 2f, boxTop + spBoxH)
        statsRect.set(mid + spPad / 2f, boxTop, inR, boxTop + spBoxH)
    } else {
        donutBoxRect.set(inL, boxTop, inR, boxTop + spBoxH)
        statsRect.set(inL, boxTop + spBoxH, inR, boxTop + spBoxH + spStatsH)
    }
    // The tabs share the title row (56dp): each 48dp tall, a 4dp margin above and below
    placePanelTabs()
    val closeRowY = stickerPanelRect.bottom - spCloseH - spPad
    stickersCloseRect = RectF(spL + spPad, closeRowY, spL + spW - spPad, stickerPanelRect.bottom - spPad)
}

/**
 * Keeps the system back swipe off the donuts near the screen's edges, so a chain can start there. The bare strip
 * between the board and the edge stays the system's: a second swipe from there always leaves ([StrayBack] drops the
 * first). The system honours at most 200 dp a side, so the rects follow the finger ([aroundY]); before the first touch
 * they sit mid-board.
 */
internal fun GameView.excludeBackSwipe(boardPx: Float, aroundY: Float = boardTop + boardPx / 2f) {
    edgeY = aroundY
    val tall  = min(boardPx, 200f * resources.displayMetrics.density)
    // Without the max, float rounding could put the upper bound under the lower one
    val top   = (aroundY - tall / 2f).coerceIn(boardTop, max(boardTop, boardTop + boardPx - tall)).roundToInt()
    val bottom = top + tall.roundToInt()
    // Only where a chain can start or end near the edge; beside a column or in the middle of a wide screen it can't
    val near = TOUCH_DP * uiScale.density
    val boardRight = boardLeft + boardPx
    val edges = ArrayList<Rect>(2)
    if (boardLeft < near) edges += Rect(boardLeft.roundToInt(), top, near.roundToInt(), bottom)
    if (surfaceW - boardRight < near)
        edges += Rect((surfaceW - near).roundToInt(), top, boardRight.roundToInt(), bottom)
    ViewCompat.setSystemGestureExclusionRects(this, edges)
}

/** The finger is at [y]: move the back-swipe strips along once it has gone a little way. */
internal fun GameView.followEdge(y: Float) {
    if (abs(y - edgeY) >= 24f * u) excludeBackSwipe(cellSize * board.rows, y)
}
