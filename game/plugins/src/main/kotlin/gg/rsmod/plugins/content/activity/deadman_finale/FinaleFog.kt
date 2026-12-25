package gg.rsmod.plugins.content.activity.deadman_finale

import gg.rsmod.game.model.EntityType
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.entity.DynamicObject
import gg.rsmod.game.model.entity.GameObject

/**
 * The lethal fog. What it does: OSRS Wiki "Last Man Standing" (Fog), the only published numbers - "Players less than 16 tiles into the fog
 * will take 1-3 damage every other tick, ramping up over 6 ticks. Players 16 or more tiles into the fog will be subject to greater fog,
 * which can deal up to 10 damage every other tick." What it looks like: the 3x3 fog scenery that OSRS uses on Callisto's Den (47125),
 * a band of [BAND] tiles along the edge of the safe zone.
 */
object FinaleFog {
    const val DAMAGE_EVERY = 2
    private const val RAMP_TICKS = 6
    private const val GREATER_DEPTH = 16
    private const val LIGHT_MAX = 3
    private const val GREATER_MAX = 10
    private const val FOG_LOC = 63541
    private const val CELL = 3
    private const val BAND = 9
    private const val SCENERY = 10

    /** The hardest hit for someone [depth] tiles into the fog who has been in it for [ticks]. */
    fun maxDamage(depth: Int, ticks: Int): Int =
        when {
            depth <= 0 -> 0
            depth >= GREATER_DEPTH -> GREATER_MAX
            else -> (1 + (ticks - 1) * LIGHT_MAX / RAMP_TICKS).coerceIn(1, LIGHT_MAX)
        }

    /** The south-west tiles of the 3x3 fog cells that lie completely outside [safe], not further than [BAND] tiles from it. */
    fun cells(safe: SafeZone, whole: SafeZone = FinaleArea.ISLAND): Set<Tile> {
        val cells = LinkedHashSet<Tile>()
        for (x in whole.minX..whole.maxX step CELL) for (z in whole.minZ..whole.maxZ step CELL) {
            val nearest = (0 until CELL).flatMap { dx -> (0 until CELL).map { dz -> safe.depth(x + dx, z + dz) } }
            if (nearest.minOrNull()!! > 0 && nearest.minOrNull()!! <= BAND) cells += Tile(x, z)
        }
        return cells
    }

    private val shown = HashMap<Tile, GameObject>()

    fun show(world: World, safe: SafeZone) {
        val wanted = cells(safe)
        shown.keys.filter { it !in wanted }.forEach { tile -> shown.remove(tile)?.let { world.remove(it) } }
        wanted.filter { it !in shown && free(world, it) }.forEach { tile ->
            val fog = DynamicObject(FOG_LOC, SCENERY, 0, tile)
            world.spawn(fog)
            shown[tile] = fog
        }
    }

    /** Only over ground people can stand on; a tile with scenery of its own keeps that (two on one tile would replace each other). */
    private fun free(world: World, tile: Tile): Boolean =
        !world.collision.isClipped(tile.transform(1, 1)) &&
            world.chunks.get(tile, createIfNeeded = true)?.getEntities<GameObject>(tile, EntityType.STATIC_OBJECT, EntityType.DYNAMIC_OBJECT)?.none { it.type == SCENERY || it.type == 11 } != false

    fun clear(world: World) {
        shown.values.forEach { world.remove(it) }
        shown.clear()
    }
}
