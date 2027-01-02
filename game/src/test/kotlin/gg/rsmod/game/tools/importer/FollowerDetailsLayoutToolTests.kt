package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.model.FollowerDetailsWidgets as W
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** FOLLOWER-DETAILS-TAB-2612: layout v4 = the original 662 + two upright bars (GOEDGEKEURDE-ONTWERPEN A-D). */
class FollowerDetailsLayoutToolTests {
    private val original = mapOf(
        13 to listOf(121, 169, 32, 47), 14 to listOf(121, 210, 32, 47),
        49 to listOf(23, 216, 38, 38), 50 to listOf(29, 223, 25, 25), 51 to listOf(76, 216, 38, 38), 52 to listOf(83, 223, 25, 25),
        67 to listOf(23, 170, 38, 38), 68 to listOf(28, 179, 29, 21), 69 to listOf(76, 170, 38, 38), 70 to listOf(82, 177, 25, 25),
    )
    private val moved = mapOf(13 to 8, 14 to 8, 49 to -10, 50 to -10, 67 to -10, 68 to -10, 51 to -21, 52 to -21, 69 to -21, 70 to -21)

    @Test
    fun `only the buttons and the divider move, sideways, and keep their options and hooks`() {
        withCache { cache ->
            val changed = FollowerDetailsLayoutTool.components(current(cache))
            for ((id, box) in original) {
                val old = assertNotNull(FollowerDetailsLayoutTool.old(id), "original $id ships with the tool")
                assertEquals(box, InterfaceGeometryTool.read(old).toList(), "original $id")
                val after = changed.getValue(id)
                assertEquals(listOf(box[0] + moved.getValue(id)) + box.drop(1), InterfaceGeometryTool.read(after).toList(), "component $id")
                assertEquals(InterfaceHookProbeTool.componentOps(old), InterfaceHookProbeTool.componentOps(after), "ops $id")
                assertEquals(InterfaceHookProbeTool.componentHooks(old), InterfaceHookProbeTool.componentHooks(after), "hooks $id")
            }
        }
    }

    @Test
    fun `everything else is the original tab byte for byte`() {
        withCache { cache ->
            val current = current(cache)
            val after = current + FollowerDetailsLayoutTool.components(current)
            for (id in (0..75) - original.keys - setOf(W.TIME, 44, 47, FollowerDetailsLayoutTool.EMPTY_BAR)) {
                val old = FollowerDetailsLayoutTool.old(id) ?: continue
                assertEquals(old.toList(), after.getValue(id).toList(), "component $id")
            }
            assertEquals(listOf(146, 196, 32, 15), InterfaceGeometryTool.read(after.getValue(W.TIME)).toList())
            assertEquals(InterfaceGeometryTool.read(FollowerDetailsLayoutTool.old(W.TIME)!!).toList(), InterfaceGeometryTool.read(after.getValue(W.TIME)).toList())
        }
    }

    @Test
    fun `two upright bars stand where the design puts them and start empty`() {
        withCache { cache ->
            val changed = FollowerDetailsLayoutTool.components(current(cache))
            fun box(id: Int) = InterfaceGeometryTool.read(changed.getValue(id)).toList()
            assertEquals(listOf(103, 191, 8, 50), box(82))
            assertEquals(listOf(105, 195, 4, W.V5_BAR_HEIGHT), box(83))
            assertEquals(listOf(127, 191, 8, 50), box(84))
            assertEquals(listOf(129, 195, 4, W.V5_BAR_HEIGHT), box(85))
            for (fill in listOf(W.HP_FILL, W.SPECIAL_FILL, W.READY_FILL)) assertEquals(listOf(0, W.V5_BAR_HEIGHT, 4, W.V5_BAR_HEIGHT), box(fill))
            // The orbs stand in the middle of their bar; the gold one has its light round the same place.
            assertEquals(listOf(96, 171, 22, 22), box(W.ORB_HP))
            assertEquals(listOf(120, 171, 22, 22), box(W.ORB_SPECIAL))
            assertEquals(listOf(113, 164, 36, 36), box(W.ORB_READY))
            assertEquals(listOf(125, 243, 13, 12), box(W.TICK))
            // The numbers stand on the line of the original Summoning points (662:41).
            val points = InterfaceGeometryTool.read(FollowerDetailsLayoutTool.old(41)!!).toList()
            assertEquals(listOf(87, points[1], 40, points[3]), box(W.HP))
            assertEquals(listOf(111, points[1], 40, points[3]), box(W.COMBAT_LEVEL))
        }
    }

    @Test
    fun `the parts of v3 are hidden and the marker exists`() {
        withCache { cache ->
            val changed = FollowerDetailsLayoutTool.components(current(cache))
            fun hidden(id: Int) = changed.getValue(id).let { it[InterfaceGeometryTool.geometryOffset(it) + 14].toInt() and 1 == 1 }
            assertEquals((76..W.V5).toList(), (76..W.V5).filter { it in changed })
            for (id in listOf(44, 47, W.SPECIAL_POINTS, 80, 81, 87, 89, W.ORB_READY, W.TICK, W.READY_FILL) + (95..W.V5)) assertTrue(hidden(id), "component $id")
            for (id in listOf(W.ORB_HP, W.ORB_SPECIAL, 82, 83, 84, 85, W.HP, W.HP_FILL, W.COMBAT_LEVEL, W.SPECIAL_FILL)) assertFalse(hidden(id), "component $id")
        }
    }

    @Test
    fun `the pictures of the orbs are as large as their place`() {
        for ((id, size) in mapOf(18430 to (22 to 22), 18431 to (22 to 22), 18432 to (36 to 36), 18433 to (13 to 12))) {
            val image = javax.imageio.ImageIO.read(java.io.File("../data/art/follower-tab/${FollowerDetailsLayoutTool.ART[id]}.png"))
            assertEquals(size, image.width to image.height, "$id")
            assertTrue(CharacterCreatorInterfaceTool.encodeExact(image).isNotEmpty())
        }
    }

    @Test
    fun `a re-run on the migrated cache changes nothing`() {
        withCache { cache ->
            val current = current(cache)
            val changed = FollowerDetailsLayoutTool.components(current)
            val again = FollowerDetailsLayoutTool.components(current + changed)
            for ((id, bytes) in changed) assertEquals(bytes.toList(), (again[id] ?: (current + changed).getValue(id)).toList(), "component $id")
        }
    }

    private fun current(cache: CacheLibrary): Map<Int, ByteArray> =
        cache.index(3).archive(662)!!.fileIds().associateWith { requireNotNull(cache.data(3, 662, it)) }

    private fun withCache(action: (CacheLibrary) -> Unit) {
        val path = System.getenv("RSPS_TEST_CACHE") ?: Paths.get("..", "data", "cache").toString()
        val cache = CacheLibrary(path)
        try {
            action(cache)
        } finally {
            cache.close()
        }
    }
}
