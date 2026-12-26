package com.donuts.game

import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import android.view.accessibility.AccessibilityManager
import kotlin.math.min

// TalkBack for the game screen: what each part of the canvas is called and what pressing it does.
// The nodes follow what is on screen: the show-someone card alone, else an open panel's page, else the
// HUD and the board. Panel buttons reuse their touch codes (settingsHit, stickersHit) as ids, so a
// TalkBack press goes through the same handleSettingsTap / handleStickersTap as a finger.
// The board is played donut by donut (BoardAccess.kt), and what happens on it is told (AccessNews.kt).

internal const val ACCESS_STICKERS = 1
internal const val ACCESS_SETTINGS = 2
internal const val ACCESS_COUNTER  = 3
internal const val ACCESS_PROMPT   = 4
internal const val ACCESS_BOARD    = 5
internal const val ACCESS_CARD     = 9
internal const val ACCESS_SETTINGS_BASE = 1000   // + settingsHit code
internal const val ACCESS_SETTINGS_TITLE = 1100  // + settings page
internal const val ACCESS_STICKERS_BASE = 2000   // + stickersHit code
internal const val ACCESS_STICKERS_TITLE = 2100  // the words over the stickers, when no tabs name the page
internal const val ACCESS_STICKER_TILE  = 3000   // + sticker index, on the stickers page (read only)
internal const val ACCESS_BOX           = 3100   // the donut box and the stats line under it
internal const val ACCESS_TALLY         = 3200   // the grown-ups play tally

/** Time between TalkBack refreshes while it is on: four a second. */
internal const val ACCESS_TICK_MS = 250L

/** The nodes TalkBack sees right now, in reading order. */
internal fun GameView.accessNodes(): List<AccessNode> {
    val out = ArrayList<AccessNode>(24)
    when {
        showSomeoneMs >= 0 -> cardNodes(out)
        settingsOpen || settingsAnim > 0f -> settingsNodes(out)
        stickersOpen || stickersAnim > 0f -> stickersNodes(out)
        else -> hudNodes(out)
    }
    return out
}

/** Every [ACCESS_TICK_MS] while TalkBack is on, once the frame is drawn: did the nodes change? */
internal fun GameView.tickAccess(now: Long) {
    if (now - accessTickMs < ACCESS_TICK_MS) return
    accessTickMs = now
    val on = accessOn()
    if (on && !accessWasOn) tell(hintWords(), now)      // a hint that already stood when the service came on
    accessWasOn = on
    if (!on) return
    post(accessRefresh)
    accessNews.take(now, animPhase == AnimPhase.IDLE)?.let { accessVoice(it) }
}

private fun GameView.cardNodes(out: MutableList<AccessNode>) {
    val words = if (showSomeoneKind == SHOW_REST) "Great playing! Time for a rest?" else "Show someone! Steven did it!"
    val whole = RectF(0f, 0f, surfaceW.toFloat(), surfaceH.toFloat())
    out += accessNode(ACCESS_CARD, "$words Tap to close", whole, act = {
        val now = SystemClock.elapsedRealtime()
        if (showSomeoneMs >= 0 && now - showSomeoneMs >= SHOW_CARD_GUARD_MS) closeShowSomeone(now)
    })
}

private fun GameView.hudNodes(out: MutableList<AccessNode>) {
    out += accessNode(ACCESS_STICKERS, "Stickers", stickersBtnRect, act = {
        dropChain(); stickersPressMs = SystemClock.elapsedRealtime(); stickersOpen = true
    })
    out += accessNode(ACCESS_SETTINGS, "Settings", settingsBtnRect, act = {
        dropChain(); settingsPressMs = SystemClock.elapsedRealtime(); showSettingsPage(SETTINGS_KID); settingsOpen = true
    })
    val counter = RectF(palRect).apply { union(counterDigits) }
    // Android turns a double-tap on something without a press into a real tap there, and that would let a standing
    // chain go without a word. So while one stands, a press beside its donuts tells it.
    val tellChain: (() -> Unit)? = if (dragChain.isEmpty()) null else ({ chainWords()?.let { accessVoice(it) } })
    val press = if (tellChain == null) null else "hear the chain"
    if (!counter.isEmpty)
        out += accessNode(ACCESS_COUNTER, donutsWord(displayedCount), counter, act = tellChain, press = press)
    val p = prompt
    if (p != null && !promptRect.isEmpty)
        out += accessNode(ACCESS_PROMPT, promptWords(p), promptRect, act = tellChain, press = press)
    val area = RectF(boardLeft, boardTop, boardLeft + board.cols * cellSize, boardTop + board.rows * cellSize)
    if (!area.isEmpty) {
        out += accessNode(ACCESS_BOARD, boardWords(), area, act = tellChain, press = press)
        boardNodes(out)
    }
}

