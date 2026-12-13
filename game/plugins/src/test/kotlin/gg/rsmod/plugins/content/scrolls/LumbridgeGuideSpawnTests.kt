package gg.rsmod.plugins.content.scrolls

import gg.rsmod.game.model.Direction
import gg.rsmod.plugins.testutil.RealMapWorld
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LumbridgeGuideSpawnTests {
    @Test
    fun `the Guide spawns on open ground with a walkable exit`() {
        val collision = RealMapWorld.world.collision
        val spawn = TreasureTrailPuzzleDialogue.lumbridgeGuideSpawn

        assertFalse(collision.isClipped(spawn), "Guide's spawn is clipped at $spawn")
        assertTrue(Direction.NESW.any { collision.canStep(spawn, it) }, "Guide cannot leave $spawn")
    }
}
