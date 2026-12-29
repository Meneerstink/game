package gg.rsmod.plugins.content.drops

import gg.rsmod.game.model.item.Item
import gg.rsmod.plugins.api.cfg.Items

/**
 * XP-DROPS-PER-BRACKET-2912 (owner 2026-12-29 "2 per kill, zoals DMM"; OSRS Wiki "Deadman: Reborn" / "Deadman: Apocalypse": "Dragons drop two
 * piles of bones on death"): every adult dragon leaves two of its own bones. A lava dragon "only drop[s] a single set", Vorkath already gives
 * two and baby dragons keep one, so none of those three is in here.
 */
object DragonBones {
    private val BONES = setOf(Items.DRAGON_BONES, Items.FROST_DRAGON_BONES)

    fun doubled(npcName: String): Boolean {
        val name = npcName.lowercase()
        return name == "elvarg" || (name.endsWith("dragon") && !name.startsWith("baby") && name != "lava dragon")
    }

    /** [tables] of one kill of [npcName] with the single bones of the always-table made two. */
    fun twoPerKill(npcName: String, tables: List<DropTable>): List<DropTable> {
        if (!doubled(npcName)) return tables
        return tables.map { table ->
            if (table.name != GUARANTEED_TABLE_NAME) return@map table
            table.copy(entries = table.entries.map { entry ->
                val drop = entry.drop
                if (drop is DropEntry.ItemDrop && drop.item.id in BONES && drop.item.amount == 1) entry.copy(drop = DropEntry.ItemDrop(Item(drop.item.id, 2)))
                else entry
            }.toTypedArray())
        }
    }
}
