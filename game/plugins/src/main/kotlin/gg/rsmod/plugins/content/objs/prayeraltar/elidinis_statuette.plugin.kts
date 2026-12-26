package gg.rsmod.plugins.content.objs.prayeraltar

import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.plugins.content.mechanics.poison.Poison
import gg.rsmod.plugins.content.mechanics.poison.Venom
import gg.rsmod.plugins.content.mechanics.prayer.Prayers

/*
 * AUDIT-2612: the Elidinis statuette of Nardah was an empty plinth (10389, varbit 1444 = Spirits of the Elid, not playable here), so the
 * medium Desert diary ("Pray at the Elidinis statuette in Nardah") could not be done by anyone. OSRS Wiki "Elidinis Statuette" (26-12-2026):
 * restores Hitpoints, Prayer and run energy and cures poison and venom; in Deadman Mode without the +7 Hitpoints.
 * ADAPTED: always in its place; no special attack energy (standing owner rule for healing pools: no special attack).
 */
val STATUETTE_TILE = Tile(3426, 2930)

on_world_init {
    world.getObject(STATUETTE_TILE, ObjectType.INTERACTABLE)?.let { world.remove(it) }
    world.spawn(DynamicObject(Objs.ELIDINIS_STATUETTE, 10, 0, STATUETTE_TILE))
}

on_obj_option(obj = Objs.ELIDINIS_STATUETTE, option = "pray-at") {
    if (!player.lock.canItemInteract()) return@on_obj_option
    player.queue {
        player.animate(Anims.ALTAR_PRAY)
        player.playSound(Sfx.PRAYER_RECHARGE)
        player.heal(9999)
        Prayers.rechargePrayerPoints(player)
        player.runEnergy = 100.0
        Poison.cure(player)
        Venom.cure(player, immunityTicks = 0, announce = false)
        player.filterableMessage("You feel refreshed after praying at the statuette.")
    }
}
