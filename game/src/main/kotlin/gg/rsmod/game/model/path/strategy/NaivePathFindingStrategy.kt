package gg.rsmod.game.model.path.strategy

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.path.PathFindingStrategy
import gg.rsmod.game.model.path.PathRequest
import gg.rsmod.game.model.path.Route
import java.util.ArrayDeque

/**
 * OSRS npc movement ("dumb" / follow-mode pathing), breach conformance 2026-09-27 (A2).
 *
 * OSRS Wiki "Pathfinding": follow mode, "identical to the pathing of NPCs", "naively paths diagonally to the end tile and then
 * straight if there's no diagonals left"; "Safespot": NPCs "always move directly toward their target and do not detour around
 * obstacles if that would mean moving away", and "larger monsters ... may also end up snagged on a corner".
 *
 * Every step: towards the target's footprint on both axes -> the diagonal step; blocked (or no longer needed on one axis) -> the
 * straight step on the x axis, else on the z axis; nothing traversable -> the npc stays (a safespot). The whole footprint must be
 * able to make the step. Arrival for an interaction (touch radius 1): the footprints border without overlapping and not only at a
 * corner, so a melee npc diagonal to its target still takes the straight step it needs. Arrival for a plain walk: the end tile.
 *
 * [SimplePathFindingStrategy] (the rsmod default) walked the whole z distance first and then the x distance - an L, never the
 * OSRS diagonal - which is why breach monsters "did not follow correctly".
 */
