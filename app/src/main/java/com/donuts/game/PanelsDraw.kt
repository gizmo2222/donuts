package com.donuts.game

import android.graphics.*
import kotlin.math.*

// The stickers panel (with the donut box) and the settings panel.
// Part of GameView: these are extension functions on it, split out of GameView.kt.

// -----------------------------------------------------------------------
// Stickers panel
// -----------------------------------------------------------------------
/** What the sticker rules need, read from prefs and the current board. */
internal fun GameView.stickerStats() = StickerStats(
    lifetime     = lifetimeDonuts(),
    highScore6x6 = if (board.cols == 6) maxOf(prefs.highScore6x6, board.totalCleared) else prefs.highScore6x6,
    highScore8x8 = if (board.cols != 6) maxOf(prefs.highScore8x8, board.totalCleared) else prefs.highScore8x8,
    bestChain    = prefs.bestChainLength,
    goldenPopped = prefs.goldenPopped,
    sessions     = prefs.sessionCount
)

/** Dims the whole screen behind an open panel; [eased] is how far the panel is open. */
internal fun GameView.dimScreen(canvas: Canvas, eased: Float) {
    dimPaint.alpha = (eased * 160).toInt()
    canvas.drawRect(0f, 0f, surfaceW.toFloat(), surfaceH.toFloat(), dimPaint)
}

/**
 * Both panels' shell: a dark cartoon outline, a white ring and the cream fill, sized by [k].
 * [sheen] adds the soft white wash over the top third (the stickers panel).
 */
internal fun GameView.drawPanelShell(canvas: Canvas, rect: RectF, k: Float, sheen: Boolean) {
    val pr = 22f * k; val bd = 6f * k; val ring = 3f * k
    fillPaint.color = ink(230)
    canvas.drawRoundRect(scratchRectF.apply { set(rect.left - bd, rect.top - bd, rect.right + bd, rect.bottom + bd) },
        pr + bd, pr + bd, fillPaint)
    strokePaint.color = Color.WHITE; strokePaint.strokeWidth = ring
    canvas.drawRoundRect(scratchRectF.apply { set(rect.left - ring, rect.top - ring, rect.right + ring, rect.bottom + ring) },
        pr + ring, pr + ring, strokePaint)
    fillPaint.color = theme.panelBg; fillPaint.alpha = 255
    canvas.drawRoundRect(rect, pr, pr, fillPaint)
    if (!sheen) return
    canvas.save()
    canvas.clipRect(rect.left, rect.top, rect.right, rect.top + rect.height() * 0.35f)
    fillPaint.color = Color.argb(28, 255, 255, 255)
    canvas.drawRoundRect(rect, pr, pr, fillPaint)
    canvas.restore()
}

