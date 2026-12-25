package gg.rsmod.plugins.content.skills.woodcutting

import gg.rsmod.game.model.Tile
import java.util.concurrent.ConcurrentHashMap

/**
 * OSRS Forestry tree timer (HERC-WOODCUTTING-FORESTRY-TIMER), taken over from rsmod 2
 * (content/skills/woodcutting/scripts/Woodcutting.kt:128-220 treeSwingDespawnTick / treeDespawnTick /
 * isTreeDespawnRequired, values configs/TreeLocs.kt:128-265 param despawn_time).
 *
 * Every tick in which someone cuts the tree adds 1 to its counter, every idle tick takes 1 off; at 0 the
 * timer is gone. More players on the same tree do not make it go faster (one shared "last cut" tick).
 * A successful log while the counter is at least the tree's despawn time fells the tree.
 * Trees without a despawn time (regular, achey, ivy, juniper) keep their old deplete chance.
 *
 * Our chop loop rolls once per [SWING_INTERVAL] ticks (same 4-tick cycle as OSRS), so the counter is
 * advanced lazily: a gap of up to [SWING_INTERVAL] ticks between swings counts as cut the whole time.
 */
object ForestryTimer {
    const val SWING_INTERVAL = 4

    /** rsmod TreeLocs param despawn_time (ticks). */
    val DESPAWN_TICKS: Map<TreeType, Int> =
        mapOf(
            TreeType.OAK to 45,
            TreeType.WILLOW to 50,
            TreeType.TEAK to 50,
            TreeType.MAPLE to 100,
            TreeType.MAHOGANY to 100,
            TreeType.YEW to 190,
            TreeType.MAGIC to 390,
            TreeType.HOLLOW to 60,
            TreeType.REDWOOD to 440, // OSRS Wiki "Redwood tree": 4 min 24 s
        )

    fun despawnTicks(tree: TreeType): Int = DESPAWN_TICKS[tree] ?: 0

    fun hasTimer(tree: TreeType): Boolean = despawnTicks(tree) > 0

    private class State(var objectId: Int, var activelyCutTicks: Int, var lastSwingCycle: Int)

    private val timers = ConcurrentHashMap<Tile, State>()

    /**
     * A swing on the tree [objectId] at [tile] at game cycle [now]. Returns the counter (ticks actively cut)
     * after this swing.
     */
    fun swing(tile: Tile, objectId: Int, now: Int): Int {
        val state = timers[tile]
        if (state == null || state.objectId != objectId) {
            timers[tile] = State(objectId, 0, now)
            return 0
        }
        val gap = now - state.lastSwingCycle
        if (gap <= 0) return state.activelyCutTicks
        state.lastSwingCycle = now
        // Within one swing cycle the tree was cut the whole gap (+1 per tick). A longer gap = this swing's
        // own cycle was cut (+SWING_INTERVAL) and the rest was idle (-1 per tick, rsmod treeDespawnTick).
        val delta = if (gap <= SWING_INTERVAL) gap else 2 * SWING_INTERVAL - gap
        // rsmod deletes the controller at <= 0; the next swing starts a new one at 0.
        state.activelyCutTicks = (state.activelyCutTicks + delta).coerceAtLeast(0)
        return state.activelyCutTicks
    }

    /** rsmod isTreeDespawnRequired: counter >= despawn_time. */
    fun despawnRequired(tile: Tile, tree: TreeType): Boolean {
        val state = timers[tile] ?: return false
        return state.activelyCutTicks >= despawnTicks(tree)
    }

    /** The tree fell (or was replaced): its timer ends. */
    fun clear(tile: Tile) {
        timers.remove(tile)
    }

    /** Counter for tests/inspection; 0 when there is no timer. */
    fun activelyCutTicks(tile: Tile): Int = timers[tile]?.activelyCutTicks ?: 0
}
