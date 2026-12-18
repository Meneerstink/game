package gg.rsmod.plugins.content.npcs.definitions.critters

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DROPS-OSRS-DIFF-REST2 (18-12): Cave crawler loot = OSRS Wiki 'Cave crawler' (x/128). */
class CaveCrawlerDropsOsrsTests {
    private val main =
        File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/critters/cave_crawler_lvl_23.plugin.kts").readText().replace("\r\n", "\n")
            .substringAfter("        main {").substringBefore("\n        }")

    @Test
    fun `main table is the Wiki 128`() {
        assertEquals(128, Regex("""slots = (\d+)""").findAll(main).sumOf { it.groupValues[1].toInt() })
        assertTrue("obj(Items.ENERGY_POTION_3, slots = 13)" in main)
        assertTrue("obj(Items.ENERGY_POTION_4, slots = 5)" in main)
        assertTrue("obj(Items.VIAL_OF_WATER, slots = 3)" in main)
        assertTrue("obj(Items.EARTH_RUNE, quantity = 9, slots = 2)" in main)
        assertTrue("table(Herbs.minorHerbTable, slots = 23)" in main)
        assertFalse("quantity = 3, slots = 5)" in main)
        assertFalse("quantity = 8, slots = 3)" in main)
    }
}
