package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import gg.rsmod.game.RspsPaths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

/** STATS-OSRS-IMPORT-1812: the skill is called Hitpoints (OSRS) instead of Constitution in tooltips, enums, lamps and capes. */
class HitpointsNameToolTests {
    private fun s(text: String) = text.toByteArray(Charsets.ISO_8859_1)

    @Test
    fun `rename swaps every occurrence and keeps the terminators`() {
        val renamed = HitpointsNameTool.rename(s("\u0000Constitution XP\u0000A Constitution level\u0000"))
        assertEquals("\u0000Hitpoints XP\u0000A Hitpoints level\u0000", String(renamed, Charsets.ISO_8859_1))
        val none = s("Attack\u0000")
        assertSame(none, HitpointsNameTool.rename(none))
    }

    @Test
    fun `cache skill names say Hitpoints after the tool`() {
        val library = CacheLibrary(RspsPaths.data("cache"))
        try {
            val planned = HitpointsNameTool.plan(library).associateBy { it.label.substringBefore(':') }
            planned.values.forEach { m ->
                assertFalse(String(m.newBytes!!, Charsets.ISO_8859_1).contains("Constitution"), m.label)
            }
            val enum680 = planned["enum 680"]?.newBytes ?: library.data(HitpointsNameTool.INDEX_ENUMS, 680 ushr 8, 680 and 0xFF)!!
            assertEquals("Hitpoints", RemovedContentCacheTool.EnumDef.decode(enum680).entries[3])
            // Titan's Constitution (summoning scroll) is an item name and is not in the list.
            assertFalse(1187 in HitpointsNameTool.ENUMS)
        } finally {
            library.close()
        }
    }
}
