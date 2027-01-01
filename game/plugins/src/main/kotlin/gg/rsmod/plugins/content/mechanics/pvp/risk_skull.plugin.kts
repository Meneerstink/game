package gg.rsmod.plugins.content.mechanics.pvp

/**
 * Drives [RiskSkull.refreshIfChanged] once per cycle for every online player - the same repeating-timer
 * idiom `beginner_protection.plugin.kts`'s AFK guard and `wilderness.plugin.kts`'s danger check
 * already use for periodic per-player upkeep, reused here rather than inventing a new
 * inventory-changed event to hook every pickup/drop/equip point in the codebase directly.
 */
val riskSkullTimer = TimerKey()

on_login {
    player.timers[riskSkullTimer] = 1
}

on_timer(riskSkullTimer) {
    RiskSkull.refreshIfChanged(player)
    player.timers[riskSkullTimer] = 1
}

// Check the risk before starting combat, including secondary targets considered by can_attack.
can_attack { attacker, target ->
    val refusal = AttackRisk.refusal(attacker, target) ?: return@can_attack true
    if (world.plugins.notifyAttackRefusal && attacker is gg.rsmod.game.model.entity.Player) attacker.message(refusal)
    false
}