internal fun GameView.drawStickersPanel(canvas: Canvas, now: Long) {
    val eased  = easeOutQuint(stickersAnim)
    val slideY = stickersSlideY()

    dimScreen(canvas, eased)

    if (reducedMotion && eased < 1f) canvas.saveLayerAlpha(null, (eased * 255f).toInt()) else canvas.save()   // calm: it fades in where it stands
    canvas.translate(0f, slideY)

    drawPanelShell(canvas, stickerPanelRect, u, sheen = true)

    // ---- Title ----
    val titleX = stickerPanelRect.centerX()
    val titleY = stickerPanelRect.top + 36f * u
    placePanelTabs()
    val onFriends = panelPageNow() == 1
    val onToppings = panelPageNow() == 2
    if (panelTabPages().size > 1) drawPanelTabs(canvas, now)
    else drawOutlinedText(canvas, "My Stickers", titleX, titleY - 28f * u * 0.36f, 28f * u, Color.WHITE)

    val earnedMask  = StickerRules.earnedMask(stickerStats())
    val earnedCount = Integer.bitCount(earnedMask)

    // ---- Sticker tiles ----
    val spinMs = 3200L   // shimmer ring rotation period
    if (onFriends) drawFriendsPage(canvas, now)
    if (onToppings) drawToppingsPage(canvas, now)
    for (i in 0 until (if (onFriends || onToppings) 0 else 12)) {
        val rect    = stickerRects[i]
        val earned = earnedMask and (1 shl i) != 0
        val color   = STICKER_COLORS[i]
        val r       = 10f * u
        val cx      = rect.centerX()
        val cy      = rect.centerY()

        if (earned) {
            // Outer glow ring — pulsing
            val pulseT  = ((stillness.idle(now) % 1600L).toFloat() / 1600f)
            val pulse   = if (pulseT < 0.5f) pulseT * 2f else (1f - pulseT) * 2f
            val glowA   = (80 + (pulse * 100).toInt()).coerceIn(0, 255)
            val glowR   = Color.red(color); val glowG = Color.green(color); val glowB = Color.blue(color)
            strokePaint.color       = Color.argb(glowA, glowR, glowG, glowB)
            strokePaint.strokeWidth = 4f * u; strokePaint.alpha = glowA
            val g = 4f * u
            canvas.drawRoundRect(
                scratchRectF.apply { set(rect.left - g, rect.top - g, rect.right + g, rect.bottom + g) },
                r + g, r + g, strokePaint)
            // Gold border
            fillPaint.color = ink(220)
            canvas.drawRoundRect(scratchRectF.apply { set(rect.left-g, rect.top-g, rect.right+g, rect.bottom+g) }, r+g, r+g, fillPaint)
            val g2 = 2.5f * u
            strokePaint.color = Color.rgb(255, 215, 50); strokePaint.strokeWidth = 2.5f * u; strokePaint.alpha = 255
            canvas.drawRoundRect(scratchRectF.apply { set(rect.left-g2, rect.top-g2, rect.right+g2, rect.bottom+g2) }, r+g2, r+g2, strokePaint)
        } else {
            // Plain dark border
            fillPaint.color = ink(140)
            val g2 = 2.5f * u
            canvas.drawRoundRect(scratchRectF.apply { set(rect.left-g2, rect.top-g2, rect.right+g2, rect.bottom+g2) }, r+g2, r+g2, fillPaint)
        }

        // Tile body — a sticker not earned yet is a wrapped present in bright paper, a surprise, not a to-do
        fillPaint.color = if (earned) color else GIFT_WRAP[i % GIFT_WRAP.size]
        fillPaint.alpha = 255
        canvas.drawRoundRect(rect, r, r, fillPaint)

        // Top-half highlight
        canvas.save()
        canvas.clipRect(rect.left, rect.top, rect.right, cy)
        fillPaint.color = Color.argb(if (earned) 70 else 40, 255, 255, 255)
        canvas.drawRoundRect(rect, r, r, fillPaint)
        canvas.restore()

        if (earned) {
            // Rotating shimmer streak across the tile
            val angle = ((stillness.idle(now) % spinMs).toFloat() / spinMs) * 360f
            canvas.save()
            canvas.clipRect(rect)
            canvas.rotate(angle, cx, cy)
            fillPaint.color = Color.argb(55, 255, 255, 255)
            canvas.drawRect(cx - rect.width() * 0.08f, cy - rect.height() * 0.7f,
                            cx + rect.width() * 0.08f, cy + rect.height() * 0.7f, fillPaint)
            canvas.restore()
        }

        fillPaint.alpha = 255; strokePaint.alpha = 255

        if (earned) {
            val look = tileLook
            // Art in the same outline style as the pieces
            drawStickerArt(canvas, i, cx, cy - rect.height() * 0.07f - look.artUp, rect.height() * 0.58f * look.artScale)
            // Name — bottom
            // White with a dark cartoon outline, so it reads on the pale tiles (yellow, mint) too
            drawTileName(canvas, STICKER_NAMES[i], rect, look)
            // Earned checkmark badge — inside the tile's top right corner
            val br2 = min(8f * u, rect.width() * 0.11f); val inset = 3f * u + 1.5f * u
            val bx = rect.right - br2 - inset; val by = rect.top + br2 + inset
            drawCheckBadge(canvas, bx, by, br2, rim = 1.5f * u, rimAlpha = 220,
                green = Color.rgb(80, 210, 80), textScale = 1.4f)
        } else {
            drawStickerGift(canvas, i, rect, now)
        }
    }

    drawDonutBox(canvas, donutBoxRect, now)

    // ---- Stats line ----
    val lifetime = lifetimeDonuts()
    if (statsBeside) {
        val parts = StickerRules.statsParts(lifetime, earnedCount)
        val lineH = statsSize * 1.25f
        var y = statsRect.centerY() - lineH * (parts.size - 1) / 2f + statsSize * 0.35f
        for (part in parts) {
            drawLabel(canvas, part, statsRect.centerX(), y, statsSize, statsRect.width(), theme.textPrimary, outlined = false)
            y += lineH
        }
    } else {
        drawLabel(canvas, StickerRules.statsLine(lifetime, earnedCount),
            stickerPanelRect.centerX(), statsRect.bottom - statsSize * 4f / 9f, statsSize, statsRect.width(), theme.textPrimary, outlined = false)
    }

    drawPrettyButton(canvas, stickersCloseRect, Color.rgb(60, 175, 80), "Done  \u2713", 18f * u, pressScaleFor(stickersCloseRect, now))

    canvas.restore()
}

