package gg.rsmod.plugins.content.areas.yanille

import gg.rsmod.plugins.api.ext.giveOrDrop
import gg.rsmod.plugins.content.mechanics.poison.Poison

/**
 * The Sinister chest of the Yanille Agility dungeon (loc 377 at 2561,9507). Night run 26-12: the sinister key dropped, the chest did
 * nothing. Loot and poison: OSRS Wiki "Sinister chest" (herbs noted since 2014); messages, sounds and poison strength: Void SinisterChest.kt.
 */
val SINISTER_CHEST = 377
val SINISTER_CHEST_OPEN = 378 // the open form of the closed chests 375-377
val SINISTER_CHEST_TILE = Tile(2561, 9507, 0)

fun openSinisterChest(player: Player) {
    val chest = player.getInteractingGameObj()
    if (chest.tile != SINISTER_CHEST_TILE || !player.inventory.contains(Items.SINISTER_KEY)) {
        player.playSound(2402)
        player.message("This chest is locked.")
        return
    }
    player.lockingQueue {
        // The loot in the tick the key goes: a logout in between never costs the key (CON-XLOG-MATERIALEN).
        if (!player.inventory.remove(Items.SINISTER_KEY, 1).hasSucceeded()) return@lockingQueue
        player.animate(536)
        player.playSound(2419)
        player.message("You unlock the chest with your key...")
        SinisterChest.LOOT.forEach { giveOrDrop(player, Item(it)) }
        world.spawnTemporaryObject(DynamicObject(SINISTER_CHEST_OPEN, chest.type, chest.rot, chest.tile), 4, DynamicObject(chest))
        wait(1)
        player.playSound(52)
        player.message("A foul gas seeps from the chest.")
        player.message("You find a lot of herbs in the chest.")
        if (!Poison.isImmune(player)) Poison.poisonSeverity(player, SinisterChest.POISON_SEVERITY)
    }
}

on_obj_option(obj = SINISTER_CHEST, option = "Open") { openSinisterChest(player) }
on_item_on_obj(obj = SINISTER_CHEST, item = Items.SINISTER_KEY) { openSinisterChest(player) }
