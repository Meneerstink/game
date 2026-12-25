package gg.rsmod.plugins.content.areas.ardougne

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.queue.QueueTask
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.chatNpc
import gg.rsmod.plugins.api.ext.chatPlayer
import gg.rsmod.plugins.api.ext.options
import gg.rsmod.plugins.api.ext.player
import gg.rsmod.plugins.content.diaries.Diaries

/**
 * DIARIES-OSRS 55: the Silk merchant of East Ardougne buys silk (OSRS Wiki Transcript:Silk merchant). 60 coins each, the Ardougne easy
 * task, comes from asking 120 and then countering his 50.
 */
object SilkMerchant {
    const val NOTED_SILK = Items.SILK + 1

    /** Sells every unnoted silk for [price] each; the number sold. */
    fun sell(player: Player, price: Int): Int {
        val amount = player.inventory.getItemCount(Items.SILK)
        if (amount <= 0) return 0
        val sold = player.inventory.remove(Items.SILK, amount).completed
        if (sold <= 0) return 0
        player.inventory.add(Items.COINS_995, sold * price)
        Diaries.event(player, "silk:$price")
        return sold
    }

    suspend fun talk(it: QueueTask) {
        val player = it.player
        if (!player.inventory.contains(Items.SILK)) {
            it.chatNpc("I buy silk. If you ever want to sell any silk, bring it here.")
            val notes = player.inventory.getItemCount(NOTED_SILK)
            if (notes > 0) {
                it.chatPlayer("I've got some silk here. Will you buy it?")
                it.chatNpc("Silk? You're not carrying any silk.")
                it.chatPlayer("Yes I am.")
                it.chatNpc("No, you're carrying $notes bits of paper that say they can be exchanged for silk at a bank or general store. I'm not buying those. Fetch me some real silk, then we'll trade.")
                it.chatPlayer("Oh, alright.")
            }
            return
        }
        it.chatPlayer("Hello. I have some fine silk from far away to sell to you.")
        it.chatNpc("Ah I may be interested in that. What sort of price were you looking at per piece of silk?")
        when (it.options("20 coins.", "80 coins.", "120 coins.", "200 coins.")) {
            1 -> {
                it.chatPlayer("20 coins.")
                it.chatNpc("Ok suits me.")
                sell(player, 20)
            }
            2 -> {
                it.chatPlayer("80 coins.")
                it.chatNpc("80 coins? That's a bit steep! How about 40 coins?")
                when (it.options("Ok, 40 sounds good.", "50, and that's my final price.", "No, that is not enough.")) {
                    1 -> {
                        it.chatPlayer("Ok, 40 sounds good.")
                        sell(player, 40)
                    }
                    2 -> {
                        it.chatPlayer("50, and that's my final price.")
                        it.chatNpc("Done.")
                        sell(player, 50)
                    }
                    3 -> it.chatPlayer("No, that is not enough.")
                }
            }
            3 -> {
                it.chatPlayer("120 coins.")
                it.chatNpc("You'll never get that much for it. I'll be generous and give you 50 for it.")
                when (it.options("Ok, I guess 50 will do.", "I'll give it to you for 60.", "No, that is not enough.")) {
                    1 -> {
                        it.chatPlayer("Ok, I guess 50 will do.")
                        sell(player, 50)
                    }
                    2 -> {
                        it.chatPlayer("I'll give it to you for 60.")
                        it.chatNpc("You drive a hard bargain, but I guess that will have to do.")
                        sell(player, 60)
                    }
                    3 -> it.chatPlayer("No, that is not enough.")
                }
            }
            4 -> {
                it.chatPlayer("200 coins.")
                it.chatNpc("Don't be ridiculous! That is far too much. You insult me with that price.")
            }
        }
    }
}
