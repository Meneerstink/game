package gg.rsmod.plugins.content.objs

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Night run 31-12: the museum map and the star charts. */
class SmallObjectsTests {
    @Test
    fun `every stair of the museum map leads one floor up or down and back again`() {
        val floors = listOf(SmallObjects.MUSEUM_BASEMENT, SmallObjects.MUSEUM_GROUND, SmallObjects.MUSEUM_FIRST, SmallObjects.MUSEUM_TOP)
        val links = SmallObjects.MUSEUM_STAIRS.map { (from, to) -> from.first to to }.toSet()
        links.forEach { (from, to) -> assertEquals(1, kotlin.math.abs(floors.indexOf(from) - floors.indexOf(to)), "$from -> $to") }
        assertTrue(links.all { (from, to) -> (to to from) in links })
        assertEquals(6, links.size)
    }

    @Test
    fun `a wall map shows its own floor`() {
        assertEquals(listOf(83, 80, 82), (0..2).map(SmallObjects::museumMap))
    }

    @Test
    fun `twelve signs, each with its own model`() {
        assertEquals(12, SmallObjects.CONSTELLATIONS.values.map { it.second }.toSet().size)
        assertEquals((19..30).toSet(), SmallObjects.CONSTELLATIONS.keys)
    }
}
