package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.plugins.content.quests.tab.UnlockChests

/** Konar's Brimstone chest ([BrimstoneChest]) and Otto Godblessed, who mends the broken dragon hasta from it for free (OSRS Wiki). */

fun hasObject(id: Int, option: String): Boolean =
    world.definitions.getNullable(gg.rsmod.game.fs.def.ObjectDef::class.java, id)?.options?.any { it.equals(option, ignoreCase = true) } == true

// A test cache without the 'konar' batch has no chest: everything else still loads.
if (hasObject(BrimstoneChest.CHEST, "unlock")) {
    spawn_obj(obj = BrimstoneChest.CHEST, x = BrimstoneChest.TILE.x, z = BrimstoneChest.TILE.z, height = BrimstoneChest.TILE.height, type = 10, rot = 0)

    on_obj_option(obj = BrimstoneChest.CHEST, option = "unlock") {
        if (!player.inventory.contains(BrimstoneChest.KEY)) {
            player.message("It looks as though only a special key would unlock this chest.")
            return@on_obj_option
        }
        if (player.inventory.remove(BrimstoneChest.KEY, 1).hasFailed()) return@on_obj_option
        player.animate(Anims.REACH_OUT_GRAB)
        player.message("You unlock the chest with your key.")
        val item = BrimstoneChest.open(player)
        UnlockChests.opened(player, UnlockChests.BRIMSTONE, listOfNotNull(item))
        if (item == null) {
            player.message("You find nothing of use to you.")
            return@on_obj_option
        }
        val added = player.inventory.add(item.id, item.amount)
        if (added.hasFailed() || added.completed < item.amount) {
            world.spawn(gg.rsmod.game.model.entity.GroundItem(item.id, item.amount - added.completed, player.tile, player))
        }
    }

    on_obj_option(obj = BrimstoneChest.CHEST, option = "check") {
        val times = player.attr[BrimstoneChest.OPENED] ?: 0
        player.message("You have opened the Brimstone chest $times ${if (times == 1) "time" else "times"}.") // CUSTOM wording
    }
}

on_item_on_npc(item = BrimstoneChest.BROKEN_HASTA, npc = Npcs.OTTO_GODBLESSED) {
    val slot = player.inventory.getItemIndex(BrimstoneChest.BROKEN_HASTA, skipAttrItems = false)
    if (slot == -1) return@on_item_on_npc
    player.inventory[slot] = Item(BrimstoneChest.DRAGON_HASTA)
    player.queue { chatNpc("Let me mend that hasta for you.", npc = Npcs.OTTO_GODBLESSED, wrap = true) } // CUSTOM wording
}
