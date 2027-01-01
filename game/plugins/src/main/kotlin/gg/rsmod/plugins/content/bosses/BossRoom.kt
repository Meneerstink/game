package gg.rsmod.plugins.content.bosses

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Player

/**
 * A boss room on the real map that everybody shares. While nobody is inside, the boss waits there in its [resting] form (OSRS npc id and
 * tile). The first player inside starts the fight; when that player leaves or dies the fight goes on with the next one inside, and an
 * empty room starts over with a fresh boss.
 */
class BossRoom(
    val arena: BossArena,
    private val bounds: (Tile) -> Boolean,
    private val resting: List<Pair<Int, Tile>>,
    /** The sequence the resting form plays when the last player has left. */
    private val settle: Int? = null,
    /** Where a player must stand to start the fight (default: anywhere inside). */
    private val starts: (Tile) -> Boolean = { true },
    private val create: (Player, BossRoom) -> BossFight,
) {
    var fight: BossFight? = null
        private set
    private var tick = 0
    private var restAt = 0
    private var settling = false
    private val waiting = mutableListOf<Npc>()

    operator fun contains(tile: Tile) = bounds(tile)
    fun waits(npc: Npc) = waiting.any { it === npc }
    fun players(world: World): List<Player> = world.players.entries.filterNotNull().filter { it.isOnline && !it.isDead() && bounds(it.tile) }

    internal fun cycle(world: World) {
        tick++
        val inside = players(world)
        val running = fight
        if (running != null) {
            // CERBERUS-QUICKPASS (owner 1-1: "ik deed quick pass bij cerberus om wegg tegaan maar hij bleef me attacken"): OSRS Wiki "If no players
            // are in her chamber, she will return to her idle stance, fully restoring all lost hitpoints". Who is back where a fight does not
            // start ([starts]) has left the chamber.
            if (inside.none { starts(it.tile) }) {
                empty()
                settling = true
                rest(world)
                return
            }
            if (running.handsOver && inside.none { it === running.player && starts(it.tile) }) running.player = inside.first { starts(it.tile) }
            running.cycle()
            return
        }
        if (waiting.isEmpty()) {
            if (tick >= restAt) rest(world)
            return
        }
        val first = inside.firstOrNull { starts(it.tile) } ?: return
        clearWaiting(world)
        fight = create(first, this)
    }

    /** The boss is dead: everything of the fight goes, and the next one waits here in [respawnTicks]. */
    fun end(respawnTicks: Int) {
        empty()
        restAt = tick + respawnTicks
    }

    internal fun empty() {
        fight?.close()
        fight = null
    }

    private fun rest(world: World) {
        for ((osrs, at) in resting) {
            val id = BossIds.npc(osrs) ?: continue
            val npc = Npc(id, Tile(at), world)
            npc.respawnOverride = false
            if (!world.spawn(npc)) { println("PROBLEM BOSS ${arena.key}: npc $osrs does not fit at $at"); continue }
            waiting += npc
            if (settling) settle?.let(BossIds::seq)?.let { npc.animate(it) }
        }
        settling = false
    }

    private fun clearWaiting(world: World) {
        waiting.filter { it.isSpawned() }.forEach(world::remove)
        waiting.clear()
    }
}
