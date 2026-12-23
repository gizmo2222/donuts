package com.donuts.game

import android.content.Context
import android.graphics.*
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeProvider
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import kotlin.math.*

class MainView(context: Context, private val onPlay: () -> Unit) : View(context) {

    private val boldTypeface: Typeface =
        try { ResourcesCompat.getFont(context, R.font.fredoka_one) ?: Typeface.DEFAULT_BOLD }
        catch (e: Exception) { Typeface.DEFAULT_BOLD }

    private var w = 0f
    private var h = 0f
    private var logoCX  = 0f
    private var logoCY  = 0f
    private var logoR   = 0f
    internal var playRect = RectF()

    // Steven's donut shop at the bottom of the screen (see ShopRules, ShopScene); empty when there is no room
    internal val shopRect = RectF()
    internal var shopEarned = 0
    private val shop = ShopScene(boldTypeface)
    // New pieces pop in one at a time (ShopRules.revealAt) from revealFrom, timed from revealStartMs;
    // shopSeen is what is saved as each one settles, so leaving early replays the rest next time
    internal var shopSeen = 0
    private var revealFrom = 0
    private var revealStartMs = 0L
    private var revealChimed = 0
    private var soundOn = true
    private val sound = SoundEngine(context, listOf(SoundBook.PROMPT))

    // Density-independent unit (see UiScale) and window insets
    private val uiScale = UiScale(context)
    // The system's "remove animations" or the grown-ups page's Calm choice; refreshShop rereads it
    internal var reducedMotion: Boolean = UiScale.animationsOff(context) || Prefs(context).calmMotion
        private set
    private var u = 1f
    private var insetL = 0; private var insetT = 0; private var insetR = 0; private var insetB = 0

    // Drawing stops once the screen has been left alone for a while (B43): see GameView.stir and used
    private val stillness = Stillness()
    internal var onPlayed: (() -> Unit)? = null

    private var playFinger = 0                    // the finger that holds Play
    private var playPressMs = -1L
    private val PRESS_MS    = 140L
    private val startMs     = SystemClock.elapsedRealtime()

    // Colours
    private val bgTop       = Color.rgb(255, 248, 232)
    private val bgBot       = Color.rgb(255, 225, 185)
    private val brownDark   = Color.rgb( 60,  25,   0)
    private val warmPink    = Color.rgb(230,  40,  85)
    private val caramel     = Color.rgb(175,  85,   0)
    private val donutBody   = Color.rgb(255, 145, 170)
    private val donutGlaze  = Color.rgb(230,  40,  85)
    private val holeClr     = Color.rgb(255, 248, 232)

