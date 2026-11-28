package gg.rsmod.plugins.content.inter.gameframe

import com.displee.cache.CacheLibrary
import gg.rsmod.game.tools.importer.KeybindingInterfaceImportTool
import java.io.File
import java.nio.file.Paths
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** N294 (owner 2026-10-24: "de F1-knop heeft een streep erdoor"): the divider band under the Keybinding button is hidden. */
class KeybindingButtonTests {
    private fun u2(b: ByteArray, at: Int) = ((b[at].toInt() and 0xFF) shl 8) or (b[at + 1].toInt() and 0xFF)

    @Test
    fun `the F1 button sits in the layer that replaced the divider band, drawn before the tab's tooltip, and is never hidden`() {
        val library = CacheLibrary(Paths.get("..", "..", "data", "cache").toFile().toString())
        try {
            // TOOLTIP-OVERLAP 28-11: 261:20 (the old band, hidden since N294) is now a LAYER (if3 header: type at 1, y at 6, parent
            // at 16) with the button in it, so 261's tooltip layer 21/22 is drawn over the button.
            val layer = library.data(3, KeybindingInterfaceImportTool.SETTINGS_INTERFACE, KeybindingUi.SETTINGS_DIVIDER)!!
            assertEquals(0, layer[1].toInt())
            assertEquals(KeybindingInterfaceImportTool.BAND_LAYER_Y, u2(layer, 6))
            val button = library.data(3, KeybindingInterfaceImportTool.SETTINGS_INTERFACE, KeybindingInterfaceImportTool.SETTINGS_BUTTON)!!
            assertEquals(KeybindingUi.SETTINGS_DIVIDER, u2(button, 16))
            assertTrue(KeybindingUi.SETTINGS_DIVIDER < 21, "the button's layer comes before the tooltip layer 261:21")
        } finally {
            library.close()
        }
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/inter/gameframe/keybinding.plugin.kts").readText()
        assertTrue("SETTINGS_DIVIDER" !in plugin, "hiding 261:20 would hide the button")
    }
}
