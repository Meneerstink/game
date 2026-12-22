package gg.rsmod.game.tools.importer

import gg.rsmod.game.fs.def.NpcDef
import io.netty.buffer.Unpooled
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

/** NPC-OPTIES-TELLING/03: the clear plan of [NpcOptionsTool] (owner 07-12: options that do nothing are hidden). */
class NpcOptionsClearPlanTests {
    @Test
    fun `a plan groups the slots per npc and skips comments`() {
        val plan = NpcOptionsTool.parseClearPlan(listOf("# dead options", "", "5424\t3\tTuxedo-time", "5424\t4\tHide-n-Seek", "621\t1\tTackle"))
        assertEquals(mapOf(5424 to mapOf(2 to "Tuxedo-time", 3 to "Hide-n-Seek"), 621 to mapOf(0 to "Tackle")), plan)
    }

    @Test
    fun `a double, out of range or incomplete line is refused`() {
        assertFailsWith<IllegalArgumentException> { NpcOptionsTool.parseClearPlan(listOf("1\t3\tA", "1\t3\tA")) }
        assertFailsWith<IllegalArgumentException> { NpcOptionsTool.parseClearPlan(listOf("1\t6\tA")) }
        assertFailsWith<IllegalArgumentException> { NpcOptionsTool.parseClearPlan(listOf("1\t3")) }
    }

    @Test
    fun `clearing a slot keeps the name and the other options`() {
        val bytes = byteArrayOf(2) + "Larry".toByteArray() + byteArrayOf(0, 30) + "Talk-to".toByteArray() + byteArrayOf(0, 33) + "Hide-n-Seek".toByteArray() + byteArrayOf(0, 0)
        val def = NpcDef(1).also { it.decode(Unpooled.wrappedBuffer(NpcOptionsTool.withOptions(bytes, arrayOf("Talk-to", null, null, null, null)))) }
        assertEquals("Larry", def.name)
        assertEquals("Talk-to", def.options[0])
        assertNull(def.options[3]?.ifEmpty { null })
    }

    @Test
    fun `a members option is cleared too and an unchanged one stays a members option`() {
        val bytes = byteArrayOf(30) + "Talk-to".toByteArray() + byteArrayOf(0, 152.toByte()) + "Information".toByteArray() + byteArrayOf(0, 153.toByte()) + "Trade".toByteArray() + byteArrayOf(0, 0)
        val patched = NpcOptionsTool.withOptions(bytes, arrayOf("Talk-to", null, null, "Trade", null))
        val def = NpcDef(1).also { it.decode(Unpooled.wrappedBuffer(patched)) }
        assertEquals(listOf("Talk-to", null, null, "Trade", null), def.options.toList().map { it?.ifEmpty { null } })
        assertEquals(1, patched.count { it == 153.toByte() })
        assertEquals(0, patched.count { it == 33.toByte() })
    }
}
