package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.attr.AttributeKey
import gg.rsmod.game.model.attr.SLAYER_AMOUNT
import gg.rsmod.game.model.attr.SLAYER_ASSIGNMENT
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.*
import kotlin.test.*

class SlayerLogTests {
    @Test fun `off-task Slayer monster kills are recorded and Lots is capped at 65535`() {
        N11Fixture().use { f ->
            val npc = mockk<Npc>(relaxed = true)
            every { npc.id } returns 1
            every { npc.def } returns NpcDef(1).apply { name = "Abyssal demon" }
            every { npc.combatDef } returns NpcCombatDef.DEFAULT
            SlayerLog.record(f.player, npc)
            assertEquals(1, SlayerLog.counts(f.player)["Abyssal demon"])
            assertNull(f.attrs[SLAYER_ASSIGNMENT])
            assertNull(f.attrs[SLAYER_AMOUNT])
            f.attrs[AttributeKey<String>("slayer_monster_log")] = "Abyssal demon=65534"
            SlayerLog.record(f.player, npc)
            SlayerLog.record(f.player, npc)
            assertEquals(65535, SlayerLog.counts(f.player)["Abyssal demon"])
            assertEquals("Lots!", SlayerLog.label(65535))
        }
    }
    @Test fun `master locations no longer send every player to Burthorpe`() {
        assertEquals("Edgeville Dungeon", SlayerGem.location(gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster.VANNAKA))
        assertEquals("Shilo Village", SlayerGem.location(gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster.DURADEL))
        assertEquals("the Grand Exchange", SlayerGem.location(gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster.KURADAL))
        assertEquals("Zanaris", SlayerGem.location(gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster.CHAELDAR))
    }
}
