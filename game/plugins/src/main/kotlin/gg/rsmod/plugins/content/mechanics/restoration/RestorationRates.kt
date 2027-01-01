package gg.rsmod.plugins.content.mechanics.restoration

import gg.rsmod.plugins.content.mechanics.deadman.sigils.SigilBalance
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigils
import gg.rsmod.plugins.content.mechanics.deadman.sigils.Sigil
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.api.ext.hasEquipped
import gg.rsmod.plugins.content.mechanics.prayer.Prayer
import gg.rsmod.plugins.content.mechanics.prayer.Prayers

/**
 * Natural restoration: one level of each lowered stat and one life point per minute (100 ticks), and one level of each
 * boosted non-combat stat back down per minute.
 *
 * The Rapid prayers (owner audit 2026-09-22: "Rapid Restore/Heal/Renewal kunnen worden aangezet ... maar ik vond geen
 * daadwerkelijke herstelwerking") speed that up:
 * - Rapid Restore: lowered stats return twice as fast. Life points, Prayer and boosted stats are untouched
 *   (OSRS Wiki "Rapid Restore").
 * - Rapid Heal: life points return twice as fast (OSRS Wiki "Rapid Heal").
 * - Rapid Renewal: life points return five times as fast (RuneScape Wiki "Rapid Renewal", 2010-2012: "Restores life
 *   points at 5x the normal rate"); it replaces Rapid Heal rather than stacking with it.
 *
 * The timer runs every [STEP] ticks and each channel accumulates progress, so a rate change takes effect within one step
 * and a prayer switched on mid-minute is credited for exactly the time it was on.
 */
object RestorationRates {
    const val STEP = 10
    const val CYCLE = 100

    private val LOWERED_PROGRESS = AttributeKey<Int>()
    private val BOOSTED_PROGRESS = AttributeKey<Int>()
    private val LIFE_PROGRESS = AttributeKey<Int>()

    fun loweredStatRate(player: Player): Int = if (Prayers.isActive(player, Prayer.RAPID_RESTORE)) 2 else 1

    // OSRS Wiki "Hitpoints cape": "natural Hitpoint restoration rate is doubled. The effect does not stack with Rapid Heal" (the max
    // cape carries it too) - the same doubling as Rapid Heal, not on top of it.
    fun lifePointRate(player: Player): Int =
        when {
            // Rapid Renewal is faster than the sigil: attuning Resilience must never slow it down.
            Prayers.isActive(player, Prayer.RAPID_RENEWAL) -> 5
            Sigils.effective(player, Sigil.RESILIENCE) -> SigilBalance.RESILIENCE_RATE
            // N463 Rejuvenation: "Hitpoints regenerate 3x faster."
            gg.rsmod.plugins.content.mechanics.prayer.RuinousPowers.rejuvenation(player) -> 3
            Prayers.isActive(player, Prayer.RAPID_HEAL) -> 2
            gg.rsmod.plugins.content.skills.SkillcapePerks.worn(player, gg.rsmod.plugins.content.skills.Skillcapes.CONSTITUTION) -> 2
            else -> 1
        }

    /** Adds one step at [rate] to [key]; returns how many whole restorations are due now. */
    private fun advance(
        player: Player,
        key: AttributeKey<Int>,
        rate: Int,
        cycle: Int = CYCLE,
    ): Int {
        val total = (player.attr[key] ?: 0) + STEP * rate
        player.attr[key] = total % cycle
        return total / cycle
    }

    fun loweredDue(player: Player): Int = advance(player, LOWERED_PROGRESS, loweredStatRate(player))

    // Fixed-point progress preserves a part of a tick when attuning or unattuning Preservation.
    fun boostDecayUnits(player: Player): Int =
        if (Sigils.effective(player, Sigil.PRESERVATION)) SigilBalance.PRESERVATION_DECAY_UNITS else SigilBalance.PRESERVATION_DECAY_DIVISOR

    fun boostedDue(player: Player): Int =
        advance(player, BOOSTED_PROGRESS, boostDecayUnits(player), CYCLE * SigilBalance.PRESERVATION_DECAY_DIVISOR)

