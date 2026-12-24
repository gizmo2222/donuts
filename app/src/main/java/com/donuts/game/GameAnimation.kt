package com.donuts.game

import android.graphics.*
import kotlin.math.*

// Per-frame state updates: pops, drops, counter, hint, celebrations, stickers earned.
// Part of GameView: these are extension functions on it, split out of GameView.kt.

/** The float word for cascade pass [pass] (1-based): rarer passes get bigger words. Picked by a judged word pass in phase 7. */
internal fun cascadeWord(pass: Int): String = CASCADE_WORDS[(pass - 1).coerceIn(0, CASCADE_WORDS.lastIndex)]
private val CASCADE_WORDS = listOf("Again!", "Wow!", "Hooray!", "Yippee!", "Amazing!")

// -----------------------------------------------------------------------
// Hint
// -----------------------------------------------------------------------
internal fun GameView.updateHint(now: Long) {
    val delay = prefs.hintDelayMs
    if (tutorialActive || showSomeoneMs >= 0 || friendFlyMs >= 0 || toppingFlyMs >= 0 || delay == 0L || animPhase != AnimPhase.IDLE || dragChain.isNotEmpty()) return
    if (now - lastActionMs < delay) {
        hintCells = emptyList()
    } else if (hintCells.isEmpty() && !panelBusy()) {      // behind a panel nobody would see it or hear of it
        val want = prompt?.takeUnless { it.complete }?.type?.let { DonutType.values().getOrNull(it) }
        hintCells = HintRules.pick(board, want, hintRandom); hintPulseMs = stillness.idle(now)
        stir(now)                                          // it gets its full time on a screen that was about to rest
        tell(hintWords(), now)
    }
}

// -----------------------------------------------------------------------
// Game animation advance
// -----------------------------------------------------------------------
/** Power-up pops: as each bonus cell's turn comes, one soft sound and one tick (not one per cell). */
internal fun GameView.advancePowerPops(now: Long) {
    val fx = powerFx ?: return
    var added = false
    for (cell in popCells) {
        val key = Pair(cell.row, cell.col)
        if (cell.delayMs > 0 && now - animStartMs >= cell.delayMs && fx.popped.add(key)) added = true
    }
    if (!added) return
    if (prefs.soundEnabled)  soundEngine.playConnectBlip(3 + fx.popped.size)
    if (prefs.hapticEnabled) hapticEngine.tick()
}

