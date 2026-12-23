package gg.rsmod.plugins.content.areas.kourend.lizardmen

import gg.rsmod.game.model.attr.AttributeKey

/**
 * The barriers between the chambers of the Lizardman Temple. Every pass heats a player's barriers up: the first three are free, the
 * next three do 10 damage each and those after that 20. A minute without passing takes one pass off again (OSRS Wiki 'Lizardman Temple').
 */
object MysticalBarrier {
    const val COOL_TICKS = 100
    const val PASSES_PER_COLOUR = 3
    private const val HOTTEST = 2 * PASSES_PER_COLOUR

    class Heat(var passes: Int, var since: Int)

    private val HEAT = AttributeKey<Heat>()

    fun passesAt(heat: Heat, cycle: Int): Int = (heat.passes - (cycle - heat.since) / COOL_TICKS).coerceAtLeast(0)

    /** The damage of a pass when the barrier was passed [passes] times already. */
    fun damage(passes: Int): Int = (passes / PASSES_PER_COLOUR).coerceAtMost(2) * 10

    /** Counts one pass of [player] and returns what it hurts. */
    fun pass(player: gg.rsmod.game.model.entity.Player): Int {
        val cycle = player.world.currentCycle
        val heat = player.attr[HEAT] ?: Heat(0, cycle)
        val before = passesAt(heat, cycle)
        player.attr[HEAT] = Heat((before + 1).coerceAtMost(HOTTEST), cycle)
        return damage(before)
    }
}
