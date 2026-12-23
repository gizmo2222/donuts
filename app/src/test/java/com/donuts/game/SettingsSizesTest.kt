package com.donuts.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The settings panel's sizes on small screens and with the phone's big font. In dp, no Android types. */
class SettingsSizesTest {
    private val pages = listOf(SETTINGS_KID, SETTINGS_GATE, SETTINGS_GROWN)

    @Test fun aPageWithRoomKeepsItsFullSizes() {
        for ((page, full) in pages.zip(listOf(616f, 562f, 684f))) {
            val s = SettingsSizes.fit(page, full, 1f)
            assertEquals("page $page", full, s.height(page), 0.01f)
            assertEquals(76f, s.row, 0.01f); assertEquals(60f, s.choice, 0.01f); assertEquals(56f, s.close, 0.01f)
            assertEquals("more room changes nothing", full, SettingsSizes.fit(page, 2000f, 1f).height(page), 0.01f)
        }
    }

    /** 320x569 dp less the status bar, the navigation buttons and the panel's margin: the audit's smallest phone. */
    @Test fun onASmallPhoneEveryPageFitsWithButtonsAFingerCanHit() {
        for (font in listOf(1f, 1.15f, 1.3f)) for (page in pages) {
            val s = SettingsSizes.fit(page, 473f, font); val n = "page $page at font $font"
            assertTrue("$n: ${s.height(page)} tall", s.height(page) <= 473.01f)
            for (h in listOf(s.choice, s.wide, s.close, s.key, s.answer)) assertTrue("$n: a button is $h", h >= 48f)
            assertTrue("$n: the choices fit their row", s.row >= s.choice)
        }
    }

    @Test fun thePageUsesTheRoomThereIs() {
        for (page in pages) for (avail in listOf(473f, 520f, 555f))
            assertEquals("page $page in $avail", avail, SettingsSizes.fit(page, avail, 1f).height(page), 0.01f)
    }

    @Test fun theGrownUpsTextFollowsTheFontSettingAndGivesWayLast() {
        val roomy = SettingsSizes.fit(SETTINGS_GROWN, 800f, 1.3f)
        assertEquals(1.3f, roomy.font, 0.001f)
        assertEquals("the promise gets the room its text needs", 64f * 1.3f, roomy.promise, 0.01f)
        assertEquals("the buttons do not grow with it", 60f, roomy.choice, 0.01f)
        val tight = SettingsSizes.fit(SETTINGS_GROWN, 473f, 1.3f)
        assertTrue("some of the big font is kept: ${tight.font}", tight.font > 1f && tight.font < 1.3f)
        assertEquals("the air went first", 48f, tight.choice, 0.01f)
        assertEquals("a page too small for any of it", 1f, SettingsSizes.fit(SETTINGS_GROWN, 300f, 1.3f).font, 0.001f)
    }

    @Test fun theSmallPrintKeepsItsLinesApartAndInsideItsBlock() {
        for (avail in listOf(434f, 473f, 560f, 700f)) for (font in listOf(1f, 1.3f)) {
            val s = SettingsSizes.fit(SETTINGS_GROWN, avail, font); val n = "in $avail at font $font"
            assertTrue("$n: promise lines", s.promiseStep >= 14f * s.font * 1.1f)
            assertTrue("$n: the promise ends in its block", s.promiseTop + s.promiseStep + 4f * s.font <= s.promise + 0.01f)
            assertTrue("$n: tally lines", s.tallyStep >= 13f * s.font * 1.1f)
            assertTrue("$n: four tally lines fit the card", s.tallyTop + s.tallyStep * 3f + 4f * s.font <= s.tally - s.pad + 0.01f)
        }
    }

    @Test fun threeChoicesInARowAreWideEnoughOnTheNarrowestPhone() {
        val narrow = SettingsColumns(296f)
        assertTrue("${narrow.choice(3)}", narrow.choice(3) >= 56f)
        assertTrue("${narrow.choice(2)}", narrow.choice(2) >= 88f)
        val usual = SettingsColumns(336f)
        assertEquals(16f, usual.pad, 0.01f); assertEquals(88f, usual.icon, 0.01f); assertEquals(16f, usual.gap, 0.01f)
        assertTrue("${usual.choice(3)}", usual.choice(3) >= 48f)
        for (w in 296..480 step 4) { val c = SettingsColumns(w.toFloat())
            assertEquals("the row fills the panel", w.toFloat(), c.pad * 2f + c.icon + (c.gap + c.choice(3)) * 3f, 0.01f) }
    }
}
