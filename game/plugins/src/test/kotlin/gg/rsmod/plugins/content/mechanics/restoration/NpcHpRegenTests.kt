package gg.rsmod.plugins.content.mechanics.restoration

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** NPC-HP-REGEN: npcs recover 1 hitpoint per 100 ticks (rules in [NpcHpRegen]). */
class NpcHpRegenTests {
    @Test
    fun `a hurt npc gains one hitpoint, a full, boosted or dead one does not`() {
        assertEquals(100, NpcHpRegen.INTERVAL)
        assertEquals(41, NpcHpRegen.next(40, 50))
        assertEquals(50, NpcHpRegen.next(50, 50))
        assertEquals(60, NpcHpRegen.next(60, 50))
        assertEquals(0, NpcHpRegen.next(0, 50))
    }

    @Test
    fun `the world timer re-arms itself and touches every npc`() {
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/restoration/npc_hp_regen.plugin.kts").readText()
        assertTrue("world.timers[NpcHpRegen.TIMER] = NpcHpRegen.INTERVAL" in plugin)
        assertTrue("world.npcs.forEach" in plugin && "on_timer(NpcHpRegen.TIMER)" in plugin)
    }
}
