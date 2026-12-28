package gg.rsmod.plugins.content.combat.strategy.magic

import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.NpcSkills
import gg.rsmod.plugins.api.Skills

/**
 * One rule for the stat-draining curse spells (Confuse, Weaken, Curse, Vulnerability, Enfeeble, Stun), used by player casts
 * (MagicCombatStrategy) and by npc attack conditions (`not_confused` ... , Void `Spell.canDrain`).
 *
 * OSRS Wiki Confuse / Weaken / Curse (raw wikitext 2026-09-14): "Reduces your opponent's attack by 5%" and "The spell can only be cast
 * if an opponent's stats haven't already been lowered, meaning you can not stack stat-reduction with multiple spells in a row."
 * The drain is the floored percentage of the base level; a spell may drain only while the current level is above base - drain.
 * SOURCE_GAP: Void's threshold uses the unfloored percentage (a 99 would allow a second 5% drain at -4); the floored rule is kept
 * because the wiki forbids stacking.
 */
object StatDrainRule {
    fun drainAmount(
        base: Int,
        percent: Int,
        boost: Double = 1.0,
    ): Int = (base * percent * boost / 100.0).toInt()

    fun canDrain(
        base: Int,
        current: Int,
        percent: Int,
        boost: Double = 1.0,
    ): Boolean = current > base - drainAmount(base, percent, boost)

    /** Whether [spell]'s stat drain may still lower [target] (false for spells without a stat drain). */
    fun canDrain(
        target: Pawn,
        spell: CombatSpell,
    ): Boolean {
        val effect = spell.effect as? SpellEffect.StatDrain ?: return false
        return when (target) {
            is Player -> canDrain(target.skills.getMaxLevel(effect.skill), target.skills.getCurrentLevel(effect.skill), effect.percent)
            is Npc -> {
                val index = npcSkill(effect.skill) ?: return false
                canDrain(target.stats.getMaxLevel(index), target.stats.getCurrentLevel(index), effect.percent)
            }
            else -> false
        }
    }

    /**
     * SKILLS-2812: whether a player may cast [spell] on [target]. 5% of a stat below 20 is 0, so Confuse, Weaken and Curse refused every
     * weak monster (the ones Magic is trained on from level 3) as "already lowered". Void compares with the unfloored 5%: a stat that is
     * not lowered can always be cast on; the drain is then nothing, the experience stays.
     */
    fun mayCast(
        target: Pawn,
        spell: CombatSpell,
    ): Boolean {
        if (canDrain(target, spell)) return true
        val effect = spell.effect as? SpellEffect.StatDrain ?: return false
        val (base, current) =
            when (target) {
                is Player -> target.skills.getMaxLevel(effect.skill) to target.skills.getCurrentLevel(effect.skill)
                is Npc -> npcSkill(effect.skill)?.let { target.stats.getMaxLevel(it) to target.stats.getCurrentLevel(it) } ?: return false
                else -> return false
            }
        return untouched(base, current, effect.percent)
    }

    /** The floored drain of [percent] is nothing and the stat stands at its base. */
    fun untouched(
        base: Int,
        current: Int,
        percent: Int,
    ): Boolean = drainAmount(base, percent) == 0 && current >= base

    fun npcSkill(skill: Int): Int? =
        when (skill) {
            Skills.ATTACK -> NpcSkills.ATTACK
            Skills.STRENGTH -> NpcSkills.STRENGTH
            Skills.DEFENCE -> NpcSkills.DEFENCE
            else -> null
        }
}
