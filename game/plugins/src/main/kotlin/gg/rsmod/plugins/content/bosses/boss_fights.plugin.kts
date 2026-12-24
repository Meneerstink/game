package gg.rsmod.plugins.content.bosses

/** The shared clock, attack rule and ways out of every private boss room (DONOR-2312-BAZEN-KLEIN, see [BossFights]). */
val bossFightTimer = TimerKey()

on_world_init {
    world.timers[bossFightTimer] = 1
    world.plugins.bindCanAttack { attacker, target -> BossFights.canAttack(attacker, target) }
}

on_timer(bossFightTimer) {
    BossFights.cycle(world)
    world.timers[bossFightTimer] = 1
}

on_player_death { BossFights.leave(player, moveOutside = false) }

on_logout { BossFights.leave(player, moveOutside = false) }

on_login {
    BossFights.recover(player)
    BossRetrieval.holder(player)?.let { player.message(it.reminder) }
}
