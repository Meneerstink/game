package gg.rsmod.plugins.content.areas.falador

/** The rope out of the Giant Mole's lair; the way in is the spade's Dig (gardener.plugin.kts). */
on_obj_option(obj = Objs.ROPE_12230, option = "climb") {
    player.lockingQueue {
        player.animate(Anims.LADDER_CLIMB)
        wait(2)
        player.moveTo(MoleLair.EXIT)
    }
}

on_equipment_option(Items.FALADOR_SHIELD_4, option = "Find-mole") { MoleLair.findMole(player) }

// "Emote" of the worn Falador shields, the animations and graphic of Darkan's AchievementSetRewards.
for ((shield, animation) in mapOf(Items.FALADOR_SHIELD_1 to 13843, Items.FALADOR_SHIELD_2 to 13844, Items.FALADOR_SHIELD_3 to 13845, Items.FALADOR_SHIELD_4 to 14713)) {
    on_equipment_option(shield, option = "Emote") {
        player.animate(animation)
        if (animation > 13844) player.graphic(1965)
    }
}
