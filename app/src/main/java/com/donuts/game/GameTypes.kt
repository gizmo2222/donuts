package com.donuts.game

import android.graphics.RectF

// Small value types used by GameView and its extension files.

internal enum class AnimPhase { IDLE, POPPING, DROPPING }

/** The settings panel's pages, in [GameView.settingsPageRects] order. */
internal const val SETTINGS_KID   = 0
internal const val SETTINGS_GATE  = 1
internal const val SETTINGS_GROWN = 2

internal data class AnimCell(
    val row: Int, val col: Int, val type: DonutType,
    val fromRow: Int = row, val isGolden: Boolean = false,
    val delayMs: Long = 0L,           // pop starts this long after animStartMs (power-ups)
    val isBubble: Boolean = false     // wrapped in a bubble (BubbleRules)
)

/** A power-up in flight: which cells have already popped and when the whole show ends. */
internal class PowerUpFx(
    val kind: PowerUp, val originRow: Int, val originCol: Int,
    val color: Int, val totalMs: Long
) { val popped = mutableSetOf<Pair<Int, Int>>() }

internal data class DigitFlip(val from: Char, val to: Char, val startMs: Long)

internal class Particle(
    var x: Float, var y: Float,
    var vx: Float, var vy: Float,
    val color: Int, val radius: Float,
    val rotSpeed: Float, val ring: Boolean = false, var rot: Float = 0f,
    val fall: Float = 0f     // RAIN confetti: the most it falls per frame, so it flutters; 0 is free fall
)

internal data class FloatLabel(
    val text: String, val cx: Float, val cy: Float,
    val color: Int, val startMs: Long
)

/** The donut-box strip under the counter: where it sits and its pop timers. */
internal class BoxStrip {
    val rect = RectF()
    var shownLifetime = -1      // lifetime donuts as the player sees them; -1 until the first frame
    var slotPopMs = -1L
    var boxPopMs = -1L
}

/** Values for the Show someone card's `showSomeonePending` and `showSomeoneKind` (0..11 means that sticker). */
internal const val SHOW_NONE = -2
internal const val SHOW_BOX  = -1
internal const val SHOW_REST = -3   // the grown-ups' rest reminder (WindDown)
internal const val SHOW_CARD_GUARD_MS = 400L

/**
 * One thing TalkBack can find on a canvas: a virtual node with its words, box (view pixels) and press. [press] says what
 * a press does on a node that is no button ("Double-tap to ..."); null for a button.
 */
internal class AccessNode(
    val id: Int,
    val label: String,
    val bounds: RectF,
    val clickable: Boolean,
    val selected: Boolean = false,
    val act: (() -> Unit)? = null,
    val heading: Boolean = false,
    val press: String? = null,
)
