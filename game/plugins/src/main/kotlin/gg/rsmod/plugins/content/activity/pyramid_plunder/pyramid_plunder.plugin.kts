package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.getInteractingGameObj
import gg.rsmod.plugins.api.ext.getInteractingNpc
import gg.rsmod.plugins.api.ext.getInteractingOption
import gg.rsmod.plugins.api.ext.options

on_world_init_late { PyramidPlunder.rotateEntrance(world) }
on_timer(PyramidPlunder.rotationTimer) { PyramidPlunder.rotateEntrance(world) }
on_timer(PyramidPlunder.playerTimer) { PyramidPlunder.tick(player) }
on_login { PyramidPlunder.initializePlayer(player) }
on_logout { PyramidPlunder.logout(player) }
on_player_death_start { PyramidPlunder.leave(player, moveOutside = false) }
can_attack { attacker, defender -> PyramidPlunder.permitsAttack(attacker, defender) }

(16543..16546).forEach { id ->
    on_obj_option(obj = id, option = 1) { PyramidPlunder.enter(player, id - 16543) }
}

on_obj_option(obj = 16459, option = "Leave Tomb") { PyramidPlunder.leave(player) }
on_obj_option(obj = 16458, option = "Leave Tomb") { PyramidPlunder.leave(player) }
// Passing starts in front of the trap: the trap locs themselves can only be reached from the tiles that set it off.
world.plugins.setObjApproachDistance(16517, PyramidPlunder.SPEAR_REACH)
on_obj_option(obj = 16517, option = "Pass") {
    val side = PyramidPlunder.spearSide(player)
    if (side != null) {
        player.queue {
            player.walkTo(side)
            var ticks = 0
            while (player.tile != side && ticks++ < PyramidPlunder.SPEAR_REACH * 2) wait(1)
            if (player.tile == side) PyramidPlunder.spear(player)
        }
    }
}

on_npc_option(npc = Npcs.GUARDIAN_MUMMY, option = "Talk-to") {
    val mummy = player.getInteractingNpc()
    player.queue {
        if (options("Start Pyramid Plunder", "Leave", title = "Guardian mummy") == 1) {
            PyramidPlunder.start(player, mummy)
        }
    }
}

if (if_npc_has_option(Npcs.GUARDIAN_MUMMY, "Start-minigame")) {
    on_npc_option(npc = Npcs.GUARDIAN_MUMMY, option = "Start-minigame") {
        PyramidPlunder.start(player, player.getInteractingNpc())
    }
}

(16518..16532).forEach { id ->
    (1..3).forEach { option ->
        on_obj_option(obj = id, option = option) {
            PyramidPlunder.urn(player, player.getInteractingGameObj(), player.getInteractingOption())
        }
    }
}
on_obj_option(obj = 16537, option = 1) { PyramidPlunder.chest(player) }
on_obj_option(obj = 16547, option = 1) { PyramidPlunder.sarcophagus(player) }

(16539..16542).forEach { id ->
    on_obj_option(obj = id, option = 1) { PyramidPlunder.tombDoor(player, player.getInteractingGameObj()) }
}
