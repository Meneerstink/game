package gg.rsmod.plugins.content.mechanics.deadman.sigils

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.HitType
import gg.rsmod.plugins.api.ext.heal
import gg.rsmod.plugins.api.ext.hit
import gg.rsmod.plugins.api.ext.message

object SigilDots {
    private val CRIPPLED = AttributeKey<Boolean>()
    private val CURSED = AttributeKey<Boolean>()

    /** Called for a landed hit with a ranged / magic damage type. */
    fun onLanded(
        attacker: Player,
        target: Pawn,
        type: HitType,
    ) {
        when (SigilCombat.styleOf(type)) {
            SigilCombat.Style.RANGED ->
                if (Sigils.effective(attacker, Sigil.THE_RUTHLESS_RANGER) && roll(attacker)) {
                    SigilFx.proc(attacker, Sigil.THE_RUTHLESS_RANGER)
                    cripple(attacker, target)
                }
            SigilCombat.Style.MAGIC ->
                if (Sigils.effective(attacker, Sigil.THE_MENACING_MAGE) && roll(attacker)) {
                    SigilFx.proc(attacker, Sigil.THE_MENACING_MAGE)
                    curse(attacker, target)
                }
            else -> {}
        }
    }

    private fun roll(attacker: Player): Boolean = attacker.world.randomDouble() < SigilBalance.DOT_CHANCE

    private fun cripple(
        attacker: Player,
        target: Pawn,
    ) {
        if (target.attr[CRIPPLED] == true) return
        target.attr[CRIPPLED] = true
        if (target is Player) {
            target.runEnergy = Math.max(0.0, target.runEnergy - SigilBalance.RUTHLESS_ENERGY_DRAIN)
            // OSRS line (DMM video 3Gk3LFtZQbQ 01:04-02:14, SIGIL-TEKST-BRON): the crippled player reads it.
            target.message("${gg.rsmod.util.Misc.formatForDisplay(attacker.username)}'s Sigil of the Ruthless Ranger is rapidly draining your run energy.")
        }
        run(attacker, target, SigilBalance.RUTHLESS_DAMAGE.against(target), CRIPPLED, heal = false)
    }

    private fun curse(
        attacker: Player,
        target: Pawn,
    ) {
        if (target.attr[CURSED] == true) return
        target.attr[CURSED] = true
        // OSRS line (DMM video 3Gk3LFtZQbQ 06:48, SIGIL-TEKST-BRON): the cursed player reads it.
        if (target is Player) {
            target.message(
                "A Sigil of the Menacing Mage is draining your life force and feeding it to its master, " +
                    "${gg.rsmod.util.Misc.formatForDisplay(attacker.username)}.",
            )
        }
        run(attacker, target, SigilBalance.MENACING_DAMAGE.against(target), CURSED, heal = true)
    }

    /** Deals [total] damage in [SigilBalance.DOT_STEPS] hits (the remainder spread over the steps), one every [SigilBalance.DOT_STEP_TICKS] ticks (10 ticks = 6 seconds in all), then clears [flag]. */
    private fun run(
        attacker: Player,
        target: Pawn,
        total: Int,
        flag: AttributeKey<Boolean>,
        heal: Boolean,
    ) {
        attacker.world.queue {
            try {
                repeat(SigilBalance.DOT_STEPS) { i ->
                    val per = total * (i + 1) / SigilBalance.DOT_STEPS - total * i / SigilBalance.DOT_STEPS
                    wait(SigilBalance.DOT_STEP_TICKS)
                    if (target.isDead() || (target is Player && !target.isOnline)) return@queue
                    if (per == 0) return@repeat
                    val hit = target.hit(per, HitType.REGULAR_HIT, source = attacker)
                    if (heal) hit.addAction {
                        val damageDealt = hitmarks.sumOf { it.damage }
                        if (damageDealt > 0 && !attacker.isDead()) attacker.heal(damageDealt)
                    }
                }
            } finally {
                target.attr.remove(flag)
            }
        }
    }
}
