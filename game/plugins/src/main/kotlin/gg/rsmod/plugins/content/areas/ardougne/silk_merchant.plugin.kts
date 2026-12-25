package gg.rsmod.plugins.content.areas.ardougne

// DIARIES-OSRS 55: buys silk, see SilkMerchant.
on_npc_option(npc = Npcs.SILK_MERCHANT, option = "talk-to") {
    player.queue { SilkMerchant.talk(this) }
}

// The rev-667 menu option: 20 coins a piece at once.
on_npc_option(npc = Npcs.SILK_MERCHANT, option = "sell-silk-for-20gp") {
    if (SilkMerchant.sell(player, 20) == 0) player.message("You don't have any silk to sell.")
}
