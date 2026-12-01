package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.plugins.content.quests.advanceToNextStage
import gg.rsmod.plugins.content.quests.getCurrentStage
import gg.rsmod.plugins.content.quests.impl.PiratesTreasure

on_item_on_obj(Items.CHEST_KEY, Objs.CHEST_2079) {
    if (player.inventory.contains(Items.CHEST_KEY)) {
        openChest(player)
    }
}

on_obj_option(Objs.CHEST_2079, "Open") {
    if (player.inventory.contains(Items.CHEST_KEY)) {
        openChest(player)
    }
    else {
        player.message("The chest is locked.")
    }
}

fun openChest(player: Player) {
    player.lockingQueue(lockState = LockState.DELAY_ACTIONS) {
        player.animate(Anims.REACH_FORWARD_OPEN)
        val lockedChest = DynamicObject(player.getInteractingGameObj())
        val openChest = DynamicObject(lockedChest, 2080)
        player.message("All that's in the chest is a message...")
        // CON-XLOG-MATERIALEN 02 (01-12): key and message swap in one tick - a logout during wait(4) lost the quest key.
        if (!player.inventory.remove(Items.CHEST_KEY).hasSucceeded()) return@lockingQueue
        player.inventory.add(Items.PIRATE_MESSAGE)
        world.spawn(openChest)
        wait(4)
        player.message("You take the message from the chest.")
        world.spawn(lockedChest)
    }
}

on_item_option(Items.PIRATE_MESSAGE, "Read") {
    player.setComponentText(222, 5, "Visit the city of the White Knights. In the park,")
    player.setComponentText(222, 6, "Saradomin points to the X which marks the spot.")
    player.openInterface(dest = InterfaceDestination.MAIN_SCREEN, interfaceId = 222)
    if (player.getCurrentStage(PiratesTreasure) == 2) {
        player.advanceToNextStage(PiratesTreasure)
    }
}