internal fun donutsWord(n: Int): String = if (n == 1) "1 donut" else "$n donuts"

internal fun promptWords(p: Prompt): String {
    val name = DonutType.values()[p.type.coerceIn(0, DonutType.values().size - 1)].name.lowercase()
    return if (p.complete) "Goal done: $name" else "Goal: pop ${p.left} more $name"
}

private fun GameView.settingsNodes(out: MutableList<AccessNode>) {
    val dy = settingsSlideY()
    fun add(hit: Int, label: String, r: RectF, selected: Boolean = false) {
        if (r.isEmpty) return
        val s = RectF(r).apply { offset(0f, dy) }
        out += accessNode(ACCESS_SETTINGS_BASE + hit, label, s, selected = selected, act = {
            if (settingsOpen) handleSettingsTap(hit)
        })
    }
    fun pair(hit: Int, word: String, rects: Array<RectF>, on: Boolean) {
        add(hit, "$word on", rects[0], on)
        add(hit + 1, "$word off", rects[1], !on)
    }
    fun title(first: RectF) {
        if (!first.isEmpty) out += accessNode(ACCESS_SETTINGS_TITLE + settingsPage, settingsTitle(settingsPage),
            RectF(panelRect.left, panelRect.top, panelRect.right, first.top).apply { offset(0f, dy) }, heading = true)
    }
    val now = SystemClock.elapsedRealtime()
    when (settingsPage) {
        SETTINGS_KID -> {
            title(soundRects[0])
            pair(0, "Sound", soundRects, prefs.soundEnabled)
            val noVoice = VoiceLines.why(voiceState)
            if (noVoice == null) pair(18, "Voice", voiceRects, prefs.voiceEnabled)
            else if (!voiceRects[0].isEmpty) out += accessNode(ACCESS_SETTINGS_BASE + 18, "Voice: $noVoice",
                RectF(voiceRects[0].left, voiceRects[0].top, voiceRects[1].right, voiceRects[1].bottom).apply { offset(0f, dy) })
            pair(10, "Buzz", buzzRects, prefs.hapticEnabled)
            pair(2, "Hints", hintRects, prefs.hintDelayMs != 0L)
            add(14, "Grown-ups only", settingsGrownRect)
            add(7, "Done", settingsCloseRect)
        }
        SETTINGS_GATE -> {
            val typed = parentGate.entry.ifEmpty { "nothing yet" }
            if (!gateAnswerRect.isEmpty) out += accessNode(ACCESS_SETTINGS_BASE + 99,
                "Grown-ups only. ${parentGate.question} Typed: $typed",
                RectF(gateAnswerRect).apply { offset(0f, dy) }, heading = true)
            for (d in 0..9) add(30 + d, "$d", gateKeyRects[d])
            add(15, "Back", settingsCloseRect)
        }
        else -> {
            title(gridRects[0])
            for (i in gridOptions.indices) {
                val why = if (canPickGrid(i)) "" else ". Not on this screen, the donuts would be too small to touch"
                add(4 + i, "Size: " + sizeWords(gridLabels[i]) + why, gridRects[i], gridOptions[i] == prefs.gridSize)
            }
            add(40, "Motion: ${motionLabels[0]}", motionRects[0], !reducedMotion)
            add(41, "Motion: ${motionLabels[1]}", motionRects[1], reducedMotion)
            for (j in WindDown.OPTIONS.indices)
                add(42 + j, "Rest reminder: ${WindDown.LABELS[j]}", restRects[j], prefs.windDownMin == WindDown.OPTIONS[j])
            add(6, if (newGameConfirm.isArmed(now)) "New game? Tap again to start over" else "New game, tap twice", settingsResetRect)
            add(9, if (stickersConfirm.isArmed(now)) "Clear all progress? Tap again to clear" else "Reset progress, tap twice", settingsStickersRect)
            if (!settingsTallyRect.isEmpty) out += accessNode(ACCESS_TALLY, tallyLines.joinToString(". "),
                RectF(settingsTallyRect).apply { offset(0f, dy) })
            add(7, "Done", settingsCloseRect)
        }
    }
}

/** "Big  6×6" read aloud: "Big, 6 by 6". */
internal fun sizeWords(label: String): String =
    label.replace("×", " by ").replace(Regex("\\s+"), " ").trim().replaceFirst(" ", ", ")

