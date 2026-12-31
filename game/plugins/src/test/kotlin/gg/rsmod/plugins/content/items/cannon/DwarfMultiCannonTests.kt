package gg.rsmod.plugins.content.items.cannon

import gg.rsmod.game.model.Tile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DwarfMultiCannonTests {
    private val centre = Tile(3200, 3200, 0)

    @Test
    fun `north polygon covers tiles north of the cannon and not south`() {
        val north = DwarfMultiCannon.Direction.NORTH.translated(centre)
        assertTrue(DwarfMultiCannon.polygonContains(north, 3200, 3205))
        assertFalse(DwarfMultiCannon.polygonContains(north, 3200, 3195))
        val south = DwarfMultiCannon.Direction.SOUTH.translated(centre)
        assertTrue(DwarfMultiCannon.polygonContains(south, 3200, 3195))
    }

    @Test
    fun `rotation goes round all eight directions`() {
        var d = DwarfMultiCannon.Direction.NORTH
        repeat(8) { d = d.next() }
        assertEquals(DwarfMultiCannon.Direction.NORTH, d)
    }

    @Test
    fun `grand exchange is a no-cannon region like OSRS`() {
        assertEquals(
            "The Grand Exchange staff prefer not to have heavy artillery operated around their premises.",
            DwarfMultiCannon.BANNED_REGIONS[Tile(3150, 3482, 0).regionId],
        )
    }

    /** OSRS Wiki infobox "immunecannon": jellies, turoths, spirituals and Vorkath yes; dagannoths, hellhounds and fire giants no. */
    @Test
    fun `the cannon leaves the immune monsters alone`() {
        listOf(1637, 1626, 6255, 15511, 15566, 15629).forEach { assertEquals(true, CannonImmunity.isImmune(it), "npc $it") }
        listOf(2455, 6210, 110, 1, 41).forEach { assertEquals(false, CannonImmunity.isImmune(it), "npc $it") }
    }

    /** OSRS Wiki "Dwarf multicannon": broken after 25 minutes, gone after 10 more; the lines are the ones RuneLite's timers read. */
    @Test
    fun `the cannon breaks after 25 minutes and is gone after 35`() {
        assertEquals(2500, DwarfMultiCannon.BREAK_TICKS)
        assertEquals(3500, DwarfMultiCannon.DECAY_TICKS)
        assertEquals("<col=ef1020>Your cannon has broken!", DwarfMultiCannon.BROKEN_MESSAGE)
        assertEquals("You repair your cannon, restoring it to working order.", DwarfMultiCannon.REPAIRED_MESSAGE)
    }

    @Test
    fun `castle wars, pest control and tzhaar city refuse a cannon`() {
        listOf(Tile(2440 - 40, 3090, 0), Tile(2657, 2600, 0), Tile(4670, 5080, 0)).forEach { assertTrue(it.regionId in DwarfMultiCannon.BANNED_REGIONS, "$it") }
    }
}