internal fun GameView.advanceAnimation(now: Long) {
    if (animPhase == AnimPhase.POPPING) advancePowerPops(now)
    when (animPhase) {
        AnimPhase.POPPING -> if (now - animStartMs >= (if (isCascade) POP_MS else powerFx?.totalMs ?: POP_MS)) {
            powerFx = null
            if (!isCascade && popCells.any { it.isGolden }) prefs.goldenPopped = true

            // Snapshot golden flags BEFORE mutating the board.
            val preGolden = Array(board.rows) { r -> Array(board.cols) { c -> board.grid[r][c].isGolden } }

            // Capture the exact set of cells being removed BEFORE any board mutation.
            // For cascades, popCells was populated from findMatches() at DROPPING end.
            // For player clears, pendingResult holds chainCells + bonusCells.
            // Using exact cleared positions (rather than type-matching survivors) is
            // necessary to correctly handle columns with multiple cells of the same type.
            val clearedSet: Set<Pair<Int, Int>> = if (isCascade) {
                popCells.map { Pair(it.row, it.col) }.toSet()
            } else {
                val res = pendingResult
                if (res != null) (res.chainCells + res.bonusCells).toSet() else emptySet()
            }

            // A sprinkle party refills with more golden donuts; then the cleared donuts pour into the meter
            board.goldenChance = PartyMeter.goldenChance(party)
            board.nudge = DroughtAssist.nudge(droughtDry)
            pourParty(clearedSet.size, playerClear = !isCascade, now = now)

            if (isCascade) {
                // Auto-resolve one cascade pass (findMatches → clear → gravity).
                board.resolveOnce()
            } else {
                // Player-initiated clear — apply the pre-computed result.
                pendingResult?.let { r ->
                    board.clearChain(r)
                    r.bubbleAt?.let { bubbleBornAt = it; bubbleBornMs = now + DROP_MS }
                }
                pendingResult = null
            }

            // Build dropCells using exact cleared-position knowledge.
            //
            // Gravity rule: surviving cells (those NOT in clearedSet) are packed to
            // the BOTTOM of the column in their original top-to-bottom order.
            // New cells (spawned to fill the gap) fall in from ABOVE the board.
            //
            // So for a column with k cleared cells:
            //   - Rows [0 .. k-1]   → new cells  (fromRow = row - k, i.e. above the board)
            //   - Rows [k .. rows-1] → survivors  (fromRow = original preRow)
            //
            // dropColMask hides changed columns from the normal draw loop.
            dropCells.clear(); dropColMask.clear()
            for (c in 0 until board.cols) {
                val clearedRowsInCol = (0 until board.rows)
                    .filter { r -> Pair(r, c) in clearedSet }
                    .toSet()
                if (clearedRowsInCol.isEmpty()) continue
                dropColMask.add(c)
                val k = clearedRowsInCol.size  // number of new cells at top

                // New cells: each starts k rows above its destination so they all
                // travel the same distance and land simultaneously.
                for (row in 0 until k)
                    dropCells.add(AnimCell(row, c, board.grid[row][c].type,
                        fromRow = row - k, isGolden = board.grid[row][c].isGolden,
                        isBubble = board.grid[row][c].isBubble))

                // Survivors: we know exactly which preRow each one came from, so
                // the animation source is always correct — even with duplicate types.
                var survivorIdx = 0
                for (preR in 0 until board.rows) {
                    if (preR !in clearedRowsInCol) {
                        val postRow = k + survivorIdx
                        dropCells.add(AnimCell(postRow, c, board.grid[postRow][c].type,
                            fromRow = preR, isGolden = preGolden[preR][c], isBubble = board.grid[postRow][c].isBubble))
                        survivorIdx++
                    }
                }
            }
            popCells.clear(); animPhase = AnimPhase.DROPPING; animStartMs = now
        }
        AnimPhase.DROPPING -> if (now - animStartMs >= DROP_MS) {
            landedCols.clear(); landedCols.addAll(dropColMask); landMs = now
            dropCells.clear(); dropColMask.clear()
            if (prefs.soundEnabled) soundEngine.playDropLand()

            // Check for cascades: if the board now has auto-matches, animate them.
            val cascadeMatches = board.findMatches()
            if (cascadeMatches.isNotEmpty()) {
                cascadeCount++
                isCascade = true
                popCells.clear()
                popCells.addAll(cascadeMatches.map { (r, c) ->
                    AnimCell(r, c, board.grid[r][c].type, isGolden = board.grid[r][c].isGolden)
                })
                animPhase = AnimPhase.POPPING; animStartMs = now
                // Floating cascade-combo label
                addFloatLabelAt(cascadeMatches, cascadeWord(cascadeCount), Color.rgb(255, 220, 40), now)
                say(VoiceLines.combo(cascadeCount), now)
                tell(AccessWords.plain(cascadeWord(cascadeCount)) + " ${cascadeMatches.size} more.", now)
                if (prefs.soundEnabled)  soundEngine.playPopClear()
                if (prefs.hapticEnabled) hapticEngine.pop()
            } else {
                cascadeCount   = 0
                isCascade      = false
                animPhase      = AnimPhase.IDLE
                // The board is still: could Steven drag a long chain now? If not for a while, nudge the refill
                droughtDry = DroughtAssist.after(droughtDry, board.hasChainOf(DroughtAssist.LONG))
                if (!board.hasValidMoves()) { noMovesWarningMs = now; say(VoiceLines.SHUFFLE, now); tell("No more moves. Shuffle time!", now) }
                else startHeldDrag()
            }
        }
        AnimPhase.IDLE -> {
            if (landMs >= 0 && now - landMs > LAND_MS) { landMs = -1L; landedCols.clear() }
            // Clear expired shuffle animation
            if (shuffleAnimMs >= 0 && now - shuffleAnimMs > SHUFFLE_ANIM_MS + SHUFFLE_MAX_DELAY)
                shuffleAnimMs = -1L
            // Auto-shuffle after warning delay
            // A panel hides the board: hold the countdown so the warning gets its full time once it closes
            if (noMovesWarningMs >= 0 && panelBusy()) noMovesWarningMs = now
            if (noMovesWarningMs >= 0 && !panelBusy() && now - noMovesWarningMs >= NO_MOVES_DELAY_MS && dragChain.isEmpty()) {
                board.shuffle()
                shuffleAnimMs    = now
                noMovesWarningMs = -1L
                lastActionMs = now
                hintCells = emptyList()
                if (prefs.soundEnabled)  soundEngine.playShuffle()
                tell("The donuts are shuffled.", now)
                if (prefs.hapticEnabled) hapticEngine.shuffle()
            }
        }
    }
}