private fun GameView.stickersNodes(out: MutableList<AccessNode>) {
    val dy = stickersSlideY()
    placePanelTabs()
    val pages = panelTabPages()
    val page = panelPageNow()
    fun shifted(r: RectF) = RectF(r).apply { offset(0f, dy) }
    fun add(hit: Int, label: String, r: RectF, selected: Boolean = false) {
        if (r.isEmpty) return
        out += accessNode(ACCESS_STICKERS_BASE + hit, label, shifted(r), selected = selected, act = {
            if (stickersOpen) handleStickersTap(hit)
        })
    }
    if (pages.size > 1) {
        add(12, "Stickers page", stickersTabRect, page == 0)
        if (1 in pages) add(13, "Friends page", friendsTabRect, page == 1)
        if (2 in pages) add(16, "Toppings page", toppingsTabRect, page == 2)
    } else if (!stickerRects[0].isEmpty) out += accessNode(ACCESS_STICKERS_TITLE, "My Stickers",
        shifted(RectF(stickerPanelRect.left, stickerPanelRect.top, stickerPanelRect.right, stickerRects[0].top)), heading = true)
    when (page) {
        1 -> for (i in 0 until min(prefs.friendsMet, DRAWN))
            add(20 + i, FriendRules.FRIENDS[i].name, stickerRects[i])
        2 -> {
            val tiles = toppingTiles()
            for (i in 0 until pickerTileCount()) {
                val look = if (i >= tiles.size) season else null
                val worn = if (look != null) seasonWorn == look else seasonWorn == null && tiles[i] == topping
                val name = if (look != null) seasonName(look) else toppingName(tiles[i])
                add(60 + i, if (worn) "$name, wearing" else name, stickerRects[i], worn)
            }
        }
        else -> {
            val mask = StickerRules.earnedMask(stickerStats())
            for (i in 0 until 12) {
                val earned = mask and (1 shl i) != 0
                if (!stickerRects[i].isEmpty) out += accessNode(ACCESS_STICKER_TILE + i,
                    if (earned) "${STICKER_NAMES[i]} sticker" else "${STICKER_NAMES[i]}, not earned yet",
                    shifted(stickerRects[i]), selected = earned)
            }
            if (!donutBoxRect.isEmpty) out += accessNode(ACCESS_BOX,
                "Donut box. " + StickerRules.statsLine(lifetimeDonuts(), Integer.bitCount(mask)),
                shifted(if (statsBeside) RectF(donutBoxRect).apply { union(statsRect) } else donutBoxRect))
        }
    }
    add(7, "Done", stickersCloseRect)
}

/** The words over a settings page. */
internal fun settingsTitle(page: Int): String =
    when (page) { SETTINGS_KID -> "Settings"; SETTINGS_GATE -> "Grown-ups only"; else -> "Grown-ups" }

/** The node a new scene puts TalkBack's focus on; none while the board is in front. */
internal fun GameView.leadNode(): Int = when {
    showSomeoneMs >= 0 -> ACCESS_CARD
    settingsOpen || settingsAnim > 0f ->
        if (settingsPage == SETTINGS_GATE) ACCESS_SETTINGS_BASE + 99 else ACCESS_SETTINGS_TITLE + settingsPage
    stickersOpen || stickersAnim > 0f ->
        if (panelTabPages().size > 1) ACCESS_STICKERS_BASE + (when (panelPageNow()) { 1 -> 13; 2 -> 16; else -> 12 })
        else ACCESS_STICKERS_TITLE
    else -> View.NO_ID
}

internal fun GameView.accessOn(): Boolean =
    context.getSystemService(AccessibilityManager::class.java)?.isEnabled == true

/** How long "Tap again" on a confirm button counts. */
internal fun GameView.confirmMs(): Long = if (accessOn()) CONFIRM_HEARD_MS else CONFIRM_MS

/** News for TalkBack, said when the donuts next stand still; nothing is kept while no service listens (B53). */
internal fun GameView.tell(words: String?, now: Long) { if (words != null && accessOn()) accessNews.add(words, now) }

/** A press that changed its own button says so at once; the donuts report themselves (BoardAccess.kt). */
internal fun GameView.tellChange(n: AccessNode) {
    // The press that confirmed "New game?" or "Sure?" has closed the page: what it did is told, not its old button
    if (!settingsOpen && n.id in ACCESS_SETTINGS_BASE until ACCESS_STICKERS_BASE) return
    if (n.id < ACCESS_CELL) accessVoice(if (n.selected) "${n.label}, selected" else n.label)
}

/** TalkBack use counts as play, and a hint waits for a pause in the exploring; a hint already told stays. */
internal fun GameView.usedByAccess() {
    used()
    if (hintCells.isEmpty() || panelBusy()) lastActionMs = SystemClock.elapsedRealtime()
}
