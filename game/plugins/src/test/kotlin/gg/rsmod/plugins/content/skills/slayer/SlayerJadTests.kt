package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.api.cfg.Npcs
import gg.rsmod.plugins.content.areas.tzhaar.fightcaves.FightCaves
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.skills.slayer.data.SlayerTaskTable
import io.mockk.*
import kotlin.test.*

class SlayerJadTests {
    private fun task(f: N11Fixture) {
        f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.TZHAAR.identifier
        f.attrs[SLAYER_AMOUNT] = 1
        f.attrs[SlayerJad.ACTIVE] = true
    }
    @Test fun `storing and swapping a Jad task preserves its type without marking the other task as Jad`() {
        N11Fixture().use { f ->
            task(f)
            f.attrs[SLAYER_MASTER] = gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster.DURADEL.id
            f.attrs[SlayerTaskTable.unlockKey("Task Storage")] = true
            assertTrue(SlayerStorage.store(f.player))
            assertFalse(SlayerJad.active(f.player))
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.TZHAAR.identifier
            f.attrs[SLAYER_AMOUNT] = 100
            assertTrue(SlayerStorage.retrieve(f.player))
            assertTrue(SlayerJad.active(f.player))
            assertEquals(1, f.attrs[SLAYER_AMOUNT])
            assertTrue(SlayerStorage.retrieve(f.player))
            assertFalse(SlayerJad.active(f.player))
            assertEquals(100, f.attrs[SLAYER_AMOUNT])
        }
    }
    @Test fun `only the assigned players Fight Cave monsters count and ordinary TzHaar do not`() {
        mockkObject(FightCaves)
        try {
            N11Fixture().use { f ->
                task(f)
                val n = mockk<Npc>(relaxed = true)
                every { n.id } returns Npcs.TZKIH_2734
                every { FightCaves.sessionFor(n) } returns null
                assertFalse(SlayerTaskTable.matches(f.player, n))
                val session = mockk<FightCaves.Session>()
                every { session.player } returns f.player
                every { FightCaves.sessionFor(n) } returns session
                assertTrue(SlayerTaskTable.matches(f.player, n))
                every { n.id } returns Npcs.TZHAARKET
                assertFalse(SlayerTaskTable.matches(f.player, n))
            }
        } finally { unmockkObject(FightCaves) }
    }
    @Test fun `a wave kill awards XP without completing the single Jad task`() {
        mockkObject(FightCaves)
        try {
            N11Fixture().use { f ->
                task(f)
                val n = mockk<Npc>(relaxed = true)
                every { n.id } returns Npcs.TZKIH_2734
                every { n.combatDef } returns NpcCombatDef.DEFAULT.copy(lifepoints = 100, slayerXp = 0.0)
                every { n.attr } returns AttributeMap()
                every { n.def } returns NpcDef(n.id).apply { name = "Tz-Kih" }
                val session = mockk<FightCaves.Session>()
                every { session.player } returns f.player
                every { FightCaves.sessionFor(n) } returns session
                f.player.handleDecrease(n)
                assertEquals(1, f.attrs[SLAYER_AMOUNT])
                verify(exactly = 1) { f.player.addXp(Skills.SLAYER, 10.0, any()) }
                every { n.id } returns Npcs.TZTOKJAD
                assertEquals(25250.0, SlayerJad.experience(n))
            }
        } finally { unmockkObject(FightCaves) }
    }
    @Test fun `dying or leaving cancels Jad once without points loss or changing an ordinary task`() {
        N11Fixture().use { f ->
            task(f)
            f.attrs[SLAYER_POINTS] = 100
            SlayerJad.failed(f.player)
            SlayerJad.failed(f.player)
            assertNull(f.attrs[SLAYER_ASSIGNMENT])
            assertEquals(100, f.attrs[SLAYER_POINTS])
            f.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.TZHAAR.identifier
            f.attrs[SLAYER_AMOUNT] = 100
            SlayerJad.failed(f.player)
            assertEquals(100, f.attrs[SLAYER_AMOUNT])
        }
    }
}