/**
 * A bakery box with twelve slots that fill with donuts as Steven pops them, plus a small stack of
 * closed boxes for the ones already filled. Pictures, not words. Shared by the stickers panel and
 * the board strip; only the strip passes [strip], which supplies the live lifetime and the pop timers.
 */
internal fun GameView.drawDonutBox(canvas: Canvas, rect: RectF, now: Long, strip: BoxStrip? = null) {
    val life   = if (strip != null) strip.shownLifetime.coerceAtLeast(0) else lifetimeDonuts()
    val boxes  = StickerRules.boxesFilled(life)
    val filled = StickerRules.slotsFilled(life)

    // Bounce when a box fills: squash and stretch about the centre, damped
    val boxT = if (strip != null && strip.boxPopMs >= 0) ((now - strip.boxPopMs) / 520f) else 1f
    if (boxT >= 1f && strip != null) strip.boxPopMs = -1L
    val wob = if (boxT < 1f) sin(boxT * PI.toFloat() * 3f) * (1f - boxT) * 0.28f else 0f
    canvas.save()
    canvas.scale(1f + wob, 1f - wob, rect.centerX(), rect.bottom)

    // Stack of closed boxes on the right, only once one is full (up to three drawn)
    val stackN  = min(boxes, 3)
    val iconS   = rect.height() * 0.78f
    val off     = iconS * 0.14f
    val iconW   = if (stackN > 0) iconS + off * (stackN - 1) else 0f
    val iconGap = if (stackN > 0) 12f * u else 0f

    // Box: two rows of six slots, sized to the row height (and shrunk if the width is tight)
    val slotMax = (rect.width() - iconW - iconGap) / (6f + 0.14f * 7f)
    val slot = min(rect.height() * 0.42f, slotMax)
    val gap  = slot * 0.14f
    val boxW = slot * 6f + gap * 7f
    val boxH = slot * 2f + gap * 3f
    val bx = rect.centerX() - (boxW + iconGap + iconW) / 2f
    val by = rect.centerY() - boxH / 2f
    val bd = 3f * u

    fillPaint.color = ink(230)
    canvas.drawRoundRect(scratchRectF.apply { set(bx - bd, by - bd, bx + boxW + bd, by + boxH + bd) }, 12f * u, 12f * u, fillPaint)
    fillPaint.color = Color.rgb(255, 205, 220); fillPaint.alpha = 255     // strawberry-pink bakery box
    canvas.drawRoundRect(scratchRectF.apply { set(bx, by, bx + boxW, by + boxH) }, 10f * u, 10f * u, fillPaint)

    val slotT = if (strip != null && strip.slotPopMs >= 0) ((now - strip.slotPopMs) / 350f) else 1f
    if (slotT >= 1f && strip != null) strip.slotPopMs = -1L
    val types = DonutType.values()
    for (i in 0 until StickerRules.BOX_SLOTS) {
        val col = i % 6; val row = i / 6
        val cx = bx + gap + slot / 2f + col * (slot + gap)
        val cy = by + gap + slot / 2f + row * (slot + gap)
        if (i < filled) {
            // The newest donut pops in: 0 -> 1.25 -> 1
            val k = if (i == filled - 1 && slotT < 1f) popScale(slotT) else 1f
            if (k > 0.01f) drawPiece(canvas, cx, cy, slot * 0.46f * k, types[i % types.size], false)
        } else {
            // Empty paper cup waiting for a donut
            fillPaint.color = Color.argb(70, 120, 40, 60)
            canvas.drawCircle(cx, cy, slot * 0.40f, fillPaint)
        }
    }
    fillPaint.alpha = 255

    // Closed boxes, back to front; the front one carries the number
    if (stackN > 0) {
        val ix = bx + boxW + iconGap
        val pop = if (boxT < 1f) 1f + 0.3f * (1f - boxT) else 1f
        for (n in 0 until stackN) {
            val back = stackN - 1 - n
            val x0 = ix + off * (stackN - 1 - back)
            val y0 = rect.centerY() - iconS / 2f - off * back * 0.6f
            drawClosedBox(canvas, x0, y0, iconS, pop, if (back == 0) boxes else 0)
        }
    }
    canvas.restore()
}

