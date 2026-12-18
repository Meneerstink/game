package gg.rsmod.plugins.content.npcs.definitions.undeads

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DROPS-OSRS-DIFF-REST2 (18-12): Zombie level 13 = oldschooljs Zombie.ts (members), level 24 = OSRS Wiki 'Zombie#Level 24'
 * members table (Coins 10 = 10/128, the Wiki 40/128 is the F2P line; Void zombie_armed_secondary 320 vs 1280 of 4096).
 */
class ZombieDropsOsrsTests {
    private fun main(file: String) =
        File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/undeads/$file").readText().replace("\r\n", "\n")
            .substringAfter("        main {").substringBefore("\n        }")

    private fun slots(block: String) = Regex("""slots = (\d+)""").findAll(block).sumOf { it.groupValues[1].toInt() }

    @Test
    fun `level 13 is the oldschooljs members table`() {
        val m = main("zombie_lvl_13.plugin.kts")
        assertTrue("total(total = 128)" in m)
        assertEquals(128, slots(m))
        listOf(
            "obj(Items.IRON_HATCHET, quantity = 1, slots = 1)",
            "obj(Items.STEEL_ARROW, quantity = 5, slots = 2)",
            "obj(Items.COINS_995, quantity = 10, slots = 11)",
            "obj(Items.FISHING_BAIT, quantity = 5, slots = 37)",
            "table(Herbs.minorHerbTable, slots = 25)",
            "nothing(slots = 8)",
        ).forEach { assertTrue(it in m, it) }
        listOf("BRONZE_KITESHIELD", "COSMIC_RUNE", "FIRE_RUNE").forEach { assertFalse(it in m, it) }
    }

    @Test
    fun `level 24 is the Wiki members table`() {
        val m = main("zombie_lvl_24.plugin.kts")
        assertTrue("total(total = 128)" in m)
        assertEquals(128, slots(m))
        listOf(
            "obj(Items.IRON_MACE, quantity = 1, slots = 3)",
            "obj(Items.IRON_DAGGER, quantity = 1, slots = 2)",
            "obj(Items.MITHRIL_ARROW, quantity = 1, slots = 3)",
            "table(Herbs.minorHerbTable, slots = 30)",
            "obj(Items.COINS_995, quantity = 10, slots = 10)",
            "obj(Items.COINS_995, quantity = 18, slots = 21)",
            "obj(Items.FISHING_BAIT, quantity = 7, slots = 26)",
            "obj(Items.TINDERBOX_590, quantity = 1, slots = 2)",
            "obj(Items.TIN_ORE, quantity = 1, slots = 1)",
            "table(Gems.gemTable, slots = 1)",
            "nothing(slots = 3)",
        ).forEach { assertTrue(it in m, it) }
        assertFalse("IRON_ARROW" in m)
    }
}
