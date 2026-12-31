package gg.rsmod.plugins.content.areas.asgarnia

import gg.rsmod.plugins.content.combat.isAttacking

fun anger(monks: List<Npc>, thief: Player) =
    monks.filter { !it.isAttacking() }.forEach { monk ->
        monk.forceChat("Hands off Zamorak's wine!")
        monk.attack(thief)
    }

// By hand: refused while a monk lives. Telekinetic Grab gets the wine, and then they come (below).
set_ground_item_condition_with_method(Items.WINE_OF_ZAMORAK) { telekinetic ->
    val monks = if (telekinetic) emptyList() else ZamorakWine.guardsOf(player, player.getInteractingGroundItem().tile)
    anger(monks, player)
    monks.isEmpty()
}

on_global_item_pickup {
    val wine = player.getInteractingGroundItem()
    if (ZamorakWine.isSpawn(wine.item, wine.tile)) {
        anger(ZamorakWine.guardsOf(player, wine.tile), player)
        player.hit(ZamorakWine.damage(player.skills.getMaxLevel(Skills.CONSTITUTION)))
    }
}
