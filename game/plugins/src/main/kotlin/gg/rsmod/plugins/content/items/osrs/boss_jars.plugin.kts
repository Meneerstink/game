package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.plugins.content.areas.kourend.KourendItems

/*
 * The two boss jars with an option of their own (item-option probe 28-12: both did nothing). Texts: OSRS Wiki Jar of Darkness, Jar of Swamp.
 */
val JAR_OF_SWAMP = 26222

// "The game screen goes black for a brief moment": the same two fades as a crossing by boat.
on_item_option(KourendItems.JAR_OF_DARKNESS, "view") {
    player.queue(TaskPriority.WEAK) {
        player.message("You view the darkness.")
        player.openInterface(115, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.openInterface(170, InterfaceDestination.MAIN_SCREEN_FULL)
        wait(3)
        player.closeMainInterface()
    }
}
on_item_option(JAR_OF_SWAMP, "open") { player.message("I'm not opening that, it smells funny!") }
