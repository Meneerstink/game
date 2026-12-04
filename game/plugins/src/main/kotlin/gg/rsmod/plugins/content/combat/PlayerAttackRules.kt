package gg.rsmod.plugins.content.combat

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.HitType
import java.util.concurrent.CopyOnWriteArrayList

/**
 * N462 (ToA, ChatGPT-A 2026-11-06 22:59): content that makes a player's attack on an npc always land, or always land for the max
 * hit, decides it HERE - before [dealHit] rolls - instead of turning a miss into a hit at impact. Only then is the hit an ordinary
 * landed hit: damage map (points, loot, kill credit), XP and the attacker's style all follow the normal route. The POH combat dummy
 * and the Venenatis spiderlings use the same branch in [dealHit].
 */
object PlayerAttackRules {
    /**
     * [ACCURACY_SCALED] (RAIDTIJD-OSRS/06, ToA P2 Wardens): the attack always lands, but the damage is a share of the max hit set by
     * the attack roll - see [accuracyScaledRange].
     */
    enum class Rule { NORMAL, ACCURATE, MAX_HIT, ACCURACY_SCALED }

    /**
     * OSRS P2 Wardens (Weird Gloop OSRS DPS Calc, PlayerVsNPCCalc.applyP2WardensDamageModifier, main 04-12-2026; Jagex ToA balancing
     * 01-09-2022): a third of the npc's defence roll is taken off the attack roll; what is left maps linearly from 0..42,000 to a
     * 15..40 % modifier; the hit then rolls between max x modifier % and max x (modifier + 20) %.
     */
    fun accuracyScaledRange(maxHit: Int, attackRoll: Int, defenceRoll: Int): IntRange {
        val delta = (attackRoll - defenceRoll / 3).coerceAtLeast(0).toLong()
        val modifier = (15 + (25L * delta / 42_000L)).toInt().coerceIn(15, 40)
        return (maxHit * modifier / 100)..(maxHit * (modifier + 20) / 100)
    }

    private val rules = CopyOnWriteArrayList<(Player, Npc, HitType) -> Rule?>()

    /** A rule answers null (or [Rule.NORMAL]) for every attack it does not own. */
    fun register(rule: (player: Player, npc: Npc, hitType: HitType) -> Rule?) {
        rules += rule
    }

    fun of(
        player: Player,
        npc: Npc,
        hitType: HitType,
    ): Rule {
        for (rule in rules) {
            val answer = rule(player, npc, hitType)
            if (answer != null && answer != Rule.NORMAL) return answer
        }
        return Rule.NORMAL
    }
}
