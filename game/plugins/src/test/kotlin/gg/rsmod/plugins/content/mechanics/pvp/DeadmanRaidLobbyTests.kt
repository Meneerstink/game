package gg.rsmod.plugins.content.mechanics.pvp

import gg.rsmod.game.message.Message
import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.timer.ACTIVE_COMBAT_TIMER
import gg.rsmod.game.model.timer.NEW_PLAYER_PROTECTION_TIMER
import gg.rsmod.plugins.api.cfg.Items
import gg.rsmod.plugins.content.activity.cox.CoxRaids
import gg.rsmod.plugins.content.activity.toa.ToaMap
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeadmanRaidLobbyTests {
    @Test
    fun `500k qualifies even in combat once protection ends in either lobby`() {
        for (lobby in listOf(ToaMap.LOBBY, CoxRaids.OUTSIDE)) {
            N11Fixture().use { f ->
                every { f.player.tile } returns lobby
                f.inventory.add(Items.COINS_995, 500_000)
                f.timers[ACTIVE_COMBAT_TIMER] = 10
                f.timers[NEW_PLAYER_PROTECTION_TIMER] = 1
                assertFalse(DeadmanRaidLobby.canEnter(f.player))

                f.timers.remove(NEW_PLAYER_PROTECTION_TIMER)
                assertTrue(DeadmanRaidLobby.enforce(f.player))
                verify(exactly = 0) { f.player.teleportTo(any<Tile>()) }
            }
        }
    }

    @Test
    fun `losing enough risk in ToA ejects once even if the gate is checked twice`() {
        N11Fixture().use { f ->
            var tile = ToaMap.LOBBY
            every { f.player.tile } answers { tile }
            every { f.player.teleportTo(any<Tile>()) } answers { tile = firstArg() }
            f.inventory.add(Items.COINS_995, 499_999)

            assertFalse(DeadmanRaidLobby.enforce(f.player))
            assertTrue(DeadmanRaidLobby.enforce(f.player))
            assertFalse(ToaMap.inLobby(tile))
            verify(exactly = 1) {
                f.player.write(match<Message> { it is MessageGameMessage && it.message ==
                    "You must risk at least 500,000 in alchemy value and have no PvP protection to enter." })
            }
        }
    }
}
