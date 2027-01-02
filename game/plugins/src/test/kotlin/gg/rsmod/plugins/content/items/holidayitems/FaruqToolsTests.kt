package gg.rsmod.plugins.content.items.holidayitems

import gg.rsmod.game.model.Tile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** RuneScape Wiki pages of Faruq's Tools for Games (Ticker, Timepiece, Magic skullball, Marker seeds). */
class FaruqToolsTests {
    @Test
    fun `the ticker counts to a thousand and starts again`() {
        assertEquals(1, FaruqTools.nextTick(0))
        assertEquals(1000, FaruqTools.nextTick(999))
        assertEquals(0, FaruqTools.nextTick(1000))
    }

    @Test
    fun `the timepiece shows days, hours, minutes and seconds`() {
        assertEquals("0 seconds", FaruqTools.duration(0))
        assertEquals("1 second", FaruqTools.duration(2))
        assertEquals("1 minute", FaruqTools.duration(100))
        assertEquals("1 day, 1 hour, 1 minute, 6 seconds", FaruqTools.duration(144_000 + 6_000 + 100 + 10))
    }

    @Test
    fun `the skullball knows twelve long answers and eight colours, a plant for each of eight directions`() {
        assertEquals(12, FaruqTools.LONG.toSet().size)
        assertEquals(14, FaruqTools.ACTIVITIES.toSet().size)
        assertEquals(8, FaruqTools.COLOURS.toSet().size)
        assertEquals(8, FaruqTools.PLANTS.values.toSet().size)
        assertEquals(9, FaruqTools.PLANT_IDS.size)
    }

    /** Wiki "Ring of seeking (seek)": "a 21x21 tile area centred on the seeker". */
    @Test
    fun `the ring of seeking reaches ten squares on the same floor`() {
        val seeker = Tile(3300, 3200, 0)
        assertTrue(FaruqTools.inReach(seeker, Tile(3310, 3190, 0)))
        assertFalse(FaruqTools.inReach(seeker, Tile(3311, 3200, 0)))
        assertFalse(FaruqTools.inReach(seeker, Tile(3300, 3200, 1)))
    }

    @Test
    fun `the book fits its pages`() = assertTrue(FaruqTools.TOOLONOMICON.pages.isNotEmpty())
}
