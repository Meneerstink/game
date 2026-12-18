package gg.rsmod.plugins.content.npcs.definitions.other

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.drops.AbyssalPouchDrop
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** DROPS-OSRS-DIFF-REST2/53 (18-12): Abyssal guardian/walker/leech loot = OSRS Wiki drop tables. */
class AbyssalCreatureDropsOsrsTests {
    private val dir = "src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions/other/"

    private fun main(npc: String) =
        File("$dir$npc.plugin.kts").readText().replace("\r\n", "\n").substringAfter("        main {").substringBefore("\n        }")

    private fun src(npc: String) = File("$dir$npc.plugin.kts").readText()

    private fun slots(block: String) =
        Regex("""slots = (\d+)""").findAll(block).sumOf { it.groupValues[1].toInt() } +
            Regex("""nothing\((\d+)\)""").findAll(block).sumOf { it.groupValues[1].toInt() }

    @Test
    fun `main tables are the Wiki 256 without pouches, law talisman, pizza or charms`() {
        for (npc in listOf("abyssal_guardian", "abyssal_walker", "abyssal_leech")) {
            val main = main(npc)
            assertTrue("total(256)" in main, npc)
            assertEquals(256, slots(main), npc)
            assertTrue("obj(Items.COSMIC_TALISMAN, slots = 2)" in main, npc)
            assertTrue("obj(Items.CHAOS_TALISMAN, slots = 2)" in main, npc)
            assertTrue("obj(Items.BODY_TALISMAN, slots = 5)" in main, npc)
            assertTrue("obj(Items.PURE_ESSENCE_NOTED, quantity = 1, slots = 36)" in main, npc)
            assertTrue("obj(Items.PURE_ESSENCE, slots = 34)" in main, npc)
            assertTrue("obj(Items.PURE_ESSENCE_NOTED, quantity = 15, slots = 4)" in main, npc)
            assertTrue("obj(Items.CLUE_SCROLL_MEDIUM, quantity = 1, slots = 1)" in main, npc)
            listOf("LAW_TALISMAN", "PLAIN_PIZZA", "POUCH", "ABYSSAL_CHARM", "quantity = 25").forEach { assertFalse(it in main, "$npc $it") }
        }
    }

    @Test
    fun `pouch roll is 1 in 8, 1 in 5 and 1 in 42`() {
        assertTrue("pouchRoll(8)" in src("abyssal_guardian"))
        assertTrue("pouchRoll(5)" in src("abyssal_walker"))
        assertTrue("pouchRoll(42)" in src("abyssal_leech"))
    }

    @Test
    fun `the pouch is the smallest one not owned, degraded counts, none when all owned`() {
        assertEquals(Items.SMALL_POUCH, AbyssalPouchDrop.next { false })
        assertEquals(Items.MEDIUM_POUCH, AbyssalPouchDrop.next { it == Items.SMALL_POUCH })
        assertEquals(Items.LARGE_POUCH, AbyssalPouchDrop.next { it == Items.SMALL_POUCH || it == Items.MEDIUM_POUCH_5511 })
        // Owning a larger pouch does not skip a smaller missing one.
        assertEquals(Items.SMALL_POUCH, AbyssalPouchDrop.next { it == Items.GIANT_POUCH })
        val all = setOf(Items.SMALL_POUCH, Items.MEDIUM_POUCH, Items.LARGE_POUCH_5513, Items.GIANT_POUCH_5515)
        assertNull(AbyssalPouchDrop.next { it in all })
    }
}
