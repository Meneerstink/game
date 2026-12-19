package gg.rsmod.plugins.content.magic

import gg.rsmod.game.model.item.Item
import gg.rsmod.game.tools.importer.LootKeyInterfaceImportTool
import gg.rsmod.game.tools.importer.RunePouchInterfaceImportTool
import gg.rsmod.plugins.api.cfg.Items
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DIVINE-RUNEPOUCH-1812 (owner 18-12: "divine runepouch interface uit de donors halen"): the rune pouch window as OSRS 190 draws it
 * (Joshua-F osrs-dumps rune_pouch_toplayout / rune_pouch_drawinventory_slot): box 184 / 213 wide, the pouch model left and its (l)
 * version right, the whole backpack in the Inventory box with every non-rune faded.
 */
class RunePouchInterfaceTests {
    private val components = RunePouchInterfaceImportTool.components(LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497)).associateBy { it.id }

    @Test
    fun `pouch box widths follow OSRS rune_pouch_toplayout`() {
        assertEquals(184, RunePouchInterfaceImportTool.pouchWidth(3))
        assertEquals(213, RunePouchInterfaceImportTool.pouchWidth(4))
        listOf(3, 4).forEach { assertEquals(RunePouchInterfaceImportTool.pouchWidth(it), RunePouchInterface.pouchWidth(it)) }
        assertEquals(RunePouchInterfaceImportTool.POUCH_GRID_DIVINE, RunePouchInterface.POUCH_GRID_DIVINE)
        assertEquals(RunePouchInterfaceImportTool.FADE_FIRST, RunePouchInterface.FADE_FIRST)
        assertEquals(RunePouchInterfaceImportTool.MODEL_LEFT, RunePouchInterface.MODEL_LEFT)
        assertEquals(RunePouchInterfaceImportTool.MODEL_RIGHT, RunePouchInterface.MODEL_RIGHT)
    }

    @Test
    fun `the pouch grids hold 3 and 4 cells with the OSRS gaps 18 and 13`() {
        assertEquals(3 * 36 + 2 * 18, components.getValue(RunePouchInterface.POUCH_GRID).width)
        assertEquals(4 * 36 + 3 * 13, components.getValue(RunePouchInterface.POUCH_GRID_DIVINE).width)
        assertEquals(RunePouchInterface.POUCH_GRID, RunePouchInterface.pouchGrid(Items.RUNE_POUCH))
        assertEquals(RunePouchInterface.POUCH_GRID_DIVINE, RunePouchInterface.pouchGrid(Items.DIVINE_RUNE_POUCH_L))
        assertTrue(components.getValue(RunePouchInterfaceImportTool.POUCH_BOX_DIVINE).hidden, "the divine box only on a divine pouch")
    }

    @Test
    fun `the pouch models sit beside the box, never over it`() {
        listOf(3, 4).forEach { slots ->
            val boxX = RunePouchInterfaceImportTool.pouchX(slots)
            val (left, right) = RunePouchInterface.modelX(slots)
            val size = RunePouchInterfaceImportTool.modelSize(slots)
            assertTrue(size in 50..54, "model $size")
            assertTrue(left + 54 <= boxX, "left model ends before the $slots-slot box ($left + 54 vs $boxX)")
            assertTrue(right >= boxX + RunePouchInterfaceImportTool.pouchWidth(slots), "right model starts after the box")
            assertTrue(right + 54 <= 352 - 6, "right model inside the window")
        }
        assertEquals(Items.RUNE_POUCH to Items.RUNE_POUCH_L, RunePouchInterface.models(Items.RUNE_POUCH_L))
        assertEquals(Items.DIVINE_RUNE_POUCH to Items.DIVINE_RUNE_POUCH_L, RunePouchInterface.models(Items.DIVINE_RUNE_POUCH))
        assertTrue(RunePouchInterface.modelZoom(Items.DIVINE_RUNE_POUCH) > RunePouchInterface.modelZoom(Items.RUNE_POUCH))
    }

    @Test
    fun `the fade cells cover the 7 x 4 inventory cells inside the Inventory box`() {
        val grid = components.getValue(RunePouchInterfaceImportTool.INVENTORY_GRID)
        val box = components.getValue(RunePouchInterfaceImportTool.INVENTORY_BOX)
        (0 until 28).forEach { slot ->
            val fade = components.getValue(RunePouchInterfaceImportTool.FADE_FIRST + slot)
            assertTrue(fade.hidden)
            assertEquals(RunePouchInterfaceImportTool.FADE_TRANSPARENCY, fade.transparency)
            assertTrue(fade.ops.isEmpty(), "a fade cell must not take the item's menu")
            assertTrue(fade.x >= grid.x && fade.x + 36 <= grid.x + grid.width + 1, "slot $slot x ${fade.x}")
            assertTrue(fade.y >= grid.y && fade.y + 32 <= box.y + box.height, "slot $slot y ${fade.y}")
        }
        // Script 153: gapX (316 - 252) / 6 = 10, gapY (140 - 128) / 3 = 4.
        assertEquals(grid.x + 6 * 46, components.getValue(RunePouchInterfaceImportTool.FADE_FIRST + 6).x)
        assertEquals(grid.y + 3 * 36, components.getValue(RunePouchInterfaceImportTool.FADE_FIRST + 27).y)
    }

    @Test
    fun `only items that are no rune are faded`() {
        assertFalse(RunePouchInterface.faded(null))
        assertFalse(RunePouchInterface.faded(Item(Items.FIRE_RUNE, 100)))
        assertTrue(RunePouchInterface.faded(Item(Items.RUNE_POUCH)))
        assertTrue(RunePouchInterface.faded(Item(Items.COINS_995, 5)))
    }
}
