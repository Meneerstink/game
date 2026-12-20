package gg.rsmod.plugins.content.npcs.definitions.other

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** DROPS-OSRS-DIFF-REST2 (18-12): Kalphite Queen loot = OSRS Wiki 'Kalphite Queen' drop table. */
class KalphiteQueenDropsOsrsTests {
    private val src =
        File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/other/kalphite_queen.plugin.kts").readText().replace("\r\n", "\n")

    private fun block(name: String) = src.substringAfter(name).substringBefore("\n        }")

    private fun slots(block: String) = Regex("""slots = (\d+)""").findAll(block).sumOf { it.groupValues[1].toInt() }

    @Test
    fun `consumables are 9 lines of 1 in 9`() {
        val c = block("table(\"Consumables\") {")
        assertTrue("total(9)" in c)
        assertEquals(9, slots(c))
        listOf("DARK_CRAB, quantity = 2", "SUPER_COMBAT_POTION_2, quantity = 1", "SUPER_ANTIPOISON_2, quantity = 1").forEach { assertTrue(it in c, it) }
    }

    @Test
    fun `main table is the Wiki 126 with the rare drop table slot`() {
        val m = block("        main {")
        assertTrue("total(126)" in m)
        assertEquals(126, slots(m))
        assertTrue("obj(Items.RUNE_KNIFE_P_5667, quantity = 25, slots = 4)" in m)
        assertTrue("obj(Items.GRIMY_RANARR_NOTED, quantity = 25, slots = 2)" in m)
        assertTrue("obj(Items.WEAPON_POISON_NOTED_5941, quantity = 5, slots = 5)" in m)
        assertTrue("obj(Items.RUNE_BAR_NOTED, quantity = 3, slots = 5)" in m)
        assertTrue("table(Rare.rareTable, slots = 1)" in m)
        assertFalse("Gems.gemTable" in m)
        assertFalse("nothing(" in m)
    }

    @Test
    fun `tertiary has the jar of sand at 1 in 2000`() {
        val t = block("table(\"Tertiary\") {")
        assertTrue("total(10000)" in t)
        assertEquals(10000, slots(t) + Regex("""nothing\((\d+)\)""").find(t)!!.groupValues[1].toInt())
        assertTrue("obj(Items.JAR_OF_SAND, slots = 5)" in t)
    }
}
