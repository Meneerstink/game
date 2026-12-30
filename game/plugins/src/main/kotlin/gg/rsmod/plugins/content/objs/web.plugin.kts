package gg.rsmod.plugins.content.objs

import gg.rsmod.game.fs.def.ItemDef
import gg.rsmod.plugins.api.BonusSlot

/** The best chance of what [player] holds and carries (OSRS Wiki "Web": a blade works from the inventory too); 0 = nothing that cuts. */
fun webChance(player: Player): Int {
    val knife = if (player.inventory.contains(Items.KNIFE)) WebSlash.KNIFE else 0
    val carried = player.inventory.rawItems.mapNotNull { it?.id } + listOfNotNull(player.getEquipment(EquipmentType.WEAPON)?.id)
    val blades = carried.distinct().maxOfOrNull { id ->
        val def = world.definitions.get(ItemDef::class.java, id)
        when {
            id in 25480..25483 -> 100 // the Wilderness swords (OSRS Wiki)
            def.weaponType <= 0 -> 0
            else -> WeaponType.values().firstOrNull { it.id == def.weaponType }?.let { WebSlash.weaponChance(it, def.bonuses[BonusSlot.ATTACK_SLASH.id]) } ?: 0
        }
    } ?: 0
    return maxOf(knife, blades)
}

fun slashWeb(
    player: Player,
    obj: GameObject,
) {
    val chance = webChance(player)
    if (chance == 0) {
        player.message("Only a sharp blade can cut through this sticky web.")
        return
    }
    player.animate(Anims.ATTACK_SLASH)
    if (world.random(99) < chance) {
        world.spawnTemporaryObject(DynamicObject(Objs.SLASHED_WEB, obj.type, obj.rot, obj.tile), 100, obj)
        player.message("You slash the web apart.")
    } else {
        player.message("You fail to cut through it.")
    }
}

/** Handles the Varrock sewers spiderweb **/
on_obj_option(obj = Objs.SPIDERWEB, option = "pass") {
    val obj = player.getInteractingGameObj()
    if (obj.isSpawned(world)) {
        player.faceTile(obj.tile)
        slashWeb(player, obj)
    }
}

/** Handles the Varrock sewers spiderweb **/
on_item_on_obj(obj = Objs.SPIDERWEB, item = Items.KNIFE) {
    val obj = player.getInteractingGameObj()
    if (obj.isSpawned(world)) {
        player.faceTile(obj.tile)
        slashWeb(player, obj)
    }
}

/** The common web, the two of the Forthos Dungeon (DONOR-2312-KOUREND-MONSTERS) and the one of the Wilderness import (AUDIT-2612). */
intArrayOf(Objs.WEB, 71898, 72006, 63218).forEach { web ->
    on_obj_option(obj = web, option = "slash") {
        val obj = player.getInteractingGameObj()
        if (obj.isSpawned(world)) {
            player.faceTile(obj.tile)
            slashWeb(player, obj)
        }
    }

    on_item_on_obj(obj = web, item = Items.KNIFE) {
        val obj = player.getInteractingGameObj()
        if (obj.isSpawned(world)) {
            player.faceTile(obj.tile)
            slashWeb(player, obj)
        }
    }
}
