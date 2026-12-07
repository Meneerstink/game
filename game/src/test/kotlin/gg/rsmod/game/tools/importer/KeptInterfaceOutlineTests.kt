package gg.rsmod.game.tools.importer

import gg.rsmod.game.tools.importer.DeathsOfficeInterfaceImportTool.Kept
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * N559/07 (owner 2026-11-02 "items kept on death items visueel low quality vergeleken met items in inventory"): the item
 * slots of Items Kept on Death had outline 0, so the icons lacked their black edge. OSRS deathkeep_left_keepitem /
 * graveitem / pkeritem draw every icon with cc_setoutline(1) and cc_setgraphicshadow(0x333333), 36x32.
 */
class KeptInterfaceOutlineTests {
    private val comps = DeathsOfficeInterfaceImportTool.kept(LootKeyInterfaceImportTool.Fonts(1, 2, 3, 4)).associateBy { it.id }

    @Test
    fun `every kept-on-death item slot has the OSRS black outline and shadow`() {
        for (slot in 0 until Kept.SLOTS) {
            val c = comps.getValue(Kept.SLOT_FIRST + slot)
            assertEquals(1, c.outline, "slot $slot outline")
            assertEquals(0x333333, c.shadow, "slot $slot shadow")
            assertEquals(36, c.width)
            assertEquals(32, c.height)
        }
    }

    /** N559/31: deathkeep_left_keepitem/graveitem give a downgraded item cc_setoutline(2) - the white edge. */
    @Test
    fun `downgraded item slots have the OSRS white outline`() {
        for (slot in 0 until Kept.DOWN_SLOTS) {
            val c = comps.getValue(Kept.DOWN_SLOT_FIRST + slot)
            assertEquals(2, c.outline, "down slot $slot outline")
            assertEquals(0x333333, c.shadow, "down slot $slot shadow")
            assertEquals(Kept.ITEMS, c.parent)
            assertEquals(listOf("Check"), c.ops.filter { it.isNotEmpty() })
        }
        assertEquals(Kept.COUNT, comps.size)
    }
}
