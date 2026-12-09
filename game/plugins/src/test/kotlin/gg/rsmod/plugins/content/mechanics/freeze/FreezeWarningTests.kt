package gg.rsmod.plugins.content.mechanics.freeze

import gg.rsmod.game.message.impl.MessageGameMessage
import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.entity.Npc
import gg.rsmod.game.model.entity.Pawn
import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.game.model.timer.TimerMap
import gg.rsmod.plugins.api.ext.freeze
import gg.rsmod.plugins.content.n11.N11Fixture
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FreezeWarningTests {
    @Test
    fun `the freeze warns once exactly three ticks before expiry and rejects repeat casts`() {
        for (warning in FreezeWarning.values()) N11Fixture().use { f ->
            prepare(f)
            assertTrue(f.player.freeze(8, warning = warning) {})
            repeat(4) { tick(f) }
            verifyWarning(f, warning, 0)
            assertFalse(f.player.freeze(16, warning = FreezeWarning.THAW) {})

            tick(f)
            assertEquals(3, f.timers[FROZEN_TIMER])
            verifyWarning(f, warning, 1)
            repeat(4) { tick(f) }
            assertFalse(f.player.freeze(8, warning = warning) {})
            verifyWarning(f, warning, 1)
        }
    }

    @Test
    fun `an interrupted freeze cannot send its warning`() {
        val interruptions: List<(N11Fixture, Player) -> Unit> = listOf(
            { f, _ -> every { f.player.lastTeleportCycle } returns 100 },
            { f, _ -> every { f.player.isDead() } returns true },
            { f, _ -> every { f.player.isOnline } returns false },
            { _, source -> every { source.tile } returns Tile(3212, 3200) },
            { _, source -> every { source.isOnline } returns false },
            { f, _ -> f.timers.remove(FROZEN_TIMER) },
        )
        for (interrupt in interruptions) N11Fixture().use { f ->
            prepare(f)
            val source = mockk<Player> {
                every { tile } returns Tile(3201, 3200)
                every { isOnline } returns true
                every { username } returns "caster"
            }
            assertTrue(f.player.freeze(8, source) {})
            repeat(4) { tick(f) }
            interrupt(f, source)
            tick(f)
            verifyWarning(f, FreezeWarning.THAW, 0)
        }
    }

    @Test
    fun `a freeze on an npc arms no chat warning`() {
        val timers = TimerMap()
        val npc = mockk<Npc>(relaxed = true) {
            every { this@mockk.timers } returns timers
        }
        assertTrue(npc.freeze(8) {})
        assertFalse(timers.exists(FreezeWarning.TIMER))
    }

    private fun prepare(f: N11Fixture) {
        f.load("mechanics.freeze.Freeze_leash_plugin")
        every { f.player.isOnline } returns true
    }

    @Suppress("INVISIBLE_REFERENCE", "INVISIBLE_MEMBER")
    private fun tick(f: N11Fixture) {
        Pawn.cycleTimerMap(
            f.timers,
            fire = { f.repo.executeTimer(f.player, it) },
            onFailure = { _, error -> throw error },
        )
    }

    private fun verifyWarning(f: N11Fixture, warning: FreezeWarning, times: Int) {
        verify(exactly = times) {
            f.player.write(match<MessageGameMessage> {
                it.message.removePrefix("<col=ff0000>").removeSuffix("</col>") == warning.text
            })
        }
    }
}
