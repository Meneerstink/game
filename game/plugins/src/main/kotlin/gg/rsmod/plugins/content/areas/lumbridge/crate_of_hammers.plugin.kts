package gg.rsmod.plugins.content.areas.lumbridge

on_obj_option(obj = Objs.CRATE_OF_HAMMERS, option = "take-hammer") {
    player.queue {
        if (player.inventory.contains(Items.HAMMER)) {
            messageBox("You already have a hammer.")
        } else if (player.inventory.add(Items.HAMMER).hasSucceeded()) {
            itemMessageBox(message = "You take a hammer from the crate.", item = Items.HAMMER)
        } else {
            messageBox("You don't have enough inventory space to take a hammer.")
        }
    }
}