/** Overshoot pop: 0 at t=0, 1.25 around t=0.6, settling at 1. */
internal fun GameView.popScale(t: Float): Float =
    if (t < 0.6f) 1.25f * easeOutBack(t / 0.6f).coerceAtMost(1.1f) / 1.1f
    else 1.25f - 0.25f * ((t - 0.6f) / 0.4f)

/** A closed pink bakery box with a darker lid line and a yellow ribbon; [number] > 0 is printed on it. */
internal fun GameView.drawClosedBox(canvas: Canvas, x: Float, y: Float, s: Float, pop: Float, number: Int) {
    canvas.save()
    canvas.scale(pop, pop, x + s / 2f, y + s)
    val r = 8f * u
    fillPaint.color = ink(240)
    canvas.drawRoundRect(scratchRectF.apply { set(x - 3f * u, y - 3f * u, x + s + 3f * u, y + s + 3f * u) }, r + 3f * u, r + 3f * u, fillPaint)
    fillPaint.color = Color.rgb(255, 205, 220)
    canvas.drawRoundRect(scratchRectF.apply { set(x, y, x + s, y + s) }, r, r, fillPaint)
    fillPaint.color = Color.rgb(230, 120, 160)                       // darker lid band
    canvas.drawRoundRect(scratchRectF.apply { set(x, y, x + s, y + s * 0.30f) }, r, r, fillPaint)
    fillPaint.color = Color.rgb(255, 215, 50)                        // ribbon
    canvas.drawRect(x + s * 0.42f, y, x + s * 0.58f, y + s, fillPaint)
    strokePaint.color = ink(); strokePaint.strokeWidth = 2.5f * u
    canvas.drawLine(x, y + s * 0.30f, x + s, y + s * 0.30f, strokePaint)
    if (number > 0) drawOutlinedText(canvas, "$number", x + s / 2f, y + s * 0.62f, s * 0.58f, Color.WHITE)
    canvas.restore()
}

