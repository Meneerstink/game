package gg.rsmod.game.tools.importer

import gg.rsmod.game.fs.def.ItemDef
import io.netty.buffer.Unpooled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** TIERS-2612: the unused 2011 casket becomes a stackable "Vote casket"; its model and Open option stay. */
class VoteCasketToolTests {
    @Test
    fun `the edited casket reads back stackable, renamed and otherwise the same`() {
        val source =
            byteArrayOf(1) + byteArrayOf(9, 0x92.toByte()) + byteArrayOf(2) + "Casket (hard)".toByteArray() + 0 +
                byteArrayOf(35) + "Open".toByteArray() + 0 + byteArrayOf(0)
        val vote = VoteCasketTool.VOTE
        val edited = VoteCasketTool.edit(source, vote)
        val def = ItemDef(vote.item).also { it.decode(Unpooled.wrappedBuffer(edited)) }
        assertEquals("Vote casket", def.name)
        assertTrue(def.stackable)
        assertEquals("Open", def.inventoryMenu[0])
        assertTrue("1=2450" in ItemDefCodec.describeOpcodes(edited).joinToString(" "))
        assertTrue("applying it twice changes nothing", edited.contentEquals(VoteCasketTool.edit(edited, vote)))

        for (casket in listOf(VoteCasketTool.MYSTERY, VoteCasketTool.ROYAL)) {
            val coloured = VoteCasketTool.edit(source, casket)
            val store = ItemDef(casket.item).also { it.decode(Unpooled.wrappedBuffer(coloured)) }
            assertEquals(casket.name, store.name)
            assertTrue(store.stackable)
            assertEquals("Open", store.inventoryMenu[0])
            assertTrue("applying it twice changes nothing", coloured.contentEquals(VoteCasketTool.edit(coloured, casket)))
        }
        assertEquals(3, VoteCasketTool.CASKETS.map { it.item }.toSet().size)
    }
}
