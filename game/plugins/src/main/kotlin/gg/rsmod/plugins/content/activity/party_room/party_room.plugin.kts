package gg.rsmod.plugins.content.activity.party_room

import gg.rsmod.game.model.ExamineEntityType
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.api.cfg.Objs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.exchange.GePrice

/** The Falador Party Room, see [PartyRoom]. */
val CHEST = 26193

on_obj_option(obj = CHEST, option = "Open") { PartyRoom.open(player) }

on_obj_option(obj = Objs.LEVER_26194, option = "Pull") {
    player.queue {
        when (options("Balloon Bonanza (1000 coins).", "Nightly Dance (500 coins).", "No action.")) {
            1 -> PartyRoom.balloonBonanza(player)
            2 -> PartyRoom.nightlyDance(player)
        }
    }
}

PartyRoom.BALLOONS.forEach { balloon ->
    on_obj_option(obj = balloon, option = "Burst") { PartyRoom.burst(player, player.getInteractingGameObj()) }
}

on_button(PartyRoom.SIDE_INTERFACE, 0) {
    val slot = player.getInteractingSlot()
    val opt = player.getInteractingOpcode()
    val item = player.inventory[slot] ?: return@on_button
    if (opt == 25) {
        world.sendExamine(player, item.id, ExamineEntityType.ITEM)
        return@on_button
    }
    player.queue(TaskPriority.WEAK) {
        val amount =
            when (opt) {
                61 -> 1
                64 -> 5
                4 -> 10
                52 -> player.inventory.getItemCount(item.id)
                81 -> inputInt("How many would you like to deposit?")
                else -> return@queue
            }
        // The slot may hold something else once the amount is typed.
        if (player.inventory[slot]?.id == item.id) PartyRoom.deposit(player, slot, amount)
    }
}

on_button(PartyRoom.CHEST_INTERFACE, PartyRoom.ACCEPT) { PartyRoom.accept(player) }

on_button(PartyRoom.CHEST_INTERFACE, PartyRoom.DEPOSIT) {
    val slot = player.getInteractingSlot()
    val item = PartyRoom.offered(player)?.get(slot) ?: return@on_button
    if (player.getInteractingOpcode() == 25) world.sendExamine(player, item.id, ExamineEntityType.ITEM) else PartyRoom.withdraw(player, slot)
}

listOf(PartyRoom.STORED, PartyRoom.DROPPING).forEach { component ->
    on_button(PartyRoom.CHEST_INTERFACE, component) {
        val chest = PartyRoom.chest(world)
        val item = (if (component == PartyRoom.STORED) chest.stored else chest.dropping)[player.getInteractingSlot()] ?: return@on_button
        if (player.getInteractingOpcode() == 25) {
            world.sendExamine(player, item.id, ExamineEntityType.ITEM)
        } else {
            player.message("${item.getName(world.definitions)} is worth ${"%,d".format(java.util.Locale.US, GePrice.stack(world, item))} coins.")
        }
    }
}

on_interface_close(interfaceId = PartyRoom.CHEST_INTERFACE) { PartyRoom.close(player) }

on_logout { PartyRoom.close(player) }
