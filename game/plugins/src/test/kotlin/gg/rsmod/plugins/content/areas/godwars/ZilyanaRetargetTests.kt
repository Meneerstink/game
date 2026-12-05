package gg.rsmod.plugins.content.areas.godwars

import gg.rsmod.plugins.api.cfg.Npcs
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** BOSSES-BARROWS-GWD punt 30: Zilyana turns to a nearby attacker when she cannot attack her target (rules in [ZilyanaRetarget]). */
class ZilyanaRetargetTests {
    @Test
    fun `she counts as stalled only after STALL_TICKS ticks without a swing`() {
        assertFalse(ZilyanaRetarget.stalled(now = 100, since = 100 - ZilyanaRetarget.STALL_TICKS + 1))
        assertTrue(ZilyanaRetarget.stalled(now = 100, since = 100 - ZilyanaRetarget.STALL_TICKS))
    }

    @Test
    fun `both Zilyana ids are covered and the combat loop asks and records her swings`() {
        assertTrue(Npcs.COMMANDER_ZILYANA in ZilyanaRetarget.IDS && Npcs.COMMANDER_ZILYANA_14340 in ZilyanaRetarget.IDS)
        val loop = File("src/main/kotlin/gg/rsmod/plugins/content/combat/combat.plugin.kts").readText()
        assertTrue("ZilyanaRetarget.check(pawn, target)" in loop)
        assertTrue("ZilyanaRetarget.swung(pawn)" in loop)
    }
}
