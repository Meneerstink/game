package gg.rsmod.game.tools.importer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Owner 24-12 ('de 667 task tab helemaal weg en op die plek de combat styles'). */
class TaskTabRemovedToolTests {
    private val t = TaskTabRemovedTool

    @Test
    fun `combat styles and the task tab swap places and only the task tab is hidden`() {
        // per frame: button, selected-background and icon of both tabs
        assertEquals(setOf(548 to 129, 548 to 130, 548 to 120, 548 to 121, 548 to 138, 548 to 139, 548 to 147, 548 to 148, 548 to 149, 548 to 150,
            746 to 39, 746 to 40, 746 to 55, 746 to 56, 746 to 24, 746 to 131, 746 to 132, 746 to 133, 746 to 134, 746 to 135),
            t.MOVES.map { it.iface to it.comp }.toSet())
        assertEquals(setOf(548 to 130, 548 to 139, 746 to 40, 746 to 131), t.MOVES.filter { it.hidden }.map { it.iface to it.comp }.toSet())
        // each pair swaps exactly: buttons and backgrounds x for x, the icons 30 px (one tab) to the other side
        fun move(i: Int, c: Int) = t.MOVES.single { it.iface == i && it.comp == c }
        listOf(548 to (129 to 130), 548 to (120 to 121), 548 to (147 to 149), 548 to (148 to 150),
            746 to (39 to 40), 746 to (55 to 56), 746 to (132 to 134), 746 to (133 to 135)).forEach { (i, pair) ->
            assertEquals(move(i, pair.first).oldX, move(i, pair.second).newX)
            assertEquals(move(i, pair.first).newX, move(i, pair.second).oldX)
        }
        assertEquals(30, move(548, 138).newX - move(548, 138).oldX)
        assertEquals(-30, move(746, 24).newX - move(746, 24).oldX)
    }

    @Test
    fun `a component gets its new x and hidden flag once`() {
        fun comp(x: Int, xmode: Int, flags: Int) =
            byteArrayOf(-1, 5, 0, 0, (x shr 8).toByte(), x.toByte(), 0, 0, 0, 30, 0, 37, 0, 0, xmode.toByte(), xmode.toByte(), 0, 22, flags.toByte(), 0, 0, 7, 44)
        val button = t.MOVES.single { it.iface == 746 && it.comp == 40 }
        val out = t.patchComponent(comp(420, 2, 2), button)
        assertArrayEquals(comp(450, 2, 3), out)
        assertSame(out, t.patchComponent(out, button))
        val combat = t.MOVES.single { it.iface == 548 && it.comp == 129 }
        assertArrayEquals(comp(36, 0, 0), t.patchComponent(comp(6, 0, 0), combat))
    }

    @Test
    fun `the resize script swaps the same components in both layouts`() {
        val swaps = t.SCRIPT_COMPONENT_OPERANDS.map { t.SCRIPT_CHANGES.getValue(it) }
        assertEquals(20, swaps.size)
        // every component operand turns into its partner, and each partner appears twice (two layouts)
        val pairs = listOf(39 to 40, 55 to 56, 24 to 131, 132 to 134, 133 to 135).flatMap { (a, b) -> listOf((746 shl 16 or a) to (746 shl 16 or b), (746 shl 16 or b) to (746 shl 16 or a)) }
        assertEquals(pairs.toSet(), swaps.toSet())
        pairs.forEach { p -> assertEquals(2, swaps.count { it == p }) }
        // the icons keep their own height: the y three instructions before the component swaps back
        assertEquals(mapOf(270 to (44 to 43), 276 to (43 to 44), 529 to (7 to 6), 535 to (6 to 7)), t.SCRIPT_CHANGES.filterKeys { it !in t.SCRIPT_COMPONENT_OPERANDS })
    }
}
