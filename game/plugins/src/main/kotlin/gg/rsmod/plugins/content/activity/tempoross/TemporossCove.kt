package gg.rsmod.plugins.content.activity.tempoross

import gg.rsmod.game.message.impl.LocAnimMessage
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.TileGraphic
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.ObjectType
import gg.rsmod.game.model.attr.MOVEMENT_RESTRICTION_ATTR
import gg.rsmod.game.model.entity.AreaSound
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.Projectile
import gg.rsmod.game.model.instance.InstancedMap
import gg.rsmod.game.model.instance.InstancedMapAttribute
import gg.rsmod.game.model.instance.InstancedMapConfiguration
import gg.rsmod.plugins.api.InterfaceDestination
import gg.rsmod.plugins.api.ext.closeInterface
import gg.rsmod.plugins.api.ext.message
import gg.rsmod.plugins.api.ext.playSound
import gg.rsmod.plugins.content.bosses.BossArena
import gg.rsmod.plugins.content.bosses.BossIds
import gg.rsmod.plugins.content.inter.osrsui.OsrsUiInterfaces

/** One player on board: what he has done this trip and what he is doing now. */
class Sailor(val player: Player) {
    var points = 0
    var tether: TemporossTether? = null
    var tetheredAt = 0

    /** The crate he put a fish in, and when. */
    var loading: TemporossCrate? = null
    var loadedAt = -1
    var stunnedUntil = -1
    internal val shown = HashMap<Int, Any>()
}

/**
 * One trip: a private copy of the cove's map square, the people aboard and everything placed in it. The fight itself is [fight].
 * Tiles are written as the donor has them (rev 241 template, z 2816-2879); the pinned map of the import has them 128 tiles further north.
 */
class TemporossCove private constructor(val world: World, private val map: InstancedMap, val crew: Int) {
    val sailors = LinkedHashMap<Player, Sailor>()
    val players: List<Player> get() = sailors.keys.toList()
    val fight = TemporossFight(this)
    var closed = false
        private set
    private val npcs = mutableListOf<Npc>()
    private val shiftX = map.area.bottomLeftX - MIN_X
    private val shiftZ = map.area.bottomLeftZ - MIN_Z

    operator fun contains(player: Player): Boolean = player in sailors

    fun contains(tile: Tile): Boolean = map.area.contains(tile)

    fun tile(x: Int, z: Int): Tile = Tile(x + shiftX, z + shiftZ, 0)

    fun tile(at: Pair<Int, Int>): Tile = tile(at.first, at.second)

    fun x(tile: Tile): Int = tile.x - shiftX

    fun z(tile: Tile): Int = tile.z - shiftZ

    /** The floor people can reach from the west ship; the sea has no collision of its own, so open tiles alone say nothing. */
    val floor: Set<Pair<Int, Int>> by lazy {
        val seen = linkedSetOf(ARRIVALS[0])
        val queue = ArrayDeque(seen)
        while (queue.isNotEmpty()) {
            val (x, z) = queue.removeFirst()
            for ((dx, dz) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
                val next = x + dx to z + dz
                if (next in seen || next.first !in MIN_X..MIN_X + 63 || next.second !in MIN_Z..MIN_Z + 63) continue
                val direction = direction(dx, dz)
                if (world.collision.isClipped(tile(next)) || !world.collision.canTraverse(tile(x, z), direction, false, false)) continue
                seen += next
                queue += next
            }
        }
        seen
    }

    // ---- looks and sounds (OSRS ids) ----

    fun message(text: String) = players.forEach { it.message(text) }

    fun animate(pawn: Pawn?, osrsSeq: Int) { if (pawn != null) BossIds.seq(osrsSeq)?.let { pawn.animate(it) } }

    fun sound(osrsSynth: Int) = BossIds.synth(osrsSynth)?.let { id -> players.forEach { it.playSound(id) } }

    fun areaSound(osrsSynth: Int, at: Tile, radius: Int = 10, delay: Int = 0) {
        BossIds.synth(osrsSynth)?.let { world.spawn(AreaSound(at, it, radius.coerceAtMost(15), 1, delay)) }
    }

    fun graphic(osrsSpot: Int, at: Tile, height: Int = 0, delay: Int = 0) {
        BossIds.spot(osrsSpot)?.let { world.spawn(TileGraphic(at, it, height, delay)) }
    }

    fun projectile(osrsSpot: Int, from: Tile, to: Tile, cycles: Int, startHeight: Int, endHeight: Int, angle: Int = 0) {
        val gfx = BossIds.spot(osrsSpot) ?: return
        world.spawn(Projectile.Builder().setTiles(start = from, target = to).setGfx(gfx = gfx).setHeights(startHeight = startHeight, endHeight = endHeight)
            .setSlope(angle = angle, steepness = 0).setTimes(delay = 0, lifespan = cycles).build())
    }

