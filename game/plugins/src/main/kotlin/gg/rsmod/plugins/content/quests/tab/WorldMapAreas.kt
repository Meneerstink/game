package gg.rsmod.plugins.content.quests.tab

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import java.nio.ByteBuffer

/** What the world map shows: the source squares of every map area (index 23 "details", client WorldMapArea.decode). */
object WorldMapAreas {
    private const val WORLD_MAP_INDEX = 23
    private const val DUNGEON_OFFSET = 6400

    private class Chunk(val x: IntRange, val z: IntRange)

    @Volatile private var chunks: List<Chunk>? = null

    fun decode(data: ByteArray): List<Pair<IntRange, IntRange>> {
        val b = ByteBuffer.wrap(data)
        repeat(2) { while (b.get().toInt() != 0) Unit }
        b.position(b.position() + 11)
        return List(b.get().toInt() and 0xFF) {
            b.get()
            val v = IntArray(8) { b.short.toInt() and 0xFFFF }
            (v[0]..v[2]) to (v[1]..v[3])
        }
    }

    private fun load(world: World): List<Chunk> =
        chunks ?: runCatching {
            world.filestore.index(WORLD_MAP_INDEX).archive("details")!!.files().mapNotNull { it.data }
                .flatMap { decode(it) }.map { Chunk(it.first, it.second) }
        }.getOrDefault(emptyList()).also { chunks = it }

    fun contains(world: World, tile: Tile): Boolean = load(world).any { tile.x in it.x && tile.z in it.z }

    /** The tile the map can show for [tile]: itself, else the surface above a dungeon, else null (no map has this place). */
    fun visible(world: World, tile: Tile): Tile? {
        if (load(world).isEmpty() || contains(world, tile)) return tile
        val above = Tile(tile.x, tile.z - DUNGEON_OFFSET)
        return above.takeIf { tile.z in 8960..10495 && contains(world, it) }
    }
}
