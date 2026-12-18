package gg.rsmod.plugins.content.skills.woodcutting

import gg.rsmod.game.model.Tile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** HERC-WOODCUTTING-FORESTRY-TIMER: donor values rsmod configs/TreeLocs.kt:128-265 (param despawn_time). */
class ForestryTimerTests {
    @Test
    fun `despawn times are the rsmod TreeLocs values`() {
        assertEquals(45, ForestryTimer.despawnTicks(TreeType.OAK))
        assertEquals(50, ForestryTimer.despawnTicks(TreeType.WILLOW))
        assertEquals(50, ForestryTimer.despawnTicks(TreeType.TEAK))
        assertEquals(100, ForestryTimer.despawnTicks(TreeType.MAPLE))
        assertEquals(100, ForestryTimer.despawnTicks(TreeType.MAHOGANY))
        assertEquals(190, ForestryTimer.despawnTicks(TreeType.YEW))
        assertEquals(390, ForestryTimer.despawnTicks(TreeType.MAGIC))
        assertEquals(60, ForestryTimer.despawnTicks(TreeType.HOLLOW))
        // rsmod regular(): no despawn_time, deplete chance stays.
        assertFalse(ForestryTimer.hasTimer(TreeType.TREE))
        assertFalse(ForestryTimer.hasTimer(TreeType.ACHEY))
        assertFalse(ForestryTimer.hasTimer(TreeType.IVY))
    }

    @Test
    fun `a yew only falls after 190 ticks of continuous cutting`() {
        val tile = Tile(9001, 9001, 0)
        ForestryTimer.clear(tile)
        var now = 1000
        ForestryTimer.swing(tile, 1753, now)
        while (now < 1000 + 188) {
            now += ForestryTimer.SWING_INTERVAL
            ForestryTimer.swing(tile, 1753, now)
            if (now - 1000 < 190) assertFalse(ForestryTimer.despawnRequired(tile, TreeType.YEW), "fell early at ${now - 1000}")
        }
        now += ForestryTimer.SWING_INTERVAL
        ForestryTimer.swing(tile, 1753, now)
        assertTrue(ForestryTimer.despawnRequired(tile, TreeType.YEW))
        ForestryTimer.clear(tile)
        assertEquals(0, ForestryTimer.activelyCutTicks(tile))
    }

    @Test
    fun `two players on one tree do not make it fall faster`() {
        val tile = Tile(9002, 9002, 0)
        ForestryTimer.clear(tile)
        // Player A swings on even cycles, player B two ticks later: 40 ticks of cutting.
        for (t in 0..40 step 2) ForestryTimer.swing(tile, 10820, 5000 + t)
        assertEquals(40, ForestryTimer.activelyCutTicks(tile))
        assertFalse(ForestryTimer.despawnRequired(tile, TreeType.OAK))
        ForestryTimer.clear(tile)
    }

    @Test
    fun `the timer runs back while nobody cuts and is gone at zero`() {
        val tile = Tile(9003, 9003, 0)
        ForestryTimer.clear(tile)
        for (t in 0..40 step 4) ForestryTimer.swing(tile, 10820, 7000 + t)
        assertEquals(40, ForestryTimer.activelyCutTicks(tile))
        // 20 ticks away: this swing's cycle counts (+4), 16 idle ticks (-16).
        ForestryTimer.swing(tile, 10820, 7040 + 20)
        assertEquals(28, ForestryTimer.activelyCutTicks(tile))
        // Long away: back to 0 (new controller).
        ForestryTimer.swing(tile, 10820, 7060 + 500)
        assertEquals(0, ForestryTimer.activelyCutTicks(tile))
        ForestryTimer.clear(tile)
    }
}
