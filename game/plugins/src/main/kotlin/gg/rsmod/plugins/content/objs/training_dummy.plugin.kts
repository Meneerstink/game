package gg.rsmod.plugins.content.objs

import gg.rsmod.game.model.combat.XpMode
import gg.rsmod.plugins.content.combat.CombatConfigs

/** The dummies of the Varrock training rooms: 2009scape DummyAttackPlugin (5 xp a hit in the chosen style, up to combat level 7). */
val DUMMY_XP = 5.0
val DUMMY_COMBAT_LEVEL = 8

on_obj_option(obj = Objs.DUMMY_23921, option = "Attack") {
    val dummy = player.getInteractingGameObj()
    player.lockingQueue {
        player.faceTile(dummy.tile)
        player.animate(CombatConfigs.getAttackAnimation(player))
        if (player.combatLevel < DUMMY_COMBAT_LEVEL) {
            when (CombatConfigs.getXpMode(player)) {
                XpMode.STRENGTH_XP -> player.addXp(Skills.STRENGTH, DUMMY_XP)
                XpMode.DEFENCE_XP -> player.addXp(Skills.DEFENCE, DUMMY_XP)
                XpMode.SHARED_XP -> listOf(Skills.ATTACK, Skills.STRENGTH, Skills.DEFENCE).forEach { player.addXp(it, DUMMY_XP / 3) }
                else -> player.addXp(Skills.ATTACK, DUMMY_XP)
            }
        } else {
            player.message("You swing at the dummy...")
            player.message("There is nothing more you can learn from hitting a dummy.")
        }
        wait(3)
    }
}
