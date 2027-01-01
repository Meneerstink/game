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
    fun `a listed click gets its own line, any other click none`() {
        assertEquals(UnavailableAreas.MESSAGE, UnavailableAreas.lineFor(setOf(52853), "Enter"))
        assertEquals(UnavailableNpcs.MINIGAME, UnavailableAreas.lineFor(setOf(55349), "Open"))
        assertEquals(UnavailableNpcs.OTHER, UnavailableAreas.lineFor(setOf(46297), "Take-logs(many)"))
        assertEquals(null, UnavailableAreas.lineFor(setOf(52853), "Examine"))
        assertEquals(null, UnavailableAreas.lineFor(setOf(1), "Enter"))
        assertEquals(null, UnavailableAreas.lineFor(setOf(52853), null))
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

    @Test
    fun `SWEEP-LOCS-LADDERS 13 - per tile, a routed tile of the same id stays a route`() {
        // the 12 667-only locs: listed tiles answer, the routed tiles of the same id do not
        assertTrue(UnavailableAreas.isUnavailable(setOf(287), 2663, 2675, 1))
        assertTrue(UnavailableAreas.isUnavailable(setOf(287), 3042, 3198, 1), "287 at Port Sarim: only water below deck")
        assertTrue(!UnavailableAreas.isUnavailable(setOf(287), 3042, 3198, 0), "the same id on another floor is not in the list")
        assertTrue(UnavailableAreas.isUnavailable(setOf(20356), 3260, 2781, 0))
        assertTrue(!UnavailableAreas.isUnavailable(setOf(20356), 3308, 2803, 0), "20356 Sophanem has a route")
        assertTrue(!UnavailableAreas.isUnavailable(setOf(46936), 3809, 5276, 0), "46936 has a batch-6 route")
        assertTrue(UnavailableAreas.isUnavailable(setOf(31221), 2436, 5145, 0))
        assertTrue(UnavailableAreas.isUnavailable(setOf(99999, 64375), 3682, 3231, 0), "transform or base id both count")
        assertEquals(26, UnavailableAreas.TILES.map { it.id }.toSet().size, "point 11 (log 17-12) and 01-01-2027: 26 per-tile ids + 31221 on all unrouted tiles")
    }

    @Test
    fun `SWEEP-LOCS-LADDERS 13 - no listed tile is also a routed tile`() {
        val dir = listOf("data/cfg/object-teleports", "../data/cfg/object-teleports", "../../data/cfg/object-teleports")
            .map(::File).firstOrNull { it.isDirectory } ?: return
        val row = Regex("\"id\"\\s*:\\s*(\\d+)[^{}]*?\"tile\"\\s*:\\s*\\{\\s*\"x\"\\s*:\\s*(\\d+)\\s*,\\s*\"z\"\\s*:\\s*(\\d+)\\s*,\\s*\"height\"\\s*:\\s*(\\d+)")
        val routed = dir.listFiles { f -> f.name.endsWith(".json") }!!.flatMap { f ->
            row.findAll(f.readText()).map { m ->
                val (id, x, z, h) = m.destructured
                UnavailableAreas.Placed(id.toInt(), x.toInt(), z.toInt(), h.toInt())
            }.toList()
        }.toSet()
        assertTrue(routed.size > 500, "parsed only ${routed.size} routed tiles")
        assertTrue(UnavailableAreas.Placed(20356, 3308, 2803, 0) in routed)
        UnavailableAreas.TILES.forEach { assertTrue(it !in routed, "$it is unavailable but also routed") }
    }
}
