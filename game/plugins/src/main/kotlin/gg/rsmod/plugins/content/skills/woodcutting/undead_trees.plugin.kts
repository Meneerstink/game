package gg.rsmod.plugins.content.skills.woodcutting

import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.quests.foundation.bracket.AnimalMagnetism

on_npc_option(npc = Npcs.UNDEAD_TREE, option = "Chop") {
    if (player.getInteractingNpc().id != Npcs.TREE_152) return@on_npc_option
    if (!AnimalMagnetism.tryUndeadTree(player)) UndeadTrees.chop(player)
}

on_item_on_npc(Items.MITHRIL_HATCHET, Npcs.UNDEAD_TREE) {
    if (player.getInteractingNpc().id == Npcs.TREE_152) AnimalMagnetism.tryUndeadTree(player)
}
on_login { AnimalMagnetism.showUndeadTrees(player) }

on_item_on_npc(item = Items.MITHRIL_HATCHET, npc = Npcs.TURAEL) {
    if (!AnimalMagnetism.canBlessAxe(player)) {
        return@on_item_on_npc
    }
    if (player.inventory.contains(Items.BLESSED_HATCHET) || player.equipment.contains(Items.BLESSED_HATCHET)) {
        player.message("You already have a blessed axe.")
    } else if (UndeadTrees.blessAxe(player)) {
        UndeadTrees.showChoppableTrees(player)
        player.message("Turael blesses your axe. You can use it to cut undead twigs.")
    } else {
        player.message("Turael needs a mithril axe and a holy symbol to make a blessed axe.")
    }
}
