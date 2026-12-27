package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.plugins.content.combat.CombatConfigs
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttackSupport.meleeHit
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.combat.soundToBystanders
import gg.rsmod.plugins.content.items.osrs.OsrsMeleeWeapons
import gg.rsmod.plugins.content.items.osrs.OsrsSfx
import gg.rsmod.plugins.content.items.osrs.SoulreaperAxe

on_timer(SoulreaperAxe.DECAY_TIMER) { SoulreaperAxe.decay(player) }

/* Soulreaper axe - Behead (rules in SoulreaperAxe). ADAPTED: the special's own sequence and graphic are not imported; the axe swing. */
SpecialAttacks.register(0, OsrsMeleeWeapons.SOULREAPER_AXE) {
    val stacks = SoulreaperAxe.consume(player)
    if (stacks == 0) {
        player.message("You have no soul stacks to consume.") // ADAPTED: the Wiki gives no line
        specialFailed()
        return@register
    }
    player.animate(CombatConfigs.getAttackAnimation(player))
    player.playSound(OsrsSfx.SOUL_REAPER_SPECIAL_ATTACK)
    player.soundToBystanders(OsrsSfx.SOUL_REAPER_SPECIAL_ATTACK)
    meleeHit(
        player,
        target,
        accuracy = SoulreaperAxe.beheadAccuracy(stacks),
        damage = SoulreaperAxe.beheadDamage(stacks),
        minFraction = SoulreaperAxe.beheadMinimum(stacks),
        traceSpecial = "behead",
    )
}
