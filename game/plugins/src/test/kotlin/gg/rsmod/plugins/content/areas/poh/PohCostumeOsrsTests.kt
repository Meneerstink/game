package gg.rsmod.plugins.content.areas.poh

import gg.rsmod.game.tools.importer.OsrsUiWindowsPort
import gg.rsmod.plugins.content.areas.poh.PohCostumeOsrs.Spot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * INTERFACES-OSRS-GROOTTE/10: the OSRS costume-room window (675 port) - the [proc,poh_costumes_build] layout and the static block
 * pools being big enough for every costume piece. OsrsUiWindowsPortTests checks the port side.
 */
class PohCostumeOsrsTests {
    @Test
    fun `layout pairs small sets and gives big ones (and a small one before a big one or at the end) the full width`() {
        val (spots, height) = PohCostumeOsrs.layout(listOf(false to 3, false to 2, true to 7, false to 1))
        assertEquals(
            listOf(
                Spot(0, 0, 0, 0, separator = true, rightBorder = true),
                Spot(1, 0, OsrsUiWindowsPort.COSTUME_HALF, 0, separator = true, rightBorder = false),
                Spot(2, 1, 0, 60, separator = true, rightBorder = false),
                Spot(3, 1, 0, 120, separator = false, rightBorder = false),
            ),
            spots,
        )
        // 177 high, under 250 -> the bottom filler adds max(40, 250 - 177).
        assertEquals(250, height)
        // a small set before a big one is drawn big; 11..20 pieces = 2 rows (94 high).
        val (two, h2) = PohCostumeOsrs.layout(listOf(false to 2, true to 15) + List(8) { false to 1 })
        assertEquals(listOf(1, 2), two.take(2).map { it.kind })
        assertEquals(57 + 3, two[1].y)
        assertEquals(60 + 94 + 3 + 4 * 60 - 3, h2)
    }

    @Test
    fun `every costume piece's sets fit the static block pools`() {
        for ((obj, box) in PohCostume.BOXES) {
            val sets = PohCostume.sets(box).sortedBy { it.name.lowercase() }
            val (spots, _) = PohCostumeOsrs.layout(sets.map { PohCostumeOsrs.isBig(it) to PohCostumeOsrs.shown(it, emptyList()).size })
            assertEquals(sets.size, spots.size, "piece $obj")
            OsrsUiWindowsPort.COSTUME_KINDS.forEachIndexed { k, kind ->
                val used = spots.count { it.kind == k }
                assertTrue(used <= kind.count, "piece $obj uses $used blocks of kind $k, pool ${kind.count}")
            }
            for (s in sets) {
                val shown = PohCostumeOsrs.shown(s, emptyList()).size
                assertTrue(shown <= 20, "${s.name}: $shown pieces")
            }
        }
    }

    @Test
    fun `a set of many alternates shows its stored ones or the first one`() {
        val capes = PohStorageSets.of(PohStorage.Family.CAPE_RACK).first { it.name == "Wilderness cape" }
        assertEquals(listOf(capes.ids.first()), PohCostumeOsrs.shown(capes, emptyList()))
        assertEquals(listOf(capes.ids[3], capes.ids[7]), PohCostumeOsrs.shown(capes, listOf(capes.ids[7], capes.ids[3])))
        assertTrue(!PohCostumeOsrs.isBig(PohStorageSets.of(PohStorage.Family.CAPE_RACK).first { it.name == "Fire cape" }))
    }
}
