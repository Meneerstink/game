package gg.rsmod.plugins.content.npcs.definitions.demons

import gg.rsmod.plugins.content.drops.DropTableBuilder
import gg.rsmod.plugins.content.drops.DropTableFactory
import gg.rsmod.plugins.content.drops.VoidDropTables

/**
 * Owner 2026-12-22 ("1 osrs ja"): tormented demons drop the OSRS table (`data/cfg/npcs/tormented-demon-drops.json`), for every cache
 * demon id 8349-8369. The Tormented synapse is rolled first (1/500), then the Burning claw (1/500 of the rest = the Wiki's
 * 499/250,000), then the main table of 51 - written as ONE table out of 12,750,000 slots, so
 * the 2x of a kill reaches the claw and the main lines too (XP-DROPS-PER-BRACKET-2912; nested they were rolled at 1x). Items we do not have keep their slots as nothing, see the JSON `excluded` block.
 * The elite clue (1/128) comes from ClueNpcSources. Replaces the Void table (RCV-012 B7, owner decision 6 of 2026-09-13).
 */
object TormentedDemonDrops {
    const val PATH = "./data/cfg/npcs/tormented-demon-drops.json"

    val NPC_IDS = (8349..8369).toList().toIntArray()

    fun tables(doc: VoidDropTables.Document): Map<Int, DropTableBuilder.() -> Unit> =
        NPC_IDS.associateWith { id ->
            val root = doc.npcs[id.toString()] ?: error("tormented-demon-drops.json has no table for npc $id")
            VoidDropTables.builder(doc, root)
        }

    fun register(doc: VoidDropTables.Document) {
        tables(doc).forEach { (id, table) -> DropTableFactory.register(table, id) }
    }
}
