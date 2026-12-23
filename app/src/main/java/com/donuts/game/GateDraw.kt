package com.donuts.game

import android.graphics.*
import kotlin.math.*

// The grown-ups corner of the settings panel: the locked Grown-ups button on Steven's page,
// the parent gate (a times-table question in words and a keypad), the promise to parents and
// the play tally (how Steven really plays, kept on the phone).
// Part of GameView: these are extension functions on it.

/** How long a settings page takes to pop in after a turn. */
internal const val PAGE_POP_MS = 180L
/** How long the answer box shakes after a wrong answer; its red edge and cross stay until the next digit. */
internal const val GATE_WRONG_MS = 420L
/** The edge and cross of a wrong answer: over 5:1 on the panel's cream. */
internal val GATE_WRONG_RED = Color.rgb(176, 30, 30)

/** Steven's page: a wide button with a padlock that leads to the gate. */
internal fun GameView.drawGrownUpsButton(canvas: Canvas, now: Long) {
    val k = u * settingsSc
    val rect = settingsGrownRect
    val press = pressScaleFor(rect, now)
    drawPrettyButton(canvas, rect, Color.rgb(90, 120, 200), "", 18f * k, press)
    canvas.save(); canvas.scale(press, press, rect.centerX(), rect.centerY())
    val label = "Grown-ups"
    textPaint.textSize = 18f * k
    val tw = textPaint.measureText(label)
    val ir = 14f * k
    val total = ir * 2f + 10f * k + tw
    val left = rect.centerX() - total / 2f
    drawLockIcon(canvas, left + ir, rect.centerY(), ir)
    drawLabel(canvas, label, left + ir * 2f + 10f * k + tw / 2f, rect.centerY() + 18f * k * 0.36f,
        18f * k, rect.width() - ir * 2f - 30f * k, Color.WHITE, outlined = true)
    canvas.restore()
}

/** The gate: the question in words, the box the digits go in, and the keypad. */
internal fun GameView.drawGatePage(canvas: Canvas, now: Long) {
    val k = u * settingsSc
    val pl = panelRect.left; val pw = panelRect.width()
    val s = settingsSizes
    drawLabel(canvas, parentGate.question, pl + pw / 2f, gateAnswerRect.top - s.question * 0.375f * k, 21f * s.font * k,
        pw - 32f * k, theme.textPrimary, outlined = false)

    // The answer box: two slots. A wrong answer shakes it (not under reduced motion), and a red edge and a cross
    // stay until the next digit, so nobody has to catch a flash to know.
    val wrong = gateWrongMs >= 0 && parentGate.entry.isEmpty()
    val wrongT = if (gateWrongMs < 0) 1f else ((now - gateWrongMs) / GATE_WRONG_MS.toFloat()).coerceIn(0f, 1f)
    val shake = if (wrongT < 1f && !reducedMotion) sin(wrongT * PI.toFloat() * 6f) * (1f - wrongT) * 10f * k else 0f
    val a = gateAnswerRect
    canvas.save(); canvas.translate(shake, 0f)
    val edge = (if (wrong) 5f else 3f) * k
    fillPaint.color = if (wrong) GATE_WRONG_RED else ink(210)
    canvas.drawRoundRect(scratchRectF.apply { set(a.left - edge, a.top - edge, a.right + edge, a.bottom + edge) }, 14f * k, 14f * k, fillPaint)
    fillPaint.color = if (wrong) Color.rgb(255, 225, 218) else Color.WHITE
    canvas.drawRoundRect(a, 12f * k, 12f * k, fillPaint)
    val slotW = a.width() / 2f
    for (i in 0..1) {
        val cx = a.left + slotW * (i + 0.5f)
        val ch = parentGate.entry.getOrNull(i)
        if (ch != null) drawLabel(canvas, ch.toString(), cx, a.centerY() + 30f * k * 0.36f, 30f * k, slotW, theme.textPrimary, outlined = false)
        else {
            strokePaint.color = theme.textPrimary; strokePaint.alpha = 140; strokePaint.strokeWidth = 3f * k
            canvas.drawLine(cx - 14f * k, a.bottom - 14f * k, cx + 14f * k, a.bottom - 14f * k, strokePaint)
            strokePaint.alpha = 255
        }
    }
    if (wrong) drawWrongMark(canvas, a.right + 36f * k, a.centerY(), 16f * k)
    canvas.restore()

    for (d in 0..9) drawSettingsBtn(canvas, now, gateKeyRects[d], d.toString(), selected = false, textSp = 28f)
}

/** A white cross on a red disc: the answer beside it was wrong. */
private fun GameView.drawWrongMark(canvas: Canvas, cx: Float, cy: Float, r: Float) {
    fillPaint.color = ink()
    canvas.drawCircle(cx, cy, r * 1.16f, fillPaint)
    fillPaint.color = GATE_WRONG_RED
    canvas.drawCircle(cx, cy, r, fillPaint)
    val d = r * 0.42f
    strokePaint.color = Color.WHITE
    strokePaint.strokeWidth = r * 0.3f
    canvas.drawLine(cx - d, cy - d, cx + d, cy + d, strokePaint)
    canvas.drawLine(cx + d, cy - d, cx - d, cy + d, strokePaint)
}

/** The grown-ups page's promise: what this game never does. Small, calm, two lines. */
internal fun GameView.drawPromise(canvas: Canvas) {
    val k = u * settingsSc
    val cx = panelRect.centerX(); val w = panelRect.width() - 32f * k
    val s = settingsSizes
    val y0 = settingsResetRect.bottom + s.promiseTop * k
    val col = Color.argb(215, 60, 30, 0)
    drawLabel(canvas, "No ads. No purchases. No timers.", cx, y0, 14f * s.font * k, w, col, outlined = false)
    drawLabel(canvas, "Nothing leaves this phone.", cx, y0 + s.promiseStep * k, 14f * s.font * k, w, col, outlined = false)
}

/** The Grown-ups page: the play tally ([PlayTally.lines]) on a soft card, heading first. */
internal fun GameView.drawTally(canvas: Canvas) {
    val k = u * settingsSc
    val r = settingsTallyRect
    fillPaint.color = Color.argb(40, 120, 60, 0)
    canvas.drawRoundRect(r, 14f * k, 14f * k, fillPaint)
    val lines = tallyLines
    val s = settingsSizes
    val w = r.width() - 20f * k
    val col = Color.argb(215, 60, 30, 0)
    for (i in lines.indices) {
        val size = (if (i == 0) 14f else 13f) * s.font * k
        drawLabel(canvas, lines[i], r.centerX(), r.top + (s.tallyTop + i * s.tallyStep) * k, size, w, col, outlined = false)
    }
}
