package gg.rsmod.plugins.content.npcs.definitions.undeads

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DROPS-OSRS-DIFF-REST2/25 (18-12): Ankou level 75 + 82 = OSRS 'Ankou#Regular' x/100, donor oldschooljs Ankou.ts (limit 100) +
 * OSRS Wiki dropsline 16-12 (Law rune 7/100, Left skull half 3/100). Clue scroll (hard) 1/512 = clue/npc-sources.json.
 */
class AnkouDropsOsrsTests {
    private fun main(file: String) =
        File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/undeads/$file").readText().replace("\r\n", "\n")
            .substringAfter("        main {").substringBefore("\n        }")

    private fun slots(block: String) = Regex("""slots = (\d+)""").findAll(block).sumOf { it.groupValues[1].toInt() }

    @Test
    fun `level 75 and 82 are the OSRS regular table`() {
        for (file in listOf("ankou_lvl_75.plugin.kts", "ankou_lvl_82.plugin.kts")) {
            val m = main(file)
            assertTrue("total(total = 100)" in m, file)
            assertEquals(100, slots(m), file)
            listOf(
                "obj(Items.DEATH_RUNE, quantity = 10, slots = 10)",
                "obj(Items.BLOOD_RUNE, quantity = 11, slots = 6)",
                "obj(Items.LAW_RUNE, quantity = 2, slots = 7)",
                "obj(Items.ADAMANT_ARROW, quantityRange = 5..14, slots = 4)",
                "obj(Items.BLOOD_RUNE, quantity = 5, slots = 3)",
                "table(Herbs.minorHerbTable, slots = 3)",
                "table(Seeds.uncommonSeedTable, slots = 1)",
                "obj(Items.PURE_ESSENCE_NOTED, quantity = 15, slots = 5)",
                "obj(Items.MITHRIL_ORE_NOTED, quantityRange = 3..7, slots = 2)",
                "obj(Items.LEFT_SKULL_HALF, quantity = 1, slots = 3)",
                "obj(Items.COINS_995, quantity = 8, slots = 33)",
                "obj(Items.COINS_995, quantityRange = 5..204, slots = 10)",
                "table(Gems.gemTable, slots = 2)",
                "nothing(slots = 4)",
            ).forEach { assertTrue(it in m, "$file: $it") }
            listOf("BATTLESTAFF", "WIZARD_HAT", "FIRE_RUNE", "FIRE_TALISMAN", "RUNE_ESSENCE", "STARVED_ANCIENT_EFFIGY", "CLUE_SCROLL")
                .forEach { assertFalse(it in m, "$file: $it") }
        }
    }

    @Test
    fun `level 86 swaps coins, robe and skull half for dark fishing bait`() {
        val m = main("ankou_lvl_86.plugin.kts").lines().filterNot { it.trim().startsWith("//") }.joinToString("\n")
        assertTrue("total(total = 100)" in m)
        assertEquals(100, slots(m))
        listOf(
            "obj(Items.DARK_FISHING_BAIT, quantity = 60, slots = 38)",
            "obj(Items.LAW_RUNE, quantity = 2, slots = 3)",
            "obj(Items.COINS_995, quantityRange = 5..204, slots = 10)",
            "nothing(slots = 7)",
        ).forEach { assertTrue(it in m, it) }
        listOf("BATTLESTAFF", "WIZARD_HAT", "FIRE_RUNE", "RUNE_ESSENCE", "BLACK_ROBE", "LEFT_SKULL_HALF", "CLUE_SCROLL", "quantity = 8,")
            .forEach { assertFalse(it in m, it) }
    }
}