    fun lifeDue(player: Player): Int = advance(player, LIFE_PROGRESS, lifePointRate(player)) * lifePointAmount(player)

    /**
     * Hitpoints per natural restoration. OSRS Wiki "Regen bracelet": "it doubles the player's natural Hitpoints regeneration amount,
     * healing 2 Hitpoints per minute instead of the standard 1 ... stacks with either the Rapid Heal prayer or with the Hitpoints
     * cape" (2 per 30 s): the amount doubles, not the rate. The bracelet did nothing here until the audit of 25-12.
     */
    fun lifePointAmount(player: Player): Int = if (player.hasEquipped(EquipmentType.GLOVES, Items.REGEN_BRACELET)) 2 else 1

    /**
     * [life] natural Hitpoints up to the maximum, or [decay] back down when above it. OSRS Wiki "Hitpoints": "Boosted hitpoints
     * levels above a player's maximum Hitpoints level decay at a rate of one per minute, identically to other temporary boosts";
     * the regen bracelet and the Rapid prayers do not speed that up. They never decayed here until 31-12.
     */
    fun regenerateLife(player: Player, life: Int, decay: Int) {
        val above = player.getCurrentLifepoints() - player.getMaximumLifepoints()
        when {
            above > 0 && decay > 0 -> player.alterLifepoints(-minOf(decay, above))
            above < 0 && life > 0 -> player.alterLifepoints(life)
        }
    }

    /** Ticks until the next natural life point at the current rate (Regeneration Meter); -1 when the timer is not running. */
    fun ticksUntilLifeRestore(player: Player): Int {
        if (!player.timers.has(gg.rsmod.game.model.timer.STAT_RESTORE)) return -1
        return player.timers[gg.rsmod.game.model.timer.STAT_RESTORE] + stepsLeft(player.attr[LIFE_PROGRESS] ?: 0, lifePointRate(player)) * STEP
    }

    /** Whole steps after the next one until a channel at [progress] is full. */
    fun stepsLeft(progress: Int, rate: Int): Int = (CYCLE - progress + STEP * rate - 1) / (STEP * rate) - 1

    /** Ticks one natural life point takes at the current rate. */
    fun lifeCycle(player: Player): Int = maxOf(STEP, CYCLE / lifePointRate(player))

    /** N463 Rejuvenation (OSRS Wiki): switching it on or off restarts the Hitpoints timer from zero at the new rate. */
    fun restartLifeTimer(player: Player) {
        player.attr[LIFE_PROGRESS] = 0
    }

    /**
     * Ticks until the next lowered stat comes back one level, read from the running [STAT_RESTORE] timer and the lowered
     * channel's progress at the current rate (Boosts Information overlay). -1 when the timer is not running.
     */
    /** Ticks until the next boosted non-combat stat drops one level (including Preservation). -1 = not running. */
    fun ticksUntilBoostedRestore(player: Player): Int {
        if (!player.timers.has(gg.rsmod.game.model.timer.STAT_RESTORE)) return -1
        val nextStep = player.timers[gg.rsmod.game.model.timer.STAT_RESTORE]
        val missing = CYCLE * SigilBalance.PRESERVATION_DECAY_DIVISOR - (player.attr[BOOSTED_PROGRESS] ?: 0)
        val progressPerStep = STEP * boostDecayUnits(player)
        val steps = (missing + progressPerStep - 1) / progressPerStep
        return nextStep + (steps - 1) * STEP
    }

    fun ticksUntilLoweredRestore(player: Player): Int {
        if (!player.timers.has(gg.rsmod.game.model.timer.STAT_RESTORE)) return -1
        val nextStep = player.timers[gg.rsmod.game.model.timer.STAT_RESTORE]
        val perStep = STEP * loweredStatRate(player)
        val missing = CYCLE - (player.attr[LOWERED_PROGRESS] ?: 0)
        val steps = (missing + perStep - 1) / perStep
        return nextStep + (steps - 1) * STEP
    }
}
