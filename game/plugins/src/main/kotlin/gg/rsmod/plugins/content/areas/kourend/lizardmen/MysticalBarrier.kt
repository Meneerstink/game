package gg.rsmod.plugins.content.areas.kourend.lizardmen

import gg.rsmod.game.message.impl.LocAddChangeMessage
import gg.rsmod.game.message.impl.UpdateZonePartialFollowsMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.LOC_ALIAS_ATTR
import gg.rsmod.game.model.attr.locAliasKey
import gg.rsmod.game.model.entity.Player

/**
 * The barriers between the chambers of the Lizardman Temple. Every pass heats a player's barrier up: the first three are free, the
 * next three do 10 damage each and those after that 20. A minute without passing takes one pass off again (OSRS Wiki 'Lizardman
 * Temple'). Everybody sees the colour of his own passes: green, orange or red; the world itself holds the green one, because a 667
 * multiloc cannot name ids above 65535 (as Mahogany Homes).
 */
object MysticalBarrier {
    const val COOL_TICKS = 100
    const val PASSES_PER_COLOUR = 3
    private const val HOTTEST = 2 * PASSES_PER_COLOUR

    /** Green; orange and red follow. */
    const val GREEN = 72400
    val COLOURS = GREEN..72402

    enum class Barrier(val tile: Tile, val rot: Int) {
        SOUTH(Tile(1292, 10092, 0), 0),
        FIRST(Tile(1297, 10096, 0), 3),
        SECOND(Tile(1308, 10096, 0), 1),
        THIRD(Tile(1317, 10096, 0), 3),
        FOURTH(Tile(1325, 10096, 0), 1),
    }

    class Heat(var passes: Int, var since: Int)

    private val HEAT = AttributeKey<MutableMap<Barrier, Heat>>()

    /** What a player's client shows now, with the map base it was sent for. */
    private val SHOWN = AttributeKey<Pair<Tile?, List<Int>>>()

    fun passesAt(heat: Heat, cycle: Int): Int = (heat.passes - (cycle - heat.since) / COOL_TICKS).coerceAtLeast(0)

    /** The damage of a pass when the barrier was passed [passes] times already. */
    fun damage(passes: Int): Int = (passes / PASSES_PER_COLOUR).coerceAtMost(2) * 10

    fun colour(passes: Int): Int = GREEN + (passes / PASSES_PER_COLOUR).coerceAtMost(2)

    private fun passes(player: Player, barrier: Barrier) = player.attr[HEAT]?.get(barrier)?.let { passesAt(it, player.world.currentCycle) } ?: 0

    /** Counts one pass of [player] and returns what it hurts. */
    fun pass(player: Player, barrier: Barrier): Int {
        val before = passes(player, barrier)
        val heats = player.attr[HEAT] ?: HashMap<Barrier, Heat>().also { player.attr[HEAT] = it }
        heats[barrier] = Heat((before + 1).coerceAtMost(HOTTEST), player.world.currentCycle)
        show(player)
        return damage(before)
    }

    /** Sends the colours when they changed or when the client built its map anew. */
    fun show(player: Player) {
        val base = player.lastKnownRegionBase ?: return
        val colours = Barrier.values().map { colour(passes(player, it)) }
        val now = Tile(base.x, base.z) to colours
        val before = player.attr[SHOWN]
        if (before == now || (before == null && colours.all { it == GREEN })) return
        player.attr[SHOWN] = now
        val aliases = player.attr[LOC_ALIAS_ATTR] ?: HashMap<Long, Int>().also { player.attr[LOC_ALIAS_ATTR] = it }
        Barrier.values().forEachIndexed { i, barrier ->
            val key = locAliasKey(barrier.tile, GREEN)
            if (colours[i] == GREEN) aliases.remove(key) else aliases[key] = colours[i]
            val local = base.toLocal(barrier.tile)
            if (local.x in 0 until 104 && local.z in 0 until 104) {
                player.write(UpdateZonePartialFollowsMessage(local.x shr 3, local.z shr 3, barrier.tile.height))
                player.write(LocAddChangeMessage(colours[i], (10 shl 2) or barrier.rot, (barrier.tile.chunkOffsetX shl 4) or (barrier.tile.chunkOffsetZ and 0x7)))
            }
        }
    }
}
