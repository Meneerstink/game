package gg.rsmod.plugins.content.quests.foundation

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.collision.Landing
import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikCouncil
import gg.rsmod.plugins.content.quests.foundation.bracket.FremennikTasks
import gg.rsmod.plugins.content.quests.foundation.bracket.KOSCHEI_ARENA
import gg.rsmod.plugins.testutil.RealMapWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FremennikTrialsTests {
    @Test
    fun `every link of Sigmund's chain wants what the one before gives`() {
        val chain = FremennikCouncil.CHAIN
        assertEquals(-1, chain.first().want)
        chain.zipWithNext { a, b -> assertEquals(a.give, b.want, b.who) }
        assertEquals(chain.size, chain.map { it.npc }.distinct().size)
    }

    @Test
    fun `four fifths of a bucket can be measured`() {
        // Fill the jug, pour, fill, pour (1 left), empty the bucket, pour the 1, fill the jug, pour: 4.
        var bucket = FremennikTasks.poured(3, 0, 5).second
        val rest = FremennikTasks.poured(3, bucket, 5)
        assertEquals(1 to 5, rest)
        bucket = FremennikTasks.poured(rest.first, 0, 5).second
        assertEquals(0 to 4, FremennikTasks.poured(3, bucket, 5))
    }

    @Test
    fun `the talisman points the right way`() {
        assertEquals("north", FremennikTasks.direction(Tile(2672, 3600), Tile(2672, 3640)))
        assertEquals("south-west", FremennikTasks.direction(Tile(2690, 3660), Tile(2672, 3640)))
    }

    @Test
    fun `only the longhall stage counts as the stage`() {
        assertTrue(FremennikTasks.onStage(Tile(2659, 3683)))
        assertFalse(FremennikTasks.onStage(Tile(2659, 3676)))
    }

    @Test
    fun `the cellar and the houses are open ground`() {
        val collision = RealMapWorld.world.collision
        assertTrue(KOSCHEI_ARENA in Landing.pocket(collision, FremennikTasks.KOSCHEI_LANDING, 400), "ladder to Koschei")
        assertTrue(FremennikTasks.DRAUGEN_SPOT in Landing.pocket(collision, Tile(2660, 3653), 6000), "Sigli to the Draugen")
        assertTrue(Tile(2659, 3683) in Landing.pocket(collision, Tile(2666, 3683), 400), "stage door to the stage")
        assertTrue(Tile(2636, 3666) in Landing.pocket(collision, Tile(2636, 3662), 60), "east ladder to the east door")
    }
}
