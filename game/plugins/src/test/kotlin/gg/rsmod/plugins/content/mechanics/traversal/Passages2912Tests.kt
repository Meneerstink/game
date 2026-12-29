package gg.rsmod.plugins.content.mechanics.traversal

import gg.rsmod.game.model.Tile
import gg.rsmod.plugins.content.mechanics.objteleports.ObjectTeleports
import gg.rsmod.plugins.content.skills.summoning.SummoningTestCache
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Passages2912Tests {
    @Test
    fun `the shortcuts lead to the other side both ways`() {
        val fence = Tile(3230, 3331, 0)
        assertEquals(Tile(3230, 3330, 0), fenceLanding(fence, fence))
        assertEquals(fence, fenceLanding(Tile(3230, 3330, 0), fence))
        val railing = Tile(3083, 3353, 0)
        assertEquals(Tile(3084, 3353, 0), railingLanding(railing, railing))
        assertEquals(railing, railingLanding(Tile(3084, 3353, 0), railing))
        val rocks = Tile(2595, 2870, 0)
        assertEquals(Tile(2596, 2869, 0), rockPassageLanding(Tile(2596, 2871, 0), rocks))
        assertEquals(Tile(2596, 2871, 0), rockPassageLanding(Tile(2596, 2869, 0), rocks))
    }

    @Test
    fun `the barriers of Port Phasmatys let him through on his own row and know the inside of the town`() {
        assertEquals(Tile(3653, 3486, 0), phasmatysLanding(Tile(3651, 3486, 0)))
        assertEquals(Tile(3651, 3485, 0), phasmatysLanding(Tile(3653, 3485, 0)))
        assertEquals(Tile(3659, 3507, 0), phasmatysLanding(Tile(3659, 3509, 0)))
        assertEquals(Tile(3660, 3509, 0), phasmatysLanding(Tile(3660, 3507, 0)))
        assertNull(phasmatysLanding(Tile(3655, 3490, 0)))
        assertFalse(insidePhasmatys(Tile(3651, 3485, 0)))
        assertFalse(insidePhasmatys(Tile(3660, 3509, 0)))
        assertTrue(insidePhasmatys(Tile(3653, 3485, 0)))
        assertTrue(insidePhasmatys(Tile(3660, 3507, 0)))
    }

    @Test
    fun `the dead passages have a way in and a way back`() {
        ObjectTeleports.loadAll(Paths.get("..", "..", "data", "cfg", "object-teleports"))
        fun leads(id: Int, x: Int, z: Int, option: String, height: Int = 0) =
            assertNotNull(ObjectTeleports.find(Tile(x, z, height), setOf(id), option), "$id at $x,$z")
        // The Kalphite Lair, its queen's tunnel, the Artisans' Workshop, the Desert Mining Camp, Mort'ton and Tolna's rift.
        leads(48802, 3227, 3108, "climb-down")
        leads(48803, 3509, 9497, "climb-down", height = 2)
        leads(29386, 3061, 3336, "climb")
        leads(29392, 3068, 9710, "climb")
        leads(2675, 3301, 3036, "open")
        leads(2691, 3279, 9426, "open")
        leads(6969, 3524, 3283, "board")
        leads(13968, 3310, 3452, "enter")
        leads(5857, 2801, 3702, "enter")
        leads(5858, 2805, 10104, "exit")
        // The Kalphite tunnel has no option of its own, only its form with a rope has: it must survive the check at the start of the server.
        val definitions = SummoningTestCache.definitions
        ObjectTeleports.retainValid { ObjectTeleports.optionsOf(definitions, it) }
        KALPHITE_ROPES.keys.forEach { assertTrue("Climb-down" in ObjectTeleports.optionsOf(definitions, it).orEmpty()) }
        leads(48802, 3227, 3108, "climb-down")
        leads(48803, 3509, 9497, "climb-down", height = 2)
    }
}
