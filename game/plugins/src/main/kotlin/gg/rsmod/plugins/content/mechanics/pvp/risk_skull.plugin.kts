package gg.rsmod.plugins.content.mechanics.pvp

/**
 * Drives [RiskSkull.refresh] once per cycle for every online player - the same repeating-timer
 * idiom `beginner_protection.plugin.kts`'s AFK guard and `wilderness.plugin.kts`'s danger check
 * already use for periodic per-player upkeep, reused here rather than inventing a new
 * inventory-changed event to hook every pickup/drop/equip point in the codebase directly.
 */
val riskSkullTimer = TimerKey()

on_login {
    player.timers[riskSkullTimer] = 1
}

on_timer(riskSkullTimer) {
    RiskSkull.refresh(player)
    player.timers[riskSkullTimer] = 1
}

// DMM-OSRS-GELIJK/40: attacking a player needs 100,000 GP at risk; also covers spells, splash hits and an order to a familiar.
can_attack { attacker, target ->
    if (attacker !is gg.rsmod.game.model.entity.Player || target !is gg.rsmod.game.model.entity.Player || !AttackRisk.blocks(attacker, target)) return@can_attack true
    if (world.plugins.notifyAttackRefusal) attacker.message(AttackRisk.REFUSAL)
    false
}
