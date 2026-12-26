package gg.rsmod.game.model.collision

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.GameObject
import gg.rsmod.game.model.region.Chunk
import gg.rsmod.game.model.region.ChunkSet

/**
 * @author Tom <rspsmods@gmail.com>
 */
class CollisionManager(
    val chunks: ChunkSet,
    val createChunksIfNeeded: Boolean = true,
) {
    fun isClipped(tile: Tile): Boolean = chunks.get(tile, createChunksIfNeeded)!!.isClipped(tile)

    fun isBlocked(
        tile: Tile,
        direction: Direction,
        projectile: Boolean,
    ): Boolean = chunks.get(tile, createChunksIfNeeded)!!.isBlocked(tile, direction, projectile)

    /** Whether [tile] is shut on all four sides, as a tile covered by solid scenery is. */
    fun isClosedOff(tile: Tile): Boolean = Direction.NESW.all { isBlocked(tile, it, projectile = false) }

    fun canTraverse(
        tile: Tile,
        direction: Direction,
        projectile: Boolean,
        water: Boolean,
    ): Boolean {
        val chunk = chunks.get(tile, createChunksIfNeeded)!!

        if (water) {
            return chunk.isWater(tile)
        }

        if (chunk.isBlocked(tile, direction, projectile)) {
            return false
        }

        if (direction.isDiagonal()) {
            direction.getDiagonalComponents().forEach { other ->
                val diagonalTile = tile.step(other)
                val diagonalChunk = chunks.get(diagonalTile, createChunksIfNeeded)!!
                if (diagonalChunk.isBlocked(diagonalTile, other.getOpposite(), projectile)) {
                    return false
                }
            }
        }

        return true
    }

    /**
     * Whether a pawn standing on [tile] may take one step in [direction]: it may leave [tile] that way AND enter the next tile
     * from the opposite side. [canTraverse] alone asks only the tile being left, and solid scenery (trees, rocks - CollisionUpdate
     * type 10/11/22) flags only its own tiles, so a forced move checked with it could put a player inside a tree (Deadman audit
     * 2026-09-28: Sulphur Lizard knockback, ROOT_CAUSES 68/77). Use this for every forced move, placement or flood fill.
     */
    fun canStep(
        tile: Tile,
        direction: Direction,
    ): Boolean =
        canTraverse(tile, direction, projectile = false, water = false) &&
            canTraverse(tile.step(direction), direction.getOpposite(), projectile = false, water = false)

    /**
     * Whether a [width] x [length] body with its south-west corner on [tile] may take one step in [direction]. [clipNode] asks
     * each tile being left, [clipLink] the tile being entered (solid scenery flags only its own tiles).
     *
     * N169 (2026-10-22): a DIAGONAL step of a body larger than 1x1 follows the client RouteFinder (and Darkan
     * World.checkWalkStep): the leading corner takes the diagonal step, the rest of the leading x edge one orthogonal x step and
     * the rest of the leading z edge one orthogonal z step. Testing the diagonal for EVERY footprint tile also tested the far
     * corners' side tiles - one tile outside the moved body - so Nex beside a pillar was refused a diagonal she fits through.
     * The route finder and the walking code must share this rule, or a planned diagonal is refused on the step itself.
     *
     * [leaveSolid] (players): OSRS asks only the tile being entered, so a player who was put ON solid scenery (the last stepping
     * stone of the Werewolf course, 26-12) can walk off it. A wall flags the tiles on both sides, so it still stops him.
     */
    fun canBodyStep(
        tile: Tile,
        width: Int,
        length: Int,
        direction: Direction,
        water: Boolean,
        clipNode: Boolean = true,
        clipLink: Boolean = true,
        leaveSolid: Boolean = false,
    ): Boolean {
        if (leaveSolid && clipNode && clipLink && !water && width == 1 && length == 1 && isClosedOff(tile)) {
            // A diagonal passes between the two tiles beside it: both must be open towards [tile], or he slips out of a walled cell.
            if (direction.isDiagonal() &&
                direction.getDiagonalComponents().any { isBlocked(tile.step(it), it.getOpposite(), projectile = false) }
            ) {
                return false
            }
            return canTraverse(tile.step(direction), direction.getOpposite(), projectile = false, water = false)
        }

        fun blocked(
            from: Tile,
            dir: Direction,
        ): Boolean =
            (clipNode && !canTraverse(from, dir, projectile = false, water = water)) ||
                (clipLink && !canTraverse(from.step(dir), dir.getOpposite(), projectile = false, water = water))

        if (direction.isDiagonal() && (width > 1 || length > 1)) {
            val dx = direction.getDeltaX()
            val dz = direction.getDeltaZ()
            val cornerX = if (dx < 0) 0 else width - 1
            val cornerZ = if (dz < 0) 0 else length - 1
            val stepX = if (dx < 0) Direction.WEST else Direction.EAST
            val stepZ = if (dz < 0) Direction.SOUTH else Direction.NORTH
            if (blocked(tile.transform(cornerX, cornerZ), direction)) return false
            // The x edge, every row but the one that trails the z step.
            val trailingZ = if (dz < 0) length - 1 else 0
            for (z in 0 until length) {
                if (length > 1 && z == trailingZ) continue
                if (blocked(tile.transform(cornerX, z), stepX)) return false
            }
            // The z edge, every column but the one that trails the x step.
            val trailingX = if (dx < 0) width - 1 else 0
            for (x in 0 until width) {
                if (width > 1 && x == trailingX) continue
                if (blocked(tile.transform(x, cornerZ), stepZ)) return false
            }
            return true
        }

        for (x in 0 until width) {
            for (z in 0 until length) {
                if (blocked(tile.transform(x, z), direction)) return false
            }
        }
        return true
    }

    /** The line between two single tiles; see the sized [raycast]. */
    fun raycast(
        start: Tile,
        target: Tile,
        projectile: Boolean,
    ): Boolean = raycast(start, 1, 1, target, 1, 1, projectile)

    /**
     * The OSRS line of sight ([projectile]) or line of walk between two bodies, given by their south-west tiles and sizes. Port of
     * rsmod2 LineValidator.rayCast (PATHING-REST 06, 22-12): the line runs between the nearest tiles of both bodies with a fixed
     * 16.16 slope along the longer axis, and each crossed x and z edge is tested on the tile being entered. The old Bresenham line
     * took diagonal steps and needed both corner tiles free, and it started at the south-west tile of a large npc.
     *
     * Sight ignores solid scenery on the target's own tile (not a wall in front of it) and is refused from inside solid scenery. The
     * latter only for a single-tile source: the edge tiles of large bosses overlap scenery in places of this cache's map.
     */
    fun raycast(
        start: Tile,
        startWidth: Int,
        startLength: Int,
        target: Tile,
        targetWidth: Int,
        targetLength: Int,
        projectile: Boolean,
    ): Boolean {
        check(start.height == target.height) { "Tiles must be on the same height level." }

        val height = start.height
        val startX = nearest(start.x, target.x, startWidth)
        val startZ = nearest(start.z, target.z, startLength)
        val endX = nearest(target.x, start.x, targetWidth)
        val endZ = nearest(target.z, start.z, targetLength)
        if (startX == endX && startZ == endZ) return true
        if (projectile && startWidth <= 1 && startLength <= 1 && isSolid(Tile(startX, startZ, height))) return false

        val deltaX = endX - startX
        val deltaZ = endZ - startZ
        // The side of the entered tile that the line crosses.
        val sideX = if (deltaX >= 0) Direction.WEST else Direction.EAST
        val sideZ = if (deltaZ >= 0) Direction.SOUTH else Direction.NORTH

        fun blocked(x: Int, z: Int, side: Direction): Boolean {
            val tile = Tile(x, z, height)
            if (!isBlocked(tile, side, projectile)) return false
            return !(projectile && x == endX && z == endZ && isSolid(tile))
        }

        if (Math.abs(deltaX) > Math.abs(deltaZ)) {
            val step = if (deltaX >= 0) 1 else -1
            var scaledZ = (startZ shl 16) + HALF_TILE + if (deltaZ >= 0) 0 else -1
            val tangent = (deltaZ shl 16) / Math.abs(deltaX)
            var x = startX
            while (x != endX) {
                x += step
                val z = scaledZ ushr 16
                if (blocked(x, z, sideX)) return false
                scaledZ += tangent
                val nextZ = scaledZ ushr 16
                if (nextZ != z && blocked(x, nextZ, sideZ)) return false
            }
        } else {
            val step = if (deltaZ >= 0) 1 else -1
            var scaledX = (startX shl 16) + HALF_TILE + if (deltaX >= 0) 0 else -1
            val tangent = (deltaX shl 16) / Math.abs(deltaZ)
            var z = startZ
            while (z != endZ) {
                z += step
                val x = scaledX ushr 16
                if (blocked(x, z, sideZ)) return false
                scaledX += tangent
                val nextX = scaledX ushr 16
                if (nextX != x && blocked(nextX, z, sideX)) return false
            }
        }
        return true
    }

    /** Solid scenery that stops projectiles: it closes all four sides of its tile (CollisionUpdate). */
    private fun isSolid(tile: Tile): Boolean = Direction.NESW.all { isBlocked(tile, it, projectile = true) }

    /** The coordinate of a body ([a], [size]) closest to [b] on one axis. */
    private fun nearest(
        a: Int,
        b: Int,
        size: Int,
    ): Int =
        when {
            a >= b -> a
            a + maxOf(1, size) - 1 <= b -> a + maxOf(1, size) - 1
            else -> b
        }

    /**
     * Gets the shortest path using Bresenham's Line Algorithm from [start] to [target],
     * in tiles.
     */
    fun raycastTiles(
        start: Tile,
        target: Tile,
    ): Int {
        check(start.height == target.height) { "Tiles must be on the same height level." }

        var x0 = start.x
        var y0 = start.z
        val x1 = target.x
        val y1 = target.z

        val dx = Math.abs(x1 - x0)
        val dy = Math.abs(y1 - y0)

        val sx = if (x0 < x1) 1 else -1
        val sy = if (y0 < y1) 1 else -1

        var err = dx - dy
        var err2: Int

        var tiles = 0

        while (x0 != x1 || y0 != y1) {
            err2 = err shl 1

            if (err2 > -dy) {
                err -= dy
                x0 += sx
            }

            if (err2 < dx) {
                err += dx
                y0 += sy
            }
            tiles++
        }

        return tiles
    }

    private fun flag(
        type: CollisionUpdate.Type,
        matrix: CollisionMatrix,
        localX: Int,
        localY: Int,
        flag: CollisionFlag,
    ) {
        if (type == CollisionUpdate.Type.ADD) {
            matrix.addFlag(localX, localY, flag)
        } else {
            matrix.removeFlag(localX, localY, flag)
        }
    }

    fun applyCollision(
        definitions: DefinitionSet,
        obj: GameObject,
        updateType: CollisionUpdate.Type,
    ) {
        val builder = CollisionUpdate.Builder()
        builder.setType(updateType)
        builder.putObject(definitions, obj)
        applyUpdate(builder.build())
    }

    /**
     * Removes [removed]'s collision, then puts back the flags every other object still standing on the same tiles sets there.
     * The matrix holds one bit per direction, not a count, so removing an object cleared the same bits of everything sharing
     * its tiles: a planter spawned over the Royal Hall's west wall and removed again (the owner's developer-mode edits, world
     * edit groups 367/368) took the wall's collision with it - a drawn wall the player walked through (GeHomeHallCollisionTests,
     * owner 2026-10-04 "invisible walls"). [others] lists the objects to consider (those near [removed], [removed] excluded).
     */
    fun removeKeepingOthers(
        definitions: DefinitionSet,
        removed: GameObject,
        others: Collection<GameObject>,
    ) {
        val removal = CollisionUpdate.Builder().apply { setType(CollisionUpdate.Type.REMOVE); putObject(definitions, removed) }.build()
        applyUpdate(removal)
        val touched = removal.flags.keys
        if (touched.isEmpty()) return
        for (other in others) {
            if (other === removed) continue
            val add = CollisionUpdate.Builder().apply { setType(CollisionUpdate.Type.ADD); putObject(definitions, other) }.build()
            val overlap = add.flags.filterKeys { it in touched }
            if (overlap.isEmpty()) continue
            val partial = CollisionUpdate.Builder()
            partial.setType(CollisionUpdate.Type.ADD)
            overlap.forEach { (tile, flags) -> flags.forEach { partial.putTile(tile, it.impenetrable, it.direction) } }
            applyUpdate(partial.build())
        }
    }

    fun applyUpdate(update: CollisionUpdate) {
        var chunk: Chunk? = null

        val type = update.type
        val map = update.flags

        for (entry in map.entries) {
            val tile = entry.key

            if (chunk == null || !chunk.contains(tile)) {
                chunk = chunks.get(tile, createChunksIfNeeded)!!
            }

            val localX = tile.x % Chunk.CHUNK_SIZE
            val localZ = tile.z % Chunk.CHUNK_SIZE

            val matrix = chunk.getMatrix(tile.height)
            val pawns = CollisionFlag.pawnFlags()
            val projectiles = CollisionFlag.projectileFlags()

            for (flag in entry.value) {
                val direction = flag.direction
                if (direction == Direction.NONE) {
                    continue
                }

                val orientation = direction.orientationValue
                if (flag.impenetrable) {
                    flag(type, matrix, localX, localZ, projectiles[orientation])
                }

                flag(type, matrix, localX, localZ, pawns[orientation])
            }
        }
    }

    companion object {
        private const val HALF_TILE = 1 shl 15
        const val BLOCKED_TILE = 0x1
        const val BRIDGE_TILE = 0x2
        const val UNKNOWN_TILE = 0x3
        const val ROOF_TILE = 0x4
    }
}
