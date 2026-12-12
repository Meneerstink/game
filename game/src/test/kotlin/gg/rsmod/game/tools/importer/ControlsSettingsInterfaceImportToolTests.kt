package gg.rsmod.game.tools.importer

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

/**
 * SETTINGS-OSRS-ALLSETTINGS/12 (eigenaar 11-12 'we missen de grafische check', foto: lege derde tab): OSRS sprite 2932 (the monitor
 * icon) has an alpha block of only zeros, which the 667 client draws as fully transparent. [ControlsSettingsInterfaceImportTool.dropEmptyAlpha]
 * must turn such a frame into a plain palette frame and leave sprites with real alpha (or none) byte for byte alone.
 */
class ControlsSettingsInterfaceImportToolTests {
    /** One frame w x h, palette of 2 colours, flags as given, optional alpha block. */
    private fun sprite(w: Int, h: Int, flags: Int, pixels: ByteArray, alpha: ByteArray?): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(flags)
        out.write(pixels)
        if (alpha != null) out.write(alpha)
        out.write(byteArrayOf(0x11, 0x22, 0x33, 0x44, 0x55, 0x66)) // palette colours 1 and 2
        fun u16(v: Int) = out.write(byteArrayOf((v shr 8).toByte(), v.toByte()))
        u16(w)
        u16(h)
        out.write(2) // palette size - 1
        u16(0)
        u16(0)
        u16(w)
        u16(h)
        u16(1) // frame count
        return out.toByteArray()
    }

    private val pixels = byteArrayOf(0, 1, 2, 1, 0, 2)

    @Test
    fun `an all-zero alpha block is dropped with its flag`() {
        val withAlpha = sprite(3, 2, 2, pixels, ByteArray(6))
        assertArrayEquals(sprite(3, 2, 0, pixels, null), ControlsSettingsInterfaceImportTool.dropEmptyAlpha(withAlpha))
    }

    @Test
    fun `column order flag survives when the empty alpha goes`() {
        val withAlpha = sprite(3, 2, 3, pixels, ByteArray(6))
        assertEquals(1, ControlsSettingsInterfaceImportTool.dropEmptyAlpha(withAlpha)[0].toInt())
    }

    @Test
    fun `real alpha and sprites without alpha are untouched`() {
        val realAlpha = sprite(3, 2, 2, pixels, byteArrayOf(0, 255.toByte(), 128.toByte(), 255.toByte(), 0, 10))
        assertArrayEquals(realAlpha, ControlsSettingsInterfaceImportTool.dropEmptyAlpha(realAlpha))
        val plain = sprite(3, 2, 0, pixels, null)
        assertArrayEquals(plain, ControlsSettingsInterfaceImportTool.dropEmptyAlpha(plain))
    }

    @Test
    fun `the panel builds every component id once with the steelbox after the display list`() {
        val fonts = LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497)
        val comps = ControlsSettingsInterfaceImportTool.build(fonts)
        assertEquals(ControlsSettingsInterfaceImportTool.COUNT, comps.size)
        assertEquals(ControlsSettingsInterfaceImportTool.STEEL_FIRST + 6, comps.size)
    }

    @Test
    fun `both attack lists fit above All Settings including Hidden`() {
        val tool = ControlsSettingsInterfaceImportTool
        val comps = tool.build(LootKeyInterfaceImportTool.Fonts(494, 495, 496, 497)).associateBy { it.id }
        val allSettings = comps.getValue(tool.ALL_SETTINGS)
        listOf(tool.PLAYER_ROW to tool.PLAYER_LIST, tool.NPC_ROW to tool.NPC_LIST).forEach { (row, list) ->
            val selector = comps.getValue(row + tool.ROW_BOX)
            val dropdown = comps.getValue(list)
            val hidden = comps.getValue(tool.option(list, tool.OPTIONS.lastIndex))
            assertTrue(dropdown.y >= 0)
            assertTrue(dropdown.y + dropdown.height <= allSettings.y)
            assertTrue(dropdown.y >= selector.y + selector.height || dropdown.y + dropdown.height <= selector.y)
            assertTrue(hidden.y + hidden.height <= dropdown.height)
        }
    }
}
