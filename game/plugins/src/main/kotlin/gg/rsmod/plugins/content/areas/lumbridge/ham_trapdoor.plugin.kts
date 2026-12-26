package gg.rsmod.plugins.content.areas.lumbridge

/**
 * The trapdoor of the H.A.M. Hideout (multiloc 5492 at 3165,3252: 5490 shut "Open / Pick-lock", 5491 open "Climb-down / Close").
 * Night run 26-12: neither option of the shut trapdoor did anything, so nobody could get in. OSRS Wiki "H.A.M. Hideout": the lock is
 * picked by hand, a lockpick raises the chance. Chances, experience and landing: Darkan HAMHideout.java (190/256, x1.3 with a lockpick);
 * messages and the 40 ticks it stays open: 2009scape HamHideoutPlugin.java. The ladder back up (5493) is unchanged.
 */
val HAM_MULTILOC = 5492
val HAM_SHUT = 5490
val HAM_OPEN = 5491
val HAM_LANDING = Tile(3149, 9652, 0)

fun setHamTrapdoor(player: Player, open: Boolean) {
    val varbit = player.world.definitions.get(ObjectDef::class.java, HAM_MULTILOC).varbit
    if (varbit != -1) player.setVarbit(varbit, if (open) 1 else 0)
}

on_obj_option(obj = HAM_SHUT, option = "open") { player.message("This trapdoor seems totally locked.") }

on_obj_option(obj = HAM_SHUT, option = "pick-lock") {
    player.queue {
        player.animate(827)
        player.message("You attempt to pick the lock on the trap door.")
        wait(2)
        if (player.world.random(255) >= (if (player.inventory.contains(Items.LOCKPICK)) 247 else 190)) {
            player.message("You fail to pick the lock - your fingers get numb from fumbling with the lock.")
            return@queue
        }
        player.message("You pick the lock on the trap door.")
        player.addXp(Skills.THIEVING, 0.5, checkBrawlingGloves = true)
        setHamTrapdoor(player, open = true)
    }
}

on_obj_option(obj = HAM_OPEN, option = "climb-down") {
    player.lockingQueue {
        player.animate(827)
        wait(1)
        setHamTrapdoor(player, open = false)
        player.moveTo(HAM_LANDING)
    }
}

on_obj_option(obj = HAM_OPEN, option = "close") { setHamTrapdoor(player, open = false) }

on_obj_option(obj = Objs.LADDER_5493, option = "climb-up") {
    player.lockingQueue {
        player.animate(Anims.LADDER_CLIMB)
        wait(1)
        player.moveTo(Tile(3165, 3251, 0))
    }
}
