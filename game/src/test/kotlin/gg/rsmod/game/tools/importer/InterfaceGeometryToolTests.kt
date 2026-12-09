package gg.rsmod.game.tools.importer

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

class InterfaceGeometryToolTests {
    // version, type, clientcode, x=5, y=-3, w=488, h=324, modes, rest
    private val plain = byteArrayOf(1, 3, 0, 0, 0, 5, -1, -3, 0x01, 0xE8.toByte(), 0x01, 0x44, 0, 0, 0, 0, 9, 9)

    @Test
    fun `reads and patches only the box of a component without a name`() {
        assertContentEquals(intArrayOf(5, -3, 488, 324), InterfaceGeometryTool.read(plain))
        val out = InterfaceGeometryTool.patch(plain, InterfaceGeometryTool.Box(null, null, 500, null))
        assertContentEquals(intArrayOf(5, -3, 500, 324), InterfaceGeometryTool.read(out))
        assertEquals(plain.size, out.size)
        // everything outside the width field is unchanged
        plain.indices.filter { it !in 8..9 }.forEach { assertEquals(plain[it], out[it], "byte $it") }
    }

    @Test
    fun `skips the name of a named component`() {
        val named = byteArrayOf(1, (3 or 0x80).toByte(), 'a'.code.toByte(), 'b'.code.toByte(), 0) + plain.copyOfRange(2, plain.size)
        assertContentEquals(intArrayOf(5, -3, 488, 324), InterfaceGeometryTool.read(named))
        val out = InterfaceGeometryTool.patch(named, InterfaceGeometryTool.Box(-7, 10, null, 330))
        assertContentEquals(intArrayOf(-7, 10, 488, 330), InterfaceGeometryTool.read(out))
    }

    @Test
    fun `parses keep markers`() {
        assertEquals(2 to InterfaceGeometryTool.Box(null, null, 500, null), InterfaceGeometryTool.parse("2=-,-,500,-"))
    }
}
