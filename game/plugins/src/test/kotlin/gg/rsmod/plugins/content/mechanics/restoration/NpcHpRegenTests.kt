package gg.rsmod.plugins.content.mechanics.restoration

import gg.rsmod.plugins.api.cfg.Npcs
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** NPC-HP-REGEN + HERC-NPC-REGEN-OPENRUNE: donor OpenRune NpcRegenProcessor values (rules in [NpcHpRegen]). */
class NpcHpRegenTests {
    @Test
    fun `a hurt npc gains one hitpoint, a full, boosted or dead one does not`() {
        assertEquals(41, NpcHpRegen.next(40, 50))
        assertEquals(50, NpcHpRegen.next(50, 50))
        assertEquals(60, NpcHpRegen.next(60, 50))
        assertEquals(0, NpcHpRegen.next(0, 50))
    }

    @Test
    fun `donor rates - default 100, Count Draynor 5, every ToA npc 0`() {
        assertEquals(100, NpcHpRegen.rate(1))
        assertEquals(5, NpcHpRegen.rate(Npcs.COUNT_DRAYNOR))
        assertEquals(20, NpcHpRegen.rate(Npcs.CORPOREAL_BEAST))
        // toa_het.toml npc.akkha_spawn 11789, npc.toa_het_goal 11706; toa_wardens.toml wardens 11753..11767; toa_apmeken npc.toa_baba 11778.
        for (id in listOf(11789, 11706, 11753, 11767, 11778, 11690, 11805)) assertEquals(0, NpcHpRegen.rate(id), "ToA npc $id")
        assertEquals(104, NpcHpRegen.TOA_NO_REGEN.size)
        assertFalse(11740 in NpcHpRegen.TOA_NO_REGEN || 11745 in NpcHpRegen.TOA_NO_REGEN || 11768 in NpcHpRegen.TOA_NO_REGEN)
    }

    @Test
    fun `donor clock - fires at 0, re-arms with the rate, rate 0 never fires`() {
        assertEquals(100 to true, NpcHpRegen.tick(0, 100))
        assertEquals(99 to false, NpcHpRegen.tick(100, 100))
        assertEquals(0 to false, NpcHpRegen.tick(1, 100))
        assertEquals(0 to false, NpcHpRegen.tick(0, 0))
        // A rate-5 npc steps every 6th tick (5 countdown ticks + the firing tick), like the donor.
        var clock = 0
        var steps = 0
        repeat(60) { val (c, s) = NpcHpRegen.tick(clock, 5); clock = c; if (s) steps++ }
        assertEquals(10, steps)
    }

    @Test
    fun `drained and boosted stats step one level toward the base`() {
        assertEquals(71, NpcHpRegen.stepToward(70, 100))
        assertEquals(119, NpcHpRegen.stepToward(120, 100))
        assertEquals(100, NpcHpRegen.stepToward(100, 100))
    }

    @Test
    fun `the world timer runs every tick and steps hitpoints and every combat stat`() {
        val plugin = File("src/main/kotlin/gg/rsmod/plugins/content/mechanics/restoration/npc_hp_regen.plugin.kts").readText()
        assertEquals(1, NpcHpRegen.INTERVAL)
        assertTrue("world.timers[NpcHpRegen.TIMER] = NpcHpRegen.INTERVAL" in plugin)
        assertTrue("world.npcs.forEach" in plugin && "on_timer(NpcHpRegen.TIMER)" in plugin)
        assertTrue("npc.regenClock = clock" in plugin && "until stats.nStats" in plugin && "NpcHpRegen.stepToward" in plugin)
    }
}
