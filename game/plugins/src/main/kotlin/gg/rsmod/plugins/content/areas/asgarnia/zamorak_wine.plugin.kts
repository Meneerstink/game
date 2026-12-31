package gg.rsmod.plugins.content.areas.asgarnia

import gg.rsmod.plugins.content.combat.isAttacking

set_ground_item_condition_with_method(Items.WINE_OF_ZAMORAK) { telekinetic ->
    val wine = player.getInteractingGroundItem()
    ZamorakWine.mayTake(player, wine.tile, telekinetic) { monk ->
        if (!monk.isAttacking()) {
            monk.forceChat("Hands off Zamorak's wine!")
            monk.attack(player)
        }
    }
}

on_global_item_pickup {
    val wine = player.getInteractingGroundItem()
    if (ZamorakWine.isSpawn(wine.item, wine.tile)) player.hit(ZamorakWine.damage(player.skills.getMaxLevel(Skills.CONSTITUTION)))
}
