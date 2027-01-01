package gg.rsmod.game.tools.importer

import kotlin.test.Test
import kotlin.test.assertContentEquals

class NpcFixedHeightToolTests {
    /** Npc 8281 as it stands in the 667 cache. */
    private val elemental =
        "7f037e0c031f41747461636b005f01c67b015e8615f715f715f715f70f7a06eb0242616c616e636520456c656d656e74616c000101ae873c01aec5770389002a00"
            .chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `only the fixed height goes, and only once`() {
        val out = NpcFixedHeightTool.withoutFixedHeight(elemental)
        assertContentEquals(elemental.copyOfRange(0, 16) + elemental.copyOfRange(19, elemental.size), out)
        assertContentEquals(out, NpcFixedHeightTool.withoutFixedHeight(out))
    }
}
