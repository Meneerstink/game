package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.game.model.Tile

/** The fence stands on the south edge of its own tile: from that tile south, from below it north. */
fun fenceLanding(from: Tile, fence: Tile): Tile = if (from.z >= fence.z) Tile(fence.x, fence.z - 1, fence.height) else fence

/** The railing stands on the east edge of its own tile. */
fun railingLanding(from: Tile, railing: Tile): Tile = if (from.x > railing.x) railing else Tile(railing.x + 1, railing.z, railing.height)

fun rockPassageLanding(from: Tile, rocks: Tile): Tile = Tile(rocks.x + 1, rocks.z + if (from.z > rocks.z) -1 else 1, rocks.height)

/**
 * The energy barriers of Port Phasmatys, two tiles wide: the west one covers 3652,3485-3486, the north one 3659-3660,3508. A player
 * crosses to the tile straight behind it. Null when he does not stand beside the barrier.
 */
fun phasmatysLanding(from: Tile): Tile? =
    when {
        from.z in 3485..3486 && from.x in 3650..3654 -> Tile(if (from.x >= 3652) 3651 else 3653, from.z, 0)
        from.x in 3659..3660 && from.z in 3506..3510 -> Tile(from.x, if (from.z <= 3508) 3509 else 3507, 0)
        else -> null
    }

/** Inside the town: on the way out the guards say nothing. */
fun insidePhasmatys(from: Tile): Boolean = from.x in 3653..3709 && from.z in 3458..3507

/** The two tunnels of the Kalphite Lair and the varbit that shows the rope in each. */
val KALPHITE_ROPES = mapOf(48802 to 7262, 48803 to 7263)