// Settings overlay — slides up from bottom
// -----------------------------------------------------------------------
internal fun GameView.drawSettings(canvas: Canvas, now: Long) {
    val eased  = easeOutQuint(settingsAnim)
    val slideY = settingsSlideY()

    dimScreen(canvas, eased)

    if (reducedMotion && eased < 1f) canvas.saveLayerAlpha(null, (eased * 255f).toInt()) else canvas.save()   // calm: it fades in where it stands
    canvas.translate(0f, slideY)
    // Turning a page pops the new one in from a little smaller (not under reduced motion)
    val pageT = if (settingsPageMs < 0 || reducedMotion) 1f else ((now - settingsPageMs) / PAGE_POP_MS.toFloat()).coerceIn(0f, 1f)
    if (pageT < 1f) { val s = 0.92f + 0.08f * easeOutBack(pageT); canvas.scale(s, s, panelRect.centerX(), panelRect.centerY()) }

    val k  = u * settingsSc      // everything inside the panel scales with the fit factor
    drawPanelShell(canvas, panelRect, k, sheen = false)

    val pl = panelRect.left; val pw = panelRect.width(); val pt = panelRect.top

    // Title
    val title = settingsTitle(settingsPage)
    val sizes = settingsSizes
    drawOutlinedText(canvas, title, pl + pw / 2f, pt + sizes.title * 0.443f * k, min(30f, sizes.title * 0.5f) * k, Color.WHITE)

    when (settingsPage) {
        SETTINGS_KID -> {
            // Each row: a picture showing the current choice, its word under it, then the choices
            drawSettingsIcon(canvas, settingsIconRects[ICON_SOUND], ICON_SOUND, prefs.soundEnabled, "Sound")
            drawSettingsBtn(canvas, now, soundRects[0], onOffLabels[0], prefs.soundEnabled)
            drawSettingsBtn(canvas, now, soundRects[1], onOffLabels[1], !prefs.soundEnabled)

            // Voice cheers (B5): with no offline voice on the phone the row says so instead of offering choices
            val noVoice = VoiceLines.why(voiceState)
            drawSettingsIcon(canvas, settingsIconRects[ICON_VOICE], ICON_VOICE, prefs.voiceEnabled && noVoice == null, "Voice")
            if (noVoice == null) {
                drawSettingsBtn(canvas, now, voiceRects[0], onOffLabels[0], prefs.voiceEnabled)
                drawSettingsBtn(canvas, now, voiceRects[1], onOffLabels[1], !prefs.voiceEnabled)
            } else {
                val l = voiceRects[0].left; val r = voiceRects[1].right
                drawLabelLines(canvas, noVoice, (l + r) / 2f, voiceRects[0].centerY(), 17f * k, r - l, theme.textPrimary, outlined = false)
            }

            drawSettingsIcon(canvas, settingsIconRects[ICON_BUZZ], ICON_BUZZ, prefs.hapticEnabled, "Buzz")
            drawSettingsBtn(canvas, now, buzzRects[0], onOffLabels[0], prefs.hapticEnabled)
            drawSettingsBtn(canvas, now, buzzRects[1], onOffLabels[1], !prefs.hapticEnabled)

            val hintsOn = prefs.hintDelayMs != 0L
            drawSettingsIcon(canvas, settingsIconRects[ICON_HINTS], ICON_HINTS, hintsOn, "Hints")
            drawSettingsBtn(canvas, now, hintRects[0], onOffLabels[0], hintsOn)
            drawSettingsBtn(canvas, now, hintRects[1], onOffLabels[1], !hintsOn)

            drawGrownUpsButton(canvas, now)
        }
        SETTINGS_GATE -> drawGatePage(canvas, now)
        else -> {
            drawSettingsIcon(canvas, settingsIconRects[ICON_GRID], ICON_GRID, prefs.gridSize == gridOptions[0], "Size")
            for (i in gridOptions.indices) {
                if (canPickGrid(i)) drawSettingsBtn(canvas, now, gridRects[i], gridLabels[i], gridOptions[i] == prefs.gridSize)
                else drawUnofferedBtn(canvas, now, gridRects[i], gridLabels[i])
            }

            // Bouncy or Calm: shows the look in force, so the system's "remove animations" reads as Calm
            drawSettingsIcon(canvas, settingsIconRects[ICON_MOTION], ICON_MOTION, !reducedMotion, "Motion")
            drawSettingsBtn(canvas, now, motionRects[0], motionLabels[0], !reducedMotion)
            drawSettingsBtn(canvas, now, motionRects[1], motionLabels[1], reducedMotion)

            // The rest reminder: off unless a grown-up picks a time
            val restMin = prefs.windDownMin
            drawSettingsIcon(canvas, settingsIconRects[ICON_REST], ICON_REST, restMin > 0, "Rest")
            for (j in restRects.indices) drawSettingsBtn(canvas, now, restRects[j], WindDown.LABELS[j], WindDown.OPTIONS[j] == restMin)

            // Two-tap confirm buttons so a stray tap cannot wipe the board or the stickers
            drawConfirmButton(canvas, now, settingsResetRect, newGameConfirm, "New game", "New game?", Color.rgb(200, 70, 50), restart = true)
            drawConfirmButton(canvas, now, settingsStickersRect, stickersConfirm, "Reset stickers", "Clear all?", Color.rgb(150, 70, 170), restart = false)
            drawPromise(canvas)
            drawTally(canvas)
        }
    }

    if (settingsPage == SETTINGS_GATE)
        drawPrettyButton(canvas, settingsCloseRect, Color.rgb(120, 110, 100), "\u2190  Back", 18f * k, pressScaleFor(settingsCloseRect, now))
    else
        drawPrettyButton(canvas, settingsCloseRect, Color.rgb(60, 175, 80), "Done  \u2713", 18f * k, pressScaleFor(settingsCloseRect, now))

    // Version: small and muted, not a button
    if (appVersion.isNotEmpty() && settingsPage != SETTINGS_GATE) {
        drawLabel(canvas, "v$appVersion", panelRect.centerX(), panelRect.bottom - sizes.versionUp * k, 13f * sizes.font * k,
            panelRect.width() - 32f * k, Color.argb(215, 60, 30, 0), outlined = false)
    }

    canvas.restore()
}

