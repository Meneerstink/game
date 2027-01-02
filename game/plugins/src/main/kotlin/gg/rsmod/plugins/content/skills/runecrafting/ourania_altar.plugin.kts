package gg.rsmod.plugins.content.skills.runecrafting

import gg.rsmod.game.model.LockState

on_obj_option(obj = Objs.RUNECRAFTING_ALTAR_26847, option = "Craft-rune") {
    if (OuraniaAltar.canCraft(player)) player.queue { RunecraftAction.craftOurania(this) }
}
on_item_on_obj(obj = Objs.RUNECRAFTING_ALTAR_26847, item = Items.PURE_ESSENCE) {
    if (OuraniaAltar.canCraft(player)) player.queue { RunecraftAction.craftOurania(this) }
}

/** The ladder south of West Ardougne into the Ourania Cave and back (OSRS transports 29635 / 29636, 667 ids 26849 / 26850). */
fun climb(player: Player, animation: Int, to: Tile) =
    player.lockingQueue(lockState = LockState.FULL) {
        wait(1)
        player.animate(animation, idleOnly = true)
        wait(2)
        player.moveTo(to)
    }

on_obj_option(obj = 26849, option = "Climb") { climb(player, 827, Tile(3271, 4861, 0)) }
on_obj_option(obj = 26850, option = "Climb") { climb(player, 828, Tile(2453, 3231, 0)) }
