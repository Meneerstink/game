package gg.rsmod.plugins.content.cmd.conformance

import gg.rsmod.plugins.api.cfg.Npcs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** FREEZE-BEWEGING-GEREEDSCHAP (10-12): the boss list of 'conform bossfreeze' and its sourced freeze resistances stay consistent. */
class BossFreezeSuiteTests {
    @Test fun `every boss once and every source belongs to a listed boss`() {
        val ids = BossFreezeSuite.BOSSES.map { it.first }
        assertEquals(ids.size, ids.toSet().size, "unique ids")
        assertTrue(BossFreezeSuite.SOURCED.keys.all { it in ids }, "sourced ids ${BossFreezeSuite.SOURCED.keys} in the list")
        assertTrue(BossFreezeSuite.SOURCED.values.all { (pct, src) -> (pct == null || pct in 0..100) && src.startsWith("osrs wiki") })
    }

    @Test fun `K'ril has the wiki's 0 percent and Scorpia is freezable`() {
        assertEquals(0, BossFreezeSuite.SOURCED.getValue(Npcs.KRIL_TSUTSAROTH).first)
        assertEquals(null, BossFreezeSuite.SOURCED.getValue(Npcs.SCORPIA).first)
    }
}
