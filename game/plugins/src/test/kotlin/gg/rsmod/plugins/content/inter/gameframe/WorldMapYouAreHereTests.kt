package gg.rsmod.plugins.content.inter.gameframe

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * WERELDKAART-YOU-ARE-HERE-OUD (owner 11-12: after a teleport the world map's 'You are here' still pointed at an old place).
 * The 667 client runs the world map's onLoad (CS2 2045, reads varc 674) inside the IF_OPENTOP packet, so the position varcs
 * must be written BEFORE the map is opened.
 */
class WorldMapYouAreHereTests {
    private val src = File("src/main/kotlin/gg/rsmod/plugins/content/inter/gameframe/world_map.plugin.kts").readText()

    @Test
    fun `the position varcs go out before the world map opens`() {
        val fn = src.substring(src.indexOf("fun handleWorldMapButton"))
        val open = fn.indexOf("openFullscreenInterface(")
        assertTrue(open > 0)
        listOf("setVarc(622,", "setVarc(674,").forEach {
            val at = fn.indexOf(it)
            assertTrue("$it present", at > 0)
            assertTrue("$it before the open", at < open)
        }
    }

    @Test
    fun `show on map sends its varcs before the map opens and zooms after it`() {
        val text = File("src/main/kotlin/gg/rsmod/plugins/content/quests/tab/WorldMapPoint.kt").readText()
        val open = text.indexOf("openFullscreenInterface(interfaceId")
        assertTrue(open > 0)
        listOf("setVarc(622,", "setVarc(674,").forEach { assertTrue(it, text.indexOf(it) in 1 until open) }
        assertTrue(text.indexOf("runClientScript(DropViewerInterfaceTool.MAP_ZOOM") > open)
    }
}
