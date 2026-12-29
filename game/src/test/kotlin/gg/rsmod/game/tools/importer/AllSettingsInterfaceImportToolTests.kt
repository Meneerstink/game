package gg.rsmod.game.tools.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SETTINGS-OSRS-ALLSETTINGS (owner 11-12 "a en b ... bouw je ze exact na"): the OSRS All Settings window (interface 1288). The build
 * must give every component id once, every parent must exist, every row the server clicks must carry an op, and the category ranges
 * the layout script walks must hold exactly that category's rows. Fonts: fixed 6 px glyphs (the real tool reads the 667 metrics).
 */
class AllSettingsInterfaceImportToolTests {
    private val metrics = AllSettingsInterfaceImportTool.Metrics(ByteArray(256) { 6 })
    private val fonts = AllSettingsInterfaceImportTool.Fonts(494, 495, metrics, metrics)
    private val comps = AllSettingsInterfaceImportTool.build(fonts)
    private val byId = comps.associateBy { it.id }
    private val d = AllSettingsData

    @Test
    fun `ids are 0 until COUNT and every parent exists`() {
        assertEquals((0 until d.COUNT).toList(), comps.map { it.id })
        comps.filter { it.parent != -1 }.forEach { assertTrue("parent of ${it.id}", it.parent in byId) }
    }

    @Test
    fun `every working row has a clickable component with an op`() {
        d.SLOTS.filter { !d.locked(it.row) }.forEach { slot ->
            val click =
                when (slot.row.type) {
                    d.TOGGLE -> slot.holder
                    d.DROPDOWN -> slot.holder + d.DROPDOWN_CLICK
                    d.BUTTON -> slot.first
                    d.KEYBIND -> slot.first + d.KB_CLICK
                    d.INPUT -> slot.holder + d.INPUT_CLICK
                    else -> return@forEach
                }
            assertTrue("${slot.row.name} op", byId.getValue(click).ops.isNotEmpty())
        }
    }

    @Test
    fun `the working rows exist in the data`() {
        d.WORKING.forEach { osrs -> assertTrue("osrs $osrs", d.ROWS.any { it.osrs == osrs }) }
    }

    @Test
    fun `category ranges hold the row holders of that category`() {
        d.CATEGORIES.indices.forEach { c ->
            val range = d.categoryRange(c)
            d.SLOTS.forEach { slot ->
                assertEquals("${slot.row.name} in ${d.CATEGORIES[c]}", slot.row.category == c, slot.holder in range)
                if (slot.row.category == c) assertEquals(d.categoryLayer(c), byId.getValue(slot.holder).parent)
            }
        }
    }

    @Test
    fun `tabs and the first category start shown`() {
        assertTrue(!byId.getValue(d.categoryLayer(0)).hidden)
        (1 until d.CATEGORIES.size).forEach { assertTrue(byId.getValue(d.categoryLayer(it)).hidden) }
        assertTrue(byId.getValue(d.tab(0) + d.TAB_CLICK).hidden)
        assertTrue(!byId.getValue(d.tab(1) + d.TAB_CLICK).hidden)
    }

    @Test
    fun `scripts encode`() {
        val scripts = AllSettingsInterfaceImportTool.scripts(fonts)
        assertEquals((5456..5466).toList() + ControlsSettingsInterfaceImportTool.LAYOUT_SCRIPT, scripts.keys.toList())
        scripts.values.forEach { assertTrue(it.size > 10) }
    }

    @Test
    fun `compact rows retain their descriptions as hover text and keep their component ids`() {
        val compact = AllSettingsInterfaceImportTool.build(fonts, compact = true)
        assertEquals(comps.map { it.id }, compact.map { it.id })
        assertTrue(compact[d.INFO_POPUP].hidden)
        val describedTypes = setOf(d.TOGGLE, d.DROPDOWN, d.INPUT, d.COLOUR, d.SLIDER)
        d.SLOTS.filter { it.row.type in describedTypes && it.row.description.isNotEmpty() }.forEach { slot ->
            val row = slot.holder
            val desc = row + if (slot.row.type == d.TOGGLE) d.TOGGLE_DESC else d.ROW_DESC
            assertTrue(slot.row.name, compact[row].height < comps[row].height)
            assertEquals(slot.row.description, compact[desc].text)
            assertTrue(compact[desc].hidden)
            assertEquals(d.ROW_INFO_SCRIPT, compact[row].onMouseRepeat.first())
        }
    }

