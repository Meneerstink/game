package gg.rsmod.plugins.content.skills.fletching

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.skills.fletching.crossbows.CrossbowData
import gg.rsmod.plugins.content.skills.fletching.feathering.FeatheringData
import gg.rsmod.plugins.content.skills.fletching.tippedbolts.TippedBoltData
import gg.rsmod.plugins.content.skills.fletching.whittling.LogData
import gg.rsmod.plugins.content.skills.fletching.whittling.WhittleItem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * DONORS-HERCONTROLE-ALLES-1712: fletching naast friendscape FletchingTables.kt (OSRS Wiki recipe bucket) en
 * Zenyte FletchingDefinitions.java gelegd.
 */
class FletchingDonorValuesTests {
    @Test
    fun `attaching limbs gives twice the stringing xp (Zenyte FletchingDefinitions 258-272)`() {
        val expected =
            mapOf(
                CrossbowData.BRONZE to 12.0,
                CrossbowData.BLURITE to 32.0,
                CrossbowData.IRON to 44.0,
                CrossbowData.STEEL to 54.0,
                CrossbowData.MITHRIL to 64.0,
                CrossbowData.ADAMANT to 82.0,
                CrossbowData.RUNITE to 100.0,
                CrossbowData.DRAGON to 135.0,
            )
        expected.forEach { (tier, xp) -> assertEquals(xp, tier.assembleExperience, tier.name) }
        assertEquals(54, CrossbowData.MITHRIL.stringLevelRequirement)
        assertEquals(32.0, CrossbowData.MITHRIL.stringExperience)
    }

    @Test
    fun `bronze darts need 10 and flighted ogre arrows need 5 fletching`() {
        assertEquals(10, FeatheringData.BRONZE_DART.levelRequirement)
        assertEquals(5, FeatheringData.FLIGHTED_OGRE_ARROW.levelRequirement)
    }

    @Test
    fun `emerald bolts are mithril bolts plus emerald tips at 58 for 5_5 xp`() {
        val emerald = TippedBoltData.EMERALD
        assertEquals(Items.MITHRIL_BOLTS, emerald.plainBolt)
        assertEquals(Items.EMERALD_BOLT_TIPS, emerald.tip)
        assertEquals(Items.EMERALD_BOLTS, emerald.product)
        assertEquals(58, emerald.levelRequirement)
        assertEquals(5.5, emerald.experience)
    }

    @Test
    fun `every log tier cuts OSRS arrow shafts and normal logs cut javelin shafts`() {
        fun shaft(log: Int) = LogData.logDefinitions[log]!![Items.ARROW_SHAFT]!!
        val expected =
            mapOf(
                Items.LOGS to Triple(15, 1, 5.0),
                Items.OAK_LOGS to Triple(30, 15, 10.0),
                Items.WILLOW_LOGS to Triple(45, 30, 15.0),
                Items.MAPLE_LOGS to Triple(60, 45, 20.0),
                Items.YEW_LOGS to Triple(75, 60, 25.0),
                Items.MAGIC_LOGS to Triple(90, 75, 30.0),
                gg.rsmod.plugins.content.areas.kourend.KourendItems.REDWOOD_LOGS to Triple(105, 90, 35.0),
            )
        expected.forEach { (log, v) ->
            val s = shaft(log)
            assertEquals(v, Triple(s.amount, s.levelRequirement, s.experience), "log $log")
        }
        val jav = LogData.logDefinitions[Items.LOGS]!![Items.JAVELIN_SHAFT]
        assertEquals(WhittleItem.JAVELIN_SHAFT_15, jav)
        assertEquals(15, jav!!.amount)
        assertEquals(3, jav.levelRequirement)
        assertEquals(5.0, jav.experience)
        assertTrue(LogData.values.all { log -> log.products.map { it.product }.toSet().size == log.products.size })
    }
}
