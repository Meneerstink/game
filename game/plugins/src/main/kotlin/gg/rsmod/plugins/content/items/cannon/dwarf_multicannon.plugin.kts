package gg.rsmod.plugins.content.items.cannon

import gg.rsmod.plugins.content.items.cannon.DwarfMultiCannon as Cannon

/*
 * SPELER-20261219-4: Dwarf multicannon (donors and rules: DwarfMultiCannon.kt). Set-up on the cannon base builds it in 4 stages
 * of 2 ticks; Fire loads + fires, Pick-up, cannonballs on the cannon load it, Nulodion "Replace-cannon" gives a lost one back.
 */

on_item_option(item = Items.CANNON_BASE, option = "set-up") {
    val refusal = Cannon.placementRefusal(player)
    if (refusal != null) {
        player.message(refusal)
        return@on_item_option
    }
    val sw = player.tile.transform(-1, -1)
    player.queue {
        for (stage in 0..3) {
            if (!Cannon.placeStage(player, stage, sw)) break
            if (stage < 3) wait(2)
        }
    }
}

Cannon.OBJECTS.forEach { id ->
    if (id == Cannon.CANNON_OBJ) return@forEach
    on_obj_option(obj = id, option = "pick-up") {
        val obj = player.getInteractingGameObj()
        val cannon = Cannon.ownerOf(obj)
        if (cannon == null || cannon.owner !== player) {
            player.message("This is not your cannon.")
            return@on_obj_option
        }
        Cannon.pickUp(player, cannon)
    }
}

on_obj_option(obj = Cannon.CANNON_OBJ, option = "fire") {
    val obj = player.getInteractingGameObj()
    val cannon = Cannon.ownerOf(obj)
    if (cannon == null || cannon.owner !== player) {
        player.message("This is not your cannon.")
        return@on_obj_option
    }
    Cannon.fire(player, cannon)
}

on_obj_option(obj = Cannon.CANNON_OBJ, option = "pick-up") {
    val obj = player.getInteractingGameObj()
    val cannon = Cannon.ownerOf(obj)
    if (cannon == null || cannon.owner !== player) {
        player.message("This is not your cannon.")
        return@on_obj_option
    }
    Cannon.pickUp(player, cannon)
}

on_item_on_obj(obj = Cannon.CANNON_OBJ, item = Cannon.CANNONBALL) {
    val obj = player.getInteractingGameObj()
    val cannon = Cannon.ownerOf(obj)
    if (cannon == null || cannon.owner !== player) {
        player.message("This is not your cannon.")
        return@on_item_on_obj
    }
    if (Cannon.load(player, cannon) == 0 && cannon.balls >= Cannon.MAX_BALLS) player.message("Your cannon is already full.")
}

on_timer(Cannon.TICK) {
    Cannon.tick(player)
}

on_logout {
    Cannon.lose(player)
}

on_login {
    if ((player.attr[Cannon.LOST] ?: 0) > 0) {
        player.message("<col=ff0000>Your dwarf multicannon has decayed! Speak with Nulodion to retrieve it.")
    }
}

on_npc_option(npc = Npcs.NULODION, option = "replace-cannon") {
    Cannon.replace(player)
}
