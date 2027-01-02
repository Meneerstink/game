package gg.rsmod.plugins.content.items.combine

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.game.model.entity.Player

fun make(player: Player, recipe: HandRecipes.Recipe) {
    val product = world.definitions.get(ItemDef::class.java, recipe.product)
    val low = recipe.skills.firstOrNull { player.skills.getCurrentLevel(it) < recipe.level }
    if (low != null) {
        player.message("You need a ${Skills.getSkillName(world, low)} level of ${recipe.level} to do that.")
        return
    }
    val missing = recipe.uses.filter { !player.inventory.contains(it) }
    if (missing.isNotEmpty()) {
        player.message("You also need ${missing.joinToString(" and ") { "the " + world.definitions.get(ItemDef::class.java, it).name.lowercase() }}.")
        return
    }
    // The product takes the place of what is spent; a stack or a jar that comes back can need one place more.
    val stays = recipe.uses.count { player.inventory.getItemCount(it) > 1 && world.definitions.get(ItemDef::class.java, it).stackable }
    val places = (if (!product.stackable) recipe.amount else if (player.inventory.contains(recipe.product)) 0 else 1) + (if (recipe.back != -1) 1 else 0)
    if (places - (recipe.uses.size - stays) > player.inventory.freeSlotCount) {
        player.message("You don't have enough inventory space.")
        return
    }
    if (product.stackable && player.inventory.getItemCount(recipe.product) > Int.MAX_VALUE - recipe.amount) return
    if (recipe.uses.any { !player.inventory.remove(it).hasSucceeded() }) return
    player.inventory.add(recipe.product, recipe.amount)
    if (recipe.back != -1) player.inventory.add(recipe.back)
    if (recipe.xp > 0.0) recipe.skills.forEach { player.addXp(it, recipe.xp) }
    player.filterableMessage("You make ${product.name.lowercase()}.")
}

HandRecipes.ALL.forEach { recipe ->
    recipe.pairs.forEach { (first, second) -> on_item_on_item(item1 = first, item2 = second) { make(player, recipe) } }
}
