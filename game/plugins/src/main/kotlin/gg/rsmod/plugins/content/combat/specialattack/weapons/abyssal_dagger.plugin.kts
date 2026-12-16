package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.game.model.GearTrace
import gg.rsmod.game.model.combat.StyleType
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.items.osrs.AbyssalDagger

/**
 * OSRS-IMPORT Abyssal dagger - Abyssal Puncture (rules and sources in [AbyssalDagger]): one attack roll against the
 * target's slash defence decides both hits; each hit rolls its own damage up to 85% of the max hit. Hit timing follows
 * this server's Dragon dagger special (second hit one tick later against NPCs). Look: the imported OSRS sequence
 * ABYSSAL_DAGGER_SPECIAL and spotanim ABYSSAL_DAGGER_SPECIAL_SPOTANIM; sound 2537 (puncture) as in the Zenyte-lineage special table.
 */
SpecialAttacks.register(AbyssalDagger.SPECIAL_ENERGY, *AbyssalDagger.IDS) {
    val victim = target
    player.animate(gg.rsmod.plugins.content.items.osrs.OsrsSeq.ABYSSAL_DAGGER_SPECIAL)
    player.playSound(Sfx.PUNCTURE)
    player.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.ABYSSAL_DAGGER_SPECIAL) // OSRS ABYSSAL_DAGGER_SPECIAL_SPOTANIM (fxpilot)
    val maxHit = MeleeCombatFormula.getMaxHit(player, victim, specialAttackMultiplier = AbyssalDagger.SPECIAL_DAMAGE)
    val accuracy = MeleeCombatFormula.getAccuracyAgainst(
        player,
        victim,
        specialAttackMultiplier = AbyssalDagger.SPECIAL_ACCURACY,
        defenceStyle = StyleType.SLASH,
    )
    val roll = world.randomDouble()
    val landHit = accuracy >= roll
    GearTrace.event("ACCURACY_ROLL", player, victim) {
        "special=abyssal-puncture strike=1 defence=slash accuracy=$accuracy roll=$roll landed=$landHit maxHit=$maxHit sharedHits=2"
    }
    for (i in 0 until 2) {
        val delay = if (victim.entityType.isNpc) i + 1 else 1
        player.dealHit(target = victim, maxHit = maxHit, landHit = landHit, delay = delay, hitType = HitType.MELEE)
    }
}
