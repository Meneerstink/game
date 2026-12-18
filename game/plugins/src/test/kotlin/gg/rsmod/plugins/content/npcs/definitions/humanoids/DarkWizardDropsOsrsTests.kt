package gg.rsmod.plugins.content.npcs.definitions.humanoids

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DROPS-OSRS-DIFF-REST2 (18-12): Dark wizard level 7 and 20 loot = OSRS Wiki 'Dark wizard' tables (x/128, here x8 of 1024). */
class DarkWizardDropsOsrsTests {
    private fun main(file: String) =
        File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/humanoids/$file.plugin.kts").readText().replace("\r\n", "\n")
            .substringAfter("        main {").substringBefore("\n        }")

    private fun slots(block: String) =
        Regex("""slots = (\d+)""").findAll(block).sumOf { it.groupValues[1].toInt() }

    @Test
    fun `level 7 is the Wiki table`() {
        val m = main("dark_wizard_lvl_7")
        assertEquals(1024, slots(m))
        assertTrue("obj(Items.STAFF, slots = 64)" in m)
        assertTrue("obj(Items.WIZARD_HAT_1017, slots = 48)" in m)
        assertTrue("obj(Items.CHAOS_RUNE, quantity = 5, slots = 48)" in m)
        assertTrue("obj(Items.COINS_995, quantity = 4, slots = 56)" in m)
        assertTrue("obj(Items.WATER_TALISMAN, slots = 8)" in m)
        assertTrue("obj(Items.ENERGY_POTION_2, slots = 128)" in m)
        assertTrue("obj(Items.ENERGY_POTION_4, slots = 24)" in m)
        assertFalse("quantity = 29" in m)
        assertFalse("obj(Items.CHAOS_RUNE, quantity = 2" in m)
        assertFalse("obj(Items.NATURE_RUNE, quantity = 2" in m)
    }

    @Test
    fun `level 20 is the Wiki table`() {
        val m = main("dark_wizard_lvl_20")
        assertEquals(1024, slots(m))
        assertTrue("obj(Items.STAFF, slots = 32)" in m)
        assertTrue("obj(Items.CHAOS_RUNE, quantity = 4, slots = 48)" in m)
        assertTrue("obj(Items.COINS_995, quantity = 4, slots = 72)" in m)
        assertTrue("obj(Items.FIRE_TALISMAN, slots = 16)" in m)
        assertTrue("obj(Items.ENERGY_POTION_3, slots = 128)" in m)
        assertFalse("quantity = 29" in m)
    }
}
