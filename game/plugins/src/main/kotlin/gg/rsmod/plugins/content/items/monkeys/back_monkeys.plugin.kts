package gg.rsmod.plugins.content.items.monkeys

import gg.rsmod.plugins.content.skills.agility.LapCounter

/* AAPJES-2912: the options of the OSRS item: Transform (another one of the six), Lap-count (Ape Atoll Agility Course) and Release. */
BackMonkeys.ALL.forEach { monkey ->
    val options = world.definitions.getNullable(gg.rsmod.game.fs.def.ItemDef::class.java, monkey.item)?.inventoryMenu.orEmpty().filterNotNull().map { it.lowercase() }
    if ("transform" in options) {
        on_item_option(item = monkey.item, option = "transform") {
            val slot = player.getInteractingItemSlot()
            player.queue {
                val others = BackMonkeys.others(monkey.item)
                val choice = options(*others.map { it.name }.toTypedArray(), title = "Which monkey should it become?")
                val next = others.getOrNull(choice - 1) ?: return@queue
                // Still there after the question: only then one goes and one comes.
                if (player.inventory[slot]?.id == monkey.item && player.inventory.remove(item = monkey.item, beginSlot = slot).hasSucceeded()) {
                    player.inventory.add(item = next.item, beginSlot = slot)
                }
            }
        }
    }
    if ("lap-count" in options) {
        on_item_option(item = monkey.item, option = "lap-count") {
            val laps = LapCounter.laps(player, "lap:ape atoll")
            player.message("Your Ape Atoll Agility lap count is: <col=ff0000>${"%,d".format(java.util.Locale.US, laps)}</col>.")
        }
    }
    if ("release" in options) {
        on_item_option(item = monkey.item, option = "release") {
            val slot = player.getInteractingItemSlot()
            player.queue {
                if (options("Yes, let it go.", "No, keep it.", title = "Release your ${monkey.name}? It won't come back.") != 1) return@queue
                if (player.inventory[slot]?.id == monkey.item && player.inventory.remove(item = monkey.item, beginSlot = slot).hasSucceeded()) player.message("You let your ${monkey.name} go.")
            }
        }
    }
}
