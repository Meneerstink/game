package gg.rsmod.plugins.content.activity.deadman_finale

import gg.rsmod.game.model.attr.KILLER_ATTR
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.item.Item
import gg.rsmod.game.model.priv.Privilege
import gg.rsmod.plugins.content.mechanics.restrictions.ActivityRestrictions

// The Deadman finale (OSRS Deadman: Annihilation). Rules and flow in DeadmanFinale.kt, the two maps in FinaleArea.kt.

val FINALE_TICK = TimerKey()

(FinaleArea.CRATER_REGIONS + FinaleArea.COLOSSEUM_REGION).forEach { region -> set_multi_combat_region(region) }

on_world_init {
    world.timers[FINALE_TICK] = 1
    ActivityRestrictions.register(DeadmanFinale::activityRefusal)
}

on_timer(FINALE_TICK) {
    world.timers[FINALE_TICK] = 1
    DeadmanFinale.tick(world)
}

on_login {
    // Logged out, or the server stopped, while he was in there: he is out of the finale and keeps what he carries.
    if (FinaleArea.contains(player.tile)) player.moveTo(world.gameContext.home.transform(0, -1))
}

on_logout { DeadmanFinale.loggedOut(player) }

on_player_death_start { DeadmanFinale.dying(player) }

on_player_death { DeadmanFinale.died(player, player.attr[KILLER_ATTR]?.get() as? Player) }

can_unequip_from_slot(EquipmentType.CAPE.id) {
    val worn = DeadmanFinale.wearsTeamCape(player)
    if (worn) player.message("You can't remove the team cape at this stage of Deadman Finale.")
    !worn
}

on_command("finale") {
    val args = player.getCommandArgs()
    if (args.isNotEmpty() && world.privileges.isEligible(player.privilege, Privilege.ADMIN_POWER)) {
        staff(player, args)
        return@on_command
    }
    if (DeadmanFinale.isSignedUp(player)) {
        player.queue { if (options("Withdraw from the finale.", "Stay signed up.", title = "Deadman finale") == 1) DeadmanFinale.withdraw(player) }
        return@on_command
    }
    val refusal = DeadmanFinale.entryRefusal(player)
    if (refusal != null) {
        player.message(refusal)
        return@on_command
    }
    player.queue {
        messageBox("When the finale starts you are teleported to Daimon's Crater with everything you carry. You can't leave: <col=7f0000>if you die, you lose your items like in any other player fight.")
        if (options("Yes, sign me up.", "No, thanks.", title = "Take part in the Deadman finale?") == 1) DeadmanFinale.signUp(player)
    }
}

/** ::finale open [minutes] [lowest level] [highest level] | start | stop | prize [item id] [amount] */
fun staff(player: Player, args: Array<String>) {
    fun number(index: Int): Int? = args.getOrNull(index)?.toIntOrNull()
    when (args[0].lowercase()) {
        "open" -> DeadmanFinale.open(world, (number(1) ?: 60).coerceIn(1, 1440), (number(2) ?: 3)..(number(3) ?: 138))
        "start" -> DeadmanFinale.start(world)
        "stop" -> DeadmanFinale.stop(world)
        "prize" -> DeadmanFinale.prize = number(1)?.let { Item(it, number(2) ?: 1) }
        else -> player.message("::finale open [minutes] [lowest level] [highest level] - start - stop - prize [item id] [amount]")
    }
    player.message("Deadman finale: ${DeadmanFinale.stage.name.lowercase()}, ${DeadmanFinale.alive.size} players in it, prize: ${DeadmanFinale.prize?.let { "${it.amount} x ${it.getName(world.definitions)}" } ?: "none"}.")
}
