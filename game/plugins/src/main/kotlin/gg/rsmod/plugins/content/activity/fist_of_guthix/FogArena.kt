package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.Tile
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * The Fist of Guthix cave (map squares 6743 lobby, 6487 waiting room, 6488/6489/6744/6745 arena). Places and charge rates: donor darkanrs
 * `fistofguthix/FogArena.kt`; every loc checked in the 667 map (8 dispensers, 4 houses with 4 barriers and a portal, 8 forfeit tunnels).
 */
object FogArena {
    val ORIGIN = Tile(1616, 5648)
    private const val SIZE_X = 96
    private const val SIZE_Z = 88
    private const val CENTRE = 48.0

    /** The cave entrance (portal 20608) and where it and the exit portal 30203 bring you. */
    val LOBBY_ARRIVAL = Tile(1677, 5598)
    val LOBBY_RETURN = Tile(1710, 5599)
    val GROTTO_RETURN = Tile(2969, 9672)
    val LOBBY_PASSAGE = Tile(1718, 5598)
    val WAITING_PASSAGE = Tile(1652, 5600)

    /** A teleport house: a room of 3x3 around its portal, one barrier in the middle of each side. The barrier tile is the tile outside. */
    class House(val portal: Tile) {
        val barriers: List<Tile> = SIDES.map { (dx, dz) -> portal.transform(dx * 2, dz * 2) }

        fun inside(tile: Tile): Boolean = tile.height == portal.height && max(abs(tile.x - portal.x), abs(tile.z - portal.z)) <= 1

        fun interior(): List<Tile> = SIDES.map { (dx, dz) -> portal.transform(dx, dz) }

        fun innerSide(barrier: Tile): Tile = Tile(portal.x + (barrier.x - portal.x) / 2, portal.z + (barrier.z - portal.z) / 2)
    }

    private val SIDES = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)

    val HOUSES = listOf(House(at(35, 55)), House(at(51, 56)), House(at(40, 35)), House(at(60, 40)))
    val DISPENSERS = listOf(at(10, 49), at(18, 25), at(22, 73), at(45, 12), at(45, 83), at(71, 67), at(78, 28), at(84, 47))
    val CENTRE_TILES: List<Tile> = (-2 until 2).flatMap { dx -> (-2 until 2).map { dz -> at(CENTRE.toInt() + dx, CENTRE.toInt() + dz) } }

    private fun at(x: Int, z: Int): Tile = ORIGIN.transform(x, z)

    fun inLobby(tile: Tile): Boolean = tile.height == 0 && tile.x in 1674..1721 && tile.z in 5593..5607

    fun inWaitingRoom(tile: Tile): Boolean = tile.height == 0 && tile.x in 1605..1656 && tile.z in 5583..5621

    fun inArena(tile: Tile): Boolean = tile.height == 0 && tile.x - ORIGIN.x in 0 until SIZE_X && tile.z - ORIGIN.z in 0 until SIZE_Z

    fun distanceFromCentre(tile: Tile): Double = hypot(tile.x - ORIGIN.x + 0.5 - CENTRE, tile.z - ORIGIN.z + 0.5 - CENTRE)

    /** Charges per three seconds: the closer to the Fist, the more. */
    fun chargeRate(tile: Tile): Int {
        val distance = distanceFromCentre(tile)
        return when {
            distance < 4 -> CENTRE_RATE
            distance < 8 -> 21
            distance < 18 -> 15
            distance < 26 -> 10
            distance < 34 -> 6
            else -> 3
        }
    }

    const val CENTRE_RATE = 28

    fun houseAt(tile: Tile): House? = HOUSES.firstOrNull { it.inside(tile) }

    fun houseOfBarrier(tile: Tile): House? = HOUSES.firstOrNull { tile in it.barriers }
}
