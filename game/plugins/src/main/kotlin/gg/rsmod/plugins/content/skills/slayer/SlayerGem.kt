package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster

/** The gem never assigns tasks remotely. Existing 667 Activate also exposes Check/Partner/Log until those menus are imported. */
object SlayerGem {
    fun check(player: Player) {
        val task = player.getSlayerAssignment()
        if (task == null) player.message("You currently do not have a task; speak to a Slayer Master to receive one.")
        else if (Konar.summary(player) != null) player.message(Konar.summary(player)!!)
        else player.message("Your current assignment is ${task.identifier.lowercase()}; only ${player.attr[SLAYER_AMOUNT] ?: 0} more to go.")
        player.message("Tasks completed in a row: ${player.attr[CONSECUTIVE_SLAYER_TASKS] ?: 0}. Wilderness tasks: ${player.attr[Krystilia.STREAK] ?: 0}. Slayer points: ${player.getSlayerPointsCount()}.")
    }
    fun location(master: SlayerMaster): String = when (master) {
        SlayerMaster.TURAEL -> "Burthorpe"
        SlayerMaster.SPRIA -> "Draynor Village"
        SlayerMaster.MAZCHNA -> "north-east Canifis"
        SlayerMaster.VANNAKA -> "Edgeville Dungeon"
        SlayerMaster.CHAELDAR -> "Zanaris"
        SlayerMaster.SUMONA -> "Pollnivneach"
        SlayerMaster.KONAR -> "Mount Karuulm"
        SlayerMaster.DURADEL, SlayerMaster.LAPALOK -> "Shilo Village"
        SlayerMaster.KURADAL -> "the Grand Exchange" // GeHomeHall: she stands upstairs in the hall, not in the Ancient Cavern
    }
    fun open(player: Player, fromRing: Boolean = false) {
        player.queue {
            when (options("Check assignment", "Contact Slayer master", "Partner", "Log", "Cancel", title = "Slayer")) {
                1 -> check(player)
                2 -> {
                    val master = if (fromRing) SlayerMaster.values().filter { SlayerTasks.canUse(player, it) }.maxByOrNull { it.requiredCombatLevel }
                        else SlayerMaster.getMaster(player.attr[SLAYER_MASTER] ?: -1)
                    if (master != null) {
                        chatNpc("My name's ${master.identifier}; I'm a Slayer Master.", npc = master.id)
                        chatNpc("You'll find me in ${location(master)}.", npc = master.id, wrap = true)
                        check(player)
                    } else if (player.attr[Krystilia.TASK] == true) {
                        player.message("Krystilia is in the Edgeville jail. Her tasks must be completed in the Wilderness.")
                        check(player)
                    } else player.message("You try to activate the gem; but get no response.")
                }
                3 -> SlayerPartners.menu(player)
                4 -> SlayerLog.show(player)
            }
        }
    }
}
