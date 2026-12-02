package gg.rsmod.plugins.content.activity.cox

import gg.rsmod.game.model.Area
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.World
import gg.rsmod.game.model.instance.InstancedMap
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * COX-TESTGATEN 14 (kaart COX rij E37, nachtrun 02-12): two CoX groups at the same time share nothing. Each raid is its own instanced
 * map; a tile answers only for the raid whose map holds it, points/deaths stay per raid, and a closed raid answers for no tile or id.
 */
class CoxInstanceIsolationTests {
    @Suppress("UNCHECKED_CAST")
    private val registry: MutableMap<InstancedMap, CoxRaid> =
        CoxRaids::class.java.getDeclaredField("raids").apply { isAccessible = true }.get(CoxRaids) as MutableMap<InstancedMap, CoxRaid>
    private val added = ArrayList<InstancedMap>()

    private fun raid(id: Long, baseX: Int): CoxRaid {
        val map = mockk<InstancedMap>(relaxed = true) { every { area } returns Area(baseX, 0, baseX + 255, 255) }
        return CoxRaid(id, CoxLayout(null, false, emptyList()), map, mockk<World>(relaxed = true), "leader$id").also {
            registry[map] = it; added += map
        }
    }

    @AfterTest fun cleanUp() { added.forEach { registry.remove(it) } }

    @Test fun `each tile and id belongs to one raid only`() {
        val a = raid(9001, 6400); val b = raid(9002, 6720)
        assertSame(a, CoxRaids.raidAt(Tile(6450, 100, 0)))
        assertSame(b, CoxRaids.raidAt(Tile(6770, 100, 1)))
        assertNull(CoxRaids.raidAt(Tile(6700, 100, 0)), "the gap between the two maps is in no raid")
        assertSame(a, CoxRaids.byId(9001)); assertSame(b, CoxRaids.byId(9002))
        assertTrue(CoxRaids.isRaidTile(Tile(6450, 100, 0)))
    }

    @Test fun `points and a death penalty stay inside their own raid`() {
        val a = raid(9011, 6400); val b = raid(9012, 6720)
        a.addPoints("same", 10_000); b.addPoints("same", 10_000); b.addPoints("other", 10_000)
        CoxRaids.deathPenalty(a, "same")
        assertEquals(6_000, a.points["same"]); assertEquals(10_000, b.points["same"]); assertEquals(20_000, b.totalPoints())
    }

    @Test fun `a closed raid no longer answers for its tiles or id`() {
        val a = raid(9021, 6400)
        a.closed = true
        assertNull(CoxRaids.raidAt(Tile(6450, 100, 0))); assertNull(CoxRaids.byId(9021))
        assertFalse(CoxRaids.isRaidTile(Tile(6450, 100, 0)))
    }
}
