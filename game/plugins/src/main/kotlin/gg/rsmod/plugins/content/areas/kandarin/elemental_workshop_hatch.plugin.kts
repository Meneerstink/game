package gg.rsmod.plugins.content.areas.kandarin

/**
 * SWEEP-LOCS-LADDERS 07 (nachtrun 01-12, keuze agent = advies 'ja', eigenaar nakijken): the hatch in the Elemental Workshop (Seers'
 * Village workshop, multiloc 3413 at 2719,9890; varbit 2641: 0 = Hatch 18595 'Open', 1 = Hatch 18596 'Climb-down') said
 * "Nothing interesting happens". OSRS: it leads down to the Elemental Workshop II area (mejrs transport n=59646 -> 1955,5155,2).
 * Elemental Workshop II itself is not on this server, so the hatch simply opens and lets you climb down, without the quest.
 */
val HATCH_VARBIT = 2641

on_obj_option(obj = Objs.HATCH, option = "Open") {
    player.playSound(Sfx.DOOR_OPEN)
    player.setVarbit(HATCH_VARBIT, 1)
    player.filterableMessage("You open the hatch.")
}

on_obj_option(obj = Objs.HATCH_18596, option = "Climb-down") {
    player.lockingQueue(lockState = LockState.FULL) {
        player.animate(827)
        wait(2)
        player.moveTo(1955, 5155, 2)
    }
}
