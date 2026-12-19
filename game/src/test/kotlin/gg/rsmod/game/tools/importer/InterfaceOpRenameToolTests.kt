package gg.rsmod.game.tools.importer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

/** NPC-CONTACT-POPPETJES-1812: op 1 of a 667 component renamed, the rest of the bytes kept (cache 429:47, Murphy's name box). */
class InterfaceOpRenameToolTests {
    private val murphyName = "ff0400000097010f0044001a00000000ffff0001ef4d7572706879000001000100ff981f000000020000014d75727068790000000000000003000000002d00800000030000f1b67003000000002d00800000030000ff981f00000000000000000000000000000000000000000000".chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun `op 1 becomes the new name and only the op bytes change`() {
        assertEquals(listOf<String?>("Murphy"), InterfaceHookProbeTool.componentOps(murphyName))
        val next = InterfaceOpRenameTool.rename(murphyName, "Dark mage")
        assertEquals(listOf<String?>("Dark mage"), InterfaceHookProbeTool.componentOps(next))
        val at = String(murphyName, Charsets.ISO_8859_1).indexOf("\u0001Murphy\u0000")
        assertArrayEquals(murphyName.copyOfRange(0, at), next.copyOfRange(0, at))
        val tail = murphyName.copyOfRange(at + 8, murphyName.size)
        assertArrayEquals(tail, next.copyOfRange(next.size - tail.size, next.size))
        assertEquals(murphyName.size + 3, next.size)
        // the name text itself ('Murphy' before the ops) is the server's: unchanged here
        assertEquals("Murphy", String(next, Charsets.ISO_8859_1).substringAfter("\u00ef").substringBefore("\u0000"))
    }

    @Test
    fun `the npc contact preset names the three reused places`() {
        assertEquals(6, InterfaceOpRenameTool.NPC_CONTACT.size)
        assertEquals(setOf("Krystilia", "Dark mage", "Watson"), InterfaceOpRenameTool.NPC_CONTACT.map { it.substringAfter('=') }.toSet())
    }
}
