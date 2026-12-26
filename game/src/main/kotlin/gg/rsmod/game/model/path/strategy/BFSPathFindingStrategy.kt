package gg.rsmod.game.model.path.strategy

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.path.PathFindingStrategy
import gg.rsmod.game.model.path.PathRequest
import gg.rsmod.game.model.path.Route
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet
import java.util.*

/**
 * A [PathFindingStrategy] which uses Breadth-first Search Algorithm to calculate
 * a valid path to the target location.
 *
 * @author Tom <rspsmods@gmail.com>
 */
class BFSPathFindingStrategy(
    collision: CollisionManager,
    /**
     * Tiles other npcs' bodies cover and tiles players stand on, near the walker (npcs only, see
     * [gg.rsmod.game.model.entity.Pawn.occupiedTiles]). Breach audit 2026-09-27 (in-engine test run): the search only knew
     * walls, so it routed a monster straight through a standing npc; the mover then refused that step every tick
     * (MovementQueue.isEntityBlocked) and the monster stood behind the npc forever. With these tiles the route goes around.
     */
    private val npcBodies: Set<Tile>? = null,
    private val playerTiles: Set<Tile>? = null,
    /**
     * How far from the start the search may go, and how many tiles it may visit. N462 (07-11, ToA reward vault): the vault chest is
     * 24 tiles from where the party lands and every route stopped at the 20-tile edge ('I can't reach that!'). A player's route in
     * OSRS is searched on a 128x128 grid around the player (rsmod-pathfinder / Darkan RouteFinder searchMapSize 128), so players
     * get [PLAYER_MAX_DISTANCE]; npcs keep the old radius.
     */
    private val maxDistance: Int = MAX_DISTANCE,
    private val maxNodes: Int = 256 * 10,
    /**
     * PATHING-DONORS deel 2 (owner 29-11): a player's route follows the OSRS client route finder (rsmod-pathfinder = Darkan
     * engine/pathfinder/RouteFinder.kt): the neighbours in the fixed order W, E, S, N, SW, SE, NW, NE (no sorting towards the target),
     * an unreachable target gives the tile within [ALTERNATIVE_RANGE] of it with the lowest dx2+dz2 to its edge (shortest route on a
     * tie) or no route at all. Npcs keep the old search. The [MAX_TURNS] waypoint limit is applied by a map click only
     * (Pawn.walkTo maxTurns): an interaction or a ground-item walk routes until it reaches, and must not stop short with success.
     */
    private val osrsPlayerRules: Boolean = false,
) : PathFindingStrategy(collision) {
    companion object {
        const val PLAYER_MAX_DISTANCE = 63
        const val PLAYER_MAX_NODES = 128 * 128

        /** RouteFinder MAX_ALTERNATIVE_ROUTE_DISTANCE_FROM_DESTINATION / _SEEK_RANGE / DEFAULT_MAX_TURNS. */
        const val ALTERNATIVE_RANGE = 10
        const val ALTERNATIVE_SEEK_RANGE = 100
        const val MAX_TURNS = 25

        /** RouteFinder.findPath1: west, east, south, north, then the diagonals south-west, south-east, north-west, north-east. */
        val OSRS_ORDER =
            arrayOf(
                Direction.WEST, Direction.EAST, Direction.SOUTH, Direction.NORTH,
                Direction.SOUTH_WEST, Direction.SOUTH_EAST, Direction.NORTH_WEST, Direction.NORTH_EAST,
            )

        /** Cuts [path] (tiles after the start) after its [maxTurns]th waypoint, a waypoint being the last tile of a straight run. */
        fun limitTurns(
            start: Tile,
            path: Collection<Tile>,
            maxTurns: Int = MAX_TURNS,
        ): ArrayDeque<Tile> {
            val out = ArrayDeque<Tile>(path.size)
            var prev = start
            var dir: Direction? = null
            var waypoints = 0
            for (tile in path) {
                val d = Direction.between(prev, tile)
                if (d != dir) {
                    if (waypoints == maxTurns) break
                    waypoints++
                    dir = d
                }
                out.add(tile)
                prev = tile
            }
            return out
        }
    }

    override fun calculateRoute(request: PathRequest): Route {
        val start = request.start
        val end = request.end

        val sourceWidth = request.sourceWidth
        val sourceLength = request.sourceLength
        val projectilePath = request.projectilePath
        val projectile = projectilePath || request.touchRadius > 1

        val clipNode = request.clipFlags.contains(PathRequest.ClipFlag.NODE)
        val clipLink = request.clipFlags.contains(PathRequest.ClipFlag.LINKED_NODE)

        val validEndTiles = getEndTiles(request)

        val nodes = ArrayDeque<Node>()
        val closed = ObjectOpenHashSet<Node>()
        var tail: Node? = null
        var searchLimit = maxNodes
        var success = false

        nodes.add(Node(tile = start, parent = null))

        val order = if (osrsPlayerRules) OSRS_ORDER else Arrays.copyOf(Direction.RS_ORDER, Direction.RS_ORDER.size)

        while (nodes.isNotEmpty()) {
            if (cancel) {
                return Route(path = ArrayDeque(0), success = false, tail = start)
            }
            if (searchLimit-- == 0) {
                break
            }
            val head = nodes.poll()

            val inRange =
                head.tile in validEndTiles &&
                    (
                        !projectile ||
                            collision.raycast(
                                head.tile, maxOf(1, sourceWidth), maxOf(1, sourceLength),
                                end, maxOf(1, request.targetWidth), maxOf(1, request.targetLength), projectilePath,
                            )
                    )
            if (inRange) {
                tail = head
                success = true
                break
            }

            if (!osrsPlayerRules) {
                order.sortBy {
                    val step = head.tile.step(it)
                    step.getDelta(end) + step.getDelta(head.tile)
                }
            }

            for (direction in order) {
                val tile = head.tile.step(direction)
                val node = Node(tile = tile, parent = head)
                if (!closed.contains(node) &&
                    start.isWithinRadius(tile, maxDistance) &&
                    !isStepBlocked(head.tile, direction, sourceWidth, sourceLength, clipNode, clipLink) &&
                    !isOccupied(tile, sourceWidth, sourceLength)
                ) {
                    node.cost = head.cost + 1
                    nodes.add(node)
                    closed.add(node)
                }
            }
        }

        if (tail == null && osrsPlayerRules) {
            tail = closestApproach(closed.toList() + Node(tile = start, parent = null), end, request.targetWidth, request.targetLength)
                ?: return Route(path = ArrayDeque(0), success = false, tail = start)
        } else if (tail == null) {
            // The walker's own tile is a candidate too, and of equally close tiles the shortest route wins (rsmod-pathfinder
            // findClosestApproachPoint, used by Darkan routeEntityToEntity; the RS client's alternative route does the same).
            // Without the start tile, a follower that could not reach its owner (2x2 familiar in the POH, 2026-10-05) stepped
            // to a neighbour every tick and back the next one.
            val candidates = closed.toList() + Node(tile = start, parent = null)
            val min = candidates.minOf { it.tile.getDistance(end) }
            tail = candidates.filter { it.tile.getDistance(end) <= min }.minBy { it.cost }
        }

        val last = tail?.tile

        val path = ArrayDeque<Tile>()
        while (tail?.parent != null) {
            path.addFirst(tail.tile)
            tail = tail.parent
        }

        return Route(path = path, success = success, tail = last ?: start)
    }

    /**
     * RouteFinder.findClosestApproachPoint: of the reached tiles in the box [ALTERNATIVE_RANGE] around the target (route shorter
     * than [ALTERNATIVE_SEEK_RANGE]), the one with the lowest dx2+dz2 to the target's edge, the shortest route on a tie; null = none.
     */
    private fun closestApproach(
        candidates: List<Node>,
        end: Tile,
        targetWidth: Int,
        targetLength: Int,
    ): Node? {
        val w = maxOf(1, targetWidth)
        val l = maxOf(1, targetLength)
        var best: Node? = null
        var bestCost = Int.MAX_VALUE
        for (node in candidates) {
            val x = node.tile.x
            val z = node.tile.z
            if (x < end.x - ALTERNATIVE_RANGE || x > end.x + ALTERNATIVE_RANGE) continue
            if (z < end.z - ALTERNATIVE_RANGE || z > end.z + ALTERNATIVE_RANGE) continue
            if (node.cost >= ALTERNATIVE_SEEK_RANGE) continue
            val dx = if (x < end.x) end.x - x else if (x > end.x + w - 1) x - (end.x + w - 1) else 0
            val dz = if (z < end.z) end.z - z else if (z > end.z + l - 1) z - (end.z + l - 1) else 0
            val cost = dx * dx + dz * dz
            if (cost < bestCost || (cost == bestCost && node.cost < best!!.cost)) {
                best = node
                bestCost = cost
            }
        }
        return best
    }

    /**
     * Whether a [width]x[length] body at [node] is blocked from stepping in [direction].
     *
     * Previously this compared every footprint tile against the single-tile destination anchor
     * via `Direction.between(transform, link)`. For any footprint tile other than the one nearest
     * the destination that pair is not actually adjacent, and `Direction.between` silently derives
     * a direction from the *sign* of the coordinate delta alone - it has no adjacency check - so a
     * real collision flag on a corner of the body that has nothing to do with this particular step
     * would veto the step anyway. For a size-2 familiar (43 of the 78 in this cache) that made
     * every one of the 8 directions come back blocked from certain positions with no wall touching
     * the tile actually being left, freezing the familiar in the open permanently.
     *
     * The fix mirrors [gg.rsmod.game.model.MovementQueue.canStep] and
     * [SimplePathFindingStrategy.canTraverse], which check each footprint tile's own collision
     * flag for the *actual* step direction rather than a direction re-derived from two arbitrary
     * points.
     */
    /** Same rule as MovementQueue.isEntityBlocked: an npc body anywhere in the footprint, or a player on its corner tile. */
    private fun isOccupied(
        tile: Tile,
        width: Int,
        length: Int,
    ): Boolean {
        if (playerTiles != null && tile in playerTiles) return true
        val bodies = npcBodies ?: return false
        for (x in 0 until width) {
            for (z in 0 until length) {
                if (tile.transform(x, z) in bodies) return true
            }
        }
        return false
    }

    private fun isStepBlocked(
        node: Tile,
        direction: Direction,
        width: Int,
        length: Int,
        clipNode: Boolean,
        clipLink: Boolean,
    ): Boolean {
        if (!clipNode && !clipLink) {
            return false
        }

        // N169: one shared rule with MovementQueue, so a diagonal planned here is not refused on the step itself.
        return !collision.canBodyStep(node, width, length, direction, water = false, clipNode = clipNode, clipLink = clipLink, leaveSolid = osrsPlayerRules)
    }

    /**
     * Checks if the direction outwards of the target is blocked.
     */
    private fun isTargetDirectionBlocked(
        node: Tile,
        end: Tile,
        targetWidth: Int,
        targetLength: Int,
        blockedDirection: Set<Direction>,
    ): Boolean {
        val x = node.x
        val z = node.z
        val dx = x - end.x
        val dz = z - end.z

        val face =
            when {
                (dx == -1) -> Direction.EAST
                (dx == targetWidth) -> Direction.WEST
                (dz == -1) -> Direction.NORTH
                (dz == targetLength) -> Direction.SOUTH
                else -> return false
            }

        return blockedDirection.contains(face.getOpposite())
    }

    private fun isDirectionBlocked(
        node: Tile,
        end: Tile,
        targetWidth: Int,
        targetLength: Int,
        projectilePath: Boolean,
    ): Boolean {
        val x = node.x
        val z = node.z
        val dx = x - end.x
        val dz = z - end.z

        val face =
            when {
                (dx == -1) -> Direction.EAST
                (dx == targetWidth) -> Direction.WEST
                (dz == -1) -> Direction.NORTH
                (dz == targetLength) -> Direction.SOUTH
                else -> return false
            }

        return collision.isBlocked(node, face, projectile = projectilePath)
    }

    private fun isDiagonalTile(
        current: Tile,
        end: Tile,
        targetWidth: Int,
        targetLength: Int,
    ): Boolean {
        val curX = current.x
        val curZ = current.z
        val endX = end.x
        val endZ = end.z

        val southWest = curX == (endX - 1) && curZ == (endZ - 1)
        val southEast = curX == (endX + targetWidth) && curZ == (endZ - 1)
        val northWest = curX == (endX - 1) && curZ == (endZ + targetLength)
        val northEast = curX == (endX + targetWidth) && curZ == (endZ + targetLength)

        return southWest || southEast || northWest || northEast
    }

    private fun isTileOverlapping(
        tile: Tile,
        target: Tile,
        targetWidth: Int,
        targetLength: Int,
    ): Boolean {
        val curX = tile.x
        val curZ = tile.z
        val endX = target.x
        val endZ = target.z

        return (curX >= endX && curX < endX + targetWidth && curZ >= endZ && curZ < endZ + targetLength)
    }

    private fun getEndTiles(request: PathRequest): Set<Tile> {
        val end = request.end
        val targetWidth = request.targetWidth
        val targetLength = request.targetLength
        val touchRadius = request.touchRadius
        val projectilePath = request.projectilePath

        val clipDiagonals = request.clipFlags.contains(PathRequest.ClipFlag.DIAGONAL)
        val clipDirections = request.clipFlags.contains(PathRequest.ClipFlag.DIRECTIONS)
        val clipOverlapping = request.clipFlags.contains(PathRequest.ClipFlag.OVERLAP)

        val validTiles = hashSetOf<Tile>()
        val sourceWidth = request.sourceWidth
        val sourceLength = request.sourceLength

        if ((sourceWidth > 1 || sourceLength > 1) && targetWidth > 0 && targetLength > 0) {
            /*
             * Breach audit 2026-09-27 (in-engine test run): the end tiles below are the tiles around the target for a 1x1 walker.
             * A route is a path of the walker's SOUTH-WEST tile, so for a 2x2..5x5 npc most of those tiles put its body on top of
             * the target and the rest are not next to it at all: a 4x4 breach monster (General Graardor, Jal-ImKot) never found
             * a route to melee distance and stood still. For a large walker every south-west tile whose body borders the target
             * (touching, not overlapping; corners only when diagonals are allowed) is a valid end.
             */
            for (x in -sourceWidth..targetWidth) {
                for (z in -sourceLength..targetLength) {
                    val tile = end.transform(x, z)
                    val gapX = maxOf(0, end.x - (tile.x + sourceWidth - 1), tile.x - (end.x + targetWidth - 1))
                    val gapZ = maxOf(0, end.z - (tile.z + sourceLength - 1), tile.z - (end.z + targetLength - 1))
                    if (gapX > 1 || gapZ > 1 || (gapX == 0 && gapZ == 0)) continue
                    if (clipDiagonals && gapX == 1 && gapZ == 1) continue
                    // Melee (diagonals clipped) also needs the shared edge free of walls - Darkan World.checkMeleeStep, as the
                    // 1x1 branch below already does with isDirectionBlocked. Without it a 2x2+ familiar "arrived" beside its owner
                    // on the other side of a house wall (owner 2026-10-04, POH).
                    if (clipDiagonals &&
                        !gg.rsmod.game.model.path.MeleeReach.bordersWithoutWall(collision, tile, sourceWidth, sourceLength, end, targetWidth, targetLength)
                    ) {
                        continue
                    }
                    validTiles.add(tile)
                }
            }
        } else if (targetWidth == 0 && targetLength == 0) {
            validTiles.add(end)
        } else {
            for (x in -1..targetWidth) {
                for (z in -1..targetLength) {
                    val tile = end.transform(x, z)

                    if (clipDiagonals &&
                        isDiagonalTile(tile, end, targetWidth, targetLength) ||
                        clipDirections &&
                        isTargetDirectionBlocked(
                            tile,
                            end,
                            targetWidth,
                            targetLength,
                            request.blockedDirections,
                        ) ||
                        clipOverlapping &&
                        isTileOverlapping(tile, end, targetWidth, targetLength)
                    ) {
                        continue
                    }

                    if (!isDirectionBlocked(tile, end, targetWidth, targetLength, projectilePath)) {
                        validTiles.add(tile)
                    }
                }
            }
        }

        if (touchRadius > 1) {
            // CoX 16-11 (Vespula's 4x4 portal, 'I can't reach that!' from 7 tiles north of it): the reach is measured from the target's
            // EDGE (PawnPathAction.inReachWithoutMoving: gap to the nearest tile of its body, as OSRS ranges a large npc) - this ring
            // was centred on the south-west tile only, so on the north and east side of a 2x2+ target a route stopped (size - 1) tiles
            // short of a spot the attack itself accepts, and from 7 tiles beyond a 4x4's north edge no end tile existed at all.
            for (x in -touchRadius until maxOf(1, targetWidth) + touchRadius) {
                for (z in -touchRadius until maxOf(1, targetLength) + touchRadius) {
                    if (x in 0 until targetWidth && z in 0 until targetLength) {
                        continue
                    }
                    val tile = end.transform(x, z)
                    validTiles.add(tile)
                }
            }
        }

        return validTiles
    }

    /**
     * A [Node] represents an single tile in a path, which can have the previous
     * tile in the path attached to it as a parent node.
     */
    private data class Node(
        val tile: Tile,
        var parent: Node?,
    ) {
        /**
         * The amount of interconnected nodes from this node to its parents,
         * and their parents, and their parents ...
         */
        var cost: Int = 0

        override fun equals(other: Any?): Boolean = (other as? Node)?.tile?.sameAs(tile) ?: false

        override fun hashCode(): Int = tile.hashCode()
    }
}
