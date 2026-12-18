package gg.rsmod.plugins.content.activity.cox

import java.io.File
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * AANVUL-RAIDS-1512/02: CoX potion values taken over from OpenRune (ISC)
 * content/other/consumables/src/main/kotlin/org.rsmod.content.other.consumables/potion/cox/CoxPotionTier.kt,
 * CoxPotionEffect.kt, CoxPrayerEnhanceEffect.kt and potion/overload/OverloadRegistry.kt.
 */
class CoxPotionsOpenRuneTests {
    @Test
    fun `tier values match OpenRune CoxPotionTier`() {
        assertContentEquals(intArrayOf(4, 5, 6), CoxPotions.FLAT)
        assertContentEquals(intArrayOf(10, 13, 16), CoxPotions.PERCENT)
        assertContentEquals(intArrayOf(5, 8, 11), CoxPotions.RESTORE_FLAT)
        assertContentEquals(intArrayOf(20, 25, 30), CoxPotions.RESTORE_PERCENT)
        assertContentEquals(intArrayOf(2, 3, 5), CoxPotions.AID_HEAL_FLAT)
        assertContentEquals(intArrayOf(10, 12, 15), CoxPotions.AID_HEAL_PERCENT)
        assertContentEquals(intArrayOf(2, 3, 5), CoxPotions.AID_DEFENCE_FLAT)
        assertContentEquals(intArrayOf(15, 18, 20), CoxPotions.AID_DEFENCE_PERCENT)
        assertContentEquals(intArrayOf(2, 2, 4), CoxPotions.AID_DRAIN_FLAT)
        assertContentEquals(intArrayOf(8, 9, 10), CoxPotions.AID_DRAIN_PERCENT)
        assertContentEquals(intArrayOf(30, 40, 50), CoxPotions.ENHANCE_PERCENT)
        assertContentEquals(intArrayOf(13, 22, 31), CoxPotions.ENHANCE_FLAT)
    }

    @Test
    fun `prayer enhance activations and interval follow OpenRune`() {
        // 99 Prayer, strong: 99 * 50 / 100 + 31 = 80 activations, one per min(500 / 80, 63) = 6 ticks.
        assertEquals(80, CoxPotions.enhanceActivations(2, 99))
        assertEquals(6, CoxPotions.enhanceInterval(80))
        // 99 Prayer, weak: 29 + 13 = 42 -> 11 ticks; 1 Prayer, weak: 0 + 13 = 13 -> 38 ticks.
        assertEquals(42, CoxPotions.enhanceActivations(0, 99))
        assertEquals(11, CoxPotions.enhanceInterval(42))
        assertEquals(13, CoxPotions.enhanceActivations(0, 1))
        assertEquals(38, CoxPotions.enhanceInterval(13))
        assertEquals(63, CoxPotions.enhanceInterval(1))
        assertEquals(500, CoxPotions.ENHANCE_EFFECT_TICKS)
        assertEquals(50, CoxPotions.ENHANCE_WARNING_LEAD)
    }

    @Test
    fun `xerics aid drain uses the current level and never goes below 1`() {
        assertEquals(99 - (99 * 10 / 100 + 4), CoxPotions.aidDrained(2, 99))
        assertEquals(99 - (99 * 8 / 100 + 2), CoxPotions.aidDrained(0, 99))
        assertEquals(1, CoxPotions.aidDrained(2, 3))
        assertEquals(1, CoxPotions.aidDrained(2, 1))
    }

    @Test
    fun `overload timing follows OpenRune OverloadRegistry`() {
        assertEquals(500, CoxPotions.OVERLOAD_DURATION)
        assertEquals(25, CoxPotions.OVERLOAD_REFRESH)
        assertEquals(17, CoxPotions.OVERLOAD_WARNING_LEAD)
        assertEquals(2, CoxPotions.OVERLOAD_DAMAGE_INTERVAL)
        assertEquals(5, CoxPotions.OVERLOAD_DAMAGE_HITS)
        assertEquals(10, CoxPotions.OVERLOAD_DAMAGE_PER_HIT)
    }

    @Test
    fun `twisted and kodai also boost Defence`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/activity/cox/CoxPotions.kt").readText()
        assertTrue("Kind.TWISTED -> intArrayOf(Skills.RANGED, Skills.DEFENCE)" in src)
        assertTrue("Kind.KODAI -> intArrayOf(Skills.MAGIC, Skills.DEFENCE)" in src)
    }
}
