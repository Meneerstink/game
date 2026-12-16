package gg.rsmod.plugins.content.combat.specialattack.weapons

import gg.rsmod.game.model.GearTrace
import gg.rsmod.plugins.content.combat.dealHit
import gg.rsmod.plugins.content.combat.formula.MeleeCombatFormula
import gg.rsmod.plugins.content.combat.specialattack.SpecialAttacks
import gg.rsmod.plugins.content.items.osrs.Voidwaker
import gg.rsmod.game.model.combat.CombatClass
import gg.rsmod.plugins.api.ext.isProtectedFrom
import gg.rsmod.plugins.content.mechanics.prayer.AncientCurses

/**
 * OSRS-IMPORT Voidwaker - Disrupt (rules in [Voidwaker]): a guaranteed magic-type hit of 50-150% of the melee max hit that
 * grants Magic experience - now through the shared special attack experience (SpecialAttackXp: the magic strategy's damage
 * experience, 0.2 Magic and 0.133 Hitpoints per damage point with the NPC multiplier, the same values this plugin added by hand).
 * Look: the imported OSRS sequence HUMAN_SPECIAL02_VOIDWAKER with FX_VOIDWAKER02_SPECIAL / FX_VOIDWAKER_IMPACT.
 */
SpecialAttacks.register(Voidwaker.SPECIAL_ENERGY, Items.VOIDWAKER) {
    val victim = target
    player.animate(gg.rsmod.plugins.content.items.osrs.OsrsSeq.HUMAN_SPECIAL02_VOIDWAKER)
    // OSRS FX_VOIDWAKER02_SPECIAL on the attacker and FX_VOIDWAKER_IMPACT on the target (fxpilot); heights ADAPTED (0).
    player.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.VOIDWAKER_SPECIAL)
    // OSRS Wiki "Voidwaker": the special plays 5027 superior_demonbane_cast and 6182 toa_wardens_square_thunder1_01 at the
    // same time (sound list + trivia, re-read 2026-09-18).
    player.playSound(gg.rsmod.plugins.content.items.osrs.OsrsSfx.SUPERIOR_DEMONBANE_CAST)
    player.playSound(gg.rsmod.plugins.content.items.osrs.OsrsSfx.TOA_WARDENS_SQUARE_THUNDER1)
    victim.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.VOIDWAKER_IMPACT)
    // Magic damage from the melee max hit: Protect from Melee does not apply, Protect from Magic does (x0.6 against a player,
    // the PvP protection-prayer reduction; Deflect Magic is applied by dealHit from the MAGIC hit type).
    val meleeMaxHit = MeleeCombatFormula.getMaxHitIgnoringMeleeProtection(player, victim)
    val (minimum, maximum) = Voidwaker.disruptRange(meleeMaxHit)
    val prayer =
        if (victim is Player && victim.isProtectedFrom(CombatClass.MAGIC) && !AncientCurses.deflects(victim, CombatClass.MAGIC)) 0.6 else 1.0
    val protectedMinimum = kotlin.math.floor(minimum * prayer).toInt()
    val protectedMaximum = kotlin.math.floor(maximum * prayer)
    GearTrace.event("GUARANTEED_HIT", player, victim) {
        "special=disrupt type=MAGIC meleeMax=$meleeMaxHit min=$protectedMinimum max=$protectedMaximum prayer=$prayer"
    }
    player.dealHit(
        target = victim,
        minHit = Voidwaker.minHitArgument(protectedMinimum),
        maxHit = protectedMaximum,
        landHit = true,
        delay = 1,
        hitType = HitType.MAGIC,
    )
}
