package gg.rsmod.plugins.content.activity.pyramid_plunder

import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.getInteractingGameObj
import gg.rsmod.plugins.api.ext.getInteractingNpc
import gg.rsmod.plugins.api.ext.getInteractingOption
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.messageBox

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

/*
 * HERC-PYRAMID-PLUNDER: the Guardian mummy's conversation and the sceptre (re)charging = Zenyte (Near-Reality)
 * pyramidplunder/npc/GuardianMummyDialogue.java, item/UnchargedSceptreOnMummy.java, item/ChargedSceptreOnMummy.java (texts
 * verbatim). Logic in PlunderSceptre.
 */
val MUMMY = Npcs.GUARDIAN_MUMMY

suspend fun QueueTask.chargeSceptre(onlyCharge: Boolean): Boolean {
    // OSRS Wiki "Transcript:Guardian mummy" (25-12-2026).
    chatPlayer("I want to charge my sceptre.")
    chatNpc("You shouldn't have that thing in the first place, thief!", npc = MUMMY)
    chatPlayer("Hmm... If I give you back some of the artefacts I've taken from the tomb, will you recharge the sceptre for me?")
    val had = PlunderSceptre.carriedCharges(player) ?: return false
    if (had >= PlunderSceptre.maxCharges(player)) {
        chatNpc("No! Why would I waste the King's magic when it's already fully charged?", npc = MUMMY)
        return false
    }
    chatNpc("*sigh* Oh alright, but this is such a waste of the King's magic...", npc = MUMMY)
    val kind = when (options("Gold artefacts?", "Stone artefacts?", "Pottery and Ivory artefacts?",
        "Actually, I'm more interested in plundering the tombs.", title = "Recharge the sceptre with...")) {
        1 -> PlunderSceptre.Kind.GOLD
        2 -> PlunderSceptre.Kind.STONE
        3 -> PlunderSceptre.Kind.POTTERY_IVORY
        else -> return !onlyCharge // Zenyte: back to the minigame question
    }
    when (val result = PlunderSceptre.charge(player, kind)) {
        is PlunderSceptre.Result.TooFew ->
            chatNpc("You need to have ${result.needed} ${kind.label} artefacts to recharge your sceptre.", npc = MUMMY)
        PlunderSceptre.Result.Charged -> {
            val now = PlunderSceptre.maxCharges(player)
            chatNpc(
                if (had == 0) "Right, ${kind.needed} artefacts gives you $now charges. Now be on your way."
                else "Right, you already had $had charge${if (had == 1) "" else "s"}, and I don't give discounts. That means ${kind.needed} artefacts gives you " +
                    "${now - had} charge${if (now - had == 1) "" else "s"}. Now be on your way.",
                npc = MUMMY,
            )
        }
        PlunderSceptre.Result.NoSceptre -> {}
    }
    return false
}

