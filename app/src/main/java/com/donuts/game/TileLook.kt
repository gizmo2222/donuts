package com.donuts.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/** Tiles narrower than this (dp) have no room for "Captain Glaze" at 12 dp on one line. */
private const val TWO_LINE_TILE = 82f

/**
 * Where the picture and the name go on a sticker, friend or topping tile. [side] is in px, [dp] the pixels in
 * one dp. A name is 0.15 of its tile but never under [LABEL_MIN_DP]; on a tile too narrow for that a name may
 * take two lines, and every picture shrinks a little and moves up to make room.
 */
internal class TileLook(side: Float, dp: Float) {
    val textSize = max(side * 0.15f, LABEL_MIN_DP * dp)
    val twoLines = side < TWO_LINE_TILE * dp
    /** Height of the space above two lines of text. */
    private val artRoom = side * 0.95f - textSize * 2.22f
    /** The share of its usual size that the picture keeps. A usual picture is 0.6 of the tile high. */
    val artScale = if (twoLines) min(1f, artRoom / (side * 0.6f)) else 1f
    /** How far above its usual place the picture sits, px. */
    val artUp = if (twoLines) max(0f, side * 0.38f - artRoom / 2f) else 0f
}

internal fun GameView.tileLook(rect: RectF) = TileLook(rect.width(), uiScale.density)

/** The name at the foot of a tile: white with a dark cartoon outline, so it reads on the pale tiles too. */
internal fun GameView.drawTileName(canvas: Canvas, name: String, rect: RectF, look: TileLook) {
    val side = rect.width()
    if (look.twoLines) drawLabelLines(canvas, name, rect.centerX(), rect.bottom - look.textSize * 1.22f, look.textSize,
        side - 6f * u, Color.WHITE, outlined = true)
    else drawLabel(canvas, name, rect.centerX(), rect.bottom - side * 0.09f, look.textSize, side - 14f * u, Color.WHITE, outlined = true)
}
