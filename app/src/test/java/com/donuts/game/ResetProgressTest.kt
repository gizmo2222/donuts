package com.donuts.game

import android.graphics.Bitmap
import java.lang.reflect.Method
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** "Reset progress" on the grown-ups page: the whole game starts over, the grown-ups' settings and the tally stay. */
@RunWith(RobolectricTestRunner::class)
class ResetProgressTest : GameInputTestBase() {

    /** Every value [Prefs] saves is in one of these two lists; a new one has to be put in the right one. */
    private val progress = setOf(
        "lifetimeDonuts", "highScore6x6", "highScore8x8", "bestChainLength", "goldenPopped", "sessionCount",
        "stickersAnnounced", "friendsMet", "toppingsEarned", "topping", "seasonLook", "seasonSeen",
        "shopEarned", "shopSeen", "partyMeter", "partyLeft", "picturePrompt", "tutorialSeen", "savedBoard"
    )
    private val kept = setOf(
        "hintDelayMs", "gridSize", "soundEnabled", "voiceEnabled", "hapticEnabled", "calmMotion", "windDownMin", "playTally"
    )

    private val setters: List<Method> =
        Prefs::class.java.methods.filter { it.name.startsWith("set") && it.parameterCount == 1 }

    private fun nameOf(setter: Method) = setter.name.removePrefix("set").replaceFirstChar { it.lowercase() }

    private fun read(p: Prefs, setter: Method): Any? = Prefs::class.java.getMethod("g" + setter.name.drop(1)).invoke(p)

    private fun values(p: Prefs): Map<String, Any?> = setters.associate { nameOf(it) to read(p, it) }.toSortedMap()

    /** Gives every saved value something else than on a fresh install; numbers are tried until one is accepted. */
    private fun changeAll(p: Prefs, fresh: Map<String, Any?>) = setters.forEach { s ->
        when (val old = fresh[nameOf(s)]) {
            is Boolean -> s.invoke(p, !old)
            is Int -> (1..99).first { s.invoke(p, it); read(p, s) != old }
            is Long -> s.invoke(p, 2 * old)
            else -> s.invoke(p, "x")
        }
    }

    /** The two taps a grown-up makes, on an open grown-ups page. */
    private fun tapReset(v: GameView) { tap(v, v.settingsStickersRect); tap(v, v.settingsStickersRect) }

    private fun reset(v: GameView) { openGrownUps(v); tapReset(v); assertFalse(v.settingsOpen) }

    /** Someone who has played a lot: the stickers, five friends, three toppings (stars on), half a shop. */
    private fun longPlayed(v: GameView) = v.prefs.run {
        lifetimeDonuts = 450; highScore6x6 = 80; bestChainLength = 9; sessionCount = 12; goldenPopped = true
        friendsMet = 9; toppingsEarned = 3; shopEarned = 4; shopSeen = 4; stickersAnnounced = 0xFFF
        v.wearTopping(Topping.STARS)
    }

    @Test fun everySavedValueIsEitherProgressOrKept() {
        assertEquals((progress + kept).toSortedSet(), setters.map { nameOf(it) }.toSortedSet())
    }

    @Test fun twoTapsClearEverySavedBitOfProgressAndLeaveTheSettings() {
        val fresh = values(Prefs(TestViews.app()))
        val v = planted()
        openGrownUps(v)
        changeAll(v.prefs, fresh)
        val before = values(v.prefs)
        for ((name, value) in before) assertNotEquals(name, fresh[name], value)

        tap(v, v.settingsStickersRect)
        assertEquals("one tap only asks", before, values(v.prefs))

        tap(v, v.settingsStickersRect)
        val expected = before.mapValues { (name, value) ->
            when (name) {
                "stickersAnnounced" -> 0       // "none shown yet", so the first one gets its reveal
                in progress -> fresh[name]
                else -> value
            }
        }
        assertEquals(expected, values(v.prefs))
        assertFalse(v.settingsOpen)
    }

