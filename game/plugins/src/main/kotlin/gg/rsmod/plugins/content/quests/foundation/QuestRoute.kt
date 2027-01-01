package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.ladders.GenericLadders
import gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports
import java.io.File

/**
 * QUESTHELPER-PIJL (owner 2026-12-31: "pijltje van questhelper niet goed zeker met trappen dungeons noem maar op"): the way from the
 * player to a quest step's place over staircases, ladders, trapdoors and cave mouths.
 *
 * The map is a set of floors ("pockets": what can be walked without climbing) joined by the locs that move a player: the
 * [ObjectTeleports] table and the plain ladders and stairs of [GenericLadders], the same two that move a player who clicks them. The
 * ground of the surface counts as one pocket. The arrow points at the loc that starts the shortest chain of pockets to the goal.
 */
object QuestRoute {
    sealed class Route

    /** The goal is on the player's own floor. */
    object Direct : Route()

    /** First use the loc at [loc]. */
    class Via(val loc: Tile) : Route()

    /** No way is known from here (a boat, a quest's own trip): the arrow must not pretend there is one. */
    object Unknown : Route()

    internal class Way(val loc: Tile, val landing: Tile)

    /**
     * Ways that code of their own moves a player through, which neither table knows: the tunnel behind the Jaldraocht Pyramid (fork3_tail), and
     * data/cfg/quest_ways.tsv: the staircases and entrances bots climbed on the test server, each with where they came out (`waydump`).
     */
    private val EXTRA: List<Way>
        get() = recorded ?: load(File("./data/cfg/quest_ways.tsv"))

    @Volatile private var recorded: List<Way>? = null

    internal fun load(file: File): List<Way> {
        val rows = if (file.exists()) file.readLines().filter { it.isNotBlank() && !it.startsWith("#") } else emptyList()
        val ways = rows.map { row -> row.split('\t').map { it.toInt() }.let { Way(Tile(it[0], it[1], it[2]), Tile(it[3], it[4], it[5])) } }
        return (listOf(Way(Tile(3233, 2888, 0), Tile(3233, 9313, 0))) + ways).also {
            recorded = it
            byLoc = it.groupBy { way -> way.loc }
        }
    }

    @Volatile private var byLoc: Map<Tile, List<Way>> = emptyMap()

    /** The surface of the map ends below this; dungeons and closed-off places lie north of it. */
    private const val SURFACE_Z = 4160
    private const val MAX_TILES = 8000
    private const val MAX_POCKETS = 16
    private const val MAX_CACHED = 256
    private val OPENS = setOf("open", "pass", "pass-through", "go-through", "walk-through")
    private val WALL_SIDE = arrayOf(Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH)

    fun onSurface(tile: Tile): Boolean = tile.z < SURFACE_Z && tile.height == 0

    /** From the surface the way in depends on the goal only. */
    private val fromSurface = LinkedHashMap<Tile, Route>()

    private class Last(val goal: Tile, val pocket: Set<Tile>, val route: Route)

    private val LAST = AttributeKey<Last>()

    fun next(player: Player, goal: Tile): Route {
        val at = player.tile
        if (onSurface(at)) {
            if (onSurface(goal)) return Direct
            fromSurface[goal]?.let { return it }
            if (fromSurface.size > MAX_CACHED) fromSurface.clear()
            return wayIn(player.world, goal).also { fromSurface[goal] = it }
        }
        // The same floor as last time: the same answer, so a walk through a dungeon searches once.
        player.attr[LAST]?.let { if (it.goal == goal && at in it.pocket) return it.route }
        val pocket = pocket(player.world, at)
        val route = wayOn(player.world, at, pocket, goal)
        player.attr[LAST] = Last(goal, pocket, route)
        return route
    }

