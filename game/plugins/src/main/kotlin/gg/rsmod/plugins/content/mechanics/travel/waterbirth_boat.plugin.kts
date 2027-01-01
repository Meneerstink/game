package gg.rsmod.plugins.content.mechanics.travel

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.queue.TaskPriority
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction

/*
 * Rellekka <-> Waterbirth Island (Dagannoth Kings) with Jarvald. The Rellekka Jarvald is transform npc 2435 (varbit 814 = varp 520 bit
 * 13): 0 shows 2436 (Talk-to only), 1 shows 2437 with "Travel-Waterbirth". Nothing set the bit and neither travel option was bound, so
 * Waterbirth Island had no way in. OSRS Wiki "Jarvald": the trip costs 1,000 coins before The Fremennik Trials and nothing
 * after it; the return is free. Lines from OSRS Wiki "Transcript:Jarvald". Arrival tiles beside each Jarvald: ADAPTED.
 */
val JARVALD_TRAVEL_VARBIT = 814
val WATERBIRTH_FEE = 1_000
val WATERBIRTH = Tile(2544, 3759, 0)
val RELLEKKA_JARVALD = Tile(2620, 3684, 0)

on_login {
    player.setVarbit(JARVALD_TRAVEL_VARBIT, 1)
}

on_npc_option(npc = Npcs.JARVALD_2437, option = "travel-waterbirth") {
    player.queue {
        if (gg.rsmod.plugins.content.quests.QuestStatus.isCompleted(player, FremennikPassage.QUEST)) {
            // Transcript:Jarvald "After The Fremennik Trials": no fee and no warning for an outerlander.
            chatNpc("Of course, ${player.username}! Your presence is more than welcome on this cull! You wish to leave now?", facialExpression = FacialExpression.CALM_TALK)
            if (options("YES", "NO") == 1) voyage(player, WATERBIRTH, null, -1, 0)
            return@queue
        }
        chatNpc("I will allow you to escort us, but you must pay me a sum of money first.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Let us say... 1,000 coins. Payable in advance, of course.", facialExpression = FacialExpression.CALM_TALK)
        if (options("YES", "NO") != 1) return@queue
        if (player.inventory.getItemCount(Items.COINS_995) < WATERBIRTH_FEE) {
            player.message("You don't have enough coins.")
            return@queue
        }
        voyage(player, WATERBIRTH, "I suggest you head to the cave with some urgency outerlander, the cold air out here might be too much for the likes of you...", Npcs.JARVALD_2438, WATERBIRTH_FEE)
    }
}

on_npc_option(npc = Npcs.JARVALD_2438, option = "travel-rellekka") {
    player.queue {
        chatPlayer("I wish to return to Rellekka.", facialExpression = FacialExpression.CALM_TALK)
        chatNpc("Then let us away; There will be death to bring here another day!", facialExpression = FacialExpression.CALM_TALK)
        voyage(player, RELLEKKA_JARVALD, null, -1, 0)
    }
}

fun voyage(player: Player, destination: Tile, arrivalLine: String?, arrivalNpc: Int, fee: Int) {
    DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) {
        // The fee is taken only when the boat actually leaves (the Deadman timer can cancel the trip).
        if (fee > 0 && !player.inventory.remove(Items.COINS_995, fee, assureFullRemoval = true).hasSucceeded()) return@requestRoute
        // N50 (LC19 2026-10-16): a STANDARD lockingQueue here was paused by its own fade 115 (MAIN_SCREEN_FULL is a menu for the
        // runetek5 menu check) and never resumed - fee gone, black screen, FULL lock. Donor 2009scape JarvaldDialogue.kt:63-79 runs the
        // trip as a SOFT queue script that its own interface does not pause; on our engine that is a WEAK task, exactly like the
        // charter ships and the Void outpost boat (void_outpost_boat.plugin.kts sailVoid). Jarvald's arrival line runs in its own task
        // after the lock ends (like sailVoid), so the player is free while it shows.
        player.lockingQueue(TaskPriority.WEAK) {
            player.openInterface(115, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(3)
            player.moveTo(destination)
            player.openInterface(170, InterfaceDestination.MAIN_SCREEN_FULL)
            wait(2)
            player.closeMainInterface()
            if (arrivalLine != null) {
                player.queue(TaskPriority.WEAK) { chatNpc(arrivalLine, npc = arrivalNpc, facialExpression = FacialExpression.CALM_TALK) }
            }
        }
    }
}