class NaivePathFindingStrategy(
    collision: CollisionManager,
    private val pawn: Pawn,
) : PathFindingStrategy(collision) {
    override fun calculateRoute(request: PathRequest): Route {
        val size = request.sourceWidth.coerceAtLeast(1)
        val end = request.end
        val interaction = request.touchRadius > 0 || request.targetWidth > 0
        val targetSize = request.targetWidth.coerceAtLeast(1)
        // A scripted walk with walkTo(detectCollision = false): the planner ignored it, so an npc on a blocked tile never left it
        // (CoX Vespula soldiers stayed on their grub, 03-12). An interaction always clips.
        val free = !interaction && request.clipFlags.isEmpty()
        val path = ArrayDeque<Tile>()
        var tail = request.start
        var success = false
        for (i in 0 until if (interaction) MAX_STEPS else MAX_WALK_STEPS) {
            if (reached(request, tail, size, end, targetSize, interaction)) {
                success = true
                break
            }
            val direction =
                if (free) {
                    direction(Integer.signum(end.x - tail.x), Integer.signum(end.z - tail.z))
                } else {
                    nextDirection(tail, size, end, targetSize, interaction)
                } ?: break
            tail = tail.step(direction)
            path.add(tail)
        }
        if (!success) success = reached(request, tail, size, end, targetSize, interaction)
        return Route(path, success, tail)
    }

    /**
     * PATHING-DONORS deel 3 (owner 29-11 'alle gerelateerde subsystemen'; this strategy became every npc's default): the same reach
     * rule as PawnPathAction.inReachWithoutMoving / Combat.moveToAttackRange. A ranged or magic approach (touch radius > 1) has
     * arrived 1..radius tiles from the target's edge with a clear line - [arrived] alone walked an archer up to melee distance. A
     * melee approach needs the shared edge without a wall (MeleeReach, as [SimplePathFindingStrategy] did since N448), so an npc
     * behind a fence has not arrived and its failed route counts for the N417 aggro drop.
     */
    private fun reached(
        request: PathRequest,
        tile: Tile,
        size: Int,
        end: Tile,
        targetSize: Int,
        interaction: Boolean,
    ): Boolean {
        val radius = request.touchRadius
        if (interaction && radius > 1) {
            val dx = maxOf(0, end.x - (tile.x + size - 1), tile.x - (end.x + targetSize - 1))
            val dz = maxOf(0, end.z - (tile.z + size - 1), tile.z - (end.z + targetSize - 1))
            val edge = maxOf(dx, dz)
            return edge in 1..radius && collision.raycast(tile, size, size, end, targetSize, targetSize, request.projectilePath)
        }
        if (!arrived(tile, size, end, targetSize, interaction)) return false
        if (interaction && radius == 1 && !request.projectilePath) {
            return gg.rsmod.game.model.path.MeleeReach.bordersWithoutWall(collision, tile, size, size, end, targetSize, targetSize)
        }
        return true
    }

    private fun arrived(
        tile: Tile,
        size: Int,
        end: Tile,
        targetSize: Int,
        interaction: Boolean,
    ): Boolean {
        if (!interaction) return tile.x == end.x && tile.z == end.z
        val gapX = gap(tile.x, size, end.x, targetSize)
        val gapZ = gap(tile.z, size, end.z, targetSize)
        // Bordering on one axis and overlapping (gap -1 .. inside) on the other: side by side, not corner to corner.
        return (gapX == 0 && overlaps(tile.z, size, end.z, targetSize)) || (gapZ == 0 && overlaps(tile.x, size, end.x, targetSize))
    }

    /** Tiles between two spans on one axis: 0 = touching, > 0 = apart, -1 = overlapping. */
    private fun gap(
        a: Int,
        aSize: Int,
        b: Int,
        bSize: Int,
    ): Int =
        when {
            a + aSize - 1 < b -> b - (a + aSize - 1) - 1
            b + bSize - 1 < a -> a - (b + bSize - 1) - 1
            else -> -1
        }

    private fun overlaps(
        a: Int,
        aSize: Int,
        b: Int,
        bSize: Int,
    ): Boolean = a <= b + bSize - 1 && b <= a + aSize - 1

    private fun nextDirection(
        tile: Tile,
        size: Int,
        end: Tile,
        targetSize: Int,
        interaction: Boolean,
    ): Direction? {
        var dx: Int
        var dz: Int
        if (!interaction) {
            dx = Integer.signum(end.x - tile.x)
            dz = Integer.signum(end.z - tile.z)
        } else {
            dx = if (tile.x + size - 1 < end.x) 1 else if (tile.x > end.x + targetSize - 1) -1 else 0
            dz = if (tile.z + size - 1 < end.z) 1 else if (tile.z > end.z + targetSize - 1) -1 else 0
            if (dx == 0 && dz == 0) {
                // Standing on (under) the target: step out. PATHING-NACHTCHECK 29-11 23:5x (General Graardor 4x4 against the
                // west wall of his room with the player under his east half): 'the first free side' was chosen again every step,
                // so the boss stepped west, met the wall, stepped east, west ... 32 steps, 'no route', never hit. Now the side that
                // clears the target in the fewest steps with every one of those steps free; none clear = the first free side.
                return stepOut(tile, size, end, targetSize)
            }
            // Diagonally adjacent (touching only at a corner): a diagonal step would land on the target - go straight instead.
            val gapX = gap(tile.x, size, end.x, targetSize)
            val gapZ = gap(tile.z, size, end.z, targetSize)
            if (dx != 0 && dz != 0 && gapX == 0 && gapZ == 0) {
                dz = if (canStep(tile, size, direction(dx, 0)!!)) 0 else dz
                if (dz != 0) dx = 0
            }
        }
        if (dx != 0 && dz != 0) {
            val diagonal = direction(dx, dz)!!
            if (canStep(tile, size, diagonal)) return diagonal
        }
        if (dx != 0) {
            val straight = direction(dx, 0)!!
            if (canStep(tile, size, straight)) return straight
        }
        if (dz != 0) {
            val straight = direction(0, dz)!!
            if (canStep(tile, size, straight)) return straight
        }
        return null
    }

    /** The cardinal side whose straight walk clears [end]'s footprint soonest, every step of it traversable. */
    private fun stepOut(
        tile: Tile,
        size: Int,
        end: Tile,
        targetSize: Int,
    ): Direction? {
        var best: Direction? = null
        var bestSteps = Int.MAX_VALUE
        for (dir in CARDINALS) {
            val steps =
                when (dir) {
                    Direction.WEST -> tile.x + size - end.x
                    Direction.EAST -> end.x + targetSize - tile.x
                    Direction.SOUTH -> tile.z + size - end.z
                    else -> end.z + targetSize - tile.z
                }
            if (steps <= 0 || steps >= bestSteps) continue
            var t = tile
            var free = true
            for (i in 0 until steps) {
                if (!canStep(t, size, dir)) {
                    free = false
                    break
                }
                t = t.step(dir)
            }
            if (free) {
                best = dir
                bestSteps = steps
            }
        }
        return best ?: CARDINALS.firstOrNull { canStep(tile, size, it) }
    }

    private fun canStep(
        tile: Tile,
        size: Int,
        direction: Direction,
    ): Boolean {
        val water = (pawn.walkMask and 0x4) != 0
        // Owner 2026-09-27 "breachmonsters kunnen allemaal noclippen": the entered tile is asked too (clipLink). N169: the same
        // body rule as BFSPathFindingStrategy and MovementQueue.
        return collision.canBodyStep(tile, size, size, direction, water = water)
    }

    private fun direction(
        dx: Int,
        dz: Int,
    ): Direction? = Direction.values().firstOrNull { it != Direction.NONE && it.getDeltaX() == dx && it.getDeltaZ() == dz }

    companion object {
        /** Steps planned ahead; npc combat plans again every tick, so a short plan is enough. */
        private const val MAX_STEPS = 32

        /** A plain walk to a tile (wander, a scripted walk) is planned once: as far as [SimplePathFindingStrategy] went, no 32 cap. */
        private const val MAX_WALK_STEPS = 128

        private val CARDINALS = listOf(Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH)
    }
}