/**
 * Reads [line] aloud when Voice and Sound are both on and an offline voice is ready (B5). Only posts the
 * line to the voice's own thread, so the frame never waits on speech.
 */
internal fun GameView.say(line: String?, now: Long) {
    if (line == null || exploringByTouch(context)) return      // TalkBack is speaking (B53)
    val v = voice ?: return
    if (VoiceLines.speaks(prefs.voiceEnabled, prefs.soundEnabled, v.state) && cheerGate.pass(now, line)) v.speak(line)
}

/** A floating word at the centre of [cells]. */
internal fun GameView.addFloatLabelAt(cells: Collection<Pair<Int, Int>>, text: String, color: Int, now: Long) {
    val cx = cells.map { (_, c) -> boardLeft + c * cellSize + cellSize / 2f }.average().toFloat()
    val cy = cells.map { (r, _) -> boardTop  + r * cellSize + cellSize / 2f }.average().toFloat()
    floatLabels.add(FloatLabel(text, cx, cy, color, now))
}

// -----------------------------------------------------------------------
// Settings panel slide animation
// -----------------------------------------------------------------------
internal fun GameView.advanceSettingsAnim(now: Long) {
    // Step by real elapsed time (capped), so the slide takes the same time at any frame rate
    val dt = if (panelAnimMs < 0) 16f else (now - panelAnimMs).coerceIn(0L, 50L).toFloat()
    panelAnimMs = now
    settingsAnim = slideToward(settingsAnim, settingsOpen, dt)
    stickersAnim = slideToward(stickersAnim, stickersOpen, dt)
    // A shut panel always opens on Steven's page next time, never on the grown-ups corner
    if (!settingsOpen && settingsAnim == 0f && settingsPage != SETTINGS_KID) showSettingsPage(SETTINGS_KID)
}

/** One frame of a panel slide: toward 1 when open, toward 0 when shut, never past either end. */
private fun GameView.slideToward(anim: Float, open: Boolean, dt: Float): Float {
    val target = if (open) 1f else 0f
    val ms = if (target > anim) SETTINGS_OPEN_MS else SETTINGS_CLOSE_MS
    val step = dt / ms
    return when {
        target > anim -> (anim + step).coerceAtMost(1f)
        target < anim -> (anim - step).coerceAtLeast(0f)
        else -> anim
    }
}

// ease-out-quint: f(t) = 1 - (1-t)^5
internal fun GameView.easeOutQuint(t: Float): Float {
    val x = 1f - t
    return 1f - x * x * x * x * x
}

/** How far each panel sits below its open place; touch and drawing must use the same value. */
internal fun GameView.settingsSlideY(): Float = if (reducedMotion) 0f else panelRect.height() * (1f - easeOutQuint(settingsAnim))
internal fun GameView.stickersSlideY(): Float = if (reducedMotion) 0f else stickerPanelRect.height() * (1f - easeOutQuint(stickersAnim))

// -----------------------------------------------------------------------
// Counter count-up
// -----------------------------------------------------------------------
/** True while a panel is open or still sliding, so nothing one-time plays unseen under it. */
internal fun GameView.panelBusy() = settingsOpen || stickersOpen || settingsAnim > 0f || stickersAnim > 0f

/** True while something is still playing out by itself, so the screen may not come to rest yet (B43). */
internal fun GameView.underWay(): Boolean {
    if (panelBusy()) return settingsAnim != (if (settingsOpen) 1f else 0f) || stickersAnim != (if (stickersOpen) 1f else 0f)
    return tutorialActive ||            // the only instructions there are: they play until the screen itself sleeps
        animPhase != AnimPhase.IDLE || liftMs >= 0 || shuffleAnimMs >= 0 || noMovesWarningMs >= 0 ||
        celebrateMs >= 0 || stickerFlyMs >= 0 || friendFlyMs >= 0 || toppingFlyMs >= 0 || showSomeonePending != SHOW_NONE
}

