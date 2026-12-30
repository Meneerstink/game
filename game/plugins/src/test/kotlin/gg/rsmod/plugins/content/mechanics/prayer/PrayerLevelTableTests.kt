package gg.rsmod.plugins.content.mechanics.prayer

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * TESTPLAN-3012 256 (30-12): the Prayer level of every prayer of the three books, and the drain of the curses.
 * Sources: OSRS Wiki "Prayer" (standard book) and "Ruinous Powers"; RuneScape Wiki 2011 "Ancient Curses" and "Prayer" (the curses and
 * the two 667 prayers OSRS does not have: Protect from Summoning 35, Rapid Renewal 65).
 */
class PrayerLevelTableTests {
    @Test
    fun `every standard prayer asks its own Prayer level`() {
        val wiki = mapOf(
            Prayer.THICK_SKIN to 1, Prayer.BURST_OF_STRENGTH to 4, Prayer.CLARITY_OF_THOUGHT to 7, Prayer.SHARP_EYE to 8,
            Prayer.MYSTIC_WILL to 9, Prayer.ROCK_SKIN to 10, Prayer.SUPERHUMAN_STRENGTH to 13, Prayer.IMPROVED_REFLEXES to 16,
            Prayer.RAPID_RESTORE to 19, Prayer.RAPID_HEAL to 22, Prayer.PROTECT_ITEM to 25, Prayer.HAWK_EYE to 26,
            Prayer.MYSTIC_LORE to 27, Prayer.STEEL_SKIN to 28, Prayer.ULTIMATE_STRENGTH to 31, Prayer.INCREDIBLE_REFLEXES to 34,
            Prayer.PROTECT_FROM_SUMMONING to 35, Prayer.PROTECT_FROM_MAGIC to 37, Prayer.PROTECT_FROM_MISSILES to 40,
            Prayer.PROTECT_FROM_MELEE to 43, Prayer.EAGLE_EYE to 44, Prayer.MYSTIC_MIGHT to 45, Prayer.RETRIBUTION to 46,
            Prayer.REDEMPTION to 49, Prayer.SMITE to 52, Prayer.CHIVALRY to 60, Prayer.RAPID_RENEWAL to 65, Prayer.PIETY to 70,
            Prayer.RIGOUR to 74, Prayer.AUGURY to 77,
        )
        assertEquals("", wiki.filter { (p, l) -> p.level != l }.map { (p, l) -> "${p.named}: ${p.level} want $l" }.joinToString())
        assertEquals("a standard prayer without a row", emptyList<Prayer>(), Prayer.values.filter { !it.curse && it !in wiki })
    }

    @Test
    fun `every curse asks its 2011 Prayer level and drains at its 2011 rate`() {
        val wiki = listOf(
            "Sap Warrior" to (50 to 150), "Sap Ranger" to (52 to 150), "Sap Mage" to (54 to 150), "Sap Spirit" to (56 to 150),
            "Berserker" to (59 to 20), "Deflect Summoning" to (62 to 120), "Deflect Magic" to (65 to 120), "Deflect Missiles" to (68 to 120),
            "Deflect Melee" to (71 to 120), "Leech Attack" to (74 to 100), "Leech Ranged" to (76 to 100), "Leech Magic" to (78 to 100),
            "Leech Defence" to (80 to 100), "Leech Strength" to (82 to 100), "Leech Energy" to (84 to 100),
            "Leech Special Attack" to (86 to 100), "Wrath" to (89 to 30), "Soul Split" to (92 to 180),
        ).toMap()
        val ours = AncientCurse.values().associate { it.curseName to (it.level to it.drainEffect) }
        assertEquals("", wiki.filter { (n, v) -> ours[n] != v }.map { (n, v) -> "$n: ${ours[n]} want $v" }.joinToString())
    }

    @Test
    fun `every Ruinous prayer asks its OSRS level`() {
        val wiki = listOf(60, 61, 62, 63, 65, 66, 67, 69, 71, 72, 74, 75, 77, 78, 80, 82, 84, 86, 87, 88, 89, 90, 91, 92)
        assertEquals(wiki, RuinousPrayer.values.map { it.level })
    }
}