suspend fun QueueTask.explainGame(mummy: gg.rsmod.game.model.entity.Npc) {
    chatPlayer("That sounds like fun, what do I do?")
    chatNpc("You have five minutes to explore the treasure rooms and collect as many artefacts as you can.", npc = MUMMY)
    chatNpc("The artefacts are in the urns, chests and sarcophagi found in each room.", npc = MUMMY)
    chatNpc("There are eight treasure rooms, each subsequent room requires higher thieving skills to both enter the room and " +
        "thieve from the urns and other containers.", npc = MUMMY)
    chatNpc("The rewards also become more lucrative the further into the tomb you go.", npc = MUMMY)
    chatNpc("You will also have to deactivate a trap in order to enter the main part of each room.", npc = MUMMY)
    chatNpc("When you want to move onto the next room you need to find the correct door first.", npc = MUMMY)
    chatNpc("There are four possible exits, you must open the door before finding out whether it is the exit or not.", npc = MUMMY)
    chatNpc("Opening the doors require picking their locks. Having a lockpick will make this easier.", npc = MUMMY)
    while (true) {
        when (options("How do I leave the game?", "Tell me about these artefacts.", "What do I do with the artefacts I collect?",
            "I'm ready to give it a go now.", title = "Do you have any more questions?")) {
            1 -> {
                chatPlayer("How do I leave the game?")
                chatNpc("If at any point you decide you need to leave just use a glowing door.", npc = MUMMY)
                chatNpc("The game will end and you will be taken out of the pyramid.", npc = MUMMY)
            }
            2 -> {
                chatPlayer("Tell me about these artefacts.")
                chatNpc("There are a number of different artefacts, of three main types. The least valuable are the pottery " +
                    "statuettes and scarabs, and the ivory combs.", npc = MUMMY)
                chatNpc("Next are the stone scarabs, statuettes and seals, and finally the gold versions of those artefacts.", npc = MUMMY)
                chatNpc("They are not old, but are well made. The urns contains all types of artefacts while the chest and " +
                    "sarcophagus contain stone and gold artefacts.", npc = MUMMY)
            }
            3 -> {
                chatPlayer("What do I do with the artefacts I collect?")
                chatNpc("That Simon Simpleton, I mean Templeton, will probably give you some money for them.", npc = MUMMY)
                chatNpc("He couldn't spot a real artefact if it came up to him and bit him in the face.", npc = MUMMY)
                chatNpc("He usually slinks about near the pyramid north-east of Sophanem. I expect he's trying to get some poor " +
                    "fools to steal things from that pyramid as well.", npc = MUMMY)
                chatNpc("I expect he'll give you some more gold for some than others.", npc = MUMMY)
            }
            4 -> { readyToStart(mummy); return }
            else -> return
        }
    }
}

suspend fun QueueTask.readyToStart(mummy: gg.rsmod.game.model.entity.Npc) {
    chatPlayer("I know what I'm doing - let's get on with it.")
    chatNpc("Fine, I'll take you to the first room now...", npc = MUMMY)
    PyramidPlunder.start(player, mummy)
}

on_npc_option(npc = MUMMY, option = "Talk-to") {
    val mummy = player.getInteractingNpc()
    player.queue {
        while (true) {
            when (options("That sounds like fun, what do I do?", "Not right now.", "I know what I'm doing - let's get on with it.",
                "I want to charge or remove charges from my sceptre.", title = "Play the 'Pyramid Plunder' minigame?")) {
                1 -> explainGame(mummy)
                3 -> readyToStart(mummy)
                4 -> when {
                    PlunderSceptre.hasEmpty(player) -> if (chargeSceptre(onlyCharge = false)) continue
                    PlunderSceptre.hasCharged(player) -> {
                        when (options("I want to charge my sceptre.", "Can you remove charges from my sceptre?")) {
                            1 -> {
                                chargeSceptre(onlyCharge = true)
                                return@queue
                            }
                            2 -> {}
                            else -> return@queue
                        }
                        chatPlayer("Can you remove charges from my sceptre?")
                        PlunderSceptre.uncharge(player)
                        chatNpc("It is done.", npc = MUMMY)
                    }
                    else -> chatNpc("You don't have any sceptres.", npc = MUMMY)
                }
            }
            break
        }
    }
}

on_item_on_npc(item = PlunderSceptre.EMPTY, npc = MUMMY) {
    player.queue { chargeSceptre(onlyCharge = true) }
}
PlunderSceptre.CHARGED.forEach { sceptre ->
    on_item_on_npc(item = sceptre, npc = MUMMY) {
        player.queue {
            when (options("Please remove the charges from this sceptre.", "Look at my shiny sceptre.")) {
                1 -> if (!PlunderSceptre.hasCharged(player)) {
                    chatNpc("You don't have any sceptres.", npc = MUMMY)
                } else {
                    chatPlayer("Please remove the charges from this sceptre.")
                    PlunderSceptre.uncharge(player)
                    chatNpc("It is done.", npc = MUMMY)
                }
                2 -> {
                    chatPlayer("Look at my shiny sceptre.")
                    chatNpc("You shouldn't have that thing in the first place, thief!", npc = MUMMY)
                }
            }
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
