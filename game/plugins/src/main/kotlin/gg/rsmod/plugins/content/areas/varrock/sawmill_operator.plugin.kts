package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.game.model.queue.QueueTask

/*
 * PROJECT48 run 4 O22: the Sawmill operator (4250, Varrock Lumber Yard) had a dead "Talk-to" and "Buy-plank" (only "Trade" =
 * Construction supplies, bulk_shops). OSRS Wiki 'Sawmill operator' + 'Transcript:Sawmill operator' (dialogue verbatim) and the
 * plank-making window of our own 667 cache (interface 403: components 12-15 = wood/oak/teak/mahogany with "Buy 1/5/10/X/All",
 * 20-23 = "Cost = 100/250/500/1500" - the same fees as the OSRS Wiki 'Sawmill' table).
 * Not enough logs: "You'll need to bring me some more logs."; not enough coins for the whole order: "Those planks cost [X] coins.
 * You don't have enough money for all of them." (nothing is made, as in the transcript).
 */

/*
 * INTERFACES-OSRS-GROOTTE/62 (16-12): OSRS has used the Make-X skill menu for the sawmill since April 2020 (OSRS Wiki 'Sawmill',
 * File:Sawmill interface.png: the planks as items, choose a quantity, click a plank). The old 667 window 403 is no longer opened;
 * our Make-X window is the native 905/916 skill menu (produceItemBox), the same one Patchy and the skills use. Fees and chat lines
 * are unchanged.
 */

/** Plank -> (log, fee). */
val SAWMILL_PLANKS = linkedMapOf(
    Items.PLANK to (Items.LOGS to 100),
    Items.OAK_PLANK to (Items.OAK_LOGS to 250),
    Items.TEAK_PLANK to (Items.TEAK_LOGS to 500),
    Items.MAHOGANY_PLANK to (Items.MAHOGANY_LOGS to 1500),
)

suspend fun QueueTask.sawmillMenu() {
    var chosen = -1
    var quantity = 0
    produceItemBox(*SAWMILL_PLANKS.keys.toIntArray()) { plank, qty ->
        chosen = plank
        quantity = qty
    }
    val (log, fee) = SAWMILL_PLANKS[chosen] ?: return
    if (quantity <= 0) return
    val amount = minOf(quantity, player.inventory.getItemCount(log))
    if (amount <= 0) {
        chatNpc("You'll need to bring me some more logs.", npc = Npcs.SAWMILL_OPERATOR)
        return
    }
    val cost = amount.toLong() * fee
    if (player.inventory.getItemCount(Items.COINS_995) < cost) {
        chatNpc("Those planks cost $cost coins. You don't have enough money for all of them.", npc = Npcs.SAWMILL_OPERATOR)
        return
    }
    // Remove first, then add exactly what was removed (no dupe on a full or changed inventory).
    val logs = player.inventory.remove(log, amount).completed
    if (logs <= 0) return
    player.inventory.remove(Items.COINS_995, logs * fee)
    player.inventory.add(chosen, logs)
    // DIARIES-OSRS Varrock medium 10: 'Make 20 Mahogany Planks in one go'.
    if (chosen == Items.MAHOGANY_PLANK && logs >= 20) gg.rsmod.plugins.content.diaries.Diaries.event(player, "sawmill:mahogany:20")
}

/** The operator of the Woodcutting Guild in Kourend (OSRS import): the same planks and fees (OSRS Wiki "Sawmill operator"). */
val GUILD_OPERATOR = 15615

listOf(Npcs.SAWMILL_OPERATOR, GUILD_OPERATOR).filter { if_npc_has_option(it, "buy-plank") }.forEach { operator ->
    // The guild operator stands behind his saw table (OSRS Wiki map 1623,3500): no tile next to him can walk to him, so by sight.
    val reach = if (operator == GUILD_OPERATOR) 3 else -1
    on_npc_option(operator, "talk-to", lineOfSightDistance = reach) {
        player.queue {
            chatNpc(
                "Hello there. Do you want me to make some planks for you? I can make planks from wood, oak, teak and mahogany logs. " +
                    "Or would you like to buy some other housing supplies?",
            )
            when (options("Yes, please make me some planks.", "Can I buy some housing supplies?", "I'm good, thanks.")) {
                1 -> {
                    chatPlayer("Yes, please make me some planks.")
                    sawmillMenu()
                }
                2 -> {
                    chatPlayer("Can I buy some housing supplies?")
                    chatNpc("Of course!")
                    player.openShop("Construction supplies")
                }
                3 -> {
                    chatPlayer("I'm good, thanks.")
                    chatNpc("Well come back when you want some. You'll struggle to find quality planks anywhere but here!")
                }
            }
        }
    }

    on_npc_option(operator, "buy-plank", lineOfSightDistance = reach) {
        player.queue { sawmillMenu() }
    }
}
