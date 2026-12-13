package gg.rsmod.plugins.content.areas.home

import gg.rsmod.game.model.Tile
import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.mechanics.pvp.DangerWarning
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** TANDWIEL-MENU-OPSCHONEN/06: the OSRS warning when leaving Ferox Enclave through a barrier. */
class FeroxExitWarningTests {
    private val gates = BountyHunterHome.gates(Tile(3137, 3629, 0))

    private fun player(): Player {
        val p = mockk<Player>(relaxed = true)
        every { p.attr } returns AttributeMap()
        return p
    }

    @Test
    fun `asks by default when leaving into the Wilderness, never on the way in or at the inner pair`() {
        val p = player()
        gates.forEach { gate ->
            assertEquals(gate.exitsToWilderness, FeroxExitWarning.needed(p, true, gate), "$gate out")
            assertFalse(FeroxExitWarning.needed(p, false, gate), "$gate in")
        }
        assertTrue(gates.any { it.exitsToWilderness } && gates.any { !it.exitsToWilderness })
    }

    @Test
    fun `yes goes through and keeps asking, no and a closed dialogue stay inside`() {
        val p = player()
        val exit = gates.first { it.exitsToWilderness }
        assertTrue(FeroxExitWarning.answer(p, 1))
        listOf(3, 0, -1).forEach { assertFalse(FeroxExitWarning.answer(p, it), "answer $it") }
        assertTrue(FeroxExitWarning.needed(p, true, exit))
    }

    @Test
    fun `don't ask again is saved and the warnings switch brings it back`() {
        val p = player()
        val exit = gates.first { it.exitsToWilderness }
        assertTrue(FeroxExitWarning.answer(p, 2))
        assertFalse(FeroxExitWarning.needed(p, true, exit))
        assertEquals("ferox_exit_no_warning", FeroxExitWarning.NO_WARNING.persistenceKey)
        DangerWarning.setActive(p, true)
        assertTrue(FeroxExitWarning.needed(p, true, exit))
    }

    @Test
    fun `without a warning the player goes through at once`() {
        val p = player()
        p.attr[FeroxExitWarning.NO_WARNING] = true
        var passed = 0
        FeroxExitWarning.ask(p, true, gates.first { it.exitsToWilderness }) { passed++ }
        FeroxExitWarning.ask(player(), false, gates.first { it.exitsToWilderness }) { passed++ }
        assertEquals(2, passed)
    }
}
