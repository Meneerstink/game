package gg.rsmod.plugins.content.items.combine

import gg.rsmod.game.fs.def.ItemDef

HandRecipes.ALL.forEach { recipe ->
    on_item_on_item(item1 = recipe.first, item2 = recipe.second) {
        if (recipe.skill != -1 && player.skills.getCurrentLevel(recipe.skill) < recipe.level) {
            player.message("You need a ${Skills.getSkillName(world, recipe.skill)} level of ${recipe.level} to do that.")
            return@on_item_on_item
        }
        if (recipe.uses.any { !player.inventory.contains(it) }) return@on_item_on_item
        // The product takes the place of what is spent; a stack or a jar that comes back can need one place more.
        val places = listOfNotNull(recipe.product, recipe.back.takeIf { it != -1 })
        val stays = recipe.uses.count { player.inventory.getItemCount(it) > 1 && world.definitions.get(ItemDef::class.java, it).stackable }
        val needed = places.sumOf { item -> if (world.definitions.get(ItemDef::class.java, item).stackable) 1 else if (item == recipe.product) recipe.amount else 1 }
        if (needed - (recipe.uses.size - stays) > player.inventory.freeSlotCount) {
            player.message("You don't have enough inventory space.")
            return@on_item_on_item
        }
        if (recipe.uses.any { !player.inventory.remove(it).hasSucceeded() }) return@on_item_on_item
        player.inventory.add(recipe.product, recipe.amount)
        if (recipe.back != -1) player.inventory.add(recipe.back)
        if (recipe.xp > 0.0) player.addXp(recipe.skill, recipe.xp)
        player.filterableMessage("You make ${world.definitions.get(ItemDef::class.java, recipe.product).name.lowercase()}.")
    }
}
