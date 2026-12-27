package gg.rsmod.game.tools.importer

import gg.rsmod.game.fs.def.ItemDef
import io.netty.buffer.Unpooled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** TOKEN78-2612: the item, its stack pictures and the store icon as the owner approved them. */
class Token78CacheToolTests {
    private val tool = Token78CacheTool

    /** The picture the client's ObjType.getStacked picks. */
    private fun picture(amount: Int): Int = (1 until tool.STACKS.size).lastOrNull { amount > 1 && tool.STACKS[it] <= amount } ?: 0

    @Test
    fun `the item is a stackable 78 Token that cannot be sold on the Grand Exchange`() {
        val def = ItemDef(tool.TOKEN).also { it.decode(Unpooled.wrappedBuffer(tool.item(0))) }
        assertEquals("78 Token", def.name)
        assertTrue(def.stackable)
        assertEquals("no value in coins", 0, def.cost)
        val opcodes = ItemDefCodec.describeOpcodes(tool.item(0)).joinToString(" ")
        assertFalse("no Grand Exchange flag: $opcodes", Regex("(^| )65(=| |$)").containsMatchIn(opcodes))
    }

    @Test
    fun `every website package has its own stack`() {
        assertEquals(6, tool.pictures.size)
        assertEquals(6, tool.STACKS.size)
        assertEquals(tool.STACKS.sorted(), tool.STACKS)
        assertEquals(listOf(0, 1, 1, 2, 3, 4, 5, 5), listOf(1, 2, 250, 550, 900, 1200, 3250, 2_000_000_000).map(::picture))
        // 1, 2, 4, 5, 7 and 9 tokens lie on the website's pictures; a token is 42 faces, the dark line around one that lies on others 16.
        val tokens = listOf(1, 2, 4, 5, 7, 9)
        val lines = listOf(0, 1, 3, 2, 3, 6)
        assertEquals(tokens.zip(lines) { token, line -> token * 42 + line * 16 }, tool.pictures.map { it.model.faceCount })
    }

    @Test
    fun `the models survive the cache format and use only the token's own blues`() {
        for (i in tool.pictures.indices) {
            val back = Rev667ModelDecoder.decode(tool.model(i))
            assertEquals(13, back.version)
            val hues = back.faceColour.map { (it.toInt() and 0xFFFF) ushr 10 }.toSet()
            assertTrue("model $i hues $hues", hues.all { it in 34..41 })
        }
    }

    @Test
    fun `the store's currency icon is the token, sharp edged`() {
        val icon = StoreArtTool.icon(0)
        assertEquals(StoreArtTool.ICON_SIZE, icon.width)
        assertEquals(StoreArtTool.ICON_SIZE, icon.height)
        val pixels = (0 until 256).map { icon.getRGB(it % 16, it / 16) }
        assertTrue("no half see-through pixels", pixels.all { it ushr 24 == 0 || it ushr 24 == 255 })
        assertNotEquals(0, pixels.count { it ushr 24 == 255 })
    }
}