    /** From the surface to [goal]: walked back from the goal, floor by floor, until a floor that touches the surface. */
    internal fun wayIn(world: World, goal: Tile): Route {
        val seen = HashSet<Tile>()
        val queue = ArrayDeque(listOf(goal))
        var pockets = 0
        while (queue.isNotEmpty() && pockets < MAX_POCKETS) {
            val from = queue.removeFirst()
            if (from in seen) continue
            pockets++
            val pocket = if (from == goal) goalPocket(world, goal) else pocket(world, from)
            seen += pocket
            // A recorded way in is exact: the loc itself, also where the way back is another one.
            waysTo(pocket).minByOrNull { it.landing.getDistance(goal) }?.let { return Via(it.loc) }
            val ways = ways(world, pocket).sortedBy { it.loc.getDistance(goal) }
            // The way out of a ladder lands beside the ladder that leads in.
            ways.firstOrNull { onSurface(it.landing) }?.let { return Via(entryNear(world, it.landing, pocket) ?: it.landing) }
            ways.forEach { queue += it.landing }
        }
        return Unknown
    }

    /** From a floor that is not the surface ([pocket], where the player stands [at]): to the goal's floor, else out to the surface. */
    internal fun wayOn(world: World, at: Tile, pocket: Set<Tile>, goal: Tile): Route {
        if (beside(goal, pocket)) return Direct
        val toSurface = onSurface(goal)
        val seen = HashSet(pocket)
        var out: Tile? = null
        val queue = ArrayDeque<Way>()
        // [Way.loc] stays the first loc of the chain.
        ways(world, pocket).sortedBy { it.loc.getDistance(at) }.forEach { queue += it }
        var pockets = 1
        while (queue.isNotEmpty() && pockets < MAX_POCKETS) {
            val way = queue.removeFirst()
            if (onSurface(way.landing)) {
                if (toSurface) return Via(way.loc)
                if (out == null) out = way.loc
                continue
            }
            if (way.landing in seen) continue
            pockets++
            val next = pocket(world, way.landing)
            seen += next
            if (beside(goal, next)) return Via(way.loc)
            ways(world, next).forEach { queue += Way(way.loc, it.landing) }
        }
        return out?.let { Via(it) } ?: Unknown
    }

    private fun beside(goal: Tile, pocket: Set<Tile>): Boolean = goal in pocket || around(goal).any { it in pocket }

    private fun around(goal: Tile): List<Tile> = (-1..1).flatMap { x -> (-1..1).map { z -> Tile(goal.x + x, goal.z + z, goal.height) } } - goal

    /** The floor of [goal]; somebody in a cage or behind a counter stands where nobody can walk, then it is the floor beside him. */
    private fun goalPocket(world: World, goal: Tile): Set<Tile> =
        pocket(world, goal).takeIf { it.size > SMALL } ?: around(goal).map { pocket(world, it) }.maxByOrNull { it.size }!!

    private const val SMALL = 4

    /** Recorded ways from the surface that land on [pocket]. */
    private fun waysTo(pocket: Set<Tile>): List<Way> =
        EXTRA.filter { onSurface(it.loc) && beside(it.landing, pocket) } +
            ObjectTeleports.all().mapNotNull { entry ->
                val loc = entry.tile?.let { Tile(it.x, it.z, it.height) }?.takeIf { onSurface(it) } ?: return@mapNotNull null
                val landing = ObjectTeleports.destination(entry, entry.from?.let { Tile(it.x, it.z, it.height) } ?: loc)
                if (beside(landing, pocket)) Way(loc, landing) else null
            }

    /** The loc beside [landing] on the surface that leads back onto [pocket]. */
    private fun entryNear(world: World, landing: Tile, pocket: Set<Tile>): Tile? {
        val near = (-NEAR..NEAR).flatMap { dx -> (-NEAR..NEAR).map { dz -> Tile(landing.x + dx, landing.z + dz, landing.height) } }
        return near.flatMap { locs(world, it) }.flatMap { waysOf(world, it, landing) }.filter { beside(it.landing, pocket) }.minByOrNull { it.loc.getDistance(landing) }?.loc
    }

    private const val NEAR = 4

