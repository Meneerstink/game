package gg.rsmod.plugins.content.items.effigies

import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * SPELER-20261219-9 (eigenaar 20-12 'Weghalen'): the 667 Ancient effigies (18778-18782, no OSRS item) no longer drop
 * anywhere and are not in the (OSRS-exact) skill guide. The OSRS revenant "ancient effigy" emblem is a different item.
 */
class EffigiesWegTests {
    private val defs = File("src/main/kotlin/gg/rsmod/plugins/content/npcs/definitions")

    @Test
    fun `no npc drop table gives a Starved ancient effigy`() {
        val hits = defs.walkTopDown().filter { it.isFile && it.name.endsWith(".kts") }
            .filter { "STARVED_ANCIENT_EFFIGY" in it.readText() }.map { it.name }.toList()
        assertTrue(hits.isEmpty(), "effigy drops: $hits")
    }

    @Test
    fun `tormented demon drops have no effigy`() {
        val td = File("../../data/cfg/npcs/tormented-demon-drops.json").readText()
        assertTrue("18778" !in td && "effigy" !in td.lowercase())
    }

    @Test
    fun `skill guide has no effigy rows`() {
        val dir = File("../src/main/resources/skillguide")
        for (n in listOf("osrs_exact.tsv", "osrs_rows.tsv")) {
            val t = File(dir, n).readText().lowercase()
            assertTrue("effig" !in t && "\t18778\t" !in t, n)
        }
    }
}
