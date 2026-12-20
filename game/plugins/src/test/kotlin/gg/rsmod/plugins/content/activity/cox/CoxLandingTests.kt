package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.Direction
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.collision.CollisionManager
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * SPELER-20261220-9 (20-12): the Olm entrance lay under the 1x3 emergency-exit rope (solid scenery flags only its own tiles, so
 * canTraverse from inside it passed) and the raider stood on the rope: 'I can't reach that!'. A landing must be enterable.
 */
class CoxLandingTests {
    private fun world(solid: Set<Tile>): World {
        val clip = mockk<CollisionManager>()
        every { clip.canTraverse(any(), any(), any(), any()) } returns true
        every { clip.canStep(any(), any()) } answers {
            val from = firstArg<Tile>(); val dir = secondArg<Direction>()
            from !in solid && from.step(dir) !in solid
        }
        val w = mockk<World>(relaxed = true)
        every { w.collision } returns clip
        return w
    }

    @Test fun `a landing never lies inside solid scenery`() {
        val entrance = Tile(6416, 656)
        val rope = setOf(Tile(6416, 654), Tile(6416, 655), Tile(6416, 656))
        val landing = CoxRaids.nearestOpen(world(rope), entrance)
        assertNotEquals(entrance, landing)
        assert(landing !in rope) { "landed on the rope at $landing" }
        assertEquals(1, maxOf(kotlin.math.abs(landing.x - entrance.x), kotlin.math.abs(landing.z - entrance.z)), "the nearest ring")
    }

    @Test fun `an open landing stays where it is`() {
        val tile = Tile(6416, 660)
        assertEquals(tile, CoxRaids.nearestOpen(world(emptySet()), tile))
    }
}
