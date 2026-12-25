package gg.rsmod.plugins.content.activity.fist_of_guthix

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.plugins.testutil.RealMapWorld
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The cave on the real map: where the players walk, and that a teleport house is shut. */
class FogArenaMapTests {
    private val world get() = RealMapWorld.world

    @Test
    fun `the arena is one open field with four shut houses`() {
        val field = Landing.pocket(world.collision, FogArena.CENTRE_TILES.first(), limit = 20_000)
        FogArena.CENTRE_TILES.forEach { assertTrue(it in field, "$it") }
        FogArena.DISPENSERS.forEach { stone ->
            assertTrue(listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dz) -> stone.transform(dx, dz) in field }, "$stone can be reached")
        }
        FogArena.HOUSES.forEach { house ->
            house.barriers.forEach { barrier ->
                assertTrue(barrier in field, "barrier $barrier")
                assertTrue(house.inside(house.innerSide(barrier)))
                assertFalse(house.innerSide(barrier) in field, "the house at ${house.portal} is shut")
            }
            assertTrue(house.interior().all { house.inside(it) })
        }
        assertTrue(field.all { FogArena.inArena(it) }, "nobody walks out of the arena")
    }

    @Test
    fun `lobby and waiting room are apart, and everybody lands on his feet`() {
        val lobby = Landing.pocket(world.collision, FogArena.LOBBY_ARRIVAL, limit = 5000)
        listOf(FogArena.LOBBY_RETURN, FogArena.LOBBY_PASSAGE, Tile(1697, 5603), Tile(1705, 5597), Tile(1696, 5600), Tile(1693, 5598), Tile(1699, 5599)).forEach {
            assertTrue(it in lobby, "$it")
        }
        assertTrue(lobby.all { FogArena.inLobby(it) })
        val waiting = Landing.pocket(world.collision, FogArena.WAITING_PASSAGE, limit = 5000)
        assertTrue(waiting.size > 300 && waiting.all { FogArena.inWaitingRoom(it) })
        assertTrue(Landing.pocket(world.collision, FogArena.GROTTO_RETURN).size >= Landing.OPEN_GROUND)
    }
}
