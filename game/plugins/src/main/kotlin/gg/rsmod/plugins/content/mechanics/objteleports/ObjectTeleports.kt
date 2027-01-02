package gg.rsmod.plugins.content.mechanics.objteleports

import com.google.gson.Gson
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.LockState
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.INTERACTING_OPT_ATTR
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Entity
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.api.ext.*
import gg.rsmod.plugins.content.mechanics.pvp.DeadmanTimerGate
import gg.rsmod.plugins.content.mechanics.pvp.SevenSecondAction
import java.nio.file.Files
import java.nio.file.Path

/**
 * Sourced object travel: rifts, cave and dungeon entrances, ladders, ropes, chains, trapdoors and
 * staircases whose destination is data rather than code.
 *
 * Every unbound rift, entrance and ladder used to answer "Nothing interesting happens." because the
 * only travel mechanisms were per-id plugins. The table at `data/cfg/object-teleports/` is
 * converted from Void's `data/**/*.teles.toml` (string ids resolved through Void's `*.objs.toml`;
 * quest, minigame and activity files excluded as parked scope). An entry only fires for the exact
 * object id (or its transform), tile and option it was recorded for, so an entry whose object is
 * absent from the revision-667 map can never move a player.
 *
 * Semantics follow Void `ObjectTeleports.teleportTile`: `near` = nearest tile of the area to the
 * player, `delta` = the player's own tile shifted, `to` = a fixed tile. Climbables play Void's
 * `climb_up` (828) / `climb_down` (827) with a 2-tick delay (`Stairs.kt`); everything else moves
 * after one tick.
 */
object ObjectTeleports {
    const val CLIMB_UP_ANIM = 828
    const val CLIMB_DOWN_ANIM = 827

    data class Point(
        val x: Int = 0,
        val z: Int = 0,
        val height: Int = 0,
    )

    data class Area(
        val width: Int = 1,
        val height: Int = 1,
    )

    data class Entry(
        val id: Int = -1,
        val name: String? = null,
        val option: String? = null,
        val tile: Point? = null,
        val to: Point? = null,
        val delta: Point? = null,
        val near: Area? = null,
        val source: String? = null,
        /** Where the player stands to use it: an obstacle crossed both ways has one entry per side, the nearest side wins. */
        val from: Point? = null,
        val skill: Int? = null,
        val level: Int = 1,
    )

    private class Table(
        val teleports: List<Entry>? = null,
    )

    private var byTile: Map<Int, List<Entry>> = emptyMap()

    val size: Int get() = byTile.values.sumOf { it.size }

    fun load(path: Path): Int {
        val table = Files.newBufferedReader(path).use { Gson().fromJson(it, Table::class.java) }
        load(table.teleports.orEmpty())
        return size
    }

    /**
     * Every `*.json` table in [dir]: the Void conversion (object-teleports.json) plus the sourced additions per family
     * (2026-10-03 obstacle sweep: ladders / stairs / entrances the Void table lacks; each entry names its source).
     */
    fun loadAll(dir: Path): Int {
        val files = Files.list(dir).use { s -> s.filter { it.fileName.toString().endsWith(".json") }.sorted().collect(java.util.stream.Collectors.toList()) }
        load(files.flatMap { f -> Files.newBufferedReader(f).use { Gson().fromJson(it, Table::class.java) }.teleports.orEmpty() })
        return size
    }

    fun load(entries: List<Entry>) {
        byTile = entries.filter { it.tile != null && it.id >= 0 }.groupBy { key(it.tile!!.x, it.tile.z, it.tile.height) }
    }

    /**
     * Keeps only entries whose object id exists in this cache and still advertises the recorded
     * option; returns the rejected entries so the caller can report each one by name.
     */
    fun retainValid(optionsOf: (Int) -> List<String?>?): List<Entry> {
        val rejected = mutableListOf<Entry>()
        byTile =
            byTile.mapValues { (_, entries) ->
                entries.filter { entry ->
                    val wanted = normalise(entry.option)
                    val options = optionsOf(entry.id)
                    val ok = options != null && options.any { normalise(it) == wanted || (normalise(it) == "climb" && wanted.startsWith("climb-")) }
                    if (!ok) rejected += entry
                    ok
                }
            }.filterValues { it.isNotEmpty() }
        return rejected
    }

    /** The options of loc [id] and of everything it can look like: a loc with a varbit often has none itself (the Kalphite tunnel 48802). */
    fun optionsOf(definitions: gg.rsmod.game.fs.DefinitionSet, id: Int): List<String?>? {
        val def = definitions.getNullable(ObjectDef::class.java, id) ?: return null
        return def.options.toList() + def.transforms.orEmpty().distinct().flatMap { definitions.getNullable(ObjectDef::class.java, it)?.options.orEmpty().toList() }
    }

    /**
     * Drops table entries whose source tile does not contain that object in the loaded 667
     * landscape. Void's source table predates this cache and contains stale placements; retaining
     * those entries would make them look handled while they can never be clicked.
     */
    fun retainPlaced(isPlaced: (Entry) -> Boolean): List<Entry> {
        val rejected = mutableListOf<Entry>()
        byTile =
            byTile.mapValues { (_, entries) ->
                entries.filter { entry ->
                    if (isPlaced(entry)) true else { rejected += entry; false }
                }
            }.filterValues { it.isNotEmpty() }
        return rejected
    }

    /**
     * Does [placed], the object the map has on the entry's tile, make the entry reachable? Itself, or the shut half of it: a trapdoor
     * lies shut on the map, so its opened half (which has the Climb-down) is only there once somebody opened it.
     */
    fun standsFor(
        entry: Entry,
        placed: Int?,
        closedToOpened: Map<Int, Int>,
    ): Boolean = placed != null && (placed == entry.id || closedToOpened[placed] == entry.id)

    fun normalise(option: String?): String = option?.trim()?.lowercase()?.replace(' ', '-') ?: ""

    fun entriesAt(tile: Tile): List<Entry> = byTile[key(tile.x, tile.z, tile.height)].orEmpty()

    /** Every retained entry (the debug toolkit's world scan checks where each one lands). */
    fun all(): List<Entry> = byTile.values.flatten()

    /** The entry recorded for this object id set, tile and option; null when the data has none. */
    fun find(
        tile: Tile,
        ids: Collection<Int>,
        option: String?,
        player: Tile? = null,
    ): Entry? {
        val wanted = normalise(option)
        val matches = entriesAt(tile).filter { it.id in ids && normalise(it.option) == wanted }
        if (player == null) return matches.firstOrNull()
        return matches.minByOrNull { e ->
            val f = e.from ?: return@minByOrNull 0
            (if (f.height != player.height) 1000 else 0) + maxOf(Math.abs(f.x - player.x), Math.abs(f.z - player.z))
        }
    }

    fun destination(
        entry: Entry,
        from: Tile,
    ): Tile {
        val to = entry.to
        val delta = entry.delta
        val near = entry.near
        return when {
            to != null && near != null ->
                Tile(
                    from.x.coerceIn(to.x, to.x + near.width - 1),
                    from.z.coerceIn(to.z, to.z + near.height - 1),
                    to.height,
                )
            delta != null -> Tile(from.x + delta.x, from.z + delta.z, from.height + delta.height)
            to != null -> Tile(to.x, to.z, to.height)
            else -> from
        }
    }

    /** Void `Stairs.isLadder`: travel through these plays the climb animation. */
    fun isClimbable(name: String): Boolean {
        val compact = name.replace(" ", "")
        return name.contains("ladder", true) || name.contains("rope", true) || name.contains("chain", true) ||
            name.contains("vine", true) || compact.equals("trapdoor", true) || compact.equals("manhole", true)
    }

    /**
     * Handles option [opt] (1-based) on [obj] when the table has an entry for it. A "Climb" option
     * with both directions recorded opens Void's up/down choice.
     */
    fun tryTeleport(
        player: Player,
        obj: GameObject,
        opt: Int,
    ): Boolean {
        val defs = player.world.definitions
        val transformed = obj.getTransform(player)
        // A loc that is hidden for this player (its varbit gives no form) has nothing to use.
        val def = defs.getNullable(ObjectDef::class.java, transformed) ?: return false
        val option = def.options.getOrNull(opt - 1) ?: return false
        val ids = setOf(transformed, obj.id)
        find(obj.tile, ids, option, player.tile)?.let {
            if (it.skill != null && player.skills.getCurrentLevel(it.skill) < it.level) {
                val name = gg.rsmod.plugins.api.Skills.getSkillName(player.world, it.skill)
                player.message("You need a $name level of ${it.level} to do that.")
                return true
            }
            travel(player, def.name, it)
            return true
        }
        // SWEEP-LOCS-LADDERS 13: 667-only stairs/ladders (not in OSRS) answer with the owner's line instead of 'Nothing interesting'.
        if (find(obj.tile, ids, "climb-up") == null && find(obj.tile, ids, "climb-down") == null &&
            UnavailableAreas.isUnavailable(ids, obj.tile.x, obj.tile.z, obj.tile.height)
        ) {
            player.message(UnavailableAreas.MESSAGE)
            return true
        }
        if (normalise(option) != "climb") {
            return false
        }
        val up = find(obj.tile, ids, "climb-up")
        val down = find(obj.tile, ids, "climb-down")
        when {
            up != null && down != null ->
                player.queue {
                    when (options("Go up the stairs.", "Go down the stairs.", "Never mind.", title = "What would you like to do?")) {
                        1 -> travel(player, def.name, up)
                        2 -> travel(player, def.name, down)
                    }
                }
            up != null -> travel(player, def.name, up)
            down != null -> travel(player, def.name, down)
            else -> return false
        }
        return true
    }

    /** A size-1 pawn can leave [tile] in at least one direction. */
    private fun standable(
        world: gg.rsmod.game.model.World,
        tile: Tile,
    ): Boolean = gg.rsmod.game.model.Direction.NESW.any { world.collision.canTraverse(tile = tile, direction = it, projectile = false, water = false) }

    /**
     * Night run 26-12: 27 sourced landings lie on a tile the 667 map blocks (scan + bots: both Port Sarim ladders, Waterbirth), so the
     * player was stuck there. Such a landing becomes the nearest free tile, first of all the one right above/below the player: that one
     * is inside the same building.
     */
    internal fun landing(
        to: Tile,
        from: Tile,
        radius: Int = 3,
        free: (Tile) -> Boolean,
    ): Tile {
        if (free(to)) return to
        val under = Tile(from.x, from.z, to.height)
        val near =
            (-radius..radius).flatMap { dx -> (-radius..radius).map { dz -> to.transform(dx, dz) } }
                .sortedWith(compareBy({ maxOf(Math.abs(it.x - to.x), Math.abs(it.z - to.z)) }, { Math.abs(it.x - from.x) + Math.abs(it.z - from.z) }))
        // On the same floor that tile is where he stands already: he went nowhere (the Tall tree at 2770,3683).
        val inside = under.takeIf { from.height != to.height && maxOf(Math.abs(it.x - to.x), Math.abs(it.z - to.z)) <= radius && free(it) }
        return inside ?: near.firstOrNull(free) ?: to
    }

    /**
     * For hand-written handlers bound to an object id that only implement some of that id's tiles:
     * the remaining tiles fall through to the table instead of silently doing nothing.
     */
    fun fallback(player: Player): Boolean {
        val obj = player.getInteractingGameObj()
        val opt = player.attr[INTERACTING_OPT_ATTR] ?: return false
        if (tryTeleport(player, obj, opt)) {
            return true
        }
        player.message(Entity.NOTHING_INTERESTING_HAPPENS)
        return false
    }

    /**
     * A boat or canoe instead of a door or a ladder. Deadman (OSRS Wiki): non-teleport transport always opens the 7-second timer first, as
     * every charter, ferry and carpet does; the boats of this table left at once (night run 31-12).
     */
    internal fun isTransport(entry: Entry): Boolean = normalise(entry.option) in setOf("travel", "board")

    private fun travel(
        player: Player,
        name: String,
        entry: Entry,
    ) {
        if (isTransport(entry)) {
            DeadmanTimerGate.requestRoute(player, SevenSecondAction.Kind.TRANSPORT) { go(player, name, entry) }
        } else {
            go(player, name, entry)
        }
    }

    private fun go(
        player: Player,
        name: String,
        entry: Entry,
    ) {
        // 01-01-2027: two pieces of Tolna's rift and the cave of Ungael led to a map square we do not have; the player stood in the void.
        if (!gg.rsmod.plugins.content.cmd.TestLib.mapped(player.world, destination(entry, player.tile))) {
            player.message(UnavailableAreas.MESSAGE)
            return
        }
        val climb = isClimbable(name)
        val down = normalise(entry.option) == "climb-down" || entry.name?.endsWith("_down") == true
        player.lockingQueue(lockState = LockState.FULL) {
            if (climb) {
                player.animate(if (down) CLIMB_DOWN_ANIM else CLIMB_UP_ANIM)
                wait(2)
            } else {
                wait(1)
            }
            val from = player.tile
            val to = destination(entry, from)
            player.world.chunks.get(to) // collision of a floor nobody visited yet
            player.moveTo(landing(to, from) { standable(player.world, it) })
        }
    }

    private fun key(
        x: Int,
        z: Int,
        height: Int,
    ): Int = (height shl 30) or (x shl 15) or z
}