/** One step of the count-up per [COUNT_STEP_MS] at most, so it runs as fast on a 120 Hz screen as on a 60 Hz one. */
internal fun GameView.tickCounter(now: Long) {
    if (now - counterStepMs < COUNT_STEP_MS) return
    counterStepMs = now
    advanceCounter(now)
}

internal const val COUNT_STEP_MS = 12L

internal fun GameView.advanceCounter(now: Long) {
    if (panelBusy()) return
    val target = board.totalCleared
    if (displayedCount < target) {
        val step = max(1, (target - displayedCount) / 4)
        val oldCount = displayedCount
        displayedCount = (displayedCount + step).coerceAtMost(target)
        // Record digit flips for any digit that changed
        if (prevDisplayCount >= 0) {
            var pos = 0; var p = 1; var m = maxOf(displayedCount, oldCount, 1)
            while (m > 0) {
                val nd  = (displayedCount / p) % 10
                val od  = (oldCount       / p) % 10
                if (nd != od) digitFlips[pos] = DigitFlip('0' + od, '0' + nd, now)
                m /= 10; p *= 10; pos++
            }
        }
        prevDisplayCount = displayedCount
        counterPulseMs = now
        // Check milestones
        for (m in MILESTONES) {
            if (m > lastMilestone && displayedCount >= m) {
                lastMilestone = m
                praise(now, if (m >= 100) "\u2605 $m DONUTS! \u2605" else "$m DONUTS!")
            }
        }
    } else if (displayedCount > target) {
        displayedCount = 0; prevDisplayCount = -1
        lastMilestone  = 0; digitFlips.clear()
    }
    // Particle physics is driven by drawCelebration() each frame; nothing to do here.
}

// Full-screen party: a banner plus confetti cannons from both bottom corners of the board
internal fun GameView.celebrate(now: Long, label: String) {
    bannerQueue.offer(now, label)?.let { startCelebration(now, it) }
}

// A milestone or a full box: the banner, with the cheer line on every second one
internal fun GameView.praise(now: Long, label: String) {
    celebrate(now, Praise.banner(label, praiseCount++))
}

internal fun GameView.startCelebration(now: Long, label: String,
                                      look: CelebrationLook = if (label == PartyMeter.LABEL) PartyMeter.LOOK
                                                              else CelebrationMix.next(fxRandom, celebrateLook)) {
    celebrateMs    = now
    physicsMs      = now
    celebrateLabel = label.substringBefore(Praise.LINE_BREAK)
    celebrateCheer = label.substringAfter(Praise.LINE_BREAK, "")
    celebrateLook  = look
    tell(AccessWords.plain(label), now)
    spawnParticles(look)
    palReact(PalReaction.PARTY, now)
    if (prefs.soundEnabled)  soundEngine.playMilestone(look.style.ordinal, look.golden)
    if (prefs.hapticEnabled) hapticEngine.milestone()
}

/** Confetti for [look]: two cannons at the board's bottom corners, one fountain in the middle, or a fluttering rain. */
internal fun GameView.spawnParticles(look: CelebrationLook = CelebrationMix.CLASSIC) {
    particles.clear()
    if (reducedMotion) { spawnStillConfetti(look); return }
    val rnd = fxRandom
    val bL = boardLeft + cellSize * 0.3f
    val bR = boardLeft + board.cols * cellSize - cellSize * 0.3f
    val bB = boardTop + board.rows * cellSize
    for (i in 0 until 140) {
        val color    = confettiColor(look, i)
        val radius   = confettiRadius()
        val rotSpeed = (rnd.nextDouble() * 10.0 - 5.0).toFloat()
        val ring     = i % 3 == 0
        when (look.style) {
            ConfettiStyle.CANNONS, ConfettiStyle.FOUNTAIN -> {
                val fountain = look.style == ConfettiStyle.FOUNTAIN
                val fromLeft = i % 2 == 0
                val aim   = if (fountain) -90.0 else if (fromLeft) -68.0 else -112.0
                val angle = Math.toRadians(aim + (rnd.nextDouble() - 0.5) * (if (fountain) 70.0 else 55.0))
                val speed = cellSize * (if (fountain) 0.24 + rnd.nextDouble() * 0.20 else 0.20 + rnd.nextDouble() * 0.20)
                particles.add(Particle(
                    x = if (fountain) (bL + bR) / 2f else if (fromLeft) bL else bR, y = bB,
                    vx = (cos(angle) * speed).toFloat(), vy = (sin(angle) * speed).toFloat(),
                    color = color, radius = radius, rotSpeed = rotSpeed, ring = ring))
            }
            ConfettiStyle.RAIN -> {
                // Starts above the board, staggered so it keeps falling in, and flutters down slowly
                val fall = cellSize * (0.05f + rnd.nextFloat() * 0.04f)
                particles.add(Particle(
                    x = bL + rnd.nextFloat() * (bR - bL), y = boardTop - cellSize * (0.3f + rnd.nextFloat() * 4f),
                    vx = cellSize * (rnd.nextFloat() - 0.5f) * 0.02f, vy = fall,
                    color = color, radius = radius, rotSpeed = rotSpeed, ring = ring, fall = fall))
            }
        }
    }
}

