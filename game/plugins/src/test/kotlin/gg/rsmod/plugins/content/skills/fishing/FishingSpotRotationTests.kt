package gg.rsmod.plugins.content.skills.fishing

import gg.rsmod.game.model.Tile
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Audit 25-12: a fishing spot only moves inside its own area. */
class FishingSpotRotationTests {
    @Test
    fun `a tile belongs to one area only`() {
        val twice = FishingSpotRotation.AREAS.values.flatten().groupingBy { it }.eachCount().filterValues { it > 1 }.keys
        assertTrue(twice.isEmpty(), "in two areas: $twice")
    }

    @Test
    fun `an area has no tile of another place`() {
        FishingSpotRotation.AREAS.forEach { (name, tiles) ->
            val x = tiles.map { it.x }.sorted()[tiles.size / 2]
            val z = tiles.map { it.z }.sorted()[tiles.size / 2]
            tiles.forEach { assertTrue(abs(it.x - x) <= 45 && abs(it.z - z) <= 45, "$name has $it far from $x,$z") }
        }
    }

    @Test
    fun `Shilo Village and the Lumbridge river keep their spots`() {
        assertEquals(FishingSpotRotation.AREAS["SHILO"], FishingSpotRotation.areaOf(Tile(2853, 2977, 0)))
        assertEquals(FishingSpotRotation.AREAS["LUMBRIDGE"], FishingSpotRotation.areaOf(Tile(3239, 3241, 0)))
        assertEquals(FishingSpotRotation.AREAS["CASTLEWAR"], FishingSpotRotation.areaOf(Tile(2461, 3150, 0)))
    }
}
