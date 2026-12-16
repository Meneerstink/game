package gg.rsmod.plugins.content.skills.farming

import gg.rsmod.plugins.content.skills.farming.data.Patch
import gg.rsmod.plugins.content.skills.farming.data.npcs.Farmer
import gg.rsmod.plugins.content.skills.farming.npcs.FarmerDialogue
import gg.rsmod.plugins.content.skills.farming.npcs.quickProtect

Farmer.values().forEach { farmer ->
    on_npc_option(npc = farmer.id, option = "talk-to") {
        player.queue {
            FarmerDialogue(farmer).mainChat(this)
        }
    }

    farmer.protectionOptions.forEach { protectionOption ->
        on_npc_option(npc = farmer.id, option = protectionOption.option) {
            quickProtect(player, protectionOption.patch)
        }
    }
}

on_npc_option(Npcs.AMAETHWR, "Pay") {
    quickProtect(player, Patch.LletyaFruitTree)
}
