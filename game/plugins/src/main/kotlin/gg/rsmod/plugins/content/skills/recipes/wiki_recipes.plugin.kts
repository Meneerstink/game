package gg.rsmod.plugins.content.skills.recipes

import gg.rsmod.game.fs.def.ItemDef

// AUDIT-2612: see WikiRecipes. One set is made at once; with more in the bag (or a choice) the make window opens.
fun nameOf(id: Int): String = world.definitions.getNullable(ItemDef::class.java, id)?.name ?: "item"

WikiRecipes.BY_PAIR.forEach { (pair, recipes) ->
    on_item_on_item(item1 = pair.first, item2 = pair.second) {
        val ready = recipes.filter { WikiRecipes.refusal(player, it, ::nameOf) == null }
        if (ready.isEmpty()) {
            WikiRecipes.refusal(player, recipes.first(), ::nameOf)?.let { player.message(it) }
            return@on_item_on_item
        }
        val most = ready.maxOf { WikiRecipes.sets(player, it) }
        if (ready.size == 1 && most == 1) {
            player.queue(TaskPriority.WEAK) { WikiRecipes.make(this, ready.first(), 1, ::nameOf) }
            return@on_item_on_item
        }
        player.queue {
            produceItemBox(*ready.map { it.result }.toIntArray(), maxItems = most) { item, amount ->
                ready.firstOrNull { it.result == item }?.let { recipe -> queue(TaskPriority.WEAK) { WikiRecipes.make(this, recipe, amount, ::nameOf) } }
            }
        }
    }
}
