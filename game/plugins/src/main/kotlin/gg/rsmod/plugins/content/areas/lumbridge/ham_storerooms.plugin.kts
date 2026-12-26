package gg.rsmod.plugins.content.areas.lumbridge

import gg.rsmod.plugins.api.ext.giveOrDrop
import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing

// See [HamStorerooms].
fun setStoreroomTrapdoor(player: Player, state: Int) {
    val varbit = player.world.definitions.get(ObjectDef::class.java, HamStorerooms.TRAPDOOR_MULTILOC).varbit
    if (varbit != -1) player.setVarbit(varbit, state)
}

on_login { setStoreroomTrapdoor(player, 1) }

on_obj_option(obj = HamStorerooms.TRAPDOOR_HIDDEN, option = "open") { player.message("This trapdoor seems totally locked.") }

on_obj_option(obj = HamStorerooms.TRAPDOOR_HIDDEN, option = "pick-lock") {
    player.queue {
        player.animate(827)
        player.message("You attempt to pick the lock on the trap door.")
        wait(2)
        if (player.world.random(255) >= (if (player.inventory.contains(Items.LOCKPICK)) 247 else 190)) {
            player.message("You fail to pick the lock - your fingers get numb from fumbling with the lock.")
            return@queue
        }
        player.message("You pick the lock on the trap door.")
        setStoreroomTrapdoor(player, 2)
    }
}

on_obj_option(obj = HamStorerooms.TRAPDOOR_OPEN, option = "climb-down") {
    player.lockingQueue {
        player.animate(827)
        wait(1)
        setStoreroomTrapdoor(player, 1)
        player.moveTo(HamStorerooms.LANDING)
    }
}

on_obj_option(obj = HamStorerooms.CRACK, option = "squeeze-through") {
    val crack = player.getInteractingGameObj()
    player.lockingQueue { DoorCrossing.cross(this, player, crack) }
}

fun openSmallChest(player: Player) {
    val chest = player.getInteractingGameObj()
    val key = HamStorerooms.KEYS[chest.tile]
    if (key == null || !player.inventory.contains(key)) {
        player.playSound(2402)
        player.message("This chest is locked.")
        return
    }
    player.lockingQueue {
        // Key and loot in one tick: a logout in between never costs the key.
        if (!player.inventory.remove(key, 1).hasSucceeded()) return@lockingQueue
        player.animate(536)
        player.playSound(52)
        player.message("You unlock the chest with your key.")
        val loot = HamStorerooms.loot(world.random(0 until HamStorerooms.TOTAL), world.random(0..99))
        loot.forEach { giveOrDrop(player, it) }
        world.spawnTemporaryObject(DynamicObject(HamStorerooms.CHEST_OPEN, chest.type, chest.rot, chest.tile), 4, DynamicObject(chest))
        wait(1)
        player.message(if (loot.isEmpty()) "You find nothing in the chest." else "You find some treasure in the chest!")
    }
}

HamStorerooms.CHESTS.forEach { chest ->
    on_obj_option(obj = chest, option = "open") { openSmallChest(player) }
    HamStorerooms.KEYS.values.distinct().forEach { key -> on_item_on_obj(obj = chest, item = key) { openSmallChest(player) } }
}

// OSRS Wiki "Guard (H.A.M. Storerooms)": five of them, level 22.
listOf(2566 to 5189, 2566 to 5201, 2567 to 5195, 2567 to 5202, 2577 to 5201).forEachIndexed { i, (x, z) ->
    spawn_npc(npc = Npcs.GUARD_4307 + i, x = x, z = z, walkRadius = 3, direction = Direction.SOUTH)
}