    fun animateLoc(obj: GameObject?, osrsSeq: Int) {
        val seq = BossIds.seq(osrsSeq) ?: return
        if (obj != null) players.forEach { it.write(LocAnimMessage(obj, seq)) }
    }

    // ---- scenery ----

    /** The scenery the map has on this tile (the decks of the ships are bridges: their scenery sits a plane higher). */
    fun mapLoc(at: Pair<Int, Int>): GameObject? = listOf(0, 1).firstNotNullOfOrNull { plane ->
        val tile = Tile(tile(at).x, tile(at).z, plane)
        world.getObject(tile, ObjectType.INTERACTABLE) ?: world.getObject(tile, ObjectType.DIAGONAL_INTERACTABLE)
    }

    fun place(osrsLoc: Int, at: Tile, rotation: Int = 0, type: Int = 10): DynamicObject? {
        val id = BossIds.loc(osrsLoc) ?: return null
        return DynamicObject(id, type, rotation, at).also { world.spawn(it) }
    }

    /** Another look for [obj] where it stands. */
    fun replace(obj: GameObject?, osrsLoc: Int): GameObject? = obj?.let { place(osrsLoc, it.tile, it.rot, it.type) } ?: obj

    fun remove(obj: GameObject?) { if (obj != null && obj.isSpawned(world)) world.remove(obj) }

    // ---- npcs ----

    fun spawn(osrsNpc: Int, at: Pair<Int, Int>, facing: Direction? = null): Npc? {
        val npc = Npc(BossIds.npc(osrsNpc) ?: return null, tile(at), world)
        npc.respawnOverride = false
        facing?.let { npc.setSpawnFacing(it) }
        if (!world.spawn(npc)) return null
        npcs += npc
        return npc
    }

    fun remove(npc: Npc?) {
        if (npc == null) return
        npcs.removeAll { it === npc }
        if (npc.isSpawned()) world.remove(npc)
    }

    fun owns(npc: Npc): Boolean = npcs.any { it === npc }

    // ---- people ----

    fun arrive(player: Player, index: Int) {
        val sailor = Sailor(player)
        sailors[player] = sailor
        player.attr[Tempoross.INSIDE] = true
        player.moveTo(tile(ARRIVALS[index % ARRIVALS.size]))
    }

    /** Back to the dock, whichever way he left. */
    fun leave(player: Player, move: Boolean = true) {
        val sailor = sailors.remove(player) ?: return
        fight.left(sailor)
        player.attr.remove(MOVEMENT_RESTRICTION_ATTR)
        player.attr.remove(Tempoross.INSIDE)
        player.interruptQueues()
        TemporossHud.close(player)
        Tempoross.dropCoveItems(player)
        if (move) player.moveTo(TemporossLobby.DOCK)
        if (sailors.isEmpty()) close()
    }

    fun tick() {
        // Out some other way: a teleport, a staff command, a death.
        for (player in players) {
            if (!player.isOnline) leave(player, move = false)
            else if (!contains(player.tile)) leave(player, move = false)
        }
        if (!closed) fight.tick()
    }

    fun close() {
        if (closed) return
        closed = true
        players.forEach { leave(it) }
        npcs.toList().forEach { remove(it) }
        world.instanceAllocator.release(world, map)
    }

    companion object {
        const val MIN_X = 47 * 64
        const val MIN_Z = 44 * 64

        /** The template square in the pinned OSRS cache (m47_46). */
        private val ARENA = BossArena("tempoross", MIN_X, 46 * 64, 8, 8, TemporossLobby.DOCK, planes = 4)
        val ARRIVALS = listOf(3035 to 2852, 3035 to 2851, 3038 to 2853)

        fun open(world: World, crew: Int): TemporossCove? {
            val chunks = ARENA.chunks(BossIds::region) ?: return null
            val config = InstancedMapConfiguration.Builder().setExitTile(TemporossLobby.DOCK).setBypassObjectChunkBounds(true)
                .addAttribute(InstancedMapAttribute.MANAGED_LIFETIME).build()
            val map = world.instanceAllocator.allocate(world, chunks, config) ?: return null
            return TemporossCove(world, map, crew)
        }

        fun direction(dx: Int, dz: Int): Direction = when {
            dx == 0 && dz > 0 -> Direction.NORTH
            dx > 0 && dz > 0 -> Direction.NORTH_EAST
            dx > 0 && dz == 0 -> Direction.EAST
            dx > 0 -> Direction.SOUTH_EAST
            dx == 0 && dz < 0 -> Direction.SOUTH
            dx < 0 && dz < 0 -> Direction.SOUTH_WEST
            dx < 0 && dz == 0 -> Direction.WEST
            dx < 0 -> Direction.NORTH_WEST
            else -> Direction.NONE
        }
    }
}
