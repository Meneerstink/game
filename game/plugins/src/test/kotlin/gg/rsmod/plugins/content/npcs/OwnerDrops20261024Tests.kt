package gg.rsmod.plugins.content.npcs

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Owner 2026-10-24 (chat): Nex drops the Zaryte crossbow whole (N269, the OSRS Nihil horn's 1/258), the WildyWyrm no Statius's
 * equipment but ordinary boss loot (N270), the Glacor none of the 2011 Ragefire / Steadfast / Glaiven boots (N271).
 * The Drop Viewer and the Collection Log read these same tables, so they follow by themselves.
 */
class OwnerDrops20261024Tests {
    private fun plugin(path: String) = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/$path").readText()

    /** The slots of one `main { total(N) ... }` table: every `slots = n` and the `nothing(n)` tail. */
    private fun mainSlots(text: String): Pair<Int, Int> {
        val main = text.substring(text.indexOf("main {"))
        val total = Regex("total\\((\\d+)\\)").find(main)!!.groupValues[1].toInt()
        val used = Regex("slots = (\\d+)").findAll(main).sumOf { it.groupValues[1].toInt() } +
            Regex("nothing\\((\\d+)\\)").findAll(main).sumOf { it.groupValues[1].toInt() }
        return total to used
    }

    @Test
    fun `Nex drops the Zaryte crossbow whole at the Nihil horn rate and the OSRS uniques`() {
        val nex = plugin("godwars/nex.plugin.kts")
        // AUDIT-2612 (owner 26-12: all drops as in OSRS): 1/516 hilt, 1/258 horn (= the whole crossbow) and Torva, 1/172 vambraces.
        val uniques = nex.substringAfter("table(\"Uniques\") {").substringBefore("\n        }")
        assertTrue("total(516)" in uniques)
        listOf("ANCIENT_HILT" to 1, "ZARYTE_CROSSBOW" to 2, "TORVA_FULL_HELM" to 2, "TORVA_PLATEBODY" to 2, "TORVA_PLATELEGS" to 2, "ZARYTE_VAMBRACES" to 3)
            .forEach { (item, slots) -> assertTrue("obj(Items.$item, slots = $slots)" in uniques, "$item $slots/516") }
        val filled = Regex("slots = (\\d+)").findAll(uniques).sumOf { it.groupValues[1].toInt() } + Regex("nothing\\((\\d+)\\)").find(uniques)!!.groupValues[1].toInt()
        assertEquals(516, filled)
        // N293 (owner 2026-10-24): the Zaryte bow is out of the game - Nex no longer drops it.
        assertTrue("Items.ZARYTE_BOW" !in nex, "no Zaryte bow")
    }

    @Test
    fun `the WildyWyrm drops no Statius's equipment, big bones every kill and a full boss table`() {
        val wyrm = plugin("other/wildywyrm_drops.plugin.kts")
        assertFalse(Regex("Items\\.(CORRUPT_)?STATIUS").containsMatchIn(wyrm), "no Statius's piece")
        assertTrue("guaranteed { obj(Items.BIG_BONES) }" in wyrm)
        assertTrue("Rare.rareTable" in wyrm)
        val (total, used) = mainSlots(wyrm)
        assertEquals(total, used, "every slot of the roll is declared")
    }

    @Test
    fun `the Glacor drops none of the 2011 boots and its roll stays 512`() {
        val glacor = plugin("other/glacor.plugin.kts")
        assertFalse(Regex("obj\\(Items\\.(RAGEFIRE|STEADFAST|GLAIVEN)_BOOTS").containsMatchIn(glacor))
        val (total, used) = mainSlots(glacor)
        assertEquals(512, total)
        // The boots' 3 slots joined the "nothing" tail: the other rows keep their rate (the table never filled all 512).
        assertEquals(472, used)
    }
}
