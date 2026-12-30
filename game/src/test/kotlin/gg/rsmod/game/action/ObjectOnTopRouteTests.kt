package gg.rsmod.game.action

import gg.rsmod.game.fs.DefinitionSet
import gg.rsmod.game.fs.def.ObjectDef
import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.CollisionManager
import gg.rsmod.game.model.collision.CollisionUpdate
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.entity.StaticObject
import gg.rsmod.game.model.path.strategy.BFSPathFindingStrategy
import gg.rsmod.game.model.region.ChunkSet
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Night run 26-12: whoever stands on a staircase in a closed corner (Al Kharid 35645 at 3284,3190,1) can use it, as in OSRS (the bodies
 * overlap = reached). With any free side the route still ends beside the object.
 */
class ObjectOnTopRouteTests {
    private val stairs = StaticObject(STAIRS, 10, 0, Tile(3284, 3190, 1))

    @Test
    fun `standing on an object nobody can stand beside counts as reached`() {
        val plan = plan(standing = stairs.tile, closed = Direction.NESW.map { stairs.tile.step(it) })
        assertTrue(plan.route.success)
        assertEquals(stairs.tile, plan.route.tail)
    }

    @Test
    fun `with a free side the route ends beside the object, not on it`() {
        val plan = plan(standing = stairs.tile.transform(0, -4), closed = emptyList())
        assertTrue(plan.route.success)
        assertEquals(stairs.tile.transform(0, -1), plan.route.tail)
    }

    @Test
    fun `an object nobody can stand beside stays out of reach from further away`() {
        val plan = plan(standing = stairs.tile.transform(0, -4), closed = Direction.NESW.map { stairs.tile.step(it) } + stairs.tile)
        assertFalse(plan.route.success)
    }

    @Test
    fun `a mask that only leaves walled sides open does not lock the object`() {
        // Falador 11741 at 2946,3363,1: the mask leaves the west open, a wall stands there; the free side is the east.
        val east = stairs.tile.transform(3, 0)
        val west = stairs.tile.step(Direction.WEST)
        val locked = plan(standing = east, closed = listOf(west, stairs.tile), mask = 0x1 or 0x2 or 0x4)
        assertTrue(locked.route.success)
        assertEquals(stairs.tile.step(Direction.EAST), locked.route.tail)
    }

    @Test
    fun `a mask with a free open side still sends everyone to that side`() {
        val east = stairs.tile.transform(3, 0)
        val plan = plan(standing = east, closed = listOf(stairs.tile), mask = 0x1 or 0x2 or 0x4)
        assertTrue(plan.route.success)
        assertEquals(stairs.tile.step(Direction.WEST), plan.route.tail)
    }

    /** Audit 30-12: a varbit can hide an object from one player (transform -1); his click on it crashed the action. */
    @Test
    fun `an object hidden from this player falls back to its own definition`() {
        val own = ObjectDef(STAIRS).apply { name = "Stairs" }
        val definitions = mockk<DefinitionSet>()
        every { definitions.getNullable(ObjectDef::class.java, -1) } returns null
        every { definitions.get(ObjectDef::class.java, STAIRS) } returns own
        val player = mockk<Player>(relaxed = true)
        every { player.world.definitions } returns definitions
        assertEquals(own, ObjectPathAction.shownDef(player, stairs, -1))
    }

    private fun plan(
        standing: Tile,
        closed: List<Tile>,
        mask: Int = 0,
    ): ObjectPathAction.ObjectRoute {
        val collision = CollisionManager(ChunkSet(mockk<World>(relaxed = true)))
        if (closed.isNotEmpty()) {
            val update = CollisionUpdate.Builder().apply { setType(CollisionUpdate.Type.ADD) }
            closed.forEach { update.putTile(it, false, *Direction.NESW) }
            collision.applyUpdate(update.build())
        }
        val definitions = mockk<DefinitionSet>()
        every { definitions.get(ObjectDef::class.java, STAIRS) } returns ObjectDef(STAIRS).apply {
            name = "Stairs"
            clipMask = mask
        }
        val world = mockk<World>(relaxed = true)
        every { world.definitions } returns definitions
        every { world.collision } returns collision
        val player = mockk<Player>(relaxed = true)
        every { player.world } returns world
        every { player.tile } returns standing
        every { player.getSize() } returns 1
        every { player.createPathFindingStrategy(any()) } answers {
            BFSPathFindingStrategy(
                collision,
                maxDistance = BFSPathFindingStrategy.PLAYER_MAX_DISTANCE,
                maxNodes = BFSPathFindingStrategy.PLAYER_MAX_NODES,
                osrsPlayerRules = true,
            )
        }
        return ObjectPathAction.planRoute(player, stairs, null)
    }

    private companion object {
        const val STAIRS = 35645
    }
}
