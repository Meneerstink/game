package gg.rsmod.plugins.api.ext

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** A4 + K02 N397: a pet head is zoomed out when it overflows its frame and zoomed in when it is drawn far too small. */
class NpcChatheadFitTests {
    private val surface = NpcChatheadFit.DIALOGUE
    private val roomV = (surface.anchorY - surface.frameY1) + (surface.frameY2 - surface.anchorY)

    @Test
    fun `a head that fits its frame keeps the cache camera`() {
        val half = (roomV * 0.8 / 2).toInt() - 2
        val fit = NpcChatheadFit.fit(surface, NpcChatheadFit.Extents(half, half, 10, 10))
        assertEquals(surface.zoom, fit.zoom)
        assertEquals(false, fit.moved)
    }

    @Test
    fun `a wide but low head that fills under three quarters of its frame is zoomed in`() {
        // N397 10-29: Yami (23/23/30/40) filled 62% of the dialogue's width and kept the cache camera - it looked tiny.
        val fit = NpcChatheadFit.fit(surface, NpcChatheadFit.Extents(23, 23, 30, 40))
        assertTrue(fit.zoom < surface.zoom, "zoom ${fit.zoom}")
    }

    @Test
    fun `a head that overflows is zoomed out`() {
        val fit = NpcChatheadFit.fit(surface, NpcChatheadFit.Extents(roomV, roomV, 20, 20))
        assertTrue(fit.zoom > surface.zoom, "zoom ${fit.zoom}")
    }

    @Test
    fun `a head drawn far too small is zoomed in until it fills most of the frame`() {
        val fit = NpcChatheadFit.fit(surface, NpcChatheadFit.Extents(8, 8, 8, 8))
        assertTrue(fit.zoom < surface.zoom, "zoom ${fit.zoom}")
        // 20 px tall (with the 2-px pad per side) out of the frame's room: drawn at FILL of the frame after the zoom.
        val drawn = 20.0 * surface.zoom / fit.zoom
        assertEquals(NpcChatheadFit.FILL, drawn / roomV, 0.02)
    }

    @Test
    fun `the broad hat of a combat pet hangs in the middle of Follower Details, a tall head stays where it was`() {
        val panel = NpcChatheadFit.PANEL
        val sushiChef = NpcChatheadFit.Extents(55, 33, 85, 87)
        val fit = NpcChatheadFit.fit(panel, sushiChef, fill = NpcChatheadFit.FIGHTER_FILL)
        assertEquals(12, fit.y - panel.boxY, "his head hung this much too high (SPELER-20261229-39)")
        assertEquals(panel.boxY, NpcChatheadFit.fit(panel, sushiChef).y, "only for a combat pet")
        val tall = NpcChatheadFit.fit(panel, NpcChatheadFit.Extents(40, 40, 30, 30), fill = NpcChatheadFit.FIGHTER_FILL)
        assertEquals(panel.boxY, tall.y)
    }
}