    // Paints
    private val fillP   = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val textP   = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; typeface = boldTypeface }
    private val bgPaint = Paint()
    private val gridP   = Paint(Paint.FILTER_BITMAP_FLAG)
    private var gridStep = 0f
    private val scratchRect = RectF()

    // TalkBack: the title and PLAY as virtual nodes (CanvasAccess), told again after each layout
    internal val access by lazy { CanvasAccess(this, ::used) { accessNodes() } }

    internal fun accessNodes(): List<AccessNode> {
        if (logoR <= 0f) return emptyList()
        val title = RectF(logoCX - logoR * 1.6f, logoCY - logoR, logoCX + logoR * 1.6f, logoCY + logoR * 2.6f)
        return listOf(
            accessNode(1, "Donuts for Steven", title),
            accessNode(2, "Play", playRect, act = { onPlay() }),
        )
    }

    init {
        refreshShop()
        postInvalidateOnAnimation()
        ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            insetL = bars.left; insetT = bars.top; insetR = bars.right; insetB = bars.bottom
            if (w > 0f && h > 0f) relayout()
            insets
        }
    }

    override fun onSizeChanged(W: Int, H: Int, oW: Int, oH: Int) {
        w = W.toFloat(); h = H.toFloat()
        relayout()
    }

    /** Lays the screen out inside the safe area (insets excluded), in design-dp. */
    private fun relayout() {
        uiScale.update(w.toInt(), h.toInt()); u = uiScale.u
        val safeL = insetL.toFloat();    val safeT = insetT.toFloat()
        val safeW = w - insetL - insetR; val safeH = h - insetT - insetB

        // Bigger logo on tall phones; the width limits it on wide ones
        logoR  = min(safeW * 0.27f, safeH * 0.17f)
        logoCX = safeL + safeW / 2f
        // Play: big and thumb-friendly. 80dp tall, ~70% of the width, capped at 300dp.
        val btnW = min(safeW * 0.70f, 300f * u)
        val btnH = 80f * u
        // The group (logo top down to the button bottom) is centred at 46% of the safe height.
        // Offsets from logoCY: title line 1 at 1.82r, line 2 at +0.60r (same as drawTitle), button at +0.72r.
        val groupH = logoR + logoR * (1.82f + 0.60f + 0.72f) + btnH
        val groupTop = safeT + safeH * 0.46f - groupH / 2f
        logoCY = groupTop + logoR
        val btnY = (logoCY + logoR * (1.82f + 0.60f + 0.72f)).coerceAtMost(safeT + safeH - btnH - 80f * u)
        playRect = RectF(logoCX - btnW / 2f, btnY, logoCX + btnW / 2f, btnY + btnH)
        layoutShop(safeL, safeW, safeT + safeH)

        bgPaint.shader = LinearGradient(0f, 0f, 0f, h, bgTop, bgBot, Shader.TileMode.CLAMP)
        access.refresh()
    }

    /** The shop sits under PLAY, bottom-anchored, 2.5 times as wide as tall, at most 200dp tall; none under 48dp. */
    private fun layoutShop(safeL: Float, safeW: Float, safeB: Float) {
        val bottom = safeB - 8f * u
        val room = bottom - (playRect.bottom + 14f * u)
        val tall = minOf(room, 200f * u, (safeW - 16f * u) / SHOP_ASPECT)
        if (tall < 48f * u) { shopRect.setEmpty(); return }
        val cx = safeL + safeW / 2f
        shopRect.set(cx - tall * SHOP_ASPECT / 2f, bottom - tall, cx + tall * SHOP_ASPECT / 2f, bottom)
    }

    /** Reads lifetime donuts and keeps every shop piece already built (saved, so Reset stickers cannot take one away). */
    fun refreshShop() {
        val prefs = Prefs(context)
        shopEarned = ShopRules.kept(prefs.lifetimeDonuts, prefs.shopEarned)
        if (shopEarned > prefs.shopEarned) prefs.shopEarned = shopEarned
        shopSeen = prefs.shopSeen.coerceAtMost(shopEarned)
        revealFrom = shopSeen; revealChimed = shopSeen
        revealStartMs = SystemClock.elapsedRealtime()
        soundOn = prefs.soundEnabled
        reducedMotion = UiScale.animationsOff(context) || prefs.calmMotion
        stir()
    }

    /** Something changed or is about to move: draw again, and keep drawing until the screen comes to rest. */
    private fun stir() {
        stillness.stir(SystemClock.elapsedRealtime())
        postInvalidateOnAnimation()
    }

    /** Someone did something, by touch or through TalkBack: MainActivity keeps the screen on (see [ScreenAwake]). */
    private fun used() {
        stir()
        onPlayed?.invoke()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        sound.start()
    }

    override fun onDetachedFromWindow() {
        sound.stop()
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) stir()
    }

    override fun onDraw(canvas: Canvas) {
        val now     = SystemClock.elapsedRealtime()
        stillness.frame(now)
        val elapsed = (stillness.idle(now) - startMs) / 1000f

        canvas.drawRect(0f, 0f, w, h, bgPaint)
        drawDotGrid(canvas)

        // Bigger, livelier bounce (still when the system asks for no animation)
        val bounce = if (reducedMotion) 0f else sin(elapsed * 2.2f) * logoR * 0.055f
        drawLogo(canvas, logoCX, logoCY + bounce)

        drawTitle(canvas, elapsed)
        // Gentle breathing invites the tap
        val breathe = if (reducedMotion) 1f else 1f + 0.025f * sin(elapsed * 2.6f)
        drawPlayButton(canvas, buttonPressScale(now) * breathe)
        if (!shopRect.isEmpty) {
            drawShop(canvas, now, elapsed)
            if (shopSeen < shopEarned) stillness.stir(now)     // new pieces are still arriving
        }

        if (!stillness.atRest(now)) postInvalidateOnAnimation()
    }

    /** The shop, popping in any piece Steven has not watched arrive yet: a chime as each starts, saved as it settles. */
    private fun drawShop(canvas: Canvas, now: Long, elapsed: Float) {
        val reveal = ShopRules.revealAt(revealFrom, shopEarned, now - revealStartMs)
        if (reveal.pop < 1f && reveal.shown > revealChimed) {
            revealChimed = reveal.shown
            if (soundOn) sound.playPromptDone()
        }
        if (reveal.settled > shopSeen) { shopSeen = reveal.settled; Prefs(context).shopSeen = shopSeen }
        shop.draw(canvas, shopRect, reveal.shown, elapsed, reducedMotion, reveal.pop)
    }

    // -----------------------------------------------------------------------
    // Background dot grid
    // -----------------------------------------------------------------------
    private fun drawDotGrid(canvas: Canvas) {
        val sp = 20f * u
        if (gridStep != sp) { gridStep = sp; gridP.shader = dotTile(sp) }
        canvas.drawRect(sp / 2f, sp / 2f, w, h, gridP)
    }

    /** One dot in the middle of a [step] square, repeated in both directions: some 700 circles for the price of one. */
    private fun dotTile(step: Float): Shader {
        val px = ceil(step).toInt().coerceAtLeast(1)
        val k = px / step
        val tile = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        fillP.color = Color.argb(22, 160, 80, 10)
        Canvas(tile).drawCircle(px / 2f, px / 2f, 1.5f * u * k, fillP)
        return BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            setLocalMatrix(Matrix().apply { setScale(1f / k, 1f / k); postTranslate(step / 2f, step / 2f) })
        }
    }

    // -----------------------------------------------------------------------
    // Logo: donut left, soccer ball right, slightly overlapping
    // -----------------------------------------------------------------------
    private fun drawLogo(canvas: Canvas, cx: Float, cy: Float) {
        val r      = logoR
        val gap    = r * 0.18f          // overlap between donut and ball
        val donutCX = cx - r * 0.55f
        val ballCX  = cx + r * 0.55f

        // Unified drop shadow beneath both
        fillP.color = Color.argb(40, 0, 0, 0)
        canvas.drawOval(scratchRect.apply { set(donutCX - r * 1.1f, cy + r * 0.88f,
                              ballCX  + r * 1.1f, cy + r * 1.10f) }, fillP)

        // Draw donut behind ball (ball is on the right, slightly overlapping)
        drawDonut(canvas, donutCX, cy, r)
        drawSoccerBall(canvas, ballCX, cy, r * 0.82f)
    }

    // -----------------------------------------------------------------------
    // Donut
    // -----------------------------------------------------------------------
    private fun drawDonut(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val ow = r * 0.13f

        // Dark outer outline
        fillP.color = ink(220)
        canvas.drawCircle(cx, cy, r + ow, fillP)
        // Drop shadow
        fillP.color = Color.argb(35, 0, 0, 0)
        canvas.drawCircle(cx + r * 0.05f, cy + r * 0.10f, r, fillP)
        // Body
        fillP.color = donutBody
        canvas.drawCircle(cx, cy, r, fillP)
        // Glaze
        fillP.color = donutGlaze
        canvas.drawCircle(cx, cy, r * 0.82f, fillP)
        // 3D sheen on glaze
        addSheen(canvas, cx, cy, r * 0.82f, 255)
        // Sprinkles
        fillP.color = Color.WHITE
        val glazeR = r * 0.82f
        val dotR   = glazeR * 0.09f
        val dist   = glazeR * 0.64f
        for (i in 0 until 5) {
            val a = Math.toRadians(i * 72.0 + 15.0)
            canvas.drawCircle(cx + dist * cos(a).toFloat(), cy + dist * sin(a).toFloat(), dotR, fillP)
        }
        // Hole
        fillP.color = holeClr
        canvas.drawCircle(cx, cy, r * 0.36f, fillP)
        // Hole rim light
        strokeP.color = Color.argb(70, 255, 200, 150); strokeP.strokeWidth = r * 0.04f
        canvas.drawCircle(cx, cy, r * 0.36f, strokeP)
        // Hole outline
        strokeP.color = ink(60); strokeP.strokeWidth = r * 0.04f
        canvas.drawCircle(cx, cy, r * 0.38f, strokeP)
    }

    // -----------------------------------------------------------------------
    // Soccer ball
    // -----------------------------------------------------------------------
    private val ballPath = Path()

    private fun drawSoccerBall(canvas: Canvas, cx: Float, cy: Float, r: Float) {
        val ow = r * 0.13f

        // Dark outer outline
        fillP.color = ink()
        canvas.drawCircle(cx, cy, r + ow, fillP)
        // Drop shadow
        fillP.color = Color.argb(35, 0, 0, 0)
        canvas.drawCircle(cx + r * 0.05f, cy + r * 0.10f, r, fillP)
        // White base
        fillP.color = Color.WHITE
        canvas.drawCircle(cx, cy, r, fillP)

        // --- Classic soccer ball patches ---
        // Clip everything to the ball circle
        ballPath.rewind(); ballPath.addCircle(cx, cy, r, Path.Direction.CW)
        val ballClip = ballPath
        canvas.save()
        canvas.clipPath(ballClip)

        fillP.color = Color.argb(255, 22, 22, 22)

        // Same patch layout as the in-game ball: one pentagon in the middle and five at the
        // rim, clipped by the ball's edge. Clean and readable at logo size.
        canvas.drawPath(regularPolygon(cx, cy, r * 0.34f, 5, -90f), fillP)
        for (i in 0 until 5) {
            val angleDeg = i * 72f - 90f
            val rad      = Math.toRadians(angleDeg.toDouble())
            val px       = cx + (r * 0.80f * cos(rad)).toFloat()
            val py       = cy + (r * 0.80f * sin(rad)).toFloat()
            canvas.drawPath(regularPolygon(px, py, r * 0.28f, 5, angleDeg + 180f), fillP)
        }

        canvas.restore()

        // 3D sheen
        canvas.save()
        canvas.clipPath(ballClip)
        addSheen(canvas, cx, cy, r, 255, sheenAlpha = 0.30f, specAlpha = 0.90f)
        canvas.restore()
    }

    /** Builds a regular n-gon path centred at (cx,cy) with given outer radius and start angle. */
    private fun regularPolygon(cx: Float, cy: Float, r: Float, sides: Int, startDeg: Float): Path =
        polygonPath(Path(), cx, cy, r, sides, startDeg)

    // -----------------------------------------------------------------------
    // 3D sheen (shared with pieces)
    // -----------------------------------------------------------------------
    private fun addSheen(canvas: Canvas, cx: Float, cy: Float, r: Float, alpha: Int,
                         sheenAlpha: Float = 0.32f, specAlpha: Float = 0.80f) =
        drawSheen(canvas, fillP, Path(), scratchRect, cx, cy, r, alpha, sheenAlpha, specAlpha)

    // -----------------------------------------------------------------------
    // Title
    // -----------------------------------------------------------------------
    private fun drawTitle(canvas: Canvas, elapsed: Float) {
        val line1Y = logoCY + logoR * 1.82f
        val line2Y = line1Y + logoR * 0.60f

        // "Donuts" — app name, each letter slightly wiggles up/down
        val sz1 = logoR * 0.70f
        textP.textSize = sz1; textP.textAlign = Paint.Align.LEFT
        val word1 = "Donuts"
        // Measure full width to center
        var totalW = 0f
        word1.forEach { ch -> totalW += textP.measureText(ch.toString()) }
        var charX = logoCX - totalW / 2f
        for ((i, ch) in word1.withIndex()) {
            val waveY = if (reducedMotion) 0f else sin(elapsed * 3.0f + i * 0.7f) * logoR * 0.07f
            textP.color = Color.argb(90, 0, 0, 0)
            canvas.drawText(ch.toString(), charX + 1.5f * u, line1Y + waveY + 1.5f * u, textP)
            textP.color = brownDark
            canvas.drawText(ch.toString(), charX, line1Y + waveY, textP)
            charX += textP.measureText(ch.toString())
        }

        // "for Steven" — subtitle with gentle wave
        val sz2 = logoR * 0.46f
        textP.textSize = sz2; textP.textAlign = Paint.Align.LEFT
        val word2 = "for Steven"
        var totalW2 = 0f
        word2.forEach { ch -> totalW2 += textP.measureText(ch.toString()) }
        var charX2 = logoCX - totalW2 / 2f
        for ((i, ch) in word2.withIndex()) {
            val waveY = if (reducedMotion) 0f else sin(elapsed * 2.4f + i * 0.55f + 1.2f) * logoR * 0.05f
            textP.color = Color.argb(85, 0, 0, 0)
            canvas.drawText(ch.toString(), charX2 + 1.5f * u, line2Y + waveY + 1.5f * u, textP)
            textP.color = caramel
            canvas.drawText(ch.toString(), charX2, line2Y + waveY, textP)
            charX2 += textP.measureText(ch.toString())
        }
    }

    // -----------------------------------------------------------------------
    // Play button
    // -----------------------------------------------------------------------
    private fun buttonPressScale(now: Long): Float =
        PressScale.at(now - playPressMs, PRESS_MS, pressed = playPressMs >= 0)

    private fun drawPlayButton(canvas: Canvas, scale: Float) {
        val rx = 16f * u
        canvas.save()
        canvas.scale(scale, scale, playRect.centerX(), playRect.centerY())

        // Drop shadow
        fillP.color = Color.argb(80, 0, 0, 0)
        canvas.drawRoundRect(scratchRect.apply { set(playRect.left + 2f * u, playRect.top + 4f * u, playRect.right + 2f * u, playRect.bottom + 4f * u) }, rx, rx, fillP)
        // Cartoon border
        val bd = 2.5f * u
        fillP.color = ink(210)
        canvas.drawRoundRect(scratchRect.apply { set(playRect.left - bd, playRect.top - bd, playRect.right + bd, playRect.bottom + bd) }, rx + bd, rx + bd, fillP)
        // Fill
        fillP.color = warmPink
        canvas.drawRoundRect(playRect, rx, rx, fillP)
        // Top-half highlight
        canvas.save()
        canvas.clipRect(playRect.left, playRect.top, playRect.right, playRect.centerY())
        fillP.color = Color.argb(65, 255, 255, 255)
        canvas.drawRoundRect(playRect, rx, rx, fillP)
        canvas.restore()
        strokeP.color = Color.argb(90, 255, 255, 255); strokeP.strokeWidth = 1.5f * u
        canvas.drawRoundRect(playRect, rx, rx, strokeP)

        // Label: 30dp, scaled with the button
        val sz = 30f * u
        textP.textSize = sz; textP.textAlign = Paint.Align.CENTER
        textP.letterSpacing = 0.10f
        val ty = playRect.centerY() + sz * 0.36f
        textP.color = Color.argb(80, 0, 0, 0)
        canvas.drawText("PLAY", playRect.centerX() + 1.5f * u, ty + 1.5f * u, textP)
        textP.color = Color.WHITE
        canvas.drawText("PLAY", playRect.centerX(), ty, textP)
        textP.letterSpacing = 0f

        canvas.restore()
    }

    // -----------------------------------------------------------------------
    // Touch
    // -----------------------------------------------------------------------
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked != MotionEvent.ACTION_MOVE) used()
        val i = event.actionIndex
        val over = playRect.contains(event.getX(i), event.getY(i))
        when (event.actionMasked) {
            // Any finger may press Play, also with a thumb resting on the glass
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.actionMasked == MotionEvent.ACTION_DOWN) playPressMs = -1L
                if (over && playPressMs < 0) { playPressMs = SystemClock.elapsedRealtime(); playFinger = event.getPointerId(i) }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> if (playPressMs >= 0 && event.getPointerId(i) == playFinger) {
                playPressMs = -1L
                if (over && event.flags and MotionEvent.FLAG_CANCELED == 0) onPlay()
            }
            MotionEvent.ACTION_CANCEL -> playPressMs = -1L
        }
        return true
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = access

    override fun dispatchHoverEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_HOVER_ENTER) used()
        return access.onHover(event) || super.dispatchHoverEvent(event)
    }

    companion object {
        /** The shop scene's width over its height. */
        const val SHOP_ASPECT = 2.5f
    }

}