/**
 * A pretty button that needs two taps within the window: an icon on its left (a round arrow
 * when [restart], else a star) that pulses while armed, and a draining bar.
 */
internal fun GameView.drawConfirmButton(canvas: Canvas, now: Long, rect: RectF, confirm: TwoTapConfirm, label: String, armedLabel: String, color: Int, restart: Boolean) {
    val k = u * settingsSc
    val armed = confirm.isArmed(now)
    val press = pressScaleFor(rect, now)
    drawPrettyButton(canvas, rect, if (armed) Color.rgb(220, 130, 30) else color, "", 16f * k, press)
    canvas.save(); canvas.scale(press, press, rect.centerX(), rect.centerY())
    val ir = 13f * k
    val icx = rect.left + 10f * k + ir
    drawConfirmIcon(canvas, now, icx, rect.centerY(), ir, restart, armed)
    val textL = icx + ir + 6f * k; val textR = rect.right - 8f * k
    val words = if (armed) armedLabel else label
    var size = 16f * settingsFont * k
    var midY = rect.centerY()
    if (armed && labelCut(words, size, textR - textL) >= 0) {
        // Two lines stand clear of the draining bar at the foot
        size = min(size, (rect.height() - 12f * k) / 2f)
        if (labelCut(words, size, textR - textL) >= 0) midY = min(midY, rect.bottom - 9f * k - 1.1f * size)
    }
    drawLabelLines(canvas, words, (textL + textR) / 2f, midY, size, textR - textL, Color.WHITE, outlined = true)
    canvas.restore()
    if (armed) {
        val progress = confirm.progress(now)
        val bx = rect.left + 10f * k
        val bw = rect.width() - 20f * k
        val by = rect.bottom - 8f * k
        val bh = 3f * k
        fillPaint.color = ink(60)
        canvas.drawRoundRect(scratchRectF.apply { set(bx, by, bx + bw, by + bh) }, bh / 2, bh / 2, fillPaint)
        fillPaint.color = Color.argb(220, 255, 200, 60)
        canvas.drawRoundRect(scratchRectF.apply { set(bx, by, bx + bw * progress, by + bh) }, bh / 2, bh / 2, fillPaint)
        fillPaint.alpha = 255
    }
}

/** Small green check badge used on selected settings buttons. */
/** A green tick in a dark rim. The defaults are the settings and toppings badge; stickers pass their own. */
internal fun GameView.drawCheckBadge(canvas: Canvas, bx: Float, by: Float, br: Float, rim: Float = br * 0.2f,
                                     rimAlpha: Int = 210, green: Int = Color.rgb(80, 200, 80), textScale: Float = 1.3f) {
    fillPaint.color = ink(rimAlpha)
    canvas.drawCircle(bx, by, br + rim, fillPaint)
    fillPaint.color = green; fillPaint.alpha = 255
    canvas.drawCircle(bx, by, br, fillPaint)
    textPaint.textSize  = br * textScale; textPaint.textAlign = Paint.Align.CENTER
    textPaint.color     = Color.WHITE
    canvas.drawText("\u2713", bx, by + br * 0.42f, textPaint)
}

/** False for a board size this screen cannot offer; the size in use is always kept. */
internal fun GameView.canPickGrid(i: Int) = gridOffered[i] || gridOptions[i] == prefs.gridSize