    @Test
    fun `the fourteen keybind entries sit three per row under the Keybinds header`() {
        val keybinds = d.SLOTS.filter { it.row.type == d.KEYBIND }
        assertEquals((16..29).toList(), keybinds.map { it.row.osrs })
        keybinds.forEachIndexed { i, slot ->
            assertEquals("column of ${slot.row.name}", i % 3, slot.column)
            assertEquals(5 + (i % 3) * 132, byId.getValue(slot.first).x)
        }
        val restore = d.SLOTS.single { it.row.osrs == 58 }
        assertEquals("restore keybinds joins the last keybind row", keybinds.last().holder, restore.holder)
        assertTrue(d.ROWS.none { it.osrs == 412 })
    }

    @Test
    fun `the dropdown list holds fourteen options of 20 px in alternating stripes`() {
        (0 until d.DROPDOWN_OPTIONS).forEach { i ->
            val o = byId.getValue(d.dropdownOption(i))
            assertEquals(d.DROPDOWN_LIST, o.parent)
            assertEquals(20 * i, o.y)
            assertEquals(if (i % 2 == 0) 220 else 200, o.transparency)
            assertEquals(listOf("Select"), byId.getValue(d.dropdownOption(i) + 2).ops)
        }
    }

    @Test
    fun `the dropdown scrollbar is placed at the panel's right edge before it is shown`() {
        val code = ClientScriptEditor.decode(AllSettingsInterfaceImportTool.dropdownScript()).code.map { it.opcode to it.int }
        // SETTINGS-KEYBIND-DROPDOWN-1812: x = width (local 11) - 18, y 2, absolute modes, on the scrollbar (arg 7); then unhidden.
        val place = listOf(33 to 11, 0 to AllSettingsInterfaceImportTool.SCROLLBAR_RIGHT, 4001 to 0, 0 to 2, 0 to 0, 0 to 0, 33 to 7, 2000 to 0)
        val at = (0..code.size - place.size).firstOrNull { code.subList(it, it + place.size) == place }
        assertTrue("IF_SETPOSITION of the scrollbar", at != null)
        assertEquals(listOf(0 to 0, 33 to 7, 2003 to 0), code.subList(at!! + place.size, at + place.size + 3))
        assertEquals(18, AllSettingsInterfaceImportTool.SCROLLBAR_RIGHT)
    }

    @Test
    fun `ALLSETTINGS-BUGS-2212 - the colour picker is a hidden modal layer with 39 squares and four fields`() {
        assertTrue(byId.getValue(d.PICKER).hidden)
        assertTrue(byId.getValue(d.PICKER).noClickThrough)
        assertEquals(39, d.PICKER_SQUARES)
        val body = byId.getValue(d.PICKER_BODY)
        (0 until d.PICKER_SQUARES).forEach { i ->
            val square = byId.getValue(d.pickerSquare(i))
            assertEquals(listOf("Select"), square.ops)
            assertTrue(square.x >= 0 && square.x + 26 <= body.width && square.y + 26 <= body.height)
        }
        (0 until d.PICKER_FIELDS).forEach { assertTrue(byId.getValue(d.pickerField(it) + d.PICKER_FIELD_CLICK).ops.isNotEmpty()) }
        assertEquals("Colour picker", byId.getValue(d.PICKER_TITLE).text)
        assertEquals(listOf("Close"), byId.getValue(d.PICKER_CLOSE).ops)
        assertEquals(listOf("Save"), byId.getValue(d.PICKER_SAVE).ops)
    }

    @Test
    fun `CHATKLEUREN-2912 - three parts of chat colours, the same order in the first two`() {
        fun part(name: String) = d.ROWS.drop(d.ROWS.indexOfFirst { it.type == d.HEADER && it.name == name } + 1).takeWhile { it.type != d.HEADER }
        val opaque = part("Chat Colour - Opaque")
        val transparent = part("Chat Colour - Transparent")
        assertEquals(listOf("Public chat", "Private chat", "Friend chat", "Broadcast", "Incoming trade request", "Incoming challenge request"), opaque.filter { it.type == d.COLOUR }.map { it.name })
        assertEquals(opaque.filter { it.type == d.COLOUR }.map { it.name }, transparent.filter { it.type == d.COLOUR }.map { it.name })
        assertEquals(listOf(d.PET_OWN, d.PET_ENEMY, d.PET_READY, d.PET_RESET), part("Chat Colour - Combat pets").map { it.osrs })
    }

    @Test
    fun `ALLSETTINGS-BUGS-2212 - full screen stands where OSRS has the modern layout, Quest List has its 16 rows`() {
        assertEquals(listOf("Fixed - Classic layout", "Resizable - Classic layout", "Fullscreen"), d.row(12).options)
        val from = d.ROWS.indexOfFirst { it.type == d.HEADER && it.name == "Quest List" }
        assertEquals(
            listOf(214, 215, 216, 217, 218, 219, 220, 221, 222, 239, 223, 224, 225, 226, 227, 228),
            d.ROWS.drop(from + 1).takeWhile { it.type != d.HEADER }.map { it.osrs },
        )
    }
}
