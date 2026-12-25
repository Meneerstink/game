package gg.rsmod.plugins.content.areas.ardougne

// DIARIES-OSRS 55: buys silk, see SilkMerchant.
on_npc_option(npc = Npcs.SILK_MERCHANT, option = "talk-to") {
    player.queue { SilkMerchant.talk(this) }
}
