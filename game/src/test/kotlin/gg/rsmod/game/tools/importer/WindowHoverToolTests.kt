package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Comp
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** [WindowHoverTool]: the mouse-overs the owner missed on 24-12 (SPELER-20261224-40 / -41 / -43 / -47 / -48). */
class WindowHoverToolTests {
    private fun cross(sprite: Int, vararg ops: String) =
        DeathsOfficeInterfaceImportTool.encode(Comp(4, 5, 472, 4, 21, 21, 1, ops = ops.toList(), graphic = sprite))

    private fun int2(b: ByteArray, at: Int) = ((b[at].toInt() and 0xFF) shl 8) or (b[at + 1].toInt() and 0xFF)

    /** The last two hooks written (over, leave) of a component without load hook. */
    private fun hooks(b: ByteArray): List<List<Int>> {
        var p = b.size - 22
        fun size(args: Int) = 1 + args * 5
        for (over in 1..20) for (leave in 1..20) {
            val at = p - size(over) - size(leave)
            if (at > 0 && b[at].toInt() == over && b[at + size(over)].toInt() == leave) {
                fun read(from: Int, n: Int) = List(n) { k -> (0 until 4).fold(0) { v, i -> (v shl 8) or (b[from + 1 + k * 5 + 1 + i].toInt() and 0xFF) } }
                return listOf(read(at, over), read(at + size(over), leave))
            }
        }
        error("no hooks")
    }

    @Test
    fun `a cross with a known picture and no hooks gets the pressed picture under the mouse`() {
        val before = cross(8209, "Close")
        assertTrue(WindowHoverTool.isBareCross(before))
        val after = WindowHoverTool.cross(before)
        assertEquals(listOf(listOf(44, -2147483645, 8210), listOf(44, -2147483645, 8209)), hooks(after))
        assertContentEquals(before.copyOf(before.size - 24), after.copyOf(before.size - 24), "position, picture and option stay")
        assertFalse(WindowHoverTool.isBareCross(after), "a second run finds nothing to do")
    }

    @Test
    fun `other pictures and other options are left alone`() {
        assertFalse(WindowHoverTool.isBareCross(cross(8209, "Select")))
        assertFalse(WindowHoverTool.isBareCross(cross(8209)))
        assertFalse(WindowHoverTool.isBareCross(cross(7960, "Close")))
    }

    @Test
    fun `the cross without a margin becomes the one with a margin on the same pixels`() {
        val after = WindowHoverTool.cross(cross(WindowHoverTool.BARE_CROSS, "Close"))
        assertEquals(8209, WindowHoverTool.sprite(after))
        assertEquals(listOf(471, 3, 26, 23), listOf(4, 6, 8, 10).map { int2(after, it) })
        assertEquals(listOf(44, -2147483645, 8210), hooks(after)[0])
    }

    @Test
    fun `the buttons use the OSRS hover of their window and texts go back to their own colour`() {
        val text = DeathsOfficeInterfaceImportTool.encode(Comp(6, 4, 0, 0, 0, 0, 2, text = "Click here to logout", colour = 0xf7f0df))
        val buttons = WindowHoverTool.buttons { _, _ -> text }
        assertEquals(0xf7f0df, WindowHoverTool.textColour(text))
        assertEquals(listOf(45, -2147483645, 0xff0000) to listOf(45, -2147483645, 0xf7f0df), buttons[1287 to 6])
        assertEquals(listOf(32, 44, 57, 69, 82, 94, 107, 119), buttons.keys.filter { it.first == 1164 }.map { it.second })
        val (over, leave) = buttons.getValue(1283 to 12)
        assertEquals((60..68).map { (1283 shl 16) or it }, over.subList(1, 10))
        assertEquals(listOf(8246) + (8227..8234), over.drop(10), "tradebacking_light + v2_stone_button_out")
        assertEquals((8211..8218).toList(), leave.drop(11))
        assertEquals(setOf(9, 12, 15, 18, 87, 98, 109), buttons.keys.filter { it.first == 1283 }.map { it.second }.toSet())
        assertEquals(3, buttons.keys.count { it.first == 1259 })
    }
}
