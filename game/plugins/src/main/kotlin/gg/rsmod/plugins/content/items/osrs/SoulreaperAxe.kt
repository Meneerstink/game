package gg.rsmod.plugins.content.items.osrs

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.TimerKey
import gg.rsmod.plugins.api.EquipmentType
import gg.rsmod.plugins.api.ext.getEquipment

/**
 * Soulreaper axe (OSRS Wiki "Soulreaper axe" and the wiki DPS calculator, 26-12-2026; SPELER-20261225-20: its max hit missed both rules):
 * - Soul Stacks: every swing, also a miss, adds one after its own damage is calculated, up to five; each gives +6% Strength level,
 *   additive with the prayers and only for the axe itself; "one stack decaying every 50 ticks" without a swing. Stacks cost no health.
 * - Behead: no special attack energy; consumes all stacks (their Strength boost first) for +12% accuracy, +6% max hit and a minimum hit
 *   of 6% of the max hit per stack.
 */
object SoulreaperAxe {
    const val MAX_STACKS = 5
    const val DECAY_TICKS = 50

    val STACKS = AttributeKey<Int>(resetOnDeath = true)
    val DECAY_TIMER = TimerKey(resetOnDeath = true)

    fun isWielding(player: Player): Boolean = player.getEquipment(EquipmentType.WEAPON)?.id == OsrsMeleeWeapons.SOULREAPER_AXE

    fun stacks(player: Player): Int = player.attr[STACKS] ?: 0

    /** Strength levels on top of the prayer boost, from the current (visible) Strength [level]. */
    fun strengthBonus(player: Player, level: Int): Int = if (isWielding(player)) level * stacks(player) * 6 / 100 else 0

    fun afterSwing(player: Player) {
        if (!isWielding(player)) return
        player.attr[STACKS] = minOf(MAX_STACKS, stacks(player) + 1)
        player.timers[DECAY_TIMER] = DECAY_TICKS
    }

    fun decay(player: Player) {
        val left = stacks(player) - 1
        if (left <= 0) {
            player.attr.remove(STACKS)
        } else {
            player.attr[STACKS] = left
            player.timers[DECAY_TIMER] = DECAY_TICKS
        }
    }

    /** Behead: the stacks it was fired with; they are gone before its damage is calculated. */
    fun consume(player: Player): Int {
        val used = stacks(player)
        player.attr.remove(STACKS)
        player.timers.remove(DECAY_TIMER)
        return used
    }

    fun beheadAccuracy(stacks: Int): Double = (100 + 12 * stacks) / 100.0

    fun beheadDamage(stacks: Int): Double = (100 + 6 * stacks) / 100.0

    /** The minimum hit (6% of the plain max hit per stack) as a fraction of Behead's own max hit. */
    fun beheadMinimum(stacks: Int): Double = 6.0 * stacks / (100 + 6 * stacks)
}
