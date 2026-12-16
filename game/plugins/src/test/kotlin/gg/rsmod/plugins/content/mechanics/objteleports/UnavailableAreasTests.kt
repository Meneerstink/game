package gg.rsmod.plugins.content.mechanics.objteleports

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * SWEEP-LOCS-LADDERS 06/08/09 (owner 09-12 'Nette melding geven'): ladders to areas we do not have say so, and none of them is also
 * routed by the object-teleport table (then the player would be sent into an unloaded map square).
 */
class UnavailableAreasTests {
    @Test
    fun `the text is the owner's line`() {
        assertEquals("This area is not available yet.", UnavailableAreas.MESSAGE)
        assertTrue(20226 in UnavailableAreas.LOCS && 26017 in UnavailableAreas.LOCS && 11309 in UnavailableAreas.LOCS)
    }

    @Test
    fun `no unavailable loc is also a row of the object-teleport table`() {
        val dir = listOf("data/cfg/object-teleports", "../data/cfg/object-teleports", "../../data/cfg/object-teleports")
            .map(::File).firstOrNull { it.isDirectory } ?: return
        val routed = dir.listFiles { f -> f.name.endsWith(".json") }!!.flatMap { f ->
            Regex("\"id\"\\s*:\\s*(\\d+)").findAll(f.readText()).map { it.groupValues[1].toInt() }.toList()
        }.toSet()
        UnavailableAreas.LOCS.keys.forEach { assertTrue(it !in routed, "loc $it is unavailable but also in the object-teleport table") }
    }
}
