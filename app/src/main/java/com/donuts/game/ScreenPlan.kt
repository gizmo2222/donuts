package com.donuts.game

import kotlin.math.min

/**
 * Where the board and the chrome round it go, in pixels, for a safe area [safeW] x [safeH] whose top left corner is
 * ([safeL], [safeT]). [u] is the design unit (see UiScale). No Android types, so every size can be checked on the JVM.
 *
 * There are two shapes:
 * - stacked, the usual one: buttons, board, counter and donut box, top to bottom;
 * - [beside], for a wide screen: the same things in a column to the left of the board. Stacked, they would take more
 *   than half the height of a phone on its side and leave donuts too small for a finger.
 */
internal class ScreenPlan(safeL: Float, safeT: Float, safeW: Float, safeH: Float, u: Float) {
    /** True when the chrome is in a column beside the board. */
    val beside: Boolean

    val boardPx: Float
    val boardLeft: Float
    val boardTop: Float

    /** The edges the buttons, counter and box line up with: the board's own, or the column's. */
    val chromeLeft: Float
    val chromeRight: Float

    val buttonPx = BUTTON * u
    val buttonTop: Float

    val counterTop: Float
    val counterBottom: Float

    /** The picture prompt's own place in the column. No height when stacked, where the prompt shares the counter's row. */
    val chipTop: Float
    val chipBottom: Float

    val boxTop: Float
    val boxBottom: Float

    init {
        val roomW = safeW - MARGIN * 2f * u
        val roomH = safeH - MARGIN * 2f * u

        // Short of height, the counter and the box give way first; only then does the board lose any
        val chrome  = (BUTTON + GAP + COUNTER + BOX) * u
        val give    = (roomW - (roomH - chrome)).coerceIn(0f, GIVE * u)
        val stacked = LayoutMath.boardSide(roomW, roomH - chrome + give)
        val side    = LayoutMath.boardSide(roomW - (COLUMN_MIN + COLUMN_GAP) * u, roomH)
        beside = side > stacked * WORTH_IT

        if (beside) {
            boardPx = side
            val columnW = min(COLUMN_MAX * u, roomW - side - COLUMN_GAP * u)
            chromeLeft  = safeL + (safeW - (columnW + COLUMN_GAP * u + side)) / 2f
            chromeRight = chromeLeft + columnW
            boardLeft   = chromeRight + COLUMN_GAP * u
            boardTop    = safeT + (safeH - side) / 2f
            buttonTop   = boardTop

            // Under the buttons the chip, the counter and the box share what is left, each between its least and its most
            val room    = side - (BUTTON + GAP * 3f) * u
            val least   = (CHIP_MIN + COUNTER_MIN + BOX_MIN) * u
            val most    = (CHIP_MAX + COUNTER_MAX + BOX_MAX) * u
            val t       = ((room - least) / (most - least)).coerceIn(0f, 1f)
            val chipH   = if (room >= least) (CHIP_MIN + (CHIP_MAX - CHIP_MIN) * t) * u else 0f
            val squeeze = if (chipH > 0f) 1f else (room / ((COUNTER_MIN + BOX_MIN) * u)).coerceIn(0f, 1f)
            val counterH = (COUNTER_MIN + (COUNTER_MAX - COUNTER_MIN) * t) * u * squeeze
            val boxH     = (BOX_MIN + (BOX_MAX - BOX_MIN) * t) * u * squeeze

            boxBottom = boardTop + side
            boxTop    = boxBottom - boxH
            // The box stands at the foot of the board; the chip and the counter float midway between it and the buttons
            val from = buttonTop + buttonPx + GAP * u
            val pair = chipH + (if (chipH > 0f) GAP * u else 0f) + counterH
            chipTop       = from + (boxTop - GAP * u - from - pair) / 2f
            chipBottom    = chipTop + chipH
            counterTop    = chipTop + pair - counterH
            counterBottom = counterTop + counterH
        } else {
            boardPx     = stacked
            boardLeft   = safeL + (safeW - stacked) / 2f
            chromeLeft  = boardLeft
            chromeRight = boardLeft + stacked

            // Spare height (tall phones) goes to the chrome: bigger counter, taller box, a wider gap under the buttons
            val leastCounter = COUNTER * u - give / 2f
            val leastBox     = BOX * u - give / 2f
            val spare    = roomH - ((BUTTON + GAP) * u + stacked + leastCounter + leastBox)
            val counterH = leastCounter + LayoutMath.spareShare(spare, 0.25f, 32f * u)
            val boxH     = leastBox + LayoutMath.spareShare(spare, 0.25f, 28f * u)
            val gap      = GAP * u + LayoutMath.spareShare(spare, 0.15f, 16f * u)

            // The whole block (buttons, board, counter, box) is centred in the safe area
            buttonTop     = safeT + (safeH - (buttonPx + gap + stacked + counterH + boxH)) / 2f
            boardTop      = buttonTop + buttonPx + gap
            counterTop    = boardTop + stacked + UNDER_BOARD * u
            counterBottom = boardTop + stacked + counterH
            chipTop       = counterTop
            chipBottom    = counterTop
            boxTop        = counterBottom
            boxBottom     = boxTop + boxH
        }
    }

    companion object {
        // Design-dp, all of them
        const val MARGIN = 12f
        const val BUTTON = 56f
        const val GAP = 10f
        const val COUNTER = 88f
        const val BOX = 64f
        /** What the counter and the box give up between them, half each, before the board shrinks. */
        const val GIVE = 32f
        /** Clear air between the board's foot and the counter. */
        const val UNDER_BOARD = 6f

        const val COLUMN_MIN = 200f
        const val COLUMN_MAX = 280f
        const val COLUMN_GAP = 20f
        const val CHIP_MIN = 40f
        const val CHIP_MAX = 84f
        const val COUNTER_MIN = 72f
        const val COUNTER_MAX = 120f
        const val BOX_MIN = 48f
        const val BOX_MAX = 92f
        /** The column has to make the board at least this much bigger; a small gain is not worth a second shape. */
        const val WORTH_IT = 1.2f
    }
}