/** The phone's larger-text setting, for the grown-ups' page only: Steven's own page is pictures and one-word labels. */
internal val GameView.settingsFont get() = if (settingsPage == SETTINGS_GROWN) settingsSizes.font else 1f

/** Under the name of a board size whose donuts would be too small to touch on this screen. */
internal const val TOO_TINY = "Too tiny here"

/** A board size this screen cannot offer: flat and pale, without a shadow, and the reason under its name. */
private fun GameView.drawUnofferedBtn(canvas: Canvas, now: Long, rect: RectF, label: String) {
    val k = u * settingsSc
    val press = pressScaleFor(rect, now)
    canvas.save(); canvas.scale(press, press, rect.centerX(), rect.centerY())
    fillPaint.color = ink(90)
    canvas.drawRoundRect(scratchRectF.apply { set(rect.left - 2f * k, rect.top - 2f * k, rect.right + 2f * k, rect.bottom + 2f * k) },
        14f * k, 14f * k, fillPaint)
    fillPaint.color = Color.rgb(232, 224, 214)
    canvas.drawRoundRect(rect, 12f * k, 12f * k, fillPaint)
    val room = rect.width() - 12f * k
    drawLabel(canvas, label, rect.centerX(), rect.centerY() - 2f * k, 15f * k, room, theme.textPrimary, outlined = false)
    drawLabel(canvas, TOO_TINY, rect.centerX(), rect.centerY() + 13f * k, 12f * k, room, theme.textPrimary, outlined = false)
    canvas.restore()
}

internal fun GameView.drawSettingsBtn(canvas: Canvas, now: Long, rect: RectF, label: String, selected: Boolean, textSp: Float = 18f) {
    val k = u * settingsSc
    val pressScale = pressScaleFor(rect, now)
    canvas.save(); canvas.scale(pressScale, pressScale, rect.centerX(), rect.centerY())
    val borderPad = if (selected) 4f * k else 3f * k
    // Drop shadow, same as the pretty buttons
    shadowPaint.color = Color.argb(90, 0, 0, 0)
    canvas.drawRoundRect(
        scratchRectF.apply { set(rect.left + 2f * k, rect.top + 4f * k, rect.right + 2f * k, rect.bottom + 4f * k) },
        14f * k, 14f * k, shadowPaint
    )
    // Dark cartoon border
    fillPaint.color = ink(210)
    canvas.drawRoundRect(
        scratchRectF.apply { set(rect.left - borderPad, rect.top - borderPad, rect.right + borderPad, rect.bottom + borderPad) },
        14f * k, 14f * k, fillPaint
    )
    // Gold ring on selected
    if (selected) {
        strokePaint.color = Color.rgb(255, 215, 50); strokePaint.strokeWidth = 2.5f * k; strokePaint.alpha = 255
        canvas.drawRoundRect(
            scratchRectF.apply { set(rect.left - borderPad + 1f * k, rect.top - borderPad + 1f * k,
                  rect.right + borderPad - 1f * k, rect.bottom + borderPad - 1f * k) },
            13f * k, 13f * k, strokePaint
        )
    }
    // Fill
    fillPaint.color = if (selected) theme.accent else theme.accentMuted; fillPaint.alpha = 255
    canvas.drawRoundRect(rect, 12f * k, 12f * k, fillPaint)
    // Top highlight
    canvas.save()
    canvas.clipRect(rect.left, rect.top, rect.right, rect.centerY())
    fillPaint.color = Color.argb(if (selected) 70 else 35, 255, 255, 255)
    canvas.drawRoundRect(rect, 12f * k, 12f * k, fillPaint)
    canvas.restore()
    // Label: outlined white on the chosen option, dark brown on the tan ones (white on tan
    // was too faint to read). Shrinks to fit so long words never spill past the button.
    val size = textSp * settingsFont * k
    drawLabel(canvas, label, rect.centerX(), rect.centerY() + size * 0.36f, size,
        rect.width() - 12f * k, if (selected) Color.WHITE else theme.textPrimary, outlined = selected)
    // Checkmark badge on selected
    if (selected) drawCheckBadge(canvas, rect.right - 1f, rect.top + 1f, 9f * k)
    canvas.restore()
}
