package gg.rsmod.plugins.content.areas.karamja

import gg.rsmod.game.model.Tile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Night run 31-12: chopping a dense bush or tree brings the player to its other side. */
class KharaziJungleTests {
    private val bush = Tile(2793, 2939)

    @Test
    fun `he walks through a bush to the other side`() {
        val from = Tile(2793, 2940)
        val step = KharaziJungle.towards(from, bush, 1, 1)
        assertEquals(0 to -1, step)
        assertEquals(Tile(2793, 2938), KharaziJungle.otherSide(from, bush, 1, 1, step!!) { true })
        assertEquals(bush, KharaziJungle.otherSide(from, bush, 1, 1, step) { false }, "nothing to stand on behind it: he stays in the bush")
    }

    @Test
    fun `a tree of two by two is crossed from every side`() {
        val tree = Tile(2800, 2937)
        fun cross(x: Int, z: Int): Tile {
            val from = Tile(x, z)
            return KharaziJungle.otherSide(from, tree, 2, 2, KharaziJungle.towards(from, tree, 2, 2)!!) { true }
        }
        assertEquals(Tile(2801, 2936), cross(2801, 2939))
        assertEquals(Tile(2800, 2939), cross(2800, 2936))
        assertEquals(Tile(2802, 2938), cross(2799, 2938))
        assertEquals(Tile(2799, 2937), cross(2802, 2937))
    }

    @Test
    fun `inside a bush there is no side, the last direction carries him out`() {
        assertNull(KharaziJungle.towards(bush, bush, 1, 1))
        assertEquals(Tile(2793, 2938), KharaziJungle.otherSide(bush, bush, 1, 1, 0 to -1) { true })
    }
}
