package gg.rsmod.plugins.content.areas.varrock

import gg.rsmod.plugins.content.mechanics.store.UsefulItems

/* HANDIG-0101: the keeper of the Fancy Clothes Store makes Gloves of silence; his Trade option stays the bulk shop's. */
val FURS = UsefulItems.GLOVES_OF_SILENCE_FURS
val FEE = UsefulItems.GLOVES_OF_SILENCE

suspend fun makeGloves(it: QueueTask) {
    if (it.player.inventory.getItemCount(Items.DARK_KEBBIT_FUR) < FURS) {
        it.chatNpc("Bring me $FURS dark kebbit furs and $FEE coins, and I'll make you a pair.")
        return
    }
    if (it.options("Yes.", "No.", title = "Gloves of silence: $FURS dark kebbit furs and $FEE coins?") != 1) return
    when (FancyClothesStore.makeGloves(it.player)) {
        FancyClothesStore.Result.OK -> it.chatNpc("There you are. Nobody will feel you coming.")
        FancyClothesStore.Result.NO_FUR -> it.chatNpc("I need $FURS dark kebbit furs for that.")
        FancyClothesStore.Result.NO_COINS -> it.chatNpc("The work costs $FEE coins.")
        FancyClothesStore.Result.NO_SPACE -> it.player.message("You don't have enough inventory space.")
    }
}

on_npc_option(npc = Npcs.FANCYDRESS_SHOP_OWNER, option = "talk-to") {
    player.queue {
        chatNpc("Welcome to the Fancy Clothes Store. What can I do for you?")
        when (options("What do you sell?", "Can you make me gloves of silence?", "Nothing, thanks.")) {
            1 -> player.openShop("Fancy Clothes Store")
            2 -> {
                chatPlayer("Can you make me gloves of silence?")
                makeGloves(this)
            }
        }
    }
}

on_item_on_npc(item = Items.DARK_KEBBIT_FUR, npc = Npcs.FANCYDRESS_SHOP_OWNER) { player.queue { makeGloves(this) } }
