package gg.rsmod.plugins.content.areas.lumbridge

val TAKEN_VARBIT = 9010

on_obj_option(obj = 15463, option = "take") {
    if (player.getVarbit(TAKEN_VARBIT) == 0) {
        // A full inventory took the coins away for good without giving them.
        if (player.inventory.add(Item(Items.COINS_995, 25)).hasSucceeded()) {
            player.setVarbit(TAKEN_VARBIT, 1)
        } else {
            player.message("You don't have enough inventory space.")
        }
    }
}
