package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.tools.importer.PohNexusLeftClickTool
import gg.rsmod.plugins.testutil.BacklogBundleWorld
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * RUNELITE-GELIJK-1212/19-20: the Portal Nexus left-click teleport as OSRS (dump.loc poh_nexus_portal_3 op1 Teleport / op2
 * Teleport Menu / op3 Configuration; telenexus_left_click "None set" -> "Set to: <name>", tick toggles off; unset left-click
 * opens the menu).
 */
class PohNexusLeftClickTests {
    @Test
    fun `unset left-click opens the Teleport Menu like OSRS`() {
        val p = BacklogBundleWorld.player()
        assertNull(PohNexusLeftClick.current(p))
        PohNexusLeftClick.teleport(p)
        assertTrue(p.interfaces.isVisible(PohTeleportUi.NEXUS), "no left-click set: Teleport opens the menu")
        assertFalse(PohNexusLeftClick.isChoosing(p), "the plain menu teleports, it does not choose")
    }

    @Test
    fun `Configuration chooses, the same row again clears, and the menu leaves choosing mode`() {
        val p = BacklogBundleWorld.player()
        val leaf = PohTeleportUi.NEXUS_ROWS[3]
        PohNexusLeftClick.configure(p)
        assertTrue(p.interfaces.isVisible(PohTeleportUi.NEXUS))
        assertTrue(PohNexusLeftClick.isChoosing(p))
        PohNexusLeftClick.choose(p, leaf)
        assertEquals(leaf, PohNexusLeftClick.current(p))
        assertTrue(PohNexusLeftClick.isChoosing(p))
        assertTrue(p.interfaces.isVisible(PohTeleportUi.NEXUS), "the screen stays open and shows the choice, as OSRS")
        PohNexusLeftClick.choose(p, leaf)
        assertNull(PohNexusLeftClick.current(p), "the row already set clears it (OSRS tick toggle)")

        PohNexusLeftClick.configure(p)
        PohTeleportUi.openNexus(p)
        assertFalse(PohNexusLeftClick.isChoosing(p), "Teleport Menu after Configuration teleports again")
        PohNexusLeftClick.configure(p)
        PohTeleportUi.close(p)
        assertFalse(PohNexusLeftClick.isChoosing(p), "closing leaves choosing mode")
    }

    @Test
    fun `set left-click goes straight to the destination without the menu`() {
        val p = BacklogBundleWorld.player()
        val leaf = PohTeleportUi.NEXUS_ROWS.first()
        PohNexusLeftClick.configure(p)
        PohNexusLeftClick.choose(p, leaf)
        PohTeleportUi.close(p)
        PohNexusLeftClick.teleport(p)
        assertFalse(p.interfaces.isVisible(PohTeleportUi.NEXUS), "a set left-click never opens the menu")
    }

    @Test
    fun `the choice is saved by name and a removed destination falls back to the menu`() {
        val p = BacklogBundleWorld.player()
        val leaf = PohTeleportUi.NEXUS_ROWS.last()
        PohNexusLeftClick.configure(p)
        PohNexusLeftClick.choose(p, leaf)
        val key = assertNotNull(PohNexusLeftClick.LEFT.persistenceKey)
        assertEquals(leaf.name, p.attr.toPersistentMap()[key])
        assertNull(p.attr.toPersistentMap()[PohNexusLeftClick.CHOOSING.persistenceKey ?: "-"], "choosing mode is never saved")

        val restored = BacklogBundleWorld.player()
        restored.attr[AttributeKey<String>(persistenceKey = key)] = leaf.name
        assertEquals(leaf, PohNexusLeftClick.current(restored))
        restored.attr[PohNexusLeftClick.LEFT] = "removed destination"
        assertNull(PohNexusLeftClick.current(restored))
        PohNexusLeftClick.teleport(restored)
        assertTrue(restored.interfaces.isVisible(PohTeleportUi.NEXUS), "an unknown saved name never becomes a random teleport")
    }

    @Test
    fun `Configuration names the choice and the nexus gets one child per row name`() {
        assertEquals("Portal Nexus - left-click: none set", PohNexusLeftClick.chooseTitle(null))
        assertEquals("Portal Nexus - left-click: Lumbridge", PohNexusLeftClick.chooseTitle("Lumbridge"))
        assertEquals(PohTeleportUi.NEXUS_ROWS.map { it.name }.toSet(), PohNexusLeftClickTool.NAMES.toSet())
        assertEquals(PohNexusLeftClickTool.NAMES.distinct(), PohNexusLeftClickTool.NAMES)
        assertTrue(PohTeleportUi.NEXUS_ROWS.size <= gg.rsmod.game.tools.importer.PohTeleportInterfaceImportTool.Nexus.ROWS, "every teleport has a row on the screen")
    }

    @Test
    fun `a new destination is added behind the children the cache already has`() {
        val tool = PohNexusLeftClickTool
        assertEquals(listOf("Hosidius"), tool.missing(listOf("Teleport", "Varrock"), listOf("Varrock", "Hosidius")))
        assertEquals(emptyList(), tool.missing(listOf("Teleport") + tool.NAMES))
        val base = byteArrayOf(1, 2, 3, 0)
        val multiloc = gg.rsmod.game.tools.importer.JewelleryBoxLastTool
        val box = multiloc.append(base, multiloc.multiloc(4000, listOf(10, 11)))
        val expected = multiloc.append(base, multiloc.multiloc(4000, listOf(10, 11, 90, 91)))
        assertTrue(expected.contentEquals(tool.extend(box, 4000, listOf(10, 11), listOf(90, 91))))
        kotlin.test.assertFails { tool.extend(base, 4000, listOf(10, 11), listOf(90)) }
    }

    @Test
    fun `rows that share a name are different choices`() {
        val p = BacklogBundleWorld.player()
        val rows = PohTeleportUi.NEXUS_ROWS.filter { it.name == "Trollheim" }
        assertTrue(rows.size > 1)
        PohNexusLeftClick.configure(p)
        rows.forEach {
            PohNexusLeftClick.choose(p, it)
            assertEquals(it, PohNexusLeftClick.current(p))
        }
    }
}
