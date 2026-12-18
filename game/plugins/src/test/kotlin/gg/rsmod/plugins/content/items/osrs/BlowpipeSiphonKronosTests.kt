package gg.rsmod.plugins.content.items.osrs

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * GEAR-TRACE-DEEL-2/03: Toxic Siphon projectile taken over from Kronos special/ranged/ToxicBlowpipe.java:15
 * `new Projectile(1043, 35, 36, 32, 39, 3, 15, 105)` and Kronos Projectile.send (duration = 39 + 3 * max(0, distance - 1)).
 */
class BlowpipeSiphonKronosTests {
    @Test
    fun `siphon projectile uses the Kronos values`() {
        assertEquals(2995, OsrsGfx.TOXIC_BLOWPIPE_SPECIALATTACK) // OSRS 1043
        assertEquals(35, BlowpipeCombat.SIPHON_START_HEIGHT)
        assertEquals(36, BlowpipeCombat.SIPHON_END_HEIGHT)
        assertEquals(32, BlowpipeCombat.SIPHON_DELAY)
        assertEquals(15, BlowpipeCombat.SIPHON_CURVE)
        assertEquals(105, BlowpipeCombat.SIPHON_OFFSET)
        assertEquals(32 + 39, BlowpipeCombat.siphonEndCycle(1))
        assertEquals(32 + 39, BlowpipeCombat.siphonEndCycle(0))
        assertEquals(32 + 39 + 3 * 4, BlowpipeCombat.siphonEndCycle(5))
    }

    @Test
    fun `special sends the siphon projectile instead of a graphic on the player`() {
        val special =
            File("src/main/kotlin/gg/rsmod/plugins/content/combat/specialattack/weapons/toxic_blowpipe.plugin.kts").readText()
        assertTrue("BlowpipeCombat.fire(player, victim, siphon = true)" in special)
        assertFalse("player.graphic(gg.rsmod.plugins.content.items.osrs.OsrsGfx.TOXIC_BLOWPIPE_SPECIALATTACK)" in special)
    }
}
