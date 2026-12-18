package gg.rsmod.game.tools.importer

import com.displee.cache.CacheLibrary
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class SpellbookTabIconCacheToolTests {
    @Test
    fun `tab icons are the OSRS sprites byte for byte, no recolour or crop`() {
        val tool = SpellbookTabIconCacheTool
        assertEquals(mapOf(17940 to 780, 17941 to 1583, 17942 to 1584), tool.SPELLBOOK_SPRITES)
        assertEquals(mapOf(18200 to 3611, 18201 to 835, 18202 to 836), tool.JOURNAL_SPRITES)
    }

    @Test
    fun `every icon box is exactly its sprite size and centred like the Deadman tab icon`() {
        val icons = SpellbookTabIconCacheTool.ICONS.associate { (icon, modes) -> (icon.iface to icon.comp) to (icon to modes) }
        val (fixed, fixedModes) = icons.getValue(548 to 145)
        assertEquals(listOf(214, 0, 33, 36, 17940), listOf(fixed.x, fixed.y, fixed.w, fixed.h, fixed.sprite()))
        assertEquals(0 to 0, fixedModes)
        val (resizable, resizableModes) = icons.getValue(746 to 30)
        assertEquals(listOf(239, 1, 33, 36, 17940), listOf(resizable.x, resizable.y, resizable.w, resizable.h, resizable.sprite()))
        assertEquals(2 to 2, resizableModes)
        // Deadman / Quests / Diaries tab inside 1171: 18x18 centred in the 46/46/45 wide tabs, on the old 26x24 area (y 2..26)
        assertEquals(listOf(14, 5, 18, 18, 18200), icons.getValue(1171 to 5).first.let { listOf(it.x, it.y, it.w, it.h, it.sprite()) })
        assertEquals(listOf(14, 5, 18, 18, 18201), icons.getValue(1171 to 13).first.let { listOf(it.x, it.y, it.w, it.h, it.sprite()) })
        assertEquals(listOf(13, 5, 18, 18, 18202), icons.getValue(1171 to 17).first.let { listOf(it.x, it.y, it.w, it.h, it.sprite()) })
        assertEquals(null, icons[1171 to 9], "Drops & Collection Log has no OSRS original and stays")
    }

    @Test
    fun `patching a component only changes its box and graphic`() {
        val library = CacheLibrary("../data/cache")
        try {
            SpellbookTabIconCacheTool.ICONS.forEach { (icon, modes) ->
                val now = assertNotNull(library.data(3, icon.iface, icon.comp))
                val next = BottomTabRowTool.patchIcon(now, icon, modes)
                assertEquals(now.size, next.size)
                val changed = now.indices.filter { now[it] != next[it] }
                assertEquals(emptyList<Int>(), changed.filter { it !in 4..11 && it !in 19..22 }, "${icon.iface}:${icon.comp}")
                assertContentEquals(next, BottomTabRowTool.patchIcon(next, icon, modes))
            }
        } finally {
            library.close()
        }
    }

    @Test
    fun `updates just the two graphic assignments and keeps the original script offsets`() {
        val library = CacheLibrary("../data/cache")
        val original = try {
            assertNotNull(library.data(12, 1766, 0))
        } finally {
            library.close()
        }
        val patched = SpellbookTabIconCacheTool.patch(original)
        val before = ProductionTabClientScriptPatchTool.decode(original)
        val after = ProductionTabClientScriptPatchTool.decode(patched)
        assertEquals(original.size, patched.size)
        assertEquals(before.size, after.size)
        val replaced = after.indices.filter { after[it].opcode == 40 && after[it].intOperand == SpellbookTabIconCacheTool.ICON_PROCEDURE }
        assertEquals(listOf(427, 430), replaced)
        assertEquals(listOf((548 shl 16) or 145, (746 shl 16) or 30), replaced.map { after[it + 1].intOperand })
        assertEquals(before.filterIndexed { i, _ -> i !in replaced }, after.filterIndexed { i, _ -> i !in replaced })
        assertContentEquals(patched, SpellbookTabIconCacheTool.patch(patched))
    }

    @Test
    fun `procedure selects the three sprite IDs with a standard fallback`() {
        val tool = SpellbookTabIconCacheTool
        val script = ClientScriptEditor.decode(tool.iconProcedure())
        val code = script.code
        assertEquals(0, script.intArgs)
        assertEquals(listOf(357, 357), code.filter { it.opcode == 25 }.map { it.int })
        assertEquals(listOf(1, 2), listOf(1, 4).map { code[it].int })
        assertEquals(tool.ANCIENT_SPRITE, code[2].target?.int)
        assertEquals(tool.LUNAR_SPRITE, code[5].target?.int)
        assertEquals(tool.STANDARD_SPRITE, code[6].int)
        assertEquals(listOf(7, 9, 11), code.indices.filter { code[it].opcode == ClientScriptEditor.RETURN })
    }
}
