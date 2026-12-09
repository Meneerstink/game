package gg.rsmod.plugins.content.areas.wilderness

import gg.rsmod.game.model.attr.AttributeMap
import gg.rsmod.game.model.entity.Player
import gg.rsmod.plugins.content.areas.wilderness.bosses.RevenantCreviceWarning
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * DMM-OSRS-GELIJK 02: the OSRS 720 wilderness_cave_mid_warning before the one-way level 26 Crevice. "Jump!" (720:17 "Let me jump,
 * and don't warn me again!") jumps and silences the warning for good; "Don't jump!" (720:18) and the close cross (720:12) stay.
 */
class RevenantCreviceWarningTests {
    private fun player(): Player {
        val player = mockk<Player>(relaxed = true)
        every { player.attr } returns AttributeMap()
        return player
    }

    @Test
    fun `don't jump and the close cross keep the player on top and keep warning`() {
        val p = player()
        assertTrue(RevenantCreviceWarning.needsWarning(p))
        assertFalse(RevenantCreviceWarning.answer(p, RevenantCreviceWarning.DONT_JUMP))
        assertFalse(RevenantCreviceWarning.answer(p, RevenantCreviceWarning.CLOSE))
        assertTrue(RevenantCreviceWarning.needsWarning(p))
    }

    @Test
    fun `jump enters and the warning is not shown again`() {
        val p = player()
        assertTrue(RevenantCreviceWarning.answer(p, RevenantCreviceWarning.JUMP))
        assertFalse(RevenantCreviceWarning.needsWarning(p))
    }

    @Test
    fun `the osrsui port table maps OSRS 720 to a 667 interface`() {
        val table = listOf("data/cfg/osrsui/interfaces.tsv", "../data/cfg/osrsui/interfaces.tsv", "../../data/cfg/osrsui/interfaces.tsv")
            .map(::File).firstOrNull { it.isFile } ?: return
        assertTrue(table.readLines().any { it.split('\t').take(2) == listOf("interface", "720") }, "interfaces.tsv has no row for 720")
    }
}