    /** Every way off [pocket]: the climbing and entering locs that touch it, with any side: a staircase is often two tiles wide or more. */
    private fun ways(world: World, pocket: Set<Tile>): List<Way> {
        val out = LinkedHashMap<Pair<Tile, Tile>, Way>()
        val height = pocket.first().height
        // The corner of a loc lies up to [LARGEST] tiles south-west of the side somebody stands at.
        val chunks = LinkedHashSet<Pair<Int, Int>>()
        pocket.forEach { for (dx in intArrayOf(-LARGEST, 1)) for (dz in intArrayOf(-LARGEST, 1)) chunks += (it.x + dx shr 3) to (it.z + dz shr 3) }
        for ((x, z) in chunks) {
            val chunk = world.chunks.get(Tile(x shl 3, z shl 3), createIfNeeded = true) ?: continue
            for (loc in chunk.getEntities<GameObject>(EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)) {
                if (loc.tile.height != height) continue
                val def = world.definitions.getNullable(ObjectDef::class.java, loc.id) ?: continue
                if (def.options.all { it == null } && loc.tile !in byLoc) continue
                val from = besideLoc(loc.tile, def.getRotatedWidth(loc), def.getRotatedLength(loc), pocket) ?: continue
                waysOf(world, loc, from).filter { it.landing !in pocket }.forEach { out.putIfAbsent(it.loc to it.landing, it) }
            }
        }
        return out.values.toList()
    }

    private const val LARGEST = 7

    /** A tile of [pocket] on or right beside a loc of [width] by [length] tiles, or null when the loc does not touch the pocket. */
    private fun besideLoc(loc: Tile, width: Int, length: Int, pocket: Set<Tile>): Tile? {
        for (x in -1..width) {
            for (z in -1..length) {
                val corner = (x == -1 || x == width) && (z == -1 || z == length)
                if (!corner) Tile(loc.x + x, loc.z + z, loc.height).let { if (it in pocket) return it }
            }
        }
        return null
    }

    private fun locs(world: World, tile: Tile): List<GameObject> =
        world.chunks.get(tile, createIfNeeded = true)
            ?.getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)
            .orEmpty()

    /** Where [loc] takes somebody who stands on [from], when it is a way to another floor: a middle staircase goes both up and down. */
    private fun waysOf(world: World, loc: GameObject, from: Tile): List<Way> {
        val def = world.definitions.getNullable(ObjectDef::class.java, loc.id) ?: return emptyList()
        if (recorded == null) EXTRA.size
        byLoc[loc.tile]?.let { return it }
        return def.options.filterNotNull().mapNotNull { option ->
            val entry = ObjectTeleports.find(loc.tile, listOf(loc.id), option, from)
            val landing =
                if (entry != null) {
                    ObjectTeleports.destination(entry, from)
                } else if (GenericLadders.isLadder(def)) {
                    GenericLadders.optionDirection(option)?.let { GenericLadders.destination(world, loc, from, it) }
                } else {
                    null
                }
            landing?.takeIf { it != from }?.let { Way(loc.tile, it) }
        }
    }

    /** The tiles that can be walked to from [start]; a shut door counts as open, a player opens it. */
    internal fun pocket(world: World, start: Tile): Set<Tile> {
        world.chunks.get(start, createIfNeeded = true)
        val seen = linkedSetOf(start)
        val queue = ArrayDeque(listOf(start))
        while (queue.isNotEmpty() && seen.size < MAX_TILES) {
            val tile = queue.removeFirst()
            for (dir in Direction.NESW) {
                val next = tile.step(dir)
                if (next in seen) continue
                // A part of the map nobody has been to yet is not loaded: without its walls the answer would be wrong for good.
                if (next.x shr 3 != tile.x shr 3 || next.z shr 3 != tile.z shr 3) world.chunks.get(next, createIfNeeded = true)
                if (!world.collision.canStep(tile, dir) && !door(world, tile, dir) && !door(world, next, dir.getOpposite())) continue
                seen += next
                queue += next
            }
        }
        return seen
    }

    /** Whether a door that can be opened stands on [tile]'s side towards [dir]. */
    private fun door(world: World, tile: Tile, dir: Direction): Boolean =
        locs(world, tile).any { loc ->
            val faces =
                when (loc.type) {
                    0 -> WALL_SIDE[loc.rot and 3] == dir
                    2 -> WALL_SIDE[loc.rot and 3] == dir || WALL_SIDE[(loc.rot + 1) and 3] == dir
                    9 -> true
                    else -> false
                }
            faces &&
                world.definitions.getNullable(ObjectDef::class.java, loc.id)?.options.orEmpty()
                    .any { ObjectTeleports.normalise(it) in OPENS }
        }
}