/** Reduced motion's confetti: a few pieces lying still all over the board, which only fade. */
private fun GameView.spawnStillConfetti(look: CelebrationLook) {
    val across = 6; val down = 4
    val w = board.cols * cellSize / across
    val h = board.rows * cellSize / down
    for (i in 0 until across * down) {
        particles.add(Particle(
            x = boardLeft + (i % across + 0.2f + fxRandom.nextFloat() * 0.6f) * w,
            y = boardTop + (i / across + 0.2f + fxRandom.nextFloat() * 0.6f) * h,
            vx = 0f, vy = 0f, color = confettiColor(look, i), radius = confettiRadius(), rotSpeed = 0f,
            ring = i % 3 == 0, rot = fxRandom.nextFloat() * 360f))
    }
}

private fun GameView.confettiColor(look: CelebrationLook, i: Int): Int = when {
    look.golden -> GameTheme.goldColors[i % GameTheme.goldColors.size]
    i % 4 == 0  -> SPRINKLE_COLORS[i % 6]
    else        -> DonutType.values()[i % 6].glazeColor
}

private fun GameView.confettiRadius(): Float = (fxRandom.nextDouble() * cellSize * 0.07 + cellSize * 0.05).toFloat()

internal fun GameView.easeOutBack(t: Float): Float {
    val c1 = 1.70158f; val c3 = c1 + 1f; val x = t - 1f
    return 1f + c3 * x * x * x + c1 * x * x
}

// Every sticker earned mid-game gets its moment; so does every full donut box
internal fun GameView.checkStickers(now: Long) {
    val mask = StickerRules.earnedMask(stickerStats())
    if (earnedMask < 0) {
        // First frame: an unset announced mask starts at what is earned now, so an update replays nothing
        var announced = prefs.stickersAnnounced
        if (announced < 0) { announced = mask; prefs.stickersAnnounced = mask }
        earnedMask = announced
    }
    if (panelBusy()) return
    bannerQueue.poll(now)?.let { startCelebration(now, it) }
    // The displayed lifetime, as advanceBoxStrip sees it, so the banner matches the box strip
    val boxes = StickerRules.boxesFilled(displayedLifetime())
    if (boxesSeen < 0) boxesSeen = boxes
    else if (boxes > boxesSeen && stickerFlyMs < 0) {
        boxesSeen = boxes
        praise(now, "BOX FULL!")
        showSomeonePending = SHOW_BOX
        starPulseMs = now
    }
    if (stickerFlyMs >= 0 || friendFlyMs >= 0 || toppingFlyMs >= 0) return
    val fresh = StickerRules.toAnnounce(mask, earnedMask)
    if (fresh == 0) return
    val idx = Integer.numberOfTrailingZeros(fresh)
    earnedMask = earnedMask or (1 shl idx)
    prefs.stickersAnnounced = earnedMask
    if (earnedMask == (1 shl 12) - 1) allStickersParty = true
    if (StickerRules.isBig(idx) || allStickersParty) showSomeonePending = idx
    stickerFlyIdx = idx; stickerFlyMs = now
    tell("New sticker: ${STICKER_NAMES[idx]}!", now)
    if (prefs.soundEnabled)  soundEngine.playMilestone()
    if (prefs.hapticEnabled) hapticEngine.milestone()
}

