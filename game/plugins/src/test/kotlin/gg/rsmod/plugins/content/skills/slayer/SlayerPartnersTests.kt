package gg.rsmod.plugins.content.skills.slayer

import gg.rsmod.game.fs.def.NpcDef
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.*
import gg.rsmod.game.model.combat.NpcCombatDef
import gg.rsmod.game.model.combat.SlayerAssignment
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.plugins.api.Skills
import gg.rsmod.plugins.content.n11.N11Fixture
import gg.rsmod.plugins.content.skills.slayer.data.SlayerMaster
import io.mockk.*
import kotlin.test.*

class SlayerPartnersTests {
    private fun pair(a: N11Fixture, b: N11Fixture) {
        every { a.player.username } returns "alice"
        every { b.player.username } returns "bob"
        every { a.player.isOnline } returns true
        every { b.player.isOnline } returns true
        every { b.player.world } returns a.world
        assertTrue(SlayerPartners.link(a.player, b.player))
        every { SlayerPartners.companion(a.player) } returns b.player
        every { SlayerPartners.companion(b.player) } returns a.player
        a.attrs[SLAYER_ASSIGNMENT] = SlayerAssignment.HILL_GIANT.identifier
        a.attrs[SLAYER_AMOUNT] = 5
        a.attrs[SLAYER_MASTER] = SlayerMaster.VANNAKA.id
        SlayerPartners.copyAssignment(a.player)
    }

    @Test fun `partnership requires two idle consenting players and assignment copies both remaining count and master`() {
        mockkObject(SlayerPartners)
        try {
            N11Fixture().use { a -> N11Fixture().use { b ->
                pair(a, b)
                assertEquals("bob", a.attrs[SlayerPartners.PARTNER])
                assertEquals("alice", b.attrs[SlayerPartners.PARTNER])
                assertEquals(5, b.attrs[SLAYER_AMOUNT])
                assertEquals(SlayerMaster.VANNAKA.id, b.attrs[SLAYER_MASTER])
                assertFalse(SlayerPartners.link(a.player, b.player))
                a.player.removeSlayerAssignment()
                assertEquals(5, b.attrs[SLAYER_AMOUNT])
                assertNull(a.attrs[SLAYER_ASSIGNMENT])
            } }
        } finally { unmockkObject(SlayerPartners) }
    }

    @Test fun `partners share only within thirty tiles and a partner gets no free Slayer XP`() {
        mockkObject(SlayerPartners)
        try {
            N11Fixture().use { a -> N11Fixture().use { b ->
                pair(a, b)
                val n = mockk<Npc>(relaxed = true)
                every { n.attr } returns AttributeMap()
                every { n.id } returns 1
                every { n.def } returns NpcDef(1).apply { name = "Hill giant" }
                every { n.combatDef } returns NpcCombatDef.DEFAULT.copy(slayerXp = 35.0)
                every { a.player.tile } returns Tile(3200, 3200)
                every { b.player.tile } returns Tile(3231, 3200)
                assertNull(SlayerPartners.recipient(a.player, n))
                every { b.player.tile } returns Tile(3230, 3200)
                assertSame(b.player, SlayerPartners.recipient(a.player, n))
                a.player.handleDecrease(n)
                assertEquals(4, a.attrs[SLAYER_AMOUNT])
                assertEquals(4, b.attrs[SLAYER_AMOUNT])
                verify(exactly = 0) { b.player.addXp(Skills.SLAYER, any(), any()) }
                assertFalse(SlayerPartners.reward(b.player, 8, 40).advancesStreak)
            } }
        } finally { unmockkObject(SlayerPartners) }
    }

    @Test fun `minimum contribution and rounded base points preserve the entire milestone bonus`() {
        mockkObject(SlayerPartners)
        try {
            N11Fixture().use { a -> N11Fixture().use { b ->
                pair(a, b)
                assertEquals(SlayerPartners.Reward(false, 0), SlayerPartners.reward(a.player, 8, 40))
                SlayerPartners.recordOwn(a.player) // 1/5 = 20%; ceil(8/5) + 32 bonus
                assertEquals(SlayerPartners.Reward(true, 34), SlayerPartners.reward(a.player, 8, 40))
                SlayerPartners.recordOwn(a.player)
                assertEquals(SlayerPartners.Reward(true, 36), SlayerPartners.reward(a.player, 8, 40))
                SlayerPartners.clearTask(a.player)
                assertEquals(SlayerPartners.Reward(true, 40), SlayerPartners.reward(a.player, 8, 40))
            } }
        } finally { unmockkObject(SlayerPartners) }
    }
}
