package gg.rsmod.plugins.content.skills.woodcutting

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.bracket.AnimalMagnetism

on_npc_option(npc = Npcs.UNDEAD_TREE, option = "Chop") {
    if (player.getInteractingNpc().id == Npcs.TREE_152) UndeadTrees.chop(player)
}

on_login {
    if (AnimalMagnetism.stage(player) == AnimalMagnetism.TURAEL_STEP + 1) {
        UndeadTrees.showChoppableTrees(player)
    }
}

on_item_on_npc(item = Items.MITHRIL_HATCHET, npc = Npcs.TURAEL) {
    if (AnimalMagnetism.stage(player) < AnimalMagnetism.TURAEL_STEP) {
        return@on_item_on_npc
    }
    if (UndeadTrees.blessAxe(player)) {
        UndeadTrees.showChoppableTrees(player)
        player.message("Turael blesses your axe. You can use it to cut undead twigs.")
    } else {
        player.message("Turael needs a mithril axe and a holy symbol to make a blessed axe.")
    }
}
