package com.donuts.game

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import kotlin.math.max
import kotlin.math.min

/** Tiles narrower than this (dp) have no room for "Captain Glaze" at 12 dp on one line. */
private const val TWO_LINE_TILE = 82f

/** On a tile narrower than this (dp) two lines of text leave the picture under 0.6 of its size: no name there. */
private const val NAMELESS_TILE = 46f

/** The size of a sticker's picture, as a share of its tile. */
private const val STICKER_ART = 0.58f

/** Radius of a small sticker's tick, as a share of its tile: a larger one covers the end of a chain picture. */
private const val TILE_TICK = 0.075f

/** From the tick's middle to the tile's top and right edges, and the dark rim around it; both in ticks. */
internal const val TICK_IN  = 1.5625f
internal const val TICK_RIM = 0.1875f

/**
 * Where the picture and the name go on a sticker, friend or topping tile. [side] is in px, [dp] the pixels in
 * one dp. A name is 0.15 of its tile but never under [LABEL_MIN_DP]; on a tile too narrow for that a name may
 * take two lines, and every picture shrinks a little and moves up to make room. The very smallest tiles show
 * the picture alone, larger and in the middle; TalkBack still says the name.
 */
internal class TileLook(private val side: Float, dp: Float) {
    val textSize = max(side * 0.15f, LABEL_MIN_DP * dp)
    val named = side >= NAMELESS_TILE * dp
    val twoLines = named && side < TWO_LINE_TILE * dp
    /** Height of the space above two lines of text. */
    private val artRoom = side * 0.95f - textSize * 2.22f
    /** The share of its usual size that the picture keeps. A usual picture is 0.6 of the tile high. */
    val artScale = if (!named) 1.25f else if (twoLines) min(1f, artRoom / (side * 0.6f)) else 1f
    /** How far above its usual place the picture sits, px; below it (negative) when there is no name. */
    val artUp = if (!named) -side * 0.07f else if (twoLines) max(0f, side * 0.38f - artRoom / 2f) else 0f

    /** The size a sticker's picture is drawn at, px. A [wide] one reaches across its tile already and never grows. */
    fun stickerArt(wide: Boolean) = side * STICKER_ART * (if (wide) min(1f, artScale) else artScale)

    /** Radius of the tick on an earned sticker, px: 8 design dp of [u] px, less on a small tile. */
    fun tick(u: Float) = min(8f * u, side * TILE_TICK)
}

/** The name at the foot of a tile: white with a dark cartoon outline, so it reads on the pale tiles too. */
internal fun GameView.drawTileName(canvas: Canvas, name: String, rect: RectF, look: TileLook) {
    if (!look.named) return
    val side = rect.width()
    if (look.twoLines) drawLabelLines(canvas, name, rect.centerX(), rect.bottom - look.textSize * 1.22f, look.textSize,
        side - 6f * u, Color.WHITE, outlined = true)
    else drawLabel(canvas, name, rect.centerX(), rect.bottom - side * 0.09f, look.textSize, side - 14f * u, Color.WHITE, outlined = true)
}
