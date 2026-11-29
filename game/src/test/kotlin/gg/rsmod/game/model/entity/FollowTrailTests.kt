package gg.rsmod.game.model.entity

import com.displee.cache.CacheLibrary
import gg.rsmod.game.DevContext
import gg.rsmod.game.GameContext
import gg.rsmod.game.model.MovementQueue
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import io.mockk.mockk
import io.netty.channel.embedded.EmbeddedChannel
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * PATHING-DONORS deel 1: OSRS Follow walks onto the tile the target last stepped off (Wiki Pathfinding "Following",
 * Darkan Entity.getTileBehind). [Pawn.previousStepTile] is that tile: the start of a walk step, the tile in between for a run step.
 */
class FollowTrailTests {
    private val world =
        World(mockk<GameContext>(relaxed = true), mockk<DevContext>(relaxed = true)).also {
            it.filestore = CacheLibrary(Paths.get("..", "data", "cache").toFile().toString())
            it.definitions.loadAll(it.filestore)
            it.coroutineDispatcher = kotlinx.coroutines.Dispatchers.Unconfined
        }

    private fun player(at: Tile): Client {
        val client = Client(EmbeddedChannel(), world)
        client.loginUsername = "followtrail"
        client.username = "followtrail"
        client.tile = at
        client.lastTile = Tile(at)
        return client
    }

    @Test
    fun `a walk step leaves the tile it started on as the trail`() {
        val start = Tile(3200, 3200)
        val p = player(start)
        assertNull(p.previousStepTile)
        p.movementQueue.addStep(Tile(3201, 3200), MovementQueue.StepType.FORCED_WALK, detectCollision = false)
        p.movementQueue.addStep(Tile(3202, 3200), MovementQueue.StepType.FORCED_WALK, detectCollision = false)
        p.movementQueue.cycle()
        assertEquals(Tile(3201, 3200), p.tile)
        assertEquals(start, p.previousStepTile)
        p.movementQueue.cycle()
        assertEquals(Tile(3201, 3200), p.previousStepTile)
    }

    @Test
    fun `a run step leaves the tile in between as the trail`() {
        val p = player(Tile(3200, 3200))
        p.movementQueue.addStep(Tile(3201, 3200), MovementQueue.StepType.FORCED_RUN, detectCollision = false)
        p.movementQueue.addStep(Tile(3202, 3200), MovementQueue.StepType.FORCED_RUN, detectCollision = false)
        p.runEnergy = 100.0
        p.movementQueue.cycle()
        assertEquals(Tile(3202, 3200), p.tile)
        assertEquals(Tile(3201, 3200), p.previousStepTile)
    }

    @Test
    fun `standing still keeps the last trail`() {
        val p = player(Tile(3200, 3200))
        p.movementQueue.addStep(Tile(3200, 3201), MovementQueue.StepType.FORCED_WALK, detectCollision = false)
        p.movementQueue.cycle()
        p.movementQueue.cycle()
        assertEquals(Tile(3200, 3200), p.previousStepTile)
    }
}
