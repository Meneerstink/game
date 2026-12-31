package gg.rsmod.plugins.content.items

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.attr.INTERACTING_ITEM_SLOT
import java.io.File

/*
 * "Empty" on every container item the 667 cache offers it on (unfinished potions, weapon poison, jugs, bowls, buckets, cups, pots...):
 * one shared handler over one table, `data/cfg/item_empty.tsv` (item -> emptied item, the 667 Void donor's per-item `empty` keys).
 * The census (item_option_census.csv) listed 358 unbound "Empty" options; this covers every one with a sourced target. Messages are
 * Void's (content/skill/cooking/Empty.kt). Bound late, and only where no plugin already handles the option, so a special Empty (rune
 * pouch, ectophial, ...) always wins.
 */
val EMPTY_TABLE_PATH = "./data/cfg/item_empty.tsv"

// N11 (2026-10-31): burnt bowls and pies name the option "Empty Bowl" / "Empty Dish" (Burnt stew, curry, gnomebowl, pie); batta "Empty Tin", crunchies "Empty Tray" (OSRS Wiki Burnt batta / crunchies).
val EMPTY_OPTIONS = listOf("Empty", "Empty Bowl", "Empty Dish", "Empty Tin", "Empty Tray")

val EMPTIED: Map<Int, Int> =
    File(EMPTY_TABLE_PATH).takeIf { it.exists() }?.readLines().orEmpty()
        .filter { it.isNotBlank() && !it.startsWith("#") }
        .associate { line -> line.split('\t').let { it[0].toInt() to it[1].toInt() } }

on_world_init_late {
    EMPTIED.forEach { (full, empty) ->
        val def = world.definitions.getNullable(ItemDef::class.java, full) ?: return@forEach
        val index = def.inventoryMenu.indexOfFirst { option -> EMPTY_OPTIONS.any { it.equals(option, ignoreCase = true) } }
        if (index < 0 || world.plugins.hasItemOption(full, index + 1)) return@forEach
        on_item_option(item = full, option = def.inventoryMenu[index]!!) {
            val slot = player.attr[INTERACTING_ITEM_SLOT] ?: return@on_item_option
            if (player.inventory[slot]?.id != full) return@on_item_option
            player.inventory.remove(full, 1, beginSlot = slot)
            player.inventory.add(empty, 1, beginSlot = slot)
            player.playSound(Sfx.LIQUID) // SPELER-20261225-24: emptying was silent
            val name = def.name
            if (name.startsWith("Bucket of", ignoreCase = true)) {
                player.message("You empty the contents of the bucket on the floor.")
            } else {
                player.filterableMessage("You empty the ${name.substringBefore(" (").lowercase()}.")
            }
        }
    }
}