// A pending Show someone card appears once the sticker (or friend) has landed, no panel is up and no chain or finger
// is on the board: the card would take the chain away from under the finger
internal fun GameView.advanceShowSomeone(now: Long) {
    if (showSomeonePending == SHOW_NONE || showSomeoneMs >= 0 || stickerFlyMs >= 0 || friendFlyMs >= 0 || toppingFlyMs >= 0 || panelBusy() ||
        dragChain.isNotEmpty() || fingerHeld) return
    showSomeoneKind = showSomeonePending; showSomeonePending = SHOW_NONE
    showSomeoneMs = now
    stir(now)
    hintCells = emptyList()
    if (showSomeoneKind == SHOW_REST) return    // the rest card comes in quietly: no fanfare
    say(VoiceLines.showSomeone(showSomeoneKind), now)
    if (prefs.soundEnabled)  soundEngine.playMilestone()
    if (prefs.hapticEnabled) hapticEngine.milestone()
}

internal fun GameView.closeShowSomeone(now: Long) {
    showSomeoneMs = -1L; showSomeoneKind = SHOW_NONE
    lastActionMs = now
}

internal fun GameView.starPulse(now: Long): Float {
    if (starPulseMs < 0) return 1f
    val t = (now - starPulseMs).toFloat() / 450f
    if (t >= 1f) { starPulseMs = -1L; return 1f }
    return 1f + 0.35f * sin(t * PI.toFloat())
}

// Lifetime donuts as the player sees them (banked + what the counter shows), and the pops when a slot or box fills
internal fun GameView.advanceBoxStrip(now: Long) {
    val seen = displayedLifetime()
    val before = boxStrip.shownLifetime
    boxStrip.shownLifetime = seen
    if (before < 0 || seen <= before) return        // first frame, or a reset: no pop
    if (StickerRules.slotJustFilled(before, seen)) {
        boxStrip.slotPopMs = now
        if (prefs.hapticEnabled) hapticEngine.tick()
    }
    if (StickerRules.boxJustFilled(before, seen)) boxStrip.boxPopMs = now
}

/** Pours [cleared] donuts into the sprinkle party meter, saves it, and starts the party when it fills. */
internal fun GameView.pourParty(cleared: Int, playerClear: Boolean, now: Long) {
    val before = party
    setParty(PartyMeter.after(before, cleared, playerClear))
    if (party != before) partyPopMs = now
    if (PartyMeter.started(before, party)) celebrate(now, PartyMeter.LABEL)
}

/** Sets the party state and keeps it in [Prefs]. */
internal fun GameView.setParty(s: PartyState) {
    if (s.meter != party.meter) prefs.partyMeter = s.meter
    if (s.left != party.left) prefs.partyLeft = s.left
    party = s
}

/** Eases the drawn fill toward the real one: up quickly, down as the party drains. */
internal fun GameView.advancePartyMeter(now: Long) {
    val target = PartyMeter.fill(party)
    val frames = (now - partyFrameMs).coerceIn(0L, 50L) / 16f
    partyFrameMs = now
    partyShownFill = if (partyShownFill < 0f || reducedMotion) target
                     else partyShownFill + (target - partyShownFill) * (1f - 0.88f.pow(frames))
    if (abs(target - partyShownFill) < 0.002f) partyShownFill = target
}

// The rest reminder: count play time, and once it is up wait for a quiet board (nothing moving,
// no finger down, no celebration, card or panel) before the gentle card is queued
internal fun GameView.advanceWindDown(now: Long) {
    windDownPlayedMs = WindDown.step(windDownPlayedMs, windDownFrameMs, now, windDownActedMs)
    windDownFrameMs = now; windDownActedMs = lastActionMs
    if (!WindDown.due(windDownPlayedMs, prefs.windDownMin, windDownShown)) return
    if (animPhase != AnimPhase.IDLE || dragChain.isNotEmpty() || liftMs >= 0 || celebrateMs >= 0 ||
        tutorialActive || noMovesWarningMs >= 0 || showSomeonePending != SHOW_NONE || showSomeoneMs >= 0 ||
        stickerFlyMs >= 0 || friendFlyMs >= 0 || toppingFlyMs >= 0 || panelBusy()) return
    windDownShown = true
    showSomeonePending = SHOW_REST
}

// Back on screen: after a long time away the rest count starts again
internal fun GameView.wakeWindDown(now: Long) {
    if (windDownAwayMs >= 0 && WindDown.freshAfter(now - windDownAwayMs)) { windDownPlayedMs = 0L; windDownShown = false }
    windDownAwayMs = -1L; windDownFrameMs = -1L
}
