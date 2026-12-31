package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.plugins.content.areas.poh.PohRooms.RoomType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PohMaxTests {
    /** Doorways as a corridor (2) or on every side; the real ones come from the cache. */
    private fun doors(type: RoomType, rot: Int): Set<Int> =
        (if (type.kind == PohRooms.Kind.LAND || type.name.contains("HALL") || type == RoomType.DUNGEON_STAIRS) setOf(0, 1, 2, 3) else setOf(1, 3)).map { (it + rot) and 3 }.toSet()

    @Test
    fun `every room is in the house once, on its own cell and floor`() {
        val rooms = PohMax.plan(1 to 1, setOf(0, 1, 2, 3), ::doors)
        RoomType.values().filter { it != RoomType.DUNGEON_PIT }.forEach { type -> assertTrue(rooms.any { it.type == type }, "$type") }
        assertEquals(rooms.size, rooms.map { Triple(it.x, it.z, it.plane) }.toSet().size)
        assertTrue(rooms.none { it.plane == PohRooms.GROUND_FLOOR && it.x == 1 && it.z == 1 }, "the garden with the portal stays")
        assertTrue(rooms.size <= PohRooms.maxRooms(99))
        val cells = rooms.map { it.x to it.z } + (1 to 1)
        assertTrue(cells.maxOf { it.first } - cells.minOf { it.first } < 7 && cells.maxOf { it.second } - cells.minOf { it.second } < 7)
    }

    @Test
    fun `the highest piece of a spot`() {
        assertEquals("SG_ORNATE_REJUVENATION_POOL", PohMax.highest(PohFurniture.HOTSPOTS.first { it.key == "SG_POOL" })?.key)
        assertEquals("OPULENT_RUG_CORNER", PohMax.highest(PohFurniture.HOTSPOTS.first { it.key == "RUG" })?.key)
    }
}
