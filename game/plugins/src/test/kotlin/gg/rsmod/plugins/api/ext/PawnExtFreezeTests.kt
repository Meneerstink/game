package gg.rsmod.plugins.api.ext

import gg.rsmod.game.model.entity.Player
import gg.rsmod.game.model.timer.FREEZE_IMMUNITY_TIMER
import gg.rsmod.game.model.timer.FROZEN_TIMER
import gg.rsmod.game.model.timer.TimerMap
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Coverage for [Pawn.freeze]'s freeze-immunity behaviour (further-foundations pass following
 * P9, 2026-09-02 autonomous run — see `FREEZE_IMMUNITY_TIMER`'s doc comment in `Timers.kt` for
 * the sourcing note: 5 ticks of immunity after any freeze wears off, sourced from the OSRS
 * wiki's "Freeze" article, applicable to this server's ~2011/rev-667 era). The movement-lock
 * mechanic itself (`FROZEN_TIMER`, `stopMovement()`) already existed and is unchanged; only the
 * new immunity gate is exercised here.
 */
class PawnExtFreezeTests {
    @Test
    fun `freeze succeeds and arms both the freeze timer and a longer-lasting immunity timer`() {
        val player = newPlayer()
        var freezeCallbackRan = false

        val result = player.freeze(cycles = 4) { freezeCallbackRan = true }

        assertTrue(result)
        assertTrue(freezeCallbackRan)
        assertEquals(4, player.timers[FROZEN_TIMER])
        // 4 (freeze duration) + 5 (immunity ticks) = 9, so immunity outlasts the freeze itself.
        assertEquals(9, player.timers[FREEZE_IMMUNITY_TIMER])
        verify { player.stopMovement() }
    }

    @Test
    fun `freeze fails while already frozen`() {
        val player = newPlayer()
        player.timers[FROZEN_TIMER] = 4
        var freezeCallbackRan = false

        val result = player.freeze(cycles = 4) { freezeCallbackRan = true }

        assertFalse(result)
        assertFalse(freezeCallbackRan)
    }

    @Test
    fun `freeze fails during the post-freeze immunity window even though the freeze itself has expired`() {
        val player = newPlayer()
        // Simulates a freeze that has already worn off (FROZEN_TIMER at 0) but is still within
        // its immunity window (FREEZE_IMMUNITY_TIMER > 0).
        player.timers[FREEZE_IMMUNITY_TIMER] = 3
        var freezeCallbackRan = false

        val result = player.freeze(cycles = 4) { freezeCallbackRan = true }

        assertFalse(result)
        assertFalse(freezeCallbackRan)
    }

    @Test
    fun `freeze succeeds again once both the freeze and its immunity window have fully expired`() {
        val player = newPlayer()
        // Neither timer has been set at all - the equivalent of both having ticked down to 0.
        var freezeCallbackRan = false

        val result = player.freeze(cycles = 4) { freezeCallbackRan = true }

        assertTrue(result)
        assertTrue(freezeCallbackRan)
    }

    // ---- a pet's short freeze (Blighted Ahrim) -----------------------------------------------------------------------------

    private val petOwner = mockk<Player>(relaxed = true)

    @Test
    fun `a pet adds nothing to a freeze that is already there, nor to its immunity`() {
        val frozen = newPlayer()
        assertTrue(frozen.freeze(cycles = 32) {})
        assertFalse(frozen.petFreeze(8, petOwner))
        assertEquals(32, frozen.timers[FROZEN_TIMER])
        assertEquals(37, frozen.timers[FREEZE_IMMUNITY_TIMER])

        val nearlyFree = newPlayer()
        nearlyFree.timers[FROZEN_TIMER] = 2
        nearlyFree.timers[FREEZE_IMMUNITY_TIMER] = 7
        assertFalse(nearlyFree.petFreeze(8, petOwner))
        assertEquals(2, nearlyFree.timers[FROZEN_TIMER], "not back to 8")

        val immune = newPlayer()
        immune.timers[FREEZE_IMMUNITY_TIMER] = 3
        assertFalse(immune.petFreeze(8, petOwner))
        assertFalse(immune.timers.has(FROZEN_TIMER))
    }

    @Test
    fun `a real freeze takes the place of a pet's, for its own time only`() {
        val player = newPlayer()
        assertTrue(player.petFreeze(8, petOwner))
        assertTrue(player.petFrozen())
        assertFalse(player.timers.has(FREEZE_IMMUNITY_TIMER), "a pet's freeze makes nobody immune")

        assertTrue(player.freeze(cycles = 32) {})
        assertEquals(32, player.timers[FROZEN_TIMER], "32, not 40")
        assertFalse(player.petFrozen())
        assertFalse(player.freeze(cycles = 32) {}, "and is a normal freeze from then on")
        assertFalse(player.petFreeze(8, petOwner))
    }

    @Test
    fun `pets cannot hold somebody in turns`() {
        val player = newPlayer()
        assertTrue(player.petFreeze(8, petOwner))
        player.timers.remove(FROZEN_TIMER)
        player.timers.remove(PET_FROZEN_TIMER)
        assertFalse(player.petFreeze(8, petOwner))
        player.timers.remove(PET_FREEZE_REST_TIMER)
        assertTrue(player.petFreeze(8, petOwner))
    }

    private fun newPlayer(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns gg.rsmod.game.model.attr.AttributeMap()
        every { player.timers } returns TimerMap()
        return player
    }
}
