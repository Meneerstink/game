package gg.rsmod.plugins.content.items

import gg.rsmod.plugins.api.cfg.Items
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * SPELER-20261205-19 ('waarom is er geen barrows teleport tablet'): OSRS 19629 Barrows teleport imported as 25725
 * (OsrsItemImportTool "p48-barrows-tab"), tradeable like OSRS, and its Break goes to the Barrows square next to the entrance.
 */
class BarrowsTeleportTabletTests {
    @Test
    fun `items yml has the Barrows teleport as a tradeable item`() {
        val lines = File("../../data/cfg/items.yml").readLines()
        val at = lines.indexOfFirst { it.trim() == "- id: ${Items.BARROWS_TELEPORT}" }
        assertTrue(at >= 0, "no items.yml row for ${Items.BARROWS_TELEPORT}")
        assertEquals("Barrows teleport", lines[at + 1].substringAfter("name:").trim().trim('"'))
        assertEquals("true", lines[at + 3].substringAfter("tradeable:").trim())
    }

    @Test
    fun `Break on the tablet teleports to the Barrows`() {
        val src = File("src/main/kotlin/gg/rsmod/plugins/content/items/teletabs/teleport_tab.plugin.kts").readText()
        assertTrue(
            Regex("""Items\.BARROWS_TELEPORT to Area\(3561, 3311, 3561, 3311\)""").containsMatchIn(src),
            "teleport_tab.plugin.kts must map Items.BARROWS_TELEPORT to the Barrows square (3561, 3311)",
        )
    }
}
