package com.donuts.game

/**
 * The heights inside the settings panel and the widths of its columns, in design-dp. No Android types, so it is unit tested.
 *
 * A page with room has its full sizes. A page that would be too tall gives up air and picture size first ([room] from
 * 1 to 0), and in the compact set everything a finger presses is still [TOUCH_DP]. Next the reading size of the
 * grown-ups' text ([font], the phone's own font setting) goes back towards 1. Only a page that is too tall even then
 * is shrunk as a whole, by layoutSettingsPanel.
 */
internal class SettingsSizes(private val room: Float, val font: Float) {
    private fun size(full: Float, compact: Float) = compact + (full - compact) * room

    val title   = size(84f, 48f)
    /** A settings row: the picture over its word, beside its choices. */
    val row     = size(76f, 50f)
    val rowGap  = size(12f, 6f)
    /** The choice buttons, centred in the row. */
    val choice  = size(60f, TOUCH_DP)
    val gap     = size(24f, 8f)
    /** Grown-ups on the first page; New game and Reset progress on the last. */
    val wide    = size(56f, TOUCH_DP)
    val pad     = size(16f, 10f)
    val close   = size(56f, TOUCH_DP)
    /** The small version line under Done. */
    val version = size(24f, 18f) * font
    /** The version line's distance from the panel's foot. */
    val versionUp = size(14f, 10f)
    /** The two-line promise to parents: its height, its first line below the buttons and the step to its second. */
    val promise = size(64f, 38f) * font
    val promiseTop  = size(26f, 16f) * font
    val promiseStep = size(20f, 16f) * font
    /** The play tally: a heading and three lines, then a gap. */
    val tally   = size(108f, 80f) * font
    val tallyTop  = size(22f, 17f) * font
    val tallyStep = size(20f, 15.5f) * font
    /** The gate's question, the box the typed digits show in, and its keys. */
    val question = size(48f, 36f) * font
    val answer  = size(60f, 50f)
    val key     = size(58f, TOUCH_DP)
    val keyGap  = size(10f, 8f)

    fun height(page: Int) = when (page) {
        SETTINGS_KID  -> title + row * 4f + rowGap * 3f + gap + wide + pad + close + pad + version
        SETTINGS_GATE -> title + question + answer + keyGap * 2f + key * 4f + keyGap * 3f + pad + close + pad
        else          -> title + row * 3f + rowGap * 2f + gap + wide + promise + tally + close + pad + version
    }

    companion object {
        /** How far the grown-ups' text follows the phone's font setting: past this the page has no room for it. */
        const val FONT_MAX = 1.3f

        /** The largest sizes whose [page] is at most [avail] tall, with the text at [font] while that fits. */
        fun fit(page: Int, avail: Float, font: Float): SettingsSizes {
            val plain  = SettingsSizes(0f, 1f).height(page)
            val wanted = SettingsSizes(0f, font).height(page)
            val f = if (wanted <= avail || wanted <= plain) font
                    else 1f + (font - 1f) * ((avail - plain) / (wanted - plain)).coerceIn(0f, 1f)
            val small = SettingsSizes(0f, f).height(page)
            val full  = SettingsSizes(1f, f).height(page)
            return SettingsSizes(((avail - small) / (full - small)).coerceIn(0f, 1f), f)
        }
    }
}

/** The columns of a settings row on a panel [panel] design-dp wide: a narrow phone narrows the gaps and the picture, not the buttons. */
internal class SettingsColumns(private val panel: Float) {
    private val room = ((panel - NARROW) / (WIDE - NARROW)).coerceIn(0f, 1f)
    private fun size(full: Float, compact: Float) = compact + (full - compact) * room

    val pad  = size(16f, 10f)
    /** The picture-and-word column on the left of each row. */
    val icon = size(88f, 72f)
    val gap  = size(16f, 8f)

    /** How wide each of a row's [n] choices is. */
    fun choice(n: Int) = (panel - pad * 2f - icon - gap * n) / n

    private companion object {
        const val NARROW = 296f   // a 320 dp phone
        const val WIDE   = 336f   // a 360 dp phone: the full sizes fit from here up
    }
}
