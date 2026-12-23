package gg.rsmod.plugins.content.quests.foundation.bracket

import gg.rsmod.plugins.content.mechanics.doors.DoorCrossing
import gg.rsmod.plugins.content.quests.foundation.FoundationQuests

for (id in listOf(Objs.GATE_3506, Objs.GATE_3507)) {
    on_obj_option(id, "Open") {
        val gate = player.getInteractingGameObj()
        if (player.tile.z >= gate.tile.z && !NatureSpirit.mayEnterSwamp(player, gate.tile)) {
            player.message("Speak to Drezel before entering Mort Myre.")
            return@on_obj_option
        }
        player.queue {
            if (DoorCrossing.enter(this, player, gate, openedId = gate.id)) NatureSpirit.crossedGate(player, gate.tile)
        }
    }
}

on_obj_option(Objs.GROTTO, "Enter") { NatureSpirit.enterGrotto(player) }
on_obj_option(Objs.GROTTO_TREE, "Search") { NatureSpirit.searchTree(player) }
on_obj_option(Objs.GROTTO_3520, "Search") { player.queue { NatureSpirit.run { searchGrotto() } } }
on_obj_option(Objs.GROTTO_3525, "Exit") { NatureSpirit.exitGrotto(player) }
on_obj_option(Objs.GROTTO_3526, "Exit") { NatureSpirit.exitGrotto(player) }

on_obj_option(Objs.ALTAR_OF_NATURE, "Pray-at") {
    if (!NatureSpirit.isFinished(player)) return@on_obj_option
    player.animate(Anims.ALTAR_PRAY)
    val boosted = player.getMaximumPrayerPoints() + 2
    if (player.getCurrentPrayerPoints() < boosted) {
        player.setCurrentPrayerPoints(boosted)
        player.skills.setCurrentLevel(Skills.PRAYER, boosted)
    }
    player.playSound(Sfx.PRAYER_RECHARGE)
    player.message("You recharge your Prayer at the Altar of Nature.")
}

on_npc_option(Npcs.NATURE_SPIRIT, "Talk-to") {
    player.queue {
        if (!FoundationQuests.talk(this, Npcs.NATURE_SPIRIT)) chatNpc("The grotto is at peace.")
    }
}

for (item in listOf(Items.MIRROR, Items.JOURNAL)) {
    on_item_on_npc(item, Npcs.FILLIMAN_TARLOCK) { player.queue { NatureSpirit.run { showQuestItem(item) } } }
}

set_ground_item_condition(Items.WASHING_BOWL) {
    if (player.getInteractingGroundItem().tile.sameAs(NatureSpirit.bench)) {
        player.queue {
            wait(1)
            NatureSpirit.revealMirrorAfterBowl(player)
        }
    }
    true
}

on_item_option(Items.DRUIDIC_SPELL, "Cast") { NatureSpirit.castSpell(player) }

for ((id, clue) in listOf(
    Objs.STONE to "A carving of a mushroom marks this stone.",
    Objs.STONE_3528 to "There is a pair of footprints on this stone.",
    Objs.STONE_3529 to "An arcane mark has been carved into this stone.",
)) {
    on_obj_option(id, "Search") { player.message(clue) }
    for (item in listOf(Items.MORT_MYRE_FUNGUS, Items.A_USED_SPELL)) {
        on_item_on_obj(obj = id, item = item) { NatureSpirit.placeOnStone(player, player.getInteractingGameObj().tile, item) }
    }
}

on_npc_killed { killer, npc ->
    if (npc.id == Npcs.GHAST_1053) NatureSpirit.ghastKilled(killer, npc)
}

on_login { NatureSpirit.restoreVisitor(player) }
on_logout { NatureSpirit.dismissVisitor(player) }
on_exit_region(NatureSpirit.entrance.regionId) { NatureSpirit.cleanUpVisitor(player) }
on_exit_region(NatureSpirit.altar.regionId) { NatureSpirit.cleanUpVisitor(player) }