    @Test fun theOpenGameForgetsToo() {
        val v = planted()
        val c = TestViews.canvas(v)
        TestViews.frames(v, c, 2)
        longPlayed(v)
        openGrownUps(v)
        v.prompt = Prompt(0, PicturePrompts.MAX_GOAL); v.promptsFinished = 9
        v.stickersPage = 2
        val now = TestViews.now()
        v.stickerFlyMs = now; v.friendFlyMs = now; v.toppingFlyMs = now
        v.earnedMask = 0xFFF; v.boxesSeen = 9; v.showSomeonePending = SHOW_BOX
        tapReset(v)
        assertEquals(Topping.PLAIN, v.topping)
        assertEquals(listOf(-1L, -1L, -1L), listOf(v.stickerFlyMs, v.friendFlyMs, v.toppingFlyMs))
        assertEquals("every sticker can fly in again", 0, v.earnedMask)
        assertTrue("the next full box is the first one", v.boxesSeen <= 0)
        assertEquals("no card for an old success", SHOW_NONE, v.showSomeonePending)
        assertEquals(0, v.stickersPage)
        assertEquals(0, v.displayedLifetime())
        assertTrue("the first-run demo runs again", v.tutorialActive)

        TestViews.frames(v, c, 60)
        assertEquals(PicturePrompts.FIRST_GOAL, v.prompt!!.goal)
        assertEquals(0, v.prompt!!.done)
        assertEquals(0, v.promptsFinished)
        assertTrue(v.tutorialActive)
        assertEquals("no friend, topping or season tab is left", listOf(0), v.panelTabPages())
    }

    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Test fun theDonutsLoseTheirToppingAtOnce() {
        val v = planted()
        val plain = v.pieceSprites.map { pixels(it!!) }
        longPlayed(v)
        assertFalse(plain[0].contentEquals(pixels(v.pieceSprites[0]!!)))
        reset(v)
        for ((i, bmp) in v.pieceSprites.withIndex()) assertTrue("sprite $i is plain", plain[i].contentEquals(pixels(bmp!!)))
    }

    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    @Test fun nothingComesBackAfterLeavingTheGame() {
        val v = planted()
        longPlayed(v)
        v.board.donutsCleared[DonutType.CHOCOLATE] = 40      // on the board, not banked yet
        reset(v)
        v.saveToPrefs()
        val w = TestViews.gameView(seed = 2, tutorialSeen = false)
        w.restoreFromPrefs()
        TestViews.frames(w, TestViews.canvas(w), 3)
        assertEquals(0, w.displayedLifetime())
        assertEquals(Topping.PLAIN, w.topping)
        assertEquals(listOf(0, 0, 0, 0), w.prefs.run { listOf(friendsMet, toppingsEarned, shopEarned, highScore6x6) })
        assertEquals(0, ShopRules.kept(w.prefs.lifetimeDonuts, w.prefs.shopEarned))
    }

    @Test fun friendsAndToppingsAreEarnedAgainFromTheFirst() {
        val v = planted()
        longPlayed(v)
        reset(v)
        v.tutorialActive = false
        v.prefs.lifetimeDonuts = Topping.SPRINKLES.unlockAt
        TestViews.frames(v, TestViews.canvas(v), 600, 50L)
        assertEquals(FriendRules.due(Topping.SPRINKLES.unlockAt), v.prefs.friendsMet)
        assertEquals(1, v.prefs.toppingsEarned)
        assertEquals(Topping.SPRINKLES, v.topping)
    }

    @Test fun inSeasonTheLookIsGivenOnceMore() {
        val v = planted()
        val c = TestViews.canvas(v)
        v.prefs.seasonSeen = "snow-2026"; v.prefs.seasonLook = "snow"
        v.today = { LocalDate.of(2026, 12, 25) }; v.seasonCheckMs = -1L
        TestViews.frames(v, c, 1)
        assertEquals(Season.SNOW, v.seasonWorn)
        assertEquals("seen before, so no reveal", -1L, v.toppingFlyMs)
        reset(v)
        assertNull(v.seasonWorn)
        TestViews.frames(v, c, 60)
        assertNull("not during the demo", v.seasonWorn)
        v.tutorialActive = false
        TestViews.frames(v, c, 2)
        assertEquals(Season.SNOW, v.seasonWorn)
        assertEquals(Season.SNOW, v.toppingFlySeason)
        assertTrue(v.toppingFlyMs >= 0)
    }
}
